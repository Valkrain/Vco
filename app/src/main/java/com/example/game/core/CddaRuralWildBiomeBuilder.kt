package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor

/**
 * Procedural landmarks, rural/wild lot structures (3+ variants each), trees, reeds,
 * and forageable bushes for FARM, FIELD, RANCH, WOODS, FOREST, and SWAMP biomes.
 * Fully deterministic and order-independent per chunk column.
 */
internal object CddaRuralWildBiomeBuilder {

    fun variantCountFor(district: UrbanDistrict): Int = when (district) {
        UrbanDistrict.FARM,
        UrbanDistrict.FIELD,
        UrbanDistrict.RANCH,
        UrbanDistrict.WOODS,
        UrbanDistrict.FOREST,
        UrbanDistrict.SWAMP -> 3
        else -> 0
    }

    fun stampLot(
        district: UrbanDistrict,
        canvas: CddaBuildingVariants.LotCanvas,
        variant: Int,
        rDet: Int,
    ) {
        when (district) {
            UrbanDistrict.FARM -> stampFarm(canvas, variant, rDet)
            UrbanDistrict.FIELD -> stampField(canvas, variant, rDet)
            UrbanDistrict.RANCH -> stampRanch(canvas, variant, rDet)
            UrbanDistrict.WOODS -> stampWoods(canvas, variant, rDet)
            UrbanDistrict.FOREST -> stampForest(canvas, variant, rDet)
            UrbanDistrict.SWAMP -> stampSwamp(canvas, variant, rDet)
            else -> Unit
        }
    }

    private fun stampFarm(c: CddaBuildingVariants.LotCanvas, variant: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        when (variant) {
            0 -> {
                // Red timber barn + silo + plowed crop plots
                val bU1 = (w / 2).coerceAtLeast(6)
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.PASTURE_TURF)
                c.room(
                    u0 = 1, u1 = bU1, v0 = 1, v1 = d - 5, height = 5,
                    outerWall = BlockId.BARN_PLANK, innerWall = BlockId.BARN_PLANK,
                    floor = BlockId.OAK_PLANKS, window = BlockId.CRACKED_GLASS,
                    roof = BlockId.AIR, doorU = 3, doorWidth = 2, skylight = false,
                )
                c.gabledRoof(1, bU1, 1, d - 5, baseY = 6, roofMat = BlockId.CORRUGATED_STEEL, gableMat = BlockId.BARN_PLANK, ceilingMat = BlockId.AIR)
                c.put(2, 1, 2, BlockId.SUPPLY_CRATE)
                c.put(bU1 - 1, 1, 2, BlockId.TOOL_BIN)
                // Cylindrical-ish cinder silo beside barn
                val sU = (bU1 + 2).coerceAtMost(w - 4)
                c.room(sU, sU + 2, 1, 4, height = 8, outerWall = BlockId.CINDER_BLOCK, innerWall = BlockId.CORRUGATED_STEEL,
                    floor = BlockId.CINDER_BLOCK, window = BlockId.AIR, roof = BlockId.CORRUGATED_STEEL, doorOnSouth = false, skylight = false)
                // Plowed crop rows beside/behind
                for (u in (bU1 + 1)..(w - 2) step 2) {
                    for (v in 6..(d - 2)) {
                        c.put(u, 0, v, BlockId.FARM_LOAM)
                        c.put(u, 1, v, BlockId.CROP_ROW)
                    }
                }
                c.put(1, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(3, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
            }
            1 -> {
                // Weathered farmhouse & fenced garden plot
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.PASTURE_TURF)
                val fDoorU = (w / 2) - 1
                c.room(1, w - 3, 1, 7, height = 4, outerWall = BlockId.OAK_PLANKS, innerWall = BlockId.DRYWALL,
                    floor = BlockId.OAK_PLANKS, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = fDoorU, doorWidth = 2, skylight = false)
                c.gabledRoof(1, w - 3, 1, 7, baseY = 5, roofMat = BlockId.BARN_PLANK, gableMat = BlockId.OAK_PLANKS)
                // Exterior front doors & curtains on farmhouse windows
                c.placeDoorInOpening(fDoorU, 1, 7, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 7100, isExterior = true)
                c.placeDoorInOpening(fDoorU + 1, 1, 7, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 7101, isExterior = true)
                for (u in listOf(4, 7, 10)) {
                    c.putCurtainOrGlass(u, 2, 1, BlockOrientation.FACING_SOUTH, salt = 7102 + u, curtainChance = 55)
                }
                for (u in listOf(4, 10)) {
                    c.putCurtainOrGlass(u, 2, 7, BlockOrientation.FACING_NORTH, salt = 7112 + u, curtainChance = 50)
                }
                c.putCurtainOrGlass(1, 2, 4, BlockOrientation.FACING_EAST, salt = 7118, curtainChance = 55)
                c.putCurtainOrGlass(w - 3, 2, 4, BlockOrientation.FACING_WEST, salt = 7119, curtainChance = 55)
                // Interior room partitions: West Bedroom | Center Kitchen/Living | East Bathroom
                c.partitionWallU(5, 2, 6, 1, 4, BlockId.DRYWALL, doorVs = listOf(4), saltBase = 7120)
                c.partitionWallU(10, 2, 6, 1, 4, BlockId.DRYWALL, doorVs = listOf(4), saltBase = 7140)
                // West Bedroom (2x2 double bed)
                c.putBed(2, 1, 2, BlockOrientation.FACING_SOUTH, isDouble = true)
                c.putOriented(2, 1, 5, BlockId.DRESSER_CABINET, BlockOrientation.FACING_EAST)
                c.put(3, 4, 4, BlockId.CEILING_LAMP)
                // Center Kitchen / Living
                c.putOriented(6, 1, 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.putOriented(7, 1, 2, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.putOriented(8, 1, 2, BlockId.KITCHEN_COUNTER, BlockOrientation.FACING_SOUTH)
                c.put(9, 1, 2, BlockId.STORE_SHELF)
                c.putOriented(6, 1, 5, BlockId.SOFA_COUCH, BlockOrientation.FACING_EAST)
                c.put(8, 1, 5, BlockId.WOODEN_TABLE)
                c.putOriented(9, 1, 5, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_WEST)
                c.put(8, 4, 4, BlockId.CEILING_LAMP)
                // East Bathroom
                c.putOriented(w - 4, 1, 2, BlockId.BATHTUB, BlockOrientation.FACING_WEST)
                c.putOriented(w - 4, 1, 6, BlockId.TOILET, BlockOrientation.FACING_WEST)
                c.putOriented(w - 5, 1, 6, BlockId.SINK, BlockOrientation.FACING_NORTH)
                c.put(w - 4, 1, 4, BlockId.SUPPLY_CRATE)
                c.put(w - 5, 4, 3, BlockId.CEILING_LAMP)
                // Fenced crop garden
                for (v in 9..(d - 2)) {
                    for (u in 2..(w - 3)) {
                        c.put(u, 0, v, if (u % 2 == 0) BlockId.FARM_LOAM else BlockId.PASTURE_TURF)
                        if (u % 2 == 0 && (u + v + rDet) % 3 != 0) c.put(u, 1, v, BlockId.CROP_ROW)
                    }
                    c.put(1, 1, v, BlockId.FENCE)
                    c.put(w - 2, 1, v, BlockId.FENCE)
                }
                c.put(w - 2, 1, 3, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 2, 1, 5, BlockId.FORAGE_BUSH_FULL)
            }
            else -> {
                // Open crop field with tool shed and irrigation ditch
                c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.FARM_LOAM)
                val ditchV = d / 2
                for (u in 1..(w - 2)) {
                    c.put(u, -1, ditchV, BlockId.SWAMP_MUD)
                    c.put(u, 0, ditchV, BlockId.WATER)
                    if (u == w / 2 || u == w / 2 - 1) {
                        c.put(u, 0, ditchV, BlockId.BRIDGE_DECK)
                    }
                }
                for (v in 1..(d - 2)) {
                    if (v == ditchV) continue
                    for (u in 1..(w - 2)) {
                        if (u % 2 == 0 && !(u in 1..5 && v in 1..5)) {
                            c.put(u, 1, v, BlockId.CROP_ROW)
                        }
                    }
                }
                c.room(1, 5, 1, 5, height = 3, outerWall = BlockId.BARN_PLANK, innerWall = BlockId.PLYWOOD_BARRICADE,
                    floor = BlockId.OAK_PLANKS, window = BlockId.AIR, roof = BlockId.CORRUGATED_STEEL, doorU = 3, doorWidth = 1, skylight = false)
                c.put(2, 1, 2, BlockId.TOOL_BIN)
                c.put(w - 2, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(1, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
            }
        }
    }

    private fun stampField(c: CddaBuildingVariants.LotCanvas, variant: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.PASTURE_TURF)
        when (variant) {
            0 -> {
                // Hay bale stacks (simulated with warm plank cubes) & perimeter grass/bushes
                val stacks = listOf(3 to 4, w - 5 to 5, w / 2 to d - 5)
                for ((su, sv) in stacks) {
                    c.fillRect(su, su + 1, 1, sv, sv + 1, BlockId.PLYWOOD_BARRICADE)
                    if ((su + rDet) % 2 == 0) c.put(su, 2, sv, BlockId.PLYWOOD_BARRICADE)
                }
                c.put(1, 1, 1, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 2, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(2, 1, d - 3, BlockId.WILD_GRASS_TUFT)
                c.put(w - 3, 1, 2, BlockId.WILD_GRASS_TUFT)
            }
            1 -> {
                // Weathered boulder outcrop & hedgerow fence
                val cu = w / 2
                val cv = d / 2
                for (du in -2..2) for (dv in -1..1) {
                    if (abs(du) + abs(dv) <= 2) {
                        c.put(cu + du, 1, cv + dv, if ((du + dv) % 2 == 0) BlockId.COBBLESTONE else BlockId.RUBBLE)
                        if (abs(du) <= 1 && dv == 0) c.put(cu + du, 2, cv + dv, BlockId.STONE)
                    }
                }
                for (u in 1..(w - 2)) if (u % 3 != 0) c.put(u, 1, 0, BlockId.FENCE)
                c.put(cu - 3, 1, cv + 2, BlockId.FORAGE_BUSH_FULL)
                c.put(cu + 3, 1, cv - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(cu + 1, 1, cv + 2, BlockId.SUPPLY_CRATE)
            }
            else -> {
                // Abandoned field shed & wildflower/berry meadow
                c.room(2, 7, 2, 6, height = 3, outerWall = BlockId.PLYWOOD_BARRICADE, innerWall = BlockId.OAK_PLANKS,
                    floor = BlockId.COARSE_DIRT, window = BlockId.CRACKED_GLASS, roof = BlockId.CORRUGATED_STEEL,
                    doorU = 4, doorWidth = 1, skylight = false)
                c.put(3, 1, 3, BlockId.TOOL_BIN)
                for (v in 8..(d - 2) step 2) {
                    for (u in 2..(w - 2) step 3) {
                        c.put(u, 1, v, if ((u + v + rDet) % 4 == 0) BlockId.FORAGE_BUSH_FULL else BlockId.WILD_GRASS_TUFT)
                    }
                }
            }
        }
    }

    private fun stampRanch(c: CddaBuildingVariants.LotCanvas, variant: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        c.fillRect(0, w - 1, 0, 0, d - 1, BlockId.PASTURE_TURF)
        when (variant) {
            0 -> {
                // Fenced dirt corral with wooden gate gap & water trough
                c.fillRect(2, w - 3, 0, 2, d - 3, BlockId.COARSE_DIRT)
                for (u in 1..(w - 2)) {
                    c.put(u, 1, 1, BlockId.FENCE)
                    if (u != w / 2 && u != w / 2 - 1) c.put(u, 1, d - 2, BlockId.FENCE)
                }
                for (v in 1..(d - 2)) {
                    c.put(1, 1, v, BlockId.FENCE)
                    c.put(w - 2, 1, v, BlockId.FENCE)
                }
                // Water trough
                for (u in 3..5) {
                    c.put(u, -1, 3, BlockId.OAK_PLANKS)
                    c.put(u, 0, 3, BlockId.WATER)
                }
                c.put(w - 4, 1, 3, BlockId.PLYWOOD_BARRICADE)
                c.put(w - 3, 1, 3, BlockId.SUPPLY_CRATE)
                c.put(0, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 1, 1, 2, BlockId.FORAGE_BUSH_FULL)
            }
            1 -> {
                // Timber ranch bunkhouse & covered front porch
                val bDoorU = w / 2
                val bV1 = d - 6
                c.room(2, w - 3, 2, bV1, height = 4, outerWall = BlockId.OAK_PLANKS, innerWall = BlockId.DRYWALL,
                    floor = BlockId.OAK_PLANKS, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = bDoorU, doorWidth = 2, skylight = false)
                c.gabledRoof(2, w - 3, 2, bV1, baseY = 5, roofMat = BlockId.CINDER_BLOCK, gableMat = BlockId.OAK_PLANKS)
                // Exterior front doors & curtains on bunkhouse windows
                c.placeDoorInOpening(bDoorU, 1, bV1, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 7200, isExterior = true)
                c.placeDoorInOpening(bDoorU + 1, 1, bV1, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 7201, isExterior = true)
                for (u in listOf(4, 7, 10)) {
                    c.putCurtainOrGlass(u, 2, 2, BlockOrientation.FACING_SOUTH, salt = 7202 + u, curtainChance = 50)
                }
                for (u in listOf(4, 10)) {
                    c.putCurtainOrGlass(u, 2, bV1, BlockOrientation.FACING_NORTH, salt = 7210 + u, curtainChance = 45)
                }
                c.putCurtainOrGlass(2, 2, 6, BlockOrientation.FACING_EAST, salt = 7216, curtainChance = 50)
                c.putCurtainOrGlass(w - 3, 2, 6, BlockOrientation.FACING_WEST, salt = 7217, curtainChance = 50)
                // Interior partitions: West Bunk Room | NE Locked Safe Closet | SE Common Room
                c.partitionWallU(7, 3, bV1 - 1, 1, 4, BlockId.DRYWALL, doorVs = listOf(6), saltBase = 7220)
                c.partitionWallU(9, 3, 5, 1, 4, BlockId.DRYWALL, doorVs = emptyList(), saltBase = 7240)
                c.partitionWallV(6, 10, w - 4, 1, 4, BlockId.DRYWALL, doorUs = listOf(11), doorBlock = BlockId.REINFORCED_DOOR, saltBase = 7260, isSecurity = true)
                // West Bunk Room (two full 1x2 single beds)
                c.putBed(3, 1, 3, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putBed(5, 1, 3, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putOriented(3, 1, bV1 - 1, BlockId.METAL_LOCKER, BlockOrientation.FACING_NORTH)
                c.putOriented(4, 1, bV1 - 1, BlockId.DRESSER_CABINET, BlockOrientation.FACING_NORTH)
                c.put(5, 4, 6, BlockId.CEILING_LAMP)
                // NE Locked Safe Closet
                c.put(w - 4, 1, 3, BlockId.SECURITY_SAFE)
                c.put(10, 1, 3, BlockId.STORE_SHELF)
                c.put(11, 4, 4, BlockId.LAB_FLUORESCENT)
                // Common Room
                c.putOriented(11, 1, bV1 - 1, BlockId.SOFA_COUCH, BlockOrientation.FACING_NORTH)
                c.put(10, 1, bV1 - 2, BlockId.WOODEN_TABLE)
                c.putOriented(11, 1, bV1 - 2, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_WEST)
                c.put(9, 4, bV1 - 2, BlockId.CEILING_LAMP)
                // Covered front porch
                c.fillRect(2, w - 3, 0, d - 5, d - 3, BlockId.OAK_PLANKS)
                c.fillRect(2, w - 3, 3, d - 5, d - 4, BlockId.PLYWOOD_BARRICADE)
                c.put(2, 1, d - 3, BlockId.FENCE)
                c.put(2, 2, d - 3, BlockId.FENCE)
                c.put(w - 3, 1, d - 3, BlockId.FENCE)
                c.put(w - 3, 2, d - 3, BlockId.FENCE)
                c.put(1, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 2, 1, d - 2, BlockId.SNARE_TRAP)
            }
            else -> {
                // Hay barn & small paddock
                c.room(1, w / 2, 1, d - 3, height = 5, outerWall = BlockId.BARN_PLANK, innerWall = BlockId.OAK_PLANKS,
                    floor = BlockId.COARSE_DIRT, window = BlockId.AIR, roof = BlockId.AIR,
                    doorU = 3, doorWidth = 2, openFront = true, skylight = false)
                c.gabledRoof(1, w / 2, 1, d - 3, baseY = 6, roofMat = BlockId.CORRUGATED_STEEL, gableMat = BlockId.BARN_PLANK, ceilingMat = BlockId.AIR)
                c.put(2, 1, 2, BlockId.TOOL_BIN)
                c.put(3, 1, 2, BlockId.PLYWOOD_BARRICADE)
                val pU0 = (w / 2) + 1
                for (v in 2..(d - 3)) {
                    c.put(w - 2, 1, v, BlockId.FENCE)
                }
                for (u in pU0..(w - 2)) {
                    c.put(u, 1, 2, BlockId.FENCE)
                    if ((u + rDet) % 4 != 0) c.put(u, 1, d - 3, BlockId.FENCE)
                }
                c.put(w - 3, 1, d - 5, BlockId.FORAGE_BUSH_FULL)
            }
        }
    }

    private fun stampWoods(c: CddaBuildingVariants.LotCanvas, variant: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        when (variant) {
            0 -> {
                // Hunter lean-to camp with crate and berry bushes
                c.fillRect(3, 8, 0, 3, 7, BlockId.COARSE_DIRT)
                for (u in 3..8) {
                    c.put(u, 1, 3, BlockId.OAK_LOG)
                    c.put(u, 2, 3, BlockId.OAK_LOG)
                    c.put(u, 3, 4, BlockId.PLYWOOD_BARRICADE)
                    c.put(u, 2, 5, BlockId.PLYWOOD_BARRICADE)
                }
                c.put(5, 1, 5, BlockId.SUPPLY_CRATE)
                c.put(7, 1, 6, BlockId.PARK_BENCH)
                c.put(2, 1, 8, BlockId.FORAGE_BUSH_FULL)
                c.put(9, 1, 4, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 3, 1, d - 3, BlockId.FORAGE_BUSH_FULL)
            }
            1 -> {
                // Fallen log clearing & berry patch
                for (u in 2..(w - 4)) {
                    c.put(u, 1, d / 2, BlockId.OAK_LOG)
                }
                c.put(3, 1, d / 2 - 2, BlockId.FORAGE_BUSH_FULL)
                c.put(5, 1, d / 2 - 3, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 4, 1, d / 2 + 2, BlockId.FORAGE_BUSH_FULL)
                c.put(w / 2, 1, d / 2 + 1, BlockId.SUPPLY_CRATE)
                if (rDet % 2 == 0) c.put(w / 2 + 1, 1, d / 2 - 2, BlockId.WILD_GRASS_TUFT)
            }
            else -> {
                // Trailhead post & boulder ring
                c.put(w / 2, 1, d / 2, BlockId.FENCE)
                c.put(w / 2, 2, d / 2, BlockId.FENCE)
                c.put(w / 2 + 1, 1, d / 2, BlockId.PARK_BENCH)
                c.put(w / 2 - 2, 1, d / 2 - 1, BlockId.COBBLESTONE)
                c.put(w / 2 + 2, 1, d / 2 + 2, BlockId.FORAGE_BUSH_FULL)
                c.put(w / 2 - 3, 1, d / 2 + 2, BlockId.FORAGE_BUSH_FULL)
            }
        }
    }

    private fun stampForest(c: CddaBuildingVariants.LotCanvas, variant: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        when (variant) {
            0 -> {
                // Deep timber cabin with supply crate & locker
                c.room(3, 9, 3, 8, height = 4, outerWall = BlockId.SPRUCE_LOG, innerWall = BlockId.OAK_PLANKS,
                    floor = BlockId.OAK_PLANKS, window = BlockId.CRACKED_GLASS, roof = BlockId.AIR,
                    doorU = 6, doorWidth = 1, skylight = false)
                c.gabledRoof(3, 9, 3, 8, baseY = 5, roofMat = BlockId.SPRUCE_PLANKS, gableMat = BlockId.SPRUCE_LOG, ceilingMat = BlockId.OAK_PLANKS)
                c.placeDoorInOpening(6, 1, 8, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 7300, isExterior = true)
                c.putCurtainOrGlass(6, 2, 3, BlockOrientation.FACING_SOUTH, salt = 7302, curtainChance = 55)
                c.putCurtainOrGlass(3, 2, 5, BlockOrientation.FACING_EAST, salt = 7303, curtainChance = 55)
                c.putCurtainOrGlass(9, 2, 5, BlockOrientation.FACING_WEST, salt = 7304, curtainChance = 55)
                // Partition: West sleeping nook | East stove & dining room
                c.partitionWallU(5, 4, 7, 1, 4, BlockId.OAK_PLANKS, doorVs = listOf(6), saltBase = 7310)
                c.putBed(4, 1, 4, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.putOriented(4, 1, 7, BlockId.DRESSER_CABINET, BlockOrientation.FACING_NORTH)
                c.put(4, 4, 5, BlockId.CEILING_LAMP)
                c.putOriented(8, 1, 4, BlockId.WOOD_STOVE, BlockOrientation.FACING_SOUTH)
                c.put(7, 1, 4, BlockId.SUPPLY_CRATE)
                c.putOriented(8, 1, 5, BlockId.METAL_LOCKER, BlockOrientation.FACING_WEST)
                c.put(8, 1, 7, BlockId.WOODEN_TABLE)
                c.putOriented(7, 1, 7, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_EAST)
                c.put(7, 4, 6, BlockId.CEILING_LAMP)
                c.put(2, 1, 9, BlockId.FORAGE_BUSH_FULL)
                c.put(10, 1, 5, BlockId.FORAGE_BUSH_FULL)
            }
            1 -> {
                // Mossy stone ruin ring & berry grove
                val cu = w / 2
                val cv = d / 2
                for (u in (cu - 3)..(cu + 3)) {
                    if (u != cu) c.put(u, 1, cv - 3, BlockId.COBBLESTONE)
                    if (abs(u - cu) == 3) c.put(u, 2, cv - 3, BlockId.CINDER_BLOCK)
                }
                c.put(cu, 1, cv, BlockId.SUPPLY_CRATE)
                c.put(cu - 2, 1, cv + 2, BlockId.FORAGE_BUSH_FULL)
                c.put(cu + 2, 1, cv + 2, BlockId.FORAGE_BUSH_FULL)
                c.put(cu + 3, 1, cv, BlockId.FORAGE_BUSH_FULL)
            }
            else -> {
                // Ranger watch shack
                c.room(4, 8, 4, 8, height = 6, outerWall = BlockId.DARK_OAK_LOG, innerWall = BlockId.PLYWOOD_BARRICADE,
                    floor = BlockId.OAK_PLANKS, window = BlockId.CRACKED_GLASS, roof = BlockId.CORRUGATED_STEEL,
                    doorU = 6, doorWidth = 1, skylight = false)
                c.placeDoorInOpening(6, 1, 8, BlockId.REINFORCED_DOOR, BlockOrientation.FACING_SOUTH, salt = 7350, isExterior = true, isSecurity = true)
                c.putCurtainOrGlass(6, 2, 4, BlockOrientation.FACING_SOUTH, salt = 7352, curtainChance = 40)
                c.putCurtainOrGlass(4, 2, 6, BlockOrientation.FACING_EAST, salt = 7353, curtainChance = 40)
                c.putCurtainOrGlass(8, 2, 6, BlockOrientation.FACING_WEST, salt = 7354, curtainChance = 40)
                c.putOriented(5, 1, 5, BlockId.OFFICE_DESK, BlockOrientation.FACING_SOUTH)
                c.putOriented(5, 1, 6, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(7, 1, 5, BlockId.TOOL_BIN)
                c.put(7, 1, 6, BlockId.STORE_SHELF)
                c.put(6, 5, 6, BlockId.LAB_FLUORESCENT)
                if (rDet % 2 == 0) c.put(3, 1, 6, BlockId.FORAGE_BUSH_FULL)
                c.put(w - 3, 1, d - 3, BlockId.FORAGE_BUSH_FULL)
            }
        }
    }

    private fun stampSwamp(c: CddaBuildingVariants.LotCanvas, variant: Int, rDet: Int) {
        val w = c.sizeU
        val d = c.sizeV
        when (variant) {
            0 -> {
                // Stilt fishing shack & timber boardwalk over muddy bog
                c.fillRect(2, w - 3, -1, 2, d - 3, BlockId.SWAMP_MUD)
                c.fillRect(2, w - 3, 0, 2, d - 3, BlockId.WATER)
                for (u in 2..9) c.put(u, 0, d - 4, BlockId.BRIDGE_DECK)
                c.room(3, 8, 3, 7, height = 4, outerWall = BlockId.MANGROVE_PLANKS, innerWall = BlockId.PLYWOOD_BARRICADE,
                    floor = BlockId.BRIDGE_DECK, window = BlockId.CRACKED_GLASS, roof = BlockId.CORRUGATED_STEEL,
                    doorU = 5, doorWidth = 1, skylight = false)
                c.placeDoorInOpening(5, 1, 7, BlockId.WOOD_DOOR, BlockOrientation.FACING_SOUTH, salt = 7400, isExterior = true)
                c.putCurtainOrGlass(5, 2, 3, BlockOrientation.FACING_SOUTH, salt = 7402, curtainChance = 45)
                c.putCurtainOrGlass(3, 2, 5, BlockOrientation.FACING_EAST, salt = 7403, curtainChance = 45)
                c.putCurtainOrGlass(8, 2, 5, BlockOrientation.FACING_WEST, salt = 7404, curtainChance = 45)
                // Partition: West gear & table entry | East bunk nook
                c.partitionWallU(6, 4, 6, 1, 4, BlockId.PLYWOOD_BARRICADE, doorVs = listOf(5), saltBase = 7410)
                c.put(4, 1, 4, BlockId.WOODEN_TABLE)
                c.putOriented(4, 1, 5, BlockId.WOODEN_CHAIR, BlockOrientation.FACING_NORTH)
                c.put(4, 1, 6, BlockId.SUPPLY_CRATE)
                c.put(5, 4, 5, BlockId.CEILING_LAMP)
                c.putBed(7, 1, 4, BlockOrientation.FACING_SOUTH, isDouble = false)
                c.put(7, 1, 6, BlockId.TOOL_BIN)
                c.put(7, 4, 5, BlockId.CEILING_LAMP)
                c.put(2, 1, 2, BlockId.SWAMP_REEDS)
                c.put(w - 3, 1, 3, BlockId.SWAMP_REEDS)
                c.put(1, 1, d - 2, BlockId.FORAGE_BUSH_FULL)
            }
            1 -> {
                // Sunken boardwalk pier & reed pool
                c.fillRect(3, w - 4, -1, 3, d - 4, BlockId.SWAMP_MUD)
                c.fillRect(3, w - 4, 0, 3, d - 4, BlockId.WATER)
                for (v in 1..(d - 3)) {
                    c.put(w / 2, 0, v, BlockId.BRIDGE_DECK)
                    c.put(w / 2 + 1, 0, v, BlockId.BRIDGE_DECK)
                }
                c.put(w / 2 - 2, 1, 3, BlockId.SWAMP_REEDS)
                c.put(w / 2 + 3, 1, 4, BlockId.SWAMP_REEDS)
                c.put(w / 2, 1, d / 2, BlockId.SUPPLY_CRATE)
                c.put(1, 1, d / 2, BlockId.FORAGE_BUSH_FULL)
            }
            else -> {
                // Muddy hummock with twisted log & wild herb/berry bushes
                c.fillRect(2, w - 3, 0, 2, d - 3, BlockId.SWAMP_MUD)
                c.put(w / 2, 1, d / 2, BlockId.MANGROVE_LOG)
                c.put(w / 2, 2, d / 2, BlockId.MANGROVE_LOG)
                c.put(w / 2 + 1, 1, d / 2, BlockId.FORAGE_BUSH_FULL)
                c.put(w / 2 - 2, 1, d / 2 - 1, BlockId.FORAGE_BUSH_FULL)
                c.put(3, 1, 3, BlockId.SWAMP_REEDS)
                c.put(w - 4, 1, d - 4, BlockId.SWAMP_REEDS)
                if (rDet % 2 == 0) c.put(w / 2 - 1, 1, d / 2 + 2, BlockId.FORAGE_BUSH_FULL)
            }
        }
    }

    /**
     * Order-independent tree, reed, grass tuft, and foraging bush placement across a chunk column.
     * Trees anchor on a coarse 6-block grid and stamp only voxels inside [ox..xEnd, oz..zEnd] so
     * canopies never clip across chunk boundaries.
     */
    fun populateNaturalFlora(
        ox: Int,
        oz: Int,
        xEnd: Int,
        zEnd: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
        districtAt: (Int, Int) -> UrbanDistrict,
        isRoadOrSidewalk: (Int, Int) -> Boolean,
        isWaterAt: (Int, Int) -> Boolean,
        surfaceYAt: (Int, Int) -> Int,
        getBlock: (Int, Int, Int) -> Byte,
        put: (Int, Int, Int, Byte) -> Unit,
    ) {
        // 1. Per-cell reeds, wild grass tufts, and foraging bushes
        for (wz in oz..zEnd) {
            for (wx in ox..xEnd) {
                if (isRoadOrSidewalk(wx, wz)) continue
                val district = districtAt(wx, wz)
                val surfY = surfaceYAt(wx, wz)
                val waterHere = isWaterAt(wx, wz)
                val h = hash01(worldSeed, wx, wz, 811)

                if (waterHere) {
                    // Shallow reeds near bank edges in swamp, wild, or rural water bodies
                    val nearDry = !isWaterAt(wx + 1, wz) || !isWaterAt(wx - 1, wz) ||
                        !isWaterAt(wx, wz + 1) || !isWaterAt(wx, wz - 1)
                    if (nearDry && (district == UrbanDistrict.SWAMP || !district.isUrban)) {
                        val reedChance = if (district == UrbanDistrict.SWAMP) 0.42f else 0.18f
                        if (h < reedChance && 1 in minY..maxY && getBlock(wx, 1, wz) == BlockId.AIR) {
                            put(wx, 1, wz, BlockId.SWAMP_REEDS)
                        }
                    }
                    continue
                }

                val plantY = surfY + 1
                if (plantY !in minY..maxY) continue
                if (getBlock(wx, plantY, wz) != BlockId.AIR) continue
                val ground = getBlock(wx, surfY, wz)
                val isNaturalGround = ground == BlockId.GRASS || ground == BlockId.MOSS ||
                    ground == BlockId.PODZOL || ground == BlockId.DEAD_TURF ||
                    ground == BlockId.PASTURE_TURF || ground == BlockId.SWAMP_MUD ||
                    ground == BlockId.DIRT || ground == BlockId.SAND ||
                    ground == BlockId.COARSE_DIRT
                if (!isNaturalGround) continue

                val bushChance = when (district) {
                    UrbanDistrict.WOODS -> 0.055f
                    UrbanDistrict.FOREST -> 0.048f
                    UrbanDistrict.SWAMP -> 0.042f
                    UrbanDistrict.FIELD -> 0.028f
                    UrbanDistrict.FARM -> 0.018f
                    UrbanDistrict.RANCH -> 0.020f
                    UrbanDistrict.SOCIAL -> 0.010f
                    UrbanDistrict.DERELICT -> 0.009f
                    else -> 0.0f
                }
                if (h < bushChance) {
                    put(wx, plantY, wz, BlockId.FORAGE_BUSH_FULL)
                } else if (!district.isUrban && h < bushChance + when (district) {
                        UrbanDistrict.FIELD -> 0.14f
                        UrbanDistrict.RANCH -> 0.08f
                        UrbanDistrict.WOODS -> 0.07f
                        UrbanDistrict.SWAMP -> 0.10f
                        else -> 0.04f
                    }
                ) {
                    put(wx, plantY, wz, if (district == UrbanDistrict.SWAMP) BlockId.SWAMP_REEDS else BlockId.WILD_GRASS_TUFT)
                }
            }
        }

        // 2. Order-independent compact trees anchored on a 5x5 jittered grid
        val cellSize = 5
        val minTx = floor((ox - 3).toDouble() / cellSize).toInt()
        val maxTx = floor((xEnd + 3).toDouble() / cellSize).toInt()
        val minTz = floor((oz - 3).toDouble() / cellSize).toInt()
        val maxTz = floor((zEnd + 3).toDouble() / cellSize).toInt()

        for (tz in minTz..maxTz) {
            for (tx in minTx..maxTx) {
                val jx = (hash01(worldSeed, tx, tz, 901) * 3f).toInt().coerceIn(0, 2)
                val jz = (hash01(worldSeed, tx, tz, 902) * 3f).toInt().coerceIn(0, 2)
                val ax = tx * cellSize + 1 + jx
                val az = tz * cellSize + 1 + jz
                if (isRoadOrSidewalk(ax, az) || isWaterAt(ax, az)) continue

                val district = districtAt(ax, az)
                val spawnRoll = hash01(worldSeed, tx, tz, 903)
                val treeChance = when (district) {
                    UrbanDistrict.FOREST -> 0.72f
                    UrbanDistrict.WOODS -> 0.46f
                    UrbanDistrict.SWAMP -> 0.34f
                    UrbanDistrict.FIELD -> 0.06f
                    UrbanDistrict.RANCH -> 0.06f
                    UrbanDistrict.FARM -> 0.05f
                    else -> 0f
                }
                if (spawnRoll > treeChance) continue

                val baseY = surfaceYAt(ax, az) + 1
                if (ax in ox..xEnd && az in oz..zEnd && baseY in minY..maxY) {
                    if (getBlock(ax, baseY, az) != BlockId.AIR) continue
                    val anchorGround = getBlock(ax, baseY - 1, az)
                    if (anchorGround == BlockId.OAK_PLANKS || anchorGround == BlockId.INDUSTRIAL_FLOOR ||
                        anchorGround == BlockId.SIDEWALK || anchorGround == BlockId.BRIDGE_DECK ||
                        anchorGround == BlockId.FARM_LOAM
                    ) continue
                }
                val logId: Byte
                val leafId: Byte
                val trunkH: Int
                when (district) {
                    UrbanDistrict.FOREST -> {
                        if (hash01(worldSeed, tx, tz, 904) < 0.55f) {
                            logId = BlockId.SPRUCE_LOG; leafId = BlockId.SPRUCE_LEAVES; trunkH = 5
                        } else {
                            logId = BlockId.DARK_OAK_LOG; leafId = BlockId.DARK_OAK_LEAVES; trunkH = 4
                        }
                    }
                    UrbanDistrict.SWAMP -> {
                        logId = BlockId.MANGROVE_LOG; leafId = BlockId.MANGROVE_LEAVES; trunkH = 4
                    }
                    else -> {
                        if (hash01(worldSeed, tx, tz, 904) < 0.35f) {
                            logId = BlockId.BIRCH_LOG; leafId = BlockId.BIRCH_LEAVES; trunkH = 4
                        } else {
                            logId = BlockId.OAK_LOG; leafId = BlockId.OAK_LEAVES; trunkH = 4
                        }
                    }
                }

                // Stamp trunk (clipped to column bounds, only into AIR)
                for (dy in 0 until trunkH) {
                    val wy = baseY + dy
                    if (ax in ox..xEnd && az in oz..zEnd && wy in minY..maxY && getBlock(ax, wy, az) == BlockId.AIR) {
                        put(ax, wy, az, logId)
                    }
                }
                // Compact cross-border-safe canopy (radius <= 2, only into AIR)
                for (dy in (trunkH - 2)..(trunkH + 1)) {
                    val wy = baseY + dy
                    if (wy !in minY..maxY) continue
                    val rad = if (dy == trunkH + 1) 1 else if (dy == trunkH) 1 else 2
                    for (dz in -rad..rad) {
                        for (dx in -rad..rad) {
                            if (abs(dx) == rad && abs(dz) == rad && rad >= 2) continue
                            val wx = ax + dx
                            val wz = az + dz
                            if (wx in ox..xEnd && wz in oz..zEnd && !(dx == 0 && dz == 0 && dy < trunkH) &&
                                getBlock(wx, wy, wz) == BlockId.AIR
                            ) {
                                put(wx, wy, wz, leafId)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun hash01(seed: Long, x: Int, z: Int, salt: Int): Float {
        var h = seed xor (x.toLong() * 374761393L) xor (z.toLong() * 668265263L) xor (salt.toLong() * 2147483647L)
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return ((h and 0xFFFFL).toFloat() / 65535f)
    }
}
