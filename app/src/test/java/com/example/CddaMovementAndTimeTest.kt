package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaMoveMode
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaMovementAndTimeTest {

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
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 424242L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun pureCddaFormulasMatchSpeedMoveCostAndModeMultipliers() {
        val asphalt = CddaMovementAndTime.terrainMoveCostFor(BlockId.ASPHALT, BlockId.AIR)
        val mud = CddaMovementAndTime.terrainMoveCostFor(BlockId.SWAMP_MUD, BlockId.AIR)
        val bush = CddaMovementAndTime.terrainMoveCostFor(BlockId.GRASS, BlockId.FORAGE_BUSH_FULL)
        val water = CddaMovementAndTime.terrainMoveCostFor(BlockId.DIRT, BlockId.WATER, inWater = true)

        assertEquals(100, asphalt)
        assertTrue("Swamp mud should cost more than asphalt", mud > asphalt)
        assertTrue("Full forage bush should cost more than swamp mud", bush > mud)
        assertTrue("Water should cost more than full forage bush", water > bush)

        assertEquals(100, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.WALK))
        assertEquals(50, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.RUN))
        assertEquals(300, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.CROUCH))
        assertEquals(141, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.WALK, isDiagonal = true))

        assertEquals(1.0f, CddaMovementAndTime.movementSpeedMultiplier(100, 100), 1e-4f)
        assertEquals(2.0f, CddaMovementAndTime.movementSpeedMultiplier(100, 50), 1e-4f)
        assertEquals(1f / 3f, CddaMovementAndTime.movementSpeedMultiplier(100, 300), 1e-3f)

        assertEquals(2.5f, CddaMovementAndTime.actionSeconds(CddaMovementAndTime.COST_FORAGE_BUSH, 100), 1e-4f)
        assertEquals(5.0f, CddaMovementAndTime.actionSeconds(CddaMovementAndTime.COST_FORAGE_BUSH, 50), 1e-4f)
        assertEquals("D1 08:00:00", CddaMovementAndTime.formatClockLabel(CddaMovementAndTime.STARTING_CLOCK_SECONDS))
        assertEquals("D2 00:00:05", CddaMovementAndTime.formatClockLabel(86405.0))
    }

    @Test
    fun speedAndMoveCostRespondToPainExhaustionSlowAndEncumbrance() {
        val healthy = CddaMovementAndTime.effectiveSpeed(1.0f, 100f)
        val injured = CddaMovementAndTime.effectiveSpeed(0.25f, 100f)
        val exhausted = CddaMovementAndTime.effectiveSpeed(1.0f, 0f)
        val slowed = CddaMovementAndTime.effectiveSpeed(1.0f, 100f, slowActive = true)

        assertEquals(100, healthy)
        assertTrue("Injured player should be slower", injured < healthy)
        assertTrue("Exhausted player should be slower", exhausted < healthy)
        assertTrue("Slowed player should be slower", slowed < healthy)

        val lightPack = Array(InventoryOps.TOTAL_SLOTS) { if (it < 16) InventorySlot(ItemId.SCRAP_METAL, 1) else InventorySlot() }
        val heavyPack = Array(InventoryOps.TOTAL_SLOTS) { if (it < 34) InventorySlot(ItemId.SCRAP_METAL, 1) else InventorySlot() }
        assertEquals(0, CddaMovementAndTime.encumbranceMoveCost(lightPack))
        assertEquals(30, CddaMovementAndTime.encumbranceMoveCost(heavyPack))
    }

    @Test
    fun movementModesApplyCddaPaceAndStaminaDrain() {
        val sim = newCddaSim()

        // Walk forward on spawn asphalt (explicit WALK without joystick auto-sprint)
        sim.input.sprintUsingJoystick = false
        sim.input.moveY = 1.0f
        sim.input.isSprinting = false
        sim.input.isSneaking = false
        repeat(8) { sim.step(0.05f) }
        val walkSpeed = kotlin.math.hypot(sim.velX, sim.velZ)
        assertEquals(CddaMoveMode.WALK, sim.currentMoveMode)
        assertEquals(100, sim.currentMoveCost)
        assertTrue("Expected brisk walk speed near 4.9 m/s, got $walkSpeed", walkSpeed > 3.5f)

        // Crouch drops pace sharply (3x move cost)
        sim.input.isSneaking = true
        repeat(18) { sim.step(0.05f) }
        val crouchSpeed = kotlin.math.hypot(sim.velX, sim.velZ)
        assertEquals(CddaMoveMode.CROUCH, sim.currentMoveMode)
        assertEquals(300, sim.currentMoveCost)
        assertTrue("Crouch speed ($crouchSpeed) should be well below walk speed ($walkSpeed)", crouchSpeed < walkSpeed * 0.6f)

        // Run halves move cost and drains stamina
        val stamBeforeRun = sim.stamina
        sim.input.isSneaking = false
        sim.input.isSprinting = true
        repeat(20) { sim.step(0.05f) }
        val runSpeed = kotlin.math.hypot(sim.velX, sim.velZ)
        assertEquals(CddaMoveMode.RUN, sim.currentMoveMode)
        assertTrue("Run move cost (${sim.currentMoveCost}) should be lower than walk (100)", sim.currentMoveCost < 100)
        assertTrue("Run speed ($runSpeed) should exceed walk speed ($walkSpeed)", runSpeed > walkSpeed * 1.25f)
        assertTrue("Running should drain stamina", sim.stamina < stamBeforeRun)
    }

    @Test
    fun tasksForwardWorldClockAndDayTimeEvenWhileStandingStill() {
        val sim = newCddaSim()
        val t0 = sim.worldElapsedSeconds
        val d0 = sim.dayTime

        // 1. Foraging a bush forwards CDDA time by 2.5s (250 / 100)
        val bx = kotlin.math.floor(sim.playerX).toInt()
        val by = kotlin.math.floor(sim.playerY).toInt()
        val bz = kotlin.math.floor(sim.playerZ).toInt() + 2
        sim.world.setBlock(bx, by, bz, BlockId.FORAGE_BUSH_FULL)
        assertTrue(sim.worldInteractionSystem.handleForageBush(bx, by, bz))
        assertEquals(t0 + 2.5, sim.worldElapsedSeconds, 0.05)
        assertTrue("dayTime should advance when foraging", sim.dayTime > d0)

        // 2. Using a Bandage while injured forwards time by 1.5s (150 / 100)
        val t1 = sim.worldElapsedSeconds
        sim.health = 10f
        sim.selectedHotbarIndex = 6 // Bandage
        sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.BANDAGE)
        assertEquals(t1 + 1.5, sim.worldElapsedSeconds, 0.05)

        // 3. Timed craft advances world time even with player completely stationary (unpaused)
        com.example.game.core.InventoryOps.addItem(sim.slots, ItemId.WOOD_PLANK, 2)
        com.example.game.core.InventoryOps.addItem(sim.slots, ItemId.NAILS, 4)
        sim.progressionAndLootSystem.handleCraft("cdda_barricade")
        val craft = sim.activeCraft
        assertTrue("Expected timed craft to start when missing proficiencies", craft != null)
        val t2 = sim.worldElapsedSeconds
        sim.swingProgress = 0f
        sim.input.moveX = 0f
        sim.input.moveY = 0f
        repeat(6) { sim.step(0.05f) }
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertTrue("Active craft should advance world clock while standing still", sim.worldElapsedSeconds > t2 + 0.25)

        // 4. Crafting while drawer is open (simPaused = true) still forwards CDDA clock
        val t3 = sim.worldElapsedSeconds
        sim.input.simPaused = true
        repeat(4) { sim.step(0.05f) }
        assertTrue("Active craft should advance CDDA clock while paused in drawer", sim.worldElapsedSeconds > t3 + 0.15)
    }

    @Test
    fun injuredCharacterTakesLongerForTimedTasks() {
        val healthySim = newCddaSim()
        healthySim.refreshCddaMovementStats()
        val healthyDur = CddaMovementAndTime.scaleDurationForSpeed(4.0f, healthySim.cddaSpeed)

        val injuredSim = newCddaSim()
        injuredSim.health = 4f
        injuredSim.stamina = 15f
        injuredSim.refreshCddaMovementStats()
        val injuredDur = CddaMovementAndTime.scaleDurationForSpeed(4.0f, injuredSim.cddaSpeed)

        assertTrue("Injured/exhausted speed (${injuredSim.cddaSpeed}) should be < 100", injuredSim.cddaSpeed < 100)
        assertTrue("Injured duration ($injuredDur) should be longer than healthy ($healthyDur)", injuredDur > healthyDur)
    }
}
