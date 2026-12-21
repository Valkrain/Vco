package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId

/**
 * Manages player-placed water sources, 3D gravity-first waterfalls and horizontal flood waves,
 * obstacle/floor breach reconciliation, and automatic dry-out when a source is scooped or dammed.
 */
internal class WaterFlowSystem(private val sim: GameSimulation) {
    private var waterSpreadTimer = 0f

    fun resetTimer() {
        waterSpreadTimer = 0f
    }

    fun registerWaterSource(x: Int, y: Int, z: Int) {
        val packed = GrowthNode.packCoord(x, y, z)
        sim.flowingWater.remove(packed)
        sim.waterSources.add(packed)
        sim.sourceWave[packed] = 0
        waterSpreadTimer = 0f
    }

    /**
     * Reconciles flowing water after a block is placed, broken, or a source is scooped.
     * Dries up any flowing tiles that are no longer reachable from an active source,
     * and optionally re-arms wave expansion when a wall or floor under water is opened.
     */
    fun reconcileWaterFlow(allowResumeExpand: Boolean = false) {
        if (sim.waterSources.isEmpty() && sim.flowingWater.isEmpty()) return

        val deadSources = sim.waterSources.filter { p ->
            sim.world.getBlock(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p)) != BlockId.WATER
        }
        for (dead in deadSources) {
            sim.waterSources.remove(dead)
            sim.sourceWave.remove(dead)
        }

        val supported = HashSet<Int>()
        for (src in sim.waterSources) {
            val sx = GrowthNode.unpackX(src)
            val sy = GrowthNode.unpackY(src)
            val sz = GrowthNode.unpackZ(src)
            val wave = sim.sourceWave[src] ?: 0
            val reachableNow = BlockMechanics.computeWaterFlowArea(
                sim.world, sx, sy, sz, BlockMechanics.WATER_FLOW_RADIUS, wave,
            )
            supported.addAll(reachableNow)

            if (allowResumeExpand && wave >= BlockMechanics.WATER_FLOW_RADIUS) {
                val fullSteps = BlockMechanics.computeWaterFlowSteps(
                    sim.world, sx, sy, sz, BlockMechanics.WATER_FLOW_RADIUS, BlockMechanics.MAX_WATER_WAVE,
                )
                var minNewStep = Int.MAX_VALUE
                for ((p, step) in fullSteps) {
                    val x = GrowthNode.unpackX(p)
                    val y = GrowthNode.unpackY(p)
                    val z = GrowthNode.unpackZ(p)
                    val b = sim.world.getBlock(x, y, z)
                    if (b == BlockId.AIR || b == BlockId.FIRE) {
                        if (step < minNewStep) minNewStep = step
                    }
                }
                if (minNewStep != Int.MAX_VALUE) {
                    sim.sourceWave[src] = (minNewStep - 1).coerceAtLeast(0)
                    waterSpreadTimer = 0f
                }
            }
        }

        val toDry = sim.flowingWater.filter { it !in supported }
        if (toDry.isNotEmpty()) {
            for (p in toDry) {
                val x = GrowthNode.unpackX(p)
                val y = GrowthNode.unpackY(p)
                val z = GrowthNode.unpackZ(p)
                if (sim.world.getBlock(x, y, z) == BlockId.WATER) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
                sim.flowingWater.remove(p)
            }
            sim.saveDirty = true
        }
    }

    fun updateWaterFlow(dt: Float) {
        if (sim.waterSources.isEmpty()) return
        val hasPending = sim.waterSources.any { (sim.sourceWave[it] ?: BlockMechanics.MAX_WATER_WAVE) < BlockMechanics.MAX_WATER_WAVE }
        if (!hasPending) return

        waterSpreadTimer += dt
        var reactions = 0
        var changed = false
        while (waterSpreadTimer >= BlockMechanics.WATER_SPREAD_INTERVAL) {
            waterSpreadTimer -= BlockMechanics.WATER_SPREAD_INTERVAL
            var anyAdvanced = false
            for (src in sim.waterSources.toList()) {
                val curWave = sim.sourceWave[src] ?: continue
                if (curWave >= BlockMechanics.MAX_WATER_WAVE) continue
                val sx = GrowthNode.unpackX(src)
                val sy = GrowthNode.unpackY(src)
                val sz = GrowthNode.unpackZ(src)
                if (sim.world.getBlock(sx, sy, sz) != BlockId.WATER) {
                    sim.waterSources.remove(src)
                    sim.sourceWave.remove(src)
                    continue
                }
                val nextWave = curWave + 1
                val area = BlockMechanics.computeWaterFlowSteps(
                    sim.world, sx, sy, sz, BlockMechanics.WATER_FLOW_RADIUS, nextWave,
                )
                var hasNextRingCandidate = false
                for ((p, step) in area) {
                    if (p == src) continue
                    val x = GrowthNode.unpackX(p)
                    val y = GrowthNode.unpackY(p)
                    val z = GrowthNode.unpackZ(p)
                    val existing = sim.world.getBlock(x, y, z)
                    if (existing == BlockId.AIR || existing == BlockId.FIRE) {
                        sim.world.setBlock(x, y, z, BlockId.WATER)
                        sim.flowingWater.add(p)
                        reactions += BlockMechanics.applyFluidReaction(sim.world, x, y, z, BlockId.WATER)
                        changed = true
                    }
                    if (step == nextWave) hasNextRingCandidate = true
                }
                sim.sourceWave[src] = if (hasNextRingCandidate) nextWave else BlockMechanics.MAX_WATER_WAVE
                if (hasNextRingCandidate) anyAdvanced = true
            }
            if (!anyAdvanced) break
        }
        if (reactions > 0) {
            sim.showToast(R.string.toast_water_lava_cobble, 0xFF38BDF8, fallback = "Water + Lava = Cobblestone!")
        }
        if (changed) sim.saveDirty = true
    }
}
