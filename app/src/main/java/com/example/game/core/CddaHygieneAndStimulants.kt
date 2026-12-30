package com.example.game.core

import kotlin.math.roundToInt

/** Result of checking whether a filthy garment slot can be washed right now. */
sealed class WashActionCheck {
    data class Ready(
        val targetSlotIndex: Int,
        val soapSlotIndex: Int,
        val waterSlotIndex: Int,
    ) : WashActionCheck()

    data class Blocked(val reason: String) : WashActionCheck()
}

/** Pure Kotlin rules for filthy zombie-dropped garments and Washboard + Soap + Water washing. */
object CddaHygieneRules {
    private val CLEAN_WATER_ITEMS = setOf(
        ItemId.WATER_BOTTLE,
        ItemId.WATER_JERRYCAN,
        ItemId.BUCKET_WATER,
    )
    private val SOAP_ITEMS = setOf(
        ItemId.SOAP_BAR,
        ItemId.LIQUID_DETERGENT,
    )

    fun isSoapItem(itemId: Int): Boolean = itemId in SOAP_ITEMS
    fun isWashWaterItem(itemId: Int): Boolean = itemId in CLEAN_WATER_ITEMS

    /** Counts how many worn armor/clothing slots (36..43) currently have the FILTHY flag set. */
    fun countFilthyWornGarments(slots: Array<InventorySlot>): Int {
        var count = 0
        for (i in 36 until minOf(slots.size, InventoryOps.TOTAL_SLOTS)) {
            if (!slots[i].isEmpty && CddaClothingAndArmor.isFilthy(slots[i])) {
                count++
            }
        }
        return count
    }

    /** Returns indices of all filthy garments across inventory & worn slots. */
    fun findAllFilthyGarmentSlots(slots: Array<InventorySlot>): List<Int> {
        val out = ArrayList<Int>()
        for (i in slots.indices) {
            if (!slots[i].isEmpty && CddaClothingAndArmor.isFilthy(slots[i])) {
                out.add(i)
            }
        }
        return out
    }

    /** Persistent morale penalty while wearing filthy zombie-looted gear. */
    fun wornFilthyMoralePenalty(filthyCount: Int): Int = when {
        filthyCount <= 0 -> 0
        filthyCount == 1 -> -8
        filthyCount == 2 -> -14
        else -> -20
    }

    /** Multiplier on open-wound infection progression when wearing filthy garments. */
    fun woundInfectionRiskMultiplier(filthyCount: Int): Float =
        if (filthyCount <= 0) 1.0f else (1.0f + filthyCount * 0.45f).coerceAtMost(2.6f)

    /** Checks if the player carries a Washboard, Soap/Detergent, and Water to wash [targetSlotIndex]. */
    fun checkWashAction(slots: Array<InventorySlot>, targetSlotIndex: Int): WashActionCheck {
        if (targetSlotIndex !in slots.indices) return WashActionCheck.Blocked("No filthy garment selected")
        val target = slots[targetSlotIndex]
        if (target.isEmpty || !CddaClothingAndArmor.isFilthy(target)) {
            return WashActionCheck.Blocked("Garment is already clean")
        }
        val hasWashboard = slots.any { !it.isEmpty && it.itemId == ItemId.WASHBOARD }
        if (!hasWashboard) {
            return WashActionCheck.Blocked("Requires Washboard")
        }
        val soapIdx = slots.indexOfFirst { !it.isEmpty && isSoapItem(it.itemId) }
        if (soapIdx < 0) {
            return WashActionCheck.Blocked("Requires Soap Bar or Liquid Detergent")
        }
        val waterIdx = slots.indexOfFirst { !it.isEmpty && isWashWaterItem(it.itemId) }
        if (waterIdx < 0) {
            return WashActionCheck.Blocked("Requires Clean Water")
        }
        return WashActionCheck.Ready(targetSlotIndex, soapIdx, waterIdx)
    }

    /** Strips the FILTHY flag from [slot] while preserving durability and reinforcement. */
    fun applyWash(slot: InventorySlot): InventorySlot = CddaClothingAndArmor.cleanFilthy(slot)
}

/** PG-13 survival stimulant and analgesic classes tracked for tolerance, crashes, and withdrawal. */
enum class StimSubstance(
    val id: String,
    val label: String,
    val accentHex: Long,
) {
    CAFFEINE("caffeine", "Caffeine", 0xFF84CC16),
    PAINKILLER("painkiller", "Painkiller", 0xFF38BDF8),
    ADRENALINE("adrenaline", "Adrenaline", 0xFFF97316),
}

/** Derived per-tick modifiers applied to player movement, stamina, aiming, pain, and morale. */
data class StimulantEffectSummary(
    val speedMultiplier: Float = 1f,
    val staminaRegenMultiplier: Float = 1f,
    val painDampening: Float = 0f,
    val fatigueSuppression: Float = 0f,
    val aimTremorDeg: Float = 0f,
    val moraleDelta: Int = 0,
    val isBoosted: Boolean = false,
    val isCrashing: Boolean = false,
    val isWithdrawing: Boolean = false,
    val statusBadge: String = "",
)

/** Compact snapshot exposed to the Medical drawer and HUD alerts. */
data class StimulantHudSnapshot(
    val caffeineLevel: Int = 0,
    val painkillerLevel: Int = 0,
    val adrenalineLevel: Int = 0,
    val caffeineTolerance: Int = 0,
    val painkillerTolerance: Int = 0,
    val adrenalineTolerance: Int = 0,
    val withdrawalSeverity: Int = 0,
    val crashSecondsRemaining: Int = 0,
    val isBoosted: Boolean = false,
    val isCrashing: Boolean = false,
    val isWithdrawing: Boolean = false,
    val statusLabel: String = "Clean",
    val coffeeCount: Int = 0,
    val energyDrinkCount: Int = 0,
    val painkillerCount: Int = 0,
    val combatStimCount: Int = 0,
)

/** Result of consuming a stimulant or analgesic dose. */
data class StimDoseOutcome(
    val substance: StimSubstance,
    val effectivePotency: Float,
    val tolerancePercent: Int,
    val overdoseWarning: Boolean,
    val summaryText: String,
)

/**
 * Classic CDDA stimulant, tolerance, post-boost crash, and withdrawal tracker.
 * Persists cleanly inside [CddaCharacterRuntimeState] as a compact CSV blob.
 */
class CddaStimulantState {
    var caffeineActive: Float = 0f
    var painkillerActive: Float = 0f
    var adrenalineActive: Float = 0f

    var caffeineTolerance: Float = 0f
    var painkillerTolerance: Float = 0f
    var adrenalineTolerance: Float = 0f

    /** Dependence builds from frequent high-tolerance dosing; drives withdrawal when dry. */
    var dependence: Float = 0f
    /** Post-boost crash countdown (seconds) causing sluggish speed and fatigue spike. */
    var crashSeconds: Float = 0f
    /** Active withdrawal severity (0..100) causing shakes/aim tremor and morale drop. */
    var withdrawalSeverity: Float = 0f

    fun reset() {
        caffeineActive = 0f
        painkillerActive = 0f
        adrenalineActive = 0f
        caffeineTolerance = 0f
        painkillerTolerance = 0f
        adrenalineTolerance = 0f
        dependence = 0f
        crashSeconds = 0f
        withdrawalSeverity = 0f
    }

    /** Applies a dose of [substance], scaled down by current tolerance while pushing tolerance & dependence. */
    fun applyDose(
        substance: StimSubstance,
        rawPotency: Float,
        toleranceGain: Float,
        dependenceGain: Float,
    ): StimDoseOutcome {
        val currentTol = toleranceFor(substance)
        // High tolerance reduces effective peak down to 45%
        val effScale = (1f - (currentTol / 100f) * 0.55f).coerceIn(0.45f, 1f)
        val effPotency = rawPotency * effScale
        val newTol = (currentTol + toleranceGain).coerceIn(0f, 100f)
        setTolerance(substance, newTol)

        val prevActive = activeFor(substance)
        val nextActive = (prevActive + effPotency).coerceIn(0f, 120f)
        setActive(substance, nextActive)

        // Stacking doses while tolerance is elevated ramps dependence & overdose risk
        val depMult = if (currentTol >= 35f) 1.55f else 1.0f
        dependence = (dependence + dependenceGain * depMult).coerceIn(0f, 100f)
        // Fresh dose temporarily quiets withdrawal & crash
        if (withdrawalSeverity > 0f) {
            withdrawalSeverity = (withdrawalSeverity - effPotency * 0.7f).coerceAtLeast(0f)
        }
        if (crashSeconds > 0f && substance != StimSubstance.PAINKILLER) {
            crashSeconds = (crashSeconds * 0.35f).coerceAtLeast(0f)
        }

        val overdose = nextActive >= 105f
        if (overdose) {
            crashSeconds = maxOf(crashSeconds, 45f)
        }
        val msg = when {
            overdose -> "${substance.label} overload! Jitters & crash incoming."
            currentTol >= 50f -> "${substance.label} dulled by tolerance (${newTol.roundToInt()}%)."
            else -> "${substance.label} surge active (+${effPotency.roundToInt()}%)."
        }
        return StimDoseOutcome(
            substance = substance,
            effectivePotency = effPotency,
            tolerancePercent = newTol.roundToInt(),
            overdoseWarning = overdose,
            summaryText = msg,
        )
    }

    /** Advances stimulant decay, triggers post-boost crashes, and updates withdrawal / detox recovery. */
    fun tick(dtSeconds: Float) {
        if (dtSeconds <= 0f) return
        val prevStimHigh = maxOf(caffeineActive, adrenalineActive)

        // Active levels decay at distinct rates (adrenaline burns hot & fast; caffeine lasts longer)
        caffeineActive = (caffeineActive - dtSeconds * 0.28f).coerceAtLeast(0f)
        painkillerActive = (painkillerActive - dtSeconds * 0.24f).coerceAtLeast(0f)
        adrenalineActive = (adrenalineActive - dtSeconds * 0.65f).coerceAtLeast(0f)

        val nowStimHigh = maxOf(caffeineActive, adrenalineActive)
        // Crossing below 15% from an elevated high triggers a classic stimulant crash
        if (prevStimHigh >= 15f && nowStimHigh < 15f) {
            val addedCrash = 26f + (caffeineTolerance + adrenalineTolerance) * 0.22f
            crashSeconds = (crashSeconds + addedCrash).coerceAtMost(90f)
        }

        if (crashSeconds > 0f) {
            crashSeconds = (crashSeconds - dtSeconds).coerceAtLeast(0f)
        }

        // Tolerance slowly fades when clean
        if (caffeineActive < 5f) caffeineTolerance = (caffeineTolerance - dtSeconds * 0.045f).coerceAtLeast(0f)
        if (painkillerActive < 5f) painkillerTolerance = (painkillerTolerance - dtSeconds * 0.035f).coerceAtLeast(0f)
        if (adrenalineActive < 5f) adrenalineTolerance = (adrenalineTolerance - dtSeconds * 0.040f).coerceAtLeast(0f)

        val totalActive = caffeineActive + painkillerActive + adrenalineActive
        if (dependence >= 25f && totalActive < 12f) {
            // Dry with high dependence -> withdrawal ramps up while dependence slowly detoxes
            val targetWithdrawal = ((dependence - 20f) * 1.15f).coerceIn(0f, 100f)
            withdrawalSeverity = if (withdrawalSeverity < targetWithdrawal) {
                (withdrawalSeverity + dtSeconds * 0.55f).coerceAtMost(targetWithdrawal)
            } else {
                (withdrawalSeverity - dtSeconds * 0.15f).coerceAtLeast(targetWithdrawal)
            }
            dependence = (dependence - dtSeconds * 0.055f).coerceAtLeast(0f)
        } else {
            withdrawalSeverity = (withdrawalSeverity - dtSeconds * 0.8f).coerceAtLeast(0f)
            if (totalActive < 8f) {
                dependence = (dependence - dtSeconds * 0.03f).coerceAtLeast(0f)
            }
        }
    }

    fun evaluateEffects(): StimulantEffectSummary {
        val caffNorm = (caffeineActive / 100f).coerceIn(0f, 1.1f)
        val pkNorm = (painkillerActive / 100f).coerceIn(0f, 1.1f)
        val adrNorm = (adrenalineActive / 100f).coerceIn(0f, 1.1f)
        val isCrashing = crashSeconds > 0.5f
        val isWithdrawing = withdrawalSeverity >= 12f
        val isBoosted = caffNorm > 0.12f || pkNorm > 0.12f || adrNorm > 0.12f

        var speed = 1f + caffNorm * 0.08f + adrNorm * 0.22f
        var stamRegen = 1f + caffNorm * 0.28f + adrNorm * 0.55f
        var tremor = 0f
        var morale = 0
        if (caffeineActive > 95f || adrenalineActive > 95f) {
            tremor += 1.6f
        }
        if (isCrashing) {
            speed -= 0.14f
            stamRegen -= 0.28f
            morale -= 8
        }
        if (isWithdrawing) {
            val wNorm = (withdrawalSeverity / 100f).coerceIn(0f, 1f)
            speed -= 0.10f * wNorm
            tremor += 2.4f * wNorm
            morale -= (6 + (wNorm * 14f).roundToInt())
        }
        if (adrNorm > 0.25f) morale += 5

        val badge = when {
            isWithdrawing -> "WITHDRAWAL"
            isCrashing -> "CRASH ${crashSeconds.roundToInt()}s"
            adrNorm >= 0.20f -> "ADRENALINE"
            caffNorm >= 0.20f -> "STIMMED"
            pkNorm >= 0.20f -> "ANALGESIC"
            else -> ""
        }
        return StimulantEffectSummary(
            speedMultiplier = speed.coerceIn(0.72f, 1.32f),
            staminaRegenMultiplier = stamRegen.coerceIn(0.55f, 1.80f),
            painDampening = (pkNorm * 38f + adrNorm * 22f).coerceIn(0f, 55f),
            fatigueSuppression = (caffNorm * 0.45f + adrNorm * 0.70f).coerceIn(0f, 0.90f),
            aimTremorDeg = tremor,
            moraleDelta = morale,
            isBoosted = isBoosted,
            isCrashing = isCrashing,
            isWithdrawing = isWithdrawing,
            statusBadge = badge,
        )
    }

    fun hudSnapshot(slots: Array<InventorySlot>): StimulantHudSnapshot {
        val fx = evaluateEffects()
        var coffee = 0
        var energy = 0
        var pk = 0
        var stim = 0
        for (s in slots) {
            if (s.isEmpty) continue
            when (s.itemId) {
                ItemId.BREWED_COFFEE -> coffee += s.count
                ItemId.ENERGY_DRINK -> energy += s.count
                ItemId.PAINKILLERS -> pk += s.count
                ItemId.COMBAT_STIM_INJECTOR -> stim += s.count
            }
        }
        val label = fx.statusBadge.ifEmpty {
            if (dependence >= 25f) "Dependent (${dependence.roundToInt()}%)" else "Clean"
        }
        return StimulantHudSnapshot(
            caffeineLevel = caffeineActive.roundToInt().coerceIn(0, 100),
            painkillerLevel = painkillerActive.roundToInt().coerceIn(0, 100),
            adrenalineLevel = adrenalineActive.roundToInt().coerceIn(0, 100),
            caffeineTolerance = caffeineTolerance.roundToInt().coerceIn(0, 100),
            painkillerTolerance = painkillerTolerance.roundToInt().coerceIn(0, 100),
            adrenalineTolerance = adrenalineTolerance.roundToInt().coerceIn(0, 100),
            withdrawalSeverity = withdrawalSeverity.roundToInt().coerceIn(0, 100),
            crashSecondsRemaining = crashSeconds.roundToInt().coerceAtLeast(0),
            isBoosted = fx.isBoosted,
            isCrashing = fx.isCrashing,
            isWithdrawing = fx.isWithdrawing,
            statusLabel = label,
            coffeeCount = coffee,
            energyDrinkCount = energy,
            painkillerCount = pk,
            combatStimCount = stim,
        )
    }

    fun encode(): String = listOf(
        "stim_v1",
        (caffeineActive * 10f).roundToInt(),
        (painkillerActive * 10f).roundToInt(),
        (adrenalineActive * 10f).roundToInt(),
        (caffeineTolerance * 10f).roundToInt(),
        (painkillerTolerance * 10f).roundToInt(),
        (adrenalineTolerance * 10f).roundToInt(),
        (dependence * 10f).roundToInt(),
        (crashSeconds * 10f).roundToInt(),
        (withdrawalSeverity * 10f).roundToInt(),
    ).joinToString("|")

    fun decode(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val p = raw.split('|')
        if (p.size < 10 || p[0] != "stim_v1") return
        caffeineActive = (p[1].toIntOrNull() ?: 0) / 10f
        painkillerActive = (p[2].toIntOrNull() ?: 0) / 10f
        adrenalineActive = (p[3].toIntOrNull() ?: 0) / 10f
        caffeineTolerance = (p[4].toIntOrNull() ?: 0) / 10f
        painkillerTolerance = (p[5].toIntOrNull() ?: 0) / 10f
        adrenalineTolerance = (p[6].toIntOrNull() ?: 0) / 10f
        dependence = (p[7].toIntOrNull() ?: 0) / 10f
        crashSeconds = (p[8].toIntOrNull() ?: 0) / 10f
        withdrawalSeverity = (p[9].toIntOrNull() ?: 0) / 10f
    }

    private fun activeFor(s: StimSubstance): Float = when (s) {
        StimSubstance.CAFFEINE -> caffeineActive
        StimSubstance.PAINKILLER -> painkillerActive
        StimSubstance.ADRENALINE -> adrenalineActive
    }

    private fun setActive(s: StimSubstance, v: Float) {
        when (s) {
            StimSubstance.CAFFEINE -> caffeineActive = v
            StimSubstance.PAINKILLER -> painkillerActive = v
            StimSubstance.ADRENALINE -> adrenalineActive = v
        }
    }

    private fun toleranceFor(s: StimSubstance): Float = when (s) {
        StimSubstance.CAFFEINE -> caffeineTolerance
        StimSubstance.PAINKILLER -> painkillerTolerance
        StimSubstance.ADRENALINE -> adrenalineTolerance
    }

    private fun setTolerance(s: StimSubstance, v: Float) {
        when (s) {
            StimSubstance.CAFFEINE -> caffeineTolerance = v
            StimSubstance.PAINKILLER -> painkillerTolerance = v
            StimSubstance.ADRENALINE -> adrenalineTolerance = v
        }
    }
}
