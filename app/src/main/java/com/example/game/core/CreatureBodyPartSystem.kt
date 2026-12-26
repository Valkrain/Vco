package com.example.game.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Anatomical archetype that maps the 6 unified [LimbZone] slots to creature-appropriate segment names. */
enum class CreatureAnatomy {
    HUMANOID,
    QUADRUPED,
    AVIAN,
    AQUATIC,
    DRAGON;

    fun labelFor(zone: LimbZone): String = when (this) {
        HUMANOID -> zone.label
        QUADRUPED -> when (zone) {
            LimbZone.HEAD -> "Head"
            LimbZone.TORSO -> "Torso"
            LimbZone.LEFT_ARM -> "Front L.Leg"
            LimbZone.RIGHT_ARM -> "Front R.Leg"
            LimbZone.LEFT_LEG -> "Hind L.Leg"
            LimbZone.RIGHT_LEG -> "Hind R.Leg"
        }
        AVIAN -> when (zone) {
            LimbZone.HEAD -> "Head"
            LimbZone.TORSO -> "Body"
            LimbZone.LEFT_ARM -> "Left Wing"
            LimbZone.RIGHT_ARM -> "Right Wing"
            LimbZone.LEFT_LEG -> "Left Leg"
            LimbZone.RIGHT_LEG -> "Right Leg"
        }
        AQUATIC -> when (zone) {
            LimbZone.HEAD -> "Head"
            LimbZone.TORSO -> "Body"
            LimbZone.LEFT_ARM -> "Left Fin"
            LimbZone.RIGHT_ARM -> "Right Fin"
            LimbZone.LEFT_LEG -> "Tail"
            LimbZone.RIGHT_LEG -> "Fluke"
        }
        DRAGON -> when (zone) {
            LimbZone.HEAD -> "Head"
            LimbZone.TORSO -> "Torso"
            LimbZone.LEFT_ARM -> "Left Wing"
            LimbZone.RIGHT_ARM -> "Right Wing"
            LimbZone.LEFT_LEG -> "Left Claw"
            LimbZone.RIGHT_LEG -> "Right Claw"
        }
    }

    fun shortLabelFor(zone: LimbZone): String = when (this) {
        HUMANOID -> zone.shortLabel
        QUADRUPED -> when (zone) {
            LimbZone.HEAD -> "HD"
            LimbZone.TORSO -> "TO"
            LimbZone.LEFT_ARM -> "FL"
            LimbZone.RIGHT_ARM -> "FR"
            LimbZone.LEFT_LEG -> "HL"
            LimbZone.RIGHT_LEG -> "HR"
        }
        AVIAN -> when (zone) {
            LimbZone.HEAD -> "HD"
            LimbZone.TORSO -> "BD"
            LimbZone.LEFT_ARM -> "LW"
            LimbZone.RIGHT_ARM -> "RW"
            LimbZone.LEFT_LEG -> "LL"
            LimbZone.RIGHT_LEG -> "RL"
        }
        AQUATIC -> when (zone) {
            LimbZone.HEAD -> "HD"
            LimbZone.TORSO -> "BD"
            LimbZone.LEFT_ARM -> "LF"
            LimbZone.RIGHT_ARM -> "RF"
            LimbZone.LEFT_LEG -> "TL"
            LimbZone.RIGHT_LEG -> "FK"
        }
        DRAGON -> when (zone) {
            LimbZone.HEAD -> "HD"
            LimbZone.TORSO -> "TO"
            LimbZone.LEFT_ARM -> "LW"
            LimbZone.RIGHT_ARM -> "RW"
            LimbZone.LEFT_LEG -> "LC"
            LimbZone.RIGHT_LEG -> "RC"
        }
    }

    companion object {
        fun forAnimalBodyType(bodyType: BodyType): CreatureAnatomy = when (bodyType) {
            BodyType.LIVESTOCK, BodyType.BEAR, BodyType.AMPHIBIAN -> QUADRUPED
            BodyType.BIRD -> AVIAN
            BodyType.SWIMMER -> AQUATIC
        }
    }
}

/** Health tier of an individual creature body segment. */
enum class SegmentCondition(val accentHex: Long) {
    HEALTHY(0xFF34D399),
    INJURED(0xFFF59E0B),
    DESTROYED(0xFF64748B),
}

/** Mutable-free snapshot of one segment on a creature. */
data class BodySegmentState(
    val zone: LimbZone,
    val currentHp: Float,
    val maxHp: Float,
    val destroyed: Boolean = false,
) {
    val ratio: Float get() = if (maxHp > 0f) (currentHp / maxHp).coerceIn(0f, 1f) else 0f
    val isInjured: Boolean get() = !destroyed && ratio < INJURED_THRESHOLD
    val isSeverelyInjured: Boolean get() = !destroyed && ratio < SEVERE_THRESHOLD
    val condition: SegmentCondition
        get() = when {
            destroyed -> SegmentCondition.DESTROYED
            isInjured -> SegmentCondition.INJURED
            else -> SegmentCondition.HEALTHY
        }

    companion object {
        const val INJURED_THRESHOLD = 0.68f
        const val SEVERE_THRESHOLD = 0.34f
    }
}

/** Result returned whenever damage strikes a creature body segment. */
data class SegmentHitResult(
    val zone: LimbZone,
    val zoneLabel: String,
    val segmentDamage: Float,
    val effectiveTotalDamage: Float,
    val newlyInjured: Boolean,
    val newlyDestroyed: Boolean,
    val fatalSegmentDestroyed: Boolean,
    val becameCrawler: Boolean,
)

/** Compact HUD projection for one body segment pill on the aimed creature card. */
data class TargetedSegmentHud(
    val zone: LimbZone,
    val shortLabel: String,
    val condition: SegmentCondition,
    val hpRatio: Float,
)

/** Compact HUD projection of the creature the player is aiming at or just struck. */
data class TargetedCreatureHudState(
    val name: String,
    val hp: Float,
    val maxHp: Float,
    val isMonster: Boolean,
    val isCrawler: Boolean,
    val accentHex: Long,
    val lastHitLabel: String = "",
    val segments: List<TargetedSegmentHud> = emptyList(),
)

/**
 * Unified 6-segment anatomical health model for all non-player creatures (wildlife and monsters).
 *
 * - On **wildlife** (`allowDestruction = false`), every body segment can be injured and crippled
 *   down to low HP (slowing movement, flapping, swimming, or turning), but never severed/destroyed.
 * - On **monsters** (`allowDestruction = true` — Zombies, Tier Bosses, Ender Void Dragon),
 *   individual segments can be injured AND destroyed/severed, triggering crawler states,
 *   weakened attacks, disabled grabs, crippled flight, or decapitation/vital core kills.
 */
class CreatureBodyState(
    val maxTotalHp: Float,
    val anatomy: CreatureAnatomy,
    val allowDestruction: Boolean,
    val headDestructionIsFatal: Boolean = allowDestruction,
) {
    private val segmentMap = LinkedHashMap<LimbZone, BodySegmentState>(6)

    init {
        resetFull(maxTotalHp)
    }

    fun resetFull(newMaxTotalHp: Float = maxTotalHp) {
        val safeTotal = newMaxTotalHp.coerceAtLeast(2f)
        for (zone in LimbZone.entries) {
            val segMax = segmentMaxHpFor(zone, safeTotal)
            segmentMap[zone] = BodySegmentState(zone = zone, currentHp = segMax, maxHp = segMax, destroyed = false)
        }
    }

    private fun segmentMaxHpFor(zone: LimbZone, totalHp: Float): Float {
        val frac = when (zone) {
            LimbZone.HEAD -> if (headDestructionIsFatal) 0.42f else 0.34f
            LimbZone.TORSO -> 0.78f
            LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM -> 0.34f
            LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG -> 0.34f
        }
        return (totalHp * frac).coerceAtLeast(2.0f)
    }

    fun segment(zone: LimbZone): BodySegmentState =
        segmentMap[zone] ?: BodySegmentState(zone, 2f, 2f, destroyed = false)

    fun allSegments(): List<BodySegmentState> = LimbZone.entries.map { segment(it) }

    fun isDestroyed(zone: LimbZone): Boolean = allowDestruction && segment(zone).destroyed

    fun isInjured(zone: LimbZone): Boolean = segment(zone).isInjured

    fun isSeverelyInjured(zone: LimbZone): Boolean = segment(zone).isSeverelyInjured

    fun anyInjuredOrDestroyed(): Boolean = segmentMap.values.any { it.isInjured || it.destroyed }

    fun destroyedCount(): Int = if (!allowDestruction) 0 else segmentMap.values.count { it.destroyed }

    /** True when a monster has lost both legs and is reduced to crawling along the ground. */
    fun isCrawler(): Boolean =
        allowDestruction &&
            anatomy == CreatureAnatomy.HUMANOID &&
            isDestroyed(LimbZone.LEFT_LEG) &&
            isDestroyed(LimbZone.RIGHT_LEG)

    /** True when a Grabber still has at least one intact arm to latch onto the player. */
    fun canGrab(): Boolean = !(isDestroyed(LimbZone.LEFT_ARM) && isDestroyed(LimbZone.RIGHT_ARM))

    /** Movement speed multiplier driven by injured/destroyed legs (and front limbs on quadrupeds, tail/fins on swimmers). */
    fun speedMultiplier(): Float {
        if (isCrawler()) return 0.24f
        var mult = 1.0f
        when (anatomy) {
            CreatureAnatomy.HUMANOID -> {
                for (leg in listOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG)) {
                    val s = segment(leg)
                    mult -= when {
                        s.destroyed -> 0.36f
                        s.isSeverelyInjured -> 0.24f
                        s.isInjured -> 0.14f
                        else -> 0f
                    }
                }
            }
            CreatureAnatomy.QUADRUPED -> {
                for (limb in listOf(LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM, LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG)) {
                    val s = segment(limb)
                    mult -= when {
                        s.destroyed -> 0.22f
                        s.isSeverelyInjured -> 0.15f
                        s.isInjured -> 0.09f
                        else -> 0f
                    }
                }
            }
            CreatureAnatomy.AVIAN -> {
                for (leg in listOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG)) {
                    val s = segment(leg)
                    mult -= when {
                        s.destroyed -> 0.32f
                        s.isSeverelyInjured -> 0.22f
                        s.isInjured -> 0.12f
                        else -> 0f
                    }
                }
            }
            CreatureAnatomy.AQUATIC -> {
                for (tail in listOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG)) {
                    val s = segment(tail)
                    mult -= if (s.isSeverelyInjured) 0.24f else if (s.isInjured) 0.14f else 0f
                }
                for (fin in listOf(LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM)) {
                    val s = segment(fin)
                    mult -= if (s.isSeverelyInjured) 0.12f else if (s.isInjured) 0.07f else 0f
                }
            }
            CreatureAnatomy.DRAGON -> {
                return wingEfficiency()
            }
        }
        val minFloor = if (allowDestruction) 0.24f else 0.36f
        return mult.coerceIn(minFloor, 1.0f)
    }

    /** Wing flight/flutter efficiency for dragons and birds. */
    fun wingEfficiency(): Float {
        var mult = 1.0f
        for (wing in listOf(LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM)) {
            val s = segment(wing)
            mult -= when {
                s.destroyed -> 0.38f
                s.isSeverelyInjured -> 0.22f
                s.isInjured -> 0.12f
                else -> 0f
            }
        }
        return mult.coerceIn(0.24f, 1.0f)
    }

    /** Melee/bash attack power multiplier from arm/claw/wing and head integrity. */
    fun attackDamageMultiplier(): Float {
        var mult = 1.0f
        val primaryLimbs = if (anatomy == CreatureAnatomy.DRAGON) {
            listOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG)
        } else {
            listOf(LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM)
        }
        for (limb in primaryLimbs) {
            val s = segment(limb)
            mult -= when {
                s.destroyed -> 0.30f
                s.isSeverelyInjured -> 0.16f
                s.isInjured -> 0.08f
                else -> 0f
            }
        }
        val head = segment(LimbZone.HEAD)
        if (head.destroyed) mult -= 0.18f
        else if (head.isInjured) mult -= 0.08f
        return mult.coerceIn(0.32f, 1.0f)
    }

    /** Vision/detection multiplier when a creature's head is injured or destroyed. */
    fun sightMultiplier(): Float {
        val head = segment(LimbZone.HEAD)
        return when {
            head.destroyed -> 0.25f
            head.isSeverelyInjured -> 0.55f
            head.isInjured -> 0.78f
            else -> 1.0f
        }
    }

    /**
     * Applies localized hit damage to [requestedZone].
     * If [requestedZone] is already destroyed on a monster, damage redirects to [LimbZone.TORSO].
     */
    fun applyHit(
        requestedZone: LimbZone,
        rawDamage: Float,
        isCrit: Boolean = false,
    ): SegmentHitResult {
        val safeRaw = rawDamage.coerceAtLeast(0.1f)
        val zone = if (allowDestruction && isDestroyed(requestedZone) && requestedZone != LimbZone.TORSO) {
            LimbZone.TORSO
        } else {
            requestedZone
        }
        val prev = segment(zone)
        val wasCrawler = isCrawler()
        val segDmg = safeRaw * (if (isCrit) 1.35f else 1.0f)

        val nextHp: Float
        val nowDestroyed: Boolean
        if (allowDestruction) {
            nextHp = (prev.currentHp - segDmg).coerceAtLeast(0f)
            nowDestroyed = prev.destroyed || nextHp <= 0.01f
        } else {
            // Wildlife segments can be injured/crippled down to a low floor, never destroyed/severed.
            val wildlifeFloor = (prev.maxHp * 0.08f).coerceAtLeast(0.15f)
            nextHp = (prev.currentHp - segDmg).coerceAtLeast(wildlifeFloor)
            nowDestroyed = false
        }

        val updated = prev.copy(currentHp = nextHp, destroyed = nowDestroyed)
        segmentMap[zone] = updated

        val newlyDestroyed = allowDestruction && !prev.destroyed && updated.destroyed
        val newlyInjured = !prev.isInjured && !prev.destroyed && updated.isInjured
        val becameCrawler = !wasCrawler && isCrawler()
        val fatalDestroyed = newlyDestroyed && (
            zone == LimbZone.TORSO ||
                (zone == LimbZone.HEAD && headDestructionIsFatal)
            )

        // Head shots deal bonus vital HP damage; non-boss monster head destruction deals bonus shock damage
        val totalMult = when {
            zone == LimbZone.HEAD && newlyDestroyed && !headDestructionIsFatal -> 1.85f
            zone == LimbZone.HEAD -> if (allowDestruction) 1.35f else 1.25f
            newlyDestroyed -> 1.15f
            else -> 1.0f
        }
        return SegmentHitResult(
            zone = zone,
            zoneLabel = anatomy.labelFor(zone),
            segmentDamage = segDmg,
            effectiveTotalDamage = safeRaw * totalMult,
            newlyInjured = newlyInjured,
            newlyDestroyed = newlyDestroyed,
            fatalSegmentDestroyed = fatalDestroyed,
            becameCrawler = becameCrawler,
        )
    }

    /** Bitmask of destroyed segments (bit ordinal of [LimbZone]), always 0 on wildlife. */
    fun destroyedMask(): Int {
        if (!allowDestruction) return 0
        var mask = 0
        for (zone in LimbZone.entries) {
            if (segment(zone).destroyed) mask = mask or (1 shl zone.ordinal)
        }
        return mask
    }

    /** Restores destroyed limbs (e.g., on reanimated zombie corpse or save load). */
    fun applyDestroyedMask(mask: Int, intactRatio: Float = 1.0f) {
        if (!allowDestruction) return
        val clampedRatio = intactRatio.coerceIn(0.25f, 1.0f)
        for (zone in LimbZone.entries) {
            val seg = segment(zone)
            val isGone = (mask and (1 shl zone.ordinal)) != 0
            segmentMap[zone] = if (isGone) {
                seg.copy(currentHp = 0f, destroyed = true)
            } else {
                seg.copy(currentHp = seg.maxHp * clampedRatio, destroyed = false)
            }
        }
    }

    /** Compact 6-segment encoding `<hpTenths*>` or `X` for destroyed, separated by `.`. */
    fun serializeCompact(): String = LimbZone.entries.joinToString(".") { zone ->
        val s = segment(zone)
        if (s.destroyed) "X" else (s.currentHp * 10f).roundToInt().coerceAtLeast(1).toString()
    }

    fun deserializeCompact(encoded: String?) {
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split('.')
        if (parts.size < LimbZone.entries.size) return
        for (zone in LimbZone.entries) {
            val token = parts[zone.ordinal]
            val base = segment(zone)
            if (token == "X" && allowDestruction) {
                segmentMap[zone] = base.copy(currentHp = 0f, destroyed = true)
            } else {
                val hp = ((token.toIntOrNull() ?: (base.maxHp * 10f).roundToInt()) / 10f)
                    .coerceIn(if (allowDestruction) 0f else base.maxHp * 0.08f, base.maxHp)
                segmentMap[zone] = base.copy(currentHp = hp, destroyed = allowDestruction && hp <= 0.01f)
            }
        }
    }

    fun toHudState(
        name: String,
        hp: Float,
        maxHp: Float,
        accentHex: Long,
        lastHitLabel: String = "",
    ): TargetedCreatureHudState = TargetedCreatureHudState(
        name = name,
        hp = hp.coerceAtLeast(0f),
        maxHp = maxHp.coerceAtLeast(1f),
        isMonster = allowDestruction,
        isCrawler = isCrawler(),
        accentHex = accentHex,
        lastHitLabel = lastHitLabel,
        segments = LimbZone.entries.map { zone ->
            val seg = segment(zone)
            TargetedSegmentHud(
                zone = zone,
                shortLabel = anatomy.shortLabelFor(zone),
                condition = seg.condition,
                hpRatio = seg.ratio,
            )
        },
    )
}

/**
 * Geometric hit-localization helper mapping world-space impact coordinates or player aim rays
 * into anatomical [LimbZone] targets based on creature height, facing yaw, and anatomy.
 */
object CreatureBodyPartMath {
    fun pickZoneFromHit(
        hitX: Float,
        hitY: Float,
        hitZ: Float,
        entityX: Float,
        entityY: Float,
        entityZ: Float,
        entityYawDeg: Float,
        entityHeight: Float,
        anatomy: CreatureAnatomy,
        isCrawler: Boolean = false,
        entityWidth: Float = 0.8f,
    ): LimbZone {
        val safeH = entityHeight.coerceAtLeast(0.4f)
        val safeW = entityWidth.coerceAtLeast(0.4f)
        val hNorm = ((hitY - entityY) / safeH).coerceIn(0f, 1f)
        val dx = hitX - entityX
        val dz = hitZ - entityZ
        val yawRad = Math.toRadians(entityYawDeg.toDouble()).toFloat()
        // Entity forward vector is (sin(yaw), -cos(yaw)); right vector is (cos(yaw), sin(yaw))
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)
        val fwd = dx * fwdX + dz * fwdZ
        val lat = dx * rightX + dz * rightZ

        return when (anatomy) {
            CreatureAnatomy.HUMANOID -> {
                if (isCrawler) {
                    when {
                        hNorm >= 0.56f || fwd >= safeW * 0.25f -> LimbZone.HEAD
                        abs(lat) >= safeW * 0.22f -> if (lat < 0f) LimbZone.LEFT_ARM else LimbZone.RIGHT_ARM
                        else -> LimbZone.TORSO
                    }
                } else {
                    when {
                        hNorm >= 0.74f -> LimbZone.HEAD
                        hNorm <= 0.37f -> if (lat < 0f) LimbZone.LEFT_LEG else LimbZone.RIGHT_LEG
                        abs(lat) >= safeW * 0.24f -> if (lat < 0f) LimbZone.LEFT_ARM else LimbZone.RIGHT_ARM
                        else -> LimbZone.TORSO
                    }
                }
            }
            CreatureAnatomy.DRAGON -> {
                when {
                    abs(lat) >= 1.10f -> if (lat < 0f) LimbZone.LEFT_ARM else LimbZone.RIGHT_ARM
                    fwd >= 1.25f -> LimbZone.HEAD
                    hNorm <= 0.30f -> if (lat < 0f) LimbZone.LEFT_LEG else LimbZone.RIGHT_LEG
                    else -> LimbZone.TORSO
                }
            }
            CreatureAnatomy.QUADRUPED -> {
                when {
                    fwd >= safeW * 0.24f && hNorm >= 0.44f -> LimbZone.HEAD
                    hNorm <= 0.38f -> {
                        if (fwd >= 0f) {
                            if (lat < 0f) LimbZone.LEFT_ARM else LimbZone.RIGHT_ARM
                        } else {
                            if (lat < 0f) LimbZone.LEFT_LEG else LimbZone.RIGHT_LEG
                        }
                    }
                    else -> LimbZone.TORSO
                }
            }
            CreatureAnatomy.AVIAN -> {
                when {
                    hNorm >= 0.68f -> LimbZone.HEAD
                    hNorm <= 0.34f -> if (lat < 0f) LimbZone.LEFT_LEG else LimbZone.RIGHT_LEG
                    abs(lat) >= safeW * 0.22f -> if (lat < 0f) LimbZone.LEFT_ARM else LimbZone.RIGHT_ARM
                    else -> LimbZone.TORSO
                }
            }
            CreatureAnatomy.AQUATIC -> {
                when {
                    fwd >= safeW * 0.22f -> LimbZone.HEAD
                    fwd <= -safeW * 0.22f -> if (fwd <= -safeW * 0.52f) LimbZone.RIGHT_LEG else LimbZone.LEFT_LEG
                    abs(lat) >= safeW * 0.24f -> if (lat < 0f) LimbZone.LEFT_ARM else LimbZone.RIGHT_ARM
                    else -> LimbZone.TORSO
                }
            }
        }
    }

    /** Projects an aim ray onto the creature's distance plane and resolves the targeted [LimbZone]. */
    fun pickZoneFromRay(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        entityX: Float,
        entityY: Float,
        entityZ: Float,
        entityYawDeg: Float,
        entityHeight: Float,
        anatomy: CreatureAnatomy,
        isCrawler: Boolean = false,
        entityWidth: Float = 0.8f,
    ): LimbZone {
        val centerY = entityY + entityHeight * 0.5f
        val vx = entityX - ox
        val vy = centerY - oy
        val vz = entityZ - oz
        val rayLenSq = (dx * dx + dy * dy + dz * dz).coerceAtLeast(0.0001f)
        val t = ((vx * dx + vy * dy + vz * dz) / rayLenSq).coerceAtLeast(0.1f)
        val hx = ox + dx * t
        val hy = oy + dy * t
        val hz = oz + dz * t
        return pickZoneFromHit(
            hitX = hx,
            hitY = hy,
            hitZ = hz,
            entityX = entityX,
            entityY = entityY,
            entityZ = entityZ,
            entityYawDeg = entityYawDeg,
            entityHeight = entityHeight,
            anatomy = anatomy,
            isCrawler = isCrawler,
            entityWidth = entityWidth,
        )
    }

    /** Weighted random limb fallback for splash/explosion/trap hits. */
    fun pickExplosionZone(rng: Random, preferLowerBody: Boolean = false): LimbZone {
        val r = rng.nextInt(100)
        return if (preferLowerBody) {
            when {
                r < 38 -> LimbZone.LEFT_LEG
                r < 76 -> LimbZone.RIGHT_LEG
                r < 90 -> LimbZone.TORSO
                else -> LimbZone.LEFT_ARM
            }
        } else {
            when {
                r < 28 -> LimbZone.TORSO
                r < 48 -> LimbZone.LEFT_LEG
                r < 68 -> LimbZone.RIGHT_LEG
                r < 81 -> LimbZone.LEFT_ARM
                r < 94 -> LimbZone.RIGHT_ARM
                else -> LimbZone.HEAD
            }
        }
    }
}
