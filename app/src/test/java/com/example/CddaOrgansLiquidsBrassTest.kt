package com.example

import com.example.game.core.AnimalCorpseState
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BloodDecalManager
import com.example.game.core.BloodDecalState
import com.example.game.core.ButcheryResolver
import com.example.game.core.ButcheryStage
import com.example.game.core.ButcheryToolTier
import com.example.game.core.CddaFirearmMods
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaPowerGridManager
import com.example.game.core.CddaPreservationSystem
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.ContainerCoord
import com.example.game.core.FirearmModId
import com.example.game.core.FloorBrassManager
import com.example.game.core.FluidKind
import com.example.game.core.FuelFixtureManager
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PowerNodeKind
import com.example.game.core.WaterFixtureManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaOrgansLiquidsBrassTest {

    @Test
    fun fieldDressFreshCowYieldsSeparateHeartLiverAndKidneyAndRackBoostsKidney() {
        val ground = AnimalCorpseState(1, AnimalKind.COW, 0f, 0f, 0f, stage = ButcheryStage.INTACT)
        val groundOut = ButcheryResolver.resolveStageStep(
            corpse = ground,
            fieldDressOnly = true,
            tool = ButcheryToolTier.KNIFE,
            survivalLevel = 2,
            foodHandlingLevel = 1,
            carvingProgress = 0.2f,
            rng = Random(42),
        )
        assertTrue(groundOut.drops.any { it.itemId == ItemId.ANIMAL_HEART && it.count >= 1 })
        assertTrue(groundOut.drops.any { it.itemId == ItemId.ANIMAL_LIVER && it.count >= 1 })
        assertEquals(1, groundOut.drops.first { it.itemId == ItemId.ANIMAL_KIDNEY }.count)

        val racked = AnimalCorpseState(2, AnimalKind.COW, 0f, 0f, 0f, stage = ButcheryStage.INTACT, onRackCoord = ContainerCoord(0, 0, 0))
        val rackOut = ButcheryResolver.resolveStageStep(
            corpse = racked,
            fieldDressOnly = true,
            tool = ButcheryToolTier.KNIFE,
            survivalLevel = 2,
            foodHandlingLevel = 1,
            carvingProgress = 0.2f,
            rng = Random(42),
        )
        assertEquals(2, rackOut.drops.first { it.itemId == ItemId.ANIMAL_KIDNEY }.count)
        assertEquals(ItemId.SMOKED_RATION, CddaPreservationSystem.smokedOutputFor(ItemId.ANIMAL_HEART))
        assertEquals(ItemId.SMOKED_RATION, CddaPreservationSystem.smokedOutputFor(ItemId.ANIMAL_LIVER))
        assertEquals(ItemId.SMOKED_RATION, CddaPreservationSystem.smokedOutputFor(ItemId.ANIMAL_KIDNEY))
    }

    @Test
    fun bloodDecalLifecycleFadeCleanAndPersistenceRoundTrip() {
        val mgr = BloodDecalManager()
        val d = mgr.addDecal(3.2f, 1.0f, -2.4f, intensity = 0.9f, variant = 2)
        assertEquals(3, d.x)
        assertEquals(-3, d.z)
        assertNotNull(mgr.findNearestWithin(3.5f, 1.0f, -2.5f, maxDist = 1.9f))

        val blob = mgr.serialize()
        val restored = BloodDecalManager()
        restored.deserialize(blob)
        assertEquals(1, restored.decals.size)
        assertEquals(3, restored.decals[0].x)
        assertEquals(-3, restored.decals[0].z)
        assertEquals(2, restored.decals[0].variant)

        restored.tick(BloodDecalState.DEFAULT_LIFETIME_SEC * 0.5f)
        assertTrue(restored.decals[0].alpha in 0.4f..0.5f)
        restored.tick(BloodDecalState.DEFAULT_LIFETIME_SEC)
        assertTrue(restored.decals.isEmpty())

        assertTrue(mgr.removeById(d.id))
        assertNull(mgr.findNearestWithin(3.5f, 1.0f, -2.5f, maxDist = 1.9f))
    }

    @Test
    fun waterFixturesDrawCorrectFluidAndDepleteWithPersistence() {
        val mgr = WaterFixtureManager()
        val slots = Array(36) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.METAL_CANTEEN, 1, durability = 0)
        // Puddle yields murky water and depletes after 2 charges
        val puddleDraw = mgr.drawWater(1, 0, 1, BlockId.RAIN_PUDDLE, slots, maxPull = 2)
        assertTrue(puddleDraw.succeeded)
        assertTrue(puddleDraw.depleted)
        assertEquals(FluidKind.MURKY_WATER, puddleDraw.fluid)
        assertEquals(FluidKind.MURKY_WATER, CddaLiquidSystem.inspectSlot(slots[0])?.fluid)

        // Sink yields clean water while >2 charges remain, then murky near bottom
        val sinkSlots = Array(36) { InventorySlot() }
        sinkSlots[0] = InventorySlot(ItemId.WATER_JERRYCAN, 1, durability = 0)
        val sinkFirst = mgr.drawWater(5, 1, 5, BlockId.SINK, sinkSlots, maxPull = 3)
        assertTrue(sinkFirst.succeeded)
        assertEquals(FluidKind.CLEAN_WATER, sinkFirst.fluid)
        assertEquals(2, sinkFirst.remainingCharges)

        val sinkSlots2 = Array(36) { InventorySlot() }
        sinkSlots2[0] = InventorySlot(ItemId.EMPTY_BOTTLE, 4)
        sinkSlots2[1] = InventorySlot(ItemId.METAL_CANTEEN, 1, durability = 0)
        val sinkLow = mgr.drawWater(5, 1, 5, BlockId.SINK, sinkSlots2, maxPull = 2)
        assertTrue(sinkLow.succeeded)
        assertEquals(FluidKind.MURKY_WATER, sinkLow.fluid)

        val restored = WaterFixtureManager()
        restored.deserialize(mgr.serialize())
        assertEquals(0, restored.stateFor(5, 1, 5, BlockId.SINK)?.charges)
    }

    @Test
    fun fuelBarrelGasPumpAndGeneratorSiphoningEnforcePumpAndFuelCan() {
        val mgr = FuelFixtureManager()
        val slots = Array(36) { InventorySlot() }
        val fuelSpec = CddaLiquidSystem.specFor(ItemId.FUEL_CAN)!!
        slots[0] = InventorySlot(ItemId.FUEL_CAN, 1, durability = CddaLiquidSystem.packDurability(fuelSpec, FluidKind.GASOLINE, 2))

        // Blocked without Siphon Pump
        val blocked = mgr.siphonIntoInventory(4, 1, 4, BlockId.GAS_PUMP, slots, maxPull = 4)
        assertFalse(blocked.succeeded)
        assertTrue(blocked.message.contains("Siphon Pump"))

        // Allowed once pump is carried
        slots[1] = InventorySlot(ItemId.SIPHON_PUMP, 1)
        val pulled = mgr.siphonIntoInventory(4, 1, 4, BlockId.GAS_PUMP, slots, maxPull = 4)
        assertTrue(pulled.succeeded)
        assertEquals(4, pulled.transferredCharges)
        assertEquals(6, CddaLiquidSystem.inspectSlot(slots[0])?.charges)

        // Barrel refueling works, gas pump refueling rejected
        mgr.setCharges(8, 1, 8, charges = 10, maxCharges = FuelFixtureManager.BARREL_CAPACITY)
        val refueled = mgr.refuelBarrelFromInventory(8, 1, 8, BlockId.FUEL_BARREL, slots, maxPush = 4)
        assertTrue(refueled.succeeded)
        assertEquals(14, mgr.stateFor(8, 1, 8, BlockId.FUEL_BARREL)?.charges)
        val pumpRefuel = mgr.refuelBarrelFromInventory(4, 1, 4, BlockId.GAS_PUMP, slots, maxPush = 4)
        assertFalse(pumpRefuel.succeeded)

        // Generator siphon helper drains percentage cleanly
        val grid = CddaPowerGridManager()
        grid.placeNode(2, 1, 2, PowerNodeKind.FUEL_GENERATOR, initialFuel = 50f)
        val taken = grid.siphonGeneratorFuel(2, 1, 2, 30f)
        assertEquals(30f, taken, 0.01f)
        assertEquals(20f, grid.nodeAt(2, 1, 2)?.fuelPercent ?: 0f, 0.01f)

        val restored = FuelFixtureManager()
        restored.deserialize(mgr.serialize())
        assertEquals(14, restored.stateFor(8, 1, 8, BlockId.FUEL_BARREL)?.charges)
    }

    @Test
    fun brassCasingFloorGatheringCatcherModAndReloadingRecipesWork() {
        val brass = FloorBrassManager()
        brass.ejectBrass(0, 0, 0, 2)
        brass.ejectBrass(0, 0, 0, 3)
        brass.ejectBrass(10, 0, 10, 4) // out of close reach
        assertEquals(5, brass.totalWithin(0.5f, 0f, 0.5f, maxDist = 2.0f))
        val gathered = brass.gatherWithin(0.5f, 0f, 0.5f, maxDist = 2.0f)
        assertEquals(5, gathered)
        assertEquals(4, brass.stacks.values.sumOf { it.count })

        val restored = FloorBrassManager()
        restored.deserialize(brass.serialize())
        assertEquals(4, restored.totalWithin(10.5f, 0f, 10.5f, maxDist = 2.0f))

        // Brass Catcher sits on bit 0x8000 without colliding with existing mods (0x7E00)
        val pistol = InventorySlot(ItemId.PISTOL, 1)
        val (withSup, _) = CddaFirearmMods.attach(pistol, FirearmModId.SUPPRESSOR)
        val (withBoth, displaced) = CddaFirearmMods.attach(withSup, FirearmModId.BRASS_CATCHER)
        assertNull(displaced)
        assertTrue(CddaFirearmMods.hasMod(withBoth, FirearmModId.SUPPRESSOR))
        assertTrue(CddaFirearmMods.hasMod(withBoth, FirearmModId.BRASS_CATCHER))
        assertTrue(CddaFirearmMods.effectiveStats(withBoth).catchesBrass)
        assertNotNull(ItemRegistry.get(ItemId.MOD_BRASS_CATCHER))
        assertNotNull(CddaRecipeCatalog.findById("cdda_mod_brass_catcher"))
        assertNotNull(CddaRecipeCatalog.findById("cdda_reload_9mm_brass"))
        assertNotNull(CddaRecipeCatalog.findById("cdda_reload_rifle_brass"))

        // Metadata codec round-trips all four new sections
        val encoded = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "",
            unlocked = emptySet(),
            bloodDecalsBlob = "1:0:2:90:10:1",
            floorBrassBlob = brass.serialize(),
            waterFixturesBlob = "3:1:4:2:5:0",
            fuelFixturesBlob = "8:1:8:14:40",
        )
        assertEquals("1:0:2:90:10:1", CddaLockSystem.extractMetaSection(encoded, "BLD"))
        assertEquals(brass.serialize(), CddaLockSystem.extractMetaSection(encoded, "BRS"))
        assertEquals("3:1:4:2:5:0", CddaLockSystem.extractMetaSection(encoded, "WFX"))
        assertEquals("8:1:8:14:40", CddaLockSystem.extractMetaSection(encoded, "FFX"))
    }
}
