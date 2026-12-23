package com.example.game.render

import com.example.game.core.TileId
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.lerpColor
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintHeightDome64
import com.example.game.render.AtlasPainter.paintHeightLine64
import com.example.game.render.AtlasPainter.paintHeightPoly64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintPoly64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Paints 14 dedicated 64x64 cel-shaded material tiles (TileId 230..243) used across
 * sculpted 3D held items, tools, weapons, armor, dropped loot, and the first-person hand.
 * All tiles match the world's flat tonal bands, warm sunlit highlights, and cool slate shadows.
 */
internal object ProceduralAtlasItemMaterials {
    fun paint(c: AtlasCanvas) {
        paintBrushedMetal(
            c, TileId.MAT_FORGED_IRON,
            shadow = 0xFF626F82.toInt(), mid = 0xFF9AA7B8.toInt(), hi = 0xFFD9E3EE.toInt(),
            glint = 0xFFF4F8FC.toInt(), seed = 901,
        )
        paintBrushedMetal(
            c, TileId.MAT_BURNISHED_GOLD,
            shadow = 0xFFB06D14.toInt(), mid = 0xFFE8B028.toInt(), hi = 0xFFFFE066.toInt(),
            glint = 0xFFFFF8D1.toInt(), seed = 902,
        )
        paintFacetedCrystal(
            c, TileId.MAT_DIAMOND_CRYSTAL,
            deep = 0xFF0E7490.toInt(), mid = 0xFF22D3EE.toInt(), hi = 0xFFA5F3FC.toInt(),
            spec = 0xFFEFFBFF.toInt(), seed = 903,
        )
        paintBrushedCopper(c, TileId.MAT_BRUSHED_COPPER)
        paintFacetedCrystal(
            c, TileId.MAT_VOID_CRYSTAL,
            deep = 0xFF3B136B.toInt(), mid = 0xFF7E22CE.toInt(), hi = 0xFFC084FC.toInt(),
            spec = 0xFFF3E8FF.toInt(), seed = 905,
        )
        paintFacetedCrystal(
            c, TileId.MAT_EMERALD_SHEEN,
            deep = 0xFF065F46.toInt(), mid = 0xFF10B981.toInt(), hi = 0xFF6EE7B7.toInt(),
            spec = 0xFFECFDF5.toInt(), seed = 906,
        )
        paintLeatherWrap(c, TileId.MAT_LEATHER_WRAP)
        paintTurnedWood(c, TileId.MAT_TURNED_WOOD)
        paintSculptedStone(c, TileId.MAT_SCULPTED_STONE)
        paintWovenBurlap(c, TileId.MAT_WOVEN_BURLAP)
        paintCelSkin(c, TileId.MAT_CEL_SKIN)
        paintTunicCuff(c, TileId.MAT_TUNIC_CUFF)
        paintDragonSheen(c, TileId.MAT_DRAGON_SHEEN)
        paintCrimsonLacquer(c, TileId.MAT_CRIMSON_LACQUER)
        paintWornSteel(c, TileId.MAT_WORN_STEEL)
        paintOliveDrab(c, TileId.MAT_OLIVE_DRAB)
        paintBrass(c, TileId.MAT_BRASS)
    }

    private fun paintWornSteel(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF282F38.toInt()
        val mid = 0xFF4B5563.toInt()
        val edge = 0xFF8C97A6.toInt()
        val spec = 0xFFD5DEE8.toInt()
        c.fillCelBands(tid, dark, mid, lerpColor(mid, edge, 0.28f), 921, period = 5)
        c.fillHeightBands(tid, 921, period = 5, base = 0.54f, amp = 0.05f)
        val r = Random(922)
        // Gunmetal oil streaks & micro-scratches
        for (i in 0 until 14) {
            val y = i * 4.6f + r.nextFloat() * 1.8f
            val col = if (i % 4 == 0) edge else if (i % 2 == 0) dark else lerpColor(mid, dark, 0.35f)
            c.paintLine64(tid, 0f, y, 63f, y - 4f, if (i % 4 == 0) 1.0f else 0.7f, col)
            c.paintHeightLine64(tid, 0f, y, 63f, y - 4f, 0.8f, if (i % 4 == 0) 0.44f else 0.52f)
        }
        // Cel specular slash & corner holster wear
        c.paintLine64(tid, 5f, 48f, 48f, 5f, 4.2f, lerpColor(mid, edge, 0.65f))
        c.paintLine64(tid, 12f, 50f, 50f, 12f, 1.5f, spec)
        c.paintBevel64(tid, edge, coolShadow(dark, 0.30f), 3)
        // Exposed rubbed steel corner flecks
        c.paintCircle64(tid, 5f, 6f, 2.6f, spec)
        c.paintCircle64(tid, 58f, 57f, 2.4f, edge)
    }

    private fun paintOliveDrab(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF394226.toInt()
        val mid = 0xFF5A683B.toInt()
        val hi = 0xFF7D8C54.toInt()
        val scuff = 0xFF9AA378.toInt()
        c.fillCelBands(tid, dark, mid, hi, 923, period = 6)
        c.fillHeightBands(tid, 923, period = 6, base = 0.52f, amp = 0.04f)
        val r = Random(924)
        // Matte painted canvas/enamel grain flecks
        for (i in 0 until 26) {
            val px = r.nextFloat() * 62f
            val py = r.nextFloat() * 62f
            val sz = 1.6f + r.nextFloat() * 2.8f
            val col = if (i % 3 == 0) hi else if (i % 3 == 1) dark else lerpColor(mid, dark, 0.25f)
            c.paintRect64(tid, px, py, (px + sz).coerceAtMost(63f), (py + 1.6f).coerceAtMost(63f), 0.5f, col)
        }
        // Subtle painted tactical stripe & rivets
        c.paintLine64(tid, 0f, 52f, 63f, 52f, 3.0f, dark)
        c.paintLine64(tid, 0f, 49f, 63f, 49f, 1.5f, hi)
        c.paintHeightLine64(tid, 0f, 52f, 63f, 52f, 2.4f, 0.34f)
        for (rx in floatArrayOf(8f, 56f)) {
            c.paintCircle64(tid, rx, 9f, 2.3f, dark)
            c.paintCircle64(tid, rx - 0.5f, 8.5f, 1.5f, scuff)
            c.paintHeightDome64(tid, rx, 9f, 2.4f, 0.52f, 0.80f)
        }
        c.paintLine64(tid, 8f, 36f, 38f, 6f, 3.2f, lerpColor(hi, scuff, 0.35f))
        c.paintBevel64(tid, scuff, coolShadow(dark, 0.24f), 2)
    }

    private fun paintBrass(c: AtlasCanvas, tid: Int) {
        val shadow = 0xFF7B5C21.toInt()
        val mid = 0xFFC89E44.toInt()
        val hi = 0xFFE8C872.toInt()
        val glint = 0xFFFFF1BA.toInt()
        val patina = 0xFF4D7B68.toInt()
        c.fillCelBands(tid, shadow, mid, hi, 925, period = 4)
        c.fillHeightBands(tid, 925, period = 4, base = 0.56f, amp = 0.05f)
        // Brushed cartridge/hardware lathe lines
        for (i in 0 until 10) {
            val y = i * 6.4f + 1.5f
            c.paintLine64(tid, 0f, y, 63f, y - 3f, 0.85f, if (i % 2 == 0) shadow else hi)
            c.paintHeightLine64(tid, 0f, y, 63f, y - 3f, 0.85f, if (i % 2 == 0) 0.48f else 0.62f)
        }
        // Subtle aged verdigris hint in corner crevice
        c.paintCircle64(tid, 54f, 54f, 4.0f, lerpColor(patina, shadow, 0.35f))
        // Crisp warm cel specular streak
        c.paintLine64(tid, 6f, 52f, 52f, 6f, 5.0f, hi)
        c.paintLine64(tid, 13f, 55f, 55f, 13f, 1.9f, glint)
        c.paintBevel64(tid, glint, coolShadow(shadow, 0.25f), 3)
    }

    private fun paintBrushedMetal(
        c: AtlasCanvas,
        tid: Int,
        shadow: Int,
        mid: Int,
        hi: Int,
        glint: Int,
        seed: Int,
    ) {
        c.fillCelBands(tid, shadow, mid, lerpColor(mid, hi, 0.4f), seed, period = 4)
        c.fillHeightBands(tid, seed, period = 4, base = 0.56f, amp = 0.05f)
        val r = Random(seed + 13)
        // Brushed forging streaks along diagonal
        for (i in 0 until 12) {
            val y = i * 5.2f + r.nextFloat() * 2f
            val col = if (i % 3 == 0) hi else if (i % 3 == 1) shadow else mid
            c.paintLine64(tid, 0f, y, 63f, y - 8f, 0.9f, col)
            c.paintHeightLine64(tid, 0f, y, 63f, y - 8f, 0.9f, if (i % 2 == 0) 0.64f else 0.46f)
        }
        // Bold cel specular slash
        c.paintLine64(tid, 6f, 54f, 54f, 6f, 5.5f, hi)
        c.paintLine64(tid, 12f, 56f, 56f, 12f, 2.2f, glint)
        c.paintLine64(tid, 28f, 58f, 58f, 28f, 1.5f, glint)
        // Hammered edge shadow/highlight
        c.paintBevel64(tid, glint, coolShadow(shadow, 0.25f), 3)
    }

    private fun paintBrushedCopper(c: AtlasCanvas, tid: Int) {
        val shadow = 0xFF8C4124.toInt()
        val mid = 0xFFD97742.toInt()
        val hi = 0xFFF5B882.toInt()
        val patina = 0xFF3E9C8B.toInt()
        c.fillCelBands(tid, shadow, mid, hi, 904, period = 4)
        c.fillHeightBands(tid, 904, period = 4, base = 0.54f, amp = 0.06f)
        // Subtle oxidized teal verdigris flecks in recessed corners
        c.paintCircle64(tid, 11f, 52f, 6f, lerpColor(patina, mid, 0.35f))
        c.paintCircle64(tid, 54f, 12f, 4.5f, lerpColor(patina, shadow, 0.25f))
        c.paintHeightDome64(tid, 11f, 52f, 6.2f, 0.54f, 0.38f)
        c.paintHeightDome64(tid, 54f, 12f, 4.8f, 0.54f, 0.40f)
        c.paintLine64(tid, 6f, 50f, 50f, 6f, 4.8f, hi)
        c.paintLine64(tid, 14f, 54f, 54f, 14f, 1.8f, warmHighlight(hi, 0.45f))
        c.paintBevel64(tid, warmHighlight(hi, 0.25f), coolShadow(shadow, 0.22f), 3)
    }

    private fun paintFacetedCrystal(
        c: AtlasCanvas,
        tid: Int,
        deep: Int,
        mid: Int,
        hi: Int,
        spec: Int,
        seed: Int,
    ) {
        c.fillCelBands(tid, deep, mid, hi, seed, period = 3)
        c.clearHeightTile(tid, 0.46f)
        // Hard cel-shaded triangular crystal facets
        val f1x = floatArrayOf(0f, 38f, 16f, 0f)
        val f1y = floatArrayOf(0f, 0f, 28f, 36f)
        val f2x = floatArrayOf(38f, 64f, 64f, 16f)
        val f2y = floatArrayOf(0f, 0f, 24f, 28f)
        val f3x = floatArrayOf(16f, 64f, 64f, 24f)
        val f3y = floatArrayOf(28f, 24f, 64f, 64f)
        c.paintPoly64(tid, f1x, f1y, hi)
        c.paintPoly64(tid, f2x, f2y, mid)
        c.paintPoly64(tid, f3x, f3y, deep)
        c.paintHeightPoly64(tid, f1x, f1y, 0.86f)
        c.paintHeightPoly64(tid, f2x, f2y, 0.66f)
        c.paintHeightPoly64(tid, f3x, f3y, 0.34f)
        // Internal diagonal refraction streaks
        c.paintLine64(tid, 8f, 50f, 46f, 10f, 3.6f, spec)
        c.paintLine64(tid, 24f, 58f, 58f, 24f, 2.0f, hi)
        c.paintLine64(tid, 16f, 28f, 38f, 0f, 1.0f, spec)
        c.paintHeightLine64(tid, 16f, 28f, 38f, 0f, 1.4f, 0.94f)
        c.paintCircle64(tid, 17f, 15f, 3.4f, spec)
        c.paintBevel64(tid, spec, coolShadow(deep, 0.28f), 2)
    }

    private fun paintLeatherWrap(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF4A2B18.toInt()
        val mid = 0xFF7D4B2A.toInt()
        val hi = 0xFFA86C42.toInt()
        val stitch = 0xFFE5C491.toInt()
        c.fillCelBands(tid, dark, mid, hi, 907, period = 5)
        c.clearHeightTile(tid, 0.34f)
        // Diagonal wrapped grip bands with recessed crease
        for (k in -1..5) {
            val y0 = k * 14f
            c.paintLine64(tid, -2f, y0, 66f, y0 + 18f, 4.2f, mid)
            c.paintLine64(tid, -2f, y0 - 2.2f, 66f, y0 + 15.8f, 1.5f, hi)
            c.paintLine64(tid, -2f, y0 + 4.4f, 66f, y0 + 22.4f, 1.5f, dark)
            c.paintHeightLine64(tid, -2f, y0, 66f, y0 + 18f, 4.2f, 0.78f)
            c.paintHeightLine64(tid, -2f, y0 + 4.4f, 66f, y0 + 22.4f, 1.6f, 0.16f)
        }
        // Subtle stitched seam notches down center
        for (i in 0 until 7) {
            val sx = 12f + i * 7f
            val sy = 8f + i * 7.8f
            c.paintLine64(tid, sx - 1.5f, sy + 1.5f, sx + 1.5f, sy - 1.5f, 0.9f, stitch)
            c.paintHeightLine64(tid, sx - 1.5f, sy + 1.5f, sx + 1.5f, sy - 1.5f, 1.0f, 0.92f)
        }
        c.paintBevel64(tid, hi, coolShadow(dark, 0.2f), 2)
    }

    private fun paintTurnedWood(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF5A371A.toInt()
        val mid = 0xFF8C5B2E.toInt()
        val hi = 0xFFB8834B.toInt()
        for (y in 0 until 64) {
            val v = y / 64f
            for (x in 0 until 64) {
                val u = x / 64f
                val grain = sin((u * 7f + sin(v * 6.283f) * 0.45f) * PI.toFloat())
                val col = when {
                    grain > 0.55f -> hi
                    grain < -0.5f -> dark
                    else -> mid
                }
                c.setPx64(tid, x, y, col)
                c.setHeight64(tid, x, y, 0.52f + grain * 0.14f)
            }
        }
        // Subtle vertical lathe highlight band & wood knot
        c.paintLine64(tid, 18f, 0f, 18f, 63f, 3.8f, warmHighlight(hi, 0.14f))
        c.paintLine64(tid, 48f, 0f, 48f, 63f, 4.0f, coolShadow(dark, 0.16f))
        c.paintCircle64(tid, 34f, 36f, 4.2f, dark)
        c.paintCircle64(tid, 33.2f, 35.2f, 2.2f, lerpColor(mid, hi, 0.35f))
        c.paintHeightDome64(tid, 34f, 36f, 4.6f, 0.52f, 0.26f)
        c.paintBevel64(tid, hi, dark, 2)
    }

    private fun paintSculptedStone(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF565D68.toInt()
        val mid = 0xFF828B97.toInt()
        val hi = 0xFFB2BAC6.toInt()
        c.fillCelBands(tid, dark, mid, hi, 909, period = 4)
        c.fillHeightBands(tid, 909, period = 4, base = 0.50f, amp = 0.12f)
        // Chiseled knapping facets
        c.paintPoly64(tid, floatArrayOf(4f, 32f, 22f, 6f), floatArrayOf(8f, 6f, 26f, 30f), hi)
        c.paintPoly64(tid, floatArrayOf(34f, 58f, 56f, 28f), floatArrayOf(24f, 22f, 48f, 44f), dark)
        c.paintHeightPoly64(tid, floatArrayOf(4f, 32f, 22f, 6f), floatArrayOf(8f, 6f, 26f, 30f), 0.80f)
        c.paintHeightPoly64(tid, floatArrayOf(34f, 58f, 56f, 28f), floatArrayOf(24f, 22f, 48f, 44f), 0.28f)
        c.paintLine64(tid, 14f, 46f, 44f, 14f, 1.3f, warmHighlight(hi, 0.25f))
        c.paintLine64(tid, 8f, 38f, 28f, 54f, 1.0f, coolShadow(dark, 0.22f))
        c.paintBevel64(tid, warmHighlight(hi, 0.18f), coolShadow(dark, 0.25f), 2)
    }

    private fun paintWovenBurlap(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF735634.toInt()
        val mid = 0xFFA68052.toInt()
        val hi = 0xFFCDA774.toInt()
        c.clearTile(tid, dark)
        val step = 8
        for (y in 0 until 64) {
            val row = y / step
            val ly = y % step
            for (x in 0 until 64) {
                val colIdx = x / step
                val lx = x % step
                val over = (row + colIdx) % 2 == 0
                val pxCol = if (over) {
                    when {
                        ly in 1..2 -> hi
                        ly in 3..5 -> mid
                        else -> dark
                    }
                } else {
                    when {
                        lx in 1..2 -> hi
                        lx in 3..5 -> lerpColor(mid, dark, 0.22f)
                        else -> dark
                    }
                }
                c.setPx64(tid, x, y, pxCol)
                // True over-under basketweave elevation
                val archU = sin((lx + 0.5f) / step * PI.toFloat())
                val archV = sin((ly + 0.5f) / step * PI.toFloat())
                val h = if (over) 0.28f + 0.54f * archV * (0.7f + 0.3f * archU) else 0.28f + 0.48f * archU * (0.7f + 0.3f * archV)
                c.setHeight64(tid, x, y, h)
            }
        }
        c.paintBevel64(tid, hi, coolShadow(dark, 0.2f), 2)
    }

    private fun paintCelSkin(c: AtlasCanvas, tid: Int) {
        val shadow = 0xFFC6845C.toInt()
        val mid = 0xFFE8B088.toInt()
        val hi = 0xFFFAD3B4.toInt()
        c.fillCelBands(tid, shadow, mid, hi, 911, period = 3)
        c.fillHeightBands(tid, 911, period = 3, base = 0.50f, amp = 0.05f)
        // Soft painterly cel highlights & knuckle blush
        c.paintCircle64(tid, 22f, 20f, 15f, hi)
        c.paintCircle64(tid, 44f, 44f, 12f, lerpColor(mid, shadow, 0.55f))
        c.paintLine64(tid, 10f, 16f, 38f, 10f, 2.2f, warmHighlight(hi, 0.25f))
        c.paintHeightDome64(tid, 22f, 20f, 15f, 0.50f, 0.62f, blend = 0.5f)
        c.paintBevel64(tid, hi, coolShadow(shadow, 0.14f), 2)
    }

    private fun paintTunicCuff(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF1D4ED8.toInt()
        val mid = 0xFF2563EB.toInt()
        val hi = 0xFF60A5FA.toInt()
        val trim = 0xFFFACC15.toInt()
        c.fillCelBands(tid, dark, mid, hi, 912, period = 4)
        c.fillHeightBands(tid, 912, period = 4, base = 0.50f, amp = 0.08f)
        // Crisp woven fold lines
        c.paintLine64(tid, 0f, 18f, 63f, 22f, 2.4f, dark)
        c.paintLine64(tid, 0f, 14f, 63f, 18f, 1.4f, hi)
        c.paintLine64(tid, 0f, 42f, 63f, 38f, 2.0f, dark)
        c.paintHeightLine64(tid, 0f, 18f, 63f, 22f, 2.4f, 0.26f)
        c.paintHeightLine64(tid, 0f, 14f, 63f, 18f, 1.8f, 0.72f)
        c.paintHeightLine64(tid, 0f, 42f, 63f, 38f, 2.2f, 0.30f)
        // Gold-stitched royal cuff border stripe
        c.paintRect64(tid, 0f, 50f, 64f, 57f, 0f, trim)
        c.paintLine64(tid, 0f, 50f, 63f, 50f, 1.2f, warmHighlight(trim, 0.4f))
        c.paintLine64(tid, 0f, 57f, 63f, 57f, 1.2f, coolShadow(trim, 0.35f))
        c.paintHeightRect64(tid, 0f, 50f, 64f, 57f, 0f, 0.80f)
    }

    private fun paintDragonSheen(c: AtlasCanvas, tid: Int) {
        val deep = 0xFF1A102B.toInt()
        val mid = 0xFF3E1F63.toInt()
        val hi = 0xFF9333EA.toInt()
        val rim = 0xFFE879F9.toInt()
        c.clearTile(tid, deep)
        c.clearHeightTile(tid, 0.20f)
        // Overlapping cel-shaded dragon scales
        for (row in 0..4) {
            val cy = row * 14f + 6f
            val off = if (row % 2 == 0) 0f else 9f
            for (col in -1..4) {
                val cx = col * 18f + off
                c.paintCircle64(tid, cx, cy, 9.5f, deep)
                c.paintCircle64(tid, cx, cy - 1.2f, 8.2f, mid)
                c.paintCircle64(tid, cx - 2.0f, cy - 2.6f, 4.0f, if ((row + col) % 2 == 0) hi else rim)
                c.paintHeightDome64(tid, cx, cy - 0.8f, 9.2f, 0.22f, 0.92f)
            }
        }
        c.paintBevel64(tid, rim, deep, 2)
    }

    private fun paintCrimsonLacquer(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF7F1D1D.toInt()
        val mid = 0xFFDC2626.toInt()
        val hi = 0xFFF87171.toInt()
        val glint = 0xFFFEE2E2.toInt()
        c.fillCelBands(tid, dark, mid, hi, 914, period = 3)
        c.fillHeightBands(tid, 914, period = 3, base = 0.52f, amp = 0.06f)
        // Glossy cel lacquer diagonal band
        c.paintLine64(tid, 8f, 52f, 52f, 8f, 5.2f, hi)
        c.paintLine64(tid, 16f, 54f, 54f, 16f, 2.0f, glint)
        c.paintCircle64(tid, 18f, 18f, 3.5f, glint)
        // Subtle geometric sheen accent
        val r = Random(914)
        for (i in 0 until 4) {
            val a = i * (PI.toFloat() * 0.5f) + 0.4f
            val px = 32f + cos(a) * (12f + abs(r.nextFloat() * 4f))
            val py = 32f + sin(a) * (12f + abs(r.nextFloat() * 4f))
            c.paintCircle64(tid, px, py, 1.8f, warmHighlight(hi, 0.25f))
            c.paintHeightDome64(tid, px, py, 2.2f, 0.52f, 0.78f)
        }
        c.paintBevel64(tid, glint, coolShadow(dark, 0.28f), 3)
    }
}
