package com.example.game.core

import com.example.game.core.CddaPoiCompoundBuilder.CompoundCanvas
import kotlin.math.abs

/**
 * Tier 4 Item 21 — Six large & flagship multi-lot Overmap POIs (`2x2`, `3x2`, and `3x3`):
 * - [stampSchool]: H/U-wing courtyard campus with gym, cafeteria, classrooms & bus loop
 * - [stampShoppingMall]: Flagship `3x2`–`3x3` (~48x74 to ~74x74) mega-mall with skylight atrium,
 *   upper mezzanine balconies, anchor wings, food court, loading docks & broad striped parking lot
 * - [stampPrison]: Fortified `3x2`–`2x2` double-fence compound with 4 corner watchtowers & cellblocks
 * - [stampMine]: `2x2` surface yard with tall headframe aligned to deep subterranean shafts
 * - [stampLandfill]: `3x2`–`2x2` terraced rubble mounds, sorting shed & toxic leachate pools
 * - [stampNuclearPlant]: `3x2`–`2x2` hyperboloid cooling towers, reactor containment dome & turbine hall
 */
internal object CddaFlagshipPois {

    /** School (2x2 or 2x1 H/U-wing campus with central courtyard, gym, cafeteria & bus loop). */
    fun stampSchool(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val isLarge = d >= 32
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
        val wall = if (variant % 2 == 0) BlockId.URBAN_BRICK else BlockId.BRICK_BLOCK

        val pad = 2
        val bU0 = pad
        val bU1 = w - 1 - pad
        val bV0 = pad
        val bV1 = if (isLarge) d - 10 else d - 4

        // Front bus loop / drop-off apron
        if (isLarge) {
            c.drawParkingLot(pad, w - 1 - pad, bV1 + 2, d - 1, aisleOrientationAlongU = true)
            c.fillRect(midU - 4, midU + 4, 0, bV1, d - 1, BlockId.SIDEWALK)
        }

        val wingW = (w / 4).coerceIn(8, 13)
        // Left (West) classroom wing
        c.buildWing(bU0, bU0 + wingW, bV0, bV1, height = 7, outerWall = wall, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CINDER_BLOCK, doorEastV = (bV0 + bV1) / 2)
        c.addFloorDeck(bU0 + 1, bU0 + wingW - 1, bV0 + 1, bV1 - 1, y = 4, slab = BlockId.CONCRETE_BRICK, openU = (bU0 + 2)..(bU0 + 3), openV = (bV0 + 3)..(bV0 + 7))
        c.buildStairRun(bU0 + 2, bV0 + 3, yStart = 1, rise = 4)

        // Right (East) gym + auditorium wing (taller roof!)
        c.buildWing(bU1 - wingW, bU1, bV0, bV1, height = 9, outerWall = wall, floor = BlockId.OAK_PLANKS, roof = BlockId.CORRUGATED_STEEL, window = BlockId.CRACKED_GLASS, windowStride = 4, doorWestV = (bV0 + bV1) / 2)
        c.addRoofDetails(bU1 - wingW, bU1, bV0, bV1, roofTopY = 10, count = 2)

        // Connecting cross-hallway (forms H-wing with central open courtyard when large!)
        val hallV0 = if (isLarge) (bV0 + bV1) / 2 - 4 else bV0
        val hallV1 = if (isLarge) (bV0 + bV1) / 2 + 4 else bV0 + 6
        c.buildWing(bU0 + wingW - 1, bU1 - wingW + 1, hallV0, hallV1, height = 5, outerWall = wall, floor = BlockId.SIDEWALK, roof = BlockId.CINDER_BLOCK, skylight = true, doorSouthU = midU - 1, doorNorthU = midU - 1, doorWidth = 2)
        c.carveAir(bU0 + wingW - 1, bU0 + wingW + 1, 1, 3, hallV0 + 2, hallV1 - 2)
        c.carveAir(bU1 - wingW - 1, bU1 - wingW + 1, 1, 3, hallV0 + 2, hallV1 - 2)

        // Courtyard benches & flagpole
        if (isLarge) {
            c.fillRect(bU0 + wingW + 2, bU1 - wingW - 2, 0, hallV1 + 2, bV1, BlockId.SIDEWALK)
            for (y in 1..9) c.put(midU, y, bV1 - 2, BlockId.IRON_BLOCK)
            c.put(midU - 4, 1, hallV1 + 3, BlockId.PARK_BENCH)
            c.put(midU + 4, 1, hallV1 + 3, BlockId.PARK_BENCH)
        }

        // Classroom desks, lockers, library shelves & cafeteria tables
        for (v in (bV0 + 4)..(bV1 - 3) step 4) {
            c.put(bU0 + wingW - 2, 1, v, BlockId.METAL_LOCKER)
            c.put(bU0 + 4, 1, v, BlockId.OFFICE_DESK)
            c.put(bU0 + 5, 5, v, BlockId.OFFICE_DESK)
            c.put(bU0 + wingW - 2, 5, v, BlockId.CDDA_BOOKSHELF)
        }
        c.put(midU - 3, 1, (hallV0 + hallV1) / 2, BlockId.WOODEN_TABLE)
        c.put(midU + 3, 1, (hallV0 + hallV1) / 2, BlockId.WOODEN_TABLE)
        c.put(bU1 - 3, 1, bV0 + 3, BlockId.SUPPLY_CRATE)
        c.put(bU1 - 4, 1, bV0 + 3, BlockId.METAL_LOCKER)
        c.put(midU, 4, (hallV0 + hallV1) / 2, BlockId.CEILING_LAMP)
        c.put(bU1 - wingW / 2, 7, (bV0 + bV1) / 2, BlockId.CEILING_LAMP)
    }

    /**
     * Flagship Shopping Mall (`3x3`, `3x2`, `2x3`, or `2x2` — up to ~74x74 blocks!).
     * Features wide parking apron, rear loading bays, grand skylight atrium, 2-story mezzanine
     * balconies, anchor department stores, food court, kiosks & service alleys.
     */
    fun stampShoppingMall(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val parkingDepth = (d / 4).coerceIn(8, 16)
        val dockDepth = 4
        val mallU0 = 2
        val mallU1 = w - 3
        val mallV0 = dockDepth + 1
        val mallV1 = d - parkingDepth - 1
        val mallMidV = (mallV0 + mallV1) / 2
        val wall = if (variant % 2 == 0) BlockId.CONCRETE_BRICK else BlockId.URBAN_BRICK

        // Outer broad parking ocean & rear truck service road/loading bays
        c.drawParkingLot(0, w - 1, mallV1 + 1, d - 1, aisleOrientationAlongU = true)
        c.fillRect(0, w - 1, 0, 0, dockDepth, BlockId.ASPHALT)
        c.fillRect(0, mallU0 - 1, 0, mallV0, mallV1, BlockId.ASPHALT)
        c.fillRect(mallU1 + 1, w - 1, 0, mallV0, mallV1, BlockId.ASPHALT)
        c.drawLoadingBay(mallU0 + 4, mallU1 - 4, dockV = mallV0 - 1, facingNorth = true)

        // Grand 2-story mall shell with stepped skylight atrium ceiling
        c.buildWing(
            mallU0, mallU1, mallV0, mallV1,
            height = 9,
            outerWall = wall,
            floor = BlockId.SIDEWALK,
            roof = BlockId.CINDER_BLOCK,
            window = BlockId.CRACKED_GLASS,
            windowStride = 5,
            skylight = true,
            doorSouthU = midU - 2,
            doorNorthU = midU - 1,
            doorWestV = mallMidV - 1,
            doorEastV = mallMidV - 1,
            doorWidth = 4,
        )
        // Grand marquee awning above main south entrance
        c.fillRect(midU - 6, midU + 6, 4, mallV1 + 1, mallV1 + 3, BlockId.COMMERCIAL_AWNING)
        c.addRoofDetails(mallU0, mallU1, mallV0, mallV1, roofTopY = 10, count = 5)

        // Raised central skylight atrium clerestory (stepped roof!)
        val atrU0 = (midU - (w / 6).coerceIn(5, 11)).coerceAtLeast(mallU0 + 5)
        val atrU1 = (midU + (w / 6).coerceIn(5, 11)).coerceAtMost(mallU1 - 5)
        val atrV0 = (mallMidV - (d / 8).coerceIn(4, 9)).coerceAtLeast(mallV0 + 5)
        val atrV1 = (mallMidV + (d / 8).coerceIn(4, 9)).coerceAtMost(mallV1 - 5)
        c.fillBox(atrU0, atrU1, 10, 11, atrV0, atrV1, BlockId.AIR)
        for (v in atrV0..atrV1) {
            for (u in atrU0..atrU1) {
                val rim = u == atrU0 || u == atrU1 || v == atrV0 || v == atrV1
                if (rim) {
                    c.put(u, 11, v, BlockId.IRON_BLOCK)
                    c.put(u, 12, v, BlockId.CINDER_BLOCK)
                } else {
                    c.put(u, 12, v, if ((u + v) % 4 == 0) BlockId.IRON_BLOCK else BlockId.CRACKED_GLASS)
                }
            }
        }

        // Upper-level mezzanine balcony wrapping around the open atrium void
        c.addFloorDeck(mallU0 + 1, mallU1 - 1, mallV0 + 1, mallV1 - 1, y = 5, slab = BlockId.SIDEWALK, openU = atrU0..atrU1, openV = atrV0..atrV1)
        // Safety railings around the mezzanine atrium rim
        for (u in atrU0..atrU1) {
            c.put(u, 6, atrV0, BlockId.FENCE)
            c.put(u, 6, atrV1, BlockId.FENCE)
        }
        for (v in atrV0..atrV1) {
            c.put(atrU0, 6, v, BlockId.FENCE)
            c.put(atrU1, 6, v, BlockId.FENCE)
        }

        // Twin wide atrium stairwells connecting ground concourse to upper mezzanine
        c.buildStairRun(atrU0 - 2, mallMidV - 3, yStart = 1, rise = 5)
        c.buildStairRun(atrU1 + 2, mallMidV - 3, yStart = 1, rise = 5)

        // Anchor store wing partitions (west electronics/hardware, east pharmacy/sporting/apparel)
        val westWallU = mallU0 + ((mallU1 - mallU0) / 4).coerceIn(7, 15)
        val eastWallU = mallU1 - ((mallU1 - mallU0) / 4).coerceIn(7, 15)
        c.partitionWallU(westWallU, mallV0 + 1, mallV1 - 1, 1, 4, BlockId.DRYWALL, doorVs = listOf(mallV0 + 5, mallMidV, mallV1 - 5))
        c.partitionWallU(eastWallU, mallV0 + 1, mallV1 - 1, 1, 4, BlockId.DRYWALL, doorVs = listOf(mallV0 + 5, mallMidV, mallV1 - 5))
        c.partitionWallU(westWallU, mallV0 + 1, mallV1 - 1, 6, 9, BlockId.DRYWALL, doorVs = listOf(mallV0 + 5, mallMidV, mallV1 - 5))
        c.partitionWallU(eastWallU, mallV0 + 1, mallV1 - 1, 6, 9, BlockId.DRYWALL, doorVs = listOf(mallV0 + 5, mallMidV, mallV1 - 5))

        // Populate retail aisles on BOTH floors
        for (v in (mallV0 + 3)..(mallV1 - 3) step 4) {
            c.put(mallU0 + 3, 1, v, BlockId.STORE_SHELF)
            c.put(mallU0 + 5, 1, v, BlockId.TOOL_BIN)
            c.put(mallU1 - 3, 1, v, BlockId.STORE_SHELF)
            c.put(mallU1 - 5, 1, v, BlockId.METAL_LOCKER)
            c.put(mallU0 + 3, 6, v, BlockId.STORE_SHELF)
            c.put(mallU1 - 3, 6, v, BlockId.CDDA_BOOKSHELF)
        }
        // Central atrium planter / fountain + food court seating
        c.fillRect(midU - 2, midU + 2, 1, mallMidV - 2, mallMidV + 2, BlockId.CONCRETE_BRICK)
        c.fillRect(midU - 1, midU + 1, 1, mallMidV - 1, mallMidV + 1, BlockId.WATER)
        for (u in (atrU0 + 1)..(atrU1 - 1) step 4) {
            c.put(u, 1, atrV0 + 1, BlockId.WOODEN_TABLE)
            c.put(u, 1, atrV1 - 1, BlockId.PARK_BENCH)
        }
        // Back security office safe & mall terminals
        c.put(mallU0 + 2, 1, mallV0 + 2, BlockId.SECURITY_SAFE)
        c.put(mallU1 - 2, 1, mallV0 + 2, BlockId.SECURITY_SAFE)
        c.put(midU, 1, mallV0 + 2, BlockId.COMPUTER_TERMINAL)
        c.put(midU, 6, mallV0 + 2, BlockId.COMPUTER_TERMINAL)
        c.put(mallU0 + 4, 4, mallMidV, BlockId.CEILING_LAMP)
        c.put(mallU1 - 4, 4, mallMidV, BlockId.CEILING_LAMP)
        c.put(mallU0 + 4, 9, mallMidV, BlockId.CEILING_LAMP)
        c.put(mallU1 - 4, 9, mallMidV, BlockId.CEILING_LAMP)
    }

    /** Prison (`3x2`, `2x3`, or `2x2` fortified double-ring compound with watchtowers & cellblocks). */
    fun stampPrison(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.GRAVEL)

        // Outer fortified double ring + 4 corner elevated guard watchtowers
        c.drawPerimeterRing(
            0, w - 1, 0, d - 1,
            height = 5,
            mat = if (variant % 2 == 0) BlockId.CHAINLINK_FENCE else BlockId.CONCRETE_BRICK,
            capMat = BlockId.IRON_BLOCK,
            southGateSpan = (midU - 3)..(midU + 3),
            doubleRing = true,
            guardTowers = true,
        )

        val inU0 = 5
        val inU1 = w - 6
        val inV0 = 5
        val inV1 = d - 6
        val yardV1 = inV1 - 2
        val blockV1 = (inV0 + (inV1 - inV0) / 2 + 2).coerceAtMost(inV1 - 6)

        // West & East high-security cellblocks framing a central yard (U-layout)
        val wingW = ((inU1 - inU0) / 3).coerceIn(8, 13)
        c.buildWing(inU0, inU0 + wingW, inV0, blockV1, height = 7, outerWall = BlockId.CONCRETE_BRICK, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CONCRETE_BRICK, window = BlockId.AIR, doorEastV = (inV0 + blockV1) / 2, doorBlock = BlockId.IRON_DOOR, doorSecurity = true)
        c.buildWing(inU1 - wingW, inU1, inV0, blockV1, height = 7, outerWall = BlockId.CONCRETE_BRICK, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CONCRETE_BRICK, window = BlockId.AIR, doorWestV = (inV0 + blockV1) / 2, doorBlock = BlockId.IRON_DOOR, doorSecurity = true)

        // North warden / armory / cafeteria spine connecting the cellblocks
        c.buildWing(inU0 + wingW - 1, inU1 - wingW + 1, inV0, inV0 + 9, height = 6, outerWall = BlockId.CONCRETE_BRICK, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CONCRETE_BRICK, window = BlockId.CRACKED_GLASS, doorSouthU = midU - 1, doorWidth = 2, doorBlock = BlockId.BUNKER_DOOR, doorSecurity = true)

        // Cellblock partitions & locked iron cell doors + cots
        for (v in (inV0 + 3)..(blockV1 - 3) step 3) {
            c.partitionWallV(v, inU0 + 1, inU0 + 5, 1, 3, BlockId.CINDER_BLOCK, doorUs = listOf(inU0 + 5), doorBlock = BlockId.IRON_DOOR, isSecurity = true, forceLocked = true)
            c.put(inU0 + 2, 1, v + 1, BlockId.CANVAS_COT)
            c.partitionWallV(v, inU1 - 5, inU1 - 1, 1, 3, BlockId.CINDER_BLOCK, doorUs = listOf(inU1 - 5), doorBlock = BlockId.IRON_DOOR, isSecurity = true, forceLocked = true)
            c.put(inU1 - 2, 1, v + 1, BlockId.CANVAS_COT)
        }
        // Central secure sally-port checkpoint + yard concrete pad
        c.fillRect(inU0 + wingW + 1, inU1 - wingW - 1, 0, inV0 + 10, yardV1, BlockId.SIDEWALK)
        c.put(midU - 3, 1, yardV1 - 3, BlockId.PARK_BENCH)
        c.put(midU + 3, 1, yardV1 - 3, BlockId.PARK_BENCH)

        // Warden armory & riot lockers
        c.put(midU - 3, 1, inV0 + 2, BlockId.SECURITY_SAFE)
        c.put(midU + 3, 1, inV0 + 2, BlockId.SECURITY_SAFE)
        c.put(midU, 1, inV0 + 2, BlockId.COMPUTER_TERMINAL)
        c.put(midU - 2, 1, inV0 + 4, BlockId.METAL_LOCKER)
        c.put(midU + 2, 1, inV0 + 4, BlockId.SUPPLY_CRATE)
        c.put(midU, 5, inV0 + 4, BlockId.EMERGENCY_LIGHT_RED)
        c.put(inU0 + 3, 5, (inV0 + blockV1) / 2, BlockId.LAB_FLUORESCENT)
        c.put(inU1 - 3, 5, (inV0 + blockV1) / 2, BlockId.LAB_FLUORESCENT)
    }

    /** Mine (`2x2` surface yard with tall headframe over the vertical shaft to deep galleries). */
    fun stampMine(c: CompoundCanvas, compound: PoiCompound, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val shaftU = w / 2
        val shaftV = d / 2
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.COARSE_DIRT)
        c.fillRect(3, w - 4, 0, 3, d - 4, BlockId.GRAVEL)

        // Perimeter chainlink fence
        c.drawPerimeterRing(1, w - 2, 1, d - 2, height = 3, mat = BlockId.CHAINLINK_FENCE, capMat = BlockId.AIR, southGateSpan = (shaftU - 3)..(shaftU + 3))

        // Tall timber/steel mine headframe directly above the central vertical shaft
        val hf = 3
        for (y in 1..11) {
            c.put(shaftU - hf, y, shaftV - hf, BlockId.OAK_LOG)
            c.put(shaftU + hf, y, shaftV - hf, BlockId.OAK_LOG)
            c.put(shaftU - hf, y, shaftV + hf, BlockId.OAK_LOG)
            c.put(shaftU + hf, y, shaftV + hf, BlockId.OAK_LOG)
        }
        c.fillBox(shaftU - hf, shaftU + hf, 11, 12, shaftV - hf, shaftV + hf, BlockId.CORRUGATED_STEEL)
        c.put(shaftU, 10, shaftV, BlockId.LANTERN)
        // Clear open shaft collar + safety rail
        c.fillRect(shaftU - 1, shaftU + 1, 0, shaftV - 1, shaftV + 1, BlockId.AIR)
        c.put(shaftU, 0, shaftV, BlockId.LADDER)
        for (u in (shaftU - 2)..(shaftU + 2)) {
            if (u != shaftU) c.put(u, 1, shaftV - 2, BlockId.FENCE)
        }

        // Rail track extending from shaft to ore crusher shed
        for (u in 4 until (w - 4)) {
            c.put(u, 0, shaftV, BlockId.SUBWAY_RAIL)
        }
        // Ore crusher & equipment shed (west)
        c.buildWing(3, 12, 4, 14, height = 5, outerWall = BlockId.CORRUGATED_STEEL, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CORRUGATED_STEEL, doorSouthU = 7, doorEastV = 9)
        c.put(5, 1, 6, BlockId.TOOL_BIN)
        c.put(7, 1, 6, BlockId.SUPPLY_CRATE)
        c.put(9, 1, 6, BlockId.FUEL_BARREL)
        c.put(5, 4, 9, BlockId.CEILING_LAMP)

        // Foreman office (east)
        val offU0 = (w - 13).coerceAtLeast(15)
        c.buildWing(offU0, w - 4, 4, 12, height = 4, outerWall = if (variant % 2 == 0) BlockId.BARN_PLANK else BlockId.CINDER_BLOCK, floor = BlockId.OAK_PLANKS, roof = BlockId.CORRUGATED_STEEL, doorSouthU = offU0 + 3)
        c.put(offU0 + 2, 1, 6, BlockId.OFFICE_DESK)
        c.put(offU0 + 4, 1, 6, BlockId.SECURITY_SAFE)
        c.put(offU0 + 2, 1, 8, BlockId.METAL_LOCKER)

        // Tailings & ore spoil mound (south-east corner)
        val moundU = w - 9
        val moundV = d - 9
        for (dv in -5..5) {
            for (du in -5..5) {
                val dist = kotlin.math.sqrt((du * du + dv * dv).toFloat())
                val h = (4.5f - dist).toInt()
                for (y in 1..h) {
                    val mat = when {
                        (du + dv + y) % 5 == 0 -> BlockId.IRON_ORE
                        (du - dv + y) % 4 == 0 -> BlockId.COAL_ORE
                        else -> BlockId.COBBLESTONE
                    }
                    c.put(moundU + du, y, moundV + dv, mat)
                }
            }
        }
        // Keep exact anchor coordinates deterministic (reference param prevents lint warnings)
        if (compound.spanX >= 2) c.put(shaftU + 2, 1, shaftV + 2, BlockId.SUPPLY_CRATE)
    }

    /** Landfill (`3x2`, `2x3`, or `2x2` terraced rubble/waste mounds + sorting shed + toxic leachate pools). */
    fun stampLandfill(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.COARSE_DIRT)
        c.drawPerimeterRing(1, w - 2, 1, d - 2, height = 3, mat = BlockId.CHAINLINK_FENCE, capMat = BlockId.AIR, southGateSpan = (midU - 3)..(midU + 3))

        // Terraced waste & scrap mounds across the back/east yard
        val moundCenters = listOf(
            Triple(w / 3, d / 3, 6.5f),
            Triple((w * 2) / 3, d / 3 + 2, 7.5f),
            Triple(w / 2, (d * 2) / 3 - 2, 5.5f),
        )
        for ((mu, mv, mr) in moundCenters) {
            val ir = mr.toInt() + 1
            for (dv in -ir..ir) {
                for (du in -ir..ir) {
                    val dist = kotlin.math.sqrt((du * du + dv * dv).toFloat())
                    val h = ((mr - dist) * 0.85f).toInt()
                    for (y in 1..h) {
                        val pick = abs(c.hash(mu + du, mv + dv, 311 + y)) % 12
                        val mat = when (pick) {
                            0, 1 -> BlockId.SCRAP_PANEL
                            2 -> BlockId.RUBBLE_PILE
                            3 -> BlockId.CORRUGATED_STEEL
                            4, 5 -> BlockId.GRAVEL
                            6 -> BlockId.COARSE_DIRT
                            else -> BlockId.RUBBLE
                        }
                        c.put(mu + du, y, mv + dv, mat)
                    }
                }
            }
        }

        // Toxic leachate pools (CHEMICAL_SPILL + MURKY_SLUDGE)
        val poolCenters = listOf((w / 4) to (d - 9), ((w * 3) / 4) to (d - 11))
        for ((pu, pv) in poolCenters) {
            for (dv in -4..4) {
                for (du in -5..5) {
                    val nd = (du * du) / 25f + (dv * dv) / 16f
                    if (nd <= 1.0f) {
                        c.put(pu + du, 0, pv + dv, if (nd <= 0.45f) BlockId.CHEMICAL_SPILL else BlockId.MURKY_SLUDGE)
                    }
                }
            }
            c.put(pu + 2, 1, pv - 4, BlockId.FUEL_BARREL)
        }

        // Weigh station & scrap sorting shed near the front gate
        c.buildWing(4, 14, d - 13, d - 4, height = 4, outerWall = if (variant % 2 == 0) BlockId.CORRUGATED_STEEL else BlockId.SCRAP_PANEL, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CORRUGATED_STEEL, doorSouthU = 8, openSouthSpan = 10..12)
        c.put(6, 1, d - 11, BlockId.TOOL_BIN)
        c.put(8, 1, d - 11, BlockId.SUPPLY_CRATE)
        c.put(12, 1, d - 11, BlockId.METAL_LOCKER)
        c.put(6, 1, d - 8, BlockId.COMPUTER_TERMINAL)
        c.put(8, 3, d - 8, BlockId.CEILING_LAMP)
    }

    /** Nuclear Plant (`3x2`, `2x3`, or `2x2` cooling towers, containment dome, turbine hall & switchyard). */
    fun stampNuclearPlant(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val isLarge = w >= 42
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.GRAVEL)
        c.drawPerimeterRing(
            0, w - 1, 0, d - 1,
            height = 4,
            mat = BlockId.CHAINLINK_FENCE,
            capMat = BlockId.IRON_BLOCK,
            southGateSpan = (midU - 4)..(midU + 4),
            doubleRing = isLarge,
            guardTowers = isLarge,
        )

        // Concrete apron pads under plant campus
        c.fillRect(4, w - 5, 0, 4, d - 5, BlockId.INDUSTRIAL_FLOOR)

        // 1) Reactor containment dome (severe radiation core!)
        val domeU = (w * 0.34f).toInt().coerceIn(13, w - 15)
        val domeV = (d * 0.42f).toInt().coerceIn(12, d - 14)
        c.drawContainmentDome(domeU, domeV, radius = 8, wallHeight = 9)

        // 2) Twin tapered hyperboloid cooling towers (eastern skyline signature!)
        val towerR = if (isLarge) 8.5f else 6.8f
        val towerH = if (isLarge) 22 else 17
        val towerU = (w - 13).coerceAtLeast(domeU + 16)
        c.drawCoolingTower(towerU, 13, baseRadius = towerR, height = towerH)
        if (d >= 40) {
            c.drawCoolingTower(towerU, d - 14, baseRadius = towerR, height = towerH)
        } else if (isLarge && variant % 2 == 0) {
            c.drawCoolingTower((towerU - 14).coerceAtLeast(domeU + 14), 13, baseRadius = towerR * 0.85f, height = towerH - 3)
        }

        // 3) Turbine hall & control building connecting to containment
        val hallU0 = 4
        val hallU1 = (domeU - 6).coerceAtLeast(12)
        val hallV0 = (domeV + 9).coerceAtMost(d - 16)
        val hallV1 = d - 6
        if (hallU1 > hallU0 + 4 && hallV1 > hallV0 + 4) {
            c.buildWing(hallU0, hallU1, hallV0, hallV1, height = 6, outerWall = BlockId.CONCRETE_BRICK, floor = BlockId.INDUSTRIAL_FLOOR, roof = BlockId.CONCRETE_BRICK, doorEastV = (hallV0 + hallV1) / 2, doorSouthU = (hallU0 + hallU1) / 2, doorBlock = BlockId.BUNKER_DOOR, doorSecurity = true)
            c.put(hallU0 + 2, 1, hallV0 + 2, BlockId.COMPUTER_TERMINAL)
            c.put(hallU0 + 4, 1, hallV0 + 2, BlockId.COMPUTER_TERMINAL)
            c.put(hallU0 + 2, 1, hallV1 - 2, BlockId.SECURITY_SAFE)
            c.put(hallU1 - 2, 1, hallV0 + 2, BlockId.FUEL_GENERATOR)
            c.put((hallU0 + hallU1) / 2, 4, (hallV0 + hallV1) / 2, BlockId.LAB_FLUORESCENT)
        }

        // 4) Switchyard transformers & cooling hazard barrels
        val swU0 = (domeU + 2).coerceAtMost(w - 10)
        val swV0 = d - 11
        for (u in swU0..(swU0 + 6).coerceAtMost(w - 6) step 3) {
            c.put(u, 1, swV0, BlockId.IRON_BLOCK)
            c.put(u, 2, swV0, BlockId.COPPER_BLOCK)
            c.put(u, 1, swV0 + 2, BlockId.FUEL_BARREL)
        }
        c.put(domeU, 1, d - 6, BlockId.SUPPLY_CRATE)
    }
}
