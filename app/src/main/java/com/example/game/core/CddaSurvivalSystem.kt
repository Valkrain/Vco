package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/** Six anatomical body zones tracked in Cataclysm survival mode. */
enum class LimbZone(
    val shortLabel: String,
    val label: String,
    val maxHp: Float,
    val vital: Boolean,
    val isArm: Boolean = false,
    val isLeg: Boolean = false,
) {
    HEAD("HD", "Head", maxHp = 80f, vital = true),
    TORSO("TO", "Torso", maxHp = 100f, vital = true),
    LEFT_ARM("LA", "Left Arm", maxHp = 75f, vital = false, isArm = true),
    RIGHT_ARM("RA", "Right Arm", maxHp = 75f, vital = false, isArm = true),
    LEFT_LEG("LL", "Left Leg", maxHp = 80f, vital = false, isLeg = true),
    RIGHT_LEG("RL", "Right Leg", maxHp = 80f, vital = false, isLeg = true),
}

enum class BleedingLevel(val label: String, val hpDrainPerSec: Float, val painPerSec: Float) {
    NONE("None", 0f, 0f),
    LIGHT("Light Bleed", 0.16f, 0.08f),
    HEAVY("Heavy Bleed", 0.42f, 0.22f),
    ARTERIAL("Arterial Bleed", 0.72f, 0.55f),
}

enum class PainTier(val label: String, val accentHex: Long) {
    NONE("No Pain", 0xFF34D399),
    MILD("Mild Pain", 0xFFA3E635),
    MODERATE("Moderate Pain", 0xFFF59E0B),
    SEVERE("Severe Pain", 0xFFFB7185),
    AGONIZING("Agonizing", 0xFFEF4444),
}

enum class ThirstTier(val label: String, val accentHex: Long) {
    HYDRATED("Hydrated", 0xFF38BDF8),
    THIRSTY("Thirsty", 0xFFF59E0B),
    DEHYDRATED("Dehydrated", 0xFFFB7185),
    PARCHED("Parched", 0xFFEF4444),
}

enum class FatigueTier(val label: String, val accentHex: Long) {
    RESTED("Rested", 0xFF34D399),
    TIRED("Tired", 0xFFF59E0B),
    WEARY("Drowsy", 0xFFFB7185),
    EXHAUSTED("Exhausted", 0xFFEF4444),
}

enum class WearinessTier(val label: String, val accentHex: Long) {
    FRESH("Fresh", 0xFF34D399),
    LIGHT("Light", 0xFFA3E635),
    MODERATE("Weary", 0xFFF59E0B),
    HEAVY("Heavy", 0xFFFB7185),
    EXTREME("Overexerted", 0xFFEF4444),
}

enum class MoraleCategory(val label: String, val accentHex: Long) {
    FOOD("Nutrition", 0xFF34D399),
    COMFORT("Comfort", 0xFFF59E0B),
    ENVIRONMENT("Weather", 0xFF38BDF8),
    PAIN("Misery", 0xFFFB7185),
    DISGUST("Disgust", 0xFFEF4444),
}

data class MoraleEntry(
    val id: String,
    val label: String,
    val bonus: Int,
    val remainingSeconds: Float,
    val category: MoraleCategory = MoraleCategory.COMFORT,
)

/** Per-limb health, temperature, wetness, and trauma status. */
data class LimbHealthState(
    val zone: LimbZone,
    val currentHp: Float = zone.maxHp,
    val maxHp: Float = zone.maxHp,
    val bleeding: BleedingLevel = BleedingLevel.NONE,
    val hasDeepBite: Boolean = false,
    val biteAgeSeconds: Float = 0f,
    val isInfected: Boolean = false,
    val isBandaged: Boolean = false,
    val isSplinted: Boolean = false,
    val temperatureC: Float = CddaSurvivalState.BASELINE_BODY_TEMP_C,
    val wetness: Float = 0f,
    val tourniquetApplied: Boolean = false,
    val tourniquetElapsedSec: Float = 0f,
    val tourniquetDamageActive: Boolean = false,
) {
    val ratio: Float get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f
    val isBroken: Boolean get() = !zone.vital && currentHp <= 0.01f
    val hasArterialBleed: Boolean get() = bleeding == BleedingLevel.ARTERIAL
    val needsAttention: Boolean
        get() = bleeding != BleedingLevel.NONE ||
            tourniquetApplied ||
            hasDeepBite ||
            isInfected ||
            (isBroken && !isSplinted) ||
            ratio < 0.65f ||
            temperatureC <= 33.5f ||
            temperatureC >= 39.5f
}

/** Result returned when applying a medical item or drinking hydration. */
data class MedicalActionOutcome(
    val applied: Boolean,
    val message: String,
    val accentHex: Long = 0xFF34D399,
    val healthCareXp: Int = 0,
    val woundCareXp: Int = 0,
    val survivalXp: Int = 0,
)

/** Outcome of inflicting a hit on a specific limb. */
data class LimbHitOutcome(
    val limb: LimbZone,
    val appliedDamage: Float,
    val causedBleeding: BleedingLevel,
    val causedDeepBite: Boolean,
    val brokeLimb: Boolean,
    val fatalVitalLoss: Boolean,
)

/** Flat immutable HUD projection carried inside [HudSnapshot] for the Body & Medical menu and HUD chips. */
data class BodyMedicalHudState(
    val limbs: List<LimbHealthState> = LimbZone.entries.map { LimbHealthState(it) },
    val overallHealthPercent: Int = 100,
    val pain: Int = 0,
    val painRelief: Int = 0,
    val painTier: PainTier = PainTier.NONE,
    val systemicInfectionPercent: Int = 0,
    val grabbedSeconds: Float = 0f,
    val thirst: Float = 100f,
    val thirstTier: ThirstTier = ThirstTier.HYDRATED,
    val fatigue: Float = 0f,
    val fatigueTier: FatigueTier = FatigueTier.RESTED,
    val weariness: Float = 0f,
    val wearinessTier: WearinessTier = WearinessTier.FRESH,
    val hasActiveBleeding: Boolean = false,
    val hasDeepBite: Boolean = false,
    val hasInfection: Boolean = false,
    val hasBrokenLimb: Boolean = false,
    val urgentAlertCount: Int = 0,
    val primaryAlertLabel: String = "",
    val primaryAlertAccentHex: Long = 0xFF34D399,
    val canSleepSafely: Boolean = true,
    val sleepBlockedReason: String = "",
    val morale: Int = 0,
    val focus: Int = 100,
    val focusXpMultiplier: Float = 1.0f,
    val moraleEntries: List<MoraleEntry> = emptyList(),
    val thermalTier: BodyThermalTier = BodyThermalTier.COMFORTABLE,
    val maxWetnessPercent: Int = 0,
    val isDrying: Boolean = false,
    val tinnitusSeconds: Int = 0,
    val earplugsActive: Boolean = false,
    val sleepQualityScore: Int = 70,
    val sleepQualityTier: SleepQualityTier = SleepQualityTier.GOOD,
    val sleepQualitySummary: String = "",
    // Tier 1 additions: Blood Volume/Shock, Arterial/Tourniquet, Cardio
    val bloodVolumePercent: Int = 100,
    val bloodShockTier: BloodShockTier = BloodShockTier.NOMINAL,
    val hasArterialBleed: Boolean = false,
    val hasTourniquet: Boolean = false,
    val cardio: Float = 50f,
    val cardioTier: CardioTier = CardioTier.BASELINE,
    val cardioTrend: Float = 0f,
)

/**
 * Authoritative six-limb health, trauma (bleeding, deep bites, infection, pain, fractures),
 * and Thirst / Fatigue / Weariness survival engine for Cataclysm mode.
 */
class CddaSurvivalState {
    companion object {
        const val DEEP_BITE_TO_INFECTION_SECONDS = 240f
        const val MAX_PAIN = 100f
        const val MAX_THIRST = 100f
        const val MAX_FATIGUE = 100f
        const val MAX_WEARINESS = 100f
        const val THIRST_DRAIN_PER_SEC = 0.022f
        const val FATIGUE_GAIN_PER_SEC = 0.015f
        const val BASELINE_BODY_TEMP_C = 37.0f
        const val BASELINE_FOCUS = 100f
        const val MIN_FOCUS = 0f
        const val MAX_FOCUS = 200f
        const val MAX_BLOOD_VOLUME = 100f
        const val BASELINE_CARDIO = 50f
        const val MAX_CARDIO = 100f
        /** Safe tourniquet duration before ischemia/necrosis begins damaging the limb (seconds). */
        const val TOURNIQUET_SAFE_SECONDS = 90f
        /** Strict CDDA arterial blood loss (% of total blood volume per second). */
        const val ARTERIAL_BLOOD_LOSS_PER_SEC = 1.95f
        const val HEAVY_BLOOD_LOSS_PER_SEC = 0.42f
        const val LIGHT_BLOOD_LOSS_PER_SEC = 0.08f
        const val BLOOD_REGEN_PER_SEC = 0.14f

        /** Canonical ordered list of CDDA medical treatment items. */
        val MEDICAL_ITEM_IDS: List<Int> = listOf(
            ItemId.BANDAGE,
            ItemId.TOURNIQUET,
            ItemId.HEMOSTATIC_POWDER,
            ItemId.HERBAL_POULTICE,
            ItemId.ANTISEPTIC_VIAL,
            ItemId.SPLINT,
            ItemId.MAKESHIFT_SPLINT,
            ItemId.PAINKILLERS,
            ItemId.ANTIBIOTICS,
            ItemId.MEDKIT,
            ItemId.TRAUMA_KIT,
            ItemId.CHARCOAL_TABS,
            ItemId.ANTIPARASITIC_MEDS,
        )
        val MEDICAL_ITEM_ID_SET: Set<Int> = MEDICAL_ITEM_IDS.toSet()

        /** Medical items that directly heal wound HP (as opposed to splints, painkillers, or antibiotics). */
        val WOUND_HEALER_ITEM_IDS: Set<Int> = setOf(
            ItemId.BANDAGE,
            ItemId.HERBAL_POULTICE,
            ItemId.ANTISEPTIC_VIAL,
            ItemId.MEDKIT,
            ItemId.TRAUMA_KIT,
        )

        /** Canonical ordered list of CDDA hydration drink items. */
        val HYDRATION_ITEM_IDS: List<Int> = listOf(
            ItemId.WATER_BOTTLE,
            ItemId.HERBAL_TEA,
            ItemId.MURKY_WATER,
        )
        val HYDRATION_ITEM_ID_SET: Set<Int> = HYDRATION_ITEM_IDS.toSet()

        fun isMedicalItem(itemId: Int): Boolean = itemId in MEDICAL_ITEM_ID_SET
        fun isWoundHealerItem(itemId: Int): Boolean = itemId in WOUND_HEALER_ITEM_IDS
        fun isHydrationItem(itemId: Int): Boolean = itemId in HYDRATION_ITEM_ID_SET
    }

    private val limbMap = LinkedHashMap<LimbZone, LimbHealthState>(6).apply {
        LimbZone.entries.forEach { put(it, LimbHealthState(it)) }
    }

    var pain: Float = 0f
    var painkillerRelief: Float = 0f
    var systemicInfection: Float = 0f
    var grabbedTimer: Float = 0f

    var thirst: Float = MAX_THIRST
    var fatigue: Float = 0f
    var weariness: Float = 0f
    var focus: Float = BASELINE_FOCUS
    var bloodVolume: Float = MAX_BLOOD_VOLUME
    var cardio: Float = BASELINE_CARDIO
    var cardioTrend: Float = 0f
        private set
    var tinnitusSeconds: Float = 0f
    var earplugsActive: Boolean = false
    var thermalStaminaDrainPerSec: Float = 0f
        private set
    private val moraleMap = LinkedHashMap<String, MoraleEntry>(12)
    private var lastDryingActive: Boolean = false

    fun limb(zone: LimbZone): LimbHealthState = limbMap[zone] ?: LimbHealthState(zone)

    fun allLimbs(): List<LimbHealthState> = LimbZone.entries.map { limb(it) }

    fun moraleEntries(): List<MoraleEntry> =
        moraleMap.values.sortedByDescending { kotlin.math.abs(it.bonus) }

    fun moraleTotal(): Int = moraleMap.values.sumOf { it.bonus }.coerceIn(-100, 100)

    val moraleThreshold: MoraleThreshold
        get() {
            val total = moraleTotal()
            return when {
                total >= 35 -> MoraleThreshold.ELATED
                total >= -5 -> MoraleThreshold.CONTENT
                total >= -24 -> MoraleThreshold.LOW
                total >= -50 -> MoraleThreshold.DEPRESSED
                else -> MoraleThreshold.BROKEN
            }
        }

    val blocksCraftAndRead: Boolean
        get() = moraleThreshold == MoraleThreshold.DEPRESSED || moraleThreshold == MoraleThreshold.BROKEN

    fun focusXpMultiplier(): Float {
        val f = focus.coerceIn(MIN_FOCUS, MAX_FOCUS)
        return if (f >= BASELINE_FOCUS) {
            1.0f + ((f - BASELINE_FOCUS) / 100f) * 0.50f
        } else {
            0.25f + (f / BASELINE_FOCUS) * 0.75f
        }.coerceIn(0.25f, 1.50f)
    }

    fun recordMoraleEvent(
        id: String,
        label: String,
        bonus: Int,
        durationSeconds: Float,
        category: MoraleCategory = MoraleCategory.COMFORT,
    ) {
        if (bonus == 0 || durationSeconds <= 0f) return
        if (moraleMap.size >= 16 && !moraleMap.containsKey(id)) {
            val oldestKey = moraleMap.values.minByOrNull { it.remainingSeconds }?.id
            if (oldestKey != null) moraleMap.remove(oldestKey)
        }
        moraleMap[id] = MoraleEntry(
            id = id,
            label = label,
            bonus = bonus.coerceIn(-60, 60),
            remainingSeconds = durationSeconds.coerceIn(1f, 3600f),
            category = category,
        )
    }

    fun clearMoraleEvent(id: String) {
        moraleMap.remove(id)
    }

    fun setLimbThermal(zone: LimbZone, temperatureC: Float, wetness: Float = limb(zone).wetness) {
        val cur = limb(zone)
        limbMap[zone] = cur.copy(
            temperatureC = temperatureC.coerceIn(24.0f, 43.0f),
            wetness = wetness.coerceIn(0f, 100f),
        )
    }

    fun setLimbHp(zone: LimbZone, hp: Float) {
        val cur = limb(zone)
        limbMap[zone] = cur.copy(currentHp = hp.coerceIn(0f, cur.maxHp))
    }

    fun resetFull() {
        LimbZone.entries.forEach { limbMap[it] = LimbHealthState(it) }
        pain = 0f
        painkillerRelief = 0f
        systemicInfection = 0f
        grabbedTimer = 0f
        thirst = MAX_THIRST
        fatigue = 0f
        weariness = 0f
        focus = BASELINE_FOCUS
        bloodVolume = MAX_BLOOD_VOLUME
        cardio = BASELINE_CARDIO
        cardioTrend = 0f
        tinnitusSeconds = 0f
        earplugsActive = false
        thermalStaminaDrainPerSec = 0f
        moraleMap.clear()
        lastDryingActive = false
    }

    /** Scales per-limb max HP caps from character STR, Tough, and Glass Jaw traits while preserving ratios. */
    fun applyMaxHpMultipliers(
        limbHpMultiplier: Float,
        vitalHpMultiplier: Float,
        healToFull: Boolean = false,
    ) {
        val safeLimb = limbHpMultiplier.coerceIn(0.55f, 1.85f)
        val safeVital = vitalHpMultiplier.coerceIn(0.50f, 1.85f)
        for (zone in LimbZone.entries) {
            val cur = limb(zone)
            val mult = if (zone.vital) safeVital else safeLimb
            val newMax = (zone.maxHp * mult).roundToInt().toFloat().coerceAtLeast(25f)
            val nextHp = if (healToFull) {
                newMax
            } else {
                (cur.ratio * newMax).coerceIn(0f, newMax)
            }
            limbMap[zone] = cur.copy(currentHp = nextHp, maxHp = newMax)
        }
    }

    val effectivePain: Float
        get() = (pain - painkillerRelief).coerceIn(0f, MAX_PAIN)

    val painTier: PainTier
        get() = when {
            effectivePain >= 70f -> PainTier.AGONIZING
            effectivePain >= 45f -> PainTier.SEVERE
            effectivePain >= 22f -> PainTier.MODERATE
            effectivePain >= 6f -> PainTier.MILD
            else -> PainTier.NONE
        }

    val thirstTier: ThirstTier
        get() = when {
            thirst <= 15f -> ThirstTier.PARCHED
            thirst <= 38f -> ThirstTier.DEHYDRATED
            thirst <= 65f -> ThirstTier.THIRSTY
            else -> ThirstTier.HYDRATED
        }

    val fatigueTier: FatigueTier
        get() = when {
            fatigue >= 82f -> FatigueTier.EXHAUSTED
            fatigue >= 60f -> FatigueTier.WEARY
            fatigue >= 36f -> FatigueTier.TIRED
            else -> FatigueTier.RESTED
        }

    val wearinessTier: WearinessTier
        get() = when {
            weariness >= 80f -> WearinessTier.EXTREME
            weariness >= 58f -> WearinessTier.HEAVY
            weariness >= 36f -> WearinessTier.MODERATE
            weariness >= 16f -> WearinessTier.LIGHT
            else -> WearinessTier.FRESH
        }

    val bloodShockTier: BloodShockTier
        get() = BloodShockTier.fromPercent(bloodVolume)

    val cardioTier: CardioTier
        get() = CardioTier.fromValue(cardio)

    val isVitalDead: Boolean
        get() = limb(LimbZone.HEAD).currentHp <= 0.01f ||
            limb(LimbZone.TORSO).currentHp <= 0.01f ||
            bloodVolume <= 0.1f

    val hasActiveBleeding: Boolean
        get() = limbMap.values.any { it.bleeding != BleedingLevel.NONE && !it.tourniquetApplied }

    val hasArterialBleed: Boolean
        get() = limbMap.values.any { it.bleeding == BleedingLevel.ARTERIAL }

    val hasTourniquet: Boolean
        get() = limbMap.values.any { it.tourniquetApplied }

    val hasDeepBite: Boolean
        get() = limbMap.values.any { it.hasDeepBite }

    val hasInfection: Boolean
        get() = systemicInfection >= 5f || limbMap.values.any { it.isInfected }

    val hasBrokenLimb: Boolean
        get() = limbMap.values.any { it.isBroken }

    /** Weighted composite ratio [0f..1f] kept synchronized with scalar player health. */
    fun overallHealthRatio(): Float {
        if (isVitalDead) return 0f
        val head = limb(LimbZone.HEAD).ratio * 0.24f
        val torso = limb(LimbZone.TORSO).ratio * 0.30f
        val arms = (limb(LimbZone.LEFT_ARM).ratio + limb(LimbZone.RIGHT_ARM).ratio) * 0.115f
        val legs = (limb(LimbZone.LEFT_LEG).ratio + limb(LimbZone.RIGHT_LEG).ratio) * 0.115f
        return (head + torso + arms + legs).coerceIn(0f, 1f)
    }

    /** Whole-body thermal stage aggregated across all six anatomical zones. */
    fun bodyThermalTier(): BodyThermalTier {
        val limbs = allLimbs()
        val minT = limbs.minOfOrNull { it.temperatureC } ?: BASELINE_BODY_TEMP_C
        val maxT = limbs.maxOfOrNull { it.temperatureC } ?: BASELINE_BODY_TEMP_C
        val avgT = if (limbs.isNotEmpty()) limbs.sumOf { it.temperatureC.toDouble() }.toFloat() / limbs.size else BASELINE_BODY_TEMP_C
        return when {
            minT <= 29.0f -> BodyThermalTier.FROSTBITE
            minT <= 32.0f -> BodyThermalTier.HYPOTHERMIA
            minT <= 34.2f -> BodyThermalTier.FREEZING
            maxT >= 40.6f -> BodyThermalTier.HEATSTROKE
            maxT >= 39.2f -> BodyThermalTier.OVERHEATED
            avgT <= 35.6f -> BodyThermalTier.CHILLY
            avgT >= 38.2f -> BodyThermalTier.WARM
            else -> BodyThermalTier.COMFORTABLE
        }
    }

    /** Total CDDA speed penalty from pain, fractures, thirst, fatigue, weariness, thermal extremes, and grapple. */
    fun speedPenaltyPoints(): Int {
        var pen = 0
        pen += (effectivePain * 0.38f).roundToInt()
        val brokenLegs = listOf(limb(LimbZone.LEFT_LEG), limb(LimbZone.RIGHT_LEG))
        for (leg in brokenLegs) {
            if (leg.isBroken) pen += if (leg.isSplinted) 12 else 26
            else if (leg.ratio < 0.65f) pen += 8
        }
        pen += when (thirstTier) {
            ThirstTier.PARCHED -> 18
            ThirstTier.DEHYDRATED -> 10
            ThirstTier.THIRSTY -> 4
            ThirstTier.HYDRATED -> 0
        }
        pen += when (fatigueTier) {
            FatigueTier.EXHAUSTED -> 20
            FatigueTier.WEARY -> 11
            FatigueTier.TIRED -> 5
            FatigueTier.RESTED -> 0
        }
        pen += when (wearinessTier) {
            WearinessTier.EXTREME -> 16
            WearinessTier.HEAVY -> 10
            WearinessTier.MODERATE -> 5
            else -> 0
        }
        pen += when (bodyThermalTier()) {
            BodyThermalTier.FROSTBITE -> 22
            BodyThermalTier.HYPOTHERMIA -> 16
            BodyThermalTier.HEATSTROKE -> 18
            BodyThermalTier.FREEZING -> 8
            BodyThermalTier.OVERHEATED -> 7
            else -> 0
        }
        pen += bloodShockTier.speedPenalty
        if (grabbedTimer > 0f) pen += 28
        return pen.coerceIn(0, 82)
    }

    /** Multiplier for melee attack / crafting efficiency when arms are injured or character is weary. */
    fun armEfficiencyMultiplier(): Float {
        var mult = 1.0f
        for (arm in listOf(limb(LimbZone.LEFT_ARM), limb(LimbZone.RIGHT_ARM))) {
            if (arm.isBroken) mult -= if (arm.isSplinted) 0.14f else 0.28f
            else if (arm.ratio < 0.5f) mult -= 0.08f
        }
        mult -= (effectivePain / 100f) * 0.22f
        mult -= (weariness / 100f) * 0.18f
        return mult.coerceIn(0.35f, 1.05f)
    }

    /** Picks a realistic hit limb weighted toward torso and arms, or uses [forcedLimb] if provided. */
    fun pickHitLimb(rng: Random, forcedLimb: LimbZone? = null): LimbZone {
        if (forcedLimb != null) return forcedLimb
        val roll = rng.nextInt(100)
        return when {
            roll < 34 -> LimbZone.TORSO
            roll < 51 -> LimbZone.LEFT_ARM
            roll < 68 -> LimbZone.RIGHT_ARM
            roll < 81 -> LimbZone.LEFT_LEG
            roll < 94 -> LimbZone.RIGHT_LEG
            else -> LimbZone.HEAD
        }
    }

    /** Applies localized combat/hazard trauma to a limb, rolling bleeding, deep bites, and fractures. */
    fun applyLimbDamage(
        rawDamage: Float,
        rng: Random,
        forcedLimb: LimbZone? = null,
        bleedChance: Float = 0.30f,
        heavyBleedChance: Float = 0.10f,
        deepBiteChance: Float = 0.14f,
        bluntFractureBonus: Float = 0f,
        armorDefense: Float = 0f,
        arterialChance: Float = -1f,
    ): LimbHitOutcome {
        val zone = pickHitLimb(rng, forcedLimb)
        val cur = limb(zone)
        val armorFactor = (1f - (armorDefense * 0.07f).coerceAtMost(0.58f))
        val dmg = (rawDamage * armorFactor).coerceAtLeast(1f)
        val wasBroken = cur.isBroken
        val nextHp = (cur.currentHp - dmg).coerceAtLeast(0f)
        val brokeNow = !zone.vital && !wasBroken && nextHp <= 0.01f

        var nextBleed = cur.bleeding
        var causedBleed = BleedingLevel.NONE
        val effArterialChance = if (arterialChance >= 0f) {
            arterialChance
        } else if (dmg >= 9f) {
            0.09f
        } else {
            0f
        }
        if (dmg >= 6f && effArterialChance > 0f && rng.nextFloat() < effArterialChance) {
            nextBleed = BleedingLevel.ARTERIAL
            causedBleed = BleedingLevel.ARTERIAL
        } else if (dmg >= 4f && nextBleed != BleedingLevel.ARTERIAL && rng.nextFloat() < heavyBleedChance) {
            nextBleed = BleedingLevel.HEAVY
            causedBleed = BleedingLevel.HEAVY
        } else if (dmg >= 2f && rng.nextFloat() < bleedChance && nextBleed == BleedingLevel.NONE) {
            nextBleed = BleedingLevel.LIGHT
            causedBleed = BleedingLevel.LIGHT
        }

        val gotBite = !cur.hasDeepBite && !cur.isInfected && rng.nextFloat() < deepBiteChance
        val extraPain = dmg * 0.95f +
            (if (brokeNow) 22f else 0f) +
            (if (gotBite) 10f else 0f) +
            (bluntFractureBonus * 6f)
        pain = (pain + extraPain).coerceAtMost(MAX_PAIN)

        limbMap[zone] = cur.copy(
            currentHp = nextHp,
            bleeding = nextBleed,
            hasDeepBite = cur.hasDeepBite || gotBite,
            isBandaged = if (causedBleed != BleedingLevel.NONE) false else cur.isBandaged,
            isSplinted = if (brokeNow) false else cur.isSplinted,
        )
        return LimbHitOutcome(
            limb = zone,
            appliedDamage = dmg,
            causedBleeding = causedBleed,
            causedDeepBite = gotBite,
            brokeLimb = brokeNow,
            fatalVitalLoss = isVitalDead,
        )
    }

    /** Records physical exertion (sprinting, melee swings, mining, heavy hauling) into Weariness & Cardio. */
    fun addExertion(amount: Float) {
        if (amount <= 0f) return
        val cardioMult = cardioTier.wearinessGainMult
        weariness = (weariness + amount * cardioMult).coerceIn(0f, MAX_WEARINESS)
        val cardioGain = (amount * 0.035f).coerceAtMost(0.35f)
        cardio = (cardio + cardioGain).coerceIn(0f, MAX_CARDIO)
        cardioTrend = (cardioTrend * 0.6f + cardioGain).coerceIn(-1f, 1f)
    }

    /** Gently restores injured limbs and pain during non-CDDA natural hunger regeneration. */
    fun healAllLimbsMildly(amount: Float) {
        if (amount <= 0f) return
        for (zone in LimbZone.entries) {
            val s = limb(zone)
            if (s.currentHp < s.maxHp || s.bleeding != BleedingLevel.NONE) {
                val nextHp = (s.currentHp + amount).coerceAtMost(s.maxHp)
                limbMap[zone] = s.copy(
                    currentHp = nextHp,
                    bleeding = if (nextHp >= s.maxHp * 0.7f) BleedingLevel.NONE else s.bleeding,
                )
            }
        }
        pain = (pain - amount * 0.6f).coerceAtLeast(0f)
    }

    /** Advances wounds, bleeding, bites/infection, pain, thirst, fatigue, and weariness by [dt] seconds. */
    fun tick(
        dt: Float,
        isMoving: Boolean,
        isRunningOrSprinting: Boolean,
        isOverburdened: Boolean,
        nearCampfire: Boolean,
        healRateMultiplier: Float = 1f,
        hungerThirstRateMultiplier: Float = 1f,
        fatigueRateMultiplier: Float = 1f,
    ) {
        if (dt <= 0f) return
        if (grabbedTimer > 0f) grabbedTimer = (grabbedTimer - dt).coerceAtLeast(0f)
        if (tinnitusSeconds > 0f) tinnitusSeconds = (tinnitusSeconds - dt).coerceAtLeast(0f)

        // Painkiller decay & gentle natural pain recovery when not actively bleeding/infected
        if (painkillerRelief > 0f) {
            painkillerRelief = (painkillerRelief - dt * 0.08f).coerceAtLeast(0f)
        }
        if (!hasActiveBleeding && !hasInfection && pain > 0f) {
            pain = (pain - dt * 0.06f).coerceAtLeast(0f)
        }

        // Per-limb bleeding, blood volume drain, tourniquet ischemia, deep bite -> infection, and slow healing
        var anyInfectedLimb = false
        var totalBloodDrainPerSec = 0f
        for (zone in LimbZone.entries) {
            val s = limb(zone)
            var hp = s.currentHp
            var bleed = s.bleeding
            var bite = s.hasDeepBite
            var biteAge = s.biteAgeSeconds
            var infected = s.isInfected
            var tqElapsed = s.tourniquetElapsedSec
            var tqDmg = s.tourniquetDamageActive

            if (s.tourniquetApplied) {
                tqElapsed += dt
                if (tqElapsed >= TOURNIQUET_SAFE_SECONDS) {
                    tqDmg = true
                    // Prolonged arterial tourniquet causes ischemic limb necrosis & severe pain
                    hp = (hp - dt * 0.58f).coerceAtLeast(0f)
                    pain = (pain + dt * 0.48f).coerceAtMost(MAX_PAIN)
                }
            } else if (bleed != BleedingLevel.NONE) {
                hp = (hp - bleed.hpDrainPerSec * dt).coerceAtLeast(0f)
                pain = (pain + bleed.painPerSec * dt).coerceAtMost(MAX_PAIN)
                totalBloodDrainPerSec += when (bleed) {
                    BleedingLevel.ARTERIAL -> ARTERIAL_BLOOD_LOSS_PER_SEC
                    BleedingLevel.HEAVY -> HEAVY_BLOOD_LOSS_PER_SEC
                    BleedingLevel.LIGHT -> LIGHT_BLOOD_LOSS_PER_SEC
                    BleedingLevel.NONE -> 0f
                }
                // Light bleeding may eventually clot on its own if bandaged (NEVER arterial/heavy)
                if (s.isBandaged && bleed == BleedingLevel.LIGHT) {
                    bleed = BleedingLevel.NONE
                }
            } else if (s.isBandaged && !infected && hp < s.maxHp && (!s.isBroken || s.isSplinted)) {
                hp = (hp + dt * 0.055f * healRateMultiplier.coerceIn(0.4f, 2.0f)).coerceAtMost(s.maxHp)
            }

            if (bite && !infected) {
                biteAge += dt
                if (biteAge >= DEEP_BITE_TO_INFECTION_SECONDS) {
                    bite = false
                    infected = true
                    systemicInfection = (systemicInfection + 12f).coerceAtMost(100f)
                }
            }
            if (infected) {
                anyInfectedLimb = true
                pain = (pain + dt * 0.06f).coerceAtMost(MAX_PAIN)
            }

            limbMap[zone] = s.copy(
                currentHp = hp,
                bleeding = bleed,
                hasDeepBite = bite,
                biteAgeSeconds = biteAge,
                isInfected = infected,
                tourniquetElapsedSec = tqElapsed,
                tourniquetDamageActive = tqDmg,
            )
        }

        // Strict CDDA blood volume loss & hypovolemic shock collapse
        if (totalBloodDrainPerSec > 0f) {
            bloodVolume = (bloodVolume - totalBloodDrainPerSec * dt).coerceIn(0f, MAX_BLOOD_VOLUME)
        } else if (bloodVolume < MAX_BLOOD_VOLUME && thirst > 25f) {
            val regen = BLOOD_REGEN_PER_SEC * (if (!isMoving) 1.35f else 0.85f) * healRateMultiplier.coerceIn(0.5f, 1.8f)
            bloodVolume = (bloodVolume + regen * dt).coerceIn(0f, MAX_BLOOD_VOLUME)
        }
        if (bloodVolume <= 20f) {
            val torso = limb(LimbZone.TORSO)
            limbMap[LimbZone.TORSO] = torso.copy(currentHp = (torso.currentHp - dt * 1.1f).coerceAtLeast(0f))
        }

        if (anyInfectedLimb) {
            systemicInfection = (systemicInfection + dt * 0.09f).coerceAtMost(100f)
            if (systemicInfection >= 35f) {
                val torso = limb(LimbZone.TORSO)
                limbMap[LimbZone.TORSO] = torso.copy(
                    currentHp = (torso.currentHp - dt * 0.07f).coerceAtLeast(0f),
                )
            }
        } else if (systemicInfection > 0f) {
            systemicInfection = (systemicInfection - dt * 0.14f).coerceAtLeast(0f)
        }

        // Thirst drain (faster while sprinting, burdened, or dehydrated; scaled by Fast Metabolism)
        val thirstMult = (1f +
            (if (isRunningOrSprinting) 0.75f else if (isMoving) 0.2f else 0f) +
            (if (isOverburdened) 0.35f else 0f) +
            (if (nearCampfire) 0.1f else 0f)) * hungerThirstRateMultiplier.coerceIn(0.6f, 2.0f)
        thirst = (thirst - THIRST_DRAIN_PER_SEC * thirstMult * dt).coerceIn(0f, MAX_THIRST)
        if (thirst <= 2f) {
            val torso = limb(LimbZone.TORSO)
            limbMap[LimbZone.TORSO] = torso.copy(currentHp = (torso.currentHp - dt * 0.08f).coerceAtLeast(1f))
        }

        // Fatigue builds steadily over waking hours (scaled by Heavy Sleeper)
        val fatigueMult = (1f + (if (isRunningOrSprinting) 0.45f else 0f) + (if (isOverburdened) 0.25f else 0f)) *
            fatigueRateMultiplier.coerceIn(0.7f, 1.8f)
        fatigue = (fatigue + FATIGUE_GAIN_PER_SEC * fatigueMult * dt).coerceIn(0f, MAX_FATIGUE)

        // Weariness rises during sustained heavy movement (reduced by Cardio) and eases when resting
        val wMult = cardioTier.wearinessGainMult
        if (isRunningOrSprinting) {
            weariness = (weariness + dt * (0.28f + if (isOverburdened) 0.16f else 0f) * wMult).coerceIn(0f, MAX_WEARINESS)
            val cGain = dt * 0.055f
            cardio = (cardio + cGain).coerceIn(0f, MAX_CARDIO)
            cardioTrend = (cardioTrend * 0.96f + 0.04f).coerceIn(-1f, 1f)
        } else if (isMoving && isOverburdened) {
            weariness = (weariness + dt * 0.12f * wMult).coerceIn(0f, MAX_WEARINESS)
            val cGain = dt * 0.025f
            cardio = (cardio + cGain).coerceIn(0f, MAX_CARDIO)
            cardioTrend = (cardioTrend * 0.97f + 0.02f).coerceIn(-1f, 1f)
        } else if (!isMoving) {
            val restRate = (if (nearCampfire) 0.34f else 0.20f) * cardioTier.staminaRegenMult
            weariness = (weariness - dt * restRate).coerceIn(0f, MAX_WEARINESS)
            // Very slow sedentary cardio drift toward baseline floor
            if (cardio > 25f) {
                cardio = (cardio - dt * 0.004f).coerceAtLeast(25f)
                cardioTrend = (cardioTrend * 0.98f - 0.01f).coerceIn(-1f, 1f)
            } else {
                cardioTrend *= 0.95f
            }
        } else {
            cardioTrend *= 0.98f
        }
    }

    /**
     * Advances per-limb wetness, clothing insulation chill/overheat, hardcore hypothermia/heatstroke
     * trauma, and morale/focus XP drift over [dt] seconds.
     */
    fun tickWeatherAndThermal(
        dt: Float,
        weatherState: WeatherAndSeasonState,
        slots: Array<InventorySlot>,
        isSheltered: Boolean,
        isUnderground: Boolean,
        nearHeatSource: Boolean,
        inWater: Boolean,
        climateActive: Boolean = false,
        extraWarmthC: Float = 0f,
    ) {
        if (dt <= 0f) return
        val airTemp = weatherState.effectiveAirTempC(isSheltered, isUnderground, nearHeatSource)
        val w = weatherState.weather
        val exposedPrecip = !isSheltered && !isUnderground && w.isWetPrecipitation
        var dryingAny = false

        for (zone in LimbZone.entries) {
            val s = limb(zone)
            val gear = WeatherAndSeasonState.thermalStatsForZone(zone, slots)

            // 1. Wetness accumulation (water immersion or exposed rain/snow) vs drying (hearth / shelter / dry sun)
            val soakMult = (1f - gear.waterResistance * 0.80f).coerceIn(0.15f, 1.0f)
            val waterGain = when {
                inWater && (zone.isLeg || zone == LimbZone.TORSO) -> if (zone.isLeg) 36f else 18f
                exposedPrecip -> {
                    val zoneExposure = when (zone) {
                        LimbZone.HEAD -> 1.15f
                        LimbZone.TORSO -> 1.0f
                        LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM -> 1.05f
                        LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG -> 0.85f
                    }
                    (w.rainIntensity * 14f + w.snowIntensity * 6.5f) * soakMult * zoneExposure
                }
                else -> 0f
            }
            val dryRate = when {
                nearHeatSource -> 12.0f
                !exposedPrecip && !inWater -> (1.6f + maxOf(0f, airTemp - 14f) * 0.14f)
                else -> 0f
            }
            if (s.wetness > 2f && dryRate > waterGain) dryingAny = true
            val nextWet = (s.wetness + (waterGain - dryRate) * dt).coerceIn(0f, 100f)

            // 2. Effective clothing warmth drops sharply when drenched; low breathability traps heat in hot air
            val wetPenalty = 1f - 0.72f * (nextWet / 100f)
            val effectiveWarmth = (gear.warmthC + extraWarmthC).coerceAtLeast(0f) * wetPenalty
            val wetChill = -0.052f * nextWet
            val trappedHeat = if (airTemp > 26f) (1f - gear.breathability) * 4.5f else 0f
            val bodyMetaWarmth = if (zone.vital) 17.5f else 15.8f
            val heatIndex = airTemp + bodyMetaWarmth + effectiveWarmth + wetChill + trappedHeat
            val rawTargetTemp = when {
                heatIndex < 32f -> (BASELINE_BODY_TEMP_C - (32f - heatIndex) * 0.36f).coerceIn(25.5f, BASELINE_BODY_TEMP_C)
                heatIndex > 44f -> (BASELINE_BODY_TEMP_C + (heatIndex - 44f) * 0.24f).coerceIn(BASELINE_BODY_TEMP_C, 42.2f)
                else -> BASELINE_BODY_TEMP_C
            }
            // Internal Climate Control actively pulls limb target temperature comfortably toward 37°C
            val targetTemp = if (climateActive) {
                (BASELINE_BODY_TEMP_C + (rawTargetTemp - BASELINE_BODY_TEMP_C) * 0.12f)
                    .coerceIn(BASELINE_BODY_TEMP_C - 0.6f, BASELINE_BODY_TEMP_C + 0.6f)
            } else {
                rawTargetTemp
            }
            val inertia = when {
                climateActive -> 0.45f
                nearHeatSource && s.temperatureC < BASELINE_BODY_TEMP_C -> 0.28f
                targetTemp < s.temperatureC -> 0.10f + 0.08f * (nextWet / 100f)
                else -> 0.16f
            }
            val nextTemp = (s.temperatureC + (targetTemp - s.temperatureC) * (inertia * dt).coerceIn(0f, 1f))
                .coerceIn(25.0f, 42.5f)

            // 3. Hardcore hypothermia/frostbite & heatstroke limb HP damage
            var nextHp = s.currentHp
            if (nextTemp <= 29.0f) {
                nextHp = (nextHp - dt * 0.22f).coerceAtLeast(if (zone.vital) 0f else 1f)
                pain = (pain + dt * 0.18f).coerceAtMost(MAX_PAIN)
            } else if (nextTemp <= 32.0f) {
                nextHp = (nextHp - dt * 0.08f).coerceAtLeast(if (zone.vital) 0f else 1f)
                pain = (pain + dt * 0.08f).coerceAtMost(MAX_PAIN)
            } else if (nextTemp >= 40.6f) {
                nextHp = (nextHp - dt * 0.15f).coerceAtLeast(if (zone.vital) 0f else 1f)
                pain = (pain + dt * 0.10f).coerceAtMost(MAX_PAIN)
            }

            limbMap[zone] = s.copy(
                currentHp = nextHp,
                temperatureC = nextTemp,
                wetness = nextWet,
            )
        }
        lastDryingActive = dryingAny

        val tier = bodyThermalTier()
        thermalStaminaDrainPerSec = when (tier) {
            BodyThermalTier.FROSTBITE -> 7.5f
            BodyThermalTier.HYPOTHERMIA -> 4.5f
            BodyThermalTier.HEATSTROKE -> 6.5f
            BodyThermalTier.OVERHEATED -> 2.5f
            else -> 0f
        }
        if (tier == BodyThermalTier.OVERHEATED || tier == BodyThermalTier.HEATSTROKE) {
            val extraThirst = if (tier == BodyThermalTier.HEATSTROKE) 0.055f else 0.025f
            thirst = (thirst - extraThirst * dt).coerceIn(0f, MAX_THIRST)
        }

        tickMoraleAndFocus(dt, isSheltered, nearHeatSource, tier, w)
    }

    private fun tickMoraleAndFocus(
        dt: Float,
        isSheltered: Boolean,
        nearHeatSource: Boolean,
        thermalTier: BodyThermalTier,
        weather: WeatherKind,
    ) {
        val it = moraleMap.entries.iterator()
        while (it.hasNext()) {
            val entry = it.next().value
            val rem = entry.remainingSeconds - dt
            if (rem <= 0f) {
                it.remove()
            } else {
                moraleMap[entry.id] = entry.copy(remainingSeconds = rem)
            }
        }

        val maxWet = limbMap.values.maxOfOrNull { it.wetness } ?: 0f
        if (maxWet >= 45f) {
            recordMoraleEvent("soaked_gear", "Soaked & Cold", -14, 4f, MoraleCategory.ENVIRONMENT)
        }
        when (thermalTier) {
            BodyThermalTier.FROSTBITE, BodyThermalTier.HYPOTHERMIA ->
                recordMoraleEvent("freezing_cold", thermalTier.label, -26, 4f, MoraleCategory.ENVIRONMENT)
            BodyThermalTier.FREEZING ->
                recordMoraleEvent("freezing_cold", "Freezing Chill", -12, 4f, MoraleCategory.ENVIRONMENT)
            BodyThermalTier.HEATSTROKE ->
                recordMoraleEvent("heat_exhaust", "Heatstroke", -24, 4f, MoraleCategory.ENVIRONMENT)
            BodyThermalTier.OVERHEATED ->
                recordMoraleEvent("heat_exhaust", "Sweltering Heat", -10, 4f, MoraleCategory.ENVIRONMENT)
            else -> Unit
        }
        if (nearHeatSource) {
            recordMoraleEvent("hearth_warmth", "Warm Hearth", 12, 5f, MoraleCategory.COMFORT)
        } else if (isSheltered && weather.isWetPrecipitation) {
            recordMoraleEvent("dry_shelter", "Dry Shelter", 6, 4f, MoraleCategory.COMFORT)
        }
        if (painTier == PainTier.SEVERE || painTier == PainTier.AGONIZING) {
            val painPen = if (painTier == PainTier.AGONIZING) -24 else -14
            recordMoraleEvent("pain_misery", painTier.label, painPen, 4f, MoraleCategory.PAIN)
        }
        if (fatigueTier == FatigueTier.EXHAUSTED || wearinessTier == WearinessTier.EXTREME) {
            recordMoraleEvent("exhaustion_misery", "Exhausted", -12, 4f, MoraleCategory.PAIN)
        }

        val targetFocus = (BASELINE_FOCUS + moraleTotal()).coerceIn(MIN_FOCUS, MAX_FOCUS)
        val delta = targetFocus - focus
        val step = (dt * 2.2f).coerceAtLeast(0f)
        focus = if (kotlin.math.abs(delta) <= step) {
            targetFocus
        } else {
            focus + kotlin.math.sign(delta) * step
        }.coerceIn(MIN_FOCUS, MAX_FOCUS)
    }

    /** Picks the most urgent limb needing care when the caller did not target a specific limb. */
    fun bestLimbForItem(itemId: Int, preferred: LimbZone?): LimbZone {
        if (preferred != null) {
            val s = limb(preferred)
            when (itemId) {
                ItemId.SPLINT, ItemId.MAKESHIFT_SPLINT -> if (s.isBroken && !s.isSplinted) return preferred
                ItemId.ANTISEPTIC_VIAL -> if (s.hasDeepBite || s.isInfected) return preferred
                ItemId.BANDAGE, ItemId.HERBAL_POULTICE -> if (s.bleeding != BleedingLevel.NONE || s.ratio < 0.99f) return preferred
                else -> return preferred
            }
        }
        return when (itemId) {
            ItemId.SPLINT, ItemId.MAKESHIFT_SPLINT ->
                allLimbs().firstOrNull { it.isBroken && !it.isSplinted }?.zone ?: (preferred ?: LimbZone.LEFT_LEG)
            ItemId.ANTISEPTIC_VIAL ->
                allLimbs().firstOrNull { it.hasDeepBite }?.zone
                    ?: allLimbs().firstOrNull { it.isInfected }?.zone
                    ?: (preferred ?: LimbZone.TORSO)
            ItemId.TOURNIQUET ->
                allLimbs().firstOrNull { it.bleeding == BleedingLevel.ARTERIAL && !it.tourniquetApplied }?.zone
                    ?: allLimbs().firstOrNull { it.bleeding == BleedingLevel.HEAVY && !it.tourniquetApplied }?.zone
                    ?: (preferred ?: LimbZone.LEFT_ARM)
            ItemId.HEMOSTATIC_POWDER ->
                allLimbs().firstOrNull { it.bleeding == BleedingLevel.ARTERIAL }?.zone
                    ?: allLimbs().firstOrNull { it.bleeding == BleedingLevel.HEAVY }?.zone
                    ?: allLimbs().firstOrNull { it.bleeding == BleedingLevel.LIGHT }?.zone
                    ?: (preferred ?: LimbZone.TORSO)
            ItemId.BANDAGE ->
                allLimbs().firstOrNull { it.bleeding == BleedingLevel.HEAVY }?.zone
                    ?: allLimbs().firstOrNull { it.bleeding == BleedingLevel.LIGHT }?.zone
                    ?: allLimbs().minByOrNull { it.ratio }?.zone
                    ?: LimbZone.TORSO
            else -> allLimbs().minByOrNull { it.ratio }?.zone ?: LimbZone.TORSO
        }
    }

    /** Applies a medical item to [preferredLimb] (or best matching limb) and returns treatment feedback. */
    fun applyMedicalTreatment(
        itemId: Int,
        preferredLimb: LimbZone? = null,
        healthCareLevel: Int = 0,
        woundCareProgress: Float = 0f,
    ): MedicalActionOutcome {
        val skillMult = 1f + (healthCareLevel.coerceIn(0, 10) * 0.08f) + (woundCareProgress.coerceIn(0f, 1f) * 0.20f)
        val zone = bestLimbForItem(itemId, preferredLimb)
        val cur = limb(zone)

        return when (itemId) {
            ItemId.BANDAGE -> {
                if (cur.bleeding == BleedingLevel.ARTERIAL && !cur.tourniquetApplied) {
                    return MedicalActionOutcome(
                        false,
                        "Standard bandage cannot stop arterial bleeding! Use Tourniquet, Hemostatic Powder, or Cauterize.",
                        0xFFEF4444,
                    )
                }
                if (cur.bleeding == BleedingLevel.NONE && cur.currentHp >= cur.maxHp - 0.5f) {
                    return MedicalActionOutcome(false, "${zone.label} doesn't need bandaging", 0xFFF59E0B)
                }
                val heal = (10f * skillMult)
                limbMap[zone] = cur.copy(
                    currentHp = (cur.currentHp + heal).coerceAtMost(cur.maxHp),
                    bleeding = if (cur.bleeding == BleedingLevel.ARTERIAL) cur.bleeding else BleedingLevel.NONE,
                    isBandaged = true,
                )
                pain = (pain - 4f).coerceAtLeast(0f)
                val msg = if (cur.bleeding != BleedingLevel.NONE) {
                    "${zone.label} bandaged — bleeding stopped"
                } else {
                    "${zone.label} dressed (+${heal.roundToInt()} HP)"
                }
                MedicalActionOutcome(true, msg, 0xFF34D399, healthCareXp = 22, woundCareXp = 18)
            }

            ItemId.TOURNIQUET -> {
                if (cur.tourniquetApplied) {
                    return MedicalActionOutcome(false, "${zone.label} already has a tourniquet", 0xFFF59E0B)
                }
                if (cur.bleeding != BleedingLevel.ARTERIAL && cur.bleeding != BleedingLevel.HEAVY) {
                    return MedicalActionOutcome(false, "Tourniquet is only for heavy or arterial bleeds", 0xFFF59E0B)
                }
                limbMap[zone] = cur.copy(
                    tourniquetApplied = true,
                    tourniquetElapsedSec = 0f,
                    tourniquetDamageActive = false,
                )
                pain = (pain + 6f).coerceAtMost(MAX_PAIN)
                MedicalActionOutcome(
                    true,
                    "Tourniquet clamped on ${zone.label}! Seal bleed & remove before ${TOURNIQUET_SAFE_SECONDS.roundToInt()}s.",
                    0xFFF59E0B,
                    healthCareXp = 24,
                    woundCareXp = 20,
                )
            }

            ItemId.HEMOSTATIC_POWDER -> {
                if (cur.bleeding == BleedingLevel.NONE) {
                    return MedicalActionOutcome(false, "${zone.label} is not bleeding", 0xFFF59E0B)
                }
                val wasArterial = cur.bleeding == BleedingLevel.ARTERIAL
                limbMap[zone] = cur.copy(
                    bleeding = BleedingLevel.NONE,
                    isBandaged = true,
                )
                pain = (pain - 3f).coerceAtLeast(0f)
                val msg = if (wasArterial) {
                    "Hemostatic powder sealed arterial bleed on ${zone.label}!"
                } else {
                    "Hemostatic powder clotted bleeding on ${zone.label}."
                }
                MedicalActionOutcome(true, msg, 0xFF10B981, healthCareXp = 32, woundCareXp = 28)
            }

            ItemId.HERBAL_POULTICE -> {
                if (cur.bleeding == BleedingLevel.ARTERIAL && !cur.tourniquetApplied) {
                    return MedicalActionOutcome(false, "Poultice cannot stop arterial bleeding!", 0xFFEF4444)
                }
                val heal = 14f * skillMult
                limbMap[zone] = cur.copy(
                    currentHp = (cur.currentHp + heal).coerceAtMost(cur.maxHp),
                    bleeding = if (cur.bleeding == BleedingLevel.LIGHT) BleedingLevel.NONE else cur.bleeding,
                    isBandaged = true,
                )
                pain = (pain - 8f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "Poultice applied to ${zone.label} (+${heal.roundToInt()} HP)", 0xFF34D399, healthCareXp = 20, woundCareXp = 14)
            }

            ItemId.ANTISEPTIC_VIAL -> {
                if (!cur.hasDeepBite && !cur.isInfected && cur.currentHp >= cur.maxHp - 1f) {
                    return MedicalActionOutcome(false, "No deep bite or wound to disinfect", 0xFFF59E0B)
                }
                val cleanedBite = cur.hasDeepBite
                val heal = 8f * skillMult
                limbMap[zone] = cur.copy(
                    currentHp = (cur.currentHp + heal).coerceAtMost(cur.maxHp),
                    hasDeepBite = false,
                    biteAgeSeconds = 0f,
                )
                if (cur.isInfected) {
                    systemicInfection = (systemicInfection - 15f).coerceAtLeast(0f)
                }
                val msg = if (cleanedBite) {
                    "${zone.label} deep bite disinfected!"
                } else {
                    "${zone.label} cleaned with antiseptic"
                }
                MedicalActionOutcome(true, msg, 0xFF2DD4BF, healthCareXp = 26, woundCareXp = 22)
            }

            ItemId.SPLINT, ItemId.MAKESHIFT_SPLINT -> {
                if (!cur.isBroken) {
                    return MedicalActionOutcome(false, "${zone.label} is not fractured", 0xFFF59E0B)
                }
                if (cur.isSplinted) {
                    return MedicalActionOutcome(false, "${zone.label} is already splinted", 0xFFF59E0B)
                }
                val heal = if (itemId == ItemId.SPLINT) 8f * skillMult else 5f * skillMult
                limbMap[zone] = cur.copy(
                    currentHp = (cur.currentHp + heal).coerceAtMost(cur.maxHp),
                    isSplinted = true,
                )
                pain = (pain - 6f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "${zone.label} immobilized with splint", 0xFF38BDF8, healthCareXp = 32, woundCareXp = 26)
            }

            ItemId.PAINKILLERS -> {
                if (pain <= 1f && painkillerRelief >= 45f) {
                    return MedicalActionOutcome(false, "Pain is already under control", 0xFFF59E0B)
                }
                painkillerRelief = (painkillerRelief + 42f).coerceAtMost(65f)
                pain = (pain - 10f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "Painkillers taken — pain dulled", 0xFFF59E0B, healthCareXp = 12, woundCareXp = 8)
            }

            ItemId.ANTIBIOTICS -> {
                if (!hasInfection && !hasDeepBite) {
                    return MedicalActionOutcome(false, "No active infection to treat", 0xFFF59E0B)
                }
                for (z in LimbZone.entries) {
                    val ls = limb(z)
                    if (ls.isInfected || ls.hasDeepBite) {
                        limbMap[z] = ls.copy(isInfected = false, hasDeepBite = false, biteAgeSeconds = 0f)
                    }
                }
                systemicInfection = (systemicInfection - 55f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "Antibiotics taken — infection suppressed!", 0xFFA78BFA, healthCareXp = 28, woundCareXp = 22)
            }

            ItemId.MEDKIT -> {
                val heal = 34f * skillMult
                limbMap[zone] = cur.copy(
                    currentHp = (cur.currentHp + heal).coerceAtMost(cur.maxHp),
                    bleeding = BleedingLevel.NONE,
                    hasDeepBite = false,
                    biteAgeSeconds = 0f,
                    isBandaged = true,
                )
                // Also gently patch the next most damaged limb
                val second = allLimbs().filter { it.zone != zone }.minByOrNull { it.ratio }
                if (second != null && second.ratio < 0.95f) {
                    limbMap[second.zone] = second.copy(
                        currentHp = (second.currentHp + heal * 0.45f).coerceAtMost(second.maxHp),
                        bleeding = if (second.bleeding == BleedingLevel.LIGHT) BleedingLevel.NONE else second.bleeding,
                        isBandaged = true,
                    )
                }
                pain = (pain - 16f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "Medkit applied to ${zone.label} (+${heal.roundToInt()} HP)", 0xFF34D399, healthCareXp = 34, woundCareXp = 28)
            }

            ItemId.TRAUMA_KIT -> {
                val heal = 52f * skillMult
                for (z in LimbZone.entries) {
                    val ls = limb(z)
                    val amt = if (z == zone) heal else heal * 0.40f
                    limbMap[z] = ls.copy(
                        currentHp = (ls.currentHp + amt).coerceAtMost(ls.maxHp),
                        bleeding = BleedingLevel.NONE,
                        hasDeepBite = false,
                        biteAgeSeconds = 0f,
                        isBandaged = true,
                        isSplinted = if (ls.isBroken) true else ls.isSplinted,
                    )
                }
                pain = (pain - 26f).coerceAtLeast(0f)
                painkillerRelief = (painkillerRelief + 20f).coerceAtMost(65f)
                MedicalActionOutcome(true, "Trauma Kit stabilized all critical wounds!", 0xFF10B981, healthCareXp = 44, woundCareXp = 36)
            }

            else -> MedicalActionOutcome(false, "Cannot apply this item medically", 0xFFF59E0B)
        }
    }

    /** Releases a clamped tourniquet on [zone], warning if an unsealed arterial bleed resumes. */
    fun removeTourniquet(zone: LimbZone): MedicalActionOutcome {
        val cur = limb(zone)
        if (!cur.tourniquetApplied) {
            return MedicalActionOutcome(false, "No tourniquet on ${zone.label}", 0xFF94A3B8)
        }
        limbMap[zone] = cur.copy(
            tourniquetApplied = false,
            tourniquetElapsedSec = 0f,
            tourniquetDamageActive = false,
        )
        return if (cur.bleeding == BleedingLevel.ARTERIAL || cur.bleeding == BleedingLevel.HEAVY) {
            MedicalActionOutcome(true, "Tourniquet removed — ${cur.bleeding.label} resumed on ${zone.label}!", 0xFFEF4444)
        } else {
            MedicalActionOutcome(true, "Tourniquet safely removed from ${zone.label}.", 0xFF34D399)
        }
    }

    /** Emergency field cauterization using a hot blade or soldering iron: seals bleeding at high pain + burn HP cost. */
    fun cauterizeLimb(zone: LimbZone, toolLabel: String): MedicalActionOutcome {
        val cur = limb(zone)
        if (cur.bleeding == BleedingLevel.NONE) {
            return MedicalActionOutcome(false, "${zone.label} is not bleeding", 0xFFF59E0B)
        }
        val burnDmg = if (cur.bleeding == BleedingLevel.ARTERIAL) 9f else 5f
        val nextHp = (cur.currentHp - burnDmg).coerceAtLeast(1f)
        limbMap[zone] = cur.copy(
            currentHp = nextHp,
            bleeding = BleedingLevel.NONE,
        )
        pain = (pain + 24f).coerceAtMost(MAX_PAIN)
        recordMoraleEvent("cauterize", "Cauterized Wound", -14, 180f, MoraleCategory.PAIN)
        return MedicalActionOutcome(
            applied = true,
            message = "Cauterized ${zone.label} with $toolLabel — bleeding seared shut (-${burnDmg.roundToInt()} HP, severe pain)",
            accentHex = 0xFFFB923C,
            healthCareXp = 18,
            woundCareXp = 16,
        )
    }

    /** Applies hydration effects for water bottles, tea, murky water, and moist foods. */
    fun applyHydration(
        itemId: Int,
        rng: Random,
        stomachVulnerabilityMultiplier: Float = 1f,
    ): MedicalActionOutcome {
        return when (itemId) {
            ItemId.WATER_BOTTLE -> {
                thirst = (thirst + 42f).coerceAtMost(MAX_THIRST)
                weariness = (weariness - 4f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "Drank Clean Water (+42% Hydration)", 0xFF38BDF8, survivalXp = 6)
            }
            ItemId.HERBAL_TEA -> {
                thirst = (thirst + 36f).coerceAtMost(MAX_THIRST)
                weariness = (weariness - 10f).coerceAtLeast(0f)
                pain = (pain - 6f).coerceAtLeast(0f)
                MedicalActionOutcome(true, "Drank Herbal Tea (+36% Hydration, eased fatigue)", 0xFF34D399, survivalXp = 8)
            }
            ItemId.MURKY_WATER -> {
                thirst = (thirst + 24f).coerceAtMost(MAX_THIRST)
                val sickChance = (0.35f * stomachVulnerabilityMultiplier).coerceIn(0.15f, 0.85f)
                val sick = rng.nextFloat() < sickChance
                if (sick) {
                    pain = (pain + 12f * stomachVulnerabilityMultiplier).coerceAtMost(MAX_PAIN)
                    systemicInfection = (systemicInfection + 16f * stomachVulnerabilityMultiplier).coerceAtMost(100f)
                    recordMoraleEvent(
                        id = "nausea_stomach",
                        label = "Nausea",
                        bonus = (-12 * stomachVulnerabilityMultiplier).roundToInt(),
                        durationSeconds = 240f,
                        category = MoraleCategory.DISGUST,
                    )
                    MedicalActionOutcome(true, "Drank Murky Water — stomach cramps & contamination!", 0xFFFB7185, survivalXp = 4)
                } else {
                    MedicalActionOutcome(true, "Drank Murky Water (+24% Hydration — boil next time)", 0xFFF59E0B, survivalXp = 4)
                }
            }
            ItemId.CANNED_STEW -> {
                thirst = (thirst + 14f).coerceAtMost(MAX_THIRST)
                MedicalActionOutcome(true, "Hydrated slightly from stew", 0xFF38BDF8)
            }
            ItemId.WILD_BERRIES, ItemId.BERRY_JAM -> {
                thirst = (thirst + 8f).coerceAtMost(MAX_THIRST)
                MedicalActionOutcome(true, "Refreshed by berries", 0xFF38BDF8)
            }
            else -> MedicalActionOutcome(false, "Not a drinkable item", 0xFFF59E0B)
        }
    }

    /**
     * Advances recovery for resting/sleeping [hours].
     * Bandaged limbs heal 2.2x faster; splinted broken limbs gradually mend.
     */
    fun applyRest(
        hours: Float,
        nearCampfire: Boolean,
        sheltered: Boolean,
        onCot: Boolean = false,
        healRateMultiplier: Float = 1f,
        quality: SleepEnvironmentScore? = null,
    ): MedicalActionOutcome {
        val safeHours = hours.coerceIn(0.5f, 12f)
        val envBonus = 1f + (if (nearCampfire) 0.25f else 0f) + (if (sheltered) 0.20f else 0f)
        val qualityMult = quality?.tier?.recoveryMultiplier ?: 1.0f
        val cotFatigueMult = if (onCot) 1.35f else 1.0f
        val cotHealMult = if (onCot) 1.30f else 1.0f
        val floorSorenessPain = if (onCot || sheltered || safeHours < 3f) 0f else 1.5f
        val fatigueRecover = safeHours * 13.5f * envBonus * cotFatigueMult * qualityMult
        val wearinessRecover = safeHours * 18.0f * envBonus * (if (onCot) 1.25f else 1.0f) * qualityMult
        val painRecover = safeHours * 6.5f * envBonus * (if (onCot) 1.25f else 1.0f) * qualityMult

        fatigue = (fatigue - fatigueRecover).coerceAtLeast(0f)
        weariness = (weariness - wearinessRecover).coerceAtLeast(0f)
        pain = (pain - painRecover + floorSorenessPain).coerceIn(0f, MAX_PAIN)
        thirst = (thirst - safeHours * 4.5f).coerceAtLeast(6f)
        tinnitusSeconds = (tinnitusSeconds - safeHours * 60f).coerceAtLeast(0f)

        val traitHealMult = healRateMultiplier.coerceIn(0.45f, 2.0f)
        for (zone in LimbZone.entries) {
            val s = limb(zone)
            val mendedSplint = s.isSplinted && s.currentHp >= s.maxHp * 0.45f
            val baseLimbHeal = safeHours * 2.6f * envBonus * cotHealMult * traitHealMult * qualityMult
            val nextWet = if (sheltered || nearCampfire) (s.wetness - safeHours * 38f).coerceAtLeast(0f) else s.wetness
            val nextTemp = if (sheltered || nearCampfire) {
                (s.temperatureC + (BASELINE_BODY_TEMP_C - s.temperatureC) * 0.85f).coerceIn(25.0f, 38.0f)
            } else {
                s.temperatureC
            }
            if (s.bleeding != BleedingLevel.NONE) {
                limbMap[zone] = s.copy(temperatureC = nextTemp, wetness = nextWet)
                continue
            }
            val healMult = when {
                s.isInfected -> 0.25f
                s.isBroken && !s.isSplinted -> 0.15f
                s.isBroken && s.isSplinted -> 1.15f
                s.isBandaged -> 2.2f
                else -> 1.0f
            }
            val nextHp = (s.currentHp + baseLimbHeal * healMult).coerceAtMost(s.maxHp)
            val mendedAfterHeal = s.isSplinted && nextHp >= s.maxHp * 0.45f
            limbMap[zone] = s.copy(
                currentHp = nextHp,
                isSplinted = if (mendedSplint || mendedAfterHeal) false else s.isSplinted,
                isBandaged = if (nextHp >= s.maxHp - 0.5f) false else s.isBandaged,
                temperatureC = nextTemp,
                wetness = nextWet,
            )
        }

        if (quality != null) {
            val mBonus = quality.tier.moraleBonus
            if (mBonus != 0 && safeHours >= 2f) {
                recordMoraleEvent(
                    id = "rested_sleep",
                    label = "${quality.tier.label} Sleep",
                    bonus = mBonus,
                    durationSeconds = 360f,
                    category = if (mBonus > 0) MoraleCategory.COMFORT else MoraleCategory.PAIN,
                )
            }
        } else if (safeHours >= 3f && (sheltered || onCot)) {
            recordMoraleEvent("rested_sleep", "Well Rested", 15, 360f, MoraleCategory.COMFORT)
        }
        val label = if (safeHours >= 4f) "Slept ${safeHours.roundToInt()}h" else "Rested ${safeHours.roundToInt()}h"
        val tags = ArrayList<String>(4)
        if (quality != null) tags += "${quality.tier.label} ${quality.score}%"
        if (onCot) tags += "cot +35% rest"
        if (nearCampfire) tags += "warmth"
        if (sheltered) tags += "sheltered"
        val bonusText = if (tags.isNotEmpty()) " (${tags.joinToString(", ")})" else ""
        return MedicalActionOutcome(
            applied = true,
            message = "$label$bonusText — Fatigue & wounds recovered",
            accentHex = quality?.tier?.accentHex ?: 0xFF34D399,
            survivalXp = if (safeHours >= 4f) 14 else 6,
        )
    }

    /** Produces immutable HUD projection for Body & Medical menu and compact HUD badges. */
    fun toHudState(
        canSleepSafely: Boolean,
        sleepBlockedReason: String,
        sleepQuality: SleepEnvironmentScore = SleepEnvironmentScore(),
    ): BodyMedicalHudState {
        val alerts = ArrayList<Pair<String, Long>>(10)
        if (hasArterialBleed && hasActiveBleeding) alerts.add("ARTERIAL BLEED" to 0xFFEF4444)
        else if (hasActiveBleeding) alerts.add("BLEEDING" to 0xFFEF4444)
        val shock = bloodShockTier
        if (shock.isHazard) alerts.add("BLOOD ${bloodVolume.roundToInt()}% (${shock.shortLabel})" to shock.accentHex)
        if (limbMap.values.any { it.tourniquetDamageActive }) alerts.add("TQ NECROSIS" to 0xFFEF4444)
        else if (hasTourniquet) alerts.add("TOURNIQUET" to 0xFFF59E0B)
        if (hasInfection) alerts.add("INFECTED" to 0xFFA78BFA)
        if (hasDeepBite) alerts.add("DEEP BITE" to 0xFFFB7185)
        if (hasBrokenLimb) alerts.add("BROKEN LIMB" to 0xFFEF4444)
        if (grabbedTimer > 0f) alerts.add("GRABBED" to 0xFFFB7185)
        if (tinnitusSeconds > 0.5f) alerts.add("TINNITUS ${tinnitusSeconds.roundToInt()}s" to 0xFFF59E0B)
        val therm = bodyThermalTier()
        if (therm.isHazard) alerts.add(therm.shortLabel to therm.accentHex)
        val maxWet = (limbMap.values.maxOfOrNull { it.wetness } ?: 0f).roundToInt().coerceIn(0, 100)
        if (maxWet >= 55 && !therm.isHazard) alerts.add("SOAKED" to 0xFF38BDF8)
        if (painTier == PainTier.SEVERE || painTier == PainTier.AGONIZING) alerts.add(painTier.label.uppercase() to painTier.accentHex)
        if (thirstTier == ThirstTier.DEHYDRATED || thirstTier == ThirstTier.PARCHED) alerts.add(thirstTier.label.uppercase() to thirstTier.accentHex)
        if (fatigueTier == FatigueTier.WEARY || fatigueTier == FatigueTier.EXHAUSTED) alerts.add(fatigueTier.label.uppercase() to fatigueTier.accentHex)
        if (wearinessTier == WearinessTier.HEAVY || wearinessTier == WearinessTier.EXTREME) alerts.add(wearinessTier.label.uppercase() to wearinessTier.accentHex)

        val primary = alerts.firstOrNull()
        return BodyMedicalHudState(
            limbs = allLimbs(),
            overallHealthPercent = (overallHealthRatio() * 100f).roundToInt().coerceIn(0, 100),
            pain = effectivePain.roundToInt(),
            painRelief = painkillerRelief.roundToInt(),
            painTier = painTier,
            systemicInfectionPercent = systemicInfection.roundToInt().coerceIn(0, 100),
            grabbedSeconds = grabbedTimer,
            thirst = thirst,
            thirstTier = thirstTier,
            fatigue = fatigue,
            fatigueTier = fatigueTier,
            weariness = weariness,
            wearinessTier = wearinessTier,
            hasActiveBleeding = hasActiveBleeding,
            hasDeepBite = hasDeepBite,
            hasInfection = hasInfection,
            hasBrokenLimb = hasBrokenLimb,
            urgentAlertCount = alerts.size,
            primaryAlertLabel = primary?.first ?: "",
            primaryAlertAccentHex = primary?.second ?: 0xFF34D399,
            canSleepSafely = canSleepSafely,
            sleepBlockedReason = sleepBlockedReason,
            morale = moraleTotal(),
            focus = focus.roundToInt().coerceIn(0, 200),
            focusXpMultiplier = focusXpMultiplier(),
            moraleEntries = moraleEntries(),
            thermalTier = therm,
            maxWetnessPercent = maxWet,
            isDrying = lastDryingActive,
            tinnitusSeconds = tinnitusSeconds.roundToInt().coerceAtLeast(0),
            earplugsActive = earplugsActive,
            sleepQualityScore = sleepQuality.score,
            sleepQualityTier = sleepQuality.tier,
            sleepQualitySummary = sleepQuality.summary,
            bloodVolumePercent = bloodVolume.roundToInt().coerceIn(0, 100),
            bloodShockTier = shock,
            hasArterialBleed = hasArterialBleed,
            hasTourniquet = hasTourniquet,
            cardio = cardio,
            cardioTier = cardioTier,
            cardioTrend = cardioTrend,
        )
    }

    /** Encodes survival state into a compact key-value token string safe for embedding in metadata blobs. */
    fun serialize(): String {
        val sb = StringBuilder(220)
        sb.append("v2|")
        sb.append(pain.roundToInt()).append(',')
        sb.append(painkillerRelief.roundToInt()).append(',')
        sb.append(systemicInfection.roundToInt()).append(',')
        sb.append(thirst.roundToInt()).append(',')
        sb.append(fatigue.roundToInt()).append(',')
        sb.append(weariness.roundToInt()).append(',')
        sb.append(focus.roundToInt()).append(',')
        sb.append(tinnitusSeconds.roundToInt()).append(',')
        sb.append(if (earplugsActive) 1 else 0).append(',')
        sb.append((bloodVolume * 10f).roundToInt()).append(',')
        sb.append((cardio * 10f).roundToInt())
        for (zone in LimbZone.entries) {
            val s = limb(zone)
            sb.append('|')
            sb.append(zone.shortLabel).append(':')
            sb.append((s.currentHp * 10f).roundToInt()).append(':')
            sb.append(s.bleeding.ordinal).append(':')
            sb.append(if (s.hasDeepBite) 1 else 0).append(':')
            sb.append(s.biteAgeSeconds.roundToInt()).append(':')
            sb.append(if (s.isInfected) 1 else 0).append(':')
            sb.append(if (s.isBandaged) 1 else 0).append(':')
            sb.append(if (s.isSplinted) 1 else 0).append(':')
            sb.append((s.temperatureC * 10f).roundToInt()).append(':')
            sb.append(s.wetness.roundToInt()).append(':')
            sb.append(if (s.tourniquetApplied) 1 else 0).append(':')
            sb.append(s.tourniquetElapsedSec.roundToInt())
        }
        for (m in moraleMap.values.take(10)) {
            val cleanLabel = m.label.replace('|', ' ').replace(':', ' ').replace(';', ' ')
            sb.append("|M:").append(m.id).append(':').append(cleanLabel)
                .append(':').append(m.bonus).append(':').append(m.remainingSeconds.roundToInt())
                .append(':').append(m.category.ordinal)
        }
        return sb.toString()
    }

    /** Restores survival state from [encoded], falling back safely to healthy defaults for legacy/empty saves. */
    fun deserialize(encoded: String?) {
        resetFull()
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split('|')
        if (parts.size < 2 || (parts[0] != "v1" && parts[0] != "v2")) return
        val vitals = parts[1].split(',')
        if (vitals.size >= 6) {
            pain = (vitals[0].toFloatOrNull() ?: 0f).coerceIn(0f, MAX_PAIN)
            painkillerRelief = (vitals[1].toFloatOrNull() ?: 0f).coerceIn(0f, 65f)
            systemicInfection = (vitals[2].toFloatOrNull() ?: 0f).coerceIn(0f, 100f)
            thirst = (vitals[3].toFloatOrNull() ?: MAX_THIRST).coerceIn(0f, MAX_THIRST)
            fatigue = (vitals[4].toFloatOrNull() ?: 0f).coerceIn(0f, MAX_FATIGUE)
            weariness = (vitals[5].toFloatOrNull() ?: 0f).coerceIn(0f, MAX_WEARINESS)
            if (vitals.size >= 7) {
                focus = (vitals[6].toFloatOrNull() ?: BASELINE_FOCUS).coerceIn(MIN_FOCUS, MAX_FOCUS)
            }
            if (vitals.size >= 8) {
                tinnitusSeconds = (vitals[7].toFloatOrNull() ?: 0f).coerceIn(0f, CddaAcousticAndSensory.MAX_TINNITUS_SECONDS)
            }
            if (vitals.size >= 9) {
                earplugsActive = vitals[8] == "1"
            }
            if (vitals.size >= 10) {
                bloodVolume = ((vitals[9].toIntOrNull() ?: 1000) / 10f).coerceIn(0f, MAX_BLOOD_VOLUME)
            }
            if (vitals.size >= 11) {
                cardio = ((vitals[10].toIntOrNull() ?: 500) / 10f).coerceIn(0f, MAX_CARDIO)
            }
        }
        for (i in 2 until parts.size) {
            val fields = parts[i].split(':')
            if (fields.size >= 6 && fields[0] == "M") {
                val id = fields[1]
                val label = fields[2]
                val bonus = (fields[3].toIntOrNull() ?: 0).coerceIn(-60, 60)
                val rem = (fields[4].toFloatOrNull() ?: 0f).coerceIn(1f, 3600f)
                val catOrd = (fields[5].toIntOrNull() ?: 0).coerceIn(0, MoraleCategory.entries.lastIndex)
                if (id.isNotBlank() && bonus != 0) {
                    moraleMap[id] = MoraleEntry(id, label, bonus, rem, MoraleCategory.entries[catOrd])
                }
                continue
            }
            if (fields.size < 8) continue
            val zone = LimbZone.entries.firstOrNull { it.shortLabel == fields[0] } ?: continue
            val hp = ((fields[1].toIntOrNull() ?: (zone.maxHp * 10f).roundToInt()) / 10f).coerceIn(0f, zone.maxHp)
            val bleedOrd = (fields[2].toIntOrNull() ?: 0).coerceIn(0, BleedingLevel.entries.lastIndex)
            val deepBite = fields[3] == "1"
            val biteAge = (fields[4].toFloatOrNull() ?: 0f).coerceAtLeast(0f)
            val infected = fields[5] == "1"
            val bandaged = fields[6] == "1"
            val splinted = fields[7] == "1"
            val tempC = if (fields.size >= 9) {
                ((fields[8].toIntOrNull() ?: 370) / 10f).coerceIn(25.0f, 42.5f)
            } else BASELINE_BODY_TEMP_C
            val wet = if (fields.size >= 10) {
                (fields[9].toFloatOrNull() ?: 0f).coerceIn(0f, 100f)
            } else 0f
            val tqApplied = if (fields.size >= 11) fields[10] == "1" else false
            val tqElapsed = if (fields.size >= 12) (fields[11].toFloatOrNull() ?: 0f).coerceAtLeast(0f) else 0f
            limbMap[zone] = LimbHealthState(
                zone = zone,
                currentHp = hp,
                maxHp = zone.maxHp,
                bleeding = BleedingLevel.entries[bleedOrd],
                hasDeepBite = deepBite,
                biteAgeSeconds = biteAge,
                isInfected = infected,
                isBandaged = bandaged,
                isSplinted = splinted,
                temperatureC = tempC,
                wetness = wet,
                tourniquetApplied = tqApplied,
                tourniquetElapsedSec = tqElapsed,
                tourniquetDamageActive = tqApplied && tqElapsed >= TOURNIQUET_SAFE_SECONDS,
            )
        }
    }
}
