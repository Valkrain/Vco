package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/** Material class determining repair/reinforce supplies and tailoring skill requirements. */
enum class ArmorMaterial(
    val label: String,
    val repairMaterialId: Int,
    val reinforceMaterialId: Int,
    val repairTailoringReq: Int,
    val reinforceTailoringReq: Int,
    val reinforceRequiresBook: Boolean = false,
) {
    CLOTH(
        label = "Cloth",
        repairMaterialId = ItemId.CLOTH_RAG,
        reinforceMaterialId = ItemId.FABRIC_PATCH,
        repairTailoringReq = 0,
        reinforceTailoringReq = 1,
    ),
    LEATHER(
        label = "Leather",
        repairMaterialId = ItemId.LEATHER_PATCH,
        reinforceMaterialId = ItemId.LEATHER_PATCH,
        repairTailoringReq = 1,
        reinforceTailoringReq = 2,
    ),
    KEVLAR(
        label = "Kevlar",
        repairMaterialId = ItemId.KEVLAR_PLATE,
        reinforceMaterialId = ItemId.KEVLAR_PLATE,
        repairTailoringReq = 2,
        reinforceTailoringReq = 3,
        reinforceRequiresBook = true,
    ),
    POLYMER_METAL(
        label = "Polymer/Steel",
        repairMaterialId = ItemId.SCRAP_METAL,
        reinforceMaterialId = ItemId.STEEL_HARDWARE,
        repairTailoringReq = 1,
        reinforceTailoringReq = 2,
    ),
}

/** CDDA-style garment degradation & reinforcement tiers. */
enum class GarmentCondition(
    val shortTag: String,
    val label: String,
    val accentHex: Long,
    val coverageMult: Float,
    val defenseMult: Float,
    val storageMult: Float,
    val warmthMult: Float,
) {
    REINFORCED("++", "Reinforced", 0xFF34D399, coverageMult = 1.0f, defenseMult = 1.25f, storageMult = 1.0f, warmthMult = 1.12f),
    INTACT("OK", "Intact", 0xFF38BDF8, coverageMult = 1.0f, defenseMult = 1.0f, storageMult = 1.0f, warmthMult = 1.0f),
    SCUFFED("|", "Scuffed", 0xFFFACC15, coverageMult = 0.90f, defenseMult = 0.85f, storageMult = 0.90f, warmthMult = 0.88f),
    TORN("\\|", "Torn", 0xFFF97316, coverageMult = 0.65f, defenseMult = 0.55f, storageMult = 0.65f, warmthMult = 0.62f),
    SHREDDED("X", "Shredded", 0xFFEF4444, coverageMult = 0.15f, defenseMult = 0.12f, storageMult = 0.10f, warmthMult = 0.15f),
}

enum class DamageKind(val label: String) {
    CUT("Cut"),
    BASH("Bash"),
    BALLISTIC("Ballistic"),
    ACID("Acid"),
    ELECTRIC("Electric"),
}

/** Result of corroding worn footwear while standing in a caustic acid pool. */
data class FootwearAcidOutcome(
    val bootName: String? = null,
    val durabilityLost: Int = 0,
    val newlyTorn: Boolean = false,
    val newlyShredded: Boolean = false,
    val protectedByRubber: Boolean = false,
)

/** Explicit CDDA garment protection, layer, coverage, and durability specification. */
data class CddaArmorSpec(
    val itemId: Int,
    val armorSlot: ArmorSlot,
    val layer: ClothingLayer,
    val coveredZones: Set<LimbZone>,
    val coveragePercent: Int,
    val cutDefense: Float,
    val bashDefense: Float,
    val acidDefense: Float,
    val material: ArmorMaterial,
    val maxDurability: Int,
    val warmthC: Float,
    val waterResistance: Float,
    val storageVolumeMl: Int = 0,
    val rigid: Boolean = false,
    val electricResist: Float = 0f,
    val acidWearScale: Float = 1f,
)

/** Per-zone armor & coverage HUD summary shown on the Character Sheet. */
data class CddaZoneArmorHud(
    val zone: LimbZone,
    val coveragePercent: Int,
    val cutDefense: Float,
    val bashDefense: Float,
    val acidDefense: Float,
    val layerCount: Int,
    val worstCondition: GarmentCondition?,
)

/** Result of resolving an incoming limb hit through worn CDDA clothing layers. */
data class ArmorHitResolution(
    val finalFleshDamage: Float,
    val absorbedDamage: Float,
    val hitGarmentNames: List<String>,
    val newlyTornNames: List<String>,
    val newlyShreddedNames: List<String>,
    val storageCapacityDropped: Boolean,
)

sealed interface TailoringActionCheck {
    data class Ready(
        val actionLabel: String,
        val durationSeconds: Float,
        val materialItemId: Int,
        val materialCount: Int,
        val toolItemId: Int,
    ) : TailoringActionCheck

    data class Blocked(val reason: String) : TailoringActionCheck
}

/**
 * Pure Kotlin CDDA Tier 3A layered clothing, coverage roll, combat rip/shred, and tailoring engine.
 *
 * State encoding (backward-compatible with existing InventorySlot fields):
 * - [InventorySlot.durability] stores current garment durability (`1..effectiveMaxDurability`), or `0` when
 *   either uninitialized (freshly constructed slot) or shredded (when [SHREDDED_BIT] is set in `enchant`).
 * - [InventorySlot.enchant] packs [REINFORCED_BIT] (`0x200`) for `++` reinforced garments and
 *   [SHREDDED_BIT] (`0x400`) when durability reaches `0` in combat.
 */
object CddaClothingAndArmor {
    const val REINFORCED_BIT = 0x200
    const val SHREDDED_BIT = 0x400
    const val FILTHY_BIT = 0x800
    const val UNFITTED_BIT = 0x1000

    private val LAYER_OUTER_TO_INNER = listOf(
        ClothingLayer.STRAPPED,
        ClothingLayer.OUTER,
        ClothingLayer.NORMAL,
        ClothingLayer.CLOSE_TO_SKIN,
    )

    val SPECS: Map<Int, CddaArmorSpec> = listOf(
        CddaArmorSpec(
            itemId = ItemId.CLOTH_HOOD,
            armorSlot = ArmorSlot.HELMET,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.HEAD),
            coveragePercent = 72,
            cutDefense = 1.4f,
            bashDefense = 1.1f,
            acidDefense = 0.5f,
            material = ArmorMaterial.CLOTH,
            maxDurability = 75,
            warmthC = 3.5f,
            waterResistance = 0.25f,
        ),
        CddaArmorSpec(
            itemId = ItemId.GAS_MASK,
            armorSlot = ArmorSlot.HELMET,
            layer = ClothingLayer.OUTER,
            coveredZones = setOf(LimbZone.HEAD),
            coveragePercent = 82,
            cutDefense = 2.6f,
            bashDefense = 2.2f,
            acidDefense = 4.5f,
            material = ArmorMaterial.POLYMER_METAL,
            maxDurability = 110,
            warmthC = 1.5f,
            waterResistance = 0.80f,
            rigid = true,
            electricResist = 0.18f,
        ),
        CddaArmorSpec(
            itemId = ItemId.STEEL_HELMET,
            armorSlot = ArmorSlot.HELMET,
            layer = ClothingLayer.OUTER,
            coveredZones = setOf(LimbZone.HEAD),
            coveragePercent = 88,
            cutDefense = 5.4f,
            bashDefense = 5.8f,
            acidDefense = 2.8f,
            material = ArmorMaterial.POLYMER_METAL,
            maxDurability = 150,
            warmthC = 2.0f,
            waterResistance = 0.75f,
            rigid = true,
        ),
        CddaArmorSpec(
            itemId = ItemId.THERMAL_UNDERSHIRT,
            armorSlot = ArmorSlot.BASE_TORSO,
            layer = ClothingLayer.CLOSE_TO_SKIN,
            coveredZones = setOf(LimbZone.TORSO, LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM),
            coveragePercent = 94,
            cutDefense = 0.9f,
            bashDefense = 0.8f,
            acidDefense = 0.4f,
            material = ArmorMaterial.CLOTH,
            maxDurability = 80,
            warmthC = 6.5f,
            waterResistance = 0.15f,
        ),
        CddaArmorSpec(
            itemId = ItemId.PADDED_VEST,
            armorSlot = ArmorSlot.CHEST,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.TORSO),
            coveragePercent = 84,
            cutDefense = 2.8f,
            bashDefense = 3.2f,
            acidDefense = 1.0f,
            material = ArmorMaterial.CLOTH,
            maxDurability = 110,
            warmthC = 7.5f,
            waterResistance = 0.35f,
            storageVolumeMl = 3_000,
        ),
        CddaArmorSpec(
            itemId = ItemId.KEVLAR_VEST,
            armorSlot = ArmorSlot.CHEST,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.TORSO),
            coveragePercent = 90,
            cutDefense = 6.5f,
            bashDefense = 4.6f,
            acidDefense = 2.2f,
            material = ArmorMaterial.KEVLAR,
            maxDurability = 175,
            warmthC = 4.5f,
            waterResistance = 0.50f,
            storageVolumeMl = 2_000,
            rigid = true,
        ),
        CddaArmorSpec(
            itemId = ItemId.LEATHER_JACKET,
            armorSlot = ArmorSlot.OUTER_TORSO,
            layer = ClothingLayer.OUTER,
            coveredZones = setOf(LimbZone.TORSO, LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM),
            coveragePercent = 88,
            cutDefense = 4.2f,
            bashDefense = 2.8f,
            acidDefense = 2.0f,
            material = ArmorMaterial.LEATHER,
            maxDurability = 135,
            warmthC = 6.2f,
            waterResistance = 0.65f,
            storageVolumeMl = 3_500,
        ),
        CddaArmorSpec(
            itemId = ItemId.TACTICAL_GLOVES,
            armorSlot = ArmorSlot.HANDS,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM),
            coveragePercent = 78,
            cutDefense = 3.4f,
            bashDefense = 2.6f,
            acidDefense = 1.8f,
            material = ArmorMaterial.LEATHER,
            maxDurability = 100,
            warmthC = 2.5f,
            waterResistance = 0.55f,
        ),
        CddaArmorSpec(
            itemId = ItemId.CARGO_PANTS,
            armorSlot = ArmorSlot.LEGS,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG),
            coveragePercent = 86,
            cutDefense = 2.2f,
            bashDefense = 1.8f,
            acidDefense = 0.9f,
            material = ArmorMaterial.CLOTH,
            maxDurability = 105,
            warmthC = 4.5f,
            waterResistance = 0.30f,
            storageVolumeMl = 5_000,
        ),
        CddaArmorSpec(
            itemId = ItemId.CANVAS_BOOTS,
            armorSlot = ArmorSlot.BOOTS,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG),
            coveragePercent = 58,
            cutDefense = 2.6f,
            bashDefense = 2.4f,
            acidDefense = 2.2f,
            material = ArmorMaterial.LEATHER,
            maxDurability = 115,
            warmthC = 3.5f,
            waterResistance = 0.55f,
        ),
        CddaArmorSpec(
            itemId = ItemId.SCAVENGER_BACKPACK,
            armorSlot = ArmorSlot.BACK,
            layer = ClothingLayer.STRAPPED,
            coveredZones = setOf(LimbZone.TORSO),
            coveragePercent = 42,
            cutDefense = 1.5f,
            bashDefense = 1.4f,
            acidDefense = 1.0f,
            material = ArmorMaterial.CLOTH,
            maxDurability = 100,
            warmthC = 1.5f,
            waterResistance = 0.40f,
            storageVolumeMl = 24_000,
        ),
        CddaArmorSpec(
            itemId = ItemId.HIKING_PACK,
            armorSlot = ArmorSlot.BACK,
            layer = ClothingLayer.STRAPPED,
            coveredZones = setOf(LimbZone.TORSO),
            coveragePercent = 48,
            cutDefense = 2.0f,
            bashDefense = 1.8f,
            acidDefense = 1.6f,
            material = ArmorMaterial.POLYMER_METAL,
            maxDurability = 135,
            warmthC = 1.8f,
            waterResistance = 0.65f,
            storageVolumeMl = 38_000,
        ),
        CddaArmorSpec(
            itemId = ItemId.RUBBER_BOOTS,
            armorSlot = ArmorSlot.BOOTS,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG),
            coveragePercent = 72,
            cutDefense = 2.8f,
            bashDefense = 2.4f,
            acidDefense = 7.5f,
            material = ArmorMaterial.POLYMER_METAL,
            maxDurability = 150,
            warmthC = 2.2f,
            waterResistance = 0.98f,
            electricResist = 0.42f,
            acidWearScale = 0.20f,
        ),
        CddaArmorSpec(
            itemId = ItemId.INSULATED_GLOVES,
            armorSlot = ArmorSlot.HANDS,
            layer = ClothingLayer.NORMAL,
            coveredZones = setOf(LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM),
            coveragePercent = 84,
            cutDefense = 2.4f,
            bashDefense = 2.0f,
            acidDefense = 4.2f,
            material = ArmorMaterial.POLYMER_METAL,
            maxDurability = 120,
            warmthC = 2.8f,
            waterResistance = 0.95f,
            electricResist = 0.35f,
            acidWearScale = 0.35f,
        ),
        CddaArmorSpec(
            itemId = ItemId.HAZMAT_SUIT,
            armorSlot = ArmorSlot.OUTER_TORSO,
            layer = ClothingLayer.OUTER,
            coveredZones = setOf(LimbZone.TORSO, LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM, LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG),
            coveragePercent = 96,
            cutDefense = 3.2f,
            bashDefense = 2.6f,
            acidDefense = 9.0f,
            material = ArmorMaterial.POLYMER_METAL,
            maxDurability = 165,
            warmthC = 3.4f,
            waterResistance = 0.99f,
            storageVolumeMl = 2_000,
            electricResist = 0.50f,
            acidWearScale = 0.15f,
        ),
    ).associateBy { it.itemId }

    fun specFor(itemId: Int): CddaArmorSpec? = SPECS[itemId]

    fun isGarment(itemId: Int): Boolean = SPECS.containsKey(itemId)

    fun isReinforced(slot: InventorySlot): Boolean = (slot.enchant and REINFORCED_BIT) != 0

    fun isShredded(slot: InventorySlot): Boolean = (slot.enchant and SHREDDED_BIT) != 0

    fun isFilthy(slot: InventorySlot): Boolean = (slot.enchant and FILTHY_BIT) != 0

    fun isUnfitted(slot: InventorySlot): Boolean = (slot.enchant and UNFITTED_BIT) != 0

    fun markFilthy(slot: InventorySlot): InventorySlot =
        slot.copy(enchant = slot.enchant or FILTHY_BIT)

    fun cleanFilthy(slot: InventorySlot): InventorySlot =
        slot.copy(enchant = slot.enchant and FILTHY_BIT.inv())

    fun markUnfitted(slot: InventorySlot): InventorySlot =
        if (isGarment(slot.itemId)) slot.copy(enchant = slot.enchant or UNFITTED_BIT) else slot

    fun markFitted(slot: InventorySlot): InventorySlot =
        slot.copy(enchant = slot.enchant and UNFITTED_BIT.inv())

    fun unfittedEncumbrancePenalty(itemId: Int): Int {
        val gear = CddaWeightAndEncumbrance.wornGearFor(itemId) ?: return 0
        return maxOf(4, (gear.baseEncumbrance * 0.65f).roundToInt())
    }

    fun maxDurabilityFor(slot: InventorySlot): Int {
        val spec = specFor(slot.itemId) ?: return 0
        return if (isReinforced(slot)) (spec.maxDurability * 1.15f).roundToInt() else spec.maxDurability
    }

    fun currentDurabilityFor(slot: InventorySlot): Int {
        val spec = specFor(slot.itemId) ?: return 0
        if (isShredded(slot)) return 0
        val maxDur = maxDurabilityFor(slot)
        return if (slot.durability <= 0) maxDur else slot.durability.coerceIn(0, maxDur)
    }

    fun initializedSlot(itemId: Int, reinforced: Boolean = false, filthy: Boolean = false): InventorySlot {
        val spec = specFor(itemId)
        var enchant = if (reinforced) REINFORCED_BIT else ToolEnchant.NONE
        if (filthy && spec != null) enchant = enchant or FILTHY_BIT
        val maxDur = if (spec != null) {
            if (reinforced) (spec.maxDurability * 1.15f).roundToInt() else spec.maxDurability
        } else {
            ItemRegistry.get(itemId)?.toolTier?.durability ?: 0
        }
        return InventorySlot(itemId = itemId, count = 1, durability = maxDur, enchant = enchant)
    }

    fun durabilityRatio(slot: InventorySlot): Float {
        val maxDur = maxDurabilityFor(slot)
        if (maxDur <= 0) return 1f
        return (currentDurabilityFor(slot).toFloat() / maxDur.toFloat()).coerceIn(0f, 1f)
    }

    fun conditionOf(slot: InventorySlot): GarmentCondition {
        if (slot.isEmpty || specFor(slot.itemId) == null) return GarmentCondition.INTACT
        if (isShredded(slot)) return GarmentCondition.SHREDDED
        val ratio = durabilityRatio(slot)
        return when {
            ratio <= 0f -> GarmentCondition.SHREDDED
            ratio < 0.50f -> GarmentCondition.TORN
            ratio < 0.75f -> GarmentCondition.SCUFFED
            isReinforced(slot) -> GarmentCondition.REINFORCED
            else -> GarmentCondition.INTACT
        }
    }

    fun effectiveCoveragePercent(slot: InventorySlot): Int {
        val spec = specFor(slot.itemId) ?: return 0
        val cond = conditionOf(slot)
        return (spec.coveragePercent * cond.coverageMult).roundToInt().coerceIn(0, 99)
    }

    fun effectiveDefense(slot: InventorySlot, kind: DamageKind): Float {
        val spec = specFor(slot.itemId) ?: return 0f
        val cond = conditionOf(slot)
        val base = when (kind) {
            DamageKind.CUT -> spec.cutDefense
            DamageKind.BASH -> spec.bashDefense
            DamageKind.BALLISTIC -> spec.cutDefense * 0.75f + spec.bashDefense * 0.45f
            DamageKind.ACID -> spec.acidDefense
            DamageKind.ELECTRIC -> spec.electricResist * 18f
        }
        return base * cond.defenseMult
    }

    /** Returns total electric damage multiplier (0.12f..1.0f) across all worn insulated gear. */
    fun electricResistanceFactor(slots: Array<InventorySlot>): Float {
        var totalResist = 0f
        for (armorSlot in ArmorSlot.entries) {
            val idx = armorSlot.slotIndex
            if (idx !in slots.indices) continue
            val s = slots[idx]
            if (s.isEmpty || isShredded(s)) continue
            val spec = specFor(s.itemId) ?: continue
            if (spec.electricResist <= 0f) continue
            totalResist += spec.electricResist * conditionOf(s).defenseMult
        }
        return (1f - totalResist.coerceIn(0f, 0.88f)).coerceIn(0.12f, 1f)
    }

    /** Degrades equipped boots when standing in a caustic acid pool; rubber boots drastically resist corrosion. */
    fun degradeFootwearInAcid(slots: Array<InventorySlot>, baseWear: Int = 5): FootwearAcidOutcome {
        val bootIdx = ArmorSlot.BOOTS.slotIndex
        if (bootIdx !in slots.indices) return FootwearAcidOutcome()
        val slot = slots[bootIdx]
        if (slot.isEmpty || isShredded(slot)) return FootwearAcidOutcome()
        val spec = specFor(slot.itemId) ?: return FootwearAcidOutcome()
        val wear = (baseWear * spec.acidWearScale).roundToInt().coerceAtLeast(1)
        val cur = currentDurabilityFor(slot)
        val before = conditionOf(slot)
        val nextDur = (cur - wear).coerceAtLeast(0)
        val shredded = nextDur <= 0
        slots[bootIdx] = if (shredded) {
            slot.copy(durability = 0, enchant = slot.enchant or SHREDDED_BIT)
        } else {
            slot.copy(durability = nextDur)
        }
        val after = conditionOf(slots[bootIdx])
        val name = ItemRegistry.nameOf(slot.itemId)
        return FootwearAcidOutcome(
            bootName = name,
            durabilityLost = cur - nextDur,
            newlyTorn = before != GarmentCondition.TORN && after == GarmentCondition.TORN,
            newlyShredded = before != GarmentCondition.SHREDDED && after == GarmentCondition.SHREDDED,
            protectedByRubber = spec.acidWearScale < 0.5f,
        )
    }

    fun effectiveStorageVolumeMl(slot: InventorySlot): Int {
        val spec = specFor(slot.itemId) ?: return 0
        val cond = conditionOf(slot)
        return (spec.storageVolumeMl * cond.storageMult).roundToInt().coerceAtLeast(0)
    }

    /**
     * Combined condition-adjusted defense across all worn armor slots.
     * Uses the weighted cut/bash average for CDDA garments (reflecting `++` Reinforced, Scuffed,
     * Torn, and Shredded multipliers) and falls back to [ItemRegistry] `armorDefense` for
     * non-garment armor items.
     */
    fun computeCombinedArmorDefense(slots: Array<InventorySlot>): Float {
        var total = 0f
        for (armorSlot in ArmorSlot.entries) {
            val idx = armorSlot.slotIndex
            if (idx !in slots.indices) continue
            val s = slots[idx]
            if (s.isEmpty) continue
            if (specFor(s.itemId) != null) {
                total += effectiveDefense(s, DamageKind.CUT) * 0.5f +
                    effectiveDefense(s, DamageKind.BASH) * 0.5f
            } else {
                total += ItemRegistry.get(s.itemId)?.armorDefense ?: 0f
            }
        }
        return total
    }

    /**
     * Resolves an incoming hit to [hitZone] through all worn garments covering that zone
     * from outermost layer (`STRAPPED` -> `OUTER` -> `NORMAL` -> `CLOSE_TO_SKIN`) inward.
     * Mutates worn slots in [slots] to degrade durability and flag newly Torn/Shredded garments.
     */
    fun resolveIncomingHit(
        slots: Array<InventorySlot>,
        hitZone: LimbZone,
        rawDamage: Float,
        damageKind: DamageKind,
        rng: Random = Random.Default,
    ): ArmorHitResolution {
        if (rawDamage <= 0f) {
            return ArmorHitResolution(0f, 0f, emptyList(), emptyList(), emptyList(), false)
        }
        val matchingSlots = ArmorSlot.entries
            .mapNotNull { armorSlot ->
                val idx = armorSlot.slotIndex
                if (idx !in slots.indices) return@mapNotNull null
                val slot = slots[idx]
                if (slot.isEmpty) return@mapNotNull null
                val spec = specFor(slot.itemId) ?: return@mapNotNull null
                if (hitZone !in spec.coveredZones) return@mapNotNull null
                Triple(idx, slot, spec)
            }
            .sortedBy { LAYER_OUTER_TO_INNER.indexOf(it.third.layer).let { ord -> if (ord < 0) 99 else ord } }

        var remaining = rawDamage
        var totalAbsorbed = 0f
        val hitNames = mutableListOf<String>()
        val newlyTorn = mutableListOf<String>()
        val newlyShredded = mutableListOf<String>()
        var storageDropped = false

        for ((slotIdx, currentSlot, spec) in matchingSlots) {
            if (remaining <= 0.1f) break
            val prevCond = conditionOf(currentSlot)
            val prevStorage = effectiveStorageVolumeMl(currentSlot)
            val cov = effectiveCoveragePercent(currentSlot)
            if (cov <= 0) continue

            // Coverage roll: if roll < coveragePercent, the hit strikes this garment layer
            val roll = rng.nextInt(100)
            if (roll >= cov) continue

            val def = effectiveDefense(currentSlot, damageKind)
            val maxAbsorbRatio = when (damageKind) {
                DamageKind.CUT -> 0.85f
                DamageKind.BALLISTIC -> 0.80f
                DamageKind.ACID -> 0.82f
                DamageKind.BASH -> 0.72f
                DamageKind.ELECTRIC -> 0.88f
            }
            val absorbed = minOf(remaining * maxAbsorbRatio, def).coerceAtLeast(0f)
            remaining = (remaining - absorbed).coerceAtLeast(0f)
            totalAbsorbed += absorbed

            // Durability loss scales with raw strike impact and material susceptibility
            val matWearMult = when {
                damageKind == DamageKind.ACID && spec.material == ArmorMaterial.CLOTH -> 1.85f
                damageKind == DamageKind.ACID && spec.material == ArmorMaterial.LEATHER -> 1.35f
                damageKind == DamageKind.CUT && spec.material == ArmorMaterial.CLOTH -> 1.45f
                spec.material == ArmorMaterial.KEVLAR -> 0.70f
                spec.material == ArmorMaterial.POLYMER_METAL -> 0.75f
                else -> 1.0f
            }
            val wear = ((rawDamage * 1.65f + absorbed * 0.9f) * matWearMult).roundToInt().coerceAtLeast(2)
            val curDur = currentDurabilityFor(currentSlot)
            val nextDur = (curDur - wear).coerceAtLeast(0)
            val nextEnchant = if (nextDur <= 0) {
                (currentSlot.enchant or SHREDDED_BIT) and REINFORCED_BIT.inv()
            } else {
                currentSlot.enchant and SHREDDED_BIT.inv()
            }
            val updated = currentSlot.copy(durability = nextDur, enchant = nextEnchant)
            slots[slotIdx] = updated

            val itemName = ItemRegistry.nameOf(currentSlot.itemId)
            hitNames.add(itemName)
            val nextCond = conditionOf(updated)
            if (prevCond != GarmentCondition.TORN && prevCond != GarmentCondition.SHREDDED && nextCond == GarmentCondition.TORN) {
                newlyTorn.add(itemName)
            }
            if (prevCond != GarmentCondition.SHREDDED && nextCond == GarmentCondition.SHREDDED) {
                newlyShredded.add(itemName)
            }
            if (effectiveStorageVolumeMl(updated) < prevStorage) {
                storageDropped = true
            }
        }

        return ArmorHitResolution(
            finalFleshDamage = remaining,
            absorbedDamage = totalAbsorbed,
            hitGarmentNames = hitNames,
            newlyTornNames = newlyTorn,
            newlyShreddedNames = newlyShredded,
            storageCapacityDropped = storageDropped,
        )
    }

    /** Computes per-zone combined armor & coverage summary for the Character Sheet. */
    fun computeZoneArmorSummary(slots: Array<InventorySlot>): List<CddaZoneArmorHud> {
        return LimbZone.entries.map { zone ->
            var missChance = 1f
            var totalCut = 0f
            var totalBash = 0f
            var totalAcid = 0f
            var layerCount = 0
            var worst: GarmentCondition? = null

            for (armorSlot in ArmorSlot.entries) {
                val idx = armorSlot.slotIndex
                if (idx !in slots.indices) continue
                val s = slots[idx]
                if (s.isEmpty) continue
                val spec = specFor(s.itemId) ?: continue
                if (zone !in spec.coveredZones) continue
                layerCount++
                val cov = effectiveCoveragePercent(s) / 100f
                missChance *= (1f - cov).coerceIn(0f, 1f)
                totalCut += effectiveDefense(s, DamageKind.CUT)
                totalBash += effectiveDefense(s, DamageKind.BASH)
                totalAcid += effectiveDefense(s, DamageKind.ACID)
                val cond = conditionOf(s)
                if (worst == null || cond.ordinal > worst.ordinal) {
                    worst = cond
                }
            }
            val combinedCoverage = ((1f - missChance) * 100f).roundToInt().coerceIn(0, 99)
            CddaZoneArmorHud(
                zone = zone,
                coveragePercent = combinedCoverage,
                cutDefense = totalCut,
                bashDefense = totalBash,
                acidDefense = totalAcid,
                layerCount = layerCount,
                worstCondition = worst,
            )
        }
    }

    /** Finds a usable tailoring tool (`REPAIR_KIT` preferred, else `SEWING_KIT`) in inventory. */
    fun findTailoringTool(slots: Array<InventorySlot>): Int? {
        if (InventoryOps.countOf(slots, ItemId.REPAIR_KIT) > 0) return ItemId.REPAIR_KIT
        if (InventoryOps.countOf(slots, ItemId.SEWING_KIT) > 0) return ItemId.SEWING_KIT
        return null
    }

    /** Validates whether the garment in [targetSlotIndex] can be repaired with current supplies & Tailoring skill. */
    fun checkRepair(
        slots: Array<InventorySlot>,
        targetSlotIndex: Int,
        tailoringLevel: Int,
        cddaSpeed: Int = CddaMovementAndTime.BASE_SPEED,
    ): TailoringActionCheck {
        if (targetSlotIndex !in slots.indices) return TailoringActionCheck.Blocked("Invalid slot")
        val slot = slots[targetSlotIndex]
        val spec = specFor(slot.itemId) ?: return TailoringActionCheck.Blocked("Not a repairable garment")
        val maxDur = maxDurabilityFor(slot)
        val curDur = currentDurabilityFor(slot)
        if (curDur >= maxDur && !isShredded(slot)) {
            return TailoringActionCheck.Blocked("Already at full condition")
        }
        val tool = findTailoringTool(slots)
            ?: return TailoringActionCheck.Blocked("Requires Sewing Kit or Field Repair Kit")
        if (tailoringLevel < spec.material.repairTailoringReq) {
            return TailoringActionCheck.Blocked("Requires Tailoring Lv.${spec.material.repairTailoringReq}")
        }
        val patchId = spec.material.repairMaterialId
        if (InventoryOps.countOf(slots, patchId) < 1) {
            return TailoringActionCheck.Blocked("Need 1x ${ItemRegistry.nameOf(patchId)}")
        }
        val baseSec = if (tool == ItemId.REPAIR_KIT) 2.2f else 3.0f
        val dur = CddaMovementAndTime.scaleDurationForSpeed(baseSec, cddaSpeed).coerceIn(1.0f, 5.5f)
        return TailoringActionCheck.Ready(
            actionLabel = "Repairing ${ItemRegistry.nameOf(slot.itemId)}",
            durationSeconds = dur,
            materialItemId = patchId,
            materialCount = 1,
            toolItemId = tool,
        )
    }

    /** Applies repair to [targetSlotIndex], restoring 45%..65% durability and clearing Shredded flag. */
    fun applyRepair(slots: Array<InventorySlot>, targetSlotIndex: Int, tailoringLevel: Int): Boolean {
        val check = checkRepair(slots, targetSlotIndex, tailoringLevel)
        if (check !is TailoringActionCheck.Ready) return false
        val slot = slots[targetSlotIndex]
        val deducted = InventoryOps.deduct(slots, listOf(RecipeIngredient(check.materialItemId, check.materialCount)))
        if (!deducted) return false
        val maxDur = maxDurabilityFor(slot)
        val curDur = currentDurabilityFor(slot)
        val restore = (maxDur * (0.45f + tailoringLevel.coerceIn(0, 6) * 0.05f)).roundToInt().coerceAtLeast(25)
        val nextDur = (curDur + restore).coerceAtMost(maxDur)
        slots[targetSlotIndex] = slot.copy(
            durability = nextDur,
            enchant = slot.enchant and SHREDDED_BIT.inv(),
        )
        return true
    }

    /** Validates whether an intact garment in [targetSlotIndex] can be reinforced (`++`). */
    fun checkReinforce(
        slots: Array<InventorySlot>,
        targetSlotIndex: Int,
        tailoringLevel: Int,
        availableBookIds: Set<Int> = emptySet(),
        cddaSpeed: Int = CddaMovementAndTime.BASE_SPEED,
    ): TailoringActionCheck {
        if (targetSlotIndex !in slots.indices) return TailoringActionCheck.Blocked("Invalid slot")
        val slot = slots[targetSlotIndex]
        val spec = specFor(slot.itemId) ?: return TailoringActionCheck.Blocked("Not a reinforceable garment")
        if (isReinforced(slot)) return TailoringActionCheck.Blocked("Already Reinforced (++)")
        if (isShredded(slot) || durabilityRatio(slot) < 0.85f) {
            return TailoringActionCheck.Blocked("Repair to Intact before reinforcing")
        }
        val tool = findTailoringTool(slots)
            ?: return TailoringActionCheck.Blocked("Requires Sewing Kit or Field Repair Kit")
        if (tailoringLevel < spec.material.reinforceTailoringReq) {
            return TailoringActionCheck.Blocked("Requires Tailoring Lv.${spec.material.reinforceTailoringReq}")
        }
        if (spec.material.reinforceRequiresBook && ItemId.BOOK_TAILORING_MAGAZINE !in availableBookIds) {
            return TailoringActionCheck.Blocked("Requires Tactical Stitching Monthly nearby")
        }
        val matId = spec.material.reinforceMaterialId
        if (InventoryOps.countOf(slots, matId) < 1) {
            return TailoringActionCheck.Blocked("Need 1x ${ItemRegistry.nameOf(matId)}")
        }
        val baseSec = if (tool == ItemId.REPAIR_KIT) 2.8f else 3.8f
        val dur = CddaMovementAndTime.scaleDurationForSpeed(baseSec, cddaSpeed).coerceIn(1.2f, 6.5f)
        return TailoringActionCheck.Ready(
            actionLabel = "Reinforcing ${ItemRegistry.nameOf(slot.itemId)} (++)",
            durationSeconds = dur,
            materialItemId = matId,
            materialCount = 1,
            toolItemId = tool,
        )
    }

    /** Applies `++` reinforcement (+25% defense, +15% max durability) to [targetSlotIndex]. */
    fun applyReinforce(
        slots: Array<InventorySlot>,
        targetSlotIndex: Int,
        tailoringLevel: Int,
        availableBookIds: Set<Int> = emptySet(),
    ): Boolean {
        val check = checkReinforce(slots, targetSlotIndex, tailoringLevel, availableBookIds)
        if (check !is TailoringActionCheck.Ready) return false
        val slot = slots[targetSlotIndex]
        val spec = specFor(slot.itemId) ?: return false
        val deducted = InventoryOps.deduct(slots, listOf(RecipeIngredient(check.materialItemId, check.materialCount)))
        if (!deducted) return false
        val boostedMax = (spec.maxDurability * 1.15f).roundToInt()
        slots[targetSlotIndex] = slot.copy(
            durability = boostedMax,
            enchant = (slot.enchant or REINFORCED_BIT) and SHREDDED_BIT.inv(),
        )
        return true
    }

    /** Validates whether an unfitted garment in [targetSlotIndex] can be tailored to fit the survivor. */
    fun checkFit(
        slots: Array<InventorySlot>,
        targetSlotIndex: Int,
        tailoringLevel: Int,
        cddaSpeed: Int = CddaMovementAndTime.BASE_SPEED,
    ): TailoringActionCheck {
        if (targetSlotIndex !in slots.indices) return TailoringActionCheck.Blocked("Invalid slot")
        val slot = slots[targetSlotIndex]
        val spec = specFor(slot.itemId) ?: return TailoringActionCheck.Blocked("Not a wearable garment")
        if (!isUnfitted(slot)) return TailoringActionCheck.Blocked("Already fitted")
        val tool = findTailoringTool(slots)
            ?: return TailoringActionCheck.Blocked("Requires Sewing Kit or Field Repair Kit")
        val reqSkill = (spec.material.repairTailoringReq).coerceAtLeast(1)
        if (tailoringLevel < reqSkill) {
            return TailoringActionCheck.Blocked("Requires Tailoring Lv.$reqSkill")
        }
        val matId = spec.material.repairMaterialId
        if (InventoryOps.countOf(slots, matId) < 1) {
            return TailoringActionCheck.Blocked("Need 1x ${ItemRegistry.nameOf(matId)}")
        }
        val baseSec = if (tool == ItemId.REPAIR_KIT) 2.2f else 3.0f
        val dur = CddaMovementAndTime.scaleDurationForSpeed(baseSec, cddaSpeed).coerceIn(1.0f, 5.5f)
        return TailoringActionCheck.Ready(
            actionLabel = "Fitting ${ItemRegistry.nameOf(slot.itemId)}",
            durationSeconds = dur,
            materialItemId = matId,
            materialCount = 1,
            toolItemId = tool,
        )
    }

    /** Tailors an unfitted garment to fit, clearing [UNFITTED_BIT] and removing its encumbrance penalty. */
    fun applyFit(
        slots: Array<InventorySlot>,
        targetSlotIndex: Int,
        tailoringLevel: Int,
    ): Boolean {
        val check = checkFit(slots, targetSlotIndex, tailoringLevel)
        if (check !is TailoringActionCheck.Ready) return false
        if (!InventoryOps.deduct(slots, listOf(RecipeIngredient(check.materialItemId, check.materialCount)))) {
            return false
        }
        slots[targetSlotIndex] = markFitted(slots[targetSlotIndex])
        return true
    }
}
