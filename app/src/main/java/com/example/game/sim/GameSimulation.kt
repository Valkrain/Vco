package com.example.game.sim

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ActiveBossHud
import com.example.game.core.AnimalKind
import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.BossAttackKind
import com.example.game.core.BossDef
import com.example.game.core.BossProgressRecord
import com.example.game.core.CameraMode
import com.example.game.core.CommandBus
import com.example.game.core.ContextActionKind
import com.example.game.core.ContextActionPrompt
import com.example.game.core.DragonHud
import com.example.game.core.GameCommand
import com.example.game.core.GrowthNodeSave
import com.example.game.core.HudSnapshot
import com.example.game.core.HudToast
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TouchInputMath
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.RecipeIngredient
import com.example.game.core.SaveSnapshot
import com.example.game.core.TileId
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WaterFlowSave
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class LootDrop(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val itemId: Int, val count: Int,
    var age: Float = 0f,
    var active: Boolean = true,
)

class Particle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var size: Float, var life: Float, var maxLife: Float,
    val tileId: Int, val emissive: Float = 0f,
)

class Projectile(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var damage: Float, var life: Float,
    val tileId: Int,
    val fromPlayer: Boolean = false,
    val gravity: Float = 0f,
)

class ShockwaveRing(
    var x: Float, var y: Float, var z: Float,
    var radius: Float, var maxRadius: Float,
    var damage: Float, var hitPlayer: Boolean = false,
    val colorR: Float, val colorG: Float, val colorB: Float,
)

class ActiveBossState(
    val def: BossDef,
    var x: Float, var y: Float, var z: Float,
    var yaw: Float,
    var hp: Float,
    var attackTimer: Float = 2.6f,
    var hitFlash: Float = 0f,
    var walkAnim: Float = 0f,
    var swingAnim: Float = 0f,
    var spawnTimeMs: Long = System.currentTimeMillis(),
)

class PassiveAnimalEntityState(
    val id: Int,
    val kind: AnimalKind,
    var x: Float, var y: Float, var z: Float,
    var yaw: Float,
    var hp: Float = 8f,
    var walkTimer: Float = 1.5f,
    var walkDirX: Float = 0f,
    var walkDirZ: Float = 0f,
    var animPhase: Float = 0f,
    var fedTimer: Float = 0f,
    var produceTimer: Float = 22f,
    var hitFlash: Float = 0f,
)

class GrowthNode(
    val x: Int, val y: Int, val z: Int,
    var blockId: Byte,
    var age: Float = 0f,
) {
    fun packedCoord(): Int = packCoord(x, y, z)
    companion object {
        fun packCoord(x: Int, y: Int, z: Int): Int =
            ((x + 64) and 0xFF) or (((y + 64) and 0xFF) shl 8) or (((z + 64) and 0xFF) shl 16)
        fun unpackX(p: Int): Int = (p and 0xFF) - 64
        fun unpackY(p: Int): Int = ((p shr 8) and 0xFF) - 64
        fun unpackZ(p: Int): Int = ((p shr 16) and 0xFF) - 64
    }
}

class EndCrystalState(
    val x: Float, val y: Float, val z: Float,
    var alive: Boolean = true,
    var hitFlash: Float = 0f,
)

class ActiveDragonState(
    var x: Float, var y: Float, var z: Float,
    var yaw: Float = 0f,
    var hp: Float = 760f,
    val maxHp: Float = 760f,
    var orbitAngle: Float = 0f,
    var wingPhase: Float = 0f,
    var attackTimer: Float = 3.2f,
    var diving: Boolean = false,
    var diveTimer: Float = 0f,
    var hitFlash: Float = 0f,
    var spawnTimeMs: Long = System.currentTimeMillis(),
    val crystals: List<EndCrystalState> = listOf(
        EndCrystalState(-9f, 5.2f, -9f),
        EndCrystalState(9f, 5.2f, -9f),
        EndCrystalState(-9f, 5.2f, 9f),
        EndCrystalState(9f, 5.2f, 9f),
    ),
)

/**
 * Pure GL-thread owned 60 Hz simulation engine.
 * Supports Classic vs Forgiving One Block modes, 8 classic biomes (150-500 quotas),
 * passive farm animals, sapling/wheat farming, Water/Lava cobblestone generation,
 * 5 repeatable Boss Altar waves, and the End Portal Ender Void Dragon finale.
 */
class GameSimulation(
    val input: InputState,
    val commands: CommandBus,
    private val audio: ProceduralAudioEngine,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onRequestSave: (SaveSnapshot) -> Unit,
    private val onRequestClearSave: () -> Unit,
    private val onRequestOpenCraft: () -> Unit = {},
    private val onRequestOpenFurnace: () -> Unit = {},
) {
    companion object {
        const val MAX_ANIMALS = 16
        const val STAND_HEIGHT = 1.72f
        const val CROUCH_HEIGHT = 1.44f // fits cleanly inside 1.5-block-high spaces
        const val STAND_EYE_OFFSET = 1.56f
        const val CROUCH_EYE_OFFSET = 1.24f // sharper upward angle under overhangs
        const val MAX_PITCH_DEG = 89f
        const val PLACE_REPEAT_INTERVAL = 0.20f
        const val PLAYER_HALF_WIDTH = 0.30f
        const val SNEAK_EDGE_OVERHANG = 0.29f // strictly <= PLAYER_HALF_WIDTH so feet stay grounded at edges

        /** True for blocks with normal tap behaviors that crouching with a block bypasses. */
        fun isInteractiveBlock(blockId: Byte): Boolean =
            blockId == BlockId.ALTAR_PEDESTAL ||
                blockId == BlockId.PORTAL_FRAME ||
                blockId == BlockId.PORTAL_VORTEX ||
                blockId == BlockId.CRAFT_TABLE ||
                blockId == BlockId.FURNACE ||
                blockId == BlockId.BONUS_CHEST

        /** Calculates one growth tick step: water accelerates crops (3.0x) but never accelerates saplings (1.0x). */
        fun growthRateMultiplier(blockId: Byte, nearWater: Boolean): Float =
            if (!BlockRegistry.isSaplingBlock(blockId) && nearWater) 3.0f else 1.0f

        /** True when crouching + holding a placeable block should place onto the block face instead of triggering it. */
        fun shouldBypassInteract(isSneaking: Boolean, targetBlockId: Byte, heldPlaceBlockId: Byte): Boolean =
            isSneaking && heldPlaceBlockId != BlockId.AIR && isInteractiveBlock(targetBlockId)

        /** True if any of the 6 orthogonal neighbor blocks are solid. */
        fun hasSolidNeighbor(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
            BlockRegistry.isSolid(world.getBlock(x + 1, y, z)) ||
                BlockRegistry.isSolid(world.getBlock(x - 1, y, z)) ||
                BlockRegistry.isSolid(world.getBlock(x, y + 1, z)) ||
                BlockRegistry.isSolid(world.getBlock(x, y - 1, z)) ||
                BlockRegistry.isSolid(world.getBlock(x, y, z + 1)) ||
                BlockRegistry.isSolid(world.getBlock(x, y, z - 1))

        /**
         * When crouched and aiming into empty air (no solid face hit), locates the nearest
         * valid empty air cell adjacent to a solid block along the aim ray, or directly in front
         * at floor level beneath the player's feet for seamless Bedrock-style edge bridging.
         */
        fun findAdjacentAirBridgeTarget(
            world: WorldGrid,
            ox: Float, oy: Float, oz: Float,
            dx: Float, dy: Float, dz: Float,
            playerX: Float, playerY: Float, playerZ: Float,
            playerHeight: Float = CROUCH_HEIGHT,
            maxDist: Float = 4.6f,
        ): Triple<Int, Int, Int>? {
            val hw = 0.28f
            fun overlapsPlayer(bx: Int, by: Int, bz: Int): Boolean =
                playerX + hw > bx && playerX - hw < bx + 1f &&
                    playerY + playerHeight > by && playerY + 0.04f < by + 1f &&
                    playerZ + hw > bz && playerZ - hw < bz + 1f

            val step = 0.20f
            var t = 0.45f
            var prevX = Int.MIN_VALUE; var prevY = Int.MIN_VALUE; var prevZ = Int.MIN_VALUE
            while (t <= maxDist) {
                val wx = floor(ox + dx * t).toInt()
                val wy = floor(oy + dy * t).toInt()
                val wz = floor(oz + dz * t).toInt()
                if ((wx != prevX || wy != prevY || wz != prevZ) && WorldGrid.inBounds(wx, wy, wz)) {
                    prevX = wx; prevY = wy; prevZ = wz
                    if (world.getBlock(wx, wy, wz) == BlockId.AIR &&
                        hasSolidNeighbor(world, wx, wy, wz) &&
                        !overlapsPlayer(wx, wy, wz) &&
                        !(wx == WorldGrid.CORE_X && wy == WorldGrid.CORE_Y && wz == WorldGrid.CORE_Z)
                    ) {
                        return Triple(wx, wy, wz)
                    }
                }
                t += step
            }

            // Fallback: check the empty floor-level block right in front of the player
            val horizLen = sqrt(dx * dx + dz * dz)
            if (horizLen > 0.05f && dy <= 0.20f) {
                val fx = dx / horizLen
                val fz = dz / horizLen
                val baseY = floor(playerY - 0.5f).toInt()
                val footX = floor(playerX).toInt()
                val footZ = floor(playerZ).toInt()
                val stepX = if (abs(fx) >= abs(fz)) (if (fx >= 0f) 1 else -1) else 0
                val stepZ = if (abs(fz) > abs(fx)) (if (fz >= 0f) 1 else -1) else 0
                val tx = footX + stepX
                val tz = footZ + stepZ
                if (WorldGrid.inBounds(tx, baseY, tz) &&
                    world.getBlock(tx, baseY, tz) == BlockId.AIR &&
                    hasSolidNeighbor(world, tx, baseY, tz) &&
                    !overlapsPlayer(tx, baseY, tz) &&
                    !(tx == WorldGrid.CORE_X && baseY == WorldGrid.CORE_Y && tz == WorldGrid.CORE_Z)
                ) {
                    return Triple(tx, baseY, tz)
                }
            }
            return null
        }

        /** Shared reaction helper used by both simulation and JVM tests. */
        fun applyFluidReaction(world: WorldGrid, x: Int, y: Int, z: Int, placedFluid: Byte): Int {
            var formed = 0
            val neighbors = arrayOf(
                intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
                intArrayOf(0, 1, 0), intArrayOf(0, -1, 0),
                intArrayOf(0, 0, 1), intArrayOf(0, 0, -1),
            )
            for (n in neighbors) {
                val nx = x + n[0]; val ny = y + n[1]; val nz = z + n[2]
                val nb = world.getBlock(nx, ny, nz)
                if (placedFluid == BlockId.WATER && nb == BlockId.LAVA) {
                    world.setBlock(nx, ny, nz, BlockId.COBBLESTONE)
                    formed++
                } else if (placedFluid == BlockId.WATER && nb == BlockId.FIRE) {
                    world.setBlock(nx, ny, nz, BlockId.AIR)
                    formed++
                } else if (placedFluid == BlockId.LAVA && nb == BlockId.WATER) {
                    world.setBlock(x, y, z, BlockId.COBBLESTONE)
                    formed++
                    break
                }
            }
            return formed
        }

        const val WATER_FLOW_RADIUS = 8
        const val WATER_SPREAD_INTERVAL = 0.14f

        private val CARDINAL_OFFSETS = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1),
        )

        /** Returns true if flowing water can enter and pass through this block type. */
        fun isWaterPassable(blockId: Byte): Boolean =
            blockId == BlockId.AIR || blockId == BlockId.WATER || blockId == BlockId.FIRE ||
                blockId == BlockId.SEAGRASS || blockId == BlockId.KELP

        /** Returns true if Cactus can be placed at (x, y, z): requires Sand, Red Sand, or Cactus directly underneath. */
        fun canPlaceCactus(world: WorldGrid, x: Int, y: Int, z: Int): Boolean {
            if (!WorldGrid.inBounds(x, y, z)) return false
            val below = world.getBlock(x, y - 1, z)
            return below == BlockId.SAND || below == BlockId.RED_SAND || below == BlockId.CACTUS
        }

        /** Returns true if Sugar Cane can be placed at (x, y, z): stacked on Sugar Cane, or on soil/sand adjacent to Water. */
        fun canPlaceSugarCane(world: WorldGrid, x: Int, y: Int, z: Int): Boolean {
            if (!WorldGrid.inBounds(x, y, z)) return false
            val below = world.getBlock(x, y - 1, z)
            if (below == BlockId.SUGAR_CANE) return true
            val validSoil = below == BlockId.DIRT || below == BlockId.GRASS ||
                below == BlockId.SAND || below == BlockId.RED_SAND || below == BlockId.MUD
            if (!validSoil) return false
            return CARDINAL_OFFSETS.any { (dx, dz) ->
                world.getBlock(x + dx, y - 1, z + dz) == BlockId.WATER
            }
        }

        /**
         * Probabilistically sprouts a non-solid surface plant on top of an eligible non-core cell.
         * Never modifies the One Block core at (CORE_X, CORE_Y, CORE_Z) or protected water sources.
         */
        fun trySproutSurfaceFlora(
            world: WorldGrid,
            rng: Random,
            waterSources: Set<Int> = emptySet(),
            chance: Float = 0.22f,
            radius: Int = 8,
        ): Pair<Int, Byte>? {
            if (rng.nextFloat() >= chance) return null
            val candidates = mutableListOf<Pair<Int, Byte>>()
            for (z in -radius..radius) {
                for (x in -radius..radius) {
                    if (x == WorldGrid.CORE_X && z == WorldGrid.CORE_Z) continue
                    for (y in 0..4) {
                        val surface = world.getBlock(x, y, z)
                        val aboveY = y + 1
                        if (!WorldGrid.inBounds(x, aboveY, z)) continue
                        if (x == WorldGrid.CORE_X && aboveY == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) continue
                        val above = world.getBlock(x, aboveY, z)
                        val abovePacked = GrowthNode.packCoord(x, aboveY, z)
                        when {
                            above == BlockId.AIR && surface == BlockId.GRASS -> {
                                val plant = when (rng.nextInt(4)) {
                                    0 -> BlockId.SHORT_GRASS
                                    1 -> BlockId.FERN
                                    2 -> BlockId.POPPY
                                    else -> BlockId.DANDELION
                                }
                                candidates.add(abovePacked to plant)
                            }
                            above == BlockId.AIR && (surface == BlockId.PODZOL || surface == BlockId.MYCELIUM || surface == BlockId.MOSS) -> {
                                candidates.add(abovePacked to BlockId.RED_MUSHROOM)
                            }
                            above == BlockId.WATER && abovePacked !in waterSources && BlockRegistry.isSolid(surface) -> {
                                val plant = if (rng.nextBoolean()) BlockId.SEAGRASS else BlockId.KELP
                                candidates.add(abovePacked to plant)
                            }
                        }
                    }
                }
            }
            if (candidates.isEmpty()) return null
            val chosen = candidates[rng.nextInt(candidates.size)]
            world.setBlock(GrowthNode.unpackX(chosen.first), GrowthNode.unpackY(chosen.first), GrowthNode.unpackZ(chosen.first), chosen.second)
            return chosen
        }

        /**
         * 4-directional BFS on the source's horizontal plane (y = sourceY) constrained to a true
         * circular radius (dx^2 + dz^2 <= maxRadius^2). Cardinal streams reach up to maxRadius tiles
         * and spread outward to fill the circle, stopping cleanly at any solid block or wall.
         */
        fun computeWaterFlowArea(
            world: WorldGrid,
            sourceX: Int,
            sourceY: Int,
            sourceZ: Int,
            maxRadius: Int = WATER_FLOW_RADIUS,
            maxRing: Int = maxRadius,
        ): Set<Int> {
            val result = LinkedHashSet<Int>()
            if (!WorldGrid.inBounds(sourceX, sourceY, sourceZ)) return result
            val maxDistSq = maxRadius * maxRadius
            val queue = ArrayDeque<Int>()
            val startPacked = GrowthNode.packCoord(sourceX, sourceY, sourceZ)
            result.add(startPacked)
            queue.add(startPacked)

            while (queue.isNotEmpty()) {
                val cur = queue.removeFirst()
                val cx = GrowthNode.unpackX(cur)
                val cz = GrowthNode.unpackZ(cur)
                for (off in CARDINAL_OFFSETS) {
                    val nx = cx + off[0]
                    val nz = cz + off[1]
                    if (!WorldGrid.inBounds(nx, sourceY, nz)) continue
                    val dx = nx - sourceX
                    val dz = nz - sourceZ
                    val distSq = dx * dx + dz * dz
                    if (distSq > maxDistSq) continue
                    val ring = ceil(sqrt(distSq.toDouble())).toInt()
                    if (ring > maxRing) continue
                    val np = GrowthNode.packCoord(nx, sourceY, nz)
                    if (np in result) continue
                    if (!isWaterPassable(world.getBlock(nx, sourceY, nz))) continue
                    result.add(np)
                    queue.add(np)
                }
            }
            return result
        }

        /** Immediately floods all reachable tiles within the circular radius from (sourceX, sourceY, sourceZ). */
        fun applyWaterFlow(
            world: WorldGrid,
            sourceX: Int,
            sourceY: Int,
            sourceZ: Int,
            maxRadius: Int = WATER_FLOW_RADIUS,
        ): Int {
            val area = computeWaterFlowArea(world, sourceX, sourceY, sourceZ, maxRadius, maxRadius)
            val sourcePacked = GrowthNode.packCoord(sourceX, sourceY, sourceZ)
            var placed = 0
            for (packed in area) {
                if (packed == sourcePacked) continue
                val x = GrowthNode.unpackX(packed)
                val y = GrowthNode.unpackY(packed)
                val z = GrowthNode.unpackZ(packed)
                val existing = world.getBlock(x, y, z)
                if (existing == BlockId.AIR || existing == BlockId.FIRE) {
                    world.setBlock(x, y, z, BlockId.WATER)
                    applyFluidReaction(world, x, y, z, BlockId.WATER)
                    placed++
                }
            }
            return placed
        }

        data class HarvestOutcome(
            val drops: List<Pair<Int, Int>>,
            val xp: Int,
            val replaceWithBlock: Byte = BlockId.AIR,
            val missingToolHint: String? = null,
        )

        fun isToolSufficient(def: BlockDef, toolType: ToolType, toolTier: ToolTier): Boolean =
            def.requiredTool == ToolType.NONE ||
                (toolType == def.requiredTool && toolTier.level >= def.minToolTier.level)

        fun applyFortuneQty(baseQty: Int, fortuneLevel: Int, maxCap: Int, rng: Random): Int {
            if (fortuneLevel <= 0 || baseQty <= 0) return baseQty
            val bonus = if (baseQty == 1) {
                val roll = rng.nextInt(fortuneLevel + 2) - 1
                if (roll < 0) 0 else roll
            } else {
                rng.nextInt(0, fortuneLevel + 2)
            }
            return (baseQty + bonus).coerceAtMost(maxCap)
        }

        /** Authentic Minecraft Overworld natural block harvesting & drop resolver. */
        fun resolveBlockHarvest(
            blockId: Byte,
            toolType: ToolType,
            toolTier: ToolTier,
            enchant: Int,
            rng: Random,
        ): HarvestOutcome {
            val def = BlockRegistry.get(blockId)
            val silk = ToolEnchant.isSilkTouch(enchant)
            val fortune = ToolEnchant.fortuneLevel(enchant)
            val sufficient = isToolSufficient(def, toolType, toolTier)

            if (!sufficient) {
                return if (def.wrongToolDropItemId > 0 && def.wrongToolDropCount > 0) {
                    HarvestOutcome(listOf(def.wrongToolDropItemId to def.wrongToolDropCount), def.xpDrop / 2)
                } else {
                    val reqName = if (def.minToolTier == ToolTier.HAND || def.minToolTier == ToolTier.WOOD) {
                        def.requiredTool.name.lowercase().replaceFirstChar { it.uppercase() }
                    } else {
                        "${def.minToolTier.label} ${def.requiredTool.name.lowercase().replaceFirstChar { it.uppercase() }}"
                    }
                    HarvestOutcome(emptyList(), 0, missingToolHint = "Requires $reqName!")
                }
            }

            // Special case: Leaves require Shears or Silk Touch for leaf block; otherwise drop matching species sapling/sticks/apples
            if (BlockRegistry.isLeafBlock(blockId)) {
                return if (toolType == ToolType.SHEARS || silk) {
                    HarvestOutcome(listOf(blockId.toInt() to 1), 0)
                } else {
                    val out = mutableListOf<Pair<Int, Int>>()
                    if (rng.nextFloat() < 0.14f) out.add(BlockRegistry.saplingItemForLeaves(blockId) to 1)
                    if (rng.nextFloat() < 0.10f) out.add(ItemId.STICK to 1)
                    if (rng.nextFloat() < 0.08f) out.add(ItemId.APPLE to 1)
                    HarvestOutcome(out, def.xpDrop)
                }
            }

            // Special case: Short Grass drops itself with Shears/Silk Touch, else chance for Wheat Seeds
            if (blockId == BlockId.SHORT_GRASS) {
                return if (toolType == ToolType.SHEARS || silk) {
                    HarvestOutcome(listOf(blockId.toInt() to 1), 0)
                } else {
                    val out = if (rng.nextFloat() < 0.18f) listOf(ItemId.WHEAT_SEEDS to 1) else emptyList()
                    HarvestOutcome(out, 0)
                }
            }

            // Special case: Amethyst Cluster drops 4 shards w/ Pickaxe, 2 by hand/wrong tool, self w/ Silk Touch
            if (blockId == BlockId.AMETHYST_CLUSTER) {
                if (silk && toolType == ToolType.PICKAXE) {
                    return HarvestOutcome(listOf(blockId.toInt() to 1), 0)
                }
                if (toolType != ToolType.PICKAXE) {
                    return HarvestOutcome(listOf(ItemId.AMETHYST_SHARD to 2), def.xpDrop / 2)
                }
                val qty = applyFortuneQty(4, fortune, 16, rng)
                return HarvestOutcome(listOf(ItemId.AMETHYST_SHARD to qty), def.xpDrop)
            }

            // Special case: Gravel drops 10% Flint (100% w/ Fortune III), or self with Silk Touch
            if (blockId == BlockId.GRAVEL) {
                if (silk) return HarvestOutcome(listOf(BlockId.GRAVEL.toInt() to 1), 0)
                val flintChance = when (fortune) {
                    1 -> 0.14f
                    2 -> 0.25f
                    3 -> 1.0f
                    else -> 0.10f
                }
                val drop = if (rng.nextFloat() < flintChance) ItemId.FLINT else BlockId.GRAVEL.toInt()
                return HarvestOutcome(listOf(drop to 1), def.xpDrop)
            }

            // Special case: Ice turns to Water when broken without Silk Touch
            if (blockId == BlockId.ICE) {
                return if (silk) {
                    HarvestOutcome(listOf(BlockId.ICE.toInt() to 1), 0)
                } else {
                    HarvestOutcome(emptyList(), 0, replaceWithBlock = BlockId.WATER)
                }
            }

            // Silk Touch returns the block itself whenever enabled
            if (silk && def.silkTouchDropsSelf) {
                return HarvestOutcome(listOf(blockId.toInt() to 1), 0)
            }

            // Blocks that drop nothing without Silk Touch (Packed Ice, Blue Ice, Sculk -> XP only)
            if (def.noDropWithoutSilk) {
                return HarvestOutcome(emptyList(), def.xpDrop)
            }

            if (def.dropItemId <= 0) {
                return HarvestOutcome(emptyList(), def.xpDrop)
            }

            val baseQty = if (def.dropMax > def.dropMin) rng.nextInt(def.dropMin, def.dropMax + 1) else def.dropMin
            val maxCap = if (blockId == BlockId.MELON) 9 else maxOf(baseQty * (fortune + 1), def.dropMax + fortune * 3)
            val finalQty = if (def.fortuneAffected) applyFortuneQty(baseQty, fortune, maxCap, rng) else baseQty
            val drops = mutableListOf<Pair<Int, Int>>()
            if (finalQty > 0) drops.add(def.dropItemId to finalQty)
            if (blockId == BlockId.WHEAT_3) {
                drops.add(ItemId.WHEAT_SEEDS to (1 + rng.nextInt(2)))
            }
            return HarvestOutcome(drops, def.xpDrop)
        }

        /** Drops a single gravity-affected block downward until it rests on a solid block or falls into the void. */
        fun applyGravityAt(world: WorldGrid, x: Int, y: Int, z: Int): Int {
            if (!WorldGrid.inBounds(x, y, z)) return y
            if (x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) return y
            val id = world.getBlock(x, y, z)
            if (!BlockRegistry.get(id).gravity) return y
            var targetY = y
            while (targetY > WorldGrid.WORLD_MIN_Y && !BlockRegistry.isSolid(world.getBlock(x, targetY - 1, z))) {
                targetY--
            }
            if (targetY == y) return y
            world.setBlock(x, y, z, BlockId.AIR)
            if (targetY > WorldGrid.WORLD_MIN_Y || BlockRegistry.isSolid(world.getBlock(x, targetY - 1, z))) {
                world.setBlock(x, targetY, z, id)
                return targetY
            }
            return Int.MIN_VALUE // fell into the void
        }

        /** Cascades gravity upward above a newly vacated cell. */
        fun applyGravityAbove(world: WorldGrid, x: Int, startY: Int, z: Int) {
            var cy = startY + 1
            while (cy <= WorldGrid.WORLD_MAX_Y) {
                val id = world.getBlock(x, cy, z)
                if (!BlockRegistry.get(id).gravity) break
                applyGravityAt(world, x, cy, z)
                cy++
            }
        }
    }

    val world = WorldGrid()
    val slots: Array<InventorySlot> = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
    val bossProgress: Array<BossProgressRecord> = Array(5) { BossProgressRecord(it) }

    val drops = mutableListOf<LootDrop>()
    val particles = ArrayList<Particle>(256)
    val projectiles = mutableListOf<Projectile>()
    val shockwaves = mutableListOf<ShockwaveRing>()
    val animals = mutableListOf<PassiveAnimalEntityState>()
    val growthNodes = LinkedHashMap<Int, GrowthNode>()

    // Active player-placed water sources and their flowing horizontal circle tiles
    val waterSources = LinkedHashSet<Int>()
    val flowingWater = LinkedHashSet<Int>()
    private val sourceWave = HashMap<Int, Int>()
    private var waterSpreadTimer = 0f

    var activeBoss: ActiveBossState? = null
    var activeDragon: ActiveDragonState? = null
    var targetHit: RaycastHit? = null
    private var nextAnimalId = 1

    // Furnace smelting/cooking state
    var activeFurnaceRecipeId: String? = null
    var furnaceElapsed: Float = 0f
    var furnaceFuelCharges: Int = 0

    // Player state
    var playerX = 0.5f
    var playerY = 1.05f
    var playerZ = 0.5f
    var velX = 0f
    var velY = 0f
    var velZ = 0f
    var yaw = 0f
    var pitch = -28f
    var onGround = false
    var coyoteTimer = 0f
    var jumpBuffer = 0f
    var walkBobPhase = 0f
    var walkAmount = 0f
    var swingProgress = 0f
    var miningHitSoundTimer = 0f
    var attackCooldown = 0f
    var bowCooldown = 0f
    var invulnTimer = 0f
    var screenShake = 0f

    // Player stats & settings
    var loaded = false
    var hasExistingSave = false
    var worldMode: WorldMode = WorldMode.FORGIVING
    var blocksMined = 0
    var phaseIndex = 0
    var islandTier = 0
    var dayTime = 0.22f
    var health = 20f
    var maxHealth = 20f
    var hunger = 20f
    var xp = 0
    var level = 1
    var selectedHotbarIndex = 0
    var cameraMode = CameraMode.FIRST_PERSON
    var autoJump = true
    var lookSensitivity = 0.24f
    var fov = 72f
    var soundEnabled = true
    var showFps = true
    var coreBlockId: Byte = BlockId.GRASS

    // End Portal & Dragon progression
    var portalUnlocked = false
    var portalEyesSocketed = 0
    var portalActive = false
    var dragonDefeatedCount = 0
    var dragonBestTimeMs = 0L
    var showVictoryBanner = false

    // Break & place hold tracking
    private var breakingX = 0
    private var breakingY = -99
    private var breakingZ = 0
    var breakProgress = 0f
    private var placeHoldTimer = 0f
    var bridgePreviewTarget: Triple<Int, Int, Int>? = null

    // Latest inverse view-projection matrix from VoxelRenderer for Tap-to-Interact rays
    private val renderInvVp = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
    private var inWaterNow = false

    fun setRenderInvViewProj(invVp: FloatArray) {
        System.arraycopy(invVp, 0, renderInvVp, 0, 16)
    }

    // Visual pulses
    var worldTime = 0f
    var hitFlashAlpha = 0f
    var voidRescueAlpha = 0f
    var bossSkyBlend = 0f
    var endSkyBlend = 0f
    var fpsCurrent = 60

    // Timers
    private var hudAccum = 0f
    private var autoSaveTimer = 0f
    private var saveDirty = false
    private var hungerTimer = 0f
    private var toastIdCounter = 1L
    private var currentToast: HudToast? = null
    private var toastTimer = 0f
    private var rng = Random(System.currentTimeMillis())

    init {
        initNewWorld(mode = WorldMode.FORGIVING, saveNow = false)
    }

    fun initNewWorld(mode: WorldMode, saveNow: Boolean) {
        worldMode = mode
        blocksMined = 0
        phaseIndex = 0
        islandTier = 0
        dayTime = 0.22f
        coreBlockId = BlockId.GRASS
        portalUnlocked = false
        portalEyesSocketed = 0
        portalActive = false
        dragonDefeatedCount = 0
        dragonBestTimeMs = 0L
        showVictoryBanner = false
        world.generateStarterIsland(coreBlockId, mode)

        for (i in slots.indices) slots[i] = InventorySlot()
        InventoryOps.addItem(slots, ItemId.WOOD_PICKAXE, 1)
        InventoryOps.addItem(slots, ItemId.WOOD_SWORD, 1)
        InventoryOps.addItem(slots, ItemId.APPLE, 4)
        if (mode == WorldMode.FORGIVING) {
            InventoryOps.addItem(slots, BlockId.OAK_PLANKS.toInt(), 8)
            InventoryOps.addItem(slots, ItemId.WHEAT_SEEDS, 2)
        } else {
            // Classic starts lean: wooden pick, sword, apples, and sneak auto-hinted!
            InventoryOps.addItem(slots, BlockId.OAK_PLANKS.toInt(), 2)
        }

        for (i in bossProgress.indices) bossProgress[i] = BossProgressRecord(i)
        activeBoss = null
        activeDragon = null
        drops.clear()
        particles.clear()
        projectiles.clear()
        shockwaves.clear()
        animals.clear()
        growthNodes.clear()
        waterSources.clear()
        flowingWater.clear()
        sourceWave.clear()
        waterSpreadTimer = 0f
        nextAnimalId = 1
        activeFurnaceRecipeId = null
        furnaceElapsed = 0f
        furnaceFuelCharges = 0

        playerX = 0.5f
        playerY = 1.05f
        playerZ = if (mode == WorldMode.CLASSIC) 0.5f else 1.35f
        velX = 0f; velY = 0f; velZ = 0f
        yaw = 0f
        pitch = if (mode == WorldMode.CLASSIC) -65f else -20f
        input.isSneaking = (mode == WorldMode.CLASSIC)
        health = 20f; maxHealth = 20f; hunger = 20f
        xp = 0; level = 1
        selectedHotbarIndex = 0
        breakProgress = 0f
        hitFlashAlpha = 0f
        voidRescueAlpha = 0f

        if (saveNow) {
            hasExistingSave = true
            saveDirty = true
            emitSaveSnapshot()
        }
        pushHudSnapshot()
    }

    fun applyLoadedWorld(payload: WorldLoadPayload) {
        val m = payload.meta
        if (payload.isNewWorld) {
            hasExistingSave = false
            initNewWorld(mode = WorldMode.FORGIVING, saveNow = false)
            loaded = true
            pushHudSnapshot()
            return
        }
        hasExistingSave = true
        worldMode = m.worldMode
        blocksMined = m.blocksMined
        phaseIndex = m.phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)
        islandTier = m.islandTier
        dayTime = m.dayTime
        playerX = m.playerX; playerY = m.playerY; playerZ = m.playerZ
        yaw = m.yaw; pitch = m.pitch
        health = m.health; maxHealth = m.maxHealth; hunger = m.hunger
        xp = m.xp; level = m.level
        selectedHotbarIndex = m.selectedHotbarIndex
        cameraMode = m.cameraMode
        autoJump = m.autoJump
        lookSensitivity = m.lookSensitivity
        fov = m.fov
        soundEnabled = m.soundEnabled
        audio.enabled = m.soundEnabled
        showFps = m.showFps
        coreBlockId = m.coreBlockId
        portalUnlocked = m.portalUnlocked
        portalEyesSocketed = m.portalEyesSocketed
        portalActive = m.portalActive
        dragonDefeatedCount = m.dragonDefeatedCount
        dragonBestTimeMs = m.dragonBestTimeMs
        activeFurnaceRecipeId = m.activeFurnaceRecipeId
        furnaceFuelCharges = m.furnaceFuelCharges
        furnaceElapsed = m.furnaceElapsed
        bowCooldown = 0f

        world.clear()
        for ((idx, bytes) in payload.chunks) {
            if (idx in 0 until WorldGrid.TOTAL_CHUNKS && bytes.size == WorldGrid.VOXELS_PER_CHUNK) {
                bytes.copyInto(world.chunks[idx])
            }
        }
        ensureSolidCoreBlock()
        world.markAllDirty()
        waterSources.clear()
        flowingWater.clear()
        sourceWave.clear()
        waterSpreadTimer = 0f
        for (wf in payload.waterFlow) {
            val wx = GrowthNode.unpackX(wf.packedCoord)
            val wy = GrowthNode.unpackY(wf.packedCoord)
            val wz = GrowthNode.unpackZ(wf.packedCoord)
            if (!WorldGrid.inBounds(wx, wy, wz)) continue
            if (wf.isSource) {
                waterSources.add(wf.packedCoord)
                sourceWave[wf.packedCoord] = wf.wave.coerceIn(0, WATER_FLOW_RADIUS)
            } else {
                flowingWater.add(wf.packedCoord)
            }
        }

        for (i in slots.indices) slots[i] = InventorySlot()
        for ((idx, slot) in payload.slots) {
            if (idx in slots.indices) slots[idx] = slot
        }
        for (rec in payload.bossProgress) {
            if (rec.bossId in bossProgress.indices) bossProgress[rec.bossId] = rec
        }
        animals.clear()
        for (a in payload.animals) {
            if (animals.size >= MAX_ANIMALS) break
            val kind = runCatching { AnimalKind.valueOf(a.kindName) }.getOrNull() ?: continue
            animals.add(PassiveAnimalEntityState(a.id, kind, a.x, a.y, a.z, a.yaw, fedTimer = a.fedTimer, produceTimer = a.produceTimer))
            if (a.id >= nextAnimalId) nextAnimalId = a.id + 1
        }
        growthNodes.clear()
        for (g in payload.growthNodes) {
            val gx = GrowthNode.unpackX(g.packedCoord)
            val gy = GrowthNode.unpackY(g.packedCoord)
            val gz = GrowthNode.unpackZ(g.packedCoord)
            if (WorldGrid.inBounds(gx, gy, gz)) {
                growthNodes[g.packedCoord] = GrowthNode(gx, gy, gz, g.blockId.toByte(), g.age)
            }
        }
        activeBoss = null
        activeDragon = null
        drops.clear()
        projectiles.clear()
        shockwaves.clear()
        loaded = true
        pushHudSnapshot()
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt

        drainCommands()

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) currentToast = null
        }

        dayTime = (dayTime + dt * 0.0022f) % 1f
        val targetBossBlend = if (activeBoss != null) 1f else 0f
        bossSkyBlend += (targetBossBlend - bossSkyBlend) * (dt * 2.5f).coerceAtMost(1f)
        val targetEndBlend = if (activeDragon != null) 1f else 0f
        endSkyBlend += (targetEndBlend - endSkyBlend) * (dt * 2.0f).coerceAtMost(1f)

        if (!input.inTitleDiorama && (!input.simPaused || input.inFurnaceDrawer)) {
            updateFurnace(dt)
        }

        if (input.simPaused || input.inTitleDiorama) {
            updateParticles(dt)
            hudAccum += dt
            if (hudAccum >= 0.12f) {
                hudAccum = 0f
                pushHudSnapshot()
            }
            return
        }

        val (dx, dy) = input.consumeLookDelta()
        val ySign = if (input.invertYAxis) -1f else 1f
        yaw = (yaw + dx * lookSensitivity + input.stickLookX * 160f * dt) % 360f
        pitch = (pitch - dy * lookSensitivity * ySign - input.stickLookY * 120f * dt * ySign).coerceIn(-MAX_PITCH_DEG, MAX_PITCH_DEG)

        if (attackCooldown > 0f) attackCooldown -= dt
        if (bowCooldown > 0f) bowCooldown -= dt
        if (invulnTimer > 0f) invulnTimer -= dt
        if (screenShake > 0f) screenShake = (screenShake - dt * 4.5f).coerceAtLeast(0f)
        if (hitFlashAlpha > 0f) hitFlashAlpha = (hitFlashAlpha - dt * 2.4f).coerceAtLeast(0f)
        if (voidRescueAlpha > 0f) voidRescueAlpha = (voidRescueAlpha - dt * 1.4f).coerceAtLeast(0f)
        if (swingProgress > 0f) swingProgress = (swingProgress - dt * 4.2f).coerceAtLeast(0f)

        updatePlayerPhysics(dt)
        updateRaycastAndActions(dt)
        updateLootDrops(dt)
        updateAnimals(dt)
        updateGrowthNodes(dt)
        updateWaterFlow(dt)
        updateBoss(dt)
        updateDragon(dt)
        updateProjectilesAndShockwaves(dt)
        updateParticles(dt)
        updateHungerRegen(dt)

        if (saveDirty) {
            autoSaveTimer += dt
            if (autoSaveTimer >= 4.0f) {
                autoSaveTimer = 0f
                saveDirty = false
                emitSaveSnapshot()
            }
        }

        hudAccum += dt
        if (hudAccum >= 0.066f) {
            hudAccum = 0f
            pushHudSnapshot()
        }
    }

    private fun drainCommands() {
        while (true) {
            val cmd = commands.queue.poll() ?: break
            when (cmd) {
                is GameCommand.LoadWorld -> applyLoadedWorld(cmd.payload)
                GameCommand.StartPlaying -> {
                    input.inTitleDiorama = false
                    input.simPaused = false
                    hasExistingSave = true
                    pushHudSnapshot()
                }
                GameCommand.ReturnToTitle -> {
                    input.inTitleDiorama = true
                    input.simPaused = true
                    input.clearActions()
                    emitSaveSnapshot()
                    pushHudSnapshot()
                }
                is GameCommand.NewWorld -> {
                    onRequestClearSave()
                    initNewWorld(mode = cmd.mode, saveNow = true)
                    showToast(
                        if (cmd.mode == WorldMode.CLASSIC) "CLASSIC One Block: Sneak & expand!" else "Forgiving Skyblock ready!",
                        0xFF34D399,
                    )
                }
                is GameCommand.SelectHotbar -> {
                    selectedHotbarIndex = cmd.index.coerceIn(0, 8)
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.ToggleCamera -> {
                    cameraMode = if (cameraMode == CameraMode.FIRST_PERSON) CameraMode.THIRD_PERSON else CameraMode.FIRST_PERSON
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.ToggleSneak -> {
                    if (input.isSneaking) {
                        if (canStandUp(playerX, playerY, playerZ)) {
                            input.isSneaking = false
                        } else {
                            showToast("Low ceiling — stay crouched", 0xFFFBBF24)
                        }
                    } else {
                        input.isSneaking = true
                        input.isSprinting = false
                    }
                    pushHudSnapshot()
                }
                is GameCommand.SetSneak -> {
                    if (cmd.sneaking) {
                        input.isSneaking = true
                        input.isSprinting = false
                    } else if (canStandUp(playerX, playerY, playerZ)) {
                        input.isSneaking = false
                    }
                    pushHudSnapshot()
                }
                is GameCommand.SetSprint -> {
                    input.isSprinting = cmd.sprinting && !input.isSneaking
                    pushHudSnapshot()
                }
                GameCommand.TriggerContextAction -> handleContextAction()
                is GameCommand.Craft -> handleCraft(cmd.recipeId)
                is GameCommand.EnchantHeldTool -> handleEnchantHeldTool(cmd.enchant)
                GameCommand.RollEnchantHeldTool -> handleRollEnchantHeldTool()
                is GameCommand.StartSmelt -> handleStartSmelt(cmd.recipeId)
                is GameCommand.UpgradeIsland -> handleIslandUpgrade(cmd.tier)
                is GameCommand.SummonBoss -> handleSummonBoss(cmd.bossId)
                GameCommand.SocketEnderEye -> handleSocketEnderEye()
                GameCommand.EnterEndPortal -> handleEnterEndPortal()
                GameCommand.DismissVictory -> {
                    showVictoryBanner = false
                    pushHudSnapshot()
                }
                is GameCommand.EquipOrUseSlot -> handleEquipOrUseSlot(cmd.slotIndex)
                is GameCommand.SwapSlots -> {
                    if (cmd.from in slots.indices && cmd.to in slots.indices && cmd.from != cmd.to) {
                        val tmp = slots[cmd.from]
                        slots[cmd.from] = slots[cmd.to]
                        slots[cmd.to] = tmp
                        saveDirty = true
                        pushHudSnapshot()
                    }
                }
                is GameCommand.UpdateSettings -> {
                    lookSensitivity = cmd.lookSensitivity.coerceIn(0.08f, 0.7f)
                    fov = cmd.fov.coerceIn(55f, 95f)
                    soundEnabled = cmd.soundEnabled
                    audio.enabled = cmd.soundEnabled
                    showFps = cmd.showFps
                    autoJump = cmd.autoJump
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.RequestSaveFlush -> {
                    saveDirty = false
                    emitSaveSnapshot()
                }
            }
        }
    }

    private fun updatePlayerPhysics(dt: Float) {
        val yawRad = Math.toRadians(yaw.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        val mx = input.moveX
        val my = input.moveY
        val stickMag = sqrt(mx * mx + my * my)
        val autoSprintActive = input.sprintUsingJoystick && !input.isSneaking && my > 0.35f && stickMag >= 0.88f
        if (stickMag < 0.25f) input.isSprinting = false
        val sprintingNow = (input.isSprinting || autoSprintActive) && !input.isSneaking && my > 0.1f

        val feetBlock = world.getBlock(floor(playerX).toInt(), floor(playerY + 0.15f).toInt(), floor(playerZ).toInt())
        val bodyBlock = world.getBlock(floor(playerX).toInt(), floor(playerY + 0.9f).toInt(), floor(playerZ).toInt())
        inWaterNow = (feetBlock == BlockId.WATER || bodyBlock == BlockId.WATER)
        if ((feetBlock == BlockId.FIRE || bodyBlock == BlockId.FIRE) && invulnTimer <= 0f) {
            damagePlayer(1.5f, canKill = false)
            invulnTimer = 0.85f
        } else if (invulnTimer <= 0f && isTouchingCactus(playerX, playerY, playerZ)) {
            damagePlayer(1.5f, canKill = false)
            invulnTimer = 0.7f
        }

        val moveSpeed = when {
            input.isSneaking -> 2.55f
            inWaterNow -> if (sprintingNow) 4.4f else 3.4f
            sprintingNow -> 6.85f
            else -> 4.9f
        }
        val targetVx = (fwdX * my + rightX * mx) * moveSpeed
        val targetVz = (fwdZ * my + rightZ * mx) * moveSpeed
        val accel = if (inWaterNow) 10f else if (onGround) 16f else 7.5f
        velX += (targetVx - velX) * (dt * accel).coerceAtMost(1f)
        velZ += (targetVz - velZ) * (dt * accel).coerceAtMost(1f)

        if (input.jumpQueued) {
            jumpBuffer = 0.14f
            input.jumpQueued = false
        }

        if (inWaterNow) {
            // Underwater swimming physics: hold Jump to ascend, hold Sneak to descend
            val targetVy = when {
                input.jumpHeld -> 3.8f
                input.isSneaking -> -3.2f
                else -> -0.65f
            }
            velY += (targetVy - velY) * (dt * 7f).coerceAtMost(1f)
            onGround = false
        } else {
            if (onGround) coyoteTimer = 0.12f else coyoteTimer = (coyoteTimer - dt).coerceAtLeast(0f)
            if (jumpBuffer > 0f) jumpBuffer -= dt

            if (jumpBuffer > 0f && coyoteTimer > 0f) {
                velY = 8.15f
                onGround = false
                coyoteTimer = 0f
                jumpBuffer = 0f
            }

            velY = (velY - 22.5f * dt).coerceAtLeast(-28f)
        }

        val sneakGuardActive = input.isSneaking && !inWaterNow && onGround

        val prevX = playerX
        val rawDx = velX * dt
        val dx = if (sneakGuardActive) clampSneakAxis(playerX, playerZ, rawDx, moveX = true) else rawDx
        if (sneakGuardActive && dx != rawDx) velX = 0f
        playerX += dx
        if (collidesPlayer(playerX, playerY, playerZ)) {
            if (autoJump && onGround && !collidesPlayer(playerX, playerY + 1.05f, playerZ)) {
                velY = 6.2f
                onGround = false
            }
            playerX = prevX
            velX = 0f
        }

        val prevZ = playerZ
        val rawDz = velZ * dt
        val dz = if (sneakGuardActive) clampSneakAxis(playerX, playerZ, rawDz, moveX = false) else rawDz
        if (sneakGuardActive && dz != rawDz) velZ = 0f
        playerZ += dz
        if (collidesPlayer(playerX, playerY, playerZ)) {
            if (autoJump && onGround && !collidesPlayer(playerX, playerY + 1.05f, playerZ)) {
                velY = 6.2f
                onGround = false
            }
            playerZ = prevZ
            velZ = 0f
        }

        val prevY = playerY
        playerY += velY * dt
        if (collidesPlayer(playerX, playerY, playerZ)) {
            if (velY < 0f) {
                playerY = floor(prevY).toFloat()
                if (collidesPlayer(playerX, playerY, playerZ)) playerY = prevY
                onGround = true
            } else {
                playerY = prevY
            }
            velY = 0f
        } else {
            onGround = hasGroundBelow(playerX, playerY - 0.04f, playerZ) && velY <= 0f
        }

        val horizSpeed = sqrt(velX * velX + velZ * velZ)
        walkAmount += ((if (onGround) (horizSpeed / 4.8f).coerceIn(0f, 1f) else 0f) - walkAmount) * (dt * 10f).coerceAtMost(1f)
        walkBobPhase += dt * (4f + horizSpeed * 2.1f)

        // Check walking directly into an active End Portal vortex
        if (portalActive && activeDragon == null) {
            val pd = sqrt((playerX - (WorldGrid.PORTAL_X + 0.5f)) * (playerX - (WorldGrid.PORTAL_X + 0.5f)) +
                (playerZ - (WorldGrid.PORTAL_Z + 0.5f)) * (playerZ - (WorldGrid.PORTAL_Z + 0.5f)))
            if (pd < 1.3f && abs(playerY - WorldGrid.PORTAL_Y) < 1.2f) {
                handleEnterEndPortal()
            }
        }

        // Classic vs Forgiving Void Hazard
        if (playerY < -10.5f) {
            ensureSolidCoreBlock()
            playerX = 0.5f
            playerY = 1.6f
            playerZ = if (worldMode == WorldMode.CLASSIC) 0.5f else 1.35f
            velX = 0f; velY = 0f; velZ = 0f
            voidRescueAlpha = 1f
            if (worldMode == WorldMode.CLASSIC) {
                // Classic Void penalty: lose ~25% of loose block/material stacks on void death
                var lostCount = 0
                for (i in 0 until 36) {
                    val s = slots[i]
                    val def = ItemRegistry.get(s.itemId)
                    if (!s.isEmpty && s.count > 1 && def?.category != ItemCategory.TOOL && def?.category != ItemCategory.WEAPON && def?.category != ItemCategory.ARMOR && def?.category != ItemCategory.ORB) {
                        val drop = maxOf(1, s.count / 4)
                        slots[i] = s.copy(count = s.count - drop)
                        lostCount += drop
                    }
                }
                health = maxHealth * 0.5f
                hitFlashAlpha = 0.9f
                audio.playHurt()
                showToast(if (lostCount > 0) "Fell in Void! Lost $lostCount items." else "Fell into the Void!", 0xFFEF4444)
                saveDirty = true
            } else {
                damagePlayer(3f, canKill = false)
                showToast("Rescued from the Void!", 0xFFA78BFA)
            }
        }
    }

    private fun collidesPlayer(px: Float, py: Float, pz: Float, heightOverride: Float? = null): Boolean {
        val hw = PLAYER_HALF_WIDTH
        val h = heightOverride ?: if (input.isSneaking) CROUCH_HEIGHT else STAND_HEIGHT
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minY = floor(py + 0.02f).toInt()
        val maxY = floor(py + h).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (BlockRegistry.isSolid(world.getBlock(x, y, z))) return true
        }
        return false
    }

    /** True if the player has sufficient headroom to stand up out of a 1.5-block-high space. */
    fun canStandUp(px: Float, py: Float, pz: Float): Boolean =
        !collidesPlayer(px, py, pz, heightOverride = STAND_HEIGHT)

    private fun clampSneakAxis(baseX: Float, baseZ: Float, delta: Float, moveX: Boolean): Float {
        if (delta == 0f) return 0f
        val targetX = if (moveX) baseX + delta else baseX
        val targetZ = if (moveX) baseZ else baseZ + delta
        if (hasGroundBelow(targetX, playerY, targetZ, SNEAK_EDGE_OVERHANG)) return delta
        var lo = 0f
        var hi = 1f
        repeat(10) {
            val mid = (lo + hi) * 0.5f
            val testX = if (moveX) baseX + delta * mid else baseX
            val testZ = if (moveX) baseZ else baseZ + delta * mid
            if (hasGroundBelow(testX, playerY, testZ, SNEAK_EDGE_OVERHANG)) lo = mid else hi = mid
        }
        return if (lo > 0f) delta * lo else 0f
    }

    private fun hasGroundBelow(px: Float, py: Float, pz: Float, hw: Float = PLAYER_HALF_WIDTH): Boolean {
        val checkY = floor(py - 0.05f).toInt()
        for (sx in listOf(-hw, hw)) for (sz in listOf(-hw, hw)) {
            if (BlockRegistry.isSolid(world.getBlock(floor(px + sx).toInt(), checkY, floor(pz + sz).toInt()))) return true
        }
        return false
    }

    fun getEyePosition(): Triple<Float, Float, Float> {
        val eyeOffset = if (input.isSneaking) CROUCH_EYE_OFFSET else STAND_EYE_OFFSET
        return Triple(playerX, playerY + eyeOffset, playerZ)
    }

    fun getLookDirection(): Triple<Float, Float, Float> {
        val yr = Math.toRadians(yaw.toDouble())
        val pr = Math.toRadians(pitch.toDouble())
        val cosP = cos(pr).toFloat()
        return Triple(
            (sin(yr) * cosP).toFloat(),
            sin(pr).toFloat(),
            (-cos(yr) * cosP).toFloat(),
        )
    }

    private fun updateRaycastAndActions(dt: Float) {
        val (ox, oy, oz) = getEyePosition()
        val (dx, dy, dz) = getLookDirection()
        targetHit = world.raycast(ox, oy, oz, dx, dy, dz, 5.6f)
        val heldPlace = ItemRegistry.get(slots[selectedHotbarIndex].itemId)?.placeBlockId ?: BlockId.AIR
        bridgePreviewTarget = if (targetHit == null && input.isSneaking && heldPlace != BlockId.AIR) {
            findAdjacentAirBridgeTarget(world, ox, oy, oz, dx, dy, dz, playerX, playerY, playerZ, CROUCH_HEIGHT)
        } else null

        // Direct Tap-to-Interact quick tap (attack entity OR place/use block face at tap position)
        val tapNdc = input.pointerTapRay
        if (tapNdc != null) {
            input.pointerTapRay = null
            val (ro, rd) = TouchInputMath.unprojectNdcRay(renderInvVp, tapNdc.first, tapNdc.second)
            val tapCrystal = findDragonCrystalInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val tapBoss = findBossInMeleeCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val tapDragon = findDragonInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val tapAnimal = findAnimalInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val held = slots[selectedHotbarIndex]
            val animalInteract = tapAnimal != null && held.itemId in listOf(
                ItemId.BUCKET_EMPTY, ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE
            )
            when {
                tapCrystal != null -> smashDragonCrystal(tapCrystal)
                tapBoss != null -> strikeBoss(tapBoss)
                tapDragon != null -> strikeDragon(tapDragon)
                animalInteract -> handlePlaceOrUse(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f))
                tapAnimal != null -> strikeAnimal(tapAnimal)
                else -> {
                    val tapHit = world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f)
                    if (tapHit != null) {
                        targetHit = tapHit
                        handlePlaceOrUse(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], tapHit)
                    } else {
                        handlePlaceOrUse(ox, oy, oz, dx, dy, dz, null)
                    }
                }
            }
        }

        if (input.placeQueued) {
            input.placeQueued = false
            placeHoldTimer = PLACE_REPEAT_INTERVAL
            handlePlaceOrUse(ox, oy, oz, dx, dy, dz, targetHit)
        } else if (input.isPlacing) {
            // Holding Place in crosshair mode smoothly speed-bridges outward onto exposed side faces
            placeHoldTimer -= dt
            if (placeHoldTimer <= 0f) {
                placeHoldTimer = PLACE_REPEAT_INTERVAL
                handlePlaceOrUse(ox, oy, oz, dx, dy, dz, targetHit)
            }
        } else {
            placeHoldTimer = 0f
        }

        // Resolve active mining ray (dedicated button uses center crosshair; Tap-to-Interact hold uses finger NDC)
        val ptrMining = input.pointerMineActive
        val mox: Float
        val moy: Float
        val moz: Float
        val mdx: Float
        val mdy: Float
        val mdz: Float
        if (ptrMining) {
            val (ro, rd) = TouchInputMath.unprojectNdcRay(renderInvVp, input.pointerMineNdcX, input.pointerMineNdcY)
            targetHit = world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f)
            mox = ro[0]; moy = ro[1]; moz = ro[2]
            mdx = rd[0]; mdy = rd[1]; mdz = rd[2]
        } else {
            mox = ox; moy = oy; moz = oz
            mdx = dx; mdy = dy; mdz = dz
        }

        val hitBoss = findBossInMeleeCone(mox, moy, moz, mdx, mdy, mdz)
        val hitCrystal = findDragonCrystalInCone(mox, moy, moz, mdx, mdy, mdz)
        val hitDragon = findDragonInCone(mox, moy, moz, mdx, mdy, mdz)
        val hitAnimal = findAnimalInCone(mox, moy, moz, mdx, mdy, mdz)

        if (input.attackQueued) {
            input.attackQueued = false
            when {
                hitCrystal != null -> smashDragonCrystal(hitCrystal)
                hitBoss != null -> strikeBoss(hitBoss)
                hitDragon != null -> strikeDragon(hitDragon)
                hitAnimal != null -> strikeAnimal(hitAnimal)
                else -> {
                    swingProgress = 1f
                    audio.playSword()
                }
            }
        }

        if (input.isMining || ptrMining) {
            if (hitCrystal != null && attackCooldown <= 0f) { smashDragonCrystal(hitCrystal); breakProgress = 0f; return }
            if (hitBoss != null && attackCooldown <= 0f) { strikeBoss(hitBoss); breakProgress = 0f; return }
            if (hitDragon != null && attackCooldown <= 0f) { strikeDragon(hitDragon); breakProgress = 0f; return }

            val hit = targetHit
            if (hit == null) {
                breakProgress = 0f
                return
            }
            val blockId = world.getBlock(hit.x, hit.y, hit.z)
            if (blockId == BlockId.AIR || blockId == BlockId.BEDROCK || blockId == BlockId.ALTAR_PEDESTAL ||
                blockId == BlockId.PORTAL_FRAME || blockId == BlockId.PORTAL_VORTEX || blockId == BlockId.DRAGON_EGG
            ) {
                breakProgress = 0f
                return
            }
            if (hit.x != breakingX || hit.y != breakingY || hit.z != breakingZ) {
                breakingX = hit.x; breakingY = hit.y; breakingZ = hit.z
                breakProgress = 0f
            }
            if (swingProgress <= 0.1f) swingProgress = 1f
            val def = BlockRegistry.get(blockId)
            val heldDef = ItemRegistry.get(slots[selectedHotbarIndex].itemId)
            val heldToolType = heldDef?.toolType ?: ToolType.NONE
            val heldToolTier = heldDef?.toolTier ?: ToolTier.HAND
            val sufficient = isToolSufficient(def, heldToolType, heldToolTier)
            val speed = when {
                BlockRegistry.isLeafBlock(blockId) && heldToolType == ToolType.SHEARS -> 12.0f
                blockId == BlockId.BAMBOO && (heldToolType == ToolType.AXE || heldToolType == ToolType.SWORD) -> heldToolTier.speedMult
                !sufficient -> 0.42f
                heldDef != null && heldToolType == def.preferredTool && heldToolType != ToolType.NONE -> heldToolTier.speedMult
                heldDef != null && heldToolType == ToolType.PICKAXE && def.preferredTool == ToolType.NONE -> 1.3f
                else -> 1.0f
            }
            breakProgress += (dt * speed) / def.hardness.coerceAtLeast(0.25f)
            miningHitSoundTimer -= dt
            if (miningHitSoundTimer <= 0f) {
                miningHitSoundTimer = 0.24f
                audio.playHit(def.sound)
                spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 3, def.emissive)
            }
            if (breakProgress >= 1f) {
                breakProgress = 0f
                finishBreakBlock(hit.x, hit.y, hit.z, blockId)
            }
        } else {
            breakProgress = (breakProgress - dt * 3f).coerceAtLeast(0f)
        }
    }

    private fun handleContextAction() {
        val prompt = computeContextPrompt() ?: return
        val (ox, oy, oz) = getEyePosition()
        val (dx, dy, dz) = getLookDirection()
        when (prompt.kind) {
            ContextActionKind.MILK_COW, ContextActionKind.FEED_ANIMAL -> handlePlaceOrUse(ox, oy, oz, dx, dy, dz, targetHit)
            ContextActionKind.SUMMON_ALTAR -> {
                val orbSlot = slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
                if (orbSlot != null) handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
            }
            ContextActionKind.SOCKET_EYE -> handleSocketEnderEye()
            ContextActionKind.ENTER_PORTAL -> handleEnterEndPortal()
            ContextActionKind.PLACE_ON_FACE -> handlePlaceOrUse(ox, oy, oz, dx, dy, dz, targetHit)
            ContextActionKind.NONE -> Unit
        }
    }

    private fun computeContextPrompt(): ContextActionPrompt? {
        val (ox, oy, oz) = getEyePosition()
        val (dx, dy, dz) = getLookDirection()
        val heldId = slots[selectedHotbarIndex].itemId
        val heldPlaceBlockId = ItemRegistry.get(heldId)?.placeBlockId ?: BlockId.AIR
        val hit = targetHit
        if (hit != null && shouldBypassInteract(input.isSneaking, world.getBlock(hit.x, hit.y, hit.z), heldPlaceBlockId)) {
            return ContextActionPrompt(ContextActionKind.PLACE_ON_FACE, "PLACE ON FACE")
        }
        val nearAnimal = findAnimalInCone(ox, oy, oz, dx, dy, dz)
        if (nearAnimal != null) {
            if (heldId == ItemId.BUCKET_EMPTY && nearAnimal.kind == AnimalKind.COW) {
                return ContextActionPrompt(ContextActionKind.MILK_COW, "MILK COW")
            }
            if (heldId in listOf(ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE)) {
                return ContextActionPrompt(ContextActionKind.FEED_ANIMAL, "FEED ${nearAnimal.kind.displayName.uppercase()}")
            }
        }
        val portalDist = sqrt(
            (playerX - 0.5f) * (playerX - 0.5f) + (playerZ - (WorldGrid.PORTAL_Z + 0.5f)) * (playerZ - (WorldGrid.PORTAL_Z + 0.5f))
        )
        if (portalUnlocked && portalDist < 4.5f) {
            if (portalActive && activeDragon == null) {
                return ContextActionPrompt(ContextActionKind.ENTER_PORTAL, "ENTER PORTAL")
            }
            if (!portalActive && InventoryOps.countOf(slots, ItemId.ENDER_EYE) > 0) {
                return ContextActionPrompt(ContextActionKind.SOCKET_EYE, "SOCKET EYE")
            }
        }
        val altarDist = sqrt(
            (playerX - 0.5f) * (playerX - 0.5f) + (playerZ - (WorldGrid.ALTAR_Z + 0.5f)) * (playerZ - (WorldGrid.ALTAR_Z + 0.5f))
        )
        if (altarDist < 4.5f && activeBoss == null && activeDragon == null) {
            if (slots.any { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }) {
                return ContextActionPrompt(ContextActionKind.SUMMON_ALTAR, "SUMMON BOSS")
            }
        }
        return null
    }

    private fun finishBreakBlock(bx: Int, by: Int, bz: Int, blockId: Byte) {
        val def = BlockRegistry.get(blockId)
        audio.playBreak(def.sound)
        screenShake = 0.22f
        spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 14, def.emissive)

        val held = slots[selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        if (heldDef != null && heldDef.toolTier != ToolTier.HAND && heldDef.toolType != ToolType.NONE && held.durability > 0) {
            val nd = held.durability - 1
            slots[selectedHotbarIndex] = if (nd <= 0) {
                showToast("${heldDef.name} broke!", 0xFFEF4444)
                InventorySlot()
            } else held.copy(durability = nd)
        }

        val isCore = (bx == WorldGrid.CORE_X && by == WorldGrid.CORE_Y && bz == WorldGrid.CORE_Z)
        var replaceBlock = BlockId.AIR

        if (blockId == BlockId.BONUS_CHEST) {
            audio.playChest()
            val chestLoot = ProgressionRegistry.rollChestLoot(phaseIndex, rng)
            for (reward in chestLoot) {
                spawnLootDrop(bx + 0.5f, by + 0.9f, bz + 0.5f, reward.itemId, reward.count)
            }
            addXp(def.xpDrop)
            showToast("Milestone Chest opened!", 0xFFFBBF24)
        } else {
            val outcome = resolveBlockHarvest(
                blockId = blockId,
                toolType = heldDef?.toolType ?: ToolType.NONE,
                toolTier = heldDef?.toolTier ?: ToolTier.HAND,
                enchant = held.enchant,
                rng = rng,
            )
            for ((itemId, qty) in outcome.drops) {
                if (qty > 0) spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, itemId, qty)
            }
            if (outcome.xp > 0) addXp(outcome.xp)
            if (outcome.missingToolHint != null) showToast(outcome.missingToolHint, 0xFFF59E0B)
            replaceBlock = outcome.replaceWithBlock
        }

        // Remove any growth node attached to broken block
        growthNodes.remove(GrowthNode.packCoord(bx, by, bz))

        if (isCore) {
            blocksMined++
            val newPhase = ProgressionRegistry.phaseForBlocks(blocksMined)
            if (newPhase.index > phaseIndex) {
                phaseIndex = newPhase.index
                audio.playLevelUp()
                showToast("Phase ${phaseIndex + 1}: ${newPhase.name}!", newPhase.accentHex.toLong() and 0xFFFFFFFFL)
                spawnLootDrop(0.5f, 1.3f, 0.5f, ItemId.RELIC_DUST, 2)
                if (phaseIndex >= ProgressionRegistry.END_PHASE_INDEX && !portalUnlocked) {
                    portalUnlocked = true
                    world.buildEndPortalArch(active = false)
                    showToast("End Portal Unlocked! Socket 6 Ender Eyes!", 0xFFA78BFA)
                }
            }
            // Spawn passive biome animal safely on top of the One Block!
            val animalKind = ProgressionRegistry.rollAnimalSpawn(phaseIndex, rng)
            if (animalKind != null) {
                if (animals.size < MAX_ANIMALS) {
                    spawnAnimal(animalKind, 0.5f, 1.15f, 0.5f)
                    showToast("${animalKind.displayName} spawned!", 0xFF4ADE80)
                } else {
                    // Beyond 16 cap, emit friendly bonus produce drop so FPS stays locked at 60!
                    spawnLootDrop(0.5f, 1.25f, 0.5f, animalKind.interactBonusItemId, 1)
                }
            }
            coreBlockId = ProgressionRegistry.rollCoreBlock(phaseIndex, rng)
            world.setBlock(bx, by, bz, coreBlockId)
            trySproutSurfaceFlora(world, rng, waterSources)
        } else {
            world.setBlock(bx, by, bz, replaceBlock)
            if (replaceBlock == BlockId.WATER) {
                registerWaterSource(bx, by, bz)
            } else if (replaceBlock == BlockId.AIR) {
                applyGravityAbove(world, bx, by, bz)
            }
            reconcileWaterFlow(allowResumeExpand = true)
        }
        saveDirty = true
    }

    internal fun handleEnchantHeldTool(enchant: Int) {
        val slot = slots[selectedHotbarIndex]
        val def = ItemRegistry.get(slot.itemId)
        if (def == null || def.toolType == ToolType.NONE || def.toolType == ToolType.SWORD) {
            showToast("Hold a Pickaxe, Shovel, Axe, Hoe, or Shears!", 0xFFF59E0B)
            return
        }
        val costs = ProgressionRegistry.enchantCosts(enchant)
        if (costs.isEmpty()) return
        if (!InventoryOps.canAfford(slots, costs)) {
            showToast("Need more Lapis & gems to enchant!", 0xFFEF4444)
            return
        }
        if (slot.enchant == enchant) {
            showToast("Already has ${ToolEnchant.displayName(enchant)}!", 0xFF94A3B8)
            return
        }
        InventoryOps.deduct(slots, costs)
        slots[selectedHotbarIndex] = slot.copy(enchant = enchant)
        audio.playLevelUp()
        showToast("${def.name} enchanted: ${ToolEnchant.displayName(enchant)}!", 0xFFA78BFA)
        saveDirty = true
        pushHudSnapshot()
    }

    internal fun handleRollEnchantHeldTool() {
        val slot = slots[selectedHotbarIndex]
        val def = ItemRegistry.get(slot.itemId)
        if (def == null || def.toolType == ToolType.NONE || def.toolType == ToolType.SWORD) {
            showToast("Hold a Pickaxe, Shovel, Axe, Hoe, or Shears!", 0xFFF59E0B)
            return
        }
        if (!InventoryOps.canAfford(slots, ProgressionRegistry.ENCHANT_ROLL_COST)) {
            showToast("Need 2 Lapis & 1 Amethyst Shard!", 0xFFEF4444)
            return
        }
        InventoryOps.deduct(slots, ProgressionRegistry.ENCHANT_ROLL_COST)
        val rolled = ProgressionRegistry.rollToolEnchant(rng, forCrafting = false)
        slots[selectedHotbarIndex] = slot.copy(enchant = rolled)
        audio.playLevelUp()
        showToast("${def.name} rolled ${ToolEnchant.displayName(rolled)}!", 0xFFA78BFA)
        saveDirty = true
        pushHudSnapshot()
    }

    internal fun handleStartSmelt(recipeId: String): Boolean {
        if (activeFurnaceRecipeId != null) {
            showToast("Furnace is already smelting!", 0xFFF59E0B)
            return false
        }
        val recipe = ProgressionRegistry.furnaceRecipes.find { it.id == recipeId } ?: return false
        if (InventoryOps.countOf(slots, recipe.inputItemId) < 1) {
            showToast("Need ${ItemRegistry.nameOf(recipe.inputItemId)}!", 0xFFEF4444)
            return false
        }
        if (furnaceFuelCharges <= 0) {
            val loaded = InventoryOps.consumeOneFuelUnit(slots)
            if (loaded <= 0) {
                showToast("Need fuel (Coal, Log, Plank, or Stick)!", 0xFFEF4444)
                return false
            }
            furnaceFuelCharges += loaded
        }
        InventoryOps.deduct(slots, listOf(RecipeIngredient(recipe.inputItemId, 1)))
        furnaceFuelCharges = (furnaceFuelCharges - 1).coerceAtLeast(0)
        activeFurnaceRecipeId = recipe.id
        furnaceElapsed = 0f
        audio.playPlace()
        saveDirty = true
        pushHudSnapshot()
        return true
    }

    internal fun updateFurnace(dt: Float) {
        val recipeId = activeFurnaceRecipeId ?: return
        val recipe = ProgressionRegistry.furnaceRecipes.find { it.id == recipeId }
        if (recipe == null) {
            activeFurnaceRecipeId = null
            furnaceElapsed = 0f
            return
        }
        furnaceElapsed += dt
        if (furnaceElapsed >= recipe.cookSeconds) {
            activeFurnaceRecipeId = null
            furnaceElapsed = 0f
            val added = InventoryOps.addItem(slots, recipe.outputItemId, 1)
            if (added < 1) {
                spawnLootDrop(playerX, playerY + 1.0f, playerZ, recipe.outputItemId, 1)
            }
            if (recipe.xpReward > 0) addXp(recipe.xpReward)
            audio.playPickup()
            showToast("Smelted 1× ${ItemRegistry.nameOf(recipe.outputItemId)}!", 0xFFFB923C)
            saveDirty = true
            pushHudSnapshot()
        }
    }

    internal fun handlePlaceOrUse(
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
        hitOverride: RaycastHit?,
    ) {
        val held = slots[selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        val holdingPlaceableBlock = heldDef != null && heldDef.placeBlockId != BlockId.AIR

        // 1. Interact with nearby passive animal (feed/milk/harvest bonus) — bypassed when crouched with a block
        val nearAnimal = findAnimalInCone(ox, oy, oz, dx, dy, dz)
        if (nearAnimal != null && heldDef != null && !(input.isSneaking && holdingPlaceableBlock)) {
            when {
                held.itemId == ItemId.BUCKET_EMPTY && nearAnimal.kind == AnimalKind.COW -> {
                    slots[selectedHotbarIndex] = InventorySlot(ItemId.MILK_BUCKET, 1)
                    audio.playPickup()
                    showToast("Milked Cow!", 0xFFF8FAFC)
                    saveDirty = true
                    return
                }
                held.itemId in listOf(ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE) -> {
                    val nc = held.count - 1
                    slots[selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    nearAnimal.fedTimer = 20f
                    audio.playPickup()
                    spawnBlockParticles(nearAnimal.x, nearAnimal.y + 0.9f, nearAnimal.z, TileId.SWATCH_FIRE, 6, 0.9f)
                    // Breeding check with another fed animal nearby
                    val mate = animals.firstOrNull {
                        it.id != nearAnimal.id && it.kind == nearAnimal.kind && it.fedTimer > 0f &&
                            sqrt((it.x - nearAnimal.x) * (it.x - nearAnimal.x) + (it.z - nearAnimal.z) * (it.z - nearAnimal.z)) < 4.5f
                    }
                    if (mate != null && animals.size < MAX_ANIMALS) {
                        mate.fedTimer = 0f
                        nearAnimal.fedTimer = 0f
                        spawnAnimal(nearAnimal.kind, (nearAnimal.x + mate.x) * 0.5f, nearAnimal.y + 0.3f, (nearAnimal.z + mate.z) * 0.5f)
                        showToast("Baby ${nearAnimal.kind.displayName} born!", 0xFF4ADE80)
                    } else {
                        spawnLootDrop(nearAnimal.x, nearAnimal.y + 0.9f, nearAnimal.z, nearAnimal.kind.interactBonusItemId, 1)
                        showToast("Fed ${nearAnimal.kind.displayName}!", 0xFF4ADE80)
                    }
                    saveDirty = true
                    return
                }
            }
        }

        // 2. Ender Eye activation
        if (held.itemId == ItemId.ENDER_EYE) {
            handleSocketEnderEye()
            return
        }

        // 3. Boss Altar Orb activation
        if (heldDef != null && heldDef.category == ItemCategory.ORB && heldDef.bossTier >= 0) {
            handleSummonBoss(heldDef.bossTier)
            return
        }

        // 4. Food consumption
        if (heldDef != null && heldDef.category == ItemCategory.FOOD) {
            if (health < maxHealth || hunger < 20f) {
                health = (health + heldDef.healAmount).coerceAtMost(maxHealth)
                hunger = (hunger + heldDef.hungerAmount).coerceAtMost(20f)
                val newCount = held.count - 1
                slots[selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
                audio.playPickup()
                showToast("Ate ${heldDef.name}", 0xFF34D399)
                saveDirty = true
            }
            return
        }

        // 4b. Bow ranged attack (fires arrow arc; consumes 1 Arrow)
        if (held.itemId == ItemId.BOW) {
            tryFireBow(ox, oy, oz, dx, dy, dz)
            return
        }

        // 5. Block / Fluid / Seed / Sapling / Bone Meal placement
        //    When crouched with a placeable block and aiming into empty air next to a solid block,
        //    allow placing directly into that adjacent air cell for effortless edge bridging!
        val hit = hitOverride
        if (hit == null) {
            if (input.isSneaking && holdingPlaceableBlock) {
                val airTarget = findAdjacentAirBridgeTarget(
                    world, ox, oy, oz, dx, dy, dz,
                    playerX, playerY, playerZ, CROUCH_HEIGHT,
                ) ?: return
                val (ax, ay, az) = airTarget
                if (!WorldGrid.inBounds(ax, ay, az)) return
                if (world.getBlock(ax, ay, az) != BlockId.AIR) return
                world.setBlock(ax, ay, az, heldDef!!.placeBlockId)
                if (BlockRegistry.get(heldDef.placeBlockId).gravity) applyGravityAt(world, ax, ay, az)
                reconcileWaterFlow(allowResumeExpand = false)
                val newCount = held.count - 1
                slots[selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
                swingProgress = 1f
                audio.playPlace()
                saveDirty = true
            }
            return
        }
        val hitBlock = world.getBlock(hit.x, hit.y, hit.z)
        val bypassInteractive = shouldBypassInteract(input.isSneaking, hitBlock, heldDef?.placeBlockId ?: BlockId.AIR)

        // Interactive surfaces trigger normally when standing; crouching + holding a block places onto the face instead!
        if (!bypassInteractive) {
            when (hitBlock) {
                BlockId.ALTAR_PEDESTAL -> {
                    val orbSlot = slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
                    if (orbSlot != null) {
                        handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
                    } else {
                        showToast("Craft an Altar Orb to summon a boss!", 0xFFA78BFA)
                    }
                    return
                }
                BlockId.PORTAL_FRAME -> {
                    handleSocketEnderEye()
                    return
                }
                BlockId.PORTAL_VORTEX -> {
                    handleEnterEndPortal()
                    return
                }
                BlockId.CRAFT_TABLE -> {
                    onRequestOpenCraft()
                    return
                }
                BlockId.FURNACE -> {
                    onRequestOpenFurnace()
                    return
                }
                BlockId.BONUS_CHEST -> {
                    showToast("Hold Mine to break open Loot Chest!", 0xFFFBBF24)
                    return
                }
            }
        }
        if (held.itemId == ItemId.FLINT_AND_STEEL) {
            val fx = hit.x + hit.nx
            val fy = hit.y + hit.ny
            val fz = hit.z + hit.nz
            if (WorldGrid.inBounds(fx, fy, fz) && world.getBlock(fx, fy, fz) == BlockId.AIR) {
                world.setBlock(fx, fy, fz, BlockId.FIRE)
                spawnBlockParticles(fx + 0.5f, fy + 0.5f, fz + 0.5f, TileId.FIRE, 10, 0.9f)
                audio.playPlace()
                swingProgress = 1f
                saveDirty = true
                showToast("Ignited Fire!", 0xFFFB923C)
            }
            return
        }
        if (held.itemId == ItemId.BONE_MEAL) {
            val key = GrowthNode.packCoord(hit.x, hit.y, hit.z)
            val node = growthNodes[key]
            if (node != null || hitBlock in BlockId.WHEAT_0..BlockId.WHEAT_2 || BlockRegistry.isSaplingBlock(hitBlock)) {
                advanceGrowth(hit.x, hit.y, hit.z, hitBlock, instant = true)
                val nc = held.count - 1
                slots[selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                audio.playUpgrade()
                saveDirty = true
            }
            return
        }
        if (heldDef?.toolType == ToolType.HOE) {
            tryTillSoil(hit.x, hit.y, hit.z)
            return
        }

        val px = hit.x + hit.nx
        val py = hit.y + hit.ny
        val pz = hit.z + hit.nz
        if (!WorldGrid.inBounds(px, py, pz)) return

        // Water & Lava buckets
        when (held.itemId) {
            ItemId.BUCKET_WATER -> {
                val targetBlock = world.getBlock(px, py, pz)
                val targetPacked = GrowthNode.packCoord(px, py, pz)
                val canPour = targetBlock == BlockId.AIR || targetBlock == BlockId.FIRE ||
                    (targetBlock == BlockId.WATER && targetPacked in flowingWater && targetPacked !in waterSources)
                if (canPour) {
                    world.setBlock(px, py, pz, BlockId.WATER)
                    registerWaterSource(px, py, pz)
                    val cobble = applyFluidReaction(world, px, py, pz, BlockId.WATER)
                    slots[selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
                    audio.playPlace()
                    if (cobble > 0) showToast("Water + Lava = Cobblestone!", 0xFF38BDF8)
                    saveDirty = true
                }
                return
            }
            ItemId.BUCKET_LAVA -> {
                if (world.getBlock(px, py, pz) == BlockId.AIR) {
                    world.setBlock(px, py, pz, BlockId.LAVA)
                    val cobble = applyFluidReaction(world, px, py, pz, BlockId.LAVA)
                    reconcileWaterFlow(allowResumeExpand = false)
                    slots[selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
                    audio.playPlace()
                    if (cobble > 0) showToast("Lava + Water = Cobblestone!", 0xFFFB923C)
                    saveDirty = true
                }
                return
            }
            ItemId.BUCKET_EMPTY -> {
                // Check adjacent face voxel for Water or Lava source scoop
                val targetBlock = world.getBlock(px, py, pz)
                if (targetBlock == BlockId.WATER) {
                    val targetPacked = GrowthNode.packCoord(px, py, pz)
                    if (targetPacked in flowingWater && targetPacked !in waterSources) {
                        showToast("Scoop from the water source block!", 0xFF38BDF8)
                        return
                    }
                    world.setBlock(px, py, pz, BlockId.AIR)
                    waterSources.remove(targetPacked)
                    sourceWave.remove(targetPacked)
                    reconcileWaterFlow(allowResumeExpand = false)
                    slots[selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_WATER, 1)
                    audio.playPickup()
                    saveDirty = true
                } else if (targetBlock == BlockId.LAVA) {
                    world.setBlock(px, py, pz, BlockId.AIR)
                    slots[selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_LAVA, 1)
                    audio.playPickup()
                    saveDirty = true
                }
                return
            }
            ItemId.WHEAT_SEEDS -> {
                if ((hitBlock == BlockId.FARMLAND || hitBlock == BlockId.DIRT || hitBlock == BlockId.GRASS) &&
                    world.getBlock(hit.x, hit.y + 1, hit.z) == BlockId.AIR
                ) {
                    world.setBlock(hit.x, hit.y + 1, hit.z, BlockId.WHEAT_0)
                    growthNodes[GrowthNode.packCoord(hit.x, hit.y + 1, hit.z)] = GrowthNode(hit.x, hit.y + 1, hit.z, BlockId.WHEAT_0)
                    val nc = held.count - 1
                    slots[selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    audio.playPlace()
                    saveDirty = true
                }
                return
            }
            ItemId.SAPLING_OAK, ItemId.SAPLING_BIRCH, ItemId.SAPLING_SPRUCE, ItemId.SAPLING_JUNGLE, ItemId.SAPLING_MANGROVE,
            ItemId.SAPLING_ACACIA, ItemId.SAPLING_DARK_OAK, ItemId.SAPLING_CHERRY, ItemId.SAPLING_PALE_OAK -> {
                val sapBlock = BlockRegistry.saplingBlockForItem(held.itemId)
                if (sapBlock != null &&
                    (hitBlock == BlockId.GRASS || hitBlock == BlockId.DIRT || hitBlock == BlockId.MOSS || hitBlock == BlockId.SNOW) &&
                    world.getBlock(hit.x, hit.y + 1, hit.z) == BlockId.AIR
                ) {
                    world.setBlock(hit.x, hit.y + 1, hit.z, sapBlock)
                    growthNodes[GrowthNode.packCoord(hit.x, hit.y + 1, hit.z)] = GrowthNode(hit.x, hit.y + 1, hit.z, sapBlock)
                    val nc = held.count - 1
                    slots[selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    audio.playPlace()
                    saveDirty = true
                }
                return
            }
        }

        if (heldDef == null || heldDef.placeBlockId == BlockId.AIR) return
        if (px == WorldGrid.CORE_X && py == WorldGrid.CORE_Y && pz == WorldGrid.CORE_Z) return
        val existingBlock = world.getBlock(px, py, pz)
        if (existingBlock != BlockId.AIR && existingBlock != BlockId.WATER && existingBlock != BlockId.FIRE) return

        val hw = 0.28f
        val pH = if (input.isSneaking) CROUCH_HEIGHT else STAND_HEIGHT - 0.06f
        val overlaps = (playerX + hw > px && playerX - hw < px + 1f &&
            playerY + pH > py && playerY + 0.04f < py + 1f &&
            playerZ + hw > pz && playerZ - hw < pz + 1f)
        if (overlaps) return

        if (heldDef.placeBlockId == BlockId.CACTUS && !canPlaceCactus(world, px, py, pz)) {
            showToast("Cactus must be placed on Sand or Cactus!", 0xFF84CC16)
            return
        }
        if (heldDef.placeBlockId == BlockId.SUGAR_CANE && !canPlaceSugarCane(world, px, py, pz)) {
            showToast("Sugar Cane needs soil/sand next to Water!", 0xFF84CC16)
            return
        }

        world.setBlock(px, py, pz, heldDef.placeBlockId)
        if (BlockRegistry.get(heldDef.placeBlockId).gravity) applyGravityAt(world, px, py, pz)
        reconcileWaterFlow(allowResumeExpand = false)
        val newCount = held.count - 1
        slots[selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
        swingProgress = 1f
        audio.playPlace()
        saveDirty = true
    }

    internal fun tryFireBow(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (slots[selectedHotbarIndex].itemId != ItemId.BOW) return false
        if (bowCooldown > 0f) return false
        if (InventoryOps.countOf(slots, ItemId.ARROW) <= 0) {
            showToast("Need Arrows to fire Bow!", 0xFFF59E0B)
            return false
        }
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len
        val ndy = dy / len
        val ndz = dz / len
        if (!InventoryOps.deduct(slots, listOf(RecipeIngredient(ItemId.ARROW, 1)))) return false
        val speed = 22f
        val bowDmg = ItemRegistry.get(ItemId.BOW)?.attackDamage ?: 7.0f
        projectiles.add(
            Projectile(
                x = ox + ndx * 0.6f,
                y = oy + ndy * 0.6f,
                z = oz + ndz * 0.6f,
                vx = ndx * speed,
                vy = ndy * speed + 1.8f,
                vz = ndz * speed,
                damage = bowDmg,
                life = 3.5f,
                tileId = TileId.SWATCH_WOOD,
                fromPlayer = true,
                gravity = 12f,
            )
        )
        bowCooldown = 0.45f
        swingProgress = 1f
        audio.playSword()
        saveDirty = true
        return true
    }

    internal fun tryTillSoil(bx: Int, by: Int, bz: Int): Boolean {
        val held = slots[selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId) ?: return false
        if (heldDef.toolType != ToolType.HOE) return false
        if (!WorldGrid.inBounds(bx, by, bz) || !WorldGrid.inBounds(bx, by + 1, bz)) return false
        val block = world.getBlock(bx, by, bz)
        if ((block != BlockId.DIRT && block != BlockId.GRASS) || world.getBlock(bx, by + 1, bz) != BlockId.AIR) {
            return false
        }
        world.setBlock(bx, by, bz, BlockId.FARMLAND)
        if (heldDef.toolTier != ToolTier.HAND && held.durability > 0) {
            val nd = held.durability - 1
            slots[selectedHotbarIndex] = if (nd <= 0) {
                showToast("${heldDef.name} broke!", 0xFFEF4444)
                InventorySlot()
            } else held.copy(durability = nd)
        }
        swingProgress = 1f
        audio.playPlace()
        spawnBlockParticles(bx + 0.5f, by + 1.0f, bz + 0.5f, TileId.DIRT, 6, 0f)
        saveDirty = true
        return true
    }

    internal fun registerWaterSource(x: Int, y: Int, z: Int) {
        val packed = GrowthNode.packCoord(x, y, z)
        flowingWater.remove(packed)
        waterSources.add(packed)
        sourceWave[packed] = 0
        waterSpreadTimer = 0f
    }

    /**
     * Reconciles flowing water after a block is placed, broken, or a source is scooped.
     * Dries up any flowing tiles that are no longer reachable from an active source,
     * and optionally re-arms wave expansion when a wall blocking a source is opened.
     */
    internal fun reconcileWaterFlow(allowResumeExpand: Boolean = false) {
        if (waterSources.isEmpty() && flowingWater.isEmpty()) return

        // Drop any sources whose voxel is no longer Water (e.g., replaced by solid block or lava)
        val deadSources = waterSources.filter { p ->
            world.getBlock(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p)) != BlockId.WATER
        }
        for (dead in deadSources) {
            waterSources.remove(dead)
            sourceWave.remove(dead)
        }

        // Compute the union of flowing cells currently reachable from all active sources
        val supported = HashSet<Int>()
        for (src in waterSources) {
            val sx = GrowthNode.unpackX(src)
            val sy = GrowthNode.unpackY(src)
            val sz = GrowthNode.unpackZ(src)
            val wave = sourceWave[src] ?: 0
            val reachableNow = computeWaterFlowArea(world, sx, sy, sz, WATER_FLOW_RADIUS, wave)
            supported.addAll(reachableNow)

            if (allowResumeExpand && wave >= WATER_FLOW_RADIUS) {
                // If breaking a wall opened new passable cells inside the circle, resume wave spread from the breach ring
                val fullArea = computeWaterFlowArea(world, sx, sy, sz, WATER_FLOW_RADIUS, WATER_FLOW_RADIUS)
                var minNewRing = Int.MAX_VALUE
                for (p in fullArea) {
                    val x = GrowthNode.unpackX(p)
                    val z = GrowthNode.unpackZ(p)
                    val b = world.getBlock(x, sy, z)
                    if (b == BlockId.AIR || b == BlockId.FIRE) {
                        val dx = x - sx
                        val dz = z - sz
                        val ring = ceil(sqrt((dx * dx + dz * dz).toDouble())).toInt()
                        if (ring < minNewRing) minNewRing = ring
                    }
                }
                if (minNewRing != Int.MAX_VALUE) {
                    sourceWave[src] = (minNewRing - 1).coerceAtLeast(0)
                    waterSpreadTimer = 0f
                }
            }
        }

        // Dry up any flowing water tile that lost connectivity to all active sources
        val toDry = flowingWater.filter { it !in supported }
        if (toDry.isNotEmpty()) {
            for (p in toDry) {
                val x = GrowthNode.unpackX(p)
                val y = GrowthNode.unpackY(p)
                val z = GrowthNode.unpackZ(p)
                if (world.getBlock(x, y, z) == BlockId.WATER) {
                    world.setBlock(x, y, z, BlockId.AIR)
                }
                flowingWater.remove(p)
            }
            saveDirty = true
        }
    }

    internal fun updateWaterFlow(dt: Float) {
        if (waterSources.isEmpty()) return
        val hasPending = waterSources.any { (sourceWave[it] ?: WATER_FLOW_RADIUS) < WATER_FLOW_RADIUS }
        if (!hasPending) return

        waterSpreadTimer += dt
        var reactions = 0
        var changed = false
        while (waterSpreadTimer >= WATER_SPREAD_INTERVAL) {
            waterSpreadTimer -= WATER_SPREAD_INTERVAL
            var anyAdvanced = false
            for (src in waterSources.toList()) {
                val curWave = sourceWave[src] ?: continue
                if (curWave >= WATER_FLOW_RADIUS) continue
                val sx = GrowthNode.unpackX(src)
                val sy = GrowthNode.unpackY(src)
                val sz = GrowthNode.unpackZ(src)
                if (world.getBlock(sx, sy, sz) != BlockId.WATER) {
                    waterSources.remove(src)
                    sourceWave.remove(src)
                    continue
                }
                val nextWave = curWave + 1
                sourceWave[src] = nextWave
                anyAdvanced = true

                val area = computeWaterFlowArea(world, sx, sy, sz, WATER_FLOW_RADIUS, nextWave)
                for (p in area) {
                    if (p == src) continue
                    val x = GrowthNode.unpackX(p)
                    val y = GrowthNode.unpackY(p)
                    val z = GrowthNode.unpackZ(p)
                    val existing = world.getBlock(x, y, z)
                    if (existing == BlockId.AIR || existing == BlockId.FIRE) {
                        world.setBlock(x, y, z, BlockId.WATER)
                        flowingWater.add(p)
                        reactions += applyFluidReaction(world, x, y, z, BlockId.WATER)
                        changed = true
                    }
                }
            }
            if (!anyAdvanced) break
        }
        if (reactions > 0) showToast("Water + Lava = Cobblestone!", 0xFF38BDF8)
        if (changed) saveDirty = true
    }

    private fun advanceGrowth(x: Int, y: Int, z: Int, blockId: Byte, instant: Boolean) {
        val key = GrowthNode.packCoord(x, y, z)
        when (blockId) {
            BlockId.WHEAT_0 -> {
                val next = if (instant) BlockId.WHEAT_2 else BlockId.WHEAT_1
                world.setBlock(x, y, z, next)
                growthNodes[key] = GrowthNode(x, y, z, next, 0f)
            }
            BlockId.WHEAT_1 -> {
                val next = if (instant) BlockId.WHEAT_3 else BlockId.WHEAT_2
                world.setBlock(x, y, z, next)
                if (next == BlockId.WHEAT_3) growthNodes.remove(key) else growthNodes[key] = GrowthNode(x, y, z, next, 0f)
            }
            BlockId.WHEAT_2 -> {
                world.setBlock(x, y, z, BlockId.WHEAT_3)
                growthNodes.remove(key)
            }
            else -> if (BlockRegistry.isSaplingBlock(blockId)) {
                world.growTree(x, y, z, BlockRegistry.logForSapling(blockId))
                growthNodes.remove(key)
            }
        }
        spawnBlockParticles(x + 0.5f, y + 0.5f, z + 0.5f, TileId.SWATCH_GLOW_GREEN, 6, 0.8f)
    }

    private fun updateGrowthNodes(dt: Float) {
        if (growthNodes.isEmpty()) return
        val snapshotKeys = growthNodes.keys.toList()
        for (key in snapshotKeys) {
            val node = growthNodes[key] ?: continue
            val isSapling = BlockRegistry.isSaplingBlock(node.blockId)
            val nearWater = !isSapling && world.isNearWater(node.x, node.y, node.z, radius = 3)
            node.age += dt * growthRateMultiplier(node.blockId, nearWater)
            val threshold = if (isSapling) 26f else 18f
            if (node.age >= threshold) {
                advanceGrowth(node.x, node.y, node.z, node.blockId, instant = false)
                saveDirty = true
            }
        }
    }

    private fun handleSocketEnderEye() {
        if (!portalUnlocked) {
            showToast("Reach Phase 8 (The End) to unlock the End Portal!", 0xFFA78BFA)
            return
        }
        if (portalActive) {
            handleEnterEndPortal()
            return
        }
        if (!InventoryOps.deduct(slots, listOf(RecipeIngredient(ItemId.ENDER_EYE, 1)))) {
            showToast("Craft an Ender Eye first!", 0xFFA78BFA)
            return
        }
        portalEyesSocketed = (portalEyesSocketed + 1).coerceAtMost(ProgressionRegistry.END_PORTAL_REQUIRED_EYES)
        audio.playUpgrade()
        spawnBlockParticles(WorldGrid.PORTAL_X + 0.5f, WorldGrid.PORTAL_Y + 1.0f, WorldGrid.PORTAL_Z + 0.5f, TileId.SWATCH_VOID, 20, 1f)
        if (portalEyesSocketed >= ProgressionRegistry.END_PORTAL_REQUIRED_EYES) {
            portalActive = true
            world.buildEndPortalArch(active = true)
            audio.playBossHorn()
            showToast("END PORTAL IGNITED! Enter to face the Dragon!", 0xFFC084FC)
        } else {
            showToast("Ender Eye socketed ($portalEyesSocketed/6)!", 0xFF14B8A6)
        }
        saveDirty = true
        emitSaveSnapshot()
        pushHudSnapshot()
    }

    private fun handleEnterEndPortal() {
        if (!portalActive) {
            showToast("Socket all 6 Ender Eyes first ($portalEyesSocketed/6).", 0xFFA78BFA)
            return
        }
        if (activeDragon != null) {
            showToast("The Ender Void Dragon is already soaring above!", 0xFFC084FC)
            return
        }
        activeBoss = null
        activeDragon = ActiveDragonState(0.5f, 7.5f, -6f)
        audio.playBossHorn()
        screenShake = 0.7f
        showToast("ENDER VOID DRAGON AWAKENS! Smash the 4 Crystals!", 0xFFC084FC)
        pushHudSnapshot()
    }

    private fun handleCraft(recipeId: String) {
        val recipe = ProgressionRegistry.recipes.find { it.id == recipeId } ?: return
        if (!InventoryOps.deduct(slots, recipe.ingredients)) {
            showToast("Missing ingredients", 0xFFEF4444)
            return
        }
        val outDef = ItemRegistry.get(recipe.outputItemId)
        val enchantableTool = recipe.outputCount == 1 && outDef != null &&
            outDef.toolType != ToolType.NONE && outDef.toolType != ToolType.SWORD
        val rolledEnchant = if (enchantableTool) {
            ProgressionRegistry.rollToolEnchant(rng, forCrafting = true)
        } else {
            ToolEnchant.NONE
        }
        val added = InventoryOps.addItem(slots, recipe.outputItemId, recipe.outputCount, enchant = rolledEnchant)
        if (added < recipe.outputCount) {
            spawnLootDrop(playerX, playerY + 1.0f, playerZ, recipe.outputItemId, recipe.outputCount - added)
        }
        if (rolledEnchant != ToolEnchant.NONE) {
            audio.playLevelUp()
            showToast("Lucky! Crafted ${ItemRegistry.nameOf(recipe.outputItemId)} (${ToolEnchant.displayName(rolledEnchant)})!", 0xFFA78BFA)
        } else {
            audio.playCraft()
            showToast("Crafted ${recipe.outputCount}× ${ItemRegistry.nameOf(recipe.outputItemId)}", 0xFF34D399)
        }
        saveDirty = true
        pushHudSnapshot()
    }

    private fun handleIslandUpgrade(tier: Int) {
        if (tier != islandTier + 1) return
        val def = ProgressionRegistry.islandUpgrades.find { it.tier == tier } ?: return
        if (!InventoryOps.deduct(slots, def.costs)) {
            showToast("Gather required materials first", 0xFFEF4444)
            return
        }
        islandTier = tier
        world.applyIslandUpgrade(tier)
        audio.playUpgrade()
        spawnBlockParticles(0.5f, 1.2f, 0.5f, TileId.SWATCH_GLOW_GREEN, 24, 1f)
        showToast("Unlocked: ${def.name}!", 0xFF34D399)
        saveDirty = true
        emitSaveSnapshot()
        pushHudSnapshot()
    }

    private fun handleSummonBoss(bossId: Int) {
        if (activeBoss != null || activeDragon != null) {
            showToast("Finish the active boss battle first!", 0xFFF59E0B)
            return
        }
        val bossDef = ProgressionRegistry.bosses.find { it.id == bossId } ?: return
        if (!InventoryOps.deduct(slots, listOf(RecipeIngredient(bossDef.orbItemId, 1)))) {
            showToast("Craft a ${ItemRegistry.nameOf(bossDef.orbItemId)} first!", 0xFFA78BFA)
            return
        }
        val sx = if (islandTier >= 2) WorldGrid.ALTAR_X + 0.5f else 0.5f
        val sy = if (islandTier >= 2) WorldGrid.ALTAR_Y + 1.2f else 1.5f
        val sz = if (islandTier >= 2) WorldGrid.ALTAR_Z + 0.5f else -2.2f
        activeBoss = ActiveBossState(bossDef, sx, sy, sz, 180f, bossDef.maxHp)
        audio.playBossHorn()
        screenShake = 0.6f
        spawnBlockParticles(sx, sy + 1f, sz, bossDef.accentTile, 32, 1f)
        showToast("BOSS SUMMONED: ${bossDef.name}!", bossDef.accentColor.toLong() and 0xFFFFFFFFL)
        saveDirty = true
        pushHudSnapshot()
    }

    private fun handleEquipOrUseSlot(slotIndex: Int) {
        if (slotIndex !in 0 until 36) return
        val s = slots[slotIndex]
        if (s.isEmpty) return
        val def = ItemRegistry.get(s.itemId) ?: return
        if (def.armorSlot != null) {
            val targetIdx = def.armorSlot.slotIndex
            val old = slots[targetIdx]
            slots[targetIdx] = s
            slots[slotIndex] = old
            audio.playPlace()
            showToast("Equipped ${def.name}", 0xFF38BDF8)
            saveDirty = true
            pushHudSnapshot()
        } else if (def.category == ItemCategory.FOOD) {
            health = (health + def.healAmount).coerceAtMost(maxHealth)
            hunger = (hunger + def.hungerAmount).coerceAtMost(20f)
            val nc = s.count - 1
            slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
            audio.playPickup()
            showToast("Healed with ${def.name}", 0xFF34D399)
            saveDirty = true
            pushHudSnapshot()
        } else if (def.id == ItemId.ENDER_EYE) {
            handleSocketEnderEye()
        } else if (def.category == ItemCategory.ORB) {
            handleSummonBoss(def.bossTier)
        } else if (slotIndex in 9..35) {
            val old = slots[selectedHotbarIndex]
            slots[selectedHotbarIndex] = s
            slots[slotIndex] = old
            saveDirty = true
            pushHudSnapshot()
        }
    }

    private fun spawnAnimal(kind: AnimalKind, x: Float, y: Float, z: Float) {
        if (animals.size >= MAX_ANIMALS) return
        animals.add(PassiveAnimalEntityState(nextAnimalId++, kind, x, y, z, rng.nextFloat() * 360f))
        saveDirty = true
    }

    private fun updateAnimals(dt: Float) {
        val it = animals.iterator()
        while (it.hasNext()) {
            val a = it.next()
            if (a.hitFlash > 0f) a.hitFlash = (a.hitFlash - dt * 4f).coerceAtLeast(0f)
            if (a.fedTimer > 0f) a.fedTimer -= dt
            a.produceTimer -= dt
            if (a.produceTimer <= 0f) {
                a.produceTimer = 32f + rng.nextFloat() * 16f
                spawnLootDrop(a.x, a.y + 0.6f, a.z, a.kind.interactBonusItemId, 1)
            }
            a.walkTimer -= dt
            if (a.walkTimer <= 0f) {
                a.walkTimer = 1.6f + rng.nextFloat() * 2.8f
                if (rng.nextFloat() < 0.45f) {
                    a.walkDirX = 0f; a.walkDirZ = 0f
                } else {
                    val ang = rng.nextFloat() * 2f * PI.toFloat()
                    a.walkDirX = cos(ang)
                    a.walkDirZ = sin(ang)
                    a.yaw = Math.toDegrees(atan2(a.walkDirX.toDouble(), (-a.walkDirZ).toDouble())).toFloat()
                }
            }
            if (a.walkDirX != 0f || a.walkDirZ != 0f) {
                val spd = if (a.kind == AnimalKind.CHICKEN) 1.0f else 1.25f
                val nx = a.x + a.walkDirX * spd * dt
                val nz = a.z + a.walkDirZ * spd * dt
                val gy = floor(a.y - 0.1f).toInt()
                // Smart ledge-avoidance so passive animals stay safely on your skyblock platform!
                if (BlockRegistry.isSolid(world.getBlock(floor(nx).toInt(), gy, floor(nz).toInt())) &&
                    !BlockRegistry.isSolid(world.getBlock(floor(nx).toInt(), gy + 1, floor(nz).toInt()))
                ) {
                    a.x = nx; a.z = nz
                    a.animPhase += dt * 6f
                } else {
                    a.walkDirX = 0f; a.walkDirZ = 0f
                }
            }
            if (a.y < -12f) it.remove()
        }
    }

    private fun findAnimalInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): PassiveAnimalEntityState? {
        for (a in animals) {
            val tx = a.x - ox; val ty = (a.y + 0.5f) - oy; val tz = a.z - oz
            val dist = sqrt(tx * tx + ty * ty + tz * tz)
            if (dist < 4.0f) {
                val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
                if (dot > 0.78f || dist < 1.8f) return a
            }
        }
        return null
    }

    private fun strikeAnimal(a: PassiveAnimalEntityState) {
        if (attackCooldown > 0f) return
        attackCooldown = 0.34f
        swingProgress = 1f
        audio.playSword()
        val heldDef = ItemRegistry.get(slots[selectedHotbarIndex].itemId)
        val dmg = heldDef?.attackDamage ?: 2.5f
        applyDamageToAnimal(a, dmg)
    }

    private fun applyDamageToAnimal(a: PassiveAnimalEntityState, dmg: Float) {
        a.hp -= dmg
        a.hitFlash = 1f
        spawnBlockParticles(a.x, a.y + 0.5f, a.z, a.kind.primaryTile, 6, 0f)
        if (a.hp <= 0f) {
            spawnLootDrop(a.x, a.y + 0.6f, a.z, a.kind.dropItemId, 1 + rng.nextInt(2))
            if (a.kind == AnimalKind.COW) spawnLootDrop(a.x, a.y + 0.6f, a.z, ItemId.LEATHER, 1)
            animals.remove(a)
            saveDirty = true
        }
    }

    private fun findBossInMeleeCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): ActiveBossState? {
        val b = activeBoss ?: return null
        val tx = b.x - ox
        val ty = (b.y + 1.0f * b.def.scale) - oy
        val tz = b.z - oz
        val dist = sqrt(tx * tx + ty * ty + tz * tz)
        if (dist > 5.0f) return null
        val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
        return if (dot > 0.62f || dist < 2.2f) b else null
    }

    private fun findDragonCrystalInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): EndCrystalState? {
        val d = activeDragon ?: return null
        for (c in d.crystals) {
            if (!c.alive) continue
            val tx = c.x - ox; val ty = c.y - oy; val tz = c.z - oz
            val dist = sqrt(tx * tx + ty * ty + tz * tz)
            if (dist < 16f) {
                val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
                if (dot > 0.90f) return c
            }
        }
        return null
    }

    private fun findDragonInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): ActiveDragonState? {
        val d = activeDragon ?: return null
        val tx = d.x - ox; val ty = d.y - oy; val tz = d.z - oz
        val dist = sqrt(tx * tx + ty * ty + tz * tz)
        if (dist > 14f) return null
        val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
        return if (dot > 0.72f || dist < 4.5f) d else null
    }

    private fun smashDragonCrystal(c: EndCrystalState) {
        c.alive = false
        audio.playBreak(com.example.game.core.SoundKind.GLASS)
        audio.playChest()
        screenShake = 0.55f
        spawnBlockParticles(c.x, c.y, c.z, TileId.SWATCH_VOID, 26, 1f)
        activeDragon?.let {
            it.hp = (it.hp - 40f).coerceAtLeast(10f)
            it.hitFlash = 1f
        }
        showToast("Void Crystal shattered! (-40 Dragon HP)", 0xFFC084FC)
    }

    private fun strikeDragon(d: ActiveDragonState) {
        if (attackCooldown > 0f) return
        attackCooldown = 0.34f
        swingProgress = 1f
        audio.playSword()
        val heldDef = ItemRegistry.get(slots[selectedHotbarIndex].itemId)
        val dmg = (heldDef?.attackDamage ?: 4f) * 1.45f
        applyDamageToDragon(d, dmg)
    }

    private fun applyDamageToDragon(d: ActiveDragonState, dmg: Float) {
        d.hp -= dmg
        d.hitFlash = 1f
        screenShake = 0.25f
        spawnBlockParticles(d.x, d.y, d.z, TileId.DRAGON_SCALE, 10, 1f)
        if (d.hp <= 0f) {
            onDragonDefeated(d)
        }
    }

    private fun onDragonDefeated(d: ActiveDragonState) {
        activeDragon = null
        dragonDefeatedCount++
        val elapsed = (System.currentTimeMillis() - d.spawnTimeMs).coerceAtLeast(1000L)
        if (dragonBestTimeMs == 0L || elapsed < dragonBestTimeMs) dragonBestTimeMs = elapsed
        world.placeDragonEgg()
        audio.playLevelUp()
        audio.playUpgrade()
        spawnBlockParticles(0.5f, 3.5f, 0.5f, TileId.DRAGON_EGG, 48, 1f)
        addXp(650)
        spawnLootDrop(playerX, playerY + 1.2f, playerZ, ItemId.DRAGON_SCALE, 8)
        spawnLootDrop(playerX, playerY + 1.2f, playerZ, ItemId.MYTHRIL_INGOT, 10)
        spawnLootDrop(playerX, playerY + 1.2f, playerZ, ItemId.VOID_ELIXIR, 3)
        showVictoryBanner = true
        showToast("ENDER VOID DRAGON SLAIN! Egg monument raised!", 0xFFFBBF24)
        saveDirty = true
        emitSaveSnapshot()
        pushHudSnapshot()
    }

    private fun updateDragon(dt: Float) {
        val d = activeDragon ?: return
        d.wingPhase += dt * 4.8f
        if (d.hitFlash > 0f) d.hitFlash = (d.hitFlash - dt * 3.5f).coerceAtLeast(0f)

        // Healing from surviving Void Crystals
        val livingCrystals = d.crystals.count { it.alive }
        if (livingCrystals > 0) {
            d.hp = (d.hp + livingCrystals * 1.4f * dt).coerceAtMost(d.maxHp)
        }

        if (d.diving) {
            d.diveTimer -= dt
            val tx = playerX - d.x; val ty = (playerY + 2.2f) - d.y; val tz = playerZ - d.z
            val dist = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.01f)
            d.x += (tx / dist) * 9.5f * dt
            d.y += (ty / dist) * 9.5f * dt
            d.z += (tz / dist) * 9.5f * dt
            d.yaw = Math.toDegrees(atan2(tx.toDouble(), (-tz).toDouble())).toFloat()
            if (dist < 2.2f) {
                damagePlayer(8.5f)
                d.diving = false
            } else if (d.diveTimer <= 0f) {
                d.diving = false
            }
        } else {
            d.orbitAngle += dt * 0.65f
            val rad = 9.5f
            val tx = 0.5f + cos(d.orbitAngle) * rad
            val tz = sin(d.orbitAngle) * rad
            val ty = 5.4f + sin(d.orbitAngle * 2f) * 1.4f
            d.yaw = Math.toDegrees(atan2((tx - d.x).toDouble(), (-(tz - d.z)).toDouble())).toFloat()
            d.x += (tx - d.x) * (dt * 2.5f).coerceAtMost(1f)
            d.y += (ty - d.y) * (dt * 2.5f).coerceAtMost(1f)
            d.z += (tz - d.z) * (dt * 2.5f).coerceAtMost(1f)
        }

        d.attackTimer -= dt
        if (d.attackTimer <= 0f) {
            d.attackTimer = 3.2f
            if (rng.nextFloat() < 0.42f) {
                d.diving = true
                d.diveTimer = 2.4f
            } else {
                val tx = playerX - d.x; val ty = (playerY + 1.0f) - d.y; val tz = playerZ - d.z
                val dist = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.01f)
                projectiles.add(Projectile(d.x, d.y, d.z, (tx / dist) * 8.4f, (ty / dist) * 8.4f, (tz / dist) * 8.4f, 6.5f, 3.8f, TileId.SWATCH_VOID))
            }
        }
    }

    private fun strikeBoss(boss: ActiveBossState) {
        if (attackCooldown > 0f) return
        attackCooldown = 0.34f
        swingProgress = 1f
        audio.playSword()
        val heldDef = ItemRegistry.get(slots[selectedHotbarIndex].itemId)
        val dmg = heldDef?.attackDamage ?: 2.5f
        val kx = boss.x - playerX
        val kz = boss.z - playerZ
        val kl = sqrt(kx * kx + kz * kz).coerceAtLeast(0.01f)
        boss.x += (kx / kl) * 0.45f
        boss.z += (kz / kl) * 0.45f
        applyDamageToBoss(boss, dmg)
    }

    private fun applyDamageToBoss(boss: ActiveBossState, dmg: Float) {
        boss.hp -= dmg
        boss.hitFlash = 1f
        screenShake = 0.22f
        spawnBlockParticles(boss.x, boss.y + 1.2f * boss.def.scale, boss.z, boss.def.accentTile, 10, 1f)
        if (boss.hp <= 0f) {
            onBossDefeated(boss)
        }
    }

    private fun onBossDefeated(boss: ActiveBossState) {
        activeBoss = null
        audio.playLevelUp()
        audio.playChest()
        spawnBlockParticles(boss.x, boss.y + 1.2f, boss.z, TileId.SWATCH_GOLD, 36, 1f)
        addXp(boss.def.rewardXp)
        for (reward in boss.def.rewardItems) {
            spawnLootDrop(boss.x, boss.y + 1.0f, boss.z, reward.itemId, reward.count)
        }
        val elapsed = (System.currentTimeMillis() - boss.spawnTimeMs).coerceAtLeast(500L)
        val prev = bossProgress[boss.def.id]
        bossProgress[boss.def.id] = prev.copy(
            defeatCount = prev.defeatCount + 1,
            bestKillTimeMs = if (prev.bestKillTimeMs == 0L) elapsed else minOf(prev.bestKillTimeMs, elapsed),
            trophyUnlocked = true,
        )
        showToast("${boss.def.name} DEFEATED! Trophy earned!", 0xFFFBBF24)
        saveDirty = true
        emitSaveSnapshot()
        pushHudSnapshot()
    }

    private fun updateBoss(dt: Float) {
        val boss = activeBoss ?: return
        if (boss.hitFlash > 0f) boss.hitFlash = (boss.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (boss.swingAnim > 0f) boss.swingAnim = (boss.swingAnim - dt * 3f).coerceAtLeast(0f)

        val dx = playerX - boss.x
        val dz = playerZ - boss.z
        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        boss.yaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()

        if (dist > 2.2f) {
            val spd = boss.def.moveSpeed
            boss.x = (boss.x + (dx / dist) * spd * dt).coerceIn(-12f, 12f)
            boss.z = (boss.z + (dz / dist) * spd * dt).coerceIn(-17f, 10f)
            boss.walkAnim += dt * 5.2f
        }
        val targetY = maxOf(playerY, 0.9f) + if (boss.def.attackKind == BossAttackKind.VOLLEY) 0.8f else 0.0f
        boss.y += (targetY - boss.y) * (dt * 2.4f).coerceAtMost(1f)

        boss.attackTimer -= dt
        if (boss.attackTimer <= 0f) {
            boss.swingAnim = 1f
            when (boss.def.attackKind) {
                BossAttackKind.SLAM -> {
                    boss.attackTimer = 2.9f
                    shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.8f, 6.2f, boss.def.damage, false, 0.35f, 0.9f, 0.55f))
                }
                BossAttackKind.CHARGE -> {
                    boss.attackTimer = 2.4f
                    boss.x = (boss.x + (dx / dist) * 2.5f).coerceIn(-12f, 12f)
                    boss.z = (boss.z + (dz / dist) * 2.5f).coerceIn(-17f, 10f)
                    if (dist < 4.2f) damagePlayer(boss.def.damage)
                }
                BossAttackKind.VOLLEY -> {
                    boss.attackTimer = 2.5f
                    val dirX = dx / dist; val dirZ = dz / dist
                    for (angle in listOf(-0.22f, 0f, 0.22f)) {
                        val ca = cos(angle); val sa = sin(angle)
                        val vx = (dirX * ca - dirZ * sa) * 6.8f
                        val vz = (dirX * sa + dirZ * ca) * 6.8f
                        projectiles.add(Projectile(boss.x, boss.y + 1.4f, boss.z, vx, -0.3f, vz, boss.def.damage * 0.75f, 3.0f, boss.def.accentTile))
                    }
                }
                BossAttackKind.FLAME_RING -> {
                    boss.attackTimer = 2.3f
                    shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.8f, 7.2f, boss.def.damage, false, 1.0f, 0.45f, 0.12f))
                }
                BossAttackKind.TELEPORT_BARRAGE -> {
                    boss.attackTimer = 2.2f
                    val ang = rng.nextFloat() * 2f * PI.toFloat()
                    boss.x = (playerX + cos(ang) * 4.5f).coerceIn(-11f, 11f)
                    boss.z = (playerZ + sin(ang) * 4.5f).coerceIn(-15f, 9f)
                    val ndx = playerX - boss.x; val ndz = playerZ - boss.z
                    val nd = sqrt(ndx * ndx + ndz * ndz).coerceAtLeast(0.01f)
                    projectiles.add(Projectile(boss.x, boss.y + 1.6f, boss.z, (ndx / nd) * 8.2f, -0.4f, (ndz / nd) * 8.2f, boss.def.damage * 0.8f, 3.0f, boss.def.accentTile))
                    shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.6f, 5.2f, boss.def.damage * 0.75f, false, 0.75f, 0.35f, 1.0f))
                }
            }
        }
    }

    internal fun updateProjectilesAndShockwaves(dt: Float) {
        val pit = projectiles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            if (p.gravity != 0f) p.vy -= p.gravity * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            p.life -= dt

            if (p.fromPlayer) {
                val bx = floor(p.x).toInt()
                val by = floor(p.y).toInt()
                val bz = floor(p.z).toInt()
                if (WorldGrid.inBounds(bx, by, bz) && BlockRegistry.isSolid(world.getBlock(bx, by, bz))) {
                    spawnBlockParticles(p.x, p.y, p.z, p.tileId, 4, 0f)
                    pit.remove()
                    continue
                }
                val boss = activeBoss
                if (boss != null) {
                    val bdx = p.x - boss.x
                    val bdy = p.y - (boss.y + 1.0f * boss.def.scale)
                    val bdz = p.z - boss.z
                    val hitR = 1.25f * boss.def.scale
                    if (bdx * bdx + bdy * bdy + bdz * bdz < hitR * hitR) {
                        applyDamageToBoss(boss, p.damage)
                        pit.remove()
                        continue
                    }
                }
                val dragon = activeDragon
                if (dragon != null) {
                    val crystal = dragon.crystals.firstOrNull { c ->
                        if (!c.alive) return@firstOrNull false
                        val cdx = p.x - c.x; val cdy = p.y - c.y; val cdz = p.z - c.z
                        cdx * cdx + cdy * cdy + cdz * cdz < 1.32f
                    }
                    if (crystal != null) {
                        smashDragonCrystal(crystal)
                        pit.remove()
                        continue
                    }
                    val ddx = p.x - dragon.x; val ddy = p.y - dragon.y; val ddz = p.z - dragon.z
                    if (ddx * ddx + ddy * ddy + ddz * ddz < 4.84f) {
                        applyDamageToDragon(dragon, p.damage)
                        pit.remove()
                        continue
                    }
                }
                val hitAnimal = animals.firstOrNull { a ->
                    val adx = p.x - a.x; val ady = p.y - (a.y + 0.6f); val adz = p.z - a.z
                    adx * adx + ady * ady + adz * adz < 0.72f
                }
                if (hitAnimal != null) {
                    applyDamageToAnimal(hitAnimal, p.damage)
                    pit.remove()
                    continue
                }
                if (p.life <= 0f) {
                    pit.remove()
                }
                continue
            }

            val d = sqrt((p.x - playerX) * (p.x - playerX) + (p.z - playerZ) * (p.z - playerZ))
            if (d < 0.78f && abs(p.y - (playerY + 1.0f)) < 1.2f) {
                damagePlayer(p.damage)
                pit.remove()
            } else if (p.life <= 0f) {
                pit.remove()
            }
        }

        val sit = shockwaves.iterator()
        while (sit.hasNext()) {
            val s = sit.next()
            s.radius += dt * 7.2f
            if (!s.hitPlayer) {
                val d = sqrt((playerX - s.x) * (playerX - s.x) + (playerZ - s.z) * (playerZ - s.z))
                if (abs(d - s.radius) < 0.75f && playerY < 2.1f) {
                    s.hitPlayer = true
                    damagePlayer(s.damage)
                }
            }
            if (s.radius >= s.maxRadius) sit.remove()
        }
    }

    private fun damagePlayer(rawAmount: Float, canKill: Boolean = true) {
        if (invulnTimer > 0f) return
        invulnTimer = 0.65f
        val armor = InventoryOps.totalArmorDefense(slots)
        val reduced = (rawAmount * (1f - (armor / 28f).coerceIn(0f, 0.68f))).coerceAtLeast(1f)
        health -= reduced
        hitFlashAlpha = 0.75f
        screenShake = 0.45f
        audio.playHurt()
        if (health <= 0f) {
            if (canKill) {
                ensureSolidCoreBlock()
                health = maxHealth
                hunger = 20f
                playerX = 0.5f; playerY = 1.6f; playerZ = if (worldMode == WorldMode.CLASSIC) 0.5f else 1.35f
                velX = 0f; velY = 0f; velZ = 0f
                activeBoss = null
                activeDragon = null
                projectiles.clear()
                shockwaves.clear()
                voidRescueAlpha = 1f
                showToast("Defeated! Respawned at One Block.", 0xFFEF4444)
            } else {
                health = 1f
            }
        }
    }

    /** Guarantees the repeatable One Block core at (0,0,0) is always solid so saves cannot trap players in a void loop. */
    internal fun ensureSolidCoreBlock() {
        val cur = world.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z)
        if (!BlockRegistry.isSolid(cur)) {
            val safe = if (BlockRegistry.isSolid(coreBlockId)) coreBlockId else BlockId.GRASS
            coreBlockId = safe
            world.setBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z, safe)
            saveDirty = true
        }
    }

    private fun isTouchingCactus(px: Float, py: Float, pz: Float): Boolean {
        val reach = 0.34f
        val minX = floor(px - reach).toInt()
        val maxX = floor(px + reach).toInt()
        val minY = floor(py + 0.1f).toInt()
        val maxY = floor(py + 1.4f).toInt()
        val minZ = floor(pz - reach).toInt()
        val maxZ = floor(pz + reach).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (world.getBlock(x, y, z) == BlockId.CACTUS) return true
        }
        return false
    }

    private fun updateLootDrops(dt: Float) {
        val magnetRadius = if (worldMode == WorldMode.CLASSIC) 2.2f else 3.2f
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.age += dt
            val dx = playerX - d.x
            val dy = (playerY + 0.9f) - d.y
            val dz = playerZ - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)

            if (d.age > 0.25f && dist < magnetRadius) {
                val pull = 9.5f * dt
                d.x += (dx / dist) * pull
                d.y += (dy / dist) * pull
                d.z += (dz / dist) * pull
                if (dist < 0.75f) {
                    val added = InventoryOps.addItem(slots, d.itemId, d.count)
                    if (added > 0) {
                        audio.playPickup()
                        saveDirty = true
                        it.remove()
                        continue
                    }
                }
            } else {
                d.vy = (d.vy - 18f * dt).coerceAtLeast(-12f)
                d.x += d.vx * dt
                d.y += d.vy * dt
                d.z += d.vz * dt
                d.vx *= 0.92f
                d.vz *= 0.92f
                val gx = floor(d.x).toInt()
                val gy = floor(d.y - 0.15f).toInt()
                val gz = floor(d.z).toInt()
                if (BlockRegistry.isSolid(world.getBlock(gx, gy, gz)) && d.vy < 0f) {
                    d.y = gy + 1.15f
                    d.vy = 0f
                }
            }
            if (d.y < -12f) {
                if (worldMode == WorldMode.CLASSIC) {
                    // Authentic Classic void item loss!
                    showToast("${ItemRegistry.nameOf(d.itemId)} lost to the Void!", 0xFFEF4444)
                } else {
                    InventoryOps.addItem(slots, d.itemId, d.count)
                }
                it.remove()
            } else if (d.age > 45f) {
                InventoryOps.addItem(slots, d.itemId, d.count)
                it.remove()
            }
        }
    }

    private fun updateHungerRegen(dt: Float) {
        hungerTimer += dt
        if (hungerTimer >= 5.5f) {
            hungerTimer = 0f
            if (health < maxHealth && hunger >= 14f) {
                health = (health + 1f).coerceAtMost(maxHealth)
                hunger = (hunger - 0.35f).coerceAtLeast(0f)
            }
        }
    }

    private fun addXp(amount: Int) {
        xp += amount
        val req = level * 35
        if (xp >= req) {
            xp -= req
            level++
            maxHealth = (20f + (level - 1) * 1.0f).coerceAtMost(36f)
            health = maxHealth
            audio.playLevelUp()
            showToast("LEVEL $level! +Max Heart", 0xFFFBBF24)
        }
    }

    private fun spawnLootDrop(x: Float, y: Float, z: Float, itemId: Int, count: Int) {
        val ang = rng.nextFloat() * 2f * PI.toFloat()
        val spd = if (worldMode == WorldMode.CLASSIC) 0.4f + rng.nextFloat() * 0.55f else 1.0f + rng.nextFloat() * 1.1f
        drops.add(LootDrop(x, y, z, cos(ang) * spd, 4.2f, sin(ang) * spd, itemId, count))
    }

    fun spawnBlockParticles(x: Float, y: Float, z: Float, tileId: Int, count: Int, emissive: Float) {
        for (i in 0 until count) {
            if (particles.size >= 220) break
            particles.add(
                Particle(
                    x = x + (rng.nextFloat() - 0.5f) * 0.65f,
                    y = y + (rng.nextFloat() - 0.5f) * 0.65f,
                    z = z + (rng.nextFloat() - 0.5f) * 0.65f,
                    vx = (rng.nextFloat() - 0.5f) * 3.8f,
                    vy = 1.5f + rng.nextFloat() * 3.6f,
                    vz = (rng.nextFloat() - 0.5f) * 3.8f,
                    size = 0.08f + rng.nextFloat() * 0.08f,
                    life = 0.35f + rng.nextFloat() * 0.35f,
                    maxLife = 0.7f,
                    tileId = tileId,
                    emissive = emissive,
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.vy -= 14f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
            i--
        }
    }

    private fun showToast(message: String, accentHex: Long) {
        currentToast = HudToast(toastIdCounter++, message, accentHex)
        toastTimer = 2.6f
    }

    fun emitSaveSnapshot() {
        val chunkCopies = Array(WorldGrid.TOTAL_CHUNKS) { i -> world.chunks[i].copyOf() }
        val slotCopies = Array(InventoryOps.TOTAL_SLOTS) { i -> slots[i].copy() }
        val bossCopies = bossProgress.toList()
        val animalCopies = animals.map { PassiveAnimalSave(it.id, it.kind.name, it.x, it.y, it.z, it.yaw, it.fedTimer, it.produceTimer) }
        val growthCopies = growthNodes.values.map { GrowthNodeSave(it.packedCoord(), it.blockId.toInt(), it.age) }
        val waterFlowCopies = ArrayList<WaterFlowSave>(waterSources.size + flowingWater.size)
        for (src in waterSources) {
            waterFlowCopies.add(WaterFlowSave(src, isSource = true, wave = sourceWave[src] ?: 0))
        }
        for (flw in flowingWater) {
            if (flw !in waterSources) {
                waterFlowCopies.add(WaterFlowSave(flw, isSource = false, wave = 0))
            }
        }
        val meta = WorldMetaData(
            worldMode = worldMode,
            blocksMined = blocksMined,
            phaseIndex = phaseIndex,
            islandTier = islandTier,
            dayTime = dayTime,
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            yaw = yaw,
            pitch = pitch,
            health = health,
            maxHealth = maxHealth,
            hunger = hunger,
            xp = xp,
            level = level,
            selectedHotbarIndex = selectedHotbarIndex,
            cameraMode = cameraMode,
            autoJump = autoJump,
            lookSensitivity = lookSensitivity,
            fov = fov,
            soundEnabled = soundEnabled,
            showFps = showFps,
            coreBlockId = coreBlockId,
            portalUnlocked = portalUnlocked,
            portalEyesSocketed = portalEyesSocketed,
            portalActive = portalActive,
            dragonDefeatedCount = dragonDefeatedCount,
            dragonBestTimeMs = dragonBestTimeMs,
            activeFurnaceRecipeId = activeFurnaceRecipeId,
            furnaceFuelCharges = furnaceFuelCharges,
            furnaceElapsed = furnaceElapsed,
        )
        onRequestSave(SaveSnapshot(meta, chunkCopies, slotCopies, bossCopies, animalCopies, growthCopies, waterFlowCopies))
    }

    fun pushHudSnapshot() {
        val curPhase = ProgressionRegistry.phases[phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)]
        val nextPhase = ProgressionRegistry.nextPhase(phaseIndex)
        val hit = targetHit
        val targetName = if (hit != null) {
            val bid = world.getBlock(hit.x, hit.y, hit.z)
            if (hit.x == 0 && hit.y == 0 && hit.z == 0) "Core: ${BlockRegistry.get(bid).name}" else BlockRegistry.get(bid).name
        } else ""
        val altarDist = sqrt(
            (playerX - 0.5f) * (playerX - 0.5f) + (playerZ - (WorldGrid.ALTAR_Z + 0.5f)) * (playerZ - (WorldGrid.ALTAR_Z + 0.5f))
        )
        val portalDist = sqrt(
            (playerX - 0.5f) * (playerX - 0.5f) + (playerZ - (WorldGrid.PORTAL_Z + 0.5f)) * (playerZ - (WorldGrid.PORTAL_Z + 0.5f))
        )
        val timeLabel = when {
            activeDragon != null -> "The End"
            activeBoss != null -> "Boss Wave"
            dayTime in 0.12f..0.48f -> "Day"
            dayTime in 0.48f..0.60f -> "Sunset"
            dayTime in 0.0f..0.12f -> "Dawn"
            else -> "Night"
        }
        val b = activeBoss
        val bossHud = if (b != null) {
            ActiveBossHud(b.def.id, b.def.name, b.def.title, b.hp.coerceAtLeast(0f), b.def.maxHp, b.def.accentColor.toLong() and 0xFFFFFFFFL)
        } else null
        val dr = activeDragon
        val dragonHud = if (dr != null) {
            DragonHud(dr.hp.coerceAtLeast(0f), dr.maxHp, dr.crystals.count { it.alive })
        } else null

        onHudUpdate(
            HudSnapshot(
                loaded = loaded,
                worldMode = worldMode,
                blocksMined = blocksMined,
                phaseIndex = phaseIndex,
                phaseName = curPhase.name,
                nextPhaseBlocks = nextPhase?.minBlocks ?: (blocksMined + 100),
                phaseStartBlocks = curPhase.minBlocks,
                islandTier = islandTier,
                animalCount = animals.size,
                coreBlockName = BlockRegistry.get(coreBlockId).name,
                targetBlockName = targetName,
                targetDistance = hit?.distance ?: 0f,
                nearAltar = altarDist < 4.5f,
                nearPortal = portalDist < 4.5f,
                portalUnlocked = portalUnlocked,
                portalEyesSocketed = portalEyesSocketed,
                portalActive = portalActive,
                dragonDefeatedCount = dragonDefeatedCount,
                showVictoryBanner = showVictoryBanner,
                breakProgress = breakProgress.coerceIn(0f, 1f),
                health = health,
                maxHealth = maxHealth,
                hunger = hunger,
                armorDefense = InventoryOps.totalArmorDefense(slots),
                level = level,
                xpProgress = (xp.toFloat() / (level * 35).coerceAtLeast(1)).coerceIn(0f, 1f),
                selectedHotbarIndex = selectedHotbarIndex,
                cameraMode = cameraMode,
                isSneaking = input.isSneaking,
                isSprinting = input.isSprinting || (input.sprintUsingJoystick && !input.isSneaking && input.moveY > 0.35f && sqrt(input.moveX * input.moveX + input.moveY * input.moveY) >= 0.88f),
                inWater = inWaterNow,
                gamepadConnected = input.gamepadConnected,
                contextPrompt = computeContextPrompt(),
                hitFlashAlpha = hitFlashAlpha,
                voidRescueAlpha = voidRescueAlpha,
                dayTimeLabel = timeLabel,
                fps = fpsCurrent,
                showFps = showFps,
                soundEnabled = soundEnabled,
                autoJump = autoJump,
                lookSensitivity = lookSensitivity,
                fov = fov,
                slots = slots.toList(),
                bossProgress = bossProgress.toList(),
                activeBoss = bossHud,
                activeDragon = dragonHud,
                toast = currentToast,
                hasExistingSave = hasExistingSave,
                coordsText = "${floor(playerX).toInt()}, ${floor(playerY).toInt()}, ${floor(playerZ).toInt()}",
                activeFurnaceRecipeId = activeFurnaceRecipeId,
                furnaceProgress = activeFurnaceRecipeId?.let { id ->
                    val dur = ProgressionRegistry.furnaceRecipes.find { it.id == id }?.cookSeconds ?: 4.0f
                    (furnaceElapsed / dur).coerceIn(0f, 1f)
                } ?: 0f,
                furnaceFuelCharges = furnaceFuelCharges,
            )
        )
    }
}
