package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor

/**
 * Infinite hybrid urban district generator combining:
 * 1) A structured 28-block street grid with asphalt avenues, dashed lane stripes, sidewalks, and varied buildings.
 * 2) Multi-octave deterministic noise blending Residential, Industrial, Commercial, Social, and Derelict zones
 *    beyond the guaranteed central start plaza.
 */
object CddaDistrictGenerator {
    const val GRID_PERIOD = 28
    const val ROAD_HALF = 3 // 6-block wide avenue: offsets -3..2 relative to center

    fun packChunkKey(cx: Int, cz: Int): Long = WorldGrid.packColumnKey(cx, cz)

    /** Returns the urban district biome at any world (wx, wz) coordinate. */
    fun districtAt(worldSeed: Long, wx: Int, wz: Int): UrbanDistrict {
        // Guarantee central spawn plaza is Commercial with main-street shop strips along the central avenues
        if (abs(wx) <= 13 && abs(wz) <= 13) return UrbanDistrict.COMMERCIAL
        // Large starter neighborhoods (4+ city blocks deep in each quadrant) so biomes feel like real areas immediately
        if (wx in -108..108 && wz in -108..108) {
            return when {
                // Continuous Commercial shop strip lining BOTH sides of the main east-west avenue (covers lot centers at wz=-14 and wz=13)
                abs(wz) <= 18 && abs(wx) <= 108 -> UrbanDistrict.COMMERCIAL
                wx < 0 && wz < 0 -> UrbanDistrict.RESIDENTIAL
                wx >= 0 && wz < 0 -> UrbanDistrict.INDUSTRIAL
                wx < 0 && wz >= 0 -> UrbanDistrict.SOCIAL
                else -> UrbanDistrict.DERELICT
            }
        }
        // Low-frequency domain-warped macro noise (~180-260 block / 6-9 street wide organic districts)
        val warpX = (valueNoise2D(worldSeed xor 0x19B3L, wx * 0.0045f, wz * 0.0045f) - 0.5f) * 65f
        val warpZ = (valueNoise2D(worldSeed xor 0x7E41L, wx * 0.0045f + 31.7f, wz * 0.0045f - 19.4f) - 0.5f) * 65f
        val sx = wx + warpX
        val sz = wz + warpZ
        val n1 = valueNoise2D(worldSeed xor 0x51F7L, sx * 0.0052f, sz * 0.0052f)
        val n2 = valueNoise2D(worldSeed xor 0xA93CL, sx * 0.0058f + 17.3f, sz * 0.0058f - 9.1f)
        val decay = valueNoise2D(worldSeed xor 0xC44DL, sx * 0.0042f - 11.2f, sz * 0.0042f + 23.8f)
        return when {
            decay > 0.72f -> UrbanDistrict.DERELICT
            n1 < 0.38f && n2 < 0.58f -> UrbanDistrict.RESIDENTIAL
            n1 < 0.38f -> UrbanDistrict.SOCIAL
            n1 > 0.62f && n2 < 0.62f -> UrbanDistrict.INDUSTRIAL
            n1 > 0.62f -> UrbanDistrict.DERELICT
            n2 > 0.66f -> UrbanDistrict.SOCIAL
            else -> UrbanDistrict.COMMERCIAL
        }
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
                        created++
                    }
                } else {
                    if (generatedChunks.add(key)) {
                        generateChunkColumn(world, cx, cz, worldSeed)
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
        ) { wx, wy, wz, id ->
            val cy = (wy - minY) shr 4
            if (cy in 0 until chunksY) {
                val lx = wx - ox
                val ly = (wy - minY) and 15
                val lz = wz - oz
                col.voxels[cy][WorldGrid.voxelIndex(lx, ly, lz)] = id
            }
        }
        col.hasGenerated = true
        col.needsSave = true
        return col
    }

    /** Populates a single 16x16 world column (cx, cz) with hybrid roads, varied structures, and organic decay. */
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
            ) { wx, wy, wz, id ->
                if (world.inBounds(wx, wy, wz)) {
                    world.setBlock(wx, wy, wz, id)
                }
            }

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
        crossinline put: (wx: Int, wy: Int, wz: Int, id: Byte) -> Unit,
    ) {
        // 1. Ground plane & road network
        for (wz in oz..zEnd) {
            for (wx in ox..xEnd) {
                for (wy in -2..-1) {
                    if (wy in minY..maxY) {
                        put(wx, wy, wz, BlockId.CINDER_BLOCK)
                    }
                }
                val lx = streetMod(wx)
                val lz = streetMod(wz)
                val onRoadX = lx in -ROAD_HALF until ROAD_HALF
                val onRoadZ = lz in -ROAD_HALF until ROAD_HALF
                val onSidewalkX = !onRoadX && lx in -(ROAD_HALF + 2) until (ROAD_HALF + 2)
                val onSidewalkZ = !onRoadZ && lz in -(ROAD_HALF + 2) until (ROAD_HALF + 2)
                val inSpawnPlaza = abs(wx) <= 7 && abs(wz) <= 7

                val groundBlock = when {
                    inSpawnPlaza -> {
                        if (abs(wx) == 0 && (abs(wz) % 4 < 2) && abs(wz) >= 3) BlockId.ASPHALT_STRIPE
                        else if (abs(wz) == 0 && (abs(wx) % 4 < 2) && abs(wx) >= 3) BlockId.ASPHALT_STRIPE
                        else if (abs(wx) == 7 || abs(wz) == 7) BlockId.SIDEWALK
                        else BlockId.ASPHALT
                    }
                    onRoadX || onRoadZ -> {
                        val isCenterLine = (onRoadX && !onRoadZ && lx == 0 && (abs(wz) % 4 < 2)) ||
                            (onRoadZ && !onRoadX && lz == 0 && (abs(wx) % 4 < 2))
                        val grime = hash01(worldSeed, wx, wz, 7)
                        when {
                            isCenterLine -> BlockId.ASPHALT_STRIPE
                            grime > 0.96f -> BlockId.RUBBLE
                            else -> BlockId.ASPHALT
                        }
                    }
                    onSidewalkX || onSidewalkZ -> BlockId.SIDEWALK
                    else -> lotGroundFor(districtAt(worldSeed, wx, wz), worldSeed, wx, wz)
                }
                if (0 in minY..maxY) {
                    put(wx, 0, wz, groundBlock)
                }
            }
        }

        // 2. City block structures for each 28x28 cell overlapping this chunk (clipped per chunk for order independence)
        val minCellX = floor((ox - 14).toDouble() / GRID_PERIOD).toInt()
        val maxCellX = floor((xEnd + 14).toDouble() / GRID_PERIOD).toInt()
        val minCellZ = floor((oz - 14).toDouble() / GRID_PERIOD).toInt()
        val maxCellZ = floor((zEnd + 14).toDouble() / GRID_PERIOD).toInt()

        for (cellZ in minCellZ..maxCellZ) {
            for (cellX in minCellX..maxCellX) {
                val lotMinX = cellX * GRID_PERIOD + ROAD_HALF + 3
                val lotMaxX = (cellX + 1) * GRID_PERIOD - ROAD_HALF - 4
                val lotMinZ = cellZ * GRID_PERIOD + ROAD_HALF + 3
                val lotMaxZ = (cellZ + 1) * GRID_PERIOD - ROAD_HALF - 4
                if (lotMaxX < ox || lotMinX > xEnd || lotMaxZ < oz || lotMinZ > zEnd) continue

                val cxMid = (lotMinX + lotMaxX) / 2
                val czMid = (lotMinZ + lotMaxZ) / 2
                val district = districtAt(worldSeed, cxMid, czMid)

                CddaBuildingVariants.stampLot(
                    worldSeed = worldSeed,
                    district = district,
                    cellX = cellX,
                    cellZ = cellZ,
                    lotMinX = lotMinX,
                    lotMaxX = lotMaxX,
                    lotMinZ = lotMinZ,
                    lotMaxZ = lotMaxZ,
                ) { wx, wy, wz, id ->
                    if (wx in ox..xEnd && wz in oz..zEnd && wy in minY..maxY) {
                        put(wx, wy, wz, id)
                    }
                }
            }
        }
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
        }
    }

    private fun streetMod(v: Int): Int {
        val m = ((v % GRID_PERIOD) + GRID_PERIOD) % GRID_PERIOD
        return if (m > GRID_PERIOD / 2) m - GRID_PERIOD else m
    }

    private fun hash01(seed: Long, x: Int, z: Int, salt: Int): Float {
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
