package com.example.game.render

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Reusable dynamic vertex emitter for articulated voxel models (player, bosses, loot cubes, particles, clouds, tools).
 * Uses identical 11-float vertex layout as VoxelMesher so the same world shader renders everything seamlessly.
 */
class DynamicVoxelBatch(maxVertices: Int = 6000) {
    private val data = FloatArray(maxVertices * VoxelMesher.FLOATS_PER_VERTEX)
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
    private var floatCount = 0

    val vertexCount: Int get() = floatCount / VoxelMesher.FLOATS_PER_VERTEX

    fun reset() {
        floatCount = 0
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
        if (floatCount + 36 * VoxelMesher.FLOATS_PER_VERTEX > data.size) return
        // +X
        emitQuad(
            x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1,
            1f, 0f, 0f, sideTile, emissive, 0.92f * lightScale,
        )
        // -X
        emitQuad(
            x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0,
            -1f, 0f, 0f, sideTile, emissive, 0.86f * lightScale,
        )
        // +Y
        emitQuad(
            x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0,
            0f, 1f, 0f, topTile, emissive, 1.0f * lightScale,
        )
        // -Y
        emitQuad(
            x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1,
            0f, -1f, 0f, bottomTile, emissive, 0.72f * lightScale,
        )
        // +Z
        emitQuad(
            x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1,
            0f, 0f, 1f, sideTile, emissive, 0.90f * lightScale,
        )
        // -Z
        emitQuad(
            x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0,
            0f, 0f, -1f, sideTile, emissive, 0.84f * lightScale,
        )
    }

    private fun emitQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        nx: Float, ny: Float, nz: Float,
        tile: Int, emissive: Float, light: Float,
    ) {
        val uvTile = 1f / 16f
        val inset = 0.5f / 256f
        val u0 = (tile % 16) * uvTile + inset
        val v0 = (tile / 16) * uvTile + inset
        val u1 = u0 + uvTile - 2f * inset
        val v1 = v0 + uvTile - 2f * inset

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
        floatCount = i + 11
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
