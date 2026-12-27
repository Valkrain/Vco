package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.game.HudDrawer
import com.example.game.core.ArmorSlot
import com.example.game.core.BlueprintPlacementHudState
import com.example.game.core.BodyMedicalHudState
import com.example.game.core.CddaEncumbranceHudState
import com.example.game.core.ChestSessionHud
import com.example.game.core.ContextActionKind
import com.example.game.core.ContextActionPrompt
import com.example.game.core.CraftStation
import com.example.game.core.FurnitureStationBonuses
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LadderHudState
import com.example.game.core.NearbyGroundDropHud
import com.example.game.core.StealthAlertLevel
import com.example.game.core.StealthHudState
import com.example.game.core.TargetedFurnitureHudState
import com.example.game.core.TimeFreezeState
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.ui.CraftAndPackContent
import com.example.game.ui.DrawerHost
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.TitleOverlay
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class TimeFreezeUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun newWorldMenuShowsTimeFreezeDebugCardAndLaunchesMode() {
        var launchedMode: WorldMode? = null
        composeTestRule.setContent {
            VoidCraftTheme {
                TitleOverlay(
                    hud = HudSnapshot(hasExistingSave = false),
                    onPlay = {},
                    onNewWorld = { launchedMode = it },
                    onOpenSettings = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_new_world").performClick()
        composeTestRule.onNodeWithTag("btn_mode_time_freeze")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(WorldMode.TIME_FREEZE_DEBUG, launchedMode)
    }

    @Test
    fun hudShowsFreezeTintSpeedPillAndWaitButtonOnlyInTimeFreezeMode() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        timeScale = 0f,
                        timeFreezeState = TimeFreezeState.FROZEN,
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_time_freeze_tint").assertExists()
        composeTestRule.onNodeWithTag("hud_time_scale_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("0.00× FROZEN").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_sneak")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("btn_run")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("btn_sprint")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("btn_wait")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun hudShowsActionPillDuringSwingCycle() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        timeScale = 1f,
                        timeFreezeState = TimeFreezeState.ACTION,
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_time_scale_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("1.00× ACTION").assertIsDisplayed()
    }

    @Test
    fun statusBarStaysAnchoredAtTopWithoutOverlappingControlsWhenAllPillsActive() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        timeScale = 0f,
                        timeFreezeState = TimeFreezeState.FROZEN,
                        cddaSpeed = 100,
                        cddaMoveCost = 396,
                        cddaMoveModeLabel = "CROUCH",
                        cddaClockLabel = "D1 08:02:35",
                        encumbrance = CddaEncumbranceHudState(overburdened = true, overVolume = true),
                        stealthState = StealthHudState(
                            alertLevel = StealthAlertLevel.SPOTTED,
                            evolutionDay = 1,
                            activeZombieCount = 3,
                            unpulpedCorpseCount = 1,
                        ),
                        bodyMedical = BodyMedicalHudState(
                            urgentAlertCount = 1,
                            primaryAlertLabel = "BLEEDING",
                            primaryAlertAccentHex = 0xFFEF4444,
                        ),
                        inWater = true,
                        animalCount = 11,
                        gamepadConnected = true,
                        showFps = true,
                        fps = 60,
                        coordsText = "-12, 1, 45",
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        // Biome/phase card, world mode, swimming, animal count, and controller badges are omitted from CDDA HUD
        composeTestRule.onNodeWithTag("hud_phase_card").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_mode_pill").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_swim_pill").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_animal_count_pill").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_gamepad_pill").assertDoesNotExist()

        // CDDA Zone card occupies the top-left slot directly above the status bar
        composeTestRule.onNodeWithTag("hud_cdda_zone_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_district_pill", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_cdda_zone_detail", useUnmergedTree = true).assertIsDisplayed()

        val zoneCardBounds = composeTestRule.onNodeWithTag("hud_cdda_zone_card").getUnclippedBoundsInRoot()
        val statusBarBounds = composeTestRule.onNodeWithTag("hud_status_bar").getUnclippedBoundsInRoot()
        val timePillBounds = composeTestRule.onNodeWithTag("hud_time_scale_pill").getUnclippedBoundsInRoot()
        val stealthPillBounds = composeTestRule.onNodeWithTag("hud_stealth_pill").getUnclippedBoundsInRoot()
        val sneakBounds = composeTestRule.onNodeWithTag("btn_sneak").getUnclippedBoundsInRoot()
        val runBounds = composeTestRule.onNodeWithTag("btn_run").getUnclippedBoundsInRoot()

        val timeHeight = timePillBounds.bottom - timePillBounds.top
        val stealthHeight = stealthPillBounds.bottom - stealthPillBounds.top
        val fpsBounds = composeTestRule.onNodeWithTag("hud_fps_pill").getUnclippedBoundsInRoot()
        val fpsHeight = fpsBounds.bottom - fpsBounds.top
        assertTrue(
            "Top-left CDDA zone card must sit above the status bar (zone=$zoneCardBounds, status=$statusBarBounds)",
            zoneCardBounds.bottom <= statusBarBounds.top + 2.dp,
        )
        assertTrue(
            "Status bar should stay near the top (status=$statusBarBounds, time=$timePillBounds, stealth=$stealthPillBounds, fps=$fpsBounds, sneak=$sneakBounds, run=$runBounds)",
            timePillBounds.top < 70.dp && statusBarBounds.bottom <= sneakBounds.top + 4.dp,
        )
        assertTrue(
            "Status bar must never drop over movement controls (status=$statusBarBounds, run=$runBounds)",
            statusBarBounds.bottom < runBounds.top,
        )
        assertTrue(
            "Stealth & FPS pills must stay single-line like time pill (stealthH=$stealthHeight, fpsH=$fpsHeight, timeH=$timeHeight)",
            stealthHeight <= timeHeight + 4.dp && fpsHeight <= timeHeight + 4.dp,
        )
    }

    @Test
    fun traditionalModeKeepsPhaseCardAndOmitsCddaZoneCard() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TRADITIONAL,
                        phaseIndex = 0,
                        phaseName = "Plains",
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_phase_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_cdda_zone_card").assertDoesNotExist()
    }

    @Test
    fun cddaPaperDollRendersAllSixSlotsMeets48dpAndEmitsStowAndUnequip() {
        val commands = mutableListOf<GameCommand>()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.CROWBAR, 1)
        slots[ArmorSlot.HELMET.slotIndex] = InventorySlot(ItemId.CLOTH_HOOD, 1)
        slots[ArmorSlot.CHEST.slotIndex] = InventorySlot(ItemId.PADDED_VEST, 1)
        slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        slots = slots.toList(),
                        selectedHotbarIndex = 0,
                        cddaSpeed = 100,
                        stealthState = StealthHudState(
                            alertLevel = StealthAlertLevel.SPOTTED,
                            activeZombieCount = 2,
                        ),
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = { commands.add(it) },
                )
            }
        }

        // Paper Doll panel, threat badge, held slot, and all 5 armor slots exist with >=48dp touch targets
        composeTestRule.onNodeWithTag("paper_doll_panel").assertIsDisplayed()
        composeTestRule.onNodeWithTag("paper_doll_threat_badge").assertIsDisplayed()
        val interactiveTags = listOf(
            "armor_slot_helmet",
            "armor_slot_back",
            "armor_slot_chest",
            "armor_slot_legs",
            "armor_slot_boots",
            "paper_doll_held_slot",
            "btn_paper_doll_stow",
        )
        for (tag in interactiveTags) {
            val bounds = composeTestRule.onNodeWithTag(tag).getUnclippedBoundsInRoot()
            val w = bounds.right - bounds.left
            val h = bounds.bottom - bounds.top
            assertTrue("Paper Doll control $tag must be >= 48dp (was ${w}x${h})", w >= 47.5.dp && h >= 47.5.dp)
        }

        // Tapping STOW emits StowHeldItem
        composeTestRule.onNodeWithTag("btn_paper_doll_stow").performScrollTo().performClick()
        assertTrue("STOW button must emit GameCommand.StowHeldItem", GameCommand.StowHeldItem in commands)

        // Tapping worn Chest armor selects it in the inspector, and tapping REMOVE emits UnequipSlot(CHEST)
        composeTestRule.onNodeWithTag("armor_slot_chest").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("btn_unequip_inspected").performClick()
        assertTrue(
            "REMOVE button must emit GameCommand.UnequipSlot(CHEST)",
            GameCommand.UnequipSlot(ArmorSlot.CHEST.slotIndex) in commands,
        )
    }

    @Test
    fun cddaBuildTabShowsCategoryFiltersStationBonusesAndEntersBlueprintMode() {
        val commands = mutableListOf<GameCommand>()
        var drawerClosed = false
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.WRENCH, 1)

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        slots = slots.toList(),
                        stationBonuses = FurnitureStationBonuses(nearWorkbench = true, nearWoodStove = true),
                        placedGhostCount = 2,
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = { commands.add(it) },
                    onCloseDrawer = { drawerClosed = true },
                )
            }
        }

        composeTestRule.onNodeWithTag("cdda_craft_tab_build").performClick()
        composeTestRule.onNodeWithTag("cdda_build_station_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cdda_placed_ghost_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cdda_station_bonuses_row").assertIsDisplayed()

        for (catTag in listOf("btn_bp_cat_all", "btn_bp_cat_survival", "btn_bp_cat_homestead", "btn_bp_cat_fortification")) {
            composeTestRule.onNodeWithTag(catTag)
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        composeTestRule.onNodeWithTag("btn_bp_cat_homestead").performClick()
        composeTestRule.onNodeWithTag("craft_recipe_list")
            .performScrollToNode(hasTestTag("btn_place_bp_improvised_workbench"))
        composeTestRule.onNodeWithTag("btn_place_bp_improvised_workbench")
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(GameCommand.EnterBlueprintPlacement("improvised_workbench") in commands)
        assertTrue("Selecting a blueprint should close the Craft drawer", drawerClosed)
    }

    @Test
    fun hudShowsBlueprintBannerAndTargetedFurnitureActionsWith48dpTargets() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        activeBlueprintPlacement = BlueprintPlacementHudState(
                            blueprintId = "canvas_cot",
                            name = "Canvas Cot",
                            valid = true,
                            facingLabel = "N",
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("blueprint_placement_banner").assertIsDisplayed()
        for (tag in listOf("btn_bp_rotate", "btn_bp_place", "btn_bp_exit")) {
            composeTestRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }
        composeTestRule.onNodeWithTag("btn_bp_rotate").performClick()
        composeTestRule.onNodeWithTag("btn_bp_place").performClick()
        composeTestRule.onNodeWithTag("btn_bp_exit").performClick()
        assertTrue(GameCommand.RotateBlueprintPlacement in commands)
        assertTrue(GameCommand.PlaceGhostBlueprint in commands)
        assertTrue(GameCommand.ExitBlueprintPlacement in commands)
    }

    @Test
    fun hudShowsTargetedFurnitureStripAndEmitsDoorLatchAndDeconstruct() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        targetedFurnitureActions = TargetedFurnitureHudState(
                            x = 4,
                            y = 1,
                            z = -2,
                            name = "Reinforced Wooden Door",
                            isGhost = false,
                            canDeconstruct = true,
                            canDrag = false,
                            isDoor = true,
                            isDoorLatched = false,
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("targeted_furniture_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_door_latch")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_furniture_deconstruct")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(GameCommand.ToggleDoorLatch(4, 1, -2) in commands)
        assertTrue(GameCommand.DeconstructFurniture(4, 1, -2) in commands)
    }

    @Test
    fun chestDrawerRenders27SlotBuiltLockerAndTitle() {
        val commands = mutableListOf<GameCommand>()
        val lockerSlots = MutableList(27) { InventorySlot() }.also {
            it[26] = InventorySlot(ItemId.MEDKIT, 2)
        }
        composeTestRule.setContent {
            VoidCraftTheme {
                DrawerHost(
                    drawer = HudDrawer.CHEST,
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        activeChest = ChestSessionHud(
                            packedCoord = 42,
                            slots = lockerSlots,
                            title = "Metal Storage Locker",
                        ),
                    ),
                    touchSettings = TouchSettings(),
                    onUpdateTouchSettings = {},
                    onOpenCustomizeControls = {},
                    onCommand = { commands.add(it) },
                    onClose = {},
                )
            }
        }

        composeTestRule.onNodeWithText("METAL STORAGE LOCKER", substring = false).assertIsDisplayed()
        composeTestRule.onNodeWithTag("chest_slot_26")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(GameCommand.ChestTransferSlot(fromChest = true, slotIndex = 26) in commands)
    }

    @Test
    fun cddaGroundTabListsNearbyDropsAndDispatchesPickupCommandsWith48dpTargets() {
        val commands = mutableListOf<GameCommand>()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val drops = listOf(
            NearbyGroundDropHud(
                id = 101L,
                itemId = ItemId.WATER_BOTTLE,
                count = 2,
                totalWeightGrams = 1000,
                totalVolumeMl = 1000,
                distance = 0.8f,
            ),
            NearbyGroundDropHud(
                id = 102L,
                itemId = ItemId.BANDAGE,
                count = 3,
                totalWeightGrams = 150,
                totalVolumeMl = 150,
                distance = 1.4f,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        slots = slots.toList(),
                        nearbyGroundDrops = drops,
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = { commands.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_right_pane_ground")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cdda_ground_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ground_item_row_101").assertIsDisplayed()
        composeTestRule.onNodeWithTag("ground_item_row_102").assertIsDisplayed()

        for (tag in listOf("btn_ground_get_all", "btn_ground_get_101", "btn_ground_get_102")) {
            composeTestRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertHeightIsAtLeast(48.dp)
        }

        composeTestRule.onNodeWithTag("btn_ground_get_101").performClick()
        composeTestRule.onNodeWithTag("btn_ground_get_all").performClick()
        assertTrue(GameCommand.PickupGroundDrop(101L) in commands)
        assertTrue(GameCommand.PickupAllGroundDrops in commands)
    }

    @Test
    fun cddaHudPackButtonShowsNearbyGroundDropBadge() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        nearbyGroundDrops = listOf(
                            NearbyGroundDropHud(1L, ItemId.WATER_BOTTLE, 1, 500, 500, 1.0f),
                            NearbyGroundDropHud(2L, ItemId.BANDAGE, 2, 100, 100, 1.5f),
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_open_pack").assertIsDisplayed()
        composeTestRule.onNodeWithTag("badge_pack_ground_count", useUnmergedTree = true)
            .assertIsDisplayed()
            .assertTextEquals("2")
    }

    @Test
    fun cddaHudShowsBreakingStatusPillAndTimedWorldDismantleIndicators() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        breakProgress = 0.35f,
                        breakingStatusText = "Breaking Urban Brick Wall • ~1m 22s • Heavy wear",
                        breakingHintText = "Faster: Dismantle (~14s)",
                        targetedFurnitureActions = TargetedFurnitureHudState(
                            x = 12,
                            y = 4,
                            z = -6,
                            name = "Urban Brick Wall",
                            isGhost = false,
                            canDeconstruct = true,
                            canDrag = false,
                            deconstructDurationLabel = "~14s",
                            hasDeconstructTool = true,
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cdda_breaking_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("Breaking Urban Brick Wall • ~1m 22s • Heavy wear", substring = false).assertIsDisplayed()
        composeTestRule.onNodeWithText("Faster: Dismantle (~14s)", substring = false).assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_furniture_deconstruct")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(GameCommand.DeconstructFurniture(12, 4, -6) in commands)
    }

    @Test
    fun cddaHudDismantleStripShowsMissingToolPromptWhenToolAbsent() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        targetedFurnitureActions = TargetedFurnitureHudState(
                            x = 3,
                            y = 2,
                            z = 5,
                            name = "Security Safe",
                            isGhost = false,
                            canDeconstruct = true,
                            canDrag = false,
                            deconstructDurationLabel = "~22s",
                            hasDeconstructTool = false,
                            deconstructBlockedReason = "Need Heavy Breaching Tool",
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_furniture_deconstruct")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithText("Need Heavy Breaching Tool", substring = false).assertIsDisplayed()
    }

    @Test
    fun cddaHudShowsGripLadderToggleAndClimbDescendControlsWithHandsOccupiedBadge() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        ladderHud = LadderHudState(
                            nearLadder = true,
                            isGripping = true,
                            canClimbUp = true,
                            canDescend = true,
                            ladderX = 4,
                            ladderY = 2,
                            ladderZ = -3,
                        ),
                        isHandsOccupied = true,
                        handsOccupiedLabel = "HANDS OCCUPIED · ON LADDER",
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_ladder_grip")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(GameCommand.ToggleLadderGrip in commands)

        composeTestRule.onNodeWithTag("btn_ladder_up")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("btn_ladder_down")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeTestRule.onNodeWithTag("hud_hands_occupied_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("HANDS OCCUPIED · ON LADDER").assertIsDisplayed()
    }

    @Test
    fun cddaHudShowsClimbFenceContextPromptAndDispatchesAction() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        contextPrompt = ContextActionPrompt(
                            ContextActionKind.CLIMB_FENCE,
                            "CLIMB FENCE (~2.2s · 84%)",
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("CLIMB FENCE (~2.2s · 84%)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_context_action")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(GameCommand.TriggerContextAction in commands)
    }
}

