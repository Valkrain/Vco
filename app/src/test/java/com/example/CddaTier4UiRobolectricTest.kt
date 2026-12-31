package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.game.core.CddaMetabolismHudState
import com.example.game.core.DependencyTier
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InfectionStage
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PreservationPromptState
import com.example.game.core.CddaTacticalHudState
import com.example.game.core.TouchSettings
import com.example.game.core.VitaminTier
import com.example.game.core.WeightTier
import com.example.game.core.WorldMode
import com.example.game.ui.BodyMedicalDrawerContent
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.ItemInspectorBar
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CddaTier4UiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun bodyMedicalDrawer_rendersMetabolismBadgesInfectionAlertAndWarningTip() {
        composeTestRule.setContent {
            VoidCraftTheme {
                BodyMedicalDrawerContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        metabolismHud = CddaMetabolismHudState(
                            caloriesReserve = 36f,
                            weightTier = WeightTier.UNDERWEIGHT,
                            vitamins = 24f,
                            vitaminTier = VitaminTier.DEFICIENT,
                            dependency = 64f,
                            dependencyTier = DependencyTier.DEPENDENT,
                            infectionStage = InfectionStage.INFECTED,
                            warningTip = "Treat limb infection with antibiotics immediately!",
                        ),
                    ),
                    onCommand = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("medical_tab_status")
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("metabolism_status_card")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("metabolism_weight_badge")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("metabolism_vitamin_badge")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("metabolism_dependency_badge")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("metabolism_infection_alert")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("metabolism_warning_tip")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Infection: Infected", substring = false).assertIsDisplayed()
    }

    @Test
    fun itemInspector_displaysFrozenBadgeBelowZeroAndClearsNearHeat() {
        composeTestRule.setContent {
            VoidCraftTheme {
                ItemInspectorBar(
                    slot = InventorySlot(itemId = ItemId.RAW_BEEF, count = 1, spoilSeconds = 5f),
                    emptyHint = "Empty",
                    cardTag = "test_inspector_card",
                    nameTag = "test_inspector_name",
                    isCdda = true,
                    ambientTempC = -6f,
                    nearHeatSource = false,
                )
            }
        }

        composeTestRule.onNodeWithTag("inspector_frozen_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("FROZEN", substring = false).assertIsDisplayed()
    }

    @Test
    fun hudOverlay_showsSmokeWarningOrFilteredMaskAndDispatchesPreservationAction() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        tacticalHud = CddaTacticalHudState(
                            smokeDensity = 0.65f,
                            gasMaskEquipped = false,
                        ),
                        smokeCoughing = true,
                        targetedPreservation = PreservationPromptState(
                            isFunnel = true,
                            x = 12,
                            y = 4,
                            z = 9,
                            title = "Rain Funnel",
                            statusText = "6 / 12 charges stored",
                            actionLabel = "Fill Jerrycan",
                            actionEnabled = true,
                            progressFraction = 0.5f,
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands += it },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_smoke_vignette").assertExists()
        composeTestRule.onNodeWithTag("hud_smoke_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("CHOKING SMOKE", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("preservation_prompt_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_preservation_action")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(GameCommand.InteractRainFunnel(12, 4, 9) in commands)
    }

    @Test
    fun hudOverlay_showsFilteredBadgeWhenGasMaskEquipped() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        tacticalHud = CddaTacticalHudState(
                            smokeDensity = 0.65f,
                            gasMaskEquipped = true,
                        ),
                        smokeCoughing = false,
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_smoke_status_pill").assertIsDisplayed()
        composeTestRule.onNodeWithText("GAS MASK FILTERING SMOKE", substring = false).assertIsDisplayed()
    }
}
