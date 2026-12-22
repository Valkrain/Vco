package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid

/**
 * Owns farmland tilling, hydration, dry-out reversion, jump trampling, unified plant/tree/column
 * growth (including 33% single-step Bone Meal), and fire ignition, burn-out, and safe spread.
 */
internal class FarmingAndFireSystem(private val sim: GameSimulation) {
    private var farmlandTickTimer = 0f
    private var fireSpreadAccum = 0f

    fun resetTimers() {
        farmlandTickTimer = 0f
        fireSpreadAccum = 0f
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
        val trackedSnapshot = sim.farmlandTiles.toList()
        for (packed in trackedSnapshot) {
            val wx = GrowthNode.unpackX(packed)
            val wy = GrowthNode.unpackY(packed)
            val wz = GrowthNode.unpackZ(packed)
            val block = sim.world.getBlock(wx, wy, wz)
            if (block != BlockId.FARMLAND && block != BlockId.FARMLAND_WET) {
                sim.farmlandTiles.remove(packed)
                sim.dryFarmlandTimers.remove(packed)
                continue
            }
            val above = sim.world.getBlock(wx, wy + 1, wz)
            if (BlockRegistry.isSolid(above)) {
                sim.world.setBlock(wx, wy, wz, BlockId.DIRT)
                changed = true
                continue
            }
            if (sim.world.isNearWater(wx, wy, wz, radius = 3)) {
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

    private fun isProtectedFromFire(x: Int, y: Int, z: Int): Boolean {
        if (x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) return true
        val b = sim.world.getBlock(x, y, z)
        return b == BlockId.BEDROCK ||
            b == BlockId.ALTAR_PEDESTAL ||
            b == BlockId.PORTAL_FRAME ||
            b == BlockId.PORTAL_VORTEX ||
            b == BlockId.DRAGON_EGG
    }

    fun updateFire(dt: Float) {
        if (sim.activeFireTimers.isEmpty()) {
            fireSpreadAccum = 0f
            return
        }
        var changed = false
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
                val nextAge = (sim.activeFireTimers[packed] ?: 0f) + dt
                if (nextAge >= GameSimulation.FIRE_BURNOUT_SECONDS) {
                    sim.world.setBlock(fx, fy, fz, BlockId.AIR)
                    changed = true
                } else {
                    sim.activeFireTimers[packed] = nextAge
                }
            }
        }

        fireSpreadAccum += dt
        if (fireSpreadAccum >= 2.5f) {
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
                for (dir in spreadDirs) {
                    if (sim.activeFireTimers.size >= GameSimulation.MAX_TRACKED_FIRE) break
                    val nx = fx + dir[0]
                    val ny = fy + dir[1]
                    val nz = fz + dir[2]
                    if (!sim.world.inBounds(nx, ny, nz) || isProtectedFromFire(nx, ny, nz)) continue
                    val nb = sim.world.getBlock(nx, ny, nz)
                    if (!BlockRegistry.isFlammableBlock(nb)) continue
                    if (sim.rng.nextFloat() >= 0.22f) continue
                    if (sim.world.inBounds(nx, ny + 1, nz) && sim.world.getBlock(nx, ny + 1, nz) == BlockId.AIR) {
                        sim.world.setBlock(nx, ny + 1, nz, BlockId.FIRE)
                        changed = true
                    } else {
                        sim.growthNodes.remove(GrowthNode.packCoord(nx, ny, nz))
                        sim.world.setBlock(nx, ny, nz, BlockId.FIRE)
                        changed = true
                    }
                    break
                }
            }
        }
        if (changed) sim.saveDirty = true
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
            node.age += dt * BlockMechanics.growthRateMultiplier(node.blockId, hydrated)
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
