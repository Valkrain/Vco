package com.example.game.core

data class BlockDef(
    val id: Byte,
    val name: String,
    val topTile: Int,
    val sideTile: Int,
    val bottomTile: Int,
    val hardness: Float,
    val preferredTool: ToolType = ToolType.NONE,
    val emissive: Float = 0f,
    val translucent: Boolean = false,
    val dropItemId: Int = id.toInt() and 0xFF,
    val dropMin: Int = 1,
    val dropMax: Int = 1,
    val xpDrop: Int = 2,
    val colorRgb: Int = 0xFF888888.toInt(),
    val sound: SoundKind = SoundKind.STONE,
    val solid: Boolean = true,
    val requiredTool: ToolType = ToolType.NONE,
    val minToolTier: ToolTier = ToolTier.HAND,
    val silkTouchDropsSelf: Boolean = false,
    val fortuneAffected: Boolean = false,
    val requiresShearsForSelf: Boolean = false,
    val gravity: Boolean = false,
    val noDropWithoutSilk: Boolean = false,
    val wrongToolDropItemId: Int = 0,
    val wrongToolDropCount: Int = 0,
    val frontTile: Int = sideTile,
    val renderStyle: RenderStyle = RenderStyle.CUBE,
    val scope: ContentScope = ContentScope.SHARED,
)

object BlockRegistry {
    /** Mode-separated 256-slot block table for Classic / Forgiving / Traditional worlds (0..163 populated, 164..255 free). */
    private val classicDefs = arrayOfNulls<BlockDef>(256)
    /** Mode-separated 256-slot block table for Cataclysm (TIME_FREEZE_DEBUG) worlds (0..246 populated, 247..255 free). */
    private val cddaDefs = arrayOfNulls<BlockDef>(256)

    @Volatile
    var activeMode: WorldMode = WorldMode.FORGIVING
        private set

    fun setActiveMode(mode: WorldMode) {
        activeMode = mode
    }

    private fun tableFor(mode: WorldMode): Array<BlockDef?> =
        if (mode == WorldMode.TIME_FREEZE_DEBUG) cddaDefs else classicDefs

    private fun otherTableFor(mode: WorldMode): Array<BlockDef?> =
        if (mode == WorldMode.TIME_FREEZE_DEBUG) classicDefs else cddaDefs

    init {
        register(BlockDef(BlockId.AIR, "Air", 0, 0, 0, 0f, solid = false, translucent = true, dropItemId = 0))
        register(BlockDef(BlockId.GRASS, "Grass", TileId.GRASS_TOP, TileId.GRASS_SIDE, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = BlockId.DIRT.toInt(), xpDrop = 2, colorRgb = 0xFF4F9A3F.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.DIRT, "Dirt", TileId.DIRT, TileId.DIRT, TileId.DIRT, 0.5f, ToolType.SHOVEL, xpDrop = 1, colorRgb = 0xFF7B5434.toInt(), sound = SoundKind.GRASS))
        // Oak (13..16)
        register(BlockDef(BlockId.OAK_LOG, "Oak Log", TileId.OAK_LOG_TOP, TileId.OAK_LOG_SIDE, TileId.OAK_LOG_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF6B4C2E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.OAK_PLANKS, "Oak Planks", TileId.OAK_PLANKS, TileId.OAK_PLANKS, TileId.OAK_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.OAK_LEAVES, "Oak Leaves", TileId.OAK_LEAVES, TileId.OAK_LEAVES, TileId.OAK_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF3E7E2E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_OAK, "Oak Sapling", TileId.SAPLING_OAK, TileId.SAPLING_OAK, TileId.SAPLING_OAK, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_OAK, xpDrop = 1, colorRgb = 0xFF4ADE80.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Birch (17..20)
        register(BlockDef(BlockId.BIRCH_LOG, "Birch Log", TileId.BIRCH_TOP, TileId.BIRCH_SIDE, TileId.BIRCH_TOP, 0.85f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFFDAD5C8.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.BIRCH_PLANKS, "Birch Planks", TileId.BIRCH_PLANKS, TileId.BIRCH_PLANKS, TileId.BIRCH_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFD7C9A3.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.BIRCH_LEAVES, "Birch Leaves", TileId.BIRCH_LEAVES, TileId.BIRCH_LEAVES, TileId.BIRCH_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF6B9E44.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_BIRCH, "Birch Sapling", TileId.SAPLING_BIRCH, TileId.SAPLING_BIRCH, TileId.SAPLING_BIRCH, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_BIRCH, xpDrop = 1, colorRgb = 0xFF86EFAC.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Spruce (21..24)
        register(BlockDef(BlockId.SPRUCE_LOG, "Spruce Log", TileId.SPRUCE_TOP, TileId.SPRUCE_SIDE, TileId.SPRUCE_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF4A3321.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.SPRUCE_PLANKS, "Spruce Planks", TileId.SPRUCE_PLANKS, TileId.SPRUCE_PLANKS, TileId.SPRUCE_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFF6A4B30.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.SPRUCE_LEAVES, "Spruce Leaves", TileId.SPRUCE_LEAVES, TileId.SPRUCE_LEAVES, TileId.SPRUCE_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF245940.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_SPRUCE, "Spruce Sapling", TileId.SAPLING_SPRUCE, TileId.SAPLING_SPRUCE, TileId.SAPLING_SPRUCE, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_SPRUCE, xpDrop = 1, colorRgb = 0xFF22C55E.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Jungle (25..28)
        register(BlockDef(BlockId.JUNGLE_LOG, "Jungle Log", TileId.JUNGLE_TOP, TileId.JUNGLE_SIDE, TileId.JUNGLE_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF6B5335.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.JUNGLE_PLANKS, "Jungle Planks", TileId.JUNGLE_PLANKS, TileId.JUNGLE_PLANKS, TileId.JUNGLE_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFA97852.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.JUNGLE_LEAVES, "Jungle Leaves", TileId.JUNGLE_LEAVES, TileId.JUNGLE_LEAVES, TileId.JUNGLE_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF55942E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_JUNGLE, "Jungle Sapling", TileId.SAPLING_JUNGLE, TileId.SAPLING_JUNGLE, TileId.SAPLING_JUNGLE, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_JUNGLE, xpDrop = 1, colorRgb = 0xFF84CC16.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Mangrove (29..32)
        register(BlockDef(BlockId.MANGROVE_LOG, "Mangrove Log", TileId.MANGROVE_TOP, TileId.MANGROVE_SIDE, TileId.MANGROVE_TOP, 0.95f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF6D2E32.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.MANGROVE_PLANKS, "Mangrove Planks", TileId.MANGROVE_PLANKS, TileId.MANGROVE_PLANKS, TileId.MANGROVE_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFF7B3438.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.MANGROVE_LEAVES, "Mangrove Leaves", TileId.MANGROVE_LEAVES, TileId.MANGROVE_LEAVES, TileId.MANGROVE_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF4E7A38.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_MANGROVE, "Mangrove Sapling", TileId.SAPLING_MANGROVE, TileId.SAPLING_MANGROVE, TileId.SAPLING_MANGROVE, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_MANGROVE, xpDrop = 1, colorRgb = 0xFF639447.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        register(BlockDef(BlockId.COBBLESTONE, "Cobble", TileId.COBBLE, TileId.COBBLE, TileId.COBBLE, 1.15f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF7D8288.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.STONE, "Stone", TileId.STONE, TileId.STONE, TileId.STONE, 1.2f, ToolType.PICKAXE, dropItemId = BlockId.COBBLESTONE.toInt(), xpDrop = 2, colorRgb = 0xFF8A9096.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.GRANITE, "Granite", TileId.GRANITE, TileId.GRANITE, TileId.GRANITE, 1.2f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF9F6E5C.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.GRAVEL, "Gravel", TileId.GRAVEL, TileId.GRAVEL, TileId.GRAVEL, 0.6f, ToolType.SHOVEL, xpDrop = 2, colorRgb = 0xFF86807D.toInt(), sound = SoundKind.SAND, silkTouchDropsSelf = true, fortuneAffected = true, gravity = true))
        register(BlockDef(BlockId.CLAY, "Clay", TileId.CLAY, TileId.CLAY, TileId.CLAY, 0.55f, ToolType.SHOVEL, dropItemId = ItemId.CLAY_BALL, dropMin = 4, dropMax = 4, xpDrop = 2, colorRgb = 0xFF9BA5B8.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.WOOL_WHITE, "Wool", TileId.WOOL_WHITE, TileId.WOOL_WHITE, TileId.WOOL_WHITE, 0.45f, ToolType.SHEARS, xpDrop = 1, colorRgb = 0xFFEFECE6.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.COAL_ORE, "Coal Ore", TileId.COAL_ORE, TileId.COAL_ORE, TileId.COAL_ORE, 1.35f, ToolType.PICKAXE, dropItemId = ItemId.COAL, dropMin = 1, dropMax = 1, xpDrop = 5, colorRgb = 0xFF3E4148.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.IRON_ORE, "Iron Ore", TileId.IRON_ORE, TileId.IRON_ORE, TileId.IRON_ORE, 1.55f, ToolType.PICKAXE, dropItemId = ItemId.RAW_IRON, dropMin = 1, dropMax = 1, xpDrop = 7, colorRgb = 0xFFD4AF92.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.GOLD_ORE, "Gold Ore", TileId.GOLD_ORE, TileId.GOLD_ORE, TileId.GOLD_ORE, 1.75f, ToolType.PICKAXE, emissive = 0.22f, dropItemId = ItemId.RAW_GOLD, dropMin = 1, dropMax = 1, xpDrop = 10, colorRgb = 0xFFF5C542.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.REDSTONE_ORE, "Redstone", TileId.REDSTONE_ORE, TileId.REDSTONE_ORE, TileId.REDSTONE_ORE, 1.6f, ToolType.PICKAXE, emissive = 0.55f, dropItemId = ItemId.REDSTONE, dropMin = 4, dropMax = 5, xpDrop = 9, colorRgb = 0xFFE53935.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.LAPIS_ORE, "Lapis Ore", TileId.LAPIS_ORE, TileId.LAPIS_ORE, TileId.LAPIS_ORE, 1.6f, ToolType.PICKAXE, emissive = 0.3f, dropItemId = ItemId.LAPIS, dropMin = 4, dropMax = 9, xpDrop = 9, colorRgb = 0xFF2B6CB0.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DIAMOND_ORE, "Diamond Ore", TileId.DIAMOND_ORE, TileId.DIAMOND_ORE, TileId.DIAMOND_ORE, 2.1f, ToolType.PICKAXE, emissive = 0.65f, dropItemId = ItemId.DIAMOND, dropMin = 1, dropMax = 1, xpDrop = 16, colorRgb = 0xFF42E6D6.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.EMERALD_ORE, "Emerald Ore", TileId.EMERALD_ORE, TileId.EMERALD_ORE, TileId.EMERALD_ORE, 2.1f, ToolType.PICKAXE, emissive = 0.65f, dropItemId = ItemId.EMERALD, dropMin = 1, dropMax = 1, xpDrop = 18, colorRgb = 0xFF34D399.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE, "Deepslate", TileId.DEEPSLATE, TileId.DEEPSLATE, TileId.DEEPSLATE, 1.65f, ToolType.PICKAXE, dropItemId = BlockId.COBBLED_DEEPSLATE.toInt(), xpDrop = 3, colorRgb = 0xFF444852.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.GLOWSTONE, "Glowstone", TileId.GLOWSTONE, TileId.GLOWSTONE, TileId.GLOWSTONE, 0.7f, ToolType.PICKAXE, emissive = 1.0f, xpDrop = 6, colorRgb = 0xFFFFD86B.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.SAND, "Sand", TileId.SAND, TileId.SAND, TileId.SAND, 0.45f, ToolType.SHOVEL, xpDrop = 1, colorRgb = 0xFFE6CE8E.toInt(), sound = SoundKind.SAND, gravity = true))
        register(BlockDef(BlockId.SANDSTONE, "Sandstone", TileId.SANDSTONE, TileId.SANDSTONE, TileId.SANDSTONE, 1.1f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFFD9BE7B.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.PRISMARINE, "Prismarine", TileId.PRISMARINE, TileId.PRISMARINE, TileId.PRISMARINE, 1.5f, ToolType.PICKAXE, emissive = 0.25f, xpDrop = 5, colorRgb = 0xFF48A9A6.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.CORAL, "Coral Block", TileId.CORAL, TileId.CORAL, TileId.CORAL, 0.75f, ToolType.PICKAXE, emissive = 0.35f, dropItemId = BlockId.DEAD_CORAL.toInt(), xpDrop = 5, colorRgb = 0xFFF472B6.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.MOSS, "Moss Block", TileId.MOSS, TileId.MOSS, TileId.MOSS, 0.45f, ToolType.HOE, xpDrop = 2, colorRgb = 0xFF5D9E49.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.NETHERRACK, "Netherrack", TileId.NETHERRACK, TileId.NETHERRACK, TileId.NETHERRACK, 0.85f, ToolType.PICKAXE, xpDrop = 3, colorRgb = 0xFF7D3434.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.SOUL_SAND, "Soul Sand", TileId.SOUL_SAND, TileId.SOUL_SAND, TileId.SOUL_SAND, 0.65f, ToolType.SHOVEL, xpDrop = 4, colorRgb = 0xFF534036.toInt(), sound = SoundKind.SAND))
        register(BlockDef(BlockId.NETHER_BRICK, "Nether Brick", TileId.NETHER_BRICK, TileId.NETHER_BRICK, TileId.NETHER_BRICK, 1.55f, ToolType.PICKAXE, xpDrop = 4, colorRgb = 0xFF422127.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.QUARTZ_ORE, "Quartz Ore", TileId.QUARTZ_ORE, TileId.QUARTZ_ORE, TileId.QUARTZ_ORE, 1.65f, ToolType.PICKAXE, emissive = 0.4f, dropItemId = ItemId.QUARTZ, dropMin = 1, dropMax = 3, xpDrop = 11, colorRgb = 0xFFF2EAE1.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.MAGMA, "Magma Block", TileId.MAGMA, TileId.MAGMA, TileId.MAGMA, 1.4f, ToolType.PICKAXE, emissive = 0.9f, xpDrop = 7, colorRgb = 0xFFFF6D1F.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.BASALT, "Basalt", TileId.BASALT, TileId.BASALT, TileId.BASALT, 1.65f, ToolType.PICKAXE, xpDrop = 4, colorRgb = 0xFF4D5158.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.OBSIDIAN, "Obsidian", TileId.OBSIDIAN, TileId.OBSIDIAN, TileId.OBSIDIAN, 2.8f, ToolType.PICKAXE, emissive = 0.25f, xpDrop = 14, colorRgb = 0xFF281D3A.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.DIAMOND))
        register(BlockDef(BlockId.END_STONE, "End Stone", TileId.END_STONE, TileId.END_STONE, TileId.END_STONE, 1.8f, ToolType.PICKAXE, xpDrop = 5, colorRgb = 0xFFE3E0AC.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.PURPUR, "Purpur", TileId.PURPUR, TileId.PURPUR, TileId.PURPUR, 1.7f, ToolType.PICKAXE, xpDrop = 6, colorRgb = 0xFFA876AA.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.AMETHYST, "Amethyst Block", TileId.AMETHYST, TileId.AMETHYST, TileId.AMETHYST, 1.65f, ToolType.PICKAXE, emissive = 0.6f, dropItemId = BlockId.AMETHYST.toInt(), dropMin = 1, dropMax = 1, xpDrop = 8, colorRgb = 0xFFA78BFA.toInt(), sound = SoundKind.GLASS, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.VOID_GLASS, "Void Glass", TileId.VOID_GLASS, TileId.VOID_GLASS, TileId.VOID_GLASS, 0.9f, ToolType.PICKAXE, emissive = 0.5f, translucent = true, xpDrop = 6, colorRgb = 0xFF7C3AED.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.CHORUS_WOOD, "Chorus Wood", TileId.CHORUS_WOOD, TileId.CHORUS_WOOD, TileId.CHORUS_WOOD, 1.15f, ToolType.AXE, xpDrop = 6, colorRgb = 0xFF6B427A.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.ANCIENT_DEBRIS, "Ancient Debris", TileId.ANCIENT_DEBRIS, TileId.ANCIENT_DEBRIS, TileId.ANCIENT_DEBRIS, 3.0f, ToolType.PICKAXE, emissive = 0.45f, dropItemId = ItemId.MYTHRIL_INGOT, dropMin = 1, dropMax = 1, xpDrop = 24, colorRgb = 0xFF8C584C.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.DIAMOND))
        register(BlockDef(BlockId.STARSTONE, "Starstone", TileId.STARSTONE, TileId.STARSTONE, TileId.STARSTONE, 2.0f, ToolType.PICKAXE, emissive = 0.4f, xpDrop = 10, colorRgb = 0xFF334155.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.MYTHRIL_ORE, "Mythril Ore", TileId.MYTHRIL_ORE, TileId.MYTHRIL_ORE, TileId.MYTHRIL_ORE, 2.7f, ToolType.PICKAXE, emissive = 0.8f, dropItemId = ItemId.MYTHRIL_INGOT, dropMin = 1, dropMax = 2, xpDrop = 26, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.DIAMOND, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.SOLAR_GLASS, "Solar Glass", TileId.SOLAR_GLASS, TileId.SOLAR_GLASS, TileId.SOLAR_GLASS, 0.9f, ToolType.PICKAXE, emissive = 0.9f, translucent = true, xpDrop = 10, colorRgb = 0xFFFDE047.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.RUNESTONE, "Runestone", TileId.RUNESTONE, TileId.RUNESTONE, TileId.RUNESTONE, 2.3f, ToolType.PICKAXE, emissive = 0.7f, xpDrop = 12, colorRgb = 0xFF34D399.toInt(), sound = SoundKind.ALTAR, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON))
        register(BlockDef(BlockId.VOID_CRYSTAL, "Void Crystal", TileId.VOID_CRYSTAL, TileId.VOID_CRYSTAL, TileId.VOID_CRYSTAL, 2.6f, ToolType.PICKAXE, emissive = 1.0f, dropItemId = ItemId.VOID_SHARD, dropMin = 1, dropMax = 2, xpDrop = 28, colorRgb = 0xFFC084FC.toInt(), sound = SoundKind.ALTAR, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.DIAMOND, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.ALTAR_PEDESTAL, "Boss Altar", TileId.ALTAR_TOP, TileId.ALTAR_SIDE, TileId.OBSIDIAN, 2.6f, ToolType.PICKAXE, emissive = 0.95f, dropItemId = BlockId.ALTAR_PEDESTAL.toInt(), dropMin = 1, dropMax = 1, xpDrop = 6, colorRgb = 0xFFA78BFA.toInt(), sound = SoundKind.ALTAR, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON))
        register(BlockDef(BlockId.BONUS_CHEST, "Loot Chest", TileId.CHEST_TOP, TileId.CHEST_SIDE, TileId.CHEST_TOP, 0.65f, ToolType.AXE, emissive = 0.45f, dropItemId = 0, xpDrop = 25, colorRgb = 0xFFFBBF24.toInt(), sound = SoundKind.CHEST, frontTile = TileId.CHEST_FRONT))
        register(BlockDef(BlockId.BEDROCK, "Void Anchor", TileId.BEDROCK, TileId.BEDROCK, TileId.BEDROCK, 999f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF2B2F3A.toInt(), sound = SoundKind.STONE))
        register(BlockDef(BlockId.LANTERN, "Sky Lantern", TileId.LANTERN, TileId.LANTERN, TileId.LANTERN, 0.5f, ToolType.PICKAXE, emissive = 1.0f, xpDrop = 3, colorRgb = 0xFFFFD166.toInt(), sound = SoundKind.GLASS))
        register(BlockDef(BlockId.FARMLAND, "Rich Soil", TileId.FARMLAND, TileId.DIRT, TileId.DIRT, 0.55f, ToolType.SHOVEL, xpDrop = 2, colorRgb = 0xFF593A22.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.FARMLAND_WET, "Wet Soil", TileId.FARMLAND_WET, TileId.DIRT, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = BlockId.FARMLAND.toInt(), xpDrop = 2, colorRgb = 0xFF3A2314.toInt(), sound = SoundKind.GRASS))

        // Winter, plants, crops & structures
        register(BlockDef(BlockId.SNOW, "Snow Block", TileId.SNOW, TileId.SNOW, TileId.SNOW, 0.35f, ToolType.SHOVEL, dropItemId = ItemId.SNOWBALL, dropMin = 4, dropMax = 4, xpDrop = 2, colorRgb = 0xFFF1F5F9.toInt(), sound = SoundKind.SAND, requiredTool = ToolType.SHOVEL, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.PACKED_ICE, "Packed Ice", TileId.PACKED_ICE, TileId.PACKED_ICE, TileId.PACKED_ICE, 0.8f, ToolType.PICKAXE, translucent = true, dropItemId = 0, xpDrop = 2, colorRgb = 0xFF7DD3FC.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true, noDropWithoutSilk = true))
        register(BlockDef(BlockId.BAMBOO, "Bamboo", TileId.BAMBOO, TileId.BAMBOO, TileId.BAMBOO, 0.45f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFF65A30D.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.BAMBOO_PLANKS, "Bamboo Planks", TileId.BAMBOO_PLANKS, TileId.BAMBOO_PLANKS, TileId.BAMBOO_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFD8BE6E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.MUD, "Mud Block", TileId.MUD, TileId.MUD, TileId.MUD, 0.5f, ToolType.SHOVEL, xpDrop = 2, colorRgb = 0xFF3E3639.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.SLIME_BLOCK, "Slime Block", TileId.SLIME_BLOCK, TileId.SLIME_BLOCK, TileId.SLIME_BLOCK, 0.25f, ToolType.NONE, translucent = true, emissive = 0.2f, xpDrop = 5, colorRgb = 0xFF4ADE80.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.WATER, "Water", TileId.WATER_TILE, TileId.WATER_TILE, TileId.WATER_TILE, 99f, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.GLASS))
        register(BlockDef(BlockId.LAVA, "Lava", TileId.LAVA_TILE, TileId.LAVA_TILE, TileId.LAVA_TILE, 99f, emissive = 1.0f, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFFFF6D1F.toInt(), sound = SoundKind.STONE))
        register(BlockDef(BlockId.WHEAT_0, "Wheat Sprout", TileId.WHEAT_0, TileId.WHEAT_0, TileId.WHEAT_0, 0.15f, translucent = true, solid = false, dropItemId = ItemId.WHEAT_SEEDS, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF84CC16.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.WHEAT_1, "Wheat Shoot", TileId.WHEAT_1, TileId.WHEAT_1, TileId.WHEAT_1, 0.15f, translucent = true, solid = false, dropItemId = ItemId.WHEAT_SEEDS, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFFA3E635.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.WHEAT_2, "Wheat Young", TileId.WHEAT_2, TileId.WHEAT_2, TileId.WHEAT_2, 0.15f, translucent = true, solid = false, dropItemId = ItemId.WHEAT_SEEDS, dropMin = 1, dropMax = 2, xpDrop = 2, colorRgb = 0xFFEAB308.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.WHEAT_3, "Ripe Wheat", TileId.WHEAT_3, TileId.WHEAT_3, TileId.WHEAT_3, 0.15f, translucent = true, solid = false, dropItemId = ItemId.WHEAT, dropMin = 1, dropMax = 2, xpDrop = 4, colorRgb = 0xFFFACC15.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.PORTAL_FRAME, "End Frame", TileId.PORTAL_FRAME, TileId.PORTAL_FRAME, TileId.END_STONE, 99f, emissive = 0.55f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF14B8A6.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.PORTAL_VORTEX, "End Portal", TileId.PORTAL_VORTEX, TileId.PORTAL_VORTEX, TileId.PORTAL_VORTEX, 99f, emissive = 1.0f, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF9333EA.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.DRAGON_EGG, "Dragon Egg", TileId.DRAGON_EGG, TileId.DRAGON_EGG, TileId.DRAGON_EGG, 99f, emissive = 0.9f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFFC084FC.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.CRAFT_TABLE, "Workbench", TileId.CRAFT_TABLE, TileId.CRAFT_TABLE_SIDE, TileId.OAK_PLANKS, 0.85f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD))

        // Overworld natural blocks
        register(BlockDef(BlockId.MYCELIUM, "Mycelium", TileId.MYCELIUM_TOP, TileId.MYCELIUM_SIDE, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = BlockId.DIRT.toInt(), xpDrop = 2, colorRgb = 0xFF7D6B82.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.PODZOL, "Podzol", TileId.PODZOL_TOP, TileId.PODZOL_SIDE, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = BlockId.DIRT.toInt(), xpDrop = 2, colorRgb = 0xFF6B4F2B.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.COARSE_DIRT, "Coarse Dirt", TileId.COARSE_DIRT, TileId.COARSE_DIRT, TileId.COARSE_DIRT, 0.5f, ToolType.SHOVEL, xpDrop = 1, colorRgb = 0xFF6F4D31.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.RED_SAND, "Red Sand", TileId.RED_SAND, TileId.RED_SAND, TileId.RED_SAND, 0.45f, ToolType.SHOVEL, xpDrop = 1, colorRgb = 0xFFC76832.toInt(), sound = SoundKind.SAND, gravity = true))
        register(BlockDef(BlockId.COBBLED_DEEPSLATE, "Cobbled Slate", TileId.COBBLED_DEEPSLATE, TileId.COBBLED_DEEPSLATE, TileId.COBBLED_DEEPSLATE, 1.75f, ToolType.PICKAXE, xpDrop = 3, colorRgb = 0xFF3E424B.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.DIORITE, "Diorite", TileId.DIORITE, TileId.DIORITE, TileId.DIORITE, 1.2f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFFC8C8C4.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.ANDESITE, "Andesite", TileId.ANDESITE, TileId.ANDESITE, TileId.ANDESITE, 1.2f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF83868A.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.TUFF, "Tuff", TileId.TUFF, TileId.TUFF, TileId.TUFF, 1.25f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF6B6F68.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.CALCITE, "Calcite", TileId.CALCITE, TileId.CALCITE, TileId.CALCITE, 0.9f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFFE6E8E2.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.COPPER_ORE, "Copper Ore", TileId.COPPER_ORE, TileId.COPPER_ORE, TileId.COPPER_ORE, 1.5f, ToolType.PICKAXE, dropItemId = ItemId.RAW_COPPER, dropMin = 2, dropMax = 5, xpDrop = 6, colorRgb = 0xFFD47B52.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.ICE, "Ice", TileId.ICE, TileId.ICE, TileId.ICE, 0.55f, ToolType.PICKAXE, translucent = true, dropItemId = 0, xpDrop = 1, colorRgb = 0xFF93C5FD.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true, noDropWithoutSilk = true))
        register(BlockDef(BlockId.BLUE_ICE, "Blue Ice", TileId.BLUE_ICE, TileId.BLUE_ICE, TileId.BLUE_ICE, 1.1f, ToolType.PICKAXE, translucent = true, dropItemId = 0, xpDrop = 2, colorRgb = 0xFF60A5FA.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true, noDropWithoutSilk = true))
        register(BlockDef(BlockId.SHORT_GRASS, "Short Grass", TileId.SHORT_GRASS, TileId.SHORT_GRASS, TileId.SHORT_GRASS, 0.1f, ToolType.SHEARS, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF65A30D.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.MELON, "Melon", TileId.MELON_TOP, TileId.MELON_SIDE, TileId.MELON_TOP, 0.75f, ToolType.AXE, dropItemId = ItemId.MELON_SLICE, dropMin = 3, dropMax = 7, xpDrop = 3, colorRgb = 0xFF65A30D.toInt(), sound = SoundKind.WOOD, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.PUMPKIN, "Pumpkin", TileId.PUMPKIN_TOP, TileId.PUMPKIN_SIDE, TileId.PUMPKIN_TOP, 0.75f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFFEA7B1E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.SCULK, "Sculk", TileId.SCULK, TileId.SCULK, TileId.SCULK, 0.45f, ToolType.HOE, emissive = 0.25f, dropItemId = 0, xpDrop = 8, colorRgb = 0xFF0E3A47.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, noDropWithoutSilk = true))
        register(BlockDef(BlockId.DEAD_CORAL, "Dead Coral", TileId.DEAD_CORAL, TileId.DEAD_CORAL, TileId.DEAD_CORAL, 0.75f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF8C8684.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.AMETHYST_CLUSTER, "Amethyst Bud", TileId.AMETHYST_CLUSTER, TileId.AMETHYST_CLUSTER, TileId.AMETHYST_CLUSTER, 1.1f, ToolType.PICKAXE, emissive = 0.85f, translucent = true, dropItemId = ItemId.AMETHYST_SHARD, dropMin = 4, dropMax = 4, xpDrop = 10, colorRgb = 0xFFC084FC.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true, fortuneAffected = true, wrongToolDropItemId = ItemId.AMETHYST_SHARD, wrongToolDropCount = 2))
        register(BlockDef(BlockId.FURNACE, "Furnace", TileId.FURNACE_TOP, TileId.FURNACE_SIDE, TileId.FURNACE_TOP, 1.6f, ToolType.PICKAXE, emissive = 0.25f, xpDrop = 3, colorRgb = 0xFF7D8288.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, frontTile = TileId.FURNACE_FRONT))
        register(BlockDef(BlockId.FIRE, "Fire", TileId.FIRE, TileId.FIRE, TileId.FIRE, 0.05f, emissive = 1.0f, translucent = true, solid = false, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 0, colorRgb = 0xFFFB923C.toInt(), sound = SoundKind.SAND, renderStyle = RenderStyle.CROSS_QUAD))

        // Section 6: Acacia (102..105)
        register(BlockDef(BlockId.ACACIA_LOG, "Acacia Log", TileId.ACACIA_TOP, TileId.ACACIA_SIDE, TileId.ACACIA_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF69625A.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.ACACIA_PLANKS, "Acacia Planks", TileId.ACACIA_PLANKS, TileId.ACACIA_PLANKS, TileId.ACACIA_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFBA683B.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.ACACIA_LEAVES, "Acacia Leaves", TileId.ACACIA_LEAVES, TileId.ACACIA_LEAVES, TileId.ACACIA_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF6E8E2A.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_ACACIA, "Acacia Sapling", TileId.SAPLING_ACACIA, TileId.SAPLING_ACACIA, TileId.SAPLING_ACACIA, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_ACACIA, xpDrop = 1, colorRgb = 0xFF84A938.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Dark Oak (106..109)
        register(BlockDef(BlockId.DARK_OAK_LOG, "Dark Oak Log", TileId.DARK_OAK_TOP, TileId.DARK_OAK_SIDE, TileId.DARK_OAK_TOP, 0.95f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF3C2D1C.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.DARK_OAK_PLANKS, "Dark Oak Planks", TileId.DARK_OAK_PLANKS, TileId.DARK_OAK_PLANKS, TileId.DARK_OAK_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFF472F1B.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.DARK_OAK_LEAVES, "Dark Oak Leaves", TileId.DARK_OAK_LEAVES, TileId.DARK_OAK_LEAVES, TileId.DARK_OAK_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF2B5B20.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_DARK_OAK, "Dark Oak Sapling", TileId.SAPLING_DARK_OAK, TileId.SAPLING_DARK_OAK, TileId.SAPLING_DARK_OAK, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_DARK_OAK, xpDrop = 1, colorRgb = 0xFF3A752C.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Cherry (110..113)
        register(BlockDef(BlockId.CHERRY_LOG, "Cherry Log", TileId.CHERRY_TOP, TileId.CHERRY_SIDE, TileId.CHERRY_TOP, 0.85f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF40252C.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.CHERRY_PLANKS, "Cherry Planks", TileId.CHERRY_PLANKS, TileId.CHERRY_PLANKS, TileId.CHERRY_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFE5B4B0.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.CHERRY_LEAVES, "Cherry Leaves", TileId.CHERRY_LEAVES, TileId.CHERRY_LEAVES, TileId.CHERRY_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFFF2A7C3.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_CHERRY, "Cherry Sapling", TileId.SAPLING_CHERRY, TileId.SAPLING_CHERRY, TileId.SAPLING_CHERRY, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_CHERRY, xpDrop = 1, colorRgb = 0xFFF9A8D4.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Pale Oak (114..117)
        register(BlockDef(BlockId.PALE_OAK_LOG, "Pale Oak Log", TileId.PALE_OAK_TOP, TileId.PALE_OAK_SIDE, TileId.PALE_OAK_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF5D5753.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.PALE_OAK_PLANKS, "Pale Oak Planks", TileId.PALE_OAK_PLANKS, TileId.PALE_OAK_PLANKS, TileId.PALE_OAK_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFD9D2CC.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.PALE_OAK_LEAVES, "Pale Oak Leaves", TileId.PALE_OAK_LEAVES, TileId.PALE_OAK_LEAVES, TileId.PALE_OAK_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF8C9289.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.SAPLING_PALE_OAK, "Pale Oak Sapling", TileId.SAPLING_PALE_OAK, TileId.SAPLING_PALE_OAK, TileId.SAPLING_PALE_OAK, 0.2f, translucent = true, solid = false, dropItemId = ItemId.SAPLING_PALE_OAK, xpDrop = 1, colorRgb = 0xFFA3ACA0.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))

        // Deepslate Ores (118..125) — full ore parity with regular ores
        register(BlockDef(BlockId.DEEPSLATE_COAL_ORE, "Slate Coal Ore", TileId.DEEPSLATE_COAL_ORE, TileId.DEEPSLATE_COAL_ORE, TileId.DEEPSLATE_COAL_ORE, 1.75f, ToolType.PICKAXE, dropItemId = ItemId.COAL, dropMin = 1, dropMax = 1, xpDrop = 5, colorRgb = 0xFF343840.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_COPPER_ORE, "Slate Copper Ore", TileId.DEEPSLATE_COPPER_ORE, TileId.DEEPSLATE_COPPER_ORE, TileId.DEEPSLATE_COPPER_ORE, 1.85f, ToolType.PICKAXE, dropItemId = ItemId.RAW_COPPER, dropMin = 2, dropMax = 5, xpDrop = 6, colorRgb = 0xFF5D534D.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_IRON_ORE, "Slate Iron Ore", TileId.DEEPSLATE_IRON_ORE, TileId.DEEPSLATE_IRON_ORE, TileId.DEEPSLATE_IRON_ORE, 1.9f, ToolType.PICKAXE, dropItemId = ItemId.RAW_IRON, dropMin = 1, dropMax = 1, xpDrop = 7, colorRgb = 0xFF635E5A.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_GOLD_ORE, "Slate Gold Ore", TileId.DEEPSLATE_GOLD_ORE, TileId.DEEPSLATE_GOLD_ORE, TileId.DEEPSLATE_GOLD_ORE, 2.05f, ToolType.PICKAXE, emissive = 0.22f, dropItemId = ItemId.RAW_GOLD, dropMin = 1, dropMax = 1, xpDrop = 10, colorRgb = 0xFF8C7948.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_REDSTONE_ORE, "Slate Redstone", TileId.DEEPSLATE_REDSTONE_ORE, TileId.DEEPSLATE_REDSTONE_ORE, TileId.DEEPSLATE_REDSTONE_ORE, 1.95f, ToolType.PICKAXE, emissive = 0.55f, dropItemId = ItemId.REDSTONE, dropMin = 4, dropMax = 5, xpDrop = 9, colorRgb = 0xFF7D3439.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_LAPIS_ORE, "Slate Lapis Ore", TileId.DEEPSLATE_LAPIS_ORE, TileId.DEEPSLATE_LAPIS_ORE, TileId.DEEPSLATE_LAPIS_ORE, 1.95f, ToolType.PICKAXE, emissive = 0.3f, dropItemId = ItemId.LAPIS, dropMin = 4, dropMax = 9, xpDrop = 9, colorRgb = 0xFF334C7C.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_DIAMOND_ORE, "Slate Diamond", TileId.DEEPSLATE_DIAMOND_ORE, TileId.DEEPSLATE_DIAMOND_ORE, TileId.DEEPSLATE_DIAMOND_ORE, 2.4f, ToolType.PICKAXE, emissive = 0.65f, dropItemId = ItemId.DIAMOND, dropMin = 1, dropMax = 1, xpDrop = 16, colorRgb = 0xFF3B7F86.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.DEEPSLATE_EMERALD_ORE, "Slate Emerald", TileId.DEEPSLATE_EMERALD_ORE, TileId.DEEPSLATE_EMERALD_ORE, TileId.DEEPSLATE_EMERALD_ORE, 2.4f, ToolType.PICKAXE, emissive = 0.65f, dropItemId = ItemId.EMERALD, dropMin = 1, dropMax = 1, xpDrop = 18, colorRgb = 0xFF337C5F.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, silkTouchDropsSelf = true, fortuneAffected = true))

        // Smooth Basalt, Cactus, Sugar Cane, Carpets & Surface Flora (126..136)
        register(BlockDef(BlockId.SMOOTH_BASALT, "Smooth Basalt", TileId.SMOOTH_BASALT, TileId.SMOOTH_BASALT, TileId.SMOOTH_BASALT, 1.65f, ToolType.PICKAXE, xpDrop = 4, colorRgb = 0xFF45464F.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.CACTUS, "Cactus", TileId.CACTUS_TOP, TileId.CACTUS_SIDE, TileId.CACTUS_TOP, 0.45f, xpDrop = 2, colorRgb = 0xFF3E7B34.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.SUGAR_CANE, "Sugar Cane", TileId.SUGAR_CANE, TileId.SUGAR_CANE, TileId.SUGAR_CANE, 0.15f, translucent = true, solid = false, xpDrop = 1, colorRgb = 0xFF8CC45B.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.MOSS_CARPET, "Moss Carpet", TileId.MOSS, TileId.MOSS, TileId.MOSS, 0.15f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF5D9E49.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CARPET))
        register(BlockDef(BlockId.WOOL_CARPET, "Wool Carpet", TileId.WOOL_WHITE, TileId.WOOL_WHITE, TileId.WOOL_WHITE, 0.15f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFEFECE6.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CARPET))
        register(BlockDef(BlockId.FERN, "Fern", TileId.FERN, TileId.FERN, TileId.FERN, 0.1f, ToolType.SHEARS, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF4D8E34.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.POPPY, "Poppy", TileId.POPPY, TileId.POPPY, TileId.POPPY, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFDC2626.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.DANDELION, "Dandelion", TileId.DANDELION, TileId.DANDELION, TileId.DANDELION, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFFACC15.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.RED_MUSHROOM, "Red Mushroom", TileId.RED_MUSHROOM, TileId.RED_MUSHROOM, TileId.RED_MUSHROOM, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFDC453E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.SEAGRASS, "Seagrass", TileId.SEAGRASS, TileId.SEAGRASS, TileId.SEAGRASS, 0.1f, ToolType.SHEARS, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF2EA46E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.KELP, "Kelp", TileId.KELP, TileId.KELP, TileId.KELP, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF3E8E3E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))

        // Classic building, utility & decorative blocks (138..156)
        register(BlockDef(BlockId.CHEST, "Chest", TileId.CHEST_TOP, TileId.CHEST_SIDE, TileId.CHEST_TOP, 0.85f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFF9A6633.toInt(), sound = SoundKind.CHEST, frontTile = TileId.CHEST_FRONT))
        register(BlockDef(BlockId.LADDER, "Ladder", TileId.LADDER, TileId.LADDER, TileId.LADDER, 0.35f, ToolType.AXE, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF9C6E42.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.WALL_PANEL))
        register(BlockDef(BlockId.SIGN, "Sign", TileId.SIGN, TileId.SIGN, TileId.OAK_PLANKS, 0.45f, ToolType.AXE, solid = false, xpDrop = 0, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.SIGN))
        register(BlockDef(BlockId.FENCE, "Fence", TileId.OAK_PLANKS, TileId.OAK_PLANKS, TileId.OAK_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFA47844.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.FENCE))
        register(BlockDef(BlockId.WOOD_DOOR, "Wood Door", TileId.OAK_PLANKS, TileId.WOOD_DOOR, TileId.OAK_PLANKS, 0.85f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFF9C6E3B.toInt(), sound = SoundKind.WOOD, frontTile = TileId.WOOD_DOOR, renderStyle = RenderStyle.DOOR))
        register(BlockDef(BlockId.IRON_DOOR, "Iron Door", TileId.IRON_BLOCK, TileId.IRON_DOOR, TileId.IRON_BLOCK, 1.8f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFFDCE4EC.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, frontTile = TileId.IRON_DOOR, renderStyle = RenderStyle.DOOR))
        register(BlockDef(BlockId.WOOD_STAIRS, "Wood Stairs", TileId.OAK_PLANKS, TileId.OAK_PLANKS, TileId.OAK_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.STAIRS))
        register(BlockDef(BlockId.COBBLE_STAIRS, "Cobble Stairs", TileId.COBBLE, TileId.COBBLE, TileId.COBBLE, 1.15f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF7D8288.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, renderStyle = RenderStyle.STAIRS))
        register(BlockDef(BlockId.STONE_SLAB, "Stone Slab", TileId.STONE_SLAB_TOP, TileId.STONE_SLAB_SIDE, TileId.STONE_SLAB_TOP, 1.1f, ToolType.PICKAXE, xpDrop = 1, colorRgb = 0xFF9EA4AA.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, renderStyle = RenderStyle.SLAB))
        register(BlockDef(BlockId.IRON_BLOCK, "Block of Iron", TileId.IRON_BLOCK, TileId.IRON_BLOCK, TileId.IRON_BLOCK, 2.0f, ToolType.PICKAXE, xpDrop = 5, colorRgb = 0xFFDCE4EC.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE))
        register(BlockDef(BlockId.GOLD_BLOCK, "Block of Gold", TileId.GOLD_BLOCK, TileId.GOLD_BLOCK, TileId.GOLD_BLOCK, 1.8f, ToolType.PICKAXE, emissive = 0.25f, xpDrop = 6, colorRgb = 0xFFFCD34D.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON))
        register(BlockDef(BlockId.DIAMOND_BLOCK, "Block of Diamond", TileId.DIAMOND_BLOCK, TileId.DIAMOND_BLOCK, TileId.DIAMOND_BLOCK, 2.4f, ToolType.PICKAXE, emissive = 0.45f, xpDrop = 10, colorRgb = 0xFF22D3EE.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON))
        register(BlockDef(BlockId.BOOKSHELF, "Bookshelf", TileId.OAK_PLANKS, TileId.BOOKSHELF_SIDE, TileId.OAK_PLANKS, 0.8f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFF8B5E34.toInt(), sound = SoundKind.WOOD, frontTile = TileId.BOOKSHELF_SIDE))
        register(BlockDef(BlockId.TNT, "TNT", TileId.TNT_TOP, TileId.TNT_SIDE, TileId.TNT_BOTTOM, 0.3f, xpDrop = 1, colorRgb = 0xFFDC2626.toInt(), sound = SoundKind.GRASS, frontTile = TileId.TNT_SIDE))
        register(BlockDef(BlockId.BRICK_BLOCK, "Brick Block", TileId.BRICK_BLOCK, TileId.BRICK_BLOCK, TileId.BRICK_BLOCK, 1.35f, ToolType.PICKAXE, xpDrop = 3, colorRgb = 0xFFA44A3F.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.PAINTING, "Painting", TileId.PAINTING_0, TileId.PAINTING_0, TileId.OAK_PLANKS, 0.25f, ToolType.AXE, solid = false, xpDrop = 0, colorRgb = 0xFFC08A4E.toInt(), sound = SoundKind.WOOD, frontTile = TileId.PAINTING_0, renderStyle = RenderStyle.WALL_PANEL))
        register(BlockDef(BlockId.JUKEBOX, "Jukebox", TileId.JUKEBOX_TOP, TileId.JUKEBOX_SIDE, TileId.JUKEBOX_SIDE, 1.1f, ToolType.AXE, xpDrop = 4, colorRgb = 0xFF6B3E26.toInt(), sound = SoundKind.WOOD, frontTile = TileId.JUKEBOX_SIDE))
        register(BlockDef(BlockId.TORCH, "Torch", TileId.TORCH, TileId.TORCH, TileId.TORCH, 0.1f, emissive = 1.0f, solid = false, xpDrop = 0, colorRgb = 0xFFFFB703.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.TORCH))
        register(BlockDef(BlockId.BROWN_MUSHROOM, "Brown Mushroom", TileId.BROWN_MUSHROOM, TileId.BROWN_MUSHROOM, TileId.BROWN_MUSHROOM, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF9C724E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.CARVED_PUMPKIN, "Carved Pumpkin", TileId.PUMPKIN_TOP, TileId.PUMPKIN_SIDE, TileId.PUMPKIN_TOP, 0.75f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFFEA7B1E.toInt(), sound = SoundKind.WOOD, frontTile = TileId.CARVED_PUMPKIN_FRONT))
        register(BlockDef(BlockId.JACK_O_LANTERN, "Jack-o'-Lantern", TileId.PUMPKIN_TOP, TileId.PUMPKIN_SIDE, TileId.PUMPKIN_TOP, 0.75f, ToolType.AXE, emissive = 1.0f, xpDrop = 3, colorRgb = 0xFFFFB703.toInt(), sound = SoundKind.WOOD, frontTile = TileId.JACK_O_LANTERN_FRONT))
        register(BlockDef(BlockId.REDSTONE_WIRE, "Redstone Wire", TileId.REDSTONE_WIRE_OFF, TileId.REDSTONE_WIRE_OFF, TileId.REDSTONE_WIRE_OFF, 0.05f, translucent = true, solid = false, dropItemId = ItemId.REDSTONE, xpDrop = 0, colorRgb = 0xFFDC2626.toInt(), sound = SoundKind.SAND, renderStyle = RenderStyle.WIRE))
        register(BlockDef(BlockId.REDSTONE_TORCH, "Redstone Torch", TileId.REDSTONE_TORCH, TileId.REDSTONE_TORCH, TileId.REDSTONE_TORCH, 0.05f, emissive = 0.65f, solid = false, xpDrop = 0, colorRgb = 0xFFEF4444.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.TORCH))
        register(BlockDef(BlockId.LEVER, "Lever", TileId.LEVER_OFF, TileId.LEVER_OFF, TileId.LEVER_OFF, 0.25f, solid = false, xpDrop = 0, colorRgb = 0xFF94A3B8.toInt(), sound = SoundKind.STONE, renderStyle = RenderStyle.LEVER))
        register(BlockDef(BlockId.COPPER_BLOCK, "Copper Block", TileId.COPPER_BLOCK, TileId.COPPER_BLOCK, TileId.COPPER_BLOCK, 1.9f, ToolType.PICKAXE, xpDrop = 4, colorRgb = 0xFFE07A4B.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE))
        register(BlockDef(BlockId.COMPOSTER, "Composter", TileId.COMPOSTER_TOP, TileId.COMPOSTER_SIDE, TileId.OAK_PLANKS, 0.85f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFF8C5B32.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.COMPOSTER, scope = ContentScope.FANTASY))

        // CDDA urban blocks & lootable district containers (164..183)
        // Only simple wooden furniture (Supply Crate, Store Shelf, Park Bench), cracked glass, and dead turf allow bare hands.
        register(BlockDef(BlockId.ASPHALT, "Asphalt", CddaTileId.ASPHALT, CddaTileId.ASPHALT, CddaTileId.ASPHALT, 1.35f, ToolType.PICKAXE, dropItemId = ItemId.RUBBER, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF3E444E.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.ASPHALT_STRIPE, "Road Stripe", CddaTileId.ASPHALT_STRIPE, CddaTileId.ASPHALT, CddaTileId.ASPHALT, 1.35f, ToolType.PICKAXE, dropItemId = ItemId.RUBBER, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFFD4A34A.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SIDEWALK, "Sidewalk", CddaTileId.SIDEWALK, CddaTileId.STREET_CURB, CddaTileId.CINDER_BLOCK, 1.25f, ToolType.PICKAXE, dropItemId = BlockId.RUBBLE.toInt() and 0xFF, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF9AA3AE.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.URBAN_BRICK, "Urban Brick", CddaTileId.BRICK_WALL, CddaTileId.BRICK_WALL, CddaTileId.CINDER_BLOCK, 1.45f, ToolType.PICKAXE, dropItemId = BlockId.RUBBLE.toInt() and 0xFF, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF8C4E41.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.DRYWALL, "Drywall", CddaTileId.DRYWALL, CddaTileId.DRYWALL, CddaTileId.DRYWALL, 0.7f, ToolType.PICKAXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFFC7C2B6.toInt(), sound = SoundKind.WOOD, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CORRUGATED_STEEL, "Steel Sheet", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 1.6f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 3, xpDrop = 2, colorRgb = 0xFF5D6A79.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CINDER_BLOCK, "Cinder Block", CddaTileId.CINDER_BLOCK, CddaTileId.CINDER_BLOCK, CddaTileId.CINDER_BLOCK, 1.55f, ToolType.PICKAXE, dropItemId = BlockId.RUBBLE.toInt() and 0xFF, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF7B8188.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.PLYWOOD_BARRICADE, "Barricade", CddaTileId.PLYWOOD_BOARD, CddaTileId.PLYWOOD_BOARD, CddaTileId.PLYWOOD_BOARD, 0.8f, ToolType.AXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF9F7A4F.toInt(), sound = SoundKind.WOOD, requiredTool = ToolType.AXE, minToolTier = ToolTier.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CRACKED_GLASS, "Cracked Glass", CddaTileId.CRACKED_GLASS, CddaTileId.CRACKED_GLASS, CddaTileId.CRACKED_GLASS, 0.35f, ToolType.NONE, translucent = true, dropItemId = ItemId.GLASS_SHARD, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF8FB8C9.toInt(), sound = SoundKind.GLASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.INDUSTRIAL_FLOOR, "Factory Floor", CddaTileId.INDUSTRIAL_FLOOR, CddaTileId.CINDER_BLOCK, CddaTileId.CINDER_BLOCK, 1.4f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF565E68.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.DEAD_TURF, "Dead Turf", CddaTileId.DEAD_TURF, CddaTileId.DEAD_TURF, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF6B6A4A.toInt(), sound = SoundKind.GRASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.RUBBLE, "Rubble", CddaTileId.RUBBLE, CddaTileId.RUBBLE, CddaTileId.RUBBLE, 0.85f, ToolType.SHOVEL, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF73767A.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.SHOVEL, minToolTier = ToolTier.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.COMMERCIAL_AWNING, "Awning", CddaTileId.AWNING, CddaTileId.AWNING, CddaTileId.AWNING, 0.5f, ToolType.AXE, dropItemId = ItemId.CLOTH_RAG, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF537A8A.toInt(), sound = SoundKind.GRASS, requiredTool = ToolType.AXE, minToolTier = ToolTier.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CHAINLINK_FENCE, "Chainlink", CddaTileId.CHAINLINK, CddaTileId.CHAINLINK, CddaTileId.CHAINLINK, 0.9f, ToolType.PICKAXE, translucent = true, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF6E7A85.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, renderStyle = RenderStyle.FENCE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SUPPLY_CRATE, "Supply Crate", CddaTileId.CRATE_SIDE, CddaTileId.CRATE_SIDE, CddaTileId.CRATE_SIDE, 0.7f, ToolType.AXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 3, xpDrop = 4, colorRgb = 0xFF8C734B.toInt(), sound = SoundKind.CHEST, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.METAL_LOCKER, "Metal Locker", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 0.85f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 3, xpDrop = 4, colorRgb = 0xFF5A6875.toInt(), sound = SoundKind.CHEST, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, frontTile = CddaTileId.LOCKER_FRONT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.STORE_SHELF, "Store Shelf", CddaTileId.CRATE_SIDE, CddaTileId.CRATE_SIDE, CddaTileId.CRATE_SIDE, 0.65f, ToolType.AXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 2, xpDrop = 4, colorRgb = 0xFF8B959E.toInt(), sound = SoundKind.CHEST, frontTile = CddaTileId.SHELF_FRONT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.TOOL_BIN, "Tool Bin", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 0.75f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 3, xpDrop = 4, colorRgb = 0xFF9F352E.toInt(), sound = SoundKind.CHEST, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, frontTile = CddaTileId.TOOLBIN_FRONT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.PARK_BENCH, "Park Bench", CddaTileId.BENCH_WOOD, CddaTileId.BENCH_WOOD, CddaTileId.BENCH_WOOD, 0.65f, ToolType.AXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 2, dropMax = 4, xpDrop = 1, colorRgb = 0xFF7C5A3C.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.SLAB, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SCRAP_PANEL, "Scrap Panel", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 1.3f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 4, xpDrop = 2, colorRgb = 0xFF5D6670.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))

        // CDDA rural/wild biome blocks, bridges, and two-state forage bushes (184..193)
        register(BlockDef(BlockId.FARM_LOAM, "Farm Loam", CddaTileId.FARM_LOAM, TileId.DIRT, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = ItemId.WILD_HERBS, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF5B412C.toInt(), sound = SoundKind.GRASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CROP_ROW, "Wild Crop", CddaTileId.CROP_ROW, CddaTileId.CROP_ROW, CddaTileId.CROP_ROW, 0.25f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.WILD_HERBS, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFFC9A64D.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.PASTURE_TURF, "Pasture Turf", CddaTileId.PASTURE_TURF, CddaTileId.PASTURE_TURF, TileId.DIRT, 0.5f, ToolType.SHOVEL, dropItemId = ItemId.KINDLING, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF8B8E4F.toInt(), sound = SoundKind.GRASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SWAMP_MUD, "Swamp Mud", CddaTileId.SWAMP_MUD, CddaTileId.SWAMP_MUD, CddaTileId.SWAMP_MUD, 0.55f, ToolType.SHOVEL, dropItemId = ItemId.WILD_HERBS, dropMin = 0, dropMax = 1, xpDrop = 0, colorRgb = 0xFF3E4237.toInt(), sound = SoundKind.GRASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SWAMP_REEDS, "Swamp Reeds", CddaTileId.SWAMP_REEDS, CddaTileId.SWAMP_REEDS, CddaTileId.SWAMP_REEDS, 0.2f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.KINDLING, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF6B7748.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BARN_PLANK, "Barn Timber", CddaTileId.BARN_PLANK, CddaTileId.BARN_PLANK, CddaTileId.BARN_PLANK, 0.9f, ToolType.AXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 3, xpDrop = 1, colorRgb = 0xFF8A3E36.toInt(), sound = SoundKind.WOOD, requiredTool = ToolType.AXE, minToolTier = ToolTier.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BRIDGE_DECK, "Bridge Deck", CddaTileId.BRIDGE_DECK, CddaTileId.BENCH_WOOD, CddaTileId.BENCH_WOOD, 1.0f, ToolType.AXE, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF6B5A46.toInt(), sound = SoundKind.WOOD, requiredTool = ToolType.AXE, minToolTier = ToolTier.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.FORAGE_BUSH_FULL, "Berry Bush", CddaTileId.FORAGE_BUSH_FULL, CddaTileId.FORAGE_BUSH_FULL, CddaTileId.FORAGE_BUSH_FULL, 0.35f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.KINDLING, dropMin = 2, dropMax = 2, xpDrop = 1, colorRgb = 0xFF4F733A.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.FORAGE_BUSH_BARE, "Bare Bush", CddaTileId.FORAGE_BUSH_BARE, CddaTileId.FORAGE_BUSH_BARE, CddaTileId.FORAGE_BUSH_BARE, 0.25f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.KINDLING, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF6B5A43.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.RUBBLE_PILE, "Rubble Pile", CddaTileId.RUBBLE_PILE_0, CddaTileId.RUBBLE_PILE_0, CddaTileId.RUBBLE_PILE_0, 0.35f, ToolType.SHOVEL, translucent = true, solid = false, dropItemId = ItemId.SCRAP_METAL, dropMin = 0, dropMax = 2, xpDrop = 1, colorRgb = 0xFF7E8287.toInt(), sound = SoundKind.STONE, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.WILD_GRASS_TUFT, "Wild Grass", CddaTileId.WILD_GRASS_TUFT, CddaTileId.WILD_GRASS_TUFT, CddaTileId.WILD_GRASS_TUFT, 0.15f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.KINDLING, dropMin = 0, dropMax = 1, xpDrop = 0, colorRgb = 0xFF7D8E45.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))

        // Phase 2A Devices & Mechanics blocks (194..196)
        register(BlockDef(BlockId.SECURITY_SAFE, "Security Safe", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 2.4f, ToolType.PICKAXE, dropItemId = ItemId.REFINED_ALLOY, dropMin = 1, dropMax = 2, xpDrop = 6, colorRgb = 0xFF39424E.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, frontTile = CddaTileId.SECURITY_SAFE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.REINFORCED_FRAME, "Reinforced Frame", CddaTileId.REINFORCED_FRAME, CddaTileId.REINFORCED_FRAME, CddaTileId.REINFORCED_FRAME, 2.0f, ToolType.PICKAXE, dropItemId = ItemId.REFINED_ALLOY, dropMin = 1, dropMax = 2, xpDrop = 3, colorRgb = 0xFF454E59.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SNARE_TRAP, "Snare Trap", CddaTileId.SNARE_TRAP, CddaTileId.SNARE_TRAP, CddaTileId.SNARE_TRAP, 0.35f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFF7A8591.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))

        // Phase 2B Food Handling placeable campfire (197)
        register(BlockDef(BlockId.CAMPFIRE, "Campfire", CddaTileId.CAMPFIRE, CddaTileId.CAMPFIRE, CddaTileId.CAMPFIRE, 0.45f, ToolType.NONE, emissive = 0.9f, translucent = true, solid = false, dropItemId = ItemId.KINDLING, dropMin = 1, dropMax = 2, xpDrop = 2, colorRgb = 0xFFF59E0B.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.CROSS_QUAD, scope = ContentScope.CDDA))

        // Phase 3 Computers interactive terminal console (198)
        register(BlockDef(BlockId.COMPUTER_TERMINAL, "Terminal", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 1.8f, ToolType.PICKAXE, emissive = 0.42f, dropItemId = ItemId.CIRCUIT_BOARD, dropMin = 1, dropMax = 2, xpDrop = 6, colorRgb = 0xFF10B981.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, frontTile = CddaTileId.COMPUTER_TERMINAL, renderStyle = RenderStyle.TERMINAL, scope = ContentScope.CDDA))

        // CDDA player-constructed furniture & fortifications (200..209)
        register(BlockDef(BlockId.CANVAS_COT, "Canvas Cot", CddaTileId.CANVAS_COT_TOP, CddaTileId.CANVAS_COT_SIDE, CddaTileId.BENCH_WOOD, 0.75f, ToolType.AXE, dropItemId = ItemId.KINDLING, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF6B7F5E.toInt(), sound = SoundKind.WOOD, frontTile = CddaTileId.CANVAS_COT_SIDE, renderStyle = RenderStyle.COT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.STORAGE_CRATE, "Storage Crate", CddaTileId.BENCH_WOOD, CddaTileId.STORAGE_CRATE, CddaTileId.BENCH_WOOD, 0.9f, ToolType.AXE, dropItemId = ItemId.KINDLING, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFFA47844.toInt(), sound = SoundKind.CHEST, frontTile = CddaTileId.STORAGE_CRATE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.WOODEN_TABLE, "Wooden Table", CddaTileId.WOODEN_TABLE, CddaTileId.WOODEN_TABLE, CddaTileId.BENCH_WOOD, 0.8f, ToolType.AXE, dropItemId = ItemId.KINDLING, dropMin = 2, dropMax = 2, xpDrop = 1, colorRgb = 0xFF9C6E3B.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.TABLE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.WOOD_STOVE, "Wood Stove", CddaTileId.WOOD_STOVE_SIDE, CddaTileId.WOOD_STOVE_SIDE, CddaTileId.WOOD_STOVE_SIDE, 1.5f, ToolType.PICKAXE, emissive = 0.72f, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 3, xpDrop = 2, colorRgb = 0xFF3E444D.toInt(), sound = SoundKind.ORE, frontTile = CddaTileId.WOOD_STOVE_FRONT, renderStyle = RenderStyle.STOVE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BUILT_LOCKER, "Metal Locker", CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 1.8f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 3, xpDrop = 2, colorRgb = 0xFF5D6B78.toInt(), sound = SoundKind.CHEST, frontTile = CddaTileId.BUILT_LOCKER_FRONT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CDDA_BOOKSHELF, "Bookshelf", CddaTileId.BENCH_WOOD, CddaTileId.BENCH_WOOD, CddaTileId.BENCH_WOOD, 0.85f, ToolType.AXE, dropItemId = ItemId.KINDLING, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF7D5233.toInt(), sound = SoundKind.WOOD, frontTile = CddaTileId.CDDA_BOOKSHELF_FRONT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.IMPROVISED_WORKBENCH, "Workbench", CddaTileId.WORKBENCH_TOP, CddaTileId.WORKBENCH_SIDE, CddaTileId.BENCH_WOOD, 1.15f, ToolType.AXE, dropItemId = ItemId.KINDLING, dropMin = 2, dropMax = 3, xpDrop = 2, colorRgb = 0xFF8C6239.toInt(), sound = SoundKind.WOOD, frontTile = CddaTileId.WORKBENCH_SIDE, renderStyle = RenderStyle.WORKBENCH, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.REINFORCED_DOOR, "Reinforced Door", CddaTileId.BENCH_WOOD, CddaTileId.REINFORCED_DOOR, CddaTileId.BENCH_WOOD, 1.95f, ToolType.AXE, dropItemId = ItemId.KINDLING, dropMin = 2, dropMax = 3, xpDrop = 2, colorRgb = 0xFF6B533E.toInt(), sound = SoundKind.WOOD, frontTile = CddaTileId.REINFORCED_DOOR, renderStyle = RenderStyle.DOOR, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SPIKE_TRAP, "Spike Pit Trap", CddaTileId.SPIKE_TRAP, CddaTileId.SPIKE_TRAP, CddaTileId.SPIKE_TRAP, 0.45f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.KINDLING, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF7A563C.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.SPIKE_TRAP, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SANDBAG_WALL, "Sandbag Wall", CddaTileId.SANDBAG_WALL, CddaTileId.SANDBAG_WALL, CddaTileId.SANDBAG_WALL, 2.6f, ToolType.SHOVEL, dropItemId = ItemId.CLOTH_RAG, dropMin = 1, dropMax = 2, xpDrop = 2, colorRgb = 0xFF9C8F68.toInt(), sound = SoundKind.SAND, scope = ContentScope.CDDA))

        // Subsurface Metro, Sewers, Bunkers, Labs & Utility Lights (210..220)
        register(BlockDef(BlockId.CONCRETE_BRICK, "Concrete Lining", CddaTileId.CONCRETE_BRICK, CddaTileId.CONCRETE_BRICK, CddaTileId.CONCRETE_BRICK, 1.9f, ToolType.PICKAXE, dropItemId = BlockId.RUBBLE.toInt() and 0xFF, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF545B64.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SUBWAY_RAIL, "Subway Rail", CddaTileId.SUBWAY_RAIL_TOP, CddaTileId.SUBWAY_RAIL_TOP, CddaTileId.SUBWAY_RAIL_TOP, 1.1f, ToolType.PICKAXE, translucent = true, solid = false, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF7D8A97.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.THIRD_RAIL, "Third Rail", CddaTileId.THIRD_RAIL_TOP, CddaTileId.THIRD_RAIL_TOP, CddaTileId.THIRD_RAIL_TOP, 1.2f, ToolType.PICKAXE, emissive = 0.55f, translucent = true, solid = false, dropItemId = ItemId.COPPER_WIRE, dropMin = 2, dropMax = 4, xpDrop = 2, colorRgb = 0xFFF59E0B.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.MANHOLE_HATCH, "Manhole Hatch", CddaTileId.MANHOLE_HATCH, CddaTileId.CINDER_BLOCK, CddaTileId.CINDER_BLOCK, 1.8f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 3, xpDrop = 2, colorRgb = 0xFF434A54.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.EMERGENCY_LIGHT_RED, "Emergency Strobe", CddaTileId.EMERGENCY_LIGHT_RED, CddaTileId.EMERGENCY_LIGHT_RED, CddaTileId.EMERGENCY_LIGHT_RED, 0.9f, ToolType.PICKAXE, emissive = 0.92f, dropItemId = ItemId.BROKEN_ELECTRONICS, dropMin = 1, dropMax = 2, xpDrop = 2, colorRgb = 0xFFEF4444.toInt(), sound = SoundKind.GLASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.LAB_FLUORESCENT, "Lab Fluorescent", CddaTileId.LAB_FLUORESCENT, CddaTileId.LAB_FLUORESCENT, CddaTileId.LAB_FLUORESCENT, 0.8f, ToolType.PICKAXE, emissive = 1.0f, dropItemId = ItemId.CIRCUIT_BOARD, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFFA5F3FC.toInt(), sound = SoundKind.GLASS, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CHEMICAL_SPILL, "Chemical Spill", CddaTileId.CHEMICAL_SPILL, CddaTileId.CHEMICAL_SPILL, CddaTileId.CHEMICAL_SPILL, 0.25f, ToolType.NONE, emissive = 0.45f, translucent = true, solid = false, dropItemId = ItemId.CHEMICAL_REAGENT, dropMin = 0, dropMax = 1, xpDrop = 1, colorRgb = 0xFF34D399.toInt(), sound = SoundKind.SAND, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.MURKY_SLUDGE, "Murky Sludge", CddaTileId.MURKY_SLUDGE, CddaTileId.MURKY_SLUDGE, CddaTileId.MURKY_SLUDGE, 0.30f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.MURKY_WATER, dropMin = 0, dropMax = 1, xpDrop = 0, colorRgb = 0xFF3D4E30.toInt(), sound = SoundKind.SAND, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.METAL_GRATE, "Steel Catwalk", CddaTileId.METAL_GRATE, CddaTileId.METAL_GRATE, CddaTileId.METAL_GRATE, 1.3f, ToolType.PICKAXE, translucent = true, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 3, xpDrop = 1, colorRgb = 0xFF64748B.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.STONE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BUNKER_DOOR, "Vault Door", CddaTileId.REINFORCED_FRAME, CddaTileId.BUNKER_DOOR, CddaTileId.REINFORCED_FRAME, 3.2f, ToolType.PICKAXE, dropItemId = ItemId.REFINED_ALLOY, dropMin = 2, dropMax = 3, xpDrop = 4, colorRgb = 0xFF334155.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.IRON, frontTile = CddaTileId.BUNKER_DOOR, renderStyle = RenderStyle.DOOR, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.GLOWSTICK_TORCH, "Glowstick", CddaTileId.GLOWSTICK_TORCH, CddaTileId.GLOWSTICK_TORCH, CddaTileId.GLOWSTICK_TORCH, 0.1f, ToolType.NONE, emissive = 0.90f, translucent = true, solid = false, dropItemId = ItemId.GLOWSTICK, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF4ADE80.toInt(), sound = SoundKind.GLASS, renderStyle = RenderStyle.TORCH, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.WINDOW_CURTAIN_CLOSED, "Curtained Window", CddaTileId.CURTAIN_WINDOW, CddaTileId.CURTAIN_WINDOW, CddaTileId.CURTAIN_WINDOW, 0.45f, ToolType.NONE, translucent = false, solid = true, dropItemId = ItemId.CLOTH_RAG, dropMin = 1, dropMax = 2, xpDrop = 0, colorRgb = 0xFF5A655C.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.CURTAIN_WINDOW, scope = ContentScope.CDDA))

        // Tier 3B Traps, Reinforced Barricade, Power Grid & Autodoc (222..233)
        register(BlockDef(BlockId.BEAR_TRAP, "Bear Trap", CddaTileId.BEAR_TRAP, CddaTileId.BEAR_TRAP, CddaTileId.BEAR_TRAP, 0.7f, ToolType.PICKAXE, translucent = true, solid = false, dropItemId = ItemId.ITEM_BEAR_TRAP, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF475569.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.NAILBOARD_TRAP, "Nailboard Trap", CddaTileId.NAILBOARD_TRAP, CddaTileId.NAILBOARD_TRAP, CddaTileId.NAILBOARD_TRAP, 0.5f, ToolType.AXE, translucent = true, solid = false, dropItemId = ItemId.ITEM_NAILBOARD_TRAP, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF8C6239.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CALTROPS, "Caltrops", CddaTileId.CALTROPS, CddaTileId.CALTROPS, CddaTileId.CALTROPS, 0.4f, ToolType.PICKAXE, translucent = true, solid = false, dropItemId = ItemId.ITEM_CALTROPS, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF94A3B8.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.TRIPWIRE_ALARM, "Tripwire Alarm", CddaTileId.TRIPWIRE_ALARM, CddaTileId.TRIPWIRE_ALARM, CddaTileId.TRIPWIRE_ALARM, 0.35f, ToolType.NONE, translucent = true, solid = false, dropItemId = ItemId.ITEM_TRIPWIRE_ALARM, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFFF59E0B.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.REINFORCED_BARRICADE, "Reinforced Barricade", CddaTileId.REINFORCED_BARRICADE, CddaTileId.REINFORCED_BARRICADE, CddaTileId.REINFORCED_BARRICADE, 2.8f, ToolType.AXE, dropItemId = ItemId.ITEM_REINFORCED_BARRICADE, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFF5A5248.toInt(), sound = SoundKind.WOOD, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SOLAR_PANEL, "Solar Panel Array", CddaTileId.SOLAR_PANEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 1.2f, ToolType.PICKAXE, dropItemId = ItemId.ITEM_SOLAR_PANEL, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFF0EA5E9.toInt(), sound = SoundKind.GLASS, renderStyle = RenderStyle.SOLAR_PANEL, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BATTERY_BANK, "Storage Battery Bank", CddaTileId.BATTERY_BANK, CddaTileId.BATTERY_BANK, CddaTileId.CORRUGATED_STEEL, 1.6f, ToolType.PICKAXE, dropItemId = ItemId.ITEM_BATTERY_BANK, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFF22D3EE.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.BATTERY_BANK, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.FUEL_GENERATOR, "Fuel Generator", CddaTileId.FUEL_GENERATOR, CddaTileId.FUEL_GENERATOR, CddaTileId.CORRUGATED_STEEL, 2.0f, ToolType.PICKAXE, dropItemId = ItemId.ITEM_FUEL_GENERATOR, dropMin = 1, dropMax = 1, xpDrop = 3, colorRgb = 0xFFF59E0B.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.FUEL_GENERATOR, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.POWERED_WORKLIGHT, "Powered Worklight", CddaTileId.POWERED_WORKLIGHT, CddaTileId.POWERED_WORKLIGHT, CddaTileId.POWERED_WORKLIGHT, 0.8f, ToolType.PICKAXE, emissive = 1.0f, translucent = true, dropItemId = ItemId.ITEM_POWERED_WORKLIGHT, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFFE0F2FE.toInt(), sound = SoundKind.GLASS, renderStyle = RenderStyle.WORKLIGHT, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.POWERED_MINIFRIDGE, "Powered Minifridge", CddaTileId.CORRUGATED_STEEL, CddaTileId.POWERED_MINIFRIDGE, CddaTileId.CORRUGATED_STEEL, 1.6f, ToolType.PICKAXE, dropItemId = ItemId.ITEM_POWERED_MINIFRIDGE, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFFCBD5E1.toInt(), sound = SoundKind.ORE, frontTile = CddaTileId.POWERED_MINIFRIDGE, renderStyle = RenderStyle.MINIFRIDGE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CHARGING_STATION, "Charging Station", CddaTileId.CHARGING_STATION, CddaTileId.CHARGING_STATION, CddaTileId.CORRUGATED_STEEL, 1.4f, ToolType.PICKAXE, emissive = 0.50f, dropItemId = ItemId.ITEM_CHARGING_STATION, dropMin = 1, dropMax = 1, xpDrop = 2, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.CHARGING_STATION, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.AUTODOC_RIG, "Autodoc Rig", CddaTileId.AUTODOC_RIG, CddaTileId.AUTODOC_RIG, CddaTileId.CORRUGATED_STEEL, 2.2f, ToolType.PICKAXE, emissive = 0.65f, dropItemId = ItemId.ITEM_AUTODOC_RIG, dropMin = 1, dropMax = 1, xpDrop = 4, colorRgb = 0xFF34D399.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.AUTODOC_RIG, scope = ContentScope.CDDA))

        // v4 Preservation & Fire Debris (234..236)
        register(BlockDef(BlockId.RAIN_FUNNEL, "Rain Funnel", CddaTileId.RAIN_FUNNEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.CORRUGATED_STEEL, 1.0f, ToolType.PICKAXE, dropItemId = ItemId.ITEM_RAIN_FUNNEL, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.RAIN_FUNNEL, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SMOKING_RACK, "Smoking Rack", CddaTileId.SMOKING_RACK, CddaTileId.SMOKING_RACK, CddaTileId.BENCH_WOOD, 0.9f, ToolType.AXE, dropItemId = ItemId.ITEM_SMOKING_RACK, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF9C6D46.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.SMOKING_RACK, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.ASH_DEBRIS, "Ash Debris", CddaTileId.ASH_DEBRIS, CddaTileId.ASH_DEBRIS, CddaTileId.ASH_DEBRIS, 0.35f, ToolType.SHOVEL, translucent = true, solid = false, dropItemId = ItemId.COAL, dropMin = 1, dropMax = 1, xpDrop = 0, colorRgb = 0xFF475569.toInt(), sound = SoundKind.SAND, renderStyle = RenderStyle.CARPET, scope = ContentScope.CDDA))
        // v5 Field Butchery Station (237)
        register(BlockDef(BlockId.BUTCHER_RACK, "Butcher's Rack", CddaTileId.BUTCHER_RACK, CddaTileId.BUTCHER_RACK, CddaTileId.BENCH_WOOD, 0.95f, ToolType.AXE, dropItemId = ItemId.ITEM_BUTCHER_RACK, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF8C4A32.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.BUTCHER_RACK, scope = ContentScope.CDDA))

        // Smart Power-Grid Controls (238..241)
        register(BlockDef(BlockId.MASTER_SWITCH, "Master Grid Switch", CddaTileId.CHARGING_STATION, CddaTileId.CORRUGATED_STEEL, CddaTileId.REINFORCED_FRAME, 0.9f, ToolType.PICKAXE, emissive = 0.35f, dropItemId = ItemId.ITEM_MASTER_SWITCH, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF22D3EE.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.GRID_CONTROL, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.DARKNESS_SENSOR, "Darkness Sensor", CddaTileId.SOLAR_PANEL, CddaTileId.CORRUGATED_STEEL, CddaTileId.REINFORCED_FRAME, 0.8f, ToolType.PICKAXE, emissive = 0.30f, dropItemId = ItemId.ITEM_DARKNESS_SENSOR, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.GLASS, renderStyle = RenderStyle.GRID_CONTROL, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.MOTION_SENSOR, "Motion Sensor", CddaTileId.BATTERY_BANK, CddaTileId.CORRUGATED_STEEL, CddaTileId.REINFORCED_FRAME, 0.8f, ToolType.PICKAXE, emissive = 0.35f, dropItemId = ItemId.ITEM_MOTION_SENSOR, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFFF59E0B.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.GRID_CONTROL, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.TIMER_RELAY, "Timer Relay", CddaTileId.AUTODOC_RIG, CddaTileId.CORRUGATED_STEEL, CddaTileId.REINFORCED_FRAME, 0.85f, ToolType.PICKAXE, emissive = 0.30f, dropItemId = ItemId.ITEM_TIMER_RELAY, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF34D399.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.GRID_CONTROL, scope = ContentScope.CDDA))
        // Water fixtures & fuel infrastructure (242..246)
        register(BlockDef(BlockId.RAIN_PUDDLE, "Rain Puddle", CddaTileId.RAIN_PUDDLE, CddaTileId.RAIN_PUDDLE, CddaTileId.RAIN_PUDDLE, 0.1f, ToolType.NONE, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.GLASS, renderStyle = RenderStyle.RAIN_PUDDLE, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.TOILET, "Toilet", CddaTileId.TOILET_PORCELAIN, CddaTileId.TOILET_PORCELAIN, CddaTileId.TOILET_PORCELAIN, 1.1f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFFD8E2E9.toInt(), sound = SoundKind.STONE, renderStyle = RenderStyle.TOILET, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SINK, "Sink", CddaTileId.SINK_PORCELAIN, CddaTileId.SINK_PORCELAIN, CddaTileId.TOILET_PORCELAIN, 1.0f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFFD8E2E9.toInt(), sound = SoundKind.STONE, renderStyle = RenderStyle.SINK, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.FUEL_BARREL, "Fuel Barrel", CddaTileId.FUEL_BARREL_TOP, CddaTileId.FUEL_BARREL_SIDE, CddaTileId.FUEL_BARREL_TOP, 1.4f, ToolType.PICKAXE, dropItemId = ItemId.ITEM_FUEL_BARREL, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFFB91C1C.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.FUEL_BARREL, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.GAS_PUMP, "Gas Pump", CddaTileId.GAS_PUMP_FRONT, CddaTileId.GAS_PUMP_FRONT, CddaTileId.CORRUGATED_STEEL, 2.5f, ToolType.PICKAXE, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 4, xpDrop = 2, colorRgb = 0xFFDC2626.toInt(), sound = SoundKind.ORE, renderStyle = RenderStyle.GAS_PUMP, scope = ContentScope.CDDA))

        // Interior room furniture & warm ceiling lighting (247..254)
        register(BlockDef(BlockId.WOODEN_CHAIR, "Wooden Chair", CddaTileId.WOOD_FURNITURE_DARK, CddaTileId.WOOD_FURNITURE_DARK, CddaTileId.WOOD_FURNITURE_DARK, 0.55f, ToolType.AXE, translucent = true, dropItemId = ItemId.WOOD_PLANK, dropMin = 1, dropMax = 2, xpDrop = 1, colorRgb = 0xFF7D5333.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.CHAIR, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.SOFA_COUCH, "Sofa Couch", CddaTileId.SOFA_FABRIC, CddaTileId.SOFA_FABRIC, CddaTileId.WOOD_FURNITURE_DARK, 0.9f, ToolType.AXE, translucent = true, dropItemId = ItemId.CLOTH_RAG, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF5A6D7C.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.SOFA, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BED_FRAME, "Bed", CddaTileId.BED_QUILT, CddaTileId.WOOD_FURNITURE_DARK, CddaTileId.WOOD_FURNITURE_DARK, 0.95f, ToolType.AXE, translucent = true, dropItemId = ItemId.CLOTH_RAG, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF8C534E.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.BED_FRAME, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.KITCHEN_COUNTER, "Kitchen Counter", CddaTileId.COUNTER_TOP, CddaTileId.COUNTER_CABINET, CddaTileId.WOOD_FURNITURE_DARK, 1.0f, ToolType.AXE, translucent = true, dropItemId = ItemId.WOOD_PLANK, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFFD0CCC4.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.COUNTER, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.DRESSER_CABINET, "Dresser", CddaTileId.WOOD_FURNITURE_DARK, CddaTileId.DRESSER_FRONT, CddaTileId.WOOD_FURNITURE_DARK, 0.9f, ToolType.AXE, translucent = true, dropItemId = ItemId.WOOD_PLANK, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF6B472C.toInt(), sound = SoundKind.WOOD, frontTile = CddaTileId.DRESSER_FRONT, renderStyle = RenderStyle.DRESSER, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.BATHTUB, "Bathtub", CddaTileId.BATHTUB_PORCELAIN, CddaTileId.BATHTUB_PORCELAIN, CddaTileId.BATHTUB_PORCELAIN, 1.6f, ToolType.PICKAXE, translucent = true, dropItemId = ItemId.SCRAP_METAL, dropMin = 2, dropMax = 4, xpDrop = 1, colorRgb = 0xFFE2ECF0.toInt(), sound = SoundKind.STONE, renderStyle = RenderStyle.BATHTUB, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.OFFICE_DESK, "Office Desk", CddaTileId.DESK_TOP, CddaTileId.WOOD_FURNITURE_DARK, CddaTileId.WOOD_FURNITURE_DARK, 0.95f, ToolType.AXE, translucent = true, dropItemId = ItemId.WOOD_PLANK, dropMin = 2, dropMax = 3, xpDrop = 1, colorRgb = 0xFF6E513A.toInt(), sound = SoundKind.WOOD, renderStyle = RenderStyle.DESK, scope = ContentScope.CDDA))
        register(BlockDef(BlockId.CEILING_LAMP, "Ceiling Lamp", CddaTileId.CEILING_LAMP_GLOW, CddaTileId.CEILING_LAMP_GLOW, CddaTileId.CEILING_LAMP_GLOW, 0.45f, ToolType.PICKAXE, emissive = 0.92f, translucent = true, solid = false, dropItemId = ItemId.BROKEN_ELECTRONICS, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFFFFE4A8.toInt(), sound = SoundKind.GLASS, renderStyle = RenderStyle.CEILING_LAMP, scope = ContentScope.CDDA))
    }

    private fun register(def: BlockDef) {
        registerForMode(def)
    }

    /**
     * Registers [def] into the mode table(s) matching its [BlockDef.scope]:
     * - [ContentScope.SHARED] writes to both Classic and CDDA tables.
     * - [ContentScope.FANTASY] writes only to the Classic table (leaving that byte free in CDDA).
     * - [ContentScope.CDDA] writes only to the CDDA table (leaving byte 164..255 free in Classic).
     */
    fun registerForMode(def: BlockDef) {
        val idx = def.id.toInt() and 0xFF
        when (def.scope) {
            ContentScope.SHARED -> {
                classicDefs[idx] = def
                cddaDefs[idx] = def
            }
            ContentScope.FANTASY -> classicDefs[idx] = def
            ContentScope.CDDA -> cddaDefs[idx] = def
        }
    }

    /** Resolves [id] strictly inside [mode]'s block table (falling back to Air if absent in that mode). */
    fun get(id: Byte, mode: WorldMode): BlockDef {
        val idx = id.toInt() and 0xFF
        val table = tableFor(mode)
        return table[idx] ?: table[0]!!
    }

    /**
     * Resolves [id] in [activeMode]'s table first. If that byte slot is unoccupied in [activeMode]
     * (e.g. a cross-mode utility/test querying an ID registered only in the other mode), falls back
     * to the other mode's table. Once both modes define distinct blocks at the same byte, [activeMode]
     * always wins strictly.
     */
    fun get(id: Byte): BlockDef {
        val idx = id.toInt() and 0xFF
        val mode = activeMode
        val primary = tableFor(mode)
        return primary[idx] ?: otherTableFor(mode)[idx] ?: primary[0]!!
    }

    fun isSolid(id: Byte, mode: WorldMode): Boolean = id != BlockId.AIR && get(id, mode).solid

    fun isSolid(id: Byte): Boolean = id != BlockId.AIR && get(id).solid

    /** True for blocks players can aim at and mine directly (excludes air and fluids). */
    fun isTargetable(id: Byte): Boolean =
        id != BlockId.AIR && id != BlockId.WATER && id != BlockId.LAVA

    /** Only full non-translucent cubes occlude adjacent faces during chunk meshing. */
    fun isOpaque(id: Byte, mode: WorldMode): Boolean {
        if (id == BlockId.AIR || (mode == WorldMode.TIME_FREEZE_DEBUG && id == BlockId.MANHOLE_HATCH)) return false
        val d = get(id, mode)
        return !d.translucent && d.renderStyle == RenderStyle.CUBE
    }

    fun isOpaque(id: Byte): Boolean = isOpaque(id, activeMode)

    /** True for blocks that obstruct line of sight (including recessed closed window curtains). */
    fun blocksSight(id: Byte): Boolean =
        isOpaque(id) || (activeMode == WorldMode.TIME_FREEZE_DEBUG && id == BlockId.WINDOW_CURTAIN_CLOSED)

    /** True for full solid cubes that fences automatically connect horizontal rails into. */
    fun isFullCubeSolid(id: Byte): Boolean {
        if (id == BlockId.AIR) return false
        val d = get(id)
        return d.solid && d.renderStyle == RenderStyle.CUBE
    }

    fun getTileForFace(id: Byte, face: Int, blockState: Int = 0, mode: WorldMode = activeMode): Int {
        val d = get(id, mode)
        if (face == 2) return d.topTile    // +Y
        if (face == 3) return d.bottomTile // -Y
        if (d.frontTile == d.sideTile) return d.sideTile
        val frontFace = BlockOrientation.frontFaceIndex(BlockOrientation.facingFromState(blockState))
        return if (face == frontFace) d.frontTile else d.sideTile
    }

    /** True only when [id] is explicitly registered in [mode]'s block table. */
    fun isRegistered(id: Byte, mode: WorldMode): Boolean {
        val idx = id.toInt() and 0xFF
        return idx in 0..255 && tableFor(mode)[idx] != null
    }

    /** True when [id] is registered in either mode table (preserving full cross-mode audit checks). */
    fun isRegistered(id: Byte): Boolean {
        val idx = id.toInt() and 0xFF
        return idx in 0..BlockId.MAX_ID && (classicDefs[idx] != null || cddaDefs[idx] != null)
    }

    /** Lists all registered blocks available inside [mode]'s table, ordered by byte ID. */
    fun registeredIn(mode: WorldMode): List<BlockDef> = tableFor(mode).filterNotNull()

    /** Lists every unused single-byte block ID (1..255) available for expansion inside [mode]. */
    fun freeIdsIn(mode: WorldMode): List<Int> {
        val table = tableFor(mode)
        return (1..255).filter { table[it] == null }
    }

    internal fun clearSlot(id: Byte) {
        val idx = id.toInt() and 0xFF
        if (idx in 1..255) {
            classicDefs[idx] = null
            cddaDefs[idx] = null
        }
    }

    fun isFarmlandBlock(id: Byte): Boolean = id == BlockId.FARMLAND || id == BlockId.FARMLAND_WET

    fun isLeavesBlock(id: Byte): Boolean = when (id) {
        BlockId.OAK_LEAVES,
        BlockId.BIRCH_LEAVES,
        BlockId.SPRUCE_LEAVES,
        BlockId.JUNGLE_LEAVES,
        BlockId.MANGROVE_LEAVES,
        BlockId.ACACIA_LEAVES,
        BlockId.DARK_OAK_LEAVES,
        BlockId.CHERRY_LEAVES,
        BlockId.PALE_OAK_LEAVES -> true
        else -> false
    }

    fun isFlammableBlock(id: Byte): Boolean =
        isLogBlock(id) ||
            isPlankBlock(id) ||
            isLeavesBlock(id) ||
            id == BlockId.WOOL_WHITE ||
            id == BlockId.WOOL_CARPET ||
            id == BlockId.MOSS_CARPET ||
            id == BlockId.BAMBOO ||
            id == BlockId.SHORT_GRASS ||
            id == BlockId.FERN ||
            id == BlockId.POPPY ||
            id == BlockId.DANDELION ||
            id == BlockId.WHEAT_0 ||
            id == BlockId.WHEAT_1 ||
            id == BlockId.WHEAT_2 ||
            id == BlockId.WHEAT_3 ||
            id == BlockId.CROP_ROW ||
            id == BlockId.SWAMP_REEDS ||
            id == BlockId.BARN_PLANK ||
            id == BlockId.BRIDGE_DECK ||
            id == BlockId.DRYWALL ||
            id == BlockId.PLYWOOD_BARRICADE ||
            id == BlockId.WINDOW_CURTAIN_CLOSED ||
            id == BlockId.SUPPLY_CRATE ||
            id == BlockId.STORE_SHELF ||
            id == BlockId.PARK_BENCH ||
            id == BlockId.COMMERCIAL_AWNING ||
            id == BlockId.CANVAS_COT ||
            id == BlockId.STORAGE_CRATE ||
            id == BlockId.WOODEN_TABLE ||
            id == BlockId.WOODEN_CHAIR ||
            id == BlockId.SOFA_COUCH ||
            id == BlockId.BED_FRAME ||
            id == BlockId.KITCHEN_COUNTER ||
            id == BlockId.DRESSER_CABINET ||
            id == BlockId.OFFICE_DESK ||
            id == BlockId.CDDA_BOOKSHELF ||
            id == BlockId.IMPROVISED_WORKBENCH ||
            id == BlockId.WOOD_DOOR ||
            id == BlockId.REINFORCED_DOOR ||
            id == BlockId.BOOKSHELF ||
            id == BlockId.CHEST ||
            id == BlockId.FORAGE_BUSH_FULL ||
            id == BlockId.FORAGE_BUSH_BARE ||
            id == BlockId.WILD_GRASS_TUFT

    fun isSaplingBlock(id: Byte): Boolean = when (id) {
        BlockId.SAPLING_OAK,
        BlockId.SAPLING_BIRCH,
        BlockId.SAPLING_SPRUCE,
        BlockId.SAPLING_JUNGLE,
        BlockId.SAPLING_MANGROVE,
        BlockId.SAPLING_ACACIA,
        BlockId.SAPLING_DARK_OAK,
        BlockId.SAPLING_CHERRY,
        BlockId.SAPLING_PALE_OAK -> true
        else -> false
    }

    fun isLeafBlock(id: Byte): Boolean = when (id) {
        BlockId.OAK_LEAVES,
        BlockId.BIRCH_LEAVES,
        BlockId.SPRUCE_LEAVES,
        BlockId.JUNGLE_LEAVES,
        BlockId.MANGROVE_LEAVES,
        BlockId.ACACIA_LEAVES,
        BlockId.DARK_OAK_LEAVES,
        BlockId.CHERRY_LEAVES,
        BlockId.PALE_OAK_LEAVES -> true
        else -> false
    }

    fun isPlankBlock(id: Byte): Boolean = when (id) {
        BlockId.OAK_PLANKS,
        BlockId.BIRCH_PLANKS,
        BlockId.SPRUCE_PLANKS,
        BlockId.JUNGLE_PLANKS,
        BlockId.MANGROVE_PLANKS,
        BlockId.ACACIA_PLANKS,
        BlockId.DARK_OAK_PLANKS,
        BlockId.CHERRY_PLANKS,
        BlockId.PALE_OAK_PLANKS,
        BlockId.BAMBOO_PLANKS -> true
        else -> false
    }

    fun isPlankItem(itemId: Int): Boolean =
        itemId in 1..BlockId.MAX_ID && isPlankBlock(itemId.toByte())

    fun isStoneBlock(id: Byte): Boolean = when (id) {
        BlockId.COBBLESTONE,
        BlockId.STONE,
        BlockId.GRANITE,
        BlockId.DIORITE,
        BlockId.ANDESITE,
        BlockId.TUFF,
        BlockId.CALCITE,
        BlockId.DEEPSLATE,
        BlockId.COBBLED_DEEPSLATE -> true
        else -> false
    }

    fun isStoneItem(itemId: Int): Boolean =
        itemId in 1..BlockId.MAX_ID && isStoneBlock(itemId.toByte())

    fun isLogBlock(id: Byte): Boolean = when (id) {
        BlockId.OAK_LOG,
        BlockId.BIRCH_LOG,
        BlockId.SPRUCE_LOG,
        BlockId.JUNGLE_LOG,
        BlockId.MANGROVE_LOG,
        BlockId.ACACIA_LOG,
        BlockId.DARK_OAK_LOG,
        BlockId.CHERRY_LOG,
        BlockId.PALE_OAK_LOG -> true
        else -> false
    }

    fun isLogItem(itemId: Int): Boolean =
        itemId in 1..BlockId.MAX_ID && isLogBlock(itemId.toByte())

    fun leavesForLog(logId: Byte): Byte = when (logId) {
        BlockId.BIRCH_LOG -> BlockId.BIRCH_LEAVES
        BlockId.SPRUCE_LOG -> BlockId.SPRUCE_LEAVES
        BlockId.JUNGLE_LOG -> BlockId.JUNGLE_LEAVES
        BlockId.MANGROVE_LOG -> BlockId.MANGROVE_LEAVES
        BlockId.ACACIA_LOG -> BlockId.ACACIA_LEAVES
        BlockId.DARK_OAK_LOG -> BlockId.DARK_OAK_LEAVES
        BlockId.CHERRY_LOG -> BlockId.CHERRY_LEAVES
        BlockId.PALE_OAK_LOG -> BlockId.PALE_OAK_LEAVES
        else -> BlockId.OAK_LEAVES
    }

    fun saplingItemForLeaves(leafId: Byte): Int = when (leafId) {
        BlockId.BIRCH_LEAVES -> ItemId.SAPLING_BIRCH
        BlockId.SPRUCE_LEAVES -> ItemId.SAPLING_SPRUCE
        BlockId.JUNGLE_LEAVES -> ItemId.SAPLING_JUNGLE
        BlockId.MANGROVE_LEAVES -> ItemId.SAPLING_MANGROVE
        BlockId.ACACIA_LEAVES -> ItemId.SAPLING_ACACIA
        BlockId.DARK_OAK_LEAVES -> ItemId.SAPLING_DARK_OAK
        BlockId.CHERRY_LEAVES -> ItemId.SAPLING_CHERRY
        BlockId.PALE_OAK_LEAVES -> ItemId.SAPLING_PALE_OAK
        else -> ItemId.SAPLING_OAK
    }

    fun logForSapling(saplingId: Byte): Byte = when (saplingId) {
        BlockId.SAPLING_BIRCH -> BlockId.BIRCH_LOG
        BlockId.SAPLING_SPRUCE -> BlockId.SPRUCE_LOG
        BlockId.SAPLING_JUNGLE -> BlockId.JUNGLE_LOG
        BlockId.SAPLING_MANGROVE -> BlockId.MANGROVE_LOG
        BlockId.SAPLING_ACACIA -> BlockId.ACACIA_LOG
        BlockId.SAPLING_DARK_OAK -> BlockId.DARK_OAK_LOG
        BlockId.SAPLING_CHERRY -> BlockId.CHERRY_LOG
        BlockId.SAPLING_PALE_OAK -> BlockId.PALE_OAK_LOG
        else -> BlockId.OAK_LOG
    }

    fun saplingBlockForItem(itemId: Int): Byte? = when (itemId) {
        ItemId.SAPLING_OAK -> BlockId.SAPLING_OAK
        ItemId.SAPLING_BIRCH -> BlockId.SAPLING_BIRCH
        ItemId.SAPLING_SPRUCE -> BlockId.SAPLING_SPRUCE
        ItemId.SAPLING_JUNGLE -> BlockId.SAPLING_JUNGLE
        ItemId.SAPLING_MANGROVE -> BlockId.SAPLING_MANGROVE
        ItemId.SAPLING_ACACIA -> BlockId.SAPLING_ACACIA
        ItemId.SAPLING_DARK_OAK -> BlockId.SAPLING_DARK_OAK
        ItemId.SAPLING_CHERRY -> BlockId.SAPLING_CHERRY
        ItemId.SAPLING_PALE_OAK -> BlockId.SAPLING_PALE_OAK
        else -> null
    }

    fun treeHeightForLog(logId: Byte): Int = when (logId) {
        BlockId.SPRUCE_LOG -> 5
        BlockId.JUNGLE_LOG -> 6
        BlockId.MANGROVE_LOG -> 5
        BlockId.DARK_OAK_LOG -> 5
        BlockId.ACACIA_LOG -> 5
        BlockId.PALE_OAK_LOG -> 5
        else -> 4
    }

    /** Returns true for glass blocks that can be damaged and shattered by gunfire. */
    fun isGlassBlock(id: Byte): Boolean = when (id) {
        BlockId.CRACKED_GLASS,
        BlockId.VOID_GLASS,
        BlockId.SOLAR_GLASS -> true
        else -> false
    }

    /** Returns true for structural/architectural building blocks that leave rubble piles when blasted. */
    fun isBuildingBlock(id: Byte): Boolean = when (id) {
        BlockId.URBAN_BRICK,
        BlockId.DRYWALL,
        BlockId.CORRUGATED_STEEL,
        BlockId.CINDER_BLOCK,
        BlockId.PLYWOOD_BARRICADE,
        BlockId.CRACKED_GLASS,
        BlockId.INDUSTRIAL_FLOOR,
        BlockId.SIDEWALK,
        BlockId.COMMERCIAL_AWNING,
        BlockId.SCRAP_PANEL,
        BlockId.BARN_PLANK,
        BlockId.BRIDGE_DECK,
        BlockId.REINFORCED_FRAME,
        BlockId.REINFORCED_DOOR,
        BlockId.SANDBAG_WALL,
        BlockId.CHAINLINK_FENCE,
        BlockId.BRICK_BLOCK,
        BlockId.COBBLESTONE,
        BlockId.NETHER_BRICK,
        BlockId.OAK_PLANKS,
        BlockId.BIRCH_PLANKS,
        BlockId.SPRUCE_PLANKS,
        BlockId.JUNGLE_PLANKS,
        BlockId.MANGROVE_PLANKS,
        BlockId.BAMBOO_PLANKS,
        BlockId.ACACIA_PLANKS,
        BlockId.DARK_OAK_PLANKS,
        BlockId.CHERRY_PLANKS,
        BlockId.PALE_OAK_PLANKS,
        BlockId.VOID_GLASS,
        BlockId.SOLAR_GLASS -> true
        else -> false
    }
}
