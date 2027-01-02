package com.example.game.core

import kotlin.math.abs
import kotlin.math.roundToInt

/** Physical phase of a per-tile fluid cell on the voxel grid. */
enum class FluidPhase(val code: Int, val label: String) {
    LIQUID(0, "Liquid"),
    FROZEN(1, "Frozen"),
    BOILING(2, "Boiling"),
    ;

    companion object {
        fun fromCode(code: Int): FluidPhase = entries.firstOrNull { it.code == code } ?: LIQUID
    }
}

/** Single tile of simulated physical liquid, acid slick, ice sheet, or boiling puddle. */
data class FluidCellState(
    val x: Int,
    val y: Int,
    val z: Int,
    var kind: FluidKind,
    var depth: Int, // 1..MAX_DEPTH
    var phase: FluidPhase = FluidPhase.LIQUID,
    var temperatureC: Float = 20f,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
}

/** Breached barrel/tank dripping fluid over time into the tile beneath/at it. */
data class FluidLeakSource(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: FluidKind,
    val ratePerSec: Float = 0.25f,
    var remainingCharges: Int = 24,
    var accum: Float = 0f,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
}

sealed interface FluidReactionEvent {
    data class ToxicGasCloud(val x: Int, val y: Int, val z: Int, val intensity: Float) : FluidReactionEvent
    data class IgnitedPuddle(val x: Int, val y: Int, val z: Int, val kind: FluidKind) : FluidReactionEvent
    data class BoiledPurified(val x: Int, val y: Int, val z: Int) : FluidReactionEvent
    data class AcidEtch(val x: Int, val y: Int, val z: Int, val depth: Int) : FluidReactionEvent
    data class SteamBurst(val x: Int, val y: Int, val z: Int) : FluidReactionEvent
}

data class FluidTickReport(
    val events: List<FluidReactionEvent>,
    val changedCellCount: Int,
)

/**
 * Bounded dirty-cell physical fluid simulation for Cataclysm mode.
 *
 * Uses coordinate-keyed state records so zero extra block IDs are needed beyond [BlockId.MAX_ID].
 * Dormant puddles stay off the dirty queue and consume near-zero CPU per tick.
 */
class CddaPhysicalFluidEngine {
    companion object {
        const val MAX_DEPTH = 4
        const val MAX_CELLS = 256
        const val MAX_LEAKS = 32
        const val MAX_DIRTY_STEPS_PER_TICK = 28
        const val STEP_INTERVAL_SEC = 0.35f
        const val ACID_DPS_PER_DEPTH = 2.2f
        const val BOILING_DPS = 3.5f

        private val CARDINAL = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1),
        )
    }

    val cells: LinkedHashMap<ContainerCoord, FluidCellState> = LinkedHashMap()
    val leaks: LinkedHashMap<ContainerCoord, FluidLeakSource> = LinkedHashMap()

    private val dirtyQueue = ArrayDeque<ContainerCoord>()
    private val dirtySet = HashSet<ContainerCoord>()
    private var tickAccum = 0f
    private var thermalScanAccum = 0f

    fun clear() {
        cells.clear()
        leaks.clear()
        dirtyQueue.clear()
        dirtySet.clear()
        tickAccum = 0f
        thermalScanAccum = 0f
    }

    fun cellAt(x: Int, y: Int, z: Int): FluidCellState? = cells[ContainerCoord(x, y, z)]

    fun markDirty(coord: ContainerCoord) {
        if (dirtySet.add(coord)) {
            dirtyQueue.addLast(coord)
        }
    }

    private fun markNeighborhoodDirty(x: Int, y: Int, z: Int) {
        val self = ContainerCoord(x, y, z)
        if (self in cells) markDirty(self)
        val below = ContainerCoord(x, y - 1, z)
        if (below in cells) markDirty(below)
        for (d in CARDINAL) {
            val n = ContainerCoord(x + d[0], y, z + d[1])
            if (n in cells) markDirty(n)
        }
    }

    /**
     * Pours [amount] charges of [kind] onto `(x, y, z)` and returns any reaction events triggered immediately
     * (e.g., Bleach + Ammonia producing a Toxic Gas Cloud).
     */
    fun pourAt(
        x: Int,
        y: Int,
        z: Int,
        kind: FluidKind,
        amount: Int = 2,
        ambientTempC: Float = 20f,
    ): List<FluidReactionEvent> {
        if (amount <= 0) return emptyList()
        val key = ContainerCoord(x, y, z)
        val events = mutableListOf<FluidReactionEvent>()
        val existing = cells[key]
        if (existing == null) {
            if (cells.size >= MAX_CELLS) {
                val oldestKey = cells.keys.firstOrNull()
                if (oldestKey != null) cells.remove(oldestKey)
            }
            val initialPhase = phaseForTemp(kind, ambientTempC, FluidPhase.LIQUID)
            cells[key] = FluidCellState(
                x = x,
                y = y,
                z = z,
                kind = kind,
                depth = amount.coerceIn(1, MAX_DEPTH),
                phase = initialPhase,
                temperatureC = ambientTempC,
            )
            markNeighborhoodDirty(x, y, z)
            return events
        }

        // Chemical mixing reactions on same tile
        val reaction = resolveMixReaction(existing.kind, kind, x, y, z)
        if (reaction != null) {
            events += reaction
            if (reaction is FluidReactionEvent.ToxicGasCloud) {
                // Consume reacting chemicals partially so gas cloud fires cleanly without infinite loop
                val rem = (existing.depth - 1).coerceAtLeast(0)
                if (rem <= 0) {
                    cells.remove(key)
                } else {
                    existing.depth = rem
                    markDirty(key)
                }
                return events
            }
        }

        if (existing.kind == kind) {
            existing.depth = (existing.depth + amount).coerceIn(1, MAX_DEPTH)
            existing.temperatureC = (existing.temperatureC + ambientTempC) * 0.5f
            existing.phase = phaseForTemp(kind, existing.temperatureC, existing.phase)
        } else if (amount >= existing.depth) {
            // Denser / larger pour displaces existing puddle
            existing.kind = kind
            existing.depth = amount.coerceIn(1, MAX_DEPTH)
            existing.phase = phaseForTemp(kind, ambientTempC, FluidPhase.LIQUID)
        } else {
            existing.depth = (existing.depth + 1).coerceIn(1, MAX_DEPTH)
        }
        markNeighborhoodDirty(x, y, z)
        return events
    }

    /** Scoops up to [maxCharges] from a liquid (non-frozen) cell. Returns `(kind, charges)` or null. */
    fun scoopAt(x: Int, y: Int, z: Int, maxCharges: Int = 1): Pair<FluidKind, Int>? {
        val key = ContainerCoord(x, y, z)
        val cell = cells[key] ?: return null
        if (cell.phase == FluidPhase.FROZEN) return null
        val taken = minOf(maxCharges.coerceAtLeast(1), cell.depth)
        val kind = cell.kind
        cell.depth -= taken
        if (cell.depth <= 0) {
            cells.remove(key)
        } else {
            markNeighborhoodDirty(x, y, z)
        }
        return kind to taken
    }

    /** Mops/clears a fluid cell completely (works on liquid or boiling spills). */
    fun mopAt(x: Int, y: Int, z: Int): FluidCellState? {
        val removed = cells.remove(ContainerCoord(x, y, z)) ?: return null
        markNeighborhoodDirty(x, y, z)
        return removed
    }

    fun registerLeak(
        x: Int,
        y: Int,
        z: Int,
        kind: FluidKind,
        ratePerSec: Float = 0.25f,
        totalCharges: Int = 12,
    ): FluidLeakSource {
        if (leaks.size >= MAX_LEAKS) {
            val first = leaks.keys.firstOrNull()
            if (first != null) leaks.remove(first)
        }
        val src = FluidLeakSource(x, y, z, kind, ratePerSec.coerceIn(0.05f, 2f), totalCharges.coerceIn(1, 64))
        leaks[src.coord] = src
        markDirty(src.coord)
        return src
    }

    fun clearLeak(x: Int, y: Int, z: Int) {
        leaks.remove(ContainerCoord(x, y, z))
    }

    /**
     * Checks contact damage for an entity standing at `(ex, ey, ez)`.
     * Positive returns represent damage per second to apply (acid corrosion or boiling scald).
     */
    fun contactHazardAt(ex: Float, ey: Float, ez: Float): Pair<FluidCellState, Float>? {
        val bx = kotlin.math.floor(ex).toInt()
        val by = kotlin.math.floor(ey + 0.05f).toInt()
        val bz = kotlin.math.floor(ez).toInt()
        val cell = cells[ContainerCoord(bx, by, bz)] ?: cells[ContainerCoord(bx, by - 1, bz)] ?: return null
        if (cell.phase == FluidPhase.FROZEN) return null
        val dps = when {
            cell.kind.isCorrosive -> ACID_DPS_PER_DEPTH * cell.depth
            cell.phase == FluidPhase.BOILING -> BOILING_DPS
            else -> 0f
        }
        return if (dps > 0f) cell to dps else null
    }

    /** Advances leak sources, bounded dirty-cell downhill/lateral flow, phase changes, and chemical reactions. */
    fun tick(
        dtSeconds: Float,
        ambientTempC: Float,
        isSolidBlock: (Int, Int, Int) -> Boolean,
        isHeatNear: (Int, Int, Int) -> Boolean,
    ): FluidTickReport {
        if (dtSeconds <= 0f || (cells.isEmpty() && leaks.isEmpty())) {
            return FluidTickReport(emptyList(), 0)
        }
        val events = mutableListOf<FluidReactionEvent>()
        var changed = 0

        // 1) Process active leak sources (breached drums, pipes, vats)
        if (leaks.isNotEmpty()) {
            val leakKeys = leaks.keys.toList()
            for (k in leakKeys) {
                val src = leaks[k] ?: continue
                src.accum += dtSeconds * src.ratePerSec
                while (src.accum >= 1f && src.remainingCharges > 0) {
                    src.accum -= 1f
                    src.remainingCharges -= 1
                    events += pourAt(src.x, src.y, src.z, src.kind, amount = 1, ambientTempC = ambientTempC)
                    changed++
                }
                if (src.remainingCharges <= 0) {
                    leaks.remove(k)
                }
            }
        }

        // 2) Periodic thermal phase refresh (keeps dormant cells updated to cold snaps or nearby fires)
        thermalScanAccum += dtSeconds
        val doThermalScan = thermalScanAccum >= 1.2f
        if (doThermalScan) {
            thermalScanAccum = 0f
            for (cell in cells.values.toList()) {
                val heated = isHeatNear(cell.x, cell.y, cell.z)
                val targetTemp = if (heated) maxOf(ambientTempC, 112f) else ambientTempC
                cell.temperatureC += ((targetTemp - cell.temperatureC) * 0.45f)
                val newPhase = phaseForTemp(cell.kind, cell.temperatureC, cell.phase)
                if (newPhase != cell.phase) {
                    cell.phase = newPhase
                    changed++
                    markDirty(cell.coord)
                }
                // Flammable liquids ignite when exposed to nearby fire/heat
                if (heated && cell.kind.isFlammable) {
                    events += FluidReactionEvent.IgnitedPuddle(cell.x, cell.y, cell.z, cell.kind)
                    cells.remove(cell.coord)
                    changed++
                    continue
                }
                // Boiling water purifies murky water and emits steam bursts
                if (cell.phase == FluidPhase.BOILING) {
                    if (cell.kind == FluidKind.MURKY_WATER) {
                        cell.kind = FluidKind.CLEAN_WATER
                        events += FluidReactionEvent.BoiledPurified(cell.x, cell.y, cell.z)
                        changed++
                    } else {
                        events += FluidReactionEvent.SteamBurst(cell.x, cell.y, cell.z)
                    }
                }
            }
        }

        // 3) Bounded dirty-cell physical flow step (downhill gravity -> lateral spread -> reaction check)
        tickAccum += dtSeconds
        if (tickAccum < STEP_INTERVAL_SEC || dirtyQueue.isEmpty()) {
            return FluidTickReport(events, changed)
        }
        tickAccum = 0f

        var steps = 0
        val stepsBudget = minOf(dirtyQueue.size, MAX_DIRTY_STEPS_PER_TICK)
        while (dirtyQueue.isNotEmpty() && steps < stepsBudget) {
            val key = dirtyQueue.removeFirst()
            dirtySet.remove(key)
            val cell = cells[key] ?: continue
            steps++

            // Frozen sheets stay locked in place
            if (cell.phase == FluidPhase.FROZEN) continue

            // Acid occasionally etches the tile beneath it
            if (cell.kind.isCorrosive && cell.depth >= 2 && isSolidBlock(cell.x, cell.y - 1, cell.z)) {
                events += FluidReactionEvent.AcidEtch(cell.x, cell.y, cell.z, cell.depth)
            }

            // Priority A: Flow downhill into open space below
            if (!isSolidBlock(cell.x, cell.y - 1, cell.z)) {
                val belowKey = ContainerCoord(cell.x, cell.y - 1, cell.z)
                val below = cells[belowKey]
                if (below == null || (below.kind == cell.kind && below.depth < MAX_DEPTH) || below.kind != cell.kind) {
                    val moved = minOf(cell.depth, MAX_DEPTH - (below?.depth ?: 0)).coerceAtLeast(1)
                    events += pourAt(cell.x, cell.y - 1, cell.z, cell.kind, moved, cell.temperatureC)
                    cell.depth -= moved
                    changed++
                    if (cell.depth <= 0) {
                        cells.remove(key)
                    } else {
                        markDirty(key)
                    }
                    continue
                }
            }

            // Priority B: Spread laterally to lower-depth neighbors when depth >= 2
            if (cell.depth < 2) continue
            for (d in CARDINAL) {
                if (cell.depth < 2) break
                val nx = cell.x + d[0]
                val nz = cell.z + d[1]
                if (isSolidBlock(nx, cell.y, nz)) continue
                val nKey = ContainerCoord(nx, cell.y, nz)
                val neighbor = cells[nKey]
                if (neighbor == null) {
                    if (cells.size >= MAX_CELLS) continue
                    events += pourAt(nx, cell.y, nz, cell.kind, 1, cell.temperatureC)
                    cell.depth -= 1
                    changed++
                    markDirty(key)
                } else if (neighbor.phase != FluidPhase.FROZEN) {
                    val mixEvent = resolveMixReaction(neighbor.kind, cell.kind, nx, cell.y, nz)
                    if (mixEvent is FluidReactionEvent.ToxicGasCloud) {
                        events += mixEvent
                        cell.depth -= 1
                        neighbor.depth -= 1
                        if (neighbor.depth <= 0) cells.remove(nKey)
                        changed++
                    } else if (neighbor.kind == cell.kind && neighbor.depth + 1 < cell.depth) {
                        neighbor.depth += 1
                        cell.depth -= 1
                        changed++
                        markDirty(nKey)
                        markDirty(key)
                    }
                }
            }
            if (cell.depth <= 0) {
                cells.remove(key)
            }
        }
        return FluidTickReport(events, changed)
    }

    private fun phaseForTemp(kind: FluidKind, tempC: Float, current: FluidPhase): FluidPhase {
        val freezeHyst = if (current == FluidPhase.FROZEN) kind.freezeTempC + 2f else kind.freezeTempC
        val boilHyst = if (current == FluidPhase.BOILING) kind.boilTempC - 3f else kind.boilTempC
        return when {
            tempC <= freezeHyst -> FluidPhase.FROZEN
            tempC >= boilHyst -> FluidPhase.BOILING
            else -> FluidPhase.LIQUID
        }
    }

    private fun resolveMixReaction(a: FluidKind, b: FluidKind, x: Int, y: Int, z: Int): FluidReactionEvent? {
        val isChloramine = (a == FluidKind.BLEACH && b == FluidKind.AMMONIA) ||
            (a == FluidKind.AMMONIA && b == FluidKind.BLEACH)
        if (isChloramine) {
            return FluidReactionEvent.ToxicGasCloud(x, y, z, intensity = 1.0f)
        }
        return null
    }

    /** Serializes into compact `;`-safe string for `;FLUIDS=`. */
    fun serialize(): String {
        if (cells.isEmpty() && leaks.isEmpty()) return ""
        val tokens = ArrayList<String>(cells.size + leaks.size)
        for (c in cells.values.take(MAX_CELLS)) {
            val t = c.temperatureC.roundToInt().coerceIn(-60, 260)
            tokens += "f:${c.x}:${c.y}:${c.z}:${c.kind.code}:${c.depth}:${c.phase.code}:$t"
        }
        for (l in leaks.values.take(MAX_LEAKS)) {
            val r = (l.ratePerSec * 100f).roundToInt().coerceIn(5, 200)
            tokens += "l:${l.x}:${l.y}:${l.z}:${l.kind.code}:$r:${l.remainingCharges}"
        }
        return tokens.joinToString(",")
    }

    fun deserialize(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        for (tok in raw.split(',')) {
            val p = tok.trim().split(':')
            when (p.firstOrNull()) {
                "f" -> if (p.size >= 8) {
                    val x = p[1].toIntOrNull() ?: continue
                    val y = p[2].toIntOrNull() ?: continue
                    val z = p[3].toIntOrNull() ?: continue
                    val kind = FluidKind.fromCode(p[4].toIntOrNull() ?: -1) ?: continue
                    val depth = (p[5].toIntOrNull() ?: 1).coerceIn(1, MAX_DEPTH)
                    val phase = FluidPhase.fromCode(p[6].toIntOrNull() ?: 0)
                    val temp = (p[7].toIntOrNull() ?: 20).toFloat().coerceIn(-60f, 260f)
                    val c = FluidCellState(x, y, z, kind, depth, phase, temp)
                    cells[c.coord] = c
                    if (depth >= 2 && phase == FluidPhase.LIQUID) markDirty(c.coord)
                }
                "l" -> if (p.size >= 7) {
                    val x = p[1].toIntOrNull() ?: continue
                    val y = p[2].toIntOrNull() ?: continue
                    val z = p[3].toIntOrNull() ?: continue
                    val kind = FluidKind.fromCode(p[4].toIntOrNull() ?: -1) ?: continue
                    val rate = (p[5].toIntOrNull() ?: 25) / 100f
                    val rem = (p[6].toIntOrNull() ?: 8).coerceIn(1, 64)
                    val src = FluidLeakSource(x, y, z, kind, rate, rem)
                    leaks[src.coord] = src
                }
            }
        }
    }

    /** Convenience helper: true if `(x, y, z)` contains a nearby puddle of [kind] within radius [r]. */
    fun hasFluidNearby(kind: FluidKind, x: Int, y: Int, z: Int, r: Int = 2): Boolean {
        for (c in cells.values) {
            if (c.kind != kind || c.depth <= 0) continue
            if (abs(c.x - x) <= r && abs(c.y - y) <= r && abs(c.z - z) <= r) return true
        }
        return false
    }
}
