package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.ContainerCoord
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid

/** Rising smoke plume cell emitted by fires in CDDA mode. */
internal class SmokeCloudNode(
    var x: Float,
    var y: Float,
    var z: Float,
    var density: Float = 0.85f,
    var ttl: Float = 9.0f,
    val maxTtl: Float = ttl,
)

/**
 * Owns farmland tilling, hydration, dry-out reversion, jump trampling, unified plant/tree/column
 * growth (including 33% single-step Bone Meal), and fire ignition, burn-out, hardcore CDDA spread,
 * choking smoke clouds, and structural ceiling collapse.
 */
internal class FarmingAndFireSystem(private val sim: GameSimulation) {
    companion object {
        const val MAX_SMOKE_CLOUDS = 96
        const val SMOKE_SAMPLE_RADIUS = 2.6f
        const val MAX_COLLAPSE_BLOCKS_PER_EVENT = 48
    }

    val smokeClouds = mutableListOf<SmokeCloudNode>()

    private var farmlandTickTimer = 0f
    private var fireSpreadAccum = 0f
    private var smokeEmitAccum = 0f
    private var smokeCoughCooldown = 0f

    fun resetTimers() {
        farmlandTickTimer = 0f
        fireSpreadAccum = 0f
        smokeEmitAccum = 0f
        smokeCoughCooldown = 0f
        smokeClouds.clear()
    }

    /** True if the player currently wears a respirator / Gas Mask with >= 0.80 filter defense. */
    fun hasGasMaskEquipped(): Boolean {
        val helmet = sim.slots.getOrNull(com.example.game.core.ArmorSlot.HELMET.slotIndex) ?: return false
        if (helmet.isEmpty) return false
        val def = ItemRegistry.get(helmet.itemId) ?: return false
        return def.filterDefense >= 0.80f
    }

    /** Samples cumulative choking smoke density in [0f..1f] at world position ([x],[y],[z]). */
    fun sampleSmokeDensityAt(x: Float, y: Float, z: Float): Float {
        var sum = sim.cddaFireAndSmoke.sampleSmokeCloudDensityAt(x, y, z)
        if (sum >= 1f) return 1f
        if (smokeClouds.isEmpty()) return sum.coerceIn(0f, 1f)
        val rSqMax = SMOKE_SAMPLE_RADIUS * SMOKE_SAMPLE_RADIUS
        for (c in smokeClouds) {
            val dx = c.x - x
            val dy = c.y - y
            val dz = c.z - z
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq < rSqMax) {
                val dist = kotlin.math.sqrt(dSq)
                val falloff = 1f - (dist / SMOKE_SAMPLE_RADIUS)
                sum += c.density * falloff
                if (sum >= 1f) return 1f
            }
        }
        return sum.coerceIn(0f, 1f)
    }

    /** Spawns a rising smoke plume node at ([x],[y],[z]), capping total active smoke clouds. */
    fun spawnSmokeCloud(x: Float, y: Float, z: Float, density: Float = 0.85f, ttl: Float = 9.5f) {
        if (smokeClouds.size >= MAX_SMOKE_CLOUDS) {
            smokeClouds.removeAt(0)
        }
        smokeClouds.add(SmokeCloudNode(x, y, z, density.coerceIn(0.2f, 1f), ttl, ttl))
    }

    /** Spawns a persistent ground-hugging tactical/Smoker smoke cloud that obscures zombie sightlines and lingers. */
    fun spawnTacticalSmokeCloud(
        x: Float,
        y: Float,
        z: Float,
        radius: Float = com.example.game.core.CddaRoomClearingRules.SMOKE_GRENADE_RADIUS,
        durationSec: Float = com.example.game.core.CddaRoomClearingRules.SMOKE_GRENADE_DURATION_SEC,
        peakDensity: Float = 0.94f,
    ) {
        sim.cddaFireAndSmoke.spawnSmokeCloud(x, y, z, radius, durationSec, peakDensity)
        spawnSmokeCloud(x, y + 0.5f, z, density = peakDensity, ttl = (durationSec * 0.55f).coerceIn(5f, 14f))
        sim.spawnBlockParticles(x, y + 0.6f, z, TileId.COBBLE, 14, 0f)
    }

    /** Splashes burning fuel from a Molotov cocktail across a 3x3 impact patch, lighting air tiles and flammable blocks. */
    fun spawnMolotovSplash(cx: Int, cy: Int, cz: Int): Int {
        var lit = 0
        for (dz in -1..1) {
            for (dx in -1..1) {
                if (dx * dx + dz * dz > 2) continue
                val tx = cx + dx
                val tz = cz + dz
                // Find floor/air cell near impact height
                var placed = false
                for (dy in 1 downTo -1) {
                    val ty = cy + dy
                    if (!sim.world.inBounds(tx, ty, tz)) continue
                    val cur = sim.world.getBlock(tx, ty, tz)
                    if (com.example.game.core.CddaFireAndSmokeEngine.isFlammable(cur)) {
                        sim.cddaFireAndSmoke.ignite(tx, ty, tz, cur, durationSeconds = 16f)
                        lit++
                        placed = true
                        break
                    }
                    if (cur == BlockId.AIR && sim.world.inBounds(tx, ty - 1, tz) &&
                        BlockRegistry.isSolid(sim.world.getBlock(tx, ty - 1, tz))
                    ) {
                        sim.world.setBlock(tx, ty, tz, BlockId.FIRE)
                        sim.activeFireTimers[GrowthNode.packCoord(tx, ty, tz)] = 14f
                        lit++
                        placed = true
                        break
                    }
                }
                if (placed) {
                    sim.spawnBlockParticles(tx + 0.5f, cy + 0.6f, tz + 0.5f, TileId.FIRE, 6, 0.95f)
                }
            }
        }
        return lit
    }

    fun tryIgniteFire(fx: Int, fy: Int, fz: Int): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.FLINT_AND_STEEL) return false
        if (!sim.world.inBounds(fx, fy, fz) || sim.world.getBlock(fx, fy, fz) != BlockId.AIR) return false
        sim.world.setBlock(fx, fy, fz, BlockId.FIRE)
        for (off in arrayOf(intArrayOf(1,0,0), intArrayOf(-1,0,0), intArrayOf(0,1,0), intArrayOf(0,-1,0), intArrayOf(0,0,1), intArrayOf(0,0,-1))) {
            val nx = fx + off[0]; val ny = fy + off[1]; val nz = fz + off[2]
            if (sim.world.inBounds(nx, ny, nz) && sim.world.getBlock(nx, ny, nz) == BlockId.TNT) {
                sim.redstoneAndUtilitySystem.igniteTnt(nx, ny, nz)
            }
        }
        sim.spawnBlockParticles(fx + 0.5f, fy + 0.5f, fz + 0.5f, TileId.FIRE, 10, 0.9f)
        sim.audio.playPlace()
        sim.swingProgress = 1f
        val def = ItemRegistry.get(ItemId.FLINT_AND_STEEL)
        if (held.durability > 0) {
            val nd = held.durability - 1
            sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                val toolName = def?.name ?: "Flint & Steel"
                sim.showToast(R.string.toast_tool_broke, 0xFFEF4444, toolName, fallback = "$toolName broke!")
                InventorySlot()
            } else {
                sim.showToast(R.string.toast_ignited_fire, 0xFFFB923C, fallback = "Ignited Fire!")
                held.copy(durability = nd)
            }
        } else {
            sim.showToast(R.string.toast_ignited_fire, 0xFFFB923C, fallback = "Ignited Fire!")
        }
        sim.saveDirty = true
        return true
    }

    fun tryTillSoil(bx: Int, by: Int, bz: Int): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId) ?: return false
        if (heldDef.toolType != ToolType.HOE) return false
        if (!sim.world.inBounds(bx, by, bz) || !sim.world.inBounds(bx, by + 1, bz)) return false
        val block = sim.world.getBlock(bx, by, bz)
        if ((block != BlockId.DIRT && block != BlockId.GRASS) || sim.world.getBlock(bx, by + 1, bz) != BlockId.AIR) {
            return false
        }
        val targetSoil = if (sim.world.isNearWater(bx, by, bz, radius = 3)) BlockId.FARMLAND_WET else BlockId.FARMLAND
        sim.world.setBlock(bx, by, bz, targetSoil)
        sim.dryFarmlandTimers.remove(GrowthNode.packCoord(bx, by, bz))
        if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
            sim.homesteadCraftsHandler.handleSteelPlowExtraTiles(bx, by, bz, held.itemId)
        }
        if (heldDef.toolTier != ToolTier.HAND && held.durability > 0) {
            val nd = held.durability - 1
            sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                sim.showToast(R.string.toast_tool_broke, 0xFFEF4444, heldDef.name, fallback = "${heldDef.name} broke!")
                InventorySlot()
            } else held.copy(durability = nd)
        }
        sim.swingProgress = 1f
        sim.audio.playPlace()
        sim.spawnBlockParticles(bx + 0.5f, by + 1.0f, bz + 0.5f, TileId.DIRT, 6, 0f)
        sim.saveDirty = true
        return true
    }

    fun trampleFarmland(bx: Int, by: Int, bz: Int): Boolean {
        if (!sim.world.inBounds(bx, by, bz)) return false
        if (!BlockRegistry.isFarmlandBlock(sim.world.getBlock(bx, by, bz))) return false
        sim.world.setBlock(bx, by, bz, BlockId.DIRT)
        sim.dryFarmlandTimers.remove(GrowthNode.packCoord(bx, by, bz))
        if (sim.world.inBounds(bx, by + 1, bz)) {
            val above = sim.world.getBlock(bx, by + 1, bz)
            val cropKey = GrowthNode.packCoord(bx, by + 1, bz)
            when (above) {
                BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2 -> {
                    sim.world.setBlock(bx, by + 1, bz, BlockId.AIR)
                    sim.growthNodes.remove(cropKey)
                    sim.spawnLootDrop(bx + 0.5f, by + 1.25f, bz + 0.5f, ItemId.WHEAT_SEEDS, 1)
                }
                BlockId.WHEAT_3 -> {
                    sim.world.setBlock(bx, by + 1, bz, BlockId.AIR)
                    sim.growthNodes.remove(cropKey)
                    sim.spawnLootDrop(bx + 0.5f, by + 1.25f, bz + 0.5f, ItemId.WHEAT, 1 + sim.rng.nextInt(2))
                }
            }
        }
        sim.audio.playPlace()
        sim.spawnBlockParticles(bx + 0.5f, by + 1.0f, bz + 0.5f, TileId.DIRT, 6, 0f)
        sim.saveDirty = true
        return true
    }

    fun revertFarmlandBelowIfSolid(x: Int, y: Int, z: Int, placedBlockId: Byte) {
        if (!BlockRegistry.isSolid(placedBlockId)) return
        if (!sim.world.inBounds(x, y - 1, z)) return
        if (BlockRegistry.isFarmlandBlock(sim.world.getBlock(x, y - 1, z))) {
            sim.world.setBlock(x, y - 1, z, BlockId.DIRT)
        }
    }

    fun updateFarmland(dt: Float) {
        farmlandTickTimer += dt
        if (farmlandTickTimer < 1.0f) return
        val elapsed = farmlandTickTimer
        farmlandTickTimer = 0f

        var changed = false
        val isCdda = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
        val ambientTempC = sim.weatherState.ambientTempC
        val isRaining = sim.weatherState.weather.rainIntensity > 0.1f
        val isHeatwave = sim.weatherState.weather == com.example.game.core.WeatherKind.HEATWAVE
        val trackedSnapshot = sim.farmlandTiles.toList()
        for (packed in trackedSnapshot) {
            val wx = GrowthNode.unpackX(packed)
            val wy = GrowthNode.unpackY(packed)
            val wz = GrowthNode.unpackZ(packed)
            val block = sim.world.getBlock(wx, wy, wz)
            if (block != BlockId.FARMLAND && block != BlockId.FARMLAND_WET) {
                sim.farmlandTiles.remove(packed)
                sim.dryFarmlandTimers.remove(packed)
                if (isCdda) sim.cddaAgriculture.removePlot(wx, wy, wz)
                continue
            }
            val above = sim.world.getBlock(wx, wy + 1, wz)
            if (BlockRegistry.isSolid(above) && above != BlockId.MELON && above != BlockId.PUMPKIN) {
                sim.world.setBlock(wx, wy, wz, BlockId.DIRT)
                if (isCdda) sim.cddaAgriculture.removePlot(wx, wy, wz)
                changed = true
                continue
            }
            val nearWater = sim.world.isNearWater(wx, wy, wz, radius = 3)
            if (isCdda) {
                val plot = sim.cddaAgriculture.getOrCreate(
                    wx, wy, wz,
                    defaultMoisture = if (block == BlockId.FARMLAND_WET || nearWater) 85f else 65f,
                )
                val spec = com.example.game.core.CddaAgricultureManager.specForBlock(above)
                val sheltered = isIndoorsCell(wx, wy + 1, wz)
                val nearHeat = hasHeatSourceNear(wx, wy + 1, wz, com.example.game.core.CddaAgricultureManager.WARMTH_RADIUS)
                val withered = com.example.game.core.CddaAgricultureManager.stepPlot(
                    plot = plot,
                    spec = spec,
                    dt = elapsed,
                    ambientTempC = ambientTempC,
                    isRaining = isRaining,
                    nearWater = nearWater,
                    isSheltered = sheltered,
                    nearHeatSource = nearHeat,
                    isHeatwave = isHeatwave,
                )
                if (withered && spec != null) {
                    sim.world.setBlock(wx, wy + 1, wz, BlockId.AIR)
                    sim.growthNodes.remove(GrowthNode.packCoord(wx, wy + 1, wz))
                    sim.spawnBlockParticles(wx + 0.5f, wy + 1.35f, wz + 0.5f, TileId.SWATCH_DIAMOND, 6, 0.5f)
                    sim.showToast("Frost withered your ${spec.cropLabel}!", 0xFF38BDF8)
                    plot.frostDamage = 0f
                    changed = true
                }
                val shouldBeWet = plot.moisture >= 40f || nearWater
                if (shouldBeWet && block == BlockId.FARMLAND) {
                    sim.world.setBlock(wx, wy, wz, BlockId.FARMLAND_WET)
                    changed = true
                } else if (!shouldBeWet && block == BlockId.FARMLAND_WET) {
                    sim.world.setBlock(wx, wy, wz, BlockId.FARMLAND)
                    changed = true
                }
                if (above == BlockId.AIR && plot.moisture <= 1f && !nearWater) {
                    val nextTimer = (sim.dryFarmlandTimers[packed] ?: 0f) + elapsed
                    if (nextTimer >= 42f) {
                        sim.world.setBlock(wx, wy, wz, BlockId.DIRT)
                        sim.cddaAgriculture.removePlot(wx, wy, wz)
                        changed = true
                    } else {
                        sim.dryFarmlandTimers[packed] = nextTimer
                    }
                } else {
                    sim.dryFarmlandTimers.remove(packed)
                }
            } else if (nearWater) {
                if (block == BlockId.FARMLAND) {
                    sim.world.setBlock(wx, wy, wz, BlockId.FARMLAND_WET)
                    changed = true
                }
                sim.dryFarmlandTimers.remove(packed)
            } else {
                if (block == BlockId.FARMLAND_WET) {
                    sim.world.setBlock(wx, wy, wz, BlockId.FARMLAND)
                    changed = true
                }
                if (above == BlockId.AIR) {
                    val nextTimer = (sim.dryFarmlandTimers[packed] ?: 0f) + elapsed
                    if (nextTimer >= 28f) {
                        sim.world.setBlock(wx, wy, wz, BlockId.DIRT)
                        changed = true
                    } else {
                        sim.dryFarmlandTimers[packed] = nextTimer
                    }
                } else {
                    sim.dryFarmlandTimers.remove(packed)
                }
            }
        }
        sim.dryFarmlandTimers.keys.removeAll { key ->
            sim.world.getBlock(GrowthNode.unpackX(key), GrowthNode.unpackY(key), GrowthNode.unpackZ(key)) != BlockId.FARMLAND
        }
        if (changed) sim.saveDirty = true
    }

    fun hasHeatSourceNear(x: Int, y: Int, z: Int, radius: Int): Boolean {
        for (dx in -radius..radius) {
            for (dy in -2..2) {
                for (dz in -radius..radius) {
                    val bx = x + dx
                    val by = y + dy
                    val bz = z + dz
                    if (!sim.world.inBounds(bx, by, bz)) continue
                    val b = sim.world.getBlock(bx, by, bz)
                    if (b == BlockId.CAMPFIRE || b == BlockId.WOOD_STOVE || b == BlockId.FURNACE) {
                        return true
                    }
                    if (b == BlockId.POWERED_WORKLIGHT &&
                        sim.cddaPowerGrid.isNodePowered(bx, by, bz, sim.dayTime, sim.weatherState.solarMultiplier())
                    ) {
                        return true
                    }
                }
            }
        }
        return false
    }

    fun hasCarriedWaterForCrop(): Boolean {
        for (i in 0 until minOf(36, sim.slots.size)) {
            val s = sim.slots[i]
            if (s.isEmpty) continue
            val st = com.example.game.core.CddaLiquidSystem.inspectSlot(s) ?: continue
            if (st.domain == com.example.game.core.FluidDomain.POTABLE_CLASS &&
                st.charges > 0 &&
                (st.fluid == com.example.game.core.FluidKind.CLEAN_WATER || st.fluid == com.example.game.core.FluidKind.MURKY_WATER)
            ) {
                return true
            }
        }
        return false
    }

    fun waterCropAt(x: Int, y: Int, z: Int): Boolean {
        if (!sim.world.inBounds(x, y, z)) return false
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to water crop")
            return false
        }
        val targetBlock = sim.world.getBlock(x, y, z)
        val soilY = when {
            targetBlock == BlockId.FARMLAND || targetBlock == BlockId.FARMLAND_WET -> y
            com.example.game.core.CddaAgricultureManager.isCropBlock(targetBlock) &&
                sim.world.inBounds(x, y - 1, z) &&
                (sim.world.getBlock(x, y - 1, z) == BlockId.FARMLAND || sim.world.getBlock(x, y - 1, z) == BlockId.FARMLAND_WET) -> y - 1
            else -> return false
        }
        var consumed = false
        for (i in 0 until minOf(36, sim.slots.size)) {
            val s = sim.slots[i]
            if (s.isEmpty) continue
            val spec = com.example.game.core.CddaLiquidSystem.specFor(s.itemId) ?: continue
            val st = com.example.game.core.CddaLiquidSystem.inspectSlot(s) ?: continue
            if (st.domain != com.example.game.core.FluidDomain.POTABLE_CLASS || st.charges <= 0) continue
            if (st.fluid != com.example.game.core.FluidKind.CLEAN_WATER && st.fluid != com.example.game.core.FluidKind.MURKY_WATER) continue
            if (st.isDiscreteBottle) {
                if (s.count > 1) {
                    sim.slots[i] = s.copy(count = s.count - 1)
                    val leftover = InventoryOps.addItem(sim.slots, ItemId.EMPTY_BOTTLE, 1)
                    if (leftover > 0) sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, ItemId.EMPTY_BOTTLE, leftover)
                } else {
                    sim.slots[i] = InventorySlot(ItemId.EMPTY_BOTTLE, 1)
                }
            } else {
                val nextDur = com.example.game.core.CddaLiquidSystem.packDurability(spec, st.fluid, st.charges - 1)
                sim.slots[i] = s.copy(durability = nextDur)
            }
            consumed = true
            break
        }
        if (!consumed) {
            sim.showToast("Need water in a carried container to water crops.", 0xFFF59E0B)
            return false
        }
        val plot = sim.cddaAgriculture.waterPlot(x, soilY, z)
        sim.world.setBlock(x, soilY, z, BlockId.FARMLAND_WET)
        sim.farmlandTiles.add(GrowthNode.packCoord(x, soilY, z))
        sim.dryFarmlandTimers.remove(GrowthNode.packCoord(x, soilY, z))
        sim.spawnBlockParticles(x + 0.5f, soilY + 1.05f, z + 0.5f, TileId.SWATCH_DIAMOND, 8, 0.7f)
        sim.audio.playPlace()
        sim.showToast("Watered soil (${plot.moisture.toInt()}% wet).", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun inspectCropAt(x: Int, y: Int, z: Int): com.example.game.core.CropInspectionSummary? {
        if (!sim.world.inBounds(x, y, z)) return null
        val bid = sim.world.getBlock(x, y, z)
        val soilY: Int
        val cropBlock: Byte
        when {
            bid == BlockId.FARMLAND || bid == BlockId.FARMLAND_WET -> {
                soilY = y
                cropBlock = if (sim.world.inBounds(x, y + 1, z)) sim.world.getBlock(x, y + 1, z) else BlockId.AIR
            }
            com.example.game.core.CddaAgricultureManager.isCropBlock(bid) -> {
                val below = if (sim.world.inBounds(x, y - 1, z)) sim.world.getBlock(x, y - 1, z) else BlockId.AIR
                if (below != BlockId.FARMLAND && below != BlockId.FARMLAND_WET) return null
                soilY = y - 1
                cropBlock = bid
            }
            else -> return null
        }
        val spec = com.example.game.core.CddaAgricultureManager.specForBlock(cropBlock)
        val soilBlock = sim.world.getBlock(x, soilY, z)
        val nearWater = sim.world.isNearWater(x, soilY, z, radius = 3)
        val plot = sim.cddaAgriculture.get(x, soilY, z)
            ?: com.example.game.core.CropPlotState(moisture = if (soilBlock == BlockId.FARMLAND_WET || nearWater) 85f else 65f)
        val fit = if (spec != null) {
            com.example.game.core.CddaAgricultureManager.seasonFit(spec, sim.weatherState.season)
        } else {
            com.example.game.core.CropSeasonFit.OPTIMAL
        }
        val protected = isIndoorsCell(x, soilY + 1, z) ||
            hasHeatSourceNear(x, soilY + 1, z, com.example.game.core.CddaAgricultureManager.WARMTH_RADIUS)
        return com.example.game.core.CropInspectionSummary(
            label = plot.cropVariant?.label ?: spec?.cropLabel ?: "Farmland",
            seasonFit = fit,
            moisturePercent = plot.moisture.toInt().coerceIn(0, 100),
            frostPercent = plot.frostDamage.toInt().coerceIn(0, 100),
            protectedFromFrost = protected,
            fertilityTier = plot.fertilityTier,
            x = x,
            y = soilY,
            z = z,
        )
    }

    private fun isProtectedFromFire(x: Int, y: Int, z: Int): Boolean {
        if (x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) return true
        val b = sim.world.getBlock(x, y, z)
        return b == BlockId.BEDROCK ||
            b == BlockId.ALTAR_PEDESTAL ||
            b == BlockId.PORTAL_FRAME ||
            b == BlockId.PORTAL_VORTEX ||
            b == BlockId.DRAGON_EGG
    }

    private fun isIndoorsCell(x: Int, y: Int, z: Int): Boolean {
        for (dy in 1..6) {
            if (sim.world.inBounds(x, y + dy, z) && BlockRegistry.isSolid(sim.world.getBlock(x, y + dy, z))) {
                return true
            }
        }
        return false
    }

    fun updateSmokeClouds(dt: Float) {
        if (dt <= 0f) return
        if (smokeCoughCooldown > 0f) smokeCoughCooldown = (smokeCoughCooldown - dt).coerceAtLeast(0f)
        sim.cddaFireAndSmoke.tickSmokeClouds(
            dtSeconds = dt,
            windDirX = sim.weatherState.windDirX(),
            windDirZ = sim.weatherState.windDirZ(),
            windSpeedMps = sim.weatherState.windSpeedMps,
        )
        if (smokeClouds.isEmpty() && sim.cddaFireAndSmoke.activeSmokeClouds.isEmpty()) return
        val windSpeedScale = (sim.weatherState.windSpeedMps / 4.5f).coerceIn(0.35f, 2.6f)
        val windX = sim.weatherState.windDirX() * 0.28f * windSpeedScale
        val windZ = sim.weatherState.windDirZ() * 0.28f * windSpeedScale
        val it = smokeClouds.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.ttl -= dt
            if (c.ttl <= 0f) {
                it.remove()
                continue
            }
            val nextY = c.y + dt * 0.42f
            val bx = kotlin.math.floor(c.x).toInt()
            val by = kotlin.math.floor(nextY).toInt()
            val bz = kotlin.math.floor(c.z).toInt()
            if (sim.world.inBounds(bx, by, bz) && BlockRegistry.isSolid(sim.world.getBlock(bx, by, bz))) {
                // Trapped indoors under a ceiling — spread horizontally and stay thicker!
                c.x += windX * dt * 1.4f
                c.z += windZ * dt * 1.4f
                c.density = (c.density + dt * 0.04f).coerceAtMost(1.0f)
            } else {
                c.y = nextY
                c.x += windX * dt
                c.z += windZ * dt
            }
        }

        if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) return
        val playerSmoke = sampleSmokeDensityAt(sim.playerX, sim.playerY + 1.4f, sim.playerZ)
        if (playerSmoke >= 0.28f && !hasGasMaskEquipped()) {
            sim.stamina = (sim.stamina - dt * (5.5f * playerSmoke * sim.effectiveStats.smokeVulnerabilityMultiplier)).coerceAtLeast(0f)
            if (smokeCoughCooldown <= 0f) {
                smokeCoughCooldown = if (playerSmoke >= 0.65f) 2.2f else 3.4f
                sim.zombieAndStealthSystem.emitNoise(sim.playerX, sim.playerY + 1.2f, sim.playerZ, 48f)
                sim.cddaSurvival.recordMoraleEvent(
                    id = "smoke_inhalation",
                    label = "Choking Smoke",
                    bonus = -14,
                    durationSeconds = 45f,
                    category = com.example.game.core.MoraleCategory.COMFORT,
                )
                if (playerSmoke >= 0.55f) {
                    val hit = sim.cddaSurvival.applyLimbDamage(
                        rawDamage = 3.2f * playerSmoke * sim.effectiveStats.smokeVulnerabilityMultiplier,
                        rng = sim.rng,
                        forcedLimb = com.example.game.core.LimbZone.TORSO,
                        armorDefense = 0f,
                    )
                    sim.syncScalarHealthFromLimbs()
                    sim.hitFlashAlpha = maxOf(sim.hitFlashAlpha, 0.25f)
                    sim.showToast("Choking on dense smoke — coughing! Equip a Gas Mask!", 0xFFF59E0B)
                    if (hit.fatalVitalLoss) {
                        sim.physicsSystem.handleCddaPlayerDeath()
                    }
                } else {
                    sim.showToast("Coughing in thick smoke — cover your mouth!", 0xFFF59E0B)
                }
            }
        }
    }

    fun updateFire(dt: Float) {
        updateSmokeClouds(dt)
        if (sim.activeFireTimers.isEmpty()) {
            fireSpreadAccum = 0f
            smokeEmitAccum = 0f
            return
        }
        val isCdda = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
        val rainIntensity = if (isCdda) sim.weatherState.weather.rainIntensity else 0f
        var changed = false
        val burnedOutCells = mutableListOf<Triple<Int, Int, Int>>()
        val snapshot = sim.activeFireTimers.keys.toList()
        for (packed in snapshot) {
            val fx = GrowthNode.unpackX(packed)
            val fy = GrowthNode.unpackY(packed)
            val fz = GrowthNode.unpackZ(packed)
            if (sim.world.getBlock(fx, fy, fz) != BlockId.FIRE) {
                sim.activeFireTimers.remove(packed)
                continue
            }
            val below = sim.world.getBlock(fx, fy - 1, fz)
            if (below == BlockId.NETHERRACK) {
                sim.activeFireTimers[packed] = 0f
            } else {
                val outdoorRainMult = if (isCdda && rainIntensity > 0.15f && !isIndoorsCell(fx, fy, fz)) {
                    1f + rainIntensity * 1.8f
                } else {
                    1f
                }
                val nextAge = (sim.activeFireTimers[packed] ?: 0f) + dt * outdoorRainMult
                if (nextAge >= GameSimulation.FIRE_BURNOUT_SECONDS) {
                    sim.world.setBlock(fx, fy, fz, BlockId.AIR)
                    burnedOutCells.add(Triple(fx, fy, fz))
                    changed = true
                } else {
                    sim.activeFireTimers[packed] = nextAge
                }
            }
        }

        // Emit rising smoke plumes above active fires in CDDA mode
        if (isCdda) {
            smokeEmitAccum += dt
            if (smokeEmitAccum >= 0.9f) {
                smokeEmitAccum = 0f
                var emitted = 0
                for (packed in sim.activeFireTimers.keys) {
                    if (emitted >= 8) break
                    val fx = GrowthNode.unpackX(packed)
                    val fy = GrowthNode.unpackY(packed)
                    val fz = GrowthNode.unpackZ(packed)
                    if (sim.world.getBlock(fx, fy, fz) != BlockId.FIRE) continue
                    val indoors = isIndoorsCell(fx, fy, fz)
                    spawnSmokeCloud(
                        x = fx + 0.5f + (sim.rng.nextFloat() - 0.5f) * 0.4f,
                        y = fy + 0.95f,
                        z = fz + 0.5f + (sim.rng.nextFloat() - 0.5f) * 0.4f,
                        density = if (indoors) 0.92f else 0.72f,
                        ttl = if (indoors) 12.5f else 7.5f,
                    )
                    emitted++
                }
            }
        }

        val spreadInterval = if (isCdda) 1.8f else 2.5f
        fireSpreadAccum += dt
        if (fireSpreadAccum >= spreadInterval) {
            fireSpreadAccum = 0f
            val spreadDirs = arrayOf(
                intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
                intArrayOf(0, 1, 0), intArrayOf(0, -1, 0),
                intArrayOf(0, 0, 1), intArrayOf(0, 0, -1),
            )
            val fireCoords = sim.activeFireTimers.keys.toList()
            for (packed in fireCoords) {
                if (sim.activeFireTimers.size >= GameSimulation.MAX_TRACKED_FIRE) break
                val fx = GrowthNode.unpackX(packed)
                val fy = GrowthNode.unpackY(packed)
                val fz = GrowthNode.unpackZ(packed)
                if (sim.world.getBlock(fx, fy, fz) != BlockId.FIRE) continue
                val indoors = isCdda && isIndoorsCell(fx, fy, fz)
                val spreadChance = when {
                    !isCdda -> 0.22f
                    rainIntensity > 0.2f && !indoors -> 0.08f
                    indoors -> 0.42f
                    else -> 0.30f
                }
                for (dir in spreadDirs) {
                    if (sim.activeFireTimers.size >= GameSimulation.MAX_TRACKED_FIRE) break
                    val nx = fx + dir[0]
                    val ny = fy + dir[1]
                    val nz = fz + dir[2]
                    if (!sim.world.inBounds(nx, ny, nz) || isProtectedFromFire(nx, ny, nz)) continue
                    val nb = sim.world.getBlock(nx, ny, nz)
                    if (!BlockRegistry.isFlammableBlock(nb)) continue
                    if (sim.rng.nextFloat() >= spreadChance) continue
                    val consumeStructural = isCdda && (
                        nb == BlockId.OAK_PLANKS ||
                            nb == BlockId.OAK_LOG ||
                            nb == BlockId.DRYWALL ||
                            nb == BlockId.WINDOW_CURTAIN_CLOSED ||
                            nb == BlockId.WOOD_DOOR ||
                            nb == BlockId.PLYWOOD_BARRICADE ||
                            BlockId.isCddaFurniture(nb)
                        )
                    if (!consumeStructural && sim.world.inBounds(nx, ny + 1, nz) && sim.world.getBlock(nx, ny + 1, nz) == BlockId.AIR) {
                        sim.world.setBlock(nx, ny + 1, nz, BlockId.FIRE)
                        changed = true
                    } else {
                        sim.growthNodes.remove(GrowthNode.packCoord(nx, ny, nz))
                        sim.blockStates.remove(GrowthNode.packCoord(nx, ny, nz))
                        sim.world.setBlock(nx, ny, nz, BlockId.FIRE)
                        if (consumeStructural) {
                            burnedOutCells.add(Triple(nx, ny, nz))
                        }
                        changed = true
                    }
                    break
                }
            }
        }

        if (isCdda && burnedOutCells.isNotEmpty()) {
            val first = burnedOutCells.first()
            checkStructuralCollapse(first.first, first.second, first.third)
        }
        if (changed) sim.saveDirty = true
    }

    private fun isStructuralSupportCandidate(bid: Byte): Boolean {
        if (!BlockRegistry.isSolid(bid)) return false
        return BlockRegistry.isBuildingBlock(bid) ||
            bid == BlockId.OAK_PLANKS ||
            bid == BlockId.OAK_LOG ||
            bid == BlockId.DRYWALL ||
            bid == BlockId.URBAN_BRICK ||
            bid == BlockId.BRICK_BLOCK ||
            bid == BlockId.CINDER_BLOCK ||
            bid == BlockId.CONCRETE_BRICK ||
            bid == BlockId.CORRUGATED_STEEL ||
            bid == BlockId.PLYWOOD_BARRICADE ||
            bid == BlockId.WINDOW_CURTAIN_CLOSED ||
            bid == BlockId.COBBLESTONE ||
            bid == BlockId.BARN_PLANK ||
            bid == BlockId.BRIDGE_DECK
    }

    /**
     * Hardcore CDDA structural collapse check: when a load-bearing wall or pillar at
     * ([originX],[originY],[originZ]) burns out, explodes, or is smashed by a Hulk,
     * checks nearby overhead building blocks via bounded connectivity BFS. Any ceiling/roof
     * component no longer anchored to a grounded load-bearing pillar collapses into rubble
     * with falling-debris damage and loud structural crash noise.
     */
    fun checkStructuralCollapse(originX: Int, originY: Int, originZ: Int): Int {
        if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) return 0
        val minX = originX - 6
        val maxX = originX + 6
        val minZ = originZ - 6
        val maxZ = originZ + 6
        val minY = originY + 1
        val maxY = originY + 4

        val candidates = HashSet<Int>()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (!sim.world.inBounds(x, y, z)) continue
            if (isStructuralSupportCandidate(sim.world.getBlock(x, y, z))) {
                candidates.add(GrowthNode.packCoord(x, y, z))
            }
        }
        if (candidates.isEmpty()) return 0

        val supported = HashSet<Int>()
        val queue = ArrayDeque<Int>()

        fun isGroundedAnchor(ax: Int, ay: Int, az: Int): Boolean {
            if (!sim.world.inBounds(ax, ay, az)) return false
            val bid = sim.world.getBlock(ax, ay, az)
            if (!BlockRegistry.isSolid(bid) || bid == BlockId.FIRE) return false
            // Trace straight down up to 8 blocks to confirm column rests on earth/foundation
            var cy = ay
            var steps = 0
            while (steps < 8 && sim.world.inBounds(ax, cy - 1, az)) {
                val below = sim.world.getBlock(ax, cy - 1, az)
                if (!BlockRegistry.isSolid(below) || below == BlockId.FIRE) return false
                if (!isStructuralSupportCandidate(below)) return true
                cy--
                steps++
            }
            return steps >= 8
        }

        // Seed BFS with every candidate block directly resting on a grounded non-candidate block
        // or horizontally connected to a grounded wall/pillar outside the collapse box
        val dirs = arrayOf(
            intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
            intArrayOf(0, 1, 0), intArrayOf(0, -1, 0),
            intArrayOf(0, 0, 1), intArrayOf(0, 0, -1),
        )
        for (packed in candidates) {
            val x = GrowthNode.unpackX(packed)
            val y = GrowthNode.unpackY(packed)
            val z = GrowthNode.unpackZ(packed)
            // Direct vertical support below
            val belowKey = GrowthNode.packCoord(x, y - 1, z)
            if (belowKey !in candidates && isGroundedAnchor(x, y - 1, z)) {
                if (supported.add(packed)) queue.addLast(packed)
                continue
            }
            // Boundary horizontal support anchored to remaining structure outside the local box
            if (x == minX || x == maxX || z == minZ || z == maxZ) {
                for (d in dirs) {
                    val nx = x + d[0]; val ny = y + d[1]; val nz = z + d[2]
                    val nKey = GrowthNode.packCoord(nx, ny, nz)
                    if (nKey !in candidates && isGroundedAnchor(nx, ny, nz)) {
                        if (supported.add(packed)) queue.addLast(packed)
                        break
                    }
                }
            }
        }

        // Propagate structural support through connected overhead roof/ceiling blocks
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            val cx = GrowthNode.unpackX(curr)
            val cy = GrowthNode.unpackY(curr)
            val cz = GrowthNode.unpackZ(curr)
            for (d in dirs) {
                val nKey = GrowthNode.packCoord(cx + d[0], cy + d[1], cz + d[2])
                if (nKey in candidates && supported.add(nKey)) {
                    queue.addLast(nKey)
                }
            }
        }

        val unsupported = candidates.filter { it !in supported }.take(MAX_COLLAPSE_BLOCKS_PER_EVENT)
        if (unsupported.isEmpty()) return 0

        var collapsedCount = 0
        var playerHitByDebris = false
        val hitZombieIds = HashSet<Int>()
        for (packed in unsupported) {
            val bx = GrowthNode.unpackX(packed)
            val by = GrowthNode.unpackY(packed)
            val bz = GrowthNode.unpackZ(packed)
            val oldBid = sim.world.getBlock(bx, by, bz)
            sim.blockStates.remove(packed)
            sim.blockDamage.remove(ContainerCoord(bx, by, bz))
            sim.world.setBlock(bx, by, bz, BlockId.AIR)
            collapsedCount++

            // Drop rubble onto the solid floor below
            var floorY = by - 1
            while (floorY > sim.world.minY + 1 && !BlockRegistry.isSolid(sim.world.getBlock(bx, floorY, bz))) {
                floorY--
            }
            val rubbleY = floorY + 1
            if (sim.world.inBounds(bx, rubbleY, bz) && sim.world.getBlock(bx, rubbleY, bz) == BlockId.AIR) {
                sim.world.setBlock(bx, rubbleY, bz, BlockId.RUBBLE_PILE)
            }
            if (collapsedCount <= 12) {
                sim.spawnBlockParticles(bx + 0.5f, by + 0.3f, bz + 0.5f, BlockRegistry.get(oldBid).sideTile, 4, 0f)
                spawnSmokeCloud(bx + 0.5f, rubbleY + 0.6f, bz + 0.5f, density = 0.65f, ttl = 6.0f)
            }

            // Falling debris hazard to player and zombies standing underneath
            if (!playerHitByDebris &&
                kotlin.math.abs(sim.playerX - (bx + 0.5f)) <= 1.15f &&
                kotlin.math.abs(sim.playerZ - (bz + 0.5f)) <= 1.15f &&
                sim.playerY <= by.toFloat() &&
                sim.playerY >= floorY.toFloat() - 0.5f
            ) {
                playerHitByDebris = true
            }
            for (z in sim.zombieAndStealthSystem.zombies.toList()) {
                if (z.id in hitZombieIds) continue
                if (kotlin.math.abs(z.x - (bx + 0.5f)) <= 1.15f &&
                    kotlin.math.abs(z.z - (bz + 0.5f)) <= 1.15f &&
                    z.y <= by.toFloat() &&
                    z.y >= floorY.toFloat() - 0.5f
                ) {
                    hitZombieIds.add(z.id)
                    sim.zombieAndStealthSystem.damageZombie(z, 28f, isCrit = true, hitZone = com.example.game.core.LimbZone.HEAD)
                }
            }
        }

        if (collapsedCount > 0) {
            sim.zombieAndStealthSystem.emitNoise(originX + 0.5f, originY + 1.5f, originZ + 0.5f, 78f)
            sim.screenShake = maxOf(sim.screenShake, 0.52f)
            sim.audio.playExplosion()
            if (playerHitByDebris) {
                val targetLimb = if (sim.rng.nextFloat() < 0.55f) com.example.game.core.LimbZone.HEAD else com.example.game.core.LimbZone.TORSO
                val hit = sim.applyCddaArmorMitigatedHit(
                    rawDamage = 14f,
                    damageKind = com.example.game.core.DamageKind.BASH,
                    forcedLimb = targetLimb,
                    bluntFractureBonus = 1.6f,
                )
                sim.syncScalarHealthFromLimbs()
                sim.hitFlashAlpha = maxOf(sim.hitFlashAlpha, 0.72f)
                sim.showToast("Ceiling collapsed — struck by falling rubble!", 0xFFEF4444)
                if (hit.fatalVitalLoss) {
                    sim.physicsSystem.handleCddaPlayerDeath()
                }
            } else {
                sim.showToast("Structure collapsed into rubble! ($collapsedCount blocks)", 0xFFF59E0B)
            }
            sim.saveDirty = true
        }
        return collapsedCount
    }

    fun maxColumnHeight(blockId: Byte): Int = when (blockId) {
        BlockId.CACTUS -> GameSimulation.CACTUS_MAX_HEIGHT
        BlockId.SUGAR_CANE -> GameSimulation.SUGAR_CANE_MAX_HEIGHT
        BlockId.BAMBOO -> GameSimulation.BAMBOO_MAX_HEIGHT
        BlockId.KELP -> GameSimulation.KELP_MAX_HEIGHT
        else -> 0
    }

    fun columnBounds(x: Int, y: Int, z: Int, blockId: Byte): Pair<Int, Int> {
        var bottomY = y
        while (sim.world.inBounds(x, bottomY - 1, z) && sim.world.getBlock(x, bottomY - 1, z) == blockId) {
            bottomY--
        }
        var topY = y
        while (sim.world.inBounds(x, topY + 1, z) && sim.world.getBlock(x, topY + 1, z) == blockId) {
            topY++
        }
        return topY to (topY - bottomY + 1)
    }

    fun canGrowPlantAt(x: Int, y: Int, z: Int): Boolean {
        if (!sim.world.inBounds(x, y, z)) return false
        val block = sim.world.getBlock(x, y, z)
        return when {
            block == BlockId.WHEAT_0 || block == BlockId.WHEAT_1 || block == BlockId.WHEAT_2 -> true
            BlockRegistry.isSaplingBlock(block) -> true
            block == BlockId.CACTUS || block == BlockId.SUGAR_CANE || block == BlockId.BAMBOO -> {
                val (topY, height) = columnBounds(x, y, z, block)
                height < maxColumnHeight(block) &&
                    sim.world.inBounds(x, topY + 1, z) &&
                    sim.world.getBlock(x, topY + 1, z) == BlockId.AIR
            }
            block == BlockId.KELP -> {
                val (topY, height) = columnBounds(x, y, z, block)
                height < GameSimulation.KELP_MAX_HEIGHT &&
                    sim.world.inBounds(x, topY + 1, z) &&
                    sim.world.getBlock(x, topY + 1, z) == BlockId.WATER
            }
            else -> false
        }
    }

    fun tryApplyBoneMeal(bx: Int, by: Int, bz: Int, roll: Float = sim.rng.nextFloat()): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.BONE_MEAL) return false
        if (!sim.world.inBounds(bx, by, bz)) return false
        val targetBlock = sim.world.getBlock(bx, by, bz)

        // Bloom Grass surface with meadow grass, ferns, and wildflowers
        if (targetBlock == BlockId.GRASS) {
            val bloomed = mutableListOf<Pair<Int, Byte>>()
            for (dz in -2..2) for (dx in -2..2) {
                val nx = bx + dx; val nz = bz + dz
                if (!sim.world.inBounds(nx, by + 1, nz)) continue
                if (nx == WorldGrid.CORE_X && by + 1 == WorldGrid.CORE_Y && nz == WorldGrid.CORE_Z) continue
                if (sim.world.getBlock(nx, by, nz) == BlockId.GRASS && sim.world.getBlock(nx, by + 1, nz) == BlockId.AIR) {
                    if (dx == 0 && dz == 0 || sim.rng.nextFloat() < 0.45f) {
                        val flora = when (sim.rng.nextInt(5)) {
                            0, 1 -> BlockId.SHORT_GRASS
                            2 -> BlockId.FERN
                            3 -> BlockId.POPPY
                            else -> BlockId.DANDELION
                        }
                        sim.world.setBlock(nx, by + 1, nz, flora)
                        bloomed.add(GrowthNode.packCoord(nx, by + 1, nz) to flora)
                    }
                }
            }
            if (bloomed.isEmpty()) return false
            val nc = held.count - 1
            sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
            sim.spawnBlockParticles(bx + 0.5f, by + 1.1f, bz + 0.5f, TileId.SWATCH_GLOW_GREEN, 10, 0.8f)
            sim.audio.playUpgrade()
            sim.saveDirty = true
            return true
        }

        // Propagate Poppy, Dandelion, Fern, and Mushrooms nearby
        if (targetBlock == BlockId.POPPY || targetBlock == BlockId.DANDELION || targetBlock == BlockId.FERN ||
            targetBlock == BlockId.RED_MUSHROOM || targetBlock == BlockId.BROWN_MUSHROOM
        ) {
            val spots = mutableListOf<Pair<Int, Int>>()
            for (dz in -1..1) for (dx in -1..1) {
                if (dx == 0 && dz == 0) continue
                val nx = bx + dx; val nz = bz + dz
                if (!sim.world.inBounds(nx, by, nz) || !sim.world.inBounds(nx, by - 1, nz)) continue
                if (sim.world.getBlock(nx, by, nz) == BlockId.AIR && BlockRegistry.isSolid(sim.world.getBlock(nx, by - 1, nz))) {
                    spots.add(nx to nz)
                }
            }
            if (spots.isEmpty()) return false
            val picked = spots[sim.rng.nextInt(spots.size)]
            sim.world.setBlock(picked.first, by, picked.second, targetBlock)
            val nc = held.count - 1
            sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
            sim.spawnBlockParticles(picked.first + 0.5f, by + 0.5f, picked.second + 0.5f, TileId.SWATCH_GLOW_GREEN, 8, 0.8f)
            sim.audio.playUpgrade()
            sim.saveDirty = true
            return true
        }

        if (!canGrowPlantAt(bx, by, bz)) return false
        val nc = held.count - 1
        sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, TileId.SWATCH_GLOW_GREEN, 6, 0.8f)
        sim.saveDirty = true
        return if (roll < GameSimulation.BONE_MEAL_GROW_CHANCE) {
            advanceGrowthOneStep(bx, by, bz)
            sim.audio.playUpgrade()
            true
        } else {
            sim.audio.playPlace()
            false
        }
    }

    fun advanceGrowthOneStep(x: Int, y: Int, z: Int): Boolean {
        if (!sim.world.inBounds(x, y, z)) return false
        val blockId = sim.world.getBlock(x, y, z)
        val key = GrowthNode.packCoord(x, y, z)
        when (blockId) {
            BlockId.WHEAT_0 -> {
                sim.world.setBlock(x, y, z, BlockId.WHEAT_1)
                sim.growthNodes[key] = GrowthNode(x, y, z, BlockId.WHEAT_1, 0f)
            }
            BlockId.WHEAT_1 -> {
                sim.world.setBlock(x, y, z, BlockId.WHEAT_2)
                sim.growthNodes[key] = GrowthNode(x, y, z, BlockId.WHEAT_2, 0f)
            }
            BlockId.WHEAT_2 -> {
                sim.world.setBlock(x, y, z, BlockId.WHEAT_3)
                sim.growthNodes.remove(key)
            }
            BlockId.CACTUS, BlockId.SUGAR_CANE, BlockId.BAMBOO, BlockId.KELP -> {
                val maxH = maxColumnHeight(blockId)
                val (topY, height) = columnBounds(x, y, z, blockId)
                val expectedAbove = if (blockId == BlockId.KELP) BlockId.WATER else BlockId.AIR
                if (height >= maxH || !sim.world.inBounds(x, topY + 1, z) || sim.world.getBlock(x, topY + 1, z) != expectedAbove) {
                    sim.growthNodes.remove(key)
                    sim.growthNodes.remove(GrowthNode.packCoord(x, topY, z))
                    return false
                }
                val newY = topY + 1
                sim.world.setBlock(x, newY, z, blockId)
                sim.growthNodes.remove(key)
                sim.growthNodes.remove(GrowthNode.packCoord(x, topY, z))
                if (height + 1 < maxH) {
                    sim.growthNodes[GrowthNode.packCoord(x, newY, z)] = GrowthNode(x, newY, z, blockId, 0f)
                }
                sim.spawnBlockParticles(x + 0.5f, newY + 0.5f, z + 0.5f, TileId.SWATCH_GLOW_GREEN, 6, 0.8f)
                return true
            }
            else -> if (BlockRegistry.isSaplingBlock(blockId)) {
                sim.world.growTree(x, y, z, BlockRegistry.logForSapling(blockId))
                sim.growthNodes.remove(key)
            } else {
                sim.growthNodes.remove(key)
                return false
            }
        }
        sim.spawnBlockParticles(x + 0.5f, y + 0.5f, z + 0.5f, TileId.SWATCH_GLOW_GREEN, 6, 0.8f)
        return true
    }

    fun updateGrowthNodes(dt: Float) {
        if (sim.growthNodes.isEmpty()) return
        val snapshotKeys = sim.growthNodes.keys.toList()
        for (key in snapshotKeys) {
            val node = sim.growthNodes[key] ?: continue
            if (sim.world.getBlock(node.x, node.y, node.z) != node.blockId) {
                sim.growthNodes.remove(key)
                continue
            }
            val isSapling = BlockRegistry.isSaplingBlock(node.blockId)
            val hydrated = !isSapling && (
                sim.world.getBlock(node.x, node.y - 1, node.z) == BlockId.FARMLAND_WET ||
                    sim.world.isNearWater(node.x, node.y, node.z, radius = 3)
                )
            var rateMult = BlockMechanics.growthRateMultiplier(node.blockId, hydrated)
            if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                val spec = com.example.game.core.CddaAgricultureManager.specForBlock(node.blockId)
                if (spec != null) {
                    val fit = com.example.game.core.CddaAgricultureManager.seasonFit(spec, sim.weatherState.season)
                    val plot = sim.cddaAgriculture.get(node.x, node.y - 1, node.z)
                    val moistureMult = if (plot != null) {
                        com.example.game.core.CddaAgricultureManager.moistureGrowthMultiplier(plot.moisture)
                    } else {
                        if (hydrated) 1.0f else 0.5f
                    }
                    val fertilityMult = com.example.game.core.CddaAgricultureManager.fertilityGrowthMultiplier(plot?.fertilityTier ?: 0)
                    rateMult *= fit.growthMult * moistureMult * fertilityMult
                }
            }
            node.age += dt * rateMult
            val threshold = BlockMechanics.growthIntervalSeconds(node.blockId)
            if (node.age >= threshold) {
                node.age -= threshold
                val chance = BlockMechanics.growthSuccessChance(node.blockId, node.failedRolls)
                if (sim.rng.nextFloat() < chance) {
                    if (advanceGrowthOneStep(node.x, node.y, node.z)) {
                        sim.saveDirty = true
                    }
                } else {
                    node.failedRolls++
                    sim.saveDirty = true
                }
            }
        }
    }
}
