package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.example.game.core.ActiveBossHud
import com.example.game.core.CreatureAnatomy
import com.example.game.core.CreatureBodyState
import com.example.game.core.DragonHud
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.LimbZone
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.ui.GameHudOverlay
import com.example.ui.theme.VoidCraftTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h400dp-land")
class CreatureBodyPartHudRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun targetCreatureCardDisplaysCrawlerBadgeAndAllSixBodySegmentPips() {
        val monsterBody = CreatureBodyState(
            maxTotalHp = 60f,
            anatomy = CreatureAnatomy.HUMANOID,
            allowDestruction = true,
        )
        monsterBody.applyHit(LimbZone.LEFT_LEG, 30f, isCrit = true)
        monsterBody.applyHit(LimbZone.RIGHT_LEG, 30f, isCrit = true)
        monsterBody.applyHit(LimbZone.LEFT_ARM, 10f, isCrit = false)

        val hudTarget = monsterBody.toHudState(
            name = "Brute",
            hp = 24f,
            maxHp = 60f,
            accentHex = 0xFFEF4444,
            lastHitLabel = "Right Leg",
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        targetCreature = hudTarget,
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_target_creature_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_target_crawler_badge").assertIsDisplayed()
        composeTestRule.onNodeWithText("BRUTE").assertIsDisplayed()
        for (zone in LimbZone.entries) {
            composeTestRule.onNodeWithTag("hud_target_seg_${zone.name.lowercase()}").assertIsDisplayed()
        }
    }

    @Test
    fun wildlifeTargetCardUsesAnatomySpecificShortLabelsWithoutCrawlerBadge() {
        val dolphinBody = CreatureBodyState(
            maxTotalHp = 20f,
            anatomy = CreatureAnatomy.AQUATIC,
            allowDestruction = false,
        )
        dolphinBody.applyHit(LimbZone.LEFT_ARM, 12f)

        val hudTarget = dolphinBody.toHudState(
            name = "Dolphin",
            hp = 12f,
            maxHp = 20f,
            accentHex = 0xFF34D399,
            lastHitLabel = "Left Fin",
        )

        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.CLASSIC,
                        targetCreature = hudTarget,
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("hud_target_creature_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hud_target_crawler_badge").assertDoesNotExist()
        composeTestRule.onNodeWithText("DOLPHIN").assertIsDisplayed()
        composeTestRule.onNodeWithText("LF").assertIsDisplayed()
        composeTestRule.onNodeWithText("FK").assertIsDisplayed()
    }

    @Test
    fun cddaHudHidesBossAltarButtonAndTraditionalBossDragonBars() {
        composeTestRule.setContent {
            VoidCraftTheme {
                GameHudOverlay(
                    hud = HudSnapshot(
                        loaded = true,
                        worldMode = WorldMode.TIME_FREEZE_DEBUG,
                        activeBoss = ActiveBossHud(
                            bossId = 0,
                            name = "Meadow Warden",
                            title = "Guardian of the Glade",
                            hp = 80f,
                            maxHp = 100f,
                            accentHex = 0xFF34D399,
                        ),
                        activeDragon = DragonHud(
                            hp = 150f,
                            maxHp = 180f,
                            crystalsAlive = 4,
                        ),
                        showVictoryBanner = true,
                    ),
                    input = InputState(),
                    touchSettings = TouchSettings(),
                    onCommand = {},
                    onToggleDrawer = {},
                    onTogglePause = {},
                )
            }
        }

        composeTestRule.onNodeWithTag("btn_open_altar").assertDoesNotExist()
        composeTestRule.onNodeWithText("MEADOW WARDEN").assertDoesNotExist()
        composeTestRule.onNodeWithText("ENDER VOID DRAGON").assertDoesNotExist()
        composeTestRule.onNodeWithTag("btn_fight_again").assertDoesNotExist()
    }
}
