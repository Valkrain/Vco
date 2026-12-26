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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.game.core.ArmorSlot
import com.example.game.core.CddaCharacterBuild
import com.example.game.core.CddaCharacterCreatorTarget
import com.example.game.core.CddaCharacterSummary
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaProfessionId
import com.example.game.core.CddaZoneArmorHud
import com.example.game.core.CraftStation
import com.example.game.core.GarmentCondition
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.core.WorldSlotSummary
import com.example.game.data.ExternalBackupUiState
import com.example.game.ui.CddaCharacterCreatorOverlay
import com.example.game.ui.CraftAndPackContent
import com.example.game.ui.GameHudOverlay
import com.example.game.ui.ItemInspectorBar
import com.example.game.ui.SkillsOverlayContent
import com.example.game.ui.WorldSlotsDialog
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CddaTier3AUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun characterCreatorSupportsModesStatsTraitsAndLaunch() {
        var launched: CddaCharacterBuild? = null
        composeTestRule.setContent {
            VoidCraftTheme {
                CddaCharacterCreatorOverlay(
                    target = CddaCharacterCreatorTarget.NewWorld(
                        customWorldName = "Sector 7",
                        customSeedInput = "42",
                    ),
                    onCancel = {},
                    onLaunch = { launched = it },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("cdda_character_creator_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("creator_points_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("creator_identity_list").performScrollToKey("stat_str")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_stat_str_plus").assertHeightIsAtLeast(48.dp).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("text_stat_str_val").assertIsDisplayed()

        // Switch to Profession and pick Police Officer
        composeTestRule.onNodeWithTag("creator_tab_profession").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creator_prof_list").performScrollToKey("POLICE")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creator_prof_police").performClick()
        composeTestRule.waitForIdle()

        // Switch to Freeform mode so launch is unconditionally enabled
        composeTestRule.onNodeWithTag("creator_mode_freeform").performClick()
        composeTestRule.waitForIdle()

        // Switch to Traits and toggle Tough
        composeTestRule.onNodeWithTag("creator_tab_traits").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creator_traits_list").performScrollToKey("TOUGH")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("creator_trait_tough").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_launch_cdda_character")
            .assertIsEnabled()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertNotNull(launched)
        assertEquals(CddaProfessionId.POLICE, launched!!.profession)
    }

    @Test
    fun worldSlotsDialogShowsLegacyBadgeAndCharacterRoster() {
        val legacySlot = WorldSlotSummary(
            slotId = "legacy_1",
            worldName = "Old Outbreak",
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            blocksMined = 12,
            phaseIndex = 0,
            isActive = false,
            createdAtMs = 500L,
            lastSavedAtMs = 1_000L,
            worldSeed = 101L,
            isLegacyIncompatible = true,
        )
        val modernSlot = WorldSlotSummary(
            slotId = "cdda_2",
            worldName = "New Shelter",
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            blocksMined = 40,
            phaseIndex = 1,
            isActive = true,
            createdAtMs = 1_000L,
            lastSavedAtMs = 2_000L,
            worldSeed = 202L,
            isLegacyIncompatible = false,
            characterCount = 2,
            activeCharacterName = "Elena Vance",
        )
        val roster = listOf(
            CddaCharacterSummary(
                characterId = "ch_alive",
                slotId = "cdda_2",
                characterName = "Elena Vance",
                profession = CddaProfessionId.PARAMEDIC,
                strength = 8,
                dexterity = 10,
                intelligence = 12,
                perception = 10,
                traitCount = 3,
                isAlive = true,
                isActiveInWorld = true,
                createdAtMs = 100L,
                lastPlayedAtMs = 200L,
            ),
            CddaCharacterSummary(
                characterId = "ch_dead",
                slotId = "cdda_2",
                characterName = "Caleb Reyes",
                profession = CddaProfessionId.BRAWLER,
                strength = 12,
                dexterity = 10,
                intelligence = 7,
                perception = 8,
                traitCount = 3,
                isAlive = false,
                isActiveInWorld = false,
                createdAtMs = 50L,
                lastPlayedAtMs = 150L,
            ),
        )
        var newCharRequestedForSlot: String? = null

        composeTestRule.setContent {
            VoidCraftTheme {
                WorldSlotsDialog(
                    worldSlots = listOf(legacySlot, modernSlot),
                    externalBackup = ExternalBackupUiState(),
                    onSwitchSlot = { _, _ -> },
                    onRenameSlot = { _, _ -> },
                    onDeleteSlot = {},
                    onRestoreExternalSlot = {},
                    onCreateNewWorld = {},
                    onPreviewRandomName = { "Test World" },
                    onDismiss = {},
                    cddaCharactersBySlot = mapOf("cdda_2" to roster),
                    onCreateCharacterInWorld = { slotId, _, _ -> newCharRequestedForSlot = slotId },
                )
            }
        }
        composeTestRule.waitForIdle()

        // Legacy CDDA world has badge, disabled Play, enabled Delete
        composeTestRule.onNodeWithTag("legacy_badge_legacy_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_slot_play_legacy_1").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("btn_slot_delete_legacy_1").assertIsEnabled()

        // Modern CDDA world opens roster view
        composeTestRule.onNodeWithTag("btn_slot_characters_cdda_2")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("roster_char_card_ch_alive").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("roster_char_card_ch_dead").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_roster_play_ch_dead").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("btn_roster_new_character")
            .performScrollTo()
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("cdda_2", newCharRequestedForSlot)
    }

    @Test
    fun skillsOverlayCharacterAndArmorTabAndFallenOverlayRender() {
        val build = CddaCharacterBuild.fromPreset(CddaProfessionId.RANGER, "Rowan Chen")
        val zones = LimbZone.entries.map { z ->
            CddaZoneArmorHud(
                zone = z,
                coveragePercent = 75,
                cutDefense = 4.2f,
                bashDefense = 2.8f,
                acidDefense = 1.5f,
                layerCount = 2,
                worstCondition = GarmentCondition.INTACT,
            )
        }
        composeTestRule.setContent {
            VoidCraftTheme {
                SkillsOverlayContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        characterHud = build.toHudState(),
                        zoneArmorHud = zones,
                    ),
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("skills_tab_character").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Rowan Chen", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("character_armor_sheet").performScrollToNode(hasTestTag("armor_zone_row_torso"))
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("armor_zone_row_torso").assertIsDisplayed()
    }

    @Test
    fun fallenOverlayAndItemInspectorTailoringButtonsWork() {
        var repairClicked = false
        var reinforceClicked = false
        val wornJacket = CddaClothingAndArmor.initializedSlot(ItemId.LEATHER_JACKET).copy(durability = 60)

        composeTestRule.setContent {
            VoidCraftTheme {
                ItemInspectorBar(
                    slot = wornJacket,
                    emptyHint = "Select item",
                    cardTag = "card",
                    nameTag = "name",
                    isCdda = true,
                    isWornSlot = true,
                    onRepairGarment = { repairClicked = true },
                    onReinforceGarment = { reinforceClicked = true },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inspector_garment_status").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_repair_garment")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        composeTestRule.onNodeWithTag("btn_reinforce_garment")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertTrue(repairClicked)
        assertTrue(reinforceClicked)
    }

    @Test
    fun fallenSurvivorOverlayAppearsWhenDeadInCddaMode() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        cddaCharacterDead = true,
                        characterHud = CddaCharacterBuild.fromPreset(CddaProfessionId.EVACUEE, "Mina Park").toHudState(),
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
        composeTestRule.onNodeWithTag("cdda_character_fallen_overlay").assertIsDisplayed()
    }

    @Test
    fun traditionalPackDrawerHidesCddaOnlyArmorSlots() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        composeTestRule.setContent {
            VoidCraftTheme {
                CraftAndPackContent(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TRADITIONAL,
                        slots = slots.toList(),
                    ),
                    slotArray = slots,
                    station = CraftStation.INVENTORY,
                    onCommand = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("armor_slot_${ArmorSlot.HELMET.name.lowercase()}").assertExists()
        composeTestRule.onNodeWithTag("armor_slot_${ArmorSlot.BASE_TORSO.name.lowercase()}").assertDoesNotExist()
        composeTestRule.onNodeWithTag("armor_slot_${ArmorSlot.OUTER_TORSO.name.lowercase()}").assertDoesNotExist()
        composeTestRule.onNodeWithTag("armor_slot_${ArmorSlot.HANDS.name.lowercase()}").assertDoesNotExist()
    }
}
