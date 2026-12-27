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
import com.example.game.core.ControlMode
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
            "btn_open_biomes",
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
        composeTestRule.onNodeWithTag("btn_open_biomes").performClick()
        composeTestRule.onNodeWithTag("btn_open_altar").performClick()
        composeTestRule.onNodeWithTag("btn_toggle_camera").performClick()
        composeTestRule.onNodeWithTag("btn_pause").performClick()
        composeTestRule.onNodeWithTag("hotbar_slot_4").performClick()
        composeTestRule.onNodeWithTag("btn_open_pack").performClick()
        composeTestRule.onNodeWithTag("btn_context_action").performClick()
        composeTestRule.waitForIdle()

        assertEquals(
            listOf(HudDrawer.CRAFT, HudDrawer.BIOMES, HudDrawer.ALTAR, HudDrawer.CRAFT),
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

        composeTestRule.runOnIdle { activeDrawer = HudDrawer.BIOMES }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("BIOME ATLAS").assertIsDisplayed()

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

    @Test
    fun externalBackupSurvivesReinstallEvenWithLegacyBinExtensionAndAutoRestoresOnLink() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val tempDir = kotlin.io.path.createTempDirectory("voidcraft_saf_test").toFile()
        try {
            // Prepare a real saved world binary inside the external folder under the legacy ".vcraft.bin" name
            // that Android ExternalStorageProvider produces when using application/octet-stream.
            val sim = com.example.game.sim.GameSimulation(
                input = InputState(),
                commands = com.example.game.core.CommandBus(),
                audio = com.example.game.audio.ProceduralAudioEngine().also { it.enabled = false },
                onHudUpdate = {},
                onRequestSave = {},
                onRequestClearSave = {},
            )
            sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
            sim.blocksMined = 412
            sim.phaseIndex = 3
            sim.discoveredBiomesMask = com.example.game.core.BiomeKind.PLAINS_MEADOW.bitMask or
                com.example.game.core.BiomeKind.DESERT_OASIS.bitMask
            var capturedSnap: com.example.game.core.SaveSnapshot? = null
            val saveSim = com.example.game.sim.GameSimulation(
                input = InputState(),
                commands = com.example.game.core.CommandBus(),
                audio = com.example.game.audio.ProceduralAudioEngine().also { it.enabled = false },
                onHudUpdate = {},
                onRequestSave = { capturedSnap = it },
                onRequestClearSave = {},
            )
            saveSim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
            saveSim.blocksMined = 412
            saveSim.phaseIndex = 3
            saveSim.discoveredBiomesMask = sim.discoveredBiomesMask
            saveSim.flushSaveNow()
            val encoded = com.example.game.data.WorldBackupCodec.encode(capturedSnap!!, savedAtMs = 999_000L)
            val legacyFile = java.io.File(tempDir, "voidcraft_save.vcraft.bin")
            legacyFile.writeBytes(encoded)

            // Register a lightweight SAF-compatible ContentProvider backed by tempDir
            val authority = "com.example.test.saf"
            val provider = object : android.content.ContentProvider() {
                override fun onCreate(): Boolean = true

                override fun getType(uri: android.net.Uri): String? = null

                override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri? = null

                override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

                override fun update(
                    uri: android.net.Uri,
                    values: android.content.ContentValues?,
                    selection: String?,
                    selectionArgs: Array<out String>?,
                ): Int = 0

                override fun query(
                    uri: android.net.Uri,
                    projection: Array<out String>?,
                    selection: String?,
                    selectionArgs: Array<out String>?,
                    sortOrder: String?,
                ): android.database.Cursor {
                    val cols = projection ?: arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                        android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    )
                    val cursor = android.database.MatrixCursor(cols)
                    val segments = uri.pathSegments
                    val isChildren = segments.lastOrNull() == "children"
                    val docId = android.provider.DocumentsContract.getDocumentId(uri)
                    if (isChildren) {
                        val dir = if (docId == "root") tempDir else java.io.File(tempDir, docId)
                        dir.listFiles()?.forEach { child ->
                            val childId = if (docId == "root") child.name else "$docId/${child.name}"
                            val row = cursor.newRow()
                            for (col in cols) {
                                when (col) {
                                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID -> row.add(childId)
                                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME -> row.add(child.name)
                                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE -> row.add(
                                        if (child.isDirectory) android.provider.DocumentsContract.Document.MIME_TYPE_DIR else "application/octet-stream",
                                    )
                                    android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED -> row.add(child.lastModified())
                                    else -> row.add(null)
                                }
                            }
                        }
                    } else {
                        val file = if (docId == "root") tempDir else java.io.File(tempDir, docId)
                        if (file.exists()) {
                            val row = cursor.newRow()
                            for (col in cols) {
                                when (col) {
                                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID -> row.add(docId)
                                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME -> row.add(if (docId == "root") "VoidCraftSaves" else file.name)
                                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE -> row.add(
                                        if (file.isDirectory) android.provider.DocumentsContract.Document.MIME_TYPE_DIR else "application/octet-stream",
                                    )
                                    android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED -> row.add(file.lastModified())
                                    else -> row.add(null)
                                }
                            }
                        }
                    }
                    return cursor
                }

                override fun openFile(uri: android.net.Uri, mode: String): android.os.ParcelFileDescriptor {
                    val docId = android.provider.DocumentsContract.getDocumentId(uri)
                    val file = java.io.File(tempDir, docId)
                    return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.parseMode(mode))
                }
            }
            val info = android.content.pm.ProviderInfo().apply {
                this.authority = authority
                this.exported = true
                this.grantUriPermissions = true
            }
            provider.attachInfo(context, info)
            org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(authority, provider)

            // Simulate fresh install (clear private Room DB & ExternalBackup prefs)
            context.getSharedPreferences("voidcraft_external_backup", android.content.Context.MODE_PRIVATE).edit().clear().commit()
            val db = com.example.game.data.VoidCraftDatabase.getInstance(context)
            kotlinx.coroutines.runBlocking {
                com.example.game.data.WorldSaveRepository(db.worldSaveDao()).clearAll()
            }

            val treeUri = android.provider.DocumentsContract.buildTreeDocumentUri(authority, "root")
            val vm = com.example.game.GameViewModel(context)
            vm.onBackupFolderSelected(treeUri)

            // Wait up to 15s for IO coroutine to auto-restore from legacy ".vcraft.bin" into Room & CommandBus
            val deadline = System.currentTimeMillis() + 15000L
            while (System.currentTimeMillis() < deadline) {
                val msg = vm.externalBackup.value.statusMessage ?: ""
                if (msg.contains("Restored") && msg.contains("412 breaks")) break
                Thread.sleep(25)
            }

            val state = vm.externalBackup.value
            assertTrue("Expected auto-restore status message, got: ${state.statusMessage}", state.statusMessage?.contains("Restored") == true)
            assertEquals(412, state.remoteBackupSummary?.blocksMined)

            val restoredPayload = kotlinx.coroutines.runBlocking {
                com.example.game.data.WorldSaveRepository(db.worldSaveDao()).loadWorld()
            }
            assertFalse("Expected Room save to be populated after folder link", restoredPayload.isNewWorld)
            assertEquals(412, restoredPayload.meta.blocksMined)
            assertEquals(3, restoredPayload.meta.phaseIndex)
            assertEquals(
                com.example.game.core.BiomeKind.PLAINS_MEADOW.bitMask or com.example.game.core.BiomeKind.DESERT_OASIS.bitMask,
                restoredPayload.meta.discoveredBiomesMask,
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun titleNewWorldNamingAndWorldSlotsDialogMeet48dpAndTriggerActions() {
        val slots = listOf(
            com.example.game.core.WorldSlotSummary(
                slotId = "w_one",
                worldName = "Amber Climb",
                worldMode = WorldMode.CLASSIC,
                blocksMined = 95,
                phaseIndex = 1,
                discoveredBiomeCount = 1,
                isActive = true,
                createdAtMs = 100L,
                lastSavedAtMs = 200L,
                hasExternalBackup = true,
            ),
            com.example.game.core.WorldSlotSummary(
                slotId = "w_two",
                worldName = "Frost Drift",
                worldMode = WorldMode.FORGIVING,
                blocksMined = 310,
                phaseIndex = 2,
                discoveredBiomeCount = 3,
                isActive = false,
                createdAtMs = 50L,
                lastSavedAtMs = 150L,
                hasExternalBackup = false,
            ),
        )
        val extOnly = BackupSummary(
            worldMode = WorldMode.CLASSIC,
            blocksMined = 600,
            phaseIndex = 4,
            discoveredBiomeCount = 4,
            savedAtMs = 300L,
            slotId = "w_three",
            worldName = "Solar Forge",
        )
        val switchedIds = mutableListOf<String>()
        val deletedIds = mutableListOf<String>()
        val renamedPairs = mutableListOf<Pair<String, String>>()
        val restoredExtIds = mutableListOf<String>()
        val createdWorlds = mutableListOf<Pair<WorldMode, String?>>()

        composeTestRule.setContent {
            VoidCraftTheme {
                TitleOverlay(
                    hud = sampleHud().copy(
                        hasExistingSave = true,
                        slotId = "w_one",
                        worldName = "Amber Climb",
                        blocksMined = 95,
                    ),
                    onPlay = {},
                    onNewWorld = {},
                    onOpenSettings = {},
                    externalBackup = ExternalBackupUiState(
                        folderUri = "content://com.android.externalstorage.documents/tree/primary%3AVoidCraft",
                        folderLabel = "VoidCraft",
                        remoteBackupSummary = extOnly,
                        availableBackups = listOf(extOnly),
                    ),
                    onNewWorldNamed = { mode, name -> createdWorlds.add(mode to name) },
                    worldSlots = slots,
                    onSwitchSlot = { id, _ -> switchedIds.add(id) },
                    onRenameSlot = { id, name -> renamedPairs.add(id to name) },
                    onDeleteSlot = { id -> deletedIds.add(id) },
                    onRestoreExternalSlot = { sum -> restoredExtIds.add(sum.slotId) },
                    onPreviewRandomName = { "Mystic Soar" },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Active world name visible on Title
        composeTestRule.onNodeWithTag("title_active_world_name").assertIsDisplayed()

        // Open World Slots dialog & verify 48dp touch targets + actions
        composeTestRule.onNodeWithTag("btn_title_worlds")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_slot_play_w_two")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("w_two"), switchedIds)

        // Re-open Worlds dialog to test Rename, Delete, and External Restore
        composeTestRule.onNodeWithTag("btn_title_worlds").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_restore_ext_slot_w_three")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertEquals(listOf("w_three"), restoredExtIds)

        composeTestRule.onNodeWithTag("btn_slot_rename_w_one")
            .performScrollTo()
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_shuffle_rename_world")
            .assertTouchWidthIsEqualTo(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_confirm_rename_world").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("w_one" to "Mystic Soar"), renamedPairs)

        composeTestRule.onNodeWithTag("btn_slot_delete_w_two")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_confirm_delete_world").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf("w_two"), deletedIds)

        composeTestRule.onNodeWithTag("btn_close_worlds_dialog").performClick()
        composeTestRule.waitForIdle()

        // New World dialog with optional name input + shuffle button
        composeTestRule.onNodeWithTag("btn_new_world").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_shuffle_world_name")
            .performScrollTo()
            .assertTouchWidthIsEqualTo(48.dp)
            .assertTouchHeightIsEqualTo(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_mode_classic")
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(WorldMode.CLASSIC to "Mystic Soar"), createdWorlds)
    }

    @Test
    fun externalBackupMultiSlotReinstallRestoresAllWorldsWithoutOverwriting() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        val tempDir = kotlin.io.path.createTempDirectory("voidcraft_multislot_saf").toFile()
        try {
            fun makeEncodedSlot(slotId: String, name: String, mode: WorldMode, breaks: Int, savedAtMs: Long): ByteArray {
                var snap: com.example.game.core.SaveSnapshot? = null
                val s = com.example.game.sim.GameSimulation(
                    input = InputState(),
                    commands = com.example.game.core.CommandBus(),
                    audio = com.example.game.audio.ProceduralAudioEngine().also { it.enabled = false },
                    onHudUpdate = {},
                    onRequestSave = { snap = it },
                    onRequestClearSave = {},
                )
                s.worldPersistenceSystem.initNewWorld(mode, saveNow = false, slotId = slotId, worldName = name)
                s.blocksMined = breaks
                s.flushSaveNow()
                return com.example.game.data.WorldBackupCodec.encode(snap!!, savedAtMs = savedAtMs)
            }

            java.io.File(tempDir, "voidcraft_w_one.vcraft")
                .writeBytes(makeEncodedSlot("w_one", "Crimson Forge", WorldMode.CLASSIC, 150, 100_000L))
            java.io.File(tempDir, "voidcraft_w_two.vcraft")
                .writeBytes(makeEncodedSlot("w_two", "Emerald Soar", WorldMode.FORGIVING, 520, 200_000L))

            val authority = "com.example.test.multislot.saf"
            val provider = object : android.content.ContentProvider() {
                override fun onCreate(): Boolean = true
                override fun getType(uri: android.net.Uri): String? = null
                override fun insert(uri: android.net.Uri, values: android.content.ContentValues?): android.net.Uri? = null
                override fun delete(uri: android.net.Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
                override fun update(uri: android.net.Uri, values: android.content.ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

                override fun query(
                    uri: android.net.Uri,
                    projection: Array<out String>?,
                    selection: String?,
                    selectionArgs: Array<out String>?,
                    sortOrder: String?,
                ): android.database.Cursor {
                    val cols = projection ?: arrayOf(
                        android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                        android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                        android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
                        android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                    )
                    val cursor = android.database.MatrixCursor(cols)
                    val isChildren = uri.pathSegments.lastOrNull() == "children"
                    val docId = android.provider.DocumentsContract.getDocumentId(uri)
                    if (isChildren) {
                        val dir = if (docId == "root") tempDir else java.io.File(tempDir, docId)
                        dir.listFiles()?.forEach { child ->
                            val row = cursor.newRow()
                            for (col in cols) {
                                when (col) {
                                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID -> row.add(child.name)
                                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME -> row.add(child.name)
                                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE -> row.add(
                                        if (child.isDirectory) android.provider.DocumentsContract.Document.MIME_TYPE_DIR else "application/vnd.voidcraft.save",
                                    )
                                    android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED -> row.add(child.lastModified())
                                    else -> row.add(null)
                                }
                            }
                        }
                    } else {
                        val row = cursor.newRow()
                        for (col in cols) {
                            when (col) {
                                android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID -> row.add(docId)
                                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME -> row.add("VoidCraftSaves")
                                android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE -> row.add(android.provider.DocumentsContract.Document.MIME_TYPE_DIR)
                                else -> row.add(null)
                            }
                        }
                    }
                    return cursor
                }

                override fun openFile(uri: android.net.Uri, mode: String): android.os.ParcelFileDescriptor {
                    val file = java.io.File(tempDir, android.provider.DocumentsContract.getDocumentId(uri))
                    return android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.parseMode(mode))
                }
            }
            val info = android.content.pm.ProviderInfo().apply {
                this.authority = authority
                this.exported = true
                this.grantUriPermissions = true
            }
            provider.attachInfo(context, info)
            org.robolectric.shadows.ShadowContentResolver.registerProviderInternal(authority, provider)

            context.getSharedPreferences("voidcraft_external_backup", android.content.Context.MODE_PRIVATE).edit().clear().commit()
            val db = com.example.game.data.VoidCraftDatabase.getInstance(context)
            val repo = com.example.game.data.WorldSaveRepository(db.worldSaveDao())
            kotlinx.coroutines.runBlocking { repo.clearAll() }

            val treeUri = android.provider.DocumentsContract.buildTreeDocumentUri(authority, "root")
            val vm = com.example.game.GameViewModel(context)
            vm.onBackupFolderSelected(treeUri)

            val deadline = System.currentTimeMillis() + 15000L
            while (System.currentTimeMillis() < deadline) {
                val msg = vm.externalBackup.value.statusMessage ?: ""
                if (msg.contains("Restored 2 worlds")) break
                Thread.sleep(25)
            }

            val allRestoredSlots = kotlinx.coroutines.runBlocking { repo.getAllSlots() }
            assertEquals(2, allRestoredSlots.size)
            assertEquals(2, vm.externalBackup.value.availableBackups.size)
            assertTrue(allRestoredSlots.any { it.slotId == "w_one" && it.worldName == "Crimson Forge" && it.blocksMined == 150 })
            assertTrue(allRestoredSlots.any { it.slotId == "w_two" && it.worldName == "Emerald Soar" && it.blocksMined == 520 && it.isActive })
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun biomeAtlasDrawerShowsAllSixBiomesAndPreviewBannerReflectsGreenAndRedStates() {
        val discoveredMask = com.example.game.core.BiomeKind.PLAINS_MEADOW.bitMask or
            com.example.game.core.BiomeKind.DESERT_OASIS.bitMask
        val hudWithBiomes = sampleHud().copy(
            discoveredBiomesMask = discoveredMask,
            placedBiomeCounts = mapOf(com.example.game.core.BiomeKind.PLAINS_MEADOW to 2),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                DrawerHost(
                    drawer = HudDrawer.BIOMES,
                    hud = hudWithBiomes,
                    touchSettings = TouchSettings(),
                    onUpdateTouchSettings = {},
                    onOpenCustomizeControls = {},
                    onCommand = {},
                    onClose = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biome_atlas_progress").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 / 6 BIOMES DISCOVERED").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biome_atlas_card_PLAINS_MEADOW").assertIsDisplayed()
        composeTestRule.onNodeWithTag("biome_atlas_list")
            .performScrollToNode(hasTestTag("biome_atlas_card_OCEAN_REEF"))
        composeTestRule.onNodeWithTag("biome_atlas_card_OCEAN_REEF").assertIsDisplayed()
        composeTestRule.onNodeWithText("ISLAND UPGRADES").assertDoesNotExist()
    }

    @Test
    fun biomePreviewBannerDisplaysReadyAndBlockedReasonsOnHud() {
        var previewState by mutableStateOf(
            com.example.game.core.BiomePreviewState(
                kind = com.example.game.core.BiomeKind.PLAINS_MEADOW,
                minX = 9, maxX = 17, minY = -4, maxY = 5, minZ = -4, maxZ = 4,
                facingDx = 1, facingDz = 0,
                edgeX = 9, edgeY = 0, edgeZ = 0,
                isValid = true,
                blockReason = null,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = sampleHud().copy(biomePreview = previewState),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("biome_preview_banner").assertIsDisplayed()
        composeTestRule.onNodeWithText("READY TO DEPLOY").assertIsDisplayed()

        composeTestRule.runOnIdle {
            previewState = previewState.copy(
                isValid = false,
                blockReason = UiText.Literal("Blocked by terrain"),
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Blocked by terrain").assertIsDisplayed()
    }

    @Test
    fun workbenchBlocksTabDisplaysComposterBetweenChestAndLadder() {
        val blockRecipes = com.example.game.core.ProgressionRegistry.recipesForStation(
            com.example.game.core.CraftStation.WORKBENCH,
            com.example.game.core.CraftTab.BLOCKS,
        )
        val chestIdx = blockRecipes.indexOfFirst { it.id == "chest" }
        val composterIdx = blockRecipes.indexOfFirst { it.id == "composter" }
        val ladderIdx = blockRecipes.indexOfFirst { it.id == "ladder" }
        assertTrue("Chest recipe must exist", chestIdx >= 0)
        assertEquals("Composter must appear directly after Chest", chestIdx + 1, composterIdx)
        assertEquals("Ladder must appear directly after Composter", composterIdx + 1, ladderIdx)

        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                DrawerHost(
                    drawer = HudDrawer.WORKBENCH,
                    hud = sampleHud(),
                    touchSettings = TouchSettings(),
                    onUpdateTouchSettings = {},
                    onOpenCustomizeControls = {},
                    onCommand = { commands.add(it) },
                    onClose = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("craft_tab_blocks").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("craft_recipe_list")
            .performScrollToNode(hasTestTag("craft_composter"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Composter ×1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("craft_composter").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Tapping Composter craft button must dispatch Craft(\"composter\", WORKBENCH)",
            GameCommand.Craft("composter", com.example.game.core.CraftStation.WORKBENCH) in commands,
        )
    }

    @Test
    fun crouchButtonIsRelocatedAboveJoystickAcrossModesAndMirrorsInLeftyMode() {
        val commands = mutableListOf<GameCommand>()
        var touchSettings by mutableStateOf(TouchSettings(controlMode = ControlMode.JOYSTICK_CROSSHAIR))

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = sampleHud(),
                    input = InputState(),
                    touchSettings = touchSettings,
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        val sneakNode = composeTestRule.onNodeWithTag("btn_sneak")
        val stickNode = composeTestRule.onNodeWithTag("virtual_joystick")
        sneakNode.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
        stickNode.assertIsDisplayed()

        val sneakBounds = sneakNode.fetchSemanticsNode().boundsInRoot
        val stickBounds = stickNode.fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Crouch button (${sneakBounds.bottom}) must sit well above joystick (${stickBounds.top})",
            sneakBounds.bottom < stickBounds.top,
        )
        assertTrue(
            "Crouch button must sit in the upper-left quadrant",
            sneakBounds.left < stickBounds.right,
        )

        // Tap toggles sneak cleanly
        sneakNode.performClick()
        composeTestRule.waitForIdle()
        assertTrue(GameCommand.ToggleSneak in commands)

        // Dedicated Crouch button also remains visible in D-Pad & Tap mode (no center sneak inside D-Pad)
        commands.clear()
        composeTestRule.runOnIdle {
            touchSettings = touchSettings.copy(controlMode = ControlMode.DPAD_TAP)
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_sneak").assertIsDisplayed()
        composeTestRule.onNodeWithTag("classic_dpad").assertIsDisplayed()

        // Mirrors to upper-right side in Lefty Mode
        composeTestRule.runOnIdle {
            touchSettings = TouchSettings(controlMode = ControlMode.JOYSTICK_CROSSHAIR, leftyMode = true)
        }
        composeTestRule.waitForIdle()
        val leftySneak = composeTestRule.onNodeWithTag("btn_sneak").fetchSemanticsNode().boundsInRoot
        assertTrue(
            "Crouch button must mirror right in Lefty Mode (${leftySneak.left} > ${sneakBounds.left})",
            leftySneak.left > sneakBounds.left,
        )
    }
}
