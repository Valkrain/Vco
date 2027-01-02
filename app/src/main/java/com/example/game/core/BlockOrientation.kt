package com.example.game.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Canonical 4-way horizontal orientation encoding packed into bits 4..5 of [blockStates].
 *
 * Bits 0..3 remain free for existing per-block state (door open bit 0, lever on bit 0,
 * jukebox track 0..5, painting variant 0..11), keeping all existing saves and defaults
 * (state = 0 -> [FACING_SOUTH] / +Z) 100% backwards-compatible.
 */
object BlockOrientation {
    const val FACING_SOUTH = 0 // +Z (default / legacy front)
    const val FACING_WEST = 1  // -X (90 deg CW from South when viewed from +Y)
    const val FACING_NORTH = 2 // -Z (180 deg)
    const val FACING_EAST = 3  // +X (270 deg CW / 90 deg CCW from South)

    const val FACING_SHIFT = 4
    const val FACING_MASK = 0x30
    const val PAINTING_VARIANT_MASK = 0x0F
    const val DOOR_OPEN_BIT = 0x01
    const val DOOR_LATCH_BIT = 0x02
    const val DOOR_LOCKED_BIT = 0x04
    const val DOOR_BARRICADED_BIT = 0x08
    const val DOOR_UPPER_HALF_BIT = 0x40

    fun isDoorOpenBit(state: Int): Boolean = (state and DOOR_OPEN_BIT) != 0

    fun isDoorLatchedBit(state: Int): Boolean = (state and DOOR_LATCH_BIT) != 0

    fun isDoorLockedBit(state: Int): Boolean = (state and DOOR_LOCKED_BIT) != 0

    fun isDoorBarricadedBit(state: Int): Boolean = (state and DOOR_BARRICADED_BIT) != 0

    fun isDoorUpperHalf(state: Int): Boolean = (state and DOOR_UPPER_HALF_BIT) != 0

    fun withDoorUpperHalf(state: Int, upper: Boolean): Int =
        if (upper) (state or DOOR_UPPER_HALF_BIT) else (state and DOOR_UPPER_HALF_BIT.inv())

    fun withDoorLatched(state: Int, latched: Boolean): Int =
        if (latched) (state or DOOR_LATCH_BIT) and DOOR_OPEN_BIT.inv() else state and DOOR_LATCH_BIT.inv()

    fun withDoorLocked(state: Int, locked: Boolean): Int =
        if (locked) (state or DOOR_LOCKED_BIT) and DOOR_OPEN_BIT.inv() else state and DOOR_LOCKED_BIT.inv()

    fun withDoorBarricaded(state: Int, barricaded: Boolean): Int =
        if (barricaded) (state or DOOR_BARRICADED_BIT) and DOOR_OPEN_BIT.inv() else state and DOOR_BARRICADED_BIT.inv()

    /** Extracts cardinal facing (0..3) from a packed block state integer. */
    fun facingFromState(state: Int): Int = (state ushr FACING_SHIFT) and 0x3

    /** Returns [baseState] with its facing bits (4..5) replaced by [facing]. */
    fun withFacing(baseState: Int, facing: Int): Int =
        (baseState and FACING_MASK.inv()) or ((facing and 0x3) shl FACING_SHIFT)

    /** Extracts painting art variant index (0..11) from a packed painting block state. */
    fun paintingVariant(state: Int): Int = (state and PAINTING_VARIANT_MASK) % 12

    /** Packs painting variant (bits 0..3) and wall facing (bits 4..5) into one block state int. */
    fun encodePaintingState(variant: Int, facing: Int): Int =
        withFacing((variant.coerceAtLeast(0) % 12) and PAINTING_VARIANT_MASK, facing)

    /**
     * Computes the cardinal facing pointing TOWARD the player given their horizontal look vector
     * `(lookDx, lookDz)` (falling back to [yawDeg] when looking straight up/down).
     */
    fun facingTowardPlayer(lookDx: Float, lookDz: Float, yawDeg: Float = 0f): Int {
        var lx = lookDx
        var lz = lookDz
        if (abs(lx) + abs(lz) < 1e-4f) {
            val rad = Math.toRadians(yawDeg.toDouble())
            lx = sin(rad).toFloat()
            lz = (-cos(rad)).toFloat()
        }
        return if (abs(lx) > abs(lz)) {
            if (lx > 0f) FACING_WEST else FACING_EAST
        } else {
            if (lz <= 0f) FACING_SOUTH else FACING_NORTH
        }
    }

    /**
     * Converts a clicked wall face normal `(nx, nz)` into the outward cardinal facing for
     * wall-mounted placeables (ladders, paintings), or null for floor/ceiling clicks.
     */
    fun facingFromWallNormal(nx: Int, nz: Int): Int? = when {
        nz > 0 -> FACING_SOUTH
        nx < 0 -> FACING_WEST
        nz < 0 -> FACING_NORTH
        nx > 0 -> FACING_EAST
        else -> null
    }

    /**
     * Picks the best facing for a wall-mounted panel (`LADDER`, `PAINTING`):
     * 1) If placed against a vertical wall face (`hitNx != 0 || hitNz != 0`), face outward from that wall.
     * 2) Otherwise check whether a solid wall exists directly behind the player's facing direction.
     * 3) Otherwise snap to an adjacent solid wall if present, else face the player.
     */
    fun resolveWallPanelFacing(
        world: WorldGrid,
        px: Int,
        py: Int,
        pz: Int,
        hitNx: Int,
        hitNz: Int,
        lookDx: Float,
        lookDz: Float,
        yawDeg: Float,
    ): Int {
        facingFromWallNormal(hitNx, hitNz)?.let { return it }
        val playerFacing = facingTowardPlayer(lookDx, lookDz, yawDeg)
        val (bdx, bdz) = backOffset(playerFacing)
        if (BlockRegistry.isSolid(world.getBlock(px + bdx, py, pz + bdz))) {
            return playerFacing
        }
        val candidates = intArrayOf(FACING_SOUTH, FACING_WEST, FACING_NORTH, FACING_EAST)
        for (f in candidates) {
            val (ox, oz) = backOffset(f)
            if (BlockRegistry.isSolid(world.getBlock(px + ox, py, pz + oz))) return f
        }
        return playerFacing
    }

    /**
     * Resolves curtain/window facing from adjacent wall or window blocks so drawn curtains
     * always align flush with the wall axis (E-W wall -> N/S facing; N-S wall -> E/W facing).
     */
    fun resolveWindowWallFacing(
        world: WorldGrid,
        x: Int,
        y: Int,
        z: Int,
        fallbackFacing: Int,
    ): Int {
        fun isWallOrWindow(wx: Int, wy: Int, wz: Int): Boolean {
            if (!world.inBounds(wx, wy, wz)) return false
            val b = world.getBlock(wx, wy, wz)
            return BlockRegistry.isSolid(b) ||
                b == BlockId.CRACKED_GLASS ||
                b == BlockId.VOID_GLASS ||
                b == BlockId.SOLAR_GLASS ||
                b == BlockId.WINDOW_CURTAIN_CLOSED
        }
        val xWalls = (if (isWallOrWindow(x - 1, y, z)) 1 else 0) + (if (isWallOrWindow(x + 1, y, z)) 1 else 0)
        val zWalls = (if (isWallOrWindow(x, y, z - 1)) 1 else 0) + (if (isWallOrWindow(x, y, z + 1)) 1 else 0)
        return when {
            xWalls > zWalls -> if (fallbackFacing == FACING_NORTH || fallbackFacing == FACING_SOUTH) fallbackFacing else FACING_SOUTH
            zWalls > xWalls -> if (fallbackFacing == FACING_EAST || fallbackFacing == FACING_WEST) fallbackFacing else FACING_EAST
            else -> fallbackFacing
        }
    }

    /**
     * Resolves rail orientation (N/S vs E/W) from neighboring subway/third rails, falling back to [fallbackFacing].
     */
    fun resolveRailFacing(
        world: WorldGrid,
        x: Int,
        y: Int,
        z: Int,
        fallbackFacing: Int,
    ): Int {
        fun isRail(wx: Int, wy: Int, wz: Int): Boolean {
            if (!world.inBounds(wx, wy, wz)) return false
            val b = world.getBlock(wx, wy, wz)
            return b == BlockId.SUBWAY_RAIL || b == BlockId.THIRD_RAIL
        }
        val xRails = (if (isRail(x - 1, y, z)) 1 else 0) + (if (isRail(x + 1, y, z)) 1 else 0)
        val zRails = (if (isRail(x, y, z - 1)) 1 else 0) + (if (isRail(x, y, z + 1)) 1 else 0)
        return when {
            xRails > zRails -> FACING_EAST
            zRails > xRails -> FACING_SOUTH
            else -> if (fallbackFacing == FACING_EAST || fallbackFacing == FACING_WEST) FACING_EAST else FACING_SOUTH
        }
    }

    /** Offset from the block to the cell directly BEHIND its front face (the supporting wall). */
    fun backOffset(facing: Int): Pair<Int, Int> = when (facing and 0x3) {
        FACING_SOUTH -> 0 to -1
        FACING_WEST -> 1 to 0
        FACING_NORTH -> 0 to 1
        else -> -1 to 0
    }

    /** Offset from the head of a rotated block toward its front/foot face. */
    fun forwardOffset(facing: Int): Pair<Int, Int> = when (facing and 0x3) {
        FACING_SOUTH -> 0 to 1
        FACING_WEST -> -1 to 0
        FACING_NORTH -> 0 to -1
        else -> 1 to 0
    }

    /** Offset toward the block's local +X (right) side when looking from head toward foot. */
    fun rightOffset(facing: Int): Pair<Int, Int> = when (facing and 0x3) {
        FACING_SOUTH -> 1 to 0
        FACING_WEST -> 0 to 1
        FACING_NORTH -> -1 to 0
        else -> 0 to -1
    }

    const val BED_FOOT_BIT = 0x01
    fun isBedFootBit(state: Int): Boolean = (state and BED_FOOT_BIT) != 0
    fun withBedFootBit(state: Int, isFoot: Boolean): Int =
        if (isFoot) (state or BED_FOOT_BIT) else (state and BED_FOOT_BIT.inv())

    /** Maps a cardinal facing to the cube face index in [VoxelMesher] (0=+X, 1=-X, 4=+Z, 5=-Z). */
    fun frontFaceIndex(facing: Int): Int = when (facing and 0x3) {
        FACING_SOUTH -> 4 // +Z
        FACING_WEST -> 1  // -X
        FACING_NORTH -> 5 // -Z
        else -> 0         // +X
    }

    /** True for any block or placeable that rotates to face the player (or supporting wall) on placement. */
    fun isOrientedBlock(blockId: Byte): Boolean {
        if (blockId == BlockId.AIR) return false
        if (blockId == BlockId.SUBWAY_RAIL || blockId == BlockId.THIRD_RAIL) return true
        val def = BlockRegistry.get(blockId)
        if (def.renderStyle == RenderStyle.CUBE) {
            return def.frontTile != def.sideTile
        }
        return when (def.renderStyle) {
            RenderStyle.STAIRS,
            RenderStyle.DOOR,
            RenderStyle.SIGN,
            RenderStyle.LEVER,
            RenderStyle.WALL_PANEL,
            RenderStyle.CURTAIN_WINDOW,
            RenderStyle.COT,
            RenderStyle.STOVE,
            RenderStyle.WORKBENCH,
            RenderStyle.CHAIR,
            RenderStyle.SOFA,
            RenderStyle.BED_FRAME,
            RenderStyle.COUNTER,
            RenderStyle.DRESSER,
            RenderStyle.BATHTUB,
            RenderStyle.DESK -> true
            else -> false
        }
    }

    fun isWallPanelBlock(blockId: Byte): Boolean =
        BlockRegistry.get(blockId).renderStyle == RenderStyle.WALL_PANEL
}
