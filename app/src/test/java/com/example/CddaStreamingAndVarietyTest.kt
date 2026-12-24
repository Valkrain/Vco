package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaBuildingVariants
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.SaveSnapshot
import com.example.game.core.StreamedColumn
import com.example.game.core.TimeFreezeDebugWorldGenerator
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.core.WorldSeedCodec
import com.example.game.data.WorldBackupCodec
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaStreamingAndVarietyTest {

    @Test
    fun sameAlphanumericSeedProducesIdenticalFarWorldAndDifferentSeedDiverges() {
        val seedA = WorldSeedCodec.resolveSeed("DEAD-CITY-42")
        val seedA2 = WorldSeedCodec.resolveSeed("DEAD-CITY-42")
        val seedB = WorldSeedCodec.resolveSeed("RUST-HARBOR-99")
        assertEquals(seedA, seedA2)
        assertNotEquals(seedA, seedB)

        val w1 = WorldGrid().apply { enableStreaming() }
        val w2 = WorldGrid().apply { enableStreaming() }
        val w3 = WorldGrid().apply { enableStreaming() }

        // Far outside legacy +-56 bounds
        CddaDistrictGenerator.generateChunkColumn(w1, 20, -20, seedA)
        CddaDistrictGenerator.generateChunkColumn(w2, 20, -20, seedA2)
        CddaDistrictGenerator.generateChunkColumn(w3, 20, -20, seedB)

        var diffsVsDifferent = 0
        for (wy in -2..6) {
            for (wz in -320 until -304) {
                for (wx in 320 until 336) {
                    val b1 = w1.getBlock(wx, wy, wz)
                    val b2 = w2.getBlock(wx, wy, wz)
                    val b3 = w3.getBlock(wx, wy, wz)
                    assertEquals("Same seed must match at ($wx,$wy,$wz)", b1, b2)
                    if (b1 != b3) diffsVsDifferent++
                }
            }
        }
        assertTrue("Different seeds should diverge in outer city blocks, got $diffsVsDifferent diffs", diffsVsDifferent > 0)
    }

    @Test
    fun chunkGenerationIsOrderIndependentAcrossBorders() {
        val seed = WorldSeedCodec.resolveSeed("SEAM-CHECK-7")
        val fwd = WorldGrid().apply { enableStreaming() }
        val rev = WorldGrid().apply { enableStreaming() }

        // Generate two neighboring columns straddling a 28x28 lot boundary in opposite orders
        CddaDistrictGenerator.generateChunkColumn(fwd, 5, 5, seed)
        CddaDistrictGenerator.generateChunkColumn(fwd, 6, 5, seed)
        CddaDistrictGenerator.generateChunkColumn(fwd, 5, 6, seed)
        CddaDistrictGenerator.generateChunkColumn(fwd, 6, 6, seed)

        CddaDistrictGenerator.generateChunkColumn(rev, 6, 6, seed)
        CddaDistrictGenerator.generateChunkColumn(rev, 5, 6, seed)
        CddaDistrictGenerator.generateChunkColumn(rev, 6, 5, seed)
        CddaDistrictGenerator.generateChunkColumn(rev, 5, 5, seed)

        for (wy in -2..8) {
            for (wz in 80 until 112) {
                for (wx in 80 until 112) {
                    assertEquals(
                        "Order-independence failed at ($wx,$wy,$wz)",
                        fwd.getBlock(wx, wy, wz),
                        rev.getBlock(wx, wy, wz),
                    )
                }
            }
        }
    }

    @Test
    fun buildingVariantsAndRotationsAreDiverseWithinEveryDistrict() {
        val seed = 900123L
        for (district in UrbanDistrict.entries) {
            val seenVariants = HashSet<Int>()
            val seenRotations = HashSet<Int>()
            for (cz in -8..8) {
                for (cx in -8..8) {
                    seenVariants.add(CddaBuildingVariants.archetypeFor(seed, district, cx, cz))
                    seenRotations.add(CddaBuildingVariants.rotationFor(seed, cx, cz))
                }
            }
            assertTrue("District $district should have >= 3 variants, got $seenVariants", seenVariants.size >= 3)
            assertEquals("District $district should use all 4 rotations", 4, seenRotations.size)
        }
    }

    @Test
    fun infiniteStreamingEvictsAndReloadsEditsFromDiskStore() {
        val disk = HashMap<Long, StreamedColumn>()
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
            onLoadStreamedColumn = { _, cx, cz, chunksY ->
                val saved = disk[WorldGrid.packColumnKey(cx, cz)] ?: return@GameSimulation null
                StreamedColumn(cx, cz, chunksY).also { out ->
                    for (cy in 0 until chunksY) saved.voxels[cy].copyInto(out.voxels[cy])
                    out.hasGenerated = true
                    out.needsSave = false
                }
            },
            onSaveStreamedColumns = { _, cols ->
                for (col in cols) {
                    val copy = StreamedColumn(col.cx, col.cz, col.voxels.size)
                    for (cy in col.voxels.indices) col.voxels[cy].copyInto(copy.voxels[cy])
                    disk[WorldGrid.packColumnKey(col.cx, col.cz)] = copy
                }
            },
        )
        sim.viewDistanceChunks = 2
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = 777111L)
        assertTrue(sim.world.isStreaming)

        // Move far past the old +-56 boundary and place a distinct marker block
        sim.playerX = 160.5f
        sim.playerZ = -160.5f
        sim.updateCddaExploration()
        assertTrue("Marker column should be loaded", sim.world.hasColumn(10, -10))
        sim.world.setBlock(162, 2, -158, BlockId.DIAMOND_BLOCK)
        assertEquals(BlockId.DIAMOND_BLOCK, sim.world.getBlock(162, 2, -158))

        // Walk very far away so (10, -10) evicts and flushes to disk
        sim.playerX = 480.5f
        sim.playerZ = 320.5f
        sim.updateCddaExploration()
        assertTrue("Old column should be evicted from active RAM", !sim.world.hasColumn(10, -10))
        assertTrue("Evicted modified column must be stored on disk", disk.containsKey(WorldGrid.packColumnKey(10, -10)))

        // Return to (160, -160) and confirm exact player edit reloaded from disk
        sim.playerX = 160.5f
        sim.playerZ = -160.5f
        sim.updateCddaExploration()
        assertEquals(BlockId.DIAMOND_BLOCK, sim.world.getBlock(162, 2, -158))
    }

    @Test
    fun viewDistanceSliderClampsResizesWindowAndRoundTripsBackupCodecV7() {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        var lastViewDist = -1
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = { lastViewDist = it.viewDistanceChunks },
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = 424242L)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false

        // Clamp high
        sim.commands.post(GameCommand.UpdateSettings(0.24f, 72f, true, true, true, viewDistanceChunks = 25))
        sim.step(0.016f, processCommands = true)
        assertEquals(10, sim.viewDistanceChunks)
        assertEquals(10, lastViewDist)

        // Clamp low & verify streaming window shrinks cleanly
        sim.commands.post(GameCommand.UpdateSettings(0.24f, 72f, true, true, true, viewDistanceChunks = 1))
        sim.step(0.016f, processCommands = true)
        assertEquals(2, sim.viewDistanceChunks)
        assertTrue("Shrinking view distance should trim active column count, got ${sim.world.streamedColumnCount()}", sim.world.streamedColumnCount() <= 49)

        // Backup codec v7 preserves viewDistanceChunks and unclamped streaming player coordinates
        val meta = WorldMetaData(
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            worldSeed = 424242L,
            playerX = 285.25f,
            playerY = 1.5f,
            playerZ = -412.75f,
            viewDistanceChunks = 7,
        )
        val snap = SaveSnapshot(
            meta = meta,
            chunks = emptyArray(),
            slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
            bossProgress = emptyList(),
        )
        val decoded = WorldBackupCodec.decode(WorldBackupCodec.encode(snap))
        assertEquals(7, decoded.payload.meta.viewDistanceChunks)
        assertEquals(285.25f, decoded.payload.meta.playerX, 0.001f)
        assertEquals(-412.75f, decoded.payload.meta.playerZ, 0.001f)
        assertTrue("Streaming decode should not flag world with empty chunks array as new", !decoded.payload.isNewWorld)
        assertEquals(424242L, decoded.payload.meta.worldSeed)
    }

    @Test
    fun guaranteedStartPlazaStillMatchesCommercialCenterAndAdjacentQuadrants() {
        val w = WorldGrid()
        TimeFreezeDebugWorldGenerator.generate(w, worldSeed = 123456L, initialRadiusChunks = 3)
        assertEquals(UrbanDistrict.COMMERCIAL, CddaDistrictGenerator.districtAt(123456L, 0, 0))
        assertEquals(UrbanDistrict.RESIDENTIAL, CddaDistrictGenerator.districtAt(123456L, -24, -24))
        assertEquals(UrbanDistrict.INDUSTRIAL, CddaDistrictGenerator.districtAt(123456L, 24, -24))
        assertEquals(UrbanDistrict.SOCIAL, CddaDistrictGenerator.districtAt(123456L, -24, 24))
        assertEquals(UrbanDistrict.DERELICT, CddaDistrictGenerator.districtAt(123456L, 24, 24))
        assertEquals(BlockId.ASPHALT, w.getBlock(0, 0, 0))
    }

    @Test
    fun asyncChunkSchedulerStaggersAndMatchesSyncGeneration() {
        val seed = WorldSeedCodec.resolveSeed("ASYNC-STREAM-1")
        val syncWorld = WorldGrid().apply { enableStreaming() }
        val asyncWorld = WorldGrid().apply { enableStreaming() }
        val scheduler = com.example.game.core.ChunkStreamScheduler(maxAttachPerTick = 2, maxInFlight = 8)
        val genSet = HashSet<Long>()
        try {
            // Queue radius 2 (25 columns) and verify background worker populates them staggered at <= 2 per tick
            var maxAttachedInOneTick = 0
            var totalTicks = 0
            while (asyncWorld.streamedColumnCount() < 25 && totalTicks < 120) {
                val delta = scheduler.tick(
                    world = asyncWorld,
                    slotId = "test_slot",
                    playerX = 0.5f,
                    playerZ = 0.5f,
                    lookDirX = 0f,
                    lookDirZ = -1f,
                    worldSeed = seed,
                    generatedChunks = genSet,
                    radiusChunks = 2,
                    loadColumn = null,
                    onEvictColumn = null,
                )
                if (delta > maxAttachedInOneTick) maxAttachedInOneTick = delta
                if (asyncWorld.streamedColumnCount() < 25) Thread.sleep(10)
                totalTicks++
            }
            assertEquals("Expected all 25 radius-2 columns to stream in", 25, asyncWorld.streamedColumnCount())
            assertTrue("Expected staggered attachment <= 2 per tick, got $maxAttachedInOneTick", maxAttachedInOneTick in 1..2)

            // Verify detached off-thread generation matches synchronous generation voxel-for-voxel
            CddaDistrictGenerator.generateChunkColumn(syncWorld, 1, -2, seed)
            for (wy in -2..8) {
                for (wz in -32 until -16) {
                    for (wx in 16 until 32) {
                        assertEquals(
                            "Async vs sync mismatch at ($wx,$wy,$wz)",
                            syncWorld.getBlock(wx, wy, wz),
                            asyncWorld.getBlock(wx, wy, wz),
                        )
                    }
                }
            }
        } finally {
            scheduler.shutdown()
        }
    }

    @Test
    fun continuousShopStripAndLargeDistrictNeighborhoodsHaveHousesAndFactories() {
        val seed = 123456L
        // Both sides of the main east-west avenue (lot centers wz=-14 and wz=13) form a continuous commercial shop strip
        for (cellX in -3..2) {
            val lotCenterX = cellX * CddaDistrictGenerator.GRID_PERIOD + 13
            assertEquals("North avenue strip cell $cellX", UrbanDistrict.COMMERCIAL, CddaDistrictGenerator.districtAt(seed, lotCenterX, -14))
            assertEquals("South avenue strip cell $cellX", UrbanDistrict.COMMERCIAL, CddaDistrictGenerator.districtAt(seed, lotCenterX, 13))
        }
        // Behind the strip, each quadrant spans multiple full city blocks of the same district
        for (cellZ in -4..-2) {
            val czMid = cellZ * CddaDistrictGenerator.GRID_PERIOD + 13
            for (cellX in -4..-2) {
                val cxMid = cellX * CddaDistrictGenerator.GRID_PERIOD + 13
                assertEquals("NW residential block ($cellX,$cellZ)", UrbanDistrict.RESIDENTIAL, CddaDistrictGenerator.districtAt(seed, cxMid, czMid))
            }
            for (cellX in 1..3) {
                val cxMid = cellX * CddaDistrictGenerator.GRID_PERIOD + 13
                assertEquals("NE industrial block ($cellX,$cellZ)", UrbanDistrict.INDUSTRIAL, CddaDistrictGenerator.districtAt(seed, cxMid, czMid))
            }
        }
        // Verify residential houses have tall gabled roofs (y >= 11) and mega-factories have smokestacks (y >= 16)
        var maxResY = 0
        var maxIndY = 0
        for (cellZ in -8..8) {
            for (cellX in -8..8) {
                if (maxResY == 0 && CddaBuildingVariants.archetypeFor(seed, UrbanDistrict.RESIDENTIAL, cellX, cellZ) == 0) {
                    CddaBuildingVariants.stampLot(seed, UrbanDistrict.RESIDENTIAL, cellX, cellZ, 0, 15, 0, 15) { _, y, _, id ->
                        if (id != BlockId.AIR && y > maxResY) maxResY = y
                    }
                }
                if (maxIndY == 0 && CddaBuildingVariants.archetypeFor(seed, UrbanDistrict.INDUSTRIAL, cellX, cellZ) == 0) {
                    CddaBuildingVariants.stampLot(seed, UrbanDistrict.INDUSTRIAL, cellX, cellZ, 0, 15, 0, 15) { _, y, _, id ->
                        if (id != BlockId.AIR && y > maxIndY) maxIndY = y
                    }
                }
            }
        }
        assertTrue("Expected two-story gabled house peak >= 11, got $maxResY", maxResY >= 11)
        assertTrue("Expected mega-factory smokestack peak >= 16, got $maxIndY", maxIndY >= 16)
    }
}
