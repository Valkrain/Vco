package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor

/**
 * Hybrid urban district generator combining:
 * 1) A structured 28-block street grid with asphalt avenues, dashed lane stripes, sidewalks, and lootable buildings.
 * 2) Multi-octave deterministic noise blending Residential, Industrial, Commercial, Social, and Derelict zones
 *    plus organic rubble, dead turf, and barricades as the map is explored.
 */
object CddaDistrictGenerator {
    const val GRID_PERIOD = 28
    const val ROAD_HALF = 3 // 6-block wide avenue: offsets -3..2 relative to center

    fun packChunkKey(cx: Int, cz: Int): Long =
        ((cx.toLong() and 0xFFFFFFFFL) shl 32) or (cz.toLong() and 0xFFFFFFFFL)

    /** Returns the urban district biome at any world (wx, wz) coordinate. */
    fun districtAt(worldSeed: Long, wx: Int, wz: Int): UrbanDistrict {
        // Guarantee central spawn plaza is Commercial with all 4 other districts immediately adjacent
        if (abs(wx) <= 13 && abs(wz) <= 13) return UrbanDistrict.COMMERCIAL
        if (wx in -44..44 && wz in -44..44) {
            return when {
                wx < 0 && wz < -13 -> UrbanDistrict.RESIDENTIAL
                wx >= 0 && wz < -13 -> UrbanDistrict.INDUSTRIAL
                wx < 0 && wz >= 13 -> UrbanDistrict.SOCIAL
                wx >= 0 && wz >= 13 -> UrbanDistrict.DERELICT
                else -> UrbanDistrict.COMMERCIAL
            }
        }
        // Organic outer zones driven by smooth 2D value noise
        val n1 = valueNoise2D(worldSeed xor 0x51F7L, wx * 0.022f, wz * 0.022f)
        val n2 = valueNoise2D(worldSeed xor 0xA93CL, wx * 0.031f + 17.3f, wz * 0.031f - 9.1f)
        val decay = valueNoise2D(worldSeed xor 0xC44DL, wx * 0.045f, wz * 0.045f)
        return when {
            decay > 0.72f -> UrbanDistrict.DERELICT
            n1 < 0.32f && n2 < 0.55f -> UrbanDistrict.RESIDENTIAL
            n1 < 0.32f -> UrbanDistrict.SOCIAL
            n1 > 0.68f && n2 < 0.55f -> UrbanDistrict.INDUSTRIAL
            n1 > 0.68f -> UrbanDistrict.DERELICT
            n2 > 0.66f -> UrbanDistrict.SOCIAL
            else -> UrbanDistrict.COMMERCIAL
        }
    }

    /** Generates all unvisited vertical chunk columns within [radiusChunks] of (playerX, playerZ). */
    fun ensureChunksAroundPlayer(
        world: WorldGrid,
        playerX: Float,
        playerZ: Float,
        worldSeed: Long,
        generatedChunks: MutableSet<Long>,
        radiusChunks: Int = 2,
    ): Int {
        val centerCx = WorldGrid.worldToChunkX(floor(playerX).toInt()).coerceIn(0, world.chunksX - 1)
        val centerCz = WorldGrid.worldToChunkZ(floor(playerZ).toInt()).coerceIn(0, world.chunksZ - 1)
        var created = 0
        for (cz in (centerCz - radiusChunks).coerceAtLeast(0)..(centerCz + radiusChunks).coerceAtMost(world.chunksZ - 1)) {
            for (cx in (centerCx - radiusChunks).coerceAtLeast(0)..(centerCx + radiusChunks).coerceAtMost(world.chunksX - 1)) {
                val key = packChunkKey(cx, cz)
                if (generatedChunks.add(key)) {
                    generateChunkColumn(world, cx, cz, worldSeed)
                    created++
                }
            }
        }
        return created
    }

    /** Populates a single 16x16 world column (cx, cz) with hybrid roads, structures, containers, and organic decay. */
    fun generateChunkColumn(world: WorldGrid, cx: Int, cz: Int, worldSeed: Long) {
        val ox = WorldGrid.chunkOriginX(cx)
        val oz = WorldGrid.chunkOriginZ(cz)
        val xEnd = minOf(ox + WorldGrid.CHUNK_SIZE - 1, world.maxX)
        val zEnd = minOf(oz + WorldGrid.CHUNK_SIZE - 1, world.maxZ)

        // 1. Ground plane & road network
        for (wz in oz..zEnd) {
            for (wx in ox..xEnd) {
                // Solid foundation so explosions & digging never fall into empty sky immediately
                for (wy in -2..-1) {
                    if (world.inBounds(wx, wy, wz)) {
                        world.setBlock(wx, wy, wz, BlockId.CINDER_BLOCK)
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
                if (world.inBounds(wx, 0, wz)) {
                    world.setBlock(wx, 0, wz, groundBlock)
                }
            }
        }

        // 2. City block structures for each 28x28 cell overlapping this chunk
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
                stampDistrictLot(
                    world = world,
                    worldSeed = worldSeed,
                    district = district,
                    lotMinX = lotMinX,
                    lotMaxX = lotMaxX,
                    lotMinZ = lotMinZ,
                    lotMaxZ = lotMaxZ,
                    clipMinX = ox,
                    clipMaxX = xEnd,
                    clipMinZ = oz,
                    clipMaxZ = zEnd,
                )
            }
        }

        // Mark light dirty / refresh chunk bounds
        for (cy in 0 until world.chunksY) {
            world.dirty[world.chunkIndex(cx, cy, cz)] = true
        }
        world.lightInitialized = false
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

    private fun stampDistrictLot(
        world: WorldGrid,
        worldSeed: Long,
        district: UrbanDistrict,
        lotMinX: Int,
        lotMaxX: Int,
        lotMinZ: Int,
        lotMaxZ: Int,
        clipMinX: Int,
        clipMaxX: Int,
        clipMinZ: Int,
        clipMaxZ: Int,
    ) {
        fun setClipped(wx: Int, wy: Int, wz: Int, id: Byte) {
            if (wx in clipMinX..clipMaxX && wz in clipMinZ..clipMaxZ && world.inBounds(wx, wy, wz)) {
                world.setBlock(wx, wy, wz, id)
            }
        }

        val midX = (lotMinX + lotMaxX) / 2
        val midZ = (lotMinZ + lotMaxZ) / 2

        when (district) {
            UrbanDistrict.RESIDENTIAL -> {
                // Brick + drywall house with cracked glass windows, open doorway, yard fence & crate/locker
                val bMinX = lotMinX + 2
                val bMaxX = lotMaxX - 2
                val bMinZ = lotMinZ + 2
                val bMaxZ = lotMaxZ - 2
                buildRoom(
                    ::setClipped,
                    bMinX, bMaxX, bMinZ, bMaxZ, height = 4,
                    wallBlock = BlockId.URBAN_BRICK,
                    innerWallBlock = BlockId.DRYWALL,
                    floorBlock = BlockId.SIDEWALK,
                    windowBlock = BlockId.CRACKED_GLASS,
                    roofBlock = BlockId.PLYWOOD_BARRICADE,
                    doorSide = 0, // south door facing road
                )
                setClipped(bMinX + 2, 1, bMinZ + 2, BlockId.SUPPLY_CRATE)
                setClipped(bMaxX - 2, 1, bMinZ + 2, BlockId.METAL_LOCKER)
                // Small chainlink yard corner & barricade
                setClipped(lotMinX, 1, lotMinZ, BlockId.CHAINLINK_FENCE)
                setClipped(lotMaxX, 1, lotMinZ, BlockId.CHAINLINK_FENCE)
                if (hash01(worldSeed, midX, midZ, 31) > 0.45f) {
                    setClipped(midX + 1, 1, bMaxZ + 1, BlockId.PLYWOOD_BARRICADE)
                }
            }
            UrbanDistrict.INDUSTRIAL -> {
                // Corrugated steel warehouse bay + cinder-block base + tool bins & crates
                val bMinX = lotMinX + 1
                val bMaxX = lotMaxX - 1
                val bMinZ = lotMinZ + 1
                val bMaxZ = lotMaxZ - 1
                buildRoom(
                    ::setClipped,
                    bMinX, bMaxX, bMinZ, bMaxZ, height = 5,
                    wallBlock = BlockId.CORRUGATED_STEEL,
                    innerWallBlock = BlockId.CINDER_BLOCK,
                    floorBlock = BlockId.INDUSTRIAL_FLOOR,
                    windowBlock = BlockId.CRACKED_GLASS,
                    roofBlock = BlockId.SCRAP_PANEL,
                    doorSide = 1,
                )
                setClipped(bMinX + 2, 1, bMinZ + 2, BlockId.TOOL_BIN)
                setClipped(bMinX + 3, 1, bMinZ + 2, BlockId.SUPPLY_CRATE)
                setClipped(bMaxX - 2, 1, bMaxZ - 2, BlockId.TOOL_BIN)
                setClipped(lotMinX, 1, lotMaxZ, BlockId.CHAINLINK_FENCE)
            }
            UrbanDistrict.COMMERCIAL -> {
                // Storefront with striped awning overhang, cracked glass display wall, shelves & crates
                val bMinX = lotMinX + 1
                val bMaxX = lotMaxX - 1
                val bMinZ = lotMinZ + 2
                val bMaxZ = lotMaxZ - 2
                buildRoom(
                    ::setClipped,
                    bMinX, bMaxX, bMinZ, bMaxZ, height = 4,
                    wallBlock = BlockId.URBAN_BRICK,
                    innerWallBlock = BlockId.DRYWALL,
                    floorBlock = BlockId.SIDEWALK,
                    windowBlock = BlockId.CRACKED_GLASS,
                    roofBlock = BlockId.CINDER_BLOCK,
                    doorSide = 0,
                )
                // Awning overhang along storefront edge
                for (wx in bMinX..bMaxX) {
                    setClipped(wx, 3, bMaxZ + 1, BlockId.COMMERCIAL_AWNING)
                }
                setClipped(bMinX + 2, 1, bMinZ + 2, BlockId.STORE_SHELF)
                setClipped(midX, 1, bMinZ + 2, BlockId.STORE_SHELF)
                setClipped(bMaxX - 2, 1, bMinZ + 2, BlockId.SUPPLY_CRATE)
            }
            UrbanDistrict.SOCIAL -> {
                // Open community park square with benches, perimeter fence & central pavilion crate
                for (wx in lotMinX..lotMaxX) {
                    setClipped(wx, 0, midZ, BlockId.SIDEWALK)
                    if (abs(wx - midX) > 2) {
                        setClipped(wx, 1, lotMinZ, BlockId.CHAINLINK_FENCE)
                        setClipped(wx, 1, lotMaxZ, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (wz in lotMinZ..lotMaxZ) {
                    setClipped(midX, 0, wz, BlockId.SIDEWALK)
                }
                setClipped(midX - 3, 1, midZ - 2, BlockId.PARK_BENCH)
                setClipped(midX + 3, 1, midZ - 2, BlockId.PARK_BENCH)
                setClipped(midX - 3, 1, midZ + 2, BlockId.PARK_BENCH)
                setClipped(midX + 3, 1, midZ + 2, BlockId.PARK_BENCH)
                setClipped(midX, 1, midZ, BlockId.SUPPLY_CRATE)
                // Corner brick pillars
                for (py in 1..3) {
                    setClipped(midX - 2, py, midZ - 2, BlockId.URBAN_BRICK)
                    setClipped(midX + 2, py, midZ - 2, BlockId.URBAN_BRICK)
                }
            }
            UrbanDistrict.DERELICT -> {
                // Partially collapsed cinder/steel ruins, rubble piles, barricade cover & salvage crate
                for (wz in (lotMinZ + 1) until lotMaxZ) {
                    for (wx in (lotMinX + 1) until lotMaxX) {
                        val edge = wx == lotMinX + 1 || wx == lotMaxX - 1 || wz == lotMinZ + 1 || wz == lotMaxZ - 1
                        val r = hash01(worldSeed, wx, wz, 53)
                        if (edge && r > 0.35f) {
                            val h = if (r > 0.78f) 3 else if (r > 0.55f) 2 else 1
                            val mat = when {
                                r > 0.8f -> BlockId.CORRUGATED_STEEL
                                r > 0.52f -> BlockId.CINDER_BLOCK
                                else -> BlockId.RUBBLE
                            }
                            for (wy in 1..h) setClipped(wx, wy, wz, mat)
                        } else if (!edge && r > 0.88f) {
                            setClipped(wx, 1, wz, BlockId.RUBBLE)
                        } else if (!edge && r < 0.06f) {
                            setClipped(wx, 1, wz, BlockId.PLYWOOD_BARRICADE)
                        }
                    }
                }
                setClipped(midX, 1, midZ, BlockId.SUPPLY_CRATE)
                setClipped(midX + 2, 1, midZ - 1, BlockId.TOOL_BIN)
            }
        }
    }

    private fun buildRoom(
        put: (Int, Int, Int, Byte) -> Unit,
        minX: Int,
        maxX: Int,
        minZ: Int,
        maxZ: Int,
        height: Int,
        wallBlock: Byte,
        innerWallBlock: Byte,
        floorBlock: Byte,
        windowBlock: Byte,
        roofBlock: Byte,
        doorSide: Int,
    ) {
        val midX = (minX + maxX) / 2
        val midZ = (minZ + maxZ) / 2
        for (wz in minZ..maxZ) {
            for (wx in minX..maxX) {
                put(wx, 0, wz, floorBlock)
                val onWallX = wx == minX || wx == maxX
                val onWallZ = wz == minZ || wz == maxZ
                val onCorner = onWallX && onWallZ
                val isDoor = (doorSide == 0 && wz == maxZ && wx in (midX - 1)..midX) ||
                    (doorSide == 1 && wz == minZ && wx in (midX - 1)..midX)
                if (onWallX || onWallZ) {
                    for (wy in 1..height) {
                        if (isDoor && wy in 1..2) {
                            put(wx, wy, wz, BlockId.AIR)
                        } else if (!onCorner && wy == 2 && ((wx == midX && !onWallX) || (wz == midZ && !onWallZ) || abs(wx - midX) == 3)) {
                            put(wx, wy, wz, windowBlock)
                        } else {
                            val b = if (wy == 1 || onCorner) wallBlock else innerWallBlock
                            put(wx, wy, wz, b)
                        }
                    }
                }
                // Partial broken skylight roof for readable interior lighting
                val skipRoof = abs(wx - midX) <= 1 && abs(wz - midZ) <= 1
                if (!skipRoof) {
                    put(wx, height + 1, wz, roofBlock)
                }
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
