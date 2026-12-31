package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
import com.example.game.core.CddaEncumbranceHudState
import com.example.game.core.MartialArtStyleId
import com.example.game.core.NearbyMobEntry
import com.example.game.ui.BodyMedicalDrawerContent
import com.example.game.ui.CddaLogAndVicinityDrawer
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.SkillsOverlayContent
import com.example.game.ui.TacticalOvermapDrawer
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

        // Compact ticker and sound arcs stay live; moved pills and MORE toggle are off the live HUD
        composeTestRule.onNodeWithTag("hud_sound_arcs_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_cdda_zone_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_fps_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_top_telemetry_toggle").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_cdda_speed_pill").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_wild_nearby_pill").assertDoesNotExist()
        composeTestRule.onNodeWithTag("hud_log_ticker")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue("Tapping compact log ticker must open Message Log drawer", openedLogDrawer)
    }

    @Test
    fun standaloneLogDrawer_filtersLogAndShowsNoticesWithoutVicinityTab() {
        val tac = CddaTacticalHudState(
            armedC4Count = 2,
            logEntries = listOf(
                TacticalLogEntry(1L, "D1 08:15", TacticalLogCategory.COMBAT, "Critically struck Wolf!"),
                TacticalLogEntry(2L, "D1 08:14", TacticalLogCategory.LOOT, "Picked up Washboard"),
            ),
        )
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            isHaulingCorpse = true,
            hauledCorpseLabel = "Brute",
            tacticalHud = tac,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                CddaLogAndVicinityDrawer(
                    hud = hud,
                    onCommand = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tab_vicinity_loot").assertDoesNotExist()
        composeTestRule.onNodeWithTag("log_active_notices_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cdda_c4_armed_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_hauling_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tactical_log_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("log_filter_combat")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Critically struck Wolf!").assertIsDisplayed()
    }

    @Test
    fun mapDrawer_envStripAndVicinityTabRenderItemsAndMobs() {
        val commands = mutableListOf<GameCommand>()
        val tac = CddaTacticalHudState(
            nearbyWildCount = 1,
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
            nearbyMobs = listOf(
                NearbyMobEntry(
                    id = "z_1",
                    name = "Zombie Brute",
                    kindLabel = "CHASE",
                    distanceMeters = 6.4f,
                    cardinalDir = "NE",
                    hpRatio = 0.72f,
                    isHostile = true,
                    accentHex = 0xFFEF4444,
                ),
                NearbyMobEntry(
                    id = "w_2",
                    name = "White-Tail Deer",
                    kindLabel = "PREY",
                    distanceMeters = 11.2f,
                    cardinalDir = "W",
                    hpRatio = 1f,
                    isHostile = false,
                    accentHex = 0xFFA3E635,
                ),
            ),
        )
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            nearMinifridgePowered = true,
            tacticalHud = tac,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                TacticalOvermapDrawer(
                    hud = hud,
                    onCommand = { commands.add(it) },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Environment & time strip visible on Map tab
        composeTestRule.onNodeWithTag("overmap_env_strip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_time_scale_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_weather_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_wind_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_wild_nearby_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_minifridge_cooling_badge").assertIsDisplayed()

        // Switch to Vicinity tab and verify items + mobs + commands
        composeTestRule.onNodeWithTag("tab_overmap_vicinity")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("vicinity_mob_row_z_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("vicinity_mob_row_w_2").assertIsDisplayed()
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
    fun medicalDrawer_statusTabRendersHygieneStimulantsAndDispatchesCommands() {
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

        composeTestRule.onNodeWithTag("medical_tab_status")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_thermal_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_stealth_pill").assertIsDisplayed()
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

    @Test
    fun skillsDrawer_characterAndMartialArtsTabsShowMovedReadouts() {
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            cddaSpeed = 95,
            cddaMoveCost = 110,
            cddaMoveModeLabel = "WALK",
            cddaClockLabel = "D2 09:30:00",
            encumbrance = CddaEncumbranceHudState(overburdened = true),
            tacticalHud = CddaTacticalHudState(
                unlockedMartialArts = listOf(MartialArtStyleId.KRAV_MAGA),
                activeMartialArt = MartialArtStyleId.KRAV_MAGA,
                lastTechniqueLabel = "Feint",
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                SkillsOverlayContent(hud = hud)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("skills_tab_character")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("character_armor_sheet")
            .performScrollToNode(hasTestTag("character_movement_load_card"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("character_movement_load_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_cdda_speed_pill").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_enc_warning_pill").assertIsDisplayed()

        composeTestRule.onNodeWithTag("skills_tab_martial_arts")
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("hud_martial_art_pill").assertIsDisplayed()
    }
}
