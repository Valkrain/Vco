package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.CddaPhysicalFluidEngine
import com.example.game.core.CddaPowerGridManager
import com.example.game.core.ContainerCoord
import com.example.game.core.FluidDomain
import com.example.game.core.FluidKind
import com.example.game.core.FluidPhase
import com.example.game.core.FluidReactionEvent
import com.example.game.core.GameCommand
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PowerGridInspectorHudState
import com.example.game.core.PowerNodeKind
import com.example.game.ui.PowerGridInspectorBar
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
class Tier3Wave1FluidsAndPowerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun expandedFluids_enforceChemicalDomainAndPreserveWaterCodeZero() {
        assertEquals(0, FluidKind.CLEAN_WATER.code)
        assertEquals(FluidDomain.CHEMICAL_CLASS, FluidKind.ACID.domain)
        assertEquals(FluidDomain.CHEMICAL_CLASS, FluidKind.BLEACH.domain)
        assertEquals(FluidDomain.CHEMICAL_CLASS, FluidKind.AMMONIA.domain)
        assertEquals(FluidDomain.CHEMICAL_CLASS, FluidKind.ALCOHOL.domain)
        assertEquals(FluidDomain.CHEMICAL_CLASS, FluidKind.SOLVENT.domain)
        assertEquals(FluidDomain.CHEMICAL_CLASS, FluidKind.BARK_TANNIN.domain)
        assertEquals(FluidDomain.POTABLE_CLASS, FluidKind.MILK.domain)

        val slots = Array(36) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.ACID_BOTTLE, 1)
        slots[1] = InventorySlot(ItemId.WATER_JERRYCAN, 1, durability = 0)
        slots[2] = InventorySlot(ItemId.CHEMICAL_CAN, 1, durability = 0)

        val blocked = CddaLiquidSystem.decant(slots, fromIndex = 0, toIndex = 1)
        assertFalse("Chemical acid must never pour into potable jerrycan", blocked.succeeded)

        val ok = CddaLiquidSystem.decant(slots, fromIndex = 0, toIndex = 2)
        assertTrue("Acid bottle should pour cleanly into empty Chemical Jug", ok.succeeded)
        val jugState = CddaLiquidSystem.inspectSlot(slots[2])!!
        assertEquals(FluidKind.ACID, jugState.fluid)
        assertEquals(1, jugState.charges)
        assertEquals(ItemId.EMPTY_BOTTLE, slots[0].itemId)
    }

    @Test
    fun physicalFluids_flowDownhillSpreadFreezeBoilIgniteAndReact() {
        val engine = CddaPhysicalFluidEngine()

        // 1) Downhill gravity flow from y=5 into air at y=4
        engine.pourAt(10, 5, 10, FluidKind.CLEAN_WATER, amount = 3, ambientTempC = 20f)
        engine.tick(
            dtSeconds = 0.4f,
            ambientTempC = 20f,
            isSolidBlock = { _, y, _ -> y <= 3 },
            isHeatNear = { _, _, _ -> false },
        )
        assertNull("Water at y=5 should drain downward into y=4", engine.cellAt(10, 5, 10))
        assertEquals(3, engine.cellAt(10, 4, 10)?.depth)

        // 2) Lateral horizontal spread across flat floor (y=3 solid)
        engine.tick(
            dtSeconds = 0.4f,
            ambientTempC = 20f,
            isSolidBlock = { _, y, _ -> y <= 3 },
            isHeatNear = { _, _, _ -> false },
        )
        assertTrue("Puddle depth 3 should spread to neighbors", engine.cells.size >= 2)

        // 3) Freeze water below 0C while alcohol stays liquid
        engine.clear()
        engine.pourAt(2, 4, 2, FluidKind.CLEAN_WATER, amount = 1, ambientTempC = 20f)
        engine.pourAt(4, 4, 2, FluidKind.ALCOHOL, amount = 1, ambientTempC = 20f)
        engine.tick(dtSeconds = 1.5f, ambientTempC = -15f, isSolidBlock = { _, y, _ -> y <= 3 }, isHeatNear = { _, _, _ -> false })
        engine.tick(dtSeconds = 1.5f, ambientTempC = -15f, isSolidBlock = { _, y, _ -> y <= 3 }, isHeatNear = { _, _, _ -> false })
        engine.tick(dtSeconds = 1.5f, ambientTempC = -15f, isSolidBlock = { _, y, _ -> y <= 3 }, isHeatNear = { _, _, _ -> false })
        assertEquals(FluidPhase.FROZEN, engine.cellAt(2, 4, 2)?.phase)
        assertEquals(FluidPhase.LIQUID, engine.cellAt(4, 4, 2)?.phase)

        // 4) Bleach + Ammonia -> Toxic Gas Cloud
        engine.clear()
        engine.pourAt(0, 4, 0, FluidKind.BLEACH, amount = 2, ambientTempC = 20f)
        val mixEvents = engine.pourAt(0, 4, 0, FluidKind.AMMONIA, amount = 2, ambientTempC = 20f)
        assertTrue(mixEvents.any { it is FluidReactionEvent.ToxicGasCloud })

        // 5) Alcohol ignites near heat & Murky Water boils pure
        engine.clear()
        engine.pourAt(6, 4, 6, FluidKind.ALCOHOL, amount = 1, ambientTempC = 25f)
        engine.pourAt(8, 4, 8, FluidKind.MURKY_WATER, amount = 1, ambientTempC = 95f)
        val heatReport = engine.tick(
            dtSeconds = 1.5f,
            ambientTempC = 95f,
            isSolidBlock = { _, y, _ -> y <= 3 },
            isHeatNear = { x, _, _ -> x == 6 || x == 8 },
        )
        assertTrue(heatReport.events.any { it is FluidReactionEvent.IgnitedPuddle && it.kind == FluidKind.ALCOHOL })
        assertNull("Ignited alcohol puddle should be consumed", engine.cellAt(6, 4, 6))
        engine.tick(
            dtSeconds = 1.5f,
            ambientTempC = 110f,
            isSolidBlock = { _, y, _ -> y <= 3 },
            isHeatNear = { x, _, _ -> x == 8 },
        )
        assertEquals(FluidKind.CLEAN_WATER, engine.cellAt(8, 4, 8)?.kind)

        // 6) Leak source drips & persists across round-trip
        engine.registerLeak(12, 4, 12, FluidKind.ACID, ratePerSec = 1.0f, totalCharges = 4)
        engine.tick(dtSeconds = 1.2f, ambientTempC = 20f, isSolidBlock = { _, y, _ -> y <= 3 }, isHeatNear = { _, _, _ -> false })
        assertNotNull(engine.cellAt(12, 4, 12))
        val hazard = engine.contactHazardAt(12.5f, 4.0f, 12.5f)
        assertNotNull("Standing in Acid should report positive DPS hazard", hazard)

        val serialized = engine.serialize()
        val restored = CddaPhysicalFluidEngine()
        restored.deserialize(serialized)
        assertEquals(engine.cells.size, restored.cells.size)
        assertEquals(engine.leaks.size, restored.leaks.size)
        assertEquals(FluidKind.ACID, restored.cellAt(12, 4, 12)?.kind)
    }

    @Test
    fun powerGrid_cableLinksBridgeOutOfRangeClustersAndSupportAppliances() {
        val grid = CddaPowerGridManager()
        // Hub A: Generator + Battery + Welding Rig (-180W)
        val gen = grid.placeNode(0, 4, 0, PowerNodeKind.FUEL_GENERATOR, initialFuel = 100f)
        val bat = grid.placeNode(2, 4, 0, PowerNodeKind.BATTERY_BANK)
        grid.placeNode(4, 4, 0, PowerNodeKind.WELDING_RIG)

        // Hub B (far beyond LINK_RADIUS=10): Electric Oven (-120W) + Electric Fence (-40W)
        val oven = grid.placeNode(22, 4, 0, PowerNodeKind.ELECTRIC_OVEN)
        val fence = grid.placeNode(24, 4, 0, PowerNodeKind.ELECTRIC_FENCE)

        // Before cabling, Hub B has no power and reports OVERLOADED
        val unlinkedSnap = grid.clusterSnapshotFor(oven.x, oven.y, oven.z, dayTime = 0.5f, weatherSolarMult = 1f)!!
        assertFalse(unlinkedSnap.isPowered)
        assertTrue(unlinkedSnap.isOverloaded)
        assertEquals(1, unlinkedSnap.ovenCount)
        assertEquals(1, unlinkedSnap.electricFenceCount)

        // Link Hub A -> Hub B with physical extension cable
        assertTrue(grid.linkCable(gen.coord, oven.coord))
        val linkedSnap = grid.clusterSnapshotFor(oven.x, oven.y, oven.z, dayTime = 0.5f, weatherSolarMult = 1f)!!
        assertTrue(linkedSnap.isPowered)
        assertFalse(linkedSnap.isOverloaded)
        assertEquals(1, linkedSnap.cableLinkCount)
        assertEquals(1, linkedSnap.weldingRigCount)
        assertEquals(1, linkedSnap.electricFenceCount)
        assertEquals(320f, linkedSnap.generationWatts, 0.1f)
        // Load: 180 + 120 + 40 = 340W -> draining battery (-20W net)
        assertEquals(340f, linkedSnap.loadWatts, 0.1f)
        assertTrue(linkedSnap.estimatedRuntimeSeconds > 0)

        // Electric fence shock draws battery power
        val batBefore = bat.chargeKj
        assertTrue(grid.triggerElectricFenceShock(fence.x, fence.y, fence.z, dayTime = 0.5f, weatherSolarMult = 1f))
        assertTrue(bat.chargeKj < batBefore)

        // Persistence round-trip for nodes + cables
        val nodesBlob = grid.serialize()
        val cablesBlob = grid.serializeCables()
        val reloaded = CddaPowerGridManager()
        reloaded.deserialize(nodesBlob)
        reloaded.deserializeCables(cablesBlob)
        assertTrue(reloaded.isNodePowered(oven.x, oven.y, oven.z, dayTime = 0.5f, weatherSolarMult = 1f))
        assertEquals(1, reloaded.allCableLinks().size)

        // Cutting cable isolates Hub B again
        assertEquals(1, reloaded.unlinkCablesAt(oven.coord))
        assertFalse(reloaded.isNodePowered(oven.x, oven.y, oven.z, dayTime = 0.5f, weatherSolarMult = 1f))
        assertFalse(reloaded.isNodePowered(fence.x, fence.y, fence.z, dayTime = 0.5f, weatherSolarMult = 1f))
    }

    @Test
    fun powerGridInspectorBar_displaysOverloadCablesAndApplianceActions() {
        val grid = CddaPowerGridManager()
        val oven = grid.placeNode(5, 4, 5, PowerNodeKind.ELECTRIC_OVEN)
        val snap = grid.clusterSnapshotFor(oven.x, oven.y, oven.z, dayTime = 0.5f, weatherSolarMult = 1f)!!
        val commands = mutableListOf<GameCommand>()

        composeRule.setContent {
            VoidCraftTheme {
                PowerGridInspectorBar(
                    inspector = PowerGridInspectorHudState(
                        x = oven.x,
                        y = oven.y,
                        z = oven.z,
                        nodeKind = PowerNodeKind.ELECTRIC_OVEN,
                        nodeEnabled = true,
                        fuelPercent = 0f,
                        cluster = snap,
                        nodeCableCount = 1,
                        isPendingCableSource = false,
                        hasPendingCableSource = false,
                    ),
                    onCommand = { commands += it },
                )
            }
        }

        composeRule.onNodeWithText("Electric Oven").assertIsDisplayed()
        composeRule.onNodeWithText("Cluster: 1 nodes · OVERLOADED").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_use_power_appliance").performClick()
        composeRule.onNodeWithTag("btn_link_power_cable").performClick()
        composeRule.onNodeWithTag("btn_cut_power_cables").performClick()

        assertTrue(commands.any { it is GameCommand.UsePowerAppliance })
        assertTrue(commands.any { it is GameCommand.LinkPowerCable })
        assertTrue(commands.any { it is GameCommand.CutPowerCables })
    }
}
