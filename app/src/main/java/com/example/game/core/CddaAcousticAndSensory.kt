package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure acoustic attenuation, scent masking, and gunfire/explosion tinnitus helpers for CDDA mode.
 *
 * Keeps wall-material sound dampening, rain/fire/smoke scent washout, and earplugs protection
 * deterministic and easily testable outside the Android runtime.
 */
object CddaAcousticAndSensory {
    const val TINNITUS_THRESHOLD_INDOOR_DB = 78f
    const val TINNITUS_THRESHOLD_OUTDOOR_DB = 86f
    const val MAX_TINNITUS_SECONDS = 20f

    /** Acoustic attenuation (dB lost) when a sound wave passes through a single voxel of [blockId]. */
    fun wallAttenuationDb(blockId: Byte): Float {
        if (blockId == BlockId.AIR) return 0f
        return when (blockId) {
            BlockId.REINFORCED_FRAME,
            BlockId.BUNKER_DOOR,
            BlockId.OBSIDIAN,
            BlockId.BEDROCK,
            BlockId.SECURITY_SAFE,
            -> 22f

            BlockId.STONE,
            BlockId.BRICK_BLOCK,
            BlockId.URBAN_BRICK,
            BlockId.COBBLESTONE,
            BlockId.CONCRETE_BRICK,
            BlockId.ASPHALT,
            BlockId.REINFORCED_DOOR,
            BlockId.CORRUGATED_STEEL,
            BlockId.METAL_LOCKER,
            BlockId.BUILT_LOCKER,
            BlockId.IRON_ORE,
            -> 16f

            BlockId.OAK_PLANKS,
            BlockId.BARN_PLANK,
            BlockId.WOOD_DOOR,
            BlockId.OAK_LOG,
            BlockId.PLYWOOD_BARRICADE,
            BlockId.REINFORCED_BARRICADE,
            BlockId.BOOKSHELF,
            BlockId.CDDA_BOOKSHELF,
            BlockId.CRAFT_TABLE,
            BlockId.SUPPLY_CRATE,
            BlockId.STORAGE_CRATE,
            BlockId.SANDBAG_WALL,
            -> 8.5f

            BlockId.DRYWALL,
            BlockId.DIRT,
            BlockId.GRAVEL,
            BlockId.SAND,
            BlockId.RUBBLE,
            -> 5.0f

            BlockId.CRACKED_GLASS,
            BlockId.WINDOW_CURTAIN_CLOSED,
            BlockId.SHORT_GRASS,
            BlockId.WILD_GRASS_TUFT,
            BlockId.SWAMP_REEDS,
            BlockId.RUBBLE_PILE,
            -> 1.2f

            else -> if (BlockRegistry.isOpaque(blockId)) 11f else if (BlockRegistry.isSolid(blockId)) 4.5f else 0.5f
        }
    }

    /**
     * Computes effective decibels reaching ([x2], [y2], [z2]) from a sound at ([x1], [y1], [z1]),
     * attenuating through distinct solid wall voxels along the straight line between them.
     */
    fun attenuatedNoiseDb(
        world: WorldGrid,
        x1: Float,
        y1: Float,
        z1: Float,
        x2: Float,
        y2: Float,
        z2: Float,
        sourceDb: Float,
    ): Float {
        if (sourceDb <= 0f) return 0f
        val dx = x2 - x1
        val dy = y2 - y1
        val dz = z2 - z1
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist <= 0.75f) return sourceDb
        val steps = (dist * 1.5f).roundToInt().coerceIn(2, 40)
        var lossDb = 0f
        var lastX = Int.MIN_VALUE
        var lastY = Int.MIN_VALUE
        var lastZ = Int.MIN_VALUE
        for (i in 1 until steps) {
            val t = i.toFloat() / steps.toFloat()
            val bx = floor(x1 + dx * t).toInt()
            val by = floor(y1 + dy * t).toInt()
            val bz = floor(z1 + dz * t).toInt()
            if (bx == lastX && by == lastY && bz == lastZ) continue
            lastX = bx
            lastY = by
            lastZ = bz
            if (!world.inBounds(bx, by, bz)) continue
            val bid = world.getBlock(bx, by, bz)
            if (bid == BlockId.AIR) continue
            lossDb += wallAttenuationDb(bid)
            if (lossDb >= sourceDb) return 0f
        }
        return (sourceDb - lossDb).coerceAtLeast(0f)
    }

    /**
     * Multiplier accelerating scent trail decay during rainstorms or near active fire/smoke.
     * Dry, clear, calm air returns `1.0f`.
     */
    fun scentDecayMultiplier(
        rainIntensity: Float,
        nearFire: Boolean,
        smokeDensity: Float,
    ): Float {
        val rainBoost = rainIntensity.coerceIn(0f, 1f) * 2.6f
        val fireBoost = if (nearFire) 1.15f else 0f
        val smokeBoost = smokeDensity.coerceIn(0f, 1f) * 1.65f
        return (1.0f + rainBoost + fireBoost + smokeBoost).coerceIn(1.0f, 5.0f)
    }

    /**
     * Computes tinnitus / muffling duration triggered by an acoustic impulse of [effectiveDb].
     * Wearing/activating **Earplugs** completely prevents hearing trauma.
     */
    fun tinnitusDurationForDb(
        effectiveDb: Float,
        indoors: Boolean,
        earplugsActive: Boolean,
    ): Float {
        if (earplugsActive) return 0f
        val threshold = if (indoors) TINNITUS_THRESHOLD_INDOOR_DB else TINNITUS_THRESHOLD_OUTDOOR_DB
        if (effectiveDb < threshold) return 0f
        val excess = effectiveDb - threshold
        return (4.0f + excess * 0.65f).coerceIn(4.0f, MAX_TINNITUS_SECONDS)
    }
}
