package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CddaLockSystem
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.StreamedColumn
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ChunkZombiePopulationTest {

    private fun newCddaSim(seed: Long = 202612L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(
            mode = WorldMode.TIME_FREEZE_DEBUG,
            worldSeed = seed,
            saveNow = false,
        )
        return sim
    }

    @Test
    fun clearedArea_neverRespawnsAmbientZombiesOverTime() {
        val sim = newCddaSim()
        val zs = sim.zombieAndStealthSystem

        // Simulate clearing all zombies and pulping corpses in generated chunks
        zs.zombies.clear()
        zs.corpses.clear()
        assertTrue("Initial chunks should be marked populated", zs.populatedChunks.isNotEmpty())

        // Advance well past the former 12-second periodic spawn window
        repeat(60) {
            zs.update(1.0f)
        }
        assertEquals("Cleared areas must not spawn new zombies over time", 0, zs.zombies.size)
    }

    @Test
    fun populateChunkIfNeeded_isOneTimeOnlyPerChunk() {
        val sim = newCddaSim()
        val zs = sim.zombieAndStealthSystem
        zs.clearAll()

        val cx = sim.world.toChunkX(kotlin.math.floor(sim.playerX).toInt()) + 2
        val cz = sim.world.toChunkZ(kotlin.math.floor(sim.playerZ).toInt()) + 2

        val key = WorldGrid.packColumnKey(cx, cz)
        zs.populateChunkIfNeeded(cx, cz, minPlayerClearance = 0f)
        assertTrue(zs.populatedChunks.contains(key))
        val afterFirst = zs.zombies.size

        // Even after clearing all live zombies, the same chunk must never repopulate
        zs.zombies.clear()
        val secondSpawn = zs.populateChunkIfNeeded(cx, cz, minPlayerClearance = 0f)
        assertEquals(0, secondSpawn)
        assertEquals(0, zs.zombies.size)
        assertTrue(afterFirst >= 0)
    }

    @Test
    fun biomeSpawnRates_urbanExceedsRuralAndWild() {
        val sim = newCddaSim()
        val zs = sim.zombieAndStealthSystem

        val commercialTotal = (0 until 400).sumOf {
            zs.computeBiomeChunkSpawnCount(UrbanDistrict.COMMERCIAL, OvermapSpecialKind.NONE, Random(it))
        }
        val residentialTotal = (0 until 400).sumOf {
            zs.computeBiomeChunkSpawnCount(UrbanDistrict.RESIDENTIAL, OvermapSpecialKind.NONE, Random(it))
        }
        val farmTotal = (0 until 400).sumOf {
            zs.computeBiomeChunkSpawnCount(UrbanDistrict.FARM, OvermapSpecialKind.NONE, Random(it))
        }
        val fieldTotal = (0 until 400).sumOf {
            zs.computeBiomeChunkSpawnCount(UrbanDistrict.FIELD, OvermapSpecialKind.NONE, Random(it))
        }
        val woodsTotal = (0 until 400).sumOf {
            zs.computeBiomeChunkSpawnCount(UrbanDistrict.WOODS, OvermapSpecialKind.NONE, Random(it))
        }
        val swampTotal = (0 until 400).sumOf {
            zs.computeBiomeChunkSpawnCount(UrbanDistrict.SWAMP, OvermapSpecialKind.NONE, Random(it))
        }

        assertTrue("Commercial ($commercialTotal) should exceed Residential ($residentialTotal)", commercialTotal > residentialTotal)
        assertTrue("Residential ($residentialTotal) should exceed Farm ($farmTotal)", residentialTotal > farmTotal)
        assertTrue("Farm ($farmTotal) should exceed Woods ($woodsTotal)", farmTotal > woodsTotal)
        assertTrue("Swamp ($swampTotal) should exceed Field ($fieldTotal)", swampTotal > fieldTotal)
    }

    @Test
    fun populatedChunks_roundTripsThroughSaveBlobZpop() {
        val sim = newCddaSim()
        val zs = sim.zombieAndStealthSystem
        val expected = setOf(
            WorldGrid.packColumnKey(0, 0),
            WorldGrid.packColumnKey(-12, 7),
            WorldGrid.packColumnKey(35, -19),
        )
        zs.clearAll()
        zs.markChunksPopulated(expected)

        val encoded = zs.encodePopulatedChunks()
        val merged = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "",
            unlocked = emptySet(),
            zombiePopulatedChunksBlob = encoded,
        )
        val extracted = CddaLockSystem.extractMetaSection(merged, "ZPOP")

        zs.clearAll()
        zs.decodePopulatedChunks(extracted)
        assertEquals(expected, zs.populatedChunks)
    }

    @Test
    fun ensureChunksAroundPlayer_skipsOnColumnGeneratedForDiskLoadedChunks() {
        val world = WorldGrid()
        world.enableStreaming(
            newChunksY = WorldGrid.CDDA_CHUNKS_Y,
            newSeaLevel = WorldGrid.NO_SEA_LEVEL,
            newMinY = WorldGrid.CDDA_MIN_Y,
        )
        val generated = HashSet<Long>()
        val fired = mutableListOf<Pair<Int, Int>>()

        CddaDistrictGenerator.ensureChunksAroundPlayer(
            world = world,
            playerX = 8f,
            playerZ = 8f,
            worldSeed = 999L,
            generatedChunks = generated,
            radiusChunks = 1,
            loadColumn = { cx, cz ->
                if (cx == 0 && cz == 0) StreamedColumn(cx, cz, world.chunksY) else null
            },
            onColumnGenerated = { cx, cz -> fired.add(cx to cz) },
        )

        assertTrue("Disk-loaded chunk (0,0) must not trigger zombie generation", (0 to 0) !in fired)
        assertTrue("Newly generated neighbor (1,0) must trigger zombie generation", (1 to 0) in fired)
    }
}
