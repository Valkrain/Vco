package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

enum class TerminalState {
    UNHACKED,
    HACKED,
    LOCKED_OUT,
}

data class TerminalHackPreview(
    val spec: SkillActionSpec,
    val successChance: Float,
    val durationSeconds: Float,
    val missingProficiencies: List<ProficiencyId>,
) {
    val successPercent: Int get() = (successChance * 100f).roundToInt().coerceIn(0, 100)
}

data class TerminalHackOutcome(
    val succeeded: Boolean,
    val preview: TerminalHackPreview,
    val skillXpGain: Int,
    val profXpGains: Map<ProficiencyId, Int>,
    val lockoutSeconds: Float,
)

/**
 * Pure, deterministic rules for Phase 3 `COMPUTER_TERMINAL` props.
 * Standing rule: failed hacks NEVER lower XP or levels — they apply a brief lockout cooldown
 * and award smaller positive Computers & proficiency XP.
 */
object CddaTerminalSystem {
    const val LOCKOUT_DURATION_SECONDS = 12f

    fun specForTerminal(district: UrbanDistrict): SkillActionSpec {
        val difficulty = when (district) {
            UrbanDistrict.INDUSTRIAL -> 3
            UrbanDistrict.COMMERCIAL -> 2
            else -> 2
        }
        return SkillActionSpec(
            skill = SkillId.COMPUTERS,
            difficulty = difficulty,
            requiredProficiencies = listOf(ProficiencyId.SYSTEM_HACKING, ProficiencyId.SECURITY_BYPASS),
            successSkillXp = 46,
            failSkillXp = 12,
            successProfXp = 30,
            failProfXp = 10,
        )
    }

    fun stateAt(
        coord: ContainerCoord,
        unlocked: Set<ContainerCoord>,
        lockouts: Map<ContainerCoord, Float>,
    ): TerminalState = when {
        coord in unlocked -> TerminalState.HACKED
        (lockouts[coord] ?: 0f) > 0f -> TerminalState.LOCKED_OUT
        else -> TerminalState.UNHACKED
    }

    fun previewHack(district: UrbanDistrict, skills: PlayerSkills): TerminalHackPreview {
        val spec = specForTerminal(district)
        val base = SkillActionResolver.preview(spec, skills)
        val hackProg = skills.getProficiencyProgress(ProficiencyId.SYSTEM_HACKING).progress
        val chance = (base.successChance + hackProg * 0.08f).coerceIn(0.22f, 0.98f)
        val baseDuration = 3.2f + (spec.difficulty - 1) * 0.45f
        val profPenalty = base.missingProficiencies.size * 0.45f
        val lvSpeed = (1.0f - skills.getLevel(SkillId.COMPUTERS) * 0.05f - hackProg * 0.14f).coerceIn(0.55f, 1.0f)
        val duration = ((baseDuration + profPenalty) * lvSpeed).coerceIn(1.3f, 5.4f)
        return TerminalHackPreview(
            spec = spec,
            successChance = chance,
            durationSeconds = duration,
            missingProficiencies = base.missingProficiencies,
        )
    }

    fun resolveHack(preview: TerminalHackPreview, rng: Random): TerminalHackOutcome {
        val succeeded = rng.nextFloat() < preview.successChance
        val skillGain = if (succeeded) preview.spec.successSkillXp.coerceAtLeast(1) else preview.spec.failSkillXp.coerceAtLeast(1)
        val profEach = if (succeeded) preview.spec.successProfXp.coerceAtLeast(1) else preview.spec.failProfXp.coerceAtLeast(1)
        val profGains = LinkedHashMap<ProficiencyId, Int>()
        for (p in preview.spec.requiredProficiencies) {
            profGains[p] = profEach
        }
        return TerminalHackOutcome(
            succeeded = succeeded,
            preview = preview,
            skillXpGain = skillGain,
            profXpGains = profGains,
            lockoutSeconds = if (succeeded) 0f else LOCKOUT_DURATION_SECONDS,
        )
    }
}
