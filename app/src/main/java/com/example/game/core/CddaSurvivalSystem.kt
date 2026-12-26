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

/** Per-limb health and trauma status. */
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
) {
    val ratio: Float get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f
    val isBroken: Boolean get() = !zone.vital && currentHp <= 0.01f
    val needsAttention: Boolean
        get() = bleeding != BleedingLevel.NONE || hasDeepBite || isInfected || (isBroken && !isSplinted) || ratio < 0.65f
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

        /** Canonical ordered list of CDDA medical treatment items. */
        val MEDICAL_ITEM_IDS: List<Int> = listOf(
            ItemId.BANDAGE,
            ItemId.HERBAL_POULTICE,
            ItemId.ANTISEPTIC_VIAL,
            ItemId.SPLINT,
            ItemId.MAKESHIFT_SPLINT,
            ItemId.PAINKILLERS,
            ItemId.ANTIBIOTICS,
            ItemId.MEDKIT,
            ItemId.TRAUMA_KIT,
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

    fun limb(zone: LimbZone): LimbHealthState = limbMap[zone] ?: LimbHealthState(zone)

    fun allLimbs(): List<LimbHealthState> = LimbZone.entries.map { limb(it) }

    fun resetFull() {
        LimbZone.entries.forEach { limbMap[it] = LimbHealthState(it) }
        pain = 0f
        painkillerRelief = 0f
        systemicInfection = 0f
        grabbedTimer = 0f
        thirst = MAX_THIRST
        fatigue = 0f
        weariness = 0f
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

    val isVitalDead: Boolean
        get() = limb(LimbZone.HEAD).currentHp <= 0.01f || limb(LimbZone.TORSO).currentHp <= 0.01f

    val hasActiveBleeding: Boolean
        get() = limbMap.values.any { it.bleeding != BleedingLevel.NONE }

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

    /** Total CDDA speed penalty from pain, fractures, thirst, fatigue, weariness, and grapple. */
    fun speedPenaltyPoints(): Int {
        var pen = 0
        pen += (effectivePain * 0.38f).roundToInt()
        val brokenLegs = listOf(limb(LimbZone.LEFT_LEG), limb(LimbZone.RIGHT_LEG))
        for (leg in brokenLegs) {
            if (leg.isBroken) pen += if (leg.isSplinted) 12 else 26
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
        if (grabbedTimer > 0f) pen += 28
        return pen.coerceIn(0, 72)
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
        if (dmg >= 4f && rng.nextFloat() < heavyBleedChance) {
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

    /** Records physical exertion (sprinting, melee swings, mining, heavy hauling) into Weariness. */
    fun addExertion(amount: Float) {
        if (amount <= 0f) return
        weariness = (weariness + amount).coerceIn(0f, MAX_WEARINESS)
    }

    /** Advances wounds, bleeding, bites/infection, pain, thirst, fatigue, and weariness by [dt] seconds. */
    fun tick(
        dt: Float,
        isMoving: Boolean,
        isRunningOrSprinting: Boolean,
        isOverburdened: Boolean,
        nearCampfire: Boolean,
    ) {
        if (dt <= 0f) return
        if (grabbedTimer > 0f) grabbedTimer = (grabbedTimer - dt).coerceAtLeast(0f)

        // Painkiller decay & gentle natural pain recovery when not actively bleeding/infected
        if (painkillerRelief > 0f) {
            painkillerRelief = (painkillerRelief - dt * 0.08f).coerceAtLeast(0f)
        }
        if (!hasActiveBleeding && !hasInfection && pain > 0f) {
            pain = (pain - dt * 0.06f).coerceAtLeast(0f)
        }

        // Per-limb bleeding, deep bite -> infection escalation, and slow bandaged recovery
        var anyInfectedLimb = false
        for (zone in LimbZone.entries) {
            var s = limb(zone)
            var hp = s.currentHp
            var bleed = s.bleeding
            var bite = s.hasDeepBite
            var biteAge = s.biteAgeSeconds
            var infected = s.isInfected

            if (bleed != BleedingLevel.NONE) {
                hp = (hp - bleed.hpDrainPerSec * dt).coerceAtLeast(0f)
                pain = (pain + bleed.painPerSec * dt).coerceAtMost(MAX_PAIN)
                // Light bleeding may eventually clot on its own if bandaged
                if (s.isBandaged && bleed == BleedingLevel.LIGHT) {
                    bleed = BleedingLevel.NONE
                }
            } else if (s.isBandaged && !infected && hp < s.maxHp && (!s.isBroken || s.isSplinted)) {
                hp = (hp + dt * 0.055f).coerceAtMost(s.maxHp)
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
            )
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

        // Thirst drain (faster while sprinting, burdened, or dehydrated)
        val thirstMult = 1f +
            (if (isRunningOrSprinting) 0.75f else if (isMoving) 0.2f else 0f) +
            (if (isOverburdened) 0.35f else 0f) +
            (if (nearCampfire) 0.1f else 0f)
        thirst = (thirst - THIRST_DRAIN_PER_SEC * thirstMult * dt).coerceIn(0f, MAX_THIRST)
        if (thirst <= 2f) {
            val torso = limb(LimbZone.TORSO)
            limbMap[LimbZone.TORSO] = torso.copy(currentHp = (torso.currentHp - dt * 0.08f).coerceAtLeast(1f))
        }

        // Fatigue builds steadily over waking hours
        val fatigueMult = 1f + (if (isRunningOrSprinting) 0.45f else 0f) + (if (isOverburdened) 0.25f else 0f)
        fatigue = (fatigue + FATIGUE_GAIN_PER_SEC * fatigueMult * dt).coerceIn(0f, MAX_FATIGUE)

        // Weariness rises during sustained heavy movement and eases gently when resting still
        if (isRunningOrSprinting) {
            weariness = (weariness + dt * (0.28f + if (isOverburdened) 0.16f else 0f)).coerceIn(0f, MAX_WEARINESS)
        } else if (isMoving && isOverburdened) {
            weariness = (weariness + dt * 0.12f).coerceIn(0f, MAX_WEARINESS)
        } else if (!isMoving) {
            val restRate = if (nearCampfire) 0.34f else 0.20f
            weariness = (weariness - dt * restRate).coerceIn(0f, MAX_WEARINESS)
        }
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
                if (cur.bleeding == BleedingLevel.NONE && cur.currentHp >= cur.maxHp - 0.5f) {
                    return MedicalActionOutcome(false, "${zone.label} doesn't need bandaging", 0xFFF59E0B)
                }
                val heal = (10f * skillMult)
                limbMap[zone] = cur.copy(
                    currentHp = (cur.currentHp + heal).coerceAtMost(cur.maxHp),
                    bleeding = BleedingLevel.NONE,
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

            ItemId.HERBAL_POULTICE -> {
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

    /** Applies hydration effects for water bottles, tea, murky water, and moist foods. */
    fun applyHydration(itemId: Int, rng: Random): MedicalActionOutcome {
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
                val sick = rng.nextFloat() < 0.35f
                if (sick) {
                    pain = (pain + 12f).coerceAtMost(MAX_PAIN)
                    systemicInfection = (systemicInfection + 16f).coerceAtMost(100f)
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
    ): MedicalActionOutcome {
        val safeHours = hours.coerceIn(0.5f, 12f)
        val envBonus = 1f + (if (nearCampfire) 0.25f else 0f) + (if (sheltered) 0.20f else 0f)
        val cotFatigueMult = if (onCot) 1.35f else 1.0f
        val cotHealMult = if (onCot) 1.30f else 1.0f
        val floorSorenessPain = if (onCot || sheltered || safeHours < 3f) 0f else 1.5f
        val fatigueRecover = safeHours * 13.5f * envBonus * cotFatigueMult
        val wearinessRecover = safeHours * 18.0f * envBonus * (if (onCot) 1.25f else 1.0f)
        val painRecover = safeHours * 6.5f * envBonus * (if (onCot) 1.25f else 1.0f)

        fatigue = (fatigue - fatigueRecover).coerceAtLeast(0f)
        weariness = (weariness - wearinessRecover).coerceAtLeast(0f)
        pain = (pain - painRecover + floorSorenessPain).coerceIn(0f, MAX_PAIN)
        thirst = (thirst - safeHours * 4.5f).coerceAtLeast(6f)

        val baseLimbHeal = safeHours * 2.6f * envBonus * cotHealMult
        for (zone in LimbZone.entries) {
            val s = limb(zone)
            if (s.bleeding != BleedingLevel.NONE) continue
            val healMult = when {
                s.isInfected -> 0.25f
                s.isBroken && !s.isSplinted -> 0.15f
                s.isBroken && s.isSplinted -> 1.15f
                s.isBandaged -> 2.2f
                else -> 1.0f
            }
            val nextHp = (s.currentHp + baseLimbHeal * healMult).coerceAtMost(s.maxHp)
            val mendedSplint = s.isSplinted && nextHp >= s.maxHp * 0.45f
            limbMap[zone] = s.copy(
                currentHp = nextHp,
                isSplinted = if (mendedSplint) false else s.isSplinted,
                isBandaged = if (nextHp >= s.maxHp - 0.5f) false else s.isBandaged,
            )
        }

        val label = if (safeHours >= 4f) "Slept ${safeHours.roundToInt()}h" else "Rested ${safeHours.roundToInt()}h"
        val tags = ArrayList<String>(3)
        if (onCot) tags += "cot +35% rest"
        if (nearCampfire) tags += "warmth"
        if (sheltered) tags += "sheltered"
        val bonusText = if (tags.isNotEmpty()) " (${tags.joinToString(", ")})" else ""
        return MedicalActionOutcome(
            applied = true,
            message = "$label$bonusText — Fatigue & wounds recovered",
            accentHex = 0xFF34D399,
            survivalXp = if (safeHours >= 4f) 14 else 6,
        )
    }

    /** Produces immutable HUD projection for Body & Medical menu and compact HUD badges. */
    fun toHudState(canSleepSafely: Boolean, sleepBlockedReason: String): BodyMedicalHudState {
        val alerts = ArrayList<Pair<String, Long>>(5)
        if (hasActiveBleeding) alerts.add("BLEEDING" to 0xFFEF4444)
        if (hasInfection) alerts.add("INFECTED" to 0xFFA78BFA)
        if (hasDeepBite) alerts.add("DEEP BITE" to 0xFFFB7185)
        if (hasBrokenLimb) alerts.add("BROKEN LIMB" to 0xFFEF4444)
        if (grabbedTimer > 0f) alerts.add("GRABBED" to 0xFFFB7185)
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
        )
    }

    /** Encodes survival state into a compact key-value token string safe for embedding in metadata blobs. */
    fun serialize(): String {
        val sb = StringBuilder(160)
        sb.append("v1|")
        sb.append(pain.roundToInt()).append(',')
        sb.append(painkillerRelief.roundToInt()).append(',')
        sb.append(systemicInfection.roundToInt()).append(',')
        sb.append(thirst.roundToInt()).append(',')
        sb.append(fatigue.roundToInt()).append(',')
        sb.append(weariness.roundToInt())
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
            sb.append(if (s.isSplinted) 1 else 0)
        }
        return sb.toString()
    }

    /** Restores survival state from [encoded], falling back safely to healthy defaults for legacy/empty saves. */
    fun deserialize(encoded: String?) {
        resetFull()
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split('|')
        if (parts.size < 2 || parts[0] != "v1") return
        val vitals = parts[1].split(',')
        if (vitals.size >= 6) {
            pain = (vitals[0].toFloatOrNull() ?: 0f).coerceIn(0f, MAX_PAIN)
            painkillerRelief = (vitals[1].toFloatOrNull() ?: 0f).coerceIn(0f, 65f)
            systemicInfection = (vitals[2].toFloatOrNull() ?: 0f).coerceIn(0f, 100f)
            thirst = (vitals[3].toFloatOrNull() ?: MAX_THIRST).coerceIn(0f, MAX_THIRST)
            fatigue = (vitals[4].toFloatOrNull() ?: 0f).coerceIn(0f, MAX_FATIGUE)
            weariness = (vitals[5].toFloatOrNull() ?: 0f).coerceIn(0f, MAX_WEARINESS)
        }
        for (i in 2 until parts.size) {
            val fields = parts[i].split(':')
            if (fields.size < 8) continue
            val zone = LimbZone.entries.firstOrNull { it.shortLabel == fields[0] } ?: continue
            val hp = ((fields[1].toIntOrNull() ?: (zone.maxHp * 10f).roundToInt()) / 10f).coerceIn(0f, zone.maxHp)
            val bleedOrd = (fields[2].toIntOrNull() ?: 0).coerceIn(0, BleedingLevel.entries.lastIndex)
            val deepBite = fields[3] == "1"
            val biteAge = (fields[4].toFloatOrNull() ?: 0f).coerceAtLeast(0f)
            val infected = fields[5] == "1"
            val bandaged = fields[6] == "1"
            val splinted = fields[7] == "1"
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
            )
        }
    }
}
