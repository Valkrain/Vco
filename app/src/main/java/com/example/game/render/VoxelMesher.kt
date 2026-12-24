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
        val originX = world.originX(cx)
        val originY = world.originY(cy)
        val originZ = world.originZ(cz)
        val chunk = world.getChunkBytes(cx, cy, cz) ?: return ChunkMeshResult(null, 0, null, 0)

        var opLen = 0
        var trLen = 0

        val aoVals = FloatArray(4)
        val skyVals = FloatArray(4)
        val blkVals = FloatArray(4)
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
                ensureOpaqueCapacity(opLen, 6)
                opLen = putOpaqueQuad(opLen, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, u0, vBottom, u1, vTop, emissive, light, shapeSky, shapeBlk)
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
                ensureTransCapacity(trLen, 6)
                trLen = putTransQuad(trLen, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, nx, ny, nz, u0, vBottom, u1, vTop, emissive, light, shapeSky, shapeBlk)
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
                        trLen = emitCrossQuad(wx, wy, wz, bid, def.emissive, sSky, sBlk, trLen)
                        continue
                    }
                    if (def.renderStyle == RenderStyle.CARPET) {
                        val sSky = VoxelLightEngine.sampleSkyLight(world, wx, wy, wz)
                        val sBlk = maxOf(VoxelLightEngine.sampleBlockLight(world, wx, wy, wz), selfBlockEm)
                        trLen = emitCarpet(world, wx, wy, wz, bid, def.emissive, sSky, sBlk, trLen)
                        continue
                    }
                    if (def.renderStyle != RenderStyle.CUBE) {
                        shapeSky = VoxelLightEngine.sampleSkyLight(world, wx, wy, wz)
                        shapeBlk = maxOf(VoxelLightEngine.sampleBlockLight(world, wx, wy, wz), selfBlockEm)
                        val useTransSink = isTrans || def.renderStyle == RenderStyle.WIRE
                        VoxelShapeMeshers.emitShape(world, wx, wy, wz, def, if (useTransSink) transSink else opaqueSink)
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
                                opaqueScratch[opLen++] = ty + UV_INSET_Y + uv[1] * (UV_TILE_Y - 2f * UV_INSET_Y)
                                opaqueScratch[opLen++] = aoVals[vi]
                                opaqueScratch[opLen++] = def.emissive
                                opaqueScratch[opLen++] = light
                                opaqueScratch[opLen++] = skyVals[vi]
                                opaqueScratch[opLen++] = blkVals[vi]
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
                                transScratch[trLen++] = ty + UV_INSET_Y + uv[1] * (UV_TILE_Y - 2f * UV_INSET_Y)
                                transScratch[trLen++] = aoVals[vi]
                                transScratch[trLen++] = def.emissive
                                transScratch[trLen++] = light
                                transScratch[trLen++] = skyVals[vi]
                                transScratch[trLen++] = blkVals[vi]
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

    private fun ensureOpaqueCapacity(opLen: Int, vertexCount: Int) {
        if (opLen + vertexCount * FLOATS_PER_VERTEX >= opaqueScratch.size) {
            opaqueScratch = opaqueScratch.copyOf(maxOf(opaqueScratch.size * 2, opLen + vertexCount * FLOATS_PER_VERTEX + 64))
        }
    }

    private fun ensureTransCapacity(trLen: Int, vertexCount: Int) {
        if (trLen + vertexCount * FLOATS_PER_VERTEX >= transScratch.size) {
            transScratch = transScratch.copyOf(maxOf(transScratch.size * 2, trLen + vertexCount * FLOATS_PER_VERTEX + 64))
        }
    }

    private fun emitCrossQuad(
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
        ensureTransCapacity(trLen, 24)
        val tile = BlockRegistry.getTileForFace(bid, 0)
        val tx = (tile % 16) * UV_TILE
        val ty = (tile / 16) * UV_TILE_Y
        val u0 = tx + UV_INSET
        val v0 = ty + UV_INSET_Y
        val u1 = tx + UV_TILE - UV_INSET
        val v1 = ty + UV_TILE_Y - UV_INSET_Y
        val p0 = CROSS_PAD
        val p1 = 1f - CROSS_PAD
        val y0 = wy.toFloat()
        val y1 = wy + 1f
        val d = 0.7071f

        // Two intersecting diagonal planes, emitted front and back so plants are visible from every angle
        trLen = putTransQuad(trLen, wx + p0, y0, wz + p0, wx + p1, y0, wz + p1, wx + p1, y1, wz + p1, wx + p0, y1, wz + p0, d, 0f, -d, u0, v1, u1, v0, emissive, 0.94f, skyLight, blockLight)
        trLen = putTransQuad(trLen, wx + p1, y0, wz + p1, wx + p0, y0, wz + p0, wx + p0, y1, wz + p0, wx + p1, y1, wz + p1, -d, 0f, d, u0, v1, u1, v0, emissive, 0.90f, skyLight, blockLight)
        trLen = putTransQuad(trLen, wx + p1, y0, wz + p0, wx + p0, y0, wz + p1, wx + p0, y1, wz + p1, wx + p1, y1, wz + p0, d, 0f, d, u0, v1, u1, v0, emissive, 0.94f, skyLight, blockLight)
        trLen = putTransQuad(trLen, wx + p0, y0, wz + p1, wx + p1, y0, wz + p0, wx + p1, y1, wz + p0, wx + p0, y1, wz + p1, -d, 0f, -d, u0, v1, u1, v0, emissive, 0.90f, skyLight, blockLight)
        return trLen
    }

    private fun emitCarpet(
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
        ensureTransCapacity(trLen, 36)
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

        // +Y top face
        trLen = putTransQuad(trLen, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, tu0, tv1, tu1, tv0, emissive, FACE_LIGHT[2], skyLight, blockLight)
        // -Y bottom face (cull when resting on opaque block)
        if (!BlockRegistry.isOpaque(world.getBlock(wx, wy - 1, wz))) {
            trLen = putTransQuad(trLen, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, tu0, tv1, tu1, tv0, emissive, FACE_LIGHT[3], skyLight, blockLight)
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
            trLen = putTransQuad(trLen, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[0], skyLight, blockLight)
        }
        // -X
        val nbNx = world.getBlock(wx - 1, wy, wz)
        if (!BlockRegistry.isOpaque(nbNx) && nbNx != bid) {
            trLen = putTransQuad(trLen, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[1], skyLight, blockLight)
        }
        // +Z
        val nbPz = world.getBlock(wx, wy, wz + 1)
        if (!BlockRegistry.isOpaque(nbPz) && nbPz != bid) {
            trLen = putTransQuad(trLen, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[4], skyLight, blockLight)
        }
        // -Z
        val nbNz = world.getBlock(wx, wy, wz - 1)
        if (!BlockRegistry.isOpaque(nbNz) && nbNz != bid) {
            trLen = putTransQuad(trLen, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, su0, svBottom, su1, svTop, emissive, FACE_LIGHT[5], skyLight, blockLight)
        }
        return trLen
    }

    private fun putTransQuad(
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
        len = putTransVertex(len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putTransVertex(len, x1, y1, z1, nx, ny, nz, u1, vBottom, emissive, light, skyLight, blockLight)
        len = putTransVertex(len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putTransVertex(len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putTransVertex(len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putTransVertex(len, x3, y3, z3, nx, ny, nz, u0, vTop, emissive, light, skyLight, blockLight)
        return len
    }

    private fun putOpaqueQuad(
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
        len = putOpaqueVertex(len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(len, x1, y1, z1, nx, ny, nz, u1, vBottom, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(len, x0, y0, z0, nx, ny, nz, u0, vBottom, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(len, x2, y2, z2, nx, ny, nz, u1, vTop, emissive, light, skyLight, blockLight)
        len = putOpaqueVertex(len, x3, y3, z3, nx, ny, nz, u0, vTop, emissive, light, skyLight, blockLight)
        return len
    }

    private fun putOpaqueVertex(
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
        opaqueScratch[len++] = x
        opaqueScratch[len++] = y
        opaqueScratch[len++] = z
        opaqueScratch[len++] = nx
        opaqueScratch[len++] = ny
        opaqueScratch[len++] = nz
        opaqueScratch[len++] = u
        opaqueScratch[len++] = v
        opaqueScratch[len++] = 1.0f
        opaqueScratch[len++] = emissive
        opaqueScratch[len++] = light
        opaqueScratch[len++] = skyLight
        opaqueScratch[len++] = blockLight
        return len
    }

    private fun putTransVertex(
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
        transScratch[len++] = x
        transScratch[len++] = y
        transScratch[len++] = z
        transScratch[len++] = nx
        transScratch[len++] = ny
        transScratch[len++] = nz
        transScratch[len++] = u
        transScratch[len++] = v
        transScratch[len++] = 1.0f
        transScratch[len++] = emissive
        transScratch[len++] = light
        transScratch[len++] = skyLight
        transScratch[len++] = blockLight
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
