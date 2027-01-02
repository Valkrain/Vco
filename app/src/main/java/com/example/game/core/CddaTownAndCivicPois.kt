package com.example.game.core

import com.example.game.core.CddaPoiCompoundBuilder.CompoundCanvas
import kotlin.math.abs

/**
 * Tier 4 Item 21 — Seven town & civic Overmap POIs featuring irregular L/U/T silhouettes,
 * service alleys, drive-thrus, fenced yards, stepped roofs, and themed interior loot props.
 * Works cleanly on both single `1x1` lots (~16x16) and merged `2x1` / `1x2` lots (~44x16).
 */
internal object CddaTownAndCivicPois {

    /** Pharmacy (1x1 L-wing storefront + drive-thru awning + locked Rx vault + rear alley). */
    fun stampPharmacy(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.SIDEWALK)
        // Drive-thru asphalt lane along the west edge
        c.fillRect(0, 2, 0, 0, d - 1, BlockId.ASPHALT)
        c.fillRect(0, 2, 3, 3, 6, BlockId.COMMERCIAL_AWNING)

        val u0 = 3
        val u1 = w - 2
        val v0 = 1
        val v1 = d - 3
        // Main retail wing
        c.buildWing(
            u0, u1, v0 + 3, v1,
            height = 4,
            outerWall = if (variant % 2 == 0) BlockId.URBAN_BRICK else BlockId.CINDER_BLOCK,
            floor = BlockId.SIDEWALK,
            roof = BlockId.CINDER_BLOCK,
            window = BlockId.CRACKED_GLASS,
            doorSouthU = midU,
            doorWidth = 2,
        )
        // Rear Rx dispensary annex (creates distinct L-footprint)
        val rxU0 = (u1 - 6).coerceAtLeast(u0 + 2)
        c.buildWing(
            rxU0, u1, v0, v0 + 4,
            height = 5,
            outerWall = BlockId.CONCRETE_BRICK,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CONCRETE_BRICK,
            window = BlockId.AIR,
            doorSouthU = rxU0 + 2,
            doorWidth = 1,
            doorBlock = BlockId.IRON_DOOR,
            doorSecurity = true,
        )
        // Green awning trim along storefront
        for (u in u0..u1) c.put(u, 3, v1 + 1, BlockId.COMMERCIAL_AWNING)
        c.addRoofDetails(u0, u1, v0 + 3, v1, roofTopY = 5, count = 1)

        // Retail shelves, Rx counter, locked pharmacy safe & meds
        for (v in (v0 + 5)..(v1 - 2) step 2) {
            c.put(u0 + 2, 1, v, BlockId.STORE_SHELF)
            if (u0 + 4 < u1 - 1) c.put(u0 + 4, 1, v, BlockId.STORE_SHELF)
        }
        c.put(u1 - 2, 1, v1 - 2, BlockId.KITCHEN_COUNTER)
        c.put(u1 - 1, 1, v0 + 1, BlockId.SECURITY_SAFE)
        c.put(rxU0 + 1, 1, v0 + 1, BlockId.METAL_LOCKER)
        c.put(rxU0 + 1, 1, v0 + 2, BlockId.STORE_SHELF)
        c.put(midU, 3, v0 + 6, BlockId.CEILING_LAMP)
        c.put(rxU0 + 2, 4, v0 + 2, BlockId.LAB_FLUORESCENT)
    }

    /** Gun Store (1x1 fortified U-annex + steel shutters + shooting lane + armory safe). */
    fun stampGunStore(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.ASPHALT)
        c.fillRect(1, w - 2, 0, 1, d - 2, BlockId.SIDEWALK)

        val u0 = 1
        val u1 = w - 2
        val v0 = 1
        val v1 = d - 3
        // Fortified front showroom
        c.buildWing(
            u0, u1, v0 + 3, v1,
            height = 4,
            outerWall = if (variant % 2 == 0) BlockId.CINDER_BLOCK else BlockId.URBAN_BRICK,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CONCRETE_BRICK,
            window = BlockId.AIR,
            doorSouthU = midU - 1,
            doorWidth = 2,
            doorBlock = BlockId.IRON_DOOR,
            doorSecurity = true,
        )
        // North fortified armory & back range wall (U-wing silhouette with alley notch)
        c.buildWing(
            u0, u0 + 5, v0, v0 + 4,
            height = 5,
            outerWall = BlockId.CONCRETE_BRICK,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CONCRETE_BRICK,
            window = BlockId.AIR,
            doorSouthU = u0 + 2,
            doorWidth = 1,
            doorBlock = BlockId.BUNKER_DOOR,
            doorSecurity = true,
        )
        c.buildWing(
            u1 - 5, u1, v0, v0 + 4,
            height = 4,
            outerWall = BlockId.CORRUGATED_STEEL,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CORRUGATED_STEEL,
            window = BlockId.AIR,
            doorSouthU = u1 - 3,
            doorWidth = 1,
            doorBlock = BlockId.IRON_DOOR,
            doorSecurity = true,
        )
        // Protected steel bars/front counter & high-value safes
        for (u in (u0 + 2)..(u1 - 2) step 2) {
            c.put(u, 1, v1 - 2, BlockId.PLYWOOD_BARRICADE)
            c.put(u, 1, v0 + 5, BlockId.METAL_LOCKER)
        }
        c.put(u0 + 1, 1, v0 + 1, BlockId.SECURITY_SAFE)
        c.put(u0 + 3, 1, v0 + 1, BlockId.SECURITY_SAFE)
        c.put(u1 - 2, 1, v0 + 1, BlockId.SUPPLY_CRATE)
        c.put(u1 - 3, 1, v0 + 1, BlockId.TOOL_BIN)
        c.put(midU, 1, v1 - 4, BlockId.STORE_SHELF)
        c.put(u0 + 2, 3, v0 + 2, BlockId.EMERGENCY_LIGHT_RED)
        c.put(midU, 3, v0 + 6, BlockId.CEILING_LAMP)
        // Security fence around rear notch alley
        for (u in (u0 + 6) until (u1 - 5)) c.put(u, 1, v0, BlockId.CHAINLINK_FENCE)
        c.put(midU, 1, v0 + 1, BlockId.SANDBAG_WALL)
    }

    /** Hardware Store (1x1 or 2x1 warehouse + fenced lumber yard + rear loading bay). */
    fun stampHardwareStore(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val isWide = w >= 32
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.ASPHALT)

        val shopU1 = if (isWide) (w * 2) / 3 else (w - 5).coerceAtLeast(10)
        val yardU0 = shopU1 + 1
        val v0 = 3
        val v1 = d - 4

        // Main warehouse retail wing
        c.buildWing(
            1, shopU1, v0, v1,
            height = 5,
            outerWall = if (variant % 2 == 0) BlockId.CORRUGATED_STEEL else BlockId.CINDER_BLOCK,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CORRUGATED_STEEL,
            window = BlockId.CRACKED_GLASS,
            windowStride = 4,
            doorSouthU = shopU1 / 2,
            doorWidth = 2,
            doorEastV = (v0 + v1) / 2,
            openSouthSpan = if (isWide) (shopU1 - 7)..(shopU1 - 4) else null,
        )
        c.addRoofDetails(1, shopU1, v0, v1, roofTopY = 6, count = if (isWide) 3 else 1)

        // Rear loading dock
        c.drawLoadingBay(2, (shopU1 - 2).coerceAtLeast(6), dockV = v0 - 1, facingNorth = true)
        // Parking apron along south front
        c.drawParkingLot(1, w - 2, v1 + 1, d - 1, aisleOrientationAlongU = true)

        // Fenced outdoor lumber & garden supply yard (side annex)
        if (yardU0 < w - 2) {
            c.fillRect(yardU0, w - 2, 0, v0, v1, BlockId.GRAVEL)
            c.drawPerimeterRing(yardU0, w - 2, v0, v1, height = 3, mat = BlockId.CHAINLINK_FENCE, capMat = BlockId.IRON_BLOCK, southGateSpan = (yardU0 + 1)..(yardU0 + 2))
            for (v in (v0 + 2)..(v1 - 2) step 3) {
                c.put(yardU0 + 2, 1, v, BlockId.OAK_LOG)
                c.put(w - 3, 1, v, BlockId.SUPPLY_CRATE)
            }
        }

        // Warehouse shelving aisles & tool bins
        for (u in 3 until (shopU1 - 2) step 4) {
            for (v in (v0 + 2)..(v1 - 3) step 2) {
                c.put(u, 1, v, if ((u + v) % 4 == 0) BlockId.TOOL_BIN else BlockId.STORE_SHELF)
            }
            c.put(u, 4, (v0 + v1) / 2, BlockId.CEILING_LAMP)
        }
        c.put(2, 1, v0 + 1, BlockId.FUEL_BARREL)
        c.put(shopU1 - 2, 1, v0 + 1, BlockId.METAL_LOCKER)
    }

    /** Library (1x1 or 2x1 T-shaped classical stacks + skylight atrium + upper mezzanine). */
    fun stampLibrary(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val midU = w / 2
        val isWide = w >= 32
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)
        c.fillRect(midU - 3, midU + 3, 0, d - 5, d - 1, BlockId.SIDEWALK)

        val mainU0 = if (isWide) 4 else 2
        val mainU1 = if (isWide) w - 5 else w - 3
        val v0 = 1
        val v1 = d - 4
        val wall = if (variant % 2 == 0) BlockId.URBAN_BRICK else BlockId.SANDSTONE

        // Rear wide reading room bar of the T
        c.buildWing(
            mainU0, mainU1, v0, v0 + (d / 2).coerceAtLeast(6),
            height = 7,
            outerWall = wall,
            floor = BlockId.OAK_PLANKS,
            roof = BlockId.BRICK_BLOCK,
            window = BlockId.CRACKED_GLASS,
            windowStride = 3,
            skylight = true,
            doorNorthU = midU,
            doorWidth = 2,
        )
        // Projecting front entrance foyer forming a distinct T-silhouette
        val foyerHalf = (w / 6).coerceIn(3, 7)
        c.buildWing(
            midU - foyerHalf, midU + foyerHalf, v0 + (d / 2).coerceAtLeast(5), v1,
            height = 5,
            outerWall = wall,
            floor = BlockId.SIDEWALK,
            roof = BlockId.BRICK_BLOCK,
            window = BlockId.CRACKED_GLASS,
            windowStride = 2,
            doorSouthU = midU - 1,
            doorWidth = 2,
        )
        // Carve clean interior archway between foyer and reading wing
        c.carveAir(midU - 2, midU + 2, 1, 3, v0 + (d / 2).coerceAtLeast(5) - 1, v0 + (d / 2).coerceAtLeast(5) + 1)

        // Mezzanine reading balcony + stair run
        val rearV1 = v0 + (d / 2).coerceAtLeast(6)
        if (rearV1 - v0 >= 6) {
            c.addFloorDeck(mainU0 + 1, mainU1 - 1, v0 + 1, v0 + 3, y = 4, slab = BlockId.OAK_PLANKS)
            c.buildStairRun(mainU0 + 2, v0 + 4, yStart = 1, rise = 4, stairBlock = BlockId.WOOD_STAIRS)
        }
        // Dense rows of lootable bookshelves (skill books & manuals!) + study desks
        for (u in (mainU0 + 2)..(mainU1 - 2) step 3) {
            if (abs(u - midU) <= 2) continue
            c.put(u, 1, v0 + 2, BlockId.CDDA_BOOKSHELF)
            c.put(u, 2, v0 + 2, BlockId.BOOKSHELF)
            c.put(u, 1, rearV1 - 2, BlockId.CDDA_BOOKSHELF)
            c.put(u, 5, v0 + 2, BlockId.CDDA_BOOKSHELF)
        }
        c.put(midU - 2, 1, v0 + 3, BlockId.OFFICE_DESK)
        c.put(midU + 2, 1, v0 + 3, BlockId.OFFICE_DESK)
        c.put(midU, 1, rearV1 - 1, BlockId.COMPUTER_TERMINAL)
        c.put(midU, 6, v0 + 3, BlockId.CEILING_LAMP)
        c.put(midU - 3, 1, v1 + 1, BlockId.PARK_BENCH)
        c.put(midU + 3, 1, v1 + 1, BlockId.PARK_BENCH)
    }

    /** Church (1x1 or 2x1 cruciform nave + stepped bell tower + pews/altar + fenced graveyard). */
    fun stampChurch(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val isWide = w >= 32
        val naveU = if (isWide) w / 3 + 2 else w / 2
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.DEAD_TURF)

        val wall = if (variant % 2 == 0) BlockId.COBBLESTONE else BlockId.URBAN_BRICK
        val naveHalf = 4.coerceAtMost(w / 3)
        val u0 = (naveU - naveHalf).coerceAtLeast(1)
        val u1 = (naveU + naveHalf).coerceAtMost(w - 2)
        val v0 = 1
        val v1 = d - 3

        // Central tall nave
        c.buildWing(
            u0, u1, v0, v1,
            height = 7,
            outerWall = wall,
            floor = BlockId.OAK_PLANKS,
            roof = BlockId.DARK_OAK_PLANKS,
            window = BlockId.SOLAR_GLASS,
            windowStride = 3,
            doorSouthU = naveU - 1,
            doorWidth = 2,
        )
        // Transept cross-wings forming authentic cruciform silhouette
        val tranV0 = v0 + 2
        val tranV1 = (v0 + 6).coerceAtMost(v1 - 2)
        c.buildWing(
            (u0 - 2).coerceAtLeast(0), (u1 + 2).coerceAtMost(w - 1), tranV0, tranV1,
            height = 5,
            outerWall = wall,
            floor = BlockId.OAK_PLANKS,
            roof = BlockId.DARK_OAK_PLANKS,
            window = BlockId.SOLAR_GLASS,
            windowStride = 2,
        )
        c.carveAir(u0, u1, 1, 4, tranV0 + 1, tranV1 - 1)

        // Elevated stepped bell tower above the south vestibule
        c.buildWing(
            naveU - 2, naveU + 2, v1 - 3, v1,
            baseY = 8,
            height = 6,
            outerWall = wall,
            floor = BlockId.OAK_PLANKS,
            roof = BlockId.DARK_OAK_PLANKS,
            window = BlockId.AIR,
            parapet = false,
        )
        // Belfry spire cap
        c.fillBox(naveU - 1, naveU + 1, 15, 16, v1 - 2, v1 - 1, BlockId.DARK_OAK_PLANKS)
        c.fillBox(naveU, naveU, 17, 19, v1 - 2, v1 - 2, BlockId.IRON_BLOCK)
        c.put(naveU, 11, v1 - 1, BlockId.GOLD_BLOCK)
        c.buildStairRun(u0 + 1, v1 - 6, yStart = 1, rise = 4, stairBlock = BlockId.WOOD_STAIRS)

        // Interior pews, altar & vestry crate
        for (v in (v0 + 4)..(v1 - 3) step 2) {
            c.put(naveU - 2, 1, v, BlockId.PARK_BENCH)
            c.put(naveU + 2, 1, v, BlockId.PARK_BENCH)
        }
        c.put(naveU, 1, v0 + 1, BlockId.WOODEN_TABLE)
        c.put(naveU - 1, 1, v0 + 1, BlockId.TORCH)
        c.put(naveU + 1, 1, v0 + 1, BlockId.TORCH)
        c.put(naveU + 2, 1, v0 + 2, BlockId.SUPPLY_CRATE)
        c.put(naveU - 2, 1, v0 + 2, BlockId.CDDA_BOOKSHELF)
        c.put(naveU, 6, (v0 + v1) / 2, BlockId.CEILING_LAMP)

        // Side fenced graveyard yard on wide 2x1 church lots
        if (isWide) {
            val gy0 = u1 + 3
            val gy1 = w - 2
            if (gy1 - gy0 >= 6) {
                c.drawPerimeterRing(gy0, gy1, 2, d - 3, height = 2, mat = BlockId.CHAINLINK_FENCE, capMat = BlockId.COBBLESTONE, southGateSpan = (gy0 + 2)..(gy0 + 3))
                for (v in 4..(d - 5) step 3) {
                    for (u in (gy0 + 2)..(gy1 - 2) step 3) {
                        c.put(u, 1, v, BlockId.CINDER_BLOCK)
                        if ((u + v) % 6 == 0) c.put(u, 1, v + 1, BlockId.COARSE_DIRT)
                    }
                }
            }
        }
    }

    /** Police Station (2x1/1x2 or 1x1 L/U wing + sally port + holding cells + evidence armory). */
    fun stampPoliceStation(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val isWide = w >= 32
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.ASPHALT)

        val mainU1 = if (isWide) w - 10 else w - 2
        val v0 = 1
        val v1 = d - 4
        val wall = if (variant % 2 == 0) BlockId.CONCRETE_BRICK else BlockId.URBAN_BRICK

        // Main 2-story precinct wing
        c.buildWing(
            1, mainU1, v0, v1,
            height = 7,
            outerWall = wall,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CONCRETE_BRICK,
            window = BlockId.CRACKED_GLASS,
            windowStride = 3,
            doorSouthU = (1 + mainU1) / 2,
            doorWidth = 2,
            doorBlock = BlockId.IRON_DOOR,
            doorSecurity = true,
        )
        // Upper tactical office deck + stairwell
        c.addFloorDeck(2, mainU1 - 1, v0 + 1, v1 - 1, y = 4, slab = BlockId.CONCRETE_BRICK, openU = 3..4, openV = (v0 + 2)..(v0 + 6))
        c.buildStairRun(3, v0 + 2, yStart = 1, rise = 4)
        c.addRoofDetails(1, mainU1, v0, v1, roofTopY = 8, count = if (isWide) 3 else 1)

        // Holding cell block with iron-barred doors along the north side
        val cellWallV = v0 + 4
        c.partitionWallV(cellWallV, 2, mainU1 - 1, 1, 3, BlockId.CINDER_BLOCK, doorUs = listOf(6, 10, if (isWide) 14 else 10).distinct(), doorBlock = BlockId.IRON_DOOR, isSecurity = true, forceLocked = true)
        c.partitionWallU(8, v0 + 1, cellWallV, 1, 3, BlockId.CINDER_BLOCK)
        if (isWide) {
            c.partitionWallU(12, v0 + 1, cellWallV, 1, 3, BlockId.CINDER_BLOCK)
            c.partitionWallU(16, v0 + 1, cellWallV, 1, 3, BlockId.CINDER_BLOCK)
        }
        c.put(5, 1, v0 + 2, BlockId.CANVAS_COT)
        c.put(9, 1, v0 + 2, BlockId.CANVAS_COT)

        // Evidence armory room + dispatch desks
        val armU = (mainU1 - 5).coerceAtLeast(6)
        c.partitionWallU(armU, v0 + 1, v1 - 2, 1, 3, BlockId.CONCRETE_BRICK, doorVs = listOf(v1 - 4), doorBlock = BlockId.BUNKER_DOOR, isSecurity = true, forceLocked = true)
        c.put(mainU1 - 2, 1, v0 + 2, BlockId.SECURITY_SAFE)
        c.put(mainU1 - 3, 1, v0 + 2, BlockId.METAL_LOCKER)
        c.put(mainU1 - 2, 1, v0 + 4, BlockId.SUPPLY_CRATE)
        c.put(mainU1 - 3, 5, v0 + 2, BlockId.SECURITY_SAFE)
        c.put(armU - 2, 1, v1 - 2, BlockId.OFFICE_DESK)
        c.put(armU - 3, 1, v1 - 2, BlockId.COMPUTER_TERMINAL)
        c.put(mainU1 - 2, 5, v1 - 2, BlockId.COMPUTER_TERMINAL)
        c.put(4, 5, v1 - 2, BlockId.METAL_LOCKER)
        c.put((1 + mainU1) / 2, 3, v0 + 6, BlockId.CEILING_LAMP)
        c.put((1 + mainU1) / 2, 7, v0 + 6, BlockId.LAB_FLUORESCENT)

        // Side fenced sally port & cruiser parking apron
        if (isWide) {
            c.drawParkingLot(mainU1 + 1, w - 2, v0, v1, aisleOrientationAlongU = false)
            c.drawPerimeterRing(mainU1 + 1, w - 2, v0, v1, height = 3, mat = BlockId.CHAINLINK_FENCE, southGateSpan = (mainU1 + 3)..(mainU1 + 6))
        }
        c.drawParkingLot(1, w - 2, v1 + 1, d - 1, aisleOrientationAlongU = true)
    }

    /** Fire Station (2x1/1x2 or 1x1 dual apparatus bays + hose-drying tower + barracks wing). */
    fun stampFireStation(c: CompoundCanvas, variant: Int) {
        val w = c.sizeU
        val d = c.sizeV
        val isWide = w >= 32
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.ASPHALT)

        val bayU1 = if (isWide) w / 2 + 2 else w - 2
        val v0 = 1
        val v1 = d - 5
        val wall = if (variant % 2 == 0) BlockId.URBAN_BRICK else BlockId.BRICK_BLOCK

        // Apparatus truck bay with wide open south roll-up bays
        c.buildWing(
            1, bayU1, v0, v1,
            height = 6,
            outerWall = wall,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CINDER_BLOCK,
            window = BlockId.CRACKED_GLASS,
            windowStride = 4,
            openSouthSpan = 3..(bayU1 - 2),
        )
        // Wide paved apron driveway in front of truck bays
        c.fillRect(1, bayU1, 0, v1 + 1, d - 1, BlockId.SIDEWALK)
        for (u in 3..(bayU1 - 2) step 4) c.put(u, 0, d - 2, BlockId.ASPHALT_STRIPE)

        // Elevated hose-drying tower (distinctive vertical silhouette!)
        c.buildWing(
            1, 5, v0, v0 + 4,
            baseY = 7,
            height = 7,
            outerWall = wall,
            floor = BlockId.INDUSTRIAL_FLOOR,
            roof = BlockId.CINDER_BLOCK,
            window = BlockId.CRACKED_GLASS,
            windowStride = 2,
        )
        c.put(2, 11, v0 + 2, BlockId.EMERGENCY_LIGHT_RED)
        for (y in 1..11) c.put(2, y, v0 + 1, BlockId.LADDER)

        // Apparatus bay gear, lockers, tool bins & fuel barrels
        c.put(2, 1, v0 + 2, BlockId.FUEL_BARREL)
        c.put(bayU1 - 2, 1, v0 + 2, BlockId.TOOL_BIN)
        c.put(bayU1 - 2, 1, v0 + 4, BlockId.METAL_LOCKER)
        c.put(bayU1 - 3, 1, v0 + 2, BlockId.SUPPLY_CRATE)
        c.put((1 + bayU1) / 2, 5, (v0 + v1) / 2, BlockId.CEILING_LAMP)

        // Attached 2-story firefighter barracks/kitchen wing on 2x1 lots
        if (isWide) {
            val brU0 = bayU1 + 1
            val brU1 = w - 2
            c.buildWing(
                brU0, brU1, v0 + 1, v1,
                height = 7,
                outerWall = wall,
                floor = BlockId.OAK_PLANKS,
                roof = BlockId.CINDER_BLOCK,
                window = BlockId.CRACKED_GLASS,
                doorSouthU = (brU0 + brU1) / 2,
                doorWidth = 2,
            )
            c.addFloorDeck(brU0 + 1, brU1 - 1, v0 + 2, v1 - 1, y = 4, slab = BlockId.OAK_PLANKS, openU = (brU0 + 1)..(brU0 + 2), openV = (v0 + 3)..(v0 + 7))
            c.buildStairRun(brU0 + 1, v0 + 3, yStart = 1, rise = 4, stairBlock = BlockId.WOOD_STAIRS)
            c.carveAir(bayU1, bayU1 + 1, 1, 3, (v0 + v1) / 2, (v0 + v1) / 2 + 1)

            // Barracks beds, kitchen, medical lockers
            for (u in (brU0 + 4)..(brU1 - 2) step 3) {
                c.putBed(u, 5, v0 + 3, BlockOrientation.FACING_SOUTH)
                c.put(u, 1, v0 + 3, BlockId.KITCHEN_COUNTER)
            }
            c.put(brU1 - 2, 1, v1 - 2, BlockId.SOFA_COUCH)
            c.put(brU1 - 3, 1, v1 - 2, BlockId.WOODEN_TABLE)
            c.put(brU1 - 2, 5, v1 - 2, BlockId.METAL_LOCKER)
            c.put((brU0 + brU1) / 2, 3, (v0 + v1) / 2, BlockId.CEILING_LAMP)
            c.put((brU0 + brU1) / 2, 7, (v0 + v1) / 2, BlockId.CEILING_LAMP)
        }
    }
}
