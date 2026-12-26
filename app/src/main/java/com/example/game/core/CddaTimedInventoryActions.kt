package com.example.game.core

import kotlin.math.roundToInt

/**
 * Pure CDDA-style timing calculations for hotbar switching, Paper Doll equipping/unequipping,
 * swapping/changing gear, stowing back into the pack, dropping items, and pulping corpses.
 *
 * Every action duration scales inversely with [cddaSpeed] (via [CddaMovementAndTime.scaleDurationForSpeed])
 * and reflects the physical bulk (weight + volume) of the items being manipulated, creating real
 * tactical hesitation when zombies are nearby because the world moves live during the action.
 */
object CddaTimedInventoryActions {
    private const val MIN_ACTION_SECONDS = 0.28f
    private const val MAX_SINGLE_ACTION_SECONDS = 4.2f

    /** True if [slotIndex] belongs to one of the worn Paper Doll slots (36..40). */
    fun isWornSlot(slotIndex: Int): Boolean = ArmorSlot.entries.any { it.slotIndex == slotIndex }

    /** True if [slotIndex] is on the quick hotbar (0..8). */
    fun isHotbarSlot(slotIndex: Int): Boolean = slotIndex in 0..8

    /** True if [slotIndex] is inside the backpack grid (9..35). */
    fun isPackSlot(slotIndex: Int): Boolean = slotIndex in 9..35

    /**
     * Physical bulk penalty in seconds for handling a single item (drawing, stowing, or packing).
     * Light items (bandages, knives, rags) add ~0.05-0.18s; bulky rifles/crowbars/armor add ~0.55-0.95s.
     */
    fun itemBulkSeconds(itemId: Int, count: Int = 1): Float {
        if (itemId == 0 || count <= 0) return 0f
        val spec = CddaWeightAndEncumbrance.specFor(itemId)
        val clampedCount = count.coerceIn(1, 8)
        val effectiveWeightKg = (spec.weightGrams * (1f + (clampedCount - 1) * 0.15f)) / 1000f
        val effectiveVolL = (spec.volumeMl * (1f + (clampedCount - 1) * 0.15f)) / 1000f
        return (effectiveWeightKg * 0.14f + effectiveVolL * 0.18f).coerceIn(0.05f, 0.95f)
    }

    /**
     * Duration to switch the active hotbar selection in CDDA mode.
     *
     * Returns `0f` (instant) ONLY when:
     * - [targetHotbarIndex] == [currentHotbarIndex] (already held in the Paper Doll hand), OR
     * - both the currently held slot and the target slot are empty.
     *
     * Otherwise computes stow time for the currently held item plus draw/wield time for the target item.
     */
    fun switchHotbarDuration(
        currentHotbarIndex: Int,
        targetHotbarIndex: Int,
        currentHeldSlot: InventorySlot,
        targetSlot: InventorySlot,
        cddaSpeed: Int,
    ): Float {
        if (currentHotbarIndex == targetHotbarIndex) return 0f
        if (currentHeldSlot.isEmpty && targetSlot.isEmpty) return 0f

        var baseSeconds = 0f
        if (!currentHeldSlot.isEmpty) {
            // Putting the currently held item away into belt/pack
            baseSeconds += 0.36f + itemBulkSeconds(currentHeldSlot.itemId, currentHeldSlot.count) * 0.65f
        }
        if (!targetSlot.isEmpty) {
            // Drawing / readying the target item into hand
            baseSeconds += 0.44f + itemBulkSeconds(targetSlot.itemId, targetSlot.count) * 0.85f
        }
        return scale(baseSeconds, cddaSpeed)
    }

    /** Human-readable action label for hotbar switching. */
    fun switchHotbarLabel(currentHeldSlot: InventorySlot, targetSlot: InventorySlot): String {
        return when {
            targetSlot.isEmpty && !currentHeldSlot.isEmpty ->
                "Stowing ${ItemRegistry.nameOf(currentHeldSlot.itemId)}"
            currentHeldSlot.isEmpty && !targetSlot.isEmpty ->
                "Wielding ${ItemRegistry.nameOf(targetSlot.itemId)}"
            else ->
                "Switching to ${ItemRegistry.nameOf(targetSlot.itemId)}"
        }
    }

    /**
     * Duration to equip/wear an armor piece or backpack onto its Paper Doll slot.
     * If [replacingSlot] is non-empty, includes unfastening/removing the previously worn item.
     */
    fun equipWearDuration(
        itemId: Int,
        armorSlot: ArmorSlot,
        replacingSlot: InventorySlot = InventorySlot(),
        cddaSpeed: Int,
    ): Float {
        val slotBase = when (armorSlot) {
            ArmorSlot.HELMET -> 1.15f
            ArmorSlot.BACK -> 1.35f
            ArmorSlot.BOOTS -> 1.50f
            ArmorSlot.LEGS -> 1.85f
            ArmorSlot.CHEST -> 2.05f
            ArmorSlot.BASE_TORSO -> 1.65f
            ArmorSlot.OUTER_TORSO -> 1.75f
            ArmorSlot.HANDS -> 0.85f
        }
        var baseSeconds = slotBase + itemBulkSeconds(itemId) * 0.45f
        if (!replacingSlot.isEmpty) {
            baseSeconds += rawUnequipBaseSeconds(replacingSlot.itemId, armorSlot) * 0.80f
        }
        return scale(baseSeconds, cddaSpeed)
    }

    /** Duration to remove/unequip a worn item from the Paper Doll into the pack. */
    fun unequipRemoveDuration(
        itemId: Int,
        armorSlot: ArmorSlot,
        cddaSpeed: Int,
    ): Float {
        val baseSeconds = rawUnequipBaseSeconds(itemId, armorSlot)
        return scale(baseSeconds, cddaSpeed)
    }

    private fun rawUnequipBaseSeconds(itemId: Int, armorSlot: ArmorSlot): Float {
        val slotBase = when (armorSlot) {
            ArmorSlot.HELMET -> 0.90f
            ArmorSlot.BACK -> 1.05f
            ArmorSlot.BOOTS -> 1.25f
            ArmorSlot.LEGS -> 1.50f
            ArmorSlot.CHEST -> 1.65f
            ArmorSlot.BASE_TORSO -> 1.35f
            ArmorSlot.OUTER_TORSO -> 1.30f
            ArmorSlot.HANDS -> 0.65f
        }
        return slotBase + itemBulkSeconds(itemId) * 0.35f
    }

    /** Duration to stow an item (such as the currently held weapon/tool) back into the pack. */
    fun stowToPackDuration(
        itemId: Int,
        count: Int = 1,
        cddaSpeed: Int,
    ): Float {
        if (itemId == 0) return 0f
        val baseSeconds = 0.62f + itemBulkSeconds(itemId, count) * 0.70f
        return scale(baseSeconds, cddaSpeed)
    }

    /**
     * Duration to drop an item onto the ground.
     * Dropping from hand is the fastest emergency move; dropping worn gear requires unfastening;
     * dropping from inside the pack takes brief rummaging.
     */
    fun dropItemDuration(
        slotIndex: Int,
        selectedHotbarIndex: Int,
        itemId: Int,
        count: Int,
        cddaSpeed: Int,
    ): Float {
        if (itemId == 0) return 0f
        val armorSlot = ArmorSlot.entries.find { it.slotIndex == slotIndex }
        val baseSeconds = when {
            armorSlot != null -> rawUnequipBaseSeconds(itemId, armorSlot) * 0.65f
            slotIndex == selectedHotbarIndex -> 0.34f + itemBulkSeconds(itemId, count) * 0.25f
            else -> 0.48f + itemBulkSeconds(itemId, count) * 0.38f
        }
        return scale(baseSeconds, cddaSpeed)
    }

    /**
     * Duration and descriptive label for swapping/changing items between [fromIndex] and [toIndex].
     */
    fun swapChangePlan(
        fromIndex: Int,
        toIndex: Int,
        fromSlot: InventorySlot,
        toSlot: InventorySlot,
        selectedHotbarIndex: Int,
        cddaSpeed: Int,
    ): Pair<Float, String> {
        val fromArmor = ArmorSlot.entries.find { it.slotIndex == fromIndex }
        val toArmor = ArmorSlot.entries.find { it.slotIndex == toIndex }

        // 1. Equipping / removing / changing worn gear on Paper Doll
        if (toArmor != null) {
            if (toSlot.isEmpty) {
                val dur = equipWearDuration(fromSlot.itemId, toArmor, InventorySlot(), cddaSpeed)
                return dur to "Wearing ${ItemRegistry.nameOf(fromSlot.itemId)}"
            } else {
                val dur = equipWearDuration(fromSlot.itemId, toArmor, toSlot, cddaSpeed)
                return dur to "Changing to ${ItemRegistry.nameOf(fromSlot.itemId)}"
            }
        }
        if (fromArmor != null) {
            if (toSlot.isEmpty) {
                val dur = unequipRemoveDuration(fromSlot.itemId, fromArmor, cddaSpeed)
                return dur to "Removing ${ItemRegistry.nameOf(fromSlot.itemId)}"
            } else {
                val dur = equipWearDuration(toSlot.itemId, fromArmor, fromSlot, cddaSpeed)
                return dur to "Changing to ${ItemRegistry.nameOf(toSlot.itemId)}"
            }
        }

        // 2. Stowing currently held item into empty pack slot
        if (fromIndex == selectedHotbarIndex && isPackSlot(toIndex) && toSlot.isEmpty && !fromSlot.isEmpty) {
            val dur = stowToPackDuration(fromSlot.itemId, fromSlot.count, cddaSpeed)
            return dur to "Stowing ${ItemRegistry.nameOf(fromSlot.itemId)}"
        }
        if (toIndex == selectedHotbarIndex && isPackSlot(fromIndex) && toSlot.isEmpty && !fromSlot.isEmpty) {
            val dur = scale(0.55f + itemBulkSeconds(fromSlot.itemId, fromSlot.count) * 0.80f, cddaSpeed)
            return dur to "Drawing ${ItemRegistry.nameOf(fromSlot.itemId)}"
        }

        // 3. Swapping involving the held slot
        if (fromIndex == selectedHotbarIndex || toIndex == selectedHotbarIndex) {
            val incoming = if (fromIndex == selectedHotbarIndex) toSlot else fromSlot
            val outgoing = if (fromIndex == selectedHotbarIndex) fromSlot else toSlot
            val base = 0.50f +
                itemBulkSeconds(outgoing.itemId, outgoing.count) * 0.65f +
                itemBulkSeconds(incoming.itemId, incoming.count) * 0.75f
            val label = if (!incoming.isEmpty) {
                "Changing to ${ItemRegistry.nameOf(incoming.itemId)}"
            } else {
                "Stowing ${ItemRegistry.nameOf(outgoing.itemId)}"
            }
            return scale(base, cddaSpeed) to label
        }

        // 4. Repacking / rearranging items in pack or off-hand hotbar slots
        val movedItem = if (!fromSlot.isEmpty) fromSlot else toSlot
        val base = 0.54f +
            itemBulkSeconds(fromSlot.itemId, fromSlot.count) * 0.45f +
            itemBulkSeconds(toSlot.itemId, toSlot.count) * 0.45f
        val label = if (toSlot.isEmpty) {
            "Packing ${ItemRegistry.nameOf(movedItem.itemId)}"
        } else {
            "Swapping ${ItemRegistry.nameOf(movedItem.itemId)}"
        }
        return scale(base, cddaSpeed) to label
    }

    /**
     * Duration to pulp a downed zombie corpse so it cannot reanimate.
     * Heavy blunt/melee tools and higher Melee skill speed it up slightly, while speed/encumbrance slows it down.
     */
    fun pulpCorpseDuration(
        heldItemId: Int,
        meleeLevel: Int,
        cddaSpeed: Int,
    ): Float {
        val heldDef = ItemRegistry.get(heldItemId)
        val weaponSpeedBonus = when {
            heldDef == null -> 0f
            heldDef.attackDamage >= 9f -> 0.55f
            heldDef.attackDamage >= 6f -> 0.35f
            heldDef.toolType != ToolType.NONE -> 0.22f
            else -> 0f
        }
        val skillBonus = (meleeLevel.coerceIn(0, 8) * 0.08f)
        val baseSeconds = (2.75f - weaponSpeedBonus - skillBonus).coerceIn(1.55f, 3.10f)
        return scale(baseSeconds, cddaSpeed)
    }

    /** Compact formatted time badge (e.g., "1.4s") for Paper Doll & Inspector UI hints. */
    fun formatSecondsShort(seconds: Float): String {
        val tenths = (seconds.coerceAtLeast(0f) * 10f).roundToInt()
        return "${tenths / 10}.${tenths % 10}s"
    }

    private fun scale(baseSeconds: Float, cddaSpeed: Int): Float {
        return CddaMovementAndTime.scaleDurationForSpeed(baseSeconds, cddaSpeed)
            .coerceIn(MIN_ACTION_SECONDS, MAX_SINGLE_ACTION_SECONDS)
    }
}
