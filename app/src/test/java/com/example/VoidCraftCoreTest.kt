package com.example

import com.example.game.core.BlockId
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.WorldGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VoidCraftCoreTest {

    @Test
    fun chunkMappingHandlesNegativeCoordinatesSafely() {
        val grid = WorldGrid()
        val coords = listOf(
            Triple(-24, -12, -24),
            Triple(-1, -1, -1),
            Triple(0, 0, 0),
            Triple(15, 0, 15),
            Triple(23, 19, 23),
        )
        for ((x, y, z) in coords) {
            assertTrue("Expected inBounds for ($x,$y,$z)", WorldGrid.inBounds(x, y, z))
            assertTrue(grid.setBlock(x, y, z, BlockId.DIAMOND_ORE))
            assertEquals(BlockId.DIAMOND_ORE, grid.getBlock(x, y, z))
        }
        assertEquals(BlockId.AIR, grid.getBlock(-25, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(0, 20, 0))
    }

    @Test
    fun neighborChunkMarkedDirtyAcrossBoundary() {
        val grid = WorldGrid()
        grid.dirty.fill(false)
        // wx = -8 maps to chunkX = 1, localX = 0 -> must also dirty chunkX = 0!
        grid.setBlock(-8, 0, 0, BlockId.STONE)
        val cx1 = WorldGrid.worldToChunkX(-8)
        val cy = WorldGrid.worldToChunkY(0)
        val cz = WorldGrid.worldToChunkZ(0)
        assertEquals(1, cx1)
        assertEquals(0, WorldGrid.worldToLocalX(-8))
        assertTrue(grid.dirty[WorldGrid.chunkIndexFor(cx1, cy, cz)])
        assertTrue(grid.dirty[WorldGrid.chunkIndexFor(cx1 - 1, cy, cz)])
    }

    @Test
    fun ddaRaycastHitsVoidCoreWithUpNormal() {
        val grid = WorldGrid()
        grid.generateStarterIsland(BlockId.GRASS)
        val hit = grid.raycast(0.5f, 2.5f, 0.5f, 0f, -1f, 0f, 5.0f)
        assertNotNull(hit)
        assertEquals(0, hit!!.x)
        assertEquals(0, hit.y)
        assertEquals(0, hit.z)
        assertEquals(0, hit.nx)
        assertEquals(1, hit.ny)
        assertEquals(0, hit.nz)
    }

    @Test
    fun bakedAoAndQuadFlipFollowInvariants() {
        assertEquals(0.42f, WorldGrid.computeAoFactor(true, true, false), 0.001f)
        assertEquals(0.62f, WorldGrid.computeAoFactor(true, false, true), 0.001f)
        assertEquals(0.81f, WorldGrid.computeAoFactor(false, false, true), 0.001f)
        assertEquals(1.0f, WorldGrid.computeAoFactor(false, false, false), 0.001f)
        assertTrue(WorldGrid.shouldFlipAoQuad(0.42f, 1.0f, 0.42f, 1.0f))
        assertFalse(WorldGrid.shouldFlipAoQuad(1.0f, 0.42f, 1.0f, 0.42f))
    }

    @Test
    fun progressionLootTablesAndPhasesValid() {
        val rng = Random(1234)
        assertEquals(0, ProgressionRegistry.phaseForBlocks(0).index)
        assertEquals(1, ProgressionRegistry.phaseForBlocks(45).index)
        assertEquals(6, ProgressionRegistry.phaseForBlocks(700).index)
        for (p in 0..6) {
            repeat(25) {
                val block = ProgressionRegistry.rollCoreBlock(p, rng)
                assertTrue("Invalid block rolled: $block", block != BlockId.AIR && block != BlockId.BEDROCK)
            }
            val chest = ProgressionRegistry.rollChestLoot(p, rng)
            assertTrue(chest.isNotEmpty())
        }
    }

    @Test
    fun inventoryOpsAddDeductAndArmorDefenseWork() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        InventoryOps.addItem(slots, BlockId.OAK_PLANKS.toInt(), 5)
        InventoryOps.addItem(slots, ItemId.STICK, 2)
        val cost = listOf(
            RecipeIngredient(BlockId.OAK_PLANKS.toInt(), 3),
            RecipeIngredient(ItemId.STICK, 2),
        )
        assertTrue(InventoryOps.canAfford(slots, cost))
        assertTrue(InventoryOps.deduct(slots, cost))
        assertEquals(2, InventoryOps.countOf(slots, BlockId.OAK_PLANKS.toInt()))
        assertEquals(0, InventoryOps.countOf(slots, ItemId.STICK))
        assertFalse(InventoryOps.deduct(slots, cost))

        slots[36] = InventorySlot(ItemId.DIAMOND_HELMET, 1)
        slots[37] = InventorySlot(ItemId.DIAMOND_CHEST, 1)
        assertTrue(InventoryOps.totalArmorDefense(slots) > 4f)
    }

    @Test
    fun allIslandUpgradesPreserveVoidCore() {
        val grid = WorldGrid()
        grid.generateStarterIsland(BlockId.EMERALD_ORE)
        for (tier in 1..5) {
            grid.applyIslandUpgrade(tier)
            assertEquals(BlockId.EMERALD_ORE, grid.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z))
        }
        assertEquals(BlockId.ALTAR_PEDESTAL, grid.getBlock(WorldGrid.ALTAR_X, WorldGrid.ALTAR_Y, WorldGrid.ALTAR_Z))
    }
}
