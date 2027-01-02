package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * Deterministic starting location picked inside a procedurally generated CDDA world.
 */
data class CddaSpawnPoint(
    val x: Float,
    val y: Float,
    val z: Float,
    val district: UrbanDistrict,
    val onRoad: Boolean,
)

/**
 * Infinite hybrid urban/rural/wild world generator featuring:
 * 1) Organic non-checkered street networks with merged 2x1 / 1x2 long blocks, straight corridors,
 *    and T-junctions in urban zones (and sparse lanes in rural zones — NO checkered dirt roads in wilderness).
 * 2) Pure domain-warped macro noise for districts, rivers, ponds, and subtle hills with no fixed (0,0) center.
 * 3) Continuous subsurface dirt -> stone strata beneath the entire world (ready for future subsurface rooms).
 * 4) Deterministic random procedural starting points per world seed.
 */
object CddaDistrictGenerator {
    const val GRID_PERIOD = 28
    const val ROAD_HALF = 3 // 6-block wide avenue: offsets -3..2 relative to road centerline
    const val DIRT_LAYER_THICKNESS = 3

    fun packChunkKey(cx: Int, cz: Int): Long = WorldGrid.packColumnKey(cx, cz)

    /** Returns the urban, rural, or wild biome/district at any world (wx, wz) coordinate. */
    fun districtAt(worldSeed: Long, wx: Int, wz: Int): UrbanDistrict {
        // Low-frequency domain-warped macro noise (~180-260 block organic districts/biomes)
        val warpX = (valueNoise2D(worldSeed xor 0x19B3L, wx * 0.0045f, wz * 0.0045f) - 0.5f) * 65f
        val warpZ = (valueNoise2D(worldSeed xor 0x7E41L, wx * 0.0045f + 31.7f, wz * 0.0045f - 19.4f) - 0.5f) * 65f
        val sx = wx + warpX
        val sz = wz + warpZ
        val zone = valueNoise2D(worldSeed xor 0x2F89L, sx * 0.0038f - 7.4f, sz * 0.0038f + 13.2f)
        val n1 = valueNoise2D(worldSeed xor 0x51F7L, sx * 0.0052f, sz * 0.0052f)
        val n2 = valueNoise2D(worldSeed xor 0xA93CL, sx * 0.0058f + 17.3f, sz * 0.0058f - 9.1f)
        val decay = valueNoise2D(worldSeed xor 0xC44DL, sx * 0.0042f - 11.2f, sz * 0.0042f + 23.8f)

        // Weighted macro mix leaning toward ample cities (~57%) with rural (~23%) and wild (~20%) biomes woven around them
        return when {
            zone < 0.57f -> when {
                decay > 0.72f -> UrbanDistrict.DERELICT
                n1 < 0.38f && n2 < 0.58f -> UrbanDistrict.RESIDENTIAL
                n1 < 0.38f -> UrbanDistrict.SOCIAL
                n1 > 0.62f && n2 < 0.62f -> UrbanDistrict.INDUSTRIAL
                n1 > 0.62f -> UrbanDistrict.DERELICT
                n2 > 0.66f -> UrbanDistrict.SOCIAL
                else -> UrbanDistrict.COMMERCIAL
            }
            zone < 0.80f -> when {
                n1 < 0.36f -> UrbanDistrict.FARM
                n1 < 0.68f -> UrbanDistrict.FIELD
                else -> UrbanDistrict.RANCH
            }
            else -> when {
                n2 > 0.64f -> UrbanDistrict.SWAMP
                n1 < 0.52f -> UrbanDistrict.WOODS
                else -> UrbanDistrict.FOREST
            }
        }
    }

    /** Normalized distance to the nearest winding river centerline (smaller = closer to river). */
    fun riverDistanceAt(worldSeed: Long, wx: Int, wz: Int): Float {
        val warpA = (valueNoise2D(worldSeed xor 0x4B2FL, wx * 0.004f, wz * 0.004f) - 0.5f) * 2.2f
        val warpB = (valueNoise2D(worldSeed xor 0x91D3L, wx * 0.004f + 23.1f, wz * 0.004f - 14.7f) - 0.5f) * 2.2f
        val offA = (hash01(worldSeed, 3, 7, 19) - 0.5f) * 1.4f
        val offB = (hash01(worldSeed, 11, 5, 29) - 0.5f) * 1.4f
        val d1 = abs(((wx * 0.0036f + kotlin.math.sin(wz * 0.0095f) * 0.14f + warpA * 0.08f + offA) % 1.0f + 1.5f) % 1.0f - 0.5f)
        val d2 = abs(((wz * 0.0034f + kotlin.math.sin(wx * 0.0088f) * 0.13f + warpB * 0.08f + offB) % 1.0f + 1.5f) % 1.0f - 0.5f)
        return minOf(d1, d2)
    }

    /** True if (wx, wz) lies inside a winding river channel. */
    fun isRiverAt(worldSeed: Long, wx: Int, wz: Int): Boolean =
        riverDistanceAt(worldSeed, wx, wz) < 0.015f

    /**
     * Picks a deterministic-per-seed random starting point inside the procedural world.
     * Guarantees dry ground, safe river clearance, and either an open road or a flat natural clearing.
     */
    fun pickSpawnPoint(worldSeed: Long): CddaSpawnPoint {
        val randX = ((hash01(worldSeed, 17, 43, 901) - 0.5f) * 1024f).roundToInt()
        val randZ = ((hash01(worldSeed, 61, 29, 907) - 0.5f) * 1024f).roundToInt()

        // Search outward along a deterministic spiral for a safe dry road or open natural tile
        for (ring in 0..24) {
            val step = 6
            val span = ring * step
            val candidates = if (ring == 0) {
                listOf(randX to randZ)
            } else {
                listOf(
                    (randX - span) to (randZ - span),
                    randX to (randZ - span),
                    (randX + span) to (randZ - span),
                    (randX + span) to randZ,
                    (randX + span) to (randZ + span),
                    randX to (randZ + span),
                    (randX - span) to (randZ + span),
                    (randX - span) to randZ,
                )
            }
            for ((cx, cz) in candidates) {
                if (isSafeSpawnCandidate(worldSeed, cx, cz)) {
                    val dist = districtAt(worldSeed, cx, cz)
                    val sy = surfaceYAt(worldSeed, cx, cz)
                    return CddaSpawnPoint(
                        x = cx + 0.5f,
                        y = (sy + 1).toFloat(),
                        z = cz + 0.5f,
                        district = dist,
                        onRoad = isRoadAt(worldSeed, cx, cz),
                    )
                }
            }
        }

        // Guaranteed fallback: snap to the nearest road line outside water
        val lineX = cellCoord(randX) * GRID_PERIOD
        val lineZ = cellCoord(randZ) * GRID_PERIOD
        val fallbackX = lineX
        val fallbackZ = lineZ
        val sy = surfaceYAt(worldSeed, fallbackX, fallbackZ).coerceAtLeast(0)
        return CddaSpawnPoint(
            x = fallbackX + 0.5f,
            y = (sy + 1).toFloat(),
            z = fallbackZ + 0.5f,
            district = districtAt(worldSeed, fallbackX, fallbackZ),
            onRoad = true,
        )
    }

    private fun isSafeSpawnCandidate(worldSeed: Long, wx: Int, wz: Int): Boolean {
        if (waterBasinDepthAt(worldSeed, wx, wz) < 0) return false
        if (riverDistanceAt(worldSeed, wx, wz) < 0.030f) return false
        val baseY = surfaceYAt(worldSeed, wx, wz)
        val dist = districtAt(worldSeed, wx, wz)
        val onRoad = isRoadAt(worldSeed, wx, wz)
        // Prefer an active road/street in urban zones (never spawn inside a building footprint)
        if (dist.isUrban && !onRoad) return false
        // In rural/wild zones, allow natural open ground outside building lot centers
        if (!dist.isUrban && !onRoad && isInsideLotFootprint(wx, wz)) return false
        // Ensure a flat 5x5 dry patch around spawn so showcase mobs and player stand cleanly
        for (dz in -2..2 step 2) {
            for (dx in -2..2 step 2) {
                if (waterBasinDepthAt(worldSeed, wx + dx, wz + dz) < 0) return false
                if (abs(surfaceYAt(worldSeed, wx + dx, wz + dz) - baseY) > 1) return false
            }
        }
        return true
    }

    private fun isInsideLotFootprint(wx: Int, wz: Int): Boolean {
        val cx = cellCoord(wx)
        val cz = cellCoord(wz)
        val lotMinX = cx * GRID_PERIOD + ROAD_HALF + 3
        val lotMaxX = (cx + 1) * GRID_PERIOD - ROAD_HALF - 4
        val lotMinZ = cz * GRID_PERIOD + ROAD_HALF + 3
        val lotMaxZ = (cz + 1) * GRID_PERIOD - ROAD_HALF - 4
        return wx in (lotMinX - 1)..(lotMaxX + 1) && wz in (lotMinZ - 1)..(lotMaxZ + 1)
    }

    /**
     * Deterministic urban 2x2 macro-tile block layout breaking up the strict checkered grid.
     * - Even road lines act as continuous through-avenues (long straight corridors with no forced dead-ends).
     * - Odd road segments inside each 2x2 macro tile are selectively dropped to form 2x1 and 1x2 long blocks
     *   plus T-junctions.
     */
    private fun macroLayoutMode(worldSeed: Long, mx: Int, mz: Int): Int {
        // 0..2: 4-way grid | 3..4: two 2x1 H-blocks | 5..6: two 1x2 V-blocks
        // 7: top 2x1 + bottom pair | 8: top pair + bottom 2x1 | 9: left 1x2 + right pair | 10: left pair + right 1x2
        val r = hash01(worldSeed xor 0x6F13L, mx, mz, 31)
        return (r * 11f).toInt().coerceIn(0, 10)
    }

    private fun districtForCell(worldSeed: Long, cellX: Int, cellZ: Int): UrbanDistrict {
        val midX = cellX * GRID_PERIOD + GRID_PERIOD / 2
        val midZ = cellZ * GRID_PERIOD + GRID_PERIOD / 2
        return districtAt(worldSeed, midX, midZ)
    }

    /**
     * True if there is an active North–South road segment running along grid line [lineX]
     * between cell `(lineX - 1, cellZ)` and cell `(lineX, cellZ)`.
     */
    fun hasVerticalRoadEdge(worldSeed: Long, lineX: Int, cellZ: Int): Boolean {
        // Suppress streets strictly inside merged multi-lot POI compounds (malls, prisons, nuclear plants, etc.)
        if (OvermapBlueprint.isInternalCompoundVerticalEdge(worldSeed, lineX, cellZ)) return false

        val leftDist = districtForCell(worldSeed, lineX - 1, cellZ)
        val rightDist = districtForCell(worldSeed, lineX, cellZ)

        // Wilderness has NO checkered dirt roads
        if (leftDist.isWild && rightDist.isWild) return false

        // Rural biomes get sparse country lanes rather than a tight checkerboard
        if (!leftDist.isUrban && !rightDist.isUrban) {
            return floorMod(lineX, 3) == 0 && hash01(worldSeed xor 0x2279L, lineX, cellZ, 17) > 0.25f
        }

        // At least one side is urban: even lines are continuous through-avenues
        if (floorMod(lineX, 2) == 0) return true

        // Odd internal line inside a 2x2 macro block: drop segments to form longer 2x1 blocks & T-junctions
        val mx = floorDiv(lineX - 1, 2)
        val mz = floorDiv(cellZ, 2)
        val isTopRow = floorMod(cellZ, 2) == 0
        val mode = macroLayoutMode(worldSeed, mx, mz)
        return when (mode) {
            3, 4 -> false // both rows merged horizontally (two long 2x1 blocks)
            7 -> !isTopRow // top row merged horizontally (T-junction)
            8 -> isTopRow // bottom row merged horizontally (T-junction)
            else -> true
        }
    }

    /**
     * True if there is an active East–West road segment running along grid line [lineZ]
     * between cell `(cellX, lineZ - 1)` and cell `(cellX, lineZ)`.
     */
    fun hasHorizontalRoadEdge(worldSeed: Long, cellX: Int, lineZ: Int): Boolean {
        // Suppress streets strictly inside merged multi-lot POI compounds
        if (OvermapBlueprint.isInternalCompoundHorizontalEdge(worldSeed, cellX, lineZ)) return false

        val northDist = districtForCell(worldSeed, cellX, lineZ - 1)
        val southDist = districtForCell(worldSeed, cellX, lineZ)

        // Wilderness has NO checkered dirt roads
        if (northDist.isWild && southDist.isWild) return false

        // Rural biomes get sparse country lanes rather than a tight checkerboard
        if (!northDist.isUrban && !southDist.isUrban) {
            return floorMod(lineZ, 3) == 0 && hash01(worldSeed xor 0x5581L, cellX, lineZ, 23) > 0.25f
        }

        // At least one side is urban: even lines are continuous through-avenues
        if (floorMod(lineZ, 2) == 0) return true

        // Odd internal line inside a 2x2 macro block: drop segments to form longer 1x2 blocks & T-junctions
        val mx = floorDiv(cellX, 2)
        val mz = floorDiv(lineZ - 1, 2)
        val isLeftCol = floorMod(cellX, 2) == 0
        val mode = macroLayoutMode(worldSeed, mx, mz)
        return when (mode) {
            5, 6 -> false // both cols merged vertically (two long 1x2 blocks)
            9 -> !isLeftCol // left col merged vertically (T-junction)
            10 -> isLeftCol // right col merged vertically (T-junction)
            else -> true
        }
    }

    /** True if the road intersection corner `(lineX, lineZ)` connects to at least one active road segment. */
    private fun hasRoadCorner(worldSeed: Long, lineX: Int, lineZ: Int): Boolean =
        hasVerticalRoadEdge(worldSeed, lineX, lineZ - 1) ||
            hasVerticalRoadEdge(worldSeed, lineX, lineZ) ||
            hasHorizontalRoadEdge(worldSeed, lineX - 1, lineZ) ||
            hasHorizontalRoadEdge(worldSeed, lineX, lineZ)

    /** True if (wx, wz) lies on an active road or country lane corridor in this world. */
    fun isRoadAt(worldSeed: Long, wx: Int, wz: Int): Boolean {
        val lx = streetMod(wx)
        val lz = streetMod(wz)
        val inBandX = lx in -ROAD_HALF until ROAD_HALF
        val inBandZ = lz in -ROAD_HALF until ROAD_HALF
        if (!inBandX && !inBandZ) return false
        val lineX = cellCoord(wx)
        val lineZ = cellCoord(wz)
        return when {
            inBandX && inBandZ -> hasRoadCorner(worldSeed, lineX, lineZ)
            inBandX -> hasVerticalRoadEdge(worldSeed, lineX, lineZ)
            else -> hasHorizontalRoadEdge(worldSeed, lineX, lineZ)
        }
    }

    /** True if (wx, wz) lies on an active road OR its adjacent sidewalk shoulder. */
    fun isRoadOrSidewalkAt(worldSeed: Long, wx: Int, wz: Int): Boolean {
        if (isRoadAt(worldSeed, wx, wz)) return true
        val lx = streetMod(wx)
        val lz = streetMod(wz)
        val nearX = lx in -(ROAD_HALF + 2) until (ROAD_HALF + 2)
        val nearZ = lz in -(ROAD_HALF + 2) until (ROAD_HALF + 2)
        if (!nearX && !nearZ) return false
        val sx = if (lx < -ROAD_HALF) wx + 2 else if (lx >= ROAD_HALF) wx - 2 else wx
        val sz = if (lz < -ROAD_HALF) wz + 2 else if (lz >= ROAD_HALF) wz - 2 else wz
        return isRoadAt(worldSeed, sx, sz)
    }

    /**
     * Non-recursive basin bed depth check without consulting road edges.
     * Safe to invoke from [OvermapBlueprint] during macro-region compound planning.
     */
    internal fun rawWaterBasinDepthAt(worldSeed: Long, wx: Int, wz: Int): Int {
        val rDist = riverDistanceAt(worldSeed, wx, wz)
        if (rDist < 0.008f) return -2
        if (rDist < 0.015f) return -1

        val district = districtAt(worldSeed, wx, wz)
        if (district.isUrban) return 0
        val pond = valueNoise2D(worldSeed xor 0x62A1L, wx * 0.036f, wz * 0.036f)
        return when (district) {
            UrbanDistrict.SWAMP -> when {
                pond > 0.78f -> -2
                pond > 0.60f -> -1
                else -> 0
            }
            UrbanDistrict.WOODS, UrbanDistrict.FOREST -> when {
                pond > 0.87f -> -2
                pond > 0.78f -> -1
                else -> 0
            }
            UrbanDistrict.FIELD, UrbanDistrict.FARM, UrbanDistrict.RANCH -> when {
                pond > 0.89f -> -2
                pond > 0.82f -> -1
                else -> 0
            }
            else -> 0
        }
    }

    /** Non-recursive hill height check for macro-region placement (0..3 in woods/forest). */
    internal fun rawHillHeightAt(worldSeed: Long, wx: Int, wz: Int): Int {
        val district = districtAt(worldSeed, wx, wz)
        if (district != UrbanDistrict.WOODS && district != UrbanDistrict.FOREST) return 0
        val hill = valueNoise2D(worldSeed xor 0x3D5BL, wx * 0.032f + 5.3f, wz * 0.032f - 4.1f)
        val maxH = if (district == UrbanDistrict.FOREST) 3.0f else 2.4f
        val h = ((hill - 0.25f).coerceAtLeast(0f) / 0.65f) * maxH
        return kotlin.math.round(h).toInt().coerceIn(0, 3)
    }

    /** Returns negative basin bed depth (-1 or -2) for rivers, ponds, lakes, and swamp pools, or 0 if dry. */
    fun waterBasinDepthAt(worldSeed: Long, wx: Int, wz: Int): Int {
        val rDist = riverDistanceAt(worldSeed, wx, wz)
        if (rDist < 0.008f) return -2
        if (rDist < 0.015f) return -1

        if (isRoadAt(worldSeed, wx, wz)) return 0
        return rawWaterBasinDepthAt(worldSeed, wx, wz)
    }

    /** Deterministic ground surface elevation: 0 on urban/rural/roads, 0..+3 gentle hills in woods/forest, -1..-2 in water basins. */
    fun surfaceYAt(worldSeed: Long, wx: Int, wz: Int): Int {
        val basin = waterBasinDepthAt(worldSeed, wx, wz)
        if (basin < 0) return basin
        val district = districtAt(worldSeed, wx, wz)
        if (district != UrbanDistrict.WOODS && district != UrbanDistrict.FOREST) return 0

        // Blend smoothly down to y=0 near any active road or river (wilderness has no road grid, so hills flow naturally!)
        val roadBlend = if (isNearAnyActiveRoad(worldSeed, wx, wz)) 0f else 1f
        val riverClear = ((riverDistanceAt(worldSeed, wx, wz) - 0.017f) / 0.020f).coerceIn(0f, 1f)
        val blend = roadBlend * riverClear
        if (blend <= 0.15f) return 0

        val hill = valueNoise2D(worldSeed xor 0x3D5BL, wx * 0.032f + 5.3f, wz * 0.032f - 4.1f)
        val maxH = if (district == UrbanDistrict.FOREST) 3.0f else 2.4f
        val h = ((hill - 0.25f).coerceAtLeast(0f) / 0.65f) * maxH * blend
        return kotlin.math.round(h).toInt().coerceIn(0, 3)
    }

    private fun isNearAnyActiveRoad(worldSeed: Long, wx: Int, wz: Int): Boolean {
        val lx = streetMod(wx)
        val lz = streetMod(wz)
        val nearX = abs(lx) <= ROAD_HALF + 3
        val nearZ = abs(lz) <= ROAD_HALF + 3
        if (!nearX && !nearZ) return false
        val lineX = cellCoord(wx + 2)
        val lineZ = cellCoord(wz + 2)
        return (nearX && hasVerticalRoadEdge(worldSeed, lineX, lineZ)) ||
            (nearZ && hasHorizontalRoadEdge(worldSeed, lineX, lineZ))
    }

    /**
     * Ensures all chunk columns within [radiusChunks] of (playerX, playerZ) are resident.
     * In streaming mode, supports disk hydration via [loadColumn] and eviction flush via [onEvictColumn]
     * with a 1-chunk hysteresis ring to avoid thrashing on chunk borders.
     */
    fun ensureChunksAroundPlayer(
        world: WorldGrid,
        playerX: Float,
        playerZ: Float,
        worldSeed: Long,
        generatedChunks: MutableSet<Long>,
        radiusChunks: Int = 4,
        loadColumn: ((cx: Int, cz: Int) -> StreamedColumn?)? = null,
        onEvictColumn: ((cx: Int, cz: Int, col: StreamedColumn) -> Unit)? = null,
        onColumnGenerated: ((cx: Int, cz: Int) -> Unit)? = null,
    ): Int {
        val px = floor(playerX).toInt()
        val pz = floor(playerZ).toInt()
        val centerCx = world.toChunkX(px)
        val centerCz = world.toChunkZ(pz)
        val r = radiusChunks.coerceIn(1, 12)

        val minCx = if (world.isStreaming) centerCx - r else (centerCx - r).coerceAtLeast(0)
        val maxCx = if (world.isStreaming) centerCx + r else (centerCx + r).coerceAtMost(world.chunksX - 1)
        val minCz = if (world.isStreaming) centerCz - r else (centerCz - r).coerceAtLeast(0)
        val maxCz = if (world.isStreaming) centerCz + r else (centerCz + r).coerceAtMost(world.chunksZ - 1)

        var created = 0
        val newCoords = ArrayList<Pair<Int, Int>>()
        val newlyGeneratedCoords = ArrayList<Pair<Int, Int>>()

        for (cz in minCz..maxCz) {
            for (cx in minCx..maxCx) {
                val key = packChunkKey(cx, cz)
                if (world.isStreaming) {
                    if (world.hasColumn(cx, cz)) continue
                    val fromDisk = loadColumn?.invoke(cx, cz)
                    if (fromDisk != null) {
                        val dest = world.ensureColumnAllocated(cx, cz)
                        for (cy in 0 until world.chunksY) {
                            if (cy < fromDisk.voxels.size) {
                                fromDisk.voxels[cy].copyInto(dest.voxels[cy])
                            }
                            dest.dirty[cy] = true
                        }
                        dest.needsSave = false
                        dest.hasGenerated = true
                        generatedChunks.add(key)
                        newCoords.add(cx to cz)
                        created++
                    } else {
                        val col = world.ensureColumnAllocated(cx, cz)
                        generateChunkColumn(world, cx, cz, worldSeed)
                        col.needsSave = true
                        col.hasGenerated = true
                        generatedChunks.add(key)
                        newCoords.add(cx to cz)
                        newlyGeneratedCoords.add(cx to cz)
                        created++
                    }
                } else {
                    if (generatedChunks.add(key)) {
                        generateChunkColumn(world, cx, cz, worldSeed)
                        newlyGeneratedCoords.add(cx to cz)
                        created++
                    }
                }
            }
        }

        if (world.isStreaming && newCoords.isNotEmpty()) {
            for ((cx, cz) in newCoords) {
                VoxelLightEngine.computeColumnLight(world, cx, cz, world.furnacesLit)
                world.markColumnDirty(cx, cz)
                world.markColumnDirty(cx - 1, cz)
                world.markColumnDirty(cx + 1, cz)
                world.markColumnDirty(cx, cz - 1)
                world.markColumnDirty(cx, cz + 1)
            }
        }

        if (onColumnGenerated != null && newlyGeneratedCoords.isNotEmpty()) {
            for ((cx, cz) in newlyGeneratedCoords) {
                onColumnGenerated.invoke(cx, cz)
            }
        }

        // Evict distant streaming columns beyond radius + 1 (hysteresis prevents border thrashing)
        if (world.isStreaming) {
            val evictRadius = r + 1
            val currentCols = world.snapshotStreamedColumns()
            for (col in currentCols) {
                if (abs(col.cx - centerCx) > evictRadius || abs(col.cz - centerCz) > evictRadius) {
                    onEvictColumn?.invoke(col.cx, col.cz, col)
                    world.evictColumn(col.cx, col.cz)
                }
            }
        }

        return created
    }

    /** Generates a detached [StreamedColumn] off-thread without touching or locking any live [WorldGrid]. */
    fun generateColumnData(
        cx: Int,
        cz: Int,
        chunksY: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
    ): StreamedColumn {
        val col = StreamedColumn(cx, cz, chunksY)
        val ox = cx * WorldGrid.CHUNK_SIZE
        val oz = cz * WorldGrid.CHUNK_SIZE
        val xEnd = ox + WorldGrid.CHUNK_SIZE - 1
        val zEnd = oz + WorldGrid.CHUNK_SIZE - 1
        populateColumn(
            ox = ox,
            oz = oz,
            xEnd = xEnd,
            zEnd = zEnd,
            minY = minY,
            maxY = maxY,
            worldSeed = worldSeed,
            getBlock = { wx, wy, wz ->
                val cy = (wy - minY) shr 4
                if (cy in 0 until chunksY) {
                    val lx = wx - ox
                    val ly = (wy - minY) and 15
                    val lz = wz - oz
                    col.voxels[cy][WorldGrid.voxelIndex(lx, ly, lz)]
                } else {
                    BlockId.AIR
                }
            },
            put = { wx, wy, wz, id ->
                val cy = (wy - minY) shr 4
                if (cy in 0 until chunksY) {
                    val lx = wx - ox
                    val ly = (wy - minY) and 15
                    val lz = wz - oz
                    col.voxels[cy][WorldGrid.voxelIndex(lx, ly, lz)] = id
                }
            },
            putState = { wx, wy, wz, state ->
                val cy = (wy - minY) shr 4
                if (cy in 0 until chunksY) {
                    val lx = wx - ox
                    val ly = (wy - minY) and 15
                    val lz = wz - oz
                    col.setInitialBlockState(cy, lx, ly, lz, state)
                }
            },
        )
        col.hasGenerated = true
        col.needsSave = true
        return col
    }

    /** Populates a single 16x16 world column (cx, cz) with subsurface dirt->stone, organic roads, structures, and flora. */
    fun generateChunkColumn(world: WorldGrid, cx: Int, cz: Int, worldSeed: Long) {
        if (world.isStreaming) {
            world.ensureColumnAllocated(cx, cz)
        }
        val prevSuppress = world.suppressBlockEvents
        world.suppressBlockEvents = true
        try {
            val ox = world.originX(cx)
            val oz = world.originZ(cz)
            val xEnd = if (world.isStreaming) ox + WorldGrid.CHUNK_SIZE - 1 else minOf(ox + WorldGrid.CHUNK_SIZE - 1, world.maxX)
            val zEnd = if (world.isStreaming) oz + WorldGrid.CHUNK_SIZE - 1 else minOf(oz + WorldGrid.CHUNK_SIZE - 1, world.maxZ)
            populateColumn(
                ox = ox,
                oz = oz,
                xEnd = xEnd,
                zEnd = zEnd,
                minY = world.minY,
                maxY = world.maxY,
                worldSeed = worldSeed,
                getBlock = { wx, wy, wz -> if (world.inBounds(wx, wy, wz)) world.getBlock(wx, wy, wz) else BlockId.AIR },
                put = { wx, wy, wz, id ->
                    if (world.inBounds(wx, wy, wz)) {
                        world.setBlock(wx, wy, wz, id)
                    }
                },
                putState = { wx, wy, wz, state ->
                    if (world.inBounds(wx, wy, wz)) {
                        if (world.isStreaming) {
                            val col = world.getColumnOrNull(world.toChunkX(wx), world.toChunkZ(wz))
                            val cy = world.toChunkY(wy)
                            if (col != null && cy in 0 until world.chunksY) {
                                col.setInitialBlockState(cy, world.toLocalX(wx), world.toLocalY(wy), world.toLocalZ(wz), state)
                            }
                        }
                        world.onBlockStateGenerated?.invoke(wx, wy, wz, state)
                    }
                },
            )

            if (world.isStreaming) {
                world.markColumnDirty(cx, cz)
            } else {
                for (cy in 0 until world.chunksY) {
                    world.dirty[world.chunkIndex(cx, cy, cz)] = true
                }
                world.lightInitialized = false
            }
        } finally {
            world.suppressBlockEvents = prevSuppress
        }
    }

    private inline fun populateColumn(
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
        crossinline getBlock: (wx: Int, wy: Int, wz: Int) -> Byte,
        crossinline put: (wx: Int, wy: Int, wz: Int, id: Byte) -> Unit,
        crossinline putState: (wx: Int, wy: Int, wz: Int, state: Int) -> Unit,
    ) {
        // 1. Subsurface strata (Stone bottom -> Dirt cap), water basins, organic roads, lanes & auto-bridges
        for (wz in oz..zEnd) {
            for (wx in ox..xEnd) {
                val lx = streetMod(wx)
                val lz = streetMod(wz)
                val lineX = cellCoord(wx)
                val lineZ = cellCoord(wz)
                val inBandX = lx in -ROAD_HALF until ROAD_HALF
                val inBandZ = lz in -ROAD_HALF until ROAD_HALF
                val onRoadX = inBandX && hasVerticalRoadEdge(worldSeed, lineX, lineZ)
                val onRoadZ = inBandZ && hasHorizontalRoadEdge(worldSeed, lineX, lineZ)
                val onCorner = inBandX && inBandZ && hasRoadCorner(worldSeed, lineX, lineZ)
                val onRoad = onRoadX || onRoadZ || onCorner
                val onSidewalk = !onRoad && isRoadOrSidewalkAt(worldSeed, wx, wz)

                val district = districtAt(worldSeed, wx, wz)
                val rDist = riverDistanceAt(worldSeed, wx, wz)
                val riverHere = rDist < 0.015f
                val riverBank = !riverHere && rDist < 0.024f
                val basin = waterBasinDepthAt(worldSeed, wx, wz)
                val surfY = surfaceYAt(worldSeed, wx, wz)

                // Continuous subsurface layers underneath the ENTIRE world:
                // Stone from world bottom (minY) up to (floorTarget - 4), then Dirt for 3 blocks below surface.
                val floorTarget = if (basin < 0) basin else surfY
                val dirtBottom = floorTarget - DIRT_LAYER_THICKNESS
                for (wy in minY until floorTarget) {
                    if (wy in minY..maxY) {
                        val strataBlock = if (wy < dirtBottom) BlockId.STONE else BlockId.DIRT
                        put(wx, wy, wz, strataBlock)
                    }
                }

                if (basin < 0) {
                    // Water bed + water column up to datum y = 0
                    val bedBlock = when {
                        district == UrbanDistrict.SWAMP -> BlockId.SWAMP_MUD
                        hash01(worldSeed, wx, wz, 53) > 0.5f -> BlockId.GRAVEL
                        else -> BlockId.SAND
                    }
                    if (basin in minY..maxY) put(wx, basin, wz, bedBlock)
                    for (wy in (basin + 1)..0) {
                        if (wy in minY..maxY) put(wx, wy, wz, BlockId.WATER)
                    }
                    // Wooden bridge deck + low guardrails where active streets/lanes cross a river
                    if (onRoad && riverHere) {
                        if (0 in minY..maxY) put(wx, 0, wz, BlockId.BRIDGE_DECK)
                        val isEdge = (onRoadX && !onRoadZ && (lx == -ROAD_HALF || lx == ROAD_HALF - 1)) ||
                            (onRoadZ && !onRoadX && (lz == -ROAD_HALF || lz == ROAD_HALF - 1))
                        if (isEdge) {
                            if (1 in minY..maxY) put(wx, 1, wz, BlockId.FENCE)
                            val pierCoord = if (onRoadX) wz else wx
                            if (abs(pierCoord) % 3 == 0) {
                                for (py in basin until 0) {
                                    if (py in minY..maxY) put(wx, py, wz, BlockId.OAK_LOG)
                                }
                            }
                        }
                    }
                } else {
                    val groundBlock = when {
                        onRoad && district.isUrban -> {
                            val isCenterLine = (onRoadX && !onRoadZ && lx == 0 && (abs(wz) % 4 < 2)) ||
                                (onRoadZ && !onRoadX && lz == 0 && (abs(wx) % 4 < 2))
                            val grime = hash01(worldSeed, wx, wz, 7)
                            when {
                                isCenterLine -> BlockId.ASPHALT_STRIPE
                                grime > 0.96f -> BlockId.RUBBLE
                                else -> BlockId.ASPHALT
                            }
                        }
                        onRoad -> {
                            // Sparse country dirt/gravel lane in rural zones (wilderness has none!)
                            if (hash01(worldSeed, wx, wz, 13) > 0.72f) BlockId.GRAVEL else BlockId.COARSE_DIRT
                        }
                        onSidewalk && district.isUrban -> BlockId.SIDEWALK
                        onSidewalk -> if (district == UrbanDistrict.SWAMP) BlockId.SWAMP_MUD else BlockId.PASTURE_TURF
                        riverBank -> when (district) {
                            UrbanDistrict.SWAMP -> BlockId.SWAMP_MUD
                            UrbanDistrict.WOODS, UrbanDistrict.FOREST -> if (hash01(worldSeed, wx, wz, 29) > 0.55f) BlockId.SAND else BlockId.DIRT
                            else -> BlockId.SAND
                        }
                        else -> lotGroundFor(district, worldSeed, wx, wz)
                    }
                    if (surfY in minY..maxY) {
                        put(wx, surfY, wz, groundBlock)
                    }
                }
            }
        }

        // 2. City block, multi-lot POI compounds (1x1 up to 3x3), & rural/wild landmark structures
        val minCellX = floor((ox - 14).toDouble() / GRID_PERIOD).toInt()
        val maxCellX = floor((xEnd + 14).toDouble() / GRID_PERIOD).toInt()
        val minCellZ = floor((oz - 14).toDouble() / GRID_PERIOD).toInt()
        val maxCellZ = floor((zEnd + 14).toDouble() / GRID_PERIOD).toInt()

        val lotPut: (Int, Int, Int, Byte) -> Unit = { wx, wy, wz, id ->
            if (wx in ox..xEnd && wz in oz..zEnd && wy in minY..maxY) {
                put(wx, wy, wz, id)
            }
        }
        val lotPutState: (Int, Int, Int, Int) -> Unit = { wx, wy, wz, state ->
            if (wx in ox..xEnd && wz in oz..zEnd && wy in minY..maxY) {
                putState(wx, wy, wz, state)
            }
        }

        // Deduplicate multi-lot compounds so each intersecting compound stamps once per chunk column
        val seenCompoundAnchors = HashSet<Long>(4)

        for (cellZ in minCellZ..maxCellZ) {
            for (cellX in minCellX..maxCellX) {
                val compound = OvermapBlueprint.compoundAt(worldSeed, cellX, cellZ)
                if (compound != null) {
                    if (compound.worldLotMaxX < ox || compound.worldLotMinX > xEnd ||
                        compound.worldLotMaxZ < oz || compound.worldLotMinZ > zEnd
                    ) {
                        continue
                    }
                    if (seenCompoundAnchors.add(compound.anchorKey)) {
                        CddaPoiCompoundBuilder.stampCompound(
                            worldSeed = worldSeed,
                            compound = compound,
                            clipPut = lotPut,
                            clipState = lotPutState,
                        )
                    }
                    continue
                }

                val lotMinX = cellX * GRID_PERIOD + ROAD_HALF + 3
                val lotMaxX = (cellX + 1) * GRID_PERIOD - ROAD_HALF - 4
                val lotMinZ = cellZ * GRID_PERIOD + ROAD_HALF + 3
                val lotMaxZ = (cellZ + 1) * GRID_PERIOD - ROAD_HALF - 4
                if (lotMaxX < ox || lotMinX > xEnd || lotMaxZ < oz || lotMinZ > zEnd) continue

                val cxMid = (lotMinX + lotMaxX) / 2
                val czMid = (lotMinZ + lotMaxZ) / 2
                val district = districtAt(worldSeed, cxMid, czMid)

                val samplePts = listOf(
                    cxMid to czMid,
                    lotMinX to lotMinZ,
                    lotMaxX to lotMinZ,
                    lotMinX to lotMaxZ,
                    lotMaxX to lotMaxZ,
                )
                val blockedByWater = samplePts.any { (sx, sz) -> riverDistanceAt(worldSeed, sx, sz) < 0.017f || waterBasinDepthAt(worldSeed, sx, sz) < 0 }
                val hillyLot = district.isWild && district != UrbanDistrict.SWAMP && samplePts.any { (sx, sz) -> surfaceYAt(worldSeed, sx, sz) > 0 }
                if (blockedByWater || hillyLot) continue

                val omTile = OvermapBlueprint.tileAt(worldSeed, cellX, cellZ)
                if (omTile.special != OvermapSpecialKind.NONE && omTile.special != OvermapSpecialKind.BRIDGE) {
                    CddaBuildingVariants.stampSpecialStructure(
                        worldSeed = worldSeed,
                        tile = omTile,
                        lotMinX = lotMinX,
                        lotMaxX = lotMaxX,
                        lotMinZ = lotMinZ,
                        lotMaxZ = lotMaxZ,
                        clipPut = lotPut,
                        clipState = lotPutState,
                    )
                } else {
                    CddaBuildingVariants.stampLot(
                        worldSeed = worldSeed,
                        district = district,
                        cellX = cellX,
                        cellZ = cellZ,
                        lotMinX = lotMinX,
                        lotMaxX = lotMaxX,
                        lotMinZ = lotMinZ,
                        lotMaxZ = lotMaxZ,
                        clipPut = lotPut,
                        clipState = lotPutState,
                    )
                }
            }
        }

        // 2.5. Multi-tier subsurface carving: basements, storm sewers + manholes, subway stations, bunkers & labs
        CddaSubsurfaceGenerator.carveColumn(
            ox = ox,
            oz = oz,
            xEnd = xEnd,
            zEnd = zEnd,
            minY = minY,
            maxY = maxY,
            worldSeed = worldSeed,
            getBlock = { wx, wy, wz -> getBlock(wx, wy, wz) },
            put = { wx, wy, wz, id -> put(wx, wy, wz, id) },
            putState = { wx, wy, wz, state -> putState(wx, wy, wz, state) },
        )

        // 3. Natural trees, swamp reeds, wild grass tufts, and foraging bushes across the column
        CddaRuralWildBiomeBuilder.populateNaturalFlora(
            ox = ox,
            oz = oz,
            xEnd = xEnd,
            zEnd = zEnd,
            minY = minY,
            maxY = maxY,
            worldSeed = worldSeed,
            districtAt = { wx, wz -> districtAt(worldSeed, wx, wz) },
            isRoadOrSidewalk = { wx, wz -> isRoadOrSidewalkAt(worldSeed, wx, wz) },
            isWaterAt = { wx, wz -> waterBasinDepthAt(worldSeed, wx, wz) < 0 },
            surfaceYAt = { wx, wz -> surfaceYAt(worldSeed, wx, wz) },
            getBlock = { wx, wy, wz -> getBlock(wx, wy, wz) },
            put = { wx, wy, wz, id -> put(wx, wy, wz, id) },
        )
    }

    private fun lotGroundFor(district: UrbanDistrict, seed: Long, wx: Int, wz: Int): Byte {
        val organic = valueNoise2D(seed xor 0x3371L, wx * 0.14f, wz * 0.14f)
        return when (district) {
            UrbanDistrict.RESIDENTIAL -> if (organic > 0.25f) BlockId.DEAD_TURF else BlockId.SIDEWALK
            UrbanDistrict.INDUSTRIAL -> if (organic > 0.78f) BlockId.RUBBLE else BlockId.INDUSTRIAL_FLOOR
            UrbanDistrict.COMMERCIAL -> if (organic > 0.85f) BlockId.RUBBLE else BlockId.SIDEWALK
            UrbanDistrict.SOCIAL -> if (organic > 0.22f) BlockId.DEAD_TURF else BlockId.SIDEWALK
            UrbanDistrict.DERELICT -> when {
                organic > 0.62f -> BlockId.RUBBLE
                organic > 0.36f -> BlockId.DEAD_TURF
                else -> BlockId.CINDER_BLOCK
            }
            UrbanDistrict.FARM -> if (organic > 0.56f) BlockId.FARM_LOAM else BlockId.PASTURE_TURF
            UrbanDistrict.FIELD -> if (organic > 0.78f) BlockId.DEAD_TURF else BlockId.PASTURE_TURF
            UrbanDistrict.RANCH -> if (organic > 0.64f) BlockId.COARSE_DIRT else BlockId.PASTURE_TURF
            UrbanDistrict.WOODS -> if (organic > 0.68f) BlockId.DEAD_TURF else BlockId.GRASS
            UrbanDistrict.FOREST -> if (organic > 0.62f) BlockId.PODZOL else BlockId.MOSS
            UrbanDistrict.SWAMP -> when {
                organic > 0.58f -> BlockId.SWAMP_MUD
                organic > 0.28f -> BlockId.DEAD_TURF
                else -> BlockId.MOSS
            }
        }
    }

    internal fun cellCoord(v: Int): Int = floor((v + ROAD_HALF).toDouble() / GRID_PERIOD).toInt()

    internal fun floorDiv(a: Int, b: Int): Int = Math.floorDiv(a, b)

    internal fun floorMod(a: Int, b: Int): Int = Math.floorMod(a, b)

    internal fun streetMod(v: Int): Int {
        val m = ((v % GRID_PERIOD) + GRID_PERIOD) % GRID_PERIOD
        return if (m > GRID_PERIOD / 2) m - GRID_PERIOD else m
    }

    internal fun hash01(seed: Long, x: Int, z: Int, salt: Int): Float {
        var h = seed xor (x.toLong() * 374761393L) xor (z.toLong() * 668265263L) xor (salt.toLong() * 2147483647L)
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return ((h and 0xFFFFL).toFloat() / 65535f)
    }

    private fun valueNoise2D(seed: Long, x: Float, z: Float): Float {
        val x0 = floor(x).toInt()
        val z0 = floor(z).toInt()
        val fx = x - x0
        val fz = z - z0
        val sx = fx * fx * (3f - 2f * fx)
        val sz = fz * fz * (3f - 2f * fz)
        val n00 = hash01(seed, x0, z0, 1)
        val n10 = hash01(seed, x0 + 1, z0, 1)
        val n01 = hash01(seed, x0, z0 + 1, 1)
        val n11 = hash01(seed, x0 + 1, z0 + 1, 1)
        val nx0 = n00 + (n10 - n00) * sx
        val nx1 = n01 + (n11 - n01) * sx
        return nx0 + (nx1 - nx0) * sz
    }
}
