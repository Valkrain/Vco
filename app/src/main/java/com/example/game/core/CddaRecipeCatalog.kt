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
)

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
        ),
        cdda(
            "cdda_scrap_from_can", CddaCraftTab.SALVAGE, ItemId.SCRAP_METAL, 2,
            listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1)),
        ),
        cdda(
            "cdda_wire_from_scrap", CddaCraftTab.SALVAGE, ItemId.COPPER_WIRE, 3,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
        ),
        cdda(
            "cdda_battery", CddaCraftTab.SALVAGE, ItemId.BATTERY, 1,
            listOf(RecipeIngredient(ItemId.COPPER_WIRE, 2), RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
        ),
        cdda(
            "cdda_powder_batch", CddaCraftTab.SALVAGE, ItemId.CASING_POWDER, 4,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 1), RecipeIngredient(ItemId.GLASS_SHARD, 1)),
        ),

        // Medical supplies
        cdda(
            "cdda_bandage", CddaCraftTab.MEDICAL, ItemId.BANDAGE, 2,
            listOf(RecipeIngredient(ItemId.CLOTH_RAG, 2)),
        ),
        cdda(
            "cdda_medkit", CddaCraftTab.MEDICAL, ItemId.MEDKIT, 1,
            listOf(RecipeIngredient(ItemId.BANDAGE, 2), RecipeIngredient(ItemId.DUCT_TAPE, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
        ),
        cdda(
            "cdda_canned_ration", CddaCraftTab.MEDICAL, ItemId.CANNED_FOOD, 1,
            listOf(RecipeIngredient(ItemId.EMPTY_CAN, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
        ),

        // Gear & Tools
        cdda(
            "cdda_crowbar", CddaCraftTab.GEAR, ItemId.CROWBAR, 1,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 4), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
        ),
        cdda(
            "cdda_flashlight", CddaCraftTab.GEAR, ItemId.FLASHLIGHT, 1,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.BATTERY, 1), RecipeIngredient(ItemId.GLASS_SHARD, 1)),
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
        ),
        cdda(
            "cdda_scrap_panel", CddaCraftTab.BUILD, ItemId.CDDA_SCRAP_PANEL, 2,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3), RecipeIngredient(ItemId.DUCT_TAPE, 1)),
        ),
        cdda(
            "cdda_chainlink", CddaCraftTab.BUILD, BlockId.CHAINLINK_FENCE.toInt() and 0xFF, 3,
            listOf(RecipeIngredient(ItemId.SCRAP_METAL, 2), RecipeIngredient(ItemId.COPPER_WIRE, 2)),
        ),
        cdda(
            "cdda_crate", CddaCraftTab.BUILD, BlockId.SUPPLY_CRATE.toInt() and 0xFF, 1,
            listOf(RecipeIngredient(ItemId.WOOD_PLANK, 3), RecipeIngredient(ItemId.NAILS, 4)),
        ),
    )

    val allRecipes: List<CraftRecipe> get() = entries.map { it.recipe }

    fun findById(id: String): CraftRecipe? = entries.firstOrNull { it.recipe.id == id }?.recipe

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
    )
}
