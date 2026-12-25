package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** Four distinct evolving zombie archetypes for Cataclysm survival mode. */
enum class ZombieVariant(
    val id: String,
    val label: String,
    val maxHp: Float,
    val walkSpeed: Float,
    val chaseSpeed: Float,
    val attackDamage: Float,
    val attackCooldown: Float,
    val attackRange: Float,
    val sightRange: Float,
    val hearSensitivity: Float,
    val scentSensitivity: Float,
    val bleedChance: Float,
    val heavyBleedChance: Float,
    val deepBiteChance: Float,
    val grabsPlayer: Boolean,
    val knocksBack: Boolean,
    val breaksWeakBlocks: Boolean,
    val bodyScale: Float,
    val widthScale: Float,
    val accentHex: Long,
    val combatXp: Int,
) {
    SHAMBLER(
        id = "shambler",
        label = "Shambler",
        maxHp = 22f,
        walkSpeed = 1.35f,
        chaseSpeed = 2.65f,
        attackDamage = 9f,
        attackCooldown = 1.35f,
        attackRange = 1.55f,
        sightRange = 15f,
        hearSensitivity = 1.0f,
        scentSensitivity = 1.0f,
        bleedChance = 0.28f,
        heavyBleedChance = 0.08f,
        deepBiteChance = 0.16f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 1.0f,
        widthScale = 1.0f,
        accentHex = 0xFF6B8E4E,
        combatXp = 18,
    ),
    RUNNER(
        id = "runner",
        label = "Runner",
        maxHp = 16f,
        walkSpeed = 1.85f,
        chaseSpeed = 4.35f,
        attackDamage = 8f,
        attackCooldown = 0.95f,
        attackRange = 1.50f,
        sightRange = 18f,
        hearSensitivity = 1.2f,
        scentSensitivity = 1.15f,
        bleedChance = 0.36f,
        heavyBleedChance = 0.12f,
        deepBiteChance = 0.18f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 0.96f,
        widthScale = 0.88f,
        accentHex = 0xFFF59E0B,
        combatXp = 24,
    ),
    GRABBER(
        id = "grabber",
        label = "Grabber",
        maxHp = 24f,
        walkSpeed = 1.45f,
        chaseSpeed = 3.05f,
        attackDamage = 7f,
        attackCooldown = 1.25f,
        attackRange = 1.80f,
        sightRange = 16f,
        hearSensitivity = 1.05f,
        scentSensitivity = 1.25f,
        bleedChance = 0.25f,
        heavyBleedChance = 0.06f,
        deepBiteChance = 0.24f,
        grabsPlayer = true,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 1.04f,
        widthScale = 0.96f,
        accentHex = 0xFF2DD4BF,
        combatXp = 28,
    ),
    BRUTE(
        id = "brute",
        label = "Brute",
        maxHp = 52f,
        walkSpeed = 1.20f,
        chaseSpeed = 3.30f,
        attackDamage = 18f,
        attackCooldown = 1.75f,
        attackRange = 1.85f,
        sightRange = 17f,
        hearSensitivity = 1.1f,
        scentSensitivity = 0.9f,
        bleedChance = 0.32f,
        heavyBleedChance = 0.22f,
        deepBiteChance = 0.12f,
        grabsPlayer = false,
        knocksBack = true,
        breaksWeakBlocks = true,
        bodyScale = 1.24f,
        widthScale = 1.32f,
        accentHex = 0xFFA78BFA,
        combatXp = 44,
    );

    companion object {
        fun fromId(id: String): ZombieVariant = entries.firstOrNull { it.id == id } ?: SHAMBLER
    }
}

enum class ZombieAiState {
    IDLE,
    INVESTIGATING,
    CHASING,
}

enum class StealthAlertLevel(val label: String, val accentHex: Long) {
    HIDDEN("HIDDEN", 0xFF34D399),
    CAUTIOUS("CAUTIOUS", 0xFF38BDF8),
    INVESTIGATED("SEARCHING", 0xFFF59E0B),
    SPOTTED("SPOTTED", 0xFFEF4444),
}

/** Transient sound pulse emitted by footsteps, glass breaking, gunfire, or explosions. */
data class NoiseEvent(
    val x: Float,
    val y: Float,
    val z: Float,
    val decibels: Float,
    var ttl: Float = 2.6f,
)

/** Wind-drifted player odor cell queried by zombies to track scent trails around cover. */
class ScentCell(
    var x: Float,
    var z: Float,
    var strength: Float,
)

/** Active hostile zombie entity in Cataclysm mode. */
class ZombieEntityState(
    val id: Int,
    val variant: ZombieVariant,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var hp: Float = variant.maxHp,
    var vy: Float = 0f,
    var aiState: ZombieAiState = ZombieAiState.IDLE,
    var targetX: Float = x,
    var targetY: Float = y,
    var targetZ: Float = z,
    var investigateTimer: Float = 0f,
    var wanderTimer: Float = 1.5f,
    var wanderDirX: Float = 0f,
    var wanderDirZ: Float = 0f,
    var attackCooldown: Float = 0.4f,
    var swingAnim: Float = 0f,
    var hitFlash: Float = 0f,
    var animPhase: Float = 0f,
    var senseCooldown: Float = 0f,
    var isMoving: Boolean = false,
)

/** Downed zombie corpse that reanimates after [reviveTimerSeconds] unless [isPulped] is true. */
class ZombieCorpseState(
    val id: Int,
    val variant: ZombieVariant,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var isPulped: Boolean = false,
    var reviveTimerSeconds: Float = DEFAULT_REVIVE_SECONDS,
) {
    companion object {
        /** ~6 in-game hours scaled to active CDDA simulation time (420 seconds). */
        const val DEFAULT_REVIVE_SECONDS = 420f
    }
}

/** Compact HUD projection for stealth visibility, noise, scent, and threat summary. */
data class StealthHudState(
    val alertLevel: StealthAlertLevel = StealthAlertLevel.HIDDEN,
    val visibilityRadius: Float = 12f,
    val lastNoiseDb: Int = 0,
    val scentStrength: Int = 0,
    val activeZombieCount: Int = 0,
    val unpulpedCorpseCount: Int = 0,
    val evolutionDay: Int = 1,
)

/** Day-based evolutionary spawn weight table and compact save serialization for zombies & corpses. */
object ZombieEvolutionTable {
    /** Converts CDDA elapsed seconds to 1-based survival day count. */
    fun survivalDayFromClock(worldElapsedSeconds: Double): Int {
        val safe = worldElapsedSeconds.coerceAtLeast(0.0)
        return (floor(safe / 86400.0).toInt() + 1).coerceAtLeast(1)
    }

    /** Returns evolutionary spawn weights for each of the 4 variants on [day]. */
    fun weightsForDay(day: Int): Map<ZombieVariant, Int> {
        val d = day.coerceAtLeast(1)
        return when {
            d <= 1 -> mapOf(
                ZombieVariant.SHAMBLER to 72,
                ZombieVariant.RUNNER to 22,
                ZombieVariant.GRABBER to 6,
                ZombieVariant.BRUTE to 0,
            )
            d == 2 -> mapOf(
                ZombieVariant.SHAMBLER to 50,
                ZombieVariant.RUNNER to 28,
                ZombieVariant.GRABBER to 18,
                ZombieVariant.BRUTE to 4,
            )
            d in 3..4 -> mapOf(
                ZombieVariant.SHAMBLER to 34,
                ZombieVariant.RUNNER to 28,
                ZombieVariant.GRABBER to 24,
                ZombieVariant.BRUTE to 14,
            )
            else -> mapOf(
                ZombieVariant.SHAMBLER to 22,
                ZombieVariant.RUNNER to 26,
                ZombieVariant.GRABBER to 28,
                ZombieVariant.BRUTE to 24,
            )
        }
    }

    fun pickVariantForDay(day: Int, rng: Random): ZombieVariant {
        val weights = weightsForDay(day)
        val total = weights.values.sum().coerceAtLeast(1)
        var roll = rng.nextInt(total)
        for ((variant, w) in weights) {
            roll -= w
            if (roll < 0) return variant
        }
        return ZombieVariant.SHAMBLER
    }

    /** Encodes active zombies and downed/pulped corpses into a compact string token. */
    fun serializeEntities(
        zombies: List<ZombieEntityState>,
        corpses: List<ZombieCorpseState>,
    ): String {
        if (zombies.isEmpty() && corpses.isEmpty()) return ""
        val sb = StringBuilder(256)
        sb.append("z1")
        for (z in zombies.take(24)) {
            sb.append("|Z:")
            sb.append(z.variant.id).append(',')
            sb.append((z.x * 10f).roundToInt()).append(',')
            sb.append((z.y * 10f).roundToInt()).append(',')
            sb.append((z.z * 10f).roundToInt()).append(',')
            sb.append(z.yaw.roundToInt()).append(',')
            sb.append((z.hp * 10f).roundToInt())
        }
        for (c in corpses.take(40)) {
            sb.append("|C:")
            sb.append(c.variant.id).append(',')
            sb.append((c.x * 10f).roundToInt()).append(',')
            sb.append((c.y * 10f).roundToInt()).append(',')
            sb.append((c.z * 10f).roundToInt()).append(',')
            sb.append(c.yaw.roundToInt()).append(',')
            sb.append(if (c.isPulped) 1 else 0).append(',')
            sb.append(c.reviveTimerSeconds.roundToInt())
        }
        return sb.toString()
    }

    fun deserializeEntities(
        encoded: String?,
        outZombies: MutableList<ZombieEntityState>,
        outCorpses: MutableList<ZombieCorpseState>,
        nextId: () -> Int,
    ) {
        outZombies.clear()
        outCorpses.clear()
        if (encoded.isNullOrBlank()) return
        val tokens = encoded.split('|')
        if (tokens.isEmpty() || tokens[0] != "z1") return
        for (i in 1 until tokens.size) {
            val tok = tokens[i]
            if (tok.startsWith("Z:")) {
                val p = tok.substring(2).split(',')
                if (p.size < 6) continue
                val variant = ZombieVariant.fromId(p[0])
                val x = (p[1].toIntOrNull() ?: 0) / 10f
                val y = (p[2].toIntOrNull() ?: 0) / 10f
                val z = (p[3].toIntOrNull() ?: 0) / 10f
                val yaw = (p[4].toIntOrNull() ?: 0).toFloat()
                val hp = ((p[5].toIntOrNull() ?: (variant.maxHp * 10f).roundToInt()) / 10f)
                    .coerceIn(1f, variant.maxHp)
                outZombies.add(ZombieEntityState(nextId(), variant, x, y, z, yaw, hp))
            } else if (tok.startsWith("C:")) {
                val p = tok.substring(2).split(',')
                if (p.size < 7) continue
                val variant = ZombieVariant.fromId(p[0])
                val x = (p[1].toIntOrNull() ?: 0) / 10f
                val y = (p[2].toIntOrNull() ?: 0) / 10f
                val z = (p[3].toIntOrNull() ?: 0) / 10f
                val yaw = (p[4].toIntOrNull() ?: 0).toFloat()
                val pulped = p[5] == "1"
                val revive = (p[6].toFloatOrNull() ?: ZombieCorpseState.DEFAULT_REVIVE_SECONDS).coerceAtLeast(10f)
                outCorpses.add(ZombieCorpseState(nextId(), variant, x, y, z, yaw, pulped, revive))
            }
        }
    }
}
