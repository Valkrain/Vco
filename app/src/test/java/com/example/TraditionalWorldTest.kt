package com.example

import com.example.game.core.BiomeKind
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.ChestSlotSave
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.SaveSnapshot
import com.example.game.core.TraditionalWorldGenerator
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.core.WorldSeedCodec
import com.example.game.data.WorldBackupCodec
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TraditionalWorldTest {

    @Test
    fun seedCodecHandlesBlankNumericAndTextInputsDeterministically() {
        val r1 = WorldSeedCodec.resolveSeed("")
        val r2 = WorldSeedCodec.resolveSeed("   ")
        assertTrue("Blank seed should generate positive random seed", r1 > 0L)
        assertTrue("Blank seed should generate positive random seed", r2 > 0L)

        assertEquals(420771L, WorldSeedCodec.resolveSeed("420771"))
        assertEquals(999L, WorldSeedCodec.resolveSeed("  999  "))
        assertEquals(WorldSeedCodec.resolveSeed("VoidCraft Peaks"), WorldSeedCodec.resolveSeed("VoidCraft Peaks"))
        assertNotEquals(WorldSeedCodec.resolveSeed("Alpha Valley"), WorldSeedCodec.resolveSeed("Beta Ridge"))
    }

    @Test
    fun growthNodePacksWideTraditionalBoundsAndPreservesLegacySkyblockBits() {
        // Legacy Skyblock coordinate stays unchanged (no WIDE_FLAG bit)
        val sky = GrowthNode.packCoord(-5, 3, 12)
        assertEquals(-5, GrowthNode.unpackX(sky))
        assertEquals(3, GrowthNode.unpackY(sky))
        assertEquals(12, GrowthNode.unpackZ(sky))

        // Extreme Traditional bounds round-trip faithfully
        val corners = listOf(
            Triple(-80, -32, -80),
            Triple(79, 31, 79),
            Triple(-80, 0, 79),
            Triple(79, -27, -80),
            Triple(0, -32, 0),
        )
        for ((x, y, z) in corners) {
            val packed = GrowthNode.packCoord(x, y, z)
            assertEquals("X mismatch for ($x,$y,$z)", x, GrowthNode.unpackX(packed))
            assertEquals("Y mismatch for ($x,$y,$z)", y, GrowthNode.unpackY(packed))
            assertEquals("Z mismatch for ($x,$y,$z)", z, GrowthNode.unpackZ(packed))
        }
    }

    @Test
    fun traditionalGeneratorIsDeterministicPerSeedAndDistinctAcrossSeeds() {
        val worldA = WorldGrid()
        val resA = TraditionalWorldGenerator.generate(worldA, 123456789L)
        val worldB = WorldGrid()
        val resB = TraditionalWorldGenerator.generate(worldB, 123456789L)
        val worldC = WorldGrid()
        val resC = TraditionalWorldGenerator.generate(worldC, 987654321L)

        assertEquals(resA.altarX, resB.altarX)
        assertEquals(resA.altarY, resB.altarY)
        assertEquals(resA.altarZ, resB.altarZ)
        assertEquals(resA.portalX, resB.portalX)
        assertEquals(resA.portalY, resB.portalY)
        assertEquals(resA.portalZ, resB.portalZ)
        assertEquals(resA.chestLoot.size, resB.chestLoot.size)
        assertEquals(WorldGrid.TRADITIONAL_TOTAL_CHUNKS, worldA.totalChunks)
        for (i in 0 until worldA.totalChunks) {
            assertArrayEquals("Chunk $i mismatch for same seed", worldA.chunks[i], worldB.chunks[i])
        }

        var diffs = 0
        for (i in 0 until worldA.totalChunks) {
            if (!worldA.chunks[i].contentEquals(worldC.chunks[i])) diffs++
        }
        assertTrue("Different seeds must produce distinct terrain", diffs > 20)
    }

    @Test
    fun traditionalWorldHasAllSixBiomesElevationCavesOresLavaLakesMineshaftsAndLandmarks() {
        val world = WorldGrid()
        val result = TraditionalWorldGenerator.generate(world, 7774242L)

        assertTrue(world.isTraditional)
        assertEquals(10, world.chunksX)
        assertEquals(4, world.chunksY)
        assertEquals(10, world.chunksZ)
        assertEquals(0, world.seaLevel)
        assertEquals(BlockId.BEDROCK, world.getBlock(0, WorldGrid.TRADITIONAL_MIN_Y, 0))

        // All 6 biomes appear with meaningful footprints
        for (biome in BiomeKind.entries) {
            assertTrue(
                "Expected biome $biome to be generated",
                (result.biomeCounts[biome] ?: 0) > 200,
            )
        }

        // Dry solid spawn above sea level with clear air headroom
        val sx = result.spawnX.toInt().coerceIn(world.minX, world.maxX)
        val sy = result.spawnY.toInt().coerceIn(world.minY, world.maxY)
        val sz = result.spawnZ.toInt().coerceIn(world.minZ, world.maxZ)
        assertTrue("Spawn Y ($sy) should be above sea level", sy >= 2)
        assertTrue("Block under spawn must be solid", BlockRegistry.isSolid(world.getBlock(sx, sy - 1, sz)))
        assertFalse("Spawn headroom must be passable", BlockRegistry.isSolid(world.getBlock(sx, sy, sz)))

        // Landmarks placed at reported coordinates
        assertEquals(BlockId.ALTAR_PEDESTAL, world.getBlock(result.altarX, result.altarY, result.altarZ))
        assertEquals(BlockId.PORTAL_FRAME, world.getBlock(result.portalX + 2, result.portalY, result.portalZ))

        // Scan volume for elevation range, water level, caves, deepslate, lava lakes, mineshafts, and ores
        var waterCount = 0
        var lavaCount = 0
        var caveAirDeep = 0
        var deepslateCount = 0
        var stoneOreCount = 0
        var deepOreCount = 0
        var fenceCount = 0
        var torchCount = 0
        var planksCount = 0
        var chestCount = 0
        var highTerrainCount = 0

        for (i in 0 until world.totalChunks) {
            val chunk = world.chunks[i]
            val cy = i / (world.chunksX * world.chunksZ)
            val originY = world.originY(cy)
            for (ly in 0 until WorldGrid.CHUNK_SIZE) {
                val wy = originY + ly
                for (lz in 0 until WorldGrid.CHUNK_SIZE) {
                    for (lx in 0 until WorldGrid.CHUNK_SIZE) {
                        val b = chunk[WorldGrid.voxelIndex(lx, ly, lz)]
                        when (b) {
                            BlockId.WATER -> if (wy <= 0) waterCount++
                            BlockId.LAVA -> if (wy <= -24) lavaCount++
                            BlockId.AIR -> if (wy in -26..-8) caveAirDeep++
                            BlockId.DEEPSLATE -> deepslateCount++
                            BlockId.COAL_ORE, BlockId.COPPER_ORE, BlockId.IRON_ORE, BlockId.GOLD_ORE,
                            BlockId.REDSTONE_ORE, BlockId.LAPIS_ORE, BlockId.DIAMOND_ORE, BlockId.EMERALD_ORE -> stoneOreCount++
                            BlockId.DEEPSLATE_COAL_ORE, BlockId.DEEPSLATE_COPPER_ORE, BlockId.DEEPSLATE_IRON_ORE,
                            BlockId.DEEPSLATE_GOLD_ORE, BlockId.DEEPSLATE_REDSTONE_ORE, BlockId.DEEPSLATE_LAPIS_ORE,
                            BlockId.DEEPSLATE_DIAMOND_ORE, BlockId.DEEPSLATE_EMERALD_ORE -> deepOreCount++
                            BlockId.FENCE -> fenceCount++
                            BlockId.TORCH -> torchCount++
                            BlockId.OAK_PLANKS -> if (wy <= -7) planksCount++
                            BlockId.CHEST -> chestCount++
                            BlockId.GRASS, BlockId.SNOW, BlockId.SAND -> if (wy >= 6) highTerrainCount++
                        }
                    }
                }
            }
        }

        assertTrue("Expected ocean water at or below sea level", waterCount > 500)
        assertTrue("Expected elevated terrain above Y=6", highTerrainCount > 200)
        assertTrue("Expected deep deepslate strata", deepslateCount > 50_000)
        assertTrue("Expected winding underground caves", caveAirDeep > 1000)
        assertTrue("Expected deep underground lava lakes", lavaCount > 200)
        assertTrue("Expected stone ore veins", stoneOreCount > 300)
        assertTrue("Expected deepslate ore veins", deepOreCount > 150)
        assertTrue("Expected mineshaft fence supports", fenceCount > 50)
        assertTrue("Expected mineshaft torches", torchCount > 20)
        assertTrue("Expected mineshaft plank walkways", planksCount > 200)
        assertTrue("Expected mineshaft loot chests", chestCount >= 3)
        assertTrue("Expected non-empty generated chest loot", result.chestLoot.isNotEmpty() && result.chestLoot.all { it.slots.isNotEmpty() })
        assertTrue("Expected starter animals near spawn", result.animalSpawns.size >= 6)
    }

    @Test
    fun backupCodecV6RoundTripsTraditional400ChunkWorldAndLandmarks() {
        val world = WorldGrid()
        val res = TraditionalWorldGenerator.generate(world, 314159265L)
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(BlockId.TORCH.toInt() and 0xFF, 16)
        val chestSaves = res.chestLoot.first().let { ch ->
            val packed = GrowthNode.packCoord(ch.x, ch.y, ch.z)
            ch.slots.mapIndexed { idx, s -> ChestSlotSave(packed, idx, s.itemId, s.count, s.durability, s.enchant) }
        }
        val meta = WorldMetaData(
            slotId = "slot_trad_test",
            worldName = "Emerald Valley",
            worldMode = WorldMode.TRADITIONAL,
            worldSeed = res.worldSeed,
            chunksX = world.chunksX,
            chunksY = world.chunksY,
            chunksZ = world.chunksZ,
            seaLevel = world.seaLevel,
            altarX = res.altarX,
            altarY = res.altarY,
            altarZ = res.altarZ,
            portalX = res.portalX,
            portalY = res.portalY,
            portalZ = res.portalZ,
            spawnX = res.spawnX,
            spawnY = res.spawnY,
            spawnZ = res.spawnZ,
            playerX = res.spawnX,
            playerY = res.spawnY,
            playerZ = res.spawnZ,
        )
        val snap = SaveSnapshot(
            meta = meta,
            chunks = world.chunks,
            slots = slots,
            bossProgress = emptyList(),
            chestSlots = chestSaves,
        )
        val encoded = WorldBackupCodec.encode(snap, savedAtMs = 123456L)
        val decoded = WorldBackupCodec.decode(encoded)

        assertEquals(WorldMode.TRADITIONAL, decoded.payload.meta.worldMode)
        assertEquals(314159265L, decoded.payload.meta.worldSeed)
        assertEquals(314159265L, decoded.summary.worldSeed)
        assertEquals(10, decoded.payload.meta.chunksX)
        assertEquals(4, decoded.payload.meta.chunksY)
        assertEquals(10, decoded.payload.meta.chunksZ)
        assertEquals(0, decoded.payload.meta.seaLevel)
        assertEquals(res.altarX, decoded.payload.meta.altarX)
        assertEquals(res.altarY, decoded.payload.meta.altarY)
        assertEquals(res.altarZ, decoded.payload.meta.altarZ)
        assertEquals(res.portalX, decoded.payload.meta.portalX)
        assertEquals(res.portalY, decoded.payload.meta.portalY)
        assertEquals(res.portalZ, decoded.payload.meta.portalZ)
        assertEquals(res.spawnX, decoded.payload.meta.spawnX, 0.001f)
        assertTrue("Expected chest loot to round-trip", decoded.payload.chestSlots.isNotEmpty())
        assertTrue("Expected non-empty decoded chunks", decoded.payload.chunks.size > 100)
    }
}
