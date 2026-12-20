package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CommandBus
import com.example.game.core.CraftStation
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.WorldGrid
import com.example.game.render.DynamicVoxelBatch
import com.example.game.render.ViewmodelBuilder
import com.example.game.render.VoxelMesher
import com.example.game.render.VoxelRenderer
import com.example.game.render.VoxelShapeMeshers
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassicCraftingCatalogTest {

    private fun newSim(): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
    }

    private val allRequestedCraftableIds: List<Int> = listOf(
        // Tools, Weapons & Armor (47)
        ItemId.WOOD_SWORD, ItemId.STONE_SWORD, ItemId.IRON_SWORD, ItemId.GOLD_SWORD, ItemId.DIAMOND_SWORD,
        ItemId.WOOD_PICKAXE, ItemId.STONE_PICKAXE, ItemId.IRON_PICKAXE, ItemId.GOLD_PICKAXE, ItemId.DIAMOND_PICKAXE,
        ItemId.WOOD_AXE, ItemId.STONE_AXE, ItemId.IRON_AXE, ItemId.GOLD_AXE, ItemId.DIAMOND_AXE,
        ItemId.WOOD_SHOVEL, ItemId.STONE_SHOVEL, ItemId.IRON_SHOVEL, ItemId.GOLD_SHOVEL, ItemId.DIAMOND_SHOVEL,
        ItemId.WOOD_HOE, ItemId.STONE_HOE, ItemId.IRON_HOE, ItemId.GOLD_HOE, ItemId.DIAMOND_HOE,
        ItemId.LEATHER_HELMET, ItemId.LEATHER_CHEST, ItemId.LEATHER_LEGS, ItemId.LEATHER_BOOTS,
        ItemId.IRON_HELMET, ItemId.IRON_CHEST, ItemId.IRON_LEGS, ItemId.IRON_BOOTS,
        ItemId.GOLD_HELMET, ItemId.GOLD_CHEST, ItemId.GOLD_LEGS, ItemId.GOLD_BOOTS,
        ItemId.DIAMOND_HELMET, ItemId.DIAMOND_CHEST, ItemId.DIAMOND_LEGS, ItemId.DIAMOND_BOOTS,
        ItemId.FLINT_AND_STEEL, ItemId.BUCKET_EMPTY, ItemId.BOW, ItemId.ARROW, ItemId.COMPASS, ItemId.FISHING_ROD,
        // Building & Utility Blocks (25)
        BlockId.OAK_PLANKS.toInt() and 0xFF,
        ItemId.STICK,
        BlockId.CRAFT_TABLE.toInt() and 0xFF,
        BlockId.CHEST.toInt() and 0xFF,
        BlockId.FURNACE.toInt() and 0xFF,
        BlockId.LADDER.toInt() and 0xFF,
        BlockId.SIGN.toInt() and 0xFF,
        BlockId.FENCE.toInt() and 0xFF,
        BlockId.WOOD_DOOR.toInt() and 0xFF,
        BlockId.IRON_DOOR.toInt() and 0xFF,
        BlockId.WOOD_STAIRS.toInt() and 0xFF,
        BlockId.COBBLE_STAIRS.toInt() and 0xFF,
        BlockId.STONE_SLAB.toInt() and 0xFF,
        BlockId.IRON_BLOCK.toInt() and 0xFF,
        BlockId.GOLD_BLOCK.toInt() and 0xFF,
        BlockId.DIAMOND_BLOCK.toInt() and 0xFF,
        BlockId.WOOL_WHITE.toInt() and 0xFF,
        BlockId.BOOKSHELF.toInt() and 0xFF,
        BlockId.TNT.toInt() and 0xFF,
        BlockId.CLAY.toInt() and 0xFF,
        BlockId.BRICK_BLOCK.toInt() and 0xFF,
        BlockId.SNOW.toInt() and 0xFF,
        BlockId.PAINTING.toInt() and 0xFF,
        BlockId.JUKEBOX.toInt() and 0xFF,
        BlockId.TORCH.toInt() and 0xFF,
        // Food & Miscellaneous Items (6)
        ItemId.BOWL,
        ItemId.MUSHROOM_STEW,
        ItemId.BREAD,
        ItemId.GOLDEN_APPLE,
        ItemId.PAPER,
        ItemId.BOOK,
    )

    @Test
    fun everyRequestedItemIsRegisteredAndCraftableEndToEnd() {
        val sim = newSim()
        for (outputId in allRequestedCraftableIds) {
            val def = ItemRegistry.get(outputId)
            assertNotNull("Missing ItemDef for itemId=$outputId", def)
            val recipe = ProgressionRegistry.recipes.firstOrNull { it.outputItemId == outputId }
            assertNotNull("Missing CraftRecipe for ${def?.name} (id=$outputId)", recipe)
            recipe!!

            // Verify station gating invariant (<4 -> INVENTORY, 4+ -> WORKBENCH except Workbench itself)
            val expectedStation = if (recipe.id == "craft_table" || recipe.totalIngredientCount < 4) {
                CraftStation.INVENTORY
            } else {
                CraftStation.WORKBENCH
            }
            assertEquals("Station mismatch for ${recipe.id}", expectedStation, recipe.requiredStation)

            // Execute crafting end-to-end inside the simulation
            for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
            for (ing in recipe.ingredients) {
                InventoryOps.addItem(sim.slots, ing.itemId, ing.count)
            }
            sim.progressionAndLootSystem.handleCraft(recipe.id, recipe.requiredStation)
            val craftedCount = if (outputId == (BlockId.PAINTING.toInt() and 0xFF)) {
                (ItemId.PAINTING_POOL_START until (ItemId.PAINTING_POOL_START + ItemId.PAINTING_POOL_COUNT))
                    .sumOf { InventoryOps.countOf(sim.slots, it) }
            } else {
                InventoryOps.countOf(sim.slots, outputId)
            }
            assertTrue(
                "Expected crafting ${recipe.id} to yield >= ${recipe.outputCount}x ${def?.name}",
                craftedCount >= recipe.outputCount,
            )
        }
    }

    @Test
    fun brickSmeltingAndSubIngredientsAreObtainableInOneBlock() {
        val brickSmelt = ProgressionRegistry.furnaceRecipes.firstOrNull { it.outputItemId == ItemId.BRICK }
        assertNotNull("Expected Clay Ball -> Brick furnace recipe", brickSmelt)
        assertEquals(ItemId.CLAY_BALL, brickSmelt!!.inputItemId)

        val allChestItemIds = (0..7).flatMap { ProgressionRegistry.chestLootTableForPhase(it) }.map { it.itemId }.toSet()
        assertTrue("Gunpowder should drop in chests", ItemId.GUNPOWDER in allChestItemIds)
        assertTrue("Red Mushroom should drop in chests", (BlockId.RED_MUSHROOM.toInt() and 0xFF) in allChestItemIds)
        assertTrue("Brown Mushroom should drop in chests", (BlockId.BROWN_MUSHROOM.toInt() and 0xFF) in allChestItemIds)
        assertTrue(
            "Gunpowder should also drop from boss rewards",
            ProgressionRegistry.bosses.any { boss -> boss.rewardItems.any { it.itemId == ItemId.GUNPOWDER } },
        )
    }

    @Test
    fun goldenTierHasClassicFastSpeedLowDurabilityAndMidArmorDefense() {
        assertEquals(1, ToolTier.GOLD.level)
        assertTrue("Gold should mine faster than Diamond", ToolTier.GOLD.speedMult > ToolTier.DIAMOND.speedMult)
        assertTrue("Gold should have lower durability than Wood", ToolTier.GOLD.durability < ToolTier.WOOD.durability)

        val leatherDef = ItemRegistry.get(ItemId.LEATHER_CHEST)!!.armorDefense
        val goldDef = ItemRegistry.get(ItemId.GOLD_CHEST)!!.armorDefense
        val ironDef = ItemRegistry.get(ItemId.IRON_CHEST)!!.armorDefense
        assertTrue("Gold armor should sit between Leather and Iron", goldDef in leatherDef..ironDef)
        assertEquals(TileId.SWATCH_GOLD, VoxelRenderer.armorTileForItem(ItemId.GOLD_CHEST, TileId.SWATCH_IRON))
    }

    @Test
    fun fencesConnectInAllFourCardinalDirectionsAndAcrossChunkBorders() {
        val world = WorldGrid()
        world.clear()
        val cx = WorldGrid.worldToChunkX(0)
        val cy = WorldGrid.worldToChunkY(2)
        val cz = WorldGrid.worldToChunkZ(0)

        // Isolated fence: 0 connections -> central post only (36 vertices)
        world.setBlock(0, 2, 0, BlockId.FENCE)
        assertEquals(0, VoxelShapeMeshers.fenceConnectionMask(world, 0, 2, 0))
        assertEquals(36, VoxelMesher.buildChunkMesh(world, cx, cy, cz).opaqueVertexCount)

        // Verify each of the 4 cardinal directions individually (+X, -X, +Z, -Z)
        val dirs = listOf(
            Triple(1, 0, VoxelShapeMeshers.CONN_POS_X),
            Triple(-1, 0, VoxelShapeMeshers.CONN_NEG_X),
            Triple(0, 1, VoxelShapeMeshers.CONN_POS_Z),
            Triple(0, -1, VoxelShapeMeshers.CONN_NEG_Z),
        )
        for ((dx, dz, bit) in dirs) {
            world.clear()
            world.setBlock(0, 2, 0, BlockId.FENCE)
            world.setBlock(dx, 2, dz, BlockId.FENCE)
            assertEquals("Expected single direction mask $bit", bit, VoxelShapeMeshers.fenceConnectionMask(world, 0, 2, 0))
            // Two connected fences: each has 1 post (36) + 1 arm (72) = 108 verts each -> 216 total
            assertEquals(216, VoxelMesher.buildChunkMesh(world, cx, cy, cz).opaqueVertexCount)
        }

        // Full 4-way cross intersection (+X, -X, +Z, -Z all connected to fences and solid cubes)
        world.clear()
        world.setBlock(0, 2, 0, BlockId.FENCE)
        world.setBlock(1, 2, 0, BlockId.FENCE)
        world.setBlock(-1, 2, 0, BlockId.FENCE)
        world.setBlock(0, 2, 1, BlockId.OAK_PLANKS) // solid cube south
        world.setBlock(0, 2, -1, BlockId.STONE)     // solid cube north
        val fullMask = VoxelShapeMeshers.CONN_POS_X or
            VoxelShapeMeshers.CONN_NEG_X or
            VoxelShapeMeshers.CONN_POS_Z or
            VoxelShapeMeshers.CONN_NEG_Z
        assertEquals(fullMask, VoxelShapeMeshers.fenceConnectionMask(world, 0, 2, 0))

        // Non-solid Torch must NOT trigger a fence rail connection
        world.clear()
        world.setBlock(0, 2, 0, BlockId.FENCE)
        world.setBlock(1, 2, 0, BlockId.TORCH)
        assertEquals(0, VoxelShapeMeshers.fenceConnectionMask(world, 0, 2, 0))

        // Cross-chunk boundary test: wx = -9 (chunk 0, localX = 15) <-> wx = -8 (chunk 1, localX = 0)
        world.clear()
        world.setBlock(-9, 2, 0, BlockId.FENCE)
        world.dirty.fill(false)
        world.setBlock(-8, 2, 0, BlockId.FENCE)
        val c0 = WorldGrid.chunkIndexFor(WorldGrid.worldToChunkX(-9), cy, cz)
        val c1 = WorldGrid.chunkIndexFor(WorldGrid.worldToChunkX(-8), cy, cz)
        assertTrue("Neighbor chunk across border must be marked dirty", world.dirty[c0])
        assertTrue("Placed chunk must be marked dirty", world.dirty[c1])
        assertEquals(VoxelShapeMeshers.CONN_POS_X, VoxelShapeMeshers.fenceConnectionMask(world, -9, 2, 0))
        assertEquals(VoxelShapeMeshers.CONN_NEG_X, VoxelShapeMeshers.fenceConnectionMask(world, -8, 2, 0))
    }

    @Test
    fun dedicated3dShapesEmitGeometryAndViewmodelsWithoutCullingNeighborCubes() {
        val nonCubicBlocks = listOf(
            BlockId.STONE_SLAB,
            BlockId.WOOD_STAIRS,
            BlockId.COBBLE_STAIRS,
            BlockId.FENCE,
            BlockId.TORCH,
            BlockId.WOOD_DOOR,
            BlockId.IRON_DOOR,
            BlockId.SIGN,
            BlockId.LADDER,
            BlockId.PAINTING,
        )
        val batch = DynamicVoxelBatch(4096)
        for (bid in nonCubicBlocks) {
            assertFalse("Non-cubic block ${BlockRegistry.get(bid).name} must not occlude neighbor cubes", BlockRegistry.isOpaque(bid))
            val world = WorldGrid()
            world.clear()
            world.setBlock(0, 2, 0, bid)
            val mesh = VoxelMesher.buildChunkMesh(
                world,
                WorldGrid.worldToChunkX(0),
                WorldGrid.worldToChunkY(2),
                WorldGrid.worldToChunkZ(0),
            )
            assertTrue(
                "Expected non-empty mesh for ${BlockRegistry.get(bid).name}",
                mesh.opaqueVertexCount + mesh.transVertexCount > 0,
            )

            val itemDef = ItemRegistry.get(bid.toInt() and 0xFF)
            assertNotNull(itemDef)
            ViewmodelBuilder.buildHeldItem(batch, itemDef)
            assertTrue("Expected held viewmodel vertices for ${itemDef?.name}", batch.vertexCount > 0)
        }

        val newNonBlockItems = listOf(
            ItemId.GOLD_SWORD, ItemId.GOLD_PICKAXE, ItemId.GOLD_AXE, ItemId.GOLD_SHOVEL, ItemId.GOLD_HOE,
            ItemId.GOLD_HELMET, ItemId.GOLD_CHEST, ItemId.GOLD_LEGS, ItemId.GOLD_BOOTS,
            ItemId.COMPASS, ItemId.FISHING_ROD, ItemId.GUNPOWDER, ItemId.BRICK,
            ItemId.BOWL, ItemId.MUSHROOM_STEW, ItemId.PAPER, ItemId.BOOK,
        )
        for (id in newNonBlockItems) {
            val def = ItemRegistry.get(id)
            assertNotNull(def)
            ViewmodelBuilder.buildHeldItem(batch, def)
            assertTrue("Expected held viewmodel vertices for ${def?.name}", batch.vertexCount > 0)
        }
    }
}
