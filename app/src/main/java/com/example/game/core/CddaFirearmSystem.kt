package com.example.game.core

import kotlin.random.Random

/**
 * Detachable pre-loaded magazine specs, firearm fouling accumulation, jam probability,
 * jam clearing, and Gun Cleaning Kit maintenance for CDDA firearms.
 *
 * State packing (zero Room DB schema changes):
 * - Spare magazines (`MAG_9MM`, `MAG_SMG`, `MAG_RIFLE`) store loaded round count in `InventorySlot.durability`.
 * - Firearms store loaded round count in `InventorySlot.durability` AND pack fouling (0..100)
 *   plus jammed state (bit 8 = 0x100) inside `InventorySlot.enchant` (unused on CDDA guns).
 */
data class DetachableMagSpec(
    val firearmItemId: Int,
    val magItemId: Int,
    val ammoItemId: Int,
    val maxRounds: Int,
    val swapSeconds: Float,
)

data class ShotFoulingResult(
    val updatedSlot: InventorySlot,
    val newlyJammed: Boolean,
    val fouling: Int,
)

object CddaFirearmSystem {
    const val FOULING_MASK = 0x7F
    const val JAMMED_BIT = 0x100
    const val MAX_FOULING = 100
    const val FOULING_WARN_THRESHOLD = 40
    const val JAM_RISK_THRESHOLD = 30

    val DETACHABLE_MAG_SPECS: List<DetachableMagSpec> = listOf(
        DetachableMagSpec(
            firearmItemId = ItemId.PISTOL,
            magItemId = ItemId.MAG_9MM,
            ammoItemId = ItemId.AMMO_9MM,
            maxRounds = 15,
            swapSeconds = 1.15f,
        ),
        DetachableMagSpec(
            firearmItemId = ItemId.SMG,
            magItemId = ItemId.MAG_SMG,
            ammoItemId = ItemId.AMMO_9MM,
            maxRounds = 24,
            swapSeconds = 1.35f,
        ),
        DetachableMagSpec(
            firearmItemId = ItemId.RIFLE,
            magItemId = ItemId.MAG_RIFLE,
            ammoItemId = ItemId.RIFLE_ROUNDS,
            maxRounds = 10,
            swapSeconds = 1.45f,
        ),
    )

    private val byFirearm: Map<Int, DetachableMagSpec> = DETACHABLE_MAG_SPECS.associateBy { it.firearmItemId }
    private val byMag: Map<Int, DetachableMagSpec> = DETACHABLE_MAG_SPECS.associateBy { it.magItemId }

    fun isFirearm(itemId: Int): Boolean =
        itemId == ItemId.PISTOL ||
            itemId == ItemId.SMG ||
            itemId == ItemId.SHOTGUN ||
            itemId == ItemId.RIFLE ||
            itemId == ItemId.GRENADE_LAUNCHER

    fun isSpareMagazine(itemId: Int): Boolean = byMag.containsKey(itemId)

    fun magSpecForFirearm(itemId: Int): DetachableMagSpec? = byFirearm[itemId]

    fun magSpecForMagazine(itemId: Int): DetachableMagSpec? = byMag[itemId]

    fun foulingOf(slot: InventorySlot): Int =
        if (!isFirearm(slot.itemId)) 0 else (slot.enchant and FOULING_MASK).coerceIn(0, MAX_FOULING)

    fun isJammed(slot: InventorySlot): Boolean =
        isFirearm(slot.itemId) && (slot.enchant and JAMMED_BIT) != 0

    fun packState(fouling: Int, jammed: Boolean, existingEnchant: Int = 0): Int {
        val clamped = fouling.coerceIn(0, MAX_FOULING)
        val preservedMods = existingEnchant and FirearmModId.ALL_MODS_MASK
        val base = if (jammed) clamped or JAMMED_BIT else clamped
        return base or preservedMods
    }

    fun foulingPerShot(itemId: Int): Int = when (itemId) {
        ItemId.PISTOL -> 4
        ItemId.SMG -> 3
        ItemId.RIFLE -> 5
        ItemId.SHOTGUN -> 6
        ItemId.GRENADE_LAUNCHER -> 8
        else -> 0
    }

    /** Probability of a jam after firing at [fouling] level (0% below 30 fouling). */
    fun jamProbability(fouling: Int, skillLevel: Int): Float {
        if (fouling < JAM_RISK_THRESHOLD) return 0f
        val excess = (fouling - JAM_RISK_THRESHOLD) / (MAX_FOULING - JAM_RISK_THRESHOLD).toFloat()
        val baseChance = 0.03f + excess * excess * 0.27f
        val skillMitigation = (1f - skillLevel.coerceIn(0, 10) * 0.035f).coerceAtLeast(0.65f)
        return (baseChance * skillMitigation).coerceIn(0f, 0.35f)
    }

    fun applyShotFoulingAndJamRoll(
        slot: InventorySlot,
        skillLevel: Int,
        rng: Random,
        forceJamRoll: Float? = null,
    ): ShotFoulingResult {
        if (!isFirearm(slot.itemId)) return ShotFoulingResult(slot, false, 0)
        val nextFouling = (foulingOf(slot) + foulingPerShot(slot.itemId)).coerceAtMost(MAX_FOULING)
        val jamModMult = CddaFirearmMods.effectiveStats(slot).jamMult
        val prob = (jamProbability(nextFouling, skillLevel) * jamModMult).coerceIn(0f, 0.35f)
        val roll = forceJamRoll ?: rng.nextFloat()
        val jammed = prob > 0f && roll < prob
        return ShotFoulingResult(
            updatedSlot = slot.copy(enchant = packState(nextFouling, jammed, slot.enchant)),
            newlyJammed = jammed,
            fouling = nextFouling,
        )
    }

    fun clearJam(slot: InventorySlot): InventorySlot {
        if (!isFirearm(slot.itemId)) return slot
        val nextFouling = (foulingOf(slot) - 5).coerceAtLeast(0)
        return slot.copy(enchant = packState(nextFouling, jammed = false, slot.enchant))
    }

    fun cleanFirearm(slot: InventorySlot): InventorySlot {
        if (!isFirearm(slot.itemId)) return slot
        return slot.copy(enchant = packState(0, jammed = false, slot.enchant))
    }

    fun clearJamDuration(skillLevel: Int, cddaSpeed: Int): Float {
        val base = (1.65f - skillLevel.coerceIn(0, 10) * 0.08f).coerceAtLeast(0.75f)
        return CddaMovementAndTime.scaleDurationForSpeed(base, cddaSpeed).coerceAtLeast(0.55f)
    }

    fun cleanFirearmDuration(skillLevel: Int, cddaSpeed: Int): Float {
        val base = (2.8f - skillLevel.coerceIn(0, 10) * 0.12f).coerceAtLeast(1.2f)
        return CddaMovementAndTime.scaleDurationForSpeed(base, cddaSpeed).coerceAtLeast(0.9f)
    }

    /** Returns the slot index of the fullest pre-loaded spare magazine matching [firearmItemId], or -1 if none. */
    fun findBestLoadedSpareMagSlot(slots: Array<InventorySlot>, firearmItemId: Int): Int {
        val spec = magSpecForFirearm(firearmItemId) ?: return -1
        var bestIdx = -1
        var bestRounds = 0
        for (i in 0 until minOf(36, slots.size)) {
            val s = slots[i]
            if (s.itemId == spec.magItemId && s.durability > bestRounds) {
                bestRounds = s.durability
                bestIdx = i
            }
        }
        return bestIdx
    }

    /** Returns the slot index of any firearm in inventory needing cleaning or jam clearing (held preferred). */
    fun findBestFirearmToClean(slots: Array<InventorySlot>, selectedHotbarIndex: Int): Int {
        if (selectedHotbarIndex in slots.indices) {
            val held = slots[selectedHotbarIndex]
            if (isFirearm(held.itemId) && (foulingOf(held) > 0 || isJammed(held))) {
                return selectedHotbarIndex
            }
        }
        var bestIdx = -1
        var bestScore = 0
        for (i in 0 until minOf(36, slots.size)) {
            val s = slots[i]
            if (!isFirearm(s.itemId)) continue
            val score = foulingOf(s) + if (isJammed(s)) 120 else 0
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return bestIdx
    }
}
