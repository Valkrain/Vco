package com.example.game.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Local 3D voxel buffer representing one biome island during procedural assembly.
 *
 * Local coordinates:
 * - `lx in -footprint.halfWidth..footprint.halfWidth` (lateral axis)
 * - `ly in -footprint.depthBelow..footprint.heightAbove` (vertical axis, `0` = deck/anchor Y)
 * - `lz in 0 until footprint.depth` (`0` = near landing edge facing the player)
 *
 * Every non-air write is checked against [allowed] and clamped strictly inside [footprint].
 * On [commitToWorld], pre-existing non-air world blocks are NEVER overwritten.
 */
internal class BiomeLocalCanvas(
    val kind: BiomeKind,
    val footprint: BiomeFootprint,
    val allowed: Set<Byte>,
    val edgeX: Int,
    val edgeY: Int,
    val edgeZ: Int,
    val facingDx: Int,
    val facingDz: Int,
) {
    val halfW: Int = footprint.halfWidth
    val width: Int = footprint.width
    val depth: Int = footprint.depth
    val minLy: Int = -footprint.depthBelow
    val maxLy: Int = footprint.heightAbove
    val height: Int = footprint.totalHeight

    private val voxels = ByteArray(width * height * depth)

    fun inLocalBounds(lx: Int, ly: Int, lz: Int): Boolean =
        lx in -halfW..halfW && ly in minLy..maxLy && lz in 0 until depth

    private fun index(lx: Int, ly: Int, lz: Int): Int {
        val ix = lx + halfW
        val iy = ly - minLy
        return (iy * depth + lz) * width + ix
    }

    fun get(lx: Int, ly: Int, lz: Int): Byte {
        if (!inLocalBounds(lx, ly, lz)) return BlockId.AIR
        return voxels[index(lx, ly, lz)]
    }

    fun set(lx: Int, ly: Int, lz: Int, blockId: Byte): Boolean {
        if (!inLocalBounds(lx, ly, lz)) return false
        require(blockId in allowed) {
            "Block ${BlockRegistry.get(blockId).name} ($blockId) is not allowed in biome ${kind.displayName}"
        }
        voxels[index(lx, ly, lz)] = blockId
        return true
    }

    fun clearAbove(lx: Int, fromLy: Int, lz: Int) {
        val start = fromLy.coerceAtLeast(minLy)
        for (ly in start..maxLy) {
            set(lx, ly, lz, BlockId.AIR)
        }
    }

    fun isSolid(lx: Int, ly: Int, lz: Int): Boolean {
        val b = get(lx, ly, lz)
        return b != BlockId.AIR && b != BlockId.WATER && BlockRegistry.isSolid(b)
    }

    fun isWaterLike(lx: Int, ly: Int, lz: Int): Boolean {
        val b = get(lx, ly, lz)
        return b == BlockId.WATER || b == BlockId.KELP || b == BlockId.SEAGRASS
    }

    fun worldCoord(lx: Int, ly: Int, lz: Int): Triple<Int, Int, Int> {
        val (wx, wz) = BiomeRegistry.rotateLocalToWorldAtEdge(lx, lz, edgeX, edgeZ, facingDx, facingDz)
        return Triple(wx, edgeY + ly, wz)
    }

    fun worldPoint(lx: Int, ly: Int, lz: Int): Triple<Float, Float, Float> {
        val (wx, wy, wz) = worldCoord(lx, ly, lz)
        return Triple(wx + 0.5f, wy.toFloat(), wz + 0.5f)
    }

    /**
     * Converts a biome-local horizontal direction `(localDx, localDz)` into a canonical
     * [BlockOrientation] world facing rotated by `(facingDx, facingDz)`.
     */
    fun localDirectionToWorldFacing(localDx: Int, localDz: Int): Int {
        val (wdx, wdz) = when {
            facingDx == 0 && facingDz == -1 -> localDx to -localDz
            facingDx == 0 && facingDz == 1 -> -localDx to localDz
            facingDx == 1 && facingDz == 0 -> localDz to localDx
            else -> -localDz to -localDx
        }
        return when {
            wdz > 0 -> BlockOrientation.FACING_SOUTH
            wdx < 0 -> BlockOrientation.FACING_WEST
            wdz < 0 -> BlockOrientation.FACING_NORTH
            else -> BlockOrientation.FACING_EAST
        }
    }

    data class CommitResult(
        val placedCount: Int,
        val waterSources: List<Triple<Int, Int, Int>>,
        val growthCoords: List<Pair<Triple<Int, Int, Int>, Byte>>,
    )

    /**
     * Writes all non-air blocks into [world], defensively skipping any cell that is out of bounds,
     * is the Void Core, or is already occupied by a non-air block so existing builds/biomes are
     * never altered.
     */
    fun commitToWorld(world: WorldGrid): CommitResult {
        val waterSources = mutableListOf<Triple<Int, Int, Int>>()
        val growthCoords = mutableListOf<Pair<Triple<Int, Int, Int>, Byte>>()
        var placedCount = 0

        for (ly in minLy..maxLy) {
            for (lz in 0 until depth) {
                for (lx in -halfW..halfW) {
                    val blockId = get(lx, ly, lz)
                    if (blockId == BlockId.AIR) continue
                    val (wx, wy, wz) = worldCoord(lx, ly, lz)
                    if (!WorldGrid.inBounds(wx, wy, wz)) continue
                    if (wx == WorldGrid.CORE_X && wy == WorldGrid.CORE_Y && wz == WorldGrid.CORE_Z) continue
                    if (world.getBlock(wx, wy, wz) != BlockId.AIR) continue

                    world.setBlock(wx, wy, wz, blockId)
                    placedCount++

                    val coord = Triple(wx, wy, wz)
                    if (blockId == BlockId.WATER) {
                        waterSources.add(coord)
                    } else if (blockId == BlockId.WHEAT_0 || blockId == BlockId.WHEAT_1 ||
                        blockId == BlockId.WHEAT_2 || blockId == BlockId.WHEAT_3 ||
                        blockId == BlockId.CACTUS || blockId == BlockId.SUGAR_CANE ||
                        blockId == BlockId.BAMBOO || blockId == BlockId.KELP
                    ) {
                        growthCoords.add(coord to blockId)
                    }
                }
            }
        }
        return CommitResult(placedCount, waterSources, growthCoords)
    }
}

internal enum class IslandArchetype {
    ORGANIC_OVAL,
    CRESCENT_COVE,
    TERRACED_KNOLL,
    WIDE_ARCHIPELAGO,
}

/**
 * Procedural 2D island mask, top elevation (`0..maxHill`), and tapered underside keel depth.
 */
internal class IslandTerrainShape(
    val footprint: BiomeFootprint,
    val archetype: IslandArchetype,
    val centerX: Float,
    val centerZ: Float,
    private val mask: BooleanArray,
    private val topHeights: IntArray,
    private val bottomDepths: IntArray,
) {
    private val halfW = footprint.halfWidth
    private val width = footprint.width
    private val depth = footprint.depth

    private fun colIndex(lx: Int, lz: Int): Int = lz * width + (lx + halfW)

    fun inMask(lx: Int, lz: Int): Boolean {
        if (lx !in -halfW..halfW || lz !in 0 until depth) return false
        return mask[colIndex(lx, lz)]
    }

    fun topY(lx: Int, lz: Int): Int {
        if (!inMask(lx, lz)) return 0
        return topHeights[colIndex(lx, lz)]
    }

    fun bottomY(lx: Int, lz: Int): Int {
        if (!inMask(lx, lz)) return 0
        return bottomDepths[colIndex(lx, lz)]
    }

    fun isInterior(lx: Int, lz: Int): Boolean {
        if (!inMask(lx, lz)) return false
        return inMask(lx - 1, lz) && inMask(lx + 1, lz) && inMask(lx, lz - 1) && inMask(lx, lz + 1)
    }

    fun allMaskColumns(): List<Pair<Int, Int>> {
        val out = ArrayList<Pair<Int, Int>>(width * depth)
        for (lz in 0 until depth) {
            for (lx in -halfW..halfW) {
                if (inMask(lx, lz)) out.add(lx to lz)
            }
        }
        return out
    }
}

internal object BiomeIslandTerrain {

    fun hash2D(ix: Int, iz: Int, seed: Long): Float {
        var h = seed xor (ix.toLong() * 374761393L) xor (iz.toLong() * 668265263L)
        h = (h xor (h ushr 13)) * 1274126177L
        h = h xor (h ushr 16)
        return ((h and 0xFFFFL).toFloat() / 65535f)
    }

    fun valueNoise2D(x: Float, z: Float, seed: Long): Float {
        val ix = floor(x).toInt()
        val iz = floor(z).toInt()
        val fx = x - ix
        val fz = z - iz
        val ux = fx * fx * (3f - 2f * fx)
        val uz = fz * fz * (3f - 2f * fz)
        val n00 = hash2D(ix, iz, seed)
        val n10 = hash2D(ix + 1, iz, seed)
        val n01 = hash2D(ix, iz + 1, seed)
        val n11 = hash2D(ix + 1, iz + 1, seed)
        val nx0 = n00 + (n10 - n00) * ux
        val nx1 = n01 + (n11 - n01) * ux
        return nx0 + (nx1 - nx0) * uz
    }

    /**
     * Generates a varied organic silhouette, elevation profile (`0..maxHill`), and sculpted
     * floating-island underside keel for any [BiomeFootprint].
     */
    fun buildShape(
        footprint: BiomeFootprint,
        subTheme: BiomeSubTheme,
        seed: Long,
        rng: Random,
        flatDeck: Boolean = false,
    ): IslandTerrainShape {
        val halfW = footprint.halfWidth
        val width = footprint.width
        val depth = footprint.depth
        val mask = BooleanArray(width * depth)
        val topHeights = IntArray(width * depth)
        val bottomDepths = IntArray(width * depth)

        val archetype = if (flatDeck) {
            if (rng.nextFloat() < 0.45f) IslandArchetype.CRESCENT_COVE else IslandArchetype.ORGANIC_OVAL
        } else {
            IslandArchetype.entries[rng.nextInt(IslandArchetype.entries.size)]
        }

        val cx = (rng.nextFloat() - 0.5f) * (halfW * 0.35f)
        val cz = (depth - 1) * 0.5f + (rng.nextFloat() - 0.5f) * (depth * 0.14f)
        val rx = max(2.6f, halfW.toFloat() + 0.35f)
        val rz = max(2.6f, (depth - 1) * 0.5f + 0.35f)

        val coveSide = if (rng.nextBoolean()) 1f else -1f
        val coveX = coveSide * (halfW * 0.72f)
        val coveZ = cz + (rng.nextFloat() - 0.5f) * (depth * 0.25f)

        val hillShiftX = (rng.nextFloat() - 0.5f) * (halfW * 0.9f)
        val hillShiftZ = depth * (0.55f + rng.nextFloat() * 0.28f)
        val maxHillAllowed = min(subTheme.maxSurfaceHill, (footprint.heightAbove - 3).coerceAtLeast(0))
        val keel2X = (rng.nextFloat() - 0.5f) * (halfW * 0.9f)
        val keel2Z = depth * (0.35f + rng.nextFloat() * 0.35f)
        val noiseSeed = seed xor 0x51A7E21CL
        val keelSeed = seed xor 0x19C0FFEE3L

        for (lz in 0 until depth) {
            for (lx in -halfW..halfW) {
                val idx = lz * width + (lx + halfW)
                val nx = (lx - cx) / rx
                val nz = (lz - cz) / rz
                val radial = hypot(nx, nz)
                val edgeNoise = (valueNoise2D(lx * 0.45f + 3.1f, lz * 0.45f + 7.4f, noiseSeed) - 0.5f) * 0.34f
                val threshold = when (archetype) {
                    IslandArchetype.WIDE_ARCHIPELAGO -> 1.07f
                    IslandArchetype.CRESCENT_COVE -> 1.02f
                    else -> 0.98f
                }
                var inside = (radial + edgeNoise) <= threshold

                if (inside && archetype == IslandArchetype.CRESCENT_COVE && lz >= 2) {
                    val coveDist = hypot((lx - coveX) / 2.2f, (lz - coveZ) / 2.2f)
                    if (coveDist < 0.92f) inside = false
                }

                // Always guarantee landing pad at (0, 0..1) and flanking shoulders
                if ((lx == 0 && lz in 0..2) || (abs(lx) == 1 && lz in 0..1)) {
                    inside = true
                }
                mask[idx] = inside
                if (!inside) continue

                // Surface elevation (0..maxHillAllowed), keeping landing zone flat at 0
                val topY = if (flatDeck || maxHillAllowed <= 0 || (abs(lx) <= 1 && lz <= 2)) {
                    0
                } else {
                    val n = valueNoise2D(lx * 0.38f + 11.7f, lz * 0.38f - 4.2f, noiseSeed xor 0x777L)
                    val hillDist = hypot((lx - hillShiftX) / max(2.2f, halfW * 0.85f), (lz - hillShiftZ) / max(2.2f, depth * 0.45f))
                    val boost = when (archetype) {
                        IslandArchetype.TERRACED_KNOLL -> (1.15f - hillDist).coerceIn(0f, 1.1f)
                        else -> (0.85f - hillDist * 0.7f).coerceIn(0f, 0.85f)
                    }
                    val hVal = (n * 0.7f + boost * 0.9f) * maxHillAllowed
                    val edgeFactor = (1.05f - radial).coerceIn(0f, 1f)
                    (hVal * (0.45f + 0.55f * edgeFactor)).roundToInt().coerceIn(0, maxHillAllowed)
                }
                topHeights[idx] = topY

                // Sculpted underside keel depth (-depthBelow..-1 or 0 on razor rim)
                val primaryFalloff = (1.06f - radial * 0.96f).coerceIn(0f, 1f)
                val secondaryDist = hypot((lx - keel2X) / max(2f, halfW * 0.6f), (lz - keel2Z) / max(2f, depth * 0.4f))
                val secondaryFalloff = (1f - secondaryDist).coerceIn(0f, 1f) * 0.65f
                val kNoise = valueNoise2D(lx * 0.55f - 2.3f, lz * 0.55f + 9.1f, keelSeed)
                val combined = (max(primaryFalloff, secondaryFalloff) * 0.78f + kNoise * 0.34f).coerceIn(0f, 1.05f)
                val rawDepth = (combined * footprint.depthBelow).roundToInt().coerceIn(0, footprint.depthBelow)
                // Landing edge (lx == 0, lz == 0..1) gets at least 1 support block underneath
                val minRequired = if (abs(lx) <= 1 && lz <= 1) 1 else 0
                bottomDepths[idx] = -max(rawDepth, minRequired)
            }
        }

        // Guarantee at least one deep keel tip at center so island has dramatic silhouette
        val centerLx = cx.roundToInt().coerceIn(-halfW + 1, halfW - 1)
        val centerLz = cz.roundToInt().coerceIn(2, depth - 2)
        val cIdx = centerLz * width + (centerLx + halfW)
        mask[cIdx] = true
        bottomDepths[cIdx] = -footprint.depthBelow

        return IslandTerrainShape(footprint, archetype, cx, cz, mask, topHeights, bottomDepths)
    }

    /**
     * Scatters organic 1-to-4 block ore vein clusters strictly inside allowed rock host blocks.
     */
    fun paintOreVeins(
        canvas: BiomeLocalCanvas,
        hostBlocks: Set<Byte>,
        oreSpecs: List<Triple<Byte, IntRange, IntRange>>, // (oreId, veinCountRange, blocksPerVeinRange)
        richnessBias: Float,
        rng: Random,
    ) {
        val candidates = ArrayList<Triple<Int, Int, Int>>()
        for (ly in canvas.minLy..-1) {
            for (lz in 0 until canvas.depth) {
                for (lx in -canvas.halfW..canvas.halfW) {
                    if (canvas.get(lx, ly, lz) in hostBlocks) {
                        candidates.add(Triple(lx, ly, lz))
                    }
                }
            }
        }
        if (candidates.isEmpty()) return

        val dirs = arrayOf(
            Triple(1, 0, 0), Triple(-1, 0, 0),
            Triple(0, 1, 0), Triple(0, -1, 0),
            Triple(0, 0, 1), Triple(0, 0, -1),
        )

        for ((oreId, countRange, sizeRange) in oreSpecs) {
            if (oreId !in canvas.allowed) continue
            val rawCount = rng.nextInt(countRange.first, countRange.last + 1)
            val veinCount = (rawCount * richnessBias).roundToInt().coerceAtLeast(countRange.first)
            repeat(veinCount) {
                var cur = candidates[rng.nextInt(candidates.size)]
                val veinSize = rng.nextInt(sizeRange.first, sizeRange.last + 1)
                repeat(veinSize) {
                    val (cx, cy, cz) = cur
                    if (canvas.get(cx, cy, cz) in hostBlocks) {
                        canvas.set(cx, cy, cz, oreId)
                    }
                    val (dx, dy, dz) = dirs[rng.nextInt(dirs.size)]
                    val nx = cx + dx
                    val ny = cy + dy
                    val nz = cz + dz
                    if (ny <= -1 && canvas.inLocalBounds(nx, ny, nz) && canvas.get(nx, ny, nz) in hostBlocks) {
                        cur = Triple(nx, ny, nz)
                    }
                }
            }
        }
    }

    /**
     * Guarantees ZERO gravity blocks (Sand, Red Sand, Gravel) ever sit above air or void.
     */
    fun enforceGravitySupport(canvas: BiomeLocalCanvas, supportBlock: Byte) {
        require(!BlockRegistry.get(supportBlock).gravity && BlockRegistry.isSolid(supportBlock))
        for (pass in 0 until 2) {
            for (ly in canvas.minLy..canvas.maxLy) {
                for (lz in 0 until canvas.depth) {
                    for (lx in -canvas.halfW..canvas.halfW) {
                        val b = canvas.get(lx, ly, lz)
                        if (b == BlockId.AIR || !BlockRegistry.get(b).gravity) continue
                        val belowSolid = ly > canvas.minLy && canvas.isSolid(lx, ly - 1, lz)
                        if (!belowSolid) {
                            if (ly > canvas.minLy && canvas.get(lx, ly - 1, lz) == BlockId.AIR) {
                                canvas.set(lx, ly - 1, lz, supportBlock)
                            } else {
                                canvas.set(lx, ly, lz, supportBlock)
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Guarantees every [BlockId.WATER] cell is safely bounded underneath and on all 4 cardinal
     * sides by solid blocks or aquatic neighbors so water NEVER spills into the void.
     */
    fun sealWaterPools(canvas: BiomeLocalCanvas, rimBlock: Byte, floorBlock: Byte) {
        val dirs = arrayOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        for (pass in 0 until 5) {
            var changed = false
            for (ly in canvas.minLy..canvas.maxLy) {
                for (lz in 0 until canvas.depth) {
                    for (lx in -canvas.halfW..canvas.halfW) {
                        if (canvas.get(lx, ly, lz) != BlockId.WATER) continue

                        // 1. Floor containment
                        val belowOk = ly > canvas.minLy &&
                            (canvas.isSolid(lx, ly - 1, lz) || canvas.isWaterLike(lx, ly - 1, lz))
                        if (!belowOk) {
                            if (ly > canvas.minLy && canvas.get(lx, ly - 1, lz) == BlockId.AIR) {
                                canvas.set(lx, ly - 1, lz, floorBlock)
                                changed = true
                            } else {
                                canvas.set(lx, ly, lz, BlockId.AIR)
                                changed = true
                                continue
                            }
                        }

                        // 2. Cardinal wall containment
                        var leakingOutOfBounds = false
                        for ((dx, dz) in dirs) {
                            val nx = lx + dx
                            val nz = lz + dz
                            if (!canvas.inLocalBounds(nx, ly, nz)) {
                                leakingOutOfBounds = true
                                break
                            }
                            val nb = canvas.get(nx, ly, nz)
                            val containsWater = nb == BlockId.WATER || nb == BlockId.KELP ||
                                nb == BlockId.SEAGRASS || (nb != BlockId.AIR && BlockRegistry.isSolid(nb))
                            if (!containsWater) {
                                canvas.set(nx, ly, nz, rimBlock)
                                if (ly > canvas.minLy && canvas.get(nx, ly - 1, nz) == BlockId.AIR) {
                                    canvas.set(nx, ly - 1, nz, floorBlock)
                                }
                                changed = true
                            }
                        }
                        if (leakingOutOfBounds) {
                            canvas.set(lx, ly, lz, BlockId.AIR)
                            changed = true
                        }
                    }
                }
            }
            if (!changed) break
        }
    }

    /** Broadleaf tree (Oak, Birch, Cherry) with variable trunk height (3..5) and organic canopy. */
    fun placeBroadleafTree(
        canvas: BiomeLocalCanvas,
        tx: Int,
        baseY: Int,
        tz: Int,
        logId: Byte,
        leavesId: Byte,
        rng: Random,
    ): Boolean {
        val availableHeadroom = canvas.maxLy - baseY
        if (availableHeadroom < 4) return false
        val trunkH = rng.nextInt(3, min(5, availableHeadroom - 1) + 1)
        val topY = baseY + trunkH

        for (y in baseY..topY) {
            canvas.set(tx, y, tz, logId)
        }
        val canopyBottom = topY - 1
        val canopyTop = min(canvas.maxLy, topY + 1)
        val wideRadius = if (rng.nextFloat() < 0.7f) 2 else 1

        for (ly in canopyBottom..canopyTop) {
            val isTop = ly == canopyTop
            val r = if (isTop) 1 else wideRadius
            for (dx in -r..r) {
                for (dz in -r..r) {
                    if (dx == 0 && dz == 0 && ly <= topY) continue
                    val dist = abs(dx) + abs(dz)
                    val dropCorner = (!isTop && abs(dx) == r && abs(dz) == r && rng.nextFloat() < 0.65f)
                    val include = if (isTop) dist <= 1 else (dist <= r + 1 && !dropCorner)
                    if (include && canvas.get(tx + dx, ly, tz + dz) == BlockId.AIR) {
                        canvas.set(tx + dx, ly, tz + dz, leavesId)
                    }
                }
            }
        }
        return true
    }

    /** Conical tiered Spruce tree with variable height (4..7) clamped to canvas headroom. */
    fun placeSpruceTree(
        canvas: BiomeLocalCanvas,
        tx: Int,
        baseY: Int,
        tz: Int,
        rng: Random,
    ): Boolean {
        val availableHeadroom = canvas.maxLy - baseY
        if (availableHeadroom < 4) return false
        val totalH = rng.nextInt(4, min(7, availableHeadroom) + 1)
        val trunkTop = baseY + totalH - 1

        for (y in baseY..trunkTop) {
            canvas.set(tx, y, tz, BlockId.SPRUCE_LOG)
        }
        val spireTop = min(canvas.maxLy, baseY + totalH)
        canvas.set(tx, spireTop, tz, BlockId.SPRUCE_LEAVES)

        val firstTier = baseY + 2
        for (ly in firstTier..trunkTop) {
            val distFromTop = trunkTop - ly
            val radius = when {
                distFromTop == 0 -> 1
                distFromTop <= 2 -> if (rng.nextFloat() < 0.35f) 1 else 2
                else -> 2
            }
            val maxManhattan = if (radius == 2) 3 else 1
            for (dx in -radius..radius) {
                for (dz in -radius..radius) {
                    if (dx == 0 && dz == 0) continue
                    if (abs(dx) + abs(dz) <= maxManhattan && canvas.get(tx + dx, ly, tz + dz) == BlockId.AIR) {
                        canvas.set(tx + dx, ly, tz + dz, BlockId.SPRUCE_LEAVES)
                    }
                }
            }
        }
        return true
    }

    /** Crooked Mangrove or Dark Oak tree with root knee + leaning trunk + wide canopy. */
    fun placeSwampTree(
        canvas: BiomeLocalCanvas,
        tx: Int,
        baseY: Int,
        tz: Int,
        logId: Byte,
        leavesId: Byte,
        rng: Random,
    ): Boolean {
        val availableHeadroom = canvas.maxLy - baseY
        if (availableHeadroom < 4) return false
        val leanDx = if (rng.nextBoolean()) (if (tx > 0) -1 else 1) else 0
        val leanDz = if (leanDx == 0) (if (tz > canvas.depth / 2) -1 else 1) else 0
        val trunkH = rng.nextInt(3, min(4, availableHeadroom - 1) + 1)

        // Root knee
        val rx = tx - leanDx
        val rz = tz - leanDz
        if (canvas.isSolid(rx, baseY - 1, rz) && canvas.get(rx, baseY, rz) == BlockId.AIR) {
            canvas.set(rx, baseY, rz, logId)
        }
        canvas.set(tx, baseY, tz, logId)
        canvas.set(tx, baseY + 1, tz, logId)

        val crownX = (tx + leanDx).coerceIn(-canvas.halfW + 1, canvas.halfW - 1)
        val crownZ = (tz + leanDz).coerceIn(1, canvas.depth - 2)
        for (step in 2..trunkH) {
            canvas.set(crownX, baseY + step, crownZ, logId)
        }
        val canopyY = baseY + trunkH
        val topCanopyY = min(canvas.maxLy, canopyY + 1)
        for (dx in -2..2) {
            for (dz in -2..2) {
                val d = abs(dx) + abs(dz)
                if (d <= 3 && !(dx == 0 && dz == 0) && canvas.get(crownX + dx, canopyY, crownZ + dz) == BlockId.AIR) {
                    canvas.set(crownX + dx, canopyY, crownZ + dz, leavesId)
                }
                if (d <= 2 && topCanopyY > canopyY && canvas.get(crownX + dx, topCanopyY, crownZ + dz) == BlockId.AIR) {
                    canvas.set(crownX + dx, topCanopyY, crownZ + dz, leavesId)
                }
            }
        }
        return true
    }

    /** Tall emergent Jungle tree (height 5..8) with broad asymmetric canopy. */
    fun placeJungleTree(
        canvas: BiomeLocalCanvas,
        tx: Int,
        baseY: Int,
        tz: Int,
        rng: Random,
    ): Boolean {
        val availableHeadroom = canvas.maxLy - baseY
        if (availableHeadroom < 5) return false
        val trunkH = rng.nextInt(4, min(7, availableHeadroom - 1) + 1)
        val trunkTop = baseY + trunkH
        for (y in baseY..trunkTop) {
            canvas.set(tx, y, tz, BlockId.JUNGLE_LOG)
        }
        val lowerY = trunkTop - 1
        val upperY = min(canvas.maxLy, trunkTop + 1)
        for (dx in -3..3) {
            for (dz in -3..3) {
                val d = abs(dx) + abs(dz)
                if (d <= 4 && !(dx == 0 && dz == 0) && canvas.get(tx + dx, lowerY, tz + dz) == BlockId.AIR) {
                    if (d <= 3 || rng.nextFloat() < 0.72f) {
                        canvas.set(tx + dx, lowerY, tz + dz, BlockId.JUNGLE_LEAVES)
                    }
                }
                if (d <= 3 && !(dx == 0 && dz == 0) && canvas.get(tx + dx, trunkTop, tz + dz) == BlockId.AIR) {
                    canvas.set(tx + dx, trunkTop, tz + dz, BlockId.JUNGLE_LEAVES)
                }
                if (d <= 2 && upperY > trunkTop && canvas.get(tx + dx, upperY, tz + dz) == BlockId.AIR) {
                    canvas.set(tx + dx, upperY, tz + dz, BlockId.JUNGLE_LEAVES)
                }
            }
        }
        return true
    }

    /**
     * Picks up to [count] safe, dry, solid walkable spawn coordinates with 2 blocks of air
     * headroom for land animals.
     */
    fun pickLandAnimalSpawns(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        count: Int,
        rng: Random,
    ): List<Triple<Float, Float, Float>> {
        if (count <= 0) return emptyList()
        val valid = ArrayList<Triple<Int, Int, Int>>()
        for (lz in 1 until canvas.depth) {
            for (lx in -canvas.halfW..canvas.halfW) {
                if (!shape.inMask(lx, lz)) continue
                // Find highest solid walkable block in this column
                for (ly in canvas.maxLy - 2 downTo 0) {
                    val floor = canvas.get(lx, ly, lz)
                    if (floor == BlockId.AIR || floor == BlockId.WATER || floor == BlockId.CACTUS) continue
                    if (!BlockRegistry.isSolid(floor) || BlockRegistry.isLeafBlock(floor)) continue
                    val head1 = canvas.get(lx, ly + 1, lz)
                    val head2 = canvas.get(lx, ly + 2, lz)
                    if (head1 == BlockId.AIR && head2 == BlockId.AIR) {
                        valid.add(Triple(lx, ly + 1, lz))
                        break
                    }
                }
            }
        }
        if (valid.isEmpty()) return emptyList()
        valid.shuffle(rng)
        val picked = ArrayList<Triple<Int, Int, Int>>(count)
        for (cand in valid) {
            if (picked.size >= count) break
            val tooClose = picked.any { abs(it.first - cand.first) + abs(it.third - cand.third) < 2 }
            if (!tooClose) picked.add(cand)
        }
        return picked.map { (lx, ly, lz) -> canvas.worldPoint(lx, ly, lz) }
    }
}
