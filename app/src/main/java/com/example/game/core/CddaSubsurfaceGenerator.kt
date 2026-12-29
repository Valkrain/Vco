package com.example.game.core

import kotlin.math.abs

/**
 * Deterministic, order-independent multi-tier subsurface carver for CDDA worlds (`Y = -39 .. 0`).
 * Carves basements, storm sewers + sidewalk manholes, subway metro corridors + stations,
 * military bunkers, and deep 3-tier science labs cleanly within chunk clip bounds.
 */
object CddaSubsurfaceGenerator {

    /** World coordinates of the corner entrance shaft inside a [lot] (clear of centered metro tracks). */
    fun lotShaftPos(omX: Int, omZ: Int): Pair<Int, Int> =
        (OvermapBlueprint.lotMinX(omX) + 2) to (OvermapBlueprint.lotMinZ(omZ) + 2)

    fun carveColumn(
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
        getBlock: (wx: Int, wy: Int, wz: Int) -> Byte,
        put: (wx: Int, wy: Int, wz: Int, id: Byte) -> Unit,
        putState: ((wx: Int, wy: Int, wz: Int, state: Int) -> Unit)? = null,
    ) {
        val minOmX = CddaDistrictGenerator.cellCoord(ox - 8)
        val maxOmX = CddaDistrictGenerator.cellCoord(xEnd + 8)
        val minOmZ = CddaDistrictGenerator.cellCoord(oz - 8)
        val maxOmZ = CddaDistrictGenerator.cellCoord(zEnd + 8)

        fun setClip(wx: Int, wy: Int, wz: Int, id: Byte) {
            if (wx in ox..xEnd && wz in oz..zEnd && wy in minY..maxY) {
                put(wx, wy, wz, id)
            }
        }

        fun setStateClip(wx: Int, wy: Int, wz: Int, state: Int) {
            if (wx in ox..xEnd && wz in oz..zEnd && wy in minY..maxY) {
                putState?.invoke(wx, wy, wz, state)
            }
        }

        for (omZ in minOmZ..maxOmZ) {
            for (omX in minOmX..maxOmX) {
                val tile = OvermapBlueprint.tileAt(worldSeed, omX, omZ)

                if (tile.hasBasement && minY <= -1) {
                    carveBasement(omX, omZ, ox, oz, xEnd, zEnd, minY, maxY, worldSeed, ::setClip)
                }

                if (tile.sewerMask != 0 && minY <= -5) {
                    carveStormSewer(omX, omZ, tile, ox, oz, xEnd, zEnd, minY, maxY, ::setClip)
                }

                if (tile.subwayMask != 0 && minY <= -10) {
                    carveSubwayMetro(omX, omZ, tile, ox, oz, xEnd, zEnd, minY, maxY, ::setClip)
                }

                if (tile.special == OvermapSpecialKind.MILITARY_BUNKER && minY <= -16) {
                    carveMilitaryBunker(omX, omZ, ox, oz, xEnd, zEnd, minY, maxY, ::setClip, ::setStateClip)
                }

                if (tile.special == OvermapSpecialKind.SCIENCE_LAB && minY <= -16) {
                    carveScienceLab(omX, omZ, ox, oz, xEnd, zEnd, minY, maxY, worldSeed, ::setClip, ::setStateClip)
                }
            }
        }
    }

    private fun carveBasement(
        omX: Int,
        omZ: Int,
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
        put: (Int, Int, Int, Byte) -> Unit,
    ) {
        val bx0 = OvermapBlueprint.lotMinX(omX) + 1
        val bx1 = OvermapBlueprint.lotMaxX(omX) - 1
        val bz0 = OvermapBlueprint.lotMinZ(omZ) + 1
        val bz1 = OvermapBlueprint.lotMaxZ(omZ) - 1
        if (bx1 < ox || bx0 > xEnd || bz1 < oz || bz0 > zEnd) return

        val (shaftX, shaftZ) = lotShaftPos(omX, omZ)
        for (wz in maxOf(bz0, oz)..minOf(bz1, zEnd)) {
            for (wx in maxOf(bx0, ox)..minOf(bx1, xEnd)) {
                val isWall = wx == bx0 || wx == bx1 || wz == bz0 || wz == bz1
                if (-5 in minY..maxY) put(wx, -5, wz, BlockId.CINDER_BLOCK)
                for (wy in -4..-2) {
                    if (wy in minY..maxY) {
                        put(wx, wy, wz, if (isWall) BlockId.CINDER_BLOCK else BlockId.AIR)
                    }
                }
                if (-1 in minY..maxY) {
                    val isHatch = wx == shaftX && wz == shaftZ
                    put(wx, -1, wz, if (isHatch) BlockId.AIR else BlockId.CINDER_BLOCK)
                }
            }
        }

        // Ladder shaft connecting surface floor (Y=0) to basement (-4)
        for (wy in -4..0) {
            put(shaftX - 1, wy, shaftZ, BlockId.CINDER_BLOCK)
            put(shaftX, wy, shaftZ, BlockId.LADDER)
        }
        put(shaftX + 1, -2, shaftZ + 1, BlockId.TORCH)

        // Cellar loot & utility props
        val roll = CddaDistrictGenerator.hash01(worldSeed, omX, omZ, 509)
        put(bx1 - 1, -4, bz0 + 1, BlockId.SUPPLY_CRATE)
        put(bx1 - 2, -4, bz0 + 1, BlockId.METAL_LOCKER)
        put(bx0 + 1, -4, bz1 - 1, if (roll > 0.65f) BlockId.WOOD_STOVE else BlockId.TOOL_BIN)
        if (roll > 0.80f) {
            put(bx1 - 1, -4, bz1 - 1, BlockId.SECURITY_SAFE)
        }
    }

    private fun carveStormSewer(
        omX: Int,
        omZ: Int,
        tile: OvermapTile,
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        put: (Int, Int, Int, Byte) -> Unit,
    ) {
        val sx0 = omX * OvermapBlueprint.SECTOR_SIZE - 2
        val sx1 = (omX + 1) * OvermapBlueprint.SECTOR_SIZE - 3
        val sz0 = omZ * OvermapBlueprint.SECTOR_SIZE - 2
        val sz1 = (omZ + 1) * OvermapBlueprint.SECTOR_SIZE - 3
        if (sx1 < ox || sx0 > xEnd || sz1 < oz || sz0 > zEnd) return

        val lineX = omX * OvermapBlueprint.SECTOR_SIZE
        val lineZ = omZ * OvermapBlueprint.SECTOR_SIZE
        val hasNs = (tile.sewerMask and (OvermapBlueprint.DIR_NORTH or OvermapBlueprint.DIR_SOUTH)) != 0
        val hasEw = (tile.sewerMask and (OvermapBlueprint.DIR_EAST or OvermapBlueprint.DIR_WEST)) != 0

        for (wz in maxOf(sz0, oz)..minOf(sz1, zEnd)) {
            for (wx in maxOf(sx0, ox)..minOf(sx1, xEnd)) {
                val dx = abs(wx - lineX)
                val dz = abs(wz - lineZ)
                val inNsInterior = hasNs && dx <= 1 && wz >= lineZ - 2
                val inEwInterior = hasEw && dz <= 1 && wx >= lineX - 2
                val inNsShell = hasNs && dx <= 2 && wz >= lineZ - 2
                val inEwShell = hasEw && dz <= 2 && wx >= lineX - 2
                if (!inNsShell && !inEwShell) continue

                val isCenterChannel = (inNsInterior && dx == 0) || (inEwInterior && dz == 0)
                val isCatwalk = (inNsInterior || inEwInterior) && !isCenterChannel

                if (-10 in minY..maxY) put(wx, -10, wz, BlockId.CONCRETE_BRICK)
                if (-9 in minY..maxY) {
                    val floorBlk = when {
                        isCatwalk -> BlockId.METAL_GRATE
                        isCenterChannel -> BlockId.MURKY_SLUDGE
                        else -> BlockId.CONCRETE_BRICK
                    }
                    put(wx, -9, wz, floorBlk)
                }
                for (wy in -8..-6) {
                    if (wy in minY..maxY) {
                        val wallBlk = if (inNsInterior || inEwInterior) BlockId.AIR else BlockId.CONCRETE_BRICK
                        put(wx, wy, wz, wallBlk)
                    }
                }
                if (-5 in minY..maxY) put(wx, -5, wz, BlockId.CONCRETE_BRICK)

                // Dim red emergency sconces along sewer junctions
                if ((inNsInterior && abs(wz - lineZ) == 10 && dx == 1) || (inEwInterior && abs(wx - lineX) == 10 && dz == 1)) {
                    put(wx, -6, wz, BlockId.EMERGENCY_LIGHT_RED)
                }
            }
        }

        // Sidewalk Manhole Hatch & vertical ladder shaft down into the sewer catwalk
        if (tile.hasManhole) {
            val (mhX, mhZ) = OvermapBlueprint.manholeWorldPos(omX, omZ)
            put(mhX, 0, mhZ, BlockId.MANHOLE_HATCH)
            for (wy in -8..-1) {
                put(mhX + 1, wy, mhZ, BlockId.CONCRETE_BRICK)
                put(mhX, wy, mhZ, BlockId.LADDER)
            }
            // Short horizontal maintenance access crawl linking shaft at lineX+4 to sewer catwalk at lineX+1
            for (cx in (lineX + 1)..mhX) {
                put(cx, -10, mhZ, BlockId.CONCRETE_BRICK)
                put(cx, -9, mhZ, BlockId.METAL_GRATE)
                put(cx, -8, mhZ, BlockId.AIR)
                put(cx, -7, mhZ, BlockId.AIR)
                put(cx, -6, mhZ, BlockId.AIR)
                put(cx, -5, mhZ, BlockId.CONCRETE_BRICK)
            }
            // Re-stamp ladder inside shaft so access crawl doesn't clear it
            for (wy in -8..-1) put(mhX, wy, mhZ, BlockId.LADDER)
            put(mhX, -9, mhZ, BlockId.METAL_GRATE)
            put(mhX - 1, -9, mhZ, BlockId.TOOL_BIN)
        }
    }

    private fun carveSubwayMetro(
        omX: Int,
        omZ: Int,
        tile: OvermapTile,
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        put: (Int, Int, Int, Byte) -> Unit,
    ) {
        val tx0 = omX * OvermapBlueprint.SECTOR_SIZE
        val tx1 = tx0 + OvermapBlueprint.SECTOR_SIZE - 1
        val tz0 = omZ * OvermapBlueprint.SECTOR_SIZE
        val tz1 = tz0 + OvermapBlueprint.SECTOR_SIZE - 1
        if (tx1 < ox || tx0 > xEnd || tz1 < oz || tz0 > zEnd) return

        val midX = tile.worldCenterX
        val midZ = tile.worldCenterZ
        val hasNs = (tile.subwayMask and (OvermapBlueprint.DIR_NORTH or OvermapBlueprint.DIR_SOUTH)) != 0
        val hasEw = (tile.subwayMask and (OvermapBlueprint.DIR_EAST or OvermapBlueprint.DIR_WEST)) != 0

        for (wz in maxOf(tz0, oz)..minOf(tz1, zEnd)) {
            for (wx in maxOf(tx0, ox)..minOf(tx1, xEnd)) {
                val dx = abs(wx - midX)
                val dz = abs(wz - midZ)
                val inStationHall = tile.isSubwayStation &&
                    wx in (tx0 + 4)..(tx1 - 4) &&
                    wz in (tz0 + 4)..(tz1 - 4)

                val inNsCore = hasNs && dx <= 2
                val inEwCore = hasEw && dz <= 2
                val inNsShell = hasNs && dx <= 3
                val inEwShell = hasEw && dz <= 3
                val isStationWall = tile.isSubwayStation && inStationHall &&
                    (wx == tx0 + 4 || wx == tx1 - 4 || wz == tz0 + 4 || wz == tz1 - 4) &&
                    !(hasNs && dx <= 2) && !(hasEw && dz <= 2)

                if (!inStationHall && !inNsShell && !inEwShell) continue

                val isMainTrack = (hasNs && wx == midX) || (hasEw && wz == midZ)
                val isThirdRail = !isMainTrack && ((hasNs && wx == midX - 1) || (hasEw && wz == midZ - 1))
                val isWalkway = (inNsCore || inEwCore || (inStationHall && !isStationWall)) && !isMainTrack && !isThirdRail

                if (-16 in minY..maxY) put(wx, -16, wz, BlockId.CONCRETE_BRICK)
                if (-15 in minY..maxY) {
                    val b = when {
                        isStationWall -> BlockId.CONCRETE_BRICK
                        isMainTrack -> BlockId.SUBWAY_RAIL
                        isThirdRail -> BlockId.THIRD_RAIL
                        isWalkway -> if (tile.isSubwayStation) BlockId.SIDEWALK else BlockId.METAL_GRATE
                        else -> BlockId.CONCRETE_BRICK
                    }
                    put(wx, -15, wz, b)
                }
                for (wy in -14..-11) {
                    if (wy in minY..maxY) {
                        val open = (inNsCore || inEwCore || (inStationHall && !isStationWall))
                        put(wx, wy, wz, if (open) BlockId.AIR else BlockId.CONCRETE_BRICK)
                    }
                }
                if (-10 in minY..maxY) {
                    val isLight = if (tile.isSubwayStation) {
                        (wx % 6 == 0 && wz % 6 == 0)
                    } else {
                        ((hasNs && wx == midX && (wz - tz0) % 12 == 0) || (hasEw && wz == midZ && (wx - tx0) % 12 == 0))
                    }
                    val ceilingBlk = when {
                        isLight && tile.isSubwayStation -> BlockId.LAB_FLUORESCENT
                        isLight -> BlockId.EMERGENCY_LIGHT_RED
                        else -> BlockId.CONCRETE_BRICK
                    }
                    put(wx, -10, wz, ceilingBlk)
                }
            }
        }

        if (tile.isSubwayStation) {
            // Boarding platform benches, ticket terminal & lockers
            put(midX + 4, -14, midZ - 4, BlockId.PARK_BENCH)
            put(midX + 4, -14, midZ + 4, BlockId.PARK_BENCH)
            put(midX - 4, -14, midZ + 4, BlockId.COMPUTER_TERMINAL)
            put(midX - 5, -14, midZ + 4, BlockId.METAL_LOCKER)
            put(midX + 5, -14, midZ - 5, BlockId.SUPPLY_CRATE)
            put(midX + 5, -14, midZ + 5, BlockId.TOOL_BIN)

            // Grand stairwell descending inside station corner from street plaza (Y=0) to platform (Y=-15)
            val stairX = tx0 + 6
            val stairStartZ = tz0 + 6
            for (step in 0..14) {
                val wz = stairStartZ + step
                val stepY = -step
                put(stairX - 1, stepY, wz, BlockId.CINDER_BLOCK)
                put(stairX + 1, stepY, wz, BlockId.CINDER_BLOCK)
                put(stairX, stepY, wz, BlockId.COBBLE_STAIRS)
                for (hy in (stepY + 1)..(stepY + 3)) {
                    put(stairX, hy, wz, BlockId.AIR)
                }
            }
            // Clear entrance landing at top of stairwell on Y = 0..-2
            for (hy in 0..2) {
                put(stairX, hy, stairStartZ, BlockId.AIR)
                put(stairX, hy, stairStartZ - 1, BlockId.AIR)
            }
            put(stairX, -15, stairStartZ + 14, BlockId.SIDEWALK)
        }
    }

    private fun carveMilitaryBunker(
        omX: Int,
        omZ: Int,
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        put: (Int, Int, Int, Byte) -> Unit,
        putState: (Int, Int, Int, Int) -> Unit,
    ) {
        val bx0 = OvermapBlueprint.lotMinX(omX)
        val bx1 = OvermapBlueprint.lotMaxX(omX)
        val bz0 = OvermapBlueprint.lotMinZ(omZ)
        val bz1 = OvermapBlueprint.lotMaxZ(omZ)
        if (bx1 < ox || bx0 > xEnd || bz1 < oz || bz0 > zEnd) return

        val midX = (bx0 + bx1) / 2
        val midZ = (bz0 + bz1) / 2
        val (shaftX, shaftZ) = lotShaftPos(omX, omZ)

        for (wz in maxOf(bz0, oz)..minOf(bz1, zEnd)) {
            for (wx in maxOf(bx0, ox)..minOf(bx1, xEnd)) {
                val isOuter = wx == bx0 || wx == bx1 || wz == bz0 || wz == bz1
                val isPartition = (wx == midX || wz == midZ) && !isOuter
                val isDoorway = (wx == midX && (abs(wz - (bz0 + 3)) <= 0 || abs(wz - (bz1 - 3)) <= 0)) ||
                    (wz == midZ && (abs(wx - (bx0 + 3)) <= 0 || abs(wx - (bx1 - 3)) <= 0))

                if (-25 in minY..maxY) put(wx, -25, wz, BlockId.REINFORCED_FRAME)
                if (-24 in minY..maxY) put(wx, -24, wz, if (isOuter) BlockId.REINFORCED_FRAME else BlockId.INDUSTRIAL_FLOOR)

                for (wy in -23..-17) {
                    if (wy in minY..maxY) {
                        val isBunkerDoor = isPartition && isDoorway && (wy == -23 || wy == -22) && wx > midX
                        val b = when {
                            isOuter -> BlockId.REINFORCED_FRAME
                            isBunkerDoor -> BlockId.BUNKER_DOOR
                            isPartition && isDoorway && wy in -23..-22 -> BlockId.AIR
                            isPartition -> BlockId.CONCRETE_BRICK
                            else -> BlockId.AIR
                        }
                        put(wx, wy, wz, b)
                        if (isBunkerDoor) {
                            val facing = if (wx == midX) BlockOrientation.FACING_WEST else BlockOrientation.FACING_SOUTH
                            val st = BlockOrientation.withFacing(
                                BlockOrientation.withDoorUpperHalf(0, wy == -22),
                                facing,
                            )
                            putState(wx, wy, wz, st)
                        }
                    }
                }
                if (-16 in minY..maxY) {
                    val light = (wx == bx0 + 3 || wx == bx1 - 3) && (wz == bz0 + 3 || wz == bz1 - 3)
                    put(wx, -16, wz, if (light) BlockId.EMERGENCY_LIGHT_RED else BlockId.REINFORCED_FRAME)
                }
            }
        }

        // Reinforced vertical ladder shaft linking surface Pillbox (Y=0) to Bunker floor (-23)
        for (wy in -23..0) {
            put(shaftX - 1, wy, shaftZ, BlockId.REINFORCED_FRAME)
            put(shaftX + 1, wy, shaftZ, BlockId.CONCRETE_BRICK)
            put(shaftX, wy, shaftZ - 1, BlockId.CONCRETE_BRICK)
            put(shaftX, wy, shaftZ, BlockId.LADDER)
            if (wy < 0) put(shaftX, wy, shaftZ + 1, BlockId.AIR)
        }
        put(shaftX, -24, shaftZ, BlockId.METAL_GRATE)

        // Interior bunker quadrants: Barracks, Command, Armory, Sealed Vault
        put(bx1 - 2, -23, bz0 + 2, BlockId.CANVAS_COT)
        put(bx1 - 2, -23, bz0 + 4, BlockId.METAL_LOCKER)
        put(bx1 - 3, -23, bz0 + 2, BlockId.METAL_LOCKER)

        put(bx0 + 2, -23, bz1 - 2, BlockId.COMPUTER_TERMINAL)
        put(bx0 + 4, -23, bz1 - 2, BlockId.COMPUTER_TERMINAL)
        put(bx0 + 2, -23, bz1 - 4, BlockId.SANDBAG_WALL)

        put(bx1 - 2, -23, bz1 - 2, BlockId.SECURITY_SAFE)
        put(bx1 - 2, -23, bz1 - 3, BlockId.SECURITY_SAFE)
        put(bx1 - 3, -23, bz1 - 2, BlockId.SUPPLY_CRATE)
        put(bx1 - 4, -23, bz1 - 2, BlockId.TOOL_BIN)
    }

    private fun carveScienceLab(
        omX: Int,
        omZ: Int,
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
        put: (Int, Int, Int, Byte) -> Unit,
        putState: (Int, Int, Int, Int) -> Unit,
    ) {
        val lx0 = OvermapBlueprint.lotMinX(omX)
        val lx1 = OvermapBlueprint.lotMaxX(omX)
        val lz0 = OvermapBlueprint.lotMinZ(omZ)
        val lz1 = OvermapBlueprint.lotMaxZ(omZ)
        if (lx1 < ox || lx0 > xEnd || lz1 < oz || lz0 > zEnd) return

        val midX = (lx0 + lx1) / 2
        val midZ = (lz0 + lz1) / 2
        val (shaftX, shaftZ) = lotShaftPos(omX, omZ)

        // 3 subterranean lab floors:
        // Floor 1 (-22 floor, -21..-18 air, -17 ceil)
        // Floor 2 (-30 floor, -29..-26 air, -25 ceil)
        // Floor 3 Vault (-39 floor, -38..-34 air, -33 ceil) — leaves minY = -40 intact STONE!
        data class LabTier(val floorY: Int, val ceilY: Int, val isDeepVault: Boolean)
        val tiers = arrayOf(
            LabTier(-22, -17, false),
            LabTier(-30, -25, false),
            LabTier(-39, -33, true),
        )

        for (tier in tiers) {
            if (tier.ceilY < minY || tier.floorY > maxY) continue
            for (wz in maxOf(lz0, oz)..minOf(lz1, zEnd)) {
                for (wx in maxOf(lx0, ox)..minOf(lx1, xEnd)) {
                    val isOuter = wx == lx0 || wx == lx1 || wz == lz0 || wz == lz1
                    val isRoomDivider = ((wx == midX || wz == midZ) && !isOuter)
                    val isVaultBox = tier.isDeepVault && abs(wx - midX) <= 3 && abs(wz - midZ) <= 3
                    val isVaultWall = tier.isDeepVault && (abs(wx - midX) == 3 || abs(wz - midZ) == 3) && abs(wx - midX) <= 3 && abs(wz - midZ) <= 3
                    val isVaultDoor = isVaultWall && wx == midX && wz == midZ + 3
                    val isPassage = (wx == midX && (wz == lz0 + 3 || wz == lz1 - 3)) ||
                        (wz == midZ && (wx == lx0 + 3 || wx == lx1 - 3))

                    if (tier.floorY in minY..maxY) {
                        put(wx, tier.floorY, wz, if (isOuter || isVaultBox) BlockId.REINFORCED_FRAME else BlockId.INDUSTRIAL_FLOOR)
                    }
                    for (wy in (tier.floorY + 1) until tier.ceilY) {
                        if (wy !in minY..maxY) continue
                        val isVaultDoorHere = isVaultDoor && (wy == tier.floorY + 1 || wy == tier.floorY + 2)
                        val isPassageDoorHere = isRoomDivider && isPassage && (wy == tier.floorY + 1 || wy == tier.floorY + 2)
                        val blk = when {
                            isOuter -> BlockId.REINFORCED_FRAME
                            isVaultDoorHere -> BlockId.BUNKER_DOOR
                            isVaultWall -> BlockId.REINFORCED_FRAME
                            isPassageDoorHere -> BlockId.REINFORCED_DOOR
                            isRoomDivider -> BlockId.CINDER_BLOCK
                            else -> BlockId.AIR
                        }
                        put(wx, wy, wz, blk)
                        if (isVaultDoorHere || isPassageDoorHere) {
                            val facing = if (isVaultDoorHere || wz == midZ) BlockOrientation.FACING_SOUTH else BlockOrientation.FACING_WEST
                            val upper = wy == tier.floorY + 2
                            val lockBit = if (isVaultDoorHere) BlockOrientation.DOOR_LOCKED_BIT else 0
                            putState(wx, wy, wz, BlockOrientation.withFacing(BlockOrientation.withDoorUpperHalf(lockBit, upper), facing))
                        }
                    }
                    if (tier.ceilY in minY..maxY) {
                        val isFluorescent = !isOuter && abs(wx - midX) % 4 == 1 && abs(wz - midZ) % 4 == 1
                        val isRedStrobe = tier.floorY == -30 && (wx == lx0 + 2 || wx == lx1 - 2) && (wz == lz0 + 2 || wz == lz1 - 2)
                        put(
                            wx,
                            tier.ceilY,
                            wz,
                            when {
                                isRedStrobe -> BlockId.EMERGENCY_LIGHT_RED
                                isFluorescent -> BlockId.LAB_FLUORESCENT
                                else -> BlockId.CONCRETE_BRICK
                            },
                        )
                    }

                    // Hazard spills & rubble chokes on Tier 2
                    if (tier.floorY == -30 && !isOuter && !isRoomDivider && (wx != shaftX || wz != shaftZ)) {
                        val h = CddaDistrictGenerator.hash01(worldSeed, wx, wz, 887)
                        val floorAirY = tier.floorY + 1
                        if (floorAirY in minY..maxY) {
                            if (h > 0.93f) put(wx, floorAirY, wz, BlockId.CHEMICAL_SPILL)
                            else if (h < 0.05f) put(wx, floorAirY, wz, BlockId.RUBBLE_PILE)
                        }
                    }
                }
            }

            val propY = tier.floorY + 1
            if (propY in minY..maxY) {
                put(lx1 - 2, propY, lz0 + 2, BlockId.COMPUTER_TERMINAL)
                put(lx1 - 3, propY, lz0 + 2, BlockId.METAL_LOCKER)
                put(lx0 + 2, propY, lz1 - 2, BlockId.STORE_SHELF)
                put(lx1 - 2, propY, lz1 - 2, BlockId.TOOL_BIN)
                if (tier.isDeepVault) {
                    // Central Deep Vault payload
                    put(midX - 1, propY, midZ - 1, BlockId.SECURITY_SAFE)
                    put(midX + 1, propY, midZ - 1, BlockId.SECURITY_SAFE)
                    put(midX, propY, midZ - 1, BlockId.COMPUTER_TERMINAL)
                    put(midX - 1, propY, midZ + 1, BlockId.SUPPLY_CRATE)
                    put(midX + 1, propY, midZ + 1, BlockId.METAL_LOCKER)
                }
            }
        }

        // Continuous Lab Elevator / Maintenance Ladder Shaft from Y = -38 up to surface lobby (Y = 0)
        for (wy in -38..0) {
            put(shaftX - 1, wy, shaftZ, BlockId.REINFORCED_FRAME)
            put(shaftX, wy, shaftZ - 1, BlockId.REINFORCED_FRAME)
            put(shaftX + 1, wy, shaftZ, BlockId.CONCRETE_BRICK)
            put(shaftX, wy, shaftZ, BlockId.LADDER)
            // Keep shaft exit open on each lab level & surface lobby
            val exitOpen = wy in -21..-19 || wy in -29..-27 || wy in -38..-36 || wy == 0
            if (exitOpen) {
                put(shaftX, wy, shaftZ + 1, BlockId.AIR)
            }
        }
        put(shaftX, -39, shaftZ, BlockId.METAL_GRATE)
        put(shaftX, -30, shaftZ + 1, BlockId.METAL_GRATE)
        put(shaftX, -22, shaftZ + 1, BlockId.METAL_GRATE)
    }
}
