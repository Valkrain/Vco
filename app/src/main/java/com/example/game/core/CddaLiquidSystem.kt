package com.example.game.core

import kotlin.math.roundToInt

/** Compatibility class preventing potable liquid containers from mixing with fuel vessels. */
enum class FluidDomain(val label: String) {
    POTABLE_CLASS("Drinkable"),
    FUEL_CLASS("Fuel"),
    CHEMICAL_CLASS("Chemical"),
}

/**
 * Typed fluid payload packed into [InventorySlot.durability] using `(code shl 8) or (charges and 0xFF)`.
 * Keeping [CLEAN_WATER] at code `0` preserves 100% compatibility with v4 Water Jerrycan charges `1..10`.
 */
enum class FluidKind(
    val code: Int,
    val label: String,
    val shortLabel: String,
    val domain: FluidDomain,
    val isPotable: Boolean,
    val accentHex: Long,
    val freezeTempC: Float = 0f,
    val boilTempC: Float = 100f,
    val isFlammable: Boolean = false,
    val isCorrosive: Boolean = false,
    val viscosity: Float = 1.0f, // higher spreads slower
) {
    CLEAN_WATER(0, "Clean Water", "Clean", FluidDomain.POTABLE_CLASS, isPotable = true, accentHex = 0xFF38BDF8, freezeTempC = 0f, boilTempC = 100f),
    MURKY_WATER(1, "Murky Water", "Murky", FluidDomain.POTABLE_CLASS, isPotable = false, accentHex = 0xFF84CC16, freezeTempC = 0f, boilTempC = 100f),
    HERBAL_TEA(2, "Herbal Tea", "Tea", FluidDomain.POTABLE_CLASS, isPotable = true, accentHex = 0xFF34D399, freezeTempC = -1f, boilTempC = 100f),
    GASOLINE(3, "Gasoline", "Gas", FluidDomain.FUEL_CLASS, isPotable = false, accentHex = 0xFFF59E0B, freezeTempC = -40f, boilTempC = 85f, isFlammable = true, viscosity = 0.85f),
    LAMP_OIL(4, "Lamp Oil", "Oil", FluidDomain.FUEL_CLASS, isPotable = false, accentHex = 0xFFFBBF24, freezeTempC = -18f, boilTempC = 180f, isFlammable = true, viscosity = 1.4f),
    ACID(5, "Acid", "Acid", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFFA3E635, freezeTempC = -25f, boilTempC = 105f, isCorrosive = true, viscosity = 1.1f),
    BLEACH(6, "Bleach", "Bleach", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFFE2E8F0, freezeTempC = -12f, boilTempC = 101f),
    AMMONIA(7, "Ammonia", "Ammonia", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFF93C5FD, freezeTempC = -30f, boilTempC = 78f),
    ALCOHOL(8, "Alcohol", "Alc", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFFFDE68A, freezeTempC = -114f, boilTempC = 78f, isFlammable = true, viscosity = 0.9f),
    SOLVENT(9, "Solvent", "Solv", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFFC084FC, freezeTempC = -65f, boilTempC = 80f, isFlammable = true, viscosity = 0.8f),
    BLOOD(10, "Blood", "Blood", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFFDC2626, freezeTempC = -2f, boilTempC = 100f, viscosity = 1.5f),
    LIQUID_FAT(11, "Liquid Fat", "Fat", FluidDomain.FUEL_CLASS, isPotable = false, accentHex = 0xFFFCD34D, freezeTempC = 18f, boilTempC = 220f, isFlammable = true, viscosity = 2.0f),
    BARK_TANNIN(12, "Bark Tannin", "Tannin", FluidDomain.CHEMICAL_CLASS, isPotable = false, accentHex = 0xFF92400E, freezeTempC = -2f, boilTempC = 100f, viscosity = 1.2f),
    MILK(13, "Fresh Milk", "Milk", FluidDomain.POTABLE_CLASS, isPotable = true, accentHex = 0xFFFAF5FF, freezeTempC = -1f, boilTempC = 100f, viscosity = 1.15f),
    ;

    companion object {
        fun fromCode(code: Int): FluidKind? = entries.firstOrNull { it.code == code }
    }
}

/** Capacity & domain metadata for every multi-charge vessel or discrete bottle item. */
data class LiquidVesselSpec(
    val itemId: Int,
    val maxCharges: Int,
    val domain: FluidDomain,
    val isDiscreteBottle: Boolean,
    val fixedFluid: FluidKind? = null,
    /** Fluid assumed when a newly looted/uninitialized stack has `durability == 0`. */
    val legacyDefaultFluid: FluidKind? = null,
)

/** Decoded fluid snapshot for an inventory slot holding a container/bottle. */
data class VesselFluidState(
    val itemId: Int,
    val fluid: FluidKind?,
    val charges: Int,
    val maxCharges: Int,
    val domain: FluidDomain,
    val isDiscreteBottle: Boolean,
) {
    val isEmpty: Boolean get() = fluid == null || charges <= 0
    val isFull: Boolean get() = charges >= maxCharges
    val room: Int get() = (maxCharges - charges).coerceAtLeast(0)
}

/** Result of pouring fluid between two inventory slots. */
data class DecantOutcome(
    val transferredCharges: Int,
    val fluid: FluidKind?,
    val message: String,
    val accentHex: Long,
) {
    val succeeded: Boolean get() = transferredCharges > 0
}

/** Result of scooping natural water from a river/pond/swamp block. */
data class NaturalWaterScoopOutcome(
    val scoopedCharges: Int,
    val targetSlotIndex: Int,
    val message: String,
    val accentHex: Long,
) {
    val succeeded: Boolean get() = scoopedCharges > 0
}

/** Result of drawing clean rainwater from a Rain Funnel. */
data class RainFunnelFillOutcome(
    val filledCharges: Int,
    val message: String,
    val accentHex: Long,
) {
    val succeeded: Boolean get() = filledCharges > 0
}

/** Result of drawing gasoline from carried Fuel Cans for generator refueling. */
data class FuelDrawOutcome(
    val drawnCharges: Int,
    val slotIndex: Int,
) {
    val succeeded: Boolean get() = drawnCharges > 0
}

/** Active boiling or rendering job running on a placed Campfire or Wood Stove. */
enum class HeatBoilRecipeKind(
    val code: Int,
    val label: String,
    val durationSeconds: Float,
) {
    BOIL_WATER(1, "Boil Murky Water", 16f),
    RENDER_TALLOW(2, "Render Tallow -> Lamp Oil", 22f),
    ;

    companion object {
        fun fromCode(code: Int): HeatBoilRecipeKind? = entries.firstOrNull { it.code == code }
    }
}

data class HeatBoilJobState(
    val x: Int,
    val y: Int,
    val z: Int,
    val recipeKind: HeatBoilRecipeKind,
    val charges: Int,
    val progressSeconds: Float = 0f,
    val ready: Boolean = false,
) {
    val progressFraction: Float
        get() = if (ready) 1f else (progressSeconds / recipeKind.durationSeconds).coerceIn(0f, 1f)
}

/** Compact HUD prompt card when targeting or standing beside a Campfire/Wood Stove in CDDA mode. */
data class HeatBoilPromptState(
    val x: Int,
    val y: Int,
    val z: Int,
    val blockName: String,
    val statusText: String,
    val progressFraction: Float,
    val canBoilWater: Boolean,
    val availableMurkyCharges: Int,
    val canRenderTallow: Boolean,
    val availableTallowCount: Int,
    val canCollectOutput: Boolean,
    val collectLabel: String,
    val activeRecipeKind: HeatBoilRecipeKind? = null,
)

/**
 * Unified Cataclysm liquid-container packing, contamination-guarded decanting,
 * natural water scooping, and heat boiling/rendering manager.
 */
object CddaLiquidSystem {
    const val PACK_LIMIT = 36

    private val specs: Map<Int, LiquidVesselSpec> = listOf(
        LiquidVesselSpec(ItemId.WATER_JERRYCAN, maxCharges = 10, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = false),
        LiquidVesselSpec(ItemId.COOKING_POT, maxCharges = 6, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = false),
        LiquidVesselSpec(ItemId.METAL_CANTEEN, maxCharges = 3, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = false),
        LiquidVesselSpec(
            itemId = ItemId.FUEL_CAN,
            maxCharges = 10,
            domain = FluidDomain.FUEL_CLASS,
            isDiscreteBottle = false,
            legacyDefaultFluid = FluidKind.GASOLINE,
        ),
        LiquidVesselSpec(
            itemId = ItemId.LAMP_OIL,
            maxCharges = 4,
            domain = FluidDomain.FUEL_CLASS,
            isDiscreteBottle = false,
            legacyDefaultFluid = FluidKind.LAMP_OIL,
        ),
        LiquidVesselSpec(ItemId.EMPTY_BOTTLE, maxCharges = 1, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = true, fixedFluid = null),
        LiquidVesselSpec(ItemId.WATER_BOTTLE, maxCharges = 1, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.CLEAN_WATER),
        LiquidVesselSpec(ItemId.MURKY_WATER, maxCharges = 1, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.MURKY_WATER),
        LiquidVesselSpec(ItemId.HERBAL_TEA, maxCharges = 1, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.HERBAL_TEA),
        LiquidVesselSpec(ItemId.MILK_BOTTLE, maxCharges = 1, domain = FluidDomain.POTABLE_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.MILK),
        LiquidVesselSpec(ItemId.CHEMICAL_CAN, maxCharges = 8, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = false),
        LiquidVesselSpec(ItemId.ACID_BOTTLE, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.ACID),
        LiquidVesselSpec(ItemId.BLEACH_BOTTLE, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.BLEACH),
        LiquidVesselSpec(ItemId.AMMONIA_BOTTLE, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.AMMONIA),
        LiquidVesselSpec(ItemId.ALCOHOL_BOTTLE, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.ALCOHOL),
        LiquidVesselSpec(ItemId.SOLVENT_BOTTLE, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.SOLVENT),
        LiquidVesselSpec(ItemId.BLOOD_VIAL, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.BLOOD),
        LiquidVesselSpec(ItemId.BARK_TANNIN_JUG, maxCharges = 1, domain = FluidDomain.CHEMICAL_CLASS, isDiscreteBottle = true, fixedFluid = FluidKind.BARK_TANNIN),
    ).associateBy { it.itemId }

    fun specFor(itemId: Int): LiquidVesselSpec? = specs[itemId]

    fun isLiquidContainerOrBottle(itemId: Int): Boolean = itemId in specs

    fun isMultiChargeVessel(itemId: Int): Boolean = specs[itemId]?.isDiscreteBottle == false

    /**
     * Packs `(fluid, charges)` into `InventorySlot.durability`.
     * For containers whose legacy uninitialized `durability == 0` represents full ([LiquidVesselSpec.legacyDefaultFluid]),
     * an explicitly emptied container encodes `(legacyDefaultFluid.code shl 8) or 0` (`> 0`) so it stays empty.
     */
    fun packDurability(spec: LiquidVesselSpec, fluid: FluidKind?, charges: Int): Int {
        if (spec.isDiscreteBottle) return 0
        val clamped = charges.coerceIn(0, spec.maxCharges)
        if (clamped == 0 || fluid == null) {
            val legacy = spec.legacyDefaultFluid
            return if (legacy != null) (legacy.code shl 8) else 0
        }
        return (fluid.code shl 8) or (clamped and 0xFF)
    }

    fun inspectSlot(slot: InventorySlot): VesselFluidState? {
        if (slot.isEmpty) return null
        val spec = specs[slot.itemId] ?: return null
        if (spec.isDiscreteBottle) {
            val fl = spec.fixedFluid
            val ch = if (fl != null) 1 else 0
            return VesselFluidState(
                itemId = slot.itemId,
                fluid = fl,
                charges = ch,
                maxCharges = 1,
                domain = spec.domain,
                isDiscreteBottle = true,
            )
        }
        if (slot.durability == 0 && spec.legacyDefaultFluid != null) {
            return VesselFluidState(
                itemId = slot.itemId,
                fluid = spec.legacyDefaultFluid,
                charges = spec.maxCharges,
                maxCharges = spec.maxCharges,
                domain = spec.domain,
                isDiscreteBottle = false,
            )
        }
        val fluidCode = (slot.durability ushr 8) and 0xFF
        val charges = (slot.durability and 0xFF).coerceIn(0, spec.maxCharges)
        val fluid = if (charges <= 0) null else (FluidKind.fromCode(fluidCode) ?: FluidKind.CLEAN_WATER)
        return VesselFluidState(
            itemId = slot.itemId,
            fluid = fluid,
            charges = charges,
            maxCharges = spec.maxCharges,
            domain = spec.domain,
            isDiscreteBottle = false,
        )
    }

    fun inspectorStatusLine(slot: InventorySlot): String? {
        val st = inspectSlot(slot) ?: return null
        return if (st.isEmpty) {
            if (st.isDiscreteBottle) "Empty Bottle (0/1)" else "Empty (${st.charges}/${st.maxCharges} charges)"
        } else {
            "${st.fluid!!.label} • ${st.charges}/${st.maxCharges}"
        }
    }

    fun discreteBottleItemFor(fluid: FluidKind): Int? = when (fluid) {
        FluidKind.CLEAN_WATER -> ItemId.WATER_BOTTLE
        FluidKind.MURKY_WATER -> ItemId.MURKY_WATER
        FluidKind.HERBAL_TEA -> ItemId.HERBAL_TEA
        FluidKind.MILK -> ItemId.MILK_BOTTLE
        FluidKind.ACID -> ItemId.ACID_BOTTLE
        FluidKind.BLEACH -> ItemId.BLEACH_BOTTLE
        FluidKind.AMMONIA -> ItemId.AMMONIA_BOTTLE
        FluidKind.ALCOHOL -> ItemId.ALCOHOL_BOTTLE
        FluidKind.SOLVENT -> ItemId.SOLVENT_BOTTLE
        FluidKind.BLOOD -> ItemId.BLOOD_VIAL
        FluidKind.BARK_TANNIN -> ItemId.BARK_TANNIN_JUG
        FluidKind.GASOLINE, FluidKind.LAMP_OIL, FluidKind.LIQUID_FAT -> null
    }

    /**
     * Draws up to [maxCharges] from [slotIndex] for pouring onto the world floor.
     * Returns `(fluid, pouredCharges)` or null if empty / not a fluid container.
     */
    fun drawFluidForPour(slots: Array<InventorySlot>, slotIndex: Int, maxCharges: Int = 2): Pair<FluidKind, Int>? {
        if (slotIndex !in 0 until PACK_LIMIT) return null
        val s = slots[slotIndex]
        val st = inspectSlot(s) ?: return null
        val fluid = st.fluid ?: return null
        val spec = specs[s.itemId] ?: return null
        if (st.charges <= 0) return null
        if (st.isDiscreteBottle) {
            val rem = s.count - 1
            if (rem <= 0) {
                slots[slotIndex] = InventorySlot(ItemId.EMPTY_BOTTLE, 1)
            } else {
                slots[slotIndex] = s.copy(count = rem)
                InventoryOps.addItem(slots, ItemId.EMPTY_BOTTLE, 1)
            }
            return fluid to 1
        }
        val take = minOf(maxCharges.coerceAtLeast(1), st.charges)
        val next = st.charges - take
        slots[slotIndex] = if (s.count > 1) {
            val freeIdx = (0 until PACK_LIMIT).firstOrNull { slots[it].isEmpty } ?: return null
            slots[freeIdx] = InventorySlot(s.itemId, 1, durability = packDurability(spec, fluid, next))
            s.copy(count = s.count - 1)
        } else {
            s.copy(durability = packDurability(spec, fluid, next))
        }
        return fluid to take
    }

    /** Deposits scooped world fluid back into a matching multi-charge vessel or empty bottle. Returns stored charges. */
    fun depositScoopedFluid(slots: Array<InventorySlot>, fluid: FluidKind, charges: Int): Int {
        var rem = charges.coerceAtLeast(0)
        // 1) Multi-charge vessel with matching domain and empty or same fluid
        for (i in 0 until PACK_LIMIT) {
            if (rem <= 0) break
            val s = slots[i]
            val spec = specs[s.itemId] ?: continue
            if (spec.isDiscreteBottle || spec.domain != fluid.domain) continue
            val st = inspectSlot(s) ?: continue
            if (!st.isEmpty && st.fluid != fluid) continue
            if (st.room <= 0) continue
            val put = minOf(rem, st.room)
            slots[i] = s.copy(durability = packDurability(spec, fluid, st.charges + put))
            rem -= put
        }
        // 2) Discrete Empty Bottle if bottleable
        val bottleId = discreteBottleItemFor(fluid)
        if (bottleId != null && rem > 0) {
            for (i in 0 until PACK_LIMIT) {
                if (rem <= 0) break
                val s = slots[i]
                if (s.itemId != ItemId.EMPTY_BOTTLE || s.count <= 0) continue
                val left = s.count - 1
                slots[i] = if (left <= 0) InventorySlot(bottleId, 1) else s.copy(count = left)
                if (left > 0) InventoryOps.addItem(slots, bottleId, 1)
                rem -= 1
            }
        }
        return charges - rem
    }

    /** Checks whether fluid in [fromSlot] can be poured into [toSlot]. Returns null if allowed or error reason if blocked. */
    fun decantBlockReason(fromSlot: InventorySlot, toSlot: InventorySlot): String? {
        val src = inspectSlot(fromSlot) ?: return "Source is not a liquid container"
        val dst = inspectSlot(toSlot) ?: return "Destination is not a liquid container"
        if (src.isEmpty || src.fluid == null) return "${ItemRegistry.nameOf(src.itemId)} is empty"
        if (dst.isFull) return "${ItemRegistry.nameOf(dst.itemId)} is already full"
        if (src.domain != dst.domain) {
            return "Blocked: cannot mix ${src.domain.label.lowercase()} and ${dst.domain.label.lowercase()} containers!"
        }
        if (dst.isDiscreteBottle && dst.itemId != ItemId.EMPTY_BOTTLE) {
            return "Destination bottle is not empty"
        }
        if (!dst.isEmpty && dst.fluid != src.fluid) {
            return "Cannot mix ${src.fluid.label} into ${dst.fluid!!.label}!"
        }
        return null
    }

    /** Transfers liquid between [fromIndex] and [toIndex] within [slots], enforcing strict domain/fluid rules. */
    fun decant(slots: Array<InventorySlot>, fromIndex: Int, toIndex: Int): DecantOutcome {
        if (fromIndex == toIndex || fromIndex !in 0 until PACK_LIMIT || toIndex !in 0 until PACK_LIMIT) {
            return DecantOutcome(0, null, "Choose a different target container", 0xFFF59E0B)
        }
        val fromSlot = slots[fromIndex]
        val toSlot = slots[toIndex]
        val reason = decantBlockReason(fromSlot, toSlot)
        if (reason != null) {
            return DecantOutcome(0, null, reason, 0xFFEF4444)
        }
        val src = inspectSlot(fromSlot)!!
        val dst = inspectSlot(toSlot)!!
        val fluid = src.fluid!!
        val srcSpec = specs[src.itemId]!!
        val dstSpec = specs[dst.itemId]!!

        // Handle stacked source or destination bottles/fuel cans safely.
        val transfer = minOf(src.charges, dst.room).coerceAtLeast(0)
        if (transfer <= 0) {
            return DecantOutcome(0, null, "Nothing could be transferred", 0xFFF59E0B)
        }

        // Split stack if multi-charge fuel vessel is stacked (`count > 1`)
        if (!srcSpec.isDiscreteBottle && fromSlot.count > 1) {
            val freeIdx = (0 until PACK_LIMIT).firstOrNull { slots[it].isEmpty }
                ?: return DecantOutcome(0, null, "Need an open pack slot to split stacked can", 0xFFF59E0B)
            slots[fromIndex] = fromSlot.copy(count = fromSlot.count - 1)
            slots[freeIdx] = InventorySlot(
                itemId = fromSlot.itemId,
                count = 1,
                durability = packDurability(srcSpec, fluid, src.charges - transfer),
            )
        } else if (srcSpec.isDiscreteBottle) {
            // Pour 1 bottle -> returns 1 Empty Bottle
            val rem = fromSlot.count - 1
            if (rem <= 0) {
                slots[fromIndex] = InventorySlot(ItemId.EMPTY_BOTTLE, 1)
            } else {
                slots[fromIndex] = fromSlot.copy(count = rem)
                InventoryOps.addItem(slots, ItemId.EMPTY_BOTTLE, 1)
            }
        } else {
            val newSrcCharges = src.charges - transfer
            slots[fromIndex] = fromSlot.copy(durability = packDurability(srcSpec, fluid, newSrcCharges))
        }

        if (dstSpec.isDiscreteBottle) {
            val outBottleId = discreteBottleItemFor(fluid)
                ?: return DecantOutcome(0, null, "Cannot bottle ${fluid.label}", 0xFFEF4444)
            val remDst = toSlot.count - 1
            if (remDst <= 0) {
                slots[toIndex] = InventorySlot(outBottleId, 1)
            } else {
                slots[toIndex] = toSlot.copy(count = remDst)
                InventoryOps.addItem(slots, outBottleId, 1)
            }
        } else if (!dstSpec.isDiscreteBottle && toSlot.count > 1) {
            val freeIdx = (0 until PACK_LIMIT).firstOrNull { slots[it].isEmpty }
                ?: return DecantOutcome(0, null, "Need an open pack slot for filled can", 0xFFF59E0B)
            slots[toIndex] = toSlot.copy(count = toSlot.count - 1)
            slots[freeIdx] = InventorySlot(
                itemId = toSlot.itemId,
                count = 1,
                durability = packDurability(dstSpec, fluid, dst.charges + transfer),
            )
        } else {
            slots[toIndex] = toSlot.copy(durability = packDurability(dstSpec, fluid, dst.charges + transfer))
        }

        return DecantOutcome(
            transferredCharges = transfer,
            fluid = fluid,
            message = "Poured $transfer ${fluid.label} into ${ItemRegistry.nameOf(toSlot.itemId)}",
            accentHex = fluid.accentHex,
        )
    }

    /**
     * Scoops river/pond/swamp water into an existing carried potable container or [ItemId.EMPTY_BOTTLE].
     * Always fills as [FluidKind.MURKY_WATER] and never materializes free bottles out of thin air.
     */
    fun scoopNaturalWater(slots: Array<InventorySlot>, maxChargesToScoop: Int = 2): NaturalWaterScoopOutcome {
        // 1) Prefer a multi-charge potable vessel that already holds MURKY_WATER or is empty.
        val vesselPriority = intArrayOf(ItemId.COOKING_POT, ItemId.METAL_CANTEEN, ItemId.WATER_JERRYCAN)
        for (targetId in vesselPriority) {
            for (i in 0 until PACK_LIMIT) {
                val s = slots[i]
                if (s.itemId != targetId || s.count <= 0) continue
                val st = inspectSlot(s) ?: continue
                if (!st.isEmpty && st.fluid != FluidKind.MURKY_WATER) continue
                if (st.room <= 0) continue
                val taken = minOf(maxChargesToScoop, st.room)
                val spec = specs[targetId]!!
                slots[i] = s.copy(durability = packDurability(spec, FluidKind.MURKY_WATER, st.charges + taken))
                return NaturalWaterScoopOutcome(
                    scoopedCharges = taken,
                    targetSlotIndex = i,
                    message = "Scooped $taken Murky Water into ${ItemRegistry.nameOf(targetId)} — boil before drinking!",
                    accentHex = FluidKind.MURKY_WATER.accentHex,
                )
            }
        }
        // 2) Fallback: fill 1 Empty Bottle -> 1 Murky Water
        for (i in 0 until PACK_LIMIT) {
            val s = slots[i]
            if (s.itemId == ItemId.EMPTY_BOTTLE && s.count > 0) {
                val rem = s.count - 1
                if (rem <= 0) {
                    slots[i] = InventorySlot(ItemId.MURKY_WATER, 1)
                } else {
                    slots[i] = s.copy(count = rem)
                    val added = InventoryOps.addItem(slots, ItemId.MURKY_WATER, 1)
                    if (added <= 0) {
                        // Restore bottle if pack could not hold the converted stack
                        slots[i] = s
                        return NaturalWaterScoopOutcome(0, -1, "Pack has no slot for filled Murky Water bottle", 0xFFF59E0B)
                    }
                }
                return NaturalWaterScoopOutcome(
                    scoopedCharges = 1,
                    targetSlotIndex = i,
                    message = "Filled 1× Murky Water bottle — boil to purify!",
                    accentHex = FluidKind.MURKY_WATER.accentHex,
                )
            }
        }
        return NaturalWaterScoopOutcome(
            scoopedCharges = 0,
            targetSlotIndex = -1,
            message = "Need an Empty Bottle, Canteen, Cooking Pot, or Water Jerrycan!",
            accentHex = 0xFFF59E0B,
        )
    }

    /** Fills carried potable vessels (Clean Water only) or Empty Bottles from a Rain Funnel. */
    fun fillFromRainFunnel(slots: Array<InventorySlot>, drawUpTo: (Int) -> Int): RainFunnelFillOutcome {
        val vesselOrder = intArrayOf(ItemId.WATER_JERRYCAN, ItemId.COOKING_POT, ItemId.METAL_CANTEEN)
        for (targetId in vesselOrder) {
            for (i in 0 until PACK_LIMIT) {
                val s = slots[i]
                if (s.itemId != targetId || s.count <= 0) continue
                val st = inspectSlot(s) ?: continue
                if (!st.isEmpty && st.fluid != FluidKind.CLEAN_WATER) continue
                if (st.room <= 0) continue
                val drawn = drawUpTo(st.room)
                if (drawn <= 0) {
                    return RainFunnelFillOutcome(0, "Rain Funnel is empty — wait for rain.", 0xFFF59E0B)
                }
                val spec = specs[targetId]!!
                slots[i] = s.copy(durability = packDurability(spec, FluidKind.CLEAN_WATER, st.charges + drawn))
                return RainFunnelFillOutcome(
                    filledCharges = drawn,
                    message = "Filled ${ItemRegistry.nameOf(targetId)} (+$drawn Clean Water)",
                    accentHex = FluidKind.CLEAN_WATER.accentHex,
                )
            }
        }
        // Fallback: fill 1 Empty Bottle -> 1 Water Bottle
        val bottleIdx = (0 until PACK_LIMIT).firstOrNull { slots[it].itemId == ItemId.EMPTY_BOTTLE && slots[it].count > 0 }
        if (bottleIdx != null) {
            val drawn = drawUpTo(1)
            if (drawn <= 0) {
                return RainFunnelFillOutcome(0, "Rain Funnel is empty — wait for rain.", 0xFFF59E0B)
            }
            val s = slots[bottleIdx]
            if (s.count <= 1) {
                slots[bottleIdx] = InventorySlot(ItemId.WATER_BOTTLE, 1)
            } else {
                slots[bottleIdx] = s.copy(count = s.count - 1)
                InventoryOps.addItem(slots, ItemId.WATER_BOTTLE, 1)
            }
            return RainFunnelFillOutcome(1, "Filled 1× Water Bottle from Rain Funnel", FluidKind.CLEAN_WATER.accentHex)
        }
        return RainFunnelFillOutcome(0, "Need an empty Bottle, Canteen, Cooking Pot, or Jerrycan!", 0xFFF59E0B)
    }

    /** Counts total murky water charges available in pack (discrete bottles + murky vessels). */
    fun countMurkyWaterCharges(slots: Array<InventorySlot>): Int {
        var total = 0
        for (i in 0 until PACK_LIMIT) {
            val st = inspectSlot(slots[i]) ?: continue
            if (st.fluid == FluidKind.MURKY_WATER && st.charges > 0) {
                total += if (st.isDiscreteBottle) slots[i].count else st.charges
            }
        }
        return total
    }

    /** Draws up to [maxCharges] of [FluidKind.MURKY_WATER] from carried bottles/vessels for boiling. */
    fun deductMurkyWaterCharges(slots: Array<InventorySlot>, maxCharges: Int = 4): Int {
        var remaining = maxCharges.coerceAtLeast(0)
        var takenTotal = 0
        // 1) Drain murky vessels first so players keep empty pots/canteens ready for clean output
        for (i in 0 until PACK_LIMIT) {
            if (remaining <= 0) break
            val s = slots[i]
            val st = inspectSlot(s) ?: continue
            if (!st.isDiscreteBottle && st.fluid == FluidKind.MURKY_WATER && st.charges > 0) {
                val take = minOf(remaining, st.charges)
                val spec = specs[s.itemId]!!
                slots[i] = s.copy(durability = packDurability(spec, FluidKind.MURKY_WATER, st.charges - take))
                remaining -= take
                takenTotal += take
            }
        }
        // 2) Drain discrete MURKY_WATER bottles -> EMPTY_BOTTLE
        for (i in 0 until PACK_LIMIT) {
            if (remaining <= 0) break
            val s = slots[i]
            if (s.itemId == ItemId.MURKY_WATER && s.count > 0) {
                val take = minOf(remaining, s.count)
                val left = s.count - take
                slots[i] = if (left <= 0) InventorySlot(ItemId.EMPTY_BOTTLE, take) else s.copy(count = left)
                if (left > 0) InventoryOps.addItem(slots, ItemId.EMPTY_BOTTLE, take)
                remaining -= take
                takenTotal += take
            }
        }
        return takenTotal
    }

    /** Deposits [charges] of [FluidKind.CLEAN_WATER] into carried vessels/empty bottles, returning leftover not fitted. */
    fun depositCleanWaterCharges(slots: Array<InventorySlot>, charges: Int): Int {
        var rem = charges.coerceAtLeast(0)
        val vesselOrder = intArrayOf(ItemId.WATER_JERRYCAN, ItemId.COOKING_POT, ItemId.METAL_CANTEEN)
        for (id in vesselOrder) {
            if (rem <= 0) break
            for (i in 0 until PACK_LIMIT) {
                if (rem <= 0) break
                val s = slots[i]
                if (s.itemId != id || s.count <= 0) continue
                val st = inspectSlot(s) ?: continue
                if (!st.isEmpty && st.fluid != FluidKind.CLEAN_WATER) continue
                if (st.room <= 0) continue
                val put = minOf(rem, st.room)
                val spec = specs[id]!!
                slots[i] = s.copy(durability = packDurability(spec, FluidKind.CLEAN_WATER, st.charges + put))
                rem -= put
            }
        }
        // Convert Empty Bottles into Clean Water Bottles
        for (i in 0 until PACK_LIMIT) {
            if (rem <= 0) break
            val s = slots[i]
            if (s.itemId == ItemId.EMPTY_BOTTLE && s.count > 0) {
                val put = minOf(rem, s.count)
                val left = s.count - put
                if (left <= 0) {
                    slots[i] = InventorySlot(ItemId.WATER_BOTTLE, put)
                } else {
                    slots[i] = s.copy(count = left)
                    InventoryOps.addItem(slots, ItemId.WATER_BOTTLE, put)
                }
                rem -= put
            }
        }
        // Final fallback: direct clean water bottles if pack has space
        if (rem > 0) {
            val added = InventoryOps.addItem(slots, ItemId.WATER_BOTTLE, rem)
            rem -= added
        }
        return rem
    }

    /**
     * Draws up to [requestedCharges] gasoline charges from carried [ItemId.FUEL_CAN]s
     * (supporting both uninitialized full stacks `durability == 0` and typed partial cans).
     */
    fun drawFuelForGenerator(slots: Array<InventorySlot>, requestedCharges: Int = 5): FuelDrawOutcome {
        for (i in 0 until PACK_LIMIT) {
            val s = slots[i]
            if (s.itemId != ItemId.FUEL_CAN || s.count <= 0) continue
            val st = inspectSlot(s) ?: continue
            if (st.fluid != FluidKind.GASOLINE || st.charges <= 0) continue
            val taken = minOf(requestedCharges, st.charges)
            val spec = specs[ItemId.FUEL_CAN]!!
            if (s.count > 1) {
                val freeIdx = (0 until PACK_LIMIT).firstOrNull { slots[it].isEmpty }
                if (freeIdx != null) {
                    slots[i] = s.copy(count = s.count - 1)
                    slots[freeIdx] = InventorySlot(
                        itemId = ItemId.FUEL_CAN,
                        count = 1,
                        durability = packDurability(spec, FluidKind.GASOLINE, st.charges - taken),
                    )
                } else {
                    // Pack full: consume 1 whole can from the stack cleanly
                    slots[i] = s.copy(count = s.count - 1)
                }
            } else {
                val nextCharges = st.charges - taken
                slots[i] = if (nextCharges <= 0) {
                    s.copy(durability = packDurability(spec, FluidKind.GASOLINE, 0))
                } else {
                    s.copy(durability = packDurability(spec, FluidKind.GASOLINE, nextCharges))
                }
            }
            return FuelDrawOutcome(drawnCharges = taken, slotIndex = i)
        }
        return FuelDrawOutcome(drawnCharges = 0, slotIndex = -1)
    }

    fun countTotalFuelCharges(slots: Array<InventorySlot>): Int {
        var total = 0
        for (i in 0 until PACK_LIMIT) {
            val s = slots[i]
            if (s.itemId == ItemId.FUEL_CAN && s.count > 0) {
                val st = inspectSlot(s) ?: continue
                if (st.fluid == FluidKind.GASOLINE && st.charges > 0) {
                    total += st.charges * s.count
                }
            }
        }
        return total
    }

    /** True when the pack currently holds at least one Boiling-capable vessel (`COOKING_POT`). */
    fun hasCookingPot(slots: Array<InventorySlot>): Boolean =
        (0 until PACK_LIMIT).any { slots[it].itemId == ItemId.COOKING_POT && slots[it].count > 0 }
}

/** Manages timed water boiling and tallow->lamp-oil rendering on lit Campfires and Wood Stoves (`;BOIL=`). */
class HeatBoilStationManager {
    val jobs: LinkedHashMap<ContainerCoord, HeatBoilJobState> = LinkedHashMap()

    fun reset() {
        jobs.clear()
    }

    fun removeAt(x: Int, y: Int, z: Int) {
        jobs.remove(ContainerCoord(x, y, z))
    }

    fun jobAt(x: Int, y: Int, z: Int): HeatBoilJobState? = jobs[ContainerCoord(x, y, z)]

    fun startJob(x: Int, y: Int, z: Int, recipeKind: HeatBoilRecipeKind, charges: Int): Boolean {
        if (charges <= 0) return false
        val key = ContainerCoord(x, y, z)
        if (jobs.containsKey(key)) return false
        jobs[key] = HeatBoilJobState(
            x = x,
            y = y,
            z = z,
            recipeKind = recipeKind,
            charges = charges,
            progressSeconds = 0f,
            ready = false,
        )
        return true
    }

    fun collectJob(x: Int, y: Int, z: Int): HeatBoilJobState? {
        val key = ContainerCoord(x, y, z)
        val job = jobs[key] ?: return null
        if (!job.ready) return null
        jobs.remove(key)
        return job
    }

    fun tick(dtSeconds: Float, isLitHeatBlock: (Int, Int, Int) -> Boolean) {
        if (dtSeconds <= 0f || jobs.isEmpty()) return
        val keys = jobs.keys.toList()
        for (k in keys) {
            val job = jobs[k] ?: continue
            if (!isLitHeatBlock(job.x, job.y, job.z)) {
                // Keep job paused if block still exists? Remove if heat block broken.
                continue
            }
            if (job.ready) continue
            val next = (job.progressSeconds + dtSeconds).coerceAtMost(job.recipeKind.durationSeconds)
            jobs[k] = job.copy(
                progressSeconds = next,
                ready = next >= job.recipeKind.durationSeconds,
            )
        }
    }

    fun serialize(): String {
        if (jobs.isEmpty()) return ""
        val tokens = ArrayList<String>(jobs.size)
        for (j in jobs.values.take(16)) {
            val sec = j.progressSeconds.roundToInt().coerceAtLeast(0)
            val rdy = if (j.ready) 1 else 0
            tokens += "b:${j.x}:${j.y}:${j.z}:${j.recipeKind.code}:${j.charges}:$sec:$rdy"
        }
        return tokens.joinToString(",")
    }

    fun deserialize(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        for (tok in raw.split(',')) {
            val p = tok.trim().split(':')
            if (p.size != 8 || p[0] != "b") continue
            val x = p[1].toIntOrNull() ?: continue
            val y = p[2].toIntOrNull() ?: continue
            val z = p[3].toIntOrNull() ?: continue
            val rk = HeatBoilRecipeKind.fromCode(p[4].toIntOrNull() ?: 0) ?: continue
            val ch = (p[5].toIntOrNull() ?: 0).coerceIn(1, 20)
            val sec = (p[6].toIntOrNull() ?: 0).toFloat().coerceIn(0f, rk.durationSeconds)
            val rdy = p[7] == "1"
            jobs[ContainerCoord(x, y, z)] = HeatBoilJobState(x, y, z, rk, ch, sec, rdy)
        }
    }
}
