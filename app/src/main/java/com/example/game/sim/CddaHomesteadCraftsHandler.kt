package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.CddaAgricultureManager
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CddaPotteryKilnManager
import com.example.game.core.CddaTanningManager
import com.example.game.core.CropVariant
import com.example.game.core.InventoryOps
import com.example.game.core.ItemId
import com.example.game.core.PotteryRecipeKind
import com.example.game.core.TanningStationKind
import com.example.game.core.UrbanDistrict
import com.example.game.core.WeatherKind
import com.example.game.core.WorldMode

/**
 * Tier 3 Wave 2B handler:
 * - Expanded agriculture (fertilizers, expanded crop seed variants, wet clay digging)
 * - Realistic leather tanning pipeline (Hide Curing Rack & Bark-Tannin Tanning Vat)
 * - Pottery & clay metallurgy kiln firing cycles (charcoal speed bonus, crucible bonus)
 */
internal class CddaHomesteadCraftsHandler(private val sim: GameSimulation) {

    fun isRainingOutside(): Boolean =
        sim.weatherState.weather == WeatherKind.RAIN ||
            sim.weatherState.weather == WeatherKind.THUNDERSTORM

    /** Advances all curing racks, tanning vats, and fueled clay kilns by elapsed world time. */
    fun advanceTime(seconds: Float) {
        if (seconds <= 0f || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val tannedDone = sim.cddaTanning.advanceTime(seconds, isRainingOutside())
        val firedDone = sim.cddaPotteryKiln.advanceTime(seconds)
        if (tannedDone > 0) {
            sim.showToast("Tanning finished: $tannedDone hide${if (tannedDone > 1) "s" else ""} ready", 0xFF34D399)
            sim.saveDirty = true
        }
        if (firedDone > 0) {
            sim.showToast("Clay Kiln finished: $firedDone ceramic${if (firedDone > 1) "s" else ""} ready", 0xFFF59E0B)
            sim.saveDirty = true
        }
    }

    fun loadTanningStation(x: Int, y: Int, z: Int, makeFurPelt: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val st = sim.cddaTanning.stationAt(x, y, z) ?: return
        if (st.kind == TanningStationKind.CURING_RACK) {
            if (st.loadedCount >= CddaTanningManager.MAX_BATCH) {
                sim.showToast("Curing Rack is full (${st.loadedCount}/${CddaTanningManager.MAX_BATCH})", 0xFFF59E0B)
                return
            }
            if (!consumeFirstItem(ItemId.RAW_HIDE)) {
                sim.showToast("Need Raw Hide to load Curing Rack", 0xFFEF4444)
                return
            }
            sim.cddaTanning.loadHide(x, y, z, count = 1, addTannin = false, makeFurPelt = false)
            sim.audio.playPlace()
            sim.showToast("Raw Hide hung to cure (~60m in-game)", 0xFF34D399)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else {
            // TANNING_VAT: needs Cured Hide (or bark tannin if hide already loaded without tannin)
            if (st.loadedCount > 0 && !st.hasTannin) {
                if (!consumeFirstItem(ItemId.BARK_TANNIN_JUG)) {
                    sim.showToast("Need Bark Tannin Jug to soak hides", 0xFFEF4444)
                    return
                }
                sim.cddaTanning.addTannin(x, y, z)
                sim.audio.playPlace()
                sim.showToast("Bark tannin poured — tanning cycle started (~120m)", 0xFF22D3EE)
                sim.saveDirty = true
                sim.pushHudSnapshot()
                return
            }
            if (st.loadedCount >= CddaTanningManager.MAX_BATCH) {
                sim.showToast("Tanning Vat is full (${st.loadedCount}/${CddaTanningManager.MAX_BATCH})", 0xFFF59E0B)
                return
            }
            val needTannin = !st.hasTannin
            if (!hasItem(ItemId.CURED_HIDE)) {
                sim.showToast("Need Cured Hide (cure Raw Hide on a Rack first)", 0xFFEF4444)
                return
            }
            if (needTannin && !hasItem(ItemId.BARK_TANNIN_JUG)) {
                sim.showToast("Need Bark Tannin Jug for the Tanning Vat", 0xFFEF4444)
                return
            }
            consumeFirstItem(ItemId.CURED_HIDE)
            if (needTannin) consumeFirstItem(ItemId.BARK_TANNIN_JUG)
            sim.cddaTanning.loadHide(x, y, z, count = 1, addTannin = needTannin, makeFurPelt = makeFurPelt)
            sim.audio.playPlace()
            val outLabel = if (makeFurPelt) "Fur Pelt" else "Leather"
            sim.showToast("Soaking hide for $outLabel (~120m in-game)", 0xFF34D399)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun collectTanningStation(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val out = sim.cddaTanning.collectOutput(x, y, z) ?: return
        val (itemId, count) = out
        val leftover = InventoryOps.addItem(sim.slots, itemId, count)
        if (leftover > 0) {
            sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, itemId, leftover)
        }
        val name = com.example.game.core.ItemRegistry.get(itemId)?.name ?: "Hide"
        sim.audio.playPickup()
        sim.showToast("Collected ${count}x $name", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun loadPotteryKiln(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val kiln = sim.cddaPotteryKiln.kilnAt(x, y, z) ?: return
        if (kiln.loadedCount >= CddaPotteryKilnManager.MAX_BATCH) {
            sim.showToast("Clay Kiln is full (${kiln.loadedCount}/${CddaPotteryKilnManager.MAX_BATCH})", 0xFFF59E0B)
            return
        }
        // Prefer currently held unfired clay piece, else first matching slot
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val preferred = PotteryRecipeKind.fromUnfiredItemId(heldId)
        val chosen = preferred?.takeIf { kiln.activeRecipe == null || kiln.activeRecipe == it || kiln.loadedCount == 0 }
            ?: PotteryRecipeKind.entries.firstOrNull { rec ->
                hasItem(rec.unfiredItemId) &&
                    (kiln.activeRecipe == null || kiln.activeRecipe == rec || kiln.loadedCount == 0)
            }
        if (chosen == null) {
            sim.showToast("Need unfired clay pottery (Jar, Bowl, Crucible, or Mold)", 0xFFEF4444)
            return
        }
        if (!consumeFirstItem(chosen.unfiredItemId)) {
            sim.showToast("Need Unfired ${chosen.label}", 0xFFEF4444)
            return
        }
        val loaded = sim.cddaPotteryKiln.loadPiece(x, y, z, chosen)
        if (!loaded) {
            InventoryOps.addItem(sim.slots, chosen.unfiredItemId, 1)
            sim.showToast("Clear finished ceramics before loading a different type", 0xFFF59E0B)
            return
        }
        sim.audio.playPlace()
        sim.showToast("Loaded Unfired ${chosen.label} into Clay Kiln", 0xFFF59E0B)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun fuelPotteryKiln(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (sim.cddaPotteryKiln.kilnAt(x, y, z) == null) return
        val (fuelSec, isCharcoal, label) = when {
            consumeFirstItem(ItemId.CHARCOAL_FUEL) -> Triple(7_200f, true, "Charcoal (+30% speed)")
            consumeFirstItem(BlockId.OAK_LOG.toInt() and 0xFF) -> Triple(5_400f, false, "Oak Log")
            consumeFirstItem(ItemId.WOOD_PLANK) -> Triple(3_600f, false, "Wood Plank")
            consumeFirstItem(ItemId.KINDLING) -> Triple(2_400f, false, "Kindling")
            else -> {
                sim.showToast("Need Charcoal, Log, Wood Plank, or Kindling", 0xFFEF4444)
                return
            }
        }
        sim.cddaPotteryKiln.addFuel(x, y, z, fuelSec, isCharcoal)
        sim.audio.playPlace()
        sim.showToast("Stoked Kiln with $label", 0xFFF59E0B)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun collectPotteryKiln(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val out = sim.cddaPotteryKiln.collectFired(x, y, z) ?: return
        val (itemId, count) = out
        val leftover = InventoryOps.addItem(sim.slots, itemId, count)
        if (leftover > 0) {
            sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, itemId, leftover)
        }
        val name = com.example.game.core.ItemRegistry.get(itemId)?.name ?: "Ceramic"
        sim.audio.playPickup()
        sim.showToast("Collected ${count}x $name", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun fertilizeCropPlot(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || !sim.world.inBounds(x, y, z)) return
        val soilY = resolveSoilY(x, y, z) ?: run {
            sim.showToast("Aim at farmland or a crop plot to fertilize", 0xFFF59E0B)
            return
        }
        val currentTier = sim.cddaAgriculture.get(x, soilY, z)?.fertilityTier ?: 0
        if (currentTier >= CddaAgricultureManager.MAX_FERTILITY_TIER) {
            sim.showToast("Soil fertility is already at max (Tier 3)", 0xFF34D399)
            return
        }
        val (boost, label) = when {
            consumeFirstItem(ItemId.FERTILIZER_NITER) -> 2 to "Niter Fertilizer"
            consumeFirstItem(ItemId.FERTILIZER_COMPOST) -> 1 to "Compost Fertilizer"
            else -> {
                sim.showToast("Need Compost or Niter Fertilizer", 0xFFEF4444)
                return
            }
        }
        val updated = sim.cddaAgriculture.applyFertilizer(x, soilY, z, boost) ?: return
        sim.audio.playPlace()
        sim.showToast("Applied $label · Fertility T${updated.fertilityTier}", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun plantExpandedCrop(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || !sim.world.inBounds(x, y, z)) return false
        val held = sim.slots[sim.selectedHotbarIndex]
        val variant = CropVariant.fromSeedItemId(held.itemId)
            ?: CropVariant.entries.firstOrNull { it != CropVariant.MELON && it != CropVariant.PUMPKIN && hasItem(it.seedItemId) }
            ?: run {
                sim.showToast("No seeds in inventory", 0xFFEF4444)
                return false
            }
        val block = sim.world.getBlock(x, y, z)
        if (block != BlockId.FARMLAND && block != BlockId.FARMLAND_WET && block != BlockId.DIRT && block != BlockId.GRASS) {
            return false
        }
        if (!sim.world.inBounds(x, y + 1, z) || sim.world.getBlock(x, y + 1, z) != BlockId.AIR) return false
        if (!consumeFirstItem(variant.seedItemId)) return false
        sim.world.setBlock(x, y + 1, z, BlockId.WHEAT_0)
        sim.growthNodes[GrowthNode.packCoord(x, y + 1, z)] = GrowthNode(x, y + 1, z, BlockId.WHEAT_0)
        sim.cddaAgriculture.setCropVariant(x, y, z, variant)
        sim.dryFarmlandTimers.remove(GrowthNode.packCoord(x, y, z))
        sim.audio.playPlace()
        sim.showToast("Planted ${variant.label}", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun digWetClay() {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val px = kotlin.math.floor(sim.playerX).toInt()
        val py = kotlin.math.floor(sim.playerY).toInt()
        val pz = kotlin.math.floor(sim.playerZ).toInt()
        val district = CddaDistrictGenerator.districtAt(worldSeed = sim.world.worldSeed, wx = px, wz = pz)
        val nearWater = sim.world.isNearWater(px, py, pz, radius = 4)
        val nearClay = (-2..2).any { dx ->
            (-2..2).any { dz ->
                (-1..1).any { dy ->
                    val bx = px + dx; val by = py + dy; val bz = pz + dz
                    sim.world.inBounds(bx, by, bz) && sim.world.getBlock(bx, by, bz) == BlockId.CLAY
                }
            }
        }
        if (!nearWater && !nearClay && district != UrbanDistrict.SWAMP) {
            sim.showToast("Move near water, clay, or swamp soil to dig Wet Clay", 0xFFF59E0B)
            return
        }
        val qty = if (nearClay) 3 else 2
        val leftover = InventoryOps.addItem(sim.slots, ItemId.WET_CLAY, qty)
        if (leftover > 0) sim.spawnLootDrop(sim.playerX, sim.playerY + 0.4f, sim.playerZ, ItemId.WET_CLAY, leftover)
        sim.advanceCddaTime(12f)
        sim.audio.playPickup()
        sim.showToast("Dug ${qty}x Wet Clay", 0xFFD97706)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleSteelPlowExtraTiles(bx: Int, by: Int, bz: Int, toolItemId: Int) {
        val stripCount = CddaAgricultureManager.tillStripCountForTool(toolItemId)
        if (stripCount <= 1) return
        val dx = kotlin.math.round(-kotlin.math.sin(sim.yaw)).toInt()
        val dz = kotlin.math.round(-kotlin.math.cos(sim.yaw)).toInt()
        val stepX = if (dx == 0 && dz == 0) 1 else dx
        val stepZ = if (dx == 0 && dz == 0) 0 else dz
        for (i in 1 until stripCount) {
            val tx = bx + stepX * i
            val tz = bz + stepZ * i
            if (!sim.world.inBounds(tx, by, tz) || !sim.world.inBounds(tx, by + 1, tz)) continue
            val blk = sim.world.getBlock(tx, by, tz)
            if ((blk == BlockId.DIRT || blk == BlockId.GRASS) && sim.world.getBlock(tx, by + 1, tz) == BlockId.AIR) {
                val soil = if (sim.world.isNearWater(tx, by, tz, radius = 3)) BlockId.FARMLAND_WET else BlockId.FARMLAND
                sim.world.setBlock(tx, by, tz, soil)
                sim.dryFarmlandTimers.remove(GrowthNode.packCoord(tx, by, tz))
            }
        }
    }

    private fun resolveSoilY(x: Int, y: Int, z: Int): Int? {
        val b = sim.world.getBlock(x, y, z)
        if (b == BlockId.FARMLAND || b == BlockId.FARMLAND_WET) return y
        if (sim.world.inBounds(x, y - 1, z)) {
            val below = sim.world.getBlock(x, y - 1, z)
            if (below == BlockId.FARMLAND || below == BlockId.FARMLAND_WET) return y - 1
        }
        return null
    }

    private fun hasItem(itemId: Int): Boolean =
        sim.slots.any { !it.isEmpty && it.itemId == itemId && it.count > 0 }

    private fun consumeFirstItem(itemId: Int): Boolean {
        for (i in sim.slots.indices) {
            val s = sim.slots[i]
            if (!s.isEmpty && s.itemId == itemId && s.count > 0) {
                val nc = s.count - 1
                sim.slots[i] = if (nc <= 0) com.example.game.core.InventorySlot() else s.copy(count = nc)
                return true
            }
        }
        return false
    }
}
