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

/** A vertical 16x(chunksY*16)x16 column stored in an infinite streaming world. */
class StreamedColumn(
    val cx: Int,
    val cz: Int,
    chunksY: Int,
) {
    val voxels: Array<ByteArray> = Array(chunksY) { ByteArray(WorldGrid.VOXELS_PER_CHUNK) }
    val lights: Array<ByteArray> = Array(chunksY) { ByteArray(WorldGrid.VOXELS_PER_CHUNK) }
    val dirty: BooleanArray = BooleanArray(chunksY) { true }
    @Volatile var needsSave: Boolean = false
    @Volatile var hasGenerated: Boolean = false
    /** Optional sparse per-voxel block states generated with this column (e.g. rotated stair facing). */
    var initialBlockStates: HashMap<Int, Int>? = null

    fun setInitialBlockState(cy: Int, lx: Int, ly: Int, lz: Int, state: Int) {
        val key = (cy shl 12) or WorldGrid.voxelIndex(lx, ly, lz)
        if (state == 0) {
            initialBlockStates?.remove(key)
        } else {
            val map = initialBlockStates ?: HashMap<Int, Int>().also { initialBlockStates = it }
            map[key] = state
        }
    }

    fun getInitialBlockState(cy: Int, lx: Int, ly: Int, lz: Int): Int {
        val map = initialBlockStates ?: return 0
        return map[(cy shl 12) or WorldGrid.voxelIndex(lx, ly, lz)] ?: 0
    }

    fun clearInitialBlockState(cy: Int, lx: Int, ly: Int, lz: Int) {
        initialBlockStates?.remove((cy shl 12) or WorldGrid.voxelIndex(lx, ly, lz))
    }

    inline fun forEachInitialBlockState(
        originX: Int,
        minY: Int,
        originZ: Int,
        action: (wx: Int, wy: Int, wz: Int, state: Int) -> Unit,
    ) {
        val map = initialBlockStates ?: return
        for ((key, state) in map) {
            if (state == 0) continue
            val cy = key ushr 12
            val vi = key and 0xFFF
            val lx = vi and 15
            val lz = (vi ushr 4) and 15
            val ly = (vi ushr 8) and 15
            action(originX + lx, minY + (cy shl 4) + ly, originZ + lz, state)
        }
    }
}

/**
 * Bounded floating sky-island voxel volume:
 * X: [-56..55] (112 = 7 chunks), Y: [-12..19] (32 = 2 chunks), Z: [-56..55] (112 = 7 chunks).
 * Uses floorDiv/floorMod so negative world coordinates always map safely.
 */
class WorldGrid {
    companion object {
        const val CHUNK_SIZE = 16
        const val CHUNKS_X = 7
        const val CHUNKS_Y = 2
        const val CHUNKS_Z = 7
        const val TOTAL_CHUNKS = CHUNKS_X * CHUNKS_Y * CHUNKS_Z // 98
        const val VOXELS_PER_CHUNK = CHUNK_SIZE * CHUNK_SIZE * CHUNK_SIZE // 4096

        const val LEGACY_CHUNKS_X = 3
        const val LEGACY_CHUNKS_Y = 2
        const val LEGACY_CHUNKS_Z = 3
        const val LEGACY_TOTAL_CHUNKS = LEGACY_CHUNKS_X * LEGACY_CHUNKS_Y * LEGACY_CHUNKS_Z // 18

        const val WORLD_MIN_X = -56
        const val WORLD_MAX_X = 55
        const val WORLD_MIN_Y = -12
        const val WORLD_MAX_Y = 19
        const val WORLD_MIN_Z = -56
        const val WORLD_MAX_Z = 55

        // Traditional Survival mode dimensions: 160x64x160 (10x4x10 = 400 chunks), sea level at Y=0
        const val TRADITIONAL_CHUNKS_X = 10
        const val TRADITIONAL_CHUNKS_Y = 4
        const val TRADITIONAL_CHUNKS_Z = 10
        const val TRADITIONAL_TOTAL_CHUNKS = TRADITIONAL_CHUNKS_X * TRADITIONAL_CHUNKS_Y * TRADITIONAL_CHUNKS_Z // 400
        const val TRADITIONAL_MIN_X = -80
        const val TRADITIONAL_MAX_X = 79
        const val TRADITIONAL_MIN_Y = -32
        const val TRADITIONAL_MAX_Y = 31
        const val TRADITIONAL_MIN_Z = -80
        const val TRADITIONAL_MAX_Z = 79
        const val TRADITIONAL_SEA_LEVEL = 0
        const val NO_SEA_LEVEL = Int.MIN_VALUE

        // CDDA Survival vertical bounds: 6 vertical chunks (96 blocks): Y = [-40..+55]
        const val CDDA_CHUNKS_Y = 6
        const val CDDA_MIN_Y = -40
        const val CDDA_MAX_Y = CDDA_MIN_Y + CDDA_CHUNKS_Y * CHUNK_SIZE - 1 // 55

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

        /**
         * Maps legacy 3x2x3 (18-chunk, [-24..23]) chunk indices onto the centered
         * 7x2x7 (98-chunk, [-56..55]) grid so existing islands remain at (0, 0, 0).
         */
        fun remapLegacy18ChunkIndex(oldIndex: Int): Int? {
            if (oldIndex !in 0 until LEGACY_TOTAL_CHUNKS) return null
            val cx = oldIndex % LEGACY_CHUNKS_X
            val cz = (oldIndex / LEGACY_CHUNKS_X) % LEGACY_CHUNKS_Z
            val cy = oldIndex / (LEGACY_CHUNKS_X * LEGACY_CHUNKS_Z)
            return chunkIndexFor(cx + 2, cy, cz + 2)
        }

        fun worldToChunkX(wx: Int): Int = (wx - WORLD_MIN_X) shr 4
        fun worldToChunkY(wy: Int): Int = (wy - WORLD_MIN_Y) shr 4
        fun worldToChunkZ(wz: Int): Int = (wz - WORLD_MIN_Z) shr 4

        fun worldToLocalX(wx: Int): Int = (wx - WORLD_MIN_X) and 15
        fun worldToLocalY(wy: Int): Int = (wy - WORLD_MIN_Y) and 15
        fun worldToLocalZ(wz: Int): Int = (wz - WORLD_MIN_Z) and 15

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

        fun packColumnKey(cx: Int, cz: Int): Long =
            ((cx.toLong() and 0xFFFFFFFFL) shl 32) or (cz.toLong() and 0xFFFFFFFFL)

        fun unpackColumnX(key: Long): Int = (key ushr 32).toInt()
        fun unpackColumnZ(key: Long): Int = key.toInt()

        /** Packs signed chunk coords (cx: 24b, cz: 24b, cy: 8b) into a Long for GPU buffer maps. */
        fun packChunkKey3(cx: Int, cy: Int, cz: Int): Long =
            ((cx.toLong() and 0xFFFFFFL) shl 40) or
                ((cz.toLong() and 0xFFFFFFL) shl 16) or
                (cy.toLong() and 0xFFFFL)

        fun unpackChunk3X(key: Long): Int = ((key ushr 40) shl 40 shr 40).toInt()
        fun unpackChunk3Z(key: Long): Int = ((key ushr 16) and 0xFFFFFFL).let { v ->
            if ((v and 0x800000L) != 0L) (v or -0x1000000L).toInt() else v.toInt()
        }
        fun unpackChunk3Y(key: Long): Int = (key and 0xFFFFL).toShort().toInt()
    }

    var chunksX: Int = CHUNKS_X
        private set
    var chunksY: Int = CHUNKS_Y
        private set
    var chunksZ: Int = CHUNKS_Z
        private set
    var totalChunks: Int = TOTAL_CHUNKS
        private set
    var minX: Int = WORLD_MIN_X
        private set
    var maxX: Int = WORLD_MAX_X
        private set
    var minY: Int = WORLD_MIN_Y
        private set
    var maxY: Int = WORLD_MAX_Y
        private set
    var minZ: Int = WORLD_MIN_Z
        private set
    var maxZ: Int = WORLD_MAX_Z
        private set
    var seaLevel: Int = NO_SEA_LEVEL
    var isTraditional: Boolean = false
    var isStreaming: Boolean = false
        private set
    var worldSeed: Long = 0L
    var altarX: Int = ALTAR_X
    var altarY: Int = ALTAR_Y
    var altarZ: Int = ALTAR_Z
    var portalX: Int = PORTAL_X
    var portalY: Int = PORTAL_Y
    var portalZ: Int = PORTAL_Z
    var spawnX: Float = 0.5f
    var spawnY: Float = 1.05f
    var spawnZ: Float = 1.35f

    var chunks: Array<ByteArray> = Array(TOTAL_CHUNKS) { ByteArray(VOXELS_PER_CHUNK) }
        private set
    /** High nibble = sky light (0..15), low nibble = block light (0..15). */
    var lightChunks: Array<ByteArray> = Array(TOTAL_CHUNKS) { ByteArray(VOXELS_PER_CHUNK) }
        private set
    var lightInitialized: Boolean = false
    var furnacesLit: Boolean = false
    /** Coordinates of currently powered CDDA worklights emitting full block light. */
    @Volatile
    var litWorklightCoords: Set<ContainerCoord> = emptySet()
    /** Coordinates of building lights toggled off via hacked computer terminals. */
    @Volatile
    var darkenedLightCoords: Set<ContainerCoord> = emptySet()
    var dirty: BooleanArray = BooleanArray(TOTAL_CHUNKS) { true }
        private set
    private val streamedColumns = LinkedHashMap<Long, StreamedColumn>()
    private val streamingLock = Any()
    var onBlockChanged: ((wx: Int, wy: Int, wz: Int, oldId: Byte, newId: Byte) -> Unit)? = null
    var suppressBlockEvents: Boolean = false
    var onCleared: (() -> Unit)? = null
    var blockStateLookup: ((wx: Int, wy: Int, wz: Int) -> Int)? = null
    var onBlockStateGenerated: ((wx: Int, wy: Int, wz: Int, state: Int) -> Unit)? = null

    fun streamedColumnCount(): Int = synchronized(streamingLock) { streamedColumns.size }

    fun snapshotStreamedColumns(): List<StreamedColumn> = synchronized(streamingLock) {
        streamedColumns.values.toList()
    }

    fun hasColumn(cx: Int, cz: Int): Boolean = synchronized(streamingLock) {
        streamedColumns.containsKey(packColumnKey(cx, cz))
    }

    fun getColumnOrNull(cx: Int, cz: Int): StreamedColumn? = synchronized(streamingLock) {
        streamedColumns[packColumnKey(cx, cz)]
    }

    fun ensureColumnAllocated(cx: Int, cz: Int): StreamedColumn = synchronized(streamingLock) {
        val key = packColumnKey(cx, cz)
        streamedColumns[key] ?: StreamedColumn(cx, cz, chunksY).also {
            streamedColumns[key] = it
        }
    }

    fun evictColumn(cx: Int, cz: Int): StreamedColumn? = synchronized(streamingLock) {
        streamedColumns.remove(packColumnKey(cx, cz))
    }

    fun markColumnDirty(cx: Int, cz: Int) {
        val col = getColumnOrNull(cx, cz) ?: return
        for (cy in 0 until chunksY) col.dirty[cy] = true
    }

    /** Atomically attaches a pre-built detached column and returns true if it was not already resident. */
    fun attachColumn(col: StreamedColumn): Boolean {
        val attached = synchronized(streamingLock) {
            val key = packColumnKey(col.cx, col.cz)
            if (streamedColumns.containsKey(key)) return false
            streamedColumns[key] = col
            true
        }
        if (attached) {
            val ox = originX(col.cx)
            val oz = originZ(col.cz)
            col.forEachInitialBlockState(ox, minY, oz) { wx, wy, wz, state ->
                onBlockStateGenerated?.invoke(wx, wy, wz, state)
            }
        }
        return attached
    }

    /**
     * Marks only the vertical slices (`cy`) of adjacent streaming columns whose facing edge actually
     * touches a non-air voxel in [col], avoiding redundant full-neighbor mesh rebuilds.
     */
    fun markNeighborBordersIfNeeded(col: StreamedColumn) {
        val cx = col.cx
        val cz = col.cz
        getColumnOrNull(cx - 1, cz)?.let { nb ->
            for (cy in 0 until chunksY) {
                if (edgeHasBlockX(col.voxels[cy], 0) || edgeHasBlockX(nb.voxels[cy], CHUNK_SIZE - 1)) {
                    nb.dirty[cy] = true
                }
            }
        }
        getColumnOrNull(cx + 1, cz)?.let { nb ->
            for (cy in 0 until chunksY) {
                if (edgeHasBlockX(col.voxels[cy], CHUNK_SIZE - 1) || edgeHasBlockX(nb.voxels[cy], 0)) {
                    nb.dirty[cy] = true
                }
            }
        }
        getColumnOrNull(cx, cz - 1)?.let { nb ->
            for (cy in 0 until chunksY) {
                if (edgeHasBlockZ(col.voxels[cy], 0) || edgeHasBlockZ(nb.voxels[cy], CHUNK_SIZE - 1)) {
                    nb.dirty[cy] = true
                }
            }
        }
        getColumnOrNull(cx, cz + 1)?.let { nb ->
            for (cy in 0 until chunksY) {
                if (edgeHasBlockZ(col.voxels[cy], CHUNK_SIZE - 1) || edgeHasBlockZ(nb.voxels[cy], 0)) {
                    nb.dirty[cy] = true
                }
            }
        }
    }

    private fun edgeHasBlockX(voxels: ByteArray, lx: Int): Boolean {
        for (ly in 0 until CHUNK_SIZE) {
            val yOff = ly * CHUNK_SIZE * CHUNK_SIZE
            for (lz in 0 until CHUNK_SIZE) {
                if (voxels[yOff + lz * CHUNK_SIZE + lx] != BlockId.AIR) return true
            }
        }
        return false
    }

    private fun edgeHasBlockZ(voxels: ByteArray, lz: Int): Boolean {
        val zOff = lz * CHUNK_SIZE
        for (ly in 0 until CHUNK_SIZE) {
            val yOff = ly * CHUNK_SIZE * CHUNK_SIZE + zOff
            for (lx in 0 until CHUNK_SIZE) {
                if (voxels[yOff + lx] != BlockId.AIR) return true
            }
        }
        return false
    }

    fun getChunkBytes(cx: Int, cy: Int, cz: Int): ByteArray? {
        if (cy !in 0 until chunksY) return null
        return if (isStreaming) {
            getColumnOrNull(cx, cz)?.voxels?.get(cy)
        } else {
            if (cx in 0 until chunksX && cz in 0 until chunksZ) chunks[chunkIndex(cx, cy, cz)] else null
        }
    }

    fun enableStreaming(
        newChunksY: Int = CHUNKS_Y,
        newSeaLevel: Int = NO_SEA_LEVEL,
        newMinY: Int? = null,
    ) {
        val sy = newChunksY.coerceAtLeast(1)
        isStreaming = true
        isTraditional = false
        chunksX = 1
        chunksY = sy
        chunksZ = 1
        totalChunks = sy
        minX = Int.MIN_VALUE / 2
        maxX = Int.MAX_VALUE / 2
        minY = newMinY ?: if (sy >= CDDA_CHUNKS_Y) CDDA_MIN_Y else -12
        maxY = minY + sy * CHUNK_SIZE - 1
        minZ = Int.MIN_VALUE / 2
        maxZ = Int.MAX_VALUE / 2
        seaLevel = newSeaLevel
        synchronized(streamingLock) {
            streamedColumns.clear()
        }
        lightInitialized = true
        furnacesLit = false
        onCleared?.invoke()
    }

    fun resize(
        newChunksX: Int,
        newChunksY: Int,
        newChunksZ: Int,
        newSeaLevel: Int = NO_SEA_LEVEL,
        traditional: Boolean = false,
    ) {
        val sx = newChunksX.coerceAtLeast(1)
        val sy = newChunksY.coerceAtLeast(1)
        val sz = newChunksZ.coerceAtLeast(1)
        val sameDims = !isStreaming && sx == chunksX && sy == chunksY && sz == chunksZ
        isStreaming = false
        synchronized(streamingLock) {
            streamedColumns.clear()
        }
        chunksX = sx
        chunksY = sy
        chunksZ = sz
        totalChunks = sx * sy * sz
        if (traditional && sx == TRADITIONAL_CHUNKS_X && sy == TRADITIONAL_CHUNKS_Y && sz == TRADITIONAL_CHUNKS_Z) {
            minX = TRADITIONAL_MIN_X
            maxX = TRADITIONAL_MAX_X
            minY = TRADITIONAL_MIN_Y
            maxY = TRADITIONAL_MAX_Y
            minZ = TRADITIONAL_MIN_Z
            maxZ = TRADITIONAL_MAX_Z
        } else if (!traditional && sx == CHUNKS_X && sy == CHUNKS_Y && sz == CHUNKS_Z) {
            minX = WORLD_MIN_X
            maxX = WORLD_MAX_X
            minY = WORLD_MIN_Y
            maxY = WORLD_MAX_Y
            minZ = WORLD_MIN_Z
            maxZ = WORLD_MAX_Z
        } else {
            minX = -(sx * CHUNK_SIZE) / 2
            maxX = minX + sx * CHUNK_SIZE - 1
            minY = -(sy * CHUNK_SIZE) / 2
            maxY = minY + sy * CHUNK_SIZE - 1
            minZ = -(sz * CHUNK_SIZE) / 2
            maxZ = minZ + sz * CHUNK_SIZE - 1
        }
        seaLevel = newSeaLevel
        isTraditional = traditional
        if (!sameDims) {
            chunks = Array(totalChunks) { ByteArray(VOXELS_PER_CHUNK) }
            lightChunks = Array(totalChunks) { ByteArray(VOXELS_PER_CHUNK) }
            dirty = BooleanArray(totalChunks) { true }
        } else {
            clear()
        }
        lightInitialized = false
        furnacesLit = false
        onCleared?.invoke()
    }

    fun inBounds(x: Int, y: Int, z: Int): Boolean =
        if (isStreaming) {
            y in minY..maxY
        } else {
            x in minX..maxX && y in minY..maxY && z in minZ..maxZ
        }

    fun chunkIndex(cx: Int, cy: Int, cz: Int): Int =
        (cy * chunksZ + cz) * chunksX + cx

    fun toChunkX(wx: Int): Int = if (isStreaming) Math.floorDiv(wx, CHUNK_SIZE) else (wx - minX) shr 4
    fun toChunkY(wy: Int): Int = (wy - minY) shr 4
    fun toChunkZ(wz: Int): Int = if (isStreaming) Math.floorDiv(wz, CHUNK_SIZE) else (wz - minZ) shr 4

    fun toLocalX(wx: Int): Int = if (isStreaming) Math.floorMod(wx, CHUNK_SIZE) else (wx - minX) and 15
    fun toLocalY(wy: Int): Int = (wy - minY) and 15
    fun toLocalZ(wz: Int): Int = if (isStreaming) Math.floorMod(wz, CHUNK_SIZE) else (wz - minZ) and 15

    fun originX(cx: Int): Int = if (isStreaming) cx * CHUNK_SIZE else minX + cx * CHUNK_SIZE
    fun originY(cy: Int): Int = minY + cy * CHUNK_SIZE
    fun originZ(cz: Int): Int = if (isStreaming) cz * CHUNK_SIZE else minZ + cz * CHUNK_SIZE

    fun getBlockState(wx: Int, wy: Int, wz: Int): Int {
        val lookedUp = blockStateLookup?.invoke(wx, wy, wz) ?: 0
        if (lookedUp != 0) return lookedUp
        if (isStreaming) {
            val col = getColumnOrNull(toChunkX(wx), toChunkZ(wz)) ?: return 0
            val cy = toChunkY(wy)
            if (cy in 0 until chunksY) {
                return col.getInitialBlockState(cy, toLocalX(wx), toLocalY(wy), toLocalZ(wz))
            }
        }
        return 0
    }

    fun getSkyLightRaw(wx: Int, wy: Int, wz: Int): Int {
        if (!inBounds(wx, wy, wz)) return if (wy > maxY) 15 else 0
        if (isStreaming) {
            val col = getColumnOrNull(toChunkX(wx), toChunkZ(wz)) ?: return 15
            val cy = toChunkY(wy)
            if (cy !in 0 until chunksY) return if (wy > maxY) 15 else 0
            val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
            return (col.lights[cy][vi].toInt() ushr 4) and 0x0F
        }
        val ci = chunkIndex(toChunkX(wx), toChunkY(wy), toChunkZ(wz))
        val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
        return (lightChunks[ci][vi].toInt() ushr 4) and 0x0F
    }

    fun setSkyLightRaw(wx: Int, wy: Int, wz: Int, level: Int) {
        if (!inBounds(wx, wy, wz)) return
        if (isStreaming) {
            val col = getColumnOrNull(toChunkX(wx), toChunkZ(wz)) ?: return
            val cy = toChunkY(wy)
            if (cy !in 0 until chunksY) return
            val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
            val cur = col.lights[cy][vi].toInt() and 0x0F
            col.lights[cy][vi] = (((level.coerceIn(0, 15)) shl 4) or cur).toByte()
            return
        }
        val ci = chunkIndex(toChunkX(wx), toChunkY(wy), toChunkZ(wz))
        val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
        val cur = lightChunks[ci][vi].toInt() and 0x0F
        lightChunks[ci][vi] = (((level.coerceIn(0, 15)) shl 4) or cur).toByte()
    }

    fun getBlockLightRaw(wx: Int, wy: Int, wz: Int): Int {
        if (!inBounds(wx, wy, wz)) return 0
        if (isStreaming) {
            val col = getColumnOrNull(toChunkX(wx), toChunkZ(wz)) ?: return 0
            val cy = toChunkY(wy)
            if (cy !in 0 until chunksY) return 0
            val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
            return col.lights[cy][vi].toInt() and 0x0F
        }
        val ci = chunkIndex(toChunkX(wx), toChunkY(wy), toChunkZ(wz))
        val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
        return lightChunks[ci][vi].toInt() and 0x0F
    }

    fun setBlockLightRaw(wx: Int, wy: Int, wz: Int, level: Int) {
        if (!inBounds(wx, wy, wz)) return
        if (isStreaming) {
            val col = getColumnOrNull(toChunkX(wx), toChunkZ(wz)) ?: return
            val cy = toChunkY(wy)
            if (cy !in 0 until chunksY) return
            val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
            val cur = col.lights[cy][vi].toInt() and 0xF0
            col.lights[cy][vi] = (cur or level.coerceIn(0, 15)).toByte()
            return
        }
        val ci = chunkIndex(toChunkX(wx), toChunkY(wy), toChunkZ(wz))
        val vi = voxelIndex(toLocalX(wx), toLocalY(wy), toLocalZ(wz))
        val cur = lightChunks[ci][vi].toInt() and 0xF0
        lightChunks[ci][vi] = (cur or level.coerceIn(0, 15)).toByte()
    }

    fun clear() {
        if (isStreaming) {
            synchronized(streamingLock) {
                streamedColumns.clear()
            }
            lightInitialized = true
            furnacesLit = false
            onCleared?.invoke()
            return
        }
        for (i in 0 until totalChunks) {
            chunks[i].fill(BlockId.AIR)
            lightChunks[i].fill(0)
            dirty[i] = true
        }
        lightInitialized = false
        furnacesLit = false
        onCleared?.invoke()
    }

    fun markAllDirty() {
        if (isStreaming) {
            synchronized(streamingLock) {
                for (col in streamedColumns.values) {
                    col.dirty.fill(true)
                }
            }
            return
        }
        dirty.fill(true)
    }

    fun markCoordDirty(wx: Int, wy: Int, wz: Int) {
        if (!inBounds(wx, wy, wz)) return
        val cx = toChunkX(wx)
        val cy = toChunkY(wy)
        val cz = toChunkZ(wz)
        val lx = toLocalX(wx)
        val ly = toLocalY(wy)
        val lz = toLocalZ(wz)
        if (isStreaming) {
            getColumnOrNull(cx, cz)?.let { if (cy in 0 until chunksY) it.dirty[cy] = true }
            if (lx == 0) getColumnOrNull(cx - 1, cz)?.let { if (cy in 0 until chunksY) it.dirty[cy] = true }
            if (lx == CHUNK_SIZE - 1) getColumnOrNull(cx + 1, cz)?.let { if (cy in 0 until chunksY) it.dirty[cy] = true }
            if (ly == 0 && cy > 0) getColumnOrNull(cx, cz)?.dirty?.set(cy - 1, true)
            if (ly == CHUNK_SIZE - 1 && cy < chunksY - 1) getColumnOrNull(cx, cz)?.dirty?.set(cy + 1, true)
            if (lz == 0) getColumnOrNull(cx, cz - 1)?.let { if (cy in 0 until chunksY) it.dirty[cy] = true }
            if (lz == CHUNK_SIZE - 1) getColumnOrNull(cx, cz + 1)?.let { if (cy in 0 until chunksY) it.dirty[cy] = true }
            return
        }
        dirty[chunkIndex(cx, cy, cz)] = true
        if (lx == 0 && cx > 0) dirty[chunkIndex(cx - 1, cy, cz)] = true
        if (lx == CHUNK_SIZE - 1 && cx < chunksX - 1) dirty[chunkIndex(cx + 1, cy, cz)] = true
        if (ly == 0 && cy > 0) dirty[chunkIndex(cx, cy - 1, cz)] = true
        if (ly == CHUNK_SIZE - 1 && cy < chunksY - 1) dirty[chunkIndex(cx, cy + 1, cz)] = true
        if (lz == 0 && cz > 0) dirty[chunkIndex(cx, cy, cz - 1)] = true
        if (lz == CHUNK_SIZE - 1 && cz < chunksZ - 1) dirty[chunkIndex(cx, cy, cz + 1)] = true
    }

    fun getBlock(wx: Int, wy: Int, wz: Int): Byte {
        if (!inBounds(wx, wy, wz)) return BlockId.AIR
        val cx = toChunkX(wx)
        val cy = toChunkY(wy)
        val cz = toChunkZ(wz)
        val lx = toLocalX(wx)
        val ly = toLocalY(wy)
        val lz = toLocalZ(wz)
        if (isStreaming) {
            val col = getColumnOrNull(cx, cz) ?: return BlockId.AIR
            if (cy !in 0 until chunksY) return BlockId.AIR
            return col.voxels[cy][voxelIndex(lx, ly, lz)]
        }
        return chunks[chunkIndex(cx, cy, cz)][voxelIndex(lx, ly, lz)]
    }

    fun setBlock(wx: Int, wy: Int, wz: Int, blockId: Byte): Boolean {
        if (!inBounds(wx, wy, wz)) return false
        val cx = toChunkX(wx)
        val cy = toChunkY(wy)
        val cz = toChunkZ(wz)
        val lx = toLocalX(wx)
        val ly = toLocalY(wy)
        val lz = toLocalZ(wz)
        val vi = voxelIndex(lx, ly, lz)
        if (isStreaming) {
            val col = getColumnOrNull(cx, cz) ?: return false
            if (cy !in 0 until chunksY) return false
            val oldId = col.voxels[cy][vi]
            if (oldId == blockId) return false
            col.voxels[cy][vi] = blockId
            col.clearInitialBlockState(cy, lx, ly, lz)
            col.dirty[cy] = true
            col.needsSave = true
            if (lx == 0) getColumnOrNull(cx - 1, cz)?.dirty?.set(cy, true)
            if (lx == CHUNK_SIZE - 1) getColumnOrNull(cx + 1, cz)?.dirty?.set(cy, true)
            if (ly == 0 && cy > 0) col.dirty[cy - 1] = true
            if (ly == CHUNK_SIZE - 1 && cy < chunksY - 1) col.dirty[cy + 1] = true
            if (lz == 0) getColumnOrNull(cx, cz - 1)?.dirty?.set(cy, true)
            if (lz == CHUNK_SIZE - 1) getColumnOrNull(cx, cz + 1)?.dirty?.set(cy, true)
            if (!suppressBlockEvents) onBlockChanged?.invoke(wx, wy, wz, oldId, blockId)
            return true
        }
        val ci = chunkIndex(cx, cy, cz)
        val oldId = chunks[ci][vi]
        if (oldId == blockId) return false
        chunks[ci][vi] = blockId
        dirty[ci] = true
        // Propagate dirty flag to neighbor chunks for seamless AO and face culling
        if (lx == 0 && cx > 0) dirty[chunkIndex(cx - 1, cy, cz)] = true
        if (lx == CHUNK_SIZE - 1 && cx < chunksX - 1) dirty[chunkIndex(cx + 1, cy, cz)] = true
        if (ly == 0 && cy > 0) dirty[chunkIndex(cx, cy - 1, cz)] = true
        if (ly == CHUNK_SIZE - 1 && cy < chunksY - 1) dirty[chunkIndex(cx, cy + 1, cz)] = true
        if (lz == 0 && cz > 0) dirty[chunkIndex(cx, cy, cz - 1)] = true
        if (lz == CHUNK_SIZE - 1 && cz < chunksZ - 1) dirty[chunkIndex(cx, cy, cz + 1)] = true
        if (!suppressBlockEvents) onBlockChanged?.invoke(wx, wy, wz, oldId, blockId)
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

    /** Constructs the End Portal gateway (or activates the deep shrine portal in Traditional mode). */
    fun buildEndPortalArch(active: Boolean) {
        if (!isTraditional) {
            // Protective platform slab
            for (dx in -3..3) {
                for (dz in -3..3) {
                    setIfAir(portalX + dx, portalY - 1, portalZ + dz, BlockId.END_STONE)
                }
            }
            // Subtle stepping bridge if absent
            for (z in 3..9) {
                setIfAir(0, 0, z, BlockId.END_STONE)
            }
        }
        // 3x3 horizontal frame ring (corners excluded, authentic End Portal silhouette)
        for (dx in -2..2) {
            for (dz in -2..2) {
                val isEdge = (abs(dx) == 2 && abs(dz) <= 1) || (abs(dz) == 2 && abs(dx) <= 1)
                val isInner = abs(dx) <= 1 && abs(dz) <= 1
                if (isEdge) {
                    setBlock(portalX + dx, portalY, portalZ + dz, BlockId.PORTAL_FRAME)
                } else if (isInner) {
                    setBlock(portalX + dx, portalY, portalZ + dz, if (active) BlockId.PORTAL_VORTEX else BlockId.AIR)
                }
            }
        }
        if (!isTraditional) {
            // Corner obsidian pillars with lanterns
            for (sx in listOf(-2, 2)) for (sz in listOf(-2, 2)) {
                setIfAir(portalX + sx, portalY, portalZ + sz, BlockId.OBSIDIAN)
                setIfAir(portalX + sx, portalY + 1, portalZ + sz, BlockId.LANTERN)
            }
        }
    }

    fun placeDragonEgg() {
        setBlock(portalX, portalY + 1, portalZ, BlockId.DRAGON_EGG)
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

    /** Exact Amanatides & Woo 3D DDA voxel traversal returning first solid (or targetable non-solid) block hit. */
    fun raycast(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float = 5.5f,
        includeNonSolid: Boolean = false,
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
            if (step > 0 && inBounds(x, y, z)) {
                val bid = getBlock(x, y, z)
                val hitMatch = if (includeNonSolid) BlockRegistry.isTargetable(bid) else BlockRegistry.isSolid(bid)
                if (hitMatch) {
                    return RaycastHit(x, y, z, nx, ny, nz, dist)
                }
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
