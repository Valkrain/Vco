package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.TimeFreezeState
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.TitleOverlay
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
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
}
