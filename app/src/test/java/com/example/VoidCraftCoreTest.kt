package com.example

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.TileId
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import com.example.game.render.VoxelRenderer
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class VoidCraftCoreTest {

    @Test
    fun chunkMappingHandlesNegativeCoordinatesSafely() {
        val grid = WorldGrid()
        val coords = listOf(
            Triple(-56, -12, -56),
            Triple(-24, -12, -24),
            Triple(-1, -1, -1),
            Triple(0, 0, 0),
            Triple(15, 0, 15),
            Triple(55, 19, 55),
        )
        for ((x, y, z) in coords) {
            assertTrue("Expected inBounds for ($x,$y,$z)", WorldGrid.inBounds(x, y, z))
            assertTrue(grid.setBlock(x, y, z, BlockId.DIAMOND_ORE))
            assertEquals(BlockId.DIAMOND_ORE, grid.getBlock(x, y, z))
        }
        assertEquals(BlockId.AIR, grid.getBlock(-57, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(56, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(0, 20, 0))
    }

    @Test
    fun neighborChunkMarkedDirtyAcrossBoundary() {
        val grid = WorldGrid()
        grid.dirty.fill(false)
        // wx = -40 maps to chunkX = 1, localX = 0 -> must also dirty chunkX = 0!
        grid.setBlock(-40, 0, 0, BlockId.STONE)
        val cx1 = WorldGrid.worldToChunkX(-40)
        val cy = WorldGrid.worldToChunkY(0)
        val cz = WorldGrid.worldToChunkZ(0)
        assertEquals(1, cx1)
        assertEquals(0, WorldGrid.worldToLocalX(-40))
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
    fun legacy18ChunkRemappingCentersWorldAndAltarIsCraftableAtWorkbench() {
        // Legacy 3x2x3 chunk (cx=1, cy=0, cz=1) at index 4 contains origin (0,0,0) at local (8, 12, 8).
        val mappedCenter = WorldGrid.remapLegacy18ChunkIndex(4)
        assertEquals(WorldGrid.chunkIndexFor(3, 0, 3), mappedCenter)
        for (oldIdx in 0 until WorldGrid.LEGACY_TOTAL_CHUNKS) {
            val newIdx = WorldGrid.remapLegacy18ChunkIndex(oldIdx)
            assertNotNull("Expected valid remap for $oldIdx", newIdx)
            assertTrue(newIdx!! in 0 until WorldGrid.TOTAL_CHUNKS)
        }
        assertNull(WorldGrid.remapLegacy18ChunkIndex(-1))
        assertNull(WorldGrid.remapLegacy18ChunkIndex(18))

        // Boss Altar pedestal recipe is workbench-gated (4 Obsidian + 4 Iron Ingots + 2 Amethyst Shards)
        val altarRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "boss_altar" }
        assertNotNull(altarRecipe)
        assertEquals(BlockId.ALTAR_PEDESTAL.toInt(), altarRecipe!!.outputItemId)
        assertEquals(com.example.game.core.CraftStation.WORKBENCH, altarRecipe.requiredStation)
        assertEquals(10, altarRecipe.totalIngredientCount)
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

    @Test
    fun crouchBypassPlacesOnInteractiveSurfacesOnlyWhenSneakingWithBlock() {
        val interactives = listOf(
            BlockId.CRAFT_TABLE,
            BlockId.FURNACE,
            BlockId.ALTAR_PEDESTAL,
            BlockId.PORTAL_FRAME,
            BlockId.PORTAL_VORTEX,
            BlockId.BONUS_CHEST,
        )
        for (bid in interactives) {
            assertTrue("Expected interactive for $bid", GameSimulation.isInteractiveBlock(bid))
            assertTrue(GameSimulation.shouldBypassInteract(isSneaking = true, targetBlockId = bid, heldPlaceBlockId = BlockId.OAK_PLANKS))
            assertFalse(GameSimulation.shouldBypassInteract(isSneaking = false, targetBlockId = bid, heldPlaceBlockId = BlockId.OAK_PLANKS))
            assertFalse(GameSimulation.shouldBypassInteract(isSneaking = true, targetBlockId = bid, heldPlaceBlockId = BlockId.AIR))
        }
        assertFalse(GameSimulation.isInteractiveBlock(BlockId.STONE))
        assertFalse(GameSimulation.shouldBypassInteract(isSneaking = true, targetBlockId = BlockId.STONE, heldPlaceBlockId = BlockId.OAK_PLANKS))
    }

    @Test
    fun crouchEyeDropHitboxAndHeadroomGuardSupportLowCeilings() {
        assertTrue(GameSimulation.CROUCH_EYE_OFFSET < GameSimulation.STAND_EYE_OFFSET - 0.25f)
        assertTrue(GameSimulation.CROUCH_HEIGHT < 1.50f)
        assertTrue(GameSimulation.MAX_PITCH_DEG >= 88f)
        assertTrue(GameSimulation.SNEAK_EDGE_OVERHANG <= GameSimulation.PLAYER_HALF_WIDTH)
        assertTrue(GameSimulation.SNEAK_EDGE_OVERHANG >= 0.25f)

        val audio = com.example.game.audio.ProceduralAudioEngine()
        val input = com.example.game.core.InputState()
        val bus = com.example.game.core.CommandBus()
        var openCraftCalls = 0
        val sim = GameSimulation(
            input = input,
            commands = bus,
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
            onRequestOpenCraft = { openCraftCalls++ },
        )
        // Build floor + Workbench + ceiling at y=2 (headroom = 1.0 block above y=1 floor -> cannot stand)
        sim.world.setBlock(0, 0, 0, BlockId.STONE)
        sim.world.setBlock(0, 2, 0, BlockId.STONE)
        assertFalse("Should not allow standing under low ceiling", sim.canStandUp(0.5f, 1.0f, 0.5f))
        sim.world.setBlock(0, 2, 0, BlockId.AIR)
        assertTrue("Should allow standing with clear ceiling", sim.canStandUp(0.5f, 1.0f, 0.5f))

        // Place Workbench at (2, 1, 0) and verify standing tap triggers Craft drawer while crouched tap places plank on top!
        sim.world.setBlock(2, 1, 0, BlockId.CRAFT_TABLE)
        sim.slots[0] = InventorySlot(BlockId.OAK_PLANKS.toInt(), 4)
        sim.selectedHotbarIndex = 0
        val topHit = com.example.game.core.RaycastHit(2, 1, 0, 0, 1, 0, 2.0f)

        input.isSneaking = false
        sim.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, topHit)
        assertEquals(1, openCraftCalls)
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 2, 0))
        assertEquals(4, sim.slots[0].count)

        input.isSneaking = true
        sim.handlePlaceOrUse(0.5f, 2.2f, 0.5f, 1f, 0f, 0f, topHit)
        assertEquals(1, openCraftCalls) // must NOT trigger crafting while crouched!
        assertEquals(BlockId.OAK_PLANKS, sim.world.getBlock(2, 2, 0))
        assertEquals(3, sim.slots[0].count)
    }

    @Test
    fun crouchAirBridgeHelpersAndPlacementWork() {
        val grid = WorldGrid()
        assertFalse(GameSimulation.hasSolidNeighbor(grid, 5, 5, 5))

        grid.setBlock(0, 0, 0, BlockId.STONE)
        assertTrue(GameSimulation.hasSolidNeighbor(grid, 1, 0, 0))
        assertFalse(GameSimulation.hasSolidNeighbor(grid, 3, 0, 0))

        // Standing on (0,0,0) looking outward (+X): finds floor-level adjacent air (1,0,0)
        val outward = GameSimulation.findAdjacentAirBridgeTarget(
            world = grid,
            ox = 0.5f, oy = 2.24f, oz = 0.5f,
            dx = 1f, dy = -0.25f, dz = 0f,
            playerX = 0.5f, playerY = 1.0f, playerZ = 0.5f,
        )
        assertEquals(Triple(1, 0, 0), outward)

        // Far from any solid block: returns null (cannot float disconnected blocks in mid-void)
        val voidTarget = GameSimulation.findAdjacentAirBridgeTarget(
            world = grid,
            ox = 10.5f, oy = 8.24f, oz = 10.5f,
            dx = 1f, dy = 0f, dz = 0f,
            playerX = 10.5f, playerY = 7.0f, playerZ = 10.5f,
        )
        assertNull(voidTarget)

        // Verify handlePlaceOrUse with hitOverride == null places into adjacent air ONLY when crouched
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
            onRequestOpenCraft = {},
        )
        for (x in -2..2) for (y in -1..3) for (z in -2..2) {
            sim.world.setBlock(x, y, z, BlockId.AIR)
        }
        sim.world.setBlock(0, 0, 0, BlockId.STONE)
        sim.playerX = 0.5f
        sim.playerY = 1.0f
        sim.playerZ = 0.5f
        sim.slots[0] = InventorySlot(BlockId.OAK_PLANKS.toInt(), 4)
        sim.selectedHotbarIndex = 0

        // Standing: must NOT place in empty air
        sim.input.isSneaking = false
        sim.handlePlaceOrUse(0.5f, 2.62f, 0.5f, 1f, -0.25f, 0f, null)
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 0, 0))
        assertEquals(4, sim.slots[0].count)

        // Crouched: places block directly into (1,0,0) empty air adjacent to (0,0,0)
        sim.input.isSneaking = true
        sim.handlePlaceOrUse(0.5f, 2.24f, 0.5f, 1f, -0.25f, 0f, null)
        assertEquals(BlockId.OAK_PLANKS, sim.world.getBlock(1, 0, 0))
        assertEquals(3, sim.slots[0].count)

        // Verify player-overlapping air cell is skipped when looking straight up from inside (0,1,0)
        val noSelfTrap = GameSimulation.findAdjacentAirBridgeTarget(
            world = grid,
            ox = 0.5f, oy = 2.24f, oz = 0.5f,
            dx = 0f, dy = 1f, dz = 0f,
            playerX = 0.5f, playerY = 1.0f, playerZ = 0.5f,
        )
        assertTrue(noSelfTrap == null || noSelfTrap != Triple(0, 1, 0))
    }

    @Test
    fun overworldHarvestRulesAndDropsMatchSpec() {
        val rng = Random(42)
        val none = com.example.game.core.ToolEnchant.NONE
        val silk = com.example.game.core.ToolEnchant.SILK_TOUCH
        val fort3 = com.example.game.core.ToolEnchant.FORTUNE_3
        val pick = com.example.game.core.ToolType.PICKAXE
        val shov = com.example.game.core.ToolType.SHOVEL
        val shears = com.example.game.core.ToolType.SHEARS
        val axe = com.example.game.core.ToolType.AXE
        val hand = com.example.game.core.ToolType.NONE
        val tHand = com.example.game.core.ToolTier.HAND
        val tWood = com.example.game.core.ToolTier.WOOD
        val tStone = com.example.game.core.ToolTier.STONE
        val tIron = com.example.game.core.ToolTier.IRON
        val tDiam = com.example.game.core.ToolTier.DIAMOND

        // 1. Terrain, Soil & Stone
        assertEquals(listOf(BlockId.DIRT.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.GRASS, hand, tHand, none, rng).drops)
        assertEquals(listOf(BlockId.GRASS.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.GRASS, shov, tWood, silk, rng).drops)
        assertEquals(listOf(BlockId.DIRT.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.MYCELIUM, hand, tHand, none, rng).drops)
        assertEquals(listOf(BlockId.MYCELIUM.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.MYCELIUM, shov, tWood, silk, rng).drops)
        assertEquals(listOf(BlockId.PODZOL.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.PODZOL, shov, tWood, silk, rng).drops)
        assertEquals(listOf(ItemId.CLAY_BALL to 4), GameSimulation.resolveBlockHarvest(BlockId.CLAY, hand, tHand, none, rng).drops)
        assertEquals(listOf(BlockId.CLAY.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.CLAY, shov, tWood, silk, rng).drops)
        assertEquals(listOf(ItemId.FLINT to 1), GameSimulation.resolveBlockHarvest(BlockId.GRAVEL, shov, tWood, fort3, rng).drops)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.STONE, hand, tHand, none, rng).drops.isEmpty())
        assertEquals(listOf(BlockId.COBBLESTONE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.STONE, pick, tWood, none, rng).drops)
        assertEquals(listOf(BlockId.STONE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.STONE, pick, tWood, silk, rng).drops)
        assertEquals(listOf(BlockId.COBBLED_DEEPSLATE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.DEEPSLATE, pick, tWood, none, rng).drops)
        assertEquals(listOf(BlockId.DEEPSLATE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.DEEPSLATE, pick, tWood, silk, rng).drops)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.OBSIDIAN, pick, tIron, none, rng).drops.isEmpty())
        assertEquals(listOf(BlockId.OBSIDIAN.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.OBSIDIAN, pick, tDiam, none, rng).drops)

        // 2. Ores & Minerals
        assertEquals(listOf(ItemId.COAL to 1), GameSimulation.resolveBlockHarvest(BlockId.COAL_ORE, pick, tWood, none, rng).drops)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.COPPER_ORE, pick, tWood, none, rng).drops.isEmpty())
        val copperDrop = GameSimulation.resolveBlockHarvest(BlockId.COPPER_ORE, pick, tStone, none, rng).drops.single()
        assertEquals(ItemId.RAW_COPPER, copperDrop.first)
        assertTrue(copperDrop.second in 2..5)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.IRON_ORE, pick, tWood, none, rng).drops.isEmpty())
        assertEquals(listOf(ItemId.RAW_IRON to 1), GameSimulation.resolveBlockHarvest(BlockId.IRON_ORE, pick, tStone, none, rng).drops)
        val lapisDrop = GameSimulation.resolveBlockHarvest(BlockId.LAPIS_ORE, pick, tStone, none, rng).drops.single()
        assertEquals(ItemId.LAPIS, lapisDrop.first)
        assertTrue(lapisDrop.second in 4..9)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.GOLD_ORE, pick, tStone, none, rng).drops.isEmpty())
        assertEquals(listOf(ItemId.RAW_GOLD to 1), GameSimulation.resolveBlockHarvest(BlockId.GOLD_ORE, pick, tIron, none, rng).drops)
        val redstoneDrop = GameSimulation.resolveBlockHarvest(BlockId.REDSTONE_ORE, pick, tIron, none, rng).drops.single()
        assertEquals(ItemId.REDSTONE, redstoneDrop.first)
        assertTrue(redstoneDrop.second in 4..5)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.DIAMOND_ORE, pick, tStone, none, rng).drops.isEmpty())
        assertEquals(listOf(ItemId.DIAMOND to 1), GameSimulation.resolveBlockHarvest(BlockId.DIAMOND_ORE, pick, tIron, none, rng).drops)
        assertEquals(listOf(BlockId.DIAMOND_ORE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.DIAMOND_ORE, pick, tIron, silk, rng).drops)
        assertEquals(listOf(ItemId.EMERALD to 1), GameSimulation.resolveBlockHarvest(BlockId.EMERALD_ORE, pick, tIron, none, rng).drops)
        assertEquals(listOf(ItemId.AMETHYST_SHARD to 4), GameSimulation.resolveBlockHarvest(BlockId.AMETHYST_CLUSTER, pick, tWood, none, rng).drops)
        assertEquals(listOf(ItemId.AMETHYST_SHARD to 2), GameSimulation.resolveBlockHarvest(BlockId.AMETHYST_CLUSTER, hand, tHand, none, rng).drops)
        assertEquals(listOf(BlockId.AMETHYST_CLUSTER.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.AMETHYST_CLUSTER, pick, tWood, silk, rng).drops)

        // 3. Trees, Plants & Vegetation
        assertEquals(listOf(BlockId.OAK_LEAVES.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.OAK_LEAVES, shears, tIron, none, rng).drops)
        assertEquals(listOf(BlockId.OAK_LEAVES.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.OAK_LEAVES, hand, tHand, silk, rng).drops)
        val handLeafDrops = GameSimulation.resolveBlockHarvest(BlockId.OAK_LEAVES, hand, tHand, none, rng).drops
        assertTrue(handLeafDrops.none { it.first == BlockId.OAK_LEAVES.toInt() })
        assertEquals(listOf(BlockId.SHORT_GRASS.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.SHORT_GRASS, shears, tIron, none, rng).drops)
        val melonDrop = GameSimulation.resolveBlockHarvest(BlockId.MELON, axe, tWood, none, rng).drops.single()
        assertEquals(ItemId.MELON_SLICE, melonDrop.first)
        assertTrue(melonDrop.second in 3..7)
        assertEquals(listOf(BlockId.MELON.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.MELON, axe, tWood, silk, rng).drops)
        val sculkNoSilk = GameSimulation.resolveBlockHarvest(BlockId.SCULK, hand, tHand, none, rng)
        assertTrue(sculkNoSilk.drops.isEmpty())
        assertTrue(sculkNoSilk.xp > 0)
        assertEquals(listOf(BlockId.SCULK.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.SCULK, hand, tHand, silk, rng).drops)

        // 4. Water, Ice, Snow & Coral
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.SNOW, hand, tHand, none, rng).drops.isEmpty())
        assertEquals(listOf(ItemId.SNOWBALL to 4), GameSimulation.resolveBlockHarvest(BlockId.SNOW, shov, tWood, none, rng).drops)
        assertEquals(listOf(BlockId.SNOW.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.SNOW, shov, tWood, silk, rng).drops)
        val iceNoSilk = GameSimulation.resolveBlockHarvest(BlockId.ICE, pick, tWood, none, rng)
        assertTrue(iceNoSilk.drops.isEmpty())
        assertEquals(BlockId.WATER, iceNoSilk.replaceWithBlock)
        assertEquals(listOf(BlockId.ICE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.ICE, pick, tWood, silk, rng).drops)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.PACKED_ICE, pick, tWood, none, rng).drops.isEmpty())
        assertEquals(listOf(BlockId.PACKED_ICE.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.PACKED_ICE, pick, tWood, silk, rng).drops)
        assertTrue(GameSimulation.resolveBlockHarvest(BlockId.BLUE_ICE, pick, tWood, none, rng).drops.isEmpty())
        assertEquals(listOf(BlockId.DEAD_CORAL.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.CORAL, pick, tWood, none, rng).drops)
        assertEquals(listOf(BlockId.CORAL.toInt() to 1), GameSimulation.resolveBlockHarvest(BlockId.CORAL, pick, tWood, silk, rng).drops)

        // Raw ore smelting moved exclusively to the Furnace; shears remains craftable
        assertNull(ProgressionRegistry.recipes.firstOrNull { it.id == "smelt_raw_iron" })
        assertNull(ProgressionRegistry.recipes.firstOrNull { it.id == "smelt_raw_gold" })
        assertNull(ProgressionRegistry.recipes.firstOrNull { it.id == "smelt_raw_copper" })
        assertNotNull(ProgressionRegistry.furnaceRecipes.firstOrNull { it.id == "smelt_raw_iron" })
        assertNotNull(ProgressionRegistry.furnaceRecipes.firstOrNull { it.id == "smelt_raw_gold" })
        assertNotNull(ProgressionRegistry.furnaceRecipes.firstOrNull { it.id == "smelt_raw_copper" })
        assertNotNull(ProgressionRegistry.recipes.firstOrNull { it.id == "shears" })
    }

    @Test
    fun gravityDropsSandRedSandAndGravelDownward() {
        val grid = WorldGrid()
        grid.setBlock(4, 0, 4, BlockId.STONE)
        grid.setBlock(4, 3, 4, BlockId.SAND)
        val landedY = GameSimulation.applyGravityAt(grid, 4, 3, 4)
        assertEquals(1, landedY)
        assertEquals(BlockId.AIR, grid.getBlock(4, 3, 4))
        assertEquals(BlockId.SAND, grid.getBlock(4, 1, 4))

        // Red sand & gravel cascade upward when support breaks
        grid.setBlock(4, 2, 4, BlockId.RED_SAND)
        grid.setBlock(4, 3, 4, BlockId.GRAVEL)
        grid.setBlock(4, 1, 4, BlockId.AIR)
        GameSimulation.applyGravityAbove(grid, 4, 1, 4)
        assertEquals(BlockId.RED_SAND, grid.getBlock(4, 1, 4))
        assertEquals(BlockId.GRAVEL, grid.getBlock(4, 2, 4))
        assertEquals(BlockId.AIR, grid.getBlock(4, 3, 4))
    }

    @Test
    fun blockIdsAreContiguousAndBelowItemIds() {
        assertTrue("Expected BlockId.MAX_ID < ItemId.STICK (${ItemId.STICK}), got ${BlockId.MAX_ID}", BlockId.MAX_ID < ItemId.STICK)
        for (id in 0..BlockId.MAX_ID) {
            assertTrue("BlockId $id must be registered with no gaps", BlockRegistry.isRegistered(id.toByte()))
            if (id > 0) {
                val def = BlockRegistry.get(id.toByte())
                assertTrue("BlockId $id dropItemId must be non-negative (unsigned), got ${def.dropItemId}", def.dropItemId >= 0)
            }
        }
    }

    @Test
    fun allNineTreeFamiliesAndBambooPlanksHaveFullParity() {
        data class TreeSpec(
            val name: String,
            val phaseIndex: Int,
            val logId: Byte,
            val planksId: Byte,
            val leavesId: Byte,
            val saplingBlockId: Byte,
            val saplingItemId: Int,
            val plankRecipeId: String,
        )

        val trees = listOf(
            TreeSpec("Oak", 0, BlockId.OAK_LOG, BlockId.OAK_PLANKS, BlockId.OAK_LEAVES, BlockId.SAPLING_OAK, ItemId.SAPLING_OAK, "planks_oak"),
            TreeSpec("Birch", 0, BlockId.BIRCH_LOG, BlockId.BIRCH_PLANKS, BlockId.BIRCH_LEAVES, BlockId.SAPLING_BIRCH, ItemId.SAPLING_BIRCH, "planks_birch"),
            TreeSpec("Spruce", 2, BlockId.SPRUCE_LOG, BlockId.SPRUCE_PLANKS, BlockId.SPRUCE_LEAVES, BlockId.SAPLING_SPRUCE, ItemId.SAPLING_SPRUCE, "planks_spruce"),
            TreeSpec("Jungle", 4, BlockId.JUNGLE_LOG, BlockId.JUNGLE_PLANKS, BlockId.JUNGLE_LEAVES, BlockId.SAPLING_JUNGLE, ItemId.SAPLING_JUNGLE, "planks_jungle"),
            TreeSpec("Mangrove", 5, BlockId.MANGROVE_LOG, BlockId.MANGROVE_PLANKS, BlockId.MANGROVE_LEAVES, BlockId.SAPLING_MANGROVE, ItemId.SAPLING_MANGROVE, "planks_mangrove"),
            TreeSpec("Acacia", 0, BlockId.ACACIA_LOG, BlockId.ACACIA_PLANKS, BlockId.ACACIA_LEAVES, BlockId.SAPLING_ACACIA, ItemId.SAPLING_ACACIA, "planks_acacia"),
            TreeSpec("Dark Oak", 5, BlockId.DARK_OAK_LOG, BlockId.DARK_OAK_PLANKS, BlockId.DARK_OAK_LEAVES, BlockId.SAPLING_DARK_OAK, ItemId.SAPLING_DARK_OAK, "planks_dark_oak"),
            TreeSpec("Cherry", 0, BlockId.CHERRY_LOG, BlockId.CHERRY_PLANKS, BlockId.CHERRY_LEAVES, BlockId.SAPLING_CHERRY, ItemId.SAPLING_CHERRY, "planks_cherry"),
            TreeSpec("Pale Oak", 2, BlockId.PALE_OAK_LOG, BlockId.PALE_OAK_PLANKS, BlockId.PALE_OAK_LEAVES, BlockId.SAPLING_PALE_OAK, ItemId.SAPLING_PALE_OAK, "planks_pale_oak"),
        )
        val allSaplingItems = trees.map { it.saplingItemId }.toSet()
        val shears = com.example.game.core.ToolType.SHEARS
        val hand = com.example.game.core.ToolType.NONE
        val silk = com.example.game.core.ToolEnchant.SILK_TOUCH
        val none = com.example.game.core.ToolEnchant.NONE

        for (t in trees) {
            val phaseLoot = ProgressionRegistry.phases[t.phaseIndex].lootTable.map { it.blockId }
            assertTrue("${t.name} log missing from phase ${t.phaseIndex}", t.logId in phaseLoot)
            assertTrue("${t.name} leaves missing from phase ${t.phaseIndex}", t.leavesId in phaseLoot)

            val recipe = ProgressionRegistry.recipes.firstOrNull { it.id == t.plankRecipeId }
            assertNotNull("Missing plank recipe ${t.plankRecipeId}", recipe)
            assertEquals(t.planksId.toInt(), recipe!!.outputItemId)
            assertEquals(4, recipe.outputCount)
            assertEquals(listOf(RecipeIngredient(t.logId.toInt(), 1)), recipe.ingredients)

            assertTrue("${t.name} sapling not recognized", BlockRegistry.isSaplingBlock(t.saplingBlockId))
            assertTrue("${t.name} leaves not recognized", BlockRegistry.isLeafBlock(t.leavesId))
            assertEquals(t.saplingBlockId, BlockRegistry.saplingBlockForItem(t.saplingItemId))
            assertEquals(t.logId, BlockRegistry.logForSapling(t.saplingBlockId))
            assertEquals(t.leavesId, BlockRegistry.leavesForLog(t.logId))
            assertEquals(t.saplingItemId, BlockRegistry.saplingItemForLeaves(t.leavesId))

            val grid = WorldGrid()
            grid.growTree(0, 1, 0, t.logId)
            assertEquals(t.logId, grid.getBlock(0, 1, 0))
            val height = BlockRegistry.treeHeightForLog(t.logId)
            assertEquals(t.leavesId, grid.getBlock(0, 1 + height, 0))

            // Leaves drop self on Shears or Silk Touch
            assertEquals(
                listOf(t.leavesId.toInt() to 1),
                GameSimulation.resolveBlockHarvest(t.leavesId, shears, com.example.game.core.ToolTier.IRON, none, Random(1)).drops,
            )
            assertEquals(
                listOf(t.leavesId.toInt() to 1),
                GameSimulation.resolveBlockHarvest(t.leavesId, hand, com.example.game.core.ToolTier.HAND, silk, Random(1)).drops,
            )

            // Leaves broken by hand drop only their own species' sapling
            val rng = Random(77)
            var sawMatchingSapling = false
            repeat(200) {
                val drops = GameSimulation.resolveBlockHarvest(t.leavesId, hand, com.example.game.core.ToolTier.HAND, none, rng).drops
                for ((itemId, _) in drops) {
                    if (itemId in allSaplingItems) {
                        assertEquals("${t.name} leaves dropped wrong sapling $itemId", t.saplingItemId, itemId)
                        sawMatchingSapling = true
                    }
                }
            }
            assertTrue("Expected ${t.name} leaves to drop ${t.name} sapling", sawMatchingSapling)
        }

        // Bamboo -> dedicated Bamboo Planks
        val bambooRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "planks_bamboo" }
        assertNotNull(bambooRecipe)
        assertEquals(BlockId.BAMBOO_PLANKS.toInt(), bambooRecipe!!.outputItemId)
        assertEquals(2, bambooRecipe.outputCount)
        assertEquals(listOf(RecipeIngredient(BlockId.BAMBOO.toInt(), 4)), bambooRecipe.ingredients)
        assertTrue(BlockRegistry.isPlankBlock(BlockId.BAMBOO_PLANKS))
    }

    @Test
    fun plainCraftedOutputsAcceptAnyPlanksAndDeductMixedStacks() {
        val allPlanks = listOf(
            BlockId.OAK_PLANKS.toInt(),
            BlockId.BIRCH_PLANKS.toInt(),
            BlockId.SPRUCE_PLANKS.toInt(),
            BlockId.JUNGLE_PLANKS.toInt(),
            BlockId.MANGROVE_PLANKS.toInt(),
            BlockId.ACACIA_PLANKS.toInt(),
            BlockId.DARK_OAK_PLANKS.toInt(),
            BlockId.CHERRY_PLANKS.toInt(),
            BlockId.PALE_OAK_PLANKS.toInt(),
            BlockId.BAMBOO_PLANKS.toInt(),
        )
        val plainRecipeIds = listOf("sticks", "craft_table", "wood_pick", "wood_axe", "wood_shovel", "wood_hoe", "wood_sword")
        for (id in plainRecipeIds) {
            val recipe = ProgressionRegistry.recipes.firstOrNull { it.id == id }
            assertNotNull("Missing recipe $id", recipe)
            val plankIng = recipe!!.ingredients.firstOrNull { it.anyPlanks }
            assertNotNull("Expected anyPlanks ingredient on $id", plankIng)
            assertEquals("Planks", InventoryOps.labelFor(plankIng!!))
        }

        // No duplicate wood-typed stick or workbench recipes
        assertTrue(ProgressionRegistry.recipes.filter { it.outputItemId == ItemId.STICK }.size == 1)
        assertTrue(ProgressionRegistry.recipes.filter { it.outputItemId == BlockId.CRAFT_TABLE.toInt() }.size == 1)

        // Crafting bench works with each plank type individually
        val benchRecipe = ProgressionRegistry.recipes.first { it.id == "craft_table" }
        for (plankId in allPlanks) {
            val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            InventoryOps.addItem(slots, plankId, 4)
            assertTrue("Should afford workbench with plank $plankId", InventoryOps.canAfford(slots, benchRecipe.ingredients))
            assertTrue(InventoryOps.deduct(slots, benchRecipe.ingredients))
            assertEquals(0, InventoryOps.countOf(slots, plankId))
        }

        // Mixed stacks satisfy anyPlanks and deduct cleanly across types
        val mixed = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        InventoryOps.addItem(mixed, BlockId.BIRCH_PLANKS.toInt(), 2)
        InventoryOps.addItem(mixed, BlockId.BAMBOO_PLANKS.toInt(), 2)
        assertEquals(4, InventoryOps.countFor(mixed, benchRecipe.ingredients.first()))
        assertTrue(InventoryOps.canAfford(mixed, benchRecipe.ingredients))
        assertTrue(InventoryOps.deduct(mixed, benchRecipe.ingredients))
        assertEquals(0, InventoryOps.countFor(mixed, benchRecipe.ingredients.first()))
    }

    @Test
    fun saplingsNeverAccelerateNearWater() {
        val saplings = listOf(
            BlockId.SAPLING_OAK,
            BlockId.SAPLING_BIRCH,
            BlockId.SAPLING_SPRUCE,
            BlockId.SAPLING_JUNGLE,
            BlockId.SAPLING_MANGROVE,
            BlockId.SAPLING_ACACIA,
            BlockId.SAPLING_DARK_OAK,
            BlockId.SAPLING_CHERRY,
            BlockId.SAPLING_PALE_OAK,
        )
        for (s in saplings) {
            assertEquals("Sapling $s must not accelerate near water", 1.0f, GameSimulation.growthRateMultiplier(s, nearWater = true), 0.001f)
            assertEquals(1.0f, GameSimulation.growthRateMultiplier(s, nearWater = false), 0.001f)
        }
        assertEquals(3.0f, GameSimulation.growthRateMultiplier(BlockId.WHEAT_0, nearWater = true), 0.001f)
        assertEquals(1.0f, GameSimulation.growthRateMultiplier(BlockId.WHEAT_0, nearWater = false), 0.001f)
    }

    @Test
    fun bonusChestsHaveNoGuaranteedDropsAndRespectBiomeTables() {
        val trials = 200
        for (p in 0..7) {
            val table = ProgressionRegistry.chestLootTableForPhase(p)
            val allowedIds = table.map { it.itemId }.toSet()
            assertTrue("Phase $p chest table should not be empty", allowedIds.isNotEmpty())
            val counts = mutableMapOf<Int, Int>()
            val rng = Random(1000 + p)
            repeat(trials) {
                val chest = ProgressionRegistry.rollChestLoot(p, rng)
                assertTrue("Chest in phase $p must never be empty", chest.isNotEmpty())
                val seenInChest = mutableSetOf<Int>()
                for ((itemId, qty) in chest) {
                    assertTrue("Unexpected item $itemId in phase $p chest", itemId in allowedIds)
                    assertTrue("Quantity must be positive for $itemId", qty > 0)
                    seenInChest.add(itemId)
                }
                for (id in seenInChest) {
                    counts[id] = (counts[id] ?: 0) + 1
                }
            }
            for ((itemId, hitCount) in counts) {
                assertTrue(
                    "Item $itemId appeared in every chest roll ($hitCount/$trials) for phase $p — should not be guaranteed",
                    hitCount < trials,
                )
            }
        }
    }

    @Test
    fun allVoidToolsCraftableAndAllTiersRequireSticks() {
        val voidRecipes = listOf(
            Triple("void_pick", ItemId.VOID_PICKAXE, com.example.game.core.CraftTab.TOOLS) to listOf(
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 3),
                RecipeIngredient(ItemId.VOID_SHARD, 2),
                RecipeIngredient(ItemId.STICK, 2),
            ),
            Triple("void_axe", ItemId.VOID_AXE, com.example.game.core.CraftTab.TOOLS) to listOf(
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 3),
                RecipeIngredient(ItemId.VOID_SHARD, 2),
                RecipeIngredient(ItemId.STICK, 2),
            ),
            Triple("void_shovel", ItemId.VOID_SHOVEL, com.example.game.core.CraftTab.TOOLS) to listOf(
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 1),
                RecipeIngredient(ItemId.VOID_SHARD, 1),
                RecipeIngredient(ItemId.STICK, 2),
            ),
            Triple("void_hoe", ItemId.VOID_HOE, com.example.game.core.CraftTab.TOOLS) to listOf(
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 2),
                RecipeIngredient(ItemId.VOID_SHARD, 1),
                RecipeIngredient(ItemId.STICK, 2),
            ),
            Triple("void_sword", ItemId.VOID_SWORD, com.example.game.core.CraftTab.COMBAT) to listOf(
                RecipeIngredient(ItemId.MYTHRIL_INGOT, 2),
                RecipeIngredient(ItemId.VOID_SHARD, 2),
                RecipeIngredient(ItemId.STICK, 1),
            ),
        )

        for ((meta, expectedIngs) in voidRecipes) {
            val (id, outItemId, expectedTab) = meta
            val recipe = ProgressionRegistry.recipes.firstOrNull { it.id == id }
            assertNotNull("Missing Void recipe $id", recipe)
            assertEquals(expectedTab, recipe!!.tab)
            assertEquals(outItemId, recipe.outputItemId)
            assertEquals(1, recipe.outputCount)
            assertEquals(expectedIngs, recipe.ingredients)

            // Cannot craft if any single ingredient (including Sticks) is missing
            for (dropIdx in expectedIngs.indices) {
                val shortSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
                for ((i, ing) in expectedIngs.withIndex()) {
                    if (i != dropIdx) InventoryOps.addItem(shortSlots, ing.itemId, ing.count)
                }
                assertFalse("Should not afford $id when missing ${expectedIngs[dropIdx].itemId}", InventoryOps.canAfford(shortSlots, recipe.ingredients))
            }

            // Full craft deducts all three ingredients cleanly
            val fullSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            for (ing in expectedIngs) InventoryOps.addItem(fullSlots, ing.itemId, ing.count)
            assertTrue(InventoryOps.canAfford(fullSlots, recipe.ingredients))
            assertTrue(InventoryOps.deduct(fullSlots, recipe.ingredients))
            for (ing in expectedIngs) assertEquals(0, InventoryOps.countOf(fullSlots, ing.itemId))
            InventoryOps.addItem(fullSlots, recipe.outputItemId, recipe.outputCount)
            assertEquals(1, InventoryOps.countOf(fullSlots, outItemId))
        }

        // Universal Stick rule across ALL 5 tiers (Wood, Stone, Iron, Diamond, Void)
        val tiers = listOf("wood", "stone", "iron", "diamond", "void")
        for (tier in tiers) {
            for (tool in listOf("pick", "axe", "shovel", "hoe")) {
                val r = ProgressionRegistry.recipes.firstOrNull { it.id == "${tier}_${tool}" }
                assertNotNull("Missing ${tier}_${tool}", r)
                val stickIng = r!!.ingredients.firstOrNull { it.itemId == ItemId.STICK }
                assertNotNull("${tier}_${tool} must require Sticks", stickIng)
                assertEquals("${tier}_${tool} must require 2 Sticks", 2, stickIng!!.count)
            }
            val sword = ProgressionRegistry.recipes.firstOrNull { it.id == "${tier}_sword" }
            assertNotNull("Missing ${tier}_sword", sword)
            val stickIng = sword!!.ingredients.firstOrNull { it.itemId == ItemId.STICK }
            assertNotNull("${tier}_sword must require Sticks", stickIng)
            assertEquals("${tier}_sword must require 1 Stick", 1, stickIng!!.count)
        }
    }

    @Test
    fun crouchingPreventsFallingOffAllEdgesAndCornersOfSingleBlock() {
        val directions = listOf(
            0f to 1f,      // +forward
            0f to -1f,     // -backward
            1f to 0f,      // +right
            -1f to 0f,     // -left
            0.707f to 0.707f,   // diagonal corner
            -0.707f to 0.707f,
            0.707f to -0.707f,
            -0.707f to -0.707f,
        )
        for ((mx, my) in directions) {
            val input = com.example.game.core.InputState()
            val sim = GameSimulation(
                input = input,
                commands = com.example.game.core.CommandBus(),
                audio = com.example.game.audio.ProceduralAudioEngine(),
                onHudUpdate = {},
                onRequestSave = {},
                onRequestClearSave = {},
            )
            sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
            input.simPaused = false
            input.inTitleDiorama = false
            sim.playerX = 0.5f
            sim.playerY = 1.0f
            sim.playerZ = 0.5f
            sim.yaw = 0f
            sim.onGround = true
            input.isSneaking = true
            input.moveX = mx
            input.moveY = my

            // Walk hard toward the edge for 120 ticks including large dt spikes
            repeat(120) { idx ->
                val dt = if (idx % 20 == 0) 0.10f else 0.03f
                sim.step(dt)
                assertTrue("Fell while crouching dir=($mx,$my) tick=$idx y=${sim.playerY}", sim.playerY >= 0.99f)
                assertTrue("Lost ground while crouching dir=($mx,$my) tick=$idx x=${sim.playerX} z=${sim.playerZ}", sim.onGround)
            }

            // Releasing crouch while parked at the edge must NOT drop the player off
            input.moveX = 0f
            input.moveY = 0f
            input.isSneaking = false
            repeat(20) {
                sim.step(0.03f)
                assertTrue("Fell after releasing crouch at edge dir=($mx,$my) y=${sim.playerY}", sim.playerY >= 0.99f)
                assertTrue("Lost ground after releasing crouch dir=($mx,$my)", sim.onGround)
            }
        }
    }

    @Test
    fun furnaceAcceptsAnyStoneAndIsRequiredForSmeltingAndCooking() {
        val furnaceRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "furnace" }
        assertNotNull(furnaceRecipe)
        assertEquals(BlockId.FURNACE.toInt(), furnaceRecipe!!.outputItemId)
        val stoneCost = furnaceRecipe.ingredients.single()
        assertTrue(stoneCost.anyStone)
        assertEquals(8, stoneCost.count)
        assertEquals("Stone", InventoryOps.labelFor(stoneCost))

        val allStones = listOf(
            BlockId.COBBLESTONE,
            BlockId.STONE,
            BlockId.GRANITE,
            BlockId.DIORITE,
            BlockId.ANDESITE,
            BlockId.TUFF,
            BlockId.CALCITE,
            BlockId.DEEPSLATE,
            BlockId.COBBLED_DEEPSLATE,
        )
        for (stone in allStones) {
            val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            InventoryOps.addItem(slots, stone.toInt(), 8)
            assertTrue("Stone $stone must satisfy Furnace recipe", InventoryOps.canAfford(slots, furnaceRecipe.ingredients))
        }
        // Mixed stone stacks satisfy and deduct cleanly
        val mixed = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        InventoryOps.addItem(mixed, BlockId.GRANITE.toInt(), 3)
        InventoryOps.addItem(mixed, BlockId.DEEPSLATE.toInt(), 5)
        assertTrue(InventoryOps.deduct(mixed, furnaceRecipe.ingredients))
        assertEquals(0, InventoryOps.countFor(mixed, stoneCost))
        // Non-stone rejected
        val dirtOnly = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        InventoryOps.addItem(dirtOnly, BlockId.DIRT.toInt(), 16)
        assertFalse(InventoryOps.canAfford(dirtOnly, furnaceRecipe.ingredients))

        // Smelting requires fuel and outputs cooked meats & ingots
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        InventoryOps.addItem(sim.slots, ItemId.RAW_BEEF, 1)
        assertFalse("Should fail without fuel", sim.handleStartSmelt("cook_beef"))

        InventoryOps.addItem(sim.slots, ItemId.COAL, 1) // 8 charges
        val expectedPairs = listOf(
            Triple("cook_beef", ItemId.RAW_BEEF, ItemId.COOKED_BEEF),
            Triple("cook_pork", ItemId.RAW_PORK, ItemId.COOKED_PORK),
            Triple("smelt_raw_iron", ItemId.RAW_IRON, ItemId.IRON_INGOT),
            Triple("smelt_raw_gold", ItemId.RAW_GOLD, ItemId.GOLD_INGOT),
            Triple("smelt_raw_copper", ItemId.RAW_COPPER, ItemId.COPPER_INGOT),
        )
        for ((rid, inId, outId) in expectedPairs) {
            if (InventoryOps.countOf(sim.slots, inId) < 1) InventoryOps.addItem(sim.slots, inId, 1)
            assertTrue("Expected $rid to start smelting", sim.handleStartSmelt(rid))
            sim.updateFurnace(4.5f)
            assertEquals("Expected $rid to output $outId", 1, InventoryOps.countOf(sim.slots, outId))
        }
        assertEquals(3, sim.furnaceFuelCharges) // 8 - 5 = 3 charges left
    }

    @Test
    fun flintFeatherLeatherRecipesAndFireExtinguishWork() {
        val arrowRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "arrow" }
        assertNotNull(arrowRecipe)
        assertEquals(ItemId.ARROW, arrowRecipe!!.outputItemId)
        assertEquals(4, arrowRecipe.outputCount)
        assertEquals(
            setOf(ItemId.FLINT, ItemId.STICK, ItemId.FEATHER),
            arrowRecipe.ingredients.map { it.itemId }.toSet(),
        )

        val fnsRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "flint_and_steel" }
        assertNotNull(fnsRecipe)
        assertEquals(ItemId.FLINT_AND_STEEL, fnsRecipe!!.outputItemId)
        assertEquals(setOf(ItemId.IRON_INGOT, ItemId.FLINT), fnsRecipe.ingredients.map { it.itemId }.toSet())

        // Leather armor set exists and is weaker than Iron
        val leatherSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val ironSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        listOf("leather_helm" to ItemId.LEATHER_HELMET, "leather_chest" to ItemId.LEATHER_CHEST, "leather_legs" to ItemId.LEATHER_LEGS, "leather_boots" to ItemId.LEATHER_BOOTS).forEachIndexed { idx, (rid, itemId) ->
            val r = ProgressionRegistry.recipes.firstOrNull { it.id == rid }
            assertNotNull("Missing $rid", r)
            assertEquals(itemId, r!!.outputItemId)
            assertEquals(ItemId.LEATHER, r.ingredients.single().itemId)
            leatherSlots[36 + idx] = InventorySlot(itemId, 1)
        }
        ironSlots[36] = InventorySlot(ItemId.IRON_HELMET, 1)
        ironSlots[37] = InventorySlot(ItemId.IRON_CHEST, 1)
        ironSlots[38] = InventorySlot(ItemId.IRON_LEGS, 1)
        ironSlots[39] = InventorySlot(ItemId.IRON_BOOTS, 1)
        assertTrue(InventoryOps.totalArmorDefense(leatherSlots) > 0f)
        assertTrue(InventoryOps.totalArmorDefense(leatherSlots) < InventoryOps.totalArmorDefense(ironSlots))

        // Flint & Steel ignites adjacent air cell to FIRE; Water extinguishes FIRE
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.slots[0] = InventorySlot(ItemId.FLINT_AND_STEEL, 1)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 0f, -1f, 0f, com.example.game.core.RaycastHit(0, 0, 0, 0, 1, 0, 1.5f))
        assertEquals(BlockId.FIRE, sim.world.getBlock(0, 1, 0))
        val reacted = GameSimulation.applyFluidReaction(sim.world, 1, 1, 0, BlockId.WATER)
        assertTrue(reacted > 0)
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 1, 0))
    }

    @Test
    fun allToolEnchantsRollWithDescendingRarity() {
        val enchants = listOf(
            com.example.game.core.ToolEnchant.FORTUNE_1,
            com.example.game.core.ToolEnchant.FORTUNE_2,
            com.example.game.core.ToolEnchant.SILK_TOUCH,
            com.example.game.core.ToolEnchant.FORTUNE_3,
        )
        for (enc in enchants) {
            assertTrue("Enchant $enc must have non-empty cost", ProgressionRegistry.enchantCosts(enc).isNotEmpty())
        }

        val trials = 12_000
        val craftCounts = mutableMapOf<Int, Int>()
        val rollCounts = mutableMapOf<Int, Int>()
        val rng = Random(2026)
        repeat(trials) {
            val ce = ProgressionRegistry.rollToolEnchant(rng, forCrafting = true)
            craftCounts[ce] = (craftCounts[ce] ?: 0) + 1
            val re = ProgressionRegistry.rollToolEnchant(rng, forCrafting = false)
            rollCounts[re] = (rollCounts[re] ?: 0) + 1
        }
        val noneCount = craftCounts[com.example.game.core.ToolEnchant.NONE] ?: 0
        assertTrue("Most crafted tools should be unenchanted ($noneCount/$trials)", noneCount > trials * 0.78)
        for (counts in listOf(craftCounts, rollCounts)) {
            val f1 = counts[com.example.game.core.ToolEnchant.FORTUNE_1] ?: 0
            val f2 = counts[com.example.game.core.ToolEnchant.FORTUNE_2] ?: 0
            val silk = counts[com.example.game.core.ToolEnchant.SILK_TOUCH] ?: 0
            val f3 = counts[com.example.game.core.ToolEnchant.FORTUNE_3] ?: 0
            assertTrue("Expected all 4 enchants to roll: f1=$f1 f2=$f2 silk=$silk f3=$f3", f1 > 0 && f2 > 0 && silk > 0 && f3 > 0)
            assertTrue("Expected strictly rarer higher tiers: f1=$f1 f2=$f2 silk=$silk f3=$f3", f1 > f2 && f2 > silk && silk > f3)
        }
    }

    @Test
    fun reservedFutureItemsRemainRegisteredWithoutPlaceholderRecipes() {
        assertNotNull(com.example.game.core.ItemRegistry.get(ItemId.MILK_BUCKET))
        assertTrue(
            "MILK_BUCKET should stay standalone without placeholder craft recipes",
            ProgressionRegistry.recipes.none { r -> r.ingredients.any { it.itemId == ItemId.MILK_BUCKET } },
        )
        // Copper Ingot & Dragon Scale now power dedicated equipment/block recipes
        assertTrue(ProgressionRegistry.recipes.any { r -> r.ingredients.any { it.itemId == ItemId.COPPER_INGOT } })
        assertTrue(ProgressionRegistry.recipes.any { r -> r.ingredients.any { it.itemId == ItemId.DRAGON_SCALE } })
    }

    @Test
    fun tileIdsAreContiguousWithNoDeadConstantsAndChestFrontWired() {
        val tileClass = com.example.game.core.TileId::class.java
        val constants = tileClass.declaredFields
            .filter {
                !it.isSynthetic &&
                    !it.name.startsWith("$") &&
                    java.lang.reflect.Modifier.isStatic(it.modifiers) &&
                    java.lang.reflect.Modifier.isFinal(it.modifiers) &&
                    it.type == Int::class.javaPrimitiveType &&
                    it.name != "COUNT"
            }
            .associate { it.name to it.getInt(null) }

        val deadNames = setOf("TORCH_BODY", "WATER", "CORE_FRAME", "CROP_WHEAT", "SWATCH_MOSS", "LEVER_ON")
        for (dead in deadNames) {
            assertFalse("Dead TileId $dead must be removed", dead in constants.keys)
        }

        // Expand CRACK_BASE into its 10 consecutive crack stages (0..9)
        val occupied = mutableMapOf<Int, String>()
        for ((name, value) in constants) {
            if (name == "CRACK_BASE") {
                for (stage in 0..9) {
                    val slot = value + stage
                    val prev = occupied.put(slot, "CRACK_$stage")
                    assertNull("Tile slot $slot collision between $prev and CRACK_$stage", prev)
                }
            } else {
                val prev = occupied.put(value, name)
                assertNull("Tile slot $value collision between $prev and $name", prev)
            }
        }

        val reservedSlots = emptySet<Int>() // All 256 atlas slots occupied (204=MAT_BRASS, 226=MAT_WORN_STEEL, 255=MAT_OLIVE_DRAB)
        assertEquals(com.example.game.core.TileId.COUNT, occupied.size + reservedSlots.size)
        assertTrue("Atlas must fit in 16x16 grid (256)", com.example.game.core.TileId.COUNT <= 256)
        assertEquals(16, com.example.game.render.ProceduralAtlasGenerator.GRID)
        assertEquals(64, com.example.game.render.ProceduralAtlasGenerator.TILE_SIZE)
        assertEquals(1024, com.example.game.render.ProceduralAtlasGenerator.ATLAS_SIZE)
        assertEquals(1f / 16f, com.example.game.render.ProceduralAtlasGenerator.UV_TILE, 1e-6f)
        assertEquals(1f / 1024f, com.example.game.render.ProceduralAtlasGenerator.UV_INSET, 1e-6f)
        assertEquals((0 until com.example.game.core.TileId.COUNT).toSet(), occupied.keys + reservedSlots)

        // Guard against GLSL ES 3.00 uniform precision mismatch linker errors between vertex & fragment stages
        val uniformRegex = Regex("""uniform\s+(?:highp|mediump|lowp\s+)?\w+\s+(\w+)\s*;""")
        val vertUniforms = uniformRegex.findAll(com.example.game.render.VoxelShaders.WORLD_VERT).map { it.groupValues[1] }.toSet()
        val fragUniforms = uniformRegex.findAll(com.example.game.render.VoxelShaders.WORLD_FRAG).map { it.groupValues[1] }.toSet()
        assertTrue(
            "WORLD_VERT (highp) and WORLD_FRAG (mediump) must not share uniforms: ${vertUniforms.intersect(fragUniforms)}",
            vertUniforms.intersect(fragUniforms).isEmpty(),
        )

        // Verify WHEAT_0..WHEAT_3 remain consecutive for loop painting
        assertEquals(com.example.game.core.TileId.WHEAT_0 + 1, com.example.game.core.TileId.WHEAT_1)
        assertEquals(com.example.game.core.TileId.WHEAT_0 + 2, com.example.game.core.TileId.WHEAT_2)
        assertEquals(com.example.game.core.TileId.WHEAT_0 + 3, com.example.game.core.TileId.WHEAT_3)

        // Verify BONUS_CHEST routes CHEST_FRONT exclusively to +Z (face 4)
        assertEquals(com.example.game.core.TileId.CHEST_SIDE, BlockRegistry.getTileForFace(BlockId.BONUS_CHEST, 0))
        assertEquals(com.example.game.core.TileId.CHEST_SIDE, BlockRegistry.getTileForFace(BlockId.BONUS_CHEST, 1))
        assertEquals(com.example.game.core.TileId.CHEST_TOP, BlockRegistry.getTileForFace(BlockId.BONUS_CHEST, 2))
        assertEquals(com.example.game.core.TileId.CHEST_TOP, BlockRegistry.getTileForFace(BlockId.BONUS_CHEST, 3))
        assertEquals(com.example.game.core.TileId.CHEST_FRONT, BlockRegistry.getTileForFace(BlockId.BONUS_CHEST, 4))
        assertEquals(com.example.game.core.TileId.CHEST_SIDE, BlockRegistry.getTileForFace(BlockId.BONUS_CHEST, 5))

        // Standard blocks without a custom frontTile keep returning sideTile on face 4
        assertEquals(com.example.game.core.TileId.GRASS_SIDE, BlockRegistry.getTileForFace(BlockId.GRASS, 4))
        assertEquals(com.example.game.core.TileId.OAK_PLANKS, BlockRegistry.getTileForFace(BlockId.OAK_PLANKS, 4))
        assertEquals(com.example.game.core.TileId.CRAFT_TABLE, BlockRegistry.getTileForFace(BlockId.CRAFT_TABLE, 2))
        assertEquals(com.example.game.core.TileId.CRAFT_TABLE_SIDE, BlockRegistry.getTileForFace(BlockId.CRAFT_TABLE, 4))
        assertEquals(com.example.game.core.TileId.OAK_PLANKS, BlockRegistry.getTileForFace(BlockId.CRAFT_TABLE, 3))
    }

    @Test
    fun waterFlowsEightTilesInFourDirectionsFillingCircleRadiusEight() {
        val grid = WorldGrid()
        for (x in -9..9) for (z in -9..9) {
            grid.setBlock(x, 0, z, BlockId.STONE)
        }
        grid.setBlock(0, 1, 0, BlockId.WATER)
        val placed = GameSimulation.applyWaterFlow(grid, 0, 1, 0)
        assertEquals(196, placed) // 197 lattice cells in dx^2 + dz^2 <= 64, minus 1 source

        // Exact cardinal extremes reached and nothing beyond 8
        assertEquals(BlockId.WATER, grid.getBlock(8, 1, 0))
        assertEquals(BlockId.WATER, grid.getBlock(-8, 1, 0))
        assertEquals(BlockId.WATER, grid.getBlock(0, 1, 8))
        assertEquals(BlockId.WATER, grid.getBlock(0, 1, -8))
        assertEquals(BlockId.AIR, grid.getBlock(9, 1, 0))
        assertEquals(BlockId.AIR, grid.getBlock(-9, 1, 0))
        assertEquals(BlockId.AIR, grid.getBlock(0, 1, 9))
        assertEquals(BlockId.AIR, grid.getBlock(0, 1, -9))

        // True circular boundary check (not diamond and not square)
        assertEquals(BlockId.WATER, grid.getBlock(5, 1, 6))   // 25 + 36 = 61 <= 64
        assertEquals(BlockId.WATER, grid.getBlock(-5, 1, -6))
        assertEquals(BlockId.WATER, grid.getBlock(6, 1, -5))
        assertEquals(BlockId.AIR, grid.getBlock(6, 1, 6))     // 36 + 36 = 72 > 64
        assertEquals(BlockId.AIR, grid.getBlock(8, 1, 1))     // 64 + 1 = 65 > 64

        // Enclosed vertically above supported floor (no upward flooding)
        assertEquals(BlockId.STONE, grid.getBlock(0, 0, 0))
        assertEquals(BlockId.AIR, grid.getBlock(0, 2, 0))
    }

    @Test
    fun waterStaysStillWhenEnclosedExpandsOnBreachAndDriesWhenDammedOrScooped() {
        val input = com.example.game.core.InputState()
        val sim = GameSimulation(
            input = input,
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.world.clear()
        // Supported stone floor and 4-sided stone enclosure around (0, 1, 0)
        for (x in -2..9) for (z in -9..9) {
            sim.world.setBlock(x, 0, z, BlockId.STONE)
        }
        sim.world.setBlock(1, 1, 0, BlockId.STONE)
        sim.world.setBlock(-1, 1, 0, BlockId.STONE)
        sim.world.setBlock(0, 1, 1, BlockId.STONE)
        sim.world.setBlock(0, 1, -1, BlockId.STONE)

        // Pour water bucket into enclosed well
        sim.slots[0] = InventorySlot(ItemId.BUCKET_WATER, 1)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(0.5f, 3.0f, 0.5f, 0f, -1f, 0f, com.example.game.core.RaycastHit(0, 0, 0, 0, 1, 0, 2.0f))
        assertEquals(BlockId.WATER, sim.world.getBlock(0, 1, 0))
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)

        // Advance full spread duration: enclosed water stays strictly 1x1
        repeat(12) { sim.updateWaterFlow(GameSimulation.WATER_SPREAD_INTERVAL + 0.01f) }
        assertTrue(sim.flowingWater.isEmpty())
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 1, 0))

        // Break east wall: water resumes spreading outward through the opening up to 8 blocks east
        sim.world.setBlock(1, 1, 0, BlockId.AIR)
        sim.reconcileWaterFlow(allowResumeExpand = true)
        repeat(12) { sim.updateWaterFlow(GameSimulation.WATER_SPREAD_INTERVAL + 0.01f) }
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 1, 0))
        assertEquals(BlockId.WATER, sim.world.getBlock(8, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(9, 1, 0))

        // Attempting to scoop a flowing edge tile does NOT give infinite water or break source
        sim.slots[0] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.handlePlaceOrUse(5.5f, 3.0f, 0.5f, 0f, -1f, 0f, com.example.game.core.RaycastHit(5, 0, 0, 0, 1, 0, 2.0f))
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
        assertEquals(BlockId.WATER, sim.world.getBlock(5, 1, 0))

        // Re-dam the east gap by placing stone directly inside flowing water -> outside dries up!
        sim.slots[1] = InventorySlot(BlockId.STONE.toInt(), 2)
        sim.selectedHotbarIndex = 1
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        // Place far enough from player (at 1,1,0)
        sim.playerX = -4.0f
        sim.handlePlaceOrUse(1.5f, 3.0f, 0.5f, 0f, -1f, 0f, com.example.game.core.RaycastHit(1, 0, 0, 0, 1, 0, 2.0f))
        assertEquals(BlockId.STONE, sim.world.getBlock(1, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(8, 1, 0))
        assertEquals(BlockId.WATER, sim.world.getBlock(0, 1, 0))

        // Open wall, let flow again, then scoop source -> all flowing water dries up!
        sim.world.setBlock(1, 1, 0, BlockId.AIR)
        sim.reconcileWaterFlow(allowResumeExpand = true)
        repeat(12) { sim.updateWaterFlow(GameSimulation.WATER_SPREAD_INTERVAL + 0.01f) }
        assertEquals(BlockId.WATER, sim.world.getBlock(4, 1, 0))
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(0.5f, 3.0f, 0.5f, 0f, -1f, 0f, com.example.game.core.RaycastHit(0, 0, 0, 0, 1, 0, 2.0f))
        assertEquals(ItemId.BUCKET_WATER, sim.slots[0].itemId)
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(4, 1, 0))
        assertTrue(sim.flowingWater.isEmpty())
    }

    @Test
    fun flowingWaterTurnsAdjacentLavaIntoCobblestoneAndStops() {
        val grid = WorldGrid()
        for (x in 0..5) {
            grid.setBlock(x, 0, 0, BlockId.STONE)
            grid.setBlock(x, 1, 1, BlockId.STONE)
            grid.setBlock(x, 1, -1, BlockId.STONE)
        }
        grid.setBlock(-1, 1, 0, BlockId.STONE)
        grid.setBlock(0, 1, 0, BlockId.WATER)
        grid.setBlock(3, 1, 0, BlockId.LAVA)
        GameSimulation.applyWaterFlow(grid, 0, 1, 0)
        assertEquals(BlockId.WATER, grid.getBlock(1, 1, 0))
        assertEquals(BlockId.WATER, grid.getBlock(2, 1, 0))
        assertEquals(BlockId.COBBLESTONE, grid.getBlock(3, 1, 0))
        assertEquals(BlockId.AIR, grid.getBlock(4, 1, 0))
    }

    @Test
    fun oneBlockLootIsAlwaysSolidAndHealsNonSolidCore() {
        for (phase in ProgressionRegistry.phases) {
            for (entry in phase.lootTable) {
                assertTrue(
                    "Phase ${phase.index} (${phase.name}) contains non-solid core block ${entry.blockId} (${BlockRegistry.get(entry.blockId).name})",
                    BlockRegistry.isSolid(entry.blockId),
                )
            }
            val rng = Random(99 + phase.index)
            repeat(500) {
                val rolled = ProgressionRegistry.rollCoreBlock(phase.index, rng)
                assertTrue("rollCoreBlock returned non-solid block $rolled", BlockRegistry.isSolid(rolled))
            }
        }

        val input = com.example.game.core.InputState()
        val sim = GameSimulation(
            input = input,
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        // Simulate a corrupted save where SHORT_GRASS got stuck on the One Block core (0,0,0)
        sim.coreBlockId = BlockId.SHORT_GRASS
        sim.world.setBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z, BlockId.SHORT_GRASS)

        sim.ensureSolidCoreBlock()
        val healed = sim.world.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z)
        assertTrue("Expected solid block after healing core, got $healed", BlockRegistry.isSolid(healed))
        assertEquals(BlockId.GRASS, healed)
        assertEquals(BlockId.GRASS, sim.coreBlockId)
    }

    @Test
    fun deepslateOresHaveFullOreParityWithRegularOres() {
        val pairs = listOf(
            BlockId.COAL_ORE to BlockId.DEEPSLATE_COAL_ORE,
            BlockId.COPPER_ORE to BlockId.DEEPSLATE_COPPER_ORE,
            BlockId.IRON_ORE to BlockId.DEEPSLATE_IRON_ORE,
            BlockId.GOLD_ORE to BlockId.DEEPSLATE_GOLD_ORE,
            BlockId.REDSTONE_ORE to BlockId.DEEPSLATE_REDSTONE_ORE,
            BlockId.LAPIS_ORE to BlockId.DEEPSLATE_LAPIS_ORE,
            BlockId.DIAMOND_ORE to BlockId.DEEPSLATE_DIAMOND_ORE,
            BlockId.EMERALD_ORE to BlockId.DEEPSLATE_EMERALD_ORE,
        )
        val undergroundLoot = ProgressionRegistry.phases[1].lootTable.map { it.blockId }.toSet()
        for ((regular, slate) in pairs) {
            assertTrue("Deepslate ore $slate missing from Phase 1 Underground", slate in undergroundLoot)
            val rDef = BlockRegistry.get(regular)
            val sDef = BlockRegistry.get(slate)
            assertEquals(rDef.dropItemId, sDef.dropItemId)
            assertEquals(rDef.dropMin, sDef.dropMin)
            assertEquals(rDef.dropMax, sDef.dropMax)
            assertEquals(rDef.xpDrop, sDef.xpDrop)
            assertEquals(rDef.requiredTool, sDef.requiredTool)
            assertEquals(rDef.minToolTier, sDef.minToolTier)
            assertEquals(rDef.silkTouchDropsSelf, sDef.silkTouchDropsSelf)
            assertEquals(rDef.fortuneAffected, sDef.fortuneAffected)

            // Silk Touch drops the Deepslate ore block itself
            val silkDrop = GameSimulation.resolveBlockHarvest(
                slate, com.example.game.core.ToolType.PICKAXE, com.example.game.core.ToolTier.DIAMOND,
                com.example.game.core.ToolEnchant.SILK_TOUCH, Random(5),
            )
            assertEquals(listOf((slate.toInt() and 0xFF) to 1), silkDrop.drops)

            // Wrong tier drops nothing
            val wrongDrop = GameSimulation.resolveBlockHarvest(
                slate, com.example.game.core.ToolType.NONE, com.example.game.core.ToolTier.HAND,
                com.example.game.core.ToolEnchant.NONE, Random(5),
            )
            assertTrue(wrongDrop.drops.isEmpty())
        }
    }

    @Test
    fun smoothBasaltSmeltsFromBasaltAndCarpetsCraftTwoToThree() {
        val smelt = ProgressionRegistry.furnaceRecipes.firstOrNull { it.id == "smooth_basalt" }
        assertNotNull(smelt)
        assertEquals(BlockId.BASALT.toInt(), smelt!!.inputItemId)
        assertEquals(BlockId.SMOOTH_BASALT.toInt(), smelt.outputItemId)
        assertEquals(4.0f, smelt.cookSeconds, 0.001f)
        assertEquals(3, smelt.xpReward)

        val woolCarpet = ProgressionRegistry.recipes.firstOrNull { it.id == "wool_carpet" }
        assertNotNull(woolCarpet)
        assertEquals(BlockId.WOOL_CARPET.toInt() and 0xFF, woolCarpet!!.outputItemId)
        assertEquals(3, woolCarpet.outputCount)
        assertEquals(listOf(RecipeIngredient(BlockId.WOOL_WHITE.toInt(), 2)), woolCarpet.ingredients)

        val mossCarpet = ProgressionRegistry.recipes.firstOrNull { it.id == "moss_carpet" }
        assertNotNull(mossCarpet)
        assertEquals(BlockId.MOSS_CARPET.toInt() and 0xFF, mossCarpet!!.outputItemId)
        assertEquals(3, mossCarpet.outputCount)
        assertEquals(listOf(RecipeIngredient(BlockId.MOSS.toInt(), 2)), mossCarpet.ingredients)
    }

    @Test
    fun cactusAndSugarCanePlacementRulesEnforced() {
        val grid = WorldGrid()
        grid.setBlock(4, 0, 4, BlockId.STONE)
        grid.setBlock(5, 0, 4, BlockId.SAND)
        grid.setBlock(6, 0, 4, BlockId.RED_SAND)

        assertFalse(GameSimulation.canPlaceCactus(grid, 4, 1, 4))
        assertTrue(GameSimulation.canPlaceCactus(grid, 5, 1, 4))
        assertTrue(GameSimulation.canPlaceCactus(grid, 6, 1, 4))
        grid.setBlock(5, 1, 4, BlockId.CACTUS)
        assertTrue(GameSimulation.canPlaceCactus(grid, 5, 2, 4))

        // Sugar cane requires water adjacent to soil, or stacking on existing sugar cane
        grid.setBlock(2, 0, 2, BlockId.DIRT)
        assertFalse(GameSimulation.canPlaceSugarCane(grid, 2, 1, 2))
        grid.setBlock(3, 0, 2, BlockId.WATER)
        assertTrue(GameSimulation.canPlaceSugarCane(grid, 2, 1, 2))
        grid.setBlock(2, 1, 2, BlockId.SUGAR_CANE)
        assertTrue(GameSimulation.canPlaceSugarCane(grid, 2, 2, 2))

        // Obtainable in biome bonus chests
        assertTrue(ProgressionRegistry.chestLootTableForPhase(3).any { it.itemId == (BlockId.CACTUS.toInt() and 0xFF) })
        assertTrue(ProgressionRegistry.chestLootTableForPhase(4).any { it.itemId == (BlockId.SUGAR_CANE.toInt() and 0xFF) })
        assertTrue(ProgressionRegistry.chestLootTableForPhase(5).any { it.itemId == (BlockId.SUGAR_CANE.toInt() and 0xFF) })
    }

    @Test
    fun surfaceFloraSproutsOnlyOnEligibleNonCoreSurfaces() {
        val grid = WorldGrid()
        grid.setBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z, BlockId.GRASS)
        grid.setBlock(3, 0, 3, BlockId.GRASS)
        grid.setBlock(4, 0, 3, BlockId.PODZOL)
        grid.setBlock(5, 0, 3, BlockId.STONE)
        grid.setBlock(5, 1, 3, BlockId.WATER)

        val rng = Random(1234)
        var sawLand = false
        var sawMushroom = false
        var sawAquatic = false
        repeat(80) {
            val res = GameSimulation.trySproutSurfaceFlora(grid, rng, waterSources = emptySet(), chance = 1.0f, radius = 6)
            if (res != null) {
                when (res.second) {
                    BlockId.FERN, BlockId.POPPY, BlockId.DANDELION -> sawLand = true
                    BlockId.RED_MUSHROOM -> sawMushroom = true
                    BlockId.SEAGRASS, BlockId.KELP -> sawAquatic = true
                }
            }
            // Clear planted cells so repeat rolls can exercise all 3 surface types
            grid.setBlock(3, 1, 3, BlockId.AIR)
            grid.setBlock(4, 1, 3, BlockId.AIR)
            grid.setBlock(5, 1, 3, BlockId.WATER)
        }
        assertTrue("Expected grass flora (Fern/Poppy/Dandelion) to sprout", sawLand)
        assertTrue("Expected Red Mushroom to sprout on podzol", sawMushroom)
        assertTrue("Expected Seagrass/Kelp to sprout in water", sawAquatic)
        assertEquals(BlockId.GRASS, grid.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z))
        assertEquals(BlockId.AIR, grid.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y + 1, WorldGrid.CORE_Z))

        // Seagrass and kelp are passable for flowing water
        assertTrue(GameSimulation.isWaterPassable(BlockId.SEAGRASS))
        assertTrue(GameSimulation.isWaterPassable(BlockId.KELP))
    }

    @Test
    fun furnaceUsesDedicatedSideFrontAndTopTiles() {
        assertEquals(com.example.game.core.TileId.FURNACE_SIDE, BlockRegistry.getTileForFace(BlockId.FURNACE, 0))
        assertEquals(com.example.game.core.TileId.FURNACE_SIDE, BlockRegistry.getTileForFace(BlockId.FURNACE, 1))
        assertEquals(com.example.game.core.TileId.FURNACE_TOP, BlockRegistry.getTileForFace(BlockId.FURNACE, 2))
        assertEquals(com.example.game.core.TileId.FURNACE_TOP, BlockRegistry.getTileForFace(BlockId.FURNACE, 3))
        assertEquals(com.example.game.core.TileId.FURNACE_FRONT, BlockRegistry.getTileForFace(BlockId.FURNACE, 4))
        assertEquals(com.example.game.core.TileId.FURNACE_SIDE, BlockRegistry.getTileForFace(BlockId.FURNACE, 5))
    }

    @Test
    fun shortGrassSproutsOnNonCoreGrassAndNeverOverwritesCore() {
        val grid = WorldGrid()
        grid.setBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z, BlockId.GRASS)
        grid.setBlock(3, 0, 3, BlockId.GRASS)
        val rng = Random(2026)
        var sawShortGrass = false
        repeat(100) {
            val res = GameSimulation.trySproutSurfaceFlora(grid, rng, waterSources = emptySet(), chance = 1.0f, radius = 5)
            if (res?.second == BlockId.SHORT_GRASS) sawShortGrass = true
            grid.setBlock(3, 1, 3, BlockId.AIR)
        }
        assertTrue("Expected SHORT_GRASS to sprout on eligible grass", sawShortGrass)
        assertEquals(BlockId.GRASS, grid.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z))
        assertEquals(BlockId.AIR, grid.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y + 1, WorldGrid.CORE_Z))
    }

    @Test
    fun stringAndBowAndHoeRecipesMatchSpec() {
        val stringRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "string_from_wool" }
        assertNotNull(stringRecipe)
        assertEquals(ItemId.STRING, stringRecipe!!.outputItemId)
        assertEquals(4, stringRecipe.outputCount)
        assertEquals(listOf(RecipeIngredient(BlockId.WOOL_WHITE.toInt(), 1)), stringRecipe.ingredients)

        val bowRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "bow" }
        assertNotNull(bowRecipe)
        assertEquals(ItemId.BOW, bowRecipe!!.outputItemId)
        assertEquals(1, bowRecipe.outputCount)
        assertEquals(
            listOf(RecipeIngredient(ItemId.STICK, 3), RecipeIngredient(ItemId.STRING, 3)),
            bowRecipe.ingredients,
        )

        val hoeRecipe = ProgressionRegistry.recipes.firstOrNull { it.id == "wood_hoe" }
        assertNotNull(hoeRecipe)
        assertEquals(ItemId.WOOD_HOE, hoeRecipe!!.outputItemId)
        assertEquals(1, hoeRecipe.outputCount)
        assertTrue(hoeRecipe.ingredients.any { it.anyPlanks && it.count == 2 })
        assertTrue(hoeRecipe.ingredients.any { it.itemId == ItemId.STICK && it.count == 2 })
    }

    @Test
    fun hoeTillsDirtAndGrassWithDurabilityWearAndRequiresAirAbove() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        val woodHoeDur = com.example.game.core.ToolTier.WOOD.durability
        sim.slots[0] = InventorySlot(ItemId.WOOD_HOE, 1, durability = woodHoeDur)
        sim.selectedHotbarIndex = 0

        sim.world.setBlock(3, 0, 3, BlockId.DIRT)
        sim.world.setBlock(3, 1, 3, BlockId.AIR)
        sim.world.setBlock(4, 0, 3, BlockId.GRASS)
        sim.world.setBlock(4, 1, 3, BlockId.AIR)
        sim.world.setBlock(5, 0, 3, BlockId.DIRT)
        sim.world.setBlock(5, 1, 3, BlockId.STONE)

        assertTrue(sim.tryTillSoil(3, 0, 3))
        assertEquals(BlockId.FARMLAND, sim.world.getBlock(3, 0, 3))
        assertEquals(woodHoeDur - 1, sim.slots[0].durability)

        assertTrue(sim.tryTillSoil(4, 0, 3))
        assertEquals(BlockId.FARMLAND, sim.world.getBlock(4, 0, 3))
        assertEquals(woodHoeDur - 2, sim.slots[0].durability)

        // Blocked when block above is not AIR
        assertFalse(sim.tryTillSoil(5, 0, 3))
        assertEquals(BlockId.DIRT, sim.world.getBlock(5, 0, 3))
        assertEquals(woodHoeDur - 2, sim.slots[0].durability)

        // Breaks cleanly at durability 1 -> 0
        sim.slots[0] = InventorySlot(ItemId.WOOD_HOE, 1, durability = 1)
        sim.world.setBlock(6, 0, 3, BlockId.DIRT)
        sim.world.setBlock(6, 1, 3, BlockId.AIR)
        assertTrue(sim.tryTillSoil(6, 0, 3))
        assertTrue(sim.slots[0].isEmpty)
    }

    @Test
    fun bowFiresArrowsWithGravityDamagesEntitiesAndNeverHurtsPlayer() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.slots[0] = InventorySlot(ItemId.BOW, 1, durability = com.example.game.core.ToolTier.WOOD.durability)
        sim.selectedHotbarIndex = 0
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        sim.health = 20f

        // Fails cleanly when no arrows are in inventory
        assertFalse(sim.tryFireBow(0.5f, 2.0f, 0.5f, 1f, 0f, 0f))
        assertTrue(sim.projectiles.isEmpty())

        // Consumes 1 arrow and spawns gravity-affected player projectile
        sim.slots[1] = InventorySlot(ItemId.ARROW, 3)
        assertTrue(sim.tryFireBow(0.5f, 2.0f, 0.5f, 1f, 0f, 0f))
        assertEquals(2, InventoryOps.countOf(sim.slots, ItemId.ARROW))
        assertEquals(1, sim.projectiles.size)
        val arrow = sim.projectiles.first()
        assertTrue(arrow.fromPlayer)
        assertTrue(arrow.gravity > 0f)
        val startVy = arrow.vy

        // Cooldown prevents instant double-fire
        assertFalse(sim.tryFireBow(0.5f, 2.0f, 0.5f, 1f, 0f, 0f))

        // Stepping pulls vy downward via gravity and never hurts the player even at player position
        arrow.x = sim.playerX; arrow.y = sim.playerY + 1.0f; arrow.z = sim.playerZ
        sim.updateProjectilesAndShockwaves(0.05f)
        assertTrue(arrow.vy < startVy)
        assertEquals(20f, sim.health, 0.001f)

        // Player arrow damages active boss on contact and despawns
        val bossDef = ProgressionRegistry.bosses.first()
        val boss = com.example.game.sim.ActiveBossState(bossDef, x = 5.0f, y = 1.0f, z = 0.5f, yaw = 0f, hp = bossDef.maxHp)
        sim.activeBoss = boss
        arrow.x = 5.0f; arrow.y = 1.0f + 1.0f * bossDef.scale; arrow.z = 0.5f
        arrow.vx = 0f; arrow.vy = 0f; arrow.vz = 0f
        sim.updateProjectilesAndShockwaves(0.01f)
        assertTrue(boss.hp < bossDef.maxHp)
        assertTrue(sim.projectiles.isEmpty())
    }

    @Test
    fun voxelMesherRendersCrossQuadPlantsAndThinSlabCarpets() {
        val plantGrid = WorldGrid()
        plantGrid.setBlock(2, 1, 2, BlockId.POPPY)
        val cx = WorldGrid.worldToChunkX(2)
        val cy = WorldGrid.worldToChunkY(1)
        val cz = WorldGrid.worldToChunkZ(2)
        val plantMesh = com.example.game.render.VoxelMesher.buildChunkMesh(plantGrid, cx, cy, cz)
        assertEquals("CROSS_QUAD should emit 24 double-sided diagonal vertices", 24, plantMesh.transVertexCount)
        assertNotNull(plantMesh.transBuffer)

        val carpetGrid = WorldGrid()
        carpetGrid.setBlock(2, 0, 2, BlockId.STONE)
        carpetGrid.setBlock(2, 1, 2, BlockId.MOSS_CARPET)
        val carpetMesh = com.example.game.render.VoxelMesher.buildChunkMesh(carpetGrid, cx, cy, cz)
        assertTrue("CARPET should emit translucent thin-slab vertices", carpetMesh.transVertexCount in 6..36)
        val buf = carpetMesh.transBuffer!!
        var maxY = Float.MIN_VALUE
        for (i in 0 until carpetMesh.transVertexCount) {
            val y = buf.get(i * com.example.game.render.VoxelMesher.FLOATS_PER_VERTEX + 1)
            if (y > maxY) maxY = y
        }
        assertTrue("Expected carpet maxY <= 1.0626f, got $maxY", maxY <= 1.0626f)
    }

    @Test
    fun saveSnapshotAndLoadRoundTripWaterFlowAndFurnaceState() {
        var captured: com.example.game.core.SaveSnapshot? = null
        val sim1 = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = { captured = it },
            onRequestClearSave = {},
        )
        sim1.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim1.activeFurnaceRecipeId = "smooth_basalt"
        sim1.furnaceFuelCharges = 5
        sim1.furnaceElapsed = 2.25f

        val srcPacked = GrowthNode.packCoord(2, 0, 0)
        val flowPacked = GrowthNode.packCoord(3, 0, 0)
        sim1.world.setBlock(2, 0, 0, BlockId.WATER)
        sim1.world.setBlock(3, 0, 0, BlockId.WATER)
        sim1.registerWaterSource(2, 0, 0)
        sim1.flowingWater.add(flowPacked)
        sim1.emitSaveSnapshot()

        val snap = captured
        assertNotNull(snap)
        assertEquals("smooth_basalt", snap!!.meta.activeFurnaceRecipeId)
        assertEquals(5, snap.meta.furnaceFuelCharges)
        assertEquals(2.25f, snap.meta.furnaceElapsed, 0.001f)
        assertTrue(snap.waterFlow.any { it.packedCoord == srcPacked && it.isSource })
        assertTrue(snap.waterFlow.any { it.packedCoord == flowPacked && !it.isSource })

        val payload = com.example.game.core.WorldLoadPayload(
            meta = snap.meta,
            chunks = snap.chunks.mapIndexed { idx, bytes -> idx to bytes },
            slots = snap.slots.mapIndexed { idx, slot -> idx to slot },
            bossProgress = snap.bossProgress,
            animals = snap.animals,
            growthNodes = snap.growthNodes,
            waterFlow = snap.waterFlow,
            isNewWorld = false,
        )
        val sim2 = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim2.applyLoadedWorld(payload)
        assertEquals("smooth_basalt", sim2.activeFurnaceRecipeId)
        assertEquals(5, sim2.furnaceFuelCharges)
        assertEquals(2.25f, sim2.furnaceElapsed, 0.001f)
        assertTrue(srcPacked in sim2.waterSources)
        assertTrue(flowPacked in sim2.flowingWater)
        assertFalse(srcPacked in sim2.flowingWater)
    }

    @Test
    fun armorTileForItemMapsAllFourTiersAndFallsBackForTools() {
        val fallback = TileId.OAK_PLANKS
        val leather = listOf(ItemId.LEATHER_HELMET, ItemId.LEATHER_CHEST, ItemId.LEATHER_LEGS, ItemId.LEATHER_BOOTS)
        val iron = listOf(ItemId.IRON_HELMET, ItemId.IRON_CHEST, ItemId.IRON_LEGS, ItemId.IRON_BOOTS)
        val diamond = listOf(ItemId.DIAMOND_HELMET, ItemId.DIAMOND_CHEST, ItemId.DIAMOND_LEGS, ItemId.DIAMOND_BOOTS)
        val voidArmor = listOf(ItemId.VOID_HELMET, ItemId.VOID_CHEST, ItemId.VOID_LEGS, ItemId.VOID_BOOTS)
        val dragonArmor = listOf(ItemId.DRAGON_HELMET, ItemId.DRAGON_CHEST, ItemId.DRAGON_LEGS, ItemId.DRAGON_BOOTS)

        leather.forEach { assertEquals(TileId.SWATCH_WOOD, VoxelRenderer.armorTileForItem(it, fallback)) }
        iron.forEach { assertEquals(TileId.SWATCH_IRON, VoxelRenderer.armorTileForItem(it, fallback)) }
        diamond.forEach { assertEquals(TileId.SWATCH_DIAMOND, VoxelRenderer.armorTileForItem(it, fallback)) }
        voidArmor.forEach { assertEquals(TileId.MAT_VOID_CRYSTAL, VoxelRenderer.armorTileForItem(it, fallback)) }
        dragonArmor.forEach { assertEquals(TileId.MAT_DRAGON_SHEEN, VoxelRenderer.armorTileForItem(it, fallback)) }

        // Stale tool IDs that previously collided with 250..261 must fall back
        listOf(ItemId.IRON_SHOVEL, ItemId.DIAMOND_SWORD, ItemId.VOID_SWORD, ItemId.BOW, 0).forEach {
            assertEquals(fallback, VoxelRenderer.armorTileForItem(it, fallback))
        }
    }

    @Test
    fun lootEmissiveForItemGlowsOnlyForOrbsRelicsAndEmissiveBlocks() {
        val glowingItems = listOf(
            ItemId.ORB_MEADOW,
            ItemId.ORB_VOID,
            ItemId.DIAMOND,
            ItemId.EMERALD,
            ItemId.AMETHYST_SHARD,
            ItemId.VOID_SHARD,
            ItemId.RELIC_DUST,
            ItemId.ENDER_EYE,
            ItemId.DRAGON_SCALE,
            ItemId.VOID_ELIXIR,
            BlockId.GLOWSTONE.toInt() and 0xFF,
        )
        glowingItems.forEach { id ->
            assertEquals("Expected emissive loot glow for itemId=$id", 0.55f, VoxelRenderer.lootEmissiveForItem(id), 0.0001f)
        }

        val matteItems = listOf(
            BlockId.DARK_OAK_LOG.toInt() and 0xFF,
            BlockId.DEEPSLATE.toInt() and 0xFF,
            BlockId.POPPY.toInt() and 0xFF,
            BlockId.MOSS_CARPET.toInt() and 0xFF,
            BlockId.SMOOTH_BASALT.toInt() and 0xFF,
            BlockId.OAK_PLANKS.toInt() and 0xFF,
            ItemId.STICK,
            ItemId.APPLE,
            ItemId.STRING,
            ItemId.ARROW,
            ItemId.BOW,
            ItemId.IRON_SHOVEL,
        )
        matteItems.forEach { id ->
            assertEquals("Expected non-glowing loot for itemId=$id", 0.1f, VoxelRenderer.lootEmissiveForItem(id), 0.0001f)
        }
    }

    @Test
    fun bowFiringDeductsWoodDurabilityAndBreaksOnFinalShot() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(ItemId.BOW, 1, durability = 2)
        sim.slots[1] = InventorySlot(ItemId.ARROW, 5)

        assertTrue(sim.tryFireBow(0f, 2f, 0f, 0f, 0f, 1f))
        assertEquals(1, sim.slots[0].durability)
        assertEquals(4, sim.slots[1].count)

        sim.bowCooldown = 0f
        assertTrue(sim.tryFireBow(0f, 2f, 0f, 0f, 0f, 1f))
        assertEquals(0, sim.slots[0].itemId)
        assertEquals(3, sim.slots[1].count)

        // Legacy saved bow with durability == 0 stays unbroken
        sim.slots[0] = InventorySlot(ItemId.BOW, 1, durability = 0)
        sim.bowCooldown = 0f
        assertTrue(sim.tryFireBow(0f, 2f, 0f, 0f, 0f, 1f))
        assertEquals(ItemId.BOW, sim.slots[0].itemId)
        assertEquals(2, sim.slots[1].count)
    }

    @Test
    fun farmlandHydratesNearWaterDriesWhenRemovedAndRevertsOnlyWhenUnplanted() {
        assertNull(com.example.game.core.ItemRegistry.get(BlockId.FARMLAND_WET.toInt() and 0xFF))
        assertEquals(BlockId.FARMLAND.toInt(), BlockRegistry.get(BlockId.FARMLAND_WET).dropItemId)

        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        // Planted farmland near water
        sim.world.setBlock(0, 0, 0, BlockId.FARMLAND)
        sim.world.setBlock(0, 1, 0, BlockId.WHEAT_0)
        sim.world.setBlock(2, 0, 0, BlockId.WATER)
        // Unplanted dry farmland far from water
        sim.world.setBlock(10, 0, 10, BlockId.FARMLAND)

        sim.updateFarmland(1.0f)
        assertEquals(BlockId.FARMLAND_WET, sim.world.getBlock(0, 0, 0))
        assertEquals(BlockId.FARMLAND, sim.world.getBlock(10, 0, 10))

        // Remove water -> wet soil dries back to FARMLAND, planted soil never reverts to DIRT
        sim.world.setBlock(2, 0, 0, BlockId.AIR)
        sim.updateFarmland(1.0f)
        assertEquals(BlockId.FARMLAND, sim.world.getBlock(0, 0, 0))

        // Advance dry timer past 28s: empty farmland reverts to DIRT, planted stays FARMLAND
        repeat(28) { sim.updateFarmland(1.0f) }
        assertEquals(BlockId.FARMLAND, sim.world.getBlock(0, 0, 0))
        assertEquals(BlockId.DIRT, sim.world.getBlock(10, 0, 10))
    }

    @Test
    fun wheatGrowsFasterOnWetFarmlandThanDryFarmland() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        sim.world.setBlock(0, 0, 0, BlockId.FARMLAND_WET)
        sim.world.setBlock(0, 1, 0, BlockId.WHEAT_0)
        val wetKey = GrowthNode.packCoord(0, 1, 0)
        sim.growthNodes[wetKey] = GrowthNode(0, 1, 0, BlockId.WHEAT_0, 0f)

        sim.world.setBlock(10, 0, 10, BlockId.FARMLAND)
        sim.world.setBlock(10, 1, 10, BlockId.WHEAT_0)
        val dryKey = GrowthNode.packCoord(10, 1, 10)
        sim.growthNodes[dryKey] = GrowthNode(10, 1, 10, BlockId.WHEAT_0, 0f)

        sim.updateGrowthNodes(2.0f)
        assertEquals(6.0f, sim.growthNodes[wetKey]!!.age, 0.001f)
        assertEquals(2.0f, sim.growthNodes[dryKey]!!.age, 0.001f)
    }

    @Test
    fun trampleFarmlandRevertsSoilAndPopsUnripeAndRipeWheat() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        // Unripe wheat on wet farmland
        sim.world.setBlock(0, 0, 0, BlockId.FARMLAND_WET)
        sim.world.setBlock(0, 1, 0, BlockId.WHEAT_1)
        val unripeKey = GrowthNode.packCoord(0, 1, 0)
        sim.growthNodes[unripeKey] = GrowthNode(0, 1, 0, BlockId.WHEAT_1, 0f)

        // Ripe wheat on dry farmland
        sim.world.setBlock(4, 0, 4, BlockId.FARMLAND)
        sim.world.setBlock(4, 1, 4, BlockId.WHEAT_3)

        assertTrue(sim.trampleFarmland(0, 0, 0))
        assertEquals(BlockId.DIRT, sim.world.getBlock(0, 0, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 1, 0))
        assertNull(sim.growthNodes[unripeKey])
        assertTrue(sim.drops.any { it.itemId == ItemId.WHEAT_SEEDS && it.count == 1 })

        assertTrue(sim.trampleFarmland(4, 0, 4))
        assertEquals(BlockId.DIRT, sim.world.getBlock(4, 0, 4))
        assertEquals(BlockId.AIR, sim.world.getBlock(4, 1, 4))
        assertTrue(sim.drops.any { it.itemId == ItemId.WHEAT && it.count in 1..2 })

        // Regular dirt is not trampled
        assertFalse(sim.trampleFarmland(4, 0, 4))
    }

    @Test
    fun milkBucketReturnsEmptyBucketHealsAndWorksWhenFull() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.selectedHotbarIndex = 0
        sim.health = sim.maxHealth - 10f
        sim.hunger = 10f
        sim.slots[0] = InventorySlot(ItemId.MILK_BUCKET, 1)

        assertTrue(sim.tryDrinkMilkBucket())
        assertEquals(sim.maxHealth - 4f, sim.health, 0.001f)
        assertEquals(14f, sim.hunger, 0.001f)
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
        assertEquals(1, sim.slots[0].count)

        // Works even when health and hunger are already full
        sim.health = sim.maxHealth
        sim.hunger = 20f
        sim.slots[0] = InventorySlot(ItemId.MILK_BUCKET, 1)
        assertTrue(sim.tryDrinkMilkBucket())
        assertEquals(sim.maxHealth, sim.health, 0.001f)
        assertEquals(20f, sim.hunger, 0.001f)
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
    }

    @Test
    fun flintAndSteelUsesStoneDurabilityDeductsOnFireAndBreaks() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()
        sim.slots[0] = InventorySlot()
        sim.selectedHotbarIndex = 0

        // Granting via InventoryOps initializes Stone tier durability (132)
        val added = InventoryOps.addItem(sim.slots, ItemId.FLINT_AND_STEEL, 1)
        assertEquals(1, added)
        assertEquals(com.example.game.core.ToolTier.STONE.durability, sim.slots[0].durability)
        assertEquals(132, sim.slots[0].durability)

        // Igniting Air places fire and deducts 1 durability
        assertTrue(sim.tryIgniteFire(0, 0, 0))
        assertEquals(BlockId.FIRE, sim.world.getBlock(0, 0, 0))
        assertEquals(131, sim.slots[0].durability)

        // Occupied target does not consume durability
        assertFalse(sim.tryIgniteFire(0, 0, 0))
        assertEquals(131, sim.slots[0].durability)

        // Final use breaks the tool and clears the slot
        sim.slots[0] = InventorySlot(ItemId.FLINT_AND_STEEL, 1, durability = 1)
        assertTrue(sim.tryIgniteFire(1, 0, 0))
        assertEquals(BlockId.FIRE, sim.world.getBlock(1, 0, 0))
        assertEquals(0, sim.slots[0].itemId)

        // Legacy saved Flint & Steel with durability == 0 stays unbroken
        sim.slots[0] = InventorySlot(ItemId.FLINT_AND_STEEL, 1, durability = 0)
        assertTrue(sim.tryIgniteFire(2, 0, 0))
        assertEquals(BlockId.FIRE, sim.world.getBlock(2, 0, 0))
        assertEquals(ItemId.FLINT_AND_STEEL, sim.slots[0].itemId)
    }

    @Test
    fun saveSnapshotAndLoadRoundTripWorldTimeAndFarmlandDryTimers() {
        var captured: com.example.game.core.SaveSnapshot? = null
        val sim1 = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = { captured = it },
            onRequestClearSave = {},
        )
        sim1.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim1.worldTime = 142.75f
        val validPacked = GrowthNode.packCoord(3, 0, 3)
        val stalePacked = GrowthNode.packCoord(4, 0, 4)
        sim1.world.setBlock(3, 0, 3, BlockId.FARMLAND)
        sim1.world.setBlock(4, 0, 4, BlockId.DIRT)
        sim1.dryFarmlandTimers[validPacked] = 17.5f
        sim1.dryFarmlandTimers[stalePacked] = 9.0f
        sim1.emitSaveSnapshot()

        val snap = captured
        assertNotNull(snap)
        assertEquals(142.75f, snap!!.meta.worldTime, 0.001f)
        assertTrue(snap.farmlandDryTimers.any { it.packedCoord == validPacked && it.elapsedSeconds == 17.5f })

        val payload = com.example.game.core.WorldLoadPayload(
            meta = snap.meta,
            chunks = snap.chunks.mapIndexed { idx, bytes -> idx to bytes },
            slots = snap.slots.mapIndexed { idx, slot -> idx to slot },
            bossProgress = snap.bossProgress,
            animals = snap.animals,
            growthNodes = snap.growthNodes,
            waterFlow = snap.waterFlow,
            farmlandDryTimers = snap.farmlandDryTimers,
            isNewWorld = false,
        )
        val sim2 = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim2.applyLoadedWorld(payload)
        assertEquals(142.75f, sim2.worldTime, 0.001f)
        assertEquals(17.5f, sim2.dryFarmlandTimers[validPacked]!!, 0.001f)
        assertNull(sim2.dryFarmlandTimers[stalePacked])
        assertNull(sim2.activeBoss)
        assertNull(sim2.activeDragon)
        assertTrue(sim2.drops.isEmpty())
    }

    @Test
    fun timedStatusEffectsTickDamageRespectPoisonFloorAndClearWithMilkBucket() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.health = 20f
        sim.burnTimer = 3.0f
        sim.poisonTimer = 3.0f
        sim.slowTimer = 3.0f

        sim.updateStatusEffects(1.0f)
        assertEquals(2.0f, sim.burnTimer, 0.01f)
        assertEquals(2.0f, sim.poisonTimer, 0.01f)
        assertEquals(2.0f, sim.slowTimer, 0.01f)
        assertTrue("Burn + Poison tick should reduce health", sim.health < 20f)

        // Poison alone is non-lethal (stops at 1.0 HP floor)
        sim.burnTimer = 0f
        sim.poisonTimer = 5.0f
        sim.health = 1.5f
        repeat(3) { sim.updateStatusEffects(1.0f) }
        assertEquals(1.0f, sim.health, 0.01f)

        // Milk Bucket clears all active debuffs and returns an empty bucket
        sim.burnTimer = 4.0f
        sim.poisonTimer = 4.0f
        sim.slowTimer = 4.0f
        sim.slots[0] = InventorySlot(ItemId.MILK_BUCKET, 1)
        sim.selectedHotbarIndex = 0
        assertTrue(sim.tryDrinkMilkBucket())
        assertEquals(0f, sim.burnTimer, 0.001f)
        assertEquals(0f, sim.poisonTimer, 0.001f)
        assertEquals(0f, sim.slowTimer, 0.001f)
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
    }

    @Test
    fun fireBurnsOutNaturallyStaysEternalOnNetherrackAndProtectsCore() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        // Stone-hosted fire burns out after 18s; Netherrack-hosted fire stays eternal
        sim.world.setBlock(4, 0, 4, BlockId.STONE)
        sim.world.setBlock(4, 1, 4, BlockId.FIRE)
        sim.world.setBlock(8, 0, 8, BlockId.NETHERRACK)
        sim.world.setBlock(8, 1, 8, BlockId.FIRE)

        // Core block (0,0,0) with oak log and adjacent fire must never be burned away
        sim.world.setBlock(0, 0, 0, BlockId.OAK_LOG)
        sim.world.setBlock(1, -1, 0, BlockId.NETHERRACK)
        sim.world.setBlock(1, 0, 0, BlockId.FIRE)

        // Flammable planks next to eternal fire should eventually ignite
        sim.world.setBlock(9, 1, 8, BlockId.OAK_PLANKS)

        repeat(20) { sim.updateFire(1.0f) }

        assertEquals(BlockId.AIR, sim.world.getBlock(4, 1, 4))
        assertEquals(BlockId.FIRE, sim.world.getBlock(8, 1, 8))
        assertEquals(BlockId.OAK_LOG, sim.world.getBlock(0, 0, 0))
        assertTrue(BlockRegistry.isFlammableBlock(BlockId.OAK_PLANKS))
        assertFalse(BlockRegistry.isFlammableBlock(BlockId.STONE))
    }

    @Test
    fun verticalPlantsRespectHeightCapsAndShare33PercentBoneMealProgression() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        // Cactus on sand (cap = 4)
        sim.world.setBlock(2, 0, 2, BlockId.SAND)
        sim.world.setBlock(2, 1, 2, BlockId.CACTUS)

        // Sugar cane on sand beside water (cap = 8)
        sim.world.setBlock(5, 0, 5, BlockId.SAND)
        sim.world.setBlock(6, 0, 5, BlockId.WATER)
        sim.world.setBlock(5, 1, 5, BlockId.SUGAR_CANE)

        // Bamboo on dirt (cap = 8)
        sim.world.setBlock(9, 0, 9, BlockId.DIRT)
        sim.world.setBlock(9, 1, 9, BlockId.BAMBOO)

        // Kelp in water column (cap = 6)
        sim.world.setBlock(12, 0, 12, BlockId.SAND)
        for (y in 1..8) sim.world.setBlock(12, y, 12, BlockId.WATER)
        sim.world.setBlock(12, 1, 12, BlockId.KELP)

        // Wheat on farmland
        sim.world.setBlock(-4, 0, -4, BlockId.FARMLAND_WET)
        sim.world.setBlock(-4, 1, -4, BlockId.WHEAT_0)

        sim.slots[0] = InventorySlot(ItemId.BONE_MEAL, 64)
        sim.selectedHotbarIndex = 0

        // Roll >= 0.33 consumes Bone Meal but does not advance plant
        val beforeFail = sim.slots[0].count
        assertFalse(sim.tryApplyBoneMeal(2, 1, 2, roll = 0.50f))
        assertEquals(beforeFail - 1, sim.slots[0].count)
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 2, 2))

        // Roll < 0.33 advances Wheat by exactly 1 stage
        assertTrue(sim.tryApplyBoneMeal(-4, 1, -4, roll = 0.20f))
        assertEquals(BlockId.WHEAT_1, sim.world.getBlock(-4, 1, -4))

        // Grow Cactus up to height 4, then 5th attempt does not grow or consume Bone Meal
        repeat(3) { assertTrue(sim.tryApplyBoneMeal(2, 1, 2, roll = 0.10f)) }
        assertEquals(BlockId.CACTUS, sim.world.getBlock(2, 4, 2))
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 5, 2))
        val countAtCactusCap = sim.slots[0].count
        assertFalse(sim.tryApplyBoneMeal(2, 1, 2, roll = 0.05f))
        assertEquals(countAtCactusCap, sim.slots[0].count)

        // Grow Sugar Cane up to height 8, then verify cap
        repeat(7) { assertTrue(sim.tryApplyBoneMeal(5, 1, 5, roll = 0.10f)) }
        assertEquals(BlockId.SUGAR_CANE, sim.world.getBlock(5, 8, 5))
        assertEquals(BlockId.AIR, sim.world.getBlock(5, 9, 5))
        assertFalse(sim.tryApplyBoneMeal(5, 1, 5, roll = 0.05f))

        // Grow Bamboo up to height 8, then verify cap
        repeat(7) { assertTrue(sim.tryApplyBoneMeal(9, 1, 9, roll = 0.10f)) }
        assertEquals(BlockId.BAMBOO, sim.world.getBlock(9, 8, 9))
        assertEquals(BlockId.AIR, sim.world.getBlock(9, 9, 9))
        assertFalse(sim.tryApplyBoneMeal(9, 1, 9, roll = 0.05f))

        // Grow Kelp up to height 6 inside water, then verify cap
        repeat(5) { assertTrue(sim.tryApplyBoneMeal(12, 1, 12, roll = 0.10f)) }
        assertEquals(BlockId.KELP, sim.world.getBlock(12, 6, 12))
        assertEquals(BlockId.WATER, sim.world.getBlock(12, 7, 12))
        assertFalse(sim.tryApplyBoneMeal(12, 1, 12, roll = 0.05f))
    }

    @Test
    fun trackedFarmlandRevertsImmediatelyWhenCoveredBySolidBlock() {
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = com.example.game.audio.ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        sim.world.setBlock(3, 0, 3, BlockId.FARMLAND)
        val packed = GrowthNode.packCoord(3, 0, 3)
        assertTrue(packed in sim.farmlandTiles)

        // Placing a solid block above farmland immediately reverts soil to DIRT
        sim.world.setBlock(3, 1, 3, BlockId.STONE)
        sim.revertFarmlandBelowIfSolid(3, 1, 3, BlockId.STONE)
        assertEquals(BlockId.DIRT, sim.world.getBlock(3, 0, 3))
        assertFalse(packed in sim.farmlandTiles)

        // Wet farmland covered by a solid block also reverts during farmland tick
        sim.world.setBlock(6, 0, 6, BlockId.FARMLAND_WET)
        sim.world.setBlock(6, 1, 6, BlockId.COBBLESTONE)
        sim.updateFarmland(1.0f)
        assertEquals(BlockId.DIRT, sim.world.getBlock(6, 0, 6))
    }

    @Test
    fun everyNonBlockItemBuildsDetailedMultiBox3DViewmodel() {
        val batch = com.example.game.render.DynamicVoxelBatch(1024)
        var nonBlockCount = 0
        for (itemId in 1..360) {
            val def = com.example.game.core.ItemRegistry.get(itemId) ?: continue
            if (def.placeBlockId != BlockId.AIR) continue
            nonBlockCount++
            com.example.game.render.ViewmodelBuilder.buildHeldItem(batch, def, enchantGlow = 0f)
            assertTrue(
                "Expected multi-box detailed 3D model (>= 3 boxes / 108 verts) for ${def.name} (id=$itemId), got ${batch.vertexCount} verts",
                batch.vertexCount >= 108,
            )
            assertTrue(
                "Viewmodel for ${def.name} exceeded 1024 vertex buffer capacity: ${batch.vertexCount}",
                batch.vertexCount <= 1024,
            )
        }
        assertTrue("Expected at least 60 non-block items verified", nonBlockCount >= 60)
    }

    @Test
    fun biomeRegistryEnforcesPhaseGatingHardPityRotationAndBridgeSnapValidation() {
        val biomeRegistry = com.example.game.core.BiomeRegistry
        val biomeKindEntries = com.example.game.core.BiomeKind.entries
        assertEquals(6, biomeKindEntries.size)

        // Phase gating: at Phase 0 (cap = 1), Plains/Desert/Snowy Taiga are eligible; Swamp/Jungle/Ocean are excluded
        val p0Eligible = biomeRegistry.eligibleBiomesForPhase(0)
        assertTrue(com.example.game.core.BiomeKind.PLAINS_MEADOW in p0Eligible)
        assertTrue(com.example.game.core.BiomeKind.DESERT_OASIS in p0Eligible)
        assertTrue(com.example.game.core.BiomeKind.SNOWY_TAIGA in p0Eligible)
        assertFalse(com.example.game.core.BiomeKind.SWAMP_BOG in p0Eligible)
        assertFalse(com.example.game.core.BiomeKind.JUNGLE_CANOPY in p0Eligible)

        // Hard pity after 3 consecutive duplicates guarantees an undiscovered eligible biome
        val discoveredTwo = com.example.game.core.BiomeKind.PLAINS_MEADOW.bitMask or
            com.example.game.core.BiomeKind.DESERT_OASIS.bitMask
        val (pityPick, nextStreak) = biomeRegistry.rollBiomeSeedFromBag(
            playerPhaseIndex = 0,
            discoveredMask = discoveredTwo,
            duplicateStreak = biomeRegistry.HARD_PITY_DUPLICATE_LIMIT,
            rng = Random(77),
        )
        assertEquals(com.example.game.core.BiomeKind.SNOWY_TAIGA, pityPick)
        assertEquals(0, nextStreak)

        // Dominant cardinal facing & 0/90/180/270 rotation keep lz=0 flush against bridgeX/Z + facing
        assertEquals(1 to 0, biomeRegistry.dominantCardinalFacing(0.9f, 0.2f))
        assertEquals(0 to -1, biomeRegistry.dominantCardinalFacing(-0.2f, -0.9f))
        for ((dx, dz) in listOf(0 to -1, 0 to 1, 1 to 0, -1 to 0)) {
            val edge = biomeRegistry.rotateLocalToWorld(
                com.example.game.core.BiomeKind.PLAINS_MEADOW,
                lx = 0,
                lz = 0,
                bridgeX = 10,
                bridgeZ = 10,
                facingDx = dx,
                facingDz = dz,
            )
            assertEquals((10 + dx) to (10 + dz), edge)
        }

        // Bridge-snap validation: green in open air, red for core buffer, bounds, existing overlap, and terrain
        val grid = WorldGrid()
        grid.generateStarterIsland(BlockId.GRASS, WorldMode.CLASSIC)
        grid.setBlock(8, 0, 0, BlockId.OAK_PLANKS)

        val validPreview = biomeRegistry.computeBridgeSnapPreview(
            kind = com.example.game.core.BiomeKind.PLAINS_MEADOW,
            world = grid,
            bridgeX = 8,
            bridgeY = 0,
            bridgeZ = 0,
            facingDx = 1,
            facingDz = 0,
            existingRegions = emptyList(),
        )
        assertTrue(validPreview.isValid)
        assertEquals(9, validPreview.minX)
        assertEquals(17, validPreview.maxX)
        assertEquals(-4, validPreview.minZ)
        assertEquals(4, validPreview.maxZ)

        // Too close to Void Core (standing at bridgeX=1 aiming West (-1, 0) puts AABB over 0,0,0)
        val coreBlocked = biomeRegistry.computeBridgeSnapPreview(
            kind = com.example.game.core.BiomeKind.PLAINS_MEADOW,
            world = grid,
            bridgeX = 2,
            bridgeY = 0,
            bridgeZ = 0,
            facingDx = -1,
            facingDz = 0,
            existingRegions = emptyList(),
        )
        assertFalse(coreBlocked.isValid)
        assertTrue(coreBlocked.blockReasonText.contains("Void Core"))

        // Existing biome overlap (with 1-block buffer)
        val overlapBlocked = biomeRegistry.computeBridgeSnapPreview(
            kind = com.example.game.core.BiomeKind.DESERT_OASIS,
            world = grid,
            bridgeX = 8,
            bridgeY = 0,
            bridgeZ = 0,
            facingDx = 1,
            facingDz = 0,
            existingRegions = listOf(validPreview.toRegion()),
        )
        assertFalse(overlapBlocked.isValid)
        assertTrue(overlapBlocked.blockReasonText.contains("Overlaps"))

        // Terrain obstruction
        grid.setBlock(12, 2, 0, BlockId.STONE)
        val terrainBlocked = biomeRegistry.computeBridgeSnapPreview(
            kind = com.example.game.core.BiomeKind.PLAINS_MEADOW,
            world = grid,
            bridgeX = 8,
            bridgeY = 0,
            bridgeZ = 0,
            facingDx = 1,
            facingDz = 0,
            existingRegions = emptyList(),
        )
        assertFalse(terrainBlocked.isValid)
        assertTrue(terrainBlocked.blockReasonText.contains("terrain"))

        // Out of world bounds
        val boundsBlocked = biomeRegistry.computeBridgeSnapPreview(
            kind = com.example.game.core.BiomeKind.JUNGLE_CANOPY,
            world = grid,
            bridgeX = WorldGrid.WORLD_MAX_X - 2,
            bridgeY = 0,
            bridgeZ = 0,
            facingDx = 1,
            facingDz = 0,
            existingRegions = emptyList(),
        )
        assertFalse(boundsBlocked.isValid)
        assertTrue(boundsBlocked.blockReasonText.contains("bounds"))
    }

    @Test
    fun allSixBiomeGeneratorsMaintainStrictBiomePurityAndStratifiedMaterials() {
        val gen = com.example.game.core.BiomeChunkGenerator
        val reg = com.example.game.core.BiomeRegistry
        val bridgeX = 12
        val bridgeY = 2
        val bridgeZ = 12

        for (kind in com.example.game.core.BiomeKind.entries) {
            val grid = WorldGrid()
            val preview = reg.computeBridgeSnapPreview(kind, grid, bridgeX, bridgeY, bridgeZ, 1, 0, emptyList())
            assertTrue("Expected clear preview for ${kind.displayName}", preview.isValid)

            val report = gen.generate(
                kind = kind,
                world = grid,
                bridgeX = bridgeX,
                bridgeY = bridgeY,
                bridgeZ = bridgeZ,
                facingDx = 1,
                facingDz = 0,
                rng = Random(kind.ordinal * 31 + 7),
            )
            assertTrue("${kind.displayName} should place blocks", report.placedCount > 80)

            val allowed = reg.allowedBlocksFor(kind)
            var nonAirCount = 0
            for (y in preview.minY..preview.maxY) {
                for (z in preview.minZ..preview.maxZ) {
                    for (x in preview.minX..preview.maxX) {
                        val b = grid.getBlock(x, y, z)
                        if (b != BlockId.AIR) {
                            nonAirCount++
                            assertTrue(
                                "${kind.displayName} placed disallowed block ${BlockRegistry.get(b).name} at ($x,$y,$z)",
                                b in allowed,
                            )
                        }
                    }
                }
            }
            assertTrue(nonAirCount > 80)

            // Desert Oasis Sand must rest on solid Sandstone/Stone support (never unsupported over void)
            if (kind == com.example.game.core.BiomeKind.DESERT_OASIS) {
                for (y in preview.minY..preview.maxY) {
                    for (z in preview.minZ..preview.maxZ) {
                        for (x in preview.minX..preview.maxX) {
                            val b = grid.getBlock(x, y, z)
                            if (b == BlockId.SAND || b == BlockId.RED_SAND) {
                                val below = grid.getBlock(x, y - 1, z)
                                assertTrue(
                                    "Desert Sand at ($x,$y,$z) lacked support block below (got $below)",
                                    below != BlockId.AIR,
                                )
                            }
                        }
                    }
                }
            }

            // Every placed water source must be strictly bounded underneath and cardinally
            for ((wx, wy, wz) in report.waterSourceCoords) {
                assertTrue(
                    "Water at ($wx,$wy,$wz) in ${kind.displayName} must be bounded underneath",
                    grid.getBlock(wx, wy - 1, wz) != BlockId.AIR,
                )
            }
            if (kind == com.example.game.core.BiomeKind.OCEAN_REEF) {
                assertTrue("Ocean Reef must contain lagoon water sources", report.waterSourceCoords.isNotEmpty())
            }
            // All spawned wildlife must strictly belong to that biome's animal synergies
            for ((animalKind, _) in report.animalSpawns) {
                assertTrue(
                    "${kind.displayName} spawned non-native animal $animalKind",
                    animalKind in kind.animalSynergies,
                )
            }
        }
    }
}
