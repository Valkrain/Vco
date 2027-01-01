package com.example.game.core

enum class ToolType {
    NONE, PICKAXE, AXE, SHOVEL, SWORD, SHEARS, HOE
}

enum class ToolTier(val level: Int, val label: String, val speedMult: Float, val durability: Int, val swordDmg: Float) {
    HAND(0, "Hand", 1.0f, 0, 2.0f),
    WOOD(1, "Wood", 2.2f, 64, 4.5f),
    GOLD(1, "Gold", 10.0f, 36, 4.5f),
    STONE(2, "Stone", 3.6f, 132, 6.0f),
    COPPER(2, "Copper", 4.6f, 190, 6.5f),
    IRON(3, "Iron", 5.2f, 250, 8.0f),
    DIAMOND(4, "Diamond", 7.6f, 520, 11.0f),
    VOID(5, "Void", 10.5f, 999, 15.0f),
    DRAGON(6, "Dragon", 12.0f, 1500, 19.0f),
}

enum class SoundKind {
    GRASS, WOOD, STONE, SAND, GLASS, ORE, CHEST, ALTAR
}

enum class RenderStyle {
    CUBE, CROSS_QUAD, CARPET, SLAB, STAIRS, FENCE, TORCH, DOOR, SIGN, WALL_PANEL, WIRE, LEVER, COMPOSTER,
    COT, TABLE, STOVE, WORKBENCH, SPIKE_TRAP,
    TERMINAL, CURTAIN_WINDOW, SOLAR_PANEL, BATTERY_BANK, FUEL_GENERATOR, WORKLIGHT,
    MINIFRIDGE, CHARGING_STATION, AUTODOC_RIG, RAIN_FUNNEL, SMOKING_RACK, BUTCHER_RACK, GRID_CONTROL,
    RAIN_PUDDLE, TOILET, SINK, FUEL_BARREL, GAS_PUMP,
    CHAIR, SOFA, BED_FRAME, COUNTER, DRESSER, BATHTUB, DESK, CEILING_LAMP,
}

/** Fixed 16x16 grid indices inside the 1024x1024 procedural RGBA texture atlas (64x64 per tile, 0..255). */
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

    // Section 6: Smooth Basalt, Cactus, Sugar Cane & Flora (178..188)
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

    // Classic crafting & utility block tiles (189..207)
    const val TORCH = 189
    const val LADDER = 190
    const val SIGN = 191
    const val WOOD_DOOR = 192
    const val IRON_DOOR = 193
    const val STONE_SLAB_TOP = 194
    const val STONE_SLAB_SIDE = 195
    const val IRON_BLOCK = 196
    const val GOLD_BLOCK = 197
    const val DIAMOND_BLOCK = 198
    const val BOOKSHELF_SIDE = 199
    const val TNT_TOP = 200
    const val TNT_SIDE = 201
    const val TNT_BOTTOM = 202
    const val BRICK_BLOCK = 203
    // Slot 204 repurposed for scavenger weathered brass material tile (paintings use PAINTING_0..11)
    const val MAT_BRASS = 204
    const val JUKEBOX_TOP = 205
    const val JUKEBOX_SIDE = 206
    const val BROWN_MUSHROOM = 207

    // Interactive utility, painting pool & redstone tiles (208..229)
    const val PAINTING_0 = 208
    const val PAINTING_1 = 209
    const val PAINTING_2 = 210
    const val PAINTING_3 = 211
    const val PAINTING_4 = 212
    const val PAINTING_5 = 213
    const val PAINTING_6 = 214
    const val PAINTING_7 = 215
    const val PAINTING_8 = 216
    const val PAINTING_9 = 217
    const val PAINTING_10 = 218
    const val PAINTING_11 = 219
    const val CARVED_PUMPKIN_FRONT = 220
    const val JACK_O_LANTERN_FRONT = 221
    const val REDSTONE_WIRE_OFF = 222
    const val REDSTONE_WIRE_ON = 223
    const val REDSTONE_TORCH = 224
    const val LEVER_OFF = 225
    // Slot 226 repurposed for scavenger worn gunmetal steel material tile (unused LEVER_ON removed)
    const val MAT_WORN_STEEL = 226
    const val COPPER_BLOCK = 227
    const val TNT_FLASH = 228
    const val CRAFT_TABLE_SIDE = 229

    // Painted cel-shaded item, weapon, armor & gripping-hand material tiles (230..243)
    const val MAT_FORGED_IRON = 230
    const val MAT_BURNISHED_GOLD = 231
    const val MAT_DIAMOND_CRYSTAL = 232
    const val MAT_BRUSHED_COPPER = 233
    const val MAT_VOID_CRYSTAL = 234
    const val MAT_EMERALD_SHEEN = 235
    const val MAT_LEATHER_WRAP = 236
    const val MAT_TURNED_WOOD = 237
    const val MAT_SCULPTED_STONE = 238
    const val MAT_WOVEN_BURLAP = 239
    const val MAT_CEL_SKIN = 240
    const val MAT_TUNIC_CUFF = 241
    const val MAT_DRAGON_SHEEN = 242
    const val MAT_CRIMSON_LACQUER = 243

    // Dedicated detailed mob, dragon wing, and boss armor/hide tiles (244..251)
    const val FUR_DOLPHIN = 244
    const val FUR_PARROT = 245
    const val DRAGON_WING = 246
    const val BOSS_MOSS_HIDE = 247
    const val BOSS_IRON_PLATE = 248
    const val BOSS_TIDE_SCALE = 249
    const val BOSS_CINDER_CRUST = 250
    const val BOSS_VOID_CHITIN = 251

    // Composter bin & organic mulch tiles (252..254)
    const val COMPOSTER_SIDE = 252
    const val COMPOSTER_TOP = 253
    const val COMPOSTER_FILL = 254
    const val MAT_OLIVE_DRAB = 255

    const val COUNT = 256
}

/** Persistent numeric block IDs stored inside chunk ByteArrays (0..163, unsigned byte 0..255). */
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

    // Section 6: Smooth Basalt, Cactus, Sugar Cane, Carpets & Flora (126..137)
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

    // Classic crafting & utility blocks (138..156)
    const val CHEST: Byte = (138).toByte()
    const val LADDER: Byte = (139).toByte()
    const val SIGN: Byte = (140).toByte()
    const val FENCE: Byte = (141).toByte()
    const val WOOD_DOOR: Byte = (142).toByte()
    const val IRON_DOOR: Byte = (143).toByte()
    const val WOOD_STAIRS: Byte = (144).toByte()
    const val COBBLE_STAIRS: Byte = (145).toByte()
    const val STONE_SLAB: Byte = (146).toByte()
    const val IRON_BLOCK: Byte = (147).toByte()
    const val GOLD_BLOCK: Byte = (148).toByte()
    const val DIAMOND_BLOCK: Byte = (149).toByte()
    const val BOOKSHELF: Byte = (150).toByte()
    const val TNT: Byte = (151).toByte()
    const val BRICK_BLOCK: Byte = (152).toByte()
    const val PAINTING: Byte = (153).toByte()
    const val JUKEBOX: Byte = (154).toByte()
    const val TORCH: Byte = (155).toByte()
    const val BROWN_MUSHROOM: Byte = (156).toByte()

    // Biome carving, redstone & copper expansion (157..162)
    const val CARVED_PUMPKIN: Byte = (157).toByte()
    const val JACK_O_LANTERN: Byte = (158).toByte()
    const val REDSTONE_WIRE: Byte = (159).toByte()
    const val REDSTONE_TORCH: Byte = (160).toByte()
    const val LEVER: Byte = (161).toByte()
    const val COPPER_BLOCK: Byte = (162).toByte()
    const val COMPOSTER: Byte = (163).toByte()

    // CDDA urban blocks & lootable containers (164..183)
    const val ASPHALT: Byte = (164).toByte()
    const val ASPHALT_STRIPE: Byte = (165).toByte()
    const val SIDEWALK: Byte = (166).toByte()
    const val URBAN_BRICK: Byte = (167).toByte()
    const val DRYWALL: Byte = (168).toByte()
    const val CORRUGATED_STEEL: Byte = (169).toByte()
    const val CINDER_BLOCK: Byte = (170).toByte()
    const val PLYWOOD_BARRICADE: Byte = (171).toByte()
    const val CRACKED_GLASS: Byte = (172).toByte()
    const val INDUSTRIAL_FLOOR: Byte = (173).toByte()
    const val DEAD_TURF: Byte = (174).toByte()
    const val RUBBLE: Byte = (175).toByte()
    const val COMMERCIAL_AWNING: Byte = (176).toByte()
    const val CHAINLINK_FENCE: Byte = (177).toByte()
    const val SUPPLY_CRATE: Byte = (178).toByte()
    const val METAL_LOCKER: Byte = (179).toByte()
    const val STORE_SHELF: Byte = (180).toByte()
    const val TOOL_BIN: Byte = (181).toByte()
    const val PARK_BENCH: Byte = (182).toByte()
    const val SCRAP_PANEL: Byte = (183).toByte()

    // CDDA rural/wild biome blocks, bridges, and two-state forage bushes (184..193)
    const val FARM_LOAM: Byte = (184).toByte()
    const val CROP_ROW: Byte = (185).toByte()
    const val PASTURE_TURF: Byte = (186).toByte()
    const val SWAMP_MUD: Byte = (187).toByte()
    const val SWAMP_REEDS: Byte = (188).toByte()
    const val BARN_PLANK: Byte = (189).toByte()
    const val BRIDGE_DECK: Byte = (190).toByte()
    const val FORAGE_BUSH_FULL: Byte = (191).toByte()
    const val FORAGE_BUSH_BARE: Byte = (192).toByte()
    const val WILD_GRASS_TUFT: Byte = (193).toByte()

    // Phase 2A Devices & Mechanics blocks (194..196)
    const val SECURITY_SAFE: Byte = (194).toByte()
    const val REINFORCED_FRAME: Byte = (195).toByte()
    const val SNARE_TRAP: Byte = (196).toByte()

    // Phase 2B Food Handling campfire (197)
    const val CAMPFIRE: Byte = (197).toByte()

    // Phase 3 Computers terminal prop (198)
    const val COMPUTER_TERMINAL: Byte = (198).toByte()

    // Sprite rubble pile spawned when building blocks are destroyed by explosions (199)
    const val RUBBLE_PILE: Byte = (199).toByte()

    // CDDA player-constructed furniture & fortifications (200..209)
    const val CANVAS_COT: Byte = (200).toByte()
    const val STORAGE_CRATE: Byte = (201).toByte()
    const val WOODEN_TABLE: Byte = (202).toByte()
    const val WOOD_STOVE: Byte = (203).toByte()
    const val BUILT_LOCKER: Byte = (204).toByte()
    const val CDDA_BOOKSHELF: Byte = (205).toByte()
    const val IMPROVISED_WORKBENCH: Byte = (206).toByte()
    const val REINFORCED_DOOR: Byte = (207).toByte()
    const val SPIKE_TRAP: Byte = (208).toByte()
    const val SANDBAG_WALL: Byte = (209).toByte()

    // Subsurface Metro, Sewers, Bunkers, Labs & Utility Lights (210..220)
    const val CONCRETE_BRICK: Byte = (210).toByte()
    const val SUBWAY_RAIL: Byte = (211).toByte()
    const val THIRD_RAIL: Byte = (212).toByte()
    const val MANHOLE_HATCH: Byte = (213).toByte()
    const val EMERGENCY_LIGHT_RED: Byte = (214).toByte()
    const val LAB_FLUORESCENT: Byte = (215).toByte()
    const val CHEMICAL_SPILL: Byte = (216).toByte()
    const val MURKY_SLUDGE: Byte = (217).toByte()
    const val METAL_GRATE: Byte = (218).toByte()
    const val BUNKER_DOOR: Byte = (219).toByte()
    const val GLOWSTICK_TORCH: Byte = (220).toByte()
    const val WINDOW_CURTAIN_CLOSED: Byte = (221).toByte()

    // Tier 3B Traps, Reinforced Barricade, Power Grid & Autodoc (222..233)
    const val BEAR_TRAP: Byte = (222).toByte()
    const val NAILBOARD_TRAP: Byte = (223).toByte()
    const val CALTROPS: Byte = (224).toByte()
    const val TRIPWIRE_ALARM: Byte = (225).toByte()
    const val REINFORCED_BARRICADE: Byte = (226).toByte()
    const val SOLAR_PANEL: Byte = (227).toByte()
    const val BATTERY_BANK: Byte = (228).toByte()
    const val FUEL_GENERATOR: Byte = (229).toByte()
    const val POWERED_WORKLIGHT: Byte = (230).toByte()
    const val POWERED_MINIFRIDGE: Byte = (231).toByte()
    const val CHARGING_STATION: Byte = (232).toByte()
    const val AUTODOC_RIG: Byte = (233).toByte()

    // v4 Preservation & Fire Debris (234..236)
    const val RAIN_FUNNEL: Byte = (234).toByte()
    const val SMOKING_RACK: Byte = (235).toByte()
    const val ASH_DEBRIS: Byte = (236).toByte()

    // v5 Field Butchery Station (237)
    const val BUTCHER_RACK: Byte = (237).toByte()

    // Smart Power-Grid Controls (238..241)
    const val MASTER_SWITCH: Byte = (238).toByte()
    const val DARKNESS_SENSOR: Byte = (239).toByte()
    const val MOTION_SENSOR: Byte = (240).toByte()
    const val TIMER_RELAY: Byte = (241).toByte()

    // Water fixtures & fuel infrastructure (242..246)
    const val RAIN_PUDDLE: Byte = (242).toByte()
    const val TOILET: Byte = (243).toByte()
    const val SINK: Byte = (244).toByte()
    const val FUEL_BARREL: Byte = (245).toByte()
    const val GAS_PUMP: Byte = (246).toByte()

    // Interior furniture & warm room lighting (247..254; 255 kept reserved)
    const val WOODEN_CHAIR: Byte = (247).toByte()
    const val SOFA_COUCH: Byte = (248).toByte()
    const val BED_FRAME: Byte = (249).toByte()
    const val KITCHEN_COUNTER: Byte = (250).toByte()
    const val DRESSER_CABINET: Byte = (251).toByte()
    const val BATHTUB: Byte = (252).toByte()
    const val OFFICE_DESK: Byte = (253).toByte()
    const val CEILING_LAMP: Byte = (254).toByte()

    const val MAX_ID: Int = 254

    fun isCddaContainer(id: Byte): Boolean =
        id == SUPPLY_CRATE || id == METAL_LOCKER || id == STORE_SHELF || id == TOOL_BIN || id == SECURITY_SAFE

    fun isPlayerStorageBlock(id: Byte): Boolean =
        id == CHEST || id == STORAGE_CRATE || id == BUILT_LOCKER

    /** World loot containers that lazily roll contents once and remain intact as interactive storage. */
    fun isInteractiveWorldLootContainer(id: Byte): Boolean =
        id == SUPPLY_CRATE ||
            id == METAL_LOCKER ||
            id == STORE_SHELF ||
            id == TOOL_BIN ||
            id == SECURITY_SAFE ||
            id == CDDA_BOOKSHELF ||
            id == BOOKSHELF ||
            id == OFFICE_DESK ||
            id == DRESSER_CABINET ||
            id == KITCHEN_COUNTER ||
            id == WOODEN_TABLE

    fun storageCapacity(id: Byte): Int = when (id) {
        BUILT_LOCKER, METAL_LOCKER -> 27
        STORAGE_CRATE, SUPPLY_CRATE, STORE_SHELF, CHEST,
        CDDA_BOOKSHELF, BOOKSHELF, DRESSER_CABINET -> 18
        TOOL_BIN, SECURITY_SAFE, OFFICE_DESK, KITCHEN_COUNTER, WOODEN_TABLE -> 12
        else -> 0
    }

    fun isLockableContainer(id: Byte): Boolean =
        id == METAL_LOCKER || id == TOOL_BIN || id == SECURITY_SAFE

    fun isCddaTrap(id: Byte): Boolean =
        id == SNARE_TRAP || id == SPIKE_TRAP ||
            id == BEAR_TRAP || id == NAILBOARD_TRAP || id == CALTROPS || id == TRIPWIRE_ALARM

    fun isPowerGridBlock(id: Byte): Boolean = when (id) {
        SOLAR_PANEL,
        BATTERY_BANK,
        FUEL_GENERATOR,
        POWERED_WORKLIGHT,
        POWERED_MINIFRIDGE,
        CHARGING_STATION,
        AUTODOC_RIG,
        MASTER_SWITCH,
        DARKNESS_SENSOR,
        MOTION_SENSOR,
        TIMER_RELAY -> true
        else -> false
    }

    fun isSubsurfaceHazard(id: Byte): Boolean =
        id == THIRD_RAIL || id == CHEMICAL_SPILL || id == MURKY_SLUDGE

    fun isCddaFurniture(id: Byte): Boolean = when (id) {
        CANVAS_COT,
        STORAGE_CRATE,
        WOODEN_TABLE,
        WOOD_STOVE,
        BUILT_LOCKER,
        CDDA_BOOKSHELF,
        IMPROVISED_WORKBENCH,
        REINFORCED_DOOR,
        SPIKE_TRAP,
        SANDBAG_WALL,
        PLYWOOD_BARRICADE,
        SNARE_TRAP,
        BEAR_TRAP,
        NAILBOARD_TRAP,
        CALTROPS,
        TRIPWIRE_ALARM,
        REINFORCED_BARRICADE,
        SOLAR_PANEL,
        BATTERY_BANK,
        FUEL_GENERATOR,
        POWERED_WORKLIGHT,
        POWERED_MINIFRIDGE,
        CHARGING_STATION,
        AUTODOC_RIG -> true
        else -> false
    }

    fun isDoorBlock(id: Byte): Boolean =
        id == WOOD_DOOR || id == IRON_DOOR || id == REINFORCED_DOOR || id == BUNKER_DOOR

    fun isForageBush(id: Byte): Boolean =
        id == FORAGE_BUSH_FULL || id == FORAGE_BUSH_BARE

    fun isWaterFixture(id: Byte): Boolean =
        id == RAIN_PUDDLE || id == TOILET || id == SINK

    fun isFuelFixture(id: Byte): Boolean =
        id == FUEL_BARREL || id == GAS_PUMP || id == FUEL_GENERATOR
}

/**
 * Mode-separated block ID namespace for Classic / Forgiving / Traditional worlds.
 * Shares core IDs (0..163) with CDDA and reserves byte slots 164..255 (92 free IDs)
 * exclusively for future Classic/Fantasy blocks without colliding with CDDA slots.
 */
object ClassicBlockId {
    const val SHARED_CORE_MAX: Int = 163
    const val EXPANSION_START: Int = 164
    const val EXPANSION_MAX: Int = 255
    const val AIR: Byte = BlockId.AIR
    const val GRASS: Byte = BlockId.GRASS
    const val DIRT: Byte = BlockId.DIRT
    const val STONE: Byte = BlockId.STONE
    const val COMPOSTER: Byte = BlockId.COMPOSTER
}

/**
 * Mode-separated block ID namespace for Cataclysm (TIME_FREEZE_DEBUG) worlds.
 * Shares core terrain/utility IDs with Classic and owns mode-local byte slots 164..246
 * (leaving 247..255 free in addition to any unallocated Classic-only slots).
 */
object CddaBlockId {
    const val SHARED_CORE_MAX: Int = 163
    const val MODE_START: Int = 164
    const val CURRENT_MAX: Int = BlockId.MAX_ID
    const val EXPANSION_MAX: Int = 255
    const val AIR: Byte = BlockId.AIR
    const val ASPHALT: Byte = BlockId.ASPHALT
    const val SUPPLY_CRATE: Byte = BlockId.SUPPLY_CRATE
    const val RAIN_PUDDLE: Byte = BlockId.RAIN_PUDDLE
    const val TOILET: Byte = BlockId.TOILET
    const val SINK: Byte = BlockId.SINK
    const val FUEL_BARREL: Byte = BlockId.FUEL_BARREL
    const val GAS_PUMP: Byte = BlockId.GAS_PUMP
    const val WOODEN_CHAIR: Byte = BlockId.WOODEN_CHAIR
    const val SOFA_COUCH: Byte = BlockId.SOFA_COUCH
    const val BED_FRAME: Byte = BlockId.BED_FRAME
    const val KITCHEN_COUNTER: Byte = BlockId.KITCHEN_COUNTER
    const val DRESSER_CABINET: Byte = BlockId.DRESSER_CABINET
    const val BATHTUB: Byte = BlockId.BATHTUB
    const val OFFICE_DESK: Byte = BlockId.OFFICE_DESK
    const val CEILING_LAMP: Byte = BlockId.CEILING_LAMP
}
