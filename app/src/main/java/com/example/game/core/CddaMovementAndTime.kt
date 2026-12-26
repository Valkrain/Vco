package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Movement modes matching Cataclysm: Dark Days Ahead (CDDA) move-cost multipliers.
 * - WALK: 1.0x move cost, steady stamina regeneration.
 * - RUN: 0.5x move cost (~2x pace), moderate stamina drain.
 * - SPRINT: 0.38x move cost (~2.63x pace), heavy stamina drain.
 * - CROUCH: 3.0x move cost (~1/3 pace), quiet movement with slightly faster recovery.
 */
enum class CddaMoveMode(
    val label: String,
    val moveCostMult: Float,
    val staminaDeltaPerSec: Float,
) {
    WALK(label = "WALK", moveCostMult = 1.0f, staminaDeltaPerSec = 6.0f),
    RUN(label = "RUN", moveCostMult = 0.5f, staminaDeltaPerSec = -12.0f),
    SPRINT(label = "SPRINT", moveCostMult = 0.38f, staminaDeltaPerSec = -24.0f),
    CROUCH(label = "CROUCH", moveCostMult = 3.0f, staminaDeltaPerSec = 8.0f),
}

/**
 * Pure CDDA movement, speed, move-cost, and time-progression formulas.
 *
 * Golden rule:
 * - 1 turn = 1 second of game time.
 * - Base human Speed = 100 AP (moves) per second.
 * - Move Cost = (terrainCost + encumbranceCost) * mode.moveCostMult.
 * - Movement speed factor = speed / moveCost.
 * - Action duration (seconds) = moveCost / speed.
 */
object CddaMovementAndTime {
    const val BASE_SPEED = 100
    const val MIN_SPEED = 25
    const val MAX_SPEED = 150

    const val BASE_MOVE_COST = 100
    const val MIN_MOVE_COST = 25
    const val DIAGONAL_COST_MULT = 1.4142f

    /** Baseline player horizontal walking speed (m/s) when speed=100 and moveCost=100. */
    const val BASE_WALK_SPEED_MPS = 4.9f

    /** Stamina bounds and idle/wait recovery rates. */
    const val MAX_STAMINA = 100f
    const val SPRINT_RESUME_STAMINA = 10f
    const val IDLE_STAMINA_REGEN_PER_SEC = 14.0f

    /** Sync rate between real/CDDA seconds and sky-cycle [dayTime] (0f..1f): 40 active minutes per full cycle. */
    const val DAY_TIME_PER_SECOND = 1f / 2400f

    /** Starting world clock (Day 1, 08:00:00). */
    const val STARTING_CLOCK_SECONDS = 8.0 * 3600.0

    /** Inventory slot count before pack encumbrance begins adding move-cost penalty. */
    const val FREE_INVENTORY_SLOTS = 24
    const val BACKPACK_FREE_SLOTS_BONUS = 8
    const val ENCUMBRANCE_COST_PER_EXTRA_SLOT = 3

    // Standard CDDA task move costs (at 100 speed: 100 moves = 1.0 second).
    const val COST_FORAGE_BUSH = 250
    const val COST_OPEN_CONTAINER = 100
    const val COST_USE_MEDICAL = 150
    const val COST_EAT_FOOD = 100
    const val COST_COLLECT_WATER = 120
    const val COST_MELEE_ATTACK = 100
    const val COST_FIRE_GUN = 80
    const val COST_THROW_GRENADE = 120
    const val COST_PICKUP_ITEM = 50

    /** Returns the CDDA terrain move cost from the block beneath feet and the block occupied at feet. */
    fun terrainMoveCostFor(
        blockBelow: Byte,
        blockAtFeet: Byte,
        inWater: Boolean = false,
        penaltyReduction: Float = 0f,
    ): Int {
        if (inWater || blockAtFeet == BlockId.WATER) {
            val rawPenalty = 260 - BASE_MOVE_COST
            val scaled = BASE_MOVE_COST + (rawPenalty * (1f - penaltyReduction.coerceIn(0f, 0.50f))).roundToInt()
            return scaled.coerceAtLeast(BASE_MOVE_COST)
        }
        val feetCost = when (blockAtFeet) {
            BlockId.FORAGE_BUSH_FULL -> 240
            BlockId.SNARE_TRAP -> 220
            BlockId.FORAGE_BUSH_BARE -> 180
            BlockId.RUBBLE_PILE -> 165
            BlockId.SWAMP_REEDS -> 160
            BlockId.CROP_ROW -> 150
            BlockId.WILD_GRASS_TUFT, BlockId.SHORT_GRASS, BlockId.FERN -> 125
            BlockId.POPPY, BlockId.DANDELION -> 115
            BlockId.SNOW -> 120
            else -> 0
        }
        val belowCost = when (blockBelow) {
            BlockId.ASPHALT,
            BlockId.ASPHALT_STRIPE,
            BlockId.SIDEWALK,
            BlockId.INDUSTRIAL_FLOOR,
            BlockId.BRIDGE_DECK,
            BlockId.BARN_PLANK,
            BlockId.STONE,
            BlockId.COBBLESTONE,
            BlockId.CINDER_BLOCK,
            BlockId.URBAN_BRICK,
            BlockId.BRICK_BLOCK,
            BlockId.OAK_PLANKS,
            BlockId.BIRCH_PLANKS,
            BlockId.SPRUCE_PLANKS,
            BlockId.JUNGLE_PLANKS,
            BlockId.MANGROVE_PLANKS,
            BlockId.ACACIA_PLANKS,
            BlockId.DARK_OAK_PLANKS,
            BlockId.CHERRY_PLANKS,
            BlockId.PALE_OAK_PLANKS,
            BlockId.BAMBOO_PLANKS,
            BlockId.REINFORCED_FRAME,
            BlockId.CORRUGATED_STEEL,
            -> 100

            BlockId.GRASS,
            BlockId.DIRT,
            BlockId.DEAD_TURF,
            BlockId.PASTURE_TURF,
            -> 105

            BlockId.FARM_LOAM,
            BlockId.COARSE_DIRT,
            BlockId.GRAVEL,
            BlockId.PODZOL,
            -> 115

            BlockId.SAND,
            BlockId.RED_SAND,
            BlockId.SNOW,
            BlockId.CLAY,
            -> 125

            BlockId.RUBBLE,
            BlockId.MUD,
            -> 190

            BlockId.SWAMP_MUD -> 200
            BlockId.SOUL_SAND -> 240
            BlockId.WATER -> 260
            else -> BASE_MOVE_COST
        }
        val rawCost = maxOf(belowCost, feetCost).coerceAtLeast(BASE_MOVE_COST)
        val red = penaltyReduction.coerceIn(0f, 0.50f)
        return if (red <= 0f || rawCost <= BASE_MOVE_COST) {
            rawCost
        } else {
            val penalty = rawCost - BASE_MOVE_COST
            (BASE_MOVE_COST + (penalty * (1f - red)).roundToInt()).coerceAtLeast(BASE_MOVE_COST)
        }
    }

    /** Encumbrance move-cost penalty based on occupied main/hotbar inventory slots (0..35). */
    fun encumbranceMoveCost(slots: Array<InventorySlot>, freeSlotsBonus: Int = 0): Int {
        var used = 0
        val limit = minOf(36, slots.size)
        for (i in 0 until limit) {
            if (!slots[i].isEmpty) used++
        }
        val threshold = FREE_INVENTORY_SLOTS + freeSlotsBonus.coerceAtLeast(0)
        return if (used > threshold) {
            (used - threshold) * ENCUMBRANCE_COST_PER_EXTRA_SLOT
        } else {
            0
        }
    }

    /**
     * Computes effective CDDA character speed from base 100, adjusted by:
     * - Pain / injury proxy (when health < 85% max HP)
     * - Stamina / exhaustion (when stamina < 50% max)
     * - Slowness debuff
     * - Optional future skill bonus (e.g. Athletics)
     */
    fun effectiveSpeed(
        healthRatio: Float,
        stamina: Float,
        maxStamina: Float = MAX_STAMINA,
        slowActive: Boolean = false,
        speedBonus: Int = 0,
    ): Int {
        val safeHp = healthRatio.coerceIn(0f, 1f)
        val safeStam = (stamina / maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)

        val painPenalty = if (safeHp < 0.85f) {
            (((0.85f - safeHp) / 0.85f) * 35f).roundToInt()
        } else 0

        val exhaustionPenalty = if (safeStam < 0.50f) {
            (((0.50f - safeStam) / 0.50f) * 40f).roundToInt()
        } else 0

        val slowPenalty = if (slowActive) 25 else 0

        return (BASE_SPEED + speedBonus - painPenalty - exhaustionPenalty - slowPenalty)
            .coerceIn(MIN_SPEED, MAX_SPEED)
    }

    /**
     * Final CDDA move cost:
     * `Final Move Cost = (terrainCost + encumbranceCost) * mode.moveCostMult`
     */
    fun moveCost(
        terrainCost: Int,
        mode: CddaMoveMode,
        encumbranceCost: Int = 0,
        isDiagonal: Boolean = false,
    ): Int {
        val raw = (terrainCost.coerceAtLeast(BASE_MOVE_COST) + encumbranceCost.coerceAtLeast(0)) * mode.moveCostMult
        val scaled = if (isDiagonal) raw * DIAGONAL_COST_MULT else raw
        return scaled.roundToInt().coerceAtLeast(MIN_MOVE_COST)
    }

    /** Effective movement speed factor relative to base walking pace (`speed / moveCost`). */
    fun movementSpeedMultiplier(speed: Int, moveCost: Int): Float =
        (speed.coerceAtLeast(MIN_SPEED).toFloat() / moveCost.coerceAtLeast(MIN_MOVE_COST).toFloat())
            .coerceIn(0.20f, 2.80f)

    /** Duration in seconds for an action with the given CDDA move cost at the current speed. */
    fun actionSeconds(moveCost: Int, speed: Int): Float =
        moveCost.coerceAtLeast(1).toFloat() / speed.coerceAtLeast(MIN_SPEED).toFloat()

    /** Scales a task's base duration (authored for 100 speed) by the character's current speed. */
    fun scaleDurationForSpeed(baseSeconds: Float, speed: Int): Float =
        (baseSeconds.coerceAtLeast(0f) * BASE_SPEED.toFloat() / speed.coerceAtLeast(MIN_SPEED).toFloat())

    /** Formats CDDA world clock seconds as `"D1 08:00:00"`. */
    fun formatClockLabel(totalSeconds: Double): String {
        val safe = totalSeconds.coerceAtLeast(0.0)
        val totalWhole = floor(safe).toLong()
        val day = (totalWhole / 86400L) + 1L
        val secInDay = (totalWhole % 86400L).toInt()
        val hours = secInDay / 3600
        val minutes = (secInDay % 3600) / 60
        val seconds = secInDay % 60
        return "D$day %02d:%02d:%02d".format(hours, minutes, seconds)
    }
}
