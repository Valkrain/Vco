package com.example.game.core

/**
 * Declarative, extensible catalog for CDDA survival crafting resources and future item expansions.
 * To add new user-provided items later, append entries to [RESOURCES] with unique IDs and matching
 * sprite/mesh hooks.
 */
object CddaItemCatalog {
    private const val STEEL_DARK = 0xFF282F38.toInt()
    private const val STEEL_MID = 0xFF566270.toInt()
    private const val OLIVE_MID = 0xFF5E6D3E.toInt()
    private const val BRASS_MID = 0xFFC89E44.toInt()

    val RESOURCES: List<ItemDef> = listOf(
        ItemDef(
            id = ItemId.WOOD_PLANK,
            name = "Wood Plank",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF9F7A4F.toInt(),
            secondaryColor = 0xFF5E4326.toInt(),
            iconStyle = IconStyle.WOOD_PLANK,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.PLASTIC_SCRAP,
            name = "Plastic Scrap",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF5B93A8.toInt(),
            secondaryColor = 0xFF2C505E.toInt(),
            iconStyle = IconStyle.PLASTIC,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.CLOTH_RAG,
            name = "Cloth Rag",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFFD2C7B4.toInt(),
            secondaryColor = 0xFF7D7466.toInt(),
            iconStyle = IconStyle.CLOTH_RAG,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.GLASS_SHARD,
            name = "Glass Shard",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF8FB8C9.toInt(),
            secondaryColor = 0xFF3E6475.toInt(),
            iconStyle = IconStyle.GLASS_SHARD,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.RUBBER,
            name = "Rubber",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF3D434A.toInt(),
            secondaryColor = 0xFF1F2328.toInt(),
            iconStyle = IconStyle.RUBBER,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.COPPER_WIRE,
            name = "Copper Wire",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFFC77346.toInt(),
            secondaryColor = 0xFF6B391E.toInt(),
            iconStyle = IconStyle.WIRE,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.NAILS,
            name = "Nails",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF9AA7B8.toInt(),
            secondaryColor = STEEL_DARK,
            iconStyle = IconStyle.NAILS,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.EMPTY_CAN,
            name = "Empty Can",
            category = ItemCategory.MATERIAL,
            maxStack = 32,
            primaryColor = STEEL_MID,
            secondaryColor = OLIVE_MID,
            iconStyle = IconStyle.EMPTY_CAN,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.CASING_POWDER,
            name = "Powder Charge",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF555B64.toInt(),
            secondaryColor = BRASS_MID,
            iconStyle = IconStyle.GUNPOWDER_CAN,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.BROKEN_ELECTRONICS,
            name = "Broken Electronics",
            category = ItemCategory.MATERIAL,
            maxStack = 32,
            primaryColor = 0xFF4A6B78.toInt(),
            secondaryColor = STEEL_DARK,
            iconStyle = IconStyle.BROKEN_ELECTRONICS,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.CIRCUIT_BOARD,
            name = "Circuit Board",
            category = ItemCategory.MATERIAL,
            maxStack = 32,
            primaryColor = 0xFF2B6E52.toInt(),
            secondaryColor = BRASS_MID,
            iconStyle = IconStyle.CIRCUIT_BOARD,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.WILD_HERBS,
            name = "Wild Herbs",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF6B8E4E.toInt(),
            secondaryColor = 0xFF3E562C.toInt(),
            iconStyle = IconStyle.WILD_HERBS,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.KINDLING,
            name = "Kindling",
            category = ItemCategory.MATERIAL,
            maxStack = 64,
            primaryColor = 0xFF9C7248.toInt(),
            secondaryColor = 0xFF5A3F25.toInt(),
            iconStyle = IconStyle.KINDLING,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.TINDER_BUNDLE,
            name = "Tinder Bundle",
            category = ItemCategory.MATERIAL,
            maxStack = 32,
            primaryColor = 0xFFB88644.toInt(),
            secondaryColor = 0xFF6E4B23.toInt(),
            iconStyle = IconStyle.TINDER_BUNDLE,
            scope = ContentScope.CDDA,
        ),
    )

    val MEDICAL: List<ItemDef> = listOf(
        ItemDef(
            id = ItemId.HERBAL_POULTICE,
            name = "Herbal Poultice",
            category = ItemCategory.FOOD,
            maxStack = 16,
            healAmount = 4.0f,
            hungerAmount = 0f,
            primaryColor = 0xFF5D9468.toInt(),
            secondaryColor = 0xFFD2C7B4.toInt(),
            iconStyle = IconStyle.HERBAL_POULTICE,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.WILD_BERRIES,
            name = "Wild Berries",
            category = ItemCategory.FOOD,
            maxStack = 32,
            healAmount = 1.5f,
            hungerAmount = 2.0f,
            primaryColor = 0xFF9E3247.toInt(),
            secondaryColor = 0xFF4F733A.toInt(),
            iconStyle = IconStyle.WILD_BERRIES,
            scope = ContentScope.CDDA,
        ),
    )

    val REMAPPED_BLOCKS: List<ItemDef> = listOf(
        ItemDef(
            id = ItemId.CDDA_STORE_SHELF,
            name = "Store Shelf",
            category = ItemCategory.BLOCK,
            maxStack = 64,
            placeBlockId = BlockId.STORE_SHELF,
            primaryColor = 0xFF8B959E.toInt(),
            secondaryColor = 0xFF555E66.toInt(),
            iconStyle = IconStyle.BLOCK_CUBE,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.CDDA_TOOL_BIN,
            name = "Tool Bin",
            category = ItemCategory.BLOCK,
            maxStack = 64,
            placeBlockId = BlockId.TOOL_BIN,
            primaryColor = 0xFF9F352E.toInt(),
            secondaryColor = 0xFF63211C.toInt(),
            iconStyle = IconStyle.BLOCK_CUBE,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.CDDA_PARK_BENCH,
            name = "Park Bench",
            category = ItemCategory.BLOCK,
            maxStack = 64,
            placeBlockId = BlockId.PARK_BENCH,
            primaryColor = 0xFF7C5A3C.toInt(),
            secondaryColor = 0xFF4F3824.toInt(),
            iconStyle = IconStyle.SLAB,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.CDDA_SCRAP_PANEL,
            name = "Scrap Panel",
            category = ItemCategory.BLOCK,
            maxStack = 64,
            placeBlockId = BlockId.SCRAP_PANEL,
            primaryColor = 0xFF5D6670.toInt(),
            secondaryColor = 0xFF393F46.toInt(),
            iconStyle = IconStyle.BLOCK_CUBE,
            scope = ContentScope.CDDA,
        ),
    )

    val TOOLS: List<ItemDef> = listOf(
        ItemDef(
            id = ItemId.SCRAP_AXE,
            name = "Scrap Hatchet",
            category = ItemCategory.TOOL,
            maxStack = 1,
            toolType = ToolType.AXE,
            toolTier = ToolTier.STONE,
            attackDamage = 5.5f,
            primaryColor = STEEL_MID,
            secondaryColor = 0xFF8C6239.toInt(),
            iconStyle = IconStyle.AXE,
            scope = ContentScope.CDDA,
        ),
        ItemDef(
            id = ItemId.SCRAP_SHOVEL,
            name = "Scrap Shovel",
            category = ItemCategory.TOOL,
            maxStack = 1,
            toolType = ToolType.SHOVEL,
            toolTier = ToolTier.STONE,
            attackDamage = 4.0f,
            primaryColor = STEEL_MID,
            secondaryColor = 0xFF8C6239.toInt(),
            iconStyle = IconStyle.SHOVEL,
            scope = ContentScope.CDDA,
        ),
    )

    fun registerAll(register: (ItemDef) -> Unit) {
        RESOURCES.forEach(register)
        MEDICAL.forEach(register)
        REMAPPED_BLOCKS.forEach(register)
        TOOLS.forEach(register)
    }

    fun isCddaItem(id: Int): Boolean {
        val def = ItemRegistry.get(id) ?: return false
        return def.scope == ContentScope.CDDA
    }
}
