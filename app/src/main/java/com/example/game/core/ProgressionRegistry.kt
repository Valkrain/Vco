package com.example.game.core

import kotlin.random.Random

enum class AnimalKind(
    val displayName: String,
    val primaryTile: Int,
    val accentTile: Int,
    val scale: Float,
    val dropItemId: Int,
    val interactBonusItemId: Int,
    val isAquatic: Boolean = false,
) {
    COW("Cow", TileId.FUR_COW, TileId.SWATCH_SKIN, 1.0f, ItemId.RAW_BEEF, ItemId.MILK_BUCKET),
    SHEEP("Sheep", TileId.FUR_SHEEP, TileId.SWATCH_SKIN, 0.92f, BlockId.WOOL_WHITE.toInt(), BlockId.WOOL_WHITE.toInt()),
    CHICKEN("Chicken", TileId.FUR_CHICKEN, TileId.SWATCH_GOLD, 0.62f, ItemId.FEATHER, ItemId.WHEAT_SEEDS),
    PIG("Pig", TileId.FUR_PIG, TileId.SWATCH_SKIN, 0.88f, ItemId.RAW_PORK, ItemId.APPLE),
    POLAR_BEAR("Polar Bear", TileId.FUR_POLAR, TileId.FUR_POLAR, 1.18f, ItemId.LEATHER, ItemId.LEATHER),
    DOLPHIN("Dolphin", TileId.SWATCH_DIAMOND, TileId.SWATCH_WHITE, 0.92f, ItemId.LAPIS, ItemId.EMERALD, isAquatic = true),
    PARROT("Parrot", TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_FIRE, 0.55f, ItemId.FEATHER, ItemId.WHEAT_SEEDS),
    PANDA("Panda", TileId.FUR_PANDA, TileId.SWATCH_SHADOW, 1.12f, BlockId.BAMBOO.toInt(), BlockId.BAMBOO.toInt()),
    FROG("Frog", TileId.FUR_FROG, TileId.SWATCH_GOLD, 0.58f, ItemId.SLIMEBALL, ItemId.SLIMEBALL),
}

data class LootEntry(val blockId: Byte, val weight: Int)

data class PhaseDef(
    val index: Int,
    val name: String,
    val subtitle: String,
    val minBlocks: Int,
    val accentHex: Int,
    val lootTable: List<LootEntry>,
    val chestBonusChance: Float,
    val animalSpawnChance: Float,
    val animalPool: List<AnimalKind>,
)

enum class CraftTab(val label: String) {
    TOOLS("Tools"),
    COMBAT("Gear"),
    BLOCKS("Blocks"),
    ALTAR("Farm & Orbs"),
}

data class RecipeIngredient(
    val itemId: Int,
    val count: Int,
    val anyPlanks: Boolean = false,
    val anyStone: Boolean = false,
)

data class FurnaceRecipe(
    val id: String,
    val inputItemId: Int,
    val outputItemId: Int,
    val cookSeconds: Float = 4.0f,
    val xpReward: Int = 3,
)

data class ChestLootEntry(val itemId: Int, val minCount: Int, val maxCount: Int, val chance: Float)

data class CraftRecipe(
    val id: String,
    val tab: CraftTab,
    val outputItemId: Int,
    val outputCount: Int,
    val ingredients: List<RecipeIngredient>,
)

data class IslandUpgradeDef(
    val tier: Int,
    val name: String,
    val description: String,
    val costs: List<RecipeIngredient>,
)

enum class BossAttackKind { SLAM, CHARGE, VOLLEY, FLAME_RING, TELEPORT_BARRAGE }

data class BossDef(
    val id: Int,
    val name: String,
    val title: String,
    val orbItemId: Int,
    val unlockPhase: Int,
    val maxHp: Float,
    val damage: Float,
    val moveSpeed: Float,
    val scale: Float,
    val primaryTile: Int,
    val accentTile: Int,
    val bodyColor: Int,
    val accentColor: Int,
    val attackKind: BossAttackKind,
    val rewardXp: Int,
    val rewardItems: List<RecipeIngredient>,
)

object ProgressionRegistry {
    const val END_PHASE_INDEX = 7
    const val END_PORTAL_REQUIRED_EYES = 6

    /** Classic 8-Biome One Block Challenge with authentic 150-500 break quotas (2,350 total). */
    val phases: List<PhaseDef> = listOf(
        PhaseDef(
            index = 0, name = "Plains", subtitle = "Wood, Soil & Animals",
            minBlocks = 0, accentHex = 0xFF4ADE80.toInt(), chestBonusChance = 0.055f,
            animalSpawnChance = 0.065f,
            animalPool = listOf(AnimalKind.COW, AnimalKind.SHEEP, AnimalKind.CHICKEN, AnimalKind.PIG),
            lootTable = listOf(
                LootEntry(BlockId.GRASS, 22),
                LootEntry(BlockId.DIRT, 18),
                LootEntry(BlockId.COARSE_DIRT, 6),
                LootEntry(BlockId.OAK_LOG, 20),
                LootEntry(BlockId.OAK_LEAVES, 10),
                LootEntry(BlockId.BIRCH_LOG, 12),
                LootEntry(BlockId.BIRCH_LEAVES, 6),
                LootEntry(BlockId.CHERRY_LOG, 10),
                LootEntry(BlockId.CHERRY_LEAVES, 5),
                LootEntry(BlockId.ACACIA_LOG, 10),
                LootEntry(BlockId.ACACIA_LEAVES, 5),
                LootEntry(BlockId.CLAY, 8),
                LootEntry(BlockId.PUMPKIN, 5),
                LootEntry(BlockId.WOOL_WHITE, 7),
                LootEntry(BlockId.COBBLESTONE, 8),
            ),
        ),
        PhaseDef(
            index = 1, name = "Underground", subtitle = "Stone & Ore Veins",
            minBlocks = 150, accentHex = 0xFF94A3B8.toInt(), chestBonusChance = 0.06f,
            animalSpawnChance = 0.01f,
            animalPool = listOf(AnimalKind.PIG),
            lootTable = listOf(
                LootEntry(BlockId.STONE, 18),
                LootEntry(BlockId.COBBLESTONE, 14),
                LootEntry(BlockId.DIORITE, 6),
                LootEntry(BlockId.ANDESITE, 6),
                LootEntry(BlockId.TUFF, 5),
                LootEntry(BlockId.COAL_ORE, 14),
                LootEntry(BlockId.COPPER_ORE, 12),
                LootEntry(BlockId.IRON_ORE, 14),
                LootEntry(BlockId.GOLD_ORE, 7),
                LootEntry(BlockId.REDSTONE_ORE, 7),
                LootEntry(BlockId.LAPIS_ORE, 6),
                LootEntry(BlockId.DEEPSLATE, 8),
                LootEntry(BlockId.DEEPSLATE_COAL_ORE, 6),
                LootEntry(BlockId.DEEPSLATE_COPPER_ORE, 6),
                LootEntry(BlockId.DEEPSLATE_IRON_ORE, 6),
                LootEntry(BlockId.DEEPSLATE_GOLD_ORE, 4),
                LootEntry(BlockId.DEEPSLATE_REDSTONE_ORE, 4),
                LootEntry(BlockId.DEEPSLATE_LAPIS_ORE, 4),
                LootEntry(BlockId.DEEPSLATE_DIAMOND_ORE, 2),
                LootEntry(BlockId.DEEPSLATE_EMERALD_ORE, 2),
                LootEntry(BlockId.GRAVEL, 8),
                LootEntry(BlockId.DIAMOND_ORE, 4),
                LootEntry(BlockId.SCULK, 3),
            ),
        ),
        PhaseDef(
            index = 2, name = "Winter", subtitle = "Snow, Ice & Spruce",
            minBlocks = 350, accentHex = 0xFF7DD3FC.toInt(), chestBonusChance = 0.065f,
            animalSpawnChance = 0.055f,
            animalPool = listOf(AnimalKind.POLAR_BEAR, AnimalKind.SHEEP),
            lootTable = listOf(
                LootEntry(BlockId.SNOW, 22),
                LootEntry(BlockId.ICE, 12),
                LootEntry(BlockId.PACKED_ICE, 12),
                LootEntry(BlockId.BLUE_ICE, 6),
                LootEntry(BlockId.PODZOL, 8),
                LootEntry(BlockId.SPRUCE_LOG, 18),
                LootEntry(BlockId.SPRUCE_LEAVES, 8),
                LootEntry(BlockId.PALE_OAK_LOG, 12),
                LootEntry(BlockId.PALE_OAK_LEAVES, 6),
                LootEntry(BlockId.GRANITE, 8),
                LootEntry(BlockId.COAL_ORE, 8),
                LootEntry(BlockId.IRON_ORE, 10),
                LootEntry(BlockId.LAPIS_ORE, 6),
            ),
        ),
        PhaseDef(
            index = 3, name = "Ocean", subtitle = "Sand, Coral & Prismarine",
            minBlocks = 550, accentHex = 0xFF2DD4BF.toInt(), chestBonusChance = 0.07f,
            animalSpawnChance = 0.045f,
            animalPool = listOf(AnimalKind.DOLPHIN),
            lootTable = listOf(
                LootEntry(BlockId.SAND, 16),
                LootEntry(BlockId.RED_SAND, 8),
                LootEntry(BlockId.SANDSTONE, 14),
                LootEntry(BlockId.CALCITE, 6),
                LootEntry(BlockId.PRISMARINE, 18),
                LootEntry(BlockId.CORAL, 14),
                LootEntry(BlockId.CLAY, 10),
                LootEntry(BlockId.EMERALD_ORE, 7),
                LootEntry(BlockId.GLOWSTONE, 6),
                LootEntry(BlockId.DIAMOND_ORE, 5),
                LootEntry(BlockId.AMETHYST_CLUSTER, 5),
            ),
        ),
        PhaseDef(
            index = 4, name = "Jungle", subtitle = "Bamboo, Moss & Canopy",
            minBlocks = 800, accentHex = 0xFF84CC16.toInt(), chestBonusChance = 0.075f,
            animalSpawnChance = 0.06f,
            animalPool = listOf(AnimalKind.PARROT, AnimalKind.PANDA, AnimalKind.CHICKEN),
            lootTable = listOf(
                LootEntry(BlockId.JUNGLE_LOG, 20),
                LootEntry(BlockId.JUNGLE_LEAVES, 10),
                LootEntry(BlockId.BAMBOO, 16),
                LootEntry(BlockId.MOSS, 16),
                LootEntry(BlockId.MELON, 10),
                LootEntry(BlockId.MYCELIUM, 6),
                LootEntry(BlockId.DIRT, 8),
                LootEntry(BlockId.CLAY, 8),
                LootEntry(BlockId.EMERALD_ORE, 8),
                LootEntry(BlockId.GOLD_ORE, 6),
            ),
        ),
        PhaseDef(
            index = 5, name = "Swamp", subtitle = "Mud, Mangrove & Slime",
            minBlocks = 1100, accentHex = 0xFF4ADE80.toInt(), chestBonusChance = 0.08f,
            animalSpawnChance = 0.055f,
            animalPool = listOf(AnimalKind.FROG, AnimalKind.PIG),
            lootTable = listOf(
                LootEntry(BlockId.MUD, 22),
                LootEntry(BlockId.MANGROVE_LOG, 20),
                LootEntry(BlockId.MANGROVE_LEAVES, 8),
                LootEntry(BlockId.DARK_OAK_LOG, 14),
                LootEntry(BlockId.DARK_OAK_LEAVES, 7),
                LootEntry(BlockId.SLIME_BLOCK, 14),
                LootEntry(BlockId.CLAY, 12),
                LootEntry(BlockId.MOSS, 12),
                LootEntry(BlockId.GLOWSTONE, 10),
                LootEntry(BlockId.COAL_ORE, 8),
                LootEntry(BlockId.REDSTONE_ORE, 8),
            ),
        ),
        PhaseDef(
            index = 6, name = "Nether", subtitle = "Quartz, Magma & Obsidian",
            minBlocks = 1400, accentHex = 0xFFFB7185.toInt(), chestBonusChance = 0.085f,
            animalSpawnChance = 0.0f,
            animalPool = emptyList(),
            lootTable = listOf(
                LootEntry(BlockId.NETHERRACK, 20),
                LootEntry(BlockId.SOUL_SAND, 12),
                LootEntry(BlockId.NETHER_BRICK, 16),
                LootEntry(BlockId.QUARTZ_ORE, 16),
                LootEntry(BlockId.MAGMA, 12),
                LootEntry(BlockId.BASALT, 12),
                LootEntry(BlockId.OBSIDIAN, 10),
                LootEntry(BlockId.GOLD_ORE, 8),
                LootEntry(BlockId.ANCIENT_DEBRIS, 5),
            ),
        ),
        PhaseDef(
            index = 7, name = "The End", subtitle = "End Portal & Dragon Era",
            minBlocks = 1850, accentHex = 0xFFA78BFA.toInt(), chestBonusChance = 0.10f,
            animalSpawnChance = 0.0f,
            animalPool = emptyList(),
            lootTable = listOf(
                LootEntry(BlockId.END_STONE, 22),
                LootEntry(BlockId.PURPUR, 16),
                LootEntry(BlockId.AMETHYST, 14),
                LootEntry(BlockId.VOID_GLASS, 10),
                LootEntry(BlockId.CHORUS_WOOD, 10),
                LootEntry(BlockId.STARSTONE, 10),
                LootEntry(BlockId.MYTHRIL_ORE, 10),
                LootEntry(BlockId.VOID_CRYSTAL, 10),
                LootEntry(BlockId.RUNESTONE, 8),
            ),
        ),
    )

    fun phaseForBlocks(blocksMined: Int): PhaseDef {
        var result = phases.first()
        for (p in phases) {
            if (blocksMined >= p.minBlocks) result = p
        }
        return result
    }

    fun nextPhase(currentIndex: Int): PhaseDef? = phases.getOrNull(currentIndex + 1)

    fun rollCoreBlock(phaseIndex: Int, rng: Random = Random.Default): Byte {
        val phase = phases[phaseIndex.coerceIn(0, phases.lastIndex)]
        if (rng.nextFloat() < phase.chestBonusChance) return BlockId.BONUS_CHEST
        val solidEntries = phase.lootTable.filter { BlockRegistry.isSolid(it.blockId) }
        if (solidEntries.isEmpty()) return BlockId.GRASS
        val total = solidEntries.sumOf { it.weight }
        var pick = rng.nextInt(total)
        for (entry in solidEntries) {
            pick -= entry.weight
            if (pick < 0) return entry.blockId
        }
        return solidEntries.first().blockId
    }

    fun rollAnimalSpawn(phaseIndex: Int, rng: Random = Random.Default): AnimalKind? {
        val phase = phases[phaseIndex.coerceIn(0, phases.lastIndex)]
        if (phase.animalPool.isEmpty()) return null
        return if (rng.nextFloat() < phase.animalSpawnChance) {
            phase.animalPool[rng.nextInt(phase.animalPool.size)]
        } else null
    }

    /** Probabilistic per-biome bonus chest tables — no guaranteed specific items. */
    fun chestLootTableForPhase(phaseIndex: Int): List<ChestLootEntry> {
        val dustMax = 1 + phaseIndex.coerceIn(0, 7) / 2
        val shared = listOf(
            ChestLootEntry(ItemId.APPLE, 2, 3, 0.55f),
            ChestLootEntry(ItemId.RELIC_DUST, 1, dustMax, 0.45f),
            ChestLootEntry(ItemId.BONE_MEAL, 2, 4, 0.40f),
        )
        val biome = when (phaseIndex) {
            0 -> listOf( // Plains
                ChestLootEntry(ItemId.SAPLING_OAK, 1, 2, 0.55f),
                ChestLootEntry(ItemId.SAPLING_BIRCH, 1, 2, 0.45f),
                ChestLootEntry(ItemId.WHEAT_SEEDS, 2, 4, 0.60f),
                ChestLootEntry(ItemId.BUCKET_WATER, 1, 1, 0.35f),
                ChestLootEntry(BlockId.OAK_PLANKS.toInt(), 4, 8, 0.65f),
            )
            1 -> listOf( // Underground
                ChestLootEntry(ItemId.BUCKET_LAVA, 1, 1, 0.35f),
                ChestLootEntry(ItemId.IRON_INGOT, 3, 6, 0.55f),
                ChestLootEntry(ItemId.COAL, 4, 6, 0.65f),
                ChestLootEntry(ItemId.WHEAT_SEEDS, 2, 4, 0.40f),
            )
            2 -> listOf( // Winter
                ChestLootEntry(ItemId.SAPLING_SPRUCE, 1, 2, 0.50f),
                ChestLootEntry(ItemId.IRON_INGOT, 3, 6, 0.50f),
                ChestLootEntry(ItemId.BUCKET_WATER, 1, 1, 0.40f),
                ChestLootEntry(ItemId.BREAD, 2, 3, 0.55f),
            )
            3 -> listOf( // Ocean
                ChestLootEntry(ItemId.EMERALD, 2, 4, 0.50f),
                ChestLootEntry(ItemId.DIAMOND, 1, 2, 0.30f),
                ChestLootEntry(ItemId.BUCKET_WATER, 1, 1, 0.45f),
                ChestLootEntry(ItemId.GOLDEN_APPLE, 1, 1, 0.30f),
                ChestLootEntry(BlockId.CACTUS.toInt() and 0xFF, 2, 4, 0.45f),
            )
            4 -> listOf( // Jungle
                ChestLootEntry(ItemId.SAPLING_JUNGLE, 1, 2, 0.50f),
                ChestLootEntry(BlockId.BAMBOO.toInt(), 4, 8, 0.65f),
                ChestLootEntry(ItemId.EMERALD, 2, 4, 0.45f),
                ChestLootEntry(ItemId.GOLDEN_APPLE, 1, 1, 0.30f),
                ChestLootEntry(BlockId.SUGAR_CANE.toInt() and 0xFF, 2, 4, 0.45f),
            )
            5 -> listOf( // Swamp
                ChestLootEntry(ItemId.SAPLING_MANGROVE, 1, 2, 0.50f),
                ChestLootEntry(ItemId.SLIMEBALL, 3, 6, 0.60f),
                ChestLootEntry(ItemId.VOID_ELIXIR, 1, 1, 0.25f),
                ChestLootEntry(ItemId.BONE_MEAL, 2, 4, 0.45f),
                ChestLootEntry(ItemId.GOLD_INGOT, 2, 4, 0.50f),
                ChestLootEntry(BlockId.SUGAR_CANE.toInt() and 0xFF, 2, 4, 0.45f),
            )
            6 -> listOf( // Nether
                ChestLootEntry(ItemId.BUCKET_LAVA, 1, 1, 0.45f),
                ChestLootEntry(ItemId.QUARTZ, 4, 6, 0.60f),
                ChestLootEntry(ItemId.ENDER_EYE, 1, 1, 0.25f),
                ChestLootEntry(ItemId.GOLDEN_APPLE, 1, 2, 0.35f),
            )
            else -> listOf( // The End
                ChestLootEntry(ItemId.ENDER_EYE, 1, 2, 0.35f),
                ChestLootEntry(ItemId.VOID_SHARD, 2, 3, 0.50f),
                ChestLootEntry(ItemId.MYTHRIL_INGOT, 2, 3, 0.40f),
                ChestLootEntry(ItemId.VOID_ELIXIR, 1, 1, 0.30f),
            )
        }
        return shared + biome
    }

    /** Rolls bonus chest loot probabilistically, with a random fallback pick only if every roll misses. */
    fun rollChestLoot(phaseIndex: Int, rng: Random = Random.Default): List<RecipeIngredient> {
        val table = chestLootTableForPhase(phaseIndex)
        val out = mutableListOf<RecipeIngredient>()
        for (entry in table) {
            if (rng.nextFloat() < entry.chance) {
                val count = if (entry.maxCount > entry.minCount) {
                    entry.minCount + rng.nextInt(entry.maxCount - entry.minCount + 1)
                } else entry.minCount
                out.add(RecipeIngredient(entry.itemId, count))
            }
        }
        if (out.isEmpty()) {
            val fallback = table[rng.nextInt(table.size)]
            val count = if (fallback.maxCount > fallback.minCount) {
                fallback.minCount + rng.nextInt(fallback.maxCount - fallback.minCount + 1)
            } else fallback.minCount
            out.add(RecipeIngredient(fallback.itemId, count))
        }
        return out
    }

    val islandUpgrades: List<IslandUpgradeDef> = listOf(
        IslandUpgradeDef(
            tier = 1, name = "Timber Deck",
            description = "Expands an oak boardwalk around the Void Core with warm sky lanterns.",
            costs = listOf(
                RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 8, anyPlanks = true),
                RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 2, name = "Boss Altar Bridge",
            description = "Raises the north stone bridge and unlocks the glowing Boss Altar pedestal.",
            costs = listOf(
                RecipeIngredient(BlockId.COBBLESTONE.toInt(), 12),
                RecipeIngredient(ItemId.IRON_INGOT, 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 3, name = "Garden Terrace",
            description = "Builds an east moss terrace with irrigated farmland, water trench, and sky oak tree.",
            costs = listOf(
                RecipeIngredient(BlockId.DIRT.toInt(), 10),
                RecipeIngredient(BlockId.OAK_LOG.toInt(), 6),
                RecipeIngredient(ItemId.WHEAT_SEEDS, 2),
            ),
        ),
        IslandUpgradeDef(
            tier = 4, name = "Smithing Forge",
            description = "Adds a west deepslate workshop, magma hearth, chimney, and crafting bench.",
            costs = listOf(
                RecipeIngredient(BlockId.COBBLESTONE.toInt(), 16),
                RecipeIngredient(ItemId.IRON_INGOT, 8),
                RecipeIngredient(ItemId.GOLD_INGOT, 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 5, name = "Aether Crown",
            description = "Suspends glowing Void Crystal spires and runestone rings around the island.",
            costs = listOf(
                RecipeIngredient(ItemId.DIAMOND, 4),
                RecipeIngredient(ItemId.EMERALD, 4),
                RecipeIngredient(ItemId.RELIC_DUST, 6),
            ),
        ),
    )

    val bosses: List<BossDef> = listOf(
        BossDef(
            id = 0, name = "Moss Golem", title = "Guardian of the Canopy",
            orbItemId = ItemId.ORB_MEADOW, unlockPhase = 0,
            maxHp = 120f, damage = 3.5f, moveSpeed = 2.6f, scale = 1.45f,
            primaryTile = TileId.MOSS, accentTile = TileId.SWATCH_GLOW_GREEN,
            bodyColor = 0xFF4D8B46.toInt(), accentColor = 0xFF6EE7B7.toInt(),
            attackKind = BossAttackKind.SLAM, rewardXp = 60,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 4),
                RecipeIngredient(ItemId.IRON_INGOT, 6),
                RecipeIngredient(ItemId.GOLDEN_APPLE, 1),
            ),
        ),
        BossDef(
            id = 1, name = "Iron Warden", title = "Sentinel of the Quarry",
            orbItemId = ItemId.ORB_CAVERN, unlockPhase = 1,
            maxHp = 220f, damage = 5.0f, moveSpeed = 3.2f, scale = 1.6f,
            primaryTile = TileId.SWATCH_IRON, accentTile = TileId.SWATCH_DIAMOND,
            bodyColor = 0xFF94A3B8.toInt(), accentColor = 0xFF38BDF8.toInt(),
            attackKind = BossAttackKind.CHARGE, rewardXp = 110,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 6),
                RecipeIngredient(ItemId.DIAMOND, 4),
                RecipeIngredient(ItemId.GOLD_INGOT, 6),
                RecipeIngredient(ItemId.GOLDEN_APPLE, 2),
            ),
        ),
        BossDef(
            id = 2, name = "Tide Leviathan", title = "Oracle of the Oasis",
            orbItemId = ItemId.ORB_OASIS, unlockPhase = 3,
            maxHp = 330f, damage = 6.2f, moveSpeed = 3.5f, scale = 1.7f,
            primaryTile = TileId.PRISMARINE, accentTile = TileId.SWATCH_TIDE,
            bodyColor = 0xFF14B8A6.toInt(), accentColor = 0xFF5EEAD4.toInt(),
            attackKind = BossAttackKind.VOLLEY, rewardXp = 160,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 8),
                RecipeIngredient(ItemId.EMERALD, 6),
                RecipeIngredient(ItemId.DIAMOND, 5),
                RecipeIngredient(ItemId.VOID_ELIXIR, 1),
            ),
        ),
        BossDef(
            id = 3, name = "Cinder Warlord", title = "Scourge of the Nether",
            orbItemId = ItemId.ORB_NETHER, unlockPhase = 6,
            maxHp = 470f, damage = 7.8f, moveSpeed = 4.0f, scale = 1.85f,
            primaryTile = TileId.NETHER_BRICK, accentTile = TileId.SWATCH_FIRE,
            bodyColor = 0xFF991B1B.toInt(), accentColor = 0xFFFB923C.toInt(),
            attackKind = BossAttackKind.FLAME_RING, rewardXp = 240,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 12),
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 4),
                RecipeIngredient(ItemId.ENDER_EYE, 2),
                RecipeIngredient(ItemId.VOID_ELIXIR, 2),
            ),
        ),
        BossDef(
            id = 4, name = "Void Sovereign", title = "Monarch of the Aether",
            orbItemId = ItemId.ORB_VOID, unlockPhase = 7,
            maxHp = 680f, damage = 9.5f, moveSpeed = 4.2f, scale = 2.0f,
            primaryTile = TileId.OBSIDIAN, accentTile = TileId.SWATCH_VOID,
            bodyColor = 0xFF4C1D95.toInt(), accentColor = 0xFFE879F9.toInt(),
            attackKind = BossAttackKind.TELEPORT_BARRAGE, rewardXp = 400,
            rewardItems = listOf(
                RecipeIngredient(ItemId.VOID_SHARD, 8),
                RecipeIngredient(ItemId.ENDER_EYE, 3),
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 8),
                RecipeIngredient(ItemId.VOID_ELIXIR, 3),
            ),
        ),
    )

    val recipes: List<CraftRecipe> = listOf(
        // Blocks & Workstations
        CraftRecipe("planks_oak", CraftTab.BLOCKS, BlockId.OAK_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.OAK_LOG.toInt(), 1))),
        CraftRecipe("planks_birch", CraftTab.BLOCKS, BlockId.BIRCH_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.BIRCH_LOG.toInt(), 1))),
        CraftRecipe("planks_spruce", CraftTab.BLOCKS, BlockId.SPRUCE_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.SPRUCE_LOG.toInt(), 1))),
        CraftRecipe("planks_jungle", CraftTab.BLOCKS, BlockId.JUNGLE_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.JUNGLE_LOG.toInt(), 1))),
        CraftRecipe("planks_mangrove", CraftTab.BLOCKS, BlockId.MANGROVE_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.MANGROVE_LOG.toInt(), 1))),
        CraftRecipe("planks_acacia", CraftTab.BLOCKS, BlockId.ACACIA_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.ACACIA_LOG.toInt(), 1))),
        CraftRecipe("planks_dark_oak", CraftTab.BLOCKS, BlockId.DARK_OAK_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.DARK_OAK_LOG.toInt(), 1))),
        CraftRecipe("planks_cherry", CraftTab.BLOCKS, BlockId.CHERRY_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.CHERRY_LOG.toInt(), 1))),
        CraftRecipe("planks_pale_oak", CraftTab.BLOCKS, BlockId.PALE_OAK_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.PALE_OAK_LOG.toInt(), 1))),
        CraftRecipe("planks_bamboo", CraftTab.BLOCKS, BlockId.BAMBOO_PLANKS.toInt(), 2, listOf(RecipeIngredient(BlockId.BAMBOO.toInt(), 4))),
        CraftRecipe("wool_carpet", CraftTab.BLOCKS, BlockId.WOOL_CARPET.toInt() and 0xFF, 3, listOf(RecipeIngredient(BlockId.WOOL_WHITE.toInt(), 2))),
        CraftRecipe("moss_carpet", CraftTab.BLOCKS, BlockId.MOSS_CARPET.toInt() and 0xFF, 3, listOf(RecipeIngredient(BlockId.MOSS.toInt(), 2))),
        CraftRecipe("string_from_wool", CraftTab.BLOCKS, ItemId.STRING, 4, listOf(RecipeIngredient(BlockId.WOOL_WHITE.toInt(), 1))),
        CraftRecipe("craft_table", CraftTab.BLOCKS, BlockId.CRAFT_TABLE.toInt(), 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 4, anyPlanks = true))),
        CraftRecipe("furnace", CraftTab.BLOCKS, BlockId.FURNACE.toInt(), 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 8, anyStone = true))),
        CraftRecipe("sticks", CraftTab.BLOCKS, ItemId.STICK, 4, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 2, anyPlanks = true))),
        CraftRecipe("lantern", CraftTab.BLOCKS, BlockId.LANTERN.toInt(), 4, listOf(RecipeIngredient(ItemId.COAL, 1), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("farmland_soil", CraftTab.BLOCKS, BlockId.FARMLAND.toInt(), 4, listOf(RecipeIngredient(BlockId.DIRT.toInt(), 4))),
        CraftRecipe("slime_block", CraftTab.BLOCKS, BlockId.SLIME_BLOCK.toInt(), 1, listOf(RecipeIngredient(ItemId.SLIMEBALL, 4))),
        CraftRecipe("stone_block", CraftTab.BLOCKS, BlockId.STONE.toInt(), 4, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4))),
        CraftRecipe("clay_block_craft", CraftTab.BLOCKS, BlockId.CLAY.toInt(), 1, listOf(RecipeIngredient(ItemId.CLAY_BALL, 4))),
        CraftRecipe("snow_block_craft", CraftTab.BLOCKS, BlockId.SNOW.toInt(), 1, listOf(RecipeIngredient(ItemId.SNOWBALL, 4))),
        CraftRecipe("melon_block_craft", CraftTab.BLOCKS, BlockId.MELON.toInt(), 1, listOf(RecipeIngredient(ItemId.MELON_SLICE, 7))),
        CraftRecipe("nether_brick", CraftTab.BLOCKS, BlockId.NETHER_BRICK.toInt(), 4, listOf(RecipeIngredient(BlockId.NETHERRACK.toInt(), 4))),
        CraftRecipe("void_glass", CraftTab.BLOCKS, BlockId.VOID_GLASS.toInt(), 4, listOf(RecipeIngredient(BlockId.SAND.toInt(), 2), RecipeIngredient(ItemId.AMETHYST_SHARD, 1))),
        CraftRecipe("solar_glass", CraftTab.BLOCKS, BlockId.SOLAR_GLASS.toInt(), 4, listOf(RecipeIngredient(BlockId.GLOWSTONE.toInt(), 1), RecipeIngredient(ItemId.GOLD_INGOT, 1))),
        CraftRecipe("runestone", CraftTab.BLOCKS, BlockId.RUNESTONE.toInt(), 4, listOf(RecipeIngredient(BlockId.STARSTONE.toInt(), 2), RecipeIngredient(ItemId.VOID_SHARD, 1))),

        // Tools
        CraftRecipe("wood_pick", CraftTab.TOOLS, ItemId.WOOD_PICKAXE, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 3, anyPlanks = true), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("wood_axe", CraftTab.TOOLS, ItemId.WOOD_AXE, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 3, anyPlanks = true), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("wood_shovel", CraftTab.TOOLS, ItemId.WOOD_SHOVEL, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 1, anyPlanks = true), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("wood_hoe", CraftTab.TOOLS, ItemId.WOOD_HOE, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 2, anyPlanks = true), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("stone_pick", CraftTab.TOOLS, ItemId.STONE_PICKAXE, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("stone_axe", CraftTab.TOOLS, ItemId.STONE_AXE, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("stone_shovel", CraftTab.TOOLS, ItemId.STONE_SHOVEL, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("stone_hoe", CraftTab.TOOLS, ItemId.STONE_HOE, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_pick", CraftTab.TOOLS, ItemId.IRON_PICKAXE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_axe", CraftTab.TOOLS, ItemId.IRON_AXE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_shovel", CraftTab.TOOLS, ItemId.IRON_SHOVEL, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_hoe", CraftTab.TOOLS, ItemId.IRON_HOE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("shears", CraftTab.TOOLS, ItemId.SHEARS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2))),
        CraftRecipe("bucket", CraftTab.TOOLS, ItemId.BUCKET_EMPTY, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3))),
        CraftRecipe("diamond_pick", CraftTab.TOOLS, ItemId.DIAMOND_PICKAXE, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("diamond_axe", CraftTab.TOOLS, ItemId.DIAMOND_AXE, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("diamond_shovel", CraftTab.TOOLS, ItemId.DIAMOND_SHOVEL, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("diamond_hoe", CraftTab.TOOLS, ItemId.DIAMOND_HOE, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("void_pick", CraftTab.TOOLS, ItemId.VOID_PICKAXE, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 3), RecipeIngredient(ItemId.VOID_SHARD, 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("void_axe", CraftTab.TOOLS, ItemId.VOID_AXE, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 3), RecipeIngredient(ItemId.VOID_SHARD, 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("void_shovel", CraftTab.TOOLS, ItemId.VOID_SHOVEL, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 1), RecipeIngredient(ItemId.VOID_SHARD, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("void_hoe", CraftTab.TOOLS, ItemId.VOID_HOE, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2), RecipeIngredient(ItemId.VOID_SHARD, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("flint_and_steel", CraftTab.TOOLS, ItemId.FLINT_AND_STEEL, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 1), RecipeIngredient(ItemId.FLINT, 1))),

        // Combat & Armor
        CraftRecipe("arrow", CraftTab.COMBAT, ItemId.ARROW, 4, listOf(RecipeIngredient(ItemId.FLINT, 1), RecipeIngredient(ItemId.STICK, 1), RecipeIngredient(ItemId.FEATHER, 1))),
        CraftRecipe("bow", CraftTab.COMBAT, ItemId.BOW, 1, listOf(RecipeIngredient(ItemId.STICK, 3), RecipeIngredient(ItemId.STRING, 3))),
        CraftRecipe("wood_sword", CraftTab.COMBAT, ItemId.WOOD_SWORD, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 2, anyPlanks = true), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("stone_sword", CraftTab.COMBAT, ItemId.STONE_SWORD, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("iron_sword", CraftTab.COMBAT, ItemId.IRON_SWORD, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("diamond_sword", CraftTab.COMBAT, ItemId.DIAMOND_SWORD, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("void_sword", CraftTab.COMBAT, ItemId.VOID_SWORD, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2), RecipeIngredient(ItemId.VOID_SHARD, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("leather_helm", CraftTab.COMBAT, ItemId.LEATHER_HELMET, 1, listOf(RecipeIngredient(ItemId.LEATHER, 4))),
        CraftRecipe("leather_chest", CraftTab.COMBAT, ItemId.LEATHER_CHEST, 1, listOf(RecipeIngredient(ItemId.LEATHER, 6))),
        CraftRecipe("leather_legs", CraftTab.COMBAT, ItemId.LEATHER_LEGS, 1, listOf(RecipeIngredient(ItemId.LEATHER, 5))),
        CraftRecipe("leather_boots", CraftTab.COMBAT, ItemId.LEATHER_BOOTS, 1, listOf(RecipeIngredient(ItemId.LEATHER, 3))),
        CraftRecipe("iron_helm", CraftTab.COMBAT, ItemId.IRON_HELMET, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 4))),
        CraftRecipe("iron_chest", CraftTab.COMBAT, ItemId.IRON_CHEST, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 6))),
        CraftRecipe("iron_legs", CraftTab.COMBAT, ItemId.IRON_LEGS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 5))),
        CraftRecipe("iron_boots", CraftTab.COMBAT, ItemId.IRON_BOOTS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3))),
        CraftRecipe("diamond_helm", CraftTab.COMBAT, ItemId.DIAMOND_HELMET, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 4))),
        CraftRecipe("diamond_chest", CraftTab.COMBAT, ItemId.DIAMOND_CHEST, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 6))),
        CraftRecipe("diamond_legs", CraftTab.COMBAT, ItemId.DIAMOND_LEGS, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 5))),
        CraftRecipe("diamond_boots", CraftTab.COMBAT, ItemId.DIAMOND_BOOTS, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 3))),
        CraftRecipe("void_helm", CraftTab.COMBAT, ItemId.VOID_HELMET, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 3), RecipeIngredient(ItemId.VOID_SHARD, 1))),
        CraftRecipe("void_chest", CraftTab.COMBAT, ItemId.VOID_CHEST, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 5), RecipeIngredient(ItemId.VOID_SHARD, 2))),
        CraftRecipe("void_legs", CraftTab.COMBAT, ItemId.VOID_LEGS, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 4), RecipeIngredient(ItemId.VOID_SHARD, 1))),
        CraftRecipe("void_boots", CraftTab.COMBAT, ItemId.VOID_BOOTS, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2), RecipeIngredient(ItemId.VOID_SHARD, 1))),

        // Farming, Food, Ender Eyes & Altar Orbs
        CraftRecipe("bread", CraftTab.ALTAR, ItemId.BREAD, 1, listOf(RecipeIngredient(ItemId.WHEAT, 3))),
        CraftRecipe("bone_meal_craft", CraftTab.ALTAR, ItemId.BONE_MEAL, 3, listOf(RecipeIngredient(ItemId.QUARTZ, 1))),
        CraftRecipe("golden_apple", CraftTab.ALTAR, ItemId.GOLDEN_APPLE, 1, listOf(RecipeIngredient(ItemId.APPLE, 1), RecipeIngredient(ItemId.GOLD_INGOT, 3))),
        CraftRecipe("void_elixir", CraftTab.ALTAR, ItemId.VOID_ELIXIR, 1, listOf(RecipeIngredient(ItemId.GOLDEN_APPLE, 1), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("ender_eye", CraftTab.ALTAR, ItemId.ENDER_EYE, 1, listOf(RecipeIngredient(ItemId.AMETHYST_SHARD, 2), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("orb_meadow", CraftTab.ALTAR, ItemId.ORB_MEADOW, 1, listOf(RecipeIngredient(BlockId.OAK_LOG.toInt(), 4), RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4))),
        CraftRecipe("orb_cavern", CraftTab.ALTAR, ItemId.ORB_CAVERN, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 4), RecipeIngredient(ItemId.COAL, 4), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("orb_oasis", CraftTab.ALTAR, ItemId.ORB_OASIS, 1, listOf(RecipeIngredient(ItemId.EMERALD, 2), RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.RELIC_DUST, 3))),
        CraftRecipe("orb_nether", CraftTab.ALTAR, ItemId.ORB_NETHER, 1, listOf(RecipeIngredient(ItemId.QUARTZ, 4), RecipeIngredient(ItemId.GOLD_INGOT, 4), RecipeIngredient(ItemId.RELIC_DUST, 4))),
        CraftRecipe("orb_void", CraftTab.ALTAR, ItemId.ORB_VOID, 1, listOf(RecipeIngredient(ItemId.AMETHYST_SHARD, 4), RecipeIngredient(ItemId.VOID_SHARD, 3), RecipeIngredient(ItemId.RELIC_DUST, 6))),
    )

    /** Furnace-exclusive cooking and ore-smelting recipes (require a placed Furnace + fuel). */
    val furnaceRecipes: List<FurnaceRecipe> = listOf(
        FurnaceRecipe("cook_beef", ItemId.RAW_BEEF, ItemId.COOKED_BEEF, cookSeconds = 4.0f, xpReward = 3),
        FurnaceRecipe("cook_pork", ItemId.RAW_PORK, ItemId.COOKED_PORK, cookSeconds = 4.0f, xpReward = 3),
        FurnaceRecipe("smelt_raw_iron", ItemId.RAW_IRON, ItemId.IRON_INGOT, cookSeconds = 4.0f, xpReward = 6),
        FurnaceRecipe("smelt_raw_gold", ItemId.RAW_GOLD, ItemId.GOLD_INGOT, cookSeconds = 4.0f, xpReward = 8),
        FurnaceRecipe("smelt_raw_copper", ItemId.RAW_COPPER, ItemId.COPPER_INGOT, cookSeconds = 4.0f, xpReward = 4),
        FurnaceRecipe("smooth_basalt", BlockId.BASALT.toInt(), BlockId.SMOOTH_BASALT.toInt(), cookSeconds = 4.0f, xpReward = 3),
    )

    /** Number of smelts one unit of fuel powers inside a Furnace (0 if not burnable fuel). */
    fun fuelChargesFor(itemId: Int): Int = when {
        itemId == ItemId.COAL -> 8
        BlockRegistry.isLogItem(itemId) -> 4
        BlockRegistry.isPlankItem(itemId) -> 2
        itemId == ItemId.STICK -> 1
        else -> 0
    }

    /** Cost for a weighted probabilistic tool enchantment roll in the Enchanter. */
    val ENCHANT_ROLL_COST: List<RecipeIngredient> = listOf(
        RecipeIngredient(ItemId.LAPIS, 2),
        RecipeIngredient(ItemId.AMETHYST_SHARD, 1),
    )

    /** Weighted probabilistic enchant roll: higher tiers are progressively rarer. */
    fun rollToolEnchant(rng: Random, forCrafting: Boolean): Int {
        val roll = rng.nextFloat()
        return if (forCrafting) {
            // 85% unenchanted; 15% total enchanted (F1 7%, F2 4%, Silk 2.5%, F3 1.5%)
            when {
                roll < 0.070f -> ToolEnchant.FORTUNE_1
                roll < 0.110f -> ToolEnchant.FORTUNE_2
                roll < 0.135f -> ToolEnchant.SILK_TOUCH
                roll < 0.150f -> ToolEnchant.FORTUNE_3
                else -> ToolEnchant.NONE
            }
        } else {
            // Enchanter roll: F1 45%, F2 27%, Silk 18%, F3 10%
            when {
                roll < 0.45f -> ToolEnchant.FORTUNE_1
                roll < 0.72f -> ToolEnchant.FORTUNE_2
                roll < 0.90f -> ToolEnchant.SILK_TOUCH
                else -> ToolEnchant.FORTUNE_3
            }
        }
    }

    fun enchantCosts(enchant: Int): List<RecipeIngredient> = when (enchant) {
        ToolEnchant.FORTUNE_1 -> listOf(RecipeIngredient(ItemId.LAPIS, 1))
        ToolEnchant.FORTUNE_2 -> listOf(RecipeIngredient(ItemId.LAPIS, 2), RecipeIngredient(ItemId.AMETHYST_SHARD, 1))
        ToolEnchant.SILK_TOUCH -> listOf(RecipeIngredient(ItemId.LAPIS, 3), RecipeIngredient(ItemId.AMETHYST_SHARD, 2))
        ToolEnchant.FORTUNE_3 -> listOf(RecipeIngredient(ItemId.LAPIS, 4), RecipeIngredient(ItemId.DIAMOND, 2))
        else -> emptyList()
    }
}
