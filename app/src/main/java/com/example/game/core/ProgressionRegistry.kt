package com.example.game.core

import kotlin.random.Random

data class LootEntry(val blockId: Byte, val weight: Int)

data class PhaseDef(
    val index: Int,
    val name: String,
    val subtitle: String,
    val minBlocks: Int,
    val accentHex: Int,
    val lootTable: List<LootEntry>,
    val chestBonusChance: Float,
)

enum class CraftTab(val label: String) {
    TOOLS("Tools"),
    COMBAT("Gear"),
    BLOCKS("Blocks"),
    ALTAR("Orbs & Food"),
}

data class RecipeIngredient(val itemId: Int, val count: Int)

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
    val phases: List<PhaseDef> = listOf(
        PhaseDef(
            index = 0, name = "Sky Meadow", subtitle = "Timber & Soil",
            minBlocks = 0, accentHex = 0xFF4ADE80.toInt(), chestBonusChance = 0.06f,
            lootTable = listOf(
                LootEntry(BlockId.GRASS, 24),
                LootEntry(BlockId.DIRT, 22),
                LootEntry(BlockId.OAK_LOG, 20),
                LootEntry(BlockId.OAK_LEAVES, 10),
                LootEntry(BlockId.CLAY, 8),
                LootEntry(BlockId.WOOL_WHITE, 8),
                LootEntry(BlockId.COBBLESTONE, 10),
                LootEntry(BlockId.COAL_ORE, 6),
            ),
        ),
        PhaseDef(
            index = 1, name = "Stone Quarry", subtitle = "Iron & Coal",
            minBlocks = 40, accentHex = 0xFF94A3B8.toInt(), chestBonusChance = 0.07f,
            lootTable = listOf(
                LootEntry(BlockId.COBBLESTONE, 26),
                LootEntry(BlockId.STONE, 16),
                LootEntry(BlockId.COAL_ORE, 18),
                LootEntry(BlockId.IRON_ORE, 18),
                LootEntry(BlockId.BIRCH_LOG, 10),
                LootEntry(BlockId.GRANITE, 8),
                LootEntry(BlockId.GRAVEL, 8),
                LootEntry(BlockId.GOLD_ORE, 4),
            ),
        ),
        PhaseDef(
            index = 2, name = "Deep Cavern", subtitle = "Gold & Diamond",
            minBlocks = 100, accentHex = 0xFF22D3EE.toInt(), chestBonusChance = 0.08f,
            lootTable = listOf(
                LootEntry(BlockId.DEEPSLATE, 22),
                LootEntry(BlockId.IRON_ORE, 16),
                LootEntry(BlockId.GOLD_ORE, 14),
                LootEntry(BlockId.REDSTONE_ORE, 12),
                LootEntry(BlockId.LAPIS_ORE, 12),
                LootEntry(BlockId.DIAMOND_ORE, 10),
                LootEntry(BlockId.GLOWSTONE, 10),
                LootEntry(BlockId.OBSIDIAN, 5),
            ),
        ),
        PhaseDef(
            index = 3, name = "Sunken Oasis", subtitle = "Prismarine & Emerald",
            minBlocks = 180, accentHex = 0xFF2DD4BF.toInt(), chestBonusChance = 0.09f,
            lootTable = listOf(
                LootEntry(BlockId.SAND, 18),
                LootEntry(BlockId.SANDSTONE, 16),
                LootEntry(BlockId.PRISMARINE, 20),
                LootEntry(BlockId.CORAL, 12),
                LootEntry(BlockId.MOSS, 14),
                LootEntry(BlockId.EMERALD_ORE, 12),
                LootEntry(BlockId.GLOWSTONE, 8),
                LootEntry(BlockId.DIAMOND_ORE, 8),
            ),
        ),
        PhaseDef(
            index = 4, name = "Crimson Nether", subtitle = "Quartz & Magma",
            minBlocks = 280, accentHex = 0xFFFB7185.toInt(), chestBonusChance = 0.09f,
            lootTable = listOf(
                LootEntry(BlockId.NETHERRACK, 20),
                LootEntry(BlockId.SOUL_SAND, 12),
                LootEntry(BlockId.NETHER_BRICK, 16),
                LootEntry(BlockId.QUARTZ_ORE, 16),
                LootEntry(BlockId.MAGMA, 12),
                LootEntry(BlockId.BASALT, 12),
                LootEntry(BlockId.OBSIDIAN, 10),
                LootEntry(BlockId.GOLD_ORE, 10),
            ),
        ),
        PhaseDef(
            index = 5, name = "Gilded End", subtitle = "Amethyst & Debris",
            minBlocks = 400, accentHex = 0xFFA78BFA.toInt(), chestBonusChance = 0.10f,
            lootTable = listOf(
                LootEntry(BlockId.END_STONE, 22),
                LootEntry(BlockId.PURPUR, 16),
                LootEntry(BlockId.AMETHYST, 18),
                LootEntry(BlockId.VOID_GLASS, 12),
                LootEntry(BlockId.CHORUS_WOOD, 12),
                LootEntry(BlockId.ANCIENT_DEBRIS, 10),
                LootEntry(BlockId.DIAMOND_ORE, 8),
                LootEntry(BlockId.OBSIDIAN, 8),
            ),
        ),
        PhaseDef(
            index = 6, name = "Aether Citadel", subtitle = "Mythril & Void Relics",
            minBlocks = 550, accentHex = 0xFFFBBF24.toInt(), chestBonusChance = 0.12f,
            lootTable = listOf(
                LootEntry(BlockId.STARSTONE, 20),
                LootEntry(BlockId.MYTHRIL_ORE, 18),
                LootEntry(BlockId.SOLAR_GLASS, 14),
                LootEntry(BlockId.RUNESTONE, 16),
                LootEntry(BlockId.VOID_CRYSTAL, 14),
                LootEntry(BlockId.ANCIENT_DEBRIS, 10),
                LootEntry(BlockId.EMERALD_ORE, 10),
                LootEntry(BlockId.DIAMOND_ORE, 10),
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
        val total = phase.lootTable.sumOf { it.weight }
        var pick = rng.nextInt(total)
        for (entry in phase.lootTable) {
            pick -= entry.weight
            if (pick < 0) return entry.blockId
        }
        return phase.lootTable.first().blockId
    }

    fun rollChestLoot(phaseIndex: Int, rng: Random = Random.Default): List<RecipeIngredient> {
        val out = mutableListOf<RecipeIngredient>()
        out.add(RecipeIngredient(ItemId.APPLE, 2 + rng.nextInt(2)))
        out.add(RecipeIngredient(ItemId.RELIC_DUST, 1 + phaseIndex / 2 + rng.nextInt(2)))
        when {
            phaseIndex <= 0 -> {
                out.add(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 8))
                out.add(RecipeIngredient(ItemId.COAL, 4))
                out.add(RecipeIngredient(ItemId.IRON_INGOT, 2))
            }
            phaseIndex == 1 -> {
                out.add(RecipeIngredient(ItemId.IRON_INGOT, 4 + rng.nextInt(3)))
                out.add(RecipeIngredient(ItemId.COAL, 6))
                out.add(RecipeIngredient(ItemId.GOLD_INGOT, 2))
            }
            phaseIndex == 2 -> {
                out.add(RecipeIngredient(ItemId.DIAMOND, 2 + rng.nextInt(2)))
                out.add(RecipeIngredient(ItemId.GOLD_INGOT, 4))
                out.add(RecipeIngredient(ItemId.GOLDEN_APPLE, 1))
            }
            phaseIndex == 3 -> {
                out.add(RecipeIngredient(ItemId.EMERALD, 3 + rng.nextInt(2)))
                out.add(RecipeIngredient(ItemId.DIAMOND, 2))
                out.add(RecipeIngredient(ItemId.GOLDEN_APPLE, 1))
            }
            phaseIndex == 4 -> {
                out.add(RecipeIngredient(ItemId.QUARTZ, 6))
                out.add(RecipeIngredient(ItemId.AMETHYST_SHARD, 2))
                out.add(RecipeIngredient(ItemId.GOLDEN_APPLE, 2))
            }
            else -> {
                out.add(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2 + rng.nextInt(2)))
                out.add(RecipeIngredient(ItemId.VOID_SHARD, 2 + rng.nextInt(2)))
                out.add(RecipeIngredient(ItemId.VOID_ELIXIR, 1))
            }
        }
        return out
    }

    val islandUpgrades: List<IslandUpgradeDef> = listOf(
        IslandUpgradeDef(
            tier = 1,
            name = "Timber Deck",
            description = "Expands an oak boardwalk around the Void Core with warm sky lanterns.",
            costs = listOf(
                RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 8),
                RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 2,
            name = "Boss Altar Bridge",
            description = "Raises the north stone bridge and unlocks the glowing Boss Altar pedestal.",
            costs = listOf(
                RecipeIngredient(BlockId.COBBLESTONE.toInt(), 12),
                RecipeIngredient(ItemId.IRON_INGOT, 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 3,
            name = "Garden Terrace",
            description = "Builds an east moss terrace with irrigated beds and a sky oak tree.",
            costs = listOf(
                RecipeIngredient(BlockId.DIRT.toInt(), 10),
                RecipeIngredient(BlockId.OAK_LOG.toInt(), 6),
                RecipeIngredient(ItemId.COAL, 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 4,
            name = "Smithing Forge",
            description = "Adds a west deepslate workshop, magma hearth, chimney, and forge anvil.",
            costs = listOf(
                RecipeIngredient(BlockId.COBBLESTONE.toInt(), 16),
                RecipeIngredient(ItemId.IRON_INGOT, 8),
                RecipeIngredient(ItemId.GOLD_INGOT, 4),
            ),
        ),
        IslandUpgradeDef(
            tier = 5,
            name = "Aether Crown",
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
            orbItemId = ItemId.ORB_OASIS, unlockPhase = 2,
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
            orbItemId = ItemId.ORB_NETHER, unlockPhase = 3,
            maxHp = 470f, damage = 7.8f, moveSpeed = 4.0f, scale = 1.85f,
            primaryTile = TileId.NETHER_BRICK, accentTile = TileId.SWATCH_FIRE,
            bodyColor = 0xFF991B1B.toInt(), accentColor = 0xFFFB923C.toInt(),
            attackKind = BossAttackKind.FLAME_RING, rewardXp = 240,
            rewardItems = listOf(
                RecipeIngredient(ItemId.RELIC_DUST, 12),
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 4),
                RecipeIngredient(ItemId.AMETHYST_SHARD, 6),
                RecipeIngredient(ItemId.VOID_ELIXIR, 2),
            ),
        ),
        BossDef(
            id = 4, name = "Void Sovereign", title = "Monarch of the Aether",
            orbItemId = ItemId.ORB_VOID, unlockPhase = 5,
            maxHp = 680f, damage = 9.5f, moveSpeed = 4.2f, scale = 2.0f,
            primaryTile = TileId.OBSIDIAN, accentTile = TileId.SWATCH_VOID,
            bodyColor = 0xFF4C1D95.toInt(), accentColor = 0xFFE879F9.toInt(),
            attackKind = BossAttackKind.TELEPORT_BARRAGE, rewardXp = 400,
            rewardItems = listOf(
                RecipeIngredient(ItemId.VOID_SHARD, 8),
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 8),
                RecipeIngredient(ItemId.RELIC_DUST, 20),
                RecipeIngredient(ItemId.VOID_ELIXIR, 3),
            ),
        ),
    )

    val recipes: List<CraftRecipe> = listOf(
        // Blocks & Basics
        CraftRecipe("planks_oak", CraftTab.BLOCKS, BlockId.OAK_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.OAK_LOG.toInt(), 1))),
        CraftRecipe("planks_birch", CraftTab.BLOCKS, BlockId.OAK_PLANKS.toInt(), 4, listOf(RecipeIngredient(BlockId.BIRCH_LOG.toInt(), 1))),
        CraftRecipe("sticks", CraftTab.BLOCKS, ItemId.STICK, 4, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 2))),
        CraftRecipe("lantern", CraftTab.BLOCKS, BlockId.LANTERN.toInt(), 4, listOf(RecipeIngredient(ItemId.COAL, 1), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("stone_block", CraftTab.BLOCKS, BlockId.STONE.toInt(), 4, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4))),
        CraftRecipe("nether_brick", CraftTab.BLOCKS, BlockId.NETHER_BRICK.toInt(), 4, listOf(RecipeIngredient(BlockId.NETHERRACK.toInt(), 4))),
        CraftRecipe("void_glass", CraftTab.BLOCKS, BlockId.VOID_GLASS.toInt(), 4, listOf(RecipeIngredient(BlockId.SAND.toInt(), 2), RecipeIngredient(ItemId.AMETHYST_SHARD, 1))),
        CraftRecipe("solar_glass", CraftTab.BLOCKS, BlockId.SOLAR_GLASS.toInt(), 4, listOf(RecipeIngredient(BlockId.GLOWSTONE.toInt(), 1), RecipeIngredient(ItemId.GOLD_INGOT, 1))),
        CraftRecipe("runestone", CraftTab.BLOCKS, BlockId.RUNESTONE.toInt(), 4, listOf(RecipeIngredient(BlockId.STARSTONE.toInt(), 2), RecipeIngredient(ItemId.VOID_SHARD, 1))),

        // Tools
        CraftRecipe("wood_pick", CraftTab.TOOLS, ItemId.WOOD_PICKAXE, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("wood_axe", CraftTab.TOOLS, ItemId.WOOD_AXE, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("wood_shovel", CraftTab.TOOLS, ItemId.WOOD_SHOVEL, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("stone_pick", CraftTab.TOOLS, ItemId.STONE_PICKAXE, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("stone_axe", CraftTab.TOOLS, ItemId.STONE_AXE, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_pick", CraftTab.TOOLS, ItemId.IRON_PICKAXE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_axe", CraftTab.TOOLS, ItemId.IRON_AXE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("diamond_pick", CraftTab.TOOLS, ItemId.DIAMOND_PICKAXE, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("diamond_axe", CraftTab.TOOLS, ItemId.DIAMOND_AXE, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("void_pick", CraftTab.TOOLS, ItemId.VOID_PICKAXE, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 3), RecipeIngredient(ItemId.VOID_SHARD, 2))),

        // Combat & Armor
        CraftRecipe("wood_sword", CraftTab.COMBAT, ItemId.WOOD_SWORD, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("stone_sword", CraftTab.COMBAT, ItemId.STONE_SWORD, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("iron_sword", CraftTab.COMBAT, ItemId.IRON_SWORD, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("diamond_sword", CraftTab.COMBAT, ItemId.DIAMOND_SWORD, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("void_sword", CraftTab.COMBAT, ItemId.VOID_SWORD, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2), RecipeIngredient(ItemId.VOID_SHARD, 2))),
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

        // Altar Orbs & Food
        CraftRecipe("golden_apple", CraftTab.ALTAR, ItemId.GOLDEN_APPLE, 1, listOf(RecipeIngredient(ItemId.APPLE, 1), RecipeIngredient(ItemId.GOLD_INGOT, 3))),
        CraftRecipe("void_elixir", CraftTab.ALTAR, ItemId.VOID_ELIXIR, 1, listOf(RecipeIngredient(ItemId.GOLDEN_APPLE, 1), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("orb_meadow", CraftTab.ALTAR, ItemId.ORB_MEADOW, 1, listOf(RecipeIngredient(BlockId.OAK_LOG.toInt(), 4), RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4))),
        CraftRecipe("orb_cavern", CraftTab.ALTAR, ItemId.ORB_CAVERN, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 4), RecipeIngredient(ItemId.COAL, 4), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("orb_oasis", CraftTab.ALTAR, ItemId.ORB_OASIS, 1, listOf(RecipeIngredient(ItemId.EMERALD, 2), RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.RELIC_DUST, 3))),
        CraftRecipe("orb_nether", CraftTab.ALTAR, ItemId.ORB_NETHER, 1, listOf(RecipeIngredient(ItemId.QUARTZ, 4), RecipeIngredient(ItemId.GOLD_INGOT, 4), RecipeIngredient(ItemId.RELIC_DUST, 4))),
        CraftRecipe("orb_void", CraftTab.ALTAR, ItemId.ORB_VOID, 1, listOf(RecipeIngredient(ItemId.AMETHYST_SHARD, 4), RecipeIngredient(ItemId.VOID_SHARD, 3), RecipeIngredient(ItemId.RELIC_DUST, 6))),
    )
}
