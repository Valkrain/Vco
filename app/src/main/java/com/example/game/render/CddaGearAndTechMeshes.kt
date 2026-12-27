package com.example.game.render

import com.example.game.core.BionicId
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaTileId
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.core.TileId

/**
 * Sculpted multi-part 3D voxel meshes for CDDA skill books, classified dossiers,
 * fuel & medical kits, mutagens/serums, bionic CBM canisters, clothing/armor/backpacks,
 * and special placeable traps/racks/devices.
 */
internal object CddaGearAndTechMeshes {
    fun hasCustomMesh(id: Int): Boolean =
        CddaBookCatalog.isBook(id) ||
            BionicId.fromItemId(id) != null ||
            when (id) {
                ItemId.FUEL_CAN,
                ItemId.ANESTHETIC_KIT,
                ItemId.MUTAGEN_VIAL,
                ItemId.SERUM_ALPHA,
                ItemId.SERUM_BEAST,
                ItemId.SERUM_MEDICAL,
                ItemId.SERUM_CHITIN,
                ItemId.PURIFIER_VIAL,
                ItemId.SCAVENGER_BACKPACK,
                ItemId.HIKING_PACK,
                ItemId.CLOTH_HOOD,
                ItemId.STEEL_HELMET,
                ItemId.GAS_MASK,
                ItemId.PADDED_VEST,
                ItemId.THERMAL_UNDERSHIRT,
                ItemId.LEATHER_JACKET,
                ItemId.KEVLAR_VEST,
                ItemId.CARGO_PANTS,
                ItemId.CANVAS_BOOTS,
                ItemId.TACTICAL_GLOVES,
                ItemId.CDDA_SNARE_TRAP,
                ItemId.CDDA_CAMPFIRE,
                ItemId.ITEM_BEAR_TRAP,
                ItemId.ITEM_NAILBOARD_TRAP,
                ItemId.ITEM_CALTROPS,
                ItemId.ITEM_TRIPWIRE_ALARM,
                ItemId.ITEM_SOLAR_PANEL,
                ItemId.ITEM_POWERED_WORKLIGHT,
                ItemId.ITEM_RAIN_FUNNEL,
                ItemId.ITEM_SMOKING_RACK,
                ItemId.ITEM_BUTCHER_RACK,
                -> true
                else -> false
            }

    private fun box(b: DynamicVoxelBatch, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, tile: Int, em: Float = 0f) {
        CddaItemMeshes.box(b, cx, cy, cz, sx, sy, sz, tile, em)
    }

    private fun rbox(
        b: DynamicVoxelBatch,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        tile: Int, em: Float = 0f,
    ) {
        CddaItemMeshes.rbox(b, cx, cy, cz, sx, sy, sz, rx, ry, rz, tile, em)
    }

    fun draw(b: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float) {
        val steel = TileId.MAT_WORN_STEEL
        val iron = TileId.MAT_FORGED_IRON
        val olive = TileId.MAT_OLIVE_DRAB
        val brass = TileId.MAT_BRASS
        val crimson = TileId.MAT_CRIMSON_LACQUER
        val wood = TileId.MAT_TURNED_WOOD
        val leather = TileId.MAT_LEATHER_WRAP
        val burlap = TileId.MAT_WOVEN_BURLAP
        val ivory = TileId.SWATCH_WHITE
        val emerald = TileId.MAT_EMERALD_SHEEN
        val em = maxOf(enchantGlow, 0.08f)

        // 1. Skill Books, Technical Manuals & Classified File Folders
        val bookSpec = CddaBookCatalog.specFor(def.id)
        if (bookSpec != null) {
            if (bookSpec.isFolder) {
                val folderTile = when (def.id) {
                    ItemId.FOLDER_PHARMA_DOSSIER -> burlap
                    ItemId.FOLDER_MILITARY_ORDNANCE -> olive
                    else -> TileId.MAT_TUNIC_CUFF
                }
                val stripeTile = when (def.id) {
                    ItemId.FOLDER_PHARMA_DOSSIER -> emerald
                    ItemId.FOLDER_MILITARY_ORDNANCE -> crimson
                    else -> TileId.SWATCH_DIAMOND
                }
                // Classified tabbed folder with protruding cream dossier sheets & seal clasp
                box(b, 0f, 0f, -0.02f, 0.28f, 0.34f, 0.032f, folderTile)
                box(b, -0.07f, 0.185f, -0.02f, 0.11f, 0.05f, 0.032f, folderTile)
                box(b, 0.01f, 0.01f, 0.008f, 0.24f, 0.30f, 0.036f, ivory)
                box(b, 0f, -0.01f, 0.032f, 0.28f, 0.32f, 0.024f, folderTile)
                box(b, 0f, 0.06f, 0.048f, 0.22f, 0.048f, 0.014f, stripeTile, 0.22f)
                box(b, 0f, -0.05f, 0.048f, 0.07f, 0.07f, 0.016f, brass)
            } else {
                val coverTile = when (def.id) {
                    ItemId.BOOK_SURVIVAL_GUIDE -> olive
                    ItemId.BOOK_WORKSHOP_MANUAL -> leather
                    ItemId.BOOK_TAILORING_MAGAZINE -> TileId.CHERRY_LEAVES
                    ItemId.BOOK_FIRST_AID_MANUAL -> crimson
                    ItemId.BOOK_ELECTRONICS_TEXTBOOK -> TileId.MAT_TUNIC_CUFF
                    ItemId.BOOK_MECHANICS_MANUAL -> iron
                    else -> steel
                }
                val accentTile = when (def.id) {
                    ItemId.BOOK_SURVIVAL_GUIDE -> emerald
                    ItemId.BOOK_WORKSHOP_MANUAL -> brass
                    ItemId.BOOK_TAILORING_MAGAZINE -> ivory
                    ItemId.BOOK_FIRST_AID_MANUAL -> ivory
                    ItemId.BOOK_ELECTRONICS_TEXTBOOK -> TileId.SWATCH_DIAMOND
                    ItemId.BOOK_MECHANICS_MANUAL -> TileId.SWATCH_GOLD
                    else -> TileId.MAT_BRUSHED_COPPER
                }
                // Hardcover manual: spine, front/back boards, crisp cream page block & emblem
                box(b, -0.13f, 0f, 0f, 0.055f, 0.34f, 0.125f, coverTile)
                box(b, 0f, 0f, -0.048f, 0.26f, 0.34f, 0.03f, coverTile)
                box(b, 0f, 0f, 0f, 0.24f, 0.31f, 0.076f, ivory)
                box(b, 0f, 0f, 0.048f, 0.26f, 0.34f, 0.03f, coverTile)
                box(b, 0.01f, 0.05f, 0.068f, 0.14f, 0.085f, 0.014f, accentTile, 0.15f)
                box(b, 0.01f, -0.08f, 0.068f, 0.16f, 0.028f, 0.012f, brass)
            }
            return
        }

        // 2. Bionic CBM Cryo-Canisters (551..562)
        val bionic = BionicId.fromItemId(def.id)
        if (bionic != null) {
            val ledTile = when (bionic) {
                BionicId.POWER_STORAGE, BionicId.BATTERY_CHARGER -> TileId.SWATCH_DIAMOND
                BionicId.TARGETING, BionicId.SHOCK_ABSORB -> TileId.SWATCH_TIDE
                BionicId.SUBDERMAL_ARMOR, BionicId.MULTITOOL -> steel
                BionicId.CLIMATE_CONTROL, BionicId.BLOOD_FILTER -> TileId.SWATCH_GLOW_GREEN
                BionicId.PAINKILLER -> TileId.MAT_VOID_CRYSTAL
                BionicId.METABOLIC, BionicId.FLASHLIGHT -> TileId.SWATCH_GOLD
                BionicId.ADRENALINE -> crimson
            }
            // Sterile cylindrical titanium bionic implant canister with glowing status ring
            box(b, 0f, -0.02f, 0f, 0.18f, 0.28f, 0.18f, steel, em)
            box(b, 0f, 0.135f, 0f, 0.20f, 0.055f, 0.20f, iron)
            box(b, 0f, -0.165f, 0f, 0.20f, 0.05f, 0.20f, iron)
            box(b, 0f, 0.02f, 0f, 0.196f, 0.09f, 0.196f, ledTile, 0.72f)
            box(b, 0f, 0.18f, 0f, 0.09f, 0.045f, 0.09f, brass)
            return
        }

        when (def.id) {
            // --- Fuel & Surgical Kits ---
            ItemId.FUEL_CAN -> {
                // Classic red steel gasoline jerrycan with yellow hazard badge & pour spout
                box(b, 0f, -0.02f, 0f, 0.26f, 0.30f, 0.16f, crimson)
                box(b, 0f, -0.02f, 0.085f, 0.16f, 0.14f, 0.016f, TileId.SWATCH_GOLD)
                box(b, 0f, 0.16f, -0.02f, 0.18f, 0.052f, 0.052f, iron)
                rbox(b, 0.09f, 0.17f, 0.04f, 0.06f, 0.11f, 0.06f, 18f, 0f, -18f, brass)
            }
            ItemId.ANESTHETIC_KIT -> {
                // Sterile white clinical mask + pressurized cyan gas canister
                box(b, -0.06f, -0.02f, 0f, 0.14f, 0.28f, 0.14f, TileId.SWATCH_TIDE, 0.25f)
                box(b, -0.06f, 0.14f, 0f, 0.08f, 0.06f, 0.08f, brass)
                box(b, 0.09f, -0.02f, 0.02f, 0.13f, 0.16f, 0.12f, ivory)
                box(b, 0.03f, 0.08f, 0.02f, 0.16f, 0.032f, 0.032f, steel)
            }

            // --- Mutagens, Targeted Serums & Purifier ---
            ItemId.MUTAGEN_VIAL,
            ItemId.SERUM_ALPHA,
            ItemId.SERUM_BEAST,
            ItemId.SERUM_MEDICAL,
            ItemId.SERUM_CHITIN,
            ItemId.PURIFIER_VIAL,
            -> {
                val fluid = when (def.id) {
                    ItemId.MUTAGEN_VIAL -> TileId.SWATCH_GLOW_GREEN
                    ItemId.SERUM_ALPHA -> TileId.SWATCH_DIAMOND
                    ItemId.SERUM_BEAST -> TileId.SWATCH_GOLD
                    ItemId.SERUM_MEDICAL -> emerald
                    ItemId.SERUM_CHITIN -> TileId.MAT_VOID_CRYSTAL
                    else -> ivory
                }
                val glow = if (def.id == ItemId.PURIFIER_VIAL) 0.55f else 0.78f
                // Glass auto-injector ampoule / serum syringe with vibrant fluid core
                box(b, 0f, -0.03f, 0f, 0.12f, 0.24f, 0.12f, fluid, glow)
                box(b, 0f, -0.155f, 0f, 0.135f, 0.042f, 0.135f, steel)
                box(b, 0f, 0.105f, 0f, 0.14f, 0.048f, 0.14f, iron)
                box(b, 0f, 0.18f, 0f, 0.068f, 0.11f, 0.068f, brass)
                box(b, 0f, -0.22f, 0f, 0.024f, 0.11f, 0.024f, ivory, 0.30f)
            }

            // --- CDDA Clothing, Armor & Backpacks (realistic silhouettes, no knight armor!) ---
            ItemId.SCAVENGER_BACKPACK, ItemId.HIKING_PACK -> {
                val mainTile = if (def.id == ItemId.HIKING_PACK) TileId.MAT_TUNIC_CUFF else olive
                val accent = if (def.id == ItemId.HIKING_PACK) TileId.SWATCH_GOLD else leather
                box(b, 0f, -0.02f, 0f, 0.30f, 0.36f, 0.17f, mainTile)
                box(b, 0f, 0.14f, 0.01f, 0.31f, 0.095f, 0.185f, accent)
                box(b, 0f, -0.06f, 0.095f, 0.22f, 0.16f, 0.055f, burlap)
                box(b, -0.165f, -0.04f, 0f, 0.058f, 0.20f, 0.11f, accent)
                box(b, 0.165f, -0.04f, 0f, 0.058f, 0.20f, 0.11f, accent)
                box(b, -0.08f, 0.06f, 0.102f, 0.036f, 0.06f, 0.022f, brass)
                box(b, 0.08f, 0.06f, 0.102f, 0.036f, 0.06f, 0.022f, brass)
            }
            ItemId.CLOTH_HOOD -> {
                box(b, 0f, 0.12f, 0f, 0.30f, 0.10f, 0.28f, olive)
                box(b, 0f, 0.01f, -0.11f, 0.30f, 0.22f, 0.07f, olive)
                box(b, -0.12f, 0.01f, 0f, 0.07f, 0.22f, 0.26f, burlap)
                box(b, 0.12f, 0.01f, 0f, 0.07f, 0.22f, 0.26f, burlap)
            }
            ItemId.STEEL_HELMET -> {
                box(b, 0f, 0.10f, 0f, 0.34f, 0.16f, 0.34f, olive)
                box(b, 0f, 0.01f, 0f, 0.38f, 0.055f, 0.38f, steel)
                box(b, 0f, 0.07f, 0f, 0.352f, 0.042f, 0.352f, leather)
            }
            ItemId.GAS_MASK -> {
                // Dark rubber respirator mask with glowing twin cyan lenses & filter canister
                box(b, 0f, 0.02f, 0f, 0.28f, 0.28f, 0.22f, iron)
                box(b, -0.072f, 0.055f, 0.118f, 0.088f, 0.082f, 0.028f, TileId.SWATCH_DIAMOND, 0.45f)
                box(b, 0.072f, 0.055f, 0.118f, 0.088f, 0.082f, 0.028f, TileId.SWATCH_DIAMOND, 0.45f)
                box(b, 0f, -0.07f, 0.14f, 0.12f, 0.10f, 0.10f, steel)
                box(b, -0.16f, -0.06f, 0.05f, 0.09f, 0.11f, 0.11f, olive)
            }
            ItemId.PADDED_VEST -> {
                box(b, 0f, 0.01f, 0f, 0.30f, 0.34f, 0.17f, olive)
                box(b, 0f, 0.01f, 0.092f, 0.045f, 0.32f, 0.018f, leather)
                box(b, -0.08f, -0.05f, 0.092f, 0.095f, 0.10f, 0.025f, burlap)
                box(b, 0.08f, -0.05f, 0.092f, 0.095f, 0.10f, 0.025f, burlap)
            }
            ItemId.THERMAL_UNDERSHIRT -> {
                box(b, 0f, 0.01f, 0f, 0.28f, 0.33f, 0.14f, TileId.MAT_TUNIC_CUFF)
                rbox(b, -0.19f, 0.06f, 0f, 0.11f, 0.26f, 0.13f, 0f, 0f, 18f, TileId.MAT_TUNIC_CUFF)
                rbox(b, 0.19f, 0.06f, 0f, 0.11f, 0.26f, 0.13f, 0f, 0f, -18f, TileId.MAT_TUNIC_CUFF)
                box(b, 0f, 0.165f, 0f, 0.16f, 0.055f, 0.15f, ivory)
            }
            ItemId.LEATHER_JACKET -> {
                box(b, 0f, 0.01f, 0f, 0.30f, 0.34f, 0.16f, leather)
                rbox(b, -0.20f, 0.06f, 0f, 0.12f, 0.28f, 0.14f, 0f, 0f, 16f, leather)
                rbox(b, 0.20f, 0.06f, 0f, 0.12f, 0.28f, 0.14f, 0f, 0f, -16f, leather)
                box(b, 0f, 0.01f, 0.088f, 0.036f, 0.32f, 0.016f, steel)
                box(b, 0f, 0.175f, 0f, 0.20f, 0.06f, 0.17f, iron)
            }
            ItemId.KEVLAR_VEST -> {
                // Tactical plate carrier with MOLLE mag pouches
                box(b, 0f, 0.01f, 0f, 0.32f, 0.34f, 0.19f, iron, em)
                box(b, 0f, 0.08f, 0.105f, 0.24f, 0.11f, 0.028f, steel)
                for (dx in floatArrayOf(-0.085f, 0f, 0.085f)) {
                    box(b, dx, -0.07f, 0.108f, 0.068f, 0.12f, 0.032f, olive)
                }
                box(b, -0.10f, 0.185f, 0f, 0.085f, 0.05f, 0.18f, steel)
                box(b, 0.10f, 0.185f, 0f, 0.085f, 0.05f, 0.18f, steel)
            }
            ItemId.CARGO_PANTS -> {
                box(b, 0f, 0.14f, 0f, 0.30f, 0.085f, 0.16f, leather)
                box(b, -0.085f, -0.05f, 0f, 0.13f, 0.32f, 0.14f, burlap)
                box(b, 0.085f, -0.05f, 0f, 0.13f, 0.32f, 0.14f, burlap)
                box(b, -0.155f, -0.03f, 0f, 0.038f, 0.13f, 0.11f, olive)
                box(b, 0.155f, -0.03f, 0f, 0.038f, 0.13f, 0.11f, olive)
            }
            ItemId.CANVAS_BOOTS -> {
                for (dx in floatArrayOf(-0.105f, 0.105f)) {
                    box(b, dx, 0.04f, -0.02f, 0.13f, 0.22f, 0.14f, leather)
                    box(b, dx, -0.05f, 0.05f, 0.13f, 0.095f, 0.20f, leather)
                    box(b, dx, -0.11f, 0.02f, 0.14f, 0.04f, 0.24f, iron)
                    box(b, dx, 0.07f, 0.055f, 0.07f, 0.12f, 0.016f, burlap)
                }
            }
            ItemId.TACTICAL_GLOVES -> {
                for (dx in floatArrayOf(-0.105f, 0.105f)) {
                    box(b, dx, 0.01f, 0f, 0.125f, 0.20f, 0.095f, leather)
                    box(b, dx, 0.055f, 0.052f, 0.115f, 0.042f, 0.022f, steel)
                    box(b, dx, -0.08f, 0f, 0.13f, 0.045f, 0.105f, iron)
                }
            }

            // --- Sculpted Special Placeable CDDA Devices & Traps ---
            ItemId.CDDA_SNARE_TRAP -> {
                box(b, 0f, -0.05f, 0f, 0.26f, 0.035f, 0.26f, steel)
                box(b, 0f, -0.05f, 0f, 0.16f, 0.045f, 0.16f, iron)
                box(b, 0.14f, 0.05f, 0f, 0.05f, 0.24f, 0.05f, wood)
            }
            ItemId.CDDA_CAMPFIRE -> {
                rbox(b, 0f, -0.08f, 0f, 0.36f, 0.075f, 0.085f, 0f, 25f, 0f, wood)
                rbox(b, 0f, -0.08f, 0f, 0.36f, 0.075f, 0.085f, 0f, -25f, 0f, leather)
                rbox(b, 0f, 0.05f, 0f, 0.16f, 0.18f, 0.16f, 0f, 45f, 0f, TileId.SWATCH_FIRE, 0.92f)
                box(b, 0f, 0.16f, 0f, 0.085f, 0.11f, 0.085f, TileId.SWATCH_GOLD, 0.98f)
            }
            ItemId.ITEM_BEAR_TRAP -> {
                box(b, 0f, -0.06f, 0f, 0.34f, 0.048f, 0.32f, iron)
                box(b, 0f, -0.03f, 0f, 0.14f, 0.055f, 0.14f, crimson)
                box(b, -0.14f, -0.01f, 0f, 0.045f, 0.09f, 0.26f, steel)
                box(b, 0.14f, -0.01f, 0f, 0.045f, 0.09f, 0.26f, steel)
            }
            ItemId.ITEM_NAILBOARD_TRAP -> {
                box(b, 0f, -0.06f, 0f, 0.36f, 0.052f, 0.28f, wood)
                for (dx in floatArrayOf(-0.11f, 0f, 0.11f)) {
                    for (dz in floatArrayOf(-0.07f, 0.07f)) {
                        box(b, dx, 0.02f, dz, 0.028f, 0.12f, 0.028f, steel)
                    }
                }
            }
            ItemId.ITEM_CALTROPS -> {
                for (dx in floatArrayOf(-0.09f, 0.09f)) {
                    rbox(b, dx, -0.02f, 0.05f, 0.04f, 0.18f, 0.04f, 35f, 0f, 25f, steel)
                    rbox(b, dx, -0.02f, -0.05f, 0.04f, 0.18f, 0.04f, -35f, 0f, -25f, iron)
                }
            }
            ItemId.ITEM_TRIPWIRE_ALARM -> {
                box(b, -0.14f, 0.02f, 0f, 0.055f, 0.22f, 0.055f, iron)
                box(b, 0.14f, 0.02f, 0f, 0.055f, 0.22f, 0.055f, iron)
                box(b, 0f, 0.05f, 0f, 0.30f, 0.022f, 0.022f, TileId.SWATCH_GOLD, 0.45f)
                box(b, -0.14f, 0.14f, 0f, 0.08f, 0.07f, 0.08f, crimson, 0.40f)
            }
            ItemId.ITEM_SOLAR_PANEL -> {
                box(b, 0f, -0.12f, 0f, 0.28f, 0.05f, 0.24f, iron)
                box(b, 0f, -0.02f, 0f, 0.065f, 0.18f, 0.065f, steel)
                rbox(b, 0f, 0.08f, 0f, 0.40f, 0.042f, 0.30f, 28f, 0f, 0f, CddaTileId.SOLAR_PANEL, 0.15f)
            }
            ItemId.ITEM_POWERED_WORKLIGHT -> {
                box(b, 0f, -0.06f, 0f, 0.06f, 0.34f, 0.06f, iron)
                box(b, 0f, -0.22f, 0f, 0.26f, 0.04f, 0.26f, TileId.SWATCH_GOLD)
                box(b, 0f, 0.14f, -0.01f, 0.28f, 0.16f, 0.10f, iron)
                box(b, 0f, 0.14f, 0.046f, 0.24f, 0.12f, 0.022f, ivory, 0.90f)
            }
            ItemId.ITEM_RAIN_FUNNEL -> {
                box(b, 0f, -0.12f, 0f, 0.24f, 0.14f, 0.24f, TileId.SWATCH_TIDE)
                box(b, 0f, 0.02f, 0f, 0.12f, 0.12f, 0.12f, steel)
                box(b, 0f, 0.12f, 0f, 0.34f, 0.09f, 0.34f, iron)
            }
            ItemId.ITEM_SMOKING_RACK -> {
                box(b, -0.15f, -0.01f, 0f, 0.055f, 0.34f, 0.055f, wood)
                box(b, 0.15f, -0.01f, 0f, 0.055f, 0.34f, 0.055f, wood)
                box(b, 0f, 0.06f, 0f, 0.34f, 0.042f, 0.20f, steel)
                box(b, 0f, -0.09f, 0f, 0.24f, 0.055f, 0.16f, TileId.SWATCH_FIRE, 0.45f)
            }
            ItemId.ITEM_BUTCHER_RACK -> {
                box(b, -0.17f, 0f, 0f, 0.058f, 0.38f, 0.058f, wood)
                box(b, 0.17f, 0f, 0f, 0.058f, 0.38f, 0.058f, wood)
                box(b, 0f, 0.17f, 0f, 0.40f, 0.055f, 0.065f, leather)
                box(b, -0.07f, 0.11f, 0f, 0.028f, 0.09f, 0.028f, steel)
                box(b, 0.07f, 0.11f, 0f, 0.028f, 0.09f, 0.028f, steel)
            }
        }
    }
}
