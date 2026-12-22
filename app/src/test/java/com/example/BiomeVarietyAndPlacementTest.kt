package com.example

import com.example.game.core.BiomeBlueprintRoller
import com.example.game.core.BiomeChunkGenerator
import com.example.game.core.BiomeFootprint
import com.example.game.core.BiomeKind
import com.example.game.core.BiomeRegion
import com.example.game.core.BiomeRegistry
import com.example.game.core.BiomeSubTheme
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.BlockStateSave
import com.example.game.core.ChestSlotSave
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.SaveSnapshot
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.data.WorldBackupCodec
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BiomeVarietyAndPlacementTest {

    @Test
    fun freeAimPlacementWorksWithoutBridgeAndRespectsPitchElevation() {
        val world = WorldGrid()
        world.generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING)
        val fp = BiomeFootprint(width = 9, depth = 9, heightAbove = 6, depthBelow = 4)

        // Player standing at starter island center (0.5, 1.0, 0.5) looking East (+X) — NO bridge!
        val flatPreview = BiomeRegistry.computeFreeAimPreview(
            kind = BiomeKind.PLAINS_MEADOW,
            footprint = fp,
            world = world,
            playerX = 0.5f,
            playerY = 1.0f,
            playerZ = 0.5f,
            lookX = 1f,
            lookY = 0f,
            lookZ = 0f,
            existingRegions = emptyList(),
        )
        assertTrue("Expected valid bridge-free placement into open eastern sky", flatPreview.isValid)
        assertEquals(9, flatPreview.footprintWidth)
        assertEquals(9, flatPreview.footprintDepth)

        // Looking upward shifts target elevation higher without needing any supporting bridge
        val upPreview = BiomeRegistry.computeFreeAimPreview(
            kind = BiomeKind.PLAINS_MEADOW,
            footprint = fp,
            world = world,
            playerX = 0.5f,
            playerY = 1.0f,
            playerZ = 0.5f,
            lookX = 0.7f,
            lookY = 0.71f,
            lookZ = 0f,
            existingRegions = emptyList(),
        )
        assertTrue("Expected valid upward-aimed placement", upPreview.isValid)
        assertTrue("Upward pitch should elevate edgeY (${upPreview.edgeY} > ${flatPreview.edgeY})", upPreview.edgeY > flatPreview.edgeY)

        // Mid-air player position still produces a valid empty-space preview
        val midAirPreview = BiomeRegistry.computeFreeAimPreview(
            kind = BiomeKind.DESERT_OASIS,
            footprint = BiomeFootprint(7, 9, 5, 4),
            world = world,
            playerX = 0.5f,
            playerY = 6.5f,
            playerZ = 0.5f,
            lookX = 0f,
            lookY = 0f,
            lookZ = -1f,
            existingRegions = emptyList(),
        )
        assertTrue("Mid-air free-aim placement should succeed when space is empty", midAirPreview.isValid)
        assertEquals(7, midAirPreview.footprintWidth)
        assertEquals(9, midAirPreview.footprintDepth)
    }

    @Test
    fun existingPlacedBiomesAreNeverAlteredAndRejectedWhenNoRoomFits() {
        val world = WorldGrid()
        val firstRoll = BiomeBlueprintRoller.fromSeed(BiomeKind.PLAINS_MEADOW, 4242L)
        val firstPreview = BiomeRegistry.computeEdgePreview(
            kind = BiomeKind.PLAINS_MEADOW,
            footprint = firstRoll.footprint,
            world = world,
            edgeX = 10,
            edgeY = 2,
            edgeZ = 0,
            facingDx = 1,
            facingDz = 0,
            existingRegions = emptyList(),
        )
        assertTrue(firstPreview.isValid)
        BiomeChunkGenerator.generate(
            roll = firstRoll,
            world = world,
            edgeX = firstPreview.edgeX,
            edgeY = firstPreview.edgeY,
            edgeZ = firstPreview.edgeZ,
            facingDx = firstPreview.facingDx,
            facingDz = firstPreview.facingDz,
        )
        val firstRegion = firstPreview.toRegion()

        // Snapshot EVERY voxel inside the first placed biome's AABB + 1-block safety halo
        val snapshot = HashMap<Triple<Int, Int, Int>, Byte>()
        for (y in (firstRegion.minY - 1)..(firstRegion.maxY + 1)) {
            for (z in (firstRegion.minZ - 1)..(firstRegion.maxZ + 1)) {
                for (x in (firstRegion.minX - 1)..(firstRegion.maxX + 1)) {
                    if (WorldGrid.inBounds(x, y, z)) {
                        snapshot[Triple(x, y, z)] = world.getBlock(x, y, z)
                    }
                }
            }
        }

        // Aiming directly at the first biome with short maxDistance must reject overlap
        val secondRoll = BiomeBlueprintRoller.fromSeed(BiomeKind.DESERT_OASIS, 9001L)
        val blockedPreview = BiomeRegistry.computeFreeAimPreview(
            kind = BiomeKind.DESERT_OASIS,
            footprint = secondRoll.footprint,
            world = world,
            playerX = 8.5f,
            playerY = 3.0f,
            playerZ = 0.5f,
            lookX = 1f,
            lookY = 0f,
            lookZ = 0f,
            existingRegions = listOf(firstRegion),
            maxDistance = 6,
        )
        assertFalse("Must refuse placement overlapping an existing placed biome", blockedPreview.isValid)

        // Aiming with enough scan room skips past the first biome into strictly empty space
        val clearPreview = BiomeRegistry.computeFreeAimPreview(
            kind = BiomeKind.DESERT_OASIS,
            footprint = secondRoll.footprint,
            world = world,
            playerX = 8.5f,
            playerY = 3.0f,
            playerZ = 0.5f,
            lookX = 1f,
            lookY = 0f,
            lookZ = 0f,
            existingRegions = listOf(firstRegion),
            maxDistance = 24,
        )
        assertTrue("Should find clear empty slot beyond the first biome", clearPreview.isValid)
        assertFalse(
            "Second biome must not overlap first biome's 1-block buffer",
            firstRegion.overlapsBuffered(
                clearPreview.minX, clearPreview.maxX,
                clearPreview.minY, clearPreview.maxY,
                clearPreview.minZ, clearPreview.maxZ,
                buffer = 1,
            ),
        )
        BiomeChunkGenerator.generate(
            roll = secondRoll,
            world = world,
            edgeX = clearPreview.edgeX,
            edgeY = clearPreview.edgeY,
            edgeZ = clearPreview.edgeZ,
            facingDx = clearPreview.facingDx,
            facingDz = clearPreview.facingDz,
        )

        // Verify ZERO voxels in or around the first biome changed
        for ((coord, expectedBlock) in snapshot) {
            assertEquals(
                "Existing placed biome voxel at $coord was altered!",
                expectedBlock,
                world.getBlock(coord.first, coord.second, coord.third),
            )
        }

        // Defensive generator guard: even direct call over an existing block NEVER overwrites it
        val sentinelX = firstPreview.edgeX
        val sentinelY = firstPreview.edgeY
        val sentinelZ = firstPreview.edgeZ
        val beforeSentinel = world.getBlock(sentinelX, sentinelY, sentinelZ)
        assertNotEquals(BlockId.AIR, beforeSentinel)
        BiomeChunkGenerator.generate(
            roll = secondRoll,
            world = world,
            edgeX = sentinelX,
            edgeY = sentinelY,
            edgeZ = sentinelZ,
            facingDx = 1,
            facingDz = 0,
        )
        assertEquals(
            "Generator must defensively skip pre-existing non-air blocks",
            beforeSentinel,
            world.getBlock(sentinelX, sentinelY, sentinelZ),
        )
    }

    @Test
    fun hundredEightyProceduralIslandsSatisfyPurityBoundsSupportWaterAndCactusInvariants() {
        val facings = listOf(0 to -1, 0 to 1, 1 to 0, -1 to 0)
        val cardinal = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)

        for (kind in BiomeKind.entries) {
            val allowed = BiomeRegistry.allowedBlocksFor(kind)
            val seenSubThemes = HashSet<BiomeSubTheme>()
            val seenFootprints = HashSet<Pair<Int, Int>>()
            val seenLayoutHashes = HashSet<Int>()

            for (i in 0 until 30) {
                val seed = (kind.ordinal.toLong() + 1L) * 10007L + i * 7919L
                val roll = BiomeBlueprintRoller.fromSeed(kind, seed)
                seenSubThemes.add(roll.subTheme)
                seenFootprints.add(roll.footprint.width to roll.footprint.depth)

                val (fdx, fdz) = facings[i % facings.size]
                val world = WorldGrid()
                val edgeX = 12 * fdx
                val edgeY = 2
                val edgeZ = 12 * fdz
                val preview = BiomeRegistry.computeEdgePreview(
                    kind = kind,
                    footprint = roll.footprint,
                    world = world,
                    edgeX = edgeX,
                    edgeY = edgeY,
                    edgeZ = edgeZ,
                    facingDx = fdx,
                    facingDz = fdz,
                    existingRegions = emptyList(),
                )
                assertTrue("Preview should be valid for ${kind.displayName} seed $seed", preview.isValid)

                val report = BiomeChunkGenerator.generate(
                    roll = roll,
                    world = world,
                    edgeX = edgeX,
                    edgeY = edgeY,
                    edgeZ = edgeZ,
                    facingDx = fdx,
                    facingDz = fdz,
                )
                assertTrue("Island should place substantial terrain (${kind.displayName} seed $seed)", report.placedCount >= 55)
                assertEquals(roll.subTheme, report.subTheme)
                assertEquals(roll.footprint, report.footprint)

                // Landing threshold block at (edgeX, edgeY, edgeZ) must be solid walkable ground
                val landingBlock = world.getBlock(edgeX, edgeY, edgeZ)
                assertTrue(
                    "Landing block at ($edgeX,$edgeY,$edgeZ) in ${kind.displayName} must be solid (got $landingBlock)",
                    landingBlock != BlockId.AIR && BlockRegistry.isSolid(landingBlock),
                )

                var layoutHash = 17
                var insideCount = 0
                for (y in preview.minY..preview.maxY) {
                    for (z in preview.minZ..preview.maxZ) {
                        for (x in preview.minX..preview.maxX) {
                            val b = world.getBlock(x, y, z)
                            if (b == BlockId.AIR) continue
                            insideCount++
                            layoutHash = 31 * layoutHash + ((x - preview.minX) * 7 + (y - preview.minY) * 13 + (z - preview.minZ) * 29 + b.toInt())

                            // 1. Biome purity
                            assertTrue(
                                "${kind.displayName} (${roll.subTheme}) placed disallowed block ${BlockRegistry.get(b).name}",
                                b in allowed,
                            )

                            // 2. Gravity block support
                            if (BlockRegistry.get(b).gravity) {
                                val below = world.getBlock(x, y - 1, z)
                                assertTrue(
                                    "Gravity block ${BlockRegistry.get(b).name} at ($x,$y,$z) in ${kind.displayName} lacked solid support",
                                    below != BlockId.AIR && BlockRegistry.isSolid(below),
                                )
                            }

                            // 3. Water containment (underneath + all 4 cardinal sides)
                            if (b == BlockId.WATER) {
                                val below = world.getBlock(x, y - 1, z)
                                assertTrue(
                                    "Water at ($x,$y,$z) in ${kind.displayName} must have non-air below",
                                    below != BlockId.AIR,
                                )
                                for ((dx, dz) in cardinal) {
                                    val nb = world.getBlock(x + dx, y, z + dz)
                                    val safeNeighbor = nb == BlockId.WATER || nb == BlockId.KELP ||
                                        nb == BlockId.SEAGRASS || (nb != BlockId.AIR && BlockRegistry.isSolid(nb))
                                    assertTrue(
                                        "Water at ($x,$y,$z) in ${kind.displayName} leaked into neighbor $nb at (${x + dx},$y,${z + dz})",
                                        safeNeighbor,
                                    )
                                }
                            }

                            // 4. Cactus support & clear cardinal air neighbors
                            if (b == BlockId.CACTUS) {
                                val below = world.getBlock(x, y - 1, z)
                                assertTrue(
                                    "Cactus at ($x,$y,$z) must rest on Sand/RedSand/Cactus (got $below)",
                                    below == BlockId.SAND || below == BlockId.RED_SAND || below == BlockId.CACTUS,
                                )
                                for ((dx, dz) in cardinal) {
                                    assertEquals(
                                        "Cactus at ($x,$y,$z) must have AIR at (${x + dx},$y,${z + dz})",
                                        BlockId.AIR,
                                        world.getBlock(x + dx, y, z + dz),
                                    )
                                }
                            }
                        }
                    }
                }
                assertEquals(
                    "All placed blocks must lie strictly inside rolled AABB (${kind.displayName})",
                    report.placedCount,
                    insideCount,
                )
                seenLayoutHashes.add(layoutHash)

                // 5. Biome-pure animal spawns
                for ((animalKind, _) in report.animalSpawns) {
                    assertTrue(
                        "${kind.displayName} spawned non-native animal $animalKind",
                        animalKind in kind.animalSynergies,
                    )
                }
            }

            // Variety checks across 30 seeds per biome
            assertEquals(
                "All 3 sub-themes for ${kind.displayName} should appear across 30 seeds",
                3,
                seenSubThemes.size,
            )
            assertTrue(
                "Multiple distinct footprints should roll for ${kind.displayName} (got $seenFootprints)",
                seenFootprints.size >= 3,
            )
            assertTrue(
                "Islands of ${kind.displayName} should have high layout diversity (unique=${seenLayoutHashes.size})",
                seenLayoutHashes.size >= 25,
            )
        }
    }

    @Test
    fun rareLandmarksAreTrulyRareAndChestLootPersistsThroughBackupCodec() {
        val rng = Random(20261221L)
        var landmarkHits = 0
        val trials = 300
        for (i in 0 until trials) {
            val kind = BiomeKind.entries[i % BiomeKind.entries.size]
            val roll = BiomeBlueprintRoller.roll(kind, rng)
            if (roll.footprint.width == 7 && roll.footprint.depth == 7) {
                assertFalse("7x7 islands must skip rare landmarks", roll.hasRareLandmark)
            }
            if (roll.hasRareLandmark) landmarkHits++
        }
        // Target is ~10% (slightly lower after 7x7 skip); accept realistic band 3%..18%
        assertTrue(
            "Rare landmark rate should stay rare (~5%..18%, got $landmarkHits/$trials)",
            landmarkHits in 9..54,
        )

        // Force landmark rolls across seeds for every biome and verify chest loot & backup codec round-trip
        var foundChest = false
        for (kind in BiomeKind.entries) {
            for (attempt in 0 until 20) {
                val roll = BiomeBlueprintRoller.fromSeed(
                    kind = kind,
                    seed = 777L + kind.ordinal * 97L + attempt * 13L,
                    footprintOverride = BiomeFootprint(11, 11, 7, 5),
                    rareLandmarkOverride = true,
                )
                val world = WorldGrid()
                val report = BiomeChunkGenerator.generate(roll, world, 10, 2, 0, 1, 0)
                if (report.chestSpawns.isNotEmpty()) {
                    foundChest = true
                    val chest = report.chestSpawns.first()
                    assertEquals(BlockId.CHEST, world.getBlock(chest.x, chest.y, chest.z))
                    assertTrue("Landmark chest must contain biome loot", chest.slots.size in 3..5)
                    assertTrue(chest.facing in 0..3)

                    // Verify chest + variable BiomeRegion survive WorldBackupCodec encode/decode
                    val packed = GrowthNode.packCoord(chest.x, chest.y, chest.z)
                    val meta = WorldMetaData(
                        slotId = "test_biome_var",
                        worldName = "Biome Variety Test",
                        placedBiomes = listOf(
                            BiomeRegion(kind, 10, 20, -3, 9, -5, 5, 1, 0),
                        ),
                    )
                    val chestSaves = chest.slots.mapIndexed { idx, slot ->
                        ChestSlotSave(packed, idx, slot.itemId, slot.count, slot.durability, slot.enchant)
                    }
                    val stateSaves = listOf(BlockStateSave(packed, BlockOrientation.withFacing(0, chest.facing)))
                    val snapshot = SaveSnapshot(
                        meta = meta,
                        chunks = Array(WorldGrid.TOTAL_CHUNKS) { c -> world.chunks[c].copyOf() },
                        slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
                        bossProgress = emptyList(),
                        chestSlots = chestSaves,
                        blockStates = stateSaves,
                    )
                    val encoded = WorldBackupCodec.encode(snapshot)
                    val decoded = WorldBackupCodec.decode(encoded).snapshot
                    assertEquals(1, decoded.meta.placedBiomes.size)
                    assertEquals(10, decoded.meta.placedBiomes.first().minX)
                    assertEquals(20, decoded.meta.placedBiomes.first().maxX)
                    assertEquals(chestSaves.size, decoded.chestSlots.size)
                    assertEquals(
                        chest.facing,
                        BlockOrientation.facingFromState(decoded.blockStates.first().state),
                    )
                    break
                }
            }
        }
        assertTrue("Forced rare landmarks should spawn loot chests", foundChest)
    }
}
