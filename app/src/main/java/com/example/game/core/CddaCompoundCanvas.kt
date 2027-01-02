package com.example.game.core

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Dispatcher and reusable architectural primitive kit for multi-lot POIs (`1x1` up to `3x3`),
 * irregular L/U/T/H wings, courtyards, loading bays, parking aprons, fenced yards, stepped roofs,
 * cooling towers, and reactor containment domes.
 *
 * Every write is strictly clipped to the active chunk column by [clipPut] / [clipState],
 * ensuring seamless, order-independent generation across 16x16 chunk borders.
 */
object CddaPoiCompoundBuilder {

    /** Unified dispatcher invoked once per intersecting [PoiCompound] per generated chunk column. */
    fun stampCompound(
        worldSeed: Long,
        compound: PoiCompound,
        clipPut: (Int, Int, Int, Byte) -> Unit,
        clipState: ((Int, Int, Int, Int) -> Unit)? = null,
    ) {
        val c = CompoundCanvas(
            lotMinX = compound.worldLotMinX,
            lotMaxX = compound.worldLotMaxX,
            lotMinZ = compound.worldLotMinZ,
            lotMaxZ = compound.worldLotMaxZ,
            rotation = compound.rotation,
            clipPut = clipPut,
            clipState = clipState,
            seed = worldSeed,
        )
        val v = compound.shapeVariant
        when (compound.special) {
            OvermapSpecialKind.PHARMACY -> CddaTownAndCivicPois.stampPharmacy(c, v)
            OvermapSpecialKind.GUN_STORE -> CddaTownAndCivicPois.stampGunStore(c, v)
            OvermapSpecialKind.HARDWARE_STORE -> CddaTownAndCivicPois.stampHardwareStore(c, v)
            OvermapSpecialKind.LIBRARY -> CddaTownAndCivicPois.stampLibrary(c, v)
            OvermapSpecialKind.CHURCH -> CddaTownAndCivicPois.stampChurch(c, v)
            OvermapSpecialKind.POLICE_STATION -> CddaTownAndCivicPois.stampPoliceStation(c, v)
            OvermapSpecialKind.FIRE_STATION -> CddaTownAndCivicPois.stampFireStation(c, v)
            OvermapSpecialKind.SCHOOL -> CddaFlagshipPois.stampSchool(c, v)
            OvermapSpecialKind.SHOPPING_MALL -> CddaFlagshipPois.stampShoppingMall(c, v)
            OvermapSpecialKind.PRISON -> CddaFlagshipPois.stampPrison(c, v)
            OvermapSpecialKind.MINE -> CddaFlagshipPois.stampMine(c, compound, v)
            OvermapSpecialKind.LANDFILL -> CddaFlagshipPois.stampLandfill(c, v)
            OvermapSpecialKind.NUCLEAR_PLANT -> CddaFlagshipPois.stampNuclearPlant(c, v)
            else -> Unit
        }
    }

    /** Multi-lot rotated canvas covering arbitrary merged block rectangles (e.g., 16x16 up to 74x74+). */
    internal class CompoundCanvas(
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

        fun fillRect(u0: Int, u1: Int, y: Int, v0: Int, v1: Int, id: Byte) {
            val loU = u0.coerceAtLeast(0)
            val hiU = u1.coerceAtMost(sizeU - 1)
            val loV = v0.coerceAtLeast(0)
            val hiV = v1.coerceAtMost(sizeV - 1)
            for (v in loV..hiV) {
                for (u in loU..hiU) put(u, y, v, id)
            }
        }

        fun fillBox(u0: Int, u1: Int, y0: Int, y1: Int, v0: Int, v1: Int, id: Byte) {
            val loU = u0.coerceAtLeast(0)
            val hiU = u1.coerceAtMost(sizeU - 1)
            val loV = v0.coerceAtLeast(0)
            val hiV = v1.coerceAtMost(sizeV - 1)
            for (y in y0..y1) {
                for (v in loV..hiV) {
                    for (u in loU..hiU) put(u, y, v, id)
                }
            }
        }

        fun carveAir(u0: Int, u1: Int, y0: Int, y1: Int, v0: Int, v1: Int) =
            fillBox(u0, u1, y0, y1, v0, v1, BlockId.AIR)

        fun putOriented(u: Int, y: Int, v: Int, blockId: Byte, localFacing: Int, extraStateBits: Int = 0) {
            if (u !in 0 until sizeU || v !in 0 until sizeV) return
            val wx = worldX(u, v)
            val wz = worldZ(u, v)
            val worldFacing = (localFacing + (rotation and 3)) and 3
            clipPut(wx, y, wz, blockId)
            clipState?.invoke(wx, y, wz, BlockOrientation.withFacing(extraStateBits, worldFacing))
        }

        fun putStair(u: Int, y: Int, v: Int, stairBlock: Byte, localFacing: Int) =
            putOriented(u, y, v, stairBlock, localFacing)

        fun putDoor(u: Int, y: Int, v: Int, doorBlock: Byte, localFacing: Int, stateBits: Int = 0) {
            if (u !in 0 until sizeU || v !in 0 until sizeV) return
            putOriented(u, y, v, doorBlock, localFacing, BlockOrientation.withDoorUpperHalf(stateBits, false))
            putOriented(u, y + 1, v, doorBlock, localFacing, BlockOrientation.withDoorUpperHalf(stateBits, true))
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
            forceLocked: Boolean = false,
        ) {
            val isMetal = doorBlock == BlockId.BUNKER_DOOR || doorBlock == BlockId.IRON_DOOR
            val roll = hash(u + y * 13, v, salt) % 100
            val bits: Int? = when {
                forceLocked -> BlockOrientation.DOOR_LOCKED_BIT
                isMetal && isSecurity -> if (roll < 20) 0 else BlockOrientation.DOOR_LOCKED_BIT
                isMetal -> if (roll < 48) 0 else BlockOrientation.DOOR_LOCKED_BIT
                isSecurity -> when {
                    roll < 22 -> 0
                    roll < 75 -> BlockOrientation.DOOR_LOCKED_BIT
                    else -> BlockOrientation.DOOR_LOCKED_BIT or BlockOrientation.DOOR_BARRICADED_BIT
                }
                isExterior -> when {
                    roll < 46 -> 0
                    roll < 60 -> null
                    roll < 82 -> BlockOrientation.DOOR_LOCKED_BIT
                    else -> BlockOrientation.DOOR_LOCKED_BIT or BlockOrientation.DOOR_BARRICADED_BIT
                }
                else -> when {
                    roll < 66 -> 0
                    roll < 82 -> null
                    roll < 96 -> BlockOrientation.DOOR_LOCKED_BIT
                    else -> BlockOrientation.DOOR_LOCKED_BIT or BlockOrientation.DOOR_BARRICADED_BIT
                }
            }
            if (bits == null) {
                put(u, y, v, BlockId.AIR)
                put(u, y + 1, v, BlockId.AIR)
            } else {
                putDoor(u, y, v, doorBlock, localFacing, bits)
            }
        }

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

        fun hash(u: Int, v: Int, salt: Int): Int {
            var h = seed xor (worldX(u, v).toLong() * 374761393L) xor (worldZ(u, v).toLong() * 668265263L) xor (salt.toLong() * 2147483647L)
            h = (h xor (h ushr 13)) * 1274126177L
            h = h xor (h ushr 16)
            return (h and 0x7FFFFFFFL).toInt()
        }

        /**
         * Builds a multi-story or single-story enclosed architectural wing with optional parapet rim,
         * glass skylight opening, window rhythm, and exterior door cutouts.
         */
        fun buildWing(
            u0: Int,
            u1: Int,
            v0: Int,
            v1: Int,
            height: Int,
            outerWall: Byte,
            floor: Byte,
            roof: Byte,
            baseY: Int = 0,
            window: Byte = BlockId.CRACKED_GLASS,
            windowStride: Int = 3,
            skylight: Boolean = false,
            parapet: Boolean = true,
            doorSouthU: Int? = null,
            doorNorthU: Int? = null,
            doorWestV: Int? = null,
            doorEastV: Int? = null,
            doorWidth: Int = 2,
            doorBlock: Byte = BlockId.WOOD_DOOR,
            doorSecurity: Boolean = false,
            openSouthSpan: IntRange? = null,
        ) {
            if (u1 <= u0 || v1 <= v0 || height < 2) return
            val topY = baseY + height + 1
            for (v in v0..v1) {
                for (u in u0..u1) {
                    val onU = u == u0 || u == u1
                    val onV = v == v0 || v == v1
                    val corner = onU && onV
                    put(u, baseY, v, floor)
                    val roofHere = if (skylight && u in (u0 + 2)..(u1 - 2) && v in (v0 + 2)..(v1 - 2) && ((u + v) % 4 != 0)) {
                        BlockId.CRACKED_GLASS
                    } else {
                        roof
                    }
                    put(u, topY, v, roofHere)
                    if (parapet && (onU || onV)) {
                        put(u, topY + 1, v, if (corner) outerWall else BlockId.CINDER_BLOCK)
                    }

                    val inSouthDoor = v == v1 && doorSouthU != null && u in doorSouthU until (doorSouthU + doorWidth)
                    val inNorthDoor = v == v0 && doorNorthU != null && u in doorNorthU until (doorNorthU + doorWidth)
                    val inWestDoor = u == u0 && doorWestV != null && v in doorWestV until (doorWestV + doorWidth)
                    val inEastDoor = u == u1 && doorEastV != null && v in doorEastV until (doorEastV + doorWidth)
                    val inOpenSouth = v == v1 && openSouthSpan != null && u in openSouthSpan

                    for (y in (baseY + 1) until topY) {
                        if (!onU && !onV) {
                            put(u, y, v, BlockId.AIR)
                        } else if (inOpenSouth && y in (baseY + 1)..(baseY + 3)) {
                            put(u, y, v, BlockId.AIR)
                        } else if ((inSouthDoor || inNorthDoor || inWestDoor || inEastDoor) && y in (baseY + 1)..(baseY + 2)) {
                            put(u, y, v, BlockId.AIR)
                        } else {
                            val localY = y - baseY
                            val isWinBand = window != BlockId.AIR && (localY % 4 == 2) && !corner &&
                                ((onV && windowStride > 0 && (u - u0) % windowStride == 1) ||
                                    (onU && windowStride > 0 && (v - v0) % windowStride == 1))
                            put(u, y, v, if (isWinBand) window else outerWall)
                        }
                    }
                }
            }
            // Place interactive doors into openings
            doorSouthU?.let { du ->
                for (u in du until (du + doorWidth)) {
                    placeDoorInOpening(u, baseY + 1, v1, doorBlock, BlockOrientation.FACING_SOUTH, 701 + u, isExterior = true, isSecurity = doorSecurity)
                }
            }
            doorNorthU?.let { du ->
                for (u in du until (du + doorWidth)) {
                    placeDoorInOpening(u, baseY + 1, v0, doorBlock, BlockOrientation.FACING_NORTH, 731 + u, isExterior = true, isSecurity = doorSecurity)
                }
            }
            doorWestV?.let { dv ->
                for (v in dv until (dv + doorWidth)) {
                    placeDoorInOpening(u0, baseY + 1, v, doorBlock, BlockOrientation.FACING_WEST, 761 + v, isExterior = true, isSecurity = doorSecurity)
                }
            }
            doorEastV?.let { dv ->
                for (v in dv until (dv + doorWidth)) {
                    placeDoorInOpening(u1, baseY + 1, v, doorBlock, BlockOrientation.FACING_EAST, 791 + v, isExterior = true, isSecurity = doorSecurity)
                }
            }
        }

        /** Adds an interior slab floor with a clean stair cutout region. */
        fun addFloorDeck(u0: Int, u1: Int, v0: Int, v1: Int, y: Int, slab: Byte, openU: IntRange? = null, openV: IntRange? = null) {
            for (v in v0..v1) {
                for (u in u0..u1) {
                    if (openU != null && openV != null && u in openU && v in openV) {
                        put(u, y, v, BlockId.AIR)
                    } else {
                        put(u, y, v, slab)
                    }
                }
            }
        }

        /** Connects two vertical floors with a straight climbable stair run. */
        fun buildStairRun(u: Int, vStart: Int, yStart: Int, rise: Int, stairBlock: Byte = BlockId.COBBLE_STAIRS) {
            for (i in 0 until rise) {
                val vy = yStart + i
                val vv = vStart + i
                put(u, vy, vv, BlockId.AIR)
                put(u, vy + 1, vv, BlockId.AIR)
                put(u, vy + 2, vv, BlockId.AIR)
                putStair(u, vy, vv, stairBlock, BlockOrientation.FACING_NORTH)
            }
        }

        /** Draws an interior partition wall along V (fixed U) with doorway openings. */
        fun partitionWallU(
            u: Int,
            v0: Int,
            v1: Int,
            y0: Int,
            y1: Int,
            mat: Byte,
            doorVs: List<Int> = emptyList(),
            doorBlock: Byte = BlockId.WOOD_DOOR,
            isSecurity: Boolean = false,
            forceLocked: Boolean = false,
        ) {
            for (v in v0..v1) {
                if (v in doorVs) {
                    for (y in y0..y1) put(u, y, v, if (y >= y0 + 2) mat else BlockId.AIR)
                    placeDoorInOpening(u, y0, v, doorBlock, BlockOrientation.FACING_WEST, 811 + u * 7 + v, isExterior = false, isSecurity = isSecurity, forceLocked = forceLocked)
                } else {
                    for (y in y0..y1) put(u, y, v, mat)
                }
            }
        }

        /** Draws an interior partition wall along U (fixed V) with doorway openings. */
        fun partitionWallV(
            v: Int,
            u0: Int,
            u1: Int,
            y0: Int,
            y1: Int,
            mat: Byte,
            doorUs: List<Int> = emptyList(),
            doorBlock: Byte = BlockId.WOOD_DOOR,
            isSecurity: Boolean = false,
            forceLocked: Boolean = false,
        ) {
            for (u in u0..u1) {
                if (u in doorUs) {
                    for (y in y0..y1) put(u, y, v, if (y >= y0 + 2) mat else BlockId.AIR)
                    placeDoorInOpening(u, y0, v, doorBlock, BlockOrientation.FACING_SOUTH, 853 + u * 11 + v, isExterior = false, isSecurity = isSecurity, forceLocked = forceLocked)
                } else {
                    for (y in y0..y1) put(u, y, v, mat)
                }
            }
        }

        /** Draws an asphalt parking apron with painted stall stripes and occasional curb lights. */
        fun drawParkingLot(u0: Int, u1: Int, v0: Int, v1: Int, aisleOrientationAlongU: Boolean = true) {
            fillRect(u0, u1, 0, v0, v1, BlockId.ASPHALT)
            if (aisleOrientationAlongU) {
                val midV = (v0 + v1) / 2
                for (u in (u0 + 2)..(u1 - 2)) {
                    if ((u - u0) % 4 == 0) {
                        for (v in (v0 + 1) until (midV - 1)) put(u, 0, v, BlockId.ASPHALT_STRIPE)
                        for (v in (midV + 2) until v1) put(u, 0, v, BlockId.ASPHALT_STRIPE)
                    }
                    if ((u - u0) % 10 == 5) {
                        put(u, 1, midV, BlockId.AIR)
                        put(u, 1, v0, BlockId.IRON_BLOCK)
                        put(u, 2, v0, BlockId.IRON_BLOCK)
                        put(u, 3, v0, BlockId.CEILING_LAMP)
                    }
                }
            } else {
                val midU = (u0 + u1) / 2
                for (v in (v0 + 2)..(v1 - 2)) {
                    if ((v - v0) % 4 == 0) {
                        for (u in (u0 + 1) until (midU - 1)) put(u, 0, v, BlockId.ASPHALT_STRIPE)
                        for (u in (midU + 2) until u1) put(u, 0, v, BlockId.ASPHALT_STRIPE)
                    }
                }
            }
        }

        /** Draws a perimeter security fence/wall ring with gates and optional corner guard towers. */
        fun drawPerimeterRing(
            u0: Int,
            u1: Int,
            v0: Int,
            v1: Int,
            height: Int,
            mat: Byte = BlockId.CHAINLINK_FENCE,
            capMat: Byte = BlockId.IRON_BLOCK,
            southGateSpan: IntRange? = null,
            northGateSpan: IntRange? = null,
            doubleRing: Boolean = false,
            guardTowers: Boolean = false,
        ) {
            fun ringAt(ru0: Int, ru1: Int, rv0: Int, rv1: Int, h: Int) {
                for (u in ru0..ru1) {
                    val inSouthGate = southGateSpan != null && u in southGateSpan
                    val inNorthGate = northGateSpan != null && u in northGateSpan
                    if (!inSouthGate) {
                        for (y in 1..h) put(u, y, rv1, if (y == h && capMat != BlockId.AIR) capMat else mat)
                    }
                    if (!inNorthGate) {
                        for (y in 1..h) put(u, y, rv0, if (y == h && capMat != BlockId.AIR) capMat else mat)
                    }
                }
                for (v in rv0..rv1) {
                    for (y in 1..h) {
                        put(ru0, y, v, if (y == h && capMat != BlockId.AIR) capMat else mat)
                        put(ru1, y, v, if (y == h && capMat != BlockId.AIR) capMat else mat)
                    }
                }
            }
            ringAt(u0, u1, v0, v1, height)
            if (doubleRing && u1 - u0 > 8 && v1 - v0 > 8) {
                ringAt(u0 + 2, u1 - 2, v0 + 2, v1 - 2, (height - 1).coerceAtLeast(2))
            }
            if (guardTowers) {
                val corners = listOf(u0 to v0, u1 - 3 to v0, u0 to v1 - 3, u1 - 3 to v1 - 3)
                for ((cu, cv) in corners) {
                    buildGuardTower(cu, cv)
                }
            }
        }

        private fun buildGuardTower(u0: Int, v0: Int) {
            val u1 = u0 + 3
            val v1 = v0 + 3
            for (y in 1..6) {
                put(u0, y, v0, BlockId.CONCRETE_BRICK)
                put(u1, y, v0, BlockId.CONCRETE_BRICK)
                put(u0, y, v1, BlockId.CONCRETE_BRICK)
                put(u1, y, v1, BlockId.CONCRETE_BRICK)
            }
            fillRect(u0 - 1, u1 + 1, 7, v0 - 1, v1 + 1, BlockId.CONCRETE_BRICK)
            for (v in (v0 - 1)..(v1 + 1)) {
                for (u in (u0 - 1)..(u1 + 1)) {
                    val edge = u == u0 - 1 || u == u1 + 1 || v == v0 - 1 || v == v1 + 1
                    if (edge) {
                        put(u, 8, v, BlockId.CINDER_BLOCK)
                        put(u, 9, v, BlockId.CRACKED_GLASS)
                    }
                    put(u, 10, v, BlockId.CORRUGATED_STEEL)
                }
            }
            put(u0 + 1, 8, v0 + 1, BlockId.CEILING_LAMP)
            put(u0 + 2, 8, v0 + 2, BlockId.SECURITY_SAFE)
            for (y in 1..7) put(u0 + 1, y, v0 + 2, BlockId.LADDER)
        }

        /** Adds a stepped rooftop mechanical penthouse / HVAC box cluster to break flat rooflines. */
        fun addRoofDetails(u0: Int, u1: Int, v0: Int, v1: Int, roofTopY: Int, count: Int = 2) {
            if (u1 - u0 < 6 || v1 - v0 < 6) return
            for (i in 0 until count) {
                val bw = 2 + (hash(u0 + i, v0, 919) % 2)
                val bd = 2 + (hash(u0, v0 + i, 929) % 2)
                val bu = u0 + 2 + (hash(u0 + i * 3, v0, 937) % (u1 - u0 - bw - 3).coerceAtLeast(1))
                val bv = v0 + 2 + (hash(u0, v0 + i * 3, 941) % (v1 - v0 - bd - 3).coerceAtLeast(1))
                fillBox(bu, bu + bw, roofTopY + 1, roofTopY + 2, bv, bv + bd, BlockId.CORRUGATED_STEEL)
                put(bu, roofTopY + 1, bv, BlockId.METAL_GRATE)
            }
        }

        /** Rear raised loading dock with steel roll-up doors, safety bollards, and supply crates. */
        fun drawLoadingBay(u0: Int, u1: Int, dockV: Int, facingNorth: Boolean = true) {
            val apronV = if (facingNorth) dockV - 3 else dockV + 3
            val minV = minOf(dockV, apronV)
            val maxV = maxOf(dockV, apronV)
            fillRect(u0, u1, 0, minV, maxV, BlockId.ASPHALT)
            fillRect(u0, u1, 1, dockV, dockV, BlockId.CINDER_BLOCK)
            for (u in (u0 + 1)..(u1 - 1) step 4) {
                put(u, 2, dockV, BlockId.SUPPLY_CRATE)
                if (u + 2 < u1) put(u + 2, 1, apronV, BlockId.IRON_BLOCK)
            }
        }

        /** Builds a tapered hyperboloid concrete nuclear cooling tower centered at ([cu], [cv]). */
        fun drawCoolingTower(cu: Int, cv: Int, baseRadius: Float, height: Int) {
            for (y in 0..height) {
                val t = y.toFloat() / height.toFloat()
                // Classic inward waist around t = 0.65
                val rOuter = baseRadius * (1.0f - 0.34f * kotlin.math.sin(t * kotlin.math.PI.toFloat() * 0.85f) + 0.08f * t * t)
                val rInner = (rOuter - 1.5f).coerceAtLeast(1f)
                val span = rOuter.toInt() + 1
                for (dv in -span..span) {
                    for (du in -span..span) {
                        val dist = sqrt((du * du + dv * dv).toFloat())
                        if (dist <= rOuter && dist >= rInner) {
                            put(cu + du, y, cv + dv, if (y == height) BlockId.CINDER_BLOCK else BlockId.CONCRETE_BRICK)
                        } else if (y == 0 && dist < rInner) {
                            put(cu + du, 0, cv + dv, BlockId.INDUSTRIAL_FLOOR)
                        } else if (y == 1 && dist < rInner * 0.6f) {
                            put(cu + du, 1, cv + dv, BlockId.WATER)
                        }
                    }
                }
            }
            // Subtle steam ring haze blocks inside the upper rim
            val steamR = (baseRadius * 0.45f).toInt().coerceAtLeast(2)
            for (dv in -steamR..steamR) {
                for (du in -steamR..steamR) {
                    if (du * du + dv * dv <= steamR * steamR && (du + dv) % 3 == 0) {
                        put(cu + du, height - 1, cv + dv, BlockId.LAB_FLUORESCENT)
                    }
                }
            }
        }

        /** Builds a reinforced cylindrical nuclear reactor containment building with a stepped dome roof. */
        fun drawContainmentDome(cu: Int, cv: Int, radius: Int, wallHeight: Int) {
            val rSq = radius * radius
            val innerRSq = (radius - 2) * (radius - 2)
            for (y in 0..wallHeight) {
                for (dv in -radius..radius) {
                    for (du in -radius..radius) {
                        val dSq = du * du + dv * dv
                        if (dSq > rSq) continue
                        when {
                            y == 0 -> put(cu + du, 0, cv + dv, BlockId.INDUSTRIAL_FLOOR)
                            dSq >= innerRSq -> {
                                // South entrance airlock opening
                                val isDoor = dv >= radius - 2 && abs(du) <= 1 && y in 1..3
                                put(cu + du, y, cv + dv, if (isDoor) BlockId.AIR else BlockId.CONCRETE_BRICK)
                            }
                            else -> put(cu + du, y, cv + dv, BlockId.AIR)
                        }
                    }
                }
            }
            // Airlock bunker doors
            for (du in -1..1) {
                putDoor(cu + du, 1, cv + radius - 1, BlockId.BUNKER_DOOR, BlockOrientation.FACING_SOUTH, BlockOrientation.DOOR_LOCKED_BIT)
            }
            // Stepped hemispherical concrete dome
            val domeLayers = (radius / 2) + 2
            for (step in 0 until domeLayers) {
                val rLayer = (radius - step * 1.15f).coerceAtLeast(1.5f)
                val rOuterSq = rLayer * rLayer
                val rInnerSq = (rLayer - 1.5f).coerceAtLeast(0f).let { it * it }
                val yy = wallHeight + 1 + step
                val span = rLayer.toInt() + 1
                for (dv in -span..span) {
                    for (du in -span..span) {
                        val dSq = (du * du + dv * dv).toFloat()
                        if (dSq <= rOuterSq && (step == domeLayers - 1 || dSq >= rInnerSq)) {
                            put(cu + du, yy, cv + dv, BlockId.CONCRETE_BRICK)
                        }
                    }
                }
            }
            // Interior glowing reactor core pool & control catwalk
            for (dv in -3..3) {
                for (du in -3..3) {
                    val dSq = du * du + dv * dv
                    if (dSq <= 9) {
                        put(cu + du, 0, cv + dv, if (dSq <= 4) BlockId.CHEMICAL_SPILL else BlockId.METAL_GRATE)
                    }
                }
            }
            put(cu, 1, cv, BlockId.IRON_BLOCK)
            put(cu, 2, cv, BlockId.LAB_FLUORESCENT)
            put(cu, 3, cv, BlockId.LAB_FLUORESCENT)
            put(cu + 4, 1, cv, BlockId.COMPUTER_TERMINAL)
            put(cu - 4, 1, cv, BlockId.SECURITY_SAFE)
            put(cu, 1, cv - 4, BlockId.FUEL_BARREL)
        }
    }
}
