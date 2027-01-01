package com.example.game.core

/** CDDA-only survival crafting tabs shown exclusively inside Time Freeze CDDA mode. */
enum class CddaCraftTab(val label: String) {
    SALVAGE("Salvage"),
    MEDICAL("Medical"),
    GEAR("Gear"),
    AMMO("Ammo"),
    BUILD("Build"),
}

/** Recipe unlock tier contract for Phase 2 Skill Books & File Folders gating. */
enum class CddaUnlockTier(val label: String) {
    BASIC("Basic"),
    MID("Mid"),
    HIGH("High"),
    ENDGAME("Endgame"),
}

data class CddaCraftRecipe(
    val tab: CddaCraftTab,
    val recipe: CraftRecipe,
    val skillSpec: SkillActionSpec? = null,
    val requiresHeat: Boolean = false,
    val fuelItemId: Int = ItemId.KINDLING,
    val unlockTier: CddaUnlockTier = CddaUnlockTier.BASIC,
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
            "cdda_tourniquet", CddaCraftTab.MEDICAL, ItemId.TOURNIQUET, 1,
            listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.WOOD_PLANK, 1)),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 0,
                requiredProficiencies = listOf(ProficiencyId.FIRST_AID_PREP),
                successSkillXp = 20,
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
        cdda(
            "cdda_smoked_ration", CddaCraftTab.MEDICAL, ItemId.SMOKED_RATION, 1,
            listOf(
                RecipeIngredient(ItemId.COOKED_RATION, 1),
                RecipeIngredient(ItemId.WILD_HERBS, 1),
            ),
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
            "cdda_preserved_meal", CddaCraftTab.MEDICAL, ItemId.PRESERVED_MEAL, 1,
            listOf(
                RecipeIngredient(ItemId.COOKED_RATION, 1),
                RecipeIngredient(ItemId.WILD_BERRIES, 1),
                RecipeIngredient(ItemId.GLASS_SHARD, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FOOD_HANDLING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.FOOD_PRESERVATION, ProficiencyId.FERMENTATION),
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
        // Tier 2 Polearm, Gas Mask, Detachable Magazines & Firearm Maintenance
        cdda(
            "cdda_pike", CddaCraftTab.GEAR, ItemId.PIKE, 1,
            listOf(
                RecipeIngredient(ItemId.SPEAR, 1),
                RecipeIngredient(ItemId.REFINED_ALLOY, 1),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 34,
                failSkillXp = 9,
                successProfXp = 24,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_gas_mask", CddaCraftTab.GEAR, ItemId.GAS_MASK, 1,
            listOf(
                RecipeIngredient(ItemId.RUBBER, 2),
                RecipeIngredient(ItemId.GLASS_SHARD, 2),
                RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1),
                RecipeIngredient(ItemId.CLOTH_RAG, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.HEALTH_CARE,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY),
                successSkillXp = 34,
                failSkillXp = 9,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_gun_cleaning_kit", CddaCraftTab.GEAR, ItemId.GUN_CLEANING_KIT, 1,
            listOf(
                RecipeIngredient(ItemId.CLOTH_RAG, 2),
                RecipeIngredient(ItemId.COPPER_WIRE, 2),
                RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.MECHANICS,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.BASIC_MECHANICS),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_mag_9mm", CddaCraftTab.AMMO, ItemId.MAG_9MM, 1,
            listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 2),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 26,
                failSkillXp = 7,
                successProfXp = 18,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_mag_smg", CddaCraftTab.AMMO, ItemId.MAG_SMG, 1,
            listOf(
                RecipeIngredient(ItemId.SCRAP_METAL, 3),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_mag_rifle", CddaCraftTab.AMMO, ItemId.MAG_RIFLE, 1,
            listOf(
                RecipeIngredient(ItemId.REFINED_ALLOY, 1),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 32,
                failSkillXp = 8,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        // Tier 3A Layered Clothing, Tactical Armor, Hiking Pack & Tailoring Patches
        cdda(
            "cdda_leather_patch", CddaCraftTab.SALVAGE, ItemId.LEATHER_PATCH, 2,
            listOf(
                RecipeIngredient(ItemId.FABRIC_PATCH, 2),
                RecipeIngredient(ItemId.RUBBER, 1),
                RecipeIngredient(ItemId.CORDAGE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.LEATHERWORKING),
                successSkillXp = 22,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_kevlar_plate", CddaCraftTab.SALVAGE, ItemId.KEVLAR_PLATE, 1,
            listOf(
                RecipeIngredient(ItemId.FABRIC_PATCH, 2),
                RecipeIngredient(ItemId.PLASTIC_SCRAP, 2),
                RecipeIngredient(ItemId.REFINED_ALLOY, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.REPAIRING_FABRICS, ProficiencyId.LEATHERWORKING),
                successSkillXp = 34,
                failSkillXp = 8,
                successProfXp = 24,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_thermal_undershirt", CddaCraftTab.GEAR, ItemId.THERMAL_UNDERSHIRT, 1,
            listOf(
                RecipeIngredient(ItemId.CLOTH_RAG, 4),
                RecipeIngredient(ItemId.CORDAGE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 1,
                requiredProficiencies = listOf(ProficiencyId.SEWING),
                successSkillXp = 24,
                failSkillXp = 6,
                successProfXp = 18,
                failProfXp = 6,
            ),
        ),
        cdda(
            "cdda_leather_jacket", CddaCraftTab.GEAR, ItemId.LEATHER_JACKET, 1,
            listOf(
                RecipeIngredient(ItemId.LEATHER_PATCH, 4),
                RecipeIngredient(ItemId.CORDAGE, 3),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 1),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.LEATHERWORKING, ProficiencyId.SEWING),
                successSkillXp = 32,
                failSkillXp = 8,
                successProfXp = 22,
                failProfXp = 8,
            ),
        ),
        cdda(
            "cdda_tactical_gloves", CddaCraftTab.GEAR, ItemId.TACTICAL_GLOVES, 1,
            listOf(
                RecipeIngredient(ItemId.LEATHER_PATCH, 2),
                RecipeIngredient(ItemId.RUBBER, 1),
                RecipeIngredient(ItemId.CORDAGE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 2,
                requiredProficiencies = listOf(ProficiencyId.LEATHERWORKING),
                successSkillXp = 28,
                failSkillXp = 7,
                successProfXp = 20,
                failProfXp = 7,
            ),
        ),
        cdda(
            "cdda_hiking_pack", CddaCraftTab.GEAR, ItemId.HIKING_PACK, 1,
            listOf(
                RecipeIngredient(ItemId.SCAVENGER_BACKPACK, 1),
                RecipeIngredient(ItemId.LEATHER_PATCH, 2),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
                RecipeIngredient(ItemId.CORDAGE, 4),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.SEWING, ProficiencyId.LEATHERWORKING),
                successSkillXp = 36,
                failSkillXp = 9,
                successProfXp = 24,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_kevlar_vest", CddaCraftTab.GEAR, ItemId.KEVLAR_VEST, 1,
            listOf(
                RecipeIngredient(ItemId.PADDED_VEST, 1),
                RecipeIngredient(ItemId.KEVLAR_PLATE, 3),
                RecipeIngredient(ItemId.CORDAGE, 3),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.TAILORING,
                difficulty = 4,
                requiredProficiencies = listOf(ProficiencyId.REPAIRING_FABRICS, ProficiencyId.LEATHERWORKING),
                successSkillXp = 42,
                failSkillXp = 10,
                successProfXp = 28,
                failProfXp = 9,
            ),
        ),
        cdda(
            "cdda_steel_helmet", CddaCraftTab.GEAR, ItemId.STEEL_HELMET, 1,
            listOf(
                RecipeIngredient(ItemId.REFINED_ALLOY, 2),
                RecipeIngredient(ItemId.LEATHER_PATCH, 2),
                RecipeIngredient(ItemId.STEEL_HARDWARE, 2),
            ),
            skillSpec = SkillActionSpec(
                skill = SkillId.FABRICATION,
                difficulty = 3,
                requiredProficiencies = listOf(ProficiencyId.METALWORKING),
                successSkillXp = 38,
                failSkillXp = 9,
                successProfXp = 24,
                failProfXp = 8,
            ),
        ),
        // Tier 3B: Traps & Reinforced Barricade
        cdda("cdda_bear_trap", CddaCraftTab.GEAR, ItemId.ITEM_BEAR_TRAP, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.STEEL_HARDWARE, 2), RecipeIngredient(ItemId.NAILS, 2)), SkillActionSpec(SkillId.DEVICES, 2, listOf(ProficiencyId.METALWORKING), 28, 7, 20, 7)),
        cdda("cdda_nailboard_trap", CddaCraftTab.GEAR, ItemId.ITEM_NAILBOARD_TRAP, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 2), RecipeIngredient(ItemId.NAILS, 6)), SkillActionSpec(SkillId.DEVICES, 1, listOf(ProficiencyId.BASIC_CARPENTRY), 22, 6, 16, 6)),
        cdda("cdda_caltrops", CddaCraftTab.GEAR, ItemId.ITEM_CALTROPS, 2, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.NAILS, 4)), SkillActionSpec(SkillId.DEVICES, 1, listOf(ProficiencyId.METALWORKING), 24, 6, 18, 6)),
        cdda("cdda_tripwire_alarm", CddaCraftTab.GEAR, ItemId.ITEM_TRIPWIRE_ALARM, 1, listOf(RecipeIngredient(ItemId.CORDAGE, 2), RecipeIngredient(ItemId.EMPTY_CAN, 2), RecipeIngredient(ItemId.COPPER_WIRE, 1)), SkillActionSpec(SkillId.DEVICES, 1, listOf(ProficiencyId.TRAP_DISARMING), 24, 6, 18, 6)),
        cdda("cdda_reinforced_barricade", CddaCraftTab.GEAR, ItemId.ITEM_REINFORCED_BARRICADE, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 4), RecipeIngredient(ItemId.STEEL_HARDWARE, 2), RecipeIngredient(ItemId.NAILS, 6)), SkillActionSpec(SkillId.FABRICATION, 2, listOf(ProficiencyId.BASIC_CARPENTRY), 32, 8, 22, 8)),
        // Tier 3B: Base Power Grid & Autodoc Rig
        cdda("cdda_solar_panel", CddaCraftTab.GEAR, ItemId.ITEM_SOLAR_PANEL, 1, listOf(RecipeIngredient(ItemId.GLASS_SHARD, 4), RecipeIngredient(ItemId.CIRCUIT_BOARD, 2), RecipeIngredient(ItemId.COPPER_WIRE, 4), RecipeIngredient(ItemId.REFINED_ALLOY, 2)), SkillActionSpec(SkillId.ELECTRONICS, 3, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 44, 11, 28, 9)),
        cdda("cdda_battery_bank", CddaCraftTab.GEAR, ItemId.ITEM_BATTERY_BANK, 1, listOf(RecipeIngredient(ItemId.BATTERY, 4), RecipeIngredient(ItemId.COPPER_WIRE, 3), RecipeIngredient(ItemId.SCRAP_METAL, 3)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 36, 9, 24, 8)),
        cdda("cdda_fuel_generator", CddaCraftTab.GEAR, ItemId.ITEM_FUEL_GENERATOR, 1, listOf(RecipeIngredient(ItemId.ENGINE_PART, 2), RecipeIngredient(ItemId.COPPER_WIRE, 3), RecipeIngredient(ItemId.REFINED_ALLOY, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 3)), SkillActionSpec(SkillId.MECHANICS, 3, listOf(ProficiencyId.METALWORKING), 44, 11, 28, 9)),
        cdda("cdda_powered_worklight", CddaCraftTab.GEAR, ItemId.ITEM_POWERED_WORKLIGHT, 1, listOf(RecipeIngredient(ItemId.GLASS_SHARD, 2), RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.BATTERY, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 2)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 34, 8, 22, 8)),
        cdda("cdda_powered_minifridge", CddaCraftTab.GEAR, ItemId.ITEM_POWERED_MINIFRIDGE, 1, listOf(RecipeIngredient(ItemId.REFINED_ALLOY, 2), RecipeIngredient(ItemId.CIRCUIT_BOARD, 1), RecipeIngredient(ItemId.COPPER_WIRE, 3), RecipeIngredient(ItemId.PLASTIC_SCRAP, 3)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 38, 9, 24, 8)),
        cdda("cdda_charging_station", CddaCraftTab.GEAR, ItemId.ITEM_CHARGING_STATION, 1, listOf(RecipeIngredient(ItemId.CIRCUIT_BOARD, 2), RecipeIngredient(ItemId.BATTERY, 2), RecipeIngredient(ItemId.COPPER_WIRE, 4), RecipeIngredient(ItemId.SCRAP_METAL, 2)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 38, 9, 24, 8)),
        cdda("cdda_autodoc_rig", CddaCraftTab.MEDICAL, ItemId.ITEM_AUTODOC_RIG, 1, listOf(RecipeIngredient(ItemId.CIRCUIT_BOARD, 3), RecipeIngredient(ItemId.REFINED_ALLOY, 3), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 2), RecipeIngredient(ItemId.COPPER_WIRE, 4)), SkillActionSpec(SkillId.ELECTRONICS, 4, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 56, 14, 34, 11)),
        // Tier 3B: Serums, Purifier & Power Storage CBM
        cdda("cdda_purifier_vial", CddaCraftTab.MEDICAL, ItemId.PURIFIER_VIAL, 1, listOf(RecipeIngredient(ItemId.CHEMICAL_REAGENT, 2), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 1), RecipeIngredient(ItemId.WATER_BOTTLE, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 3, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 42, 10, 26, 9)),
        cdda("cdda_mutagen_vial", CddaCraftTab.MEDICAL, ItemId.MUTAGEN_VIAL, 1, listOf(RecipeIngredient(ItemId.CHEMICAL_REAGENT, 3), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 1), RecipeIngredient(ItemId.EMPTY_CAN, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 3, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 44, 11, 28, 9)),
        cdda("cdda_serum_alpha", CddaCraftTab.MEDICAL, ItemId.SERUM_ALPHA, 1, listOf(RecipeIngredient(ItemId.MUTAGEN_VIAL, 1), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 2), RecipeIngredient(ItemId.ANTIBIOTICS, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 4, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 50, 12, 30, 10)),
        cdda("cdda_serum_beast", CddaCraftTab.MEDICAL, ItemId.SERUM_BEAST, 1, listOf(RecipeIngredient(ItemId.MUTAGEN_VIAL, 1), RecipeIngredient(ItemId.WILD_HERBS, 3), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 3, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 46, 11, 28, 9)),
        cdda("cdda_serum_medical", CddaCraftTab.MEDICAL, ItemId.SERUM_MEDICAL, 1, listOf(RecipeIngredient(ItemId.MUTAGEN_VIAL, 1), RecipeIngredient(ItemId.TRAUMA_KIT, 1), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 1)), SkillActionSpec(SkillId.HEALTH_CARE, 3, listOf(ProficiencyId.FIRST_AID_PREP), 48, 12, 28, 9)),
        cdda("cdda_serum_chitin", CddaCraftTab.MEDICAL, ItemId.SERUM_CHITIN, 1, listOf(RecipeIngredient(ItemId.MUTAGEN_VIAL, 1), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 2), RecipeIngredient(ItemId.LEATHER_PATCH, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 3, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 46, 11, 28, 9)),
        cdda("cdda_cbm_power_storage", CddaCraftTab.GEAR, ItemId.CBM_POWER_STORAGE, 1, listOf(RecipeIngredient(ItemId.BATTERY, 3), RecipeIngredient(ItemId.CIRCUIT_BOARD, 2), RecipeIngredient(ItemId.REFINED_ALLOY, 2)), SkillActionSpec(SkillId.ELECTRONICS, 3, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 48, 12, 30, 10)),
        // Early-Game Fragile Primitive Tools (cordage & duct-tape variants, no bench/book required)
        cdda("cdda_stone_knife", CddaCraftTab.GEAR, ItemId.STONE_KNIFE, 1, listOf(RecipeIngredient(ItemId.KINDLING, 1), RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2), RecipeIngredient(ItemId.CORDAGE, 1)), SkillActionSpec(SkillId.SURVIVAL, 0, listOf(ProficiencyId.CARVING), 16, 5, 14, 5)),
        cdda("cdda_stone_knife_tape", CddaCraftTab.GEAR, ItemId.STONE_KNIFE, 1, listOf(RecipeIngredient(ItemId.KINDLING, 1), RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.SURVIVAL, 0, listOf(ProficiencyId.CARVING), 16, 5, 14, 5)),
        cdda("cdda_primitive_prybar", CddaCraftTab.GEAR, ItemId.PRIMITIVE_PRYBAR, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2), RecipeIngredient(ItemId.CORDAGE, 2)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.BASIC_CARPENTRY), 18, 5, 16, 5)),
        cdda("cdda_primitive_prybar_tape", CddaCraftTab.GEAR, ItemId.PRIMITIVE_PRYBAR, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.BASIC_CARPENTRY), 18, 5, 16, 5)),
        cdda("cdda_stone_hammer", CddaCraftTab.GEAR, ItemId.STONE_HAMMER, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2), RecipeIngredient(ItemId.CORDAGE, 2)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.BASIC_CARPENTRY), 18, 5, 16, 5)),
        cdda("cdda_stone_hammer_tape", CddaCraftTab.GEAR, ItemId.STONE_HAMMER, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(BlockId.RUBBLE.toInt() and 0xFF, 2), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.BASIC_CARPENTRY), 18, 5, 16, 5)),
        // v4 Renewable Water & Preservation
        cdda("cdda_water_jerrycan", CddaCraftTab.GEAR, ItemId.WATER_JERRYCAN, 1, listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 4), RecipeIngredient(ItemId.DUCT_TAPE, 1), RecipeIngredient(ItemId.EMPTY_CAN, 2)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.BASIC_CARPENTRY), 24, 6, 18, 6)),
        cdda("cdda_rain_funnel", CddaCraftTab.GEAR, ItemId.ITEM_RAIN_FUNNEL, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3), RecipeIngredient(ItemId.PLASTIC_SCRAP, 3), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 28, 7, 20, 6)),
        cdda("cdda_smoking_rack", CddaCraftTab.MEDICAL, ItemId.ITEM_SMOKING_RACK, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 4), RecipeIngredient(ItemId.CORDAGE, 2), RecipeIngredient(ItemId.SCRAP_METAL, 1)), SkillActionSpec(SkillId.SURVIVAL, 1, listOf(ProficiencyId.BASIC_CARPENTRY), 26, 7, 20, 6)),
        // v5 Disassembly, Butchery & Unified Liquids
        cdda("cdda_screwdriver", CddaCraftTab.GEAR, ItemId.SCREWDRIVER, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.STEEL_HARDWARE, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 22, 6, 18, 6)),
        cdda("cdda_cooking_pot", CddaCraftTab.GEAR, ItemId.COOKING_POT, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3), RecipeIngredient(ItemId.STEEL_HARDWARE, 2)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 26, 7, 20, 6)),
        cdda("cdda_metal_canteen", CddaCraftTab.GEAR, ItemId.METAL_CANTEEN, 1, listOf(RecipeIngredient(ItemId.EMPTY_CAN, 2), RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.CORDAGE, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 24, 6, 18, 6)),
        cdda("cdda_butcher_rack", CddaCraftTab.BUILD, ItemId.ITEM_BUTCHER_RACK, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 4), RecipeIngredient(ItemId.STEEL_HARDWARE, 2), RecipeIngredient(ItemId.CORDAGE, 2)), SkillActionSpec(SkillId.SURVIVAL, 1, listOf(ProficiencyId.BASIC_CARPENTRY), 28, 7, 20, 6)),
        cdda("cdda_cure_hide", CddaCraftTab.SALVAGE, ItemId.LEATHER_PATCH, 2, listOf(RecipeIngredient(ItemId.RAW_HIDE, 1), RecipeIngredient(ItemId.WILD_HERBS, 1), RecipeIngredient(ItemId.WOOD_PLANK, 1)), SkillActionSpec(SkillId.TAILORING, 1, listOf(ProficiencyId.LEATHERWORKING), 26, 7, 22, 7)),
        cdda("cdda_sinew_cordage", CddaCraftTab.SALVAGE, ItemId.CORDAGE, 2, listOf(RecipeIngredient(ItemId.SINEW, 2)), SkillActionSpec(SkillId.SURVIVAL, 0, listOf(ProficiencyId.CARVING), 18, 5, 16, 5)),
        cdda("cdda_render_lamp_oil", CddaCraftTab.SALVAGE, ItemId.LAMP_OIL, 1, listOf(RecipeIngredient(ItemId.FAT_TALLOW, 2), RecipeIngredient(ItemId.EMPTY_BOTTLE, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 1, listOf(ProficiencyId.FOOD_PREP), 26, 7, 20, 6), requiresHeat = true),
        cdda("cdda_bone_knife", CddaCraftTab.GEAR, ItemId.STONE_KNIFE, 1, listOf(RecipeIngredient(ItemId.ANIMAL_BONE, 2), RecipeIngredient(ItemId.SINEW, 1)), SkillActionSpec(SkillId.SURVIVAL, 0, listOf(ProficiencyId.CARVING), 20, 5, 18, 5)),
        cdda("cdda_bone_lockpick", CddaCraftTab.SALVAGE, ItemId.IMPROVISED_LOCKPICK, 2, listOf(RecipeIngredient(ItemId.ANIMAL_BONE, 1)), SkillActionSpec(SkillId.DEVICES, 0, listOf(ProficiencyId.CARVING, ProficiencyId.LOCKPICKING), 18, 5, 16, 5)),
        // Craftable Firearm Mods (skill + material gated; attach/remove require Wrench or Screwdriver)
        cdda("cdda_mod_suppressor", CddaCraftTab.AMMO, ItemId.MOD_SUPPRESSOR, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.STEEL_HARDWARE, 2), RecipeIngredient(ItemId.RUBBER, 1)), SkillActionSpec(SkillId.MECHANICS, 3, listOf(ProficiencyId.METALWORKING), 38, 10, 26, 8)),
        cdda("cdda_mod_compensator", CddaCraftTab.AMMO, ItemId.MOD_COMPENSATOR, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3), RecipeIngredient(ItemId.STEEL_HARDWARE, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 30, 8, 22, 7)),
        cdda("cdda_mod_reflex_sight", CddaCraftTab.GEAR, ItemId.MOD_REFLEX_SIGHT, 1, listOf(RecipeIngredient(ItemId.GLASS_SHARD, 2), RecipeIngredient(ItemId.CIRCUIT_BOARD, 1), RecipeIngredient(ItemId.COPPER_WIRE, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.ELECTRONICS, 3, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 38, 10, 26, 8)),
        cdda("cdda_mod_extended_mag", CddaCraftTab.AMMO, ItemId.MOD_EXTENDED_MAG, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3), RecipeIngredient(ItemId.STEEL_HARDWARE, 2), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.FABRICATION, 2, listOf(ProficiencyId.METALWORKING), 30, 8, 22, 7)),
        cdda("cdda_mod_foregrip", CddaCraftTab.GEAR, ItemId.MOD_FOREGRIP, 1, listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 2), RecipeIngredient(ItemId.RUBBER, 1), RecipeIngredient(ItemId.STEEL_HARDWARE, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 22, 6, 16, 5)),
        cdda("cdda_mod_weapon_light", CddaCraftTab.GEAR, ItemId.MOD_WEAPON_LIGHT, 1, listOf(RecipeIngredient(ItemId.FLASHLIGHT, 1), RecipeIngredient(ItemId.STEEL_HARDWARE, 1), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.WIRING), 28, 8, 20, 6)),
        // Smart Invisible-Link Power-Grid Controls
        cdda("cdda_master_switch", CddaCraftTab.BUILD, ItemId.ITEM_MASTER_SWITCH, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 1)), SkillActionSpec(SkillId.ELECTRONICS, 1, listOf(ProficiencyId.WIRING), 24, 6, 18, 5)),
        cdda("cdda_darkness_sensor", CddaCraftTab.BUILD, ItemId.ITEM_DARKNESS_SENSOR, 1, listOf(RecipeIngredient(ItemId.CIRCUIT_BOARD, 1), RecipeIngredient(ItemId.GLASS_SHARD, 1), RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 30, 8, 22, 7)),
        cdda("cdda_motion_sensor", CddaCraftTab.BUILD, ItemId.ITEM_MOTION_SENSOR, 1, listOf(RecipeIngredient(ItemId.CIRCUIT_BOARD, 1), RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 2)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.ELECTRONICS_ASSEMBLY), 32, 8, 22, 7)),
        cdda("cdda_timer_relay", CddaCraftTab.BUILD, ItemId.ITEM_TIMER_RELAY, 1, listOf(RecipeIngredient(ItemId.CIRCUIT_BOARD, 1), RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.STEEL_HARDWARE, 1)), SkillActionSpec(SkillId.ELECTRONICS, 2, listOf(ProficiencyId.WIRING), 30, 8, 22, 7)),
        // Fuel Logistics & Brass Retrieval / Reloading
        cdda("cdda_siphon_pump", CddaCraftTab.GEAR, ItemId.SIPHON_PUMP, 1, listOf(RecipeIngredient(ItemId.RUBBER, 2), RecipeIngredient(ItemId.PLASTIC_SCRAP, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 22, 6, 16, 5)),
        cdda("cdda_fuel_barrel", CddaCraftTab.BUILD, ItemId.ITEM_FUEL_BARREL, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 6), RecipeIngredient(ItemId.STEEL_HARDWARE, 3), RecipeIngredient(ItemId.RUBBER, 1)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 34, 9, 24, 7)),
        cdda("cdda_mod_brass_catcher", CddaCraftTab.AMMO, ItemId.MOD_BRASS_CATCHER, 1, listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 2), RecipeIngredient(ItemId.COPPER_WIRE, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING, ProficiencyId.SEWING), 24, 6, 18, 5)),
        cdda("cdda_reload_9mm_brass", CddaCraftTab.AMMO, ItemId.AMMO_9MM, 16, listOf(RecipeIngredient(ItemId.BRASS_CASING, 8), RecipeIngredient(ItemId.CASING_POWDER, 1)), SkillActionSpec(SkillId.MECHANICS, 1, listOf(ProficiencyId.METALWORKING), 18, 5, 16, 5)),
        cdda("cdda_reload_rifle_brass", CddaCraftTab.AMMO, ItemId.RIFLE_ROUNDS, 12, listOf(RecipeIngredient(ItemId.BRASS_CASING, 8), RecipeIngredient(ItemId.CASING_POWDER, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 22, 6, 18, 6)),
        cdda("cdda_cooked_heart", CddaCraftTab.MEDICAL, ItemId.COOKED_RATION, 1, listOf(RecipeIngredient(ItemId.ANIMAL_HEART, 1)), SkillActionSpec(SkillId.FOOD_HANDLING, 0, listOf(ProficiencyId.FOOD_PREP), 14, 4, 12, 4), requiresHeat = true),
        cdda("cdda_cooked_liver", CddaCraftTab.MEDICAL, ItemId.COOKED_RATION, 1, listOf(RecipeIngredient(ItemId.ANIMAL_LIVER, 1)), SkillActionSpec(SkillId.FOOD_HANDLING, 0, listOf(ProficiencyId.FOOD_PREP), 14, 4, 12, 4), requiresHeat = true),
        cdda("cdda_cooked_kidney", CddaCraftTab.MEDICAL, ItemId.COOKED_RATION, 1, listOf(RecipeIngredient(ItemId.ANIMAL_KIDNEY, 1)), SkillActionSpec(SkillId.FOOD_HANDLING, 0, listOf(ProficiencyId.FOOD_PREP), 12, 3, 10, 4), requiresHeat = true),
        // Sensory Protection, AP/HP Ammo Reloading, Shotgun Hull Reloading & Ailment Meds
        cdda("cdda_earplugs", CddaCraftTab.GEAR, ItemId.EARPLUGS, 1, listOf(RecipeIngredient(ItemId.CLOTH_RAG, 1), RecipeIngredient(ItemId.RUBBER, 1)), SkillActionSpec(SkillId.TAILORING, 0, listOf(ProficiencyId.SEWING), 14, 4, 12, 4)),
        cdda("cdda_reload_9mm_ap", CddaCraftTab.AMMO, ItemId.AMMO_9MM_AP, 12, listOf(RecipeIngredient(ItemId.BRASS_CASING, 6), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 24, 6, 18, 6)),
        cdda("cdda_reload_9mm_hp", CddaCraftTab.AMMO, ItemId.AMMO_9MM_HP, 12, listOf(RecipeIngredient(ItemId.BRASS_CASING, 6), RecipeIngredient(ItemId.CASING_POWDER, 1), RecipeIngredient(ItemId.SCRAP_METAL, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 22, 6, 18, 6)),
        cdda("cdda_reload_rifle_ap", CddaCraftTab.AMMO, ItemId.RIFLE_ROUNDS_AP, 10, listOf(RecipeIngredient(ItemId.BRASS_CASING, 6), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 3)), SkillActionSpec(SkillId.MECHANICS, 3, listOf(ProficiencyId.METALWORKING), 28, 7, 22, 7)),
        cdda("cdda_reload_rifle_hp", CddaCraftTab.AMMO, ItemId.RIFLE_ROUNDS_HP, 10, listOf(RecipeIngredient(ItemId.BRASS_CASING, 6), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.SCRAP_METAL, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 26, 7, 20, 6)),
        cdda("cdda_reload_shotgun_shells", CddaCraftTab.AMMO, ItemId.SHOTGUN_SHELLS, 6, listOf(RecipeIngredient(ItemId.SHOTGUN_HULL, 4), RecipeIngredient(ItemId.CASING_POWDER, 1), RecipeIngredient(ItemId.SCRAP_METAL, 1)), SkillActionSpec(SkillId.MECHANICS, 1, listOf(ProficiencyId.METALWORKING), 20, 5, 16, 5)),
        cdda("cdda_reload_shotgun_slugs_ap", CddaCraftTab.AMMO, ItemId.SHOTGUN_SLUGS_AP, 6, listOf(RecipeIngredient(ItemId.SHOTGUN_HULL, 4), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING), 24, 6, 18, 6)),
        cdda("cdda_charcoal_tabs", CddaCraftTab.MEDICAL, ItemId.CHARCOAL_TABS, 2, listOf(RecipeIngredient(ItemId.COAL, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 1, listOf(ProficiencyId.FIRST_AID_PREP), 18, 5, 14, 5)),
        cdda("cdda_antiparasitic_meds", CddaCraftTab.MEDICAL, ItemId.ANTIPARASITIC_MEDS, 1, listOf(RecipeIngredient(ItemId.WILD_HERBS, 2), RecipeIngredient(ItemId.ANTISEPTIC_VIAL, 1), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 2, listOf(ProficiencyId.PHARMACEUTICALS, ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 28, 7, 22, 7)),
        // Room-Clearing & Breaching Gear: Quick-Draw Rigs, Throwables, C4 & Silent Archery
        cdda("cdda_pistol_holster", CddaCraftTab.GEAR, ItemId.PISTOL_HOLSTER, 1, listOf(RecipeIngredient(ItemId.LEATHER_PATCH, 2), RecipeIngredient(ItemId.CORDAGE, 1), RecipeIngredient(ItemId.STEEL_HARDWARE, 1)), SkillActionSpec(SkillId.TAILORING, 1, listOf(ProficiencyId.LEATHERWORKING), 22, 6, 18, 6)),
        cdda("cdda_utility_sheath", CddaCraftTab.GEAR, ItemId.UTILITY_SHEATH, 1, listOf(RecipeIngredient(ItemId.LEATHER_PATCH, 1), RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.CORDAGE, 1)), SkillActionSpec(SkillId.TAILORING, 0, listOf(ProficiencyId.SEWING), 18, 5, 14, 5)),
        cdda("cdda_molotov_cocktail", CddaCraftTab.AMMO, ItemId.MOLOTOV_COCKTAIL, 1, listOf(RecipeIngredient(ItemId.EMPTY_BOTTLE, 1), RecipeIngredient(ItemId.CLOTH_RAG, 1), RecipeIngredient(ItemId.FUEL_CAN, 1)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.FOOD_PREP), 16, 4, 14, 4)),
        cdda("cdda_molotov_oil", CddaCraftTab.AMMO, ItemId.MOLOTOV_COCKTAIL, 1, listOf(RecipeIngredient(ItemId.EMPTY_BOTTLE, 1), RecipeIngredient(ItemId.CLOTH_RAG, 1), RecipeIngredient(ItemId.LAMP_OIL, 1)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.FOOD_PREP), 16, 4, 14, 4)),
        cdda("cdda_smoke_grenade", CddaCraftTab.AMMO, ItemId.SMOKE_GRENADE, 1, listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1), RecipeIngredient(ItemId.CLOTH_RAG, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 1, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 24, 6, 18, 6)),
        cdda("cdda_windup_noisemaker", CddaCraftTab.GEAR, ItemId.WINDUP_NOISEMAKER, 1, listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1), RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.COPPER_WIRE, 1), RecipeIngredient(ItemId.BATTERY, 1)), SkillActionSpec(SkillId.DEVICES, 1, listOf(ProficiencyId.WIRING), 22, 6, 16, 5)),
        cdda("cdda_c4_breaching_charge", CddaCraftTab.AMMO, ItemId.C4_BREACHING_CHARGE, 1, listOf(RecipeIngredient(ItemId.CASING_POWDER, 4), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 2), RecipeIngredient(ItemId.CIRCUIT_BOARD, 1), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 3, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY, ProficiencyId.ELECTRONICS_ASSEMBLY), 42, 11, 28, 9)),
        cdda("cdda_survival_longbow", CddaCraftTab.GEAR, ItemId.SURVIVAL_LONGBOW, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 3), RecipeIngredient(ItemId.CORDAGE, 2), RecipeIngredient(ItemId.SINEW, 1)), SkillActionSpec(SkillId.SURVIVAL, 1, listOf(ProficiencyId.CARVING), 26, 7, 20, 6)),
        cdda("cdda_compound_crossbow", CddaCraftTab.GEAR, ItemId.COMPOUND_CROSSBOW, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 2), RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.STEEL_HARDWARE, 3), RecipeIngredient(ItemId.CORDAGE, 2)), SkillActionSpec(SkillId.MECHANICS, 2, listOf(ProficiencyId.METALWORKING, ProficiencyId.BASIC_CARPENTRY), 38, 10, 26, 8)),
        cdda("cdda_wood_arrow", CddaCraftTab.AMMO, ItemId.WOOD_ARROW, 8, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(ItemId.KINDLING, 2), RecipeIngredient(ItemId.CLOTH_RAG, 1)), SkillActionSpec(SkillId.SURVIVAL, 0, listOf(ProficiencyId.CARVING), 16, 4, 14, 4)),
        cdda("cdda_steel_bolt", CddaCraftTab.AMMO, ItemId.STEEL_BOLT, 8, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.STEEL_HARDWARE, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 20, 5, 16, 5)),
        // Hygiene Washing & Survival Stimulants
        cdda("cdda_washboard", CddaCraftTab.GEAR, ItemId.WASHBOARD, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 2), RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.NAILS, 4)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.BASIC_CARPENTRY), 20, 5, 16, 5)),
        cdda("cdda_soap_bar", CddaCraftTab.MEDICAL, ItemId.SOAP_BAR, 2, listOf(RecipeIngredient(ItemId.FAT_TALLOW, 2), RecipeIngredient(ItemId.WATER_BOTTLE, 1), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 1, listOf(ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 22, 6, 16, 5), requiresHeat = true),
        cdda("cdda_brewed_coffee", CddaCraftTab.MEDICAL, ItemId.BREWED_COFFEE, 2, listOf(RecipeIngredient(ItemId.WATER_BOTTLE, 1), RecipeIngredient(ItemId.WILD_HERBS, 2)), SkillActionSpec(SkillId.FOOD_HANDLING, 0, listOf(ProficiencyId.FOOD_PREP), 14, 4, 12, 4), requiresHeat = true),
        cdda("cdda_combat_stim_injector", CddaCraftTab.MEDICAL, ItemId.COMBAT_STIM_INJECTOR, 1, listOf(RecipeIngredient(ItemId.CHEMICAL_REAGENT, 2), RecipeIngredient(ItemId.PAINKILLERS, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 2, listOf(ProficiencyId.PHARMACEUTICALS, ProficiencyId.PRINCIPLES_OF_CHEMISTRY), 30, 8, 22, 7)),
        // Insulated Shock/Acid Gear, Expanded Archery & Homestead Metalwork
        cdda("cdda_rubber_boots", CddaCraftTab.GEAR, ItemId.RUBBER_BOOTS, 1, listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 4), RecipeIngredient(ItemId.DUCT_TAPE, 2), RecipeIngredient(ItemId.CANVAS_BOOTS, 1)), SkillActionSpec(SkillId.TAILORING, 1, listOf(ProficiencyId.LEATHERWORKING), 26, 7, 18, 6)),
        cdda("cdda_insulated_gloves", CddaCraftTab.GEAR, ItemId.INSULATED_GLOVES, 1, listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 3), RecipeIngredient(ItemId.DUCT_TAPE, 1), RecipeIngredient(ItemId.CLOTH_RAG, 2)), SkillActionSpec(SkillId.TAILORING, 1, listOf(ProficiencyId.SEWING), 22, 6, 16, 5)),
        cdda("cdda_broadhead_arrow", CddaCraftTab.AMMO, ItemId.BROADHEAD_ARROW, 6, listOf(RecipeIngredient(ItemId.WOOD_ARROW, 6), RecipeIngredient(ItemId.BROADHEAD_ARROWHEAD, 6)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.METALWORKING), 18, 5, 14, 4)),
        cdda("cdda_fire_arrow", CddaCraftTab.AMMO, ItemId.FIRE_ARROW, 4, listOf(RecipeIngredient(ItemId.WOOD_ARROW, 4), RecipeIngredient(ItemId.CLOTH_RAG, 2), RecipeIngredient(ItemId.LAMP_OIL, 1)), SkillActionSpec(SkillId.SURVIVAL, 1, listOf(ProficiencyId.CARVING), 16, 4, 14, 4)),
        cdda("cdda_charcoal_kiln", CddaCraftTab.GEAR, ItemId.CHARCOAL_KILN_KIT, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt() and 0xFF, 6), RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.WOOD_PLANK, 2)), SkillActionSpec(SkillId.FABRICATION, 1, listOf(ProficiencyId.BASIC_CARPENTRY), 32, 8, 22, 7)),
        cdda("cdda_makeshift_forge", CddaCraftTab.GEAR, ItemId.MAKESHIFT_FORGE_KIT, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt() and 0xFF, 6), RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.LEATHER_PATCH, 2)), SkillActionSpec(SkillId.FABRICATION, 2, listOf(ProficiencyId.METALWORKING), 38, 10, 26, 8)),
        cdda("cdda_iron_anvil", CddaCraftTab.GEAR, ItemId.IRON_ANVIL_KIT, 1, listOf(RecipeIngredient(ItemId.SCRAP_METAL, 8), RecipeIngredient(ItemId.STEEL_HARDWARE, 4), RecipeIngredient(ItemId.WOOD_PLANK, 2)), SkillActionSpec(SkillId.FABRICATION, 2, listOf(ProficiencyId.METALWORKING), 42, 11, 28, 9)),
        // Tier 2 Nested Containers, Glasses Strap & Illness Meds
        cdda("cdda_cardboard_box", CddaCraftTab.GEAR, ItemId.CARDBOARD_BOX, 1, listOf(RecipeIngredient(ItemId.WOOD_PLANK, 1), RecipeIngredient(ItemId.DUCT_TAPE, 1)), SkillActionSpec(SkillId.FABRICATION, 0, listOf(ProficiencyId.BASIC_CARPENTRY), 12, 3, 10, 3)),
        cdda("cdda_med_pouch", CddaCraftTab.GEAR, ItemId.MED_POUCH, 1, listOf(RecipeIngredient(ItemId.CLOTH_RAG, 3), RecipeIngredient(ItemId.FABRIC_PATCH, 1), RecipeIngredient(ItemId.CORDAGE, 1)), SkillActionSpec(SkillId.TAILORING, 1, listOf(ProficiencyId.SEWING), 20, 5, 16, 5)),
        cdda("cdda_tactical_pouch", CddaCraftTab.GEAR, ItemId.TACTICAL_POUCH, 1, listOf(RecipeIngredient(ItemId.LEATHER_PATCH, 2), RecipeIngredient(ItemId.DUCT_TAPE, 1), RecipeIngredient(ItemId.CORDAGE, 2)), SkillActionSpec(SkillId.TAILORING, 1, listOf(ProficiencyId.LEATHERWORKING), 22, 6, 16, 5)),
        cdda("cdda_glasses_strap", CddaCraftTab.GEAR, ItemId.GLASSES_STRAP, 1, listOf(RecipeIngredient(ItemId.CORDAGE, 1), RecipeIngredient(ItemId.RUBBER, 1)), SkillActionSpec(SkillId.TAILORING, 0, listOf(ProficiencyId.SEWING), 10, 3, 8, 2)),
        cdda("cdda_cold_flu_meds", CddaCraftTab.MEDICAL, ItemId.COLD_FLU_MEDS, 2, listOf(RecipeIngredient(ItemId.WILD_HERBS, 2), RecipeIngredient(ItemId.CHEMICAL_REAGENT, 1)), SkillActionSpec(SkillId.APPLIED_SCIENCE, 1, listOf(ProficiencyId.PHARMACEUTICALS), 20, 5, 16, 5)),
        cdda("cdda_cough_syrup", CddaCraftTab.MEDICAL, ItemId.COUGH_SYRUP, 1, listOf(RecipeIngredient(ItemId.WILD_HERBS, 2), RecipeIngredient(ItemId.BERRY_JAM, 1), RecipeIngredient(ItemId.WATER_BOTTLE, 1)), SkillActionSpec(SkillId.FOOD_HANDLING, 1, listOf(ProficiencyId.FOOD_PREP), 18, 5, 14, 4), requiresHeat = true),
    )

    val allEntries: List<CddaCraftRecipe> get() = entries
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
        unlockTier: CddaUnlockTier = CddaBookCatalog.unlockTierForRecipe(id),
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
        unlockTier = unlockTier,
    )
}
