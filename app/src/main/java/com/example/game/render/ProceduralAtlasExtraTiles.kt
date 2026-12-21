package com.example.game.render

import com.example.game.core.TileId
import kotlin.math.abs
import kotlin.random.Random

/**
 * Extended procedural atlas tiles: saplings, portal/dragon/workbench, mob swatches,
 * overworld natural blocks, tree sets, furnace/fire, deepslate ores, cactus, and flora.
 */
internal object ProceduralAtlasExtraTiles {
    fun paint(c: AtlasCanvas) {
        // Saplings (oak, spruce, jungle)
        val saplingCols = listOf(
            TileId.SAPLING_OAK to 0xFF4ADE80.toInt(),
            TileId.SAPLING_SPRUCE to 0xFF15803D.toInt(),
            TileId.SAPLING_JUNGLE to 0xFF84CC16.toInt(),
        )
        for ((tid, leafCol) in saplingCols) {
            for (y in 0..15) for (x in 0..15) c.setPx(tid, x, y, 0x00000000)
            for (y in 8..15) {
                c.setPx(tid, 7, y, 0xFF6B4728.toInt())
                c.setPx(tid, 8, y, 0xFF52351C.toInt())
            }
            for (y in 2..9) for (x in 4..11) {
                if (abs(x - 7.5f) + abs(y - 5.5f) <= 4.6f) {
                    c.setPx(tid, x, y, leafCol)
                }
            }
        }

        // End Portal Frame, Swirling Vortex, Dragon Egg & Workbench
        c.fillNoise(TileId.PORTAL_FRAME, 0xFF1E3A3F.toInt(), 8, 1320)
        c.drawBorder(TileId.PORTAL_FRAME, 0xFF14B8A6.toInt(), 0)
        c.drawBorder(TileId.PORTAL_FRAME, 0xFFE3E0A8.toInt(), 2)
        for (y in 6..9) for (x in 6..9) c.setPx(TileId.PORTAL_FRAME, x, y, 0xFF34D399.toInt())

        c.fillNoise(TileId.PORTAL_VORTEX, 0xDD1E0836.toInt(), 12, 1321)
        for (y in 0..15) for (x in 0..15) {
            val d = (x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)
            if (d in 14f..28f || d < 6f) c.setPx(TileId.PORTAL_VORTEX, x, y, 0xEEC084FC.toInt())
            else if (d in 36f..50f) c.setPx(TileId.PORTAL_VORTEX, x, y, 0xEE38BDF8.toInt())
        }

        c.fillNoise(TileId.DRAGON_EGG, 0xFF190C2B.toInt(), 10, 1322)
        c.drawBorder(TileId.DRAGON_EGG, 0xFFC084FC.toInt(), 1)
        for (i in 4..11 step 3) {
            c.setPx(TileId.DRAGON_EGG, i, 6, 0xFFE879F9.toInt())
            c.setPx(TileId.DRAGON_EGG, i + 1, 10, 0xFFA78BFA.toInt())
        }

        c.fillNoise(TileId.CRAFT_TABLE, 0xFFB0844E.toInt(), 10, 1323)
        c.drawBorder(TileId.CRAFT_TABLE, 0xFF5C3E22.toInt(), 0)
        for (i in 0..15) {
            c.setPx(TileId.CRAFT_TABLE, i, 5, 0xFF5C3E22.toInt())
            c.setPx(TileId.CRAFT_TABLE, i, 10, 0xFF5C3E22.toInt())
            c.setPx(TileId.CRAFT_TABLE, 5, i, 0xFF5C3E22.toInt())
            c.setPx(TileId.CRAFT_TABLE, 10, i, 0xFF5C3E22.toInt())
        }

        // Workbench side: framed oak paneling with iron tool rack, saw & hammer
        c.fillNoise(TileId.CRAFT_TABLE_SIDE, 0xFFA47844.toInt(), 9, 1324)
        c.drawBorder(TileId.CRAFT_TABLE_SIDE, 0xFF5C3E22.toInt(), 0)
        c.drawBorder(TileId.CRAFT_TABLE_SIDE, 0xFF704C2B.toInt(), 1)
        for (x in 2..13) {
            c.setPx(TileId.CRAFT_TABLE_SIDE, x, 3, 0xFF334155.toInt())
            c.setPx(TileId.CRAFT_TABLE_SIDE, x, 13, 0xFF5C3E22.toInt())
        }
        c.setPx(TileId.CRAFT_TABLE_SIDE, 4, 3, 0xFF94A3B8.toInt())
        c.setPx(TileId.CRAFT_TABLE_SIDE, 11, 3, 0xFF94A3B8.toInt())
        // Left tool: Hand saw (mahogany handle + serrated steel blade)
        for (x in 3..5) {
            c.setPx(TileId.CRAFT_TABLE_SIDE, x, 4, 0xFF78350F.toInt())
            c.setPx(TileId.CRAFT_TABLE_SIDE, x, 5, 0xFFB45309.toInt())
        }
        for (y in 6..12) {
            c.setPx(TileId.CRAFT_TABLE_SIDE, 4, y, 0xFF94A3B8.toInt())
            c.setPx(TileId.CRAFT_TABLE_SIDE, 5, y, 0xFFDCE4EC.toInt())
            if (y % 2 == 0) c.setPx(TileId.CRAFT_TABLE_SIDE, 6, y, 0xFFE2E8F0.toInt())
        }
        // Right tool: Carpenter's hammer (bevelled iron head + oak handle)
        for (x in 9..13) {
            c.setPx(TileId.CRAFT_TABLE_SIDE, x, 5, 0xFFDCE4EC.toInt())
            c.setPx(TileId.CRAFT_TABLE_SIDE, x, 6, 0xFF64748B.toInt())
        }
        c.setPx(TileId.CRAFT_TABLE_SIDE, 13, 5, 0xFF94A3B8.toInt())
        for (y in 7..12) {
            c.setPx(TileId.CRAFT_TABLE_SIDE, 11, y, if (y % 2 == 0) 0xFF7C4A21.toInt() else 0xFF9C6234.toInt())
        }

        // Mob & Dragon swatches
        c.fillNoise(TileId.FUR_COW, 0xFF543C2D.toInt(), 12, 1330)
        for (y in 2..6) for (x in 2..7) c.setPx(TileId.FUR_COW, x, y, 0xFFF1EEE8.toInt())
        for (y in 9..13) for (x in 9..13) c.setPx(TileId.FUR_COW, x, y, 0xFFF1EEE8.toInt())
        c.fillNoise(TileId.FUR_SHEEP, 0xFFF5F3EE.toInt(), 8, 1331)
        c.fillNoise(TileId.FUR_PIG, 0xFFF49BB4.toInt(), 10, 1332)
        c.fillNoise(TileId.FUR_CHICKEN, 0xFFF8FAFC.toInt(), 6, 1333)
        c.fillNoise(TileId.FUR_PANDA, 0xFFF8FAFC.toInt(), 6, 1334)
        for (y in 0..5) for (x in 0..15) c.setPx(TileId.FUR_PANDA, x, y, 0xFF1F2937.toInt())
        c.fillNoise(TileId.FUR_FROG, 0xFF4ADE80.toInt(), 14, 1335)
        c.fillNoise(TileId.FUR_POLAR, 0xFFE2E8F0.toInt(), 8, 1336)
        c.fillNoise(TileId.DRAGON_SCALE, 0xFF181426.toInt(), 12, 1337)
        c.drawBorder(TileId.DRAGON_SCALE, 0xFF4C1D95.toInt(), 0)
        for (y in 4..11 step 4) for (x in 3..12 step 4) c.setPx(TileId.DRAGON_SCALE, x, y, 0xFFA855F7.toInt())

        // Overworld natural block tiles (113..134)
        c.fillNoise(TileId.MYCELIUM_TOP, 0xFF7D6B82.toInt(), 15, 1400)
        run {
            val r = Random(1400)
            for (i in 0..20) c.setPx(TileId.MYCELIUM_TOP, r.nextInt(16), r.nextInt(16), 0xFF9E8CA3.toInt())
        }
        c.fillNoise(TileId.MYCELIUM_SIDE, 0xFF7E5535.toInt(), 12, 1401)
        run {
            val r = Random(1401)
            for (x in 0..15) for (y in 0 until (3 + r.nextInt(2))) c.setPx(TileId.MYCELIUM_SIDE, x, y, c.jitter(0xFF7D6B82.toInt(), 12, r))
        }
        c.fillNoise(TileId.PODZOL_TOP, 0xFF6B4E2B.toInt(), 16, 1402)
        run {
            val r = Random(1402)
            for (i in 0..24) c.setPx(TileId.PODZOL_TOP, r.nextInt(16), r.nextInt(16), 0xFF8C6233.toInt())
        }
        c.fillNoise(TileId.PODZOL_SIDE, 0xFF7E5535.toInt(), 12, 1403)
        run {
            val r = Random(1403)
            for (x in 0..15) for (y in 0 until (3 + r.nextInt(2))) c.setPx(TileId.PODZOL_SIDE, x, y, c.jitter(0xFF6B4E2B.toInt(), 12, r))
        }
        c.fillNoise(TileId.COARSE_DIRT, 0xFF6F4D31.toInt(), 20, 1404)
        run {
            val r = Random(1404)
            for (i in 0..22) c.setPx(TileId.COARSE_DIRT, r.nextInt(16), r.nextInt(16), 0xFF867E77.toInt())
        }
        c.fillNoise(TileId.RED_SAND, 0xFFC76832.toInt(), 15, 1405)
        c.fillBricks(TileId.COBBLED_DEEPSLATE, 0xFF424752.toInt(), 0xFF282B33.toInt(), 1406)
        c.fillNoise(TileId.DIORITE, 0xFFC9C9C4.toInt(), 22, 1407)
        run {
            val r = Random(1407)
            for (i in 0..26) c.setPx(TileId.DIORITE, r.nextInt(16), r.nextInt(16), 0xFF8B8D8F.toInt())
        }
        c.fillNoise(TileId.ANDESITE, 0xFF83868A.toInt(), 18, 1408)
        c.fillNoise(TileId.TUFF, 0xFF6B6F68.toInt(), 16, 1409)
        c.fillNoise(TileId.CALCITE, 0xFFE6E8E2.toInt(), 10, 1410)
        c.drawBorder(TileId.CALCITE, 0xFFD0D4CC.toInt(), 1)
        c.fillOre(TileId.COPPER_ORE, 0xFF868C94.toInt(), 0xFFD47B52.toInt(), 0xFF4ADE80.toInt(), 1411)
        c.fillNoise(TileId.ICE, 0xC893C5FD.toInt(), 14, 1412)
        c.drawBorder(TileId.ICE, 0xDCE0F2FE.toInt(), 0)
        for (i in 3..10) c.setPx(TileId.ICE, i, 13 - i, 0xEEFFFFFF.toInt())
        c.fillNoise(TileId.BLUE_ICE, 0xEE60A5FA.toInt(), 14, 1413)
        c.drawBorder(TileId.BLUE_ICE, 0xFFBFDBFE.toInt(), 0)
        // Short grass (alpha cutout tufts)
        for (y in 0..15) for (x in 0..15) c.setPx(TileId.SHORT_GRASS, x, y, 0x00000000)
        run {
            val r = Random(1414)
            for (bx in listOf(2, 5, 7, 10, 13)) {
                val h = 6 + r.nextInt(7)
                for (y in (16 - h)..15) {
                    val col = if (y < 16 - h + 3) 0xFF84CC16.toInt() else 0xFF4D7C0F.toInt()
                    c.setPx(TileId.SHORT_GRASS, bx, y, col)
                    if (y < 13 && r.nextFloat() < 0.35f) c.setPx(TileId.SHORT_GRASS, bx + 1, y, col)
                }
            }
        }
        // Melon & Pumpkin
        c.fillNoise(TileId.MELON_TOP, 0xFF65A30D.toInt(), 14, 1415)
        for (x in 0..15 step 4) for (y in 0..15) c.setPx(TileId.MELON_TOP, x, y, 0xFF3F6212.toInt())
        c.fillNoise(TileId.MELON_SIDE, 0xFF65A30D.toInt(), 12, 1416)
        for (x in 0..15 step 4) for (y in 0..15) c.setPx(TileId.MELON_SIDE, x, y, 0xFF3F6212.toInt())
        c.fillNoise(TileId.PUMPKIN_TOP, 0xFFEA7B1E.toInt(), 12, 1417)
        for (y in 6..9) for (x in 6..9) c.setPx(TileId.PUMPKIN_TOP, x, y, 0xFF6B4E2B.toInt())
        c.fillNoise(TileId.PUMPKIN_SIDE, 0xFFEA7B1E.toInt(), 14, 1418)
        for (x in 0..15 step 4) for (y in 0..15) c.setPx(TileId.PUMPKIN_SIDE, x, y, 0xFFB85611.toInt())
        // Sculk
        c.fillNoise(TileId.SCULK, 0xFF0A2229.toInt(), 8, 1419)
        run {
            val r = Random(1419)
            for (i in 0..24) c.setPx(TileId.SCULK, r.nextInt(16), r.nextInt(16), if (i % 3 == 0) 0xFF2DD4BF.toInt() else 0xFF0E7490.toInt())
        }
        // Dead Coral & Amethyst Cluster
        c.fillNoise(TileId.DEAD_CORAL, 0xFF8C8684.toInt(), 20, 1420)
        for (y in 0..15) for (x in 0..15) c.setPx(TileId.AMETHYST_CLUSTER, x, y, 0x00000000)
        for (y in 5..15) {
            c.setPx(TileId.AMETHYST_CLUSTER, 6, y, 0xFF9333EA.toInt())
            c.setPx(TileId.AMETHYST_CLUSTER, 7, y, 0xFFC084FC.toInt())
            c.setPx(TileId.AMETHYST_CLUSTER, 8, y, 0xFFE879F9.toInt())
            if (y >= 8) {
                c.setPx(TileId.AMETHYST_CLUSTER, 3, y, 0xFF7E22CE.toInt())
                c.setPx(TileId.AMETHYST_CLUSTER, 4, y, 0xFFA855F7.toInt())
                c.setPx(TileId.AMETHYST_CLUSTER, 11, y, 0xFF9333EA.toInt())
                c.setPx(TileId.AMETHYST_CLUSTER, 12, y, 0xFFC084FC.toInt())
            }
        }
        c.setPx(TileId.AMETHYST_CLUSTER, 7, 3, 0xFFF5D0FE.toInt())
        c.setPx(TileId.AMETHYST_CLUSTER, 7, 4, 0xFFE879F9.toInt())

        // Full tree-set & bamboo plank tiles (135..145)
        fun paintPlanks(tileId: Int, bodyCol: Int, seamCol: Int, seed: Int) {
            val r = Random(seed)
            for (y in 0..15) for (x in 0..15) {
                val seam = (y % 4 == 0) || (x == ((y / 4) * 5 + 3) % 16)
                c.setPx(tileId, x, y, if (seam) seamCol else c.jitter(bodyCol, 9, r))
            }
        }
        fun paintLeaves(tileId: Int, darkCol: Int, midCol: Int, lightCol: Int, seed: Int) {
            val r = Random(seed)
            for (y in 0..15) for (x in 0..15) {
                val v = r.nextFloat()
                val col = when {
                    v < 0.2f -> darkCol
                    v < 0.65f -> midCol
                    else -> lightCol
                }
                c.setPx(tileId, x, y, c.jitter(col, 10, r))
            }
        }
        fun paintSapling(tileId: Int, barkLeft: Int, barkRight: Int, leafCol: Int) {
            for (y in 0..15) for (x in 0..15) c.setPx(tileId, x, y, 0x00000000)
            for (y in 8..15) {
                c.setPx(tileId, 7, y, barkLeft)
                c.setPx(tileId, 8, y, barkRight)
            }
            for (y in 2..9) for (x in 4..11) {
                if (abs(x - 7.5f) + abs(y - 5.5f) <= 4.6f) c.setPx(tileId, x, y, leafCol)
            }
        }
        fun paintLogSet(topId: Int, sideId: Int, ringOuter: Int, ringLight: Int, ringDark: Int, barkA: Int, barkB: Int, seed: Int) {
            val r = Random(seed)
            for (y in 0..15) for (x in 0..15) {
                val ring = maxOf(abs(x - 7.5f), abs(y - 7.5f)).toInt()
                val col = when {
                    ring >= 7 -> ringOuter
                    ring % 2 == 0 -> ringLight
                    else -> ringDark
                }
                c.setPx(topId, x, y, c.jitter(col, 8, r))
                val bark = if ((x + r.nextInt(2)) % 3 == 0) barkA else barkB
                c.setPx(sideId, x, y, c.jitter(bark, 9, r))
            }
        }

        paintPlanks(TileId.BIRCH_PLANKS, 0xFFD7C9A3.toInt(), 0xFFB09E73.toInt(), 1501)
        paintLeaves(TileId.BIRCH_LEAVES, 0xFF4F7D30.toInt(), 0xFF6B9E44.toInt(), 0xFF88BF5A.toInt(), 1502)
        paintSapling(TileId.SAPLING_BIRCH, 0xFFDAD5C8.toInt(), 0xFFB8B0A0.toInt(), 0xFF86EFAC.toInt())

        paintPlanks(TileId.SPRUCE_PLANKS, 0xFF6A4B30.toInt(), 0xFF4B331F.toInt(), 1503)
        paintLeaves(TileId.SPRUCE_LEAVES, 0xFF1B4332.toInt(), 0xFF245940.toInt(), 0xFF2D6E4E.toInt(), 1504)

        paintPlanks(TileId.JUNGLE_PLANKS, 0xFFA97852.toInt(), 0xFF7C5438.toInt(), 1505)
        paintLeaves(TileId.JUNGLE_LEAVES, 0xFF3F6E24.toInt(), 0xFF55942E.toInt(), 0xFF6FB33A.toInt(), 1506)

        paintPlanks(TileId.MANGROVE_PLANKS, 0xFF7B3438.toInt(), 0xFF542024.toInt(), 1507)
        paintLeaves(TileId.MANGROVE_LEAVES, 0xFF3B5E2A.toInt(), 0xFF4E7A38.toInt(), 0xFF639447.toInt(), 1508)
        paintSapling(TileId.SAPLING_MANGROVE, 0xFF6D2E32.toInt(), 0xFF4A1D20.toInt(), 0xFF639447.toInt())

        paintPlanks(TileId.BAMBOO_PLANKS, 0xFFD8BE6E.toInt(), 0xFF9B883A.toInt(), 1509)

        // Furnace & Fire tiles (146..149)
        c.fillNoise(TileId.FURNACE_TOP, 0xFF6B7078.toInt(), 16, 1601)
        c.drawBorder(TileId.FURNACE_TOP, 0xFF454950.toInt(), 2)
        c.fillNoise(TileId.FURNACE_SIDE, 0xFF7D8288.toInt(), 14, 1602)
        c.drawBorder(TileId.FURNACE_SIDE, 0xFF52565E.toInt(), 1)
        c.fillNoise(TileId.FURNACE_FRONT, 0xFF7D8288.toInt(), 14, 1603)
        c.drawBorder(TileId.FURNACE_FRONT, 0xFF454950.toInt(), 1)
        for (y in 4..6) for (x in 4..11) c.setPx(TileId.FURNACE_FRONT, x, y, 0xFF262A30.toInt())
        for (y in 9..13) for (x in 4..11) {
            val col = when {
                y == 9 || y == 13 || x == 4 || x == 11 -> 0xFF1F2329.toInt()
                y == 12 && x in 6..9 -> 0xFFFACC15.toInt()
                y >= 11 -> 0xFFFB923C.toInt()
                else -> 0xFF9A3412.toInt()
            }
            c.setPx(TileId.FURNACE_FRONT, x, y, col)
        }
        for (y in 0..15) for (x in 0..15) c.setPx(TileId.FIRE, x, y, 0x00000000)
        run {
            val r = Random(1604)
            for (x in 1..14) {
                val dist = abs(x - 7.5f)
                val height = (13 - dist * 1.15f + r.nextInt(4)).toInt().coerceIn(3, 15)
                for (y in (16 - height)..15) {
                    val col = when {
                        y >= 13 && dist < 4.5f -> 0xFFFEF08A.toInt()
                        y >= 10 && dist < 5.5f -> 0xFFFACC15.toInt()
                        y >= 6 -> 0xFFFB923C.toInt()
                        else -> 0xFFEA580C.toInt()
                    }
                    c.setPx(TileId.FIRE, x, y, col)
                }
            }
        }

        // 4 extra tree families (150..169)
        paintLogSet(TileId.ACACIA_TOP, TileId.ACACIA_SIDE, 0xFF5A544E.toInt(), 0xFFBA683B.toInt(), 0xFF9C5129.toInt(), 0xFF5C5650.toInt(), 0xFF706961.toInt(), 1701)
        paintPlanks(TileId.ACACIA_PLANKS, 0xFFBA683B.toInt(), 0xFF8C4823.toInt(), 1702)
        paintLeaves(TileId.ACACIA_LEAVES, 0xFF526D1F.toInt(), 0xFF6E8E2A.toInt(), 0xFF88AA38.toInt(), 1703)
        paintSapling(TileId.SAPLING_ACACIA, 0xFF69625A.toInt(), 0xFF4F4943.toInt(), 0xFF84A938.toInt())

        paintLogSet(TileId.DARK_OAK_TOP, TileId.DARK_OAK_SIDE, 0xFF281E12.toInt(), 0xFF563D24.toInt(), 0xFF422E1A.toInt(), 0xFF2E2215.toInt(), 0xFF3E2F1E.toInt(), 1704)
        paintPlanks(TileId.DARK_OAK_PLANKS, 0xFF472F1B.toInt(), 0xFF2D1D10.toInt(), 1705)
        paintLeaves(TileId.DARK_OAK_LEAVES, 0xFF1D4015.toInt(), 0xFF2B5B20.toInt(), 0xFF3B752D.toInt(), 1706)
        paintSapling(TileId.SAPLING_DARK_OAK, 0xFF3C2D1C.toInt(), 0xFF281E12.toInt(), 0xFF3A752C.toInt())

        paintLogSet(TileId.CHERRY_TOP, TileId.CHERRY_SIDE, 0xFF321B21.toInt(), 0xFFE5B4B0.toInt(), 0xFFC79592.toInt(), 0xFF371E24.toInt(), 0xFF4E2D36.toInt(), 1707)
        paintPlanks(TileId.CHERRY_PLANKS, 0xFFE5B4B0.toInt(), 0xFFB88885.toInt(), 1708)
        paintLeaves(TileId.CHERRY_LEAVES, 0xFFD97DA1.toInt(), 0xFFF2A7C3.toInt(), 0xFFFBCFE0.toInt(), 1709)
        paintSapling(TileId.SAPLING_CHERRY, 0xFF4E2D36.toInt(), 0xFF371E24.toInt(), 0xFFF9A8D4.toInt())

        paintLogSet(TileId.PALE_OAK_TOP, TileId.PALE_OAK_SIDE, 0xFF494440.toInt(), 0xFFD9D2CC.toInt(), 0xFFBDB5AE.toInt(), 0xFF524D49.toInt(), 0xFF6A645F.toInt(), 1710)
        paintPlanks(TileId.PALE_OAK_PLANKS, 0xFFD9D2CC.toInt(), 0xFFAFA79F.toInt(), 1711)
        paintLeaves(TileId.PALE_OAK_LEAVES, 0xFF70766D.toInt(), 0xFF8C9289.toInt(), 0xFFA6ADA3.toInt(), 1712)
        paintSapling(TileId.SAPLING_PALE_OAK, 0xFF5D5753.toInt(), 0xFF494440.toInt(), 0xFFA3ACA0.toInt())

        // 8 Deepslate Ores (170..177)
        val slateBase = 0xFF3D414A.toInt()
        c.fillOre(TileId.DEEPSLATE_COAL_ORE, slateBase, 0xFF1F2227.toInt(), 0xFF111316.toInt(), 1720)
        c.fillOre(TileId.DEEPSLATE_COPPER_ORE, slateBase, 0xFFD47B52.toInt(), 0xFF4ADE80.toInt(), 1721)
        c.fillOre(TileId.DEEPSLATE_IRON_ORE, slateBase, 0xFFD4AF92.toInt(), 0xFFF2D6BE.toInt(), 1722)
        c.fillOre(TileId.DEEPSLATE_GOLD_ORE, slateBase, 0xFFF5C542.toInt(), 0xFFFEF08A.toInt(), 1723)
        c.fillOre(TileId.DEEPSLATE_REDSTONE_ORE, slateBase, 0xFFE53935.toInt(), 0xFFFF8A80.toInt(), 1724)
        c.fillOre(TileId.DEEPSLATE_LAPIS_ORE, slateBase, 0xFF2B6CB0.toInt(), 0xFF60A5FA.toInt(), 1725)
        c.fillOre(TileId.DEEPSLATE_DIAMOND_ORE, slateBase, 0xFF22D3EE.toInt(), 0xFFA5F3FC.toInt(), 1726)
        c.fillOre(TileId.DEEPSLATE_EMERALD_ORE, slateBase, 0xFF10B981.toInt(), 0xFF6EE7B7.toInt(), 1727)

        // Smooth Basalt & Cactus (178..180)
        run {
            val r = Random(1730)
            for (y in 0..15) for (x in 0..15) {
                val band = if ((x + y) % 5 == 0) 0xFF3A3B43.toInt() else 0xFF484952.toInt()
                c.setPx(TileId.SMOOTH_BASALT, x, y, c.jitter(band, 8, r))
            }
            c.drawBorder(TileId.SMOOTH_BASALT, 0xFF32333A.toInt(), 0)
        }
        c.fillNoise(TileId.CACTUS_TOP, 0xFF4E8C3E.toInt(), 10, 1731)
        c.drawBorder(TileId.CACTUS_TOP, 0xFF2D5923.toInt(), 1)
        run {
            val r = Random(1732)
            for (y in 0..15) for (x in 0..15) {
                val stripe = if (x % 4 == 0) 0xFF2F5E24.toInt() else 0xFF4B8A3A.toInt()
                c.setPx(TileId.CACTUS_SIDE, x, y, c.jitter(stripe, 9, r))
            }
            for ((sx, sy) in listOf(2 to 3, 10 to 5, 6 to 10, 14 to 12, 3 to 13)) {
                c.setPx(TileId.CACTUS_SIDE, sx, sy, 0xFF1F3818.toInt())
                c.setPx(TileId.CACTUS_SIDE, sx + 1, sy, 0xFFE6DEC8.toInt())
            }
        }

        // Transparent cutout flora (181..187)
        for (id in TileId.SUGAR_CANE..TileId.KELP) {
            for (y in 0..15) for (x in 0..15) c.setPx(id, x, y, 0x00000000)
        }
        for (sx in listOf(3, 7, 12)) {
            for (y in 0..15) {
                val node = (y == 4 || y == 9 || y == 14)
                val col = if (node) 0xFFAAD676.toInt() else 0xFF79B446.toInt()
                c.setPx(TileId.SUGAR_CANE, sx, y, col)
                c.setPx(TileId.SUGAR_CANE, sx + 1, y, if (node) 0xFF8CC45B.toInt() else 0xFF609634.toInt())
            }
        }
        for (y in 5..15) {
            c.setPx(TileId.FERN, 7, y, 0xFF3E7828.toInt())
            c.setPx(TileId.FERN, 8, y, 0xFF4D8E34.toInt())
        }
        for ((dx, dy) in listOf(-4 to 6, 4 to 6, -5 to 9, 5 to 9, -4 to 12, 4 to 12, -2 to 4, 2 to 4)) {
            val steps = abs(dx)
            for (s in 1..steps) {
                val px = 7 + if (dx > 0) s else -s
                val py = (dy + (s / 2)).coerceIn(0, 15)
                c.setPx(TileId.FERN, px, py, if (s % 2 == 0) 0xFF65A844.toInt() else 0xFF4D8E34.toInt())
            }
        }
        for (y in 8..15) c.setPx(TileId.POPPY, 8, y, 0xFF3F7E2C.toInt())
        c.setPx(TileId.POPPY, 7, 12, 0xFF4F9A3F.toInt())
        for (y in 4..7) for (x in 6..10) {
            if (abs(x - 8) + abs(y - 5.5f) <= 2.6f) {
                c.setPx(TileId.POPPY, x, y, if (x == 8 && y == 6) 0xFF1F2329.toInt() else 0xFFDC2626.toInt())
            }
        }
        c.setPx(TileId.POPPY, 7, 4, 0xFFF87171.toInt())
        for (y in 8..15) c.setPx(TileId.DANDELION, 8, y, 0xFF3F7E2C.toInt())
        c.setPx(TileId.DANDELION, 9, 13, 0xFF4F9A3F.toInt())
        for (y in 4..7) for (x in 6..10) {
            if (abs(x - 8) + abs(y - 5.5f) <= 2.6f) {
                c.setPx(TileId.DANDELION, x, y, if (y == 4) 0xFFFEF08A.toInt() else 0xFFFACC15.toInt())
            }
        }
        for (y in 10..15) {
            c.setPx(TileId.RED_MUSHROOM, 7, y, 0xFFE6DFD5.toInt())
            c.setPx(TileId.RED_MUSHROOM, 8, y, 0xFFD4CBBF.toInt())
        }
        for (y in 5..9) for (x in 4..11) {
            if (y >= 7 || x in 5..10) c.setPx(TileId.RED_MUSHROOM, x, y, 0xFFDC453E.toInt())
        }
        c.setPx(TileId.RED_MUSHROOM, 6, 6, 0xFFF8FAFC.toInt())
        c.setPx(TileId.RED_MUSHROOM, 9, 7, 0xFFF8FAFC.toInt())
        c.setPx(TileId.RED_MUSHROOM, 5, 8, 0xFFF8FAFC.toInt())
        for (bx in listOf(3, 6, 9, 12)) {
            val h = if (bx % 2 == 0) 9 else 12
            for (y in (16 - h)..15) {
                val sway = if ((y / 3) % 2 == 0) 0 else 1
                c.setPx(TileId.SEAGRASS, (bx + sway).coerceIn(0, 15), y, if (y < 9) 0xFF45C486.toInt() else 0xFF2EA46E.toInt())
            }
        }
        for (y in 1..15) {
            val sway = if ((y / 4) % 2 == 0) 0 else 1
            c.setPx(TileId.KELP, 7 + sway, y, 0xFF3E8E3E.toInt())
            if (y % 2 == 0) c.setPx(TileId.KELP, 6 + sway, y, 0xFF2D6E2D.toInt())
            if (y % 3 == 0) c.setPx(TileId.KELP, 8 + sway, y, 0xFF55A84F.toInt())
        }

        paintClassicUtilityTiles(c)
    }

    private fun paintClassicUtilityTiles(c: AtlasCanvas) {
        // Torch (189): warm wooden shaft below, bright amber-gold flame at top
        run {
            val r = Random(1890)
            for (y in 0..15) for (x in 0..15) {
                val col = when {
                    y <= 1 -> 0xFFFFF8D6.toInt()
                    y <= 3 -> if ((x + y) % 2 == 0) 0xFFFFEA70.toInt() else 0xFFFFB703.toInt()
                    y == 4 -> 0xFFFB923C.toInt()
                    y == 5 -> 0xFF3B2412.toInt()
                    else -> c.jitter(if (x % 3 == 0) 0xFF6B4423.toInt() else 0xFF8C5E34.toInt(), 8, r)
                }
                c.setPx(TileId.TORCH, x, y, col)
            }
        }

        // Ladder (190): transparent cutout with twin oak rails and 4 horizontal rungs
        for (y in 0..15) for (x in 0..15) c.setPx(TileId.LADDER, x, y, 0x00000000)
        for (y in 0..15) {
            for (rx in listOf(2, 12)) {
                c.setPx(TileId.LADDER, rx, y, 0xFFB0844E.toInt())
                c.setPx(TileId.LADDER, rx + 1, y, 0xFF7D542E.toInt())
            }
        }
        for (ry in listOf(2, 6, 10, 14)) {
            for (x in 2..13) {
                c.setPx(TileId.LADDER, x, ry, 0xFFC5965A.toInt())
                c.setPx(TileId.LADDER, x, ry + 1, 0xFF7D542E.toInt())
            }
        }

        // Sign (191): oak board with dark trim and 3 etched text lines
        c.fillPlanks(TileId.SIGN, 0xFFB88B54.toInt(), 0xFF9E7442.toInt(), 0xFF735029.toInt(), 1910)
        c.drawBorder(TileId.SIGN, 0xFF6B4724.toInt(), 0)
        for (ly in listOf(4, 8, 11)) {
            for (x in 3..12) {
                if (x != 7 && (ly != 11 || x <= 10)) c.setPx(TileId.SIGN, x, ly, 0xFF3E2914.toInt())
            }
        }

        // Wood Door (192): panelled oak door with upper window lattice & iron latch
        c.fillPlanks(TileId.WOOD_DOOR, 0xFF9C6E3B.toInt(), 0xFF875B2E.toInt(), 0xFF5C3B1A.toInt(), 1920)
        c.drawBorder(TileId.WOOD_DOOR, 0xFF4F3114.toInt(), 0)
        for (y in 2..6) for (x in 3..12) {
            val frame = (x == 3 || x == 7 || x == 8 || x == 12 || y == 2 || y == 4 || y == 6)
            c.setPx(TileId.WOOD_DOOR, x, y, if (frame) 0xFF5C3B1A.toInt() else 0xFF3A4958.toInt())
        }
        for (y in 9..13) for (x in 3..12) {
            val edge = (x == 3 || x == 12 || y == 9 || y == 13)
            c.setPx(TileId.WOOD_DOOR, x, y, if (edge) 0xFF69431E.toInt() else 0xFFA87A45.toInt())
        }
        c.setPx(TileId.WOOD_DOOR, 12, 8, 0xFFCBD5E1.toInt())
        c.setPx(TileId.WOOD_DOOR, 13, 8, 0xFF64748B.toInt())

        // Iron Door (193): riveted steel door with barred upper viewport
        c.fillNoise(TileId.IRON_DOOR, 0xFFD2DCE6.toInt(), 8, 1930)
        c.drawBorder(TileId.IRON_DOOR, 0xFF64748B.toInt(), 0)
        for (y in 2..6) for (x in 3..12) {
            val bar = (x == 3 || x == 6 || x == 9 || x == 12 || y == 2 || y == 6)
            c.setPx(TileId.IRON_DOOR, x, y, if (bar) 0xFF94A3B8.toInt() else 0xFF334155.toInt())
        }
        for (y in 9..13) for (x in 3..12) {
            val edge = (x == 3 || x == 12 || y == 9 || y == 13)
            c.setPx(TileId.IRON_DOOR, x, y, if (edge) 0xFF94A3B8.toInt() else 0xFFE2E8F0.toInt())
        }
        c.setPx(TileId.IRON_DOOR, 12, 8, 0xFF475569.toInt())
        c.setPx(TileId.IRON_DOOR, 13, 8, 0xFF1E293B.toInt())

        // Stone Slab top & side (194..195)
        c.fillNoise(TileId.STONE_SLAB_TOP, 0xFF9EA4AA.toInt(), 8, 1940)
        c.drawBorder(TileId.STONE_SLAB_TOP, 0xFF7B8188.toInt(), 0)
        c.drawBorder(TileId.STONE_SLAB_TOP, 0xFFB8BEC4.toInt(), 1)
        c.fillNoise(TileId.STONE_SLAB_SIDE, 0xFF989EA4.toInt(), 8, 1950)
        for (x in 0..15) {
            c.setPx(TileId.STONE_SLAB_SIDE, x, 0, 0xFFB8BEC4.toInt())
            c.setPx(TileId.STONE_SLAB_SIDE, x, 7, 0xFF6F757C.toInt())
            c.setPx(TileId.STONE_SLAB_SIDE, x, 8, 0xFFB8BEC4.toInt())
            c.setPx(TileId.STONE_SLAB_SIDE, x, 15, 0xFF6F757C.toInt())
        }

        // Ore Storage Blocks: Iron, Gold, Diamond (196..198)
        paintMetalBlock(c, TileId.IRON_BLOCK, 0xFFDCE4EC.toInt(), 0xFFF8FAFC.toInt(), 0xFF8C98A8.toInt(), 1960)
        paintMetalBlock(c, TileId.GOLD_BLOCK, 0xFFFCD34D.toInt(), 0xFFFEF08A.toInt(), 0xFFB45309.toInt(), 1970)
        paintMetalBlock(c, TileId.DIAMOND_BLOCK, 0xFF22D3EE.toInt(), 0xFFA5F3FC.toInt(), 0xFF0E7490.toInt(), 1980)

        // Bookshelf side (199): oak shelves + colorful book spines
        c.fillPlanks(TileId.BOOKSHELF_SIDE, 0xFFB0844E.toInt(), 0xFF9B7040.toInt(), 0xFF734F28.toInt(), 1990)
        val spinePalette = intArrayOf(
            0xFFB91C1C.toInt(), 0xFF1D4ED8.toInt(), 0xFF15803D.toInt(),
            0xFFD97706.toInt(), 0xFF6D28D9.toInt(), 0xFF7C2D12.toInt(),
        )
        for (shelfTop in listOf(2, 9)) {
            for (x in 1..14) {
                val bookColor = spinePalette[(x + shelfTop) % spinePalette.size]
                val height = if (x % 3 == 0) 4 else 5
                for (dy in 0 until 5) {
                    val y = shelfTop + dy
                    val col = when {
                        dy < 5 - height -> 0xFF2A1D12.toInt()
                        dy == 5 - height -> 0xFFF1E8D5.toInt()
                        else -> if (x % 2 == 0) bookColor else c.jitter(bookColor, 12, Random(1990 + x * 17 + y))
                    }
                    c.setPx(TileId.BOOKSHELF_SIDE, x, y, col)
                }
            }
        }

        // TNT top, side, bottom (200..202)
        for (y in 0..15) for (x in 0..15) {
            val isRing = (x % 4 == 0 || y % 4 == 0)
            c.setPx(TileId.TNT_TOP, x, y, if (isRing) 0xFF7F1D1D.toInt() else 0xFFDC2626.toInt())
            c.setPx(TileId.TNT_BOTTOM, x, y, if (isRing) 0xFF6B1818.toInt() else 0xFFB91C1C.toInt())
        }
        for (y in 6..9) for (x in 6..9) c.setPx(TileId.TNT_TOP, x, y, 0xFF1F2937.toInt())
        c.setPx(TileId.TNT_TOP, 7, 7, 0xFFF8FAFC.toInt())
        c.setPx(TileId.TNT_TOP, 8, 8, 0xFFE5E7EB.toInt())

        for (y in 0..15) for (x in 0..15) {
            val col = when {
                y in 5..10 -> if (y == 5 || y == 10) 0xFFD1D5DB.toInt() else 0xFFF3F4F6.toInt()
                x % 4 == 0 -> 0xFF991B1B.toInt()
                x % 4 == 2 -> 0xFFEF4444.toInt()
                else -> 0xFFDC2626.toInt()
            }
            c.setPx(TileId.TNT_SIDE, x, y, col)
        }
        // Pixel "TNT" lettering across the white band (y = 6..9)
        val tntInk = 0xFF111827.toInt()
        for (x in 2..4) c.setPx(TileId.TNT_SIDE, x, 6, tntInk)
        for (y in 6..9) c.setPx(TileId.TNT_SIDE, 3, y, tntInk)
        for (y in 6..9) {
            c.setPx(TileId.TNT_SIDE, 6, y, tntInk)
            c.setPx(TileId.TNT_SIDE, 9, y, tntInk)
        }
        c.setPx(TileId.TNT_SIDE, 7, 7, tntInk)
        c.setPx(TileId.TNT_SIDE, 8, 8, tntInk)
        for (x in 11..13) c.setPx(TileId.TNT_SIDE, x, 6, tntInk)
        for (y in 6..9) c.setPx(TileId.TNT_SIDE, 12, y, tntInk)

        // Brick Block (203): warm terracotta running-bond masonry
        run {
            val r = Random(2030)
            for (y in 0..15) for (x in 0..15) {
                val row = y / 4
                val mortarH = (y % 4 == 3)
                val offset = if (row % 2 == 0) 0 else 4
                val mortarV = ((x + offset) % 8 == 7)
                val col = if (mortarH || mortarV) {
                    c.jitter(0xFFC9C4BC.toInt(), 6, r)
                } else {
                    val tone = if (((x + offset) / 8 + row) % 2 == 0) 0xFFA44A3F.toInt() else 0xFF943E34.toInt()
                    c.jitter(tone, 10, r)
                }
                c.setPx(TileId.BRICK_BLOCK, x, y, col)
            }
        }

        // Painting (204): oak wood frame with miniature sunset mountain canvas
        for (y in 0..15) for (x in 0..15) {
            val col = when {
                x == 0 || x == 15 || y == 0 || y == 15 -> 0xFF7D5127.toInt()
                x == 1 || x == 14 || y == 1 || y == 14 -> 0xFFA87844.toInt()
                y <= 5 -> if (x in 10..12 && y in 3..5) 0xFFFDE047.toInt() else if (y <= 3) 0xFF38BDF8.toInt() else 0xFFFB923C.toInt()
                y <= 10 -> {
                    val ridge = 7 + abs(x - 6) / 2
                    if (y >= ridge) 0xFF475569.toInt() else 0xFFFDA4AF.toInt()
                }
                else -> if ((x + y) % 3 == 0) 0xFF2E7D32.toInt() else 0xFF4CAF50.toInt()
            }
            c.setPx(TileId.PAINTING, x, y, col)
        }

        // Jukebox top & side (205..206): rich walnut wood with vinyl slot & brass louvers
        c.fillPlanks(TileId.JUKEBOX_TOP, 0xFF6B3E26.toInt(), 0xFF5A321D.toInt(), 0xFF3F2213.toInt(), 2050)
        c.drawBorder(TileId.JUKEBOX_TOP, 0xFF3F2213.toInt(), 0)
        for (x in 5..10) {
            c.setPx(TileId.JUKEBOX_TOP, x, 7, 0xFF0F172A.toInt())
            c.setPx(TileId.JUKEBOX_TOP, x, 8, 0xFF1E293B.toInt())
        }
        c.fillPlanks(TileId.JUKEBOX_SIDE, 0xFF6B3E26.toInt(), 0xFF5A321D.toInt(), 0xFF3F2213.toInt(), 2060)
        c.drawBorder(TileId.JUKEBOX_SIDE, 0xFF3F2213.toInt(), 0)
        for (y in listOf(4, 7, 10)) {
            for (x in 3..12) {
                c.setPx(TileId.JUKEBOX_SIDE, x, y, 0xFF2B170D.toInt())
                c.setPx(TileId.JUKEBOX_SIDE, x, y + 1, 0xFFD97706.toInt())
            }
        }

        // Brown Mushroom (207): transparent cutout sibling to Red Mushroom
        for (y in 0..15) for (x in 0..15) c.setPx(TileId.BROWN_MUSHROOM, x, y, 0x00000000)
        for (y in 10..15) {
            c.setPx(TileId.BROWN_MUSHROOM, 7, y, 0xFFE6DFD5.toInt())
            c.setPx(TileId.BROWN_MUSHROOM, 8, y, 0xFFD4CBBF.toInt())
        }
        for (y in 6..9) for (x in 4..11) {
            if (y >= 8 || x in 5..10) c.setPx(TileId.BROWN_MUSHROOM, x, y, 0xFF9C724E.toInt())
        }
        c.setPx(TileId.BROWN_MUSHROOM, 6, 7, 0xFFC29B74.toInt())
        c.setPx(TileId.BROWN_MUSHROOM, 9, 7, 0xFFC29B74.toInt())
        c.setPx(TileId.BROWN_MUSHROOM, 5, 8, 0xFF7A5536.toInt())

        paintExpansionTiles(c)
    }

    private fun paintExpansionTiles(c: AtlasCanvas) {
        fun paintFramedCanvas(tileId: Int, frameDark: Int, frameLight: Int, pixel: (x: Int, y: Int) -> Int) {
            for (y in 0..15) for (x in 0..15) {
                val col = when {
                    x == 0 || x == 15 || y == 0 || y == 15 -> frameDark
                    x == 1 || x == 14 || y == 1 || y == 14 -> frameLight
                    else -> pixel(x, y)
                }
                c.setPx(tileId, x, y, col)
            }
        }

        val darkOak = 0xFF7D5127.toInt()
        val warmOak = 0xFFA87844.toInt()

        // 0: Sky Island
        paintFramedCanvas(TileId.PAINTING_0, darkOak, warmOak) { x, y ->
            when {
                y in 3..4 && x in 3..6 -> 0xFFF8FAFC.toInt()
                y == 8 && x in 4..11 -> 0xFF4ADE80.toInt()
                y == 9 && x in 5..10 -> 0xFF7E5535.toInt()
                y == 10 && x in 6..9 -> 0xFF6B7280.toInt()
                y in 5..7 && x in 6..8 -> if (y == 7) 0xFF6B4728.toInt() else 0xFF16A34A.toInt()
                else -> if (y < 8) 0xFF38BDF8.toInt() else 0xFF0284C7.toInt()
            }
        }
        // 1: Void Eclipse
        paintFramedCanvas(TileId.PAINTING_1, 0xFF3B0764.toInt(), 0xFF6B21A8.toInt()) { x, y ->
            val d2 = (x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)
            when {
                d2 < 8f -> 0xFF090514.toInt()
                d2 < 14f -> 0xFFC084FC.toInt()
                (x * 7 + y * 13) % 19 == 0 -> 0xFFFDE047.toInt()
                else -> 0xFF1E1B4B.toInt()
            }
        }
        // 2: Sunset Peaks
        paintFramedCanvas(TileId.PAINTING_2, darkOak, warmOak) { x, y ->
            val ridge = 7 + abs(x - 6) / 2
            when {
                x in 9..11 && y in 3..5 -> 0xFFFDE047.toInt()
                y >= ridge && y <= 11 -> 0xFF475569.toInt()
                y > 11 -> 0xFF1E293B.toInt()
                y <= 4 -> 0xFFFB7185.toInt()
                else -> 0xFFFB923C.toInt()
            }
        }
        // 3: Emerald Creeper
        paintFramedCanvas(TileId.PAINTING_3, darkOak, warmOak) { x, y ->
            val eye = (y in 5..7 && (x in 4..6 || x in 9..11))
            val mouth = (x in 6..9 && y in 8..10) || ((x == 5 || x == 10) && y in 9..12) || (x in 6..9 && y == 11)
            when {
                eye || mouth -> 0xFF0F172A.toInt()
                (x + y) % 3 == 0 -> 0xFF16A34A.toInt()
                else -> 0xFF22C55E.toInt()
            }
        }
        // 4: Nether Portal
        paintFramedCanvas(TileId.PAINTING_4, 0xFF1E1B4B.toInt(), 0xFF4C1D95.toInt()) { x, y ->
            val frame = (x in 3..12 && y in 3..12 && (x == 3 || x == 12 || y == 3 || y == 12))
            when {
                frame -> 0xFF1E293B.toInt()
                x in 4..11 && y in 4..11 -> if ((x + y) % 2 == 0) 0xFFA855F7.toInt() else 0xFF7E22CE.toInt()
                else -> 0xFF450A0A.toInt()
            }
        }
        // 5: Starlit Ocean
        paintFramedCanvas(TileId.PAINTING_5, darkOak, warmOak) { x, y ->
            when {
                y < 8 && (x == 4 && y == 3 || x == 11 && y == 5 || x == 8 && y == 4) -> 0xFFF8FAFC.toInt()
                y < 8 -> 0xFF0F172A.toInt()
                y == 8 && x % 3 == 0 -> 0xFF7DD3FC.toInt()
                else -> if ((x + y) % 4 == 0) 0xFF0284C7.toInt() else 0xFF0369A1.toInt()
            }
        }
        // 6: Golden Crown
        paintFramedCanvas(TileId.PAINTING_6, 0xFF450A0A.toInt(), 0xFF991B1B.toInt()) { x, y ->
            val crownBase = y in 9..11 && x in 4..11
            val spikes = (y in 6..8 && (x == 4 || x == 7 || x == 8 || x == 11))
            val gem = (y == 10 && (x == 6 || x == 9))
            when {
                gem -> 0xFF22D3EE.toInt()
                crownBase || spikes -> 0xFFFACC15.toInt()
                else -> 0xFF7F1D1D.toInt()
            }
        }
        // 7: Moss Golem
        paintFramedCanvas(TileId.PAINTING_7, darkOak, warmOak) { x, y ->
            val head = x in 5..10 && y in 3..8
            val eye = y == 5 && (x == 6 || x == 9)
            val shoulders = x in 3..12 && y in 9..13
            when {
                eye -> 0xFF6EE7B7.toInt()
                head || shoulders -> if ((x + y) % 3 == 0) 0xFF3F6212.toInt() else 0xFF4D8B46.toInt()
                else -> 0xFF1E293B.toInt()
            }
        }
        // 8: Ender Dragon
        paintFramedCanvas(TileId.PAINTING_8, 0xFF3B0764.toInt(), 0xFF7E22CE.toInt()) { x, y ->
            val wing = (y in 4..8 && (x in 2..4 || x in 11..13))
            val body = (x in 6..9 && y in 4..12)
            val eye = y == 6 && (x == 6 || x == 9)
            when {
                eye -> 0xFFE879F9.toInt()
                body -> 0xFF18181B.toInt()
                wing -> 0xFF3F3F46.toInt()
                else -> 0xFF2E1065.toInt()
            }
        }
        // 9: Cherry Blossom
        paintFramedCanvas(TileId.PAINTING_9, darkOak, warmOak) { x, y ->
            val trunk = x in 7..8 && y in 8..13
            val canopy = (x - 7.5f) * (x - 7.5f) + (y - 5.5f) * (y - 5.5f) <= 13f
            when {
                canopy -> if ((x + y) % 2 == 0) 0xFFF9A8D4.toInt() else 0xFFFBCFE0.toInt()
                trunk -> 0xFF40252C.toInt()
                else -> 0xFFBAE6FD.toInt()
            }
        }
        // 10: Obsidian Spire
        paintFramedCanvas(TileId.PAINTING_10, 0xFF1E1B4B.toInt(), 0xFF4338CA.toInt()) { x, y ->
            val spire = x in 6..9 && y in 4..13 || (x in 7..8 && y == 3)
            when {
                spire -> if (x == 7 && y % 2 == 0) 0xFF6366F1.toInt() else 0xFF111827.toInt()
                else -> if (y < 6) 0xFF312E81.toInt() else 0xFF1E1B2E.toInt()
            }
        }
        // 11: Crystal Cavern
        paintFramedCanvas(TileId.PAINTING_11, 0xFF134E4A.toInt(), 0xFF0F766E.toInt()) { x, y ->
            val crystal = (x in 4..6 && y in 7..13) || (x in 9..11 && y in 5..13) || (x == 7 && y in 10..13)
            when {
                crystal -> if (x % 2 == 0) 0xFF2DD4BF.toInt() else 0xFF99F6E4.toInt()
                else -> 0xFF1E293B.toInt()
            }
        }

        // Carved Pumpkin & Jack-o'-Lantern fronts (220..221)
        c.fillNoise(TileId.CARVED_PUMPKIN_FRONT, 0xFFEA7B1E.toInt(), 14, 2200)
        c.fillNoise(TileId.JACK_O_LANTERN_FRONT, 0xFFEA7B1E.toInt(), 14, 2210)
        for (x in 0..15 step 4) for (y in 0..15) {
            c.setPx(TileId.CARVED_PUMPKIN_FRONT, x, y, 0xFFB85611.toInt())
            c.setPx(TileId.JACK_O_LANTERN_FRONT, x, y, 0xFFB85611.toInt())
        }
        for ((tileId, fillCol) in listOf(
            TileId.CARVED_PUMPKIN_FRONT to 0xFF2B1708.toInt(),
            TileId.JACK_O_LANTERN_FRONT to 0xFFFEF08A.toInt(),
        )) {
            for (y in 4..6) for (x in listOf(3, 4, 5, 10, 11, 12)) {
                if (!(y == 4 && (x == 3 || x == 12))) c.setPx(tileId, x, y, fillCol)
            }
            c.setPx(tileId, 7, 8, fillCol)
            c.setPx(tileId, 8, 8, fillCol)
            for (x in 3..12) {
                val tooth = (x == 5 || x == 8 || x == 11)
                if (!tooth) c.setPx(tileId, x, 10, fillCol)
                c.setPx(tileId, x, 11, fillCol)
                if (x in 4..11 && x != 6 && x != 10) c.setPx(tileId, x, 12, fillCol)
            }
        }

        // Redstone Wire Off / On (222..223) - alpha cutout cross pattern
        for (tid in listOf(TileId.REDSTONE_WIRE_OFF, TileId.REDSTONE_WIRE_ON)) {
            val isOn = tid == TileId.REDSTONE_WIRE_ON
            val coreCol = if (isOn) 0xFFFF3B30.toInt() else 0xFF7F1D1D.toInt()
            val edgeCol = if (isOn) 0xFFFCA5A5.toInt() else 0xFF450A0A.toInt()
            for (y in 0..15) for (x in 0..15) c.setPx(tid, x, y, 0x00000000)
            for (i in 0..15) {
                for (w in 7..8) {
                    c.setPx(tid, i, w, coreCol)
                    c.setPx(tid, w, i, coreCol)
                }
            }
            for (y in 6..9) for (x in 6..9) c.setPx(tid, x, y, edgeCol)
        }

        // Redstone Torch (224)
        for (y in 0..15) for (x in 0..15) {
            val col = when {
                y <= 2 -> 0xFFFFA8A8.toInt()
                y <= 4 -> 0xFFFF2D20.toInt()
                y == 5 -> 0xFF991B1B.toInt()
                else -> if (x % 3 == 0) 0xFF6B4423.toInt() else 0xFF8C5E34.toInt()
            }
            c.setPx(TileId.REDSTONE_TORCH, x, y, col)
        }

        // Lever Off / On (225..226)
        c.fillNoise(TileId.LEVER_OFF, 0xFF7A8088.toInt(), 12, 2250)
        c.drawBorder(TileId.LEVER_OFF, 0xFF474C52.toInt(), 1)
        for (y in 4..10) c.setPx(TileId.LEVER_OFF, 7, y, 0xFF8C5E34.toInt())
        c.fillNoise(TileId.LEVER_ON, 0xFF7A8088.toInt(), 12, 2260)
        c.drawBorder(TileId.LEVER_ON, 0xFFEF4444.toInt(), 1)
        for (y in 4..10) c.setPx(TileId.LEVER_ON, 8, y, 0xFFEF4444.toInt())

        // Copper Block (227) & TNT Flash (228)
        paintMetalBlock(c, TileId.COPPER_BLOCK, 0xFFE07A4B.toInt(), 0xFFFDBA74.toInt(), 0xFF9A3412.toInt(), 2270)
        c.fillNoise(TileId.TNT_FLASH, 0xFFF8FAFC.toInt(), 4, 2280)
        c.drawBorder(TileId.TNT_FLASH, 0xFFFFFFFF.toInt(), 1)
    }

    private fun paintMetalBlock(
        c: AtlasCanvas,
        tile: Int,
        base: Int,
        hi: Int,
        lo: Int,
        seed: Int,
    ) {
        c.fillNoise(tile, base, 6, seed)
        for (i in 0..15) {
            c.setPx(tile, i, 0, hi)
            c.setPx(tile, 0, i, hi)
            c.setPx(tile, i, 15, lo)
            c.setPx(tile, 15, i, lo)
        }
        for (i in 2..13) {
            c.setPx(tile, i, 2, hi)
            c.setPx(tile, 2, i, hi)
            c.setPx(tile, i, 13, lo)
            c.setPx(tile, 13, i, lo)
        }
        c.setPx(tile, 5, 5, hi)
        c.setPx(tile, 6, 4, hi)
        c.setPx(tile, 4, 6, hi)
    }

    private fun AtlasCanvas.fillPlanks(tile: Int, light: Int, mid: Int, seam: Int, seed: Int) {
        val r = Random(seed)
        for (y in 0..15) {
            val isSeam = (y % 4 == 3)
            val rowTone = if ((y / 4) % 2 == 0) light else mid
            for (x in 0..15) {
                val col = when {
                    isSeam -> seam
                    (x == 8 && (y / 4) % 2 == 0) || (x == 3 && (y / 4) % 2 == 1) -> seam
                    else -> jitter(rowTone, 9, r)
                }
                setPx(tile, x, y, col)
            }
        }
    }
}

