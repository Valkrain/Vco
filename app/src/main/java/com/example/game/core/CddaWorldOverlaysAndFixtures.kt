package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Persistent, fading crimson blood splatter overlay stamped on floors during butchery/dissection. */
data class BloodDecalState(
    val id: Int,
    val x: Int,
    val y: Int,
    val z: Int,
    var intensity: Float = 1.0f,
    var ageSeconds: Float = 0f,
    val variant: Int = 0,
) {
    val alpha: Float get() = (intensity * (1f - ageSeconds / DEFAULT_LIFETIME_SEC)).coerceIn(0f, 1f)

    companion object {
        const val DEFAULT_LIFETIME_SEC = 900f
    }
}

/** Ring-buffered manager for fading blood splatter floor decals (persisted via `;BLD=`). */
class BloodDecalManager {
    val decals: MutableList<BloodDecalState> = ArrayList()
    private var nextId = 1

    fun clear() {
        decals.clear()
        nextId = 1
    }

    fun addDecal(wx: Float, wy: Float, wz: Float, intensity: Float = 1.0f, variant: Int = 0): BloodDecalState {
        val bx = floor(wx.toDouble()).toInt()
        val by = floor(wy.toDouble()).toInt()
        val bz = floor(wz.toDouble()).toInt()
        return addDecalAtBlock(bx, by, bz, intensity, variant)
    }

    fun addDecalAtBlock(x: Int, y: Int, z: Int, intensity: Float = 1.0f, variant: Int = 0): BloodDecalState {
        val existing = decals.firstOrNull { it.x == x && it.y == y && it.z == z }
        if (existing != null) {
            existing.intensity = (existing.intensity + intensity * 0.45f).coerceIn(0.2f, 1.0f)
            existing.ageSeconds = (existing.ageSeconds * 0.35f).coerceAtLeast(0f)
            return existing
        }
        if (decals.size >= MAX_DECALS) {
            decals.removeAt(0)
        }
        val state = BloodDecalState(
            id = nextId++,
            x = x,
            y = y,
            z = z,
            intensity = intensity.coerceIn(0.2f, 1.0f),
            ageSeconds = 0f,
            variant = variant and 3,
        )
        decals += state
        return state
    }

    fun tick(dtSeconds: Float) {
        if (dtSeconds <= 0f || decals.isEmpty()) return
        val iter = decals.iterator()
        while (iter.hasNext()) {
            val d = iter.next()
            d.ageSeconds += dtSeconds
            if (d.alpha <= 0.04f) iter.remove()
        }
    }

    fun findNearestWithin(px: Float, py: Float, pz: Float, maxDist: Float = 1.9f): BloodDecalState? {
        val maxSq = maxDist * maxDist
        var best: BloodDecalState? = null
        var bestSq = maxSq
        for (d in decals) {
            val dx = (d.x + 0.5f) - px
            val dy = (d.y + 0.1f) - py
            val dz = (d.z + 0.5f) - pz
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq <= bestSq) {
                bestSq = dSq
                best = d
            }
        }
        return best
    }

    fun removeById(id: Int): Boolean = decals.removeAll { it.id == id }

    fun serialize(): String {
        if (decals.isEmpty()) return ""
        return decals.takeLast(MAX_DECALS).joinToString(",") { d ->
            "${d.x}:${d.y}:${d.z}:${(d.intensity * 100f).roundToInt()}:${d.ageSeconds.roundToInt()}:${d.variant}"
        }
    }

    fun deserialize(raw: String) {
        clear()
        if (raw.isBlank()) return
        for (part in raw.split(",")) {
            val t = part.split(":")
            if (t.size < 5) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val intensity = ((t[3].toIntOrNull() ?: 100) / 100f).coerceIn(0.2f, 1.0f)
            val age = (t[4].toFloatOrNull() ?: 0f).coerceAtLeast(0f)
            val variant = (t.getOrNull(5)?.toIntOrNull() ?: 0) and 3
            if (decals.size >= MAX_DECALS) decals.removeAt(0)
            decals += BloodDecalState(nextId++, x, y, z, intensity, age, variant)
        }
    }

    companion object {
        const val MAX_DECALS = 96
    }
}

/** Outcome of sweeping nearby spent brass casings and shotgun hulls into inventory. */
data class GatheredCasings(
    val brass: Int,
    val hulls: Int,
) {
    val total: Int get() = brass + hulls
}

/** Cluster of ejected spent brass casings and/or shotgun hulls resting on a floor voxel. */
data class FloorBrassStack(
    val x: Int,
    val y: Int,
    val z: Int,
    var brassCount: Int,
    var ageSeconds: Float = 0f,
    var hullCount: Int = 0,
) {
    var count: Int
        get() = brassCount + hullCount
        set(value) {
            brassCount = value.coerceAtLeast(0)
        }
}

/** Manager for floor-ejected spent brass casings and shotgun hulls (persisted via `;BRS=`). */
class FloorBrassManager {
    val stacks: LinkedHashMap<ContainerCoord, FloorBrassStack> = LinkedHashMap()

    fun clear() {
        stacks.clear()
    }

    fun ejectBrass(x: Int, y: Int, z: Int, count: Int = 1): FloorBrassStack =
        ejectCasing(x, y, z, brass = count, hulls = 0)

    fun ejectShotgunHull(x: Int, y: Int, z: Int, count: Int = 1): FloorBrassStack =
        ejectCasing(x, y, z, brass = 0, hulls = count)

    fun ejectCasing(x: Int, y: Int, z: Int, brass: Int = 0, hulls: Int = 0): FloorBrassStack {
        val safeBrass = brass.coerceAtLeast(0)
        val safeHulls = hulls.coerceAtLeast(0)
        val key = ContainerCoord(x, y, z)
        val existing = stacks[key]
        if (existing != null) {
            existing.brassCount = (existing.brassCount + safeBrass).coerceAtMost(MAX_PER_TILE)
            existing.hullCount = (existing.hullCount + safeHulls).coerceAtMost(MAX_PER_TILE)
            existing.ageSeconds = 0f
            return existing
        }
        if (stacks.size >= MAX_STACKS) {
            val oldest = stacks.keys.firstOrNull()
            if (oldest != null) stacks.remove(oldest)
        }
        val created = FloorBrassStack(
            x = x,
            y = y,
            z = z,
            brassCount = safeBrass.coerceAtMost(MAX_PER_TILE),
            ageSeconds = 0f,
            hullCount = safeHulls.coerceAtMost(MAX_PER_TILE),
        )
        stacks[key] = created
        return created
    }

    fun tick(dtSeconds: Float) {
        if (dtSeconds <= 0f || stacks.isEmpty()) return
        val iter = stacks.entries.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.value.ageSeconds += dtSeconds
            if (e.value.ageSeconds > MAX_LIFETIME_SEC) iter.remove()
        }
    }

    fun totalWithin(px: Float, py: Float, pz: Float, maxDist: Float = 2.0f): Int {
        val c = countCasingsWithin(px, py, pz, maxDist)
        return c.total
    }

    fun countCasingsWithin(px: Float, py: Float, pz: Float, maxDist: Float = 2.0f): GatheredCasings {
        val maxSq = maxDist * maxDist
        var brass = 0
        var hulls = 0
        for (s in stacks.values) {
            val dx = (s.x + 0.5f) - px
            val dy = (s.y + 0.1f) - py
            val dz = (s.z + 0.5f) - pz
            if (dx * dx + dy * dy + dz * dz <= maxSq) {
                brass += s.brassCount
                hulls += s.hullCount
            }
        }
        return GatheredCasings(brass, hulls)
    }

    fun gatherWithin(px: Float, py: Float, pz: Float, maxDist: Float = 2.0f, maxTake: Int = 64): Int =
        gatherCasingsWithin(px, py, pz, maxDist, maxTake).total

    fun gatherCasingsWithin(px: Float, py: Float, pz: Float, maxDist: Float = 2.0f, maxTake: Int = 64): GatheredCasings {
        if (maxTake <= 0 || stacks.isEmpty()) return GatheredCasings(0, 0)
        val maxSq = maxDist * maxDist
        var takenBrass = 0
        var takenHulls = 0
        val iter = stacks.entries.iterator()
        while (iter.hasNext() && (takenBrass + takenHulls) < maxTake) {
            val s = iter.next().value
            val dx = (s.x + 0.5f) - px
            val dy = (s.y + 0.1f) - py
            val dz = (s.z + 0.5f) - pz
            if (dx * dx + dy * dy + dz * dz > maxSq) continue
            val roomBrass = (maxTake - takenBrass - takenHulls).coerceAtLeast(0)
            val takeB = minOf(s.brassCount, roomBrass)
            s.brassCount -= takeB
            takenBrass += takeB
            val roomHull = (maxTake - takenBrass - takenHulls).coerceAtLeast(0)
            val takeH = minOf(s.hullCount, roomHull)
            s.hullCount -= takeH
            takenHulls += takeH
            if (s.brassCount <= 0 && s.hullCount <= 0) iter.remove()
        }
        return GatheredCasings(takenBrass, takenHulls)
    }

    fun serialize(): String {
        if (stacks.isEmpty()) return ""
        return stacks.values.joinToString(",") { s ->
            "${s.x}:${s.y}:${s.z}:${s.brassCount}:${s.ageSeconds.roundToInt()}:${s.hullCount}"
        }
    }

    fun deserialize(raw: String) {
        clear()
        if (raw.isBlank()) return
        for (part in raw.split(",")) {
            val t = part.split(":")
            if (t.size < 4) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val brass = (t[3].toIntOrNull() ?: 0).coerceIn(0, MAX_PER_TILE)
            val age = (t.getOrNull(4)?.toFloatOrNull() ?: 0f).coerceAtLeast(0f)
            val hulls = (t.getOrNull(5)?.toIntOrNull() ?: 0).coerceIn(0, MAX_PER_TILE)
            if (brass <= 0 && hulls <= 0) continue
            stacks[ContainerCoord(x, y, z)] = FloorBrassStack(x, y, z, brass, age, hulls)
        }
    }

    companion object {
        const val MAX_STACKS = 96
        const val MAX_PER_TILE = 64
        const val MAX_LIFETIME_SEC = 3600f
    }
}

/** Bounded water reserve state for rain puddles, porcelain toilets, and sinks. */
data class WaterFixtureState(
    var charges: Int,
    val maxCharges: Int,
    val fluid: FluidKind,
)

/** Outcome returned when drawing water from a puddle, toilet, or sink fixture. */
data class WaterFixtureDrawOutcome(
    val chargesDrawn: Int,
    val remainingCharges: Int,
    val depleted: Boolean,
    val fluid: FluidKind,
    val message: String,
    val accentHex: Long,
) {
    val succeeded: Boolean get() = chargesDrawn > 0
}

/** Tracks remaining charges on urban plumbing (toilets/sinks) and rainwater puddles (`;WFX=`). */
class WaterFixtureManager {
    val fixtures: LinkedHashMap<ContainerCoord, WaterFixtureState> = LinkedHashMap()

    fun clear() {
        fixtures.clear()
    }

    fun removeAt(x: Int, y: Int, z: Int) {
        fixtures.remove(ContainerCoord(x, y, z))
    }

    fun stateFor(x: Int, y: Int, z: Int, blockId: Byte): WaterFixtureState? {
        if (!BlockId.isWaterFixture(blockId)) return null
        val key = ContainerCoord(x, y, z)
        return fixtures.getOrPut(key) { defaultStateFor(blockId) }
    }

    fun defaultStateFor(blockId: Byte): WaterFixtureState = when (blockId) {
        BlockId.RAIN_PUDDLE -> WaterFixtureState(charges = 2, maxCharges = 2, fluid = FluidKind.MURKY_WATER)
        BlockId.TOILET -> WaterFixtureState(charges = 6, maxCharges = 6, fluid = FluidKind.MURKY_WATER)
        BlockId.SINK -> WaterFixtureState(charges = 5, maxCharges = 5, fluid = FluidKind.CLEAN_WATER)
        else -> WaterFixtureState(charges = 0, maxCharges = 0, fluid = FluidKind.MURKY_WATER)
    }

    fun drawWater(
        x: Int,
        y: Int,
        z: Int,
        blockId: Byte,
        slots: Array<InventorySlot>,
        maxPull: Int = 2,
    ): WaterFixtureDrawOutcome {
        val state = stateFor(x, y, z, blockId)
            ?: return WaterFixtureDrawOutcome(0, 0, false, FluidKind.MURKY_WATER, "Not a water source", 0xFFF59E0B)
        if (state.charges <= 0) {
            return WaterFixtureDrawOutcome(0, 0, true, state.fluid, "${BlockRegistry.get(blockId).name} is dry", 0xFFF59E0B)
        }
        val toPull = minOf(maxPull.coerceAtLeast(1), state.charges)
        val fluid = if (blockId == BlockId.SINK && state.charges <= 2) FluidKind.MURKY_WATER else state.fluid
        var drawn = 0
        // Fill matching/empty potable vessels first, then convert empty bottles if drawing clean water
        for (i in slots.indices) {
            if (drawn >= toPull) break
            val s = slots[i]
            val spec = CddaLiquidSystem.specFor(s.itemId) ?: continue
            if (spec.domain != FluidDomain.POTABLE_CLASS || spec.isDiscreteBottle) continue
            val st = CddaLiquidSystem.inspectSlot(s) ?: continue
            if (!st.isEmpty && st.fluid != fluid) continue
            val room = spec.maxCharges - st.charges
            if (room <= 0) continue
            val put = minOf(room, toPull - drawn)
            slots[i] = s.copy(durability = CddaLiquidSystem.packDurability(spec, fluid, st.charges + put))
            drawn += put
        }
        if (drawn < toPull) {
            val outItem = CddaLiquidSystem.discreteBottleItemFor(fluid)
            if (outItem != null) {
                while (drawn < toPull) {
                    val emptyIdx = slots.indexOfFirst { it.itemId == ItemId.EMPTY_BOTTLE && it.count > 0 }
                    if (emptyIdx < 0) break
                    val canHold = slots.any {
                        it.isEmpty || (it.itemId == outItem && it.count < (ItemRegistry.get(outItem)?.maxStack ?: 16))
                    }
                    if (!canHold) break
                    val cur = slots[emptyIdx]
                    slots[emptyIdx] = if (cur.count <= 1) InventorySlot() else cur.copy(count = cur.count - 1)
                    InventoryOps.addItem(slots, outItem, 1)
                    drawn++
                }
            }
        }
        if (drawn <= 0) {
            return WaterFixtureDrawOutcome(
                chargesDrawn = 0,
                remainingCharges = state.charges,
                depleted = false,
                fluid = fluid,
                message = "Carry an empty bottle, canteen, or jerrycan",
                accentHex = 0xFFF59E0B,
            )
        }
        state.charges = (state.charges - drawn).coerceAtLeast(0)
        val label = BlockRegistry.get(blockId).name
        return WaterFixtureDrawOutcome(
            chargesDrawn = drawn,
            remainingCharges = state.charges,
            depleted = state.charges <= 0,
            fluid = fluid,
            message = "Collected ${drawn}× ${fluid.label} from $label (${state.charges}/${state.maxCharges} left)",
            accentHex = fluid.accentHex,
        )
    }

    fun serialize(): String {
        if (fixtures.isEmpty()) return ""
        return fixtures.entries.take(MAX_TRACKED).joinToString(",") { (c, st) ->
            "${c.x}:${c.y}:${c.z}:${st.charges}:${st.maxCharges}:${st.fluid.code}"
        }
    }

    fun deserialize(raw: String) {
        clear()
        if (raw.isBlank()) return
        for (part in raw.split(",")) {
            val t = part.split(":")
            if (t.size < 6) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val maxC = (t[4].toIntOrNull() ?: 2).coerceAtLeast(1)
            val c = (t[3].toIntOrNull() ?: 0).coerceIn(0, maxC)
            val fluid = FluidKind.fromCode(t[5].toIntOrNull() ?: 1) ?: FluidKind.MURKY_WATER
            fixtures[ContainerCoord(x, y, z)] = WaterFixtureState(c, maxC, fluid)
        }
    }

    companion object {
        const val MAX_TRACKED = 128
    }
}

/** Remaining gasoline reserve for placed Fuel Barrels and Gas Station Pumps. */
data class FuelFixtureState(
    var charges: Int,
    val maxCharges: Int,
    val fluid: FluidKind = FluidKind.GASOLINE,
)

/** Outcome returned by fuel siphon or refuel operations. */
data class FuelTransferOutcome(
    val transferredCharges: Int,
    val fixtureChargesAfter: Int,
    val fixtureMaxCharges: Int,
    val message: String,
    val accentHex: Long,
) {
    val succeeded: Boolean get() = transferredCharges > 0
}

/** Tracks fuel barrel and gas pump reserves and handles Siphon Pump transfers (`;FFX=`). */
class FuelFixtureManager {
    val fixtures: LinkedHashMap<ContainerCoord, FuelFixtureState> = LinkedHashMap()

    fun clear() {
        fixtures.clear()
    }

    fun removeAt(x: Int, y: Int, z: Int) {
        fixtures.remove(ContainerCoord(x, y, z))
    }

    fun setCharges(x: Int, y: Int, z: Int, charges: Int, maxCharges: Int = BARREL_CAPACITY) {
        val safeMax = maxCharges.coerceAtLeast(1)
        fixtures[ContainerCoord(x, y, z)] = FuelFixtureState(charges.coerceIn(0, safeMax), safeMax, FluidKind.GASOLINE)
    }

    fun stateFor(x: Int, y: Int, z: Int, blockId: Byte): FuelFixtureState? {
        if (blockId != BlockId.FUEL_BARREL && blockId != BlockId.GAS_PUMP) return null
        val key = ContainerCoord(x, y, z)
        return fixtures.getOrPut(key) {
            if (blockId == BlockId.GAS_PUMP) {
                val h = ((x * 73856093) xor (z * 19349663)) and 0x7FFFFFFF
                val start = 36 + (h % 37)
                FuelFixtureState(start, PUMP_CAPACITY, FluidKind.GASOLINE)
            } else {
                val h = ((x * 83492791) xor (z * 297121507)) and 0x7FFFFFFF
                val start = 16 + (h % 17)
                FuelFixtureState(start, BARREL_CAPACITY, FluidKind.GASOLINE)
            }
        }
    }

    fun hasSiphonPump(slots: Array<InventorySlot>): Boolean =
        InventoryOps.countOf(slots, ItemId.SIPHON_PUMP) > 0

    fun siphonIntoInventory(
        x: Int,
        y: Int,
        z: Int,
        blockId: Byte,
        slots: Array<InventorySlot>,
        maxPull: Int = 4,
    ): FuelTransferOutcome {
        val state = stateFor(x, y, z, blockId)
            ?: return FuelTransferOutcome(0, 0, 0, "Not a fuel tank", 0xFFF59E0B)
        if (!hasSiphonPump(slots)) {
            return FuelTransferOutcome(0, state.charges, state.maxCharges, "Need Siphon Pump to extract fuel", 0xFFF59E0B)
        }
        if (state.charges <= 0) {
            return FuelTransferOutcome(0, 0, state.maxCharges, "${BlockRegistry.get(blockId).name} is empty", 0xFFF59E0B)
        }
        val toPull = minOf(maxPull.coerceAtLeast(1), state.charges)
        val poured = depositFuelIntoSlots(slots, state.fluid, toPull)
        if (poured <= 0) {
            return FuelTransferOutcome(0, state.charges, state.maxCharges, "Need a Fuel Can with free space", 0xFFF59E0B)
        }
        state.charges = (state.charges - poured).coerceAtLeast(0)
        return FuelTransferOutcome(
            transferredCharges = poured,
            fixtureChargesAfter = state.charges,
            fixtureMaxCharges = state.maxCharges,
            message = "Siphoned ${poured}× ${state.fluid.label} (${state.charges}/${state.maxCharges} left)",
            accentHex = 0xFFF59E0B,
        )
    }

    fun refuelBarrelFromInventory(
        x: Int,
        y: Int,
        z: Int,
        blockId: Byte,
        slots: Array<InventorySlot>,
        maxPush: Int = 4,
    ): FuelTransferOutcome {
        val state = stateFor(x, y, z, blockId)
            ?: return FuelTransferOutcome(0, 0, 0, "Cannot refuel this fixture", 0xFFF59E0B)
        if (blockId != BlockId.FUEL_BARREL) {
            return FuelTransferOutcome(0, state.charges, state.maxCharges, "Gas pumps cannot be refueled", 0xFFF59E0B)
        }
        val room = (state.maxCharges - state.charges).coerceAtLeast(0)
        if (room <= 0) {
            return FuelTransferOutcome(0, state.charges, state.maxCharges, "Fuel Barrel is full", 0xFFF59E0B)
        }
        val draw = CddaLiquidSystem.drawFuelForGenerator(slots, minOf(room, maxPush.coerceAtLeast(1)))
        if (draw.drawnCharges <= 0) {
            return FuelTransferOutcome(0, state.charges, state.maxCharges, "Need carried Gasoline to refuel barrel", 0xFFF59E0B)
        }
        state.charges = (state.charges + draw.drawnCharges).coerceAtMost(state.maxCharges)
        return FuelTransferOutcome(
            transferredCharges = draw.drawnCharges,
            fixtureChargesAfter = state.charges,
            fixtureMaxCharges = state.maxCharges,
            message = "Poured ${draw.drawnCharges}× Gasoline into barrel (${state.charges}/${state.maxCharges})",
            accentHex = 0xFF34D399,
        )
    }

    /** Transfers fuel charges from carried fuel cans into compatible [FluidDomain.FUEL_CLASS] vessels. */
    fun depositFuelIntoSlots(slots: Array<InventorySlot>, fluid: FluidKind, amount: Int): Int {
        var added = 0
        for (i in slots.indices) {
            if (added >= amount) break
            val s = slots[i]
            val spec = CddaLiquidSystem.specFor(s.itemId) ?: continue
            if (spec.domain != FluidDomain.FUEL_CLASS || (spec.fixedFluid != null && spec.fixedFluid != fluid)) continue
            val st = CddaLiquidSystem.inspectSlot(s) ?: continue
            if (!st.isEmpty && st.fluid != fluid) continue
            val room = spec.maxCharges - st.charges
            if (room <= 0) continue
            val put = minOf(room, amount - added)
            slots[i] = s.copy(durability = CddaLiquidSystem.packDurability(spec, fluid, st.charges + put))
            added += put
        }
        return added
    }

    fun serialize(): String {
        if (fixtures.isEmpty()) return ""
        return fixtures.entries.take(MAX_TRACKED).joinToString(",") { (c, st) ->
            "${c.x}:${c.y}:${c.z}:${st.charges}:${st.maxCharges}"
        }
    }

    fun deserialize(raw: String) {
        clear()
        if (raw.isBlank()) return
        for (part in raw.split(",")) {
            val t = part.split(":")
            if (t.size < 5) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val maxC = (t[4].toIntOrNull() ?: BARREL_CAPACITY).coerceAtLeast(1)
            val c = (t[3].toIntOrNull() ?: 0).coerceIn(0, maxC)
            fixtures[ContainerCoord(x, y, z)] = FuelFixtureState(c, maxC, FluidKind.GASOLINE)
        }
    }

    companion object {
        const val BARREL_CAPACITY = 40
        const val PUMP_CAPACITY = 80
        const val MAX_TRACKED = 128
    }
}

/** Simple Euclidean helper reused by close-reach fixture & decal checks. */
internal fun distSq3(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float {
    val dx = ax - bx
    val dy = ay - by
    val dz = az - bz
    return dx * dx + dy * dy + dz * dz
}

/** Human-readable formatting for close-reach decal distances in prompts. */
fun formatBrassPromptLabel(count: Int): String =
    if (count == 1) "Gather 1 Brass Casing" else "Gather $count Brass Casings"
