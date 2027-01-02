package com.example.game.sim

import com.example.game.core.AimedShotParams
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaFirearmAimRules
import com.example.game.core.CddaFirearmMods
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaHazardRules
import com.example.game.core.CddaHazardState
import com.example.game.core.CddaMartialArtsRules
import com.example.game.core.CddaTileId
import com.example.game.core.FirearmAimSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.MartialArtStanceTimers
import com.example.game.core.MartialArtStrikeOutcome
import com.example.game.core.MartialArtStyleId
import com.example.game.core.MeleeTechniqueId
import com.example.game.core.MoraleCategory
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.ProficiencyId
import com.example.game.core.RadiationTier
import com.example.game.core.RecipeIngredient
import com.example.game.core.SkillId
import com.example.game.core.SoundKind
import com.example.game.core.WorldMode
import kotlin.math.abs

/**
 * Owns CDDA runtime state for:
 * - Staged firearm aiming (hold AIM to steady Quick -> Careful -> Precise, recoil kick & sway damping)
 * - Book-unlocked Martial Arts styles (start unstyled, unlock via manuals, stance buffs & techniques)
 * - Radiation exposure + Geiger clicks + Prussian Blue / Potassium Iodide, Corpse Miasma & Boomer Bile
 */
internal class CddaAimMartialArtsHazardHandler(private val sim: GameSimulation) {

    // ── Staged Firearm Aiming ────────────────────────────────────────────────────────────────
    var aimProgress: Float = 0f
    var aimRecoilKick: Float = 0f
    var firearmAimSnapshot: FirearmAimSnapshot = FirearmAimSnapshot()
        private set
    private var lastHeldAimItemId: Int = 0

    // ── Book-Unlocked Martial Arts ───────────────────────────────────────────────────────────
    val unlockedStyles = LinkedHashSet<MartialArtStyleId>()
    var activeStyle: MartialArtStyleId? = null
    val stanceTimers = MartialArtStanceTimers()
    var activeTechniqueAnimCode: Int = 0
    var activeTechniqueAnimTimer: Float = 0f
    var lastTechniqueLabel: String = ""
    var lastTechniqueAccentHex: Long = 0xFF38BDF8

    // ── Radiation, Corpse Miasma & Boomer Bile ───────────────────────────────────────────────
    val hazardState = CddaHazardState()
    private var miasmaParticleAccum: Float = 0f
    private var miasmaMoraleAccum: Float = 0f
    private var radDamageAccum: Float = 0f
    private var lastWarnedRadTier: RadiationTier = RadiationTier.NONE

    fun resetForNewCharacter() {
        aimProgress = 0f
        aimRecoilKick = 0f
        firearmAimSnapshot = FirearmAimSnapshot()
        lastHeldAimItemId = 0
        unlockedStyles.clear()
        activeStyle = null
        stanceTimers.onBlockCounterSec = 0f
        stanceTimers.onMoveMomentumSec = 0f
        stanceTimers.lastTechnique = MeleeTechniqueId.NONE
        stanceTimers.lastTechniqueTimerSec = 0f
        stanceTimers.strikeChainCount = 0
        activeTechniqueAnimCode = 0
        activeTechniqueAnimTimer = 0f
        lastTechniqueLabel = ""
        lastTechniqueAccentHex = 0xFF38BDF8
        hazardState.reset()
        miasmaParticleAccum = 0f
        miasmaMoraleAccum = 0f
        radDamageAccum = 0f
        lastWarnedRadTier = RadiationTier.NONE
    }

    fun isAimableRangedWeapon(itemId: Int): Boolean =
        sim.scavengerItemsHandler.isFirearm(itemId) ||
            itemId == ItemId.SURVIVAL_LONGBOW ||
            itemId == ItemId.COMPOUND_CROSSBOW

    fun setAiming(aiming: Boolean) {
        sim.input.isAimingHeld = aiming
        if (!aiming && aimProgress < 0.05f) {
            aimProgress = 0f
        }
        refreshAimSnapshot()
    }

    /** Called every frame on the simulation thread using real/scaled dt so aiming steadies smoothly. */
    fun tickAiming(dt: Float) {
        if (dt <= 0f) return
        if (aimRecoilKick > 0f) {
            aimRecoilKick = (aimRecoilKick - dt * 2.8f).coerceAtLeast(0f)
        }
        val heldSlot = sim.slots.getOrNull(sim.selectedHotbarIndex) ?: InventorySlot()
        val holding = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && isAimableRangedWeapon(heldSlot.itemId)
        if (!holding) {
            if (aimProgress > 0f || firearmAimSnapshot.holdingFirearm) {
                aimProgress = 0f
                lastHeldAimItemId = 0
                sim.input.isAimingHeld = false
                firearmAimSnapshot = FirearmAimSnapshot()
            }
            return
        }
        if (lastHeldAimItemId != heldSlot.itemId) {
            lastHeldAimItemId = heldSlot.itemId
            aimProgress = 0f
        }
        val aimingNow = sim.input.isAimingHeld && !sim.isHandsOccupiedForTraversal()
        val isMovingFast = sim.input.isRunning || sim.input.isSprinting ||
            (abs(sim.input.moveX) + abs(sim.input.moveY)) > 0.72f
        val marksmanshipLv = sim.skills.getLevel(SkillId.MARKSMANSHIP)
        val eyeProg = sim.skills.getProficiencyProgress(ProficiencyId.MARKSMANS_EYE).progress
        val modStats = CddaFirearmMods.effectiveStats(heldSlot)
        val sightBonus = (1f - modStats.spreadMult).coerceIn(0f, 0.45f)
        val armEnc = sim.cddaEncumbrance.torso.total
        val stamRatio = (sim.stamina / sim.maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)

        aimProgress = CddaFirearmAimRules.stepAimProgress(
            currentProgress = aimProgress,
            isAimingHeld = aimingNow,
            isMovingFast = isMovingFast,
            dtSeconds = dt,
            marksmanshipLevel = marksmanshipLv,
            marksmansEyeProgress = eyeProg,
            sightBonus = sightBonus,
            armEncumbrance = armEnc,
            pain = sim.cddaSurvival.pain,
            staminaRatio = stamRatio,
        )
        refreshAimSnapshot(heldSlot)
    }

    fun refreshAimSnapshot(heldSlot: InventorySlot = sim.slots.getOrNull(sim.selectedHotbarIndex) ?: InventorySlot()) {
        val holding = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && isAimableRangedWeapon(heldSlot.itemId)
        if (!holding) {
            firearmAimSnapshot = FirearmAimSnapshot()
            return
        }
        val params = evaluateCurrentShotParams(heldSlot)
        firearmAimSnapshot = CddaFirearmAimRules.buildSnapshot(
            holdingFirearm = true,
            isAiming = sim.input.isAimingHeld && !sim.isHandsOccupiedForTraversal(),
            progress = aimProgress,
            dispersionDeg = params.dispersionDeg,
        )
    }

    private fun evaluateCurrentShotParams(heldSlot: InventorySlot): AimedShotParams {
        val marksmanshipLv = sim.skills.getLevel(SkillId.MARKSMANSHIP)
        val modStats = CddaFirearmMods.effectiveStats(heldSlot)
        val sightBonus = (1f - modStats.spreadMult).coerceIn(0f, 0.35f)
        val recoilProg = sim.skills.getProficiencyProgress(ProficiencyId.RECOIL_CONTROL).progress
        val baseParams = CddaFirearmAimRules.evaluateShot(
            itemId = heldSlot.itemId,
            aimProgress = aimProgress,
            recoilPenalty = aimRecoilKick + (sim.firearmRecoilClimbDeg / 10f).coerceIn(0f, 1.2f),
            marksmanshipLevel = marksmanshipLv,
            armEncumbrance = sim.cddaEncumbrance.torso.total,
            pain = sim.cddaSurvival.pain,
            sightDispersionBonus = sightBonus,
            recoilControlProgress = recoilProg,
            isBileBlinded = hazardState.bileBlindnessSec > 0f,
        )
        val tremor = sim.wildHygieneHandler.activeStimEffects.aimTremorDeg
        return if (tremor > 0f) {
            baseParams.copy(dispersionDeg = (baseParams.dispersionDeg + tremor).coerceAtMost(18f))
        } else {
            baseParams
        }
    }

    /** Evaluates current shot parameters and applies recoil disruption to aim steadiness. */
    fun consumeShotParams(heldSlot: InventorySlot): AimedShotParams {
        val params = evaluateCurrentShotParams(heldSlot)
        aimRecoilKick = (aimRecoilKick + params.recoilKick).coerceAtMost(1.35f)
        // Recoil knocks steadiness back proportional to weapon kick
        aimProgress = (aimProgress - params.recoilKick * 0.62f).coerceIn(0f, 1f)
        refreshAimSnapshot(heldSlot)
        return params
    }

    // ── Martial Arts Styles & Techniques ─────────────────────────────────────────────────────

    fun isStyleUnlocked(style: MartialArtStyleId): Boolean = style in unlockedStyles

    fun unlockStyleFromManual(style: MartialArtStyleId, manualTitle: String): Boolean {
        val newlyAdded = unlockedStyles.add(style)
        if (activeStyle == null) {
            activeStyle = style
        }
        if (newlyAdded) {
            sim.audio.playLevelUp()
            sim.showToast("Martial Art Unlocked: ${style.displayName} (from $manualTitle)!", style.accentHex)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
        return newlyAdded
    }

    fun selectStyle(style: MartialArtStyleId?): Boolean {
        if (style == null) {
            activeStyle = null
            sim.showToast("Martial Arts style cleared (Unstyled)", 0xFF94A3B8)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return true
        }
        if (style !in unlockedStyles) {
            val bookTitle = CddaBookCatalog.specFor(style.manualItemId)?.title ?: "${style.displayName} manual"
            sim.showToast("Locked: find & read $bookTitle to learn ${style.displayName}", 0xFFF59E0B)
            return false
        }
        activeStyle = style
        sim.audio.playPickup()
        sim.showToast("Active Martial Art: ${style.displayName}", style.accentHex)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun onTimedBlockParry() {
        stanceTimers.onBlockCounterSec = 2.8f
    }

    fun onPlayerMoveStep() {
        stanceTimers.onMoveMomentumSec = 1.4f
    }

    fun resolveMeleeStrike(heldItemId: Int): MartialArtStrikeOutcome {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            activeTechniqueAnimCode = 0
            return MartialArtStrikeOutcome(false, "", MeleeTechniqueId.NONE, 1f, 1f, 0f, 0f, 0f)
        }
        val outcome = CddaMartialArtsRules.resolveStrike(
            activeStyle = activeStyle,
            unlockedStyles = unlockedStyles,
            heldItemId = heldItemId,
            meleeLevel = sim.skills.getLevel(SkillId.MELEE),
            timers = stanceTimers,
            roll01 = sim.rng.nextFloat(),
        )
        if (outcome.technique != MeleeTechniqueId.NONE) {
            activeTechniqueAnimCode = outcome.technique.swingAnimCode
            activeTechniqueAnimTimer = 0.42f
            lastTechniqueLabel = if (outcome.stanceTriggeredLabel.isNotBlank()) {
                "${outcome.stanceTriggeredLabel} · ${outcome.technique.label}"
            } else {
                outcome.technique.label
            }
            lastTechniqueAccentHex = outcome.technique.accentHex
        } else {
            activeTechniqueAnimCode = 0
            activeTechniqueAnimTimer = 0f
        }
        return outcome
    }

    fun activeBlockBonus(): Float {
        val style = activeStyle ?: return 0f
        if (style !in unlockedStyles) return 0f
        val heldId = sim.slots.getOrNull(sim.selectedHotbarIndex)?.itemId ?: 0
        return if (CddaMartialArtsRules.isCompatible(style, heldId)) style.blockReductionBonus else 0f
    }

    fun encodeMartialArts(): String = CddaMartialArtsRules.encode(unlockedStyles, activeStyle)

    fun restoreMartialArts(raw: String?) {
        val (u, a) = CddaMartialArtsRules.decode(raw)
        unlockedStyles.clear()
        unlockedStyles.addAll(u)
        activeStyle = a
    }

    // ── Radiation, Corpse Miasma & Boomer Bile ───────────────────────────────────────────────

    fun hasGeigerCounter(): Boolean = InventoryOps.countOf(sim.slots, ItemId.GEIGER_COUNTER) > 0

    fun hasPrussianBlue(): Boolean = InventoryOps.countOf(sim.slots, ItemId.PRUSSIAN_BLUE) > 0

    fun hasPotassiumIodide(): Boolean = InventoryOps.countOf(sim.slots, ItemId.POTASSIUM_IODIDE) > 0

    fun isWearingGasMask(): Boolean {
        val headSlot = sim.slots.getOrNull(com.example.game.core.ArmorSlot.HELMET.slotIndex)
        return headSlot != null && !headSlot.isEmpty && headSlot.itemId == ItemId.GAS_MASK
    }

    fun tickHazardsAndStances(dt: Float) {
        if (dt <= 0f) return
        stanceTimers.tick(dt)
        if (activeTechniqueAnimTimer > 0f) {
            activeTechniqueAnimTimer = (activeTechniqueAnimTimer - dt).coerceAtLeast(0f)
            if (activeTechniqueAnimTimer <= 0f) activeTechniqueAnimCode = 0
        }
        if (stanceTimers.lastTechniqueTimerSec <= 0f && lastTechniqueLabel.isNotBlank()) {
            lastTechniqueLabel = ""
        }
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return

        // 1. Radiation pocket lookup & accumulation
        val special = com.example.game.core.OvermapBlueprint.tileAtWorld(
            sim.world.worldSeed,
            kotlin.math.floor(sim.playerX).toInt(),
            kotlin.math.floor(sim.playerZ).toInt(),
        ).special
        val ambientRate = CddaHazardRules.ambientRadMsvPerHrAt(
            worldSeed = sim.world.worldSeed,
            x = sim.playerX,
            y = sim.playerY,
            z = sim.playerZ,
            district = sim.currentDistrict,
            special = special,
        )
        val maskEquipped = isWearingGasMask()
        val tier = CddaHazardRules.stepRadiation(
            state = hazardState,
            ambientRateMsvPerHr = ambientRate,
            wearingHazmatOrMask = maskEquipped,
            dtSec = dt,
        )

        // Geiger counter clicks scale with ambient radiation
        if (hasGeigerCounter() && ambientRate >= 4f) {
            hazardState.geigerClickCooldown -= dt
            if (hazardState.geigerClickCooldown <= 0f) {
                sim.audio.playLeverClick()
                val interval = (1.15f - (ambientRate / 120f) * 0.98f).coerceIn(0.14f, 1.15f)
                hazardState.geigerClickCooldown = interval
            }
        } else {
            hazardState.geigerClickCooldown = 0f
        }

        // Radiation sickness effects
        if (tier != RadiationTier.NONE) {
            sim.cddaSurvival.pain = (sim.cddaSurvival.pain + tier.painPerSec * dt)
                .coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_PAIN)
            sim.cddaSurvival.fatigue = (sim.cddaSurvival.fatigue + tier.fatiguePerSec * dt)
                .coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_FATIGUE)
            if (tier.ordinal >= RadiationTier.SEVERE.ordinal) {
                radDamageAccum += dt
                val dmgEvery = if (tier == RadiationTier.CRITICAL) 4.5f else 9.0f
                if (radDamageAccum >= dmgEvery) {
                    radDamageAccum = 0f
                    sim.physicsSystem.damagePlayer(
                        if (tier == RadiationTier.CRITICAL) 1.5f else 0.75f,
                        canKill = true,
                        forcedLimb = com.example.game.core.LimbZone.TORSO,
                    )
                }
            }
            if (tier.ordinal > lastWarnedRadTier.ordinal) {
                sim.showToast("Radiation Warning: ${tier.label} (${hazardState.irradiationMsv.toInt()} mSv)", tier.accentHex)
            }
        } else {
            radDamageAccum = 0f
        }
        lastWarnedRadTier = tier

        // 2. Corpse Miasma & hazardous site fumes (Landfill leachate / deep Mine air)
        val corpseMiasma = CddaHazardRules.computeMiasmaIntensity(
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            corpses = sim.zombieAndStealthSystem.corpses,
        )
        val siteMiasma = CddaHazardRules.toxicSiteMiasmaAt(special, sim.playerY)
        val miasma = maxOf(corpseMiasma, siteMiasma)
        hazardState.miasmaIntensity = miasma
        hazardState.miasmaProtected = maskEquipped
        if (miasma > 0.18f && !maskEquipped) {
            miasmaMoraleAccum += dt
            if (miasmaMoraleAccum >= 3.2f) {
                miasmaMoraleAccum = 0f
                sim.cddaSurvival.recordMoraleEvent(
                    id = "corpse_miasma",
                    label = "Corpse Miasma",
                    bonus = -(6 + (miasma * 14f).toInt()),
                    durationSeconds = 35f,
                    category = MoraleCategory.DISGUST,
                )
                if (miasma >= 0.55f) {
                    sim.cddaSurvival.pain = (sim.cddaSurvival.pain + 0.6f)
                        .coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_PAIN)
                }
            }
        } else {
            miasmaMoraleAccum = 0f
        }

        // Rising toxic-green miasma particles above unpulped rotting corpses
        miasmaParticleAccum += dt
        if (miasmaParticleAccum >= 0.65f) {
            miasmaParticleAccum = 0f
            var emitted = 0
            for (c in sim.zombieAndStealthSystem.corpses) {
                if (c.isPulped || emitted >= 4) continue
                val dx = c.x - sim.playerX
                val dz = c.z - sim.playerZ
                if (dx * dx + dz * dz > 144f) continue
                sim.spawnBlockParticles(
                    c.x + (sim.rng.nextFloat() - 0.5f) * 0.45f,
                    c.y + 0.25f,
                    c.z + (sim.rng.nextFloat() - 0.5f) * 0.45f,
                    CddaTileId.ZOMBIE_BOOMER_BILE,
                    2,
                    0.35f,
                )
                emitted++
            }
        }

        // 3. Boomer bile blindness decay & scent attraction
        if (hazardState.bileBlindnessSec > 0f) {
            hazardState.bileBlindnessSec = (hazardState.bileBlindnessSec - dt).coerceAtLeast(0f)
        }
    }

    fun applyBoomerBile(durationSec: Float = CddaHazardRules.BILE_BLIND_DEFAULT_SEC) {
        CddaHazardRules.applyBoomerBile(hazardState, durationSec)
        sim.spawnBlockParticles(sim.playerX, sim.playerY + 1.35f, sim.playerZ, CddaTileId.ZOMBIE_BOOMER_BILE, 12, 0.55f)
        sim.screenShake = maxOf(sim.screenShake, 0.24f)
        sim.cddaSurvival.recordMoraleEvent(
            id = "boomer_bile",
            label = "Drenched in Boomer Bile",
            bonus = -14,
            durationSeconds = 90f,
            category = MoraleCategory.DISGUST,
        )
        sim.showToast("Splattered with Boomer bile! Tap WIPE EYES to clear vision", 0xFFA3E635)
        sim.pushHudSnapshot()
    }

    fun wipeBile(): Boolean {
        if (hazardState.bileBlindnessSec <= 0f) return false
        val hasWater = InventoryOps.countOf(sim.slots, ItemId.WATER_BOTTLE) > 0 ||
            InventoryOps.countOf(sim.slots, ItemId.METAL_CANTEEN) > 0 ||
            InventoryOps.countOf(sim.slots, ItemId.WATER_JERRYCAN) > 0
        val msg = CddaHazardRules.wipeBile(hazardState, hasWater)
        sim.audio.playPickup()
        sim.advanceCddaTime(1.0f)
        sim.showToast(msg, 0xFF34D399)
        sim.pushHudSnapshot()
        return true
    }

    fun takePrussianBlue(): Boolean {
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.PRUSSIAN_BLUE, 1)))) {
            sim.showToast("No Prussian Blue tablets in pack", 0xFFF59E0B)
            return false
        }
        val msg = CddaHazardRules.applyPrussianBlue(hazardState)
        sim.audio.playPickup()
        sim.showToast(msg, 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun takePotassiumIodide(): Boolean {
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.POTASSIUM_IODIDE, 1)))) {
            sim.showToast("No Potassium Iodide tablets in pack", 0xFFF59E0B)
            return false
        }
        val msg = CddaHazardRules.applyPotassiumIodide(hazardState)
        sim.audio.playPickup()
        sim.showToast(msg, 0xFFA3E635)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun encodeHazards(): String = hazardState.encode()

    fun restoreHazards(raw: String?) {
        hazardState.reset()
        hazardState.decode(raw)
    }
}
