package com.example.game.core

import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Tool quality required to disassemble looted items and gear cleanly. */
enum class DisassemblyToolQuality(
    val label: String,
    val acceptedItemIds: Set<Int>,
) {
    NONE("No Tool", emptySet()),
    SCREWING(
        "Screwdriver",
        setOf(ItemId.SCREWDRIVER, ItemId.COMBAT_KNIFE, ItemId.LOCKPICK_KIT),
    ),
    PRYING(
        "Crowbar / Prybar",
        setOf(ItemId.CROWBAR, ItemId.REINFORCED_CROWBAR, ItemId.PRIMITIVE_PRYBAR),
    ),
    WRENCHING(
        "Wrench / Torches",
        setOf(ItemId.WRENCH, ItemId.WELDING_TORCH),
    ),
    CUTTING(
        "Knife / Sewing Kit",
        setOf(ItemId.COMBAT_KNIFE, ItemId.STONE_KNIFE, ItemId.SCRAP_AXE, ItemId.SEWING_KIT),
    ),
}

data class DisassemblyYield(
    val itemId: Int,
    val minCount: Int,
    val maxCount: Int = minCount,
    val bonusChance: Float = 1.0f,
)

data class DisassemblySpec(
    val targetItemId: Int,
    val requiredQualities: List<DisassemblyToolQuality>,
    val skill: SkillId,
    val proficiencies: List<ProficiencyId>,
    val baseSeconds: Float,
    val skillXp: Int,
    val profXp: Int,
    val yields: List<DisassemblyYield>,
)

sealed interface DisassemblyCheck {
    data class Blocked(val reason: String, val missingQuality: DisassemblyToolQuality? = null) : DisassemblyCheck
    data class Ready(
        val spec: DisassemblySpec,
        val durationSeconds: Float,
        val successChance: Float,
        val usedMultitool: Boolean,
        val label: String,
    ) : DisassemblyCheck
}

data class ToolRepairSpec(
    val itemId: Int,
    val maxDurability: Int,
    val repairMaterialId: Int,
    val usesMetalTool: Boolean,
)

sealed interface ToolRepairCheck {
    data class Blocked(val reason: String) : ToolRepairCheck
    data class Ready(
        val spec: ToolRepairSpec,
        val currentDurability: Int,
        val maxDurability: Int,
        val expectedGain: Int,
        val materialCost: Int,
        val durationSeconds: Float,
        val usesWeldingTorchSlot: Int,
        val actionLabel: String,
    ) : ToolRepairCheck
}

data class ToolWearOutcome(
    val nextDurability: Int,
    val destroyed: Boolean,
    val snappedByChance: Boolean,
)

/**
 * Authoritative Cataclysm v5 catalog for timed tool-gated item disassembly,
 * component recovery, and non-garment hand-tool / melee-weapon repair & wear.
 */
object CddaDisassemblyCatalog {
    const val NEARBY_TOOL_RADIUS = 4.5f

    val SPECS: List<DisassemblySpec> = listOf(
        // --- Electronics & Power Hardware ---
        DisassemblySpec(
            targetItemId = ItemId.BROKEN_ELECTRONICS,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 2.6f,
            skillXp = 18,
            profXp = 14,
            yields = listOf(
                DisassemblyYield(ItemId.COPPER_WIRE, 1, 2, 1.0f),
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 1, 2, 1.0f),
                DisassemblyYield(ItemId.CIRCUIT_BOARD, 1, 1, 0.72f),
                DisassemblyYield(ItemId.BATTERY, 1, 1, 0.45f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SIGNAL_RADIO,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 3.2f,
            skillXp = 22,
            profXp = 18,
            yields = listOf(
                DisassemblyYield(ItemId.CIRCUIT_BOARD, 1, 1, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.FLASHLIGHT,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 2.1f,
            skillXp = 14,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 1, 2, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 1, 1, 1.0f),
                DisassemblyYield(ItemId.GLASS_SHARD, 1, 1, 0.75f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_SOLAR_PANEL,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING, DisassemblyToolQuality.WRENCHING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 4.4f,
            skillXp = 32,
            profXp = 24,
            yields = listOf(
                DisassemblyYield(ItemId.CIRCUIT_BOARD, 2, 2, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 3, 4, 1.0f),
                DisassemblyYield(ItemId.GLASS_SHARD, 2, 3, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_BATTERY_BANK,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING, DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 4.2f,
            skillXp = 28,
            profXp = 22,
            yields = listOf(
                DisassemblyYield(ItemId.BATTERY, 3, 4, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_FUEL_GENERATOR,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 4.8f,
            skillXp = 34,
            profXp = 24,
            yields = listOf(
                DisassemblyYield(ItemId.ENGINE_PART, 1, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.FUEL_CAN, 1, 1, 0.85f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_POWERED_WORKLIGHT,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 2.8f,
            skillXp = 18,
            profXp = 12,
            yields = listOf(
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 2, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 1, 2, 1.0f),
                DisassemblyYield(ItemId.GLASS_SHARD, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_POWERED_MINIFRIDGE,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING, DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 4.5f,
            skillXp = 30,
            profXp = 20,
            yields = listOf(
                DisassemblyYield(ItemId.CIRCUIT_BOARD, 1, 2, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
                DisassemblyYield(ItemId.RUBBER, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_CHARGING_STATION,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 3.4f,
            skillXp = 24,
            profXp = 16,
            yields = listOf(
                DisassemblyYield(ItemId.CIRCUIT_BOARD, 1, 1, 1.0f),
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 2, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.ITEM_AUTODOC_RIG,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING, DisassemblyToolQuality.WRENCHING),
            skill = SkillId.ELECTRONICS,
            proficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
            baseSeconds = 5.0f,
            skillXp = 36,
            profXp = 26,
            yields = listOf(
                DisassemblyYield(ItemId.CIRCUIT_BOARD, 2, 3, 1.0f),
                DisassemblyYield(ItemId.REFINED_ALLOY, 1, 2, 1.0f),
                DisassemblyYield(ItemId.ANTISEPTIC_VIAL, 1, 1, 0.80f),
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 4, 1.0f),
            ),
        ),

        // --- Firearms & Magazines ---
        DisassemblySpec(
            targetItemId = ItemId.PISTOL,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 3.3f,
            skillXp = 24,
            profXp = 20,
            yields = listOf(
                DisassemblyYield(ItemId.STEEL_HARDWARE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 1, 1, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SMG,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 3.9f,
            skillXp = 28,
            profXp = 22,
            yields = listOf(
                DisassemblyYield(ItemId.STEEL_HARDWARE, 3, 4, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 3, 4, 1.0f),
                DisassemblyYield(ItemId.REFINED_ALLOY, 1, 1, 0.65f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SHOTGUN,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 3.8f,
            skillXp = 26,
            profXp = 22,
            yields = listOf(
                DisassemblyYield(ItemId.STEEL_HARDWARE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 3, 4, 1.0f),
                DisassemblyYield(ItemId.WOOD_PLANK, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.RIFLE,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING, DisassemblyToolQuality.WRENCHING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 4.4f,
            skillXp = 32,
            profXp = 26,
            yields = listOf(
                DisassemblyYield(ItemId.REFINED_ALLOY, 1, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 3, 4, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.GRENADE_LAUNCHER,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING, DisassemblyToolQuality.WRENCHING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS, ProficiencyId.ORDNANCE_HANDLING),
            baseSeconds = 4.6f,
            skillXp = 34,
            profXp = 26,
            yields = listOf(
                DisassemblyYield(ItemId.REFINED_ALLOY, 2, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.CASING_POWDER, 1, 2, 0.70f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.MAG_9MM,
            requiredQualities = listOf(DisassemblyToolQuality.PRYING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 1.8f,
            skillXp = 10,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 1, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 1, 0.75f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.MAG_SMG,
            requiredQualities = listOf(DisassemblyToolQuality.PRYING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 2.0f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 1, 0.85f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.MAG_RIFLE,
            requiredQualities = listOf(DisassemblyToolQuality.PRYING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 2.1f,
            skillXp = 12,
            profXp = 12,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 2, 0.85f),
            ),
        ),

        // --- Tools, Melee Weapons & Vessels ---
        DisassemblySpec(
            targetItemId = ItemId.WELDING_TORCH,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 3.2f,
            skillXp = 22,
            profXp = 16,
            yields = listOf(
                DisassemblyYield(ItemId.COPPER_WIRE, 2, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 2, 2, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.WRENCH,
            requiredQualities = listOf(DisassemblyToolQuality.PRYING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 2.4f,
            skillXp = 14,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 1, 0.70f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SCREWDRIVER,
            requiredQualities = listOf(DisassemblyToolQuality.PRYING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 1.9f,
            skillXp = 10,
            profXp = 8,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 1, 1, 1.0f),
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 1, 1, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.CROWBAR,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 2.5f,
            skillXp = 14,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.REINFORCED_CROWBAR,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 3.0f,
            skillXp = 18,
            profXp = 14,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 3, 4, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SCRAP_AXE,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
            baseSeconds = 2.2f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 2, 1.0f),
                DisassemblyYield(ItemId.WOOD_PLANK, 1, 1, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SCRAP_SHOVEL,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
            baseSeconds = 2.2f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 1, 2, 1.0f),
                DisassemblyYield(ItemId.WOOD_PLANK, 1, 1, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.COMBAT_KNIFE,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 2.2f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 2, 1.0f),
                DisassemblyYield(ItemId.RUBBER, 1, 1, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SPEAR,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
            baseSeconds = 2.0f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.WOOD_PLANK, 1, 2, 1.0f),
                DisassemblyYield(ItemId.SCRAP_METAL, 1, 1, 1.0f),
                DisassemblyYield(ItemId.CORDAGE, 1, 1, 0.70f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.PIKE,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 2.9f,
            skillXp = 18,
            profXp = 14,
            yields = listOf(
                DisassemblyYield(ItemId.WOOD_PLANK, 2, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 2, 1.0f),
                DisassemblyYield(ItemId.REFINED_ALLOY, 1, 1, 0.65f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.GUN_CLEANING_KIT,
            requiredQualities = listOf(DisassemblyToolQuality.NONE),
            skill = SkillId.MECHANICS,
            proficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
            baseSeconds = 1.6f,
            skillXp = 8,
            profXp = 8,
            yields = listOf(
                DisassemblyYield(ItemId.CLOTH_RAG, 1, 2, 1.0f),
                DisassemblyYield(ItemId.CHEMICAL_REAGENT, 1, 1, 0.75f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.COOKING_POT,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 2.4f,
            skillXp = 14,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 1, 0.60f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.METAL_CANTEEN,
            requiredQualities = listOf(DisassemblyToolQuality.PRYING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 1.8f,
            skillXp = 10,
            profXp = 8,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 1, 2, 1.0f),
                DisassemblyYield(ItemId.CLOTH_RAG, 1, 1, 0.80f),
            ),
        ),

        // --- Armor, Clothing & Packs ---
        DisassemblySpec(
            targetItemId = ItemId.GAS_MASK,
            requiredQualities = listOf(DisassemblyToolQuality.SCREWING, DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 3.0f,
            skillXp = 20,
            profXp = 14,
            yields = listOf(
                DisassemblyYield(ItemId.RUBBER, 2, 2, 1.0f),
                DisassemblyYield(ItemId.GLASS_SHARD, 1, 1, 1.0f),
                DisassemblyYield(ItemId.CHEMICAL_REAGENT, 1, 1, 0.60f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.KEVLAR_VEST,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.LEATHERWORKING),
            baseSeconds = 3.8f,
            skillXp = 28,
            profXp = 22,
            yields = listOf(
                DisassemblyYield(ItemId.KEVLAR_PLATE, 2, 3, 1.0f),
                DisassemblyYield(ItemId.FABRIC_PATCH, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.STEEL_HELMET,
            requiredQualities = listOf(DisassemblyToolQuality.WRENCHING),
            skill = SkillId.FABRICATION,
            proficiencies = listOf(ProficiencyId.METALWORKING),
            baseSeconds = 3.1f,
            skillXp = 22,
            profXp = 16,
            yields = listOf(
                DisassemblyYield(ItemId.SCRAP_METAL, 2, 3, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 2, 1.0f),
                DisassemblyYield(ItemId.LEATHER_PATCH, 1, 1, 0.75f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.LEATHER_JACKET,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 3.0f,
            skillXp = 20,
            profXp = 16,
            yields = listOf(
                DisassemblyYield(ItemId.LEATHER_PATCH, 2, 3, 1.0f),
                DisassemblyYield(ItemId.FABRIC_PATCH, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.PADDED_VEST,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 2.6f,
            skillXp = 16,
            profXp = 14,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 2, 3, 1.0f),
                DisassemblyYield(ItemId.CLOTH_RAG, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.CLOTH_HOOD,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 1.8f,
            skillXp = 10,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 1, 2, 1.0f),
                DisassemblyYield(ItemId.CLOTH_RAG, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.CARGO_PANTS,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 2.2f,
            skillXp = 14,
            profXp = 12,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 2, 3, 1.0f),
                DisassemblyYield(ItemId.CLOTH_RAG, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.CANVAS_BOOTS,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 2.3f,
            skillXp = 14,
            profXp = 12,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 1, 2, 1.0f),
                DisassemblyYield(ItemId.RUBBER, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.THERMAL_UNDERSHIRT,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 1.9f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 2, 2, 1.0f),
                DisassemblyYield(ItemId.CLOTH_RAG, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.TACTICAL_GLOVES,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.LEATHERWORKING),
            baseSeconds = 2.1f,
            skillXp = 14,
            profXp = 12,
            yields = listOf(
                DisassemblyYield(ItemId.LEATHER_PATCH, 1, 2, 1.0f),
                DisassemblyYield(ItemId.KEVLAR_PLATE, 1, 1, 0.55f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.SCAVENGER_BACKPACK,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 2.5f,
            skillXp = 16,
            profXp = 14,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 2, 3, 1.0f),
                DisassemblyYield(ItemId.CORDAGE, 1, 2, 1.0f),
                DisassemblyYield(ItemId.PLASTIC_SCRAP, 1, 1, 0.80f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.HIKING_PACK,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 3.1f,
            skillXp = 22,
            profXp = 16,
            yields = listOf(
                DisassemblyYield(ItemId.FABRIC_PATCH, 3, 4, 1.0f),
                DisassemblyYield(ItemId.CORDAGE, 2, 2, 1.0f),
                DisassemblyYield(ItemId.STEEL_HARDWARE, 1, 1, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.RUBBER_BOOTS,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 2.4f,
            skillXp = 14,
            profXp = 12,
            yields = listOf(
                DisassemblyYield(ItemId.RUBBER, 2, 3, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.INSULATED_GLOVES,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 2.0f,
            skillXp = 12,
            profXp = 10,
            yields = listOf(
                DisassemblyYield(ItemId.RUBBER, 1, 2, 1.0f),
            ),
        ),
        DisassemblySpec(
            targetItemId = ItemId.HAZMAT_SUIT,
            requiredQualities = listOf(DisassemblyToolQuality.CUTTING),
            skill = SkillId.TAILORING,
            proficiencies = listOf(ProficiencyId.SEWING),
            baseSeconds = 3.6f,
            skillXp = 24,
            profXp = 18,
            yields = listOf(
                DisassemblyYield(ItemId.RUBBER, 3, 5, 1.0f),
            ),
        ),
    )

    private val BY_TARGET_ID: Map<Int, DisassemblySpec> = SPECS.associateBy { it.targetItemId }

    fun specFor(itemId: Int): DisassemblySpec? = BY_TARGET_ID[itemId]

    fun canDisassemble(itemId: Int): Boolean = itemId in BY_TARGET_ID

    fun hasToolQuality(
        quality: DisassemblyToolQuality,
        slots: Array<InventorySlot>,
        playerX: Float = 0f,
        playerY: Float = 0f,
        playerZ: Float = 0f,
        groundDrops: List<PooledGroundDrop> = emptyList(),
        hasMultitoolBionic: Boolean = false,
    ): Boolean {
        if (quality == DisassemblyToolQuality.NONE) return true
        if (hasMultitoolBionic) return true
        val accepted = quality.acceptedItemIds
        val packLimit = minOf(36, slots.size)
        for (i in 0 until packLimit) {
            val s = slots[i]
            if (!s.isEmpty && s.itemId in accepted) return true
        }
        val radiusSq = NEARBY_TOOL_RADIUS * NEARBY_TOOL_RADIUS
        for (d in groundDrops) {
            if (d.count <= 0 || d.itemId !in accepted) continue
            val dx = d.x - playerX
            val dy = d.y - (playerY + 0.5f)
            val dz = d.z - playerZ
            if (dx * dx + dy * dy + dz * dz <= radiusSq) return true
        }
        return false
    }

    /** Evaluates whether [slots]`[`[slotIndex]`]` can be disassembled right now, enforcing tool gating. */
    fun checkDisassembly(
        slots: Array<InventorySlot>,
        slotIndex: Int,
        skills: PlayerSkills,
        cddaSpeed: Int,
        playerX: Float = 0f,
        playerY: Float = 0f,
        playerZ: Float = 0f,
        groundDrops: List<PooledGroundDrop> = emptyList(),
        hasMultitoolBionic: Boolean = false,
    ): DisassemblyCheck {
        if (slotIndex !in 0 until 36) return DisassemblyCheck.Blocked("Move item into pack first")
        val slot = slots[slotIndex]
        if (slot.isEmpty) return DisassemblyCheck.Blocked("Empty slot")
        val spec = specFor(slot.itemId)
            ?: return DisassemblyCheck.Blocked("${ItemRegistry.nameOf(slot.itemId)} cannot be disassembled")

        for (q in spec.requiredQualities) {
            if (!hasToolQuality(q, slots, playerX, playerY, playerZ, groundDrops, hasMultitoolBionic)) {
                return DisassemblyCheck.Blocked(
                    reason = "Requires ${q.label} to disassemble ${ItemRegistry.nameOf(slot.itemId)}",
                    missingQuality = q,
                )
            }
        }

        val skillLv = skills.getLevel(spec.skill)
        val profBonus = spec.proficiencies.maxOfOrNull { skills.getProficiencyProgress(it).progress } ?: 0f
        val multitoolMult = if (hasMultitoolBionic) 0.80f else 1.0f
        val hasPrimaryScrewdriver = InventoryOps.countOf(slots, ItemId.SCREWDRIVER) > 0
        val screwMult = if (DisassemblyToolQuality.SCREWING in spec.requiredQualities && !hasPrimaryScrewdriver && !hasMultitoolBionic) {
            1.28f // improvised knife/lockpick takes longer than a dedicated screwdriver
        } else 1.0f
        val rawSec = (spec.baseSeconds * (1f - skillLv * 0.055f - profBonus * 0.14f) * multitoolMult * screwMult)
            .coerceIn(0.85f, 6.0f)
        val duration = CddaMovementAndTime.scaleDurationForSpeed(rawSec, cddaSpeed).coerceIn(0.75f, 6.5f)
        val successChance = (0.76f + skillLv * 0.045f + profBonus * 0.14f + (if (hasMultitoolBionic) 0.06f else 0f))
            .coerceIn(0.70f, 0.99f)
        return DisassemblyCheck.Ready(
            spec = spec,
            durationSeconds = duration,
            successChance = successChance,
            usedMultitool = hasMultitoolBionic,
            label = "Disassembling ${ItemRegistry.nameOf(slot.itemId)}",
        )
    }

    /** Rolls component outputs recovered on completion; scales with skill & disassembly proficiency. */
    fun rollYields(
        spec: DisassemblySpec,
        skills: PlayerSkills,
        rng: Random,
        succeeded: Boolean = true,
    ): List<RecipeIngredient> {
        val skillLv = skills.getLevel(spec.skill)
        val profBonus = spec.proficiencies.maxOfOrNull { skills.getProficiencyProgress(it).progress } ?: 0f
        val recoveryBonus = (skillLv * 0.04f + profBonus * 0.15f).coerceIn(0f, 0.35f)
        val out = ArrayList<RecipeIngredient>(spec.yields.size)
        for ((idx, y) in spec.yields.withIndex()) {
            val effectiveChance = if (succeeded) {
                (y.bonusChance + if (y.bonusChance < 1.0f) recoveryBonus else 0f).coerceIn(0f, 1.0f)
            } else {
                if (idx == 0) 0.85f else (y.bonusChance * 0.45f)
            }
            if (rng.nextFloat() <= effectiveChance) {
                val qty = if (!succeeded) {
                    y.minCount.coerceAtLeast(1)
                } else if (y.maxCount > y.minCount) {
                    y.minCount + rng.nextInt(y.maxCount - y.minCount + 1)
                } else {
                    y.minCount
                }
                if (qty > 0) out += RecipeIngredient(y.itemId, qty)
            }
        }
        if (out.isEmpty() && spec.yields.isNotEmpty()) {
            val first = spec.yields.first()
            out += RecipeIngredient(first.itemId, 1)
        }
        return out
    }
}

/**
 * Repair & wear rules for non-garment hand tools and melee weapons in Cataclysm mode.
 * Garments use [CddaClothingAndArmor], firearms use cleaning kits in [CddaFirearmSystem].
 */
object CddaToolRepairCatalog {
    val REPAIR_SPECS: List<ToolRepairSpec> = listOf(
        ToolRepairSpec(ItemId.CROWBAR, maxDurability = 200, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.REINFORCED_CROWBAR, maxDurability = 400, repairMaterialId = ItemId.STEEL_HARDWARE, usesMetalTool = true),
        ToolRepairSpec(ItemId.SCRAP_AXE, maxDurability = 132, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.SCRAP_SHOVEL, maxDurability = 132, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.WRENCH, maxDurability = 250, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.SCREWDRIVER, maxDurability = 120, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.COMBAT_KNIFE, maxDurability = 250, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.SPEAR, maxDurability = 250, repairMaterialId = ItemId.SCRAP_METAL, usesMetalTool = true),
        ToolRepairSpec(ItemId.PIKE, maxDurability = 420, repairMaterialId = ItemId.STEEL_HARDWARE, usesMetalTool = true),
        ToolRepairSpec(ItemId.STONE_KNIFE, maxDurability = CddaPrimitiveTools.STONE_KNIFE_MAX_DURABILITY, repairMaterialId = ItemId.CORDAGE, usesMetalTool = false),
        ToolRepairSpec(ItemId.PRIMITIVE_PRYBAR, maxDurability = CddaPrimitiveTools.PRIMITIVE_PRYBAR_MAX_DURABILITY, repairMaterialId = ItemId.DUCT_TAPE, usesMetalTool = false),
        ToolRepairSpec(ItemId.STONE_HAMMER, maxDurability = CddaPrimitiveTools.STONE_HAMMER_MAX_DURABILITY, repairMaterialId = ItemId.CORDAGE, usesMetalTool = false),
    )

    private val BY_ID: Map<Int, ToolRepairSpec> = REPAIR_SPECS.associateBy { it.itemId }

    fun specFor(itemId: Int): ToolRepairSpec? = BY_ID[itemId]

    fun isRepairableToolOrWeapon(itemId: Int): Boolean = itemId in BY_ID

    /** Current & max durability normalized for UI (`durability == 0` means full/unworn). */
    fun conditionPair(slot: InventorySlot): Pair<Int, Int>? {
        val spec = specFor(slot.itemId) ?: return null
        val cur = if (slot.durability <= 0) spec.maxDurability else slot.durability.coerceIn(1, spec.maxDurability)
        return cur to spec.maxDurability
    }

    /** Applies 1 use of combat/mining wear to a non-garment tool/melee weapon slot. */
    fun applyWear(slot: InventorySlot, rng: Random): ToolWearOutcome {
        if (slot.isEmpty) return ToolWearOutcome(0, destroyed = false, snappedByChance = false)
        if (CddaPrimitiveTools.isPrimitiveTool(slot.itemId)) {
            val res = CddaPrimitiveTools.rollDestruction(slot.itemId, slot.durability, rng)
            return ToolWearOutcome(res.nextDurability, res.destroyed, res.snappedByChance)
        }
        val spec = specFor(slot.itemId) ?: return ToolWearOutcome(slot.durability, destroyed = false, snappedByChance = false)
        val cur = if (slot.durability <= 0) spec.maxDurability else slot.durability.coerceIn(1, spec.maxDurability)
        val next = (cur - 1).coerceAtLeast(0)
        return ToolWearOutcome(nextDurability = next, destroyed = next <= 0, snappedByChance = false)
    }

    fun checkRepair(
        slots: Array<InventorySlot>,
        slotIndex: Int,
        mechanicsLevel: Int,
        fabricationLevel: Int,
        cddaSpeed: Int,
    ): ToolRepairCheck {
        if (slotIndex !in 0 until 36) return ToolRepairCheck.Blocked("Move tool into pack first")
        val slot = slots[slotIndex]
        if (slot.isEmpty) return ToolRepairCheck.Blocked("Empty slot")
        val spec = specFor(slot.itemId)
            ?: return ToolRepairCheck.Blocked("${ItemRegistry.nameOf(slot.itemId)} cannot be repaired as a tool")
        val cur = if (slot.durability <= 0) spec.maxDurability else slot.durability.coerceIn(1, spec.maxDurability)
        if (cur >= spec.maxDurability) {
            return ToolRepairCheck.Blocked("${ItemRegistry.nameOf(slot.itemId)} is already in full condition")
        }

        val hasKit = InventoryOps.countOf(slots, ItemId.REPAIR_KIT) > 0
        val hasWrench = InventoryOps.countOf(slots, ItemId.WRENCH) > 0
        val torchSlot = slots.indexOfFirst { it.itemId == ItemId.WELDING_TORCH && it.durability >= 10 }
        if (spec.usesMetalTool) {
            if (!hasKit && !hasWrench && torchSlot < 0) {
                return ToolRepairCheck.Blocked("Need a Repair Kit, Wrench, or charged Welding Torch")
            }
        } else {
            val hasPatchTape = InventoryOps.countOf(slots, ItemId.DUCT_TAPE) > 0 ||
                InventoryOps.countOf(slots, ItemId.CORDAGE) > 0
            if (!hasKit && !hasPatchTape) {
                return ToolRepairCheck.Blocked("Need Cordage, Duct Tape, or a Repair Kit")
            }
        }

        val matId = if (spec.usesMetalTool) spec.repairMaterialId else {
            if (InventoryOps.countOf(slots, spec.repairMaterialId) > 0) spec.repairMaterialId
            else if (InventoryOps.countOf(slots, ItemId.CORDAGE) > 0) ItemId.CORDAGE
            else ItemId.DUCT_TAPE
        }
        val matCount = InventoryOps.countOf(slots, matId)
        if (matCount < 1 && !(spec.usesMetalTool && torchSlot >= 0 && hasKit)) {
            return ToolRepairCheck.Blocked("Need 1× ${ItemRegistry.nameOf(matId)} to repair")
        }

        val skillSum = (mechanicsLevel + fabricationLevel).coerceAtLeast(0)
        val rawGain = (spec.maxDurability * (0.34f + skillSum * 0.035f)).roundToInt().coerceAtLeast(4)
        val gain = minOf(rawGain, spec.maxDurability - cur)
        val baseSec = if (spec.usesMetalTool) 2.6f else 1.8f
        val duration = CddaMovementAndTime.scaleDurationForSpeed(
            (baseSec * (1f - skillSum * 0.03f)).coerceIn(0.95f, 3.2f),
            cddaSpeed,
        )
        return ToolRepairCheck.Ready(
            spec = spec,
            currentDurability = cur,
            maxDurability = spec.maxDurability,
            expectedGain = gain,
            materialCost = if (matCount >= 1) 1 else 0,
            durationSeconds = duration,
            usesWeldingTorchSlot = if (spec.usesMetalTool && torchSlot >= 0) torchSlot else -1,
            actionLabel = "Repairing ${ItemRegistry.nameOf(slot.itemId)}",
        )
    }

    /** Executes tool/weapon repair on [slotIndex] and returns XP gained (0 if blocked). */
    fun applyRepair(
        slots: Array<InventorySlot>,
        slotIndex: Int,
        mechanicsLevel: Int,
        fabricationLevel: Int,
        cddaSpeed: Int,
    ): Int {
        val check = checkRepair(slots, slotIndex, mechanicsLevel, fabricationLevel, cddaSpeed)
        if (check !is ToolRepairCheck.Ready) return 0
        if (check.materialCost > 0) {
            val matId = if (check.spec.usesMetalTool) {
                check.spec.repairMaterialId
            } else if (InventoryOps.countOf(slots, check.spec.repairMaterialId) > 0) {
                check.spec.repairMaterialId
            } else if (InventoryOps.countOf(slots, ItemId.CORDAGE) > 0) {
                ItemId.CORDAGE
            } else {
                ItemId.DUCT_TAPE
            }
            if (!InventoryOps.deduct(slots, listOf(RecipeIngredient(matId, check.materialCost)))) {
                return 0
            }
        }
        if (check.usesWeldingTorchSlot in slots.indices) {
            val t = slots[check.usesWeldingTorchSlot]
            if (t.itemId == ItemId.WELDING_TORCH && t.durability >= 10) {
                slots[check.usesWeldingTorchSlot] = t.copy(durability = (t.durability - 10).coerceAtLeast(0))
            }
        }
        val slot = slots[slotIndex]
        val repairedDur = (check.currentDurability + check.expectedGain).coerceAtMost(check.maxDurability)
        slots[slotIndex] = slot.copy(durability = repairedDur)
        return if (check.spec.usesMetalTool) 20 else 12
    }
}
