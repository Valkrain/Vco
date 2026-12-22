package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LavaFlowAndCobbleGeneratorTest {

    private fun newSim(onSave: (SaveSnapshot) -> Unit = {}): GameSimulation =
        GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = ProceduralAudioEngine(),
            onHudUpdate = {},
            onRequestSave = onSave,
            onRequestClearSave = {},
        )

    @Test
    fun lavaFlowsHorizontallyUpToRadiusFourAndCascadesDownward() {
        val grid = WorldGrid()
        for (x in -6..6) for (z in -6..6) {
            grid.setBlock(x, 0, z, BlockId.STONE)
        }
        grid.setBlock(0, 1, 0, BlockId.LAVA)
        val placed = GameSimulation.applyLavaFlow(grid, 0, 1, 0)
        // Lattice points in dx^2 + dz^2 <= 16 is 49, minus 1 source = 48
        assertEquals(48, placed)
        assertEquals(BlockId.LAVA, grid.getBlock(4, 1, 0))
        assertEquals(BlockId.LAVA, grid.getBlock(-4, 1, 0))
        assertEquals(BlockId.LAVA, grid.getBlock(0, 1, 4))
        assertEquals(BlockId.LAVA, grid.getBlock(0, 1, -4))
        assertEquals(BlockId.AIR, grid.getBlock(5, 1, 0))

        // Downward cascade without mid-air spreading, then horizontal spread on landing floor
        val fallGrid = WorldGrid()
        for (x in -5..5) for (z in -5..5) {
            fallGrid.setBlock(x, 0, z, BlockId.STONE)
        }
        fallGrid.setBlock(0, 4, 0, BlockId.LAVA)
        GameSimulation.applyLavaFlow(fallGrid, 0, 4, 0)
        assertEquals(BlockId.LAVA, fallGrid.getBlock(0, 3, 0))
        assertEquals(BlockId.LAVA, fallGrid.getBlock(0, 2, 0))
        assertEquals(BlockId.LAVA, fallGrid.getBlock(0, 1, 0))
        // No mid-air horizontal spreading while falling
        assertEquals(BlockId.AIR, fallGrid.getBlock(1, 3, 0))
        assertEquals(BlockId.AIR, fallGrid.getBlock(1, 2, 0))
        // Spreads up to radius 4 once supported by floor at Y=0
        assertEquals(BlockId.LAVA, fallGrid.getBlock(4, 1, 0))
        assertEquals(BlockId.AIR, fallGrid.getBlock(5, 1, 0))
    }

    @Test
    fun classicFourBlockCobblestoneGeneratorProducesInfiniteCobble() {
        val sim = newSim()
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        // Build enclosed classic 4-block generator trough at Y=2 (Z=5):
        // X=0: Water Source (floor Y=1)
        // X=1: 1-block drop pit (Y=1 is AIR, solid bottom Y=0)
        // X=2: Cobblestone generation slot (floor Y=1)
        // X=3: Lava Source (floor Y=1)
        val z = 5
        for (x in -1..4) {
            for (dz in -1..1) {
                sim.world.setBlock(x, 0, z + dz, BlockId.STONE)
                sim.world.setBlock(x, 1, z + dz, BlockId.STONE)
                sim.world.setBlock(x, 2, z + dz, BlockId.STONE)
            }
        }
        // Carve the 4-block trough at Y=2 and 1-block pit at (1, 1, z)
        for (x in 0..3) sim.world.setBlock(x, 2, z, BlockId.AIR)
        sim.world.setBlock(1, 1, z, BlockId.AIR)

        // Move player safely nearby
        sim.playerX = 2.5f
        sim.playerY = 4.0f
        sim.playerZ = (z + 2).toFloat()

        // Pour Water at (0, 2, z) by targeting floor (0, 1, z) +Y
        sim.slots[0] = InventorySlot(ItemId.BUCKET_WATER, 1)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(0.5f, 4f, z + 0.5f, 0f, -1f, 0f, RaycastHit(0, 1, z, 0, 1, 0, 2f))
        assertEquals(BlockId.WATER, sim.world.getBlock(0, 2, z))
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)

        // Pour Lava at (3, 2, z) by targeting floor (3, 1, z) +Y
        sim.slots[0] = InventorySlot(ItemId.BUCKET_LAVA, 1)
        sim.handlePlaceOrUse(3.5f, 4f, z + 0.5f, 0f, -1f, 0f, RaycastHit(3, 1, z, 0, 1, 0, 2f))
        assertEquals(BlockId.LAVA, sim.world.getBlock(3, 2, z))
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
        assertTrue(GrowthNode.packCoord(3, 2, z) in sim.lavaSources)

        // Advance fluid simulation: water enters pit (1,2,z)->(1,1,z), lava flows (3,2,z)->(2,2,z) -> COBBLESTONE!
        repeat(4) { sim.updateWaterFlow(0.55f) }
        assertEquals(BlockId.WATER, sim.world.getBlock(0, 2, z))
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 2, z))
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 1, z))
        assertEquals(BlockId.COBBLESTONE, sim.world.getBlock(2, 2, z))
        assertEquals(BlockId.LAVA, sim.world.getBlock(3, 2, z))

        // Mine the generated cobblestone 10 times in a row (including fast cycles) and verify continuous regeneration
        sim.slots[0] = InventorySlot(ItemId.IRON_PICKAXE, 1, durability = 100)
        for (cycle in 1..10) {
            sim.worldInteractionSystem.finishBreakBlock(2, 2, z, BlockId.COBBLESTONE)
            assertEquals("Cycle $cycle: mined cobble should be AIR", BlockId.AIR, sim.world.getBlock(2, 2, z))

            // Advance 1.1s so lava flows back into (2, 2, z) and reacts with water
            sim.updateWaterFlow(0.55f)
            sim.updateWaterFlow(0.55f)
            assertEquals("Cycle $cycle: Cobblestone must regenerate", BlockId.COBBLESTONE, sim.world.getBlock(2, 2, z))
            assertEquals("Cycle $cycle: Lava source must stay intact", BlockId.LAVA, sim.world.getBlock(3, 2, z))
            assertEquals("Cycle $cycle: Water source must stay intact", BlockId.WATER, sim.world.getBlock(0, 2, z))
        }
    }

    @Test
    fun flowingLavaCannotBeDuplicatedAndDriesUpWhenDammedOrScooped() {
        val sim = newSim()
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        val z = 8
        for (x in 0..6) {
            sim.world.setBlock(x, 0, z, BlockId.STONE)
            sim.world.setBlock(x, 1, z - 1, BlockId.STONE)
            sim.world.setBlock(x, 1, z + 1, BlockId.STONE)
        }
        sim.world.setBlock(-1, 1, z, BlockId.STONE)
        sim.world.setBlock(6, 1, z, BlockId.STONE)
        sim.playerX = 2.5f
        sim.playerY = 4.0f
        sim.playerZ = (z + 2).toFloat()

        // Pour lava source at (0, 1, z)
        sim.slots[0] = InventorySlot(ItemId.BUCKET_LAVA, 1)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(0.5f, 4f, z + 0.5f, 0f, -1f, 0f, RaycastHit(0, 0, z, 0, 1, 0, 2f))
        repeat(5) { sim.updateWaterFlow(1.05f) }

        assertEquals(BlockId.LAVA, sim.world.getBlock(0, 1, z))
        assertEquals(BlockId.LAVA, sim.world.getBlock(1, 1, z))
        assertEquals(BlockId.LAVA, sim.world.getBlock(2, 1, z))
        assertEquals(BlockId.LAVA, sim.world.getBlock(3, 1, z))
        assertEquals(BlockId.LAVA, sim.world.getBlock(4, 1, z))
        assertEquals(BlockId.AIR, sim.world.getBlock(5, 1, z))

        // Trying to scoop flowing lava at (2, 1, z) must be rejected (prevents infinite lava bucket duplication)
        sim.slots[0] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.handlePlaceOrUse(2.5f, 4f, z + 0.5f, 0f, -1f, 0f, RaycastHit(2, 0, z, 0, 1, 0, 2f))
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
        assertEquals(BlockId.LAVA, sim.world.getBlock(2, 1, z))

        // Placing a solid block inside flowing lava at (2, 1, z) dams and dries downstream (3..4, 1, z)
        sim.slots[0] = InventorySlot(BlockId.COBBLESTONE.toInt(), 4)
        sim.handlePlaceOrUse(2.5f, 4f, z + 0.5f, 0f, -1f, 0f, RaycastHit(2, 0, z, 0, 1, 0, 2f))
        assertEquals(BlockId.COBBLESTONE, sim.world.getBlock(2, 1, z))
        assertEquals(BlockId.LAVA, sim.world.getBlock(1, 1, z))
        assertEquals(BlockId.AIR, sim.world.getBlock(3, 1, z))
        assertEquals(BlockId.AIR, sim.world.getBlock(4, 1, z))

        // Scooping the lava source at (0, 1, z) gives BUCKET_LAVA and dries remaining flowing lava at (1, 1, z)
        sim.slots[0] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.handlePlaceOrUse(0.5f, 4f, z + 0.5f, 0f, -1f, 0f, RaycastHit(0, 0, z, 0, 1, 0, 2f))
        assertEquals(ItemId.BUCKET_LAVA, sim.slots[0].itemId)
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 1, z))
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 1, z))
        assertTrue(sim.lavaSources.isEmpty())
        assertTrue(sim.flowingLava.isEmpty())
    }

    @Test
    fun lavaSourcesAndFlowingTilesPersistAcrossSaveLoadAndLegacySavesAdoptPreplacedLava() {
        var captured: SaveSnapshot? = null
        val sim1 = newSim { captured = it }
        sim1.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        for (x in 0..4) sim1.world.setBlock(x, 0, 10, BlockId.STONE)
        sim1.world.setBlock(0, 1, 10, BlockId.LAVA)
        sim1.registerLavaSource(0, 1, 10)
        sim1.updateWaterFlow(1.05f)
        assertEquals(BlockId.LAVA, sim1.world.getBlock(1, 1, 10))
        sim1.emitSaveSnapshot()

        val snap = captured
        assertNotNull(snap)
        val srcPacked = GrowthNode.packCoord(0, 1, 10)
        val flowPacked = GrowthNode.packCoord(1, 1, 10)
        assertTrue(snap!!.waterFlow.any { it.packedCoord == srcPacked && it.isSource })
        assertTrue(snap.waterFlow.any { it.packedCoord == flowPacked && !it.isSource })

        // Reload into sim2 and verify lavaSources / flowingLava hydrate separately from water
        val sim2 = newSim()
        sim2.applyLoadedWorld(
            WorldLoadPayload(
                meta = snap.meta,
                chunks = snap.chunks.mapIndexed { i, b -> i to b },
                slots = snap.slots.mapIndexed { i, s -> i to s },
                bossProgress = snap.bossProgress,
                waterFlow = snap.waterFlow,
                isNewWorld = false,
            ),
        )
        assertTrue(srcPacked in sim2.lavaSources)
        assertTrue(flowPacked in sim2.flowingLava)
        assertFalse(srcPacked in sim2.waterSources)
        // Continues flowing after load
        sim2.updateWaterFlow(1.05f)
        assertEquals(BlockId.LAVA, sim2.world.getBlock(2, 1, 10))

        // Legacy save (pre-placed BlockId.LAVA in chunks, empty waterFlow list) auto-adopts as active lava source
        val simLegacy = newSim()
        simLegacy.applyLoadedWorld(
            WorldLoadPayload(
                meta = snap.meta,
                chunks = snap.chunks.mapIndexed { i, b -> i to b },
                slots = snap.slots.mapIndexed { i, s -> i to s },
                bossProgress = snap.bossProgress,
                waterFlow = emptyList(),
                isNewWorld = false,
            ),
        )
        assertTrue(srcPacked in simLegacy.lavaSources)
        simLegacy.updateWaterFlow(1.05f)
        assertEquals(BlockId.LAVA, simLegacy.world.getBlock(2, 1, 10))
    }

    @Test
    fun flowingWaterAdjacentToTwoOrMoreSourcesBecomesSource() {
        val sim = newSim()
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        // Build enclosed 2x2 pool at Y=2 (Z=14..15, X=0..1)
        for (x in -1..2) {
            for (z in 13..16) {
                sim.world.setBlock(x, 1, z, BlockId.STONE)
                val isBorder = x == -1 || x == 2 || z == 13 || z == 16
                sim.world.setBlock(x, 2, z, if (isBorder) BlockId.STONE else BlockId.AIR)
            }
        }
        sim.playerX = 0.5f
        sim.playerY = 4.0f
        sim.playerZ = 14.5f

        // Place first source at (0, 2, 14) and let it flow into (1, 2, 14) and (0, 2, 15)
        sim.world.setBlock(0, 2, 14, BlockId.WATER)
        sim.registerWaterSource(0, 2, 14)
        sim.updateWaterFlow(0.55f)
        assertTrue(GrowthNode.packCoord(1, 2, 14) in sim.flowingWater)
        assertTrue(GrowthNode.packCoord(0, 2, 15) in sim.flowingWater)

        // Pour second source at opposite diagonal corner (1, 2, 15) -> both flowing corners promote immediately
        sim.slots[0] = InventorySlot(ItemId.BUCKET_WATER, 1)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(1.5f, 4f, 15.5f, 0f, -1f, 0f, RaycastHit(1, 1, 15, 0, 1, 0, 2f))
        for (x in 0..1) for (z in 14..15) {
            val p = GrowthNode.packCoord(x, 2, z)
            assertTrue("($x,2,$z) should be a water source", p in sim.waterSources)
            assertFalse("($x,2,$z) should no longer be flowing water", p in sim.flowingWater)
        }

        // Scoop (1, 2, 14) -> succeeds, then refills and converts back into a source on next water wave
        sim.slots[0] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.handlePlaceOrUse(1.5f, 4f, 14.5f, 0f, -1f, 0f, RaycastHit(1, 1, 14, 0, 1, 0, 2f))
        assertEquals(ItemId.BUCKET_WATER, sim.slots[0].itemId)
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 2, 14))

        sim.updateWaterFlow(0.55f)
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 2, 14))
        assertTrue(GrowthNode.packCoord(1, 2, 14) in sim.waterSources)
        assertFalse(GrowthNode.packCoord(1, 2, 14) in sim.flowingWater)

        // Vertical water column between two stacked sources must NOT promote the middle falling tile
        val vx = 10
        val vz = 14
        sim.world.setBlock(vx, 0, vz, BlockId.STONE)
        for (y in 1..4) sim.world.setBlock(vx, y, vz, BlockId.AIR)
        sim.world.setBlock(vx, 3, vz, BlockId.WATER)
        sim.registerWaterSource(vx, 3, vz)
        sim.world.setBlock(vx, 1, vz, BlockId.WATER)
        sim.registerWaterSource(vx, 1, vz)
        sim.updateWaterFlow(0.55f)
        assertEquals(BlockId.WATER, sim.world.getBlock(vx, 2, vz))
        assertTrue(GrowthNode.packCoord(vx, 2, vz) in sim.flowingWater)
        assertFalse(GrowthNode.packCoord(vx, 2, vz) in sim.waterSources)
    }

    @Test
    fun flowingLavaRequiresThreeOrMoreAdjacentSourcesToBecomeSource() {
        val sim = newSim()
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        // Build enclosed cross-shaped basin centered at (1, 2, 20)
        for (x in -1..3) {
            for (z in 18..22) {
                sim.world.setBlock(x, 1, z, BlockId.STONE)
                sim.world.setBlock(x, 2, z, BlockId.STONE)
            }
        }
        val center = GrowthNode.packCoord(1, 2, 20)
        val west = GrowthNode.packCoord(0, 2, 20)
        val east = GrowthNode.packCoord(2, 2, 20)
        val north = GrowthNode.packCoord(1, 2, 19)
        val south = GrowthNode.packCoord(1, 2, 21)
        for (p in listOf(center, west, east, north, south)) {
            sim.world.setBlock(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p), BlockId.AIR)
        }
        sim.playerX = 1.5f
        sim.playerY = 4.0f
        sim.playerZ = 20.5f

        // Two opposite lava sources (West & East) -> center fills as flowing lava, must NOT promote
        sim.world.setBlock(0, 2, 20, BlockId.LAVA)
        sim.registerLavaSource(0, 2, 20)
        sim.world.setBlock(2, 2, 20, BlockId.LAVA)
        sim.registerLavaSource(2, 2, 20)
        sim.updateWaterFlow(1.05f)
        assertEquals(BlockId.LAVA, sim.world.getBlock(1, 2, 20))
        assertTrue(center in sim.flowingLava)
        assertFalse("2 adjacent lava sources must not convert flowing lava", center in sim.lavaSources)

        // Add a third lava source (North) -> center now touches 3 sources and promotes immediately
        sim.world.setBlock(1, 2, 19, BlockId.LAVA)
        sim.registerLavaSource(1, 2, 19)
        assertTrue("3 adjacent lava sources must convert flowing lava to source", center in sim.lavaSources)
        assertFalse(center in sim.flowingLava)

        // Verify the promoted lava center can be scooped into a bucket and regenerates as a source
        sim.slots[0] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(1.5f, 4f, 20.5f, 0f, -1f, 0f, RaycastHit(1, 1, 20, 0, 1, 0, 2f))
        assertEquals(ItemId.BUCKET_LAVA, sim.slots[0].itemId)
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 2, 20))

        sim.updateWaterFlow(1.05f)
        assertEquals(BlockId.LAVA, sim.world.getBlock(1, 2, 20))
        assertTrue(center in sim.lavaSources)
        assertFalse(center in sim.flowingLava)
    }
}
