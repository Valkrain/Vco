package com.example

import com.example.game.core.BlockId
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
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
        assertEquals(8, ProgressionRegistry.phases.size)
        assertEquals(0, ProgressionRegistry.phaseForBlocks(0).index)
        assertEquals(0, ProgressionRegistry.phaseForBlocks(149).index)
        assertEquals(1, ProgressionRegistry.phaseForBlocks(150).index)
        assertEquals(2, ProgressionRegistry.phaseForBlocks(350).index)
        assertEquals(3, ProgressionRegistry.phaseForBlocks(550).index)
        assertEquals(4, ProgressionRegistry.phaseForBlocks(800).index)
        assertEquals(5, ProgressionRegistry.phaseForBlocks(1100).index)
        assertEquals(6, ProgressionRegistry.phaseForBlocks(1400).index)
        assertEquals(7, ProgressionRegistry.phaseForBlocks(1850).index)
        assertEquals(7, ProgressionRegistry.phaseForBlocks(2500).index)

        for (p in 0..7) {
            repeat(25) {
                val block = ProgressionRegistry.rollCoreBlock(p, rng)
                assertTrue("Invalid block rolled: $block", block != BlockId.AIR && block != BlockId.BEDROCK)
            }
            val chest = ProgressionRegistry.rollChestLoot(p, rng)
            assertTrue(chest.isNotEmpty())
        }

        // Animal pools valid in passive phases and empty in Nether/End
        var sawPlainsAnimal = false
        repeat(200) {
            val a = ProgressionRegistry.rollAnimalSpawn(0, rng)
            if (a != null) {
                assertTrue(ProgressionRegistry.phases[0].animalPool.contains(a))
                sawPlainsAnimal = true
            }
        }
        assertTrue("Expected at least one Plains animal roll", sawPlainsAnimal)
        repeat(50) {
            assertEquals(null, ProgressionRegistry.rollAnimalSpawn(6, rng))
            assertEquals(null, ProgressionRegistry.rollAnimalSpawn(7, rng))
        }
    }

    @Test
    fun classicStarterCreatesSingleBlockOnly() {
        val grid = WorldGrid()
        grid.generateStarterIsland(BlockId.GRASS, WorldMode.CLASSIC)
        assertEquals(BlockId.GRASS, grid.getBlock(0, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(1, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(-1, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(0, 0, 1))
        assertEquals(BlockId.AIR, grid.getBlock(0, 0, -1))
        assertEquals(BlockId.AIR, grid.getBlock(0, 1, 0))

        // Forgiving mode keeps a 3x3 starter rim
        val safeGrid = WorldGrid()
        safeGrid.generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING)
        assertEquals(BlockId.GRASS, safeGrid.getBlock(0, 0, 0))
        assertTrue(safeGrid.getBlock(1, 0, 0) != BlockId.AIR)
        assertTrue(safeGrid.getBlock(-1, 0, -1) != BlockId.AIR)
    }

    @Test
    fun fluidReactionCreatesCobblestoneWhenWaterMeetsLava() {
        val grid = WorldGrid()
        grid.setBlock(2, 0, 0, BlockId.LAVA)
        val reactions = GameSimulation.applyFluidReaction(grid, 1, 0, 0, BlockId.WATER)
        assertTrue("Expected reaction count > 0", reactions > 0)
        assertEquals(BlockId.COBBLESTONE, grid.getBlock(2, 0, 0))
    }

    @Test
    fun growthNodePackCoordRoundTripsNegativeCoordinates() {
        val coords = listOf(
            Triple(-15, -4, -12),
            Triple(0, 1, 0),
            Triple(22, 18, -23),
        )
        for ((x, y, z) in coords) {
            val packed = GrowthNode.packCoord(x, y, z)
            assertEquals(x, GrowthNode.unpackX(packed))
            assertEquals(y, GrowthNode.unpackY(packed))
            assertEquals(z, GrowthNode.unpackZ(packed))
        }
    }

    @Test
    fun inventoryOpsAddDeductEnderEyeAndArmorDefenseWork() {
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

        // Verify Ender Eye recipe exists and deducts ingredients cleanly
        val eyeRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "ender_eye" }
        assertNotNull(eyeRecipe)
        for (ing in eyeRecipe!!.ingredients) {
            InventoryOps.addItem(slots, ing.itemId, ing.count)
        }
        assertTrue(InventoryOps.canAfford(slots, eyeRecipe.ingredients))
        assertTrue(InventoryOps.deduct(slots, eyeRecipe.ingredients))
        InventoryOps.addItem(slots, eyeRecipe.outputItemId, eyeRecipe.outputCount)
        assertEquals(1, InventoryOps.countOf(slots, ItemId.ENDER_EYE))

        slots[36] = InventorySlot(ItemId.DIAMOND_HELMET, 1)
        slots[37] = InventorySlot(ItemId.DIAMOND_CHEST, 1)
        assertTrue(InventoryOps.totalArmorDefense(slots) > 4f)
    }

    @Test
    fun allIslandUpgradesPreserveVoidCoreAndPlaceWater() {
        val grid = WorldGrid()
        grid.generateStarterIsland(BlockId.EMERALD_ORE, WorldMode.FORGIVING)
        for (tier in 1..5) {
            grid.applyIslandUpgrade(tier)
            assertEquals(BlockId.EMERALD_ORE, grid.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z))
        }
        assertEquals(BlockId.ALTAR_PEDESTAL, grid.getBlock(WorldGrid.ALTAR_X, WorldGrid.ALTAR_Y, WorldGrid.ALTAR_Z))
        assertEquals(BlockId.WATER, grid.getBlock(5, 0, 0))
    }

    @Test
    fun touchSettingsCodecRoundTripsModesTogglesAndPlacements() {
        val original = com.example.game.core.TouchSettings(
            controlMode = com.example.game.core.ControlMode.DPAD_TAP,
            splitControls = true,
            sensitivity = 78,
            autoJump = false,
            sprintUsingJoystick = false,
            staticJoystick = false,
            toggleCrouch = false,
            invertYAxis = true,
            leftyMode = true,
            globalScale = 1.25f,
            globalOpacity = 0.68f,
            placements = mapOf(
                com.example.game.core.HudElementId.JUMP to com.example.game.core.HudElementPlacement(42f, -35f, 1.3f, 0.8f),
                com.example.game.core.HudElementId.MOVEMENT to com.example.game.core.HudElementPlacement(-18f, 12f, 0.9f, 0.7f),
            ),
        )
        val raw = com.example.game.core.TouchSettingsCodec.serialize(original)
        val decoded = com.example.game.core.TouchSettingsCodec.deserialize(raw)
        assertEquals(original.controlMode, decoded.controlMode)
        assertEquals(original.splitControls, decoded.splitControls)
        assertEquals(original.sensitivity, decoded.sensitivity)
        assertEquals(original.autoJump, decoded.autoJump)
        assertEquals(original.sprintUsingJoystick, decoded.sprintUsingJoystick)
        assertEquals(original.staticJoystick, decoded.staticJoystick)
        assertEquals(original.toggleCrouch, decoded.toggleCrouch)
        assertEquals(original.invertYAxis, decoded.invertYAxis)
        assertEquals(original.leftyMode, decoded.leftyMode)
        assertEquals(original.globalScale, decoded.globalScale, 0.001f)
        assertEquals(original.globalOpacity, decoded.globalOpacity, 0.001f)
        val jump = decoded.placementFor(com.example.game.core.HudElementId.JUMP)
        assertEquals(42f, jump.offsetX, 0.001f)
        assertEquals(-35f, jump.offsetY, 0.001f)
        assertEquals(1.3f, jump.scale, 0.001f)
        assertEquals(0.8f, jump.opacity, 0.001f)
    }

    @Test
    fun touchControlModeCrosshairAndTapFlagsMatchSpec() {
        val cross = com.example.game.core.TouchSettings(controlMode = com.example.game.core.ControlMode.JOYSTICK_CROSSHAIR)
        assertTrue(cross.shouldShowCrosshair())
        assertFalse(cross.isTapToInteract())

        val joyTap = com.example.game.core.TouchSettings(controlMode = com.example.game.core.ControlMode.JOYSTICK_TAP)
        assertFalse(joyTap.shouldShowCrosshair())
        assertTrue(joyTap.isTapToInteract())

        val dpadClassic = com.example.game.core.TouchSettings(controlMode = com.example.game.core.ControlMode.DPAD_TAP, splitControls = false)
        assertFalse(dpadClassic.shouldShowCrosshair())
        assertTrue(dpadClassic.isTapToInteract())

        val dpadSplit = com.example.game.core.TouchSettings(controlMode = com.example.game.core.ControlMode.DPAD_TAP, splitControls = true)
        assertTrue(dpadSplit.shouldShowCrosshair())
        assertTrue(dpadSplit.isTapToInteract())

        assertEquals(0.06f, com.example.game.core.TouchSettings.sensitivityToMultiplier(0), 0.001f)
        assertEquals(0.60f, com.example.game.core.TouchSettings.sensitivityToMultiplier(100), 0.001f)
    }

    @Test
    fun dpadDiagonalSlideAndDeadzoneWork() {
        val dead = com.example.game.core.TouchInputMath.dpadDirectionForOffset(0.05f, -0.08f)
        assertEquals(0f, dead.first, 0.001f)
        assertEquals(0f, dead.second, 0.001f)

        val fwd = com.example.game.core.TouchInputMath.dpadDirectionForOffset(0.0f, 0.9f)
        assertEquals(0f, fwd.first, 0.001f)
        assertEquals(1f, fwd.second, 0.001f)

        val diag = com.example.game.core.TouchInputMath.dpadDirectionForOffset(0.7f, 0.7f)
        assertEquals(0.7071f, diag.first, 0.01f)
        assertEquals(0.7071f, diag.second, 0.01f)
    }

    @Test
    fun unprojectNdcRayPointsForwardForIdentityInvVp() {
        val identity = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
        val (origin, dir) = com.example.game.core.TouchInputMath.unprojectNdcRay(identity, 0f, 0f)
        assertEquals(0f, origin[0], 0.001f)
        assertEquals(0f, origin[1], 0.001f)
        assertEquals(-1f, origin[2], 0.001f)
        assertEquals(0f, dir[0], 0.001f)
        assertEquals(0f, dir[1], 0.001f)
        assertEquals(1f, dir[2], 0.001f)
    }
}
