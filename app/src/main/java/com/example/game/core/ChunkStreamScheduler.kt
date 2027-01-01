package com.example.game.core

import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.floor

/**
 * Background priority streamer for infinite CDDA urban chunks.
 * Loads explored columns from disk or generates + lights new columns off the game/GL thread,
 * prioritizes columns ahead of the player's gaze, and attaches finished columns within a strict
 * per-frame count/time budget so crossing chunk borders never causes periodic freezes.
 */
class ChunkStreamScheduler(
    private val maxAttachPerTick: Int = 2,
    private val attachBudgetNanos: Long = 2_000_000L, // 2.0 ms
    private val maxInFlight: Int = 12,
) {
    private data class ReadyEntry(val epoch: Int, val key: Long, val column: StreamedColumn, val isNewlyGenerated: Boolean)
    private data class Candidate(val cx: Int, val cz: Int, val key: Long, val score: Float)

    private val epoch = AtomicInteger(0)
    private val inFlightKeys: MutableSet<Long> = Collections.newSetFromMap(ConcurrentHashMap())
    private val pendingQueue = ConcurrentLinkedQueue<Candidate>()
    private val readyQueue = ConcurrentLinkedQueue<ReadyEntry>()
    private val workerActive = AtomicBoolean(false)

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "voidcraft-chunk-streamer").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    /** Clears queued/in-flight work and invalidates any stale results from a previous world. */
    fun reset() {
        epoch.incrementAndGet()
        pendingQueue.clear()
        readyQueue.clear()
        inFlightKeys.clear()
    }

    /** Number of columns currently waiting in background generation or ready to attach. */
    fun pendingCount(): Int = inFlightKeys.size + readyQueue.size

    /**
     * Schedules missing columns within [radiusChunks] (prioritized near + ahead of look direction),
     * attaches up to [maxAttachPerTick] completed columns within [attachBudgetNanos], and evicts
     * columns outside `radiusChunks + 1`.
     *
     * Returns the number of columns attached or evicted during this tick.
     */
    fun tick(
        world: WorldGrid,
        slotId: String,
        playerX: Float,
        playerZ: Float,
        lookDirX: Float,
        lookDirZ: Float,
        worldSeed: Long,
        generatedChunks: MutableSet<Long>,
        radiusChunks: Int,
        loadColumn: ((slotId: String, cx: Int, cz: Int, chunksY: Int) -> StreamedColumn?)?,
        onEvictColumn: ((cx: Int, cz: Int, col: StreamedColumn) -> Unit)?,
        onColumnGenerated: ((cx: Int, cz: Int) -> Unit)? = null,
    ): Int {
        val currentEpoch = epoch.get()
        val r = radiusChunks.coerceIn(2, 10)
        val centerCx = world.toChunkX(floor(playerX).toInt())
        val centerCz = world.toChunkZ(floor(playerZ).toInt())
        val evictRadius = r + 1
        val chunksY = world.chunksY
        val minY = world.minY
        val maxY = world.maxY
        val furnaceLit = world.furnacesLit

        var changed = 0

        // 1. Drain completed background columns within a tight per-frame budget
        val startNs = System.nanoTime()
        var attached = 0
        while (attached < maxAttachPerTick) {
            if (attached > 0 && System.nanoTime() - startNs >= attachBudgetNanos) break
            val ready = readyQueue.poll() ?: break
            inFlightKeys.remove(ready.key)
            if (ready.epoch != currentEpoch) continue
            val col = ready.column
            if (abs(col.cx - centerCx) > evictRadius || abs(col.cz - centerCz) > evictRadius) {
                continue
            }
            if (world.attachColumn(col)) {
                generatedChunks.add(ready.key)
                world.markNeighborBordersIfNeeded(col)
                if (ready.isNewlyGenerated) {
                    onColumnGenerated?.invoke(col.cx, col.cz)
                }
                attached++
                changed++
            }
        }

        // 2. Evict distant columns past radius + 1 hysteresis ring
        val currentCols = world.snapshotStreamedColumns()
        for (col in currentCols) {
            if (abs(col.cx - centerCx) > evictRadius || abs(col.cz - centerCz) > evictRadius) {
                onEvictColumn?.invoke(col.cx, col.cz, col)
                world.evictColumn(col.cx, col.cz)
                changed++
            }
        }

        // 3. Collect missing columns inside the active radius, sorted closest + forward-biased
        if (inFlightKeys.size < maxInFlight) {
            val missing = ArrayList<Candidate>()
            for (cz in (centerCz - r)..(centerCz + r)) {
                for (cx in (centerCx - r)..(centerCx + r)) {
                    val key = WorldGrid.packColumnKey(cx, cz)
                    if (world.hasColumn(cx, cz) || inFlightKeys.contains(key)) continue
                    val dx = (cx - centerCx).toFloat()
                    val dz = (cz - centerCz).toFloat()
                    val distSq = dx * dx + dz * dz
                    // Mild forward bias so chunks in front of the player arrive before chunks behind fog
                    val dot = dx * lookDirX + dz * lookDirZ
                    val forwardBonus = if (dot > 0f) dot * 1.4f else dot * 0.35f
                    missing.add(Candidate(cx, cz, key, distSq - forwardBonus))
                }
            }
            if (missing.isNotEmpty()) {
                missing.sortBy { it.score }
                val slots = (maxInFlight - inFlightKeys.size).coerceAtLeast(0)
                val submitCount = minOf(slots, missing.size)
                for (i in 0 until submitCount) {
                    val cand = missing[i]
                    if (inFlightKeys.add(cand.key)) {
                        pendingQueue.add(cand)
                    }
                }
                pumpWorker(
                    currentEpoch = currentEpoch,
                    slotId = slotId,
                    chunksY = chunksY,
                    minY = minY,
                    maxY = maxY,
                    worldSeed = worldSeed,
                    furnaceLit = furnaceLit,
                    loadColumn = loadColumn,
                )
            }
        }

        return changed
    }

    private fun pumpWorker(
        currentEpoch: Int,
        slotId: String,
        chunksY: Int,
        minY: Int,
        maxY: Int,
        worldSeed: Long,
        furnaceLit: Boolean,
        loadColumn: ((slotId: String, cx: Int, cz: Int, chunksY: Int) -> StreamedColumn?)?,
    ) {
        if (!workerActive.compareAndSet(false, true)) return
        executor.execute {
            try {
                while (true) {
                    val cand = pendingQueue.poll() ?: break
                    if (epoch.get() != currentEpoch) {
                        inFlightKeys.remove(cand.key)
                        continue
                    }
                    val loaded = try {
                        loadColumn?.invoke(slotId, cand.cx, cand.cz, chunksY)
                    } catch (_: Throwable) {
                        null
                    }
                    val col = if (loaded != null) {
                        StreamedColumn(cand.cx, cand.cz, chunksY).also { out ->
                            for (cy in 0 until chunksY) {
                                if (cy < loaded.voxels.size) {
                                    loaded.voxels[cy].copyInto(out.voxels[cy])
                                }
                            }
                            out.hasGenerated = true
                            out.needsSave = false
                        }
                    } else {
                        CddaDistrictGenerator.generateColumnData(
                            cx = cand.cx,
                            cz = cand.cz,
                            chunksY = chunksY,
                            minY = minY,
                            maxY = maxY,
                            worldSeed = worldSeed,
                        )
                    }
                    VoxelLightEngine.computeColumnLight(col, minY, maxY, chunksY, furnaceLit)
                    if (epoch.get() != currentEpoch) {
                        inFlightKeys.remove(cand.key)
                        continue
                    }
                    readyQueue.add(ReadyEntry(currentEpoch, cand.key, col, isNewlyGenerated = loaded == null))
                }
            } finally {
                workerActive.set(false)
                // Re-kick if another item arrived between poll() returning null and clearing workerActive
                if (pendingQueue.isNotEmpty() && epoch.get() == currentEpoch) {
                    pumpWorker(currentEpoch, slotId, chunksY, minY, maxY, worldSeed, furnaceLit, loadColumn)
                }
            }
        }
    }

    /** Cleanly shuts down the background thread if the owning simulation is torn down. */
    fun shutdown() {
        reset()
        executor.shutdownNow()
    }
}
