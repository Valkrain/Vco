package com.example.game.core

import kotlin.math.abs

/**
 * Deterministic, order-independent urban building archetype library for CDDA mode.
 * Every 28x28 lot hashes (worldSeed, cellX, cellZ) to pick an archetype, 0/90/180/270° rotation,
 * footprint padding, material palette, roof style, and partitioned interior loot layout.
 */
object CddaBuildingVariants {

    /** Helper mapping normalized rotated lot coords (u in 0..w-1, v in 0..d-1) onto clipped world coords. */
    internal class LotCanvas(
        val lotMinX: Int,
        val lotMaxX: Int,
        val lotMinZ: Int,
        val lotMaxZ: Int,
        val rotation: Int,
        private val clipPut: (Int, Int, Int, Byte) -> Unit,
    ) {
        val sizeU: Int = if (rotation % 2 == 0) (lotMaxX - lotMinX + 1) else (lotMaxZ - lotMinZ + 1)
        val sizeV: Int = if (rotation % 2 == 0) (lotMaxZ - lotMinZ + 1) else (lotMaxX - lotMinX + 1)

        fun worldX(u: Int, v: Int): Int = when (rotation and 3) {
            0 -> lotMinX + u
            1 -> lotMaxX - v
            2 -> lotMaxX - u
            else -> lotMinX + v
        }

        fun worldZ(u: Int, v: Int): Int = when (rotation and 3) {
            0 -> lotMinZ + v
            1 -> lotMinZ + u
            2 -> lotMaxZ - v
            else -> lotMaxZ - u
        }

        fun put(u: Int, y: Int, v: Int, id: Byte) {
            if (u !in 0 until sizeU || v !in 0 until sizeV) return
            clipPut(worldX(u, v), y, worldZ(u, v), id)
        }

        fun fillRect(u0: Int, u1: Int, y: Int, v0: Int, v1: Int, id: Byte) {
            for (v in v0..v1) for (u in u0..u1) put(u, y, v, id)
        }

        fun room(
            u0: Int,
            u1: Int,
            v0: Int,
            v1: Int,
            height: Int,
            outerWall: Byte,
            innerWall: Byte,
            floor: Byte,
            window: Byte,
            roof: Byte,
            doorU: Int = (u0 + u1) / 2,
            doorWidth: Int = 2,
            doorOnSouth: Boolean = true,
            doorOnNorth: Boolean = false,
            skylight: Boolean = true,
            openFront: Boolean = false,
        ) {
            val midU = (u0 + u1) / 2
            val midV = (v0 + v1) / 2
            for (v in v0..v1) {
                for (u in u0..u1) {
                    put(u, 0, v, floor)
                    val onU = u == u0 || u == u1
                    val onV = v == v0 || v == v1
                    val corner = onU && onV
                    val inDoorSpan = u in doorU until (doorU + doorWidth)
                    val isSouthDoor = doorOnSouth && v == v1 && inDoorSpan
                    val isNorthDoor = doorOnNorth && v == v0 && inDoorSpan
                    val isOpenBay = openFront && v == v1 && u in (u0 + 2)..(u1 - 2)
                    if (onU || onV) {
                        for (y in 1..height) {
                            when {
                                (isSouthDoor || isNorthDoor) && y in 1..2 -> put(u, y, v, BlockId.AIR)
                                isOpenBay && y in 1..(height - 1) -> put(u, y, v, BlockId.AIR)
                                !corner && y == 2 && ((u == midU && !onU) || (v == midV && !onV) || abs(u - midU) == 3) ->
                                    put(u, y, v, window)
                                else -> put(u, y, v, if (y == 1 || corner) outerWall else innerWall)
                            }
                        }
                    }
                    val skipRoof = skylight && abs(u - midU) <= 1 && abs(v - midV) <= 1
                    if (!skipRoof && roof != BlockId.AIR) put(u, height + 1, v, roof)
                }
            }
        }

        /** Adds a stepped pitched gable roof running along the U axis with triangular gable end walls. */
        fun gabledRoof(
            u0: Int,
            u1: Int,
            v0: Int,
            v1: Int,
            baseY: Int,
            roofMat: Byte,
            gableMat: Byte,
        ) {
            val midV = (v0 + v1) / 2
            val halfSpan = (v1 - midV).coerceAtLeast(1)
            for (v in v0..v1) {
                val distFromRidge = abs(v - midV)
                val rise = (halfSpan - distFromRidge).coerceAtLeast(0).coerceAtMost(4)
                for (u in u0..u1) {
                    val isEnd = u == u0 || u == u1
                    put(u, baseY + rise, v, roofMat)
                    if (isEnd && rise > 0) {
                        for (y in baseY until (baseY + rise)) {
                            put(u, y, v, gableMat)
                        }
                    }
                }
            }
        }

        /** Adds a multi-story floor slab with an interior stair gap so upper levels stay navigable. */
        fun floorSlab(u0: Int, u1: Int, v0: Int, v1: Int, y: Int, mat: Byte, stairU: Int, stairV: Int) {
            for (v in v0..v1) {
                for (u in u0..u1) {
                    if (u in stairU..(stairU + 1) && v in stairV..(stairV + 1)) continue
                    put(u, y, v, mat)
                }
            }
        }

        /** Adds a hollow brick/steel factory smokestack rising cleanly to [topY]. */
        fun smokestack(u0: Int, v0: Int, baseY: Int, topY: Int, mat: Byte, trimMat: Byte) {
            for (y in baseY..topY) {
                val m = if (y == topY || y == topY - 2) trimMat else mat
                put(u0, y, v0, m)
                put(u0 + 1, y, v0, m)
                put(u0, y, v0 + 1, m)
                put(u0 + 1, y, v0 + 1, m)
            }
        }

        /** Adds angled industrial sawtooth skylight roof bays running along V. */
        fun sawtoothRoof(u0: Int, u1: Int, v0: Int, v1: Int, baseY: Int, roofMat: Byte, glassMat: Byte) {
            for (v in v0..v1) {
                val phase = (v - v0) % 5
                val y = baseY + (if (phase <= 3) phase else 0)
                for (u in u0..u1) {
                    put(u, y, v, roofMat)
                    if ((u == u0 || u == u1) && y > baseY) {
                        for (sy in baseY until y) put(u, sy, v, roofMat)
                    }
                    if (phase == 3 && v + 1 <= v1) {
                        put(u, baseY + 1, v + 1, glassMat)
                        put(u, baseY + 2, v + 1, glassMat)
                        put(u, baseY + 3, v + 1, roofMat)
                    }
                }
            }
        }
    }

    /** Deterministic variant index (exposed for unit tests proving non-cookie-cutter generation). */
    fun archetypeFor(worldSeed: Long, district: UrbanDistrict, cellX: Int, cellZ: Int): Int {
        val count = when (district) {
            UrbanDistrict.RESIDENTIAL -> 4
            UrbanDistrict.COMMERCIAL -> 4
            UrbanDistrict.INDUSTRIAL -> 4
            UrbanDistrict.SOCIAL -> 3
            UrbanDistrict.DERELICT -> 3
            else -> CddaRuralWildBiomeBuilder.variantCountFor(district).coerceAtLeast(3)
        }
        return positiveHash(worldSeed, cellX, cellZ, 101 + district.ordinal * 17) % count
    }

    /** Deterministic 0..3 quarter-turn rotation for a lot. */
    fun rotationFor(worldSeed: Long, cellX: Int, cellZ: Int): Int =
        positiveHash(worldSeed, cellX, cellZ, 211) and 3

    fun stampLot(
        worldSeed: Long,
        district: UrbanDistrict,
        cellX: Int,
        cellZ: Int,
        lotMinX: Int,
        lotMaxX: Int,
        lotMinZ: Int,
        lotMaxZ: Int,
        clipPut: (Int, Int, Int, Byte) -> Unit,
    ) {
        val rot = rotationFor(worldSeed, cellX, cellZ)
        val variant = archetypeFor(worldSeed, district, cellX, cellZ)
        val canvas = LotCanvas(lotMinX, lotMaxX, lotMinZ, lotMaxZ, rot, clipPut)
        val rMat = positiveHash(worldSeed, cellX, cellZ, 307)
        val rDet = positiveHash(worldSeed, cellX, cellZ, 419)

        when (district) {
            UrbanDistrict.RESIDENTIAL -> stampResidential(canvas, variant, rMat, rDet)
            UrbanDistrict.COMMERCIAL -> stampCommercial(canvas, variant, rMat, rDet)
            UrbanDistrict.INDUSTRIAL -> stampIndustrial(canvas, variant, rMat, rDet)
            UrbanDistrict.SOCIAL -> stampSocial(canvas, variant, rMat, rDet)
            UrbanDistrict.DERELICT -> stampDerelict(canvas, variant, rMat, rDet)
            else -> CddaRuralWildBiomeBuilder.stampLot(district, canvas, variant, rDet)
        }
    }

    /**
     * Stamps world-aligned Overmap Special surface structures whose entry doorways, stairwells,
     * and shafts align cleanly with [CddaSubsurfaceGenerator].
     */
    fun stampSpecialStructure(
        worldSeed: Long,
        tile: OvermapTile,
        lotMinX: Int,
        lotMaxX: Int,
        lotMinZ: Int,
        lotMaxZ: Int,
        clipPut: (Int, Int, Int, Byte) -> Unit,
    ) {
        val c = LotCanvas(lotMinX, lotMaxX, lotMinZ, lotMaxZ, rotation = 0, clipPut = clipPut)
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2
        val (shaftWx, shaftWz) = CddaSubsurfaceGenerator.lotShaftPos(tile.omX, tile.omZ)
        val shaftU = shaftWx - lotMinX
        val shaftV = shaftWz - lotMinZ

        when (tile.special) {
            OvermapSpecialKind.APARTMENT_TOWER -> {
                val floors = tile.surfaceFloors.coerceIn(4, 6)
                val floorHeight = 4
                val topY = floors * floorHeight
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                val u0 = 1
                val u1 = w - 2
                val v0 = 1
                val v1 = d - 2
                val stairU = u1 - 2
                val stairV = v0 + 2
                c.room(
                    u0, u1, v0, v1,
                    height = topY,
                    outerWall = BlockId.URBAN_BRICK,
                    innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.INDUSTRIAL_FLOOR,
                    window = BlockId.AIR,
                    roof = BlockId.CINDER_BLOCK,
                    doorU = midU - 1,
                    doorWidth = 2,
                    skylight = false,
                )
                for (u in 0 until w) {
                    c.put(u, 3, d - 1, BlockId.COMMERCIAL_AWNING)
                    c.put(u, topY + 2, v0, BlockId.CINDER_BLOCK)
                    c.put(u, topY + 2, v1, BlockId.CINDER_BLOCK)
                }
                for (f in 0 until floors) {
                    val fy = f * floorHeight
                    if (f > 0) {
                        c.floorSlab(u0 + 1, u1 - 1, v0 + 1, v1 - 1, y = fy, mat = BlockId.CINDER_BLOCK, stairU = stairU, stairV = stairV)
                    }
                    // Ribbon windows on every floor
                    val wy = fy + 2
                    for (u in (u0 + 2)..(u1 - 2) step 2) {
                        c.put(u, wy, v0, BlockId.CRACKED_GLASS)
                        c.put(u, wy, v1, BlockId.CRACKED_GLASS)
                    }
                    for (v in (v0 + 2)..(v1 - 2) step 2) {
                        c.put(u0, wy, v, BlockId.CRACKED_GLASS)
                        c.put(u1, wy, v, BlockId.CRACKED_GLASS)
                    }
                    // Ceiling lights + per-floor loot containers
                    c.put(midU, fy + floorHeight - 1, midV, BlockId.LAB_FLUORESCENT)
                    c.put(u0 + 2, fy + 1, v1 - 2, if (f % 2 == 0) BlockId.METAL_LOCKER else BlockId.SUPPLY_CRATE)
                    c.put(u1 - 2, fy + 1, v1 - 2, if (f >= floors - 1) BlockId.SECURITY_SAFE else BlockId.STORE_SHELF)
                }
                // Roof access ladder shaft + hatch
                for (y in 1..(topY + 1)) {
                    c.put(stairU, y, stairV, BlockId.LADDER)
                }
                c.put(stairU, topY + 1, stairV, BlockId.AIR)
                c.put(midU, topY + 2, midV, BlockId.SUPPLY_CRATE)
                c.put(midU + 1, topY + 2, midV, BlockId.EMERGENCY_LIGHT_RED)
            }

            OvermapSpecialKind.HOSPITAL -> {
                val floors = 4
                val floorHeight = 4
                val topY = floors * floorHeight
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                val u0 = 1
                val u1 = w - 2
                val v0 = 1
                val v1 = d - 2
                val stairU = u1 - 2
                val stairV = v0 + 2
                c.room(
                    u0, u1, v0, v1,
                    height = topY,
                    outerWall = BlockId.DRYWALL,
                    innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.INDUSTRIAL_FLOOR,
                    window = BlockId.AIR,
                    roof = BlockId.CINDER_BLOCK,
                    doorU = midU - 1,
                    doorWidth = 3,
                    doorOnNorth = true,
                    skylight = false,
                )
                for (u in (midU - 2)..(midU + 2)) {
                    c.put(u, 4, d - 1, BlockId.COMMERCIAL_AWNING)
                }
                for (f in 0 until floors) {
                    val fy = f * floorHeight
                    if (f > 0) {
                        c.floorSlab(u0 + 1, u1 - 1, v0 + 1, v1 - 1, y = fy, mat = BlockId.CINDER_BLOCK, stairU = stairU, stairV = stairV)
                    }
                    for (u in (u0 + 2)..(u1 - 2) step 2) {
                        c.put(u, fy + 2, v0, BlockId.CRACKED_GLASS)
                        c.put(u, fy + 2, v1, BlockId.CRACKED_GLASS)
                    }
                    c.put(midU - 2, fy + floorHeight - 1, midV, BlockId.LAB_FLUORESCENT)
                    c.put(midU + 2, fy + floorHeight - 1, midV, BlockId.LAB_FLUORESCENT)
                    c.put(u0 + 2, fy + 1, v0 + 2, BlockId.CANVAS_COT)
                    c.put(u0 + 2, fy + 1, v1 - 2, BlockId.STORE_SHELF)
                    c.put(u1 - 3, fy + 1, v1 - 2, BlockId.METAL_LOCKER)
                    c.put(midU, fy + 1, midV, BlockId.COMPUTER_TERMINAL)
                }
                for (y in 1..(topY + 1)) {
                    c.put(stairU, y, stairV, BlockId.LADDER)
                }
                c.put(stairU, topY + 1, stairV, BlockId.AIR)
                // Rooftop helipad marker & emergency beacon
                c.fillRect(midU - 2, midU + 2, topY + 2, midV - 2, midV + 2, BlockId.ASPHALT)
                c.put(midU, topY + 2, midV, BlockId.EMERGENCY_LIGHT_RED)
                c.put(midU - 2, topY + 2, midV - 2, BlockId.SUPPLY_CRATE)
            }

            OvermapSpecialKind.RADIO_TOWER -> {
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                // Fenced perimeter compound + brick control shack
                for (u in 0 until w) {
                    if (abs(u - midU) > 1) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, d - 1, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (v in 0 until d) {
                    c.put(0, 1, v, BlockId.CHAINLINK_FENCE)
                    c.put(w - 1, 1, v, BlockId.CHAINLINK_FENCE)
                }
                c.room(
                    1, 5, 1, 5,
                    height = 4,
                    outerWall = BlockId.CINDER_BLOCK,
                    innerWall = BlockId.CORRUGATED_STEEL,
                    floor = BlockId.INDUSTRIAL_FLOOR,
                    window = BlockId.CRACKED_GLASS,
                    roof = BlockId.SCRAP_PANEL,
                    doorU = 3,
                    doorWidth = 1,
                    skylight = false,
                )
                c.put(2, 1, 2, BlockId.COMPUTER_TERMINAL)
                c.put(4, 1, 2, BlockId.SUPPLY_CRATE)
                c.put(2, 1, 4, BlockId.TOOL_BIN)

                // Tall 32-block steel lattice tower + climbable ladder up to elevated scouting platform
                val towerHeight = 32
                for (y in 1..towerHeight) {
                    val spread = if (y < 14) 2 else 1
                    c.put(midU - spread, y, midV - spread, BlockId.REINFORCED_FRAME)
                    c.put(midU + spread, y, midV - spread, BlockId.REINFORCED_FRAME)
                    c.put(midU - spread, y, midV + spread, BlockId.REINFORCED_FRAME)
                    c.put(midU + spread, y, midV + spread, BlockId.REINFORCED_FRAME)
                    if (y % 4 == 0) {
                        for (o in -spread..spread) {
                            c.put(midU + o, y, midV - spread, BlockId.CORRUGATED_STEEL)
                            c.put(midU + o, y, midV + spread, BlockId.CORRUGATED_STEEL)
                            c.put(midU - spread, y, midV + o, BlockId.CORRUGATED_STEEL)
                            c.put(midU + spread, y, midV + o, BlockId.CORRUGATED_STEEL)
                        }
                    }
                    c.put(midU, y, midV, BlockId.LADDER)
                }
                // Observation platform at Y = 31 + Spire beacon to Y = 36
                c.fillRect(midU - 2, midU + 2, 30, midV - 2, midV + 2, BlockId.METAL_GRATE)
                c.put(midU, 30, midV, BlockId.LADDER)
                c.put(midU - 2, 31, midV - 2, BlockId.COMPUTER_TERMINAL)
                c.put(midU + 2, 31, midV - 2, BlockId.SUPPLY_CRATE)
                for (y in 32..36) c.put(midU + 1, y, midV + 1, BlockId.CORRUGATED_STEEL)
                c.put(midU + 1, 37, midV + 1, BlockId.EMERGENCY_LIGHT_RED)
            }

            OvermapSpecialKind.SUBWAY_STATION -> {
                // Paved transit plaza surrounding the northwest stairwell opening (u=0, v=0..14)
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                // Shelter pavilion awning around stairwell (u = 0..5, v = 0..7)
                c.fillRect(0, 5, 4, 0, 7, BlockId.SCRAP_PANEL)
                for (y in 1..3) {
                    c.put(5, y, 0, BlockId.CINDER_BLOCK)
                    c.put(5, y, 7, BlockId.CINDER_BLOCK)
                    c.put(2, y, 7, BlockId.CINDER_BLOCK)
                }
                c.put(3, 3, 2, BlockId.LAB_FLUORESCENT)
                c.put(3, 3, 5, BlockId.LAB_FLUORESCENT)
                // Subway transit sign pylon & ticket kiosk across plaza
                for (y in 1..4) c.put(1, y, 1, BlockId.CINDER_BLOCK)
                c.put(1, 5, 1, BlockId.EMERGENCY_LIGHT_RED)
                c.put(w - 3, 1, 3, BlockId.PARK_BENCH)
                c.put(w - 3, 1, 6, BlockId.PARK_BENCH)
                c.room(
                    w - 6, w - 2, 8, d - 2,
                    height = 4,
                    outerWall = BlockId.URBAN_BRICK,
                    innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.SIDEWALK,
                    window = BlockId.CRACKED_GLASS,
                    roof = BlockId.COMMERCIAL_AWNING,
                    doorU = w - 4,
                    doorWidth = 1,
                    doorOnNorth = true,
                    doorOnSouth = false,
                    skylight = false,
                )
                c.put(w - 4, 1, d - 4, BlockId.COMPUTER_TERMINAL)
                c.put(w - 3, 1, d - 4, BlockId.SUPPLY_CRATE)
            }

            OvermapSpecialKind.MILITARY_BUNKER -> {
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.COARSE_DIRT)
                // Barbed chainlink perimeter + sandbag checkpoints
                for (u in 0 until w) {
                    if (abs(u - midU) > 2) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, d - 1, BlockId.CHAINLINK_FENCE)
                    } else {
                        c.put(u, 1, 1, BlockId.SANDBAG_WALL)
                        c.put(u, 1, d - 2, BlockId.SANDBAG_WALL)
                    }
                }
                for (v in 0 until d) {
                    c.put(0, 1, v, BlockId.CHAINLINK_FENCE)
                    c.put(w - 1, 1, v, BlockId.CHAINLINK_FENCE)
                }
                // Reinforced surface pillbox directly enclosing shaft (shaftU, shaftV) = (2, 2)
                c.room(
                    1, 7, 1, 7,
                    height = 4,
                    outerWall = BlockId.REINFORCED_FRAME,
                    innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.INDUSTRIAL_FLOOR,
                    window = BlockId.CRACKED_GLASS,
                    roof = BlockId.REINFORCED_FRAME,
                    doorU = 4,
                    doorWidth = 1,
                    skylight = false,
                )
                c.put(4, 1, 7, BlockId.BUNKER_DOOR)
                c.put(4, 2, 7, BlockId.AIR)
                c.put(5, 3, 5, BlockId.EMERGENCY_LIGHT_RED)
                c.put(6, 1, 2, BlockId.TOOL_BIN)
                c.put(6, 1, 5, BlockId.SUPPLY_CRATE)
                c.put(shaftU, 1, shaftV + 1, BlockId.AIR)
                c.put(midU + 2, 1, midV, BlockId.SUPPLY_CRATE)
                c.put(midU + 3, 1, midV, BlockId.SANDBAG_WALL)
            }

            OvermapSpecialKind.SCIENCE_LAB -> {
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                // Clean fenced lab surface lobby enclosing shaft (shaftU, shaftV) = (2, 2)
                c.room(
                    1, w - 3, 1, d - 3,
                    height = 5,
                    outerWall = BlockId.CINDER_BLOCK,
                    innerWall = BlockId.REINFORCED_FRAME,
                    floor = BlockId.INDUSTRIAL_FLOOR,
                    window = BlockId.CRACKED_GLASS,
                    roof = BlockId.CINDER_BLOCK,
                    doorU = midU,
                    doorWidth = 2,
                    skylight = false,
                )
                c.put(midU, 1, d - 3, BlockId.BUNKER_DOOR)
                c.put(midU, 2, d - 3, BlockId.AIR)
                c.put(midU, 4, midV, BlockId.LAB_FLUORESCENT)
                c.put(shaftU + 2, 4, shaftV + 2, BlockId.LAB_FLUORESCENT)
                c.put(w - 5, 1, 3, BlockId.COMPUTER_TERMINAL)
                c.put(w - 4, 1, 3, BlockId.METAL_LOCKER)
                c.put(w - 5, 1, d - 5, BlockId.SUPPLY_CRATE)
                c.put(shaftU, 1, shaftV + 1, BlockId.AIR)
                // Rooftop cooling condensers
                c.fillRect(midU - 1, midU + 2, 7, 3, 5, BlockId.CORRUGATED_STEEL)
                c.put(midU, 7, 3, BlockId.EMERGENCY_LIGHT_RED)
            }

            else -> stampLot(
                worldSeed = worldSeed,
                district = tile.district,
                cellX = tile.omX,
                cellZ = tile.omZ,
                lotMinX = lotMinX,
                lotMaxX = lotMaxX,
                lotMinZ = lotMinZ,
                lotMaxZ = lotMaxZ,
                clipPut = clipPut,
            )
        }
    }

    private fun stampResidential(c: LotCanvas, variant: Int, rMat: Int, rDet: Int) {
        val outer = when (rMat % 3) {
            0 -> BlockId.URBAN_BRICK
            1 -> BlockId.DRYWALL
            else -> BlockId.CINDER_BLOCK
        }
        val inner = if ((rMat ushr 2) % 2 == 0) BlockId.DRYWALL else BlockId.URBAN_BRICK
        val roof = when ((rMat ushr 3) % 3) {
            0 -> BlockId.URBAN_BRICK
            1 -> BlockId.CINDER_BLOCK
            else -> BlockId.PLYWOOD_BARRICADE
        }
        val floor = BlockId.INDUSTRIAL_FLOOR
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // Two-Story Family House with pitched gabled roof, brick chimney, front porch & fenced lawn
                val u0 = 1
                val u1 = w - 2
                val v0 = 2
                val v1 = d - 4
                val doorU = (u0 + 2) + (rDet % (u1 - u0 - 5).coerceAtLeast(1))
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                c.room(u0, u1, v0, v1, height = 7, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = BlockId.AIR, doorU = doorU, doorWidth = 2, skylight = false)
                // Upper floor windows
                for (u in (u0 + 2)..(u1 - 2) step 3) {
                    c.put(u, 5, v0, BlockId.CRACKED_GLASS)
                    c.put(u, 5, v1, BlockId.CRACKED_GLASS)
                    c.put(u, 6, v0, BlockId.CRACKED_GLASS)
                    c.put(u, 6, v1, BlockId.CRACKED_GLASS)
                }
                c.floorSlab(u0 + 1, u1 - 1, v0 + 1, v1 - 1, y = 4, mat = BlockId.PLYWOOD_BARRICADE, stairU = u1 - 3, stairV = v0 + 1)
                c.gabledRoof(u0, u1, v0, v1, baseY = 8, roofMat = roof, gableMat = outer)
                // Brick chimney
                for (y in 8..13) c.put(u0 + 2, y, v0 + 2, BlockId.URBAN_BRICK)
                // Front walkway, porch overhang & yard fence
                c.fillRect(doorU - 1, doorU + 2, 0, v1 + 1, d - 1, BlockId.SIDEWALK)
                c.fillRect(doorU - 1, doorU + 2, 3, v1 + 1, v1 + 2, BlockId.PLYWOOD_BARRICADE)
                c.put(doorU - 1, 1, v1 + 2, BlockId.CINDER_BLOCK)
                c.put(doorU + 2, 1, v1 + 2, BlockId.CINDER_BLOCK)
                c.put(doorU - 1, 2, v1 + 2, BlockId.CINDER_BLOCK)
                c.put(doorU + 2, 2, v1 + 2, BlockId.CINDER_BLOCK)
                for (u in 0 until w) {
                    if (u !in (doorU - 1)..(doorU + 2)) c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                    c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                }
                // Ground & upper room loot
                c.put(u0 + 1, 1, v0 + 1, BlockId.SUPPLY_CRATE)
                c.put(u1 - 1, 1, v0 + 1, BlockId.METAL_LOCKER)
                // Ground-floor bathroom plumbing fixtures
                c.put(u1 - 1, 1, v1 - 1, BlockId.TOILET)
                c.put(u1 - 2, 1, v1 - 1, BlockId.SINK)
                c.put(u0 + 1, 5, v0 + 1, BlockId.METAL_LOCKER)
                c.put(u0 + 2, 5, v1 - 2, BlockId.SUPPLY_CRATE)
            }
            1 -> {
                // Suburban Twin Houses: two separate gabled homes side-by-side along the street
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                val wOuter1 = BlockId.URBAN_BRICK
                val wOuter2 = if (rDet % 2 == 0) BlockId.DRYWALL else BlockId.CINDER_BLOCK
                // West house
                c.room(0, midU - 1, 2, d - 3, height = 4, outerWall = wOuter1, innerWall = BlockId.DRYWALL,
                    floor = floor, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = 2, doorWidth = 2, skylight = false)
                c.gabledRoof(0, midU - 1, 2, d - 3, baseY = 5, roofMat = BlockId.CINDER_BLOCK, gableMat = wOuter1)
                c.fillRect(2, 3, 0, d - 2, d - 1, BlockId.SIDEWALK)
                c.put(1, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(2, 1, 3, BlockId.METAL_LOCKER)
                // East house (slightly taller for skyline variety)
                c.room(midU + 1, w - 1, 1, d - 3, height = 6, outerWall = wOuter2, innerWall = BlockId.DRYWALL,
                    floor = floor, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = midU + 3, doorWidth = 2, skylight = false)
                c.floorSlab(midU + 2, w - 2, 2, d - 4, y = 4, mat = BlockId.PLYWOOD_BARRICADE, stairU = w - 4, stairV = 2)
                c.gabledRoof(midU + 1, w - 1, 1, d - 3, baseY = 7, roofMat = BlockId.URBAN_BRICK, gableMat = wOuter2)
                c.fillRect(midU + 3, midU + 4, 0, d - 2, d - 1, BlockId.SIDEWALK)
                c.put(midU + 2, 1, 2, BlockId.STORE_SHELF)
                c.put(w - 2, 5, 2, BlockId.SUPPLY_CRATE)
                // Rear shared yard fence
                for (u in 0 until w) c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
            }
            2 -> {
                // Two-Story Corner Townhouse (L-shape) with pitched roofs & porch
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                val u1 = (w * 2) / 3
                c.room(1, u1, 1, d - 3, height = 6, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = BlockId.AIR, doorU = 3, doorWidth = 2, skylight = false)
                c.floorSlab(2, u1 - 1, 2, d - 4, y = 4, mat = BlockId.PLYWOOD_BARRICADE, stairU = 2, stairV = 2)
                c.gabledRoof(1, u1, 1, d - 3, baseY = 7, roofMat = roof, gableMat = outer)
                // Side wing garage / sunroom
                c.room(u1, w - 2, midV - 1, d - 3, height = 4, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = BlockId.AIR, doorU = u1 + 1, doorWidth = 2, skylight = false)
                c.gabledRoof(u1, w - 2, midV - 1, d - 3, baseY = 5, roofMat = roof, gableMat = outer)
                for (y in 1..2) c.put(u1, y, midV + 2, BlockId.AIR)
                c.fillRect(3, 4, 0, d - 2, d - 1, BlockId.SIDEWALK)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(2, 1, 3, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
            }
            else -> {
                // Fortified Two-Story Compound: walled residential yard + 2-story survivor house & watch roof
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                for (u in 0 until w) {
                    if (abs(u - midU) > 1) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, d - 1, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (v in 0 until d) {
                    c.put(0, 1, v, BlockId.CHAINLINK_FENCE)
                    c.put(w - 1, 1, v, BlockId.CHAINLINK_FENCE)
                }
                c.room(2, w - 3, 2, d - 3, height = 6, outerWall = BlockId.CINDER_BLOCK, innerWall = outer,
                    floor = floor, window = BlockId.PLYWOOD_BARRICADE, roof = BlockId.SCRAP_PANEL,
                    doorU = midU, doorWidth = 2, skylight = false)
                c.floorSlab(3, w - 4, 3, d - 4, y = 4, mat = BlockId.PLYWOOD_BARRICADE, stairU = 3, stairV = 3)
                c.gabledRoof(2, w - 3, 2, d - 3, baseY = 7, roofMat = BlockId.SCRAP_PANEL, gableMat = BlockId.CINDER_BLOCK)
                c.put(3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 4, 1, 3, BlockId.METAL_LOCKER)
                c.put(midU - 2, 1, d - 2, BlockId.TOOL_BIN)
            }
        }
    }

    private fun stampCommercial(c: LotCanvas, variant: Int, rMat: Int, rDet: Int) {
        val outer = when (rMat % 3) {
            0 -> BlockId.URBAN_BRICK
            1 -> BlockId.CINDER_BLOCK
            else -> BlockId.DRYWALL
        }
        val inner = if ((rMat ushr 2) % 2 == 0) BlockId.DRYWALL else BlockId.CINDER_BLOCK
        val roof = BlockId.CINDER_BLOCK
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // Continuous 3-Shop Roadside Strip Mall flush to the sidewalk with awnings & display glass
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                val s1End = w / 3
                val s2End = (w * 2) / 3
                c.room(0, s1End, 1, d - 2, height = 5, outerWall = BlockId.URBAN_BRICK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = 2, doorWidth = 2, skylight = false)
                c.room(s1End, s2End, 1, d - 2, height = 5, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = s1End + 2, doorWidth = 2, skylight = false)
                c.room(s2End, w - 1, 1, d - 2, height = 5, outerWall = BlockId.DRYWALL, innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = s2End + 2, doorWidth = 2, skylight = false)
                // Continuous storefront awning overhanging the road edge + front display glass windows
                for (u in 0 until w) {
                    c.put(u, 3, d - 1, BlockId.COMMERCIAL_AWNING)
                    c.put(u, 6, d - 2, BlockId.CINDER_BLOCK) // parapet facade lip
                }
                for (winU in listOf(1, 4, s1End + 1, s1End + 4, s2End + 1, s2End + 4)) {
                    if (winU in 1 until (w - 1) && winU != s1End && winU != s2End) {
                        c.put(winU, 1, d - 2, BlockId.CRACKED_GLASS)
                        c.put(winU, 2, d - 2, BlockId.CRACKED_GLASS)
                    }
                }
                // Interior shop shelves & stockroom crates
                c.put(1, 1, 3, BlockId.STORE_SHELF)
                c.put(1, 1, 5, BlockId.SUPPLY_CRATE)
                c.put(s1End + 1, 1, 3, BlockId.STORE_SHELF)
                c.put(s1End + 2, 1, 3, BlockId.METAL_LOCKER)
                c.put(s2End + 1, 1, 3, BlockId.TOOL_BIN)
                c.put(w - 2, 1, 3, BlockId.SUPPLY_CRATE)
                // Shop restroom & roadside fuel pump/barrel
                c.put(s1End - 1, 1, 2, BlockId.TOILET)
                c.put(s1End - 2, 1, 2, BlockId.SINK)
                if (rDet % 2 == 0) {
                    c.put(w - 2, 1, d - 1, BlockId.GAS_PUMP)
                    c.put(1, 1, d - 1, BlockId.FUEL_BARREL)
                }
                // Rooftop HVAC box
                c.fillRect(midU - 1, midU + 1, 7, 3, 5, BlockId.CORRUGATED_STEEL)
            }
            1 -> {
                // Two-Story Corner Store + Apartments Above with bright awning & glass bay
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                c.room(0, w - 1, 1, d - 2, height = 8, outerWall = outer, innerWall = inner,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 1, doorWidth = 2, skylight = false)
                for (u in 0 until w) {
                    c.put(u, 3, d - 1, BlockId.COMMERCIAL_AWNING)
                    c.put(u, 10, d - 2, outer) // roof parapet
                    c.put(u, 10, 1, outer)
                }
                // Ground floor storefront display glass + 2nd floor apartment windows
                for (u in 2..(w - 3) step 2) {
                    if (u !in (midU - 1)..midU) {
                        c.put(u, 1, d - 2, BlockId.CRACKED_GLASS)
                        c.put(u, 2, d - 2, BlockId.CRACKED_GLASS)
                    }
                    c.put(u, 6, d - 2, BlockId.CRACKED_GLASS)
                    c.put(u, 7, d - 2, BlockId.CRACKED_GLASS)
                    c.put(u, 6, 1, BlockId.CRACKED_GLASS)
                }
                c.floorSlab(1, w - 2, 2, d - 3, y = 4, mat = BlockId.CINDER_BLOCK, stairU = w - 3, stairV = 2)
                c.put(2, 1, 3, BlockId.STORE_SHELF)
                c.put(3, 1, 3, BlockId.STORE_SHELF)
                c.put(w - 4, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(2, 5, 3, BlockId.METAL_LOCKER)
                c.put(w - 4, 5, 3, BlockId.SUPPLY_CRATE)
            }
            2 -> {
                // Mid-Rise Office Building (3 floors, ribbon windows, roof parapet & HVAC penthouse)
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                c.room(1, w - 2, 1, d - 2, height = 10, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = BlockId.CINDER_BLOCK,
                    doorU = midU - 1, doorWidth = 2, skylight = false)
                // Multi-floor glass ribbon windows around all 4 sides
                for (floorY in listOf(2, 5, 8)) {
                    for (u in 3..(w - 4)) {
                        if (u % 3 != 0) {
                            c.put(u, floorY, d - 2, BlockId.CRACKED_GLASS)
                            c.put(u, floorY + 1, d - 2, BlockId.CRACKED_GLASS)
                            c.put(u, floorY, 1, BlockId.CRACKED_GLASS)
                            c.put(u, floorY + 1, 1, BlockId.CRACKED_GLASS)
                        }
                    }
                    for (v in 3..(d - 4)) {
                        if (v % 3 != 0) {
                            c.put(1, floorY, v, BlockId.CRACKED_GLASS)
                            c.put(1, floorY + 1, v, BlockId.CRACKED_GLASS)
                            c.put(w - 2, floorY, v, BlockId.CRACKED_GLASS)
                            c.put(w - 2, floorY + 1, v, BlockId.CRACKED_GLASS)
                        }
                    }
                }
                c.floorSlab(2, w - 3, 2, d - 3, y = 4, mat = BlockId.CINDER_BLOCK, stairU = midU, stairV = 2)
                c.floorSlab(2, w - 3, 2, d - 3, y = 7, mat = BlockId.CINDER_BLOCK, stairU = midU, stairV = 2)
                // Rooftop mechanical unit
                c.fillRect(3, 7, 12, 3, 7, BlockId.CORRUGATED_STEEL)
                c.fillRect(3, 7, 13, 3, 7, BlockId.SCRAP_PANEL)
                c.put(2, 1, 2, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, 2, BlockId.METAL_LOCKER)
                c.put(2, 5, d - 4, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 5, d - 4, BlockId.SECURITY_SAFE)
                c.put(w - 4, 5, d - 4, BlockId.COMPUTER_TERMINAL)
                c.put(w - 3, 8, d - 4, BlockId.STORE_SHELF)
            }
            else -> {
                // Roadside Diner + Attached Corner Shop sharing continuous awning strip
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                c.room(0, midU, 1, d - 2, height = 5, outerWall = BlockId.URBAN_BRICK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = 2, doorWidth = 2, skylight = false)
                c.room(midU, w - 1, 1, d - 2, height = 6, outerWall = BlockId.CINDER_BLOCK,
                    innerWall = BlockId.DRYWALL, floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS,
                    roof = BlockId.SCRAP_PANEL, doorU = w - 4, doorWidth = 2, skylight = false)
                for (u in 0 until w) c.put(u, 3, d - 1, BlockId.COMMERCIAL_AWNING)
                for (u in 2..(midU - 1)) c.put(u, 1, midV, BlockId.PLYWOOD_BARRICADE) // diner counter
                c.put(2, 1, d - 4, BlockId.PARK_BENCH)
                c.put(2, 1, 3, BlockId.STORE_SHELF)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 2, 1, 3, BlockId.TOOL_BIN)
            }
        }
    }

    private fun stampIndustrial(c: LotCanvas, variant: Int, rMat: Int, rDet: Int) {
        val outer = if (rMat % 2 == 0) BlockId.CORRUGATED_STEEL else BlockId.CINDER_BLOCK
        val inner = if (rMat % 2 == 0) BlockId.CINDER_BLOCK else BlockId.CORRUGATED_STEEL
        val roof = if ((rMat ushr 1) % 2 == 0) BlockId.SCRAP_PANEL else BlockId.CORRUGATED_STEEL
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // LARGE Mega Factory Hall: full-lot 9-block walls, sawtooth skylight roof, twin tall smokestacks & loading dock
                c.room(0, w - 1, 0, d - 1, height = 9, outerWall = outer, innerWall = inner,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = midU - 2, doorWidth = 5, doorOnNorth = true, skylight = false)
                // Heavy cinder structural pilasters along exterior walls
                for (u in 0 until w step 5) {
                    for (y in 1..9) {
                        c.put(u, y, 0, BlockId.CINDER_BLOCK)
                        c.put(u, y, d - 1, BlockId.CINDER_BLOCK)
                    }
                }
                // High factory clerestory windows
                for (u in 2..(w - 3) step 2) {
                    c.put(u, 6, 0, BlockId.CRACKED_GLASS)
                    c.put(u, 7, 0, BlockId.CRACKED_GLASS)
                    c.put(u, 6, d - 1, BlockId.CRACKED_GLASS)
                    c.put(u, 7, d - 1, BlockId.CRACKED_GLASS)
                }
                // Sawtooth skylight roof bays rising up to y=13
                c.sawtoothRoof(0, w - 1, 0, d - 1, baseY = 10, roofMat = roof, glassMat = BlockId.CRACKED_GLASS)
                // Twin giant brick/steel smokestacks soaring to y=18
                c.smokestack(2, 2, baseY = 1, topY = 18, mat = BlockId.URBAN_BRICK, trimMat = BlockId.CINDER_BLOCK)
                c.smokestack(w - 4, 2, baseY = 1, topY = 16, mat = BlockId.CINDER_BLOCK, trimMat = BlockId.CORRUGATED_STEEL)
                // Elevated steel catwalk inside factory bay
                c.fillRect(1, w - 2, 5, 4, 5, BlockId.SCRAP_PANEL)
                // Heavy assembly crates & tool racks
                c.put(2, 1, d - 4, BlockId.TOOL_BIN)
                c.put(3, 1, d - 4, BlockId.SUPPLY_CRATE)
                c.put(3, 2, d - 4, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
                c.put(w - 4, 1, d - 4, BlockId.METAL_LOCKER)
                c.put(midU, 1, midV, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, 2, BlockId.FUEL_BARREL)
                c.put(w - 4, 1, 2, BlockId.FUEL_BARREL)
                c.put(2, 1, 4, BlockId.SINK)
            }
            1 -> {
                // Tall Steel Warehouse: pitched gable metal roof, dual loading docks, towering racks
                c.room(0, w - 1, 0, d - 1, height = 7, outerWall = BlockId.CORRUGATED_STEEL, innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = midU - 2, doorWidth = 4, doorOnNorth = true, skylight = false)
                c.gabledRoof(0, w - 1, 0, d - 1, baseY = 8, roofMat = BlockId.SCRAP_PANEL, gableMat = BlockId.CORRUGATED_STEEL)
                // Loading dock awning overhang
                for (u in (midU - 3)..(midU + 3)) c.put(u, 4, d - 1, BlockId.SCRAP_PANEL)
                c.put(2, 1, 3, BlockId.TOOL_BIN)
                c.put(3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(3, 2, 3, BlockId.SUPPLY_CRATE)
                c.put(3, 3, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 2, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
                c.put(w - 4, 1, d - 4, BlockId.METAL_LOCKER)
                c.put(w - 5, 1, d - 4, BlockId.SECURITY_SAFE)
                c.put(2, 1, d - 4, BlockId.COMPUTER_TERMINAL)
            }
            2 -> {
                // Two-Story Manufacturing Plant with smokestack, exterior pipe bay & office wing
                c.room(0, w - 1, 1, d - 1, height = 8, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.CORRUGATED_STEEL,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 2, doorWidth = 4, doorOnNorth = false, skylight = false)
                c.floorSlab(1, w - 2, 2, d - 2, y = 4, mat = BlockId.INDUSTRIAL_FLOOR, stairU = 2, stairV = 2)
                c.smokestack(w - 3, 2, baseY = 1, topY = 17, mat = BlockId.URBAN_BRICK, trimMat = BlockId.CINDER_BLOCK)
                // Rooftop exhaust vents
                c.fillRect(2, 5, 10, 3, 6, BlockId.CORRUGATED_STEEL)
                c.put(3, 1, 3, BlockId.TOOL_BIN)
                c.put(4, 1, 3, BlockId.TOOL_BIN)
                c.put(w - 5, 5, d - 4, BlockId.SUPPLY_CRATE)
                c.put(w - 4, 5, d - 4, BlockId.METAL_LOCKER)
                c.put(w - 3, 5, d - 4, BlockId.SECURITY_SAFE)
                c.put(3, 5, d - 4, BlockId.COMPUTER_TERMINAL)
                if (rDet % 2 == 0) {
                    for (u in 0 until w) c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                }
            }
            else -> {
                // Mechanic Garage & Scrap Yard: tall open service bay, fenced yard & stacked salvage
                for (u in 0 until w) {
                    if (abs(u - midU) > 3) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 2, 0, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (v in 0 until d) {
                    c.put(0, 1, v, BlockId.CHAINLINK_FENCE)
                    c.put(w - 1, 1, v, BlockId.CHAINLINK_FENCE)
                }
                c.room(1, w - 2, 2, d - 3, height = 6, outerWall = BlockId.CINDER_BLOCK, innerWall = outer,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = roof,
                    openFront = true, skylight = false)
                c.room(1, 5, 2, 6, height = 4, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = BlockId.CINDER_BLOCK,
                    doorU = 3, doorWidth = 1, skylight = false)
                c.put(2, 1, 3, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, 4, BlockId.TOOL_BIN)
                c.put(w - 4, 1, 4, BlockId.TOOL_BIN)
                c.put(w - 3, 1, 6, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, d - 2, BlockId.SCRAP_PANEL)
                c.put(w - 4, 1, d - 2, BlockId.RUBBLE)
                c.put(2, 1, d - 2, BlockId.SUPPLY_CRATE)
            }
        }
    }

    private fun stampSocial(c: LotCanvas, variant: Int, rMat: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // Community Park: cross paths, randomized benches, corner brick pillars & central crate
                for (u in 0 until w) {
                    c.put(u, 0, midV, BlockId.SIDEWALK)
                    if (abs(u - midU) > 2) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (v in 0 until d) c.put(midU, 0, v, BlockId.SIDEWALK)
                c.put(midU - 3, 1, midV - 2, BlockId.PARK_BENCH)
                c.put(midU + 3, 1, midV - 2, BlockId.PARK_BENCH)
                c.put(midU - 3, 1, midV + 2, BlockId.PARK_BENCH)
                c.put(midU + 3, 1, midV + 2, BlockId.PARK_BENCH)
                c.put(midU, 1, midV, BlockId.SUPPLY_CRATE)
                val pillarMat = if (rMat % 2 == 0) BlockId.URBAN_BRICK else BlockId.CINDER_BLOCK
                for (y in 1..3) {
                    c.put(midU - 2, y, midV - 2, pillarMat)
                    c.put(midU + 2, y, midV - 2, pillarMat)
                    if (rDet % 2 == 0) {
                        c.put(midU - 2, y, midV + 2, pillarMat)
                        c.put(midU + 2, y, midV + 2, pillarMat)
                    }
                }
            }
            1 -> {
                // Civic Courtyard: paved square with L-shaped awning pavilion & perimeter benches
                c.fillRect(1, w - 2, 0, 1, d - 2, BlockId.SIDEWALK)
                c.fillRect(1, midU + 1, 3, 1, 4, BlockId.COMMERCIAL_AWNING)
                c.fillRect(1, 4, 3, 1, midV + 1, BlockId.COMMERCIAL_AWNING)
                for (y in 1..2) {
                    c.put(1, y, 1, BlockId.URBAN_BRICK)
                    c.put(midU + 1, y, 1, BlockId.URBAN_BRICK)
                    c.put(1, y, midV + 1, BlockId.URBAN_BRICK)
                }
                c.put(w - 3, 1, 2, BlockId.PARK_BENCH)
                c.put(w - 3, 1, d - 3, BlockId.PARK_BENCH)
                c.put(3, 1, d - 3, BlockId.PLYWOOD_BARRICADE)
                c.put(midU, 1, midV, BlockId.SUPPLY_CRATE)
                c.put(2, 1, 2, BlockId.STORE_SHELF)
            }
            else -> {
                // Corner Market Square: small brick kiosk booth + open seating + supply crates
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                c.room(1, 5, 1, 5, height = 3, outerWall = BlockId.URBAN_BRICK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = BlockId.COMMERCIAL_AWNING,
                    doorU = 3, doorWidth = 1, skylight = false)
                c.put(2, 1, 2, BlockId.STORE_SHELF)
                c.put(4, 1, 2, BlockId.SUPPLY_CRATE)
                c.put(w - 4, 1, 3, BlockId.PARK_BENCH)
                c.put(w - 4, 1, d - 4, BlockId.PARK_BENCH)
                c.put(midU, 1, d - 3, BlockId.SUPPLY_CRATE)
            }
        }
    }

    private fun stampDerelict(c: LotCanvas, variant: Int, rMat: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // Collapsed Shell: jagged partial walls of varying heights, rubble drifts & buried salvage
                for (v in 1 until d - 1) {
                    for (u in 1 until w - 1) {
                        val edge = u == 1 || u == w - 2 || v == 1 || v == d - 2
                        val hVal = positiveHash(rMat.toLong(), u + rDet, v, 53) % 100
                        if (edge && hVal > 32) {
                            val h = when {
                                hVal > 78 -> 3
                                hVal > 52 -> 2
                                else -> 1
                            }
                            val mat = when {
                                hVal > 82 -> BlockId.CORRUGATED_STEEL
                                hVal > 48 -> BlockId.CINDER_BLOCK
                                else -> BlockId.RUBBLE
                            }
                            for (y in 1..h) c.put(u, y, v, mat)
                        } else if (!edge && hVal > 87) {
                            c.put(u, 1, v, BlockId.RUBBLE)
                        } else if (!edge && hVal < 7) {
                            c.put(u, 1, v, BlockId.PLYWOOD_BARRICADE)
                        }
                    }
                }
                c.put(midU, 1, midV, BlockId.SUPPLY_CRATE)
                c.put(midU + 2, 1, midV - 1, BlockId.TOOL_BIN)
            }
            1 -> {
                // Burned-Out Strip: twin half-standing room shells separated by a breached wall
                c.room(1, midU - 1, 2, d - 3, height = 3, outerWall = BlockId.CINDER_BLOCK,
                    innerWall = BlockId.RUBBLE, floor = BlockId.RUBBLE, window = BlockId.AIR,
                    roof = BlockId.AIR, doorU = 2, doorWidth = 2, skylight = false)
                c.room(midU + 1, w - 2, 2, d - 3, height = 2, outerWall = BlockId.URBAN_BRICK,
                    innerWall = BlockId.RUBBLE, floor = BlockId.CINDER_BLOCK, window = BlockId.AIR,
                    roof = BlockId.AIR, doorU = midU + 2, doorWidth = 2, skylight = false)
                c.put(midU, 1, midV, BlockId.RUBBLE)
                c.put(midU, 1, midV - 1, BlockId.PLYWOOD_BARRICADE)
                c.put(2, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, 3, BlockId.TOOL_BIN)
            }
            else -> {
                // Barricaded Rubble Lot: dense salvageable piles + makeshift chainlink/plywood perimeter
                for (u in 0 until w) {
                    if (u % 3 != 0) c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                    if (u % 2 == 0) c.put(u, 1, d - 1, BlockId.PLYWOOD_BARRICADE)
                }
                for (v in 2..(d - 3)) {
                    for (u in 2..(w - 3)) {
                        val hv = positiveHash(rDet.toLong(), u, v + rMat, 97) % 100
                        if (hv > 80) c.put(u, 1, v, BlockId.RUBBLE)
                        else if (hv > 73) c.put(u, 1, v, BlockId.SCRAP_PANEL)
                    }
                }
                c.put(midU - 1, 1, midV, BlockId.SUPPLY_CRATE)
                c.put(midU + 1, 1, midV, BlockId.METAL_LOCKER)
                c.put(midU, 1, midV + 2, BlockId.TOOL_BIN)
                c.put(midU - 2, 1, midV + 2, BlockId.SECURITY_SAFE)
                c.put(midU + 2, 1, midV + 2, BlockId.COMPUTER_TERMINAL)
                c.put(midU, 1, midV - 3, BlockId.SNARE_TRAP)
            }
        }
    }

    private fun positiveHash(seed: Long, x: Int, z: Int, salt: Int): Int {
        var h = seed xor (x.toLong() * 374761393L) xor (z.toLong() * 668265263L) xor (salt.toLong() * 2147483647L)
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return (h and 0x7FFFFFFFL).toInt()
    }
}
