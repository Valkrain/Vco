package com.example.game.render

import com.example.game.core.BlockRegistry
import com.example.game.core.WorldGrid
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Face-culled chunk mesher with baked per-vertex Ambient Occlusion and diagonal quad flipping.
 * Vertex layout (stride = 11 floats = 44 bytes):
 *   loc 0: pos (3f) | loc 1: normal (3f) | loc 2: uv (2f) | loc 3: ao (1f) | loc 4: emissive (1f) | loc 5: light (1f)
 */
object VoxelMesher {
    const val FLOATS_PER_VERTEX = 11
    const val BYTES_PER_VERTEX = FLOATS_PER_VERTEX * 4

    // Half-texel UV inset avoids atlas bleeding on GL_NEAREST sampling
    private const val UV_TILE = 1f / 16f
    private const val UV_INSET = 0.5f / 256f

    // Reusable scratch buffers to keep hot-loop GC pressure zero
    private var opaqueScratch = FloatArray(16384 * FLOATS_PER_VERTEX)
    private var transScratch = FloatArray(4096 * FLOATS_PER_VERTEX)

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

    fun buildChunkMesh(world: WorldGrid, cx: Int, cy: Int, cz: Int): ChunkMeshResult {
        val originX = WorldGrid.chunkOriginX(cx)
        val originY = WorldGrid.chunkOriginY(cy)
        val originZ = WorldGrid.chunkOriginZ(cz)
        val chunk = world.chunks[WorldGrid.chunkIndexFor(cx, cy, cz)]

        var opLen = 0
        var trLen = 0

        val aoVals = FloatArray(4)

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

                    for (face in 0..5) {
                        val n = FACE_NORMALS[face]
                        val nx = wx + n[0].toInt()
                        val ny = wy + n[1].toInt()
                        val nz = wz + n[2].toInt()
                        val neighbor = world.getBlock(nx, ny, nz)
                        val neighborOpaque = BlockRegistry.isOpaque(neighbor)
                        if (neighborOpaque) continue
                        if (isTrans && neighbor == bid) continue

                        val tile = BlockRegistry.getTileForFace(bid, face)
                        val tx = (tile % 16) * UV_TILE
                        val ty = (tile / 16) * UV_TILE
                        val corners = FACE_CORNERS[face]

                        // Compute per-vertex AO in the plane of the neighbor cell
                        for (c in 0..3) {
                            val cv = corners[c]
                            val sx = if (n[0] == 0f) (if (cv[0] == 0) -1 else 1) else 0
                            val sy = if (n[1] == 0f) (if (cv[1] == 0) -1 else 1) else 0
                            val sz = if (n[2] == 0f) (if (cv[2] == 0) -1 else 1) else 0

                            val s1: Boolean
                            val s2: Boolean
                            val cr: Boolean
                            when (face) {
                                0, 1 -> { // X face: varying Y, Z
                                    s1 = BlockRegistry.isOpaque(world.getBlock(nx, wy + sy, wz))
                                    s2 = BlockRegistry.isOpaque(world.getBlock(nx, wy, wz + sz))
                                    cr = BlockRegistry.isOpaque(world.getBlock(nx, wy + sy, wz + sz))
                                }
                                2, 3 -> { // Y face: varying X, Z
                                    s1 = BlockRegistry.isOpaque(world.getBlock(wx + sx, ny, wz))
                                    s2 = BlockRegistry.isOpaque(world.getBlock(wx, ny, wz + sz))
                                    cr = BlockRegistry.isOpaque(world.getBlock(wx + sx, ny, wz + sz))
                                }
                                else -> { // Z face: varying X, Y
                                    s1 = BlockRegistry.isOpaque(world.getBlock(wx + sx, wy, nz))
                                    s2 = BlockRegistry.isOpaque(world.getBlock(wx, wy + sy, nz))
                                    cr = BlockRegistry.isOpaque(world.getBlock(wx + sx, wy + sy, nz))
                                }
                            }
                            aoVals[c] = WorldGrid.computeAoFactor(s1, s2, cr)
                        }

                        val flip = WorldGrid.shouldFlipAoQuad(aoVals[0], aoVals[1], aoVals[2], aoVals[3])
                        val i0 = if (flip) 1 else 0
                        val i1 = if (flip) 2 else 1
                        val i2 = if (flip) 3 else 2
                        val i3 = if (flip) 3 else 0
                        val i4 = if (flip) 0 else 2
                        val i5 = if (flip) 1 else 3

                        val indices = intArrayOf(i0, i1, i2, i3, i4, i5)
                        val light = FACE_LIGHT[face]

                        if (!isTrans) {
                            if (opLen + 6 * FLOATS_PER_VERTEX >= opaqueScratch.size) {
                                opaqueScratch = opaqueScratch.copyOf(opaqueScratch.size * 2)
                            }
                            for (vi in indices) {
                                val cv = corners[vi]
                                val uv = FACE_UV[vi]
                                opaqueScratch[opLen++] = wx + cv[0].toFloat()
                                opaqueScratch[opLen++] = wy + cv[1].toFloat()
                                opaqueScratch[opLen++] = wz + cv[2].toFloat()
                                opaqueScratch[opLen++] = n[0]
                                opaqueScratch[opLen++] = n[1]
                                opaqueScratch[opLen++] = n[2]
                                opaqueScratch[opLen++] = tx + UV_INSET + uv[0] * (UV_TILE - 2f * UV_INSET)
                                opaqueScratch[opLen++] = ty + UV_INSET + uv[1] * (UV_TILE - 2f * UV_INSET)
                                opaqueScratch[opLen++] = aoVals[vi]
                                opaqueScratch[opLen++] = def.emissive
                                opaqueScratch[opLen++] = light
                            }
                        } else {
                            if (trLen + 6 * FLOATS_PER_VERTEX >= transScratch.size) {
                                transScratch = transScratch.copyOf(transScratch.size * 2)
                            }
                            for (vi in indices) {
                                val cv = corners[vi]
                                val uv = FACE_UV[vi]
                                transScratch[trLen++] = wx + cv[0].toFloat()
                                transScratch[trLen++] = wy + cv[1].toFloat()
                                transScratch[trLen++] = wz + cv[2].toFloat()
                                transScratch[trLen++] = n[0]
                                transScratch[trLen++] = n[1]
                                transScratch[trLen++] = n[2]
                                transScratch[trLen++] = tx + UV_INSET + uv[0] * (UV_TILE - 2f * UV_INSET)
                                transScratch[trLen++] = ty + UV_INSET + uv[1] * (UV_TILE - 2f * UV_INSET)
                                transScratch[trLen++] = aoVals[vi]
                                transScratch[trLen++] = def.emissive
                                transScratch[trLen++] = light
                            }
                        }
                    }
                }
            }
        }

        val opBuf = if (opLen > 0) toDirectBuffer(opaqueScratch, opLen) else null
        val trBuf = if (trLen > 0) toDirectBuffer(transScratch, trLen) else null
        return ChunkMeshResult(
            opaqueBuffer = opBuf,
            opaqueVertexCount = opLen / FLOATS_PER_VERTEX,
            transBuffer = trBuf,
            transVertexCount = trLen / FLOATS_PER_VERTEX,
        )
    }

    private fun toDirectBuffer(data: FloatArray, count: Int): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(data, 0, count)
        fb.position(0)
        return fb
    }
}
