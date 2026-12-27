package com.example.game.core

/** Single queued batch-craft request in Cataclysm mode. */
data class CraftQueueEntry(
    val recipeId: String,
    val station: CraftStation,
    val remainingUnits: Int,
)

/** Compact UI snapshot for a pending recipe in the Craft Queue strip. */
data class CraftQueueHudEntry(
    val recipeId: String,
    val recipeName: String,
    val remainingUnits: Int,
    val outputItemId: Int,
)

/**
 * Persistent multi-unit crafting queue for Cataclysm mode (`;QUEU=` in v5 saves).
 * Holds up to [MAX_ENTRIES] queued recipe batches so batch crafting runs smoothly
 * unit-by-unit, pre-checking ingredients before starting each subsequent item.
 */
class CddaCraftQueueManager {
    private val entries = ArrayList<CraftQueueEntry>(MAX_ENTRIES)

    fun isEmpty(): Boolean = entries.isEmpty()

    fun size(): Int = entries.size

    fun all(): List<CraftQueueEntry> = entries.toList()

    fun totalPendingUnits(): Int = entries.sumOf { it.remainingUnits }

    fun clear() {
        entries.clear()
    }

    /** Appends [units] of [recipeId] (merging if trailing entry matches); returns actually queued units. */
    fun enqueue(recipeId: String, station: CraftStation, units: Int): Int {
        val clamped = units.coerceIn(0, MAX_BATCH_UNITS)
        if (recipeId.isBlank() || clamped <= 0) return 0
        val lastIdx = entries.lastIndex
        if (lastIdx >= 0 && entries[lastIdx].recipeId == recipeId && entries[lastIdx].station == station) {
            val room = (MAX_BATCH_UNITS - entries[lastIdx].remainingUnits).coerceAtLeast(0)
            val add = minOf(clamped, room)
            if (add > 0) {
                entries[lastIdx] = entries[lastIdx].copy(remainingUnits = entries[lastIdx].remainingUnits + add)
            }
            return add
        }
        if (entries.size >= MAX_ENTRIES) return 0
        entries.add(CraftQueueEntry(recipeId, station, clamped))
        return clamped
    }

    /** Pops 1 unit from the head of the queue, or null if empty. */
    fun popNextUnit(): Pair<String, CraftStation>? {
        while (entries.isNotEmpty()) {
            val head = entries[0]
            if (head.remainingUnits <= 0) {
                entries.removeAt(0)
                continue
            }
            val left = head.remainingUnits - 1
            if (left <= 0) {
                entries.removeAt(0)
            } else {
                entries[0] = head.copy(remainingUnits = left)
            }
            return head.recipeId to head.station
        }
        return null
    }

    fun toHudList(): List<CraftQueueHudEntry> = entries.mapNotNull { entry ->
        val rec = CddaRecipeCatalog.findById(entry.recipeId) ?: return@mapNotNull null
        CraftQueueHudEntry(
            recipeId = entry.recipeId,
            recipeName = ItemRegistry.nameOf(rec.outputItemId),
            remainingUnits = entry.remainingUnits,
            outputItemId = rec.outputItemId,
        )
    }

    fun encode(): String {
        if (entries.isEmpty()) return ""
        return entries.joinToString("|") { e ->
            "${e.recipeId}:${e.station.ordinal}:${e.remainingUnits}"
        }
    }

    fun decode(raw: String?) {
        entries.clear()
        if (raw.isNullOrBlank()) return
        for (token in raw.split('|')) {
            val parts = token.trim().split(':')
            if (parts.size != 3) continue
            val rid = parts[0].trim()
            if (rid.isEmpty()) continue
            val stOrd = parts[1].toIntOrNull() ?: CraftStation.INVENTORY.ordinal
            val st = CraftStation.entries.getOrNull(stOrd) ?: CraftStation.INVENTORY
            val rem = (parts[2].toIntOrNull() ?: 0).coerceIn(1, MAX_BATCH_UNITS)
            if (entries.size < MAX_ENTRIES) {
                entries.add(CraftQueueEntry(rid, st, rem))
            }
        }
    }

    companion object {
        const val MAX_ENTRIES = 8
        const val MAX_BATCH_UNITS = 20
    }
}
