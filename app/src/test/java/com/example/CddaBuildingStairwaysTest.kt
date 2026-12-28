package com.example

import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.CddaBuildingVariants
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldGrid
import com.example.game.sim.BlockMechanics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaBuildingStairwaysTest {

    private data class TripleKey(val x: Int, val y: Int, val z: Int)

    private class CapturedLot(
        val voxels: HashMap<TripleKey, Byte> = HashMap(),
        val states: HashMap<TripleKey, Int> = HashMap(),
    ) {
        fun get(x: Int, y: Int, z: Int): Byte = voxels[TripleKey(x, y, z)] ?: BlockId.AIR
        fun state(x: Int, y: Int, z: Int): Int = states[TripleKey(x, y, z)] ?: 0
    }

    private fun captureLot(
        seed: Long,
        district: UrbanDistrict,
        cellX: Int,
        cellZ: Int,
    ): CapturedLot {
        val lot = CapturedLot()
        CddaBuildingVariants.stampLot(
            worldSeed = seed,
            district = district,
            cellX = cellX,
            cellZ = cellZ,
            lotMinX = 0,
            lotMaxX = 15,
            lotMinZ = 0,
            lotMaxZ = 15,
            clipPut = { x, y, z, id -> lot.voxels[TripleKey(x, y, z)] = id },
            clipState = { x, y, z, st -> lot.states[TripleKey(x, y, z)] = st },
        )
        return lot
    }

    private fun findCellsByRotation(
        seed: Long,
        district: UrbanDistrict,
        variant: Int,
    ): Map<Int, Pair<Int, Int>> {
        val found = LinkedHashMap<Int, Pair<Int, Int>>()
        for (cz in -40..40) {
            for (cx in -40..40) {
                if (CddaBuildingVariants.archetypeFor(seed, district, cx, cz) == variant) {
                    val rot = CddaBuildingVariants.rotationFor(seed, cx, cz)
                    found.putIfAbsent(rot, cx to cz)
                    if (found.size == 4) return found
                }
            }
        }
        return found
    }

    private fun assertNavigableFlight(
        label: String,
        lot: CapturedLot,
        bottomFloorY: Int,
        topFloorY: Int,
        expectedStairBlock: Byte,
        roofMinY: Int?,
    ) {
        val rise = topFloorY - bottomFloorY
        val baseSteps = lot.voxels.entries.filter { (k, id) ->
            id == expectedStairBlock && k.y == bottomFloorY + 1
        }.map { it.key }
        assertTrue("$label should have bottom stair step at y=${bottomFloorY + 1}", baseSteps.isNotEmpty())

        val validFlight = baseSteps.any { start ->
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) ->
                val stepsOk = (1..rise).all { step ->
                    val sx = start.x + dx * (step - 1)
                    val sy = bottomFloorY + step
                    val sz = start.z + dz * (step - 1)
                    if (lot.get(sx, sy, sz) != expectedStairBlock) return@all false

                    val st = lot.state(sx, sy, sz)
                    // Physics check: entry half must be 0.5 high, climb half must be 1.0 high
                    val entryMinX = sx + if (dx > 0) 0.1f else if (dx < 0) 0.6f else 0.25f
                    val entryMaxX = sx + if (dx > 0) 0.4f else if (dx < 0) 0.9f else 0.75f
                    val entryMinZ = sz + if (dz > 0) 0.1f else if (dz < 0) 0.6f else 0.25f
                    val entryMaxZ = sz + if (dz > 0) 0.4f else if (dz < 0) 0.9f else 0.75f

                    val climbMinX = sx + if (dx > 0) 0.6f else if (dx < 0) 0.1f else 0.25f
                    val climbMaxX = sx + if (dx > 0) 0.9f else if (dx < 0) 0.4f else 0.75f
                    val climbMinZ = sz + if (dz > 0) 0.6f else if (dz < 0) 0.1f else 0.25f
                    val climbMaxZ = sz + if (dz > 0) 0.9f else if (dz < 0) 0.4f else 0.75f

                    val entryTop = BlockMechanics.blockSupportTopAt(
                        expectedStairBlock, sx, sy, sz, entryMinX, entryMinZ, entryMaxX, entryMaxZ, st,
                    )
                    val climbTop = BlockMechanics.blockSupportTopAt(
                        expectedStairBlock, sx, sy, sz, climbMinX, climbMinZ, climbMaxX, climbMaxZ, st,
                    )
                    if (entryTop != sy + 0.5f || climbTop != sy + 1.0f) return@all false

                    // Headroom directly above every step must be clear for a ~1.8-tall player
                    if (lot.get(sx, sy + 1, sz) != BlockId.AIR || lot.get(sx, sy + 2, sz) != BlockId.AIR) {
                        return@all false
                    }
                    true
                }
                if (!stepsOk) return@any false

                // Bottom entry landing: solid floor + clear player headroom
                val ex = start.x - dx
                val ez = start.z - dz
                if (lot.get(ex, bottomFloorY, ez) == BlockId.AIR) return@any false
                if (lot.get(ex, bottomFloorY + 1, ez) != BlockId.AIR ||
                    lot.get(ex, bottomFloorY + 2, ez) != BlockId.AIR
                ) return@any false

                // Top exit landing: solid upper slab + clear player headroom
                val tx = start.x + dx * rise
                val tz = start.z + dz * rise
                if (lot.get(tx, topFloorY, tz) == BlockId.AIR) return@any false
                if (lot.get(tx, topFloorY + 1, tz) != BlockId.AIR ||
                    lot.get(tx, topFloorY + 2, tz) != BlockId.AIR
                ) return@any false

                // Ensure stairwell didn't punch a hole through the roof (supports flat & pitched gable roofs)
                if (roofMinY != null) {
                    val roofIntact = (0 until rise).all { i ->
                        val rx = start.x + dx * i
                        val rz = start.z + dz * i
                        (roofMinY..(roofMinY + 6)).any { ry -> lot.get(rx, ry, rz) != BlockId.AIR }
                    }
                    if (!roofIntact) return@any false
                }
                true
            }
        }
        assertTrue("$label must have a continuous oriented staircase ($bottomFloorY -> $topFloorY) with clear landings and headroom", validFlight)
    }

    @Test
    fun allSixteenStairDirectionAndRotationCombinationsAlignWithPhysics() {
        for (rot in 0..3) {
            for ((dirU, dirV) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val lot = CapturedLot()
                val canvas = CddaBuildingVariants.LotCanvas(
                    lotMinX = 0,
                    lotMaxX = 15,
                    lotMinZ = 0,
                    lotMaxZ = 15,
                    rotation = rot,
                    clipPut = { x, y, z, id -> lot.voxels[TripleKey(x, y, z)] = id },
                    clipState = { x, y, z, st -> lot.states[TripleKey(x, y, z)] = st },
                )
                canvas.fillRect(0, 15, 0, 0, 15, BlockId.INDUSTRIAL_FLOOR)
                canvas.floorSlab(1, 14, 1, 14, y = 4, mat = BlockId.PLYWOOD_BARRICADE)
                canvas.staircase(
                    startU = 7,
                    startV = 7,
                    dirU = dirU,
                    dirV = dirV,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.WOOD_STAIRS,
                    headroomTopY = 7,
                )
                assertNavigableFlight(
                    label = "staircase rot=$rot dir=($dirU,$dirV)",
                    lot = lot,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    expectedStairBlock = BlockId.WOOD_STAIRS,
                    roofMinY = null,
                )
            }
        }
    }

    @Test
    fun allMultiStoryBuildingArchetypesHaveOrientedNavigableStairs() {
        val seed = 133742L
        data class Spec(
            val label: String,
            val district: UrbanDistrict,
            val variant: Int,
            val stairBlock: Byte,
            val flights: List<Triple<Int, Int, Int?>>,
        )

        val specs = listOf(
            Spec("Residential Family House", UrbanDistrict.RESIDENTIAL, 0, BlockId.WOOD_STAIRS, listOf(Triple(0, 4, 8))),
            Spec("Residential Twin East House", UrbanDistrict.RESIDENTIAL, 1, BlockId.WOOD_STAIRS, listOf(Triple(0, 4, 7))),
            Spec("Residential Corner Townhouse", UrbanDistrict.RESIDENTIAL, 2, BlockId.WOOD_STAIRS, listOf(Triple(0, 4, 7))),
            Spec("Residential Fortified Compound", UrbanDistrict.RESIDENTIAL, 3, BlockId.WOOD_STAIRS, listOf(Triple(0, 4, 7))),
            Spec("Commercial Corner Store+Apts", UrbanDistrict.COMMERCIAL, 1, BlockId.COBBLE_STAIRS, listOf(Triple(0, 4, 9))),
            Spec("Commercial Mid-Rise Office", UrbanDistrict.COMMERCIAL, 2, BlockId.COBBLE_STAIRS, listOf(Triple(0, 4, null), Triple(4, 7, 11))),
            Spec("Industrial Mega Factory Catwalk", UrbanDistrict.INDUSTRIAL, 0, BlockId.COBBLE_STAIRS, listOf(Triple(0, 5, 10))),
            Spec("Industrial Manufacturing Plant", UrbanDistrict.INDUSTRIAL, 2, BlockId.COBBLE_STAIRS, listOf(Triple(0, 4, 9))),
        )

        for (spec in specs) {
            val cellsByRot = findCellsByRotation(seed, spec.district, spec.variant)
            assertTrue("Expected at least one cell for ${spec.label}", cellsByRot.isNotEmpty())
            for ((rot, cell) in cellsByRot) {
                val (cx, cz) = cell
                val lot = captureLot(seed, spec.district, cx, cz)
                for ((bottomY, topY, roofY) in spec.flights) {
                    assertNavigableFlight(
                        label = "${spec.label} rot=$rot",
                        lot = lot,
                        bottomFloorY = bottomY,
                        topFloorY = topY,
                        expectedStairBlock = spec.stairBlock,
                        roofMinY = roofY,
                    )
                }
            }
        }
    }

    @Test
    fun midRiseOfficeUpperAndLowerStairLandingsConnectOnFloorTwo() {
        val seed = 133742L
        val cellsByRot = findCellsByRotation(seed, UrbanDistrict.COMMERCIAL, 2)
        assertTrue("Expected at least one Mid-Rise Office cell", cellsByRot.isNotEmpty())
        for ((rot, cell) in cellsByRot) {
            val lot = captureLot(seed, UrbanDistrict.COMMERCIAL, cell.first, cell.second)
            val canvas = CddaBuildingVariants.LotCanvas(0, 15, 0, 15, rot, { _, _, _, _ -> })
            val f1ExitX = canvas.worldX(10, 3)
            val f1ExitZ = canvas.worldZ(10, 3)
            val midX = canvas.worldX(10, 4)
            val midZ = canvas.worldZ(10, 4)
            val f2EntryX = canvas.worldX(10, 5)
            val f2EntryZ = canvas.worldZ(10, 5)
            for ((x, z) in listOf(f1ExitX to f1ExitZ, midX to midZ, f2EntryX to f2EntryZ)) {
                assertEquals("rot=$rot floor 2 connector slab", BlockId.CINDER_BLOCK, lot.get(x, 4, z))
                assertEquals("rot=$rot floor 2 connector headroom y=5", BlockId.AIR, lot.get(x, 5, z))
                assertEquals("rot=$rot floor 2 connector headroom y=6", BlockId.AIR, lot.get(x, 6, z))
            }
        }
    }

    @Test
    fun streamedColumnPropagatesAndClearsGeneratedStairStates() {
        val seed = 133742L
        var chosen: Pair<Int, Int>? = null
        outer@ for (cz in -20..20) {
            for (cx in -20..20) {
                val lotMinX = cx * CddaDistrictGenerator.GRID_PERIOD + CddaDistrictGenerator.ROAD_HALF + 3
                val lotMaxX = (cx + 1) * CddaDistrictGenerator.GRID_PERIOD - CddaDistrictGenerator.ROAD_HALF - 4
                val lotMinZ = cz * CddaDistrictGenerator.GRID_PERIOD + CddaDistrictGenerator.ROAD_HALF + 3
                val lotMaxZ = (cz + 1) * CddaDistrictGenerator.GRID_PERIOD - CddaDistrictGenerator.ROAD_HALF - 4
                val midX = (lotMinX + lotMaxX) / 2
                val midZ = (lotMinZ + lotMaxZ) / 2
                val district = CddaDistrictGenerator.districtAt(seed, midX, midZ)
                if (district != UrbanDistrict.RESIDENTIAL) continue
                val om = com.example.game.core.OvermapBlueprint.tileAt(seed, cx, cz)
                if (om.special != com.example.game.core.OvermapSpecialKind.NONE) continue
                if (CddaBuildingVariants.rotationFor(seed, cx, cz) == 0) continue
                val samplePts = listOf(midX to midZ, lotMinX to lotMinZ, lotMaxX to lotMinZ, lotMinX to lotMaxZ, lotMaxX to lotMaxZ)
                val blocked = samplePts.any { (sx, sz) ->
                    CddaDistrictGenerator.riverDistanceAt(seed, sx, sz) < 0.017f ||
                        CddaDistrictGenerator.waterBasinDepthAt(seed, sx, sz) < 0
                }
                if (blocked) continue
                chosen = cx to cz
                break@outer
            }
        }
        assertNotNull("Expected to find an unblocked rotated residential lot", chosen)
        val (cellX, cellZ) = chosen!!
        val lotMinX = cellX * CddaDistrictGenerator.GRID_PERIOD + CddaDistrictGenerator.ROAD_HALF + 3
        val lotMaxX = (cellX + 1) * CddaDistrictGenerator.GRID_PERIOD - CddaDistrictGenerator.ROAD_HALF - 4
        val lotMinZ = cellZ * CddaDistrictGenerator.GRID_PERIOD + CddaDistrictGenerator.ROAD_HALF + 3
        val lotMaxZ = (cellZ + 1) * CddaDistrictGenerator.GRID_PERIOD - CddaDistrictGenerator.ROAD_HALF - 4

        val world = WorldGrid()
        world.enableStreaming(newChunksY = WorldGrid.CDDA_CHUNKS_Y, newMinY = WorldGrid.CDDA_MIN_Y)
        val forwarded = HashMap<TripleKey, Int>()
        world.onBlockStateGenerated = { wx, wy, wz, st -> forwarded[TripleKey(wx, wy, wz)] = st }

        val minCx = world.toChunkX(lotMinX)
        val maxCx = world.toChunkX(lotMaxX)
        val minCz = world.toChunkZ(lotMinZ)
        val maxCz = world.toChunkZ(lotMaxZ)
        for (cz in minCz..maxCz) {
            for (cx in minCx..maxCx) {
                val col = CddaDistrictGenerator.generateColumnData(cx, cz, world.chunksY, world.minY, world.maxY, seed)
                assertTrue(world.attachColumn(col))
            }
        }

        var nonDefaultStair: TripleKey? = null
        var nonDefaultState = 0
        for (z in lotMinZ..lotMaxZ) {
            for (x in lotMinX..lotMaxX) {
                for (y in 1..4) {
                    if (world.getBlock(x, y, z) == BlockId.WOOD_STAIRS) {
                        val st = world.getBlockState(x, y, z)
                        if (BlockOrientation.facingFromState(st) != BlockOrientation.FACING_SOUTH) {
                            nonDefaultStair = TripleKey(x, y, z)
                            nonDefaultState = st
                        }
                    }
                }
            }
        }

        assertNotNull("Expected rotated residential house at ($cellX,$cellZ) to emit non-south WOOD_STAIRS state", nonDefaultStair)
        val pos = nonDefaultStair!!
        assertEquals(nonDefaultState, forwarded[pos])

        world.setBlock(pos.x, pos.y, pos.z, BlockId.AIR)
        assertEquals(0, world.getBlockState(pos.x, pos.y, pos.z))
    }
}
