package com.example.game.render

import com.example.game.core.IconStyle
import com.example.game.core.ItemDef
import com.example.game.render.AtlasPainter.lerpColor

/**
 * Painted 64x64 cel-shaded sprite painters for Tier 3A CDDA layered garments, armor,
 * high-capacity hiking pack, and tailoring repair/reinforcement materials.
 * Matches CddaResourceSprites & CddaTier2Sprites ink outlines and material palette.
 */
internal object CddaTier3Sprites {
    private const val INK = 0xFF282F38.toInt()
    private const val STEEL_DARK = 0xFF333D47.toInt()
    private const val STEEL_MID = 0xFF566270.toInt()
    private const val STEEL_HI = 0xFF9AA7B8.toInt()
    private const val STEEL_SPEC = 0xFFD9E3EE.toInt()
    private const val BRASS_MID = 0xFFC89E44.toInt()
    private const val BRASS_HI = 0xFFF2D680.toInt()

    fun paintIfTier3(b: ItemIconSprites.SpriteBuf, def: ItemDef): Boolean {
        when (def.iconStyle) {
            IconStyle.THERMAL_SHIRT -> paintThermalShirt(b)
            IconStyle.LEATHER_JACKET -> paintLeatherJacket(b)
            IconStyle.KEVLAR_VEST -> paintKevlarVest(b)
            IconStyle.TACTICAL_GLOVES -> paintTacticalGloves(b)
            IconStyle.STEEL_HELMET -> paintSteelHelmet(b)
            IconStyle.HIKING_PACK -> paintHikingPack(b)
            IconStyle.LEATHER_PATCH -> paintLeatherPatch(b)
            IconStyle.KEVLAR_PLATE -> paintKevlarPlate(b)
            else -> return false
        }
        return true
    }

    private fun paintThermalShirt(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF3A4B5C.toInt()
        val mid = 0xFF5F7A94.toInt()
        val hi = 0xFF95B3CE.toInt()
        // Long-sleeve fitted base-layer thermal waffle shirt
        b.fillPoly(
            floatArrayOf(18f, 25f, 32f, 39f, 46f, 57f, 53f, 45f, 45f, 19f, 19f, 11f, 7f),
            floatArrayOf(14f, 14f, 19f, 14f, 14f, 34f, 40f, 28f, 53f, 53f, 28f, 40f, 34f),
            INK,
        )
        b.fillPoly(
            floatArrayOf(20f, 26f, 32f, 38f, 44f, 54f, 51f, 43f, 43f, 21f, 21f, 13f, 10f),
            floatArrayOf(16f, 16f, 21f, 16f, 16f, 34f, 37f, 26f, 51f, 51f, 26f, 37f, 34f),
            mid,
        )
        // Ribbed thermal seams & cuffs
        for (y in 24..46 step 5) {
            b.line(23f, y.toFloat(), 41f, y.toFloat(), 1.2f, dark)
        }
        b.line(23f, 18f, 27f, 22f, 1.5f, hi)
        b.line(37f, 22f, 41f, 18f, 1.5f, hi)
        b.line(22f, 49f, 42f, 49f, 2.0f, dark)
    }

    private fun paintLeatherJacket(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF2B1C14.toInt()
        val mid = 0xFF5A3928.toInt()
        val hi = 0xFF8B5D43.toInt()
        // Broad-shouldered biker/field leather jacket with lapels & asymmetrical silver zipper
        b.fillPoly(
            floatArrayOf(16f, 24f, 32f, 40f, 48f, 57f, 52f, 46f, 46f, 18f, 18f, 12f, 7f),
            floatArrayOf(13f, 13f, 21f, 13f, 13f, 35f, 41f, 29f, 54f, 54f, 29f, 41f, 35f),
            INK,
        )
        b.fillPoly(
            floatArrayOf(18f, 25f, 32f, 39f, 46f, 54f, 50f, 44f, 44f, 20f, 20f, 14f, 10f),
            floatArrayOf(15f, 15f, 23f, 15f, 15f, 34f, 38f, 27f, 52f, 52f, 27f, 38f, 34f),
            mid,
        )
        // Collar lapels + specular shoulder sheen
        b.fillPoly(floatArrayOf(22f, 31f, 26f), floatArrayOf(16f, 25f, 28f), dark)
        b.fillPoly(floatArrayOf(42f, 33f, 38f), floatArrayOf(16f, 25f, 28f), dark)
        b.line(20f, 18f, 25f, 18f, 1.8f, hi)
        b.line(39f, 18f, 44f, 18f, 1.8f, hi)
        // Silver front zipper & angled zip pockets
        b.line(33f, 23f, 33f, 51f, 2.2f, STEEL_HI)
        b.line(22f, 37f, 29f, 41f, 1.6f, STEEL_SPEC)
        b.line(42f, 37f, 36f, 41f, 1.6f, STEEL_SPEC)
        // Waist buckle strap
        b.fillRect(20, 46, 44, 51, dark)
        b.fillRect(30, 46, 36, 51, BRASS_MID)
    }

    private fun paintKevlarVest(b: ItemIconSprites.SpriteBuf) {
        val kevDark = 0xFF1F2730.toInt()
        val kevMid = 0xFF364352.toInt()
        val kevHi = 0xFF5E7186.toInt()
        // Ballistic tactical plate carrier with MOLLE webbing & ceramic plate outline
        b.fillPoly(
            floatArrayOf(16f, 25f, 28f, 36f, 39f, 48f, 51f, 48f, 16f, 13f),
            floatArrayOf(12f, 12f, 21f, 21f, 12f, 12f, 26f, 53f, 53f, 26f),
            INK,
        )
        b.fillPoly(
            floatArrayOf(18f, 24f, 28f, 36f, 40f, 46f, 48f, 46f, 18f, 16f),
            floatArrayOf(14f, 14f, 23f, 23f, 14f, 14f, 27f, 51f, 51f, 27f),
            kevDark,
        )
        // Central ballistic plate panel
        b.fillPoly(
            floatArrayOf(22f, 42f, 45f, 45f, 19f, 19f),
            floatArrayOf(22f, 22f, 29f, 48f, 48f, 29f),
            kevMid,
        )
        b.line(23f, 24f, 41f, 24f, 1.6f, kevHi)
        // MOLLE tactical webbing bars & shoulder buckles
        for (y in 31..45 step 5) {
            b.line(21f, y.toFloat(), 43f, y.toFloat(), 2.0f, INK)
            b.line(22f, (y - 1).toFloat(), 42f, (y - 1).toFloat(), 1.0f, kevHi)
        }
        b.fillRect(19, 15, 24, 19, STEEL_HI)
        b.fillRect(40, 15, 45, 19, STEEL_HI)
    }

    private fun paintTacticalGloves(b: ItemIconSprites.SpriteBuf) {
        val gloveDark = 0xFF2A2622.toInt()
        val gloveMid = 0xFF4F463D.toInt()
        val knuckle = 0xFF8C9AA8.toInt()
        // Pair of armored fingerless/reinforced knuckle tactical gloves
        for (ox in floatArrayOf(0f, 21f)) {
            val oy = if (ox > 0f) 5f else 0f
            b.fillRoundRect(10f + ox, 22f + oy, 31f + ox, 50f + oy, 4f, INK)
            // Fingers
            for (fx in floatArrayOf(12f, 17f, 22f, 27f)) {
                b.fillRoundRect(fx + ox, 13f + oy, fx + 4.2f + ox, 27f + oy, 2f, INK)
                b.fillRoundRect(fx + 1.1f + ox, 14.5f + oy, fx + 3.1f + ox, 25f + oy, 1f, gloveMid)
            }
            b.fillRoundRect(12f + ox, 24f + oy, 29f + ox, 48f + oy, 3f, gloveMid)
            // Hard polymer knuckle guard bar
            b.fillRoundRect(12f + ox, 24f + oy, 29f + ox, 31f + oy, 2f, gloveDark)
            b.line(14f + ox, 27.5f + oy, 27f + ox, 27.5f + oy, 2.2f, knuckle)
            // Wrist velcro cuff
            b.fillRoundRect(12f + ox, 42f + oy, 29f + ox, 48f + oy, 1.5f, gloveDark)
            b.fillRect((16 + ox).toInt(), (44 + oy).toInt(), (25 + ox).toInt(), (46 + oy).toInt(), BRASS_MID)
        }
    }

    private fun paintSteelHelmet(b: ItemIconSprites.SpriteBuf) {
        val helmDark = 0xFF2E3A32.toInt()
        val helmMid = 0xFF4F6254.toInt()
        val helmHi = 0xFF839B89.toInt()
        // Classic PASGT/combat steel helmet dome with brim and chinstrap
        b.fillCircle(32f, 33f, 20f, INK)
        b.fillCircle(32f, 33f, 17.5f, helmDark)
        b.fillCircle(32f, 31f, 15.5f, helmMid)
        // Cut bottom flat below brim
        b.fillRect(10, 38, 54, 56, 0)
        // Flared steel rim
        b.fillRoundRect(9f, 33f, 55f, 43f, 5f, INK)
        b.fillRoundRect(11f, 35f, 53f, 41f, 4f, helmDark)
        b.fillRoundRect(13f, 36f, 51f, 39f, 2f, helmMid)
        // Specular dome highlight & helmet band
        b.line(21f, 22f, 36f, 18f, 2.6f, helmHi)
        b.line(15f, 31f, 49f, 31f, 2.4f, INK)
        // Chinstrap arc hanging beneath
        b.line(18f, 41f, 32f, 52f, 3.6f, INK)
        b.line(46f, 41f, 32f, 52f, 3.6f, INK)
        b.line(19f, 41f, 32f, 50f, 1.6f, BRASS_MID)
        b.line(45f, 41f, 32f, 50f, 1.6f, BRASS_MID)
    }

    private fun paintHikingPack(b: ItemIconSprites.SpriteBuf) {
        val frame = 0xFF9AA7B8.toInt()
        val bodyDark = 0xFF1D465E.toInt()
        val bodyMid = 0xFF2B6B8F.toInt()
        val accent = 0xFFF59E0B.toInt()
        // Tall expedition hiking pack with external aluminum frame & bedroll on top
        b.fillRoundRect(15f, 8f, 49f, 19f, 5f, INK)
        b.fillRoundRect(17f, 10f, 47f, 17f, 4f, accent)
        b.line(20f, 12f, 44f, 12f, 1.6f, BRASS_HI)
        // External side aluminum frame rails
        b.line(14f, 14f, 14f, 54f, 3.2f, INK)
        b.line(50f, 14f, 50f, 54f, 3.2f, INK)
        b.line(14f, 15f, 14f, 53f, 1.5f, frame)
        b.line(50f, 15f, 50f, 53f, 1.5f, frame)
        // Tall expedition sack
        b.fillRoundRect(16f, 17f, 48f, 55f, 6f, INK)
        b.fillRoundRect(18f, 19f, 46f, 53f, 5f, bodyDark)
        b.fillRoundRect(20f, 20f, 44f, 51f, 4f, bodyMid)
        // Compression straps & front zippered compartment
        b.fillRoundRect(21f, 36f, 43f, 50f, 3f, INK)
        b.fillRoundRect(23f, 38f, 41f, 48f, 2f, bodyDark)
        b.line(20f, 27f, 44f, 27f, 2.4f, INK)
        b.line(20f, 33f, 44f, 33f, 2.4f, INK)
        b.fillRect(29, 25, 35, 29, accent)
        b.fillRect(29, 31, 35, 35, accent)
    }

    private fun paintLeatherPatch(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF472918.toInt()
        val mid = 0xFF8C5332.toInt()
        val hi = 0xFFB87950.toInt()
        // Thick saddle-stitched tanned leather hide square
        b.fillRoundRect(11f, 14f, 53f, 50f, 5f, INK)
        b.fillRoundRect(13f, 16f, 51f, 48f, 4f, dark)
        b.fillRoundRect(15f, 18f, 49f, 46f, 3f, mid)
        b.line(18f, 21f, 44f, 21f, 1.8f, hi)
        // Perimeter saddle-stitch eyelets
        for (x in 18..46 step 6) {
            b.fillCircle(x.toFloat(), 20f, 1.3f, BRASS_HI)
            b.fillCircle(x.toFloat(), 44f, 1.3f, BRASS_HI)
        }
        for (y in 25..40 step 6) {
            b.fillCircle(18f, y.toFloat(), 1.3f, BRASS_HI)
            b.fillCircle(46f, y.toFloat(), 1.3f, BRASS_HI)
        }
    }

    private fun paintKevlarPlate(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF1F2730.toInt()
        val mid = 0xFF3E4C5C.toInt()
        val weave = lerpColor(mid, STEEL_HI, 0.35f)
        // Chamfered ballistic SAPI/Kevlar armor insert plate with crosshatch weave
        b.fillPoly(
            floatArrayOf(21f, 43f, 51f, 51f, 13f, 13f),
            floatArrayOf(11f, 11f, 21f, 53f, 53f, 21f),
            INK,
        )
        b.fillPoly(
            floatArrayOf(22f, 42f, 49f, 49f, 15f, 15f),
            floatArrayOf(13f, 13f, 22f, 51f, 51f, 22f),
            dark,
        )
        b.fillPoly(
            floatArrayOf(23f, 41f, 47f, 47f, 17f, 17f),
            floatArrayOf(15f, 15f, 23f, 49f, 49f, 23f),
            mid,
        )
        // Crosshatch aramid fiber weave sheen
        for (d in -12..18 step 6) {
            b.line((20 + d).coerceIn(18, 45).toFloat(), 22f, (18 + d).coerceIn(18, 45).toFloat(), 46f, 1.2f, weave)
        }
        b.fillRect(25, 29, 39, 36, STEEL_DARK)
        b.line(27f, 32.5f, 37f, 32.5f, 2.0f, 0xFF34D399.toInt())
    }
}
