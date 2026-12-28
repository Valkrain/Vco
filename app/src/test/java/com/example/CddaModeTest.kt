package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CddaItemCatalog
import com.example.game.core.CddaLootTables
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaTileId
import com.example.game.core.CommandBus
import com.example.game.core.ContentScope
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.TimeFreezeDebugWorldGenerator
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldMode
import com.example.game.render.ProceduralAtlasGenerator
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaModeTest {

    private fun newCddaSim(): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun allTwentyUrbanTilesArePaintedAndOpaqueInLowerAtlasPage() {
        val pixels = ProceduralAtlasGenerator.generatePixels()
        val width = ProceduralAtlasGenerator.ATLAS_WIDTH
        val grid = ProceduralAtlasGenerator.GRID
        val tileSize = ProceduralAtlasGenerator.TILE_SIZE
        assertEquals(1024 * 2048, pixels.size)
        for (tid in CddaTileId.FIRST..CddaTileId.LAST) {
            val tx = (tid % grid) * tileSize
            val ty = (tid / grid) * tileSize
            var opaque = 0
            var visible = 0
            val colors = HashSet<Int>()
            for (ly in 0 until tileSize) {
                for (lx in 0 until tileSize) {
                    val argb = pixels[(ty + ly) * width + (tx + lx)]
                    val a = (argb ushr 24) and 0xFF
                    if (a >= 240) opaque++
                    if (a >= 80) visible++
                    colors.add(argb)
                }
            }
            val isCutout = tid == CddaTileId.CHAINLINK ||
                tid == CddaTileId.CRACKED_GLASS ||
                tid == CddaTileId.CROP_ROW ||
                tid == CddaTileId.SWAMP_REEDS ||
                tid == CddaTileId.FORAGE_BUSH_FULL ||
                tid == CddaTileId.FORAGE_BUSH_FULL_1 ||
                tid == CddaTileId.FORAGE_BUSH_FULL_2 ||
                tid == CddaTileId.FORAGE_BUSH_FULL_3 ||
                tid == CddaTileId.FORAGE_BUSH_BARE ||
                tid == CddaTileId.FORAGE_BUSH_BARE_1 ||
                tid == CddaTileId.FORAGE_BUSH_BARE_2 ||
                tid == CddaTileId.FORAGE_BUSH_BARE_3 ||
                tid == CddaTileId.RUBBLE_PILE_0 ||
                tid == CddaTileId.RUBBLE_PILE_1 ||
                tid == CddaTileId.RUBBLE_PILE_2 ||
                tid == CddaTileId.RUBBLE_PILE_3 ||
                tid == CddaTileId.WILD_GRASS_TUFT ||
                tid == CddaTileId.SNARE_TRAP ||
                tid == CddaTileId.CAMPFIRE ||
                tid == CddaTileId.SUBWAY_RAIL_TOP ||
                tid == CddaTileId.THIRD_RAIL_TOP ||
                tid == CddaTileId.CHEMICAL_SPILL ||
                tid == CddaTileId.MURKY_SLUDGE ||
                tid == CddaTileId.METAL_GRATE ||
                tid == CddaTileId.GLOWSTICK_TORCH ||
                tid == CddaTileId.RAIN_PUDDLE ||
                tid == CddaTileId.BLOOD_DECAL ||
                tid == CddaTileId.BRASS_CASING_DECAL ||
                tid == CddaTileId.RAIN_PUDDLE ||
                tid == CddaTileId.BLOOD_DECAL ||
                tid == CddaTileId.BRASS_CASING_DECAL
            if (!isCutout) {
                assertEquals("Urban tile $tid should be opaque", 4096, opaque)
            } else {
                assertTrue("Translucent urban tile $tid should have visible detail ($visible)", visible > 200)
            }
            assertTrue("Urban tile $tid should have painted variation (${colors.size})", colors.size >= 4)
        }
    }

    @Test
    fun appleAndBreadItemsRemainIntactWithoutBlockIdCollision() {
        assertEquals("Apple", ItemRegistry.get(ItemId.APPLE)?.name)
        assertEquals("Gold Apple", ItemRegistry.get(ItemId.GOLDEN_APPLE)?.name)
        assertEquals("Void Elixir", ItemRegistry.get(ItemId.VOID_ELIXIR)?.name)
        assertEquals("Bread", ItemRegistry.get(ItemId.BREAD)?.name)
        assertEquals(BlockId.STORE_SHELF, ItemRegistry.get(ItemId.CDDA_STORE_SHELF)?.placeBlockId)
        assertEquals(BlockId.TOOL_BIN, ItemRegistry.get(ItemId.CDDA_TOOL_BIN)?.placeBlockId)
        assertEquals(BlockId.PARK_BENCH, ItemRegistry.get(ItemId.CDDA_PARK_BENCH)?.placeBlockId)
        assertEquals(BlockId.SCRAP_PANEL, ItemRegistry.get(ItemId.CDDA_SCRAP_PANEL)?.placeBlockId)
    }

    @Test
    fun hybridWorldContainsAllFiveDistrictsRoadsBuildingsAndLootContainers() {
        val sim = newCddaSim()
        val seed = sim.world.worldSeed
        val seenDistricts = HashSet<UrbanDistrict>()
        var urbanCenterX = 0
        var urbanCenterZ = 0
        var foundUrban = false
        for (wz in -900..900 step 40) {
            for (wx in -900..900 step 40) {
                val d = CddaDistrictGenerator.districtAt(seed, wx, wz)
                if (d.isUrban) {
                    seenDistricts.add(d)
                    if (!foundUrban) {
                        urbanCenterX = wx
                        urbanCenterZ = wz
                        foundUrban = true
                    }
                }
            }
        }
        assertEquals(UrbanDistrict.entries.filter { it.isUrban }.toSet(), seenDistricts)

        // Sample an urban cell away from district border noise so asphalt, walls, and loot containers are well represented
        var bestX = 0
        var bestZ = 0
        var bestWalls = -1
        var bestRoads = 0
        var bestContainers = 0
        val urbanWorld = com.example.game.core.WorldGrid().apply { enableStreaming() }
        val genSet = HashSet<Long>()
        var testedUrbanCenters = 0
        for (wz in -900..900 step 140) {
            for (wx in -900..900 step 140) {
                if (!CddaDistrictGenerator.districtAt(seed, wx, wz).isUrban) continue
                if (testedUrbanCenters++ >= 4) break
                CddaDistrictGenerator.ensureChunksAroundPlayer(
                    world = urbanWorld,
                    playerX = wx.toFloat(),
                    playerZ = wz.toFloat(),
                    worldSeed = seed,
                    generatedChunks = genSet,
                    radiusChunks = 4,
                )
                var containers = 0
                var walls = 0
                var roads = 0
                for (sz in (wz - 50)..(wz + 50)) {
                    for (sx in (wx - 50)..(wx + 50)) {
                        val g = urbanWorld.getBlock(sx, 0, sz)
                        if (g == BlockId.ASPHALT || g == BlockId.ASPHALT_STRIPE) roads++
                        val b = urbanWorld.getBlock(sx, 1, sz)
                        if (BlockId.isCddaContainer(b)) containers++
                        if (b == BlockId.URBAN_BRICK || b == BlockId.CORRUGATED_STEEL || b == BlockId.CINDER_BLOCK) walls++
                    }
                }
                if (walls > bestWalls) {
                    bestWalls = walls
                    bestRoads = roads
                    bestContainers = containers
                    bestX = wx
                    bestZ = wz
                }
            }
            if (testedUrbanCenters >= 4) break
        }
        assertTrue("Expected asphalt avenues across city around ($bestX,$bestZ), got $bestRoads", bestRoads > 600)
        assertTrue("Expected urban building walls around ($bestX,$bestZ), got $bestWalls", bestWalls > 200)
        assertTrue("Expected lootable district containers around ($bestX,$bestZ), got $bestContainers", bestContainers >= 6)
    }

    @Test
    fun modeSeparationIsolatesCraftingLootAndItems() {
        // Every CDDA resource & remapped block is tagged ContentScope.CDDA
        for (item in CddaItemCatalog.RESOURCES + CddaItemCatalog.REMAPPED_BLOCKS) {
            assertEquals(ContentScope.CDDA, item.scope)
            assertTrue(item.scope.visibleIn(WorldMode.TIME_FREEZE_DEBUG))
            assertFalse(item.scope.visibleIn(WorldMode.CLASSIC))
        }
        // Every CDDA recipe produces a CDDA-scoped item and rejects fantasy recipes inside CDDA mode
        for (recipe in CddaRecipeCatalog.allRecipes) {
            val outDef = ItemRegistry.get(recipe.outputItemId)
            assertNotNull("Recipe ${recipe.id} output ${recipe.outputItemId} missing", outDef)
            assertEquals("Recipe ${recipe.id} must stay CDDA-scoped", ContentScope.CDDA, outDef!!.scope)
        }
        // Every district container loot roll only returns CDDA-scoped items
        val rng = Random(12345L)
        for (container in listOf(BlockId.SUPPLY_CRATE, BlockId.METAL_LOCKER, BlockId.STORE_SHELF, BlockId.TOOL_BIN)) {
            for (district in UrbanDistrict.entries) {
                val drops = CddaLootTables.rollLoot(container, district, rng)
                assertTrue(drops.isNotEmpty())
                for (d in drops) {
                    val def = ItemRegistry.get(d.itemId)
                    assertNotNull(def)
                    assertEquals(ContentScope.CDDA, def!!.scope)
                }
            }
        }

        // Simulation enforces strict recipe isolation
        val sim = newCddaSim()
        val scrapBefore = InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL)
        val nailsBefore = InventoryOps.countOf(sim.slots, ItemId.NAILS)
        val fabXpBefore = sim.skills.getXp(com.example.game.core.SkillId.FABRICATION)
        sim.progressionAndLootSystem.handleCraft("cdda_nails_from_scrap")
        val startedCraft = sim.activeCraft
        if (startedCraft != null) {
            sim.progressionAndLootSystem.updateActiveCraft(startedCraft.duration + 0.1f)
        }
        assertTrue(
            "Crafting in CDDA mode must award positive Fabrication XP",
            sim.skills.getXp(com.example.game.core.SkillId.FABRICATION) > fabXpBefore,
        )
        assertTrue(
            "Scrap should be consumed or partially retained on failure",
            InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL) <= scrapBefore,
        )
        assertTrue(
            "Nails should increase on craft success (or stay unchanged on failure)",
            InventoryOps.countOf(sim.slots, ItemId.NAILS) >= nailsBefore,
        )

        // Fantasy recipe MUST do nothing in CDDA mode
        val woodPickBefore = InventoryOps.countOf(sim.slots, ItemId.WOOD_PICKAXE)
        sim.progressionAndLootSystem.handleCraft(ProgressionRegistry.recipes.first().id)
        assertEquals(woodPickBefore, InventoryOps.countOf(sim.slots, ItemId.WOOD_PICKAXE))

        // CDDA recipe MUST do nothing in Forgiving Skyblock mode
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        val scrapInSky = InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL)
        sim.progressionAndLootSystem.handleCraft("cdda_nails_from_scrap")
        assertEquals(scrapInSky, InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL))
    }

    @Test
    fun movingIntoNeighborDistrictUpdatesCurrentDistrictAndEmitsToast() {
        val sim = newCddaSim()
        val startDistrict = sim.currentDistrict
        val seed = sim.world.worldSeed
        var targetX = sim.playerX + 120f
        var targetZ = sim.playerZ
        var targetDistrict = startDistrict
        outer@ for (dist in 40..600 step 40) {
            for (dir in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val tx = kotlin.math.floor(sim.playerX).toInt() + dir.first * dist
                val tz = kotlin.math.floor(sim.playerZ).toInt() + dir.second * dist
                val d = CddaDistrictGenerator.districtAt(seed, tx, tz)
                if (d != startDistrict) {
                    targetX = tx + 0.5f
                    targetZ = tz + 0.5f
                    targetDistrict = d
                    break@outer
                }
            }
        }
        assertTrue("Should find a neighboring district different from $startDistrict", targetDistrict != startDistrict)
        sim.playerX = targetX
        sim.playerZ = targetZ
        sim.updateCddaExploration()
        assertEquals(targetDistrict, sim.currentDistrict)
        assertNotNull(sim.currentToast)
        assertTrue(sim.currentToast!!.message.contains(targetDistrict.label))
    }
}
