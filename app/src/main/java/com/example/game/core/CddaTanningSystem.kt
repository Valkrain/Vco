package com.example.game.core

import kotlin.math.roundToInt

/**
 * Tier 3 Wave 2B: Realistic leather tanning pipeline.
 * - CURING_RACK: RAW_HIDE -> air-cure over elapsed world time -> CURED_HIDE
 * - TANNING_VAT: CURED_HIDE + BARK_TANNIN -> soak over elapsed world time -> LEATHER (+ bonus FUR_PELT option)
 * Progress advances realistically across elapsed world time (including sleep/time-skip).
 */
enum class TanningStationKind(
    val label: String,
    val inputItemId: Int,
    val outputItemId: Int,
    val cycleSeconds: Float,
    val requiresTannin: Boolean,
) {
    CURING_RACK(
        label = "Hide Curing Rack",
        inputItemId = ItemId.RAW_HIDE,
        outputItemId = ItemId.CURED_HIDE,
        cycleSeconds = 3_600f, // 1 in-game hour
        requiresTannin = false,
    ),
    TANNING_VAT(
        label = "Tanning Vat",
        inputItemId = ItemId.CURED_HIDE,
        outputItemId = ItemId.LEATHER,
        cycleSeconds = 7_200f, // 2 in-game hours
        requiresTannin = true,
    );

    companion object {
        fun fromName(name: String): TanningStationKind? = entries.firstOrNull { it.name == name }
        fun fromPlaceItemId(itemId: Int): TanningStationKind? = when (itemId) {
            ItemId.ITEM_CURING_RACK -> CURING_RACK
            ItemId.ITEM_TANNING_VAT -> TANNING_VAT
            else -> null
        }
    }
}

data class TanningStationRecord(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: TanningStationKind,
    var loadedCount: Int = 0,
    var hasTannin: Boolean = false,
    var elapsedSec: Float = 0f,
    var outputReadyCount: Int = 0,
    var makeFurPelt: Boolean = false,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
    val isActive: Boolean get() = loadedCount > 0 && (!kind.requiresTannin || hasTannin)
    val progressPercent: Int
        get() = ((elapsedSec / kind.cycleSeconds) * 100f).toInt().coerceIn(0, 100)
    val remainingMinutes: Int
        get() = (((kind.cycleSeconds - elapsedSec).coerceAtLeast(0f)) / 60f).roundToInt()
}

data class TanningHudState(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: TanningStationKind,
    val loadedCount: Int,
    val hasTannin: Boolean,
    val progressPercent: Int,
    val remainingMinutes: Int,
    val outputReadyCount: Int,
    val makeFurPelt: Boolean,
)

class CddaTanningManager {
    private val stations = LinkedHashMap<ContainerCoord, TanningStationRecord>()

    fun clear() = stations.clear()

    fun placeStation(x: Int, y: Int, z: Int, kind: TanningStationKind) {
        val c = ContainerCoord(x, y, z)
        stations[c] = TanningStationRecord(x, y, z, kind)
    }

    fun removeAt(x: Int, y: Int, z: Int): TanningStationRecord? = stations.remove(ContainerCoord(x, y, z))

    fun stationAt(x: Int, y: Int, z: Int): TanningStationRecord? = stations[ContainerCoord(x, y, z)]

    fun loadHide(x: Int, y: Int, z: Int, count: Int = 1, addTannin: Boolean = false, makeFurPelt: Boolean = false): Boolean {
        val st = stations[ContainerCoord(x, y, z)] ?: return false
        if (st.loadedCount >= MAX_BATCH || count <= 0) return false
        val added = minOf(count, MAX_BATCH - st.loadedCount)
        st.loadedCount += added
        if (addTannin) st.hasTannin = true
        if (st.kind == TanningStationKind.TANNING_VAT && makeFurPelt) st.makeFurPelt = true
        return true
    }

    fun addTannin(x: Int, y: Int, z: Int): Boolean {
        val st = stations[ContainerCoord(x, y, z)] ?: return false
        if (!st.kind.requiresTannin || st.hasTannin) return false
        st.hasTannin = true
        return true
    }

    fun collectOutput(x: Int, y: Int, z: Int): Pair<Int, Int>? {
        val st = stations[ContainerCoord(x, y, z)] ?: return null
        if (st.outputReadyCount <= 0) return null
        val qty = st.outputReadyCount
        val outItem = if (st.kind == TanningStationKind.TANNING_VAT && st.makeFurPelt) {
            ItemId.FUR_PELT
        } else {
            st.kind.outputItemId
        }
        st.outputReadyCount = 0
        if (st.loadedCount == 0) st.makeFurPelt = false
        return outItem to qty
    }

    /** Advances all curing racks and tanning vats by realistic elapsed world time. */
    fun advanceTime(seconds: Float, isRainingOutside: Boolean = false): Int {
        if (seconds <= 0f || stations.isEmpty()) return 0
        var completed = 0
        for (st in stations.values) {
            if (!st.isActive) continue
            val weatherMult = if (st.kind == TanningStationKind.CURING_RACK && isRainingOutside) 0.35f else 1.0f
            st.elapsedSec += seconds * weatherMult
            while (st.loadedCount > 0 && st.elapsedSec >= st.kind.cycleSeconds) {
                st.elapsedSec -= st.kind.cycleSeconds
                st.loadedCount -= 1
                st.outputReadyCount += 1
                completed++
                if (st.kind.requiresTannin && st.loadedCount == 0) {
                    st.hasTannin = false
                }
            }
            if (st.loadedCount == 0) st.elapsedSec = 0f
        }
        return completed
    }

    fun toHudState(st: TanningStationRecord): TanningHudState = TanningHudState(
        x = st.x,
        y = st.y,
        z = st.z,
        kind = st.kind,
        loadedCount = st.loadedCount,
        hasTannin = st.hasTannin,
        progressPercent = st.progressPercent,
        remainingMinutes = st.remainingMinutes,
        outputReadyCount = st.outputReadyCount,
        makeFurPelt = st.makeFurPelt,
    )

    fun serialize(): String = stations.values.joinToString(",") { st ->
        "${st.x}:${st.y}:${st.z}:${st.kind.name}:${st.loadedCount}:${if (st.hasTannin) 1 else 0}:${st.elapsedSec.roundToInt()}:${st.outputReadyCount}:${if (st.makeFurPelt) 1 else 0}"
    }

    fun deserialize(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        for (entry in raw.split(',')) {
            val t = entry.split(':')
            if (t.size < 9) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val kind = TanningStationKind.fromName(t[3]) ?: continue
            stations[ContainerCoord(x, y, z)] = TanningStationRecord(
                x = x,
                y = y,
                z = z,
                kind = kind,
                loadedCount = t[4].toIntOrNull() ?: 0,
                hasTannin = t[5] == "1",
                elapsedSec = (t[6].toIntOrNull() ?: 0).toFloat(),
                outputReadyCount = t[7].toIntOrNull() ?: 0,
                makeFurPelt = t[8] == "1",
            )
        }
    }

    companion object {
        const val MAX_BATCH = 4
    }
}
