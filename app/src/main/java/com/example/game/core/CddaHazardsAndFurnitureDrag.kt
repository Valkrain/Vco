package com.example.game.core

import kotlin.math.abs
import kotlin.math.sqrt

/** Player irradiation severity tiers driven by accumulated millisieverts (mSv). */
enum class RadiationTier(
    val label: String,
    val shortLabel: String,
    val accentHex: Long,
    val speedPenalty: Int,
    val painPerSec: Float,
    val fatiguePerSec: Float,
) {
    NONE("Clear", "", 0xFF34D399, 0, 0f, 0f),
    LOW("Low Rad", "RAD LOW", 0xFFA3E635, 3, 0.02f, 0.03f),
    MODERATE("Rad Sickness", "RAD SICK", 0xFFFACC15, 8, 0.07f, 0.08f),
    SEVERE("Severe Rad", "RAD SEV", 0xFFF97316, 15, 0.14f, 0.16f),
    CRITICAL("Acute Rad", "RAD CRIT", 0xFFEF4444, 24, 0.25f, 0.28f),
}

/** Persistent and live hazard state exposed to the survival engine and HUD. */
data class CddaHazardState(
    var irradiationMsv: Float = 0f,
    var ambientRadMsvPerHr: Float = 0f,
    var iodineProtectionSec: Float = 0f,
    var prussianBlueBoostSec: Float = 0f,
    var miasmaIntensity: Float = 0f,
    var miasmaProtected: Boolean = false,
    var bileBlindnessSec: Float = 0f,
    var geigerClickCooldown: Float = 0f,
) {
    val radiationTier: RadiationTier
        get() = when {
            irradiationMsv >= 280f -> RadiationTier.CRITICAL
            irradiationMsv >= 160f -> RadiationTier.SEVERE
            irradiationMsv >= 80f -> RadiationTier.MODERATE
            irradiationMsv >= 25f -> RadiationTier.LOW
            else -> RadiationTier.NONE
        }

    fun reset() {
        irradiationMsv = 0f
        ambientRadMsvPerHr = 0f
        iodineProtectionSec = 0f
        prussianBlueBoostSec = 0f
        miasmaIntensity = 0f
        miasmaProtected = false
        bileBlindnessSec = 0f
        geigerClickCooldown = 0f
    }

    fun encode(): String =
        "hz1|${irradiationMsv.toInt()}|${iodineProtectionSec.toInt()}|${prussianBlueBoostSec.toInt()}|${(bileBlindnessSec * 10f).toInt()}"

    fun decode(raw: String?) {
        if (raw.isNullOrBlank()) return
        val p = raw.split('|')
        if (p.size < 5 || p[0] != "hz1") return
        irradiationMsv = (p[1].toFloatOrNull() ?: 0f).coerceIn(0f, 600f)
        iodineProtectionSec = (p[2].toFloatOrNull() ?: 0f).coerceIn(0f, 900f)
        prussianBlueBoostSec = (p[3].toFloatOrNull() ?: 0f).coerceIn(0f, 900f)
        bileBlindnessSec = ((p[4].toFloatOrNull() ?: 0f) / 10f).coerceIn(0f, 30f)
    }
}

object CddaHazardRules {

    const val MIASMA_CORPSE_RADIUS = 5.5f
    const val BILE_BLIND_DEFAULT_SEC = 14.0f
    const val BILE_SCENT_BONUS_BLOCKS = 9.0f

    /**
     * Deterministic radiation dose rate (mSv/hr) at world position ([x], [y], [z]).
     * Hotspots anchor to Science Labs, Military Bunkers, industrial hazmat pockets, and
     * seeded subsurface anomaly pockets so exploration rewards carrying a Geiger counter.
     */
    fun ambientRadMsvPerHrAt(
        worldSeed: Long,
        x: Float,
        y: Float,
        z: Float,
        district: UrbanDistrict,
        special: OvermapSpecialKind,
    ): Float {
        var rate = 0f
        // Subsurface lab, bunker & nuclear power plant containment radiation pockets
        if (special == OvermapSpecialKind.NUCLEAR_PLANT) {
            rate += when {
                y < -1.5f -> 158f // Shielded spent-fuel/cooling vault beneath containment dome
                else -> 68f       // Elevated surface campus dose rate (spiking higher near core)
            }
        } else if (special == OvermapSpecialKind.SCIENCE_LAB) {
            rate += if (y < 0f) 78f else 26f
        } else if (special == OvermapSpecialKind.MILITARY_BUNKER) {
            rate += if (y < 0f) 52f else 18f
        }
        // Deterministic localized industrial/hazardous waste hotspots on a 32-block macro grid
        val gx = kotlin.math.floor(x / 32f).toInt()
        val gz = kotlin.math.floor(z / 32f).toInt()
        val h = mixHash(worldSeed, gx, gz)
        val hasPocket = (district == UrbanDistrict.INDUSTRIAL && (h and 0x7L) == 0L) ||
            (district == UrbanDistrict.SWAMP && (h and 0xFL) == 0L) ||
            (y < -8f && (h and 0x7L) == 1L)
        if (hasPocket) {
            val cx = gx * 32f + 8f + ((h ushr 8) and 0xFL).toFloat()
            val cz = gz * 32f + 8f + ((h ushr 12) and 0xFL).toFloat()
            val dist = sqrt((x - cx) * (x - cx) + (z - cz) * (z - cz))
            if (dist < 10.5f) {
                val falloff = (1f - dist / 10.5f).coerceIn(0f, 1f)
                rate += 85f * falloff * falloff
            }
        }
        return rate.coerceIn(0f, 180f)
    }

    /**
     * Ambient toxic leachate / fume miasma intensity (`0f..1f`) inside hazardous Overmap sites
     * such as [OvermapSpecialKind.LANDFILL], blending smoothly with corpse miasma checks.
     */
    fun toxicSiteMiasmaAt(special: OvermapSpecialKind, y: Float): Float = when {
        special == OvermapSpecialKind.LANDFILL && y >= -2f -> 0.58f
        special == OvermapSpecialKind.MINE && y <= -22f -> 0.30f // Stale deep-shaft air pocket
        else -> 0f
    }

    /** Steps radiation exposure, shielding, and natural/Prussian-Blue clearance over [dtSec]. */
    fun stepRadiation(
        state: CddaHazardState,
        ambientRateMsvPerHr: Float,
        wearingHazmatOrMask: Boolean,
        dtSec: Float,
    ): RadiationTier {
        state.ambientRadMsvPerHr = ambientRateMsvPerHr.coerceAtLeast(0f)
        if (dtSec <= 0f) return state.radiationTier

        if (state.iodineProtectionSec > 0f) {
            state.iodineProtectionSec = (state.iodineProtectionSec - dtSec).coerceAtLeast(0f)
        }
        if (state.prussianBlueBoostSec > 0f) {
            state.prussianBlueBoostSec = (state.prussianBlueBoostSec - dtSec).coerceAtLeast(0f)
        }

        // Convert mSv/hr into engaging survival-game exposure rate (scaled so 60 mSv/hr builds ~1.5 mSv/sec)
        val shieldMult = (if (state.iodineProtectionSec > 0f) 0.25f else 1.0f) *
            (if (wearingHazmatOrMask) 0.65f else 1.0f)
        val intake = (state.ambientRadMsvPerHr / 40f) * shieldMult * dtSec

        val clearancePerSec = if (state.prussianBlueBoostSec > 0f) 1.45f else 0.14f
        state.irradiationMsv = (state.irradiationMsv + intake - clearancePerSec * dtSec).coerceIn(0f, 600f)
        return state.radiationTier
    }

    /** Applies Prussian Blue treatment: immediate flush + boosted clearance window. */
    fun applyPrussianBlue(state: CddaHazardState): String {
        val before = state.irradiationMsv.toInt()
        state.irradiationMsv = (state.irradiationMsv - 55f).coerceAtLeast(0f)
        state.prussianBlueBoostSec = (state.prussianBlueBoostSec + 120f).coerceAtMost(360f)
        val cleared = (before - state.irradiationMsv.toInt()).coerceAtLeast(0)
        return if (cleared > 0) {
            "Prussian Blue flushed $cleared mSv (${state.irradiationMsv.toInt()} mSv remaining)"
        } else {
            "Prussian Blue active — boosted rad clearance for 2m"
        }
    }

    /** Applies Potassium Iodide tablets: preventive 75% rad shielding + minor flush. */
    fun applyPotassiumIodide(state: CddaHazardState): String {
        state.iodineProtectionSec = (state.iodineProtectionSec + 240f).coerceAtMost(600f)
        state.irradiationMsv = (state.irradiationMsv - 12f).coerceAtLeast(0f)
        return "Potassium Iodide active — 75% radiation shielding for 4m"
    }

    /** Computes localized corpse miasma intensity (`0f..1f`) from unpulped decaying corpses nearby. */
    fun computeMiasmaIntensity(
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        corpses: List<ZombieCorpseState>,
    ): Float {
        var total = 0f
        for (c in corpses) {
            if (c.isPulped) continue
            val dy = abs(c.y - playerY)
            if (dy > 2.2f) continue
            val dx = c.x - playerX
            val dz = c.z - playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (dist > MIASMA_CORPSE_RADIUS) continue
            val ageSec = (ZombieCorpseState.DEFAULT_REVIVE_SECONDS - c.reviveTimerSeconds).coerceAtLeast(0f)
            // Corpses start emitting miasma quickly in-game (ramps from 35% immediately to 100% by 45s)
            val rotFactor = (0.35f + (ageSec / 45f) * 0.65f).coerceIn(0.35f, 1f)
            val proximity = (1f - dist / MIASMA_CORPSE_RADIUS).coerceIn(0f, 1f)
            total += proximity * rotFactor * 0.45f
        }
        return total.coerceIn(0f, 1f)
    }

    /** Applies Boomer bile splatter blindness. */
    fun applyBoomerBile(state: CddaHazardState, durationSec: Float = BILE_BLIND_DEFAULT_SEC) {
        state.bileBlindnessSec = maxOf(state.bileBlindnessSec, durationSec).coerceAtMost(24f)
    }

    /** Wipes bile from eyes; having clean water clears it immediately, dry wipe clears most of it. */
    fun wipeBile(state: CddaHazardState, hasWater: Boolean): String {
        if (state.bileBlindnessSec <= 0f) return "Eyes are clear"
        return if (hasWater) {
            state.bileBlindnessSec = 0f
            "Washed Boomer bile from eyes with water"
        } else {
            state.bileBlindnessSec = (state.bileBlindnessSec - 9.5f).coerceAtLeast(0f)
            if (state.bileBlindnessSec <= 0f) "Wiped Boomer bile from eyes"
            else "Wiped eyes (${state.bileBlindnessSec.toInt()}s blur remaining)"
        }
    }

    private fun mixHash(seed: Long, x: Int, z: Int): Long {
        var h = seed xor (x.toLong() * -0x61c8864680b583ebL) xor (z.toLong() * -0x3d4d51c2d82b14b1L)
        h = (h xor (h ushr 33)) * -0xae502812aa7333L
        return h xor (h ushr 29)
    }
}

/** Weight, Strength requirement, and zombie bash HP for live push/pull movable furniture. */
data class MovableFurnitureSpec(
    val blockId: Byte,
    val name: String,
    val baseWeightKg: Float,
    val minStrength: Int,
    val stepDelaySec: Float,
    val scrapeNoiseDb: Float,
    val zombieBashHp: Float,
)

object CddaMovableFurnitureRules {

    val ALL_MOVABLE: List<MovableFurnitureSpec> = listOf(
        MovableFurnitureSpec(BlockId.WOODEN_CHAIR, "Wooden Chair", 7f, 4, 0.22f, 16f, 22f),
        MovableFurnitureSpec(BlockId.WOODEN_TABLE, "Wooden Table", 18f, 5, 0.30f, 22f, 36f),
        MovableFurnitureSpec(BlockId.SUPPLY_CRATE, "Supply Crate", 20f, 5, 0.30f, 24f, 40f),
        MovableFurnitureSpec(BlockId.STORAGE_CRATE, "Storage Crate", 20f, 5, 0.30f, 24f, 42f),
        MovableFurnitureSpec(BlockId.PARK_BENCH, "Park Bench", 24f, 6, 0.34f, 26f, 44f),
        MovableFurnitureSpec(BlockId.OFFICE_DESK, "Office Desk", 30f, 6, 0.38f, 28f, 48f),
        MovableFurnitureSpec(BlockId.SOFA_COUCH, "Sofa", 34f, 7, 0.40f, 26f, 42f),
        MovableFurnitureSpec(BlockId.BED_FRAME, "Bed", 36f, 7, 0.42f, 28f, 46f),
        MovableFurnitureSpec(BlockId.DRESSER_CABINET, "Dresser", 38f, 7, 0.44f, 32f, 54f),
        MovableFurnitureSpec(BlockId.BOOKSHELF, "Bookshelf", 42f, 8, 0.46f, 34f, 58f),
        MovableFurnitureSpec(BlockId.CDDA_BOOKSHELF, "Bookshelf", 42f, 8, 0.46f, 34f, 58f),
        MovableFurnitureSpec(BlockId.STORE_SHELF, "Store Shelf", 40f, 8, 0.45f, 34f, 56f),
        MovableFurnitureSpec(BlockId.METAL_LOCKER, "Steel Locker", 48f, 8, 0.50f, 38f, 72f),
        MovableFurnitureSpec(BlockId.BUILT_LOCKER, "Steel Locker", 48f, 8, 0.50f, 38f, 72f),
        MovableFurnitureSpec(BlockId.IMPROVISED_WORKBENCH, "Workbench", 52f, 9, 0.52f, 36f, 68f),
    )

    private val byBlockId: Map<Byte, MovableFurnitureSpec> = ALL_MOVABLE.associateBy { it.blockId }

    fun specFor(blockId: Byte): MovableFurnitureSpec? = byBlockId[blockId]

    fun isMovable(blockId: Byte): Boolean = byBlockId.containsKey(blockId)

    /** Effective Strength needed including stored container contents (1 extra STR per 18 kg of contents). */
    fun requiredStrength(spec: MovableFurnitureSpec, contentsWeightKg: Float): Int {
        val extraStr = (contentsWeightKg.coerceAtLeast(0f) / 18f).toInt()
        return (spec.minStrength + extraStr).coerceAtMost(18)
    }

    fun canGrab(spec: MovableFurnitureSpec, contentsWeightKg: Float, playerStrength: Int): Boolean =
        playerStrength >= requiredStrength(spec, contentsWeightKg)

    fun stepCooldownSeconds(
        spec: MovableFurnitureSpec,
        contentsWeightKg: Float,
        playerStrength: Int,
        cddaSpeed: Int,
    ): Float {
        val totalKg = spec.baseWeightKg + contentsWeightKg.coerceAtLeast(0f)
        val strBonus = ((playerStrength - spec.minStrength).coerceIn(0, 8)) * 0.05f
        val weightFactor = (totalKg / spec.baseWeightKg.coerceAtLeast(1f)).coerceIn(1f, 2.2f)
        val raw = spec.stepDelaySec * weightFactor * (1f - strBonus)
        return CddaMovementAndTime.scaleDurationForSpeed(raw, cddaSpeed).coerceIn(0.16f, 1.15f)
    }
}
