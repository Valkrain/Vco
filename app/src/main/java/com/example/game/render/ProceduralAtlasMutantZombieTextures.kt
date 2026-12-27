package com.example.game.render

import com.example.game.core.CddaTileId
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintHeightDome64
import com.example.game.render.AtlasPainter.paintHeightLine64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.ProceduralAtlasZombieTextures.paintEyeSockets
import com.example.game.render.ProceduralAtlasZombieTextures.paintGrimaceMouth
import com.example.game.render.ProceduralAtlasZombieTextures.paintHeightPolyXY
import com.example.game.render.ProceduralAtlasZombieTextures.paintPantsBase
import com.example.game.render.ProceduralAtlasZombieTextures.paintPolyXY
import com.example.game.render.ProceduralAtlasZombieTextures.paintSkinBase
import kotlin.random.Random

/**
 * Hand-painted 64x64 cel-shaded textures for the three mutated late-evolution Cataclysm zombies
 * (Acid Spitter, Electric Shocker, Armored Hulk) plus shared wounded flesh, pulped remains,
 * and calcified bone-spike detail textures.
 */
internal object ProceduralAtlasMutantZombieTextures {

    fun paint(c: AtlasCanvas) {
        paintSpitter(c)
        paintShocker(c)
        paintHulk(c)
        paintSharedDetails(c)
    }

    // -------------------------------------------------------------------------
    // 5. ACID SPITTER (367..371) — Blistered toxic-lime mutant + hazmat coat
    // -------------------------------------------------------------------------

    private fun paintSpitter(c: AtlasCanvas) {
        // 367: Spitter Face
        val face = CddaTileId.ZOMBIE_SPITTER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF4B6627.toInt(), mid = 0xFF678A35.toInt(), light = 0xFF88B046.toInt(),
            bruise = 0xFF394F21.toInt(), vein = 0xFFA3E635.toInt(), seed = 4501, veinCount = 6,
        )
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF243314.toInt(), socketInner = 0xFF101908.toInt(),
            browHighlight = 0xFFA3D154.toInt(),
        )
        for ((px, py, pr) in listOf(
            Triple(9f, 16f, 4.2f), Triple(54f, 18f, 3.8f),
            Triple(11f, 42f, 4.5f), Triple(53f, 40f, 4.2f),
        )) {
            c.paintCircle64(face, px, py, pr, 0xFF3F6212.toInt())
            c.paintCircle64(face, px - 0.8f, py - 0.8f, pr * 0.68f, 0xFFBEF264.toInt())
            c.paintHeightDome64(face, px, py, pr, 0.54f, 0.92f)
        }
        c.paintRect64(face, 13f, 41f, 51f, 58f, 4f, 0xFF365314.toInt())
        c.paintRect64(face, 16f, 43f, 48f, 55f, 3f, 0xFF84CC16.toInt())
        c.paintRect64(face, 20f, 46f, 44f, 53f, 2f, 0xFFD9F99D.toInt())
        c.paintHeightRect64(face, 16f, 43f, 48f, 55f, 3f, 0.24f)
        for (dx in listOf(20f, 31f, 42f)) {
            c.paintLine64(face, dx, 54f, dx, 62f, 2.6f, 0xFFBEF264.toInt())
        }

        // 368: Spitter Skin
        val skin = CddaTileId.ZOMBIE_SPITTER_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF476325.toInt(), mid = 0xFF628533.toInt(), light = 0xFF80A842.toInt(),
            bruise = 0xFF364B1F.toInt(), vein = 0xFFBEF264.toInt(), seed = 4502, veinCount = 7,
        )
        for ((px, py, pr) in listOf(Triple(16f, 18f, 4.6f), Triple(46f, 28f, 5.2f), Triple(24f, 48f, 4.2f))) {
            c.paintCircle64(skin, px, py, pr, 0xFF3F6212.toInt())
            c.paintCircle64(skin, px - 1f, py - 1f, pr * 0.65f, 0xFFA3E635.toInt())
            c.paintHeightDome64(skin, px, py, pr, 0.52f, 0.90f)
        }

        // 369: Spitter Torso (chemical-stained hazmat coat + glowing acid burn holes)
        run {
            val t = CddaTileId.ZOMBIE_SPITTER_TORSO
            c.fillCelBands(t, 0xFF6E7146.toInt(), 0xFF8E925B.toInt(), 0xFFAFB372.toInt(), 4503, period = 4)
            c.fillHeightBands(t, 4503, period = 4, base = 0.50f, amp = 0.10f)
            c.paintRect64(t, 0f, 44f, 64f, 52f, 0f, 0xFF272E1B.toInt())
            for (hx in 4 until 60 step 12) {
                c.paintPolyXY(t, floatArrayOf(hx.toFloat(), 44f, hx + 6f, 44f, hx + 2f, 52f, hx - 4f, 52f), 0xFFEAB308.toInt())
            }
            for ((cx, cy, cr) in listOf(Triple(32f, 24f, 11f), Triple(18f, 34f, 6.5f), Triple(46f, 33f, 6.0f))) {
                c.paintCircle64(t, cx, cy, cr + 2.2f, 0xFF273614.toInt())
                c.paintCircle64(t, cx, cy, cr, 0xFF65A30D.toInt())
                c.paintCircle64(t, cx - 1f, cy - 1f, cr * 0.62f, 0xFFD9F99D.toInt())
                c.paintHeightDome64(t, cx, cy, cr, 0.45f, 0.86f)
            }
            c.paintBevel64(t, 0xFFC5C989.toInt(), 0xFF474A2B.toInt(), 2)
        }

        // 370: Spitter Corroded Pants
        val pants = CddaTileId.ZOMBIE_SPITTER_PANTS
        paintPantsBase(
            c, pants,
            dark = 0xFF242D20.toInt(), mid = 0xFF323F2B.toInt(), light = 0xFF44543B.toInt(),
            seamColor = 0xFF657D53.toInt(), grimeColor = 0xFF365314.toInt(),
            tearSkin = 0xFF84CC16.toInt(), seed = 4504,
        )
        for ((sx, sy, sr) in listOf(Triple(46f, 22f, 4.5f), Triple(42f, 46f, 5.2f), Triple(18f, 50f, 4.0f))) {
            c.paintCircle64(pants, sx, sy, sr, 0xFFA3E635.toInt(), aa = 1.8f)
        }

        // 371: Spitter Bioluminescent Acid Sac Membrane
        run {
            val t = CddaTileId.ZOMBIE_SPITTER_SAC
            c.fillCelBands(t, 0xFF4D7C0F.toInt(), 0xFF84CC16.toInt(), 0xFFBEF264.toInt(), 4505, period = 3)
            c.fillHeightBands(t, 4505, period = 3, base = 0.56f, amp = 0.16f)
            for ((bx, by, br) in listOf(
                Triple(18f, 18f, 9f), Triple(45f, 20f, 8f), Triple(32f, 36f, 11f),
                Triple(16f, 48f, 7f), Triple(48f, 47f, 8f),
            )) {
                c.paintCircle64(t, bx, by, br + 1.5f, 0xFF3F6212.toInt())
                c.paintCircle64(t, bx, by, br, 0xFFA3E635.toInt())
                c.paintCircle64(t, bx - br * 0.28f, by - br * 0.28f, br * 0.45f, 0xFFECFCCB.toInt())
                c.paintHeightDome64(t, bx, by, br, 0.54f, 0.96f)
            }
            c.paintBevel64(t, 0xFFD9F99D.toInt(), 0xFF365314.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 6. ELECTRIC SHOCKER (372..376) — Ozone-charred skin, cyan arcs & Tesla coils
    // -------------------------------------------------------------------------

    private fun paintShocker(c: AtlasCanvas) {
        // 372: Shocker Face
        val face = CddaTileId.ZOMBIE_SHOCKER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF283447.toInt(), mid = 0xFF374761.toInt(), light = 0xFF4A5F80.toInt(),
            bruise = 0xFF1B2333.toInt(), vein = 0xFF22D3EE.toInt(), seed = 4601, veinCount = 7,
        )
        c.paintLine64(face, 32f, 4f, 26f, 14f, 2.2f, 0xFF67E8F9.toInt())
        c.paintLine64(face, 26f, 14f, 36f, 21f, 2.0f, 0xFFE0F2FE.toInt())
        c.paintLine64(face, 8f, 34f, 20f, 38f, 1.8f, 0xFF22D3EE.toInt())
        c.paintLine64(face, 56f, 34f, 44f, 38f, 1.8f, 0xFF22D3EE.toInt())
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF102A3D.toInt(), socketInner = 0xFF081926.toInt(),
            browHighlight = 0xFF67E8F9.toInt(),
        )
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF1D3549.toInt(), cavityColor = 0xFF0E7490.toInt(),
            toothColor = 0xFFE0F2FE.toInt(), yTop = 44f, yBot = 55f,
        )

        // 373: Shocker Skin
        paintSkinBase(
            c, CddaTileId.ZOMBIE_SHOCKER_SKIN,
            dark = 0xFF253042.toInt(), mid = 0xFF34445C.toInt(), light = 0xFF475B7A.toInt(),
            bruise = 0xFF18202E.toInt(), vein = 0xFF38BDF8.toInt(), seed = 4602, veinCount = 9,
        )

        // 374: Shocker Torso (scorched utility jacket + copper leads + cyan bio-capacitor)
        run {
            val t = CddaTileId.ZOMBIE_SHOCKER_TORSO
            c.fillCelBands(t, 0xFF1E293B.toInt(), 0xFF2B3A52.toInt(), 0xFF3B4F6E.toInt(), 4603, period = 4)
            c.fillHeightBands(t, 4603, period = 4, base = 0.52f, amp = 0.10f)
            c.paintRect64(t, 0f, 48f, 64f, 56f, 0f, 0xFF0F172A.toInt())
            for (hx in 2 until 62 step 12) {
                c.paintPolyXY(t, floatArrayOf(hx.toFloat(), 48f, hx + 6f, 48f, hx + 2f, 56f, hx - 4f, 56f), 0xFFFACC15.toInt())
            }
            for ((wx, wy) in listOf(6f to 14f, 58f to 14f, 6f to 36f, 58f to 36f)) {
                c.paintLine64(t, wx, wy, 32f, 26f, 3.0f, 0xFFB45309.toInt())
                c.paintLine64(t, wx, wy, 32f, 26f, 1.3f, 0xFFF59E0B.toInt())
                c.paintHeightLine64(t, wx, wy, 32f, 26f, 3.0f, 0.78f)
            }
            c.paintCircle64(t, 32f, 26f, 13f, 0xFF0F172A.toInt())
            c.paintCircle64(t, 32f, 26f, 10.5f, 0xFF06B6D4.toInt())
            c.paintCircle64(t, 32f, 26f, 7.2f, 0xFF67E8F9.toInt())
            c.paintCircle64(t, 32f, 26f, 3.8f, 0xFFF0F9FF.toInt())
            c.paintHeightDome64(t, 32f, 26f, 12.5f, 0.50f, 0.94f)
            c.paintBevel64(t, 0xFF4D668C.toInt(), 0xFF0F172A.toInt(), 2)
        }

        // 375: Shocker Insulated Utility Trousers
        val pants = CddaTileId.ZOMBIE_SHOCKER_PANTS
        paintPantsBase(
            c, pants,
            dark = 0xFF172030.toInt(), mid = 0xFF233047.toInt(), light = 0xFF334563.toInt(),
            seamColor = 0xFF38BDF8.toInt(), grimeColor = 0xFF0F172A.toInt(),
            tearSkin = null, seed = 4604,
        )
        c.paintRect64(pants, 4f, 44f, 60f, 49f, 0f, 0xFF0284C7.toInt())
        c.paintHeightRect64(pants, 4f, 44f, 60f, 49f, 0f, 0.70f)

        // 376: Shocker Copper-Coil & Cyan-Arc Tesla Pylon Plating
        run {
            val t = CddaTileId.ZOMBIE_SHOCKER_COIL
            c.fillCelBands(t, 0xFF0E7490.toInt(), 0xFF06B6D4.toInt(), 0xFF67E8F9.toInt(), 4605, period = 3)
            c.fillHeightBands(t, 4605, period = 3, base = 0.56f, amp = 0.14f)
            for (cy in listOf(10f, 24f, 38f, 52f)) {
                c.paintRect64(t, 0f, cy - 3.5f, 64f, cy + 3.5f, 0f, 0xFF92400E.toInt())
                c.paintLine64(t, 0f, cy - 1.2f, 64f, cy - 1.2f, 2.0f, 0xFFF59E0B.toInt())
                c.paintHeightRect64(t, 0f, cy - 3.5f, 64f, cy + 3.5f, 0f, 0.88f)
            }
            c.paintLine64(t, 32f, 2f, 32f, 62f, 4.0f, 0xFFE0F2FE.toInt())
            c.paintBevel64(t, 0xFFA5F3FC.toInt(), 0xFF164E63.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 7. ARMORED HULK (377..381) — Towering crimson-veined juggernaut + war plate
    // -------------------------------------------------------------------------

    private fun paintHulk(c: AtlasCanvas) {
        // 377: Hulk Face
        val face = CddaTileId.ZOMBIE_HULK_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF3A292E.toInt(), mid = 0xFF523A40.toInt(), light = 0xFF6B4C54.toInt(),
            bruise = 0xFF2B1C22.toInt(), vein = 0xFF991B1B.toInt(), seed = 4701, veinCount = 6,
        )
        c.paintPolyXY(face, floatArrayOf(0f, 0f, 64f, 0f, 64f, 15f, 46f, 20f, 32f, 16f, 18f, 20f, 0f, 15f), 0xFFB8A98C.toInt())
        c.paintLine64(face, 0f, 15f, 18f, 20f, 2.6f, 0xFF473D2E.toInt())
        c.paintLine64(face, 18f, 20f, 32f, 16f, 2.6f, 0xFF473D2E.toInt())
        c.paintLine64(face, 32f, 16f, 46f, 20f, 2.6f, 0xFF473D2E.toInt())
        c.paintLine64(face, 46f, 20f, 64f, 15f, 2.6f, 0xFF473D2E.toInt())
        c.paintHeightRect64(face, 0f, 0f, 64f, 17f, 0f, 0.90f)
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF2B1115.toInt(), socketInner = 0xFF140507.toInt(),
            browHighlight = 0xFFD6C7A9.toInt(), socketY = 27f, rx = 8.0f, ry = 5.5f,
        )
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF6E1D24.toInt(), cavityColor = 0xFF1D0709.toInt(),
            toothColor = 0xFFE8DEC4.toInt(), yTop = 41f, yBot = 58f, xLeft = 10f, xRight = 54f, toothCount = 7,
        )
        c.paintPolyXY(face, floatArrayOf(13f, 57f, 19f, 57f, 15f, 42f), 0xFFF3EAD3.toInt())
        c.paintPolyXY(face, floatArrayOf(45f, 57f, 51f, 57f, 49f, 42f), 0xFFF3EAD3.toInt())
        c.paintHeightPolyXY(face, floatArrayOf(13f, 57f, 19f, 57f, 15f, 42f), 0.92f)
        c.paintHeightPolyXY(face, floatArrayOf(45f, 57f, 51f, 57f, 49f, 42f), 0.92f)

        // 378: Hulk Skin
        val skin = CddaTileId.ZOMBIE_HULK_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF33252A.toInt(), mid = 0xFF4B363C.toInt(), light = 0xFF634850.toInt(),
            bruise = 0xFF24181D.toInt(), vein = 0xFFDC2626.toInt(), seed = 4702, veinCount = 8,
        )
        for (my in listOf(16f, 34f, 50f)) {
            c.paintLine64(skin, 4f, my, 60f, my - 2f, 2.8f, 0xFF24161A.toInt())
            c.paintHeightLine64(skin, 4f, my, 60f, my - 2f, 3.0f, 0.80f)
        }

        // 379: Hulk Torso (riveted scrap-steel & crimson war plate)
        run {
            val t = CddaTileId.ZOMBIE_HULK_TORSO
            c.fillCelBands(t, 0xFF4A181D.toInt(), 0xFF6E242B.toInt(), 0xFF8F3139.toInt(), 4703, period = 4)
            c.fillHeightBands(t, 4703, period = 4, base = 0.56f, amp = 0.12f)
            c.paintPolyXY(t, floatArrayOf(4f, 6f, 30f, 10f, 28f, 42f, 4f, 36f), 0xFF475569.toInt())
            c.paintPolyXY(t, floatArrayOf(60f, 6f, 34f, 10f, 36f, 42f, 60f, 36f), 0xFF475569.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(4f, 6f, 30f, 10f, 28f, 42f, 4f, 36f), 0.86f)
            c.paintHeightPolyXY(t, floatArrayOf(60f, 6f, 34f, 10f, 36f, 42f, 60f, 36f), 0.86f)
            c.paintLine64(t, 32f, 12f, 32f, 46f, 3.2f, 0xFFEF4444.toInt())
            for ((rx, ry) in listOf(9f to 12f, 25f to 14f, 9f to 32f, 55f to 12f, 39f to 14f, 55f to 32f)) {
                c.paintCircle64(t, rx, ry, 2.8f, 0xFF1E293B.toInt())
                c.paintCircle64(t, rx - 0.5f, ry - 0.5f, 1.8f, 0xFFCBD5E1.toInt())
                c.paintHeightDome64(t, rx, ry, 2.8f, 0.65f, 0.96f)
            }
            c.paintRect64(t, 0f, 48f, 64f, 60f, 0f, 0xFF334155.toInt())
            c.paintRect64(t, 24f, 46f, 40f, 62f, 2f, 0xFFB91C1C.toInt())
            c.paintHeightRect64(t, 0f, 48f, 64f, 60f, 0f, 0.84f)
            c.paintBevel64(t, 0xFFA8424B.toInt(), 0xFF2A0D10.toInt(), 2)
        }

        // 380: Hulk Armored Greaves / Titan Trousers
        val pants = CddaTileId.ZOMBIE_HULK_PANTS
        paintPantsBase(
            c, pants,
            dark = 0xFF1F242D.toInt(), mid = 0xFF2D3440.toInt(), light = 0xFF424C5C.toInt(),
            seamColor = 0xFF991B1B.toInt(), grimeColor = 0xFF18191F.toInt(),
            tearSkin = null, seed = 4704,
        )
        c.paintRect64(pants, 5f, 26f, 28f, 54f, 2f, 0xFF526072.toInt())
        c.paintRect64(pants, 36f, 26f, 59f, 54f, 2f, 0xFF526072.toInt())
        c.paintHeightRect64(pants, 5f, 26f, 28f, 54f, 2f, 0.86f)
        c.paintHeightRect64(pants, 36f, 26f, 59f, 54f, 2f, 0.86f)
        for ((rx, ry) in listOf(10f to 31f, 23f to 31f, 41f to 31f, 54f to 31f)) {
            c.paintCircle64(pants, rx, ry, 2.2f, 0xFFDC2626.toInt())
            c.paintHeightDome64(pants, rx, ry, 2.2f, 0.65f, 0.94f)
        }

        // 381: Hulk Spiked Scrap-Iron Juggernaut Armor Plating
        run {
            val t = CddaTileId.ZOMBIE_HULK_ARMOR
            c.fillCelBands(t, 0xFF334155.toInt(), 0xFF475569.toInt(), 0xFF64748B.toInt(), 4705, period = 3)
            c.fillHeightBands(t, 4705, period = 3, base = 0.64f, amp = 0.16f)
            c.paintPolyXY(t, floatArrayOf(0f, 18f, 64f, 34f, 64f, 46f, 0f, 30f), 0xFF991B1B.toInt())
            c.paintLine64(t, 8f, 52f, 52f, 12f, 2.4f, 0xFF1E293B.toInt())
            c.paintLine64(t, 10f, 53f, 54f, 13f, 1.2f, 0xFFCBD5E1.toInt())
            for ((rx, ry) in listOf(8f to 8f, 56f to 8f, 8f to 56f, 56f to 56f, 32f to 32f)) {
                c.paintCircle64(t, rx, ry, 3.4f, 0xFF0F172A.toInt())
                c.paintCircle64(t, rx - 0.6f, ry - 0.6f, 2.2f, 0xFFE2E8F0.toInt())
                c.paintHeightDome64(t, rx, ry, 3.4f, 0.66f, 0.96f)
            }
            c.paintBevel64(t, 0xFF94A3B8.toInt(), 0xFF1E293B.toInt(), 3)
        }
    }

    // -------------------------------------------------------------------------
    // 8. SHARED ZOMBIE DETAILS (382..384) — Wound flesh, pulped remains, bone spike
    // -------------------------------------------------------------------------

    private fun paintSharedDetails(c: AtlasCanvas) {
        // 382: Deep Necrotic Wounded Flesh
        run {
            val t = CddaTileId.ZOMBIE_WOUNDED_FLESH
            c.fillCelBands(t, 0xFF451015.toInt(), 0xFF7F1D1D.toInt(), 0xFFB91C1C.toInt(), 4801, period = 4)
            c.fillHeightBands(t, 4801, period = 4, base = 0.46f, amp = 0.18f)
            val r = Random(4801)
            for (i in 0 until 6) {
                val x0 = 6f + r.nextFloat() * 42f
                val y0 = 6f + r.nextFloat() * 48f
                val x1 = (x0 + 10f + r.nextFloat() * 14f).coerceAtMost(60f)
                val y1 = (y0 + (r.nextFloat() - 0.5f) * 14f).coerceIn(4f, 60f)
                c.paintLine64(t, x0, y0, x1, y1, 3.6f, 0xFF2A090C.toInt())
                c.paintHeightLine64(t, x0, y0, x1, y1, 3.4f, 0.24f)
            }
            for ((bx, by) in listOf(22f to 28f, 40f to 36f, 30f to 48f)) {
                c.paintCircle64(t, bx, by, 3.0f, 0xFFD6CBB3.toInt())
                c.paintHeightDome64(t, bx, by, 3.0f, 0.48f, 0.86f)
            }
            c.paintBevel64(t, 0xFFDC2626.toInt(), 0xFF2A090C.toInt(), 2)
        }

        // 383: Pulped Zombie Remains
        run {
            val t = CddaTileId.ZOMBIE_PULPED_REMAINS
            c.fillCelBands(t, 0xFF28181A.toInt(), 0xFF3F2024.toInt(), 0xFF5A272C.toInt(), 4802, period = 4)
            c.fillHeightBands(t, 4802, period = 4, base = 0.44f, amp = 0.20f)
            val r = Random(4802)
            for (i in 0 until 10) {
                val px = 6f + r.nextFloat() * 52f
                val py = 6f + r.nextFloat() * 52f
                val pr = 3.5f + r.nextFloat() * 5.5f
                val col = when (i % 3) {
                    0 -> 0xFF6E1C22.toInt()
                    1 -> 0xFF3A3533.toInt()
                    else -> 0xFF474E3D.toInt()
                }
                c.paintCircle64(t, px, py, pr, col, aa = 2.0f)
                c.paintHeightDome64(t, px, py, pr, 0.44f, 0.68f)
            }
            for (seg in listOf(
                floatArrayOf(14f, 20f, 24f, 26f),
                floatArrayOf(38f, 42f, 50f, 38f),
                floatArrayOf(22f, 48f, 32f, 54f),
            )) {
                c.paintLine64(t, seg[0], seg[1], seg[2], seg[3], 2.4f, 0xFFCFC4AA.toInt())
                c.paintHeightLine64(t, seg[0], seg[1], seg[2], seg[3], 2.4f, 0.82f)
            }
            c.paintBevel64(t, 0xFF6B2D32.toInt(), 0xFF1A0F11.toInt(), 2)
        }

        // 384: Calcified Mutated Bone Spike / Horn
        run {
            val t = CddaTileId.ZOMBIE_BONE_SPIKE
            c.fillCelBands(t, 0xFF8C7D62.toInt(), 0xFFB8A88A.toInt(), 0xFFE3D7BE.toInt(), 4803, period = 3)
            c.fillHeightBands(t, 4803, period = 3, base = 0.62f, amp = 0.14f)
            c.paintRect64(t, 0f, 50f, 64f, 64f, 0f, 0xFF5C2629.toInt())
            for (rx in listOf(14f, 30f, 46f)) {
                c.paintLine64(t, rx, 2f, rx + 2f, 54f, 2.4f, 0xFF6E604A.toInt())
                c.paintLine64(t, rx + 2.5f, 2f, rx + 4.5f, 54f, 1.4f, 0xFFF5EFE0.toInt())
                c.paintHeightLine64(t, rx + 2f, 2f, rx + 4f, 54f, 2.6f, 0.86f)
            }
            c.paintBevel64(t, 0xFFF5EFE0.toInt(), 0xFF5C4E3A.toInt(), 2)
        }
    }
}
