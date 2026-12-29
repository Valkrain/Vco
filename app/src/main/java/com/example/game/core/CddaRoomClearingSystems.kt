package com.example.game.core

import kotlin.math.roundToInt

/** A worn backpack dropped onto the floor along with the excess carried items stored inside it. */
data class DroppedPackState(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val packSlot: InventorySlot,
    val storedItems: List<InventorySlot>,
)

/** Dedicated waist Holster (sidearms) and belt Sheath (blades/pry tools) quick-draw rig state. */
data class QuickDrawRigState(
    val wearingHolster: Boolean = false,
    val wearingSheath: Boolean = false,
    val holsteredSlot: InventorySlot = InventorySlot(),
    val sheathedSlot: InventorySlot = InventorySlot(),
)

/** Armed C4 breaching charge counting down on a door or breakable wall. */
data class ArmedC4Charge(
    val id: Int,
    val x: Int,
    val y: Int,
    val z: Int,
    var remainingSec: Float = 4.0f,
    var beepAccum: Float = 0f,
)

/** Thrown wind-up noisemaker pulsing loud acoustic lures to pull zombies away from doorways. */
data class ActiveNoisemaker(
    val id: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    var remainingSec: Float = 14.0f,
    var pulseAccum: Float = 0.4f,
)

/** Shared rules, validation, close-quarters ratings, and persistence codecs for room-clearing gear. */
object CddaRoomClearingRules {
    const val SHOVE_STAMINA_COST = 14f
    const val SHOVE_COOLDOWN_SEC = 0.85f
    const val SHOVE_RANGE = 2.65f
    const val SHOVE_KNOCKBACK = 2.35f
    const val SHOVE_STAGGER_SEC = 0.95f

    const val PARRY_WINDOW_SEC = 0.28f
    const val PARRY_STAGGER_SEC = 1.45f
    const val BLOCK_BASE_STAMINA_COST = 11f
    const val PARRY_STAMINA_COST = 5f

    const val C4_FUSE_SECONDS = 4.0f
    const val C4_NOISE_DB = 95f
    const val NOISEMAKER_DURATION_SEC = 14.0f
    const val NOISEMAKER_PULSE_INTERVAL_SEC = 2.4f
    const val NOISEMAKER_PULSE_DB = 76f
    const val SMOKE_GRENADE_DURATION_SEC = 22.0f
    const val SMOKE_GRENADE_RADIUS = 4.6f
    const val LONGBOW_NOISE_DB = 11f
    const val CROSSBOW_NOISE_DB = 14f

    /** Pack drop is strictly gated on wearing a backpack item in [ArmorSlot.BACK]. */
    fun isWearableBackpack(itemId: Int): Boolean =
        itemId == ItemId.SCAVENGER_BACKPACK || itemId == ItemId.HIKING_PACK

    /** Valid compact firearms for the Pistol Holster quick-draw slot. */
    fun isHolsterCompatible(itemId: Int): Boolean =
        itemId == ItemId.PISTOL || itemId == ItemId.SMG

    /** Valid blades and compact pry tools for the Utility Sheath quick-draw slot. */
    fun isSheathCompatible(itemId: Int): Boolean = when (itemId) {
        ItemId.COMBAT_KNIFE,
        ItemId.STONE_KNIFE,
        ItemId.CROWBAR,
        ItemId.REINFORCED_CROWBAR,
        ItemId.PRIMITIVE_PRYBAR,
        ItemId.SCRAP_AXE,
        ItemId.WRENCH -> true
        else -> false
    }

    /** Damage mitigation fraction (0.45..0.78) when actively blocking incoming melee blows. */
    fun blockMitigationFor(heldItemId: Int, meleeLevel: Int): Float {
        val base = when (heldItemId) {
            ItemId.REINFORCED_CROWBAR, ItemId.PIKE, ItemId.SPEAR -> 0.68f
            ItemId.CROWBAR, ItemId.SCRAP_AXE, ItemId.WRENCH, ItemId.SCRAP_SHOVEL -> 0.62f
            ItemId.COMBAT_KNIFE, ItemId.STONE_KNIFE, ItemId.PRIMITIVE_PRYBAR -> 0.56f
            0 -> 0.45f
            else -> {
                val def = ItemRegistry.get(heldItemId)
                if (def != null && (def.category == ItemCategory.WEAPON || def.category == ItemCategory.TOOL)) 0.58f else 0.45f
            }
        }
        return (base + meleeLevel.coerceAtLeast(0) * 0.025f).coerceIn(0.45f, 0.78f)
    }

    /** Encodes a single [InventorySlot] compactly for skillsBlob metadata sections. */
    private fun encodeSlot(s: InventorySlot): String {
        if (s.isEmpty) return "0"
        val spoilTenths = (s.spoilSeconds * 10f).roundToInt()
        return "${s.itemId}:${s.count}:${s.durability}:${s.enchant}:$spoilTenths"
    }

    private fun decodeSlot(raw: String): InventorySlot {
        if (raw.isBlank() || raw == "0") return InventorySlot()
        val p = raw.split(':')
        val itemId = p.getOrNull(0)?.toIntOrNull() ?: return InventorySlot()
        val count = p.getOrNull(1)?.toIntOrNull() ?: 0
        if (itemId <= 0 || count <= 0) return InventorySlot()
        return InventorySlot(
            itemId = itemId,
            count = count,
            durability = p.getOrNull(2)?.toIntOrNull() ?: 0,
            enchant = p.getOrNull(3)?.toIntOrNull() ?: ToolEnchant.NONE,
            spoilSeconds = (p.getOrNull(4)?.toIntOrNull() ?: 0) / 10f,
        )
    }

    fun serializeQuickDrawRig(rig: QuickDrawRigState): String {
        if (!rig.wearingHolster && !rig.wearingSheath && rig.holsteredSlot.isEmpty && rig.sheathedSlot.isEmpty) {
            return ""
        }
        val hFlag = if (rig.wearingHolster) "1" else "0"
        val sFlag = if (rig.wearingSheath) "1" else "0"
        return "$hFlag~$sFlag~${encodeSlot(rig.holsteredSlot)}~${encodeSlot(rig.sheathedSlot)}"
    }

    fun deserializeQuickDrawRig(raw: String?): QuickDrawRigState {
        if (raw.isNullOrBlank()) return QuickDrawRigState()
        val p = raw.split('~')
        return QuickDrawRigState(
            wearingHolster = p.getOrNull(0) == "1",
            wearingSheath = p.getOrNull(1) == "1",
            holsteredSlot = decodeSlot(p.getOrNull(2).orEmpty()),
            sheathedSlot = decodeSlot(p.getOrNull(3).orEmpty()),
        )
    }

    fun serializeDroppedPacks(packs: List<DroppedPackState>): String {
        if (packs.isEmpty()) return ""
        return packs.joinToString(",") { pack ->
            val xTenths = (pack.x * 10f).roundToInt()
            val yTenths = (pack.y * 10f).roundToInt()
            val zTenths = (pack.z * 10f).roundToInt()
            val itemsEnc = pack.storedItems.filter { !it.isEmpty }.joinToString("^") { encodeSlot(it) }
            "${pack.id}~$xTenths~$yTenths~$zTenths~${encodeSlot(pack.packSlot)}~$itemsEnc"
        }
    }

    fun deserializeDroppedPacks(raw: String?): List<DroppedPackState> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = ArrayList<DroppedPackState>()
        for (entry in raw.split(',')) {
            val p = entry.split('~')
            if (p.size < 5) continue
            val id = p[0].toIntOrNull() ?: continue
            val x = (p[1].toIntOrNull() ?: continue) / 10f
            val y = (p[2].toIntOrNull() ?: continue) / 10f
            val z = (p[3].toIntOrNull() ?: continue) / 10f
            val packSlot = decodeSlot(p[4])
            if (packSlot.isEmpty) continue
            val stored = p.getOrNull(5)
                ?.takeIf { it.isNotBlank() }
                ?.split('^')
                ?.map { decodeSlot(it) }
                ?.filter { !it.isEmpty }
                ?: emptyList()
            out += DroppedPackState(id = id, x = x, y = y, z = z, packSlot = packSlot, storedItems = stored)
        }
        return out
    }
}
