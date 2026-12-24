package com.example.game.render

import com.example.game.core.IconStyle
import com.example.game.core.ItemDef
import com.example.game.render.AtlasPainter.lerpColor

/**
 * Painted 64x64 cel-shaded sprite painters for the 9 CDDA base crafting resources (436..444).
 * Matches ScavengerIconSprites' worn steel, olive drab, and brass aesthetic.
 */
internal object CddaResourceSprites {
    private const val INK = 0xFF282F38.toInt()
    private const val STEEL_MID = 0xFF566270.toInt()
    private const val STEEL_HI = 0xFF9AA7B8.toInt()
    private const val STEEL_SPEC = 0xFFD9E3EE.toInt()
    private const val BRASS_DARK = 0xFF7B5C21.toInt()
    private const val BRASS_MID = 0xFFC89E44.toInt()
    private const val BRASS_HI = 0xFFF2D680.toInt()
    private const val OLIVE_DARK = 0xFF394226.toInt()
    private const val OLIVE_MID = 0xFF5E6D3E.toInt()

    fun paintIfResource(b: ItemIconSprites.SpriteBuf, def: ItemDef): Boolean {
        when (def.iconStyle) {
            IconStyle.WOOD_PLANK -> paintWoodPlank(b)
            IconStyle.PLASTIC -> paintPlastic(b)
            IconStyle.CLOTH_RAG -> paintClothRag(b)
            IconStyle.GLASS_SHARD -> paintGlassShard(b)
            IconStyle.RUBBER -> paintRubber(b)
            IconStyle.WIRE -> paintCopperWire(b)
            IconStyle.NAILS -> paintNails(b)
            IconStyle.EMPTY_CAN -> paintEmptyCan(b)
            IconStyle.GUNPOWDER_CAN -> paintGunpowderCan(b)
            IconStyle.BROKEN_ELECTRONICS -> paintBrokenElectronics(b)
            IconStyle.CIRCUIT_BOARD -> paintCircuitBoard(b)
            IconStyle.WILD_HERBS -> paintWildHerbs(b)
            IconStyle.KINDLING -> paintKindling(b)
            IconStyle.HERBAL_POULTICE -> paintHerbalPoultice(b)
            IconStyle.TINDER_BUNDLE -> paintTinderBundle(b)
            IconStyle.WILD_BERRIES -> paintWildBerries(b)
            else -> return false
        }
        return true
    }

    private fun paintWoodPlank(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF5E4326.toInt()
        val woodMid = 0xFF9F7A4F.toInt()
        val woodHi = 0xFFC9A679.toInt()
        // Diagonal stacked salvaged lumber planks with nail heads
        b.fillPoly(floatArrayOf(9f, 47f, 54f, 16f), floatArrayOf(38f, 14f, 24f, 48f), woodDark)
        b.fillPoly(floatArrayOf(11f, 46f, 51f, 17f), floatArrayOf(38f, 16f, 23f, 45f), woodMid)
        b.line(15f, 38f, 45f, 20f, 1.3f, woodHi)
        b.line(18f, 42f, 48f, 23f, 0.9f, woodDark)
        // Lower second board offset
        b.fillPoly(floatArrayOf(13f, 50f, 56f, 19f), floatArrayOf(46f, 25f, 35f, 55f), woodDark)
        b.fillPoly(floatArrayOf(15f, 49f, 53f, 20f), floatArrayOf(45f, 27f, 34f, 52f), lerpColor(woodMid, woodDark, 0.18f))
        b.line(19f, 46f, 48f, 30f, 1.1f, woodHi)
        // Exposed nail dots
        b.fillCircle(44f, 20f, 1.8f, STEEL_HI)
        b.fillCircle(20f, 40f, 1.8f, STEEL_HI)
    }

    private fun paintPlastic(b: ItemIconSprites.SpriteBuf) {
        val pDark = 0xFF2C505E.toInt()
        val pMid = 0xFF5B93A8.toInt()
        val pHi = 0xFF9AC9D9.toInt()
        // Broken jug shard + polymer plate
        b.fillPoly(floatArrayOf(12f, 38f, 46f, 50f, 22f), floatArrayOf(26f, 13f, 22f, 46f, 50f), pDark)
        b.fillPoly(floatArrayOf(15f, 37f, 44f, 47f, 24f), floatArrayOf(27f, 16f, 23f, 44f, 47f), pMid)
        b.fillPoly(floatArrayOf(19f, 36f, 39f, 25f), floatArrayOf(27f, 19f, 28f, 34f), pHi)
        b.line(22f, 25f, 34f, 20f, 1.4f, 0xFFE6F4F9.toInt())
        // Molded ribs
        b.line(24f, 37f, 43f, 33f, 1.4f, pDark)
        b.line(25f, 42f, 44f, 38f, 1.4f, pDark)
    }

    private fun paintClothRag(b: ItemIconSprites.SpriteBuf) {
        val cDark = 0xFF7D7466.toInt()
        val cMid = 0xFFD2C7B4.toInt()
        val cHi = 0xFFEDE5D8.toInt()
        // Folded torn fabric square with frayed bottom edge
        b.fillPoly(floatArrayOf(14f, 44f, 52f, 45f, 37f, 29f, 21f, 12f), floatArrayOf(17f, 14f, 43f, 51f, 46f, 52f, 47f, 49f), cDark)
        b.fillPoly(floatArrayOf(16f, 42f, 49f, 43f, 36f, 29f, 21f, 15f), floatArrayOf(19f, 16f, 42f, 48f, 43f, 49f, 44f, 46f), cMid)
        b.fillPoly(floatArrayOf(18f, 40f, 43f, 18f), floatArrayOf(21f, 19f, 31f, 34f), cHi)
        // Fabric fold crease & weave ticks
        b.line(18f, 33f, 45f, 29f, 1.6f, cDark)
        b.line(21f, 39f, 42f, 36f, 1.0f, lerpColor(cMid, cDark, 0.35f))
    }

    private fun paintGlassShard(b: ItemIconSprites.SpriteBuf) {
        val gDark = 0xFF3E6475.toInt()
        val gMid = 0xFF8FB8C9.toInt()
        val gHi = 0xFFD8F0FA.toInt()
        // Sharp jagged pane shard with bright edge gleam
        b.fillPoly(floatArrayOf(35f, 50f, 41f, 18f, 14f), floatArrayOf(9f, 29f, 53f, 46f, 25f), gDark)
        b.fillPoly(floatArrayOf(35f, 47f, 39f, 20f, 17f), floatArrayOf(12f, 29f, 50f, 44f, 27f), gMid)
        b.fillPoly(floatArrayOf(34f, 39f, 23f, 20f), floatArrayOf(15f, 32f, 39f, 28f), gHi)
        b.line(34f, 14f, 20f, 27f, 1.5f, 0xFFFFFFFF.toInt())
        b.line(35f, 14f, 45f, 29f, 1.1f, 0xFFFFFFFF.toInt())
    }

    private fun paintRubber(b: ItemIconSprites.SpriteBuf) {
        val rDark = 0xFF1F2328.toInt()
        val rMid = 0xFF3D434A.toInt()
        val rHi = 0xFF6B737D.toInt()
        // Cut tire tread arc section
        b.fillPoly(floatArrayOf(12f, 28f, 47f, 54f, 43f, 27f, 16f), floatArrayOf(40f, 20f, 18f, 32f, 44f, 36f, 50f), rDark)
        b.fillPoly(floatArrayOf(15f, 29f, 46f, 51f, 42f, 28f, 18f), floatArrayOf(39f, 23f, 21f, 32f, 41f, 33f, 47f), rMid)
        // Raised tread bars
        for ((x0, y0, x1, y1) in listOf(
            arrayOf(22f, 28f, 29f, 33f),
            arrayOf(31f, 22f, 38f, 29f),
            arrayOf(40f, 21f, 47f, 28f),
        )) {
            b.line(x0, y0, x1, y1, 2.2f, rHi)
        }
    }

    private fun paintCopperWire(b: ItemIconSprites.SpriteBuf) {
        val cuDark = 0xFF6B391E.toInt()
        val cuMid = 0xFFC77346.toInt()
        val cuHi = 0xFFF2AA7E.toInt()
        // Coiled copper spool loop with stripped ends
        b.strokeCircle(31f, 33f, 17f, 6.2f, cuDark)
        b.strokeCircle(31f, 33f, 17f, 4.0f, cuMid)
        b.strokeCircle(30f, 32f, 15.8f, 1.5f, cuHi)
        b.strokeCircle(31f, 33f, 11.5f, 3.0f, cuDark)
        b.strokeCircle(31f, 33f, 11.5f, 1.6f, cuMid)
        // Tie band + loose stripped wire tail
        b.fillRoundRect(11f, 29f, 21f, 36f, 1.5f, OLIVE_MID)
        b.line(44f, 44f, 55f, 51f, 2.6f, cuDark)
        b.line(44f, 44f, 54f, 50f, 1.3f, cuHi)
    }

    private fun paintNails(b: ItemIconSprites.SpriteBuf) {
        // Fan of three angled steel carpenter nails
        val specs = listOf(
            arrayOf(16f, 48f, 38f, 15f),
            arrayOf(25f, 52f, 47f, 19f),
            arrayOf(34f, 50f, 51f, 29f),
        )
        for ((x0, y0, x1, y1) in specs) {
            b.line(x0, y0, x1, y1, 3.6f, INK)
            b.line(x0, y0, x1, y1, 2.0f, STEEL_HI)
            b.line(x0, y0, (x0 + x1) * 0.5f, (y0 + y1) * 0.5f, 0.9f, STEEL_SPEC)
            // Flat nail head perpendicular at tip
            b.fillCircle(x1, y1, 3.8f, INK)
            b.fillCircle(x1, y1, 2.5f, STEEL_HI)
        }
    }

    private fun paintEmptyCan(b: ItemIconSprites.SpriteBuf) {
        // Open crushed tin can with hollow interior rim
        b.fillRoundRect(18f, 19f, 46f, 52f, 5f, INK)
        b.fillRoundRect(20f, 21f, 44f, 50f, 4f, STEEL_MID)
        b.line(23f, 25f, 23f, 46f, 1.8f, STEEL_SPEC)
        // Ribbed horizontal grooves
        for (ry in floatArrayOf(31f, 37f, 43f)) {
            b.line(20f, ry, 44f, ry, 1.2f, INK)
        }
        // Hollow open mouth
        b.fillRoundRect(17f, 15f, 47f, 24f, 4f, INK)
        b.fillRoundRect(19f, 16.5f, 45f, 22.5f, 3f, STEEL_HI)
        b.fillRoundRect(21f, 18f, 43f, 21f, 2f, 0xFF1F242C.toInt())
        // Peeking peeled lid tab
        b.fillPoly(floatArrayOf(35f, 47f, 44f, 33f), floatArrayOf(15f, 10f, 16f, 18f), STEEL_HI)
    }

    private fun paintGunpowderCan(b: ItemIconSprites.SpriteBuf) {
        // Compact brass-and-olive powder flask / charge canister
        b.fillRoundRect(26f, 9f, 38f, 17f, 2f, BRASS_DARK)
        b.fillRoundRect(28f, 11f, 36f, 16f, 1.5f, BRASS_HI)
        b.fillRoundRect(16f, 16f, 48f, 52f, 6f, OLIVE_DARK)
        b.fillRoundRect(18f, 18f, 46f, 50f, 5f, OLIVE_MID)
        // Hazard brass label stripe
        b.fillRoundRect(18f, 28f, 46f, 41f, 1.5f, BRASS_DARK)
        b.fillRoundRect(19f, 29f, 45f, 39f, 1.0f, BRASS_MID)
        // Dark powder flame/spark diamond emblem
        b.fillPoly(floatArrayOf(32f, 37f, 32f, 27f), floatArrayOf(30f, 34f, 38f, 34f), INK)
        b.fillCircle(32f, 34f, 1.6f, 0xFFFACC15.toInt())
        b.line(21f, 20f, 21f, 47f, 1.3f, BRASS_HI)
    }

    private fun paintBrokenElectronics(b: ItemIconSprites.SpriteBuf) {
        val shellDark = 0xFF28343C.toInt()
        val shellMid = 0xFF4A606E.toInt()
        val shellHi = 0xFF7B98A8.toInt()
        // Cracked plastic gadget housing with exposed copper wires & dark screen
        b.fillRoundRect(13f, 17f, 51f, 49f, 5f, shellDark)
        b.fillRoundRect(15f, 19f, 49f, 47f, 4f, shellMid)
        b.fillRoundRect(19f, 23f, 41f, 37f, 2.5f, INK)
        b.line(22f, 26f, 35f, 35f, 1.2f, shellHi)
        b.line(26f, 35f, 37f, 25f, 1.0f, 0xFF38BDF8.toInt())
        // Exposed wire pigtails + spark corner
        b.line(48f, 28f, 56f, 22f, 2.0f, 0xFFC77346.toInt())
        b.line(48f, 34f, 57f, 39f, 2.0f, 0xFFD4A34A.toInt())
        b.fillCircle(44f, 41f, 2.3f, 0xFF9AA7B8.toInt())
        b.line(18f, 21f, 44f, 21f, 1.2f, shellHi)
    }

    private fun paintCircuitBoard(b: ItemIconSprites.SpriteBuf) {
        val pcbDark = 0xFF194232.toInt()
        val pcbMid = 0xFF2B6E52.toInt()
        val pcbHi = 0xFF47A37C.toInt()
        // Rectangular green PCB with brass edge fingers, traces, and IC chip
        b.fillRoundRect(11f, 16f, 53f, 48f, 3f, pcbDark)
        b.fillRoundRect(13f, 18f, 51f, 46f, 2.5f, pcbMid)
        // Gold copper trace lines
        b.line(16f, 26f, 30f, 26f, 1.4f, BRASS_HI)
        b.line(30f, 26f, 35f, 32f, 1.4f, BRASS_HI)
        b.line(18f, 39f, 46f, 39f, 1.3f, pcbHi)
        b.line(38f, 23f, 46f, 23f, 1.3f, BRASS_HI)
        // Central dark IC chip + pins
        b.fillRoundRect(24f, 25f, 40f, 39f, 1.5f, INK)
        for (px in floatArrayOf(27f, 32f, 37f)) {
            b.line(px, 22f, px, 25f, 1.5f, STEEL_HI)
            b.line(px, 39f, px, 42f, 1.5f, STEEL_HI)
        }
        // Brass edge connector pads
        for (px in floatArrayOf(17f, 23f, 29f, 35f, 41f, 47f)) {
            b.fillRoundRect(px - 1.5f, 43f, px + 1.5f, 48f, 0.8f, BRASS_MID)
        }
    }

    private fun paintWildHerbs(b: ItemIconSprites.SpriteBuf) {
        val hDark = 0xFF3E562C.toInt()
        val hMid = 0xFF6B8E4E.toInt()
        val hHi = 0xFF9EC478.toInt()
        // Tied bundle of three leafy medicinal herb stems
        b.line(32f, 52f, 22f, 18f, 2.8f, hDark)
        b.line(32f, 52f, 32f, 14f, 2.8f, hDark)
        b.line(32f, 52f, 43f, 20f, 2.8f, hDark)
        b.line(32f, 50f, 22f, 20f, 1.4f, hMid)
        b.line(32f, 50f, 32f, 16f, 1.4f, hMid)
        b.line(32f, 50f, 43f, 22f, 1.4f, hMid)
        // Leaves
        for ((lx, ly, r) in listOf(
            arrayOf(21f, 24f, 6.2f), arrayOf(32f, 19f, 6.8f), arrayOf(42f, 25f, 6.0f),
            arrayOf(26f, 33f, 5.5f), arrayOf(38f, 34f, 5.5f),
        )) {
            b.fillCircle(lx, ly, r, hDark)
            b.fillCircle(lx, ly, r - 1.4f, hMid)
            b.fillCircle(lx - 1.2f, ly - 1.3f, r * 0.4f, hHi)
        }
        // Twine tie
        b.fillRoundRect(26f, 41f, 38f, 46f, 1.5f, BRASS_MID)
    }

    private fun paintKindling(b: ItemIconSprites.SpriteBuf) {
        val kDark = 0xFF4D351E.toInt()
        val kMid = 0xFF8C643C.toInt()
        val kHi = 0xFFC29563.toInt()
        // Criss-crossed dry twigs and bark splinters
        val twigs = listOf(
            arrayOf(12f, 46f, 50f, 20f),
            arrayOf(15f, 24f, 52f, 48f),
            arrayOf(18f, 50f, 44f, 14f),
            arrayOf(20f, 37f, 48f, 33f),
        )
        for ((x0, y0, x1, y1) in twigs) {
            b.line(x0, y0, x1, y1, 5.0f, kDark)
            b.line(x0, y0, x1, y1, 2.8f, kMid)
            b.line(x0, y0, (x0 + x1) * 0.55f, (y0 + y1) * 0.55f, 1.1f, kHi)
        }
    }

    private fun paintHerbalPoultice(b: ItemIconSprites.SpriteBuf) {
        val cDark = 0xFF7D7466.toInt()
        val cMid = 0xFFD2C7B4.toInt()
        val hDark = 0xFF2D593C.toInt()
        val hMid = 0xFF5D9468.toInt()
        val hHi = 0xFF9EE0AC.toInt()
        // Folded cloth bandage pad packed with green herbal paste
        b.fillPoly(floatArrayOf(13f, 39f, 52f, 26f), floatArrayOf(34f, 14f, 30f, 50f), cDark)
        b.fillPoly(floatArrayOf(16f, 39f, 49f, 26f), floatArrayOf(34f, 17f, 30f, 47f), cMid)
        // Green herb poultice center smear + medical cross glint
        b.fillCircle(32f, 32f, 9.5f, hDark)
        b.fillCircle(32f, 32f, 7.6f, hMid)
        b.fillCircle(30f, 30f, 3.2f, hHi)
        b.line(22f, 25f, 42f, 39f, 1.5f, 0xFFEDE5D8.toInt())
    }

    private fun paintTinderBundle(b: ItemIconSprites.SpriteBuf) {
        val tDark = 0xFF5A3B1B.toInt()
        val tMid = 0xFFA6783C.toInt()
        val tHi = 0xFFDEC078.toInt()
        // Tightly bound dry grass/bark nest with ember spark highlight
        b.fillCircle(32f, 33f, 18f, tDark)
        b.fillCircle(32f, 33f, 15.5f, tMid)
        for ((x0, y0, x1, y1) in listOf(
            arrayOf(17f, 30f, 47f, 26f),
            arrayOf(18f, 37f, 46f, 31f),
            arrayOf(20f, 42f, 44f, 38f),
            arrayOf(22f, 24f, 43f, 41f),
        )) {
            b.line(x0, y0, x1, y1, 1.6f, tHi)
        }
        // Cord tie around center
        b.fillRoundRect(27f, 14f, 37f, 52f, 2f, OLIVE_DARK)
        b.fillRoundRect(29f, 15f, 35f, 51f, 1.5f, OLIVE_MID)
        // Subtle warm amber spark core
        b.fillCircle(32f, 32f, 2.8f, 0xFFFB923C.toInt())
        b.fillCircle(32f, 31.5f, 1.4f, 0xFFFACC15.toInt())
    }

    private fun paintWildBerries(b: ItemIconSprites.SpriteBuf) {
        val leafDark = 0xFF2D4522.toInt()
        val leafMid = 0xFF4F733A.toInt()
        val leafHi = 0xFF7CA658.toInt()
        val berryDark = 0xFF6B1B2A.toInt()
        val berryMid = 0xFFB83246.toInt()
        val berryHi = 0xFFFCA5A5.toInt()
        // Sprig leaves behind berry cluster
        b.line(32f, 14f, 32f, 28f, 3.0f, leafDark)
        for ((lx, ly, r) in listOf(Triple(22f, 22f, 8.2f), Triple(42f, 22f, 8.2f))) {
            b.fillCircle(lx, ly, r, leafDark)
            b.fillCircle(lx, ly, r - 1.5f, leafMid)
            b.fillCircle(lx - 1.8f, ly - 1.8f, r * 0.38f, leafHi)
        }
        // Clustered wild berries with cel highlights
        for ((bx, by, r) in listOf(
            Triple(22f, 36f, 8.4f),
            Triple(41f, 36f, 8.4f),
            Triple(32f, 44f, 9.2f),
            Triple(32f, 31f, 8.0f),
        )) {
            b.fillCircle(bx, by, r + 1.4f, INK)
            b.fillCircle(bx, by, r, berryDark)
            b.fillCircle(bx - 0.8f, by - 0.9f, r * 0.78f, berryMid)
            b.fillCircle(bx - 2.6f, by - 2.8f, r * 0.30f, berryHi)
        }
    }
}
