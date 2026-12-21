package com.example.game.core

import kotlin.math.abs
import kotlin.random.Random

data class BiomeGenerationReport(
    val kind: BiomeKind,
    val placedCount: Int,
    val waterSourceCoords: List<Triple<Int, Int, Int>>,
    val growthCoords: List<Pair<Triple<Int, Int, Int>, Byte>>,
    val animalSpawns: List<Pair<AnimalKind, Triple<Float, Float, Float>>>,
)

/**
 * Generates stratified, biome-pure Overworld biome chunks anchored flush to a bridge block
 * and rotated cleanly (0/90/180/270 deg) along `(facingDx, facingDz)`.
 *
 * Every placed block is validated against [BiomeRegistry.allowedBlocksFor] to guarantee
 * strict biome material purity and authentic vertical geological/surface strata with variants.
 */
object BiomeChunkGenerator {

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
        val allowed = BiomeRegistry.allowedBlocksFor(kind)
        val waterSources = mutableListOf<Triple<Int, Int, Int>>()
        val growthCoords = mutableListOf<Pair<Triple<Int, Int, Int>, Byte>>()
        val animalSpawns = mutableListOf<Pair<AnimalKind, Triple<Float, Float, Float>>>()
        var placedCount = 0

        fun put(lx: Int, ly: Int, lz: Int, blockId: Byte) {
            require(blockId in allowed) {
                "Block ${BlockRegistry.get(blockId).name} ($blockId) is not allowed in biome ${kind.displayName}"
            }
            val (wx, wz) = BiomeRegistry.rotateLocalToWorld(kind, lx, lz, bridgeX, bridgeZ, facingDx, facingDz)
            val wy = bridgeY + ly
            if (!WorldGrid.inBounds(wx, wy, wz)) return
            if (wx == WorldGrid.CORE_X && wy == WorldGrid.CORE_Y && wz == WorldGrid.CORE_Z) return
            world.setBlock(wx, wy, wz, blockId)
            placedCount++

            val coord = Triple(wx, wy, wz)
            if (blockId == BlockId.WATER) {
                waterSources.add(coord)
            } else if (blockId == BlockId.WHEAT_0 || blockId == BlockId.WHEAT_1 ||
                blockId == BlockId.WHEAT_2 || blockId == BlockId.WHEAT_3 ||
                blockId == BlockId.CACTUS || blockId == BlockId.SUGAR_CANE ||
                blockId == BlockId.BAMBOO || blockId == BlockId.KELP
            ) {
                growthCoords.add(coord to blockId)
            }
        }

        fun worldPoint(lx: Int, ly: Int, lz: Int): Triple<Float, Float, Float> {
            val (wx, wz) = BiomeRegistry.rotateLocalToWorld(kind, lx, lz, bridgeX, bridgeZ, facingDx, facingDz)
            return Triple(wx + 0.5f, (bridgeY + ly).toFloat(), wz + 0.5f)
        }

        when (kind) {
            BiomeKind.PLAINS_MEADOW -> generatePlainsMeadow(rng, ::put, ::worldPoint, animalSpawns)
            BiomeKind.DESERT_OASIS -> generateDesertOasis(rng, ::put)
            BiomeKind.SNOWY_TAIGA -> generateSnowyTaiga(rng, ::put, ::worldPoint, animalSpawns)
            BiomeKind.SWAMP_BOG -> generateSwampBog(rng, ::put, ::worldPoint, animalSpawns)
            BiomeKind.JUNGLE_CANOPY -> generateJungleCanopy(rng, ::put, ::worldPoint, animalSpawns)
            BiomeKind.OCEAN_REEF -> generateOceanReef(rng, ::put, ::worldPoint, animalSpawns)
        }

        return BiomeGenerationReport(
            kind = kind,
            placedCount = placedCount,
            waterSourceCoords = waterSources,
            growthCoords = growthCoords,
            animalSpawns = animalSpawns,
        )
    }

    // -------------------------------------------------------------------------
    // 1. Plains Meadow (9x10x9, +5 / -4, center z = 4)
    // -------------------------------------------------------------------------
    private fun generatePlainsMeadow(
        rng: Random,
        put: (Int, Int, Int, Byte) -> Unit,
        worldPoint: (Int, Int, Int) -> Triple<Float, Float, Float>,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
    ) {
        // Y = -4: 1x1 stone keel
        put(0, -4, 4, BlockId.STONE)

        // Y = -3: 3x3 Stone & Cobble strata with Coal Ore pocket
        for (lx in -1..1) for (lz in 3..5) {
            val isEdge = abs(lx) == 1 && (lz == 3 || lz == 5)
            val block = when {
                lx == 0 && lz == 5 -> BlockId.COAL_ORE
                isEdge -> BlockId.COBBLESTONE
                else -> BlockId.STONE
            }
            put(lx, -3, lz, block)
        }

        // Y = -2: 5x5 Stone/Cobble underside with 2-3 Coal Ore and 1-2 Iron Ore
        for (lx in -2..2) for (lz in 2..6) {
            if (abs(lx) == 2 && (lz == 2 || lz == 6)) continue
            val block = when {
                (lx == -1 && lz == 3) || (lx == 1 && lz == 5) -> BlockId.COAL_ORE
                (lx == 2 && lz == 4) || (lx == -2 && lz == 5 && rng.nextBoolean()) -> BlockId.IRON_ORE
                (abs(lx) + abs(lz - 4)) % 2 == 1 -> BlockId.COBBLESTONE
                else -> BlockId.STONE
            }
            put(lx, -2, lz, block)
        }

        // Y = -1: 7x7 Dirt sub-soil stratum with Stone sealing directly under spring at (0, 0, 4)
        for (lx in -3..3) for (lz in 1..7) {
            val block = if (lx in -1..1 && lz in 3..5 && (lx == 0 && lz == 4)) {
                BlockId.STONE
            } else {
                BlockId.DIRT
            }
            put(lx, -1, lz, block)
        }

        // Y = 0: Walkable Grass meadow with Coarse Dirt bridge path, 2x2 Wet Farmland, 1x1 Water spring
        for (lx in -4..4) for (lz in 0..8) {
            if (abs(lx) == 4 && (lz == 0 || lz == 8)) continue
            val block = when {
                lx == 0 && lz in 0..2 -> BlockId.COARSE_DIRT
                (lx == -1 && lz == 1) && rng.nextBoolean() -> BlockId.COARSE_DIRT
                lx == 0 && lz == 4 -> BlockId.WATER
                lx in -2..-1 && lz in 3..4 -> BlockId.FARMLAND_WET
                else -> BlockId.GRASS
            }
            put(lx, 0, lz, block)
        }

        // Y = +1: Crops (Wheat 0..3), 1-2 Pumpkins, Short Grass, Poppy, Dandelion
        put(-2, 1, 3, BlockId.WHEAT_3)
        put(-1, 1, 3, BlockId.WHEAT_2)
        put(-2, 1, 4, BlockId.WHEAT_1)
        put(-1, 1, 4, BlockId.WHEAT_0)

        put(2, 1, 2, BlockId.PUMPKIN)
        if (rng.nextFloat() < 0.7f) put(3, 1, 3, BlockId.PUMPKIN)

        val floraSpots = listOf(
            -3 to 2, -3 to 6, -2 to 6, 1 to 2, 1 to 6, 3 to 5, 2 to 7, 0 to 7, -1 to 7,
        )
        for ((idx, pos) in floraSpots.withIndex()) {
            val plant = when ((idx + rng.nextInt(3)) % 4) {
                0 -> BlockId.POPPY
                1 -> BlockId.DANDELION
                else -> BlockId.SHORT_GRASS
            }
            put(pos.first, 1, pos.second, plant)
        }

        // Tree variant roll: Oak 80%, Birch 10%, Cherry 10% at (2, +1..+5, 5)
        val variantRoll = rng.nextFloat()
        val (logId, leavesId) = when {
            variantRoll < 0.80f -> BlockId.OAK_LOG to BlockId.OAK_LEAVES
            variantRoll < 0.90f -> BlockId.BIRCH_LOG to BlockId.BIRCH_LEAVES
            else -> BlockId.CHERRY_LOG to BlockId.CHERRY_LEAVES
        }
        val tx = 2
        val tz = 5
        for (ly in 1..4) put(tx, ly, tz, logId)
        for (dx in -2..2) for (dz in -2..2) {
            val d = abs(dx) + abs(dz)
            if (d <= 3 && !(dx == 0 && dz == 0)) put(tx + dx, 3, tz + dz, leavesId)
            if (d <= 2 && !(dx == 0 && dz == 0)) put(tx + dx, 4, tz + dz, leavesId)
            if (d <= 1) put(tx + dx, 5, tz + dz, leavesId)
        }

        // Animal synergy: 1-2 livestock from Cow, Sheep, Chicken, Pig
        val pool = BiomeKind.PLAINS_MEADOW.animalSynergies
        animals.add(pool[rng.nextInt(pool.size)] to worldPoint(-2, 1, 2))
        if (rng.nextFloat() < 0.7f) {
            animals.add(pool[rng.nextInt(pool.size)] to worldPoint(1, 1, 6))
        }
    }

    // -------------------------------------------------------------------------
    // 2. Desert Oasis (9x9x9, +4 / -4, center z = 4)
    // -------------------------------------------------------------------------
    private fun generateDesertOasis(
        rng: Random,
        put: (Int, Int, Int, Byte) -> Unit,
    ) {
        // Y = -4: 1x1 Stone tip
        put(0, -4, 4, BlockId.STONE)

        // Y = -3: 3x3 Stone & Sandstone cone with Gold Ore
        for (lx in -1..1) for (lz in 3..5) {
            val block = when {
                lx == 0 && lz == 4 -> BlockId.GOLD_ORE
                abs(lx) == 1 && (lz == 3 || lz == 5) -> BlockId.SANDSTONE
                else -> BlockId.STONE
            }
            put(lx, -3, lz, block)
        }

        // Y = -2: 5x5 Sandstone & Stone basin floor (Clay beneath 2x2 oasis at 0..1, 4..5) + 2-3 Copper Ore
        for (lx in -2..2) for (lz in 2..6) {
            if (abs(lx) == 2 && (lz == 2 || lz == 6)) continue
            val block = when {
                lx in 0..1 && lz in 4..5 -> BlockId.CLAY
                (lx == -2 && lz == 4) || (lx == 2 && lz == 3) || (lx == -1 && lz == 6 && rng.nextBoolean()) -> BlockId.COPPER_ORE
                lx in -1..1 && lz in 3..5 -> BlockId.STONE
                else -> BlockId.SANDSTONE
            }
            put(lx, -2, lz, block)
        }

        // Y = -1: Continuous 7x7 Sandstone deck supporting ALL Sand above (no gravity void drops!),
        // with 2x2 contained Water oasis inside a Clay rim and Grass pads for Sugar Cane
        for (lx in -3..3) for (lz in 1..7) {
            val block = when {
                lx in 0..1 && lz in 4..5 -> BlockId.WATER
                (lx == -1 && lz == 4) || (lx == 2 && lz == 5) -> BlockId.GRASS
                lx in -1..2 && lz in 3..6 -> BlockId.CLAY
                else -> BlockId.SANDSTONE
            }
            put(lx, -1, lz, block)
        }

        // Y = 0: Sandstone rim/bridge threshold + stratified Sand/Red Sand + Grass/Moss oasis border
        // Bridge entry threshold (0,0,0) and Sandstone ledges never fall into void.
        for (lx in -4..4) for (lz in 0..8) {
            if (abs(lx) == 4 && (lz == 0 || lz == 8)) continue
            val inDeck = lx in -3..3 && lz in 1..7
            if (!inDeck) {
                // Solid Sandstone perimeter rim / bridge threshold (no floating Sand over void!)
                if ((lx == 0 && lz == 0) || abs(lx) <= 2 || lz in 2..6) {
                    put(lx, 0, lz, BlockId.SANDSTONE)
                }
                continue
            }
            val block = when {
                lx in 0..1 && lz in 4..5 -> BlockId.AIR // open top of sunken Water basin
                (lx == -1 && lz == 4) || (lx == 2 && lz == 5) -> BlockId.SUGAR_CANE // rooted on Y=-1 Grass beside Y=-1 Water
                lx in -1..2 && lz in 3..6 -> if ((lx + lz) % 2 == 0) BlockId.MOSS else BlockId.GRASS
                (lx == 2 || lx == 3) && lz in 1..2 -> BlockId.RED_SAND
                lx == -3 && lz in 6..7 -> BlockId.RED_SAND
                abs(lx) == 3 && lz == 1 -> BlockId.SANDSTONE
                else -> BlockId.SAND
            }
            put(lx, 0, lz, block)
        }

        // Y = +1..+4: Corner Sand dune (+1), Dead Coral accent, 2-3 Cactus stacks (+1..+3/+4), Sugar Cane (+1..+2/+3)
        put(-3, 1, 6, BlockId.SAND)
        put(-3, 1, 7, BlockId.RED_SAND)
        put(-2, 1, 7, BlockId.SAND)
        put(-3, 1, 5, BlockId.DEAD_CORAL)

        // Sugar Cane stalks rising to +2 / +3 next to the oasis
        put(-1, 1, 4, BlockId.SUGAR_CANE)
        put(-1, 2, 4, BlockId.SUGAR_CANE)
        put(2, 1, 5, BlockId.SUGAR_CANE)
        if (rng.nextBoolean()) put(2, 2, 5, BlockId.SUGAR_CANE)

        // 2-3 vertical Cactus stacks with clear cardinal air neighbors
        put(3, 1, 2, BlockId.CACTUS)
        put(3, 2, 2, BlockId.CACTUS)
        put(3, 3, 2, BlockId.CACTUS)

        put(-2, 1, 2, BlockId.CACTUS)
        put(-2, 2, 2, BlockId.CACTUS)
        put(-2, 3, 2, BlockId.CACTUS)
        put(-2, 4, 2, BlockId.CACTUS)

        if (rng.nextFloat() < 0.75f) {
            put(3, 1, 6, BlockId.CACTUS)
            put(3, 2, 6, BlockId.CACTUS)
        }
    }

    // -------------------------------------------------------------------------
    // 3. Snowy Taiga (9x12x9, +7 / -4, center z = 4)
    // -------------------------------------------------------------------------
    private fun generateSnowyTaiga(
        rng: Random,
        put: (Int, Int, Int, Byte) -> Unit,
        worldPoint: (Int, Int, Int) -> Triple<Float, Float, Float>,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
    ) {
        // Y = -4: Blue Ice glacial icicle tip
        put(0, -4, 4, BlockId.BLUE_ICE)

        // Y = -3: Jagged Stone/Andesite & Blue/Packed Ice icicle collar
        for (lx in -1..1) for (lz in 3..5) {
            val block = when {
                lx == 0 && lz == 4 -> BlockId.PACKED_ICE
                lx == -1 && lz == 4 -> BlockId.BLUE_ICE
                (lx + lz) % 2 == 0 -> BlockId.ANDESITE
                else -> BlockId.STONE
            }
            put(lx, -3, lz, block)
        }

        // Y = -2: Stratified Stone / Granite / Andesite & Packed Ice with 2 Iron Ore + 1-2 Lapis Ore
        for (lx in -2..2) for (lz in 2..6) {
            if (abs(lx) == 2 && (lz == 2 || lz == 6)) continue
            val block = when {
                (lx == 1 && lz == 3) || (lx == -1 && lz == 5) -> BlockId.IRON_ORE
                (lx == 0 && lz == 5) || (lx == 2 && lz == 4 && rng.nextBoolean()) -> BlockId.LAPIS_ORE
                lx in -2..-1 && lz in 3..4 -> BlockId.PACKED_ICE
                (lx + lz) % 2 == 0 -> BlockId.GRANITE
                else -> BlockId.ANDESITE
            }
            put(lx, -2, lz, block)
        }

        // Y = -1: 7x7 Dirt & Stone sub-layer, with Packed Ice beneath the 2x2 Ice pond
        for (lx in -3..3) for (lz in 1..7) {
            val block = when {
                lx in -3..-2 && lz in 3..4 -> BlockId.PACKED_ICE
                abs(lx) <= 1 && lz in 3..5 -> BlockId.STONE
                else -> BlockId.DIRT
            }
            put(lx, -1, lz, block)
        }

        // Y = 0: Walkable Snow Block, Podzol & Coarse Dirt under tree, 2x2 Ice pond
        for (lx in -4..4) for (lz in 0..8) {
            if (abs(lx) == 4 && (lz == 0 || lz == 8)) continue
            val block = when {
                lx in -3..-2 && lz in 3..4 -> BlockId.ICE
                lx == 0 && lz in 0..2 -> BlockId.COARSE_DIRT
                lx in 1..3 && lz in 4..6 -> BlockId.PODZOL
                else -> BlockId.SNOW
            }
            put(lx, 0, lz, block)
        }

        // Y = +1: Raised Snow drift on far rim, Fern & Red/Brown Mushrooms beneath canopy
        for (lx in -2..1) {
            put(lx, 1, 7, BlockId.SNOW)
        }
        put(-1, 1, 6, BlockId.SNOW)
        put(1, 1, 6, BlockId.FERN)
        put(3, 1, 4, BlockId.RED_MUSHROOM)
        put(1, 1, 4, BlockId.BROWN_MUSHROOM)
        if (rng.nextBoolean()) put(-1, 1, 2, BlockId.FERN)

        // Y = +1..+7: Tall conical Spruce Log + Spruce Leaves tree centered at (2, +1..+7, 5)
        val tx = 2
        val tz = 5
        for (ly in 1..6) put(tx, ly, tz, BlockId.SPRUCE_LOG)
        for (dx in -2..2) for (dz in -2..2) {
            val d = abs(dx) + abs(dz)
            if (d <= 3 && !(dx == 0 && dz == 0)) put(tx + dx, 3, tz + dz, BlockId.SPRUCE_LEAVES)
            if (d <= 2 && !(dx == 0 && dz == 0)) put(tx + dx, 4, tz + dz, BlockId.SPRUCE_LEAVES)
            if (d <= 2 && !(dx == 0 && dz == 0)) put(tx + dx, 5, tz + dz, BlockId.SPRUCE_LEAVES)
            if (d <= 1 && !(dx == 0 && dz == 0)) put(tx + dx, 6, tz + dz, BlockId.SPRUCE_LEAVES)
        }
        put(tx, 7, tz, BlockId.SPRUCE_LEAVES)

        // Animal synergy: Polar Bear
        animals.add(AnimalKind.POLAR_BEAR to worldPoint(-1, 1, 5))
    }

    // -------------------------------------------------------------------------
    // 4. Swamp Bog (9x10x9, +5 / -4, center z = 4)
    // -------------------------------------------------------------------------
    private fun generateSwampBog(
        rng: Random,
        put: (Int, Int, Int, Byte) -> Unit,
        worldPoint: (Int, Int, Int) -> Triple<Float, Float, Float>,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
    ) {
        // Y = -4: Deep Deepslate keel
        put(0, -4, 4, BlockId.DEEPSLATE)

        // Y = -3: Deepslate & Cobbled Deepslate stratum with Deepslate Coal/Copper Ore
        for (lx in -1..1) for (lz in 3..5) {
            val block = when {
                lx == 0 && lz == 4 -> BlockId.DEEPSLATE_COAL_ORE
                lx == 1 && lz == 4 -> BlockId.DEEPSLATE_COPPER_ORE
                abs(lx) == 1 && (lz == 3 || lz == 5) -> BlockId.COBBLED_DEEPSLATE
                else -> BlockId.DEEPSLATE
            }
            put(lx, -3, lz, block)
        }

        // Y = -2: Stratified Tuff & Stone upper bedrock deck supporting Clay/Mud basin + 2-3 Coal & 1-2 Copper
        for (lx in -2..2) for (lz in 2..6) {
            if (abs(lx) == 2 && lz == 6) continue
            val block = when {
                (lx == -2 && lz == 4) || (lx == 1 && lz == 6) -> BlockId.COAL_ORE
                (lx == 2 && lz == 5 && rng.nextBoolean()) -> BlockId.COPPER_ORE
                (lx + lz) % 2 == 0 -> BlockId.TUFF
                else -> BlockId.STONE
            }
            put(lx, -2, lz, block)
        }

        // Y = -1: 7x7 Clay & Mud basin containing two 2x2 sunken Water pools:
        // Pool A: lx in 1..2, lz in 2..3; Pool B: lx in -2..-1, lz in 2..3
        for (lx in -3..3) for (lz in 1..7) {
            val inPoolA = lx in 1..2 && lz in 2..3
            val inPoolB = lx in -2..-1 && lz in 2..3
            val block = when {
                inPoolA && lx == 2 && lz == 3 -> BlockId.SEAGRASS
                inPoolB && lx == -2 && lz == 2 -> BlockId.SEAGRASS
                inPoolA || inPoolB -> BlockId.WATER
                (abs(lx) + lz) % 2 == 0 -> BlockId.CLAY
                else -> BlockId.MUD
            }
            put(lx, -1, lz, block)
        }

        // Y = 0: Walkable Mud, Moss, Grass, and 2x2 Mycelium fungal corner (-3..-2, 5..6)
        for (lx in -4..4) for (lz in 0..8) {
            if (abs(lx) == 4 && (lz == 0 || lz == 8)) continue
            val inPoolA = lx in 1..2 && lz in 2..3
            val inPoolB = lx in -2..-1 && lz in 2..3
            val block = when {
                inPoolA || inPoolB -> BlockId.AIR // sunken wetlands pools
                lx in -3..-2 && lz in 5..6 -> BlockId.MYCELIUM
                lx == 0 && lz in 0..4 -> BlockId.MUD
                (lx + lz) % 3 == 0 -> BlockId.MOSS
                (lx + lz) % 2 == 0 -> BlockId.MUD
                else -> BlockId.GRASS
            }
            put(lx, 0, lz, block)
        }

        // Y = +1: Mushrooms on Mycelium, Moss Carpet, Fern, Short Grass
        put(-3, 1, 5, BlockId.RED_MUSHROOM)
        put(-2, 1, 6, BlockId.BROWN_MUSHROOM)
        put(-1, 1, 5, BlockId.MOSS_CARPET)
        put(0, 1, 6, BlockId.MOSS_CARPET)
        put(-3, 1, 2, BlockId.FERN)
        put(3, 1, 5, BlockId.SHORT_GRASS)
        if (rng.nextBoolean()) put(0, 1, 7, BlockId.FERN)

        // Y = +1..+5: 1 crooked Mangrove tree (80%) or Dark Oak variant (20%) at (2, +1..+5, 6)
        val isDarkOak = rng.nextFloat() < 0.20f
        val logId = if (isDarkOak) BlockId.DARK_OAK_LOG else BlockId.MANGROVE_LOG
        val leavesId = if (isDarkOak) BlockId.DARK_OAK_LEAVES else BlockId.MANGROVE_LEAVES

        // Crooked trunk + root knee
        put(1, 1, 6, logId)
        put(2, 1, 6, logId)
        put(2, 2, 6, logId)
        put(2, 3, 5, logId)
        put(2, 4, 5, logId)
        for (dx in -2..2) for (dz in -2..2) {
            val d = abs(dx) + abs(dz)
            if (d <= 3 && !(dx == 0 && dz == 0)) put(2 + dx, 4, 5 + dz, leavesId)
            if (d <= 2) put(2 + dx, 5, 5 + dz, leavesId)
        }

        // Animal synergy: Frog
        animals.add(AnimalKind.FROG to worldPoint(0, 1, 3))
    }

    // -------------------------------------------------------------------------
    // 5. Jungle Canopy (11x13x11, +8 / -4, center z = 5)
    // -------------------------------------------------------------------------
    private fun generateJungleCanopy(
        rng: Random,
        put: (Int, Int, Int, Byte) -> Unit,
        worldPoint: (Int, Int, Int) -> Triple<Float, Float, Float>,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
    ) {
        // Y = -4: 1x1 Stone tip
        put(0, -4, 5, BlockId.STONE)

        // Y = -3: 3x3 Stone & Andesite with Emerald Ore
        for (lx in -1..1) for (lz in 4..6) {
            val block = when {
                lx == 0 && lz == 5 -> BlockId.EMERALD_ORE
                (lx + lz) % 2 == 0 -> BlockId.ANDESITE
                else -> BlockId.STONE
            }
            put(lx, -3, lz, block)
        }

        // Y = -2: 7x7 Stone & Andesite stepped deck (rounded corners) with 2 Copper Ore & optional 2nd Emerald Ore
        for (lx in -3..3) for (lz in 2..8) {
            if (abs(lx) == 3 && (lz == 2 || lz == 8)) continue
            val block = when {
                (lx == -2 && lz == 4) || (lx == 2 && lz == 6) -> BlockId.COPPER_ORE
                lx == 1 && lz == 7 && rng.nextBoolean() -> BlockId.EMERALD_ORE
                (lx + lz) % 2 == 0 -> BlockId.ANDESITE
                else -> BlockId.STONE
            }
            put(lx, -2, lz, block)
        }

        // Y = -1: 9x9 Dirt & Stone base supporting sunken 1x2 spring at (-2, -1, 4..5)
        for (lx in -4..4) for (lz in 1..9) {
            val block = when {
                lx == -2 && lz in 4..5 -> BlockId.WATER
                lx in -3..-1 && lz in 3..6 -> BlockId.STONE
                else -> BlockId.DIRT
            }
            put(lx, -1, lz, block)
        }

        // Y = 0: Walkable Grass, Moss Block, Podzol rimming the sunken 1x2 spring
        for (lx in -5..5) for (lz in 0..10) {
            if (abs(lx) == 5 && (lz == 0 || lz == 10)) continue
            val block = when {
                lx == -2 && lz in 4..5 -> BlockId.AIR // open top of jungle spring
                lx == 0 && lz in 0..2 -> BlockId.PODZOL
                lx in 1..4 && lz in 5..8 -> BlockId.PODZOL
                (lx + lz) % 3 == 0 -> BlockId.MOSS
                else -> BlockId.GRASS
            }
            put(lx, 0, lz, block)
        }

        // Y = +1..+6: 2-3 Melon blocks, Bamboo cluster (+1..+6), Moss Carpet, Fern, Short Grass, Poppy, Dandelion
        put(-4, 1, 6, BlockId.MELON)
        put(-3, 1, 7, BlockId.MELON)
        if (rng.nextFloat() < 0.7f) put(-1, 1, 8, BlockId.MELON)

        // Bamboo stalks rising +4..+6
        for (ly in 1..6) put(-3, ly, 2, BlockId.BAMBOO)
        for (ly in 1..5) put(-4, ly, 3, BlockId.BAMBOO)
        for (ly in 1..4) put(-2, ly, 2, BlockId.BAMBOO)

        // Surface flora & moss carpet
        put(-1, 1, 3, BlockId.MOSS_CARPET)
        put(1, 1, 4, BlockId.MOSS_CARPET)
        put(0, 1, 8, BlockId.FERN)
        put(-4, 1, 8, BlockId.FERN)
        put(3, 1, 2, BlockId.SHORT_GRASS)
        put(4, 1, 4, BlockId.POPPY)
        put(2, 1, 3, BlockId.DANDELION)

        // Y = +1..+8: Towering Jungle Log (+1..+7) & broad Jungle Leaves canopy (+5..+8) at (2, y, 7)
        val tx = 2
        val tz = 7
        for (ly in 1..7) put(tx, ly, tz, BlockId.JUNGLE_LOG)
        for (dx in -3..3) for (dz in -3..3) {
            val d = abs(dx) + abs(dz)
            if (d <= 4 && !(dx == 0 && dz == 0)) put(tx + dx, 6, tz + dz, BlockId.JUNGLE_LEAVES)
            if (d <= 3 && !(dx == 0 && dz == 0)) put(tx + dx, 7, tz + dz, BlockId.JUNGLE_LEAVES)
            if (d <= 2) put(tx + dx, 8, tz + dz, BlockId.JUNGLE_LEAVES)
        }

        // Animal synergy: Parrot & Panda
        animals.add(AnimalKind.PANDA to worldPoint(-1, 1, 3))
        animals.add(AnimalKind.PARROT to worldPoint(3, 1, 4))
    }

    // -------------------------------------------------------------------------
    // 6. Ocean Reef (11x10x11, +3 / -6, center z = 5)
    // -------------------------------------------------------------------------
    private fun generateOceanReef(
        rng: Random,
        put: (Int, Int, Int, Byte) -> Unit,
        worldPoint: (Int, Int, Int) -> Triple<Float, Float, Float>,
        animals: MutableList<Pair<AnimalKind, Triple<Float, Float, Float>>>,
    ) {
        // Y = -6: 1x1 Deepslate keel tip
        put(0, -6, 5, BlockId.DEEPSLATE)

        // Y = -5: 3x3 Deepslate hull with Deepslate Gold & Deepslate Lapis Ore
        for (lx in -1..1) for (lz in 4..6) {
            val block = when {
                lx == 0 && lz == 5 -> BlockId.DEEPSLATE_GOLD_ORE
                lx == -1 && lz == 5 -> BlockId.DEEPSLATE_LAPIS_ORE
                else -> BlockId.DEEPSLATE
            }
            put(lx, -5, lz, block)
        }

        // Y = -4: 7x7 Seafloor basin + 9x9 Stone/Diorite/Prismarine outer wall holding lagoon water,
        // with Sand, Gravel, Clay, Coral, Dead Coral on seafloor and Lapis/Gold Ore in Stone stratum
        for (lx in -4..4) for (lz in 1..9) {
            val inLagoon = lx in -3..3 && lz in 2..8
            val block = if (inLagoon) {
                when {
                    (lx == -2 && lz == 4) || (lx == 2 && lz == 6) -> BlockId.CORAL
                    (lx == 1 && lz == 3) -> BlockId.DEAD_CORAL
                    (lx + lz) % 3 == 0 -> BlockId.GRAVEL
                    (lx + lz) % 3 == 1 -> BlockId.CLAY
                    else -> BlockId.SAND
                }
            } else {
                when {
                    lx == -4 && lz == 5 -> BlockId.LAPIS_ORE
                    lx == 4 && lz == 5 -> BlockId.GOLD_ORE
                    (lx + lz) % 2 == 0 -> BlockId.DIORITE
                    else -> BlockId.STONE
                }
            }
            put(lx, -4, lz, block)
        }

        // Y = -3..-1: 7x7 Lagoon filled with Water, submerged Seagrass & tall Kelp (-3..-1),
        // surrounded by a solid 9x9 Prismarine/Calcite/Diorite wall (abs(lx)==4 || lz==1 || lz==9)
        // plus outermost 11x11 support at Y = -1 so no Sand at Y = 0 ever drops into void.
        for (ly in -3..-1) {
            val range = if (ly == -1) -5..5 else -4..4
            val zMin = if (ly == -1) 0 else 1
            val zMax = if (ly == -1) 10 else 9
            for (lx in range) for (lz in zMin..zMax) {
                if (abs(lx) == 5 && (lz == 0 || lz == 10)) continue
                val inLagoon = lx in -3..3 && lz in 2..8
                if (inLagoon) {
                    val isKelpA = lx == -1 && lz == 6 && ly in -3..-1
                    val isKelpB = lx == 2 && lz == 4 && ly in -3..-1
                    val isKelpC = lx == 0 && lz == 3 && ly in -3..-2
                    val isSeagrass = ly == -3 && ((lx == -2 && lz == 3) || (lx == 1 && lz == 7) || (lx == 3 && lz == 5))
                    val block = when {
                        isKelpA || isKelpB || isKelpC -> BlockId.KELP
                        isSeagrass -> BlockId.SEAGRASS
                        else -> BlockId.WATER
                    }
                    put(lx, ly, lz, block)
                } else {
                    val block = when {
                        (lx + lz + ly) % 3 == 0 -> BlockId.CALCITE
                        (lx + lz) % 2 == 0 -> BlockId.PRISMARINE
                        else -> BlockId.DIORITE
                    }
                    put(lx, ly, lz, block)
                }
            }
        }

        // Y = 0: 2-block-thick 11x11 outer atoll ring of Prismarine, Sand (supported by Y=-1 rim), & Calcite
        // Bridge entry (0, 0, 0..1) is solid Prismarine & Calcite
        for (lx in -5..5) for (lz in 0..10) {
            if (abs(lx) == 5 && (lz == 0 || lz == 10)) continue
            val inLagoon = lx in -3..3 && lz in 2..8
            if (inLagoon) {
                // Kelp tips peeking into Y = 0 on one lagoon stalk, Coral reef spire base
                val block = if (lx == -1 && lz == 6) BlockId.KELP else BlockId.AIR
                put(lx, 0, lz, block)
            } else {
                val block = when {
                    lx == 0 && lz in 0..1 -> BlockId.PRISMARINE
                    (lx == -1 || lx == 1) && lz == 0 -> BlockId.CALCITE
                    (lx + lz) % 4 == 0 -> BlockId.CALCITE
                    (lx + lz) % 2 == 0 -> BlockId.SAND
                    else -> BlockId.PRISMARINE
                }
                put(lx, 0, lz, block)
            }
        }

        // Y = +1..+3: Coral & Dead Coral reef tips (+1..+2) + Prismarine arch/cairn (+1..+3) on far rim (lz = 9..10)
        put(-4, 1, 4, BlockId.CORAL)
        put(-4, 2, 4, BlockId.CORAL)
        put(4, 1, 3, BlockId.DEAD_CORAL)
        put(4, 1, 7, BlockId.CORAL)

        // Prismarine far rim arch
        put(-1, 1, 9, BlockId.PRISMARINE)
        put(-1, 2, 9, BlockId.PRISMARINE)
        put(1, 1, 9, BlockId.PRISMARINE)
        put(1, 2, 9, BlockId.PRISMARINE)
        put(-1, 3, 9, BlockId.PRISMARINE)
        put(0, 3, 9, BlockId.CALCITE)
        put(1, 3, 9, BlockId.PRISMARINE)

        // Animal synergy: Aquatic Dolphin inside central lagoon
        animals.add(AnimalKind.DOLPHIN to worldPoint(0, -1, 5))
    }
}
