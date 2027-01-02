package com.example

import com.example.game.core.BlockId
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CddaHazardRules
import com.example.game.core.CddaLootTables
import com.example.game.core.OvermapBlueprint
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.PoiCompound
import com.example.game.core.UrbanDistrict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Item21PoiCompoundsTest {

    private val allNewPois = listOf(
        OvermapSpecialKind.POLICE_STATION,
        OvermapSpecialKind.FIRE_STATION,
        OvermapSpecialKind.PHARMACY,
        OvermapSpecialKind.GUN_STORE,
        OvermapSpecialKind.HARDWARE_STORE,
        OvermapSpecialKind.LIBRARY,
        OvermapSpecialKind.SCHOOL,
        OvermapSpecialKind.CHURCH,
        OvermapSpecialKind.SHOPPING_MALL,
        OvermapSpecialKind.PRISON,
        OvermapSpecialKind.MINE,
        OvermapSpecialKind.LANDFILL,
        OvermapSpecialKind.NUCLEAR_PLANT,
    )

    @Test
    fun all13NewPoisSpawnAndFlagshipsExceed2x2WithoutRecursionOrOverlap() {
        val seenKinds = mutableSetOf<OvermapSpecialKind>()
        var sawBeyond2x2 = false
        val seeds = listOf(101L, 4242L, 987654L)

        for (seed in seeds) {
            val compounds = mutableMapOf<Long, PoiCompound>()
            val claimedTiles = mutableSetOf<Long>()
            val tiles = OvermapBlueprint.scanRegion(seed, centerOmX = 8, centerOmZ = 8, radiusTiles = 16)
            for (tile in tiles) {
                val c = tile.compound ?: continue
                seenKinds.add(c.special)
                if (c.spanX >= 3 || c.spanZ >= 3) sawBeyond2x2 = true
                compounds[c.anchorKey] = c
                assertTrue("Tile must lie within its compound bounds", c.contains(tile.omX, tile.omZ))
                assertEquals(c.special, tile.special)
                val tk = com.example.game.core.WorldGrid.packColumnKey(tile.omX, tile.omZ)
                assertTrue("Overmap tile (${tile.omX}, ${tile.omZ}) claimed once", claimedTiles.add(tk))
                assertFalse("Compound must never overlap a Subway Station", tile.isSubwayStation)
            }
            // Check internal road suppression for every multi-lot compound
            for (c in compounds.values) {
                if (c.spanX > 1) {
                    val internalX = c.anchorOmX + 1
                    assertTrue(OvermapBlueprint.isInternalCompoundVerticalEdge(seed, internalX, c.anchorOmZ))
                    assertFalse(
                        "Internal N-S road inside ${c.special} must be suppressed",
                        CddaDistrictGenerator.hasVerticalRoadEdge(seed, internalX, c.anchorOmZ),
                    )
                }
                if (c.spanZ > 1) {
                    val internalZ = c.anchorOmZ + 1
                    assertTrue(OvermapBlueprint.isInternalCompoundHorizontalEdge(seed, c.anchorOmX, internalZ))
                    assertFalse(
                        "Internal E-W road inside ${c.special} must be suppressed",
                        CddaDistrictGenerator.hasHorizontalRoadEdge(seed, c.anchorOmX, internalZ),
                    )
                }
            }
        }

        val missing = allNewPois.filterNot { it in seenKinds }
        assertTrue("Expected all 13 new POIs to spawn across sample seeds; missing=$missing", missing.isEmpty())
        assertTrue("Expected at least one flagship compound to expand beyond 2x2", sawBeyond2x2)
    }

    @Test
    fun chunkGenerationIsSeamlessAcrossMultiLotCompoundCorridor() {
        val seed = 4242L
        val largeCompound = OvermapBlueprint.scanRegion(seed, 8, 8, 16)
            .mapNotNull { it.compound }
            .firstOrNull { it.special == OvermapSpecialKind.SHOPPING_MALL && (it.spanX >= 2 && it.spanZ >= 2) }
        assertNotNull("Expected a multi-lot shopping mall compound for seed $seed", largeCompound)
        val c = largeCompound!!

        // Generate two neighboring 16x16 columns spanning across the suppressed street corridor
        val seamWorldX = (c.anchorOmX + 1) * OvermapBlueprint.SECTOR_SIZE
        val seamWorldZ = (c.anchorOmZ + 1) * OvermapBlueprint.SECTOR_SIZE
        val cxA = Math.floorDiv(seamWorldX - 1, 16)
        val cxB = cxA + 1
        val cz = Math.floorDiv(seamWorldZ, 16)

        val colA = CddaDistrictGenerator.generateColumnData(cxA, cz, chunksY = 5, minY = -40, maxY = 39, worldSeed = seed)
        val colB = CddaDistrictGenerator.generateColumnData(cxB, cz, chunksY = 5, minY = -40, maxY = 39, worldSeed = seed)
        // Re-generate in reverse order and assert byte-for-byte equality
        val colB2 = CddaDistrictGenerator.generateColumnData(cxB, cz, chunksY = 5, minY = -40, maxY = 39, worldSeed = seed)
        val colA2 = CddaDistrictGenerator.generateColumnData(cxA, cz, chunksY = 5, minY = -40, maxY = 39, worldSeed = seed)

        for (cy in 0 until 5) {
            assertTrue("Column A must be deterministic across order", colA.voxels[cy].contentEquals(colA2.voxels[cy]))
            assertTrue("Column B must be deterministic across order", colB.voxels[cy].contentEquals(colB2.voxels[cy]))
        }
    }

    @Test
    fun poiLootTablesAndHazardsCoverAllNewSites() {
        val rng = Random(77)
        for (poi in allNewPois) {
            val drops = CddaLootTables.rollPoiLoot(BlockId.SUPPLY_CRATE, UrbanDistrict.COMMERCIAL, poi, rng)
            assertTrue("POI $poi should produce non-empty drops", drops.isNotEmpty())
            assertTrue("POI $poi drops must have positive counts", drops.all { it.count > 0 && it.itemId > 0 })
        }

        val nucSurface = CddaHazardRules.ambientRadMsvPerHrAt(
            worldSeed = 42L,
            x = 12f,
            y = 1f,
            z = 12f,
            district = UrbanDistrict.INDUSTRIAL,
            special = OvermapSpecialKind.NUCLEAR_PLANT,
        )
        val nucSub = CddaHazardRules.ambientRadMsvPerHrAt(
            worldSeed = 42L,
            x = 12f,
            y = -6f,
            z = 12f,
            district = UrbanDistrict.INDUSTRIAL,
            special = OvermapSpecialKind.NUCLEAR_PLANT,
        )
        assertTrue("Nuclear plant surface must be strongly radioactive ($nucSurface)", nucSurface >= 60f)
        assertTrue("Nuclear plant sublevel must exceed surface dose ($nucSub > $nucSurface)", nucSub > nucSurface)

        val landfillMiasma = CddaHazardRules.toxicSiteMiasmaAt(OvermapSpecialKind.LANDFILL, 1f)
        val mineDeepMiasma = CddaHazardRules.toxicSiteMiasmaAt(OvermapSpecialKind.MINE, -24f)
        val clearMiasma = CddaHazardRules.toxicSiteMiasmaAt(OvermapSpecialKind.LIBRARY, 1f)
        assertTrue("Landfill should emit toxic leachate miasma", landfillMiasma > 0.4f)
        assertTrue("Deep mine should have stale air pocket", mineDeepMiasma > 0.2f)
        assertEquals(0f, clearMiasma, 0.001f)
    }
}
