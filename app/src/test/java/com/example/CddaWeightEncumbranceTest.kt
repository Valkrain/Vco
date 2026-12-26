package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.BodyPart
import com.example.game.core.CddaMoveMode
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.ClothingLayer
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.WorldMode
import com.example.game.core.WornGearSpec
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaWeightEncumbranceTest {

    private fun newCddaSim(): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 112233L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.sprintUsingJoystick = false
        return sim
    }

    @Test
    fun strengthWeightCapacityFormulaMatchesCddaBaseline() {
        assertEquals(45_000, CddaWeightAndEncumbrance.weightCapacityGrams(8))
        assertEquals(90_000, CddaWeightAndEncumbrance.maxPickupCapacityGrams(8))
        assertEquals(53_000, CddaWeightAndEncumbrance.weightCapacityGrams(10))
        assertTrue(
            "Higher strength should increase safe carry capacity",
            CddaWeightAndEncumbrance.weightCapacityGrams(12) > CddaWeightAndEncumbrance.weightCapacityGrams(8),
        )
    }

    @Test
    fun pocketVolumeDependsDirectlyOnWornArticlesOfClothing() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val naked = CddaWeightAndEncumbrance.computeState(slots)
        assertEquals(CddaWeightAndEncumbrance.BASE_BODY_VOLUME_ML, naked.totalVolumeCapacityMl)
        assertEquals(0, naked.torso.total)
        assertEquals(0, naked.legs.total)

        slots[ArmorSlot.LEGS.slotIndex] = InventorySlot(ItemId.CARGO_PANTS, 1)
        val withPants = CddaWeightAndEncumbrance.computeState(slots)
        assertEquals(6_000, withPants.totalVolumeCapacityMl) // 1L base + 5L cargo pants
        assertEquals(6, withPants.legs.base)

        slots[ArmorSlot.CHEST.slotIndex] = InventorySlot(ItemId.PADDED_VEST, 1)
        val withVest = CddaWeightAndEncumbrance.computeState(slots)
        assertEquals(9_000, withVest.totalVolumeCapacityMl) // + 3L padded vest

        slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        val withPack = CddaWeightAndEncumbrance.computeState(slots)
        assertEquals(33_000, withPack.totalVolumeCapacityMl) // + 24L scavenger backpack
        // Outer vest + strapped backpack occupy different layers: zero layer penalty!
        assertEquals(0, withPack.torso.layerPenalty)
    }

    @Test
    fun dynamicPocketFillAndLayerStackingIncreaseEncumbrance() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[ArmorSlot.CHEST.slotIndex] = InventorySlot(ItemId.PADDED_VEST, 1)
        slots[ArmorSlot.LEGS.slotIndex] = InventorySlot(ItemId.CARGO_PANTS, 1)
        slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)

        val empty = CddaWeightAndEncumbrance.computeState(slots)
        assertEquals(0, empty.torso.pocketFill)
        assertEquals(0, empty.legs.pocketFill)

        // Pack heavy volume of planks (500 mL each -> 40 planks = 20,000 mL)
        slots[0] = InventorySlot(ItemId.WOOD_PLANK, 40)
        val stuffed = CddaWeightAndEncumbrance.computeState(slots)
        assertTrue("Torso pocket fill encumbrance should grow as pack fills", stuffed.torso.pocketFill > empty.torso.pocketFill)
        assertTrue("Leg pocket fill encumbrance should grow as cargo pants fill", stuffed.legs.pocketFill > empty.legs.pocketFill)
        assertTrue("Stuffed pockets should worsen stamina drain", stuffed.staminaDrainMultiplier > empty.staminaDrainMultiplier)
        assertTrue("Stuffed pockets should slow stamina regen", stuffed.staminaRegenMultiplier < empty.staminaRegenMultiplier)

        // Same body part + same layer incurs CDDA stacking penalty (base <= 1 counts as 2)
        val sameLayerPenalty = CddaWeightAndEncumbrance.layerPenaltyFor(
            listOf(
                WornGearSpec(BodyPart.TORSO, ClothingLayer.NORMAL, baseEncumbrance = 1),
                WornGearSpec(BodyPart.TORSO, ClothingLayer.NORMAL, baseEncumbrance = 6),
            ),
        )
        assertEquals(2, sameLayerPenalty)

        val diffLayerPenalty = CddaWeightAndEncumbrance.layerPenaltyFor(
            listOf(
                WornGearSpec(BodyPart.TORSO, ClothingLayer.OUTER, baseEncumbrance = 10),
                WornGearSpec(BodyPart.TORSO, ClothingLayer.STRAPPED, baseEncumbrance = 8),
            ),
        )
        assertEquals(0, diffLayerPenalty)
    }

    @Test
    fun starterCddaLoadoutFitsInStarterClothingWithoutPenalty() {
        val sim = newCddaSim()
        val enc = sim.cddaEncumbrance
        assertFalse("Starter loadout should fit in starter pockets (${enc.carriedVolumeMl}/${enc.totalVolumeCapacityMl} mL)", enc.overVolume)
        assertFalse("Starter loadout should not be overburdened (${enc.carriedWeightGrams}/${enc.weightCapacityGrams} g)", enc.overburdened)
        assertEquals(0, enc.totalEncumbranceMoveCost)
        assertEquals(100, sim.currentMoveCost)
    }

    @Test
    fun overburdenedWeightPenalizesMoveCostAndDrainsStaminaWhileWalking() {
        val sim = newCddaSim()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        // 3 security safes = 54 kg > 45 kg STR 8 limit (fits within 90 kg hard cap)
        sim.slots[0] = InventorySlot(ItemId.CDDA_SECURITY_SAFE, 3)
        sim.refreshCddaMovementStats(modeOverride = CddaMoveMode.WALK)

        assertTrue("54+ kg should be overburdened at STR 8", sim.cddaEncumbrance.overburdened)
        assertTrue("Overburdened weight should increase move cost", sim.currentMoveCost > 100)
        assertTrue("Overburdened walk drain should be > 0", sim.cddaEncumbrance.overburdenedWalkDrainPerSec > 0f)

        val startStamina = sim.stamina
        sim.input.moveY = 1.0f
        sim.input.isSprinting = false
        sim.input.isSneaking = false
        repeat(10) { sim.step(0.1f) }
        assertTrue("Walking while overburdened should drain stamina", sim.stamina < startStamina)
    }

    @Test
    fun volumeAndWeightLimitsBlockExcessPickupsButAllowUnequipAndDrop() {
        val sim = newCddaSim()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        // Naked player only has 1,000 mL pocket space: water bottle is 500 mL -> max 2 fit
        val addedWater = sim.addCddaItem(ItemId.WATER_BOTTLE, 5)
        assertEquals(2, addedWater)
        assertEquals(0, sim.addCddaItem(ItemId.WATER_BOTTLE, 1))

        // Equipping a backpack takes time in CDDA and then unlocks room for more
        sim.slots[5] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(5)
        repeat(40) { if (sim.activeCraft != null) sim.step(0.1f) }
        assertEquals(ItemId.SCAVENGER_BACKPACK, sim.slots[ArmorSlot.BACK.slotIndex].itemId)
        assertTrue("Equipping backpack should allow adding more water bottles", sim.addCddaItem(ItemId.WATER_BOTTLE, 4) == 4)

        // Dropping takes brief time, sheds weight & volume, and creates a ground loot drop with grace delay
        val volBeforeDrop = sim.cddaEncumbrance.carriedVolumeMl
        val dropsBefore = sim.drops.size
        sim.progressionAndLootSystem.handleDropSlot(0, 1)
        repeat(25) { if (sim.activeCraft != null) sim.step(0.1f) }
        assertTrue("Dropping item should reduce carried volume", sim.cddaEncumbrance.carriedVolumeMl < volBeforeDrop)
        assertEquals(dropsBefore + 1, sim.drops.size)
        assertTrue("Dropped item should start with pickup grace delay", sim.drops.last().age < 0f)

        // Unequipping backpack takes time and succeeds even if remaining items exceed bare-body volume
        sim.progressionAndLootSystem.handleUnequipSlot(ArmorSlot.BACK.slotIndex)
        repeat(40) { if (sim.activeCraft != null) sim.step(0.1f) }
        assertTrue("Backpack slot should be empty after unequip", sim.slots[ArmorSlot.BACK.slotIndex].isEmpty)
        assertTrue("Player should now be flagged overVolume", sim.cddaEncumbrance.overVolume)
    }
}
