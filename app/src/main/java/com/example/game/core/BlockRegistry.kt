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

enum class RenderStyle {
    CUBE, CROSS_QUAD, CARPET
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
    const val FARMLAND = 53
    const val LANTERN = 54
    const val VOID_CORE_OVERLAY = 55

    // Crack stages 0..9 occupy slots 56..65
    const val CRACK_BASE = 56

    // Solid swatches for articulated player/boss/item geometry (66..80)
    const val SWATCH_WHITE = 66
    const val SWATCH_SKIN = 67
    const val SWATCH_TUNIC = 68
    const val SWATCH_PANTS = 69
    const val SWATCH_HAIR = 70
    const val SWATCH_WOOD = 71
    const val SWATCH_STONE = 72
    const val SWATCH_IRON = 73
    const val SWATCH_DIAMOND = 74
    const val SWATCH_VOID = 75
    const val SWATCH_GOLD = 76
    const val SWATCH_FIRE = 77
    const val SWATCH_TIDE = 78
    const val SWATCH_SHADOW = 79
    const val SWATCH_GLOW_GREEN = 80

    // Classic One Block expansion tiles (81..112)
    const val SNOW = 81
    const val PACKED_ICE = 82
    const val SPRUCE_SIDE = 83
    const val SPRUCE_TOP = 84
    const val JUNGLE_SIDE = 85
    const val JUNGLE_TOP = 86
    const val BAMBOO = 87
    const val MUD = 88
    const val MANGROVE_SIDE = 89
    const val MANGROVE_TOP = 90
    const val SLIME_BLOCK = 91
    const val WATER_TILE = 92

    const val LAVA_TILE = 93
    const val WHEAT_0 = 94
    const val WHEAT_1 = 95
    const val WHEAT_2 = 96
    const val WHEAT_3 = 97
    const val SAPLING_OAK = 98
    const val SAPLING_SPRUCE = 99
    const val SAPLING_JUNGLE = 100
    const val PORTAL_FRAME = 101
    const val PORTAL_VORTEX = 102
    const val DRAGON_EGG = 103
    const val CRAFT_TABLE = 104

    const val FUR_COW = 105
    const val FUR_SHEEP = 106
    const val FUR_PIG = 107
    const val FUR_CHICKEN = 108
    const val FUR_PANDA = 109
    const val FUR_FROG = 110
    const val FUR_POLAR = 111
    const val DRAGON_SCALE = 112

    // Overworld natural block tiles (113..134)
    const val MYCELIUM_TOP = 113
    const val MYCELIUM_SIDE = 114
    const val PODZOL_TOP = 115
    const val PODZOL_SIDE = 116
    const val COARSE_DIRT = 117
    const val RED_SAND = 118
    const val COBBLED_DEEPSLATE = 119
    const val DIORITE = 120
    const val ANDESITE = 121
    const val TUFF = 122
    const val CALCITE = 123
    const val COPPER_ORE = 124
    const val ICE = 125
    const val BLUE_ICE = 126
    const val SHORT_GRASS = 127
    const val MELON_SIDE = 128
    const val PUMPKIN_SIDE = 129
    const val SCULK = 130
    const val DEAD_CORAL = 131
    const val AMETHYST_CLUSTER = 132
    const val MELON_TOP = 133
    const val PUMPKIN_TOP = 134

    // Full tree-set & bamboo plank tiles (135..145)
    const val BIRCH_PLANKS = 135
    const val BIRCH_LEAVES = 136
    const val SAPLING_BIRCH = 137
    const val SPRUCE_PLANKS = 138
    const val SPRUCE_LEAVES = 139
    const val JUNGLE_PLANKS = 140
    const val JUNGLE_LEAVES = 141
    const val MANGROVE_PLANKS = 142
    const val MANGROVE_LEAVES = 143
    const val SAPLING_MANGROVE = 144
    const val BAMBOO_PLANKS = 145

    // Furnace & Fire tiles (146..149)
    const val FURNACE_TOP = 146
    const val FURNACE_SIDE = 147
    const val FURNACE_FRONT = 148
    const val FIRE = 149

    // Section 6: 4 new tree families (150..169)
    const val ACACIA_TOP = 150
    const val ACACIA_SIDE = 151
    const val ACACIA_PLANKS = 152
    const val ACACIA_LEAVES = 153
    const val SAPLING_ACACIA = 154

    const val DARK_OAK_TOP = 155
    const val DARK_OAK_SIDE = 156
    const val DARK_OAK_PLANKS = 157
    const val DARK_OAK_LEAVES = 158
    const val SAPLING_DARK_OAK = 159

    const val CHERRY_TOP = 160
    const val CHERRY_SIDE = 161
    const val CHERRY_PLANKS = 162
    const val CHERRY_LEAVES = 163
    const val SAPLING_CHERRY = 164

    const val PALE_OAK_TOP = 165
    const val PALE_OAK_SIDE = 166
    const val PALE_OAK_PLANKS = 167
    const val PALE_OAK_LEAVES = 168
    const val SAPLING_PALE_OAK = 169

    // Section 6: Deepslate Ores (170..177)
    const val DEEPSLATE_COAL_ORE = 170
    const val DEEPSLATE_COPPER_ORE = 171
    const val DEEPSLATE_IRON_ORE = 172
    const val DEEPSLATE_GOLD_ORE = 173
    const val DEEPSLATE_REDSTONE_ORE = 174
    const val DEEPSLATE_LAPIS_ORE = 175
    const val DEEPSLATE_DIAMOND_ORE = 176
    const val DEEPSLATE_EMERALD_ORE = 177

    // Section 6: Smooth Basalt, Cactus, Sugar Cane & Flora (178..187)
    const val SMOOTH_BASALT = 178
    const val CACTUS_TOP = 179
    const val CACTUS_SIDE = 180
    const val SUGAR_CANE = 181
    const val FERN = 182
    const val POPPY = 183
    const val DANDELION = 184
    const val RED_MUSHROOM = 185
    const val SEAGRASS = 186
    const val KELP = 187
    const val FARMLAND_WET = 188

    const val COUNT = 189
}

/** Persistent numeric block IDs stored inside chunk ByteArrays (0..136, unsigned byte 0..255). */
object BlockId {
    const val AIR: Byte = 0

    // Terrain & core overworld (1..12)
    const val GRASS: Byte = 1
    const val DIRT: Byte = 2
    const val COARSE_DIRT: Byte = 3
    const val PODZOL: Byte = 4
    const val MYCELIUM: Byte = 5
    const val COBBLESTONE: Byte = 6
    const val STONE: Byte = 7
    const val GRANITE: Byte = 8
    const val DIORITE: Byte = 9
    const val ANDESITE: Byte = 10
    const val TUFF: Byte = 11
    const val CALCITE: Byte = 12

    // Tree families grouped by species: Log, Planks, Leaves, Sapling (13..32)
    const val OAK_LOG: Byte = 13
    const val OAK_PLANKS: Byte = 14
    const val OAK_LEAVES: Byte = 15
    const val SAPLING_OAK: Byte = 16

    const val BIRCH_LOG: Byte = 17
    const val BIRCH_PLANKS: Byte = 18
    const val BIRCH_LEAVES: Byte = 19
    const val SAPLING_BIRCH: Byte = 20

    const val SPRUCE_LOG: Byte = 21
    const val SPRUCE_PLANKS: Byte = 22
    const val SPRUCE_LEAVES: Byte = 23
    const val SAPLING_SPRUCE: Byte = 24

    const val JUNGLE_LOG: Byte = 25
    const val JUNGLE_PLANKS: Byte = 26
    const val JUNGLE_LEAVES: Byte = 27
    const val SAPLING_JUNGLE: Byte = 28

    const val MANGROVE_LOG: Byte = 29
    const val MANGROVE_PLANKS: Byte = 30
    const val MANGROVE_LEAVES: Byte = 31
    const val SAPLING_MANGROVE: Byte = 32

    // Soil, sediments, plants & crops (33..46)
    const val GRAVEL: Byte = 33
    const val CLAY: Byte = 34
    const val MUD: Byte = 35
    const val SAND: Byte = 36
    const val RED_SAND: Byte = 37
    const val SANDSTONE: Byte = 38
    const val MOSS: Byte = 39
    const val BAMBOO: Byte = 40
    const val BAMBOO_PLANKS: Byte = 41
    const val SHORT_GRASS: Byte = 42
    const val WHEAT_0: Byte = 43
    const val WHEAT_1: Byte = 44
    const val WHEAT_2: Byte = 45
    const val WHEAT_3: Byte = 46

    // Farm, utility & wool (47..54)
    const val WOOL_WHITE: Byte = 47
    const val MELON: Byte = 48
    const val PUMPKIN: Byte = 49
    const val SLIME_BLOCK: Byte = 50
    const val FARMLAND: Byte = 51
    const val CRAFT_TABLE: Byte = 52
    const val LANTERN: Byte = 53
    const val BONUS_CHEST: Byte = 54

    // Winter, ocean & fluids (55..64)
    const val SNOW: Byte = 55
    const val ICE: Byte = 56
    const val PACKED_ICE: Byte = 57
    const val BLUE_ICE: Byte = 58
    const val PRISMARINE: Byte = 59
    const val CORAL: Byte = 60
    const val DEAD_CORAL: Byte = 61
    const val WATER: Byte = 62
    const val LAVA: Byte = 63
    const val GLOWSTONE: Byte = 64

    // Ores & underground (65..75)
    const val COAL_ORE: Byte = 65
    const val COPPER_ORE: Byte = 66
    const val IRON_ORE: Byte = 67
    const val GOLD_ORE: Byte = 68
    const val REDSTONE_ORE: Byte = 69
    const val LAPIS_ORE: Byte = 70
    const val DIAMOND_ORE: Byte = 71
    const val EMERALD_ORE: Byte = 72
    const val DEEPSLATE: Byte = 73
    const val COBBLED_DEEPSLATE: Byte = 74
    const val SCULK: Byte = 75

    // Nether (76..82)
    const val NETHERRACK: Byte = 76
    const val SOUL_SAND: Byte = 77
    const val NETHER_BRICK: Byte = 78
    const val QUARTZ_ORE: Byte = 79
    const val MAGMA: Byte = 80
    const val BASALT: Byte = 81
    const val OBSIDIAN: Byte = 82

    // The End & Void (83..95)
    const val END_STONE: Byte = 83
    const val PURPUR: Byte = 84
    const val AMETHYST: Byte = 85
    const val AMETHYST_CLUSTER: Byte = 86
    const val VOID_GLASS: Byte = 87
    const val CHORUS_WOOD: Byte = 88
    const val ANCIENT_DEBRIS: Byte = 89
    const val STARSTONE: Byte = 90
    const val MYTHRIL_ORE: Byte = 91
    const val SOLAR_GLASS: Byte = 92
    const val RUNESTONE: Byte = 93
    const val VOID_CRYSTAL: Byte = 94
    const val DRAGON_EGG: Byte = 95

    // Protected structures (96..99)
    const val ALTAR_PEDESTAL: Byte = 96
    const val PORTAL_FRAME: Byte = 97
    const val PORTAL_VORTEX: Byte = 98
    const val BEDROCK: Byte = 99

    // Stations & environmental blocks (100..101)
    const val FURNACE: Byte = 100
    const val FIRE: Byte = 101

    // Section 6: 4 new tree families (102..117)
    const val ACACIA_LOG: Byte = 102
    const val ACACIA_PLANKS: Byte = 103
    const val ACACIA_LEAVES: Byte = 104
    const val SAPLING_ACACIA: Byte = 105

    const val DARK_OAK_LOG: Byte = 106
    const val DARK_OAK_PLANKS: Byte = 107
    const val DARK_OAK_LEAVES: Byte = 108
    const val SAPLING_DARK_OAK: Byte = 109

    const val CHERRY_LOG: Byte = 110
    const val CHERRY_PLANKS: Byte = 111
    const val CHERRY_LEAVES: Byte = 112
    const val SAPLING_CHERRY: Byte = 113

    const val PALE_OAK_LOG: Byte = 114
    const val PALE_OAK_PLANKS: Byte = 115
    const val PALE_OAK_LEAVES: Byte = 116
    const val SAPLING_PALE_OAK: Byte = 117

    // Section 6: Deepslate Ores (118..125)
    const val DEEPSLATE_COAL_ORE: Byte = 118
    const val DEEPSLATE_COPPER_ORE: Byte = 119
    const val DEEPSLATE_IRON_ORE: Byte = 120
    const val DEEPSLATE_GOLD_ORE: Byte = 121
    const val DEEPSLATE_REDSTONE_ORE: Byte = 122
    const val DEEPSLATE_LAPIS_ORE: Byte = 123
    const val DEEPSLATE_DIAMOND_ORE: Byte = 124
    const val DEEPSLATE_EMERALD_ORE: Byte = 125

    // Section 6: Smooth Basalt, Cactus, Sugar Cane, Carpets & Flora (126..136)
    const val SMOOTH_BASALT: Byte = 126
    const val CACTUS: Byte = 127
    const val SUGAR_CANE: Byte = (128).toByte()
    const val MOSS_CARPET: Byte = (129).toByte()
    const val WOOL_CARPET: Byte = (130).toByte()
    const val FERN: Byte = (131).toByte()
    const val POPPY: Byte = (132).toByte()
    const val DANDELION: Byte = (133).toByte()
    const val RED_MUSHROOM: Byte = (134).toByte()
    const val SEAGRASS: Byte = (135).toByte()
    const val KELP: Byte = (136).toByte()
    const val FARMLAND_WET: Byte = (137).toByte()

    const val MAX_ID: Int = 137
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
)

object BlockRegistry {
    private val defs = arrayOfNulls<BlockDef>(256)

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
        register(BlockDef(BlockId.ALTAR_PEDESTAL, "Boss Altar", TileId.ALTAR_TOP, TileId.ALTAR_SIDE, TileId.OBSIDIAN, 99f, ToolType.PICKAXE, emissive = 0.95f, dropItemId = 0, xpDrop = 0, colorRgb = 0xFFA78BFA.toInt(), sound = SoundKind.ALTAR))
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
        register(BlockDef(BlockId.CRAFT_TABLE, "Workbench", TileId.CRAFT_TABLE, TileId.OAK_PLANKS, TileId.OAK_PLANKS, 0.85f, ToolType.AXE, xpDrop = 2, colorRgb = 0xFFB0844E.toInt(), sound = SoundKind.WOOD))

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
        register(BlockDef(BlockId.FERN, "Fern", TileId.FERN, TileId.FERN, TileId.FERN, 0.1f, ToolType.SHEARS, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF4D8E34.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.POPPY, "Poppy", TileId.POPPY, TileId.POPPY, TileId.POPPY, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFDC2626.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.DANDELION, "Dandelion", TileId.DANDELION, TileId.DANDELION, TileId.DANDELION, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFFACC15.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.RED_MUSHROOM, "Red Mushroom", TileId.RED_MUSHROOM, TileId.RED_MUSHROOM, TileId.RED_MUSHROOM, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFFDC453E.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.SEAGRASS, "Seagrass", TileId.SEAGRASS, TileId.SEAGRASS, TileId.SEAGRASS, 0.1f, ToolType.SHEARS, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF2EA46E.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
        register(BlockDef(BlockId.KELP, "Kelp", TileId.KELP, TileId.KELP, TileId.KELP, 0.1f, translucent = true, solid = false, xpDrop = 0, colorRgb = 0xFF3E8E3E.toInt(), sound = SoundKind.GRASS, renderStyle = RenderStyle.CROSS_QUAD))
    }

    private fun register(def: BlockDef) {
        defs[def.id.toInt() and 0xFF] = def
    }

    fun get(id: Byte): BlockDef = defs[id.toInt() and 0xFF] ?: defs[0]!!

    fun isSolid(id: Byte): Boolean = id != BlockId.AIR && get(id).solid

    fun isOpaque(id: Byte): Boolean = id != BlockId.AIR && !get(id).translucent

    fun getTileForFace(id: Byte, face: Int): Int {
        val d = get(id)
        return when (face) {
            2 -> d.topTile    // +Y
            3 -> d.bottomTile // -Y
            4 -> d.frontTile  // +Z (South/front)
            else -> d.sideTile
        }
    }

    fun isRegistered(id: Byte): Boolean {
        val idx = id.toInt() and 0xFF
        return idx in 0..BlockId.MAX_ID && defs[idx] != null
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
            id == BlockId.WHEAT_3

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
}
