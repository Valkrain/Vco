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
) {
    val skill: SkillId? get() = skillSpec?.skill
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
        ),

        // Ammo crafting
        cdda(
            "cdda_ammo_9mm", CddaCraftTab.AMMO, ItemId.AMMO_9MM, 12,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.CASING_POWDER, 1)),
        ),
        cdda(
            "cdda_shotgun_shells", CddaCraftTab.AMMO, ItemId.SHOTGUN_SHELLS, 6,
            listOf(RecipeIngredient(ItemId.PLASTIC_SCRAP, 1), RecipeIngredient(ItemId.CASING_POWDER, 2), RecipeIngredient(ItemId.NAILS, 4)),
        ),
        cdda(
            "cdda_rifle_rounds", CddaCraftTab.AMMO, ItemId.RIFLE_ROUNDS, 8,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.CASING_POWDER, 2)),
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
    )
}
