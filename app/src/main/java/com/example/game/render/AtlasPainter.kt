package com.example.game.render

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure-Kotlin high-resolution (64x64 per tile) cel-shaded painting engine.
 * Synthesizes crisp flat tonal bands, anti-aliased silhouettes, rounded masonry,
 * flowing wood grain, botanical leaf clusters, faceted ore crystals, and subtle
 * painted bevels directly into an IntArray so it runs identically on Android and JVM tests.
 */
internal object AtlasPainter {
    const val T = ProceduralAtlasGenerator.TILE_SIZE // 64
    const val LAST = T - 1

    fun argb(a: Int, r: Int, g: Int, b: Int): Int =
        ((a.coerceIn(0, 255)) shl 24) or
            ((r.coerceIn(0, 255)) shl 16) or
            ((g.coerceIn(0, 255)) shl 8) or
            b.coerceIn(0, 255)

    fun lerpColor(c0: Int, c1: Int, tRaw: Float): Int {
        val t = tRaw.coerceIn(0f, 1f)
        val a0 = (c0 ushr 24) and 0xFF
        val r0 = (c0 ushr 16) and 0xFF
        val g0 = (c0 ushr 8) and 0xFF
        val b0 = c0 and 0xFF
        val a1 = (c1 ushr 24) and 0xFF
        val r1 = (c1 ushr 16) and 0xFF
        val g1 = (c1 ushr 8) and 0xFF
        val b1 = c1 and 0xFF
        return argb(
            (a0 + (a1 - a0) * t).toInt(),
            (r0 + (r1 - r0) * t).toInt(),
            (g0 + (g1 - g0) * t).toInt(),
            (b0 + (b1 - b0) * t).toInt(),
        )
    }

    /** Shifts a color toward a warm golden sun highlight. */
    fun warmHighlight(col: Int, amount: Float = 0.24f): Int =
        lerpColor(col, argb((col ushr 24) and 0xFF, 255, 244, 210), amount)

    /** Shifts a color toward a cool slate-blue shadow tone. */
    fun coolShadow(col: Int, amount: Float = 0.28f): Int =
        lerpColor(col, argb((col ushr 24) and 0xFF, 38, 48, 78), amount)

    fun scaleRgb(col: Int, factor: Float): Int {
        val a = (col ushr 24) and 0xFF
        val r = (((col ushr 16) and 0xFF) * factor).toInt()
        val g = (((col ushr 8) and 0xFF) * factor).toInt()
        val b = ((col and 0xFF) * factor).toInt()
        return argb(a, r, g, b)
    }

    fun blendOver(dst: Int, src: Int, alphaMult: Float = 1f): Int {
        val sa = (((src ushr 24) and 0xFF) / 255f) * alphaMult.coerceIn(0f, 1f)
        if (sa <= 0.002f) return dst
        if (sa >= 0.998f) return (src and 0x00FFFFFF) or 0xFF000000.toInt()
        val da = ((dst ushr 24) and 0xFF) / 255f
        val outA = sa + da * (1f - sa)
        if (outA <= 0.002f) return 0
        val sr = (src ushr 16) and 0xFF
        val sg = (src ushr 8) and 0xFF
        val sb = src and 0xFF
        val dr = (dst ushr 16) and 0xFF
        val dg = (dst ushr 8) and 0xFF
        val db = dst and 0xFF
        val inv = 1f - sa
        val or = ((sr * sa + dr * da * inv) / outA).toInt()
        val og = ((sg * sa + dg * da * inv) / outA).toInt()
        val ob = ((sb * sa + db * da * inv) / outA).toInt()
        return argb((outA * 255f).toInt(), or, og, ob)
    }

    fun smoothstep(e0: Float, e1: Float, x: Float): Float {
        val t = ((x - e0) / (e1 - e0).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Tileable smooth 2D value noise on [0..1] for painterly cel-shaded tonal bands. */
    fun tileNoise(u: Float, v: Float, period: Int, seed: Int): Float {
        val x = u * period
        val y = v * period
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val fx = x - x0
        val fy = y - y0
        val sx = fx * fx * (3f - 2f * fx)
        val sy = fy * fy * (3f - 2f * fy)
        fun h(ix: Int, iy: Int): Float {
            val wx = ((ix % period) + period) % period
            val wy = ((iy % period) + period) % period
            var n = wx * 374761393 + wy * 668265263 + seed * 1442695041
            n = (n xor (n ushr 13)) * 1274126177
            return ((n xor (n ushr 16)) ushr 8).toFloat() / 16777216f
        }
        val n00 = h(x0, y0)
        val n10 = h(x0 + 1, y0)
        val n01 = h(x0, y0 + 1)
        val n11 = h(x0 + 1, y0 + 1)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sy
    }

    fun fbmTile(u: Float, v: Float, basePeriod: Int, seed: Int): Float {
        val a = tileNoise(u, v, basePeriod, seed) * 0.62f
        val b = tileNoise(u, v, basePeriod * 2, seed + 31) * 0.28f
        val c = tileNoise(u, v, basePeriod * 4, seed + 97) * 0.10f
        return a + b + c
    }

    fun sdRoundBox(px: Float, py: Float, x0: Float, y0: Float, x1: Float, y1: Float, r: Float): Float {
        val cx = (x0 + x1) * 0.5f
        val cy = (y0 + y1) * 0.5f
        val hx = (x1 - x0) * 0.5f - r
        val hy = (y1 - y0) * 0.5f - r
        val dx = abs(px - cx) - hx
        val dy = abs(py - cy) - hy
        val out = sqrt(max(dx, 0f) * max(dx, 0f) + max(dy, 0f) * max(dy, 0f))
        val ins = min(max(dx, dy), 0f)
        return out + ins - r
    }

    fun sdSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val pax = px - ax
        val pay = py - ay
        val bax = bx - ax
        val bay = by - ay
        val denom = (bax * bax + bay * bay).coerceAtLeast(1e-6f)
        val h = ((pax * bax + pay * bay) / denom).coerceIn(0f, 1f)
        val dx = pax - bax * h
        val dy = pay - bay * h
        return sqrt(dx * dx + dy * dy)
    }

    fun pointInPoly(px: Float, py: Float, xs: FloatArray, ys: FloatArray): Boolean {
        var inside = false
        var j = xs.size - 1
        for (i in xs.indices) {
            val yi = ys[i]
            val yj = ys[j]
            if ((yi > py) != (yj > py) &&
                px < (xs[j] - xs[i]) * (py - yi) / (yj - yi + 1e-6f) + xs[i]
            ) {
                inside = !inside
            }
            j = i
        }
        return inside
    }

    fun polyDist(px: Float, py: Float, xs: FloatArray, ys: FloatArray): Float {
        var best = Float.MAX_VALUE
        var j = xs.size - 1
        for (i in xs.indices) {
            val d = sdSegment(px, py, xs[j], ys[j], xs[i], ys[i])
            if (d < best) best = d
            j = i
        }
        return if (pointInPoly(px, py, xs, ys)) -best else best
    }

    // --- High-res 64x64 Canvas extension painters ---

    fun AtlasCanvas.fillCelBands(tileId: Int, shadow: Int, mid: Int, hi: Int, seed: Int, period: Int = 4, alpha: Float = 1f) {
        val aByte = (alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24
        for (y in 0 until T) {
            val v = y / T.toFloat()
            for (x in 0 until T) {
                val u = x / T.toFloat()
                val n = fbmTile(u + sin(v * 6.283f) * 0.04f, v, period, seed)
                val base = when {
                    n < 0.34f -> shadow
                    n < 0.68f -> mid
                    else -> hi
                }
                setPx64(tileId, x, y, (base and 0x00FFFFFF) or aByte)
            }
        }
    }

    fun AtlasCanvas.paintRect64(tileId: Int, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, color: Int, aa: Float = 1.0f) {
        val ix0 = floor(x0 - aa - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(x1 + aa + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(y0 - aa - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(y1 + aa + 1f).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val d = sdRoundBox(x + 0.5f, y + 0.5f, x0, y0, x1, y1, radius)
            if (d < aa) {
                val cov = (1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)).coerceIn(0f, 1f)
                blendPx64(tileId, x, y, color, cov)
            }
        }
    }

    fun AtlasCanvas.paintCircle64(tileId: Int, cx: Float, cy: Float, r: Float, color: Int, aa: Float = 1.0f) {
        val ix0 = floor(cx - r - aa - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(cx + r + aa + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(cy - r - aa - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(cy + r + aa + 1f).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val dx = (x + 0.5f) - cx
            val dy = (y + 0.5f) - cy
            val d = sqrt(dx * dx + dy * dy) - r
            if (d < aa) {
                val cov = 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)
                blendPx64(tileId, x, y, color, cov)
            }
        }
    }

    fun AtlasCanvas.paintLine64(tileId: Int, ax: Float, ay: Float, bx: Float, by: Float, halfW: Float, color: Int, aa: Float = 1.0f) {
        val pad = halfW + aa + 1f
        val ix0 = floor(min(ax, bx) - pad).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(max(ax, bx) + pad).toInt().coerceIn(0, LAST)
        val iy0 = floor(min(ay, by) - pad).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(max(ay, by) + pad).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val d = sdSegment(x + 0.5f, y + 0.5f, ax, ay, bx, by) - halfW
            if (d < aa) {
                val cov = 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)
                blendPx64(tileId, x, y, color, cov)
            }
        }
    }

    fun AtlasCanvas.paintPoly64(tileId: Int, xs: FloatArray, ys: FloatArray, color: Int, aa: Float = 1.0f) {
        var minX = T.toFloat(); var maxX = 0f; var minY = T.toFloat(); var maxY = 0f
        for (i in xs.indices) {
            if (xs[i] < minX) minX = xs[i]
            if (xs[i] > maxX) maxX = xs[i]
            if (ys[i] < minY) minY = ys[i]
            if (ys[i] > maxY) maxY = ys[i]
        }
        val ix0 = floor(minX - aa - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(maxX + aa + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(minY - aa - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(maxY + aa + 1f).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val d = polyDist(x + 0.5f, y + 0.5f, xs, ys)
            if (d < aa) {
                val cov = 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)
                blendPx64(tileId, x, y, color, cov)
            }
        }
    }

    /** Symmetric relief bevel frame: raised edge sloping cleanly down toward face interior. */
    fun AtlasCanvas.paintHeightBevel64(tileId: Int, thickness: Int = 3, edgeH: Float = 0.36f, innerH: Float = 0.56f) {
        if (heights == null) return
        val t = thickness.coerceAtLeast(1)
        for (i in 0 until t) {
            val f = i.toFloat() / t.toFloat()
            val h = edgeH + (innerH - edgeH) * f
            for (p in i until (T - i)) {
                blendHeight64(tileId, p, i, h, 0.85f)
                blendHeight64(tileId, i, p, h, 0.85f)
                blendHeight64(tileId, p, LAST - i, h, 0.85f)
                blendHeight64(tileId, LAST - i, p, h, 0.85f)
            }
        }
    }

    fun AtlasCanvas.fillHeightBands(tileId: Int, seed: Int, period: Int = 4, base: Float = 0.5f, amp: Float = 0.14f) {
        if (heights == null) return
        for (y in 0 until T) {
            val v = y / T.toFloat()
            for (x in 0 until T) {
                val u = x / T.toFloat()
                val n = fbmTile(u, v, period, seed)
                setHeight64(tileId, x, y, base + (n - 0.5f) * 2f * amp)
            }
        }
    }

    fun AtlasCanvas.paintHeightRect64(tileId: Int, x0: Float, y0: Float, x1: Float, y1: Float, radius: Float, h: Float, aa: Float = 1.2f) {
        if (heights == null) return
        val ix0 = floor(x0 - aa - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(x1 + aa + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(y0 - aa - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(y1 + aa + 1f).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val d = sdRoundBox(x + 0.5f, y + 0.5f, x0, y0, x1, y1, radius)
            if (d < aa) {
                val cov = (1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)).coerceIn(0f, 1f)
                blendHeight64(tileId, x, y, h, cov)
            }
        }
    }

    fun AtlasCanvas.paintHeightCircle64(tileId: Int, cx: Float, cy: Float, r: Float, h: Float, aa: Float = 1.2f) {
        if (heights == null) return
        val ix0 = floor(cx - r - aa - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(cx + r + aa + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(cy - r - aa - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(cy + r + aa + 1f).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val dx = (x + 0.5f) - cx
            val dy = (y + 0.5f) - cy
            val d = sqrt(dx * dx + dy * dy) - r
            if (d < aa) {
                val cov = 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)
                blendHeight64(tileId, x, y, h, cov)
            }
        }
    }

    /** Smooth hemispherical bump or recess (wool puffs, pebbles, rivets, moss domes, warts, scales). */
    fun AtlasCanvas.paintHeightDome64(tileId: Int, cx: Float, cy: Float, r: Float, baseH: Float, peakH: Float, blend: Float = 1f) {
        if (heights == null) return
        val ix0 = floor(cx - r - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(cx + r + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(cy - r - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(cy + r + 1f).toInt().coerceIn(0, LAST)
        val rr = (r * r).coerceAtLeast(1e-4f)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val dx = (x + 0.5f) - cx
            val dy = (y + 0.5f) - cy
            val d2 = dx * dx + dy * dy
            if (d2 < rr) {
                val dome = sqrt(1f - d2 / rr)
                val target = baseH + (peakH - baseH) * dome
                blendHeight64(tileId, x, y, target, blend * (0.35f + 0.65f * dome))
            }
        }
    }

    fun AtlasCanvas.paintHeightLine64(tileId: Int, ax: Float, ay: Float, bx: Float, by: Float, halfW: Float, h: Float, aa: Float = 1.2f) {
        if (heights == null) return
        val pad = halfW + aa + 1f
        val ix0 = floor(min(ax, bx) - pad).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(max(ax, bx) + pad).toInt().coerceIn(0, LAST)
        val iy0 = floor(min(ay, by) - pad).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(max(ay, by) + pad).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val d = sdSegment(x + 0.5f, y + 0.5f, ax, ay, bx, by) - halfW
            if (d < aa) {
                val cov = 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)
                blendHeight64(tileId, x, y, h, cov)
            }
        }
    }

    fun AtlasCanvas.paintHeightPoly64(tileId: Int, xs: FloatArray, ys: FloatArray, h: Float, aa: Float = 1.2f) {
        if (heights == null) return
        var minX = T.toFloat(); var maxX = 0f; var minY = T.toFloat(); var maxY = 0f
        for (i in xs.indices) {
            if (xs[i] < minX) minX = xs[i]
            if (xs[i] > maxX) maxX = xs[i]
            if (ys[i] < minY) minY = ys[i]
            if (ys[i] > maxY) maxY = ys[i]
        }
        val ix0 = floor(minX - aa - 1f).toInt().coerceIn(0, LAST)
        val ix1 = kotlin.math.ceil(maxX + aa + 1f).toInt().coerceIn(0, LAST)
        val iy0 = floor(minY - aa - 1f).toInt().coerceIn(0, LAST)
        val iy1 = kotlin.math.ceil(maxY + aa + 1f).toInt().coerceIn(0, LAST)
        for (y in iy0..iy1) for (x in ix0..ix1) {
            val d = polyDist(x + 0.5f, y + 0.5f, xs, ys)
            if (d < aa) {
                val cov = 1f - smoothstep(-aa * 0.5f, aa * 0.5f, d)
                blendHeight64(tileId, x, y, h, cov)
            }
        }
    }

    /** Subtle cel-shaded painted inner frame bevel: warm lit top/left, cool shaded bottom/right. */
    fun AtlasCanvas.paintBevel64(tileId: Int, lightCol: Int, shadowCol: Int, thickness: Int = 3) {
        for (i in 0 until thickness) {
            val a = 1f - (i.toFloat() / thickness.toFloat()) * 0.35f
            for (p in i until (T - i)) {
                blendPx64(tileId, p, i, lightCol, a)
                blendPx64(tileId, i, p, lightCol, a * 0.85f)
                blendPx64(tileId, p, LAST - i, shadowCol, a)
                blendPx64(tileId, LAST - i, p, shadowCol, a * 0.85f)
            }
        }
        paintHeightBevel64(tileId, thickness, edgeH = 0.38f, innerH = 0.56f)
    }

    fun AtlasCanvas.paintGrassTop64(tileId: Int, shadow: Int, base: Int, hi: Int, seed: Int) {
        fillCelBands(tileId, shadow, base, hi, seed, period = 4)
        fillHeightBands(tileId, seed, period = 4, base = 0.46f, amp = 0.14f)
        val r = Random(seed + 17)
        for (i in 0 until 26) {
            val bx = r.nextFloat() * 58f + 3f
            val by = r.nextFloat() * 58f + 3f
            val col = if (i % 3 == 0) warmHighlight(hi, 0.22f) else if (i % 3 == 1) shadow else hi
            val sway = (r.nextFloat() - 0.5f) * 5f
            paintLine64(tileId, bx, by + 3f, bx + sway, by - 4f, 1.15f, col)
            paintLine64(tileId, bx + 2.5f, by + 3f, bx + 4.5f + sway * 0.5f, by - 2.5f, 0.9f, base)
            paintHeightLine64(tileId, bx, by + 3f, bx + sway, by - 4f, 1.3f, if (i % 3 == 1) 0.38f else 0.78f)
            paintHeightLine64(tileId, bx + 2.5f, by + 3f, bx + 4.5f + sway * 0.5f, by - 2.5f, 1.0f, 0.68f)
        }
    }

    fun AtlasCanvas.paintGrassSide64(tileId: Int, soilBase: Int, turfBase: Int, seed: Int) {
        val soilDark = coolShadow(soilBase, 0.24f)
        val soilHi = warmHighlight(soilBase, 0.14f)
        val turfDark = coolShadow(turfBase, 0.22f)
        val turfHi = warmHighlight(turfBase, 0.20f)
        fillCelBands(tileId, soilDark, soilBase, soilHi, seed, period = 4)
        fillHeightBands(tileId, seed, period = 4, base = 0.42f, amp = 0.12f)
        val r = Random(seed + 31)
        // Painted soil pebbles
        for (i in 0 until 10) {
            val px = r.nextFloat() * 56f + 4f
            val py = r.nextFloat() * 34f + 25f
            val pr = 2.0f + r.nextFloat() * 2.2f
            paintCircle64(tileId, px, py, pr, if (i % 2 == 0) soilDark else soilHi)
            paintHeightDome64(tileId, px, py, pr + 0.4f, 0.40f, if (i % 2 == 0) 0.28f else 0.66f)
        }
        // Scalloped overhang with cast shadow under turf lip
        for (x in 0 until T) {
            val u = x / T.toFloat()
            val wave = sin(u * 2f * PI.toFloat() * 3f + seed) * 3.5f +
                sin(u * 2f * PI.toFloat() * 5f + seed * 0.7f) * 2.0f
            val edgeY = (17f + wave).coerceIn(11f, 26f)
            for (y in 0 until T) {
                val fy = y + 0.5f
                if (fy <= edgeY + 3.5f) {
                    val col = when {
                        fy <= edgeY - 5.5f -> turfHi
                        fy <= edgeY - 1.2f -> turfBase
                        fy <= edgeY + 0.8f -> turfDark
                        else -> soilDark
                    }
                    val a = if (fy > edgeY + 1.0f) 0.55f else 1.0f
                    blendPx64(tileId, x, y, col, a)
                    val h = when {
                        fy <= edgeY - 1.2f -> 0.82f
                        fy <= edgeY + 0.8f -> 0.62f
                        else -> 0.24f
                    }
                    blendHeight64(tileId, x, y, h, if (fy > edgeY + 1.0f) 0.75f else 1.0f)
                }
            }
        }
        paintBevel64(tileId, warmHighlight(turfHi, 0.18f), coolShadow(soilDark, 0.15f), 2)
    }

    fun AtlasCanvas.paintMasonry64(
        tileId: Int,
        brickBase: Int,
        mortar: Int,
        seed: Int,
        rows: Int = 4,
        cols: Int = 2,
        gap: Float = 2.6f,
        radius: Float = 2.8f,
    ) {
        val r = Random(seed)
        val light = warmHighlight(brickBase, 0.18f)
        val dark = coolShadow(brickBase, 0.22f)
        // Base mortar fill
        fillCelBands(tileId, coolShadow(mortar, 0.14f), mortar, warmHighlight(mortar, 0.08f), seed + 5, period = 6)
        fillHeightBands(tileId, seed + 5, period = 6, base = 0.18f, amp = 0.05f)
        val rowH = T.toFloat() / rows
        val colW = T.toFloat() / cols
        for (row in 0 until rows) {
            val stagger = if (row % 2 == 0) 0f else colW * 0.5f
            for (col in -1..cols) {
                val x0 = col * colW + stagger + gap * 0.5f
                val y0 = row * rowH + gap * 0.5f
                val x1 = x0 + colW - gap
                val y1 = y0 + rowH - gap
                val rChoice = r.nextInt(3)
                val tone = when (rChoice) {
                    0 -> light
                    1 -> brickBase
                    else -> lerpColor(brickBase, dark, 0.55f)
                }
                val toneDark = coolShadow(tone, 0.22f)
                val toneHi = warmHighlight(tone, 0.22f)
                // Bottom-right cel shadow rim
                paintRect64(tileId, x0, y0, x1, y1, radius, toneDark)
                // Main flat painted face shifted slightly up-left for clean cel bevel
                paintRect64(tileId, x0, y0, x1 - 1.5f, y1 - 2.0f, radius * 0.9f, tone)
                // Warm sunlit upper-left bevel stroke
                paintLine64(tileId, x0 + radius, y0 + 1.8f, x1 - radius - 1.5f, y0 + 1.8f, 1.0f, toneHi)
                // Rounded raised brick relief sitting above recessed mortar
                val bh = when (rChoice) {
                    0 -> 0.88f
                    1 -> 0.80f
                    else -> 0.72f
                }
                paintHeightRect64(tileId, x0, y0, x1, y1, radius, 0.56f, aa = 1.6f)
                paintHeightRect64(tileId, x0 + 1.2f, y0 + 1.2f, x1 - 1.2f, y1 - 1.2f, (radius * 0.8f).coerceAtLeast(1f), bh, aa = 1.8f)
            }
        }
    }

    fun AtlasCanvas.paintPlanks64(tileId: Int, midCol: Int, seamCol: Int, seed: Int) {
        val hiCol = warmHighlight(midCol, 0.18f)
        val loCol = coolShadow(midCol, 0.18f)
        val r = Random(seed)
        val rows = 4
        val rowH = T / rows
        for (row in 0 until rows) {
            val y0 = row * rowH
            val y1 = y0 + rowH
            val jointX = ((row * 27 + 16) % T)
            val boardBase = if (row % 2 == 0) midCol else lerpColor(midCol, loCol, 0.35f)
            val boardHi = warmHighlight(boardBase, 0.16f)
            val boardDark = coolShadow(boardBase, 0.20f)
            val boardH = if (row % 2 == 0) 0.78f else 0.70f
            for (y in y0 until y1) {
                val ly = y - y0
                for (x in 0 until T) {
                    val u = x / T.toFloat()
                    val v = y / T.toFloat()
                    val wave = sin((u * 2f + row * 0.7f) * PI.toFloat()) * 1.4f +
                        tileNoise(u, v, 4, seed + row) * 2.2f
                    val grain = ((ly + wave).toInt() % 5 == 0)
                    val col = when {
                        ly == 0 -> boardHi
                        ly == rowH - 1 -> seamCol
                        ly == rowH - 2 -> boardDark
                        abs(x - jointX) <= 0 -> seamCol
                        x == (jointX + 1) % T -> boardHi
                        grain -> lerpColor(boardBase, boardDark, 0.42f)
                        ly in 2..5 -> lerpColor(boardBase, boardHi, 0.25f)
                        else -> boardBase
                    }
                    setPx64(tileId, x, y, col)
                    val h = when {
                        ly == 0 || ly == rowH - 1 -> 0.22f
                        ly == 1 || ly == rowH - 2 -> 0.56f
                        abs(x - jointX) == 0 -> 0.20f
                        abs(x - jointX) == 1 -> 0.54f
                        grain -> boardH - 0.09f
                        else -> boardH
                    }
                    setHeight64(tileId, x, y, h)
                }
            }
            // Tiny crisp nail rivets beside each board joint
            val nx = ((jointX + 5) % T).toFloat()
            paintCircle64(tileId, nx, y0 + 4.5f, 1.3f, seamCol)
            paintCircle64(tileId, nx, y1 - 5.5f, 1.3f, seamCol)
            paintHeightDome64(tileId, nx, y0 + 4.5f, 1.8f, boardH, 0.34f)
            paintHeightDome64(tileId, nx, y1 - 5.5f, 1.8f, boardH, 0.34f)
            // Subtle knot accent on occasional plank
            if (r.nextFloat() < 0.55f) {
                val kx = ((jointX + 22 + r.nextInt(18)) % (T - 10) + 5).toFloat()
                val ky = y0 + rowH * 0.5f
                paintCircle64(tileId, kx, ky, 2.8f, boardDark)
                paintCircle64(tileId, kx - 0.5f, ky - 0.5f, 1.4f, lerpColor(hiCol, seamCol, 0.5f))
                paintHeightDome64(tileId, kx, ky, 3.2f, boardH, 0.44f)
            }
        }
    }

    fun AtlasCanvas.paintLogTop64(tileId: Int, barkOuter: Int, ringLight: Int, ringDark: Int, seed: Int) {
        val barkHi = warmHighlight(barkOuter, 0.14f)
        for (y in 0 until T) for (x in 0 until T) {
            val dx = (x + 0.5f) - T * 0.5f
            val dy = (y + 0.5f) - T * 0.5f
            val wobble = (tileNoise(x / 64f, y / 64f, 4, seed) - 0.5f) * 3.0f
            val dist = max(abs(dx), abs(dy)) + wobble * 0.4f
            val rDist = sqrt(dx * dx + dy * dy) + wobble
            val col = when {
                dist >= 27.5f -> barkOuter
                dist >= 25.0f -> barkHi
                rDist < 5.5f -> coolShadow(ringDark, 0.18f)
                ((rDist / 4.8f).toInt() % 2 == 0) -> ringLight
                else -> ringDark
            }
            setPx64(tileId, x, y, col)
            val h = when {
                dist >= 27.5f -> 0.78f
                dist >= 25.0f -> 0.34f
                rDist < 5.5f -> 0.44f
                ((rDist / 4.8f).toInt() % 2 == 0) -> 0.64f
                else -> 0.48f
            }
            setHeight64(tileId, x, y, h)
        }
        // Subtle radial wood split lines
        val r = Random(seed + 11)
        for (i in 0 until 3) {
            val a = r.nextFloat() * 6.28f
            val ax = 32f + cos(a) * 6f
            val ay = 32f + sin(a) * 6f
            val bx = 32f + cos(a) * 23f
            val by = 32f + sin(a) * 23f
            paintLine64(tileId, ax, ay, bx, by, 0.8f, coolShadow(ringDark, 0.25f))
            paintHeightLine64(tileId, ax, ay, bx, by, 1.0f, 0.22f)
        }
        paintBevel64(tileId, barkHi, coolShadow(barkOuter, 0.25f), 2)
    }

    fun AtlasCanvas.paintLogSide64(tileId: Int, barkDark: Int, barkMid: Int, horizontalStripes: Boolean = false, seed: Int) {
        val barkHi = warmHighlight(barkMid, 0.18f)
        fillCelBands(tileId, barkDark, barkMid, barkHi, seed, period = 4)
        fillHeightBands(tileId, seed, period = 4, base = 0.56f, amp = 0.12f)
        val r = Random(seed + 23)
        if (horizontalStripes) {
            // Birch-style horizontal lenticel bars (subtle sunken bark notches)
            for (i in 0 until 10) {
                val y = r.nextFloat() * 56f + 4f
                val x0 = r.nextFloat() * 42f
                val len = 10f + r.nextFloat() * 14f
                val h = 1.6f + r.nextFloat() * 2.4f
                paintRect64(tileId, x0, y, x0 + len, y + h, h * 0.4f, barkDark)
                paintLine64(tileId, x0 + 1f, y - 0.8f, x0 + len - 1f, y - 0.8f, 0.6f, barkHi)
                paintHeightRect64(tileId, x0, y, x0 + len, y + h, h * 0.4f, 0.28f)
            }
        } else {
            // Sweeping vertical cel-shaded bark ridges
            val cols = 6
            for (c in 0 until cols) {
                val bx = (c + 0.5f) * (T.toFloat() / cols) + (r.nextFloat() - 0.5f) * 3f
                val w = 2.1f + r.nextFloat() * 1.4f
                var py = 0f
                var cx = bx
                while (py < T) {
                    val step = 12f + r.nextFloat() * 8f
                    val nx = bx + (r.nextFloat() - 0.5f) * 2.6f
                    paintLine64(tileId, cx - 1.3f, py, nx - 1.3f, py + step, w * 0.6f, barkHi)
                    paintLine64(tileId, cx, py, nx, py + step, w * 0.72f, barkDark)
                    paintHeightLine64(tileId, cx - 1.3f, py, nx - 1.3f, py + step, w * 0.7f, 0.86f)
                    paintHeightLine64(tileId, cx + 0.4f, py, nx + 0.4f, py + step, w * 0.7f, 0.22f)
                    cx = nx
                    py += step
                }
            }
        }
        paintBevel64(tileId, barkHi, coolShadow(barkDark, 0.16f), 2)
    }

    fun AtlasCanvas.paintLeaves64(tileId: Int, dark: Int, mid: Int, light: Int, seed: Int) {
        val hi = warmHighlight(light, 0.22f)
        fillCelBands(tileId, dark, mid, light, seed, period = 6)
        fillHeightBands(tileId, seed, period = 6, base = 0.34f, amp = 0.10f)
        val r = Random(seed + 41)
        for (i in 0 until 26) {
            val cx = r.nextFloat() * 58f + 3f
            val cy = r.nextFloat() * 58f + 3f
            val rad = 5.5f + r.nextFloat() * 4.5f
            paintCircle64(tileId, cx + 1.2f, cy + 1.6f, rad, dark)
            val tone = when (i % 3) {
                0 -> mid
                1 -> light
                else -> hi
            }
            paintCircle64(tileId, cx, cy, rad * 0.88f, tone)
            paintCircle64(tileId, cx - rad * 0.25f, cy - rad * 0.28f, rad * 0.34f, warmHighlight(tone, 0.25f))
            paintHeightDome64(tileId, cx, cy, rad, 0.30f, 0.86f)
        }
    }

    fun AtlasCanvas.paintOre64(
        tileId: Int,
        stoneBase: Int,
        oreDark: Int,
        oreMid: Int,
        oreSpec: Int,
        seed: Int,
    ) {
        val stoneDark = coolShadow(stoneBase, 0.22f)
        val stoneHi = warmHighlight(stoneBase, 0.14f)
        fillCelBands(tileId, stoneDark, stoneBase, stoneHi, seed, period = 4)
        fillHeightBands(tileId, seed, period = 4, base = 0.48f, amp = 0.10f)
        paintBevel64(tileId, stoneHi, stoneDark, 2)
        val r = Random(seed + 77)
        val clusters = listOf(
            15f to 16f, 44f to 14f, 29f to 34f, 48f to 44f, 16f to 48f,
        )
        for ((cx, cy) in clusters) {
            val sz = 6.2f + r.nextFloat() * 2.8f
            val ang = r.nextFloat() * 1.4f
            val xs = FloatArray(5)
            val ys = FloatArray(5)
            for (k in 0 until 5) {
                val a = ang + k * (2f * PI.toFloat() / 5f)
                val rad = sz * (0.78f + r.nextFloat() * 0.32f)
                xs[k] = cx + cos(a) * rad
                ys[k] = cy + sin(a) * rad
            }
            // Dark recessed socket shadow
            paintCircle64(tileId, cx + 1.4f, cy + 1.8f, sz * 1.05f, stoneDark)
            paintHeightCircle64(tileId, cx, cy, sz * 1.08f, 0.22f)
            // Outer ore facet
            paintPoly64(tileId, xs, ys, oreDark)
            paintHeightPoly64(tileId, xs, ys, 0.72f)
            // Inner lit crystal plane shifted slightly up-left
            val ixs = FloatArray(5) { cx - 0.8f + (xs[it] - cx) * 0.72f }
            val iys = FloatArray(5) { cy - 0.9f + (ys[it] - cy) * 0.72f }
            paintPoly64(tileId, ixs, iys, oreMid)
            paintHeightPoly64(tileId, ixs, iys, 0.92f)
            // Crisp specular glint facet
            paintCircle64(tileId, cx - sz * 0.22f, cy - sz * 0.24f, sz * 0.28f, oreSpec)
            paintHeightDome64(tileId, cx - sz * 0.15f, cy - sz * 0.15f, sz * 0.42f, 0.82f, 1.0f)
        }
    }

    fun AtlasCanvas.paintMetalBlock64(tileId: Int, base: Int, hi: Int, lo: Int, seed: Int) {
        fillCelBands(tileId, lerpColor(base, lo, 0.28f), base, lerpColor(base, hi, 0.35f), seed, period = 4)
        clearHeightTile(tileId, 0.72f)
        // Diagonal cel sheen bands (kept subtle in height so metal reads sleek)
        paintLine64(tileId, 12f, 52f, 52f, 12f, 5.5f, warmHighlight(hi, 0.15f))
        paintLine64(tileId, 24f, 54f, 54f, 24f, 2.2f, hi)
        // Outer & inner chamfered frame
        paintBevel64(tileId, hi, lo, 5)
        paintHeightBevel64(tileId, 6, edgeH = 0.26f, innerH = 0.78f)
        paintRect64(tileId, 9f, 9f, 55f, 55f, 3f, lo)
        paintRect64(tileId, 11f, 11f, 53f, 53f, 2.5f, base)
        paintHeightRect64(tileId, 9f, 9f, 55f, 55f, 3f, 0.32f)
        paintHeightRect64(tileId, 11.5f, 11.5f, 52.5f, 52.5f, 2.5f, 0.76f)
        paintLine64(tileId, 15f, 49f, 49f, 15f, 3.8f, hi)
        paintLine64(tileId, 12f, 12f, 52f, 12f, 1.4f, warmHighlight(hi, 0.3f))
        // Corner rivets
        for ((rx, ry) in listOf(5.5f to 5.5f, 58.5f to 5.5f, 5.5f to 58.5f, 58.5f to 58.5f)) {
            paintCircle64(tileId, rx, ry, 2.1f, lo)
            paintCircle64(tileId, rx - 0.5f, ry - 0.5f, 1.1f, hi)
            paintHeightDome64(tileId, rx, ry, 2.6f, 0.52f, 0.98f)
        }
    }

    fun AtlasCanvas.paintFluid64(tileId: Int, deepCol: Int, midCol: Int, crestCol: Int, specCol: Int, seed: Int, alpha: Float) {
        fillCelBands(tileId, deepCol, midCol, crestCol, seed, period = 3, alpha = alpha)
        fillHeightBands(tileId, seed, period = 3, base = 0.44f, amp = 0.14f)
        val r = Random(seed + 55)
        for (i in 0 until 5) {
            val baseY = (i + 0.5f) * (T / 5f)
            val phase = r.nextFloat() * 6.28f
            for (x in 0 until T) {
                val u = x / T.toFloat()
                val wy = baseY + sin(u * 2f * PI.toFloat() * 2f + phase) * 3.5f
                paintCircle64(tileId, x.toFloat(), wy, 1.5f, crestCol)
                paintHeightDome64(tileId, x.toFloat(), wy, 2.4f, 0.44f, 0.78f, blend = 0.65f)
                if ((x + i * 11) % 24 in 0..7) {
                    paintCircle64(tileId, x.toFloat(), wy - 1.2f, 1.0f, specCol)
                }
            }
        }
    }

    fun AtlasCanvas.paintGlass64(tileId: Int, fillCol: Int, rimCol: Int, glintCol: Int) {
        clearTile(tileId, fillCol)
        clearHeightTile(tileId, 0.50f)
        paintBevel64(tileId, glintCol, coolShadow(rimCol, 0.25f), 4)
        paintHeightBevel64(tileId, 4, edgeH = 0.78f, innerH = 0.50f)
        paintLine64(tileId, 14f, 44f, 44f, 14f, 3.0f, glintCol)
        paintLine64(tileId, 28f, 50f, 50f, 28f, 1.8f, glintCol)
        paintCircle64(tileId, 16f, 16f, 2.8f, glintCol)
    }

    fun AtlasCanvas.paintIce64(tileId: Int, deepCol: Int, midCol: Int, hiCol: Int, glintCol: Int, seed: Int, alpha: Float) {
        fillCelBands(tileId, deepCol, midCol, hiCol, seed, period = 3, alpha = alpha)
        fillHeightBands(tileId, seed, period = 3, base = 0.52f, amp = 0.10f)
        paintBevel64(tileId, glintCol, deepCol, 3)
        paintLine64(tileId, 8f, 48f, 46f, 10f, 3.8f, glintCol)
        paintLine64(tileId, 20f, 56f, 54f, 22f, 2.0f, hiCol)
        paintLine64(tileId, 12f, 22f, 22f, 12f, 1.8f, glintCol)
        paintHeightLine64(tileId, 8f, 48f, 46f, 10f, 2.2f, 0.68f)
        paintHeightLine64(tileId, 20f, 56f, 54f, 22f, 1.5f, 0.36f)
    }

    fun AtlasCanvas.paintStone64(tileId: Int, base: Int, seed: Int) {
        val dark = coolShadow(base, 0.22f)
        val hi = warmHighlight(base, 0.14f)
        fillCelBands(tileId, dark, base, hi, seed, period = 4)
        fillHeightBands(tileId, seed, period = 4, base = 0.52f, amp = 0.14f)
        // Soft sculpted cel fracture planes
        val r = Random(seed + 19)
        for (i in 0 until 5) {
            val sx = r.nextFloat() * 48f + 4f
            val sy = r.nextFloat() * 48f + 4f
            val dx = (r.nextFloat() - 0.5f) * 18f
            val dy = (r.nextFloat() - 0.5f) * 12f
            paintLine64(tileId, sx, sy, sx + dx, sy + dy, 0.9f, dark)
            paintLine64(tileId, sx, sy - 1.2f, sx + dx, sy + dy - 1.2f, 0.7f, hi)
            paintHeightLine64(tileId, sx, sy, sx + dx, sy + dy, 1.1f, 0.26f)
            paintHeightLine64(tileId, sx, sy - 1.4f, sx + dx, sy + dy - 1.4f, 0.9f, 0.68f)
        }
        paintBevel64(tileId, hi, dark, 2)
    }
}
