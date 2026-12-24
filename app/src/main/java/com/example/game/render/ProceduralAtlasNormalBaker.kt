package com.example.game.render

import com.example.game.core.TileId
import kotlin.math.sqrt

/**
 * Pure-Kotlin tile-isolated height-to-normal atlas baker.
 * Converts a 1024x1024 heightfield (values in 0..1, neutral baseline 0.5) into a
 * tangent-space RGB normal atlas where neutral flat = (128, 128, 255) -> (0, 0, +1).
 *
 * UV orientation in VoxelMesher / EntityMeshBuilder maps +U right (increasing x) and
 * +V down (increasing bitmap row y), so positive height slope along +x tilts normal toward -T
 * and positive height slope along +y tilts normal toward -B (upward toward the sky).
 */
internal object ProceduralAtlasNormalBaker {
    private const val T = ProceduralAtlasGenerator.TILE_SIZE
    private const val GRID = ProceduralAtlasGenerator.GRID
    private const val GRID_ROWS = ProceduralAtlasGenerator.GRID_ROWS
    private const val ATLAS_SIZE = ProceduralAtlasGenerator.ATLAS_WIDTH
    private const val ATLAS_HEIGHT = ProceduralAtlasGenerator.ATLAS_HEIGHT
    const val NEUTRAL_NORMAL_ARGB: Int = 0xFF8080FF.toInt() // (128, 128, 255)

    /**
     * Flat decals, overlays, paintings, redstone dust, and plain entity color swatches stay
     * strictly neutral so painted markings and crisp UI-adjacent overlays are never embossed.
     */
    val EXCLUDED_TILES: Set<Int> = buildSet {
        add(TileId.VOID_CORE_OVERLAY)
        for (stage in 0..9) add(TileId.CRACK_BASE + stage)
        for (tid in TileId.SWATCH_WHITE..TileId.SWATCH_GLOW_GREEN) add(tid)
        for (tid in TileId.PAINTING_0..TileId.PAINTING_11) add(tid)
        add(TileId.REDSTONE_WIRE_OFF)
        add(TileId.REDSTONE_WIRE_ON)
        add(TileId.TNT_FLASH)
    }

    /**
     * Bakes all 512 tile slots into a 1024x2048 tangent-space normal ARGB IntArray.
     * Each 64x64 tile uses edge-clamped 3x3 Sobel gradients so neighboring tiles never bleed.
     */
    fun bakeNormalPixels(heights: FloatArray, strength: Float = 2.6f): IntArray {
        val out = IntArray(ATLAS_SIZE * ATLAS_HEIGHT) { NEUTRAL_NORMAL_ARGB }
        val totalTiles = GRID * GRID_ROWS

        for (tileId in 0 until totalTiles) {
            if (tileId in EXCLUDED_TILES) continue
            val tileStrength = tileStrengthFor(tileId, strength)
            val tx = (tileId % GRID) * T
            val ty = (tileId / GRID) * T

            for (ly in 0 until T) {
                val ym = (ly - 1).coerceAtLeast(0)
                val yp = (ly + 1).coerceAtMost(T - 1)
                val rowM = (ty + ym) * ATLAS_SIZE + tx
                val row0 = (ty + ly) * ATLAS_SIZE + tx
                val rowP = (ty + yp) * ATLAS_SIZE + tx
                val outRow = (ty + ly) * ATLAS_SIZE + tx

                for (lx in 0 until T) {
                    val xm = (lx - 1).coerceAtLeast(0)
                    val xp = (lx + 1).coerceAtMost(T - 1)

                    val tl = heights[rowM + xm]
                    val t = heights[rowM + lx]
                    val tr = heights[rowM + xp]
                    val l = heights[row0 + xm]
                    val r = heights[row0 + xp]
                    val bl = heights[rowP + xm]
                    val b = heights[rowP + lx]
                    val br = heights[rowP + xp]

                    // 3x3 Sobel derivatives scaled to match central-difference magnitude
                    val dx = ((tr + 2f * r + br) - (tl + 2f * l + bl)) * 0.25f
                    val dy = ((bl + 2f * b + br) - (tl + 2f * t + tr)) * 0.25f

                    var nx = -dx * tileStrength
                    var ny = -dy * tileStrength
                    var nz = 1f

                    val invLen = 1f / sqrt(nx * nx + ny * ny + nz * nz)
                    nx *= invLen
                    ny *= invLen
                    nz *= invLen

                    val ri = ((nx * 0.5f + 0.5f) * 255f + 0.5f).toInt().coerceIn(0, 255)
                    val gi = ((ny * 0.5f + 0.5f) * 255f + 0.5f).toInt().coerceIn(0, 255)
                    val bi = ((nz * 0.5f + 0.5f) * 255f + 0.5f).toInt().coerceIn(0, 255)
                    out[outRow + lx] = (0xFF shl 24) or (ri shl 16) or (gi shl 8) or bi
                }
            }
        }
        return out
    }

    /** Gentle per-family tuning keeps cel shading crisp across organics, glass, and bold masonry. */
    private fun tileStrengthFor(tileId: Int, base: Float): Float = when (tileId) {
        TileId.VOID_GLASS, TileId.SOLAR_GLASS, TileId.ICE, TileId.PACKED_ICE, TileId.BLUE_ICE -> base * 0.65f
        TileId.WATER_TILE -> base * 0.58f
        TileId.FUR_DOLPHIN, TileId.FUR_PIG, TileId.FUR_FROG -> base * 0.72f
        TileId.FUR_COW, TileId.FUR_PANDA, TileId.FUR_POLAR -> base * 0.78f
        TileId.FUR_SHEEP, TileId.FUR_CHICKEN, TileId.FUR_PARROT -> base * 0.92f
        TileId.DRAGON_SCALE, TileId.DRAGON_WING,
        TileId.BOSS_MOSS_HIDE, TileId.BOSS_IRON_PLATE, TileId.BOSS_TIDE_SCALE,
        TileId.BOSS_CINDER_CRUST, TileId.BOSS_VOID_CHITIN -> base * 1.12f
        TileId.MAT_CEL_SKIN, TileId.MAT_TUNIC_CUFF -> base * 0.75f
        TileId.MAT_FORGED_IRON, TileId.MAT_BURNISHED_GOLD, TileId.MAT_BRUSHED_COPPER,
        TileId.MAT_CRIMSON_LACQUER -> base * 0.85f
        else -> base
    }
}
