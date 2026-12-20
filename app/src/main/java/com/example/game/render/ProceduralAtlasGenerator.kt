package com.example.game.render

import android.graphics.Bitmap
import android.graphics.Color
import com.example.game.core.TileId
import kotlin.math.abs
import kotlin.random.Random

/**
 * Generates a cohesive 256x256 (16x16 grid of 16x16px tiles) nearest-neighbor pixel-art texture atlas.
 * Every 3D block, crack stage, character swatch, and boss carapace comes from one unified palette.
 */
object ProceduralAtlasGenerator {
    const val ATLAS_SIZE = 256
    const val TILE_SIZE = 16
    const val GRID = 16

    fun generate(): Bitmap {
        val pixels = IntArray(ATLAS_SIZE * ATLAS_SIZE)
        val rng = Random(4207)

        fun setPx(tileId: Int, x: Int, y: Int, argb: Int) {
            if (x !in 0..15 || y !in 0..15) return
            val tx = (tileId % GRID) * TILE_SIZE
            val ty = (tileId / GRID) * TILE_SIZE
            pixels[(ty + y) * ATLAS_SIZE + (tx + x)] = argb
        }

        fun jitter(base: Int, amt: Int, r: Random): Int {
            val a = (base ushr 24) and 0xFF
            val red = (((base ushr 16) and 0xFF) + r.nextInt(-amt, amt + 1)).coerceIn(0, 255)
            val grn = (((base ushr 8) and 0xFF) + r.nextInt(-amt, amt + 1)).coerceIn(0, 255)
            val blu = ((base and 0xFF) + r.nextInt(-amt, amt + 1)).coerceIn(0, 255)
            return Color.argb(a, red, grn, blu)
        }

        fun fillNoise(tileId: Int, base: Int, variance: Int, seed: Int) {
            val r = Random(seed)
            for (y in 0..15) for (x in 0..15) setPx(tileId, x, y, jitter(base, variance, r))
        }

        fun drawBorder(tileId: Int, color: Int, inset: Int = 0) {
            for (i in inset..(15 - inset)) {
                setPx(tileId, i, inset, color)
                setPx(tileId, i, 15 - inset, color)
                setPx(tileId, inset, i, color)
                setPx(tileId, 15 - inset, i, color)
            }
        }

        fun fillOre(tileId: Int, stoneBase: Int, oreColor: Int, glowCore: Int, seed: Int) {
            fillNoise(tileId, stoneBase, 12, seed)
            val r = Random(seed + 99)
            val clusters = listOf(3 to 4, 10 to 3, 6 to 9, 11 to 11, 3 to 12)
            for ((cx, cy) in clusters) {
                for (dy in 0..1) for (dx in 0..1) {
                    if (dx == 1 && dy == 1 && r.nextFloat() < 0.35f) continue
                    val col = if (dx == 0 && dy == 0) glowCore else jitter(oreColor, 14, r)
                    setPx(tileId, cx + dx, cy + dy, col)
                }
            }
        }

        fun fillBricks(tileId: Int, brickCol: Int, mortarCol: Int, seed: Int) {
            val r = Random(seed)
            for (y in 0..15) {
                val row = y / 4
                val offset = if (row % 2 == 0) 0 else 4
                for (x in 0..15) {
                    val isMortar = y % 4 == 0 || (x + offset) % 8 == 0
                    setPx(tileId, x, y, if (isMortar) mortarCol else jitter(brickCol, 10, r))
                }
            }
        }

        // Grass top + side + dirt
        fillNoise(TileId.GRASS_TOP, 0xFF56A845.toInt(), 16, 1)
        run {
            val r = Random(101)
            for (i in 0..22) setPx(TileId.GRASS_TOP, r.nextInt(16), r.nextInt(16), 0xFF72C95A.toInt())
        }
        fillNoise(TileId.DIRT, 0xFF7E5535.toInt(), 14, 2)
        run {
            val r = Random(102)
            for (i in 0..18) setPx(TileId.DIRT, r.nextInt(16), r.nextInt(16), 0xFF5E3C22.toInt())
        }
        fillNoise(TileId.GRASS_SIDE, 0xFF7E5535.toInt(), 14, 3)
        run {
            val r = Random(103)
            for (x in 0..15) {
                val depth = 3 + r.nextInt(3)
                for (y in 0 until depth) {
                    val col = if (y == depth - 1) 0xFF3F8432.toInt() else jitter(0xFF56A845.toInt(), 14, r)
                    setPx(TileId.GRASS_SIDE, x, y, col)
                }
            }
        }

        // Oak & Birch
        run {
            val r = Random(104)
            for (y in 0..15) for (x in 0..15) {
                val ring = maxOf(abs(x - 7.5f), abs(y - 7.5f)).toInt()
                val col = when {
                    ring >= 7 -> 0xFF543A22.toInt()
                    ring % 2 == 0 -> 0xFFA67C4B.toInt()
                    else -> 0xFF8C653A.toInt()
                }
                setPx(TileId.OAK_LOG_TOP, x, y, jitter(col, 8, r))
                val bark = if ((x + r.nextInt(2)) % 3 == 0) 0xFF523920.toInt() else 0xFF704E2E.toInt()
                setPx(TileId.OAK_LOG_SIDE, x, y, jitter(bark, 9, r))
            }
            for (y in 0..15) for (x in 0..15) {
                val seam = y % 4 == 0 || (x == 0 && (y / 4) % 2 == 0) || (x == 8 && (y / 4) % 2 == 1)
                setPx(TileId.OAK_PLANKS, x, y, if (seam) 0xFF825D34.toInt() else jitter(0xFFB58952.toInt(), 9, r))
            }
            for (y in 0..15) for (x in 0..15) {
                val v = r.nextFloat()
                val col = when {
                    v < 0.2f -> 0xFF285C20.toInt()
                    v < 0.65f -> 0xFF3E8330.toInt()
                    else -> 0xFF58A844.toInt()
                }
                setPx(TileId.OAK_LEAVES, x, y, jitter(col, 10, r))
            }
            // Birch
            for (y in 0..15) for (x in 0..15) {
                val ring = maxOf(abs(x - 7.5f), abs(y - 7.5f)).toInt()
                setPx(TileId.BIRCH_TOP, x, y, jitter(if (ring >= 7) 0xFFC7C2B6.toInt() else 0xFFE3DEC9.toInt(), 8, r))
                val stripe = (y % 5 == 1 && x in 2..6) || (y % 6 == 4 && x in 9..13) || (y == 11 && x in 4..8)
                setPx(TileId.BIRCH_SIDE, x, y, if (stripe) 0xFF3D3C3A.toInt() else jitter(0xFFE6E1D6.toInt(), 8, r))
            }
        }

        // Cobble, Stone, Granite, Gravel, Clay, Wool
        fillBricks(TileId.COBBLE, 0xFF828890.toInt(), 0xFF555A62.toInt(), 201)
        fillNoise(TileId.STONE, 0xFF8D939B.toInt(), 11, 202)
        fillNoise(TileId.GRANITE, 0xFFA26F5C.toInt(), 18, 203)
        fillNoise(TileId.GRAVEL, 0xFF87807C.toInt(), 24, 204)
        fillNoise(TileId.CLAY, 0xFF9EA9BC.toInt(), 9, 205)
        fillNoise(TileId.WOOL_WHITE, 0xFFF1EEE8.toInt(), 8, 206)
        drawBorder(TileId.WOOL_WHITE, 0xFFDCD8CE.toInt())

        // Ores
        fillOre(TileId.COAL_ORE, 0xFF868C94.toInt(), 0xFF282B33.toInt(), 0xFF181A20.toInt(), 301)
        fillOre(TileId.IRON_ORE, 0xFF868C94.toInt(), 0xFFD6B090.toInt(), 0xFFF2D8BE.toInt(), 302)
        fillOre(TileId.GOLD_ORE, 0xFF868C94.toInt(), 0xFFF5C03A.toInt(), 0xFFFFEE96.toInt(), 303)
        fillOre(TileId.REDSTONE_ORE, 0xFF6B7078.toInt(), 0xFFDC2626.toInt(), 0xFFFF7B7B.toInt(), 304)
        fillOre(TileId.LAPIS_ORE, 0xFF7D838C.toInt(), 0xFF2563EB.toInt(), 0xFF75B0FF.toInt(), 305)
        fillOre(TileId.DIAMOND_ORE, 0xFF5C626E.toInt(), 0xFF1FD8D0.toInt(), 0xFFA5FFF9.toInt(), 306)
        fillOre(TileId.EMERALD_ORE, 0xFF5C626E.toInt(), 0xFF10B981.toInt(), 0xFF8CFBD2.toInt(), 307)
        fillOre(TileId.QUARTZ_ORE, 0xFF7A3232.toInt(), 0xFFF0E6DC.toInt(), 0xFFFFFFFF.toInt(), 308)
        fillOre(TileId.MYTHRIL_ORE, 0xFF364152.toInt(), 0xFF38BDF8.toInt(), 0xFFE0F7FF.toInt(), 309)

        // Deepslate, Glowstone, Sand, Prismarine, Coral, Moss
        fillNoise(TileId.DEEPSLATE, 0xFF474C56.toInt(), 11, 401)
        drawBorder(TileId.DEEPSLATE, 0xFF363A43.toInt())
        fillNoise(TileId.GLOWSTONE, 0xFFF5B841.toInt(), 22, 402)
        run {
            val r = Random(402)
            for (i in 0..32) setPx(TileId.GLOWSTONE, r.nextInt(16), r.nextInt(16), 0xFFFFF4B8.toInt())
        }
        fillNoise(TileId.SAND, 0xFFE8D193.toInt(), 12, 403)
        fillBricks(TileId.SANDSTONE, 0xFFD9BE7B.toInt(), 0xFFB89E5E.toInt(), 404)
        fillBricks(TileId.PRISMARINE, 0xFF49A8A5.toInt(), 0xFF2B6F70.toInt(), 405)
        fillNoise(TileId.CORAL, 0xFFEC5DA0.toInt(), 26, 406)
        fillNoise(TileId.MOSS, 0xFF5A9E47.toInt(), 18, 407)

        // Nether, Obsidian, End, Purpur, Amethyst
        fillNoise(TileId.NETHERRACK, 0xFF7D3333.toInt(), 18, 501)
        fillNoise(TileId.SOUL_SAND, 0xFF543F35.toInt(), 14, 502)
        fillBricks(TileId.NETHER_BRICK, 0xFF442228.toInt(), 0xFF2A1418.toInt(), 503)
        fillNoise(TileId.MAGMA, 0xFF541C16.toInt(), 16, 504)
        run {
            val r = Random(504)
            for (i in 0..42) setPx(TileId.MAGMA, r.nextInt(16), r.nextInt(16), if (i % 3 == 0) 0xFFFFE066.toInt() else 0xFFFF6D1F.toInt())
        }
        fillNoise(TileId.BASALT, 0xFF4A4E57.toInt(), 12, 505)
        fillNoise(TileId.OBSIDIAN, 0xFF1F162E.toInt(), 10, 506)
        run {
            val r = Random(506)
            for (i in 0..20) setPx(TileId.OBSIDIAN, r.nextInt(16), r.nextInt(16), 0xFF4A2E75.toInt())
        }
        fillNoise(TileId.END_STONE, 0xFFE3E0A8.toInt(), 14, 507)
        fillBricks(TileId.PURPUR, 0xFFA673A8.toInt(), 0xFF784B7A.toInt(), 508)
        fillNoise(TileId.AMETHYST, 0xFF8B5CF6.toInt(), 24, 509)
        drawBorder(TileId.AMETHYST, 0xFFDDD6FE.toInt(), 2)
        fillNoise(TileId.VOID_GLASS, 0x994C1D95.toInt(), 10, 510)
        drawBorder(TileId.VOID_GLASS, 0xFFC084FC.toInt(), 0)
        drawBorder(TileId.VOID_GLASS, 0xAA34D399.toInt(), 1)
        fillNoise(TileId.CHORUS_WOOD, 0xFF6B427A.toInt(), 14, 511)
        fillNoise(TileId.ANCIENT_DEBRIS, 0xFF6D453B.toInt(), 14, 512)
        drawBorder(TileId.ANCIENT_DEBRIS, 0xFF9C695C.toInt(), 2)

        // Aether Citadel
        fillNoise(TileId.STARSTONE, 0xFF283548.toInt(), 12, 601)
        run {
            val r = Random(601)
            for (i in 0..16) setPx(TileId.STARSTONE, r.nextInt(16), r.nextInt(16), 0xFFE0F2FE.toInt())
        }
        fillNoise(TileId.SOLAR_GLASS, 0xBBFACC15.toInt(), 14, 602)
        drawBorder(TileId.SOLAR_GLASS, 0xFFFEF08A.toInt(), 0)
        fillNoise(TileId.RUNESTONE, 0xFF1F2A3A.toInt(), 10, 603)
        drawBorder(TileId.RUNESTONE, 0xFF34D399.toInt(), 1)
        for (i in 4..11) {
            setPx(TileId.RUNESTONE, i, 7, 0xFF6EE7B7.toInt())
            setPx(TileId.RUNESTONE, 7, i, 0xFF6EE7B7.toInt())
        }
        fillNoise(TileId.VOID_CRYSTAL, 0xFF9333EA.toInt(), 24, 604)
        for (i in 3..12) {
            setPx(TileId.VOID_CRYSTAL, i, i, 0xFFF0ABFC.toInt())
            setPx(TileId.VOID_CRYSTAL, 15 - i, i, 0xFF34D399.toInt())
        }

        // Boss Altar Pedestal
        fillNoise(TileId.ALTAR_TOP, 0xFF1E1433.toInt(), 8, 701)
        drawBorder(TileId.ALTAR_TOP, 0xFFA78BFA.toInt(), 0)
        drawBorder(TileId.ALTAR_TOP, 0xFF34D399.toInt(), 3)
        for (y in 6..9) for (x in 6..9) setPx(TileId.ALTAR_TOP, x, y, 0xFFF0ABFC.toInt())
        fillNoise(TileId.ALTAR_SIDE, 0xFF201830.toInt(), 10, 702)
        drawBorder(TileId.ALTAR_SIDE, 0xFF8B5CF6.toInt(), 0)
        for (y in 3..12) {
            setPx(TileId.ALTAR_SIDE, 7, y, 0xFF34D399.toInt())
            setPx(TileId.ALTAR_SIDE, 8, y, 0xFF34D399.toInt())
        }

        // Chest
        fillNoise(TileId.CHEST_TOP, 0xFFB07232.toInt(), 10, 710)
        drawBorder(TileId.CHEST_TOP, 0xFFFBBF24.toInt(), 0)
        fillNoise(TileId.CHEST_SIDE, 0xFF9A6128.toInt(), 10, 711)
        drawBorder(TileId.CHEST_SIDE, 0xFF4F3114.toInt(), 0)
        for (x in 0..15) setPx(TileId.CHEST_SIDE, x, 5, 0xFF3B240E.toInt())
        fillNoise(TileId.CHEST_FRONT, 0xFF9A6128.toInt(), 10, 711)
        drawBorder(TileId.CHEST_FRONT, 0xFF4F3114.toInt(), 0)
        for (x in 0..15) setPx(TileId.CHEST_FRONT, x, 5, 0xFF3B240E.toInt())
        for (y in 4..8) for (x in 6..9) setPx(TileId.CHEST_FRONT, x, y, 0xFFFBBF24.toInt())
        fillNoise(TileId.BEDROCK, 0xFF2B2F3B.toInt(), 20, 712)
        fillNoise(TileId.LANTERN, 0xFFFFE58F.toInt(), 14, 713)
        drawBorder(TileId.LANTERN, 0xFF334155.toInt(), 0)
        drawBorder(TileId.LANTERN, 0xFF475569.toInt(), 1)
        for (y in 0..15) {
            for (x in 0..15) {
                setPx(TileId.FARMLAND, x, y, if (y % 4 == 0) 0xFF3B2414.toInt() else jitter(0xFF5D3C22.toInt(), 9, rng))
            }
        }

        // Void Core overlay glowing corner rune frame (alpha-blended wireframe box)
        for (y in 0..15) for (x in 0..15) setPx(TileId.VOID_CORE_OVERLAY, x, y, 0x00000000)
        drawBorder(TileId.VOID_CORE_OVERLAY, 0xEE34D399.toInt(), 0)
        for (i in 0..2) {
            setPx(TileId.VOID_CORE_OVERLAY, i, 1, 0xFFA78BFA.toInt())
            setPx(TileId.VOID_CORE_OVERLAY, 15 - i, 14, 0xFFA78BFA.toInt())
        }

        // Mining crack stages 0..9 (tiles 56..65)
        for (stage in 0..9) {
            val tid = TileId.CRACK_BASE + stage
            val r = Random(900 + stage * 13)
            val branches = 2 + stage * 2
            for (b in 0 until branches) {
                var cx = 7 + r.nextInt(-2, 3)
                var cy = 7 + r.nextInt(-2, 3)
                val len = 2 + stage
                for (s in 0 until len) {
                    setPx(tid, cx, cy, 0xDD111111.toInt())
                    cx = (cx + r.nextInt(-1, 2)).coerceIn(0, 15)
                    cy = (cy + r.nextInt(-1, 2)).coerceIn(0, 15)
                }
            }
        }

        // Solid swatches (66..80)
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
            fillNoise(tid, col, 6, 1200 + tid)
        }

        // Classic One Block expansion tiles (81..112)
        fillNoise(TileId.SNOW, 0xFFF1F5F9.toInt(), 6, 1301)
        fillNoise(TileId.PACKED_ICE, 0xCC7DD3FC.toInt(), 12, 1302)
        drawBorder(TileId.PACKED_ICE, 0xFFE0F2FE.toInt(), 0)
        for (i in 2..12) setPx(TileId.PACKED_ICE, i, 15 - i, 0xFFFFFFFF.toInt())

        // Spruce, Jungle, Mangrove logs
        run {
            val r = Random(1303)
            for (y in 0..15) for (x in 0..15) {
                val ring = maxOf(abs(x - 7.5f), abs(y - 7.5f)).toInt()
                setPx(TileId.SPRUCE_TOP, x, y, jitter(if (ring >= 7) 0xFF362315.toInt() else 0xFF6B4C32.toInt(), 7, r))
                setPx(TileId.SPRUCE_SIDE, x, y, jitter(if (x % 4 == 0) 0xFF332012.toInt() else 0xFF4A3321.toInt(), 8, r))
                setPx(TileId.JUNGLE_TOP, x, y, jitter(if (ring >= 7) 0xFF4F3B22.toInt() else 0xFF9C724A.toInt(), 8, r))
                setPx(TileId.JUNGLE_SIDE, x, y, jitter(if (y % 4 == 0) 0xFF523F26.toInt() else 0xFF6E5535.toInt(), 8, r))
                setPx(TileId.MANGROVE_TOP, x, y, jitter(if (ring >= 7) 0xFF4E1E22.toInt() else 0xFF8C3E44.toInt(), 8, r))
                setPx(TileId.MANGROVE_SIDE, x, y, jitter(if (x % 3 == 0) 0xFF4E1E22.toInt() else 0xFF6E2F34.toInt(), 9, r))
            }
        }
        // Bamboo
        run {
            val r = Random(1304)
            for (y in 0..15) for (x in 0..15) {
                val node = y % 5 == 0
                setPx(TileId.BAMBOO, x, y, if (node) 0xFF4D7C0F.toInt() else jitter(0xFF84CC16.toInt(), 12, r))
            }
        }
        fillNoise(TileId.MUD, 0xFF3E363A.toInt(), 10, 1305)
        fillNoise(TileId.SLIME_BLOCK, 0xCC4ADE80.toInt(), 16, 1306)
        drawBorder(TileId.SLIME_BLOCK, 0xFF86EFAC.toInt(), 1)
        for (y in 4..11) for (x in 4..11) setPx(TileId.SLIME_BLOCK, x, y, 0xEE22C55E.toInt())

        // Water & Lava shimmering translucent/emissive tiles
        run {
            val r = Random(1307)
            for (y in 0..15) for (x in 0..15) {
                val ripple = (x + y * 2) % 6 == 0
                setPx(TileId.WATER_TILE, x, y, if (ripple) 0xCCBAE6FD.toInt() else jitter(0xBA0284C7.toInt(), 14, r))
                val vein = (x * 2 - y + 16) % 7 == 0
                setPx(TileId.LAVA_TILE, x, y, if (vein) 0xFFFDE047.toInt() else jitter(0xFFF97316.toInt(), 20, r))
            }
        }

        // Wheat stages 0..3
        for (stage in 0..3) {
            val tid = TileId.WHEAT_0 + stage
            val stemH = 4 + stage * 3
            val col = when (stage) {
                0 -> 0xFF65A30D.toInt()
                1 -> 0xFF84CC16.toInt()
                2 -> 0xFFEAB308.toInt()
                else -> 0xFFFACC15.toInt()
            }
            for (y in 0..15) for (x in 0..15) setPx(tid, x, y, 0x00000000)
            for (sx in listOf(3, 7, 11)) {
                for (y in (15 - stemH)..15) {
                    setPx(tid, sx, y, col)
                    if (stage >= 2 && y <= 15 - stemH + 3) {
                        setPx(tid, sx + 1, y, 0xFFFEF08A.toInt())
                    }
                }
            }
        }

        // Saplings (oak, spruce, jungle)
        val saplingCols = listOf(
            TileId.SAPLING_OAK to 0xFF4ADE80.toInt(),
            TileId.SAPLING_SPRUCE to 0xFF15803D.toInt(),
            TileId.SAPLING_JUNGLE to 0xFF84CC16.toInt(),
        )
        for ((tid, leafCol) in saplingCols) {
            for (y in 0..15) for (x in 0..15) setPx(tid, x, y, 0x00000000)
            for (y in 8..15) {
                setPx(tid, 7, y, 0xFF6B4728.toInt())
                setPx(tid, 8, y, 0xFF52351C.toInt())
            }
            for (y in 2..9) for (x in 4..11) {
                if (abs(x - 7.5f) + abs(y - 5.5f) <= 4.6f) {
                    setPx(tid, x, y, leafCol)
                }
            }
        }

        // End Portal Frame, Swirling Vortex, Dragon Egg & Workbench
        fillNoise(TileId.PORTAL_FRAME, 0xFF1E3A3F.toInt(), 8, 1320)
        drawBorder(TileId.PORTAL_FRAME, 0xFF14B8A6.toInt(), 0)
        drawBorder(TileId.PORTAL_FRAME, 0xFFE3E0A8.toInt(), 2)
        for (y in 6..9) for (x in 6..9) setPx(TileId.PORTAL_FRAME, x, y, 0xFF34D399.toInt())

        fillNoise(TileId.PORTAL_VORTEX, 0xDD1E0836.toInt(), 12, 1321)
        for (y in 0..15) for (x in 0..15) {
            val d = (x - 7.5f) * (x - 7.5f) + (y - 7.5f) * (y - 7.5f)
            if (d in 14f..28f || d < 6f) setPx(TileId.PORTAL_VORTEX, x, y, 0xEEC084FC.toInt())
            else if (d in 36f..50f) setPx(TileId.PORTAL_VORTEX, x, y, 0xEE38BDF8.toInt())
        }

        fillNoise(TileId.DRAGON_EGG, 0xFF190C2B.toInt(), 10, 1322)
        drawBorder(TileId.DRAGON_EGG, 0xFFC084FC.toInt(), 1)
        for (i in 4..11 step 3) {
            setPx(TileId.DRAGON_EGG, i, 6, 0xFFE879F9.toInt())
            setPx(TileId.DRAGON_EGG, i + 1, 10, 0xFFA78BFA.toInt())
        }

        fillNoise(TileId.CRAFT_TABLE, 0xFFB0844E.toInt(), 10, 1323)
        drawBorder(TileId.CRAFT_TABLE, 0xFF5C3E22.toInt(), 0)
        for (i in 0..15) {
            setPx(TileId.CRAFT_TABLE, i, 5, 0xFF5C3E22.toInt())
            setPx(TileId.CRAFT_TABLE, i, 10, 0xFF5C3E22.toInt())
            setPx(TileId.CRAFT_TABLE, 5, i, 0xFF5C3E22.toInt())
            setPx(TileId.CRAFT_TABLE, 10, i, 0xFF5C3E22.toInt())
        }

        // Mob & Dragon swatches (120..127)
        fillNoise(TileId.FUR_COW, 0xFF543C2D.toInt(), 12, 1330)
        for (y in 2..6) for (x in 2..7) setPx(TileId.FUR_COW, x, y, 0xFFF1EEE8.toInt())
        for (y in 9..13) for (x in 9..13) setPx(TileId.FUR_COW, x, y, 0xFFF1EEE8.toInt())
        fillNoise(TileId.FUR_SHEEP, 0xFFF5F3EE.toInt(), 8, 1331)
        fillNoise(TileId.FUR_PIG, 0xFFF49BB4.toInt(), 10, 1332)
        fillNoise(TileId.FUR_CHICKEN, 0xFFF8FAFC.toInt(), 6, 1333)
        fillNoise(TileId.FUR_PANDA, 0xFFF8FAFC.toInt(), 6, 1334)
        for (y in 0..5) for (x in 0..15) setPx(TileId.FUR_PANDA, x, y, 0xFF1F2937.toInt())
        fillNoise(TileId.FUR_FROG, 0xFF4ADE80.toInt(), 14, 1335)
        fillNoise(TileId.FUR_POLAR, 0xFFE2E8F0.toInt(), 8, 1336)
        fillNoise(TileId.DRAGON_SCALE, 0xFF181426.toInt(), 12, 1337)
        drawBorder(TileId.DRAGON_SCALE, 0xFF4C1D95.toInt(), 0)
        for (y in 4..11 step 4) for (x in 3..12 step 4) setPx(TileId.DRAGON_SCALE, x, y, 0xFFA855F7.toInt())

        // Overworld natural block tiles (113..134)
        fillNoise(TileId.MYCELIUM_TOP, 0xFF7D6B82.toInt(), 15, 1400)
        run {
            val r = Random(1400)
            for (i in 0..20) setPx(TileId.MYCELIUM_TOP, r.nextInt(16), r.nextInt(16), 0xFF9E8CA3.toInt())
        }
        fillNoise(TileId.MYCELIUM_SIDE, 0xFF7E5535.toInt(), 12, 1401)
        run {
            val r = Random(1401)
            for (x in 0..15) for (y in 0 until (3 + r.nextInt(2))) setPx(TileId.MYCELIUM_SIDE, x, y, jitter(0xFF7D6B82.toInt(), 12, r))
        }
        fillNoise(TileId.PODZOL_TOP, 0xFF6B4E2B.toInt(), 16, 1402)
        run {
            val r = Random(1402)
            for (i in 0..24) setPx(TileId.PODZOL_TOP, r.nextInt(16), r.nextInt(16), 0xFF8C6233.toInt())
        }
        fillNoise(TileId.PODZOL_SIDE, 0xFF7E5535.toInt(), 12, 1403)
        run {
            val r = Random(1403)
            for (x in 0..15) for (y in 0 until (3 + r.nextInt(2))) setPx(TileId.PODZOL_SIDE, x, y, jitter(0xFF6B4E2B.toInt(), 12, r))
        }
        fillNoise(TileId.COARSE_DIRT, 0xFF6F4D31.toInt(), 20, 1404)
        run {
            val r = Random(1404)
            for (i in 0..22) setPx(TileId.COARSE_DIRT, r.nextInt(16), r.nextInt(16), 0xFF867E77.toInt())
        }
        fillNoise(TileId.RED_SAND, 0xFFC76832.toInt(), 15, 1405)
        fillBricks(TileId.COBBLED_DEEPSLATE, 0xFF424752.toInt(), 0xFF282B33.toInt(), 1406)
        fillNoise(TileId.DIORITE, 0xFFC9C9C4.toInt(), 22, 1407)
        run {
            val r = Random(1407)
            for (i in 0..26) setPx(TileId.DIORITE, r.nextInt(16), r.nextInt(16), 0xFF8B8D8F.toInt())
        }
        fillNoise(TileId.ANDESITE, 0xFF83868A.toInt(), 18, 1408)
        fillNoise(TileId.TUFF, 0xFF6B6F68.toInt(), 16, 1409)
        fillNoise(TileId.CALCITE, 0xFFE6E8E2.toInt(), 10, 1410)
        drawBorder(TileId.CALCITE, 0xFFD0D4CC.toInt(), 1)
        fillOre(TileId.COPPER_ORE, 0xFF868C94.toInt(), 0xFFD47B52.toInt(), 0xFF4ADE80.toInt(), 1411)
        fillNoise(TileId.ICE, 0xC893C5FD.toInt(), 14, 1412)
        drawBorder(TileId.ICE, 0xDCE0F2FE.toInt(), 0)
        for (i in 3..10) setPx(TileId.ICE, i, 13 - i, 0xEEFFFFFF.toInt())
        fillNoise(TileId.BLUE_ICE, 0xEE60A5FA.toInt(), 14, 1413)
        drawBorder(TileId.BLUE_ICE, 0xFFBFDBFE.toInt(), 0)
        // Short grass (alpha cutout tufts)
        for (y in 0..15) for (x in 0..15) setPx(TileId.SHORT_GRASS, x, y, 0x00000000)
        run {
            val r = Random(1414)
            for (bx in listOf(2, 5, 7, 10, 13)) {
                val h = 6 + r.nextInt(7)
                for (y in (16 - h)..15) {
                    val col = if (y < 16 - h + 3) 0xFF84CC16.toInt() else 0xFF4D7C0F.toInt()
                    setPx(TileId.SHORT_GRASS, bx, y, col)
                    if (y < 13 && r.nextFloat() < 0.35f) setPx(TileId.SHORT_GRASS, bx + 1, y, col)
                }
            }
        }
        // Melon
        fillNoise(TileId.MELON_TOP, 0xFF65A30D.toInt(), 14, 1415)
        for (x in 0..15 step 4) for (y in 0..15) setPx(TileId.MELON_TOP, x, y, 0xFF3F6212.toInt())
        fillNoise(TileId.MELON_SIDE, 0xFF65A30D.toInt(), 12, 1416)
        for (x in 0..15 step 4) for (y in 0..15) setPx(TileId.MELON_SIDE, x, y, 0xFF3F6212.toInt())
        // Pumpkin
        fillNoise(TileId.PUMPKIN_TOP, 0xFFEA7B1E.toInt(), 12, 1417)
        for (y in 6..9) for (x in 6..9) setPx(TileId.PUMPKIN_TOP, x, y, 0xFF6B4E2B.toInt())
        fillNoise(TileId.PUMPKIN_SIDE, 0xFFEA7B1E.toInt(), 14, 1418)
        for (x in 0..15 step 4) for (y in 0..15) setPx(TileId.PUMPKIN_SIDE, x, y, 0xFFB85611.toInt())
        // Sculk (Deep Dark cyan veins)
        fillNoise(TileId.SCULK, 0xFF0A2229.toInt(), 8, 1419)
        run {
            val r = Random(1419)
            for (i in 0..24) setPx(TileId.SCULK, r.nextInt(16), r.nextInt(16), if (i % 3 == 0) 0xFF2DD4BF.toInt() else 0xFF0E7490.toInt())
        }
        // Dead Coral & Amethyst Cluster
        fillNoise(TileId.DEAD_CORAL, 0xFF8C8684.toInt(), 20, 1420)
        for (y in 0..15) for (x in 0..15) setPx(TileId.AMETHYST_CLUSTER, x, y, 0x00000000)
        for (y in 5..15) {
            setPx(TileId.AMETHYST_CLUSTER, 6, y, 0xFF9333EA.toInt())
            setPx(TileId.AMETHYST_CLUSTER, 7, y, 0xFFC084FC.toInt())
            setPx(TileId.AMETHYST_CLUSTER, 8, y, 0xFFE879F9.toInt())
            if (y >= 8) {
                setPx(TileId.AMETHYST_CLUSTER, 3, y, 0xFF7E22CE.toInt())
                setPx(TileId.AMETHYST_CLUSTER, 4, y, 0xFFA855F7.toInt())
                setPx(TileId.AMETHYST_CLUSTER, 11, y, 0xFF9333EA.toInt())
                setPx(TileId.AMETHYST_CLUSTER, 12, y, 0xFFC084FC.toInt())
            }
        }
        setPx(TileId.AMETHYST_CLUSTER, 7, 3, 0xFFF5D0FE.toInt())
        setPx(TileId.AMETHYST_CLUSTER, 7, 4, 0xFFE879F9.toInt())

        // Full tree-set & bamboo plank tiles (135..145)
        fun paintPlanks(tileId: Int, bodyCol: Int, seamCol: Int, seed: Int) {
            val r = Random(seed)
            for (y in 0..15) for (x in 0..15) {
                val seam = (y % 4 == 0) || (x == ((y / 4) * 5 + 3) % 16)
                setPx(tileId, x, y, if (seam) seamCol else jitter(bodyCol, 9, r))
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
                setPx(tileId, x, y, jitter(col, 10, r))
            }
        }
        fun paintSapling(tileId: Int, barkLeft: Int, barkRight: Int, leafCol: Int) {
            for (y in 0..15) for (x in 0..15) setPx(tileId, x, y, 0x00000000)
            for (y in 8..15) {
                setPx(tileId, 7, y, barkLeft)
                setPx(tileId, 8, y, barkRight)
            }
            for (y in 2..9) for (x in 4..11) {
                if (abs(x - 7.5f) + abs(y - 5.5f) <= 4.6f) {
                    setPx(tileId, x, y, leafCol)
                }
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
        fillNoise(TileId.FURNACE_TOP, 0xFF6B7078.toInt(), 16, 1601)
        drawBorder(TileId.FURNACE_TOP, 0xFF454950.toInt(), 2)
        fillNoise(TileId.FURNACE_SIDE, 0xFF7D8288.toInt(), 14, 1602)
        drawBorder(TileId.FURNACE_SIDE, 0xFF52565E.toInt(), 1)
        fillNoise(TileId.FURNACE_FRONT, 0xFF7D8288.toInt(), 14, 1603)
        drawBorder(TileId.FURNACE_FRONT, 0xFF454950.toInt(), 1)
        // Upper grate / oven cavity
        for (y in 4..6) for (x in 4..11) setPx(TileId.FURNACE_FRONT, x, y, 0xFF262A30.toInt())
        // Glowing ember firebox
        for (y in 9..13) for (x in 4..11) {
            val col = when {
                y == 9 || y == 13 || x == 4 || x == 11 -> 0xFF1F2329.toInt()
                y == 12 && x in 6..9 -> 0xFFFACC15.toInt()
                y >= 11 -> 0xFFFB923C.toInt()
                else -> 0xFF9A3412.toInt()
            }
            setPx(TileId.FURNACE_FRONT, x, y, col)
        }
        // Flickering transparent Fire tile
        for (y in 0..15) for (x in 0..15) setPx(TileId.FIRE, x, y, 0x00000000)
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
                    setPx(TileId.FIRE, x, y, col)
                }
            }
        }

        return Bitmap.createBitmap(pixels, ATLAS_SIZE, ATLAS_SIZE, Bitmap.Config.ARGB_8888)
    }
}
