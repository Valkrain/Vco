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

enum class TerminalActionKind(val bit: Int) {
    DOWNLOAD_INTEL(1),
    UNLOCK_SECURITY(2),
    DISARM_TRAPS(4),
    READ_LOGS_SALVAGE(8),
    TOGGLE_LIGHTS(16),
    LOCKDOWN_DOORS(32),
    SHUTDOWN_ALARMS(64),
}

data class TerminalLoreEntry(
    val header: String,
    val lines: List<String>,
)

data class TerminalHudState(
    val x: Int,
    val y: Int,
    val z: Int,
    val district: UrbanDistrict,
    val intelDone: Boolean,
    val unlockDone: Boolean,
    val disarmDone: Boolean,
    val logsSalvaged: Boolean,
    val showLogs: Boolean,
    val lore: TerminalLoreEntry,
    val nearbyLockedCount: Int,
    val nearbyTrapCount: Int,
    val lightsOff: Boolean = false,
    val nearbyLightCount: Int = 0,
    val doorsLockedDown: Boolean = false,
    val nearbyDoorCount: Int = 0,
    val alarmsSilenced: Boolean = false,
    val nearbyAlarmCount: Int = 0,
)

/**
 * Pure, deterministic rules for Phase 3 `COMPUTER_TERMINAL` props.
 * Standing rule: failed hacks NEVER lower XP or levels — they apply a brief lockout cooldown
 * and award smaller positive Computers & proficiency XP.
 */
object CddaTerminalSystem {
    const val LOCKOUT_DURATION_SECONDS = 12f
    const val SECURITY_ACTION_RADIUS = 28
    const val INTEL_SCOUT_RADIUS = 8
    const val INTEL_POI_SEARCH_RADIUS = 20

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

    fun hasFlag(flags: Map<ContainerCoord, Int>, coord: ContainerCoord, action: TerminalActionKind): Boolean =
        ((flags[coord] ?: 0) and action.bit) != 0

    fun markFlag(flags: MutableMap<ContainerCoord, Int>, coord: ContainerCoord, action: TerminalActionKind): Boolean {
        val prev = flags[coord] ?: 0
        val next = prev or action.bit
        if (next == prev) return false
        flags[coord] = next
        return true
    }

    fun serializeFlags(flags: Map<ContainerCoord, Int>): String {
        if (flags.isEmpty()) return ""
        return flags.entries
            .filter { it.value != 0 }
            .joinToString(",") { (c, mask) -> "${c.x}:${c.y}:${c.z}:$mask" }
    }

    fun deserializeFlags(encoded: String?): Map<ContainerCoord, Int> {
        if (encoded.isNullOrBlank()) return emptyMap()
        val out = HashMap<ContainerCoord, Int>()
        for (token in encoded.split(',')) {
            val parts = token.trim().split(':')
            if (parts.size != 4) continue
            val x = parts[0].toIntOrNull() ?: continue
            val y = parts[1].toIntOrNull() ?: continue
            val z = parts[2].toIntOrNull() ?: continue
            val mask = parts[3].toIntOrNull() ?: continue
            if (mask != 0) out[ContainerCoord(x, y, z)] = mask
        }
        return out
    }

    fun loreFor(district: UrbanDistrict, worldSeed: Long, x: Int, z: Int): TerminalLoreEntry {
        val variant = (((worldSeed xor (x.toLong() * 31L) xor (z.toLong() * 131L)) and 0x7FFFFFFFL) % 2L).toInt()
        return when (district) {
            UrbanDistrict.INDUSTRIAL -> if (variant == 0) {
                TerminalLoreEntry(
                    header = "IND-NODE // POWER SUBSTATION LOG",
                    lines = listOf(
                        "DAY 04: Grid automated shed dropped sectors 2 through 7.",
                        "DAY 09: Perimeter shutters bolted manually. Backup diesel tank still reads 18%.",
                        "NOTE: Maintenance keycodes pushed to local bunker doors and tool safes.",
                    ),
                )
            } else {
                TerminalLoreEntry(
                    header = "IND-NODE // SHIPPING MANIFEST",
                    lines = listOf(
                        "CARGO: Sealed solar cells, battery racks, and scrap circuit pallets.",
                        "ALERT: Noise spike detected in east bay after forklift alarm tripped.",
                        "ARCHIVE: Local seismic map uploaded to removable salvage core.",
                    ),
                )
            }
            UrbanDistrict.COMMERCIAL -> if (variant == 0) {
                TerminalLoreEntry(
                    header = "COM-NODE // EMERGENCY BROADCAST CACHE",
                    lines = listOf(
                        "NOTICE: Civic evacuation routes consolidated toward the outer highway.",
                        "SECURITY: Store safes placed on timed lockdown; override available locally.",
                        "AUDIO: Last courier check-in reported heavy fog drifting down the avenue.",
                    ),
                )
            } else {
                TerminalLoreEntry(
                    header = "COM-NODE // CLINIC & SUPPLY LEDGER",
                    lines = listOf(
                        "INVENTORY: Trauma kits, optical manuals, and potable rations rationed.",
                        "WARNING: Motion traps armed near ground-floor loading bay.",
                        "FLAG: Regional POI coordinates cached on terminal ROM.",
                    ),
                )
            }
            UrbanDistrict.RESIDENTIAL -> if (variant == 0) {
                TerminalLoreEntry(
                    header = "RES-NODE // NEIGHBORHOOD WATCH BULLETIN",
                    lines = listOf(
                        "06:12: Barricades held on Maple Lane; shutters drawn after midnight.",
                        "14:40: Generator hum drew wanderers from two blocks over. Keep it quiet.",
                        "TIP: Rooftop ladders still clear for rapid rooftop egress.",
                    ),
                )
            } else {
                TerminalLoreEntry(
                    header = "RES-NODE // LOCAL ARCHIVE",
                    lines = listOf(
                        "BACKUP: Utility bills, shelter sketches, and cellar water tank notes.",
                        "ADVISORY: Avoid loud glass breaks inside tight residential hallways.",
                        "DATA: Cached street layout ready for sector map download.",
                    ),
                )
            }
            else -> TerminalLoreEntry(
                header = "SYS-NODE // FIELD TERMINAL LOG",
                lines = listOf(
                    "STATUS: Local node running on trickle reserve power.",
                    "NOTICE: Adjacent lock and trap controllers responding to override.",
                    "ARCHIVE: Regional sector intel packet intact and ready to extract.",
                ),
            )
        }
    }
}

