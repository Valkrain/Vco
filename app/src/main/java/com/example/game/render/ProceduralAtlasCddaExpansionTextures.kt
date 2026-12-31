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

/**
 * Hand-painted 64x64 cel-shaded textures for the CDDA survival expansion:
 * Skeletal Juggernaut (439..443), Charcoal Kiln (444..446), Makeshift Forge (447..449),
 * Iron Anvil (450..451), and Insulated Rubber Hazard Swatch (452).
 */
internal object ProceduralAtlasCddaExpansionTextures {
    private const val INK = 0xFF151921.toInt()

    fun paint(c: AtlasCanvas) {
        paintSkeletalJuggernaut(c)
        paintCharcoalKiln(c)
        paintMakeshiftForge(c)
        paintIronAnvil(c)
        paintRubberHazardSwatch(c)
    }

    private fun paintSkeletalJuggernaut(c: AtlasCanvas) {
        // 439: Calcified Skull-Plate Face with sunken crimson-lit sockets & fused jawbone
        val face = CddaTileId.ZOMBIE_JUGG_FACE
        c.fillCelBands(face, 0xFF7D7466.toInt(), 0xFFB8AEA0.toInt(), 0xFFDFD7C8.toInt(), 8101, period = 6)
        c.fillHeightBands(face, 8101, period = 4, base = 0.56f, amp = 0.12f)
        c.paintRect64(face, 2f, 4f, 62f, 18f, 4f, 0xFFCBC1B1.toInt())
        c.paintLine64(face, 4f, 18f, 60f, 18f, 3.0f, INK)
        c.paintHeightRect64(face, 2f, 4f, 62f, 18f, 4f, 0.88f)
        // Exposed necrotic tendon cheek vents
        c.paintRect64(face, 4f, 32f, 14f, 52f, 2f, 0xFF4F2026.toInt())
        c.paintRect64(face, 50f, 32f, 60f, 52f, 2f, 0xFF4F2026.toInt())
        // Deep cranial eye cavities
        c.paintRect64(face, 12f, 22f, 27f, 35f, 3f, INK)
        c.paintRect64(face, 37f, 22f, 52f, 35f, 3f, INK)
        c.paintHeightRect64(face, 12f, 22f, 27f, 35f, 3f, 0.18f)
        c.paintHeightRect64(face, 37f, 22f, 52f, 35f, 3f, 0.18f)
        // Nasal slit + fused bone mandible teeth
        c.paintRect64(face, 29f, 34f, 35f, 42f, 1.5f, INK)
        c.paintRect64(face, 15f, 46f, 49f, 58f, 3f, INK)
        for (i in 0..5) {
            val tx = 18f + i * 5f
            c.paintRect64(face, tx, 47f, tx + 3.4f, 56f, 0.8f, 0xFFEAE3D5.toInt())
            c.paintHeightRect64(face, tx, 47f, tx + 3.4f, 56f, 0.8f, 0.80f)
        }
        c.paintLine64(face, 14f, 9f, 28f, 16f, 2.2f, 0xFF5A5248.toInt())
        c.paintLine64(face, 49f, 7f, 42f, 17f, 2.0f, 0xFF5A5248.toInt())
        c.paintBevel64(face, 0xFFEDE6D8.toInt(), 0xFF4B453C.toInt(), 2)

        // 440: Calcified Bone Carapace
        val bone = CddaTileId.ZOMBIE_JUGG_BONE
        c.fillCelBands(bone, 0xFF948A7B.toInt(), 0xFFC8BFB0.toInt(), 0xFFEBE4D7.toInt(), 8102, period = 5)
        c.fillHeightBands(bone, 8102, period = 4, base = 0.58f, amp = 0.12f)
        for (y in listOf(14f, 32f, 48f)) {
            c.paintLine64(bone, 2f, y, 62f, y + 2f, 2.6f, 0xFF635B50.toInt())
            c.paintLine64(bone, 2f, y + 2.5f, 62f, y + 4.5f, 1.4f, 0xFFF5F0E6.toInt())
            c.paintHeightLine64(bone, 2f, y, 62f, y + 2f, 2.8f, 0.30f)
        }
        c.paintLine64(bone, 18f, 6f, 24f, 28f, 2.0f, INK)
        c.paintLine64(bone, 44f, 34f, 38f, 58f, 1.8f, INK)
        c.paintBevel64(bone, 0xFFF7F2E8.toInt(), 0xFF595146.toInt(), 2)

        // 441: Dark Exposed Sinew & Crimson-Charcoal Muscle
        val flesh = CddaTileId.ZOMBIE_JUGG_FLESH
        c.fillCelBands(flesh, 0xFF3A1A1E.toInt(), 0xFF5C262C.toInt(), 0xFF7D363D.toInt(), 8103, period = 4)
        c.fillHeightBands(flesh, 8103, period = 4, base = 0.48f, amp = 0.12f)
        for (x in listOf(12f, 26f, 40f, 52f)) {
            c.paintLine64(flesh, x, 2f, x + 2f, 62f, 2.4f, 0xFF281013.toInt())
            c.paintLine64(flesh, x + 3f, 2f, x + 5f, 62f, 1.4f, 0xFF9C4B52.toInt())
            c.paintHeightLine64(flesh, x, 2f, x + 2f, 62f, 2.4f, 0.72f)
        }
        c.paintBevel64(flesh, 0xFF94444B.toInt(), 0xFF210C0F.toInt(), 2)

        // 442: Interlocking Bone-Plate Torso Ribcage
        val plate = CddaTileId.ZOMBIE_JUGG_PLATE
        c.fillCelBands(plate, 0xFF2D2528.toInt(), 0xFF45363B.toInt(), 0xFF5D494F.toInt(), 8104, period = 4)
        c.fillHeightBands(plate, 8104, period = 4, base = 0.42f, amp = 0.10f)
        // Heavy white-ivory sternum + interlocking rib plates
        c.paintRect64(plate, 26f, 4f, 38f, 56f, 3f, 0xFFD9D0C0.toInt())
        c.paintHeightRect64(plate, 26f, 4f, 38f, 56f, 3f, 0.90f)
        for (ry in listOf(10f, 22f, 34f, 46f)) {
            c.paintRect64(plate, 4f, ry, 27f, ry + 7f, 2.5f, 0xFFC5BCAE.toInt())
            c.paintRect64(plate, 37f, ry, 60f, ry + 7f, 2.5f, 0xFFC5BCAE.toInt())
            c.paintLine64(plate, 5f, ry + 1f, 26f, ry + 1f, 1.5f, 0xFFF2ECE0.toInt())
            c.paintLine64(plate, 38f, ry + 1f, 59f, ry + 1f, 1.5f, 0xFFF2ECE0.toInt())
            c.paintHeightRect64(plate, 4f, ry, 27f, ry + 7f, 2.5f, 0.86f)
            c.paintHeightRect64(plate, 37f, ry, 60f, ry + 7f, 2.5f, 0.86f)
        }
        c.paintBevel64(plate, 0xFFEBE4D7.toInt(), 0xFF1F191C.toInt(), 3)

        // 443: Tattered Dark Armored Pants with Bone Greave Straps
        val pants = CddaTileId.ZOMBIE_JUGG_PANTS
        c.fillCelBands(pants, 0xFF1E2026.toInt(), 0xFF2C3039.toInt(), 0xFF3E4452.toInt(), 8105, period = 4)
        c.fillHeightBands(pants, 8105, period = 4, base = 0.50f, amp = 0.10f)
        c.paintRect64(pants, 0f, 0f, 64f, 9f, 0f, 0xFF16181D.toInt())
        c.paintRect64(pants, 22f, 2f, 42f, 9f, 2f, 0xFFB8AEA0.toInt())
        c.paintLine64(pants, 32f, 10f, 32f, 62f, 2.4f, INK)
        // Calcified knee bone plates
        c.paintRect64(pants, 6f, 28f, 26f, 44f, 3f, 0xFFC5BCAE.toInt())
        c.paintRect64(pants, 38f, 28f, 58f, 44f, 3f, 0xFFC5BCAE.toInt())
        c.paintHeightRect64(pants, 6f, 28f, 26f, 44f, 3f, 0.84f)
        c.paintHeightRect64(pants, 38f, 28f, 58f, 44f, 3f, 0.84f)
        c.paintBevel64(pants, 0xFF565E70.toInt(), 0xFF13151A.toInt(), 2)
    }

    private fun paintCharcoalKiln(c: AtlasCanvas) {
        // 444: Clay & soot-stained kiln masonry dome
        val body = CddaTileId.CHARCOAL_KILN_BODY
        c.fillCelBands(body, 0xFF47372D.toInt(), 0xFF6B5344.toInt(), 0xFF8C6D59.toInt(), 8201, period = 6)
        c.fillHeightBands(body, 8201, period = 4, base = 0.52f, amp = 0.10f)
        for (row in 0..3) {
            val y = row * 16f
            c.paintLine64(body, 0f, y, 64f, y, 2.2f, 0xFF2B2019.toInt())
            val off = if (row % 2 == 0) 0f else 16f
            for (col in 0..2) {
                val x = (col * 32f + off) % 64f
                c.paintLine64(body, x, y, x, y + 16f, 2.0f, 0xFF2B2019.toInt())
            }
        }
        // Soot smudges
        c.paintCircle64(body, 18f, 12f, 10f, 0x441A1512, aa = 4f)
        c.paintCircle64(body, 48f, 22f, 12f, 0x441A1512, aa = 4f)
        c.paintBevel64(body, 0xFFA3826B.toInt(), 0xFF2C211A.toInt(), 2)

        // 445: Sootted iron-capped kiln top vent
        val top = CddaTileId.CHARCOAL_KILN_TOP
        c.fillCelBands(top, 0xFF2B2624.toInt(), 0xFF423A36.toInt(), 0xFF5A4F4A.toInt(), 8202, period = 5)
        c.fillHeightBands(top, 8202, period = 4, base = 0.52f, amp = 0.08f)
        c.paintCircle64(top, 32f, 32f, 20f, INK)
        c.paintCircle64(top, 32f, 32f, 15f, 0xFF1F1916.toInt())
        c.paintCircle64(top, 32f, 32f, 9f, 0xFFEA580C.toInt())
        c.paintCircle64(top, 32f, 32f, 5f, 0xFFFDE047.toInt())
        c.paintHeightDome64(top, 32f, 32f, 20f, 0.48f, 0.25f)

        // 446: Riveted kiln iron hatch door
        val door = CddaTileId.CHARCOAL_KILN_DOOR
        c.fillCelBands(door, 0xFF252A32.toInt(), 0xFF39414C.toInt(), 0xFF525D6B.toInt(), 8203, period = 5)
        c.fillHeightBands(door, 8203, period = 4, base = 0.58f, amp = 0.09f)
        c.paintRect64(door, 6f, 6f, 58f, 58f, 4f, 0xFF2B313A.toInt())
        c.paintRect64(door, 11f, 11f, 53f, 53f, 3f, 0xFF434C59.toInt())
        // Horizontal vent slit showing embers
        c.paintRect64(door, 16f, 38f, 48f, 45f, 2f, INK)
        c.paintRect64(door, 18f, 40f, 46f, 43f, 1f, 0xFFF97316.toInt())
        // Iron bar latch + rivets
        c.paintRect64(door, 16f, 20f, 48f, 25f, 1.5f, 0xFF7B8796.toInt())
        for ((rx, ry) in listOf(12f to 12f, 52f to 12f, 12f to 52f, 52f to 52f)) {
            c.paintCircle64(door, rx, ry, 2.5f, 0xFF9AA5B4.toInt())
            c.paintHeightDome64(door, rx, ry, 2.5f, 0.6f, 0.9f)
        }
        c.paintBevel64(door, 0xFF6B7785.toInt(), 0xFF171B20.toInt(), 2)
    }

    private fun paintMakeshiftForge(c: AtlasCanvas) {
        // 447: Refractory fire-brick hearth
        val brick = CddaTileId.FORGE_BRICK
        c.fillCelBands(brick, 0xFF4E2F26.toInt(), 0xFF744536.toInt(), 0xFF945A46.toInt(), 8301, period = 6)
        c.fillHeightBands(brick, 8301, period = 4, base = 0.54f, amp = 0.10f)
        for (row in 0..3) {
            val y = row * 16f
            c.paintLine64(brick, 0f, y, 64f, y, 2.5f, 0xFF2B2320.toInt())
            val off = if (row % 2 == 0) 8f else 24f
            for (x in listOf(off, off + 32f)) {
                c.paintLine64(brick, x % 64f, y, x % 64f, y + 16f, 2.2f, 0xFF2B2320.toInt())
            }
        }
        c.paintBevel64(brick, 0xFFB06E58.toInt(), 0xFF2C1A15.toInt(), 2)

        // 448: Glowing charcoal coal bed
        val coals = CddaTileId.FORGE_COALS
        c.fillCelBands(coals, 0xFF1C1716.toInt(), 0xFF332622.toInt(), 0xFF4A332B.toInt(), 8302, period = 5)
        c.fillHeightBands(coals, 8302, period = 4, base = 0.48f, amp = 0.14f)
        val coalSpecs = listOf(
            Triple(18f, 20f, 8f) to 0xFFEA580C.toInt(),
            Triple(42f, 22f, 7f) to 0xFFF97316.toInt(),
            Triple(30f, 36f, 9f) to 0xFFFACC15.toInt(),
            Triple(18f, 48f, 6f) to 0xFFDC2626.toInt(),
            Triple(46f, 44f, 8f) to 0xFFEA580C.toInt(),
        )
        for ((pos, col) in coalSpecs) {
            val (cx, cy, r) = pos
            c.paintCircle64(coals, cx, cy, r, col, aa = 2.0f)
            c.paintHeightDome64(coals, cx, cy, r, 0.50f, 0.85f)
        }
        c.paintCircle64(coals, 30f, 36f, 4.5f, 0xFFFEF08A.toInt())

        // 449: Stitched leather bellows & wood paddles
        val bellows = CddaTileId.FORGE_BELLOWS
        c.fillCelBands(bellows, 0xFF4B3221.toInt(), 0xFF704B32.toInt(), 0xFF916242.toInt(), 8303, period = 5)
        c.fillHeightBands(bellows, 8303, period = 4, base = 0.54f, amp = 0.10f)
        for (y in listOf(16f, 32f, 48f)) {
            c.paintLine64(bellows, 6f, y, 58f, y, 3.0f, 0xFF2E1E14.toInt())
            c.paintLine64(bellows, 6f, y + 3f, 58f, y + 3f, 1.4f, 0xFFB07D56.toInt())
            c.paintHeightLine64(bellows, 6f, y, 58f, y, 2.5f, 0.28f)
        }
        c.paintCircle64(bellows, 32f, 32f, 6.0f, 0xFFB45309.toInt())
        c.paintCircle64(bellows, 32f, 32f, 2.5f, 0xFFFDE68A.toInt())
        c.paintBevel64(bellows, 0xFFA87754.toInt(), 0xFF2B1C13.toInt(), 2)
    }

    private fun paintIronAnvil(c: AtlasCanvas) {
        // 450: Forged dark steel anvil face with crisp bright hammer sheen
        val iron = CddaTileId.ANVIL_IRON
        c.fillCelBands(iron, 0xFF252D38.toInt(), 0xFF3E4A59.toInt(), 0xFF607082.toInt(), 8401, period = 4)
        c.fillHeightBands(iron, 8401, period = 4, base = 0.62f, amp = 0.08f)
        c.paintRect64(iron, 4f, 6f, 60f, 14f, 1f, 0xFF94A3B8.toInt())
        c.paintLine64(iron, 8f, 10f, 54f, 10f, 2.0f, 0xFFE2E8F0.toInt())
        c.paintLine64(iron, 12f, 26f, 28f, 38f, 1.5f, 0xFF7B8CA0.toInt())
        c.paintLine64(iron, 40f, 22f, 52f, 30f, 1.5f, 0xFF1F2730.toInt())
        c.paintRect64(iron, 46f, 20f, 54f, 28f, 1f, INK)
        c.paintBevel64(iron, 0xFFCBD5E1.toInt(), 0xFF171C24.toInt(), 3)

        // 451: Bound oak chopping stump block
        val stump = CddaTileId.ANVIL_STUMP
        c.fillCelBands(stump, 0xFF47301F.toInt(), 0xFF6E4B30.toInt(), 0xFF8F6442.toInt(), 8402, period = 6)
        c.fillHeightBands(stump, 8402, period = 4, base = 0.50f, amp = 0.10f)
        for (x in listOf(12f, 24f, 36f, 48f)) {
            c.paintLine64(stump, x, 0f, x + 2f, 64f, 2.2f, 0xFF332215.toInt())
        }
        // Forged iron reinforcing bands
        c.paintRect64(stump, 0f, 10f, 64f, 18f, 0f, 0xFF2B323C.toInt())
        c.paintRect64(stump, 0f, 44f, 64f, 52f, 0f, 0xFF2B323C.toInt())
        for (x in listOf(14f, 32f, 50f)) {
            c.paintCircle64(stump, x, 14f, 2.2f, 0xFF94A3B8.toInt())
            c.paintCircle64(stump, x, 48f, 2.2f, 0xFF94A3B8.toInt())
        }
        c.paintBevel64(stump, 0xFFA67854.toInt(), 0xFF2B1C12.toInt(), 2)
    }

    private fun paintRubberHazardSwatch(c: AtlasCanvas) {
        // 452: High-visibility yellow/charcoal insulated rubber hazard swatch
        val t = CddaTileId.RUBBER_HAZARD_SWATCH
        c.fillCelBands(t, 0xFFCA8A04.toInt(), 0xFFFACC15.toInt(), 0xFFFEF08A.toInt(), 8501, period = 8)
        c.fillHeightBands(t, 8501, period = 4, base = 0.56f, amp = 0.08f)
        for (off in listOf(-16f, 8f, 32f, 56f)) {
            c.paintLine64(t, off, 0f, off + 24f, 64f, 9f, 0xFF1E293B.toInt())
            c.paintLine64(t, off + 2f, 0f, off + 26f, 64f, 2.0f, 0xFF475569.toInt())
        }
        c.paintBevel64(t, 0xFFFEF9C3.toInt(), 0xFF0F172A.toInt(), 2)
    }
}
