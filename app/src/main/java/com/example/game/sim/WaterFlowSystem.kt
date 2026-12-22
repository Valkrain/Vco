package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry

/**
 * Manages player-placed water & lava sources, 3D gravity-first waterfalls/lavafalls and
 * horizontal flood waves, obstacle/floor breach reconciliation, cobblestone generation reactions,
 * and automatic dry-out when a source is scooped or dammed.
 */
internal class WaterFlowSystem(private val sim: GameSimulation) {
    private var waterSpreadTimer = 0f
    private var lavaSpreadTimer = 0f

    fun resetTimer() {
        waterSpreadTimer = 0f
        lavaSpreadTimer = 0f
    }

    fun registerWaterSource(x: Int, y: Int, z: Int) {
        val packed = GrowthNode.packCoord(x, y, z)
        sim.flowingWater.remove(packed)
        sim.waterSources.add(packed)
        sim.sourceWave[packed] = 0
        waterSpreadTimer = 0f
    }

    fun registerLavaSource(x: Int, y: Int, z: Int) {
        val packed = GrowthNode.packCoord(x, y, z)
        sim.flowingLava.remove(packed)
        sim.lavaSources.add(packed)
        sim.lavaSourceWave[packed] = 0
        lavaSpreadTimer = 0f
    }

    /**
     * Reconciles flowing water and lava after a block is placed, broken, or a source is scooped.
     * Dries up any flowing tiles that are no longer reachable from an active source,
     * and optionally re-arms wave expansion when a wall, floor, or cobblestone block is opened.
     */
    fun reconcileWaterFlow(allowResumeExpand: Boolean = false) {
        val waterRearmed = reconcileFluid(
            fluidId = BlockId.WATER,
            sources = sim.waterSources,
            flowing = sim.flowingWater,
            sourceWaves = sim.sourceWave,
            flowRadius = BlockMechanics.WATER_FLOW_RADIUS,
            maxWave = BlockMechanics.MAX_WATER_WAVE,
            isPassable = BlockMechanics::isWaterPassable,
            allowResumeExpand = allowResumeExpand,
        )
        if (waterRearmed) waterSpreadTimer = 0f

        val lavaRearmed = reconcileFluid(
            fluidId = BlockId.LAVA,
            sources = sim.lavaSources,
            flowing = sim.flowingLava,
            sourceWaves = sim.lavaSourceWave,
            flowRadius = BlockMechanics.LAVA_FLOW_RADIUS,
            maxWave = BlockMechanics.MAX_LAVA_WAVE,
            isPassable = BlockMechanics::isLavaPassable,
            allowResumeExpand = allowResumeExpand,
        )
        if (lavaRearmed) lavaSpreadTimer = 0f
    }

    private fun reconcileFluid(
        fluidId: Byte,
        sources: LinkedHashSet<Int>,
        flowing: LinkedHashSet<Int>,
        sourceWaves: HashMap<Int, Int>,
        flowRadius: Int,
        maxWave: Int,
        isPassable: (Byte) -> Boolean,
        allowResumeExpand: Boolean,
    ): Boolean {
        if (sources.isEmpty() && flowing.isEmpty()) return false

        val deadSources = sources.filter { p ->
            sim.world.getBlock(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p)) != fluidId
        }
        for (dead in deadSources) {
            sources.remove(dead)
            sourceWaves.remove(dead)
        }

        // Remove any flowing entries whose voxel was already replaced by another block (e.g. Cobblestone)
        val staleFlowing = flowing.filter { p ->
            sim.world.getBlock(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p)) != fluidId
        }
        for (stale in staleFlowing) {
            flowing.remove(stale)
        }

        var anyRearmed = false
        val supported = HashSet<Int>()
        for (src in sources) {
            val sx = GrowthNode.unpackX(src)
            val sy = GrowthNode.unpackY(src)
            val sz = GrowthNode.unpackZ(src)
            val wave = sourceWaves[src] ?: 0
            val reachableNow = BlockMechanics.computeFluidFlowSteps(
                sim.world, sx, sy, sz, flowRadius, wave, isPassable,
            ).keys
            supported.addAll(reachableNow)

            if (allowResumeExpand && wave >= 1) {
                val fullSteps = BlockMechanics.computeFluidFlowSteps(
                    sim.world, sx, sy, sz, flowRadius, maxWave, isPassable,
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
                if (minNewStep != Int.MAX_VALUE && (wave >= flowRadius || minNewStep <= wave)) {
                    sourceWaves[src] = (minNewStep - 1).coerceAtLeast(0)
                    anyRearmed = true
                }
            }
        }

        val toDry = flowing.filter { it !in supported }
        if (toDry.isNotEmpty()) {
            for (p in toDry) {
                val x = GrowthNode.unpackX(p)
                val y = GrowthNode.unpackY(p)
                val z = GrowthNode.unpackZ(p)
                if (sim.world.getBlock(x, y, z) == fluidId) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
                flowing.remove(p)
            }
            sim.saveDirty = true
        }
        return anyRearmed
    }

    fun updateWaterFlow(dt: Float) {
        updateSingleFluid(
            dt = dt,
            fluidId = BlockId.WATER,
            sources = sim.waterSources,
            flowing = sim.flowingWater,
            sourceWaves = sim.sourceWave,
            flowRadius = BlockMechanics.WATER_FLOW_RADIUS,
            maxWave = BlockMechanics.MAX_WATER_WAVE,
            spreadInterval = BlockMechanics.WATER_SPREAD_INTERVAL,
            isPassable = BlockMechanics::isWaterPassable,
            getTimer = { waterSpreadTimer },
            setTimer = { waterSpreadTimer = it },
        )
        updateSingleFluid(
            dt = dt,
            fluidId = BlockId.LAVA,
            sources = sim.lavaSources,
            flowing = sim.flowingLava,
            sourceWaves = sim.lavaSourceWave,
            flowRadius = BlockMechanics.LAVA_FLOW_RADIUS,
            maxWave = BlockMechanics.MAX_LAVA_WAVE,
            spreadInterval = BlockMechanics.LAVA_SPREAD_INTERVAL,
            isPassable = BlockMechanics::isLavaPassable,
            getTimer = { lavaSpreadTimer },
            setTimer = { lavaSpreadTimer = it },
        )
    }

    private fun updateSingleFluid(
        dt: Float,
        fluidId: Byte,
        sources: LinkedHashSet<Int>,
        flowing: LinkedHashSet<Int>,
        sourceWaves: HashMap<Int, Int>,
        flowRadius: Int,
        maxWave: Int,
        spreadInterval: Float,
        isPassable: (Byte) -> Boolean,
        getTimer: () -> Float,
        setTimer: (Float) -> Unit,
    ) {
        if (sources.isEmpty()) return
        val hasPending = sources.any { (sourceWaves[it] ?: maxWave) < maxWave }
        if (!hasPending) return

        var timer = getTimer() + dt
        var reactions = 0
        var changed = false
        while (timer >= spreadInterval) {
            timer -= spreadInterval
            var anyAdvanced = false
            for (src in sources.toList()) {
                val curWave = sourceWaves[src] ?: continue
                if (curWave >= maxWave) continue
                val sx = GrowthNode.unpackX(src)
                val sy = GrowthNode.unpackY(src)
                val sz = GrowthNode.unpackZ(src)
                if (sim.world.getBlock(sx, sy, sz) != fluidId) {
                    sources.remove(src)
                    sourceWaves.remove(src)
                    continue
                }
                val nextWave = curWave + 1
                val area = BlockMechanics.computeFluidFlowSteps(
                    sim.world, sx, sy, sz, flowRadius, nextWave, isPassable,
                )
                var hasNextRingCandidate = false
                for ((p, step) in area) {
                    if (p == src) continue
                    val x = GrowthNode.unpackX(p)
                    val y = GrowthNode.unpackY(p)
                    val z = GrowthNode.unpackZ(p)
                    val existing = sim.world.getBlock(x, y, z)
                    if (existing == BlockId.AIR || existing == BlockId.FIRE) {
                        sim.world.setBlock(x, y, z, fluidId)
                        val r = BlockMechanics.applyFluidReaction(sim.world, x, y, z, fluidId)
                        reactions += r
                        if (sim.world.getBlock(x, y, z) == fluidId) {
                            flowing.add(p)
                        } else {
                            flowing.remove(p)
                        }
                        if (r > 0) {
                            sim.spawnBlockParticles(
                                x + 0.5f,
                                y + 0.7f,
                                z + 0.5f,
                                BlockRegistry.get(BlockId.COBBLESTONE).sideTile,
                                6,
                                0.25f,
                            )
                        }
                        changed = true
                    }
                    if (step == nextWave) hasNextRingCandidate = true
                }
                sourceWaves[src] = if (hasNextRingCandidate) nextWave else maxWave
                if (hasNextRingCandidate) anyAdvanced = true
            }
            if (!anyAdvanced) break
        }
        setTimer(timer)

        if (reactions > 0) {
            sim.audio.playPlace()
            if (fluidId == BlockId.WATER) {
                // Clean up any lava source/stream converted into cobblestone by advancing water
                reconcileFluid(
                    fluidId = BlockId.LAVA,
                    sources = sim.lavaSources,
                    flowing = sim.flowingLava,
                    sourceWaves = sim.lavaSourceWave,
                    flowRadius = BlockMechanics.LAVA_FLOW_RADIUS,
                    maxWave = BlockMechanics.MAX_LAVA_WAVE,
                    isPassable = BlockMechanics::isLavaPassable,
                    allowResumeExpand = false,
                )
                sim.showToast(R.string.toast_water_lava_cobble, 0xFF38BDF8, fallback = "Water + Lava = Cobblestone!")
            } else {
                sim.showToast(R.string.toast_lava_water_cobble, 0xFFFB923C, fallback = "Lava + Water = Cobblestone!")
            }
        }
        if (changed) sim.saveDirty = true
    }
}
