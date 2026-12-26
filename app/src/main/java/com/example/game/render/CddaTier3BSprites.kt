package com.example.game.render

import com.example.game.core.IconStyle
import com.example.game.core.ItemDef
import com.example.game.render.AtlasPainter.lerpColor

/**
 * Painted 64x64 cel-shaded sprite painters for Tier 3B CDDA items:
 * Traps, Reinforced Barricade, Base Power Grid units, Autodoc Rig, Fuel Can,
 * Anesthetic Kit, Mutagen/Serum/Purifier vials, and CBM Canisters.
 * Matches CddaTier3Sprites ink outlines and ObsidianSlate material palette.
 */
internal object CddaTier3BSprites {
    private const val INK = 0xFF282F38.toInt()
    private const val STEEL_DARK = 0xFF2F3844.toInt()
    private const val STEEL_MID = 0xFF566373.toInt()
    private const val STEEL_HI = 0xFF99A9BC.toInt()
    private const val STEEL_SPEC = 0xFFD9E4F0.toInt()
    private const val BRASS = 0xFFD4A64A.toInt()
    private const val CYAN = 0xFF22D3EE.toInt()
    private const val EMERALD = 0xFF34D399.toInt()
    private const val AMBER = 0xFFF59E0B.toInt()
    private const val CRIMSON = 0xFFDC2626.toInt()

    fun paintIfTier3B(b: ItemIconSprites.SpriteBuf, def: ItemDef): Boolean {
        when (def.iconStyle) {
            IconStyle.TRAP_DEVICE -> paintTrapDevice(b, def)
            IconStyle.BARRICADE_BLOCK -> paintBarricadeBlock(b)
            IconStyle.SOLAR_PANEL_ICON -> paintSolarPanel(b)
            IconStyle.BATTERY_BANK_ICON -> paintBatteryBank(b)
            IconStyle.GENERATOR_ICON -> paintGenerator(b)
            IconStyle.WORKLIGHT_ICON -> paintWorklight(b)
            IconStyle.MINIFRIDGE_ICON -> paintMinifridge(b)
            IconStyle.CHARGER_ICON -> paintCharger(b)
            IconStyle.AUTODOC_ICON -> paintAutodoc(b)
            IconStyle.FUEL_CAN -> paintFuelCan(b)
            IconStyle.ANESTHETIC_KIT -> paintAnestheticKit(b)
            IconStyle.MUTAGEN_VIAL -> paintVial(b, 0xFFA855F7.toInt(), 0xFFD8B4FE.toInt(), skull = true)
            IconStyle.SERUM_VIAL -> paintVial(b, def.primaryColor, lerpColor(def.primaryColor, 0xFFFFFFFF.toInt(), 0.45f), skull = false)
            IconStyle.PURIFIER_VIAL -> paintVial(b, EMERALD, 0xFFA7F3D0.toInt(), skull = false)
            IconStyle.CBM_CANISTER -> paintCbmCanister(b, def)
            IconStyle.STONE_KNIFE -> paintStoneKnife(b)
            IconStyle.PRIMITIVE_PRYBAR -> paintPrimitivePrybar(b)
            IconStyle.STONE_HAMMER -> paintStoneHammer(b)
            else -> return false
        }
        return true
    }

    private fun paintTrapDevice(b: ItemIconSprites.SpriteBuf, def: ItemDef) {
        val metal = def.primaryColor
        val accent = def.secondaryColor
        // Heavy toothed steel jaw ring (reads cleanly for bear/nailboard/caltrops/tripwire)
        b.fillCircle(32f, 34f, 20f, INK)
        b.fillCircle(32f, 34f, 17f, STEEL_DARK)
        b.fillCircle(32f, 34f, 11f, INK)
        b.fillCircle(32f, 34f, 9f, 0xFF1A2029.toInt())
        // Pressure pan in center
        b.fillCircle(32f, 34f, 6f, accent)
        b.fillCircle(31f, 33f, 2.5f, STEEL_SPEC)
        // Steel teeth around ring
        for (i in 0 until 8) {
            val ang = i * (Math.PI / 4.0)
            val tx = (32f + kotlin.math.cos(ang) * 14f).toFloat()
            val ty = (34f + kotlin.math.sin(ang) * 14f).toFloat()
            b.fillCircle(tx, ty, 2.8f, metal)
            b.fillCircle(tx, ty, 1.3f, STEEL_SPEC)
        }
        // Anchor chain stub
        b.line(32f, 52f, 44f, 56f, 4f, INK)
        b.line(32f, 52f, 44f, 56f, 2f, STEEL_HI)
    }

    private fun paintBarricadeBlock(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF4F341D.toInt()
        val woodMid = 0xFF8C5B32.toInt()
        val woodHi = 0xFFBA8454.toInt()
        b.fillRoundRect(9f, 12f, 55f, 54f, 4f, INK)
        b.fillRoundRect(11f, 14f, 53f, 52f, 3f, woodDark)
        // Horizontal planks
        for (y in listOf(16, 28, 40)) {
            b.fillRect(12, y, 52, y + 9, woodMid)
            b.line(13f, (y + 1).toFloat(), 50f, (y + 1).toFloat(), 1.5f, woodHi)
        }
        // Diagonal steel X-brace
        b.line(14f, 16f, 50f, 50f, 5f, INK)
        b.line(50f, 16f, 14f, 50f, 5f, INK)
        b.line(14f, 16f, 50f, 50f, 2.5f, STEEL_HI)
        b.line(50f, 16f, 14f, 50f, 2.5f, STEEL_HI)
        // Rivets
        for (pt in listOf(16f to 18f, 48f to 18f, 16f to 48f, 48f to 48f, 32f to 33f)) {
            b.fillCircle(pt.first, pt.second, 2.2f, BRASS)
        }
    }

    private fun paintSolarPanel(b: ItemIconSprites.SpriteBuf) {
        val glassDark = 0xFF0C2A4A.toInt()
        val glassMid = 0xFF1D4E89.toInt()
        val glassHi = 0xFF38BDF8.toInt()
        // Tilted photovoltaic panel on steel mount
        b.fillRect(28, 44, 36, 56, INK)
        b.fillRect(30, 44, 34, 54, STEEL_MID)
        b.fillPoly(
            floatArrayOf(12f, 56f, 50f, 6f),
            floatArrayOf(16f, 16f, 46f, 46f),
            INK,
        )
        b.fillPoly(
            floatArrayOf(14f, 53f, 48f, 9f),
            floatArrayOf(18f, 18f, 44f, 44f),
            glassDark,
        )
        b.fillPoly(
            floatArrayOf(16f, 51f, 46f, 12f),
            floatArrayOf(20f, 20f, 42f, 42f),
            glassMid,
        )
        // Cell grid lines
        b.line(28f, 19f, 24f, 43f, 1.5f, STEEL_SPEC)
        b.line(40f, 19f, 36f, 43f, 1.5f, STEEL_SPEC)
        b.line(14f, 28f, 49f, 28f, 1.5f, STEEL_SPEC)
        b.line(12f, 36f, 47f, 36f, 1.5f, STEEL_SPEC)
        // Diagonal sky reflection sheen
        b.line(18f, 21f, 27f, 21f, 2.2f, glassHi)
        b.line(30f, 29f, 38f, 29f, 1.8f, glassHi)
    }

    private fun paintBatteryBank(b: ItemIconSprites.SpriteBuf) {
        b.fillRoundRect(12f, 14f, 52f, 54f, 5f, INK)
        b.fillRoundRect(14f, 16f, 50f, 52f, 4f, STEEL_DARK)
        b.fillRoundRect(16f, 18f, 48f, 50f, 3f, STEEL_MID)
        // Top terminals
        b.fillRect(19, 10, 27, 16, INK)
        b.fillRect(20, 11, 26, 15, CRIMSON)
        b.fillRect(37, 10, 45, 16, INK)
        b.fillRect(38, 11, 44, 15, CYAN)
        // Charge bars window
        b.fillRoundRect(20f, 24f, 44f, 44f, 3f, INK)
        b.fillRect(22, 38, 42, 42, EMERALD)
        b.fillRect(22, 32, 42, 36, EMERALD)
        b.fillRect(22, 26, 42, 30, CYAN)
        // Lightning bolt overlay
        b.line(34f, 25f, 28f, 34f, 2.2f, 0xFFFFFFFF.toInt())
        b.line(28f, 34f, 35f, 34f, 2.2f, 0xFFFFFFFF.toInt())
        b.line(35f, 34f, 30f, 43f, 2.2f, 0xFFFFFFFF.toInt())
    }

    private fun paintGenerator(b: ItemIconSprites.SpriteBuf) {
        val redDark = 0xFF7F1D1D.toInt()
        val redMid = 0xFFDC2626.toInt()
        val redHi = 0xFFF87171.toInt()
        // Protective tubular frame
        b.fillRoundRect(9f, 16f, 55f, 52f, 5f, INK)
        b.fillRoundRect(12f, 19f, 52f, 49f, 3f, STEEL_DARK)
        // Red fuel tank across top
        b.fillRoundRect(14f, 14f, 50f, 28f, 4f, INK)
        b.fillRoundRect(16f, 16f, 48f, 26f, 3f, redMid)
        b.line(18f, 18f, 45f, 18f, 2f, redHi)
        b.fillRect(29, 10, 35, 16, BRASS)
        // Engine grille + amber power dial
        b.fillRect(16, 31, 36, 46, redDark)
        for (y in 34..43 step 3) {
            b.line(18f, y.toFloat(), 34f, y.toFloat(), 1.4f, STEEL_HI)
        }
        b.fillCircle(43f, 38f, 6f, INK)
        b.fillCircle(43f, 38f, 4.5f, AMBER)
        b.fillCircle(43f, 38f, 2f, 0xFFFFFFFF.toInt())
    }

    private fun paintWorklight(b: ItemIconSprites.SpriteBuf) {
        // Tripod mast
        b.line(32f, 28f, 18f, 56f, 4.5f, INK)
        b.line(32f, 28f, 46f, 56f, 4.5f, INK)
        b.line(32f, 28f, 32f, 54f, 4.5f, INK)
        b.line(32f, 28f, 18f, 56f, 2f, AMBER)
        b.line(32f, 28f, 46f, 56f, 2f, AMBER)
        // Lamp housing
        b.fillRoundRect(14f, 12f, 50f, 30f, 4f, INK)
        b.fillRoundRect(16f, 14f, 48f, 28f, 3f, AMBER)
        b.fillRoundRect(19f, 17f, 45f, 25f, 2f, 0xFFFEF08A.toInt())
        b.fillRect(22, 19, 42, 23, 0xFFFFFFFF.toInt())
    }

    private fun paintMinifridge(b: ItemIconSprites.SpriteBuf) {
        val body = 0xFFD9E3EE.toInt()
        val bodyShade = 0xFF9FB0C4.toInt()
        b.fillRoundRect(14f, 10f, 50f, 56f, 5f, INK)
        b.fillRoundRect(16f, 12f, 48f, 54f, 4f, bodyShade)
        b.fillRoundRect(17f, 13f, 44f, 51f, 3f, body)
        // Freezer seam & chrome handle
        b.line(17f, 28f, 47f, 28f, 2.2f, STEEL_MID)
        b.fillRoundRect(40f, 18f, 44f, 25f, 1.5f, STEEL_DARK)
        b.fillRoundRect(40f, 33f, 44f, 46f, 1.5f, STEEL_DARK)
        // Snowflake / frost cooling badge
        b.fillCircle(28f, 40f, 6f, 0xFF0EA5E9.toInt())
        b.line(28f, 35f, 28f, 45f, 1.8f, 0xFFFFFFFF.toInt())
        b.line(23f, 40f, 33f, 40f, 1.8f, 0xFFFFFFFF.toInt())
    }

    private fun paintCharger(b: ItemIconSprites.SpriteBuf) {
        b.fillRoundRect(12f, 16f, 52f, 52f, 5f, INK)
        b.fillRoundRect(14f, 18f, 50f, 50f, 4f, STEEL_DARK)
        b.fillRoundRect(17f, 21f, 47f, 47f, 3f, 0xFF1E293B.toInt())
        // Glowing cyan inductive pad ring
        b.fillCircle(32f, 34f, 12f, CYAN)
        b.fillCircle(32f, 34f, 8.5f, 0xFF0F172A.toInt())
        // Lightning glyph
        b.line(34f, 26f, 28f, 35f, 2.4f, 0xFFFFFFFF.toInt())
        b.line(28f, 35f, 35f, 35f, 2.4f, 0xFFFFFFFF.toInt())
        b.line(35f, 35f, 30f, 43f, 2.4f, 0xFFFFFFFF.toInt())
        // Status LEDs
        b.fillCircle(21f, 45f, 2f, EMERALD)
        b.fillCircle(27f, 45f, 2f, CYAN)
    }

    private fun paintAutodoc(b: ItemIconSprites.SpriteBuf) {
        val frame = 0xFFE2E8F0.toInt()
        b.fillRoundRect(8f, 22f, 56f, 54f, 5f, INK)
        b.fillRoundRect(10f, 24f, 54f, 52f, 4f, STEEL_MID)
        b.fillRoundRect(13f, 30f, 51f, 47f, 3f, frame)
        // Medical cyan canopy arm overhead
        b.line(16f, 26f, 24f, 12f, 5f, INK)
        b.line(24f, 12f, 42f, 14f, 5f, INK)
        b.line(16f, 26f, 24f, 12f, 2.5f, frame)
        b.line(24f, 12f, 42f, 14f, 2.5f, frame)
        b.fillCircle(42f, 16f, 5.5f, INK)
        b.fillCircle(42f, 16f, 3.8f, CYAN)
        // Red medical cross on side panel
        b.fillRect(28, 34, 36, 44, EMERALD)
        b.fillRect(25, 37, 39, 41, EMERALD)
    }

    private fun paintFuelCan(b: ItemIconSprites.SpriteBuf) {
        val redDark = 0xFF7F1D1D.toInt()
        val redMid = 0xFFDC2626.toInt()
        val redHi = 0xFFFCA5A5.toInt()
        // Jerrycan body
        b.fillRoundRect(14f, 16f, 50f, 55f, 5f, INK)
        b.fillRoundRect(16f, 18f, 48f, 53f, 4f, redDark)
        b.fillRoundRect(18f, 20f, 45f, 50f, 3f, redMid)
        // Pour spout + handle notch
        b.fillRect(19, 10, 29, 18, INK)
        b.fillRect(21, 12, 27, 17, BRASS)
        b.fillRoundRect(34f, 12f, 48f, 20f, 3f, INK)
        b.fillRoundRect(36f, 14f, 46f, 18f, 2f, redMid)
        // Embossed X stamp
        b.line(22f, 28f, 42f, 46f, 2.5f, redDark)
        b.line(42f, 28f, 22f, 46f, 2.5f, redDark)
        b.line(20f, 22f, 30f, 22f, 2f, redHi)
    }

    private fun paintAnestheticKit(b: ItemIconSprites.SpriteBuf) {
        val tealDark = 0xFF115E59.toInt()
        val tealMid = 0xFF14B8A6.toInt()
        val white = 0xFFF1F5F9.toInt()
        b.fillRoundRect(10f, 20f, 54f, 52f, 5f, INK)
        b.fillRoundRect(12f, 22f, 52f, 50f, 4f, tealDark)
        b.fillRoundRect(14f, 24f, 50f, 48f, 3f, tealMid)
        // Carry handle
        b.fillRoundRect(24f, 12f, 40f, 22f, 3f, INK)
        b.fillRect(27, 15, 37, 20, 0)
        // Medical emblem + syringe silhouette
        b.fillRect(28, 28, 36, 44, white)
        b.fillRect(24, 32, 40, 40, white)
        b.fillRect(30, 30, 34, 42, tealDark)
        b.fillRect(26, 34, 38, 38, tealDark)
    }

    private fun paintVial(b: ItemIconSprites.SpriteBuf, liquid: Int, hi: Int, skull: Boolean) {
        val glass = 0xFFE2E8F0.toInt()
        // Stopper cap
        b.fillRoundRect(24f, 9f, 40f, 18f, 3f, INK)
        b.fillRoundRect(26f, 11f, 38f, 16f, 2f, STEEL_HI)
        // Tall glass ampoule body
        b.fillRoundRect(20f, 17f, 44f, 55f, 8f, INK)
        b.fillRoundRect(22f, 19f, 42f, 53f, 7f, glass)
        // Filled mutagen/serum liquid
        b.fillRoundRect(23f, 29f, 41f, 52f, 6f, liquid)
        b.line(25f, 31f, 39f, 31f, 2f, hi)
        // Specular streak
        b.line(25f, 23f, 25f, 48f, 2f, 0xFFFFFFFF.toInt())
        if (skull) {
            b.fillCircle(32f, 40f, 4.5f, 0xFF0F172A.toInt())
            b.fillCircle(30.5f, 39.5f, 1.1f, hi)
            b.fillCircle(33.5f, 39.5f, 1.1f, hi)
        }
    }

    private fun paintCbmCanister(b: ItemIconSprites.SpriteBuf, def: ItemDef) {
        val accent = def.secondaryColor
        // Armored cylindrical cybernetic implant canister
        b.fillRoundRect(16f, 11f, 48f, 54f, 7f, INK)
        b.fillRoundRect(18f, 13f, 46f, 52f, 6f, STEEL_DARK)
        b.fillRoundRect(20f, 15f, 44f, 50f, 5f, STEEL_MID)
        // Top & bottom brass lock collars
        b.fillRect(19, 17, 45, 22, STEEL_HI)
        b.fillRect(19, 44, 45, 49, STEEL_HI)
        // Glowing CBM viewing core window
        b.fillRoundRect(22f, 24f, 42f, 42f, 3f, INK)
        b.fillRoundRect(24f, 26f, 40f, 40f, 2f, accent)
        // Micro-circuit traces inside core
        b.line(26f, 33f, 38f, 33f, 1.8f, 0xFFFFFFFF.toInt())
        b.line(32f, 27f, 32f, 39f, 1.8f, 0xFFFFFFFF.toInt())
        b.fillCircle(32f, 33f, 3f, INK)
        b.fillCircle(32f, 33f, 1.6f, 0xFFFFFFFF.toInt())
    }

    private fun paintStoneKnife(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF5E4326.toInt()
        val woodMid = 0xFF8C6239.toInt()
        val cord = 0xFFC8A97E.toInt()
        // Diagonal lashed wooden handle
        b.line(15f, 49f, 31f, 33f, 10.5f, INK)
        b.line(16f, 48f, 30f, 34f, 6.5f, woodMid)
        b.line(15f, 49f, 29f, 35f, 2.0f, woodDark)
        // Chipped stone blade
        b.fillPoly(floatArrayOf(27f, 47f, 51f, 35f), floatArrayOf(30f, 12f, 18f, 37f), INK)
        b.fillPoly(floatArrayOf(29f, 46f, 48f, 35f), floatArrayOf(30f, 15f, 19f, 34f), STEEL_MID)
        b.line(31f, 29f, 46f, 17f, 2.0f, STEEL_HI)
        // Cordage wrap collar
        b.line(25f, 29f, 35f, 39f, 7.5f, INK)
        b.line(26f, 30f, 34f, 38f, 4.2f, cord)
        b.line(28f, 32f, 33f, 37f, 1.5f, woodDark)
    }

    private fun paintPrimitivePrybar(b: ItemIconSprites.SpriteBuf) {
        val woodMid = 0xFF8C6239.toInt()
        val woodHi = 0xFFB88A5B.toInt()
        val cord = 0xFFC8A97E.toInt()
        // Sturdy diagonal wood shaft
        b.line(13f, 51f, 45f, 19f, 10.0f, INK)
        b.line(14f, 50f, 44f, 20f, 6.2f, woodMid)
        b.line(15f, 48f, 42f, 21f, 1.8f, woodHi)
        // Hooked wedged stone claw tip
        b.fillPoly(floatArrayOf(40f, 53f, 54f, 43f), floatArrayOf(17f, 12f, 24f, 24f), INK)
        b.fillPoly(floatArrayOf(42f, 51f, 51f, 44f), floatArrayOf(18f, 14f, 22f, 22f), STEEL_HI)
        // Cordage lashing bands
        b.line(37f, 17f, 47f, 27f, 6.0f, INK)
        b.line(38f, 18f, 46f, 26f, 3.2f, cord)
    }

    private fun paintStoneHammer(b: ItemIconSprites.SpriteBuf) {
        val woodMid = 0xFF8C6239.toInt()
        val woodHi = 0xFFB88A5B.toInt()
        val cord = 0xFFC8A97E.toInt()
        // Diagonal wooden handle
        b.line(15f, 51f, 41f, 25f, 10.0f, INK)
        b.line(16f, 50f, 40f, 26f, 6.2f, woodMid)
        b.line(17f, 48f, 39f, 26f, 1.8f, woodHi)
        // Heavy rounded cobble hammer head
        b.fillPoly(floatArrayOf(26f, 39f, 54f, 41f), floatArrayOf(23f, 10f, 25f, 38f), INK)
        b.fillPoly(floatArrayOf(29f, 39f, 51f, 41f), floatArrayOf(23f, 13f, 25f, 35f), STEEL_MID)
        b.line(31f, 22f, 40f, 15f, 2.2f, STEEL_HI)
        // Crossed cordage lashings securing stone head
        b.line(32f, 18f, 46f, 32f, 5.2f, INK)
        b.line(33f, 19f, 45f, 31f, 2.8f, cord)
        b.line(44f, 19f, 33f, 31f, 2.8f, cord)
    }
}
