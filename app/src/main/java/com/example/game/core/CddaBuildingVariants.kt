package com.example.game.core

import kotlin.math.abs

/**
 * Deterministic, order-independent urban building archetype library for CDDA mode.
 * Every 28x28 lot hashes (worldSeed, cellX, cellZ) to pick an archetype, 0/90/180/270° rotation,
 * footprint padding, material palette, roof style, and partitioned interior loot layout.
 */
object CddaBuildingVariants {

    /** Helper mapping normalized rotated lot coords (u in 0..w-1, v in 0..d-1) onto clipped world coords. */
    private class LotCanvas(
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
                    if (!skipRoof) put(u, height + 1, v, roof)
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
        }
    }

    private fun stampResidential(c: LotCanvas, variant: Int, rMat: Int, rDet: Int) {
        val outer = when (rMat % 3) {
            0 -> BlockId.URBAN_BRICK
            1 -> BlockId.CINDER_BLOCK
            else -> BlockId.PLYWOOD_BARRICADE
        }
        val inner = if ((rMat ushr 2) % 2 == 0) BlockId.DRYWALL else BlockId.URBAN_BRICK
        val roof = when ((rMat ushr 3) % 3) {
            0 -> BlockId.PLYWOOD_BARRICADE
            1 -> BlockId.CINDER_BLOCK
            else -> BlockId.SCRAP_PANEL
        }
        val floor = if ((rMat ushr 5) % 2 == 0) BlockId.SIDEWALK else BlockId.INDUSTRIAL_FLOOR
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // Single-Family House: offset porch, yard fence, living/bedroom drywall divider
                val pad = 1 + (rDet % 2)
                val u0 = pad
                val u1 = w - 1 - pad
                val v0 = 2
                val v1 = d - 3
                val doorU = (u0 + 2) + (rDet % (u1 - u0 - 4).coerceAtLeast(1))
                c.room(u0, u1, v0, v1, height = 4, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = roof, doorU = doorU, doorWidth = 2)
                // Interior partition wall with doorway
                val partV = (v0 + v1) / 2
                for (u in (u0 + 1) until u1) {
                    if (u != midU && u != midU + 1) {
                        for (y in 1..3) c.put(u, y, partV, BlockId.DRYWALL)
                    }
                }
                // Front porch & yard fence
                c.fillRect(doorU - 1, doorU + 2, 0, v1 + 1, (v1 + 1).coerceAtMost(d - 1), BlockId.SIDEWALK)
                c.put(doorU - 1, 1, (v1 + 1).coerceAtMost(d - 1), BlockId.CHAINLINK_FENCE)
                c.put(0, 1, 0, BlockId.CHAINLINK_FENCE)
                c.put(w - 1, 1, 0, BlockId.CHAINLINK_FENCE)
                c.put(u0 + 1, 1, v0 + 1, BlockId.SUPPLY_CRATE)
                c.put(u1 - 1, 1, v0 + 1, BlockId.METAL_LOCKER)
                if (rDet % 3 == 0) c.put(u0 + 2, 1, v1 - 1, BlockId.PLYWOOD_BARRICADE)
            }
            1 -> {
                // Twin Duplex: split down the center into two separate dwellings with separate doors
                val u0 = 1
                val u1 = w - 2
                val v0 = 2
                val v1 = d - 2
                c.room(u0, u1, v0, v1, height = 4, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = roof, doorU = u0 + 2, doorWidth = 1)
                // Second doorway on east unit
                for (y in 1..2) c.put(u1 - 2, y, v1, BlockId.AIR)
                // Solid center party wall separating units
                for (v in (v0 + 1) until v1) {
                    for (y in 1..4) c.put(midU, y, v, outer)
                }
                c.put(u0 + 1, 1, v0 + 1, BlockId.SUPPLY_CRATE)
                c.put(u0 + 2, 1, v0 + 1, BlockId.METAL_LOCKER)
                c.put(u1 - 1, 1, v0 + 1, BlockId.SUPPLY_CRATE)
                c.put(u1 - 2, 1, v0 + 1, BlockId.STORE_SHELF)
            }
            2 -> {
                // Corner Cottage (compact L-shape) + rear storage shed
                val u1 = (w * 2) / 3
                c.room(1, u1, 1, d - 3, height = 3, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = roof, doorU = 3, doorWidth = 1)
                // Attached wing
                c.room(u1, w - 2, midV, d - 3, height = 3, outerWall = outer, innerWall = inner, floor = floor,
                    window = BlockId.CRACKED_GLASS, roof = roof, doorU = u1 + 1, doorWidth = 1)
                // Open doorway between wings
                for (y in 1..2) c.put(u1, y, midV + 2, BlockId.AIR)
                // Rear yard fence & small shed crate
                for (u in (u1 + 1)..(w - 2)) c.put(u, 1, 1, BlockId.CHAINLINK_FENCE)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(2, 1, 2, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
            }
            else -> {
                // Fenced Yard Compound: smaller fortified cabin inside chainlink perimeter + barricades
                for (u in 0 until w) {
                    if (abs(u - midU) > 1) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (v in 0 until d) {
                    c.put(0, 1, v, BlockId.CHAINLINK_FENCE)
                    c.put(w - 1, 1, v, BlockId.CHAINLINK_FENCE)
                }
                c.room(3, w - 4, 3, d - 4, height = 3, outerWall = BlockId.CINDER_BLOCK, innerWall = outer,
                    floor = floor, window = BlockId.PLYWOOD_BARRICADE, roof = BlockId.SCRAP_PANEL,
                    doorU = midU, doorWidth = 1)
                c.put(2, 1, 2, BlockId.PLYWOOD_BARRICADE)
                c.put(w - 3, 1, 2, BlockId.PLYWOOD_BARRICADE)
                c.put(4, 1, 4, BlockId.SUPPLY_CRATE)
                c.put(w - 5, 1, 4, BlockId.METAL_LOCKER)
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
        val roof = if ((rMat ushr 3) % 2 == 0) BlockId.CINDER_BLOCK else BlockId.SCRAP_PANEL
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val midV = d / 2

        when (variant) {
            0 -> {
                // Corner Store with awning overhang, display glass, parallel aisles & rear stockroom
                val v0 = 1
                val v1 = d - 3
                c.room(1, w - 2, v0, v1, height = 4, outerWall = outer, innerWall = inner,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 1, doorWidth = 2)
                for (u in 1..(w - 2)) c.put(u, 3, v1 + 1, BlockId.COMMERCIAL_AWNING)
                // Stockroom divider
                for (u in 2..(w - 3)) {
                    if (u != midU) {
                        for (y in 1..3) c.put(u, y, v0 + 3, BlockId.DRYWALL)
                    }
                }
                // Parallel shelf aisles
                c.put(3, 1, midV, BlockId.STORE_SHELF)
                c.put(3, 1, midV + 1, BlockId.STORE_SHELF)
                c.put(w - 4, 1, midV, BlockId.STORE_SHELF)
                c.put(w - 4, 1, midV + 1, BlockId.STORE_SHELF)
                c.put(2, 1, v0 + 1, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, v0 + 1, BlockId.METAL_LOCKER)
            }
            1 -> {
                // Roadside Cafe / Diner: wide glass frontage, seating benches, counter partition
                c.room(2, w - 3, 2, d - 3, height = 4, outerWall = outer, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = 4, doorWidth = 2)
                for (u in 2..(w - 3)) c.put(u, 3, d - 2, BlockId.COMMERCIAL_AWNING)
                for (u in 4..(w - 4)) c.put(u, 1, midV, BlockId.PLYWOOD_BARRICADE) // counter
                c.put(3, 1, d - 5, BlockId.PARK_BENCH)
                c.put(w - 4, 1, d - 5, BlockId.PARK_BENCH)
                c.put(3, 1, 3, BlockId.STORE_SHELF)
                c.put(w - 4, 1, 3, BlockId.SUPPLY_CRATE)
            }
            2 -> {
                // Office Suite: cinder/brick exterior, central hallway, subdivided cubicle rooms & lockers
                c.room(1, w - 2, 1, d - 2, height = 4, outerWall = BlockId.CINDER_BLOCK, innerWall = outer,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 1, doorWidth = 2)
                // Central corridor walls
                for (v in 2..(d - 4)) {
                    if (v != midV && v != d - 4) {
                        for (y in 1..3) {
                            c.put(midU - 2, y, v, BlockId.DRYWALL)
                            c.put(midU + 2, y, v, BlockId.DRYWALL)
                        }
                    }
                }
                c.put(2, 1, 2, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, 2, BlockId.METAL_LOCKER)
                c.put(2, 1, d - 4, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, d - 4, BlockId.STORE_SHELF)
            }
            else -> {
                // Strip Plaza: two narrow side-by-side storefronts sharing a party wall
                c.room(0, midU, 2, d - 3, height = 4, outerWall = BlockId.URBAN_BRICK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = 2, doorWidth = 1)
                c.room(midU, w - 1, 1 + (rDet % 2), d - 3, height = 4, outerWall = BlockId.CINDER_BLOCK,
                    innerWall = BlockId.DRYWALL, floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS,
                    roof = BlockId.SCRAP_PANEL, doorU = w - 3, doorWidth = 1)
                for (u in 0 until w) c.put(u, 3, d - 2, BlockId.COMMERCIAL_AWNING)
                c.put(2, 1, 4, BlockId.STORE_SHELF)
                c.put(3, 1, 4, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, 3, BlockId.STORE_SHELF)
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
                // Steel Warehouse: tall bay, loading dock gap, crate racks & tool bins
                c.room(1, w - 2, 1, d - 2, height = 5, outerWall = outer, innerWall = inner,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = roof,
                    doorU = midU - 2, doorWidth = 4, doorOnNorth = true)
                c.put(2, 1, 3, BlockId.TOOL_BIN)
                c.put(3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(2, 2, 3, BlockId.SUPPLY_CRATE)
                c.put(w - 3, 1, d - 4, BlockId.TOOL_BIN)
                c.put(w - 4, 1, d - 4, BlockId.METAL_LOCKER)
                if (rDet % 2 == 0) c.put(0, 1, d - 1, BlockId.CHAINLINK_FENCE)
            }
            1 -> {
                // Mechanic Garage: open front bay with barricade pillars & cinder office corner
                c.room(1, w - 2, 2, d - 2, height = 4, outerWall = BlockId.CINDER_BLOCK, innerWall = outer,
                    floor = BlockId.INDUSTRIAL_FLOOR, window = BlockId.CRACKED_GLASS, roof = roof,
                    openFront = true, skylight = false)
                // Interior office box in back corner
                c.room(1, 5, 2, 6, height = 3, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.DRYWALL,
                    floor = BlockId.SIDEWALK, window = BlockId.CRACKED_GLASS, roof = BlockId.CINDER_BLOCK,
                    doorU = 3, doorWidth = 1, skylight = false)
                c.put(2, 1, 3, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, 4, BlockId.TOOL_BIN)
                c.put(w - 4, 1, 4, BlockId.TOOL_BIN)
                c.put(w - 3, 1, 6, BlockId.SUPPLY_CRATE)
            }
            2 -> {
                // Scrap Yard: chainlink enclosure, partial steel lean-to shelter, rubble & scrap piles
                for (u in 0 until w) {
                    if (abs(u - midU) > 2) {
                        c.put(u, 1, 0, BlockId.CHAINLINK_FENCE)
                        c.put(u, 1, d - 1, BlockId.CHAINLINK_FENCE)
                    }
                }
                for (v in 0 until d) {
                    c.put(0, 1, v, BlockId.CHAINLINK_FENCE)
                    c.put(w - 1, 1, v, BlockId.CHAINLINK_FENCE)
                }
                // Lean-to corner canopy
                c.fillRect(1, 6, 3, 1, 5, BlockId.SCRAP_PANEL)
                for (y in 1..2) {
                    c.put(1, y, 1, BlockId.CORRUGATED_STEEL)
                    c.put(6, y, 1, BlockId.CORRUGATED_STEEL)
                    c.put(1, y, 5, BlockId.CORRUGATED_STEEL)
                    c.put(6, y, 5, BlockId.CORRUGATED_STEEL)
                }
                c.put(2, 1, 2, BlockId.TOOL_BIN)
                c.put(4, 1, 3, BlockId.SUPPLY_CRATE)
                // Scrap & rubble stacks
                c.put(w - 3, 1, 3, BlockId.SCRAP_PANEL)
                c.put(w - 4, 1, 3, BlockId.RUBBLE)
                c.put(w - 3, 1, d - 4, BlockId.RUBBLE)
                c.put(w - 3, 2, d - 4, BlockId.SCRAP_PANEL)
                c.put(3, 1, d - 3, BlockId.SUPPLY_CRATE)
            }
            else -> {
                // Generator Sub-Bay: twin heavy utility rooms & central service aisle
                c.room(1, w - 2, 1, d - 2, height = 4, outerWall = BlockId.CINDER_BLOCK,
                    innerWall = BlockId.CORRUGATED_STEEL, floor = BlockId.INDUSTRIAL_FLOOR,
                    window = BlockId.CRACKED_GLASS, roof = BlockId.SCRAP_PANEL,
                    doorU = midU, doorWidth = 2, doorOnNorth = true)
                for (u in 2..(w - 3)) {
                    if (abs(u - midU) > 1) {
                        for (y in 1..3) c.put(u, y, midV, BlockId.CINDER_BLOCK)
                    }
                }
                c.put(2, 1, 2, BlockId.TOOL_BIN)
                c.put(3, 1, 2, BlockId.METAL_LOCKER)
                c.put(w - 3, 1, d - 3, BlockId.TOOL_BIN)
                c.put(w - 4, 1, d - 3, BlockId.SUPPLY_CRATE)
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
