package com.example.game.render

import com.example.game.core.TileId
import com.example.game.render.AtlasPainter.T
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.lerpColor
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintGrassSide64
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
import com.example.game.render.AtlasPainter.paintMetalBlock64
import com.example.game.render.AtlasPainter.paintOre64
import com.example.game.render.AtlasPainter.paintPlanks64
import com.example.game.render.AtlasPainter.paintPoly64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.AtlasPainter.paintStone64
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Extended high-resolution (64x64) cel-shaded atlas tiles: saplings, portal/dragon/workbench,
 * mob swatches, overworld natural blocks, tree sets, furnace/fire, deepslate ores, cactus,
 * cutout flora, and classic utility blocks.
 */
internal object ProceduralAtlasExtraTiles {
    fun paint(c: AtlasCanvas) {
        // Saplings (oak, spruce, jungle)
        paintSapling(c, TileId.SAPLING_OAK, 0xFF6B4728.toInt(), 0xFF15803D.toInt(), 0xFF4ADE80.toInt())
        paintSapling(c, TileId.SAPLING_SPRUCE, 0xFF52351C.toInt(), 0xFF14532D.toInt(), 0xFF22A055.toInt(), conifer = true)
        paintSapling(c, TileId.SAPLING_JUNGLE, 0xFF704B2D.toInt(), 0xFF3F6E24.toInt(), 0xFF84CC16.toInt())

        // End Portal Frame, Swirling Vortex & Dragon Egg
        c.fillCelBands(TileId.PORTAL_FRAME, 0xFF13282C.toInt(), 0xFF1E3A3F.toInt(), 0xFF2C565C.toInt(), 1320)
        c.fillHeightBands(TileId.PORTAL_FRAME, 1320, period = 4, base = 0.50f, amp = 0.08f)
        c.paintBevel64(TileId.PORTAL_FRAME, 0xFF2DD4BF.toInt(), 0xFF0F2024.toInt(), 4)
        c.paintRect64(TileId.PORTAL_FRAME, 9f, 9f, 55f, 55f, 3f, 0xFFE3E0A8.toInt())
        c.paintHeightRect64(TileId.PORTAL_FRAME, 9f, 9f, 55f, 55f, 3f, 0.78f)
        c.paintRect64(TileId.PORTAL_FRAME, 13f, 13f, 51f, 51f, 2f, 0xFF1E3A3F.toInt())
        c.paintHeightRect64(TileId.PORTAL_FRAME, 13f, 13f, 51f, 51f, 2f, 0.30f)
        c.paintCircle64(TileId.PORTAL_FRAME, 32f, 32f, 10.5f, 0xFF0F766E.toInt())
        c.paintCircle64(TileId.PORTAL_FRAME, 32f, 32f, 8.0f, 0xFF34D399.toInt())
        c.paintCircle64(TileId.PORTAL_FRAME, 29f, 29f, 3.2f, 0xFFA7F3D0.toInt())
        c.paintHeightDome64(TileId.PORTAL_FRAME, 32f, 32f, 10.5f, 0.30f, 0.94f)

        // Swirling End Portal Vortex
        for (y in 0 until T) for (x in 0 until T) {
            val dx = (x + 0.5f) - 32f
            val dy = (y + 0.5f) - 32f
            val r = sqrt(dx * dx + dy * dy)
            val ang = kotlin.math.atan2(dy, dx)
            val spiral = sin(r * 0.42f + ang * 3f)
            val col = when {
                r < 7.5f -> 0xFFF5D0FE.toInt()
                spiral > 0.45f -> 0xEEC084FC.toInt()
                spiral < -0.35f -> 0xEE38BDF8.toInt()
                else -> 0xDD1E0836.toInt()
            }
            c.setPx64(TileId.PORTAL_VORTEX, x, y, col)
            c.setHeight64(TileId.PORTAL_VORTEX, x, y, 0.50f + spiral * 0.14f + if (r < 7.5f) 0.14f else 0f)
        }

        // Dragon Egg (faceted obsidian-violet scales)
        c.fillCelBands(TileId.DRAGON_EGG, 0xFF0E071B.toInt(), 0xFF190C2B.toInt(), 0xFF2E1650.toInt(), 1322)
        c.fillHeightBands(TileId.DRAGON_EGG, 1322, period = 5, base = 0.46f, amp = 0.12f)
        c.paintBevel64(TileId.DRAGON_EGG, 0xFFC084FC.toInt(), 0xFF090412.toInt(), 3)
        for ((px, py, pcol) in listOf(
            Triple(18f, 22f, 0xFFE879F9.toInt()),
            Triple(44f, 20f, 0xFFA78BFA.toInt()),
            Triple(31f, 36f, 0xFFC084FC.toInt()),
            Triple(19f, 46f, 0xFFA78BFA.toInt()),
            Triple(45f, 45f, 0xFFE879F9.toInt()),
        )) {
            c.paintCircle64(TileId.DRAGON_EGG, px, py, 3.6f, pcol)
            c.paintCircle64(TileId.DRAGON_EGG, px - 1f, py - 1f, 1.4f, 0xFFFDF4FF.toInt())
            c.paintHeightDome64(TileId.DRAGON_EGG, px, py, 4.2f, 0.46f, 0.90f)
        }

        paintWorkbench(c)
        paintNaturalBlocks(c)
        paintTreeFamilies(c)
        paintFurnaceAndFire(c)
        paintDeepslateOresAndCactus(c)
        paintFlora(c)
        paintUtilityBlocks(c)
        ProceduralAtlasPaintings.paintAll(c)
    }

    /** Crisp 64x64 Workbench top (3x3 grid) and side (framed oak + riveted tool rack, saw & hammer). */
    private fun paintWorkbench(c: AtlasCanvas) {
        // Top: beveled oak framing + recessed 3x3 crafting grid
        val oakMid = 0xFFB0844E.toInt()
        val oakHi = warmHighlight(oakMid, 0.22f)
        val oakDark = 0xFF5C3E22.toInt()
        c.fillCelBands(TileId.CRAFT_TABLE, 0xFF9C7240.toInt(), oakMid, oakHi, 1323, period = 4)
        c.fillHeightBands(TileId.CRAFT_TABLE, 1323, period = 4, base = 0.62f, amp = 0.06f)
        c.paintBevel64(TileId.CRAFT_TABLE, oakHi, oakDark, 4)
        // Outer oak border trim
        for (i in 0..2) {
            val col = if (i == 0) oakDark else 0xFF7A532B.toInt()
            c.paintLine64(TileId.CRAFT_TABLE, 0f, i + 0.5f, 64f, i + 0.5f, 0.8f, col)
            c.paintLine64(TileId.CRAFT_TABLE, 0f, 63.5f - i, 64f, 63.5f - i, 0.8f, oakDark)
            c.paintLine64(TileId.CRAFT_TABLE, i + 0.5f, 0f, i + 0.5f, 64f, 0.8f, col)
            c.paintLine64(TileId.CRAFT_TABLE, 63.5f - i, 0f, 63.5f - i, 64f, 0.8f, oakDark)
        }
        c.paintHeightBevel64(TileId.CRAFT_TABLE, thickness = 4, edgeH = 0.78f, innerH = 0.60f)
        // 3x3 carved grid cells with crisp cel bevels
        val cellStarts = listOf(7f, 24f, 41f)
        for (cy in cellStarts) for (cx in cellStarts) {
            c.paintRect64(TileId.CRAFT_TABLE, cx, cy, cx + 16f, cy + 16f, 2.0f, oakDark)
            c.paintHeightRect64(TileId.CRAFT_TABLE, cx, cy, cx + 16f, cy + 16f, 2.0f, 0.24f)
            c.paintRect64(TileId.CRAFT_TABLE, cx + 1.4f, cy + 1.4f, cx + 14.8f, cy + 14.8f, 1.4f, oakMid)
            c.paintHeightRect64(TileId.CRAFT_TABLE, cx + 1.4f, cy + 1.4f, cx + 14.8f, cy + 14.8f, 1.4f, 0.44f)
            c.paintLine64(TileId.CRAFT_TABLE, cx + 2.5f, cy + 2.5f, cx + 13.5f, cy + 2.5f, 0.9f, oakHi)
        }

        // Side: framed oak paneling + riveted dark-iron tool rail + hand saw + carpenter's hammer
        val sideId = TileId.CRAFT_TABLE_SIDE
        val panelBase = 0xFFA47844.toInt()
        val panelHi = warmHighlight(panelBase, 0.22f)
        val panelShadow = coolShadow(panelBase, 0.25f)
        val frameDark = 0xFF5C3E22.toInt()
        val frameMid = 0xFF704C2B.toInt()
        c.fillCelBands(sideId, lerpColor(panelBase, frameMid, 0.35f), panelBase, panelHi, 1324, period = 4)
        c.fillHeightBands(sideId, 1324, period = 4, base = 0.46f, amp = 0.05f)
        // Subtle vertical paneling grooves
        for (vx in listOf(16f, 32f, 48f)) {
            c.paintLine64(sideId, vx, 6f, vx, 56f, 0.8f, panelShadow)
            c.paintLine64(sideId, vx + 1.2f, 6f, vx + 1.2f, 56f, 0.6f, panelHi)
            c.paintHeightLine64(sideId, vx, 6f, vx, 56f, 1.0f, 0.24f)
        }
        // Outer sturdy oak frame
        c.paintRect64(sideId, 0f, 0f, 64f, 6f, 0f, frameMid)
        c.paintRect64(sideId, 0f, 55f, 64f, 64f, 0f, frameDark)
        c.paintRect64(sideId, 0f, 0f, 6f, 64f, 0f, frameMid)
        c.paintRect64(sideId, 58f, 0f, 64f, 64f, 0f, frameDark)
        c.paintHeightRect64(sideId, 0f, 0f, 64f, 6f, 0f, 0.72f)
        c.paintHeightRect64(sideId, 0f, 55f, 64f, 64f, 0f, 0.72f)
        c.paintHeightRect64(sideId, 0f, 0f, 6f, 64f, 0f, 0.72f)
        c.paintHeightRect64(sideId, 58f, 0f, 64f, 64f, 0f, 0.72f)
        c.paintLine64(sideId, 1f, 55f, 63f, 55f, 1.0f, panelHi)
        c.paintBevel64(sideId, panelHi, frameDark, 2)

        // Lower shelf lip shadow
        c.paintRect64(sideId, 6f, 50f, 58f, 55f, 0f, coolShadow(panelBase, 0.38f))
        c.paintHeightRect64(sideId, 6f, 50f, 58f, 55f, 0f, 0.30f)

        // Riveted dark-iron horizontal tool rail
        c.paintRect64(sideId, 6f, 12.5f, 58f, 18.5f, 1.5f, 0xFF1E293B.toInt())
        c.paintRect64(sideId, 6f, 11f, 58f, 16.5f, 1.5f, 0xFF334155.toInt())
        c.paintLine64(sideId, 8f, 12.2f, 56f, 12.2f, 0.8f, 0xFF64748B.toInt())
        c.paintHeightRect64(sideId, 6f, 11f, 58f, 17.5f, 1.5f, 0.78f)
        for (rx in listOf(12f, 32f, 52f)) {
            c.paintCircle64(sideId, rx, 13.8f, 2.0f, 0xFF1E293B.toInt())
            c.paintCircle64(sideId, rx - 0.5f, 13.3f, 1.3f, 0xFF94A3B8.toInt())
            c.paintHeightDome64(sideId, rx, 13.8f, 2.2f, 0.76f, 0.96f)
        }

        // Tool 1 (left): Hand Saw — cast shadow, mahogany grip + cutout, toothed tapered steel blade
        c.paintRect64(sideId, 17f, 18f, 25f, 49f, 1.5f, 0x552E1D0E)
        // Blade (tapered steel)
        val sawXs = floatArrayOf(15f, 24.5f, 22.0f, 15.0f)
        val sawYs = floatArrayOf(22f, 22f, 48.5f, 48.5f)
        c.paintPoly64(sideId, sawXs, sawYs, 0xFF94A3B8.toInt())
        c.paintHeightPoly64(sideId, sawXs, sawYs, 0.72f)
        c.paintPoly64(sideId, floatArrayOf(15.5f, 22.5f, 20.5f, 15.5f), floatArrayOf(22.5f, 22.5f, 47.5f, 47.5f), 0xFFDCE4EC.toInt())
        c.paintLine64(sideId, 17.5f, 24f, 17.5f, 46f, 1.0f, 0xFFFFFFFF.toInt())
        // Crisp saw teeth along the right edge
        for (ty in 24..46 step 4) {
            val txs = floatArrayOf(22.8f, 26.2f, 22.4f)
            val tys = floatArrayOf(ty.toFloat(), (ty + 1.8f), (ty + 3.4f))
            c.paintPoly64(sideId, txs, tys, 0xFFE2E8F0.toInt())
            c.paintHeightPoly64(sideId, txs, tys, 0.70f)
        }
        // Sculpted mahogany handle
        c.paintRect64(sideId, 13f, 14f, 27f, 24f, 3.2f, 0xFF78350F.toInt())
        c.paintRect64(sideId, 14f, 15f, 25.5f, 22.2f, 2.5f, 0xFFB45309.toInt())
        c.paintHeightRect64(sideId, 13f, 14f, 27f, 24f, 3.2f, 0.90f)
        c.paintRect64(sideId, 17.5f, 17.2f, 22.5f, 20.5f, 1.2f, panelBase)
        c.paintHeightRect64(sideId, 17.5f, 17.2f, 22.5f, 20.5f, 1.2f, 0.44f)
        c.paintCircle64(sideId, 15.5f, 19.5f, 1.1f, 0xFFFACC15.toInt())
        c.paintHeightDome64(sideId, 15.5f, 19.5f, 1.3f, 0.88f, 0.99f)

        // Tool 2 (right): Carpenter's Hammer — cast shadow, forged steel claw head, turned oak handle
        c.paintRect64(sideId, 43.5f, 19f, 49f, 49f, 2f, 0x552E1D0E)
        // Turned oak handle
        c.paintRect64(sideId, 42.2f, 22f, 47.8f, 48.5f, 2.2f, 0xFF5C3415.toInt())
        c.paintRect64(sideId, 42.8f, 22f, 46.6f, 47.5f, 1.8f, 0xFF9C6234.toInt())
        c.paintHeightRect64(sideId, 42.2f, 22f, 47.8f, 48.5f, 2.2f, 0.82f)
        c.paintLine64(sideId, 44.0f, 24f, 44.0f, 46f, 0.9f, 0xFFD99B62.toInt())
        c.paintHeightLine64(sideId, 44.6f, 23f, 44.6f, 47f, 1.2f, 0.92f)
        // Handle grip wrap
        c.paintRect64(sideId, 42.3f, 41f, 47.6f, 47f, 1.2f, 0xFF334155.toInt())
        c.paintHeightRect64(sideId, 42.3f, 41f, 47.6f, 47f, 1.2f, 0.88f)
        // Forged steel hammer head (striking face left + curved claw right)
        val headXs = floatArrayOf(34f, 54.5f, 56f, 51f, 34f)
        val headYs = floatArrayOf(17f, 17f, 23f, 21.5f, 23.5f)
        c.paintPoly64(sideId, headXs, headYs, 0xFF475569.toInt())
        c.paintHeightPoly64(sideId, headXs, headYs, 0.90f)
        c.paintRect64(sideId, 34f, 16f, 48.5f, 21.5f, 1.5f, 0xFF94A3B8.toInt())
        c.paintRect64(sideId, 34f, 16f, 38.5f, 23.2f, 1.2f, 0xFFDCE4EC.toInt())
        c.paintHeightRect64(sideId, 34f, 16f, 38.5f, 23.2f, 1.2f, 0.97f)
        c.paintLine64(sideId, 35.5f, 17.5f, 48f, 17.5f, 1.1f, 0xFFF8FAFC.toInt())
        // Neck collar
        c.paintRect64(sideId, 42f, 21f, 48f, 24f, 1f, 0xFF334155.toInt())
        c.paintHeightRect64(sideId, 42f, 21f, 48f, 24f, 1f, 0.92f)
    }

    private fun paintNaturalBlocks(c: AtlasCanvas) {
        c.fillCelBands(TileId.MYCELIUM_TOP, 0xFF635268.toInt(), 0xFF7D6B82.toInt(), 0xFF9E8CA3.toInt(), 1400, period = 4)
        c.fillHeightBands(TileId.MYCELIUM_TOP, 1400, period = 4, base = 0.48f, amp = 0.14f)
        c.paintGrassSide64(TileId.MYCELIUM_SIDE, 0xFF7E5535.toInt(), 0xFF7D6B82.toInt(), 1401)
        c.fillCelBands(TileId.PODZOL_TOP, 0xFF4F381E.toInt(), 0xFF6B4E2B.toInt(), 0xFF8C6233.toInt(), 1402, period = 4)
        c.fillHeightBands(TileId.PODZOL_TOP, 1402, period = 5, base = 0.48f, amp = 0.16f)
        c.paintGrassSide64(TileId.PODZOL_SIDE, 0xFF7E5535.toInt(), 0xFF6B4E2B.toInt(), 1403)
        c.fillCelBands(TileId.COARSE_DIRT, 0xFF553A23.toInt(), 0xFF6F4D31.toInt(), 0xFF896342.toInt(), 1404, period = 4)
        c.fillHeightBands(TileId.COARSE_DIRT, 1404, period = 4, base = 0.42f, amp = 0.16f)
        val rCoarse = Random(1404)
        for (i in 0 until 14) {
            val px = rCoarse.nextFloat() * 54f + 5f
            val py = rCoarse.nextFloat() * 54f + 5f
            val pr = 2.2f + rCoarse.nextFloat() * 2.0f
            c.paintCircle64(TileId.COARSE_DIRT, px, py, pr, if (i % 2 == 0) 0xFF867E77.toInt() else 0xFFA39A91.toInt())
            c.paintHeightDome64(TileId.COARSE_DIRT, px, py, pr + 0.6f, 0.42f, if (i % 2 == 0) 0.78f else 0.90f)
        }
        c.fillCelBands(TileId.RED_SAND, 0xFFAD5425.toInt(), 0xFFC76832.toInt(), 0xFFDF854F.toInt(), 1405, period = 3)
        for (y in 0 until T) for (x in 0 until T) {
            val ripple = sin((y / T.toFloat()) * 4f * PI.toFloat() + sin((x / T.toFloat()) * 2f * PI.toFloat()) * 0.7f)
            c.setHeight64(TileId.RED_SAND, x, y, 0.50f + ripple * 0.10f)
        }
        c.paintMasonry64(TileId.COBBLED_DEEPSLATE, 0xFF424752.toInt(), 0xFF22252C.toInt(), 1406, rows = 4, cols = 2, gap = 2.8f, radius = 4.0f)
        c.fillCelBands(TileId.DIORITE, 0xFF8B8D8F.toInt(), 0xFFC9C9C4.toInt(), 0xFFE5E5DF.toInt(), 1407, period = 5)
        c.fillHeightBands(TileId.DIORITE, 1407, period = 5, base = 0.50f, amp = 0.12f)
        c.paintStone64(TileId.ANDESITE, 0xFF83868A.toInt(), 1408)
        c.paintStone64(TileId.TUFF, 0xFF6B6F68.toInt(), 1409)
        c.paintStone64(TileId.CALCITE, 0xFFE6E8E2.toInt(), 1410)
        c.paintOre64(TileId.COPPER_ORE, 0xFF868C94.toInt(), 0xFF9A4D2A.toInt(), 0xFFD47B52.toInt(), 0xFF4ADE80.toInt(), 1411)
        c.paintIce64(TileId.ICE, 0xC860A5FA.toInt(), 0xC893C5FD.toInt(), 0xDCE0F2FE.toInt(), 0xEEFFFFFF.toInt(), 1412, alpha = 0.80f)
        c.paintIce64(TileId.BLUE_ICE, 0xEE2563EB.toInt(), 0xEE60A5FA.toInt(), 0xFFBFDBFE.toInt(), 0xFFF0F9FF.toInt(), 1413, alpha = 0.94f)

        // Short grass cutout tufts
        c.clearTile(TileId.SHORT_GRASS, 0)
        for ((bx, bh, lean) in listOf(
            Triple(10f, 34f, -6f), Triple(20f, 44f, 4f), Triple(31f, 50f, -3f),
            Triple(42f, 40f, 6f), Triple(52f, 36f, -5f),
        )) {
            c.paintLine64(TileId.SHORT_GRASS, bx, 64f, bx + lean, 64f - bh, 2.2f, 0xFF4D7C0F.toInt())
            c.paintLine64(TileId.SHORT_GRASS, bx + lean * 0.4f, 64f - bh * 0.4f, bx + lean, 64f - bh, 1.8f, 0xFF84CC16.toInt())
            c.paintHeightLine64(TileId.SHORT_GRASS, bx, 64f, bx + lean, 64f - bh, 2.0f, 0.70f)
        }

        // Melon & Pumpkin with smooth fluted cel ribs
        paintRibbedFruit(c, TileId.MELON_TOP, 0xFF65A30D.toInt(), 0xFF3F6212.toInt(), 0xFF84CC16.toInt())
        paintRibbedFruit(c, TileId.MELON_SIDE, 0xFF65A30D.toInt(), 0xFF3F6212.toInt(), 0xFF84CC16.toInt())
        paintRibbedFruit(c, TileId.PUMPKIN_TOP, 0xFFEA7B1E.toInt(), 0xFFB85611.toInt(), 0xFFFDBA74.toInt(), stem = true)
        paintRibbedFruit(c, TileId.PUMPKIN_SIDE, 0xFFEA7B1E.toInt(), 0xFFB85611.toInt(), 0xFFFDBA74.toInt())

        // Sculk
        c.fillCelBands(TileId.SCULK, 0xFF06161B.toInt(), 0xFF0A2229.toInt(), 0xFF133A46.toInt(), 1419, period = 4)
        c.fillHeightBands(TileId.SCULK, 1419, period = 4, base = 0.44f, amp = 0.14f)
        val rSculk = Random(1419)
        for (i in 0 until 14) {
            val sx = rSculk.nextFloat() * 54f + 5f
            val sy = rSculk.nextFloat() * 54f + 5f
            val sr = if (i % 3 == 0) 2.5f else 1.8f
            c.paintCircle64(TileId.SCULK, sx, sy, sr, if (i % 3 == 0) 0xFF2DD4BF.toInt() else 0xFF0E7490.toInt())
            c.paintHeightDome64(TileId.SCULK, sx, sy, sr + 0.8f, 0.44f, 0.84f)
        }

        c.paintStone64(TileId.DEAD_CORAL, 0xFF8C8684.toInt(), 1420)

        // Amethyst Cluster cutout crystals
        c.clearTile(TileId.AMETHYST_CLUSTER, 0)
        val shards = listOf(
            floatArrayOf(12f, 20f, 25f, 18f) to floatArrayOf(64f, 34f, 64f, 64f) to 0xFF7E22CE.toInt(),
            floatArrayOf(39f, 47f, 52f, 40f) to floatArrayOf(64f, 31f, 64f, 64f) to 0xFF9333EA.toInt(),
            floatArrayOf(22f, 32f, 42f, 24f) to floatArrayOf(64f, 11f, 64f, 64f) to 0xFFA855F7.toInt(),
        )
        for ((pts, col) in shards) {
            c.paintPoly64(TileId.AMETHYST_CLUSTER, pts.first, pts.second, col)
            c.paintHeightPoly64(TileId.AMETHYST_CLUSTER, pts.first, pts.second, 0.72f)
        }
        val ridgeXs = floatArrayOf(27f, 32f, 35f)
        val ridgeYs = floatArrayOf(58f, 14f, 58f)
        c.paintPoly64(TileId.AMETHYST_CLUSTER, ridgeXs, ridgeYs, 0xFFE879F9.toInt())
        c.paintHeightPoly64(TileId.AMETHYST_CLUSTER, ridgeXs, ridgeYs, 0.90f)
        c.paintLine64(TileId.AMETHYST_CLUSTER, 31f, 20f, 29f, 48f, 1.4f, 0xFFF5D0FE.toInt())
        c.paintHeightLine64(TileId.AMETHYST_CLUSTER, 31f, 20f, 29f, 48f, 1.4f, 0.96f)
    }

    private fun paintRibbedFruit(c: AtlasCanvas, tileId: Int, mid: Int, groove: Int, hi: Int, stem: Boolean = false) {
        for (x in 0 until T) {
            val phase = (x % 16) / 16f
            val col = when {
                phase < 0.14f || phase > 0.86f -> groove
                phase in 0.25f..0.48f -> hi
                else -> mid
            }
            val ribH = 0.26f + 0.52f * sin(phase * PI.toFloat())
            for (y in 0 until T) {
                c.setPx64(tileId, x, y, col)
                c.setHeight64(tileId, x, y, ribH)
            }
        }
        c.paintBevel64(tileId, hi, groove, 2)
        if (stem) {
            c.paintRect64(tileId, 24f, 24f, 40f, 40f, 3f, 0xFF4D371F.toInt())
            c.paintRect64(tileId, 26f, 26f, 38f, 38f, 2f, 0xFF6B4E2B.toInt())
            c.paintHeightRect64(tileId, 24f, 24f, 40f, 40f, 3f, 0.92f)
            c.paintHeightRect64(tileId, 26f, 26f, 38f, 38f, 2f, 0.98f)
        }
    }

    private fun paintTreeFamilies(c: AtlasCanvas) {
        c.paintPlanks64(TileId.BIRCH_PLANKS, 0xFFD7C9A3.toInt(), 0xFFB09E73.toInt(), 1501)
        c.paintLeaves64(TileId.BIRCH_LEAVES, 0xFF4F7D30.toInt(), 0xFF6B9E44.toInt(), 0xFF88BF5A.toInt(), 1502)
        paintSapling(c, TileId.SAPLING_BIRCH, 0xFFDAD5C8.toInt(), 0xFF4F7D30.toInt(), 0xFF86EFAC.toInt())

        c.paintPlanks64(TileId.SPRUCE_PLANKS, 0xFF6A4B30.toInt(), 0xFF4B331F.toInt(), 1503)
        c.paintLeaves64(TileId.SPRUCE_LEAVES, 0xFF1B4332.toInt(), 0xFF245940.toInt(), 0xFF2D6E4E.toInt(), 1504)

        c.paintPlanks64(TileId.JUNGLE_PLANKS, 0xFFA97852.toInt(), 0xFF7C5438.toInt(), 1505)
        c.paintLeaves64(TileId.JUNGLE_LEAVES, 0xFF3F6E24.toInt(), 0xFF55942E.toInt(), 0xFF6FB33A.toInt(), 1506)

        c.paintPlanks64(TileId.MANGROVE_PLANKS, 0xFF7B3438.toInt(), 0xFF542024.toInt(), 1507)
        c.paintLeaves64(TileId.MANGROVE_LEAVES, 0xFF3B5E2A.toInt(), 0xFF4E7A38.toInt(), 0xFF639447.toInt(), 1508)
        paintSapling(c, TileId.SAPLING_MANGROVE, 0xFF6D2E32.toInt(), 0xFF3B5E2A.toInt(), 0xFF639447.toInt())

        c.paintPlanks64(TileId.BAMBOO_PLANKS, 0xFFD8BE6E.toInt(), 0xFF9B883A.toInt(), 1509)

        // Acacia
        c.paintLogTop64(TileId.ACACIA_TOP, 0xFF5A544E.toInt(), 0xFFBA683B.toInt(), 0xFF9C5129.toInt(), 1701)
        c.paintLogSide64(TileId.ACACIA_SIDE, 0xFF524C46.toInt(), 0xFF6E675F.toInt(), seed = 1701)
        c.paintPlanks64(TileId.ACACIA_PLANKS, 0xFFBA683B.toInt(), 0xFF8C4823.toInt(), 1702)
        c.paintLeaves64(TileId.ACACIA_LEAVES, 0xFF526D1F.toInt(), 0xFF6E8E2A.toInt(), 0xFF88AA38.toInt(), 1703)
        paintSapling(c, TileId.SAPLING_ACACIA, 0xFF69625A.toInt(), 0xFF526D1F.toInt(), 0xFF84A938.toInt())

        // Dark Oak
        c.paintLogTop64(TileId.DARK_OAK_TOP, 0xFF281E12.toInt(), 0xFF563D24.toInt(), 0xFF422E1A.toInt(), 1704)
        c.paintLogSide64(TileId.DARK_OAK_SIDE, 0xFF281E12.toInt(), 0xFF3E2F1E.toInt(), seed = 1704)
        c.paintPlanks64(TileId.DARK_OAK_PLANKS, 0xFF472F1B.toInt(), 0xFF2D1D10.toInt(), 1705)
        c.paintLeaves64(TileId.DARK_OAK_LEAVES, 0xFF1D4015.toInt(), 0xFF2B5B20.toInt(), 0xFF3B752D.toInt(), 1706)
        paintSapling(c, TileId.SAPLING_DARK_OAK, 0xFF3C2D1C.toInt(), 0xFF1D4015.toInt(), 0xFF3A752C.toInt())

        // Cherry
        c.paintLogTop64(TileId.CHERRY_TOP, 0xFF321B21.toInt(), 0xFFE5B4B0.toInt(), 0xFFC79592.toInt(), 1707)
        c.paintLogSide64(TileId.CHERRY_SIDE, 0xFF321B21.toInt(), 0xFF4E2D36.toInt(), horizontalStripes = true, seed = 1707)
        c.paintPlanks64(TileId.CHERRY_PLANKS, 0xFFE5B4B0.toInt(), 0xFFB88885.toInt(), 1708)
        c.paintLeaves64(TileId.CHERRY_LEAVES, 0xFFD97DA1.toInt(), 0xFFF2A7C3.toInt(), 0xFFFBCFE0.toInt(), 1709)
        paintSapling(c, TileId.SAPLING_CHERRY, 0xFF4E2D36.toInt(), 0xFFD97DA1.toInt(), 0xFFF9A8D4.toInt())

        // Pale Oak
        c.paintLogTop64(TileId.PALE_OAK_TOP, 0xFF494440.toInt(), 0xFFD9D2CC.toInt(), 0xFFBDB5AE.toInt(), 1710)
        c.paintLogSide64(TileId.PALE_OAK_SIDE, 0xFF494440.toInt(), 0xFF6A645F.toInt(), seed = 1710)
        c.paintPlanks64(TileId.PALE_OAK_PLANKS, 0xFFD9D2CC.toInt(), 0xFFAFA79F.toInt(), 1711)
        c.paintLeaves64(TileId.PALE_OAK_LEAVES, 0xFF70766D.toInt(), 0xFF8C9289.toInt(), 0xFFA6ADA3.toInt(), 1712)
        paintSapling(c, TileId.SAPLING_PALE_OAK, 0xFF5D5753.toInt(), 0xFF70766D.toInt(), 0xFFA3ACA0.toInt())
    }

    private fun paintSapling(c: AtlasCanvas, tileId: Int, bark: Int, leafDark: Int, leafHi: Int, conifer: Boolean = false) {
        c.clearTile(tileId, 0)
        c.paintRect64(tileId, 29f, 34f, 35.5f, 64f, 1.5f, coolShadow(bark, 0.25f))
        c.paintRect64(tileId, 29f, 34f, 33.5f, 64f, 1.2f, bark)
        c.paintHeightRect64(tileId, 29f, 34f, 35.5f, 64f, 1.5f, 0.72f)
        if (conifer) {
            c.paintPoly64(tileId, floatArrayOf(14f, 32f, 50f), floatArrayOf(46f, 22f, 46f), leafDark)
            c.paintPoly64(tileId, floatArrayOf(18f, 32f, 46f), floatArrayOf(34f, 12f, 34f), leafHi)
            c.paintHeightPoly64(tileId, floatArrayOf(14f, 32f, 50f), floatArrayOf(46f, 22f, 46f), 0.72f)
            c.paintHeightPoly64(tileId, floatArrayOf(18f, 32f, 46f), floatArrayOf(34f, 12f, 34f), 0.86f)
        } else {
            c.paintCircle64(tileId, 24f, 28f, 11f, leafDark)
            c.paintCircle64(tileId, 40f, 28f, 10f, leafDark)
            c.paintCircle64(tileId, 32f, 20f, 12.5f, leafHi)
            c.paintCircle64(tileId, 28f, 17f, 6.2f, warmHighlight(leafHi, 0.24f))
            c.paintHeightDome64(tileId, 24f, 28f, 11f, 0.45f, 0.80f)
            c.paintHeightDome64(tileId, 40f, 28f, 10f, 0.45f, 0.80f)
            c.paintHeightDome64(tileId, 32f, 20f, 12.5f, 0.48f, 0.90f)
        }
    }

    private fun paintFurnaceAndFire(c: AtlasCanvas) {
        c.paintMasonry64(TileId.FURNACE_TOP, 0xFF6B7078.toInt(), 0xFF3F434A.toInt(), 1601, rows = 3, cols = 2, gap = 2.6f, radius = 3.2f)
        c.paintBevel64(TileId.FURNACE_TOP, 0xFF9EA4AA.toInt(), 0xFF32363C.toInt(), 3)
        c.paintMasonry64(TileId.FURNACE_SIDE, 0xFF7D8288.toInt(), 0xFF454950.toInt(), 1602, rows = 4, cols = 2, gap = 2.4f, radius = 3.0f)
        c.paintBevel64(TileId.FURNACE_SIDE, 0xFFB0B6BC.toInt(), 0xFF3B3F46.toInt(), 3)

        // Front: stone casing + recessed upper flue + glowing arched firebox
        c.paintMasonry64(TileId.FURNACE_FRONT, 0xFF7D8288.toInt(), 0xFF454950.toInt(), 1603, rows = 4, cols = 2, gap = 2.2f, radius = 2.6f)
        c.paintBevel64(TileId.FURNACE_FRONT, 0xFFB0B6BC.toInt(), 0xFF383C42.toInt(), 3)
        c.paintRect64(TileId.FURNACE_FRONT, 14f, 14f, 50f, 27f, 3f, 0xFF1F2329.toInt())
        c.paintRect64(TileId.FURNACE_FRONT, 17f, 17f, 47f, 24f, 2f, 0xFF2E333B.toInt())
        c.paintHeightRect64(TileId.FURNACE_FRONT, 14f, 14f, 50f, 27f, 3f, 0.22f)
        c.paintHeightRect64(TileId.FURNACE_FRONT, 17f, 17f, 47f, 24f, 2f, 0.14f)
        // Firebox recess
        c.paintRect64(TileId.FURNACE_FRONT, 14f, 34f, 50f, 56f, 5f, 0xFF1F2329.toInt())
        c.paintRect64(TileId.FURNACE_FRONT, 18f, 38f, 46f, 53f, 3f, 0xFF9A3412.toInt())
        c.paintHeightRect64(TileId.FURNACE_FRONT, 14f, 34f, 50f, 56f, 5f, 0.20f)
        c.paintHeightRect64(TileId.FURNACE_FRONT, 18f, 38f, 46f, 53f, 3f, 0.12f)
        c.paintPoly64(TileId.FURNACE_FRONT, floatArrayOf(19f, 25f, 32f, 39f, 45f, 45f, 19f), floatArrayOf(53f, 41f, 46f, 40f, 53f, 53f, 53f), 0xFFFB923C.toInt())
        c.paintPoly64(TileId.FURNACE_FRONT, floatArrayOf(24f, 32f, 40f), floatArrayOf(53f, 44f, 53f), 0xFFFACC15.toInt())

        // Fire cutout
        c.clearTile(TileId.FIRE, 0)
        c.paintPoly64(TileId.FIRE, floatArrayOf(6f, 16f, 24f, 32f, 42f, 50f, 58f, 58f, 6f), floatArrayOf(64f, 26f, 40f, 8f, 36f, 22f, 64f, 64f, 64f), 0xFFEA580C.toInt())
        c.paintPoly64(TileId.FIRE, floatArrayOf(12f, 22f, 32f, 42f, 52f), floatArrayOf(64f, 34f, 20f, 36f, 64f), 0xFFFB923C.toInt())
        c.paintPoly64(TileId.FIRE, floatArrayOf(19f, 32f, 45f), floatArrayOf(64f, 34f, 64f), 0xFFFACC15.toInt())
        c.paintCircle64(TileId.FIRE, 32f, 54f, 8.5f, 0xFFFEF08A.toInt())
        c.paintHeightDome64(TileId.FIRE, 32f, 46f, 18f, 0.50f, 0.66f)
    }

    private fun paintDeepslateOresAndCactus(c: AtlasCanvas) {
        val slate = 0xFF3D414A.toInt()
        c.paintOre64(TileId.DEEPSLATE_COAL_ORE, slate, 0xFF111316.toInt(), 0xFF1F2227.toInt(), 0xFF474C54.toInt(), 1720)
        c.paintOre64(TileId.DEEPSLATE_COPPER_ORE, slate, 0xFF9A4D2A.toInt(), 0xFFD47B52.toInt(), 0xFF4ADE80.toInt(), 1721)
        c.paintOre64(TileId.DEEPSLATE_IRON_ORE, slate, 0xFF9C785E.toInt(), 0xFFD4AF92.toInt(), 0xFFF2D6BE.toInt(), 1722)
        c.paintOre64(TileId.DEEPSLATE_GOLD_ORE, slate, 0xFFB45309.toInt(), 0xFFF5C542.toInt(), 0xFFFEF08A.toInt(), 1723)
        c.paintOre64(TileId.DEEPSLATE_REDSTONE_ORE, slate, 0xFF991B1B.toInt(), 0xFFE53935.toInt(), 0xFFFF8A80.toInt(), 1724)
        c.paintOre64(TileId.DEEPSLATE_LAPIS_ORE, slate, 0xFF1E3A8A.toInt(), 0xFF2B6CB0.toInt(), 0xFF60A5FA.toInt(), 1725)
        c.paintOre64(TileId.DEEPSLATE_DIAMOND_ORE, slate, 0xFF0E7490.toInt(), 0xFF22D3EE.toInt(), 0xFFA5F3FC.toInt(), 1726)
        c.paintOre64(TileId.DEEPSLATE_EMERALD_ORE, slate, 0xFF047857.toInt(), 0xFF10B981.toInt(), 0xFF6EE7B7.toInt(), 1727)

        c.fillCelBands(TileId.SMOOTH_BASALT, 0xFF32333A.toInt(), 0xFF484952.toInt(), 0xFF5D5F6A.toInt(), 1730, period = 3)
        c.fillHeightBands(TileId.SMOOTH_BASALT, 1730, period = 3, base = 0.50f, amp = 0.09f)
        c.paintBevel64(TileId.SMOOTH_BASALT, 0xFF646670.toInt(), 0xFF282930.toInt(), 3)

        // Cactus top & fluted ribbed side with spines
        c.fillCelBands(TileId.CACTUS_TOP, 0xFF2D5923.toInt(), 0xFF4E8C3E.toInt(), 0xFF6FB05A.toInt(), 1731, period = 3)
        c.fillHeightBands(TileId.CACTUS_TOP, 1731, period = 4, base = 0.50f, amp = 0.10f)
        c.paintBevel64(TileId.CACTUS_TOP, 0xFF7BC163.toInt(), 0xFF23471B.toInt(), 4)
        for (x in 0 until T) {
            val phase = (x % 16) / 16f
            val col = when {
                phase < 0.16f || phase > 0.84f -> 0xFF2F5E24.toInt()
                phase in 0.28f..0.52f -> 0xFF62A64F.toInt()
                else -> 0xFF4B8A3A.toInt()
            }
            val ribH = 0.22f + 0.56f * sin(phase * PI.toFloat())
            for (y in 0 until T) {
                c.setPx64(TileId.CACTUS_SIDE, x, y, col)
                c.setHeight64(TileId.CACTUS_SIDE, x, y, ribH)
            }
        }
        for ((sx, sy) in listOf(10f to 14f, 42f to 22f, 26f to 38f, 54f to 48f, 12f to 52f)) {
            c.paintCircle64(TileId.CACTUS_SIDE, sx, sy, 2.0f, 0xFF1F3818.toInt())
            c.paintLine64(TileId.CACTUS_SIDE, sx, sy, sx + 4f, sy - 2f, 1.0f, 0xFFE6DEC8.toInt())
            c.paintHeightDome64(TileId.CACTUS_SIDE, sx, sy, 2.6f, 0.56f, 0.94f)
        }
    }

    private fun paintFlora(c: AtlasCanvas) {
        for (id in TileId.SUGAR_CANE..TileId.KELP) c.clearTile(id, 0)
        c.clearTile(TileId.BROWN_MUSHROOM, 0)

        for (sx in listOf(12f, 30f, 48f)) {
            c.paintRect64(TileId.SUGAR_CANE, sx, 0f, sx + 8f, 64f, 1.5f, 0xFF609634.toInt())
            c.paintRect64(TileId.SUGAR_CANE, sx, 0f, sx + 5f, 64f, 1.0f, 0xFF79B446.toInt())
            c.paintHeightRect64(TileId.SUGAR_CANE, sx, 0f, sx + 8f, 64f, 1.5f, 0.70f)
            for (ny in listOf(16f, 36f, 55f)) {
                c.paintRect64(TileId.SUGAR_CANE, sx - 1f, ny, sx + 9f, ny + 3.5f, 1f, 0xFFAAD676.toInt())
                c.paintHeightRect64(TileId.SUGAR_CANE, sx - 1f, ny, sx + 9f, ny + 3.5f, 1f, 0.88f)
            }
        }

        // Fern fronds
        c.paintLine64(TileId.FERN, 32f, 64f, 32f, 12f, 2.4f, 0xFF3E7828.toInt())
        c.paintHeightLine64(TileId.FERN, 32f, 64f, 32f, 12f, 2.4f, 0.78f)
        for ((dx, dy) in listOf(-20f to 22f, 20f to 22f, -24f to 34f, 24f to 34f, -18f to 48f, 18f to 48f, -12f to 14f, 12f to 14f)) {
            c.paintLine64(TileId.FERN, 32f, dy + 6f, 32f + dx, dy - 2f, 3.0f, 0xFF4D8E34.toInt())
            c.paintLine64(TileId.FERN, 32f, dy + 4f, 32f + dx * 0.85f, dy - 2f, 1.8f, 0xFF65A844.toInt())
            c.paintHeightLine64(TileId.FERN, 32f, dy + 6f, 32f + dx, dy - 2f, 2.6f, 0.72f)
        }

        // Poppy
        c.paintLine64(TileId.POPPY, 32f, 64f, 32f, 26f, 2.2f, 0xFF3F7E2C.toInt())
        c.paintLine64(TileId.POPPY, 32f, 48f, 22f, 40f, 2.4f, 0xFF4F9A3F.toInt())
        c.paintHeightLine64(TileId.POPPY, 32f, 64f, 32f, 26f, 2.2f, 0.70f)
        c.paintHeightLine64(TileId.POPPY, 32f, 48f, 22f, 40f, 2.2f, 0.70f)
        for (k in 0..4) {
            val a = k * (2f * PI.toFloat() / 5f)
            val px = 32f + cos(a) * 6.5f
            val py = 22f + sin(a) * 6.5f
            c.paintCircle64(TileId.POPPY, px, py, 6.2f, if (k == 3) 0xFFF87171.toInt() else 0xFFDC2626.toInt())
            c.paintHeightDome64(TileId.POPPY, px, py, 6.2f, 0.50f, 0.82f)
        }
        c.paintCircle64(TileId.POPPY, 32f, 22f, 4.2f, 0xFF1F2329.toInt())
        c.paintHeightDome64(TileId.POPPY, 32f, 22f, 4.2f, 0.74f, 0.94f)

        // Dandelion
        c.paintLine64(TileId.DANDELION, 32f, 64f, 32f, 26f, 2.2f, 0xFF3F7E2C.toInt())
        c.paintLine64(TileId.DANDELION, 32f, 50f, 41f, 42f, 2.2f, 0xFF4F9A3F.toInt())
        c.paintHeightLine64(TileId.DANDELION, 32f, 64f, 32f, 26f, 2.2f, 0.70f)
        c.paintHeightLine64(TileId.DANDELION, 32f, 50f, 41f, 42f, 2.0f, 0.70f)
        c.paintCircle64(TileId.DANDELION, 32f, 22f, 10.5f, 0xFFFACC15.toInt())
        c.paintCircle64(TileId.DANDELION, 30f, 20f, 6.0f, 0xFFFEF08A.toInt())
        c.paintHeightDome64(TileId.DANDELION, 32f, 22f, 10.5f, 0.50f, 0.90f)

        // Mushrooms (Red & Brown)
        paintMushroom(c, TileId.RED_MUSHROOM, 0xFFDC453E.toInt(), 0xFF991B1B.toInt(), spots = true)
        paintMushroom(c, TileId.BROWN_MUSHROOM, 0xFF9C724E.toInt(), 0xFF6B482C.toInt(), spots = false)

        // Seagrass & Kelp
        for ((bx, bh) in listOf(12f to 42f, 26f to 52f, 39f to 38f, 51f to 48f)) {
            c.paintLine64(TileId.SEAGRASS, bx, 64f, bx + 5f, 64f - bh * 0.5f, 2.5f, 0xFF2EA46E.toInt())
            c.paintLine64(TileId.SEAGRASS, bx + 5f, 64f - bh * 0.5f, bx - 2f, 64f - bh, 2.2f, 0xFF45C486.toInt())
            c.paintHeightLine64(TileId.SEAGRASS, bx, 64f, bx + 5f, 64f - bh * 0.5f, 2.2f, 0.68f)
            c.paintHeightLine64(TileId.SEAGRASS, bx + 5f, 64f - bh * 0.5f, bx - 2f, 64f - bh, 2.0f, 0.68f)
        }
        for (seg in 0 until 6) {
            val cy = 60f - seg * 10f
            val sway = sin(seg * 1.1f) * 5f
            c.paintCircle64(TileId.KELP, 32f + sway, cy, 4.5f, 0xFF2D6E2D.toInt())
            c.paintCircle64(TileId.KELP, 30f + sway, cy - 1f, 3.2f, 0xFF55A84F.toInt())
            c.paintHeightDome64(TileId.KELP, 32f + sway, cy, 4.5f, 0.48f, 0.78f)
        }
    }

    private fun paintMushroom(c: AtlasCanvas, tileId: Int, capMid: Int, capDark: Int, spots: Boolean) {
        c.paintRect64(tileId, 26f, 36f, 38f, 64f, 2.5f, 0xFFD4CBBF.toInt())
        c.paintRect64(tileId, 26f, 36f, 33f, 64f, 2.0f, 0xFFE6DFD5.toInt())
        c.paintHeightRect64(tileId, 26f, 36f, 38f, 64f, 2.5f, 0.68f)
        val capXs = floatArrayOf(12f, 16f, 24f, 32f, 40f, 48f, 52f)
        val capYs = floatArrayOf(40f, 26f, 19f, 17f, 19f, 26f, 40f)
        c.paintPoly64(tileId, capXs, capYs, capDark)
        c.paintPoly64(
            tileId,
            floatArrayOf(14f, 18f, 25f, 32f, 39f, 46f, 50f),
            floatArrayOf(38f, 26f, 20f, 18f, 20f, 26f, 38f),
            capMid,
        )
        c.paintHeightPoly64(tileId, capXs, capYs, 0.78f)
        c.paintHeightDome64(tileId, 32f, 30f, 16f, 0.70f, 0.94f, blend = 0.7f)
        c.paintLine64(tileId, 21f, 28f, 32f, 23f, 2.2f, warmHighlight(capMid, 0.24f))
        if (spots) {
            c.paintCircle64(tileId, 23f, 31f, 2.8f, 0xFFF8FAFC.toInt())
            c.paintCircle64(tileId, 39f, 30f, 3.0f, 0xFFF8FAFC.toInt())
            c.paintCircle64(tileId, 32f, 24f, 2.3f, 0xFFF8FAFC.toInt())
            c.paintHeightDome64(tileId, 23f, 31f, 2.9f, 0.84f, 0.98f)
            c.paintHeightDome64(tileId, 39f, 30f, 3.1f, 0.84f, 0.98f)
            c.paintHeightDome64(tileId, 32f, 24f, 2.4f, 0.86f, 0.99f)
        }
    }

    private fun paintUtilityBlocks(c: AtlasCanvas) {
        // Torch
        c.paintRect64(TileId.TORCH, 0f, 20f, 64f, 64f, 0f, 0xFF8C5E34.toInt())
        c.paintRect64(TileId.TORCH, 0f, 20f, 22f, 64f, 0f, 0xFF6B4423.toInt())
        c.paintRect64(TileId.TORCH, 0f, 19f, 64f, 24f, 0f, 0xFF3B2412.toInt())
        c.paintRect64(TileId.TORCH, 0f, 12f, 64f, 20f, 0f, 0xFFFB923C.toInt())
        c.paintRect64(TileId.TORCH, 0f, 4f, 64f, 14f, 0f, 0xFFFFB703.toInt())
        c.paintRect64(TileId.TORCH, 0f, 0f, 64f, 7f, 0f, 0xFFFFF8D6.toInt())
        c.paintHeightRect64(TileId.TORCH, 0f, 20f, 64f, 64f, 0f, 0.56f)
        c.paintHeightRect64(TileId.TORCH, 0f, 19f, 64f, 24f, 0f, 0.72f)

        // Ladder (transparent cutout)
        c.clearTile(TileId.LADDER, 0)
        for (rx in listOf(9f, 47f)) {
            c.paintRect64(TileId.LADDER, rx, 0f, rx + 8f, 64f, 1.5f, 0xFF7D542E.toInt())
            c.paintRect64(TileId.LADDER, rx, 0f, rx + 5f, 64f, 1.0f, 0xFFB0844E.toInt())
            c.paintHeightRect64(TileId.LADDER, rx, 0f, rx + 8f, 64f, 1.5f, 0.78f)
        }
        for (ry in listOf(7f, 23f, 39f, 55f)) {
            c.paintRect64(TileId.LADDER, 9f, ry, 55f, ry + 7f, 1.5f, 0xFF7D542E.toInt())
            c.paintRect64(TileId.LADDER, 9f, ry, 55f, ry + 4.2f, 1.0f, 0xFFC5965A.toInt())
            c.paintHeightRect64(TileId.LADDER, 9f, ry, 55f, ry + 7f, 1.5f, 0.88f)
        }

        // Sign
        c.paintPlanks64(TileId.SIGN, 0xFFB88B54.toInt(), 0xFF735029.toInt(), 1910)
        c.paintBevel64(TileId.SIGN, 0xFFD9AE78.toInt(), 0xFF6B4724.toInt(), 3)
        for ((ly, len) in listOf(18f to 48f, 31f to 46f, 44f to 40f)) {
            c.paintLine64(TileId.SIGN, 12f, ly, len, ly, 1.6f, 0xFF3E2914.toInt())
            c.paintHeightLine64(TileId.SIGN, 12f, ly, len, ly, 1.8f, 0.28f)
        }

        // Wood Door
        c.paintPlanks64(TileId.WOOD_DOOR, 0xFF9C6E3B.toInt(), 0xFF5C3B1A.toInt(), 1920)
        c.paintBevel64(TileId.WOOD_DOOR, 0xFFC5945A.toInt(), 0xFF4F3114.toInt(), 3)
        c.paintRect64(TileId.WOOD_DOOR, 11f, 9f, 53f, 29f, 2.5f, 0xFF4F3114.toInt())
        c.paintHeightRect64(TileId.WOOD_DOOR, 11f, 9f, 53f, 29f, 2.5f, 0.30f)
        c.paintRect64(TileId.WOOD_DOOR, 14f, 12f, 50f, 26f, 1.5f, 0xFF3A4958.toInt())
        c.paintHeightRect64(TileId.WOOD_DOOR, 14f, 12f, 50f, 26f, 1.5f, 0.18f)
        c.paintLine64(TileId.WOOD_DOOR, 32f, 11f, 32f, 27f, 1.8f, 0xFF5C3B1A.toInt())
        c.paintLine64(TileId.WOOD_DOOR, 13f, 19f, 51f, 19f, 1.8f, 0xFF5C3B1A.toInt())
        c.paintHeightLine64(TileId.WOOD_DOOR, 32f, 11f, 32f, 27f, 1.8f, 0.62f)
        c.paintHeightLine64(TileId.WOOD_DOOR, 13f, 19f, 51f, 19f, 1.8f, 0.62f)
        c.paintRect64(TileId.WOOD_DOOR, 11f, 37f, 53f, 56f, 2.5f, 0xFF5C3B1A.toInt())
        c.paintHeightRect64(TileId.WOOD_DOOR, 11f, 37f, 53f, 56f, 2.5f, 0.30f)
        c.paintRect64(TileId.WOOD_DOOR, 14f, 40f, 50f, 53f, 1.5f, 0xFFA87A45.toInt())
        c.paintHeightRect64(TileId.WOOD_DOOR, 14f, 40f, 50f, 53f, 1.5f, 0.60f)
        c.paintCircle64(TileId.WOOD_DOOR, 50f, 33f, 3.0f, 0xFFCBD5E1.toInt())
        c.paintHeightDome64(TileId.WOOD_DOOR, 50f, 33f, 3.2f, 0.60f, 0.96f)

        // Iron Door
        c.fillCelBands(TileId.IRON_DOOR, 0xFFAEB9C5.toInt(), 0xFFD2DCE6.toInt(), 0xFFEBF1F7.toInt(), 1930, period = 3)
        c.fillHeightBands(TileId.IRON_DOOR, 1930, period = 3, base = 0.62f, amp = 0.05f)
        c.paintBevel64(TileId.IRON_DOOR, 0xFFFFFFFF.toInt(), 0xFF64748B.toInt(), 3)
        c.paintRect64(TileId.IRON_DOOR, 11f, 9f, 53f, 29f, 2.5f, 0xFF64748B.toInt())
        c.paintHeightRect64(TileId.IRON_DOOR, 11f, 9f, 53f, 29f, 2.5f, 0.30f)
        c.paintRect64(TileId.IRON_DOOR, 14f, 12f, 50f, 26f, 1.5f, 0xFF334155.toInt())
        c.paintHeightRect64(TileId.IRON_DOOR, 14f, 12f, 50f, 26f, 1.5f, 0.18f)
        for (bx in listOf(23f, 32f, 41f)) {
            c.paintLine64(TileId.IRON_DOOR, bx, 11f, bx, 27f, 1.6f, 0xFF94A3B8.toInt())
            c.paintHeightLine64(TileId.IRON_DOOR, bx, 11f, bx, 27f, 1.8f, 0.72f)
        }
        c.paintRect64(TileId.IRON_DOOR, 11f, 37f, 53f, 56f, 2.5f, 0xFF94A3B8.toInt())
        c.paintHeightRect64(TileId.IRON_DOOR, 11f, 37f, 53f, 56f, 2.5f, 0.34f)
        c.paintRect64(TileId.IRON_DOOR, 14f, 40f, 50f, 53f, 1.5f, 0xFFE2E8F0.toInt())
        c.paintHeightRect64(TileId.IRON_DOOR, 14f, 40f, 50f, 53f, 1.5f, 0.62f)
        c.paintCircle64(TileId.IRON_DOOR, 50f, 33f, 3.0f, 0xFF475569.toInt())
        c.paintHeightDome64(TileId.IRON_DOOR, 50f, 33f, 3.2f, 0.62f, 0.96f)

        // Stone Slab top & side
        c.paintStone64(TileId.STONE_SLAB_TOP, 0xFF9EA4AA.toInt(), 1940)
        c.paintBevel64(TileId.STONE_SLAB_TOP, 0xFFD0D6DC.toInt(), 0xFF6B7178.toInt(), 4)
        c.paintStone64(TileId.STONE_SLAB_SIDE, 0xFF989EA4.toInt(), 1950)
        c.paintLine64(TileId.STONE_SLAB_SIDE, 0f, 31f, 64f, 31f, 1.8f, 0xFF5D636A.toInt())
        c.paintLine64(TileId.STONE_SLAB_SIDE, 0f, 34f, 64f, 34f, 1.4f, 0xFFC5CBD2.toInt())
        c.paintHeightLine64(TileId.STONE_SLAB_SIDE, 0f, 31.5f, 64f, 31.5f, 2.2f, 0.16f)
        c.paintHeightLine64(TileId.STONE_SLAB_SIDE, 0f, 34.5f, 64f, 34.5f, 1.4f, 0.68f)

        // Ore Storage Blocks
        c.paintMetalBlock64(TileId.IRON_BLOCK, 0xFFDCE4EC.toInt(), 0xFFF8FAFC.toInt(), 0xFF8C98A8.toInt(), 1960)
        c.paintMetalBlock64(TileId.GOLD_BLOCK, 0xFFFCD34D.toInt(), 0xFFFEF08A.toInt(), 0xFFB45309.toInt(), 1970)
        c.paintMetalBlock64(TileId.DIAMOND_BLOCK, 0xFF22D3EE.toInt(), 0xFFA5F3FC.toInt(), 0xFF0E7490.toInt(), 1980)
        c.paintMetalBlock64(TileId.COPPER_BLOCK, 0xFFE07A4B.toInt(), 0xFFFDBA74.toInt(), 0xFF9A3412.toInt(), 2270)

        // Bookshelf side
        c.paintPlanks64(TileId.BOOKSHELF_SIDE, 0xFFB0844E.toInt(), 0xFF734F28.toInt(), 1990)
        val spines = intArrayOf(0xFFB91C1C.toInt(), 0xFF1D4ED8.toInt(), 0xFF15803D.toInt(), 0xFFD97706.toInt(), 0xFF6D28D9.toInt(), 0xFF7C2D12.toInt())
        for (sy in listOf(6f, 35f)) {
            c.paintRect64(TileId.BOOKSHELF_SIDE, 4f, sy, 60f, sy + 23f, 1.5f, 0xFF2A1D12.toInt())
            c.paintHeightRect64(TileId.BOOKSHELF_SIDE, 4f, sy, 60f, sy + 23f, 1.5f, 0.14f)
            var bx = 6f
            var idx = (sy.toInt())
            while (bx < 56f) {
                val bw = 5.5f + (idx % 2) * 2.0f
                val bh = if (idx % 3 == 0) 17f else 20f
                val scol = spines[idx % spines.size]
                c.paintRect64(TileId.BOOKSHELF_SIDE, bx, sy + (22f - bh), bx + bw - 0.8f, sy + 22f, 1.0f, scol)
                c.paintHeightRect64(TileId.BOOKSHELF_SIDE, bx, sy + (22f - bh), bx + bw - 0.8f, sy + 22f, 1.0f, if (idx % 2 == 0) 0.78f else 0.66f)
                c.paintLine64(TileId.BOOKSHELF_SIDE, bx + 1.2f, sy + (22f - bh) + 2f, bx + 1.2f, sy + 20f, 0.8f, warmHighlight(scol, 0.25f))
                c.paintLine64(TileId.BOOKSHELF_SIDE, bx + 0.8f, sy + (22f - bh) + 5f, bx + bw - 1.6f, sy + (22f - bh) + 5f, 0.9f, 0xFFFDE047.toInt())
                c.paintHeightLine64(TileId.BOOKSHELF_SIDE, bx + 0.8f, sy + (22f - bh) + 5f, bx + bw - 1.6f, sy + (22f - bh) + 5f, 0.8f, 0.84f)
                bx += bw
                idx++
            }
        }

        // TNT top, bottom, side & flash
        paintTntCaps(c, TileId.TNT_TOP, 0xFFDC2626.toInt(), 0xFF7F1D1D.toInt(), fuse = true)
        paintTntCaps(c, TileId.TNT_BOTTOM, 0xFFB91C1C.toInt(), 0xFF6B1818.toInt(), fuse = false)
        for (x in 0 until T) {
            val phase = (x % 16) / 16f
            val col = if (phase < 0.14f || phase > 0.86f) 0xFF991B1B.toInt() else if (phase < 0.5f) 0xFFEF4444.toInt() else 0xFFDC2626.toInt()
            val staveH = 0.28f + 0.42f * sin(phase * PI.toFloat())
            for (y in 0 until T) {
                c.setPx64(TileId.TNT_SIDE, x, y, col)
                c.setHeight64(TileId.TNT_SIDE, x, y, staveH)
            }
        }
        c.paintRect64(TileId.TNT_SIDE, 0f, 20f, 64f, 44f, 0f, 0xFFD1D5DB.toInt())
        c.paintRect64(TileId.TNT_SIDE, 0f, 22f, 64f, 42f, 0f, 0xFFF3F4F6.toInt())
        c.paintHeightRect64(TileId.TNT_SIDE, 0f, 20f, 64f, 44f, 0f, 0.80f)
        c.paintHeightRect64(TileId.TNT_SIDE, 0f, 22f, 64f, 42f, 0f, 0.86f)
        val ink = 0xFF111827.toInt()
        // Crisp vector "TNT"
        c.paintRect64(TileId.TNT_SIDE, 8f, 25f, 21f, 28.5f, 0.5f, ink)
        c.paintRect64(TileId.TNT_SIDE, 12.7f, 25f, 16.3f, 39f, 0.5f, ink)
        c.paintRect64(TileId.TNT_SIDE, 25f, 25f, 28.5f, 39f, 0.5f, ink)
        c.paintRect64(TileId.TNT_SIDE, 35.5f, 25f, 39f, 39f, 0.5f, ink)
        c.paintLine64(TileId.TNT_SIDE, 26.8f, 26.5f, 37.2f, 37.5f, 1.8f, ink)
        c.paintRect64(TileId.TNT_SIDE, 43f, 25f, 56f, 28.5f, 0.5f, ink)
        c.paintRect64(TileId.TNT_SIDE, 47.7f, 25f, 51.3f, 39f, 0.5f, ink)

        c.fillCelBands(TileId.TNT_FLASH, 0xFFE2E8F0.toInt(), 0xFFF8FAFC.toInt(), 0xFFFFFFFF.toInt(), 2280, period = 2)
        c.paintBevel64(TileId.TNT_FLASH, 0xFFFFFFFF.toInt(), 0xFFCBD5E1.toInt(), 4)

        // Terracotta Brick Block
        c.paintMasonry64(TileId.BRICK_BLOCK, 0xFFA44A3F.toInt(), 0xFFC9C4BC.toInt(), 2030, rows = 4, cols = 2, gap = 3.0f, radius = 2.6f)

        // Jukebox top & side
        c.paintPlanks64(TileId.JUKEBOX_TOP, 0xFF6B3E26.toInt(), 0xFF3F2213.toInt(), 2050)
        c.paintBevel64(TileId.JUKEBOX_TOP, 0xFF9C623D.toInt(), 0xFF2B170D.toInt(), 4)
        c.paintRect64(TileId.JUKEBOX_TOP, 18f, 28f, 46f, 36f, 2f, 0xFF0F172A.toInt())
        c.paintHeightRect64(TileId.JUKEBOX_TOP, 18f, 28f, 46f, 36f, 2f, 0.14f)
        c.paintLine64(TileId.JUKEBOX_TOP, 20f, 32f, 44f, 32f, 1.0f, 0xFF334155.toInt())

        c.paintPlanks64(TileId.JUKEBOX_SIDE, 0xFF6B3E26.toInt(), 0xFF3F2213.toInt(), 2060)
        c.paintBevel64(TileId.JUKEBOX_SIDE, 0xFF9C623D.toInt(), 0xFF2B170D.toInt(), 4)
        for (ly in listOf(16f, 29f, 42f)) {
            c.paintRect64(TileId.JUKEBOX_SIDE, 12f, ly, 52f, ly + 6f, 1.5f, 0xFF2B170D.toInt())
            c.paintHeightRect64(TileId.JUKEBOX_SIDE, 12f, ly, 52f, ly + 6f, 1.5f, 0.18f)
            c.paintLine64(TileId.JUKEBOX_SIDE, 13f, ly + 5f, 51f, ly + 5f, 1.2f, 0xFFD97706.toInt())
            c.paintHeightLine64(TileId.JUKEBOX_SIDE, 13f, ly + 5f, 51f, ly + 5f, 1.1f, 0.72f)
        }

        // Carved Pumpkin & Jack-o'-Lantern fronts
        for ((tid, fillCol) in listOf(
            TileId.CARVED_PUMPKIN_FRONT to 0xFF2B1708.toInt(),
            TileId.JACK_O_LANTERN_FRONT to 0xFFFEF08A.toInt(),
        )) {
            paintRibbedFruit(c, tid, 0xFFEA7B1E.toInt(), 0xFFB85611.toInt(), 0xFFFDBA74.toInt())
            // Angular glowing or dark carved face
            val eyeLxs = floatArrayOf(12f, 24f, 22f)
            val eyeRxs = floatArrayOf(40f, 52f, 42f)
            val eyeYs = floatArrayOf(26f, 26f, 16f)
            val noseXs = floatArrayOf(28f, 36f, 32f)
            val noseYs = floatArrayOf(36f, 36f, 29f)
            val mouthXs = floatArrayOf(11f, 19f, 23f, 29f, 33f, 41f, 45f, 53f, 48f, 16f)
            val mouthYs = floatArrayOf(42f, 46f, 41f, 46f, 41f, 46f, 41f, 42f, 52f, 52f)
            c.paintPoly64(tid, eyeLxs, eyeYs, fillCol)
            c.paintPoly64(tid, eyeRxs, eyeYs, fillCol)
            c.paintPoly64(tid, noseXs, noseYs, fillCol)
            c.paintPoly64(tid, mouthXs, mouthYs, fillCol)
            c.paintHeightPoly64(tid, eyeLxs, eyeYs, 0.14f)
            c.paintHeightPoly64(tid, eyeRxs, eyeYs, 0.14f)
            c.paintHeightPoly64(tid, noseXs, noseYs, 0.14f)
            c.paintHeightPoly64(tid, mouthXs, mouthYs, 0.14f)
        }

        // Redstone Wire Off / On (transparent cutout cross — kept flat via EXCLUDED_TILES)
        for (tid in listOf(TileId.REDSTONE_WIRE_OFF, TileId.REDSTONE_WIRE_ON)) {
            val isOn = tid == TileId.REDSTONE_WIRE_ON
            val core = if (isOn) 0xFFFF3B30.toInt() else 0xFF7F1D1D.toInt()
            val hi = if (isOn) 0xFFFCA5A5.toInt() else 0xFF450A0A.toInt()
            c.clearTile(tid, 0)
            c.paintRect64(tid, 0f, 27f, 64f, 37f, 2f, core)
            c.paintRect64(tid, 27f, 0f, 37f, 64f, 2f, core)
            c.paintCircle64(tid, 32f, 32f, 8.5f, core)
            c.paintCircle64(tid, 31f, 31f, 4.2f, hi)
        }

        // Redstone Torch
        c.paintRect64(TileId.REDSTONE_TORCH, 0f, 20f, 64f, 64f, 0f, 0xFF8C5E34.toInt())
        c.paintRect64(TileId.REDSTONE_TORCH, 0f, 20f, 22f, 64f, 0f, 0xFF6B4423.toInt())
        c.paintRect64(TileId.REDSTONE_TORCH, 0f, 14f, 64f, 21f, 0f, 0xFF991B1B.toInt())
        c.paintRect64(TileId.REDSTONE_TORCH, 0f, 6f, 64f, 15f, 0f, 0xFFFF2D20.toInt())
        c.paintRect64(TileId.REDSTONE_TORCH, 0f, 0f, 64f, 7f, 0f, 0xFFFFA8A8.toInt())
        c.paintHeightRect64(TileId.REDSTONE_TORCH, 0f, 20f, 64f, 64f, 0f, 0.56f)
        c.paintHeightRect64(TileId.REDSTONE_TORCH, 0f, 14f, 64f, 21f, 0f, 0.72f)

        // Lever Off (slot 226 reserved; world lever renders as 3D sculpted mesh)
        c.paintStone64(TileId.LEVER_OFF, 0xFF7A8088.toInt(), 2250)
        c.paintBevel64(TileId.LEVER_OFF, 0xFFAEB4BC.toInt(), 0xFF474C52.toInt(), 4)
        c.paintLine64(TileId.LEVER_OFF, 24f, 42f, 38f, 16f, 3.2f, 0xFF8C5E34.toInt())
        c.paintHeightLine64(TileId.LEVER_OFF, 24f, 42f, 38f, 16f, 3.2f, 0.80f)
        c.paintCircle64(TileId.LEVER_OFF, 38f, 16f, 4.5f, 0xFF475569.toInt())
        c.paintHeightDome64(TileId.LEVER_OFF, 38f, 16f, 4.8f, 0.78f, 0.96f)

        // Composter Side (vertical oak staves + twin dark timber/iron barrel bands)
        paintComposterTiles(c)
    }

    private fun paintComposterTiles(c: AtlasCanvas) {
        val woodLight = 0xFFB8834C.toInt()
        val woodMid = 0xFF946133.toInt()
        val woodDark = 0xFF6B4321.toInt()
        val woodSeam = 0xFF422611.toInt()
        val hoopBody = 0xFF4A311D.toInt()
        val hoopHi = 0xFF6E4B2E.toInt()
        val hoopDark = 0xFF2B1B0E.toInt()

        // COMPOSTER_SIDE: 4 vertical chamfered barrel staves + twin horizontal hoops
        for (x in 0 until T) {
            val local = x % 16
            val staveIdx = x / 16
            val baseCol = when {
                local == 0 || local == 15 -> woodSeam
                local in 1..4 -> if (staveIdx % 2 == 0) woodLight else woodMid
                local in 12..14 -> woodDark
                else -> woodMid
            }
            val staveH = when {
                local == 0 || local == 15 -> 0.24f
                local == 1 || local == 14 -> 0.48f
                else -> 0.62f + if (staveIdx % 2 == 0) 0.04f else 0f
            }
            for (y in 0 until T) {
                val grain = if (((x * 13 + y * 5) and 31) < 3) coolShadow(baseCol, 0.08f) else baseCol
                c.setPx64(TileId.COMPOSTER_SIDE, x, y, grain)
                c.setHeight64(TileId.COMPOSTER_SIDE, x, y, staveH)
            }
        }
        c.paintBevel64(TileId.COMPOSTER_SIDE, warmHighlight(woodLight, 0.12f), woodSeam, 3)
        for (bandY in listOf(12f, 44f)) {
            c.paintRect64(TileId.COMPOSTER_SIDE, 0f, bandY, 64f, bandY + 8f, 0f, hoopBody)
            c.paintHeightRect64(TileId.COMPOSTER_SIDE, 0f, bandY, 64f, bandY + 8f, 0f, 0.84f)
            c.paintLine64(TileId.COMPOSTER_SIDE, 0f, bandY + 1.2f, 64f, bandY + 1.2f, 1.2f, hoopHi)
            c.paintLine64(TileId.COMPOSTER_SIDE, 0f, bandY + 7.0f, 64f, bandY + 7.0f, 1.3f, hoopDark)
            for (rx in listOf(8f, 24f, 40f, 56f)) {
                c.paintCircle64(TileId.COMPOSTER_SIDE, rx, bandY + 4f, 2.0f, 0xFF94A3B8.toInt())
                c.paintHeightDome64(TileId.COMPOSTER_SIDE, rx, bandY + 4f, 2.2f, 0.82f, 0.96f)
            }
        }

        // COMPOSTER_TOP: thick wooden bin rim framing a recessed shaded interior (used in isometric icon & rim)
        c.paintPlanks64(TileId.COMPOSTER_TOP, woodMid, woodDark, 2310)
        c.paintBevel64(TileId.COMPOSTER_TOP, woodLight, woodSeam, 4)
        c.paintRect64(TileId.COMPOSTER_TOP, 8f, 8f, 56f, 56f, 1.5f, 0xFF3A2312.toInt())
        c.paintHeightRect64(TileId.COMPOSTER_TOP, 8f, 8f, 56f, 56f, 1.5f, 0.18f)
        c.paintRect64(TileId.COMPOSTER_TOP, 12f, 12f, 52f, 52f, 1.0f, 0xFF28170B.toInt())
        c.paintHeightRect64(TileId.COMPOSTER_TOP, 12f, 12f, 52f, 52f, 1.0f, 0.10f)
        // Subtle slat lines on the recessed wooden bottom
        for (sy in listOf(22f, 32f, 42f)) {
            c.paintLine64(TileId.COMPOSTER_TOP, 13f, sy, 51f, sy, 1.1f, 0xFF1D1007.toInt())
        }

        // COMPOSTER_FILL: rich organic mulch with dark loam, green chopped foliage, and golden straw flecks
        c.fillCelBands(TileId.COMPOSTER_FILL, 0xFF472F1B.toInt(), 0xFF5E3F24.toInt(), 0xFF734F2E.toInt(), 2320, period = 3)
        c.fillHeightBands(TileId.COMPOSTER_FILL, 2320, period = 3, base = 0.46f, amp = 0.16f)
        val r = kotlin.random.Random(2321)
        val leafPalette = intArrayOf(
            0xFF3E7A2E.toInt(),
            0xFF5B9E3A.toInt(),
            0xFF84B844.toInt(),
            0xFFC29B48.toInt(),
            0xFF382212.toInt(),
        )
        for (i in 0 until 26) {
            val px = 5f + r.nextFloat() * 54f
            val py = 5f + r.nextFloat() * 54f
            val pr = 2.0f + r.nextFloat() * 3.2f
            val col = leafPalette[i % leafPalette.size]
            c.paintCircle64(TileId.COMPOSTER_FILL, px, py, pr, col)
            c.paintHeightDome64(TileId.COMPOSTER_FILL, px, py, pr + 0.5f, 0.48f, if (i % 5 == 4) 0.34f else 0.78f)
        }
        // Organic straw & twig fibers across the mulch
        for (i in 0 until 10) {
            val x0 = 6f + r.nextFloat() * 44f
            val y0 = 6f + r.nextFloat() * 44f
            val x1 = (x0 + (r.nextFloat() - 0.5f) * 16f).coerceIn(4f, 60f)
            val y1 = (y0 + (r.nextFloat() - 0.5f) * 16f).coerceIn(4f, 60f)
            val col = if (i % 2 == 0) 0xFFD4AD5A.toInt() else 0xFF65A30D.toInt()
            c.paintLine64(TileId.COMPOSTER_FILL, x0, y0, x1, y1, 1.6f, col)
            c.paintHeightLine64(TileId.COMPOSTER_FILL, x0, y0, x1, y1, 1.5f, 0.84f)
        }
        c.paintBevel64(TileId.COMPOSTER_FILL, 0xFF855E38.toInt(), 0xFF2E1C0E.toInt(), 2)
    }

    private fun paintTntCaps(c: AtlasCanvas, tileId: Int, body: Int, rim: Int, fuse: Boolean) {
        c.clearTile(tileId, body)
        for (i in 0 until 4) {
            val p = i * 16f
            c.paintLine64(tileId, p, 0f, p, 64f, 1.5f, rim)
            c.paintLine64(tileId, 0f, p, 64f, p, 1.5f, rim)
            c.paintHeightLine64(tileId, p, 0f, p, 64f, 1.8f, 0.28f)
            c.paintHeightLine64(tileId, 0f, p, 64f, p, 1.8f, 0.28f)
        }
        c.paintBevel64(tileId, warmHighlight(body, 0.2f), rim, 3)
        if (fuse) {
            c.paintCircle64(tileId, 32f, 32f, 9f, 0xFF1F2937.toInt())
            c.paintCircle64(tileId, 32f, 32f, 4.5f, 0xFFE5E7EB.toInt())
            c.paintCircle64(tileId, 30f, 30f, 2.0f, 0xFFFFFFFF.toInt())
            c.paintHeightDome64(tileId, 32f, 32f, 9.2f, 0.50f, 0.22f)
            c.paintHeightDome64(tileId, 32f, 32f, 4.6f, 0.22f, 0.88f)
        }
    }
}
