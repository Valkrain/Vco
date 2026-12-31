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
            IconStyle.WATER_JERRYCAN -> paintWaterJerrycan(b)
            IconStyle.RAIN_FUNNEL_ICON -> paintRainFunnel(b)
            IconStyle.SMOKING_RACK_ICON -> paintSmokingRack(b)
            IconStyle.SCREWDRIVER_TOOL -> paintScrewdriver(b)
            IconStyle.COOKING_POT -> paintCookingPot(b)
            IconStyle.METAL_CANTEEN -> paintMetalCanteen(b)
            IconStyle.EMPTY_BOTTLE_ICON -> paintEmptyBottle(b)
            IconStyle.RAW_HIDE -> paintRawHide(b)
            IconStyle.FAT_TALLOW -> paintFatTallow(b)
            IconStyle.ANIMAL_BONE -> paintAnimalBone(b)
            IconStyle.SINEW_FIBER -> paintSinew(b)
            IconStyle.LAMP_OIL -> paintLampOil(b)
            IconStyle.BUTCHER_RACK_ICON -> paintButcherRack(b)
            IconStyle.RAW_HEART -> paintOrganHeart(b)
            IconStyle.RAW_LIVER -> paintOrganLiver(b)
            IconStyle.RAW_KIDNEY -> paintOrganKidney(b)
            IconStyle.SIPHON_PUMP -> paintSiphonPump(b)
            IconStyle.FUEL_BARREL_ICON -> paintFuelBarrelIcon(b)
            IconStyle.BRASS_CASING -> paintBrassCasingIcon(b)
            IconStyle.BRASS_CATCHER_MOD -> paintBrassCatcherIcon(b)
            IconStyle.EARPLUGS -> paintEarplugsIcon(b)
            IconStyle.AMMO_AP -> paintAmmoVariantIcon(b, tipColor = 0xFF38BDF8.toInt(), tipHi = 0xFFBAE6FD.toInt(), hullBase = def.secondaryColor)
            IconStyle.AMMO_HP -> paintAmmoVariantIcon(b, tipColor = 0xFFFB7185.toInt(), tipHi = 0xFFFECDD3.toInt(), hullBase = def.secondaryColor)
            IconStyle.SHOTGUN_HULL -> paintShotgunHullIcon(b)
            IconStyle.CHARCOAL_TABS -> paintPillBottleIcon(b, bodyColor = 0xFF334155.toInt(), bandColor = 0xFF84CC16.toInt(), crossColor = 0xFFECFCCB.toInt())
            IconStyle.ANTIPARASITIC_MEDS -> paintPillBottleIcon(b, bodyColor = 0xFFE2E8F0.toInt(), bandColor = 0xFFA855F7.toInt(), crossColor = 0xFFFEF3C7.toInt())
            IconStyle.PISTOL_HOLSTER -> paintHolsterIcon(b)
            IconStyle.UTILITY_SHEATH -> paintSheathIcon(b)
            IconStyle.MOLOTOV_COCKTAIL -> paintMolotovIcon(b)
            IconStyle.SMOKE_GRENADE -> paintSmokeGrenadeIcon(b)
            IconStyle.WINDUP_NOISEMAKER -> paintNoisemakerIcon(b)
            IconStyle.C4_BREACHING_CHARGE -> paintC4ChargeIcon(b)
            IconStyle.SURVIVAL_LONGBOW -> paintSurvivalLongbowIcon(b)
            IconStyle.COMPOUND_CROSSBOW -> paintCompoundCrossbowIcon(b)
            IconStyle.WOOD_ARROW -> paintArrowBoltIcon(b, shaftColor = 0xFF9C6D46.toInt(), fletchColor = CRIMSON, tipColor = STEEL_HI)
            IconStyle.STEEL_BOLT -> paintArrowBoltIcon(b, shaftColor = STEEL_MID, fletchColor = CYAN, tipColor = STEEL_SPEC)
            IconStyle.GEIGER_COUNTER -> paintGeigerCounterIcon(b)
            IconStyle.PRUSSIAN_BLUE -> paintPrussianBlueIcon(b)
            IconStyle.POTASSIUM_IODIDE -> paintPotassiumIodideIcon(b)
            IconStyle.BOOK_MA_BRAWLING -> paintMartialArtsManualIcon(b, 0xFF991B1B.toInt(), 0xFFDC2626.toInt(), 0xFFFCA5A5.toInt(), emblem = 0)
            IconStyle.BOOK_MA_BOXING -> paintMartialArtsManualIcon(b, 0xFF1E3A8A.toInt(), 0xFF2563EB.toInt(), 0xFF93C5FD.toInt(), emblem = 1)
            IconStyle.BOOK_MA_KRAV_MAGA -> paintMartialArtsManualIcon(b, 0xFF365314.toInt(), 0xFF65A30D.toInt(), 0xFFD9F99D.toInt(), emblem = 2)
            IconStyle.BOOK_MA_ESKRIMA -> paintMartialArtsManualIcon(b, 0xFF92400E.toInt(), 0xFFD97706.toInt(), 0xFFFDE68A.toInt(), emblem = 3)
            IconStyle.BOOK_MA_SWORDSMANSHIP -> paintMartialArtsManualIcon(b, 0xFF581C87.toInt(), 0xFF9333EA.toInt(), 0xFFE9D5FF.toInt(), emblem = 4)
            IconStyle.WASHBOARD -> paintWashboardIcon(b)
            IconStyle.SOAP_BAR -> paintSoapBarIcon(b)
            IconStyle.LIQUID_DETERGENT -> paintLiquidDetergentIcon(b)
            IconStyle.BREWED_COFFEE -> paintBrewedCoffeeIcon(b)
            IconStyle.ENERGY_DRINK -> paintEnergyDrinkIcon(b)
            IconStyle.COMBAT_STIM_INJECTOR -> paintCombatStimIcon(b)
            IconStyle.RUBBER_BOOTS -> paintRubberBootsIcon(b)
            IconStyle.INSULATED_GLOVES -> paintInsulatedGlovesIcon(b)
            IconStyle.HAZMAT_SUIT -> paintHazmatSuitIcon(b)
            IconStyle.BROADHEAD_ARROW -> paintArrowBoltIcon(b, shaftColor = 0xFF7C4A26.toInt(), fletchColor = 0xFFDC2626.toInt(), tipColor = 0xFFEF4444.toInt())
            IconStyle.FIRE_ARROW -> paintFireArrowIcon(b)
            IconStyle.BROADHEAD_ARROWHEAD -> paintBroadheadTipIcon(b)
            IconStyle.THROWING_KNIFE -> paintThrowingKnifeIcon(b)
            IconStyle.STEEL_JAVELIN -> paintSteelJavelinIcon(b)
            IconStyle.CHARCOAL_FUEL -> paintCharcoalFuelIcon(b)
            IconStyle.STEEL_ARMOR_PLATE -> paintSteelArmorPlateIcon(b)
            IconStyle.CHARCOAL_KILN_KIT -> paintKilnKitIcon(b)
            IconStyle.MAKESHIFT_FORGE_KIT -> paintForgeKitIcon(b)
            IconStyle.IRON_ANVIL_KIT -> paintAnvilKitIcon(b)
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

    private fun paintWaterJerrycan(b: ItemIconSprites.SpriteBuf) {
        val blueDark = 0xFF075985.toInt()
        val blueMid = 0xFF0EA5E9.toInt()
        val blueHi = 0xFF7DD3FC.toInt()
        b.fillRoundRect(13f, 16f, 51f, 54f, 5f, INK)
        b.fillRoundRect(15f, 18f, 49f, 52f, 4f, blueDark)
        b.fillRoundRect(17f, 20f, 46f, 50f, 3f, blueMid)
        // Carry handle recess & spout cap
        b.fillRoundRect(20f, 11f, 40f, 19f, 3f, INK)
        b.fillRoundRect(22f, 13f, 38f, 17f, 2f, blueDark)
        b.fillRect(42, 10, 50, 17, INK)
        b.fillRect(43, 11, 49, 16, STEEL_HI)
        // Molded X-ribs & water droplet badge
        b.line(22f, 28f, 42f, 46f, 2.2f, blueDark)
        b.line(42f, 28f, 22f, 46f, 2.2f, blueDark)
        b.line(19f, 22f, 34f, 22f, 2.0f, blueHi)
        b.fillCircle(32f, 39f, 5.5f, 0xFFE0F2FE.toInt())
    }

    private fun paintRainFunnel(b: ItemIconSprites.SpriteBuf) {
        val rimHi = 0xFFBAE6FD.toInt()
        val water = 0xFF0EA5E9.toInt()
        // Funnel basin polygon
        b.fillPoly(floatArrayOf(9f, 55f, 39f, 25f), floatArrayOf(14f, 14f, 40f, 40f), INK)
        b.fillPoly(floatArrayOf(12f, 52f, 37f, 27f), floatArrayOf(16f, 16f, 38f, 38f), STEEL_MID)
        b.fillPoly(floatArrayOf(15f, 49f, 35f, 29f), floatArrayOf(17f, 17f, 26f, 26f), water)
        b.line(13f, 16f, 50f, 16f, 2.2f, rimHi)
        // Collection drum & drop
        b.fillRoundRect(23f, 38f, 41f, 54f, 3f, INK)
        b.fillRoundRect(25f, 40f, 39f, 52f, 2f, STEEL_DARK)
        b.fillRect(26, 44, 38, 51, water)
        b.fillCircle(32f, 31f, 3.0f, 0xFFE0F2FE.toInt())
    }

    private fun paintSmokingRack(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF4F341D.toInt()
        val woodMid = 0xFF8C5B32.toInt()
        val woodHi = 0xFFBA8454.toInt()
        val meat = 0xFFB45309.toInt()
        // Wooden A-frame uprights & crossbars
        b.line(14f, 54f, 20f, 14f, 5.5f, INK)
        b.line(50f, 54f, 44f, 14f, 5.5f, INK)
        b.line(14f, 54f, 20f, 14f, 3.0f, woodMid)
        b.line(50f, 54f, 44f, 14f, 3.0f, woodMid)
        b.line(12f, 20f, 52f, 20f, 5.5f, INK)
        b.line(13f, 20f, 51f, 20f, 2.8f, woodHi)
        b.line(14f, 36f, 50f, 36f, 4.0f, woodDark)
        // Hanging smoked strips & gentle smoke wisps
        for (x in listOf(23, 32, 41)) {
            b.fillRoundRect((x - 3).toFloat(), 22f, (x + 3).toFloat(), 39f, 2f, INK)
            b.fillRoundRect((x - 2).toFloat(), 23f, (x + 2).toFloat(), 38f, 1.5f, meat)
        }
        b.line(25f, 12f, 27f, 6f, 2.0f, STEEL_SPEC)
        b.line(38f, 13f, 40f, 7f, 2.0f, STEEL_SPEC)
    }

    private fun paintScrewdriver(b: ItemIconSprites.SpriteBuf) {
        val gripDark = 0xFFB45309.toInt()
        val gripMid = 0xFFF59E0B.toInt()
        val gripHi = 0xFFFDE68A.toInt()
        // Steel shaft & flat tip
        b.line(30f, 34f, 52f, 12f, 5.5f, INK)
        b.line(30f, 34f, 52f, 12f, 3.0f, STEEL_HI)
        b.line(48f, 16f, 54f, 10f, 3.8f, STEEL_SPEC)
        // Ribbed amber cellulose-acetate handle
        b.line(13f, 51f, 31f, 33f, 12.2f, INK)
        b.line(14f, 50f, 30f, 34f, 8.6f, gripDark)
        b.line(15f, 49f, 29f, 35f, 5.2f, gripMid)
        b.line(17f, 46f, 27f, 36f, 1.8f, gripHi)
        b.fillCircle(31f, 33f, 4.2f, INK)
        b.fillCircle(31f, 33f, 2.6f, STEEL_MID)
    }

    private fun paintCookingPot(b: ItemIconSprites.SpriteBuf) {
        // Long handle protruding left
        b.line(6f, 29f, 20f, 29f, 6.2f, INK)
        b.line(7f, 29f, 19f, 29f, 3.2f, STEEL_DARK)
        // Right loop ear
        b.fillCircle(50f, 31f, 6.2f, INK)
        b.fillCircle(50f, 31f, 3.4f, 0)
        // Brushed steel pot body
        b.fillRoundRect(15f, 22f, 49f, 52f, 6f, INK)
        b.fillRoundRect(17f, 24f, 47f, 50f, 5f, STEEL_MID)
        b.fillRoundRect(19f, 25f, 34f, 48f, 3f, STEEL_HI)
        b.line(21f, 27f, 21f, 46f, 2.0f, STEEL_SPEC)
        // Rim & lid knob
        b.fillRoundRect(14f, 19f, 50f, 26f, 3f, INK)
        b.fillRoundRect(16f, 20.5f, 48f, 24.5f, 2f, STEEL_HI)
        b.fillRoundRect(27f, 13f, 37f, 20f, 2f, INK)
        b.fillRoundRect(29f, 15f, 35f, 18f, 1f, BRASS)
    }

    private fun paintMetalCanteen(b: ItemIconSprites.SpriteBuf) {
        val oliveDark = 0xFF394226.toInt()
        val oliveMid = 0xFF5E6D3E.toInt()
        // Threaded brass neck & chain cap
        b.fillRoundRect(27f, 10f, 37f, 18f, 2f, INK)
        b.fillRoundRect(29f, 12f, 35f, 17f, 1.5f, BRASS)
        b.line(37f, 14f, 44f, 21f, 2.2f, STEEL_HI)
        // Kidney-shaped olive/steel military canteen
        b.fillRoundRect(15f, 17f, 49f, 53f, 12f, INK)
        b.fillRoundRect(17f, 19f, 47f, 51f, 11f, oliveDark)
        b.fillRoundRect(19f, 21f, 45f, 49f, 10f, oliveMid)
        // Steel cup bottom half
        b.fillRoundRect(17f, 36f, 47f, 51f, 9f, STEEL_MID)
        b.line(20f, 37f, 44f, 37f, 2.0f, STEEL_SPEC)
        b.line(22f, 24f, 22f, 34f, 1.6f, 0xFF9FB574.toInt())
    }

    private fun paintEmptyBottle(b: ItemIconSprites.SpriteBuf) {
        val glassDark = 0xFF3E6475.toInt()
        val glassMid = 0xFF8FB8C9.toInt()
        val glassHi = 0xFFE0F2FE.toInt()
        // Bottle neck & screw ring
        b.fillRoundRect(26f, 9f, 38f, 21f, 2.5f, INK)
        b.fillRoundRect(28f, 11f, 36f, 20f, 2f, glassMid)
        b.fillRoundRect(25f, 13f, 39f, 16f, 1f, STEEL_HI)
        // Hollow translucent bottle body
        b.fillRoundRect(18f, 20f, 46f, 54f, 7f, INK)
        b.fillRoundRect(20f, 22f, 44f, 52f, 6f, glassDark)
        b.fillRoundRect(22f, 24f, 42f, 50f, 5f, glassMid)
        b.fillRoundRect(24f, 27f, 40f, 48f, 4f, 0xFF283C47.toInt())
        b.line(24f, 26f, 24f, 47f, 2.2f, glassHi)
        b.line(39f, 26f, 39f, 45f, 1.2f, glassHi)
    }

    private fun paintRawHide(b: ItemIconSprites.SpriteBuf) {
        val hideDark = 0xFF5C3A21.toInt()
        val hideMid = 0xFF9C6644.toInt()
        val hideHi = 0xFFC8916A.toInt()
        // Irregular splayed animal pelt silhouette
        b.fillPoly(
            floatArrayOf(14f, 26f, 38f, 50f, 46f, 52f, 38f, 26f, 12f, 18f),
            floatArrayOf(16f, 12f, 12f, 16f, 32f, 48f, 53f, 53f, 48f, 32f),
            INK,
        )
        b.fillPoly(
            floatArrayOf(16f, 26f, 38f, 48f, 44f, 49f, 37f, 27f, 15f, 20f),
            floatArrayOf(18f, 14f, 14f, 18f, 32f, 46f, 50f, 50f, 46f, 32f),
            hideDark,
        )
        b.fillPoly(
            floatArrayOf(19f, 27f, 37f, 45f, 42f, 46f, 36f, 28f, 18f, 22f),
            floatArrayOf(20f, 17f, 17f, 20f, 32f, 44f, 47f, 47f, 44f, 32f),
            hideMid,
        )
        b.line(25f, 22f, 39f, 22f, 2.0f, hideHi)
        b.line(26f, 28f, 36f, 41f, 1.5f, hideDark)
    }

    private fun paintFatTallow(b: ItemIconSprites.SpriteBuf) {
        val fatDark = 0xFFD97706.toInt()
        val fatMid = 0xFFFDE68A.toInt()
        val fatHi = 0xFFFFFBEB.toInt()
        // Irregular stacked rendered tallow / fat chunks
        b.fillCircle(26f, 36f, 13f, INK)
        b.fillCircle(39f, 34f, 12f, INK)
        b.fillCircle(33f, 25f, 11f, INK)
        b.fillCircle(26f, 36f, 10.5f, fatDark)
        b.fillCircle(39f, 34f, 9.5f, fatDark)
        b.fillCircle(33f, 25f, 8.8f, fatMid)
        b.fillCircle(26f, 35f, 8.2f, fatMid)
        b.fillCircle(38f, 33f, 7.2f, fatMid)
        b.fillCircle(31f, 22f, 3.6f, fatHi)
        b.fillCircle(23f, 32f, 3.0f, fatHi)
    }

    private fun paintAnimalBone(b: ItemIconSprites.SpriteBuf) {
        val boneDark = 0xFF94A3B8.toInt()
        val boneMid = 0xFFF1F5F9.toInt()
        val boneHi = 0xFFFFFFFF.toInt()
        // Classic diagonal femur bone with double condyle ends
        b.fillCircle(15f, 45f, 6.2f, INK)
        b.fillCircle(19f, 49f, 6.2f, INK)
        b.fillCircle(45f, 15f, 6.2f, INK)
        b.fillCircle(49f, 19f, 6.2f, INK)
        b.line(17f, 47f, 47f, 17f, 10.4f, INK)
        b.fillCircle(15f, 45f, 4.4f, boneDark)
        b.fillCircle(19f, 49f, 4.4f, boneDark)
        b.fillCircle(45f, 15f, 4.4f, boneMid)
        b.fillCircle(49f, 19f, 4.4f, boneMid)
        b.line(17f, 47f, 47f, 17f, 6.4f, boneMid)
        b.line(21f, 42f, 43f, 20f, 2.2f, boneHi)
    }

    private fun paintSinew(b: ItemIconSprites.SpriteBuf) {
        val sinDark = 0xFF8C6B42.toInt()
        val sinMid = 0xFFE2C49A.toInt()
        val sinHi = 0xFFF7E7CE.toInt()
        // Twisted pale fibrous tendon bundle
        b.line(13f, 45f, 51f, 19f, 9.5f, INK)
        b.line(14f, 48f, 50f, 24f, 8.2f, INK)
        b.line(13f, 45f, 51f, 19f, 6.0f, sinDark)
        b.line(14f, 48f, 50f, 24f, 5.0f, sinMid)
        b.line(17f, 42f, 46f, 22f, 2.2f, sinHi)
        b.fillRoundRect(27f, 25f, 37f, 41f, 2f, INK)
        b.fillRoundRect(29f, 27f, 35f, 39f, 1.5f, sinDark)
    }

    private fun paintLampOil(b: ItemIconSprites.SpriteBuf) {
        val oilDark = 0xFFB45309.toInt()
        val oilMid = 0xFFF59E0B.toInt()
        val oilHi = 0xFFFEF08A.toInt()
        // Stoppered glass bottle filled with golden lamp oil
        b.fillRoundRect(26f, 9f, 38f, 18f, 2f, INK)
        b.fillRoundRect(28f, 11f, 36f, 17f, 1.5f, 0xFF9C6644.toInt())
        b.fillRoundRect(18f, 17f, 46f, 54f, 6f, INK)
        b.fillRoundRect(20f, 19f, 44f, 52f, 5f, 0xFFCBD5E1.toInt())
        b.fillRoundRect(22f, 26f, 42f, 50f, 4f, oilDark)
        b.fillRoundRect(23f, 27f, 39f, 47f, 3f, oilMid)
        b.line(25f, 29f, 38f, 29f, 1.8f, oilHi)
        b.fillCircle(32f, 38f, 3.2f, oilHi)
    }

    private fun paintButcherRack(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF4A2511.toInt()
        val woodMid = 0xFF8C4A32.toInt()
        val meat = 0xFFB91C1C.toInt()
        // Heavy timber A-frame & steel gambrel crossbar
        b.line(13f, 54f, 19f, 13f, 6.2f, INK)
        b.line(51f, 54f, 45f, 13f, 6.2f, INK)
        b.line(13f, 54f, 19f, 13f, 3.4f, woodMid)
        b.line(51f, 54f, 45f, 13f, 3.4f, woodMid)
        b.line(10f, 18f, 54f, 18f, 6.2f, INK)
        b.line(11f, 18f, 53f, 18f, 3.2f, STEEL_HI)
        // Gambrel hooks & hanging cut
        for (hx in listOf(24f, 40f)) {
            b.line(hx, 19f, hx, 28f, 3.4f, INK)
            b.line(hx, 19f, hx, 28f, 1.6f, STEEL_SPEC)
        }
        b.fillRoundRect(20f, 26f, 30f, 45f, 3f, INK)
        b.fillRoundRect(22f, 28f, 28f, 43f, 2f, meat)
        b.fillRoundRect(35f, 27f, 45f, 43f, 3f, INK)
        b.fillRoundRect(37f, 29f, 43f, 41f, 2f, woodDark)
        b.fillCircle(40f, 34f, 2.5f, 0xFFFDE68A.toInt())
    }

    private fun paintOrganHeart(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF6B141A.toInt()
        val mid = 0xFFB9313B.toInt()
        val hi = 0xFFE06C75.toInt()
        b.fillCircle(24f, 26f, 13f, INK)
        b.fillCircle(40f, 26f, 13f, INK)
        b.line(18f, 32f, 32f, 52f, 16f, INK)
        b.line(46f, 32f, 32f, 52f, 16f, INK)
        b.fillCircle(24f, 26f, 10.5f, dark)
        b.fillCircle(40f, 26f, 10.5f, dark)
        b.line(20f, 32f, 32f, 48f, 12f, mid)
        b.line(44f, 32f, 32f, 48f, 12f, dark)
        b.fillCircle(24f, 25f, 8.5f, mid)
        b.fillCircle(39f, 26f, 8.2f, mid)
        // Aorta stubs + wet specular highlight
        b.fillRoundRect(26f, 10f, 33f, 20f, 2f, INK)
        b.fillRoundRect(28f, 12f, 31f, 19f, 1.5f, hi)
        b.fillCircle(22f, 22f, 3.0f, hi)
    }

    private fun paintOrganLiver(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF4F1718.toInt()
        val mid = 0xFF8E2B2A.toInt()
        val hi = 0xFFC25852.toInt()
        // Asymmetric two-lobed deep oxblood liver silhouette
        b.fillRoundRect(11f, 18f, 53f, 45f, 11f, INK)
        b.fillCircle(23f, 34f, 15f, INK)
        b.fillRoundRect(13.5f, 20.5f, 50.5f, 42.5f, 9f, dark)
        b.fillCircle(23f, 34f, 12.5f, dark)
        b.fillRoundRect(15f, 22f, 47f, 39f, 8f, mid)
        b.fillCircle(24f, 32f, 10f, mid)
        b.line(33f, 21f, 31f, 41f, 2.2f, dark)
        b.line(19f, 25f, 39f, 24f, 2.4f, hi)
    }

    private fun paintOrganKidney(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF5D1B1A.toInt()
        val mid = 0xFFA23834.toInt()
        val hi = 0xFFD9726A.toInt()
        // Bean-shaped pair silhouette
        b.fillCircle(25f, 24f, 12f, INK)
        b.fillCircle(39f, 40f, 12f, INK)
        b.line(25f, 24f, 39f, 40f, 20f, INK)
        b.fillCircle(25f, 24f, 9.5f, dark)
        b.fillCircle(39f, 40f, 9.5f, dark)
        b.line(25f, 24f, 39f, 40f, 15f, mid)
        b.fillCircle(24f, 23f, 7.8f, mid)
        b.fillCircle(38f, 39f, 7.5f, mid)
        b.fillCircle(39f, 26f, 5.5f, INK)
        b.fillCircle(21f, 21f, 2.6f, hi)
    }

    private fun paintSiphonPump(b: ItemIconSprites.SpriteBuf) {
        val hose = 0xFF334155.toInt()
        val brassHi = 0xFFF2D680.toInt()
        // Curved transfer hose with amber squeeze bulb & brass nozzle tips
        b.line(13f, 50f, 24f, 24f, 7f, INK)
        b.line(24f, 24f, 44f, 24f, 7f, INK)
        b.line(44f, 24f, 51f, 48f, 7f, INK)
        b.line(13f, 50f, 24f, 24f, 3.6f, hose)
        b.line(24f, 24f, 44f, 24f, 3.6f, hose)
        b.line(44f, 24f, 51f, 48f, 3.6f, hose)
        // Squeeze bulb at apex
        b.fillRoundRect(25f, 15f, 43f, 31f, 7f, INK)
        b.fillRoundRect(27f, 17f, 41f, 29f, 6f, CRIMSON)
        b.line(29f, 20f, 38f, 20f, 2f, 0xFFFCA5A5.toInt())
        // Brass tips
        b.fillRoundRect(9f, 46f, 18f, 55f, 2f, INK)
        b.fillRoundRect(11f, 48f, 16f, 53f, 1.5f, BRASS)
        b.fillRoundRect(46f, 44f, 55f, 53f, 2f, INK)
        b.fillRoundRect(48f, 46f, 53f, 51f, 1.5f, brassHi)
    }

    private fun paintFuelBarrelIcon(b: ItemIconSprites.SpriteBuf) {
        val redDark = 0xFF7F1D1D.toInt()
        val redMid = 0xFFB91C1C.toInt()
        b.fillRoundRect(15f, 10f, 49f, 54f, 5f, INK)
        b.fillRoundRect(17.5f, 12.5f, 46.5f, 51.5f, 4f, redDark)
        b.fillRoundRect(19f, 14f, 43f, 50f, 3f, redMid)
        // Rib hoops + hazard amber band
        b.fillRoundRect(16f, 20f, 48f, 24f, 1f, INK)
        b.fillRoundRect(16f, 40f, 48f, 44f, 1f, INK)
        b.fillRoundRect(18f, 27f, 46f, 37f, 1f, AMBER)
        b.fillRoundRect(23f, 11f, 31f, 15f, 1.5f, BRASS)
        b.line(21f, 15f, 21f, 48f, 2f, 0xFFEF4444.toInt())
    }

    private fun paintBrassCasingIcon(b: ItemIconSprites.SpriteBuf) {
        val brassDark = 0xFF8C6720.toInt()
        val brassMid = 0xFFC89E44.toInt()
        val brassHi = 0xFFF2D680.toInt()
        // Trio of tilted gleaming spent brass shell casings
        b.line(16f, 46f, 29f, 16f, 11f, INK)
        b.line(16f, 46f, 29f, 16f, 7f, brassDark)
        b.line(17f, 45f, 28f, 17f, 5f, brassMid)
        b.line(18f, 41f, 26f, 20f, 1.8f, brassHi)
        b.line(35f, 48f, 48f, 22f, 10f, INK)
        b.line(35f, 48f, 48f, 22f, 6.5f, brassMid)
        b.line(36f, 44f, 46f, 24f, 1.6f, brassHi)
    }

    private fun paintBrassCatcherIcon(b: ItemIconSprites.SpriteBuf) {
        val oliveDark = 0xFF2E3A2F.toInt()
        val oliveMid = 0xFF4E5D4E.toInt()
        val meshHi = 0xFF7B8E7A.toInt()
        // Clamp bracket + zippered mesh brass-catcher pouch with peeking gold shell
        b.fillRoundRect(16f, 12f, 48f, 21f, 2f, INK)
        b.fillRoundRect(18f, 14f, 46f, 19f, 1.5f, STEEL_MID)
        b.fillRoundRect(14f, 20f, 50f, 52f, 8f, INK)
        b.fillRoundRect(16.5f, 22.5f, 47.5f, 49.5f, 7f, oliveDark)
        b.fillRoundRect(19f, 25f, 45f, 46f, 6f, oliveMid)
        for (y in listOf(30f, 36f, 42f)) b.line(21f, y, 43f, y, 1.2f, meshHi)
        for (x in listOf(26f, 32f, 38f)) b.line(x, 26f, x, 45f, 1.2f, meshHi)
        b.fillCircle(32f, 34f, 4.2f, INK)
        b.fillCircle(32f, 34f, 2.8f, 0xFFF2D680.toInt())
    }

    private fun paintEarplugsIcon(b: ItemIconSprites.SpriteBuf) {
        val plugHi = 0xFF67E8F9.toInt()
        // Curved neck cord
        b.line(18f, 30f, 22f, 46f, 4f, INK)
        b.line(22f, 46f, 32f, 52f, 4f, INK)
        b.line(32f, 52f, 42f, 46f, 4f, INK)
        b.line(42f, 46f, 46f, 30f, 4f, INK)
        b.line(18f, 30f, 22f, 46f, 2f, STEEL_HI)
        b.line(22f, 46f, 32f, 52f, 2f, STEEL_HI)
        b.line(32f, 52f, 42f, 46f, 2f, STEEL_HI)
        b.line(42f, 46f, 46f, 30f, 2f, STEEL_HI)
        // Left & right foam tips
        for (cx in listOf(18f, 46f)) {
            b.fillRoundRect(cx - 7f, 14f, cx + 7f, 34f, 5f, INK)
            b.fillRoundRect(cx - 5f, 16f, cx + 5f, 32f, 4f, CYAN)
            b.line(cx - 2.5f, 19f, cx - 2.5f, 29f, 1.8f, plugHi)
        }
    }

    private fun paintAmmoVariantIcon(
        b: ItemIconSprites.SpriteBuf,
        tipColor: Int,
        tipHi: Int,
        hullBase: Int,
    ) {
        val hullDark = lerpColor(hullBase, INK, 0.35f)
        val tipDark = lerpColor(tipColor, INK, 0.30f)
        for ((ox, oy) in listOf(0f to 0f, 14f to 4f)) {
            val x = 18f + ox
            val y = 14f + oy
            // Casing body
            b.fillRoundRect(x - 6f, y + 14f, x + 6f, y + 40f, 2f, INK)
            b.fillRoundRect(x - 4.2f, y + 16f, x + 4.2f, y + 38f, 1.5f, hullDark)
            b.fillRoundRect(x - 3f, y + 16f, x + 2.5f, y + 37f, 1.2f, hullBase)
            // Rim
            b.fillRoundRect(x - 6.5f, y + 36f, x + 6.5f, y + 41f, 1f, INK)
            b.fillRoundRect(x - 5f, y + 37.5f, x + 5f, y + 39.5f, 0.8f, BRASS)
            // Color-coded ballistic tip
            b.fillRoundRect(x - 5.5f, y + 4f, x + 5.5f, y + 18f, 4.5f, INK)
            b.fillRoundRect(x - 3.8f, y + 6f, x + 3.8f, y + 16f, 3.5f, tipDark)
            b.fillRoundRect(x - 3f, y + 6.5f, x + 2.5f, y + 15.5f, 3f, tipColor)
            b.line(x - 1.5f, y + 8f, x - 1.5f, y + 13.5f, 1.5f, tipHi)
        }
    }

    private fun paintShotgunHullIcon(b: ItemIconSprites.SpriteBuf) {
        val redDark = 0xFF7F1D1D.toInt()
        val redHi = 0xFFF87171.toInt()
        val brassHi = 0xFFF2D680.toInt()
        // Pair of spent ribbed crimson plastic shotgun hulls with brass bases
        for ((x, y) in listOf(22f to 16f, 39f to 21f)) {
            b.fillRoundRect(x - 7f, y, x + 7f, y + 33f, 2f, INK)
            b.fillRoundRect(x - 5f, y + 2f, x + 5f, y + 23f, 1.5f, redDark)
            b.fillRoundRect(x - 4f, y + 2f, x + 3.5f, y + 22f, 1.2f, CRIMSON)
            b.line(x - 2.2f, y + 4f, x - 2.2f, y + 20f, 1.4f, redHi)
            // Brass rim/head
            b.fillRoundRect(x - 6f, y + 22f, x + 6f, y + 31.5f, 1f, INK)
            b.fillRoundRect(x - 4.5f, y + 23.5f, x + 4.5f, y + 30f, 0.8f, BRASS)
            b.line(x - 2.5f, y + 24.5f, x + 2f, y + 24.5f, 1.3f, brassHi)
            // Hollow crimped top
            b.fillRoundRect(x - 4f, y + 1f, x + 4f, y + 4.5f, 1f, INK)
        }
    }

    private fun paintPillBottleIcon(
        b: ItemIconSprites.SpriteBuf,
        bodyColor: Int,
        bandColor: Int,
        crossColor: Int,
    ) {
        val bodyDark = lerpColor(bodyColor, INK, 0.25f)
        // Bottle silhouette & cap
        b.fillRoundRect(18f, 11f, 46f, 20f, 2.5f, INK)
        b.fillRoundRect(20f, 13f, 44f, 18f, 2f, STEEL_HI)
        b.fillRoundRect(15f, 19f, 49f, 54f, 6f, INK)
        b.fillRoundRect(17.5f, 21.5f, 46.5f, 51.5f, 5f, bodyDark)
        b.fillRoundRect(19f, 23f, 43f, 49f, 4f, bodyColor)
        // Distinct color band + medical cross
        b.fillRoundRect(18f, 30f, 46f, 44f, 1.5f, INK)
        b.fillRoundRect(19.5f, 31.5f, 44.5f, 42.5f, 1f, bandColor)
        b.fillRoundRect(30f, 33f, 34f, 41f, 0.8f, crossColor)
        b.fillRoundRect(27f, 35.5f, 37f, 38.5f, 0.8f, crossColor)
        b.line(21f, 25f, 21f, 47f, 1.8f, STEEL_SPEC)
    }

    private fun paintHolsterIcon(b: ItemIconSprites.SpriteBuf) {
        val leatherDark = 0xFF3E2716.toInt()
        val leatherMid = 0xFF6B4423.toInt()
        val leatherHi = 0xFF9C6639.toInt()
        // Belt strap across top
        b.fillRoundRect(12f, 12f, 52f, 22f, 3f, INK)
        b.fillRoundRect(14f, 14f, 50f, 20f, 2f, leatherDark)
        b.fillRoundRect(26f, 13f, 38f, 21f, 2f, BRASS)
        // Angled leather pistol pouch
        b.fillRoundRect(18f, 20f, 44f, 53f, 7f, INK)
        b.fillRoundRect(20.5f, 22.5f, 41.5f, 50.5f, 5.5f, leatherDark)
        b.fillRoundRect(22f, 24f, 39f, 47f, 4.5f, leatherMid)
        // Retention snap strap & stitching highlight
        b.line(24f, 27f, 38f, 27f, 3.5f, INK)
        b.line(24f, 27f, 38f, 27f, 2f, leatherHi)
        b.fillCircle(31f, 27f, 2.5f, BRASS)
        b.line(23f, 31f, 23f, 45f, 1.6f, leatherHi)
    }

    private fun paintSheathIcon(b: ItemIconSprites.SpriteBuf) {
        val oliveDark = 0xFF283226.toInt()
        val oliveMid = 0xFF4F5D4B.toInt()
        val oliveHi = 0xFF7B8C76.toInt()
        // Diagonal tactical blade sheath with riveted welt
        b.line(18f, 49f, 47f, 16f, 15f, INK)
        b.line(18f, 49f, 47f, 16f, 11f, oliveDark)
        b.line(19f, 48f, 45f, 17f, 7.5f, oliveMid)
        b.line(21f, 45f, 42f, 20f, 2.2f, oliveHi)
        // Belt loop & brass rivets
        b.fillRoundRect(36f, 11f, 53f, 22f, 3f, INK)
        b.fillRoundRect(38f, 13f, 51f, 20f, 2f, oliveMid)
        b.fillCircle(24f, 46f, 2.2f, BRASS)
        b.fillCircle(33f, 35f, 2.2f, BRASS)
        b.fillCircle(42f, 24f, 2.2f, BRASS)
    }

    private fun paintMolotovIcon(b: ItemIconSprites.SpriteBuf) {
        val glassDark = 0xFF2E5939.toInt()
        val glassMid = 0xFF5D9468.toInt()
        val flameOrange = 0xFFF97316.toInt()
        val flameYellow = 0xFFFDE047.toInt()
        // Glass bottle body
        b.fillRoundRect(20f, 25f, 44f, 56f, 6f, INK)
        b.fillRoundRect(22f, 27f, 42f, 54f, 4.5f, glassDark)
        b.fillRoundRect(23.5f, 36f, 40.5f, 52.5f, 3.5f, 0xFFD97706.toInt())
        b.fillRoundRect(23.5f, 28.5f, 40.5f, 36f, 2f, glassMid)
        // Bottle neck
        b.fillRoundRect(26f, 16f, 38f, 28f, 3f, INK)
        b.fillRoundRect(28f, 18f, 36f, 26f, 2f, glassMid)
        // Lit cloth rag wick + flame
        b.line(32f, 19f, 38f, 11f, 5f, INK)
        b.line(32f, 19f, 38f, 11f, 3f, 0xFFE2D4B7.toInt())
        b.fillCircle(40f, 10f, 6.5f, flameOrange)
        b.fillCircle(39f, 10f, 3.5f, flameYellow)
        b.line(25f, 30f, 25f, 50f, 1.8f, STEEL_SPEC)
    }

    private fun paintSmokeGrenadeIcon(b: ItemIconSprites.SpriteBuf) {
        // Cylindrical military smoke canister with white smoke band + pin ring
        b.fillRoundRect(19f, 17f, 45f, 54f, 6f, INK)
        b.fillRoundRect(21.5f, 19.5f, 42.5f, 51.5f, 4.5f, STEEL_DARK)
        b.fillRoundRect(23f, 21f, 40f, 49.5f, 4f, STEEL_MID)
        // High-contrast light smoke band across middle
        b.fillRoundRect(21.5f, 30f, 42.5f, 41f, 1.5f, INK)
        b.fillRoundRect(23f, 31.5f, 41f, 39.5f, 1f, 0xFFCBD5E1.toInt())
        // Fuse cap & pull ring
        b.fillRoundRect(25f, 11f, 39f, 19f, 2.5f, INK)
        b.fillRoundRect(27f, 13f, 37f, 17f, 1.5f, STEEL_HI)
        b.fillCircle(44f, 15f, 5f, INK)
        b.fillCircle(44f, 15f, 3f, AMBER)
        b.line(25f, 22f, 25f, 48f, 1.8f, STEEL_SPEC)
    }

    private fun paintNoisemakerIcon(b: ItemIconSprites.SpriteBuf) {
        // Tin canister body with brass wind-up key & sound arcs
        b.fillRoundRect(17f, 20f, 43f, 52f, 6f, INK)
        b.fillRoundRect(19.5f, 22.5f, 40.5f, 49.5f, 4.5f, STEEL_DARK)
        b.fillRoundRect(21f, 24f, 38f, 47f, 3.5f, AMBER)
        b.fillRoundRect(24f, 29f, 35f, 41f, 2f, STEEL_DARK)
        // Wind-up butterfly key on right
        b.line(42f, 36f, 52f, 36f, 4.5f, INK)
        b.line(42f, 36f, 52f, 36f, 2.5f, BRASS)
        b.fillCircle(52f, 31f, 4f, BRASS)
        b.fillCircle(52f, 41f, 4f, BRASS)
        // Acoustic pulse dots above
        b.fillCircle(24f, 13f, 2.6f, CYAN)
        b.fillCircle(31f, 11f, 3f, CYAN)
        b.fillCircle(38f, 13f, 2.6f, CYAN)
    }

    private fun paintC4ChargeIcon(b: ItemIconSprites.SpriteBuf) {
        val putty = 0xFFD6C7A1.toInt()
        val puttyDark = 0xFFA69672.toInt()
        // Wrapped C4 plastic explosive block with duct tape & LED detonator
        b.fillRoundRect(13f, 17f, 51f, 49f, 5f, INK)
        b.fillRoundRect(15.5f, 19.5f, 48.5f, 46.5f, 3.5f, puttyDark)
        b.fillRoundRect(17f, 21f, 46f, 44f, 3f, putty)
        // Strapping tape bands
        b.fillRoundRect(15.5f, 26f, 48.5f, 31f, 1f, STEEL_DARK)
        b.fillRoundRect(15.5f, 38f, 48.5f, 42.5f, 1f, STEEL_DARK)
        // Electronic detonator module + blinking red LED
        b.fillRoundRect(24f, 23f, 40f, 41f, 2.5f, INK)
        b.fillRoundRect(26f, 25f, 38f, 39f, 1.5f, STEEL_MID)
        b.fillCircle(32f, 31f, 3.5f, CRIMSON)
        b.fillCircle(31f, 30f, 1.4f, 0xFFFCA5A5.toInt())
        b.line(36f, 23f, 44f, 13f, 2.5f, CYAN)
    }

    private fun paintSurvivalLongbowIcon(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF5C3A21.toInt()
        val woodMid = 0xFF9C6D46.toInt()
        val woodHi = 0xFFC89B6E.toInt()
        // Curved wooden bow stave
        b.line(18f, 52f, 24f, 34f, 7f, INK)
        b.line(24f, 34f, 44f, 14f, 7f, INK)
        b.line(18f, 52f, 24f, 34f, 4.5f, woodMid)
        b.line(24f, 34f, 44f, 14f, 4.5f, woodMid)
        b.line(20f, 49f, 25f, 34f, 1.8f, woodHi)
        b.line(25f, 34f, 42f, 16f, 1.8f, woodHi)
        // Leather grip wrap
        b.line(22f, 37f, 29f, 29f, 5.5f, woodDark)
        // Bowstring
        b.line(18f, 52f, 44f, 14f, 2f, 0xFFE2D4B7.toInt())
    }

    private fun paintCompoundCrossbowIcon(b: ItemIconSprites.SpriteBuf) {
        // Tactical stock + horizontal prod limbs + pulley cams
        b.line(15f, 49f, 47f, 17f, 8f, INK)
        b.line(15f, 49f, 47f, 17f, 5f, STEEL_MID)
        b.line(27f, 14f, 50f, 37f, 7.5f, INK)
        b.line(27f, 14f, 50f, 37f, 4.5f, STEEL_DARK)
        // Cams at limb tips
        b.fillCircle(27f, 14f, 4.5f, INK)
        b.fillCircle(27f, 14f, 2.8f, AMBER)
        b.fillCircle(50f, 37f, 4.5f, INK)
        b.fillCircle(50f, 37f, 2.8f, AMBER)
        // Drawn string & loaded bolt highlight
        b.line(27f, 14f, 29f, 35f, 1.8f, STEEL_SPEC)
        b.line(50f, 37f, 29f, 35f, 1.8f, STEEL_SPEC)
        b.line(29f, 35f, 49f, 15f, 2.2f, CYAN)
    }

    private fun paintArrowBoltIcon(
        b: ItemIconSprites.SpriteBuf,
        shaftColor: Int,
        fletchColor: Int,
        tipColor: Int,
    ) {
        // Pair of diagonal arrows/bolts with crisp fletching & metal broadheads
        for ((ox, oy) in listOf(-4f to -4f, 5f to 5f)) {
            b.line(16f + ox, 46f + oy, 45f + ox, 17f + oy, 5.2f, INK)
            b.line(16f + ox, 46f + oy, 45f + ox, 17f + oy, 2.8f, shaftColor)
            // Broadhead tip
            b.fillCircle(46f + ox, 16f + oy, 4.2f, INK)
            b.fillCircle(46f + ox, 16f + oy, 2.6f, tipColor)
            // Fletching feathers
            b.line(15f + ox, 47f + oy, 22f + ox, 47f + oy, 3.2f, fletchColor)
            b.line(15f + ox, 47f + oy, 15f + ox, 40f + oy, 3.2f, fletchColor)
        }
    }

    private fun paintGeigerCounterIcon(b: ItemIconSprites.SpriteBuf) {
        val yellowDark = 0xFFCA8A04.toInt()
        val yellowMid = 0xFFFACC15.toInt()
        val yellowHi = 0xFFFEF08A.toInt()
        // Coiled probe wire & cylindrical radiation wand on right
        b.line(41f, 20f, 51f, 12f, 4.5f, INK)
        b.line(41f, 20f, 51f, 12f, 2.2f, STEEL_MID)
        b.fillRoundRect(46f, 12f, 55f, 42f, 3f, INK)
        b.fillRoundRect(48f, 14f, 53f, 40f, 2f, STEEL_DARK)
        b.fillRect(49, 17, 52, 23, STEEL_HI)
        // Main yellow rugged handheld casing
        b.fillRoundRect(11f, 14f, 43f, 54f, 5f, INK)
        b.fillRoundRect(13f, 16f, 41f, 52f, 4f, yellowDark)
        b.fillRoundRect(13f, 16f, 39f, 49f, 4f, yellowMid)
        b.line(15f, 18f, 38f, 18f, 2f, yellowHi)
        // Meter window & sweeping red needle
        b.fillRoundRect(16f, 20f, 38f, 33f, 2.5f, INK)
        b.fillRoundRect(18f, 22f, 36f, 31f, 2f, 0xFFFEF9C3.toInt())
        b.line(27f, 30f, 33f, 23f, 2.2f, CRIMSON)
        b.fillCircle(27f, 30f, 2f, INK)
        // Radiation trefoil & speaker grille
        b.fillCircle(27f, 42f, 5.5f, INK)
        b.fillCircle(27f, 42f, 3.8f, yellowMid)
        b.fillCircle(27f, 42f, 1.8f, INK)
        b.fillCircle(23f, 40f, 1.6f, INK)
        b.fillCircle(31f, 40f, 1.6f, INK)
        b.fillCircle(27f, 46f, 1.6f, INK)
        // Glowing status LED
        b.fillCircle(35f, 46f, 2.2f, 0xFF84CC16.toInt())
    }

    private fun paintPrussianBlueIcon(b: ItemIconSprites.SpriteBuf) {
        val cobaltDark = 0xFF1D4ED8.toInt()
        val cobaltMid = 0xFF3B82F6.toInt()
        val cobaltHi = 0xFF93C5FD.toInt()
        // Metallic pharmaceutical blister-pack card
        b.fillRoundRect(12f, 10f, 52f, 54f, 5f, INK)
        b.fillRoundRect(14f, 12f, 50f, 52f, 4f, STEEL_MID)
        b.fillRoundRect(15f, 13f, 48f, 49f, 3f, STEEL_HI)
        b.line(16f, 15f, 47f, 15f, 1.8f, STEEL_SPEC)
        // Six vivid cobalt Prussian-Blue capsules in a 2x3 grid
        for (row in 0..2) {
            for (col in 0..1) {
                val cx = 23f + col * 18f
                val cy = 21f + row * 11f
                b.fillRoundRect(cx - 6f, cy - 3.6f, cx + 6f, cy + 3.6f, 3.2f, INK)
                b.fillRoundRect(cx - 4.8f, cy - 2.4f, cx + 4.8f, cy + 2.4f, 2.2f, cobaltDark)
                b.fillRoundRect(cx - 4.8f, cy - 2.4f, cx + 0.5f, cy + 2.2f, 2.0f, cobaltMid)
                b.line(cx - 3.5f, cy - 1.2f, cx + 2.5f, cy - 1.2f, 1.2f, cobaltHi)
            }
        }
    }

    private fun paintPotassiumIodideIcon(b: ItemIconSprites.SpriteBuf) {
        val ivoryDark = 0xFFCBD5E1.toInt()
        val ivoryMid = 0xFFF1F5F9.toInt()
        val amberDark = 0xFFB45309.toInt()
        // Ribbed safety cap
        b.fillRoundRect(22f, 9f, 42f, 18f, 3f, INK)
        b.fillRoundRect(24f, 11f, 40f, 16f, 2f, amberDark)
        b.fillRect(26, 11, 38, 15, AMBER)
        // Clinical white tablet bottle silhouette
        b.fillRoundRect(16f, 17f, 48f, 55f, 6f, INK)
        b.fillRoundRect(18f, 19f, 46f, 53f, 5f, ivoryDark)
        b.fillRoundRect(18f, 19f, 43f, 51f, 5f, ivoryMid)
        // Bold amber radiation-shield label band
        b.fillRect(18, 28, 46, 45, amberDark)
        b.fillRect(18, 29, 44, 43, AMBER)
        // Crisp medical shield cross on label
        b.fillRect(30, 31, 34, 41, INK)
        b.fillRect(27, 34, 37, 38, INK)
        b.fillRect(31, 32, 33, 40, ivoryMid)
        b.fillRect(28, 35, 36, 37, ivoryMid)
    }

    private fun paintMartialArtsManualIcon(
        b: ItemIconSprites.SpriteBuf,
        coverDark: Int,
        coverMid: Int,
        emblemColor: Int,
        emblem: Int,
    ) {
        val pages = 0xFFF5EBD2.toInt()
        val pagesShade = 0xFFD4C49E.toInt()
        // Hardcover martial arts manual silhouette with spine & cream page block
        b.fillRoundRect(11f, 9f, 53f, 55f, 4f, INK)
        // Bottom cream page block
        b.fillRect(17, 48, 50, 53, pagesShade)
        b.fillRect(17, 48, 50, 51, pages)
        // Front cover
        b.fillRoundRect(13f, 11f, 51f, 49f, 3f, coverDark)
        b.fillRoundRect(19f, 12f, 50f, 47f, 2.5f, coverMid)
        // Leather spine rib stripes
        b.fillRect(13, 11, 19, 49, coverDark)
        b.line(14f, 17f, 18f, 17f, 1.5f, emblemColor)
        b.line(14f, 43f, 18f, 43f, 1.5f, emblemColor)
        // Unique embossed emblem per Martial Art Manual
        when (emblem) {
            0 -> {
                // Brawling: clenched fist emblem
                b.fillRoundRect(27f, 22f, 43f, 37f, 4f, INK)
                b.fillRoundRect(29f, 24f, 41f, 35f, 3f, emblemColor)
                b.line(32f, 24f, 32f, 30f, 1.5f, INK)
                b.line(35f, 24f, 35f, 30f, 1.5f, INK)
                b.line(38f, 24f, 38f, 30f, 1.5f, INK)
            }
            1 -> {
                // Boxing: laced boxing glove silhouette
                b.fillCircle(35f, 28f, 8.5f, INK)
                b.fillCircle(35f, 28f, 6.5f, emblemColor)
                b.fillRoundRect(30f, 34f, 40f, 40f, 2f, INK)
                b.fillRoundRect(31.5f, 35f, 38.5f, 39f, 1.5f, emblemColor)
            }
            2 -> {
                // Krav Maga: tactical chevron-shield emblem
                b.line(26f, 23f, 35f, 36f, 5f, INK)
                b.line(44f, 23f, 35f, 36f, 5f, INK)
                b.line(26f, 23f, 35f, 36f, 2.8f, emblemColor)
                b.line(44f, 23f, 35f, 36f, 2.8f, emblemColor)
                b.line(28f, 18f, 35f, 28f, 2.4f, emblemColor)
                b.line(42f, 18f, 35f, 28f, 2.4f, emblemColor)
            }
            3 -> {
                // Eskrima: crossed rattan sticks emblem
                b.line(25f, 39f, 45f, 19f, 5.2f, INK)
                b.line(25f, 19f, 45f, 39f, 5.2f, INK)
                b.line(25f, 39f, 45f, 19f, 2.8f, emblemColor)
                b.line(25f, 19f, 45f, 39f, 2.8f, emblemColor)
            }
            else -> {
                // Fior di Battaglia: upright golden longsword emblem
                b.line(35f, 16f, 35f, 41f, 5f, INK)
                b.line(27f, 33f, 43f, 33f, 5f, INK)
                b.line(35f, 17f, 35f, 40f, 2.6f, emblemColor)
                b.line(28f, 33f, 42f, 33f, 2.6f, emblemColor)
                b.fillCircle(35f, 41f, 2.4f, emblemColor)
            }
        }
    }

    private fun paintWashboardIcon(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF5C3A21.toInt()
        val woodMid = 0xFF9C6B3B.toInt()
        val woodHi = 0xFFC89B62.toInt()
        // Cedar outer frame + arched top cutout
        b.fillRoundRect(12f, 8f, 52f, 56f, 5f, INK)
        b.fillRoundRect(14f, 10f, 50f, 54f, 4f, woodMid)
        b.fillRect(14, 10, 50, 18, woodHi)
        b.fillRoundRect(22f, 12f, 42f, 17f, 2.5f, INK)
        // Corrugated galvanized steel scrub ribs
        b.fillRect(18, 21, 46, 49, STEEL_DARK)
        for (ry in 23..47 step 4) {
            b.fillRect(19, ry, 45, ry + 2, STEEL_HI)
            b.line(19f, (ry + 2.5f), 45f, (ry + 2.5f), 1.2f, INK)
        }
        b.fillRect(14, 50, 50, 54, woodDark)
    }

    private fun paintSoapBarIcon(b: ItemIconSprites.SpriteBuf) {
        // Beveled mint-ivory soap bar + floating foam bubbles
        b.fillRoundRect(11f, 22f, 53f, 48f, 10f, INK)
        b.fillRoundRect(13f, 24f, 51f, 46f, 8.5f, 0xFF6EE7B7.toInt())
        b.fillRoundRect(15f, 25f, 49f, 42f, 7f, 0xFFECFDF5.toInt())
        b.fillRoundRect(20f, 29f, 44f, 38f, 4f, 0xFFA7F3D0.toInt())
        b.fillRoundRect(22f, 31f, 42f, 36f, 3f, 0xFFECFDF5.toInt())
        // Cel bubbles
        b.fillCircle(17f, 16f, 5f, INK)
        b.fillCircle(17f, 16f, 3.5f, 0xFFE0F2FE.toInt())
        b.fillCircle(47f, 14f, 4f, INK)
        b.fillCircle(47f, 14f, 2.7f, 0xFFBAE6FD.toInt())
        b.fillCircle(53f, 21f, 3f, 0xFFE0F2FE.toInt())
    }

    private fun paintLiquidDetergentIcon(b: ItemIconSprites.SpriteBuf) {
        val blueDark = 0xFF1D4ED8.toInt()
        val blueMid = 0xFF2563EB.toInt()
        val blueHi = 0xFF60A5FA.toInt()
        // Cobalt detergent jug with side handle & yellow measuring cap
        b.fillRoundRect(24f, 7f, 40f, 16f, 3f, INK)
        b.fillRoundRect(26f, 9f, 38f, 15f, 2f, 0xFFFACC15.toInt())
        b.fillRoundRect(14f, 16f, 50f, 56f, 7f, INK)
        b.fillRoundRect(16f, 18f, 48f, 54f, 5.5f, blueMid)
        b.fillRect(17, 19, 24, 53, blueHi)
        b.fillRect(42, 19, 47, 53, blueDark)
        // Molded handle cutout
        b.fillRoundRect(39f, 23f, 46f, 38f, 2.5f, INK)
        // Crisp white bubble label
        b.fillRoundRect(19f, 28f, 37f, 47f, 3f, 0xFFF8FAFC.toInt())
        b.fillCircle(28f, 37f, 5.5f, 0xFF38BDF8.toInt())
        b.fillCircle(26f, 35f, 2.2f, 0xFFFFFFFF.toInt())
    }

    private fun paintBrewedCoffeeIcon(b: ItemIconSprites.SpriteBuf) {
        // Steaming tin camp mug with rich dark roast crema
        b.fillCircle(47f, 35f, 9f, INK)
        b.fillCircle(47f, 35f, 6.2f, 0xFF475569.toInt())
        b.fillCircle(47f, 35f, 3.6f, 0x00000000)
        b.fillRoundRect(13f, 21f, 45f, 54f, 6f, INK)
        b.fillRoundRect(15f, 23f, 43f, 52f, 4.5f, 0xFFE2E8F0.toInt())
        b.fillRect(15, 23, 43, 28, 0xFF5C3A21.toInt())
        b.fillRect(17, 24, 41, 26, 0xFFD97706.toInt())
        b.fillRect(16, 34, 42, 42, 0xFF92400E.toInt())
        // Rising steam curls
        b.line(22f, 18f, 25f, 10f, 2.4f, 0xFFF1F5F9.toInt())
        b.line(31f, 17f, 29f, 8f, 2.4f, 0xFFF1F5F9.toInt())
        b.line(38f, 18f, 41f, 11f, 2.4f, 0xFFF1F5F9.toInt())
    }

    private fun paintEnergyDrinkIcon(b: ItemIconSprites.SpriteBuf) {
        // Obsidian & neon-lime tallboy aluminum can with lightning bolt
        b.fillRoundRect(19f, 9f, 45f, 56f, 5f, INK)
        b.fillRoundRect(21f, 11f, 43f, 54f, 4f, 0xFF0F172A.toInt())
        b.fillRect(21, 11, 43, 16, STEEL_HI)
        b.fillRect(21, 50, 43, 54, STEEL_MID)
        b.fillRect(21, 19, 43, 22, 0xFF84CC16.toInt())
        b.fillRect(21, 45, 43, 48, 0xFF84CC16.toInt())
        // Bright neon-lime lightning bolt emblem
        b.line(35f, 23f, 27f, 35f, 4.2f, 0xFFBEF264.toInt())
        b.line(27f, 35f, 37f, 35f, 3.6f, 0xFFBEF264.toInt())
        b.line(37f, 35f, 29f, 45f, 4.2f, 0xFF84CC16.toInt())
    }

    private fun paintCombatStimIcon(b: ItemIconSprites.SpriteBuf) {
        // Diagonal titanium adrenaline auto-injector pen with crimson safety cap & glowing amber window
        b.line(15f, 49f, 49f, 15f, 14f, INK)
        b.line(16f, 48f, 48f, 16f, 10f, STEEL_HI)
        // Crimson plunger cap at top-right
        b.line(41f, 23f, 50f, 14f, 11f, CRIMSON)
        // Glowing amber ampoule chamber
        b.line(25f, 39f, 37f, 27f, 7.5f, 0xFFF97316.toInt())
        b.line(26f, 38f, 36f, 28f, 3.2f, 0xFFFEF08A.toInt())
        // Tapered needle guard at bottom-left
        b.line(11f, 53f, 18f, 46f, 5.5f, INK)
        b.line(12f, 52f, 17f, 47f, 3.0f, STEEL_SPEC)
    }

    private fun paintRubberBootsIcon(b: ItemIconSprites.SpriteBuf) {
        val yellow = 0xFFFACC15.toInt()
        val yellowDark = 0xFFCA8A04.toInt()
        // Tall insulated yellow rubber boot silhouette with thick dark lug sole
        b.fillRoundRect(20f, 10f, 40f, 46f, 4f, INK)
        b.fillRoundRect(16f, 38f, 52f, 52f, 5f, INK)
        b.fillRoundRect(22f, 12f, 38f, 45f, 3f, yellowDark)
        b.fillRoundRect(22f, 12f, 34f, 44f, 3f, yellow)
        b.fillRoundRect(18f, 40f, 50f, 49f, 4f, yellow)
        // Collar rim & heavy black rubber sole
        b.fillRect(20, 12, 40, 17, STEEL_DARK)
        b.fillRect(16, 48, 52, 54, STEEL_DARK)
        b.line(25f, 19f, 25f, 42f, 2f, 0xFFFEF08A.toInt())
    }

    private fun paintInsulatedGlovesIcon(b: ItemIconSprites.SpriteBuf) {
        val yellow = 0xFFFACC15.toInt()
        val red = 0xFFEF4444.toInt()
        // Thick lineman rubber cuff + palm + fingers + lightning badge
        b.fillRoundRect(18f, 34f, 46f, 55f, 4f, INK)
        b.fillRoundRect(20f, 36f, 44f, 53f, 3f, red)
        b.fillRoundRect(16f, 14f, 48f, 40f, 7f, INK)
        b.fillRoundRect(18f, 16f, 46f, 38f, 6f, yellow)
        for (fx in listOf(22f, 30f, 38f)) {
            b.line(fx, 16f, fx, 28f, 1.8f, INK)
        }
        b.line(34f, 22f, 28f, 31f, 2.2f, INK)
        b.line(28f, 31f, 35f, 31f, 2.2f, INK)
        b.line(35f, 31f, 30f, 37f, 2.2f, INK)
    }

    private fun paintHazmatSuitIcon(b: ItemIconSprites.SpriteBuf) {
        val yellow = 0xFFFACC15.toInt()
        val dark = 0xFFCA8A04.toInt()
        // Hooded yellow protective suit silhouette with cyan visor
        b.fillCircle(32f, 17f, 11f, INK)
        b.fillCircle(32f, 17f, 8.8f, yellow)
        b.fillRoundRect(25f, 13f, 39f, 21f, 3f, INK)
        b.fillRoundRect(27f, 14.5f, 37f, 19.5f, 2f, CYAN)
        b.fillRoundRect(14f, 26f, 50f, 54f, 6f, INK)
        b.fillRoundRect(16f, 28f, 48f, 52f, 5f, dark)
        b.fillRoundRect(18f, 28f, 44f, 50f, 4f, yellow)
        b.fillRect(28, 30, 36, 52, STEEL_DARK)
    }

    private fun paintFireArrowIcon(b: ItemIconSprites.SpriteBuf) {
        // Wood shaft with blazing orange-yellow cloth-wrapped head
        b.line(13f, 51f, 46f, 18f, 5.5f, INK)
        b.line(13f, 51f, 46f, 18f, 3.0f, 0xFF9C6D46.toInt())
        b.line(13f, 51f, 21f, 51f, 3.2f, AMBER)
        b.line(13f, 51f, 13f, 43f, 3.2f, AMBER)
        b.fillCircle(46f, 17f, 10f, 0xFFEA580C.toInt())
        b.fillCircle(46f, 16f, 6.8f, 0xFFF97316.toInt())
        b.fillCircle(46f, 16f, 3.8f, 0xFFFEF08A.toInt())
    }

    private fun paintBroadheadTipIcon(b: ItemIconSprites.SpriteBuf) {
        // Razor-edged steel hunting broadhead triangle with hollow cutouts
        b.fillPoly(floatArrayOf(32f, 54f, 32f, 10f), floatArrayOf(8f, 46f, 38f, 46f), INK)
        b.fillPoly(floatArrayOf(32f, 49f, 32f, 15f), floatArrayOf(12f, 44f, 36f, 44f), STEEL_HI)
        b.fillRect(28, 40, 36, 56, INK)
        b.fillRect(30, 42, 34, 54, STEEL_MID)
        b.line(32f, 14f, 32f, 37f, 2.0f, STEEL_SPEC)
        b.fillCircle(26f, 33f, 3.0f, INK)
        b.fillCircle(38f, 33f, 3.0f, INK)
    }

    private fun paintThrowingKnifeIcon(b: ItemIconSprites.SpriteBuf) {
        // Balanced leaf-blade throwing knife with cord-wrapped tang
        b.line(12f, 52f, 28f, 36f, 8.5f, INK)
        b.line(13f, 51f, 27f, 37f, 4.5f, 0xFF6B4423.toInt())
        b.fillPoly(floatArrayOf(24f, 52f, 46f, 30f), floatArrayOf(32f, 12f, 20f, 40f), INK)
        b.fillPoly(floatArrayOf(26f, 49f, 44f, 31f), floatArrayOf(32f, 15f, 21f, 37f), STEEL_HI)
        b.line(29f, 31f, 47f, 16f, 2.0f, STEEL_SPEC)
    }

    private fun paintSteelJavelinIcon(b: ItemIconSprites.SpriteBuf) {
        // Long sleek throwing spear with steel leaf tip and brass counter-wrap
        b.line(10f, 54f, 47f, 17f, 6.2f, INK)
        b.line(10f, 54f, 47f, 17f, 3.4f, 0xFF8C5B32.toInt())
        b.line(24f, 40f, 32f, 32f, 5.2f, BRASS)
        b.fillPoly(floatArrayOf(40f, 55f, 48f, 37f), floatArrayOf(20f, 9f, 22f, 27f), INK)
        b.fillPoly(floatArrayOf(42f, 52f, 46f, 39f), floatArrayOf(20f, 12f, 21f, 25f), STEEL_SPEC)
    }

    private fun paintCharcoalFuelIcon(b: ItemIconSprites.SpriteBuf) {
        // Chunky matte carbon charcoal lumps with a tiny warm ember glint
        b.fillCircle(24f, 38f, 12f, INK)
        b.fillCircle(40f, 36f, 12f, INK)
        b.fillCircle(32f, 25f, 11f, INK)
        b.fillCircle(24f, 38f, 9.5f, 0xFF27272A.toInt())
        b.fillCircle(40f, 36f, 9.5f, 0xFF1F2937.toInt())
        b.fillCircle(32f, 25f, 8.8f, 0xFF3F3F46.toInt())
        b.line(27f, 21f, 35f, 21f, 2.0f, 0xFF71717A.toInt())
        b.fillCircle(33f, 37f, 3.0f, 0xFFF97316.toInt())
    }

    private fun paintSteelArmorPlateIcon(b: ItemIconSprites.SpriteBuf) {
        // Heavy curved ballistic steel plate with rivets
        b.fillRoundRect(13f, 11f, 51f, 53f, 7f, INK)
        b.fillRoundRect(15f, 13f, 49f, 51f, 6f, STEEL_DARK)
        b.fillRoundRect(17f, 15f, 46f, 48f, 5f, STEEL_MID)
        b.fillRect(19, 17, 30, 46, STEEL_HI)
        b.line(22f, 20f, 22f, 43f, 2f, STEEL_SPEC)
        for ((rx, ry) in listOf(21f to 19f, 43f to 19f, 21f to 45f, 43f to 45f)) {
            b.fillCircle(rx, ry, 2.4f, INK)
            b.fillCircle(rx, ry, 1.4f, STEEL_SPEC)
        }
    }

    private fun paintKilnKitIcon(b: ItemIconSprites.SpriteBuf) {
        // Domed clay charcoal kiln with glowing orange vent slit
        b.fillRoundRect(12f, 22f, 52f, 54f, 10f, INK)
        b.fillRoundRect(14f, 24f, 50f, 52f, 9f, 0xFF6B5344.toInt())
        b.fillRect(24, 12, 40, 26, INK)
        b.fillRect(26, 14, 38, 24, 0xFF423A36.toInt())
        b.fillRoundRect(22f, 34f, 42f, 52f, 3f, INK)
        b.fillRoundRect(24f, 36f, 40f, 50f, 2f, STEEL_DARK)
        b.fillRect(26, 42, 38, 46, 0xFFF97316.toInt())
    }

    private fun paintForgeKitIcon(b: ItemIconSprites.SpriteBuf) {
        // Fire-brick hearth topped with glowing coal bed and flame
        b.fillRoundRect(10f, 30f, 54f, 54f, 4f, INK)
        b.fillRoundRect(12f, 32f, 52f, 52f, 3f, 0xFF744536.toInt())
        b.fillRect(16, 26, 48, 36, INK)
        b.fillRect(18, 28, 46, 34, 0xFFEA580C.toInt())
        b.fillCircle(32f, 22f, 9f, 0xFFF97316.toInt())
        b.fillCircle(32f, 21f, 5f, 0xFFFDE047.toInt())
    }

    private fun paintAnvilKitIcon(b: ItemIconSprites.SpriteBuf) {
        // Iconic black-steel blacksmith anvil silhouette on wooden stump
        b.fillRect(20, 38, 44, 54, INK)
        b.fillRect(22, 40, 42, 52, 0xFF6E4B30.toInt())
        b.fillRect(10, 16, 48, 26, INK)
        b.fillPoly(floatArrayOf(46f, 58f, 46f), floatArrayOf(16f, 19f, 27f), INK)
        b.fillRect(12, 18, 46, 24, STEEL_MID)
        b.fillRect(22, 24, 42, 40, STEEL_DARK)
        b.line(13f, 19f, 46f, 19f, 2.2f, STEEL_SPEC)
    }
}



