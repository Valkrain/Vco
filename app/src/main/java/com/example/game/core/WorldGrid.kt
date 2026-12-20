package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor

data class RaycastHit(
    val x: Int,
    val y: Int,
    val z: Int,
    val nx: Int,
    val ny: Int,
    val nz: Int,
    val distance: Float,
)

/**
 * Bounded floating sky-island voxel volume:
 * X: [-24..23] (48 = 3 chunks), Y: [-12..19] (32 = 2 chunks), Z: [-24..23] (48 = 3 chunks).
 * Uses floorDiv/floorMod so negative world coordinates always map safely.
 */
class WorldGrid {
    companion object {
        const val CHUNK_SIZE = 16
        const val CHUNKS_X = 3
        const val CHUNKS_Y = 2
        const val CHUNKS_Z = 3
        const val TOTAL_CHUNKS = CHUNKS_X * CHUNKS_Y * CHUNKS_Z // 18
        const val VOXELS_PER_CHUNK = CHUNK_SIZE * CHUNK_SIZE * CHUNK_SIZE // 4096

        const val WORLD_MIN_X = -24
        const val WORLD_MAX_X = 23
        const val WORLD_MIN_Y = -12
        const val WORLD_MAX_Y = 19
        const val WORLD_MIN_Z = -24
        const val WORLD_MAX_Z = 23

        const val CORE_X = 0
        const val CORE_Y = 0
        const val CORE_Z = 0

        const val ALTAR_X = 0
        const val ALTAR_Y = 1
        const val ALTAR_Z = -13

        const val PORTAL_X = 0
        const val PORTAL_Y = 1
        const val PORTAL_Z = 13

        fun inBounds(x: Int, y: Int, z: Int): Boolean =
            x in WORLD_MIN_X..WORLD_MAX_X &&
                y in WORLD_MIN_Y..WORLD_MAX_Y &&
                z in WORLD_MIN_Z..WORLD_MAX_Z

        fun chunkIndexFor(cx: Int, cy: Int, cz: Int): Int =
            (cy * CHUNKS_Z + cz) * CHUNKS_X + cx

        fun worldToChunkX(wx: Int): Int = Math.floorDiv(wx - WORLD_MIN_X, CHUNK_SIZE)
        fun worldToChunkY(wy: Int): Int = Math.floorDiv(wy - WORLD_MIN_Y, CHUNK_SIZE)
        fun worldToChunkZ(wz: Int): Int = Math.floorDiv(wz - WORLD_MIN_Z, CHUNK_SIZE)

        fun worldToLocalX(wx: Int): Int = Math.floorMod(wx - WORLD_MIN_X, CHUNK_SIZE)
        fun worldToLocalY(wy: Int): Int = Math.floorMod(wy - WORLD_MIN_Y, CHUNK_SIZE)
        fun worldToLocalZ(wz: Int): Int = Math.floorMod(wz - WORLD_MIN_Z, CHUNK_SIZE)

        fun chunkOriginX(cx: Int): Int = WORLD_MIN_X + cx * CHUNK_SIZE
        fun chunkOriginY(cy: Int): Int = WORLD_MIN_Y + cy * CHUNK_SIZE
        fun chunkOriginZ(cz: Int): Int = WORLD_MIN_Z + cz * CHUNK_SIZE

        fun voxelIndex(lx: Int, ly: Int, lz: Int): Int = (ly * CHUNK_SIZE + lz) * CHUNK_SIZE + lx

        /** Standard baked per-vertex AO level (0..3 -> brightness multiplier). */
        fun computeAoFactor(side1: Boolean, side2: Boolean, corner: Boolean): Float {
            val level = if (side1 && side2) 0 else 3 - ((if (side1) 1 else 0) + (if (side2) 1 else 0) + (if (corner) 1 else 0))
            return when (level) {
                0 -> 0.42f
                1 -> 0.62f
                2 -> 0.81f
                else -> 1.0f
            }
        }

        /** Flip quad diagonal when opposing AO corners differ to prevent dark crease artifacts. */
        fun shouldFlipAoQuad(ao0: Float, ao1: Float, ao2: Float, ao3: Float): Boolean =
            ao0 + ao2 < ao1 + ao3
    }

    val chunks: Array<ByteArray> = Array(TOTAL_CHUNKS) { ByteArray(VOXELS_PER_CHUNK) }
    val dirty: BooleanArray = BooleanArray(TOTAL_CHUNKS) { true }
    var onBlockChanged: ((wx: Int, wy: Int, wz: Int, oldId: Byte, newId: Byte) -> Unit)? = null
    var onCleared: (() -> Unit)? = null
    var blockStateLookup: ((wx: Int, wy: Int, wz: Int) -> Int)? = null

    fun getBlockState(wx: Int, wy: Int, wz: Int): Int = blockStateLookup?.invoke(wx, wy, wz) ?: 0

    fun clear() {
        for (i in 0 until TOTAL_CHUNKS) {
            chunks[i].fill(BlockId.AIR)
            dirty[i] = true
        }
        onCleared?.invoke()
    }

    fun markAllDirty() {
        dirty.fill(true)
    }

    fun markCoordDirty(wx: Int, wy: Int, wz: Int) {
        if (!inBounds(wx, wy, wz)) return
        val cx = worldToChunkX(wx)
        val cy = worldToChunkY(wy)
        val cz = worldToChunkZ(wz)
        val lx = worldToLocalX(wx)
        val ly = worldToLocalY(wy)
        val lz = worldToLocalZ(wz)
        dirty[chunkIndexFor(cx, cy, cz)] = true
        if (lx == 0 && cx > 0) dirty[chunkIndexFor(cx - 1, cy, cz)] = true
        if (lx == CHUNK_SIZE - 1 && cx < CHUNKS_X - 1) dirty[chunkIndexFor(cx + 1, cy, cz)] = true
        if (ly == 0 && cy > 0) dirty[chunkIndexFor(cx, cy - 1, cz)] = true
        if (ly == CHUNK_SIZE - 1 && cy < CHUNKS_Y - 1) dirty[chunkIndexFor(cx, cy + 1, cz)] = true
        if (lz == 0 && cz > 0) dirty[chunkIndexFor(cx, cy, cz - 1)] = true
        if (lz == CHUNK_SIZE - 1 && cz < CHUNKS_Z - 1) dirty[chunkIndexFor(cx, cy, cz + 1)] = true
    }

    fun getBlock(wx: Int, wy: Int, wz: Int): Byte {
        if (!inBounds(wx, wy, wz)) return BlockId.AIR
        val cx = worldToChunkX(wx)
        val cy = worldToChunkY(wy)
        val cz = worldToChunkZ(wz)
        val lx = worldToLocalX(wx)
        val ly = worldToLocalY(wy)
        val lz = worldToLocalZ(wz)
        return chunks[chunkIndexFor(cx, cy, cz)][voxelIndex(lx, ly, lz)]
    }

    fun setBlock(wx: Int, wy: Int, wz: Int, blockId: Byte): Boolean {
        if (!inBounds(wx, wy, wz)) return false
        val cx = worldToChunkX(wx)
        val cy = worldToChunkY(wy)
        val cz = worldToChunkZ(wz)
        val lx = worldToLocalX(wx)
        val ly = worldToLocalY(wy)
        val lz = worldToLocalZ(wz)
        val ci = chunkIndexFor(cx, cy, cz)
        val vi = voxelIndex(lx, ly, lz)
        val oldId = chunks[ci][vi]
        if (oldId == blockId) return false
        chunks[ci][vi] = blockId
        dirty[ci] = true
        // Propagate dirty flag to neighbor chunks for seamless AO and face culling
        if (lx == 0 && cx > 0) dirty[chunkIndexFor(cx - 1, cy, cz)] = true
        if (lx == CHUNK_SIZE - 1 && cx < CHUNKS_X - 1) dirty[chunkIndexFor(cx + 1, cy, cz)] = true
        if (ly == 0 && cy > 0) dirty[chunkIndexFor(cx, cy - 1, cz)] = true
        if (ly == CHUNK_SIZE - 1 && cy < CHUNKS_Y - 1) dirty[chunkIndexFor(cx, cy + 1, cz)] = true
        if (lz == 0 && cz > 0) dirty[chunkIndexFor(cx, cy, cz - 1)] = true
        if (lz == CHUNK_SIZE - 1 && cz < CHUNKS_Z - 1) dirty[chunkIndexFor(cx, cy, cz + 1)] = true
        onBlockChanged?.invoke(wx, wy, wz, oldId, blockId)
        return true
    }

    private fun setIfAir(wx: Int, wy: Int, wz: Int, blockId: Byte) {
        if (wx == CORE_X && wy == CORE_Y && wz == CORE_Z) return
        if (getBlock(wx, wy, wz) == BlockId.AIR) {
            setBlock(wx, wy, wz, blockId)
        }
    }

    fun generateStarterIsland(coreBlock: Byte = BlockId.GRASS, mode: WorldMode = WorldMode.FORGIVING) {
        clear()
        // Central regenerating One Block at (0, 0, 0)
        setBlock(CORE_X, CORE_Y, CORE_Z, coreBlock)

        if (mode == WorldMode.CLASSIC) {
            // Pure Classic One Block Challenge: literally ONE single regenerating block over an empty void!
            return
        }

        // Forgiving Skyblock mode: safe 3x3 starter rim + lantern + distant altar base
        setBlock(CORE_X, CORE_Y - 1, CORE_Z, BlockId.BEDROCK)
        for (dx in -1..1) {
            for (dz in -1..1) {
                if (dx == 0 && dz == 0) continue
                setBlock(dx, 0, dz, if (abs(dx) + abs(dz) == 2) BlockId.OAK_PLANKS else BlockId.GRASS)
                setBlock(dx, -1, dz, BlockId.DIRT)
            }
        }
        setBlock(0, -2, 0, BlockId.STONE)
        setBlock(-1, 1, -1, BlockId.LANTERN)
        buildAltarBase(onlyCorePedestal = true)
    }

    /** Constructs the south-side End Portal gateway when the player reaches Phase 8 (The End). */
    fun buildEndPortalArch(active: Boolean) {
        // Protective platform slab
        for (dx in -3..3) {
            for (dz in -3..3) {
                setIfAir(PORTAL_X + dx, 0, PORTAL_Z + dz, BlockId.END_STONE)
            }
        }
        // Subtle stepping bridge if absent
        for (z in 3..9) {
            setIfAir(0, 0, z, BlockId.END_STONE)
        }
        // 3x3 horizontal frame ring (corners excluded, authentic End Portal silhouette)
        for (dx in -2..2) {
            for (dz in -2..2) {
                val isEdge = (abs(dx) == 2 && abs(dz) <= 1) || (abs(dz) == 2 && abs(dx) <= 1)
                val isInner = abs(dx) <= 1 && abs(dz) <= 1
                if (isEdge) {
                    setBlock(PORTAL_X + dx, PORTAL_Y, PORTAL_Z + dz, BlockId.PORTAL_FRAME)
                } else if (isInner) {
                    setBlock(PORTAL_X + dx, PORTAL_Y, PORTAL_Z + dz, if (active) BlockId.PORTAL_VORTEX else BlockId.AIR)
                }
            }
        }
        // Corner obsidian pillars with lanterns
        for (sx in listOf(-2, 2)) for (sz in listOf(-2, 2)) {
            setIfAir(PORTAL_X + sx, 1, PORTAL_Z + sz, BlockId.OBSIDIAN)
            setIfAir(PORTAL_X + sx, 2, PORTAL_Z + sz, BlockId.LANTERN)
        }
    }

    fun placeDragonEgg() {
        setBlock(PORTAL_X, PORTAL_Y + 1, PORTAL_Z, BlockId.DRAGON_EGG)
    }

    /** Grows a voxel tree from a planted sapling cleanly into air space with matching species leaves. */
    fun growTree(x: Int, y: Int, z: Int, logId: Byte) {
        val height = BlockRegistry.treeHeightForLog(logId)
        val leavesId = BlockRegistry.leavesForLog(logId)
        for (dy in 0 until height) {
            setBlock(x, y + dy, z, logId)
        }
        val topY = y + height - 1
        for (dx in -2..2) for (dz in -2..2) {
            val d = abs(dx) + abs(dz)
            if (d <= 3) setIfAir(x + dx, topY, z + dz, leavesId)
            if (d <= 2) setIfAir(x + dx, topY + 1, z + dz, leavesId)
            if (d <= 1) setIfAir(x + dx, topY + 2, z + dz, leavesId)
        }
    }

    /** Checks if water sits within 3 blocks horizontally on same or adjacent Y level to hydrate farmland. */
    fun isNearWater(wx: Int, wy: Int, wz: Int, radius: Int = 3): Boolean {
        for (dx in -radius..radius) for (dz in -radius..radius) {
            for (dy in -1..1) {
                if (getBlock(wx + dx, wy + dy, wz + dz) == BlockId.WATER) return true
            }
        }
        return false
    }

    private fun buildAltarBase(onlyCorePedestal: Boolean) {
        for (dx in -2..2) {
            for (dz in -2..2) {
                val dist = abs(dx) + abs(dz)
                if (dist <= 3) {
                    setIfAir(ALTAR_X + dx, 0, ALTAR_Z + dz, if (dist <= 1) BlockId.OBSIDIAN else BlockId.DEEPSLATE)
                    if (dist <= 2) setIfAir(ALTAR_X + dx, -1, ALTAR_Z + dz, BlockId.BASALT)
                }
            }
        }
        setBlock(ALTAR_X, ALTAR_Y, ALTAR_Z, BlockId.ALTAR_PEDESTAL)
        if (!onlyCorePedestal) {
            // Corner rune pillars with lanterns
            for (sx in listOf(-2, 2)) {
                for (sz in listOf(-2, 2)) {
                    setIfAir(ALTAR_X + sx, 1, ALTAR_Z + sz, BlockId.OBSIDIAN)
                    setIfAir(ALTAR_X + sx, 2, ALTAR_Z + sz, BlockId.OBSIDIAN)
                    setIfAir(ALTAR_X + sx, 3, ALTAR_Z + sz, BlockId.LANTERN)
                }
            }
        }
    }

    fun applyIslandUpgrade(tier: Int) {
        when (tier) {
            1 -> { // Timber Deck: widen oak boardwalk 5x5 + corner lanterns
                for (x in -2..2) {
                    for (z in -2..2) {
                        if (x == 0 && z == 0) continue
                        val edge = abs(x) == 2 || abs(z) == 2
                        if (edge) {
                            setIfAir(x, 0, z, BlockId.OAK_PLANKS)
                            setIfAir(x, -1, z, BlockId.OAK_LOG)
                        }
                    }
                }
                for (sx in listOf(-2, 2)) {
                    for (sz in listOf(-2, 2)) {
                        setIfAir(sx, 1, sz, BlockId.OAK_LOG)
                        setIfAir(sx, 2, sz, BlockId.LANTERN)
                    }
                }
            }
            2 -> { // Boss Altar Bridge + corner altar pillars
                for (z in -10..-3) {
                    setIfAir(0, 0, z, BlockId.STONE)
                    setIfAir(-1, 0, z, BlockId.COBBLESTONE)
                    setIfAir(1, 0, z, BlockId.COBBLESTONE)
                    if (z == -6) {
                        setIfAir(-1, 1, z, BlockId.LANTERN)
                        setIfAir(1, 1, z, BlockId.LANTERN)
                    }
                }
                for (x in -3..3) {
                    for (z in -16..-11) {
                        if (abs(x) <= 2 || z in -15..-12) {
                            setIfAir(x, 0, z, BlockId.DEEPSLATE)
                        }
                    }
                }
                buildAltarBase(onlyCorePedestal = false)
            }
            3 -> { // Garden Terrace (East +X)
                for (x in 3..7) {
                    for (z in -2..2) {
                        val isCenterWater = (x == 5 && z == 0)
                        setIfAir(x, 0, z, when {
                            isCenterWater -> BlockId.WATER
                            x in 4..6 && z in -1..1 -> BlockId.FARMLAND
                            else -> BlockId.MOSS
                        })
                        setIfAir(x, -1, z, BlockId.DIRT)
                    }
                }
                // Stylized oak tree on east-south corner
                for (y in 1..4) setIfAir(7, y, 2, BlockId.OAK_LOG)
                for (dx in -1..1) {
                    for (dz in -1..1) {
                        setIfAir(7 + dx, 4, 2 + dz, BlockId.OAK_LEAVES)
                        if (abs(dx) + abs(dz) <= 1) setIfAir(7 + dx, 5, 2 + dz, BlockId.OAK_LEAVES)
                    }
                }
                setIfAir(6, 1, -2, BlockId.LANTERN)
            }
            4 -> { // Smithing Forge (West -X)
                for (x in -7..-3) {
                    for (z in -2..2) {
                        setIfAir(x, 0, z, BlockId.DEEPSLATE)
                        setIfAir(x, -1, z, BlockId.COBBLESTONE)
                    }
                }
                // Forge back wall & magma hearth
                for (z in -2..2) {
                    setIfAir(-7, 1, z, BlockId.COBBLESTONE)
                    setIfAir(-7, 2, z, BlockId.NETHER_BRICK)
                }
                setIfAir(-6, 0, 0, BlockId.MAGMA)
                setIfAir(-5, 1, 1, BlockId.CRAFT_TABLE)
                setIfAir(-7, 3, 0, BlockId.NETHER_BRICK)
                setIfAir(-7, 4, 0, BlockId.NETHER_BRICK)
                setIfAir(-6, 1, -2, BlockId.GLOWSTONE)
            }
            5 -> { // Aether Crown: Floating Void Crystal spires
                val spireCoords = listOf(
                    Triple(-9, 3, -9), Triple(9, 3, -9),
                    Triple(-9, 3, 8), Triple(9, 3, 8),
                    Triple(0, 5, -19),
                )
                for ((sx, sy, sz) in spireCoords) {
                    setIfAir(sx, sy - 2, sz, BlockId.STARSTONE)
                    setIfAir(sx, sy - 1, sz, BlockId.RUNESTONE)
                    setIfAir(sx, sy, sz, BlockId.VOID_CRYSTAL)
                    setIfAir(sx, sy + 1, sz, BlockId.SOLAR_GLASS)
                }
                // Subtle diagonal starstone rim beacons
                for (x in -4..4 step 8) {
                    for (z in -4..4 step 8) {
                        setIfAir(x, -1, z, BlockId.RUNESTONE)
                        setIfAir(x, 0, z, BlockId.VOID_GLASS)
                    }
                }
            }
        }
    }

    /** Exact Amanatides & Woo 3D DDA voxel traversal returning first solid block hit. */
    fun raycast(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float = 5.5f,
    ): RaycastHit? {
        var x = floor(ox).toInt()
        var y = floor(oy).toInt()
        var z = floor(oz).toInt()

        val stepX = if (dx > 0f) 1 else if (dx < 0f) -1 else 0
        val stepY = if (dy > 0f) 1 else if (dy < 0f) -1 else 0
        val stepZ = if (dz > 0f) 1 else if (dz < 0f) -1 else 0

        val tDeltaX = if (stepX != 0) abs(1f / dx) else Float.POSITIVE_INFINITY
        val tDeltaY = if (stepY != 0) abs(1f / dy) else Float.POSITIVE_INFINITY
        val tDeltaZ = if (stepZ != 0) abs(1f / dz) else Float.POSITIVE_INFINITY

        var tMaxX = when {
            stepX > 0 -> (x + 1f - ox) * tDeltaX
            stepX < 0 -> (ox - x) * tDeltaX
            else -> Float.POSITIVE_INFINITY
        }
        var tMaxY = when {
            stepY > 0 -> (y + 1f - oy) * tDeltaY
            stepY < 0 -> (oy - y) * tDeltaY
            else -> Float.POSITIVE_INFINITY
        }
        var tMaxZ = when {
            stepZ > 0 -> (z + 1f - oz) * tDeltaZ
            stepZ < 0 -> (oz - z) * tDeltaZ
            else -> Float.POSITIVE_INFINITY
        }

        var dist = 0f
        var nx = 0
        var ny = 0
        var nz = 0

        for (step in 0 until 64) {
            if (dist > maxDist) return null
            if (step > 0 && inBounds(x, y, z) && BlockRegistry.isSolid(getBlock(x, y, z))) {
                return RaycastHit(x, y, z, nx, ny, nz, dist)
            }
            if (tMaxX < tMaxY) {
                if (tMaxX < tMaxZ) {
                    x += stepX
                    dist = tMaxX
                    tMaxX += tDeltaX
                    nx = -stepX; ny = 0; nz = 0
                } else {
                    z += stepZ
                    dist = tMaxZ
                    tMaxZ += tDeltaZ
                    nx = 0; ny = 0; nz = -stepZ
                }
            } else {
                if (tMaxY < tMaxZ) {
                    y += stepY
                    dist = tMaxY
                    tMaxY += tDeltaY
                    nx = 0; ny = -stepY; nz = 0
                } else {
                    z += stepZ
                    dist = tMaxZ
                    tMaxZ += tDeltaZ
                    nx = 0; ny = 0; nz = -stepZ
                }
            }
        }
        return null
    }
}
