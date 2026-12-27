package com.example.game.core

import kotlin.math.roundToInt

enum class CddaTrapKind(
    val blockId: Byte,
    val itemId: Int,
    val label: String,
    val damage: Float,
    val bleedLevel: Int,
    val slowSeconds: Float,
    val noiseRadius: Float,
    val defaultUses: Int,
    val disarmDifficulty: Int,
) {
    SNARE(BlockId.SNARE_TRAP, ItemId.CDDA_SNARE_TRAP, "Snare Trap", damage = 6f, bleedLevel = 0, slowSeconds = 3.5f, noiseRadius = 4f, defaultUses = 1, disarmDifficulty = 1),
    SPIKE(BlockId.SPIKE_TRAP, BlockId.SPIKE_TRAP.toInt() and 0xFF, "Spike Trap", damage = 14f, bleedLevel = 2, slowSeconds = 2.0f, noiseRadius = 5f, defaultUses = 2, disarmDifficulty = 1),
    BEAR_TRAP(BlockId.BEAR_TRAP, ItemId.ITEM_BEAR_TRAP, "Bear Trap", damage = 26f, bleedLevel = 3, slowSeconds = 5.0f, noiseRadius = 8f, defaultUses = 1, disarmDifficulty = 2),
    NAILBOARD(BlockId.NAILBOARD_TRAP, ItemId.ITEM_NAILBOARD_TRAP, "Nailboard Trap", damage = 12f, bleedLevel = 2, slowSeconds = 2.2f, noiseRadius = 5f, defaultUses = 3, disarmDifficulty = 1),
    CALTROPS(BlockId.CALTROPS, ItemId.ITEM_CALTROPS, "Caltrops", damage = 8f, bleedLevel = 1, slowSeconds = 3.8f, noiseRadius = 3f, defaultUses = 5, disarmDifficulty = 0),
    TRIPWIRE_ALARM(BlockId.TRIPWIRE_ALARM, ItemId.ITEM_TRIPWIRE_ALARM, "Tripwire Alarm", damage = 0f, bleedLevel = 0, slowSeconds = 0.5f, noiseRadius = 26f, defaultUses = 1, disarmDifficulty = 1);

    companion object {
        fun fromBlockId(blockId: Byte): CddaTrapKind? = entries.firstOrNull { it.blockId == blockId }
        fun fromName(name: String): CddaTrapKind? = entries.firstOrNull { it.name == name }
    }
}

data class PlacedTrapRecord(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: CddaTrapKind,
    val armed: Boolean = true,
    val usesLeft: Int = kind.defaultUses,
    val playerPlaced: Boolean = true,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
}

data class TrapTriggerResult(
    val kind: CddaTrapKind,
    val damage: Float,
    val bleedLevel: Int,
    val slowSeconds: Float,
    val noiseRadius: Float,
    val consumed: Boolean,
    val logMessage: String,
)

/** Manages armed/sprung traps, remaining uses, player ownership, disarm/reset, and persistence. */
class CddaTrapManager {
    private val traps = LinkedHashMap<ContainerCoord, PlacedTrapRecord>()

    fun all(): Collection<PlacedTrapRecord> = traps.values

    fun recordPlaced(x: Int, y: Int, z: Int, kind: CddaTrapKind, playerPlaced: Boolean = true) {
        traps[ContainerCoord(x, y, z)] = PlacedTrapRecord(
            x = x,
            y = y,
            z = z,
            kind = kind,
            armed = true,
            usesLeft = kind.defaultUses,
            playerPlaced = playerPlaced,
        )
    }

    fun removeAt(x: Int, y: Int, z: Int): PlacedTrapRecord? = traps.remove(ContainerCoord(x, y, z))

    fun trapAt(x: Int, y: Int, z: Int): PlacedTrapRecord? = traps[ContainerCoord(x, y, z)]

    fun resetTrap(x: Int, y: Int, z: Int): Boolean {
        val c = ContainerCoord(x, y, z)
        val existing = traps[c] ?: return false
        traps[c] = existing.copy(armed = true, usesLeft = existing.kind.defaultUses)
        return true
    }

    fun disarmTrap(x: Int, y: Int, z: Int): PlacedTrapRecord? {
        val c = ContainerCoord(x, y, z)
        val existing = traps[c] ?: return null
        traps.remove(c)
        return existing
    }

    /** Triggers an armed trap at `(x,y,z)` if present. Returns null if absent or already sprung. */
    fun triggerAt(x: Int, y: Int, z: Int): TrapTriggerResult? {
        val c = ContainerCoord(x, y, z)
        val existing = traps[c] ?: return null
        if (!existing.armed || existing.usesLeft <= 0) return null
        val nextUses = (existing.usesLeft - 1).coerceAtLeast(0)
        val nextArmed = nextUses > 0 && (existing.kind == CddaTrapKind.CALTROPS || existing.kind == CddaTrapKind.NAILBOARD || existing.kind == CddaTrapKind.SPIKE)
        if (nextUses <= 0) {
            traps.remove(c)
        } else {
            traps[c] = existing.copy(armed = nextArmed, usesLeft = nextUses)
        }
        val msg = when (existing.kind) {
            CddaTrapKind.TRIPWIRE_ALARM -> "TRIPWIRE ALARM sounded! (${existing.kind.noiseRadius.roundToInt()}m)"
            else -> "${existing.kind.label} sprung! (${existing.kind.damage.roundToInt()} dmg)"
        }
        return TrapTriggerResult(
            kind = existing.kind,
            damage = existing.kind.damage,
            bleedLevel = existing.kind.bleedLevel,
            slowSeconds = existing.kind.slowSeconds,
            noiseRadius = existing.kind.noiseRadius,
            consumed = nextUses <= 0,
            logMessage = msg,
        )
    }

    /**
     * Evaluates a trap collision against the player. Player-placed traps never harm the player;
     * world-generated (unregistered or playerPlaced=false) traps trigger normally.
     */
    fun triggerHostileForPlayer(x: Int, y: Int, z: Int, blockId: Byte): TrapTriggerResult? {
        val kind = CddaTrapKind.fromBlockId(blockId) ?: return null
        val coord = ContainerCoord(x, y, z)
        val existing = traps[coord]
        if (existing != null && existing.playerPlaced) return null
        if (existing == null) {
            recordPlaced(x, y, z, kind, playerPlaced = false)
        }
        return triggerAt(x, y, z)
    }

    fun clear() = traps.clear()

    /** Serializes into a compact `;`-safe string for `;TRAP=` sections. */
    fun serialize(): String =
        traps.values.joinToString(",") { r ->
            "${r.x}:${r.y}:${r.z}:${r.kind.name}:${if (r.armed) 1 else 0}:${r.usesLeft}:${if (r.playerPlaced) 1 else 0}"
        }

    fun deserialize(encoded: String?) {
        traps.clear()
        if (encoded.isNullOrBlank()) return
        for (entry in encoded.split(',')) {
            val t = entry.split(':')
            if (t.size < 7) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val kind = CddaTrapKind.fromName(t[3]) ?: continue
            val armed = t[4] == "1"
            val uses = t[5].toIntOrNull()?.coerceIn(0, 20) ?: kind.defaultUses
            val playerPlaced = t[6] == "1"
            traps[ContainerCoord(x, y, z)] = PlacedTrapRecord(x, y, z, kind, armed, uses, playerPlaced)
        }
    }
}
