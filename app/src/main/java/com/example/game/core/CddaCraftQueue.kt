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
    val batchDiscountPercent: Int = 0,
)

/** Saved partial crafting progress allowing interrupted crafts to resume without re-paying materials. */
data class PausedCraftState(
    val recipeId: String,
    val station: CraftStation,
    val elapsedSeconds: Float,
    val totalSeconds: Float,
    val ingredientsCommitted: Boolean = true,
) {
    val progressFraction: Float
        get() = if (totalSeconds > 0f) (elapsedSeconds / totalSeconds).coerceIn(0f, 0.99f) else 0f
}

/** UI-safe snapshot of a paused in-progress craft shown inside the Craft & Pack drawer. */
data class PausedCraftHudState(
    val recipeId: String,
    val recipeName: String,
    val outputItemId: Int,
    val progressFraction: Float,
    val remainingSeconds: Float,
)

/** Result of resolving craftable intermediate sub-recipes for a missing ingredient set. */
data class SubCraftStep(
    val recipeId: String,
    val station: CraftStation,
    val units: Int,
)

/**
 * Persistent multi-unit crafting queue for Cataclysm mode (`;QUEU=` and `;PCRF=` in v5 saves).
 * Supports paused/resumed partial crafts, progressive batch-time discounts, and bounded recursive
 * sub-component auto-queueing (max depth 2 with cycle detection).
 */
class CddaCraftQueueManager {
    private val entries = ArrayList<CraftQueueEntry>(MAX_ENTRIES)
    var pausedCraft: PausedCraftState? = null

    fun isEmpty(): Boolean = entries.isEmpty()

    fun size(): Int = entries.size

    fun all(): List<CraftQueueEntry> = entries.toList()

    fun totalPendingUnits(): Int = entries.sumOf { it.remainingUnits }

    fun clear() {
        entries.clear()
    }

    fun clearAll() {
        entries.clear()
        pausedCraft = null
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

    /** Prepends a batch ahead of the current head entry (used for auto-queued intermediate sub-crafts). */
    fun enqueueFront(recipeId: String, station: CraftStation, units: Int): Int {
        val clamped = units.coerceIn(0, MAX_BATCH_UNITS)
        if (recipeId.isBlank() || clamped <= 0) return 0
        if (entries.isNotEmpty() && entries[0].recipeId == recipeId && entries[0].station == station) {
            val room = (MAX_BATCH_UNITS - entries[0].remainingUnits).coerceAtLeast(0)
            val add = minOf(clamped, room)
            if (add > 0) {
                entries[0] = entries[0].copy(remainingUnits = entries[0].remainingUnits + add)
            }
            return add
        }
        if (entries.size >= MAX_ENTRIES) {
            // Make room gently only if we haven't exceeded hard cap — refuse instead of silently dropping player work
            return 0
        }
        entries.add(0, CraftQueueEntry(recipeId, station, clamped))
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

    /** Returns the remaining unit count of the head batch matching [recipeId] (including the active unit). */
    fun pendingBatchUnitsFor(recipeId: String): Int =
        entries.firstOrNull { it.recipeId == recipeId }?.remainingUnits ?: 0

    fun toHudList(): List<CraftQueueHudEntry> = entries.mapNotNull { entry ->
        val rec = CddaRecipeCatalog.findById(entry.recipeId) ?: return@mapNotNull null
        val discPct = ((1f - batchDurationMultiplier(entry.remainingUnits)) * 100f).toInt().coerceAtLeast(0)
        CraftQueueHudEntry(
            recipeId = entry.recipeId,
            recipeName = ItemRegistry.nameOf(rec.outputItemId),
            remainingUnits = entry.remainingUnits,
            outputItemId = rec.outputItemId,
            batchDiscountPercent = discPct,
        )
    }

    fun toPausedHud(): PausedCraftHudState? {
        val p = pausedCraft ?: return null
        val rec = CddaRecipeCatalog.findById(p.recipeId) ?: return null
        return PausedCraftHudState(
            recipeId = p.recipeId,
            recipeName = ItemRegistry.nameOf(rec.outputItemId),
            outputItemId = rec.outputItemId,
            progressFraction = p.progressFraction,
            remainingSeconds = (p.totalSeconds - p.elapsedSeconds).coerceAtLeast(0.1f),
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

    fun encodePaused(): String {
        val p = pausedCraft ?: return ""
        val elMs = (p.elapsedSeconds * 100f).toInt().coerceAtLeast(0)
        val totMs = (p.totalSeconds * 100f).toInt().coerceAtLeast(10)
        return "${p.recipeId}:${p.station.ordinal}:$elMs:$totMs:${if (p.ingredientsCommitted) 1 else 0}"
    }

    fun decodePaused(raw: String?) {
        pausedCraft = null
        if (raw.isNullOrBlank()) return
        val parts = raw.trim().split(':')
        if (parts.size < 4) return
        val rid = parts[0].trim()
        if (rid.isEmpty() || CddaRecipeCatalog.findById(rid) == null) return
        val stOrd = parts[1].toIntOrNull() ?: CraftStation.INVENTORY.ordinal
        val st = CraftStation.entries.getOrNull(stOrd) ?: CraftStation.INVENTORY
        val elapsed = ((parts[2].toIntOrNull() ?: 0) / 100f).coerceAtLeast(0f)
        val total = ((parts[3].toIntOrNull() ?: 100) / 100f).coerceAtLeast(0.2f)
        val committed = parts.getOrNull(4)?.let { it == "1" } ?: true
        if (elapsed < total) {
            pausedCraft = PausedCraftState(rid, st, elapsed, total, committed)
        }
    }

    companion object {
        const val MAX_ENTRIES = 8
        const val MAX_BATCH_UNITS = 20
        const val MAX_SUBCRAFT_DEPTH = 2

        /**
         * Progressive batch-time savings for multi-unit crafting:
         * 1 unit = 1.00x, 2 = 0.95x (-5%), 3 = 0.90x (-10%), 4 = 0.84x (-16%), 5+ = 0.75x (-25%).
         */
        fun batchDurationMultiplier(units: Int): Float = when {
            units <= 1 -> 1.00f
            units == 2 -> 0.95f
            units == 3 -> 0.90f
            units == 4 -> 0.84f
            else -> 0.75f
        }

        /**
         * Bounded recursive sub-component planner (depth <= [MAX_SUBCRAFT_DEPTH]).
         * Given a target recipe, current inventory counts, and unlocked book IDs, returns
         * ordered prerequisite sub-craft steps to run before the main recipe—or null if
         * raw base materials are missing.
         */
        fun resolveSubCraftPlan(
            targetRecipeId: String,
            slots: Array<InventorySlot>,
            availableBookIds: Set<Int>,
            nearCampfire: Boolean,
        ): List<SubCraftStep>? {
            val targetEntry = CddaRecipeCatalog.findEntryById(targetRecipeId) ?: return null
            if (!CddaBookCatalog.isRecipeUnlockedByBooks(targetRecipeId, availableBookIds)) return null
            val virtualCounts = HashMap<Int, Int>(48)
            for (s in slots) {
                if (!s.isEmpty) virtualCounts[s.itemId] = (virtualCounts[s.itemId] ?: 0) + s.count
            }
            val steps = ArrayList<SubCraftStep>(4)
            val visiting = HashSet<String>()
            visiting.add(targetRecipeId)

            fun satisfyIngredient(itemId: Int, needed: Int, depth: Int): Boolean {
                val have = virtualCounts[itemId] ?: 0
                if (have >= needed) {
                    virtualCounts[itemId] = have - needed
                    return true
                }
                if (depth > MAX_SUBCRAFT_DEPTH) return false
                val deficit = needed - have
                val candidates = CddaRecipeCatalog.allEntries.filter { entry ->
                    entry.recipe.outputItemId == itemId &&
                        entry.recipe.id !in visiting &&
                        entry.recipe.outputCount > 0 &&
                        CddaBookCatalog.isRecipeUnlockedByBooks(entry.recipe.id, availableBookIds)
                }
                for (cand in candidates) {
                    val reqIngs = cand.effectiveIngredients(nearCampfire && cand.requiresHeat)
                    val batches = (deficit + cand.recipe.outputCount - 1) / cand.recipe.outputCount
                    val snapshot = HashMap(virtualCounts)
                    val stepSnapshotSize = steps.size
                    visiting.add(cand.recipe.id)
                    var ok = true
                    for (ing in reqIngs) {
                        if (!satisfyIngredient(ing.itemId, ing.count * batches, depth + 1)) {
                            ok = false
                            break
                        }
                    }
                    visiting.remove(cand.recipe.id)
                    if (ok) {
                        val existingIdx = steps.indexOfFirst { it.recipeId == cand.recipe.id }
                        if (existingIdx >= 0) {
                            steps[existingIdx] = steps[existingIdx].copy(units = steps[existingIdx].units + batches)
                        } else {
                            steps.add(SubCraftStep(cand.recipe.id, CraftStation.INVENTORY, batches))
                        }
                        val produced = batches * cand.recipe.outputCount
                        virtualCounts[itemId] = (virtualCounts[itemId] ?: 0) + produced - needed
                        return true
                    } else {
                        virtualCounts.clear()
                        virtualCounts.putAll(snapshot)
                        while (steps.size > stepSnapshotSize) steps.removeAt(steps.lastIndex)
                    }
                }
                return false
            }

            val reqMain = targetEntry.effectiveIngredients(nearCampfire && targetEntry.requiresHeat)
            for (ing in reqMain) {
                if (!satisfyIngredient(ing.itemId, ing.count, 1)) return null
            }
            return steps
        }
    }
}
