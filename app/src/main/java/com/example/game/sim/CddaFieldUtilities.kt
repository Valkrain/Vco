package com.example.game.sim

import com.example.game.core.BlockRegistry
import com.example.game.core.CddaInventoryControls
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProficiencyId
import com.example.game.core.RecipeIngredient
import com.example.game.core.SkillId
import com.example.game.core.TileId
import com.example.game.core.WorldMode
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Interactive handlers for CDDA craftable field utilities:
 * - Signal Radio: battery-powered hostile/sector scanner with noise pulse
 * - Camp Flare: ignitable distraction decoy that lures nearby zombies away
 * - Field Repair Kit: restores durability on the most worn tool or melee weapon
 * - Sewing Kit: reusable field tailoring tool that stitches Cloth Rags into Bandages or Fabric Patches
 */
internal object CddaFieldUtilities {
    private const val RADIO_BATTERY_COST = 15
    private const val RADIO_SCAN_RADIUS = 40f

    fun isFieldUtility(itemId: Int): Boolean =
        itemId == ItemId.SIGNAL_RADIO ||
            itemId == ItemId.CAMP_FLARE ||
            itemId == ItemId.REPAIR_KIT ||
            itemId == ItemId.SEWING_KIT

    /**
     * Attempts to use a CDDA field utility from [slotIndex].
     * Returns true if [itemId] was recognized as a field utility (even if it rejected with feedback).
     */
    fun tryUse(sim: GameSimulation, itemId: Int, slotIndex: Int): Boolean {
        if (slotIndex !in sim.slots.indices) return false
        return when (itemId) {
            ItemId.SIGNAL_RADIO -> {
                useSignalRadio(sim, slotIndex)
                true
            }
            ItemId.CAMP_FLARE -> {
                useCampFlare(sim, slotIndex)
                true
            }
            ItemId.REPAIR_KIT -> {
                useRepairKit(sim, slotIndex)
                true
            }
            ItemId.SEWING_KIT -> {
                useSewingKit(sim, slotIndex)
                true
            }
            else -> false
        }
    }

    private fun useSignalRadio(sim: GameSimulation, slotIndex: Int) {
        val slot = sim.slots[slotIndex]
        if (slot.itemId != ItemId.SIGNAL_RADIO || slot.count <= 0) return
        val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        if (isCdda && slot.durability < RADIO_BATTERY_COST) {
            sim.showToast("Signal Radio battery low — reload in Pack!", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val nextDur = if (isCdda) (slot.durability - RADIO_BATTERY_COST).coerceAtLeast(0) else slot.durability
        if (isCdda) {
            sim.slots[slotIndex] = slot.copy(durability = nextDur)
        }

        // Scan nearby active zombies within 40m
        var nearbyCount = 0
        var nearestDist = Float.MAX_VALUE
        for (z in sim.zombieAndStealthSystem.zombies) {
            val dx = z.x - sim.playerX
            val dz = z.z - sim.playerZ
            val d = sqrt(dx * dx + dz * dz)
            if (d <= RADIO_SCAN_RADIUS) {
                nearbyCount++
                if (d < nearestDist) nearestDist = d
            }
        }
        val windDir = cardinalFromRadians(sim.zombieAndStealthSystem.windAngleRad)
        val batPct = nextDur.coerceIn(0, 100)
        val msg = if (nearbyCount > 0) {
            "Radio: $nearbyCount hostile${if (nearbyCount == 1) "" else "s"} (nearest ${nearestDist.roundToInt()}m), wind $windDir — Bat $batPct%"
        } else {
            val day = sim.zombieAndStealthSystem.currentEvolutionDay()
            "Radio: Sector clear (${RADIO_SCAN_RADIUS.toInt()}m), Day $day, wind $windDir — Bat $batPct%"
        }

        sim.shockwaves.add(
            ShockwaveRing(
                x = sim.playerX,
                y = (sim.playerY + 0.9f).coerceAtLeast(0.2f),
                z = sim.playerZ,
                radius = 0.35f,
                maxRadius = 5.5f,
                damage = 0f,
                hitPlayer = false,
                colorR = 0.22f,
                colorG = 0.85f,
                colorB = 0.96f,
            ),
        )
        sim.zombieAndStealthSystem.emitNoise(sim.playerX, sim.playerY + 0.9f, sim.playerZ, 32f)
        sim.adjustSkillXp(SkillId.ELECTRONICS, 14, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.WIRING, 10, announce = false)
        if (isCdda) {
            sim.advanceCddaTime(
                CddaMovementAndTime.actionSeconds(CddaMovementAndTime.COST_USE_MEDICAL, sim.cddaSpeed),
            )
        }
        sim.swingProgress = 1f
        sim.audio.playPickup()
        sim.showToast(msg, 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun useCampFlare(sim: GameSimulation, slotIndex: Int) {
        val slot = sim.slots[slotIndex]
        if (slot.itemId != ItemId.CAMP_FLARE || slot.count <= 0) return

        // Project a decoy landing spot ~9 blocks ahead along player facing
        val yawRad = Math.toRadians(sim.yaw.toDouble())
        val dirX = sin(yawRad).toFloat()
        val dirZ = -cos(yawRad).toFloat()
        val rawX = sim.playerX + dirX * 9.0f
        val rawZ = sim.playerZ + dirZ * 9.0f
        val fx = rawX
        val fz = rawZ
        val bx = floor(fx).toInt()
        val bz = floor(fz).toInt()
        var fy = sim.playerY
        val baseY = floor(sim.playerY).toInt()
        for (y in (baseY + 3) downTo (baseY - 4)) {
            if (sim.world.inBounds(bx, y, bz) && BlockRegistry.isSolid(sim.world.getBlock(bx, y, bz))) {
                fy = (y + 1).toFloat()
                break
            }
        }

        consumeOneAt(sim, slotIndex)
        spawnActiveCampFlare(sim, fx, fy, fz)
        sim.shockwaves.add(
            ShockwaveRing(
                x = fx,
                y = fy + 0.2f,
                z = fz,
                radius = 0.25f,
                maxRadius = 4.2f,
                damage = 0f,
                hitPlayer = false,
                colorR = 0.98f,
                colorG = 0.36f,
                colorB = 0.20f,
            ),
        )
        sim.spawnBlockParticles(fx, fy + 0.35f, fz, TileId.SWATCH_FIRE, 14, 1.0f)
        sim.zombieAndStealthSystem.emitNoise(fx, fy + 0.3f, fz, 68f)
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            sim.cddaSurvival.weariness = (sim.cddaSurvival.weariness - 4f).coerceAtLeast(0f)
            sim.advanceCddaTime(
                CddaMovementAndTime.actionSeconds(CddaMovementAndTime.COST_EAT_FOOD, sim.cddaSpeed),
            )
            sim.refreshCddaMovementStats()
        }
        sim.adjustSkillXp(SkillId.SURVIVAL, 10, announce = false)
        sim.adjustSkillXp(SkillId.THROWING, 6, announce = false)
        sim.swingProgress = 1f
        sim.audio.playPickup()
        sim.showToast("Camp Flare burning (45s) — hostiles lured to light!", 0xFFFB7185)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private const val MAX_ACTIVE_FLARES = 6
    private const val FLARE_BURN_SECONDS = 45f
    private const val FLARE_NOISE_INTERVAL = 2.6f

    internal fun spawnActiveCampFlare(sim: GameSimulation, x: Float, y: Float, z: Float) {
        if (sim.activeCampFlares.size >= MAX_ACTIVE_FLARES) {
            val old = sim.activeCampFlares.removeAt(0)
            old.lightCoord?.let { c ->
                com.example.game.core.VoxelLightEngine.refreshSourceAt(sim.world, c.x, c.y, c.z, 12, 0)
            }
        }
        val lx = floor(x).toInt()
        val ly = floor(y).toInt()
        val lz = floor(z).toInt()
        val lightCoord = if (sim.world.inBounds(lx, ly, lz)) {
            com.example.game.core.ContainerCoord(lx, ly, lz).also {
                com.example.game.core.VoxelLightEngine.refreshSourceAt(sim.world, it.x, it.y, it.z, 0, 12)
            }
        } else null
        sim.activeCampFlares.add(
            ActiveCampFlare(
                x = x,
                y = y,
                z = z,
                remainingSeconds = FLARE_BURN_SECONDS,
                maxSeconds = FLARE_BURN_SECONDS,
                noisePulseCooldown = FLARE_NOISE_INTERVAL,
                fxCooldown = 0.25f,
                lightCoord = lightCoord,
            ),
        )
    }

    fun tickCampFlares(sim: GameSimulation, dt: Float) {
        if (dt <= 0f || sim.activeCampFlares.isEmpty()) return
        val windX = cos(sim.zombieAndStealthSystem.windAngleRad)
        val windZ = sin(sim.zombieAndStealthSystem.windAngleRad)
        var i = sim.activeCampFlares.size - 1
        while (i >= 0) {
            val f = sim.activeCampFlares[i]
            f.remainingSeconds -= dt
            if (f.remainingSeconds <= 0f) {
                f.lightCoord?.let { c ->
                    com.example.game.core.VoxelLightEngine.refreshSourceAt(sim.world, c.x, c.y, c.z, 12, 0)
                }
                sim.activeCampFlares.removeAt(i)
            } else {
                f.noisePulseCooldown -= dt
                if (f.noisePulseCooldown <= 0f) {
                    f.noisePulseCooldown = FLARE_NOISE_INTERVAL
                    sim.zombieAndStealthSystem.emitNoise(f.x, f.y + 0.3f, f.z, 62f)
                }
                f.fxCooldown -= dt
                if (f.fxCooldown <= 0f) {
                    f.fxCooldown = 0.32f
                    sim.spawnBlockParticles(f.x, f.y + 0.26f, f.z, TileId.SWATCH_FIRE, 2, 1.0f)
                    sim.progressionAndLootSystem.spawnSmokePlume(f.x, f.y + 0.34f, f.z, windX, windZ, count = 1, scale = 0.72f)
                }
            }
            i--
        }
    }

    fun clearCampFlares(sim: GameSimulation) {
        for (f in sim.activeCampFlares) {
            f.lightCoord?.let { c ->
                com.example.game.core.VoxelLightEngine.refreshSourceAt(sim.world, c.x, c.y, c.z, 12, 0)
            }
        }
        sim.activeCampFlares.clear()
    }

    data class RepairTargetOption(
        val slotIndex: Int,
        val itemId: Int,
        val name: String,
        val currentDur: Int,
        val maxDur: Int,
        val restoredAmt: Int,
        val projectedDur: Int,
    )

    data class GarmentMendOption(
        val slotIndex: Int,
        val itemId: Int,
        val name: String,
        val currentDur: Int,
        val maxDur: Int,
        val isWorn: Boolean,
    )

    fun repairRestoreFraction(skills: com.example.game.core.PlayerSkills): Float {
        val fabLv = skills.getLevel(SkillId.FABRICATION)
        val tailLv = skills.getLevel(SkillId.TAILORING)
        return (0.50f + (fabLv + tailLv) * 0.04f).coerceIn(0.50f, 1.0f)
    }

    fun listRepairTargets(
        slots: List<InventorySlot>,
        skills: com.example.game.core.PlayerSkills,
    ): List<RepairTargetOption> {
        val restoreFrac = repairRestoreFraction(skills)
        val out = ArrayList<RepairTargetOption>()
        val limit = minOf(36, slots.size)
        for (i in 0 until limit) {
            val s = slots[i]
            if (s.isEmpty) continue
            if (CddaInventoryControls.loadedGearSpecFor(s.itemId) != null) continue
            val def = ItemRegistry.get(s.itemId) ?: continue
            val maxDur = def.toolTier.durability
            if (maxDur <= 0) continue
            if (s.durability in 1 until maxDur) {
                val restoredAmt = (maxDur * restoreFrac).roundToInt().coerceAtLeast(1)
                val projected = (s.durability + restoredAmt).coerceAtMost(maxDur)
                out += RepairTargetOption(i, s.itemId, def.name, s.durability, maxDur, restoredAmt, projected)
            }
        }
        return out
    }

    fun listDamagedGarments(slots: List<InventorySlot>): List<GarmentMendOption> {
        val out = ArrayList<GarmentMendOption>()
        for (i in slots.indices) {
            val s = slots[i]
            if (s.isEmpty) continue
            if (com.example.game.core.CddaClothingAndArmor.specFor(s.itemId) == null) continue
            val maxDur = com.example.game.core.CddaClothingAndArmor.maxDurabilityFor(s)
            val curDur = com.example.game.core.CddaClothingAndArmor.currentDurabilityFor(s)
            if (curDur < maxDur || com.example.game.core.CddaClothingAndArmor.isShredded(s)) {
                out += GarmentMendOption(
                    slotIndex = i,
                    itemId = s.itemId,
                    name = ItemRegistry.nameOf(s.itemId),
                    currentDur = curDur,
                    maxDur = maxDur,
                    isWorn = i >= 36,
                )
            }
        }
        return out
    }

    private fun useRepairKit(sim: GameSimulation, slotIndex: Int) {
        val slot = sim.slots[slotIndex]
        if (slot.itemId != ItemId.REPAIR_KIT || slot.count <= 0) return

        val targets = listRepairTargets(sim.slots.toList(), sim.skills)
        val best = targets.minByOrNull { it.currentDur.toFloat() / it.maxDur.toFloat() }
        if (best == null) {
            sim.showToast("All tools & weapons are already in good shape", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        useRepairKitOnSlot(sim, slotIndex, best.slotIndex)
    }

    fun useRepairKitOnSlot(sim: GameSimulation, kitSlotIndex: Int, targetSlotIndex: Int): Boolean {
        if (kitSlotIndex !in sim.slots.indices || targetSlotIndex !in 0 until 36) return false
        val kit = sim.slots[kitSlotIndex]
        if (kit.itemId != ItemId.REPAIR_KIT || kit.count <= 0) return false
        val target = sim.slots[targetSlotIndex]
        if (target.isEmpty || CddaInventoryControls.loadedGearSpecFor(target.itemId) != null) {
            sim.showToast("That item cannot be repaired with a Repair Kit", 0xFFF59E0B)
            return false
        }
        val def = ItemRegistry.get(target.itemId) ?: return false
        val maxDur = def.toolTier.durability
        if (maxDur <= 0 || target.durability !in 1 until maxDur) {
            sim.showToast("${def.name} does not need repair", 0xFFF59E0B)
            return false
        }

        val restoreFrac = repairRestoreFraction(sim.skills)
        val restoredAmt = (maxDur * restoreFrac).roundToInt().coerceAtLeast(1)
        val nextDur = (target.durability + restoredAmt).coerceAtMost(maxDur)
        sim.slots[targetSlotIndex] = target.copy(durability = nextDur)

        consumeOneAt(sim, kitSlotIndex)
        sim.adjustSkillXp(SkillId.FABRICATION, 14, announce = false)
        sim.adjustSkillXp(SkillId.TAILORING, 10, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.REPAIRING_FABRICS, 12, announce = false)
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            sim.advanceCddaTime(
                CddaMovementAndTime.actionSeconds(CddaMovementAndTime.COST_USE_MEDICAL, sim.cddaSpeed),
            )
            sim.refreshCddaMovementStats()
        }
        sim.swingProgress = 1f
        sim.audio.playPlace()
        sim.showToast("Repaired ${def.name} ($nextDur/$maxDur)", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    private fun useSewingKit(sim: GameSimulation, slotIndex: Int) {
        val makeBandage = sim.cddaSurvival.hasActiveBleeding ||
            InventoryOps.countOf(sim.slots, ItemId.BANDAGE) < 2
        val choice = if (makeBandage) {
            com.example.game.core.SewingKitChoice.BANDAGE
        } else {
            com.example.game.core.SewingKitChoice.FABRIC_PATCH
        }
        useSewingKitChoice(sim, slotIndex, choice, targetGarmentSlotIndex = -1)
    }

    fun useSewingKitChoice(
        sim: GameSimulation,
        kitSlotIndex: Int,
        choice: com.example.game.core.SewingKitChoice,
        targetGarmentSlotIndex: Int = -1,
    ): Boolean {
        if (kitSlotIndex !in sim.slots.indices) return false
        val slot = sim.slots[kitSlotIndex]
        if (slot.itemId != ItemId.SEWING_KIT || slot.count <= 0) return false

        if (choice == com.example.game.core.SewingKitChoice.MEND_GARMENT) {
            if (targetGarmentSlotIndex !in sim.slots.indices) return false
            val garment = sim.slots[targetGarmentSlotIndex]
            if (garment.isEmpty || com.example.game.core.CddaClothingAndArmor.specFor(garment.itemId) == null) {
                sim.showToast("Select a damaged garment to mend", 0xFFF59E0B)
                return false
            }
            val started = sim.progressionAndLootSystem.startRepairGarment(targetGarmentSlotIndex)
            if (started) sim.pushHudSnapshot()
            return started
        }

        val ragsAvailable = InventoryOps.countOf(sim.slots, ItemId.CLOTH_RAG)
        if (ragsAvailable < 2) {
            sim.showToast("Need 2 Cloth Rags to stitch a Bandage or Fabric Patch", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        val outputId = when (choice) {
            com.example.game.core.SewingKitChoice.BANDAGE -> ItemId.BANDAGE
            com.example.game.core.SewingKitChoice.FABRIC_PATCH -> ItemId.FABRIC_PATCH
            com.example.game.core.SewingKitChoice.MEND_GARMENT -> return false
        }
        val outputName = ItemRegistry.nameOf(outputId)

        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2)))) {
            sim.showToast("Need 2 Cloth Rags to stitch", 0xFFF59E0B)
            return false
        }
        val added = sim.addCddaItem(outputId, 1)
        if (added <= 0) {
            // Refund cloth rags if pockets/inventory are completely full
            InventoryOps.addItem(sim.slots, ItemId.CLOTH_RAG, 2)
            sim.showToast("Pack full — cannot hold stitched $outputName", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }

        sim.adjustSkillXp(SkillId.TAILORING, 12, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.SEWING, 10, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.REPAIRING_FABRICS, 8, announce = false)
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            sim.advanceCddaTime(
                CddaMovementAndTime.actionSeconds(CddaMovementAndTime.COST_USE_MEDICAL, sim.cddaSpeed),
            )
            sim.refreshCddaMovementStats()
        }
        sim.swingProgress = 1f
        sim.audio.playPickup()
        sim.showToast("Stitched 1x $outputName from 2 Cloth Rags", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    private fun consumeOneAt(sim: GameSimulation, slotIndex: Int) {
        val s = sim.slots[slotIndex]
        val nc = s.count - 1
        sim.slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
    }

    private fun cardinalFromRadians(rad: Float): String {
        val deg = ((Math.toDegrees(rad.toDouble()) % 360.0) + 360.0) % 360.0
        val dirs = arrayOf("E", "SE", "S", "SW", "W", "NW", "N", "NE")
        val idx = ((deg + 22.5) / 45.0).toInt() % 8
        return dirs[idx]
    }
}
