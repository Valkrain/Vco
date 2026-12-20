package com.example.game.core

enum class ToolType {
    NONE, PICKAXE, AXE, SHOVEL, SWORD, SHEARS, HOE
}

enum class ToolTier(val level: Int, val label: String, val speedMult: Float, val durability: Int, val swordDmg: Float) {
    HAND(0, "Hand", 1.0f, 0, 2.0f),
    WOOD(1, "Wood", 2.2f, 64, 4.5f),
    STONE(2, "Stone", 3.6f, 132, 6.0f),
    IRON(3, "Iron", 5.2f, 250, 8.0f),
    DIAMOND(4, "Diamond", 7.6f, 520, 11.0f),
    VOID(5, "Void", 10.5f, 999, 15.0f),
}

enum class SoundKind {
    GRASS, WOOD, STONE, SAND, GLASS, ORE, CHEST, ALTAR
}

/** Fixed 16x16 grid indices inside the 256x256 procedural RGBA texture atlas (0..255). */
object TileId {
    const val GRASS_TOP = 0
    const val GRASS_SIDE = 1
    const val DIRT = 2
    const val OAK_LOG_TOP = 3
    const val OAK_LOG_SIDE = 4
    const val OAK_PLANKS = 5
    const val OAK_LEAVES = 6
    const val COBBLE = 7
    const val STONE = 8
    const val BIRCH_SIDE = 9
    const val BIRCH_TOP = 10
    const val GRANITE = 11
    const val GRAVEL = 12
    const val CLAY = 13
    const val WOOL_WHITE = 14
    const val COAL_ORE = 15

    const val IRON_ORE = 16
    const val GOLD_ORE = 17
    const val REDSTONE_ORE = 18
    const val LAPIS_ORE = 19
    const val DIAMOND_ORE = 20
    const val EMERALD_ORE = 21
    const val DEEPSLATE = 22
    const val GLOWSTONE = 23
    const val SAND = 24
    const val SANDSTONE = 25
    const val PRISMARINE = 26
    const val CORAL = 27
    const val MOSS = 28
    const val NETHERRACK = 29
    const val SOUL_SAND = 30
    const val NETHER_BRICK = 31

    const val QUARTZ_ORE = 32
    const val MAGMA = 33
    const val BASALT = 34
    const val OBSIDIAN = 35
    const val END_STONE = 36
    const val PURPUR = 37
    const val AMETHYST = 38
    const val VOID_GLASS = 39
    const val CHORUS_WOOD = 40
    const val ANCIENT_DEBRIS = 41
    const val STARSTONE = 42
    const val MYTHRIL_ORE = 43
    const val SOLAR_GLASS = 44
    const val RUNESTONE = 45
    const val VOID_CRYSTAL = 46
    const val ALTAR_TOP = 47

    const val ALTAR_SIDE = 48
    const val CHEST_TOP = 49
    const val CHEST_SIDE = 50
    const val CHEST_FRONT = 51
    const val BEDROCK = 52
    const val TORCH_BODY = 53
    const val WATER = 54
    const val CORE_FRAME = 55
    const val FORGE_ANVIL = 56
    const val FARMLAND = 57
    const val CROP_WHEAT = 58
    const val LANTERN = 59
    const val VOID_CORE_OVERLAY = 60

    // Crack stages 0..9 occupy slots 64..73
    const val CRACK_BASE = 64

    // Solid swatches for articulated player/boss/item geometry (80..95)
    const val SWATCH_WHITE = 80
    const val SWATCH_SKIN = 81
    const val SWATCH_TUNIC = 82
    const val SWATCH_PANTS = 83
    const val SWATCH_HAIR = 84
    const val SWATCH_WOOD = 85
    const val SWATCH_STONE = 86
    const val SWATCH_IRON = 87
    const val SWATCH_DIAMOND = 88
    const val SWATCH_VOID = 89
    const val SWATCH_MOSS = 90
    const val SWATCH_GOLD = 91
    const val SWATCH_FIRE = 92
    const val SWATCH_TIDE = 93
    const val SWATCH_SHADOW = 94
    const val SWATCH_GLOW_GREEN = 95

    // Classic One Block expansion tiles (96..127)
    const val SNOW = 96
    const val PACKED_ICE = 97
    const val SPRUCE_SIDE = 98
    const val SPRUCE_TOP = 99
    const val JUNGLE_SIDE = 100
    const val JUNGLE_TOP = 101
    const val BAMBOO = 102
    const val MUD = 103
    const val MANGROVE_SIDE = 104
    const val MANGROVE_TOP = 105
    const val SLIME_BLOCK = 106
    const val WATER_TILE = 107

    const val LAVA_TILE = 108
    const val WHEAT_0 = 109
    const val WHEAT_1 = 110
    const val WHEAT_2 = 111
    const val WHEAT_3 = 112
    const val SAPLING_OAK = 113
    const val SAPLING_SPRUCE = 114
    const val SAPLING_JUNGLE = 115
    const val PORTAL_FRAME = 116
    const val PORTAL_VORTEX = 117
    const val DRAGON_EGG = 118
    const val CRAFT_TABLE = 119

    const val FUR_COW = 120
    const val FUR_SHEEP = 121
    const val FUR_PIG = 122
    const val FUR_CHICKEN = 123
    const val FUR_PANDA = 124
    const val FUR_FROG = 125
    const val FUR_POLAR = 126
    const val DRAGON_SCALE = 127

    // Overworld natural block tiles (128..146)
    const val MYCELIUM_TOP = 128
    const val MYCELIUM_SIDE = 129
    const val PODZOL_TOP = 130
    const val PODZOL_SIDE = 131
    const val COARSE_DIRT = 132
    const val RED_SAND = 133
    const val COBBLED_DEEPSLATE = 134
    const val DIORITE = 135
    const val ANDESITE = 136
    const val TUFF = 137
    const val CALCITE = 138
    const val COPPER_ORE = 139
    const val ICE = 140
    const val BLUE_ICE = 141
    const val SHORT_GRASS = 142
    const val MELON_SIDE = 143
    const val PUMPKIN_SIDE = 144
    const val SCULK = 145
    const val DEAD_CORAL = 146
    const val AMETHYST_CLUSTER = 147
    const val MELON_TOP = 148
    const val PUMPKIN_TOP = 149
}

/** Persistent numeric block IDs stored inside chunk ByteArrays (0..127). */
object BlockId {
    const val AIR: Byte = 0
    const val GRASS: Byte = 1
    const val DIRT: Byte = 2
    const val OAK_LOG: Byte = 3
    const val OAK_PLANKS: Byte = 4
    const val OAK_LEAVES: Byte = 5
    const val COBBLESTONE: Byte = 6
    const val STONE: Byte = 7
    const val BIRCH_LOG: Byte = 8
    const val GRANITE: Byte = 9
    const val GRAVEL: Byte = 10
    const val CLAY: Byte = 11
    const val WOOL_WHITE: Byte = 12
    const val COAL_ORE: Byte = 13
    const val IRON_ORE: Byte = 14
    const val GOLD_ORE: Byte = 15
    const val REDSTONE_ORE: Byte = 16
    const val LAPIS_ORE: Byte = 17
    const val DIAMOND_ORE: Byte = 18
    const val EMERALD_ORE: Byte = 19
    const val DEEPSLATE: Byte = 20
    const val GLOWSTONE: Byte = 21
    const val SAND: Byte = 22
    const val SANDSTONE: Byte = 23
    const val PRISMARINE: Byte = 24
    const val CORAL: Byte = 25
    const val MOSS: Byte = 26
    const val NETHERRACK: Byte = 27
    const val SOUL_SAND: Byte = 28
    const val NETHER_BRICK: Byte = 29
    const val QUARTZ_ORE: Byte = 30
    const val MAGMA: Byte = 31
    const val BASALT: Byte = 32
    const val OBSIDIAN: Byte = 33
    const val END_STONE: Byte = 34
    const val PURPUR: Byte = 35
    const val AMETHYST: Byte = 36
    const val VOID_GLASS: Byte = 37
    const val CHORUS_WOOD: Byte = 38
    const val ANCIENT_DEBRIS: Byte = 39
    const val STARSTONE: Byte = 40
    const val MYTHRIL_ORE: Byte = 41
    const val SOLAR_GLASS: Byte = 42
    const val RUNESTONE: Byte = 43
    const val VOID_CRYSTAL: Byte = 44
    const val ALTAR_PEDESTAL: Byte = 45
    const val BONUS_CHEST: Byte = 46
    const val BEDROCK: Byte = 47
    const val LANTERN: Byte = 48
    const val FARMLAND: Byte = 49
    const val ANVIL: Byte = 50

    // Classic One Block expansion blocks (51..71)
    const val SNOW: Byte = 51
    const val PACKED_ICE: Byte = 52
    const val SPRUCE_LOG: Byte = 53
    const val JUNGLE_LOG: Byte = 54
    const val BAMBOO: Byte = 55
    const val MUD: Byte = 56
    const val MANGROVE_LOG: Byte = 57
    const val SLIME_BLOCK: Byte = 58
    const val WATER: Byte = 59
    const val LAVA: Byte = 60
    const val WHEAT_0: Byte = 61
    const val WHEAT_1: Byte = 62
    const val WHEAT_2: Byte = 63
    const val WHEAT_3: Byte = 64
    const val SAPLING_OAK: Byte = 65
    const val SAPLING_SPRUCE: Byte = 66
    const val SAPLING_JUNGLE: Byte = 67
    const val PORTAL_FRAME: Byte = 68
    const val PORTAL_VORTEX: Byte = 69
    const val DRAGON_EGG: Byte = 70
    const val CRAFT_TABLE: Byte = 71

    // Overworld natural blocks (72..89)
    const val MYCELIUM: Byte = 72
    const val PODZOL: Byte = 73
    const val COARSE_DIRT: Byte = 74
    const val RED_SAND: Byte = 75
    const val COBBLED_DEEPSLATE: Byte = 76
    const val DIORITE: Byte = 77
    const val ANDESITE: Byte = 78
    const val TUFF: Byte = 79
    const val CALCITE: Byte = 80
    const val COPPER_ORE: Byte = 81
    const val ICE: Byte = 82
    const val BLUE_ICE: Byte = 83
    const val SHORT_GRASS: Byte = 84
    const val MELON: Byte = 85
    const val PUMPKIN: Byte = 86
    const val SCULK: Byte = 87
    const val DEAD_CORAL: Byte = 88
    const val AMETHYST_CLUSTER: Byte = 89

    const val MAX_ID: Int = 89
}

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
    val dropItemId: Int = id.toInt(),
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
)

object BlockRegistry {
    private val defs = arrayOfNulls<BlockDef>(128)

    init {
        register(BlockDef(BlockId.AIR, "Air", 0, 0, 0, 0f, solid = false, translucent = true, dropItemId = 0))
        register(BlockDef(BlockId.GRASS, "Grass", TileId.GRASS_TOP, TileId.GRASS_SIDE, TileId.DIRT, 0.55f, ToolType.SHOVEL, dropItemId = BlockId.DIRT.toInt(), xpDrop = 2, colorRgb = 0xFF4F9A3F.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.DIRT, "Dirt", TileId.DIRT, TileId.DIRT, TileId.DIRT, 0.5f, ToolType.SHOVEL, xpDrop = 1, colorRgb = 0xFF7B5434.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.OAK_LOG, "Oak Log", TileId.OAK_LOG_TOP, TileId.OAK_LOG_SIDE, TileId.OAK_LOG_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF6B4C2E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.OAK_PLANKS, "Oak Planks", TileId.OAK_PLANKS, TileId.OAK_PLANKS, TileId.OAK_PLANKS, 0.75f, ToolType.AXE, xpDrop = 1, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.OAK_LEAVES, "Oak Leaves", TileId.OAK_LEAVES, TileId.OAK_LEAVES, TileId.OAK_LEAVES, 0.25f, ToolType.HOE, dropItemId = 0, dropMin = 0, dropMax = 0, xpDrop = 1, colorRgb = 0xFF3E7E2E.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.COBBLESTONE, "Cobble", TileId.COBBLE, TileId.COBBLE, TileId.COBBLE, 1.15f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF7D8288.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.STONE, "Stone", TileId.STONE, TileId.STONE, TileId.STONE, 1.2f, ToolType.PICKAXE, dropItemId = BlockId.COBBLESTONE.toInt(), xpDrop = 2, colorRgb = 0xFF8A9096.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.BIRCH_LOG, "Birch Log", TileId.BIRCH_TOP, TileId.BIRCH_SIDE, TileId.BIRCH_TOP, 0.85f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFFDAD5C8.toInt(), sound = SoundKind.WOOD))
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
        register(BlockDef(BlockId.ALTAR_PEDESTAL, "Boss Altar", TileId.ALTAR_TOP, TileId.ALTAR_SIDE, TileId.OBSIDIAN, 99f, ToolType.PICKAXE, emissive = 0.95f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFFA78BFA.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.BONUS_CHEST, "Loot Chest", TileId.CHEST_TOP, TileId.CHEST_SIDE, TileId.CHEST_TOP, 0.65f, ToolType.AXE, emissive = 0.45f, dropItemId = 0, xpDrop = 25, colorRgb = 0xFFFBBF24.toInt(), sound = SoundKind.CHEST))
        register(BlockDef(BlockId.BEDROCK, "Void Anchor", TileId.BEDROCK, TileId.BEDROCK, TileId.BEDROCK, 999f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF2B2F3A.toInt(), sound = SoundKind.STONE))
        register(BlockDef(BlockId.LANTERN, "Sky Lantern", TileId.LANTERN, TileId.LANTERN, TileId.LANTERN, 0.5f, ToolType.PICKAXE, emissive = 1.0f, xpDrop = 3, colorRgb = 0xFFFFD166.toInt(), sound = SoundKind.GLASS))
        register(BlockDef(BlockId.FARMLAND, "Rich Soil", TileId.FARMLAND, TileId.DIRT, TileId.DIRT, 0.55f, ToolType.SHOVEL, xpDrop = 2, colorRgb = 0xFF593A22.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.ANVIL, "Forge Anvil", TileId.FORGE_ANVIL, TileId.FORGE_ANVIL, TileId.DEEPSLATE, 2.5f, ToolType.PICKAXE, emissive = 0.1f, xpDrop = 5, colorRgb = 0xFF475569.toInt(), sound = SoundKind.ORE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))

        // Classic One Block expansion blocks (51..71)
        register(BlockDef(BlockId.SNOW, "Snow Block", TileId.SNOW, TileId.SNOW, TileId.SNOW, 0.35f, ToolType.SHOVEL, dropItemId = ItemId.SNOWBALL, dropMin = 4, dropMax = 4, xpDrop = 2, colorRgb = 0xFFF1F5F9.toInt(), sound = SoundKind.SAND, requiredTool = ToolType.SHOVEL, minToolTier = ToolTier.WOOD, silkTouchDropsSelf = true))
        register(BlockDef(BlockId.PACKED_ICE, "Packed Ice", TileId.PACKED_ICE, TileId.PACKED_ICE, TileId.PACKED_ICE, 0.8f, ToolType.PICKAXE, translucent = true, dropItemId = 0, xpDrop = 2, colorRgb = 0xFF7DD3FC.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true, noDropWithoutSilk = true))
        register(BlockDef(BlockId.SPRUCE_LOG, "Spruce Log", TileId.SPRUCE_TOP, TileId.SPRUCE_SIDE, TileId.SPRUCE_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF4A3321.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.JUNGLE_LOG, "Jungle Log", TileId.JUNGLE_TOP, TileId.JUNGLE_SIDE, TileId.JUNGLE_TOP, 0.9f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF6B5335.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.BAMBOO, "Bamboo", TileId.BAMBOO, TileId.BAMBOO, TileId.BAMBOO, 0.45f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFF65A30D.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.MUD, "Mud Block", TileId.MUD, TileId.MUD, TileId.MUD, 0.5f, ToolType.SHOVEL, xpDrop = 2, colorRgb = 0xFF3E3639.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.MANGROVE_LOG, "Mangrove", TileId.MANGROVE_TOP, TileId.MANGROVE_SIDE, TileId.MANGROVE_TOP, 0.95f, ToolType.AXE, xpDrop = 3, colorRgb = 0xFF6D2E32.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.SLIME_BLOCK, "Slime Block", TileId.SLIME_BLOCK, TileId.SLIME_BLOCK, TileId.SLIME_BLOCK, 0.25f, ToolType.NONE, translucent = true, emissive = 0.2f, xpDrop = 5, colorRgb = 0xFF4ADE80.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.WATER, "Water", TileId.WATER_TILE, TileId.WATER_TILE, TileId.WATER_TILE, 99f, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF38BDF8.toInt(), sound = SoundKind.GLASS))
        register(BlockDef(BlockId.LAVA, "Lava", TileId.LAVA_TILE, TileId.LAVA_TILE, TileId.LAVA_TILE, 99f, emissive = 1.0f, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFFFF6D1F.toInt(), sound = SoundKind.STONE))
        register(BlockDef(BlockId.WHEAT_0, "Wheat Sprout", TileId.WHEAT_0, TileId.WHEAT_0, TileId.WHEAT_0, 0.15f, solid = false, dropItemId = ItemId.WHEAT_SEEDS, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFF84CC16.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.WHEAT_1, "Wheat Shoot", TileId.WHEAT_1, TileId.WHEAT_1, TileId.WHEAT_1, 0.15f, solid = false, dropItemId = ItemId.WHEAT_SEEDS, dropMin = 1, dropMax = 1, xpDrop = 1, colorRgb = 0xFFA3E635.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.WHEAT_2, "Wheat Young", TileId.WHEAT_2, TileId.WHEAT_2, TileId.WHEAT_2, 0.15f, solid = false, dropItemId = ItemId.WHEAT_SEEDS, dropMin = 1, dropMax = 2, xpDrop = 2, colorRgb = 0xFFEAB308.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.WHEAT_3, "Ripe Wheat", TileId.WHEAT_3, TileId.WHEAT_3, TileId.WHEAT_3, 0.15f, solid = false, dropItemId = ItemId.WHEAT, dropMin = 1, dropMax = 2, xpDrop = 4, colorRgb = 0xFFFACC15.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.SAPLING_OAK, "Oak Sapling", TileId.SAPLING_OAK, TileId.SAPLING_OAK, TileId.SAPLING_OAK, 0.2f, solid = false, dropItemId = ItemId.SAPLING_OAK, xpDrop = 1, colorRgb = 0xFF4ADE80.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.SAPLING_SPRUCE, "Spruce Sapling", TileId.SAPLING_SPRUCE, TileId.SAPLING_SPRUCE, TileId.SAPLING_SPRUCE, 0.2f, solid = false, dropItemId = ItemId.SAPLING_SPRUCE, xpDrop = 1, colorRgb = 0xFF22C55E.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.SAPLING_JUNGLE, "Jungle Sapling", TileId.SAPLING_JUNGLE, TileId.SAPLING_JUNGLE, TileId.SAPLING_JUNGLE, 0.2f, solid = false, dropItemId = ItemId.SAPLING_JUNGLE, xpDrop = 1, colorRgb = 0xFF84CC16.toInt(), sound = SoundKind.GRASS))
        register(BlockDef(BlockId.PORTAL_FRAME, "End Frame", TileId.PORTAL_FRAME, TileId.PORTAL_FRAME, TileId.END_STONE, 99f, emissive = 0.55f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF14B8A6.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.PORTAL_VORTEX, "End Portal", TileId.PORTAL_VORTEX, TileId.PORTAL_VORTEX, TileId.PORTAL_VORTEX, 99f, emissive = 1.0f, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF9333EA.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.DRAGON_EGG, "Dragon Egg", TileId.DRAGON_EGG, TileId.DRAGON_EGG, TileId.DRAGON_EGG, 99f, emissive = 0.9f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFFC084FC.toInt(), sound = SoundKind.ALTAR))
        register(BlockDef(BlockId.CRAFT_TABLE, "Workbench", TileId.CRAFT_TABLE, TileId.OAK_PLANKS, TileId.OAK_PLANKS, 0.85f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD))

        // Overworld natural blocks (72..89)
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
        register(BlockDef(BlockId.SHORT_GRASS, "Short Grass", TileId.SHORT_GRASS, TileId.SHORT_GRASS, TileId.SHORT_GRASS, 0.1f, ToolType.SHEARS, translucent = true, solid = false, dropItemId = 0, xpDrop = 0, colorRgb = 0xFF65A30D.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, requiresShearsForSelf = true))
        register(BlockDef(BlockId.MELON, "Melon", TileId.MELON_TOP, TileId.MELON_SIDE, TileId.MELON_TOP, 0.75f, ToolType.AXE, dropItemId = ItemId.MELON_SLICE, dropMin = 3, dropMax = 7, xpDrop = 3, colorRgb = 0xFF65A30D.toInt(), sound = SoundKind.WOOD, silkTouchDropsSelf = true, fortuneAffected = true))
        register(BlockDef(BlockId.PUMPKIN, "Pumpkin", TileId.PUMPKIN_TOP, TileId.PUMPKIN_SIDE, TileId.PUMPKIN_TOP, 0.75f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFFEA7B1E.toInt(), sound = SoundKind.WOOD))
        register(BlockDef(BlockId.SCULK, "Sculk", TileId.SCULK, TileId.SCULK, TileId.SCULK, 0.45f, ToolType.HOE, emissive = 0.25f, dropItemId = 0, xpDrop = 8, colorRgb = 0xFF0E3A47.toInt(), sound = SoundKind.GRASS, silkTouchDropsSelf = true, noDropWithoutSilk = true))
        register(BlockDef(BlockId.DEAD_CORAL, "Dead Coral", TileId.DEAD_CORAL, TileId.DEAD_CORAL, TileId.DEAD_CORAL, 0.75f, ToolType.PICKAXE, xpDrop = 2, colorRgb = 0xFF8C8684.toInt(), sound = SoundKind.STONE, requiredTool = ToolType.PICKAXE, minToolTier = ToolTier.WOOD))
        register(BlockDef(BlockId.AMETHYST_CLUSTER, "Amethyst Bud", TileId.AMETHYST_CLUSTER, TileId.AMETHYST_CLUSTER, TileId.AMETHYST_CLUSTER, 1.1f, ToolType.PICKAXE, emissive = 0.85f, translucent = true, dropItemId = ItemId.AMETHYST_SHARD, dropMin = 4, dropMax = 4, xpDrop = 10, colorRgb = 0xFFC084FC.toInt(), sound = SoundKind.GLASS, silkTouchDropsSelf = true, fortuneAffected = true, wrongToolDropItemId = ItemId.AMETHYST_SHARD, wrongToolDropCount = 2))
    }

    private fun register(def: BlockDef) {
        defs[def.id.toInt()] = def
    }

    fun get(id: Byte): BlockDef = defs[id.toInt().coerceIn(0, 127)] ?: defs[0]!!

    fun isSolid(id: Byte): Boolean = id != BlockId.AIR && get(id).solid

    fun isOpaque(id: Byte): Boolean = id != BlockId.AIR && !get(id).translucent

    fun getTileForFace(id: Byte, face: Int): Int {
        val d = get(id)
        return when (face) {
            2 -> d.topTile    // +Y
            3 -> d.bottomTile // -Y
            else -> d.sideTile
        }
    }
}
