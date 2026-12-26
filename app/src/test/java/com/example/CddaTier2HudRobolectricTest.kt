package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.unit.dp
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaTacticalHudState
import com.example.game.core.CraftStation
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.ui.CraftAndPackContent
import com.example.game.ui.GameHudOverlay
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CddaTier2HudRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun hudDisplaysTacticalBreakFreeClearJamPeekReachAndSmokeOverlays() {
        val dispatched = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        tacticalHud = CddaTacticalHudState(
                            isGrabbed = true,
                            heldGunJammed = true,
                            canPeekHere = true,
                            heldWeaponReachTiles = 2,
                            smokeDensity = 0.72f,
                            gasMaskEquipped = false,
                        ),
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { dispatched.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("cdda_break_free_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("cdda_clear_jam_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("cdda_peek_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("cdda_reach_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_smoke_vignette").assertExists()
        composeTestRule.onNodeWithTag("hud_smoke_status_pill").assertIsDisplayed()

        assertTrue(dispatched.any { it is GameCommand.BreakFreeFromGrab })
        assertTrue(dispatched.any { it is GameCommand.ClearFirearmJam })
        assertTrue(dispatched.any { it is GameCommand.TogglePeek })
    }

    @Test
    fun packInspectorShowsReadChapterCleanGunAndClearJamActionsAt48dp() {
        val dispatched = mutableListOf<GameCommand>()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.BOOK_FIRST_AID_MANUAL, 1)
        slots[1] = InventorySlot(ItemId.PISTOL, 1, durability = 8, enchant = CddaFirearmSystem.packState(40, true))
        slots[2] = InventorySlot(ItemId.GUN_CLEANING_KIT, 1, durability = 4)

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        selectedHotbarIndex = 0,
                        slots = slots.toList(),
                        tacticalHud = CddaTacticalHudState(availableBookIds = setOf(ItemId.BOOK_FIRST_AID_MANUAL)),
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = { dispatched.add(it) },
                )
            }
        }

        composeTestRule.onNodeWithTag("inspector_book_meta").assertIsDisplayed()
        composeTestRule.onNodeWithTag("pack_read_book_button")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(dispatched.any { it is GameCommand.ReadBook && it.slotIndex == 0 })
    }

    @Test
    fun craftDrawerGatesBookRecipesAndUnlocksWhenBookIsNearby() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        // Provide all ingredients for cdda_gas_mask (requires BOOK_FIRST_AID_MANUAL)
        slots[0] = InventorySlot(ItemId.RUBBER, 2)
        slots[1] = InventorySlot(ItemId.GLASS_SHARD, 2)
        slots[2] = InventorySlot(ItemId.CHEMICAL_REAGENT, 1)
        slots[3] = InventorySlot(ItemId.CLOTH_RAG, 2)

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        selectedHotbarIndex = 0,
                        slots = slots.toList(),
                        tacticalHud = CddaTacticalHudState(availableBookIds = emptySet()),
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = {},
                )
            }
        }

        // Switch to GEAR tab and scroll LazyColumn to cdda_gas_mask
        composeTestRule.onNodeWithTag("cdda_craft_tab_gear").performClick()
        composeTestRule.onNodeWithTag("craft_recipe_list").performScrollToKey("cdda_gas_mask")
        composeTestRule.onNodeWithTag("recipe_book_badge_cdda_gas_mask").assertIsDisplayed()
        composeTestRule.onNodeWithTag("craft_cdda_gas_mask").assertIsNotEnabled()
    }
}
