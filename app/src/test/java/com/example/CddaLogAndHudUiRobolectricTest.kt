package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.game.core.CddaTacticalHudState
import com.example.game.core.DirectionalSoundArc
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.SoundArcCategory
import com.example.game.core.StimulantHudSnapshot
import com.example.game.core.TacticalLogCategory
import com.example.game.core.TacticalLogEntry
import com.example.game.core.TouchSettings
import com.example.game.core.VicinityEntry
import com.example.game.core.VicinityEntryKind
import com.example.game.core.WorldMode
import com.example.game.ui.BodyMedicalDrawerContent
import com.example.game.ui.CddaLogAndVicinityDrawer
import com.example.game.ui.GameHudOverlay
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
class CddaLogAndHudUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun gameHudOverlay_showsTickerSoundArcsAndExpandableTopTelemetry() {
        var openedLogDrawer = false
        val tac = CddaTacticalHudState(
            nearbyWildCount = 2,
            filthyWornCount = 1,
            filthyTotalCount = 1,
            tickerEntries = listOf(
                TacticalLogEntry(1L, "D1 08:12", TacticalLogCategory.SOUND, "You hear screeching to the NE."),
                TacticalLogEntry(2L, "D1 08:13", TacticalLogCategory.COMBAT, "Mi-Go slashes Shambler!"),
            ),
            soundArcs = listOf(
                DirectionalSoundArc(1L, relativeBearingDeg = 55f, intensity = 0.85f, category = SoundArcCategory.MIGO_MIMICRY, label = "Mimicry", ttlSec = 1.8f),
            ),
            stimulantHud = StimulantHudSnapshot(
                caffeineLevel = 65,
                isBoosted = true,
                statusLabel = "Boosted",
            ),
        )
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            tacticalHud = tac,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = hud,
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = { drawer ->
                        if (drawer == com.example.game.HudDrawer.LOG_VICINITY) openedLogDrawer = true
                    },
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        // Compact ticker, sound arcs overlay, and expandable telemetry toggle are all present
        composeTestRule.onNodeWithTag("hud_sound_arcs_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_log_ticker")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue("Tapping compact log ticker must open Log/Vicinity drawer", openedLogDrawer)

        // Expand top status telemetry bar to reveal speed, wind, and wildlife count pills
        composeTestRule.onNodeWithTag("hud_top_telemetry_toggle")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_top_telemetry_details").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_cdda_speed_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_wild_nearby_pill").assertIsDisplayed()
    }

    @Test
    fun logAndVicinityDrawer_filtersLogAndDispatchesVicinityActions() {
        val commands = mutableListOf<GameCommand>()
        val tac = CddaTacticalHudState(
            logEntries = listOf(
                TacticalLogEntry(1L, "D1 08:15", TacticalLogCategory.COMBAT, "Critically struck Wolf!"),
                TacticalLogEntry(2L, "D1 08:14", TacticalLogCategory.LOOT, "Picked up Washboard"),
            ),
            vicinityEntries = listOf(
                VicinityEntry(
                    key = "drop_7",
                    kind = VicinityEntryKind.GROUND_ITEM,
                    entityId = 7,
                    itemId = ItemId.LEATHER_JACKET,
                    count = 1,
                    title = "Leather Jacket (Filthy)",
                    subtitle = "1.2m • 1.8kg",
                    distanceMeters = 1.2f,
                    isFilthy = true,
                    canTake = true,
                ),
                VicinityEntry(
                    key = "wild_3",
                    kind = VicinityEntryKind.WILDLIFE_CORPSE,
                    entityId = 3,
                    title = "White-Tail Deer Carcass",
                    subtitle = "1.8m • Fresh game",
                    distanceMeters = 1.8f,
                    canButcher = true,
                ),
            ),
        )
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            tacticalHud = tac,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                CddaLogAndVicinityDrawer(
                    hud = hud,
                    onCommand = { commands.add(it) },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Log tab active by default; filter to Combat only
        composeTestRule.onNodeWithTag("tactical_log_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("log_filter_combat")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Critically struck Wolf!").assertIsDisplayed()

        // Switch to Vicinity tab and trigger Take All + Butcher
        composeTestRule.onNodeWithTag("tab_vicinity_loot")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_vicinity_take_all")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_vicinity_butcher_wild_3")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(commands.any { it is GameCommand.PickupAllGroundDrops })
        assertTrue(commands.any { it == GameCommand.ButcherVicinityCorpse(VicinityEntryKind.WILDLIFE_CORPSE, 3) })
    }

    @Test
    fun medicalDrawer_rendersFilthyHygieneAndStimulantCardsAndDispatchesCommands() {
        val commands = mutableListOf<GameCommand>()
        val tac = CddaTacticalHudState(
            filthyWornCount = 1,
            filthyTotalCount = 2,
            canWashFilthyNow = true,
            stimulantHud = StimulantHudSnapshot(
                caffeineLevel = 40,
                caffeineTolerance = 25,
                isCrashing = true,
                crashSecondsRemaining = 18,
                statusLabel = "Crash 18s",
                coffeeCount = 2,
                energyDrinkCount = 1,
                painkillerCount = 3,
                combatStimCount = 1,
            ),
        )
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            tacticalHud = tac,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                BodyMedicalDrawerContent(
                    hud = hud,
                    onCommand = { commands.add(it) },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_wash_filthy_gear")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeTestRule.onNodeWithTag("medical_stim_crash_badge")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_use_coffee")
            .performScrollTo()
            .assertIsDisplayed()
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(commands.any { it is GameCommand.WashFilthyGarment })
        assertEquals(GameCommand.ConsumeStimulant(ItemId.BREWED_COFFEE), commands.last())
    }
}
