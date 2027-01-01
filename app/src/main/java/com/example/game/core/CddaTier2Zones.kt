package com.example.game.core

import kotlin.math.max
import kotlin.math.min

/** Painted ground zone types for base sorting and auto-loot management. */
enum class BaseZoneKind(
    val code: String,
    val label: String,
    val shortLabel: String,
    val accentHex: Long,
) {
    LOOT_UNSORTED("U", "Loot: Unsorted", "Unsorted", 0xFF94A3B8),
    FOOD("F", "Food & Drink", "Food", 0xFF34D399),
    MEDS("M", "Medical", "Meds", 0xFFFB7185),
    WEAPONS("W", "Weapons & Ammo", "Weapons", 0xFFF59E0B),
    TOOLS("T", "Tools & Gear", "Tools", 0xFF38BDF8),
    MATERIALS("R", "Materials", "Mats", 0xFFA78BFA),
    FUEL("G", "Fuel & Energy", "Fuel", 0xFFFACC15),
    TRASH("X", "Trash / Discard", "Trash", 0xFF64748B),
}

/** One painted rectangular base zone on the XZ world plane. */
data class BaseZone(
    val id: Int,
    val kind: BaseZoneKind,
    val minX: Int,
    val minZ: Int,
    val maxX: Int,
    val maxZ: Int,
    val y: Int,
) {
    val width: Int get() = (maxX - minX) + 1
    val depth: Int get() = (maxZ - minZ) + 1
    val area: Int get() = width * depth

    fun contains(x: Int, z: Int): Boolean = x in minX..maxX && z in minZ..maxZ

    fun centerX(): Float = (minX + maxX + 1) * 0.5f
    fun centerZ(): Float = (minZ + maxZ + 1) * 0.5f
}

/** Planned item movement produced by Sort-to-Zone before executing timed sorting. */
data class ZoneSortMove(
    val sourceSlotIndex: Int,
    val itemId: Int,
    val count: Int,
    val targetZoneId: Int,
    val targetZoneKind: BaseZoneKind,
    val targetX: Int,
    val targetY: Int,
    val targetZ: Int,
)

/** Category-filtered auto-pickup preferences with explicit whitelist/blacklist item IDs. */
data class AutoPickupSettings(
    val enabled: Boolean = false,
    val enabledCategories: Set<BaseZoneKind> = setOf(
        BaseZoneKind.FOOD,
        BaseZoneKind.MEDS,
        BaseZoneKind.WEAPONS,
        BaseZoneKind.TOOLS,
        BaseZoneKind.MATERIALS,
        BaseZoneKind.FUEL,
    ),
    val whitelistItemIds: Set<Int> = emptySet(),
    val blacklistItemIds: Set<Int> = emptySet(),
) {
    fun shouldPickup(itemId: Int): Boolean {
        if (!enabled) return false
        if (itemId in blacklistItemIds) return false
        if (itemId in whitelistItemIds) return true
        val kind = BaseZoneManager.classifyItem(itemId)
        return kind in enabledCategories && kind != BaseZoneKind.TRASH
    }

    fun encode(): String {
        val cats = enabledCategories.joinToString(",") { it.code }
        val wl = whitelistItemIds.sorted().joinToString(",")
        val bl = blacklistItemIds.sorted().joinToString(",")
        return "apkp_v1|${if (enabled) 1 else 0}|$cats|$wl|$bl"
    }

    companion object {
        fun decode(raw: String?): AutoPickupSettings {
            if (raw.isNullOrBlank()) return AutoPickupSettings()
            val p = raw.split('|', limit = 5)
            if (p.size < 5 || p[0] != "apkp_v1") return AutoPickupSettings()
            val en = p[1] == "1"
            val cats = p[2].split(',').mapNotNull { c ->
                BaseZoneKind.entries.firstOrNull { it.code == c }
            }.toSet()
            val wl = p[3].split(',').mapNotNull { it.toIntOrNull() }.toSet()
            val bl = p[4].split(',').mapNotNull { it.toIntOrNull() }.toSet()
            return AutoPickupSettings(en, cats, wl, bl)
        }
    }
}

/** HUD snapshot for Zones tab and Edit Zones floor overlay. */
data class ZonesHudState(
    val editMode: Boolean = false,
    val activePaintKind: BaseZoneKind = BaseZoneKind.FOOD,
    val pendingCornerX: Int? = null,
    val pendingCornerZ: Int? = null,
    val zones: List<BaseZone> = emptyList(),
    val pendingSortCount: Int = 0,
    val lastSortSummary: String = "",
)

/** HUD snapshot for Auto-Pickup configuration. */
data class AutoPickupHudState(
    val enabled: Boolean = false,
    val enabledCategories: Set<BaseZoneKind> = emptySet(),
    val whitelistCount: Int = 0,
    val blacklistCount: Int = 0,
)

/** Manages painted rectangular ground zones, item classification, and Sort-to-Zone transfer plans. */
class BaseZoneManager {
    private val zones = ArrayList<BaseZone>()
    private var nextZoneId: Int = 1

    fun clear() {
        zones.clear()
        nextZoneId = 1
    }

    fun allZones(): List<BaseZone> = zones.toList()

    fun paintZone(
        kind: BaseZoneKind,
        x1: Int,
        z1: Int,
        x2: Int,
        z2: Int,
        y: Int,
    ): BaseZone {
        val loX = min(x1, x2)
        val hiX = max(x1, x2)
        val loZ = min(z1, z2)
        val hiZ = max(z1, z2)
        // Enforce compact sensible max footprint per zone paint
        val clampedHiX = min(hiX, loX + MAX_ZONE_SPAN - 1)
        val clampedHiZ = min(hiZ, loZ + MAX_ZONE_SPAN - 1)
        val zone = BaseZone(nextZoneId++, kind, loX, loZ, clampedHiX, clampedHiZ, y)
        // Limit total painted zones to keep saves crisp
        if (zones.size >= MAX_ZONES) {
            zones.removeAt(0)
        }
        zones.add(zone)
        return zone
    }

    fun deleteZone(zoneId: Int): Boolean = zones.removeAll { it.id == zoneId }

    fun zoneAt(x: Int, z: Int): BaseZone? = zones.lastOrNull { it.contains(x, z) }

    fun findZoneFor(kind: BaseZoneKind): BaseZone? = zones.firstOrNull { it.kind == kind }

    /**
     * Builds a Sort-to-Zone plan mapping every inventory item (excluding hotbar gear 0..8 and worn slots 36..43)
     * that has a matching painted destination zone (or fallback to LOOT_UNSORTED if player carries trash/misc).
     */
    fun planSortFromInventory(slots: Array<InventorySlot>): List<ZoneSortMove> {
        if (zones.isEmpty()) return emptyList()
        val moves = ArrayList<ZoneSortMove>()
        val packStart = 9
        val packEnd = min(slots.size, 36)
        for (idx in packStart until packEnd) {
            val slot = slots[idx]
            if (slot.isEmpty) continue
            val kind = classifyItem(slot.itemId)
            val dest = findZoneFor(kind) ?: continue
            moves.add(
                ZoneSortMove(
                    sourceSlotIndex = idx,
                    itemId = slot.itemId,
                    count = slot.count,
                    targetZoneId = dest.id,
                    targetZoneKind = dest.kind,
                    targetX = (dest.minX + dest.maxX) / 2,
                    targetY = dest.y,
                    targetZ = (dest.minZ + dest.maxZ) / 2,
                ),
            )
        }
        return moves
    }

    fun encode(): String {
        val body = zones.joinToString(";") { z ->
            "${z.id},${z.kind.code},${z.minX},${z.minZ},${z.maxX},${z.maxZ},${z.y}"
        }
        return "zone_v1|$nextZoneId|$body"
    }

    fun decode(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        val parts = raw.split('|', limit = 3)
        if (parts.size < 3 || parts[0] != "zone_v1") return
        nextZoneId = (parts[1].toIntOrNull() ?: 1).coerceAtLeast(1)
        if (parts[2].isBlank()) return
        for (chunk in parts[2].split(';')) {
            val f = chunk.split(',')
            if (f.size < 7) continue
            val id = f[0].toIntOrNull() ?: continue
            val kind = BaseZoneKind.entries.firstOrNull { it.code == f[1] } ?: continue
            val minX = f[2].toIntOrNull() ?: continue
            val minZ = f[3].toIntOrNull() ?: continue
            val maxX = f[4].toIntOrNull() ?: continue
            val maxZ = f[5].toIntOrNull() ?: continue
            val y = f[6].toIntOrNull() ?: 0
            zones.add(BaseZone(id, kind, min(minX, maxX), min(minZ, maxZ), max(minX, maxX), max(minZ, maxZ), y))
            if (id >= nextZoneId) nextZoneId = id + 1
        }
    }

    companion object {
        const val MAX_ZONES = 24
        const val MAX_ZONE_SPAN = 16

        fun classifyItem(itemId: Int): BaseZoneKind = when (itemId) {
            ItemId.EMPTY_CAN, ItemId.EMPTY_BOTTLE, ItemId.BROKEN_ELECTRONICS, ItemId.GLASS_SHARD -> BaseZoneKind.TRASH
            ItemId.FUEL_CAN, ItemId.BATTERY, ItemId.CHARCOAL_FUEL, ItemId.LAMP_OIL, ItemId.KINDLING -> BaseZoneKind.FUEL
            ItemId.BANDAGE, ItemId.MEDKIT, ItemId.TRAUMA_KIT, ItemId.ANTISEPTIC_VIAL,
            ItemId.PAINKILLERS, ItemId.ANTIBIOTICS, ItemId.SPLINT, ItemId.TOURNIQUET,
            ItemId.HEMOSTATIC_POWDER, ItemId.RESCUE_INHALER, ItemId.THERMOMETER,
            ItemId.COLD_FLU_MEDS, ItemId.COUGH_SYRUP, ItemId.PRUSSIAN_BLUE,
            ItemId.POTASSIUM_IODIDE, ItemId.CODEINE_TABS, ItemId.MORPHINE_AUTOINJECTOR,
            ItemId.HERBAL_POULTICE, ItemId.ANESTHETIC_KIT -> BaseZoneKind.MEDS
            ItemId.AMMO_9MM, ItemId.SHOTGUN_SHELLS, ItemId.RIFLE_ROUNDS, ItemId.GRENADE_40MM,
            ItemId.WOOD_ARROW, ItemId.STEEL_BOLT, ItemId.BROADHEAD_ARROW, ItemId.FIRE_ARROW,
            ItemId.FRAG_GRENADE, ItemId.MOLOTOV_COCKTAIL, ItemId.SMOKE_GRENADE,
            ItemId.C4_BREACHING_CHARGE, ItemId.MAG_9MM, ItemId.MAG_SMG, ItemId.MAG_RIFLE -> BaseZoneKind.WEAPONS
            else -> when (ItemRegistry.get(itemId)?.category) {
                ItemCategory.FOOD -> BaseZoneKind.FOOD
                ItemCategory.WEAPON -> BaseZoneKind.WEAPONS
                ItemCategory.TOOL, ItemCategory.ARMOR -> BaseZoneKind.TOOLS
                ItemCategory.MATERIAL, ItemCategory.BLOCK -> BaseZoneKind.MATERIALS
                else -> BaseZoneKind.LOOT_UNSORTED
            }
        }
    }
}
