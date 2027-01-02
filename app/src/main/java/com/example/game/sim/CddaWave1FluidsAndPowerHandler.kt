package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.CddaPowerGridManager
import com.example.game.core.ContainerCoord
import com.example.game.core.FluidPhase
import com.example.game.core.FluidReactionEvent
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.LimbZone
import com.example.game.core.PowerNodeKind
import com.example.game.core.SkillId
import com.example.game.core.WorldMode
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Tier 3 Wave 1 gameplay handler for:
 * - Per-tile physical fluid pouring, scooping, mopping, thermal phases & chemical reactions
 * - Power grid extension cable linking/cutting & powered appliance actions
 */
internal class CddaWave1FluidsAndPowerHandler(private val sim: GameSimulation) {
    private var hazardDamageAccum = 0f

    private fun isSolidAt(x: Int, y: Int, z: Int): Boolean =
        sim.world.inBounds(x, y, z) && BlockRegistry.isSolid(sim.world.getBlock(x, y, z), sim.worldMode)

    private fun targetFloorCoord(): ContainerCoord {
        val hit = sim.targetHit
        if (hit != null && sim.isBlockWithinCloseReach(hit.x, hit.y, hit.z)) {
            val py = (hit.y + 1).coerceAtLeast(0)
            if (sim.world.inBounds(hit.x, py, hit.z) && !isSolidAt(hit.x, py, hit.z)) {
                return ContainerCoord(hit.x, py, hit.z)
            }
            return ContainerCoord(hit.x, hit.y, hit.z)
        }
        return ContainerCoord(
            floor(sim.playerX).toInt(),
            floor(sim.playerY + 0.05f).toInt(),
            floor(sim.playerZ).toInt(),
        )
    }

    private fun ambientTempAtPlayer(): Float = sim.weatherState.effectiveAirTempC(
        isSheltered = sim.zombieAndStealthSystem.isPlayerSheltered(),
        isUnderground = sim.playerY < 0f,
        nearHeatSource = sim.isNearCampfire(),
    )

    private fun isHeatNear(x: Int, y: Int, z: Int): Boolean {
        for (dx in -1..1) {
            for (dz in -1..1) {
                val bx = x + dx
                val bz = z + dz
                if (!sim.world.inBounds(bx, y, bz)) continue
                val bid = sim.world.getBlock(bx, y, bz)
                if (bid == BlockId.CAMPFIRE || bid == BlockId.WOOD_STOVE || bid == BlockId.FIRE || bid == BlockId.LAVA) {
                    return true
                }
            }
        }
        return false
    }

    fun pourFluidToGround(slotIndex: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val poured = CddaLiquidSystem.drawFluidForPour(sim.slots, slotIndex, maxCharges = 2)
        if (poured == null) {
            sim.showToast("Select a non-empty liquid container or bottle to pour.", 0xFFF59E0B)
            return
        }
        val (fluid, amount) = poured
        val coord = targetFloorCoord()
        val events = sim.cddaPhysicalFluids.pourAt(coord.x, coord.y, coord.z, fluid, amount, ambientTempAtPlayer())
        handleFluidEvents(events)
        if (events.none { it is FluidReactionEvent.ToxicGasCloud }) {
            sim.showToast("Poured $amount ${fluid.label} onto floor.", fluid.accentHex)
        }
        sim.audio.playPickup()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun scoopFluidFromGround() {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val coord = targetFloorCoord()
        val cell = sim.cddaPhysicalFluids.cellAt(coord.x, coord.y, coord.z)
            ?: sim.cddaPhysicalFluids.cellAt(floor(sim.playerX).toInt(), floor(sim.playerY + 0.05f).toInt(), floor(sim.playerZ).toInt())
        if (cell == null) {
            sim.showToast("No fluid puddle here to scoop.", 0xFF94A3B8)
            return
        }
        if (cell.phase == FluidPhase.FROZEN) {
            sim.showToast("${cell.kind.label} is frozen solid — thaw it near heat first.", 0xFF38BDF8)
            return
        }
        val stored = CddaLiquidSystem.depositScoopedFluid(sim.slots, cell.kind, minOf(2, cell.depth))
        if (stored <= 0) {
            sim.showToast("Need an empty compatible vessel or Empty Bottle for ${cell.kind.label}.", 0xFFF59E0B)
            return
        }
        sim.cddaPhysicalFluids.scoopAt(cell.x, cell.y, cell.z, stored)
        sim.showToast("Scooped $stored ${cell.kind.label}.", cell.kind.accentHex)
        sim.audio.playPickup()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun mopFluidTile() {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val coord = targetFloorCoord()
        val removed = sim.cddaPhysicalFluids.mopAt(coord.x, coord.y, coord.z)
            ?: sim.cddaPhysicalFluids.mopAt(floor(sim.playerX).toInt(), floor(sim.playerY + 0.05f).toInt(), floor(sim.playerZ).toInt())
        if (removed == null) {
            sim.showToast("No spill here to mop up.", 0xFF94A3B8)
            return
        }
        sim.showToast("Mopped up ${removed.kind.label} spill.", 0xFF34D399)
        sim.audio.playPickup()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun tickPhysicalFluids(dt: Float) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || dt <= 0f) return
        val report = sim.cddaPhysicalFluids.tick(
            dtSeconds = dt,
            ambientTempC = ambientTempAtPlayer(),
            isSolidBlock = { x, y, z -> isSolidAt(x, y, z) },
            isHeatNear = { x, y, z -> isHeatNear(x, y, z) },
        )
        if (report.events.isNotEmpty()) {
            handleFluidEvents(report.events)
        }
        if (report.changedCellCount > 0) {
            sim.saveDirty = true
        }

        // Contact hazard damage for player standing in Acid or Boiling puddles
        val hazard = sim.cddaPhysicalFluids.contactHazardAt(sim.playerX, sim.playerY, sim.playerZ)
        if (hazard != null) {
            hazardDamageAccum += dt
            if (hazardDamageAccum >= 0.75f) {
                hazardDamageAccum = 0f
                val (cell, dps) = hazard
                val wearingBoots = sim.slots[39].itemId == ItemId.RUBBER_BOOTS
                val wearingHazmat = sim.slots[37].itemId == ItemId.HAZMAT_SUIT || sim.slots[42].itemId == ItemId.HAZMAT_SUIT
                val mit = when {
                    wearingHazmat -> 0.15f
                    wearingBoots -> 0.4f
                    else -> 1.0f
                }
                val dmg = dps * 0.75f * mit
                if (dmg > 0.25f) {
                    val zone = if (sim.rng.nextBoolean()) LimbZone.LEFT_LEG else LimbZone.RIGHT_LEG
                    sim.cddaSurvival.applyLimbDamage(dmg, sim.rng, forcedLimb = zone, bleedChance = 0.05f, heavyBleedChance = 0f, deepBiteChance = 0f)
                    sim.syncScalarHealthFromLimbs()
                    sim.audio.playHurt()
                    val reason = if (cell.kind.isCorrosive) "Acid burns your legs!" else "Boiling ${cell.kind.label} scalds you!"
                    sim.showToast(reason, 0xFFEF4444)
                    if (sim.cddaSurvival.isVitalDead) {
                        sim.physicsSystem.handleCddaPlayerDeath()
                    }
                }
            }
        } else {
            hazardDamageAccum = 0f
        }
    }

    private fun handleFluidEvents(events: List<FluidReactionEvent>) {
        var toastedToxic = false
        var toastedIgnite = false
        for (ev in events) {
            when (ev) {
                is FluidReactionEvent.ToxicGasCloud -> {
                    sim.cddaFireAndSmoke.spawnSmokeCloud(
                        x = ev.x + 0.5f,
                        y = ev.y + 0.5f,
                        z = ev.z + 0.5f,
                        radius = 4.2f,
                        durationSec = 18f,
                        peakDensity = ev.intensity.coerceIn(0.4f, 1.0f),
                    )
                    if (!toastedToxic) {
                        toastedToxic = true
                        sim.showToast("TOXIC GAS CLOUD! Bleach + Ammonia reacted!", 0xFFEF4444)
                        sim.audio.playHurt()
                    }
                }
                is FluidReactionEvent.IgnitedPuddle -> {
                    if (sim.world.inBounds(ev.x, ev.y, ev.z) && !isSolidAt(ev.x, ev.y, ev.z)) {
                        sim.world.setBlock(ev.x, ev.y, ev.z, BlockId.FIRE)
                        sim.cddaFireAndSmoke.ignite(ev.x, ev.y, ev.z, BlockId.CAMPFIRE, durationSeconds = 10f)
                    }
                    if (!toastedIgnite) {
                        toastedIgnite = true
                        sim.showToast("${ev.kind.label} puddle ignited!", 0xFFF59E0B)
                    }
                }
                is FluidReactionEvent.BoiledPurified -> {
                    sim.showToast("Boiling purified murky water into Clean Water!", 0xFF38BDF8)
                }
                is FluidReactionEvent.AcidEtch -> Unit
                is FluidReactionEvent.SteamBurst -> Unit
            }
        }
    }

    fun linkPowerCable(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val coord = ContainerCoord(x, y, z)
        if (sim.cddaPowerGrid.nodeAt(x, y, z) == null) {
            sim.showToast("No power node at this location.", 0xFFF59E0B)
            return
        }
        val pending = sim.pendingPowerCableSource
        if (pending == null) {
            if (InventoryOps.countOf(sim.slots, ItemId.ITEM_EXTENSION_CABLE) <= 0) {
                sim.showToast("Need an Extension Cable in inventory to bridge power nodes.", 0xFFF59E0B)
                return
            }
            sim.pendingPowerCableSource = coord
            sim.audio.playLeverClick()
            sim.showToast("Cable anchor set (${x}, ${z}) — inspect another power node to link!", 0xFF22D3EE)
            sim.pushHudSnapshot()
            return
        }
        if (pending == coord) {
            sim.pendingPowerCableSource = null
            sim.showToast("Cable linking cancelled.", 0xFF94A3B8)
            sim.pushHudSnapshot()
            return
        }
        val cableIdx = (0 until 36).firstOrNull { sim.slots[it].itemId == ItemId.ITEM_EXTENSION_CABLE && sim.slots[it].count > 0 }
        if (cableIdx == null) {
            sim.pendingPowerCableSource = null
            sim.showToast("Need an Extension Cable to complete link.", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val linked = sim.cddaPowerGrid.linkCable(pending, coord)
        if (!linked) {
            sim.showToast("Cannot link cable (already linked or farther than ${CddaPowerGridManager.MAX_CABLE_LENGTH} tiles).", 0xFFF59E0B)
            sim.pendingPowerCableSource = null
            sim.pushHudSnapshot()
            return
        }
        val s = sim.slots[cableIdx]
        sim.slots[cableIdx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
        sim.pendingPowerCableSource = null
        sim.syncWorklightLighting()
        sim.audio.playPlace()
        sim.showToast("Extension cable linked! Distant power clusters bridged.", 0xFF22D3EE)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun cutPowerCables(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val removed = sim.cddaPowerGrid.unlinkCablesAt(ContainerCoord(x, y, z))
        if (removed <= 0) {
            sim.showToast("No extension cables connected to this unit.", 0xFF94A3B8)
            return
        }
        val added = InventoryOps.addItem(sim.slots, ItemId.ITEM_EXTENSION_CABLE, removed)
        if (added < removed) {
            sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, ItemId.ITEM_EXTENSION_CABLE, removed - added)
        }
        sim.pendingPowerCableSource = null
        sim.syncWorklightLighting()
        sim.audio.playLeverClick()
        sim.showToast("Cut $removed extension cable(s) and salvaged.", 0xFFF59E0B)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun usePowerAppliance(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the appliance")
            return
        }
        val node = sim.cddaPowerGrid.nodeAt(x, y, z) ?: return
        val snap = sim.cddaPowerGrid.clusterSnapshotFor(x, y, z, sim.dayTime, sim.weatherState.solarMultiplier())
        if (snap == null || !snap.isPowered) {
            sim.showToast("${node.kind.label} has no grid power!", 0xFFF59E0B)
            return
        }
        when (node.kind) {
            PowerNodeKind.ELECTRIC_OVEN -> {
                val rawBeef = (0 until 36).firstOrNull { sim.slots[it].itemId == ItemId.RAW_BEEF && sim.slots[it].count > 0 }
                val rawPork = (0 until 36).firstOrNull { sim.slots[it].itemId == ItemId.RAW_PORK && sim.slots[it].count > 0 }
                val slotIdx = rawBeef ?: rawPork
                if (slotIdx != null) {
                    val outId = if (rawBeef != null) ItemId.COOKED_BEEF else ItemId.COOKED_PORK
                    val s = sim.slots[slotIdx]
                    sim.slots[slotIdx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                    InventoryOps.addItem(sim.slots, outId, 1)
                    sim.adjustSkillXp(SkillId.FOOD_HANDLING, 12, announce = false)
                    sim.audio.playPickup()
                    sim.showToast("Electric Oven cooked ${ItemRegistry.nameOf(outId)}!", 0xFF34D399)
                } else {
                    val boiled = CddaLiquidSystem.deductMurkyWaterCharges(sim.slots, maxCharges = 2)
                    if (boiled <= 0) {
                        sim.showToast("Bring Raw Meat or Murky Water for the Electric Oven.", 0xFF94A3B8)
                        return
                    }
                    CddaLiquidSystem.depositCleanWaterCharges(sim.slots, boiled)
                    sim.audio.playPickup()
                    sim.showToast("Electric Oven boiled $boiled Murky Water into Clean Water!", 0xFF38BDF8)
                }
            }
            PowerNodeKind.DEHYDRATOR -> {
                val rawIdx = (0 until 36).firstOrNull {
                    val id = sim.slots[it].itemId
                    sim.slots[it].count > 0 && (id == ItemId.RAW_BEEF || id == ItemId.RAW_PORK || id == ItemId.WILD_BERRIES)
                }
                if (rawIdx == null) {
                    sim.showToast("Need Raw Meat or Wild Berries to dehydrate.", 0xFF94A3B8)
                    return
                }
                val s = sim.slots[rawIdx]
                val outId = if (s.itemId == ItemId.WILD_BERRIES) ItemId.DRIED_BERRIES else ItemId.COOKED_RATION
                sim.slots[rawIdx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                InventoryOps.addItem(sim.slots, outId, 1)
                sim.adjustSkillXp(SkillId.FOOD_HANDLING, 10, announce = false)
                sim.audio.playPickup()
                sim.showToast("Dehydrator produced ${ItemRegistry.nameOf(outId)}!", 0xFFF59E0B)
            }
            PowerNodeKind.WATER_HEATER -> {
                val taken = CddaLiquidSystem.deductMurkyWaterCharges(sim.slots, maxCharges = 4)
                if (taken <= 0) {
                    sim.showToast("No Murky Water carried to purify.", 0xFF94A3B8)
                    return
                }
                CddaLiquidSystem.depositCleanWaterCharges(sim.slots, taken)
                sim.audio.playPickup()
                sim.showToast("Water Heater purified $taken water charge(s)!", 0xFF38BDF8)
            }
            PowerNodeKind.WELDING_RIG -> {
                val metalIdx = (0 until 36).firstOrNull {
                    val s = sim.slots[it]
                    !s.isEmpty && s.durability > 0 && s.durability < 100 && !CddaLiquidSystem.isLiquidContainerOrBottle(s.itemId)
                }
                if (metalIdx == null) {
                    sim.showToast("No damaged tool or gear found to weld-repair.", 0xFF94A3B8)
                    return
                }
                val s = sim.slots[metalIdx]
                val nextDur = (s.durability + 30).coerceAtMost(100)
                sim.slots[metalIdx] = s.copy(durability = nextDur)
                sim.adjustSkillXp(SkillId.FABRICATION, 16, announce = false)
                sim.audio.playLevelUp()
                sim.showToast("Welded ${ItemRegistry.nameOf(s.itemId)} -> ${nextDur.roundToInt()}%!", 0xFF22D3EE)
            }
            else -> return
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun Int.roundToInt(): Int = this
}
