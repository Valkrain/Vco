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
import org.junit.Assert.assertNull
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

    @Test
    fun crouchBypassPlacesOnInteractiveSurfacesOnlyWhenSneakingWithBlock() {
        val interactives = listOf(
            BlockId.CRAFT_TABLE,
            BlockId.ANVIL,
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
        assertTrue(GameSimulation.SNEAK_EDGE_OVERHANG > 0.30f)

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

        // Raw ore smelting & shears recipes exist
        assertNotNull(ProgressionRegistry.recipes.firstOrNull { it.id == "smelt_raw_iron" })
        assertNotNull(ProgressionRegistry.recipes.firstOrNull { it.id == "smelt_raw_gold" })
        assertNotNull(ProgressionRegistry.recipes.firstOrNull { it.id == "smelt_raw_copper" })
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
}
