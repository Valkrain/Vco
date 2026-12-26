package com.example.game.render

import com.example.game.core.CddaTileId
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

/**
 * Cel-shaded 64x64 procedural atlas painters for player-constructed CDDA furniture & fortifications
 * (tiles 302..314). Shares VoidCraft's bold ink outlines, warm sunlit highlights, cool shadows,
 * and relief heightfields for a cohesive artistic style across all furniture pieces.
 */
internal object ProceduralAtlasCddaFurnitureTiles {

    fun paint(c: AtlasCanvas) {
        paintCanvasCotTop(c, CddaTileId.CANVAS_COT_TOP)
        paintCanvasCotSide(c, CddaTileId.CANVAS_COT_SIDE)
        paintStorageCrate(c, CddaTileId.STORAGE_CRATE)
        paintWoodenTable(c, CddaTileId.WOODEN_TABLE)
        paintWoodStoveSide(c, CddaTileId.WOOD_STOVE_SIDE)
        paintWoodStoveFront(c, CddaTileId.WOOD_STOVE_FRONT)
        paintBuiltLockerFront(c, CddaTileId.BUILT_LOCKER_FRONT)
        paintCddaBookshelfFront(c, CddaTileId.CDDA_BOOKSHELF_FRONT)
        paintWorkbenchTop(c, CddaTileId.WORKBENCH_TOP)
        paintWorkbenchSide(c, CddaTileId.WORKBENCH_SIDE)
        paintReinforcedDoor(c, CddaTileId.REINFORCED_DOOR)
        paintSpikeTrap(c, CddaTileId.SPIKE_TRAP)
        paintSandbagWall(c, CddaTileId.SANDBAG_WALL)
    }

    private fun paintCanvasCotTop(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF21291F.toInt()
        val canvasDark = 0xFF4F6146.toInt()
        val canvasMid = 0xFF6B7F5E.toInt()
        val canvasHi = 0xFF8EA37E.toInt()
        val woodDark = 0xFF5A3D22.toInt()
        val woodMid = 0xFF8C6239.toInt()
        val pillowMid = 0xFFD9D1C1.toInt()
        val pillowHi = 0xFFF2ECE0.toInt()
        c.fillCelBands(tid, canvasDark, canvasMid, canvasHi, 2001, period = 7)
        c.fillHeightBands(tid, 2001, period = 7, base = 0.56f, amp = 0.05f)
        // Timber side rails
        c.paintRect64(tid, 0f, 0f, 7f, 63f, 0.5f, woodMid)
        c.paintRect64(tid, 57f, 0f, 63f, 63f, 0.5f, woodMid)
        c.paintLine64(tid, 7f, 0f, 7f, 63f, 1.8f, ink)
        c.paintLine64(tid, 57f, 0f, 57f, 63f, 1.8f, ink)
        c.paintLine64(tid, 2f, 2f, 2f, 61f, 1.4f, woodDark)
        // Quilted blanket fold across lower half
        c.paintRect64(tid, 9f, 28f, 55f, 59f, 1.5f, 0xFF3E4E5E.toInt())
        c.paintRect64(tid, 11f, 30f, 53f, 57f, 1.2f, 0xFF52687C.toInt())
        c.paintLine64(tid, 12f, 32f, 52f, 32f, 2.0f, 0xFF7A94AB.toInt())
        c.paintHeightRect64(tid, 9f, 28f, 55f, 59f, 1.5f, 0.72f)
        // Folded canvas pillow at head
        c.paintRect64(tid, 12f, 5f, 52f, 21f, 2.0f, ink)
        c.paintRect64(tid, 14f, 7f, 50f, 19f, 1.6f, pillowMid)
        c.paintLine64(tid, 16f, 10f, 48f, 10f, 2.2f, pillowHi)
        c.paintHeightRect64(tid, 14f, 7f, 50f, 19f, 1.6f, 0.84f)
        // Corner lashings
        for ((lx, ly) in listOf(4f to 8f, 60f to 8f, 4f to 56f, 60f to 56f)) {
            c.paintCircle64(tid, lx, ly, 2.2f, 0xFFC2A374.toInt())
        }
    }

    private fun paintCanvasCotSide(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF231911.toInt()
        val woodDark = 0xFF5A3D22.toInt()
        val woodMid = 0xFF8C6239.toInt()
        val woodHi = 0xFFB58654.toInt()
        val canvasMid = 0xFF6B7F5E.toInt()
        c.fillCelBands(tid, woodDark, woodMid, woodHi, 2002, period = 8)
        c.fillHeightBands(tid, 2002, period = 8, base = 0.50f, amp = 0.05f)
        c.paintRect64(tid, 0f, 0f, 63f, 20f, 0.5f, canvasMid)
        c.paintLine64(tid, 0f, 20f, 63f, 20f, 2.2f, ink)
        c.paintLine64(tid, 0f, 23f, 63f, 23f, 1.5f, woodHi)
        c.paintBevel64(tid, 2, woodHi, ink)
    }

    private fun paintStorageCrate(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF281C11.toInt()
        val dark = 0xFF6B4724.toInt()
        val mid = 0xFF9F6E3A.toInt()
        val hi = 0xFFC8965A.toInt()
        val iron = 0xFF434D59.toInt()
        val ironHi = 0xFF7B8898.toInt()
        c.fillCelBands(tid, dark, mid, hi, 2003, period = 6)
        c.fillHeightBands(tid, 2003, period = 6, base = 0.48f, amp = 0.06f)
        // Recessed horizontal slat seams
        for (y in floatArrayOf(16f, 32f, 48f)) {
            c.paintLine64(tid, 6f, y, 58f, y, 2.0f, ink)
            c.paintLine64(tid, 6f, y + 2f, 58f, y + 2f, 1.2f, hi)
        }
        // Diagonal reinforcing wood brace
        c.paintLine64(tid, 8f, 56f, 56f, 8f, 9.0f, ink)
        c.paintLine64(tid, 8f, 56f, 56f, 8f, 6.2f, mid)
        c.paintLine64(tid, 9f, 54f, 54f, 9f, 1.5f, hi)
        c.paintHeightLine64(tid, 8f, 56f, 56f, 8f, 7.0f, 0.78f)
        // Outer bolted frame + steel corner brackets
        c.paintBevel64(tid, 4, hi, ink)
        for ((bx, by) in listOf(4f to 4f, 50f to 4f, 4f to 50f, 50f to 50f)) {
            c.paintRect64(tid, bx, by, bx + 10f, by + 10f, 1.2f, iron)
            c.paintCircle64(tid, bx + 5f, by + 5f, 2.0f, ink)
            c.paintCircle64(tid, bx + 4.4f, by + 4.4f, 1.0f, ironHi)
        }
        // Center metal latch clasp
        c.paintRect64(tid, 26f, 10f, 38f, 20f, 1.5f, ink)
        c.paintRect64(tid, 28f, 12f, 36f, 18f, 1.0f, 0xFFC89E44.toInt())
    }

    private fun paintWoodenTable(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF281C11.toInt()
        val dark = 0xFF6B4828.toInt()
        val mid = 0xFF9C6E3B.toInt()
        val hi = 0xFFC29058.toInt()
        c.clearTile(tid, ink)
        c.clearHeightTile(tid, 0.42f)
        // Four joined tabletop timber boards
        for (row in 0 until 4) {
            val y0 = row * 16f + 1.5f
            val y1 = y0 + 13f
            val col = if (row % 2 == 0) mid else lerpColor(mid, dark, 0.22f)
            c.paintRect64(tid, 1.5f, y0, 62.5f, y1, 0.8f, col)
            c.paintLine64(tid, 3f, y0 + 2f, 60f, y0 + 2f, 1.4f, hi)
            c.paintLine64(tid, 3f, y1 - 1.5f, 60f, y1 - 1.5f, 1.1f, dark)
            c.paintHeightRect64(tid, 1.5f, y0, 62.5f, y1, 0.8f, 0.78f)
        }
        c.paintBevel64(tid, 2, hi, ink)
    }

    private fun paintWoodStoveSide(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF1E2228.toInt()
        val mid = 0xFF333942.toInt()
        val hi = 0xFF4F5763.toInt()
        c.fillCelBands(tid, dark, mid, hi, 2005, period = 7)
        c.fillHeightBands(tid, 2005, period = 7, base = 0.50f, amp = 0.05f)
        c.paintBevel64(tid, 3, hi, dark)
        // Cast-iron cooling ribs
        for (y in floatArrayOf(14f, 24f, 34f, 44f, 52f)) {
            c.paintLine64(tid, 8f, y, 56f, y, 2.4f, dark)
            c.paintLine64(tid, 8f, y - 1.5f, 56f, y - 1.5f, 1.2f, hi)
            c.paintHeightLine64(tid, 8f, y, 56f, y, 2.2f, 0.70f)
        }
    }

    private fun paintWoodStoveFront(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF14171B.toInt()
        val dark = 0xFF232830.toInt()
        val mid = 0xFF383F4A.toInt()
        val hi = 0xFF555E6B.toInt()
        val emberOuter = 0xFFD9481E.toInt()
        val emberMid = 0xFFF59E0B.toInt()
        val emberCore = 0xFFFDE68A.toInt()
        c.fillCelBands(tid, dark, mid, hi, 2006, period = 8)
        c.fillHeightBands(tid, 2006, period = 8, base = 0.48f, amp = 0.05f)
        c.paintBevel64(tid, 3, hi, ink)
        // Recessed cast-iron firebox door with glowing grate slots
        c.paintRect64(tid, 10f, 10f, 54f, 44f, 2.2f, ink)
        c.paintRect64(tid, 12f, 12f, 52f, 42f, 1.6f, dark)
        c.paintRect64(tid, 16f, 16f, 48f, 38f, 1.4f, emberOuter)
        c.paintRect64(tid, 19f, 19f, 45f, 35f, 1.2f, emberMid)
        c.paintRect64(tid, 24f, 23f, 40f, 32f, 1.0f, emberCore)
        // Vertical cast-iron firebox grate bars over embers
        for (gx in floatArrayOf(22f, 29f, 35f, 42f)) {
            c.paintLine64(tid, gx, 14f, gx, 40f, 2.6f, ink)
            c.paintLine64(tid, gx - 0.5f, 14f, gx - 0.5f, 40f, 1.0f, hi)
        }
        // Lower ash drawer & brass latch handle
        c.paintRect64(tid, 14f, 48f, 50f, 57f, 1.5f, ink)
        c.paintRect64(tid, 16f, 50f, 48f, 55f, 1.0f, mid)
        c.paintCircle64(tid, 32f, 52.5f, 2.2f, 0xFFC89E44.toInt())
        c.paintRect64(tid, 51f, 24f, 57f, 32f, 1.0f, 0xFFC89E44.toInt())
    }

    private fun paintBuiltLockerFront(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF1D232A.toInt()
        val dark = 0xFF3A444F.toInt()
        val mid = 0xFF566574.toInt()
        val hi = 0xFF7D8E9F.toInt()
        val accent = 0xFF34D399.toInt()
        c.fillCelBands(tid, dark, mid, hi, 2007, period = 7)
        c.fillHeightBands(tid, 2007, period = 7, base = 0.50f, amp = 0.05f)
        c.paintBevel64(tid, 3, hi, ink)
        // Twin locker door seam
        c.paintLine64(tid, 32f, 4f, 32f, 60f, 2.4f, ink)
        c.paintLine64(tid, 34f, 5f, 34f, 59f, 1.2f, hi)
        // Louver vents on both doors
        for (y in floatArrayOf(11f, 16f, 21f)) {
            c.paintLine64(tid, 10f, y, 25f, y, 2.0f, ink)
            c.paintLine64(tid, 39f, y, 54f, y, 2.0f, ink)
        }
        // Steel padlock hasp + emerald survivor stencil mark
        c.paintRect64(tid, 25f, 30f, 39f, 38f, 1.5f, ink)
        c.paintRect64(tid, 27f, 32f, 37f, 36f, 1.0f, 0xFFC89E44.toInt())
        c.paintRect64(tid, 10f, 44f, 22f, 49f, 0.8f, accent)
        c.paintHeightRect64(tid, 25f, 30f, 39f, 38f, 1.5f, 0.82f)
    }

    private fun paintCddaBookshelfFront(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF231810.toInt()
        val woodDark = 0xFF533620.toInt()
        val woodMid = 0xFF7D5233.toInt()
        val woodHi = 0xFFA6734B.toInt()
        val recess = 0xFF221B17.toInt()
        c.fillCelBands(tid, woodDark, woodMid, woodHi, 2008, period = 8)
        c.fillHeightBands(tid, 2008, period = 8, base = 0.50f, amp = 0.05f)
        // Three recessed shelf cavities filled with colorful manuals & binders
        val bookColors = intArrayOf(
            0xFFB83A32.toInt(), 0xFF2B6E52.toInt(), 0xFF3B6B9A.toInt(),
            0xFFC89E44.toInt(), 0xFF7C4D8C.toInt(), 0xFFD2C7B4.toInt(),
        )
        val shelfYs = listOf(6f to 21f, 25f to 40f, 44f to 58f)
        shelfYs.forEachIndexed { rowIdx, (y0, y1) ->
            c.paintRect64(tid, 5f, y0, 59f, y1, 1.0f, recess)
            c.paintHeightRect64(tid, 5f, y0, 59f, y1, 1.0f, 0.34f)
            var bx = 7f
            var bi = rowIdx * 3
            while (bx < 54f) {
                val bw = 5f + (bi % 3) * 1.6f
                val bh = (y1 - y0) - 2f - (bi % 2) * 2.5f
                val col = bookColors[bi % bookColors.size]
                c.paintRect64(tid, bx, y1 - bh, (bx + bw).coerceAtMost(57f), y1 - 0.8f, 0.8f, col)
                c.paintLine64(tid, bx + 1.2f, y1 - bh + 2f, (bx + bw - 1f).coerceAtMost(56f), y1 - bh + 2f, 1.1f, 0xFFF1ECE1.toInt())
                c.paintLine64(tid, bx, y1 - bh, bx, y1, 1.0f, ink)
                bx += bw + 1.2f
                bi++
            }
            c.paintLine64(tid, 4f, y1, 60f, y1, 2.2f, woodHi)
        }
        c.paintBevel64(tid, 3, woodHi, ink)
    }

    private fun paintWorkbenchTop(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF231911.toInt()
        val woodDark = 0xFF5E4124.toInt()
        val woodMid = 0xFF8C6239.toInt()
        val woodHi = 0xFFB88856.toInt()
        val blueprintBlue = 0xFF0E4F6E.toInt()
        val blueprintLine = 0xFF38BDF8.toInt()
        val steel = 0xFF566270.toInt()
        val steelHi = 0xFF94A3B8.toInt()
        c.fillCelBands(tid, woodDark, woodMid, woodHi, 2009, period = 7)
        c.fillHeightBands(tid, 2009, period = 7, base = 0.50f, amp = 0.05f)
        c.paintBevel64(tid, 3, woodHi, ink)
        // Pinned cyan blueprint schematic sheet
        c.paintRect64(tid, 8f, 9f, 38f, 34f, 1.5f, ink)
        c.paintRect64(tid, 10f, 11f, 36f, 32f, 1.0f, blueprintBlue)
        c.paintLine64(tid, 13f, 16f, 33f, 16f, 1.2f, blueprintLine)
        c.paintLine64(tid, 13f, 22f, 30f, 22f, 1.2f, blueprintLine)
        c.paintLine64(tid, 18f, 14f, 18f, 29f, 1.2f, blueprintLine)
        // Mounted corner steel vise + laid-out wrench
        c.paintRect64(tid, 43f, 7f, 57f, 22f, 1.5f, ink)
        c.paintRect64(tid, 45f, 9f, 55f, 20f, 1.0f, steel)
        c.paintLine64(tid, 46f, 11f, 54f, 11f, 1.4f, steelHi)
        c.paintLine64(tid, 14f, 47f, 46f, 44f, 4.4f, ink)
        c.paintLine64(tid, 14f, 47f, 46f, 44f, 2.2f, steelHi)
        c.paintHeightRect64(tid, 43f, 7f, 57f, 22f, 1.5f, 0.82f)
    }

    private fun paintWorkbenchSide(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF231911.toInt()
        val woodDark = 0xFF5E4124.toInt()
        val woodMid = 0xFF8C6239.toInt()
        val woodHi = 0xFFB88856.toInt()
        val steel = 0xFF4F5C6A.toInt()
        c.fillCelBands(tid, woodDark, woodMid, woodHi, 2010, period = 8)
        c.fillHeightBands(tid, 2010, period = 8, base = 0.48f, amp = 0.05f)
        // Heavy benchtop apron + tool drawer
        c.paintRect64(tid, 4f, 12f, 60f, 30f, 1.5f, ink)
        c.paintRect64(tid, 6f, 14f, 58f, 28f, 1.0f, woodMid)
        c.paintRect64(tid, 26f, 19f, 38f, 23f, 1.0f, steel)
        c.paintBevel64(tid, 2, woodHi, ink)
    }

    private fun paintReinforcedDoor(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF1F1711.toInt()
        val woodDark = 0xFF4D3827.toInt()
        val woodMid = 0xFF6E513A.toInt()
        val woodHi = 0xFF947052.toInt()
        val steelDark = 0xFF2C343E.toInt()
        val steelMid = 0xFF4E5B6B.toInt()
        val steelHi = 0xFF8191A4.toInt()
        c.fillCelBands(tid, woodDark, woodMid, woodHi, 2011, period = 7)
        c.fillHeightBands(tid, 2011, period = 7, base = 0.48f, amp = 0.05f)
        // Vertical heavy timber planks
        for (x in floatArrayOf(16f, 32f, 48f)) {
            c.paintLine64(tid, x, 2f, x, 62f, 2.0f, ink)
        }
        // Twin horizontal riveted steel reinforcement bands + diagonal brace
        for (y in floatArrayOf(12f, 48f)) {
            c.paintRect64(tid, 2f, y - 4f, 62f, y + 4f, 1.4f, ink)
            c.paintRect64(tid, 3f, y - 3f, 61f, y + 3f, 1.0f, steelMid)
            c.paintLine64(tid, 4f, y - 2f, 60f, y - 2f, 1.2f, steelHi)
            c.paintHeightRect64(tid, 3f, y - 3f, 61f, y + 3f, 1.0f, 0.80f)
            for (rx in floatArrayOf(9f, 24f, 40f, 55f)) {
                c.paintCircle64(tid, rx, y, 1.6f, steelDark)
            }
        }
        // Reinforced peep-slit + brass bolt latch plate
        c.paintRect64(tid, 20f, 20f, 44f, 27f, 1.5f, ink)
        c.paintRect64(tid, 22f, 22f, 42f, 25f, 0.8f, 0xFF1A2028.toInt())
        c.paintRect64(tid, 46f, 30f, 58f, 38f, 1.4f, ink)
        c.paintRect64(tid, 48f, 32f, 56f, 36f, 0.8f, 0xFFC89E44.toInt())
        c.paintBevel64(tid, 3, steelHi, ink)
    }

    private fun paintSpikeTrap(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF1F1812.toInt()
        val woodDark = 0xFF4D3421.toInt()
        val woodMid = 0xFF7A563C.toInt()
        val steel = 0xFF8B99A8.toInt()
        val steelHi = 0xFFE2E8F0.toInt()
        c.fillCelBands(tid, woodDark, woodMid, 0xFF9C724E.toInt(), 2012, period = 7)
        c.fillHeightBands(tid, 2012, period = 7, base = 0.40f, amp = 0.05f)
        c.paintRect64(tid, 6f, 6f, 58f, 58f, 1.5f, 0xFF2A211B.toInt())
        // Sharpened metal-tipped stakes arranged across pit frame
        for (sy in floatArrayOf(18f, 36f, 52f)) {
            for (sx in floatArrayOf(16f, 32f, 48f)) {
                c.paintCircle64(tid, sx, sy, 5.2f, ink)
                c.paintCircle64(tid, sx, sy, 3.6f, steel)
                c.paintCircle64(tid, sx - 1.0f, sy - 1.0f, 1.6f, steelHi)
                c.paintHeightDome64(tid, sx, sy, 4.5f, 0.55f, 0.92f)
            }
        }
        c.paintBevel64(tid, 3, woodMid, ink)
    }

    private fun paintSandbagWall(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF2B271D.toInt()
        val bagDark = 0xFF6E6549.toInt()
        val bagMid = 0xFF9C8F68.toInt()
        val bagHi = 0xFFC2B58C.toInt()
        c.clearTile(tid, ink)
        c.clearHeightTile(tid, 0.30f)
        // Four staggered rows of plump tied burlap sandbags
        for (row in 0 until 4) {
            val y0 = row * 16f + 1.5f
            val y1 = y0 + 13f
            val offset = if (row % 2 == 0) 0f else 15f
            for (col in -1..2) {
                val x0 = (col * 31f + offset + 1.5f).coerceIn(1f, 62f)
                val x1 = (col * 31f + offset + 29.5f).coerceIn(1f, 62f)
                if (x1 - x0 < 5f) continue
                val shade = if ((row + col) % 2 == 0) bagMid else lerpColor(bagMid, bagDark, 0.18f)
                c.paintRect64(tid, x0, y0, x1, y1, 3.0f, shade)
                c.paintLine64(tid, x0 + 3f, y0 + 2.2f, x1 - 3f, y0 + 2.2f, 1.8f, bagHi)
                c.paintLine64(tid, x0 + 2f, y1 - 1.8f, x1 - 2f, y1 - 1.8f, 1.4f, bagDark)
                c.paintHeightRect64(tid, x0, y0, x1, y1, 3.0f, 0.82f)
                // Seam stitch pinch near bag end
                if (x1 - x0 > 14f) {
                    c.paintLine64(tid, x0 + 4f, y0 + 3f, x0 + 4f, y1 - 3f, 1.2f, ink)
                }
            }
        }
    }
}
