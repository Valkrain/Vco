package com.example.game.core

import kotlin.math.roundToInt

/** Quality rating tier for resting/sleeping based on bedding, warmth, darkness, and ambient noise. */
enum class SleepQualityTier(
    val label: String,
    val accentHex: Long,
    val recoveryMultiplier: Float,
    val moraleBonus: Int,
) {
    POOR("Poor", 0xFFFB7185, 0.68f, -6),
    FAIR("Fair", 0xFFF59E0B, 0.90f, 4),
    GOOD("Good", 0xFF38BDF8, 1.12f, 12),
    RESTFUL("Restful", 0xFF34D399, 1.32f, 20),
}

/** Deterministic sleep environment score used by both the Medical UI and `handleRestOrSleep`. */
data class SleepEnvironmentScore(
    val score: Int = 70,
    val tier: SleepQualityTier = SleepQualityTier.GOOD,
    val warmthFactor: Float = 0.75f,
    val darknessFactor: Float = 0.75f,
    val beddingFactor: Float = 0.50f,
    val noisePenalty: Int = 0,
    val earplugsBuffered: Boolean = false,
    val interruptedByNoise: Boolean = false,
    val summary: String = "",
)

object CddaSleepQualityEvaluator {
    const val INTERRUPT_NOISE_THRESHOLD_DB = 54f
    const val BUFFERED_NOISE_THRESHOLD_DB = 76f

    /**
     * Evaluates rest quality (0..100) from bedding, warmth comfort, darkness, and nearby noise.
     * Wearing **Earplugs** shields moderate noise penalties and prevents abrupt wake-ups.
     */
    fun evaluate(
        onCot: Boolean,
        sheltered: Boolean,
        nearHeatSource: Boolean,
        ambientTempC: Float,
        lightLevel: Float,
        nearbyNoiseDb: Float,
        earplugsActive: Boolean,
    ): SleepEnvironmentScore {
        val bedding = when {
            onCot && sheltered -> 1.0f
            onCot -> 0.80f
            sheltered -> 0.52f
            else -> 0.22f
        }
        val effectiveTemp = if (nearHeatSource) ambientTempC + 10f else ambientTempC
        val warmth = when {
            effectiveTemp in 14f..25f -> 1.0f
            effectiveTemp in 8f..14f || effectiveTemp in 25f..30f -> 0.72f
            effectiveTemp in 2f..8f || effectiveTemp in 30f..35f -> 0.42f
            else -> 0.18f
        }
        val clampedLight = lightLevel.coerceIn(0f, 1f)
        val darkness = when {
            clampedLight <= 0.22f -> 1.0f
            clampedLight <= 0.48f -> 0.75f
            clampedLight <= 0.72f -> 0.46f
            else -> 0.25f
        }

        val rawNoisePenalty = when {
            nearbyNoiseDb >= 70f -> 38
            nearbyNoiseDb >= 50f -> 26
            nearbyNoiseDb >= 32f -> 14
            nearbyNoiseDb >= 18f -> 6
            else -> 0
        }
        val noisePenalty = if (earplugsActive) {
            (rawNoisePenalty * 0.20f).roundToInt()
        } else {
            rawNoisePenalty
        }
        val buffered = earplugsActive && rawNoisePenalty > 0
        val interrupted = if (earplugsActive) {
            nearbyNoiseDb >= BUFFERED_NOISE_THRESHOLD_DB
        } else {
            nearbyNoiseDb >= INTERRUPT_NOISE_THRESHOLD_DB
        }

        val baseScore = (bedding * 35f + warmth * 35f + darkness * 30f).roundToInt()
        val score = (baseScore - noisePenalty).coerceIn(10, 100)
        val tier = when {
            score >= 82 -> SleepQualityTier.RESTFUL
            score >= 62 -> SleepQualityTier.GOOD
            score >= 42 -> SleepQualityTier.FAIR
            else -> SleepQualityTier.POOR
        }

        val notes = ArrayList<String>(4)
        notes += if (onCot) "cot" else if (sheltered) "floor" else "exposed"
        notes += when {
            warmth >= 0.9f -> "warm"
            effectiveTemp < 8f -> "cold"
            effectiveTemp > 30f -> "hot"
            else -> "mild"
        }
        notes += if (darkness >= 0.7f) "dark" else "bright"
        if (buffered) notes += "earplugs"
        else if (noisePenalty >= 14) notes += "loud"

        return SleepEnvironmentScore(
            score = score,
            tier = tier,
            warmthFactor = warmth,
            darknessFactor = darkness,
            beddingFactor = bedding,
            noisePenalty = noisePenalty,
            earplugsBuffered = buffered,
            interruptedByNoise = interrupted,
            summary = notes.joinToString(" · "),
        )
    }
}
