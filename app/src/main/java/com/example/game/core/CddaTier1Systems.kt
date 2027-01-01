package com.example.game.core

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** Clinical blood-loss shock tiers driven by [CddaSurvivalState.bloodVolume] (0..100%). */
enum class BloodShockTier(
    val label: String,
    val shortLabel: String,
    val accentHex: Long,
    val speedPenalty: Int,
    val staminaRegenMult: Float,
    val isHazard: Boolean,
) {
    NOMINAL("Nominal", "OK", 0xFF34D399, 0, 1.0f, false),
    PALE("Pale", "PALE", 0xFFFACC15, 6, 0.88f, true),
    DIZZY("Dizzy", "DIZZY", 0xFFF59E0B, 16, 0.68f, true),
    CRITICAL_SHOCK("Critical Shock", "SHOCK", 0xFFFB7185, 30, 0.44f, true),
    COLLAPSE("Collapse", "COLLAPSE", 0xFFEF4444, 46, 0.22f, true);

    companion object {
        fun fromPercent(bloodPercent: Float): BloodShockTier = when {
            bloodPercent <= 20f -> COLLAPSE
            bloodPercent <= 40f -> CRITICAL_SHOCK
            bloodPercent <= 62f -> DIZZY
            bloodPercent <= 82f -> PALE
            else -> NOMINAL
        }
    }
}

/** Long-term aerobic endurance tier driven by [CddaSurvivalState.cardio] (0..100). */
enum class CardioTier(
    val label: String,
    val accentHex: Long,
    val staminaCapBonus: Float,
    val wearinessGainMult: Float,
    val staminaRegenMult: Float,
) {
    OUT_OF_SHAPE("Out of Shape", 0xFFFB7185, -14f, 1.28f, 0.84f),
    BASELINE("Baseline", 0xFF38BDF8, 0f, 1.00f, 1.00f),
    CONDITIONED("Conditioned", 0xFFA3E635, 16f, 0.80f, 1.15f),
    ATHLETE("Athlete", 0xFF34D399, 32f, 0.64f, 1.32f);

    companion object {
        fun fromValue(cardio: Float): CardioTier = when {
            cardio >= 80f -> ATHLETE
            cardio >= 60f -> CONDITIONED
            cardio >= 35f -> BASELINE
            else -> OUT_OF_SHAPE
        }
    }
}

/** UI row describing learned anatomical weakpoint knowledge for one zombie variant. */
data class WeakpointHudEntry(
    val variant: ZombieVariant,
    val progress: Float,
    val progressPercent: Int,
    val armorBypassPercent: Int,
    val critBonusPercent: Int,
    val mastered: Boolean,
)

/** Outcome of checking a melee or ranged strike against learned weakpoint mastery. */
data class WeakpointStrikeResult(
    val triggered: Boolean,
    val armorBypassFraction: Float = 0f,
    val damageMultiplier: Float = 1f,
    val label: String = "",
)

/**
 * Per-character anatomical weakpoint knowledge unlocked primarily via corpse dissection
 * and slowly honed through combat encounters against each zombie variant.
 */
class WeakpointKnowledgeState {
    private val progressByVariant = LinkedHashMap<ZombieVariant, Float>()

    fun clear() = progressByVariant.clear()

    fun progressFor(variant: ZombieVariant): Float = (progressByVariant[variant] ?: 0f).coerceIn(0f, 1f)

    fun recordDissection(variant: ZombieVariant, healthCareLevel: Int = 0): Float {
        val prev = progressFor(variant)
        val gain = (0.34f + healthCareLevel.coerceIn(0, 10) * 0.03f).coerceAtMost(0.65f)
        val next = (prev + gain).coerceIn(0f, 1f)
        progressByVariant[variant] = next
        return next
    }

    fun recordCombatHit(variant: ZombieVariant, isCrit: Boolean = false): Float {
        val prev = progressFor(variant)
        if (prev >= 1f) return 1f
        val gain = if (isCrit) 0.045f else 0.02f
        val next = (prev + gain).coerceIn(0f, 1f)
        progressByVariant[variant] = next
        return next
    }

    fun armorBypassFraction(variant: ZombieVariant): Float {
        val p = progressFor(variant)
        return if (p < 0.15f) 0f else (0.18f + p * 0.48f).coerceAtMost(0.66f)
    }

    fun critChanceBonus(variant: ZombieVariant): Float {
        val p = progressFor(variant)
        return if (p < 0.15f) 0f else (0.06f + p * 0.24f).coerceAtMost(0.30f)
    }

    fun rollWeakpointStrike(variant: ZombieVariant, rng: Random): WeakpointStrikeResult {
        val p = progressFor(variant)
        if (p < 0.15f) return WeakpointStrikeResult(triggered = false)
        val chance = (0.12f + p * 0.42f).coerceAtMost(0.54f)
        if (rng.nextFloat() >= chance) return WeakpointStrikeResult(triggered = false)
        val bypass = armorBypassFraction(variant)
        val dmgMult = 1.18f + p * 0.30f
        val label = if (p >= 0.99f) "Weakpoint Exploited (${variant.label})" else "Weakpoint Strike (${variant.label})"
        return WeakpointStrikeResult(
            triggered = true,
            armorBypassFraction = bypass,
            damageMultiplier = dmgMult,
            label = label,
        )
    }

    fun toHudEntries(): List<WeakpointHudEntry> =
        progressByVariant.entries
            .filter { it.value > 0.005f }
            .sortedByDescending { it.value }
            .map { (variant, raw) ->
                val p = raw.coerceIn(0f, 1f)
                WeakpointHudEntry(
                    variant = variant,
                    progress = p,
                    progressPercent = (p * 100f).roundToInt().coerceIn(0, 100),
                    armorBypassPercent = (armorBypassFraction(variant) * 100f).roundToInt(),
                    critBonusPercent = (critChanceBonus(variant) * 100f).roundToInt(),
                    mastered = p >= 0.99f,
                )
            }

    fun serialize(): String {
        if (progressByVariant.isEmpty()) return ""
        return progressByVariant.entries
            .filter { it.value > 0.005f }
            .joinToString(",") { (v, p) -> "${v.name}:${(p * 1000f).roundToInt()}" }
    }

    fun deserialize(raw: String?) {
        progressByVariant.clear()
        if (raw.isNullOrBlank()) return
        for (token in raw.split(',')) {
            val parts = token.split(':')
            if (parts.size < 2) continue
            val variant = ZombieVariant.entries.firstOrNull { it.name == parts[0] } ?: continue
            val p = ((parts[1].toIntOrNull() ?: 0) / 1000f).coerceIn(0f, 1f)
            if (p > 0.005f) progressByVariant[variant] = p
        }
    }
}

/** Snapshot of player scent trail & wind drift exposed in the existing Body/Medical Stealth card. */
data class ScentHudState(
    val intensityPercent: Int = 0,
    val label: String = "Faint",
    val windCardinal: String = "N",
    val windSpeedMps: Float = 0f,
    val maskingLabel: String = "",
    val trackingCount: Int = 0,
    val accentHex: Long = 0xFF34D399,
)

/**
 * Fixed-size sliding 32×32 local scent cloud centered around the player.
 * Emits body/exertion/blood/raw-meat scent, drifts downwind with weather wind,
 * diffuses naturally, and scrubs rapidly in rain or deep water.
 */
class CddaScentGrid(
    private val size: Int = 32,
) {
    private val half = size / 2
    private val grid = FloatArray(size * size)
    private val scratch = FloatArray(size * size)
    private var centerX = 0
    private var centerZ = 0
    private var initialized = false
    private var driftAccum = 0f
    private var emitAccum = 0f

    var lastPlayerEmission: Float = 20f
        private set
    var lastMaskingLabel: String = ""
        private set
    var lastWindCardinal: String = "N"
        private set
    var lastWindSpeedMps: Float = 0f
        private set
    var activeTrackers: Int = 0

    fun reset() {
        grid.fill(0f)
        scratch.fill(0f)
        initialized = false
        driftAccum = 0f
        emitAccum = 0f
        lastPlayerEmission = 20f
        lastMaskingLabel = ""
        activeTrackers = 0
    }

    private fun idx(lx: Int, lz: Int): Int = lz * size + lx

    private fun recenter(wx: Int, wz: Int) {
        if (!initialized) {
            centerX = wx
            centerZ = wz
            initialized = true
            return
        }
        val dx = wx - centerX
        val dz = wz - centerZ
        if (dx == 0 && dz == 0) return
        if (kotlin.math.abs(dx) >= size || kotlin.math.abs(dz) >= size) {
            grid.fill(0f)
            centerX = wx
            centerZ = wz
            return
        }
        scratch.fill(0f)
        for (lz in 0 until size) {
            val srcZ = lz + dz
            if (srcZ !in 0 until size) continue
            for (lx in 0 until size) {
                val srcX = lx + dx
                if (srcX !in 0 until size) continue
                scratch[idx(lx, lz)] = grid[idx(srcX, srcZ)]
            }
        }
        System.arraycopy(scratch, 0, grid, 0, grid.size)
        centerX = wx
        centerZ = wz
    }

    fun step(
        dt: Float,
        playerX: Float,
        playerZ: Float,
        isMoving: Boolean,
        isSprinting: Boolean,
        isInWater: Boolean,
        isRaining: Boolean,
        hasActiveBleed: Boolean,
        hasArterialBleed: Boolean,
        odorousFoodCount: Int,
        windAngleRad: Float,
        windSpeedMps: Float,
    ) {
        if (dt <= 0f) return
        val px = floor(playerX).toInt()
        val pz = floor(playerZ).toInt()
        recenter(px, pz)

        lastWindSpeedMps = windSpeedMps.coerceAtLeast(0f)
        lastWindCardinal = cardinalFromAngle(windAngleRad)

        val rawEmission = (22f +
            (if (isSprinting) 30f else if (isMoving) 10f else 0f) +
            (if (hasArterialBleed) 42f else if (hasActiveBleed) 20f else 0f) +
            (odorousFoodCount.coerceAtMost(6) * 4.5f)).coerceIn(8f, 100f)

        val maskingMult = when {
            isInWater -> 0.12f
            isRaining -> 0.45f
            else -> 1.0f
        }
        lastMaskingLabel = when {
            isInWater -> "Washed in Water"
            isRaining -> "Rain-Masked"
            hasArterialBleed -> "Heavy Blood Scent"
            hasActiveBleed -> "Blood Scent"
            else -> ""
        }
        val effectiveEmission = (rawEmission * maskingMult).coerceIn(0f, 100f)
        lastPlayerEmission = effectiveEmission

        emitAccum += dt
        if (emitAccum >= 0.25f) {
            emitAccum = 0f
            val cur = grid[idx(half, half)]
            grid[idx(half, half)] = (cur * 0.55f + effectiveEmission * 0.45f).coerceIn(0f, 100f)
        }

        // Diffusion, wind drift, and rain scrubbing at a steady ~2 Hz tick
        driftAccum += dt
        if (driftAccum < 0.50f) return
        val stepDt = driftAccum
        driftAccum = 0f

        val windX = cos(windAngleRad)
        val windZ = sin(windAngleRad)
        val driftStrength = (windSpeedMps / 12f).coerceIn(0.0f, 0.36f)
        val decay = when {
            isRaining -> (0.72f).coerceAtLeast(1f - stepDt * 0.55f)
            isInWater -> 0.80f
            else -> (1f - stepDt * 0.08f).coerceIn(0.70f, 0.98f)
        }

        // Determine upwind neighbor offset to pull scent downwind
        val upwindDx = when {
            windX > 0.35f -> -1
            windX < -0.35f -> 1
            else -> 0
        }
        val upwindDz = when {
            windZ > 0.35f -> -1
            windZ < -0.35f -> 1
            else -> 0
        }

        for (lz in 0 until size) {
            for (lx in 0 until size) {
                val c = grid[idx(lx, lz)]
                val n = if (lz > 0) grid[idx(lx, lz - 1)] else 0f
                val s = if (lz < size - 1) grid[idx(lx, lz + 1)] else 0f
                val w = if (lx > 0) grid[idx(lx - 1, lz)] else 0f
                val e = if (lx < size - 1) grid[idx(lx + 1, lz)] else 0f
                val diffused = c * 0.68f + (n + s + w + e) * 0.08f
                val ux = (lx + upwindDx).coerceIn(0, size - 1)
                val uz = (lz + upwindDz).coerceIn(0, size - 1)
                val drifted = diffused * (1f - driftStrength) + grid[idx(ux, uz)] * driftStrength
                val next = drifted * decay
                scratch[idx(lx, lz)] = if (next < 0.8f) 0f else next.coerceAtMost(100f)
            }
        }
        System.arraycopy(scratch, 0, grid, 0, grid.size)
    }

    fun sampleAt(wx: Float, wz: Float): Float {
        if (!initialized) return 0f
        val lx = floor(wx).toInt() - centerX + half
        val lz = floor(wz).toInt() - centerZ + half
        if (lx !in 0 until size || lz !in 0 until size) return 0f
        return grid[idx(lx, lz)]
    }

    /** Returns normalized `(dx, dz)` unit vector pointing toward higher scent concentration around `(wx, wz)`. */
    fun gradientDirectionAt(wx: Float, wz: Float, threshold: Float = 8f): Pair<Float, Float>? {
        val cur = sampleAt(wx, wz)
        if (cur < threshold) return null
        val ix = floor(wx)
        val iz = floor(wz)
        var bestVal = cur
        var bestDx = 0f
        var bestDz = 0f
        for (dz in -1..1) {
            for (dx in -1..1) {
                if (dx == 0 && dz == 0) continue
                val v = sampleAt(ix + dx, iz + dz)
                if (v > bestVal + 0.5f) {
                    bestVal = v
                    bestDx = dx.toFloat()
                    bestDz = dz.toFloat()
                }
            }
        }
        val len = hypot(bestDx, bestDz)
        if (len < 0.01f) return null
        return (bestDx / len) to (bestDz / len)
    }

    fun hudState(): ScentHudState {
        val pct = lastPlayerEmission.roundToInt().coerceIn(0, 100)
        val label = when {
            pct >= 72 -> "Strong"
            pct >= 45 -> "Moderate"
            pct >= 20 -> "Light"
            else -> "Faint"
        }
        val color = when {
            activeTrackers > 0 -> 0xFFEF4444
            pct >= 72 -> 0xFFFB7185
            pct >= 45 -> 0xFFF59E0B
            lastMaskingLabel.startsWith("Washed") || lastMaskingLabel.startsWith("Rain") -> 0xFF38BDF8
            else -> 0xFF34D399
        }
        return ScentHudState(
            intensityPercent = pct,
            label = label,
            windCardinal = lastWindCardinal,
            windSpeedMps = lastWindSpeedMps,
            maskingLabel = lastMaskingLabel,
            trackingCount = activeTrackers,
            accentHex = color,
        )
    }

    companion object {
        fun cardinalFromAngle(angleRad: Float): String {
            var deg = ((angleRad * 180.0 / PI) % 360.0).toFloat()
            if (deg < 0f) deg += 360f
            return when {
                deg < 22.5f || deg >= 337.5f -> "E"
                deg < 67.5f -> "SE"
                deg < 112.5f -> "S"
                deg < 157.5f -> "SW"
                deg < 202.5f -> "W"
                deg < 247.5f -> "NW"
                deg < 292.5f -> "N"
                else -> "NE"
            }
        }
    }
}

/** Snapshot of water immersion, diving, sinking, and breath-hold telemetry. */
data class WaterDiveHudState(
    val inWater: Boolean = false,
    val isDiving: Boolean = false,
    val isSinking: Boolean = false,
    val breathSeconds: Float = 24f,
    val maxBreathSeconds: Float = 24f,
    val buoyancyLoadRatio: Float = 0f,
    val canDive: Boolean = false,
) {
    val breathRatio: Float
        get() = if (maxBreathSeconds > 0f) (breathSeconds / maxBreathSeconds).coerceIn(0f, 1f) else 1f
}

/** Pure swimming, buoyancy/sink threshold, and breath-hold calculations. */
object CddaSwimmingRules {
    const val BASE_BREATH_SECONDS = 22f
    const val DROWNING_HP_PER_SEC = 5.5f
    const val DIVE_AGGRO_MULTIPLIER = 0.24f

    fun maxBreathSeconds(athleticsLevel: Int, cardio: Float): Float {
        val athBonus = athleticsLevel.coerceIn(0, 10) * 2.8f
        val cardioBonus = ((cardio - 50f) * 0.22f).coerceIn(-7f, 12f)
        return (BASE_BREATH_SECONDS + athBonus + cardioBonus).coerceIn(10f, 58f)
    }

    /** Load ratio >= 1.0 causes the survivor to sink uncontrollably under heavy gear. */
    fun buoyancyLoadRatio(
        carriedWeightGrams: Int,
        limbEncumbranceTotal: Int,
        athleticsLevel: Int,
    ): Float {
        val effectiveLoad = (carriedWeightGrams / 1000f) + (limbEncumbranceTotal * 0.34f)
        val capacity = 26f + athleticsLevel.coerceIn(0, 10) * 4.2f
        return (effectiveLoad / capacity).coerceAtLeast(0f)
    }

    fun isSinking(
        carriedWeightGrams: Int,
        limbEncumbranceTotal: Int,
        athleticsLevel: Int,
    ): Boolean = buoyancyLoadRatio(carriedWeightGrams, limbEncumbranceTotal, athleticsLevel) >= 1.0f

    fun swimSpeedMultiplier(
        carriedWeightGrams: Int,
        limbEncumbranceTotal: Int,
        athleticsLevel: Int,
    ): Float {
        val loadRatio = buoyancyLoadRatio(carriedWeightGrams, limbEncumbranceTotal, athleticsLevel)
        val skillBoost = 1f + athleticsLevel.coerceIn(0, 10) * 0.06f
        val drag = (1f - loadRatio * 0.38f).coerceIn(0.32f, 1.0f)
        return (skillBoost * drag).coerceIn(0.35f, 1.45f)
    }
}

/** Tool check for emergency cauterization of severe/arterial wounds. */
object CddaCauterizeRules {
    private val HOT_BLADE_IDS = setOf(
        ItemId.COMBAT_KNIFE,
        ItemId.STONE_KNIFE,
        ItemId.THROWING_KNIFE,
    )

    fun findToolLabel(slots: Array<InventorySlot>, nearFire: Boolean): String? {
        for (i in slots.indices) {
            val s = slots[i]
            if (s.isEmpty) continue
            if (s.itemId == ItemId.WELDING_TORCH) return "Welding Torch"
        }
        if (nearFire) {
            for (i in slots.indices) {
                val s = slots[i]
                if (s.isEmpty) continue
                if (s.itemId in HOT_BLADE_IDS) return "Heated ${ItemRegistry.nameOf(s.itemId)}"
            }
        }
        return null
    }
}
