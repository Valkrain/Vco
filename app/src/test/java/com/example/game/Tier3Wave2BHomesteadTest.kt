package com.example.game

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.game.core.CddaAgricultureManager
import com.example.game.core.CddaPotteryKilnManager
import com.example.game.core.CddaSeason
import com.example.game.core.CddaTanningManager
import com.example.game.core.CropVariant
import com.example.game.core.GameCommand
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PotteryRecipeKind
import com.example.game.core.TanningStationKind
import com.example.game.ui.PotteryKilnPromptCard
import com.example.game.ui.TanningPromptCard
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier3Wave2BHomesteadTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun expandedAgriculture_variantsFertilityPlowAndSerialization() {
        val agri = CddaAgricultureManager()

        // Crop variants resolve from expanded seeds and preserve seasonal specs
        assertEquals(CropVariant.CORN, CropVariant.fromSeedItemId(ItemId.CORN_SEEDS))
        assertEquals(CropVariant.POTATO, CropVariant.fromSeedItemId(ItemId.SEED_POTATO))
        assertEquals(CropVariant.TOMATO, CropVariant.fromSeedItemId(ItemId.TOMATO_SEEDS))
        assertEquals(CropVariant.FLAX, CropVariant.fromSeedItemId(ItemId.FLAX_SEEDS))
        assertEquals(CropVariant.MEDICINAL_HERB, CropVariant.fromSeedItemId(ItemId.HERB_SEEDS))
        assertTrue(CddaSeason.SUMMER in CropVariant.CORN.optimalSeasons)

        // Steel hand plow tills 3-tile strips; digging stick tills 1 tile
        assertEquals(3, CddaAgricultureManager.tillStripCountForTool(ItemId.STEEL_PLOW))
        assertEquals(1, CddaAgricultureManager.tillStripCountForTool(ItemId.DIGGING_STICK))

        // Fertility boosts growth multiplier and yield bonus, capping at Tier 3
        val plot = agri.setCropVariant(10, 4, 12, CropVariant.TOMATO)
        assertEquals(0, plot.fertilityTier)
        assertEquals(1.0f, CddaAgricultureManager.fertilityGrowthMultiplier(0), 0.001f)
        agri.applyFertilizer(10, 4, 12, 1) // Compost -> T1
        agri.applyFertilizer(10, 4, 12, 2) // Niter -> T3
        assertEquals(3, agri.get(10, 4, 12)!!.fertilityTier)
        assertNull(agri.applyFertilizer(10, 4, 12, 1))
        assertEquals(2.20f, CddaAgricultureManager.fertilityGrowthMultiplier(3), 0.001f)
        assertEquals(3, CddaAgricultureManager.fertilityYieldBonus(3))

        // 7-field ;AGRI= round-trip preserves fertilityTier & cropVariant
        val encoded = agri.serialize()
        val restored = CddaAgricultureManager()
        restored.deserialize(encoded)
        val rp = restored.get(10, 4, 12)
        assertNotNull(rp)
        assertEquals(3, rp!!.fertilityTier)
        assertEquals(CropVariant.TOMATO, rp.cropVariant)

        // Legacy 5-field ;AGRI= row stays compatible
        val legacy = CddaAgricultureManager()
        legacy.deserialize("3:4:5:80:10")
        val lp = legacy.get(3, 4, 5)
        assertNotNull(lp)
        assertEquals(80f, lp!!.moisture, 0.01f)
        assertEquals(10f, lp.frostDamage, 0.01f)
        assertEquals(0, lp.fertilityTier)
        assertNull(lp.cropVariant)
    }

    @Test
    fun leatherTanningPipeline_curingRackAndBarkTanninVatCyclesAndPersist() {
        val tan = CddaTanningManager()
        tan.placeStation(2, 4, 2, TanningStationKind.CURING_RACK)
        tan.placeStation(6, 4, 2, TanningStationKind.TANNING_VAT)

        // Hide Curing Rack: rain slows air curing realistically
        assertTrue(tan.loadHide(2, 4, 2, count = 1))
        assertEquals(0, tan.advanceTime(1_800f, isRainingOutside = true)) // 0.35x -> 630s
        assertTrue(tan.stationAt(2, 4, 2)!!.elapsedSec < 700f)
        assertEquals(1, tan.advanceTime(3_100f, isRainingOutside = false))
        assertEquals(ItemId.CURED_HIDE to 1, tan.collectOutput(2, 4, 2))

        // Tanning Vat requires Bark Tannin to soak hides
        assertTrue(tan.loadHide(6, 4, 2, count = 1, addTannin = false, makeFurPelt = false))
        assertFalse(tan.stationAt(6, 4, 2)!!.isActive)
        assertEquals(0, tan.advanceTime(10_000f))
        assertTrue(tan.addTannin(6, 4, 2))
        assertTrue(tan.stationAt(6, 4, 2)!!.isActive)
        assertEquals(0, tan.advanceTime(3_600f)) // halfway through 7200s cycle
        assertEquals(50, tan.stationAt(6, 4, 2)!!.progressPercent)

        // Serialization preserves mid-cycle progress
        val restored = CddaTanningManager()
        restored.deserialize(tan.serialize())
        assertEquals(50, restored.stationAt(6, 4, 2)!!.progressPercent)
        assertEquals(1, restored.advanceTime(3_600f))
        assertEquals(ItemId.LEATHER to 1, restored.collectOutput(6, 4, 2))

        // Fur pelt option produces FUR_PELT
        assertTrue(restored.loadHide(6, 4, 2, count = 1, addTannin = true, makeFurPelt = true))
        assertEquals(1, restored.advanceTime(7_200f))
        assertEquals(ItemId.FUR_PELT to 1, restored.collectOutput(6, 4, 2))
    }

    @Test
    fun potteryClayKiln_charcoalBoostCrucibleBonusAndPersist() {
        val kilnMgr = CddaPotteryKilnManager()
        kilnMgr.placeKiln(9, 4, 3)

        assertTrue(kilnMgr.loadPiece(9, 4, 3, PotteryRecipeKind.CRUCIBLE))
        assertEquals(0, kilnMgr.advanceTime(5_000f)) // No fuel -> stays idle

        // Charcoal gives 30% faster firing: 5400 * 0.70 = 3780s
        assertTrue(kilnMgr.addFuel(9, 4, 3, 7_200f, isCharcoal = true))
        assertTrue(kilnMgr.stationOrNull(9, 4, 3)!!.usesCharcoalBoost)
        assertEquals(0, kilnMgr.advanceTime(1_890f)) // 50%
        assertEquals(50, kilnMgr.kilnAt(9, 4, 3)!!.progressPercent)

        val restored = CddaPotteryKilnManager()
        restored.deserialize(kilnMgr.serialize())
        assertEquals(50, restored.kilnAt(9, 4, 3)!!.progressPercent)
        assertEquals(1, restored.advanceTime(1_890f))
        val out = restored.collectFired(9, 4, 3)
        assertEquals(ItemId.CLAY_CRUCIBLE to 1, out)

        assertFalse(CddaPotteryKilnManager.hasCrucibleBonus(listOf(InventorySlot(ItemId.UNFIRED_CRUCIBLE, 1))))
        assertTrue(CddaPotteryKilnManager.hasCrucibleBonus(listOf(InventorySlot(ItemId.CLAY_CRUCIBLE, 1))))
    }

    @Test
    fun tanningAndKilnPromptCards_renderAndDispatchCommands() {
        val tanMgr = CddaTanningManager().also {
            it.placeStation(1, 2, 3, TanningStationKind.TANNING_VAT)
            it.loadHide(1, 2, 3, count = 1, addTannin = true)
            it.advanceTime(7_200f)
        }
        val kilnMgr = CddaPotteryKilnManager().also {
            it.placeKiln(4, 2, 3)
            it.loadPiece(4, 2, 3, PotteryRecipeKind.JAR)
            it.addFuel(4, 2, 3, 7_200f, isCharcoal = true)
            it.advanceTime(4_200f)
        }
        val sent = mutableListOf<GameCommand>()
        composeRule.setContent {
            VoidCraftTheme {
                Column {
                    TanningPromptCard(
                        station = tanMgr.toHudState(tanMgr.stationAt(1, 2, 3)!!),
                        onCommand = { sent.add(it) },
                    )
                    PotteryKilnPromptCard(
                        kiln = kilnMgr.toHudState(kilnMgr.kilnAt(4, 2, 3)!!),
                        onCommand = { sent.add(it) },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("tanning_prompt_card").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_tanning_collect").performClick()
        composeRule.onNodeWithTag("btn_tanning_load").performClick()
        composeRule.onNodeWithTag("kiln_prompt_card").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_kiln_collect").performClick()
        composeRule.onNodeWithTag("btn_kiln_load").performClick()
        composeRule.onNodeWithTag("btn_kiln_fuel").performClick()

        assertTrue(sent.any { it == GameCommand.CollectTanningStation(1, 2, 3) })
        assertTrue(sent.any { it == GameCommand.LoadTanningStation(1, 2, 3, false) })
        assertTrue(sent.any { it == GameCommand.CollectPotteryKiln(4, 2, 3) })
        assertTrue(sent.any { it == GameCommand.LoadPotteryKiln(4, 2, 3) })
        assertTrue(sent.any { it == GameCommand.FuelPotteryKiln(4, 2, 3) })
    }

    private fun CddaPotteryKilnManager.stationOrNull(x: Int, y: Int, z: Int) = kilnAt(x, y, z)
}
