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
        paintFarmLoam(c, CddaTileId.FARM_LOAM)
        paintCropRow(c, CddaTileId.CROP_ROW)
        paintPastureTurf(c, CddaTileId.PASTURE_TURF)
        paintSwampMud(c, CddaTileId.SWAMP_MUD)
        paintSwampReeds(c, CddaTileId.SWAMP_REEDS)
        paintBarnPlank(c, CddaTileId.BARN_PLANK)
        paintBridgeDeck(c, CddaTileId.BRIDGE_DECK)
        paintForageBush(c, CddaTileId.FORAGE_BUSH_FULL, bare = false)
        paintForageBush(c, CddaTileId.FORAGE_BUSH_BARE, bare = true)
        paintWildGrassTuft(c, CddaTileId.WILD_GRASS_TUFT)
        paintSecuritySafe(c, CddaTileId.SECURITY_SAFE)
        paintReinforcedFrame(c, CddaTileId.REINFORCED_FRAME)
        paintSnareTrap(c, CddaTileId.SNARE_TRAP)
        paintCampfire(c, CddaTileId.CAMPFIRE)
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

    private fun paintFarmLoam(c: AtlasCanvas, tid: Int) {
        val furrow = 0xFF3A281A.toInt()
        val mid = 0xFF5B412C.toInt()
        val hi = 0xFF7D5C40.toInt()
        c.fillCelBands(tid, furrow, mid, hi, 1120, period = 6)
        c.clearHeightTile(tid, 0.44f)
        // Tilled plowed soil furrows
        for (fy in floatArrayOf(8f, 24f, 40f, 56f)) {
            c.paintRect64(tid, 0f, fy - 3f, 63f, fy + 2f, 0.5f, furrow)
            c.paintLine64(tid, 0f, fy + 4f, 63f, fy + 4f, 1.8f, hi)
            c.paintHeightLine64(tid, 0f, fy, 63f, fy, 3.0f, 0.18f)
            c.paintHeightLine64(tid, 0f, fy + 6f, 63f, fy + 6f, 3.0f, 0.72f)
        }
        val r = Random(1121)
        for (i in 0 until 24) {
            val px = r.nextFloat() * 58f + 2f
            val py = r.nextFloat() * 58f + 2f
            c.paintRect64(tid, px, py, px + 2.4f, py + 1.8f, 0.6f, if (i % 3 == 0) 0xFF9C8464.toInt() else furrow)
        }
    }

    private fun paintCropRow(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0f)
        val stemDark = 0xFF6B6E2A.toInt()
        val stemMid = 0xFF9CA341.toInt()
        val grainMid = 0xFFC9A64D.toInt()
        val grainHi = 0xFFEBD27A.toInt()
        val ink = 0xFF2B2C1B.toInt()
        val stalks = floatArrayOf(10f, 18f, 26f, 35f, 43f, 52f)
        val r = Random(1122)
        for ((idx, bx) in stalks.withIndex()) {
            val lean = (r.nextFloat() - 0.5f) * 8f
            val topY = 12f + (idx % 3) * 5f
            c.paintLine64(tid, bx, 63f, bx + lean, topY + 12f, 3.4f, ink)
            c.paintLine64(tid, bx, 63f, bx + lean, topY + 12f, 2.0f, if (idx % 2 == 0) stemMid else stemDark)
            // Seed head cluster
            val hx = bx + lean
            c.paintRect64(tid, hx - 3.0f, topY, hx + 3.0f, topY + 14f, 2.0f, ink)
            c.paintRect64(tid, hx - 2.0f, topY + 1f, hx + 2.0f, topY + 13f, 1.5f, grainMid)
            c.paintLine64(tid, hx - 0.8f, topY + 2f, hx - 0.8f, topY + 10f, 1.2f, grainHi)
            c.paintHeightLine64(tid, bx, 63f, hx, topY, 2.8f, 0.78f)
        }
    }

    private fun paintPastureTurf(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF6E713A.toInt()
        val mid = 0xFF8B8E4F.toInt()
        val hi = 0xFFB5B26B.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1123, period = 7)
        c.fillHeightBands(tid, 1123, period = 7, base = 0.50f, amp = 0.08f)
        val r = Random(1124)
        for (i in 0 until 26) {
            val px = r.nextFloat() * 58f + 2f
            val py = r.nextFloat() * 56f + 4f
            c.paintLine64(tid, px, py, px + (r.nextFloat() - 0.5f) * 4f, py - 4.5f, 1.4f, if (i % 2 == 0) hi else dark)
        }
        // Sparse sunlit clover / straw flecks
        for (i in 0 until 8) {
            val fx = r.nextFloat() * 54f + 4f
            val fy = r.nextFloat() * 54f + 4f
            c.paintCircle64(tid, fx, fy, 1.8f, 0xFFD9CFA3.toInt())
        }
    }

    private fun paintSwampMud(c: AtlasCanvas, tid: Int) {
        val deep = 0xFF282B23.toInt()
        val mid = 0xFF3E4237.toInt()
        val moss = 0xFF535E42.toInt()
        val sheen = 0xFF67786E.toInt()
        c.fillCelBands(tid, deep, mid, moss, 1125, period = 7)
        c.fillHeightBands(tid, 1125, period = 7, base = 0.36f, amp = 0.09f)
        val r = Random(1126)
        // Damp olive-slate mud puddles
        for (i in 0 until 5) {
            val px = r.nextFloat() * 44f + 10f
            val py = r.nextFloat() * 44f + 10f
            val rad = 5f + r.nextFloat() * 5f
            c.paintCircle64(tid, px, py, rad, deep)
            c.paintCircle64(tid, px, py, rad - 1.4f, sheen)
            c.paintHeightDome64(tid, px, py, rad, 0.24f, 0.14f)
        }
    }

    private fun paintSwampReeds(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0f)
        val ink = 0xFF1F241A.toInt()
        val bladeDark = 0xFF435232.toInt()
        val bladeMid = 0xFF6B7D48.toInt()
        val headDark = 0xFF4A311E.toInt()
        val headHi = 0xFF7D5333.toInt()
        val stalks = listOf(14f to 20f, 24f to 10f, 34f to 16f, 44f to 8f, 52f to 24f)
        for ((idx, pair) in stalks.withIndex()) {
            val (bx, topY) = pair
            val lean = if (idx % 2 == 0) -3f else 3f
            c.paintLine64(tid, bx, 63f, bx + lean, topY, 3.6f, ink)
            c.paintLine64(tid, bx, 63f, bx + lean, topY, 2.0f, if (idx % 2 == 0) bladeMid else bladeDark)
            if (idx == 1 || idx == 3) {
                val hx = bx + lean
                c.paintRect64(tid, hx - 3.6f, topY + 4f, hx + 3.6f, topY + 18f, 3.0f, ink)
                c.paintRect64(tid, hx - 2.4f, topY + 5f, hx + 2.4f, topY + 17f, 2.0f, headDark)
                c.paintLine64(tid, hx - 0.9f, topY + 6f, hx - 0.9f, topY + 15f, 1.1f, headHi)
            }
            c.paintHeightLine64(tid, bx, 63f, bx + lean, topY, 2.6f, 0.78f)
        }
    }

    private fun paintBarnPlank(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF331815.toInt()
        val dark = 0xFF662B25.toInt()
        val mid = 0xFF8A3E36.toInt()
        val hi = 0xFFB0584E.toInt()
        c.clearTile(tid, ink)
        c.clearHeightTile(tid, 0.30f)
        // Vertical weathered red barn siding planks
        for (col in 0 until 4) {
            val x0 = col * 16f + 1.5f
            val x1 = x0 + 13f
            c.paintRect64(tid, x0, 0f, x1, 63f, 0.5f, if (col % 2 == 0) mid else lerpColor(mid, dark, 0.25f))
            c.paintLine64(tid, x0 + 2f, 2f, x0 + 2f, 61f, 1.1f, hi)
            c.paintLine64(tid, x1 - 1.5f, 2f, x1 - 1.5f, 61f, 1.0f, dark)
            c.paintHeightRect64(tid, x0, 0f, x1, 63f, 0.5f, 0.76f)
        }
        // Subtle nail heads along top/bottom rail
        for (col in 0 until 4) {
            val cx = col * 16f + 8f
            c.paintCircle64(tid, cx, 10f, 1.3f, 0xFF282F38.toInt())
            c.paintCircle64(tid, cx, 54f, 1.3f, 0xFF282F38.toInt())
        }
    }

    private fun paintBridgeDeck(c: AtlasCanvas, tid: Int) {
        val ink = 0xFF24201C.toInt()
        val woodDark = 0xFF4F4133.toInt()
        val woodMid = 0xFF6F5D48.toInt()
        val woodHi = 0xFF968065.toInt()
        val bolt = 0xFF2B313B.toInt()
        c.clearTile(tid, ink)
        c.clearHeightTile(tid, 0.34f)
        for (row in 0 until 4) {
            val y0 = row * 16f + 1.5f
            val y1 = y0 + 13f
            c.paintRect64(tid, 1f, y0, 62f, y1, 0.8f, if (row % 2 == 0) woodMid else lerpColor(woodMid, woodDark, 0.22f))
            c.paintLine64(tid, 3f, y0 + 2f, 60f, y0 + 2f, 1.2f, woodHi)
            c.paintCircle64(tid, 8f, y0 + 6.5f, 1.5f, bolt)
            c.paintCircle64(tid, 56f, y0 + 6.5f, 1.5f, bolt)
            c.paintHeightRect64(tid, 1f, y0, 62f, y1, 0.8f, 0.78f)
        }
        // Iron tie straps down the edges
        c.paintRect64(tid, 5f, 0f, 11f, 63f, 0.4f, 0xFF3E4550.toInt())
        c.paintRect64(tid, 53f, 0f, 59f, 63f, 0.4f, 0xFF3E4550.toInt())
    }

    private fun paintForageBush(c: AtlasCanvas, tid: Int, bare: Boolean) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0f)
        val ink = 0xFF1F231A.toInt()
        val twigDark = 0xFF4A3623.toInt()
        val twigMid = 0xFF755739.toInt()
        val twigHi = 0xFF9C7B56.toInt()

        // Branching woody shrub skeleton anchored at bottom center
        val branches = listOf(
            arrayOf(32f, 63f, 16f, 34f),
            arrayOf(32f, 63f, 32f, 22f),
            arrayOf(32f, 63f, 48f, 35f),
            arrayOf(24f, 49f, 11f, 44f),
            arrayOf(39f, 48f, 53f, 45f),
            arrayOf(32f, 42f, 21f, 26f),
            arrayOf(32f, 41f, 44f, 27f),
        )
        for ((x0, y0, x1, y1) in branches) {
            c.paintLine64(tid, x0, y0, x1, y1, 4.4f, ink)
            c.paintLine64(tid, x0, y0, x1, y1, 2.4f, twigMid)
            c.paintLine64(tid, x0, y0, (x0 + x1) * 0.6f, (y0 + y1) * 0.6f, 1.0f, twigHi)
            c.paintHeightLine64(tid, x0, y0, x1, y1, 2.5f, 0.66f)
        }

        val leafDark = 0xFF2D4522.toInt()
        val leafMid = 0xFF4F733A.toInt()
        val leafHi = 0xFF7CA658.toInt()

        if (bare) {
            // Bare recovering state: only a few small dull leaves left on tips so players know it regrows
            val tinyLeaves = listOf(16f to 34f, 32f to 22f, 48f to 35f, 23f to 28f)
            for ((lx, ly) in tinyLeaves) {
                c.paintCircle64(tid, lx, ly, 4.6f, ink)
                c.paintCircle64(tid, lx, ly, 3.4f, leafDark)
                c.paintCircle64(tid, lx - 0.8f, ly - 0.8f, 1.7f, leafMid)
            }
            return
        }

        // Mature leafy cel-shaded canopy clusters
        val lobes = listOf(
            Triple(18f, 42f, 12.5f),
            Triple(46f, 42f, 12.5f),
            Triple(32f, 40f, 14.5f),
            Triple(22f, 29f, 11.5f),
            Triple(42f, 29f, 11.5f),
            Triple(32f, 22f, 11.5f),
        )
        for ((lx, ly, r) in lobes) {
            c.paintCircle64(tid, lx, ly, r + 1.6f, ink)
        }
        for ((lx, ly, r) in lobes) {
            c.paintCircle64(tid, lx, ly, r, leafDark)
            c.paintCircle64(tid, lx - 0.8f, ly - 1.2f, r * 0.82f, leafMid)
            c.paintCircle64(tid, lx - 2.6f, ly - 3.2f, r * 0.42f, leafHi)
            c.paintHeightDome64(tid, lx, ly, r, 0.50f, 0.86f)
        }

        // Crisp wild red/crimson berry clusters with warm highlights
        val berries = listOf(
            18f to 38f, 26f to 27f, 35f to 21f, 42f to 31f,
            48f to 42f, 33f to 43f, 23f to 46f, 38f to 38f,
        )
        for ((bx, by) in berries) {
            c.paintCircle64(tid, bx, by, 3.4f, ink)
            c.paintCircle64(tid, bx, by, 2.3f, 0xFFB83246.toInt())
            c.paintCircle64(tid, bx - 0.7f, by - 0.7f, 0.9f, 0xFFFCA5A5.toInt())
        }
        // Subtle darker woody anchor base
        c.paintRect64(tid, 28f, 56f, 36f, 63f, 1.0f, twigDark)
    }

    private fun paintWildGrassTuft(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0f)
        val ink = 0xFF282F1E.toInt()
        val dark = 0xFF5D6B33.toInt()
        val mid = 0xFF839148.toInt()
        val hi = 0xFFB8BF6B.toInt()
        val r = Random(1128)
        for (i in 0 until 9) {
            val bx = 8f + i * 5.8f
            val lean = (r.nextFloat() - 0.5f) * 14f
            val bh = 22f + r.nextFloat() * 24f
            c.paintLine64(tid, bx, 63f, bx + lean, 63f - bh, 3.0f, ink)
            c.paintLine64(tid, bx, 63f, bx + lean, 63f - bh, 1.8f, if (i % 2 == 0) mid else dark)
            c.paintLine64(tid, bx + lean * 0.55f, 63f - bh * 0.55f, bx + lean, 63f - bh, 1.2f, hi)
            c.paintHeightLine64(tid, bx, 63f, bx + lean, 63f - bh, 2.0f, 0.72f)
        }
    }

    private fun paintSecuritySafe(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF232931.toInt()
        val mid = 0xFF39424E.toInt()
        val hi = 0xFF566374.toInt()
        val brassDark = 0xFF7B5C21.toInt()
        val brassMid = 0xFFC89E44.toInt()
        val brassHi = 0xFFF2D680.toInt()
        c.fillCelBands(tid, dark, mid, hi, 1131, period = 8)
        c.fillHeightBands(tid, 1131, period = 8, base = 0.50f, amp = 0.04f)
        c.paintBevel64(tid, 2, hi, dark)
        // Recessed heavy vault door seam
        c.paintRect64(tid, 8f, 8f, 56f, 56f, 2.0f, dark)
        c.paintRect64(tid, 10f, 10f, 54f, 54f, 1.0f, hi)
        // Steel hinges on left edge
        c.paintRect64(tid, 7f, 15f, 13f, 22f, 1.0f, brassDark)
        c.paintRect64(tid, 7f, 42f, 13f, 49f, 1.0f, brassDark)
        // Brass dial wheel + handle spokes
        c.paintCircle64(tid, 34f, 32f, 11.5f, dark)
        c.paintCircle64(tid, 34f, 32f, 9.8f, brassDark)
        c.paintCircle64(tid, 34f, 32f, 8.2f, brassMid)
        c.paintCircle64(tid, 34f, 32f, 4.0f, dark)
        c.paintCircle64(tid, 33.2f, 31.2f, 2.0f, brassHi)
        c.paintHeightDome64(tid, 34f, 32f, 10f, 0.55f, 0.88f)
        // Diagonal glint ticks on dial
        c.paintLine64(tid, 34f, 22f, 34f, 42f, 1.4f, brassHi)
        c.paintLine64(tid, 24f, 32f, 44f, 32f, 1.4f, brassHi)
        // Lever bar beside dial
        c.paintLine64(tid, 49f, 26f, 49f, 38f, 3.0f, dark)
        c.paintLine64(tid, 49f, 26f, 49f, 38f, 1.6f, brassHi)
        // Corner bolts
        for ((bx, by) in listOf(12f to 12f, 52f to 12f, 12f to 52f, 52f to 52f)) {
            c.paintCircle64(tid, bx, by, 2.2f, dark)
            c.paintCircle64(tid, bx - 0.5f, by - 0.5f, 1.0f, hi)
        }
    }

    private fun paintReinforcedFrame(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF282F38.toInt()
        val mid = 0xFF454E59.toInt()
        val hi = 0xFF6B7785.toInt()
        val weld = 0xFFEA8C55.toInt()
        val plateDark = 0xFF1E242B.toInt()
        c.fillCelBands(tid, plateDark, dark, mid, 1132, period = 7)
        c.fillHeightBands(tid, 1132, period = 7, base = 0.42f, amp = 0.05f)
        // Diagonal cross-bracing steel struts
        c.paintLine64(tid, 4f, 4f, 60f, 60f, 11.0f, dark)
        c.paintLine64(tid, 4f, 4f, 60f, 60f, 7.2f, mid)
        c.paintLine64(tid, 4f, 3f, 59f, 58f, 1.6f, hi)
        c.paintLine64(tid, 60f, 4f, 4f, 60f, 11.0f, dark)
        c.paintLine64(tid, 60f, 4f, 4f, 60f, 7.2f, mid)
        c.paintLine64(tid, 60f, 3f, 5f, 58f, 1.6f, hi)
        // Outer welded girder border
        c.paintBevel64(tid, 4, hi, dark)
        c.paintRect64(tid, 2f, 2f, 62f, 62f, 2.0f, mid)
        // Center gusset plate with warm weld corners & bolts
        c.paintHeightRect64(tid, 22f, 22f, 42f, 42f, 1.5f, 0.72f)
        c.paintRect64(tid, 22f, 22f, 42f, 42f, 2.2f, weld)
        c.paintCircle64(tid, 32f, 32f, 9.0f, dark)
        c.paintCircle64(tid, 32f, 32f, 7.2f, mid)
        for ((bx, by) in listOf(7f to 7f, 57f to 7f, 7f to 57f, 57f to 57f, 32f to 32f)) {
            c.paintCircle64(tid, bx, by, 2.6f, dark)
            c.paintCircle64(tid, bx - 0.6f, by - 0.6f, 1.2f, hi)
        }
    }

    private fun paintSnareTrap(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0f)
        val ink = 0xFF1F242B.toInt()
        val steel = 0xFF7A8591.toInt()
        val hi = 0xFFD9E3EE.toInt()
        val warn = 0xFFA78BFA.toInt()
        // Low ground-level wire loop + toothed jaws + trip pin
        c.paintLine64(tid, 6f, 58f, 58f, 58f, 6.0f, ink)
        c.paintLine64(tid, 8f, 58f, 56f, 58f, 3.6f, steel)
        c.paintLine64(tid, 10f, 56f, 54f, 56f, 1.4f, hi)
        // Left & right raised jaw spikes
        for (tx in floatArrayOf(12f, 20f, 28f, 36f, 44f, 52f)) {
            c.paintLine64(tid, tx, 56f, tx, 45f, 3.2f, ink)
            c.paintLine64(tid, tx, 56f, tx, 46f, 1.8f, steel)
            c.paintLine64(tid, tx, 48f, tx, 45f, 1.2f, hi)
        }
        // Tension spring coils & purple alarm wire arc
        c.paintCircle64(tid, 32f, 53f, 8.0f, ink)
        c.paintCircle64(tid, 32f, 53f, 5.5f, warn)
        c.paintLine64(tid, 14f, 44f, 32f, 31f, 2.8f, ink)
        c.paintLine64(tid, 32f, 31f, 50f, 44f, 2.8f, ink)
        c.paintLine64(tid, 14f, 44f, 32f, 31f, 1.5f, warn)
        c.paintLine64(tid, 32f, 31f, 50f, 44f, 1.5f, warn)
        c.paintHeightLine64(tid, 10f, 56f, 54f, 56f, 4.0f, 0.70f)
    }

    private fun paintCampfire(c: AtlasCanvas, tid: Int) {
        c.clearTile(tid, 0)
        c.clearHeightTile(tid, 0f)
        val ink = 0xFF1F242B.toInt()
        val woodDark = 0xFF3E2918.toInt()
        val woodMid = 0xFF6B4728.toInt()
        val stoneDark = 0xFF474E56.toInt()
        val stoneMid = 0xFF7B838C.toInt()
        val stoneHi = 0xFFAAB2BC.toInt()
        val flameOuter = 0xFFD9531E.toInt()
        val flameMid = 0xFFF59E0B.toInt()
        val flameCore = 0xFFFDE68A.toInt()
        // Outer cel-shaded flame plumes
        c.paintLine64(tid, 32f, 46f, 32f, 16f, 16.0f, ink)
        c.paintLine64(tid, 22f, 46f, 25f, 25f, 10.5f, ink)
        c.paintLine64(tid, 42f, 46f, 39f, 24f, 10.5f, ink)
        c.paintLine64(tid, 32f, 46f, 32f, 18f, 12.6f, flameOuter)
        c.paintLine64(tid, 23f, 46f, 25f, 27f, 7.6f, flameOuter)
        c.paintLine64(tid, 41f, 46f, 39f, 26f, 7.6f, flameOuter)
        c.paintLine64(tid, 32f, 47f, 32f, 24f, 8.6f, flameMid)
        c.paintLine64(tid, 26f, 47f, 28f, 32f, 4.6f, flameMid)
        c.paintLine64(tid, 38f, 47f, 36f, 31f, 4.6f, flameMid)
        c.paintCircle64(tid, 32f, 42f, 6.2f, flameCore)
        c.paintLine64(tid, 32f, 42f, 32f, 30f, 4.0f, flameCore)
        // Crossed charred logs
        c.paintLine64(tid, 12f, 52f, 52f, 44f, 8.5f, ink)
        c.paintLine64(tid, 12f, 44f, 52f, 52f, 8.5f, ink)
        c.paintLine64(tid, 14f, 51f, 50f, 45f, 5.2f, woodDark)
        c.paintLine64(tid, 14f, 45f, 50f, 51f, 5.2f, woodMid)
        // Low ring of fire-pit stones
        for ((sx, sy) in listOf(11f to 54f, 21f to 57f, 32f to 58f, 43f to 57f, 53f to 54f)) {
            c.paintCircle64(tid, sx, sy, 5.8f, ink)
            c.paintCircle64(tid, sx, sy, 4.4f, stoneDark)
            c.paintCircle64(tid, sx - 0.8f, sy - 0.8f, 3.0f, stoneMid)
            c.paintCircle64(tid, sx - 1.5f, sy - 1.5f, 1.3f, stoneHi)
            c.paintHeightDome64(tid, sx, sy, 4.4f, 0.42f, 0.78f)
        }
    }
}
