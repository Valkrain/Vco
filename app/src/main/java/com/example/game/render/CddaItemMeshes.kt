package com.example.game.render

import com.example.game.core.CddaTileId
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.core.TileId

/**
 * Sculpted multi-part 3D voxel meshes for CDDA salvage, deconstruction, food, drink,
 * scouting, magazine, and melee/utility items. Delegates books/folders, serums, CBMs,
 * clothing/armor, and sculpted placeable devices/traps to [CddaGearAndTechMeshes].
 *
 * Uses the painted cel-shaded material tiles (TileId.MAT_*, TileId.*, CddaTileId.*) so
 * every dropped and held item matches the game's cohesive visual style.
 */
internal object CddaItemMeshes {
    fun hasCustomMesh(id: Int): Boolean =
        when (id) {
            ItemId.BROKEN_ELECTRONICS,
            ItemId.CIRCUIT_BOARD,
            ItemId.WILD_HERBS,
            ItemId.KINDLING,
            ItemId.TINDER_BUNDLE,
            ItemId.WILD_BERRIES,
            ItemId.STEEL_HARDWARE,
            ItemId.ENGINE_PART,
            ItemId.CHEMICAL_REAGENT,
            ItemId.REFINED_ALLOY,
            ItemId.CORDAGE,
            ItemId.FABRIC_PATCH,
            ItemId.LEATHER_PATCH,
            ItemId.KEVLAR_PLATE,
            ItemId.EMPTY_BOTTLE,
            ItemId.RAW_HIDE,
            ItemId.FAT_TALLOW,
            ItemId.ANIMAL_BONE,
            ItemId.SINEW,
            ItemId.LAMP_OIL,
            ItemId.DRIED_BERRIES,
            ItemId.COOKED_RATION,
            ItemId.BERRY_JAM,
            ItemId.PICKLED_HERBS,
            ItemId.CANNED_STEW,
            ItemId.SMOKED_RATION,
            ItemId.PRESERVED_MEAL,
            ItemId.METAL_CANTEEN,
            ItemId.WATER_JERRYCAN,
            ItemId.GLOWSTICK,
            ItemId.ROAD_MAP,
            ItemId.METRO_MAP,
            ItemId.LAB_BLUEPRINT,
            ItemId.MAG_9MM,
            ItemId.MAG_SMG,
            ItemId.MAG_RIFLE,
            ItemId.GUN_CLEANING_KIT,
            ItemId.PIKE,
            ItemId.SCREWDRIVER,
            ItemId.COOKING_POT,
            ItemId.SCRAP_AXE,
            ItemId.SCRAP_SHOVEL,
            ItemId.MOD_SUPPRESSOR,
            ItemId.MOD_REFLEX_SIGHT,
            ItemId.MOD_EXTENDED_MAG,
            ItemId.MOD_FOREGRIP,
            ItemId.MOD_COMPENSATOR,
            ItemId.MOD_WEAPON_LIGHT,
            ItemId.ANIMAL_HEART,
            ItemId.ANIMAL_LIVER,
            ItemId.ANIMAL_KIDNEY,
            ItemId.SIPHON_PUMP,
            ItemId.ITEM_FUEL_BARREL,
            ItemId.BRASS_CASING,
            ItemId.MOD_BRASS_CATCHER,
            ItemId.EARPLUGS,
            ItemId.AMMO_9MM_AP,
            ItemId.AMMO_9MM_HP,
            ItemId.RIFLE_ROUNDS_AP,
            ItemId.RIFLE_ROUNDS_HP,
            ItemId.SHOTGUN_SLUGS_AP,
            ItemId.SHOTGUN_HULL,
            ItemId.CHARCOAL_TABS,
            ItemId.ANTIPARASITIC_MEDS,
            ItemId.PISTOL_HOLSTER,
            ItemId.UTILITY_SHEATH,
            ItemId.MOLOTOV_COCKTAIL,
            ItemId.SMOKE_GRENADE,
            ItemId.WINDUP_NOISEMAKER,
            ItemId.C4_BREACHING_CHARGE,
            ItemId.SURVIVAL_LONGBOW,
            ItemId.COMPOUND_CROSSBOW,
            ItemId.WOOD_ARROW,
            ItemId.STEEL_BOLT,
            ItemId.GEIGER_COUNTER,
            ItemId.PRUSSIAN_BLUE,
            ItemId.POTASSIUM_IODIDE,
            ItemId.BOOK_MA_BRAWLING,
            ItemId.BOOK_MA_BOXING,
            ItemId.BOOK_MA_KRAV_MAGA,
            ItemId.BOOK_MA_ESKRIMA,
            ItemId.BOOK_MA_SWORDSMANSHIP,
            ItemId.WASHBOARD,
            ItemId.SOAP_BAR,
            ItemId.LIQUID_DETERGENT,
            ItemId.BREWED_COFFEE,
            ItemId.ENERGY_DRINK,
            ItemId.COMBAT_STIM_INJECTOR,
            ItemId.RUBBER_BOOTS,
            ItemId.INSULATED_GLOVES,
            ItemId.HAZMAT_SUIT,
            ItemId.BROADHEAD_ARROW,
            ItemId.FIRE_ARROW,
            ItemId.BROADHEAD_ARROWHEAD,
            ItemId.THROWING_KNIFE,
            ItemId.STEEL_JAVELIN,
            ItemId.CHARCOAL_FUEL,
            ItemId.STEEL_ARMOR_PLATE,
            ItemId.CHARCOAL_KILN_KIT,
            ItemId.MAKESHIFT_FORGE_KIT,
            ItemId.IRON_ANVIL_KIT,
            -> true
            else -> CddaGearAndTechMeshes.hasCustomMesh(id)
        }

    fun preferredGrip(id: Int): ViewmodelBuilder.GripStyle = when (id) {
        ItemId.PIKE,
        ItemId.SCREWDRIVER,
        ItemId.SCRAP_AXE,
        ItemId.SCRAP_SHOVEL,
        ItemId.GLOWSTICK,
        ItemId.ANIMAL_BONE,
        ItemId.SURVIVAL_LONGBOW,
        ItemId.COMPOUND_CROSSBOW,
        ItemId.WOOD_ARROW,
        ItemId.BROADHEAD_ARROW,
        ItemId.FIRE_ARROW,
        ItemId.THROWING_KNIFE,
        ItemId.STEEL_JAVELIN,
        ItemId.STEEL_BOLT,
        -> ViewmodelBuilder.GripStyle.SHAFT
        ItemId.CDDA_CAMPFIRE,
        ItemId.CDDA_SNARE_TRAP,
        ItemId.ITEM_BEAR_TRAP,
        ItemId.ITEM_NAILBOARD_TRAP,
        ItemId.ITEM_CALTROPS,
        ItemId.ITEM_TRIPWIRE_ALARM,
        ItemId.ITEM_SOLAR_PANEL,
        ItemId.ITEM_POWERED_WORKLIGHT,
        ItemId.ITEM_RAIN_FUNNEL,
        ItemId.ITEM_SMOKING_RACK,
        ItemId.ITEM_BUTCHER_RACK,
        ItemId.CHARCOAL_KILN_KIT,
        ItemId.MAKESHIFT_FORGE_KIT,
        ItemId.IRON_ANVIL_KIT,
        -> ViewmodelBuilder.GripStyle.BLOCK
        else -> ViewmodelBuilder.GripStyle.PALM
    }

    internal fun box(
        b: DynamicVoxelBatch,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        tile: Int, em: Float = 0f,
    ) {
        b.addBox(cx, cy, cz, sx, sy, sz, tile, tile, tile, emissive = em)
    }

    internal fun rbox(
        b: DynamicVoxelBatch,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        tile: Int, em: Float = 0f,
    ) {
        b.addTransformedBox(cx, cy, cz, sx, sy, sz, rx, ry, rz, tile, emissive = em)
    }

    fun draw(b: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float) {
        if (CddaGearAndTechMeshes.hasCustomMesh(def.id)) {
            CddaGearAndTechMeshes.draw(b, def, enchantGlow)
            return
        }
        val steel = TileId.MAT_WORN_STEEL
        val iron = TileId.MAT_FORGED_IRON
        val olive = TileId.MAT_OLIVE_DRAB
        val brass = TileId.MAT_BRASS
        val copper = TileId.MAT_BRUSHED_COPPER
        val crimson = TileId.MAT_CRIMSON_LACQUER
        val wood = TileId.MAT_TURNED_WOOD
        val leather = TileId.MAT_LEATHER_WRAP
        val burlap = TileId.MAT_WOVEN_BURLAP
        val ivory = TileId.SWATCH_WHITE
        val emerald = TileId.MAT_EMERALD_SHEEN
        val em = maxOf(enchantGlow, 0.06f)

        when (def.id) {
            // --- Salvage, Deconstruction & Butchery Resources ---
            ItemId.BROKEN_ELECTRONICS -> {
                // Cracked dark plastic casing exposing green board & snapped copper leads
                box(b, 0f, -0.02f, 0f, 0.28f, 0.09f, 0.22f, iron)
                rbox(b, -0.04f, 0.035f, 0.01f, 0.16f, 0.04f, 0.13f, 6f, -12f, 8f, emerald)
                rbox(b, 0.09f, 0.06f, 0.04f, 0.035f, 0.12f, 0.035f, 18f, 0f, -24f, copper)
                box(b, 0.06f, 0.045f, -0.04f, 0.07f, 0.05f, 0.07f, steel)
                rbox(b, -0.11f, 0.04f, 0.09f, 0.028f, 0.09f, 0.028f, 28f, 10f, 22f, brass)
            }
            ItemId.CIRCUIT_BOARD -> {
                // Emerald PCB slab with gold trace strips, black IC chip & capacitors
                box(b, 0f, 0f, 0f, 0.30f, 0.042f, 0.22f, emerald, em)
                box(b, -0.04f, 0.032f, 0f, 0.11f, 0.036f, 0.09f, iron)
                box(b, 0.08f, 0.045f, -0.04f, 0.048f, 0.065f, 0.048f, steel)
                box(b, 0.08f, 0.036f, 0.05f, 0.042f, 0.048f, 0.042f, copper)
                box(b, 0f, 0.024f, 0.085f, 0.22f, 0.016f, 0.026f, brass, 0.22f)
                box(b, -0.10f, 0.024f, -0.07f, 0.06f, 0.016f, 0.05f, brass, 0.22f)
            }
            ItemId.WILD_HERBS -> {
                // Tied bundle of medicinal green stems & leafy fronds
                rbox(b, -0.04f, 0.01f, 0f, 0.048f, 0.30f, 0.048f, 6f, 0f, 14f, TileId.OAK_LEAVES)
                rbox(b, 0.04f, 0.02f, 0.02f, 0.048f, 0.32f, 0.048f, -6f, 14f, -12f, emerald)
                rbox(b, 0f, 0.11f, -0.02f, 0.14f, 0.08f, 0.10f, 0f, 20f, 8f, TileId.OAK_LEAVES)
                box(b, 0f, -0.05f, 0f, 0.12f, 0.048f, 0.09f, burlap)
            }
            ItemId.KINDLING -> {
                // Crossed split dry twigs stacked for firestarting
                rbox(b, 0f, -0.03f, 0f, 0.34f, 0.052f, 0.052f, 0f, 16f, 8f, wood)
                rbox(b, 0f, 0.025f, 0.02f, 0.32f, 0.048f, 0.048f, 0f, -22f, -10f, leather)
                rbox(b, 0.02f, 0.07f, -0.02f, 0.28f, 0.044f, 0.044f, 8f, 4f, 14f, wood)
            }
            ItemId.TINDER_BUNDLE -> {
                // Fluffy tied dry bark & grass firestarter nest
                box(b, 0f, -0.01f, 0f, 0.24f, 0.16f, 0.22f, burlap)
                rbox(b, -0.04f, 0.05f, 0.02f, 0.18f, 0.07f, 0.16f, 12f, 24f, -10f, TileId.MAT_BURNISHED_GOLD)
                box(b, 0f, -0.01f, 0f, 0.25f, 0.042f, 0.23f, leather)
                rbox(b, 0.06f, 0.07f, -0.03f, 0.14f, 0.042f, 0.06f, 18f, -18f, 22f, wood)
            }
            ItemId.WILD_BERRIES -> {
                // Cluster of plump crimson/magenta berries on dark leaf sprig
                box(b, 0f, -0.06f, 0f, 0.18f, 0.04f, 0.14f, TileId.OAK_LEAVES)
                box(b, -0.055f, 0.02f, 0.02f, 0.095f, 0.095f, 0.095f, crimson)
                box(b, 0.055f, 0.01f, -0.02f, 0.092f, 0.092f, 0.092f, crimson)
                box(b, 0f, 0.075f, 0f, 0.088f, 0.088f, 0.088f, TileId.CORAL)
                rbox(b, 0.04f, 0.11f, 0.03f, 0.08f, 0.03f, 0.05f, 0f, 22f, -16f, TileId.OAK_LEAVES)
            }
            ItemId.STEEL_HARDWARE -> {
                // Hex bolts, thick steel washer ring & nut cluster
                box(b, -0.06f, -0.01f, 0f, 0.055f, 0.22f, 0.055f, steel, em)
                box(b, -0.06f, 0.11f, 0f, 0.11f, 0.055f, 0.11f, iron, em)
                box(b, 0.08f, -0.02f, 0.02f, 0.11f, 0.06f, 0.11f, steel, em)
                box(b, 0.06f, -0.06f, -0.07f, 0.13f, 0.038f, 0.13f, iron)
            }
            ItemId.ENGINE_PART -> {
                // Heavy steel piston/gear assembly with copper coil & brass bushing
                box(b, 0f, -0.02f, 0f, 0.24f, 0.22f, 0.20f, iron, em)
                box(b, 0f, 0.10f, 0f, 0.16f, 0.09f, 0.16f, steel, em)
                box(b, -0.14f, -0.02f, 0f, 0.07f, 0.12f, 0.12f, copper)
                box(b, 0.14f, -0.02f, 0f, 0.07f, 0.12f, 0.12f, brass)
                box(b, 0f, -0.02f, 0.115f, 0.11f, 0.11f, 0.035f, steel)
            }
            ItemId.CHEMICAL_REAGENT -> {
                // Lab Erlenmeyer-style glass bottle filled with glowing teal reagent
                box(b, 0f, -0.08f, 0f, 0.22f, 0.14f, 0.22f, TileId.SWATCH_TIDE, 0.42f)
                box(b, 0f, 0.04f, 0f, 0.15f, 0.11f, 0.15f, TileId.MAT_EMERALD_SHEEN, 0.35f)
                box(b, 0f, 0.14f, 0f, 0.082f, 0.11f, 0.082f, ivory)
                box(b, 0f, 0.21f, 0f, 0.096f, 0.045f, 0.096f, leather)
                box(b, 0f, -0.07f, 0.115f, 0.11f, 0.065f, 0.014f, ivory)
            }
            ItemId.REFINED_ALLOY -> {
                // Sleek chamfered aerospace-grade brushed titanium ingot bar
                box(b, 0f, -0.02f, 0f, 0.30f, 0.11f, 0.17f, steel, maxOf(em, 0.16f))
                box(b, 0f, 0.045f, 0f, 0.25f, 0.05f, 0.13f, TileId.MAT_DIAMOND_CRYSTAL, 0.28f)
                box(b, -0.08f, 0.05f, 0f, 0.04f, 0.06f, 0.15f, brass)
                box(b, 0.08f, 0.05f, 0f, 0.04f, 0.06f, 0.15f, brass)
            }
            ItemId.CORDAGE -> {
                // Coiled braided hemp rope bundle tied at center
                box(b, 0f, -0.05f, 0f, 0.26f, 0.065f, 0.22f, burlap)
                box(b, 0f, 0.02f, 0f, 0.24f, 0.065f, 0.20f, TileId.MAT_TURNED_WOOD)
                box(b, 0f, 0.085f, 0f, 0.20f, 0.055f, 0.16f, burlap)
                box(b, 0f, 0.01f, 0f, 0.075f, 0.18f, 0.23f, leather)
            }
            ItemId.FABRIC_PATCH -> {
                // Folded square textile swatch with pink/cream stitched border
                rbox(b, 0f, 0f, 0f, 0.26f, 0.052f, 0.22f, 8f, 12f, -6f, TileId.CHERRY_LEAVES)
                rbox(b, 0.01f, 0.03f, -0.01f, 0.20f, 0.026f, 0.16f, 8f, 12f, -6f, burlap)
                box(b, 0f, 0.04f, 0f, 0.04f, 0.02f, 0.12f, crimson)
            }
            ItemId.LEATHER_PATCH -> {
                // Heavy stitched brown cowhide repair patch with brass rivet corners
                rbox(b, 0f, 0f, 0f, 0.27f, 0.055f, 0.21f, 6f, -10f, 5f, leather)
                box(b, -0.09f, 0.032f, 0.07f, 0.028f, 0.02f, 0.028f, brass)
                box(b, 0.09f, 0.032f, -0.07f, 0.028f, 0.02f, 0.028f, brass)
                box(b, 0f, 0.032f, 0f, 0.16f, 0.018f, 0.024f, burlap)
            }
            ItemId.KEVLAR_PLATE -> {
                // Hexagonal ballistic armor insert plate with clipped top corners
                box(b, 0f, -0.02f, 0f, 0.25f, 0.28f, 0.058f, iron, em)
                box(b, 0f, 0.13f, 0f, 0.16f, 0.06f, 0.058f, iron, em)
                box(b, 0f, 0f, 0.032f, 0.19f, 0.20f, 0.016f, steel)
                box(b, 0f, 0.06f, 0.04f, 0.14f, 0.028f, 0.012f, TileId.SWATCH_GOLD, 0.20f)
            }
            ItemId.EMPTY_BOTTLE -> {
                // Translucent-styled clear cyan-tinted glass bottle with narrow neck
                box(b, 0f, -0.05f, 0f, 0.15f, 0.23f, 0.15f, TileId.SWATCH_TIDE, 0.15f)
                box(b, 0f, 0.10f, 0f, 0.10f, 0.07f, 0.10f, TileId.SWATCH_TIDE, 0.18f)
                box(b, 0f, 0.17f, 0f, 0.075f, 0.08f, 0.075f, ivory, 0.10f)
            }
            ItemId.RAW_HIDE -> {
                // Rolled/draped raw animal pelt with lighter tan trim
                rbox(b, 0f, -0.01f, 0f, 0.30f, 0.08f, 0.24f, 10f, 8f, -12f, leather)
                rbox(b, 0.02f, 0.045f, -0.02f, 0.24f, 0.05f, 0.18f, 10f, 8f, -12f, wood)
                box(b, -0.08f, 0.055f, 0.05f, 0.12f, 0.04f, 0.09f, burlap)
            }
            ItemId.FAT_TALLOW -> {
                // Golden-cream wax/tallow chunk wrapped partly in butcher paper
                box(b, 0f, -0.02f, 0f, 0.22f, 0.15f, 0.18f, TileId.SWATCH_GOLD, 0.12f)
                box(b, 0.02f, 0.05f, -0.01f, 0.16f, 0.08f, 0.13f, ivory, 0.06f)
                box(b, 0f, -0.08f, 0f, 0.24f, 0.045f, 0.20f, burlap)
            }
            ItemId.ANIMAL_BONE -> {
                // Clean sculpted femur bone with twin rounded epiphyses
                box(b, 0f, 0f, 0f, 0.068f, 0.38f, 0.068f, ivory, 0.04f)
                box(b, -0.04f, 0.20f, 0f, 0.08f, 0.08f, 0.08f, TileId.CALCITE)
                box(b, 0.04f, 0.20f, 0f, 0.08f, 0.08f, 0.08f, TileId.CALCITE)
                box(b, -0.04f, -0.20f, 0f, 0.08f, 0.08f, 0.08f, TileId.CALCITE)
                box(b, 0.04f, -0.20f, 0f, 0.08f, 0.08f, 0.08f, TileId.CALCITE)
            }
            ItemId.SINEW -> {
                // Twisted pale-tan fibrous tendon strands bound together
                rbox(b, 0f, 0f, 0f, 0.28f, 0.055f, 0.075f, 0f, 18f, 14f, TileId.MAT_CEL_SKIN)
                rbox(b, 0f, 0.025f, 0.03f, 0.26f, 0.048f, 0.068f, 8f, -14f, -12f, burlap)
                box(b, 0f, 0.01f, 0.01f, 0.065f, 0.095f, 0.12f, leather)
            }
            ItemId.LAMP_OIL -> {
                // Amber fuel flask with dark metal cap & glowing golden oil level
                box(b, 0f, -0.03f, 0f, 0.17f, 0.25f, 0.15f, TileId.SWATCH_GOLD, 0.28f)
                box(b, 0f, -0.03f, 0f, 0.18f, 0.09f, 0.16f, copper)
                box(b, 0f, 0.13f, 0f, 0.09f, 0.08f, 0.09f, steel)
                box(b, 0.105f, 0.02f, 0f, 0.048f, 0.13f, 0.042f, iron)
            }

            // --- Food, Drink & Preservation ---
            ItemId.DRIED_BERRIES -> {
                // Burlap ration pouch overflowing with dark dried berries
                box(b, 0f, -0.03f, 0f, 0.22f, 0.19f, 0.13f, burlap)
                box(b, -0.05f, 0.08f, 0f, 0.075f, 0.065f, 0.075f, crimson)
                box(b, 0.04f, 0.08f, 0.01f, 0.072f, 0.062f, 0.072f, TileId.MAT_CRIMSON_LACQUER)
                box(b, 0f, -0.03f, 0.072f, 0.12f, 0.07f, 0.014f, crimson)
            }
            ItemId.COOKED_RATION, ItemId.SMOKED_RATION -> {
                val meat = if (def.id == ItemId.SMOKED_RATION) leather else copper
                // Seared wrapped field ration slab on olive foil wrapper
                box(b, 0f, -0.05f, 0f, 0.28f, 0.045f, 0.20f, olive)
                box(b, 0f, 0.015f, 0f, 0.23f, 0.095f, 0.16f, meat)
                box(b, -0.05f, 0.068f, 0f, 0.04f, 0.018f, 0.165f, iron)
                box(b, 0.05f, 0.068f, 0f, 0.04f, 0.018f, 0.165f, iron)
            }
            ItemId.BERRY_JAM, ItemId.PICKLED_HERBS, ItemId.PRESERVED_MEAL -> {
                val filling = when (def.id) {
                    ItemId.BERRY_JAM -> crimson
                    ItemId.PICKLED_HERBS -> emerald
                    else -> TileId.SWATCH_GOLD
                }
                // Mason jar with bright preserve filling, cream label & brass lid
                box(b, 0f, -0.03f, 0f, 0.18f, 0.23f, 0.18f, filling, 0.14f)
                box(b, 0f, -0.02f, 0.095f, 0.12f, 0.09f, 0.014f, ivory)
                box(b, 0f, 0.11f, 0f, 0.165f, 0.055f, 0.165f, brass)
                box(b, 0f, 0.145f, 0f, 0.14f, 0.025f, 0.14f, burlap)
            }
            ItemId.CANNED_STEW -> {
                // Wide steel soup can with warm crimson-copper stew label
                box(b, 0f, 0f, 0f, 0.22f, 0.23f, 0.22f, steel)
                box(b, 0f, 0f, 0f, 0.23f, 0.13f, 0.23f, copper)
                box(b, 0f, 0.01f, 0.118f, 0.13f, 0.065f, 0.014f, ivory)
                box(b, 0f, 0.12f, 0f, 0.20f, 0.022f, 0.20f, brass)
            }
            ItemId.METAL_CANTEEN -> {
                // Rounded olive/steel military hip canteen with chained cap
                box(b, 0f, -0.02f, 0f, 0.24f, 0.26f, 0.13f, steel)
                box(b, 0f, -0.07f, 0f, 0.252f, 0.14f, 0.142f, olive)
                box(b, 0f, 0.135f, 0f, 0.085f, 0.07f, 0.085f, brass)
                box(b, 0.07f, 0.12f, 0f, 0.035f, 0.06f, 0.035f, steel)
            }
            ItemId.WATER_JERRYCAN -> {
                // Heavy blue Expedition 20L water jerrycan with molded ribs & top handle
                box(b, 0f, -0.02f, 0f, 0.24f, 0.30f, 0.17f, TileId.SWATCH_TIDE)
                box(b, 0f, -0.02f, 0.088f, 0.18f, 0.18f, 0.018f, TileId.MAT_TUNIC_CUFF)
                box(b, 0f, 0.16f, -0.02f, 0.18f, 0.055f, 0.055f, iron)
                box(b, 0.07f, 0.155f, 0.045f, 0.07f, 0.065f, 0.07f, ivory)
            }

            // --- Scouting, Lighting, Magazines & Melee/Utility ---
            ItemId.GLOWSTICK -> {
                // Bright glowing green chemical light stick with dark end-cap & lanyard hook
                box(b, 0f, 0.02f, 0f, 0.082f, 0.38f, 0.082f, TileId.SWATCH_GLOW_GREEN, 0.96f)
                box(b, 0f, -0.19f, 0f, 0.095f, 0.065f, 0.095f, iron)
                box(b, 0f, 0.22f, 0f, 0.095f, 0.045f, 0.095f, TileId.SWATCH_GLOW_GREEN, 1.0f)
                box(b, 0f, -0.24f, 0f, 0.045f, 0.045f, 0.028f, steel)
            }
            ItemId.ROAD_MAP, ItemId.METRO_MAP, ItemId.LAB_BLUEPRINT -> {
                val baseTile = when (def.id) {
                    ItemId.ROAD_MAP -> burlap
                    ItemId.METRO_MAP -> ivory
                    else -> TileId.MAT_TUNIC_CUFF
                }
                val inkTile = when (def.id) {
                    ItemId.ROAD_MAP -> TileId.SWATCH_TIDE
                    ItemId.METRO_MAP -> TileId.SWATCH_GOLD
                    else -> TileId.SWATCH_DIAMOND
                }
                // Tri-fold map sheet with visible colored route/blueprint lines
                box(b, -0.10f, 0f, 0.01f, 0.11f, 0.26f, 0.022f, baseTile)
                box(b, 0f, 0f, -0.01f, 0.11f, 0.26f, 0.022f, baseTile)
                box(b, 0.10f, 0f, 0.01f, 0.11f, 0.26f, 0.022f, baseTile)
                box(b, -0.02f, 0.02f, 0.024f, 0.22f, 0.032f, 0.012f, inkTile, if (def.id == ItemId.LAB_BLUEPRINT) 0.55f else 0.12f)
                box(b, 0.04f, -0.04f, 0.024f, 0.032f, 0.16f, 0.012f, crimson, 0.18f)
            }
            ItemId.MAG_9MM, ItemId.MAG_SMG, ItemId.MAG_RIFLE -> {
                val body = if (def.id == ItemId.MAG_RIFLE) olive else iron
                val h = when (def.id) {
                    ItemId.MAG_SMG -> 0.34f
                    ItemId.MAG_RIFLE -> 0.30f
                    else -> 0.24f
                }
                val tilt = if (def.id == ItemId.MAG_RIFLE) -14f else -6f
                rbox(b, 0f, -0.01f, 0f, 0.072f, h, 0.115f, tilt, 0f, 0f, body, em)
                box(b, 0f, -h * 0.5f - 0.01f, 0.015f, 0.088f, 0.036f, 0.135f, steel)
                box(b, 0f, h * 0.5f, -0.01f, 0.056f, 0.048f, 0.088f, brass, 0.20f)
            }
            ItemId.GUN_CLEANING_KIT -> {
                // Dark tactical canvas zip case with brass cleaning rod & oil vial
                box(b, 0f, -0.02f, 0f, 0.28f, 0.20f, 0.095f, iron)
                box(b, 0f, 0.02f, 0.054f, 0.24f, 0.038f, 0.014f, TileId.SWATCH_GOLD)
                box(b, -0.06f, 0.10f, 0f, 0.026f, 0.14f, 0.026f, brass)
                box(b, 0.06f, 0.095f, 0f, 0.07f, 0.09f, 0.07f, olive)
            }
            ItemId.PIKE -> {
                // Extra-long reinforced steel spear-pike with flanged collar & diamond point
                box(b, 0f, -0.14f, 0f, 0.052f, 0.88f, 0.052f, wood)
                box(b, 0f, 0.26f, 0f, 0.078f, 0.09f, 0.078f, iron)
                box(b, 0f, 0.30f, 0f, 0.14f, 0.035f, 0.055f, brass)
                box(b, 0f, 0.45f, 0f, 0.032f, 0.28f, 0.115f, TileId.MAT_DIAMOND_CRYSTAL, maxOf(em, 0.22f))
                rbox(b, 0f, 0.59f, 0f, 0.028f, 0.11f, 0.08f, 45f, 0f, 0f, steel, em)
            }
            ItemId.SCREWDRIVER -> {
                // High-vis amber insulated handle + chrome steel shaft + flat tip
                box(b, 0f, -0.13f, 0f, 0.092f, 0.22f, 0.092f, TileId.SWATCH_GOLD)
                box(b, 0f, -0.015f, 0f, 0.076f, 0.042f, 0.076f, iron)
                box(b, 0f, 0.16f, 0f, 0.034f, 0.32f, 0.034f, steel, em)
                box(b, 0f, 0.325f, 0f, 0.048f, 0.035f, 0.018f, iron)
            }
            ItemId.COOKING_POT -> {
                // Heavy steel camping stew pot with twin loop handles & dark interior
                box(b, 0f, -0.04f, 0f, 0.28f, 0.21f, 0.28f, steel)
                box(b, 0f, 0.068f, 0f, 0.23f, 0.022f, 0.23f, iron)
                box(b, -0.165f, 0.01f, 0f, 0.06f, 0.06f, 0.11f, iron)
                box(b, 0.165f, 0.01f, 0f, 0.06f, 0.06f, 0.11f, iron)
                box(b, 0f, 0.078f, 0f, 0.295f, 0.024f, 0.295f, brass)
            }
            ItemId.SCRAP_AXE -> {
                // Salvaged rebar/wood handle + duct-taped jagged scrap steel blade
                box(b, 0f, -0.08f, 0f, 0.068f, 0.54f, 0.068f, wood)
                box(b, 0f, 0.16f, 0f, 0.105f, 0.12f, 0.105f, iron)
                box(b, 0.10f, 0.16f, 0f, 0.15f, 0.21f, 0.065f, steel, em)
                rbox(b, 0.19f, 0.16f, 0f, 0.065f, 0.26f, 0.038f, 0f, 0f, -6f, steel, em)
                box(b, -0.08f, 0.16f, 0f, 0.08f, 0.075f, 0.075f, iron)
            }
            ItemId.SCRAP_SHOVEL -> {
                // Reclaimed wood shaft + bolted flat steel spade scoop
                box(b, 0f, -0.34f, 0f, 0.13f, 0.065f, 0.075f, iron)
                box(b, 0f, -0.08f, 0f, 0.066f, 0.48f, 0.066f, wood)
                box(b, 0f, 0.14f, 0f, 0.105f, 0.09f, 0.088f, leather)
                rbox(b, 0f, 0.28f, -0.01f, 0.24f, 0.22f, 0.048f, 8f, 0f, 0f, steel, em)
                rbox(b, 0f, 0.40f, -0.025f, 0.15f, 0.10f, 0.04f, 8f, 0f, 45f, iron, em)
            }
            ItemId.MOD_SUPPRESSOR -> {
                // Cylindrical dark matte baffled suppressor tube with knurled collar & steel muzzle cap
                box(b, 0f, 0f, 0f, 0.092f, 0.092f, 0.34f, iron)
                box(b, 0f, 0f, -0.14f, 0.108f, 0.108f, 0.06f, steel)
                box(b, 0f, 0f, 0.02f, 0.10f, 0.10f, 0.03f, steel)
                box(b, 0f, 0f, 0.16f, 0.088f, 0.088f, 0.03f, brass)
            }
            ItemId.MOD_COMPENSATOR -> {
                // Heavy steel ported muzzle brake with angled side vents
                box(b, 0f, 0f, 0f, 0.096f, 0.096f, 0.22f, steel)
                box(b, 0f, 0.042f, 0.02f, 0.072f, 0.034f, 0.042f, iron)
                box(b, 0f, 0.042f, -0.04f, 0.072f, 0.034f, 0.042f, iron)
                box(b, 0f, 0f, 0.10f, 0.11f, 0.11f, 0.04f, iron)
            }
            ItemId.MOD_REFLEX_SIGHT -> {
                // Picatinny riser base + hooded optic frame + glowing cyan reticle glass
                box(b, 0f, -0.06f, 0f, 0.11f, 0.055f, 0.16f, iron)
                box(b, -0.048f, 0.02f, 0.01f, 0.022f, 0.11f, 0.055f, steel)
                box(b, 0.048f, 0.02f, 0.01f, 0.022f, 0.11f, 0.055f, steel)
                box(b, 0f, 0.072f, 0.01f, 0.118f, 0.022f, 0.055f, steel)
                box(b, 0f, 0.02f, 0.01f, 0.078f, 0.084f, 0.014f, TileId.SWATCH_TIDE, 0.55f)
            }
            ItemId.MOD_EXTENDED_MAG -> {
                // Oversized angled box magazine with high-capacity baseplate & brass feed lips
                rbox(b, 0f, -0.02f, 0f, 0.076f, 0.42f, 0.125f, -10f, 0f, 0f, iron, em)
                box(b, 0f, -0.22f, 0.03f, 0.098f, 0.045f, 0.145f, brass)
                box(b, 0f, 0.19f, -0.03f, 0.062f, 0.05f, 0.095f, steel)
                box(b, 0.042f, -0.02f, 0f, 0.014f, 0.24f, 0.024f, TileId.SWATCH_GOLD, 0.15f)
            }
            ItemId.MOD_FOREGRIP -> {
                // Rail mount clamp + ribbed vertical tactical grip with wood inlay
                box(b, 0f, 0.10f, 0f, 0.11f, 0.055f, 0.14f, steel)
                box(b, 0f, -0.04f, 0f, 0.086f, 0.24f, 0.096f, iron)
                box(b, 0f, -0.04f, 0.052f, 0.056f, 0.16f, 0.022f, wood)
                box(b, 0f, -0.16f, 0f, 0.096f, 0.035f, 0.11f, steel)
            }
            ItemId.MOD_WEAPON_LIGHT -> {
                // Compact under-rail tactical flashlight with bright amber lens emitter
                box(b, 0f, 0.055f, 0f, 0.10f, 0.045f, 0.14f, steel)
                box(b, 0f, -0.015f, 0f, 0.088f, 0.095f, 0.22f, iron)
                box(b, 0f, -0.015f, 0.11f, 0.102f, 0.105f, 0.055f, steel)
                box(b, 0f, -0.015f, 0.142f, 0.072f, 0.072f, 0.018f, TileId.SWATCH_GOLD, 0.85f)
            }
            ItemId.ANIMAL_HEART -> {
                val red = TileId.MAT_CRIMSON_LACQUER
                box(b, 0f, 0.0f, 0f, 0.22f, 0.26f, 0.18f, red)
                box(b, -0.06f, 0.10f, 0.02f, 0.14f, 0.14f, 0.14f, red)
                box(b, 0.05f, 0.18f, 0f, 0.06f, 0.12f, 0.06f, steel)
            }
            ItemId.ANIMAL_LIVER -> {
                val oxblood = TileId.MAT_CRIMSON_LACQUER
                box(b, 0f, 0.0f, 0f, 0.34f, 0.18f, 0.16f, oxblood)
                box(b, -0.10f, -0.04f, 0.03f, 0.18f, 0.16f, 0.14f, oxblood)
            }
            ItemId.ANIMAL_KIDNEY -> {
                val oxblood = TileId.MAT_CRIMSON_LACQUER
                rbox(b, -0.06f, 0.04f, 0f, 0.16f, 0.12f, 0.12f, 0f, 0f, 22f, oxblood, em)
                rbox(b, 0.08f, -0.05f, 0.02f, 0.16f, 0.12f, 0.12f, 0f, 0f, -18f, oxblood, em)
            }
            ItemId.SIPHON_PUMP -> {
                box(b, -0.12f, -0.02f, 0f, 0.06f, 0.32f, 0.06f, iron)
                box(b, 0.12f, -0.04f, 0f, 0.06f, 0.30f, 0.06f, iron)
                box(b, 0f, 0.14f, 0f, 0.28f, 0.06f, 0.06f, iron)
                box(b, 0f, 0.14f, 0f, 0.14f, 0.12f, 0.12f, TileId.MAT_CRIMSON_LACQUER)
                box(b, -0.12f, -0.18f, 0f, 0.08f, 0.06f, 0.08f, brass)
                box(b, 0.12f, -0.19f, 0f, 0.08f, 0.06f, 0.08f, brass)
            }
            ItemId.ITEM_FUEL_BARREL -> {
                box(b, 0f, 0f, 0f, 0.34f, 0.44f, 0.34f, com.example.game.core.CddaTileId.FUEL_BARREL_SIDE)
                box(b, 0f, 0.21f, 0f, 0.36f, 0.04f, 0.36f, com.example.game.core.CddaTileId.FUEL_BARREL_TOP)
                box(b, 0.08f, 0.24f, 0.05f, 0.06f, 0.04f, 0.06f, brass)
            }
            ItemId.BRASS_CASING -> {
                rbox(b, -0.05f, 0f, 0f, 0.06f, 0.18f, 0.06f, 0f, 0f, 18f, brass, em)
                rbox(b, 0.06f, -0.02f, 0.02f, 0.06f, 0.16f, 0.06f, 8f, 0f, -22f, brass, em)
            }
            ItemId.MOD_BRASS_CATCHER -> {
                box(b, 0f, 0.10f, 0f, 0.16f, 0.05f, 0.14f, steel)
                box(b, 0f, -0.03f, 0f, 0.20f, 0.22f, 0.16f, TileId.MAT_OLIVE_DRAB)
                box(b, 0f, -0.02f, 0.085f, 0.07f, 0.07f, 0.03f, brass)
            }
            ItemId.EARPLUGS -> {
                box(b, -0.09f, 0.06f, 0f, 0.07f, 0.12f, 0.07f, TileId.SWATCH_DIAMOND, em)
                box(b, 0.09f, 0.06f, 0f, 0.07f, 0.12f, 0.07f, TileId.SWATCH_DIAMOND, em)
                box(b, 0f, -0.05f, 0f, 0.22f, 0.03f, 0.03f, steel)
            }
            ItemId.AMMO_9MM_AP, ItemId.RIFLE_ROUNDS_AP, ItemId.SHOTGUN_SLUGS_AP -> {
                val bodyTile = if (def.id == ItemId.SHOTGUN_SLUGS_AP) TileId.MAT_CRIMSON_LACQUER else brass
                box(b, -0.05f, -0.02f, 0f, 0.07f, 0.16f, 0.07f, bodyTile, em)
                box(b, -0.05f, 0.09f, 0f, 0.06f, 0.08f, 0.06f, TileId.SWATCH_DIAMOND, em)
                box(b, 0.05f, -0.03f, 0.02f, 0.07f, 0.15f, 0.07f, bodyTile, em)
                box(b, 0.05f, 0.08f, 0.02f, 0.06f, 0.07f, 0.06f, TileId.SWATCH_DIAMOND, em)
            }
            ItemId.AMMO_9MM_HP, ItemId.RIFLE_ROUNDS_HP -> {
                box(b, -0.05f, -0.02f, 0f, 0.07f, 0.16f, 0.07f, brass, em)
                box(b, -0.05f, 0.09f, 0f, 0.06f, 0.07f, 0.06f, TileId.MAT_CRIMSON_LACQUER, em)
                box(b, 0.05f, -0.03f, 0.02f, 0.07f, 0.15f, 0.07f, brass, em)
                box(b, 0.05f, 0.08f, 0.02f, 0.06f, 0.06f, 0.06f, TileId.MAT_CRIMSON_LACQUER, em)
            }
            ItemId.SHOTGUN_HULL -> {
                rbox(b, -0.05f, 0.02f, 0f, 0.08f, 0.18f, 0.08f, 0f, 0f, 16f, TileId.MAT_CRIMSON_LACQUER, em)
                rbox(b, -0.07f, -0.06f, 0f, 0.085f, 0.06f, 0.085f, 0f, 0f, 16f, brass, em)
                rbox(b, 0.06f, 0f, 0.02f, 0.08f, 0.17f, 0.08f, 6f, 0f, -20f, TileId.MAT_CRIMSON_LACQUER, em)
                rbox(b, 0.08f, -0.07f, 0.02f, 0.085f, 0.06f, 0.085f, 6f, 0f, -20f, brass, em)
            }
            ItemId.CHARCOAL_TABS -> {
                box(b, 0f, 0f, 0f, 0.16f, 0.24f, 0.16f, iron)
                box(b, 0f, 0.14f, 0f, 0.14f, 0.06f, 0.14f, steel)
                box(b, 0f, 0f, 0.085f, 0.12f, 0.08f, 0.02f, TileId.MAT_OLIVE_DRAB, em)
            }
            ItemId.ANTIPARASITIC_MEDS -> {
                box(b, 0f, 0f, 0f, 0.16f, 0.24f, 0.16f, TileId.SNOW)
                box(b, 0f, 0.14f, 0f, 0.14f, 0.06f, 0.14f, steel)
                box(b, 0f, 0f, 0.085f, 0.12f, 0.08f, 0.02f, TileId.AMETHYST, em)
            }
            ItemId.PISTOL_HOLSTER -> {
                box(b, 0f, 0f, 0f, 0.22f, 0.28f, 0.12f, leather)
                box(b, 0f, 0.10f, 0.06f, 0.18f, 0.05f, 0.04f, brass, em)
                box(b, -0.06f, -0.10f, 0f, 0.08f, 0.12f, 0.11f, leather)
            }
            ItemId.UTILITY_SHEATH -> {
                rbox(b, 0f, 0f, 0f, 0.10f, 0.42f, 0.08f, 0f, 0f, -12f, leather)
                box(b, -0.02f, 0.14f, 0f, 0.13f, 0.06f, 0.10f, brass, em)
            }
            ItemId.MOLOTOV_COCKTAIL -> {
                box(b, 0f, -0.06f, 0f, 0.18f, 0.28f, 0.18f, TileId.MAT_BRUSHED_COPPER, em)
                box(b, 0f, 0.12f, 0f, 0.09f, 0.12f, 0.09f, TileId.VOID_GLASS)
                box(b, 0f, 0.22f, 0f, 0.08f, 0.10f, 0.08f, TileId.SWATCH_FIRE, 0.9f)
            }
            ItemId.SMOKE_GRENADE -> {
                box(b, 0f, -0.02f, 0f, 0.16f, 0.28f, 0.16f, olive)
                box(b, 0f, 0.02f, 0f, 0.17f, 0.06f, 0.17f, TileId.COBBLE, em)
                box(b, 0f, 0.15f, 0f, 0.10f, 0.06f, 0.10f, steel)
            }
            ItemId.WINDUP_NOISEMAKER -> {
                box(b, 0f, 0f, 0f, 0.20f, 0.18f, 0.14f, brass, em)
                box(b, -0.08f, 0.12f, 0f, 0.08f, 0.08f, 0.08f, steel)
                box(b, 0.08f, 0.12f, 0f, 0.08f, 0.08f, 0.08f, steel)
            }
            ItemId.C4_BREACHING_CHARGE -> {
                box(b, 0f, 0f, 0f, 0.28f, 0.18f, 0.16f, olive)
                box(b, 0f, 0.04f, 0.09f, 0.12f, 0.08f, 0.04f, iron)
                box(b, 0.04f, 0.06f, 0.11f, 0.04f, 0.04f, 0.02f, crimson, 0.95f)
            }
            ItemId.SURVIVAL_LONGBOW -> {
                rbox(b, 0f, 0.24f, 0.04f, 0.06f, 0.34f, 0.06f, -18f, 0f, 0f, wood)
                rbox(b, 0f, -0.24f, 0.04f, 0.06f, 0.34f, 0.06f, 18f, 0f, 0f, wood)
                box(b, 0f, 0f, 0f, 0.07f, 0.18f, 0.07f, leather)
                box(b, 0f, 0f, 0.10f, 0.02f, 0.72f, 0.02f, TileId.SNOW)
            }
            ItemId.COMPOUND_CROSSBOW -> {
                box(b, 0f, -0.02f, 0f, 0.09f, 0.11f, 0.56f, iron)
                box(b, 0f, 0.04f, -0.20f, 0.52f, 0.05f, 0.07f, steel)
                box(b, -0.25f, 0.04f, -0.20f, 0.07f, 0.07f, 0.07f, brass, em)
                box(b, 0.25f, 0.04f, -0.20f, 0.07f, 0.07f, 0.07f, brass, em)
                box(b, 0f, 0.08f, -0.05f, 0.04f, 0.04f, 0.34f, TileId.SWATCH_DIAMOND, em)
            }
            ItemId.WOOD_ARROW -> {
                box(b, 0f, 0f, 0f, 0.03f, 0.54f, 0.03f, wood)
                box(b, 0f, 0.28f, 0f, 0.06f, 0.08f, 0.04f, steel)
                box(b, 0f, -0.24f, 0f, 0.08f, 0.10f, 0.02f, crimson)
            }
            ItemId.STEEL_BOLT -> {
                box(b, 0f, 0f, 0f, 0.035f, 0.42f, 0.035f, steel)
                box(b, 0f, 0.22f, 0f, 0.065f, 0.09f, 0.05f, TileId.SWATCH_DIAMOND, em)
                box(b, 0f, -0.18f, 0f, 0.08f, 0.09f, 0.02f, TileId.SWATCH_GOLD)
            }
            ItemId.GEIGER_COUNTER -> {
                // Yellow handheld chassis + dark meter screen + side probe wand + green status LED
                box(b, -0.02f, 0f, 0f, 0.20f, 0.28f, 0.10f, TileId.SWATCH_GOLD)
                box(b, -0.02f, 0.05f, 0.055f, 0.14f, 0.09f, 0.02f, iron)
                box(b, 0.03f, -0.06f, 0.055f, 0.04f, 0.04f, 0.02f, TileId.SWATCH_GLOW_GREEN, 0.85f)
                box(b, 0.12f, 0.04f, 0f, 0.06f, 0.24f, 0.06f, steel)
            }
            ItemId.PRUSSIAN_BLUE -> {
                // Metallic blister card with vivid cobalt blue capsules
                box(b, 0f, 0f, 0f, 0.22f, 0.28f, 0.04f, steel)
                box(b, -0.04f, 0.06f, 0.03f, 0.06f, 0.04f, 0.03f, TileId.SWATCH_DIAMOND, 0.35f)
                box(b, 0.04f, 0.06f, 0.03f, 0.06f, 0.04f, 0.03f, TileId.SWATCH_DIAMOND, 0.35f)
                box(b, -0.04f, -0.04f, 0.03f, 0.06f, 0.04f, 0.03f, TileId.SWATCH_DIAMOND, 0.35f)
                box(b, 0.04f, -0.04f, 0.03f, 0.06f, 0.04f, 0.03f, TileId.SWATCH_DIAMOND, 0.35f)
            }
            ItemId.POTASSIUM_IODIDE -> {
                // White pharmacy bottle + ribbed amber cap + amber shield band
                box(b, 0f, -0.03f, 0f, 0.16f, 0.24f, 0.16f, TileId.SNOW)
                box(b, 0f, -0.02f, 0f, 0.17f, 0.09f, 0.17f, TileId.SWATCH_GOLD, 0.2f)
                box(b, 0f, 0.12f, 0f, 0.12f, 0.06f, 0.12f, brass)
            }
            ItemId.BOOK_MA_BRAWLING,
            ItemId.BOOK_MA_BOXING,
            ItemId.BOOK_MA_KRAV_MAGA,
            ItemId.BOOK_MA_ESKRIMA,
            ItemId.BOOK_MA_SWORDSMANSHIP -> {
                val coverTile = when (def.id) {
                    ItemId.BOOK_MA_BRAWLING -> crimson
                    ItemId.BOOK_MA_BOXING -> TileId.SWATCH_DIAMOND
                    ItemId.BOOK_MA_KRAV_MAGA -> olive
                    ItemId.BOOK_MA_ESKRIMA -> TileId.SWATCH_GOLD
                    else -> TileId.SWATCH_VOID
                }
                val emblemTile = when (def.id) {
                    ItemId.BOOK_MA_BRAWLING -> TileId.SWATCH_GOLD
                    ItemId.BOOK_MA_BOXING -> TileId.SNOW
                    ItemId.BOOK_MA_KRAV_MAGA -> emerald
                    ItemId.BOOK_MA_ESKRIMA -> leather
                    else -> TileId.SWATCH_GOLD
                }
                // Hardcover manual: cream page block + colored cover + leather spine + embossed emblem plate
                box(b, 0.01f, 0f, 0f, 0.24f, 0.30f, 0.06f, TileId.SAND)
                box(b, 0f, 0f, 0.035f, 0.26f, 0.32f, 0.018f, coverTile)
                box(b, 0f, 0f, -0.035f, 0.26f, 0.32f, 0.018f, coverTile)
                box(b, -0.12f, 0f, 0f, 0.04f, 0.32f, 0.085f, leather)
                box(b, 0.01f, 0.02f, 0.05f, 0.11f, 0.11f, 0.012f, emblemTile, 0.28f)
            }
            ItemId.WASHBOARD -> {
                // Cedar wooden washboard frame with corrugated steel scrubbing ribs
                box(b, -0.14f, 0f, 0f, 0.04f, 0.38f, 0.05f, wood)
                box(b, 0.14f, 0f, 0f, 0.04f, 0.38f, 0.05f, wood)
                box(b, 0f, 0.17f, 0f, 0.32f, 0.05f, 0.05f, wood)
                box(b, 0f, -0.16f, 0f, 0.32f, 0.04f, 0.05f, wood)
                box(b, 0f, -0.01f, 0f, 0.24f, 0.26f, 0.024f, steel)
                for (i in -2..2) {
                    box(b, 0f, i * 0.045f, 0.016f, 0.22f, 0.018f, 0.016f, iron)
                }
            }
            ItemId.SOAP_BAR -> {
                // Clean beveled ivory-mint bar of soap
                box(b, 0f, 0f, 0f, 0.22f, 0.08f, 0.14f, TileId.SNOW)
                box(b, 0f, 0.042f, 0f, 0.16f, 0.016f, 0.09f, TileId.SWATCH_GLOW_GREEN, 0.18f)
            }
            ItemId.LIQUID_DETERGENT -> {
                // Cobalt jug with side handle & yellow measuring cap
                box(b, -0.02f, -0.02f, 0f, 0.22f, 0.28f, 0.14f, TileId.SWATCH_DIAMOND)
                box(b, 0.11f, 0.02f, 0f, 0.05f, 0.16f, 0.05f, TileId.SWATCH_DIAMOND)
                box(b, -0.02f, 0.15f, 0f, 0.09f, 0.07f, 0.09f, TileId.SWATCH_GOLD, 0.15f)
                box(b, -0.04f, -0.02f, 0.075f, 0.14f, 0.14f, 0.012f, TileId.SNOW)
            }
            ItemId.BREWED_COFFEE -> {
                // Camp tin mug filled with dark steaming coffee + side loop handle
                box(b, 0f, -0.02f, 0f, 0.18f, 0.20f, 0.18f, TileId.SNOW)
                box(b, 0f, 0.065f, 0f, 0.15f, 0.04f, 0.15f, leather)
                box(b, 0.12f, -0.02f, 0f, 0.06f, 0.12f, 0.04f, steel)
            }
            ItemId.ENERGY_DRINK -> {
                // Tall obsidian-and-lime aluminum energy can
                box(b, 0f, 0f, 0f, 0.13f, 0.28f, 0.13f, iron)
                box(b, 0f, 0.145f, 0f, 0.12f, 0.025f, 0.12f, steel)
                box(b, 0f, 0.02f, 0f, 0.136f, 0.09f, 0.136f, TileId.SWATCH_GLOW_GREEN, 0.35f)
            }
            ItemId.COMBAT_STIM_INJECTOR -> {
                // Brushed titanium adrenaline auto-injector pen with crimson plunger & amber ampoule
                rbox(b, 0f, 0f, 0f, 0.065f, 0.30f, 0.065f, 0f, 0f, -24f, steel)
                rbox(b, 0.06f, 0.14f, 0f, 0.075f, 0.07f, 0.075f, 0f, 0f, -24f, crimson)
                rbox(b, -0.01f, -0.01f, 0f, 0.072f, 0.11f, 0.072f, 0f, 0f, -24f, TileId.SWATCH_GOLD, 0.45f)
                rbox(b, -0.065f, -0.15f, 0f, 0.03f, 0.07f, 0.03f, 0f, 0f, -24f, iron)
            }
            ItemId.RUBBER_BOOTS -> {
                box(b, -0.08f, -0.02f, 0f, 0.13f, 0.24f, 0.13f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, -0.08f, -0.11f, 0.05f, 0.13f, 0.09f, 0.22f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, 0.08f, -0.02f, 0f, 0.13f, 0.24f, 0.13f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, 0.08f, -0.11f, 0.05f, 0.13f, 0.09f, 0.22f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, -0.08f, -0.15f, 0.04f, 0.14f, 0.03f, 0.23f, iron)
                box(b, 0.08f, -0.15f, 0.04f, 0.14f, 0.03f, 0.23f, iron)
            }
            ItemId.INSULATED_GLOVES -> {
                box(b, -0.08f, 0.02f, 0f, 0.12f, 0.20f, 0.08f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, 0.08f, 0.02f, 0f, 0.12f, 0.20f, 0.08f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, -0.08f, -0.10f, 0f, 0.13f, 0.09f, 0.09f, crimson)
                box(b, 0.08f, -0.10f, 0f, 0.13f, 0.09f, 0.09f, crimson)
            }
            ItemId.HAZMAT_SUIT -> {
                box(b, 0f, -0.02f, 0f, 0.28f, 0.34f, 0.16f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, 0f, 0.16f, 0f, 0.18f, 0.14f, 0.16f, CddaTileId.RUBBER_HAZARD_SWATCH)
                box(b, 0f, 0.16f, 0.085f, 0.12f, 0.07f, 0.02f, TileId.SWATCH_DIAMOND, 0.35f)
            }
            ItemId.BROADHEAD_ARROW -> {
                box(b, 0f, 0f, 0f, 0.03f, 0.56f, 0.03f, wood)
                box(b, 0f, 0.29f, 0f, 0.11f, 0.11f, 0.04f, crimson, 0.25f)
                box(b, 0f, -0.24f, 0f, 0.09f, 0.10f, 0.02f, TileId.SNOW)
            }
            ItemId.FIRE_ARROW -> {
                box(b, 0f, 0f, 0f, 0.03f, 0.56f, 0.03f, wood)
                box(b, 0f, 0.29f, 0f, 0.10f, 0.12f, 0.10f, TileId.SWATCH_FIRE, 0.92f)
                box(b, 0f, -0.24f, 0f, 0.09f, 0.10f, 0.02f, TileId.SWATCH_GOLD)
            }
            ItemId.BROADHEAD_ARROWHEAD -> {
                box(b, 0f, 0.04f, 0f, 0.14f, 0.16f, 0.035f, steel, 0.2f)
                box(b, 0f, -0.09f, 0f, 0.04f, 0.12f, 0.04f, iron)
            }
            ItemId.THROWING_KNIFE -> {
                box(b, 0f, 0.08f, 0f, 0.055f, 0.26f, 0.025f, steel, 0.25f)
                box(b, 0f, -0.05f, 0f, 0.09f, 0.03f, 0.045f, iron)
                box(b, 0f, -0.14f, 0f, 0.04f, 0.15f, 0.035f, leather)
            }
            ItemId.STEEL_JAVELIN -> {
                box(b, 0f, 0f, 0f, 0.04f, 0.72f, 0.04f, wood)
                box(b, 0f, 0.40f, 0f, 0.08f, 0.18f, 0.04f, steel, 0.22f)
                box(b, 0f, -0.10f, 0f, 0.055f, 0.10f, 0.055f, brass)
            }
            ItemId.CHARCOAL_FUEL -> {
                box(b, -0.06f, -0.03f, 0f, 0.14f, 0.12f, 0.13f, iron)
                box(b, 0.07f, -0.01f, 0.02f, 0.13f, 0.14f, 0.12f, iron)
                box(b, 0f, 0.06f, -0.02f, 0.11f, 0.09f, 0.10f, TileId.SWATCH_FIRE, 0.35f)
            }
            ItemId.STEEL_ARMOR_PLATE -> {
                box(b, 0f, 0f, 0f, 0.26f, 0.32f, 0.05f, steel, 0.15f)
                box(b, 0f, 0f, 0.028f, 0.20f, 0.24f, 0.015f, iron)
            }
            ItemId.CHARCOAL_KILN_KIT -> {
                box(b, 0f, -0.04f, 0f, 0.36f, 0.24f, 0.36f, CddaTileId.CHARCOAL_KILN_BODY)
                box(b, 0f, 0.12f, 0f, 0.24f, 0.12f, 0.24f, CddaTileId.CHARCOAL_KILN_TOP)
                box(b, 0f, -0.06f, 0.19f, 0.14f, 0.14f, 0.04f, CddaTileId.CHARCOAL_KILN_DOOR)
            }
            ItemId.MAKESHIFT_FORGE_KIT -> {
                box(b, 0f, -0.06f, 0f, 0.38f, 0.18f, 0.34f, CddaTileId.FORGE_BRICK)
                box(b, 0f, 0.06f, 0f, 0.24f, 0.08f, 0.22f, CddaTileId.FORGE_COALS, 0.72f)
            }
            ItemId.IRON_ANVIL_KIT -> {
                box(b, 0f, -0.10f, 0f, 0.24f, 0.18f, 0.24f, CddaTileId.ANVIL_STUMP)
                box(b, 0f, 0.03f, 0f, 0.22f, 0.10f, 0.16f, CddaTileId.ANVIL_IRON)
                box(b, 0.03f, 0.11f, 0f, 0.34f, 0.08f, 0.16f, CddaTileId.ANVIL_IRON)
            }
        }
    }
}

