package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.random.Random

/** Risk classification for a Cataclysm fence climb attempt (drives HUD accent color). */
enum class FenceClimbRisk(val label: String, val accentHex: Long) {
    SAFE("Safe", 0xFF34D399L),
    RISKY("Risky", 0xFFF59E0BL),
    DANGEROUS("Dangerous", 0xFFEF4444L),
}

/** Evaluated fence climb preview for HUD display and timed-action execution. */
data class FenceClimbPreview(
    val fenceX: Int,
    val fenceY: Int,
    val fenceZ: Int,
    val fenceBlockId: Byte,
    val fenceName: String,
    val destX: Int,
    val destY: Int,
    val destZ: Int,
    val dropHeightBelowDest: Int,
    val durationSeconds: Float,
    val successChance: Float, // 0.12f .. 0.98f
    val staminaCost: Float,
    val noiseDb: Float,
    val risk: FenceClimbRisk,
) {
    val successPercent: Int get() = (successChance * 100f).roundToInt().coerceIn(1, 99)
}

/** Result of resolving a Cataclysm fence climb roll at completion. */
data class FenceClimbOutcome(
    val succeeded: Boolean,
    val severeFailure: Boolean,
    val longFall: Boolean,
    val fallDropBlocks: Int,
    val limbDamage: Float,
    val bleedChance: Float,
    val staminaSpent: Float,
    val noiseDb: Float,
    val athleticsXp: Int,
    val parkourXp: Int,
    val summary: String,
    val accentHex: Long,
)

/** Situational ladder proximity & grip state published to the Cataclysm HUD. */
data class LadderHudState(
    val nearLadder: Boolean = false,
    val isGripping: Boolean = false,
    val canClimbUp: Boolean = false,
    val canDescend: Boolean = false,
    val ladderX: Int = 0,
    val ladderY: Int = 0,
    val ladderZ: Int = 0,
)

/**
 * Pure, stateless Cataclysm traversal rules for:
 * 1. Anti-jump fence collision (`FENCE` and `CHAINLINK_FENCE` only)
 * 2. Live timed fence climbing (duration, success odds, standard vs. severe failure + drop check)
 * 3. Situational ladder grip detection & top-edge descent targeting
 */
object CddaTraversalRules {
    /**
     * Effective collision height of wooden and chainlink fences in Cataclysm mode.
     * Exceeds the maximum Athletics-boosted jump apex (~1.99 blocks) so jumping can never
     * clear or perch atop a fence.
     */
    const val CDDA_FENCE_COLLISION_HEIGHT = 2.08f

    /** Drop distance (in blocks) considered a hazardous long fall on a fence slip. */
    const val LONG_FALL_DROP_BLOCKS = 3

    /** Minimum roll margin past the failure threshold required to trigger a severe slip scrape. */
    const val SEVERE_FAIL_MARGIN = 0.28f

    fun isClimbableFence(blockId: Byte): Boolean =
        blockId == BlockId.FENCE || blockId == BlockId.CHAINLINK_FENCE

    fun fenceDisplayName(blockId: Byte): String = when (blockId) {
        BlockId.CHAINLINK_FENCE -> "Chainlink Fence"
        BlockId.FENCE -> "Wooden Fence"
        else -> BlockRegistry.get(blockId).name
    }

    /**
     * Evaluates whether the player at `(px, py, pz)` can climb across the fence at `(fx, fy, fz)`
     * and computes destination landing block, duration, success chance, stamina cost, and noise.
     */
    fun evaluateFenceClimb(
        world: WorldGrid,
        isSolidForMovement: (Int, Int, Int) -> Boolean,
        px: Float,
        py: Float,
        pz: Float,
        fx: Int,
        fy: Int,
        fz: Int,
        skills: PlayerSkills,
        encumbranceRatio: Float,
        staminaRatio: Float,
        pain: Float,
        limbMoveMult: Float,
        hasParkourTrait: Boolean,
        cddaSpeed: Int,
    ): FenceClimbPreview? {
        if (!world.inBounds(fx, fy, fz)) return null
        val fenceId = world.getBlock(fx, fy, fz)
        if (!isClimbableFence(fenceId)) return null

        // Player must be roughly level with the fence and within arm's reach
        val dxToFence = (fx + 0.5f) - px
        val dzToFence = (fz + 0.5f) - pz
        val horizDistSq = dxToFence * dxToFence + dzToFence * dzToFence
        if (horizDistSq > 2.35f * 2.35f) return null
        val dy = fy - floor(py + 0.05f).toInt()
        if (dy !in -1..1) return null

        // Determine cardinal direction across the fence from player's side to far side
        val stepX: Int
        val stepZ: Int
        if (abs(dxToFence) >= abs(dzToFence)) {
            stepX = if (dxToFence >= 0f) 1 else -1
            stepZ = 0
        } else {
            stepX = 0
            stepZ = if (dzToFence >= 0f) 1 else -1
        }
        val destX = fx + stepX
        val destZ = fz + stepZ
        if (!world.inBounds(destX, fy, destZ)) return null

        // Space directly above the fence must allow vaulting over (at least 1 clear block above fence)
        if (world.inBounds(fx, fy + 1, fz) && isSolidForMovement(fx, fy + 1, fz)) return null

        // Find landing floor Y on the far side (level, +1 step up, or down to 4 blocks below)
        var landingY: Int? = null
        for (candY in (fy + 1) downTo (fy - 4)) {
            if (!world.inBounds(destX, candY, destZ) || !world.inBounds(destX, candY + 1, destZ)) continue
            val feetBlocked = isSolidForMovement(destX, candY, destZ)
            val headBlocked = isSolidForMovement(destX, candY + 1, destZ)
            val floorBelow = world.inBounds(destX, candY - 1, destZ) && isSolidForMovement(destX, candY - 1, destZ)
            if (!feetBlocked && !headBlocked && floorBelow) {
                landingY = candY
                break
            }
        }
        val destY = landingY ?: return null
        val dropBelow = (fy - destY).coerceAtLeast(0)

        // Base stats by fence material (Chainlink is taller/trickier than wooden rail fence)
        val isChainlink = fenceId == BlockId.CHAINLINK_FENCE
        val baseDuration = if (isChainlink) 3.1f else 2.2f
        val baseChance = if (isChainlink) 0.72f else 0.84f
        val baseStamina = if (isChainlink) 14f else 10f
        val baseNoise = if (isChainlink) 24f else 16f

        val athleticsLv = skills.getLevel(SkillId.ATHLETICS).coerceIn(0, SkillProgress.MAX_LEVEL)
        val parkourProg = skills.getProficiencyProgress(ProficiencyId.PARKOUR_EXPERT).progress
        val parkourBonus = if (hasParkourTrait) 0.14f else 0f

        val skillChanceBonus = athleticsLv * 0.032f + parkourProg * 0.10f + parkourBonus
        val encPenalty = encumbranceRatio.coerceIn(0f, 1.5f) * 0.34f
        val staminaPenalty = ((0.55f - staminaRatio.coerceIn(0f, 1f)).coerceAtLeast(0f)) * 0.38f
        val painPenalty = (pain.coerceIn(0f, 100f) / 100f) * 0.22f
        val limbPenalty = ((1.0f - limbMoveMult.coerceIn(0.25f, 1f)) * 0.40f)

        val chance = (baseChance + skillChanceBonus - encPenalty - staminaPenalty - painPenalty - limbPenalty)
            .coerceIn(0.12f, 0.98f)

        val speedFactor = (1.0f - athleticsLv * 0.035f - parkourProg * 0.12f - (if (hasParkourTrait) 0.15f else 0f))
            .coerceIn(0.55f, 1.0f)
        val encSlowdown = 1.0f + encumbranceRatio.coerceIn(0f, 1.5f) * 0.35f
        val rawSec = (baseDuration * speedFactor * encSlowdown).coerceIn(1.35f, 6.5f)
        val duration = CddaMovementAndTime.scaleDurationForSpeed(rawSec, cddaSpeed).coerceIn(1.25f, 7.5f)

        val risk = when {
            chance >= 0.78f && dropBelow < LONG_FALL_DROP_BLOCKS -> FenceClimbRisk.SAFE
            chance >= 0.50f -> FenceClimbRisk.RISKY
            else -> FenceClimbRisk.DANGEROUS
        }

        return FenceClimbPreview(
            fenceX = fx,
            fenceY = fy,
            fenceZ = fz,
            fenceBlockId = fenceId,
            fenceName = fenceDisplayName(fenceId),
            destX = destX,
            destY = destY,
            destZ = destZ,
            dropHeightBelowDest = dropBelow,
            durationSeconds = duration,
            successChance = chance,
            staminaCost = baseStamina + encumbranceRatio.coerceIn(0f, 1.5f) * 6f,
            noiseDb = baseNoise,
            risk = risk,
        )
    }

    /**
     * Resolves a completed fence climb roll.
     * - Standard failure: slips back onto near side with clatter noise & stamina drain (0 HP damage).
     * - Severe failure (`roll > successChance + SEVERE_FAIL_MARGIN`) OR long fall (`nearDropBlocks >= 3`):
     *   also inflicts minor limb scrape/bruise or fall damage.
     */
    fun resolveFenceClimb(
        preview: FenceClimbPreview,
        nearSideDropBlocks: Int,
        roll: Float,
    ): FenceClimbOutcome {
        val clampedRoll = roll.coerceIn(0f, 0.9999f)
        if (clampedRoll < preview.successChance) {
            return FenceClimbOutcome(
                succeeded = true,
                severeFailure = false,
                longFall = false,
                fallDropBlocks = 0,
                limbDamage = 0f,
                bleedChance = 0f,
                staminaSpent = preview.staminaCost,
                noiseDb = preview.noiseDb,
                athleticsXp = if (preview.fenceBlockId == BlockId.CHAINLINK_FENCE) 18 else 12,
                parkourXp = if (preview.fenceBlockId == BlockId.CHAINLINK_FENCE) 14 else 10,
                summary = "Climbed over ${preview.fenceName}",
                accentHex = 0xFF34D399L,
            )
        }

        val failMargin = clampedRoll - preview.successChance
        val longFall = nearSideDropBlocks >= LONG_FALL_DROP_BLOCKS
        val severeFailure = failMargin >= SEVERE_FAIL_MARGIN
        val limbDamage = when {
            longFall -> (2.0f + (nearSideDropBlocks - LONG_FALL_DROP_BLOCKS) * 1.4f).coerceAtMost(7.5f)
            severeFailure -> if (preview.fenceBlockId == BlockId.CHAINLINK_FENCE) 2.2f else 1.5f
            else -> 0f
        }
        val bleedChance = when {
            severeFailure && preview.fenceBlockId == BlockId.CHAINLINK_FENCE -> 0.40f
            severeFailure -> 0.18f
            else -> 0f
        }
        val summary = when {
            longFall -> "Lost footing on ${preview.fenceName} and fell $nearSideDropBlocks blocks!"
            severeFailure -> "Slipped badly on ${preview.fenceName} and scraped a limb!"
            else -> "Slipped back off ${preview.fenceName} with a loud clatter!"
        }
        return FenceClimbOutcome(
            succeeded = false,
            severeFailure = severeFailure,
            longFall = longFall,
            fallDropBlocks = if (longFall) nearSideDropBlocks else 0,
            limbDamage = limbDamage,
            bleedChance = bleedChance,
            staminaSpent = preview.staminaCost * 1.35f,
            noiseDb = preview.noiseDb + 16f,
            athleticsXp = 6,
            parkourXp = 4,
            summary = summary,
            accentHex = if (severeFailure || longFall) 0xFFEF4444L else 0xFFF59E0BL,
        )
    }

    /** Convenience overload using a [Random] source. */
    fun resolveFenceClimb(preview: FenceClimbPreview, nearSideDropBlocks: Int, rng: Random): FenceClimbOutcome =
        resolveFenceClimb(preview, nearSideDropBlocks, rng.nextFloat())

    /**
     * Measures how many open air blocks sit immediately beneath `(x, startY, z)` to detect
     * hazardous drop-offs if a survivor slips while climbing a fence.
     */
    fun dropBlocksBelow(world: WorldGrid, isSolidForMovement: (Int, Int, Int) -> Boolean, x: Int, startY: Int, z: Int): Int {
        var drop = 0
        var cy = startY - 1
        while (drop < 8 && world.inBounds(x, cy, z) && !isSolidForMovement(x, cy, z)) {
            drop++
            cy--
        }
        return drop
    }

    /** Safe landing target when climbing off the top of a ladder column. */
    data class LadderTopExit(
        val destX: Float,
        val destY: Float,
        val destZ: Float,
        val topLadderY: Int,
    )

    /**
     * Locates the best reachable ladder block for Cataclysm's situational Grip Ladder toggle:
     * 1. Current feet or body block
     * 2. Directly below feet (standing at the top lip of a ladder shaft), or 2 blocks below feet
     *    through a non-solid hatch/air opening (e.g. open manhole or roof hatch)
     * 3. Adjacent horizontal block at feet, body, 1-below-feet, or 2-below-feet through a passable hatch
     */
    fun findReachableLadder(
        world: WorldGrid,
        px: Float,
        py: Float,
        pz: Float,
        isSolidForMovement: (Int, Int, Int) -> Boolean = { x, y, z -> BlockRegistry.isSolid(world.getBlock(x, y, z)) },
    ): Triple<Int, Int, Int>? {
        val bx = floor(px).toInt()
        val by = floor(py + 0.05f).toInt()
        val bz = floor(pz).toInt()

        fun isLadder(x: Int, y: Int, z: Int): Boolean =
            world.inBounds(x, y, z) && world.getBlock(x, y, z) == BlockId.LADDER

        fun isPassable(x: Int, y: Int, z: Int): Boolean =
            world.inBounds(x, y, z) && !isSolidForMovement(x, y, z)

        if (isLadder(bx, by, bz)) return Triple(bx, by, bz)
        if (isLadder(bx, by + 1, bz)) return Triple(bx, by + 1, bz)
        if (isLadder(bx, by - 1, bz)) return Triple(bx, by - 1, bz)
        if (isPassable(bx, by - 1, bz) && isLadder(bx, by - 2, bz)) return Triple(bx, by - 2, bz)

        var best: Triple<Int, Int, Int>? = null
        var bestDistSq = Float.MAX_VALUE
        val offsets = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1),
        )
        for (off in offsets) {
            val nx = bx + off[0]
            val nz = bz + off[1]
            val ddx = (nx + 0.5f) - px
            val ddz = (nz + 0.5f) - pz
            val distSq = ddx * ddx + ddz * ddz
            if (distSq > 1.35f * 1.35f || distSq >= bestDistSq) continue
            var matched = false
            for (ny in intArrayOf(by, by + 1, by - 1)) {
                if (isLadder(nx, ny, nz)) {
                    bestDistSq = distSq
                    best = Triple(nx, ny, nz)
                    matched = true
                    break
                }
            }
            if (!matched && isPassable(nx, by - 1, nz) && isLadder(nx, by - 2, nz)) {
                bestDistSq = distSq
                best = Triple(nx, by - 2, nz)
            }
        }
        return best
    }

    /** Walks upward along a contiguous vertical column of [BlockId.LADDER] blocks to find its top rung Y. */
    fun findTopOfLadderColumn(world: WorldGrid, lx: Int, startY: Int, lz: Int): Int {
        var topY = startY
        var steps = 0
        while (steps < 64 && world.inBounds(lx, topY + 1, lz) && world.getBlock(lx, topY + 1, lz) == BlockId.LADDER) {
            topY++
            steps++
        }
        return topY
    }

    /**
     * Finds the best safe adjacent landing cell at the top of a ladder ending at ([ladderX], [topLadderY], [ladderZ]).
     *
     * Supports both:
     * - Standard wall / basement ladders (`exitY = topLadderY + 1`, adjacent solid ledge at `y = topLadderY`)
     * - Hatch / manhole shafts (`exitY = topLadderY + 2`, passable opening at `topLadderY + 1` surrounded by
     *   walkable rim blocks at `y = topLadderY + 1`)
     *
     * Ranks valid exits by alignment with ([preferDirX], [preferDirZ]) (movement stick or camera forward).
     */
    fun findLadderTopExit(
        world: WorldGrid,
        isSolidForMovement: (Int, Int, Int) -> Boolean,
        supportTopAt: (Int, Int, Int) -> Float?,
        collidesPlayerAt: (Float, Float, Float) -> Boolean,
        ladderX: Int,
        topLadderY: Int,
        ladderZ: Int,
        preferDirX: Float,
        preferDirZ: Float,
    ): LadderTopExit? {
        val offsets = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1),
        )

        fun scanLevel(floorBlockY: Int): LadderTopExit? {
            val shaftTopY = (floorBlockY + 1).toFloat()
            if (collidesPlayerAt(ladderX + 0.5f, shaftTopY, ladderZ + 0.5f)) return null
            var bestExit: LadderTopExit? = null
            var bestScore = Float.NEGATIVE_INFINITY
            for (off in offsets) {
                val nx = ladderX + off[0]
                val nz = ladderZ + off[1]
                if (!world.inBounds(nx, floorBlockY, nz)) continue
                if (!isSolidForMovement(nx, floorBlockY, nz)) continue
                val floorBlock = world.getBlock(nx, floorBlockY, nz)
                if (isClimbableFence(floorBlock)) continue
                val destY = supportTopAt(nx, floorBlockY, nz) ?: continue
                if (destY < floorBlockY + 0.45f) continue
                val destX = nx + 0.5f
                val destZ = nz + 0.5f
                if (collidesPlayerAt(destX, destY, destZ)) continue
                val dot = off[0] * preferDirX + off[1] * preferDirZ
                if (dot > bestScore) {
                    bestScore = dot
                    bestExit = LadderTopExit(destX = destX, destY = destY, destZ = destZ, topLadderY = topLadderY)
                }
            }
            return bestExit
        }

        // 1. Standard wall / basement top ledge (walkable top of adjacent block at y = topLadderY)
        scanLevel(topLadderY)?.let { return it }

        // 2. Manhole / roof-hatch shaft opening at y = topLadderY + 1 (walkable deck at Y = topLadderY + 2)
        val hatchY = topLadderY + 1
        if (world.inBounds(ladderX, hatchY, ladderZ) &&
            !isSolidForMovement(ladderX, hatchY, ladderZ) &&
            !collidesPlayerAt(ladderX + 0.5f, hatchY.toFloat(), ladderZ + 0.5f)
        ) {
            scanLevel(hatchY)?.let { return it }
        }

        return null
    }
}
