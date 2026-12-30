package com.example.game.render

import com.example.game.core.CddaTileId
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintHeightDome64
import com.example.game.render.AtlasPainter.paintHeightLine64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintRect64

/**
 * Hand-painted 64x64 cel-shaded textures for non-zombie CDDA wildlife and Cataclysm rival threats:
 * White-Tail Deer (423..426), Timber Wolf (427..430), Giant Wasp (431..434), and Mi-Go (435..438).
 */
internal object ProceduralAtlasCddaWildTextures {
    private const val INK = 0xFF151921.toInt()

    fun paint(c: AtlasCanvas) {
        paintDeer(c)
        paintWolf(c)
        paintGiantWasp(c)
        paintMiGo(c)
    }

    private fun paintDeer(c: AtlasCanvas) {
        val russetDark = 0xFF6B3E22.toInt()
        val russetMid = 0xFFA26438.toInt()
        val russetHi = 0xFFC88A52.toInt()
        val creamMid = 0xFFEADCC5.toInt()
        val creamHi = 0xFFF7F0E2.toInt()

        // 423: Deer Face — warm russet muzzle, dark wet nose, expressive dark eyes, cream brow marks
        val face = CddaTileId.WILD_DEER_FACE
        c.fillCelBands(face, russetDark, russetMid, russetHi, 7101, period = 10)
        c.fillHeightBands(face, 7101, period = 5, base = 0.50f, amp = 0.07f)
        c.paintRect64(face, 14f, 34f, 50f, 56f, 4f, creamMid)
        c.paintRect64(face, 20f, 42f, 44f, 54f, 3f, 0xFF28201B.toInt())
        c.paintCircle64(face, 32f, 47f, 6.5f, INK)
        c.paintCircle64(face, 30f, 45f, 2f, 0xFF7B736C.toInt())
        // Dark expressive eyes with bright highlight
        c.paintCircle64(face, 18f, 24f, 6.2f, INK)
        c.paintCircle64(face, 46f, 24f, 6.2f, INK)
        c.paintCircle64(face, 16.5f, 22.5f, 2.0f, creamHi)
        c.paintCircle64(face, 44.5f, 22.5f, 2.0f, creamHi)
        c.paintLine64(face, 10f, 16f, 24f, 19f, 2.2f, creamHi)
        c.paintLine64(face, 54f, 16f, 40f, 19f, 2.2f, creamHi)
        c.paintHeightDome64(face, 32f, 46f, 10f, 0.50f, 0.80f)

        // 424: Deer Russet Coat — sleek tawny fur strokes + subtle white fawn-dapple highlights
        val coat = CddaTileId.WILD_DEER_COAT
        c.fillCelBands(coat, russetDark, russetMid, russetHi, 7102, period = 7)
        c.fillHeightBands(coat, 7102, period = 4, base = 0.48f, amp = 0.07f)
        for (i in 0..9) {
            val x = (6 + (i * 17) % 52).toFloat()
            val y = (8 + (i * 13) % 48).toFloat()
            c.paintLine64(coat, x, y, x + 5f, y + 6f, 1.8f, russetDark)
            if (i % 3 == 0) c.paintCircle64(coat, x + 3f, y + 2f, 2.2f, creamMid)
        }

        // 425: Deer Cream Belly & White Tail Tuft
        val belly = CddaTileId.WILD_DEER_BELLY
        c.fillCelBands(belly, 0xFFC5B49A.toInt(), creamMid, creamHi, 7103, period = 8)
        c.fillHeightBands(belly, 7103, period = 4, base = 0.50f, amp = 0.06f)
        c.paintLine64(belly, 8f, 12f, 56f, 12f, 2.2f, russetMid)
        c.paintLine64(belly, 12f, 52f, 52f, 52f, 2.0f, 0xFFA38D70.toInt())

        // 426: Deer Ivory Antler & Dark Hoof Texture
        val antler = CddaTileId.WILD_DEER_ANTLER
        c.fillCelBands(antler, 0xFF8B7355.toInt(), 0xFFC7B393.toInt(), 0xFFEDE2CE.toInt(), 7104, period = 6)
        c.fillHeightBands(antler, 7104, period = 4, base = 0.56f, amp = 0.08f)
        for (y in 8..56 step 12) {
            c.paintLine64(antler, 4f, y.toFloat(), 60f, y + 3f, 2.0f, 0xFF5C4B37.toInt())
            c.paintHeightLine64(antler, 4f, y.toFloat(), 60f, y + 3f, 2.0f, 0.14f)
        }
    }

    private fun paintWolf(c: AtlasCanvas) {
        val furDark = 0xFF2B313B.toInt()
        val furMid = 0xFF5B6472.toInt()
        val furHi = 0xFF94A3B8.toInt()
        val paleBelly = 0xFFD6DCE5.toInt()
        val amberEye = 0xFFF59E0B.toInt()

        // 427: Timber Wolf Face — furrowed charcoal brow, fierce amber eyes, snarling snout
        val face = CddaTileId.WILD_WOLF_FACE
        c.fillCelBands(face, furDark, furMid, furHi, 7201, period = 9)
        c.fillHeightBands(face, 7201, period = 4, base = 0.50f, amp = 0.08f)
        c.paintRect64(face, 12f, 34f, 52f, 58f, 4f, paleBelly)
        c.paintRect64(face, 24f, 38f, 40f, 48f, 3f, INK)
        // Snarling fangs
        c.paintRect64(face, 16f, 49f, 48f, 56f, 2f, INK)
        c.paintRect64(face, 19f, 50f, 23f, 55f, 1f, 0xFFF8FAFC.toInt())
        c.paintRect64(face, 41f, 50f, 45f, 55f, 1f, 0xFFF8FAFC.toInt())
        c.paintRect64(face, 26f, 51f, 38f, 54f, 1f, 0xFF991B1B.toInt())
        // Glowing amber predator eyes
        c.paintRect64(face, 12f, 18f, 26f, 28f, 2.5f, INK)
        c.paintRect64(face, 38f, 18f, 52f, 28f, 2.5f, INK)
        c.paintCircle64(face, 19f, 23f, 4.0f, amberEye)
        c.paintCircle64(face, 45f, 23f, 4.0f, amberEye)
        c.paintCircle64(face, 19f, 23f, 1.5f, INK)
        c.paintCircle64(face, 45f, 23f, 1.5f, INK)
        c.paintLine64(face, 10f, 15f, 27f, 21f, 3.0f, furDark)
        c.paintLine64(face, 54f, 15f, 37f, 21f, 3.0f, furDark)

        // 428: Timber Wolf Shaggy Ash Coat
        val coat = CddaTileId.WILD_WOLF_COAT
        c.fillCelBands(coat, furDark, furMid, furHi, 7202, period = 6)
        c.fillHeightBands(coat, 7202, period = 4, base = 0.48f, amp = 0.08f)
        for (i in 0..11) {
            val x = (5 + (i * 19) % 54).toFloat()
            val y = (6 + (i * 11) % 48).toFloat()
            c.paintLine64(coat, x, y, x - 3f, y + 9f, 2.2f, furDark)
            c.paintLine64(coat, x + 2f, y, x, y + 8f, 1.5f, furHi)
        }

        // 429: Wolf Pale Ruff & Belly — shaggy cream-silver ruff tufts with slate shading
        val belly = CddaTileId.WILD_WOLF_BELLY
        c.fillCelBands(belly, 0xFF9AA4B2.toInt(), paleBelly, 0xFFF1F5F9.toInt(), 7203, period = 7)
        c.fillHeightBands(belly, 7203, period = 4, base = 0.50f, amp = 0.06f)
        for (i in 0..7) {
            val x = (8 + (i * 15) % 48).toFloat()
            val y = (8 + (i * 11) % 44).toFloat()
            c.paintLine64(belly, x, y, x - 3f, y + 9f, 2.0f, furMid)
            c.paintLine64(belly, x + 2f, y + 1f, x, y + 8f, 1.5f, 0xFFFFFFFF.toInt())
        }
        c.paintLine64(belly, 4f, 6f, 60f, 6f, 2.2f, furDark)
        c.paintLine64(belly, 6f, 58f, 58f, 58f, 2.0f, 0xFF64748B.toInt())

        // 430: Wolf Dark Paw & Claw
        val paw = CddaTileId.WILD_WOLF_PAW
        c.fillCelBands(paw, 0xFF1A1F28.toInt(), furDark, furMid, 7204, period = 8)
        c.fillHeightBands(paw, 7204, period = 4, base = 0.48f, amp = 0.07f)
        c.paintRect64(paw, 12f, 48f, 52f, 60f, 3f, 0xFFD6DCE5.toInt())
        c.paintLine64(paw, 24f, 46f, 24f, 62f, 2.2f, INK)
        c.paintLine64(paw, 40f, 46f, 40f, 62f, 2.2f, INK)
    }

    private fun paintGiantWasp(c: AtlasCanvas) {
        val chitinDark = 0xFF18181B.toInt()
        val chitinGloss = 0xFF3F3F46.toInt()
        val hazardYellow = 0xFFFACC15.toInt()
        val hazardAmber = 0xFFEAB308.toInt()
        val wingCyan = 0xFFCFFAFE.toInt()
        val wingVein = 0xFF0E7490.toInt()

        // 431: Giant Wasp Compound-Eye Head & Mandibles
        val face = CddaTileId.WILD_WASP_FACE
        c.fillCelBands(face, chitinDark, 0xFF27272A.toInt(), chitinGloss, 7301, period = 8)
        c.fillHeightBands(face, 7301, period = 4, base = 0.52f, amp = 0.08f)
        // Yellow crown stripe
        c.paintRect64(face, 14f, 6f, 50f, 16f, 3f, hazardYellow)
        // Huge faceted crimson-amber compound eyes
        c.paintCircle64(face, 18f, 28f, 12f, INK)
        c.paintCircle64(face, 46f, 28f, 12f, INK)
        c.paintCircle64(face, 18f, 28f, 9.5f, 0xFFDC2626.toInt())
        c.paintCircle64(face, 46f, 28f, 9.5f, 0xFFDC2626.toInt())
        c.paintCircle64(face, 15f, 24f, 3.2f, 0xFFFCA5A5.toInt())
        c.paintCircle64(face, 43f, 24f, 3.2f, 0xFFFCA5A5.toInt())
        // Serrated mandibles
        c.paintLine64(face, 16f, 44f, 28f, 58f, 4.5f, hazardYellow)
        c.paintLine64(face, 48f, 44f, 36f, 58f, 4.5f, hazardYellow)
        c.paintHeightDome64(face, 18f, 28f, 10f, 0.50f, 0.80f)
        c.paintHeightDome64(face, 46f, 28f, 10f, 0.50f, 0.80f)

        // 432: Giant Wasp Hazard-Banded Abdomen
        val banded = CddaTileId.WILD_WASP_BANDED
        c.fillCelBands(banded, hazardAmber, hazardYellow, 0xFFFEF08A.toInt(), 7302, period = 16)
        c.fillHeightBands(banded, 7302, period = 5, base = 0.54f, amp = 0.09f)
        for (bandY in listOf(0, 20, 42)) {
            val y0 = bandY.toFloat()
            val y1 = (bandY + 11).toFloat()
            c.paintRect64(banded, 0f, y0, 64f, y1, 1f, chitinDark)
            c.paintLine64(banded, 0f, y1, 64f, y1, 2.2f, INK)
            c.paintHeightRect64(banded, 0f, y0, 64f, y1, 1f, 0.68f)
        }
        // Specular cel-highlight strip down center
        c.paintRect64(banded, 26f, 0f, 34f, 64f, 1f, 0x33FFFFFF)

        // 433: Giant Wasp Iridescent Veined Wing
        val wing = CddaTileId.WILD_WASP_WING
        c.fillCelBands(wing, 0xFF67E8F9.toInt(), wingCyan, 0xFFECFEFF.toInt(), 7303, period = 10)
        c.fillHeightBands(wing, 7303, period = 5, base = 0.50f, amp = 0.05f)
        c.paintRect64(wing, 0f, 0f, 64f, 5f, 1f, wingVein)
        c.paintRect64(wing, 10f, 20f, 48f, 34f, 4f, 0x55A5F3FC)
        c.paintLine64(wing, 4f, 6f, 60f, 28f, 2.2f, wingVein)
        c.paintLine64(wing, 4f, 16f, 56f, 44f, 2.0f, 0xFF155E75.toInt())
        c.paintLine64(wing, 10f, 34f, 48f, 58f, 1.8f, 0xFF0891B2.toInt())
        c.paintLine64(wing, 26f, 14f, 34f, 50f, 1.6f, INK)
        c.paintCircle64(wing, 46f, 16f, 4.0f, 0xFFFFFFFF.toInt())

        // 434: Giant Wasp Glossy Black Thorax & Stinger Chitin
        val chitin = CddaTileId.WILD_WASP_CHITIN
        c.fillCelBands(chitin, INK, chitinDark, chitinGloss, 7304, period = 8)
        c.fillHeightBands(chitin, 7304, period = 4, base = 0.56f, amp = 0.08f)
        c.paintLine64(chitin, 8f, 12f, 56f, 12f, 3.0f, hazardYellow)
        c.paintLine64(chitin, 12f, 52f, 52f, 52f, 2.5f, hazardAmber)
        c.paintRect64(chitin, 16f, 22f, 46f, 40f, 4f, 0xFF27272A.toInt())
        c.paintLine64(chitin, 20f, 24f, 44f, 24f, 2.0f, 0xFF71717A.toInt())
        c.paintCircle64(chitin, 32f, 32f, 3.0f, 0xFFFEF08A.toInt())
    }

    private fun paintMiGo(c: AtlasCanvas) {
        val pinkDark = 0xFF701A75.toInt()
        val pinkMid = 0xFFC026D3.toInt()
        val pinkHi = 0xFFF0ABFC.toInt()
        val violetDeep = 0xFF3B0764.toInt()
        val crestTeal = 0xFF2DD4BF.toInt()
        val crestGlow = 0xFF99F6E4.toInt()

        // 435: Mi-Go Eyeless Bulbous Fungal Head — ridged violet brain-folds + glowing teal antennae nodes
        val head = CddaTileId.WILD_MIGO_HEAD
        c.fillCelBands(head, violetDeep, pinkDark, pinkMid, 7401, period = 7)
        c.fillHeightBands(head, 7401, period = 4, base = 0.52f, amp = 0.10f)
        for (i in 0..4) {
            val y = 10f + i * 10f
            c.paintLine64(head, 6f, y, 58f, y + (if (i % 2 == 0) 4f else -4f), 3.0f, INK)
            c.paintLine64(head, 8f, y - 2f, 56f, y + (if (i % 2 == 0) 2f else -6f), 1.8f, pinkHi)
            c.paintHeightLine64(head, 6f, y, 58f, y, 2.5f, 0.16f)
        }
        // Luminous teal sensory nodules (no human eyes!)
        c.paintCircle64(head, 20f, 22f, 4.5f, crestTeal)
        c.paintCircle64(head, 44f, 22f, 4.5f, crestTeal)
        c.paintCircle64(head, 32f, 34f, 5.2f, crestGlow)
        c.paintCircle64(head, 22f, 46f, 3.8f, crestTeal)
        c.paintCircle64(head, 42f, 46f, 3.8f, crestTeal)

        // 436: Mi-Go Iridescent Pink-Magenta Segmented Carapace
        val carapace = CddaTileId.WILD_MIGO_CARAPACE
        c.fillCelBands(carapace, pinkDark, pinkMid, pinkHi, 7402, period = 10)
        c.fillHeightBands(carapace, 7402, period = 5, base = 0.54f, amp = 0.09f)
        for (y in listOf(16, 32, 48)) {
            c.paintLine64(carapace, 0f, y.toFloat(), 64f, y.toFloat(), 3.2f, violetDeep)
            c.paintLine64(carapace, 0f, (y + 3).toFloat(), 64f, (y + 3).toFloat(), 1.8f, pinkHi)
            c.paintHeightLine64(carapace, 0f, y.toFloat(), 64f, y.toFloat(), 2.5f, -0.18f)
        }

        // 437: Mi-Go Luminous Teal Mimicry Crest & Pincer Edge
        val crest = CddaTileId.WILD_MIGO_CREST
        c.fillCelBands(crest, 0xFF0F766E.toInt(), crestTeal, crestGlow, 7403, period = 6)
        c.fillHeightBands(crest, 7403, period = 4, base = 0.58f, amp = 0.08f)
        c.paintLine64(crest, 8f, 8f, 56f, 56f, 2.5f, 0xFFCCFBF1.toInt())
        c.paintLine64(crest, 56f, 8f, 8f, 56f, 2.5f, 0xFF134E4A.toInt())
        c.paintCircle64(crest, 32f, 32f, 8.0f, 0xFF5EEAD4.toInt())
        c.paintCircle64(crest, 32f, 32f, 3.5f, 0xFFFFFFFF.toInt())
        c.paintLine64(crest, 4f, 32f, 60f, 32f, 1.8f, INK)

        // 438: Mi-Go Ridged Dorsal Chitin Wing
        val wing = CddaTileId.WILD_MIGO_WING
        c.fillCelBands(wing, violetDeep, pinkDark, 0xFF9D174D.toInt(), 7404, period = 8)
        c.fillHeightBands(wing, 7404, period = 4, base = 0.50f, amp = 0.08f)
        for (i in 0..5) {
            c.paintLine64(wing, 4f, (8 + i * 9).toFloat(), 60f, (16 + i * 7).toFloat(), 2.4f, crestTeal)
            c.paintLine64(wing, 6f, (10 + i * 9).toFloat(), 58f, (18 + i * 7).toFloat(), 1.4f, pinkHi)
        }
        c.paintLine64(wing, 4f, 4f, 60f, 4f, 2.5f, INK)
        c.paintCircle64(wing, 22f, 26f, 3.2f, crestGlow)
        c.paintCircle64(wing, 44f, 42f, 3.2f, 0xFFE879F9.toInt())
    }
}
