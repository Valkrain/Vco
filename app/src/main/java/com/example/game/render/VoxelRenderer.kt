package com.example.game.render

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CameraMode
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.WorldGrid
import com.example.game.sim.GameSimulation
import java.nio.FloatBuffer
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class ChunkGpuBuffer {
    var opaqueVbo = 0
    var opaqueCount = 0
    var transVbo = 0
    var transCount = 0
}

/**
 * Hardware-accelerated OpenGL ES 3.0 Renderer driving VoidCraft One at 60 FPS.
 * Strictly owns all GL resources, handles full EGL context-loss recovery inside [onSurfaceCreated],
 * and coordinates sky, chunk VBO, [EntityAndBossRenderer], and [WorldOverlayAndViewmodelRenderer] passes.
 */
class VoxelRenderer(private val sim: GameSimulation) : GLSurfaceView.Renderer {
    companion object {
        /** Maps equipped armor ItemIds directly to atlas swatches so ID shifts cannot break rendering. */
        fun armorTileForItem(itemId: Int, fallback: Int): Int = when (itemId) {
            ItemId.LEATHER_HELMET, ItemId.LEATHER_CHEST, ItemId.LEATHER_LEGS, ItemId.LEATHER_BOOTS -> TileId.SWATCH_WOOD
            ItemId.COPPER_HELMET, ItemId.COPPER_CHEST, ItemId.COPPER_LEGS, ItemId.COPPER_BOOTS -> TileId.SWATCH_FIRE
            ItemId.IRON_HELMET, ItemId.IRON_CHEST, ItemId.IRON_LEGS, ItemId.IRON_BOOTS -> TileId.SWATCH_IRON
            ItemId.GOLD_HELMET, ItemId.GOLD_CHEST, ItemId.GOLD_LEGS, ItemId.GOLD_BOOTS -> TileId.SWATCH_GOLD
            ItemId.DIAMOND_HELMET, ItemId.DIAMOND_CHEST, ItemId.DIAMOND_LEGS, ItemId.DIAMOND_BOOTS -> TileId.SWATCH_DIAMOND
            ItemId.VOID_HELMET, ItemId.VOID_CHEST, ItemId.VOID_LEGS, ItemId.VOID_BOOTS -> TileId.MAT_VOID_CRYSTAL
            ItemId.DRAGON_HELMET, ItemId.DRAGON_CHEST, ItemId.DRAGON_LEGS, ItemId.DRAGON_BOOTS -> TileId.MAT_DRAGON_SHEEN
            ItemId.CLOTH_HOOD -> TileId.MAT_OLIVE_DRAB
            ItemId.STEEL_HELMET -> TileId.MAT_WORN_STEEL
            ItemId.GAS_MASK -> TileId.MAT_FORGED_IRON
            ItemId.PADDED_VEST -> TileId.MAT_OLIVE_DRAB
            ItemId.THERMAL_UNDERSHIRT -> TileId.MAT_TUNIC_CUFF
            ItemId.LEATHER_JACKET -> TileId.MAT_LEATHER_WRAP
            ItemId.KEVLAR_VEST -> TileId.MAT_WORN_STEEL
            ItemId.CARGO_PANTS -> TileId.MAT_WOVEN_BURLAP
            ItemId.CANVAS_BOOTS -> TileId.MAT_LEATHER_WRAP
            ItemId.TACTICAL_GLOVES -> TileId.MAT_FORGED_IRON
            BlockId.CARVED_PUMPKIN.toInt() -> TileId.CARVED_PUMPKIN_FRONT
            else -> fallback
        }

        /** Grants emissive loot sheen only to Orbs, relics/rare gems, and naturally emissive blocks. */
        fun lootEmissiveForItem(itemId: Int): Float {
            val def = ItemRegistry.get(itemId)
            if (def?.category == ItemCategory.ORB) return 0.55f
            if (def != null && def.placeBlockId != BlockId.AIR) {
                return if (BlockRegistry.get(def.placeBlockId).emissive > 0f) 0.55f else 0.1f
            }
            return when (itemId) {
                ItemId.DIAMOND,
                ItemId.EMERALD,
                ItemId.AMETHYST_SHARD,
                ItemId.VOID_SHARD,
                ItemId.RELIC_DUST,
                ItemId.ENDER_EYE,
                ItemId.DRAGON_SCALE,
                ItemId.VOID_ELIXIR,
                -> 0.55f
                else -> 0.1f
            }
        }

        /** Renders the purple Boss Altar beacon whenever at least one Altar Pedestal exists in-world. */
        fun shouldRenderAltarBeacon(world: WorldGrid): Boolean =
            !world.isStreaming && world.chunks.any { chunk -> chunk.any { it == BlockId.ALTAR_PEDESTAL } }
    }

    internal var worldProgram = 0
    private var skyProgram = 0
    internal var colorProgram = 0
    internal var atlasTexId = 0
    internal var normalAtlasTexId = 0
    private var sunTexId = 0
    private var moonTexId = 0

    // Uniform locations cached once per EGL context
    internal var uWorldMvp = 0
    internal var uWorldModel = 0
    internal var uWorldCamPos = 0
    internal var uWorldAtlas = 0
    internal var uWorldNormalAtlas = 0
    internal var uWorldNormalStrength = 0
    private var uWorldSunDir = 0
    private var uWorldSunColor = 0
    private var uWorldSkyAmbient = 0
    private var uWorldFogColor = 0
    internal var uWorldFogStart = 0
    internal var uWorldFogEnd = 0
    internal var uWorldTint = 0
    internal var uWorldAlphaCut = 0
    private var uWorldDayBright = 0
    private var uWorldTime = 0
    internal var uWorldFlashOn = 0
    private var uWorldFlashPos = 0
    private var uWorldFlashDir = 0

    private var uSkyInvVp = 0
    private var uSkyZenith = 0
    private var uSkyHorizon = 0
    private var uSkySunDir = 0
    private var uSkySunClip = 0
    private var uSkyAspect = 0
    private var uSkyProjScaleY = 0
    private var uSkyNight = 0
    private var uSkyTime = 0
    private var uSkySunTex = 0
    private var uSkyMoonTex = 0
    private var uSkyMoonPhase = 0
    private var uSkyBossDim = 0
    private var uSkyEndDim = 0

    internal var uColMvp = 0
    internal var uColColor = 0

    private var chunkBuffers = Array(WorldGrid.TOTAL_CHUNKS) { ChunkGpuBuffer() }
    private val streamingBuffers = HashMap<Long, ChunkGpuBuffer>()
    private data class PendingMeshUpload(
        val key: Long,
        val cx: Int,
        val cy: Int,
        val cz: Int,
        val revision: Int,
        val result: VoxelMesher.ChunkMeshResult,
    )
    private val pendingMeshUploads = ConcurrentLinkedQueue<PendingMeshUpload>()
    private val inFlightMeshKeys: MutableSet<Long> = Collections.newSetFromMap(ConcurrentHashMap())
    private val meshRevisions = ConcurrentHashMap<Long, Int>()
    private val meshExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "voidcraft-chunk-mesher").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }
    internal val entityBatch = DynamicVoxelBatch(8192)
    private val cloudBatch = DynamicVoxelBatch(1024)
    private val skyTriBuf: FloatBuffer = WireGeometry.buildFullscreenTriangle()

    internal val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val skyViewMatrix = FloatArray(16)
    private val skyVpMatrix = FloatArray(16)
    private val skyInvVpMatrix = FloatArray(16)
    internal val vpMatrix = FloatArray(16)
    private val invVpMatrix = FloatArray(16)
    internal val modelMatrix = FloatArray(16)
    internal val mvpMatrix = FloatArray(16)
    internal val identityMatrix = FloatArray(16).apply { Matrix.setIdentityM(this, 0) }

    internal fun applyModelMatrix(model: FloatArray) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, mvpMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldModel, 1, false, model, 0)
    }

    internal fun resetModelMatrix() {
        GLES30.glUniformMatrix4fv(uWorldMvp, 1, false, vpMatrix, 0)
        GLES30.glUniformMatrix4fv(uWorldModel, 1, false, identityMatrix, 0)
    }

    private val entityPass = EntityAndBossRenderer(this, sim)
    private val overlayPass = WorldOverlayAndViewmodelRenderer(this, sim)

    private var aspect = 16f / 9f
    private var lastFrameNs = 0L
    private var fpsAccum = 0f
    private var fpsFrames = 0
    private var framesSinceSurfaceCreated = 0

    private val atlasLock = Any()
    @Volatile
    private var prewarmedAtlas: AtlasBitmaps? = null
    private var atlasGenerating = false
    private var atlasUploaded = false
    private var worldProgramsReady = false

    private data class CelestialPixels(val sun: IntArray, val moon: IntArray)
    private val celestialLock = Any()
    @Volatile
    private var prewarmedCelestial: CelestialPixels? = null
    private var celestialGenerating = false
    private var celestialUploaded = false

    private fun hasLivePrewarmedAtlas(): Boolean {
        val bundle = prewarmedAtlas ?: return false
        return !bundle.color.isRecycled && !bundle.normal.isRecycled
    }

    /** Generates the procedural color + normal atlas bitmaps off the GL thread to avoid blocking first-frame sync. */
    fun prewarmAtlas() {
        val shouldGenerate = synchronized(atlasLock) {
            if (atlasGenerating || hasLivePrewarmedAtlas()) {
                false
            } else {
                atlasGenerating = true
                true
            }
        }
        if (!shouldGenerate) return
        val generated = try {
            ProceduralAtlasGenerator.generateBundle()
        } catch (t: Throwable) {
            synchronized(atlasLock) { atlasGenerating = false }
            throw t
        }
        synchronized(atlasLock) {
            atlasGenerating = false
            if (!hasLivePrewarmedAtlas()) {
                prewarmedAtlas?.let { old ->
                    if (!old.color.isRecycled) old.color.recycle()
                    if (!old.normal.isRecycled) old.normal.recycle()
                }
                prewarmedAtlas = generated
            } else {
                generated.color.recycle()
                generated.normal.recycle()
            }
        }
    }

    private fun ensureAtlasPrewarmedAsync() {
        val needsStart = synchronized(atlasLock) {
            !atlasGenerating && !hasLivePrewarmedAtlas()
        }
        if (!needsStart) return
        Thread({ prewarmAtlas() }, "VoidCraft-AtlasPrewarm").apply {
            isDaemon = true
            start()
        }
    }

    /** Generates the cel-shaded Sun and Moon sprites off the GL thread and keeps them cached for context recovery. */
    fun prewarmCelestialArt() {
        val shouldGenerate = synchronized(celestialLock) {
            if (celestialGenerating || prewarmedCelestial != null) {
                false
            } else {
                celestialGenerating = true
                true
            }
        }
        if (!shouldGenerate) return
        val generated = try {
            CelestialPixels(
                sun = CelestialArtGenerator.generateSunPixels(),
                moon = CelestialArtGenerator.generateMoonPixels(),
            )
        } catch (t: Throwable) {
            synchronized(celestialLock) { celestialGenerating = false }
            throw t
        }
        synchronized(celestialLock) {
            celestialGenerating = false
            prewarmedCelestial = generated
        }
    }

    private fun ensureCelestialPrewarmedAsync() {
        val needsStart = synchronized(celestialLock) {
            !celestialGenerating && prewarmedCelestial == null
        }
        if (!needsStart) return
        Thread({ prewarmCelestialArt() }, "VoidCraft-CelestialPrewarm").apply {
            isDaemon = true
            start()
        }
    }

    // Atmosphere scratch arrays
    private val sunDir = FloatArray(3)
    private val zenith = FloatArray(3)
    private val horizon = FloatArray(3)
    private val sunColor = FloatArray(3)
    private val skyAmbient = FloatArray(3)
    private var curDayBrightness = 1f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glFrontFace(GLES30.GL_CCW)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        // Compile only the lightweight sky shader inside onSurfaceCreated so the first frame
        // clears WindowManager's SurfaceSyncGroup well under its 1000ms timeout.
        worldProgram = 0
        colorProgram = 0
        worldProgramsReady = false
        skyProgram = VoxelShaders.compileProgram(VoxelShaders.SKY_VERT, VoxelShaders.SKY_FRAG, "Sky")

        uSkyInvVp = GLES30.glGetUniformLocation(skyProgram, "uInvViewProj")
        uSkyZenith = GLES30.glGetUniformLocation(skyProgram, "uZenithColor")
        uSkyHorizon = GLES30.glGetUniformLocation(skyProgram, "uHorizonColor")
        uSkySunDir = GLES30.glGetUniformLocation(skyProgram, "uSunDir")
        uSkySunClip = GLES30.glGetUniformLocation(skyProgram, "uSunClip")
        uSkyAspect = GLES30.glGetUniformLocation(skyProgram, "uAspect")
        uSkyProjScaleY = GLES30.glGetUniformLocation(skyProgram, "uProjScaleY")
        uSkyNight = GLES30.glGetUniformLocation(skyProgram, "uNightFactor")
        uSkyTime = GLES30.glGetUniformLocation(skyProgram, "uTime")
        uSkySunTex = GLES30.glGetUniformLocation(skyProgram, "uSunTex")
        uSkyMoonTex = GLES30.glGetUniformLocation(skyProgram, "uMoonTex")
        uSkyMoonPhase = GLES30.glGetUniformLocation(skyProgram, "uMoonPhaseAngle")
        uSkyBossDim = GLES30.glGetUniformLocation(skyProgram, "uBossDim")
        uSkyEndDim = GLES30.glGetUniformLocation(skyProgram, "uEndDim")

        initAtlasTexture()
        initCelestialTextures()
        // Reset chunk VBO ids on EGL context recovery and rebuild all dirty chunks
        for (cb in chunkBuffers) {
            cb.opaqueVbo = 0; cb.opaqueCount = 0
            cb.transVbo = 0; cb.transCount = 0
        }
        streamingBuffers.clear()
        pendingMeshUploads.clear()
        inFlightMeshKeys.clear()
        meshRevisions.clear()
        sim.world.markAllDirty()
        framesSinceSurfaceCreated = 0
        lastFrameNs = System.nanoTime()
    }

    private fun compileWorldAndColorPrograms() {
        if (worldProgramsReady) return
        worldProgram = VoxelShaders.compileProgram(VoxelShaders.WORLD_VERT, VoxelShaders.WORLD_FRAG, "World")
        colorProgram = VoxelShaders.compileProgram(VoxelShaders.COLOR_VERT, VoxelShaders.COLOR_FRAG, "Color")

        uWorldMvp = GLES30.glGetUniformLocation(worldProgram, "uMvp")
        uWorldModel = GLES30.glGetUniformLocation(worldProgram, "uModel")
        uWorldCamPos = GLES30.glGetUniformLocation(worldProgram, "uCamPos")
        uWorldAtlas = GLES30.glGetUniformLocation(worldProgram, "uAtlas")
        uWorldNormalAtlas = GLES30.glGetUniformLocation(worldProgram, "uNormalAtlas")
        uWorldNormalStrength = GLES30.glGetUniformLocation(worldProgram, "uNormalStrength")
        uWorldSunDir = GLES30.glGetUniformLocation(worldProgram, "uSunDir")
        uWorldSunColor = GLES30.glGetUniformLocation(worldProgram, "uSunColor")
        uWorldSkyAmbient = GLES30.glGetUniformLocation(worldProgram, "uSkyAmbient")
        uWorldFogColor = GLES30.glGetUniformLocation(worldProgram, "uFogColor")
        uWorldFogStart = GLES30.glGetUniformLocation(worldProgram, "uFogStart")
        uWorldFogEnd = GLES30.glGetUniformLocation(worldProgram, "uFogEnd")
        uWorldTint = GLES30.glGetUniformLocation(worldProgram, "uTintColor")
        uWorldAlphaCut = GLES30.glGetUniformLocation(worldProgram, "uAlphaCutoff")
        uWorldDayBright = GLES30.glGetUniformLocation(worldProgram, "uDayBrightness")
        uWorldTime = GLES30.glGetUniformLocation(worldProgram, "uTime")
        uWorldFlashOn = GLES30.glGetUniformLocation(worldProgram, "uFlashlightOn")
        uWorldFlashPos = GLES30.glGetUniformLocation(worldProgram, "uFlashlightPos")
        uWorldFlashDir = GLES30.glGetUniformLocation(worldProgram, "uFlashlightDir")

        uColMvp = GLES30.glGetUniformLocation(colorProgram, "uMvp")
        uColColor = GLES30.glGetUniformLocation(colorProgram, "uColor")
        worldProgramsReady = true
    }

    private fun initAtlasTexture() {
        atlasUploaded = false
        val ids = IntArray(2)
        GLES30.glGenTextures(2, ids, 0)
        atlasTexId = ids[0]
        normalAtlasTexId = ids[1]
        for (texId in ids) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        }
        // Always seed tiny 1x1 placeholders in onSurfaceCreated so mipmap uploads never delay frame 1.
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        val placeholder = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, placeholder, 0)
        placeholder.recycle()

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, normalAtlasTexId)
        val neutralNormal = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        neutralNormal.setPixel(0, 0, ProceduralAtlasNormalBaker.NEUTRAL_NORMAL_ARGB)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, neutralNormal, 0)
        neutralNormal.recycle()
        ensureAtlasPrewarmedAsync()
    }

    private fun tryUploadPrewarmedAtlas(): Boolean {
        val cached = synchronized(atlasLock) {
            val b = prewarmedAtlas
            prewarmedAtlas = null
            if (b != null && !b.color.isRecycled && !b.normal.isRecycled) b else null
        } ?: return false
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, cached.color, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        // Clamp sampling mipmap pyramid so each 64x64 tile shrinks no smaller than 4x4, preventing cross-tile bleed
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAX_LEVEL, 4)

        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, normalAtlasTexId)
        GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, cached.normal, 0)
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAX_LEVEL, 4)

        cached.color.recycle()
        cached.normal.recycle()
        atlasUploaded = true
        return true
    }

    private fun initCelestialTextures() {
        celestialUploaded = false
        val ids = IntArray(2)
        GLES30.glGenTextures(2, ids, 0)
        sunTexId = ids[0]
        moonTexId = ids[1]
        // Seed 1x1 transparent placeholders immediately; actual 128x128 art uploads after frame 1.
        for (texId in ids) {
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            val empty = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, empty, 0)
            empty.recycle()
        }
        ensureCelestialPrewarmedAsync()
    }

    private fun tryUploadPrewarmedCelestial(): Boolean {
        val cached = prewarmedCelestial ?: return false
        uploadCelestialTexture(sunTexId, cached.sun)
        uploadCelestialTexture(moonTexId, cached.moon)
        celestialUploaded = true
        return true
    }

    private fun uploadCelestialTexture(texId: Int, pixels: IntArray) {
        val size = CelestialArtGenerator.TEX_SIZE
        val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texId)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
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

        // Skip draining potentially heavy LoadWorld/NewWorld commands during the initial
        // sky-only sync frames so SurfaceSyncGroup finishes well under 1000ms.
        val allowHeavyInit = framesSinceSurfaceCreated >= 3
        sim.step(dt, processCommands = allowHeavyInit)

        val nightFactor = computeAtmosphere()
        val camPos = updateCameraMatrices()

        GLES30.glClearColor(horizon[0], horizon[1], horizon[2], 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        // 1. Dynamic Sky Dome
        drawSky(nightFactor)

        // Commit frame 1 with just the sky dome so WindowManager SurfaceSyncGroup finishes immediately.
        if (framesSinceSurfaceCreated == 1) {
            return
        }
        if (!worldProgramsReady) {
            compileWorldAndColorPrograms()
            return
        }
        if (!celestialUploaded && !tryUploadPrewarmedCelestial()) {
            ensureCelestialPrewarmedAsync()
        }
        if (!atlasUploaded && !tryUploadPrewarmedAtlas()) {
            ensureAtlasPrewarmedAsync()
            return
        }

        syncChunkBufferPool()
        val maxRebuilds = when {
            framesSinceSurfaceCreated < 6 -> if (sim.world.isTraditional || sim.world.isStreaming) 8 else 2
            sim.world.isStreaming -> 8
            sim.world.isTraditional -> 10
            else -> 4
        }
        rebuildDirtyChunks(maxPerFrame = maxRebuilds)

        val viewBlocks = (sim.viewDistanceChunks.coerceIn(2, 10) * WorldGrid.CHUNK_SIZE).toFloat()
        var fogEnd = if (sim.world.isStreaming) {
            viewBlocks + 10f
        } else if (sim.world.isTraditional) {
            minOf(132f, viewBlocks + 18f)
        } else {
            minOf(120f, viewBlocks + 24f)
        }
        var fogStart = (fogEnd * 0.45f).coerceAtLeast(16f)
        if (!sim.input.inTitleDiorama &&
            sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG &&
            sim.playerY >= -2f
        ) {
            val wFog = sim.weatherState.weather.fogDensity.coerceIn(0f, 0.85f)
            if (wFog > 0.01f) {
                fogEnd = (15f + (fogEnd - 15f) * (1f - wFog * 0.72f)).coerceAtLeast(14f)
                fogStart = (fogEnd * (0.45f - wFog * 0.22f)).coerceAtLeast(3.5f)
            }
        }

        // 2. Bind World Shader & Color/Normal Atlases
        GLES30.glUseProgram(worldProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, atlasTexId)
        GLES30.glUniform1i(uWorldAtlas, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, normalAtlasTexId)
        GLES30.glUniform1i(uWorldNormalAtlas, 1)
        GLES30.glUniform1f(uWorldNormalStrength, 0.78f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glUniform3f(uWorldCamPos, camPos[0], camPos[1], camPos[2])
        GLES30.glUniform3f(uWorldSunDir, sunDir[0], sunDir[1], sunDir[2])
        GLES30.glUniform3f(uWorldSunColor, sunColor[0], sunColor[1], sunColor[2])
        GLES30.glUniform3f(uWorldSkyAmbient, skyAmbient[0], skyAmbient[1], skyAmbient[2])
        GLES30.glUniform3f(uWorldFogColor, horizon[0], horizon[1], horizon[2])
        GLES30.glUniform1f(uWorldFogStart, fogStart)
        GLES30.glUniform1f(uWorldFogEnd, fogEnd)
        GLES30.glUniform4f(uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniform1f(uWorldAlphaCut, 0.5f)
        GLES30.glUniform1f(uWorldDayBright, curDayBrightness)
        GLES30.glUniform1f(uWorldTime, sim.worldTime)
        val heldItemId = sim.slots.getOrNull(sim.selectedHotbarIndex)?.itemId ?: 0
        val headlightActive = !sim.input.inTitleDiorama && sim.cddaBionics.computeModifiers().headlightActive
        val flashActive = sim.flashlightOn && !sim.input.inTitleDiorama
        val heldLightMode = when {
            headlightActive -> 4f
            flashActive -> 1f
            sim.input.inTitleDiorama -> 0f
            heldItemId == ItemId.GLOWSTICK -> 2f
            heldItemId == ItemId.CAMP_FLARE || heldItemId == BlockId.TORCH.toInt() -> 3f
            else -> 0f
        }
        GLES30.glUniform1f(uWorldFlashOn, heldLightMode)
        if (heldLightMode > 0.5f) {
            val (ex, ey, ez) = sim.getEyePosition()
            val (ldx, ldy, ldz) = sim.getLookDirection()
            val fLen = kotlin.math.sqrt(ldx * ldx + ldy * ldy + ldz * ldz).coerceAtLeast(1e-4f)
            GLES30.glUniform3f(uWorldFlashPos, ex, ey, ez)
            GLES30.glUniform3f(uWorldFlashDir, ldx / fLen, ldy / fLen, ldz / fLen)
        } else {
            GLES30.glUniform3f(uWorldFlashPos, camPos[0], camPos[1], camPos[2])
            GLES30.glUniform3f(uWorldFlashDir, 0f, 0f, -1f)
        }
        resetModelMatrix()

        // 3. Drifting clouds overhead
        drawClouds()

        val maxDrawDist = (sim.viewDistanceChunks.coerceIn(2, 10) + 0.85f) * WorldGrid.CHUNK_SIZE
        val maxDrawDistSq = maxDrawDist * maxDrawDist
        val px = sim.playerX
        val pz = sim.playerZ

        // 4. Opaque voxel chunks (distance-culled to variable view distance)
        if (sim.world.isStreaming) {
            for ((key, cb) in streamingBuffers) {
                if (cb.opaqueVbo == 0 || cb.opaqueCount <= 0) continue
                val cx = WorldGrid.unpackChunk3X(key)
                val cz = WorldGrid.unpackChunk3Z(key)
                val dx = sim.world.originX(cx) + 8f - px
                val dz = sim.world.originZ(cz) + 8f - pz
                if (dx * dx + dz * dz <= maxDrawDistSq) {
                    drawVbo(cb.opaqueVbo, cb.opaqueCount)
                }
            }
        } else {
            val cxCount = sim.world.chunksX
            val cyCount = sim.world.chunksY
            val czCount = sim.world.chunksZ
            for (cy in 0 until cyCount) {
                for (cz in 0 until czCount) {
                    val dz = sim.world.originZ(cz) + 8f - pz
                    for (cx in 0 until cxCount) {
                        val dx = sim.world.originX(cx) + 8f - px
                        if (dx * dx + dz * dz > maxDrawDistSq) continue
                        val idx = sim.world.chunkIndex(cx, cy, cz)
                        if (idx >= chunkBuffers.size) continue
                        val cb = chunkBuffers[idx]
                        if (cb.opaqueVbo != 0 && cb.opaqueCount > 0) {
                            drawVbo(cb.opaqueVbo, cb.opaqueCount)
                        }
                    }
                }
            }
        }

        // 5. Dynamic entities (Void Core glow halo, loot drops, articulated bosses/dragon/animals, projectiles, particles, 3P player)
        entityPass.drawDynamicEntities()

        // 6. Translucent chunk blocks (Void Glass, Solar Glass, Water)
        GLES30.glDepthMask(false)
        GLES30.glUniform1f(uWorldAlphaCut, 0.05f)
        if (sim.world.isStreaming) {
            for ((key, cb) in streamingBuffers) {
                if (cb.transVbo == 0 || cb.transCount <= 0) continue
                val cx = WorldGrid.unpackChunk3X(key)
                val cz = WorldGrid.unpackChunk3Z(key)
                val dx = sim.world.originX(cx) + 8f - px
                val dz = sim.world.originZ(cz) + 8f - pz
                if (dx * dx + dz * dz <= maxDrawDistSq) {
                    drawVbo(cb.transVbo, cb.transCount)
                }
            }
        } else {
            val cxCount = sim.world.chunksX
            val cyCount = sim.world.chunksY
            val czCount = sim.world.chunksZ
            for (cy in 0 until cyCount) {
                for (cz in 0 until czCount) {
                    val dz = sim.world.originZ(cz) + 8f - pz
                    for (cx in 0 until cxCount) {
                        val dx = sim.world.originX(cx) + 8f - px
                        if (dx * dx + dz * dz > maxDrawDistSq) continue
                        val idx = sim.world.chunkIndex(cx, cy, cz)
                        if (idx >= chunkBuffers.size) continue
                        val cb = chunkBuffers[idx]
                        if (cb.transVbo != 0 && cb.transCount > 0) {
                            drawVbo(cb.transVbo, cb.transCount)
                        }
                    }
                }
            }
        }
        GLES30.glDepthMask(true)

        // 7. Wireframe target selection, mining crack overlay, shockwave rings, beacons
        overlayPass.drawOverlays()

        // 8. First-Person Viewmodel (clears depth buffer only)
        if (!sim.input.inTitleDiorama && sim.cameraMode == CameraMode.FIRST_PERSON) {
            overlayPass.drawFirstPersonViewmodel()
        }
    }

    private fun computeAtmosphere(): Float {
        // dayTime 0..1: 0.25 noon, 0.55 sunset, 0.78 midnight, 0.05 dawn
        val angle = (sim.dayTime - 0.05f) * 2f * PI.toFloat()
        sunDir[0] = cos(angle) * 0.65f
        sunDir[1] = sin(angle)
        sunDir[2] = -0.35f
        val sLen = sqrt(sunDir[0] * sunDir[0] + sunDir[1] * sunDir[1] + sunDir[2] * sunDir[2]).coerceAtLeast(1e-5f)
        sunDir[0] /= sLen
        sunDir[1] /= sLen
        sunDir[2] /= sLen
        val sunElev = sunDir[1]

        val rawDayW = ((sunElev + 0.10f) / 0.44f).coerceIn(0f, 1f)
        // Keep the title diorama well-lit even if the saved world happens to be at midnight
        val dayW = if (sim.input.inTitleDiorama) maxOf(rawDayW, 0.72f) else rawDayW
        curDayBrightness = if (sim.input.inTitleDiorama) maxOf(rawDayW, 0.80f) else rawDayW
        val nightW = 1f - dayW
        val duskW = (1f - abs(sunElev - 0.05f) / 0.28f).coerceIn(0f, 1f)

        // Zenith color blend
        zenith[0] = lerp3(0.03f, 0.23f, dayW) + duskW * 0.12f
        zenith[1] = lerp3(0.05f, 0.52f, dayW) - duskW * 0.08f
        zenith[2] = lerp3(0.13f, 0.80f, dayW) - duskW * 0.10f

        // Horizon color blend
        horizon[0] = lerp3(0.08f, 0.84f, dayW) + duskW * 0.22f
        horizon[1] = lerp3(0.11f, 0.92f, dayW) - duskW * 0.24f
        horizon[2] = lerp3(0.22f, 0.99f, dayW) - duskW * 0.35f

        sunColor[0] = lerp3(0.42f, 1.0f, dayW)
        sunColor[1] = lerp3(0.50f, 0.94f, dayW) - duskW * 0.18f
        sunColor[2] = lerp3(0.76f, 0.82f, dayW) - duskW * 0.32f

        skyAmbient[0] = lerp3(0.32f, 0.58f, dayW)
        skyAmbient[1] = lerp3(0.40f, 0.64f, dayW)
        skyAmbient[2] = lerp3(0.64f, 0.74f, dayW)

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

        // CDDA dynamic surface weather sky darkening, mist tint, heatwave glow, and lightning flashes
        if (!sim.input.inTitleDiorama &&
            sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG &&
            sim.playerY >= -2f
        ) {
            val w = sim.weatherState.weather
            val darken = w.skyDarken.coerceIn(0f, 0.80f)
            val dayScale = 0.25f + 0.75f * dayW
            if (darken > 0.01f) {
                zenith[0] = lerp3(zenith[0], 0.14f * dayScale, darken * 0.75f)
                zenith[1] = lerp3(zenith[1], 0.17f * dayScale, darken * 0.75f)
                zenith[2] = lerp3(zenith[2], 0.22f * dayScale, darken * 0.75f)
                horizon[0] = lerp3(horizon[0], 0.34f * dayScale, darken * 0.72f)
                horizon[1] = lerp3(horizon[1], 0.39f * dayScale, darken * 0.72f)
                horizon[2] = lerp3(horizon[2], 0.46f * dayScale, darken * 0.72f)
                val dimMult = 1f - darken * 0.42f
                sunColor[0] *= dimMult
                sunColor[1] *= dimMult
                sunColor[2] *= dimMult
                curDayBrightness *= (1f - darken * 0.35f)
            }
            if (w.fogDensity > 0.30f) {
                val fogBlend = ((w.fogDensity - 0.25f) * 1.15f).coerceIn(0f, 0.75f)
                val mistR = if (w.snowIntensity > 0f) 0.78f else 0.64f
                val mistG = if (w.snowIntensity > 0f) 0.84f else 0.69f
                val mistB = if (w.snowIntensity > 0f) 0.92f else 0.74f
                horizon[0] = lerp3(horizon[0], mistR * dayScale, fogBlend)
                horizon[1] = lerp3(horizon[1], mistG * dayScale, fogBlend)
                horizon[2] = lerp3(horizon[2], mistB * dayScale, fogBlend)
            }
            if (w == com.example.game.core.WeatherKind.HEATWAVE) {
                horizon[0] = (horizon[0] + 0.10f * dayW).coerceAtMost(1f)
                horizon[1] = (horizon[1] + 0.04f * dayW).coerceAtMost(1f)
                horizon[2] = (horizon[2] - 0.08f * dayW).coerceAtLeast(0.05f)
                sunColor[0] = (sunColor[0] + 0.06f * dayW).coerceAtMost(1f)
                sunColor[2] = (sunColor[2] - 0.08f * dayW).coerceAtLeast(0.1f)
            }
            val flash = sim.weatherState.thunderFlashAlpha.coerceIn(0f, 1f)
            if (flash > 0.01f) {
                val f = flash * 0.68f
                zenith[0] = lerp3(zenith[0], 0.90f, f)
                zenith[1] = lerp3(zenith[1], 0.95f, f)
                zenith[2] = lerp3(zenith[2], 1.00f, f)
                horizon[0] = lerp3(horizon[0], 0.92f, f)
                horizon[1] = lerp3(horizon[1], 0.96f, f)
                horizon[2] = lerp3(horizon[2], 1.00f, f)
                skyAmbient[0] = lerp3(skyAmbient[0], 0.90f, f * 0.75f)
                skyAmbient[1] = lerp3(skyAmbient[1], 0.94f, f * 0.75f)
                skyAmbient[2] = lerp3(skyAmbient[2], 1.00f, f * 0.75f)
                curDayBrightness = maxOf(curDayBrightness, flash * 0.85f)
            }
        }

        // Subterranean dark-zone attenuation: suppress daytime blue horizon fog when deep underground without skylight
        var underNightBonus = 0f
        if (!sim.input.inTitleDiorama && sim.playerY < 0f) {
            val px = kotlin.math.floor(sim.playerX).toInt()
            val py = kotlin.math.floor(sim.playerY + 1.4f).toInt()
            val pz = kotlin.math.floor(sim.playerZ).toInt()
            val skyHere = com.example.game.core.VoxelLightEngine.sampleSkyLight(sim.world, px, py, pz)
            val depthBlend = ((-sim.playerY) / 3.5f).coerceIn(0f, 1f)
            val darkBlend = ((1f - skyHere / 0.16f).coerceIn(0f, 1f)) * depthBlend
            if (darkBlend > 0.01f) {
                zenith[0] = lerp3(zenith[0], 0.02f, darkBlend)
                zenith[1] = lerp3(zenith[1], 0.025f, darkBlend)
                zenith[2] = lerp3(zenith[2], 0.04f, darkBlend)
                horizon[0] = lerp3(horizon[0], 0.025f, darkBlend)
                horizon[1] = lerp3(horizon[1], 0.03f, darkBlend)
                horizon[2] = lerp3(horizon[2], 0.045f, darkBlend)
                skyAmbient[0] = lerp3(skyAmbient[0], 0.05f, darkBlend)
                skyAmbient[1] = lerp3(skyAmbient[1], 0.055f, darkBlend)
                skyAmbient[2] = lerp3(skyAmbient[2], 0.075f, darkBlend)
                curDayBrightness = lerp3(curDayBrightness, 0.08f, darkBlend)
                underNightBonus = darkBlend
            }
        }

        return maxOf(nightW, e, underNightBonus)
    }

    private fun updateCameraMatrices(): FloatArray {
        val fovUse = if (sim.input.inTitleDiorama) 64f else sim.fov
        val viewBlocks = (sim.viewDistanceChunks.coerceIn(2, 10) * WorldGrid.CHUNK_SIZE).toFloat()
        val farPlane = maxOf(if (sim.world.isTraditional) 240f else 175f, viewBlocks + 64f)
        Matrix.perspectiveM(projMatrix, 0, fovUse, aspect, 0.1f, farPlane)

        val camPos = FloatArray(3)
        if (sim.input.inTitleDiorama) {
            val ang = sim.worldTime * 0.22f
            val rad = 12.0f + (sim.placedBiomes.size.coerceAtMost(6) * 0.9f)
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
        // Strip camera translation for sky raycasting & celestial disc projection so sky rays stay
        // exact at any world coordinate and avoid float precision loss far from origin.
        System.arraycopy(viewMatrix, 0, skyViewMatrix, 0, 16)
        skyViewMatrix[12] = 0f
        skyViewMatrix[13] = 0f
        skyViewMatrix[14] = 0f
        Matrix.multiplyMM(skyVpMatrix, 0, projMatrix, 0, skyViewMatrix, 0)
        Matrix.invertM(skyInvVpMatrix, 0, skyVpMatrix, 0)
        sim.setRenderInvViewProj(invVpMatrix)
        return camPos
    }

    private fun drawSky(nightFactor: Float) {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniformMatrix4fv(uSkyInvVp, 1, false, skyInvVpMatrix, 0)
        GLES30.glUniform3f(uSkyZenith, zenith[0], zenith[1], zenith[2])
        GLES30.glUniform3f(uSkyHorizon, horizon[0], horizon[1], horizon[2])
        GLES30.glUniform3f(uSkySunDir, sunDir[0], sunDir[1], sunDir[2])
        val sunClipX = skyVpMatrix[0] * sunDir[0] + skyVpMatrix[4] * sunDir[1] + skyVpMatrix[8] * sunDir[2]
        val sunClipY = skyVpMatrix[1] * sunDir[0] + skyVpMatrix[5] * sunDir[1] + skyVpMatrix[9] * sunDir[2]
        val sunClipW = skyVpMatrix[3] * sunDir[0] + skyVpMatrix[7] * sunDir[1] + skyVpMatrix[11] * sunDir[2]
        GLES30.glUniform3f(uSkySunClip, sunClipX, sunClipY, sunClipW)
        GLES30.glUniform1f(uSkyAspect, aspect)
        GLES30.glUniform1f(uSkyProjScaleY, projMatrix[5])
        GLES30.glUniform1f(uSkyNight, nightFactor)
        GLES30.glUniform1f(uSkyTime, sim.worldTime)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sunTexId)
        GLES30.glUniform1i(uSkySunTex, 2)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, moonTexId)
        GLES30.glUniform1i(uSkyMoonTex, 3)
        GLES30.glUniform1f(uSkyMoonPhase, CelestialArtGenerator.phaseAngleRadians(sim.moonPhase))
        GLES30.glUniform1f(uSkyBossDim, sim.bossSkyBlend)
        GLES30.glUniform1f(uSkyEndDim, sim.endSkyBlend)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, skyTriBuf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDepthMask(true)
    }

    private fun drawClouds() {
        cloudBatch.reset()
        // Clouds follow live sky brightness & sunset tint instead of glowing bright white at night
        cloudBatch.setLight(1f, 0f)
        val drift = (sim.simTime * 0.65f) % 64f
        val baseColors = arrayOf(
            floatArrayOf(-18f, 15.5f, -14f, 8f, 4f),
            floatArrayOf(6f, 16.5f, -20f, 10f, 5f),
            floatArrayOf(-6f, 15.2f, 10f, 9f, 4f),
            floatArrayOf(18f, 17.0f, 4f, 7f, 6f),
            floatArrayOf(-24f, 16.2f, 2f, 11f, 4f),
        )
        val cloudYOffset = if (sim.world.maxY > 24) (sim.world.maxY - 22f).coerceAtLeast(24f) else 0f
        for (c in baseColors) {
            val x = ((c[0] + drift + 32f) % 64f) - 32f
            cloudBatch.addBox(x, c[1] + cloudYOffset, c[2], c[3], 0.9f, c[4], TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, emissive = 0f)
        }
        drawBatch(cloudBatch)
    }

    private fun syncChunkBufferPool() {
        if (sim.world.isStreaming) {
            if (streamingBuffers.isNotEmpty()) {
                val iter = streamingBuffers.entries.iterator()
                val delIds = IntArray(2)
                while (iter.hasNext()) {
                    val (key, cb) = iter.next()
                    val cx = WorldGrid.unpackChunk3X(key)
                    val cz = WorldGrid.unpackChunk3Z(key)
                    if (!sim.world.hasColumn(cx, cz)) {
                        var n = 0
                        if (cb.opaqueVbo != 0) delIds[n++] = cb.opaqueVbo
                        if (cb.transVbo != 0) delIds[n++] = cb.transVbo
                        if (n > 0) GLES30.glDeleteBuffers(n, delIds, 0)
                        iter.remove()
                    }
                }
            }
            return
        }
        if (streamingBuffers.isNotEmpty()) {
            val ids = IntArray(streamingBuffers.size * 2)
            var n = 0
            for (cb in streamingBuffers.values) {
                if (cb.opaqueVbo != 0) ids[n++] = cb.opaqueVbo
                if (cb.transVbo != 0) ids[n++] = cb.transVbo
            }
            if (n > 0) GLES30.glDeleteBuffers(n, ids, 0)
            streamingBuffers.clear()
        }
        pendingMeshUploads.clear()
        inFlightMeshKeys.clear()
        meshRevisions.clear()
        val needed = sim.world.totalChunks
        if (chunkBuffers.size == needed) return
        val ids = IntArray(chunkBuffers.size * 2)
        var n = 0
        for (cb in chunkBuffers) {
            if (cb.opaqueVbo != 0) ids[n++] = cb.opaqueVbo
            if (cb.transVbo != 0) ids[n++] = cb.transVbo
        }
        if (n > 0) GLES30.glDeleteBuffers(n, ids, 0)
        chunkBuffers = Array(needed) { ChunkGpuBuffer() }
    }

    private fun rebuildDirtyChunks(maxPerFrame: Int) {
        val px = sim.playerX
        val py = sim.playerY
        val pz = sim.playerZ
        if (sim.world.isStreaming) {
            // 1. Upload finished off-thread meshes within a tight 2.0 ms / max-3 frame budget
            val uploadStartNs = System.nanoTime()
            var uploaded = 0
            while (uploaded < 3) {
                if (uploaded > 0 && System.nanoTime() - uploadStartNs >= 2_000_000L) break
                val item = pendingMeshUploads.poll() ?: break
                inFlightMeshKeys.remove(item.key)
                if (!sim.world.hasColumn(item.cx, item.cz)) continue
                val latestRev = meshRevisions[item.key] ?: 0
                if (item.revision < latestRev) continue
                val cb = streamingBuffers.getOrPut(item.key) { ChunkGpuBuffer() }
                cb.opaqueVbo = uploadVbo(cb.opaqueVbo, item.result.opaqueBuffer, item.result.opaqueVertexCount)
                cb.opaqueCount = item.result.opaqueVertexCount
                cb.transVbo = uploadVbo(cb.transVbo, item.result.transBuffer, item.result.transVertexCount)
                cb.transCount = item.result.transVertexCount
                uploaded++
            }

            // 2. Find closest/forward-biased dirty streaming chunks
            val yawRad = Math.toRadians(sim.yaw.toDouble())
            val lookX = (-sin(yawRad)).toFloat()
            val lookZ = (-cos(yawRad)).toFloat()
            val cols = sim.world.snapshotStreamedColumns()
            var directRebuilt = 0
            var submitted = 0
            val maxSubmit = minOf(maxPerFrame, 4)
            while (submitted < maxSubmit && inFlightMeshKeys.size < 8) {
                var bestCol: com.example.game.core.StreamedColumn? = null
                var bestCy = 0
                var bestKey = 0L
                var bestDistSq = Float.POSITIVE_INFINITY
                var bestScore = Float.POSITIVE_INFINITY
                for (col in cols) {
                    val dx = sim.world.originX(col.cx) + 8f - px
                    val dz = sim.world.originZ(col.cz) + 8f - pz
                    val distHorizSq = dx * dx + dz * dz
                    val forward = (dx * lookX + dz * lookZ) * 8f
                    for (cy in 0 until sim.world.chunksY) {
                        if (!col.dirty[cy]) continue
                        val key = WorldGrid.packChunkKey3(col.cx, cy, col.cz)
                        if (inFlightMeshKeys.contains(key)) continue
                        val dy = sim.world.originY(cy) + 8f - py
                        val distSq = distHorizSq + dy * dy
                        val score = distSq - (if (forward > 0f) forward else 0f)
                        if (score < bestScore) {
                            bestScore = score
                            bestDistSq = distSq
                            bestCol = col
                            bestCy = cy
                            bestKey = key
                        }
                    }
                }
                val chosen = bestCol ?: return
                chosen.dirty[bestCy] = false
                // Immediate 0-frame feedback for player edits right next to the camera
                if (directRebuilt < 1 && bestDistSq <= 18f * 18f) {
                    meshRevisions[bestKey] = (meshRevisions[bestKey] ?: 0) + 1
                    val cb = streamingBuffers.getOrPut(bestKey) { ChunkGpuBuffer() }
                    val mesh = VoxelMesher.buildChunkMesh(sim.world, chosen.cx, bestCy, chosen.cz)
                    cb.opaqueVbo = uploadVbo(cb.opaqueVbo, mesh.opaqueBuffer, mesh.opaqueVertexCount)
                    cb.opaqueCount = mesh.opaqueVertexCount
                    cb.transVbo = uploadVbo(cb.transVbo, mesh.transBuffer, mesh.transVertexCount)
                    cb.transCount = mesh.transVertexCount
                    directRebuilt++
                    submitted++
                    continue
                }
                // All other streaming chunks mesh asynchronously off the GL thread
                if (inFlightMeshKeys.add(bestKey)) {
                    val rev = (meshRevisions[bestKey] ?: 0) + 1
                    meshRevisions[bestKey] = rev
                    val mCx = chosen.cx
                    val mCy = bestCy
                    val mCz = chosen.cz
                    val worldRef = sim.world
                    meshExecutor.execute {
                        if (!worldRef.hasColumn(mCx, mCz)) {
                            inFlightMeshKeys.remove(bestKey)
                            return@execute
                        }
                        val mesh = VoxelMesher.buildChunkMesh(worldRef, mCx, mCy, mCz)
                        pendingMeshUploads.add(PendingMeshUpload(bestKey, mCx, mCy, mCz, rev, mesh))
                    }
                }
                submitted++
            }
            return
        }
        val dirtyArr = sim.world.dirty
        val cxCount = sim.world.chunksX
        val cyCount = sim.world.chunksY
        val czCount = sim.world.chunksZ
        var rebuilt = 0
        while (rebuilt < maxPerFrame) {
            var bestIdx = -1
            var bestCx = 0
            var bestCy = 0
            var bestCz = 0
            var bestDist = Float.POSITIVE_INFINITY
            for (cy in 0 until cyCount) {
                val centerY = sim.world.originY(cy) + 8f
                val dy = centerY - py
                for (cz in 0 until czCount) {
                    val centerZ = sim.world.originZ(cz) + 8f
                    val dz = centerZ - pz
                    for (cx in 0 until cxCount) {
                        val idx = sim.world.chunkIndex(cx, cy, cz)
                        if (idx >= dirtyArr.size || idx >= chunkBuffers.size || !dirtyArr[idx]) continue
                        val centerX = sim.world.originX(cx) + 8f
                        val dx = centerX - px
                        val distSq = dx * dx + dy * dy + dz * dz
                        if (distSq < bestDist) {
                            bestDist = distSq
                            bestIdx = idx
                            bestCx = cx
                            bestCy = cy
                            bestCz = cz
                        }
                    }
                }
            }
            if (bestIdx < 0) return
            dirtyArr[bestIdx] = false
            val mesh = VoxelMesher.buildChunkMesh(sim.world, bestCx, bestCy, bestCz)
            val cb = chunkBuffers[bestIdx]
            cb.opaqueVbo = uploadVbo(cb.opaqueVbo, mesh.opaqueBuffer, mesh.opaqueVertexCount)
            cb.opaqueCount = mesh.opaqueVertexCount
            cb.transVbo = uploadVbo(cb.transVbo, mesh.transBuffer, mesh.transVertexCount)
            cb.transCount = mesh.transVertexCount
            rebuilt++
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
        GLES30.glEnableVertexAttribArray(6)
        GLES30.glVertexAttribPointer(6, 1, GLES30.GL_FLOAT, false, stride, 44)
        GLES30.glEnableVertexAttribArray(7)
        GLES30.glVertexAttribPointer(7, 1, GLES30.GL_FLOAT, false, stride, 48)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    internal fun drawBatch(batch: DynamicVoxelBatch) {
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
        buf.position(11)
        GLES30.glEnableVertexAttribArray(6)
        GLES30.glVertexAttribPointer(6, 1, GLES30.GL_FLOAT, false, stride, buf)
        buf.position(12)
        GLES30.glEnableVertexAttribArray(7)
        GLES30.glVertexAttribPointer(7, 1, GLES30.GL_FLOAT, false, stride, buf)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vc)
        buf.position(0)
    }

    private fun lerp3(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
