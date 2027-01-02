package com.example.game.core

import kotlin.random.Random

/**
 * District-aware loot tables for CDDA urban containers (Supply Crate, Metal Locker, Store Shelf, Tool Bin).
 * Strictly returns CDDA-scoped items only — zero fantasy/Skyblock items can ever roll here.
 */
object CddaLootTables {
    data class Drop(val itemId: Int, val count: Int)

    private data class PoolEntry(val itemId: Int, val min: Int, val max: Int, val weight: Int)

    fun rollLoot(containerBlockId: Byte, district: UrbanDistrict, rng: Random): List<Drop> =
        rollPoiLoot(containerBlockId, district, OvermapSpecialKind.NONE, rng)

    /**
     * POI-aware loot roll used when opening containers inside named Overmap landmarks.
     * Falls back cleanly to standard district pools when [special] is not a specialized POI.
     */
    fun rollPoiLoot(
        containerBlockId: Byte,
        district: UrbanDistrict,
        special: OvermapSpecialKind,
        rng: Random,
    ): List<Drop> {
        val pool = poiPoolFor(special, containerBlockId) ?: poolFor(containerBlockId, district)
        val rollCount = when (containerBlockId) {
            BlockId.SECURITY_SAFE -> 4
            BlockId.COMPUTER_TERMINAL -> 4
            BlockId.SUPPLY_CRATE -> 3
            BlockId.STORE_SHELF -> 3
            BlockId.CDDA_BOOKSHELF, BlockId.BOOKSHELF -> 3
            BlockId.DRESSER_CABINET -> 3
            else -> 2
        }
        val totalWeight = pool.sumOf { it.weight }.coerceAtLeast(1)
        val out = ArrayList<Drop>(rollCount)
        repeat(rollCount) {
            var pick = rng.nextInt(totalWeight)
            var chosen = pool.first()
            for (entry in pool) {
                pick -= entry.weight
                if (pick < 0) {
                    chosen = entry
                    break
                }
            }
            val qty = if (chosen.max > chosen.min) rng.nextInt(chosen.min, chosen.max + 1) else chosen.min
            out.add(Drop(chosen.itemId, qty))
        }
        return out
    }

    private fun poiPoolFor(special: OvermapSpecialKind, containerBlockId: Byte): List<PoolEntry>? = when (special) {
        OvermapSpecialKind.PHARMACY -> listOf(
            PoolEntry(ItemId.BANDAGE, 2, 5, 22),
            PoolEntry(ItemId.ANTISEPTIC_VIAL, 1, 3, 20),
            PoolEntry(ItemId.PAINKILLERS, 2, 4, 20),
            PoolEntry(ItemId.ANTIBIOTICS, 1, 3, 18),
            PoolEntry(ItemId.MEDKIT, 1, 2, 14),
            PoolEntry(ItemId.TRAUMA_KIT, 1, 1, 10),
            PoolEntry(ItemId.COLD_FLU_MEDS, 1, 3, 16),
            PoolEntry(ItemId.COUGH_SYRUP, 1, 2, 14),
            PoolEntry(ItemId.RESCUE_INHALER, 1, 2, 14),
            PoolEntry(ItemId.THERMOMETER, 1, 1, 10),
            PoolEntry(ItemId.POTASSIUM_IODIDE, 1, 3, 12),
            PoolEntry(ItemId.PRUSSIAN_BLUE, 1, 2, 9),
            PoolEntry(ItemId.CODEINE_TABS, 1, 3, 10),
            PoolEntry(ItemId.MORPHINE_AUTOINJECTOR, 1, 2, if (containerBlockId == BlockId.SECURITY_SAFE) 16 else 6),
            PoolEntry(ItemId.CHARCOAL_TABS, 1, 3, 12),
            PoolEntry(ItemId.ANTIPARASITIC_MEDS, 1, 2, 11),
            PoolEntry(ItemId.TOURNIQUET, 1, 2, 12),
            PoolEntry(ItemId.HEMOSTATIC_POWDER, 1, 2, 10),
            PoolEntry(ItemId.FOLDER_PHARMA_DOSSIER, 1, 1, 9),
        )
        OvermapSpecialKind.GUN_STORE -> listOf(
            PoolEntry(ItemId.PISTOL, 1, 1, 12),
            PoolEntry(ItemId.SHOTGUN, 1, 1, 10),
            PoolEntry(ItemId.RIFLE, 1, 1, 8),
            PoolEntry(ItemId.SMG, 1, 1, if (containerBlockId == BlockId.SECURITY_SAFE) 12 else 4),
            PoolEntry(ItemId.AMMO_9MM, 10, 24, 22),
            PoolEntry(ItemId.SHOTGUN_SHELLS, 6, 16, 20),
            PoolEntry(ItemId.RIFLE_ROUNDS, 8, 18, 18),
            PoolEntry(ItemId.AMMO_9MM_AP, 6, 14, 12),
            PoolEntry(ItemId.RIFLE_ROUNDS_AP, 6, 12, 11),
            PoolEntry(ItemId.SHOTGUN_SLUGS_AP, 4, 10, 10),
            PoolEntry(ItemId.MAG_9MM, 1, 2, 14),
            PoolEntry(ItemId.MAG_RIFLE, 1, 2, 12),
            PoolEntry(ItemId.GUN_CLEANING_KIT, 1, 1, 14),
            PoolEntry(ItemId.BOOK_GUNSMITH_DIGEST, 1, 1, 11),
            PoolEntry(ItemId.MOD_REFLEX_SIGHT, 1, 1, 8),
            PoolEntry(ItemId.MOD_SUPPRESSOR, 1, 1, 7),
            PoolEntry(ItemId.MOD_EXTENDED_MAG, 1, 1, 7),
            PoolEntry(ItemId.AMMO_CAN, 1, 1, 10),
            PoolEntry(ItemId.EARPLUGS, 1, 2, 12),
            PoolEntry(ItemId.PISTOL_HOLSTER, 1, 1, 10),
            PoolEntry(ItemId.COMPOUND_CROSSBOW, 1, 1, 7),
            PoolEntry(ItemId.STEEL_BOLT, 6, 12, 12),
        )
        OvermapSpecialKind.HARDWARE_STORE -> listOf(
            PoolEntry(ItemId.SCRAP_METAL, 3, 6, 20),
            PoolEntry(ItemId.NAILS, 6, 14, 22),
            PoolEntry(ItemId.STEEL_HARDWARE, 3, 6, 18),
            PoolEntry(ItemId.WRENCH, 1, 1, 14),
            PoolEntry(ItemId.CROWBAR, 1, 1, 12),
            PoolEntry(ItemId.SCREWDRIVER, 1, 1, 15),
            PoolEntry(ItemId.DUCT_TAPE, 1, 3, 18),
            PoolEntry(ItemId.COPPER_WIRE, 2, 5, 16),
            PoolEntry(ItemId.BATTERY, 2, 4, 14),
            PoolEntry(ItemId.RUBBER, 2, 4, 12),
            PoolEntry(ItemId.TOOLBOX, 1, 1, 10),
            PoolEntry(ItemId.ITEM_EXTENSION_CABLE, 1, 2, 14),
            PoolEntry(ItemId.ITEM_SOLAR_PANEL, 1, 1, 7),
            PoolEntry(ItemId.ITEM_BATTERY_BANK, 1, 1, 7),
            PoolEntry(ItemId.ITEM_WELDING_RIG, 1, 1, 5),
            PoolEntry(ItemId.BOOK_WORKSHOP_MANUAL, 1, 1, 10),
            PoolEntry(ItemId.STEEL_PLOW, 1, 1, 6),
            PoolEntry(ItemId.SOLVENT_BOTTLE, 1, 2, 10),
            PoolEntry(ItemId.TETHER_ROPE, 1, 2, 12),
            PoolEntry(ItemId.IRON_AXE, 1, 1, 7),
            PoolEntry(ItemId.IRON_SHOVEL, 1, 1, 7),
        )
        OvermapSpecialKind.LIBRARY -> listOf(
            PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 18),
            PoolEntry(ItemId.BOOK_WORKSHOP_MANUAL, 1, 1, 16),
            PoolEntry(ItemId.BOOK_TAILORING_MAGAZINE, 1, 1, 16),
            PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 18),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 16),
            PoolEntry(ItemId.BOOK_MECHANICS_MANUAL, 1, 1, 16),
            PoolEntry(ItemId.BOOK_GUNSMITH_DIGEST, 1, 1, 14),
            PoolEntry(ItemId.BOOK_MA_BRAWLING, 1, 1, 10),
            PoolEntry(ItemId.BOOK_MA_BOXING, 1, 1, 10),
            PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 9),
            PoolEntry(ItemId.BOOK_MA_ESKRIMA, 1, 1, 9),
            PoolEntry(ItemId.BOOK_MA_SWORDSMANSHIP, 1, 1, 8),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 10),
            PoolEntry(ItemId.BIFOCALS, 1, 1, 7),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 1, 10),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 8),
        )
        OvermapSpecialKind.CHURCH -> listOf(
            PoolEntry(ItemId.BANDAGE, 1, 3, 18),
            PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 18),
            PoolEntry(ItemId.CANNED_FOOD, 1, 2, 18),
            PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 12),
            PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 12),
            PoolEntry(ItemId.SOAP_BAR, 1, 2, 14),
            PoolEntry(ItemId.GLOWSTICK, 1, 2, 12),
            PoolEntry(ItemId.LAMP_OIL, 1, 2, 14),
            PoolEntry(ItemId.ALCOHOL_BOTTLE, 1, 1, 10),
            PoolEntry(ItemId.THERMAL_UNDERSHIRT, 1, 1, 10),
            PoolEntry(ItemId.HIKING_PACK, 1, 1, 7),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 9),
        )
        OvermapSpecialKind.POLICE_STATION -> listOf(
            PoolEntry(ItemId.PISTOL, 1, 1, 12),
            PoolEntry(ItemId.SHOTGUN, 1, 1, 10),
            PoolEntry(ItemId.SMG, 1, 1, if (containerBlockId == BlockId.SECURITY_SAFE) 14 else 6),
            PoolEntry(ItemId.AMMO_9MM, 10, 22, 20),
            PoolEntry(ItemId.SHOTGUN_SHELLS, 6, 14, 18),
            PoolEntry(ItemId.AMMO_9MM_AP, 6, 12, 11),
            PoolEntry(ItemId.KEVLAR_VEST, 1, 1, 11),
            PoolEntry(ItemId.STEEL_HELMET, 1, 1, 10),
            PoolEntry(ItemId.TACTICAL_GLOVES, 1, 1, 12),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 12),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 12),
            PoolEntry(ItemId.LOCKPICK_KIT, 1, 1, 10),
            PoolEntry(ItemId.PISTOL_HOLSTER, 1, 1, 12),
            PoolEntry(ItemId.TACTICAL_POUCH, 1, 1, 10),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 9),
            PoolEntry(ItemId.SMOKE_GRENADE, 1, 2, 10),
            PoolEntry(ItemId.TOURNIQUET, 1, 2, 11),
            PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 8),
        )
        OvermapSpecialKind.FIRE_STATION -> listOf(
            PoolEntry(ItemId.IRON_AXE, 1, 1, 16),
            PoolEntry(ItemId.CROWBAR, 1, 1, 16),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 16),
            PoolEntry(ItemId.STEEL_HELMET, 1, 1, 12),
            PoolEntry(ItemId.RUBBER_BOOTS, 1, 1, 14),
            PoolEntry(ItemId.INSULATED_GLOVES, 1, 1, 14),
            PoolEntry(ItemId.TRAUMA_KIT, 1, 1, 12),
            PoolEntry(ItemId.MEDKIT, 1, 2, 14),
            PoolEntry(ItemId.BANDAGE, 2, 4, 18),
            PoolEntry(ItemId.TOURNIQUET, 1, 2, 12),
            PoolEntry(ItemId.WATER_JERRYCAN, 1, 1, 12),
            PoolEntry(ItemId.FUEL_CAN, 1, 2, 14),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 14),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 11),
            PoolEntry(ItemId.GLOWSTICK, 2, 4, 12),
            PoolEntry(ItemId.TETHER_ROPE, 1, 2, 12),
        )
        OvermapSpecialKind.SCHOOL -> listOf(
            PoolEntry(ItemId.CANNED_FOOD, 1, 3, 20),
            PoolEntry(ItemId.WATER_BOTTLE, 1, 3, 20),
            PoolEntry(ItemId.BANDAGE, 1, 2, 14),
            PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 12),
            PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 12),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 10),
            PoolEntry(ItemId.BOOK_MA_BOXING, 1, 1, 9),
            PoolEntry(ItemId.HIKING_PACK, 1, 1, 10),
            PoolEntry(ItemId.DUFFEL_BAG, 1, 1, 10),
            PoolEntry(ItemId.THERMAL_UNDERSHIRT, 1, 1, 11),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 11),
            PoolEntry(ItemId.BATTERY, 1, 3, 12),
            PoolEntry(ItemId.GLOWSTICK, 1, 2, 10),
            PoolEntry(ItemId.ENERGY_DRINK, 1, 2, 11),
            PoolEntry(ItemId.RESCUE_INHALER, 1, 1, 10),
        )
        OvermapSpecialKind.SHOPPING_MALL -> listOf(
            PoolEntry(ItemId.CANNED_FOOD, 2, 4, 20),
            PoolEntry(ItemId.CANNED_STEW, 1, 3, 16),
            PoolEntry(ItemId.WATER_BOTTLE, 2, 4, 18),
            PoolEntry(ItemId.ENERGY_DRINK, 1, 3, 14),
            PoolEntry(ItemId.BREWED_COFFEE, 1, 2, 12),
            PoolEntry(ItemId.LEATHER_JACKET, 1, 1, 11),
            PoolEntry(ItemId.THERMAL_UNDERSHIRT, 1, 1, 11),
            PoolEntry(ItemId.HIKING_PACK, 1, 1, 12),
            PoolEntry(ItemId.DUFFEL_BAG, 1, 1, 12),
            PoolEntry(ItemId.TACTICAL_POUCH, 1, 1, 10),
            PoolEntry(ItemId.MED_POUCH, 1, 1, 10),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 12),
            PoolEntry(ItemId.BATTERY, 2, 4, 14),
            PoolEntry(ItemId.DUCT_TAPE, 1, 2, 12),
            PoolEntry(ItemId.SOAP_BAR, 1, 2, 12),
            PoolEntry(ItemId.LIQUID_DETERGENT, 1, 1, 10),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 9),
            PoolEntry(ItemId.CIGARETTES, 1, 2, 9),
            PoolEntry(ItemId.BEER_CAN, 1, 3, 10),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 9),
            PoolEntry(ItemId.LOCKPICK_KIT, 1, 1, 8),
            PoolEntry(ItemId.BOOK_TAILORING_MAGAZINE, 1, 1, 9),
            PoolEntry(ItemId.ITEM_EXTENSION_CABLE, 1, 1, 9),
        )
        OvermapSpecialKind.PRISON -> listOf(
            PoolEntry(ItemId.KEVLAR_VEST, 1, 1, 14),
            PoolEntry(ItemId.KEVLAR_PLATE, 1, 2, 12),
            PoolEntry(ItemId.STEEL_HELMET, 1, 1, 13),
            PoolEntry(ItemId.TACTICAL_GLOVES, 1, 1, 13),
            PoolEntry(ItemId.SHOTGUN, 1, 1, 12),
            PoolEntry(ItemId.RIFLE, 1, 1, 9),
            PoolEntry(ItemId.SMG, 1, 1, 8),
            PoolEntry(ItemId.SHOTGUN_SHELLS, 8, 18, 20),
            PoolEntry(ItemId.RIFLE_ROUNDS, 8, 18, 18),
            PoolEntry(ItemId.AMMO_9MM, 10, 22, 18),
            PoolEntry(ItemId.SMOKE_GRENADE, 1, 2, 12),
            PoolEntry(ItemId.C4_BREACHING_CHARGE, 1, 1, 7),
            PoolEntry(ItemId.LOCKPICK_KIT, 1, 2, 12),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 12),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 11),
            PoolEntry(ItemId.COMBAT_STIM_INJECTOR, 1, 1, 8),
            PoolEntry(ItemId.TRAUMA_KIT, 1, 1, 10),
            PoolEntry(ItemId.BOOK_MA_BRAWLING, 1, 1, 10),
            PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 10),
        )
        OvermapSpecialKind.MINE -> listOf(
            PoolEntry(ItemId.IRON_PICKAXE, 1, 1, 18),
            PoolEntry(ItemId.IRON_SHOVEL, 1, 1, 14),
            PoolEntry(ItemId.COAL, 4, 10, 22),
            PoolEntry(ItemId.IRON_INGOT, 2, 6, 18),
            PoolEntry(ItemId.COPPER_INGOT, 2, 5, 16),
            PoolEntry(ItemId.STEEL_HARDWARE, 3, 6, 16),
            PoolEntry(ItemId.SCRAP_METAL, 3, 6, 16),
            PoolEntry(ItemId.REFINED_ALLOY, 1, 3, 12),
            PoolEntry(ItemId.GLOWSTICK, 2, 5, 18),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 14),
            PoolEntry(ItemId.BATTERY, 2, 4, 14),
            PoolEntry(ItemId.STEEL_HELMET, 1, 1, 11),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 11),
            PoolEntry(ItemId.C4_BREACHING_CHARGE, 1, 2, 9),
            PoolEntry(ItemId.FUEL_CAN, 1, 2, 12),
            PoolEntry(ItemId.TETHER_ROPE, 1, 2, 14),
            PoolEntry(ItemId.CHARCOAL_FUEL, 2, 5, 12),
        )
        OvermapSpecialKind.LANDFILL -> listOf(
            PoolEntry(ItemId.SCRAP_METAL, 4, 8, 22),
            PoolEntry(ItemId.PLASTIC_SCRAP, 4, 8, 20),
            PoolEntry(ItemId.RUBBER, 3, 6, 18),
            PoolEntry(ItemId.COPPER_WIRE, 2, 5, 16),
            PoolEntry(ItemId.NAILS, 4, 10, 16),
            PoolEntry(ItemId.BATTERY, 1, 3, 14),
            PoolEntry(ItemId.EMPTY_BOTTLE, 2, 4, 14),
            PoolEntry(ItemId.CHEMICAL_CAN, 1, 2, 11),
            PoolEntry(ItemId.SOLVENT_BOTTLE, 1, 2, 12),
            PoolEntry(ItemId.ACID_BOTTLE, 1, 2, 11),
            PoolEntry(ItemId.BLEACH_BOTTLE, 1, 2, 11),
            PoolEntry(ItemId.AMMONIA_BOTTLE, 1, 2, 10),
            PoolEntry(ItemId.RUBBER_BOOTS, 1, 1, 12),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 10),
            PoolEntry(ItemId.HAZMAT_SUIT, 1, 1, 5),
            PoolEntry(ItemId.FUEL_CAN, 1, 2, 12),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 2, 11),
        )
        OvermapSpecialKind.NUCLEAR_PLANT -> listOf(
            PoolEntry(ItemId.GEIGER_COUNTER, 1, 1, 20),
            PoolEntry(ItemId.HAZMAT_SUIT, 1, 1, 14),
            PoolEntry(ItemId.POTASSIUM_IODIDE, 2, 4, 20),
            PoolEntry(ItemId.PRUSSIAN_BLUE, 1, 3, 18),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 16),
            PoolEntry(ItemId.INSULATED_GLOVES, 1, 1, 14),
            PoolEntry(ItemId.RUBBER_BOOTS, 1, 1, 14),
            PoolEntry(ItemId.REFINED_ALLOY, 2, 4, 18),
            PoolEntry(ItemId.STEEL_HARDWARE, 3, 6, 16),
            PoolEntry(ItemId.BATTERY, 2, 5, 16),
            PoolEntry(ItemId.ITEM_BATTERY_BANK, 1, 1, 10),
            PoolEntry(ItemId.ITEM_EXTENSION_CABLE, 1, 3, 14),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 12),
            PoolEntry(ItemId.CBM_POWER_STORAGE, 1, 1, 8),
            PoolEntry(ItemId.CBM_CLIMATE_CONTROL, 1, 1, 7),
            PoolEntry(ItemId.CBM_BLOOD_FILTER, 1, 1, 8),
            PoolEntry(ItemId.FUEL_CAN, 1, 2, 11),
            PoolEntry(ItemId.WRENCH, 1, 1, 11),
        )
        else -> null
    }

    /**
     * Returns relevant CDDA crafting materials salvaged whenever any CDDA block or container is dismantled.
     */
    fun dismantleDropsFor(blockId: Byte, rng: Random): List<Drop> {
        val out = ArrayList<Drop>(3)
        fun add(itemId: Int, min: Int, max: Int) {
            val q = if (max > min) rng.nextInt(min, max + 1) else min
            if (q > 0) out.add(Drop(itemId, q))
        }
        when (blockId) {
            BlockId.SUPPLY_CRATE -> { add(ItemId.WOOD_PLANK, 1, 3); add(ItemId.NAILS, 2, 5) }
            BlockId.STORE_SHELF -> { add(ItemId.WOOD_PLANK, 1, 2); add(ItemId.PLASTIC_SCRAP, 1, 2); add(ItemId.NAILS, 1, 3) }
            BlockId.PARK_BENCH -> { add(ItemId.WOOD_PLANK, 2, 4); add(ItemId.NAILS, 2, 4) }
            BlockId.PLYWOOD_BARRICADE -> { add(ItemId.WOOD_PLANK, 2, 3); add(ItemId.NAILS, 2, 5) }
            BlockId.COMMERCIAL_AWNING -> { add(ItemId.CLOTH_RAG, 2, 3); add(ItemId.PLASTIC_SCRAP, 1, 2); add(ItemId.KINDLING, 0, 1) }
            BlockId.CRACKED_GLASS -> add(ItemId.GLASS_SHARD, 2, 3)
            BlockId.CORRUGATED_STEEL -> { add(ItemId.SCRAP_METAL, 2, 3); add(ItemId.NAILS, 1, 3) }
            BlockId.SCRAP_PANEL -> { add(ItemId.SCRAP_METAL, 2, 4); add(ItemId.COPPER_WIRE, 0, 1); add(ItemId.BROKEN_ELECTRONICS, 0, 1) }
            BlockId.CHAINLINK_FENCE -> { add(ItemId.SCRAP_METAL, 1, 2); add(ItemId.COPPER_WIRE, 1, 2) }
            BlockId.METAL_LOCKER -> { add(ItemId.SCRAP_METAL, 2, 3); add(ItemId.PLASTIC_SCRAP, 0, 1) }
            BlockId.TOOL_BIN -> { add(ItemId.SCRAP_METAL, 2, 3); add(ItemId.NAILS, 2, 4); add(ItemId.BROKEN_ELECTRONICS, 0, 1) }
            BlockId.URBAN_BRICK -> { add(BlockId.RUBBLE.toInt() and 0xFF, 1, 2); add(ItemId.SCRAP_METAL, 1, 1) }
            BlockId.CINDER_BLOCK -> { add(BlockId.RUBBLE.toInt() and 0xFF, 1, 2); add(ItemId.NAILS, 0, 2) }
            BlockId.SIDEWALK -> { add(BlockId.RUBBLE.toInt() and 0xFF, 1, 1); add(ItemId.PLASTIC_SCRAP, 0, 1) }
            BlockId.INDUSTRIAL_FLOOR -> { add(ItemId.SCRAP_METAL, 1, 2); add(ItemId.RUBBER, 0, 1); add(ItemId.BROKEN_ELECTRONICS, 1, 1) }
            BlockId.ASPHALT, BlockId.ASPHALT_STRIPE -> { add(ItemId.RUBBER, 1, 2); add(BlockId.RUBBLE.toInt() and 0xFF, 1, 1) }
            BlockId.DRYWALL -> { add(ItemId.WOOD_PLANK, 1, 2); add(ItemId.COPPER_WIRE, 1, 2); add(ItemId.BROKEN_ELECTRONICS, 0, 1) }
            BlockId.RUBBLE -> { add(ItemId.SCRAP_METAL, 1, 2); add(ItemId.GLASS_SHARD, 0, 1); add(ItemId.KINDLING, 1, 2) }
            BlockId.RUBBLE_PILE -> { add(ItemId.SCRAP_METAL, 0, 1); add(ItemId.GLASS_SHARD, 0, 1); add(ItemId.KINDLING, 0, 1) }
            BlockId.DEAD_TURF -> { add(ItemId.KINDLING, 1, 2); add(ItemId.WILD_HERBS, 1, 2); add(ItemId.CLOTH_RAG, 0, 1) }
            BlockId.FORAGE_BUSH_FULL -> { add(ItemId.KINDLING, 2, 2); add(ItemId.WILD_BERRIES, 0, 1) }
            BlockId.FORAGE_BUSH_BARE -> { add(ItemId.KINDLING, 1, 1) }
            BlockId.CROP_ROW -> { add(ItemId.WILD_HERBS, 1, 2); add(ItemId.WILD_BERRIES, 0, 1) }
            BlockId.SWAMP_REEDS -> { add(ItemId.KINDLING, 1, 2); add(ItemId.WILD_HERBS, 0, 1) }
            BlockId.WILD_GRASS_TUFT -> { add(ItemId.KINDLING, 0, 1); add(ItemId.WILD_HERBS, 0, 1) }
            BlockId.PASTURE_TURF -> { add(ItemId.KINDLING, 1, 1); add(ItemId.WILD_HERBS, 0, 1) }
            BlockId.FARM_LOAM -> { add(ItemId.WILD_HERBS, 1, 1) }
            BlockId.SWAMP_MUD -> { add(ItemId.WILD_HERBS, 0, 1); add(ItemId.KINDLING, 0, 1) }
            BlockId.BARN_PLANK, BlockId.BRIDGE_DECK -> { add(ItemId.WOOD_PLANK, 1, 3); add(ItemId.NAILS, 1, 2) }
            BlockId.SECURITY_SAFE -> { add(ItemId.REFINED_ALLOY, 1, 2); add(ItemId.STEEL_HARDWARE, 2, 4); add(ItemId.SCRAP_METAL, 2, 4) }
            BlockId.REINFORCED_FRAME -> { add(ItemId.REFINED_ALLOY, 1, 2); add(ItemId.STEEL_HARDWARE, 2, 3); add(ItemId.SCRAP_METAL, 1, 2) }
            BlockId.SNARE_TRAP -> { add(ItemId.SCRAP_METAL, 1, 2); add(ItemId.COPPER_WIRE, 1, 2); add(ItemId.STEEL_HARDWARE, 0, 1) }
            BlockId.CAMPFIRE -> { add(ItemId.KINDLING, 1, 2); add(ItemId.TINDER_BUNDLE, 0, 1) }
            BlockId.COMPUTER_TERMINAL -> { add(ItemId.CIRCUIT_BOARD, 1, 2); add(ItemId.BROKEN_ELECTRONICS, 1, 2); add(ItemId.COPPER_WIRE, 1, 3) }
            BlockId.CONCRETE_BRICK -> { add(BlockId.RUBBLE.toInt() and 0xFF, 1, 2); add(ItemId.SCRAP_METAL, 0, 1) }
            BlockId.SUBWAY_RAIL -> { add(ItemId.SCRAP_METAL, 1, 3); add(ItemId.STEEL_HARDWARE, 1, 2) }
            BlockId.THIRD_RAIL -> { add(ItemId.COPPER_WIRE, 2, 4); add(ItemId.SCRAP_METAL, 1, 2) }
            BlockId.MANHOLE_HATCH -> { add(ItemId.SCRAP_METAL, 2, 4); add(ItemId.STEEL_HARDWARE, 1, 2) }
            BlockId.EMERGENCY_LIGHT_RED -> { add(ItemId.BROKEN_ELECTRONICS, 1, 2); add(ItemId.GLASS_SHARD, 1, 1); add(ItemId.BATTERY, 0, 1) }
            BlockId.LAB_FLUORESCENT -> { add(ItemId.CIRCUIT_BOARD, 1, 1); add(ItemId.GLASS_SHARD, 1, 2); add(ItemId.COPPER_WIRE, 1, 2) }
            BlockId.CEILING_LAMP -> { add(ItemId.CIRCUIT_BOARD, 1, 1); add(ItemId.GLASS_SHARD, 1, 1); add(ItemId.COPPER_WIRE, 0, 1) }
            BlockId.WOODEN_CHAIR -> { add(ItemId.WOOD_PLANK, 1, 2); add(ItemId.NAILS, 2, 3) }
            BlockId.SOFA_COUCH -> { add(ItemId.WOOD_PLANK, 2, 3); add(ItemId.CLOTH_RAG, 2, 4); add(ItemId.NAILS, 1, 2) }
            BlockId.BED_FRAME -> { add(ItemId.WOOD_PLANK, 2, 3); add(ItemId.CLOTH_RAG, 2, 3); add(ItemId.NAILS, 2, 4) }
            BlockId.KITCHEN_COUNTER -> { add(ItemId.WOOD_PLANK, 2, 3); add(ItemId.NAILS, 2, 4); add(ItemId.PLASTIC_SCRAP, 1, 1) }
            BlockId.DRESSER_CABINET -> { add(ItemId.WOOD_PLANK, 2, 3); add(ItemId.NAILS, 2, 4) }
            BlockId.OFFICE_DESK -> { add(ItemId.WOOD_PLANK, 2, 3); add(ItemId.NAILS, 2, 3); add(ItemId.STEEL_HARDWARE, 0, 1) }
            BlockId.BATHTUB -> { add(ItemId.SCRAP_METAL, 2, 4); add(ItemId.STEEL_HARDWARE, 1, 2) }
            BlockId.METAL_GRATE -> { add(ItemId.SCRAP_METAL, 1, 3); add(ItemId.NAILS, 1, 2) }
            BlockId.BUNKER_DOOR -> { add(ItemId.REFINED_ALLOY, 2, 3); add(ItemId.STEEL_HARDWARE, 2, 4) }
            BlockId.GLOWSTICK_TORCH -> add(ItemId.GLOWSTICK, 1, 1)
            else -> {
                val def = BlockRegistry.get(blockId)
                if (def.sound == SoundKind.WOOD) {
                    add(ItemId.WOOD_PLANK, 1, 2)
                    add(ItemId.NAILS, 0, 2)
                } else if (def.dropItemId > 0) {
                    add(def.dropItemId, def.dropMin.coerceAtLeast(1), def.dropMax.coerceAtLeast(def.dropMin.coerceAtLeast(1)))
                }
            }
        }
        return out
    }

    private fun poolFor(containerBlockId: Byte, district: UrbanDistrict): List<PoolEntry> = when (containerBlockId) {
        BlockId.SECURITY_SAFE -> listOf(
            PoolEntry(ItemId.REFINED_ALLOY, 1, 3, 18),
            PoolEntry(ItemId.LOCKPICK_KIT, 1, 1, 10),
            PoolEntry(ItemId.ANTISEPTIC_VIAL, 1, 2, 14),
            PoolEntry(ItemId.TRAUMA_KIT, 1, 1, 10),
            PoolEntry(ItemId.CIRCUIT_BOARD, 1, 2, 14),
            PoolEntry(ItemId.ENGINE_PART, 1, 2, 12),
            PoolEntry(ItemId.CHEMICAL_REAGENT, 1, 3, 14),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 8),
            PoolEntry(ItemId.AMMO_9MM, 8, 18, 16),
            PoolEntry(ItemId.RIFLE_ROUNDS, 6, 14, 14),
            PoolEntry(ItemId.GRENADE_40MM, 1, 3, 10),
            PoolEntry(ItemId.SMG, 1, 1, 6),
            PoolEntry(ItemId.MEDKIT, 1, 1, 10),
            PoolEntry(ItemId.PAINKILLERS, 2, 4, 12),
            PoolEntry(ItemId.ANTIBIOTICS, 1, 3, 12),
            PoolEntry(ItemId.SPLINT, 1, 2, 8),
            PoolEntry(ItemId.LAB_BLUEPRINT, 1, 1, 10),
            PoolEntry(ItemId.METRO_MAP, 1, 1, 8),
            PoolEntry(ItemId.GLOWSTICK, 2, 4, 10),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 8),
            PoolEntry(ItemId.GUN_CLEANING_KIT, 1, 1, 10),
            PoolEntry(ItemId.MAG_SMG, 1, 1, 10),
            PoolEntry(ItemId.MAG_RIFLE, 1, 1, 10),
            PoolEntry(ItemId.FOLDER_MILITARY_ORDNANCE, 1, 1, 8),
            PoolEntry(ItemId.FOLDER_PHARMA_DOSSIER, 1, 1, 8),
            PoolEntry(ItemId.BOOK_GUNSMITH_DIGEST, 1, 1, 8),
            PoolEntry(ItemId.KEVLAR_VEST, 1, 1, 6),
            PoolEntry(ItemId.STEEL_HELMET, 1, 1, 7),
            PoolEntry(ItemId.KEVLAR_PLATE, 1, 2, 10),
            PoolEntry(ItemId.ANESTHETIC_KIT, 1, 2, 12),
            PoolEntry(ItemId.CBM_POWER_STORAGE, 1, 1, 7),
            PoolEntry(ItemId.CBM_SUBDERMAL_ARMOR, 1, 1, 6),
            PoolEntry(ItemId.CBM_TARGETING, 1, 1, 6),
            PoolEntry(ItemId.CBM_PAINKILLER, 1, 1, 6),
            PoolEntry(ItemId.CBM_ADRENALINE, 1, 1, 5),
            PoolEntry(ItemId.CBM_BLOOD_FILTER, 1, 1, 6),
            PoolEntry(ItemId.MUTAGEN_VIAL, 1, 2, 9),
            PoolEntry(ItemId.SERUM_ALPHA, 1, 1, 6),
            PoolEntry(ItemId.SERUM_MEDICAL, 1, 1, 6),
            PoolEntry(ItemId.PURIFIER_VIAL, 1, 1, 8),
            PoolEntry(ItemId.C4_BREACHING_CHARGE, 1, 2, 7),
            PoolEntry(ItemId.SMOKE_GRENADE, 1, 2, 9),
            PoolEntry(ItemId.COMPOUND_CROSSBOW, 1, 1, 5),
            PoolEntry(ItemId.STEEL_BOLT, 6, 12, 9),
            PoolEntry(ItemId.PISTOL_HOLSTER, 1, 1, 7),
            PoolEntry(ItemId.GEIGER_COUNTER, 1, 1, 8),
            PoolEntry(ItemId.PRUSSIAN_BLUE, 1, 3, 9),
            PoolEntry(ItemId.POTASSIUM_IODIDE, 1, 3, 9),
            PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 6),
            PoolEntry(ItemId.BOOK_MA_SWORDSMANSHIP, 1, 1, 5),
            PoolEntry(ItemId.AMMO_CAN, 1, 1, 6),
            PoolEntry(ItemId.MORPHINE_AUTOINJECTOR, 1, 2, 7),
            PoolEntry(ItemId.CODEINE_TABS, 1, 3, 8),
            PoolEntry(ItemId.AMPHETAMINE_PILLS, 1, 2, 6),
            PoolEntry(ItemId.THERMOMETER, 1, 1, 5),
        )
        BlockId.COMPUTER_TERMINAL -> listOf(
            PoolEntry(ItemId.CIRCUIT_BOARD, 2, 4, 20),
            PoolEntry(ItemId.BATTERY, 2, 4, 14),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 10),
            PoolEntry(ItemId.REFINED_ALLOY, 1, 3, 14),
            PoolEntry(ItemId.TRAUMA_KIT, 1, 1, 10),
            PoolEntry(ItemId.ANTISEPTIC_VIAL, 1, 2, 12),
            PoolEntry(ItemId.AMMO_9MM, 12, 24, 14),
            PoolEntry(ItemId.GRENADE_40MM, 2, 4, 12),
            PoolEntry(ItemId.SMG, 1, 1, 6),
            PoolEntry(ItemId.GRENADE_LAUNCHER, 1, 1, 4),
            PoolEntry(ItemId.LOCKPICK_KIT, 1, 1, 8),
            PoolEntry(ItemId.LAB_BLUEPRINT, 1, 1, 12),
            PoolEntry(ItemId.METRO_MAP, 1, 1, 10),
            PoolEntry(ItemId.FOLDER_LAB_SYNTHESIS, 1, 1, 12),
            PoolEntry(ItemId.FOLDER_MILITARY_ORDNANCE, 1, 1, 8),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 10),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 8),
            PoolEntry(ItemId.CBM_BATTERY_CHARGER, 1, 1, 7),
            PoolEntry(ItemId.CBM_CLIMATE_CONTROL, 1, 1, 7),
            PoolEntry(ItemId.CBM_METABOLIC, 1, 1, 7),
            PoolEntry(ItemId.CBM_MULTITOOL, 1, 1, 7),
            PoolEntry(ItemId.CBM_FLASHLIGHT, 1, 1, 8),
            PoolEntry(ItemId.CBM_SHOCK_ABSORB, 1, 1, 6),
            PoolEntry(ItemId.SERUM_BEAST, 1, 1, 7),
            PoolEntry(ItemId.SERUM_CHITIN, 1, 1, 7),
            PoolEntry(ItemId.MUTAGEN_VIAL, 1, 2, 10),
            PoolEntry(ItemId.PURIFIER_VIAL, 1, 1, 9),
            PoolEntry(ItemId.ANESTHETIC_KIT, 1, 2, 10),
            PoolEntry(ItemId.GEIGER_COUNTER, 1, 1, 11),
            PoolEntry(ItemId.PRUSSIAN_BLUE, 1, 3, 10),
            PoolEntry(ItemId.POTASSIUM_IODIDE, 1, 3, 10),
        )
        BlockId.TOOL_BIN -> listOf(
            PoolEntry(ItemId.SCRAP_METAL, 2, 5, 20),
            PoolEntry(ItemId.NAILS, 4, 10, 18),
            PoolEntry(ItemId.STEEL_HARDWARE, 2, 5, 16),
            PoolEntry(ItemId.IMPROVISED_LOCKPICK, 1, 2, 10),
            PoolEntry(ItemId.WRENCH, 1, 1, 6),
            PoolEntry(ItemId.ENGINE_PART, 1, 1, 8),
            PoolEntry(ItemId.COPPER_WIRE, 2, 4, 14),
            PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 2, 12),
            PoolEntry(ItemId.CIRCUIT_BOARD, 1, 1, 6),
            PoolEntry(ItemId.DUCT_TAPE, 1, 2, 12),
            PoolEntry(ItemId.BATTERY, 1, 2, 12),
            PoolEntry(ItemId.RUBBER, 1, 3, 10),
            PoolEntry(ItemId.CROWBAR, 1, 1, 4),
            PoolEntry(ItemId.GLOWSTICK, 1, 3, 8),
            PoolEntry(ItemId.METRO_MAP, 1, 1, 5),
            PoolEntry(ItemId.BOOK_WORKSHOP_MANUAL, 1, 1, 8),
            PoolEntry(ItemId.BOOK_MECHANICS_MANUAL, 1, 1, 7),
            PoolEntry(ItemId.GUN_CLEANING_KIT, 1, 1, 6),
            PoolEntry(ItemId.FUEL_CAN, 1, 2, 12),
            PoolEntry(ItemId.ITEM_BEAR_TRAP, 1, 1, 6),
            PoolEntry(ItemId.ITEM_CALTROPS, 1, 2, 7),
            PoolEntry(ItemId.ITEM_SOLAR_PANEL, 1, 1, 4),
            PoolEntry(ItemId.ITEM_BATTERY_BANK, 1, 1, 4),
            PoolEntry(ItemId.SCREWDRIVER, 1, 1, 11),
            PoolEntry(ItemId.COOKING_POT, 1, 1, 5),
            PoolEntry(ItemId.UTILITY_SHEATH, 1, 1, 7),
            PoolEntry(ItemId.WINDUP_NOISEMAKER, 1, 2, 7),
            PoolEntry(ItemId.TOOLBOX, 1, 1, 7),
            PoolEntry(ItemId.AMMO_CAN, 1, 1, 5),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 1, 8),
            PoolEntry(ItemId.SOLVENT_BOTTLE, 1, 2, 8),
            PoolEntry(ItemId.ACID_BOTTLE, 1, 1, 5),
            PoolEntry(ItemId.CHEMICAL_CAN, 1, 1, 5),
            PoolEntry(ItemId.ITEM_EXTENSION_CABLE, 1, 2, 9),
            PoolEntry(ItemId.ITEM_CROSSBOW_TRAP, 1, 1, 4),
            PoolEntry(ItemId.TETHER_ROPE, 1, 1, 6),
        )
        BlockId.STORE_SHELF -> listOf(
            PoolEntry(ItemId.CANNED_FOOD, 1, 3, 22),
            PoolEntry(ItemId.WATER_BOTTLE, 1, 3, 20),
            PoolEntry(ItemId.BANDAGE, 1, 2, 12),
            PoolEntry(ItemId.ANTISEPTIC_VIAL, 1, 1, 8),
            PoolEntry(ItemId.CHEMICAL_REAGENT, 1, 2, 8),
            PoolEntry(ItemId.PLASTIC_SCRAP, 2, 4, 12),
            PoolEntry(ItemId.EMPTY_CAN, 1, 3, 10),
            PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 1, 8),
            PoolEntry(ItemId.BATTERY, 1, 2, 10),
            PoolEntry(ItemId.MEDKIT, 1, 1, 6),
            PoolEntry(ItemId.WILD_HERBS, 1, 2, 6),
            PoolEntry(ItemId.CANNED_STEW, 1, 2, 10),
            PoolEntry(ItemId.BERRY_JAM, 1, 1, 8),
            PoolEntry(ItemId.SEWING_KIT, 1, 1, 6),
            PoolEntry(ItemId.PAINKILLERS, 1, 3, 10),
            PoolEntry(ItemId.ANTIBIOTICS, 1, 2, 8),
            PoolEntry(ItemId.SPLINT, 1, 1, 6),
            PoolEntry(ItemId.ROAD_MAP, 1, 1, 9),
            PoolEntry(ItemId.GLOWSTICK, 1, 2, 7),
            PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 8),
            PoolEntry(ItemId.BOOK_TAILORING_MAGAZINE, 1, 1, 8),
            PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 8),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 6),
            PoolEntry(ItemId.FOLDER_PHARMA_DOSSIER, 1, 1, 5),
            PoolEntry(ItemId.THERMAL_UNDERSHIRT, 1, 1, 7),
            PoolEntry(ItemId.LEATHER_PATCH, 1, 2, 8),
            PoolEntry(ItemId.HIKING_PACK, 1, 1, 5),
            PoolEntry(ItemId.FUEL_CAN, 1, 1, 7),
            PoolEntry(ItemId.ANESTHETIC_KIT, 1, 1, 5),
            PoolEntry(ItemId.COOKING_POT, 1, 1, 8),
            PoolEntry(ItemId.METAL_CANTEEN, 1, 1, 7),
            PoolEntry(ItemId.EMPTY_BOTTLE, 1, 3, 12),
            PoolEntry(ItemId.POTASSIUM_IODIDE, 1, 2, 7),
            PoolEntry(ItemId.PRUSSIAN_BLUE, 1, 2, 6),
            PoolEntry(ItemId.BOOK_MA_BRAWLING, 1, 1, 5),
            PoolEntry(ItemId.BOOK_MA_BOXING, 1, 1, 5),
            PoolEntry(ItemId.WASHBOARD, 1, 1, 7),
            PoolEntry(ItemId.SOAP_BAR, 1, 3, 12),
            PoolEntry(ItemId.LIQUID_DETERGENT, 1, 2, 9),
            PoolEntry(ItemId.BREWED_COFFEE, 1, 2, 10),
            PoolEntry(ItemId.ENERGY_DRINK, 1, 2, 10),
            PoolEntry(ItemId.TOURNIQUET, 1, 2, 8),
            PoolEntry(ItemId.HEMOSTATIC_POWDER, 1, 1, 5),
            PoolEntry(ItemId.MED_POUCH, 1, 1, 7),
            PoolEntry(ItemId.DUFFEL_BAG, 1, 1, 5),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 2, 8),
            PoolEntry(ItemId.RESCUE_INHALER, 1, 1, 8),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 7),
            PoolEntry(ItemId.BIFOCALS, 1, 1, 5),
            PoolEntry(ItemId.GLASSES_STRAP, 1, 1, 6),
            PoolEntry(ItemId.THERMOMETER, 1, 1, 8),
            PoolEntry(ItemId.COLD_FLU_MEDS, 1, 2, 10),
            PoolEntry(ItemId.COUGH_SYRUP, 1, 2, 9),
            PoolEntry(ItemId.CIGARETTES, 1, 4, 10),
            PoolEntry(ItemId.NICOTINE_GUM, 1, 3, 7),
            PoolEntry(ItemId.BEER_CAN, 1, 3, 11),
            PoolEntry(ItemId.WHISKEY_BOTTLE, 1, 2, 7),
            PoolEntry(ItemId.CODEINE_TABS, 1, 2, 5),
            PoolEntry(ItemId.BLEACH_BOTTLE, 1, 2, 8),
            PoolEntry(ItemId.AMMONIA_BOTTLE, 1, 2, 8),
            PoolEntry(ItemId.ALCOHOL_BOTTLE, 1, 2, 7),
            PoolEntry(ItemId.MILK_BOTTLE, 1, 1, 5),
        )
        BlockId.METAL_LOCKER -> listOf(
            PoolEntry(ItemId.AMMO_9MM, 6, 14, 16),
            PoolEntry(ItemId.SHOTGUN_SHELLS, 3, 8, 12),
            PoolEntry(ItemId.RIFLE_ROUNDS, 4, 10, 10),
            PoolEntry(ItemId.CLOTH_RAG, 2, 5, 14),
            PoolEntry(ItemId.BANDAGE, 1, 2, 14),
            PoolEntry(ItemId.TOURNIQUET, 1, 2, 10),
            PoolEntry(ItemId.HEMOSTATIC_POWDER, 1, 2, 7),
            PoolEntry(ItemId.ANTISEPTIC_VIAL, 1, 1, 8),
            PoolEntry(ItemId.IMPROVISED_LOCKPICK, 1, 2, 8),
            PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 2, 10),
            PoolEntry(ItemId.CASING_POWDER, 2, 4, 10),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 8),
            PoolEntry(ItemId.BATTERY, 1, 2, 10),
            PoolEntry(ItemId.GLOWSTICK, 1, 3, 10),
            PoolEntry(ItemId.FRAG_GRENADE, 1, 2, 8),
            PoolEntry(ItemId.COMBAT_KNIFE, 1, 1, 6),
            PoolEntry(ItemId.SPEAR, 1, 1, 5),
            PoolEntry(ItemId.PAINKILLERS, 1, 2, 8),
            PoolEntry(ItemId.SPLINT, 1, 1, 6),
            PoolEntry(ItemId.ROAD_MAP, 1, 1, 6),
            PoolEntry(ItemId.METRO_MAP, 1, 1, 6),
            PoolEntry(ItemId.MAG_9MM, 1, 1, 10),
            PoolEntry(ItemId.MAG_SMG, 1, 1, 7),
            PoolEntry(ItemId.MAG_RIFLE, 1, 1, 7),
            PoolEntry(ItemId.GUN_CLEANING_KIT, 1, 1, 9),
            PoolEntry(ItemId.GAS_MASK, 1, 1, 7),
            PoolEntry(ItemId.BOOK_GUNSMITH_DIGEST, 1, 1, 7),
            PoolEntry(ItemId.TACTICAL_GLOVES, 1, 1, 8),
            PoolEntry(ItemId.LEATHER_JACKET, 1, 1, 7),
            PoolEntry(ItemId.KEVLAR_PLATE, 1, 2, 8),
            PoolEntry(ItemId.STEEL_HELMET, 1, 1, 6),
            PoolEntry(ItemId.METAL_CANTEEN, 1, 1, 8),
            PoolEntry(ItemId.ITEM_LANDMINE, 1, 1, 4),
            PoolEntry(ItemId.ITEM_SHOTGUN_TRAP, 1, 1, 4),
            PoolEntry(ItemId.STEEL_BOLT, 4, 10, 7),
            PoolEntry(ItemId.SCREWDRIVER, 1, 1, 7),
            PoolEntry(ItemId.PISTOL_HOLSTER, 1, 1, 8),
            PoolEntry(ItemId.UTILITY_SHEATH, 1, 1, 8),
            PoolEntry(ItemId.SMOKE_GRENADE, 1, 2, 9),
            PoolEntry(ItemId.MOLOTOV_COCKTAIL, 1, 2, 7),
            PoolEntry(ItemId.WINDUP_NOISEMAKER, 1, 2, 7),
            PoolEntry(ItemId.SURVIVAL_LONGBOW, 1, 1, 5),
            PoolEntry(ItemId.WOOD_ARROW, 6, 14, 9),
            PoolEntry(ItemId.STEEL_BOLT, 4, 10, 7),
            PoolEntry(ItemId.GEIGER_COUNTER, 1, 1, 6),
            PoolEntry(ItemId.POTASSIUM_IODIDE, 1, 2, 7),
            PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 6),
            PoolEntry(ItemId.BOOK_MA_ESKRIMA, 1, 1, 6),
            PoolEntry(ItemId.ENERGY_DRINK, 1, 2, 8),
            PoolEntry(ItemId.COMBAT_STIM_INJECTOR, 1, 2, 7),
            PoolEntry(ItemId.SOAP_BAR, 1, 2, 6),
            PoolEntry(ItemId.TACTICAL_POUCH, 1, 1, 8),
            PoolEntry(ItemId.AMMO_CAN, 1, 1, 7),
            PoolEntry(ItemId.DUFFEL_BAG, 1, 1, 6),
            PoolEntry(ItemId.RESCUE_INHALER, 1, 1, 6),
            PoolEntry(ItemId.CIGARETTES, 1, 3, 7),
            PoolEntry(ItemId.BEER_CAN, 1, 2, 6),
            PoolEntry(ItemId.AMPHETAMINE_PILLS, 1, 2, 5),
        )
        BlockId.CDDA_BOOKSHELF, BlockId.BOOKSHELF -> listOf(
            PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 16),
            PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 14),
            PoolEntry(ItemId.BOOK_WORKSHOP_MANUAL, 1, 1, 14),
            PoolEntry(ItemId.BOOK_TAILORING_MAGAZINE, 1, 1, 14),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 12),
            PoolEntry(ItemId.BOOK_MECHANICS_MANUAL, 1, 1, 12),
            PoolEntry(ItemId.BOOK_GUNSMITH_DIGEST, 1, 1, 8),
            PoolEntry(ItemId.BOOK_MA_BRAWLING, 1, 1, 10),
            PoolEntry(ItemId.BOOK_MA_BOXING, 1, 1, 9),
            PoolEntry(ItemId.BOOK_MA_ESKRIMA, 1, 1, 8),
            PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 7),
            PoolEntry(ItemId.BOOK_MA_SWORDSMANSHIP, 1, 1, 7),
            PoolEntry(ItemId.FOLDER_PHARMA_DOSSIER, 1, 1, 8),
            PoolEntry(ItemId.FOLDER_MILITARY_ORDNANCE, 1, 1, 6),
            PoolEntry(ItemId.ROAD_MAP, 1, 1, 12),
            PoolEntry(ItemId.METRO_MAP, 1, 1, 10),
            PoolEntry(ItemId.LAB_BLUEPRINT, 1, 1, 6),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 8),
            PoolEntry(ItemId.BIFOCALS, 1, 1, 6),
            PoolEntry(ItemId.GLASSES_STRAP, 1, 1, 8),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 1, 8),
        )
        BlockId.OFFICE_DESK -> listOf(
            PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 2, 14),
            PoolEntry(ItemId.BATTERY, 1, 3, 14),
            PoolEntry(ItemId.DUCT_TAPE, 1, 2, 12),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 10),
            PoolEntry(ItemId.GLOWSTICK, 1, 2, 8),
            PoolEntry(ItemId.SCREWDRIVER, 1, 1, 10),
            PoolEntry(ItemId.CIRCUIT_BOARD, 1, 1, 8),
            PoolEntry(ItemId.COPPER_WIRE, 1, 3, 10),
            PoolEntry(ItemId.SIGNAL_RADIO, 1, 1, 6),
            PoolEntry(ItemId.ROAD_MAP, 1, 1, 12),
            PoolEntry(ItemId.METRO_MAP, 1, 1, 10),
            PoolEntry(ItemId.FOLDER_PHARMA_DOSSIER, 1, 1, 8),
            PoolEntry(ItemId.FOLDER_MILITARY_ORDNANCE, 1, 1, 6),
            PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 8),
            PoolEntry(ItemId.BOOK_MECHANICS_MANUAL, 1, 1, 8),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 8),
            PoolEntry(ItemId.PAINKILLERS, 1, 2, 10),
            PoolEntry(ItemId.CIGARETTES, 1, 3, 10),
            PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 12),
            PoolEntry(ItemId.CANNED_FOOD, 1, 1, 8),
            PoolEntry(ItemId.EMPTY_BOTTLE, 1, 2, 8),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 1, 8),
            PoolEntry(ItemId.AMMO_9MM, 4, 10, 6),
            PoolEntry(ItemId.THERMOMETER, 1, 1, 7),
        )
        BlockId.DRESSER_CABINET -> listOf(
            PoolEntry(ItemId.CLOTH_RAG, 2, 5, 18),
            PoolEntry(ItemId.FABRIC_PATCH, 1, 3, 14),
            PoolEntry(ItemId.LEATHER_PATCH, 1, 2, 10),
            PoolEntry(ItemId.SEWING_KIT, 1, 1, 10),
            PoolEntry(ItemId.THERMAL_UNDERSHIRT, 1, 1, 12),
            PoolEntry(ItemId.LEATHER_JACKET, 1, 1, 7),
            PoolEntry(ItemId.TACTICAL_GLOVES, 1, 1, 8),
            PoolEntry(ItemId.SOAP_BAR, 1, 2, 10),
            PoolEntry(ItemId.BANDAGE, 1, 2, 12),
            PoolEntry(ItemId.PAINKILLERS, 1, 2, 10),
            PoolEntry(ItemId.COLD_FLU_MEDS, 1, 2, 10),
            PoolEntry(ItemId.COUGH_SYRUP, 1, 1, 8),
            PoolEntry(ItemId.RESCUE_INHALER, 1, 1, 8),
            PoolEntry(ItemId.EYEGLASSES, 1, 1, 9),
            PoolEntry(ItemId.BIFOCALS, 1, 1, 7),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 8),
            PoolEntry(ItemId.BATTERY, 1, 2, 10),
            PoolEntry(ItemId.HIKING_PACK, 1, 1, 5),
            PoolEntry(ItemId.DUFFEL_BAG, 1, 1, 5),
            PoolEntry(ItemId.CIGARETTES, 1, 3, 8),
            PoolEntry(ItemId.NICOTINE_GUM, 1, 2, 6),
            PoolEntry(ItemId.WHISKEY_BOTTLE, 1, 1, 5),
            PoolEntry(ItemId.AMMO_9MM, 4, 10, 6),
        )
        BlockId.KITCHEN_COUNTER -> listOf(
            PoolEntry(ItemId.CANNED_FOOD, 1, 3, 20),
            PoolEntry(ItemId.WATER_BOTTLE, 1, 3, 20),
            PoolEntry(ItemId.EMPTY_BOTTLE, 1, 3, 14),
            PoolEntry(ItemId.EMPTY_CAN, 1, 3, 12),
            PoolEntry(ItemId.MURKY_WATER, 1, 2, 8),
            PoolEntry(ItemId.COOKING_POT, 1, 1, 10),
            PoolEntry(ItemId.METAL_CANTEEN, 1, 1, 8),
            PoolEntry(ItemId.WILD_HERBS, 1, 3, 12),
            PoolEntry(ItemId.WILD_BERRIES, 1, 2, 10),
            PoolEntry(ItemId.SOAP_BAR, 1, 2, 10),
            PoolEntry(ItemId.BEER_CAN, 1, 2, 10),
            PoolEntry(ItemId.WHISKEY_BOTTLE, 1, 1, 6),
            PoolEntry(ItemId.ENERGY_DRINK, 1, 2, 8),
            PoolEntry(ItemId.BANDAGE, 1, 2, 10),
            PoolEntry(ItemId.PAINKILLERS, 1, 2, 8),
            PoolEntry(ItemId.CLOTH_RAG, 1, 3, 12),
            PoolEntry(ItemId.DUCT_TAPE, 1, 1, 8),
            PoolEntry(ItemId.CARDBOARD_BOX, 1, 1, 8),
        )
        BlockId.WOODEN_TABLE -> listOf(
            PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 16),
            PoolEntry(ItemId.CANNED_FOOD, 1, 2, 14),
            PoolEntry(ItemId.EMPTY_CAN, 1, 2, 12),
            PoolEntry(ItemId.EMPTY_BOTTLE, 1, 2, 12),
            PoolEntry(ItemId.CLOTH_RAG, 1, 2, 12),
            PoolEntry(ItemId.BANDAGE, 1, 1, 10),
            PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 8),
            PoolEntry(ItemId.ROAD_MAP, 1, 1, 10),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 8),
            PoolEntry(ItemId.BATTERY, 1, 2, 10),
            PoolEntry(ItemId.DUCT_TAPE, 1, 1, 10),
            PoolEntry(ItemId.SCREWDRIVER, 1, 1, 8),
            PoolEntry(ItemId.CIGARETTES, 1, 2, 9),
            PoolEntry(ItemId.BEER_CAN, 1, 2, 9),
            PoolEntry(ItemId.WILD_HERBS, 1, 2, 8),
            PoolEntry(ItemId.KINDLING, 1, 2, 8),
        )
        else -> when (district) {
            UrbanDistrict.INDUSTRIAL -> listOf(
                PoolEntry(ItemId.SCRAP_METAL, 2, 6, 20),
                PoolEntry(ItemId.STEEL_HARDWARE, 2, 5, 16),
                PoolEntry(ItemId.ENGINE_PART, 1, 1, 10),
                PoolEntry(ItemId.CHEMICAL_REAGENT, 1, 2, 10),
                PoolEntry(ItemId.COPPER_WIRE, 2, 5, 14),
                PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 2, 14),
                PoolEntry(ItemId.CIRCUIT_BOARD, 1, 1, 8),
                PoolEntry(ItemId.RUBBER, 2, 4, 12),
                PoolEntry(ItemId.NAILS, 5, 12, 14),
                PoolEntry(ItemId.BATTERY, 1, 2, 12),
                PoolEntry(ItemId.DUCT_TAPE, 1, 2, 10),
                PoolEntry(ItemId.CASING_POWDER, 2, 4, 6),
                PoolEntry(ItemId.SCREWDRIVER, 1, 1, 10),
                PoolEntry(ItemId.GEIGER_COUNTER, 1, 1, 6),
                PoolEntry(ItemId.POTASSIUM_IODIDE, 1, 2, 6),
            )
            UrbanDistrict.COMMERCIAL -> listOf(
                PoolEntry(ItemId.CANNED_FOOD, 1, 3, 18),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 18),
                PoolEntry(ItemId.PLASTIC_SCRAP, 2, 4, 14),
                PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 2, 10),
                PoolEntry(ItemId.GLASS_SHARD, 1, 3, 10),
                PoolEntry(ItemId.BANDAGE, 1, 2, 14),
                PoolEntry(ItemId.EMPTY_CAN, 1, 3, 10),
                PoolEntry(ItemId.AMMO_9MM, 4, 10, 8),
                PoolEntry(ItemId.EMPTY_BOTTLE, 1, 3, 12),
                PoolEntry(ItemId.COOKING_POT, 1, 1, 5),
            )
            UrbanDistrict.RESIDENTIAL -> listOf(
                PoolEntry(ItemId.CLOTH_RAG, 2, 5, 18),
                PoolEntry(ItemId.WOOD_PLANK, 2, 5, 16),
                PoolEntry(ItemId.CANNED_FOOD, 1, 2, 14),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 14),
                PoolEntry(ItemId.BANDAGE, 1, 2, 12),
                PoolEntry(ItemId.WILD_HERBS, 1, 3, 10),
                PoolEntry(ItemId.KINDLING, 1, 3, 8),
                PoolEntry(ItemId.DUCT_TAPE, 1, 2, 8),
                PoolEntry(ItemId.NAILS, 3, 8, 6),
                PoolEntry(ItemId.CORDAGE, 1, 3, 10),
                PoolEntry(ItemId.FABRIC_PATCH, 1, 2, 10),
                PoolEntry(ItemId.SEWING_KIT, 1, 1, 6),
                PoolEntry(ItemId.MURKY_WATER, 1, 2, 8),
                PoolEntry(ItemId.PAINKILLERS, 1, 2, 10),
                PoolEntry(ItemId.ANTIBIOTICS, 1, 1, 6),
                PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 7),
                PoolEntry(ItemId.BOOK_TAILORING_MAGAZINE, 1, 1, 7),
                PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 6),
                PoolEntry(ItemId.BOOK_WORKSHOP_MANUAL, 1, 1, 6),
                PoolEntry(ItemId.THERMAL_UNDERSHIRT, 1, 1, 7),
                PoolEntry(ItemId.LEATHER_JACKET, 1, 1, 5),
                PoolEntry(ItemId.LEATHER_PATCH, 1, 2, 8),
                PoolEntry(ItemId.COOKING_POT, 1, 1, 8),
                PoolEntry(ItemId.EMPTY_BOTTLE, 1, 2, 10),
                PoolEntry(ItemId.SCREWDRIVER, 1, 1, 7),
                PoolEntry(ItemId.BOOK_MA_BRAWLING, 1, 1, 6),
                PoolEntry(ItemId.BOOK_MA_BOXING, 1, 1, 5),
                PoolEntry(ItemId.BOOK_MA_ESKRIMA, 1, 1, 4),
                PoolEntry(ItemId.MED_POUCH, 1, 1, 6),
                PoolEntry(ItemId.CARDBOARD_BOX, 1, 1, 9),
                PoolEntry(ItemId.EYEGLASSES, 1, 1, 6),
                PoolEntry(ItemId.THERMOMETER, 1, 1, 6),
                PoolEntry(ItemId.COLD_FLU_MEDS, 1, 2, 7),
                PoolEntry(ItemId.COUGH_SYRUP, 1, 1, 7),
                PoolEntry(ItemId.RESCUE_INHALER, 1, 1, 5),
                PoolEntry(ItemId.CIGARETTES, 1, 2, 6),
                PoolEntry(ItemId.BEER_CAN, 1, 2, 7),
                PoolEntry(ItemId.WHISKEY_BOTTLE, 1, 1, 4),
            )
            UrbanDistrict.SOCIAL -> listOf(
                PoolEntry(ItemId.WOOD_PLANK, 2, 5, 18),
                PoolEntry(ItemId.CLOTH_RAG, 2, 4, 16),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 3, 16),
                PoolEntry(ItemId.CANNED_FOOD, 1, 2, 12),
                PoolEntry(ItemId.EMPTY_CAN, 1, 3, 12),
                PoolEntry(ItemId.WILD_HERBS, 1, 3, 10),
                PoolEntry(ItemId.KINDLING, 1, 2, 8),
                PoolEntry(ItemId.BANDAGE, 1, 2, 10),
                PoolEntry(ItemId.MEDKIT, 1, 1, 6),
                PoolEntry(ItemId.BOOK_SURVIVAL_GUIDE, 1, 1, 8),
                PoolEntry(ItemId.BOOK_FIRST_AID_MANUAL, 1, 1, 8),
                PoolEntry(ItemId.BOOK_ELECTRONICS_TEXTBOOK, 1, 1, 7),
                PoolEntry(ItemId.BOOK_MECHANICS_MANUAL, 1, 1, 7),
                PoolEntry(ItemId.BOOK_MA_BRAWLING, 1, 1, 8),
                PoolEntry(ItemId.BOOK_MA_BOXING, 1, 1, 8),
                PoolEntry(ItemId.BOOK_MA_KRAV_MAGA, 1, 1, 7),
                PoolEntry(ItemId.BOOK_MA_ESKRIMA, 1, 1, 7),
                PoolEntry(ItemId.BOOK_MA_SWORDSMANSHIP, 1, 1, 7),
            )
            UrbanDistrict.DERELICT -> listOf(
                PoolEntry(ItemId.SCRAP_METAL, 2, 5, 18),
                PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 2, 10),
                PoolEntry(ItemId.GLASS_SHARD, 2, 4, 12),
                PoolEntry(ItemId.CASING_POWDER, 2, 5, 12),
                PoolEntry(ItemId.AMMO_9MM, 5, 12, 14),
                PoolEntry(ItemId.SHOTGUN_SHELLS, 3, 7, 12),
                PoolEntry(ItemId.WOOD_PLANK, 2, 4, 10),
                PoolEntry(ItemId.KINDLING, 1, 2, 8),
                PoolEntry(ItemId.FRAG_GRENADE, 1, 1, 6),
                PoolEntry(ItemId.MEDKIT, 1, 1, 8),
            )
            UrbanDistrict.FARM -> listOf(
                PoolEntry(ItemId.WILD_HERBS, 2, 4, 18),
                PoolEntry(ItemId.WILD_BERRIES, 2, 4, 18),
                PoolEntry(ItemId.CANNED_FOOD, 1, 2, 14),
                PoolEntry(ItemId.WOOD_PLANK, 2, 4, 14),
                PoolEntry(ItemId.NAILS, 3, 8, 12),
                PoolEntry(ItemId.KINDLING, 1, 3, 12),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 10),
                PoolEntry(ItemId.DUCT_TAPE, 1, 1, 8),
                PoolEntry(ItemId.ANIMAL_FEED, 2, 4, 14),
                PoolEntry(ItemId.CHICKEN_EGG, 1, 3, 10),
                PoolEntry(ItemId.TETHER_ROPE, 1, 1, 8),
                PoolEntry(ItemId.CORN_SEEDS, 2, 4, 14),
                PoolEntry(ItemId.SEED_POTATO, 2, 4, 14),
                PoolEntry(ItemId.TOMATO_SEEDS, 2, 4, 12),
                PoolEntry(ItemId.FLAX_SEEDS, 2, 4, 12),
                PoolEntry(ItemId.HERB_SEEDS, 2, 3, 10),
                PoolEntry(ItemId.FERTILIZER_COMPOST, 1, 3, 12),
            )
            UrbanDistrict.FIELD -> listOf(
                PoolEntry(ItemId.KINDLING, 2, 4, 20),
                PoolEntry(ItemId.WILD_HERBS, 1, 3, 18),
                PoolEntry(ItemId.WILD_BERRIES, 1, 3, 16),
                PoolEntry(ItemId.CLOTH_RAG, 1, 3, 14),
                PoolEntry(ItemId.WOOD_PLANK, 1, 3, 12),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 10),
                PoolEntry(ItemId.BANDAGE, 1, 1, 8),
            )
            UrbanDistrict.RANCH -> listOf(
                PoolEntry(ItemId.WOOD_PLANK, 2, 5, 18),
                PoolEntry(ItemId.NAILS, 4, 9, 16),
                PoolEntry(ItemId.SCRAP_METAL, 1, 3, 12),
                PoolEntry(ItemId.CANNED_FOOD, 1, 2, 12),
                PoolEntry(ItemId.WILD_BERRIES, 1, 3, 12),
                PoolEntry(ItemId.BANDAGE, 1, 2, 10),
                PoolEntry(ItemId.SHOTGUN_SHELLS, 2, 5, 10),
                PoolEntry(ItemId.CROWBAR, 1, 1, 4),
                PoolEntry(ItemId.METAL_CANTEEN, 1, 1, 6),
                PoolEntry(ItemId.COOKING_POT, 1, 1, 5),
                PoolEntry(ItemId.ANIMAL_FEED, 2, 5, 16),
                PoolEntry(ItemId.HORSE_SADDLE, 1, 1, 4),
                PoolEntry(ItemId.SADDLEBAGS, 1, 1, 5),
                PoolEntry(ItemId.TETHER_ROPE, 1, 2, 10),
            )
            UrbanDistrict.WOODS -> listOf(
                PoolEntry(ItemId.KINDLING, 2, 5, 22),
                PoolEntry(ItemId.WILD_BERRIES, 2, 4, 18),
                PoolEntry(ItemId.WILD_HERBS, 1, 3, 16),
                PoolEntry(ItemId.WOOD_PLANK, 2, 4, 14),
                PoolEntry(ItemId.CLOTH_RAG, 1, 2, 10),
                PoolEntry(ItemId.HERBAL_POULTICE, 1, 1, 8),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 8),
            )
            UrbanDistrict.FOREST -> listOf(
                PoolEntry(ItemId.KINDLING, 2, 5, 20),
                PoolEntry(ItemId.WILD_HERBS, 2, 4, 18),
                PoolEntry(ItemId.WILD_BERRIES, 2, 4, 16),
                PoolEntry(ItemId.WOOD_PLANK, 2, 5, 14),
                PoolEntry(ItemId.BANDAGE, 1, 2, 10),
                PoolEntry(ItemId.HERBAL_POULTICE, 1, 2, 8),
                PoolEntry(ItemId.AMMO_9MM, 3, 8, 8),
                PoolEntry(ItemId.FLASHLIGHT, 1, 1, 4),
                PoolEntry(ItemId.HIKING_PACK, 1, 1, 5),
                PoolEntry(ItemId.LEATHER_PATCH, 1, 2, 7),
            )
            UrbanDistrict.SWAMP -> listOf(
                PoolEntry(ItemId.WILD_HERBS, 2, 5, 24),
                PoolEntry(ItemId.KINDLING, 1, 4, 16),
                PoolEntry(ItemId.WILD_BERRIES, 1, 3, 12),
                PoolEntry(ItemId.HERBAL_POULTICE, 1, 2, 10),
                PoolEntry(ItemId.CLOTH_RAG, 1, 3, 12),
                PoolEntry(ItemId.SCRAP_METAL, 1, 2, 10),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 8),
                PoolEntry(ItemId.BROKEN_ELECTRONICS, 1, 1, 6),
                PoolEntry(ItemId.MURKY_WATER, 1, 3, 14),
                PoolEntry(ItemId.CORDAGE, 1, 2, 8),
                PoolEntry(ItemId.WET_CLAY, 2, 5, 18),
                PoolEntry(ItemId.HERB_SEEDS, 1, 3, 10),
            )
        }
    }
}
