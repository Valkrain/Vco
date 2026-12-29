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
        paintScreamer(c)
        paintSmoker(c)
        paintBoomer(c)
        paintNecromancer(c)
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

    // -------------------------------------------------------------------------
    // 9. SCREAMER ZOMBIE (403..407) — Pallid bruised howl-jaw + ruptured vocal sac
    // -------------------------------------------------------------------------

    private fun paintScreamer(c: AtlasCanvas) {
        // 403: Screamer Face — stretched pale-violet cheeks + huge gaping howling jaw
        val face = CddaTileId.ZOMBIE_SCREAMER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF6B6573.toInt(), mid = 0xFF8C8496.toInt(), light = 0xFFB0A8BC.toInt(),
            bruise = 0xFF4F384A.toInt(), vein = 0xFFB91C1C.toInt(), seed = 4901, veinCount = 7,
        )
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF2B1B28.toInt(), socketInner = 0xFF140912.toInt(),
            browHighlight = 0xFFC7BFD4.toInt(),
        )
        // Wide gaping howling mouth cavity
        c.paintRect64(face, 14f, 34f, 50f, 60f, 6f, 0xFF5A101B.toInt())
        c.paintRect64(face, 17f, 37f, 47f, 57f, 5f, 0xFF260509.toInt())
        c.paintHeightRect64(face, 16f, 36f, 48f, 58f, 5f, 0.16f)
        // Exposed pale teeth along top & bottom jaw
        for (tx in listOf(20f, 26f, 32f, 38f, 44f)) {
            c.paintRect64(face, tx - 1.8f, 37f, tx + 1.8f, 42f, 1f, 0xFFE5DEC9.toInt())
            c.paintRect64(face, tx - 1.6f, 52f, tx + 1.6f, 57f, 1f, 0xFFD6CEB8.toInt())
        }
        // Tear-streaked crimson cheek fissures
        c.paintLine64(face, 10f, 42f, 17f, 46f, 2.4f, 0xFF991B1B.toInt())
        c.paintLine64(face, 54f, 42f, 47f, 46f, 2.4f, 0xFF991B1B.toInt())
        c.paintBevel64(face, 0xFFC9C1D6.toInt(), 0xFF3E3545.toInt(), 2)

        // 404: Screamer Skin — pale ashen-lavender bruised skin with strained tendons
        val skin = CddaTileId.ZOMBIE_SCREAMER_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF66606E.toInt(), mid = 0xFF867E91.toInt(), light = 0xFFA8A0B5.toInt(),
            bruise = 0xFF4E3449.toInt(), vein = 0xFF9F1239.toInt(), seed = 4902, veinCount = 8,
        )
        for (tx in listOf(18f, 32f, 46f)) {
            c.paintLine64(skin, tx, 6f, tx + 2f, 58f, 2.2f, 0xFF5B4A61.toInt())
            c.paintHeightLine64(skin, tx, 6f, tx + 2f, 58f, 2.6f, 0.78f)
        }
        c.paintBevel64(skin, 0xFFBEB6CC.toInt(), 0xFF3D3445.toInt(), 2)

        // 405: Screamer Torso — blood-spattered torn crimson/plum windbreaker + collar
        run {
            val t = CddaTileId.ZOMBIE_SCREAMER_TORSO
            c.fillCelBands(t, 0xFF4A1826.toInt(), 0xFF6E2236.toInt(), 0xFF94304B.toInt(), 4903, period = 4)
            c.fillHeightBands(t, 4903, period = 4, base = 0.50f, amp = 0.14f)
            // Torn open front V-neck revealing strained throat
            c.paintPolyXY(t, floatArrayOf(18f, 0f, 46f, 0f, 36f, 28f, 28f, 28f), 0xFF8C1D2E.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(18f, 0f, 46f, 0f, 36f, 28f, 28f, 28f), 0.34f)
            // Vertical zipper seam & tattered hem
            c.paintLine64(t, 32f, 28f, 32f, 62f, 2.4f, 0xFF2B0E17.toInt())
            c.paintHeightLine64(t, 32f, 28f, 32f, 62f, 2.4f, 0.72f)
            for ((sx, sy, sr) in listOf(Triple(16f, 36f, 5.2f), Triple(48f, 26f, 4.6f), Triple(44f, 48f, 5.6f))) {
                c.paintCircle64(t, sx, sy, sr, 0xFF3B0912.toInt(), aa = 1.6f)
            }
            c.paintBevel64(t, 0xFFB0435E.toInt(), 0xFF2B0D16.toInt(), 2)
        }

        // 406: Screamer Pants — dark plum-slate torn track pants
        paintPantsBase(
            c, CddaTileId.ZOMBIE_SCREAMER_PANTS,
            dark = 0xFF272133.toInt(), mid = 0xFF3A314A.toInt(), light = 0xFF514666.toInt(),
            seamColor = 0xFF1A1524.toInt(), grimeColor = 0xFF6B1626.toInt(), tearSkin = 0xFF867E91.toInt(), seed = 4904,
        )

        // 407: Screamer Vocal Sac / Ruptured Throat Accent
        run {
            val t = CddaTileId.ZOMBIE_SCREAMER_THROAT
            c.fillCelBands(t, 0xFF7F1D1D.toInt(), 0xFFB91C1C.toInt(), 0xFFEF4444.toInt(), 4905, period = 3)
            c.fillHeightBands(t, 4905, period = 3, base = 0.56f, amp = 0.20f)
            for (ry in listOf(14f, 26f, 38f, 50f)) {
                c.paintLine64(t, 4f, ry, 60f, ry, 3.0f, 0xFF450A0A.toInt())
                c.paintLine64(t, 4f, ry + 3f, 60f, ry + 3f, 1.8f, 0xFFFCA5A5.toInt())
                c.paintHeightLine64(t, 4f, ry + 2f, 60f, ry + 2f, 3.6f, 0.88f)
            }
            c.paintBevel64(t, 0xFFF87171.toInt(), 0xFF450A0A.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 10. SMOKER ZOMBIE (408..412) — Soot-charred skin + smoldering ember vents
    // -------------------------------------------------------------------------

    private fun paintSmoker(c: AtlasCanvas) {
        // 408: Smoker Face — charred ash-grey face with glowing orange ember vents
        val face = CddaTileId.ZOMBIE_SMOKER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF26272B.toInt(), mid = 0xFF3A3C42.toInt(), light = 0xFF52555E.toInt(),
            bruise = 0xFF17181B.toInt(), vein = 0xFFF97316.toInt(), seed = 4911, veinCount = 6,
        )
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF141416.toInt(), socketInner = 0xFF0A0A0B.toInt(),
            browHighlight = 0xFF6B6F7A.toInt(),
        )
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF18181B.toInt(), cavityColor = 0xFF431407.toInt(), toothColor = 0xFFFB923C.toInt(),
        )
        // Smoldering cheek fissures
        c.paintLine64(face, 10f, 34f, 20f, 40f, 2.2f, 0xFFEA580C.toInt())
        c.paintLine64(face, 54f, 32f, 44f, 39f, 2.2f, 0xFFEA580C.toInt())
        c.paintHeightLine64(face, 10f, 34f, 20f, 40f, 2.4f, 0.28f)
        c.paintBevel64(face, 0xFF686C78.toInt(), 0xFF141518.toInt(), 2)

        // 409: Smoker Skin — cracked charcoal soot crust with dim ember lines
        val skin = CddaTileId.ZOMBIE_SMOKER_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF222327.toInt(), mid = 0xFF34363C.toInt(), light = 0xFF4B4E57.toInt(),
            bruise = 0xFF131417.toInt(), vein = 0xFFEA580C.toInt(), seed = 4912, veinCount = 7,
        )
        for ((ax, ay, ar) in listOf(Triple(18f, 20f, 4.4f), Triple(46f, 36f, 5.0f), Triple(26f, 50f, 3.8f))) {
            c.paintCircle64(skin, ax, ay, ar, 0xFF17181B.toInt())
            c.paintCircle64(skin, ax, ay, ar * 0.55f, 0xFFF97316.toInt())
            c.paintHeightDome64(skin, ax, ay, ar, 0.36f, 0.78f)
        }
        c.paintBevel64(skin, 0xFF5F636E.toInt(), 0xFF121316.toInt(), 2)

        // 410: Smoker Torso — charred soot coat with glowing respiratory vent slits
        run {
            val t = CddaTileId.ZOMBIE_SMOKER_TORSO
            c.fillCelBands(t, 0xFF1F2024.toInt(), 0xFF303238.toInt(), 0xFF454852.toInt(), 4913, period = 4)
            c.fillHeightBands(t, 4913, period = 4, base = 0.48f, amp = 0.16f)
            // High-vis singed stripe across waist
            c.paintRect64(t, 0f, 45f, 64f, 52f, 0f, 0xFF78716C.toInt())
            c.paintRect64(t, 0f, 47f, 64f, 50f, 0f, 0xFFA8A29E.toInt())
            // Glowing chest smoke vents
            for (vy in listOf(16f, 26f, 36f)) {
                c.paintRect64(t, 12f, vy, 28f, vy + 5f, 2f, 0xFF111113.toInt())
                c.paintRect64(t, 14f, vy + 1.2f, 26f, vy + 3.8f, 1f, 0xFFFB923C.toInt())
                c.paintRect64(t, 36f, vy, 52f, vy + 5f, 2f, 0xFF111113.toInt())
                c.paintRect64(t, 38f, vy + 1.2f, 50f, vy + 3.8f, 1f, 0xFFFB923C.toInt())
                c.paintHeightRect64(t, 12f, vy, 28f, vy + 5f, 2f, 0.25f)
                c.paintHeightRect64(t, 36f, vy, 52f, vy + 5f, 2f, 0.25f)
            }
            c.paintBevel64(t, 0xFF5C606C.toInt(), 0xFF111214.toInt(), 2)
        }

        // 411: Smoker Pants — singed dark ash trousers
        paintPantsBase(
            c, CddaTileId.ZOMBIE_SMOKER_PANTS,
            dark = 0xFF1A1B1E.toInt(), mid = 0xFF2A2C31.toInt(), light = 0xFF3E4148.toInt(),
            seamColor = 0xFF101114.toInt(), grimeColor = 0xFF78716C.toInt(), tearSkin = 0xFF34363C.toInt(), seed = 4914,
        )

        // 412: Smoker Coal / Smoldering Smoke Vent Accent
        run {
            val t = CddaTileId.ZOMBIE_SMOKER_COAL
            c.fillCelBands(t, 0xFF1C1917.toInt(), 0xFF292524.toInt(), 0xFF44403C.toInt(), 4915, period = 3)
            c.fillHeightBands(t, 4915, period = 3, base = 0.52f, amp = 0.22f)
            val r = Random(4915)
            for (i in 0 until 8) {
                val x0 = 6f + r.nextFloat() * 44f
                val y0 = 6f + r.nextFloat() * 44f
                val x1 = (x0 + 8f + r.nextFloat() * 14f).coerceAtMost(58f)
                val y1 = (y0 + (r.nextFloat() - 0.5f) * 16f).coerceIn(6f, 58f)
                c.paintLine64(t, x0, y0, x1, y1, 3.2f, 0xFFEA580C.toInt())
                c.paintLine64(t, x0, y0, x1, y1, 1.5f, 0xFFFDE047.toInt())
                c.paintHeightLine64(t, x0, y0, x1, y1, 3.0f, 0.24f)
            }
            c.paintBevel64(t, 0xFF57534E.toInt(), 0xFF0C0A09.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 11. BOOMER ZOMBIE (413..417) — Swollen yellow-green pustules & glowing bile
    // -------------------------------------------------------------------------

    private fun paintBoomer(c: AtlasCanvas) {
        // 413: Boomer Face — bloated puffy olive cheeks, glowing bile-drooling maw & cheek boils
        val face = CddaTileId.ZOMBIE_BOOMER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF4D5E2A.toInt(), mid = 0xFF6F843B.toInt(), light = 0xFF93AA52.toInt(),
            bruise = 0xFF36451D.toInt(), vein = 0xFFBEF264.toInt(), seed = 5101, veinCount = 6,
        )
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF283314.toInt(), socketInner = 0xFF141B0A.toInt(),
            browHighlight = 0xFFA3BD61.toInt(),
        )
        // Swollen bile cheek pustules
        for ((bx, by, br) in listOf(Triple(13f, 34f, 6.2f), Triple(51f, 32f, 5.8f))) {
            c.paintCircle64(face, bx, by, br, 0xFF3F6212.toInt())
            c.paintCircle64(face, bx, by, br * 0.72f, 0xFFBEF264.toInt())
            c.paintCircle64(face, bx - 1.4f, by - 1.4f, br * 0.28f, 0xFFFEF9C3.toInt())
            c.paintHeightDome64(face, bx, by, br, 0.55f, 0.96f)
        }
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF365314.toInt(), cavityColor = 0xFF1A2E05.toInt(), toothColor = 0xFFD9F99D.toInt(),
        )
        // Dripping bile streaks down chin
        c.paintLine64(face, 24f, 47f, 23f, 60f, 3.2f, 0xFFA3E635.toInt())
        c.paintLine64(face, 38f, 47f, 40f, 58f, 2.8f, 0xFFBEF264.toInt())
        c.paintBevel64(face, 0xFFAEC46D.toInt(), 0xFF263313.toInt(), 2)

        // 414: Boomer Skin — taut sickly olive skin stretched over glowing chartreuse boils
        val skin = CddaTileId.ZOMBIE_BOOMER_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF475726.toInt(), mid = 0xFF687D37.toInt(), light = 0xFF8AA14D.toInt(),
            bruise = 0xFF32401A.toInt(), vein = 0xFFA3E635.toInt(), seed = 5102, veinCount = 8,
        )
        for ((bx, by, br) in listOf(Triple(18f, 18f, 6.0f), Triple(46f, 28f, 7.2f), Triple(24f, 48f, 5.5f))) {
            c.paintCircle64(skin, bx, by, br, 0xFF365314.toInt())
            c.paintCircle64(skin, bx, by, br * 0.72f, 0xFFA3E635.toInt())
            c.paintCircle64(skin, bx - 1.5f, by - 1.5f, br * 0.30f, 0xFFECFCCB.toInt())
            c.paintHeightDome64(skin, bx, by, br, 0.52f, 0.94f)
        }
        c.paintBevel64(skin, 0xFF9EB55E.toInt(), 0xFF263212.toInt(), 2)

        // 415: Boomer Torso — split tattered shirt straining over a glowing pustule-studded belly
        run {
            val t = CddaTileId.ZOMBIE_BOOMER_TORSO
            c.fillCelBands(t, 0xFF3F4536.toInt(), 0xFF565E49.toInt(), 0xFF707A5F.toInt(), 5103, period = 4)
            c.fillHeightBands(t, 5103, period = 4, base = 0.48f, amp = 0.14f)
            // Split central gut tear exposing swollen chartreuse belly flesh
            c.paintCircle64(t, 32f, 36f, 20f, 0xFF365314.toInt())
            c.paintCircle64(t, 32f, 36f, 17f, 0xFF65A30D.toInt())
            c.paintCircle64(t, 32f, 36f, 12f, 0xFFA3E635.toInt())
            c.paintHeightDome64(t, 32f, 36f, 19f, 0.58f, 0.95f)
            for ((px, py, pr) in listOf(Triple(24f, 31f, 4.6f), Triple(40f, 34f, 5.2f), Triple(31f, 44f, 4.2f))) {
                c.paintCircle64(t, px, py, pr, 0xFFFEF08A.toInt())
                c.paintHeightDome64(t, px, py, pr, 0.72f, 1.0f)
            }
            c.paintBevel64(t, 0xFF838F6F.toInt(), 0xFF202619.toInt(), 2)
        }

        // 416: Boomer Pants — stretched stained dark trousers with bile spatter
        paintPantsBase(
            c, CddaTileId.ZOMBIE_BOOMER_PANTS,
            dark = 0xFF282E22.toInt(), mid = 0xFF3B4432.toInt(), light = 0xFF525E46.toInt(),
            seamColor = 0xFF191E15.toInt(), grimeColor = 0xFF84CC16.toInt(), tearSkin = 0xFF687D37.toInt(), seed = 5104,
        )

        // 417: Boomer Bile Sac / Pustule Membrane Accent
        run {
            val t = CddaTileId.ZOMBIE_BOOMER_BILE
            c.fillCelBands(t, 0xFF4D7C0F.toInt(), 0xFF84CC16.toInt(), 0xFFBEF264.toInt(), 5105, period = 3)
            c.fillHeightBands(t, 5105, period = 3, base = 0.62f, amp = 0.24f)
            val r = Random(5105)
            for (i in 0 until 10) {
                val bx = 8f + r.nextFloat() * 48f
                val by = 8f + r.nextFloat() * 48f
                val br = 3.5f + r.nextFloat() * 5.2f
                c.paintCircle64(t, bx, by, br, 0xFF3F6212.toInt())
                c.paintCircle64(t, bx, by, br * 0.76f, 0xFFD9F99D.toInt())
                c.paintCircle64(t, bx - 1.2f, by - 1.2f, br * 0.30f, 0xFFFEFCE8.toInt())
                c.paintHeightDome64(t, bx, by, br, 0.65f, 0.98f)
            }
            c.paintBevel64(t, 0xFFECFCCB.toInt(), 0xFF365314.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 12. NECROMANCER ZOMBIE (418..422) — Hooded dark cloak & violet soul runes
    // -------------------------------------------------------------------------

    private fun paintNecromancer(c: AtlasCanvas) {
        // 418: Necromancer Face — shadowed hood frame around desiccated skull cheeks & violet eyes
        val face = CddaTileId.ZOMBIE_NECRO_FACE
        c.fillCelBands(face, 0xFF151024.toInt(), 0xFF211838.toInt(), 0xFF312452.toInt(), 5201, period = 4)
        // Exposed gaunt pale-ash skull center inside deep cowl shadow
        c.paintRect64(face, 12f, 12f, 52f, 54f, 8f, 0xFF474957.toInt())
        c.paintRect64(face, 15f, 15f, 49f, 51f, 6f, 0xFF6B6F82.toInt())
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF1E1038.toInt(), socketInner = 0xFF0E071B.toInt(),
            browHighlight = 0xFF8E93A8.toInt(),
        )
        // Glowing violet eye core accents baked into sockets
        c.paintCircle64(face, 21f, 25f, 4.2f, 0xFFA855F7.toInt())
        c.paintCircle64(face, 43f, 25f, 4.2f, 0xFFA855F7.toInt())
        c.paintCircle64(face, 21f, 25f, 2.0f, 0xFFF5D0FE.toInt())
        c.paintCircle64(face, 43f, 25f, 2.0f, 0xFFF5D0FE.toInt())
        // Stitched gaunt necromancer mouth
        c.paintLine64(face, 20f, 43f, 44f, 43f, 2.8f, 0xFF181026.toInt())
        for (sx in listOf(24f, 30f, 36f, 40f)) {
            c.paintLine64(face, sx, 39f, sx, 47f, 1.8f, 0xFF2E1065.toInt())
        }
        c.paintBevel64(face, 0xFF581C87.toInt(), 0xFF0B0714.toInt(), 2)

        // 419: Necromancer Skin — desiccated ash-grey flesh traced with violet necrotic veins
        val skin = CddaTileId.ZOMBIE_NECRO_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF393B47.toInt(), mid = 0xFF525666.toInt(), light = 0xFF70758A.toInt(),
            bruise = 0xFF251A38.toInt(), vein = 0xFFC084FC.toInt(), seed = 5202, veinCount = 8,
        )
        c.paintBevel64(skin, 0xFF8C92A8.toInt(), 0xFF1D1B29.toInt(), 2)

        // 420: Necromancer Robe — midnight-indigo cloak with glowing violet sternum sigil & trim
        run {
            val t = CddaTileId.ZOMBIE_NECRO_ROBE
            c.fillCelBands(t, 0xFF161126.toInt(), 0xFF251B40.toInt(), 0xFF38295E.toInt(), 5203, period = 4)
            c.fillHeightBands(t, 5203, period = 4, base = 0.46f, amp = 0.16f)
            // Silver-violet vertical cloak hem & collar trim
            c.paintRect64(t, 28f, 0f, 36f, 64f, 0f, 0xFF120C1F.toInt())
            c.paintLine64(t, 27f, 0f, 27f, 64f, 2.2f, 0xFF9333EA.toInt())
            c.paintLine64(t, 37f, 0f, 37f, 64f, 2.2f, 0xFF9333EA.toInt())
            // Diamond necrotic sternum sigil
            c.paintLine64(t, 32f, 14f, 44f, 28f, 3.2f, 0xFFC084FC.toInt())
            c.paintLine64(t, 44f, 28f, 32f, 42f, 3.2f, 0xFFC084FC.toInt())
            c.paintLine64(t, 32f, 42f, 20f, 28f, 3.2f, 0xFFC084FC.toInt())
            c.paintLine64(t, 20f, 28f, 32f, 14f, 3.2f, 0xFFC084FC.toInt())
            c.paintCircle64(t, 32f, 28f, 4.5f, 0xFFF0ABFC.toInt())
            c.paintBevel64(t, 0xFF6B21A8.toInt(), 0xFF0C0817.toInt(), 2)
        }

        // 421: Necromancer Lower Robe Skirt — tattered deep-violet frayed cloak folds
        paintPantsBase(
            c, CddaTileId.ZOMBIE_NECRO_SKIRT,
            dark = 0xFF140F24.toInt(), mid = 0xFF23193D.toInt(), light = 0xFF36275C.toInt(),
            seamColor = 0xFF0B0714.toInt(), grimeColor = 0xFF7E22CE.toInt(), tearSkin = 0xFF525666.toInt(), seed = 5204,
        )

        // 422: Necromancer Rune / Soul-Ember Glow Accent
        run {
            val t = CddaTileId.ZOMBIE_NECRO_RUNE
            c.fillCelBands(t, 0xFF4C1D95.toInt(), 0xFF7E22CE.toInt(), 0xFFA855F7.toInt(), 5205, period = 3)
            c.fillHeightBands(t, 5205, period = 3, base = 0.65f, amp = 0.22f)
            c.paintCircle64(t, 32f, 32f, 18f, 0xFFC084FC.toInt())
            c.paintCircle64(t, 32f, 32f, 10f, 0xFFF5D0FE.toInt())
            c.paintLine64(t, 12f, 32f, 52f, 32f, 2.5f, 0xFFFAE8FF.toInt())
            c.paintLine64(t, 32f, 12f, 32f, 52f, 2.5f, 0xFFFAE8FF.toInt())
            c.paintBevel64(t, 0xFFE9D5FF.toInt(), 0xFF2E1065.toInt(), 2)
        }
    }
}

