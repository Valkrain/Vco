package com.example

import com.example.game.core.BlockId
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.core.VoxelLightProps
import com.example.game.core.WorldGrid
import com.example.game.render.CelestialArtGenerator
import com.example.game.render.DynamicVoxelBatch
import com.example.game.render.VoxelMesher
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoxelLightingAndSkyTest {

    private fun newSim(): GameSimulation = GameSimulation(
        input = com.example.game.core.InputState(),
        commands = com.example.game.core.CommandBus(),
        audio = com.example.game.audio.ProceduralAudioEngine(),
        onHudUpdate = {},
        onRequestSave = {},
        onRequestClearSave = {},
    )

    private fun emptyWorldWithLighting(): WorldGrid {
        val world = WorldGrid()
        world.clear()
        VoxelLightEngine.recomputeAll(world, furnaceLit = false)
        return world
    }

    private fun sealOpaqueRoom(world: WorldGrid, x0: Int, y0: Int, z0: Int, x1: Int, y1: Int, z1: Int) {
        for (y in y0..y1) {
            for (z in z0..z1) {
                for (x in x0..x1) {
                    val onWall = x == x0 || x == x1 || y == y0 || y == y1 || z == z0 || z == z1
                    if (onWall) {
                        world.setBlock(x, y, z, BlockId.STONE)
                    } else {
                        world.setBlock(x, y, z, BlockId.AIR)
                    }
                }
            }
        }
    }

    @Test
    fun skyLightIsMaxInOpenAirZeroInSealedRoomAndAttenuatedByWaterAndLeaves() {
        val world = emptyWorldWithLighting()
        sealOpaqueRoom(world, 0, 2, 0, 4, 6, 4)
        // Enclosed vertical water shaft so daylight enters strictly from above (no side open-air leakage)
        for (wy in 9..10) {
            world.setBlock(-5, wy, -6, BlockId.STONE)
            world.setBlock(-7, wy, -6, BlockId.STONE)
            world.setBlock(-6, wy, -5, BlockId.STONE)
            world.setBlock(-6, wy, -7, BlockId.STONE)
        }
        world.setBlock(-6, 10, -6, BlockId.WATER)
        world.setBlock(-6, 9, -6, BlockId.WATER)
        world.setBlock(-10, 10, -6, BlockId.OAK_LEAVES)
        VoxelLightEngine.recomputeAll(world, furnaceLit = false)

        // Open sky above roof
        assertEquals(15, world.getSkyLightRaw(2, 8, 2))
        // Inside sealed opaque room
        assertEquals(0, world.getSkyLightRaw(2, 4, 2))
        assertEquals(0, world.getSkyLightRaw(1, 3, 1))
        // Water attenuates sky light by 2 per vertical block
        assertEquals(13, world.getSkyLightRaw(-6, 10, -6))
        assertEquals(11, world.getSkyLightRaw(-6, 9, -6))
        // Leaves attenuate sky light by 1 per vertical block
        assertEquals(14, world.getSkyLightRaw(-10, 10, -6))
    }

    @Test
    fun torchEmitsRadialLightAndSolidWallBlocksIt() {
        val world = emptyWorldWithLighting()
        // Build a large sealed stone chamber with an opaque dividing wall at x = 4
        sealOpaqueRoom(world, 0, 2, 0, 8, 6, 4)
        for (y in 3..5) {
            for (z in 1..3) {
                world.setBlock(4, y, z, BlockId.STONE)
            }
        }
        // Place torch in left half at (2, 4, 2)
        world.setBlock(2, 4, 2, BlockId.TORCH)
        VoxelLightEngine.recomputeAll(world, furnaceLit = false)

        assertEquals(14, world.getBlockLightRaw(2, 4, 2))
        assertEquals(13, world.getBlockLightRaw(3, 4, 2))
        assertEquals(13, world.getBlockLightRaw(2, 4, 1))
        assertEquals(12, world.getBlockLightRaw(1, 4, 1))
        assertEquals(0, world.getBlockLightRaw(2, 4, 0)) // opaque wall itself blocks light
        // Beyond the solid dividing wall must remain completely dark
        assertEquals(0, world.getBlockLightRaw(5, 4, 2))
        assertEquals(0, world.getBlockLightRaw(6, 4, 2))
    }

    @Test
    fun allLightBlocksEmitConfiguredRadii() {
        assertEquals(15, VoxelLightProps.emissionFor(BlockId.LAVA))
        assertEquals(15, VoxelLightProps.emissionFor(BlockId.LANTERN))
        assertEquals(15, VoxelLightProps.emissionFor(BlockId.GLOWSTONE))
        assertEquals(14, VoxelLightProps.emissionFor(BlockId.TORCH))
        assertEquals(0, VoxelLightProps.emissionFor(BlockId.FURNACE, furnaceLit = false))
        assertEquals(13, VoxelLightProps.emissionFor(BlockId.FURNACE, furnaceLit = true))
        assertTrue(VoxelLightProps.heldItemLightLevel(BlockId.TORCH.toInt() and 0xFF) > 0.8f)
        assertTrue(VoxelLightProps.heldItemLightLevel(BlockId.LANTERN.toInt() and 0xFF) > 0.9f)
        assertEquals(0f, VoxelLightProps.heldItemLightLevel(BlockId.COBBLESTONE.toInt() and 0xFF), 1e-5f)
    }

    @Test
    fun furnaceEmitsLightOnlyWhenActivelySmelting() {
        val sim = newSim()
        sim.world.clear()
        sealOpaqueRoom(sim.world, 0, 2, 0, 6, 6, 6)
        sim.world.setBlock(3, 4, 3, BlockId.FURNACE)
        sim.activeFurnaceRecipeId = null
        VoxelLightEngine.recomputeAll(sim.world, furnaceLit = false)

        // Inactive furnace should be completely dark inside sealed room
        assertEquals(0, sim.world.getBlockLightRaw(3, 4, 3))
        assertEquals(0, sim.world.getBlockLightRaw(4, 4, 3))

        // Start smelting -> emits level 13 radially
        sim.activeFurnaceRecipeId = "iron_ingot"
        sim.syncFurnaceLighting()
        assertEquals(13, sim.world.getBlockLightRaw(3, 4, 3))
        assertEquals(12, sim.world.getBlockLightRaw(4, 4, 3))

        // Finish smelting -> extinguishes back to 0
        sim.activeFurnaceRecipeId = null
        sim.syncFurnaceLighting()
        assertEquals(0, sim.world.getBlockLightRaw(3, 4, 3))
        assertEquals(0, sim.world.getBlockLightRaw(4, 4, 3))
    }

    @Test
    fun torchCrossingChunkBorderMarksNeighborChunkDirty() {
        val sim = newSim()
        sim.world.clear()
        VoxelLightEngine.recomputeAll(sim.world, furnaceLit = false)
        sim.world.dirty.fill(false)

        // Chunk boundaries lie at WORLD_MIN_X (-56) + 16*k, so x=7 and x=8 straddle a seam
        val cxWest = WorldGrid.worldToChunkX(7)
        val cxEast = WorldGrid.worldToChunkX(8)
        assertNotEquals(cxWest, cxEast)

        sim.world.setBlock(8, 4, 0, BlockId.TORCH)
        val cy = WorldGrid.worldToChunkY(4)
        val cz = WorldGrid.worldToChunkZ(0)
        assertTrue(
            "East chunk containing torch must be dirty",
            sim.world.dirty[WorldGrid.chunkIndexFor(cxEast, cy, cz)],
        )
        assertTrue(
            "West neighbor chunk receiving cross-border light must be dirty",
            sim.world.dirty[WorldGrid.chunkIndexFor(cxWest, cy, cz)],
        )
        assertEquals(13, sim.world.getBlockLightRaw(7, 4, 0))

        // Clear dirty flags and verify removal also cleans up neighbor chunk light
        sim.world.dirty.fill(false)
        sim.world.setBlock(8, 4, 0, BlockId.AIR)
        assertEquals(0, sim.world.getBlockLightRaw(7, 4, 0))
        assertTrue(sim.world.dirty[WorldGrid.chunkIndexFor(cxWest, cy, cz)])
    }

    @Test
    fun celestialArtGeneratorProduces128x128SpritesAnd8DistinctMoonPhases() {
        val size = CelestialArtGenerator.TEX_SIZE
        assertEquals(128, size)

        val sun = CelestialArtGenerator.generateSunPixels()
        val moon = CelestialArtGenerator.generateMoonPixels()
        assertEquals(size * size, sun.size)
        assertEquals(size * size, moon.size)

        val centerIdx = (size / 2) * size + (size / 2)
        val sunCenterAlpha = (sun[centerIdx] ushr 24) and 0xFF
        val moonCenterAlpha = (moon[centerIdx] ushr 24) and 0xFF
        assertTrue("Sun core must be opaque", sunCenterAlpha > 240)
        assertTrue("Moon core must be opaque", moonCenterAlpha > 240)
        assertEquals("Sun corner must be transparent", 0, (sun[0] ushr 24) and 0xFF)
        assertEquals("Moon corner must be transparent", 0, (moon[0] ushr 24) and 0xFF)

        val phaseAngles = (0 until 8).map { CelestialArtGenerator.phaseAngleRadians(it) }.toSet()
        assertEquals(8, phaseAngles.size)
        assertEquals(0, VoxelLightEngine.moonPhaseFromDayCount(8))
        assertEquals(7, VoxelLightEngine.moonPhaseFromDayCount(-1))
    }

    @Test
    fun voxelMesherAndDynamicBatchEmit13FloatStrideWithLightChannels() {
        assertEquals(13, VoxelMesher.FLOATS_PER_VERTEX)
        assertEquals(52, VoxelMesher.BYTES_PER_VERTEX)

        val world = emptyWorldWithLighting()
        world.setBlock(2, 4, 2, BlockId.STONE)
        world.setBlock(3, 4, 2, BlockId.TORCH)
        VoxelLightEngine.recomputeAll(world, furnaceLit = false)

        val cx = WorldGrid.worldToChunkX(2)
        val cy = WorldGrid.worldToChunkY(4)
        val cz = WorldGrid.worldToChunkZ(2)
        val mesh = VoxelMesher.buildChunkMesh(world, cx, cy, cz)
        assertTrue(mesh.opaqueVertexCount > 0)
        val opBuf = mesh.opaqueBuffer!!
        assertEquals(mesh.opaqueVertexCount * 13, opBuf.remaining())

        var foundLitBlockVert = false
        for (i in 0 until mesh.opaqueVertexCount) {
            val sky = opBuf.get(i * 13 + 11)
            val blk = opBuf.get(i * 13 + 12)
            assertTrue("skyLight out of range: $sky", sky in 0f..1f)
            assertTrue("blockLight out of range: $blk", blk in 0f..1f)
            if (blk > 0.5f) foundLitBlockVert = true
        }
        assertTrue("Stone next to torch must have lit blockLight vertices", foundLitBlockVert)

        val batch = DynamicVoxelBatch(64)
        batch.setLight(0.25f, 0.75f)
        batch.addBox(0f, 0f, 0f, 1f, 1f, 1f, TileId.STONE, TileId.STONE, TileId.STONE)
        val bBuf = batch.upload()
        assertEquals(36, batch.vertexCount)
        assertEquals(0.25f, bBuf.get(11), 1e-4f)
        assertEquals(0.75f, bBuf.get(12), 1e-4f)
        batch.reset()
        assertEquals(1f, batch.curSkyLight, 1e-4f)
        assertEquals(0f, batch.curBlockLight, 1e-4f)
        assertFalse(batch.vertexCount > 0)
    }
}
