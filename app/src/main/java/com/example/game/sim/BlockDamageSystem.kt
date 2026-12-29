package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaLootTables
import com.example.game.core.ContainerCoord
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import kotlin.math.floor
import kotlin.math.sqrt

/** Per-block accumulated damage entry keyed by world coordinate and guarded by blockId. */
data class BlockDamageEntry(
    val blockId: Byte,
    val damage: Float,
)

/** Result returned after applying damage to a block voxel. */
data class BlockDamageResult(
    val destroyed: Boolean,
    val currentDamage: Float,
    val maxDurability: Float,
    val fraction: Float,
    val blockId: Byte,
)

/** Result summary of a radial explosion applied to blocks and ground loot items. */
data class ExplosionSummary(
    val blocksDestroyed: Int,
    val blocksDamaged: Int,
    val itemsDestroyed: Int,
)

/**
 * Owns persistent per-block durability tracking across mining hits, bullets hitting glass,
 * and radial explosions that destroy close blocks/items and fall off smoothly with distance.
 */
internal class BlockDamageSystem(private val sim: GameSimulation) {
    companion object {
        const val HARDNESS_TO_HP_SCALE = 20f
        const val MIN_BLOCK_DURABILITY = 5f
    }

    /** Returns max durability HP for [blockId], or +Infinity if it cannot be damaged. */
    fun maxDurability(blockId: Byte): Float {
        if (isUnbreakable(blockId)) return Float.POSITIVE_INFINITY
        val def = BlockRegistry.get(blockId)
        if (def.hardness <= 0f) return Float.POSITIVE_INFINITY
        return (def.hardness * HARDNESS_TO_HP_SCALE).coerceAtLeast(MIN_BLOCK_DURABILITY)
    }

    fun isUnbreakable(blockId: Byte): Boolean = when (blockId) {
        BlockId.AIR,
        BlockId.WATER,
        BlockId.LAVA,
        BlockId.BEDROCK,
        BlockId.ALTAR_PEDESTAL,
        BlockId.PORTAL_FRAME,
        BlockId.PORTAL_VORTEX,
        BlockId.DRAGON_EGG -> true
        else -> false
    }

    /** Current accumulated damage HP on ([x], [y], [z]), pruning stale entries if blockId changed. */
    fun getDamage(x: Int, y: Int, z: Int): Float {
        if (!sim.world.inBounds(x, y, z)) return 0f
        val coord = ContainerCoord(x, y, z)
        val entry = sim.blockDamage[coord] ?: return 0f
        val current = sim.world.getBlock(x, y, z)
        if (current != entry.blockId || isUnbreakable(current)) {
            sim.blockDamage.remove(coord)
            return 0f
        }
        return entry.damage
    }

    /** Current damage fraction [0f..1f] on ([x], [y], [z]). */
    fun getDamageFraction(x: Int, y: Int, z: Int): Float {
        if (!sim.world.inBounds(x, y, z)) return 0f
        val bid = sim.world.getBlock(x, y, z)
        val maxHp = maxDurability(bid)
        if (!maxHp.isFinite()) return 0f
        return (getDamage(x, y, z) / maxHp).coerceIn(0f, 1f)
    }

    /** Current remaining durability HP on ([x], [y], [z]). */
    fun getRemainingDurability(x: Int, y: Int, z: Int): Float {
        if (!sim.world.inBounds(x, y, z)) return 0f
        val bid = sim.world.getBlock(x, y, z)
        val maxHp = maxDurability(bid)
        if (!maxHp.isFinite()) return Float.POSITIVE_INFINITY
        return (maxHp - getDamage(x, y, z)).coerceAtLeast(0f)
    }

    fun clearDamage(x: Int, y: Int, z: Int) {
        sim.blockDamage.remove(ContainerCoord(x, y, z))
    }

    fun clearAll() {
        sim.blockDamage.clear()
    }

    /**
     * Adds [amount] damage HP to ([x], [y], [z]). Optionally caps damage at [maxFractionCap]
     * (used for locked safes and insufficient tools so they scuff without breaking).
     * Does NOT destroy the block itself when [allowBreak] is false; callers decide break drops/effects.
     */
    fun applyDamage(
        x: Int,
        y: Int,
        z: Int,
        amount: Float,
        maxFractionCap: Float = 1f,
        allowBreak: Boolean = true,
    ): BlockDamageResult {
        if (!sim.world.inBounds(x, y, z) || amount <= 0f) {
            return BlockDamageResult(false, 0f, Float.POSITIVE_INFINITY, 0f, BlockId.AIR)
        }
        val bid = sim.world.getBlock(x, y, z)
        val maxHp = maxDurability(bid)
        if (!maxHp.isFinite()) {
            return BlockDamageResult(false, 0f, Float.POSITIVE_INFINITY, 0f, bid)
        }
        val coord = ContainerCoord(x, y, z)
        val prev = getDamage(x, y, z)
        val capHp = if (maxFractionCap < 1f) maxHp * maxFractionCap.coerceIn(0f, 1f) else maxHp
        val next = (prev + amount).coerceAtMost(capHp)
        val frac = (next / maxHp).coerceIn(0f, 1f)
        val destroyed = allowBreak && maxFractionCap >= 1f && next >= maxHp - 0.0001f
        if (destroyed) {
            sim.blockDamage.remove(coord)
        } else if (next > 0f) {
            sim.blockDamage[coord] = BlockDamageEntry(bid, next)
        }
        return BlockDamageResult(destroyed, if (destroyed) maxHp else next, maxHp, frac, bid)
    }

    /**
     * Computes radial falloff factor in [0f..1f]: strong at epicenter, diminishing smoothly toward [radius].
     */
    fun explosionFalloff(dist: Float, radius: Float): Float {
        if (radius <= 0f || dist >= radius) return 0f
        val norm = (1f - dist / radius).coerceIn(0f, 1f)
        return norm * norm * 0.45f + norm * 0.55f
    }

    /**
     * Applies radial explosive damage to blocks and ground loot items.
     * - Blocks near the center take heavy damage and shatter; outer blocks take less damage and persist cracks.
     * - Ground items inside [itemDestroyRadius] are destroyed; outer items are flung outward by the blast.
     * - Broken block drops inside [vaporizeDropRadius] are vaporized by the blast core.
     */
    fun applyExplosion(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        peakBlockDamage: Float,
        itemDestroyRadius: Float = radius * 0.55f,
        vaporizeDropRadius: Float = radius * 0.40f,
        protectCoreBlock: Boolean = true,
    ): ExplosionSummary {
        val minX = floor(cx - radius).toInt()
        val maxX = floor(cx + radius).toInt()
        val minY = floor(cy - radius).toInt()
        val maxY = floor(cy + radius).toInt()
        val minZ = floor(cz - radius).toInt()
        val maxZ = floor(cz + radius).toInt()

        val clearedCells = mutableListOf<Triple<Int, Int, Int>>()
        val destroyedBuildingCells = mutableListOf<Triple<Int, Int, Int>>()
        var blocksDestroyed = 0
        var blocksDamaged = 0
        var particleBudget = 42

        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (!sim.world.inBounds(x, y, z)) continue
            if (protectCoreBlock && x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) continue
            val bid = sim.world.getBlock(x, y, z)
            if (isUnbreakable(bid)) continue

            val dx = (x + 0.5f) - cx
            val dy = (y + 0.5f) - cy
            val dz = (z + 0.5f) - cz
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist >= radius) continue

            if (bid == BlockId.TNT) {
                sim.blockDamage.remove(ContainerCoord(x, y, z))
                sim.redstoneAndUtilitySystem.igniteTnt(x, y, z, fuseSeconds = 0.55f)
                continue
            }

            val falloff = explosionFalloff(dist, radius)
            val dmg = peakBlockDamage * falloff
            if (dmg <= 0.1f) continue

            val res = applyDamage(x, y, z, dmg)
            val def = BlockRegistry.get(bid)
            if (res.destroyed) {
                blocksDestroyed++
                val packed = GrowthNode.packCoord(x, y, z)
                if (BlockId.isPlayerStorageBlock(bid)) {
                    sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, x, y, z)
                }
                sim.growthNodes.remove(packed)
                sim.world.setBlock(x, y, z, BlockId.AIR)
                if (BlockId.isDoorBlock(bid)) {
                    sim.redstoneAndUtilitySystem.removePairedDoorHalf(x, y, z, bid)
                }
                if (BlockId.isForageBush(bid)) {
                    sim.bushRegrowthTimers.remove(GameSimulation.BushCoord(x, y, z))
                }
                if (sim.activeSignCoord == packed) sim.activeSignCoord = null
                clearedCells.add(Triple(x, y, z))
                if (BlockRegistry.isBuildingBlock(bid)) {
                    destroyedBuildingCells.add(Triple(x, y, z))
                }

                val vaporized = dist <= vaporizeDropRadius
                if (bid == BlockId.PAINTING) {
                    val variant = BlockOrientation.paintingVariant(sim.blockStates.remove(packed) ?: 0)
                    if (!vaporized) {
                        sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, ItemRegistry.paintingItemIdForVariant(variant), 1)
                    }
                } else {
                    sim.blockStates.remove(packed)
                    sim.signTexts.remove(packed)
                    if (!vaporized) {
                        val surviveChance = ((dist - vaporizeDropRadius) / (radius - vaporizeDropRadius).coerceAtLeast(0.5f))
                            .coerceIn(0.35f, 0.85f)
                        if (sim.rng.nextFloat() < surviveChance) {
                            if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                                val furnBp = com.example.game.core.CddaFurnitureCatalog.blueprintForBlock(bid)
                                if (furnBp != null) {
                                    for (d in furnBp.smashedDrops) {
                                        sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, d.itemId, d.count)
                                    }
                                } else {
                                    for (d in CddaLootTables.dismantleDropsFor(bid, sim.rng)) {
                                        sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, d.itemId, d.count)
                                    }
                                }
                            } else {
                                val out = BlockMechanics.resolveBlockHarvest(bid, ToolType.PICKAXE, ToolTier.STONE, 0, sim.rng)
                                for ((itemId, qty) in out.drops) {
                                    if (qty > 0) sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, itemId, qty)
                                }
                            }
                        }
                    }
                }
                if (particleBudget > 0) {
                    sim.spawnBlockParticles(x + 0.5f, y + 0.5f, z + 0.5f, def.sideTile, 3, def.emissive)
                    particleBudget -= 3
                }
                sim.redstoneAndUtilitySystem.pulseNearbySculk(x + 0.5f, y + 0.5f, z + 0.5f)
            } else {
                blocksDamaged++
                if (particleBudget > 0 && res.fraction >= 0.25f) {
                    sim.spawnBlockParticles(x + 0.5f, y + 0.5f, z + 0.5f, def.sideTile, 1, def.emissive)
                    particleBudget -= 1
                }
            }
        }

        // Destroy ground items close to the explosion and fling outer surviving items outward.
        var itemsDestroyed = 0
        val dropIt = sim.drops.iterator()
        while (dropIt.hasNext()) {
            val drop = dropIt.next()
            val dx = drop.x - cx
            val dy = drop.y - cy
            val dz = drop.z - cz
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist >= radius) continue
            if (dist <= itemDestroyRadius) {
                sim.spawnBlockParticles(drop.x, drop.y + 0.1f, drop.z, TileId.SWATCH_FIRE, 2, 0.8f)
                dropIt.remove()
                itemsDestroyed++
            } else {
                val safeDist = dist.coerceAtLeast(0.15f)
                val push = explosionFalloff(dist, radius) * 7.5f
                drop.vx += (dx / safeDist) * push
                drop.vy = maxOf(drop.vy, 2.4f + push * 0.45f)
                drop.vz += (dz / safeDist) * push
            }
        }

        if (clearedCells.isNotEmpty()) {
            val brokeUnsupported = sim.worldInteractionSystem.resolveSupportCascade(clearedCells) > 0
            if (brokeUnsupported) sim.redstoneAndUtilitySystem.recomputeRedstoneNetwork()
            sim.reconcileWaterFlow(allowResumeExpand = true)
        }
        if (destroyedBuildingCells.isNotEmpty()) {
            populateExplosionRubble(cx, cy, cz, radius, destroyedBuildingCells, protectCoreBlock)
            if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                val anchor = destroyedBuildingCells.first()
                sim.farmingAndFireSystem.checkStructuralCollapse(anchor.first, anchor.second, anchor.third)
            }
        }
        if (blocksDestroyed > 0 || blocksDamaged > 0 || itemsDestroyed > 0) {
            sim.saveDirty = true
        }
        return ExplosionSummary(blocksDestroyed, blocksDamaged, itemsDestroyed)
    }

    /**
     * Scatters varied cross-quad RUBBLE_PILE sprites on solid floors beneath and around
     * building blocks destroyed by an explosion.
     */
    private fun populateExplosionRubble(
        cx: Float,
        cy: Float,
        cz: Float,
        radius: Float,
        destroyedBuildingCells: List<Triple<Int, Int, Int>>,
        protectCoreBlock: Boolean,
    ) {
        fun trySettleRubbleAt(x: Int, startY: Int, z: Int): Boolean {
            val lowestY = (startY - 5).coerceAtLeast(sim.world.minY + 1)
            for (y in startY downTo lowestY) {
                if (!sim.world.inBounds(x, y, z) || !sim.world.inBounds(x, y - 1, z)) continue
                if (protectCoreBlock && x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) continue
                if (sim.world.getBlock(x, y, z) != BlockId.AIR) continue
                val below = sim.world.getBlock(x, y - 1, z)
                if (BlockRegistry.isSolid(below)) {
                    sim.world.setBlock(x, y, z, BlockId.RUBBLE_PILE)
                    return true
                }
            }
            return false
        }

        // Direct fallout beneath each destroyed building block
        for ((bx, by, bz) in destroyedBuildingCells) {
            if (sim.rng.nextFloat() < 0.62f) {
                trySettleRubbleAt(bx, by, bz)
            }
        }

        // Secondary radial debris scatter across nearby open solid floors
        val scatterRadius = radius * 0.85f
        val minX = floor(cx - scatterRadius).toInt()
        val maxX = floor(cx + scatterRadius).toInt()
        val baseY = floor(cy).toInt()
        val minZ = floor(cz - scatterRadius).toInt()
        val maxZ = floor(cz + scatterRadius).toInt()
        val maxExtras = minOf(8, destroyedBuildingCells.size * 2)
        var placedExtras = 0
        for (z in minZ..maxZ) for (x in minX..maxX) {
            if (placedExtras >= maxExtras) return
            val dx = (x + 0.5f) - cx
            val dz = (z + 0.5f) - cz
            if (dx * dx + dz * dz > scatterRadius * scatterRadius) continue
            if (sim.rng.nextFloat() < 0.24f) {
                if (trySettleRubbleAt(x, (baseY + 2).coerceAtMost(sim.world.maxY), z)) {
                    placedExtras++
                }
            }
        }
    }

    /**
     * Handles a bullet or pellet impacting a glass block at ([bx], [by], [bz]).
     * Returns true if the block was glass and absorbed damage (whether cracked or shattered).
     */
    fun applyProjectileHitToGlass(bx: Int, by: Int, bz: Int, damage: Float): Boolean {
        if (!sim.world.inBounds(bx, by, bz)) return false
        val bid = sim.world.getBlock(bx, by, bz)
        if (!BlockRegistry.isGlassBlock(bid)) return false
        val def = BlockRegistry.get(bid)
        val res = applyDamage(bx, by, bz, damage)
        if (res.destroyed) {
            sim.audio.playBreak(def.sound)
            sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 12, def.emissive)
            sim.zombieAndStealthSystem.emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, 55f)
            val packed = GrowthNode.packCoord(bx, by, bz)
            sim.growthNodes.remove(packed)
            sim.blockStates.remove(packed)
            sim.signTexts.remove(packed)
            sim.world.setBlock(bx, by, bz, BlockId.AIR)
            if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                val matDrops = CddaLootTables.dismantleDropsFor(bid, sim.rng)
                for (d in matDrops) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.5f, bz + 0.5f, d.itemId, d.count)
                }
            } else {
                val out = BlockMechanics.resolveBlockHarvest(bid, ToolType.NONE, ToolTier.HAND, 0, sim.rng)
                for ((itemId, qty) in out.drops) {
                    if (qty > 0) sim.spawnLootDrop(bx + 0.5f, by + 0.5f, bz + 0.5f, itemId, qty)
                }
            }
            sim.worldInteractionSystem.resolveSupportCascade(listOf(Triple(bx, by, bz)))
            sim.reconcileWaterFlow(allowResumeExpand = true)
            sim.redstoneAndUtilitySystem.pulseNearbySculk(bx + 0.5f, by + 0.5f, bz + 0.5f)
            sim.saveDirty = true
        } else {
            sim.audio.playHit(def.sound)
            sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 5, def.emissive)
            sim.zombieAndStealthSystem.emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, 34f)
        }
        return true
    }
}
