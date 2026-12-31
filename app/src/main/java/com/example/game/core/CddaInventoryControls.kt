package com.example.game.core

import kotlin.math.min

/** Sort modes for CDDA backpack organization (slots 9..35; Quickbar & Worn Gear stay untouched). */
enum class PackSortMode(val shortLabel: String, val label: String) {
    WEIGHT("WT", "Weight"),
    VOLUME("VOL", "Volume"),
    CATEGORY("CAT", "Category"),
}

enum class GearLoadKind { AMMO, BATTERY }

/**
 * Specification for firearms and battery-powered gear that store loaded rounds or charge
 * inside [InventorySlot.durability] (persisted automatically with zero save schema changes).
 */
data class LoadedGearSpec(
    val kind: GearLoadKind,
    val loadItemId: Int,
    val maxUnits: Int,
    val chargePerUnit: Int,
    val unitLabel: String,
) {
    val maxDurability: Int get() = maxUnits * chargePerUnit
}

/** UI-safe snapshot of a ground drop within reach of the player in CDDA mode. */
data class NearbyGroundDropHud(
    val id: Long,
    val itemId: Int,
    val count: Int,
    val totalWeightGrams: Int,
    val totalVolumeMl: Int,
    val distance: Float,
    val isFilthy: Boolean = false,
)

sealed interface SlotSwapOutcome {
    data object Swapped : SlotSwapOutcome
    data class Stacked(val moved: Int) : SlotSwapOutcome
    data class Rejected(val reason: String) : SlotSwapOutcome
    data object NoOp : SlotSwapOutcome
}

object CddaInventoryControls {
    const val GROUND_REACH_RADIUS = 4.5f
    const val PACK_START = 9
    const val PACK_END = 35 // inclusive

    private val LOADED_GEAR_SPECS: Map<Int, LoadedGearSpec> = mapOf(
        ItemId.PISTOL to LoadedGearSpec(GearLoadKind.AMMO, ItemId.AMMO_9MM, maxUnits = 15, chargePerUnit = 1, unitLabel = "9mm"),
        ItemId.SMG to LoadedGearSpec(GearLoadKind.AMMO, ItemId.AMMO_9MM, maxUnits = 24, chargePerUnit = 1, unitLabel = "9mm"),
        ItemId.SHOTGUN to LoadedGearSpec(GearLoadKind.AMMO, ItemId.SHOTGUN_SHELLS, maxUnits = 6, chargePerUnit = 1, unitLabel = "Shells"),
        ItemId.RIFLE to LoadedGearSpec(GearLoadKind.AMMO, ItemId.RIFLE_ROUNDS, maxUnits = 10, chargePerUnit = 1, unitLabel = "Rounds"),
        ItemId.GRENADE_LAUNCHER to LoadedGearSpec(GearLoadKind.AMMO, ItemId.GRENADE_40MM, maxUnits = 4, chargePerUnit = 1, unitLabel = "40mm"),
        ItemId.MAG_9MM to LoadedGearSpec(GearLoadKind.AMMO, ItemId.AMMO_9MM, maxUnits = 15, chargePerUnit = 1, unitLabel = "9mm"),
        ItemId.MAG_SMG to LoadedGearSpec(GearLoadKind.AMMO, ItemId.AMMO_9MM, maxUnits = 24, chargePerUnit = 1, unitLabel = "9mm"),
        ItemId.MAG_RIFLE to LoadedGearSpec(GearLoadKind.AMMO, ItemId.RIFLE_ROUNDS, maxUnits = 10, chargePerUnit = 1, unitLabel = "Rounds"),
        ItemId.FLASHLIGHT to LoadedGearSpec(GearLoadKind.BATTERY, ItemId.BATTERY, maxUnits = 1, chargePerUnit = 100, unitLabel = "Battery"),
        ItemId.SIGNAL_RADIO to LoadedGearSpec(GearLoadKind.BATTERY, ItemId.BATTERY, maxUnits = 1, chargePerUnit = 100, unitLabel = "Battery"),
        ItemId.WELDING_TORCH to LoadedGearSpec(GearLoadKind.BATTERY, ItemId.BATTERY, maxUnits = 1, chargePerUnit = 100, unitLabel = "Battery"),
    )

    fun loadedGearSpecFor(itemId: Int): LoadedGearSpec? = LOADED_GEAR_SPECS[itemId]

    fun loadedUnits(slot: InventorySlot, spec: LoadedGearSpec): Int {
        val cap = if (spec.kind == GearLoadKind.AMMO && CddaFirearmSystem.isFirearm(slot.itemId)) {
            CddaFirearmMods.effectiveMagCapacity(slot) * spec.chargePerUnit
        } else {
            spec.maxDurability
        }
        return (slot.durability.coerceIn(0, cap) / spec.chargePerUnit.coerceAtLeast(1))
    }

    fun loadedStatusLabel(slot: InventorySlot): String? {
        val spec = loadedGearSpecFor(slot.itemId) ?: return null
        val units = loadedUnits(slot, spec)
        return when (spec.kind) {
            GearLoadKind.AMMO -> {
                val maxUnits = if (CddaFirearmSystem.isFirearm(slot.itemId)) {
                    CddaFirearmMods.effectiveMagCapacity(slot)
                } else {
                    spec.maxUnits
                }
                val modSuffix = if (CddaFirearmSystem.isFirearm(slot.itemId)) {
                    val cnt = CddaFirearmMods.installedCount(slot)
                    if (cnt > 0) " · ${cnt}M" else ""
                } else ""
                if (CddaFirearmSystem.isJammed(slot)) {
                    "JAM! $units/$maxUnits$modSuffix"
                } else {
                    val foul = CddaFirearmSystem.foulingOf(slot)
                    val base = if (CddaFirearmSystem.isSpareMagazine(slot.itemId)) "Spare $units/$maxUnits" else "Mag $units/$maxUnits$modSuffix"
                    if (foul >= CddaFirearmSystem.FOULING_WARN_THRESHOLD) "$base · ${foul}%" else base
                }
            }
            GearLoadKind.BATTERY -> if (units > 0) "Bat ${(slot.durability.coerceIn(0, spec.maxDurability) * 100) / spec.maxDurability}%" else "No Bat"
        }
    }

    /**
     * Merges matching stackable items in Backpack slots `9..35` and sorts them according to [mode].
     * Quickbar slots (`0..8`) and worn gear slots (`36..40`) are preserved exactly as arranged.
     */
    fun sortBackpack(slots: Array<InventorySlot>, mode: PackSortMode) {
        val end = min(PACK_END, slots.lastIndex)
        if (PACK_START > end) return

        // Step 1: Collect and merge matching stackables
        val merged = ArrayList<InventorySlot>(end - PACK_START + 1)
        for (i in PACK_START..end) {
            val s = slots[i]
            if (s.isEmpty) continue
            val maxStack = ItemRegistry.get(s.itemId)?.maxStack ?: 64
            if (s.enchant == ToolEnchant.NONE && s.durability == 0 && maxStack > 1) {
                var rem = s.count
                for (j in merged.indices) {
                    if (rem <= 0) break
                    val existing = merged[j]
                    if (existing.itemId == s.itemId &&
                        existing.enchant == ToolEnchant.NONE &&
                        existing.durability == 0 &&
                        existing.count < maxStack
                    ) {
                        val take = min(rem, maxStack - existing.count)
                        val blended = FoodSpoilageEngine.blendSpoilSeconds(existing.count, existing.spoilSeconds, take, s.spoilSeconds)
                        merged[j] = existing.copy(count = existing.count + take, spoilSeconds = blended)
                        rem -= take
                    }
                }
                while (rem > 0) {
                    val chunk = min(rem, maxStack)
                    merged.add(InventorySlot(s.itemId, chunk, spoilSeconds = s.spoilSeconds))
                    rem -= chunk
                }
            } else {
                merged.add(s)
            }
        }

        // Step 2: Sort according to requested CDDA mode
        val comparator = when (mode) {
            PackSortMode.WEIGHT -> compareByDescending<InventorySlot> {
                CddaWeightAndEncumbrance.specFor(it.itemId).weightGrams * it.count
            }.thenBy { ItemRegistry.nameOf(it.itemId) }
            PackSortMode.VOLUME -> compareByDescending<InventorySlot> {
                CddaWeightAndEncumbrance.specFor(it.itemId).volumeMl * it.count
            }.thenBy { ItemRegistry.nameOf(it.itemId) }
            PackSortMode.CATEGORY -> compareBy<InventorySlot> {
                ItemRegistry.get(it.itemId)?.category?.ordinal ?: Int.MAX_VALUE
            }.thenBy { ItemRegistry.nameOf(it.itemId) }
                .thenByDescending { it.count }
        }
        merged.sortWith(comparator)

        // Step 3: Write back into slots 9..35, padding trailing slots empty
        var writeIdx = PACK_START
        for (item in merged) {
            if (writeIdx > end) break
            slots[writeIdx++] = item
        }
        while (writeIdx <= end) {
            slots[writeIdx++] = InventorySlot()
        }
    }

    /**
     * Safely swaps or stacks two slots across Quickbar, Backpack, and Worn Gear.
     * Validates armor-slot compatibility so non-wearable items cannot enter worn slots.
     */
    fun safeSwapOrStack(slots: Array<InventorySlot>, from: Int, to: Int): SlotSwapOutcome {
        if (from !in slots.indices || to !in slots.indices || from == to) return SlotSwapOutcome.NoOp
        val src = slots[from]
        val dst = slots[to]
        if (src.isEmpty && dst.isEmpty) return SlotSwapOutcome.NoOp

        val srcArmor = ArmorSlot.entries.find { it.slotIndex == from }
        val dstArmor = ArmorSlot.entries.find { it.slotIndex == to }

        if (dstArmor != null && !src.isEmpty) {
            val req = ItemRegistry.get(src.itemId)?.armorSlot
            if (req != dstArmor) {
                val name = ItemRegistry.nameOf(src.itemId)
                return SlotSwapOutcome.Rejected("$name doesn't fit on ${dstArmor.label}")
            }
        }
        if (srcArmor != null && !dst.isEmpty) {
            val req = ItemRegistry.get(dst.itemId)?.armorSlot
            if (req != srcArmor) {
                val name = ItemRegistry.nameOf(dst.itemId)
                return SlotSwapOutcome.Rejected("$name doesn't fit on ${srcArmor.label}")
            }
        }

        // Merge matching stackable slots when neither is a worn slot
        if (srcArmor == null && dstArmor == null &&
            !src.isEmpty && !dst.isEmpty &&
            src.itemId == dst.itemId &&
            src.enchant == ToolEnchant.NONE && dst.enchant == ToolEnchant.NONE &&
            src.durability == 0 && dst.durability == 0
        ) {
            val maxStack = ItemRegistry.get(src.itemId)?.maxStack ?: 64
            if (dst.count < maxStack) {
                val move = min(src.count, maxStack - dst.count)
                val blended = FoodSpoilageEngine.blendSpoilSeconds(dst.count, dst.spoilSeconds, move, src.spoilSeconds)
                slots[to] = dst.copy(count = dst.count + move, spoilSeconds = blended)
                val left = src.count - move
                slots[from] = if (left <= 0) InventorySlot() else src.copy(count = left)
                return SlotSwapOutcome.Stacked(move)
            }
        }

        slots[from] = dst
        slots[to] = src
        return SlotSwapOutcome.Swapped
    }
}
