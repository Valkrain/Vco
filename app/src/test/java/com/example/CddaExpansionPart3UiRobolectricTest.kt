package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.game.core.ActiveMetalworkHud
import com.example.game.core.BowAmmoType
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.MetalworkStationKind
import com.example.game.core.OvermapHudSnapshot
import com.example.game.core.OvermapNote
import com.example.game.core.OvermapWaypoint
import com.example.game.core.OvermapWaypointBearing
import com.example.game.core.OvermapZTier
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.TacticalOvermapDrawer
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CddaExpansionPart3UiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hudShowsWaypointCompassBowAmmoCycleAndLodgedPickup() {
        val commands = ArrayList<GameCommand>()
        val slots = MutableList(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.SURVIVAL_LONGBOW, 1)
        slots[1] = InventorySlot(ItemId.BROADHEAD_ARROW, 6)

        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            selectedHotbarIndex = 0,
            slots = slots,
            selectedBowAmmo = BowAmmoType.BROADHEAD_ARROW,
            bowAmmoCount = 6,
            nearbyLodgedCount = 2,
            nearestLodgedLabel = "Broadhead Arrow",
            waypointBearing = OvermapWaypointBearing(
                label = "Safehouse",
                relativeAngleDeg = 25f,
                distanceMeters = 140,
                distanceSectors = 2,
                targetZTier = OvermapZTier.SURFACE,
                arrived = false,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = hud,
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_waypoint_compass")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)

        composeTestRule.onNodeWithTag("btn_cycle_bow_ammo")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.contains(GameCommand.CycleBowAmmo))

        composeTestRule.onNodeWithTag("btn_pickup_lodged")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.contains(GameCommand.PickupNearestLodgedProjectile))
    }

    @Test
    fun hudRendersMetalworkStationDialogAndEmitsKilnCommands() {
        val commands = ArrayList<GameCommand>()
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
            activeMetalwork = ActiveMetalworkHud(
                x = 4,
                y = 2,
                z = -3,
                kind = MetalworkStationKind.CHARCOAL_KILN,
                activeWoodLogs = 2,
                cookProgressRatio = 0.5f,
                readyCharcoal = 4,
                nearbyHasForge = false,
                nearbyHasAnvil = false,
                charcoalInInventory = 0,
                woodLogsInInventory = 3,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = hud,
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { commands.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("metalwork_station_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_kiln_load_log")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_kiln_collect")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(commands.any { it is GameCommand.LoadKilnLog })
        assertTrue(commands.any { it is GameCommand.CollectKilnCharcoal })
    }

    @Test
    fun overmapDrawerShowsFiltersPresetsAndClearedToggle() {
        val commands = ArrayList<GameCommand>()
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            overmap = OvermapHudSnapshot(
                currentOmX = 0,
                currentOmZ = 0,
                currentZTier = OvermapZTier.SURFACE,
                notes = listOf(OvermapNote(0, 0, OvermapZTier.SURFACE, "Safehouse", 0xFF34D399, "SAFE", false)),
                activeWaypoint = OvermapWaypoint(0, 0, OvermapZTier.SURFACE, "Safehouse"),
            ),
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

        composeTestRule.onNodeWithTag("btn_overmap_filter_cleared")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        composeTestRule.onNodeWithTag("btn_overmap_preset_lab")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.any { it is GameCommand.AddOvermapNote && it.presetCode == "LAB" })

        composeTestRule.onNodeWithTag("btn_overmap_toggle_cleared")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.any { it is GameCommand.ToggleOvermapCleared })
    }

    @Test
    fun contextualTouchTargetsHideUntilUsable() {
        val slots = MutableList(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.COMPOUND_CROSSBOW, 1)

        // Quiet state with empty holster/sheath, crossbow held, and no threat nearby
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        selectedHotbarIndex = 0,
                        slots = slots,
                        tacticalHud = com.example.game.core.CddaTacticalHudState(
                            wearingHolster = true,
                            wearingSheath = true,
                            hasNearbyThreat = false,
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

        composeTestRule.onNodeWithTag("cdda_shove_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("cdda_block_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("cdda_holster_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("cdda_sheath_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("btn_cycle_bow_ammo").assertDoesNotExist()
    }
}
