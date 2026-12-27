package com.example.game.sim

import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.ItemId
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure, stateless block rules: harvesting tables, gravity cascades, air-bridge target finding,
 * fluid reactions, circular water-flow BFS, surface flora sprouting, and placement validators.
 */
object BlockMechanics {
    const val WATER_FLOW_RADIUS = 8
    const val WATER_SPREAD_INTERVAL = 0.50f
    const val MAX_WATER_WAVE = 48
    const val WATER_SOURCE_CONVERT_NEIGHBORS = 2
    const val LAVA_FLOW_RADIUS = 4
    const val LAVA_SPREAD_INTERVAL = 1.0f
    const val MAX_LAVA_WAVE = 48
    const val LAVA_SOURCE_CONVERT_NEIGHBORS = 3
    const val STEP_HEIGHT = 0.55f
    const val WHEAT_GROW_INTERVAL = 90f
    const val COLUMN_GROW_INTERVAL = 110f
    const val SAPLING_GROW_INTERVAL = 150f

    internal val CARDINAL_OFFSETS = arrayOf(
        intArrayOf(1, 0),
        intArrayOf(-1, 0),
        intArrayOf(0, 1),
        intArrayOf(0, -1),
    )

    fun isStairBlock(blockId: Byte): Boolean =
        blockId == BlockId.WOOD_STAIRS || blockId == BlockId.COBBLE_STAIRS

    /**
     * True if an AABB overlaps any solid sub-box of block (bx, by, bz).
     * Stairs match their visual two-step mesh rotated by [BlockOrientation.facingFromState]:
     * full 0.5-tall tread plus upper riser on the rear half opposite the stair's front facing.
     */
    fun blockIntersectsAabb(
        blockId: Byte,
        bx: Int,
        by: Int,
        bz: Int,
        minX: Float,
        minY: Float,
        minZ: Float,
        maxX: Float,
        maxY: Float,
        maxZ: Float,
        blockState: Int = 0,
        tallFences: Boolean = false,
    ): Boolean {
        if (maxX <= bx + 0.002f || minX >= bx + 0.998f || maxZ <= bz + 0.002f || minZ >= bz + 0.998f) return false
        return when {
            tallFences && com.example.game.core.CddaTraversalRules.isClimbableFence(blockId) ->
                minY < by + com.example.game.core.CddaTraversalRules.CDDA_FENCE_COLLISION_HEIGHT && maxY > by + 0.002f
            blockId == BlockId.STONE_SLAB -> minY < by + 0.498f && maxY > by + 0.002f
            isStairBlock(blockId) -> {
                if (minY < by + 0.498f && maxY > by + 0.002f) return true
                if (minY >= by + 0.998f || maxY <= by + 0.502f) return false
                when (BlockOrientation.facingFromState(blockState)) {
                    BlockOrientation.FACING_WEST -> maxX > bx + 0.502f && minX < bx + 0.998f
                    BlockOrientation.FACING_NORTH -> maxZ > bz + 0.502f && minX < bx + 0.998f && minZ < bz + 0.998f
                    BlockOrientation.FACING_EAST -> minX < bx + 0.498f && maxX > bx + 0.002f
                    else -> minZ < bz + 0.498f && maxZ > bz + 0.002f
                }
            }
            else -> minY < by + 0.998f && maxY > by + 0.002f
        }
    }

    /**
     * Highest solid top surface of block (bx, by, bz) supporting horizontal footprint [minX..maxX, minZ..maxZ],
     * or null when the footprint does not overlap the block's solid geometry.
     */
    fun blockSupportTopAt(
        blockId: Byte,
        bx: Int,
        by: Int,
        bz: Int,
        minX: Float,
        minZ: Float,
        maxX: Float,
        maxZ: Float,
        blockState: Int = 0,
        tallFences: Boolean = false,
    ): Float? {
        if (maxX <= bx + 0.001f || minX >= bx + 0.999f || maxZ <= bz + 0.001f || minZ >= bz + 0.999f) return null
        if (tallFences && com.example.game.core.CddaTraversalRules.isClimbableFence(blockId)) return null
        return when {
            blockId == BlockId.STONE_SLAB -> by + 0.5f
            isStairBlock(blockId) -> {
                val hitsUpper = when (BlockOrientation.facingFromState(blockState)) {
                    BlockOrientation.FACING_WEST -> maxX > bx + 0.5f
                    BlockOrientation.FACING_NORTH -> maxZ > bz + 0.5f
                    BlockOrientation.FACING_EAST -> minX < bx + 0.5f
                    else -> minZ < bz + 0.5f
                }
                if (hitsUpper) by + 1.0f else by + 0.5f
            }
            else -> by + 1.0f
        }
    }

    /** True for blocks with normal tap behaviors that crouching with a block bypasses. */
    fun isInteractiveBlock(blockId: Byte): Boolean =
        blockId == BlockId.ALTAR_PEDESTAL ||
            blockId == BlockId.PORTAL_FRAME ||
            blockId == BlockId.PORTAL_VORTEX ||
            blockId == BlockId.CRAFT_TABLE ||
            blockId == BlockId.FURNACE ||
            blockId == BlockId.BONUS_CHEST ||
            blockId == BlockId.CHEST ||
            blockId == BlockId.SIGN ||
            blockId == BlockId.WOOD_DOOR ||
            blockId == BlockId.IRON_DOOR ||
            blockId == BlockId.REINFORCED_DOOR ||
            blockId == BlockId.BUNKER_DOOR ||
            blockId == BlockId.MANHOLE_HATCH ||
            blockId == BlockId.LEVER ||
            blockId == BlockId.JUKEBOX ||
            blockId == BlockId.COMPOSTER ||
            blockId == BlockId.COMPUTER_TERMINAL

    /** Calculates one growth tick step: water accelerates crops (3.0x) but never accelerates saplings (1.0x). */
    fun growthRateMultiplier(blockId: Byte, nearWater: Boolean): Float =
        if (!BlockRegistry.isSaplingBlock(blockId) && nearWater) 3.0f else 1.0f

    /** Base seconds required to trigger one natural growth roll (before water multiplier). */
    fun growthIntervalSeconds(blockId: Byte): Float = when {
        BlockRegistry.isSaplingBlock(blockId) -> SAPLING_GROW_INTERVAL
        blockId == BlockId.CACTUS || blockId == BlockId.SUGAR_CANE ||
            blockId == BlockId.BAMBOO || blockId == BlockId.KELP -> COLUMN_GROW_INTERVAL
        else -> WHEAT_GROW_INTERVAL
    }

    /**
     * Probability of advancing when a plant's growth timer completes.
     * Starts low for slow natural pacing and rises on every failed roll until guaranteed (1.0).
     */
    fun growthSuccessChance(blockId: Byte, failedRolls: Int): Float {
        val rolls = failedRolls.coerceAtLeast(0)
        val base = if (BlockRegistry.isSaplingBlock(blockId)) 0.20f else 0.25f
        return (base + rolls * 0.20f).coerceIn(0f, 1f)
    }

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
        playerHeight: Float = GameSimulation.CROUCH_HEIGHT,
        maxDist: Float = 4.6f,
    ): Triple<Int, Int, Int>? {
        val hw = 0.28f
        fun overlapsPlayer(bx: Int, by: Int, bz: Int): Boolean =
            playerX + hw > bx && playerX - hw < bx + 1f &&
                playerY + playerHeight > by && playerY + 0.04f < by + 1f &&
                playerZ + hw > bz && playerZ - hw < bz + 1f

        val step = 0.20f
        var t = 0.45f
        var prevX = Int.MIN_VALUE
        var prevY = Int.MIN_VALUE
        var prevZ = Int.MIN_VALUE
        while (t <= maxDist) {
            val wx = floor(ox + dx * t).toInt()
            val wy = floor(oy + dy * t).toInt()
            val wz = floor(oz + dz * t).toInt()
            if ((wx != prevX || wy != prevY || wz != prevZ) && world.inBounds(wx, wy, wz)) {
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
            if (world.inBounds(tx, baseY, tz) &&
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

    /** Returns true if flowing water can enter and pass through this block type. */
    fun isWaterPassable(blockId: Byte): Boolean =
        blockId == BlockId.AIR || blockId == BlockId.WATER || blockId == BlockId.FIRE ||
            blockId == BlockId.SEAGRASS || blockId == BlockId.KELP

    /** Returns true if flowing lava can enter and pass through this block type. */
    fun isLavaPassable(blockId: Byte): Boolean =
        blockId == BlockId.AIR || blockId == BlockId.LAVA || blockId == BlockId.FIRE

    /** Returns true if Cactus can be placed at (x, y, z): requires Sand, Red Sand, or Cactus directly underneath. */
    fun canPlaceCactus(world: WorldGrid, x: Int, y: Int, z: Int): Boolean {
        if (!world.inBounds(x, y, z)) return false
        val below = world.getBlock(x, y - 1, z)
        return below == BlockId.SAND || below == BlockId.RED_SAND || below == BlockId.CACTUS
    }

    /** Returns true if Bamboo can be placed at (x, y, z): requires a solid block (including Bamboo) directly underneath. */
    fun canPlaceBamboo(world: WorldGrid, x: Int, y: Int, z: Int): Boolean {
        if (!world.inBounds(x, y, z)) return false
        val below = world.getBlock(x, y - 1, z)
        return below == BlockId.BAMBOO || BlockRegistry.isSolid(below)
    }

    /** Returns true if Sugar Cane can be placed at (x, y, z): stacked on Sugar Cane, or on soil/sand adjacent to Water. */
    fun canPlaceSugarCane(world: WorldGrid, x: Int, y: Int, z: Int): Boolean {
        if (!world.inBounds(x, y, z)) return false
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
                    if (!world.inBounds(x, aboveY, z)) continue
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
                            val mushroom = if (rng.nextBoolean()) BlockId.RED_MUSHROOM else BlockId.BROWN_MUSHROOM
                            candidates.add(abovePacked to mushroom)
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
        world.setBlock(
            GrowthNode.unpackX(chosen.first),
            GrowthNode.unpackY(chosen.first),
            GrowthNode.unpackZ(chosen.first),
            chosen.second,
        )
        return chosen
    }

    private data class WaterFloodNode(
        val packed: Int,
        val ox: Int,
        val oz: Int,
        val step: Int,
    )

    /**
     * Gravity-first 3D fluid flow BFS shared by water and lava:
     * - Whenever `(x, y - 1, z)` is passable within bounds, fluid cascades straight downward
     *   without spreading mid-air horizontally, resetting its horizontal origin upon landing.
     * - Whenever supported directly below by a non-passable block (above `WORLD_MIN_Y`),
     *   fluid spreads 4-directionally up to a circular radius of [maxRadius] tiles.
     * Returns a map of reachable packed coordinates to their BFS wave step distance.
     */
    fun computeFluidFlowSteps(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int,
        maxSteps: Int = Int.MAX_VALUE,
        isPassable: (Byte) -> Boolean,
    ): Map<Int, Int> {
        val result = LinkedHashMap<Int, Int>()
        if (!world.inBounds(sourceX, sourceY, sourceZ)) return result
        val maxDistSq = maxRadius * maxRadius
        val queue = ArrayDeque<WaterFloodNode>()
        val startPacked = GrowthNode.packCoord(sourceX, sourceY, sourceZ)
        result[startPacked] = 0
        queue.add(WaterFloodNode(startPacked, sourceX, sourceZ, 0))

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur.step >= maxSteps) continue
            val cx = GrowthNode.unpackX(cur.packed)
            val cy = GrowthNode.unpackY(cur.packed)
            val cz = GrowthNode.unpackZ(cur.packed)

            val belowY = cy - 1
            val canFlowDown = belowY >= world.minY && isPassable(world.getBlock(cx, belowY, cz))
            if (canFlowDown) {
                val dp = GrowthNode.packCoord(cx, belowY, cz)
                val nextStep = cur.step + 1
                if (dp !in result) {
                    result[dp] = nextStep
                    queue.add(WaterFloodNode(dp, cx, cz, nextStep))
                }
                continue
            }

            // Do not fan out horizontally over the bottom void boundary
            if (belowY < world.minY) continue

            // Supported below by a solid / non-passable block -> spread horizontally within circular radius
            for (off in CARDINAL_OFFSETS) {
                val nx = cx + off[0]
                val nz = cz + off[1]
                if (!world.inBounds(nx, cy, nz)) continue
                val dx = nx - cur.ox
                val dz = nz - cur.oz
                if (dx * dx + dz * dz > maxDistSq) continue
                val np = GrowthNode.packCoord(nx, cy, nz)
                if (np in result) continue
                if (!isPassable(world.getBlock(nx, cy, nz))) continue
                val nextStep = cur.step + 1
                result[np] = nextStep
                queue.add(WaterFloodNode(np, cur.ox, cur.oz, nextStep))
            }
        }
        return result
    }

    fun computeWaterFlowSteps(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int = WATER_FLOW_RADIUS,
        maxSteps: Int = Int.MAX_VALUE,
    ): Map<Int, Int> = computeFluidFlowSteps(world, sourceX, sourceY, sourceZ, maxRadius, maxSteps, ::isWaterPassable)

    fun computeWaterFlowArea(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int = WATER_FLOW_RADIUS,
        maxRing: Int = Int.MAX_VALUE,
    ): Set<Int> = computeWaterFlowSteps(world, sourceX, sourceY, sourceZ, maxRadius, maxRing).keys

    /** Immediately floods all reachable water tiles (including downward waterfalls and supported platforms). */
    fun applyWaterFlow(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int = WATER_FLOW_RADIUS,
    ): Int {
        val area = computeWaterFlowArea(world, sourceX, sourceY, sourceZ, maxRadius, Int.MAX_VALUE)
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

    fun computeLavaFlowSteps(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int = LAVA_FLOW_RADIUS,
        maxSteps: Int = Int.MAX_VALUE,
    ): Map<Int, Int> = computeFluidFlowSteps(world, sourceX, sourceY, sourceZ, maxRadius, maxSteps, ::isLavaPassable)

    fun computeLavaFlowArea(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int = LAVA_FLOW_RADIUS,
        maxRing: Int = Int.MAX_VALUE,
    ): Set<Int> = computeLavaFlowSteps(world, sourceX, sourceY, sourceZ, maxRadius, maxRing).keys

    /** Immediately floods all reachable lava tiles (downward cascades + radius-4 horizontal spread). */
    fun applyLavaFlow(
        world: WorldGrid,
        sourceX: Int,
        sourceY: Int,
        sourceZ: Int,
        maxRadius: Int = LAVA_FLOW_RADIUS,
    ): Int {
        val area = computeLavaFlowArea(world, sourceX, sourceY, sourceZ, maxRadius, Int.MAX_VALUE)
        val sourcePacked = GrowthNode.packCoord(sourceX, sourceY, sourceZ)
        var placed = 0
        for (packed in area) {
            if (packed == sourcePacked) continue
            val x = GrowthNode.unpackX(packed)
            val y = GrowthNode.unpackY(packed)
            val z = GrowthNode.unpackZ(packed)
            val existing = world.getBlock(x, y, z)
            if (existing == BlockId.AIR || existing == BlockId.FIRE) {
                world.setBlock(x, y, z, BlockId.LAVA)
                applyFluidReaction(world, x, y, z, BlockId.LAVA)
                placed++
            }
        }
        return placed
    }

    fun isToolSufficient(def: BlockDef, toolType: ToolType, toolTier: ToolTier): Boolean =
        def.requiredTool == ToolType.NONE ||
            (toolType == def.requiredTool && toolTier.level >= def.minToolTier.level)

    /**
     * Returns a clear player-facing reason when [toolType]/[toolTier] cannot dismantle [def],
     * distinguishing missing tool, wrong tool type, and insufficient tool strength.
     */
    fun toolFailureReason(def: BlockDef, toolType: ToolType, toolTier: ToolTier): String? {
        if (def.requiredTool == ToolType.NONE) return null
        val reqToolLabel = friendlyToolName(def.requiredTool)
        val reqFull = if (def.minToolTier.level <= ToolTier.WOOD.level) {
            reqToolLabel
        } else {
            "${def.minToolTier.label} $reqToolLabel"
        }
        return when {
            toolType == ToolType.NONE || toolTier == ToolTier.HAND ->
                "Need $reqFull to dismantle ${def.name}."
            toolType != def.requiredTool ->
                "Wrong tool type (${friendlyToolName(toolType)})! Needs $reqFull."
            toolTier.level < def.minToolTier.level ->
                "Tool too weak (${toolTier.label})! Needs $reqFull strength."
            else -> null
        }
    }

    private fun friendlyToolName(type: ToolType): String = when (type) {
        ToolType.PICKAXE -> "Pickaxe/Crowbar"
        ToolType.AXE -> "Axe/Hatchet"
        ToolType.SHOVEL -> "Shovel"
        ToolType.SWORD -> "Blade"
        ToolType.SHEARS -> "Shears"
        ToolType.HOE -> "Hoe"
        ToolType.NONE -> "Hand"
    }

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
                HarvestOutcome(emptyList(), 0, missingToolHint = "Requires $reqName!", missingToolName = reqName)
            }
        }

        if (BlockRegistry.isLeafBlock(blockId)) {
            return if (toolType == ToolType.SHEARS || silk) {
                HarvestOutcome(listOf((blockId.toInt() and 0xFF) to 1), 0)
            } else {
                val out = mutableListOf<Pair<Int, Int>>()
                if (rng.nextFloat() < 0.14f) out.add(BlockRegistry.saplingItemForLeaves(blockId) to 1)
                if (rng.nextFloat() < 0.10f) out.add(ItemId.STICK to 1)
                if (rng.nextFloat() < 0.08f) out.add(ItemId.APPLE to 1)
                HarvestOutcome(out, def.xpDrop)
            }
        }

        if (blockId == BlockId.SHORT_GRASS) {
            return if (toolType == ToolType.SHEARS || silk) {
                HarvestOutcome(listOf((blockId.toInt() and 0xFF) to 1), 0)
            } else {
                val out = if (rng.nextFloat() < 0.18f) listOf(ItemId.WHEAT_SEEDS to 1) else emptyList()
                HarvestOutcome(out, 0)
            }
        }

        if (blockId == BlockId.FERN || blockId == BlockId.POPPY || blockId == BlockId.DANDELION ||
            blockId == BlockId.RED_MUSHROOM || blockId == BlockId.BROWN_MUSHROOM ||
            blockId == BlockId.SEAGRASS || blockId == BlockId.KELP
        ) {
            if (toolType == ToolType.SHEARS || silk) {
                return HarvestOutcome(listOf((blockId.toInt() and 0xFF) to 1), 0)
            }
        }

        if (blockId == BlockId.AMETHYST_CLUSTER) {
            if (silk && toolType == ToolType.PICKAXE) {
                return HarvestOutcome(listOf((blockId.toInt() and 0xFF) to 1), 0)
            }
            if (toolType != ToolType.PICKAXE) {
                return HarvestOutcome(listOf(ItemId.AMETHYST_SHARD to 2), def.xpDrop / 2)
            }
            val qty = applyFortuneQty(4, fortune, 16, rng)
            return HarvestOutcome(listOf(ItemId.AMETHYST_SHARD to qty), def.xpDrop)
        }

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

        if (blockId == BlockId.ICE) {
            return if (silk) {
                HarvestOutcome(listOf(BlockId.ICE.toInt() to 1), 0)
            } else {
                HarvestOutcome(emptyList(), 0, replaceWithBlock = BlockId.WATER)
            }
        }

        if (silk && def.silkTouchDropsSelf) {
            return HarvestOutcome(listOf((blockId.toInt() and 0xFF) to 1), 0)
        }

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
        if (!world.inBounds(x, y, z)) return y
        if (x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) return y
        val id = world.getBlock(x, y, z)
        if (!BlockRegistry.get(id).gravity) return y
        var targetY = y
        while (targetY > world.minY && !BlockRegistry.isSolid(world.getBlock(x, targetY - 1, z))) {
            targetY--
        }
        if (targetY == y) return y
        world.setBlock(x, y, z, BlockId.AIR)
        if (targetY > world.minY || BlockRegistry.isSolid(world.getBlock(x, targetY - 1, z))) {
            world.setBlock(x, targetY, z, id)
            return targetY
        }
        return Int.MIN_VALUE // fell into the void
    }

    /** Cascades gravity upward above a newly vacated cell. */
    fun applyGravityAbove(world: WorldGrid, x: Int, startY: Int, z: Int) {
        var cy = startY + 1
        while (cy <= world.maxY) {
            val id = world.getBlock(x, cy, z)
            if (!BlockRegistry.get(id).gravity) break
            applyGravityAt(world, x, cy, z)
            cy++
        }
    }

    /** True if any of the 4 horizontal orthogonal neighbor blocks are solid. */
    fun hasSolidHorizontalNeighbor(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
        BlockRegistry.isSolid(world.getBlock(x + 1, y, z)) ||
            BlockRegistry.isSolid(world.getBlock(x - 1, y, z)) ||
            BlockRegistry.isSolid(world.getBlock(x, y, z + 1)) ||
            BlockRegistry.isSolid(world.getBlock(x, y, z - 1))

    /**
     * Returns true when a block at (x, y, z) has lost its required support.
     * Only solid non-gravity blocks (excluding cactus/bamboo), water source/fluid blocks,
     * and protected portal vortex cells remain unsupported.
     * Floor-or-wall attachments (torches, redstone torches, signs, levers) require either
     * a solid floor below or at least one adjacent horizontal solid wall block.
     * Wall-only attachments (paintings, ladders) require at least one adjacent solid wall block.
     */
    fun isUnsupportedAt(world: WorldGrid, x: Int, y: Int, z: Int): Boolean {
        if (!world.inBounds(x, y, z)) return false
        val id = world.getBlock(x, y, z)
        if (id == BlockId.AIR || id == BlockId.WATER || id == BlockId.LAVA || id == BlockId.PORTAL_VORTEX) {
            return false
        }
        val below = world.getBlock(x, y - 1, z)
        return when (id) {
            BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2, BlockId.WHEAT_3 ->
                !(BlockRegistry.isFarmlandBlock(below) || below == BlockId.DIRT || below == BlockId.GRASS)
            BlockId.CACTUS ->
                !canPlaceCactus(world, x, y, z)
            BlockId.SUGAR_CANE ->
                !(below == BlockId.SUGAR_CANE || BlockRegistry.isSolid(below))
            BlockId.BAMBOO ->
                !canPlaceBamboo(world, x, y, z)
            BlockId.KELP ->
                !(below == BlockId.KELP || BlockRegistry.isSolid(below))
            BlockId.TORCH, BlockId.REDSTONE_TORCH, BlockId.SIGN, BlockId.LEVER ->
                !(BlockRegistry.isSolid(below) || hasSolidHorizontalNeighbor(world, x, y, z))
            BlockId.PAINTING, BlockId.LADDER ->
                !hasSolidHorizontalNeighbor(world, x, y, z)
            else ->
                !BlockRegistry.isSolid(id) && !BlockRegistry.isSolid(below)
        }
    }
}
