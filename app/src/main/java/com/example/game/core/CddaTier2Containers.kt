package com.example.game.core

import kotlin.math.roundToInt

/** Filter category for per-pocket auto-insert rules inside nested containers. */
enum class PocketCategory(val label: String, val code: String) {
    ALL("All Items", "A"),
    FOOD("Food & Drink", "F"),
    MEDS("Medical", "M"),
    AMMO("Ammo", "B"),
    WEAPONS("Weapons", "W"),
    TOOLS("Tools", "T"),
    MATERIALS("Materials", "R"),
    CONTAINERS("Containers", "C"),
}

/** Per-pocket routing rule controlling automatic loot insertion and sorting priority. */
data class PocketRule(
    val autoInsert: Boolean = true,
    val allowedCategory: PocketCategory = PocketCategory.ALL,
    val priority: Int = 5,
)

/** Physical capacity spec for a container item ID. */
data class NestedContainerSpec(
    val itemId: Int,
    val label: String,
    val innerVolumeMl: Int,
    val emptyWeightGrams: Int,
    val rigid: Boolean,
    val maxSingleItemVolumeMl: Int = innerVolumeMl,
    val defaultCategory: PocketCategory = PocketCategory.ALL,
    val defaultPriority: Int = 5,
)

/**
 * Single item entry stored inside a [ContainerNode].
 * When [childContainerId] > 0, this entry IS a nested container stored recursively inside the parent.
 */
data class ContainerItem(
    val itemId: Int,
    val count: Int,
    val durability: Int = 0,
    val childContainerId: Int = 0,
) {
    val isNestedContainer: Boolean get() = childContainerId > 0
}

/** One node in the recursive container tree keyed by unique integer [containerId]. */
data class ContainerNode(
    val containerId: Int,
    val containerItemId: Int,
    val parentContainerId: Int = 0,
    val rule: PocketRule = PocketRule(),
    val contents: MutableList<ContainerItem> = mutableListOf(),
)

/** Outcome of attempting to insert or move an item into a container. */
sealed class ContainerOpResult {
    data class Success(val containerId: Int, val movedCount: Int) : ContainerOpResult()
    data class Rejected(val reason: String) : ContainerOpResult()
}

/** Lightweight HUD row for rendering the recursive container browser. */
data class ContainerEntryHud(
    val entryIndex: Int,
    val itemId: Int,
    val name: String,
    val count: Int,
    val weightGrams: Int,
    val volumeMl: Int,
    val childContainerId: Int = 0,
    val childUsedMl: Int = 0,
    val childCapMl: Int = 0,
    val childItemCount: Int = 0,
)

/** Breadcrumb chip inside the recursive container browser. */
data class ContainerCrumbHud(
    val containerId: Int,
    val label: String,
)

/** Target option shown when moving an item or nested container into another container. */
data class ContainerTargetHud(
    val containerId: Int,
    val label: String,
    val depth: Int,
    val usedMl: Int,
    val capacityMl: Int,
    val canAccept: Boolean,
    val blockedReason: String = "",
)

/** Full HUD snapshot for the Inventory nested container browser. */
data class ContainerBrowserHudState(
    val rootContainers: List<ContainerTargetHud> = emptyList(),
    val activeContainerId: Int = 0,
    val activeLabel: String = "",
    val activeUsedMl: Int = 0,
    val activeCapacityMl: Int = 0,
    val activeTotalWeightGrams: Int = 0,
    val activeIsRigid: Boolean = false,
    val activeRule: PocketRule = PocketRule(),
    val breadcrumbs: List<ContainerCrumbHud> = emptyList(),
    val entries: List<ContainerEntryHud> = emptyList(),
    val allContainerCount: Int = 0,
    val totalStoredWeightGrams: Int = 0,
    val moveTargets: List<ContainerTargetHud> = emptyList(),
)

/**
 * Recursive nested container store with strict cycle prevention, max depth cap (8),
 * rigid/flexible volume accounting, recursive weight roll-up, and per-pocket auto-insert rules.
 */
class NestedContainerStore {
    private val nodes = LinkedHashMap<Int, ContainerNode>()
    private var nextId: Int = 1

    /** Maps a top-level inventory slot index (0..43) to its root [containerId] when that slot holds a container. */
    private val slotToContainerId = LinkedHashMap<Int, Int>()

    fun clear() {
        nodes.clear()
        slotToContainerId.clear()
        nextId = 1
    }

    fun getNode(containerId: Int): ContainerNode? = nodes[containerId]

    fun allNodes(): List<ContainerNode> = nodes.values.toList()

    fun containerIdForSlot(slotIndex: Int): Int = slotToContainerId[slotIndex] ?: 0

    fun slotForContainerId(containerId: Int): Int =
        slotToContainerId.entries.firstOrNull { it.value == containerId }?.key ?: -1

    fun ensureContainerForSlot(slotIndex: Int, itemId: Int): ContainerNode? {
        val spec = specFor(itemId) ?: return null
        val existingId = slotToContainerId[slotIndex]
        if (existingId != null) {
            val existing = nodes[existingId]
            if (existing != null && existing.containerItemId == itemId && existing.parentContainerId == 0) {
                return existing
            }
        }
        val created = createContainer(itemId, parentContainerId = 0) ?: return null
        slotToContainerId[slotIndex] = created.containerId
        return created
    }

    /** Creates a new container node for [itemId] (optionally nested under [parentContainerId]). */
    fun createContainer(itemId: Int, parentContainerId: Int = 0): ContainerNode? {
        val spec = specFor(itemId) ?: return null
        if (parentContainerId > 0) {
            val parent = nodes[parentContainerId] ?: return null
            if (depthOf(parent.containerId) >= MAX_NEST_DEPTH) return null
        }
        val id = nextId++
        val node = ContainerNode(
            containerId = id,
            containerItemId = itemId,
            parentContainerId = parentContainerId,
            rule = PocketRule(
                autoInsert = true,
                allowedCategory = spec.defaultCategory,
                priority = spec.defaultPriority,
            ),
        )
        nodes[id] = node
        return node
    }

    /** Removes a container node and detaches any slot mapping. Children are promoted to root-less orphan cleanup. */
    fun deleteContainerRecursive(containerId: Int) {
        val node = nodes.remove(containerId) ?: return
        slotToContainerId.entries.removeAll { it.value == containerId }
        for (item in node.contents) {
            if (item.childContainerId > 0) {
                deleteContainerRecursive(item.childContainerId)
            }
        }
    }

    /** Synchronizes slot-to-container mappings against the live 44-slot inventory array. */
    fun syncWithInventory(slots: Array<InventorySlot>) {
        // Detach mappings whose slot no longer holds the same container item
        val staleSlots = slotToContainerId.entries
            .filter { (idx, cid) ->
                val node = nodes[cid]
                idx !in slots.indices ||
                    slots[idx].isEmpty ||
                    node == null ||
                    slots[idx].itemId != node.containerItemId ||
                    node.parentContainerId != 0
            }
            .map { it.key }
        staleSlots.forEach { slotToContainerId.remove(it) }

        // Ensure every container item sitting directly in a player inventory/worn slot has a node
        for (idx in slots.indices) {
            val s = slots[idx]
            if (!s.isEmpty && isContainerItem(s.itemId) && slotToContainerId[idx] == null) {
                val created = createContainer(s.itemId, parentContainerId = 0)
                if (created != null) slotToContainerId[idx] = created.containerId
            }
        }
    }

    fun rootContainerIds(): List<Int> =
        nodes.values.filter { it.parentContainerId == 0 }.map { it.containerId }

    /** Depth from root container (root = 0, child = 1, ...). */
    fun depthOf(containerId: Int): Int {
        var depth = 0
        var cur = nodes[containerId] ?: return 0
        val visited = HashSet<Int>()
        while (cur.parentContainerId > 0 && visited.add(cur.containerId)) {
            depth++
            cur = nodes[cur.parentContainerId] ?: break
            if (depth > MAX_NEST_DEPTH + 2) break
        }
        return depth
    }

    /** Maximum depth of nested containers contained beneath [containerId] (0 if no child containers). */
    fun subtreeHeight(containerId: Int, visited: MutableSet<Int> = HashSet()): Int {
        if (!visited.add(containerId)) return 0
        val node = nodes[containerId] ?: return 0
        var maxChild = 0
        for (entry in node.contents) {
            if (entry.childContainerId > 0) {
                val h = 1 + subtreeHeight(entry.childContainerId, visited)
                if (h > maxChild) maxChild = h
            }
        }
        return maxChild
    }

    /** Breadcrumb path from root container down to [containerId]. */
    fun pathTo(containerId: Int): List<ContainerNode> {
        val out = ArrayList<ContainerNode>()
        val visited = HashSet<Int>()
        var cur = nodes[containerId] ?: return emptyList()
        while (visited.add(cur.containerId)) {
            out.add(cur)
            if (cur.parentContainerId == 0) break
            cur = nodes[cur.parentContainerId] ?: break
        }
        return out.reversed()
    }

    /** Returns true if inserting [movingContainerId] inside [targetContainerId] would create a cycle. */
    fun wouldCycle(movingContainerId: Int, targetContainerId: Int): Boolean {
        if (movingContainerId <= 0 || targetContainerId <= 0) return false
        if (movingContainerId == targetContainerId) return true
        val visited = HashSet<Int>()
        var cur = nodes[targetContainerId] ?: return false
        while (visited.add(cur.containerId)) {
            if (cur.containerId == movingContainerId) return true
            if (cur.parentContainerId == 0) return false
            cur = nodes[cur.parentContainerId] ?: return false
        }
        return true
    }

    /** Weight of contents inside [containerId] excluding the shell itself (recursive). */
    fun contentsWeightGrams(containerId: Int, visited: MutableSet<Int> = HashSet()): Int {
        if (!visited.add(containerId)) return 0
        val node = nodes[containerId] ?: return 0
        var sum = 0
        for (entry in node.contents) {
            sum += if (entry.childContainerId > 0) {
                totalWeightGrams(entry.childContainerId, visited)
            } else {
                CddaWeightAndEncumbrance.specFor(entry.itemId).weightGrams * entry.count
            }
        }
        return sum
    }

    /** Total weight of [containerId] including its own empty shell and all nested descendants. */
    fun totalWeightGrams(containerId: Int, visited: MutableSet<Int> = HashSet()): Int {
        val node = nodes[containerId] ?: return 0
        val spec = specFor(node.containerItemId) ?: return 0
        return spec.emptyWeightGrams + contentsWeightGrams(containerId, visited)
    }

    /** Total carried weight of all stored contents across all root containers (excluding shells already counted in slots). */
    fun totalStoredContentsWeightGrams(): Int =
        rootContainerIds().sumOf { contentsWeightGrams(it) }

    /** Exterior volume occupied by [containerId] when placed inside another container. */
    fun exteriorVolumeMl(containerId: Int, visited: MutableSet<Int> = HashSet()): Int {
        if (!visited.add(containerId)) return 0
        val node = nodes[containerId] ?: return 0
        val spec = specFor(node.containerItemId) ?: return 0
        val shell = CddaWeightAndEncumbrance.specFor(node.containerItemId).volumeMl
        return if (spec.rigid) {
            // Rigid containers (ammo can, toolbox, box) always occupy their fixed outer volume
            maxOf(shell, spec.innerVolumeMl)
        } else {
            // Flexible pouches/duffels compress when nearly empty and bulge up to outer shell + contents
            val innerUsed = usedVolumeMl(containerId, visited)
            (shell * 0.25f).roundToInt() + innerUsed
        }
    }

    /** Volume currently filled inside [containerId]. */
    fun usedVolumeMl(containerId: Int, visited: MutableSet<Int> = HashSet()): Int {
        if (!visited.add(containerId)) return 0
        val node = nodes[containerId] ?: return 0
        var used = 0
        for (entry in node.contents) {
            used += if (entry.childContainerId > 0) {
                exteriorVolumeMl(entry.childContainerId, visited)
            } else {
                CddaWeightAndEncumbrance.specFor(entry.itemId).volumeMl * entry.count
            }
        }
        return used
    }

    fun canInsert(
        targetContainerId: Int,
        itemId: Int,
        count: Int,
        childContainerId: Int = 0,
    ): String? {
        if (count <= 0) return "Invalid count"
        val target = nodes[targetContainerId] ?: return "Container not found"
        val targetSpec = specFor(target.containerItemId) ?: return "Invalid container"

        if (childContainerId > 0) {
            if (nodes[childContainerId] == null) return "Source container missing"
            if (wouldCycle(childContainerId, targetContainerId)) return "Cannot place container inside itself"
            val newDepth = depthOf(targetContainerId) + 1 + subtreeHeight(childContainerId)
            if (newDepth > MAX_NEST_DEPTH) return "Max nesting depth ($MAX_NEST_DEPTH) reached"
        }

        val incomingVol = if (childContainerId > 0) {
            exteriorVolumeMl(childContainerId)
        } else {
            CddaWeightAndEncumbrance.specFor(itemId).volumeMl * count
        }
        val singleVol = if (childContainerId > 0) incomingVol else CddaWeightAndEncumbrance.specFor(itemId).volumeMl
        if (singleVol > targetSpec.maxSingleItemVolumeMl) {
            return "Item too bulky for ${targetSpec.label}"
        }
        val used = usedVolumeMl(targetContainerId)
        if (used + incomingVol > targetSpec.innerVolumeMl) {
            return "Not enough space in ${targetSpec.label}"
        }
        return null
    }

    fun insertItem(
        targetContainerId: Int,
        itemId: Int,
        count: Int,
        durability: Int = 0,
        childContainerId: Int = 0,
    ): ContainerOpResult {
        val err = canInsert(targetContainerId, itemId, count, childContainerId)
        if (err != null) return ContainerOpResult.Rejected(err)
        val target = nodes[targetContainerId] ?: return ContainerOpResult.Rejected("Container not found")

        if (childContainerId > 0) {
            val child = nodes[childContainerId] ?: return ContainerOpResult.Rejected("Child container missing")
            // Detach from former parent if nested elsewhere
            if (child.parentContainerId > 0) {
                nodes[child.parentContainerId]?.contents?.removeAll { it.childContainerId == childContainerId }
            }
            slotToContainerId.entries.removeAll { it.value == childContainerId }
            nodes[childContainerId] = child.copy(parentContainerId = targetContainerId)
            target.contents.add(ContainerItem(child.containerItemId, 1, durability, childContainerId))
            return ContainerOpResult.Success(targetContainerId, 1)
        }

        val def = ItemRegistry.get(itemId)
        val maxStack = (def?.maxStack ?: 64).coerceAtLeast(1)
        var remaining = count
        if (maxStack > 1 && !isContainerItem(itemId)) {
            for (i in target.contents.indices) {
                val cur = target.contents[i]
                if (!cur.isNestedContainer && cur.itemId == itemId && cur.count < maxStack) {
                    val room = maxStack - cur.count
                    val take = minOf(room, remaining)
                    target.contents[i] = cur.copy(count = cur.count + take)
                    remaining -= take
                    if (remaining <= 0) break
                }
            }
        }
        while (remaining > 0) {
            val take = minOf(remaining, maxStack)
            val createdChildId = if (isContainerItem(itemId)) {
                createContainer(itemId, targetContainerId)?.containerId ?: 0
            } else {
                0
            }
            target.contents.add(ContainerItem(itemId, take, durability, createdChildId))
            remaining -= take
        }
        return ContainerOpResult.Success(targetContainerId, count)
    }

    /** Removes [entryIndex] (up to [maxCount]) from [sourceContainerId], returning the removed item. */
    fun removeEntry(sourceContainerId: Int, entryIndex: Int, maxCount: Int = Int.MAX_VALUE): ContainerItem? {
        val node = nodes[sourceContainerId] ?: return null
        if (entryIndex !in node.contents.indices) return null
        val cur = node.contents[entryIndex]
        return if (cur.isNestedContainer || cur.count <= maxCount) {
            node.contents.removeAt(entryIndex)
            if (cur.isNestedContainer) {
                nodes[cur.childContainerId]?.let { child ->
                    nodes[cur.childContainerId] = child.copy(parentContainerId = 0)
                }
            }
            cur
        } else {
            val take = maxCount.coerceAtLeast(1)
            node.contents[entryIndex] = cur.copy(count = cur.count - take)
            cur.copy(count = take)
        }
    }

    /** Moves an entry (item or nested container with its entire subtree) between containers. */
    fun moveBetweenContainers(
        sourceContainerId: Int,
        entryIndex: Int,
        targetContainerId: Int,
        count: Int = Int.MAX_VALUE,
    ): ContainerOpResult {
        val src = nodes[sourceContainerId] ?: return ContainerOpResult.Rejected("Source container not found")
        if (entryIndex !in src.contents.indices) return ContainerOpResult.Rejected("Item entry not found")
        val entry = src.contents[entryIndex]
        val moveQty = if (entry.isNestedContainer) 1 else minOf(entry.count, count).coerceAtLeast(1)
        val err = canInsert(targetContainerId, entry.itemId, moveQty, entry.childContainerId)
        if (err != null) return ContainerOpResult.Rejected(err)

        val removed = removeEntry(sourceContainerId, entryIndex, moveQty)
            ?: return ContainerOpResult.Rejected("Failed to remove item")
        return insertItem(targetContainerId, removed.itemId, removed.count, removed.durability, removed.childContainerId)
    }

    /** Unloads all direct non-container items from [containerId] and returns them (nested containers kept intact unless [includeNested]). */
    fun unloadAll(containerId: Int, includeNested: Boolean = false): List<ContainerItem> {
        val node = nodes[containerId] ?: return emptyList()
        val removed = ArrayList<ContainerItem>()
        val kept = ArrayList<ContainerItem>()
        for (entry in node.contents) {
            if (entry.isNestedContainer && !includeNested) {
                kept.add(entry)
            } else {
                if (entry.isNestedContainer) {
                    nodes[entry.childContainerId]?.let { child ->
                        nodes[entry.childContainerId] = child.copy(parentContainerId = 0)
                    }
                }
                removed.add(entry)
            }
        }
        node.contents.clear()
        node.contents.addAll(kept)
        return removed
    }

    fun updateRule(containerId: Int, rule: PocketRule): Boolean {
        val node = nodes[containerId] ?: return false
        nodes[containerId] = node.copy(rule = rule.copy(priority = rule.priority.coerceIn(1, 10)))
        return true
    }

    /** Finds the highest-priority container whose pocket rule accepts [itemId] with available space. */
    fun findAutoInsertTarget(itemId: Int, count: Int = 1): Int {
        val cat = categoryForItem(itemId)
        return nodes.values
            .filter { it.rule.autoInsert && (it.rule.allowedCategory == PocketCategory.ALL || it.rule.allowedCategory == cat) }
            .filter { canInsert(it.containerId, itemId, count) == null }
            .sortedWith(
                compareByDescending<ContainerNode> { if (it.rule.allowedCategory == cat) 1 else 0 }
                    .thenByDescending { it.rule.priority }
                    .thenBy { usedVolumeMl(it.containerId) }
            )
            .firstOrNull()
            ?.containerId ?: 0
    }

    /** Flattens all leaf items stored recursively across all containers (for crafting/diagnostics/readiness). */
    fun flattenAllItems(): List<Pair<Int, ContainerItem>> {
        val out = ArrayList<Pair<Int, ContainerItem>>()
        for (node in nodes.values) {
            for (entry in node.contents) {
                out.add(node.containerId to entry)
            }
        }
        return out
    }

    fun countItemRecursive(itemId: Int): Int {
        var total = 0
        for (node in nodes.values) {
            for (entry in node.contents) {
                if (entry.itemId == itemId && !entry.isNestedContainer) total += entry.count
            }
        }
        return total
    }

    fun buildHudSnapshot(activeContainerId: Int): ContainerBrowserHudState {
        val activeNode = nodes[activeContainerId]
        val crumbs = if (activeNode != null) {
            pathTo(activeContainerId).map {
                ContainerCrumbHud(it.containerId, specFor(it.containerItemId)?.label ?: "Container")
            }
        } else emptyList()

        val entries = activeNode?.contents?.mapIndexed { idx, entry ->
            val name = ItemRegistry.get(entry.itemId)?.name ?: "Item #${entry.itemId}"
            if (entry.isNestedContainer) {
                val cNode = nodes[entry.childContainerId]
                val cSpec = cNode?.let { specFor(it.containerItemId) }
                ContainerEntryHud(
                    entryIndex = idx,
                    itemId = entry.itemId,
                    name = name,
                    count = entry.count,
                    weightGrams = totalWeightGrams(entry.childContainerId),
                    volumeMl = exteriorVolumeMl(entry.childContainerId),
                    childContainerId = entry.childContainerId,
                    childUsedMl = usedVolumeMl(entry.childContainerId),
                    childCapMl = cSpec?.innerVolumeMl ?: 0,
                    childItemCount = cNode?.contents?.sumOf { it.count } ?: 0,
                )
            } else {
                val phys = CddaWeightAndEncumbrance.specFor(entry.itemId)
                ContainerEntryHud(
                    entryIndex = idx,
                    itemId = entry.itemId,
                    name = name,
                    count = entry.count,
                    weightGrams = phys.weightGrams * entry.count,
                    volumeMl = phys.volumeMl * entry.count,
                )
            }
        } ?: emptyList()

        val targets = nodes.values.map { n ->
            val spec = specFor(n.containerItemId)
            ContainerTargetHud(
                containerId = n.containerId,
                label = spec?.label ?: "Container",
                depth = depthOf(n.containerId),
                usedMl = usedVolumeMl(n.containerId),
                capacityMl = spec?.innerVolumeMl ?: 0,
                canAccept = true,
            )
        }

        val activeSpec = activeNode?.let { specFor(it.containerItemId) }
        return ContainerBrowserHudState(
            rootContainers = targets.filter { it.depth == 0 },
            activeContainerId = activeNode?.containerId ?: 0,
            activeLabel = activeSpec?.label ?: "",
            activeUsedMl = activeNode?.let { usedVolumeMl(it.containerId) } ?: 0,
            activeCapacityMl = activeSpec?.innerVolumeMl ?: 0,
            activeTotalWeightGrams = activeNode?.let { totalWeightGrams(it.containerId) } ?: 0,
            activeIsRigid = activeSpec?.rigid ?: false,
            activeRule = activeNode?.rule ?: PocketRule(),
            breadcrumbs = crumbs,
            entries = entries,
            allContainerCount = nodes.size,
            totalStoredWeightGrams = totalStoredContentsWeightGrams(),
            moveTargets = targets,
        )
    }

    /** Compact ASCII serialization (`cont_v1|nextId|slotMap|node1;node2;...`). */
    fun encode(): String {
        val slotMap = slotToContainerId.entries.joinToString(",") { "${it.key}:${it.value}" }
        val nodeBlob = nodes.values.joinToString(";") { n ->
            val items = n.contents.joinToString(",") { it ->
                "${it.itemId}.${it.count}.${it.durability}.${it.childContainerId}"
            }
            val r = n.rule
            "${n.containerId}~${n.containerItemId}~${n.parentContainerId}~${if (r.autoInsert) 1 else 0}~${r.allowedCategory.code}~${r.priority}~$items"
        }
        return "cont_v1|$nextId|$slotMap|$nodeBlob"
    }

    fun decode(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        val parts = raw.split('|', limit = 4)
        if (parts.size < 4 || parts[0] != "cont_v1") return
        nextId = (parts[1].toIntOrNull() ?: 1).coerceAtLeast(1)
        if (parts[3].isNotBlank()) {
            for (chunk in parts[3].split(';')) {
                val f = chunk.split('~', limit = 7)
                if (f.size < 7) continue
                val cid = f[0].toIntOrNull() ?: continue
                val itemId = f[1].toIntOrNull() ?: continue
                val parentId = f[2].toIntOrNull() ?: 0
                val auto = f[3] == "1"
                val cat = PocketCategory.entries.firstOrNull { it.code == f[4] } ?: PocketCategory.ALL
                val prio = (f[5].toIntOrNull() ?: 5).coerceIn(1, 10)
                val node = ContainerNode(cid, itemId, parentId, PocketRule(auto, cat, prio))
                if (f[6].isNotBlank()) {
                    for (ic in f[6].split(',')) {
                        val iv = ic.split('.')
                        if (iv.size >= 4) {
                            val iid = iv[0].toIntOrNull() ?: continue
                            val cnt = (iv[1].toIntOrNull() ?: 1).coerceAtLeast(1)
                            val dur = iv[2].toIntOrNull() ?: 0
                            val childId = iv[3].toIntOrNull() ?: 0
                            node.contents.add(ContainerItem(iid, cnt, dur, childId))
                        }
                    }
                }
                nodes[cid] = node
                if (cid >= nextId) nextId = cid + 1
            }
        }
        if (parts[2].isNotBlank()) {
            for (pair in parts[2].split(',')) {
                val kv = pair.split(':')
                if (kv.size == 2) {
                    val slot = kv[0].toIntOrNull() ?: continue
                    val cid = kv[1].toIntOrNull() ?: continue
                    if (cid in nodes) slotToContainerId[slot] = cid
                }
            }
        }
    }

    companion object {
        const val MAX_NEST_DEPTH = 8

        val SPECS: Map<Int, NestedContainerSpec> = listOf(
            NestedContainerSpec(ItemId.MED_POUCH, "Medical Pouch", 2_500, 260, rigid = false, defaultCategory = PocketCategory.MEDS, defaultPriority = 9),
            NestedContainerSpec(ItemId.AMMO_CAN, "Steel Ammo Can", 3_400, 2_100, rigid = true, defaultCategory = PocketCategory.AMMO, defaultPriority = 9),
            NestedContainerSpec(ItemId.TACTICAL_POUCH, "Tactical Pouch", 3_200, 340, rigid = false, defaultCategory = PocketCategory.ALL, defaultPriority = 7),
            NestedContainerSpec(ItemId.DUFFEL_BAG, "Duffel Bag", 26_000, 980, rigid = false, defaultCategory = PocketCategory.ALL, defaultPriority = 5),
            NestedContainerSpec(ItemId.CARDBOARD_BOX, "Cardboard Box", 18_000, 420, rigid = true, defaultCategory = PocketCategory.MATERIALS, defaultPriority = 4),
            NestedContainerSpec(ItemId.TOOLBOX, "Metal Toolbox", 12_000, 2_400, rigid = true, defaultCategory = PocketCategory.TOOLS, defaultPriority = 8),
            NestedContainerSpec(ItemId.SCAVENGER_BACKPACK, "Scavenger Pack", 22_000, 820, rigid = false, defaultCategory = PocketCategory.ALL, defaultPriority = 6),
            NestedContainerSpec(ItemId.HIKING_PACK, "Hiking Pack", 36_000, 1_450, rigid = false, defaultCategory = PocketCategory.ALL, defaultPriority = 6),
            NestedContainerSpec(ItemId.CARGO_PANTS, "Cargo Pants", 4_200, 580, rigid = false, defaultCategory = PocketCategory.ALL, defaultPriority = 4),
        ).associateBy { it.itemId }

        fun specFor(itemId: Int): NestedContainerSpec? = SPECS[itemId]

        fun isContainerItem(itemId: Int): Boolean = itemId in SPECS

        fun categoryForItem(itemId: Int): PocketCategory {
            if (isContainerItem(itemId)) return PocketCategory.CONTAINERS
            return when (itemId) {
                ItemId.AMMO_9MM, ItemId.SHOTGUN_SHELLS, ItemId.RIFLE_ROUNDS,
                ItemId.GRENADE_40MM, ItemId.WOOD_ARROW, ItemId.STEEL_BOLT,
                ItemId.BROADHEAD_ARROW, ItemId.FIRE_ARROW -> PocketCategory.AMMO
                ItemId.BANDAGE, ItemId.MEDKIT, ItemId.TRAUMA_KIT, ItemId.ANTISEPTIC_VIAL,
                ItemId.PAINKILLERS, ItemId.ANTIBIOTICS, ItemId.SPLINT, ItemId.TOURNIQUET,
                ItemId.HEMOSTATIC_POWDER, ItemId.RESCUE_INHALER, ItemId.THERMOMETER,
                ItemId.COLD_FLU_MEDS, ItemId.COUGH_SYRUP, ItemId.PRUSSIAN_BLUE,
                ItemId.POTASSIUM_IODIDE, ItemId.CODEINE_TABS, ItemId.MORPHINE_AUTOINJECTOR -> PocketCategory.MEDS
                else -> when (ItemRegistry.get(itemId)?.category) {
                    ItemCategory.FOOD -> PocketCategory.FOOD
                    ItemCategory.WEAPON -> PocketCategory.WEAPONS
                    ItemCategory.TOOL -> PocketCategory.TOOLS
                    else -> PocketCategory.MATERIALS
                }
            }
        }
    }
}
