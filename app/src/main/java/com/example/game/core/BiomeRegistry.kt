package com.example.game.core

import com.example.R
import kotlin.math.abs
import kotlin.random.Random

enum class BiomeKind(
    val bitIndex: Int,
    val seedItemId: Int,
    val displayName: String,
    val subtitle: String,
    val width: Int,
    val heightAbove: Int,
    val depthBelow: Int,
    val sizeClass: String,
    val minPhase: Int,
    val baseWeight: Float,
    val accentHex: Long,
    val secondaryHex: Long,
    val animalSynergies: List<AnimalKind>,
) {
    PLAINS_MEADOW(
        bitIndex = 0,
        seedItemId = ItemId.BIOME_SEED_PLAINS,
        displayName = "Plains Meadow",
        subtitle = "Temperate farmland, timber, wildflowers, and livestock pasture",
        width = 9,
        heightAbove = 5,
        depthBelow = 4,
        sizeClass = "Standard",
        minPhase = 0,
        baseWeight = 1.0f,
        accentHex = 0xFF4ADE80,
        secondaryHex = 0xFF166534,
        animalSynergies = listOf(AnimalKind.COW, AnimalKind.SHEEP, AnimalKind.CHICKEN, AnimalKind.PIG),
    ),
    DESERT_OASIS(
        bitIndex = 1,
        seedItemId = ItemId.BIOME_SEED_DESERT,
        displayName = "Desert Oasis",
        subtitle = "Arid sand dunes surrounding a lush, contained oasis spring",
        width = 9,
        heightAbove = 4,
        depthBelow = 4,
        sizeClass = "Standard",
        minPhase = 0,
        baseWeight = 1.0f,
        accentHex = 0xFFFBBF24,
        secondaryHex = 0xFFB45309,
        animalSynergies = emptyList(),
    ),
    SNOWY_TAIGA(
        bitIndex = 2,
        seedItemId = ItemId.BIOME_SEED_TAIGA,
        displayName = "Snowy Taiga",
        subtitle = "Alpine snow drift, tall spruce canopy, mushrooms, and glacial ice",
        width = 9,
        heightAbove = 7,
        depthBelow = 4,
        sizeClass = "Standard",
        minPhase = 1,
        baseWeight = 0.75f,
        accentHex = 0xFF7DD3FC,
        secondaryHex = 0xFF0369A1,
        animalSynergies = listOf(AnimalKind.POLAR_BEAR),
    ),
    SWAMP_BOG(
        bitIndex = 3,
        seedItemId = ItemId.BIOME_SEED_SWAMP,
        displayName = "Swamp Bog",
        subtitle = "Muddy wetlands, mangrove roots, mushrooms, clay beds, and pools",
        width = 9,
        heightAbove = 5,
        depthBelow = 4,
        sizeClass = "Standard",
        minPhase = 2,
        baseWeight = 0.75f,
        accentHex = 0xFF34D399,
        secondaryHex = 0xFF3F6212,
        animalSynergies = listOf(AnimalKind.FROG),
    ),
    JUNGLE_CANOPY(
        bitIndex = 4,
        seedItemId = ItemId.BIOME_SEED_JUNGLE,
        displayName = "Jungle Canopy",
        subtitle = "Dense tropical canopy with bamboo, melons, mossy turf, and emerald veins",
        width = 11,
        heightAbove = 8,
        depthBelow = 4,
        sizeClass = "Grand",
        minPhase = 3,
        baseWeight = 0.50f,
        accentHex = 0xFF84CC16,
        secondaryHex = 0xFF14532D,
        animalSynergies = listOf(AnimalKind.PARROT, AnimalKind.PANDA),
    ),
    OCEAN_REEF(
        bitIndex = 5,
        seedItemId = ItemId.BIOME_SEED_OCEAN,
        displayName = "Ocean Reef",
        subtitle = "Deep marine atoll rimmed by prismarine, coral, kelp, and seagrass",
        width = 11,
        heightAbove = 3,
        depthBelow = 6,
        sizeClass = "Grand",
        minPhase = 3,
        baseWeight = 0.50f,
        accentHex = 0xFF2DD4BF,
        secondaryHex = 0xFF0F766E,
        animalSynergies = listOf(AnimalKind.DOLPHIN),
    ),
    ;

    val totalHeight: Int get() = heightAbove + depthBelow + 1
    val bitMask: Int get() = 1 shl bitIndex
}

data class BiomeRegion(
    val kind: BiomeKind,
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
    val minZ: Int,
    val maxZ: Int,
    val facingDx: Int,
    val facingDz: Int,
) {
    fun overlapsBuffered(
        otherMinX: Int,
        otherMaxX: Int,
        otherMinY: Int,
        otherMaxY: Int,
        otherMinZ: Int,
        otherMaxZ: Int,
        buffer: Int = 1,
    ): Boolean =
        minX - buffer <= otherMaxX && maxX + buffer >= otherMinX &&
            minY - buffer <= otherMaxY && maxY + buffer >= otherMinY &&
            minZ - buffer <= otherMaxZ && maxZ + buffer >= otherMinZ
}

data class BiomePreviewState(
    val kind: BiomeKind,
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
    val minZ: Int,
    val maxZ: Int,
    val facingDx: Int,
    val facingDz: Int,
    val edgeX: Int,
    val edgeY: Int,
    val edgeZ: Int,
    val isValid: Boolean,
    val blockReason: UiText?,
) {
    val blockReasonText: String get() = blockReason?.fallbackText().orEmpty()

    fun toRegion(): BiomeRegion = BiomeRegion(
        kind = kind,
        minX = minX,
        maxX = maxX,
        minY = minY,
        maxY = maxY,
        minZ = minZ,
        maxZ = maxZ,
        facingDx = facingDx,
        facingDz = facingDz,
    )
}

object BiomeRegistry {
    const val TOTAL_BIOMES = 6
    const val ALL_BIOMES_MASK = (1 shl TOTAL_BIOMES) - 1
    const val HARD_PITY_DUPLICATE_LIMIT = 3

    private val allowlists: Map<BiomeKind, Set<Byte>> = mapOf(
        BiomeKind.PLAINS_MEADOW to setOf(
            BlockId.AIR,
            BlockId.OAK_LOG, BlockId.OAK_LEAVES,
            BlockId.BIRCH_LOG, BlockId.BIRCH_LEAVES,
            BlockId.CHERRY_LOG, BlockId.CHERRY_LEAVES,
            BlockId.SHORT_GRASS, BlockId.POPPY, BlockId.DANDELION,
            BlockId.PUMPKIN, BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2, BlockId.WHEAT_3,
            BlockId.GRASS, BlockId.COARSE_DIRT, BlockId.FARMLAND, BlockId.FARMLAND_WET,
            BlockId.WATER, BlockId.DIRT, BlockId.STONE, BlockId.COBBLESTONE,
            BlockId.COAL_ORE, BlockId.IRON_ORE,
        ),
        BiomeKind.DESERT_OASIS to setOf(
            BlockId.AIR,
            BlockId.SAND, BlockId.RED_SAND, BlockId.SANDSTONE,
            BlockId.CACTUS, BlockId.SUGAR_CANE, BlockId.DEAD_CORAL,
            BlockId.GRASS, BlockId.MOSS, BlockId.WATER, BlockId.CLAY,
            BlockId.STONE, BlockId.COPPER_ORE, BlockId.GOLD_ORE,
        ),
        BiomeKind.SNOWY_TAIGA to setOf(
            BlockId.AIR,
            BlockId.SNOW, BlockId.SPRUCE_LOG, BlockId.SPRUCE_LEAVES,
            BlockId.FERN, BlockId.RED_MUSHROOM, BlockId.BROWN_MUSHROOM,
            BlockId.PODZOL, BlockId.COARSE_DIRT, BlockId.ICE,
            BlockId.DIRT, BlockId.STONE, BlockId.PACKED_ICE, BlockId.BLUE_ICE,
            BlockId.GRANITE, BlockId.ANDESITE,
            BlockId.IRON_ORE, BlockId.LAPIS_ORE,
        ),
        BiomeKind.SWAMP_BOG to setOf(
            BlockId.AIR,
            BlockId.MANGROVE_LOG, BlockId.MANGROVE_LEAVES,
            BlockId.DARK_OAK_LOG, BlockId.DARK_OAK_LEAVES,
            BlockId.MOSS_CARPET, BlockId.SHORT_GRASS, BlockId.FERN,
            BlockId.RED_MUSHROOM, BlockId.BROWN_MUSHROOM,
            BlockId.MUD, BlockId.MOSS, BlockId.GRASS, BlockId.MYCELIUM,
            BlockId.WATER, BlockId.SEAGRASS, BlockId.CLAY,
            BlockId.TUFF, BlockId.DEEPSLATE, BlockId.COBBLED_DEEPSLATE, BlockId.STONE,
            BlockId.COAL_ORE, BlockId.DEEPSLATE_COAL_ORE,
            BlockId.COPPER_ORE, BlockId.DEEPSLATE_COPPER_ORE,
        ),
        BiomeKind.JUNGLE_CANOPY to setOf(
            BlockId.AIR,
            BlockId.JUNGLE_LOG, BlockId.JUNGLE_LEAVES,
            BlockId.BAMBOO, BlockId.MELON, BlockId.MOSS_CARPET,
            BlockId.FERN, BlockId.SHORT_GRASS, BlockId.POPPY, BlockId.DANDELION,
            BlockId.GRASS, BlockId.MOSS, BlockId.PODZOL,
            BlockId.WATER, BlockId.DIRT, BlockId.STONE, BlockId.ANDESITE,
            BlockId.COPPER_ORE, BlockId.EMERALD_ORE,
        ),
        BiomeKind.OCEAN_REEF to setOf(
            BlockId.AIR,
            BlockId.CORAL, BlockId.DEAD_CORAL, BlockId.PRISMARINE,
            BlockId.SAND, BlockId.CALCITE, BlockId.WATER,
            BlockId.GRAVEL, BlockId.CLAY, BlockId.SEAGRASS, BlockId.KELP,
            BlockId.DIORITE, BlockId.STONE, BlockId.DEEPSLATE,
            BlockId.LAPIS_ORE, BlockId.DEEPSLATE_LAPIS_ORE,
            BlockId.GOLD_ORE, BlockId.DEEPSLATE_GOLD_ORE,
        ),
    )

    fun allowedBlocksFor(kind: BiomeKind): Set<Byte> = allowlists.getValue(kind)

    fun biomeForSeedItem(itemId: Int): BiomeKind? =
        BiomeKind.entries.firstOrNull { it.seedItemId == itemId }

    fun fromOrdinalOrNull(ordinal: Int): BiomeKind? =
        BiomeKind.entries.getOrNull(ordinal)

    fun isDiscovered(mask: Int, kind: BiomeKind): Boolean = (mask and kind.bitMask) != 0

    fun markDiscovered(mask: Int, kind: BiomeKind): Int = (mask or kind.bitMask) and ALL_BIOMES_MASK

    fun discoveredCount(mask: Int): Int = Integer.bitCount(mask and ALL_BIOMES_MASK)

    fun eligibleBiomesForPhase(playerPhaseIndex: Int): List<BiomeKind> {
        val cap = playerPhaseIndex.coerceAtLeast(0) + 1
        return BiomeKind.entries.filter { it.minPhase <= cap }
    }

    /**
     * Rolls 1 BiomeKind for a Random Seed Bag:
     * - Phase-gated to `minPhase <= playerPhaseIndex + 1`
     * - Undiscovered eligible biomes receive a 2.5x weight multiplier
     * - After 3 consecutive duplicate rolls of already-discovered biomes, guarantees an
     *   undiscovered eligible biome if any remain.
     *
     * Returns Pair(pickedBiome, updatedDuplicateStreak).
     */
    fun rollBiomeSeedFromBag(
        playerPhaseIndex: Int,
        discoveredMask: Int,
        duplicateStreak: Int,
        rng: Random = Random.Default,
    ): Pair<BiomeKind, Int> {
        val eligible = eligibleBiomesForPhase(playerPhaseIndex)
        val undiscovered = eligible.filter { !isDiscovered(discoveredMask, it) }

        if (duplicateStreak >= HARD_PITY_DUPLICATE_LIMIT && undiscovered.isNotEmpty()) {
            val forced = pickWeighted(undiscovered, discoveredMask, rng)
            return forced to 0
        }

        val picked = pickWeighted(eligible, discoveredMask, rng)
        val nextStreak = if (isDiscovered(discoveredMask, picked) && undiscovered.isNotEmpty()) {
            duplicateStreak + 1
        } else {
            0
        }
        return picked to nextStreak
    }

    private fun pickWeighted(
        pool: List<BiomeKind>,
        discoveredMask: Int,
        rng: Random,
    ): BiomeKind {
        var totalWeight = 0f
        for (b in pool) {
            val mult = if (!isDiscovered(discoveredMask, b)) 2.5f else 1.0f
            totalWeight += b.baseWeight * mult
        }
        var roll = rng.nextFloat() * totalWeight
        for (b in pool) {
            val mult = if (!isDiscovered(discoveredMask, b)) 2.5f else 1.0f
            roll -= b.baseWeight * mult
            if (roll <= 0f) return b
        }
        return pool.last()
    }

    /** Maps horizontal camera look vector onto the dominant cardinal axis `(dx, dz)`. */
    fun dominantCardinalFacing(lookX: Float, lookZ: Float): Pair<Int, Int> =
        if (abs(lookX) >= abs(lookZ)) {
            (if (lookX >= 0f) 1 else -1) to 0
        } else {
            0 to (if (lookZ >= 0f) 1 else -1)
        }

    /**
     * Rotates biome-local `(lx, lz)` coordinates onto world `(wx, wz)`:
     * - `lx in -half..half` (lateral right axis relative to facing)
     * - `lz in 0 until kind.width` (`lz == 0` sits directly on `(edgeX, edgeZ)` touching the bridge)
     */
    fun rotateLocalToWorld(
        kind: BiomeKind,
        lx: Int,
        lz: Int,
        bridgeX: Int,
        bridgeZ: Int,
        facingDx: Int,
        facingDz: Int,
    ): Pair<Int, Int> {
        val half = (kind.width - 1) / 2
        val edgeX = bridgeX + facingDx
        val edgeZ = bridgeZ + facingDz
        val cx = edgeX + facingDx * half
        val cz = edgeZ + facingDz * half
        return when {
            facingDx == 0 && facingDz == -1 -> (cx + lx) to (edgeZ - lz) // North (-Z), right is +X
            facingDx == 0 && facingDz == 1 -> (cx - lx) to (edgeZ + lz)  // South (+Z), right is -X
            facingDx == 1 && facingDz == 0 -> (edgeX + lz) to (cz + lx)  // East (+X), right is +Z
            else -> (edgeX - lz) to (cz - lx)                            // West (-X), right is -Z
        }
    }

    /**
     * Computes flush odd-grid bridge-snap AABB placement and returns Green/Red validity with reason.
     */
    fun computeBridgeSnapPreview(
        kind: BiomeKind,
        world: WorldGrid,
        bridgeX: Int,
        bridgeY: Int,
        bridgeZ: Int,
        facingDx: Int,
        facingDz: Int,
        existingRegions: List<BiomeRegion>,
    ): BiomePreviewState {
        val half = (kind.width - 1) / 2
        val edgeX = bridgeX + facingDx
        val edgeZ = bridgeZ + facingDz
        val cx = edgeX + facingDx * half
        val cz = edgeZ + facingDz * half

        val minX = cx - half
        val maxX = cx + half
        val minY = bridgeY - kind.depthBelow
        val maxY = bridgeY + kind.heightAbove
        val minZ = cz - half
        val maxZ = cz + half

        val reason: UiText? = when {
            !WorldGrid.inBounds(minX, minY, minZ) || !WorldGrid.inBounds(maxX, maxY, maxZ) ->
                UiText.Resource(R.string.preview_blocked_bounds, fallback = "Out of world bounds")

            WorldGrid.CORE_X in (minX - 1)..(maxX + 1) &&
                WorldGrid.CORE_Y in (minY - 1)..(maxY + 1) &&
                WorldGrid.CORE_Z in (minZ - 1)..(maxZ + 1) ->
                UiText.Resource(R.string.preview_blocked_core, fallback = "Too close to Void Core")

            existingRegions.any { it.overlapsBuffered(minX, maxX, minY, maxY, minZ, maxZ, buffer = 1) } ->
                UiText.Resource(R.string.preview_blocked_overlap, fallback = "Overlaps existing chunk")

            hasNonAirInside(world, minX, maxX, minY, maxY, minZ, maxZ) ->
                UiText.Resource(R.string.preview_blocked_terrain, fallback = "Blocked by terrain")

            else -> null
        }

        return BiomePreviewState(
            kind = kind,
            minX = minX,
            maxX = maxX,
            minY = minY,
            maxY = maxY,
            minZ = minZ,
            maxZ = maxZ,
            facingDx = facingDx,
            facingDz = facingDz,
            edgeX = edgeX,
            edgeY = bridgeY,
            edgeZ = edgeZ,
            isValid = reason == null,
            blockReason = reason,
        )
    }

    private fun hasNonAirInside(
        world: WorldGrid,
        minX: Int,
        maxX: Int,
        minY: Int,
        maxY: Int,
        minZ: Int,
        maxZ: Int,
    ): Boolean {
        for (y in minY..maxY) {
            for (z in minZ..maxZ) {
                for (x in minX..maxX) {
                    if (world.getBlock(x, y, z) != BlockId.AIR) return true
                }
            }
        }
        return false
    }
}
