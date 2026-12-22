package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.game.core.HudSnapshot
import com.example.game.core.WorldMode
import com.example.game.core.WorldSlotSummary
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
class TraditionalWorldUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun newWorldModalDisplaysSeedFieldShuffleAndTraditionalCardOnCompactLandscape() {
        var launchedMode: WorldMode? = null
        var launchedName: String? = null
        var launchedSeed: String? = null

        composeTestRule.setContent {
            VoidCraftTheme {
                TitleOverlay(
                    hud = HudSnapshot(hasExistingSave = false),
                    onPlay = {},
                    onNewWorld = {},
                    onOpenSettings = {},
                    onPreviewRandomSeed = { "88442211" },
                    onNewWorldWithSeed = { mode, name, seed ->
                        launchedMode = mode
                        launchedName = name
                        launchedSeed = seed
                    },
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_new_world").performClick()
        composeTestRule.onNodeWithTag("input_new_world_name").performScrollTo().performTextReplacement("Highland Vale")
        composeTestRule.onNodeWithTag("input_new_world_seed").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_shuffle_world_seed")
            .performScrollTo()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_mode_traditional")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()

        assertEquals(WorldMode.TRADITIONAL, launchedMode)
        assertEquals("Highland Vale", launchedName)
        assertEquals("88442211", launchedSeed)
    }

    @Test
    fun savedWorldsDialogShowsTraditionalModeAndSeedBadge() {
        val slots = listOf(
            WorldSlotSummary(
                slotId = "slot_trad_1",
                worldName = "Cedar Ridge",
                worldMode = WorldMode.TRADITIONAL,
                blocksMined = 12,
                phaseIndex = 0,
                isActive = true,
                createdAtMs = 1000L,
                lastSavedAtMs = 2000L,
                worldSeed = 551199L,
            ),
        )
        composeTestRule.setContent {
            VoidCraftTheme {
                TitleOverlay(
                    hud = HudSnapshot(
                        hasExistingSave = true,
                        slotId = "slot_trad_1",
                        worldName = "Cedar Ridge",
                        worldMode = WorldMode.TRADITIONAL,
                        worldSeed = 551199L,
                    ),
                    worldSlots = slots,
                    onPlay = {},
                    onNewWorld = {},
                    onOpenSettings = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_title_worlds").performClick()
        composeTestRule.onNodeWithText("SEED 551199").assertIsDisplayed()
        composeTestRule.onNodeWithTag("world_slot_card_slot_trad_1").assertIsDisplayed()
    }
}
