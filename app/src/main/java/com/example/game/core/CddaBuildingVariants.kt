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
        private val clipState: ((Int, Int, Int, Int) -> Unit)? = null,
        val seed: Long = 0L,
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

        fun putStair(u: Int, y: Int, v: Int, stairBlock: Byte, localFacing: Int) {
            if (u !in 0 until sizeU || v !in 0 until sizeV) return
            val wx = worldX(u, v)
            val wz = worldZ(u, v)
            val worldFacing = (localFacing + (rotation and 3)) and 3
            clipPut(wx, y, wz, stairBlock)
            clipState?.invoke(wx, y, wz, BlockOrientation.withFacing(0, worldFacing))
        }

        fun putOriented(u: Int, y: Int, v: Int, blockId: Byte, localFacing: Int, extraStateBits: Int = 0) {
            if (u !in 0 until sizeU || v !in 0 until sizeV) return
            val wx = worldX(u, v)
            val wz = worldZ(u, v)
            val worldFacing = (localFacing + (rotation and 3)) and 3
            clipPut(wx, y, wz, blockId)
            clipState?.invoke(wx, y, wz, BlockOrientation.withFacing(extraStateBits, worldFacing))
        }

        /** Places a multi-block bed (1x2 single or 2x2 double) anchored at its head-left tile `(u, y, v)`. */
        fun putBed(u: Int, y: Int, v: Int, localFacing: Int, isDouble: Boolean = false) {
            val (fu, fv) = BlockOrientation.forwardOffset(localFacing)
            val (ru, rv) = BlockOrientation.rightOffset(localFacing)
            putOriented(u, y, v, BlockId.BED_FRAME, localFacing, BlockOrientation.withBedFootBit(0, false))
            putOriented(u + fu, y, v + fv, BlockId.BED_FRAME, localFacing, BlockOrientation.withBedFootBit(0, true))
            if (isDouble) {
                putOriented(u + ru, y, v + rv, BlockId.BED_FRAME, localFacing, BlockOrientation.withBedFootBit(0, false))
                putOriented(u + ru + fu, y, v + rv + fv, BlockId.BED_FRAME, localFacing, BlockOrientation.withBedFootBit(0, true))
            }
        }

        /**
         * Places a solid two-block-tall rotated door spanning [y] (lower half) and `[y] + 1` (upper half)
         * with synchronized [stateBits] (open/latch/locked/barricaded).
         */
        fun putDoor(u: Int, y: Int, v: Int, doorBlock: Byte, localFacing: Int, stateBits: Int = 0) {
            if (u !in 0 until sizeU || v !in 0 until sizeV) return
            val lowerBits = BlockOrientation.withDoorUpperHalf(stateBits, false)
            val upperBits = BlockOrientation.withDoorUpperHalf(stateBits, true)
            putOriented(u, y, v, doorBlock, localFacing, lowerBits)
            putOriented(u, y + 1, v, doorBlock, localFacing, upperBits)
        }

        /**
         * Deterministically picks a door's starting state:
         * - Exterior: ~45% closed intact, ~15% destroyed (null), ~20% locked, ~20% barricaded+locked
         * - Interior: ~68% closed intact, ~14% destroyed (null), ~14% locked, ~4% barricaded+locked
         * - Metal/Vault doors are never wood-splintered or plank-barricaded.
         */
        fun rollDoorState(
            u: Int,
            y: Int,
            v: Int,
            salt: Int,
            isExterior: Boolean,
            isSecurity: Boolean = false,
            isMetal: Boolean = false,
        ): Int? {
            val roll = positiveHash(seed, worldX(u, v) + y * 13, worldZ(u, v), salt) % 100
            if (isMetal) {
                return when {
                    isSecurity -> if (roll < 30) 0 else BlockOrientation.DOOR_LOCKED_BIT
                    isExterior -> if (roll < 45) 0 else BlockOrientation.DOOR_LOCKED_BIT
                    else -> if (roll < 65) 0 else BlockOrientation.DOOR_LOCKED_BIT
                }
            }
            return when {
                isSecurity -> when {
                    roll < 25 -> 0
                    roll < 30 -> null
                    roll < 80 -> BlockOrientation.DOOR_LOCKED_BIT
                    else -> BlockOrientation.DOOR_LOCKED_BIT or BlockOrientation.DOOR_BARRICADED_BIT
                }
                isExterior -> when {
                    roll < 45 -> 0
                    roll < 60 -> null
                    roll < 80 -> BlockOrientation.DOOR_LOCKED_BIT
                    else -> BlockOrientation.DOOR_LOCKED_BIT or BlockOrientation.DOOR_BARRICADED_BIT
                }
                else -> when {
                    roll < 68 -> 0
                    roll < 82 -> null
                    roll < 96 -> BlockOrientation.DOOR_LOCKED_BIT
                    else -> BlockOrientation.DOOR_LOCKED_BIT or BlockOrientation.DOOR_BARRICADED_BIT
                }
            }
        }

        fun placeDoorInOpening(
            u: Int,
            y: Int,
            v: Int,
            doorBlock: Byte,
            localFacing: Int,
            salt: Int,
            isExterior: Boolean,
            isSecurity: Boolean = false,
        ) {
            val isMetal = doorBlock == BlockId.BUNKER_DOOR || doorBlock == BlockId.IRON_DOOR
            val bits = rollDoorState(u, y, v, salt, isExterior, isSecurity, isMetal)
            if (bits == null) {
                put(u, y, v, BlockId.AIR)
                put(u, y + 1, v, BlockId.AIR)
            } else {
                putDoor(u, y, v, doorBlock, localFacing, bits)
            }
        }

        /** Builds an interior partition wall running along V at fixed [u] (passage along U). */
        fun partitionWallU(
            u: Int,
            v0: Int,
            v1: Int,
            yBottom: Int,
            yTop: Int,
            mat: Byte,
            doorVs: List<Int> = emptyList(),
            doorBlock: Byte = BlockId.WOOD_DOOR,
            saltBase: Int = 500,
            isSecurity: Boolean = false,
        ) {
            for (v in v0..v1) {
                if (v in doorVs) {
                    for (y in yBottom..yTop) put(u, y, v, if (y >= yBottom + 2) mat else BlockId.AIR)
                    placeDoorInOpening(
                        u, yBottom, v, doorBlock,
                        localFacing = BlockOrientation.FACING_WEST,
                        salt = saltBase + v * 7 + u,
                        isExterior = false,
                        isSecurity = isSecurity,
                    )
                } else {
                    for (y in yBottom..yTop) put(u, y, v, mat)
                }
            }
        }

        /** Builds an interior partition wall running along U at fixed [v] (passage along V). */
        fun partitionWallV(
            v: Int,
            u0: Int,
            u1: Int,
            yBottom: Int,
            yTop: Int,
            mat: Byte,
            doorUs: List<Int> = emptyList(),
            doorBlock: Byte = BlockId.WOOD_DOOR,
            saltBase: Int = 600,
            isSecurity: Boolean = false,
        ) {
            for (u in u0..u1) {
                if (u in doorUs) {
                    for (y in yBottom..yTop) put(u, y, v, if (y >= yBottom + 2) mat else BlockId.AIR)
                    placeDoorInOpening(
                        u, yBottom, v, doorBlock,
                        localFacing = BlockOrientation.FACING_SOUTH,
                        salt = saltBase + u * 11 + v,
                        isExterior = false,
                        isSecurity = isSecurity,
                    )
                } else {
                    for (y in yBottom..yTop) put(u, y, v, mat)
                }
            }
        }

        /** Places either cracked glass or closed pleated curtains deterministically for residential warmth. */
        fun putCurtainOrGlass(u: Int, y: Int, v: Int, localFacing: Int, salt: Int, curtainChance: Int = 45) {
            val roll = positiveHash(seed, worldX(u, v) + y * 5, worldZ(u, v), salt) % 100
            if (roll < curtainChance) {
                putOriented(u, y, v, BlockId.WINDOW_CURTAIN_CLOSED, localFacing)
            } else {
                put(u, y, v, BlockId.CRACKED_GLASS)
            }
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

        /**
         * Adds a stepped pitched gable roof running along the U axis with triangular gable end walls.
         * When [ceilingMat] is non-air, also installs a flat interior ceiling slab at [baseY] so upper-floor
         * partition walls enclose rooms cleanly and ceiling lamps mount flush instead of floating in an open attic.
         */
        fun gabledRoof(
            u0: Int,
            u1: Int,
            v0: Int,
            v1: Int,
            baseY: Int,
            roofMat: Byte,
            gableMat: Byte,
            ceilingMat: Byte = BlockId.DRYWALL,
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
                    } else if (!isEnd && rise > 0 && ceilingMat != BlockId.AIR) {
                        put(u, baseY, v, ceilingMat)
                    }
                }
            }
        }

        /** Adds a multi-story floor slab with an optional interior stair/ladder gap so upper levels stay navigable. */
        fun floorSlab(u0: Int, u1: Int, v0: Int, v1: Int, y: Int, mat: Byte, stairU: Int = -10, stairV: Int = -10) {
            for (v in v0..v1) {
                for (u in u0..u1) {
                    if (u in stairU..(stairU + 1) && v in stairV..(stairV + 1)) continue
                    put(u, y, v, mat)
                }
            }
        }

        /**
         * Builds a straight, properly oriented navigable staircase from [bottomFloorY] up to [topFloorY]
         * along unit direction ([dirU], [dirV]), clearing the upper floor slab directly above the flight
         * and guaranteeing unobstructed headroom on every step and both landings.
         * The highest step sits flush inside [topFloorY] so walking up or down transitions cleanly onto the slab.
         */
        fun staircase(
            startU: Int,
            startV: Int,
            dirU: Int,
            dirV: Int,
            bottomFloorY: Int,
            topFloorY: Int,
            stairBlock: Byte,
            headroomTopY: Int = topFloorY + 2,
        ) {
            val rise = topFloorY - bottomFloorY
            if (rise <= 0) return
            val localFacing = when {
                dirU > 0 -> BlockOrientation.FACING_WEST
                dirU < 0 -> BlockOrientation.FACING_EAST
                dirV > 0 -> BlockOrientation.FACING_NORTH
                else -> BlockOrientation.FACING_SOUTH
            }
            val entryU = startU - dirU
            val entryV = startV - dirV
            val entryClearTop = (topFloorY - 1).coerceAtMost(bottomFloorY + 3).coerceAtMost(headroomTopY)
            for (y in (bottomFloorY + 1)..entryClearTop) {
                put(entryU, y, entryV, BlockId.AIR)
            }
            for (step in 1..rise) {
                val u = startU + dirU * (step - 1)
                val v = startV + dirV * (step - 1)
                val stepY = bottomFloorY + step
                for (y in (bottomFloorY + 1) until stepY) {
                    put(u, y, v, BlockId.AIR)
                }
                putStair(u, stepY, v, stairBlock, localFacing)
                for (y in (stepY + 1)..headroomTopY) {
                    put(u, y, v, BlockId.AIR)
                }
            }
            val exitU = startU + dirU * rise
            val exitV = startV + dirV * rise
            for (y in (topFloorY + 1)..headroomTopY) {
                put(exitU, y, exitV, BlockId.AIR)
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
        clipState: ((Int, Int, Int, Int) -> Unit)? = null,
    ) {
        val rot = rotationFor(worldSeed, cellX, cellZ)
        val variant = archetypeFor(worldSeed, district, cellX, cellZ)
        val canvas = LotCanvas(lotMinX, lotMaxX, lotMinZ, lotMaxZ, rot, clipPut, clipState, seed = worldSeed)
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
        clipState: ((Int, Int, Int, Int) -> Unit)? = null,
    ) {
        val c = LotCanvas(lotMinX, lotMaxX, lotMinZ, lotMaxZ, rotation = 0, clipPut = clipPut, clipState = clipState, seed = worldSeed)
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
                    // Ribbon windows on every floor (some with drawn curtains for lived-in feel)
                    val wy = fy + 2
                    for (u in (u0 + 2)..(u1 - 2) step 2) {
                        c.putCurtainOrGlass(u, wy, v0, BlockOrientation.FACING_SOUTH, salt = 700 + f * 31 + u, curtainChance = 42)
                        c.putCurtainOrGlass(u, wy, v1, BlockOrientation.FACING_NORTH, salt = 720 + f * 31 + u, curtainChance = 42)
                    }
                    for (v in (v0 + 2)..(v1 - 2) step 2) {
                        c.putCurtainOrGlass(u0, wy, v, BlockOrientation.FACING_EAST, salt = 740 + f * 31 + v, curtainChance = 42)
                        c.putCurtainOrGlass(u1, wy, v, BlockOrientation.FACING_WEST, salt = 760 + f * 31 + v, curtainChance = 42)
                    }
                    // Subdivide each floor into central hallway + West & East apartments (keeping stairU,stairV clear!)
                    c.partitionWallU(6, v0 + 1, v1 - 1, fy + 1, fy + floorHeight - 1, BlockId.DRYWALL, doorVs = listOf(midV + 1), saltBase = 1100 + f * 17)
                    c.partitionWallU(9, v0 + 4, v1 - 1, fy + 1, fy + floorHeight - 1, BlockId.DRYWALL, doorVs = listOf(midV + 1), saltBase = 1150 + f * 17)
                    // West Apt A: Bedroom + Kitchenette + Warm Ceiling Lamp (2x2 double bed on even floors)
                    c.putBed(u0 + 1, fy + 1, v0 + 1, BlockOrientation.FACING_SOUTH, isDouble = (f % 2 == 0))
                    c.putOriented(u0 + 1, fy + 1, v0 + 3, BlockId.DRESSER_CABINET, BlockOrientation.FACING_EAST)
                    c.putOriented(u0 + 1, fy + 1, v1 - 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                    c.putOriented(u0 + 1, fy + 1, v1 - 1, if (f % 2 == 0) BlockId.METAL_LOCKER else BlockId.SUPPLY_CRATE, BlockOrientation.FACING_EAST)
                    c.put(4, fy + floorHeight - 1, midV, BlockId.CEILING_LAMP)
                    // East Apt B: Living + Bath + Warm Ceiling Lamp (1x2 single bed)
                    c.putBed(u1 - 1, fy + 1, v0 + 5, BlockOrientation.FACING_WEST, isDouble = false)
                    c.putOriented(10, fy + 1, v1 - 2, BlockId.SOFA_COUCH, BlockOrientation.FACING_EAST)
                    c.put(u1 - 1, fy + 1, v1 - 1, BlockId.TOILET)
                    c.put(u1 - 2, fy + 1, v1 - 1, BlockId.SINK)
                    if (f >= floors - 1) c.put(u1 - 3, fy + 1, v1 - 1, BlockId.SECURITY_SAFE)
                    else c.put(u1 - 3, fy + 1, v1 - 1, BlockId.STORE_SHELF)
                    c.put(12, fy + floorHeight - 1, midV + 2, BlockId.CEILING_LAMP)
                    // Hallway fluorescent light
                    c.put(midU, fy + floorHeight - 1, midV, BlockId.LAB_FLUORESCENT)
                }
                // Exterior apartment tower entrance doors
                c.placeDoorInOpening(midU - 1, 1, v1, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 1190, isExterior = true)
                c.placeDoorInOpening(midU, 1, v1, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 1191, isExterior = true)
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
                    // Central hospital corridor + Exam/Patient rooms + Locked Pharmacy + Restroom
                    c.partitionWallV(6, u0 + 1, u1 - 3, fy + 1, fy + floorHeight - 1, BlockId.DRYWALL, doorUs = listOf(4, 9), saltBase = 1200 + f * 23)
                    c.partitionWallV(10, u0 + 1, u1 - 1, fy + 1, fy + floorHeight - 1, BlockId.DRYWALL, doorUs = listOf(4, 10), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 1240 + f * 23, isSecurity = (f == 0))
                    c.partitionWallU(7, v0 + 1, 5, fy + 1, fy + floorHeight - 1, BlockId.DRYWALL, saltBase = 1280 + f * 23)
                    c.partitionWallU(8, 11, v1 - 1, fy + 1, fy + floorHeight - 1, BlockId.DRYWALL, saltBase = 1290 + f * 23)
                    // Patient ward & exam room furniture
                    c.putBed(u0 + 1, fy + 1, v0 + 1, BlockOrientation.FACING_SOUTH, isDouble = false)
                    c.putOriented(u0 + 3, fy + 1, v0 + 1, BlockId.CANVAS_COT, BlockOrientation.FACING_SOUTH)
                    c.putOriented(9, fy + 1, v0 + 1, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                    c.putOriented(9, fy + 1, v0 + 2, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                    // South pharmacy/storage & restroom
                    c.put(u0 + 1, fy + 1, v1 - 1, BlockId.STORE_SHELF)
                    c.put(u0 + 2, fy + 1, v1 - 1, BlockId.SUPPLY_CRATE)
                    c.put(u1 - 2, fy + 1, v1 - 1, BlockId.TOILET)
                    c.put(u1 - 3, fy + 1, v1 - 1, BlockId.SINK)
                    c.put(u1 - 1, fy + 1, v1 - 2, BlockId.METAL_LOCKER)
                    // Reception terminal in hallway
                    c.put(midU, fy + 1, 8, BlockId.COMPUTER_TERMINAL)
                    // Cool clinical fluorescent lighting
                    c.put(midU - 2, fy + floorHeight - 1, 8, BlockId.LAB_FLUORESCENT)
                    c.put(midU + 2, fy + floorHeight - 1, 8, BlockId.LAB_FLUORESCENT)
                    c.put(4, fy + floorHeight - 1, 3, BlockId.LAB_FLUORESCENT)
                    c.put(10, fy + floorHeight - 1, 3, BlockId.LAB_FLUORESCENT)
                }
                // Exterior hospital entrance doors
                c.placeDoorInOpening(midU - 1, 1, v1, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 1310, isExterior = true)
                c.placeDoorInOpening(midU, 1, v1, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 1311, isExterior = true)
                c.placeDoorInOpening(midU + 1, 1, v1, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 1312, isExterior = true)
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
                c.placeDoorInOpening(3, 1, 5, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 1350, isExterior = true)
                c.putOriented(2, 1, 2, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(2, 1, 3, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(3, 1, 2, BlockId.COMPUTER_TERMINAL)
                c.put(4, 1, 2, BlockId.SUPPLY_CRATE)
                c.put(2, 1, 4, BlockId.TOOL_BIN)
                c.put(3, 3, 3, BlockId.LAB_FLUORESCENT)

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
                c.placeDoorInOpening(w - 4, 1, 8, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 1390, isExterior = true)
                c.putOriented(w - 5, 1, d - 4, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_NORTH)
                c.put(w - 4, 1, d - 4, BlockId.COMPUTER_TERMINAL)
                c.put(w - 3, 1, d - 4, BlockId.SUPPLY_CRATE)
                c.put(w - 4, 3, d - 4, BlockId.LAB_FLUORESCENT)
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
                c.placeDoorInOpening(4, 1, 7, BlockId.BUNKER_DOOR, BlockOrientation.FACING_SOUTH, salt = 1410, isExterior = true, isSecurity = true)
                // Interior armory / quarters divider (keeping shaft 2,2 clear!)
                c.partitionWallU(4, 2, 5, 1, 3, BlockId.CINDER_BLOCK, doorVs = listOf(4), doorBlock = BlockId.BUNKER_DOOR, saltBase = 1420, isSecurity = true)
                c.put(5, 3, 5, BlockId.EMERGENCY_LIGHT_RED)
                c.put(3, 3, 3, BlockId.LAB_FLUORESCENT)
                c.putBed(6, 1, 2, BlockOrientation.FACING_WEST, isDouble = false)
                c.put(6, 1, 4, BlockId.TOOL_BIN)
                c.put(6, 1, 5, BlockId.SUPPLY_CRATE)
                c.putOriented(2, 1, 6, BlockId.OFFICE_DESK, BlockOrientation.FACING_NORTH)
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
                c.placeDoorInOpening(midU, 1, d - 3, BlockId.BUNKER_DOOR, BlockOrientation.FACING_SOUTH, salt = 1450, isExterior = true, isSecurity = true)
                c.placeDoorInOpening(midU + 1, 1, d - 3, BlockId.BUNKER_DOOR, BlockOrientation.FACING_SOUTH, salt = 1451, isExterior = true, isSecurity = true)
                // Subdivide into Airlock/Shaft wing, Control Room & Sample Chamber
                c.partitionWallU(6, 2, d - 4, 1, 4, BlockId.REINFORCED_FRAME, doorVs = listOf(8), doorBlock = BlockId.BUNKER_DOOR, saltBase = 1460, isSecurity = true)
                c.partitionWallV(7, 7, w - 4, 1, 4, BlockId.CINDER_BLOCK, doorUs = listOf(9), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 1470, isSecurity = true)
                c.put(midU, 4, midV, BlockId.LAB_FLUORESCENT)
                c.put(shaftU + 2, 4, shaftV + 2, BlockId.LAB_FLUORESCENT)
                c.put(10, 4, 4, BlockId.EMERGENCY_LIGHT_RED)
                c.put(w - 5, 1, 3, BlockId.COMPUTER_TERMINAL)
                c.putOriented(w - 6, 1, 3, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(w - 6, 1, 4, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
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
                clipState = clipState,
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
                // Ground & upper windows with mix of cracked glass and closed curtains
                for (u in (u0 + 2)..(u1 - 2) step 3) {
                    c.putCurtainOrGlass(u, 2, v0, BlockOrientation.FACING_SOUTH, salt = 2000 + u, curtainChance = 50)
                    c.putCurtainOrGlass(u, 2, v1, BlockOrientation.FACING_NORTH, salt = 2020 + u, curtainChance = 40)
                    c.putCurtainOrGlass(u, 5, v0, BlockOrientation.FACING_SOUTH, salt = 2040 + u, curtainChance = 55)
                    c.putCurtainOrGlass(u, 5, v1, BlockOrientation.FACING_NORTH, salt = 2060 + u, curtainChance = 55)
                    c.putCurtainOrGlass(u, 6, v0, BlockOrientation.FACING_SOUTH, salt = 2080 + u, curtainChance = 55)
                    c.putCurtainOrGlass(u, 6, v1, BlockOrientation.FACING_NORTH, salt = 2100 + u, curtainChance = 55)
                }
                c.floorSlab(u0 + 1, u1 - 1, v0 + 1, v1 - 1, y = 4, mat = BlockId.PLYWOOD_BARRICADE)
                c.staircase(
                    startU = u1 - 5,
                    startV = v0 + 2,
                    dirU = 1,
                    dirV = 0,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.WOOD_STAIRS,
                    headroomTopY = 7,
                )
                c.gabledRoof(u0, u1, v0, v1, baseY = 8, roofMat = roof, gableMat = outer)
                // Exterior front doors (closed/destroyed/locked/barricaded+locked)
                c.placeDoorInOpening(doorU, 1, v1, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2120, isExterior = true)
                c.placeDoorInOpening(doorU + 1, 1, v1, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2121, isExterior = true)
                // Ground-floor rooms (stops at v=10 leaving foyer corridor free for any doorU, keeps u=9..14,v=4 stair clear!)
                c.partitionWallU(8, v0 + 4, v1 - 2, 1, 3, BlockId.DRYWALL, doorVs = listOf(8), saltBase = 2140)
                c.partitionWallV(7, u0 + 1, 7, 1, 3, BlockId.DRYWALL, doorUs = listOf(5), saltBase = 2160)
                c.partitionWallV(6, 9, u1 - 1, 1, 3, BlockId.DRYWALL, doorUs = listOf(10), saltBase = 2180)
                // Ground NW Kitchen
                c.putOriented(u0 + 1, 1, v0 + 1, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(u0 + 2, 1, v0 + 1, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.putOriented(u0 + 3, 1, v0 + 1, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.put(5, 1, 5, BlockId.WOODEN_TABLE)
                c.putOriented(4, 1, 5, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_EAST)
                c.putOriented(6, 1, 5, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_WEST)
                c.put(4, 3, 4, BlockId.CEILING_LAMP)
                // Ground SW Living Room
                c.putOriented(4, 1, 9, BlockId.SOFA_COUCH, BlockOrientation.FACING_NORTH)
                c.putOriented(5, 1, 9, BlockId.SOFA_COUCH, BlockOrientation.FACING_NORTH)
                c.put(2, 1, 8, BlockId.CDDA_BOOKSHELF)
                c.put(2, 1, 10, BlockId.SUPPLY_CRATE)
                c.put(4, 3, 9, BlockId.CEILING_LAMP)
                // Ground SE Bathroom
                c.putOriented(u1 - 1, 1, 8, BlockId.BATHTUB, BlockOrientation.FACING_WEST)
                c.putOriented(u1 - 1, 1, v1 - 1, BlockId.TOILET, BlockOrientation.FACING_WEST)
                c.putOriented(u1 - 2, 1, v1 - 1, BlockId.SINK, BlockOrientation.FACING_NORTH)
                c.put(u1 - 2, 3, 9, BlockId.CEILING_LAMP)
                // Upper-floor rooms (wall starts at v=6 so stair hall v=4 is 100% open!)
                c.partitionWallU(8, 6, v1 - 1, 5, 7, BlockId.DRYWALL, doorVs = listOf(8), saltBase = 2200)
                c.partitionWallV(7, u0 + 1, 7, 5, 7, BlockId.DRYWALL, doorUs = listOf(5), saltBase = 2220)
                // Stairwell safety guard rail along south drop edge (keeps top landing open)
                for (su in (u1 - 5)..(u1 - 3)) c.put(su, 5, v0 + 3, BlockId.FENCE)
                // Upper NW Master Bedroom (2x2 double bed)
                c.putBed(u0 + 1, 5, v0 + 1, BlockOrientation.FACING_SOUTH, isDouble = true)
                c.putOriented(u0 + 3, 5, v0 + 1, BlockId.DRESSER_CABINET, BlockOrientation.FACING_SOUTH)
                c.put(4, 7, 4, BlockId.CEILING_LAMP)
                // Upper SW Guest Bedroom (1x2 single bed)
                c.putBed(u0 + 1, 5, v1 - 2, BlockOrientation.FACING_EAST, isDouble = false)
                c.putOriented(u0 + 2, 5, v1 - 1, BlockId.DRESSER_CABINET, BlockOrientation.FACING_NORTH)
                c.put(u0 + 4, 5, v1 - 1, BlockId.SUPPLY_CRATE)
                c.put(5, 7, 9, BlockId.CEILING_LAMP)
                // Upper East Study
                c.putOriented(u1 - 2, 5, v1 - 1, BlockId.OFFICE_DESK, BlockOrientation.FACING_NORTH)
                c.putOriented(u1 - 2, 5, v1 - 2, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_SOUTH)
                c.put(u1 - 1, 5, 7, BlockId.CDDA_BOOKSHELF)
                c.put(u1 - 1, 5, 8, BlockId.METAL_LOCKER)
                c.put(11, 7, 9, BlockId.CEILING_LAMP)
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
            }
            1 -> {
                // Suburban Twin Houses: two separate gabled homes side-by-side along the street
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                val wOuter1 = BlockId.URBAN_BRICK
                val wOuter2 = if (rDet % 2 == 0) BlockId.DRYWALL else BlockId.CINDER_BLOCK
                // West house (single-story subdivided cottage)
                c.room(0, midU - 1, 2, d - 3, height = 4, outerWall = wOuter1, innerWall = BlockId.DRYWALL,
                    floor = floor, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = 2, doorWidth = 2, skylight = false)
                c.gabledRoof(0, midU - 1, 2, d - 3, baseY = 5, roofMat = BlockId.CINDER_BLOCK, gableMat = wOuter1)
                c.placeDoorInOpening(2, 1, d - 3, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2300, isExterior = true)
                c.placeDoorInOpening(3, 1, d - 3, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2301, isExterior = true)
                c.partitionWallV(7, 1, midU - 2, 1, 4, BlockId.DRYWALL, doorUs = listOf(4), saltBase = 2310)
                c.putBed(1, 1, 3, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putOriented(5, 1, 3, BlockId.DRESSER_CABINET, BlockOrientation.FACING_SOUTH)
                c.put(3, 1, 3, BlockId.METAL_LOCKER)
                c.putOriented(1, 1, 9, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                c.putOriented(5, 1, 9, BlockId.SOFA_COUCH, BlockOrientation.FACING_WEST)
                c.put(3, 1, 10, BlockId.WOODEN_TABLE)
                c.putOriented(2, 1, 10, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_EAST)
                c.put(3, 4, 4, BlockId.CEILING_LAMP)
                c.put(3, 4, 10, BlockId.CEILING_LAMP)
                c.putCurtainOrGlass(0, 2, 5, BlockOrientation.FACING_EAST, salt = 2320, curtainChance = 50)
                c.putCurtainOrGlass(0, 2, 10, BlockOrientation.FACING_EAST, salt = 2321, curtainChance = 50)
                c.fillRect(2, 3, 0, d - 2, d - 1, BlockId.SIDEWALK)
                // East house (two-story home with full 3-block second-floor headroom; stair at u=14, v=4..9 clear!)
                c.room(midU + 1, w - 1, 1, d - 3, height = 7, outerWall = wOuter2, innerWall = BlockId.DRYWALL,
                    floor = floor, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = midU + 3, doorWidth = 2, skylight = false)
                c.floorSlab(midU + 2, w - 2, 2, d - 4, y = 4, mat = BlockId.PLYWOOD_BARRICADE)
                c.staircase(
                    startU = w - 2,
                    startV = 8,
                    dirU = 0,
                    dirV = -1,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.WOOD_STAIRS,
                    headroomTopY = 7,
                )
                c.gabledRoof(midU + 1, w - 1, 1, d - 3, baseY = 8, roofMat = BlockId.URBAN_BRICK, gableMat = wOuter2)
                c.placeDoorInOpening(midU + 3, 1, d - 3, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2330, isExterior = true)
                c.placeDoorInOpening(midU + 4, 1, d - 3, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2331, isExterior = true)
                c.partitionWallV(6, midU + 2, w - 3, 1, 3, BlockId.DRYWALL, doorUs = listOf(midU + 3), saltBase = 2340)
                c.putOriented(midU + 2, 1, 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(w - 3, 1, 2, BlockId.TOILET, BlockOrientation.FACING_SOUTH)
                c.putOriented(midU + 2, 1, 9, BlockId.SOFA_COUCH, BlockOrientation.FACING_EAST)
                c.put(midU + 4, 1, 10, BlockId.WOODEN_TABLE)
                c.putOriented(midU + 4, 1, 11, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(midU + 3, 3, 9, BlockId.CEILING_LAMP)
                // Upper floor east house (3-block walls y=5..7 sealed flush to ceiling at y=8)
                c.partitionWallV(7, midU + 2, w - 3, 5, 7, BlockId.DRYWALL, doorUs = listOf(midU + 3), saltBase = 2350)
                c.put(w - 3, 5, 8, BlockId.FENCE)
                c.put(w - 3, 5, 6, BlockId.FENCE)
                c.putBed(midU + 2, 5, 2, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putOriented(midU + 2, 5, 4, BlockId.DRESSER_CABINET, BlockOrientation.FACING_EAST)
                c.putOriented(midU + 2, 5, 10, BlockId.OFFICE_DESK, BlockOrientation.FACING_EAST)
                c.putOriented(midU + 3, 5, 10, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_WEST)
                c.put(midU + 3, 7, 4, BlockId.CEILING_LAMP)
                c.put(midU + 3, 7, 10, BlockId.CEILING_LAMP)
                c.putCurtainOrGlass(w - 1, 2, 10, BlockOrientation.FACING_WEST, salt = 2360, curtainChance = 50)
                c.fillRect(midU + 3, midU + 4, 0, d - 2, d - 1, BlockId.SIDEWALK)
                // Rear shared yard fence
                for (u in 0 until w) c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
            }
            2 -> {
                // Two-Story Corner Townhouse (L-shape) with pitched roofs & porch (keep stair u=2, v=5..10 clear!)
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
                val u1 = (w * 2) / 3
                c.room(1, u1, 1, d - 3, height = 7, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = BlockId.AIR, doorU = 3, doorWidth = 2, skylight = false)
                c.floorSlab(2, u1 - 1, 2, d - 4, y = 4, mat = BlockId.PLYWOOD_BARRICADE)
                c.staircase(
                    startU = 2,
                    startV = 9,
                    dirU = 0,
                    dirV = -1,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.WOOD_STAIRS,
                    headroomTopY = 7,
                )
                c.gabledRoof(1, u1, 1, d - 3, baseY = 8, roofMat = roof, gableMat = outer)
                // Side wing garage / workshop sunroom
                c.room(u1, w - 2, midV - 1, d - 3, height = 4, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = BlockId.AIR, doorU = u1 + 1, doorWidth = 2, skylight = false)
                c.gabledRoof(u1, w - 2, midV - 1, d - 3, baseY = 5, roofMat = roof, gableMat = outer)
                // Exterior front doors + interior wing door
                c.placeDoorInOpening(3, 1, d - 3, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2400, isExterior = true)
                c.placeDoorInOpening(4, 1, d - 3, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2401, isExterior = true)
                c.placeDoorInOpening(u1 + 1, 1, d - 3, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2402, isExterior = true)
                c.placeDoorInOpening(u1 + 2, 1, d - 3, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2403, isExterior = true)
                c.placeDoorInOpening(u1, 1, midV + 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_WEST, salt = 2405, isExterior = false)
                // Ground floor rooms
                c.partitionWallU(6, 2, d - 5, 1, 3, BlockId.DRYWALL, doorVs = listOf(5, 9), saltBase = 2410)
                c.partitionWallV(6, 7, u1 - 1, 1, 3, BlockId.DRYWALL, doorUs = listOf(8), saltBase = 2420)
                c.putOriented(4, 1, 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(5, 1, 2, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.put(4, 1, 5, BlockId.WOODEN_TABLE)
                c.putOriented(4, 1, 6, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.putOriented(u1 - 1, 1, 2, BlockId.BATHTUB, BlockOrientation.FACING_WEST)
                c.putOriented(u1 - 1, 1, 4, BlockId.TOILET, BlockOrientation.FACING_WEST)
                c.putOriented(u1 - 1, 1, 5, BlockId.SINK, BlockOrientation.FACING_WEST)
                c.putOriented(8, 1, 10, BlockId.SOFA_COUCH, BlockOrientation.FACING_NORTH)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
                c.put(w - 3, 1, midV + 1, BlockId.IMPROVISED_WORKBENCH)
                c.put(4, 3, 4, BlockId.CEILING_LAMP)
                c.put(8, 3, 9, BlockId.CEILING_LAMP)
                c.put(u1 + 2, 3, midV + 2, BlockId.LAB_FLUORESCENT)
                // Upper floor rooms (3-block walls y=5..7 sealed flush to ceiling at y=8 + stairwell railing)
                c.partitionWallV(7, 4, u1 - 1, 5, 7, BlockId.DRYWALL, doorUs = listOf(6), saltBase = 2430)
                for (sv in 7..9) c.put(3, 5, sv, BlockId.FENCE)
                c.putBed(u1 - 2, 5, 2, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putOriented(u1 - 1, 5, 4, BlockId.DRESSER_CABINET, BlockOrientation.FACING_WEST)
                c.putOriented(u1 - 1, 5, 10, BlockId.OFFICE_DESK, BlockOrientation.FACING_WEST)
                c.putOriented(u1 - 2, 5, 10, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_EAST)
                c.put(6, 7, 4, BlockId.CEILING_LAMP)
                c.put(6, 7, 10, BlockId.CEILING_LAMP)
                c.putCurtainOrGlass(u1, 5, 4, BlockOrientation.FACING_WEST, salt = 2440, curtainChance = 55)
                c.fillRect(3, 4, 0, d - 2, d - 1, BlockId.SIDEWALK)
            }
            else -> {
                // Fortified Two-Story Compound (keep stair u=3, v=5..10 clear!)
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
                c.room(2, w - 3, 2, d - 3, height = 7, outerWall = BlockId.CINDER_BLOCK, innerWall = outer,
                    floor = floor, window = BlockId.PLYWOOD_BARRICADE, roof = BlockId.AIR,
                    doorU = midU, doorWidth = 2, skylight = false)
                c.floorSlab(3, w - 4, 3, d - 4, y = 4, mat = BlockId.PLYWOOD_BARRICADE)
                c.staircase(
                    startU = 3,
                    startV = 9,
                    dirU = 0,
                    dirV = -1,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.WOOD_STAIRS,
                    headroomTopY = 7,
                )
                c.gabledRoof(2, w - 3, 2, d - 3, baseY = 8, roofMat = BlockId.SCRAP_PANEL, gableMat = BlockId.CINDER_BLOCK)
                // Exterior reinforced doors (higher chance locked/barricaded!)
                c.placeDoorInOpening(midU, 1, d - 3, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2500, isExterior = true, isSecurity = true)
                c.placeDoorInOpening(midU + 1, 1, d - 3, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2501, isExterior = true, isSecurity = true)
                // Ground rooms: Commons + Kitchen + Locked Armory Closet
                c.partitionWallU(7, 3, d - 5, 1, 3, BlockId.CINDER_BLOCK, doorVs = listOf(6, 10), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2510)
                c.partitionWallV(7, 8, w - 4, 1, 3, BlockId.CINDER_BLOCK, doorUs = listOf(10), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2520, isSecurity = true)
                c.putOriented(w - 4, 1, 3, BlockId.METAL_LOCKER, BlockOrientation.FACING_WEST)
                c.put(w - 4, 1, 4, BlockId.SECURITY_SAFE)
                c.put(w - 4, 1, 5, BlockId.SUPPLY_CRATE)
                c.putOriented(5, 1, 3, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(6, 1, 3, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.put(5, 1, 9, BlockId.WOODEN_TABLE)
                c.putOriented(5, 1, 10, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(5, 3, 6, BlockId.CEILING_LAMP)
                c.put(10, 3, 5, BlockId.EMERGENCY_LIGHT_RED)
                c.put(10, 3, 10, BlockId.CEILING_LAMP)
                // Upper rooms: Quarters + Watch Room (3-block walls y=5..7 sealed flush to ceiling at y=8 + stair guard rail)
                c.partitionWallV(7, 5, w - 4, 5, 7, BlockId.DRYWALL, doorUs = listOf(8), saltBase = 2530)
                for (sv in 7..9) c.put(4, 5, sv, BlockId.FENCE)
                c.putBed(w - 4, 5, 3, BlockOrientation.FACING_WEST, isDouble = true)
                c.putOriented(w - 4, 5, 5, BlockId.DRESSER_CABINET, BlockOrientation.FACING_WEST)
                c.putOriented(w - 4, 5, 10, BlockId.OFFICE_DESK, BlockOrientation.FACING_WEST)
                c.putOriented(w - 5, 5, 10, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_EAST)
                c.put(9, 7, 4, BlockId.CEILING_LAMP)
                c.put(9, 7, 10, BlockId.CEILING_LAMP)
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
                // Continuous 3-Shop Roadside Strip Mall flush to the sidewalk with awnings, back stockrooms & doors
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
                // Exterior shop doors
                c.placeDoorInOpening(2, 1, d - 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2600, isExterior = true)
                c.placeDoorInOpening(3, 1, d - 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2601, isExterior = true)
                c.placeDoorInOpening(s1End + 2, 1, d - 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2602, isExterior = true)
                c.placeDoorInOpening(s1End + 3, 1, d - 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2603, isExterior = true)
                c.placeDoorInOpening(s2End + 2, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2604, isExterior = true)
                c.placeDoorInOpening(s2End + 3, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2605, isExterior = true)
                // Rear stockroom partitions with locked security doors
                c.partitionWallV(6, 1, s1End - 1, 1, 4, BlockId.DRYWALL, doorUs = listOf(2), saltBase = 2610)
                c.partitionWallV(6, s1End + 1, s2End - 1, 1, 4, BlockId.DRYWALL, doorUs = listOf(s1End + 2), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2620, isSecurity = true)
                c.partitionWallV(6, s2End + 1, w - 2, 1, 4, BlockId.DRYWALL, doorUs = listOf(s2End + 2), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2630, isSecurity = true)
                // Checkout counters & lighting
                c.putOriented(1, 1, 10, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                c.putOriented(s1End + 1, 1, 10, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                c.putOriented(s2End + 1, 1, 10, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                c.put(2, 4, 10, BlockId.LAB_FLUORESCENT)
                c.put(s1End + 2, 4, 10, BlockId.LAB_FLUORESCENT)
                c.put(s2End + 2, 4, 10, BlockId.LAB_FLUORESCENT)
                // Continuous storefront awning overhanging the road edge + front display glass windows
                for (u in 0 until w) {
                    c.put(u, 3, d - 1, BlockId.COMMERCIAL_AWNING)
                    c.put(u, 6, d - 2, BlockId.CINDER_BLOCK)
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
                c.putOriented(s1End - 1, 1, 2, BlockId.TOILET, BlockOrientation.FACING_SOUTH)
                c.putOriented(s1End - 2, 1, 2, BlockId.SINK, BlockOrientation.FACING_SOUTH)
                if (rDet % 2 == 0) {
                    c.put(w - 2, 1, d - 1, BlockId.GAS_PUMP)
                    c.put(1, 1, d - 1, BlockId.FUEL_BARREL)
                }
                c.fillRect(midU - 1, midU + 1, 7, 3, 5, BlockId.CORRUGATED_STEEL)
            }
            1 -> {
                // Two-Story Corner Store + Apartments Above (keep stair u=14, v=4..9 clear!)
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                c.room(0, w - 1, 1, d - 2, height = 8, outerWall = outer, innerWall = inner,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 1, doorWidth = 2, skylight = false)
                for (u in 0 until w) {
                    c.put(u, 3, d - 1, BlockId.COMMERCIAL_AWNING)
                    c.put(u, 10, d - 2, outer)
                    c.put(u, 10, 1, outer)
                }
                for (u in 2..(w - 3) step 2) {
                    if (u !in (midU - 1)..midU) {
                        c.put(u, 1, d - 2, BlockId.CRACKED_GLASS)
                        c.put(u, 2, d - 2, BlockId.CRACKED_GLASS)
                    }
                    c.putCurtainOrGlass(u, 6, d - 2, BlockOrientation.FACING_NORTH, salt = 2700 + u, curtainChance = 45)
                    c.putCurtainOrGlass(u, 7, d - 2, BlockOrientation.FACING_NORTH, salt = 2720 + u, curtainChance = 45)
                    c.putCurtainOrGlass(u, 6, 1, BlockOrientation.FACING_SOUTH, salt = 2740 + u, curtainChance = 45)
                }
                c.floorSlab(1, w - 2, 2, d - 3, y = 4, mat = BlockId.CINDER_BLOCK)
                c.staircase(
                    startU = w - 2,
                    startV = 8,
                    dirU = 0,
                    dirV = -1,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.COBBLE_STAIRS,
                    headroomTopY = 7,
                )
                // Exterior storefront doors
                c.placeDoorInOpening(midU - 1, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2760, isExterior = true)
                c.placeDoorInOpening(midU, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2761, isExterior = true)
                // Ground retail: sales floor + locked rear stockroom
                c.partitionWallV(6, 1, w - 3, 1, 3, BlockId.DRYWALL, doorUs = listOf(4, 10), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2770, isSecurity = true)
                c.putOriented(4, 1, 10, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(5, 1, 10, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.put(2, 1, 3, BlockId.STORE_SHELF)
                c.put(3, 1, 3, BlockId.STORE_SHELF)
                c.put(w - 4, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(4, 3, 10, BlockId.LAB_FLUORESCENT)
                c.put(10, 3, 10, BlockId.LAB_FLUORESCENT)
                // Upper apartment: Bedroom + Bath + Living/Kitchen
                c.partitionWallU(7, 2, d - 3, 5, 7, BlockId.DRYWALL, doorVs = listOf(5, 10), saltBase = 2780)
                c.partitionWallV(7, 1, 6, 5, 7, BlockId.DRYWALL, doorUs = listOf(4), saltBase = 2790)
                c.putBed(1, 5, 2, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putOriented(3, 5, 2, BlockId.DRESSER_CABINET, BlockOrientation.FACING_SOUTH)
                c.put(2, 5, 2, BlockId.METAL_LOCKER)
                c.putOriented(1, 5, 9, BlockId.BATHTUB, BlockOrientation.FACING_EAST)
                c.putOriented(1, 5, 12, BlockId.TOILET, BlockOrientation.FACING_EAST)
                c.putOriented(2, 5, 12, BlockId.SINK, BlockOrientation.FACING_NORTH)
                c.putOriented(9, 5, 10, BlockId.SOFA_COUCH, BlockOrientation.FACING_NORTH)
                c.putOriented(9, 5, 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(10, 5, 2, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.put(w - 4, 5, 3, BlockId.SUPPLY_CRATE)
                c.put(4, 7, 4, BlockId.CEILING_LAMP)
                c.put(4, 7, 10, BlockId.CEILING_LAMP)
                c.put(10, 7, 10, BlockId.CEILING_LAMP)
            }
            2 -> {
                // Mid-Rise Office Building (3 floors; keep U-stairwell u=5..11, v=3..5 100% clear on ALL floors!)
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
                c.room(1, w - 2, 1, d - 2, height = 10, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = BlockId.CINDER_BLOCK,
                    doorU = midU - 1, doorWidth = 2, skylight = false)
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
                c.floorSlab(2, w - 3, 2, d - 3, y = 4, mat = BlockId.CINDER_BLOCK)
                c.floorSlab(2, w - 3, 2, d - 3, y = 7, mat = BlockId.CINDER_BLOCK)
                // Stacked U-shaped office stairwell connecting floors 1 -> 2 -> 3
                c.staircase(
                    startU = 6,
                    startV = 3,
                    dirU = 1,
                    dirV = 0,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.COBBLE_STAIRS,
                    headroomTopY = 6,
                )
                for (y in 5..6) c.put(10, y, 4, BlockId.AIR)
                c.staircase(
                    startU = 9,
                    startV = 5,
                    dirU = -1,
                    dirV = 0,
                    bottomFloorY = 4,
                    topFloorY = 7,
                    stairBlock = BlockId.COBBLE_STAIRS,
                    headroomTopY = 10,
                )
                // Exterior office entrance doors
                c.placeDoorInOpening(midU - 1, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2800, isExterior = true)
                c.placeDoorInOpening(midU, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2801, isExterior = true)
                // Floor 1: Reception Lobby, Restroom & Locked Storage
                c.partitionWallV(7, 2, w - 3, 1, 3, BlockId.DRYWALL, doorUs = listOf(5, 11), saltBase = 2810)
                c.partitionWallU(9, 8, d - 3, 1, 3, BlockId.DRYWALL, doorVs = listOf(10), saltBase = 2820)
                c.putOriented(4, 1, 9, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(4, 1, 10, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.putOriented(2, 1, 12, BlockId.SOFA_COUCH, BlockOrientation.FACING_EAST)
                c.putOriented(w - 3, 1, 12, BlockId.TOILET, BlockOrientation.FACING_WEST)
                c.putOriented(w - 4, 1, 12, BlockId.SINK, BlockOrientation.FACING_NORTH)
                c.put(2, 1, 2, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, 2, BlockId.METAL_LOCKER)
                c.put(5, 3, 10, BlockId.LAB_FLUORESCENT)
                c.put(11, 3, 10, BlockId.LAB_FLUORESCENT)
                // Floor 2: Break Room + Manager Office (Safe & Terminal)
                c.partitionWallV(7, 2, w - 3, 5, 6, BlockId.DRYWALL, doorUs = listOf(4, 11), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2830, isSecurity = true)
                c.partitionWallU(8, 8, d - 3, 5, 6, BlockId.DRYWALL, saltBase = 2840)
                c.putOriented(2, 5, 9, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                c.put(4, 5, 10, BlockId.WOODEN_TABLE)
                c.putOriented(4, 5, 11, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(2, 5, d - 4, BlockId.SUPPLY_CRATE)
                c.putOriented(w - 4, 5, 10, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(w - 4, 5, 9, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_SOUTH)
                c.put(w - 3, 5, d - 4, BlockId.SECURITY_SAFE)
                c.put(w - 4, 5, d - 4, BlockId.COMPUTER_TERMINAL)
                c.put(5, 6, 10, BlockId.LAB_FLUORESCENT)
                c.put(11, 6, 10, BlockId.LAB_FLUORESCENT)
                // Floor 3: Executive Suite + Archive
                c.partitionWallV(7, 2, w - 3, 8, 10, BlockId.DRYWALL, doorUs = listOf(4, 11), saltBase = 2850)
                c.partitionWallU(8, 8, d - 3, 8, 10, BlockId.DRYWALL, saltBase = 2860)
                c.putOriented(3, 8, 10, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(3, 8, 9, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_SOUTH)
                c.putOriented(5, 8, 12, BlockId.SOFA_COUCH, BlockOrientation.FACING_NORTH)
                c.put(2, 8, 12, BlockId.CDDA_BOOKSHELF)
                c.put(w - 3, 8, d - 4, BlockId.STORE_SHELF)
                c.put(w - 3, 8, 9, BlockId.METAL_LOCKER)
                c.put(5, 10, 10, BlockId.LAB_FLUORESCENT)
                c.put(11, 10, 10, BlockId.LAB_FLUORESCENT)
                // Rooftop mechanical unit
                c.fillRect(3, 7, 12, 3, 7, BlockId.CORRUGATED_STEEL)
                c.fillRect(3, 7, 13, 3, 7, BlockId.SCRAP_PANEL)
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
                c.placeDoorInOpening(2, 1, d - 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2900, isExterior = true)
                c.placeDoorInOpening(3, 1, d - 2, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 2901, isExterior = true)
                c.placeDoorInOpening(w - 4, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2902, isExterior = true)
                c.placeDoorInOpening(w - 3, 1, d - 2, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 2903, isExterior = true)
                // Diner kitchen partition behind counter
                c.partitionWallV(6, 1, midU - 1, 1, 4, BlockId.DRYWALL, doorUs = listOf(5), saltBase = 2910)
                c.putOriented(2, 1, 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(3, 1, 2, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.putOriented(4, 1, 2, BlockId.SINK, BlockOrientation.FACING_SOUTH)
                for (u in 2..(midU - 2)) c.putOriented(u, 1, midV, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.put(2, 1, d - 4, BlockId.WOODEN_TABLE)
                c.putOriented(2, 1, d - 5, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_SOUTH)
                c.put(4, 1, d - 4, BlockId.WOODEN_TABLE)
                c.putOriented(4, 1, d - 5, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_SOUTH)
                c.put(4, 4, 10, BlockId.CEILING_LAMP)
                c.put(4, 4, 3, BlockId.LAB_FLUORESCENT)
                // Shop locked backroom partition
                c.partitionWallV(6, midU + 1, w - 2, 1, 5, BlockId.DRYWALL, doorUs = listOf(midU + 3), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 2920, isSecurity = true)
                c.putOriented(midU + 1, 1, 10, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_EAST)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 2, 1, 3, BlockId.TOOL_BIN)
                c.put(midU + 3, 4, 10, BlockId.LAB_FLUORESCENT)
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
                // Elevated steel catwalk inside factory bay + west stair access
                c.fillRect(1, w - 2, 5, 4, 5, BlockId.SCRAP_PANEL)
                c.staircase(
                    startU = 1,
                    startV = 10,
                    dirU = 0,
                    dirV = -1,
                    bottomFloorY = 0,
                    topFloorY = 5,
                    stairBlock = BlockId.COBBLE_STAIRS,
                    headroomTopY = 8,
                )
                // Heavy assembly crates & tool racks
                c.put(2, 1, d - 4, BlockId.TOOL_BIN)
                c.put(3, 1, d - 4, BlockId.SUPPLY_CRATE)
                c.put(3, 2, d - 4, BlockId.SUPPLY_CRATE)
                c.put(midU, 1, midV, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, 2, BlockId.FUEL_BARREL)
                c.put(w - 4, 1, 2, BlockId.FUEL_BARREL)
                c.put(2, 1, 4, BlockId.SINK)
                // Corner Foreman Office & Locker/Restroom (keeps catwalk stair u=1,v=5..11 clear!)
                c.partitionWallU(10, 7, d - 2, 1, 3, BlockId.CINDER_BLOCK, doorVs = listOf(8, 12), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 3010)
                c.partitionWallV(10, 11, w - 2, 1, 3, BlockId.DRYWALL, saltBase = 3020)
                c.fillRect(10, w - 2, 4, 7, d - 2, BlockId.CORRUGATED_STEEL)
                c.putOriented(w - 3, 1, d - 3, BlockId.OFFICE_DESK, BlockOrientation.FACING_WEST)
                c.putOriented(w - 4, 1, d - 3, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_EAST)
                c.put(w - 2, 1, 11, BlockId.COMPUTER_TERMINAL)
                c.putOriented(w - 2, 1, 8, BlockId.TOILET, BlockOrientation.FACING_WEST)
                c.put(w - 4, 1, 8, BlockId.METAL_LOCKER)
                c.put(12, 3, 12, BlockId.LAB_FLUORESCENT)
                c.put(12, 3, 8, BlockId.LAB_FLUORESCENT)
            }
            1 -> {
                // Tall Steel Warehouse: pitched gable metal roof, dual loading docks, towering racks
                c.room(0, w - 1, 0, d - 1, height = 7, outerWall = BlockId.CORRUGATED_STEEL, innerWall = BlockId.CINDER_BLOCK,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = midU - 2, doorWidth = 4, doorOnNorth = true, skylight = false)
                c.gabledRoof(0, w - 1, 0, d - 1, baseY = 8, roofMat = BlockId.SCRAP_PANEL, gableMat = BlockId.CORRUGATED_STEEL, ceilingMat = BlockId.AIR)
                for (u in (midU - 3)..(midU + 3)) c.put(u, 4, d - 1, BlockId.SCRAP_PANEL)
                c.put(2, 1, 3, BlockId.TOOL_BIN)
                c.put(3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(3, 2, 3, BlockId.SUPPLY_CRATE)
                c.put(3, 3, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 2, 3, BlockId.SUPPLY_CRATE)
                // Receiving Office (SW) & Locked Security Cage (SE)
                c.partitionWallU(5, 10, d - 2, 1, 3, BlockId.DRYWALL, doorVs = listOf(12), saltBase = 3050)
                c.partitionWallV(10, 1, 4, 1, 3, BlockId.DRYWALL, saltBase = 3055)
                c.fillRect(1, 5, 4, 10, d - 2, BlockId.SCRAP_PANEL)
                c.put(2, 1, d - 4, BlockId.COMPUTER_TERMINAL)
                c.putOriented(3, 1, d - 4, BlockId.OFFICE_DESK, BlockOrientation.FACING_NORTH)
                c.putOriented(3, 1, d - 3, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(3, 3, 12, BlockId.LAB_FLUORESCENT)
                c.partitionWallU(10, 10, d - 2, 1, 3, BlockId.CINDER_BLOCK, doorVs = listOf(12), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 3060, isSecurity = true)
                c.partitionWallV(10, 11, w - 2, 1, 3, BlockId.CINDER_BLOCK, saltBase = 3065)
                c.fillRect(10, w - 2, 4, 10, d - 2, BlockId.SCRAP_PANEL)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
                c.put(w - 4, 1, d - 4, BlockId.METAL_LOCKER)
                c.put(w - 5, 1, d - 4, BlockId.SECURITY_SAFE)
                c.put(12, 3, 12, BlockId.EMERGENCY_LIGHT_RED)
            }
            2 -> {
                // Two-Story Manufacturing Plant (keep stair u=1, v=4..9 clear!)
                c.room(0, w - 1, 1, d - 1, height = 8, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.CORRUGATED_STEEL,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 2, doorWidth = 4, doorOnNorth = false, skylight = false)
                c.floorSlab(1, w - 2, 2, d - 2, y = 4, mat = BlockId.INDUSTRIAL_FLOOR)
                c.staircase(
                    startU = 1,
                    startV = 8,
                    dirU = 0,
                    dirV = -1,
                    bottomFloorY = 0,
                    topFloorY = 4,
                    stairBlock = BlockId.COBBLE_STAIRS,
                    headroomTopY = 7,
                )
                c.smokestack(w - 3, 2, baseY = 1, topY = 17, mat = BlockId.URBAN_BRICK, trimMat = BlockId.CINDER_BLOCK)
                c.fillRect(2, 5, 10, 3, 6, BlockId.CORRUGATED_STEEL)
                c.put(3, 1, 3, BlockId.TOOL_BIN)
                c.put(4, 1, 3, BlockId.TOOL_BIN)
                // Ground restroom / office enclosure
                c.partitionWallU(10, 10, d - 2, 1, 3, BlockId.CINDER_BLOCK, doorVs = listOf(12), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 3100)
                c.partitionWallV(10, 11, w - 2, 1, 3, BlockId.CINDER_BLOCK, saltBase = 3105)
                c.putOriented(w - 3, 1, d - 3, BlockId.TOILET, BlockOrientation.FACING_WEST)
                c.putOriented(w - 4, 1, d - 3, BlockId.SINK, BlockOrientation.FACING_NORTH)
                c.put(12, 3, 12, BlockId.LAB_FLUORESCENT)
                // Upper floor: Control Room + Locked Lab/Vault
                c.partitionWallU(7, 10, d - 2, 5, 7, BlockId.DRYWALL, doorVs = listOf(12), saltBase = 3110)
                c.partitionWallV(10, 2, 6, 5, 7, BlockId.DRYWALL, saltBase = 3115)
                c.put(3, 5, d - 4, BlockId.COMPUTER_TERMINAL)
                c.putOriented(4, 5, d - 4, BlockId.OFFICE_DESK, BlockOrientation.FACING_NORTH)
                c.putOriented(4, 5, d - 3, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(4, 7, 12, BlockId.LAB_FLUORESCENT)
                c.partitionWallU(10, 10, d - 2, 5, 7, BlockId.CINDER_BLOCK, doorVs = listOf(12), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 3120, isSecurity = true)
                c.partitionWallV(10, 11, w - 2, 5, 7, BlockId.CINDER_BLOCK, saltBase = 3125)
                c.put(w - 5, 5, d - 4, BlockId.SUPPLY_CRATE)
                c.put(w - 4, 5, d - 4, BlockId.METAL_LOCKER)
                c.put(w - 3, 5, d - 4, BlockId.SECURITY_SAFE)
                c.put(12, 7, 12, BlockId.LAB_FLUORESCENT)
                if (rDet % 2 == 0) {
                    for (u in 0 until w) c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                }
            }
            else -> {
                // Mechanic Garage & Scrap Yard: tall open service bay, fenced yard, office & locked tool room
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
                c.placeDoorInOpening(3, 1, 6, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 3150, isExterior = false)
                c.put(2, 1, 3, BlockId.METAL_LOCKER)
                c.putOriented(4, 1, 3, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(4, 1, 4, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(3, 3, 4, BlockId.CEILING_LAMP)
                // Locked tool room beside office
                c.partitionWallU(5, 7, 10, 1, 3, BlockId.CINDER_BLOCK, doorVs = listOf(8), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 3160, isSecurity = true)
                c.partitionWallV(10, 2, 4, 1, 3, BlockId.CINDER_BLOCK, saltBase = 3165)
                c.fillRect(1, 5, 4, 7, 10, BlockId.CINDER_BLOCK)
                c.put(2, 1, 8, BlockId.TOOL_BIN)
                c.put(3, 1, 8, BlockId.METAL_LOCKER)
                c.put(3, 3, 8, BlockId.LAB_FLUORESCENT)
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
                c.placeDoorInOpening(3, 1, 5, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 3200, isExterior = true)
                c.putOriented(2, 1, 3, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.put(3, 3, 3, BlockId.CEILING_LAMP)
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
