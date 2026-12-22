package com.example.game.core

import kotlin.random.Random

/**
 * Dimensions of a rolled procedural biome island.
 * - [width]: lateral span (always odd so the anchor edge stays centered).
 * - [depth]: forward span away from the player (`lz in 0 until depth`).
 * - [heightAbove]: vertical clearance above `edgeY`.
 * - [depthBelow]: vertical keel depth below `edgeY`.
 */
data class BiomeFootprint(
    val width: Int,
    val depth: Int,
    val heightAbove: Int,
    val depthBelow: Int,
) {
    init {
        require(width >= 5 && width % 2 == 1) { "BiomeFootprint width must be odd >= 5 (got $width)" }
        require(depth >= 5) { "BiomeFootprint depth must be >= 5 (got $depth)" }
        require(heightAbove >= 3) { "BiomeFootprint heightAbove must be >= 3 (got $heightAbove)" }
        require(depthBelow >= 3) { "BiomeFootprint depthBelow must be >= 3 (got $depthBelow)" }
    }

    val halfWidth: Int get() = (width - 1) / 2
    val totalHeight: Int get() = heightAbove + depthBelow + 1
}

/**
 * Eighteen curated sub-themes (three per Overworld [BiomeKind]) that steer terrain relief,
 * material ratios, water geometry, vegetation density, and subsurface richness.
 */
enum class BiomeSubTheme(
    val kind: BiomeKind,
    val displayName: String,
    val maxSurfaceHill: Int,
    val oreRichnessBias: Float,
    val treeDensityBias: Float,
    val floraDensityBias: Float,
    val waterBias: Float,
) {
    // 1. Plains Meadow
    PLAINS_PASTURE_HOMESTEAD(
        kind = BiomeKind.PLAINS_MEADOW,
        displayName = "Pasture Homestead",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.0f,
        treeDensityBias = 1.0f,
        floraDensityBias = 1.0f,
        waterBias = 1.0f,
    ),
    PLAINS_BLOSSOM_GROVE(
        kind = BiomeKind.PLAINS_MEADOW,
        displayName = "Blossom Grove",
        maxSurfaceHill = 1,
        oreRichnessBias = 0.85f,
        treeDensityBias = 1.45f,
        floraDensityBias = 1.5f,
        waterBias = 0.7f,
    ),
    PLAINS_ROCKY_KNOLL(
        kind = BiomeKind.PLAINS_MEADOW,
        displayName = "Rocky Knoll",
        maxSurfaceHill = 2,
        oreRichnessBias = 1.55f,
        treeDensityBias = 0.65f,
        floraDensityBias = 0.75f,
        waterBias = 0.55f,
    ),

    // 2. Desert Oasis
    DESERT_PALM_OASIS(
        kind = BiomeKind.DESERT_OASIS,
        displayName = "Palm Spring Oasis",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.0f,
        treeDensityBias = 1.0f,
        floraDensityBias = 1.3f,
        waterBias = 1.25f,
    ),
    DESERT_RED_CANYON(
        kind = BiomeKind.DESERT_OASIS,
        displayName = "Red-Sand Canyon",
        maxSurfaceHill = 2,
        oreRichnessBias = 1.15f,
        treeDensityBias = 0.8f,
        floraDensityBias = 1.15f,
        waterBias = 0.45f,
    ),
    DESERT_SANDSTONE_BASIN(
        kind = BiomeKind.DESERT_OASIS,
        displayName = "Sandstone Basin",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.55f,
        treeDensityBias = 0.7f,
        floraDensityBias = 0.85f,
        waterBias = 0.85f,
    ),

    // 3. Snowy Taiga
    TAIGA_SPRUCE_DRIFT(
        kind = BiomeKind.SNOWY_TAIGA,
        displayName = "Spruce Drift",
        maxSurfaceHill = 2,
        oreRichnessBias = 1.0f,
        treeDensityBias = 1.3f,
        floraDensityBias = 1.2f,
        waterBias = 0.6f,
    ),
    TAIGA_FROZEN_GLACIER(
        kind = BiomeKind.SNOWY_TAIGA,
        displayName = "Frozen Glacier",
        maxSurfaceHill = 2,
        oreRichnessBias = 1.15f,
        treeDensityBias = 0.65f,
        floraDensityBias = 0.7f,
        waterBias = 1.4f,
    ),
    TAIGA_ALPINE_CRAG(
        kind = BiomeKind.SNOWY_TAIGA,
        displayName = "Alpine Pine Crag",
        maxSurfaceHill = 2,
        oreRichnessBias = 1.55f,
        treeDensityBias = 1.05f,
        floraDensityBias = 0.9f,
        waterBias = 0.5f,
    ),

    // 4. Swamp Bog
    SWAMP_TANGLED_MANGROVES(
        kind = BiomeKind.SWAMP_BOG,
        displayName = "Tangled Mangroves",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.0f,
        treeDensityBias = 1.35f,
        floraDensityBias = 1.15f,
        waterBias = 1.35f,
    ),
    SWAMP_FUNGAL_MIRE(
        kind = BiomeKind.SWAMP_BOG,
        displayName = "Fungal Mire",
        maxSurfaceHill = 1,
        oreRichnessBias = 0.95f,
        treeDensityBias = 0.9f,
        floraDensityBias = 1.55f,
        waterBias = 0.85f,
    ),
    SWAMP_CLAY_FEN(
        kind = BiomeKind.SWAMP_BOG,
        displayName = "Sunken Clay Fen",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.5f,
        treeDensityBias = 0.75f,
        floraDensityBias = 0.9f,
        waterBias = 1.15f,
    ),

    // 5. Jungle Canopy
    JUNGLE_EMERGENT_CANOPY(
        kind = BiomeKind.JUNGLE_CANOPY,
        displayName = "Emergent Canopy",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.0f,
        treeDensityBias = 1.4f,
        floraDensityBias = 1.25f,
        waterBias = 0.9f,
    ),
    JUNGLE_BAMBOO_THICKET(
        kind = BiomeKind.JUNGLE_CANOPY,
        displayName = "Bamboo Thicket",
        maxSurfaceHill = 1,
        oreRichnessBias = 0.95f,
        treeDensityBias = 0.75f,
        floraDensityBias = 1.55f,
        waterBias = 0.8f,
    ),
    JUNGLE_WATERFALL_BASIN(
        kind = BiomeKind.JUNGLE_CANOPY,
        displayName = "Waterfall Basin",
        maxSurfaceHill = 2,
        oreRichnessBias = 1.45f,
        treeDensityBias = 1.0f,
        floraDensityBias = 1.15f,
        waterBias = 1.4f,
    ),

    // 6. Ocean Reef
    OCEAN_CORAL_ATOLL(
        kind = BiomeKind.OCEAN_REEF,
        displayName = "Coral Atoll Lagoon",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.0f,
        treeDensityBias = 1.0f,
        floraDensityBias = 1.35f,
        waterBias = 1.25f,
    ),
    OCEAN_PRISMARINE_SHOAL(
        kind = BiomeKind.OCEAN_REEF,
        displayName = "Prismarine Shoal",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.15f,
        treeDensityBias = 1.0f,
        floraDensityBias = 1.15f,
        waterBias = 1.0f,
    ),
    OCEAN_DEEP_TRENCH(
        kind = BiomeKind.OCEAN_REEF,
        displayName = "Deep Trench Reef",
        maxSurfaceHill = 1,
        oreRichnessBias = 1.6f,
        treeDensityBias = 1.0f,
        floraDensityBias = 1.0f,
        waterBias = 1.4f,
    ),
    ;

    companion object {
        fun forKind(kind: BiomeKind): List<BiomeSubTheme> = entries.filter { it.kind == kind }
    }
}

/**
 * Stable rolled blueprint locked for a held biome seed until deployed so the live
 * 3D placement preview displays the exact rolled footprint without frame-to-frame flicker.
 */
data class PendingBiomeRoll(
    val kind: BiomeKind,
    val seed: Long,
    val footprint: BiomeFootprint,
    val subTheme: BiomeSubTheme,
    val hasRareLandmark: Boolean,
)

/**
 * Blueprint roller for footprints, sub-themes, and rare landmarks (~10% roll chance).
 */
object BiomeBlueprintRoller {
    const val RARE_LANDMARK_CHANCE = 0.10f

    private val standardFootprints: List<Pair<Int, Int>> = listOf(
        7 to 7,
        7 to 9,
        9 to 7,
        9 to 9,
        9 to 11,
        11 to 9,
        11 to 11,
    )

    private val standardWeights: FloatArray = floatArrayOf(
        0.13f, 0.14f, 0.14f, 0.25f, 0.13f, 0.13f, 0.08f,
    )

    private val grandFootprints: List<Pair<Int, Int>> = listOf(
        9 to 9,
        9 to 11,
        11 to 9,
        11 to 11,
        11 to 13,
        13 to 11,
    )

    private val grandWeights: FloatArray = floatArrayOf(
        0.14f, 0.18f, 0.18f, 0.26f, 0.12f, 0.12f,
    )

    fun defaultFootprintFor(kind: BiomeKind): BiomeFootprint = BiomeFootprint(
        width = kind.width,
        depth = kind.width,
        heightAbove = kind.heightAbove,
        depthBelow = kind.depthBelow,
    )

    fun roll(kind: BiomeKind, rng: Random = Random.Default): PendingBiomeRoll {
        val seed = rng.nextLong()
        return fromSeed(kind, seed)
    }

    fun fromSeed(
        kind: BiomeKind,
        seed: Long,
        footprintOverride: BiomeFootprint? = null,
        subThemeOverride: BiomeSubTheme? = null,
        rareLandmarkOverride: Boolean? = null,
    ): PendingBiomeRoll {
        val r = Random(seed)
        val themes = BiomeSubTheme.forKind(kind)
        val subTheme = subThemeOverride ?: themes[r.nextInt(themes.size)]

        val footprint = footprintOverride ?: run {
            val isGrand = kind == BiomeKind.JUNGLE_CANOPY || kind == BiomeKind.OCEAN_REEF
            val table = if (isGrand) grandFootprints else standardFootprints
            val weights = if (isGrand) grandWeights else standardWeights
            val (w, d) = pickWeightedPair(table, weights, r)

            val extraAbove = when {
                kind == BiomeKind.JUNGLE_CANOPY -> r.nextInt(0, 2)
                kind == BiomeKind.SNOWY_TAIGA -> r.nextInt(0, 2)
                subTheme.maxSurfaceHill >= 2 -> 1
                else -> r.nextInt(0, 2)
            }
            val extraBelow = when {
                subTheme == BiomeSubTheme.OCEAN_DEEP_TRENCH -> 1
                subTheme == BiomeSubTheme.TAIGA_FROZEN_GLACIER -> r.nextInt(0, 2)
                w >= 11 || d >= 11 -> r.nextInt(0, 2)
                w <= 7 && d <= 7 -> -1
                else -> r.nextInt(-1, 2)
            }
            val above = (kind.heightAbove + extraAbove).coerceIn(4, 10)
            val below = (kind.depthBelow + extraBelow).coerceIn(3, 7)
            BiomeFootprint(width = w, depth = d, heightAbove = above, depthBelow = below)
        }

        val canHostLandmark = footprint.width >= 9 || footprint.depth >= 9
        val hasRareLandmark = rareLandmarkOverride ?: (canHostLandmark && r.nextFloat() < RARE_LANDMARK_CHANCE)
        return PendingBiomeRoll(
            kind = kind,
            seed = seed,
            footprint = footprint,
            subTheme = subTheme,
            hasRareLandmark = hasRareLandmark,
        )
    }

    private fun pickWeightedPair(
        options: List<Pair<Int, Int>>,
        weights: FloatArray,
        rng: Random,
    ): Pair<Int, Int> {
        var total = 0f
        for (w in weights) total += w
        var roll = rng.nextFloat() * total
        for (i in options.indices) {
            roll -= weights[i]
            if (roll <= 0f) return options[i]
        }
        return options.last()
    }
}
