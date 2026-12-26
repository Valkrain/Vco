package com.example.game.render

import com.example.game.core.ArmorSlot
import com.example.game.core.IconStyle
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.render.AtlasPainter.argb
import com.example.game.render.AtlasPainter.blendOver
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.lerpColor
import com.example.game.render.AtlasPainter.polyDist
import com.example.game.render.AtlasPainter.sdRoundBox
import com.example.game.render.AtlasPainter.sdSegment
import com.example.game.render.AtlasPainter.smoothstep
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Pure-Kotlin 64x64 painted cel-shaded sprite painter for non-block inventory items.
 * Shares the exact warm-highlight / cool-shadow tonal palette and anti-aliased SDF
 * rendering helpers as [AtlasPainter] so every UI icon harmonizes with the 3D world atlas.
 */
internal object ItemIconSprites {
    private const val S = 64
    private const val LAST = 63

    internal class SpriteBuf {
        val px = IntArray(S * S)

        fun set(x: Int, y: Int, col: Int) {
            if (x in 0 until S && y in 0 until S) px[y * S + x] = col
        }

        fun blend(x: Int, y: Int, src: Int, alphaMult: Float = 1f) {
            if (x !in 0 until S || y !in 0 until S) return
            val i = y * S + x
            val dst = px[i]
            val sa = (((src ushr 24) and 0xFF) / 255f) * alphaMult.coerceIn(0f, 1f)
            if (sa <= 0.002f) return
            val da = ((dst ushr 24) and 0xFF) / 255f
            val outA = sa + da * (1f - sa)
            if (outA <= 0.002f) return
            val sr = (src ushr 16) and 0xFF
            val sg = (src ushr 8) and 0xFF
            val sb = src and 0xFF
            val dr = (dst ushr 16) and 0xFF
            val dg = (dst ushr 8) and 0xFF
            val db = dst and 0xFF
            val inv = 1f - sa
            px[i] = argb(
                (outA * 255f).toInt(),
                ((sr * sa + dr * da * inv) / outA).toInt(),
                ((sg * sa + dg * da * inv) / outA).toInt(),
                ((sb * sa + db * da * inv) / outA).toInt(),
            )
        }

        fun fillRect(x0: Int, y0: Int, x1: Int, y1: Int, col: Int) {
            val ix0 = x0.coerceIn(0, LAST)
            val ix1 = x1.coerceIn(0, LAST)
            val iy0 = y0.coerceIn(0, LAST)
            val iy1 = y1.coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) blend(x, y, col)
        }

        fun fillRoundRect(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, col: Int, aa: Float = 1.0f) {
            val ix0 = floor(x0 - aa - 1f).toInt().coerceIn(0, LAST)
            val ix1 = ceil(x1 + aa + 1f).toInt().coerceIn(0, LAST)
            val iy0 = floor(y0 - aa - 1f).toInt().coerceIn(0, LAST)
            val iy1 = ceil(y1 + aa + 1f).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val d = sdRoundBox(x + 0.5f, y + 0.5f, x0, y0, x1, y1, r)
                if (d < aa) blend(x, y, col, 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d))
            }
        }

        fun strokeRoundRect(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, width: Float, col: Int) {
            val hw = width * 0.5f
            val ix0 = floor(x0 - hw - 2f).toInt().coerceIn(0, LAST)
            val ix1 = ceil(x1 + hw + 2f).toInt().coerceIn(0, LAST)
            val iy0 = floor(y0 - hw - 2f).toInt().coerceIn(0, LAST)
            val iy1 = ceil(y1 + hw + 2f).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val d = abs(sdRoundBox(x + 0.5f, y + 0.5f, x0, y0, x1, y1, r)) - hw
                if (d < 1.0f) blend(x, y, col, 1f - smoothstep(-0.5f, 0.5f, d))
            }
        }

        fun fillCircle(cx: Float, cy: Float, r: Float, col: Int, aa: Float = 1.0f) {
            val ix0 = floor(cx - r - aa - 1f).toInt().coerceIn(0, LAST)
            val ix1 = ceil(cx + r + aa + 1f).toInt().coerceIn(0, LAST)
            val iy0 = floor(cy - r - aa - 1f).toInt().coerceIn(0, LAST)
            val iy1 = ceil(cy + r + aa + 1f).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                val d = sqrt(dx * dx + dy * dy) - r
                if (d < aa) blend(x, y, col, 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d))
            }
        }

        fun strokeCircle(cx: Float, cy: Float, r: Float, width: Float, col: Int) {
            val hw = width * 0.5f
            val ix0 = floor(cx - r - hw - 2f).toInt().coerceIn(0, LAST)
            val ix1 = ceil(cx + r + hw + 2f).toInt().coerceIn(0, LAST)
            val iy0 = floor(cy - r - hw - 2f).toInt().coerceIn(0, LAST)
            val iy1 = ceil(cy + r + hw + 2f).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val dx = x + 0.5f - cx
                val dy = y + 0.5f - cy
                val d = abs(sqrt(dx * dx + dy * dy) - r) - hw
                if (d < 1.0f) blend(x, y, col, 1f - smoothstep(-0.5f, 0.5f, d))
            }
        }

        fun line(ax: Float, ay: Float, bx: Float, by: Float, halfW: Float, col: Int) {
            val pad = halfW + 2f
            val ix0 = floor(min(ax, bx) - pad).toInt().coerceIn(0, LAST)
            val ix1 = ceil(max(ax, bx) + pad).toInt().coerceIn(0, LAST)
            val iy0 = floor(min(ay, by) - pad).toInt().coerceIn(0, LAST)
            val iy1 = ceil(max(ay, by) + pad).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val d = sdSegment(x + 0.5f, y + 0.5f, ax, ay, bx, by) - halfW
                if (d < 1.0f) blend(x, y, col, 1f - smoothstep(-0.5f, 0.5f, d))
            }
        }

        fun fillPoly(xs: FloatArray, ys: FloatArray, col: Int) {
            var minX = S.toFloat(); var maxX = 0f; var minY = S.toFloat(); var maxY = 0f
            for (i in xs.indices) {
                minX = min(minX, xs[i]); maxX = max(maxX, xs[i])
                minY = min(minY, ys[i]); maxY = max(maxY, ys[i])
            }
            val ix0 = floor(minX - 2f).toInt().coerceIn(0, LAST)
            val ix1 = ceil(maxX + 2f).toInt().coerceIn(0, LAST)
            val iy0 = floor(minY - 2f).toInt().coerceIn(0, LAST)
            val iy1 = ceil(maxY + 2f).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val d = polyDist(x + 0.5f, y + 0.5f, xs, ys)
                if (d < 1.0f) blend(x, y, col, 1f - smoothstep(-0.5f, 0.5f, d))
            }
        }

        fun strokePoly(xs: FloatArray, ys: FloatArray, width: Float, col: Int) {
            val hw = width * 0.5f
            var minX = S.toFloat(); var maxX = 0f; var minY = S.toFloat(); var maxY = 0f
            for (i in xs.indices) {
                minX = min(minX, xs[i]); maxX = max(maxX, xs[i])
                minY = min(minY, ys[i]); maxY = max(maxY, ys[i])
            }
            val ix0 = floor(minX - hw - 2f).toInt().coerceIn(0, LAST)
            val ix1 = ceil(maxX + hw + 2f).toInt().coerceIn(0, LAST)
            val iy0 = floor(minY - hw - 2f).toInt().coerceIn(0, LAST)
            val iy1 = ceil(maxY + hw + 2f).toInt().coerceIn(0, LAST)
            for (y in iy0..iy1) for (x in ix0..ix1) {
                val d = abs(polyDist(x + 0.5f, y + 0.5f, xs, ys)) - hw
                if (d < 1.0f) blend(x, y, col, 1f - smoothstep(-0.5f, 0.5f, d))
            }
        }

        /** Subtle cel-shaded inner sheen & dark-tinted silhouette contour pass over the 64x64 sprite. */
        fun addCelOutlineAndSheen(outlineCol: Int) {
            val out = px.copyOf()
            val ol = (outlineCol and 0x00FFFFFF) or 0xD8000000.toInt()
            for (y in 1 until LAST) for (x in 1 until LAST) {
                val i = y * S + x
                if (((px[i] ushr 24) and 0xFF) < 20) {
                    val hasOpaqueNeighbor =
                        ((px[i - 1] ushr 24) and 0xFF) > 130 ||
                            ((px[i + 1] ushr 24) and 0xFF) > 130 ||
                            ((px[i - S] ushr 24) and 0xFF) > 130 ||
                            ((px[i + S] ushr 24) and 0xFF) > 130
                    if (hasOpaqueNeighbor) {
                        out[i] = blendOver(out[i], ol, 0.72f)
                    }
                }
            }
            System.arraycopy(out, 0, px, 0, px.size)
        }
    }

    fun paintItem(def: ItemDef): IntArray {
        val b = SpriteBuf()
        val base = def.primaryColor or 0xFF000000.toInt()
        val sec = def.secondaryColor or 0xFF000000.toInt()
        val hi = warmHighlight(base, 0.34f)
        val spec = warmHighlight(base, 0.62f)
        val sh = coolShadow(base, 0.32f)
        val outline = lerpColor(coolShadow(sec, 0.45f), 0xFF1A2033.toInt(), 0.45f)
        val woodDark = 0xFF5A371A.toInt()
        val woodMid = 0xFF9C6B3C.toInt()
        val woodHi = 0xFFC7945B.toInt()

        when {
            ScavengerIconSprites.paintIfScavenger(b, def) -> Unit
            CddaResourceSprites.paintIfResource(b, def) -> Unit
            def.id == ItemId.VOID_ELIXIR -> paintElixir(b, base, sec, hi, spec, outline)
            def.id == ItemId.DRAGON_SCALE -> paintDragonScale(b, base, sec, hi, spec)
            def.id == ItemId.RELIC_DUST || def.id == ItemId.GUNPOWDER || def.id == ItemId.BONE_MEAL ->
                paintDustPile(b, base, sec, hi, spec)
            def.id == ItemId.MELON_SLICE -> paintMelonSlice(b, base, sec, hi)
            def.id == ItemId.RAW_BEEF || def.id == ItemId.COOKED_BEEF ||
                def.id == ItemId.RAW_PORK || def.id == ItemId.COOKED_PORK ->
                paintMeatCut(b, base, sec, hi)
            def.id == ItemId.SLIMEBALL || def.id == ItemId.CLAY_BALL || def.id == ItemId.SNOWBALL ->
                paintOrbLike(b, base, sec, hi, spec, ring = false)
            def.id == ItemId.RAW_COPPER || def.id == ItemId.RAW_IRON || def.id == ItemId.RAW_GOLD || def.id == ItemId.COAL ->
                paintRawOre(b, base, sec, hi, spec)
            def.iconStyle == IconStyle.BREAD -> paintBread(b, base, sec, hi, spec)
            def.iconStyle == IconStyle.LEATHER -> paintLeatherHide(b, base, sec, hi, outline)
            def.iconStyle == IconStyle.FEATHER -> paintFeather(b, base, sec, hi)
            def.iconStyle == IconStyle.PICKAXE -> paintPickaxe(b, base, sh, hi, spec, woodDark, woodMid, woodHi)
            def.iconStyle == IconStyle.AXE -> paintAxe(b, base, sh, hi, spec, woodDark, woodMid, woodHi)
            def.iconStyle == IconStyle.SHOVEL -> paintShovel(b, base, sh, hi, spec, woodDark, woodMid, woodHi)
            def.iconStyle == IconStyle.SWORD -> paintSword(b, base, sh, hi, spec, sec, woodDark, woodMid)
            def.iconStyle == IconStyle.HOE -> paintHoe(b, base, sh, hi, spec, woodDark, woodMid, woodHi)
            def.iconStyle == IconStyle.SHEARS -> paintShears(b, base, sec, hi, spec)
            def.iconStyle == IconStyle.BOW -> paintBow(b, base, sec, hi, woodDark)
            def.iconStyle == IconStyle.ARROW -> paintArrow(b, base, sec, hi, woodDark, woodMid, woodHi)
            def.iconStyle == IconStyle.FLINT_STEEL -> paintFlintSteel(b, base, sec, hi, spec)
            def.iconStyle == IconStyle.COMPASS -> paintCompass(b, base, sec, hi)
            def.iconStyle == IconStyle.FISHING_ROD -> paintFishingRod(b, base, sec, hi, woodDark)
            def.iconStyle == IconStyle.ARMOR -> paintArmor(b, def.armorSlot, base, sh, hi, spec, sec)
            def.iconStyle == IconStyle.INGOT -> paintIngot(b, base, sh, hi, spec)
            def.iconStyle == IconStyle.GEM || def.iconStyle == IconStyle.RELIC -> paintGem(b, base, sh, hi, spec)
            def.iconStyle == IconStyle.STICK -> paintStick(b, base, sh, hi)
            def.iconStyle == IconStyle.FOOD -> paintApple(b, base, sec, hi, spec, woodDark)
            def.iconStyle == IconStyle.ORB -> paintOrbLike(b, base, sec, hi, spec, ring = def.bossTier >= 0)
            def.iconStyle == IconStyle.EYE -> paintEnderEye(b, base, sec, hi)
            def.iconStyle == IconStyle.BUCKET -> paintBucket(b, def.id, base, sec, hi, spec)
            def.iconStyle == IconStyle.SAPLING -> paintSapling(b, base, sec, sh, hi)
            def.iconStyle == IconStyle.WHEAT -> paintWheat(b, base, sec, hi, spec)
            def.iconStyle == IconStyle.STRING -> paintString(b, base, sec, hi)
            def.iconStyle == IconStyle.BOWL -> paintBowl(b, base, sec, hi, stew = false)
            def.iconStyle == IconStyle.STEW -> paintBowl(b, base, sec, hi, stew = true)
            def.iconStyle == IconStyle.PAPER -> paintPaper(b, base, sec, hi)
            def.iconStyle == IconStyle.BOOK -> paintBook(b, base, sec, hi)
            def.iconStyle == IconStyle.FISH -> paintFish(b, base, sec, hi, spec)
            def.iconStyle == IconStyle.SEED_BAG -> paintSeedBag(b, base, sec, sh, hi)
            def.iconStyle == IconStyle.BIOME_SEED -> paintBiomeSeed(b, base, sec, sh, hi, spec)
            else -> paintGem(b, base, sh, hi, spec)
        }
        b.addCelOutlineAndSheen(outline)
        return b.px
    }

    private fun handle(b: SpriteBuf, x0: Float, y0: Float, x1: Float, y1: Float, w: Float, dark: Int, mid: Int, hi: Int) {
        b.line(x0, y0, x1, y1, w + 1.1f, dark)
        b.line(x0, y0, x1, y1, w * 0.72f, mid)
        b.line(x0 - 0.8f, y0 - 0.8f, x1 - 0.8f, y1 - 0.8f, w * 0.25f, hi)
        // Pommel cap
        b.fillCircle(x0, y0, w * 1.05f, dark)
        b.fillCircle(x0 - 0.5f, y0 - 0.5f, w * 0.65f, hi)
    }

    private fun paintPickaxe(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int, wd: Int, wm: Int, wh: Int) {
        handle(b, 14f, 51f, 44f, 20f, 3.2f, wd, wm, wh)
        val xs = floatArrayOf(13f, 26f, 41f, 52f, 54f, 45f, 36f, 25f, 17f)
        val ys = floatArrayOf(16f, 10f, 10f, 16f, 37f, 27f, 21f, 21f, 25f)
        b.fillPoly(xs, ys, sh)
        b.fillPoly(floatArrayOf(15f, 27f, 41f, 50f, 51f, 42f, 27f), floatArrayOf(16f, 11f, 11f, 17f, 29f, 18f, 18f), base)
        b.line(18f, 16f, 46f, 15f, 1.8f, hi)
        b.fillCircle(41f, 14f, 2.2f, spec)
        b.fillRoundRect(39f, 14f, 47f, 24f, 2.2f, sh)
        b.fillRoundRect(40f, 15f, 45f, 22f, 1.8f, hi)
    }

    private fun paintAxe(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int, wd: Int, wm: Int, wh: Int) {
        handle(b, 15f, 52f, 43f, 18f, 3.3f, wd, wm, wh)
        val xs = floatArrayOf(28f, 48f, 55f, 51f, 38f, 29f)
        val ys = floatArrayOf(10f, 9f, 22f, 36f, 33f, 24f)
        b.fillPoly(xs, ys, sh)
        b.fillPoly(floatArrayOf(30f, 46f, 52f, 47f, 38f), floatArrayOf(12f, 12f, 22f, 32f, 28f), base)
        // Gleaming curved cutting edge
        b.line(48f, 12f, 52f, 23f, 2.2f, hi)
        b.line(52f, 23f, 48f, 33f, 1.8f, spec)
    }

    private fun paintShovel(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int, wd: Int, wm: Int, wh: Int) {
        handle(b, 14f, 51f, 38f, 27f, 3.1f, wd, wm, wh)
        val xs = floatArrayOf(31f, 43f, 53f, 52f, 40f, 29f)
        val ys = floatArrayOf(21f, 9f, 11f, 22f, 34f, 31f)
        b.fillPoly(xs, ys, sh)
        b.fillPoly(floatArrayOf(33f, 43f, 50f, 49f, 39f), floatArrayOf(21f, 12f, 13f, 21f, 30f), base)
        b.line(37f, 23f, 47f, 13f, 2.0f, hi)
        b.fillCircle(45f, 15f, 2.0f, spec)
    }

    private fun paintSword(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int, sec: Int, wd: Int, wm: Int) {
        // Leather grip & gold pommel
        b.line(12f, 52f, 25f, 39f, 3.2f, wd)
        b.line(12f, 52f, 25f, 39f, 2.0f, wm)
        b.fillCircle(11f, 53f, 4.2f, 0xFFB45309.toInt())
        b.fillCircle(10f, 52f, 2.6f, 0xFFFDE047.toInt())
        // Tapered cel blade with center fuller
        val bx = floatArrayOf(22f, 47f, 55f, 53f, 28f)
        val by = floatArrayOf(36f, 11f, 9f, 17f, 42f)
        b.fillPoly(bx, by, sh)
        b.fillPoly(floatArrayOf(23f, 47f, 54f, 26f), floatArrayOf(36f, 12f, 10f, 39f), hi)
        b.line(27f, 37f, 49f, 15f, 2.0f, base)
        b.line(28f, 32f, 47f, 13f, 1.0f, spec)
        // Crossguard
        b.line(17f, 33f, 31f, 47f, 3.8f, coolShadow(sec, 0.35f))
        b.line(18f, 34f, 30f, 46f, 2.4f, 0xFFFACC15.toInt())
        b.fillCircle(17f, 33f, 2.4f, 0xFFFDE047.toInt())
        b.fillCircle(31f, 47f, 2.4f, 0xFFFDE047.toInt())
    }

    private fun paintHoe(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int, wd: Int, wm: Int, wh: Int) {
        handle(b, 14f, 51f, 43f, 20f, 3.0f, wd, wm, wh)
        val xs = floatArrayOf(25f, 51f, 52f, 44f, 38f, 26f)
        val ys = floatArrayOf(13f, 13f, 27f, 27f, 21f, 20f)
        b.fillPoly(xs, ys, sh)
        b.fillRoundRect(26f, 14f, 50f, 19f, 1.5f, base)
        b.line(28f, 15.5f, 48f, 15.5f, 1.4f, spec)
        b.fillRoundRect(43f, 18f, 50f, 25f, 1.5f, hi)
    }

    private fun paintShears(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        b.line(16f, 48f, 46f, 16f, 4.6f, coolShadow(sec, 0.25f))
        b.line(16f, 48f, 46f, 16f, 3.0f, base)
        b.line(48f, 48f, 18f, 16f, 4.6f, coolShadow(sec, 0.35f))
        b.line(48f, 48f, 18f, 16f, 3.0f, hi)
        b.fillCircle(32f, 32f, 5.2f, sec)
        b.fillCircle(31f, 31f, 3.2f, spec)
        b.strokeCircle(17f, 49f, 6f, 3.2f, 0xFFDC2626.toInt())
        b.strokeCircle(47f, 49f, 6f, 3.2f, 0xFFDC2626.toInt())
    }

    private fun paintBow(b: SpriteBuf, base: Int, sec: Int, hi: Int, wd: Int) {
        b.line(16f, 12f, 50f, 48f, 1.2f, sec)
        var px0 = 15f; var py0 = 12f
        for (i in 1..12) {
            val t = i / 12f
            val u = 1f - t
            val cx = u * u * 15f + 2f * u * t * 50f + t * t * 50f
            val cy = u * u * 12f + 2f * u * t * 10f + t * t * 48f
            b.line(px0, py0, cx, cy, 3.8f, wd)
            b.line(px0, py0, cx, cy, 2.4f, base)
            b.line(px0 - 0.7f, py0 - 0.7f, cx - 0.7f, cy - 0.7f, 0.9f, hi)
            px0 = cx; py0 = cy
        }
        b.line(38f, 20f, 44f, 27f, 4.2f, 0xFF5A371A.toInt())
        b.line(38f, 20f, 44f, 27f, 2.8f, 0xFFA86C42.toInt())
    }

    private fun paintArrow(b: SpriteBuf, base: Int, sec: Int, hi: Int, wd: Int, wm: Int, wh: Int) {
        handle(b, 14f, 50f, 46f, 18f, 2.1f, wd, wm, wh)
        // Fletching feathers
        b.fillPoly(floatArrayOf(10f, 18f, 21f, 13f), floatArrayOf(42f, 43f, 47f, 46f), sec)
        b.fillPoly(floatArrayOf(18f, 22f, 22f, 18f), floatArrayOf(54f, 46f, 43f, 51f), warmHighlight(sec, 0.15f))
        // Arrowhead
        b.fillPoly(floatArrayOf(54f, 38f, 46f), floatArrayOf(10f, 16f, 26f), base)
        b.line(52f, 12f, 41f, 17f, 1.4f, hi)
    }

    private fun paintFlintSteel(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        b.strokeCircle(26f, 31f, 14f, 5.8f, coolShadow(base, 0.25f))
        b.strokeCircle(26f, 31f, 14f, 3.4f, hi)
        b.fillPoly(floatArrayOf(35f, 54f, 50f, 30f), floatArrayOf(27f, 35f, 53f, 45f), sec)
        b.line(38f, 32f, 49f, 37f, 1.6f, warmHighlight(sec, 0.35f))
        b.fillCircle(39f, 20f, 5.0f, 0xFFFACC15.toInt())
        b.fillCircle(38.5f, 19.5f, 2.5f, 0xFFFFFFFF.toInt())
        b.fillCircle(46f, 14f, 2.0f, spec)
    }

    private fun paintCompass(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.fillCircle(32f, 33f, 21f, coolShadow(base, 0.38f))
        b.fillCircle(32f, 32f, 19f, hi)
        b.fillCircle(32f, 32f, 15f, 0xFF1E293B.toInt())
        b.fillCircle(32f, 32f, 12.5f, 0xFF0F172A.toInt())
        b.fillPoly(floatArrayOf(32f, 46f, 29f), floatArrayOf(32f, 18f, 29f), sec)
        b.fillPoly(floatArrayOf(32f, 18f, 35f), floatArrayOf(32f, 46f, 35f), 0xFFF8FAFC.toInt())
        b.fillCircle(32f, 32f, 3.4f, 0xFFFCD34D.toInt())
    }

    private fun paintFishingRod(b: SpriteBuf, base: Int, sec: Int, hi: Int, wd: Int) {
        b.line(12f, 53f, 47f, 13f, 3.6f, wd)
        b.line(12f, 53f, 47f, 13f, 2.3f, base)
        b.line(13f, 51f, 45f, 14f, 0.9f, hi)
        b.line(47f, 13f, 50f, 42f, 1.0f, sec)
        b.strokeCircle(47f, 46f, 5.2f, 2.0f, 0xFFCBD5E1.toInt())
        b.fillCircle(52f, 42f, 2.2f, 0xFFEF4444.toInt())
    }

    private fun paintArmor(b: SpriteBuf, slot: ArmorSlot?, base: Int, sh: Int, hi: Int, spec: Int, sec: Int) {
        when (slot) {
            ArmorSlot.HELMET -> {
                val xs = floatArrayOf(12f, 18f, 46f, 52f, 52f, 39f, 39f, 25f, 25f, 12f)
                val ys = floatArrayOf(22f, 14f, 14f, 22f, 48f, 48f, 35f, 35f, 48f, 48f)
                b.fillPoly(xs, ys, sh)
                b.fillRoundRect(15f, 17f, 49f, 30f, 4f, base)
                b.fillRoundRect(17f, 18f, 38f, 24f, 3f, hi)
                b.line(19f, 20f, 34f, 20f, 1.6f, spec)
                b.fillRoundRect(14f, 30f, 23f, 45f, 2f, base)
                b.fillRoundRect(41f, 30f, 50f, 45f, 2f, sh)
            }
            ArmorSlot.CHEST, ArmorSlot.BASE_TORSO, ArmorSlot.OUTER_TORSO -> {
                val xs = floatArrayOf(9f, 23f, 32f, 41f, 55f, 55f, 46f, 46f, 18f, 18f, 9f)
                val ys = floatArrayOf(14f, 14f, 24f, 14f, 14f, 30f, 32f, 54f, 54f, 32f, 30f)
                b.fillPoly(xs, ys, sh)
                b.fillRoundRect(18f, 23f, 44f, 51f, 3f, base)
                b.fillRoundRect(12f, 17f, 22f, 28f, 3f, hi)
                b.fillRoundRect(20f, 27f, 32f, 48f, 3f, hi)
                b.line(23f, 29f, 36f, 29f, 1.6f, spec)
                b.fillRoundRect(18f, 46f, 46f, 51f, 1.5f, sec)
            }
            ArmorSlot.HANDS -> {
                // Pair of cel-shaded tactical/leather gloves
                b.fillRoundRect(10f, 20f, 27f, 50f, 4f, base)
                b.fillRoundRect(10f, 42f, 27f, 52f, 2f, sec)
                b.fillRoundRect(13f, 24f, 22f, 39f, 2f, hi)
                b.fillRoundRect(24f, 28f, 30f, 39f, 2f, sh)
                b.fillRoundRect(37f, 20f, 54f, 50f, 4f, sh)
                b.fillRoundRect(37f, 42f, 54f, 52f, 2f, sec)
                b.fillRoundRect(40f, 24f, 49f, 39f, 2f, base)
                b.fillRoundRect(34f, 28f, 40f, 39f, 2f, sh)
            }
            ArmorSlot.LEGS -> {
                b.fillRoundRect(14f, 12f, 50f, 22f, 3f, sec)
                b.fillRoundRect(15f, 20f, 30f, 54f, 3f, base)
                b.fillRoundRect(34f, 20f, 49f, 54f, 3f, sh)
                b.fillRoundRect(17f, 23f, 25f, 50f, 2f, hi)
                b.fillRoundRect(17f, 33f, 27f, 40f, 2f, spec)
                b.fillRoundRect(36f, 33f, 46f, 40f, 2f, base)
            }
            ArmorSlot.BOOTS -> {
                b.fillRoundRect(10f, 18f, 26f, 50f, 3f, base)
                b.fillRoundRect(6f, 37f, 27f, 52f, 4f, base)
                b.fillRoundRect(12f, 21f, 20f, 42f, 2f, hi)
                b.fillRoundRect(6f, 47f, 27f, 53f, 2f, coolShadow(sec, 0.35f))
                b.fillRoundRect(38f, 18f, 54f, 50f, 3f, sh)
                b.fillRoundRect(37f, 37f, 58f, 52f, 4f, sh)
                b.fillRoundRect(41f, 22f, 49f, 42f, 2f, base)
                b.fillRoundRect(37f, 47f, 58f, 53f, 2f, coolShadow(sec, 0.4f))
            }
            ArmorSlot.BACK -> {
                // Cel-shaded field rucksack: straps, main pack body, top flap, side pockets & brass buckles
                b.fillRoundRect(11f, 16f, 19f, 52f, 3f, sh)
                b.fillRoundRect(45f, 16f, 53f, 52f, 3f, sh)
                b.fillRoundRect(15f, 14f, 49f, 55f, 6f, base)
                b.fillRoundRect(18f, 17f, 44f, 52f, 4f, hi)
                b.fillRoundRect(14f, 13f, 50f, 30f, 5f, sec)
                b.fillRoundRect(17f, 15f, 46f, 26f, 4f, base)
                b.fillRoundRect(20f, 36f, 44f, 50f, 3f, sh)
                b.fillRoundRect(22f, 38f, 42f, 48f, 2f, base)
                // Brass strap buckles & top grab loop
                b.fillRoundRect(26f, 8f, 38f, 14f, 3f, sh)
                b.fillRoundRect(22f, 27f, 27f, 34f, 1.5f, spec)
                b.fillRoundRect(37f, 27f, 42f, 34f, 1.5f, spec)
            }
            null -> paintLeatherHide(b, base, sec, hi, sh)
        }
    }

    private fun paintIngot(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int) {
        val body = floatArrayOf(15f, 49f, 56f, 8f)
        val bodyY = floatArrayOf(21f, 21f, 46f, 46f)
        b.fillPoly(body, bodyY, sh)
        b.fillPoly(floatArrayOf(16f, 48f, 42f, 12f), floatArrayOf(22f, 22f, 34f, 34f), base)
        b.fillPoly(floatArrayOf(18f, 44f, 39f, 15f), floatArrayOf(24f, 24f, 30f, 30f), hi)
        b.line(18f, 38f, 44f, 38f, 2.0f, hi)
        b.line(20f, 25f, 35f, 25f, 1.4f, spec)
    }

    private fun paintGem(b: SpriteBuf, base: Int, sh: Int, hi: Int, spec: Int) {
        b.fillPoly(floatArrayOf(32f, 53f, 32f, 11f), floatArrayOf(7f, 32f, 57f, 32f), sh)
        b.fillPoly(floatArrayOf(32f, 32f, 11f), floatArrayOf(7f, 32f, 32f), hi)
        b.fillPoly(floatArrayOf(32f, 53f, 32f), floatArrayOf(7f, 32f, 32f), base)
        b.fillPoly(floatArrayOf(11f, 32f, 32f), floatArrayOf(32f, 32f, 57f), lerpColor(base, sh, 0.45f))
        b.fillCircle(26f, 22f, 3.6f, spec)
    }

    private fun paintRawOre(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        b.fillCircle(32f, 33f, 18f, coolShadow(sec, 0.25f))
        b.fillPoly(floatArrayOf(16f, 30f, 48f, 50f, 35f, 17f), floatArrayOf(24f, 14f, 20f, 39f, 50f, 43f), base)
        b.fillPoly(floatArrayOf(18f, 31f, 39f, 24f), floatArrayOf(25f, 15f, 24f, 32f), hi)
        b.fillCircle(42f, 36f, 5.2f, sec)
        b.fillCircle(25f, 22f, 3.2f, spec)
    }

    private fun paintStick(b: SpriteBuf, base: Int, sh: Int, hi: Int) {
        handle(b, 14f, 50f, 50f, 14f, 4.2f, sh, base, hi)
    }

    private fun paintApple(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int, wd: Int) {
        b.fillCircle(32f, 37f, 18.5f, coolShadow(base, 0.28f))
        b.fillCircle(31f, 35.5f, 16.5f, base)
        b.fillCircle(24f, 29f, 7.2f, hi)
        b.fillCircle(21.5f, 26.5f, 3.2f, spec)
        b.fillRoundRect(29.5f, 10f, 34.5f, 22f, 2f, wd)
        b.fillPoly(floatArrayOf(33f, 44f, 50f, 41f), floatArrayOf(16f, 10f, 15f, 20f), sec)
        b.line(35f, 15f, 46f, 14f, 1.0f, warmHighlight(sec, 0.35f))
    }

    private fun paintMelonSlice(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.fillPoly(floatArrayOf(10f, 54f, 32f), floatArrayOf(46f, 46f, 13f), base)
        b.fillPoly(floatArrayOf(16f, 48f, 32f), floatArrayOf(43f, 43f, 18f), hi)
        b.fillRoundRect(9f, 44f, 55f, 51f, 3f, sec)
        b.fillRoundRect(11f, 41f, 53f, 45f, 2f, 0xFFECFCCB.toInt())
        b.fillCircle(26f, 36f, 2.0f, 0xFF1E293B.toInt())
        b.fillCircle(38f, 35f, 2.0f, 0xFF1E293B.toInt())
        b.fillCircle(32f, 28f, 2.0f, 0xFF1E293B.toInt())
    }

    private fun paintBread(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        b.fillRoundRect(8f, 23f, 56f, 48f, 11f, sec)
        b.fillRoundRect(10f, 20f, 54f, 42f, 10f, base)
        b.fillRoundRect(15f, 23f, 44f, 32f, 6f, hi)
        for (sx in listOf(22f, 32f, 42f)) b.line(sx - 2f, 23f, sx + 4f, 32f, 1.8f, sec)
        b.line(18f, 25f, 42f, 25f, 1.4f, spec)
    }

    private fun paintMeatCut(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.fillPoly(floatArrayOf(12f, 36f, 54f, 48f, 20f), floatArrayOf(27f, 15f, 28f, 48f, 49f), sec)
        b.fillPoly(floatArrayOf(16f, 36f, 49f, 44f, 22f), floatArrayOf(28f, 18f, 29f, 44f, 44f), base)
        b.line(23f, 32f, 42f, 26f, 2.2f, hi)
        b.fillCircle(24f, 37f, 4.4f, 0xFFF8FAFC.toInt())
        b.fillCircle(24f, 37f, 2.0f, 0xFFE2E8F0.toInt())
    }

    private fun paintLeatherHide(b: SpriteBuf, base: Int, sec: Int, hi: Int, outline: Int) {
        val xs = floatArrayOf(12f, 24f, 40f, 52f, 46f, 52f, 38f, 26f, 12f, 18f)
        val ys = floatArrayOf(14f, 20f, 20f, 14f, 32f, 50f, 45f, 45f, 50f, 32f)
        b.fillPoly(xs, ys, sec)
        b.fillRoundRect(19f, 22f, 45f, 43f, 4f, base)
        b.line(22f, 26f, 40f, 26f, 2.2f, hi)
        b.strokePoly(xs, ys, 1.2f, outline)
    }

    private fun paintFeather(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.line(15f, 52f, 48f, 12f, 1.8f, sec)
        b.fillPoly(floatArrayOf(18f, 32f, 50f, 46f, 28f), floatArrayOf(42f, 16f, 11f, 28f, 44f), base)
        b.line(24f, 38f, 47f, 14f, 2.2f, hi)
    }

    private fun paintOrbLike(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int, ring: Boolean) {
        if (ring) {
            b.strokeCircle(32f, 32f, 23f, 4.2f, 0xFFFACC15.toInt())
        }
        b.fillCircle(32f, 32f, 19.5f, coolShadow(sec, 0.25f))
        b.fillCircle(31f, 30.5f, 16.5f, base)
        b.fillCircle(24f, 23.5f, 7.6f, hi)
        b.fillCircle(21.5f, 21f, 3.6f, spec)
    }

    private fun paintElixir(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int, outline: Int) {
        b.fillRoundRect(25f, 10f, 39f, 22f, 2f, 0xFFE2E8F0.toInt())
        b.fillRoundRect(26f, 7f, 38f, 13f, 2f, 0xFF9C6B3C.toInt())
        b.fillCircle(32f, 38f, 17f, sec)
        b.fillCircle(31f, 37f, 14f, base)
        b.fillCircle(25f, 32f, 5.8f, hi)
        b.fillCircle(23f, 30f, 2.5f, spec)
        b.strokeCircle(32f, 38f, 17f, 1.8f, outline)
    }

    private fun paintEnderEye(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.fillCircle(32f, 32f, 21f, coolShadow(sec, 0.22f))
        b.fillCircle(32f, 32f, 17f, base)
        b.fillCircle(30f, 29f, 12f, hi)
        b.fillRoundRect(28f, 19f, 36f, 45f, 4f, 0xFF0F172A.toInt())
        b.fillCircle(25f, 23f, 4.4f, 0xFFFFFFFF.toInt())
    }

    private fun paintBucket(b: SpriteBuf, itemId: Int, base: Int, sec: Int, hi: Int, spec: Int) {
        b.strokeCircle(32f, 20f, 14f, 2.6f, sec)
        b.fillPoly(floatArrayOf(13f, 51f, 45f, 19f), floatArrayOf(20f, 20f, 54f, 54f), coolShadow(sec, 0.22f))
        b.fillRoundRect(18f, 24f, 32f, 51f, 2f, warmHighlight(sec, 0.25f))
        val fillCol = when (itemId) {
            ItemId.BUCKET_EMPTY -> 0xFF334155.toInt()
            else -> base
        }
        b.fillRoundRect(15f, 19f, 49f, 30f, 5f, fillCol)
        if (itemId != ItemId.BUCKET_EMPTY) {
            b.line(20f, 23f, 38f, 23f, 2.2f, hi)
            b.fillCircle(22f, 22f, 2.4f, spec)
        }
    }

    private fun paintSapling(b: SpriteBuf, base: Int, sec: Int, sh: Int, hi: Int) {
        b.fillRoundRect(28f, 32f, 36f, 55f, 2f, coolShadow(sec, 0.18f))
        b.fillCircle(24f, 27f, 12f, sh)
        b.fillCircle(40f, 27f, 11.5f, sh)
        b.fillCircle(32f, 21f, 14f, base)
        b.fillCircle(26f, 17f, 6.2f, hi)
    }

    private fun paintWheat(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        for ((dx, col) in listOf(-10f to sec, 0f to base, 10f to hi)) {
            b.line(32f + dx * 0.6f, 54f, 32f + dx, 14f, 3.0f, col)
            b.fillCircle(32f + dx, 16f, 4.4f, warmHighlight(col, 0.2f))
        }
        b.fillRoundRect(21f, 34f, 43f, 39f, 2f, 0xFF7D4B2A.toInt())
        b.fillCircle(41f, 14f, 2.2f, spec)
    }

    private fun paintString(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.strokeCircle(28f, 33f, 14f, 4.5f, sec)
        b.strokeCircle(36f, 29f, 13f, 4.0f, base)
        b.line(20f, 50f, 50f, 44f, 2.6f, hi)
    }

    private fun paintBowl(b: SpriteBuf, base: Int, sec: Int, hi: Int, stew: Boolean) {
        b.fillPoly(floatArrayOf(9f, 55f, 46f, 18f), floatArrayOf(29f, 29f, 52f, 52f), coolShadow(sec, 0.2f))
        b.fillRoundRect(14f, 31f, 38f, 49f, 4f, base)
        if (stew) {
            b.fillRoundRect(12f, 26f, 52f, 34f, 4f, 0xFFB87854.toInt())
            b.fillCircle(24f, 28f, 4.8f, 0xFFDC453E.toInt())
            b.fillCircle(39f, 29f, 4.8f, 0xFF9C724E.toInt())
            b.fillCircle(22.5f, 26.5f, 1.8f, 0xFFFCA5A5.toInt())
        } else {
            b.fillRoundRect(13f, 27f, 51f, 33f, 3f, hi)
        }
    }

    private fun paintPaper(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.fillRoundRect(15f, 11f, 51f, 55f, 3f, sec)
        b.fillRoundRect(12f, 8f, 48f, 52f, 3f, base)
        b.line(18f, 20f, 42f, 20f, 1.8f, 0xFF94A3B8.toInt())
        b.line(18f, 30f, 42f, 30f, 1.8f, 0xFF94A3B8.toInt())
        b.line(18f, 40f, 36f, 40f, 1.8f, 0xFF94A3B8.toInt())
        b.line(14f, 10f, 45f, 10f, 1.2f, hi)
    }

    private fun paintBook(b: SpriteBuf, base: Int, sec: Int, hi: Int) {
        b.fillRoundRect(13f, 10f, 51f, 54f, 4f, base)
        b.fillRoundRect(20f, 14f, 49f, 50f, 2f, sec)
        b.fillRoundRect(13f, 10f, 23f, 54f, 3f, hi)
        b.line(23f, 13f, 23f, 51f, 2.0f, 0xFFFCD34D.toInt())
    }

    private fun paintFish(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        b.fillPoly(floatArrayOf(9f, 23f, 9f), floatArrayOf(18f, 32f, 46f), sec)
        b.fillPoly(floatArrayOf(16f, 32f, 47f, 56f, 47f, 32f), floatArrayOf(32f, 18f, 20f, 32f, 44f, 46f), base)
        b.fillCircle(35f, 26f, 6.2f, hi)
        b.fillCircle(45f, 29f, 3.0f, 0xFF0F172A.toInt())
        b.fillCircle(44.2f, 28.2f, 1.3f, spec)
    }

    private fun paintSeedBag(b: SpriteBuf, base: Int, sec: Int, sh: Int, hi: Int) {
        val xs = floatArrayOf(22f, 42f, 52f, 42f, 22f, 12f)
        val ys = floatArrayOf(20f, 20f, 49f, 55f, 55f, 49f)
        b.fillPoly(xs, ys, base)
        b.fillRoundRect(32f, 23f, 46f, 52f, 3f, sh)
        b.fillRoundRect(19f, 10f, 45f, 20f, 3f, hi)
        b.fillRoundRect(19f, 18f, 45f, 23f, 2f, 0xFF7D4B2A.toInt())
        b.fillRoundRect(30f, 34f, 34f, 45f, 2f, sec)
        b.fillCircle(26f, 34f, 6.0f, 0xFF86EFAC.toInt())
        b.fillCircle(38f, 34f, 6.0f, 0xFF16A34A.toInt())
    }

    private fun paintBiomeSeed(b: SpriteBuf, base: Int, sec: Int, sh: Int, hi: Int, spec: Int) {
        val xs = floatArrayOf(32f, 50f, 45f, 32f, 19f, 14f)
        val ys = floatArrayOf(15f, 31f, 52f, 57f, 52f, 31f)
        b.fillPoly(xs, ys, sh)
        b.fillPoly(floatArrayOf(32f, 44f, 32f, 20f), floatArrayOf(20f, 33f, 49f, 33f), hi)
        b.fillCircle(28f, 28f, 3.6f, spec)
        b.line(32f, 17f, 32f, 8f, 2.2f, sec)
        b.fillCircle(38f, 11f, 5.2f, base)
    }

    private fun paintDustPile(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        b.fillPoly(floatArrayOf(12f, 32f, 52f, 46f, 18f), floatArrayOf(47f, 24f, 47f, 52f, 52f), sec)
        b.fillPoly(floatArrayOf(17f, 32f, 47f), floatArrayOf(46f, 27f, 46f), base)
        b.fillCircle(28f, 38f, 5.2f, hi)
        b.fillCircle(35f, 30f, 3.0f, spec)
        b.fillCircle(20f, 26f, 2.6f, hi)
        b.fillCircle(44f, 28f, 2.4f, spec)
    }

    private fun paintDragonScale(b: SpriteBuf, base: Int, sec: Int, hi: Int, spec: Int) {
        val xs = floatArrayOf(32f, 50f, 45f, 32f, 19f, 14f)
        val ys = floatArrayOf(10f, 24f, 47f, 55f, 47f, 24f)
        b.fillPoly(xs, ys, sec)
        b.fillPoly(floatArrayOf(32f, 44f, 32f, 20f), floatArrayOf(14f, 26f, 48f, 26f), base)
        b.line(32f, 13f, 32f, 50f, 2.2f, hi)
        b.fillCircle(26f, 23f, 3.6f, spec)
    }
}
