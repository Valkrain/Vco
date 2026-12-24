package com.example.game.render

import com.example.game.core.CddaTileId
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.lerpColor
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintHeightDome64
import com.example.game.render.AtlasPainter.paintHeightLine64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.random.Random

/**
 * Paints 20 dedicated 64x64 cel-shaded urban block & container tiles (256..275) on the
 * lower page of the 16x32 procedural atlas. Matches VoidCraft One's flat tonal bands,
 * warm sunlit highlights, cool slate shadows, and relief heightfields.
 */
internal object ProceduralAtlasCddaTiles {
    fun paint(c: AtlasCanvas) {
        paintAsphalt(c, CddaTileId.ASPHALT, withStripe = false)
        paintAsphalt(c, CddaTileId.ASPHALT_STRIPE, withStripe = true)
        paintSidewalk(c, CddaTileId.SIDEWALK)
        paintBrickWall(c, CddaTileId.BRICK_WALL)
        paintDrywall(c, CddaTileId.DRYWALL)
        paintCorrugatedSteel(c, CddaTileId.CORRUGATED_STEEL)
        paintCinderBlock(c, CddaTileId.CINDER_BLOCK)
        paintPlywood(c, CddaTileId.PLYWOOD_BOARD)
        paintCrackedGlass(c, CddaTileId.CRACKED_GLASS)
        paintIndustrialFloor(c, CddaTileId.INDUSTRIAL_FLOOR)
        paintDeadTurf(c, CddaTileId.DEAD_TURF)
        paintRubble(c, CddaTileId.RUBBLE)
        paintAwning(c, CddaTileId.AWNING)
        paintChainlink(c, CddaTileId.CHAINLINK)
        paintSupplyCrate(c, CddaTileId.CRATE_SIDE)
        paintMetalLocker(c, CddaTileId.LOCKER_FRONT)
        paintStoreShelf(c, CddaTileId.SHELF_FRONT)
        paintToolBin(c, CddaTileId.TOOLBIN_FRONT)
        paintBenchWood(c, CddaTileId.BENCH_WOOD)
        paintStreetCurb(c, CddaTileId.STREET_CURB)
    }

    private fun paintAsphalt(c: AtlasCanvas, tid: Int, withStripe: Boolean) {
        val dark = 0xFF2B3038.toInt()
        val mid = 0xFF39404A.toInt()
        val light = 0xFF4C5562.toInt()
        c.fillCelBands(tid, dark, mid, light, if (withStripe) 1102 else 1101, period = 6)
        c.fillHeightBands(tid, 1101, period = 6, base = 0.48f, amp = 0.06f)
        val r = Random(1103 + if (withStripe) 7 else 0)
        for (i in 0 until 42) {
            val px = r.nextFloat() * 60f
            val py = r.nextFloat() * 60f
            val col = if (i % 3 == 0) light else dark
            c.paintRect64(tid, px, py, px + 2.2f, py + 2.0f, 0.5f, col)
        }
        // Subtle weathered tar cracks
        c.paintLine64(tid, 8f, 12f, 26f, 20f, 0.8f, 0xFF1F2329.toInt())
        c.paintLine64(tid, 26f, 20f, 34f, 36f, 0.7f, 0xFF1F2329.toInt())
        c.paintHeightLine64(tid, 8f, 12f, 26f, 20f, 1.0f, 0.25f)
        if (withStripe) {
            // Faded painted hazard-yellow lane dash down center
            c.paintRect64(tid, 27f, 6f, 37f, 58f, 1.5f, 0xFFC59F3D.toInt())
            c.paintRect64(tid, 28f, 8f, 35f, 56f, 1.0f, 0xFFE5C45E.toInt())
            c.paintRect64(tid, 27f, 26f, 37f, 31f, 0.5f, mid) // worn gap
            c.paintHeightRect64(tid, 27f, 6f, 37f, 58f, 1.0f, 0.56f)
        }
    }

    private fun paintSidewalk(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF777E88.toInt()
        val mid = 0xFF939AA4.toInt()
        val hi = 0xFFB4BCC7.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1104, period = 5)
        c.clearHeightTile(tid, 0.56f)
        // Crisp expansion seams
        c.paintLine64(tid, 0f, 31f, 63f, 31f, 1.4f, coolShadow(dark, 0.24f))
        c.paintLine64(tid, 31f, 0f, 31f, 63f, 1.4f, coolShadow(dark, 0.24f))
        c.paintHeightLine64(tid, 0f, 31f, 63f, 31f, 2.2f, 0.22f)
        c.paintHeightLine64(tid, 31f, 0f, 31f, 63f, 2.2f, 0.22f)
        c.paintBevel64(tid, warmHighlight(hi, 0.14f), dark, 2)
    }

    private fun paintBrickWall(c: AtlasCanvas, tid: Int) {
        val mortar = 0xFF8C867B.toInt()
        c.clearTile(tid, mortar)
        c.clearHeightTile(tid, 0.24f)
        val bDark = 0xFF6E352B.toInt()
        val bMid = 0xFF94493C.toInt()
        val bHi = 0xFFB56252.toInt()
        val r = Random(1105)
        for (row in 0 until 4) {
            val y0 = row * 16f + 2f
            val y1 = y0 + 12f
            val offset = if (row % 2 == 0) 0f else 16f
            for (col in -1..2) {
                val x0 = (col * 32f + offset + 2f).coerceIn(0f, 63f)
                val x1 = (col * 32f + offset + 30f).coerceIn(0f, 63f)
                if (x1 - x0 < 3f) continue
                val shade = when (r.nextInt(3)) { 0 -> bDark; 1 -> bMid; else -> lerpColor(bMid, bHi, 0.55f) }
                c.paintRect64(tid, x0, y0, x1, y1, 1.5f, shade)
                c.paintLine64(tid, x0 + 1f, y0 + 2f, x1 - 1f, y0 + 2f, 1.0f, bHi)
                c.paintHeightRect64(tid, x0, y0, x1, y1, 1.0f, 0.72f)
            }
        }
    }

    private fun paintDrywall(c: AtlasCanvas, tid: Int) {
        val dark = 0xFFB6AFA0.toInt()
        val mid = 0xFFD2CBBB.toInt()
        val hi = 0xFFE6E0D3.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1106, period = 7)
        c.fillHeightBands(tid, 1106, period = 7, base = 0.52f, amp = 0.03f)
        // Subtle water-stain scuff near bottom & wood baseboard
        c.paintRect64(tid, 0f, 54f, 63f, 63f, 0.5f, 0xFF5E5346.toInt())
        c.paintLine64(tid, 0f, 54f, 63f, 54f, 1.4f, 0xFF8C7E6A.toInt())
        c.paintHeightRect64(tid, 0f, 54f, 63f, 63f, 0.5f, 0.68f)
        c.paintLine64(tid, 14f, 18f, 22f, 34f, 0.8f, coolShadow(dark, 0.16f))
    }

    private fun paintCorrugatedSteel(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF3E4650.toInt()
        val mid = 0xFF5B6674.toInt()
        val hi = 0xFF8A96A6.toInt()
        val rust = 0xFF7A4B31.toInt()
        for (x in 0 until 64) {
            val phase = x % 8
            val col = when {
                phase <= 1 -> dark
                phase <= 4 -> mid
                phase == 5 -> hi
                else -> lerpColor(mid, dark, 0.35f)
            }
            val h = when {
                phase <= 1 -> 0.28f
                phase <= 4 -> 0.66f
                phase == 5 -> 0.84f
                else -> 0.45f
            }
            for (y in 0 until 64) {
                c.setPx64(tid, x, y, col)
                c.setHeight64(tid, x, y, h)
            }
        }
        // Subtle vertical rust streaks along bottom seam
        c.paintRect64(tid, 6f, 44f, 16f, 63f, 3f, lerpColor(rust, dark, 0.35f))
        c.paintRect64(tid, 40f, 48f, 50f, 63f, 3f, lerpColor(rust, mid, 0.45f))
        c.paintBevel64(tid, hi, dark, 2)
    }

    private fun paintCinderBlock(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0xFF4F555E.toInt())
        c.clearHeightTile(tid, 0.25f)
        val mid = 0xFF767E8A.toInt()
        val hi = 0xFF9AA2AD.toInt()
        for (row in 0 until 3) {
            val y0 = row * 21f + 2f
            val y1 = y0 + 17f
            val off = if (row % 2 == 0) 0f else 16f
            for (col in -1..2) {
                val x0 = (col * 32f + off + 2f).coerceIn(0f, 63f)
                val x1 = (col * 32f + off + 30f).coerceIn(0f, 63f)
                if (x1 - x0 < 4f) continue
                c.paintRect64(tid, x0, y0, x1, y1, 1.5f, mid)
                c.paintLine64(tid, x0 + 2f, y0 + 2f, x1 - 2f, y0 + 2f, 1.2f, hi)
                c.paintHeightRect64(tid, x0, y0, x1, y1, 1.0f, 0.70f)
            }
        }
    }

    private fun paintPlywood(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF7A5A32.toInt()
        val mid = 0xFFA77E49.toInt()
        val hi = 0xFFC7A068.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1108, period = 5)
        c.fillHeightBands(tid, 1108, period = 5, base = 0.54f, amp = 0.05f)
        // Diagonal nailed plank slats
        c.paintLine64(tid, 2f, 14f, 61f, 22f, 6.0f, dark)
        c.paintLine64(tid, 2f, 13f, 61f, 21f, 4.4f, mid)
        c.paintLine64(tid, 2f, 46f, 61f, 38f, 6.0f, dark)
        c.paintLine64(tid, 2f, 45f, 61f, 37f, 4.4f, hi)
        c.paintHeightLine64(tid, 2f, 14f, 61f, 22f, 5.5f, 0.78f)
        c.paintHeightLine64(tid, 2f, 46f, 61f, 38f, 5.5f, 0.78f)
        for ((nx, ny) in listOf(8f to 15f, 55f to 21f, 8f to 45f, 55f to 39f)) {
            c.paintCircle64(tid, nx, ny, 2.0f, 0xFF282F38.toInt())
        }
    }

    private fun paintCrackedGlass(c: AtlasCanvas, tid: Int) {
        val frame = 0xFF2F3742.toInt()
        val pane = 0x888CC7DE.toInt()
        val glint = 0xCCE8F7FC.toInt()
        c.clearTile(tid, pane)
        c.clearHeightTile(tid, 0.50f)
        // Cel diagonal specular glint
        c.paintLine64(tid, 10f, 48f, 46f, 12f, 4.5f, glint)
        c.paintLine64(tid, 18f, 54f, 54f, 18f, 1.8f, 0xCCF0FAFF.toInt())
        // Shatter cracks
        c.paintLine64(tid, 40f, 14f, 24f, 32f, 0.9f, 0xEEFFFFFF.toInt())
        c.paintLine64(tid, 24f, 32f, 12f, 44f, 0.7f, 0xEEFFFFFF.toInt())
        c.paintLine64(tid, 24f, 32f, 38f, 46f, 0.7f, 0xEEFFFFFF.toInt())
        c.paintBevel64(tid, frame, frame, 4)
    }

    private fun paintIndustrialFloor(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF545B64.toInt()
        val mid = 0xFF6B727D.toInt()
        val hi = 0xFF838B96.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1110, period = 6)
        c.clearHeightTile(tid, 0.50f)
        // Painted yellow hazard border stripe along bottom
        c.paintRect64(tid, 0f, 56f, 63f, 63f, 0.5f, 0xFFD4A33A.toInt())
        for (i in -1..5) {
            val sx = i * 14f
            c.paintLine64(tid, sx, 63f, sx + 7f, 56f, 2.5f, 0xFF2B3038.toInt())
        }
        c.paintBevel64(tid, hi, dark, 2)
    }

    private fun paintDeadTurf(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF5A633C.toInt()
        val mid = 0xFF727C4E.toInt()
        val dry = 0xFF939260.toInt()
        c.fillCelBands(tid, dark, mid, dry, 1111, period = 5)
        c.fillHeightBands(tid, 1111, period = 5, base = 0.48f, amp = 0.12f)
        val r = Random(1112)
        for (i in 0 until 24) {
            val x = r.nextFloat() * 58f + 3f
            val y = r.nextFloat() * 58f + 3f
            c.paintLine64(tid, x, y, x + r.nextFloat() * 4f - 2f, y - 4f, 1.0f, if (i % 2 == 0) dry else dark)
        }
    }

    private fun paintRubble(c: AtlasCanvas, tid: Int) {
        val ash = 0xFF5E5E5B.toInt()
        val concrete = 0xFF8C8E91.toInt()
        val brick = 0xFF8E493C.toInt()
        val dark = 0xFF3A3C40.toInt()
        c.fillCelBands(tid, dark, ash, concrete, 1113, period = 4)
        c.clearHeightTile(tid, 0.36f)
        val r = Random(1114)
        for (i in 0 until 18) {
            val x = r.nextFloat() * 54f
            val y = r.nextFloat() * 54f
            val w = 5f + r.nextFloat() * 9f
            val h = 4f + r.nextFloat() * 7f
            val col = when (i % 4) { 0 -> brick; 1 -> concrete; 2 -> warmHighlight(concrete, 0.15f); else -> dark }
            c.paintRect64(tid, x, y, x + w, y + h, 1.5f, col)
            c.paintHeightRect64(tid, x, y, x + w, y + h, 1.0f, 0.55f + (i % 3) * 0.14f)
        }
    }

    private fun paintAwning(c: AtlasCanvas, tid: Int) {
        val red = 0xFFB83B33.toInt()
        val redDark = 0xFF82241E.toInt()
        val cream = 0xFFEFE9DC.toInt()
        for (x in 0 until 64) {
            val stripe = (x / 16) % 2 == 0
            val col = if (stripe) red else cream
            for (y in 0 until 64) {
                val bottomTrim = y >= 54
                c.setPx64(tid, x, y, if (bottomTrim && stripe) redDark else col)
                c.setHeight64(tid, x, y, if (stripe) 0.64f else 0.50f)
            }
        }
        c.paintLine64(tid, 0f, 54f, 63f, 54f, 1.6f, 0xFF3E3B35.toInt())
    }

    private fun paintChainlink(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0.50f)
        val wire = 0xFF7B8794.toInt()
        val spec = 0xFFC5D0DC.toInt()
        for (k in -6..10) {
            val off = k * 12f
            c.paintLine64(tid, off, 0f, off + 63f, 63f, 1.1f, wire)
            c.paintLine64(tid, off + 63f, 0f, off, 63f, 1.1f, spec)
        }
        // Top & bottom rail
        c.paintRect64(tid, 0f, 0f, 63f, 4f, 0.5f, 0xFF4B5563.toInt())
        c.paintRect64(tid, 0f, 59f, 63f, 63f, 0.5f, 0xFF4B5563.toInt())
    }

    private fun paintSupplyCrate(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF5A3E24.toInt()
        val mid = 0xFF8C653D.toInt()
        val hi = 0xFFB58A58.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1116, period = 5)
        c.clearHeightTile(tid, 0.50f)
        // Diagonal timber cross-brace
        c.paintLine64(tid, 6f, 57f, 57f, 6f, 4.5f, dark)
        c.paintLine64(tid, 6f, 56f, 57f, 5f, 3.0f, hi)
        c.paintHeightLine64(tid, 6f, 57f, 57f, 6f, 4.0f, 0.78f)
        // Heavy crate frame + olive stencil stamp
        c.paintBevel64(tid, dark, dark, 6)
        c.paintRect64(tid, 22f, 26f, 42f, 38f, 1.5f, 0xFF4F5D34.toInt())
        c.paintLine64(tid, 25f, 32f, 39f, 32f, 1.5f, 0xFFE5C45E.toInt())
    }

    private fun paintMetalLocker(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF394226.toInt()
        val mid = 0xFF556339.toInt()
        val hi = 0xFF7A8954.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1117, period = 5)
        c.clearHeightTile(tid, 0.52f)
        c.paintBevel64(tid, hi, dark, 4)
        // Louvered top air vents
        for (vy in floatArrayOf(14f, 20f, 26f)) {
            c.paintRect64(tid, 16f, vy, 48f, vy + 2.6f, 0.8f, 0xFF212617.toInt())
            c.paintHeightRect64(tid, 16f, vy, 48f, vy + 2.6f, 0.6f, 0.20f)
        }
        // Brass handle latch on right
        c.paintRect64(tid, 46f, 34f, 52f, 45f, 1.2f, 0xFFC89E44.toInt())
        c.paintRect64(tid, 47f, 35f, 50f, 43f, 0.8f, 0xFFF2D680.toInt())
        c.paintHeightDome64(tid, 49f, 39f, 4f, 0.52f, 0.88f)
    }

    private fun paintStoreShelf(c: AtlasCanvas, tid: Int) {
        val recess = 0xFF252A32.toInt()
        val metal = 0xFF6B7785.toInt()
        val hi = 0xFFA2AEBD.toInt()
        c.clearTile(tid, recess)
        c.clearHeightTile(tid, 0.22f)
        // Three steel shelf decks
        for (sy in floatArrayOf(20f, 40f, 58f)) {
            c.paintRect64(tid, 0f, sy, 63f, sy + 5f, 0.5f, metal)
            c.paintLine64(tid, 0f, sy, 63f, sy, 1.2f, hi)
            c.paintHeightRect64(tid, 0f, sy, 63f, sy + 5f, 0.5f, 0.80f)
        }
        // Colorful stocked ration cans & boxes on shelves
        val goods = listOf(
            Triple(8f, 9f, 0xFFC53D36.toInt()), Triple(21f, 7f, 0xFFE8C872.toInt()),
            Triple(36f, 10f, 0xFF56B4D3.toInt()), Triple(49f, 8f, 0xFF5E6D3E.toInt()),
            Triple(10f, 29f, 0xFF5E6D3E.toInt()), Triple(26f, 27f, 0xFF56B4D3.toInt()),
            Triple(42f, 28f, 0xFFC53D36.toInt()), Triple(12f, 48f, 0xFFE8C872.toInt()),
            Triple(30f, 47f, 0xFFC53D36.toInt()), Triple(47f, 49f, 0xFFD9E3EE.toInt()),
        )
        for ((gx, gy, col) in goods) {
            c.paintRect64(tid, gx, gy, gx + 9f, gy + 11f, 1.2f, col)
            c.paintHeightRect64(tid, gx, gy, gx + 9f, gy + 11f, 0.8f, 0.65f)
        }
        c.paintBevel64(tid, metal, 0xFF1A1E24.toInt(), 3)
    }

    private fun paintToolBin(c: AtlasCanvas, tid: Int) {
        val steelDark = 0xFF282F38.toInt()
        val steelMid = 0xFF4B5563.toInt()
        val amber = 0xFFC89E44.toInt()
        val amberHi = 0xFFF2D680.toInt()
        c.clearTile(tid, steelDark)
        c.clearHeightTile(tid, 0.42f)
        // Stacked industrial tool drawers with brass pulls
        for (row in 0 until 3) {
            val y0 = row * 19f + 4f
            val y1 = y0 + 15f
            c.paintRect64(tid, 4f, y0, 59f, y1, 1.5f, if (row == 0) amber else steelMid)
            c.paintRect64(tid, 22f, y0 + 5f, 42f, y0 + 9f, 1.0f, if (row == 0) steelDark else amberHi)
            c.paintHeightRect64(tid, 4f, y0, 59f, y1, 1.0f, 0.72f)
        }
    }

    private fun paintBenchWood(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF563922.toInt()
        val mid = 0xFF8C623B.toInt()
        val hi = 0xFFB88855.toInt()
        c.clearTile(tid, 0xFF2E343D.toInt())
        c.clearHeightTile(tid, 0.30f)
        for (row in 0 until 4) {
            val y0 = row * 16f + 2f
            val y1 = y0 + 11f
            c.paintRect64(tid, 2f, y0, 61f, y1, 1.2f, if (row % 2 == 0) mid else lerpColor(mid, dark, 0.25f))
            c.paintLine64(tid, 4f, y0 + 2f, 59f, y0 + 2f, 1.1f, hi)
            c.paintHeightRect64(tid, 2f, y0, 61f, y1, 1.0f, 0.74f)
        }
    }

    private fun paintStreetCurb(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF636B75.toInt()
        val mid = 0xFF868E99.toInt()
        val hi = 0xFFBAC1CB.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1119, period = 5)
        c.clearHeightTile(tid, 0.58f)
        c.paintRect64(tid, 0f, 0f, 63f, 8f, 0.5f, hi)
        c.paintLine64(tid, 32f, 0f, 32f, 63f, 1.2f, coolShadow(dark, 0.2f))
        c.paintBevel64(tid, hi, dark, 3)
    }
}
