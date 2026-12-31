package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.game.HudDrawer
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.OvermapBlueprint
import com.example.game.core.OvermapHudSnapshot
import com.example.game.core.OvermapSectorKey
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.OvermapState
import com.example.game.core.OvermapVisibility
import com.example.game.core.OvermapZTier
import com.example.game.core.SaveSnapshot
import com.example.game.core.TouchSettings
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.ui.DrawerHost
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CddaOvermapAndSubsurfaceTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun newCddaSim(seed: Long = 424242L): Pair<GameSimulation, MutableList<SaveSnapshot>> {
        val saves = mutableListOf<SaveSnapshot>()
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val input = InputState().apply {
            simPaused = false
            inTitleDiorama = false
            inPauseMenu = false
        }
        val sim = GameSimulation(
            input = input,
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = { saves += it },
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.inPauseMenu = false
        sim.step(0.05f)
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.corpses.clear()
        return sim to saves
    }

    private fun ensureTileLoaded(sim: GameSimulation, omX: Int, omZ: Int) {
        val minCx = CddaDistrictGenerator.floorDiv(OvermapBlueprint.tileOriginX(omX), WorldGrid.CHUNK_SIZE)
        val maxCx = CddaDistrictGenerator.floorDiv(OvermapBlueprint.tileOriginX(omX) + OvermapBlueprint.SECTOR_SIZE - 1, WorldGrid.CHUNK_SIZE)
        val minCz = CddaDistrictGenerator.floorDiv(OvermapBlueprint.tileOriginZ(omZ), WorldGrid.CHUNK_SIZE)
        val maxCz = CddaDistrictGenerator.floorDiv(OvermapBlueprint.tileOriginZ(omZ) + OvermapBlueprint.SECTOR_SIZE - 1, WorldGrid.CHUNK_SIZE)
        for (cz in minCz..maxCz) {
            for (cx in minCx..maxCx) {
                CddaDistrictGenerator.generateChunkColumn(sim.world, cx, cz, sim.world.worldSeed)
            }
        }
    }

    @Test
    fun verticalWorldBoundsSupportDeepSubsurfaceAndTallStructuresWithoutBreakingOtherModes() {
        val (cddaSim, _) = newCddaSim()
        assertEquals(WorldGrid.CDDA_CHUNKS_Y, cddaSim.world.chunksY)
        assertEquals(WorldGrid.CDDA_MIN_Y, cddaSim.world.minY)
        assertEquals(55, cddaSim.world.maxY)

        cddaSim.initNewWorld(WorldMode.TRADITIONAL, saveNow = false, worldSeed = 777L)
        assertEquals(WorldGrid.TRADITIONAL_CHUNKS_Y, cddaSim.world.chunksY)
        assertEquals(WorldGrid.TRADITIONAL_MIN_Y, cddaSim.world.minY)

        cddaSim.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        assertEquals(WorldGrid.CHUNKS_Y, cddaSim.world.chunksY)
        assertEquals(WorldGrid.WORLD_MIN_Y, cddaSim.world.minY)
    }

    @Test
    fun overmapBlueprintIsDeterministicRespectsRarityCapsAndKeepsManholesOffAsphalt() {
        val seed = 987654321L
        val a = OvermapBlueprint.tileAt(seed, 3, -5)
        val b = OvermapBlueprint.tileAt(seed, 3, -5)
        assertEquals(a, b)

        // Scan 16x16 macro-region [0..15, 0..15]
        val macroTiles = mutableListOf<com.example.game.core.OvermapTile>()
        for (oz in 0 until OvermapBlueprint.MACRO_REGION_SIZE) {
            for (ox in 0 until OvermapBlueprint.MACRO_REGION_SIZE) {
                macroTiles += OvermapBlueprint.tileAt(seed, ox, oz)
            }
        }
        val labCount = macroTiles.count { it.special == OvermapSpecialKind.SCIENCE_LAB }
        val bunkerCount = macroTiles.count { it.special == OvermapSpecialKind.MILITARY_BUNKER }
        val hospitalCount = macroTiles.count { it.special == OvermapSpecialKind.HOSPITAL }
        val radioCount = macroTiles.count { it.special == OvermapSpecialKind.RADIO_TOWER }

        assertTrue("Science lab <= 1 per 16x16 macro-region (got $labCount)", labCount <= 1)
        assertTrue("Bunkers 1..2 per 16x16 macro-region (got $bunkerCount)", bunkerCount in 1..2)
        assertTrue("Hospitals <= 2 per 16x16 macro-region (got $hospitalCount)", hospitalCount <= 2)
        assertTrue("Radio towers <= 3 per 16x16 macro-region (got $radioCount)", radioCount <= 3)

        val manholeTiles = OvermapBlueprint.scanRegion(seed, 0, 0, 10).filter { it.hasManhole }
        assertTrue("Urban scan should contain manholes", manholeTiles.isNotEmpty())
        for (t in manholeTiles) {
            val (mx, mz) = OvermapBlueprint.manholeWorldPos(t.omX, t.omZ)
            assertFalse("Manhole ($mx,$mz) must not spawn on asphalt road", CddaDistrictGenerator.isRoadAt(seed, mx, mz))
        }
    }

    @Test
    fun subsurfaceGeneratorCarvesMetroSubwayBunkersLabsAndManholeShafts() {
        val (sim, _) = newCddaSim(seed = 55555L)
        val region = OvermapBlueprint.scanRegion(sim.world.worldSeed, 0, 0, 16)

        val station = region.first { it.isSubwayStation }
        ensureTileLoaded(sim, station.omX, station.omZ)
        var railCount = 0
        val ox0 = OvermapBlueprint.tileOriginX(station.omX)
        val oz0 = OvermapBlueprint.tileOriginZ(station.omZ)
        for (z in oz0 until oz0 + OvermapBlueprint.SECTOR_SIZE) {
            for (x in ox0 until ox0 + OvermapBlueprint.SECTOR_SIZE) {
                for (y in -15..-10) {
                    if (sim.world.getBlock(x, y, z) == BlockId.SUBWAY_RAIL) {
                        railCount++
                        assertFalse(BlockRegistry.isSolid(sim.world.getBlock(x, y + 1, z)))
                        assertFalse(BlockRegistry.isSolid(sim.world.getBlock(x, y + 2, z)))
                        assertFalse(BlockRegistry.isSolid(sim.world.getBlock(x, y + 3, z)))
                    }
                }
            }
        }
        assertTrue("Subway station should place rails with 3-block clearance", railCount > 0)

        val bunker = region.first { it.special == OvermapSpecialKind.MILITARY_BUNKER }
        ensureTileLoaded(sim, bunker.omX, bunker.omZ)
        var bunkerDoorFound = false
        var bunkerLootFound = false
        val bx0 = OvermapBlueprint.tileOriginX(bunker.omX)
        val bz0 = OvermapBlueprint.tileOriginZ(bunker.omZ)
        for (z in bz0 until bz0 + OvermapBlueprint.SECTOR_SIZE) {
            for (x in bx0 until bx0 + OvermapBlueprint.SECTOR_SIZE) {
                for (y in -24..-16) {
                    val blk = sim.world.getBlock(x, y, z)
                    if (blk == BlockId.BUNKER_DOOR) bunkerDoorFound = true
                    if (blk == BlockId.SECURITY_SAFE || blk == BlockId.SUPPLY_CRATE) bunkerLootFound = true
                }
            }
        }
        assertTrue("Military bunker must generate BUNKER_DOOR", bunkerDoorFound)
        assertTrue("Military bunker must generate SECURITY_SAFE or SUPPLY_CRATE", bunkerLootFound)

        val lab = region.first { it.special == OvermapSpecialKind.SCIENCE_LAB }
        ensureTileLoaded(sim, lab.omX, lab.omZ)
        var labDeepAir = false
        var terminalOrChem = false
        val lx0 = OvermapBlueprint.tileOriginX(lab.omX)
        val lz0 = OvermapBlueprint.tileOriginZ(lab.omZ)
        for (z in lz0 until lz0 + OvermapBlueprint.SECTOR_SIZE) {
            for (x in lx0 until lx0 + OvermapBlueprint.SECTOR_SIZE) {
                for (y in -39..-26) {
                    val blk = sim.world.getBlock(x, y, z)
                    if (blk == BlockId.AIR) labDeepAir = true
                    if (blk == BlockId.CHEMICAL_SPILL || blk == BlockId.COMPUTER_TERMINAL) terminalOrChem = true
                }
            }
        }
        assertTrue("Science lab must carve deep Z-2 chambers", labDeepAir)
        assertTrue("Science lab must place lab terminals or chemical hazards", terminalOrChem)

        val sewerTile = region.first { it.hasManhole }
        ensureTileLoaded(sim, sewerTile.omX, sewerTile.omZ)
        val (mx, mz) = OvermapBlueprint.manholeWorldPos(sewerTile.omX, sewerTile.omZ)
        val surfY = CddaDistrictGenerator.surfaceYAt(sim.world.worldSeed, mx, mz)
        assertEquals(BlockId.MANHOLE_HATCH, sim.world.getBlock(mx, surfY, mz))
        assertEquals(BlockId.LADDER, sim.world.getBlock(mx, surfY - 1, mz))
    }

    @Test
    fun flashlightBatteryDrainsOnlyWhenFlowingAndHazardsAndTraversalWork() {
        val (sim, _) = newCddaSim(seed = 123456L)
        sim.slots[0] = InventorySlot(ItemId.FLASHLIGHT, 1, durability = 10)
        sim.selectedHotbarIndex = 0
        assertTrue(sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.FLASHLIGHT))
        assertTrue(sim.flashlightOn)

        // Frozen steps (no movement, no wait) must NOT drain battery
        for (i in 0 until 80) {
            sim.step(0.05f)
        }
        assertEquals(10, sim.slots[0].durability)

        // Flowing time via waitHeld must drain 1% per 1.8s
        sim.input.waitHeld = true
        for (i in 0 until 40) { // 2.0s
            sim.step(0.05f)
        }
        sim.input.waitHeld = false
        assertEquals(9, sim.slots[0].durability)

        // Depleting battery turns flashlight OFF automatically
        sim.slots[0] = InventorySlot(ItemId.FLASHLIGHT, 1, durability = 1)
        sim.input.waitHeld = true
        for (i in 0 until 45) {
            sim.step(0.05f)
        }
        sim.input.waitHeld = false
        assertEquals(0, sim.slots[0].durability)
        assertFalse(sim.flashlightOn)

        // Manhole hatch opens/closes passability
        val hx = kotlin.math.floor(sim.playerX).toInt() + 1
        val hz = kotlin.math.floor(sim.playerZ).toInt()
        val hy = kotlin.math.floor(sim.playerY).toInt()
        sim.world.setBlock(hx, hy, hz, BlockId.MANHOLE_HATCH)
        assertTrue(sim.isBlockSolidForMovement(hx, hy, hz))
        sim.redstoneAndUtilitySystem.toggleManhole(hx, hy, hz)
        assertFalse(sim.isBlockSolidForMovement(hx, hy, hz))

        // Dark-zone stealth radius comparison underground (enclosed stone box blocks sky light)
        val ux = kotlin.math.floor(sim.playerX).toInt()
        val uz = kotlin.math.floor(sim.playerZ).toInt()
        for (dz in -4..4) {
            for (dx in -4..4) {
                for (y in -22..-16) {
                    val isInterior = dx in -2..2 && dz in -2..2 && y in -20..-18
                    sim.world.setBlock(ux + dx, y, uz + dz, if (isInterior) BlockId.AIR else BlockId.STONE)
                }
            }
        }
        sim.playerY = -20f
        sim.slots[0] = InventorySlot()
        val darkVis = sim.zombieAndStealthSystem.computePlayerVisibilityRadius()
        sim.slots[0] = InventorySlot(ItemId.GLOWSTICK, 1)
        val glowVis = sim.zombieAndStealthSystem.computePlayerVisibilityRadius()
        sim.slots[0] = InventorySlot(ItemId.FLASHLIGHT, 1, durability = 50)
        sim.flashlightOn = true
        val flashVis = sim.zombieAndStealthSystem.computePlayerVisibilityRadius()
        assertTrue("Dark < Glowstick < Flashlight ($darkVis < $glowVis < $flashVis)", darkVis < glowVis && glowVis < flashVis)
    }

    @Test
    fun elevationScoutingMapItemsPersistenceAndCompassWaypointSyncWorkEndToEnd() {
        val (sim, saves) = newCddaSim(seed = 808080L)
        val startOmX = OvermapBlueprint.worldToOvermapX(kotlin.math.floor(sim.playerX).toInt())
        val startOmZ = OvermapBlueprint.worldToOvermapZ(kotlin.math.floor(sim.playerZ).toInt())
        assertEquals(OvermapVisibility.VISITED, sim.overmapState.visibilityAt(startOmX, startOmZ, OvermapZTier.SURFACE))

        // Climbing to Y >= 16 expands scouting radius cleanly
        val beforeSurfaceExplored = sim.overmapState.exploredCount(OvermapZTier.SURFACE, includeScouted = true)
        sim.playerY = 18f
        sim.updateOvermapScouting(announceElevation = false)
        val afterClimbExplored = sim.overmapState.exploredCount(OvermapZTier.SURFACE, includeScouted = true)
        assertTrue("High elevation should scout extra sectors ($afterClimbExplored > $beforeSurfaceExplored)", afterClimbExplored > beforeSurfaceExplored)

        // Map items reveal respective Z-tiers and consume item
        sim.slots[2] = InventorySlot(ItemId.METRO_MAP, 1)
        sim.slots[3] = InventorySlot(ItemId.LAB_BLUEPRINT, 1)
        assertTrue(sim.scavengerItemsHandler.tryUseMapItem(ItemId.METRO_MAP, 2))
        assertTrue(sim.slots[2].isEmpty)
        assertTrue(sim.overmapState.exploredCount(OvermapZTier.SHALLOW_SUB, includeScouted = true) > 10)

        assertTrue(sim.scavengerItemsHandler.tryUseMapItem(ItemId.LAB_BLUEPRINT, 3))
        assertTrue(sim.slots[3].isEmpty)
        assertTrue(sim.overmapState.exploredCount(OvermapZTier.DEEP_SUB, includeScouted = true) > 10)

        // Waypoint & Note + Compass HUD sync
        val targetOmX = startOmX + 4
        val targetOmZ = startOmZ - 2
        sim.commands.post(GameCommand.SetOvermapWaypoint(targetOmX, targetOmZ, OvermapZTier.DEEP_SUB, "Lab Alpha"))
        sim.commands.post(GameCommand.AddOvermapNote(targetOmX, targetOmZ, OvermapZTier.DEEP_SUB, "Acid Wing", 0xFF22D3EEL))
        sim.step(0.05f)

        val compass = sim.redstoneAndUtilitySystem.compassHudState()
        assertTrue("Compass HUD should show when CDDA waypoint active", compass.visible)
        assertEquals("Lab Alpha", compass.targetLabel)
        assertTrue(compass.distanceBlocks > 20)

        // Persist ;OMAP= into SaveSnapshot and reload into a fresh simulation
        sim.flushSaveNow()
        val snap = saves.last()
        assertTrue("Save blob must embed ;OMAP=", snap.meta.skillsBlob.contains(";OMAP="))

        val (sim2, _) = newCddaSim(seed = 1L)
        sim2.applyLoadedWorld(
            WorldLoadPayload(
                isNewWorld = false,
                meta = snap.meta,
                chunks = emptyList(),
                slots = snap.slots.mapIndexedNotNull { idx, s -> if (s.isEmpty) null else idx to s },
                bossProgress = snap.bossProgress,
            ),
        )
        assertEquals("Lab Alpha", sim2.overmapState.activeWaypoint?.label)
        assertEquals("Acid Wing", sim2.overmapState.noteAt(targetOmX, targetOmZ, OvermapZTier.DEEP_SUB)?.label)
        assertTrue(sim2.overmapState.exploredCount(OvermapZTier.DEEP_SUB, includeScouted = true) > 10)
    }

    @Test
    fun tacticalOvermapDrawerRendersInBiomesSlotAndDispatchesCommands() {
        val sent = mutableListOf<GameCommand>()
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            worldSeed = 424242L,
            overmap = OvermapHudSnapshot(
                currentOmX = 1,
                currentOmZ = -1,
                currentZTier = OvermapZTier.SURFACE,
                visibilityBySector = mapOf(
                    OvermapSectorKey(1, -1, OvermapZTier.SURFACE) to OvermapVisibility.VISITED,
                    OvermapSectorKey(2, -1, OvermapZTier.SURFACE) to OvermapVisibility.SCOUTED,
                ),
                visitedSurfaceCount = 1,
                visitedSubsurfaceCount = 0,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                DrawerHost(
                    drawer = HudDrawer.BIOMES,
                    hud = hud,
                    touchSettings = TouchSettings(),
                    onUpdateTouchSettings = {},
                    onOpenCustomizeControls = {},
                    onCommand = { sent += it },
                    onClose = {},
                )
            }
        }

        composeTestRule.onNodeWithText("TACTICAL OVERMAP").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tactical_overmap_drawer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_overmap_tier_1")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_overmap_tier_2")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_overmap_tier_0").performClick()

        composeTestRule.onNodeWithTag("overmap_cell_2_-1")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("input_overmap_note")
            .performScrollTo()
            .performClick()
        composeTestRule.onNodeWithTag("input_overmap_note")
            .performTextInput("Depot")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_overmap_save_note")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_overmap_set_waypoint")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(sent.any { it is GameCommand.AddOvermapNote && it.omX == 2 && it.omZ == -1 && it.label == "Depot" })
        assertTrue(sent.any { it is GameCommand.SetOvermapWaypoint && it.omX == 2 && it.omZ == -1 })
    }
}
