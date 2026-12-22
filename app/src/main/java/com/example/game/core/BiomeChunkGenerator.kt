package com.example.game.core

import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

data class BiomeGenerationReport(
    val kind: BiomeKind,
    val placedCount: Int,
    val waterSourceCoords: List<Triple<Int, Int, Int>>,
    val growthCoords: List<Pair<Triple<Int, Int, Int>, Byte>>,
    val animalSpawns: List<Pair<AnimalKind, Triple<Float, Float, Float>>>,
    val subTheme: BiomeSubTheme = BiomeSubTheme.forKind(kind).first(),
    val footprint: BiomeFootprint = BiomeBlueprintRoller.defaultFootprintFor(kind),
    val chestSpawns: List<BiomeChestSpawn> = emptyList(),
)

/**
 * Procedural Overworld biome island generator.
 *
 * Combines rolled variable [BiomeFootprint] dimensions, 18 curated [BiomeSubTheme] variants
 * (3 per [BiomeKind]), 2D noise-sculpted silhouettes/elevation/keels, shuffled organic feature
 * layouts, rare biome landmarks with optional loot chests, and strict safety passes (material
 * purity, gravity support, water containment, and non-air immutability).
 */
object BiomeChunkGenerator {

    fun generate(
        roll: PendingBiomeRoll,
        world: WorldGrid,
        edgeX: Int,
        edgeY: Int,
        edgeZ: Int,
        facingDx: Int,
        facingDz: Int,
    ): BiomeGenerationReport {
        val kind = roll.kind
        val rng = Random(roll.seed xor 0x6A09E667F3BCC909L)
        val allowed = BiomeRegistry.allowedBlocksFor(kind)
        val canvas = BiomeLocalCanvas(
            kind = kind,
            footprint = roll.footprint,
            allowed = allowed,
            edgeX = edgeX,
            edgeY = edgeY,
            edgeZ = edgeZ,
            facingDx = facingDx,
            facingDz = facingDz,
        )
        val flatDeck = kind == BiomeKind.OCEAN_REEF
        val shape = BiomeIslandTerrain.buildShape(
            footprint = roll.footprint,
            subTheme = roll.subTheme,
            seed = roll.seed,
            rng = rng,
            flatDeck = flatDeck,
        )
        val animals = mutableListOf<Pair<AnimalKind, Triple<Float, Float, Float>>>()
        val chests = mutableListOf<BiomeChestSpawn>()

        when (kind) {
            BiomeKind.PLAINS_MEADOW -> buildPlainsMeadow(canvas, shape, roll, rng, animals, chests)
            BiomeKind.DESERT_OASIS -> buildDesertOasis(canvas, shape, roll, rng, chests)
            BiomeKind.SNOWY_TAIGA -> buildSnowyTaiga(canvas, shape, roll, rng, animals, chests)
            BiomeKind.SWAMP_BOG -> buildSwampBog(canvas, shape, roll, rng, animals, chests)
            BiomeKind.JUNGLE_CANOPY -> buildJungleCanopy(canvas, shape, roll, rng, animals, chests)
            BiomeKind.OCEAN_REEF -> buildOceanReef(canvas, shape, roll, rng, animals, chests)
        }

        val commit = canvas.commitToWorld(world)
        // Filter chests to those whose cell was actually committed as CHEST in the world
        val committedChests = chests.filter { world.getBlock(it.x, it.y, it.z) == BlockId.CHEST }

        return BiomeGenerationReport(
            kind = kind,
            placedCount = commit.placedCount,
            waterSourceCoords = commit.waterSources,
            growthCoords = commit.growthCoords,
            animalSpawns = animals,
            subTheme = roll.subTheme,
            footprint = roll.footprint,
            chestSpawns = committedChests,
        )
    }

    /**
     * Backwards-compatible entry point anchored off a bridge block `(bridgeX, bridgeY, bridgeZ)`
     * using [BiomeBlueprintRoller.defaultFootprintFor] so callers expecting default preview bounds
     * stay strictly inside those bounds.
     */
    fun generate(
        kind: BiomeKind,
        world: WorldGrid,
        bridgeX: Int,
        bridgeY: Int,
        bridgeZ: Int,
        facingDx: Int,
        facingDz: Int,
        rng: Random = Random.Default,
    ): BiomeGenerationReport {
        val roll = BiomeBlueprintRoller.fromSeed(
            kind = kind,
            seed = rng.nextLong(),
            footprintOverride = BiomeBlueprintRoller.defaultFootprintFor(kind),
        )
        return generate(
            roll = roll,
            world = world,
            edgeX = bridgeX + facingDx,
            edgeY = bridgeY,
            edgeZ = bridgeZ + facingDz,
            facingDx = facingDx,
            facingDz = facingDz,
        )
    }

    // -------------------------------------------------------------------------
    // 1. Plains Meadow
    // -------------------------------------------------------------------------
    private fun buildPlainsMeadow(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        roll: PendingBiomeRoll,
        rng: Random,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
        chests: MutableList<BiomeChestSpawn>,
    ) {
        val sub = roll.subTheme
        val cols = shape.allMaskColumns()
        for ((lx, lz) in cols) {
            val top = shape.topY(lx, lz)
            val bot = shape.bottomY(lx, lz)
            for (ly in bot..top) {
                val block = when {
                    ly == top -> {
                        val rockyPatch = sub == BiomeSubTheme.PLAINS_ROCKY_KNOLL &&
                            top >= 1 && rng.nextFloat() < 0.42f
                        when {
                            lx == 0 && lz in 0..2 -> BlockId.COARSE_DIRT
                            rockyPatch -> if (rng.nextBoolean()) BlockId.COBBLESTONE else BlockId.STONE
                            sub == BiomeSubTheme.PLAINS_BLOSSOM_GROVE && rng.nextFloat() < 0.14f -> BlockId.MOSS
                            rng.nextFloat() < 0.08f -> BlockId.COARSE_DIRT
                            else -> BlockId.GRASS
                        }
                    }
                    ly >= top - 1 -> BlockId.DIRT
                    else -> if (rng.nextFloat() < 0.30f) BlockId.COBBLESTONE else BlockId.STONE
                }
                canvas.set(lx, ly, lz, block)
            }
        }

        // Randomized Coal & Iron veins
        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.STONE, BlockId.COBBLESTONE),
            oreSpecs = listOf(
                Triple(BlockId.COAL_ORE, 1..3, 2..3),
                Triple(BlockId.IRON_ORE, 0..2, 1..3),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )

        // Optional shuffled spring + wet farmland & wheat plot
        val interiorFlat = cols.filter { (lx, lz) ->
            lz >= 2 && shape.isInterior(lx, lz) && shape.topY(lx, lz) == 0 && !(lx == 0 && lz <= 2)
        }.shuffled(rng)
        if (interiorFlat.isNotEmpty() && rng.nextFloat() < (0.72f * sub.waterBias).coerceAtMost(0.95f)) {
            val (wx, wz) = interiorFlat.first()
            canvas.set(wx, 0, wz, BlockId.WATER)
            canvas.set(wx, -1, wz, BlockId.STONE)
            // Optional 2nd water cell
            if (rng.nextFloat() < 0.4f && shape.isInterior(wx + 1, wz) && shape.topY(wx + 1, wz) == 0) {
                canvas.set(wx + 1, 0, wz, BlockId.WATER)
                canvas.set(wx + 1, -1, wz, BlockId.STONE)
            }
            val wheatStages = byteArrayOf(BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2, BlockId.WHEAT_3)
            var farmPlaced = 0
            val maxFarm = if (sub == BiomeSubTheme.PLAINS_PASTURE_HOMESTEAD) rng.nextInt(3, 6) else rng.nextInt(1, 4)
            for (dx in -2..2) {
                for (dz in -2..2) {
                    if (farmPlaced >= maxFarm) break
                    val fx = wx + dx
                    val fz = wz + dz
                    if ((dx == 0 && dz == 0) || !shape.isInterior(fx, fz) || shape.topY(fx, fz) != 0) continue
                    if (canvas.get(fx, 0, fz) != BlockId.GRASS) continue
                    if (abs(dx) <= 1 && abs(dz) <= 1 || rng.nextFloat() < 0.45f) {
                        canvas.set(fx, 0, fz, BlockId.FARMLAND_WET)
                        canvas.set(fx, 1, fz, wheatStages[rng.nextInt(wheatStages.size)])
                        farmPlaced++
                    }
                }
            }
        }

        // Rare landmark (~10%)
        if (roll.hasRareLandmark) {
            BiomeLandmarkGenerator.tryPlaceRareLandmark(canvas, shape, sub, rng)?.let { chests.add(it) }
        }

        // Randomized 1..3 trees (Oak / Birch / Cherry weighted by sub-theme)
        val treeTarget = when (sub) {
            BiomeSubTheme.PLAINS_BLOSSOM_GROVE -> rng.nextInt(2, 4)
            BiomeSubTheme.PLAINS_ROCKY_KNOLL -> rng.nextInt(0, 3)
            else -> rng.nextInt(1, 3)
        }
        val treeCandidates = cols.filter { (lx, lz) ->
            lz >= 2 && shape.isInterior(lx, lz) &&
                canvas.get(lx, shape.topY(lx, lz), lz) in setOf(BlockId.GRASS, BlockId.MOSS, BlockId.COARSE_DIRT) &&
                canvas.get(lx, shape.topY(lx, lz) + 1, lz) == BlockId.AIR
        }.shuffled(rng)
        val placedTrees = mutableListOf<Pair<Int, Int>>()
        for ((tx, tz) in treeCandidates) {
            if (placedTrees.size >= treeTarget) break
            if (placedTrees.any { abs(it.first - tx) + abs(it.second - tz) < 4 }) continue
            val (logId, leavesId) = pickPlainsTreeSpecies(sub, rng)
            if (BiomeIslandTerrain.placeBroadleafTree(canvas, tx, shape.topY(tx, tz) + 1, tz, logId, leavesId, rng)) {
                placedTrees.add(tx to tz)
            }
        }

        // Pumpkins & wildflowers
        val floraSpots = cols.filter { (lx, lz) ->
            !(lx == 0 && lz <= 1) &&
                canvas.get(lx, shape.topY(lx, lz), lz) in setOf(BlockId.GRASS, BlockId.MOSS) &&
                canvas.get(lx, shape.topY(lx, lz) + 1, lz) == BlockId.AIR
        }.shuffled(rng)
        val pumpkinCount = rng.nextInt(0, 3)
        var cursor = 0
        repeat(min(pumpkinCount, floraSpots.size)) {
            val (px, pz) = floraSpots[cursor++]
            canvas.set(px, shape.topY(px, pz) + 1, pz, BlockId.PUMPKIN)
        }
        val floraCount = (rng.nextInt(5, 13) * sub.floraDensityBias).roundToInt()
        while (cursor < floraSpots.size && cursor < pumpkinCount + floraCount) {
            val (fx, fz) = floraSpots[cursor++]
            val plant = when {
                sub == BiomeSubTheme.PLAINS_BLOSSOM_GROVE && rng.nextFloat() < 0.7f ->
                    if (rng.nextBoolean()) BlockId.POPPY else BlockId.DANDELION
                rng.nextFloat() < 0.25f -> BlockId.POPPY
                rng.nextFloat() < 0.50f -> BlockId.DANDELION
                else -> BlockId.SHORT_GRASS
            }
            canvas.set(fx, shape.topY(fx, fz) + 1, fz, plant)
        }

        BiomeIslandTerrain.sealWaterPools(canvas, BlockId.GRASS, BlockId.STONE)

        // Randomized 0..3 Plains livestock
        val animalCount = rng.nextInt(0, 4)
        val pool = BiomeKind.PLAINS_MEADOW.animalSynergies
        for (pos in BiomeIslandTerrain.pickLandAnimalSpawns(canvas, shape, animalCount, rng)) {
            animals.add(pool[rng.nextInt(pool.size)] to pos)
        }
    }

    private fun pickPlainsTreeSpecies(sub: BiomeSubTheme, rng: Random): Pair<Byte, Byte> {
        val r = rng.nextFloat()
        return when (sub) {
            BiomeSubTheme.PLAINS_BLOSSOM_GROVE -> when {
                r < 0.55f -> BlockId.CHERRY_LOG to BlockId.CHERRY_LEAVES
                r < 0.85f -> BlockId.BIRCH_LOG to BlockId.BIRCH_LEAVES
                else -> BlockId.OAK_LOG to BlockId.OAK_LEAVES
            }
            BiomeSubTheme.PLAINS_ROCKY_KNOLL -> when {
                r < 0.65f -> BlockId.OAK_LOG to BlockId.OAK_LEAVES
                else -> BlockId.BIRCH_LOG to BlockId.BIRCH_LEAVES
            }
            else -> when {
                r < 0.72f -> BlockId.OAK_LOG to BlockId.OAK_LEAVES
                r < 0.88f -> BlockId.BIRCH_LOG to BlockId.BIRCH_LEAVES
                else -> BlockId.CHERRY_LOG to BlockId.CHERRY_LEAVES
            }
        }
    }

    // -------------------------------------------------------------------------
    // 2. Desert Oasis
    // -------------------------------------------------------------------------
    private fun buildDesertOasis(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        roll: PendingBiomeRoll,
        rng: Random,
        chests: MutableList<BiomeChestSpawn>,
    ) {
        val sub = roll.subTheme
        val cols = shape.allMaskColumns()
        for ((lx, lz) in cols) {
            val top = shape.topY(lx, lz)
            val bot = min(shape.bottomY(lx, lz), -1) // Solid sandstone support beneath all surface sand
            for (ly in bot..top) {
                val block = when {
                    ly == top -> when {
                        lx == 0 && lz <= 1 -> BlockId.SANDSTONE
                        !shape.isInterior(lx, lz) && rng.nextFloat() < 0.45f -> BlockId.SANDSTONE
                        sub == BiomeSubTheme.DESERT_RED_CANYON -> {
                            val n = BiomeIslandTerrain.valueNoise2D(lx * 0.4f, lz * 0.4f, roll.seed xor 0x44L)
                            when {
                                top >= 2 -> BlockId.RED_SAND
                                n > 0.38f -> BlockId.RED_SAND
                                n < 0.16f -> BlockId.SANDSTONE
                                else -> BlockId.SAND
                            }
                        }
                        sub == BiomeSubTheme.DESERT_SANDSTONE_BASIN && rng.nextFloat() < 0.42f -> BlockId.SANDSTONE
                        rng.nextFloat() < 0.18f -> BlockId.RED_SAND
                        else -> BlockId.SAND
                    }
                    ly == top - 1 -> BlockId.SANDSTONE
                    ly == top - 2 -> if (rng.nextFloat() < 0.6f) BlockId.SANDSTONE else BlockId.STONE
                    else -> BlockId.STONE
                }
                canvas.set(lx, ly, lz, block)
            }
        }

        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.STONE, BlockId.SANDSTONE),
            oreSpecs = listOf(
                Triple(BlockId.COPPER_ORE, 1..3, 2..3),
                Triple(BlockId.GOLD_ORE, 0..2, 1..2),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )

        // Sunken oasis spring (1x2..2x2 in Palm Oasis / Basin; optional 1x1..1x2 in Red Canyon)
        val springCenters = cols.filter { (lx, lz) ->
            lz in 2..(canvas.depth - 3) && abs(lx) <= canvas.halfW - 2 &&
                shape.isInterior(lx, lz) && shape.topY(lx, lz) == 0 && !(lx == 0 && lz <= 2)
        }.shuffled(rng)
        val waterCells = mutableListOf<Pair<Int, Int>>()
        if (springCenters.isNotEmpty() && rng.nextFloat() < (0.85f * sub.waterBias).coerceAtMost(0.98f)) {
            val (ox, oz) = springCenters.first()
            val poolW = if (sub == BiomeSubTheme.DESERT_RED_CANYON) 1 else rng.nextInt(1, 3)
            val poolD = if (sub == BiomeSubTheme.DESERT_PALM_OASIS) 2 else rng.nextInt(1, 3)
            for (dx in 0 until poolW) {
                for (dz in 0 until poolD) {
                    val wx = ox + dx
                    val wz = oz + dz
                    if (!shape.isInterior(wx, wz)) continue
                    canvas.clearAbove(wx, 0, wz)
                    canvas.set(wx, -1, wz, BlockId.WATER)
                    canvas.set(wx, -2, wz, BlockId.CLAY)
                    waterCells.add(wx to wz)
                }
            }
            // Lush clay + grass/moss border + Sugar Cane directly beside water
            val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            val caneCandidates = mutableListOf<Pair<Int, Int>>()
            for ((wx, wz) in waterCells) {
                for ((dx, dz) in dirs) {
                    val bx = wx + dx
                    val bz = wz + dz
                    if ((bx to bz) in waterCells || !shape.inMask(bx, bz)) continue
                    if (canvas.get(bx, -1, bz) == BlockId.AIR) canvas.set(bx, -1, bz, BlockId.CLAY)
                    else if (canvas.get(bx, -1, bz) != BlockId.WATER) canvas.set(bx, -1, bz, BlockId.CLAY)
                    if (sub == BiomeSubTheme.DESERT_PALM_OASIS || rng.nextFloat() < 0.55f) {
                        val lush = if (rng.nextFloat() < 0.65f) BlockId.GRASS else BlockId.MOSS
                        canvas.set(bx, 0, bz, lush)
                        if (lush == BlockId.GRASS) caneCandidates.add(bx to bz)
                    }
                }
            }
            // Plant 1..3 Sugar Cane stalks rooted on Y=-1 Grass directly beside Y=-1 Water
            val caneCount = if (sub == BiomeSubTheme.DESERT_PALM_OASIS) rng.nextInt(1, 4) else rng.nextInt(0, 2)
            for ((cx, cz) in caneCandidates.distinct().shuffled(rng).take(caneCount)) {
                canvas.set(cx, -1, cz, BlockId.GRASS)
                canvas.clearAbove(cx, 0, cz)
                val stalkH = rng.nextInt(2, 4)
                for (h in 0 until stalkH) {
                    canvas.set(cx, h, cz, BlockId.SUGAR_CANE)
                }
            }
        }

        // Rare landmark (~10%)
        if (roll.hasRareLandmark) {
            BiomeLandmarkGenerator.tryPlaceRareLandmark(canvas, shape, sub, rng)?.let { chests.add(it) }
        }

        // Safety passes BEFORE placing cacti so sand/water are settled
        BiomeIslandTerrain.sealWaterPools(canvas, BlockId.CLAY, BlockId.SANDSTONE)
        BiomeIslandTerrain.enforceGravitySupport(canvas, BlockId.SANDSTONE)

        // Randomized 1..4 vertical Cacti with strictly clear cardinal AIR neighbors
        val cactusTarget = (rng.nextInt(1, 4) * sub.floraDensityBias).roundToInt().coerceIn(1, 4)
        var cactiPlaced = 0
        for ((cx, cz) in cols.shuffled(rng)) {
            if (cactiPlaced >= cactusTarget) break
            if (cx == 0 && cz <= 2) continue
            val top = shape.topY(cx, cz)
            val ground = canvas.get(cx, top, cz)
            if (ground != BlockId.SAND && ground != BlockId.RED_SAND) continue
            val maxH = min(rng.nextInt(2, 5), canvas.maxLy - top)
            if (maxH < 1) continue
            var clear = true
            for (h in 1..maxH) {
                val y = top + h
                if (canvas.get(cx, y, cz) != BlockId.AIR ||
                    canvas.get(cx + 1, y, cz) != BlockId.AIR ||
                    canvas.get(cx - 1, y, cz) != BlockId.AIR ||
                    canvas.get(cx, y, cz + 1) != BlockId.AIR ||
                    canvas.get(cx, y, cz - 1) != BlockId.AIR
                ) {
                    clear = false
                    break
                }
            }
            if (!clear) continue
            for (h in 1..maxH) canvas.set(cx, top + h, cz, BlockId.CACTUS)
            cactiPlaced++
        }

        // Dead Coral accents
        val deadCoralCount = rng.nextInt(0, 3)
        var dc = 0
        for ((dx, dz) in cols.shuffled(rng)) {
            if (dc >= deadCoralCount) break
            val top = shape.topY(dx, dz)
            if (canvas.get(dx, top, dz) in setOf(BlockId.SAND, BlockId.RED_SAND, BlockId.SANDSTONE) &&
                canvas.get(dx, top + 1, dz) == BlockId.AIR
            ) {
                // Keep away from cacti so cardinal cactus neighbors stay AIR
                val nearCactus = canvas.get(dx + 1, top + 1, dz) == BlockId.CACTUS ||
                    canvas.get(dx - 1, top + 1, dz) == BlockId.CACTUS ||
                    canvas.get(dx, top + 1, dz + 1) == BlockId.CACTUS ||
                    canvas.get(dx, top + 1, dz - 1) == BlockId.CACTUS
                if (!nearCactus) {
                    canvas.set(dx, top + 1, dz, BlockId.DEAD_CORAL)
                    dc++
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 3. Snowy Taiga
    // -------------------------------------------------------------------------
    private fun buildSnowyTaiga(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        roll: PendingBiomeRoll,
        rng: Random,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
        chests: MutableList<BiomeChestSpawn>,
    ) {
        val sub = roll.subTheme
        val cols = shape.allMaskColumns()
        for ((lx, lz) in cols) {
            val top = shape.topY(lx, lz)
            val bot = shape.bottomY(lx, lz)
            for (ly in bot..top) {
                val block = when {
                    ly == top -> when {
                        lx == 0 && lz in 0..2 -> BlockId.COARSE_DIRT
                        sub == BiomeSubTheme.TAIGA_FROZEN_GLACIER && rng.nextFloat() < 0.34f ->
                            if (rng.nextFloat() < 0.55f) BlockId.PACKED_ICE else BlockId.ICE
                        sub == BiomeSubTheme.TAIGA_ALPINE_CRAG && top >= 1 && rng.nextFloat() < 0.45f ->
                            when (rng.nextInt(3)) {
                                0 -> BlockId.GRANITE
                                1 -> BlockId.ANDESITE
                                else -> BlockId.COBBLESTONE
                            }
                        rng.nextFloat() < 0.22f -> BlockId.PODZOL
                        else -> BlockId.SNOW
                    }
                    ly == top - 1 -> if (sub == BiomeSubTheme.TAIGA_FROZEN_GLACIER && rng.nextFloat() < 0.4f) {
                        BlockId.PACKED_ICE
                    } else {
                        BlockId.DIRT
                    }
                    ly == bot && bot <= -3 && rng.nextFloat() < 0.65f -> BlockId.BLUE_ICE
                    ly <= -3 && rng.nextFloat() < 0.35f -> BlockId.PACKED_ICE
                    else -> when (rng.nextInt(3)) {
                        0 -> BlockId.STONE
                        1 -> BlockId.ANDESITE
                        else -> BlockId.GRANITE
                    }
                }
                canvas.set(lx, ly, lz, block)
            }
        }

        // Glacial Ice pond (1x2..2x2)
        val pondCenters = cols.filter { (lx, lz) ->
            lz >= 2 && shape.isInterior(lx, lz) && shape.topY(lx, lz) == 0 && !(lx == 0 && lz <= 2)
        }.shuffled(rng)
        if (pondCenters.isNotEmpty() && rng.nextFloat() < (0.65f * sub.waterBias).coerceAtMost(0.95f)) {
            val (px, pz) = pondCenters.first()
            val span = if (sub == BiomeSubTheme.TAIGA_FROZEN_GLACIER) 2 else rng.nextInt(1, 3)
            for (dx in 0 until span) for (dz in 0 until span) {
                if (shape.isInterior(px + dx, pz + dz) && shape.topY(px + dx, pz + dz) == 0) {
                    canvas.set(px + dx, 0, pz + dz, BlockId.ICE)
                    canvas.set(px + dx, -1, pz + dz, BlockId.PACKED_ICE)
                }
            }
        }

        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.STONE, BlockId.ANDESITE, BlockId.GRANITE),
            oreSpecs = listOf(
                Triple(BlockId.IRON_ORE, 1..3, 2..3),
                Triple(BlockId.LAPIS_ORE, 0..2, 1..3),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )

        if (roll.hasRareLandmark) {
            BiomeLandmarkGenerator.tryPlaceRareLandmark(canvas, shape, sub, rng)?.let { chests.add(it) }
        }

        // 1..3 conical Spruce trees with podzol patch beneath
        val treeTarget = when (sub) {
            BiomeSubTheme.TAIGA_FROZEN_GLACIER -> rng.nextInt(0, 2)
            BiomeSubTheme.TAIGA_SPRUCE_DRIFT -> rng.nextInt(1, 4)
            else -> rng.nextInt(1, 3)
        }
        val placedTrees = mutableListOf<Pair<Int, Int>>()
        for ((tx, tz) in cols.filter { shape.isInterior(it.first, it.second) && it.second >= 2 }.shuffled(rng)) {
            if (placedTrees.size >= treeTarget) break
            if (placedTrees.any { abs(it.first - tx) + abs(it.second - tz) < 4 }) continue
            val top = shape.topY(tx, tz)
            if (canvas.get(tx, top, tz) == BlockId.ICE || canvas.get(tx, top + 1, tz) != BlockId.AIR) continue
            if (BiomeIslandTerrain.placeSpruceTree(canvas, tx, top + 1, tz, rng)) {
                canvas.set(tx, top, tz, BlockId.PODZOL)
                placedTrees.add(tx to tz)
            }
        }

        // Ferns & Mushrooms
        val floraSpots = cols.filter { (lx, lz) ->
            !(lx == 0 && lz <= 1) &&
                canvas.get(lx, shape.topY(lx, lz), lz) in setOf(BlockId.SNOW, BlockId.PODZOL, BlockId.COARSE_DIRT) &&
                canvas.get(lx, shape.topY(lx, lz) + 1, lz) == BlockId.AIR
        }.shuffled(rng)
        val floraCount = (rng.nextInt(3, 8) * sub.floraDensityBias).roundToInt()
        for ((fx, fz) in floraSpots.take(floraCount)) {
            val plant = when (rng.nextInt(3)) {
                0 -> BlockId.FERN
                1 -> BlockId.RED_MUSHROOM
                else -> BlockId.BROWN_MUSHROOM
            }
            canvas.set(fx, shape.topY(fx, fz) + 1, fz, plant)
        }

        val bearCount = rng.nextInt(0, 3)
        for (pos in BiomeIslandTerrain.pickLandAnimalSpawns(canvas, shape, bearCount, rng)) {
            animals.add(AnimalKind.POLAR_BEAR to pos)
        }
    }

    // -------------------------------------------------------------------------
    // 4. Swamp Bog
    // -------------------------------------------------------------------------
    private fun buildSwampBog(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        roll: PendingBiomeRoll,
        rng: Random,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
        chests: MutableList<BiomeChestSpawn>,
    ) {
        val sub = roll.subTheme
        val cols = shape.allMaskColumns()
        for ((lx, lz) in cols) {
            val top = shape.topY(lx, lz)
            val bot = shape.bottomY(lx, lz)
            for (ly in bot..top) {
                val block = when {
                    ly == top -> {
                        val n = BiomeIslandTerrain.valueNoise2D(lx * 0.42f + 2f, lz * 0.42f, roll.seed xor 0x91L)
                        when {
                            lx == 0 && lz in 0..2 -> BlockId.MUD
                            sub == BiomeSubTheme.SWAMP_FUNGAL_MIRE && n > 0.56f -> BlockId.MYCELIUM
                            sub == BiomeSubTheme.SWAMP_CLAY_FEN && n < 0.28f -> BlockId.CLAY
                            n > 0.78f -> BlockId.MYCELIUM
                            n > 0.52f -> BlockId.MOSS
                            n > 0.25f -> BlockId.MUD
                            else -> BlockId.GRASS
                        }
                    }
                    ly == top - 1 -> if (sub == BiomeSubTheme.SWAMP_CLAY_FEN || rng.nextFloat() < 0.48f) BlockId.CLAY else BlockId.MUD
                    ly == top - 2 -> if (rng.nextBoolean()) BlockId.TUFF else BlockId.STONE
                    else -> if (rng.nextFloat() < 0.3f) BlockId.COBBLED_DEEPSLATE else BlockId.DEEPSLATE
                }
                canvas.set(lx, ly, lz, block)
            }
        }

        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.STONE, BlockId.TUFF),
            oreSpecs = listOf(
                Triple(BlockId.COAL_ORE, 1..2, 2..3),
                Triple(BlockId.COPPER_ORE, 0..2, 1..3),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )
        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.DEEPSLATE, BlockId.COBBLED_DEEPSLATE),
            oreSpecs = listOf(
                Triple(BlockId.DEEPSLATE_COAL_ORE, 0..2, 1..2),
                Triple(BlockId.DEEPSLATE_COPPER_ORE, 0..2, 1..2),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )

        // 1..2 irregular sunken wetland pools with submerged Seagrass
        val poolCount = if (sub == BiomeSubTheme.SWAMP_FUNGAL_MIRE) rng.nextInt(1, 2) else rng.nextInt(1, 3)
        val poolSeeds = cols.filter { (lx, lz) ->
            lz in 2..(canvas.depth - 3) && shape.isInterior(lx, lz) && shape.topY(lx, lz) == 0 && !(lx == 0 && lz <= 2)
        }.shuffled(rng)
        val usedPoolAnchors = mutableListOf<Pair<Int, Int>>()
        for ((px, pz) in poolSeeds) {
            if (usedPoolAnchors.size >= poolCount) break
            if (usedPoolAnchors.any { abs(it.first - px) + abs(it.second - pz) < 3 }) continue
            usedPoolAnchors.add(px to pz)
            val pw = rng.nextInt(1, 3)
            val pd = rng.nextInt(2, 3)
            for (dx in 0 until pw) for (dz in 0 until pd) {
                val wx = px + dx
                val wz = pz + dz
                if (!shape.isInterior(wx, wz) || shape.topY(wx, wz) != 0) continue
                canvas.clearAbove(wx, 0, wz)
                val submerged = if (rng.nextFloat() < 0.25f) BlockId.SEAGRASS else BlockId.WATER
                canvas.set(wx, -1, wz, submerged)
                canvas.set(wx, -2, wz, BlockId.CLAY)
            }
        }

        if (roll.hasRareLandmark) {
            BiomeLandmarkGenerator.tryPlaceRareLandmark(canvas, shape, sub, rng)?.let { chests.add(it) }
        }

        // 1..3 Mangrove / Dark Oak trees
        val treeTarget = when (sub) {
            BiomeSubTheme.SWAMP_TANGLED_MANGROVES -> rng.nextInt(2, 4)
            else -> rng.nextInt(1, 3)
        }
        val placedTrees = mutableListOf<Pair<Int, Int>>()
        for ((tx, tz) in cols.filter { shape.isInterior(it.first, it.second) && it.second >= 2 }.shuffled(rng)) {
            if (placedTrees.size >= treeTarget) break
            if (placedTrees.any { abs(it.first - tx) + abs(it.second - tz) < 4 }) continue
            val top = shape.topY(tx, tz)
            if (!canvas.isSolid(tx, top, tz) || canvas.get(tx, top + 1, tz) != BlockId.AIR) continue
            val isDarkOak = rng.nextFloat() < (if (sub == BiomeSubTheme.SWAMP_FUNGAL_MIRE) 0.45f else 0.22f)
            val logId = if (isDarkOak) BlockId.DARK_OAK_LOG else BlockId.MANGROVE_LOG
            val leavesId = if (isDarkOak) BlockId.DARK_OAK_LEAVES else BlockId.MANGROVE_LEAVES
            if (BiomeIslandTerrain.placeSwampTree(canvas, tx, top + 1, tz, logId, leavesId, rng)) {
                placedTrees.add(tx to tz)
            }
        }

        // Mushrooms, Moss Carpet, Ferns, Short Grass
        val floraSpots = cols.filter { (lx, lz) ->
            !(lx == 0 && lz <= 1) && canvas.isSolid(lx, shape.topY(lx, lz), lz) &&
                canvas.get(lx, shape.topY(lx, lz) + 1, lz) == BlockId.AIR
        }.shuffled(rng)
        val floraCount = (rng.nextInt(5, 11) * sub.floraDensityBias).roundToInt()
        for ((fx, fz) in floraSpots.take(floraCount)) {
            val top = shape.topY(fx, fz)
            val ground = canvas.get(fx, top, fz)
            val plant = when {
                ground == BlockId.MYCELIUM -> if (rng.nextBoolean()) BlockId.RED_MUSHROOM else BlockId.BROWN_MUSHROOM
                rng.nextFloat() < 0.30f -> BlockId.MOSS_CARPET
                rng.nextFloat() < 0.60f -> BlockId.FERN
                rng.nextFloat() < 0.80f -> BlockId.SHORT_GRASS
                else -> if (rng.nextBoolean()) BlockId.RED_MUSHROOM else BlockId.BROWN_MUSHROOM
            }
            canvas.set(fx, top + 1, fz, plant)
        }

        BiomeIslandTerrain.sealWaterPools(canvas, BlockId.MUD, BlockId.CLAY)

        val frogCount = rng.nextInt(0, 4)
        for (pos in BiomeIslandTerrain.pickLandAnimalSpawns(canvas, shape, frogCount, rng)) {
            animals.add(AnimalKind.FROG to pos)
        }
    }

    // -------------------------------------------------------------------------
    // 5. Jungle Canopy
    // -------------------------------------------------------------------------
    private fun buildJungleCanopy(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        roll: PendingBiomeRoll,
        rng: Random,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
        chests: MutableList<BiomeChestSpawn>,
    ) {
        val sub = roll.subTheme
        val cols = shape.allMaskColumns()
        for ((lx, lz) in cols) {
            val top = shape.topY(lx, lz)
            val bot = shape.bottomY(lx, lz)
            for (ly in bot..top) {
                val block = when {
                    ly == top -> when {
                        lx == 0 && lz in 0..2 -> BlockId.PODZOL
                        rng.nextFloat() < 0.28f -> BlockId.MOSS
                        rng.nextFloat() < 0.25f -> BlockId.PODZOL
                        else -> BlockId.GRASS
                    }
                    ly == top - 1 -> BlockId.DIRT
                    else -> if (rng.nextBoolean()) BlockId.ANDESITE else BlockId.STONE
                }
                canvas.set(lx, ly, lz, block)
            }
        }

        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.STONE, BlockId.ANDESITE),
            oreSpecs = listOf(
                Triple(BlockId.COPPER_ORE, 1..3, 2..3),
                Triple(BlockId.EMERALD_ORE, 1..3, 1..2),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )

        // Sunken Jungle spring / waterfall basin pool
        val poolCandidates = cols.filter { (lx, lz) ->
            lz in 2..(canvas.depth - 3) && shape.isInterior(lx, lz) && shape.topY(lx, lz) == 0 && !(lx == 0 && lz <= 2)
        }.shuffled(rng)
        if (poolCandidates.isNotEmpty() && rng.nextFloat() < (0.80f * sub.waterBias).coerceAtMost(0.98f)) {
            val (px, pz) = poolCandidates.first()
            val pw = if (sub == BiomeSubTheme.JUNGLE_WATERFALL_BASIN) 2 else 1
            val pd = rng.nextInt(2, 4)
            for (dx in 0 until pw) for (dz in 0 until pd) {
                val wx = px + dx
                val wz = pz + dz
                if (!shape.isInterior(wx, wz) || shape.topY(wx, wz) != 0) continue
                canvas.clearAbove(wx, 0, wz)
                canvas.set(wx, -1, wz, BlockId.WATER)
                canvas.set(wx, -2, wz, BlockId.STONE)
            }
        }

        if (roll.hasRareLandmark) {
            BiomeLandmarkGenerator.tryPlaceRareLandmark(canvas, shape, sub, rng)?.let { chests.add(it) }
        }

        // 1..3 Emergent Jungle trees
        val treeTarget = when (sub) {
            BiomeSubTheme.JUNGLE_EMERGENT_CANOPY -> rng.nextInt(2, 4)
            BiomeSubTheme.JUNGLE_BAMBOO_THICKET -> rng.nextInt(1, 2)
            else -> rng.nextInt(1, 3)
        }
        val placedTrees = mutableListOf<Pair<Int, Int>>()
        for ((tx, tz) in cols.filter { shape.isInterior(it.first, it.second) && it.second >= 2 }.shuffled(rng)) {
            if (placedTrees.size >= treeTarget) break
            if (placedTrees.any { abs(it.first - tx) + abs(it.second - tz) < 4 }) continue
            val top = shape.topY(tx, tz)
            if (!canvas.isSolid(tx, top, tz) || canvas.get(tx, top + 1, tz) != BlockId.AIR) continue
            if (BiomeIslandTerrain.placeJungleTree(canvas, tx, top + 1, tz, rng)) {
                placedTrees.add(tx to tz)
            }
        }

        // Bamboo cluster + Melons + tropical flora
        val openSurface = cols.filter { (lx, lz) ->
            !(lx == 0 && lz <= 1) && canvas.isSolid(lx, shape.topY(lx, lz), lz) &&
                canvas.get(lx, shape.topY(lx, lz) + 1, lz) == BlockId.AIR
        }.shuffled(rng)
        var cursor = 0
        val bambooCount = if (sub == BiomeSubTheme.JUNGLE_BAMBOO_THICKET) rng.nextInt(4, 8) else rng.nextInt(2, 5)
        repeat(min(bambooCount, openSurface.size)) {
            val (bx, bz) = openSurface[cursor++]
            val top = shape.topY(bx, bz)
            val stalkH = min(rng.nextInt(3, 7), canvas.maxLy - top)
            for (h in 1..stalkH) {
                if (canvas.get(bx, top + h, bz) != BlockId.AIR) break
                canvas.set(bx, top + h, bz, BlockId.BAMBOO)
            }
        }
        val melonCount = rng.nextInt(1, 4)
        var melonsPlaced = 0
        while (cursor < openSurface.size && melonsPlaced < melonCount) {
            val (mx, mz) = openSurface[cursor++]
            canvas.set(mx, shape.topY(mx, mz) + 1, mz, BlockId.MELON)
            melonsPlaced++
        }
        val floraCount = (rng.nextInt(6, 13) * sub.floraDensityBias).roundToInt()
        var floraPlaced = 0
        while (cursor < openSurface.size && floraPlaced < floraCount) {
            val (fx, fz) = openSurface[cursor++]
            val plant = when (rng.nextInt(5)) {
                0 -> BlockId.MOSS_CARPET
                1 -> BlockId.FERN
                2 -> BlockId.SHORT_GRASS
                3 -> BlockId.POPPY
                else -> BlockId.DANDELION
            }
            canvas.set(fx, shape.topY(fx, fz) + 1, fz, plant)
            floraPlaced++
        }

        BiomeIslandTerrain.sealWaterPools(canvas, BlockId.MOSS, BlockId.STONE)

        val animalCount = rng.nextInt(1, 4)
        val pool = BiomeKind.JUNGLE_CANOPY.animalSynergies
        for (pos in BiomeIslandTerrain.pickLandAnimalSpawns(canvas, shape, animalCount, rng)) {
            animals.add(pool[rng.nextInt(pool.size)] to pos)
        }
    }

    // -------------------------------------------------------------------------
    // 6. Ocean Reef
    // -------------------------------------------------------------------------
    private fun buildOceanReef(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        roll: PendingBiomeRoll,
        rng: Random,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
        chests: MutableList<BiomeChestSpawn>,
    ) {
        val sub = roll.subTheme
        val cols = shape.allMaskColumns()
        val lagoonDepth = when (sub) {
            BiomeSubTheme.OCEAN_DEEP_TRENCH -> min(4, canvas.footprint.depthBelow - 2).coerceAtLeast(2)
            BiomeSubTheme.OCEAN_PRISMARINE_SHOAL -> 2
            else -> min(3, canvas.footprint.depthBelow - 2).coerceAtLeast(2)
        }
        val floorY = -lagoonDepth - 1

        // Determine interior lagoon columns (at least 1 rim block inside island mask, never at landing pad)
        val lagoonCols = HashSet<Pair<Int, Int>>()
        for ((lx, lz) in cols) {
            if (lz in 2..(canvas.depth - 3) && abs(lx) <= canvas.halfW - 2 && shape.isInterior(lx, lz)) {
                val n = BiomeIslandTerrain.valueNoise2D(lx * 0.45f, lz * 0.45f, roll.seed xor 0x333L)
                val include = if (sub == BiomeSubTheme.OCEAN_PRISMARINE_SHOAL) n > 0.25f else n > 0.14f
                if (include) lagoonCols.add(lx to lz)
            }
        }
        // Guarantee a central lagoon pocket if noise was unusually tight
        if (lagoonCols.size < 4) {
            val cz = (canvas.depth / 2).coerceIn(2, canvas.depth - 3)
            for (lx in -1..1) for (lz in (cz - 1)..(cz + 1)) {
                if (shape.isInterior(lx, lz)) lagoonCols.add(lx to lz)
            }
        }

        // Build hull, rim walls, seafloor, and water lagoon
        for ((lx, lz) in cols) {
            val isLagoon = (lx to lz) in lagoonCols
            val bot = min(shape.bottomY(lx, lz), if (isLagoon) floorY - 1 else -1).coerceAtLeast(canvas.minLy)
            if (isLagoon) {
                // Deep keel below seafloor
                for (ly in bot until floorY) {
                    val hull = if (ly <= floorY - 2) BlockId.DEEPSLATE else {
                        if (rng.nextBoolean()) BlockId.DIORITE else BlockId.STONE
                    }
                    canvas.set(lx, ly, lz, hull)
                }
                // Seafloor
                val floorBlock = when {
                    sub == BiomeSubTheme.OCEAN_CORAL_ATOLL && rng.nextFloat() < 0.28f -> BlockId.CORAL
                    rng.nextFloat() < 0.12f -> BlockId.CORAL
                    rng.nextFloat() < 0.18f -> BlockId.DEAD_CORAL
                    rng.nextFloat() < 0.40f -> BlockId.GRAVEL
                    rng.nextFloat() < 0.65f -> BlockId.CLAY
                    else -> BlockId.SAND
                }
                canvas.set(lx, floorY, lz, floorBlock)
                // Water column from floorY + 1 up to -1
                for (ly in (floorY + 1)..-1) {
                    canvas.set(lx, ly, lz, BlockId.WATER)
                }
            } else {
                // Solid atoll rim wall extending down at least to floorY if bordering lagoon
                val bordersLagoon = (lx + 1 to lz) in lagoonCols || (lx - 1 to lz) in lagoonCols ||
                    (lx to lz + 1) in lagoonCols || (lx to lz - 1) in lagoonCols
                val wallBottom = if (bordersLagoon) min(bot, floorY).coerceAtLeast(canvas.minLy) else bot
                for (ly in wallBottom..0) {
                    val block = when {
                        ly == 0 -> when {
                            lx == 0 && lz <= 1 -> BlockId.PRISMARINE
                            sub == BiomeSubTheme.OCEAN_PRISMARINE_SHOAL ->
                                if (rng.nextFloat() < 0.55f) BlockId.PRISMARINE else BlockId.CALCITE
                            rng.nextFloat() < 0.36f -> BlockId.SAND
                            rng.nextFloat() < 0.65f -> BlockId.PRISMARINE
                            else -> BlockId.CALCITE
                        }
                        ly >= floorY -> when {
                            rng.nextFloat() < 0.35f -> BlockId.PRISMARINE
                            rng.nextFloat() < 0.65f -> BlockId.CALCITE
                            else -> BlockId.DIORITE
                        }
                        ly == floorY - 1 -> if (rng.nextBoolean()) BlockId.STONE else BlockId.DIORITE
                        else -> BlockId.DEEPSLATE
                    }
                    canvas.set(lx, ly, lz, block)
                }
            }
        }

        // Kelp stalks & Seagrass inside lagoon
        val lagoonList = lagoonCols.toList().shuffled(rng)
        var idx = 0
        val kelpCount = (rng.nextInt(2, 5) * sub.floraDensityBias).roundToInt()
        repeat(min(kelpCount, lagoonList.size)) {
            val (kx, kz) = lagoonList[idx++]
            val topKelp = if (rng.nextFloat() < 0.45f) 0 else -1
            for (ly in (floorY + 1)..topKelp) {
                canvas.set(kx, ly, kz, BlockId.KELP)
            }
        }
        val seagrassCount = rng.nextInt(2, 6)
        repeat(min(seagrassCount, (lagoonList.size - idx).coerceAtLeast(0))) {
            val (sx, sz) = lagoonList[idx++]
            canvas.set(sx, floorY + 1, sz, BlockId.SEAGRASS)
        }

        // Reef coral spires & prismarine accents on the dry rim
        val rimCols = cols.filter { it !in lagoonCols && !(it.first == 0 && it.second <= 1) }.shuffled(rng)
        val spireCount = if (sub == BiomeSubTheme.OCEAN_CORAL_ATOLL) rng.nextInt(3, 6) else rng.nextInt(1, 4)
        for ((rx, rz) in rimCols.take(spireCount)) {
            val coralType = if (rng.nextFloat() < 0.72f) BlockId.CORAL else BlockId.DEAD_CORAL
            canvas.set(rx, 1, rz, coralType)
            if (rng.nextFloat() < 0.45f && canvas.maxLy >= 2) {
                canvas.set(rx, 2, rz, coralType)
            }
        }

        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.STONE, BlockId.DIORITE),
            oreSpecs = listOf(
                Triple(BlockId.LAPIS_ORE, 1..2, 1..3),
                Triple(BlockId.GOLD_ORE, 0..2, 1..2),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )
        BiomeIslandTerrain.paintOreVeins(
            canvas = canvas,
            hostBlocks = setOf(BlockId.DEEPSLATE),
            oreSpecs = listOf(
                Triple(BlockId.DEEPSLATE_LAPIS_ORE, 0..2, 1..2),
                Triple(BlockId.DEEPSLATE_GOLD_ORE, 0..2, 1..2),
            ),
            richnessBias = sub.oreRichnessBias,
            rng = rng,
        )

        if (roll.hasRareLandmark) {
            BiomeLandmarkGenerator.tryPlaceRareLandmark(canvas, shape, sub, rng)?.let { chests.add(it) }
        }

        BiomeIslandTerrain.sealWaterPools(canvas, BlockId.PRISMARINE, BlockId.STONE)
        BiomeIslandTerrain.enforceGravitySupport(canvas, BlockId.PRISMARINE)

        // 1..2 Aquatic Dolphins inside verified deep water cells
        val waterCells = lagoonList.filter { (lx, lz) -> canvas.get(lx, -1, lz) == BlockId.WATER }
        val dolphinCount = rng.nextInt(1, 3).coerceAtMost(waterCells.size)
        for ((dx, dz) in waterCells.take(dolphinCount)) {
            animals.add(AnimalKind.DOLPHIN to canvas.worldPoint(dx, -1, dz))
        }
    }
}
