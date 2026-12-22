package com.example.game.core

import kotlin.math.ceil

/**
 * Pure, stateless Composter rules and compact 32-bit block-state codec.
 *
 * Bit layout inside `GameSimulation.blockStates[packed]`:
 * - bits 0..6  (7 bits, 0..100): fill percent toward full capacity
 * - bits 7..8  (2 bits, 0..3):   lifecycle stage ([STAGE_FILLING]..[STAGE_READY])
 * - bits 9..15 (7 bits, 0..127): remaining composting seconds (for HUD & save/load)
 *
 * Empty composters encode cleanly as `0`.
 */
object ComposterMechanics {
    const val MAX_FILL: Int = 100
    const val COMPOST_DURATION_SECONDS: Float = 15f

    const val STAGE_FILLING: Int = 0
    const val STAGE_FULL_NEEDS_BONEMEAL: Int = 1
    const val STAGE_COMPOSTING: Int = 2
    const val STAGE_READY: Int = 3

    private const val FILL_MASK = 0x7F
    private const val STAGE_SHIFT = 7
    private const val STAGE_MASK = 0x3
    private const val TIMER_SHIFT = 9
    private const val TIMER_MASK = 0x7F

    fun encodeState(fillPercent: Int, stage: Int, remainingSeconds: Int = 0): Int {
        val f = fillPercent.coerceIn(0, MAX_FILL)
        val s = stage.coerceIn(STAGE_FILLING, STAGE_READY)
        val t = remainingSeconds.coerceIn(0, TIMER_MASK)
        return (f and FILL_MASK) or ((s and STAGE_MASK) shl STAGE_SHIFT) or ((t and TIMER_MASK) shl TIMER_SHIFT)
    }

    fun fillPercentOf(state: Int): Int = (state and FILL_MASK).coerceIn(0, MAX_FILL)

    fun stageOf(state: Int): Int = ((state ushr STAGE_SHIFT) and STAGE_MASK).coerceIn(STAGE_FILLING, STAGE_READY)

    fun remainingSecondsOf(state: Int): Int = ((state ushr TIMER_SHIFT) and TIMER_MASK).coerceIn(0, TIMER_MASK)

    fun displaySecondsRemaining(seconds: Float): Int =
        ceil(seconds.coerceAtLeast(0f).toDouble()).toInt().coerceAtLeast(1)

    /**
     * Compost fill points added by 1 unit of [itemId] (out of [MAX_FILL] = 100), or `0` if not a
     * compostable plant material.
     *
     * Progression scale:
     * - 5  (5%):  Flowers & Seeds (Poppy, Dandelion, Wheat Seeds) — fewest toward full
     * - 10 (10%): Grasses, Ferns, Seagrass, Moss Carpet, all Saplings & Leaves
     * - 15 (15%): Stalks, Fungi & Produce (Kelp, Sugar Cane, Bamboo, Mushrooms, Wheat, Apple, Melon Slice)
     * - 20 (20%): Dense Crops & Baked Grain (Cactus, Bread, Pumpkin, Carved Pumpkin, Melon)
     * - 25 (25%): Moss Block — exactly one quarter of full capacity per block
     */
    fun compostValueFor(itemId: Int): Int = when (itemId) {
        // Tier 1 (Lowest): Flowers & Seeds (5%)
        ItemId.WHEAT_SEEDS,
        BlockId.POPPY.toInt() and 0xFF,
        BlockId.DANDELION.toInt() and 0xFF -> 5

        // Tier 2: Grasses, Carpets, Saplings & Leaves (10%)
        BlockId.SHORT_GRASS.toInt() and 0xFF,
        BlockId.FERN.toInt() and 0xFF,
        BlockId.SEAGRASS.toInt() and 0xFF,
        BlockId.MOSS_CARPET.toInt() and 0xFF,
        ItemId.SAPLING_OAK,
        ItemId.SAPLING_BIRCH,
        ItemId.SAPLING_SPRUCE,
        ItemId.SAPLING_JUNGLE,
        ItemId.SAPLING_MANGROVE,
        ItemId.SAPLING_ACACIA,
        ItemId.SAPLING_DARK_OAK,
        ItemId.SAPLING_CHERRY,
        ItemId.SAPLING_PALE_OAK,
        BlockId.OAK_LEAVES.toInt() and 0xFF,
        BlockId.BIRCH_LEAVES.toInt() and 0xFF,
        BlockId.SPRUCE_LEAVES.toInt() and 0xFF,
        BlockId.JUNGLE_LEAVES.toInt() and 0xFF,
        BlockId.MANGROVE_LEAVES.toInt() and 0xFF,
        BlockId.ACACIA_LEAVES.toInt() and 0xFF,
        BlockId.DARK_OAK_LEAVES.toInt() and 0xFF,
        BlockId.CHERRY_LEAVES.toInt() and 0xFF,
        BlockId.PALE_OAK_LEAVES.toInt() and 0xFF -> 10

        // Tier 3: Stalks, Mushrooms, Wheat & Fruit (15%)
        BlockId.KELP.toInt() and 0xFF,
        BlockId.SUGAR_CANE.toInt() and 0xFF,
        BlockId.BAMBOO.toInt() and 0xFF,
        BlockId.RED_MUSHROOM.toInt() and 0xFF,
        BlockId.BROWN_MUSHROOM.toInt() and 0xFF,
        ItemId.WHEAT,
        ItemId.APPLE,
        ItemId.MELON_SLICE -> 15

        // Tier 4: Dense Crops & Produce Blocks (20%)
        BlockId.CACTUS.toInt() and 0xFF,
        ItemId.BREAD,
        BlockId.PUMPKIN.toInt() and 0xFF,
        BlockId.CARVED_PUMPKIN.toInt() and 0xFF,
        BlockId.MELON.toInt() and 0xFF -> 20

        // Tier 5 (Maximum): Moss Block adds exactly 1/4 of full capacity (25%)
        BlockId.MOSS.toInt() and 0xFF -> 25

        else -> 0
    }

    fun isCompostable(itemId: Int): Boolean = compostValueFor(itemId) > 0
}
