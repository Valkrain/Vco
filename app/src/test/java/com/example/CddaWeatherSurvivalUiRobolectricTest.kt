package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.example.game.core.BodyMedicalHudState
import com.example.game.core.BodyThermalTier
import com.example.game.core.CddaSeason
import com.example.game.core.ChestSessionHud
import com.example.game.core.CraftStation
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbHealthState
import com.example.game.core.LimbZone
import com.example.game.core.MoraleCategory
import com.example.game.core.MoraleEntry
import com.example.game.core.TouchSettings
import com.example.game.core.WeatherHudState
import com.example.game.core.WeatherKind
import com.example.game.core.WorldMode
import com.example.game.sim.GrowthNode
import com.example.game.ui.BodyMedicalDrawerContent
import com.example.game.ui.ChestDrawerContent
import com.example.game.ui.CraftAndPackContent
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.SkillsOverlayContent
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CddaWeatherSurvivalUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hudDisplaysWeatherPillAndConditionalThermalHazardPill() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        weather = WeatherHudState(
                            season = CddaSeason.WINTER,
                            weather = WeatherKind.BLIZZARD,
                            feelsLikeTempC = -14,
                            bodyThermalTier = BodyThermalTier.HYPOTHERMIA,
                            maxWetnessPercent = 65,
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

        composeTestRule.onNodeWithTag("hud_cdda_zone_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_weather_pill").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_thermal_pill").assertDoesNotExist()
    }

    @Test
    fun bodyDrawerShowsPerLimbThermalAndMoraleFocusCard() {
        val limbs = LimbZone.entries.map { zone ->
            LimbHealthState(
                zone = zone,
                temperatureC = if (zone == LimbZone.TORSO) 34.2f else 36.8f,
                wetness = if (zone == LimbZone.TORSO) 55f else 10f,
            )
        }
        composeTestRule.setContent {
            VoidCraftTheme {
                BodyMedicalDrawerContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        weather = WeatherHudState(
                            season = CddaSeason.AUTUMN,
                            weather = WeatherKind.RAIN,
                            feelsLikeTempC = 6,
                            isSheltered = true,
                            nearHeatSource = true,
                            isDrying = true,
                            bodyThermalTier = BodyThermalTier.CHILLY,
                        ),
                        bodyMedical = BodyMedicalHudState(
                            limbs = limbs,
                            morale = 18,
                            focus = 135,
                            focusXpMultiplier = 1.21f,
                            moraleEntries = listOf(
                                MoraleEntry("hot_meal", "Hot Meal", 18, 240f, MoraleCategory.FOOD),
                            ),
                        ),
                    ),
                    onCommand = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("body_morale_focus_card").assertExists()
        composeTestRule.onNodeWithTag("body_morale_badge").assertExists()
        composeTestRule.onNodeWithTag("morale_moodlet_hot_meal").assertExists()
        composeTestRule.onNodeWithTag("limb_thermal_to", useUnmergedTree = true).assertExists()
    }

    @Test
    fun skillsOverlayShowsFocusXpMultiplierBannerInCddaMode() {
        composeTestRule.setContent {
            VoidCraftTheme {
                SkillsOverlayContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        bodyMedical = BodyMedicalHudState(
                            morale = 22,
                            focus = 140,
                            focusXpMultiplier = 1.24f,
                        ),
                    ),
                )
            }
        }

        composeTestRule.onNodeWithTag("skills_focus_xp_banner").assertIsDisplayed()
    }

    @Test
    fun packInspectorShowsFreshnessBadgeAnd48dpDiscardButtonForRottenFood() {
        val commands = mutableListOf<GameCommand>()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.COOKED_RATION, 1, spoilSeconds = 9999f)

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        slots = slots.toList(),
                        selectedHotbarIndex = 0,
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = { commands.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("inspector_freshness_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_discard_inspected")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf(GameCommand.DiscardSlot(0)), commands)
    }

    @Test
    fun undergroundChestDisplaysCoolStorageBadge() {
        val cellarCoord = GrowthNode.packCoord(0, -4, 0)
        val chestSlots = List(18) { idx ->
            if (idx == 0) InventorySlot(ItemId.COOKED_RATION, 2, spoilSeconds = 200f) else InventorySlot()
        }

        composeTestRule.setContent {
            VoidCraftTheme {
                ChestDrawerContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        activeChest = ChestSessionHud(
                            packedCoord = cellarCoord,
                            slots = chestSlots,
                            title = "Cellar Crate",
                        ),
                    ),
                    onCommand = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("chest_cool_storage_badge").assertIsDisplayed()
    }
}
