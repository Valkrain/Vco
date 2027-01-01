package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.game.core.AutoPickupHudState
import com.example.game.core.BaseZone
import com.example.game.core.BaseZoneKind
import com.example.game.core.CddaTacticalHudState
import com.example.game.core.CommonIllness
import com.example.game.core.ContainerBrowserHudState
import com.example.game.core.ContainerCrumbHud
import com.example.game.core.ContainerTargetHud
import com.example.game.core.CraftStation
import com.example.game.core.GameCommand
import com.example.game.core.GlassesCondition
import com.example.game.core.HudSnapshot
import com.example.game.core.IllnessHudState
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.MentalHudState
import com.example.game.core.MoraleThreshold
import com.example.game.core.StimSubstance
import com.example.game.core.StimulantHudSnapshot
import com.example.game.core.SubstanceProfileHud
import com.example.game.core.TouchSettings
import com.example.game.core.TraitGearHudState
import com.example.game.core.WorldMode
import com.example.game.core.ZonesHudState
import com.example.game.ui.BodyMedicalDrawerContent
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
class Update01Tier2UiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun craftAndPackDrawer_zonesTabRendersZonesAndNestedContainerBrowser() {
        val sent = ArrayList<GameCommand>()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.DUFFEL_BAG, 1)

        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            slots = slots.toList(),
            zonesHud = ZonesHudState(
                editMode = false,
                activePaintKind = BaseZoneKind.MEDS,
                zones = listOf(BaseZone(1, BaseZoneKind.MEDS, 0, 0, 2, 2, 4)),
                pendingSortCount = 2,
            ),
            autoPickupHud = AutoPickupHudState(
                enabled = true,
                enabledCategories = setOf(BaseZoneKind.MEDS, BaseZoneKind.FOOD),
            ),
            containersHud = ContainerBrowserHudState(
                rootContainers = listOf(ContainerTargetHud(1, "Duffel Bag", 0, 250, 24000, true)),
                activeContainerId = 1,
                activeLabel = "Duffel Bag",
                activeUsedMl = 250,
                activeCapacityMl = 24000,
                breadcrumbs = listOf(ContainerCrumbHud(1, "Duffel Bag")),
                allContainerCount = 1,
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = hud,
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = { sent.add(it) },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_right_pane_zones").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("zones_manager_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("zones_and_containers_list")
            .performScrollToNode(hasTestTag("nested_container_browser"))
        composeTestRule.onNodeWithTag("nested_container_browser").assertIsDisplayed()
    }

    @Test
    fun bodyMedicalDrawer_rendersTraitGearIllnessSubstancesAndMoraleRefusal() {
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
            tacticalHud = CddaTacticalHudState(
                stimulantHud = StimulantHudSnapshot(
                    profiles = listOf(
                        SubstanceProfileHud(StimSubstance.ALCOHOL, 35, 10, 15, 0, 0),
                        SubstanceProfileHud(StimSubstance.NICOTINE, 25, 8, 20, 0, 0),
                        SubstanceProfileHud(StimSubstance.OPIOID, 40, 12, 30, 0, 0),
                        SubstanceProfileHud(StimSubstance.AMPHETAMINE, 50, 15, 25, 0, 0),
                    ),
                    alcoholCount = 1,
                    nicotineCount = 2,
                    opioidCount = 1,
                    amphetamineCount = 1,
                ),
            ),
            traitGearHud = TraitGearHudState(
                isAsthmatic = true,
                asthmaAttackSeverity = 80,
                inhalerCount = 1,
                isNearSighted = true,
                glassesCondition = GlassesCondition.CRACKED,
                glassesEquipped = true,
                statusAlert = "ASTHMA ATTACK — USE INHALER!",
            ),
            illnessHud = IllnessHudState(
                activeIllness = CommonIllness.INFLUENZA,
                diagnosed = false,
                severityPercent = 55,
                symptomLabels = listOf("Fever / Warmth", "Chills & Shivering"),
                displayTitle = "Undiagnosed Illness",
                cureHint = "Use Diagnose to identify.",
                hasThermometer = true,
                hasActiveCondition = true,
            ),
            mentalHud = MentalHudState(
                threshold = MoraleThreshold.BROKEN,
                moraleTotal = -60,
                blocksCraftAndRead = true,
                guiltSeconds = 45,
                hallucinationIntensity = 50,
                refusalReason = "Too broken to focus on crafting or reading.",
            ),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                BodyMedicalDrawerContent(
                    hud = hud,
                    onCommand = {},
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("medical_tab_status").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("blood_volume_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("trait_gear_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("illness_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("medical_tab_limbs").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("morale_refusal_banner").performScrollTo().assertIsDisplayed()
        assertTrue(hud.mentalHud.blocksCraftAndRead)
    }

    @Test
    fun gameHudOverlay_showsNearSightedBlurHallucinationVignetteAndZoneEditBanner() {
        val sent = ArrayList<GameCommand>()
        val hud = HudSnapshot(
            loaded = true,
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            slots = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
            traitGearHud = TraitGearHudState(isNearSighted = true, visionBlurAlpha = 0.55f),
            hallucinationAlpha = 0.45f,
            zonesHud = ZonesHudState(editMode = true, activePaintKind = BaseZoneKind.FOOD),
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = hud,
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = { sent.add(it) },
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hud_nearsighted_blur").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_hallucination_vignette").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_zone_edit_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_hud_mark_zone_corner").performClick()
        assertTrue(sent.any { it is GameCommand.PaintZoneCornerHere })
    }
}
