package com.example.game.render

import android.graphics.Bitmap
import com.example.game.core.TileId
import com.example.game.render.AtlasPainter.T
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintFluid64
import com.example.game.render.AtlasPainter.paintGlass64
import com.example.game.render.AtlasPainter.paintGrassSide64
import com.example.game.render.AtlasPainter.paintGrassTop64
import com.example.game.render.AtlasPainter.paintHeightBevel64
import com.example.game.render.AtlasPainter.paintHeightCircle64
import com.example.game.render.AtlasPainter.paintHeightDome64
import com.example.game.render.AtlasPainter.paintHeightLine64
import com.example.game.render.AtlasPainter.paintHeightPoly64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintIce64
import com.example.game.render.AtlasPainter.paintLeaves64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintLogSide64
import com.example.game.render.AtlasPainter.paintLogTop64
import com.example.game.render.AtlasPainter.paintMasonry64
import com.example.game.render.AtlasPainter.paintOre64
import com.example.game.render.AtlasPainter.paintPlanks64
import com.example.game.render.AtlasPainter.paintPoly64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.AtlasPainter.paintStone64
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates a cohesive 1024x1024 (16x16 grid of 64x64px tiles) painted cel-shaded texture atlas.
 * Uses flat tonal bands, warm sunlit highlights, cool slate shadows, and crisp anti-aliased silhouettes.
 */
data class AtlasPixelBundle(val color: IntArray, val normal: IntArray)
data class AtlasBitmaps(val color: Bitmap, val normal: Bitmap)

internal class AtlasCanvas(
    val pixels: IntArray,
    val heights: FloatArray? = null,
    private val atlasSize: Int = ProceduralAtlasGenerator.ATLAS_SIZE,
    private val tileSize: Int = ProceduralAtlasGenerator.TILE_SIZE,
    private val grid: Int = ProceduralAtlasGenerator.GRID,
) {
    fun setPx64(tileId: Int, x: Int, y: Int, argb: Int) {
        if (x !in 0 until tileSize || y !in 0 until tileSize) return
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        pixels[(ty + y) * atlasSize + (tx + x)] = argb
    }

    fun getPx64(tileId: Int, x: Int, y: Int): Int {
        if (x !in 0 until tileSize || y !in 0 until tileSize) return 0
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        return pixels[(ty + y) * atlasSize + (tx + x)]
    }

    fun blendPx64(tileId: Int, x: Int, y: Int, srcArgb: Int, alphaMult: Float = 1f) {
        if (x !in 0 until tileSize || y !in 0 until tileSize) return
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        val idx = (ty + y) * atlasSize + (tx + x)
        pixels[idx] = AtlasPainter.blendOver(pixels[idx], srcArgb, alphaMult)
    }

    fun setHeight64(tileId: Int, x: Int, y: Int, h: Float) {
        val hb = heights ?: return
        if (x !in 0 until tileSize || y !in 0 until tileSize) return
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        hb[(ty + y) * atlasSize + (tx + x)] = h.coerceIn(0f, 1f)
    }

    fun blendHeight64(tileId: Int, x: Int, y: Int, targetH: Float, alpha: Float) {
        val hb = heights ?: return
        if (x !in 0 until tileSize || y !in 0 until tileSize) return
        val a = alpha.coerceIn(0f, 1f)
        if (a <= 0.001f) return
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        val idx = (ty + y) * atlasSize + (tx + x)
        val cur = hb[idx]
        hb[idx] = (cur + (targetH.coerceIn(0f, 1f) - cur) * a).coerceIn(0f, 1f)
    }

    fun addHeight64(tileId: Int, x: Int, y: Int, delta: Float) {
        val hb = heights ?: return
        if (x !in 0 until tileSize || y !in 0 until tileSize) return
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        val idx = (ty + y) * atlasSize + (tx + x)
        hb[idx] = (hb[idx] + delta).coerceIn(0f, 1f)
    }

    fun clearHeightTile(tileId: Int, h: Float = 0.5f) {
        val hb = heights ?: return
        val clamped = h.coerceIn(0f, 1f)
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        for (y in 0 until tileSize) {
            val rowOff = (ty + y) * atlasSize + tx
            for (x in 0 until tileSize) hb[rowOff + x] = clamped
        }
    }

    fun clearTile(tileId: Int, argb: Int = 0) {
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        for (y in 0 until tileSize) {
            val rowOff = (ty + y) * atlasSize + tx
            for (x in 0 until tileSize) pixels[rowOff + x] = argb
        }
    }

    /** Legacy 16x16 coordinate writer scaled cleanly onto 4x4 texel blocks. */
    fun setPx(tileId: Int, x: Int, y: Int, argb: Int) {
        if (x !in 0..15 || y !in 0..15) return
        val sx = x * 4
        val sy = y * 4
        for (dy in 0..3) for (dx in 0..3) setPx64(tileId, sx + dx, sy + dy, argb)
    }
}

object ProceduralAtlasGenerator {
    const val GRID = 16
    const val GRID_ROWS = 32
    const val TILE_SIZE = 64
    const val ATLAS_SIZE = GRID * TILE_SIZE // 1024 (width)
    const val ATLAS_WIDTH = ATLAS_SIZE
    const val ATLAS_HEIGHT = GRID_ROWS * TILE_SIZE // 2048 (height)
    const val UV_TILE = 1f / GRID
    const val UV_TILE_Y = 1f / GRID_ROWS
    // One-texel inset keeps bilinear & capped mipmap filtering cleanly isolated per tile
    const val UV_INSET = 1.0f / ATLAS_SIZE
    const val UV_INSET_Y = 1.0f / ATLAS_HEIGHT

    fun generate(): Bitmap =
        Bitmap.createBitmap(generatePixels(), ATLAS_WIDTH, ATLAS_HEIGHT, Bitmap.Config.ARGB_8888)

    fun generateBundle(): AtlasBitmaps {
        val bundle = generatePixelBundle()
        return AtlasBitmaps(
            color = Bitmap.createBitmap(bundle.color, ATLAS_WIDTH, ATLAS_HEIGHT, Bitmap.Config.ARGB_8888),
            normal = Bitmap.createBitmap(bundle.normal, ATLAS_WIDTH, ATLAS_HEIGHT, Bitmap.Config.ARGB_8888),
        )
    }

    /** Pure-Kotlin atlas pixel generator shared by GPU upload and 64x64 UI icon baking. */
    fun generatePixels(): IntArray {
        val pixels = IntArray(ATLAS_WIDTH * ATLAS_HEIGHT)
        val c = AtlasCanvas(pixels)
        paintAll(c)
        return pixels
    }

    /** Pure-Kotlin paired color + tangent-space normal atlas generator. */
    fun generatePixelBundle(): AtlasPixelBundle {
        val pixels = IntArray(ATLAS_WIDTH * ATLAS_HEIGHT)
        val heights = FloatArray(ATLAS_WIDTH * ATLAS_HEIGHT) { 0.5f }
        val c = AtlasCanvas(pixels, heights)
        paintAll(c)
        val normals = ProceduralAtlasNormalBaker.bakeNormalPixels(heights)
        return AtlasPixelBundle(color = pixels, normal = normals)
    }

    private fun paintAll(c: AtlasCanvas) {

        // --- Grass, Dirt & Core Overworld ---
        c.paintGrassTop64(TileId.GRASS_TOP, 0xFF3E8434.toInt(), 0xFF56A845.toInt(), 0xFF78CE5B.toInt(), 1)
        run {
            c.fillCelBands(TileId.DIRT, 0xFF5C3C24.toInt(), 0xFF7E5535.toInt(), 0xFF946640.toInt(), 2, period = 4)
            c.fillHeightBands(TileId.DIRT, 2, period = 4, base = 0.46f, amp = 0.14f)
            val r = Random(102)
            for (i in 0 until 14) {
                val px = r.nextFloat() * 54f + 5f
                val py = r.nextFloat() * 54f + 5f
                val pr = 2.0f + r.nextFloat() * 2.5f
                c.paintCircle64(TileId.DIRT, px, py, pr, if (i % 2 == 0) 0xFF52341D.toInt() else 0xFFA2734A.toInt())
                c.paintHeightDome64(TileId.DIRT, px, py, pr + 0.5f, 0.45f, if (i % 2 == 0) 0.28f else 0.72f)
            }
            c.paintBevel64(TileId.DIRT, 0xFF9A6C44.toInt(), 0xFF4F321C.toInt(), 2)
        }
        c.paintGrassSide64(TileId.GRASS_SIDE, 0xFF7E5535.toInt(), 0xFF56A845.toInt(), 3)

        // --- Oak & Birch ---
        c.paintLogTop64(TileId.OAK_LOG_TOP, 0xFF543A22.toInt(), 0xFFB08452.toInt(), 0xFF8C653A.toInt(), 104)
        c.paintLogSide64(TileId.OAK_LOG_SIDE, 0xFF4D351E.toInt(), 0xFF745232.toInt(), false, 105)
        c.paintPlanks64(TileId.OAK_PLANKS, 0xFFB58952.toInt(), 0xFF6B4A26.toInt(), 106)
        c.paintLeaves64(TileId.OAK_LEAVES, 0xFF285C22.toInt(), 0xFF3E8330.toInt(), 0xFF5EB048.toInt(), 107)

        c.paintLogTop64(TileId.BIRCH_TOP, 0xFFC7C2B6.toInt(), 0xFFEAE5D2.toInt(), 0xFFD4CEB8.toInt(), 108)
        c.paintLogSide64(TileId.BIRCH_SIDE, 0xFF3B3A39.toInt(), 0xFFE7E2D7.toInt(), true, 109)

        // --- Cobble, Stone, Granite, Gravel, Clay, Wool ---
        c.paintMasonry64(TileId.COBBLE, 0xFF858B94.toInt(), 0xFF4B505A.toInt(), 201, rows = 4, cols = 3, gap = 2.8f, radius = 4.5f)
        c.paintStone64(TileId.STONE, 0xFF8D939B.toInt(), 202)
        c.paintStone64(TileId.GRANITE, 0xFFA46F5C.toInt(), 203)
        run {
            c.fillCelBands(TileId.GRAVEL, 0xFF6B6563.toInt(), 0xFF8A8380.toInt(), 0xFFA69F9B.toInt(), 204, period = 6)
            c.fillHeightBands(TileId.GRAVEL, 204, period = 6, base = 0.34f, amp = 0.12f)
            val r = Random(204)
            for (i in 0 until 28) {
                val px = r.nextFloat() * 56f + 4f
                val py = r.nextFloat() * 56f + 4f
                val rad = 2.6f + r.nextFloat() * 3.4f
                val col = when (i % 3) {
                    0 -> 0xFF5E5856.toInt()
                    1 -> 0xFF9E9894.toInt()
                    else -> 0xFFB8B2AD.toInt()
                }
                c.paintCircle64(TileId.GRAVEL, px + 0.8f, py + 1.0f, rad, 0xFF4B4745.toInt())
                c.paintCircle64(TileId.GRAVEL, px, py, rad * 0.88f, col)
                c.paintHeightDome64(TileId.GRAVEL, px, py, rad * 0.95f, 0.32f, 0.78f + (i % 3) * 0.08f)
            }
        }
        run {
            c.fillCelBands(TileId.CLAY, 0xFF8994AA.toInt(), 0xFF9EA9BC.toInt(), 0xFFB7C2D4.toInt(), 205, period = 4)
            c.fillHeightBands(TileId.CLAY, 205, period = 4, base = 0.50f, amp = 0.08f)
            c.paintBevel64(TileId.CLAY, 0xFFC5CEE0.toInt(), 0xFF747F96.toInt(), 2)
        }
        run {
            c.paintLeaves64(TileId.WOOL_WHITE, 0xFFD2CEC4.toInt(), 0xFFECE9E2.toInt(), 0xFFFBF9F5.toInt(), 206)
            c.paintBevel64(TileId.WOOL_WHITE, 0xFFFFFFFF.toInt(), 0xFFCAC5BA.toInt(), 3)
        }

        // --- Overworld & Nether Ores ---
        c.paintOre64(TileId.COAL_ORE, 0xFF868C94.toInt(), 0xFF1E222B.toInt(), 0xFF2F3440.toInt(), 0xFF5B6273.toInt(), 301)
        c.paintOre64(TileId.IRON_ORE, 0xFF868C94.toInt(), 0xFF9E775B.toInt(), 0xFFD6B090.toInt(), 0xFFFFEFE0.toInt(), 302)
        c.paintOre64(TileId.GOLD_ORE, 0xFF868C94.toInt(), 0xFFB87F1B.toInt(), 0xFFF5C03A.toInt(), 0xFFFFF5B8.toInt(), 303)
        c.paintOre64(TileId.REDSTONE_ORE, 0xFF6B7078.toInt(), 0xFF991B1B.toInt(), 0xFFEF4444.toInt(), 0xFFFFC1C1.toInt(), 304)
        c.paintOre64(TileId.LAPIS_ORE, 0xFF7D838C.toInt(), 0xFF1E40AF.toInt(), 0xFF3B82F6.toInt(), 0xFFBFDBFE.toInt(), 305)
        c.paintOre64(TileId.DIAMOND_ORE, 0xFF5C626E.toInt(), 0xFF0E7490.toInt(), 0xFF22D3EE.toInt(), 0xFFE0FFFF.toInt(), 306)
        c.paintOre64(TileId.EMERALD_ORE, 0xFF5C626E.toInt(), 0xFF047857.toInt(), 0xFF10B981.toInt(), 0xFFC6FDE8.toInt(), 307)
        c.paintOre64(TileId.QUARTZ_ORE, 0xFF7A3232.toInt(), 0xFFC8BDB4.toInt(), 0xFFF0E6DC.toInt(), 0xFFFFFFFF.toInt(), 308)
        c.paintOre64(TileId.MYTHRIL_ORE, 0xFF364152.toInt(), 0xFF0369A1.toInt(), 0xFF38BDF8.toInt(), 0xFFE0F7FF.toInt(), 309)

        // --- Deepslate, Glowstone, Sand, Prismarine, Coral, Moss ---
        c.paintStone64(TileId.DEEPSLATE, 0xFF474C56.toInt(), 401)
        run {
            c.fillCelBands(TileId.GLOWSTONE, 0xFFD9821E.toInt(), 0xFFF5B841.toInt(), 0xFFFFF4B8.toInt(), 402, period = 4)
            c.paintMasonry64(TileId.GLOWSTONE, 0xFFF5B841.toInt(), 0xFFA65E18.toInt(), 402, rows = 3, cols = 3, gap = 3.0f, radius = 5f)
            c.paintBevel64(TileId.GLOWSTONE, 0xFFFFFAD6.toInt(), 0xFFA65E18.toInt(), 3)
        }
        run {
            c.fillCelBands(TileId.SAND, 0xFFD2BA7B.toInt(), 0xFFE8D193.toInt(), 0xFFF5E5B4.toInt(), 403, period = 3)
            c.fillHeightBands(TileId.SAND, 403, period = 3, base = 0.48f, amp = 0.08f)
            for (i in 0 until 4) {
                val y = 10f + i * 14f
                for (x in 0 until T) {
                    val wy = y + sin((x / 64f) * 6.283f * 2f + i) * 2.5f
                    c.blendPx64(TileId.SAND, x, wy.toInt(), 0xFFF9ECC6.toInt(), 0.55f)
                    c.paintHeightDome64(TileId.SAND, x.toFloat(), wy, 2.2f, 0.48f, 0.68f, blend = 0.45f)
                }
            }
        }
        c.paintMasonry64(TileId.SANDSTONE, 0xFFD9BE7B.toInt(), 0xFFA48B4F.toInt(), 404, rows = 3, cols = 2, gap = 2.4f, radius = 2.6f)
        c.paintMasonry64(TileId.PRISMARINE, 0xFF49A8A5.toInt(), 0xFF235C60.toInt(), 405, rows = 4, cols = 3, gap = 2.4f, radius = 3.6f)
        c.paintLeaves64(TileId.CORAL, 0xFFB83276.toInt(), 0xFFEC5DA0.toInt(), 0xFFF9A8D4.toInt(), 406)
        c.paintGrassTop64(TileId.MOSS, 0xFF3E7830.toInt(), 0xFF5A9E47.toInt(), 0xFF7EC962.toInt(), 407)

        // --- Nether, Obsidian, End, Purpur, Amethyst ---
        c.paintStone64(TileId.NETHERRACK, 0xFF7D3333.toInt(), 501)
        run {
            c.fillCelBands(TileId.SOUL_SAND, 0xFF3E2D26.toInt(), 0xFF543F35.toInt(), 0xFF6E5346.toInt(), 502, period = 4)
            c.fillHeightBands(TileId.SOUL_SAND, 502, period = 4, base = 0.52f, amp = 0.14f)
            for ((cx, cy) in listOf(20f to 22f, 44f to 36f, 26f to 48f)) {
                c.paintCircle64(TileId.SOUL_SAND, cx, cy, 4.2f, 0xFF2B1E1A.toInt())
                c.paintCircle64(TileId.SOUL_SAND, cx - 1f, cy - 1f, 2.0f, 0xFF46342C.toInt())
                c.paintHeightDome64(TileId.SOUL_SAND, cx, cy, 5.2f, 0.52f, 0.16f)
            }
        }
        c.paintMasonry64(TileId.NETHER_BRICK, 0xFF4C252D.toInt(), 0xFF221015.toInt(), 503, rows = 4, cols = 2, gap = 2.6f, radius = 2.2f)
        c.paintFluid64(TileId.MAGMA, 0xFF441412.toInt(), 0xFFB83B14.toInt(), 0xFFFF8C24.toInt(), 0xFFFFE57F.toInt(), 504, 1.0f)
        c.paintStone64(TileId.BASALT, 0xFF4A4E57.toInt(), 505)
        run {
            c.fillCelBands(TileId.OBSIDIAN, 0xFF130E21.toInt(), 0xFF211834.toInt(), 0xFF3F286B.toInt(), 506, period = 4)
            c.fillHeightBands(TileId.OBSIDIAN, 506, period = 4, base = 0.50f, amp = 0.10f)
            c.paintLine64(TileId.OBSIDIAN, 10f, 52f, 52f, 10f, 3.0f, 0xFF5B3B96.toInt())
            c.paintLine64(TileId.OBSIDIAN, 22f, 54f, 54f, 22f, 1.8f, 0xFF7C59BA.toInt())
            c.paintHeightLine64(TileId.OBSIDIAN, 10f, 52f, 52f, 10f, 2.8f, 0.78f)
            c.paintHeightLine64(TileId.OBSIDIAN, 22f, 54f, 54f, 22f, 1.8f, 0.68f)
            c.paintBevel64(TileId.OBSIDIAN, 0xFF5C3E94.toInt(), 0xFF0E091A.toInt(), 3)
        }
        c.paintStone64(TileId.END_STONE, 0xFFE3E0A8.toInt(), 507)
        c.paintMasonry64(TileId.PURPUR, 0xFFA673A8.toInt(), 0xFF6B3F6E.toInt(), 508, rows = 2, cols = 2, gap = 3.0f, radius = 3.0f)
        run {
            c.fillCelBands(TileId.AMETHYST, 0xFF6D28D9.toInt(), 0xFF8B5CF6.toInt(), 0xFFC4B5FD.toInt(), 509, period = 4)
            c.fillHeightBands(TileId.AMETHYST, 509, period = 4, base = 0.46f, amp = 0.08f)
            c.paintPoly64(TileId.AMETHYST, floatArrayOf(12f, 52f, 36f), floatArrayOf(12f, 12f, 50f), 0xFFA78BFA.toInt())
            c.paintPoly64(TileId.AMETHYST, floatArrayOf(12f, 36f, 12f), floatArrayOf(12f, 50f, 52f), 0xFF7C3AED.toInt())
            c.paintHeightPoly64(TileId.AMETHYST, floatArrayOf(12f, 52f, 36f), floatArrayOf(12f, 12f, 50f), 0.86f)
            c.paintHeightPoly64(TileId.AMETHYST, floatArrayOf(12f, 36f, 12f), floatArrayOf(12f, 50f, 52f), 0.62f)
            c.paintLine64(TileId.AMETHYST, 16f, 16f, 32f, 44f, 2.0f, 0xFFEDE9FE.toInt())
            c.paintHeightLine64(TileId.AMETHYST, 16f, 16f, 32f, 44f, 1.8f, 0.96f)
            c.paintBevel64(TileId.AMETHYST, 0xFFEDE9FE.toInt(), 0xFF4C1D95.toInt(), 3)
        }
        c.paintGlass64(TileId.VOID_GLASS, 0x8C4C1D95.toInt(), 0xFFC084FC.toInt(), 0xCCE9D5FF.toInt())
        c.paintBevel64(TileId.VOID_GLASS, 0xCC34D399.toInt(), 0xCC7E22CE.toInt(), 2)
        c.paintLogSide64(TileId.CHORUS_WOOD, 0xFF462752.toInt(), 0xFF744885.toInt(), false, 511)
        run {
            c.fillCelBands(TileId.ANCIENT_DEBRIS, 0xFF472A24.toInt(), 0xFF6D453B.toInt(), 0xFF9C695C.toInt(), 512, period = 4)
            c.fillHeightBands(TileId.ANCIENT_DEBRIS, 512, period = 4, base = 0.66f, amp = 0.08f)
            c.paintBevel64(TileId.ANCIENT_DEBRIS, 0xFFB07C6E.toInt(), 0xFF331D18.toInt(), 4)
            c.paintRect64(TileId.ANCIENT_DEBRIS, 14f, 14f, 50f, 50f, 4f, 0xFF54332C.toInt())
            c.paintRect64(TileId.ANCIENT_DEBRIS, 18f, 18f, 46f, 46f, 3f, 0xFF8C5B4E.toInt())
            c.paintHeightRect64(TileId.ANCIENT_DEBRIS, 14f, 14f, 50f, 50f, 4f, 0.28f)
            c.paintHeightRect64(TileId.ANCIENT_DEBRIS, 18f, 18f, 46f, 46f, 3f, 0.78f)
            c.paintLine64(TileId.ANCIENT_DEBRIS, 20f, 22f, 42f, 22f, 1.8f, 0xFFC28E7E.toInt())
        }

        // --- Aether Citadel ---
        run {
            c.fillCelBands(TileId.STARSTONE, 0xFF1C2738.toInt(), 0xFF283548.toInt(), 0xFF374963.toInt(), 601, period = 4)
            c.fillHeightBands(TileId.STARSTONE, 601, period = 4, base = 0.48f, amp = 0.12f)
            val r = Random(601)
            for (i in 0 until 18) {
                val sx = r.nextFloat() * 54f + 5f
                val sy = r.nextFloat() * 54f + 5f
                val sr = if (i % 4 == 0) 2.2f else 1.2f
                c.paintCircle64(TileId.STARSTONE, sx, sy, sr, 0xFFE0F2FE.toInt())
                c.paintHeightDome64(TileId.STARSTONE, sx, sy, sr + 0.8f, 0.48f, 0.86f)
            }
            c.paintBevel64(TileId.STARSTONE, 0xFF4E6585.toInt(), 0xFF141C29.toInt(), 2)
        }
        c.paintGlass64(TileId.SOLAR_GLASS, 0xB8FACC15.toInt(), 0xFFFDE047.toInt(), 0xEEFFFBEB.toInt())
        run {
            c.fillCelBands(TileId.RUNESTONE, 0xFF16202E.toInt(), 0xFF202C3D.toInt(), 0xFF2D3C52.toInt(), 603, period = 4)
            c.fillHeightBands(TileId.RUNESTONE, 603, period = 4, base = 0.62f, amp = 0.08f)
            c.paintBevel64(TileId.RUNESTONE, 0xFF6EE7B7.toInt(), 0xFF10B981.toInt(), 3)
            c.paintLine64(TileId.RUNESTONE, 16f, 32f, 48f, 32f, 2.4f, 0xFF34D399.toInt())
            c.paintLine64(TileId.RUNESTONE, 32f, 16f, 32f, 48f, 2.4f, 0xFF34D399.toInt())
            c.paintCircle64(TileId.RUNESTONE, 32f, 32f, 8f, 0xFF10B981.toInt())
            c.paintCircle64(TileId.RUNESTONE, 32f, 32f, 4.5f, 0xFFA7F3D0.toInt())
            c.paintHeightLine64(TileId.RUNESTONE, 16f, 32f, 48f, 32f, 2.4f, 0.24f)
            c.paintHeightLine64(TileId.RUNESTONE, 32f, 16f, 32f, 48f, 2.4f, 0.24f)
            c.paintHeightDome64(TileId.RUNESTONE, 32f, 32f, 8.5f, 0.28f, 0.90f)
        }
        run {
            c.fillCelBands(TileId.VOID_CRYSTAL, 0xFF6B21A8.toInt(), 0xFF9333EA.toInt(), 0xFFD8B4FE.toInt(), 604, period = 4)
            c.fillHeightBands(TileId.VOID_CRYSTAL, 604, period = 4, base = 0.44f, amp = 0.10f)
            c.paintLine64(TileId.VOID_CRYSTAL, 12f, 12f, 52f, 52f, 2.8f, 0xFFF5D0FE.toInt())
            c.paintLine64(TileId.VOID_CRYSTAL, 52f, 12f, 12f, 52f, 2.8f, 0xFF34D399.toInt())
            c.paintCircle64(TileId.VOID_CRYSTAL, 32f, 32f, 9f, 0xFFFAF5FF.toInt())
            c.paintHeightLine64(TileId.VOID_CRYSTAL, 12f, 12f, 52f, 52f, 2.6f, 0.78f)
            c.paintHeightLine64(TileId.VOID_CRYSTAL, 52f, 12f, 12f, 52f, 2.6f, 0.78f)
            c.paintHeightDome64(TileId.VOID_CRYSTAL, 32f, 32f, 10f, 0.46f, 0.98f)
        }

        // --- Boss Altar Pedestal ---
        run {
            c.fillCelBands(TileId.ALTAR_TOP, 0xFF160E28.toInt(), 0xFF211638.toInt(), 0xFF312152.toInt(), 701, period = 4)
            c.fillHeightBands(TileId.ALTAR_TOP, 701, period = 4, base = 0.62f, amp = 0.06f)
            c.paintBevel64(TileId.ALTAR_TOP, 0xFFC4B5FD.toInt(), 0xFF6D28D9.toInt(), 4)
            c.paintRect64(TileId.ALTAR_TOP, 12f, 12f, 52f, 52f, 4f, 0xFF34D399.toInt())
            c.paintRect64(TileId.ALTAR_TOP, 16f, 16f, 48f, 48f, 3f, 0xFF1E1433.toInt())
            c.paintCircle64(TileId.ALTAR_TOP, 32f, 32f, 10f, 0xFFA855F7.toInt())
            c.paintCircle64(TileId.ALTAR_TOP, 32f, 32f, 6f, 0xFFF5D0FE.toInt())
            c.paintHeightRect64(TileId.ALTAR_TOP, 12f, 12f, 52f, 52f, 4f, 0.28f)
            c.paintHeightRect64(TileId.ALTAR_TOP, 16f, 16f, 48f, 48f, 3f, 0.60f)
            c.paintHeightDome64(TileId.ALTAR_TOP, 32f, 32f, 10.5f, 0.56f, 0.96f)

            c.fillCelBands(TileId.ALTAR_SIDE, 0xFF171124.toInt(), 0xFF241B38.toInt(), 0xFF33264E.toInt(), 702, period = 4)
            c.fillHeightBands(TileId.ALTAR_SIDE, 702, period = 4, base = 0.60f, amp = 0.06f)
            c.paintBevel64(TileId.ALTAR_SIDE, 0xFFA78BFA.toInt(), 0xFF4C1D95.toInt(), 3)
            c.paintRect64(TileId.ALTAR_SIDE, 27f, 10f, 37f, 54f, 3f, 0xFF10B981.toInt())
            c.paintRect64(TileId.ALTAR_SIDE, 29f, 12f, 35f, 52f, 2f, 0xFF6EE7B7.toInt())
            c.paintHeightRect64(TileId.ALTAR_SIDE, 27f, 10f, 37f, 54f, 3f, 0.26f)
            c.paintHeightRect64(TileId.ALTAR_SIDE, 29f, 12f, 35f, 52f, 2f, 0.78f)
        }

        // --- Chest, Bedrock, Lantern, Farmland ---
        run {
            c.paintPlanks64(TileId.CHEST_TOP, 0xFFB07232.toInt(), 0xFF5A3714.toInt(), 710)
            c.paintBevel64(TileId.CHEST_TOP, 0xFFFDE047.toInt(), 0xFFB45309.toInt(), 4)
            c.paintPlanks64(TileId.CHEST_SIDE, 0xFF9A6128.toInt(), 0xFF4F3114.toInt(), 711)
            c.paintBevel64(TileId.CHEST_SIDE, 0xFFB8793A.toInt(), 0xFF3B240E.toInt(), 3)
            c.paintRect64(TileId.CHEST_SIDE, 0f, 20f, 64f, 25f, 0f, 0xFF3B240E.toInt())
            c.paintHeightRect64(TileId.CHEST_SIDE, 0f, 20f, 64f, 25f, 0f, 0.16f)

            c.paintPlanks64(TileId.CHEST_FRONT, 0xFF9A6128.toInt(), 0xFF4F3114.toInt(), 711)
            c.paintBevel64(TileId.CHEST_FRONT, 0xFFB8793A.toInt(), 0xFF3B240E.toInt(), 3)
            c.paintRect64(TileId.CHEST_FRONT, 0f, 20f, 64f, 25f, 0f, 0xFF3B240E.toInt())
            c.paintHeightRect64(TileId.CHEST_FRONT, 0f, 20f, 64f, 25f, 0f, 0.16f)
            // Gold latch clasp
            c.paintRect64(TileId.CHEST_FRONT, 24f, 16f, 40f, 34f, 3f, 0xFFB45309.toInt())
            c.paintRect64(TileId.CHEST_FRONT, 26f, 18f, 38f, 32f, 2.5f, 0xFFFBBF24.toInt())
            c.paintCircle64(TileId.CHEST_FRONT, 32f, 25f, 2.6f, 0xFF4F3114.toInt())
            c.paintLine64(TileId.CHEST_FRONT, 27f, 20f, 35f, 20f, 1.0f, 0xFFFEF08A.toInt())
            c.paintHeightRect64(TileId.CHEST_FRONT, 24f, 16f, 40f, 34f, 3f, 0.90f)
            c.paintHeightRect64(TileId.CHEST_FRONT, 26f, 18f, 38f, 32f, 2.5f, 0.98f)
            c.paintHeightDome64(TileId.CHEST_FRONT, 32f, 25f, 2.8f, 0.92f, 0.28f)
        }
        c.paintMasonry64(TileId.BEDROCK, 0xFF323642.toInt(), 0xFF181B24.toInt(), 712, rows = 4, cols = 4, gap = 2.0f, radius = 4f)
        run {
            c.fillCelBands(TileId.LANTERN, 0xFFF59E0B.toInt(), 0xFFFFD666.toInt(), 0xFFFFFAD6.toInt(), 713, period = 3)
            c.clearHeightTile(TileId.LANTERN, 0.36f)
            c.paintBevel64(TileId.LANTERN, 0xFF64748B.toInt(), 0xFF1E293B.toInt(), 7)
            c.paintHeightBevel64(TileId.LANTERN, 7, edgeH = 0.88f, innerH = 0.36f)
            c.paintLine64(TileId.LANTERN, 32f, 6f, 32f, 58f, 2.0f, 0xFF334155.toInt())
            c.paintLine64(TileId.LANTERN, 6f, 32f, 58f, 32f, 2.0f, 0xFF334155.toInt())
            c.paintHeightLine64(TileId.LANTERN, 32f, 6f, 32f, 58f, 2.2f, 0.84f)
            c.paintHeightLine64(TileId.LANTERN, 6f, 32f, 58f, 32f, 2.2f, 0.84f)
            c.paintCircle64(TileId.LANTERN, 32f, 32f, 10f, 0xFFFFFBEB.toInt())
        }
        run {
            // Sculpted furrowed farmland rows
            for (y in 0 until T) {
                val furrow = y % 16
                val furrowH = (0.5f - 0.34f * cos((furrow / 16f) * 2f * kotlin.math.PI.toFloat()))
                for (x in 0 until T) {
                    val dry = when {
                        furrow < 3 -> 0xFF3B2414.toInt()
                        furrow < 7 -> 0xFF563720.toInt()
                        furrow < 12 -> 0xFF6B472B.toInt()
                        else -> 0xFF472C19.toInt()
                    }
                    val wet = when {
                        furrow < 3 -> 0xFF1C1009.toInt()
                        furrow < 7 -> 0xFF2D1B0F.toInt()
                        furrow < 12 -> 0xFF3D2515.toInt()
                        else -> 0xFF24150C.toInt()
                    }
                    c.setPx64(TileId.FARMLAND, x, y, dry)
                    c.setPx64(TileId.FARMLAND_WET, x, y, wet)
                    val wobble = (AtlasPainter.tileNoise(x / 64f, y / 64f, 6, 714) - 0.5f) * 0.12f
                    c.setHeight64(TileId.FARMLAND, x, y, furrowH + wobble)
                    c.setHeight64(TileId.FARMLAND_WET, x, y, furrowH + wobble * 0.7f)
                }
            }
            c.paintBevel64(TileId.FARMLAND, 0xFF7D5434.toInt(), 0xFF2E1B0E.toInt(), 2)
            c.paintBevel64(TileId.FARMLAND_WET, 0xFF4D2F1C.toInt(), 0xFF140B06.toInt(), 2)
        }

        // --- Void Core Overlay (crisp glowing wireframe rune border) ---
        c.clearTile(TileId.VOID_CORE_OVERLAY, 0x00000000)
        c.paintBevel64(TileId.VOID_CORE_OVERLAY, 0xEE34D399.toInt(), 0xEE10B981.toInt(), 3)
        c.paintRect64(TileId.VOID_CORE_OVERLAY, 2f, 2f, 14f, 14f, 2f, 0xEEA78BFA.toInt())
        c.paintRect64(TileId.VOID_CORE_OVERLAY, 50f, 50f, 62f, 62f, 2f, 0xEEA78BFA.toInt())

        // --- Mining Crack Stages 0..9 (sharp tapering fracture lines) ---
        for (stage in 0..9) {
            val tid = TileId.CRACK_BASE + stage
            c.clearTile(tid, 0x00000000)
            val r = Random(900 + stage * 13)
            val branches = 3 + stage * 2
            for (b in 0 until branches) {
                var cx = 32f + (r.nextFloat() - 0.5f) * 14f
                var cy = 32f + (r.nextFloat() - 0.5f) * 14f
                var ang = r.nextFloat() * 6.283f
                val steps = 2 + stage
                for (s in 0 until steps) {
                    val len = 4.5f + r.nextFloat() * 4.5f
                    val nx = (cx + cos(ang) * len).coerceIn(2f, 62f)
                    val ny = (cy + sin(ang) * len).coerceIn(2f, 62f)
                    val w = (1.6f + stage * 0.14f) * (1f - s / (steps + 1f) * 0.55f)
                    c.paintLine64(tid, cx, cy, nx, ny, w, 0xDD111827.toInt())
                    cx = nx
                    cy = ny
                    ang += (r.nextFloat() - 0.5f) * 1.15f
                }
            }
        }

        // --- Solid Painted Entity/Viewmodel Swatches ---
        val swatches = mapOf(
            TileId.SWATCH_WHITE to 0xFFF8FAFC.toInt(),
            TileId.SWATCH_SKIN to 0xFFF0C4A0.toInt(),
            TileId.SWATCH_TUNIC to 0xFF2563EB.toInt(),
            TileId.SWATCH_PANTS to 0xFF334155.toInt(),
            TileId.SWATCH_HAIR to 0xFF452C1B.toInt(),
            TileId.SWATCH_WOOD to 0xFFB58952.toInt(),
            TileId.SWATCH_STONE to 0xFF94A3B8.toInt(),
            TileId.SWATCH_IRON to 0xFFDCE4EC.toInt(),
            TileId.SWATCH_DIAMOND to 0xFF22D3EE.toInt(),
            TileId.SWATCH_VOID to 0xFFA78BFA.toInt(),
            TileId.SWATCH_GOLD to 0xFFFBBF24.toInt(),
            TileId.SWATCH_FIRE to 0xFFFB923C.toInt(),
            TileId.SWATCH_TIDE to 0xFF2DD4BF.toInt(),
            TileId.SWATCH_SHADOW to 0xFF1E1B4B.toInt(),
            TileId.SWATCH_GLOW_GREEN to 0xFF6EE7B7.toInt(),
        )
        for ((tid, col) in swatches) {
            c.fillCelBands(tid, coolShadow(col, 0.14f), col, warmHighlight(col, 0.16f), 1200 + tid, period = 3)
        }

        // --- Winter, Biome Woods, Bamboo, Mud, Slime ---
        run {
            c.fillCelBands(TileId.SNOW, 0xFFD8E4F2.toInt(), 0xFFEDF3FA.toInt(), 0xFFFFFFFF.toInt(), 1301, period = 3)
            c.fillHeightBands(TileId.SNOW, 1301, period = 3, base = 0.52f, amp = 0.14f)
            c.paintBevel64(TileId.SNOW, 0xFFFFFFFF.toInt(), 0xFFC7D7EB.toInt(), 3)
        }
        c.paintIce64(TileId.PACKED_ICE, 0xD24AA3E0.toInt(), 0xD27DD3FC.toInt(), 0xE6C4ECFF.toInt(), 0xF2FFFFFF.toInt(), 1302, 0.85f)

        c.paintLogTop64(TileId.SPRUCE_TOP, 0xFF362315.toInt(), 0xFF755437.toInt(), 0xFF563B25.toInt(), 1303)
        c.paintLogSide64(TileId.SPRUCE_SIDE, 0xFF2E1C10.toInt(), 0xFF523824.toInt(), false, 1304)
        c.paintLogTop64(TileId.JUNGLE_TOP, 0xFF4F3B22.toInt(), 0xFFA67A50.toInt(), 0xFF805D3B.toInt(), 1305)
        c.paintLogSide64(TileId.JUNGLE_SIDE, 0xFF4D3B23.toInt(), 0xFF755B38.toInt(), true, 1306)
        c.paintLogTop64(TileId.MANGROVE_TOP, 0xFF4E1E22.toInt(), 0xFF94434A.toInt(), 0xFF723036.toInt(), 1307)
        c.paintLogSide64(TileId.MANGROVE_SIDE, 0xFF45191D.toInt(), 0xFF743137.toInt(), false, 1308)

        run {
            c.fillCelBands(TileId.BAMBOO, 0xFF639E14.toInt(), 0xFF84CC16.toInt(), 0xFFA6E336.toInt(), 1309, period = 4)
            c.fillHeightBands(TileId.BAMBOO, 1309, period = 4, base = 0.56f, amp = 0.06f)
            for (ny in listOf(16f, 36f, 56f)) {
                c.paintRect64(TileId.BAMBOO, 0f, ny, 64f, ny + 4.5f, 0f, 0xFF4D7C0F.toInt())
                c.paintLine64(TileId.BAMBOO, 0f, ny - 1.2f, 64f, ny - 1.2f, 1.0f, 0xFFD9F99D.toInt())
                c.paintHeightRect64(TileId.BAMBOO, 0f, ny - 0.5f, 64f, ny + 4.5f, 0f, 0.88f)
            }
            c.paintLine64(TileId.BAMBOO, 14f, 0f, 14f, 64f, 2.5f, 0xFFBEF264.toInt())
        }
        c.fillCelBands(TileId.MUD, 0xFF2D272B.toInt(), 0xFF3E363A.toInt(), 0xFF52474D.toInt(), 1310, period = 4)
        c.fillHeightBands(TileId.MUD, 1310, period = 4, base = 0.48f, amp = 0.14f)
        c.paintBevel64(TileId.MUD, 0xFF5A4E54.toInt(), 0xFF241F22.toInt(), 2)
        run {
            c.fillCelBands(TileId.SLIME_BLOCK, 0xCC22C55E.toInt(), 0xCC4ADE80.toInt(), 0xCC86EFAC.toInt(), 1311, period = 3, alpha = 0.80f)
            c.fillHeightBands(TileId.SLIME_BLOCK, 1311, period = 3, base = 0.54f, amp = 0.08f)
            c.paintBevel64(TileId.SLIME_BLOCK, 0xEEBBF7D0.toInt(), 0xEE16A34A.toInt(), 4)
            c.paintRect64(TileId.SLIME_BLOCK, 16f, 16f, 48f, 48f, 6f, 0xEE16A34A.toInt())
            c.paintCircle64(TileId.SLIME_BLOCK, 25f, 24f, 5f, 0xEEDCFCE7.toInt())
            c.paintHeightRect64(TileId.SLIME_BLOCK, 16f, 16f, 48f, 48f, 6f, 0.78f, aa = 2.0f)
            c.paintHeightDome64(TileId.SLIME_BLOCK, 25f, 24f, 5.5f, 0.78f, 0.96f)
        }

        // --- Water & Lava Fluids ---
        c.paintFluid64(TileId.WATER_TILE, 0xBC0369A1.toInt(), 0xBC0EA5E9.toInt(), 0xCC7DD3FC.toInt(), 0xE6E0F2FE.toInt(), 1312, 0.78f)
        c.paintFluid64(TileId.LAVA_TILE, 0xFFB91C1C.toInt(), 0xFFF97316.toInt(), 0xFFFACC15.toInt(), 0xFFFFFBEB.toInt(), 1313, 1.0f)

        // --- Wheat Stages 0..3 (crisp anti-aliased painted stalks) ---
        for (stage in 0..3) {
            val tid = TileId.WHEAT_0 + stage
            c.clearTile(tid, 0x00000000)
            val stemH = 16f + stage * 13f
            val baseCol = when (stage) {
                0 -> 0xFF65A30D.toInt()
                1 -> 0xFF84CC16.toInt()
                2 -> 0xFFEAB308.toInt()
                else -> 0xFFF59E0B.toInt()
            }
            val tipCol = when (stage) {
                0 -> 0xFFA3E635.toInt()
                1 -> 0xFFD9F99D.toInt()
                2 -> 0xFFFEF08A.toInt()
                else -> 0xFFFFFAD6.toInt()
            }
            for ((sx, sway) in listOf(14f to -4f, 26f to 2f, 38f to -2f, 50f to 4f)) {
                c.paintLine64(tid, sx, 63f, sx + sway, 63f - stemH, 2.2f, coolShadow(baseCol, 0.16f))
                c.paintLine64(tid, sx - 0.6f, 63f, sx + sway - 0.6f, 63f - stemH, 1.4f, baseCol)
                c.paintHeightLine64(tid, sx, 63f, sx + sway, 63f - stemH, 2.0f, 0.72f)
                if (stage >= 2) {
                    val topX = sx + sway
                    val topY = 63f - stemH
                    c.paintCircle64(tid, topX, topY + 2f, 4.2f, baseCol)
                    c.paintCircle64(tid, topX - 1f, topY - 1f, 3.2f, tipCol)
                    c.paintHeightDome64(tid, topX, topY + 1f, 4.4f, 0.50f, 0.90f)
                } else {
                    c.paintCircle64(tid, sx + sway, 63f - stemH, 2.5f, tipCol)
                    c.paintHeightDome64(tid, sx + sway, 63f - stemH, 2.8f, 0.50f, 0.80f)
                }
            }
        }

        // Preserve seamless fallback blend for grass/stone tinting & paint all extra tiles
        ProceduralAtlasExtraTiles.paint(c)
        ProceduralAtlasItemMaterials.paint(c)
        ProceduralAtlasMobTextures.paint(c)
        ProceduralAtlasCddaTiles.paint(c)
        ProceduralAtlasZombieTextures.paint(c)
    }
}
