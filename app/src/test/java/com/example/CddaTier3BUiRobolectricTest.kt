package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.game.core.BionicId
import com.example.game.core.CddaCharacterCreatorTarget
import com.example.game.core.CddaCharacterHudState
import com.example.game.core.CddaTrapKind
import com.example.game.core.CddaWorldUnlockLedger
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.MutationId
import com.example.game.core.MutationLine
import com.example.game.core.PowerClusterSnapshot
import com.example.game.core.PowerGridInspectorHudState
import com.example.game.core.PowerNodeKind
import com.example.game.core.TargetedTrapHudState
import com.example.game.core.WorldMode
import com.example.game.core.WorldSlotSummary
import com.example.game.core.WorldTechBlueprint
import com.example.game.data.ExternalBackupUiState
import com.example.game.ui.BodyMedicalDrawerContent
import com.example.game.ui.CddaCharacterCreatorOverlay
import com.example.game.ui.PowerGridInspectorBar
import com.example.game.ui.TrapPromptCard
import com.example.game.ui.WorldSlotsDialog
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
class CddaTier3BUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun bodyMedicalDrawer_switchesBetweenLimbsBionicsAndMutationsTabs() {
        val commands = mutableListOf<GameCommand>()
        val slots = MutableList(InventoryOps.TOTAL_SLOTS) { InventorySlot() }.apply {
            this[0] = InventorySlot(ItemId.CBM_TARGETING, 1)
            this[1] = InventorySlot(ItemId.MUTAGEN_VIAL, 1)
            this[2] = InventorySlot(ItemId.ANESTHETIC_KIT, 1)
        }
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            slots = slots,
            characterHud = CddaCharacterHudState(
                characterName = "Vex",
                bionicPowerKj = 140f,
                maxBionicPowerKj = 200f,
                bionicDrainPerSec = 0.8f,
                installedBionics = listOf(BionicId.FLASHLIGHT),
                activeBionics = setOf(BionicId.FLASHLIGHT),
                nearPoweredAutodoc = true,
                mutations = listOf(MutationId.BEAST_CLAWS),
                mutationLineDoses = mapOf(MutationLine.BEAST to 2),
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                BodyMedicalDrawerContent(hud = hud, onCommand = { commands += it })
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("medical_tab_bionics").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("medical_bionics_tab_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("bionic_power_text").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_toggle_bionic_flashlight").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_install_bionic_0").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected ToggleBionic in $commands", commands.any { it is GameCommand.ToggleBionic && it.bionic == BionicId.FLASHLIGHT })
        assertTrue("Expected InstallBionic in $commands", commands.any { it is GameCommand.InstallBionic && it.slotIndex == 0 })

        composeTestRule.onNodeWithTag("medical_tab_mutations").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("medical_mutations_tab_content").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_inject_mutagen_1").performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        assertTrue("Expected InjectMutagenItem in $commands", commands.any { it is GameCommand.InjectMutagenItem && it.slotIndex == 1 })
    }

    @Test
    fun powerGridInspectorBar_rendersStatsAndDispatchesActions() {
        val commands = mutableListOf<GameCommand>()
        val inspector = PowerGridInspectorHudState(
            x = 2,
            y = 4,
            z = 6,
            nodeKind = PowerNodeKind.FUEL_GENERATOR,
            nodeEnabled = true,
            fuelPercent = 64f,
            cluster = PowerClusterSnapshot(
                nodeCount = 4,
                generationWatts = 320f,
                loadWatts = 25f,
                netWatts = 295f,
                storedKj = 180f,
                maxKj = 400f,
                isPowered = true,
                activeGeneratorCount = 1,
                fridgeCount = 0,
                autodocCount = 0,
                chargerCount = 0,
                worklightCount = 1,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                PowerGridInspectorBar(inspector = inspector, onCommand = { commands += it })
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("power_grid_inspector_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("Fuel Tank: 64%").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_toggle_power_node").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.onNodeWithTag("btn_refuel_generator").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.onNodeWithTag("btn_dismiss_power_inspector").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        assertTrue(commands.any { it is GameCommand.TogglePowerNode })
        assertTrue(commands.any { it is GameCommand.RefuelPowerGenerator })
        assertTrue(commands.any { it is GameCommand.DismissPowerInspector })
    }

    @Test
    fun trapPromptCard_supportsDevicesCheckQuickDisarmAndRearm() {
        val commands = mutableListOf<GameCommand>()
        val armedTrap = TargetedTrapHudState(
            x = 5,
            y = 4,
            z = 9,
            trapKind = CddaTrapKind.BEAR_TRAP,
            armed = true,
            usesLeft = 1,
            playerPlaced = true,
            disarmSuccessPercent = 72,
            devicesLevel = 2,
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                TrapPromptCard(trap = armedTrap, onCommand = { commands += it })
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("trap_prompt_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("ARMED").assertIsDisplayed()
        composeTestRule.onNodeWithText("Disarm (72%)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_trap_disarm_check").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.onNodeWithTag("btn_trap_quick_disarm").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()

        assertEquals(GameCommand.AttemptDisarmTrap(5, 4, 9), commands[0])
        assertEquals(GameCommand.DisarmOrResetTrap(5, 4, 9, reset = false), commands[1])
    }

    @Test
    fun trapPromptCard_sprungTrapShowsRearmAction() {
        val commands = mutableListOf<GameCommand>()
        val sprungTrap = TargetedTrapHudState(
            x = 5,
            y = 4,
            z = 9,
            trapKind = CddaTrapKind.SNARE,
            armed = false,
            usesLeft = 0,
            playerPlaced = true,
            disarmSuccessPercent = 80,
            devicesLevel = 3,
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                TrapPromptCard(trap = sprungTrap, onCommand = { commands += it })
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("SPRUNG").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_trap_rearm").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()

        assertEquals(GameCommand.DisarmOrResetTrap(5, 4, 9, reset = true), commands.single())
    }

    @Test
    fun characterCreator_unlocksTabShowsWorldUnlocksAndEmptyState() {
        val ledger = CddaWorldUnlockLedger().apply {
            unlockBionic(BionicId.POWER_STORAGE)
            unlockSerumLine(MutationLine.ALPHA)
            unlockBlueprint(WorldTechBlueprint.SOLAR_STARTER)
        }
        composeTestRule.setContent {
            VoidCraftTheme {
                CddaCharacterCreatorOverlay(
                    target = CddaCharacterCreatorTarget.ExistingWorld(
                        slotId = "slot_cdda",
                        worldName = "Ashfall",
                        dayNumber = 4,
                        worldUnlockLedger = ledger,
                    ),
                    onCancel = {},
                    onLaunch = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("creator_tab_unlocks").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creator_unlocks_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("creator_unlock_b_power_storage").performClick()
        composeTestRule.waitForIdle()
    }

    @Test
    fun worldSlotsDialog_displaysUnlockCountBadgeForCddaWorld() {
        val slots = listOf(
            WorldSlotSummary(
                slotId = "cdda_1",
                worldName = "Dead Borough",
                worldMode = WorldMode.TIME_FREEZE_DEBUG,
                blocksMined = 120,
                phaseIndex = 0,
                isActive = true,
                createdAtMs = 1L,
                lastSavedAtMs = 2L,
                worldUnlockCount = 3,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                WorldSlotsDialog(
                    worldSlots = slots,
                    externalBackup = ExternalBackupUiState(),
                    onSwitchSlot = { _, _ -> },
                    onRenameSlot = { _, _ -> },
                    onDeleteSlot = {},
                    onRestoreExternalSlot = {},
                    onCreateNewWorld = {},
                    onPreviewRandomName = { "Test" },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("unlocks_badge_cdda_1").assertIsDisplayed()
        composeTestRule.onNodeWithText("3 UNLOCKS").assertIsDisplayed()
    }
}
