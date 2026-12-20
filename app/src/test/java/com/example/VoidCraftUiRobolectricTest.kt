package com.example

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.game.HudDrawer
import com.example.game.core.BlockId
import com.example.game.core.ChestSessionHud
import com.example.game.core.CompassHudState
import com.example.game.core.ContextActionKind
import com.example.game.core.ContextActionPrompt
import com.example.game.core.FishingHudState
import com.example.game.core.FishingStateKind
import com.example.game.core.GameCommand
import com.example.game.core.GameScreenMode
import com.example.game.core.HudElementId
import com.example.game.core.HudElementPlacement
import com.example.game.core.HudSnapshot
import com.example.game.core.HudToast
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.SignEditorHud
import com.example.game.core.TouchSettings
import com.example.game.core.UiText
import com.example.game.core.WorldMode
import com.example.game.data.BackupSummary
import com.example.game.data.ExternalBackupUiState
import com.example.game.ui.DrawerHost
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.PauseOverlay
import com.example.game.ui.TitleOverlay
import com.example.game.ui.TouchCustomizeOverlay
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class VoidCraftUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleHud(prompt: ContextActionPrompt? = null): HudSnapshot {
        val slots = MutableList(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.WOOD_PICKAXE, 1, durability = 60)
        slots[4] = InventorySlot(BlockId.OAK_PLANKS.toInt(), 16)
        slots[9] = InventorySlot(BlockId.OAK_LOG.toInt(), 8)
        slots[10] = InventorySlot(BlockId.COBBLESTONE.toInt(), 12)
        return HudSnapshot(
            slots = slots,
            selectedHotbarIndex = 0,
            contextPrompt = prompt,
        )
    }

    @Test
    fun hudOverlayActionsHotbarAndContextPillDispatchCommandsAndMeet48dpBounds() {
        val commands = mutableListOf<GameCommand>()
        val drawersToggled = mutableListOf<HudDrawer>()
        var pauseClicks = 0

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = sampleHud(
                        prompt = ContextActionPrompt(ContextActionKind.MILK_COW, "MILK COW"),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = { drawersToggled.add(it) },
                    onTogglePause = { pauseClicks++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify 48dp minimum touch targets on HUD action bar, hotbar, pack shortcut, and context pill
        val expectedTags = listOf(
            "btn_open_craft",
            "btn_open_island",
            "btn_open_altar",
            "btn_toggle_camera",
            "btn_pause",
            "hotbar_slot_0",
            "hotbar_slot_4",
            "btn_open_pack",
            "btn_context_action",
        )
        for (tag in expectedTags) {
            composeTestRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        // Verify clicks trigger expected drawer toggles & commands
        composeTestRule.onNodeWithTag("btn_open_craft").performClick()
        composeTestRule.onNodeWithTag("btn_open_island").performClick()
        composeTestRule.onNodeWithTag("btn_open_altar").performClick()
        composeTestRule.onNodeWithTag("btn_toggle_camera").performClick()
        composeTestRule.onNodeWithTag("btn_pause").performClick()
        composeTestRule.onNodeWithTag("hotbar_slot_4").performClick()
        composeTestRule.onNodeWithTag("btn_open_pack").performClick()
        composeTestRule.onNodeWithTag("btn_context_action").performClick()
        composeTestRule.waitForIdle()

        assertEquals(
            listOf(HudDrawer.CRAFT, HudDrawer.ISLAND, HudDrawer.ALTAR, HudDrawer.CRAFT),
            drawersToggled,
        )
        assertEquals(1, pauseClicks)
        assertTrue(GameCommand.ToggleCamera in commands)
        assertTrue(GameCommand.SelectHotbar(4) in commands)
        assertTrue(GameCommand.TriggerContextAction in commands)
    }

    @Test
    fun craftAndPackDrawerSlotBoxesMeet48dpTouchTargetsAndEmitSlotCommands() {
        val commands = mutableListOf<GameCommand>()
        var closeCount = 0

        composeTestRule.setContent {
            VoidCraftTheme {
                DrawerHost(
                    drawer = HudDrawer.CRAFT,
                    hud = sampleHud(),
                    touchSettings = TouchSettings(),
                    onUpdateTouchSettings = {},
                    onOpenCustomizeControls = {},
                    onCommand = { commands.add(it) },
                    onClose = { closeCount++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Backpack slot 9 is visible at top of inventory grid with full 48dp x 48dp touch target
        composeTestRule.onNodeWithTag("backpack_slot_9")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        // Scroll LazyColumn to pack hotbar slot 0 and verify 48dp touch target + SelectHotbar emission
        composeTestRule.onNodeWithTag("pack_inventory_list")
            .performScrollToNode(hasTestTag("pack_hotbar_slot_0"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pack_hotbar_slot_0")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeTestRule.onNodeWithTag("btn_close_drawer")
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(GameCommand.EquipOrUseSlot(9) in commands)
        assertTrue(GameCommand.SelectHotbar(0) in commands)
        assertEquals(1, closeCount)
    }

    @Test
    fun drawerNavigationSwitchesBetweenDrawersAndInternalTabs() {
        var activeDrawer by mutableStateOf(HudDrawer.CRAFT)
        var customizeOpened = 0

        composeTestRule.setContent {
            VoidCraftTheme {
                DrawerHost(
                    drawer = activeDrawer,
                    hud = sampleHud(),
                    touchSettings = TouchSettings(),
                    onUpdateTouchSettings = {},
                    onOpenCustomizeControls = { customizeOpened++ },
                    onCommand = {},
                    onClose = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("CRAFT & PACK").assertIsDisplayed()
        composeTestRule.onNodeWithTag("craft_station_badge").assertIsDisplayed()

        composeTestRule.runOnIdle { activeDrawer = HudDrawer.WORKBENCH }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("WORKBENCH").assertIsDisplayed()

        composeTestRule.runOnIdle { activeDrawer = HudDrawer.FURNACE }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("FURNACE").assertIsDisplayed()

        composeTestRule.runOnIdle { activeDrawer = HudDrawer.ISLAND }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ISLAND UPGRADES").assertIsDisplayed()

        composeTestRule.runOnIdle { activeDrawer = HudDrawer.ALTAR }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ALTAR & PORTAL").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_end_portal").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tab_boss_altar").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { activeDrawer = HudDrawer.SETTINGS }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("SETTINGS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tab_settings_video").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("tab_settings_touch").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_touch_list")
            .performScrollToNode(hasTestTag("btn_customize_controls"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_customize_controls")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, customizeOpened)
    }

    @Test
    fun backHandlerClosesDrawerPausesGameplayWithoutAutosaveResumesPauseAndExitsCustomize() {
        var screenMode by mutableStateOf(GameScreenMode.PLAYING)
        var activeDrawer by mutableStateOf<HudDrawer?>(HudDrawer.CRAFT)
        var customizingControls by mutableStateOf(false)
        var flushSaveCount = 0
        var dispatcher: OnBackPressedDispatcher? = null

        composeTestRule.setContent {
            dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            VoidCraftTheme {
                when (screenMode) {
                    GameScreenMode.PLAYING -> {
                        if (activeDrawer == null && !customizingControls) {
                            // Mirrors MainActivity gameplay BackHandler (pause without auto-save)
                            BackHandler {
                                screenMode = GameScreenMode.PAUSED
                            }
                            GameHudOverlay(
                                hud = sampleHud(),
                                input = InputState(),
                                touchSettings = TouchSettings(),
                                onCommand = {},
                                onToggleDrawer = { activeDrawer = it },
                                onTogglePause = {
                                    flushSaveCount++
                                    screenMode = GameScreenMode.PAUSED
                                },
                            )
                        }
                    }
                    GameScreenMode.PAUSED -> {
                        if (activeDrawer == null && !customizingControls) {
                            PauseOverlay(
                                onResume = { screenMode = GameScreenMode.PLAYING },
                                onOpenSettings = { activeDrawer = HudDrawer.SETTINGS },
                                onSave = { flushSaveCount++ },
                                onTitle = { screenMode = GameScreenMode.TITLE },
                            )
                        }
                    }
                    else -> Unit
                }

                activeDrawer?.let { drawer ->
                    DrawerHost(
                        drawer = drawer,
                        hud = sampleHud(),
                        touchSettings = TouchSettings(),
                        onUpdateTouchSettings = {},
                        onOpenCustomizeControls = {
                            activeDrawer = null
                            customizingControls = true
                        },
                        onCommand = {},
                        onClose = { activeDrawer = null },
                    )
                }

                if (customizingControls) {
                    TouchCustomizeOverlay(
                        settings = TouchSettings(),
                        onUpdate = {},
                        onDone = { customizingControls = false },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Back while DrawerHost is open closes the drawer
        composeTestRule.runOnIdle { dispatcher!!.onBackPressed() }
        composeTestRule.waitForIdle()
        assertNull(activeDrawer)
        assertEquals(GameScreenMode.PLAYING, screenMode)
        assertEquals(0, flushSaveCount)

        // 2. Back during active gameplay opens Pause menu without auto-saving
        composeTestRule.runOnIdle { dispatcher!!.onBackPressed() }
        composeTestRule.waitForIdle()
        assertEquals(GameScreenMode.PAUSED, screenMode)
        assertEquals(0, flushSaveCount)
        composeTestRule.onNodeWithText("PAUSED").assertIsDisplayed()

        // 3. Back while PauseOverlay is open resumes gameplay
        composeTestRule.runOnIdle { dispatcher!!.onBackPressed() }
        composeTestRule.waitForIdle()
        assertEquals(GameScreenMode.PLAYING, screenMode)

        // 4. Back while TouchCustomizeOverlay is open exits customization
        composeTestRule.runOnIdle { customizingControls = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_done_customize").assertIsDisplayed()
        composeTestRule.runOnIdle { dispatcher!!.onBackPressed() }
        composeTestRule.waitForIdle()
        assertFalse(customizingControls)
    }

    @Test
    fun touchCustomizeOverlayEnforces48dpAtMinScaleAndHandlesSelectionAndResets() {
        var settings by mutableStateOf(
            TouchSettings(
                placements = mapOf(
                    HudElementId.SNEAK to HudElementPlacement(scale = 0.65f),
                    HudElementId.SPRINT to HudElementPlacement(offsetX = 24f, scale = 0.65f),
                    HudElementId.JUMP to HudElementPlacement(offsetY = -18f, scale = 0.65f),
                    HudElementId.HOTBAR to HudElementPlacement(scale = 0.65f),
                ),
            ),
        )
        var doneClicks = 0

        composeTestRule.setContent {
            VoidCraftTheme {
                TouchCustomizeOverlay(
                    settings = settings,
                    onUpdate = { settings = it },
                    onDone = { doneClicks++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Even at minimum 65% scale, interactive preview handles stay >= 48dp x 48dp
        for (tag in listOf("customize_sneak", "customize_sprint", "customize_jump", "customize_hotbar")) {
            composeTestRule.onNodeWithTag(tag)
                .assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp)
                .assertHeightIsAtLeast(48.dp)
        }

        // Selecting Jump updates inspector header and RESET ONE removes only Jump's override
        composeTestRule.onNodeWithTag("customize_jump").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("CUSTOMIZE CONTROLS — JUMP").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_reset_element").performClick()
        composeTestRule.waitForIdle()
        assertFalse(settings.placements.containsKey(HudElementId.JUMP))
        assertTrue(settings.placements.containsKey(HudElementId.SPRINT))

        // RESET ALL clears all placement overrides
        composeTestRule.onNodeWithTag("btn_reset_all_controls").performClick()
        composeTestRule.waitForIdle()
        assertTrue(settings.placements.isEmpty())

        // DONE invokes completion callback
        composeTestRule.onNodeWithTag("btn_done_customize").performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, doneClicks)
    }

    @Test
    fun hudOverlayResolvesLocalizedUiTextResourcesForToastsAndPrompts() {
        val localizedToast = HudToast(
            id = 1L,
            text = UiText.Resource(
                resId = R.string.toast_phase_advance,
                args = listOf(2, "Forest"),
                fallback = "",
            ),
            accentHex = 0xFF34D399,
        )
        val localizedPrompt = ContextActionPrompt(
            kind = ContextActionKind.FEED_ANIMAL,
            text = UiText.Resource(
                resId = R.string.prompt_feed_animal,
                args = listOf("COW"),
                fallback = "",
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = sampleHud(prompt = localizedPrompt).copy(toast = localizedToast),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_toast_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Phase 2: Forest!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_context_action").assertIsDisplayed()
        composeTestRule.onNodeWithText("FEED COW").assertIsDisplayed()
    }

    @Test
    fun chestSignCompassFishingAndBookshelfUiEmitCommandsWith48dpTargets() {
        val commands = mutableListOf<GameCommand>()
        val hud = sampleHud().copy(
            compassState = CompassHudState(
                visible = true,
                playerYawDeg = 0f,
                targetLabel = "Altar",
                targetAccentHex = 0xFFA78BFA,
                relativeAngleDeg = 0f,
                distanceBlocks = 14,
            ),
            fishingState = FishingHudState(state = FishingStateKind.BITE, biteRemainingSec = 1.4f),
            targetSignPreview = "Welcome Skyblock",
            bookshelfCount = 4,
            activeChest = ChestSessionHud(
                packedCoord = 42,
                slots = List(18) { i ->
                    if (i == 0) InventorySlot(ItemId.COPPER_INGOT, 8) else InventorySlot()
                },
            ),
            activeSign = SignEditorHud(packedCoord = 77, text = "Old Sign"),
        )

        var activeDrawer by mutableStateOf<HudDrawer?>(null)
        composeTestRule.setContent {
            VoidCraftTheme {
                if (activeDrawer == null) {
                    GameHudOverlay(
                        hud = hud,
                        input = InputState(),
                        touchSettings = TouchSettings(),
                        onCommand = { commands.add(it) },
                        onToggleDrawer = {},
                        onTogglePause = {},
                    )
                } else {
                    DrawerHost(
                        drawer = activeDrawer!!,
                        hud = hud,
                        touchSettings = TouchSettings(),
                        onUpdateTouchSettings = {},
                        onOpenCustomizeControls = {},
                        onCommand = { commands.add(it) },
                        onClose = { activeDrawer = null },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // Compass, Fishing Reel, and Sign Preview in HUD chrome
        composeTestRule.onNodeWithTag("compass_bearing_strip")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_fishing_reel")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("target_sign_preview").assertIsDisplayed()

        // Chest Drawer slots and bulk actions
        composeTestRule.runOnIdle { activeDrawer = HudDrawer.CHEST }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chest_slot_0")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_chest_deposit")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_chest_take_all")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        // Sign Editor saves normalized text
        composeTestRule.runOnIdle { activeDrawer = HudDrawer.SIGN }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("input_sign_text")
            .performScrollTo()
            .performTextReplacement("Home Base\nLine 2")
        composeTestRule.onNodeWithTag("btn_save_sign")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertTrue(GameCommand.CycleCompassTarget in commands)
        assertTrue(GameCommand.TriggerContextAction in commands)
        assertTrue(GameCommand.ChestTransferSlot(fromChest = true, slotIndex = 0) in commands)
        assertTrue(GameCommand.ChestDepositMatching in commands)
        assertTrue(GameCommand.ChestTakeAll in commands)
        assertTrue(GameCommand.UpdateSignText(77, "Home Base\nLine 2") in commands)
    }

    @Test
    fun titleExternalBackupDialogMeets48dpAndTriggersFolderBackupAndRestore() {
        var pickClicks = 0
        var backupClicks = 0
        var restoreClicks = 0
        var unlinkClicks = 0
        val linkedState = ExternalBackupUiState(
            folderUri = "content://com.android.externalstorage.documents/tree/primary%3AVoidCraft",
            folderLabel = "VoidCraft",
            autoMirror = true,
            remoteBackupSummary = BackupSummary(WorldMode.FORGIVING, 240, 2, 1, 1000L),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                TitleOverlay(
                    hud = sampleHud().copy(hasExistingSave = true),
                    onPlay = {},
                    onNewWorld = {},
                    onOpenSettings = {},
                    externalBackup = linkedState,
                    onPickBackupFolder = { pickClicks++ },
                    onBackupNow = { backupClicks++ },
                    onRestoreFromBackup = { restoreClicks++ },
                    onUnlinkBackupFolder = { unlinkClicks++ },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_title_external_backup")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        for (tag in listOf(
            "btn_settings_select_backup_folder",
            "btn_settings_backup_now",
            "btn_settings_restore_backup",
            "btn_settings_unlink_backup",
        )) {
            composeTestRule.onNodeWithTag(tag)
                .performScrollTo()
                .assertHeightIsAtLeast(48.dp)
                .performClick()
        }
        composeTestRule.onNodeWithTag("btn_close_backup_dialog")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, pickClicks)
        assertEquals(1, backupClicks)
        assertEquals(1, restoreClicks)
        assertEquals(1, unlinkClicks)
    }
}
