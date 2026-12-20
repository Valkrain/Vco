package com.example.game.render

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.game.core.BlockRegistry
import com.example.game.core.CameraMode
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid
import com.example.game.sim.GameSimulation
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ChunkGpuBuffer {
    var opaqueVbo = 0
    var opaqueCount = 0
    var transVbo = 0
    var transCount = 0
}

/**
 * Hardware-accelerated OpenGL ES 3.0 Renderer driving VoidCraft One at 60 FPS.
 * Strictly owns all GL resources and handles full EGL context-loss recovery inside onSurfaceCreated.
 */
class VoxelRenderer(private val sim: GameSimulation) : GLSurfaceView.Renderer {
    private var worldProgram = 0
    private var skyProgram = 0
    private var colorProgram = 0
    private var atlasTexId = 0

    // Uniform locations cached once per EGL context
    private var uWorldMvp = 0
    private var uWorldCamPos = 0
    private var uWorldAtlas = 0
    private var uWorldSunDir = 0
    private var uWorldSunColor = 0
    private var uWorldSkyAmbient = 0
    private var uWorldFogColor = 0
    private var uWorldFogStart = 0
    private var uWorldFogEnd = 0
    private var uWorldTint = 0
    private var uWorldAlphaCut = 0

    private var uSkyInvVp = 0
    private var uSkyZenith = 0
    private var uSkyHorizon = 0
    private var uSkySunDir = 0
    private var uSkyNight = 0
    private var uSkyTime = 0

    private var uColMvp = 0
    private var uColColor = 0

    private val chunkBuffers = Array(WorldGrid.TOTAL_CHUNKS) { ChunkGpuBuffer() }
    private val entityBatch = DynamicVoxelBatch(8192)
    private val cloudBatch = DynamicVoxelBatch(1024)
    private val viewmodelBatch = DynamicVoxelBatch(256)

    private val wireCubeBuf: FloatBuffer = WireGeometry.buildUnitCubeLines()
    private val ringBuf: FloatBuffer = WireGeometry.buildRingVertices(36)
    private val skyTriBuf: FloatBuffer = WireGeometry.buildFullscreenTriangle()
    private val crystalBeamBuf: FloatBuffer = ByteBuffer.allocateDirect(4 * 2 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    private var aspect = 16f / 9f
    private var lastFrameNs = 0L
    private var fpsAccum = 0f
    private var fpsFrames = 0
    private var framesSinceSurfaceCreated = 0

    private val atlasLock = Any()
    @Volatile
    private var prewarmedAtlas: Bitmap? = null

    /** Generates the procedural atlas bitmap off the GL thread to avoid blocking first-frame sync. */
    fun prewarmAtlas() {
        val shouldGenerate = synchronized(atlasLock) {
            prewarmedAtlas == null || prewarmedAtlas?.isRecycled == true
        }
        if (!shouldGenerate) return
        val generated = ProceduralAtlasGenerator.generate()
        synchronized(atlasLock) {
            val existing = prewarmedAtlas
            if (existing == null || existing.isRecycled) {
                prewarmedAtlas = generated
            } else {
                generated.recycle()
            }
        }
    }

    // Atmosphere scratch arrays
    private val sunDir = FloatArray(3)
    private val zenith = FloatArray(3)
    private val horizon = FloatArray(3)
    private val sunColor = FloatArray(3)
    private val skyAmbient = FloatArray(3)

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glFrontFace(GLES30.GL_CCW)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        worldProgram = VoxelShaders.compileProgram(VoxelShaders.WORLD_VERT, VoxelShaders.WORLD_FRAG, "World")
        skyProgram = VoxelShaders.compileProgram(VoxelShaders.SKY_VERT, VoxelShaders.SKY_FRAG, "Sky")
        colorProgram = VoxelShaders.compileProgram(VoxelShaders.COLOR_VERT, VoxelShaders.COLOR_FRAG, "Color")

        uWorldMvp = GLES30.glGetUniformLocation(worldProgram, "uMvp")
        uWorldCamPos = GLES30.glGetUniformLocation(worldProgram, "uCamPos")
        uWorldAtlas = GLES30.glGetUniformLocation(worldProgram, "uAtlas")
        uWorldSunDir = GLES30.glGetUniformLocation(worldProgram, "uSunDir")
        uWorldSunColor = GLES30.glGetUniformLocation(worldProgram, "uSunColor")
        uWorldSkyAmbient = GLES30.glGetUniformLocation(worldProgram, "uSkyAmbient")
        uWorldFogColor = GLES30.glGetUniformLocation(worldProgram, "uFogColor")
        uWorldFogStart = GLES30.glGetUniformLocation(worldProgram, "uFogStart")
        uWorldFogEnd = GLES30.glGetUniformLocation(worldProgram, "uFogEnd")
        uWorldTint = GLES30.glGetUniformLocation(worldProgram, "uTintColor")
        uWorldAlphaCut = GLES30.glGetUniformLocation(worldProgram, "uAlphaCutoff")

        uSkyInvVp = GLES30.glGetUniformLocation(skyProgram, "uInvViewProj")
        uSkyZenith = GLES30.glGetUniformLocation(skyProgram, "uZenithColor")
        uSkyHorizon = GLES30.glGetUniformLocation(skyProgram, "uHorizonColor")
        uSkySunDir = GLES30.glGetUniformLocation(skyProgram, "uSunDir")
        uSkyNight = GLES30.glGetUniformLocation(skyProgram, "uNightFactor")
        uSkyTime = GLES30.glGetUniformLocation(skyProgram, "uTime")

        uColMvp = GLES30.glGetUniformLocation(colorProgram, "uMvp")
        uColColor = GLES30.glGetUniformLocation(colorProgram, "uColor")

        uploadAtlas()
        // Reset chunk VBO ids on EGL context recovery and rebuild all dirty chunks
        for (cb in chunkBuffers) {
            cb.opaqueVbo = 0; cb.opaqueCount = 0
            cb.transVbo = 0; cb.transCount = 0
        }
        sim.world.markAllDirty()
        framesSinceSurfaceCreated = 0
        lastFrameNs = System.nanoTime()
    }

    private fun uploadAtlas() {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        atlasTexId = ids[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        val cached = synchronized(atlasLock) {
            val b = prewarmedAtlas
            prewarmedAtlas = null
            if (b != null && !b.isRecycled) b else null
        }
        val bmp = cached ?: ProceduralAtlasGenerator.generate()
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspect = width.toFloat() / height.coerceAtLeast(1).toFloat()
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrameNs = now

        // FPS tracker
        fpsAccum += dt
        fpsFrames++
        if (fpsAccum >= 0.5f) {
            sim.fpsCurrent = (fpsFrames / fpsAccum).toInt().coerceIn(1, 120)
            fpsAccum = 0f
            fpsFrames = 0
        }

        framesSinceSurfaceCreated++

        // Fixed-rate simulation step directly inside GL thread
        sim.step(dt)

        val nightFactor = computeAtmosphere()
        val camPos = updateCameraMatrices()

        GLES30.glClearColor(horizon[0], horizon[1], horizon[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Dynamic Sky Dome
        drawSky(nightFactor)

        // Commit the very first frame immediately so WindowManager SurfaceSyncGroup finishes well under 1000ms.
        if (framesSinceSurfaceCreated == 1) {
            return
        }

        rebuildDirtyChunks(maxPerFrame = if (framesSinceSurfaceCreated < 6) 2 else 4)

        // 2. Bind World Shader & Atlas
        GLES30.glUseProgram(worldProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLES30.glUniform1i(uWorldAtlas, 0)
        GLES30.glUniform3f(uWorldCamPos, camPos[0], camPos[1], camPos[2])
        GLES30.glUniform3f(uWorldSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform3f(uWorldSunColor, sunColor[0], sunColor[1], sunColor[2])
        GLES30.glUniform3f(uWorldSkyAmbient, skyAmbient[0], skyAmbient[1], skyAmbient[2])
        GLES30.glUniform3f(uWorldFogColor, horizon[0], horizon[1], horizon[2])
        GLES30.glUniform1f(uWorldFogStart, 22f)
        GLES30.glUniform1f(uWorldFogEnd, 58f)
        GLES30.glUniform4f(uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniform1f(uWorldAlphaCut, 0.5f)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, vpMatrix, 0)

        // 3. Drifting clouds overhead
        drawClouds()

        // 4. Opaque voxel chunks
        for (cb in chunkBuffers) {
            if (cb.opaqueVbo != 0 && cb.opaqueCount > 0) {
                drawVbo(cb.opaqueVbo, cb.opaqueCount)
            }
        }

        // 5. Dynamic entities (Void Core glow halo, loot drops, articulated boss, projectiles, particles, 3P player)
        drawDynamicEntities()

        // 6. Translucent chunk blocks (Void Glass, Solar Glass)
        GLES30.glDepthMask(false)
        GLES30.glUniform1f(uWorldAlphaCut, 0.05f)
        for (cb in chunkBuffers) {
            if (cb.transVbo != 0 && cb.transCount > 0) {
                drawVbo(cb.transVbo, cb.transCount)
            }
        }
        GLES30.glDepthMask(true)

        // 7. Wireframe target selection, mining crack overlay, shockwave rings, beacons
        drawOverlays()

        // 8. First-Person Viewmodel (clears depth buffer only)
        if (!sim.input.inTitleDiorama && sim.cameraMode == CameraMode.FIRST_PERSON) {
            drawFirstPersonViewmodel()
        }
    }

    private fun computeAtmosphere(): Float {
        // dayTime 0..1: 0.25 noon, 0.55 sunset, 0.78 midnight, 0.05 dawn
        val angle = (sim.dayTime - 0.05f) * 2f * PI.toFloat()
        sunDir[0] = cos(angle) * 0.65f
        sunDir[1] = sin(angle)
        sunDir[2] = -0.35f
        val sunElev = sunDir[1]

        val dayW = ((sunElev + 0.12f) / 0.5f).coerceIn(0f, 1f)
        val nightW = 1f - dayW
        val duskW = (1f - kotlin.math.abs(sunElev - 0.05f) / 0.28f).coerceIn(0f, 1f)

        // Zenith color blend
        zenith[0] = lerp3(0.05f, 0.23f, dayW) + duskW * 0.12f
        zenith[1] = lerp3(0.08f, 0.52f, dayW) - duskW * 0.08f
        zenith[2] = lerp3(0.18f, 0.80f, dayW) - duskW * 0.10f

        // Horizon color blend
        horizon[0] = lerp3(0.14f, 0.84f, dayW) + duskW * 0.22f
        horizon[1] = lerp3(0.19f, 0.92f, dayW) - duskW * 0.24f
        horizon[2] = lerp3(0.32f, 0.99f, dayW) - duskW * 0.35f

        sunColor[0] = lerp3(0.45f, 1.0f, dayW)
        sunColor[1] = lerp3(0.54f, 0.94f, dayW) - duskW * 0.18f
        sunColor[2] = lerp3(0.80f, 0.82f, dayW) - duskW * 0.32f

        skyAmbient[0] = lerp3(0.28f, 0.56f, dayW)
        skyAmbient[1] = lerp3(0.32f, 0.62f, dayW)
        skyAmbient[2] = lerp3(0.48f, 0.72f, dayW)

        // Dramatic arcane tint during Boss Waves
        val b = sim.bossSkyBlend
        if (b > 0.01f) {
            zenith[0] = lerp3(zenith[0], 0.17f, b * 0.85f)
            zenith[1] = lerp3(zenith[1], 0.06f, b * 0.85f)
            zenith[2] = lerp3(zenith[2], 0.24f, b * 0.85f)

            horizon[0] = lerp3(horizon[0], 0.44f, b * 0.80f)
            horizon[1] = lerp3(horizon[1], 0.14f, b * 0.80f)
            horizon[2] = lerp3(horizon[2], 0.28f, b * 0.80f)

            sunColor[0] = lerp3(sunColor[0], 1.0f, b * 0.5f)
            sunColor[1] = lerp3(sunColor[1], 0.48f, b * 0.6f)
            sunColor[2] = lerp3(sunColor[2], 0.65f, b * 0.4f)
        }

        // Deep starry End Void sky during the Ender Void Dragon finale
        val e = sim.endSkyBlend
        if (e > 0.01f) {
            zenith[0] = lerp3(zenith[0], 0.04f, e * 0.95f)
            zenith[1] = lerp3(zenith[1], 0.02f, e * 0.95f)
            zenith[2] = lerp3(zenith[2], 0.09f, e * 0.95f)
            horizon[0] = lerp3(horizon[0], 0.18f, e * 0.92f)
            horizon[1] = lerp3(horizon[1], 0.07f, e * 0.92f)
            horizon[2] = lerp3(horizon[2], 0.28f, e * 0.92f)
        }

        return maxOf(nightW, e)
    }

    private fun updateCameraMatrices(): FloatArray {
        val fovUse = if (sim.input.inTitleDiorama) 64f else sim.fov
        Matrix.perspectiveM(projMatrix, 0, fovUse, aspect, 0.1f, 110f)

        val camPos = FloatArray(3)
        if (sim.input.inTitleDiorama) {
            val ang = sim.worldTime * 0.22f
            val rad = 11.5f + sim.islandTier * 1.1f
            camPos[0] = 0.5f + sin(ang) * rad
            camPos[1] = 5.4f + sin(sim.worldTime * 0.35f) * 0.45f
            camPos[2] = -1.5f + cos(ang) * rad
            Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], 0.5f, 0.7f, -1.8f, 0f, 1f, 0f)
        } else {
            val (ex, ey, ez) = sim.getEyePosition()
            val (dx, dy, dz) = sim.getLookDirection()
            val shake = if (sim.screenShake > 0f) sin(sim.worldTime * 55f) * sim.screenShake * 0.08f else 0f

            if (sim.cameraMode == CameraMode.FIRST_PERSON) {
                camPos[0] = ex + shake
                camPos[1] = ey + sin(sim.walkBobPhase) * 0.038f * sim.walkAmount
                camPos[2] = ez
                Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], camPos[0] + dx, camPos[1] + dy, camPos[2] + dz, 0f, 1f, 0f)
            } else {
                // Smooth collision-aware 3rd person chase camera
                val desiredDist = 3.8f
                val backHit = sim.world.raycast(ex, ey, ez, -dx, -dy, -dz, desiredDist)
                val dist = if (backHit != null) (backHit.distance - 0.35f).coerceAtLeast(1.0f) else desiredDist
                camPos[0] = ex - dx * dist + shake
                camPos[1] = ey - dy * dist + 0.55f
                camPos[2] = ez - dz * dist
                Matrix.setLookAtM(viewMatrix, 0, camPos[0], camPos[1], camPos[2], ex + dx * 2f, ey + dy * 1.2f, ez + dz * 2f, 0f, 1f, 0f)
            }
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        Matrix.invertM(invVpMatrix, 0, vpMatrix, 0)
        sim.setRenderInvViewProj(invVpMatrix)
        return camPos
    }

    private fun drawSky(nightFactor: Float) {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniformMatrix4fv(uSkyInvVp, 1, false, invVpMatrix, 0)
        GLES30.glUniform3f(uSkyZenith, zenith[0], zenith[1], zenith[2])
        GLES30.glUniform3f(uSkyHorizon, horizon[0], horizon[1], horizon[2])
        GLES30.glUniform3f(uSkySunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform1f(uSkyNight, nightFactor)
        GLES30.glUniform1f(uSkyTime, sim.worldTime)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, skyTriBuf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDepthMask(true)
    }

    private fun drawClouds() {
        cloudBatch.reset()
        val drift = (sim.worldTime * 0.65f) % 64f
        val baseColors = arrayOf(
            floatArrayOf(-18f, 15.5f, -14f, 8f, 4f),
            floatArrayOf(6f, 16.5f, -20f, 10f, 5f),
            floatArrayOf(-6f, 15.2f, 10f, 9f, 4f),
            floatArrayOf(18f, 17.0f, 4f, 7f, 6f),
            floatArrayOf(-24f, 16.2f, 2f, 11f, 4f),
        )
        for (c in baseColors) {
            val x = ((c[0] + drift + 32f) % 64f) - 32f
            cloudBatch.addBox(x, c[1], c[2], c[3], 0.9f, c[4], TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, emissive = 0.28f)
        }
        drawBatch(cloudBatch)
    }

    private fun drawDynamicEntities() {
        entityBatch.reset()

        // Dropped 3D loot cubes spinning & bobbing
        for (d in sim.drops) {
            val bob = sin(sim.worldTime * 4f + d.age * 2f) * 0.08f
            val def = ItemRegistry.get(d.itemId)
            val tile = when {
                def?.placeBlockId != null && def.placeBlockId != 0.toByte() -> BlockRegistry.get(def.placeBlockId).sideTile
                d.itemId == com.example.game.core.ItemId.DIAMOND -> TileId.SWATCH_DIAMOND
                d.itemId == com.example.game.core.ItemId.EMERALD -> TileId.SWATCH_GLOW_GREEN
                d.itemId == com.example.game.core.ItemId.GOLD_INGOT || d.itemId == com.example.game.core.ItemId.GOLDEN_APPLE || d.itemId == com.example.game.core.ItemId.RELIC_DUST -> TileId.SWATCH_GOLD
                d.itemId == com.example.game.core.ItemId.VOID_SHARD || d.itemId == com.example.game.core.ItemId.AMETHYST_SHARD -> TileId.SWATCH_VOID
                d.itemId == com.example.game.core.ItemId.APPLE -> TileId.SWATCH_FIRE
                d.itemId == com.example.game.core.ItemId.IRON_INGOT -> TileId.SWATCH_IRON
                def?.bossTier ?: -1 >= 0 -> TileId.SWATCH_VOID
                else -> TileId.SWATCH_WOOD
            }
            val em = if (def?.category == com.example.game.core.ItemCategory.ORB || d.itemId >= 106) 0.55f else 0.1f
            entityBatch.addBox(d.x, d.y + bob, d.z, 0.26f, 0.26f, 0.26f, tile, tile, tile, emissive = em)
        }

        // Particles
        for (p in sim.particles) {
            val scale = (p.life / p.maxLife).coerceIn(0.2f, 1f) * p.size
            entityBatch.addBox(p.x, p.y, p.z, scale, scale, scale, p.tileId, p.tileId, p.tileId, emissive = p.emissive)
        }

        // Projectiles
        for (p in sim.projectiles) {
            entityBatch.addBox(p.x, p.y, p.z, 0.36f, 0.36f, 0.36f, p.tileId, p.tileId, p.tileId, emissive = 1.0f)
        }

        // Void Core glowing floating mini rune frame around (0,0,0)
        val pulse = 1.035f + sin(sim.worldTime * 3.5f) * 0.015f
        entityBatch.addBox(0.5f, 0.5f, 0.5f, pulse, pulse, pulse, TileId.VOID_CORE_OVERLAY, TileId.VOID_CORE_OVERLAY, TileId.VOID_CORE_OVERLAY, emissive = 1f)

        // Draw floating Trophy Crystal above the Boss Altar for each defeated boss tier
        for (i in 0..4) {
            if (sim.bossProgress[i].trophyUnlocked) {
                val ang = sim.worldTime * 1.1f + i * (2f * PI.toFloat() / 5f)
                val rx = WorldGrid.ALTAR_X + 0.5f + cos(ang) * 1.4f
                val rz = WorldGrid.ALTAR_Z + 0.5f + sin(ang) * 1.4f
                val ry = WorldGrid.ALTAR_Y + 1.55f + sin(sim.worldTime * 2.5f + i) * 0.14f
                val tTile = when (i) {
                    0 -> TileId.SWATCH_GLOW_GREEN
                    1 -> TileId.SWATCH_DIAMOND
                    2 -> TileId.SWATCH_TIDE
                    3 -> TileId.SWATCH_FIRE
                    else -> TileId.SWATCH_VOID
                }
                entityBatch.addBox(rx, ry, rz, 0.22f, 0.34f, 0.22f, tTile, tTile, tTile, emissive = 1f)
            }
        }

        drawBatch(entityBatch)

        // Articulated Passive Farm Animals
        for (animal in sim.animals) {
            drawPassiveAnimal(animal)
        }

        // Articulated Third-Person Player Rig
        if (sim.cameraMode == CameraMode.THIRD_PERSON || sim.input.inTitleDiorama) {
            drawPlayerAvatar()
        }

        // Articulated Active Boss Model
        val boss = sim.activeBoss
        if (boss != null) {
            drawBossModel(boss)
        }

        // Articulated Ender Void Dragon + Healing Void Crystals
        val dragon = sim.activeDragon
        if (dragon != null) {
            drawDragonAndCrystals(dragon)
        }
    }

    private fun drawPassiveAnimal(a: com.example.game.sim.PassiveAnimalEntityState) {
        entityBatch.reset()
        val s = a.kind.scale
        val p = a.kind.primaryTile
        val acc = a.kind.accentTile
        val leg = sin(a.animPhase) * 0.10f * s
        // Legs
        entityBatch.addBox(-0.18f * s, 0.20f * s, -0.22f * s + leg, 0.14f * s, 0.40f * s, 0.14f * s, acc, acc, acc)
        entityBatch.addBox(0.18f * s, 0.20f * s, -0.22f * s - leg, 0.14f * s, 0.40f * s, 0.14f * s, acc, acc, acc)
        entityBatch.addBox(-0.18f * s, 0.20f * s, 0.22f * s - leg, 0.14f * s, 0.40f * s, 0.14f * s, acc, acc, acc)
        entityBatch.addBox(0.18f * s, 0.20f * s, 0.22f * s + leg, 0.14f * s, 0.40f * s, 0.14f * s, acc, acc, acc)
        // Body
        entityBatch.addBox(0f, 0.52f * s, 0f, 0.52f * s, 0.44f * s, 0.72f * s, p, p, p)
        // Head
        entityBatch.addBox(0f, 0.68f * s, -0.44f * s, 0.36f * s, 0.34f * s, 0.34f * s, p, p, acc)
        // Eyes
        entityBatch.addBox(-0.09f * s, 0.72f * s, -0.62f * s, 0.06f * s, 0.06f * s, 0.04f * s, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        entityBatch.addBox(0.09f * s, 0.72f * s, -0.62f * s, 0.06f * s, 0.06f * s, 0.04f * s, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, a.x, a.y, a.z)
        Matrix.rotateM(modelMatrix, 0, -a.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, mvpMatrix, 0)
        val fl = a.hitFlash
        GLES30.glUniform4f(uWorldTint, 1f + fl * 1.4f, 1f - fl * 0.2f, 1f - fl * 0.2f, 1f)
        drawBatch(entityBatch)
        GLES30.glUniform4f(uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, vpMatrix, 0)
    }

    private fun drawDragonAndCrystals(d: com.example.game.sim.ActiveDragonState) {
        // Draw 4 glowing Void Crystals hovering above arena perimeter
        entityBatch.reset()
        for (c in d.crystals) {
            if (!c.alive) continue
            val bob = sin(sim.worldTime * 3.5f + c.x) * 0.25f
            entityBatch.addBox(c.x, c.y + bob, c.z, 0.95f, 1.35f, 0.95f, TileId.VOID_CRYSTAL, TileId.VOID_CRYSTAL, TileId.VOID_CRYSTAL, emissive = 1f)
        }
        drawBatch(entityBatch)

        // Draw Articulated Flapping Ender Void Dragon
        entityBatch.reset()
        val s = TileId.DRAGON_SCALE
        val glow = TileId.SWATCH_VOID
        val flap = sin(d.wingPhase) * 0.9f
        val tailWave = sin(sim.worldTime * 5f) * 0.35f

        // Torso
        entityBatch.addBox(0f, 0f, 0f, 1.6f, 1.3f, 3.6f, s, s, s, emissive = 0.22f)
        // Spine ridges
        entityBatch.addBox(0f, 0.85f, -0.8f, 0.32f, 0.45f, 0.5f, glow, glow, glow, emissive = 1f)
        entityBatch.addBox(0f, 0.85f, 0.2f, 0.32f, 0.45f, 0.5f, glow, glow, glow, emissive = 1f)
        entityBatch.addBox(0f, 0.85f, 1.2f, 0.32f, 0.45f, 0.5f, glow, glow, glow, emissive = 1f)
        // Neck & Head with glowing eyes
        entityBatch.addBox(0f, 0.28f, -2.5f, 0.88f, 0.82f, 1.6f, s, s, s, emissive = 0.25f)
        entityBatch.addBox(0f, 0.40f, -3.7f, 1.15f, 0.92f, 1.4f, s, s, s, emissive = 0.25f)
        entityBatch.addBox(-0.34f, 0.55f, -4.42f, 0.26f, 0.16f, 0.1f, glow, glow, glow, emissive = 1f)
        entityBatch.addBox(0.34f, 0.55f, -4.42f, 0.26f, 0.16f, 0.1f, glow, glow, glow, emissive = 1f)
        // Undulating Tail
        entityBatch.addBox(tailWave * 0.5f, -0.1f, 2.5f, 0.72f, 0.65f, 1.8f, s, s, s)
        entityBatch.addBox(tailWave, -0.15f, 4.1f, 0.46f, 0.42f, 1.6f, glow, s, s, emissive = 0.5f)
        // Huge Flapping Wings (Left + Right inner/outer segments)
        entityBatch.addBox(-2.2f, 0.4f + flap * 0.7f, -0.3f, 2.8f, 0.22f, 2.2f, s, glow, s, emissive = 0.2f)
        entityBatch.addBox(-4.4f, 0.6f + flap * 1.6f, 0.2f, 2.2f, 0.16f, 1.8f, glow, s, s, emissive = 0.4f)
        entityBatch.addBox(2.2f, 0.4f + flap * 0.7f, -0.3f, 2.8f, 0.22f, 2.2f, s, glow, s, emissive = 0.2f)
        entityBatch.addBox(4.4f, 0.6f + flap * 1.6f, 0.2f, 2.2f, 0.16f, 1.8f, glow, s, s, emissive = 0.4f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, d.x, d.y, d.z)
        Matrix.rotateM(modelMatrix, 0, -d.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, mvpMatrix, 0)
        val fl = d.hitFlash
        GLES30.glUniform4f(uWorldTint, 1f + fl * 1.5f, 1f + fl * 1.5f, 1f + fl * 1.5f, 1f)
        drawBatch(entityBatch)
        GLES30.glUniform4f(uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, vpMatrix, 0)
    }

    private fun drawPlayerAvatar() {
        entityBatch.reset()
        val helmTile = armorTile(sim.slots[36].itemId, TileId.SWATCH_HAIR)
        val chestTile = armorTile(sim.slots[37].itemId, TileId.SWATCH_TUNIC)
        val legsTile = armorTile(sim.slots[38].itemId, TileId.SWATCH_PANTS)
        val bootsTile = armorTile(sim.slots[39].itemId, TileId.SWATCH_SHADOW)
        val swing = sin(sim.walkBobPhase) * 0.18f * sim.walkAmount
        val armSwing = sin(sim.swingProgress * PI.toFloat()) * 0.55f

        // Legs
        entityBatch.addBox(-0.14f, 0.36f, swing, 0.22f, 0.72f, 0.22f, legsTile, legsTile, bootsTile)
        entityBatch.addBox(0.14f, 0.36f, -swing, 0.22f, 0.72f, 0.22f, legsTile, legsTile, bootsTile)
        // Torso
        entityBatch.addBox(0f, 1.05f, 0f, 0.48f, 0.68f, 0.26f, chestTile, chestTile, chestTile)
        // Arms
        entityBatch.addBox(-0.36f, 1.04f, -swing * 0.8f, 0.18f, 0.64f, 0.18f, chestTile, chestTile, TileId.SWATCH_SKIN)
        entityBatch.addBox(0.36f, 1.04f, swing * 0.8f - armSwing * 0.4f, 0.18f, 0.64f, 0.18f, chestTile, chestTile, TileId.SWATCH_SKIN)
        // Head
        entityBatch.addBox(0f, 1.62f, 0f, 0.44f, 0.44f, 0.44f, helmTile, TileId.SWATCH_SKIN, TileId.SWATCH_SKIN)
        // Held tool/block swatch in right hand
        val heldDef = ItemRegistry.get(sim.slots[sim.selectedHotbarIndex].itemId)
        if (heldDef != null) {
            val hTile = if (heldDef.placeBlockId != 0.toByte()) BlockRegistry.get(heldDef.placeBlockId).sideTile else TileId.SWATCH_DIAMOND
            entityBatch.addBox(0.38f, 0.88f, -0.34f - armSwing * 0.35f, 0.18f, 0.46f, 0.18f, hTile, hTile, hTile, emissive = 0.25f)
        }

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, sim.playerX, sim.playerY, sim.playerZ)
        Matrix.rotateM(modelMatrix, 0, -sim.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, mvpMatrix, 0)
        drawBatch(entityBatch)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, vpMatrix, 0)
    }

    private fun armorTile(itemId: Int, fallback: Int): Int = when {
        itemId in 250..253 -> TileId.SWATCH_IRON
        itemId in 254..257 -> TileId.SWATCH_DIAMOND
        itemId in 258..261 -> TileId.SWATCH_VOID
        else -> fallback
    }

    private fun drawBossModel(boss: com.example.game.sim.ActiveBossState) {
        entityBatch.reset()
        val p = boss.def.primaryTile
        val a = boss.def.accentTile
        val s = boss.def.scale
        val step = sin(boss.walkAnim) * 0.22f
        val slam = sin(boss.swingAnim * PI.toFloat()) * 0.48f

        // Heavy articulated legs
        entityBatch.addBox(-0.28f * s, 0.42f * s, step, 0.30f * s, 0.84f * s, 0.30f * s, p, p, a)
        entityBatch.addBox(0.28f * s, 0.42f * s, -step, 0.30f * s, 0.84f * s, 0.30f * s, p, p, a)
        // Armored Torso + glowing core chest
        entityBatch.addBox(0f, 1.18f * s, 0f, 0.92f * s, 0.86f * s, 0.56f * s, p, p, p)
        entityBatch.addBox(0f, 1.20f * s, -0.26f * s, 0.36f * s, 0.36f * s, 0.16f * s, a, a, a, emissive = 1.0f)
        // Massive Shoulders & Arms
        entityBatch.addBox(-0.68f * s, 1.16f * s - slam * 0.4f, -slam * 0.5f, 0.34f * s, 0.98f * s, 0.34f * s, a, p, a)
        entityBatch.addBox(0.68f * s, 1.16f * s - slam * 0.4f, -slam * 0.5f, 0.34f * s, 0.98f * s, 0.34f * s, a, p, a)
        // Crowned Head + Glowing Eyes
        entityBatch.addBox(0f, 1.88f * s, 0f, 0.58f * s, 0.56f * s, 0.56f * s, a, p, p)
        entityBatch.addBox(-0.14f * s, 1.92f * s, -0.29f * s, 0.12f * s, 0.08f * s, 0.06f * s, a, a, a, emissive = 1.0f)
        entityBatch.addBox(0.14f * s, 1.92f * s, -0.29f * s, 0.12f * s, 0.08f * s, 0.06f * s, a, a, a, emissive = 1.0f)
        // Floating Crown Halo Spikes
        entityBatch.addBox(0f, 2.38f * s + sin(sim.worldTime * 4f) * 0.08f, 0f, 0.72f * s, 0.12f * s, 0.72f * s, a, a, a, emissive = 0.95f)

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, boss.x, boss.y, boss.z)
        Matrix.rotateM(modelMatrix, 0, -boss.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, mvpMatrix, 0)

        val flash = boss.hitFlash
        GLES30.glUniform4f(uWorldTint, 1f + flash * 1.5f, 1f + flash * 1.5f, 1f + flash * 1.5f, 1f)
        drawBatch(entityBatch)
        GLES30.glUniform4f(uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, vpMatrix, 0)
    }

    private fun drawOverlays() {
        // Mining crack stage overlay directly over targeted block
        val hit = sim.targetHit
        if (hit != null && sim.breakProgress > 0.02f && !sim.input.inTitleDiorama) {
            val stage = (sim.breakProgress * 9.9f).toInt().coerceIn(0, 9)
            entityBatch.reset()
            entityBatch.addBox(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, 1.015f, 1.015f, 1.015f, TileId.CRACK_BASE + stage, TileId.CRACK_BASE + stage, TileId.CRACK_BASE + stage)
            GLES30.glUniform1f(uWorldAlphaCut, 0.1f)
            drawBatch(entityBatch)
            GLES30.glUniform1f(uWorldAlphaCut, 0.5f)
        }

        // Solid Color Line / Beacon Pass
        GLES30.glUseProgram(colorProgram)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        // Block target selection wireframe
        if (hit != null && !sim.input.inTitleDiorama) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, hit.x.toFloat(), hit.y.toFloat(), hit.z.toFloat())
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uColMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uColColor, 0.25f, 0.95f, 0.72f, 0.92f)
            GLES30.glLineWidth(3.0f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
        } else if (!sim.input.inTitleDiorama) {
            val bridgeTarget = sim.bridgePreviewTarget
            if (bridgeTarget != null) {
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(
                    modelMatrix,
                    0,
                    bridgeTarget.first.toFloat(),
                    bridgeTarget.second.toFloat(),
                    bridgeTarget.third.toFloat(),
                )
                Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
                GLES30.glUniformMatrix4fv(uColMvp, 1, false, mvpMatrix, 0)
                GLES30.glUniform4f(uColColor, 0.98f, 0.75f, 0.14f, 0.78f)
                GLES30.glLineWidth(2.5f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
            }
        }

        // Boss Shockwave Rings
        for (sw in sim.shockwaves) {
            val alpha = (1f - sw.radius / sw.maxRadius).coerceIn(0f, 1f)
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sw.x, sw.y, sw.z)
            Matrix.scaleM(modelMatrix, 0, sw.radius, 1f, sw.radius)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uColMvp, 1, false, mvpMatrix, 0)
            GLES30.glUniform4f(uColColor, sw.colorR, sw.colorG, sw.colorB, alpha * 0.95f)
            GLES30.glLineWidth(6.0f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, ringBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 72)
        }

        // Subtle glowing ring marking the Boss Altar pedestal beacon
        val altarPulse = 1.15f + sin(sim.worldTime * 3f) * 0.14f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, WorldGrid.ALTAR_X + 0.5f, WorldGrid.ALTAR_Y + 1.08f, WorldGrid.ALTAR_Z + 0.5f)
        Matrix.scaleM(modelMatrix, 0, altarPulse, 1f, altarPulse)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uColMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniform4f(uColColor, 0.72f, 0.54f, 1.0f, 0.78f)
        GLES30.glLineWidth(3.5f)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, ringBuf)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 72)

        // Glowing teal/violet ring marking the End Portal when unlocked
        if (sim.portalUnlocked) {
            val portalPulse = if (sim.portalActive) 2.2f + sin(sim.worldTime * 5f) * 0.25f else 2.1f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, WorldGrid.PORTAL_X + 0.5f, WorldGrid.PORTAL_Y + 1.08f, WorldGrid.PORTAL_Z + 0.5f)
            Matrix.scaleM(modelMatrix, 0, portalPulse, 1f, portalPulse)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES30.glUniformMatrix4fv(uColMvp, 1, false, mvpMatrix, 0)
            if (sim.portalActive) GLES30.glUniform4f(uColColor, 0.85f, 0.35f, 1.0f, 0.95f)
            else GLES30.glUniform4f(uColColor, 0.08f, 0.82f, 0.72f, 0.78f)
            GLES30.glLineWidth(4.5f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, ringBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 72)
        }

        // Purple healing beam tethers from surviving Void Crystals to the Ender Void Dragon
        val dragon = sim.activeDragon
        if (dragon != null) {
            crystalBeamBuf.clear()
            var lineVerts = 0
            for (c in dragon.crystals) {
                if (!c.alive) continue
                val bob = sin(sim.worldTime * 3.5f + c.x) * 0.25f
                crystalBeamBuf.put(c.x).put(c.y + bob).put(c.z)
                crystalBeamBuf.put(dragon.x).put(dragon.y).put(dragon.z)
                lineVerts += 2
            }
            if (lineVerts > 0) {
                crystalBeamBuf.flip()
                GLES30.glUniformMatrix4fv(uColMvp, 1, false, vpMatrix, 0)
                val beamPulse = 0.65f + 0.30f * sin(sim.worldTime * 7f)
                GLES30.glUniform4f(uColColor, 0.88f, 0.38f, 1.0f, beamPulse)
                GLES30.glLineWidth(4.0f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, crystalBeamBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, lineVerts)
            }
        }

        GLES30.glDisableVertexAttribArray(0)
    }

    private fun drawFirstPersonViewmodel() {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(worldProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLES30.glUniform1i(uWorldAtlas, 0)
        GLES30.glUniform4f(uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniform1f(uWorldFogStart, 50f)
        GLES30.glUniform1f(uWorldFogEnd, 100f)

        val heldSlot = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(heldSlot.itemId)
        val enchantGlow = if (heldSlot.enchant != 0) 0.55f else 0f
        viewmodelBatch.reset()
        when {
            heldDef == null -> {
                viewmodelBatch.addBox(0f, 0f, 0f, 0.24f, 0.24f, 0.58f, TileId.SWATCH_SKIN, TileId.SWATCH_SKIN, TileId.SWATCH_SKIN)
            }
            heldDef.placeBlockId != 0.toByte() -> {
                val bd = BlockRegistry.get(heldDef.placeBlockId)
                viewmodelBatch.addBox(0f, 0f, 0f, 0.42f, 0.42f, 0.42f, bd.topTile, bd.sideTile, bd.bottomTile, emissive = bd.emissive * 0.6f)
            }
            heldDef.toolType == ToolType.PICKAXE -> {
                val headTile = toolTierTile(heldDef.toolTier)
                viewmodelBatch.addBox(0f, -0.1f, 0f, 0.08f, 0.55f, 0.08f, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD)
                viewmodelBatch.addBox(0f, 0.2f, -0.05f, 0.44f, 0.11f, 0.11f, headTile, headTile, headTile, emissive = maxOf(enchantGlow, if (heldDef.toolTier == ToolTier.VOID) 0.7f else 0.1f))
            }
            heldDef.toolType == ToolType.SWORD -> {
                val bladeTile = toolTierTile(heldDef.toolTier)
                viewmodelBatch.addBox(0f, -0.2f, 0f, 0.08f, 0.25f, 0.08f, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD)
                viewmodelBatch.addBox(0f, -0.05f, 0f, 0.26f, 0.07f, 0.11f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD)
                viewmodelBatch.addBox(0f, 0.30f, 0f, 0.10f, 0.65f, 0.05f, bladeTile, bladeTile, bladeTile, emissive = maxOf(enchantGlow, if (heldDef.toolTier == ToolTier.VOID) 0.8f else 0.15f))
            }
            heldDef.toolType == ToolType.SHEARS -> {
                viewmodelBatch.addBox(-0.07f, 0.05f, 0f, 0.09f, 0.42f, 0.06f, TileId.SWATCH_IRON, TileId.SWATCH_IRON, TileId.SWATCH_IRON, emissive = maxOf(enchantGlow, 0.15f))
                viewmodelBatch.addBox(0.07f, 0.05f, 0f, 0.09f, 0.42f, 0.06f, TileId.SWATCH_IRON, TileId.SWATCH_IRON, TileId.SWATCH_IRON, emissive = maxOf(enchantGlow, 0.15f))
                viewmodelBatch.addBox(0f, -0.05f, 0f, 0.18f, 0.09f, 0.09f, TileId.SWATCH_STONE, TileId.SWATCH_STONE, TileId.SWATCH_STONE)
            }
            heldDef.toolType == ToolType.HOE -> {
                val headTile = toolTierTile(heldDef.toolTier)
                viewmodelBatch.addBox(0f, -0.1f, 0f, 0.08f, 0.55f, 0.08f, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD)
                viewmodelBatch.addBox(0.11f, 0.2f, -0.04f, 0.28f, 0.09f, 0.09f, headTile, headTile, headTile, emissive = maxOf(enchantGlow, if (heldDef.toolTier == ToolTier.VOID) 0.7f else 0.1f))
            }
            heldDef.toolType == ToolType.AXE || heldDef.toolType == ToolType.SHOVEL -> {
                val headTile = toolTierTile(heldDef.toolTier)
                viewmodelBatch.addBox(0f, -0.1f, 0f, 0.08f, 0.55f, 0.08f, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD)
                viewmodelBatch.addBox(0.08f, 0.2f, 0f, 0.24f, 0.24f, 0.10f, headTile, headTile, headTile, emissive = enchantGlow)
            }
            else -> {
                val tile = if (heldDef.bossTier >= 0) TileId.SWATCH_VOID else TileId.SWATCH_GOLD
                viewmodelBatch.addBox(0f, 0.02f, 0f, 0.28f, 0.28f, 0.28f, tile, tile, tile, emissive = 0.7f)
            }
        }

        val bobX = sin(sim.walkBobPhase) * 0.035f * sim.walkAmount
        val bobY = kotlin.math.abs(cos(sim.walkBobPhase)) * 0.03f * sim.walkAmount
        val swing = sin(sim.swingProgress * PI.toFloat())
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0.62f + bobX - swing * 0.24f, -0.52f + bobY - swing * 0.14f, -1.15f - swing * 0.16f)
        Matrix.rotateM(modelMatrix, 0, -24f - swing * 48f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, -22f + swing * 18f, 0f, 1f, 0f)
        Matrix.multiplyMM(mvpMatrix, 0, projMatrix, 0, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, mvpMatrix, 0)
        drawBatch(viewmodelBatch)
    }

    private fun toolTierTile(tier: ToolTier): Int = when (tier) {
        ToolTier.WOOD -> TileId.SWATCH_WOOD
        ToolTier.STONE -> TileId.SWATCH_STONE
        ToolTier.IRON -> TileId.SWATCH_IRON
        ToolTier.DIAMOND -> TileId.SWATCH_DIAMOND
        ToolTier.VOID -> TileId.SWATCH_VOID
        ToolTier.HAND -> TileId.SWATCH_SKIN
    }

    private fun rebuildDirtyChunks(maxPerFrame: Int) {
        var rebuilt = 0
        for (cy in 0 until WorldGrid.CHUNKS_Y) {
            for (cz in 0 until WorldGrid.CHUNKS_Z) {
                for (cx in 0 until WorldGrid.CHUNKS_X) {
                    val idx = WorldGrid.chunkIndexFor(cx, cy, cz)
                    if (!sim.world.dirty[idx]) continue
                    sim.world.dirty[idx] = false
                    val mesh = VoxelMesher.buildChunkMesh(sim.world, cx, cy, cz)
                    val cb = chunkBuffers[idx]
                    cb.opaqueVbo = uploadVbo(cb.opaqueVbo, mesh.opaqueBuffer, mesh.opaqueVertexCount)
                    cb.opaqueCount = mesh.opaqueVertexCount
                    cb.transVbo = uploadVbo(cb.transVbo, mesh.transBuffer, mesh.transVertexCount)
                    cb.transCount = mesh.transVertexCount
                    rebuilt++
                    if (rebuilt >= maxPerFrame) return
                }
            }
        }
    }

    private fun uploadVbo(existingId: Int, data: FloatBuffer?, vertexCount: Int): Int {
        if (data == null || vertexCount == 0) {
            if (existingId != 0) {
                val arr = intArrayOf(existingId)
                GLES30.glDeleteBuffers(1, arr, 0)
            }
            return 0
        }
        val id = if (existingId != 0) existingId else {
            val arr = IntArray(1)
            GLES30.glGenBuffers(1, arr, 0)
            arr[0]
        }
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, id)
        GLES30.glBufferData(
            GLES30.GL_ARRAY_BUFFER,
            vertexCount * VoxelMesher.BYTES_PER_VERTEX,
            data,
            GLES30.GL_DYNAMIC_DRAW,
        )
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        return id
    }

    private fun drawVbo(vboId: Int, vertexCount: Int) {
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboId)
        val stride = VoxelMesher.BYTES_PER_VERTEX
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, 32)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, stride, 36)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, stride, 40)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun drawBatch(batch: DynamicVoxelBatch) {
        val vc = batch.vertexCount
        if (vc <= 0) return
        val buf = batch.upload()
        val stride = VoxelMesher.BYTES_PER_VERTEX
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        buf.position(0)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, buf)
        buf.position(3)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, buf)
        buf.position(6)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, buf)
        buf.position(8)
        GLES30.glEnableVertexAttribArray(3)
        GLES30.glVertexAttribPointer(3, 1, GLES30.GL_FLOAT, false, stride, buf)
        buf.position(9)
        GLES30.glEnableVertexAttribArray(4)
        GLES30.glVertexAttribPointer(4, 1, GLES30.GL_FLOAT, false, stride, buf)
        buf.position(10)
        GLES30.glEnableVertexAttribArray(5)
        GLES30.glVertexAttribPointer(5, 1, GLES30.GL_FLOAT, false, stride, buf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vc)
        buf.position(0)
    }

    private fun lerp3(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
