package com.example.game.core

import kotlin.random.Random

enum class BodyType {
    LIVESTOCK,
    BEAR,
    BIRD,
    SWIMMER,
    AMPHIBIAN,
}

data class AnimalDimensions(
    val bodyScale: Float,
    val headScale: Float,
    val halfWidth: Float,
    val height: Float,
    val centerY: Float,
) {
    companion object {
        const val BABY_BODY_MULT = 0.50f
        const val BABY_HEAD_MULT = 0.78f
        const val BABY_GROW_SECONDS = 180f
        const val BABY_FEED_SPEEDUP_SECONDS = 20f

        fun compute(kind: AnimalKind, sizeScale: Float, isBaby: Boolean): AnimalDimensions {
            val safeSize = sizeScale.coerceIn(kind.minSizeVariance, kind.maxSizeVariance)
            val bodyScale = safeSize * if (isBaby) BABY_BODY_MULT else 1.0f
            val headScale = safeSize * if (isBaby) BABY_HEAD_MULT else 1.0f
            val bs = kind.scale * bodyScale
            val hs = kind.scale * headScale

            val rawHalfW = when (kind.bodyType) {
                BodyType.LIVESTOCK -> if (kind == AnimalKind.PIG) maxOf(0.28f * bs, 0.19f * hs) else maxOf(0.30f * bs, 0.20f * hs)
                BodyType.BEAR -> maxOf(0.34f * bs, 0.22f * hs)
                BodyType.BIRD -> maxOf(0.22f * bs, 0.16f * hs)
                BodyType.SWIMMER -> maxOf(0.30f * bs, 0.18f * hs)
                BodyType.AMPHIBIAN -> maxOf(0.32f * bs, 0.22f * hs)
            }
            val rawHeight = when (kind.bodyType) {
                BodyType.LIVESTOCK -> if (kind == AnimalKind.PIG) 0.54f * bs + 0.30f * hs else 0.66f * bs + 0.30f * hs
                BodyType.BEAR -> 0.66f * bs + 0.30f * hs
                BodyType.BIRD -> 0.58f * bs + 0.32f * hs
                BodyType.SWIMMER -> maxOf(0.56f * bs, 0.36f * hs)
                BodyType.AMPHIBIAN -> 0.30f * bs + 0.26f * hs
            }
            val hw = rawHalfW.coerceIn(0.10f, 0.48f)
            val h = rawHeight.coerceIn(0.18f, 1.25f)
            return AnimalDimensions(
                bodyScale = bodyScale,
                headScale = headScale,
                halfWidth = hw,
                height = h,
                centerY = h * 0.55f,
            )
        }
    }
}

enum class AnimalKind(
    val displayName: String,
    val bodyType: BodyType,
    val primaryTile: Int,
    val accentTile: Int,
    val scale: Float,
    val minSizeVariance: Float,
    val maxSizeVariance: Float,
    val dropItemId: Int,
    val interactBonusItemId: Int,
    val isAquatic: Boolean = false,
) {
    COW("Cow", BodyType.LIVESTOCK, TileId.FUR_COW, TileId.MAT_LEATHER_WRAP, 1.0f, 0.95f, 1.06f, ItemId.RAW_BEEF, ItemId.MILK_BUCKET),
    SHEEP("Sheep", BodyType.LIVESTOCK, TileId.FUR_SHEEP, TileId.MAT_CEL_SKIN, 0.92f, 0.92f, 1.10f, BlockId.WOOL_WHITE.toInt(), BlockId.WOOL_WHITE.toInt()),
    CHICKEN("Chicken", BodyType.BIRD, TileId.FUR_CHICKEN, TileId.MAT_BURNISHED_GOLD, 0.62f, 0.84f, 1.18f, ItemId.FEATHER, ItemId.WHEAT_SEEDS),
    PIG("Pig", BodyType.LIVESTOCK, TileId.FUR_PIG, TileId.FUR_PIG, 0.88f, 0.92f, 1.10f, ItemId.RAW_PORK, ItemId.APPLE),
    POLAR_BEAR("Polar Bear", BodyType.BEAR, TileId.FUR_POLAR, TileId.FUR_POLAR, 1.18f, 0.95f, 1.06f, ItemId.LEATHER, ItemId.LEATHER),
    DOLPHIN("Dolphin", BodyType.SWIMMER, TileId.FUR_DOLPHIN, TileId.FUR_DOLPHIN, 0.92f, 0.92f, 1.10f, ItemId.LAPIS, ItemId.EMERALD, isAquatic = true),
    PARROT("Parrot", BodyType.BIRD, TileId.FUR_PARROT, TileId.MAT_BURNISHED_GOLD, 0.55f, 0.84f, 1.18f, ItemId.FEATHER, ItemId.WHEAT_SEEDS),
    PANDA("Panda", BodyType.BEAR, TileId.FUR_PANDA, TileId.SWATCH_SHADOW, 1.12f, 0.95f, 1.06f, BlockId.BAMBOO.toInt(), BlockId.BAMBOO.toInt()),
    FROG("Frog", BodyType.AMPHIBIAN, TileId.FUR_FROG, TileId.MAT_BURNISHED_GOLD, 0.58f, 0.84f, 1.18f, ItemId.SLIMEBALL, ItemId.SLIMEBALL),
    ;

    fun rollSizeScale(rng: Random): Float =
        minSizeVariance + rng.nextFloat() * (maxSizeVariance - minSizeVariance)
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

enum class CraftStation {
    INVENTORY,
    WORKBENCH,
}

data class CraftRecipe(
    val id: String,
    val tab: CraftTab,
    val outputItemId: Int,
    val outputCount: Int,
    val ingredients: List<RecipeIngredient>,
    val requiredStation: CraftStation =
        if (ingredients.sumOf { it.count } < 4) CraftStation.INVENTORY else CraftStation.WORKBENCH,
) {
    /** Total item count required across all recipe ingredients. */
    val totalIngredientCount: Int get() = ingredients.sumOf { it.count }
}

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

    /** Classic 8-Biome One Block Challenge with 150-500 break quotas (1,850 to reach The End; 2,350 full-endgame milestone). */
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
            ChestLootEntry(ItemId.RANDOM_SEED_BAG, 1, 1, 0.70f),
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
                ChestLootEntry(BlockId.RED_MUSHROOM.toInt() and 0xFF, 1, 2, 0.35f),
                ChestLootEntry(BlockId.BROWN_MUSHROOM.toInt() and 0xFF, 1, 2, 0.35f),
            )
            1 -> listOf( // Underground
                ChestLootEntry(ItemId.BUCKET_LAVA, 1, 1, 0.35f),
                ChestLootEntry(ItemId.IRON_INGOT, 3, 6, 0.55f),
                ChestLootEntry(ItemId.COAL, 4, 6, 0.65f),
                ChestLootEntry(ItemId.WHEAT_SEEDS, 2, 4, 0.40f),
                ChestLootEntry(ItemId.GUNPOWDER, 2, 4, 0.45f),
                ChestLootEntry(BlockId.RED_MUSHROOM.toInt() and 0xFF, 1, 3, 0.35f),
                ChestLootEntry(BlockId.BROWN_MUSHROOM.toInt() and 0xFF, 1, 3, 0.35f),
            )
            2 -> listOf( // Winter
                ChestLootEntry(ItemId.SAPLING_SPRUCE, 1, 2, 0.50f),
                ChestLootEntry(ItemId.IRON_INGOT, 3, 6, 0.50f),
                ChestLootEntry(ItemId.BUCKET_WATER, 1, 1, 0.40f),
                ChestLootEntry(ItemId.BREAD, 2, 3, 0.55f),
                ChestLootEntry(ItemId.GUNPOWDER, 2, 4, 0.35f),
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
                ChestLootEntry(BlockId.RED_MUSHROOM.toInt() and 0xFF, 2, 4, 0.50f),
                ChestLootEntry(BlockId.BROWN_MUSHROOM.toInt() and 0xFF, 2, 4, 0.50f),
                ChestLootEntry(ItemId.GUNPOWDER, 3, 5, 0.45f),
            )
            6 -> listOf( // Nether
                ChestLootEntry(ItemId.BUCKET_LAVA, 1, 1, 0.45f),
                ChestLootEntry(ItemId.QUARTZ, 4, 6, 0.60f),
                ChestLootEntry(ItemId.ENDER_EYE, 1, 1, 0.25f),
                ChestLootEntry(ItemId.GOLDEN_APPLE, 1, 2, 0.35f),
                ChestLootEntry(ItemId.GUNPOWDER, 3, 6, 0.50f),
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

    val bosses: List<BossDef> = listOf(
        BossDef(
            id = 0, name = "Moss Golem", title = "Guardian of the Canopy",
            orbItemId = ItemId.ORB_MEADOW, unlockPhase = 0,
            maxHp = 120f, damage = 3.5f, moveSpeed = 2.6f, scale = 1.45f,
            primaryTile = TileId.BOSS_MOSS_HIDE, accentTile = TileId.SWATCH_GLOW_GREEN,
            bodyColor = 0xFF4D8B46.toInt(), accentColor = 0xFF6EE7B7.toInt(),
            attackKind = BossAttackKind.SLAM, rewardXp = 60,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 4),
                RecipeIngredient(ItemId.IRON_INGOT, 6),
                RecipeIngredient(ItemId.GUNPOWDER, 4),
                RecipeIngredient(ItemId.GOLDEN_APPLE, 1),
            ),
        ),
        BossDef(
            id = 1, name = "Iron Warden", title = "Sentinel of the Quarry",
            orbItemId = ItemId.ORB_CAVERN, unlockPhase = 1,
            maxHp = 220f, damage = 5.0f, moveSpeed = 3.2f, scale = 1.6f,
            primaryTile = TileId.BOSS_IRON_PLATE, accentTile = TileId.MAT_DIAMOND_CRYSTAL,
            bodyColor = 0xFF94A3B8.toInt(), accentColor = 0xFF38BDF8.toInt(),
            attackKind = BossAttackKind.CHARGE, rewardXp = 110,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 6),
                RecipeIngredient(ItemId.DIAMOND, 4),
                RecipeIngredient(ItemId.GOLD_INGOT, 6),
                RecipeIngredient(ItemId.GUNPOWDER, 6),
                RecipeIngredient(ItemId.GOLDEN_APPLE, 2),
            ),
        ),
        BossDef(
            id = 2, name = "Tide Leviathan", title = "Oracle of the Oasis",
            orbItemId = ItemId.ORB_OASIS, unlockPhase = 3,
            maxHp = 330f, damage = 6.2f, moveSpeed = 3.5f, scale = 1.7f,
            primaryTile = TileId.BOSS_TIDE_SCALE, accentTile = TileId.SWATCH_TIDE,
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
            primaryTile = TileId.BOSS_CINDER_CRUST, accentTile = TileId.LAVA_TILE,
            bodyColor = 0xFF991B1B.toInt(), accentColor = 0xFFFB923C.toInt(),
            attackKind = BossAttackKind.FLAME_RING, rewardXp = 240,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 12),
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 4),
                RecipeIngredient(ItemId.GUNPOWDER, 8),
                RecipeIngredient(ItemId.ENDER_EYE, 2),
                RecipeIngredient(ItemId.VOID_ELIXIR, 2),
            ),
        ),
        BossDef(
            id = 4, name = "Void Sovereign", title = "Monarch of the Aether",
            orbItemId = ItemId.ORB_VOID, unlockPhase = 7,
            maxHp = 680f, damage = 9.5f, moveSpeed = 4.2f, scale = 2.0f,
            primaryTile = TileId.BOSS_VOID_CHITIN, accentTile = TileId.MAT_VOID_CRYSTAL,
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

    val recipes: List<CraftRecipe> get() = CraftingRecipeCatalog.recipes

    fun recipesForStation(station: CraftStation, tab: CraftTab? = null): List<CraftRecipe> =
        CraftingRecipeCatalog.recipesForStation(station, tab)

    val furnaceRecipes: List<FurnaceRecipe> get() = CraftingRecipeCatalog.furnaceRecipes

    fun fuelChargesFor(itemId: Int): Int = CraftingRecipeCatalog.fuelChargesFor(itemId)

    val ENCHANT_ROLL_COST: List<RecipeIngredient> get() = CraftingRecipeCatalog.ENCHANT_ROLL_COST

    fun enchantRollCosts(bookshelfPower: Int = 0): List<RecipeIngredient> =
        CraftingRecipeCatalog.enchantRollCosts(bookshelfPower)

    fun rollToolEnchant(rng: Random, forCrafting: Boolean, bookshelfPower: Int = 0): Int =
        CraftingRecipeCatalog.rollToolEnchant(rng, forCrafting, bookshelfPower)

    fun enchantCosts(enchant: Int, bookshelfPower: Int = 0): List<RecipeIngredient> =
        CraftingRecipeCatalog.enchantCosts(enchant, bookshelfPower)
}
