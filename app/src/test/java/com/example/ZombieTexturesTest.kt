package com.example

import com.example.game.core.CddaTileId
import com.example.game.core.ZombieVariant
import com.example.game.render.ProceduralAtlasGenerator
import com.example.game.render.ZombieRigRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZombieTexturesTest {

    private val dedicatedZombieTiles: Set<Int> =
        (CddaTileId.ZOMBIE_SHAMBLER_FACE..CddaTileId.ZOMBIE_BONE_SPIKE).toSet() +
            (CddaTileId.ZOMBIE_SCREAMER_FACE..CddaTileId.ZOMBIE_SMOKER_COAL).toSet() +
            (CddaTileId.ZOMBIE_BOOMER_FACE..CddaTileId.ZOMBIE_NECRO_RUNE).toSet() +
            (CddaTileId.ZOMBIE_JUGG_FACE..CddaTileId.ZOMBIE_JUGG_PANTS).toSet()

    @Test
    fun allElevenZombieVariantsHaveUniqueDedicatedFaceTorsoSkinPantsAndAccentTextures() {
        val variants = ZombieVariant.entries
        assertEquals(12, variants.size)

        val faces = HashSet<Int>()
        val skins = HashSet<Int>()
        val shirts = HashSet<Int>()
        val pants = HashSet<Int>()
        val accents = HashSet<Int>()

        for (v in variants) {
            val primary = ZombieRigRenderer.paletteFor(v, 0)
            assertTrue("$v faceTile ${primary.faceTile} must be a dedicated zombie tile", primary.faceTile in dedicatedZombieTiles)
            assertTrue("$v skinTile ${primary.skinTile} must be a dedicated zombie tile", primary.skinTile in dedicatedZombieTiles)
            assertTrue("$v shirtTile ${primary.shirtTile} must be a dedicated zombie tile", primary.shirtTile in dedicatedZombieTiles)
            assertTrue("$v torsoSideTile ${primary.torsoSideTile} must be a dedicated zombie tile", primary.torsoSideTile in dedicatedZombieTiles)
            assertTrue("$v pantsTile ${primary.pantsTile} must be a dedicated zombie tile", primary.pantsTile in dedicatedZombieTiles)
            assertTrue("$v accentTile ${primary.accentTile} must be a dedicated zombie tile", primary.accentTile in dedicatedZombieTiles)

            faces.add(primary.faceTile)
            skins.add(primary.skinTile)
            shirts.add(primary.shirtTile)
            pants.add(primary.pantsTile)
            accents.add(primary.accentTile)

            // Every variant should produce 4 distinct seed variations while preserving its signature face & accent
            val seedPalettes = (0..3).map { seed -> ZombieRigRenderer.paletteFor(v, seed) }
            assertEquals("Expected 4 distinct palettes for $v", 4, seedPalettes.toSet().size)
            for (pal in seedPalettes) {
                assertEquals("$v must keep its signature face across seeds", primary.faceTile, pal.faceTile)
                assertEquals("$v must keep its signature accent across seeds", primary.accentTile, pal.accentTile)
                assertTrue("$v seed skin must use dedicated zombie tile", pal.skinTile in dedicatedZombieTiles)
                assertTrue("$v seed shirt must use dedicated zombie tile", pal.shirtTile in dedicatedZombieTiles)
                assertTrue("$v seed pants must use dedicated zombie tile", pal.pantsTile in dedicatedZombieTiles)
            }
        }

        assertEquals("All 12 zombie variants must have distinct face textures", 12, faces.size)
        assertEquals("All 12 zombie variants must have distinct primary skin textures", 12, skins.size)
        assertEquals("All 12 zombie variants must have distinct primary torso textures", 12, shirts.size)
        assertEquals("All 12 zombie variants must have distinct primary pants textures", 12, pants.size)
        assertEquals("All 12 zombie variants must have distinct accent/mutation textures", 12, accents.size)
    }

    @Test
    fun allDedicatedZombieTilesArePaintedOpaqueVisuallyDistinctAndNormalMapped() {
        val bundle = ProceduralAtlasGenerator.generatePixelBundle()
        val pixels = bundle.color
        val normals = bundle.normal
        val width = ProceduralAtlasGenerator.ATLAS_WIDTH
        val grid = ProceduralAtlasGenerator.GRID
        val tileSize = ProceduralAtlasGenerator.TILE_SIZE

        assertTrue("Zombie tile range must stay below 512 atlas limit", CddaTileId.LAST < 512)

        val tileHashes = HashMap<Long, Int>()
        for (tid in dedicatedZombieTiles.sorted()) {
            val tx = (tid % grid) * tileSize
            val ty = (tid / grid) * tileSize
            var opaque = 0
            var nonFlatNormals = 0
            val colors = HashSet<Int>()
            var hash = 1125899906842597L
            for (ly in 0 until tileSize) {
                for (lx in 0 until tileSize) {
                    val idx = (ty + ly) * width + (tx + lx)
                    val argb = pixels[idx]
                    val a = (argb ushr 24) and 0xFF
                    if (a >= 240) opaque++
                    colors.add(argb)
                    hash = hash * 31L + argb.toLong()

                    val n = normals[idx]
                    val nx = (n ushr 16) and 0xFF
                    val ny = (n ushr 8) and 0xFF
                    if (kotlin.math.abs(nx - 128) > 3 || kotlin.math.abs(ny - 128) > 3) {
                        nonFlatNormals++
                    }
                }
            }
            assertEquals("Zombie tile $tid should be fully opaque", 4096, opaque)
            assertTrue("Zombie tile $tid should have rich cel-shaded color detail (${colors.size})", colors.size >= 8)
            assertTrue("Zombie tile $tid should have baked normal-map relief ($nonFlatNormals)", nonFlatNormals >= 150)
            val prev = tileHashes.put(hash, tid)
            assertTrue("Zombie tile $tid duplicates tile $prev", prev == null)
        }
    }
}
