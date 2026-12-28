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

    /** Emitted block light radius (0..15). Furnaces radiate warm hearth light only while actively smelting; worklights only when powered; building lights can be darkened via terminal. */
    fun emissionFor(
        id: Byte,
        furnaceLit: Boolean = false,
        worklightPowered: Boolean = false,
        darkened: Boolean = false,
    ): Int = if (darkened) 0 else when (id) {
        BlockId.LAVA,
        BlockId.FIRE,
        BlockId.GLOWSTONE,
        BlockId.LANTERN,
        BlockId.JACK_O_LANTERN,
        BlockId.VOID_CRYSTAL,
        BlockId.PORTAL_VORTEX,
        BlockId.SOLAR_GLASS,
        BlockId.LAB_FLUORESCENT,
        -> 15
        BlockId.POWERED_WORKLIGHT -> if (worklightPowered) 15 else 0
        BlockId.TORCH,
        BlockId.DRAGON_EGG,
        -> 14
        BlockId.ALTAR_PEDESTAL,
        BlockId.CAMPFIRE,
        BlockId.CEILING_LAMP,
        -> 13
        BlockId.EMERGENCY_LIGHT_RED,
        BlockId.GLOWSTICK_TORCH,
        -> 12
        BlockId.FURNACE -> if (furnaceLit) 13 else 0
        BlockId.RUNESTONE,
        BlockId.AMETHYST_CLUSTER,
        BlockId.WOOD_STOVE,
        -> 11
        BlockId.PORTAL_FRAME -> 9
        BlockId.REDSTONE_TORCH,
        BlockId.BONUS_CHEST,
        -> 7
        BlockId.CHEMICAL_SPILL,
        -> 5
        BlockId.SCULK,
        BlockId.SLIME_BLOCK,
        BlockId.DIAMOND_BLOCK,
        BlockId.DEEPSLATE_DIAMOND_ORE,
        BlockId.DEEPSLATE_EMERALD_ORE,
        BlockId.DEEPSLATE_REDSTONE_ORE,
        BlockId.THIRD_RAIL,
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

    // Reusable arrays that grow lazily when switching to larger 160x64x160 Traditional worlds
    private var bfsQueue = IntArray(131072)
    private var bfsValQueue = ByteArray(131072)
    private var remQueue = IntArray(131072)
    private var remValQueue = ByteArray(131072)

    private fun ensureBfsCap(needed: Int) {
        if (needed < bfsQueue.size) return
        val next = max(bfsQueue.size * 2, needed + 16384)
        bfsQueue = bfsQueue.copyOf(next)
        bfsValQueue = bfsValQueue.copyOf(next)
    }

    private fun ensureRemCap(needed: Int) {
        if (needed < remQueue.size) return
        val next = max(remQueue.size * 2, needed + 16384)
        remQueue = remQueue.copyOf(next)
        remValQueue = remValQueue.copyOf(next)
    }

    // 9 bits X (0..511), 9 bits Z (0..511), 7 bits Y (0..127) -> 25 bits total
    private fun pack(world: WorldGrid, wx: Int, wy: Int, wz: Int): Int {
        val x = wx - world.minX
        val y = wy - world.minY
        val z = wz - world.minZ
        return (y shl 18) or (z shl 9) or x
    }

    private fun unpackX(world: WorldGrid, p: Int): Int = (p and 0x1FF) + world.minX
    private fun unpackZ(world: WorldGrid, p: Int): Int = ((p ushr 9) and 0x1FF) + world.minZ
    private fun unpackY(world: WorldGrid, p: Int): Int = ((p ushr 18) and 0x7F) + world.minY

    private fun markLightChunkDirty(world: WorldGrid, wx: Int, wy: Int, wz: Int) {
        world.markCoordDirty(wx, wy, wz)
    }

    /** Full rebuild of sky light and block light across all chunks (used on world init/load). */
    fun recomputeAll(world: WorldGrid, furnaceLit: Boolean) {
        if (world.isStreaming) {
            for (col in world.snapshotStreamedColumns()) {
                computeColumnLight(world, col.cx, col.cz, furnaceLit)
            }
            world.lightInitialized = true
            return
        }
        for (i in 0 until world.totalChunks) {
            world.lightChunks[i].fill(0)
        }

        var skyHead = 0
        var skyTail = 0
        var blkTail = 0

        // 1. Seed vertical sky light columns from world.maxY downwards (queue only border/edge cells for BFS!)
        for (wz in world.minZ..world.maxZ) {
            for (wx in world.minX..world.maxX) {
                var sky = MAX_LIGHT
                for (wy in world.maxY downTo world.minY) {
                    val bid = world.getBlock(wx, wy, wz)
                    val skyCost = VoxelLightProps.skyAttenuationFor(bid)
                    if (skyCost >= MAX_LIGHT) {
                        sky = 0
                    } else if (sky > 0) {
                        sky = (sky - skyCost).coerceAtLeast(0)
                        if (sky > 0) {
                            world.setSkyLightRaw(wx, wy, wz, sky)
                        }
                    }

                    val coord = if (world.darkenedLightCoords.isNotEmpty() || world.litWorklightCoords.isNotEmpty()) ContainerCoord(wx, wy, wz) else null
                    val wlLit = coord != null && coord in world.litWorklightCoords
                    val isDark = coord != null && coord in world.darkenedLightCoords
                    val em = VoxelLightProps.emissionFor(bid, furnaceLit, worklightPowered = wlLit, darkened = isDark)
                    if (em > 0) {
                        world.setBlockLightRaw(wx, wy, wz, em)
                        ensureRemCap(blkTail)
                        remQueue[blkTail] = pack(world, wx, wy, wz)
                        remValQueue[blkTail] = em.toByte()
                        blkTail++
                    }
                }
            }
        }

        // Seed sky BFS only from lit cells touching a lower-light non-blocking neighbor (cuts queue size 10x on open maps)
        for (wz in world.minZ..world.maxZ) {
            for (wx in world.minX..world.maxX) {
                for (wy in world.maxY downTo world.minY) {
                    val cur = world.getSkyLightRaw(wx, wy, wz)
                    if (cur <= 1) continue
                    var needsSpread = false
                    for (d in 0 until 6) {
                        val nx = wx + DX[d]
                        val ny = wy + DY[d]
                        val nz = wz + DZ[d]
                        if (!world.inBounds(nx, ny, nz)) continue
                        val nBid = world.getBlock(nx, ny, nz)
                        if (VoxelLightProps.isLightBlocker(nBid)) continue
                        val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                        if (next > world.getSkyLightRaw(nx, ny, nz)) {
                            needsSpread = true
                            break
                        }
                    }
                    if (needsSpread) {
                        ensureBfsCap(skyTail)
                        bfsQueue[skyTail] = pack(world, wx, wy, wz)
                        bfsValQueue[skyTail] = cur.toByte()
                        skyTail++
                    }
                }
            }
        }

        // 2. Flood-fill sky light under overhangs, trees, and into caves
        while (skyHead < skyTail) {
            val idx = skyHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)
            if (world.getSkyLightRaw(x, y, z) != cur) continue
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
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
                    ensureBfsCap(skyTail)
                    bfsQueue[skyTail] = pack(world, nx, ny, nz)
                    bfsValQueue[skyTail] = next.toByte()
                    skyTail++
                }
            }
        }

        // 3. Flood-fill block light from all emissive sources (reuse bfsQueue)
        var head = 0
        var tail = 0
        ensureBfsCap(blkTail)
        for (i in 0 until blkTail) {
            bfsQueue[tail] = remQueue[i]
            bfsValQueue[tail] = remValQueue[i]
            tail++
        }
        while (head < tail) {
            val idx = head++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)
            if (world.getBlockLightRaw(x, y, z) != cur) continue
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                if (next > world.getBlockLightRaw(nx, ny, nz)) {
                    world.setBlockLightRaw(nx, ny, nz, next)
                    ensureBfsCap(tail)
                    bfsQueue[tail] = pack(world, nx, ny, nz)
                    bfsValQueue[tail] = next.toByte()
                    tail++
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
        if (!world.lightInitialized || !world.inBounds(wx, wy, wz)) return
        if (world.isStreaming) {
            computeColumnLight(world, world.toChunkX(wx), world.toChunkZ(wz), furnaceLit)
            return
        }
        val c = ContainerCoord(wx, wy, wz)
        val wlLit = c in world.litWorklightCoords
        val isDark = c in world.darkenedLightCoords
        val oldEm = VoxelLightProps.emissionFor(oldId, furnaceLit, worklightPowered = wlLit, darkened = isDark)
        val newEm = VoxelLightProps.emissionFor(newId, furnaceLit, worklightPowered = wlLit, darkened = isDark)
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
        if (!world.lightInitialized || oldEm == newEm || !world.inBounds(wx, wy, wz)) return
        if (world.isStreaming) {
            computeColumnLight(world, world.toChunkX(wx), world.toChunkZ(wz), world.furnacesLit)
            return
        }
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
        if (world.isStreaming) return
        var rHead = 0
        var rTail = 0
        var aHead = 0
        var aTail = 0

        val curLight = world.getBlockLightRaw(wx, wy, wz)
        if ((newBlocked && newEm == 0) || newEm < oldEm || newEm < curLight) {
            if (curLight > 0) {
                ensureRemCap(rTail)
                remQueue[rTail] = pack(world, wx, wy, wz)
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
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)

            if (x == wx && y == wy && z == wz && newEm > 0) {
                world.setBlockLightRaw(x, y, z, newEm)
                ensureBfsCap(aTail)
                bfsQueue[aTail] = p
                bfsValQueue[aTail] = newEm.toByte()
                aTail++
            }

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nVal = world.getBlockLightRaw(nx, ny, nz)
                if (nVal == 0) continue
                if (nVal < oldVal) {
                    world.setBlockLightRaw(nx, ny, nz, 0)
                    markLightChunkDirty(world, nx, ny, nz)
                    ensureRemCap(rTail)
                    remQueue[rTail] = pack(world, nx, ny, nz)
                    remValQueue[rTail] = nVal.toByte()
                    rTail++
                } else {
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = nVal.toByte()
                    aTail++
                }
            }
        }

        if (newEm > 0 && newEm >= world.getBlockLightRaw(wx, wy, wz)) {
            world.setBlockLightRaw(wx, wy, wz, newEm)
            markLightChunkDirty(world, wx, wy, wz)
            ensureBfsCap(aTail)
            bfsQueue[aTail] = pack(world, wx, wy, wz)
            bfsValQueue[aTail] = newEm.toByte()
            aTail++
        }
        if (!newBlocked) {
            for (d in 0 until 6) {
                val nx = wx + DX[d]
                val ny = wy + DY[d]
                val nz = wz + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nVal = world.getBlockLightRaw(nx, ny, nz)
                if (nVal > 1) {
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = nVal.toByte()
                    aTail++
                }
            }
        }

        while (aHead < aTail) {
            val idx = aHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                if (next > world.getBlockLightRaw(nx, ny, nz)) {
                    world.setBlockLightRaw(nx, ny, nz, next)
                    markLightChunkDirty(world, nx, ny, nz)
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = next.toByte()
                    aTail++
                }
            }
        }

        for (i in 0 until rTail) {
            val p = remQueue[i]
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)
            val bid = world.getBlock(x, y, z)
            val c = if (world.darkenedLightCoords.isNotEmpty() || world.litWorklightCoords.isNotEmpty()) ContainerCoord(x, y, z) else null
            val wlLit = bid == BlockId.POWERED_WORKLIGHT && c != null && c in world.litWorklightCoords
            val isDark = c != null && c in world.darkenedLightCoords
            val em = VoxelLightProps.emissionFor(bid, furnaceLit = world.furnacesLit, worklightPowered = wlLit, darkened = isDark)
            if (em > world.getBlockLightRaw(x, y, z)) {
                world.setBlockLightRaw(x, y, z, em)
                markLightChunkDirty(world, x, y, z)
                ensureBfsCap(aTail)
                bfsQueue[aTail] = p
                bfsValQueue[aTail] = em.toByte()
                aTail++
            }
        }
        while (aHead < aTail) {
            val idx = aHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)
            if (cur <= 1) continue
            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nBid = world.getBlock(nx, ny, nz)
                if (VoxelLightProps.isLightBlocker(nBid)) continue
                val next = cur - VoxelLightProps.spreadAttenuationFor(nBid)
                if (next > world.getBlockLightRaw(nx, ny, nz)) {
                    world.setBlockLightRaw(nx, ny, nz, next)
                    markLightChunkDirty(world, nx, ny, nz)
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = next.toByte()
                    aTail++
                }
            }
        }
    }

    private fun updateSkyLightAt(world: WorldGrid, wx: Int, wy: Int, wz: Int) {
        var rHead = 0
        var rTail = 0
        var aHead = 0
        var aTail = 0

        var directSky = MAX_LIGHT
        for (cy in world.maxY downTo wy + 1) {
            val c = VoxelLightProps.skyAttenuationFor(world.getBlock(wx, cy, wz))
            if (c >= MAX_LIGHT) {
                directSky = 0
                break
            }
            directSky = (directSky - c).coerceAtLeast(0)
        }
        var colSky = directSky
        for (cy in wy downTo world.minY) {
            val bid = world.getBlock(wx, cy, wz)
            val cost = VoxelLightProps.skyAttenuationFor(bid)
            val prev = world.getSkyLightRaw(wx, cy, wz)
            val next = if (cost >= MAX_LIGHT) 0 else (colSky - cost).coerceAtLeast(0)
            colSky = next

            if (next < prev) {
                world.setSkyLightRaw(wx, cy, wz, 0)
                markLightChunkDirty(world, wx, cy, wz)
                ensureRemCap(rTail)
                remQueue[rTail] = pack(world, wx, cy, wz)
                remValQueue[rTail] = prev.toByte()
                rTail++
                if (next > 0) {
                    world.setSkyLightRaw(wx, cy, wz, next)
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, wx, cy, wz)
                    bfsValQueue[aTail] = next.toByte()
                    aTail++
                }
            } else if (next > prev) {
                world.setSkyLightRaw(wx, cy, wz, next)
                markLightChunkDirty(world, wx, cy, wz)
                ensureBfsCap(aTail)
                bfsQueue[aTail] = pack(world, wx, cy, wz)
                bfsValQueue[aTail] = next.toByte()
                aTail++
            }
            if (cost >= MAX_LIGHT && prev == 0) break
        }

        while (rHead < rTail) {
            val idx = rHead++
            val p = remQueue[idx]
            val oldVal = remValQueue[idx].toInt() and 0xFF
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nVal = world.getSkyLightRaw(nx, ny, nz)
                if (nVal == 0) continue
                val movingDownDirect = (d == 3 && oldVal == MAX_LIGHT && nVal == MAX_LIGHT)
                if (nVal < oldVal || movingDownDirect) {
                    world.setSkyLightRaw(nx, ny, nz, 0)
                    markLightChunkDirty(world, nx, ny, nz)
                    ensureRemCap(rTail)
                    remQueue[rTail] = pack(world, nx, ny, nz)
                    remValQueue[rTail] = nVal.toByte()
                    rTail++
                } else {
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = nVal.toByte()
                    aTail++
                }
            }
        }

        if (!VoxelLightProps.isLightBlocker(world.getBlock(wx, wy, wz))) {
            for (d in 0 until 6) {
                val nx = wx + DX[d]
                val ny = wy + DY[d]
                val nz = wz + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
                val nVal = world.getSkyLightRaw(nx, ny, nz)
                if (nVal > 0) {
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = nVal.toByte()
                    aTail++
                }
            }
        }

        while (aHead < aTail) {
            val idx = aHead++
            val p = bfsQueue[idx]
            val cur = bfsValQueue[idx].toInt() and 0xFF
            val x = unpackX(world, p)
            val y = unpackY(world, p)
            val z = unpackZ(world, p)
            if (cur <= 1) continue

            for (d in 0 until 6) {
                val nx = x + DX[d]
                val ny = y + DY[d]
                val nz = z + DZ[d]
                if (!world.inBounds(nx, ny, nz)) continue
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
                    ensureBfsCap(aTail)
                    bfsQueue[aTail] = pack(world, nx, ny, nz)
                    bfsValQueue[aTail] = next.toByte()
                    aTail++
                }
            }
        }
    }

    /** Normalized sky light (0..1) for a world coordinate; open sky beyond bounds returns 1.0. */
    fun sampleSkyLight(world: WorldGrid, wx: Int, wy: Int, wz: Int): Float {
        if (wy > world.maxY) return 1f
        if (wy < world.minY) return 0f
        if (!world.inBounds(wx, wy, wz)) return 1f
        return world.getSkyLightRaw(wx, wy, wz) / MAX_LIGHT.toFloat()
    }

    /** Normalized block light (0..1) for a world coordinate; out of bounds returns 0. */
    fun sampleBlockLight(world: WorldGrid, wx: Int, wy: Int, wz: Int): Float {
        if (!world.inBounds(wx, wy, wz)) return 0f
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
            if (world.inBounds(tx, ty, tz) && VoxelLightProps.isLightBlocker(world.getBlock(tx, ty, tz))) return
            skySum += sampleSkyLight(world, tx, ty, tz)
            blkSum += sampleBlockLight(world, tx, ty, tz)
            count++
        }

        add(faceX, faceY, faceZ)
        val b1Blocked = world.inBounds(faceX + ax, faceY + ay, faceZ + az) &&
            VoxelLightProps.isLightBlocker(world.getBlock(faceX + ax, faceY + ay, faceZ + az))
        val b2Blocked = world.inBounds(faceX + bx, faceY + by, faceZ + bz) &&
            VoxelLightProps.isLightBlocker(world.getBlock(faceX + bx, faceY + by, faceZ + bz))
        add(faceX + ax, faceY + ay, faceZ + az)
        add(faceX + bx, faceY + by, faceZ + bz)
        if (!(b1Blocked && b2Blocked)) {
            add(faceX + ax + bx, faceY + ay + by, faceZ + az + bz)
        }

        return if (count > 0) (skySum / count) to (blkSum / count) else 0f to 0f
    }

    private class ColumnLightScratch(cap: Int) {
        var bfsQueue = IntArray(cap)
        var remQueue = IntArray(cap)

        fun ensureCapacity(needed: Int) {
            if (needed < bfsQueue.size) return
            val next = max(bfsQueue.size * 2, needed + 4096)
            bfsQueue = bfsQueue.copyOf(next)
            remQueue = remQueue.copyOf(next)
        }
    }

    private val columnLightScratch = ThreadLocal.withInitial { ColumnLightScratch(16 * 16 * 32) }

    /** Fast column-local sky & block light pass for infinite streaming worlds (works at any signed chunk coord). */
    fun computeColumnLight(world: WorldGrid, cx: Int, cz: Int, furnaceLit: Boolean) {
        val col = world.getColumnOrNull(cx, cz) ?: return
        computeColumnLight(
            col = col,
            minY = world.minY,
            maxY = world.maxY,
            chunksY = world.chunksY,
            furnaceLit = furnaceLit,
            litWorklights = world.litWorklightCoords,
            darkenedLights = world.darkenedLightCoords,
        )
    }

    /** Thread-safe detached column lighting pass runnable on background worker threads. */
    fun computeColumnLight(
        col: StreamedColumn,
        minY: Int,
        maxY: Int,
        chunksY: Int,
        furnaceLit: Boolean,
        litWorklights: Set<ContainerCoord> = emptySet(),
        darkenedLights: Set<ContainerCoord> = emptySet(),
    ) {
        val height = (maxY - minY + 1).coerceAtLeast(1)
        for (cy in 0 until chunksY) {
            col.lights[cy].fill(0)
        }

        val scratch = columnLightScratch.get()!!
        // Local pack: lx (4b) | lz (4b) | ly (8b) = 16 bits inside column
        val cap = 16 * 16 * height
        scratch.ensureCapacity(cap)
        val bfsQ = scratch.bfsQueue
        val remQ = scratch.remQueue
        var skyTail = 0
        var blkTail = 0

        // 1. Vertical sunlight sweep & emissive block scan
        val baseWx = col.cx * 16
        val baseWz = col.cz * 16
        for (lz in 0 until 16) {
            for (lx in 0 until 16) {
                var sky = MAX_LIGHT
                for (wy in maxY downTo minY) {
                    val cy = (wy - minY) shr 4
                    val ly = (wy - minY) and 15
                    val vi = WorldGrid.voxelIndex(lx, ly, lz)
                    val id = col.voxels[cy][vi]
                    val atten = VoxelLightProps.skyAttenuationFor(id)
                    val hasLightOverride = litWorklights.isNotEmpty() || darkenedLights.isNotEmpty()
                    val c = if (hasLightOverride) ContainerCoord(baseWx + lx, wy, baseWz + lz) else null
                    val wlLit = id == BlockId.POWERED_WORKLIGHT && c != null && c in litWorklights
                    val isDark = c != null && c in darkenedLights
                    val em = VoxelLightProps.emissionFor(id, furnaceLit, worklightPowered = wlLit, darkened = isDark)
                    if (atten >= MAX_LIGHT) {
                        sky = 0
                    } else if (atten > 0) {
                        sky = (sky - atten).coerceAtLeast(0)
                    }
                    var lightByte = (sky shl 4)
                    if (em > 0) {
                        lightByte = lightByte or em
                        if (blkTail < remQ.size) {
                            remQ[blkTail++] = ((wy - minY) shl 8) or (lz shl 4) or lx
                        }
                    }
                    col.lights[cy][vi] = lightByte.toByte()
                }
            }
        }

        // Seed sky BFS only from lit cells bordering a darker non-blocking neighbor inside the column
        for (lz in 0 until 16) {
            for (lx in 0 until 16) {
                for (ry in 0 until height) {
                    val cy = ry shr 4
                    val ly = ry and 15
                    val curSky = (col.lights[cy][WorldGrid.voxelIndex(lx, ly, lz)].toInt() ushr 4) and 0x0F
                    if (curSky <= 1) continue
                    var needsSpread = false
                    for (d in 0 until 6) {
                        val nlx = lx + DX[d]
                        val nlz = lz + DZ[d]
                        val nry = ry + DY[d]
                        if (nlx !in 0..15 || nlz !in 0..15 || nry !in 0 until height) continue
                        val ncy = nry shr 4
                        val nly = nry and 15
                        val nvi = WorldGrid.voxelIndex(nlx, nly, nlz)
                        val stepCost = VoxelLightProps.spreadAttenuationFor(col.voxels[ncy][nvi])
                        if (stepCost >= MAX_LIGHT) continue
                        val existingSky = (col.lights[ncy][nvi].toInt() ushr 4) and 0x0F
                        if (curSky - stepCost > existingSky) {
                            needsSpread = true
                            break
                        }
                    }
                    if (needsSpread && skyTail < bfsQ.size) {
                        bfsQ[skyTail++] = (ry shl 8) or (lz shl 4) or lx
                    }
                }
            }
        }

        // 2. Local skylight BFS bounce (illuminates covered porches, doorways, and interiors softly)
        var skyHead = 0
        while (skyHead < skyTail) {
            val p = bfsQ[skyHead++]
            val lx = p and 0xF
            val lz = (p ushr 4) and 0xF
            val ry = p ushr 8
            val cy = ry shr 4
            val ly = ry and 15
            val curSky = (col.lights[cy][WorldGrid.voxelIndex(lx, ly, lz)].toInt() ushr 4) and 0x0F
            if (curSky <= 1) continue
            for (d in 0 until 6) {
                val nlx = lx + DX[d]
                val nlz = lz + DZ[d]
                val nry = ry + DY[d]
                if (nlx !in 0..15 || nlz !in 0..15 || nry !in 0 until height) continue
                val ncy = nry shr 4
                val nly = nry and 15
                val nvi = WorldGrid.voxelIndex(nlx, nly, nlz)
                val nid = col.voxels[ncy][nvi]
                val stepCost = VoxelLightProps.spreadAttenuationFor(nid)
                if (stepCost >= MAX_LIGHT) continue
                val nextSky = curSky - stepCost
                val raw = col.lights[ncy][nvi].toInt()
                val existingSky = (raw ushr 4) and 0x0F
                if (nextSky > existingSky) {
                    col.lights[ncy][nvi] = ((nextSky shl 4) or (raw and 0x0F)).toByte()
                    if (nextSky > 1 && skyTail < bfsQ.size) {
                        bfsQ[skyTail++] = (nry shl 8) or (nlz shl 4) or nlx
                    }
                }
            }
        }

        // 3. Local block light BFS from emissive blocks inside the column
        var blkHead = 0
        while (blkHead < blkTail) {
            val p = remQ[blkHead++]
            val lx = p and 0xF
            val lz = (p ushr 4) and 0xF
            val ry = p ushr 8
            val cy = ry shr 4
            val ly = ry and 15
            val curBlk = col.lights[cy][WorldGrid.voxelIndex(lx, ly, lz)].toInt() and 0x0F
            if (curBlk <= 1) continue
            for (d in 0 until 6) {
                val nlx = lx + DX[d]
                val nlz = lz + DZ[d]
                val nry = ry + DY[d]
                if (nlx !in 0..15 || nlz !in 0..15 || nry !in 0 until height) continue
                val ncy = nry shr 4
                val nly = nry and 15
                val nvi = WorldGrid.voxelIndex(nlx, nly, nlz)
                val nid = col.voxels[ncy][nvi]
                val stepCost = VoxelLightProps.spreadAttenuationFor(nid)
                if (stepCost >= MAX_LIGHT) continue
                val nextBlk = curBlk - stepCost
                val raw = col.lights[ncy][nvi].toInt()
                val existingBlk = raw and 0x0F
                if (nextBlk > existingBlk) {
                    col.lights[ncy][nvi] = ((raw and 0xF0) or nextBlk).toByte()
                    if (nextBlk > 1 && blkTail < remQ.size) {
                        remQ[blkTail++] = (nry shl 8) or (nlz shl 4) or nlx
                    }
                }
            }
        }

        for (cy in 0 until chunksY) col.dirty[cy] = true
    }

    /** Advances moon phase (0..7) smoothly from elapsed day time / day counter. */
    fun moonPhaseFromDayCount(dayCount: Int): Int = ((dayCount % 8) + 8) % 8
}
