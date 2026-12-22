package com.example.game.core

import kotlin.random.Random

/**
 * Crafting recipes, furnace smelting recipes, fuel values, and enchantment tables.
 * Exposed via ProgressionRegistry to preserve backwards-compatible callers.
 */
object CraftingRecipeCatalog {
    val recipes: List<CraftRecipe> = listOf(
        // Blocks & Workstations (<4 total ingredients -> Inventory; 4+ -> Workbench, except Workbench itself)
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
        // Workbench itself stays craftable in Inventory so players can bootstrap Tier 2 crafting
        CraftRecipe("craft_table", CraftTab.BLOCKS, BlockId.CRAFT_TABLE.toInt(), 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 4, anyPlanks = true)), CraftStation.INVENTORY),
        CraftRecipe("sticks", CraftTab.BLOCKS, ItemId.STICK, 4, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 2, anyPlanks = true))),
        CraftRecipe("torch", CraftTab.BLOCKS, BlockId.TORCH.toInt() and 0xFF, 4, listOf(RecipeIngredient(ItemId.COAL, 1), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("lantern", CraftTab.BLOCKS, BlockId.LANTERN.toInt(), 2, listOf(RecipeIngredient(BlockId.TORCH.toInt() and 0xFF, 1), RecipeIngredient(ItemId.IRON_INGOT, 1))),
        CraftRecipe("chest", CraftTab.BLOCKS, BlockId.CHEST.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 8, anyPlanks = true))),
        CraftRecipe("composter", CraftTab.BLOCKS, BlockId.COMPOSTER.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 7, anyPlanks = true))),
        CraftRecipe("ladder", CraftTab.BLOCKS, BlockId.LADDER.toInt() and 0xFF, 3, listOf(RecipeIngredient(ItemId.STICK, 7))),
        CraftRecipe("sign", CraftTab.BLOCKS, BlockId.SIGN.toInt() and 0xFF, 3, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 6, anyPlanks = true), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("fence", CraftTab.BLOCKS, BlockId.FENCE.toInt() and 0xFF, 3, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 4, anyPlanks = true), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("wood_door", CraftTab.BLOCKS, BlockId.WOOD_DOOR.toInt() and 0xFF, 3, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 6, anyPlanks = true))),
        CraftRecipe("iron_door", CraftTab.BLOCKS, BlockId.IRON_DOOR.toInt() and 0xFF, 3, listOf(RecipeIngredient(ItemId.IRON_INGOT, 6))),
        CraftRecipe("wood_stairs", CraftTab.BLOCKS, BlockId.WOOD_STAIRS.toInt() and 0xFF, 4, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 6, anyPlanks = true))),
        CraftRecipe("cobble_stairs", CraftTab.BLOCKS, BlockId.COBBLE_STAIRS.toInt() and 0xFF, 4, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 6))),
        CraftRecipe("stone_slab", CraftTab.BLOCKS, BlockId.STONE_SLAB.toInt() and 0xFF, 6, listOf(RecipeIngredient(BlockId.STONE.toInt(), 3))),
        CraftRecipe("iron_block", CraftTab.BLOCKS, BlockId.IRON_BLOCK.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 9))),
        CraftRecipe("gold_block", CraftTab.BLOCKS, BlockId.GOLD_BLOCK.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 9))),
        CraftRecipe("diamond_block", CraftTab.BLOCKS, BlockId.DIAMOND_BLOCK.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 9))),
        CraftRecipe("wool_from_string", CraftTab.BLOCKS, BlockId.WOOL_WHITE.toInt(), 1, listOf(RecipeIngredient(ItemId.STRING, 4))),
        CraftRecipe("bookshelf", CraftTab.BLOCKS, BlockId.BOOKSHELF.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 6, anyPlanks = true), RecipeIngredient(ItemId.BOOK, 3))),
        CraftRecipe("tnt", CraftTab.BLOCKS, BlockId.TNT.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.GUNPOWDER, 5), RecipeIngredient(BlockId.SAND.toInt(), 4))),
        CraftRecipe("clay_block_craft", CraftTab.BLOCKS, BlockId.CLAY.toInt(), 1, listOf(RecipeIngredient(ItemId.CLAY_BALL, 4))),
        CraftRecipe("brick_block", CraftTab.BLOCKS, BlockId.BRICK_BLOCK.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.BRICK, 4))),
        CraftRecipe("snow_block_craft", CraftTab.BLOCKS, BlockId.SNOW.toInt(), 1, listOf(RecipeIngredient(ItemId.SNOWBALL, 4))),
        CraftRecipe("painting", CraftTab.BLOCKS, BlockId.PAINTING.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.PAPER, 9))),
        CraftRecipe("jack_o_lantern", CraftTab.BLOCKS, BlockId.JACK_O_LANTERN.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.CARVED_PUMPKIN.toInt() and 0xFF, 1), RecipeIngredient(BlockId.TORCH.toInt() and 0xFF, 1))),
        CraftRecipe("redstone_torch", CraftTab.BLOCKS, BlockId.REDSTONE_TORCH.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.REDSTONE, 1), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("lever", CraftTab.BLOCKS, BlockId.LEVER.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 1), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("copper_block", CraftTab.BLOCKS, BlockId.COPPER_BLOCK.toInt() and 0xFF, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 9))),
        CraftRecipe("jukebox", CraftTab.BLOCKS, BlockId.JUKEBOX.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 8, anyPlanks = true), RecipeIngredient(ItemId.DIAMOND, 1))),
        CraftRecipe("furnace", CraftTab.BLOCKS, BlockId.FURNACE.toInt(), 1, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 8, anyStone = true))),
        CraftRecipe("farmland_soil", CraftTab.BLOCKS, BlockId.FARMLAND.toInt(), 4, listOf(RecipeIngredient(BlockId.DIRT.toInt(), 4))),
        CraftRecipe("slime_block", CraftTab.BLOCKS, BlockId.SLIME_BLOCK.toInt(), 1, listOf(RecipeIngredient(ItemId.SLIMEBALL, 4))),
        CraftRecipe("stone_block", CraftTab.BLOCKS, BlockId.STONE.toInt(), 4, listOf(RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4))),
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
        CraftRecipe("copper_pick", CraftTab.TOOLS, ItemId.COPPER_PICKAXE, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("copper_axe", CraftTab.TOOLS, ItemId.COPPER_AXE, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("copper_shovel", CraftTab.TOOLS, ItemId.COPPER_SHOVEL, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("copper_hoe", CraftTab.TOOLS, ItemId.COPPER_HOE, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_pick", CraftTab.TOOLS, ItemId.IRON_PICKAXE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_axe", CraftTab.TOOLS, ItemId.IRON_AXE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_shovel", CraftTab.TOOLS, ItemId.IRON_SHOVEL, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("iron_hoe", CraftTab.TOOLS, ItemId.IRON_HOE, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("shears", CraftTab.TOOLS, ItemId.SHEARS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2))),
        CraftRecipe("bucket", CraftTab.TOOLS, ItemId.BUCKET_EMPTY, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3))),
        CraftRecipe("compass", CraftTab.TOOLS, ItemId.COMPASS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 4), RecipeIngredient(ItemId.REDSTONE, 1))),
        CraftRecipe("fishing_rod", CraftTab.TOOLS, ItemId.FISHING_ROD, 1, listOf(RecipeIngredient(ItemId.STICK, 3), RecipeIngredient(ItemId.STRING, 2))),
        CraftRecipe("gold_pick", CraftTab.TOOLS, ItemId.GOLD_PICKAXE, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("gold_axe", CraftTab.TOOLS, ItemId.GOLD_AXE, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 3), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("gold_shovel", CraftTab.TOOLS, ItemId.GOLD_SHOVEL, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 1), RecipeIngredient(ItemId.STICK, 2))),
        CraftRecipe("gold_hoe", CraftTab.TOOLS, ItemId.GOLD_HOE, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 2), RecipeIngredient(ItemId.STICK, 2))),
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
        CraftRecipe("copper_sword", CraftTab.COMBAT, ItemId.COPPER_SWORD, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("iron_sword", CraftTab.COMBAT, ItemId.IRON_SWORD, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("gold_sword", CraftTab.COMBAT, ItemId.GOLD_SWORD, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("diamond_sword", CraftTab.COMBAT, ItemId.DIAMOND_SWORD, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("void_sword", CraftTab.COMBAT, ItemId.VOID_SWORD, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2), RecipeIngredient(ItemId.VOID_SHARD, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("dragon_sword", CraftTab.COMBAT, ItemId.DRAGON_SWORD, 1, listOf(RecipeIngredient(ItemId.DRAGON_SCALE, 3), RecipeIngredient(ItemId.VOID_SHARD, 2), RecipeIngredient(ItemId.STICK, 1))),
        CraftRecipe("leather_helm", CraftTab.COMBAT, ItemId.LEATHER_HELMET, 1, listOf(RecipeIngredient(ItemId.LEATHER, 4))),
        CraftRecipe("leather_chest", CraftTab.COMBAT, ItemId.LEATHER_CHEST, 1, listOf(RecipeIngredient(ItemId.LEATHER, 6))),
        CraftRecipe("leather_legs", CraftTab.COMBAT, ItemId.LEATHER_LEGS, 1, listOf(RecipeIngredient(ItemId.LEATHER, 5))),
        CraftRecipe("leather_boots", CraftTab.COMBAT, ItemId.LEATHER_BOOTS, 1, listOf(RecipeIngredient(ItemId.LEATHER, 3))),
        CraftRecipe("copper_helm", CraftTab.COMBAT, ItemId.COPPER_HELMET, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 4))),
        CraftRecipe("copper_chest", CraftTab.COMBAT, ItemId.COPPER_CHEST, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 6))),
        CraftRecipe("copper_legs", CraftTab.COMBAT, ItemId.COPPER_LEGS, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 5))),
        CraftRecipe("copper_boots", CraftTab.COMBAT, ItemId.COPPER_BOOTS, 1, listOf(RecipeIngredient(ItemId.COPPER_INGOT, 3))),
        CraftRecipe("iron_helm", CraftTab.COMBAT, ItemId.IRON_HELMET, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 4))),
        CraftRecipe("iron_chest", CraftTab.COMBAT, ItemId.IRON_CHEST, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 6))),
        CraftRecipe("iron_legs", CraftTab.COMBAT, ItemId.IRON_LEGS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 5))),
        CraftRecipe("iron_boots", CraftTab.COMBAT, ItemId.IRON_BOOTS, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 3))),
        CraftRecipe("gold_helm", CraftTab.COMBAT, ItemId.GOLD_HELMET, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 4))),
        CraftRecipe("gold_chest", CraftTab.COMBAT, ItemId.GOLD_CHEST, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 6))),
        CraftRecipe("gold_legs", CraftTab.COMBAT, ItemId.GOLD_LEGS, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 5))),
        CraftRecipe("gold_boots", CraftTab.COMBAT, ItemId.GOLD_BOOTS, 1, listOf(RecipeIngredient(ItemId.GOLD_INGOT, 3))),
        CraftRecipe("diamond_helm", CraftTab.COMBAT, ItemId.DIAMOND_HELMET, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 4))),
        CraftRecipe("diamond_chest", CraftTab.COMBAT, ItemId.DIAMOND_CHEST, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 6))),
        CraftRecipe("diamond_legs", CraftTab.COMBAT, ItemId.DIAMOND_LEGS, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 5))),
        CraftRecipe("diamond_boots", CraftTab.COMBAT, ItemId.DIAMOND_BOOTS, 1, listOf(RecipeIngredient(ItemId.DIAMOND, 3))),
        CraftRecipe("void_helm", CraftTab.COMBAT, ItemId.VOID_HELMET, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 3), RecipeIngredient(ItemId.VOID_SHARD, 1))),
        CraftRecipe("void_chest", CraftTab.COMBAT, ItemId.VOID_CHEST, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 5), RecipeIngredient(ItemId.VOID_SHARD, 2))),
        CraftRecipe("void_legs", CraftTab.COMBAT, ItemId.VOID_LEGS, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 4), RecipeIngredient(ItemId.VOID_SHARD, 1))),
        CraftRecipe("void_boots", CraftTab.COMBAT, ItemId.VOID_BOOTS, 1, listOf(RecipeIngredient(ItemId.MYTHRIL_INGOT, 2), RecipeIngredient(ItemId.VOID_SHARD, 1))),
        CraftRecipe("dragon_helm", CraftTab.COMBAT, ItemId.DRAGON_HELMET, 1, listOf(RecipeIngredient(ItemId.DRAGON_SCALE, 3), RecipeIngredient(ItemId.MYTHRIL_INGOT, 2))),
        CraftRecipe("dragon_chest", CraftTab.COMBAT, ItemId.DRAGON_CHEST, 1, listOf(RecipeIngredient(ItemId.DRAGON_SCALE, 5), RecipeIngredient(ItemId.MYTHRIL_INGOT, 3))),
        CraftRecipe("dragon_legs", CraftTab.COMBAT, ItemId.DRAGON_LEGS, 1, listOf(RecipeIngredient(ItemId.DRAGON_SCALE, 4), RecipeIngredient(ItemId.MYTHRIL_INGOT, 2))),
        CraftRecipe("dragon_boots", CraftTab.COMBAT, ItemId.DRAGON_BOOTS, 1, listOf(RecipeIngredient(ItemId.DRAGON_SCALE, 2), RecipeIngredient(ItemId.MYTHRIL_INGOT, 2))),

        // Farming, Food, Misc, Ender Eyes & Altar Orbs
        CraftRecipe("bowl", CraftTab.ALTAR, ItemId.BOWL, 4, listOf(RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 3, anyPlanks = true))),
        CraftRecipe("mushroom_stew", CraftTab.ALTAR, ItemId.MUSHROOM_STEW, 1, listOf(RecipeIngredient(ItemId.BOWL, 1), RecipeIngredient(BlockId.RED_MUSHROOM.toInt() and 0xFF, 1), RecipeIngredient(BlockId.BROWN_MUSHROOM.toInt() and 0xFF, 1))),
        CraftRecipe("bread", CraftTab.ALTAR, ItemId.BREAD, 1, listOf(RecipeIngredient(ItemId.WHEAT, 3))),
        CraftRecipe("paper", CraftTab.ALTAR, ItemId.PAPER, 3, listOf(RecipeIngredient(BlockId.SUGAR_CANE.toInt() and 0xFF, 3))),
        CraftRecipe("book", CraftTab.ALTAR, ItemId.BOOK, 1, listOf(RecipeIngredient(ItemId.PAPER, 3), RecipeIngredient(ItemId.LEATHER, 1))),
        CraftRecipe("bone_meal_craft", CraftTab.ALTAR, ItemId.BONE_MEAL, 3, listOf(RecipeIngredient(ItemId.QUARTZ, 1))),
        CraftRecipe("golden_apple", CraftTab.ALTAR, ItemId.GOLDEN_APPLE, 1, listOf(RecipeIngredient(ItemId.APPLE, 1), RecipeIngredient(ItemId.GOLD_INGOT, 3))),
        CraftRecipe("void_elixir", CraftTab.ALTAR, ItemId.VOID_ELIXIR, 1, listOf(RecipeIngredient(ItemId.GOLDEN_APPLE, 1), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("ender_eye", CraftTab.ALTAR, ItemId.ENDER_EYE, 1, listOf(RecipeIngredient(ItemId.AMETHYST_SHARD, 2), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("orb_meadow", CraftTab.ALTAR, ItemId.ORB_MEADOW, 1, listOf(RecipeIngredient(BlockId.OAK_LOG.toInt(), 4), RecipeIngredient(BlockId.COBBLESTONE.toInt(), 4))),
        CraftRecipe("orb_cavern", CraftTab.ALTAR, ItemId.ORB_CAVERN, 1, listOf(RecipeIngredient(ItemId.IRON_INGOT, 4), RecipeIngredient(ItemId.COAL, 4), RecipeIngredient(ItemId.RELIC_DUST, 2))),
        CraftRecipe("orb_oasis", CraftTab.ALTAR, ItemId.ORB_OASIS, 1, listOf(RecipeIngredient(ItemId.EMERALD, 2), RecipeIngredient(ItemId.DIAMOND, 2), RecipeIngredient(ItemId.RELIC_DUST, 3))),
        CraftRecipe("orb_nether", CraftTab.ALTAR, ItemId.ORB_NETHER, 1, listOf(RecipeIngredient(ItemId.QUARTZ, 4), RecipeIngredient(ItemId.GOLD_INGOT, 4), RecipeIngredient(ItemId.RELIC_DUST, 4))),
        CraftRecipe("orb_void", CraftTab.ALTAR, ItemId.ORB_VOID, 1, listOf(RecipeIngredient(ItemId.AMETHYST_SHARD, 4), RecipeIngredient(ItemId.VOID_SHARD, 3), RecipeIngredient(ItemId.RELIC_DUST, 6))),
        CraftRecipe("boss_altar", CraftTab.ALTAR, BlockId.ALTAR_PEDESTAL.toInt() and 0xFF, 1, listOf(RecipeIngredient(BlockId.OBSIDIAN.toInt(), 4), RecipeIngredient(ItemId.IRON_INGOT, 4), RecipeIngredient(ItemId.AMETHYST_SHARD, 2)), CraftStation.WORKBENCH),
    )

    /** Filters crafting recipes by station tier (INVENTORY = Tier 1 only; WORKBENCH = Tier 1 + Tier 2). */
    fun recipesForStation(station: CraftStation, tab: CraftTab? = null): List<CraftRecipe> =
        recipes.filter { recipe ->
            val allowed = when (station) {
                CraftStation.INVENTORY -> recipe.requiredStation == CraftStation.INVENTORY
                CraftStation.WORKBENCH -> true
            }
            allowed && (tab == null || recipe.tab == tab)
        }

    /** Furnace-exclusive cooking and ore-smelting recipes (require a placed Furnace + fuel). */
    val furnaceRecipes: List<FurnaceRecipe> = listOf(
        FurnaceRecipe("cook_beef", ItemId.RAW_BEEF, ItemId.COOKED_BEEF, cookSeconds = 4.0f, xpReward = 3),
        FurnaceRecipe("cook_pork", ItemId.RAW_PORK, ItemId.COOKED_PORK, cookSeconds = 4.0f, xpReward = 3),
        FurnaceRecipe("cook_cod", ItemId.RAW_COD, ItemId.COOKED_COD, cookSeconds = 3.5f, xpReward = 3),
        FurnaceRecipe("cook_salmon", ItemId.RAW_SALMON, ItemId.COOKED_SALMON, cookSeconds = 3.5f, xpReward = 4),
        FurnaceRecipe("smelt_raw_iron", ItemId.RAW_IRON, ItemId.IRON_INGOT, cookSeconds = 4.0f, xpReward = 6),
        FurnaceRecipe("smelt_raw_gold", ItemId.RAW_GOLD, ItemId.GOLD_INGOT, cookSeconds = 4.0f, xpReward = 8),
        FurnaceRecipe("smelt_raw_copper", ItemId.RAW_COPPER, ItemId.COPPER_INGOT, cookSeconds = 4.0f, xpReward = 4),
        FurnaceRecipe("smelt_clay_brick", ItemId.CLAY_BALL, ItemId.BRICK, cookSeconds = 3.5f, xpReward = 3),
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

    fun enchantRollCosts(bookshelfPower: Int = 0): List<RecipeIngredient> {
        val lapisDiscount = if (bookshelfPower >= 4) 1 else 0
        val amethystDiscount = if (bookshelfPower >= 6) 1 else 0
        return buildList {
            add(RecipeIngredient(ItemId.LAPIS, (2 - lapisDiscount).coerceAtLeast(1)))
            if (1 - amethystDiscount > 0) add(RecipeIngredient(ItemId.AMETHYST_SHARD, 1))
        }
    }

    /** Weighted probabilistic enchant roll: nearby Bookshelves (0..6) boost higher tiers & Silk Touch. */
    fun rollToolEnchant(rng: Random, forCrafting: Boolean, bookshelfPower: Int = 0): Int {
        val power = bookshelfPower.coerceIn(0, 6)
        val roll = rng.nextFloat()
        return if (forCrafting) {
            val bonus = power * 0.015f
            when {
                roll < 0.070f -> ToolEnchant.FORTUNE_1
                roll < 0.110f + bonus * 0.5f -> ToolEnchant.FORTUNE_2
                roll < 0.135f + bonus -> ToolEnchant.SILK_TOUCH
                roll < 0.150f + bonus * 1.4f -> ToolEnchant.FORTUNE_3
                else -> ToolEnchant.NONE
            }
        } else {
            // Up to 6 bookshelves shifts weights from Fortune I toward Fortune II / Silk Touch / Fortune III
            val f1Cap = (0.45f - power * 0.045f).coerceAtLeast(0.18f)
            val f2Cap = (f1Cap + 0.27f + power * 0.012f).coerceAtMost(0.75f)
            val silkCap = (f2Cap + 0.18f + power * 0.015f).coerceAtMost(0.92f)
            when {
                roll < f1Cap -> ToolEnchant.FORTUNE_1
                roll < f2Cap -> ToolEnchant.FORTUNE_2
                roll < silkCap -> ToolEnchant.SILK_TOUCH
                else -> ToolEnchant.FORTUNE_3
            }
        }
    }

    fun enchantCosts(enchant: Int, bookshelfPower: Int = 0): List<RecipeIngredient> {
        val lapisDiscount = when {
            bookshelfPower >= 5 -> 2
            bookshelfPower >= 2 -> 1
            else -> 0
        }
        return when (enchant) {
            ToolEnchant.FORTUNE_1 -> listOf(RecipeIngredient(ItemId.LAPIS, 1))
            ToolEnchant.FORTUNE_2 -> listOf(RecipeIngredient(ItemId.LAPIS, (2 - lapisDiscount).coerceAtLeast(1)), RecipeIngredient(ItemId.AMETHYST_SHARD, 1))
            ToolEnchant.SILK_TOUCH -> listOf(RecipeIngredient(ItemId.LAPIS, (3 - lapisDiscount).coerceAtLeast(1)), RecipeIngredient(ItemId.AMETHYST_SHARD, 2))
            ToolEnchant.FORTUNE_3 -> listOf(RecipeIngredient(ItemId.LAPIS, (4 - lapisDiscount).coerceAtLeast(1)), RecipeIngredient(ItemId.DIAMOND, if (bookshelfPower >= 6) 1 else 2))
            else -> emptyList()
        }
    }
}
