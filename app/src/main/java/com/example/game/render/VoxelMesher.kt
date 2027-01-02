package com.example.game.render

import com.example.game.core.BlockRegistry
import com.example.game.core.RenderStyle
import com.example.game.core.VoxelLightEngine
import com.example.game.core.VoxelLightProps
import com.example.game.core.WorldGrid
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Face-culled chunk mesher with baked per-vertex Ambient Occlusion, smooth voxel sky/block light,
 * and diagonal quad flipping.
 * Vertex layout (stride = 13 floats = 52 bytes):
 *   loc 0: pos (3f) | loc 1: normal (3f) | loc 2: uv (2f) | loc 3: ao (1f) | loc 4: emissive (1f)
 *   loc 5: light (1f) | loc 6: skyLight (1f) | loc 7: blockLight (1f)
 */
object VoxelMesher {
    const val FLOATS_PER_VERTEX = 13
    const val BYTES_PER_VERTEX = FLOATS_PER_VERTEX * 4

    // 1-texel UV inset at 1024x1024 isolates mipmapped linear filtering per 64x64 tile
    private const val UV_TILE = ProceduralAtlasGenerator.UV_TILE
    private const val UV_TILE_Y = ProceduralAtlasGenerator.UV_TILE_Y
    private const val UV_INSET = ProceduralAtlasGenerator.UV_INSET
    private const val UV_INSET_Y = ProceduralAtlasGenerator.UV_INSET_Y

    // Thread-local scratch buffers so async background meshing and immediate GL meshing never race
    private class MeshScratch {
        var opaque = FloatArray(16384 * FLOATS_PER_VERTEX)
        var trans = FloatArray(4096 * FLOATS_PER_VERTEX)
        val aoVals = FloatArray(4)
        val skyVals = FloatArray(4)
        val blkVals = FloatArray(4)
        val indices = IntArray(6)

        fun ensureOpaque(opLen: Int, vertexCount: Int) {
            if (opLen + vertexCount * FLOATS_PER_VERTEX >= opaque.size) {
                opaque = opaque.copyOf(maxOf(opaque.size * 2, opLen + vertexCount * FLOATS_PER_VERTEX + 64))
            }
        }

        fun ensureTrans(trLen: Int, vertexCount: Int) {
            if (trLen + vertexCount * FLOATS_PER_VERTEX >= trans.size) {
                trans = trans.copyOf(maxOf(trans.size * 2, trLen + vertexCount * FLOATS_PER_VERTEX + 64))
            }
        }
    }

    private val threadScratch = ThreadLocal.withInitial { MeshScratch() }

    data class ChunkMeshResult(
        val opaqueBuffer: FloatBuffer?,
        val opaqueVertexCount: Int,
        val transBuffer: FloatBuffer?,
        val transVertexCount: Int,
    )

    // 6 faces: 0=+X, 1=-X, 2=+Y, 3=-Y, 4=+Z, 5=-Z
    private val FACE_NORMALS = arrayOf(
        floatArrayOf(1f, 0f, 0f),
        floatArrayOf(-1f, 0f, 0f),
        floatArrayOf(0f, 1f, 0f),
        floatArrayOf(0f, -1f, 0f),
        floatArrayOf(0f, 0f, 1f),
        floatArrayOf(0f, 0f, -1f),
    )

    private val FACE_LIGHT = floatArrayOf(0.92f, 0.86f, 1.0f, 0.72f, 0.90f, 0.84f)

    // CCW outward-facing vertex offsets for each face (4 corners per face)
    private val FACE_CORNERS = arrayOf(
        // +X (East)
        arrayOf(intArrayOf(1, 0, 1), intArrayOf(1, 0, 0), intArrayOf(1, 1, 0), intArrayOf(1, 1, 1)),
        // -X (West)
        arrayOf(intArrayOf(0, 0, 0), intArrayOf(0, 0, 1), intArrayOf(0, 1, 1), intArrayOf(0, 1, 0)),
        // +Y (Top)
        arrayOf(intArrayOf(0, 1, 1), intArrayOf(1, 1, 1), intArrayOf(1, 1, 0), intArrayOf(0, 1, 0)),
        // -Y (Bottom)
        arrayOf(intArrayOf(0, 0, 0), intArrayOf(1, 0, 0), intArrayOf(1, 0, 1), intArrayOf(0, 0, 1)),
        // +Z (South)
        arrayOf(intArrayOf(0, 0, 1), intArrayOf(1, 0, 1), intArrayOf(1, 1, 1), intArrayOf(0, 1, 1)),
        // -Z (North)
        arrayOf(intArrayOf(1, 0, 0), intArrayOf(0, 0, 0), intArrayOf(0, 1, 0), intArrayOf(1, 1, 0)),
    )

    // Corner UVs aligned upright for walls and tops
    private val FACE_UV = arrayOf(
        floatArrayOf(0f, 1f),
        floatArrayOf(1f, 1f),
        floatArrayOf(1f, 0f),
        floatArrayOf(0f, 0f),
    )

    /**
     * Only truly see-through or alpha-cutout geometry belongs in the depth-read-only translucent pass.
     * Solid-textured furniture/fixtures (chair, sofa, bed, counter, dresser, desk, bathtub, lamps)
     * keep `translucent = true` in BlockRegistry to prevent neighbor face culling, yet MUST write to
     * the depth buffer in the opaque pass so windows never render through them.
     */
    internal fun usesTranslucentPass(def: com.example.game.core.BlockDef): Boolean = when (def.renderStyle) {
        RenderStyle.WIRE -> true
        RenderStyle.RAIN_PUDDLE,
        RenderStyle.CROSS_QUAD,
        RenderStyle.CARPET,
        RenderStyle.FENCE,
        RenderStyle.WALL_PANEL,
        RenderStyle.TORCH,
        RenderStyle.CUBE -> def.translucent
        else -> false
    }

    fun buildChunkMesh(world: WorldGrid, cx: Int, cy: Int, cz: Int): ChunkMeshResult {
        val originX = world.originX(cx)
        val originY = world.originY(cy)
        val originZ = world.originZ(cz)
        val chunk = world.getChunkBytes(cx, cy, cz) ?: return ChunkMeshResult(null, 0, null, 0)

        var anyNonAir = false
        var allOpaque = true
        for (i in 0 until WorldGrid.VOXELS_PER_CHUNK) {
            val b = chunk[i]
            if (b != 0.toByte()) {
                anyNonAir = true
                if (!BlockRegistry.isOpaque(b)) {
                    allOpaque = false
                    break
                }
            } else {
                allOpaque = false
            }
        }
        if (!anyNonAir) return ChunkMeshResult(null, 0, null, 0)
        if (allOpaque && isSurroundedByOpaqueNeighbors(world, cx, cy, cz)) {
            return ChunkMeshResult(null, 0, null, 0)
        }

        val scratch = threadScratch.get()!!
        var opLen = 0
        var trLen = 0

        val aoVals = scratch.aoVals
        val skyVals = scratch.skyVals
        val blkVals = scratch.blkVals
        val indices = scratch.indices
        var shapeSky = 1f
        var shapeBlk = 0f

        val opaqueSink = object : QuadSink {
            override fun putQuad(
                x0: Float, y0: Float, z0: Float,
                x1: Float, y1: Float, z1: Float,
                x2: Float, y2: Float, z2: Float,
                x3: Float, y3: Float, z3: Float,
                nx: Float, ny: Float, nz: Float,
                u0: Float, vBottom: Float, u1: Float, vTop: Float,
                emissive: Float,
                light: Float,
            ) {
                scratch.ensureOpaque(opLen, 6)
                opLen = putOpaqueQuad(scratch, opLen, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, u0, vBottom, u1, vTop, emissive, light, shapeSky, shapeBlk)
            }
        }
        val transSink = object : QuadSink {
            override fun putQuad(
                x0: Float, y0: Float, z0: Float,
                x1: Float, y1: Float, z1: Float,
                x2: Float, y2: Float, z2: Float,
                x3: Float, y3: Float, z3: Float,
                nx: Float, ny: Float, nz: Float,
                u0: Float, vBottom: Float, u1: Float, vTop: Float,
                emissive: Float,
                light: Float,
            ) {
                scratch.ensureTrans(trLen, 6)
                trLen = putTransQuad(scratch, trLen, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, u0, vBottom, u1, vTop, emissive, light, shapeSky, shapeBlk)
            }
        }

        for (ly in 0 until WorldGrid.CHUNK_SIZE) {
            val wy = originY + ly
            for (lz in 0 until WorldGrid.CHUNK_SIZE) {
                val wz = originZ + lz
                for (lx in 0 until WorldGrid.CHUNK_SIZE) {
                    val bid = chunk[WorldGrid.voxelIndex(lx, ly, lz)]
                    if (bid == 0.toByte()) continue
                    val wx = originX + lx
                    val def = BlockRegistry.get(bid)
                    val isTrans = def.translucent
                    val selfBlockEm = VoxelLightProps.emissionFor(bid, world.furnacesLit) / VoxelLightProps.MAX_LIGHT.toFloat()

                    if (def.renderStyle == RenderStyle.CROSS_QUAD) {
                        val sSky = VoxelLightEngine.sampleSkyLight(world, wx, wy, wz)
                        val sBlk = maxOf(VoxelLightEngine.sampleBlockLight(world, wx, wy, wz), selfBlockEm)
                        trLen = emitCrossQuad(scratch, wx, wy, wz, bid, def.emissive, sSky, sBlk, trLen)
                        continue
                    }
                    if (def.renderStyle == RenderStyle.CARPET) {
                        val sSky = VoxelLightEngine.sampleSkyLight(world, wx, wy, wz)
                        val sBlk = maxOf(VoxelLightEngine.sampleBlockLight(world, wx, wy, wz), selfBlockEm)
                        trLen = emitCarpet(scratch, world, wx, wy, wz, bid, def.emissive, sSky, sBlk, trLen)
                        continue
                    }
                    if (bid == com.example.game.core.BlockId.MANHOLE_HATCH &&
                        (world.getBlockState(wx, wy, wz) and 1) != 0
                    ) {
                        shapeSky = VoxelLightEngine.sampleSkyLight(world, wx, wy, wz)
                        shapeBlk = maxOf(VoxelLightEngine.sampleBlockLight(world, wx, wy, wz), selfBlockEm)
                        VoxelShapeMeshers.emitOpenManholeHatch(wx, wy, wz, def, opaqueSink)
                        continue
                    }
                    if (def.renderStyle != RenderStyle.CUBE) {
                        shapeSky = VoxelLightEngine.sampleSkyLight(world, wx, wy, wz)
                        shapeBlk = maxOf(VoxelLightEngine.sampleBlockLight(world, wx, wy, wz), selfBlockEm)
                        val useTransSink = usesTranslucentPass(def)
                        VoxelShapeMeshers.emitShape(world, wx, wy, wz, def, if (useTransSink) transSink else opaqueSink)
                        continue
                    }

                    if (bid == com.example.game.core.BlockId.FURNACE &&
                        world.getBlockState(wx, wy, wz) in 1..3
                    ) {
                        continue
                    }
                    val cubeState = if (def.frontTile != def.sideTile) world.getBlockState(wx, wy, wz) else 0
                    for (face in 0..5) {
                        val n = FACE_NORMALS[face]
                        val nx = wx + n[0].toInt()
                        val ny = wy + n[1].toInt()
                        val nz = wz + n[2].toInt()
                        val neighbor = world.getBlock(nx, ny, nz)
                        val neighborOpaque = BlockRegistry.isOpaque(neighbor)
                        if (neighborOpaque) continue
                        if (isTrans && neighbor == bid) continue

                        val tile = BlockRegistry.getTileForFace(bid, face, cubeState)
                        val tx = (tile % 16) * UV_TILE
                        val ty = (tile / 16) * UV_TILE_Y
                        val corners = FACE_CORNERS[face]

                        // Compute per-vertex AO and smooth dual-channel light in the plane of the neighbor cell
                        for (c in 0..3) {
                            val cv = corners[c]
                            val sx = if (n[0] == 0f) (if (cv[0] == 0) -1 else 1) else 0
                            val sy = if (n[1] == 0f) (if (cv[1] == 0) -1 else 1) else 0
                            val sz = if (n[2] == 0f) (if (cv[2] == 0) -1 else 1) else 0

                            val s1: Boolean
                            val s2: Boolean
                            val cr: Boolean
                            val sl: Pair<Float, Float>
                            when (face) {
                                0, 1 -> { // X face: varying Y, Z
                                    s1 = BlockRegistry.isOpaque(world.getBlock(nx, wy + sy, wz))
                                    s2 = BlockRegistry.isOpaque(world.getBlock(nx, wy, wz + sz))
                                    cr = BlockRegistry.isOpaque(world.getBlock(nx, wy + sy, wz + sz))
                                    sl = VoxelLightEngine.smoothCornerLight(world, nx, wy, wz, 0, sy, 0, 0, 0, sz)
                                }
                                2, 3 -> { // Y face: varying X, Z
                                    s1 = BlockRegistry.isOpaque(world.getBlock(wx + sx, ny, wz))
                                    s2 = BlockRegistry.isOpaque(world.getBlock(wx, ny, wz + sz))
                                    cr = BlockRegistry.isOpaque(world.getBlock(wx + sx, ny, wz + sz))
                                    sl = VoxelLightEngine.smoothCornerLight(world, wx, ny, wz, sx, 0, 0, 0, 0, sz)
                                }
                                else -> { // Z face: varying X, Y
                                    s1 = BlockRegistry.isOpaque(world.getBlock(wx + sx, wy, nz))
                                    s2 = BlockRegistry.isOpaque(world.getBlock(wx, wy + sy, nz))
                                    cr = BlockRegistry.isOpaque(world.getBlock(wx + sx, wy + sy, nz))
                                    sl = VoxelLightEngine.smoothCornerLight(world, wx, wy, nz, sx, 0, 0, 0, sy, 0)
                                }
                            }
                            aoVals[c] = WorldGrid.computeAoFactor(s1, s2, cr)
                            skyVals[c] = sl.first
                            blkVals[c] = maxOf(sl.second, selfBlockEm)
                        }

                        val flip = WorldGrid.shouldFlipAoQuad(aoVals[0], aoVals[1], aoVals[2], aoVals[3])
                        indices[0] = if (flip) 1 else 0
                        indices[1] = if (flip) 2 else 1
                        indices[2] = if (flip) 3 else 2
                        indices[3] = if (flip) 3 else 0
                        indices[4] = if (flip) 0 else 2
                        indices[5] = if (flip) 1 else 3
                        val light = FACE_LIGHT[face]

                        if (!isTrans) {
                            scratch.ensureOpaque(opLen, 6)
                            val out = scratch.opaque
                            for (vi in indices) {
                                val cv = corners[vi]
                                val uv = FACE_UV[vi]
                                out[opLen++] = wx + cv[0].toFloat()
                                out[opLen++] = wy + cv[1].toFloat()
                                out[opLen++] = wz + cv[2].toFloat()
                                out[opLen++] = n[0]
                                out[opLen++] = n[1]
                                out[opLen++] = n[2]
                                out[opLen++] = tx + UV_INSET + uv[0] * (UV_TILE - 2f * UV_INSET)
                                out[opLen++] = ty + UV_INSET_Y + uv[1] * (UV_TILE_Y - 2f * UV_INSET_Y)
                                out[opLen++] = aoVals[vi]
                                out[opLen++] = def.emissive
                                out[opLen++] = light
                                out[opLen++] = skyVals[vi]
                                out[opLen++] = blkVals[vi]
                            }
                        } else {
                            scratch.ensureTrans(trLen, 6)
                            val out = scratch.trans
                            for (vi in indices) {
                                val cv = corners[vi]
                                val uv = FACE_UV[vi]
                                out[trLen++] = wx + cv[0].toFloat()
                                out[trLen++] = wy + cv[1].toFloat()
                                out[trLen++] = wz + cv[2].toFloat()
                                out[trLen++] = n[0]
                                out[trLen++] = n[1]
                                out[trLen++] = n[2]
                                out[trLen++] = tx + UV_INSET + uv[0] * (UV_TILE - 2f * UV_INSET)
                                out[trLen++] = ty + UV_INSET_Y + uv[1] * (UV_TILE_Y - 2f * UV_INSET_Y)
                                out[trLen++] = aoVals[vi]
                                out[trLen++] = def.emissive
                                out[trLen++] = light
                                out[trLen++] = skyVals[vi]
                                out[trLen++] = blkVals[vi]
                            }
                        }
                    }
                }
            }
        }

        val opBuf = if (opLen > 0) toDirectBuffer(scratch.opaque, opLen) else null
        val trBuf = if (trLen > 0) toDirectBuffer(scratch.trans, trLen) else null
        return ChunkMeshResult(
            opaqueBuffer = opBuf,
            opaqueVertexCount = opLen / FLOATS_PER_VERTEX,
            transBuffer = trBuf,
            transVertexCount = trLen / FLOATS_PER_VERTEX,
        )
    }

    private fun isSurroundedByOpaqueNeighbors(world: WorldGrid, cx: Int, cy: Int, cz: Int): Boolean {
        val c = WorldGrid.CHUNK_SIZE
        val nbNx = world.getChunkBytes(cx - 1, cy, cz) ?: return false
        val nbPx = world.getChunkBytes(cx + 1, cy, cz) ?: return false
        val nbNy = world.getChunkBytes(cx, cy - 1, cz) ?: return false
        val nbPy = world.getChunkBytes(cx, cy + 1, cz) ?: return false
        val nbNz = world.getChunkBytes(cx, cy, cz - 1) ?: return false
        val nbPz = world.getChunkBytes(cx, cy, cz + 1) ?: return false

        for (a in 0 until c) {
            for (b in 0 until c) {
                if (!BlockRegistry.isOpaque(nbNx[WorldGrid.voxelIndex(c - 1, a, b)])) return false
                if (!BlockRegistry.isOpaque(nbPx[WorldGrid.voxelIndex(0, a, b)])) return false
                if (!BlockRegistry.isOpaque(nbNy[WorldGrid.voxelIndex(b, c - 1, a)])) return false
                if (!BlockRegistry.isOpaque(nbPy[WorldGrid.voxelIndex(b, 0, a)])) return false
                if (!BlockRegistry.isOpaque(nbNz[WorldGrid.voxelIndex(b, a, c - 1)])) return false
                if (!BlockRegistry.isOpaque(nbPz[WorldGrid.voxelIndex(b, a, 0)])) return false
            }
        }
        return true
    }

    private const val CARPET_HEIGHT = 0.0625f
    private const val CROSS_PAD = 0.12f

    internal interface QuadSink {
        fun putQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            nx: Float, ny: Float, nz: Float,
            u0: Float, vBottom: Float, u1: Float, vTop: Float,
            emissive: Float,
            light: Float,
        )
    }

    private fun emitCrossQuad(
        scratch: MeshScratch,
        wx: Int,
        wy: Int,
        wz: Int,
        bid: Byte,
        emissive: Float,
        skyLight: Float,
        blockLight: Float,
        startLen: Int,
    ): Int {
        var trLen = startLen
        scratch.ensureTrans(trLen, 24)
        val isBushFull = bid == com.example.game.core.BlockId.FORAGE_BUSH_FULL
        val isBushBare = bid == com.example.game.core.BlockId.FORAGE_BUSH_BARE
        val isRubblePile = bid == com.example.game.core.BlockId.RUBBLE_PILE
        val useVariant = isBushFull || isBushBare || isRubblePile

        val h = if (useVariant) {
            var mix = (wx * 73856093) xor (wy * 19349663) xor (wz * 83492791)
            mix = (mix xor (mix ushr 16)) * 0x45d9f3b
            mix = (mix xor (mix ushr 16)) * 0x45d9f3b
            mix xor (mix ushr 16)
        } else 0

        val tile = when {
            isBushFull -> when (h and 3) {
                0 -> com.example.game.core.CddaTileId.FORAGE_BUSH_FULL
                1 -> com.example.game.core.CddaTileId.FORAGE_BUSH_FULL_1
                2 -> com.example.game.core.CddaTileId.FORAGE_BUSH_FULL_2
                else -> com.example.game.core.CddaTileId.FORAGE_BUSH_FULL_3
            }
            isBushBare -> when (h and 3) {
                0 -> com.example.game.core.CddaTileId.FORAGE_BUSH_BARE
                1 -> com.example.game.core.CddaTileId.FORAGE_BUSH_BARE_1
                2 -> com.example.game.core.CddaTileId.FORAGE_BUSH_BARE_2
                else -> com.example.game.core.CddaTileId.FORAGE_BUSH_BARE_3
            }
            isRubblePile -> when (h and 3) {
                0 -> com.example.game.core.CddaTileId.RUBBLE_PILE_0
                1 -> com.example.game.core.CddaTileId.RUBBLE_PILE_1
                2 -> com.example.game.core.CddaTileId.RUBBLE_PILE_2
                else -> com.example.game.core.CddaTileId.RUBBLE_PILE_3
            }
            else -> BlockRegistry.getTileForFace(bid, 0)
        }

        val tx = (tile % 16) * UV_TILE
        val ty = (tile / 16) * UV_TILE_Y
        val flipU = useVariant && ((h and 4) != 0)
        val u0 = if (flipU) tx + UV_TILE - UV_INSET else tx + UV_INSET
        val u1 = if (flipU) tx + UV_INSET else tx + UV_TILE - UV_INSET
        val v0 = ty + UV_INSET_Y
        val v1 = ty + UV_TILE_Y - UV_INSET_Y

        val y0 = wy.toFloat()
        if (!useVariant) {
            val p0 = CROSS_PAD
            val p1 = 1f - CROSS_PAD
            val y1 = wy + 1f
            val d = 0.7071f
            trLen = putTransQuad(scratch, trLen, wx + p0, y0, wz + p0, wx + p1, y0, wz + p1, wx + p1, y1, wz + p1, wx + p0, y1, wz + p0, d, 0f, -d, u0, v1, u1, v0, emissive, 0.94f, skyLight, blockLight)
            trLen = putTransQuad(scratch, trLen, wx + p1, y0, wz + p1, wx + p0, y0, wz + p0, wx + p0, y1, wz + p0, wx + p1, y1, wz + p1, -d, 0f, d, u0, v1, u1, v0, emissive, 0.90f, skyLight, blockLight)
            trLen = putTransQuad(scratch, trLen, wx + p1, y0, wz + p0, wx + p0, y0, wz + p1, wx + p0, y1, wz + p1, wx + p1, y1, wz + p0, d, 0f, d, u0, v1, u1, v0, emissive, 0.94f, skyLight, blockLight)
            trLen = putTransQuad(scratch, trLen, wx + p0, y0, wz + p1, wx + p1, y0, wz + p0, wx + p1, y1, wz + p0, wx + p0, y1, wz + p1, -d, 0f, -d, u0, v1, u1, v0, emissive, 0.90f, skyLight, blockLight)
            return trLen
        }

        // Deterministic per-cell geometry variation (yaw jitter, XZ offset, width & height scale)
        val offX = (((h ushr 3) and 15) / 15f - 0.5f) * 0.16f
        val offZ = (((h ushr 7) and 15) / 15f - 0.5f) * 0.16f
        val wNorm = ((h ushr 11) and 15) / 15f
        val hNorm = ((h ushr 15) and 15) / 15f
        val yawRad = ((((h ushr 19) and 31) / 31f - 0.5f) * 0.78f) + (Math.PI.toFloat() * 0.25f)

        val halfSpan = if (isRubblePile) 0.44f + wNorm * 0.16f else 0.46f + wNorm * 0.14f
        val height = if (isRubblePile) 0.62f + hNorm * 0.34f else 0.82f + hNorm * 0.26f
        val y1 = y0 + height

        val cx = wx + 0.5f + offX
        val cz = wz + 0.5f + offZ
        val ca = kotlin.math.cos(yawRad.toDouble()).toFloat()
        val sa = kotlin.math.sin(yawRad.toDouble()).toFloat()
        val ax = ca * halfSpan
        val az = sa * halfSpan
        val bx = -sa * halfSpan
        val bz = ca * halfSpan

        // Two intersecting rotated planes, emitted double-sided with matching perpendicular normals
        trLen = putTransQuad(scratch, trLen, cx - ax, y0, cz - az, cx + ax, y0, cz + az, cx + ax, y1, cz + az, cx - ax, y1, cz - az, sa, 0f, -ca, u0, v1, u1, v0, emissive, 0.94f, skyLight, blockLight)
        trLen = putTransQuad(scratch, trLen, cx + ax, y0, cz + az, cx - ax, y0, cz - az, cx - ax, y1, cz - az, cx + ax, y1, cz + az, -sa, 0f, ca, u0, v1, u1, v0, emissive, 0.90f, skyLight, blockLight)
        trLen = putTransQuad(scratch, trLen, cx - bx, y0, cz - bz, cx + bx, y0, cz + bz, cx + bx, y1, cz + bz, cx - bx, y1, cz - bz, ca, 0f, sa, u0, v1, u1, v0, emissive, 0.94f, skyLight, blockLight)
        trLen = putTransQuad(scratch, trLen, cx + bx, y0, cz + bz, cx - bx, y0, cz - bz, cx - bx, y1, cz - bz, cx + bx, y1, cz + bz, -ca, 0f, -sa, u0, v1, u1, v0, emissive, 0.90f, skyLight, blockLight)
        return trLen
    }

    private fun emitCarpet(
        scratch: MeshScratch,
        world: WorldGrid,
        wx: Int,
        wy: Int,
        wz: Int,
        bid: Byte,
        emissive: Float,
        skyLight: Float,
        blockLight: Float,
        startLen: Int,
    ): Int {
        var trLen = startLen
        scratch.ensureTrans(trLen, 36)
        val x0 = wx.toFloat()
        val x1 = wx + 1f
        val y0 = wy.toFloat()
        val y1 = wy + CARPET_HEIGHT
        val z0 = wz.toFloat()
        val z1 = wz + 1f

        val topTile = BlockRegistry.getTileForFace(bid, 2)
        val ttx = (topTile % 16) * UV_TILE
        val tty = (topTile / 16) * UV_TILE_Y
        val tu0 = ttx + UV_INSET
        val tv0 = tty + UV_INSET_Y
        val tu1 = ttx + UV_TILE - UV_INSET
        val tv1 = tty + UV_TILE_Y - UV_INSET_Y

        val facing = if (bid == com.example.game.core.BlockId.SUBWAY_RAIL || bid == com.example.game.core.BlockId.THIRD_RAIL) {
            com.example.game.core.BlockOrientation.facingFromState(world.getBlockState(wx, wy, wz))
        } else {
            com.example.game.core.BlockOrientation.FACING_SOUTH
        }
        val rotate90 = facing == com.example.game.core.BlockOrientation.FACING_EAST ||
            facing == com.example.game.core.BlockOrientation.FACING_WEST
        val q0u = if (rotate90) tu0 else tu0
        val q0v = if (rotate90) tv0 else tv1
        val q1u = if (rotate90) tu0 else tu1
        val q1v = if (rotate90) tv1 else tv1
        val q2u = if (rotate90) tu1 else tu1
        val q2v = if (rotate90) tv1 else tv0
        val q3u = if (rotate90) tu1 else tu0
        val q3v = if (rotate90) tv0 else tv0

        // +Y top face
        trLen = putTransVertex(scratch.trans, trLen, x0, y1, z1, 0f, 1f, 0f, q0u, q0v, emissive, FACE_LIGHT[2], skyLight, blockLight)
        trLen = putTransVertex(scratch.trans, trLen, x1, y1, z1, 0f, 1f, 0f, q1u, q1v, emissive, FACE_LIGHT[2], skyLight, blockLight)
        trLen = putTransVertex(scratch.trans, trLen, x1, y1, z0, 0f, 1f, 0f, q2u, q2v, emissive, FACE_LIGHT[2], skyLight, blockLight)
        trLen = putTransVertex(scratch.trans, trLen, x0, y1, z1, 0f, 1f, 0f, q0u, q0v, emissive, FACE_LIGHT[2], skyLight, blockLight)
        trLen = putTransVertex(scratch.trans, trLen, x1, y1, z0, 0f, 1f, 0f, q2u, q2v, emissive, FACE_LIGHT[2], skyLight, blockLight)
        trLen = putTransVertex(scratch.trans, trLen, x0, y1, z0, 0f, 1f, 0f, q3u, q3v, emissive, FACE_LIGHT[2], skyLight, blockLight)
        // -Y bottom face (cull when resting on opaque block)
        if (!BlockRegistry.isOpaque(world.getBlock(wx, wy - 1, wz))) {
            trLen = putTransVertex(scratch.trans, trLen, x0, y0, z0, 0f, -1f, 0f, q0u, q0v, emissive, FACE_LIGHT[3], skyLight, blockLight)
            trLen = putTransVertex(scratch.trans, trLen, x1, y0, z0, 0f, -1f, 0f, q1u, q1v, emissive, FACE_LIGHT[3], skyLight, blockLight)
            trLen = putTransVertex(scratch.trans, trLen, x1, y0, z1, 0f, -1f, 0f, q2u, q2v, emissive, FACE_LIGHT[3], skyLight, blockLight)
            trLen = putTransVertex(scratch.trans, trLen, x0, y0, z0, 0f, -1f, 0f, q0u, q0v, emissive, FACE_LIGHT[3], skyLight, blockLight)
            trLen = putTransVertex(scratch.trans, trLen, x1, y0, z1, 0f, -1f, 0f, q2u, q2v, emissive, FACE_LIGHT[3], skyLight, blockLight)
            trLen = putTransVertex(scratch.trans, trLen, x0, y0, z1, 0f, -1f, 0f, q3u, q3v, emissive, FACE_LIGHT[3], skyLight, blockLight)
        }

        // Crop side UV vertically to the bottom 1/16 strip so pixels stay crisp instead of squashing
        val sideTile = BlockRegistry.getTileForFace(bid, 0)
        val stx = (sideTile % 16) * UV_TILE
        val sty = (sideTile / 16) * UV_TILE_Y
        val su0 = stx + UV_INSET
        val su1 = stx + UV_TILE - UV_INSET
        val svBottom = sty + UV_TILE_Y - UV_INSET_Y
        val svTop = svBottom - (UV_TILE_Y - 2f * UV_INSET_Y) * CARPET_HEIGHT

        // +X
        val nbPx = world.getBlock(wx + 1, wy, wz)
        if (!BlockRegistry.isOpaque(nbPx) && nbPx != bid) {
            trLen = putTransQuad(scratch, trLen, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[0], skyLight, blockLight)
        }
        // -X
        val nbNx = world.getBlock(wx - 1, wy, wz)
        if (!BlockRegistry.isOpaque(nbNx) && nbNx != bid) {
            trLen = putTransQuad(scratch, trLen, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[1], skyLight, blockLight)
        }
        // +Z
        val nbPz = world.getBlock(wx, wy, wz + 1)
        if (!BlockRegistry.isOpaque(nbPz) && nbPz != bid) {
            trLen = putTransQuad(scratch, trLen, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[4], skyLight, blockLight)
        }
        // -Z
        val nbNz = world.getBlock(wx, wy, wz - 1)
        if (!BlockRegistry.isOpaque(nbNz) && nbNz != bid) {
            trLen = putTransQuad(scratch, trLen, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[5], skyLight, blockLight)
        }
        return trLen
    }

    private fun putTransQuad(
        scratch: MeshScratch,
        startLen: Int,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        u0: Float, vBottom: Float, u1: Float, vTop: Float,
        emissive: Float,
        light: Float,
        skyLight: Float,
        blockLight: Float,
    ): Int {
        var len = startLen
        len = putTransVertex(scratch.trans, len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putTransVertex(scratch.trans, len, x1, y1, z1, nx, ny, nz, u1, vBottom, emissive, light, skyLight, blockLight)
        len = putTransVertex(scratch.trans, len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putTransVertex(scratch.trans, len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putTransVertex(scratch.trans, len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putTransVertex(scratch.trans, len, x3, y3, z3, nx, ny, nz, u0, vTop, emissive, light, skyLight, blockLight)
        return len
    }

    private fun putOpaqueQuad(
        scratch: MeshScratch,
        startLen: Int,
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        u0: Float, vBottom: Float, u1: Float, vTop: Float,
        emissive: Float,
        light: Float,
        skyLight: Float,
        blockLight: Float,
    ): Int {
        var len = startLen
        len = putOpaqueVertex(scratch.opaque, len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(scratch.opaque, len, x1, y1, z1, nx, ny, nz, u1, vBottom, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(scratch.opaque, len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(scratch.opaque, len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(scratch.opaque, len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(scratch.opaque, len, x3, y3, z3, nx, ny, nz, u0, vTop, emissive, light, skyLight, blockLight)
        return len
    }

    private fun putOpaqueVertex(
        out: FloatArray,
        startLen: Int,
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        emissive: Float,
        light: Float,
        skyLight: Float,
        blockLight: Float,
    ): Int {
        var len = startLen
        out[len++] = x
        out[len++] = y
        out[len++] = z
        out[len++] = nx
        out[len++] = ny
        out[len++] = nz
        out[len++] = u
        out[len++] = v
        out[len++] = 1.0f
        out[len++] = emissive
        out[len++] = light
        out[len++] = skyLight
        out[len++] = blockLight
        return len
    }

    private fun putTransVertex(
        out: FloatArray,
        startLen: Int,
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        emissive: Float,
        light: Float,
        skyLight: Float,
        blockLight: Float,
    ): Int {
        var len = startLen
        out[len++] = x
        out[len++] = y
        out[len++] = z
        out[len++] = nx
        out[len++] = ny
        out[len++] = nz
        out[len++] = u
        out[len++] = v
        out[len++] = 1.0f
        out[len++] = emissive
        out[len++] = light
        out[len++] = skyLight
        out[len++] = blockLight
        return len
    }

    private fun toDirectBuffer(data: FloatArray, count: Int): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, count)
        fb.position(0)
        return fb
    }
}
