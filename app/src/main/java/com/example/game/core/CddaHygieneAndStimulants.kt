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
        if (targetSlotIndex !in slots.indices) return WashActionCheck.Blocked("No filthy item selected")
        val target = slots[targetSlotIndex]
        if (target.isEmpty || !CddaClothingAndArmor.isFilthy(target)) {
            return WashActionCheck.Blocked("Item is already clean")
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

/** Classic CDDA stimulant, depressant, nicotine, analgesic, and adrenaline substance profiles. */
enum class StimSubstance(
    val id: String,
    val label: String,
    val accentHex: Long,
    val decayPerSec: Float,
    val crashThreshold: Float = 15f,
    val baseCrashSec: Float = 26f,
    val cravingLabel: String = "Craving",
) {
    CAFFEINE("caffeine", "Caffeine", 0xFF84CC16, decayPerSec = 0.28f, baseCrashSec = 24f, cravingLabel = "Drowsy"),
    NICOTINE("nicotine", "Nicotine", 0xFF14B8A6, decayPerSec = 0.34f, baseCrashSec = 20f, cravingLabel = "Irritable"),
    ALCOHOL("alcohol", "Alcohol", 0xFFF59E0B, decayPerSec = 0.22f, baseCrashSec = 42f, cravingLabel = "Shakes"),
    OPIOID("opioid", "Opioids", 0xFFE11D48, decayPerSec = 0.20f, baseCrashSec = 38f, cravingLabel = "Dope Sick"),
    AMPHETAMINE("amphetamine", "Amphetamines", 0xFF06B6D4, decayPerSec = 0.30f, baseCrashSec = 52f, cravingLabel = "Burnout"),
    PAINKILLER("painkiller", "Painkillers", 0xFF38BDF8, decayPerSec = 0.24f, baseCrashSec = 18f, cravingLabel = "Aching"),
    ADRENALINE("adrenaline", "Adrenaline", 0xFFF97316, decayPerSec = 0.65f, baseCrashSec = 34f, cravingLabel = "Crash"),
}

/** Independent tolerance, dependence, crash, and withdrawal curve for a single substance. */
data class SubstanceProfile(
    var active: Float = 0f,
    var tolerance: Float = 0f,
    var dependence: Float = 0f,
    var crashSeconds: Float = 0f,
    var withdrawalSeverity: Float = 0f,
) {
    fun reset() {
        active = 0f
        tolerance = 0f
        dependence = 0f
        crashSeconds = 0f
        withdrawalSeverity = 0f
    }
}

/** Read-only UI snapshot row for one of the 7 substance profiles. */
data class SubstanceProfileHud(
    val substance: StimSubstance,
    val activePercent: Int = 0,
    val tolerancePercent: Int = 0,
    val dependencePercent: Int = 0,
    val withdrawalPercent: Int = 0,
    val crashSeconds: Int = 0,
    val inventoryCount: Int = 0,
    val quickUseItemId: Int = 0,
)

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
    // Tier 2 expanded classic CDDA substance profiles (all 7)
    val profiles: List<SubstanceProfileHud> = emptyList(),
    val nicotineCount: Int = 0,
    val alcoholCount: Int = 0,
    val opioidCount: Int = 0,
    val amphetamineCount: Int = 0,
)

/** Result of consuming a stimulant, depressant, nicotine, or analgesic dose. */
data class StimDoseOutcome(
    val substance: StimSubstance,
    val effectivePotency: Float,
    val tolerancePercent: Int,
    val overdoseWarning: Boolean,
    val summaryText: String,
)

/**
 * Classic CDDA 7-substance tracker with independent tolerance, dependence,
 * post-boost crashes, and withdrawal curves. Backward compatible with `stim_v1`.
 */
class CddaStimulantState {
    private val profiles: MutableMap<StimSubstance, SubstanceProfile> =
        StimSubstance.entries.associateWith { SubstanceProfile() }.toMutableMap()

    fun profile(substance: StimSubstance): SubstanceProfile =
        profiles.getOrPut(substance) { SubstanceProfile() }

    // Legacy compatibility accessors so existing code & tests work seamlessly.
    var caffeineActive: Float
        get() = profile(StimSubstance.CAFFEINE).active
        set(v) { profile(StimSubstance.CAFFEINE).active = v }
    var painkillerActive: Float
        get() = profile(StimSubstance.PAINKILLER).active
        set(v) { profile(StimSubstance.PAINKILLER).active = v }
    var adrenalineActive: Float
        get() = profile(StimSubstance.ADRENALINE).active
        set(v) { profile(StimSubstance.ADRENALINE).active = v }
    var caffeineTolerance: Float
        get() = profile(StimSubstance.CAFFEINE).tolerance
        set(v) { profile(StimSubstance.CAFFEINE).tolerance = v }
    var painkillerTolerance: Float
        get() = profile(StimSubstance.PAINKILLER).tolerance
        set(v) { profile(StimSubstance.PAINKILLER).tolerance = v }
    var adrenalineTolerance: Float
        get() = profile(StimSubstance.ADRENALINE).tolerance
        set(v) { profile(StimSubstance.ADRENALINE).tolerance = v }

    /** Peak dependence across all tracked substances (setter applies to legacy caffeine/painkiller pool). */
    var dependence: Float
        get() = profiles.values.maxOfOrNull { it.dependence } ?: 0f
        set(v) {
            val clamped = v.coerceIn(0f, 100f)
            profile(StimSubstance.CAFFEINE).dependence = clamped
        }

    /** Peak active post-boost crash countdown across all tracked substances. */
    var crashSeconds: Float
        get() = profiles.values.maxOfOrNull { it.crashSeconds } ?: 0f
        set(v) {
            val clamped = v.coerceAtLeast(0f)
            profile(StimSubstance.CAFFEINE).crashSeconds = clamped
        }

    /** Peak active withdrawal severity across all tracked substances. */
    var withdrawalSeverity: Float
        get() = profiles.values.maxOfOrNull { it.withdrawalSeverity } ?: 0f
        set(v) {
            val clamped = v.coerceIn(0f, 100f)
            profile(StimSubstance.CAFFEINE).withdrawalSeverity = clamped
        }

    fun reset() {
        profiles.values.forEach { it.reset() }
    }

    /** Applies a dose of [substance], scaled down by tolerance while building independent dependence. */
    fun applyDose(
        substance: StimSubstance,
        rawPotency: Float,
        toleranceGain: Float,
        dependenceGain: Float,
    ): StimDoseOutcome {
        val prof = profile(substance)
        val currentTol = prof.tolerance
        val effScale = (1f - (currentTol / 100f) * 0.55f).coerceIn(0.45f, 1f)
        val effPotency = rawPotency * effScale
        val newTol = (currentTol + toleranceGain).coerceIn(0f, 100f)
        prof.tolerance = newTol

        val nextActive = (prof.active + effPotency).coerceIn(0f, 120f)
        prof.active = nextActive

        val depMult = if (currentTol >= 35f) 1.55f else 1.0f
        prof.dependence = (prof.dependence + dependenceGain * depMult).coerceIn(0f, 100f)

        // Fresh dose temporarily quiets that substance's withdrawal & crash
        if (prof.withdrawalSeverity > 0f) {
            prof.withdrawalSeverity = (prof.withdrawalSeverity - effPotency * 0.7f).coerceAtLeast(0f)
        }
        // Opioids cross-quiet painkiller withdrawal slightly
        if (substance == StimSubstance.OPIOID) {
            val pk = profile(StimSubstance.PAINKILLER)
            pk.withdrawalSeverity = (pk.withdrawalSeverity - effPotency * 0.35f).coerceAtLeast(0f)
        }
        if (prof.crashSeconds > 0f && substance != StimSubstance.PAINKILLER) {
            prof.crashSeconds = (prof.crashSeconds * 0.35f).coerceAtLeast(0f)
        }

        val overdose = nextActive >= 105f
        if (overdose) {
            prof.crashSeconds = maxOf(prof.crashSeconds, 48f)
        }
        val msg = when {
            overdose -> "${substance.label} overload! Heavy crash incoming."
            currentTol >= 50f -> "${substance.label} dulled by tolerance (${newTol.roundToInt()}%)."
            else -> "${substance.label} active (+${effPotency.roundToInt()}%)."
        }
        return StimDoseOutcome(
            substance = substance,
            effectivePotency = effPotency,
            tolerancePercent = newTol.roundToInt(),
            overdoseWarning = overdose,
            summaryText = msg,
        )
    }

    /** Advances all 7 independent substance curves, crashes, tolerance recovery, and withdrawal. */
    fun tick(dtSeconds: Float) {
        if (dtSeconds <= 0f) return
        for (sub in StimSubstance.entries) {
            val p = profile(sub)
            val prevActive = p.active
            p.active = (p.active - dtSeconds * sub.decayPerSec).coerceAtLeast(0f)

            if (prevActive >= sub.crashThreshold && p.active < sub.crashThreshold && sub != StimSubstance.PAINKILLER) {
                val addedCrash = sub.baseCrashSec + p.tolerance * 0.24f
                p.crashSeconds = (p.crashSeconds + addedCrash).coerceAtMost(120f)
            }
            if (p.crashSeconds > 0f) {
                p.crashSeconds = (p.crashSeconds - dtSeconds).coerceAtLeast(0f)
            }
            if (p.active < 5f) {
                p.tolerance = (p.tolerance - dtSeconds * 0.04f).coerceAtLeast(0f)
            }
            if (p.dependence >= 25f && p.active < 12f) {
                val targetW = ((p.dependence - 20f) * 1.15f).coerceIn(0f, 100f)
                p.withdrawalSeverity = if (p.withdrawalSeverity < targetW) {
                    (p.withdrawalSeverity + dtSeconds * 0.55f).coerceAtMost(targetW)
                } else {
                    (p.withdrawalSeverity - dtSeconds * 0.15f).coerceAtLeast(targetW)
                }
                p.dependence = (p.dependence - dtSeconds * 0.055f).coerceAtLeast(0f)
            } else {
                p.withdrawalSeverity = (p.withdrawalSeverity - dtSeconds * 0.8f).coerceAtLeast(0f)
                if (p.active < 8f) {
                    p.dependence = (p.dependence - dtSeconds * 0.03f).coerceAtLeast(0f)
                }
            }
        }
    }

    fun evaluateEffects(): StimulantEffectSummary {
        val caff = (profile(StimSubstance.CAFFEINE).active / 100f).coerceIn(0f, 1.1f)
        val nic = (profile(StimSubstance.NICOTINE).active / 100f).coerceIn(0f, 1.1f)
        val alc = (profile(StimSubstance.ALCOHOL).active / 100f).coerceIn(0f, 1.1f)
        val opi = (profile(StimSubstance.OPIOID).active / 100f).coerceIn(0f, 1.1f)
        val amp = (profile(StimSubstance.AMPHETAMINE).active / 100f).coerceIn(0f, 1.1f)
        val pk = (profile(StimSubstance.PAINKILLER).active / 100f).coerceIn(0f, 1.1f)
        val adr = (profile(StimSubstance.ADRENALINE).active / 100f).coerceIn(0f, 1.1f)

        val maxCrash = crashSeconds
        val maxWithdrawal = withdrawalSeverity
        val isCrashing = maxCrash > 0.5f
        val isWithdrawing = maxWithdrawal >= 12f
        val isBoosted = profiles.values.any { it.active > 12f }

        var speed = 1f + caff * 0.08f + adr * 0.22f + amp * 0.18f - alc * 0.16f - opi * 0.08f
        var stamRegen = 1f + caff * 0.28f + adr * 0.55f + amp * 0.42f - alc * 0.15f
        var tremor = 0f
        var morale = 0

        if (alc > 0.15f) {
            morale += (alc * 14f).roundToInt()
            tremor += alc * 3.2f
        }
        if (nic > 0.15f) morale += (nic * 8f).roundToInt()
        if (opi > 0.20f) morale += (opi * 12f).roundToInt()
        if (amp > 0.20f) {
            morale += (amp * 10f).roundToInt()
            tremor += if (amp > 0.7f) 2.2f else 0.7f
        }
        if (caffeineActive > 95f || adrenalineActive > 95f) tremor += 1.6f

        if (isCrashing) {
            speed -= 0.14f
            stamRegen -= 0.28f
            morale -= 10
        }
        if (isWithdrawing) {
            val wNorm = (maxWithdrawal / 100f).coerceIn(0f, 1f)
            speed -= 0.10f * wNorm
            tremor += 2.6f * wNorm
            morale -= (6 + (wNorm * 16f).roundToInt())
        }
        if (adr > 0.25f) morale += 5

        val badge = when {
            isWithdrawing -> {
                val worst = profiles.entries.maxByOrNull { it.value.withdrawalSeverity }?.key
                "${worst?.label?.uppercase() ?: ""} WITHDRAWAL".trim()
            }
            isCrashing -> "CRASH ${maxCrash.roundToInt()}s"
            adr >= 0.20f -> "ADRENALINE"
            amp >= 0.20f -> "AMPHETAMINE"
            opi >= 0.20f -> "OPIOID"
            alc >= 0.20f -> "INTOXICATED"
            caff >= 0.20f -> "STIMMED"
            nic >= 0.20f -> "NICOTINE"
            pk >= 0.20f -> "ANALGESIC"
            else -> ""
        }
        return StimulantEffectSummary(
            speedMultiplier = speed.coerceIn(0.68f, 1.38f),
            staminaRegenMultiplier = stamRegen.coerceIn(0.50f, 1.90f),
            painDampening = (pk * 38f + adr * 22f + opi * 62f + alc * 16f).coerceIn(0f, 80f),
            fatigueSuppression = (caff * 0.45f + adr * 0.70f + amp * 0.85f).coerceIn(0f, 0.95f),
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
        var cigs = 0
        var gum = 0
        var beer = 0
        var whiskey = 0
        var codeine = 0
        var morphine = 0
        var amp = 0
        for (s in slots) {
            if (s.isEmpty) continue
            when (s.itemId) {
                ItemId.BREWED_COFFEE -> coffee += s.count
                ItemId.ENERGY_DRINK -> energy += s.count
                ItemId.PAINKILLERS -> pk += s.count
                ItemId.COMBAT_STIM_INJECTOR -> stim += s.count
                ItemId.CIGARETTES -> cigs += s.count
                ItemId.NICOTINE_GUM -> gum += s.count
                ItemId.BEER_CAN -> beer += s.count
                ItemId.WHISKEY_BOTTLE -> whiskey += s.count
                ItemId.CODEINE_TABS -> codeine += s.count
                ItemId.MORPHINE_AUTOINJECTOR -> morphine += s.count
                ItemId.AMPHETAMINE_PILLS -> amp += s.count
            }
        }
        val nicTotal = cigs + gum
        val alcTotal = beer + whiskey
        val opiTotal = codeine + morphine

        val profileList = StimSubstance.entries.map { sub ->
            val p = profile(sub)
            val (cnt, quickId) = when (sub) {
                StimSubstance.CAFFEINE -> (coffee + energy) to (if (coffee > 0) ItemId.BREWED_COFFEE else ItemId.ENERGY_DRINK)
                StimSubstance.NICOTINE -> nicTotal to (if (gum > 0) ItemId.NICOTINE_GUM else ItemId.CIGARETTES)
                StimSubstance.ALCOHOL -> alcTotal to (if (beer > 0) ItemId.BEER_CAN else ItemId.WHISKEY_BOTTLE)
                StimSubstance.OPIOID -> opiTotal to (if (codeine > 0) ItemId.CODEINE_TABS else ItemId.MORPHINE_AUTOINJECTOR)
                StimSubstance.AMPHETAMINE -> amp to ItemId.AMPHETAMINE_PILLS
                StimSubstance.PAINKILLER -> pk to ItemId.PAINKILLERS
                StimSubstance.ADRENALINE -> stim to ItemId.COMBAT_STIM_INJECTOR
            }
            SubstanceProfileHud(
                substance = sub,
                activePercent = p.active.roundToInt().coerceIn(0, 100),
                tolerancePercent = p.tolerance.roundToInt().coerceIn(0, 100),
                dependencePercent = p.dependence.roundToInt().coerceIn(0, 100),
                withdrawalPercent = p.withdrawalSeverity.roundToInt().coerceIn(0, 100),
                crashSeconds = p.crashSeconds.roundToInt().coerceAtLeast(0),
                inventoryCount = cnt,
                quickUseItemId = quickId,
            )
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
            profiles = profileList,
            nicotineCount = nicTotal,
            alcoholCount = alcTotal,
            opioidCount = opiTotal,
            amphetamineCount = amp,
        )
    }

    /** Encodes all 7 substance profiles (`stim_v2|id:a:t:d:c:w;...`). */
    fun encode(): String {
        val body = StimSubstance.entries.joinToString(";") { sub ->
            val p = profile(sub)
            listOf(
                sub.id,
                (p.active * 10f).roundToInt(),
                (p.tolerance * 10f).roundToInt(),
                (p.dependence * 10f).roundToInt(),
                (p.crashSeconds * 10f).roundToInt(),
                (p.withdrawalSeverity * 10f).roundToInt(),
            ).joinToString(":")
        }
        return "stim_v2|$body"
    }

    /** Backward-compatible decoder supporting both `stim_v2` and legacy `stim_v1`. */
    fun decode(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val p = raw.split('|')
        when (p[0]) {
            "stim_v1" -> {
                if (p.size < 10) return
                caffeineActive = (p[1].toIntOrNull() ?: 0) / 10f
                painkillerActive = (p[2].toIntOrNull() ?: 0) / 10f
                adrenalineActive = (p[3].toIntOrNull() ?: 0) / 10f
                caffeineTolerance = (p[4].toIntOrNull() ?: 0) / 10f
                painkillerTolerance = (p[5].toIntOrNull() ?: 0) / 10f
                adrenalineTolerance = (p[6].toIntOrNull() ?: 0) / 10f
                val dep = (p[7].toIntOrNull() ?: 0) / 10f
                val crash = (p[8].toIntOrNull() ?: 0) / 10f
                val wd = (p[9].toIntOrNull() ?: 0) / 10f
                profile(StimSubstance.CAFFEINE).apply {
                    dependence = dep
                    crashSeconds = crash
                    withdrawalSeverity = wd
                }
            }
            "stim_v2" -> {
                val body = raw.removePrefix("stim_v2|")
                if (body.isBlank()) return
                for (chunk in body.split(';')) {
                    val f = chunk.split(':')
                    if (f.size < 6) continue
                    val sub = StimSubstance.entries.firstOrNull { it.id == f[0] } ?: continue
                    profile(sub).apply {
                        active = (f[1].toIntOrNull() ?: 0) / 10f
                        tolerance = (f[2].toIntOrNull() ?: 0) / 10f
                        dependence = (f[3].toIntOrNull() ?: 0) / 10f
                        crashSeconds = (f[4].toIntOrNull() ?: 0) / 10f
                        withdrawalSeverity = (f[5].toIntOrNull() ?: 0) / 10f
                    }
                }
            }
        }
    }
}
