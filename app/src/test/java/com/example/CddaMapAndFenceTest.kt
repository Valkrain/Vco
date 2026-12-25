package com.example

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldGrid
import com.example.game.render.VoxelMesher
import com.example.game.render.VoxelShapeMeshers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaMapAndFenceTest {

    @Test
    fun chainlinkFencesConnectToAdjacentFencesAndEmitMeshPanels() {
        assertTrue(VoxelShapeMeshers.fenceConnectsTo(BlockId.CHAINLINK_FENCE))
        assertTrue(VoxelShapeMeshers.fenceConnectsTo(BlockId.FENCE))
        assertTrue(VoxelShapeMeshers.fenceConnectsTo(BlockId.CINDER_BLOCK))
        assertFalse(VoxelShapeMeshers.fenceConnectsTo(BlockId.AIR))

        val world = WorldGrid().apply { enableStreaming() }
        world.ensureColumnAllocated(0, 0)
        world.setBlock(4, 1, 4, BlockId.CHAINLINK_FENCE)
        world.setBlock(5, 1, 4, BlockId.CHAINLINK_FENCE)
        world.setBlock(4, 1, 5, BlockId.FENCE)
        world.setBlock(3, 1, 4, BlockId.CINDER_BLOCK)

        val expectedMask = VoxelShapeMeshers.CONN_POS_X or
            VoxelShapeMeshers.CONN_NEG_X or
            VoxelShapeMeshers.CONN_POS_Z
        assertEquals(expectedMask, VoxelShapeMeshers.fenceConnectionMask(world, 4, 1, 4))
        assertEquals(VoxelShapeMeshers.CONN_NEG_X, VoxelShapeMeshers.fenceConnectionMask(world, 5, 1, 4))

        var isolatedQuads = 0
        var connectedQuads = 0
        val def = BlockRegistry.get(BlockId.CHAINLINK_FENCE)
        world.setBlock(10, 1, 10, BlockId.CHAINLINK_FENCE)
        VoxelShapeMeshers.emitShape(world, 10, 1, 10, def, object : VoxelMesher.QuadSink {
            override fun putQuad(
                x0: Float, y0: Float, z0: Float,
                x1: Float, y1: Float, z1: Float,
                x2: Float, y2: Float, z2: Float,
                x3: Float, y3: Float, z3: Float,
                nx: Float, ny: Float, nz: Float,
                u0: Float, vBottom: Float, u1: Float, vTop: Float,
                emissive: Float, light: Float,
            ) {
                isolatedQuads++
            }
        })
        VoxelShapeMeshers.emitShape(world, 4, 1, 4, def, object : VoxelMesher.QuadSink {
            override fun putQuad(
                x0: Float, y0: Float, z0: Float,
                x1: Float, y1: Float, z1: Float,
                x2: Float, y2: Float, z2: Float,
                x3: Float, y3: Float, z3: Float,
                nx: Float, ny: Float, nz: Float,
                u0: Float, vBottom: Float, u1: Float, vTop: Float,
                emissive: Float, light: Float,
            ) {
                connectedQuads++
            }
        })
        assertEquals("Isolated chainlink post should emit 6 box quads", 6, isolatedQuads)
        assertTrue(
            "Connected chainlink fence ($connectedQuads quads) should emit rails + double-sided wire panels",
            connectedQuads > isolatedQuads + 30,
        )
    }

    @Test
    fun dirtThenStoneStrataExistBeneathEntireGeneratedWorld() {
        val seed = 777123L
        val world = WorldGrid().apply { enableStreaming() }
        val checkedUrban = BooleanArray(1)
        val checkedWild = BooleanArray(1)
        val checkedWater = BooleanArray(1)

        for (wz in -900..900 step 45) {
            for (wx in -900..900 step 45) {
                val dist = CddaDistrictGenerator.districtAt(seed, wx, wz)
                val basin = CddaDistrictGenerator.waterBasinDepthAt(seed, wx, wz)
                val wantCheck = (dist.isUrban && !checkedUrban[0]) ||
                    (dist.isWild && basin == 0 && !checkedWild[0]) ||
                    (basin < 0 && !checkedWater[0])
                if (!wantCheck) continue

                val cx = world.toChunkX(wx)
                val cz = world.toChunkZ(wz)
                CddaDistrictGenerator.generateChunkColumn(world, cx, cz, seed)
                val floorY = if (basin < 0) basin else CddaDistrictGenerator.surfaceYAt(seed, wx, wz)
                for (d in 1..CddaDistrictGenerator.DIRT_LAYER_THICKNESS) {
                    val wy = floorY - d
                    if (wy >= world.minY) {
                        assertEquals("Expected DIRT at ($wx,$wy,$wz) dist=$dist", BlockId.DIRT, world.getBlock(wx, wy, wz))
                    }
                }
                for (wy in world.minY until (floorY - CddaDistrictGenerator.DIRT_LAYER_THICKNESS)) {
                    assertEquals("Expected STONE at ($wx,$wy,$wz) dist=$dist", BlockId.STONE, world.getBlock(wx, wy, wz))
                }
                if (dist.isUrban && basin == 0) checkedUrban[0] = true
                if (dist.isWild && basin == 0) checkedWild[0] = true
                if (basin < 0) checkedWater[0] = true
                if (checkedUrban[0] && checkedWild[0] && checkedWater[0]) break
            }
            if (checkedUrban[0] && checkedWild[0] && checkedWater[0]) break
        }
        assertTrue("Should verify urban subsurface strata", checkedUrban[0])
        assertTrue("Should verify wilderness subsurface strata", checkedWild[0])
        assertTrue("Should verify water bed subsurface strata", checkedWater[0])
    }

    @Test
    fun urbanRoadsIncludeLongMergedBlocksAndWildernessHasNoCheckeredDirtRoads() {
        val seed = 314159L
        var droppedUrbanOddEdges = 0
        var activeUrbanEdges = 0
        var wildInternalRoadEdges = 0
        var wildPairsChecked = 0

        for (cellZ in -30..30) {
            for (cellX in -30..30) {
                val left = CddaDistrictGenerator.districtAt(seed, (cellX - 1) * 28 + 14, cellZ * 28 + 14)
                val right = CddaDistrictGenerator.districtAt(seed, cellX * 28 + 14, cellZ * 28 + 14)
                val hasV = CddaDistrictGenerator.hasVerticalRoadEdge(seed, cellX, cellZ)

                if (left.isWild && right.isWild) {
                    wildPairsChecked++
                    if (hasV) wildInternalRoadEdges++
                }
                if (left.isUrban && right.isUrban && Math.floorMod(cellX, 2) == 1) {
                    if (hasV) activeUrbanEdges++ else droppedUrbanOddEdges++
                }
            }
        }
        assertTrue("Expected wild cell pairs checked", wildPairsChecked > 20)
        assertEquals("Wilderness must not have checkered dirt road edges", 0, wildInternalRoadEdges)
        assertTrue(
            "Urban layout should merge some blocks by omitting odd cross-streets (dropped=$droppedUrbanOddEdges, active=$activeUrbanEdges)",
            droppedUrbanOddEdges > 0 && activeUrbanEdges > 0,
        )
    }

    @Test
    fun proceduralSpawnIsDeterministicPerSeedAndVariesAcrossSeeds() {
        val s1a = CddaDistrictGenerator.pickSpawnPoint(11111L)
        val s1b = CddaDistrictGenerator.pickSpawnPoint(11111L)
        val s2 = CddaDistrictGenerator.pickSpawnPoint(22222L)
        val s3 = CddaDistrictGenerator.pickSpawnPoint(33333L)

        assertEquals(s1a, s1b)
        val distinct = setOf(s1a.x to s1a.z, s2.x to s2.z, s3.x to s3.z)
        assertEquals("Each seed should pick a distinct random starting coordinate", 3, distinct.size)
        for (sp in listOf(s1a, s2, s3)) {
            val wx = kotlin.math.floor(sp.x).toInt()
            val wz = kotlin.math.floor(sp.z).toInt()
            val seed = when (sp) {
                s1a -> 11111L
                s2 -> 22222L
                else -> 33333L
            }
            assertEquals("Spawn must never land inside water", 0, CddaDistrictGenerator.waterBasinDepthAt(seed, wx, wz))
        }
    }
}
