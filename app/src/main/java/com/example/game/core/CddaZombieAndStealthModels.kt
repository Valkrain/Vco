package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** Seven distinct evolving zombie archetypes for Cataclysm survival mode. */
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
    val spitsAcid: Boolean = false,
    val firesElectricity: Boolean = false,
    val smashesHeavyWalls: Boolean = false,
    val shrieksAlert: Boolean = false,
    val emitsSmoke: Boolean = false,
    val spewsBile: Boolean = false,
    val revivesCorpses: Boolean = false,
    val boneArmored: Boolean = false,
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
    ),
    SPITTER(
        id = "spitter",
        label = "Acid Spitter",
        maxHp = 28f,
        walkSpeed = 1.40f,
        chaseSpeed = 2.85f,
        attackDamage = 9f,
        attackCooldown = 1.40f,
        attackRange = 1.60f,
        sightRange = 19f,
        hearSensitivity = 1.1f,
        scentSensitivity = 1.15f,
        bleedChance = 0.20f,
        heavyBleedChance = 0.05f,
        deepBiteChance = 0.10f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 0.98f,
        widthScale = 0.94f,
        accentHex = 0xFF84CC16,
        combatXp = 38,
        spitsAcid = true,
    ),
    SHOCKER(
        id = "shocker",
        label = "Electric Shocker",
        maxHp = 34f,
        walkSpeed = 1.50f,
        chaseSpeed = 3.15f,
        attackDamage = 12f,
        attackCooldown = 1.30f,
        attackRange = 1.65f,
        sightRange = 18f,
        hearSensitivity = 1.25f,
        scentSensitivity = 0.95f,
        bleedChance = 0.16f,
        heavyBleedChance = 0.05f,
        deepBiteChance = 0.08f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 1.03f,
        widthScale = 0.92f,
        accentHex = 0xFF22D3EE,
        combatXp = 42,
        firesElectricity = true,
    ),
    HULK(
        id = "hulk",
        label = "Armored Hulk",
        maxHp = 95f,
        walkSpeed = 1.15f,
        chaseSpeed = 3.45f,
        attackDamage = 26f,
        attackCooldown = 1.90f,
        attackRange = 2.15f,
        sightRange = 20f,
        hearSensitivity = 1.15f,
        scentSensitivity = 0.95f,
        bleedChance = 0.40f,
        heavyBleedChance = 0.30f,
        deepBiteChance = 0.14f,
        grabsPlayer = true,
        knocksBack = true,
        breaksWeakBlocks = true,
        bodyScale = 1.48f,
        widthScale = 1.62f,
        accentHex = 0xFFDC2626,
        combatXp = 75,
        smashesHeavyWalls = true,
    ),
    SCREAMER(
        id = "screamer",
        label = "Screamer",
        maxHp = 20f,
        walkSpeed = 1.65f,
        chaseSpeed = 3.55f,
        attackDamage = 7.5f,
        attackCooldown = 1.15f,
        attackRange = 1.55f,
        sightRange = 19f,
        hearSensitivity = 1.35f,
        scentSensitivity = 1.10f,
        bleedChance = 0.22f,
        heavyBleedChance = 0.05f,
        deepBiteChance = 0.14f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 0.94f,
        widthScale = 0.86f,
        accentHex = 0xFFEC4899,
        combatXp = 34,
        shrieksAlert = true,
    ),
    SMOKER(
        id = "smoker",
        label = "Smoker",
        maxHp = 32f,
        walkSpeed = 1.30f,
        chaseSpeed = 2.75f,
        attackDamage = 10f,
        attackCooldown = 1.40f,
        attackRange = 1.65f,
        sightRange = 17f,
        hearSensitivity = 1.05f,
        scentSensitivity = 1.20f,
        bleedChance = 0.24f,
        heavyBleedChance = 0.07f,
        deepBiteChance = 0.15f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 1.06f,
        widthScale = 1.10f,
        accentHex = 0xFF94A3B8,
        combatXp = 40,
        emitsSmoke = true,
    ),
    BOOMER(
        id = "boomer",
        label = "Boomer",
        maxHp = 28f,
        walkSpeed = 1.05f,
        chaseSpeed = 2.15f,
        attackDamage = 8f,
        attackCooldown = 1.55f,
        attackRange = 1.70f,
        sightRange = 15f,
        hearSensitivity = 0.95f,
        scentSensitivity = 1.15f,
        bleedChance = 0.16f,
        heavyBleedChance = 0.04f,
        deepBiteChance = 0.10f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = true,
        bodyScale = 1.08f,
        widthScale = 1.42f,
        accentHex = 0xFFA3E635,
        combatXp = 42,
        spewsBile = true,
    ),
    NECROMANCER(
        id = "necromancer",
        label = "Necromancer",
        maxHp = 38f,
        walkSpeed = 1.25f,
        chaseSpeed = 2.45f,
        attackDamage = 11f,
        attackCooldown = 1.45f,
        attackRange = 1.75f,
        sightRange = 20f,
        hearSensitivity = 1.15f,
        scentSensitivity = 1.05f,
        bleedChance = 0.22f,
        heavyBleedChance = 0.06f,
        deepBiteChance = 0.14f,
        grabsPlayer = false,
        knocksBack = false,
        breaksWeakBlocks = false,
        bodyScale = 1.14f,
        widthScale = 0.84f,
        accentHex = 0xFFA855F7,
        combatXp = 54,
        revivesCorpses = true,
    ),
    SKELETAL_JUGGERNAUT(
        id = "skeletal_juggernaut",
        label = "Skeletal Juggernaut",
        maxHp = 135f,
        walkSpeed = 1.05f,
        chaseSpeed = 3.10f,
        attackDamage = 30f,
        attackCooldown = 2.05f,
        attackRange = 2.30f,
        sightRange = 21f,
        hearSensitivity = 1.20f,
        scentSensitivity = 0.90f,
        bleedChance = 0.44f,
        heavyBleedChance = 0.34f,
        deepBiteChance = 0.16f,
        grabsPlayer = true,
        knocksBack = true,
        breaksWeakBlocks = true,
        bodyScale = 1.56f,
        widthScale = 1.68f,
        accentHex = 0xFFE5E7EB,
        combatXp = 105,
        smashesHeavyWalls = true,
        boneArmored = true,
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
    val sourceZombieId: Int? = null,
    val fromZombieBash: Boolean = false,
)

/** Wind-drifted player odor cell queried by zombies to track scent trails around cover. */
class ScentCell(
    var x: Float,
    var z: Float,
    var strength: Float,
)

/** Caustic acid puddle spat by Acid Spitters; burns player feet/legs while active. */
class AcidPoolNode(
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 1.15f,
    var ttl: Float = 9.0f,
)

/** Transient jagged cyan lightning arc rendered between a Shocker hit point and nearby ground. */
class ElectricArcFlash(
    val x1: Float,
    val y1: Float,
    val z1: Float,
    val x2: Float,
    val y2: Float,
    val z2: Float,
    var ttl: Float = 0.38f,
    val maxTtl: Float = 0.38f,
    val seed: Int = 1,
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
    var specialCooldown: Float = 1.6f,
    var bashCooldown: Float = CddaZombieBashingRules.bashSwingIntervalSeconds(variant) * 0.5f,
    var swingAnim: Float = 0f,
    var hitFlash: Float = 0f,
    var staggerTimer: Float = 0f,
    var animPhase: Float = 0f,
    var senseCooldown: Float = 0f,
    var isMoving: Boolean = false,
    /** 0f..1f wind-up / channeling progress for Boomer bile spit and Necromancer corpse revival animations. */
    var abilityWindup: Float = 0f,
    /** 1f..0f rising-from-ground animation timer when a corpse is revived by a Necromancer. */
    var reviveRiseAnim: Float = 0f,
    /** Remaining active seconds before this zombie may evolve into a stronger variant on day >= 2. */
    var evolutionTimer: Float = DEFAULT_EVOLUTION_SECONDS,
    /** Brief bright pulse timer after mutating live in-world. */
    var mutationFlash: Float = 0f,
    val appearanceSeed: Int = ((id * 2654435761L) and 0x7FFFL).toInt(),
    val body: CreatureBodyState = CreatureBodyState(
        maxTotalHp = variant.maxHp,
        anatomy = CreatureAnatomy.HUMANOID,
        allowDestruction = true,
        headDestructionIsFatal = true,
    ),
    var isHallucination: Boolean = false,
) {
    companion object {
        const val DEFAULT_EVOLUTION_SECONDS = 180f
    }
}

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
    var destroyedLimbMask: Int = 0,
    val appearanceSeed: Int = ((id * 2654435761L) and 0x7FFFL).toInt(),
    var isDissected: Boolean = false,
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

    /** Returns evolutionary spawn weights for all 11 variants on [day]. */
    fun weightsForDay(day: Int): Map<ZombieVariant, Int> {
        val d = day.coerceAtLeast(1)
        return when {
            d <= 1 -> mapOf(
                ZombieVariant.SHAMBLER to 65,
                ZombieVariant.RUNNER to 19,
                ZombieVariant.GRABBER to 6,
                ZombieVariant.SCREAMER to 6,
                ZombieVariant.BOOMER to 4,
                ZombieVariant.SMOKER to 0,
                ZombieVariant.BRUTE to 0,
                ZombieVariant.SPITTER to 0,
                ZombieVariant.SHOCKER to 0,
                ZombieVariant.NECROMANCER to 0,
                ZombieVariant.HULK to 0,
            )
            d == 2 -> mapOf(
                ZombieVariant.SHAMBLER to 36,
                ZombieVariant.RUNNER to 20,
                ZombieVariant.GRABBER to 13,
                ZombieVariant.SCREAMER to 7,
                ZombieVariant.BOOMER to 7,
                ZombieVariant.SMOKER to 6,
                ZombieVariant.BRUTE to 4,
                ZombieVariant.SPITTER to 3,
                ZombieVariant.SHOCKER to 2,
                ZombieVariant.NECROMANCER to 2,
                ZombieVariant.HULK to 0,
            )
            d in 3..4 -> mapOf(
                ZombieVariant.SHAMBLER to 20,
                ZombieVariant.RUNNER to 18,
                ZombieVariant.GRABBER to 14,
                ZombieVariant.SCREAMER to 8,
                ZombieVariant.BOOMER to 8,
                ZombieVariant.SMOKER to 8,
                ZombieVariant.BRUTE to 9,
                ZombieVariant.SPITTER to 6,
                ZombieVariant.SHOCKER to 5,
                ZombieVariant.NECROMANCER to 4,
                ZombieVariant.HULK to 0,
            )
            d in 5..6 -> mapOf(
                ZombieVariant.SHAMBLER to 16,
                ZombieVariant.RUNNER to 16,
                ZombieVariant.GRABBER to 13,
                ZombieVariant.SCREAMER to 9,
                ZombieVariant.BOOMER to 8,
                ZombieVariant.SMOKER to 9,
                ZombieVariant.BRUTE to 9,
                ZombieVariant.SPITTER to 7,
                ZombieVariant.SHOCKER to 7,
                ZombieVariant.NECROMANCER to 3,
                ZombieVariant.HULK to 2,
                ZombieVariant.SKELETAL_JUGGERNAUT to 1,
            )
            else -> mapOf(
                ZombieVariant.SHAMBLER to 14,
                ZombieVariant.RUNNER to 14,
                ZombieVariant.GRABBER to 12,
                ZombieVariant.SCREAMER to 9,
                ZombieVariant.BOOMER to 8,
                ZombieVariant.SMOKER to 9,
                ZombieVariant.BRUTE to 10,
                ZombieVariant.SPITTER to 9,
                ZombieVariant.SHOCKER to 8,
                ZombieVariant.NECROMANCER to 3,
                ZombieVariant.HULK to 2,
                ZombieVariant.SKELETAL_JUGGERNAUT to 2,
            )
        }
    }

    /** Returns the next live-evolution variant for [variant] on survival [day], or null if at apex or too early. */
    fun nextEvolutionTarget(variant: ZombieVariant, day: Int, rng: Random): ZombieVariant? {
        if (day < 2) return null
        return when (variant) {
            ZombieVariant.SHAMBLER -> when (rng.nextInt(5)) {
                0 -> ZombieVariant.RUNNER
                1 -> ZombieVariant.GRABBER
                2 -> if (day >= 3) ZombieVariant.BRUTE else ZombieVariant.RUNNER
                3 -> if (day >= 2) ZombieVariant.SPITTER else ZombieVariant.SCREAMER
                else -> if (day >= 2) ZombieVariant.SHOCKER else ZombieVariant.BOOMER
            }
            ZombieVariant.RUNNER -> if (day >= 3) ZombieVariant.BRUTE else null
            ZombieVariant.GRABBER -> if (day >= 3) ZombieVariant.BRUTE else null
            ZombieVariant.BRUTE -> when {
                day >= 5 && rng.nextInt(3) == 0 -> ZombieVariant.SKELETAL_JUGGERNAUT
                day >= 4 -> ZombieVariant.HULK
                else -> null
            }
            ZombieVariant.HULK -> if (day >= 5) ZombieVariant.SKELETAL_JUGGERNAUT else null
            ZombieVariant.SKELETAL_JUGGERNAUT -> null
            else -> if (day >= 5 && rng.nextInt(4) == 0) ZombieVariant.HULK else null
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
            sb.append((z.hp * 10f).roundToInt()).append(',')
            sb.append(z.body.serializeCompact()).append(',')
            sb.append(z.appearanceSeed)
        }
        for (c in corpses.take(40)) {
            sb.append("|C:")
            sb.append(c.variant.id).append(',')
            sb.append((c.x * 10f).roundToInt()).append(',')
            sb.append((c.y * 10f).roundToInt()).append(',')
            sb.append((c.z * 10f).roundToInt()).append(',')
            sb.append(c.yaw.roundToInt()).append(',')
            sb.append(if (c.isPulped) 1 else 0).append(',')
            sb.append(c.reviveTimerSeconds.roundToInt()).append(',')
            sb.append(c.destroyedLimbMask).append(',')
            sb.append(c.appearanceSeed).append(',')
            sb.append(if (c.isDissected) 1 else 0)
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
                val newId = nextId()
                val seed = if (p.size >= 8) (p[7].toIntOrNull() ?: ((newId * 2654435761L) and 0x7FFFL).toInt())
                else ((newId * 2654435761L) and 0x7FFFL).toInt()
                val entity = ZombieEntityState(newId, variant, x, y, z, yaw, hp, appearanceSeed = seed)
                if (p.size >= 7 && p[6].isNotBlank()) {
                    entity.body.deserializeCompact(p[6])
                }
                outZombies.add(entity)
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
                val destroyedMask = if (p.size >= 8) (p[7].toIntOrNull() ?: 0) else 0
                val newId = nextId()
                val seed = if (p.size >= 9) (p[8].toIntOrNull() ?: ((newId * 2654435761L) and 0x7FFFL).toInt())
                else ((newId * 2654435761L) and 0x7FFFL).toInt()
                val dissected = p.size >= 10 && p[9] == "1"
                outCorpses.add(ZombieCorpseState(newId, variant, x, y, z, yaw, pulped, revive, destroyedMask, appearanceSeed = seed, isDissected = dissected))
            }
        }
    }
}
