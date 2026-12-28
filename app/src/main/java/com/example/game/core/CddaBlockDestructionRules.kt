package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/** Five-tier Cataclysm brute-force destruction classification (mode-gated to Cataclysm only). */
enum class DestructionTier(
    val label: String,
    val wearIntervalSeconds: Float,
    val finishingWearTicks: Int,
    val noiseDb: Float,
    val exertionPerPulse: Float,
) {
    TIER_0_FRAGILE(
        label = "Fragile",
        wearIntervalSeconds = 18.0f,
        finishingWearTicks = 1,
        noiseDb = 36f,
        exertionPerPulse = 0.15f,
    ),
    TIER_1_LIGHT(
        label = "Light",
        wearIntervalSeconds = 9.0f,
        finishingWearTicks = 1,
        noiseDb = 46f,
        exertionPerPulse = 0.55f,
    ),
    TIER_2_HEAVY(
        label = "Heavy",
        wearIntervalSeconds = 7.5f,
        finishingWearTicks = 2,
        noiseDb = 54f,
        exertionPerPulse = 0.85f,
    ),
    TIER_3_MASONRY(
        label = "Masonry/Steel",
        wearIntervalSeconds = 6.5f,
        finishingWearTicks = 2,
        noiseDb = 62f,
        exertionPerPulse = 1.25f,
    ),
    TIER_4_FORTIFIED(
        label = "Fortified",
        wearIntervalSeconds = 5.5f,
        finishingWearTicks = 3,
        noiseDb = 68f,
        exertionPerPulse = 1.65f,
    ),
}

/** Brute-force timing, acoustic, and wear profile for a Cataclysm block. */
data class BlockDestructionProfile(
    val tier: DestructionTier,
    val baseSeconds: Float,
    val noiseDb: Float = tier.noiseDb,
    val heavyWear: Boolean = tier != DestructionTier.TIER_0_FRAGILE,
)

/** World structure / fixture deconstruction specification (for blocks outside player-built blueprints). */
data class WorldDeconstructSpec(
    val id: String,
    val blockId: Byte,
    val name: String,
    val toolQuality: FurnitureToolQuality,
    val deconstructSeconds: Float,
    val skill: SkillId,
    val proficiency: ProficiencyId,
    val skillXp: Int,
    val profXp: Int,
    val noiseDb: Float = 26f,
    val accentHex: Long = 0xFFF59E0BL,
    val intactDropsOverride: List<FurnitureDrop>? = null,
    val isLootContainer: Boolean = false,
)

/** Unified deconstruction descriptor bridging player-built FurnitureBlueprint and world structures. */
data class UnifiedDeconstructTarget(
    val id: String,
    val blockId: Byte,
    val name: String,
    val toolQuality: FurnitureToolQuality,
    val baseSeconds: Float,
    val skill: SkillId,
    val proficiencies: List<ProficiencyId>,
    val skillXp: Int,
    val profXp: Int,
    val noiseDb: Float,
    val accentHex: Long,
    val fixedDrops: List<FurnitureDrop>?,
    val isFurnitureBlueprint: Boolean,
    val isLootContainer: Boolean,
)

/**
 * Pure, stateless Cataclysm block destruction and expanded world-structure deconstruction rules.
 *
 * Guarantees across every deconstructible block:
 *   deconstructSeconds < bestToolBruteForceSeconds < baseToolBruteForceSeconds
 * while keeping Classic, Forgiving, and Traditional modes completely untouched.
 */
object CddaBlockDestructionRules {

    /**
     * Expanded world-structure & fixture deconstruction catalog (~45 blocks).
     * Excludes natural terrain/organic blocks (turf, soil, mud, bushes, wild flora, rubble piles).
     */
    val WORLD_DECONSTRUCT_SPECS: List<WorldDeconstructSpec> = listOf(
        // Tier 0 — Glass & Window Curtains (2.5s – 2.8s)
        WorldDeconstructSpec(
            id = "world_curtain_window",
            blockId = BlockId.WINDOW_CURTAIN_CLOSED,
            name = "Curtained Window",
            toolQuality = FurnitureToolQuality.CUTTING,
            deconstructSeconds = 2.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 10,
            profXp = 8,
            noiseDb = 16f,
            accentHex = 0xFF38BDF8L,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.CLOTH_RAG, 2), FurnitureDrop(ItemId.CORDAGE, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_cracked_glass",
            blockId = BlockId.CRACKED_GLASS,
            name = "Window Pane",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 2.8f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 10,
            profXp = 8,
            noiseDb = 24f,
            accentHex = 0xFF38BDF8L,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.GLASS_SHARD, 3)),
        ),

        // Tier 1 — Light Wood, Fixtures, Shelving & Traps (3.5s – 6.2s)
        WorldDeconstructSpec(
            id = "world_caltrops",
            blockId = BlockId.CALTROPS,
            name = "Caltrops",
            toolQuality = FurnitureToolQuality.DIGGING,
            deconstructSeconds = 3.5f,
            skill = SkillId.DEVICES,
            proficiency = ProficiencyId.TRAP_DISARMING,
            skillXp = 12,
            profXp = 10,
            noiseDb = 18f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_CALTROPS, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_tripwire_alarm",
            blockId = BlockId.TRIPWIRE_ALARM,
            name = "Tripwire Alarm",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 3.5f,
            skill = SkillId.DEVICES,
            proficiency = ProficiencyId.TRAP_DISARMING,
            skillXp = 14,
            profXp = 12,
            noiseDb = 16f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_TRIPWIRE_ALARM, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_nailboard_trap",
            blockId = BlockId.NAILBOARD_TRAP,
            name = "Nailboard Trap",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 3.8f,
            skill = SkillId.DEVICES,
            proficiency = ProficiencyId.TRAP_DISARMING,
            skillXp = 14,
            profXp = 12,
            noiseDb = 22f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_NAILBOARD_TRAP, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_campfire",
            blockId = BlockId.CAMPFIRE,
            name = "Campfire Ring",
            toolQuality = FurnitureToolQuality.DIGGING,
            deconstructSeconds = 3.8f,
            skill = SkillId.SURVIVAL,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 10,
            profXp = 8,
            noiseDb = 18f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.KINDLING, 2), FurnitureDrop(ItemId.TINDER_BUNDLE, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_awning",
            blockId = BlockId.COMMERCIAL_AWNING,
            name = "Commercial Awning",
            toolQuality = FurnitureToolQuality.CUTTING,
            deconstructSeconds = 4.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 14,
            profXp = 12,
            noiseDb = 20f,
        ),
        WorldDeconstructSpec(
            id = "world_worklight",
            blockId = BlockId.POWERED_WORKLIGHT,
            name = "Powered Worklight",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 4.0f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 16,
            profXp = 12,
            noiseDb = 18f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_POWERED_WORKLIGHT, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_supply_crate",
            blockId = BlockId.SUPPLY_CRATE,
            name = "Supply Crate",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.2f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            isLootContainer = true,
        ),
        WorldDeconstructSpec(
            id = "world_emergency_light",
            blockId = BlockId.EMERGENCY_LIGHT_RED,
            name = "Emergency Strobe",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 4.2f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 16,
            profXp = 14,
            noiseDb = 18f,
        ),
        WorldDeconstructSpec(
            id = "world_lab_fluorescent",
            blockId = BlockId.LAB_FLUORESCENT,
            name = "Lab Fluorescent",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 4.2f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 18,
            profXp = 14,
            noiseDb = 18f,
        ),
        WorldDeconstructSpec(
            id = "world_ceiling_lamp",
            blockId = BlockId.CEILING_LAMP,
            name = "Ceiling Lamp",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 3.6f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 14,
            profXp = 10,
            noiseDb = 16f,
        ),
        WorldDeconstructSpec(
            id = "world_wooden_chair",
            blockId = BlockId.WOODEN_CHAIR,
            name = "Wooden Chair",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 3.4f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 12,
            profXp = 9,
            noiseDb = 20f,
        ),
        WorldDeconstructSpec(
            id = "world_sofa_couch",
            blockId = BlockId.SOFA_COUCH,
            name = "Sofa Couch",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.6f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 22f,
        ),
        WorldDeconstructSpec(
            id = "world_bed_frame",
            blockId = BlockId.BED_FRAME,
            name = "Bed Frame",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.8f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
        ),
        WorldDeconstructSpec(
            id = "world_kitchen_counter",
            blockId = BlockId.KITCHEN_COUNTER,
            name = "Kitchen Counter",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 18,
            profXp = 14,
            noiseDb = 24f,
        ),
        WorldDeconstructSpec(
            id = "world_dresser_cabinet",
            blockId = BlockId.DRESSER_CABINET,
            name = "Dresser",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.6f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 22f,
        ),
        WorldDeconstructSpec(
            id = "world_office_desk",
            blockId = BlockId.OFFICE_DESK,
            name = "Office Desk",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.8f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
        ),
        WorldDeconstructSpec(
            id = "world_bathtub",
            blockId = BlockId.BATHTUB,
            name = "Bathtub",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 6.2f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 20,
            profXp = 15,
            noiseDb = 30f,
        ),
        WorldDeconstructSpec(
            id = "world_park_bench",
            blockId = BlockId.PARK_BENCH,
            name = "Park Bench",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.4f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
        ),
        WorldDeconstructSpec(
            id = "world_store_shelf",
            blockId = BlockId.STORE_SHELF,
            name = "Store Shelf",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            isLootContainer = true,
        ),
        WorldDeconstructSpec(
            id = "world_bear_trap",
            blockId = BlockId.BEAR_TRAP,
            name = "Bear Trap",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 4.5f,
            skill = SkillId.DEVICES,
            proficiency = ProficiencyId.TRAP_DISARMING,
            skillXp = 18,
            profXp = 14,
            noiseDb = 22f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_BEAR_TRAP, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_smoking_rack",
            blockId = BlockId.SMOKING_RACK,
            name = "Smoking Rack",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.8f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_SMOKING_RACK, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_butcher_rack",
            blockId = BlockId.BUTCHER_RACK,
            name = "Butcher's Rack",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_BUTCHER_RACK, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_drywall",
            blockId = BlockId.DRYWALL,
            name = "Drywall Partition",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.2f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 18,
            profXp = 14,
            noiseDb = 26f,
        ),
        WorldDeconstructSpec(
            id = "world_rain_funnel",
            blockId = BlockId.RAIN_FUNNEL,
            name = "Rain Funnel",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 5.4f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_RAIN_FUNNEL, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_fence",
            blockId = BlockId.FENCE,
            name = "Wood Fence",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 4.6f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 14,
            profXp = 10,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 2), FurnitureDrop(ItemId.NAILS, 2)),
        ),
        WorldDeconstructSpec(
            id = "world_wood_stairs",
            blockId = BlockId.WOOD_STAIRS,
            name = "Wood Stairs",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.8f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 26f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 3), FurnitureDrop(ItemId.NAILS, 3)),
        ),
        WorldDeconstructSpec(
            id = "world_bookshelf",
            blockId = BlockId.BOOKSHELF,
            name = "Bookshelf",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.2f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 4), FurnitureDrop(ItemId.NAILS, 3)),
        ),
        WorldDeconstructSpec(
            id = "world_chest",
            blockId = BlockId.CHEST,
            name = "Wood Chest",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 4), FurnitureDrop(ItemId.NAILS, 4)),
        ),
        WorldDeconstructSpec(
            id = "world_craft_table",
            blockId = BlockId.CRAFT_TABLE,
            name = "Craft Table",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 4), FurnitureDrop(ItemId.NAILS, 3)),
        ),
        WorldDeconstructSpec(
            id = "world_oak_planks",
            blockId = BlockId.OAK_PLANKS,
            name = "Timber Wall",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 5.6f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 16,
            profXp = 12,
            noiseDb = 26f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 3), FurnitureDrop(ItemId.NAILS, 2)),
        ),

        // Tier 2 — Heavy Wood, Light Metal, Containers & Utilities (7.0s – 11.5s)
        WorldDeconstructSpec(
            id = "world_wood_door",
            blockId = BlockId.WOOD_DOOR,
            name = "Wood Door",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 7.2f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 18,
            profXp = 14,
            noiseDb = 26f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.WOOD_PLANK, 3), FurnitureDrop(ItemId.NAILS, 4)),
        ),
        WorldDeconstructSpec(
            id = "world_barn_plank",
            blockId = BlockId.BARN_PLANK,
            name = "Barn Timber",
            toolQuality = FurnitureToolQuality.SAWING_OR_AXE,
            deconstructSeconds = 7.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 20,
            profXp = 14,
            noiseDb = 28f,
        ),
        WorldDeconstructSpec(
            id = "world_chainlink_fence",
            blockId = BlockId.CHAINLINK_FENCE,
            name = "Chainlink Fence",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 8.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 20,
            profXp = 16,
            noiseDb = 28f,
        ),
        WorldDeconstructSpec(
            id = "world_bridge_deck",
            blockId = BlockId.BRIDGE_DECK,
            name = "Bridge Decking",
            toolQuality = FurnitureToolQuality.SAWING_OR_AXE,
            deconstructSeconds = 8.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 20,
            profXp = 14,
            noiseDb = 28f,
        ),
        WorldDeconstructSpec(
            id = "world_tool_bin",
            blockId = BlockId.TOOL_BIN,
            name = "Tool Bin",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 8.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 22,
            profXp = 16,
            noiseDb = 28f,
            isLootContainer = true,
        ),
        WorldDeconstructSpec(
            id = "world_solar_panel",
            blockId = BlockId.SOLAR_PANEL,
            name = "Solar Panel Array",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 8.5f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 24,
            profXp = 18,
            noiseDb = 22f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_SOLAR_PANEL, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_metal_locker",
            blockId = BlockId.METAL_LOCKER,
            name = "Metal Locker",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 9.0f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 22,
            profXp = 16,
            noiseDb = 30f,
            isLootContainer = true,
        ),
        WorldDeconstructSpec(
            id = "world_charging_station",
            blockId = BlockId.CHARGING_STATION,
            name = "Charging Station",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 9.0f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 22,
            profXp = 16,
            noiseDb = 22f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_CHARGING_STATION, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_metal_grate",
            blockId = BlockId.METAL_GRATE,
            name = "Steel Catwalk",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 9.2f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 22,
            profXp = 16,
            noiseDb = 30f,
        ),
        WorldDeconstructSpec(
            id = "world_subway_rail",
            blockId = BlockId.SUBWAY_RAIL,
            name = "Subway Rail",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 9.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 22,
            profXp = 16,
            noiseDb = 32f,
        ),
        WorldDeconstructSpec(
            id = "world_minifridge",
            blockId = BlockId.POWERED_MINIFRIDGE,
            name = "Powered Minifridge",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 9.5f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 24,
            profXp = 18,
            noiseDb = 24f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_POWERED_MINIFRIDGE, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_battery_bank",
            blockId = BlockId.BATTERY_BANK,
            name = "Storage Battery Bank",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 10.0f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 24,
            profXp = 18,
            noiseDb = 26f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_BATTERY_BANK, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_iron_door",
            blockId = BlockId.IRON_DOOR,
            name = "Steel Door",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 10.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 24,
            profXp = 18,
            noiseDb = 32f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.SCRAP_METAL, 4), FurnitureDrop(ItemId.STEEL_HARDWARE, 2)),
        ),
        WorldDeconstructSpec(
            id = "world_third_rail",
            blockId = BlockId.THIRD_RAIL,
            name = "Third Rail",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 10.5f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 24,
            profXp = 18,
            noiseDb = 32f,
        ),
        WorldDeconstructSpec(
            id = "world_reinforced_barricade",
            blockId = BlockId.REINFORCED_BARRICADE,
            name = "Reinforced Barricade",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 11.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 26,
            profXp = 20,
            noiseDb = 32f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_REINFORCED_BARRICADE, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_fuel_generator",
            blockId = BlockId.FUEL_GENERATOR,
            name = "Fuel Generator",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 11.2f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 26,
            profXp = 20,
            noiseDb = 28f,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_FUEL_GENERATOR, 1)),
        ),

        // Tier 3 — Masonry, Roadway, Steel Panels & Terminals (12.0s – 17.0s)
        WorldDeconstructSpec(
            id = "world_sidewalk",
            blockId = BlockId.SIDEWALK,
            name = "Sidewalk Slab",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 12.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.BASIC_CARPENTRY,
            skillXp = 22,
            profXp = 16,
            noiseDb = 34f,
        ),
        WorldDeconstructSpec(
            id = "world_computer_terminal",
            blockId = BlockId.COMPUTER_TERMINAL,
            name = "Computer Terminal",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 13.0f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 28,
            profXp = 22,
            noiseDb = 24f,
            accentHex = 0xFF10B981L,
            isLootContainer = true,
        ),
        WorldDeconstructSpec(
            id = "world_urban_brick",
            blockId = BlockId.URBAN_BRICK,
            name = "Urban Brick Wall",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 13.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 24,
            profXp = 18,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_scrap_panel",
            blockId = BlockId.SCRAP_PANEL,
            name = "Scrap Steel Panel",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 13.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 26,
            profXp = 20,
            noiseDb = 34f,
        ),
        WorldDeconstructSpec(
            id = "world_cinder_block",
            blockId = BlockId.CINDER_BLOCK,
            name = "Cinder Block Wall",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 14.0f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 24,
            profXp = 18,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_corrugated_steel",
            blockId = BlockId.CORRUGATED_STEEL,
            name = "Corrugated Steel Wall",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 14.2f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 26,
            profXp = 20,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_asphalt",
            blockId = BlockId.ASPHALT,
            name = "Asphalt Roadway",
            toolQuality = FurnitureToolQuality.DIGGING,
            deconstructSeconds = 14.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 24,
            profXp = 16,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_asphalt_stripe",
            blockId = BlockId.ASPHALT_STRIPE,
            name = "Marked Roadway",
            toolQuality = FurnitureToolQuality.DIGGING,
            deconstructSeconds = 14.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.BASIC_MECHANICS,
            skillXp = 24,
            profXp = 16,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_industrial_floor",
            blockId = BlockId.INDUSTRIAL_FLOOR,
            name = "Factory Floor Plate",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 15.0f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 26,
            profXp = 20,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_manhole_hatch",
            blockId = BlockId.MANHOLE_HATCH,
            name = "Manhole Frame",
            toolQuality = FurnitureToolQuality.WRENCHING,
            deconstructSeconds = 15.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 26,
            profXp = 20,
            noiseDb = 36f,
        ),
        WorldDeconstructSpec(
            id = "world_concrete_brick",
            blockId = BlockId.CONCRETE_BRICK,
            name = "Concrete Lining",
            toolQuality = FurnitureToolQuality.HAMMERING,
            deconstructSeconds = 16.5f,
            skill = SkillId.FABRICATION,
            proficiency = ProficiencyId.METALWORKING,
            skillXp = 28,
            profXp = 20,
            noiseDb = 38f,
        ),

        // Tier 4 — Fortified Vault, Alloy & High-Tech Rigs (18.0s – 24.0s)
        WorldDeconstructSpec(
            id = "world_autodoc_rig",
            blockId = BlockId.AUTODOC_RIG,
            name = "Autodoc Rig",
            toolQuality = FurnitureToolQuality.SCREWING,
            deconstructSeconds = 18.5f,
            skill = SkillId.ELECTRONICS,
            proficiency = ProficiencyId.WIRING,
            skillXp = 34,
            profXp = 26,
            noiseDb = 28f,
            accentHex = 0xFF34D399L,
            intactDropsOverride = listOf(FurnitureDrop(ItemId.ITEM_AUTODOC_RIG, 1)),
        ),
        WorldDeconstructSpec(
            id = "world_reinforced_frame",
            blockId = BlockId.REINFORCED_FRAME,
            name = "Reinforced Frame",
            toolQuality = FurnitureToolQuality.HEAVY_BREACH,
            deconstructSeconds = 19.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.WELDING,
            skillXp = 34,
            profXp = 26,
            noiseDb = 38f,
            accentHex = 0xFF38BDF8L,
        ),
        WorldDeconstructSpec(
            id = "world_security_safe",
            blockId = BlockId.SECURITY_SAFE,
            name = "Security Safe",
            toolQuality = FurnitureToolQuality.HEAVY_BREACH,
            deconstructSeconds = 21.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.WELDING,
            skillXp = 38,
            profXp = 28,
            noiseDb = 40f,
            accentHex = 0xFFF59E0BL,
            isLootContainer = true,
        ),
        WorldDeconstructSpec(
            id = "world_bunker_door",
            blockId = BlockId.BUNKER_DOOR,
            name = "Vault Door",
            toolQuality = FurnitureToolQuality.HEAVY_BREACH,
            deconstructSeconds = 23.5f,
            skill = SkillId.MECHANICS,
            proficiency = ProficiencyId.WELDING,
            skillXp = 42,
            profXp = 30,
            noiseDb = 42f,
            accentHex = 0xFF38BDF8L,
        ),
    )

    private val WORLD_SPECS_BY_BLOCK: Map<Byte, WorldDeconstructSpec> =
        WORLD_DECONSTRUCT_SPECS.associateBy { it.blockId }

    private val WORLD_SPECS_BY_ID: Map<String, WorldDeconstructSpec> =
        WORLD_DECONSTRUCT_SPECS.associateBy { it.id }

    fun worldDeconstructSpecFor(blockId: Byte): WorldDeconstructSpec? = WORLD_SPECS_BY_BLOCK[blockId]

    fun worldDeconstructSpecById(id: String): WorldDeconstructSpec? = WORLD_SPECS_BY_ID[id]

    /**
     * Resolves any deconstructible Cataclysm target — either a player-built [FurnitureBlueprint]
     * or an expanded world structure / urban fixture in [WORLD_DECONSTRUCT_SPECS].
     */
    fun unifiedDeconstructTargetFor(blockId: Byte): UnifiedDeconstructTarget? {
        val bp = CddaFurnitureCatalog.blueprintForBlock(blockId)
        if (bp != null) {
            return UnifiedDeconstructTarget(
                id = bp.id,
                blockId = bp.blockId,
                name = bp.name,
                toolQuality = bp.toolQuality,
                baseSeconds = bp.deconstructSeconds,
                skill = bp.skillSpec.skill,
                proficiencies = bp.skillSpec.requiredProficiencies,
                skillXp = (bp.skillSpec.successSkillXp * 0.55f).toInt().coerceAtLeast(8),
                profXp = (bp.skillSpec.successProfXp * 0.50f).toInt().coerceAtLeast(6),
                noiseDb = bp.noiseDb * 0.72f,
                accentHex = bp.accentHex,
                fixedDrops = bp.deconstructDrops,
                isFurnitureBlueprint = true,
                isLootContainer = false,
            )
        }
        val ws = WORLD_SPECS_BY_BLOCK[blockId] ?: return null
        return UnifiedDeconstructTarget(
            id = ws.id,
            blockId = ws.blockId,
            name = ws.name,
            toolQuality = ws.toolQuality,
            baseSeconds = ws.deconstructSeconds,
            skill = ws.skill,
            proficiencies = listOf(ws.proficiency),
            skillXp = ws.skillXp,
            profXp = ws.profXp,
            noiseDb = ws.noiseDb,
            accentHex = ws.accentHex,
            fixedDrops = ws.intactDropsOverride,
            isFurnitureBlueprint = false,
            isLootContainer = ws.isLootContainer,
        )
    }

    /** Resolves a unified deconstruction target by block ID or serialized spec/blueprint ID. */
    fun unifiedDeconstructTargetFor(blockId: Byte, specId: String): UnifiedDeconstructTarget? {
        unifiedDeconstructTargetFor(blockId)?.let { return it }
        val bp = CddaFurnitureCatalog.findById(specId)
        if (bp != null) return unifiedDeconstructTargetFor(bp.blockId)
        val ws = WORLD_SPECS_BY_ID[specId]
        if (ws != null) return unifiedDeconstructTargetFor(ws.blockId)
        return null
    }

    /** Speed- and skill-adjusted timed deconstruction duration in seconds (always noticeable >= 2.0s). */
    fun resolvedDeconstructSeconds(
        target: UnifiedDeconstructTarget,
        skills: PlayerSkills?,
        cddaSpeed: Int,
    ): Float {
        val skillLv = skills?.getLevel(target.skill) ?: 0
        val skillFactor = (1.0f - skillLv * 0.025f).coerceIn(0.80f, 1.0f)
        val raw = target.baseSeconds * skillFactor
        return CddaMovementAndTime.scaleDurationForSpeed(raw, cddaSpeed).coerceAtLeast(2.0f)
    }

    /** Returns the Cataclysm brute-force destruction tier & base duration profile for [blockId]. */
    fun profileFor(blockId: Byte): BlockDestructionProfile = when (blockId) {
        // Tier 0 — Fragile / Flora (2s – 8s)
        BlockId.GLOWSTICK_TORCH,
        BlockId.TORCH,
        BlockId.WILD_GRASS_TUFT,
        BlockId.SHORT_GRASS,
        BlockId.FERN,
        BlockId.POPPY,
        BlockId.DANDELION,
        BlockId.RED_MUSHROOM,
        BlockId.BROWN_MUSHROOM,
        BlockId.WHEAT_0,
        BlockId.WHEAT_1,
        BlockId.WHEAT_2,
        BlockId.WHEAT_3,
        BlockId.CROP_ROW,
        BlockId.SWAMP_REEDS,
        BlockId.SUGAR_CANE,
        BlockId.MOSS_CARPET,
        BlockId.WOOL_CARPET,
        BlockId.FIRE -> BlockDestructionProfile(DestructionTier.TIER_0_FRAGILE, 2.2f, noiseDb = 24f)

        BlockId.FORAGE_BUSH_BARE,
        BlockId.FORAGE_BUSH_FULL,
        BlockId.ASH_DEBRIS,
        BlockId.CHEMICAL_SPILL,
        BlockId.MURKY_SLUDGE,
        BlockId.OAK_LEAVES,
        BlockId.BIRCH_LEAVES,
        BlockId.SPRUCE_LEAVES,
        BlockId.JUNGLE_LEAVES,
        BlockId.MANGROVE_LEAVES,
        BlockId.ACACIA_LEAVES,
        BlockId.DARK_OAK_LEAVES,
        BlockId.CHERRY_LEAVES,
        BlockId.PALE_OAK_LEAVES -> BlockDestructionProfile(DestructionTier.TIER_0_FRAGILE, 4.0f, noiseDb = 28f)

        BlockId.CRACKED_GLASS,
        BlockId.VOID_GLASS,
        BlockId.SOLAR_GLASS -> BlockDestructionProfile(DestructionTier.TIER_0_FRAGILE, 6.0f, noiseDb = 58f)

        BlockId.WINDOW_CURTAIN_CLOSED,
        BlockId.CALTROPS,
        BlockId.TRIPWIRE_ALARM,
        BlockId.RUBBLE_PILE,
        BlockId.PAINTING,
        BlockId.SIGN,
        BlockId.LADDER -> BlockDestructionProfile(DestructionTier.TIER_0_FRAGILE, 7.5f, noiseDb = 36f)

        // Tier 1 — Light Wood / Soft Earth (22s – 35s)
        BlockId.DEAD_TURF,
        BlockId.PASTURE_TURF,
        BlockId.FARM_LOAM,
        BlockId.SWAMP_MUD,
        BlockId.DIRT,
        BlockId.GRASS,
        BlockId.SAND,
        BlockId.RED_SAND,
        BlockId.GRAVEL,
        BlockId.CLAY,
        BlockId.MUD,
        BlockId.SNOW,
        BlockId.COARSE_DIRT,
        BlockId.PODZOL,
        BlockId.MYCELIUM -> BlockDestructionProfile(DestructionTier.TIER_1_LIGHT, 23.0f)

        BlockId.SNARE_TRAP,
        BlockId.CAMPFIRE,
        BlockId.COMMERCIAL_AWNING -> BlockDestructionProfile(DestructionTier.TIER_1_LIGHT, 24.0f)

        BlockId.SPIKE_TRAP,
        BlockId.NAILBOARD_TRAP,
        BlockId.CANVAS_COT,
        BlockId.WOODEN_TABLE,
        BlockId.WOODEN_CHAIR -> BlockDestructionProfile(DestructionTier.TIER_1_LIGHT, 26.0f)

        BlockId.SUPPLY_CRATE,
        BlockId.STORE_SHELF,
        BlockId.PARK_BENCH,
        BlockId.STORAGE_CRATE,
        BlockId.BEAR_TRAP,
        BlockId.SMOKING_RACK,
        BlockId.BUTCHER_RACK,
        BlockId.SOFA_COUCH,
        BlockId.BED_FRAME,
        BlockId.KITCHEN_COUNTER,
        BlockId.DRESSER_CABINET,
        BlockId.OFFICE_DESK,
        BlockId.EMERGENCY_LIGHT_RED,
        BlockId.LAB_FLUORESCENT,
        BlockId.CEILING_LAMP,
        BlockId.POWERED_WORKLIGHT -> BlockDestructionProfile(DestructionTier.TIER_1_LIGHT, 29.0f)

        BlockId.DRYWALL,
        BlockId.CDDA_BOOKSHELF,
        BlockId.RAIN_FUNNEL,
        BlockId.FENCE,
        BlockId.BOOKSHELF,
        BlockId.CHEST,
        BlockId.CRAFT_TABLE,
        BlockId.WOOD_STAIRS,
        BlockId.RUBBLE,
        BlockId.OAK_PLANKS,
        BlockId.BIRCH_PLANKS,
        BlockId.SPRUCE_PLANKS,
        BlockId.JUNGLE_PLANKS,
        BlockId.MANGROVE_PLANKS,
        BlockId.ACACIA_PLANKS,
        BlockId.DARK_OAK_PLANKS,
        BlockId.CHERRY_PLANKS,
        BlockId.PALE_OAK_PLANKS,
        BlockId.BAMBOO_PLANKS -> BlockDestructionProfile(DestructionTier.TIER_1_LIGHT, 33.0f)

        // Tier 2 — Heavy Wood / Light Metal (45s – 75s)
        BlockId.PLYWOOD_BARRICADE,
        BlockId.WOOD_DOOR,
        BlockId.BARN_PLANK -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, 48.0f)

        BlockId.BRIDGE_DECK,
        BlockId.IMPROVISED_WORKBENCH,
        BlockId.OAK_LOG,
        BlockId.BIRCH_LOG,
        BlockId.SPRUCE_LOG,
        BlockId.JUNGLE_LOG,
        BlockId.MANGROVE_LOG,
        BlockId.ACACIA_LOG,
        BlockId.DARK_OAK_LOG,
        BlockId.CHERRY_LOG,
        BlockId.PALE_OAK_LOG -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, 54.0f)

        BlockId.CHAINLINK_FENCE,
        BlockId.WOOD_STOVE,
        BlockId.SOLAR_PANEL,
        BlockId.CHARGING_STATION -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, 58.0f)

        BlockId.TOOL_BIN,
        BlockId.METAL_LOCKER,
        BlockId.METAL_GRATE,
        BlockId.SUBWAY_RAIL,
        BlockId.BATHTUB,
        BlockId.POWERED_MINIFRIDGE -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, 64.0f)

        BlockId.BUILT_LOCKER,
        BlockId.THIRD_RAIL,
        BlockId.BATTERY_BANK,
        BlockId.IRON_DOOR,
        BlockId.SANDBAG_WALL -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, 70.0f)

        BlockId.REINFORCED_DOOR,
        BlockId.REINFORCED_BARRICADE,
        BlockId.FUEL_GENERATOR -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, 74.0f)

        // Tier 3 — Masonry / Road / Heavy Steel (85s – 130s)
        BlockId.SIDEWALK,
        BlockId.COBBLESTONE,
        BlockId.STONE,
        BlockId.SANDSTONE,
        BlockId.COBBLE_STAIRS,
        BlockId.STONE_SLAB,
        BlockId.FURNACE -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, 88.0f)

        BlockId.URBAN_BRICK,
        BlockId.BRICK_BLOCK,
        BlockId.COMPUTER_TERMINAL -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, 96.0f)

        BlockId.CINDER_BLOCK,
        BlockId.ASPHALT,
        BlockId.ASPHALT_STRIPE -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, 106.0f)

        BlockId.SCRAP_PANEL,
        BlockId.INDUSTRIAL_FLOOR -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, 114.0f)

        BlockId.CORRUGATED_STEEL,
        BlockId.MANHOLE_HATCH -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, 122.0f)

        BlockId.CONCRETE_BRICK,
        BlockId.DEEPSLATE,
        BlockId.COBBLED_DEEPSLATE,
        BlockId.BASALT,
        BlockId.IRON_BLOCK,
        BlockId.COPPER_BLOCK -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, 128.0f)

        // Tier 4 — Fortified Vault / Alloy (140s – 190s)
        BlockId.AUTODOC_RIG -> BlockDestructionProfile(DestructionTier.TIER_4_FORTIFIED, 145.0f)
        BlockId.REINFORCED_FRAME -> BlockDestructionProfile(DestructionTier.TIER_4_FORTIFIED, 158.0f)
        BlockId.SECURITY_SAFE -> BlockDestructionProfile(DestructionTier.TIER_4_FORTIFIED, 175.0f)
        BlockId.BUNKER_DOOR -> BlockDestructionProfile(DestructionTier.TIER_4_FORTIFIED, 190.0f)
        BlockId.OBSIDIAN,
        BlockId.ANCIENT_DEBRIS,
        BlockId.DIAMOND_BLOCK -> BlockDestructionProfile(DestructionTier.TIER_4_FORTIFIED, 168.0f)

        else -> {
            val h = BlockRegistry.get(blockId).hardness
            when {
                h <= 0.45f -> BlockDestructionProfile(DestructionTier.TIER_0_FRAGILE, (h * 16f).coerceIn(2.0f, 8.0f))
                h <= 0.95f -> BlockDestructionProfile(DestructionTier.TIER_1_LIGHT, (22f + h * 12f).coerceIn(22f, 35f))
                h <= 1.50f -> BlockDestructionProfile(DestructionTier.TIER_2_HEAVY, (45f + (h - 0.95f) * 50f).coerceIn(45f, 75f))
                h <= 2.20f -> BlockDestructionProfile(DestructionTier.TIER_3_MASONRY, (85f + (h - 1.50f) * 60f).coerceIn(85f, 130f))
                else -> BlockDestructionProfile(DestructionTier.TIER_4_FORTIFIED, (140f + (h - 2.20f) * 40f).coerceIn(140f, 190f))
            }
        }
    }

    /**
     * Tool duration multiplier for Cataclysm brute-force bashing:
     * - Specialized breaching tools speed up destruction significantly (~35-40% faster)
     * - Standard tools run near base duration (0.80x – 0.92x)
     * - Fragile primitive tools are slower (1.25x) and risk snapping under periodic wear
     */
    fun toolDurationMultiplier(blockId: Byte, heldItemId: Int): Float {
        if (heldItemId <= 0) return if (profileFor(blockId).tier == DestructionTier.TIER_0_FRAGILE) 1.0f else 1.18f
        if (CddaPrimitiveTools.isPrimitiveTool(heldItemId)) return 1.25f

        val def = BlockRegistry.get(blockId)
        val isWood = def.sound == SoundKind.WOOD || def.preferredTool == ToolType.AXE || def.requiredTool == ToolType.AXE
        val isEarth = def.preferredTool == ToolType.SHOVEL || def.requiredTool == ToolType.SHOVEL ||
            blockId == BlockId.SANDBAG_WALL || blockId == BlockId.ASPHALT || blockId == BlockId.ASPHALT_STRIPE
        val isMetalOrFortified = def.sound == SoundKind.ORE ||
            blockId == BlockId.CORRUGATED_STEEL ||
            blockId == BlockId.SCRAP_PANEL ||
            blockId == BlockId.METAL_LOCKER ||
            blockId == BlockId.BUILT_LOCKER ||
            blockId == BlockId.TOOL_BIN ||
            blockId == BlockId.CHAINLINK_FENCE ||
            blockId == BlockId.REINFORCED_FRAME ||
            blockId == BlockId.SECURITY_SAFE ||
            blockId == BlockId.BUNKER_DOOR ||
            blockId == BlockId.IRON_DOOR ||
            blockId == BlockId.MANHOLE_HATCH ||
            blockId == BlockId.METAL_GRATE ||
            blockId == BlockId.SUBWAY_RAIL ||
            blockId == BlockId.THIRD_RAIL ||
            blockId == BlockId.WOOD_STOVE ||
            blockId == BlockId.FUEL_GENERATOR ||
            blockId == BlockId.BATTERY_BANK ||
            blockId == BlockId.AUTODOC_RIG
        val isMasonry = def.sound == SoundKind.STONE ||
            blockId == BlockId.URBAN_BRICK ||
            blockId == BlockId.CINDER_BLOCK ||
            blockId == BlockId.CONCRETE_BRICK ||
            blockId == BlockId.SIDEWALK ||
            blockId == BlockId.INDUSTRIAL_FLOOR

        return when (heldItemId) {
            ItemId.WELDING_TORCH -> when {
                isMetalOrFortified -> 0.60f
                isMasonry -> 0.78f
                else -> 0.90f
            }
            ItemId.REINFORCED_CROWBAR -> when {
                isMasonry || isMetalOrFortified -> 0.64f
                isWood -> 0.70f
                else -> 0.78f
            }
            ItemId.CROWBAR -> when {
                isMasonry || isMetalOrFortified -> 0.82f
                isWood -> 0.86f
                else -> 0.92f
            }
            ItemId.WRENCH -> when {
                isMetalOrFortified -> 0.82f
                isMasonry -> 0.90f
                else -> 0.95f
            }
            ItemId.SCRAP_AXE -> when {
                isWood -> 0.64f
                blockId == BlockId.COMMERCIAL_AWNING || blockId == BlockId.WINDOW_CURTAIN_CLOSED -> 0.68f
                else -> 0.95f
            }
            ItemId.SCRAP_SHOVEL -> when {
                isEarth -> 0.62f
                else -> 0.95f
            }
            else -> {
                val heldDef = ItemRegistry.get(heldItemId)
                if (heldDef != null && heldDef.toolType != ToolType.NONE && heldDef.toolType == def.preferredTool) {
                    when (heldDef.toolTier) {
                        ToolTier.DIAMOND, ToolTier.VOID, ToolTier.DRAGON -> 0.66f
                        ToolTier.IRON, ToolTier.GOLD -> 0.80f
                        ToolTier.COPPER, ToolTier.STONE -> 0.88f
                        else -> 0.96f
                    }
                } else {
                    1.08f
                }
            }
        }
    }

    /**
     * Resolves total Cataclysm brute-force destruction seconds for [blockId] given the held item,
     * player skills, and current CDDA speed (100 = normal).
     *
     * Strictly guarantees that any deconstructible block always takes significantly longer to destroy
     * by brute force than via timed deconstruction.
     */
    fun bruteForceSeconds(
        blockId: Byte,
        heldItemId: Int,
        skills: PlayerSkills? = null,
        cddaSpeed: Int = CddaMovementAndTime.BASE_SPEED,
    ): Float {
        val profile = profileFor(blockId)
        val toolMult = toolDurationMultiplier(blockId, heldItemId)
        val governingSkill = governingSkillFor(blockId)
        val skillLv = skills?.getLevel(governingSkill) ?: 0
        val skillFactor = (1.0f - skillLv * 0.02f).coerceIn(0.82f, 1.0f)

        val raw = profile.baseSeconds * toolMult * skillFactor
        val scaled = CddaMovementAndTime.scaleDurationForSpeed(raw, cddaSpeed)
        val deconstructTarget = unifiedDeconstructTargetFor(blockId)
        val floorSec = if (deconstructTarget != null) {
            val deconSec = resolvedDeconstructSeconds(deconstructTarget, skills, cddaSpeed)
            maxOf(1.5f, deconSec * 1.65f)
        } else {
            1.2f
        }
        return scaled.coerceAtLeast(floorSec)
    }

    private fun governingSkillFor(blockId: Byte): SkillId {
        unifiedDeconstructTargetFor(blockId)?.let { return it.skill }
        val def = BlockRegistry.get(blockId)
        return when {
            def.sound == SoundKind.WOOD || def.preferredTool == ToolType.AXE -> SkillId.FABRICATION
            def.sound == SoundKind.ORE -> SkillId.MECHANICS
            else -> SkillId.SURVIVAL
        }
    }

    /**
     * Returns rubble-focused, degraded salvage drops when a Cataclysm block is destroyed by brute force
     * rather than cleanly dismantled with timed deconstruction.
     */
    fun smashedSalvageDropsFor(blockId: Byte, rng: Random): List<CddaLootTables.Drop> {
        // Player-built furniture already specifies degraded smashedDrops (kindling / minimal scrap)
        CddaFurnitureCatalog.blueprintForBlock(blockId)?.let { bp ->
            return bp.smashedDrops.filter { it.count > 0 }.map { CddaLootTables.Drop(it.itemId, it.count) }
        }
        return when (blockId) {
            // Masonry & Roadway -> pure broken Rubble (no bonus nails/metal/rubber)
            BlockId.URBAN_BRICK,
            BlockId.CINDER_BLOCK,
            BlockId.CONCRETE_BRICK,
            BlockId.SIDEWALK,
            BlockId.ASPHALT,
            BlockId.ASPHALT_STRIPE,
            BlockId.BRICK_BLOCK,
            BlockId.COBBLESTONE,
            BlockId.COBBLE_STAIRS,
            BlockId.STONE_SLAB,
            BlockId.FURNACE -> listOf(CddaLootTables.Drop(BlockId.RUBBLE.toInt() and 0xFF, 1))

            // Wood structures, walls & shelving -> splintered Kindling (no intact Wood Planks or nails)
            BlockId.DRYWALL,
            BlockId.SUPPLY_CRATE,
            BlockId.STORE_SHELF,
            BlockId.PARK_BENCH,
            BlockId.PLYWOOD_BARRICADE,
            BlockId.BARN_PLANK,
            BlockId.BRIDGE_DECK,
            BlockId.WOOD_DOOR,
            BlockId.REINFORCED_BARRICADE,
            BlockId.SMOKING_RACK,
            BlockId.BUTCHER_RACK,
            BlockId.WOODEN_CHAIR,
            BlockId.KITCHEN_COUNTER,
            BlockId.DRESSER_CABINET,
            BlockId.OFFICE_DESK,
            BlockId.FENCE,
            BlockId.WOOD_STAIRS,
            BlockId.BOOKSHELF,
            BlockId.CHEST,
            BlockId.CRAFT_TABLE,
            BlockId.NAILBOARD_TRAP,
            BlockId.OAK_PLANKS,
            BlockId.BIRCH_PLANKS,
            BlockId.SPRUCE_PLANKS,
            BlockId.JUNGLE_PLANKS,
            BlockId.MANGROVE_PLANKS,
            BlockId.ACACIA_PLANKS,
            BlockId.DARK_OAK_PLANKS,
            BlockId.CHERRY_PLANKS,
            BlockId.PALE_OAK_PLANKS,
            BlockId.BAMBOO_PLANKS -> listOf(CddaLootTables.Drop(ItemId.KINDLING, rng.nextInt(1, 3)))

            // Upholstered wooden furniture -> splintered Kindling + single torn rag
            BlockId.SOFA_COUCH,
            BlockId.BED_FRAME -> listOf(
                CddaLootTables.Drop(ItemId.KINDLING, 1),
                CddaLootTables.Drop(ItemId.CLOTH_RAG, 1),
            )

            // Metal walls, lockers, rails, grates -> mangled Scrap Metal only (no steel hardware / wire)
            BlockId.CORRUGATED_STEEL,
            BlockId.SCRAP_PANEL,
            BlockId.CHAINLINK_FENCE,
            BlockId.METAL_LOCKER,
            BlockId.TOOL_BIN,
            BlockId.INDUSTRIAL_FLOOR,
            BlockId.SUBWAY_RAIL,
            BlockId.THIRD_RAIL,
            BlockId.MANHOLE_HATCH,
            BlockId.METAL_GRATE,
            BlockId.IRON_DOOR,
            BlockId.RAIN_FUNNEL,
            BlockId.BEAR_TRAP,
            BlockId.CALTROPS -> listOf(CddaLootTables.Drop(ItemId.SCRAP_METAL, 1))

            // Cast-iron / enameled porcelain bathtub -> rubble + scrap
            BlockId.BATHTUB -> listOf(
                CddaLootTables.Drop(BlockId.RUBBLE.toInt() and 0xFF, 1),
                CddaLootTables.Drop(ItemId.SCRAP_METAL, 1),
            )

            // Fortified Alloy & Safes -> battered Scrap Metal (no intact Refined Alloy or Steel Hardware)
            BlockId.SECURITY_SAFE,
            BlockId.REINFORCED_FRAME,
            BlockId.BUNKER_DOOR -> listOf(CddaLootTables.Drop(ItemId.SCRAP_METAL, rng.nextInt(1, 3)))

            // Electronics, Lights & Powered Machines -> smashed Broken Electronics + Glass/Scrap (no intact kits/circuits)
            BlockId.COMPUTER_TERMINAL,
            BlockId.AUTODOC_RIG,
            BlockId.SOLAR_PANEL,
            BlockId.POWERED_MINIFRIDGE,
            BlockId.CHARGING_STATION,
            BlockId.BATTERY_BANK,
            BlockId.FUEL_GENERATOR -> listOf(
                CddaLootTables.Drop(ItemId.BROKEN_ELECTRONICS, 1),
                CddaLootTables.Drop(ItemId.SCRAP_METAL, 1),
            )

            BlockId.EMERGENCY_LIGHT_RED,
            BlockId.LAB_FLUORESCENT,
            BlockId.CEILING_LAMP,
            BlockId.POWERED_WORKLIGHT,
            BlockId.TRIPWIRE_ALARM -> listOf(
                CddaLootTables.Drop(ItemId.BROKEN_ELECTRONICS, 1),
                CddaLootTables.Drop(ItemId.GLASS_SHARD, 1),
            )

            // Fabric / Curtains -> single torn rag
            BlockId.COMMERCIAL_AWNING,
            BlockId.WINDOW_CURTAIN_CLOSED -> listOf(CddaLootTables.Drop(ItemId.CLOTH_RAG, 1))

            // Natural terrain, bushes, rubble piles, glass -> keep standard Cataclysm drops
            else -> CddaLootTables.dismantleDropsFor(blockId, rng)
        }
    }

    /** Formats seconds cleanly for compact HUD readouts (`~8s`, `~1m 18s`). */
    fun formatDurationShort(seconds: Float): String {
        val total = seconds.roundToInt().coerceAtLeast(1)
        if (total < 60) return "~${total}s"
        val mins = total / 60
        val secs = total % 60
        return if (secs == 0) "~${mins}m" else "~${mins}m ${secs}s"
    }
}
