package com.example

import com.example.game.core.TileId
import com.example.game.render.ProceduralAtlasGenerator
import com.example.game.render.ProceduralAtlasNormalBaker
import com.example.game.render.VoxelShaders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class NormalMapAtlasTest {
    private val bundle by lazy { ProceduralAtlasGenerator.generatePixelBundle() }
    private val size = ProceduralAtlasGenerator.ATLAS_SIZE
    private val width = ProceduralAtlasGenerator.ATLAS_WIDTH
    private val height = ProceduralAtlasGenerator.ATLAS_HEIGHT
    private val tileSize = ProceduralAtlasGenerator.TILE_SIZE
    private val grid = ProceduralAtlasGenerator.GRID

    private fun tilePixels(pixels: IntArray, tileId: Int): IntArray {
        val tx = (tileId % grid) * tileSize
        val ty = (tileId / grid) * tileSize
        val out = IntArray(tileSize * tileSize)
        for (ly in 0 until tileSize) {
            val srcRow = (ty + ly) * size + tx
            System.arraycopy(pixels, srcRow, out, ly * tileSize, tileSize)
        }
        return out
    }

    private fun tileVariance(normalPixels: IntArray, tileId: Int): Float {
        val tile = tilePixels(normalPixels, tileId)
        var nonNeutral = 0
        var sumMag2 = 0f
        for (argb in tile) {
            val nx = ((argb ushr 16) and 0xFF) / 127.5f - 1f
            val ny = ((argb ushr 8) and 0xFF) / 127.5f - 1f
            val mag2 = nx * nx + ny * ny
            if (mag2 > 0.004f) nonNeutral++
            sumMag2 += mag2
        }
        return if (nonNeutral == 0) 0f else sumMag2 / tile.size
    }

    private fun unpackUniforms(glsl: String): Set<String> =
        Regex("""uniform\s+\w+\s+(\w+)\s*;""")
            .findAll(glsl)
            .map { it.groupValues[1] }
            .toSet()

    @Test
    fun bundleHasMatchingFullAtlasDimensions() {
        assertEquals(width * height, bundle.color.size)
        assertEquals(width * height, bundle.normal.size)
    }

    @Test
    fun allNormalTexelsAreOpaqueUnitVectorsWithPositiveZ() {
        val normals = bundle.normal
        for (i in normals.indices) {
            val argb = normals[i]
            val a = (argb ushr 24) and 0xFF
            assertEquals("Expected opaque alpha at index $i", 255, a)
            val nx = ((argb ushr 16) and 0xFF) / 127.5f - 1f
            val ny = ((argb ushr 8) and 0xFF) / 127.5f - 1f
            val nz = (argb and 0xFF) / 127.5f - 1f
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            assertTrue("Expected positive Z normal at index $i (nz=$nz)", nz > 0f)
            assertTrue("Expected unit-length normal at index $i (len=$len)", abs(len - 1f) < 0.08f)
        }
    }

    @Test
    fun excludedFlatTilesStayStrictlyNeutral() {
        val neutral = ProceduralAtlasNormalBaker.NEUTRAL_NORMAL_ARGB
        val excluded = buildList {
            add(TileId.VOID_CORE_OVERLAY)
            for (stage in 0..9) add(TileId.CRACK_BASE + stage)
            for (tid in TileId.SWATCH_WHITE..TileId.SWATCH_GLOW_GREEN) add(tid)
            for (tid in TileId.PAINTING_0..TileId.PAINTING_11) add(tid)
            add(TileId.REDSTONE_WIRE_OFF)
            add(TileId.REDSTONE_WIRE_ON)
            add(TileId.TNT_FLASH)
        }
        for (tileId in excluded) {
            val pixels = tilePixels(bundle.normal, tileId)
            val allNeutral = pixels.all { it == neutral }
            assertTrue("Excluded tile $tileId should remain strictly neutral (128,128,255)", allNeutral)
        }
    }

    @Test
    fun keyBlocksMobsDragonAndBossesHaveReliefVariance() {
        val reliefTiles = listOf(
            TileId.COBBLE,
            TileId.OAK_PLANKS,
            TileId.DIAMOND_ORE,
            TileId.FARMLAND,
            TileId.CRAFT_TABLE_SIDE,
            TileId.FUR_SHEEP,
            TileId.FUR_CHICKEN,
            TileId.FUR_COW,
            TileId.FUR_PARROT,
            TileId.FUR_FROG,
            TileId.DRAGON_SCALE,
            TileId.DRAGON_WING,
            TileId.BOSS_MOSS_HIDE,
            TileId.BOSS_IRON_PLATE,
            TileId.BOSS_TIDE_SCALE,
            TileId.BOSS_CINDER_CRUST,
            TileId.BOSS_VOID_CHITIN,
        )
        for (tileId in reliefTiles) {
            val variance = tileVariance(bundle.normal, tileId)
            assertTrue("Expected meaningful surface relief on tile $tileId, got variance=$variance", variance > 0.002f)
        }
    }

    @Test
    fun flatBakerInputProducesNeutralOutputAndRespectsOrientation() {
        val flat = FloatArray(width * height) { 0.5f }
        val flatNormals = ProceduralAtlasNormalBaker.bakeNormalPixels(flat)
        assertTrue(flatNormals.all { it == ProceduralAtlasNormalBaker.NEUTRAL_NORMAL_ARGB })

        // Ramp rising toward +x inside TileId.STONE (tile 0): normal should tilt toward -x (R < 128)
        val rampX = FloatArray(width * height) { 0.5f }
        val tx = (TileId.STONE % grid) * tileSize
        val ty = (TileId.STONE / grid) * tileSize
        for (ly in 0 until tileSize) for (lx in 0 until tileSize) {
            rampX[(ty + ly) * width + (tx + lx)] = lx / (tileSize - 1f)
        }
        val rampNormals = ProceduralAtlasNormalBaker.bakeNormalPixels(rampX)
        val center = rampNormals[(ty + 32) * width + (tx + 32)]
        val r = (center ushr 16) and 0xFF
        val g = (center ushr 8) and 0xFF
        assertTrue("Rising +x slope should tilt normal left (R < 128), got R=$r", r < 128)
        assertTrue("Pure x slope should keep G near neutral 128, got G=$g", abs(g - 128) <= 2)
    }

    @Test
    fun worldShaderUniformsIncludeNormalAtlasOnlyInFragmentShader() {
        val vertUniforms = unpackUniforms(VoxelShaders.WORLD_VERT)
        val fragUniforms = unpackUniforms(VoxelShaders.WORLD_FRAG)
        assertTrue(fragUniforms.contains("uNormalAtlas"))
        assertTrue(fragUniforms.contains("uNormalStrength"))
        assertFalse(vertUniforms.contains("uNormalAtlas"))
        assertFalse(vertUniforms.contains("uNormalStrength"))
        assertTrue(vertUniforms.intersect(fragUniforms).isEmpty())
        assertTrue(VoxelShaders.WORLD_FRAG.contains("dFdx("))
        assertTrue(VoxelShaders.WORLD_FRAG.contains("dFdy("))
    }
}
