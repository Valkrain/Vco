package com.example.game.core

import kotlin.math.roundToInt

/** Body regions tracked by CDDA-style clothing encumbrance. */
enum class BodyPart(val shortLabel: String, val label: String) {
    HEAD("HD", "Head"),
    TORSO("TO", "Torso"),
    LEGS("LG", "Legs"),
    FEET("FT", "Feet"),
}

/** CDDA armor/clothing layers. Items on the same body part & same layer incur stacking penalties. */
enum class ClothingLayer(val label: String) {
    CLOSE_TO_SKIN("Skin"),
    NORMAL("Normal"),
    OUTER("Outer"),
    STRAPPED("Strapped"),
}

/** Physical weight (grams) and displaced volume (milliliters) for one unit of an item. */
data class ItemPhysicalSpec(
    val weightGrams: Int,
    val volumeMl: Int,
)

/** Pocket storage, layer, and encumbrance attributes for wearable clothing, armor, or backpacks. */
data class WornGearSpec(
    val bodyPart: BodyPart,
    val layer: ClothingLayer,
    val baseEncumbrance: Int,
    val storageVolumeMl: Int = 0,
    val storageWeightGrams: Int = 0,
    val volumeEncumberModifier: Float = 0f,
    val isRigid: Boolean = false,
)

/** Per-limb breakdown matching CDDA: base + dynamic pocket fill + layer stacking penalty. */
data class LimbEncumbrance(
    val bodyPart: BodyPart,
    val base: Int,
    val pocketFill: Int,
    val layerPenalty: Int,
) {
    val total: Int get() = (base + pocketFill + layerPenalty).coerceAtLeast(0)
}

/** Full computed CDDA weight, volume, and clothing-encumbrance snapshot for the character. */
data class CddaEncumbranceSnapshot(
    val strength: Int,
    val weightCapacityGrams: Int,
    val maxPickupCapacityGrams: Int,
    val carriedWeightGrams: Int,
    val carriedVolumeMl: Int,
    val totalVolumeCapacityMl: Int,
    val head: LimbEncumbrance,
    val torso: LimbEncumbrance,
    val legs: LimbEncumbrance,
    val feet: LimbEncumbrance,
    val overburdened: Boolean,
    val overweightDowned: Boolean,
    val overVolume: Boolean,
    val legFootMoveCostPenalty: Int,
    val weightMoveCostPenalty: Int,
    val staminaDrainMultiplier: Float,
    val staminaRegenMultiplier: Float,
    val overburdenedWalkDrainPerSec: Float,
) {
    val totalEncumbranceMoveCost: Int get() = legFootMoveCostPenalty + weightMoveCostPenalty

    val weightRatio: Float
        get() = if (weightCapacityGrams > 0) carriedWeightGrams.toFloat() / weightCapacityGrams.toFloat() else 1f

    val volumeRatio: Float
        get() = if (totalVolumeCapacityMl > 0) carriedVolumeMl.toFloat() / totalVolumeCapacityMl.toFloat() else 1f

    fun limb(part: BodyPart): LimbEncumbrance = when (part) {
        BodyPart.HEAD -> head
        BodyPart.TORSO -> torso
        BodyPart.LEGS -> legs
        BodyPart.FEET -> feet
    }

    fun toHudState(): CddaEncumbranceHudState = CddaEncumbranceHudState(
        strength = strength,
        carriedWeightGrams = carriedWeightGrams,
        weightCapacityGrams = weightCapacityGrams,
        maxPickupCapacityGrams = maxPickupCapacityGrams,
        carriedVolumeMl = carriedVolumeMl,
        totalVolumeCapacityMl = totalVolumeCapacityMl,
        headEnc = head.total,
        torsoEnc = torso.total,
        legsEnc = legs.total,
        feetEnc = feet.total,
        overburdened = overburdened,
        overweightDowned = overweightDowned,
        overVolume = overVolume,
        moveCostPenalty = totalEncumbranceMoveCost,
    )
}

/** Flat UI-safe projection of [CddaEncumbranceSnapshot] carried inside [HudSnapshot]. */
data class CddaEncumbranceHudState(
    val strength: Int = CddaWeightAndEncumbrance.DEFAULT_STRENGTH,
    val carriedWeightGrams: Int = 0,
    val weightCapacityGrams: Int = CddaWeightAndEncumbrance.weightCapacityGrams(CddaWeightAndEncumbrance.DEFAULT_STRENGTH),
    val maxPickupCapacityGrams: Int = CddaWeightAndEncumbrance.maxPickupCapacityGrams(CddaWeightAndEncumbrance.DEFAULT_STRENGTH),
    val carriedVolumeMl: Int = 0,
    val totalVolumeCapacityMl: Int = CddaWeightAndEncumbrance.BASE_BODY_VOLUME_ML,
    val headEnc: Int = 0,
    val torsoEnc: Int = 0,
    val legsEnc: Int = 0,
    val feetEnc: Int = 0,
    val overburdened: Boolean = false,
    val overweightDowned: Boolean = false,
    val overVolume: Boolean = false,
    val moveCostPenalty: Int = 0,
) {
    val weightRatio: Float
        get() = if (weightCapacityGrams > 0) carriedWeightGrams.toFloat() / weightCapacityGrams.toFloat() else 0f
    val volumeRatio: Float
        get() = if (totalVolumeCapacityMl > 0) carriedVolumeMl.toFloat() / totalVolumeCapacityMl.toFloat() else 0f
}

/**
 * CDDA-grounded weight capacity, worn-clothing pocket volume, dynamic `volume_encumber_modifier`
 * scaling, layer stacking penalties, and limb-encumbrance consequences.
 *
 * Key formulas:
 * - Safe weight capacity: `13_000 g + strength * 4_000 g` (45.0 kg at default STR 8).
 * - Hard pickup ceiling: `2.0x` safe weight capacity (90.0 kg at STR 8).
 * - Total pocket volume: `BASE_BODY_VOLUME_ML` (1.0 L) + sum of worn clothing/pack storage volumes.
 * - Dynamic pocket encumbrance: `round((filledMl / 250f) * volumeEncumberModifier)` for non-rigid packs.
 * - Layer penalty: on the same `(BodyPart, ClothingLayer)`, `sum(max(base, 2 if base<=1)) - maxItem`.
 * - Move cost penalty: scaled from leg/foot encumbrance plus overburdened excess weight ratio.
 */
object CddaWeightAndEncumbrance {
    const val DEFAULT_STRENGTH = 8
    const val BASE_WEIGHT_CAPACITY_GRAMS = 13_000
    const val GRAMS_PER_STRENGTH = 4_000
    const val MAX_PICKUP_MULTIPLIER = 2

    /** Bare-hands / waistband emergency capacity so an unclad character can still pick up clothes. */
    const val BASE_BODY_VOLUME_ML = 1_000

    /** Historical CDDA rule: 1 raw encumbrance point per 250 mL before `volume_encumber_modifier`. */
    const val ML_PER_ENCUMBRANCE_UNIT = 250f

    fun weightCapacityGrams(strength: Int = DEFAULT_STRENGTH): Int =
        BASE_WEIGHT_CAPACITY_GRAMS + strength.coerceIn(1, 30) * GRAMS_PER_STRENGTH

    fun maxPickupCapacityGrams(strength: Int = DEFAULT_STRENGTH): Int =
        weightCapacityGrams(strength) * MAX_PICKUP_MULTIPLIER

    /** Exact physical weight & volume for every CDDA item, with sensible category fallbacks. */
    fun specFor(itemId: Int): ItemPhysicalSpec {
        EXACT_SPECS[itemId]?.let { return it }
        val def = ItemRegistry.get(itemId) ?: return ItemPhysicalSpec(weightGrams = 100, volumeMl = 100)
        return when (def.category) {
            ItemCategory.BLOCK -> ItemPhysicalSpec(weightGrams = 1_200, volumeMl = 750)
            ItemCategory.TOOL -> ItemPhysicalSpec(weightGrams = 850, volumeMl = 600)
            ItemCategory.WEAPON -> ItemPhysicalSpec(weightGrams = 1_400, volumeMl = 900)
            ItemCategory.ARMOR -> when (def.armorSlot) {
                ArmorSlot.HELMET -> ItemPhysicalSpec(weightGrams = 1_100, volumeMl = 1_250)
                ArmorSlot.CHEST -> ItemPhysicalSpec(weightGrams = 3_600, volumeMl = 3_000)
                ArmorSlot.LEGS -> ItemPhysicalSpec(weightGrams = 2_400, volumeMl = 2_000)
                ArmorSlot.BOOTS -> ItemPhysicalSpec(weightGrams = 1_400, volumeMl = 1_500)
                ArmorSlot.BACK -> ItemPhysicalSpec(weightGrams = 1_300, volumeMl = 2_500)
                ArmorSlot.BASE_TORSO -> ItemPhysicalSpec(weightGrams = 420, volumeMl = 600)
                ArmorSlot.OUTER_TORSO -> ItemPhysicalSpec(weightGrams = 1_900, volumeMl = 2_400)
                ArmorSlot.HANDS -> ItemPhysicalSpec(weightGrams = 320, volumeMl = 450)
                null -> ItemPhysicalSpec(weightGrams = 800, volumeMl = 800)
            }
            ItemCategory.FOOD -> ItemPhysicalSpec(weightGrams = 300, volumeMl = 250)
            ItemCategory.ORB -> ItemPhysicalSpec(weightGrams = 400, volumeMl = 250)
            ItemCategory.MATERIAL -> ItemPhysicalSpec(weightGrams = 150, volumeMl = 120)
        }
    }

    /** Clothing layer, base encumbrance, and pocket storage capacity for wearable items. */
    fun wornGearFor(itemId: Int): WornGearSpec? {
        EXACT_WORN_GEAR[itemId]?.let { return it }
        val def = ItemRegistry.get(itemId) ?: return null
        val slot = def.armorSlot ?: return null
        val heavyArmor = def.armorDefense >= 3.0f
        return when (slot) {
            ArmorSlot.HELMET -> WornGearSpec(
                bodyPart = BodyPart.HEAD,
                layer = if (heavyArmor) ClothingLayer.OUTER else ClothingLayer.NORMAL,
                baseEncumbrance = (6 + (def.armorDefense * 2.5f)).roundToInt().coerceIn(4, 24),
                isRigid = heavyArmor,
            )
            ArmorSlot.CHEST -> WornGearSpec(
                bodyPart = BodyPart.TORSO,
                layer = if (heavyArmor) ClothingLayer.OUTER else ClothingLayer.NORMAL,
                baseEncumbrance = (10 + (def.armorDefense * 2.2f)).roundToInt().coerceIn(8, 32),
                storageVolumeMl = if (heavyArmor) 1_000 else 2_000,
                storageWeightGrams = if (heavyArmor) 3_000 else 4_000,
                volumeEncumberModifier = if (heavyArmor) 0f else 0.5f,
                isRigid = heavyArmor,
            )
            ArmorSlot.LEGS -> WornGearSpec(
                bodyPart = BodyPart.LEGS,
                layer = if (heavyArmor) ClothingLayer.OUTER else ClothingLayer.NORMAL,
                baseEncumbrance = (7 + (def.armorDefense * 2.0f)).roundToInt().coerceIn(6, 26),
                storageVolumeMl = if (heavyArmor) 750 else 2_500,
                storageWeightGrams = if (heavyArmor) 2_000 else 5_000,
                volumeEncumberModifier = if (heavyArmor) 0f else 0.5f,
                isRigid = heavyArmor,
            )
            ArmorSlot.BOOTS -> WornGearSpec(
                bodyPart = BodyPart.FEET,
                layer = ClothingLayer.NORMAL,
                baseEncumbrance = (6 + (def.armorDefense * 2.0f)).roundToInt().coerceIn(5, 22),
                isRigid = heavyArmor,
            )
            ArmorSlot.BACK -> WornGearSpec(
                bodyPart = BodyPart.TORSO,
                layer = ClothingLayer.STRAPPED,
                baseEncumbrance = 8,
                storageVolumeMl = 18_000,
                storageWeightGrams = 25_000,
                volumeEncumberModifier = 0.45f,
            )
            ArmorSlot.BASE_TORSO -> WornGearSpec(
                bodyPart = BodyPart.TORSO,
                layer = ClothingLayer.CLOSE_TO_SKIN,
                baseEncumbrance = 2,
                storageVolumeMl = 0,
            )
            ArmorSlot.OUTER_TORSO -> WornGearSpec(
                bodyPart = BodyPart.TORSO,
                layer = ClothingLayer.OUTER,
                baseEncumbrance = 9,
                storageVolumeMl = 3_500,
                storageWeightGrams = 7_000,
                volumeEncumberModifier = 0.45f,
            )
            ArmorSlot.HANDS -> WornGearSpec(
                bodyPart = BodyPart.TORSO,
                layer = ClothingLayer.NORMAL,
                baseEncumbrance = 3,
                storageVolumeMl = 0,
            )
        }
    }

    /**
     * CDDA layer stacking penalty for multiple items on the exact same [BodyPart] and [ClothingLayer].
     * Items with base encumbrance 0..1 count as 2 when stacked; the single bulkiest item is free.
     */
    fun layerPenaltyFor(worn: List<WornGearSpec>): Int {
        if (worn.size <= 1) return 0
        val byGroup = worn.groupBy { it.bodyPart to it.layer }
        var total = 0
        for ((_, group) in byGroup) {
            if (group.size <= 1) continue
            val eff = group.map { if (it.baseEncumbrance <= 1) 2 else it.baseEncumbrance }
            total += eff.sum() - (eff.maxOrNull() ?: 0)
        }
        return total
    }

    /**
     * Computes full CDDA weight, volume, and clothing encumbrance from inventory slots.
     * - Slots `0..35` count toward both **weight** and **pocket volume**.
     * - Worn slots (`ArmorSlot.entries`, `36..40`) contribute to **weight** and provide **pocket volume**
     *   (worn gear does not consume its own pocket volume).
     */
    fun computeState(
        slots: Array<InventorySlot>,
        strength: Int = DEFAULT_STRENGTH,
        pocketVolumeMultiplier: Float = 1.0f,
        extraCarriedWeightGrams: Int = 0,
    ): CddaEncumbranceSnapshot {
        var carriedWeightG = extraCarriedWeightGrams.coerceAtLeast(0)
        var carriedVolumeMl = 0
        val wornSpecs = ArrayList<WornGearSpec>(ArmorSlot.entries.size)
        val effVolMult = pocketVolumeMultiplier.coerceIn(0.5f, 2.0f)

        val packLimit = minOf(36, slots.size)
        for (i in 0 until packLimit) {
            val s = slots[i]
            if (s.isEmpty) continue
            val spec = specFor(s.itemId)
            carriedWeightG += spec.weightGrams * s.count
            carriedVolumeMl += spec.volumeMl * s.count
        }

        val unfittedBonusByPart = HashMap<BodyPart, Int>(4)
        for (armor in ArmorSlot.entries) {
            val idx = armor.slotIndex
            if (idx !in slots.indices) continue
            val s = slots[idx]
            if (s.isEmpty) continue
            val spec = specFor(s.itemId)
            carriedWeightG += spec.weightGrams * s.count
            wornGearFor(s.itemId)?.let { gear ->
                val condMult = CddaClothingAndArmor.conditionOf(s).storageMult
                val scaledVol = (gear.storageVolumeMl * condMult * effVolMult).roundToInt().coerceAtLeast(0)
                wornSpecs.add(gear.copy(storageVolumeMl = scaledVol))
                if (CddaClothingAndArmor.isUnfitted(s)) {
                    val pen = CddaClothingAndArmor.unfittedEncumbrancePenalty(s.itemId)
                    unfittedBonusByPart[gear.bodyPart] = (unfittedBonusByPart[gear.bodyPart] ?: 0) + pen
                }
            }
        }

        val totalVolumeCapMl = BASE_BODY_VOLUME_ML + wornSpecs.sumOf { it.storageVolumeMl }
        val baseEncByPart = HashMap<BodyPart, Int>(4)
        val pocketEncByPart = HashMap<BodyPart, Int>(4)
        val layerPenByPart = HashMap<BodyPart, Int>(4)

        for (part in BodyPart.entries) {
            val partGear = wornSpecs.filter { it.bodyPart == part }
            baseEncByPart[part] = partGear.sumOf { it.baseEncumbrance } + (unfittedBonusByPart[part] ?: 0)
            layerPenByPart[part] = layerPenaltyFor(partGear)
        }

        // Distribute carried volume beyond the bare-body pocket across worn storage articles
        val volumeInPockets = (carriedVolumeMl - BASE_BODY_VOLUME_ML).coerceAtLeast(0)
        val totalPocketStorage = wornSpecs.sumOf { it.storageVolumeMl }
        if (volumeInPockets > 0 && totalPocketStorage > 0) {
            val clampedFillRatio = (volumeInPockets.toFloat() / totalPocketStorage.toFloat()).coerceIn(0f, 1f)
            for (gear in wornSpecs) {
                if (gear.storageVolumeMl <= 0 || gear.isRigid || gear.volumeEncumberModifier <= 0f) continue
                val filledMl = gear.storageVolumeMl * clampedFillRatio
                val dynEnc = ((filledMl / ML_PER_ENCUMBRANCE_UNIT) * gear.volumeEncumberModifier).roundToInt()
                pocketEncByPart[gear.bodyPart] = (pocketEncByPart[gear.bodyPart] ?: 0) + dynEnc
            }
        }

        val head = LimbEncumbrance(
            BodyPart.HEAD,
            baseEncByPart[BodyPart.HEAD] ?: 0,
            pocketEncByPart[BodyPart.HEAD] ?: 0,
            layerPenByPart[BodyPart.HEAD] ?: 0,
        )
        val torso = LimbEncumbrance(
            BodyPart.TORSO,
            baseEncByPart[BodyPart.TORSO] ?: 0,
            pocketEncByPart[BodyPart.TORSO] ?: 0,
            layerPenByPart[BodyPart.TORSO] ?: 0,
        )
        val legs = LimbEncumbrance(
            BodyPart.LEGS,
            baseEncByPart[BodyPart.LEGS] ?: 0,
            pocketEncByPart[BodyPart.LEGS] ?: 0,
            layerPenByPart[BodyPart.LEGS] ?: 0,
        )
        val feet = LimbEncumbrance(
            BodyPart.FEET,
            baseEncByPart[BodyPart.FEET] ?: 0,
            pocketEncByPart[BodyPart.FEET] ?: 0,
            layerPenByPart[BodyPart.FEET] ?: 0,
        )

        val weightCapG = weightCapacityGrams(strength)
        val maxPickupG = maxPickupCapacityGrams(strength)
        val overburdened = carriedWeightG > weightCapG
        val overweightDowned = carriedWeightG > maxPickupG
        val overVolume = carriedVolumeMl > totalVolumeCapMl

        // Unencumbered everyday starter clothing (~10 leg+foot enc) has tiny baseline penalty;
        // heavy armor + stuffed cargo pockets noticeably increase move cost like CDDA.
        val avgLegFootEnc = (legs.total + feet.total) / 2f
        val legFootPenalty = ((avgLegFootEnc - 10f).coerceAtLeast(0f) * 1.6f).roundToInt().coerceIn(0, 180)

        val weightPenalty = if (overburdened) {
            val excessRatio = (carriedWeightG - weightCapG).toFloat() / weightCapG.coerceAtLeast(1).toFloat()
            (12 + (excessRatio * 140f).roundToInt()).coerceIn(12, 220)
        } else 0

        // Torso encumbrance worsens stamina drain and slows recovery
        val torsoDrainFactor = 1f + (torso.total.coerceAtLeast(0) / 100f) * 0.45f
        val weightDrainFactor = if (overburdened) {
            val excessRatio = (carriedWeightG - weightCapG).toFloat() / weightCapG.coerceAtLeast(1).toFloat()
            1f + excessRatio * 0.90f
        } else 1f
        val staminaDrainMult = (torsoDrainFactor * weightDrainFactor).coerceIn(1.0f, 2.75f)
        val staminaRegenMult = (1f - (torso.total.coerceAtLeast(0) / 120f) * 0.45f).coerceIn(0.45f, 1.0f)

        val walkOverburdenDrain = if (overburdened) {
            val excessRatio = (carriedWeightG - weightCapG).toFloat() / weightCapG.coerceAtLeast(1).toFloat()
            (2.5f + excessRatio * 14f).coerceIn(2.5f, 18f)
        } else 0f

        return CddaEncumbranceSnapshot(
            strength = strength.coerceIn(1, 30),
            weightCapacityGrams = weightCapG,
            maxPickupCapacityGrams = maxPickupG,
            carriedWeightGrams = carriedWeightG,
            carriedVolumeMl = carriedVolumeMl,
            totalVolumeCapacityMl = totalVolumeCapMl,
            head = head,
            torso = torso,
            legs = legs,
            feet = feet,
            overburdened = overburdened,
            overweightDowned = overweightDowned,
            overVolume = overVolume,
            legFootMoveCostPenalty = legFootPenalty,
            weightMoveCostPenalty = weightPenalty,
            staminaDrainMultiplier = staminaDrainMult,
            staminaRegenMultiplier = staminaRegenMult,
            overburdenedWalkDrainPerSec = walkOverburdenDrain,
        )
    }

    /**
     * Returns how many units of [itemId] (up to [requestedCount]) can fit inside remaining
     * worn-clothing volume AND hard pickup weight capacity.
     */
    fun maxAddableCount(
        slots: Array<InventorySlot>,
        itemId: Int,
        requestedCount: Int,
        strength: Int = DEFAULT_STRENGTH,
        pocketVolumeMultiplier: Float = 1.0f,
    ): Int {
        if (itemId == 0 || requestedCount <= 0) return 0
        val state = computeState(slots, strength, pocketVolumeMultiplier)
        val spec = specFor(itemId)
        val remVol = (state.totalVolumeCapacityMl - state.carriedVolumeMl).coerceAtLeast(0)
        val remWt = (state.maxPickupCapacityGrams - state.carriedWeightGrams).coerceAtLeast(0)
        val byVol = if (spec.volumeMl > 0) remVol / spec.volumeMl else requestedCount
        val byWt = if (spec.weightGrams > 0) remWt / spec.weightGrams else requestedCount
        return minOf(requestedCount, byVol, byWt).coerceAtLeast(0)
    }

    fun formatWeight(grams: Int): String = if (grams >= 1000) {
        "%.1f kg".format(grams / 1000f)
    } else {
        "$grams g"
    }

    fun formatVolume(ml: Int): String = if (ml >= 1000) {
        "%.1f L".format(ml / 1000f)
    } else {
        "$ml mL"
    }

    private val EXACT_WORN_GEAR: Map<Int, WornGearSpec> = mapOf(
        ItemId.CLOTH_HOOD to WornGearSpec(
            bodyPart = BodyPart.HEAD,
            layer = ClothingLayer.NORMAL,
            baseEncumbrance = 4,
            storageVolumeMl = 0,
        ),
        ItemId.PADDED_VEST to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.NORMAL,
            baseEncumbrance = 10,
            storageVolumeMl = 3_000,
            storageWeightGrams = 6_000,
            volumeEncumberModifier = 0.5f,
        ),
        ItemId.CARGO_PANTS to WornGearSpec(
            bodyPart = BodyPart.LEGS,
            layer = ClothingLayer.NORMAL,
            baseEncumbrance = 6,
            storageVolumeMl = 5_000,
            storageWeightGrams = 8_000,
            volumeEncumberModifier = 0.5f,
        ),
        ItemId.CANVAS_BOOTS to WornGearSpec(
            bodyPart = BodyPart.FEET,
            layer = ClothingLayer.NORMAL,
            baseEncumbrance = 5,
            storageVolumeMl = 0,
        ),
        ItemId.SCAVENGER_BACKPACK to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.STRAPPED,
            baseEncumbrance = 8,
            storageVolumeMl = 24_000,
            storageWeightGrams = 35_000,
            volumeEncumberModifier = 0.4f,
        ),
        ItemId.THERMAL_UNDERSHIRT to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.CLOSE_TO_SKIN,
            baseEncumbrance = 2,
            storageVolumeMl = 0,
        ),
        ItemId.LEATHER_JACKET to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.OUTER,
            baseEncumbrance = 9,
            storageVolumeMl = 3_500,
            storageWeightGrams = 7_500,
            volumeEncumberModifier = 0.45f,
        ),
        ItemId.KEVLAR_VEST to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.NORMAL,
            baseEncumbrance = 14,
            storageVolumeMl = 2_000,
            storageWeightGrams = 5_000,
            volumeEncumberModifier = 0.25f,
            isRigid = true,
        ),
        ItemId.TACTICAL_GLOVES to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.CLOSE_TO_SKIN,
            baseEncumbrance = 3,
            storageVolumeMl = 0,
        ),
        ItemId.STEEL_HELMET to WornGearSpec(
            bodyPart = BodyPart.HEAD,
            layer = ClothingLayer.OUTER,
            baseEncumbrance = 12,
            storageVolumeMl = 0,
            isRigid = true,
        ),
        ItemId.HIKING_PACK to WornGearSpec(
            bodyPart = BodyPart.TORSO,
            layer = ClothingLayer.STRAPPED,
            baseEncumbrance = 11,
            storageVolumeMl = 38_000,
            storageWeightGrams = 52_000,
            volumeEncumberModifier = 0.42f,
        ),
    )

    private val EXACT_SPECS: Map<Int, ItemPhysicalSpec> = mapOf(
        // Weapons & tools
        ItemId.CROWBAR to ItemPhysicalSpec(1_360, 1_250),
        ItemId.REINFORCED_CROWBAR to ItemPhysicalSpec(1_850, 1_400),
        ItemId.PISTOL to ItemPhysicalSpec(850, 500),
        ItemId.SHOTGUN to ItemPhysicalSpec(3_100, 2_250),
        ItemId.RIFLE to ItemPhysicalSpec(3_600, 2_750),
        ItemId.FRAG_GRENADE to ItemPhysicalSpec(400, 250),
        ItemId.FLASHLIGHT to ItemPhysicalSpec(320, 250),
        ItemId.SCRAP_AXE to ItemPhysicalSpec(1_200, 1_000),
        ItemId.SCRAP_SHOVEL to ItemPhysicalSpec(1_450, 1_250),
        ItemId.WRENCH to ItemPhysicalSpec(650, 350),
        ItemId.WELDING_TORCH to ItemPhysicalSpec(2_200, 1_750),
        ItemId.IMPROVISED_LOCKPICK to ItemPhysicalSpec(35, 30),
        ItemId.LOCKPICK_KIT to ItemPhysicalSpec(180, 160),
        ItemId.SEWING_KIT to ItemPhysicalSpec(220, 250),
        ItemId.REPAIR_KIT to ItemPhysicalSpec(650, 600),
        ItemId.SIGNAL_RADIO to ItemPhysicalSpec(900, 750),
        ItemId.CAMP_FLARE to ItemPhysicalSpec(180, 160),
        // Ammo (per round/shell — small so stacks stay realistic)
        ItemId.AMMO_9MM to ItemPhysicalSpec(12, 5),
        ItemId.SHOTGUN_SHELLS to ItemPhysicalSpec(48, 22),
        ItemId.RIFLE_ROUNDS to ItemPhysicalSpec(25, 10),
        // Medical & food
        ItemId.BANDAGE to ItemPhysicalSpec(40, 60),
        ItemId.HERBAL_POULTICE to ItemPhysicalSpec(80, 90),
        ItemId.ANTISEPTIC_VIAL to ItemPhysicalSpec(120, 100),
        ItemId.MEDKIT to ItemPhysicalSpec(700, 750),
        ItemId.TRAUMA_KIT to ItemPhysicalSpec(1_300, 1_250),
        ItemId.SPLINT to ItemPhysicalSpec(420, 480),
        ItemId.MAKESHIFT_SPLINT to ItemPhysicalSpec(560, 620),
        ItemId.PAINKILLERS to ItemPhysicalSpec(45, 50),
        ItemId.ANTIBIOTICS to ItemPhysicalSpec(55, 55),
        ItemId.CANNED_FOOD to ItemPhysicalSpec(450, 350),
        ItemId.WATER_BOTTLE to ItemPhysicalSpec(520, 500),
        ItemId.MURKY_WATER to ItemPhysicalSpec(520, 500),
        ItemId.HERBAL_TEA to ItemPhysicalSpec(320, 300),
        ItemId.COOKED_RATION to ItemPhysicalSpec(380, 320),
        ItemId.BERRY_JAM to ItemPhysicalSpec(350, 280),
        ItemId.PICKLED_HERBS to ItemPhysicalSpec(280, 260),
        ItemId.CANNED_STEW to ItemPhysicalSpec(520, 420),
        ItemId.SMOKED_RATION to ItemPhysicalSpec(310, 260),
        ItemId.PRESERVED_MEAL to ItemPhysicalSpec(460, 380),
        ItemId.WILD_BERRIES to ItemPhysicalSpec(60, 75),
        ItemId.DRIED_BERRIES to ItemPhysicalSpec(45, 55),
        ItemId.WILD_HERBS to ItemPhysicalSpec(25, 45),
        // Crafting & salvage
        ItemId.SCRAP_METAL to ItemPhysicalSpec(280, 180),
        ItemId.STEEL_HARDWARE to ItemPhysicalSpec(180, 110),
        ItemId.REFINED_ALLOY to ItemPhysicalSpec(420, 220),
        ItemId.DUCT_TAPE to ItemPhysicalSpec(140, 150),
        ItemId.BATTERY to ItemPhysicalSpec(95, 65),
        ItemId.WOOD_PLANK to ItemPhysicalSpec(650, 500),
        ItemId.KINDLING to ItemPhysicalSpec(120, 140),
        ItemId.TINDER_BUNDLE to ItemPhysicalSpec(60, 100),
        ItemId.PLASTIC_SCRAP to ItemPhysicalSpec(60, 90),
        ItemId.CLOTH_RAG to ItemPhysicalSpec(50, 75),
        ItemId.CORDAGE to ItemPhysicalSpec(90, 90),
        ItemId.FABRIC_PATCH to ItemPhysicalSpec(85, 90),
        ItemId.GLASS_SHARD to ItemPhysicalSpec(90, 60),
        ItemId.RUBBER to ItemPhysicalSpec(160, 110),
        ItemId.COPPER_WIRE to ItemPhysicalSpec(70, 55),
        ItemId.NAILS to ItemPhysicalSpec(22, 10),
        ItemId.EMPTY_CAN to ItemPhysicalSpec(55, 220),
        ItemId.CASING_POWDER to ItemPhysicalSpec(18, 12),
        ItemId.BROKEN_ELECTRONICS to ItemPhysicalSpec(340, 260),
        ItemId.CIRCUIT_BOARD to ItemPhysicalSpec(140, 120),
        ItemId.ENGINE_PART to ItemPhysicalSpec(2_800, 1_900),
        ItemId.CHEMICAL_REAGENT to ItemPhysicalSpec(190, 160),
        // Clothing & backpack
        ItemId.CLOTH_HOOD to ItemPhysicalSpec(320, 450),
        ItemId.PADDED_VEST to ItemPhysicalSpec(1_450, 1_750),
        ItemId.CARGO_PANTS to ItemPhysicalSpec(920, 1_250),
        ItemId.CANVAS_BOOTS to ItemPhysicalSpec(1_150, 1_350),
        ItemId.SCAVENGER_BACKPACK to ItemPhysicalSpec(1_100, 2_250),
        // Placed CDDA furniture/stations
        ItemId.CDDA_STORE_SHELF to ItemPhysicalSpec(8_500, 6_500),
        ItemId.CDDA_TOOL_BIN to ItemPhysicalSpec(9_200, 6_000),
        ItemId.CDDA_PARK_BENCH to ItemPhysicalSpec(11_000, 8_000),
        ItemId.CDDA_SCRAP_PANEL to ItemPhysicalSpec(5_400, 3_200),
        ItemId.CDDA_CAMPFIRE to ItemPhysicalSpec(2_200, 1_800),
        ItemId.CDDA_SECURITY_SAFE to ItemPhysicalSpec(18_000, 10_000),
        ItemId.CDDA_REINFORCED_FRAME to ItemPhysicalSpec(4_500, 2_500),
        ItemId.CDDA_SNARE_TRAP to ItemPhysicalSpec(650, 500),
        // Phase 3 Combat weapons, 40mm ammo & Computers terminal prop
        ItemId.COMBAT_KNIFE to ItemPhysicalSpec(380, 260),
        ItemId.SPEAR to ItemPhysicalSpec(1_750, 1_400),
        ItemId.SMG to ItemPhysicalSpec(2_650, 2_100),
        ItemId.GRENADE_LAUNCHER to ItemPhysicalSpec(3_900, 3_100),
        ItemId.GRENADE_40MM to ItemPhysicalSpec(240, 180),
        ItemId.CDDA_COMPUTER_TERMINAL to ItemPhysicalSpec(14_000, 9_500),
        // Subsurface maps & lights
        ItemId.GLOWSTICK to ItemPhysicalSpec(45, 40),
        ItemId.ROAD_MAP to ItemPhysicalSpec(85, 95),
        ItemId.METRO_MAP to ItemPhysicalSpec(90, 95),
        ItemId.LAB_BLUEPRINT to ItemPhysicalSpec(110, 110),
        // Tier 2 Skill Books, Technical Manuals & File Folders
        ItemId.BOOK_SURVIVAL_GUIDE to ItemPhysicalSpec(520, 620),
        ItemId.BOOK_WORKSHOP_MANUAL to ItemPhysicalSpec(680, 740),
        ItemId.BOOK_TAILORING_MAGAZINE to ItemPhysicalSpec(260, 340),
        ItemId.BOOK_FIRST_AID_MANUAL to ItemPhysicalSpec(590, 660),
        ItemId.BOOK_ELECTRONICS_TEXTBOOK to ItemPhysicalSpec(980, 920),
        ItemId.BOOK_MECHANICS_MANUAL to ItemPhysicalSpec(1_050, 980),
        ItemId.BOOK_GUNSMITH_DIGEST to ItemPhysicalSpec(640, 710),
        ItemId.FOLDER_PHARMA_DOSSIER to ItemPhysicalSpec(310, 420),
        ItemId.FOLDER_MILITARY_ORDNANCE to ItemPhysicalSpec(340, 450),
        ItemId.FOLDER_LAB_SYNTHESIS to ItemPhysicalSpec(360, 460),
        // Tier 2 Detachable Magazines, Maintenance, Gas Mask & Polearm
        ItemId.MAG_9MM to ItemPhysicalSpec(140, 110),
        ItemId.MAG_SMG to ItemPhysicalSpec(220, 180),
        ItemId.MAG_RIFLE to ItemPhysicalSpec(210, 175),
        ItemId.GUN_CLEANING_KIT to ItemPhysicalSpec(480, 420),
        ItemId.GAS_MASK to ItemPhysicalSpec(880, 1_150),
        ItemId.PIKE to ItemPhysicalSpec(2_450, 2_100),
        // Tier 3A Layered Clothing, Armor, Hiking Pack & Tailoring Patches
        ItemId.THERMAL_UNDERSHIRT to ItemPhysicalSpec(360, 520),
        ItemId.LEATHER_JACKET to ItemPhysicalSpec(1_850, 2_200),
        ItemId.KEVLAR_VEST to ItemPhysicalSpec(3_200, 2_600),
        ItemId.TACTICAL_GLOVES to ItemPhysicalSpec(280, 360),
        ItemId.STEEL_HELMET to ItemPhysicalSpec(1_420, 1_650),
        ItemId.HIKING_PACK to ItemPhysicalSpec(1_850, 3_400),
        ItemId.LEATHER_PATCH to ItemPhysicalSpec(130, 110),
        ItemId.KEVLAR_PLATE to ItemPhysicalSpec(460, 280),
        // Early-Game Fragile Primitive Tools
        ItemId.STONE_KNIFE to ItemPhysicalSpec(260, 220),
        ItemId.PRIMITIVE_PRYBAR to ItemPhysicalSpec(980, 820),
        ItemId.STONE_HAMMER to ItemPhysicalSpec(1_150, 960),
        // v4 Renewable Water & Preservation
        ItemId.WATER_JERRYCAN to ItemPhysicalSpec(1_450, 3_200),
        ItemId.ITEM_RAIN_FUNNEL to ItemPhysicalSpec(2_800, 4_500),
        ItemId.ITEM_SMOKING_RACK to ItemPhysicalSpec(3_400, 5_200),
        // v5 Disassembly, Butchery & Unified Liquids
        ItemId.SCREWDRIVER to ItemPhysicalSpec(240, 180),
        ItemId.COOKING_POT to ItemPhysicalSpec(1_100, 2_400),
        ItemId.METAL_CANTEEN to ItemPhysicalSpec(480, 950),
        ItemId.EMPTY_BOTTLE to ItemPhysicalSpec(65, 450),
        ItemId.RAW_HIDE to ItemPhysicalSpec(900, 1_100),
        ItemId.FAT_TALLOW to ItemPhysicalSpec(250, 240),
        ItemId.ANIMAL_BONE to ItemPhysicalSpec(320, 280),
        ItemId.SINEW to ItemPhysicalSpec(70, 80),
        ItemId.LAMP_OIL to ItemPhysicalSpec(620, 750),
        ItemId.ITEM_BUTCHER_RACK to ItemPhysicalSpec(3_800, 5_600),
        // Craftable Firearm Mods
        ItemId.MOD_SUPPRESSOR to ItemPhysicalSpec(380, 320),
        ItemId.MOD_REFLEX_SIGHT to ItemPhysicalSpec(220, 180),
        ItemId.MOD_EXTENDED_MAG to ItemPhysicalSpec(310, 260),
        ItemId.MOD_FOREGRIP to ItemPhysicalSpec(190, 210),
        ItemId.MOD_COMPENSATOR to ItemPhysicalSpec(210, 140),
        ItemId.MOD_WEAPON_LIGHT to ItemPhysicalSpec(180, 160),
        // Smart Power-Grid Controls
        ItemId.ITEM_MASTER_SWITCH to ItemPhysicalSpec(1_400, 1_800),
        ItemId.ITEM_DARKNESS_SENSOR to ItemPhysicalSpec(850, 950),
        ItemId.ITEM_MOTION_SENSOR to ItemPhysicalSpec(920, 1_050),
        ItemId.ITEM_TIMER_RELAY to ItemPhysicalSpec(980, 1_100),
        // Room-Clearing & Breaching Gear (605..614)
        ItemId.PISTOL_HOLSTER to ItemPhysicalSpec(260, 320),
        ItemId.UTILITY_SHEATH to ItemPhysicalSpec(220, 260),
        ItemId.MOLOTOV_COCKTAIL to ItemPhysicalSpec(640, 520),
        ItemId.SMOKE_GRENADE to ItemPhysicalSpec(460, 340),
        ItemId.WINDUP_NOISEMAKER to ItemPhysicalSpec(310, 260),
        ItemId.C4_BREACHING_CHARGE to ItemPhysicalSpec(780, 480),
        ItemId.SURVIVAL_LONGBOW to ItemPhysicalSpec(1_050, 1_650),
        ItemId.COMPOUND_CROSSBOW to ItemPhysicalSpec(2_850, 2_400),
        ItemId.WOOD_ARROW to ItemPhysicalSpec(38, 28),
        ItemId.STEEL_BOLT to ItemPhysicalSpec(46, 26),
        // Radiation Instrumentation, Antirad Meds & Martial Arts Manuals (615..622)
        ItemId.GEIGER_COUNTER to ItemPhysicalSpec(780, 620),
        ItemId.PRUSSIAN_BLUE to ItemPhysicalSpec(85, 75),
        ItemId.POTASSIUM_IODIDE to ItemPhysicalSpec(65, 60),
        ItemId.BOOK_MA_BRAWLING to ItemPhysicalSpec(580, 640),
        ItemId.BOOK_MA_BOXING to ItemPhysicalSpec(620, 680),
        ItemId.BOOK_MA_KRAV_MAGA to ItemPhysicalSpec(640, 700),
        ItemId.BOOK_MA_ESKRIMA to ItemPhysicalSpec(560, 620),
        ItemId.BOOK_MA_SWORDSMANSHIP to ItemPhysicalSpec(760, 780),
        // Hygiene Washing & Survival Stimulants (623..628)
        ItemId.WASHBOARD to ItemPhysicalSpec(1_150, 1_400),
        ItemId.SOAP_BAR to ItemPhysicalSpec(120, 110),
        ItemId.LIQUID_DETERGENT to ItemPhysicalSpec(880, 920),
        ItemId.BREWED_COFFEE to ItemPhysicalSpec(340, 320),
        ItemId.ENERGY_DRINK to ItemPhysicalSpec(460, 470),
        ItemId.COMBAT_STIM_INJECTOR to ItemPhysicalSpec(95, 85),
        // Insulated Shock/Acid Gear (629..631)
        ItemId.RUBBER_BOOTS to ItemPhysicalSpec(1_350, 2_200),
        ItemId.INSULATED_GLOVES to ItemPhysicalSpec(340, 460),
        ItemId.HAZMAT_SUIT to ItemPhysicalSpec(2_600, 5_500),
        // Expanded Archery & Silent Throwing (632..636)
        ItemId.BROADHEAD_ARROW to ItemPhysicalSpec(48, 30),
        ItemId.FIRE_ARROW to ItemPhysicalSpec(56, 36),
        ItemId.BROADHEAD_ARROWHEAD to ItemPhysicalSpec(22, 12),
        ItemId.THROWING_KNIFE to ItemPhysicalSpec(240, 180),
        ItemId.STEEL_JAVELIN to ItemPhysicalSpec(920, 760),
        // Homestead Metalwork & Charcoal Processing (637..641)
        ItemId.CHARCOAL_FUEL to ItemPhysicalSpec(180, 280),
        ItemId.STEEL_ARMOR_PLATE to ItemPhysicalSpec(1_100, 620),
        ItemId.CHARCOAL_KILN_KIT to ItemPhysicalSpec(8_500, 6_000),
        ItemId.MAKESHIFT_FORGE_KIT to ItemPhysicalSpec(9_200, 6_500),
        ItemId.IRON_ANVIL_KIT to ItemPhysicalSpec(12_000, 5_000),
        // Tier 1 Hemostasis
        ItemId.TOURNIQUET to ItemPhysicalSpec(110, 120),
        ItemId.HEMOSTATIC_POWDER to ItemPhysicalSpec(90, 80),
        // Tier 2 Nested Containers (empty shell weight & exterior volume)
        ItemId.MED_POUCH to ItemPhysicalSpec(260, 1_100),
        ItemId.AMMO_CAN to ItemPhysicalSpec(2_100, 3_600),
        ItemId.TACTICAL_POUCH to ItemPhysicalSpec(340, 1_450),
        ItemId.DUFFEL_BAG to ItemPhysicalSpec(980, 4_200),
        ItemId.CARDBOARD_BOX to ItemPhysicalSpec(420, 6_500),
        ItemId.TOOLBOX to ItemPhysicalSpec(2_400, 5_200),
        // Tier 2 Trait Gear
        ItemId.RESCUE_INHALER to ItemPhysicalSpec(55, 65),
        ItemId.EYEGLASSES to ItemPhysicalSpec(40, 85),
        ItemId.BIFOCALS to ItemPhysicalSpec(45, 90),
        ItemId.GLASSES_STRAP to ItemPhysicalSpec(25, 40),
        // Tier 2 Diagnostics & Targeted Meds
        ItemId.THERMOMETER to ItemPhysicalSpec(60, 75),
        ItemId.COLD_FLU_MEDS to ItemPhysicalSpec(55, 55),
        ItemId.COUGH_SYRUP to ItemPhysicalSpec(280, 260),
        // Tier 2 Classic CDDA Substances
        ItemId.CIGARETTES to ItemPhysicalSpec(25, 60),
        ItemId.NICOTINE_GUM to ItemPhysicalSpec(40, 45),
        ItemId.BEER_CAN to ItemPhysicalSpec(380, 355),
        ItemId.WHISKEY_BOTTLE to ItemPhysicalSpec(760, 750),
        ItemId.CODEINE_TABS to ItemPhysicalSpec(45, 45),
        ItemId.MORPHINE_AUTOINJECTOR to ItemPhysicalSpec(85, 70),
        ItemId.AMPHETAMINE_PILLS to ItemPhysicalSpec(40, 40),
        // Tier 3 Wave 1: Expanded Fluids & Chemical Vessels
        ItemId.CHEMICAL_CAN to ItemPhysicalSpec(1_320, 2_800),
        ItemId.ACID_BOTTLE to ItemPhysicalSpec(620, 580),
        ItemId.BLEACH_BOTTLE to ItemPhysicalSpec(680, 720),
        ItemId.AMMONIA_BOTTLE to ItemPhysicalSpec(640, 700),
        ItemId.ALCOHOL_BOTTLE to ItemPhysicalSpec(560, 620),
        ItemId.SOLVENT_BOTTLE to ItemPhysicalSpec(610, 650),
        ItemId.BLOOD_VIAL to ItemPhysicalSpec(140, 120),
        ItemId.BARK_TANNIN_JUG to ItemPhysicalSpec(920, 950),
        ItemId.MILK_BOTTLE to ItemPhysicalSpec(680, 650),
        // Tier 3 Wave 1: Power Grid Expansion, Appliances & Extension Cable
        ItemId.ITEM_EXTENSION_CABLE to ItemPhysicalSpec(860, 780),
        ItemId.ITEM_ELECTRIC_OVEN to ItemPhysicalSpec(4_800, 6_400),
        ItemId.ITEM_DEHYDRATOR to ItemPhysicalSpec(3_200, 4_200),
        ItemId.ITEM_WATER_HEATER to ItemPhysicalSpec(4_400, 5_800),
        ItemId.ITEM_WELDING_RIG to ItemPhysicalSpec(5_200, 6_200),
        ItemId.ITEM_ELECTRIC_FENCE to ItemPhysicalSpec(2_200, 2_600),
        // Tier 3 Wave 2A: Reloadable Traps & Livestock Gear
        ItemId.ITEM_LANDMINE to ItemPhysicalSpec(2_400, 1_800),
        ItemId.ITEM_SHOTGUN_TRAP to ItemPhysicalSpec(3_400, 2_900),
        ItemId.ITEM_CROSSBOW_TRAP to ItemPhysicalSpec(2_900, 2_700),
        ItemId.ITEM_SPIKED_PIT to ItemPhysicalSpec(3_800, 4_200),
        ItemId.ITEM_ACID_FIRE_TRAP to ItemPhysicalSpec(2_600, 2_400),
        ItemId.CHICKEN_EGG to ItemPhysicalSpec(65, 65),
        ItemId.ANIMAL_FEED to ItemPhysicalSpec(420, 620),
        ItemId.TETHER_ROPE to ItemPhysicalSpec(480, 560),
        ItemId.HORSE_SADDLE to ItemPhysicalSpec(5_400, 8_200),
        ItemId.SADDLEBAGS to ItemPhysicalSpec(2_100, 4_600),
        ItemId.RAW_CHICKEN to ItemPhysicalSpec(720, 680),
        // Tier 3 Wave 2B: Expanded Agriculture
        ItemId.CORN_SEEDS to ItemPhysicalSpec(25, 30),
        ItemId.CORN_COB to ItemPhysicalSpec(240, 260),
        ItemId.SEED_POTATO to ItemPhysicalSpec(180, 170),
        ItemId.POTATO to ItemPhysicalSpec(210, 190),
        ItemId.TOMATO_SEEDS to ItemPhysicalSpec(18, 22),
        ItemId.TOMATO to ItemPhysicalSpec(160, 180),
        ItemId.FLAX_SEEDS to ItemPhysicalSpec(20, 24),
        ItemId.FLAX_FIBER to ItemPhysicalSpec(85, 160),
        ItemId.HERB_SEEDS to ItemPhysicalSpec(16, 20),
        ItemId.FERTILIZER_COMPOST to ItemPhysicalSpec(650, 780),
        ItemId.FERTILIZER_NITER to ItemPhysicalSpec(520, 480),
        ItemId.DIGGING_STICK to ItemPhysicalSpec(620, 640),
        ItemId.STEEL_PLOW to ItemPhysicalSpec(4_200, 3_600),
        // Tier 3 Wave 2B: Leather Tanning Pipeline
        ItemId.CURED_HIDE to ItemPhysicalSpec(760, 920),
        ItemId.FUR_PELT to ItemPhysicalSpec(980, 1_240),
        ItemId.ITEM_CURING_RACK to ItemPhysicalSpec(3_600, 5_400),
        ItemId.ITEM_TANNING_VAT to ItemPhysicalSpec(4_800, 6_800),
        // Tier 3 Wave 2B: Pottery & Clay Metallurgy
        ItemId.WET_CLAY to ItemPhysicalSpec(540, 380),
        ItemId.UNFIRED_CLAY_JAR to ItemPhysicalSpec(820, 950),
        ItemId.UNFIRED_CLAY_BOWL to ItemPhysicalSpec(460, 560),
        ItemId.UNFIRED_CRUCIBLE to ItemPhysicalSpec(1_150, 1_100),
        ItemId.UNFIRED_INGOT_MOLD to ItemPhysicalSpec(1_050, 880),
        ItemId.CLAY_JAR to ItemPhysicalSpec(690, 950),
        ItemId.CLAY_BOWL to ItemPhysicalSpec(380, 560),
        ItemId.CLAY_CRUCIBLE to ItemPhysicalSpec(960, 1_100),
        ItemId.CLAY_INGOT_MOLD to ItemPhysicalSpec(890, 880),
        ItemId.ITEM_CLAY_KILN to ItemPhysicalSpec(7_800, 6_400),
    )
}
