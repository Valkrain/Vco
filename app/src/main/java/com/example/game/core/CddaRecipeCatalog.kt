package com.example.game.core

/** CDDA-only survival crafting tabs shown exclusively inside Time Freeze CDDA mode. */
enum class CddaCraftTab(val label: String) {
    SALVAGE("Salvage"),
    MEDICAL("Medical"),
    GEAR("Gear"),
    AMMO("Ammo"),
    BUILD("Build"),
}

data class CddaCraftRecipe(
    val tab: CddaCraftTab,
    val recipe: CraftRecipe,
    val skillSpec: SkillActionSpec? = null,
    val requiresHeat: Boolean = false,
    val fuelItemId: Int = ItemId.KINDLING,
) {
    val skill: SkillId? get() = skillSpec?.skill

    /**
     * Returns the ingredients required for this recipe.
     * For [requiresHeat] recipes, crafting away from a lit campfire consumes 1 unit of [fuelItemId];
     * standing near a placed campfire removes the extra fuel requirement.
     */
    fun effectiveIngredients(nearCampfire: Boolean): List<RecipeIngredient> =
        if (!requiresHeat || nearCampfire || recipe.ingredients.any { it.itemId == fuelItemId }) {
            recipe.ingredients
        } else {
            recipe.ingredients + RecipeIngredient(fuelItemId, 1)
        }
}

/**
 * Extensible CDDA survival recipe catalog built on Scrap Metal + base scavenging resources.
 * Completely isolated from fantasy/Skyblock recipes in [CraftingRecipeCatalog].
 */
object CddaRecipeCatalog {
    private val entries: List<CddaCraftRecipe> = listOf(
        // Salvage breakdowns & utility crafting
        cdda(
            "cdda_duct_tape", CddaCraftTab.SALVAGE, ItemId.DUCT_TAPE, 1,
            listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1), RecipeIngredient(ItemId.RUBBER, 1)),
        ),
        cdda(
            "cdda_nails_from_scrap", CddaCraftTab.SALVAGE, ItemId.NAILS, 8,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_scrap_from_can", CddaCraftTab.SALVAGE, ItemId.SCRAP_METAL, 2,
            listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 14,
                failSkillXp = 4,
                successProfXp = 14,
                failProfXp = 5,
            ),
        ),
        cdda(
            "cdda_wire_from_scrap", CddaCraftTab.SALVAGE, ItemId.COPPER_WIRE, 3,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.ELECTRONICS,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.WIRING),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_salvage_circuit", CddaCraftTab.SALVAGE, ItemId.CIRCUIT_BOARD, 1,
            listOf(RecipeIngredient(ItemId.BROKEN_ELECTRONICS, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.ELECTRONICS,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY, ProficiencyId.WIRING),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_salvage_wire", CddaCraftTab.SALVAGE, ItemId.COPPER_WIRE, 3,
            listOf(RecipeIngredient(ItemId.BROKEN_ELECTRONICS, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.ELECTRONICS,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.WIRING),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_battery", CddaCraftTab.SALVAGE, ItemId.BATTERY, 1,
            listOf(RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.ELECTRONICS,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.WIRING, ProficiencyId.ELECTRONICS_ASSEMBLY),
                successSkillXp = 25,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_tinder_bundle", CddaCraftTab.SALVAGE, ItemId.TINDER_BUNDLE, 1,
            listOf(RecipeIngredient(ItemId.KINDLING, 2), RecipeIngredient(ItemId.CLOTH_RAG, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.SURVIVAL,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FORAGING, ProficiencyId.FIRECRAFT),
                successSkillXp = 20,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_powder_batch", CddaCraftTab.SALVAGE, ItemId.CASING_POWDER, 4,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.GLASS_SHARD, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        // Phase 2A: Devices, Mechanics, Applied Science & Survival utility salvage
        cdda(
            "cdda_improvised_lockpick", CddaCraftTab.SALVAGE, ItemId.IMPROVISED_LOCKPICK, 2,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.COPPER_WIRE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.DEVICES,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.LOCKPICKING),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_lockpick_kit", CddaCraftTab.SALVAGE, ItemId.LOCKPICK_KIT, 1,
            listOf(
                RecipeIngredient(ItemId.IMPROVISED_LOCKPICK, 3),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
                RecipeIngredient(ItemId.CLOTH_RAG, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.DEVICES,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.LOCKPICKING, ProficiencyId.SAFECRACKING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_steel_hardware", CddaCraftTab.SALVAGE, ItemId.STEEL_HARDWARE, 4,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.NAILS, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_engine_part", CddaCraftTab.SALVAGE, ItemId.ENGINE_PART, 1,
            listOf(
                RecipeIngredient(ItemId.REFINED_ALLOY, 2),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 4),
                RecipeIngredient(ItemId.RUBBER, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS, ProficiencyId.VEHICLE_REPAIR),
                successSkillXp = 34,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_chemical_reagent", CddaCraftTab.SALVAGE, ItemId.CHEMICAL_REAGENT, 2,
            listOf(RecipeIngredient(ItemId.WILD_HERBS, 2), RecipeIngredient(ItemId.GLASS_SHARD, 1), RecipeIngredient(ItemId.WATER_BOTTLE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_refined_alloy", CddaCraftTab.SALVAGE, ItemId.REFINED_ALLOY, 2,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.METALLURGY),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_camp_flare", CddaCraftTab.SALVAGE, ItemId.CAMP_FLARE, 2,
            listOf(RecipeIngredient(ItemId.TINDER_BUNDLE, 1), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1), RecipeIngredient(ItemId.EMPTY_CAN, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.SURVIVAL,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.FIRECRAFT),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_glowstick", CddaCraftTab.GEAR, ItemId.GLOWSTICK, 2,
            listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 1), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1), RecipeIngredient(ItemId.GLASS_SHARD, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        // Phase 2B: Tailoring base materials
        cdda(
            "cdda_cordage", CddaCraftTab.SALVAGE, ItemId.CORDAGE, 2,
            listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.SEWING),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_fabric_patch", CddaCraftTab.SALVAGE, ItemId.FABRIC_PATCH, 2,
            listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.CORDAGE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.SEWING),
                successSkillXp = 20,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),

        // Medical & Survival supplies
        cdda(
            "cdda_bandage", CddaCraftTab.MEDICAL, ItemId.BANDAGE, 2,
            listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP),
                successSkillXp = 18,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_herbal_poultice", CddaCraftTab.MEDICAL, ItemId.HERBAL_POULTICE, 1,
            listOf(RecipeIngredient(ItemId.WILD_HERBS, 2), RecipeIngredient(ItemId.CLOTH_RAG, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_medkit", CddaCraftTab.MEDICAL, ItemId.MEDKIT, 1,
            listOf(RecipeIngredient(ItemId.BANDAGE, 2), RecipeIngredient(ItemId.DUCT_TAPE, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP, ProficiencyId.WOUND_CARE),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_canned_ration", CddaCraftTab.MEDICAL, ItemId.CANNED_FOOD, 1,
            listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1), RecipeIngredient(ItemId.WILD_HERBS, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.SURVIVAL,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.FIRECRAFT),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_dried_berries", CddaCraftTab.MEDICAL, ItemId.DRIED_BERRIES, 2,
            listOf(RecipeIngredient(ItemId.WILD_BERRIES, 3), RecipeIngredient(ItemId.KINDLING, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.SURVIVAL,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FORAGING, ProficiencyId.FIRECRAFT),
                successSkillXp = 20,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_antiseptic_vial", CddaCraftTab.MEDICAL, ItemId.ANTISEPTIC_VIAL, 2,
            listOf(RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1), RecipeIngredient(ItemId.WATER_BOTTLE, 1), RecipeIngredient(ItemId.GLASS_SHARD, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.PHARMACEUTICALS, ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_trauma_kit", CddaCraftTab.MEDICAL, ItemId.TRAUMA_KIT, 1,
            listOf(RecipeIngredient(ItemId.MEDKIT, 1), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 1), RecipeIngredient(ItemId.HERBAL_POULTICE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP, ProficiencyId.WOUND_CARE),
                successSkillXp = 34,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_makeshift_splint", CddaCraftTab.MEDICAL, ItemId.MAKESHIFT_SPLINT, 1,
            listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.CORDAGE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP),
                successSkillXp = 20,
                failSkillXp = 6,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_splint", CddaCraftTab.MEDICAL, ItemId.SPLINT, 1,
            listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(ItemId.BANDAGE, 1), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP, ProficiencyId.WOUND_CARE),
                successSkillXp = 26,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_painkillers", CddaCraftTab.MEDICAL, ItemId.PAINKILLERS, 2,
            listOf(RecipeIngredient(ItemId.WILD_HERBS, 2), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.PHARMACEUTICALS),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_antibiotics", CddaCraftTab.MEDICAL, ItemId.ANTIBIOTICS, 2,
            listOf(RecipeIngredient(ItemId.CHEMICAL_REAGENT, 2), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 1), RecipeIngredient(ItemId.WILD_HERBS, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.PHARMACEUTICALS, ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 30,
                failSkillXp = 8,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        // Phase 2B: Food Handling cooking & water purification (dual-heat: Kindling OR nearby Campfire)
        cdda(
            "cdda_purify_water", CddaCraftTab.MEDICAL, ItemId.WATER_BOTTLE, 1,
            listOf(RecipeIngredient(ItemId.MURKY_WATER, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FOOD_PREP),
                successSkillXp = 20,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
            requiresHeat = true,
        ),
        cdda(
            "cdda_herbal_tea", CddaCraftTab.MEDICAL, ItemId.HERBAL_TEA, 1,
            listOf(RecipeIngredient(ItemId.WATER_BOTTLE, 1), RecipeIngredient(ItemId.WILD_HERBS, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FOOD_PREP),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 6,
            ),
            requiresHeat = true,
        ),
        cdda(
            "cdda_cooked_ration", CddaCraftTab.MEDICAL, ItemId.COOKED_RATION, 1,
            listOf(RecipeIngredient(ItemId.CANNED_FOOD, 1), RecipeIngredient(ItemId.WILD_HERBS, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.FOOD_PREP),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
            requiresHeat = true,
        ),
        cdda(
            "cdda_berry_jam", CddaCraftTab.MEDICAL, ItemId.BERRY_JAM, 2,
            listOf(RecipeIngredient(ItemId.WILD_BERRIES, 3), RecipeIngredient(ItemId.WATER_BOTTLE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.FOOD_PRESERVATION),
                successSkillXp = 26,
                failSkillXp = 6,
                successProfXp = 20,
                failProfXp = 7,
            ),
            requiresHeat = true,
        ),
        cdda(
            "cdda_pickled_herbs", CddaCraftTab.MEDICAL, ItemId.PICKLED_HERBS, 2,
            listOf(RecipeIngredient(ItemId.WILD_HERBS, 3), RecipeIngredient(ItemId.WATER_BOTTLE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.FERMENTATION, ProficiencyId.FOOD_PRESERVATION),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_canned_stew", CddaCraftTab.MEDICAL, ItemId.CANNED_STEW, 1,
            listOf(
                RecipeIngredient(ItemId.CANNED_FOOD, 1),
                RecipeIngredient(ItemId.WILD_BERRIES, 1),
                RecipeIngredient(ItemId.WILD_HERBS, 1),
                RecipeIngredient(ItemId.EMPTY_CAN, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.FOOD_PREP, ProficiencyId.FOOD_PRESERVATION),
                successSkillXp = 30,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
            requiresHeat = true,
        ),

        // Gear & Tools
        cdda(
            "cdda_crowbar", CddaCraftTab.GEAR, ItemId.CROWBAR, 1,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_scrap_axe", CddaCraftTab.GEAR, ItemId.SCRAP_AXE, 1,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.CARVING, ProficiencyId.METALWORKING),
                successSkillXp = 26,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_scrap_shovel", CddaCraftTab.GEAR, ItemId.SCRAP_SHOVEL, 1,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.CARVING, ProficiencyId.METALWORKING),
                successSkillXp = 26,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_flashlight", CddaCraftTab.GEAR, ItemId.FLASHLIGHT, 1,
            listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 2),
                RecipeIngredient(ItemId.BATTERY, 1),
                RecipeIngredient(ItemId.CIRCUIT_BOARD, 1),
                RecipeIngredient(ItemId.GLASS_SHARD, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.ELECTRONICS,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_frag_grenade", CddaCraftTab.GEAR, ItemId.FRAG_GRENADE, 1,
            listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1), RecipeIngredient(ItemId.CASING_POWDER, 3), RecipeIngredient(ItemId.NAILS, 4)),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_wrench", CddaCraftTab.GEAR, ItemId.WRENCH, 1,
            listOf(RecipeIngredient(ItemId.STEEL_HARDWARE, 3), RecipeIngredient(ItemId.SCRAP_METAL, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_welding_torch", CddaCraftTab.GEAR, ItemId.WELDING_TORCH, 1,
            listOf(
                RecipeIngredient(ItemId.REFINED_ALLOY, 2),
                RecipeIngredient(ItemId.COPPER_WIRE, 2),
                RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.WELDING, ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 34,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_reinforced_crowbar", CddaCraftTab.GEAR, ItemId.REINFORCED_CROWBAR, 1,
            listOf(RecipeIngredient(ItemId.CROWBAR, 1), RecipeIngredient(ItemId.REFINED_ALLOY, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 32,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_signal_radio", CddaCraftTab.GEAR, ItemId.SIGNAL_RADIO, 1,
            listOf(
                RecipeIngredient(ItemId.CIRCUIT_BOARD, 1),
                RecipeIngredient(ItemId.BATTERY, 1),
                RecipeIngredient(ItemId.COPPER_WIRE, 3),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.ELECTRONICS,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.ELECTRONICS_ASSEMBLY, ProficiencyId.WIRING),
                successSkillXp = 34,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        // Phase 2B: Tailoring kits, Scavenger Backpack & 4-piece armor set
        cdda(
            "cdda_sewing_kit", CddaCraftTab.GEAR, ItemId.SEWING_KIT, 1,
            listOf(
                RecipeIngredient(ItemId.CORDAGE, 2),
                RecipeIngredient(ItemId.NAILS, 2),
                RecipeIngredient(ItemId.PLASTIC_SCRAP, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.SEWING, ProficiencyId.REPAIRING_FABRICS),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_repair_kit", CddaCraftTab.GEAR, ItemId.REPAIR_KIT, 1,
            listOf(
                RecipeIngredient(ItemId.SEWING_KIT, 1),
                RecipeIngredient(ItemId.FABRIC_PATCH, 2),
                RecipeIngredient(ItemId.DUCT_TAPE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.REPAIRING_FABRICS, ProficiencyId.SEWING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_scavenger_backpack", CddaCraftTab.GEAR, ItemId.SCAVENGER_BACKPACK, 1,
            listOf(
                RecipeIngredient(ItemId.FABRIC_PATCH, 4),
                RecipeIngredient(ItemId.CORDAGE, 4),
                RecipeIngredient(ItemId.DUCT_TAPE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.SEWING, ProficiencyId.LEATHERWORKING),
                successSkillXp = 32,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_cloth_hood", CddaCraftTab.GEAR, ItemId.CLOTH_HOOD, 1,
            listOf(RecipeIngredient(ItemId.FABRIC_PATCH, 2), RecipeIngredient(ItemId.CORDAGE, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.SEWING),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_padded_vest", CddaCraftTab.GEAR, ItemId.PADDED_VEST, 1,
            listOf(
                RecipeIngredient(ItemId.FABRIC_PATCH, 4),
                RecipeIngredient(ItemId.CORDAGE, 3),
                RecipeIngredient(ItemId.DUCT_TAPE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.SEWING, ProficiencyId.LEATHERWORKING),
                successSkillXp = 30,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_cargo_pants", CddaCraftTab.GEAR, ItemId.CARGO_PANTS, 1,
            listOf(
                RecipeIngredient(ItemId.FABRIC_PATCH, 3),
                RecipeIngredient(ItemId.CORDAGE, 2),
                RecipeIngredient(ItemId.CLOTH_RAG, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.SEWING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_canvas_boots", CddaCraftTab.GEAR, ItemId.CANVAS_BOOTS, 1,
            listOf(
                RecipeIngredient(ItemId.FABRIC_PATCH, 2),
                RecipeIngredient(ItemId.RUBBER, 2),
                RecipeIngredient(ItemId.CORDAGE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.LEATHERWORKING),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),

        // Ammo crafting (Applied Science)
        cdda(
            "cdda_ammo_9mm", CddaCraftTab.AMMO, ItemId.AMMO_9MM, 12,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.CASING_POWDER, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 20,
                failSkillXp = 5,
                successProfXp = 16,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_shotgun_shells", CddaCraftTab.AMMO, ItemId.SHOTGUN_SHELLS, 6,
            listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 1), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.NAILS, 4)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_rifle_rounds", CddaCraftTab.AMMO, ItemId.RIFLE_ROUNDS, 8,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.CASING_POWDER, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY, ProficiencyId.METALLURGY),
                successSkillXp = 26,
                failSkillXp = 6,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),

        // Urban Fortification & Building blocks
        cdda(
            "cdda_barricade", CddaCraftTab.BUILD, BlockId.PLYWOOD_BARRICADE.toInt() and 0xFF, 2,
            listOf(RecipeIngredient(ItemId.WOOD_PLANK, 2), RecipeIngredient(ItemId.NAILS, 4)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 25,
                failSkillXp = 6,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_scrap_panel", CddaCraftTab.BUILD, ItemId.CDDA_SCRAP_PANEL, 2,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_chainlink", CddaCraftTab.BUILD, BlockId.CHAINLINK_FENCE.toInt() and 0xFF, 3,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.COPPER_WIRE, 2)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 26,
                failSkillXp = 6,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_crate", CddaCraftTab.BUILD, BlockId.SUPPLY_CRATE.toInt() and 0xFF, 1,
            listOf(RecipeIngredient(ItemId.WOOD_PLANK, 3), RecipeIngredient(ItemId.NAILS, 4)),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.BASIC_CARPENTRY),
                successSkillXp = 25,
                failSkillXp = 6,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_reinforced_frame", CddaCraftTab.BUILD, ItemId.CDDA_REINFORCED_FRAME, 2,
            listOf(RecipeIngredient(ItemId.REFINED_ALLOY, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 4)),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.WELDING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_snare_trap", CddaCraftTab.BUILD, ItemId.CDDA_SNARE_TRAP, 1,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.DEVICES,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.TRAP_DISARMING),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_campfire", CddaCraftTab.BUILD, ItemId.CDDA_CAMPFIRE, 1,
            listOf(
                RecipeIngredient(ItemId.KINDLING, 3),
                RecipeIngredient(ItemId.TINDER_BUNDLE, 1),
                RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.SURVIVAL,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.FIRECRAFT),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        // Phase 3 Combat weapons & 40mm ordnance recipes
        cdda(
            "cdda_combat_knife", CddaCraftTab.GEAR, ItemId.COMBAT_KNIFE, 1,
            listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 2),
                RecipeIngredient(ItemId.RUBBER, 1),
                RecipeIngredient(ItemId.DUCT_TAPE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 26,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_spear", CddaCraftTab.GEAR, ItemId.SPEAR, 1,
            listOf(
                RecipeIngredient(ItemId.WOOD_PLANK, 2),
                RecipeIngredient(ItemId.SCRAP_METAL, 2),
                RecipeIngredient(ItemId.CORDAGE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.CARVING, ProficiencyId.METALWORKING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_smg", CddaCraftTab.GEAR, ItemId.SMG, 1,
            listOf(
                RecipeIngredient(ItemId.REFINED_ALLOY, 2),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 4),
                RecipeIngredient(ItemId.SCRAP_METAL, 3),
                RecipeIngredient(ItemId.DUCT_TAPE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS, ProficiencyId.RECOIL_CONTROL),
                successSkillXp = 44,
                failSkillXp = 11,
                successProfXp = 28,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_grenade_launcher", CddaCraftTab.GEAR, ItemId.GRENADE_LAUNCHER, 1,
            listOf(
                RecipeIngredient(ItemId.REFINED_ALLOY, 3),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 5),
                RecipeIngredient(ItemId.ENGINE_PART, 1),
                RecipeIngredient(ItemId.RUBBER, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 4,
                requiredProficiencies = listOf(ProficiencyId.WELDING, ProficiencyId.ORDNANCE_HANDLING),
                successSkillXp = 52,
                failSkillXp = 13,
                successProfXp = 32,
                failProfXp = 10,
            ),
        ),
        cdda(
            "cdda_grenade_40mm", CddaCraftTab.AMMO, ItemId.GRENADE_40MM, 2,
            listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 2),
                RecipeIngredient(ItemId.CASING_POWDER, 3),
                RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.APPLIED_SCIENCE,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY, ProficiencyId.ORDNANCE_HANDLING),
                successSkillXp = 38,
                failSkillXp = 9,
                successProfXp = 24,
                failProfXp = 8,
            ),
        ),
    )

    val allRecipes: List<CraftRecipe> get() = entries.map { it.recipe }

    fun findById(id: String): CraftRecipe? = entries.firstOrNull { it.recipe.id == id }?.recipe

    fun findEntryById(id: String): CddaCraftRecipe? = entries.firstOrNull { it.recipe.id == id }

    fun skillForRecipe(id: String): SkillId? = findEntryById(id)?.skill

    fun skillSpecForRecipe(id: String): SkillActionSpec? = findEntryById(id)?.skillSpec

    fun recipesForTab(tab: CddaCraftTab): List<CraftRecipe> =
        entries.filter { it.tab == tab }.map { it.recipe }

    fun recipesForMode(mode: WorldMode, station: CraftStation, tab: CraftTab? = null): List<CraftRecipe> =
        if (mode == WorldMode.TIME_FREEZE_DEBUG) allRecipes
        else CraftingRecipeCatalog.recipesForStation(station, tab)

    private fun cdda(
        id: String,
        tab: CddaCraftTab,
        outputItemId: Int,
        outputCount: Int,
        ingredients: List<RecipeIngredient>,
        skillSpec: SkillActionSpec? = null,
        requiresHeat: Boolean = false,
        fuelItemId: Int = ItemId.KINDLING,
    ) = CddaCraftRecipe(
        tab = tab,
        recipe = CraftRecipe(
            id = id,
            tab = CraftTab.TOOLS,
            outputItemId = outputItemId,
            outputCount = outputCount,
            ingredients = ingredients,
            requiredStation = CraftStation.INVENTORY,
        ),
        skillSpec = skillSpec,
        requiresHeat = requiresHeat,
        fuelItemId = fuelItemId,
    )
}
