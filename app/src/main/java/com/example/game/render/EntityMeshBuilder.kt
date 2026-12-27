package com.example.game.render

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable dynamic vertex emitter for articulated voxel models (player, bosses, loot cubes, particles, clouds, tools).
 * Uses identical 13-float vertex layout as VoxelMesher so the same world shader renders everything seamlessly.
 */
class DynamicVoxelBatch(maxVertices: Int = 6000) {
    private val data = FloatArray(maxVertices * VoxelMesher.FLOATS_PER_VERTEX)
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var floatCount = 0

    var curSkyLight: Float = 1f
        private set
    var curBlockLight: Float = 0f
        private set

    val vertexCount: Int get() = floatCount / VoxelMesher.FLOATS_PER_VERTEX

    fun setLight(sky: Float, block: Float) {
        curSkyLight = sky.coerceIn(0f, 1f)
        curBlockLight = block.coerceIn(0f, 1f)
    }

    fun reset() {
        floatCount = 0
        curSkyLight = 1f
        curBlockLight = 0f
    }

    fun upload(): FloatBuffer {
        buffer.clear()
        buffer.put(data, 0, floatCount)
        buffer.flip()
        return buffer
    }

    fun addBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        topTile: Int, sideTile: Int, bottomTile: Int,
        emissive: Float = 0f,
        lightScale: Float = 1f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        addBoxMinMax(
            cx - hx, cy - hy, cz - hz,
            cx + hx, cy + hy, cz + hz,
            topTile, sideTile, bottomTile,
            emissive, lightScale,
        )
    }

    fun addBoxMinMax(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        topTile: Int, sideTile: Int, bottomTile: Int,
        emissive: Float = 0f,
        lightScale: Float = 1f,
    ) {
        addBoxFacesMinMax(
            x0, y0, z0, x1, y1, z1,
            topTile, bottomTile, sideTile, sideTile, sideTile, sideTile,
            emissive, lightScale,
        )
    }

    /** Emits an axis-aligned box with distinct tile IDs for every face (e.g., Workbench, Furnace, Chest, Carved Pumpkin). */
    fun addBoxFaces(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        topTile: Int, bottomTile: Int,
        leftTile: Int, rightTile: Int,
        frontTile: Int, backTile: Int,
        emissive: Float = 0f,
        lightScale: Float = 1f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        addBoxFacesMinMax(
            cx - hx, cy - hy, cz - hz,
            cx + hx, cy + hy, cz + hz,
            topTile, bottomTile, leftTile, rightTile, frontTile, backTile,
            emissive, lightScale,
        )
    }

    fun addBoxFacesMinMax(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        topTile: Int, bottomTile: Int,
        leftTile: Int, rightTile: Int,
        frontTile: Int, backTile: Int,
        emissive: Float = 0f,
        lightScale: Float = 1f,
    ) {
        if (floatCount + 36 * VoxelMesher.FLOATS_PER_VERTEX > data.size) return
        // +X (right)
        emitQuad(
            x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1,
            1f, 0f, 0f, rightTile, emissive, 0.92f * lightScale,
        )
        // -X (left)
        emitQuad(
            x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
            -1f, 0f, 0f, leftTile, emissive, 0.86f * lightScale,
        )
        // +Y (top)
        emitQuad(
            x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
            0f, 1f, 0f, topTile, emissive, 1.0f * lightScale,
        )
        // -Y (bottom)
        emitQuad(
            x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1,
            0f, -1f, 0f, bottomTile, emissive, 0.72f * lightScale,
        )
        // +Z (front toward viewer in local viewmodel space)
        emitQuad(
            x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
            0f, 0f, 1f, frontTile, emissive, 0.90f * lightScale,
        )
        // -Z (back)
        emitQuad(
            x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
            0f, 0f, -1f, backTile, emissive, 0.84f * lightScale,
        )
    }

    /**
     * Emits a box centered at (cx, cy, cz) rotated locally by Z -> X -> Y Euler angles (degrees).
     * Transforms both corner positions and face normals so cel-shaded lighting stays crisp.
     */
    fun addTransformedBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        rotXDeg: Float, rotYDeg: Float, rotZDeg: Float,
        tile: Int,
        emissive: Float = 0f,
        lightScale: Float = 1f,
        topTile: Int = tile,
        bottomTile: Int = tile,
        frontTile: Int = tile,
        backTile: Int = tile,
    ) {
        if (floatCount + 36 * VoxelMesher.FLOATS_PER_VERTEX > data.size) return
        val rad = (PI / 180.0).toFloat()
        val rx = rotXDeg * rad
        val ry = rotYDeg * rad
        val rz = rotZDeg * rad
        val cosX = cos(rx); val sinX = sin(rx)
        val cosY = cos(ry); val sinY = sin(ry)
        val cosZ = cos(rz); val sinZ = sin(rz)

        fun rot(vx: Float, vy: Float, vz: Float): Triple<Float, Float, Float> {
            // Rotate Z
            val x1 = vx * cosZ - vy * sinZ
            val y1 = vx * sinZ + vy * cosZ
            val z1 = vz
            // Rotate X
            val x2 = x1
            val y2 = y1 * cosX - z1 * sinX
            val z2 = y1 * sinX + z1 * cosX
            // Rotate Y
            val x3 = x2 * cosY + z2 * sinY
            val y3 = y2
            val z3 = -x2 * sinY + z2 * cosY
            return Triple(x3, y3, z3)
        }

        fun face(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            px: Float, py: Float, pz: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float,
            tId: Int, l: Float,
        ) {
            val a = rot(ax, ay, az)
            val b = rot(bx, by, bz)
            val p = rot(px, py, pz)
            val d = rot(dx, dy, dz)
            val n = rot(nx, ny, nz)
            emitQuad(
                cx + a.first, cy + a.second, cz + a.third,
                cx + b.first, cy + b.second, cz + b.third,
                cx + p.first, cy + p.second, cz + p.third,
                cx + d.first, cy + d.second, cz + d.third,
                n.first, n.second, n.third,
                tId, emissive, l * lightScale,
            )
        }

        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        face(hx, -hy, hz, hx, -hy, -hz, hx, hy, -hz, hx, hy, hz, 1f, 0f, 0f, tile, 0.92f)
        face(-hx, -hy, -hz, -hx, -hy, hz, -hx, hy, hz, -hx, hy, -hz, -1f, 0f, 0f, tile, 0.86f)
        face(-hx, hy, hz, hx, hy, hz, hx, hy, -hz, -hx, hy, -hz, 0f, 1f, 0f, topTile, 1.0f)
        face(-hx, -hy, -hz, hx, -hy, -hz, hx, -hy, hz, -hx, -hy, hz, 0f, -1f, 0f, bottomTile, 0.72f)
        face(-hx, -hy, hz, hx, -hy, hz, hx, hy, hz, -hx, hy, hz, 0f, 0f, 1f, frontTile, 0.90f)
        face(hx, -hy, -hz, -hx, -hy, -hz, -hx, hy, -hz, hx, hy, -hz, 0f, 0f, -1f, backTile, 0.84f)
    }

    private fun emitQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        nx: Float, ny: Float, nz: Float,
        tile: Int, emissive: Float, light: Float,
    ) {
        val grid = ProceduralAtlasGenerator.GRID
        val uvTile = ProceduralAtlasGenerator.UV_TILE
        val uvTileY = ProceduralAtlasGenerator.UV_TILE_Y
        val inset = ProceduralAtlasGenerator.UV_INSET
        val insetY = ProceduralAtlasGenerator.UV_INSET_Y
        val u0 = (tile % grid) * uvTile + inset
        val v0 = (tile / grid) * uvTileY + insetY
        val u1 = u0 + uvTile - 2f * inset
        val v1 = v0 + uvTileY - 2f * insetY

        putVertex(ax, ay, az, nx, ny, nz, u0, v1, emissive, light)
        putVertex(bx, by, bz, nx, ny, nz, u1, v1, emissive, light)
        putVertex(cx, cy, cz, nx, ny, nz, u1, v0, emissive, light)

        putVertex(ax, ay, az, nx, ny, nz, u0, v1, emissive, light)
        putVertex(cx, cy, cz, nx, ny, nz, u1, v0, emissive, light)
        putVertex(dx, dy, dz, nx, ny, nz, u0, v0, emissive, light)
    }

    private fun putVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        u: Float, v: Float,
        emissive: Float, light: Float,
    ) {
        val i = floatCount
        data[i] = x
        data[i + 1] = y
        data[i + 2] = z
        data[i + 3] = nx
        data[i + 4] = ny
        data[i + 5] = nz
        data[i + 6] = u
        data[i + 7] = v
        data[i + 8] = 1.0f // AO
        data[i + 9] = emissive
        data[i + 10] = light
        data[i + 11] = curSkyLight
        data[i + 12] = curBlockLight
        floatCount = i + 13
    }
}

object WireGeometry {
    fun buildUnitCubeLines(): FloatBuffer {
        val e = 0.006f
        val a = -e
        val b = 1f + e
        val verts = floatArrayOf(
            // bottom
            a, a, a, b, a, a, b, a, a, b, a, b, b, a, b, a, a, b, a, a, b, a, a, a,
            // top
            a, b, a, b, b, a, b, b, a, b, b, b, b, b, b, a, b, b, a, b, b, a, b, a,
            // verticals
            a, a, a, a, b, a, b, a, a, b, b, a, b, a, b, b, b, b, a, a, b, a, b, b,
        )
        return ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
    }

    fun buildRingVertices(segments: Int = 32): FloatBuffer {
        val verts = FloatArray(segments * 6)
        var idx = 0
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments * 2f * PI).toFloat()
            val a1 = ((i + 1).toFloat() / segments * 2f * PI).toFloat()
            verts[idx++] = cos(a0); verts[idx++] = 0f; verts[idx++] = sin(a0)
            verts[idx++] = cos(a1); verts[idx++] = 0f; verts[idx++] = sin(a1)
        }
        return ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
    }

    fun buildFullscreenTriangle(): FloatBuffer {
        val verts = floatArrayOf(
            -1f, -1f,
            3f, -1f,
            -1f, 3f,
        )
        return ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(verts); position(0)
        }
    }
}
