package com.example.game.core

import kotlin.random.Random

/** Outcome of using a fragile primitive tool once. */
data class PrimitiveToolUseResult(
    val nextDurability: Int,
    val destroyed: Boolean,
    val snappedByChance: Boolean,
    val wornOut: Boolean,
)

/**
 * Pure fragility rules for early-game Cataclysm primitive tools crafted from
 * wood, stone/rubble, and cordage/duct tape.
 */
object CddaPrimitiveTools {
    const val STONE_KNIFE_MAX_DURABILITY = 14
    const val PRIMITIVE_PRYBAR_MAX_DURABILITY = 12
    const val STONE_HAMMER_MAX_DURABILITY = 16

    const val STONE_KNIFE_SNAP_CHANCE = 0.08f
    const val PRIMITIVE_PRYBAR_SNAP_CHANCE = 0.15f
    const val STONE_HAMMER_SNAP_CHANCE = 0.15f

    val ALL_IDS: Set<Int> = setOf(
        ItemId.STONE_KNIFE,
        ItemId.PRIMITIVE_PRYBAR,
        ItemId.STONE_HAMMER,
    )

    fun isPrimitiveTool(itemId: Int): Boolean = itemId in ALL_IDS

    fun maxDurabilityFor(itemId: Int): Int? = when (itemId) {
        ItemId.STONE_KNIFE -> STONE_KNIFE_MAX_DURABILITY
        ItemId.PRIMITIVE_PRYBAR -> PRIMITIVE_PRYBAR_MAX_DURABILITY
        ItemId.STONE_HAMMER -> STONE_HAMMER_MAX_DURABILITY
        else -> null
    }

    fun defaultCraftedDurability(itemId: Int): Int = maxDurabilityFor(itemId) ?: 0

    fun breakChanceOnUse(itemId: Int): Float = when (itemId) {
        ItemId.STONE_KNIFE -> STONE_KNIFE_SNAP_CHANCE
        ItemId.PRIMITIVE_PRYBAR -> PRIMITIVE_PRYBAR_SNAP_CHANCE
        ItemId.STONE_HAMMER -> STONE_HAMMER_SNAP_CHANCE
        else -> 0f
    }

    /**
     * Resolves durability wear plus a probabilistic snap-on-use roll for primitive tools.
     * Passing `currentDurability <= 0` initializes from the tool's max durability first.
     */
    fun rollDestruction(itemId: Int, currentDurability: Int, rng: Random): PrimitiveToolUseResult {
        val maxDur = maxDurabilityFor(itemId)
            ?: return PrimitiveToolUseResult(currentDurability, destroyed = false, snappedByChance = false, wornOut = false)
        val startDur = if (currentDurability > 0) currentDurability else maxDur
        val snapped = rng.nextFloat() < breakChanceOnUse(itemId)
        val nextDur = (startDur - 1).coerceAtLeast(0)
        val wornOut = !snapped && nextDur <= 0
        return PrimitiveToolUseResult(
            nextDurability = if (snapped) 0 else nextDur,
            destroyed = snapped || wornOut,
            snappedByChance = snapped,
            wornOut = wornOut,
        )
    }
}
