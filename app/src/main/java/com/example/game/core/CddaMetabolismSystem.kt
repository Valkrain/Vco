package com.example.game.core

import kotlin.math.roundToInt

/** Weight status derived from daily caloric reserve balance. */
enum class WeightTier(val label: String, val accentHex: Long) {
    UNDERWEIGHT("Underweight", 0xFFF59E0B),
    HEALTHY("Healthy", 0xFF34D399),
    OVERWEIGHT("Overweight", 0xFFF59E0B),
}

/** Composite micronutrient tier encouraging varied fresh, cooked, and preserved diets. */
enum class VitaminTier(val label: String, val accentHex: Long) {
    DEFICIENT("Deficient", 0xFFEF4444),
    LOW("Low", 0xFFF59E0B),
    HEALTHY("Healthy", 0xFF34D399),
}

/** Dependency / withdrawal tier from repeated painkiller or stimulant use. */
enum class DependencyTier(val label: String, val accentHex: Long) {
    NONE("Clear", 0xFF34D399),
    TOLERANT("Tolerant", 0xFFF59E0B),
    DEPENDENT("Dependent", 0xFFFB7185),
    WITHDRAWAL("Withdrawal", 0xFFEF4444),
}

/** Clear wound infection escalation stage derived from limb bite & systemic infection state. */
enum class InfectionStage(val label: String, val accentHex: Long, val tip: String) {
    NONE("No Infection", 0xFF34D399, ""),
    EXPOSED("Deep Bite", 0xFFF59E0B, "Clean with Antiseptic before infection sets in."),
    INFECTED("Infected", 0xFFFB7185, "Apply Antibiotics or Antiseptic and rest warmly."),
    SEPSIS("Sepsis Risk", 0xFFEF4444, "Critical infection! Take Antibiotics immediately."),
}

/** UI-friendly metabolism & medical summary carried inside [HudSnapshot]. */
data class CddaMetabolismHudState(
    val caloriesReserve: Float = 0f,
    val weightTier: WeightTier = WeightTier.HEALTHY,
    val vitamins: Float = CddaMetabolismState.MAX_METER,
    val vitaminTier: VitaminTier = VitaminTier.HEALTHY,
    val dependency: Float = 0f,
    val withdrawalSeconds: Float = 0f,
    val dependencyTier: DependencyTier = DependencyTier.NONE,
    val infectionStage: InfectionStage = InfectionStage.NONE,
    val warningTip: String = "",
) {
    val hasActiveWarning: Boolean
        get() = weightTier != WeightTier.HEALTHY ||
            vitaminTier != VitaminTier.HEALTHY ||
            dependencyTier != DependencyTier.NONE ||
            infectionStage != InfectionStage.NONE
}

/**
 * Balanced Cataclysm v4 metabolism, micronutrient balance, and painkiller/stimulant dependency state.
 * Clear amber/red warnings appear early before mild movement/morale nudges escalate.
 */
class CddaMetabolismState {
    /** Reserve window around healthy baseline (`0f`): `-2000f..+6000f`. */
    var caloriesReserve: Float = 0f
        private set

    /** Composite micronutrient balance (`0f..100f`). */
    var vitamins: Float = 82f
        private set

    /** Accumulated painkiller / stimulant dependency (`0f..100f`). */
    var dependency: Float = 0f
        private set

    /** Remaining active withdrawal penalty timer in seconds. */
    var withdrawalSeconds: Float = 0f
        private set

    /** Tracks time since the last stimulant/painkiller dose to detect withdrawal onset. */
    var timeSinceLastDoseSeconds: Float = 0f
        private set

    /** Last consumed food item ID to softly discourage monoculture diets. */
    var lastFoodItemId: Int = 0
        private set

    var sameFoodStreak: Int = 0
        private set

    fun reset() {
        caloriesReserve = 0f
        vitamins = 82f
        dependency = 0f
        withdrawalSeconds = 0f
        timeSinceLastDoseSeconds = 0f
        lastFoodItemId = 0
        sameFoodStreak = 0
    }

    val weightTier: WeightTier
        get() = when {
            caloriesReserve <= UNDERWEIGHT_THRESHOLD -> WeightTier.UNDERWEIGHT
            caloriesReserve >= OVERWEIGHT_THRESHOLD -> WeightTier.OVERWEIGHT
            else -> WeightTier.HEALTHY
        }

    val vitaminTier: VitaminTier
        get() = when {
            vitamins <= VITAMIN_DEFICIENT_THRESHOLD -> VitaminTier.DEFICIENT
            vitamins <= VITAMIN_LOW_THRESHOLD -> VitaminTier.LOW
            else -> VitaminTier.HEALTHY
        }

    val dependencyTier: DependencyTier
        get() = when {
            withdrawalSeconds > 0.1f -> DependencyTier.WITHDRAWAL
            dependency >= DEPENDENT_THRESHOLD -> DependencyTier.DEPENDENT
            dependency >= TOLERANT_THRESHOLD -> DependencyTier.TOLERANT
            else -> DependencyTier.NONE
        }

    /** Gentle speed multiplier (`0.88f..1.0f`) tuned for balanced survival. */
    val moveSpeedMultiplier: Float
        get() {
            var mult = 1.0f
            when (weightTier) {
                WeightTier.UNDERWEIGHT -> mult *= 0.94f
                WeightTier.OVERWEIGHT -> mult *= 0.96f
                WeightTier.HEALTHY -> {}
            }
            if (vitaminTier == VitaminTier.DEFICIENT) mult *= 0.95f
            if (dependencyTier == DependencyTier.WITHDRAWAL) mult *= 0.93f
            return mult.coerceIn(0.84f, 1.0f)
        }

    /** Daily passive morale nudge based on nutrition & dependency state. */
    val moraleModifier: Int
        get() {
            var delta = 0
            if (vitaminTier == VitaminTier.DEFICIENT) delta -= 10
            else if (vitaminTier == VitaminTier.LOW) delta -= 4
            if (weightTier == WeightTier.UNDERWEIGHT) delta -= 8
            when (dependencyTier) {
                DependencyTier.TOLERANT -> delta -= 3
                DependencyTier.DEPENDENT -> delta -= 8
                DependencyTier.WITHDRAWAL -> delta -= 18
                DependencyTier.NONE -> {}
            }
            return delta
        }

    /** Advances metabolism steadily across elapsed survival seconds. */
    fun tick(dtSeconds: Float, exertionScale: Float = 1.0f) {
        if (dtSeconds <= 0f) return
        val burnRate = BASE_CALORIE_BURN_PER_SEC * exertionScale.coerceIn(0.6f, 2.2f)
        caloriesReserve = (caloriesReserve - burnRate * dtSeconds).coerceIn(MIN_CALORIES, MAX_CALORIES)

        // Vitamins slowly decay over multiple in-game days unless replenished by varied food.
        vitamins = (vitamins - BASE_VITAMIN_DECAY_PER_SEC * dtSeconds).coerceIn(0f, MAX_METER)

        timeSinceLastDoseSeconds += dtSeconds
        if (dependency > 0f) {
            if (timeSinceLastDoseSeconds >= WITHDRAWAL_ONSET_SECONDS && dependency >= DEPENDENT_THRESHOLD) {
                // Start or refresh gentle withdrawal while abstaining from heavy dependency.
                withdrawalSeconds = (withdrawalSeconds + dtSeconds * 0.5f).coerceAtMost(MAX_WITHDRAWAL_SECONDS)
            } else if (withdrawalSeconds > 0f) {
                withdrawalSeconds = (withdrawalSeconds - dtSeconds).coerceAtLeast(0f)
            }
            val decayRate = if (withdrawalSeconds > 0f) DEPENDENCY_DECAY_WITHDRAWAL else DEPENDENCY_DECAY_NORMAL
            dependency = (dependency - decayRate * dtSeconds).coerceAtLeast(0f)
            if (dependency < TOLERANT_THRESHOLD * 0.6f) {
                withdrawalSeconds = (withdrawalSeconds - dtSeconds * 2.5f).coerceAtLeast(0f)
            }
        } else {
            withdrawalSeconds = 0f
        }
    }

    /** Records nutrition from consuming a food/drink item, returning an optional warning string. */
    fun onConsumeFood(itemId: Int, tier: FreshnessTier, hungerGain: Float): String? {
        val calorieGain = calorieValueFor(itemId, hungerGain) * when (tier) {
            FreshnessTier.ROTTEN -> 0.35f
            FreshnessTier.OLD -> 0.80f
            else -> 1.0f
        }
        caloriesReserve = (caloriesReserve + calorieGain).coerceIn(MIN_CALORIES, MAX_CALORIES)

        val isSameFood = itemId != 0 && itemId == lastFoodItemId
        if (isSameFood) {
            sameFoodStreak = (sameFoodStreak + 1).coerceAtMost(8)
        } else {
            lastFoodItemId = itemId
            sameFoodStreak = 1
        }
        val varietyScale = if (sameFoodStreak >= 3) 0.45f else 1.0f
        val baseVitamin = vitaminValueFor(itemId) * when (tier) {
            FreshnessTier.ROTTEN -> 0f
            FreshnessTier.OLD -> 0.5f
            else -> 1.0f
        }
        vitamins = (vitamins + baseVitamin * varietyScale).coerceIn(0f, MAX_METER)

        return when {
            sameFoodStreak >= 4 && baseVitamin > 0f -> "Monotonous diet: vary meals for vitamins."
            vitamins <= VITAMIN_DEFICIENT_THRESHOLD -> "Low vitamins! Eat fruit, veggies, or cooked meals."
            caloriesReserve <= UNDERWEIGHT_THRESHOLD -> "Caloric deficit: eat hearty cooked or smoked food."
            else -> null
        }
    }

    /** Records painkiller or stimulant use; clears acute withdrawal briefly while building dependency. */
    fun onTakeMedication(itemId: Int): String? {
        val depGain = when (itemId) {
            ItemId.PAINKILLERS -> 22f
            ItemId.HERBAL_TEA -> 0f
            else -> 0f
        }
        if (depGain <= 0f) return null
        val wasDependent = dependency >= DEPENDENT_THRESHOLD
        dependency = (dependency + depGain).coerceIn(0f, MAX_METER)
        timeSinceLastDoseSeconds = 0f
        withdrawalSeconds = (withdrawalSeconds - 180f).coerceAtLeast(0f)
        return when {
            wasDependent || dependency >= DEPENDENT_THRESHOLD -> "Painkiller dependency rising! Rest without doses to recover."
            dependency >= TOLERANT_THRESHOLD -> "Building painkiller tolerance — space doses apart."
            else -> null
        }
    }

    /** Computes escalated infection stage directly from current limb and systemic state. */
    fun computeInfectionStage(survival: CddaSurvivalState): InfectionStage {
        val anyInfected = survival.hasInfection
        val anyDeepBite = survival.hasDeepBite
        return when {
            survival.systemicInfection >= 55f -> InfectionStage.SEPSIS
            anyInfected || survival.systemicInfection >= 20f -> InfectionStage.INFECTED
            anyDeepBite -> InfectionStage.EXPOSED
            else -> InfectionStage.NONE
        }
    }

    fun toHudState(survival: CddaSurvivalState): CddaMetabolismHudState {
        val inf = computeInfectionStage(survival)
        val tip = when {
            inf == InfectionStage.SEPSIS || inf == InfectionStage.INFECTED -> inf.tip
            dependencyTier == DependencyTier.WITHDRAWAL -> "Abstain from painkillers and rest to clear withdrawal."
            vitaminTier == VitaminTier.DEFICIENT -> "Eat varied fresh berries, apples, or cooked stew."
            weightTier == WeightTier.UNDERWEIGHT -> "Eat calorie-dense smoked rations or cooked meat."
            dependencyTier == DependencyTier.DEPENDENT -> "Avoid painkillers until dependency fades."
            vitaminTier == VitaminTier.LOW -> "Mix fresh fruit or herbal tea into your diet."
            weightTier == WeightTier.OVERWEIGHT -> "Moderate rations and stay active."
            inf == InfectionStage.EXPOSED -> inf.tip
            else -> ""
        }
        return CddaMetabolismHudState(
            caloriesReserve = caloriesReserve,
            weightTier = weightTier,
            vitamins = vitamins,
            vitaminTier = vitaminTier,
            dependency = dependency,
            withdrawalSeconds = withdrawalSeconds,
            dependencyTier = dependencyTier,
            infectionStage = inf,
            warningTip = tip,
        )
    }

    fun serialize(): String = listOf(
        caloriesReserve.roundToInt().toString(),
        (vitamins * 10f).roundToInt().toString(),
        (dependency * 10f).roundToInt().toString(),
        withdrawalSeconds.roundToInt().toString(),
        timeSinceLastDoseSeconds.roundToInt().toString(),
        lastFoodItemId.toString(),
        sameFoodStreak.toString(),
    ).joinToString(",")

    fun deserialize(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val p = raw.split(',')
        caloriesReserve = p.getOrNull(0)?.toFloatOrNull()?.coerceIn(MIN_CALORIES, MAX_CALORIES) ?: 0f
        vitamins = (p.getOrNull(1)?.toFloatOrNull() ?: 820f) / 10f
        vitamins = vitamins.coerceIn(0f, MAX_METER)
        dependency = (p.getOrNull(2)?.toFloatOrNull() ?: 0f) / 10f
        dependency = dependency.coerceIn(0f, MAX_METER)
        withdrawalSeconds = p.getOrNull(3)?.toFloatOrNull()?.coerceIn(0f, MAX_WITHDRAWAL_SECONDS) ?: 0f
        timeSinceLastDoseSeconds = p.getOrNull(4)?.toFloatOrNull()?.coerceAtLeast(0f) ?: 0f
        lastFoodItemId = p.getOrNull(5)?.toIntOrNull() ?: 0
        sameFoodStreak = p.getOrNull(6)?.toIntOrNull()?.coerceIn(0, 8) ?: 0
    }

    companion object {
        const val MIN_CALORIES = -2000f
        const val MAX_CALORIES = 6000f
        const val MAX_METER = 100f
        const val UNDERWEIGHT_THRESHOLD = -900f
        const val OVERWEIGHT_THRESHOLD = 2800f
        const val VITAMIN_LOW_THRESHOLD = 35f
        const val VITAMIN_DEFICIENT_THRESHOLD = 15f
        const val TOLERANT_THRESHOLD = 35f
        const val DEPENDENT_THRESHOLD = 65f
        const val WITHDRAWAL_ONSET_SECONDS = 240f
        const val MAX_WITHDRAWAL_SECONDS = 480f

        private const val BASE_CALORIE_BURN_PER_SEC = 0.72f
        private const val BASE_VITAMIN_DECAY_PER_SEC = 0.018f
        private const val DEPENDENCY_DECAY_NORMAL = 0.06f
        private const val DEPENDENCY_DECAY_WITHDRAWAL = 0.14f

        fun calorieValueFor(itemId: Int, fallbackHungerGain: Float): Float = when (itemId) {
            ItemId.SMOKED_RATION, ItemId.COOKED_RATION, ItemId.PRESERVED_MEAL -> 520f
            ItemId.COOKED_BEEF, ItemId.COOKED_PORK, ItemId.MUSHROOM_STEW -> 480f
            ItemId.CANNED_STEW, ItemId.CANNED_FOOD -> 410f
            ItemId.COOKED_COD, ItemId.COOKED_SALMON, ItemId.BREAD -> 340f
            ItemId.DRIED_BERRIES, ItemId.BERRY_JAM -> 260f
            ItemId.APPLE, ItemId.WILD_BERRIES, ItemId.MELON_SLICE -> 170f
            ItemId.WATER_BOTTLE, ItemId.MURKY_WATER, ItemId.HERBAL_TEA, ItemId.WATER_JERRYCAN -> 0f
            else -> (fallbackHungerGain * 40f).coerceIn(0f, 500f)
        }

        fun vitaminValueFor(itemId: Int): Float = when (itemId) {
            ItemId.WILD_BERRIES, ItemId.APPLE, ItemId.MELON_SLICE -> 18f
            ItemId.BERRY_JAM, ItemId.DRIED_BERRIES, ItemId.HERBAL_TEA -> 15f
            ItemId.MUSHROOM_STEW, ItemId.CANNED_STEW, ItemId.COOKED_RATION, ItemId.PRESERVED_MEAL -> 14f
            ItemId.COOKED_BEEF, ItemId.COOKED_PORK, ItemId.COOKED_COD, ItemId.COOKED_SALMON -> 10f
            ItemId.SMOKED_RATION -> 9f
            ItemId.CANNED_FOOD, ItemId.BREAD -> 5f
            else -> 0f
        }
    }
}
