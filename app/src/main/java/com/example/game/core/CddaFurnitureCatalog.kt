package com.example.game.core

/** Categories for the CDDA Construction & Furniture blueprint catalog. */
enum class FurnitureCategory(val label: String) {
    SURVIVAL("Survival"),
    HOMESTEAD("Homestead"),
    FORTIFICATION("Fortifications"),
}

/** Required tool qualities (checked in player pack OR nearby ground drops within 4.5 blocks). */
enum class FurnitureToolQuality(
    val label: String,
    val acceptedItemIds: Set<Int>,
) {
    NONE("No Tool", emptySet()),
    HAMMERING(
        "Hammering / Prying",
        setOf(
            ItemId.CROWBAR, ItemId.REINFORCED_CROWBAR, ItemId.WRENCH, ItemId.SCRAP_AXE,
            ItemId.STONE_HAMMER, ItemId.PRIMITIVE_PRYBAR,
        ),
    ),
    SAWING_OR_AXE(
        "Cutting Wood",
        setOf(ItemId.SCRAP_AXE, ItemId.CROWBAR, ItemId.REINFORCED_CROWBAR, ItemId.STONE_KNIFE),
    ),
    WRENCHING(
        "Wrench / Metalwork",
        setOf(ItemId.WRENCH, ItemId.WELDING_TORCH, ItemId.REINFORCED_CROWBAR),
    ),
    CUTTING(
        "Knife / Sewing",
        setOf(ItemId.COMBAT_KNIFE, ItemId.SEWING_KIT, ItemId.SCRAP_AXE, ItemId.STONE_KNIFE),
    ),
    DIGGING(
        "Digging",
        setOf(ItemId.SCRAP_SHOVEL, ItemId.CROWBAR, ItemId.REINFORCED_CROWBAR, ItemId.PRIMITIVE_PRYBAR),
    ),
    SCREWING(
        "Screwdriver / Electronics",
        setOf(ItemId.SCREWDRIVER, ItemId.WRENCH, ItemId.COMBAT_KNIFE),
    ),
    HEAVY_BREACH(
        "Torch / Heavy Pry",
        setOf(ItemId.WELDING_TORCH, ItemId.REINFORCED_CROWBAR),
    ),
}

/** Placement support requirements for furniture ghosts. */
enum class FurnitureSupportRule {
    /** Must rest on a solid floor block below. */
    FLOOR,
    /** Can rest on a floor block OR brace horizontally against an adjacent wall/frame (e.g. barricades). */
    OPENING_OR_FLOOR,
}

data class FurnitureDrop(val itemId: Int, val count: Int)

/** Lightweight interface implemented by LootDrop so core pooling stays decoupled from sim. */
interface PooledGroundDrop {
    val x: Float
    val y: Float
    val z: Float
    val itemId: Int
    var count: Int
}

/** Blueprint specification for a player-constructed CDDA furniture or fortification block. */
data class FurnitureBlueprint(
    val id: String,
    val name: String,
    val category: FurnitureCategory,
    val blockId: Byte,
    val ingredients: List<RecipeIngredient>,
    val toolQuality: FurnitureToolQuality,
    val skillSpec: SkillActionSpec,
    val buildSeconds: Float,
    val deconstructSeconds: Float,
    /** Null if fixed/immovable (barricades, doors, traps, sandbags). */
    val dragSeconds: Float?,
    /** Intact materials recovered by careful timed deconstruction (75-100%). */
    val deconstructDrops: List<FurnitureDrop>,
    /** Fewer, lower-tier salvage scraps dropped when smashed directly or bashed by zombies. */
    val smashedDrops: List<FurnitureDrop>,
    val utilityTag: String,
    val utilityDescription: String,
    val supportRule: FurnitureSupportRule = FurnitureSupportRule.FLOOR,
    val containerSlots: Int = 0,
    val accentHex: Long = 0xFF38BDF8L,
    val noiseDb: Float = 38f,
) {
    val isMovable: Boolean get() = dragSeconds != null
}

/** Persistent ghost blueprint marker placed in the world before live construction. */
data class PlacedGhostBlueprint(
    val x: Int,
    val y: Int,
    val z: Int,
    val blueprintId: String,
    val facing: Int = BlockOrientation.FACING_SOUTH,
)

/** Live 3D placement preview evaluated from the player's crosshair during Blueprint Placement Mode. */
data class BlueprintPlacementPreview(
    val blueprintId: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val facing: Int,
    val valid: Boolean,
    val invalidReason: String = "",
)

/** Active passive bonuses granted by nearby completed furniture stations. */
data class FurnitureStationBonuses(
    val nearWorkbench: Boolean = false,
    val nearWoodenTable: Boolean = false,
    val nearBookshelf: Boolean = false,
    val nearWoodStove: Boolean = false,
    val nearCanvasCot: Boolean = false,
) {
    private fun isWorkbenchEligible(tab: CddaCraftTab, skill: SkillId?): Boolean =
        tab == CddaCraftTab.GEAR ||
            tab == CddaCraftTab.AMMO ||
            tab == CddaCraftTab.BUILD ||
            skill == SkillId.MECHANICS ||
            skill == SkillId.DEVICES ||
            skill == SkillId.ELECTRONICS

    private fun isTableEligible(tab: CddaCraftTab, skill: SkillId?): Boolean =
        tab == CddaCraftTab.MEDICAL ||
            tab == CddaCraftTab.SALVAGE ||
            skill == SkillId.FOOD_HANDLING

    /** Craft speed multiplier (<1.0 means faster) for a recipe tab/skill. */
    fun craftDurationMultiplier(tab: CddaCraftTab, skill: SkillId? = null): Float {
        var mult = 1.0f
        if (nearWorkbench && isWorkbenchEligible(tab, skill)) {
            mult *= 0.80f // +20% craft speed
        }
        if (nearWoodenTable && isTableEligible(tab, skill)) {
            mult *= 0.88f // +12% prep speed
        }
        return mult
    }

    /**
     * Additive skill success bonus from nearby Improvised Workbench / Wooden Table,
     * scaling upward per level of the active crafting skill (no separate bench tiers).
     */
    fun craftSuccessBonus(tab: CddaCraftTab, skill: SkillId? = null, skillLevel: Int = 0): Float {
        val lvl = skillLevel.coerceAtLeast(0)
        var bonus = 0f
        if (nearWorkbench && isWorkbenchEligible(tab, skill)) {
            bonus += (0.04f + 0.02f * lvl).coerceAtMost(0.20f)
        }
        if (nearWoodenTable && isTableEligible(tab, skill)) {
            bonus += (0.02f + 0.01f * lvl).coerceAtMost(0.10f)
        }
        return bonus.coerceAtMost(0.25f)
    }

    /** Short HUD/toast label for the station bonus applying to a specific recipe tab and skill level. */
    fun stationBonusTag(tab: CddaCraftTab, skill: SkillId? = null, skillLevel: Int = 0): String {
        val speedPct = kotlin.math.round((1.0f - craftDurationMultiplier(tab, skill)) * 100f).toInt()
        val succPct = kotlin.math.round(craftSuccessBonus(tab, skill, skillLevel) * 100f).toInt()
        if (speedPct <= 0 && succPct <= 0) return ""
        val label = when {
            nearWorkbench && isWorkbenchEligible(tab, skill) -> "Workbench"
            nearWoodenTable && isTableEligible(tab, skill) -> "Table"
            else -> return ""
        }
        return if (succPct > 0) " · $label +$speedPct% spd/+$succPct% succ" else " · $label +$speedPct% spd"
    }

    /** Skill XP multiplier from nearby CDDA Bookshelf (+15%). */
    fun skillXpMultiplier(): Float = if (nearBookshelf) 1.15f else 1.0f

    fun summaryBadges(fabricationLevel: Int? = null, survivalLevel: Int? = null): List<String> {
        val out = ArrayList<String>(5)
        if (nearWorkbench) {
            val benchSucc = if (fabricationLevel != null) {
                "+${kotlin.math.round((0.04f + 0.02f * fabricationLevel.coerceAtLeast(0)).coerceAtMost(0.20f) * 100f).toInt()}%"
            } else {
                "+4-20%"
            }
            out += "WORKBENCH +20% SPD/$benchSucc SUCC"
        }
        if (nearWoodenTable) {
            val tableSucc = if (survivalLevel != null) {
                "+${kotlin.math.round((0.02f + 0.01f * survivalLevel.coerceAtLeast(0)).coerceAtMost(0.10f) * 100f).toInt()}%"
            } else {
                "+2-10%"
            }
            out += "TABLE +12% SPD/$tableSucc SUCC"
        }
        if (nearBookshelf) out += "BOOKSHELF +15% XP"
        if (nearWoodStove) out += "STOVE HEAT"
        if (nearCanvasCot) out += "COT +35% REST"
        return out
    }
}

/**
 * Authoritative catalog of all 12 buildable CDDA furniture & fortification blueprints,
 * plus pure Pack + Nearby Ground Drop (4.5-block) material pooling and ghost serialization.
 */
object CddaFurnitureCatalog {
    const val GROUND_POOL_RADIUS: Float = 4.5f
    const val GROUND_POOL_RADIUS_SQ: Float = GROUND_POOL_RADIUS * GROUND_POOL_RADIUS
    const val MAX_PLACED_GHOSTS: Int = 96

    val BLUEPRINTS: List<FurnitureBlueprint> = listOf(
        // --- Core Survival (5) ---
        FurnitureBlueprint(
            id = "canvas_cot",
            name = "Canvas Cot",
            category = FurnitureCategory.SURVIVAL,
            blockId = BlockId.CANVAS_COT,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 4),
                RecipeIngredient(ItemId.CLOTH_RAG, 6),
                RecipeIngredient(ItemId.CORDAGE, 2),
                RecipeIngredient(ItemId.NAILS, 4),
            ),
            toolQuality = FurnitureToolQuality.HAMMERING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 22,
                failSkillXp = 8,
                successProfXp = 18,
                failProfXp = 7,
            ),
            buildSeconds = 3.2f,
            deconstructSeconds = 4.5f,
            dragSeconds = 1.6f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 3),
                FurnitureDrop(ItemId.CLOTH_RAG, 5),
                FurnitureDrop(ItemId.CORDAGE, 2),
                FurnitureDrop(ItemId.NAILS, 3),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 2),
                FurnitureDrop(ItemId.CLOTH_RAG, 2),
            ),
            utilityTag = "+35% REST & HEALING",
            utilityDescription = "Sleep nearby for +35% fatigue recovery, faster limb healing, and no hard-floor soreness.",
            accentHex = 0xFF34D399L,
            noiseDb = 36f,
        ),
        FurnitureBlueprint(
            id = "storage_crate",
            name = "Storage Crate",
            category = FurnitureCategory.SURVIVAL,
            blockId = BlockId.STORAGE_CRATE,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 6),
                RecipeIngredient(ItemId.NAILS, 6),
            ),
            toolQuality = FurnitureToolQuality.HAMMERING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 20,
                failSkillXp = 7,
                successProfXp = 16,
                failProfXp = 6,
            ),
            buildSeconds = 2.8f,
            deconstructSeconds = 4.8f,
            dragSeconds = 2.0f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 5),
                FurnitureDrop(ItemId.NAILS, 4),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 3),
                FurnitureDrop(ItemId.NAILS, 1),
            ),
            utilityTag = "18-SLOT STORAGE",
            utilityDescription = "Persistent 18-slot wooden storage crate. Contents stay intact when dragged.",
            containerSlots = 18,
            accentHex = 0xFFD99A4EL,
            noiseDb = 38f,
        ),
        FurnitureBlueprint(
            id = "wooden_table",
            name = "Wooden Table",
            category = FurnitureCategory.SURVIVAL,
            blockId = BlockId.WOODEN_TABLE,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 5),
                RecipeIngredient(ItemId.NAILS, 4),
            ),
            toolQuality = FurnitureToolQuality.HAMMERING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 18,
                failSkillXp = 6,
                successProfXp = 15,
                failProfXp = 6,
            ),
            buildSeconds = 2.6f,
            deconstructSeconds = 4.2f,
            dragSeconds = 1.7f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 4),
                FurnitureDrop(ItemId.NAILS, 3),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 2),
                FurnitureDrop(ItemId.NAILS, 1),
            ),
            utilityTag = "+12% PREP SPEED",
            utilityDescription = "+12% speed for Food, Medical & Salvage crafts within 3 blocks; slows vaulting zombies.",
            accentHex = 0xFFB0844EL,
            noiseDb = 36f,
        ),
        FurnitureBlueprint(
            id = "wood_stove",
            name = "Wood Stove",
            category = FurnitureCategory.SURVIVAL,
            blockId = BlockId.WOOD_STOVE,
            ingredients = listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 6),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
                RecipeIngredient(ItemId.EMPTY_CAN, 2),
            ),
            toolQuality = FurnitureToolQuality.WRENCHING,
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 28,
                failSkillXp = 9,
                successProfXp = 22,
                failProfXp = 8,
            ),
            buildSeconds = 4.2f,
            deconstructSeconds = 8.5f,
            dragSeconds = 2.8f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.SCRAP_METAL, 5),
                FurnitureDrop(ItemId.STEEL_HARDWARE, 2),
                FurnitureDrop(ItemId.EMPTY_CAN, 1),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.SCRAP_METAL, 2),
            ),
            utilityTag = "INDOOR COOK HEAT",
            utilityDescription = "Safe enclosed stove providing cooking heat and warmth with zero extra kindling cost.",
            accentHex = 0xFFF59E0BL,
            noiseDb = 42f,
        ),
        FurnitureBlueprint(
            id = "window_barricade",
            name = "Window Barricade",
            category = FurnitureCategory.SURVIVAL,
            blockId = BlockId.PLYWOOD_BARRICADE,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 4),
                RecipeIngredient(ItemId.NAILS, 6),
            ),
            toolQuality = FurnitureToolQuality.HAMMERING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 18,
                failSkillXp = 6,
                successProfXp = 14,
                failProfXp = 5,
            ),
            buildSeconds = 2.4f,
            deconstructSeconds = 5.0f,
            dragSeconds = null,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 3),
                FurnitureDrop(ItemId.NAILS, 4),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 2),
            ),
            utilityTag = "BLOCKS ZOMBIES",
            utilityDescription = "Seals windows and doorways, blocking zombie sightlines and forcing them to bash through.",
            supportRule = FurnitureSupportRule.OPENING_OR_FLOOR,
            accentHex = 0xFFC2955BL,
            noiseDb = 40f,
        ),

        // --- Homestead & Workshop (3) ---
        FurnitureBlueprint(
            id = "metal_locker",
            name = "Metal Storage Locker",
            category = FurnitureCategory.HOMESTEAD,
            blockId = BlockId.BUILT_LOCKER,
            ingredients = listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 8),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 3),
                RecipeIngredient(ItemId.NAILS, 4),
            ),
            toolQuality = FurnitureToolQuality.WRENCHING,
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 30,
                failSkillXp = 10,
                successProfXp = 22,
                failProfXp = 8,
            ),
            buildSeconds = 4.4f,
            deconstructSeconds = 9.5f,
            dragSeconds = 3.0f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.SCRAP_METAL, 6),
                FurnitureDrop(ItemId.STEEL_HARDWARE, 2),
                FurnitureDrop(ItemId.NAILS, 3),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.SCRAP_METAL, 3),
            ),
            utilityTag = "27-SLOT LOCKER",
            utilityDescription = "High-capacity 27-slot heavy steel locker with high bash resistance.",
            containerSlots = 27,
            accentHex = 0xFF64748BL,
            noiseDb = 44f,
        ),
        FurnitureBlueprint(
            id = "cdda_bookshelf",
            name = "Survivor Bookshelf",
            category = FurnitureCategory.HOMESTEAD,
            blockId = BlockId.CDDA_BOOKSHELF,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 6),
                RecipeIngredient(ItemId.NAILS, 6),
                RecipeIngredient(ItemId.CLOTH_RAG, 2),
            ),
            toolQuality = FurnitureToolQuality.HAMMERING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 24,
                failSkillXp = 8,
                successProfXp = 18,
                failProfXp = 7,
            ),
            buildSeconds = 3.4f,
            deconstructSeconds = 5.2f,
            dragSeconds = 2.2f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 5),
                FurnitureDrop(ItemId.NAILS, 4),
                FurnitureDrop(ItemId.CLOTH_RAG, 2),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 3),
                FurnitureDrop(ItemId.CLOTH_RAG, 1),
            ),
            utilityTag = "+15% SKILL XP",
            utilityDescription = "Reference shelf granting +15% skill XP when crafting, building, or treating wounds within 5 blocks.",
            accentHex = 0xFFA78BFAL,
            noiseDb = 36f,
        ),
        FurnitureBlueprint(
            id = "improvised_workbench",
            name = "Improvised Workbench",
            category = FurnitureCategory.HOMESTEAD,
            blockId = BlockId.IMPROVISED_WORKBENCH,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 8),
                RecipeIngredient(ItemId.SCRAP_METAL, 4),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
                RecipeIngredient(ItemId.NAILS, 8),
            ),
            toolQuality = FurnitureToolQuality.WRENCHING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY, ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 34,
                failSkillXp = 11,
                successProfXp = 24,
                failProfXp = 9,
            ),
            buildSeconds = 4.6f,
            deconstructSeconds = 8.0f,
            dragSeconds = 2.6f,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 6),
                FurnitureDrop(ItemId.SCRAP_METAL, 3),
                FurnitureDrop(ItemId.STEEL_HARDWARE, 2),
                FurnitureDrop(ItemId.NAILS, 6),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 3),
                FurnitureDrop(ItemId.SCRAP_METAL, 1),
            ),
            utilityTag = "+20% SPD / +10% SUCC",
            utilityDescription = "Sturdy vise bench granting +20% speed & +10% skill success on Gear, Ammo, Mechanics & Devices within 4 blocks.",
            accentHex = 0xFF38BDF8L,
            noiseDb = 42f,
        ),

        // --- Fortifications & Defenses (4) ---
        FurnitureBlueprint(
            id = "reinforced_door",
            name = "Reinforced Wooden Door",
            category = FurnitureCategory.FORTIFICATION,
            blockId = BlockId.REINFORCED_DOOR,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 6),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
                RecipeIngredient(ItemId.NAILS, 6),
            ),
            toolQuality = FurnitureToolQuality.HAMMERING,
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 28,
                failSkillXp = 9,
                successProfXp = 20,
                failProfXp = 8,
            ),
            buildSeconds = 3.8f,
            deconstructSeconds = 10.5f,
            dragSeconds = null,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 5),
                FurnitureDrop(ItemId.STEEL_HARDWARE, 2),
                FurnitureDrop(ItemId.NAILS, 4),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 3),
                FurnitureDrop(ItemId.SCRAP_METAL, 1),
            ),
            utilityTag = "LATCHABLE DOOR",
            utilityDescription = "Steel-braced door you can open, close, and bolt with an interior latch to stop zombies.",
            supportRule = FurnitureSupportRule.OPENING_OR_FLOOR,
            accentHex = 0xFFEA8C55L,
            noiseDb = 42f,
        ),
        FurnitureBlueprint(
            id = "spike_trap",
            name = "Spike Pit Trap",
            category = FurnitureCategory.FORTIFICATION,
            blockId = BlockId.SPIKE_TRAP,
            ingredients = listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 4),
                RecipeIngredient(ItemId.NAILS, 6),
                RecipeIngredient(ItemId.CORDAGE, 1),
            ),
            toolQuality = FurnitureToolQuality.DIGGING,
            skillSpec = SkillActionSpec(
                skill = SkillId.DEVICES,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.TRAP_DISARMING),
                successSkillXp = 26,
                failSkillXp = 8,
                successProfXp = 20,
                failProfXp = 7,
            ),
            buildSeconds = 3.4f,
            deconstructSeconds = 4.2f,
            dragSeconds = null,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.WOOD_PLANK, 3),
                FurnitureDrop(ItemId.NAILS, 4),
                FurnitureDrop(ItemId.CORDAGE, 1),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.KINDLING, 2),
            ),
            utilityTag = "PIERCE & SLOW TRAP",
            utilityDescription = "Armed spike bed that impales, bleeds, and slows zombies stepping across it.",
            accentHex = 0xFFEF4444L,
            noiseDb = 34f,
        ),
        FurnitureBlueprint(
            id = "snare_trap",
            name = "Snare Trap",
            category = FurnitureCategory.FORTIFICATION,
            blockId = BlockId.SNARE_TRAP,
            ingredients = listOf(
                RecipeIngredient(ItemId.CORDAGE, 2),
                RecipeIngredient(ItemId.SCRAP_METAL, 2),
                RecipeIngredient(ItemId.KINDLING, 2),
            ),
            toolQuality = FurnitureToolQuality.CUTTING,
            skillSpec = SkillActionSpec(
                skill = SkillId.DEVICES,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.TRAP_DISARMING),
                successSkillXp = 24,
                failSkillXp = 7,
                successProfXp = 18,
                failProfXp = 6,
            ),
            buildSeconds = 2.6f,
            deconstructSeconds = 3.5f,
            dragSeconds = null,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.CORDAGE, 2),
                FurnitureDrop(ItemId.SCRAP_METAL, 1),
                FurnitureDrop(ItemId.KINDLING, 1),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.SCRAP_METAL, 1),
            ),
            utilityTag = "SNARE & IMMOBILIZE",
            utilityDescription = "Tripwire snare that hobbles pursuing zombies and can be safely disarmed via Devices.",
            accentHex = 0xFFA78BFAL,
            noiseDb = 28f,
        ),
        FurnitureBlueprint(
            id = "sandbag_wall",
            name = "Sandbag Wall",
            category = FurnitureCategory.FORTIFICATION,
            blockId = BlockId.SANDBAG_WALL,
            ingredients = listOf(
                RecipeIngredient(ItemId.CLOTH_RAG, 6),
                RecipeIngredient(ItemId.CORDAGE, 2),
                RecipeIngredient(ItemId.WOOD_PLANK, 2),
            ),
            toolQuality = FurnitureToolQuality.DIGGING,
            skillSpec = SkillActionSpec(
                skill = SkillId.SURVIVAL,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 26,
                failSkillXp = 8,
                successProfXp = 18,
                failProfXp = 7,
            ),
            buildSeconds = 3.8f,
            deconstructSeconds = 10.0f,
            dragSeconds = null,
            deconstructDrops = listOf(
                FurnitureDrop(ItemId.CLOTH_RAG, 5),
                FurnitureDrop(ItemId.CORDAGE, 2),
                FurnitureDrop(ItemId.WOOD_PLANK, 1),
            ),
            smashedDrops = listOf(
                FurnitureDrop(ItemId.CLOTH_RAG, 2),
                FurnitureDrop(ItemId.KINDLING, 1),
            ),
            utilityTag = "HEAVY FORTIFICATION",
            utilityDescription = "Dense stacked sandbags with high blast and brute-zombie bash resistance.",
            accentHex = 0xFF9C8F68L,
            noiseDb = 32f,
        ),
    )

    private val byId: Map<String, FurnitureBlueprint> = BLUEPRINTS.associateBy { it.id }
    private val byBlockId: Map<Byte, FurnitureBlueprint> = BLUEPRINTS.associateBy { it.blockId }

    fun findById(id: String): FurnitureBlueprint? = byId[id]

    fun blueprintForBlock(blockId: Byte): FurnitureBlueprint? = byBlockId[blockId]

    const val PACK_SLOT_COUNT: Int = 36

    /** Returns true if a ground drop is within 4.5 blocks of the player for construction material/tool pooling. */
    fun isDropInPoolRange(drop: PooledGroundDrop, playerX: Float, playerY: Float, playerZ: Float): Boolean {
        val dx = drop.x - playerX
        val dy = drop.y - playerY
        val dz = drop.z - playerZ
        return dx * dx + dy * dy + dz * dz <= GROUND_POOL_RADIUS_SQ
    }

    /** Checks whether the player has an accepted tool for [quality] in pack/hotbar OR within 4.5 blocks on the ground. */
    fun hasToolQuality(
        slots: Array<InventorySlot>,
        drops: List<PooledGroundDrop>,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        quality: FurnitureToolQuality,
    ): Boolean {
        if (quality == FurnitureToolQuality.NONE) return true
        for (i in 0 until PACK_SLOT_COUNT.coerceAtMost(slots.size)) {
            val s = slots[i]
            if (!s.isEmpty && s.itemId in quality.acceptedItemIds) return true
        }
        for (d in drops) {
            if (d.count > 0 && d.itemId in quality.acceptedItemIds && isDropInPoolRange(d, playerX, playerY, playerZ)) {
                return true
            }
        }
        return false
    }

    /** Counts how many of [itemId] exist across pack/hotbar + nearby 4.5-block ground drops. */
    fun countItemWithGround(
        slots: Array<InventorySlot>,
        drops: List<PooledGroundDrop>,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        itemId: Int,
    ): Int {
        var total = 0
        for (i in 0 until PACK_SLOT_COUNT.coerceAtMost(slots.size)) {
            val s = slots[i]
            if (!s.isEmpty && s.itemId == itemId) total += s.count
        }
        for (d in drops) {
            if (d.itemId == itemId && d.count > 0 && isDropInPoolRange(d, playerX, playerY, playerZ)) {
                total += d.count
            }
        }
        return total
    }

    fun countItemInPackOnly(slots: Array<InventorySlot>, itemId: Int): Int {
        var total = 0
        for (i in 0 until PACK_SLOT_COUNT.coerceAtMost(slots.size)) {
            val s = slots[i]
            if (!s.isEmpty && s.itemId == itemId) total += s.count
        }
        return total
    }

    fun canAffordWithGround(
        slots: Array<InventorySlot>,
        drops: List<PooledGroundDrop>,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        ingredients: List<RecipeIngredient>,
    ): Boolean {
        for (ing in ingredients) {
            if (countItemWithGround(slots, drops, playerX, playerY, playerZ, ing.itemId) < ing.count) {
                return false
            }
        }
        return true
    }

    /** UI-facing variant pooling pack/hotbar slots with [HudSnapshot.nearbyGroundDrops]. */
    fun hasToolQualityWithNearbyHud(
        slots: Array<InventorySlot>,
        nearbyDrops: List<NearbyGroundDropHud>,
        quality: FurnitureToolQuality,
    ): Boolean {
        if (quality == FurnitureToolQuality.NONE) return true
        for (i in 0 until PACK_SLOT_COUNT.coerceAtMost(slots.size)) {
            val s = slots[i]
            if (!s.isEmpty && s.itemId in quality.acceptedItemIds) return true
        }
        for (d in nearbyDrops) {
            if (d.count > 0 && d.itemId in quality.acceptedItemIds && d.distance <= GROUND_POOL_RADIUS) {
                return true
            }
        }
        return false
    }

    /** UI-facing variant counting an item across pack/hotbar slots and [HudSnapshot.nearbyGroundDrops]. */
    fun countItemWithNearbyHud(
        slots: Array<InventorySlot>,
        nearbyDrops: List<NearbyGroundDropHud>,
        itemId: Int,
    ): Int {
        var total = countItemInPackOnly(slots, itemId)
        for (d in nearbyDrops) {
            if (d.itemId == itemId && d.count > 0 && d.distance <= GROUND_POOL_RADIUS) {
                total += d.count
            }
        }
        return total
    }

    fun canAffordWithNearbyHud(
        slots: Array<InventorySlot>,
        nearbyDrops: List<NearbyGroundDropHud>,
        ingredients: List<RecipeIngredient>,
    ): Boolean = ingredients.all { countItemWithNearbyHud(slots, nearbyDrops, it.itemId) >= it.count }

    /**
     * Deducts [ingredients] from the player's inventory slots first, then draws any remainder from
     * nearby 4.5-block ground drops. Returns the exact items consumed (for full refund on build cancel).
     */
    fun <T : PooledGroundDrop> deductWithGround(
        slots: Array<InventorySlot>,
        drops: MutableList<T>,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        ingredients: List<RecipeIngredient>,
    ): List<RecipeIngredient> {
        val consumed = ArrayList<RecipeIngredient>(ingredients.size)
        for (ing in ingredients) {
            var remaining = ing.count
            // 1) Deduct from inventory pack/hotbar first (never touch armor slots 36..40)
            for (i in 0 until PACK_SLOT_COUNT.coerceAtMost(slots.size)) {
                if (remaining <= 0) break
                val s = slots[i]
                if (s.isEmpty || s.itemId != ing.itemId) continue
                val take = minOf(remaining, s.count)
                val left = s.count - take
                slots[i] = if (left <= 0) InventorySlot() else s.copy(count = left)
                remaining -= take
            }
            // 2) Deduct remainder from nearby 4.5-block ground drops
            if (remaining > 0) {
                val it = drops.iterator()
                while (it.hasNext() && remaining > 0) {
                    val d = it.next()
                    if (d.itemId != ing.itemId || d.count <= 0) continue
                    if (!isDropInPoolRange(d, playerX, playerY, playerZ)) continue
                    val take = minOf(remaining, d.count)
                    d.count -= take
                    remaining -= take
                    if (d.count <= 0) it.remove()
                }
            }
            val taken = ing.count - remaining
            if (taken > 0) consumed += RecipeIngredient(ing.itemId, taken)
        }
        return consumed
    }

    /** Encodes placed ghost blueprints as `x:y:z:id:facing|...` for the `;BLUE=` skillsBlob meta-section. */
    fun encodeGhosts(ghosts: Collection<PlacedGhostBlueprint>): String {
        if (ghosts.isEmpty()) return ""
        return ghosts.take(MAX_PLACED_GHOSTS).joinToString("|") { g ->
            "${g.x}:${g.y}:${g.z}:${g.blueprintId}:${g.facing and 0x3}"
        }
    }

    /** Decodes placed ghost blueprints from a `;BLUE=` metadata section, ignoring malformed entries. */
    fun decodeGhosts(section: String?): List<PlacedGhostBlueprint> {
        if (section.isNullOrBlank()) return emptyList()
        val out = ArrayList<PlacedGhostBlueprint>()
        for (entry in section.split('|')) {
            val parts = entry.split(':')
            if (parts.size != 5) continue
            val x = parts[0].toIntOrNull() ?: continue
            val y = parts[1].toIntOrNull() ?: continue
            val z = parts[2].toIntOrNull() ?: continue
            val bpId = parts[3]
            if (findById(bpId) == null) continue
            val facing = (parts[4].toIntOrNull() ?: 0) and 0x3
            out += PlacedGhostBlueprint(x, y, z, bpId, facing)
        }
        return out
    }
}
