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
            IconStyle.LOCKPICK -> paintLockpick(b)
            IconStyle.LOCKPICK_KIT -> paintLockpickKit(b)
            IconStyle.STEEL_HARDWARE -> paintSteelHardware(b)
            IconStyle.WRENCH -> paintWrench(b)
            IconStyle.WELDING_TORCH -> paintWeldingTorch(b)
            IconStyle.ENGINE_PART -> paintEnginePart(b)
            IconStyle.CHEMICAL_REAGENT -> paintChemicalReagent(b)
            IconStyle.ANTISEPTIC_VIAL -> paintAntisepticVial(b)
            IconStyle.REFINED_ALLOY -> paintRefinedAlloy(b)
            IconStyle.TRAUMA_KIT -> paintTraumaKit(b)
            IconStyle.SIGNAL_RADIO -> paintSignalRadio(b)
            IconStyle.DRIED_BERRIES -> paintDriedBerries(b)
            IconStyle.CAMP_FLARE -> paintCampFlare(b)
            IconStyle.CORDAGE -> paintCordage(b)
            IconStyle.FABRIC_PATCH -> paintFabricPatch(b)
            IconStyle.SEWING_KIT -> paintSewingKit(b)
            IconStyle.REPAIR_KIT -> paintRepairKit(b)
            IconStyle.BACKPACK -> paintBackpack(b)
            IconStyle.CLOTH_HOOD -> paintClothHood(b)
            IconStyle.PADDED_VEST -> paintPaddedVest(b)
            IconStyle.CARGO_PANTS -> paintCargoPants(b)
            IconStyle.CANVAS_BOOTS -> paintCanvasBoots(b)
            IconStyle.MURKY_WATER -> paintMurkyWater(b)
            IconStyle.HERBAL_TEA -> paintHerbalTea(b)
            IconStyle.COOKED_RATION -> paintCookedRation(b)
            IconStyle.BERRY_JAM -> paintBerryJam(b)
            IconStyle.PICKLED_HERBS -> paintPickledHerbs(b)
            IconStyle.CANNED_STEW -> paintCannedStew(b)
            IconStyle.CAMPFIRE -> paintCampfireIcon(b)
            IconStyle.COMBAT_KNIFE -> paintCombatKnife(b)
            IconStyle.SPEAR -> paintSpear(b)
            IconStyle.SMG -> paintSmg(b)
            IconStyle.GRENADE_LAUNCHER -> paintGrenadeLauncher(b)
            IconStyle.GRENADE_40MM -> paintGrenade40mm(b)
            IconStyle.COMPUTER_TERMINAL -> paintComputerTerminalIcon(b)
            IconStyle.SPLINT -> paintSplint(b, makeshift = false)
            IconStyle.MAKESHIFT_SPLINT -> paintSplint(b, makeshift = true)
            IconStyle.PAINKILLERS -> paintPillBottle(b, capColor = 0xFFF59E0B.toInt(), labelColor = 0xFFFEF3C7.toInt(), accentColor = 0xFFD97706.toInt())
            IconStyle.ANTIBIOTICS -> paintPillBottle(b, capColor = 0xFFA78BFA.toInt(), labelColor = 0xFFF3E8FF.toInt(), accentColor = 0xFF7C3AED.toInt())
            IconStyle.GLOWSTICK -> paintGlowstick(b)
            IconStyle.ROAD_MAP -> paintFoldedMap(b, paperColor = 0xFFEDE2CC.toInt(), lineColor = 0xFF566270.toInt(), accentColor = 0xFF38BDF8.toInt())
            IconStyle.METRO_MAP -> paintFoldedMap(b, paperColor = 0xFFDCE4EC.toInt(), lineColor = 0xFFF59E0B.toInt(), accentColor = 0xFFEF4444.toInt())
            IconStyle.LAB_BLUEPRINT -> paintFoldedMap(b, paperColor = 0xFF1E3A8A.toInt(), lineColor = 0xFF93C5FD.toInt(), accentColor = 0xFF34D399.toInt())
            else -> return CddaTier2Sprites.paintIfTier2(b, def) || CddaTier3Sprites.paintIfTier3(b, def) || CddaTier3BSprites.paintIfTier3B(b, def)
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

    private fun paintLockpick(b: ItemIconSprites.SpriteBuf) {
        // Bent spring-steel hairpin pick + tension wrench angled cleanly
        b.line(13f, 50f, 44f, 18f, 4.4f, INK)
        b.line(13f, 50f, 44f, 18f, 2.4f, STEEL_HI)
        b.line(44f, 18f, 52f, 16f, 4.0f, INK)
        b.line(44f, 18f, 52f, 16f, 2.2f, STEEL_SPEC)
        b.fillCircle(13f, 50f, 4.5f, INK)
        b.fillCircle(13f, 50f, 2.6f, 0xFFA78BFA.toInt())
        // Tension bar crossed underneath
        b.line(22f, 48f, 49f, 34f, 3.6f, INK)
        b.line(22f, 48f, 49f, 34f, 1.8f, STEEL_MID)
        b.line(49f, 34f, 52f, 28f, 3.4f, INK)
        b.line(49f, 34f, 52f, 28f, 1.6f, STEEL_HI)
    }

    private fun paintLockpickKit(b: ItemIconSprites.SpriteBuf) {
        val caseDark = 0xFF282236.toInt()
        val caseMid = 0xFF4B3D6B.toInt()
        val accent = 0xFFA78BFA.toInt()
        b.fillRoundRect(11f, 16f, 53f, 51f, 5f, INK)
        b.fillRoundRect(13f, 18f, 51f, 49f, 4f, caseDark)
        b.fillRoundRect(15f, 20f, 49f, 47f, 3f, caseMid)
        // Three slotted steel picks peeking neatly
        for (px in floatArrayOf(22f, 32f, 42f)) {
            b.line(px, 44f, px, 23f, 3.4f, INK)
            b.line(px, 44f, px, 24f, 1.9f, STEEL_HI)
            b.fillCircle(px, 23f, 2.2f, STEEL_SPEC)
        }
        // Fastener strap
        b.fillRoundRect(15f, 37f, 49f, 44f, 1.5f, INK)
        b.fillRoundRect(17f, 38.5f, 47f, 42.5f, 1f, accent)
    }

    private fun paintSteelHardware(b: ItemIconSprites.SpriteBuf) {
        // Hex nut + thick steel bolt
        b.line(17f, 47f, 43f, 21f, 6.2f, INK)
        b.line(17f, 47f, 43f, 21f, 3.8f, STEEL_HI)
        b.fillCircle(44f, 20f, 8.8f, INK)
        b.fillCircle(44f, 20f, 6.8f, STEEL_MID)
        b.fillCircle(42.5f, 18.5f, 2.4f, STEEL_SPEC)
        // Secondary hex nut in corner
        b.fillCircle(24f, 26f, 7.6f, INK)
        b.fillCircle(24f, 26f, 5.6f, STEEL_HI)
        b.fillCircle(24f, 26f, 2.6f, INK)
    }

    private fun paintWrench(b: ItemIconSprites.SpriteBuf) {
        val grip = 0xFFEA8C55.toInt()
        b.line(16f, 49f, 44f, 21f, 7.8f, INK)
        b.line(16f, 49f, 44f, 21f, 4.8f, STEEL_HI)
        b.line(17f, 48f, 30f, 35f, 5.2f, grip)
        // C-shaped open jaw head
        b.fillCircle(45f, 19f, 10.5f, INK)
        b.fillCircle(45f, 19f, 8.2f, STEEL_MID)
        b.fillCircle(49f, 15f, 4.5f, 0)
        b.fillCircle(15f, 49f, 6.2f, INK)
        b.fillCircle(15f, 49f, 4.0f, STEEL_MID)
        b.fillCircle(15f, 49f, 1.8f, INK)
    }

    private fun paintWeldingTorch(b: ItemIconSprites.SpriteBuf) {
        val tankDark = 0xFF9A3412.toInt()
        val tankMid = 0xFFEA8C55.toInt()
        // Fuel cylinder + brass nozzle + cyan arc flame
        b.fillRoundRect(12f, 22f, 31f, 54f, 6f, INK)
        b.fillRoundRect(14f, 24f, 29f, 52f, 5f, tankDark)
        b.fillRoundRect(16f, 25f, 24f, 50f, 3f, tankMid)
        b.line(21f, 22f, 21f, 14f, 4.4f, INK)
        b.line(21f, 14f, 42f, 14f, 4.4f, INK)
        b.line(21f, 14f, 42f, 14f, 2.2f, BRASS_HI)
        // Bright cyan welding flame tip
        b.fillCircle(48f, 14f, 7.2f, 0xFF0284C7.toInt())
        b.fillCircle(49f, 14f, 4.6f, 0xFF38BDF8.toInt())
        b.fillCircle(50f, 14f, 2.4f, 0xFFE0F2FE.toInt())
    }

    private fun paintEnginePart(b: ItemIconSprites.SpriteBuf) {
        val bronze = 0xFFB06D43.toInt()
        // Heavy machined piston/gear housing
        b.fillCircle(32f, 32f, 18f, INK)
        for (i in 0 until 8) {
            val ang = i * (Math.PI / 4.0)
            val tx = (32.0 + Math.cos(ang) * 19.0).toFloat()
            val ty = (32.0 + Math.sin(ang) * 19.0).toFloat()
            b.fillCircle(tx, ty, 4.6f, INK)
            b.fillCircle(tx, ty, 3.0f, STEEL_MID)
        }
        b.fillCircle(32f, 32f, 15.2f, STEEL_MID)
        b.fillCircle(32f, 32f, 11.2f, bronze)
        b.fillCircle(32f, 32f, 6.2f, INK)
        b.fillCircle(31f, 31f, 3.2f, STEEL_SPEC)
    }

    private fun paintChemicalReagent(b: ItemIconSprites.SpriteBuf) {
        val glass = 0xFFCBD5E1.toInt()
        val liqDark = 0xFF0F766E.toInt()
        val liqMid = 0xFF2DD4BF.toInt()
        val liqHi = 0xFFCCFBF1.toInt()
        // Erlenmeyer flask silhouette
        b.fillPoly(floatArrayOf(27f, 37f, 37f, 51f, 13f, 27f), floatArrayOf(11f, 11f, 25f, 51f, 51f, 25f), INK)
        b.fillPoly(floatArrayOf(29f, 35f, 35f, 48f, 16f, 29f), floatArrayOf(13f, 13f, 26f, 49f, 49f, 26f), glass)
        b.fillPoly(floatArrayOf(21f, 43f, 48f, 16f), floatArrayOf(35f, 35f, 49f, 49f), liqDark)
        b.fillPoly(floatArrayOf(22f, 42f, 46f, 18f), floatArrayOf(36f, 36f, 47f, 47f), liqMid)
        b.fillCircle(28f, 41f, 2.5f, liqHi)
        b.fillRoundRect(25f, 9f, 39f, 14f, 1.5f, INK)
    }

    private fun paintAntisepticVial(b: ItemIconSprites.SpriteBuf) {
        val teal = 0xFF2DD4BF.toInt()
        b.fillRoundRect(21f, 17f, 43f, 52f, 5f, INK)
        b.fillRoundRect(23f, 19f, 41f, 50f, 4f, 0xFFE2E8F0.toInt())
        b.fillRoundRect(23f, 30f, 41f, 49f, 3f, teal)
        // Clinical white label & cross
        b.fillRoundRect(24f, 24f, 40f, 37f, 1.5f, 0xFFF8FAFC.toInt())
        b.fillRoundRect(30.5f, 26.5f, 33.5f, 34.5f, 0.5f, 0xFF0F766E.toInt())
        b.fillRoundRect(28f, 29f, 36f, 32f, 0.5f, 0xFF0F766E.toInt())
        // Cap
        b.fillRoundRect(25f, 10f, 39f, 18f, 2f, INK)
        b.fillRoundRect(27f, 12f, 37f, 16f, 1f, 0xFF38BDF8.toInt())
    }

    private fun paintRefinedAlloy(b: ItemIconSprites.SpriteBuf) {
        val dark = 0xFF334155.toInt()
        val mid = 0xFF7D95AE.toInt()
        val hi = 0xFFDCEBFA.toInt()
        // Sharp chamfered industrial alloy ingot
        b.fillPoly(floatArrayOf(10f, 43f, 55f, 22f), floatArrayOf(36f, 15f, 26f, 49f), INK)
        b.fillPoly(floatArrayOf(13f, 42f, 52f, 23f), floatArrayOf(35f, 18f, 26f, 46f), dark)
        b.fillPoly(floatArrayOf(15f, 41f, 48f, 23f), floatArrayOf(34f, 20f, 25f, 40f), mid)
        b.line(18f, 33f, 41f, 21f, 2.2f, hi)
        b.line(23f, 42f, 50f, 28f, 1.2f, STEEL_SPEC)
    }

    private fun paintTraumaKit(b: ItemIconSprites.SpriteBuf) {
        val bodyDark = 0xFF065F46.toInt()
        val bodyMid = 0xFF10B981.toInt()
        b.fillRoundRect(10f, 18f, 54f, 50f, 6f, INK)
        b.fillRoundRect(12f, 20f, 52f, 48f, 5f, bodyDark)
        b.fillRoundRect(14f, 22f, 50f, 45f, 4f, bodyMid)
        // Carry handle
        b.fillRoundRect(23f, 11f, 41f, 20f, 3f, INK)
        b.fillRoundRect(26f, 14f, 38f, 18f, 1.5f, 0)
        // High-contrast red medical cross badge
        b.fillCircle(32f, 34f, 10.5f, 0xFFF8FAFC.toInt())
        b.fillRoundRect(29.5f, 26.5f, 34.5f, 41.5f, 1f, 0xFFDC2626.toInt())
        b.fillRoundRect(24.5f, 31.5f, 39.5f, 36.5f, 1f, 0xFFDC2626.toInt())
    }

    private fun paintSignalRadio(b: ItemIconSprites.SpriteBuf) {
        // Rugged handheld transceiver with antenna & glowing frequency dial
        b.line(44f, 20f, 49f, 8f, 4.0f, INK)
        b.line(44f, 20f, 49f, 8f, 2.0f, STEEL_HI)
        b.fillRoundRect(18f, 18f, 46f, 53f, 5f, INK)
        b.fillRoundRect(20f, 20f, 44f, 51f, 4f, STEEL_MID)
        // Frequency LCD screen
        b.fillRoundRect(23f, 24f, 41f, 35f, 2f, INK)
        b.fillRoundRect(25f, 26f, 39f, 33f, 1.5f, 0xFF0284C7.toInt())
        b.line(26f, 29.5f, 38f, 29.5f, 1.4f, 0xFFBAE6FD.toInt())
        // Speaker grille slots
        for (sy in floatArrayOf(39f, 43f, 47f)) {
            b.line(24f, sy, 40f, sy, 1.8f, INK)
        }
        b.fillCircle(48f, 8f, 2.5f, 0xFF38BDF8.toInt())
    }

    private fun paintDriedBerries(b: ItemIconSprites.SpriteBuf) {
        val pouchDark = 0xFF6E4B23.toInt()
        val pouchMid = 0xFFB88644.toInt()
        val berry = 0xFF7E223B.toInt()
        val hi = 0xFFCE5974.toInt()
        // Compact tied ration pouch spilling dark dried berries
        b.fillRoundRect(15f, 20f, 49f, 52f, 6f, INK)
        b.fillRoundRect(17f, 22f, 47f, 50f, 5f, pouchDark)
        b.fillRoundRect(19f, 24f, 45f, 48f, 4f, pouchMid)
        b.fillRoundRect(21f, 17f, 43f, 25f, 3f, INK)
        for ((bx, by) in listOf(27f to 36f, 37f to 36f, 32f to 42f)) {
            b.fillCircle(bx, by, 4.4f, INK)
            b.fillCircle(bx, by, 3.2f, berry)
            b.fillCircle(bx - 0.9f, by - 0.9f, 1.1f, hi)
        }
    }

    private fun paintCampFlare(b: ItemIconSprites.SpriteBuf) {
        val redDark = 0xFF7F1D1D.toInt()
        val redMid = 0xFFEF4444.toInt()
        // Diagonal red signal flare tube + blazing ember head
        b.line(15f, 49f, 42f, 22f, 11.5f, INK)
        b.line(15f, 49f, 42f, 22f, 8.2f, redDark)
        b.line(15f, 49f, 40f, 24f, 5.2f, redMid)
        b.line(23f, 41f, 31f, 33f, 8.6f, BRASS_MID)
        // Bright flare ignition spark
        b.fillCircle(45f, 19f, 8.6f, 0xFFEA580C.toInt())
        b.fillCircle(46f, 18f, 5.6f, 0xFFFACC15.toInt())
        b.fillCircle(47f, 17f, 2.8f, 0xFFFFFFFF.toInt())
    }

    private fun paintCordage(b: ItemIconSprites.SpriteBuf) {
        val ropeDark = 0xFF7D633E.toInt()
        val ropeMid = 0xFFC2A374.toInt()
        val ropeHi = 0xFFE3CEA8.toInt()
        b.fillCircle(32f, 32f, 20f, INK)
        b.fillCircle(32f, 32f, 17f, ropeDark)
        b.fillCircle(32f, 32f, 14.5f, ropeMid)
        b.fillCircle(32f, 32f, 8.5f, INK)
        b.fillCircle(32f, 32f, 6.2f, 0)
        // Twisted diagonal strand highlights
        for (y in 18..44 step 6) {
            b.line(18f, y.toFloat(), 27f, (y - 3).toFloat(), 1.6f, ropeHi)
            b.line(37f, y.toFloat(), 46f, (y - 3).toFloat(), 1.6f, ropeDark)
        }
        b.line(42f, 44f, 52f, 53f, 5.5f, INK)
        b.line(42f, 44f, 52f, 53f, 3.0f, ropeMid)
    }

    private fun paintFabricPatch(b: ItemIconSprites.SpriteBuf) {
        val cloth = 0xFFD2C7B4.toInt()
        val clothShade = 0xFF9C9180.toInt()
        val accent = 0xFFE879A0.toInt()
        b.fillRoundRect(11f, 14f, 53f, 50f, 5f, INK)
        b.fillRoundRect(13f, 16f, 51f, 48f, 4f, clothShade)
        b.fillRoundRect(15f, 18f, 49f, 46f, 3f, cloth)
        // Contrasting stitched cross-patch
        b.fillRoundRect(22f, 24f, 42f, 42f, 3f, INK)
        b.fillRoundRect(24f, 26f, 40f, 40f, 2f, accent)
        for (x in 19..45 step 7) {
            b.line(x.toFloat(), 21f, (x + 3).toFloat(), 21f, 1.5f, INK)
            b.line(x.toFloat(), 45f, (x + 3).toFloat(), 45f, 1.5f, INK)
        }
    }

    private fun paintSewingKit(b: ItemIconSprites.SpriteBuf) {
        val spool = 0xFFD65A7C.toInt()
        val wood = 0xFF9F7A4F.toInt()
        // Spool of pink thread + steel needle
        b.fillRoundRect(15f, 17f, 41f, 24f, 3f, INK)
        b.fillRoundRect(15f, 42f, 41f, 49f, 3f, INK)
        b.fillRoundRect(18f, 22f, 38f, 44f, 2f, INK)
        b.fillRoundRect(20f, 24f, 36f, 42f, 1.5f, spool)
        b.fillRoundRect(17f, 19f, 39f, 23f, 2f, wood)
        b.fillRoundRect(17f, 43f, 39f, 47f, 2f, wood)
        for (sy in 28..39 step 4) b.line(21f, sy.toFloat(), 35f, (sy - 1).toFloat(), 1.3f, 0xFFF9A8D4.toInt())
        // Diagonal silver needle
        b.line(35f, 49f, 52f, 15f, 4.6f, INK)
        b.line(35f, 49f, 52f, 15f, 2.2f, STEEL_SPEC)
    }

    private fun paintRepairKit(b: ItemIconSprites.SpriteBuf) {
        // Olive canvas roll with brass clasp & stitched tools
        b.fillRoundRect(11f, 18f, 53f, 48f, 5f, INK)
        b.fillRoundRect(13f, 20f, 51f, 46f, 4f, OLIVE_DARK)
        b.fillRoundRect(15f, 22f, 49f, 44f, 3f, OLIVE_MID)
        b.fillRoundRect(11f, 18f, 53f, 31f, 4f, INK)
        b.fillRoundRect(13f, 20f, 51f, 29f, 3f, lerpColor(OLIVE_MID, STEEL_HI, 0.16f))
        b.fillRoundRect(28f, 26f, 36f, 37f, 2f, INK)
        b.fillRoundRect(30f, 28f, 34f, 35f, 1.5f, BRASS_MID)
        b.fillCircle(32f, 31.5f, 1.6f, BRASS_HI)
        b.line(22f, 13f, 22f, 22f, 3.0f, STEEL_HI)
        b.line(42f, 13f, 42f, 22f, 3.0f, 0xFFE879A0.toInt())
    }

    private fun paintBackpack(b: ItemIconSprites.SpriteBuf) {
        val packDark = 0xFF474E30.toInt()
        val packMid = 0xFF6B7748.toInt()
        val leather = 0xFF8C5E34.toInt()
        // Top handle & shoulder strap accents
        b.fillRoundRect(24f, 9f, 40f, 18f, 3f, INK)
        b.fillRoundRect(27f, 12f, 37f, 17f, 1.5f, 0)
        // Main olive pack body
        b.fillRoundRect(14f, 15f, 50f, 54f, 7f, INK)
        b.fillRoundRect(16f, 17f, 48f, 52f, 6f, packDark)
        b.fillRoundRect(18f, 19f, 46f, 50f, 5f, packMid)
        // Leather vertical straps
        b.fillRoundRect(21f, 17f, 26f, 52f, 1.5f, leather)
        b.fillRoundRect(38f, 17f, 43f, 52f, 1.5f, leather)
        // Front pocket & brass buckles
        b.fillRoundRect(19f, 34f, 45f, 49f, 3f, INK)
        b.fillRoundRect(21f, 36f, 43f, 47f, 2f, packDark)
        b.fillRoundRect(21f, 32f, 26f, 36f, 1f, BRASS_MID)
        b.fillRoundRect(38f, 32f, 43f, 36f, 1f, BRASS_MID)
    }

    private fun paintClothHood(b: ItemIconSprites.SpriteBuf) {
        val cDark = 0xFF474E3E.toInt()
        val cMid = 0xFF7B856E.toInt()
        val cHi = 0xFFA5B096.toInt()
        b.fillPoly(floatArrayOf(13f, 22f, 42f, 51f, 48f, 16f), floatArrayOf(47f, 15f, 15f, 47f, 52f, 52f), INK)
        b.fillPoly(floatArrayOf(16f, 24f, 40f, 48f, 45f, 19f), floatArrayOf(46f, 18f, 18f, 46f, 49f, 49f), cDark)
        b.fillPoly(floatArrayOf(18f, 25f, 39f, 45f, 42f, 21f), floatArrayOf(44f, 20f, 20f, 44f, 47f, 47f), cMid)
        // Inner dark hood opening
        b.fillCircle(32f, 35f, 10.5f, INK)
        b.fillCircle(32f, 36f, 8.2f, 0xFF1F242B.toInt())
        b.line(23f, 21f, 38f, 21f, 1.8f, cHi)
    }

    private fun paintPaddedVest(b: ItemIconSprites.SpriteBuf) {
        val vDark = 0xFF3E4630.toInt()
        val vMid = 0xFF6E7A56.toInt()
        val vHi = 0xFF97A47B.toInt()
        b.fillPoly(floatArrayOf(16f, 24f, 29f, 35f, 40f, 48f, 50f, 46f, 18f, 14f), floatArrayOf(14f, 14f, 22f, 22f, 14f, 14f, 28f, 52f, 52f, 28f), INK)
        b.fillPoly(floatArrayOf(18f, 24f, 29f, 35f, 40f, 46f, 47f, 44f, 20f, 17f), floatArrayOf(16f, 16f, 24f, 24f, 16f, 16f, 28f, 50f, 50f, 28f), vDark)
        b.fillPoly(floatArrayOf(20f, 24f, 29f, 35f, 40f, 44f, 45f, 42f, 22f, 19f), floatArrayOf(18f, 18f, 26f, 26f, 18f, 18f, 28f, 48f, 48f, 28f), vMid)
        // Quilted horizontal padding lines + center zipper
        for (y in 29..44 step 6) b.line(21f, y.toFloat(), 43f, y.toFloat(), 1.4f, vDark)
        b.line(32f, 26f, 32f, 49f, 2.2f, INK)
        b.line(22f, 19f, 26f, 19f, 1.4f, vHi)
    }

    private fun paintCargoPants(b: ItemIconSprites.SpriteBuf) {
        val pDark = 0xFF524634.toInt()
        val pMid = 0xFF8A795E.toInt()
        b.fillRoundRect(16f, 12f, 48f, 26f, 3f, INK)
        b.fillRoundRect(16f, 22f, 30f, 54f, 3f, INK)
        b.fillRoundRect(34f, 22f, 48f, 54f, 3f, INK)
        b.fillRoundRect(18f, 14f, 46f, 25f, 2f, pDark)
        b.fillRoundRect(18f, 23f, 28f, 52f, 2f, pMid)
        b.fillRoundRect(36f, 23f, 46f, 52f, 2f, pMid)
        // Side cargo pockets + brass belt buckle
        b.fillRoundRect(18f, 31f, 23f, 42f, 1.5f, pDark)
        b.fillRoundRect(41f, 31f, 46f, 42f, 1.5f, pDark)
        b.fillRoundRect(28f, 14f, 36f, 19f, 1f, BRASS_MID)
    }

    private fun paintCanvasBoots(b: ItemIconSprites.SpriteBuf) {
        val bDark = 0xFF3D2B1E.toInt()
        val bMid = 0xFF7A563C.toInt()
        val sole = 0xFF282F38.toInt()
        // Left & right staggered work boots
        for (ox in floatArrayOf(0f, 16f)) {
            val oy = if (ox > 0f) 4f else 0f
            b.fillRoundRect(11f + ox, 18f + oy, 26f + ox, 48f + oy, 3f, INK)
            b.fillRoundRect(11f + ox, 37f + oy, 35f + ox, 49f + oy, 4f, INK)
            b.fillRoundRect(13f + ox, 20f + oy, 24f + ox, 45f + oy, 2f, bDark)
            b.fillRoundRect(13f + ox, 39f + oy, 33f + ox, 45f + oy, 3f, bMid)
            b.fillRoundRect(12f + ox, 44f + oy, 34f + ox, 48f + oy, 2f, sole)
            b.line(18f + ox, 25f + oy, 24f + ox, 25f + oy, 1.4f, BRASS_MID)
            b.line(18f + ox, 30f + oy, 24f + ox, 30f + oy, 1.4f, BRASS_MID)
        }
    }

    private fun paintMurkyWater(b: ItemIconSprites.SpriteBuf) {
        val wDark = 0xFF3F4A34.toInt()
        val wMid = 0xFF6A7B56.toInt()
        val wHi = 0xFF9AA87D.toInt()
        b.fillRoundRect(25f, 10f, 39f, 19f, 2f, INK)
        b.fillRoundRect(27f, 12f, 37f, 18f, 1.5f, STEEL_MID)
        b.fillRoundRect(18f, 18f, 46f, 54f, 6f, INK)
        b.fillRoundRect(20f, 20f, 44f, 52f, 5f, wDark)
        b.fillRoundRect(22f, 29f, 42f, 50f, 4f, wMid)
        b.line(25f, 32f, 39f, 32f, 1.8f, wHi)
        b.fillCircle(28f, 40f, 2.2f, wHi)
        b.fillCircle(36f, 45f, 1.6f, wDark)
    }

    private fun paintHerbalTea(b: ItemIconSprites.SpriteBuf) {
        val mug = 0xFFD9B277.toInt()
        val mugDark = 0xFF8C6B3E.toInt()
        val tea = 0xFF6E994B.toInt()
        // Cup handle
        b.fillCircle(45f, 37f, 8.5f, INK)
        b.fillCircle(45f, 37f, 5.2f, 0)
        // Warm ceramic mug body
        b.fillRoundRect(14f, 22f, 44f, 52f, 5f, INK)
        b.fillRoundRect(16f, 24f, 42f, 50f, 4f, mugDark)
        b.fillRoundRect(18f, 26f, 40f, 48f, 3f, mug)
        // Steeping green tea surface + steam curls
        b.fillRoundRect(19f, 25f, 39f, 31f, 2f, tea)
        b.line(24f, 18f, 26f, 10f, 2.0f, 0xFFE2E8F0.toInt())
        b.line(33f, 18f, 31f, 11f, 2.0f, 0xFFE2E8F0.toInt())
    }

    private fun paintCookedRation(b: ItemIconSprites.SpriteBuf) {
        val tinDark = 0xFF3E454E.toInt()
        val tinMid = 0xFF6E7782.toInt()
        val meal = 0xFFC98B44.toInt()
        val sear = 0xFF6E441E.toInt()
        val herb = 0xFF6E994B.toInt()
        // Camp mess tin holding hot roasted ration
        b.fillRoundRect(10f, 24f, 54f, 50f, 6f, INK)
        b.fillRoundRect(12f, 26f, 52f, 48f, 5f, tinDark)
        b.fillRoundRect(14f, 28f, 50f, 46f, 4f, tinMid)
        b.fillRoundRect(16f, 28f, 48f, 43f, 4f, meal)
        b.fillRoundRect(19f, 31f, 34f, 40f, 3f, sear)
        b.fillCircle(41f, 35f, 4.0f, herb)
        b.fillCircle(39f, 34f, 1.8f, 0xFF9CD175.toInt())
        b.line(22f, 20f, 24f, 12f, 1.8f, 0xFFE2E8F0.toInt())
        b.line(36f, 20f, 34f, 13f, 1.8f, 0xFFE2E8F0.toInt())
    }

    private fun paintBerryJam(b: ItemIconSprites.SpriteBuf) {
        val glass = 0xFFE6D5B8.toInt()
        val jamDark = 0xFF6B1839.toInt()
        val jamMid = 0xFFA22C57.toInt()
        val jamHi = 0xFFE56B94.toInt()
        b.fillRoundRect(20f, 12f, 44f, 21f, 3f, INK)
        b.fillRoundRect(22f, 14f, 42f, 20f, 2f, BRASS_MID)
        b.fillRoundRect(16f, 20f, 48f, 54f, 6f, INK)
        b.fillRoundRect(18f, 22f, 46f, 52f, 5f, jamDark)
        b.fillRoundRect(20f, 24f, 44f, 50f, 4f, jamMid)
        // Label band
        b.fillRoundRect(20f, 33f, 44f, 44f, 1f, glass)
        b.fillCircle(32f, 38.5f, 3.0f, jamMid)
        b.line(23f, 27f, 39f, 27f, 1.6f, jamHi)
    }

    private fun paintPickledHerbs(b: ItemIconSprites.SpriteBuf) {
        val jar = 0xFFD9E6DD.toInt()
        val brine = 0xFF5D9468.toInt()
        val leafDark = 0xFF2D5434.toInt()
        b.fillRoundRect(20f, 12f, 44f, 21f, 3f, INK)
        b.fillRoundRect(22f, 14f, 42f, 20f, 2f, STEEL_HI)
        b.fillRoundRect(16f, 20f, 48f, 54f, 6f, INK)
        b.fillRoundRect(18f, 22f, 46f, 52f, 5f, leafDark)
        b.fillRoundRect(20f, 24f, 44f, 50f, 4f, brine)
        b.line(26f, 46f, 36f, 29f, 3.2f, leafDark)
        b.line(38f, 46f, 29f, 31f, 2.8f, 0xFF9CD175.toInt())
        b.line(22f, 26f, 22f, 46f, 1.6f, jar)
    }

    private fun paintCannedStew(b: ItemIconSprites.SpriteBuf) {
        val label = 0xFFB85A34.toInt()
        val labelHi = 0xFFE58C5A.toInt()
        b.fillRoundRect(16f, 14f, 48f, 52f, 4f, INK)
        b.fillRoundRect(18f, 16f, 46f, 50f, 3f, STEEL_MID)
        b.fillRoundRect(18f, 23f, 46f, 43f, 1f, label)
        b.fillRoundRect(19f, 16f, 45f, 21f, 2f, STEEL_HI)
        b.fillRoundRect(19f, 45f, 45f, 50f, 2f, STEEL_MID)
        b.fillCircle(32f, 33f, 7.2f, 0xFF4A2212.toInt())
        b.fillCircle(32f, 33f, 5.2f, labelHi)
        b.fillCircle(30f, 32f, 1.8f, 0xFFFDE68A.toInt())
    }

    private fun paintCampfireIcon(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF3E2918.toInt()
        val woodMid = 0xFF6B4728.toInt()
        b.line(32f, 42f, 32f, 13f, 16f, INK)
        b.line(22f, 42f, 25f, 24f, 10f, INK)
        b.line(42f, 42f, 39f, 23f, 10f, INK)
        b.line(32f, 42f, 32f, 15f, 12.2f, 0xFFD9531E.toInt())
        b.line(23f, 42f, 25f, 25f, 7.2f, 0xFFD9531E.toInt())
        b.line(41f, 42f, 39f, 24f, 7.2f, 0xFFD9531E.toInt())
        b.line(32f, 43f, 32f, 22f, 8.2f, 0xFFF59E0B.toInt())
        b.fillCircle(32f, 38f, 5.6f, 0xFFFDE68A.toInt())
        // Crossed logs
        b.line(12f, 50f, 52f, 41f, 8.6f, INK)
        b.line(12f, 41f, 52f, 50f, 8.6f, INK)
        b.line(14f, 49f, 50f, 42f, 5.0f, woodDark)
        b.line(14f, 42f, 50f, 49f, 5.0f, woodMid)
    }

    private fun paintCombatKnife(b: ItemIconSprites.SpriteBuf) {
        // Dark-inked diagonal combat knife with olive ribbed handle, brass crossguard, and clipped steel blade
        b.line(14f, 50f, 29f, 35f, 11.2f, INK)
        b.line(15f, 49f, 28f, 36f, 7.6f, OLIVE_DARK)
        b.line(16f, 48f, 27f, 37f, 4.4f, OLIVE_MID)
        // Crossguard
        b.line(23f, 29f, 35f, 41f, 8.0f, INK)
        b.line(24f, 30f, 34f, 40f, 4.6f, BRASS_MID)
        // Steel blade
        b.line(28f, 35f, 50f, 13f, 11.8f, INK)
        b.line(29f, 34f, 49f, 14f, 8.0f, STEEL_MID)
        b.line(31f, 31f, 48f, 14f, 3.6f, STEEL_HI)
        b.line(34f, 27f, 46f, 15f, 1.8f, STEEL_SPEC)
        // Pommel cap
        b.fillCircle(14f, 50f, 4.2f, INK)
        b.fillCircle(14f, 50f, 2.6f, BRASS_MID)
    }

    private fun paintSpear(b: ItemIconSprites.SpriteBuf) {
        val woodDark = 0xFF4D341E.toInt()
        val woodMid = 0xFF8C6239.toInt()
        // Long diagonal hardwood shaft
        b.line(11f, 53f, 43f, 21f, 8.2f, INK)
        b.line(12f, 52f, 42f, 22f, 5.0f, woodDark)
        b.line(12f, 51f, 41f, 22f, 2.6f, woodMid)
        // Cordage collar wrap
        b.line(37f, 21f, 43f, 27f, 6.2f, INK)
        b.line(38f, 22f, 42f, 26f, 3.6f, BRASS_DARK)
        // Broad leaf-shaped steel spearhead
        b.line(41f, 23f, 54f, 10f, 12.6f, INK)
        b.line(41f, 23f, 53f, 11f, 8.6f, STEEL_MID)
        b.line(42f, 22f, 53f, 11f, 4.0f, STEEL_HI)
        b.line(45f, 18f, 52f, 11f, 1.8f, STEEL_SPEC)
    }

    private fun paintSmg(b: ItemIconSprites.SpriteBuf) {
        // Compact dark-steel SMG silhouette with folding stock, foregrip, and vertical magazine
        // Stock
        b.line(8f, 27f, 20f, 27f, 6.6f, INK)
        b.line(9f, 27f, 19f, 27f, 3.8f, STEEL_MID)
        // Main upper receiver & perforated barrel shroud
        b.fillRoundRect(16f, 20f, 47f, 33f, 4f, INK)
        b.fillRoundRect(18f, 22f, 45f, 31f, 3f, STEEL_MID)
        b.fillRoundRect(19f, 22f, 44f, 26f, 2f, STEEL_HI)
        // Brass charging handle / ejector port
        b.fillRoundRect(27f, 24f, 35f, 28f, 1f, BRASS_MID)
        // Barrel tip
        b.fillRoundRect(46f, 23f, 56f, 30f, 2f, INK)
        b.fillRoundRect(47f, 25f, 54f, 28f, 1f, BRASS_HI)
        // Rear pistol grip
        b.line(23f, 31f, 19f, 45f, 8.8f, INK)
        b.line(23f, 31f, 19f, 44f, 5.4f, OLIVE_DARK)
        // Extended straight 9mm magazine
        b.line(35f, 31f, 37f, 50f, 9.2f, INK)
        b.line(35f, 32f, 37f, 49f, 5.6f, BRASS_DARK)
        b.line(34f, 32f, 36f, 48f, 2.2f, BRASS_MID)
        // Top sight
        b.fillRoundRect(21f, 17f, 27f, 22f, 1f, INK)
        b.fillRoundRect(42f, 16f, 46f, 22f, 1f, INK)
    }

    private fun paintGrenadeLauncher(b: ItemIconSprites.SpriteBuf) {
        // Chunky olive rotary/tube 40mm grenade launcher with wide barrel and brass drum
        // Buttstock
        b.line(8f, 35f, 22f, 31f, 10.6f, INK)
        b.line(9f, 35f, 21f, 31f, 7.0f, OLIVE_DARK)
        // Heavy rotary drum cylinder
        b.fillCircle(31f, 33f, 11.4f, INK)
        b.fillCircle(31f, 33f, 9.2f, BRASS_DARK)
        b.fillCircle(31f, 32f, 7.0f, BRASS_MID)
        b.fillCircle(28f, 29f, 2.6f, BRASS_HI)
        // Wide stubby 40mm barrel
        b.fillRoundRect(34f, 21f, 56f, 34f, 4f, INK)
        b.fillRoundRect(36f, 23f, 54f, 32f, 3f, OLIVE_MID)
        b.fillRoundRect(37f, 23f, 53f, 27f, 2f, STEEL_HI)
        // Muzzle rim & orange ordnance stripe
        b.fillRoundRect(51f, 22f, 56f, 33f, 2f, INK)
        b.fillRoundRect(52f, 23f, 54f, 32f, 1f, BRASS_MID)
        b.line(44f, 23f, 44f, 32f, 2.4f, 0xFFF59E0B.toInt())
        // Pistol grip & foregrip
        b.line(23f, 37f, 19f, 50f, 8.6f, INK)
        b.line(23f, 37f, 19f, 49f, 5.2f, STEEL_MID)
        b.line(43f, 33f, 44f, 46f, 7.8f, INK)
        b.line(43f, 33f, 44f, 45f, 4.4f, OLIVE_DARK)
    }

    private fun paintGrenade40mm(b: ItemIconSprites.SpriteBuf) {
        // Fat brass casing + olive body + glowing solar-gold warhead nosecone
        b.fillRoundRect(19f, 13f, 45f, 52f, 10f, INK)
        // Nosecone
        b.fillRoundRect(22f, 15f, 42f, 30f, 9f, 0xFFC27803.toInt())
        b.fillRoundRect(23f, 16f, 39f, 25f, 8f, 0xFFF59E0B.toInt())
        b.line(26f, 19f, 30f, 25f, 2.4f, 0xFFFDE68A.toInt())
        // Body band
        b.fillRoundRect(21f, 29f, 43f, 38f, 2f, OLIVE_MID)
        // Brass cartridge casing
        b.fillRoundRect(21f, 38f, 43f, 50f, 3f, BRASS_DARK)
        b.fillRoundRect(22f, 38f, 37f, 48f, 2f, BRASS_MID)
        b.line(24f, 40f, 24f, 47f, 2.0f, BRASS_HI)
        // Rim
        b.fillRoundRect(18f, 48f, 46f, 53f, 2f, INK)
        b.fillRoundRect(20f, 49f, 44f, 51f, 1f, BRASS_HI)
    }

    private fun paintComputerTerminalIcon(b: ItemIconSprites.SpriteBuf) {
        // Steel chassis with glowing Void Emerald CRT monitor & compact angled keyboard
        b.fillRoundRect(12f, 12f, 52f, 52f, 5f, INK)
        b.fillRoundRect(14f, 14f, 50f, 50f, 4f, STEEL_MID)
        b.fillRoundRect(15f, 14f, 49f, 20f, 3f, STEEL_HI)
        // Bezel & glowing screen
        b.fillRoundRect(18f, 18f, 46f, 37f, 3f, INK)
        b.fillRoundRect(20f, 20f, 44f, 35f, 2f, 0xFF064E3B.toInt())
        b.fillRoundRect(21f, 21f, 43f, 34f, 2f, 0xFF10B981.toInt())
        // Crisp terminal scan prompt lines
        b.line(24f, 25f, 36f, 25f, 2.0f, 0xFFD1FAE5.toInt())
        b.line(24f, 29f, 40f, 29f, 2.0f, 0xFFA7F3D0.toInt())
        b.fillRoundRect(24f, 32f, 29f, 33f, 0.5f, 0xFFECFDF5.toInt())
        // Keyboard deck & LED indicator
        b.fillRoundRect(17f, 40f, 47f, 48f, 2f, INK)
        b.fillRoundRect(19f, 42f, 41f, 46f, 1f, 0xFF94A3B8.toInt())
        b.fillCircle(44f, 44f, 1.8f, 0xFFF59E0B.toInt())
    }

    private fun paintSplint(b: ItemIconSprites.SpriteBuf, makeshift: Boolean) {
        val boardDark = if (makeshift) 0xFF5E4326.toInt() else 0xFF475569.toInt()
        val boardMid = if (makeshift) 0xFF9F7A4F.toInt() else 0xFFCBD5E1.toInt()
        val boardHi = if (makeshift) 0xFFC9A679.toInt() else 0xFFF1F5F9.toInt()
        val strapDark = if (makeshift) 0xFF7D7466.toInt() else 0xFF0284C7.toInt()
        val strapMid = if (makeshift) 0xFFD2C7B4.toInt() else 0xFF38BDF8.toInt()
        // Twin parallel rigid braces held by two diagonal wraps
        b.fillPoly(floatArrayOf(11f, 40f, 48f, 19f), floatArrayOf(41f, 12f, 20f, 49f), INK)
        b.fillPoly(floatArrayOf(14f, 40f, 45f, 19f), floatArrayOf(41f, 15f, 20f, 46f), boardMid)
        b.line(18f, 40f, 41f, 17f, 1.8f, boardHi)
        b.fillPoly(floatArrayOf(19f, 48f, 55f, 26f), floatArrayOf(47f, 18f, 25f, 54f), INK)
        b.fillPoly(floatArrayOf(22f, 48f, 52f, 26f), floatArrayOf(47f, 21f, 25f, 51f), boardDark)
        b.line(25f, 46f, 48f, 23f, 1.6f, boardMid)
        // Two transverse binding straps
        b.line(22f, 26f, 36f, 40f, 6.4f, INK)
        b.line(22f, 26f, 36f, 40f, 3.8f, strapDark)
        b.line(22f, 25f, 35f, 38f, 1.6f, strapMid)
        b.line(31f, 17f, 45f, 31f, 6.4f, INK)
        b.line(31f, 17f, 45f, 31f, 3.8f, strapDark)
        b.line(31f, 16f, 44f, 29f, 1.6f, strapMid)
    }

    private fun paintPillBottle(
        b: ItemIconSprites.SpriteBuf,
        capColor: Int,
        labelColor: Int,
        accentColor: Int,
    ) {
        // Cel-shaded pharmacy amber/obsidian bottle with bold colored cap and cross label
        b.fillRoundRect(18f, 18f, 46f, 54f, 6f, INK)
        b.fillRoundRect(20f, 20f, 44f, 52f, 4f, 0xFF334155.toInt())
        b.fillRoundRect(21f, 21f, 34f, 51f, 3f, 0xFF475569.toInt())
        // Ribbed safety cap
        b.fillRoundRect(16f, 10f, 48f, 22f, 4f, INK)
        b.fillRoundRect(18f, 12f, 46f, 20f, 3f, capColor)
        b.fillRoundRect(20f, 13f, 38f, 16f, 2f, lerpColor(capColor, 0xFFFFFFFF.toInt(), 0.35f))
        // Crisp pharmacy wrap label with medical cross/pill stripe
        b.fillRoundRect(20f, 27f, 44f, 45f, 2f, labelColor)
        b.fillRoundRect(20f, 27f, 44f, 31f, 1f, accentColor)
        b.fillRoundRect(30f, 34f, 34f, 42f, 0.5f, accentColor)
        b.fillRoundRect(27f, 36.5f, 37f, 39.5f, 0.5f, accentColor)
        // Specular glass edge highlight
        b.line(23f, 22f, 23f, 49f, 1.6f, 0xFFE2E8F0.toInt())
    }

    private fun paintGlowstick(b: ItemIconSprites.SpriteBuf) {
        b.line(14f, 50f, 50f, 14f, 11.4f, INK)
        b.line(16f, 48f, 48f, 16f, 7.6f, 0xFF10B981.toInt())
        b.line(17f, 47f, 47f, 17f, 4.0f, 0xFF6EE7B7.toInt())
        b.line(20f, 43f, 44f, 19f, 1.6f, 0xFFECFDF5.toInt())
        // End cap & lanyard ring
        b.fillCircle(14f, 50f, 4.2f, INK)
        b.fillCircle(14f, 50f, 2.5f, STEEL_MID)
        b.fillCircle(50f, 14f, 4.2f, INK)
        b.fillCircle(50f, 14f, 2.5f, 0xFFA7F3D0.toInt())
    }

    private fun paintFoldedMap(
        b: ItemIconSprites.SpriteBuf,
        paperColor: Int,
        lineColor: Int,
        accentColor: Int,
    ) {
        val foldShadow = lerpColor(paperColor, INK, 0.25f)
        // Outer ink backing of tri-fold sheet
        b.fillPoly(floatArrayOf(9f, 24f, 40f, 55f, 55f, 40f, 24f, 9f), floatArrayOf(15f, 12f, 17f, 13f, 50f, 53f, 48f, 51f), INK)
        // Left & right panels bright, center crease slightly shaded
        b.fillRoundRect(11f, 15f, 24f, 49f, 1f, paperColor)
        b.fillRoundRect(24f, 16f, 40f, 50f, 1f, foldShadow)
        b.fillRoundRect(40f, 14f, 53f, 48f, 1f, paperColor)
        // Route vector lines & POI pin
        b.line(14f, 24f, 49f, 24f, 2.0f, lineColor)
        b.line(14f, 38f, 49f, 36f, 2.0f, lineColor)
        b.line(31f, 18f, 33f, 47f, 2.0f, accentColor)
        b.fillCircle(44f, 24f, 3.2f, accentColor)
        b.fillCircle(20f, 38f, 2.6f, accentColor)
    }
}
