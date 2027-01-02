package com.example.game.sim

import com.example.game.core.BionicId
import com.example.game.core.BionicMode
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaTrapKind
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.MutationLine
import com.example.game.core.PowerNodeKind
import com.example.game.core.SkillId
import com.example.game.core.WorldMode
import kotlin.math.roundToInt

/**
 * Handles Cataclysm Tier 3B gameplay commands:
 * - Bionics (CBM) Autodoc surgery install, toggle, active trigger, and uninstall
 * - Mutagen, targeted Serum, and Purifier injections
 * - Trap disarming / re-arming
 * - Power Grid generator refueling and Charging Station energy transfer
 */
internal class CddaTier3BHandler(private val sim: GameSimulation) {

    fun handleInstallBionic(slotIndex: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (slotIndex !in sim.slots.indices) return
        val slot = sim.slots[slotIndex]
        if (slot.isEmpty) return
        val bionic = BionicId.fromItemId(slot.itemId) ?: run {
            sim.showToast("Select a valid CBM canister to install.", 0xFFF59E0B)
            return
        }
        if (sim.cddaBionics.isInstalled(bionic)) {
            sim.showToast("${bionic.label} is already installed.", 0xFF94A3B8)
            return
        }
        val installLight = sim.computeAmbientLightReading()
        if (installLight.blocksComplexTasks) {
            sim.showToast(installLight.blockedReason("install ${bionic.label}"), 0xFFEF4444)
            return
        }

        val hasAnesthetic = InventoryOps.countOf(sim.slots, ItemId.ANESTHETIC_KIT) > 0
        val nearAutodoc = sim.cddaPowerGrid.isAutodocPoweredNear(
            sim.playerX, sim.playerY, sim.playerZ, sim.dayTime, sim.weatherState.solarMultiplier(),
        )
        val preview = sim.cddaBionics.previewInstall(
            bionic = bionic,
            hasAnesthetic = hasAnesthetic,
            nearPoweredAutodoc = nearAutodoc,
            electronicsLevel = sim.skills.getLevel(SkillId.ELECTRONICS),
            healthCareLevel = sim.skills.getLevel(SkillId.HEALTH_CARE),
        )
        val outcome = sim.cddaBionics.resolveInstall(preview, sim.rng)

        // Consume CBM canister and anesthetic (if present/used)
        consumeSlotOne(slotIndex)
        if (outcome.consumedAnesthetic) {
            consumeOneItem(ItemId.ANESTHETIC_KIT)
        }

        if (outcome.painAdded > 0f) {
            sim.cddaSurvival.pain = (sim.cddaSurvival.pain + outcome.painAdded)
                .coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_PAIN)
        }
        if (outcome.limbDamage > 0f) {
            sim.cddaSurvival.applyLimbDamage(
                rawDamage = outcome.limbDamage,
                rng = sim.rng,
                forcedLimb = LimbZone.TORSO,
                bleedChance = 0.55f,
                heavyBleedChance = 0.2f,
                deepBiteChance = 0f,
            )
            sim.syncScalarHealthFromLimbs()
            if (sim.cddaSurvival.isVitalDead) {
                sim.physicsSystem.handleCddaPlayerDeath()
            }
        }

        sim.advanceCddaTime(preview.durationSeconds)
        sim.adjustSkillXp(SkillId.HEALTH_CARE, if (outcome.succeeded) 35 else 15)
        sim.adjustSkillXp(SkillId.ELECTRONICS, if (outcome.succeeded) 25 else 10)

        if (outcome.succeeded) {
            sim.audio.playLevelUp()
            val unlocked = sim.worldUnlockLedger.unlockBionic(bionic)
            val msg = if (unlocked) {
                "${outcome.message} World Unlock added!"
            } else {
                outcome.message
            }
            sim.showToast(msg, bionic.accentHex)
        } else {
            sim.audio.playHurt()
            sim.screenShake = 0.45f
            sim.showToast(outcome.message, 0xFFEF4444)
        }
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleToggleBionic(id: BionicId) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.cddaBionics.isInstalled(id)) return
        if (id.mode != BionicMode.TOGGLE) return
        val wasOn = sim.cddaBionics.isActive(id)
        if (!sim.cddaBionics.toggle(id)) {
            sim.showToast("Insufficient bionic power to activate ${id.label}.", 0xFFF59E0B)
            return
        }
        sim.audio.playLeverClick()
        val stateLabel = if (!wasOn) "ON" else "OFF"
        sim.showToast("${id.label}: $stateLabel", if (!wasOn) id.accentHex else 0xFF94A3B8)
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleActivateBionic(id: BionicId) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.cddaBionics.isInstalled(id) || id.mode != BionicMode.ACTIVE) return

        when (id) {
            BionicId.PAINKILLER -> {
                if (!sim.cddaBionics.consume(id.powerCostKj)) {
                    sim.showToast("Need ${id.powerCostKj.roundToInt()} kJ for ${id.label}.", 0xFFF59E0B)
                    return
                }
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - 40f).coerceAtLeast(0f)
                sim.audio.playPickup()
                sim.showToast("Neural Pain Damper: -40 pain.", id.accentHex)
            }
            BionicId.METABOLIC -> {
                if (sim.hunger < 3.5f) {
                    sim.showToast("Too hungry to run Metabolic Interchange.", 0xFFF59E0B)
                    return
                }
                val gained = sim.cddaBionics.charge(60f)
                if (gained <= 0.1f) {
                    sim.showToast("Bionic capacitor already full.", 0xFF94A3B8)
                    return
                }
                sim.hunger = (sim.hunger - 3.0f).coerceAtLeast(0f)
                sim.audio.playPickup()
                sim.showToast("Metabolic Interchange: +${gained.roundToInt()} kJ.", id.accentHex)
            }
            BionicId.ADRENALINE -> {
                if (!sim.cddaBionics.consume(id.powerCostKj)) {
                    sim.showToast("Need ${id.powerCostKj.roundToInt()} kJ for ${id.label}.", 0xFFF59E0B)
                    return
                }
                sim.cddaBionics.adrenalineTimerSec = com.example.game.core.CddaBionicState.ADRENALINE_DURATION_SEC
                sim.stamina = (sim.stamina + 65f).coerceAtMost(sim.maxStamina)
                sim.audio.playLevelUp()
                sim.showToast("Adrenaline Surge! +65 Stamina, +2 STR/DEX (12s).", id.accentHex)
            }
            BionicId.BLOOD_FILTER -> {
                if (!sim.cddaBionics.consume(id.powerCostKj)) {
                    sim.showToast("Need ${id.powerCostKj.roundToInt()} kJ for ${id.label}.", 0xFFF59E0B)
                    return
                }
                sim.poisonTimer = 0f
                sim.cddaSurvival.systemicInfection = (sim.cddaSurvival.systemicInfection - 45f).coerceAtLeast(0f)
                sim.audio.playPickup()
                sim.showToast("Renal Blood Filter purged toxins & infection.", id.accentHex)
            }
            else -> return
        }
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleUninstallBionic(id: BionicId) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.cddaBionics.uninstall(id)) return
        val added = InventoryOps.addItem(sim.slots, id.itemId, 1)
        if (added < 1) {
            sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, id.itemId, 1)
        }
        sim.audio.playLeverClick()
        sim.showToast("Uninstalled ${id.label}.", 0xFF94A3B8)
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleInjectMutagenItem(slotIndex: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (slotIndex !in sim.slots.indices) return
        val slot = sim.slots[slotIndex]
        if (slot.isEmpty) return

        val outcome = when (slot.itemId) {
            ItemId.MUTAGEN_VIAL -> sim.cddaMutations.injectMutagen(sim.rng)
            ItemId.PURIFIER_VIAL -> sim.cddaMutations.injectPurifier(sim.rng)
            else -> {
                val line = MutationLine.fromSerumItemId(slot.itemId) ?: return
                val res = sim.cddaMutations.injectSerum(line, sim.rng)
                if (sim.worldUnlockLedger.unlockSerumLine(line)) {
                    sim.showToast("${res.message} World Unlock: ${line.label} Serum!", line.accentHex)
                    consumeSlotOne(slotIndex)
                    sim.audio.playLevelUp()
                    sim.refreshCddaMovementStats()
                    sim.saveDirty = true
                    sim.pushHudSnapshot()
                    return
                }
                res
            }
        }

        consumeSlotOne(slotIndex)
        val accent = when {
            outcome.crossedThreshold != null -> outcome.crossedThreshold.accentHex
            outcome.gained != null -> if (outcome.gained.isPositive) outcome.gained.line.accentHex else 0xFFFB7185
            outcome.removed != null -> 0xFF34D399
            else -> 0xFF94A3B8
        }
        if (outcome.crossedThreshold != null) {
            sim.audio.playLevelUp()
            sim.screenShake = 0.35f
        } else {
            sim.audio.playPickup()
        }
        sim.showToast(outcome.message, accent)
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleDisarmOrResetTrap(x: Int, y: Int, z: Int, reset: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.world.inBounds(x, y, z)) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the trap")
            return
        }
        val bid = sim.world.getBlock(x, y, z)
        val rec = sim.cddaTraps.trapAt(x, y, z)
        if (!BlockId.isCddaTrap(bid) && rec == null) return
        if (reset) {
            if (sim.cddaTraps.resetTrap(x, y, z)) {
                sim.audio.playLeverClick()
                sim.showToast("${rec?.kind?.label ?: "Trap"} re-armed.", 0xFF34D399)
            } else if (rec?.kind?.requiresReload == true && rec.loadedAmmo <= 0) {
                sim.showToast("Reload ${rec.kind.label} before arming.", 0xFFF59E0B)
                return
            } else {
                val kind = CddaTrapKind.fromBlockId(bid) ?: return
                sim.cddaTraps.recordPlaced(x, y, z, kind, playerPlaced = true)
                sim.audio.playLeverClick()
                sim.showToast("${kind.label} armed.", 0xFF34D399)
            }
        } else {
            sim.cddaTraps.disarmTrap(x, y, z)
            val dropId = rec?.kind?.itemId ?: BlockRegistry.get(bid).dropItemId
            if (rec?.kind != CddaTrapKind.ELECTRIC_FENCE) {
                sim.world.setBlock(x, y, z, BlockId.AIR)
            }
            if (dropId > 0) {
                sim.spawnLootDrop(x + 0.5f, y + 0.35f, z + 0.5f, dropId, 1)
            }
            sim.audio.playLeverClick()
            sim.showToast("Disarmed ${rec?.kind?.label ?: BlockRegistry.get(bid).name}.", 0xFF94A3B8)
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleReloadTrap(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.world.inBounds(x, y, z)) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the trap")
            return
        }
        val rec = sim.cddaTraps.trapAt(x, y, z) ?: return
        val kind = rec.kind
        if (!kind.requiresReload) return
        val space = (kind.maxAmmo - rec.loadedAmmo).coerceAtLeast(0)
        if (space <= 0) {
            sim.showToast("${kind.label} is already fully loaded.", 0xFF94A3B8)
            return
        }
        if (kind.isFluidTrap) {
            val acidIdx = sim.slots.indexOfFirst { it.itemId == ItemId.ACID_BOTTLE && it.count > 0 }
            val alcoholIdx = sim.slots.indexOfFirst { it.itemId == ItemId.ALCOHOL_BOTTLE && it.count > 0 }
            val fuelIdx = sim.slots.indexOfFirst { it.itemId == ItemId.FUEL_CAN && it.count > 0 }
            val payload: com.example.game.core.FluidKind
            val consumed: Boolean
            when {
                acidIdx >= 0 -> {
                    consumeSlotOne(acidIdx)
                    payload = com.example.game.core.FluidKind.ACID
                    consumed = true
                }
                alcoholIdx >= 0 -> {
                    consumeSlotOne(alcoholIdx)
                    payload = com.example.game.core.FluidKind.ALCOHOL
                    consumed = true
                }
                fuelIdx >= 0 -> {
                    val draw = com.example.game.core.CddaLiquidSystem.drawFuelForGenerator(sim.slots, requestedCharges = 1)
                    if (!draw.succeeded) {
                        consumeSlotOne(fuelIdx)
                    }
                    payload = com.example.game.core.FluidKind.GASOLINE
                    consumed = true
                }
                else -> {
                    payload = com.example.game.core.FluidKind.ACID
                    consumed = false
                }
            }
            if (!consumed) {
                sim.showToast("Need Acid Bottle, Strong Alcohol, or Fuel Can to reload.", 0xFFF59E0B)
                return
            }
            if (sim.cddaTraps.reloadTrap(x, y, z, 1, fluid = payload)) {
                sim.audio.playPlace()
                sim.showToast("Loaded ${payload.label} into ${kind.label}.", 0xFF34D399)
                sim.saveDirty = true
                sim.pushHudSnapshot()
            }
            return
        }
        val ammoIdx = sim.slots.indexOfFirst { it.itemId == kind.ammoItemId && it.count > 0 }
        if (ammoIdx < 0) {
            val ammoName = com.example.game.core.ItemRegistry.get(kind.ammoItemId)?.name ?: "ammo"
            sim.showToast("Need $ammoName to reload ${kind.label}.", 0xFFF59E0B)
            return
        }
        val avail = sim.slots[ammoIdx].count
        val loadCount = minOf(space, avail)
        val slot = sim.slots[ammoIdx]
        val left = slot.count - loadCount
        sim.slots[ammoIdx] = if (left <= 0) InventorySlot() else slot.copy(count = left)
        if (sim.cddaTraps.reloadTrap(x, y, z, loadCount)) {
            sim.audio.playLeverClick()
            sim.showToast("Reloaded ${kind.label} (+$loadCount).", 0xFF34D399)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun handleRefuelGenerator(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the generator")
            return
        }
        val node = sim.cddaPowerGrid.nodeAt(x, y, z) ?: return
        if (!node.kind.usesFuel) return
        if (node.fuelPercent >= 99.9f) {
            sim.showToast("Generator tank is already full.", 0xFF94A3B8)
            return
        }
        val drawn = com.example.game.core.CddaLiquidSystem.drawFuelForGenerator(sim.slots, requestedCharges = 5)
        if (!drawn.succeeded) {
            sim.showToast("Need Gasoline in a Fuel Can to refuel generator.", 0xFFF59E0B)
            return
        }
        val addedFuel = (drawn.drawnCharges * 10f).coerceIn(10f, 50f)
        if (sim.cddaPowerGrid.refuelGenerator(x, y, z, addedFuel)) {
            sim.syncWorklightLighting()
            sim.audio.playPlace()
            sim.showToast("Refueled generator (+${drawn.drawnCharges} fuel · ${node.fuelPercent.roundToInt()}%).", 0xFF22D3EE)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun handleChargeFromStation(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the charging station")
            return
        }
        val node = sim.cddaPowerGrid.nodeAt(x, y, z) ?: return
        if (node.kind != PowerNodeKind.CHARGING_STATION) return
        val solarMult = sim.weatherState.solarMultiplier()
        val snap = sim.cddaPowerGrid.clusterSnapshotFor(x, y, z, sim.dayTime, solarMult)
        if (snap == null || !snap.isPowered) {
            sim.showToast("Charging Station has no grid power.", 0xFFF59E0B)
            return
        }
        var chargedFlashlights = 0
        for (i in sim.slots.indices) {
            val s = sim.slots[i]
            if (s.itemId == ItemId.FLASHLIGHT && s.durability < 100) {
                sim.slots[i] = s.copy(durability = 100)
                chargedFlashlights++
            }
        }
        val needKj = (sim.cddaBionics.maxPowerKj() - sim.cddaBionics.powerKj).coerceAtLeast(0f)
        val pulledKj = if (needKj > 0.5f) {
            val drawn = sim.cddaPowerGrid.consumeClusterChargeNear(
                sim.playerX, sim.playerY, sim.playerZ, needKj, radius = 8f,
            )
            val fallback = if (drawn < 1f && snap.netWatts >= 0f) minOf(needKj, 120f) else drawn
            sim.cddaBionics.charge(fallback)
        } else {
            0f
        }
        if (chargedFlashlights == 0 && pulledKj < 0.5f) {
            sim.showToast("Flashlights and bionic capacitor are already charged.", 0xFF94A3B8)
            return
        }
        sim.audio.playPickup()
        val parts = mutableListOf<String>()
        if (chargedFlashlights > 0) parts += "$chargedFlashlights flashlight(s) 100%"
        if (pulledKj >= 0.5f) parts += "+${pulledKj.roundToInt()} kJ CBM"
        sim.showToast("Charged: ${parts.joinToString(", ")}.", 0xFF22D3EE)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun consumeSlotOne(slotIndex: Int) {
        val s = sim.slots[slotIndex]
        val next = s.count - 1
        sim.slots[slotIndex] = if (next <= 0) InventorySlot() else s.copy(count = next)
    }

    private fun consumeOneItem(itemId: Int): Boolean {
        val idx = sim.slots.indexOfFirst { it.itemId == itemId && it.count > 0 }
        if (idx < 0) return false
        consumeSlotOne(idx)
        return true
    }
}
