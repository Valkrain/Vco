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
        assertEquals(38, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.SPRINT))
        assertEquals(300, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.CROUCH))
        assertEquals(141, CddaMovementAndTime.moveCost(asphalt, CddaMoveMode.WALK, isDiagonal = true))

        assertEquals(1.0f, CddaMovementAndTime.movementSpeedMultiplier(100, 100), 1e-4f)
        assertEquals(2.0f, CddaMovementAndTime.movementSpeedMultiplier(100, 50), 1e-4f)
        assertTrue(
            "Sprint multiplier should exceed run multiplier",
            CddaMovementAndTime.movementSpeedMultiplier(100, 38) > CddaMovementAndTime.movementSpeedMultiplier(100, 50),
        )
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
        sim.zombieAndStealthSystem.clearAll()
        // Lay a clear flat asphalt runway in front of the randomized spawn so physics aren't blocked by trees/walls
        val sx = kotlin.math.floor(sim.playerX).toInt()
        val sy = kotlin.math.floor(sim.playerY).toInt() - 1
        val sz = kotlin.math.floor(sim.playerZ).toInt()
        for (dz in -35..5) {
            for (dx in -2..2) {
                sim.world.setBlock(sx + dx, sy, sz + dz, BlockId.ASPHALT)
                sim.world.setBlock(sx + dx, sy + 1, sz + dz, BlockId.AIR)
                sim.world.setBlock(sx + dx, sy + 2, sz + dz, BlockId.AIR)
            }
        }
        sim.yaw = 0f

        // Walk forward on clear asphalt (explicit WALK without joystick auto-sprint)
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

        // Run halves move cost and drains stamina moderately
        val stamBeforeRun = sim.stamina
        sim.input.isSneaking = false
        sim.input.isRunning = true
        sim.input.isSprinting = false
        repeat(20) { sim.step(0.05f) }
        val runSpeed = kotlin.math.hypot(sim.velX, sim.velZ)
        assertEquals(CddaMoveMode.RUN, sim.currentMoveMode)
        assertTrue("Run move cost (${sim.currentMoveCost}) should be lower than walk (100)", sim.currentMoveCost < 100)
        assertTrue("Run speed ($runSpeed) should exceed walk speed ($walkSpeed)", runSpeed > walkSpeed * 1.25f)
        assertTrue("Running should drain stamina", sim.stamina < stamBeforeRun)
        val runDrain = stamBeforeRun - sim.stamina

        // Sprint is faster than run and drains stamina faster
        sim.stamina = sim.maxStamina
        val stamBeforeSprint = sim.stamina
        sim.input.isRunning = false
        sim.input.isSprinting = true
        repeat(20) { sim.step(0.05f) }
        val sprintSpeed = kotlin.math.hypot(sim.velX, sim.velZ)
        assertEquals(CddaMoveMode.SPRINT, sim.currentMoveMode)
        assertTrue("Sprint speed ($sprintSpeed) should exceed run speed ($runSpeed)", sprintSpeed > runSpeed * 1.1f)
        assertTrue("Sprint drain should exceed run drain", (stamBeforeSprint - sim.stamina) > runDrain)
    }

    @Test
    fun independentGaitTogglesDoNotDependOnJoystickPush() {
        val sim = newCddaSim()
        // Even with legacy sprintUsingJoystick=true and full forward push, player stays in WALK
        sim.input.sprintUsingJoystick = true
        sim.input.moveY = 1.0f
        repeat(5) { sim.step(0.05f) }
        assertEquals(CddaMoveMode.WALK, sim.currentMoveMode)
        assertTrue(!sim.input.isRunning && !sim.input.isSprinting)

        // Toggling RUN stays active when joystick is released
        sim.commands.post(com.example.game.core.GameCommand.ToggleRun)
        sim.step(0.05f)
        assertTrue(sim.input.isRunning)
        sim.input.moveY = 0f
        repeat(5) { sim.step(0.05f) }
        assertTrue("RUN toggle must not clear on joystick release", sim.input.isRunning)
        assertEquals(CddaMoveMode.RUN, sim.currentMoveMode)

        // Toggling SPRINT switches cleanly from RUN
        sim.commands.post(com.example.game.core.GameCommand.ToggleSprint)
        sim.step(0.05f)
        assertTrue(sim.input.isSprinting)
        assertTrue(!sim.input.isRunning)
        assertEquals(CddaMoveMode.SPRINT, sim.currentMoveMode)

        // Toggling SNEAK switches cleanly from SPRINT
        sim.commands.post(com.example.game.core.GameCommand.ToggleSneak)
        sim.step(0.05f)
        assertTrue(sim.input.isSneaking)
        assertTrue(!sim.input.isSprinting)
        assertTrue(!sim.input.isRunning)
        assertEquals(CddaMoveMode.CROUCH, sim.currentMoveMode)

        // Toggling SNEAK off returns to WALK
        sim.commands.post(com.example.game.core.GameCommand.ToggleSneak)
        sim.step(0.05f)
        assertTrue(!sim.input.isSneaking)
        assertEquals(CddaMoveMode.WALK, sim.currentMoveMode)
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

    @Test
    fun worldTimeUnaffectedByPlayerMoveSpeedOrEncumbrance() {
        val tinyStickSim = newCddaSim()
        val walkSim = newCddaSim()
        val crouchSim = newCddaSim()
        val runSim = newCddaSim()
        val sprintSim = newCddaSim()
        val encumberedSim = newCddaSim()

        // Make encumberedSim heavily overburdened (3 security safes = 54 kg > 45 kg STR 8 limit)
        for (i in 0 until InventoryOps.TOTAL_SLOTS) encumberedSim.slots[i] = InventorySlot()
        encumberedSim.slots[com.example.game.core.ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        encumberedSim.slots[0] = InventorySlot(ItemId.CDDA_SECURITY_SAFE, 3)

        val sims = listOf(tinyStickSim, walkSim, crouchSim, runSim, sprintSim, encumberedSim)
        for (s in sims) {
            val sx = kotlin.math.floor(s.playerX).toInt()
            val sy = kotlin.math.floor(s.playerY).toInt() - 1
            val sz = kotlin.math.floor(s.playerZ).toInt()
            for (dz in -25..5) {
                for (dx in -2..2) {
                    s.world.setBlock(sx + dx, sy, sz + dz, BlockId.ASPHALT)
                    s.world.setBlock(sx + dx, sy + 1, sz + dz, BlockId.AIR)
                    s.world.setBlock(sx + dx, sy + 2, sz + dz, BlockId.AIR)
                }
            }
            s.yaw = 0f
            s.input.moveY = 1.0f
            s.input.moveX = 0f
        }
        tinyStickSim.input.moveY = 0.15f
        crouchSim.input.isSneaking = true
        runSim.input.isRunning = true
        sprintSim.input.isSprinting = true

        val startTimes = sims.map { it.worldElapsedSeconds }
        val startDays = sims.map { it.dayTime }

        val dt = 0.05f
        val steps = 12 // 0.60s real time -> 0.60s world time for EVERY movement mode and push magnitude
        repeat(steps) {
            for (s in sims) s.step(dt)
        }

        val expectedElapsed = steps * dt.toDouble()
        sims.forEachIndexed { idx, s ->
            assertEquals("timeScale must stay 1.0x for mode index $idx", 1.0f, s.timeScale, 1e-5f)
            assertEquals("worldElapsedSeconds mismatch for mode index $idx", expectedElapsed, s.worldElapsedSeconds - startTimes[idx], 1e-3)
            assertEquals("dayTime mismatch for mode index $idx", walkSim.dayTime - startDays[1], s.dayTime - startDays[idx], 1e-5f)
        }

        // Meanwhile, player velocity still obeys CDDA speed / move-cost differences
        val walkVel = kotlin.math.hypot(walkSim.velX, walkSim.velZ)
        val crouchVel = kotlin.math.hypot(crouchSim.velX, crouchSim.velZ)
        val runVel = kotlin.math.hypot(runSim.velX, runSim.velZ)
        val sprintVel = kotlin.math.hypot(sprintSim.velX, sprintSim.velZ)
        val encVel = kotlin.math.hypot(encumberedSim.velX, encumberedSim.velZ)
        assertTrue("Crouch velocity ($crouchVel) should be slower than walk ($walkVel)", crouchVel < walkVel * 0.6f)
        assertTrue("Run velocity ($runVel) should be faster than walk ($walkVel)", runVel > walkVel * 1.25f)
        assertTrue("Sprint velocity ($sprintVel) should be faster than run ($runVel)", sprintVel > runVel * 1.1f)
        assertTrue("Overburdened velocity ($encVel) should be slower than walk ($walkVel)", encVel < walkVel)
    }
}
