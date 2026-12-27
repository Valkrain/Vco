package com.example

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.game.core.BlockId
import com.example.game.core.ButcheryPromptState
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.ContainerCoord
import com.example.game.core.CraftQueueHudEntry
import com.example.game.core.CraftStation
import com.example.game.core.FluidKind
import com.example.game.core.GameCommand
import com.example.game.core.HeatBoilPromptState
import com.example.game.core.HeatBoilRecipeKind
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.ui.CraftAndPackContent
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.ItemInspectorBar
import com.example.game.ui.LiquidDecantDialog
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
class CddaTier5UiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun itemInspector_showsLiquidStatusToolCondAndDispatchesTier5Actions() {
        var drank = false
        var poured = false
        var repaired = false
        var disassembled = false
        val potSpec = CddaLiquidSystem.specFor(ItemId.COOKING_POT)!!
        val potSlot = InventorySlot(
            itemId = ItemId.COOKING_POT,
            count = 1,
            durability = CddaLiquidSystem.packDurability(potSpec, FluidKind.CLEAN_WATER, 4),
        )
        composeTestRule.setContent {
            VoidCraftTheme {
                ItemInspectorBar(
                    slot = potSlot,
                    emptyHint = "Empty",
                    cardTag = "t5_insp",
                    nameTag = "t5_insp_name",
                    isCdda = true,
                    onDrinkLiquid = { drank = true },
                    onPourLiquid = { poured = true },
                    onRepairTool = { repaired = true },
                    onDisassemble = { disassembled = true },
                    disassembleEnabled = false,
                    disassembleHint = "Empty Clean Water first",
                )
            }
        }

        composeTestRule.onNodeWithTag("inspector_liquid_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inspector_disassemble_hint").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_drink_liquid_inspected")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_pour_liquid_inspected")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_repair_tool_inspected")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_disassemble_inspected")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertIsNotEnabled()

        assertTrue(drank)
        assertTrue(poured)
        assertTrue(repaired)
        assertEquals(false, disassembled)
    }

    @Test
    fun liquidDecantDialog_blocksFuelMixingAndTransfersCompatiblePotable() {
        val slots = MutableList(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val jerrySpec = CddaLiquidSystem.specFor(ItemId.WATER_JERRYCAN)!!
        slots[0] = InventorySlot(
            itemId = ItemId.WATER_JERRYCAN,
            count = 1,
            durability = CddaLiquidSystem.packDurability(jerrySpec, FluidKind.CLEAN_WATER, 6),
        )
        slots[1] = InventorySlot(ItemId.METAL_CANTEEN, count = 1, durability = 0)
        slots[2] = InventorySlot(ItemId.FUEL_CAN, count = 1, durability = 256 * FluidKind.GASOLINE.code)

        var targetChosen = -1
        composeTestRule.setContent {
            VoidCraftTheme {
                LiquidDecantDialog(
                    fromSlotIndex = 0,
                    slots = slots,
                    onPourInto = { targetChosen = it },
                    onDismiss = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("liquid_decant_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_decant_target_2")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeTestRule.onNodeWithTag("btn_decant_target_1")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .assertIsEnabled()
            .performClick()
        assertEquals(1, targetChosen)
    }

    @Test
    fun craftDrawer_rendersBatchQueueStripCancelAndBatchButtons() {
        val commands = mutableListOf<GameCommand>()
        val slotArray = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slotArray[0] = InventorySlot(ItemId.WOOD_PLANK, 12)
        slotArray[1] = InventorySlot(ItemId.CORDAGE, 12)
        slotArray[2] = InventorySlot(BlockId.RUBBLE.toInt() and 0xFF, 12)
        slotArray[3] = InventorySlot(ItemId.KINDLING, 12)
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            slots = slotArray.toList(),
            craftQueue = listOf(
                CraftQueueHudEntry(
                    recipeId = "cdda_stone_knife",
                    recipeName = "Stone Knife",
                    remainingUnits = 4,
                    outputItemId = ItemId.STONE_KNIFE,
                ),
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = hud,
                    slotArray = slotArray,
                    station = CraftStation.INVENTORY,
                    onCommand = { commands += it },
                )
            }
        }

        composeTestRule.onNodeWithTag("cdda_craft_queue_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_cancel_craft_queue")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.any { it is GameCommand.CancelCraftQueue })

        composeTestRule.onNodeWithTag("cdda_craft_tab_gear")
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("craft_recipe_list")
            .performScrollToNode(hasTestTag("craft_batch_3_cdda_stone_knife"))
        composeTestRule.onNodeWithTag("craft_batch_3_cdda_stone_knife")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.any { it is GameCommand.CraftBatch && it.recipeId == "cdda_stone_knife" && it.count == 3 })
    }

    @Test
    fun hudOverlay_rendersButcheryAndHeatBoilCardsWithValidTouchTargets() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        targetedButchery = ButcheryPromptState(
                            title = "Butcher's Rack · Cow",
                            subtitle = "Intact · +30% full harvest bonus",
                            progressFraction = 0.33f,
                            animalCorpseId = 12,
                            rackCoord = ContainerCoord(5, 4, 5),
                            primaryLabel = "Field Dress",
                            primaryEnabled = true,
                            hangOrUnhangLabel = "Unhang",
                            hangOrUnhangEnabled = true,
                            isRackHanging = true,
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

        composeTestRule.onNodeWithTag("butchery_prompt_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_butchery_primary")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_butcher_rack_hang")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        assertTrue(commands.any { it is GameCommand.FieldDressCorpse && it.corpseId == 12 })
        assertTrue(commands.any { it is GameCommand.InteractButcherRack && !it.hangNearest })
    }

    @Test
    fun hudOverlay_rendersHeatBoilStationCardAndDispatchesBoilWater() {
        val commands = mutableListOf<GameCommand>()
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        targetedHeatStation = HeatBoilPromptState(
                            x = 7,
                            y = 4,
                            z = 7,
                            blockName = "Campfire",
                            statusText = "Ready — boil 3 Murky Water or render 2× Fat Tallow",
                            progressFraction = 0f,
                            canBoilWater = true,
                            availableMurkyCharges = 3,
                            canRenderTallow = true,
                            availableTallowCount = 2,
                            canCollectOutput = false,
                            collectLabel = "",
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

        composeTestRule.onNodeWithTag("heat_boil_station_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Campfire · Boil & Render", substring = false).assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_heat_boil_water")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_heat_render_tallow")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(
            commands.any {
                it is GameCommand.InteractHeatStation &&
                    it.recipeKind == HeatBoilRecipeKind.BOIL_WATER &&
                    !it.collect
            },
        )
        assertTrue(
            commands.any {
                it is GameCommand.InteractHeatStation &&
                    it.recipeKind == HeatBoilRecipeKind.RENDER_TALLOW &&
                    !it.collect
            },
        )
    }
}
