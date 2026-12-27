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
) {
    fun toPromptLabel(): String = buildString {
        append(label.uppercase())
        append(" · ")
        append(seasonFit.label)
        append(" · ")
        append(moisturePercent)
        append("% WET")
        if (frostPercent > 0) {
            append(" · FROST ")
            append(frostPercent)
            append('%')
        }
    }
}

/**
 * Season-gated, frost-sensitive, and moisture-driven agriculture rules for CDDA mode.
 * Persists compactly inside `;AGRI=` metadata without altering the Room database schema.
 */
class CddaAgricultureManager {
    companion object {
        const val MAX_MOISTURE = 100f
        const val MAX_FROST = 100f
        const val WATER_CONTAINER_REFILL = 100f
        const val RAIN_REFILL_PER_SEC = 18f
        const val NEAR_WATER_MIN_MOISTURE = 85f
        const val BASE_DRY_DRAIN_PER_SEC = 0.55f
        const val HEATWAVE_DRAIN_MULT = 2.0f
        const val WARMTH_RADIUS = 5
        const val MAX_TRACKED_PLOTS = 512

        val WHEAT_SPEC = CropSeasonSpec(
            cropLabel = "Wheat",
            optimalSeasons = setOf(CddaSeason.SPRING, CddaSeason.AUTUMN),
            marginalSeasons = setOf(CddaSeason.SUMMER),
            minSafeTempC = -1f,
            waterDrainPerSec = 0.65f,
            seedItemId = ItemId.WHEAT_SEEDS,
        )
        val MELON_SPEC = CropSeasonSpec(
            cropLabel = "Melon",
            optimalSeasons = setOf(CddaSeason.SUMMER),
            marginalSeasons = setOf(CddaSeason.SPRING),
            minSafeTempC = 4f,
            waterDrainPerSec = 0.95f,
            seedItemId = ItemId.RANDOM_SEED_BAG,
        )
        val PUMPKIN_SPEC = CropSeasonSpec(
            cropLabel = "Pumpkin",
            optimalSeasons = setOf(CddaSeason.SUMMER, CddaSeason.AUTUMN),
            marginalSeasons = setOf(CddaSeason.SPRING),
            minSafeTempC = 2f,
            waterDrainPerSec = 0.80f,
            seedItemId = ItemId.RANDOM_SEED_BAG,
        )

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

            // Moisture update
            val drainBase = spec?.waterDrainPerSec ?: BASE_DRY_DRAIN_PER_SEC
            val drainMult = if (isHeatwave) HEATWAVE_DRAIN_MULT else 1.0f
            when {
                isRaining && !isSheltered -> plot.moisture = (plot.moisture + RAIN_REFILL_PER_SEC * dt).coerceAtMost(MAX_MOISTURE)
                nearWater -> plot.moisture = maxOf(plot.moisture, NEAR_WATER_MIN_MOISTURE)
                else -> plot.moisture = (plot.moisture - drainBase * drainMult * dt).coerceIn(0f, MAX_MOISTURE)
            }

            // Frost update
            if (spec == null) {
                plot.frostDamage = (plot.frostDamage - 8f * dt).coerceAtLeast(0f)
                return false
            }
            val protected = isSheltered || nearHeatSource
            val belowSafe = spec.minSafeTempC - ambientTempC
            if (belowSafe > 0f && !protected) {
                // +2.0/s just below freezing, scaling up to +7.5/s in deep winter snaps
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

    fun removePlot(x: Int, y: Int, z: Int) {
        plots.remove(ContainerCoord(x, y, z))
    }

    fun clear() = plots.clear()

    fun allEntries(): Set<Map.Entry<ContainerCoord, CropPlotState>> = plots.entries

    fun serialize(): String = plots.entries.joinToString(",") { (c, s) ->
        "${c.x}:${c.y}:${c.z}:${s.moisture.roundToInt()}:${s.frostDamage.roundToInt()}"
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
            plots[ContainerCoord(x, y, z)] = CropPlotState(m, f)
        }
    }
}
