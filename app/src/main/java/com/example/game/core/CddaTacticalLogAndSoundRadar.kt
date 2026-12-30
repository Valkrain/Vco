package com.example.game.core

import kotlin.math.atan2
import kotlin.math.sqrt

/** Semantic categories for the CDDA scrolling tactical message log. */
enum class TacticalLogCategory(
    val label: String,
    val shortCode: String,
    val accentHex: Long,
) {
    COMBAT("Combat", "CMB", 0xFFF87171),
    SOUND("Sound", "SND", 0xFFFBBF24),
    SURVIVAL("Survival", "SRV", 0xFF34D399),
    LOOT("Loot", "LOT", 0xFF38BDF8),
    HAZARD("Hazard", "HZD", 0xFFC084FC),
}

/** Single timestamped entry inside the CDDA tactical message feed. */
data class TacticalLogEntry(
    val id: Long,
    val clockLabel: String,
    val category: TacticalLogCategory,
    val message: String,
    val accentHex: Long = category.accentHex,
    val ageSeconds: Float = 0f,
)

/** Fixed-capacity ring buffer powering both the compact HUD ticker and the full Message Log tab. */
class CddaTacticalLogBuffer(
    private val maxEntries: Int = 120,
) {
    private val ring = ArrayDeque<TacticalLogEntry>(maxEntries + 2)
    private var nextId = 1L

    @Synchronized
    fun clear() {
        ring.clear()
        nextId = 1L
    }

    @Synchronized
    fun append(
        category: TacticalLogCategory,
        message: String,
        clockLabel: String,
        accentHex: Long = category.accentHex,
    ): TacticalLogEntry {
        val clean = message.trim()
        // Coalesce identical back-to-back spam lines within 1.5s
        val last = ring.lastOrNull()
        if (last != null && last.category == category && last.message == clean && last.ageSeconds < 1.5f) {
            val refreshed = last.copy(clockLabel = clockLabel, ageSeconds = 0f)
            ring[ring.lastIndex] = refreshed
            return refreshed
        }
        val entry = TacticalLogEntry(
            id = nextId++,
            clockLabel = clockLabel,
            category = category,
            message = clean,
            accentHex = accentHex,
            ageSeconds = 0f,
        )
        ring.addLast(entry)
        while (ring.size > maxEntries) {
            ring.removeFirst()
        }
        return entry
    }

    @Synchronized
    fun tick(dtSeconds: Float) {
        if (dtSeconds <= 0f || ring.isEmpty()) return
        for (i in ring.indices) {
            val e = ring[i]
            if (e.ageSeconds < 30f) {
                ring[i] = e.copy(ageSeconds = e.ageSeconds + dtSeconds)
            }
        }
    }

    /** Returns up to [limit] recent entries (newest last) still fresh enough for the compact HUD ticker. */
    @Synchronized
    fun recentTickerEntries(limit: Int = 3, maxAgeSec: Float = 14f): List<TacticalLogEntry> {
        if (ring.isEmpty()) return emptyList()
        val out = ArrayList<TacticalLogEntry>(limit)
        for (i in ring.lastIndex downTo 0) {
            val e = ring[i]
            if (e.ageSeconds <= maxAgeSec) {
                out.add(e)
                if (out.size >= limit) break
            }
        }
        out.reverse()
        return out
    }

    /** Returns full history newest-first for the Message Log drawer tab. */
    @Synchronized
    fun allEntriesNewestFirst(): List<TacticalLogEntry> {
        if (ring.isEmpty()) return emptyList()
        return ring.asReversed().toList()
    }

    @Synchronized
    fun size(): Int = ring.size
}

/** Item or corpse type listed in the CDDA Vicinity Loot panel. */
enum class VicinityEntryKind {
    GROUND_ITEM,
    ZOMBIE_CORPSE,
    WILDLIFE_CORPSE,
}

/** A single nearby ground item or corpse within reach of the Vicinity Loot drawer. */
data class VicinityEntry(
    val key: String,
    val kind: VicinityEntryKind,
    val entityId: Int,
    val itemId: Int = 0,
    val count: Int = 1,
    val title: String,
    val subtitle: String,
    val distanceMeters: Float,
    val weightGrams: Int = 0,
    val isFilthy: Boolean = false,
    val isSpoiled: Boolean = false,
    val isPulped: Boolean = false,
    val canTake: Boolean = false,
    val canPulp: Boolean = false,
    val canButcher: Boolean = false,
    val accentHex: Long = 0xFF38BDF8,
)

/** Acoustic category controlling color and priority of directional edge-arc indicators. */
enum class SoundArcCategory(
    val label: String,
    val accentHex: Long,
) {
    FOOTSTEP_OR_BASH("Movement / Bash", 0xFFF59E0B),
    SCREAM_OR_GUNFIRE("Loud Threat", 0xFFEF4444),
    WILDLIFE_OR_BUZZ("Wildlife", 0xFF84CC16),
    MIGO_MIMICRY("Mimicry", 0xFFE879F9),
}

/** Off-screen sound cue rendered as a tapered directional edge arc on the HUD. */
data class DirectionalSoundArc(
    val id: Long,
    /** Relative horizontal angle in degrees: 0 = straight ahead, +90 = right, -90 = left, ±180 = behind. */
    val relativeBearingDeg: Float,
    /** Normalized acoustic loudness 0.15..1.0. */
    val intensity: Float,
    val category: SoundArcCategory,
    val label: String,
    val ttlSec: Float,
    val maxTtlSec: Float = 2.0f,
) {
    val alpha: Float get() = (ttlSec / maxTtlSec.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
}

/** Tracks world-space acoustic pulses and projects off-screen bearings into HUD directional sound arcs. */
class CddaDirectionalSoundTracker(
    private val maxActiveArcs: Int = 6,
) {
    private data class WorldSoundPulse(
        val id: Long,
        val worldX: Float,
        val worldZ: Float,
        val intensity: Float,
        val category: SoundArcCategory,
        val label: String,
        var ttlSec: Float,
        val maxTtlSec: Float,
    )

    private val pulses = ArrayList<WorldSoundPulse>(16)
    private var nextId = 1L

    fun clear() {
        pulses.clear()
        nextId = 1L
    }

    /** Records an acoustic pulse at world coordinates ([worldX], [worldZ]). */
    fun emit(
        worldX: Float,
        worldZ: Float,
        loudness: Float,
        category: SoundArcCategory,
        label: String,
        durationSec: Float = 2.0f,
    ) {
        val normIntensity = (loudness / 45f).coerceIn(0.18f, 1f)
        val dur = durationSec.coerceIn(0.8f, 3.6f)
        // Merge very close pulses of the same category to avoid duplicate overlapping arcs
        val existing = pulses.firstOrNull { p ->
            p.category == category &&
                ((p.worldX - worldX) * (p.worldX - worldX) + (p.worldZ - worldZ) * (p.worldZ - worldZ)) < 9f
        }
        if (existing != null) {
            existing.ttlSec = maxOf(existing.ttlSec, dur)
            return
        }
        pulses.add(
            WorldSoundPulse(
                id = nextId++,
                worldX = worldX,
                worldZ = worldZ,
                intensity = normIntensity,
                category = category,
                label = label,
                ttlSec = dur,
                maxTtlSec = dur,
            ),
        )
        if (pulses.size > 24) {
            pulses.removeAt(0)
        }
    }

    /** Decays active pulses and builds HUD directional arcs relative to the player's camera yaw. */
    fun tickAndSnapshot(
        dtSeconds: Float,
        playerX: Float,
        playerZ: Float,
        playerYawDeg: Float,
    ): List<DirectionalSoundArc> {
        if (pulses.isEmpty()) return emptyList()
        val iter = pulses.iterator()
        while (iter.hasNext()) {
            val p = iter.next()
            p.ttlSec -= dtSeconds.coerceAtLeast(0f)
            if (p.ttlSec <= 0f) iter.remove()
        }
        if (pulses.isEmpty()) return emptyList()

        // Forward vector in VoidCraft camera convention: fx = sin(yaw), fz = -cos(yaw)
        val yawRad = Math.toRadians(playerYawDeg.toDouble())
        val fwdX = kotlin.math.sin(yawRad)
        val fwdZ = -kotlin.math.cos(yawRad)
        val rightX = kotlin.math.cos(yawRad)
        val rightZ = kotlin.math.sin(yawRad)

        val out = ArrayList<DirectionalSoundArc>(pulses.size)
        for (p in pulses) {
            val dx = (p.worldX - playerX).toDouble()
            val dz = (p.worldZ - playerZ).toDouble()
            val dist = sqrt(dx * dx + dz * dz).toFloat()
            if (dist < 0.75f || dist > 52f) continue
            val forwardDot = dx * fwdX + dz * fwdZ
            val rightDot = dx * rightX + dz * rightZ
            val relDeg = Math.toDegrees(atan2(rightDot, forwardDot)).toFloat()
            val distAtten = (1f - dist / 54f).coerceIn(0.22f, 1f)
            out.add(
                DirectionalSoundArc(
                    id = p.id,
                    relativeBearingDeg = relDeg,
                    intensity = (p.intensity * distAtten).coerceIn(0.18f, 1f),
                    category = p.category,
                    label = p.label,
                    ttlSec = p.ttlSec,
                    maxTtlSec = p.maxTtlSec,
                ),
            )
        }
        out.sortByDescending { it.intensity * it.alpha }
        return if (out.size <= maxActiveArcs) out else out.subList(0, maxActiveArcs)
    }

    /** Formats a compass bearing label (N/NE/E/SE/S/SW/W/NW) from player to sound source. */
    companion object {
        fun cardinalDirection(fromX: Float, fromZ: Float, toX: Float, toZ: Float): String {
            val dx = toX - fromX
            val dz = toZ - fromZ
            // North = -Z, East = +X
            val deg = ((Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())) + 360.0) % 360.0)
            return when {
                deg < 22.5 || deg >= 337.5 -> "N"
                deg < 67.5 -> "NE"
                deg < 112.5 -> "E"
                deg < 157.5 -> "SE"
                deg < 202.5 -> "S"
                deg < 247.5 -> "SW"
                deg < 292.5 -> "W"
                else -> "NW"
            }
        }
    }
}
