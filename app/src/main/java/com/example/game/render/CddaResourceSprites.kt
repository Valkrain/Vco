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
}
