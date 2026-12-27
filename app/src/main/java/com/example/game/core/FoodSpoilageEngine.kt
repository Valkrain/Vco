package com.example.game.core

import kotlin.math.roundToInt

/** Perishable food & drink freshness stages for Hardcore CDDA survival. */
enum class FreshnessTier(val label: String, val accentHex: Long) {
    STABLE("Stable", 0xFF94A3B8),
    FRESH("Fresh", 0xFF34D399),
    OLD("Old", 0xFFF59E0B),
    ROTTEN("Rotten", 0xFFEF4444),
}

/** Result of evaluating an item slot's freshness & consumption effects. */
data class FoodConsumeEvaluation(
    val tier: FreshnessTier,
    val hungerScale: Float,
    val healScale: Float,
    val painDelta: Float,
    val infectionDelta: Float,
    val moraleId: String,
    val moraleLabel: String,
    val moraleBonus: Int,
    val moraleDurationSec: Float,
    val moraleCategory: MoraleCategory,
)

/**
 * Temperature- and cellar-coupled food spoilage engine calibrated to the 40-minute active day/night cycle.
 */
object FoodSpoilageEngine {
    const val UNDERGROUND_ROT_MULTIPLIER = 0.30f

    /**
     * Nominal shelf life in seconds at ~18°C room temperature.
     * Returns `0f` for non-perishables / shelf-stable preserved goods (Canned, Pickled, Jam, Sealed, Water, Tea).
     */
    fun maxShelfLifeSeconds(itemId: Int): Float = when (itemId) {
        // Fresh forage, raw fruit & uncooked meats rot fastest (~0.75–1.0 extended day)
        ItemId.RAW_BEEF, ItemId.RAW_PORK, ItemId.RAW_COD, ItemId.RAW_SALMON -> 1800f
        ItemId.WILD_BERRIES, ItemId.APPLE, ItemId.MELON_SLICE -> 2400f

        // Cooked & baked meals last ~1.5 extended days unchilled
        ItemId.COOKED_RATION,
        ItemId.MUSHROOM_STEW,
        ItemId.COOKED_BEEF,
        ItemId.COOKED_PORK,
        ItemId.COOKED_COD,
        ItemId.COOKED_SALMON,
        ItemId.BREAD,
        ItemId.MILK_BUCKET,
        -> 3600f

        // Smoked & dehydrated hearth foods last 7 extended days
        ItemId.DRIED_BERRIES,
        ItemId.SMOKED_RATION,
        -> 16800f

        // Canned, pickled, jammed, sealed jars, bottled water & medicinal teas never rot
        else -> 0f
    }

    fun isPerishable(itemId: Int): Boolean = maxShelfLifeSeconds(itemId) > 0f

    /** Returns true for hot/comforting cooked meals and drinks that grant positive morale when not rotten. */
    fun isHotComfortMeal(itemId: Int): Boolean = when (itemId) {
        ItemId.COOKED_RATION,
        ItemId.CANNED_STEW,
        ItemId.HERBAL_TEA,
        ItemId.SMOKED_RATION,
        ItemId.PRESERVED_MEAL,
        ItemId.COOKED_BEEF,
        ItemId.COOKED_PORK,
        ItemId.MUSHROOM_STEW,
        -> true
        else -> false
    }

    /**
     * Temperature-aware spoilage multiplier:
     * - Heatwaves (>22°C) accelerate rot aggressively up to 2.8×
     * - Winter cold (<14°C) slows rot down to 0.15×
     * - Underground cellars (`Y < 0`) preserve at <= 0.30× rot rate
     */
    fun rotRateMultiplier(ambientTempC: Float, isUnderground: Boolean): Float {
        val tempRate = when {
            ambientTempC > 22f -> 1.0f + ((ambientTempC - 22f) / 10f) * 1.15f
            ambientTempC < 14f -> 1.0f - ((14f - ambientTempC) / 22f) * 0.72f
            else -> 1.0f
        }.coerceIn(0.15f, 2.80f)
        return if (isUnderground) {
            (tempRate * UNDERGROUND_ROT_MULTIPLIER).coerceIn(0.12f, UNDERGROUND_ROT_MULTIPLIER)
        } else {
            tempRate
        }
    }

    fun tierFor(slot: InventorySlot): FreshnessTier {
        if (slot.isEmpty) return FreshnessTier.STABLE
        val maxLife = maxShelfLifeSeconds(slot.itemId)
        if (maxLife <= 0f) return FreshnessTier.STABLE
        val remRatio = ((maxLife - slot.spoilSeconds.coerceAtLeast(0f)) / maxLife).coerceIn(0f, 1f)
        return when {
            remRatio <= 0f -> FreshnessTier.ROTTEN
            remRatio < 0.50f -> FreshnessTier.OLD
            else -> FreshnessTier.FRESH
        }
    }

    /** Remaining freshness fraction `[0f..1f]` (`1f` = brand new, `0f` = rotten; `1f` for non-perishables). */
    fun freshnessFraction(slot: InventorySlot): Float {
        val maxLife = maxShelfLifeSeconds(slot.itemId)
        if (maxLife <= 0f) return 1f
        return ((maxLife - slot.spoilSeconds.coerceAtLeast(0f)) / maxLife).coerceIn(0f, 1f)
    }

    const val FREEZE_TEMP_C = 0f

    /** True for foods and liquids that freeze solid below 0°C when unheated. */
    fun isFreezable(itemId: Int): Boolean =
        isPerishable(itemId) ||
            itemId == ItemId.WATER_BOTTLE ||
            itemId == ItemId.MURKY_WATER ||
            itemId == ItemId.HERBAL_TEA ||
            itemId == ItemId.WATER_JERRYCAN ||
            itemId == ItemId.COOKING_POT ||
            itemId == ItemId.METAL_CANTEEN ||
            itemId == ItemId.MILK_BUCKET

    /** True when the item freezes due to sub-zero ambient temperature and lacks nearby heat/fridge thaw. */
    fun isFrozen(
        itemId: Int,
        ambientTempC: Float,
        nearHeat: Boolean = false,
        inPoweredFridge: Boolean = false,
    ): Boolean {
        if (!isFreezable(itemId)) return false
        if (nearHeat || inPoweredFridge) return false
        return ambientTempC < FREEZE_TEMP_C
    }

    /** Human-readable shelf status badge (e.g., "FROZEN", "FRESH 38m", "OLD 9m", "ROTTEN"). */
    fun badgeLabel(
        slot: InventorySlot,
        ambientTempC: Float = 18f,
        nearHeat: Boolean = false,
    ): String? {
        if (slot.isEmpty) return null
        if (isFrozen(slot.itemId, ambientTempC, nearHeat = nearHeat)) return "FROZEN"
        val maxLife = maxShelfLifeSeconds(slot.itemId)
        if (maxLife <= 0f) return null
        val tier = tierFor(slot)
        if (tier == FreshnessTier.ROTTEN) return "ROTTEN"
        val remSec = (maxLife - slot.spoilSeconds).coerceAtLeast(0f).roundToInt()
        val timeHint = when {
            remSec >= 3600 -> "${remSec / 3600}h"
            remSec >= 60 -> "${remSec / 60}m"
            else -> "${remSec}s"
        }
        return "${tier.label.uppercase()} $timeHint"
    }

    /** Weighted average `spoilSeconds` when merging two matching perishable stacks. */
    fun blendSpoilSeconds(
        existingCount: Int,
        existingSpoil: Float,
        addedCount: Int,
        addedSpoil: Float,
    ): Float {
        val total = existingCount + addedCount
        if (total <= 0) return 0f
        return ((existingCount * existingSpoil.coerceAtLeast(0f)) +
            (addedCount * addedSpoil.coerceAtLeast(0f))) / total.toFloat()
    }

    /** Advances spoilage age on an inventory slot array in place; returns true if any slot transitioned into ROTTEN. */
    fun advanceSlots(
        slots: Array<InventorySlot>,
        dtSeconds: Float,
        ambientTempC: Float,
        isUnderground: Boolean,
        nearHeat: Boolean = false,
        inPoweredFridge: Boolean = false,
    ): Boolean {
        if (dtSeconds <= 0f) return false
        val rate = rotRateMultiplier(ambientTempC, isUnderground)
        val delta = dtSeconds * rate
        var newlyRotted = false
        for (i in slots.indices) {
            val s = slots[i]
            if (s.isEmpty) continue
            if (isFrozen(s.itemId, ambientTempC, nearHeat = nearHeat, inPoweredFridge = inPoweredFridge)) continue
            val maxLife = maxShelfLifeSeconds(s.itemId)
            if (maxLife <= 0f) continue
            val cap = maxLife * 1.05f
            if (s.spoilSeconds >= cap) continue
            val wasRotten = s.spoilSeconds >= maxLife
            val nextSpoil = (s.spoilSeconds + delta).coerceAtMost(cap)
            if (!wasRotten && nextSpoil >= maxLife) newlyRotted = true
            slots[i] = s.copy(spoilSeconds = nextSpoil)
        }
        return newlyRotted
    }

    /** Advances spoilage across all storage containers using each chest's Y elevation for cool cellar detection. */
    fun advanceContainers(
        chestInventories: Map<Int, Array<InventorySlot>>,
        dtSeconds: Float,
        ambientTempC: Float,
        unpackY: (Int) -> Int,
    ) {
        if (dtSeconds <= 0f || chestInventories.isEmpty()) return
        for ((packed, arr) in chestInventories) {
            val isCellar = unpackY(packed) < 0
            advanceSlots(arr, dtSeconds, ambientTempC, isUnderground = isCellar)
        }
    }

    /** Evaluates food/drink consumption nutrition, stomach hazard, and morale modifier. */
    fun evaluateConsumption(itemId: Int, tier: FreshnessTier): FoodConsumeEvaluation {
        if (tier == FreshnessTier.ROTTEN) {
            return FoodConsumeEvaluation(
                tier = FreshnessTier.ROTTEN,
                hungerScale = 0.25f,
                healScale = 0f,
                painDelta = 18f,
                infectionDelta = 22f,
                moraleId = "ate_rotten",
                moraleLabel = "Ate Rotten Food",
                moraleBonus = -35,
                moraleDurationSec = 360f,
                moraleCategory = MoraleCategory.DISGUST,
            )
        }
        if (tier == FreshnessTier.OLD) {
            return FoodConsumeEvaluation(
                tier = FreshnessTier.OLD,
                hungerScale = 0.75f,
                healScale = 0.40f,
                painDelta = 2f,
                infectionDelta = 0f,
                moraleId = "ate_stale",
                moraleLabel = "Stale Meal",
                moraleBonus = -6,
                moraleDurationSec = 150f,
                moraleCategory = MoraleCategory.DISGUST,
            )
        }
        return when {
            itemId == ItemId.HERBAL_TEA -> FoodConsumeEvaluation(
                tier = tier,
                hungerScale = 1f,
                healScale = 1f,
                painDelta = 0f,
                infectionDelta = 0f,
                moraleId = "warm_tea",
                moraleLabel = "Soothing Herbal Tea",
                moraleBonus = 14,
                moraleDurationSec = 300f,
                moraleCategory = MoraleCategory.FOOD,
            )
            itemId == ItemId.BERRY_JAM -> FoodConsumeEvaluation(
                tier = tier,
                hungerScale = 1f,
                healScale = 1f,
                painDelta = 0f,
                infectionDelta = 0f,
                moraleId = "sweet_jam",
                moraleLabel = "Sweet Berry Jam",
                moraleBonus = 12,
                moraleDurationSec = 260f,
                moraleCategory = MoraleCategory.FOOD,
            )
            isHotComfortMeal(itemId) -> FoodConsumeEvaluation(
                tier = tier,
                hungerScale = 1f,
                healScale = 1f,
                painDelta = 0f,
                infectionDelta = 0f,
                moraleId = "hot_meal",
                moraleLabel = "Hot Nutritious Meal",
                moraleBonus = 18,
                moraleDurationSec = 360f,
                moraleCategory = MoraleCategory.FOOD,
            )
            itemId == ItemId.MURKY_WATER -> FoodConsumeEvaluation(
                tier = tier,
                hungerScale = 1f,
                healScale = 1f,
                painDelta = 0f,
                infectionDelta = 0f,
                moraleId = "murky_drink",
                moraleLabel = "Unboiled Water",
                moraleBonus = -8,
                moraleDurationSec = 140f,
                moraleCategory = MoraleCategory.DISGUST,
            )
            else -> FoodConsumeEvaluation(
                tier = tier,
                hungerScale = 1f,
                healScale = 1f,
                painDelta = 0f,
                infectionDelta = 0f,
                moraleId = "fresh_snack",
                moraleLabel = "Fresh Food",
                moraleBonus = 5,
                moraleDurationSec = 180f,
                moraleCategory = MoraleCategory.FOOD,
            )
        }
    }
}
