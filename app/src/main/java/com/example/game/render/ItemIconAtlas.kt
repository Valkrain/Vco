package com.example.game.render

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.IconStyle
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.render.AtlasPainter.blendOver
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.scaleRgb
import com.example.game.render.AtlasPainter.warmHighlight
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Bakes crisp 64x64 inventory, hotbar, and crafting icons directly from the live
 * 1024x1024 cel-shaded world atlas (isometric projections for blocks, direct tile blits
 * for cutouts/paintings) plus matching 64x64 painted sprites for non-block items.
 *
 * Pure-Kotlin [renderIconPixels] runs identically in local JVM tests; [getImageBitmap]
 * caches Android [ImageBitmap] instances for zero-allocation Compose rendering.
 */
object ItemIconAtlas {
    const val ICON_SIZE = 64
    private const val TILE_SIZE = ProceduralAtlasGenerator.TILE_SIZE
    private const val GRID = ProceduralAtlasGenerator.GRID
    private const val ATLAS_SIZE = ProceduralAtlasGenerator.ATLAS_SIZE

    @Volatile
    private var cachedWorldPixels: IntArray? = null
    private val pixelCache = ConcurrentHashMap<Int, IntArray>()
    private val bitmapCache = ConcurrentHashMap<Int, ImageBitmap>()

    private fun worldPixels(): IntArray {
        cachedWorldPixels?.let { return it }
        synchronized(this) {
            cachedWorldPixels?.let { return it }
            val generated = ProceduralAtlasGenerator.generatePixels()
            cachedWorldPixels = generated
            return generated
        }
    }

    /** Clears caches if the procedural atlas is ever regenerated. */
    fun clearCache() {
        cachedWorldPixels = null
        pixelCache.clear()
        bitmapCache.clear()
    }

    fun getImageBitmap(itemId: Int): ImageBitmap? {
        bitmapCache[itemId]?.let { return it }
        if (ItemRegistry.get(itemId) == null) return null
        val pixels = renderIconPixels(itemId)
        val bmp = Bitmap.createBitmap(pixels, ICON_SIZE, ICON_SIZE, Bitmap.Config.ARGB_8888)
        val img = bmp.asImageBitmap()
        bitmapCache[itemId] = img
        return img
    }

    /** Pure-Kotlin 64x64 icon generator used by both [getImageBitmap] and JVM tests. */
    fun renderIconPixels(itemId: Int): IntArray {
        pixelCache[itemId]?.let { return it }
        val def = ItemRegistry.get(itemId) ?: return IntArray(ICON_SIZE * ICON_SIZE)
        val atlas = worldPixels()

        val out = when {
            def.id in ItemId.PAINTING_POOL_START until (ItemId.PAINTING_POOL_START + ItemId.PAINTING_POOL_COUNT) -> {
                val tileId = TileId.PAINTING_0 + (def.id - ItemId.PAINTING_POOL_START)
                blitTileScaled(atlas, tileId, pad = 4, borderCol = 0xFF5A371A.toInt())
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.BLOCK_CUBE -> {
                val bd = BlockRegistry.get(def.placeBlockId)
                renderIsometricCube(atlas, bd.topTile, bd.sideTile, bd.frontTile, heightScale = 1.0f)
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.SLAB -> {
                val bd = BlockRegistry.get(def.placeBlockId)
                renderIsometricCube(atlas, bd.topTile, bd.sideTile, bd.frontTile, heightScale = 0.52f)
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.STAIRS -> {
                val bd = BlockRegistry.get(def.placeBlockId)
                renderIsometricStairs(atlas, bd.topTile, bd.sideTile, bd.frontTile)
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.TORCH -> {
                val bd = BlockRegistry.get(def.placeBlockId)
                blitTileScaled(atlas, bd.sideTile, pad = 2, borderCol = 0)
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.LADDER -> {
                val bd = BlockRegistry.get(def.placeBlockId)
                blitTileScaled(atlas, bd.sideTile, pad = 3, borderCol = 0)
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.DOOR -> {
                val bd = BlockRegistry.get(def.placeBlockId)
                blitTileScaled(atlas, bd.frontTile, pad = 4, borderCol = 0xFF2B221E.toInt())
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.SIGN -> {
                renderSignFromAtlas(atlas, BlockRegistry.get(def.placeBlockId).frontTile)
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.PAINTING -> {
                blitTileScaled(atlas, TileId.PAINTING_0, pad = 4, borderCol = 0xFF5A371A.toInt())
            }
            def.placeBlockId != BlockId.AIR && def.iconStyle == IconStyle.FENCE -> {
                if (def.placeBlockId == BlockId.LEVER) {
                    blitTileScaled(atlas, TileId.LEVER_OFF, pad = 3, borderCol = 0)
                } else {
                    renderFenceFromAtlas(atlas, BlockRegistry.get(def.placeBlockId).sideTile)
                }
            }
            else -> ItemIconSprites.paintItem(def)
        }
        pixelCache[itemId] = out
        return out
    }

    private fun sampleTile(atlas: IntArray, tileId: Int, u: Float, v: Float): Int {
        val tx = (tileId % GRID) * TILE_SIZE
        val ty = (tileId / GRID) * TILE_SIZE
        val px = (u.coerceIn(0f, 0.9999f) * TILE_SIZE).toInt()
        val py = (v.coerceIn(0f, 0.9999f) * TILE_SIZE).toInt()
        return atlas[(ty + py) * ATLAS_SIZE + (tx + px)]
    }

    private fun shadeFace(argb: Int, factor: Float, warmLift: Float = 0f, coolTint: Float = 0f): Int {
        val a = (argb ushr 24) and 0xFF
        if (a < 8) return 0
        var c = scaleRgb(argb, factor)
        if (warmLift > 0f) c = warmHighlight(c, warmLift)
        if (coolTint > 0f) c = coolShadow(c, coolTint)
        return (a shl 24) or (c and 0x00FFFFFF)
    }

    /**
     * Projects live 64x64 top, left (`sideTile`), and right (`frontTile`) world atlas faces
     * onto an isometric cube with warm sunlit top, neutral left, cool shaded right, and crisp cel edges.
     */
    private fun renderIsometricCube(
        atlas: IntArray,
        topTile: Int,
        leftTile: Int,
        rightTile: Int,
        heightScale: Float,
    ): IntArray {
        val out = IntArray(ICON_SIZE * ICON_SIZE)
        val cx = 31.5f
        val rx = 25.0f
        val ry = 12.6f
        val hFull = 27.5f
        val h = hFull * heightScale
        val topCenterY = if (heightScale < 0.8f) 29.0f else 19.5f

        for (y in 0 until ICON_SIZE) {
            val fy = y + 0.5f
            for (x in 0 until ICON_SIZE) {
                val fx = x + 0.5f
                val dx = fx - cx
                val adx = abs(dx)
                if (adx > rx + 0.5f) continue

                // Top diamond: |dx|/rx + |fy - topCenterY|/ry <= 1
                val dyTop = fy - topCenterY
                if (adx / rx + abs(dyTop) / ry <= 1.0f) {
                    val u = 0.5f + 0.5f * (dx / rx + dyTop / ry)
                    val v = 0.5f + 0.5f * (dyTop / ry - dx / rx)
                    val s = sampleTile(atlas, topTile, u, v)
                    val shaded = shadeFace(s, 1.06f, warmLift = 0.08f)
                    val edgeDist = 1.0f - (adx / rx + abs(dyTop) / ry)
                    out[y * ICON_SIZE + x] = if (edgeDist < 0.055f && dyTop > 0f) {
                        warmHighlight(shaded, 0.25f)
                    } else shaded
                    continue
                }

                // Vertical edge y at current x
                val topEdgeY = topCenterY + ry * (1f - adx / rx)
                if (fy >= topEdgeY && fy <= topEdgeY + h) {
                    val v = (fy - topEdgeY) / h
                    val vSample = if (heightScale < 0.8f) v * heightScale + (1f - heightScale) else v
                    if (dx <= 0f) {
                        // Left face (sideTile)
                        val u = (dx + rx) / rx
                        val s = sampleTile(atlas, leftTile, u, vSample)
                        out[y * ICON_SIZE + x] = shadeFace(s, 0.92f)
                    } else {
                        // Right face (frontTile so Workbench, Furnace, Chest, Pumpkin show front art)
                        val u = dx / rx
                        val s = sampleTile(atlas, rightTile, u, vSample)
                        out[y * ICON_SIZE + x] = shadeFace(s, 0.78f, coolTint = 0.14f)
                    }
                }
            }
        }
        applySoftOutline(out, 0xCC1E2434.toInt())
        return out
    }

    private fun renderIsometricStairs(atlas: IntArray, topTile: Int, leftTile: Int, rightTile: Int): IntArray {
        val base = renderIsometricCube(atlas, topTile, leftTile, rightTile, heightScale = 0.52f)
        // Paint upper rear step sampled from live atlas tiles
        val cx = 31.5f
        val rx = 25.0f
        val ry = 12.6f
        val stepH = 13.5f
        val topCenterY = 15.5f
        for (y in 0 until ICON_SIZE) {
            val fy = y + 0.5f
            for (x in 0 until ICON_SIZE) {
                val fx = x + 0.5f
                val dx = fx - cx
                val adx = abs(dx)
                if (adx > rx) continue
                val dyTop = fy - topCenterY
                // Back half of upper step (u <= 0.55)
                if (adx / rx + abs(dyTop) / ry <= 1.0f) {
                    val u = 0.5f + 0.5f * (dx / rx + dyTop / ry)
                    val v = 0.5f + 0.5f * (dyTop / ry - dx / rx)
                    if (v <= 0.52f) {
                        val s = sampleTile(atlas, topTile, u, v)
                        base[y * ICON_SIZE + x] = shadeFace(s, 1.08f, warmLift = 0.10f)
                    }
                } else {
                    val frontLipY = topCenterY + ry * (1f - adx / rx) - 6.3f
                    if (dx >= -rx * 0.05f && fy >= frontLipY && fy <= frontLipY + stepH) {
                        val u = (dx / rx).coerceIn(0f, 1f)
                        val v = ((fy - frontLipY) / (stepH * 2f)).coerceIn(0f, 1f)
                        val s = sampleTile(atlas, rightTile, u, v)
                        base[y * ICON_SIZE + x] = shadeFace(s, 0.78f, coolTint = 0.14f)
                    }
                }
            }
        }
        applySoftOutline(base, 0xCC1E2434.toInt())
        return base
    }

    private fun renderSignFromAtlas(atlas: IntArray, tileId: Int): IntArray {
        val out = IntArray(ICON_SIZE * ICON_SIZE)
        for (y in 36..58) for (x in 28..35) {
            val s = sampleTile(atlas, TileId.OAK_PLANKS, (x - 28) / 8f, (y - 36) / 22f)
            out[y * ICON_SIZE + x] = shadeFace(s, 0.85f)
        }
        for (y in 12..38) for (x in 8..55) {
            val u = (x - 8) / 48f
            val v = (y - 12) / 26f
            val s = sampleTile(atlas, tileId, u, v)
            out[y * ICON_SIZE + x] = s
        }
        applySoftOutline(out, 0xCC3D2714.toInt())
        return out
    }

    private fun renderFenceFromAtlas(atlas: IntArray, tileId: Int): IntArray {
        val out = IntArray(ICON_SIZE * ICON_SIZE)
        for (y in 10..55) {
            val v = (y - 10) / 46f
            for (x in 13..22) out[y * ICON_SIZE + x] = shadeFace(sampleTile(atlas, tileId, (x - 13) / 10f, v), 0.96f)
            for (x in 41..50) out[y * ICON_SIZE + x] = shadeFace(sampleTile(atlas, tileId, (x - 41) / 10f, v), 0.88f)
        }
        for (x in 8..55) {
            val u = (x - 8) / 48f
            for (y in 19..26) out[y * ICON_SIZE + x] = shadeFace(sampleTile(atlas, tileId, u, (y - 19) / 8f), 1.05f, warmLift = 0.08f)
            for (y in 37..44) out[y * ICON_SIZE + x] = shadeFace(sampleTile(atlas, tileId, u, (y - 37) / 8f), 0.94f)
        }
        applySoftOutline(out, 0xCC2C2014.toInt())
        return out
    }

    private fun blitTileScaled(atlas: IntArray, tileId: Int, pad: Int, borderCol: Int): IntArray {
        val out = IntArray(ICON_SIZE * ICON_SIZE)
        val span = (ICON_SIZE - pad * 2).coerceAtLeast(1)
        for (y in pad until ICON_SIZE - pad) {
            val v = (y - pad) / span.toFloat()
            for (x in pad until ICON_SIZE - pad) {
                val u = (x - pad) / span.toFloat()
                out[y * ICON_SIZE + x] = sampleTile(atlas, tileId, u, v)
            }
        }
        if (borderCol != 0) applySoftOutline(out, borderCol)
        return out
    }

    private fun applySoftOutline(buf: IntArray, outlineCol: Int) {
        val copy = buf.copyOf()
        for (y in 1 until ICON_SIZE - 1) for (x in 1 until ICON_SIZE - 1) {
            val i = y * ICON_SIZE + x
            if (((buf[i] ushr 24) and 0xFF) < 20) {
                val neighbor =
                    ((buf[i - 1] ushr 24) and 0xFF) > 120 ||
                        ((buf[i + 1] ushr 24) and 0xFF) > 120 ||
                        ((buf[i - ICON_SIZE] ushr 24) and 0xFF) > 120 ||
                        ((buf[i + ICON_SIZE] ushr 24) and 0xFF) > 120
                if (neighbor) copy[i] = blendOver(copy[i], outlineCol, 0.72f)
            }
        }
        System.arraycopy(copy, 0, buf, 0, buf.size)
    }
}
