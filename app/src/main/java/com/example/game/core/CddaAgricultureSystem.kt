package com.example.game.core

import kotlin.math.roundToInt

/** How well a crop matches the current CDDA season. */
enum class CropSeasonFit(
    val label: String,
    val growthMult: Float,
    val accentHex: Long,
) {
    OPTIMAL("In Season", 1.0f, 0xFF34D399),
    MARGINAL("Slow Season", 0.45f, 0xFFF59E0B),
    OFF_SEASON("Off Season", 0.0f, 0xFFEF4444),
}

/** Expanded Wave 2B farmable crop variants overlaid onto existing farmland/crop tiles. */
enum class CropVariant(
    val label: String,
    val seedItemId: Int,
    val harvestItemId: Int,
    val baseYield: Int,
    val optimalSeasons: Set<CddaSeason>,
    val marginalSeasons: Set<CddaSeason>,
    val minSafeTempC: Float,
    val waterDrainPerSec: Float,
) {
    WHEAT("Wheat", ItemId.WHEAT_SEEDS, ItemId.WHEAT, 2, setOf(CddaSeason.SPRING, CddaSeason.AUTUMN), setOf(CddaSeason.SUMMER), -1f, 0.65f),
    MELON("Melon", ItemId.RANDOM_SEED_BAG, ItemId.MELON_SLICE, 2, setOf(CddaSeason.SUMMER), setOf(CddaSeason.SPRING), 4f, 0.95f),
    PUMPKIN("Pumpkin", ItemId.RANDOM_SEED_BAG, BlockId.PUMPKIN.toInt() and 0xFF, 1, setOf(CddaSeason.SUMMER, CddaSeason.AUTUMN), setOf(CddaSeason.SPRING), 2f, 0.80f),
    CORN("Corn", ItemId.CORN_SEEDS, ItemId.CORN_COB, 3, setOf(CddaSeason.SUMMER, CddaSeason.AUTUMN), setOf(CddaSeason.SPRING), 3f, 0.82f),
    POTATO("Potato", ItemId.SEED_POTATO, ItemId.POTATO, 3, setOf(CddaSeason.SPRING, CddaSeason.AUTUMN), setOf(CddaSeason.SUMMER), -2f, 0.62f),
    TOMATO("Tomato", ItemId.TOMATO_SEEDS, ItemId.TOMATO, 3, setOf(CddaSeason.SPRING, CddaSeason.SUMMER), setOf(CddaSeason.AUTUMN), 3f, 0.90f),
    FLAX("Flax", ItemId.FLAX_SEEDS, ItemId.FLAX_FIBER, 3, setOf(CddaSeason.SPRING, CddaSeason.AUTUMN), setOf(CddaSeason.SUMMER), 0f, 0.58f),
    MEDICINAL_HERB("Medicinal Herb", ItemId.HERB_SEEDS, ItemId.WILD_HERBS, 3, setOf(CddaSeason.SPRING, CddaSeason.SUMMER, CddaSeason.AUTUMN), emptySet(), 1f, 0.72f);

    fun toSpec(): CropSeasonSpec = CropSeasonSpec(
        cropLabel = label,
        optimalSeasons = optimalSeasons,
        marginalSeasons = marginalSeasons,
        minSafeTempC = minSafeTempC,
        waterDrainPerSec = waterDrainPerSec,
        seedItemId = seedItemId,
    )

    companion object {
        fun fromSeedItemId(itemId: Int): CropVariant? = entries.firstOrNull { it.seedItemId == itemId && it != MELON && it != PUMPKIN }
        fun fromOrdinalOrNull(ord: Int): CropVariant? = entries.getOrNull(ord)
    }
}

/** Seasonal growth, thermal tolerance, and water demand profile for a farmable crop. */
data class CropSeasonSpec(
    val cropLabel: String,
    val optimalSeasons: Set<CddaSeason>,
    val marginalSeasons: Set<CddaSeason>,
    val minSafeTempC: Float,
    val waterDrainPerSec: Float,
    val seedItemId: Int,
)

data class CropPlotState(
    var moisture: Float = 65f,
    var frostDamage: Float = 0f,
    var fertilityTier: Int = 0, // 0..3 (boosted by compost/niter fertilizer)
    var cropVariant: CropVariant? = null,
) {
    val isDry: Boolean get() = moisture < 25f
    val isFrostStressed: Boolean get() = frostDamage > 1f
}

/** Compact HUD/context readout for a farmland or crop tile. */
data class CropInspectionSummary(
    val label: String,
    val seasonFit: CropSeasonFit,
    val moisturePercent: Int,
    val frostPercent: Int,
    val protectedFromFrost: Boolean,
    val fertilityTier: Int = 0,
    val x: Int = 0,
    val y: Int = 0,
    val z: Int = 0,
) {
    fun toPromptLabel(): String = buildString {
        append(label.uppercase())
        append(" · ")
        append(seasonFit.label)
        append(" · ")
        append(moisturePercent)
        append("% WET")
        if (fertilityTier > 0) {
            append(" · FERT T")
            append(fertilityTier)
        }
        if (frostPercent > 0) {
            append(" · FROST ")
            append(frostPercent)
            append('%')
        }
    }
}

/**
 * Season-gated, frost-sensitive, fertility-tiered, and moisture-driven agriculture rules for CDDA mode.
 * Persists compactly inside `;AGRI=` metadata (backward-compatible with legacy 5-field rows).
 */
class CddaAgricultureManager {
    companion object {
        const val MAX_MOISTURE = 100f
        const val MAX_FROST = 100f
        const val MAX_FERTILITY_TIER = 3
        const val WATER_CONTAINER_REFILL = 100f
        const val RAIN_REFILL_PER_SEC = 18f
        const val NEAR_WATER_MIN_MOISTURE = 85f
        const val BASE_DRY_DRAIN_PER_SEC = 0.55f
        const val HEATWAVE_DRAIN_MULT = 2.0f
        const val WARMTH_RADIUS = 5
        const val MAX_TRACKED_PLOTS = 512

        val WHEAT_SPEC = CropVariant.WHEAT.toSpec()
        val MELON_SPEC = CropVariant.MELON.toSpec()
        val PUMPKIN_SPEC = CropVariant.PUMPKIN.toSpec()

        fun specForBlock(blockId: Byte): CropSeasonSpec? = when (blockId) {
            BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2, BlockId.WHEAT_3 -> WHEAT_SPEC
            BlockId.MELON -> MELON_SPEC
            BlockId.PUMPKIN -> PUMPKIN_SPEC
            else -> null
        }

        fun isCropBlock(blockId: Byte): Boolean = specForBlock(blockId) != null

        fun seasonFit(spec: CropSeasonSpec, season: CddaSeason): CropSeasonFit = when {
            season in spec.optimalSeasons -> CropSeasonFit.OPTIMAL
            season in spec.marginalSeasons -> CropSeasonFit.MARGINAL
            else -> CropSeasonFit.OFF_SEASON
        }

        /** Growth speed multiplier from soil moisture [0..100]. */
        fun moistureGrowthMultiplier(moisture: Float): Float = when {
            moisture <= 1f -> 0f
            moisture < 25f -> 0.30f
            moisture < 65f -> 0.75f
            else -> 1.0f
        }

        /** Growth speed multiplier from soil fertility tier [0..3]. */
        fun fertilityGrowthMultiplier(tier: Int): Float = when (tier.coerceIn(0, MAX_FERTILITY_TIER)) {
            0 -> 1.0f
            1 -> 1.35f
            2 -> 1.75f
            else -> 2.20f
        }

        /** Harvest bonus count granted by soil fertility tier [0..3]. */
        fun fertilityYieldBonus(tier: Int): Int = tier.coerceIn(0, MAX_FERTILITY_TIER)

        /** Number of row tiles tilled in a single swing by tool item ID (Steel Plow tills 3-tile strips). */
        fun tillStripCountForTool(itemId: Int): Int = when (itemId) {
            ItemId.STEEL_PLOW -> 3
            ItemId.DIGGING_STICK -> 1
            else -> 1
        }

        /**
         * Updates moisture & frost damage for a single tick and returns true if the crop withered
         * from cumulative frost damage (>= 100%).
         */
        fun stepPlot(
            plot: CropPlotState,
            spec: CropSeasonSpec?,
            dt: Float,
            ambientTempC: Float,
            isRaining: Boolean,
            nearWater: Boolean,
            isSheltered: Boolean,
            nearHeatSource: Boolean,
            isHeatwave: Boolean,
        ): Boolean {
            if (dt <= 0f) return false

            val effectiveSpec = plot.cropVariant?.toSpec() ?: spec
            val drainBase = effectiveSpec?.waterDrainPerSec ?: BASE_DRY_DRAIN_PER_SEC
            val drainMult = if (isHeatwave) HEATWAVE_DRAIN_MULT else 1.0f
            when {
                isRaining && !isSheltered -> plot.moisture = (plot.moisture + RAIN_REFILL_PER_SEC * dt).coerceAtMost(MAX_MOISTURE)
                nearWater -> plot.moisture = maxOf(plot.moisture, NEAR_WATER_MIN_MOISTURE)
                else -> plot.moisture = (plot.moisture - drainBase * drainMult * dt).coerceIn(0f, MAX_MOISTURE)
            }

            if (effectiveSpec == null) {
                plot.frostDamage = (plot.frostDamage - 8f * dt).coerceAtLeast(0f)
                return false
            }
            val protected = isSheltered || nearHeatSource
            val belowSafe = effectiveSpec.minSafeTempC - ambientTempC
            if (belowSafe > 0f && !protected) {
                val rate = (1.5f + belowSafe * 0.55f).coerceIn(1.5f, 7.5f)
                plot.frostDamage = (plot.frostDamage + rate * dt).coerceAtMost(MAX_FROST)
                return plot.frostDamage >= MAX_FROST
            } else {
                plot.frostDamage = (plot.frostDamage - (if (nearHeatSource) 10f else 4f) * dt).coerceAtLeast(0f)
                return false
            }
        }
    }

    private val plots = LinkedHashMap<ContainerCoord, CropPlotState>()

    fun getOrCreate(x: Int, y: Int, z: Int, defaultMoisture: Float = 65f): CropPlotState {
        val c = ContainerCoord(x, y, z)
        return plots.getOrPut(c) {
            if (plots.size >= MAX_TRACKED_PLOTS) {
                val oldest = plots.entries.firstOrNull()?.key
                if (oldest != null) plots.remove(oldest)
            }
            CropPlotState(moisture = defaultMoisture.coerceIn(0f, MAX_MOISTURE))
        }
    }

    fun get(x: Int, y: Int, z: Int): CropPlotState? = plots[ContainerCoord(x, y, z)]

    fun waterPlot(x: Int, y: Int, z: Int): CropPlotState {
        val p = getOrCreate(x, y, z)
        p.moisture = WATER_CONTAINER_REFILL
        return p
    }

    /** Applies compost (+1) or niter (+2) fertilizer to raise soil fertility up to tier 3. */
    fun applyFertilizer(x: Int, y: Int, z: Int, tierBoost: Int): CropPlotState? {
        if (tierBoost <= 0) return null
        val p = getOrCreate(x, y, z)
        if (p.fertilityTier >= MAX_FERTILITY_TIER) return null
        p.fertilityTier = (p.fertilityTier + tierBoost).coerceAtMost(MAX_FERTILITY_TIER)
        return p
    }

    fun setCropVariant(x: Int, y: Int, z: Int, variant: CropVariant): CropPlotState {
        val p = getOrCreate(x, y, z)
        p.cropVariant = variant
        return p
    }

    fun removePlot(x: Int, y: Int, z: Int) {
        plots.remove(ContainerCoord(x, y, z))
    }

    fun clear() = plots.clear()

    fun allEntries(): Set<Map.Entry<ContainerCoord, CropPlotState>> = plots.entries

    fun serialize(): String = plots.entries.joinToString(",") { (c, s) ->
        val varOrd = s.cropVariant?.ordinal ?: -1
        "${c.x}:${c.y}:${c.z}:${s.moisture.roundToInt()}:${s.frostDamage.roundToInt()}:${s.fertilityTier}:$varOrd"
    }

    fun deserialize(encoded: String?) {
        plots.clear()
        if (encoded.isNullOrBlank()) return
        for (entry in encoded.split(',')) {
            val t = entry.split(':')
            if (t.size < 5) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val m = (t[3].toIntOrNull() ?: 65).toFloat().coerceIn(0f, MAX_MOISTURE)
            val f = (t[4].toIntOrNull() ?: 0).toFloat().coerceIn(0f, MAX_FROST)
            val fert = t.getOrNull(5)?.toIntOrNull()?.coerceIn(0, MAX_FERTILITY_TIER) ?: 0
            val varOrd = t.getOrNull(6)?.toIntOrNull() ?: -1
            val variant = if (varOrd >= 0) CropVariant.fromOrdinalOrNull(varOrd) else null
            plots[ContainerCoord(x, y, z)] = CropPlotState(m, f, fert, variant)
        }
    }
}
