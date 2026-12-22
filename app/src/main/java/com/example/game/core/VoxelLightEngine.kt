package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max

/**
 * Per-block light emission and attenuation rules for the dual-channel voxel lightmap.
 * High nibble = sky light (0..15), low nibble = block light (0..15).
 */
object VoxelLightProps {
    const val MAX_LIGHT = 15

    /** Emitted block light radius (0..15). Furnaces radiate warm hearth light only while actively smelting. */
    fun emissionFor(id: Byte, furnaceLit: Boolean = false): Int = when (id) {
        BlockId.LAVA,
        BlockId.FIRE,
        BlockId.GLOWSTONE,
        BlockId.LANTERN,
        BlockId.JACK_O_LANTERN,
        BlockId.VOID_CRYSTAL,
        BlockId.PORTAL_VORTEX,
        BlockId.SOLAR_GLASS,
        -> 15
        BlockId.TORCH,
        BlockId.DRAGON_EGG,
        -> 14
        BlockId.ALTAR_PEDESTAL -> 13
        BlockId.FURNACE -> if (furnaceLit) 13 else 0
        BlockId.RUNESTONE,
        BlockId.AMETHYST_CLUSTER,
        -> 11
        BlockId.PORTAL_FRAME -> 9
        BlockId.REDSTONE_TORCH,
        BlockId.BONUS_CHEST,
        -> 7
        BlockId.SCULK,
        BlockId.SLIME_BLOCK,
        BlockId.DIAMOND_BLOCK,
        BlockId.DEEPSLATE_DIAMOND_ORE,
        BlockId.DEEPSLATE_EMERALD_ORE,
        BlockId.DEEPSLATE_REDSTONE_ORE,
        -> 4
        else -> 0
    }

    /** True if the block completely prevents sky light and block light from passing through it. */
    fun isLightBlocker(id: Byte): Boolean =
        BlockRegistry.isOpaque(id) && !BlockRegistry.isLeavesBlock(id)

    /**
     * Vertical sky-light opacity cost as sunlight travels straight down:
     * 0 for air/transparent panes/torches/plants, 1 for leaves (dappled shade), 2 for water, 15 for opaque solids.
     */
    fun skyAttenuationFor(id: Byte): Int = when {
        id == BlockId.AIR -> 0
        isLightBlocker(id) -> MAX_LIGHT
        id == BlockId.WATER -> 2
        BlockRegistry.isLeavesBlock(id) -> 1
        else -> 0
    }

    /**
     * Propagation step attenuation for BFS light spreading into adjacent neighbors:
     * minimum 1 per voxel step so torchlight/sky-under-overhang falls off smoothly with distance.
     */
    fun spreadAttenuationFor(id: Byte): Int = when {
        id == BlockId.AIR -> 1
        isLightBlocker(id) -> MAX_LIGHT
        id == BlockId.WATER -> 2
        BlockRegistry.isLeavesBlock(id) -> 2
        else -> 1
    }

    /** Returns true if holding this item visually warms the first-person held hand/item in dark caves. */
    fun heldItemLightLevel(itemId: Int): Float {
        val def = ItemRegistry.get(itemId) ?: return 0f
        if (def.placeBlockId == BlockId.AIR) return 0f
        return (emissionFor(def.placeBlockId, furnaceLit = false) / MAX_LIGHT.toFloat()).coerceIn(0f, 1f)
    }
}

/**
 * Incremental dual-channel BFS voxel lighting engine (sky light 0..15 + block light 0..15).
 * Runs purely in Kotlin with zero Android dependencies so lighting invariants are unit-tested on the JVM.
 */
object VoxelLightEngine {
    private const val MAX_LIGHT = VoxelLightProps.MAX_LIGHT
    private val DX = intArrayOf(1, -1, 0, 0, 0, 0)
    private val DY = intArrayOf(0, 0, 1, -1, 0, 0)
    private val DZ = intArrayOf(0, 0, 0, 0, 1, -1)

    // Reusable ring buffers to keep recomputation and incremental edits allocation-free
    private const val QUEUE_CAP = 131072
    private var bfsQueue = IntArray(QUEUE_CAP)
    private var bfsValQueue = ByteArray(QUEUE_CAP)
    private var remQueue = IntArray(QUEUE_CAP)
    private var remValQueue = ByteArray(QUEUE_CAP)

    private fun pack(wx: Int, wy: Int, wz: Int): Int {
        val x = wx - WorldGrid.WORLD_MIN_X
        val y = wy - WorldGrid.WORLD_MIN_Y
        val z = wz - WorldGrid.WORLD_MIN_Z
        return (y shl 14) or (z shl 7) or x
    }

    private fun unpackX(p: Int): Int = (p and 0x7F) + WorldGrid.WORLD_MIN_X
    private fun unpackZ(p: Int): Int = ((p ushr 7) and 0x7F) + WorldGrid.WORLD_MIN_Z
    private fun unpackY(p: Int): Int = ((p ushr 14) and 0x3F) + WorldGrid.WORLD_MIN_Y

    private fun markLightChunkDirty(world: WorldGrid, wx: Int, wy: Int, wz: Int) {
        world.markCoordDirty(wx, wy, wz)
    }

    /** Full rebuild of sky light and block light across all chunks (used on world init/load). */
    fun recomputeAll(world: WorldGrid, furnaceLit: Boolean) {
        for (i in 0 until WorldGrid.TOTAL_CHUNKS) {
            world.lightChunks[i].fill(0)
        }

        var skyHead = 0
        var skyTail = 0
        var blkHead = 0
        var blkTail = 0

        // 1. Seed vertical sky light columns from WORLD_MAX_Y downwards
        for (wz in WorldGrid.WORLD_MIN_Z..WorldGrid.WORLD_MAX_Z) {
            for (wx in WorldGrid.WORLD_MIN_X..WorldGrid.WORLD_MAX_X) {
                var sky = MAX_LIGHT
                for (wy in WorldGrid.WORLD_MAX_Y downTo WorldGrid.WORLD_MIN_Y) {
                    val bid = world.getBlock(wx, wy, wz)
                    val skyCost = VoxelLightProps.skyAttenuationFor(bid)
                    if (skyCost >= MAX_LIGHT) {
                        sky = 0
                    } else if (sky > 0) {
                        sky = (sky - skyCost).coerceAtLeast(0)
                        if (sky > 0) {
                            world.setSkyLightRaw(wx, wy, wz, sky)
                            if (skyTail < QUEUE_CAP) {
                                bfsQueue[skyTail] = pack(wx, wy, wz)
                                bfsValQueue[skyTail] = sky.toByte()
                                skyTail++
                            }
                        }
                    }

                    val em = VoxelLightProps.emissionFor(bid, furnaceLit)
                    if (em > 0) {
                        world.setBlockLightRaw(wx, wy, wz, em)
                        if (blkTail < QUEUE_CAP) {
                            remQueue[blkTail] = pack(wx, wy, wz)
                            remValQueue[blkTail] = em.toByte()
                            blkTail++
                        }
                    }
                }
            }
        }

        // 2. Flood-fill sky light under overhangs and into caves (only into voxels that aren't already >= next)
        while (skyHead < skyTail) {
            val idx = skyHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)
            if (world.getSkyLightRaw(x, y, z) != cur) continue
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val step = if (d == 3 && VoxelLightProps.skyAttenuationFor(nBid) == 0 && cur == MAX_LIGHT) {
                    0
                } else {
                    VoxelLightProps.spreadAttenuationFor(nBid)
                }
                val next = cur - step
                if (next > world.getSkyLightRaw(nx, ny, nz)) {
                    world.setSkyLightRaw(nx, ny, nz, next)
                    if (skyTail < QUEUE_CAP) {
                        bfsQueue[skyTail] = pack(nx, ny, nz)
                        bfsValQueue[skyTail] = next.toByte()
                        skyTail++
                    }
                }
            }
        }

        // 3. Flood-fill block light from all emissive sources (reuse bfsQueue)
        var head = 0
        var tail = 0
        for (i in 0 until blkTail) {
            bfsQueue[tail] = remQueue[i]
            bfsValQueue[tail] = remValQueue[i]
            tail++
        }
        while (head < tail) {
            val idx = head++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)
            if (world.getBlockLightRaw(x, y, z) != cur) continue
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                if (next > world.getBlockLightRaw(nx, ny, nz)) {
                    world.setBlockLightRaw(nx, ny, nz, next)
                    if (tail < QUEUE_CAP) {
                        bfsQueue[tail] = pack(nx, ny, nz)
                        bfsValQueue[tail] = next.toByte()
                        tail++
                    }
                }
            }
        }

        world.lightInitialized = true
    }

    /**
     * Incrementally updates sky light and block light when a single block changes,
     * marking every affected chunk (including neighbors across chunk borders) dirty.
     */
    fun onBlockChanged(
        world: WorldGrid,
        wx: Int,
        wy: Int,
        wz: Int,
        oldId: Byte,
        newId: Byte,
        furnaceLit: Boolean,
    ) {
        if (!world.lightInitialized || !WorldGrid.inBounds(wx, wy, wz)) return
        val oldEm = VoxelLightProps.emissionFor(oldId, furnaceLit)
        val newEm = VoxelLightProps.emissionFor(newId, furnaceLit)
        val oldBlock = VoxelLightProps.isLightBlocker(oldId)
        val newBlock = VoxelLightProps.isLightBlocker(newId)
        val oldAtten = VoxelLightProps.skyAttenuationFor(oldId)
        val newAtten = VoxelLightProps.skyAttenuationFor(newId)

        if (oldEm != newEm || oldBlock != newBlock) {
            updateBlockLightAt(world, wx, wy, wz, oldEm, newEm, newBlock)
        }
        if (oldBlock != newBlock || oldAtten != newAtten) {
            updateSkyLightAt(world, wx, wy, wz)
        }
    }

    /** Updates block light emission at one placed furnace without changing block IDs. */
    fun refreshSourceAt(world: WorldGrid, wx: Int, wy: Int, wz: Int, oldEm: Int, newEm: Int) {
        if (!world.lightInitialized || oldEm == newEm || !WorldGrid.inBounds(wx, wy, wz)) return
        val isBlocked = VoxelLightProps.isLightBlocker(world.getBlock(wx, wy, wz))
        updateBlockLightAt(world, wx, wy, wz, oldEm, newEm, isBlocked)
    }

    private fun updateBlockLightAt(
        world: WorldGrid,
        wx: Int,
        wy: Int,
        wz: Int,
        oldEm: Int,
        newEm: Int,
        newBlocked: Boolean,
    ) {
        var rHead = 0
        var rTail = 0
        var aHead = 0
        var aTail = 0

        val curLight = world.getBlockLightRaw(wx, wy, wz)
        if ((newBlocked && newEm == 0) || newEm < oldEm || newEm < curLight) {
            if (curLight > 0) {
                remQueue[rTail] = pack(wx, wy, wz)
                remValQueue[rTail] = curLight.toByte()
                rTail++
                world.setBlockLightRaw(wx, wy, wz, 0)
                markLightChunkDirty(world, wx, wy, wz)
            }
        }

        // Remove stale block light via BFS; collect boundary voxels with >= light to re-flood
        while (rHead < rTail) {
            val idx = rHead++
            val p = remQueue[idx]
            val oldVal = remValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)

            // If this voxel itself is a surviving emitter (including opaque ones like lanterns/lit furnaces), re-seed it
            if (x == wx && y == wy && z == wz && newEm > 0) {
                world.setBlockLightRaw(x, y, z, newEm)
                if (aTail < QUEUE_CAP) {
                    bfsQueue[aTail] = p
                    bfsValQueue[aTail] = newEm.toByte()
                    aTail++
                }
            }

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nVal = world.getBlockLightRaw(nx, ny, nz)
                if (nVal == 0) continue
                if (nVal < oldVal) {
                    world.setBlockLightRaw(nx, ny, nz, 0)
                    markLightChunkDirty(world, nx, ny, nz)
                    if (rTail < QUEUE_CAP) {
                        remQueue[rTail] = pack(nx, ny, nz)
                        remValQueue[rTail] = nVal.toByte()
                        rTail++
                    }
                } else {
                    if (aTail < QUEUE_CAP) {
                        bfsQueue[aTail] = pack(nx, ny, nz)
                        bfsValQueue[aTail] = nVal.toByte()
                        aTail++
                    }
                }
            }
        }

        // Seed the center cell if it emits light (including opaque emitters like glowstone/lantern/lit furnace)
        if (newEm > 0 && newEm >= world.getBlockLightRaw(wx, wy, wz)) {
            world.setBlockLightRaw(wx, wy, wz, newEm)
            markLightChunkDirty(world, wx, wy, wz)
            if (aTail < QUEUE_CAP) {
                bfsQueue[aTail] = pack(wx, wy, wz)
                bfsValQueue[aTail] = newEm.toByte()
                aTail++
            }
        }
        if (!newBlocked) {
            for (d in 0 until 6) {
                val nx = wx + DX[d]
                val ny = wy + DY[d]
                val nz = wz + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nVal = world.getBlockLightRaw(nx, ny, nz)
                if (nVal > 1 && aTail < QUEUE_CAP) {
                    bfsQueue[aTail] = pack(nx, ny, nz)
                    bfsValQueue[aTail] = nVal.toByte()
                    aTail++
                }
            }
        }

        // Re-propagate block light from surviving emitters and boundary cells
        while (aHead < aTail) {
            val idx = aHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                if (next > world.getBlockLightRaw(nx, ny, nz)) {
                    world.setBlockLightRaw(nx, ny, nz, next)
                    markLightChunkDirty(world, nx, ny, nz)
                    if (aTail < QUEUE_CAP) {
                        bfsQueue[aTail] = pack(nx, ny, nz)
                        bfsValQueue[aTail] = next.toByte()
                        aTail++
                    }
                }
            }
        }

        // Also restore nearby emitters that were temporarily zeroed during removal sweep
        for (i in 0 until rTail) {
            val p = remQueue[i]
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)
            val em = VoxelLightProps.emissionFor(world.getBlock(x, y, z), furnaceLit = world.furnacesLit)
            if (em > world.getBlockLightRaw(x, y, z)) {
                world.setBlockLightRaw(x, y, z, em)
                markLightChunkDirty(world, x, y, z)
                if (aTail < QUEUE_CAP) {
                    bfsQueue[aTail] = p
                    bfsValQueue[aTail] = em.toByte()
                    aTail++
                }
            }
        }
        while (aHead < aTail) {
            val idx = aHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)
            if (cur <= 1) continue
            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                if (next > world.getBlockLightRaw(nx, ny, nz)) {
                    world.setBlockLightRaw(nx, ny, nz, next)
                    markLightChunkDirty(world, nx, ny, nz)
                    if (aTail < QUEUE_CAP) {
                        bfsQueue[aTail] = pack(nx, ny, nz)
                        bfsValQueue[aTail] = next.toByte()
                        aTail++
                    }
                }
            }
        }
    }

    private fun updateSkyLightAt(world: WorldGrid, wx: Int, wy: Int, wz: Int) {
        var rHead = 0
        var rTail = 0
        var aHead = 0
        var aTail = 0

        // Verify whether overhead column is genuinely direct sunlight (all transparent above with no blockers)
        var directSky = MAX_LIGHT
        for (cy in WorldGrid.WORLD_MAX_Y downTo wy + 1) {
            val c = VoxelLightProps.skyAttenuationFor(world.getBlock(wx, cy, wz))
            if (c >= MAX_LIGHT) {
                directSky = 0
                break
            }
            directSky = (directSky - c).coerceAtLeast(0)
        }
        var colSky = directSky
        for (cy in wy downTo WorldGrid.WORLD_MIN_Y) {
            val bid = world.getBlock(wx, cy, wz)
            val cost = VoxelLightProps.skyAttenuationFor(bid)
            val prev = world.getSkyLightRaw(wx, cy, wz)
            val next = if (cost >= MAX_LIGHT) 0 else (colSky - cost).coerceAtLeast(0)
            colSky = next

            if (next < prev) {
                world.setSkyLightRaw(wx, cy, wz, 0)
                markLightChunkDirty(world, wx, cy, wz)
                if (rTail < QUEUE_CAP) {
                    remQueue[rTail] = pack(wx, cy, wz)
                    remValQueue[rTail] = prev.toByte()
                    rTail++
                }
                if (next > 0) {
                    world.setSkyLightRaw(wx, cy, wz, next)
                    if (aTail < QUEUE_CAP) {
                        bfsQueue[aTail] = pack(wx, cy, wz)
                        bfsValQueue[aTail] = next.toByte()
                        aTail++
                    }
                }
            } else if (next > prev) {
                world.setSkyLightRaw(wx, cy, wz, next)
                markLightChunkDirty(world, wx, cy, wz)
                if (aTail < QUEUE_CAP) {
                    bfsQueue[aTail] = pack(wx, cy, wz)
                    bfsValQueue[aTail] = next.toByte()
                    aTail++
                }
            }
            if (cost >= MAX_LIGHT && prev == 0) break
        }

        // Remove stale propagated sky light beneath newly placed roofs/walls
        while (rHead < rTail) {
            val idx = rHead++
            val p = remQueue[idx]
            val oldVal = remValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nVal = world.getSkyLightRaw(nx, ny, nz)
                if (nVal == 0) continue
                val movingDownDirect = (d == 3 && oldVal == MAX_LIGHT && nVal == MAX_LIGHT)
                if (nVal < oldVal || movingDownDirect) {
                    world.setSkyLightRaw(nx, ny, nz, 0)
                    markLightChunkDirty(world, nx, ny, nz)
                    if (rTail < QUEUE_CAP) {
                        remQueue[rTail] = pack(nx, ny, nz)
                        remValQueue[rTail] = nVal.toByte()
                        rTail++
                    }
                } else {
                    if (aTail < QUEUE_CAP) {
                        bfsQueue[aTail] = pack(nx, ny, nz)
                        bfsValQueue[aTail] = nVal.toByte()
                        aTail++
                    }
                }
            }
        }

        // If the edited block is now open/translucent, let neighboring sky light flow in
        if (!VoxelLightProps.isLightBlocker(world.getBlock(wx, wy, wz))) {
            for (d in 0 until 6) {
                val nx = wx + DX[d]
                val ny = wy + DY[d]
                val nz = wz + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nVal = world.getSkyLightRaw(nx, ny, nz)
                if (nVal > 0 && aTail < QUEUE_CAP) {
                    bfsQueue[aTail] = pack(nx, ny, nz)
                    bfsValQueue[aTail] = nVal.toByte()
                    aTail++
                }
            }
        }

        // Re-propagate sky light cleanly around edges and under overhangs
        while (aHead < aTail) {
            val idx = aHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(p)
            val y = unpackY(p)
            val z = unpackZ(p)
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!WorldGrid.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val step = if (d == 3 && VoxelLightProps.skyAttenuationFor(nBid) == 0 && cur == MAX_LIGHT) {
                    0
                } else {
                    VoxelLightProps.spreadAttenuationFor(nBid)
                }
                val next = cur - step
                if (next > world.getSkyLightRaw(nx, ny, nz)) {
                    world.setSkyLightRaw(nx, ny, nz, next)
                    markLightChunkDirty(world, nx, ny, nz)
                    if (aTail < QUEUE_CAP) {
                        bfsQueue[aTail] = pack(nx, ny, nz)
                        bfsValQueue[aTail] = next.toByte()
                        aTail++
                    }
                }
            }
        }
    }

    /** Normalized sky light (0..1) for a world coordinate; open sky beyond bounds returns 1.0. */
    fun sampleSkyLight(world: WorldGrid, wx: Int, wy: Int, wz: Int): Float {
        if (wy > WorldGrid.WORLD_MAX_Y) return 1f
        if (wy < WorldGrid.WORLD_MIN_Y) return 0f
        if (!WorldGrid.inBounds(wx, wy, wz)) return 1f
        return world.getSkyLightRaw(wx, wy, wz) / MAX_LIGHT.toFloat()
    }

    /** Normalized block light (0..1) for a world coordinate; out of bounds returns 0. */
    fun sampleBlockLight(world: WorldGrid, wx: Int, wy: Int, wz: Int): Float {
        if (!WorldGrid.inBounds(wx, wy, wz)) return 0f
        return world.getBlockLightRaw(wx, wy, wz) / MAX_LIGHT.toFloat()
    }

    /** Samples smooth entity lighting (sky01, block01) at continuous world coordinates. */
    fun sampleEntityLight(world: WorldGrid, x: Float, y: Float, z: Float): Pair<Float, Float> {
        val wx = floor(x).toInt()
        val wy = floor(y).toInt()
        val wz = floor(z).toInt()
        return sampleSkyLight(world, wx, wy, wz) to sampleBlockLight(world, wx, wy, wz)
    }

    /** Smoothly averages sky/block light across up to 4 non-blocking cells touching a face vertex. */
    fun smoothCornerLight(
        world: WorldGrid,
        faceX: Int,
        faceY: Int,
        faceZ: Int,
        ax: Int,
        ay: Int,
        az: Int,
        bx: Int,
        by: Int,
        bz: Int,
    ): Pair<Float, Float> {
        var skySum = 0f
        var blkSum = 0f
        var count = 0

        fun add(tx: Int, ty: Int, tz: Int) {
            if (WorldGrid.inBounds(tx, ty, tz) && VoxelLightProps.isLightBlocker(world.getBlock(tx, ty, tz))) return
            skySum += sampleSkyLight(world, tx, ty, tz)
            blkSum += sampleBlockLight(world, tx, ty, tz)
            count++
        }

        add(faceX, faceY, faceZ)
        val b1Blocked = WorldGrid.inBounds(faceX + ax, faceY + ay, faceZ + az) &&
            VoxelLightProps.isLightBlocker(world.getBlock(faceX + ax, faceY + ay, faceZ + az))
        val b2Blocked = WorldGrid.inBounds(faceX + bx, faceY + by, faceZ + bz) &&
            VoxelLightProps.isLightBlocker(world.getBlock(faceX + bx, faceY + by, faceZ + bz))
        add(faceX + ax, faceY + ay, faceZ + az)
        add(faceX + bx, faceY + by, faceZ + bz)
        if (!(b1Blocked && b2Blocked)) {
            add(faceX + ax + bx, faceY + ay + by, faceZ + az + bz)
        }

        return if (count > 0) (skySum / count) to (blkSum / count) else 0f to 0f
    }

    /** Advances moon phase (0..7) smoothly from elapsed day time / day counter. */
    fun moonPhaseFromDayCount(dayCount: Int): Int = ((dayCount % 8) + 8) % 8
}
