package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.ItemId
import com.example.game.core.TimeFreezeDebugWorldGenerator
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeFreezeModeTest {

    private fun newPlayingTimeFreezeSim(): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun debugWorldIsFlatSingleBlockPlainWithVariedShowcaseMobs() {
        val sim = newPlayingTimeFreezeSim()
        assertEquals(WorldMode.TIME_FREEZE_DEBUG, sim.worldMode)

        // Entire flat plain uses one uniform block type with clear sky above
        for (wz in listOf(-48, -20, 0, 20, 47)) {
            for (wx in listOf(-48, -20, 0, 20, 47)) {
                assertEquals(TimeFreezeDebugWorldGenerator.PLAIN_BLOCK, sim.world.getBlock(wx, 0, wz))
                assertEquals(TimeFreezeDebugWorldGenerator.PLAIN_BLOCK, sim.world.getBlock(wx, -1, wz))
                assertEquals(TimeFreezeDebugWorldGenerator.PLAIN_BLOCK, sim.world.getBlock(wx, -2, wz))
                assertEquals(BlockId.AIR, sim.world.getBlock(wx, 1, wz))
            }
        }

        // Showcase mobs include walking, turning, idling, and airborne hopping/fluttering states
        assertTrue("Expected at least 10 showcase mobs", sim.animals.size >= 10)
        assertTrue(sim.animals.any { it.isMoving })
        assertTrue(sim.animals.any { !it.isMoving })
        assertTrue(sim.animals.any { it.isAirborne && it.kind == AnimalKind.FROG })
        assertTrue(sim.animals.any { kotlin.math.abs(it.targetYaw - it.yaw) > 10f })
    }

    @Test
    fun idleFreezesWorldAndMobsWhileKeepingCameraLookAndRealTimeAlive() {
        val sim = newPlayingTimeFreezeSim()
        val initialDayTime = sim.dayTime
        val snapX = sim.animals.map { it.x }
        val snapY = sim.animals.map { it.y }
        val snapZ = sim.animals.map { it.z }
        val snapYaw = sim.animals.map { it.yaw }
        val snapPhase = sim.animals.map { it.animPhase }

        // Look around while completely idle
        sim.input.addLookDelta(35f, -15f)
        val yawBefore = sim.yaw
        repeat(20) { sim.step(0.05f) }

        assertEquals(0f, sim.timeScale, 1e-5f)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertTrue("Real time should advance for texture animations", sim.worldTime >= 0.99f)
        assertEquals("Simulation time must stay frozen at 0", 0f, sim.simTime, 1e-5f)
        assertEquals("Day time must stay frozen", initialDayTime, sim.dayTime, 1e-6f)
        assertTrue("Camera look must remain free when frozen", kotlin.math.abs(sim.yaw - yawBefore) > 1f)

        sim.animals.forEachIndexed { idx, a ->
            assertEquals("Mob $idx X moved while frozen", snapX[idx], a.x, 1e-5f)
            assertEquals("Mob $idx Y moved while frozen", snapY[idx], a.y, 1e-5f)
            assertEquals("Mob $idx Z moved while frozen", snapZ[idx], a.z, 1e-5f)
            assertEquals("Mob $idx yaw changed while frozen", snapYaw[idx], a.yaw, 1e-5f)
            assertEquals("Mob $idx animPhase changed while frozen", snapPhase[idx], a.animPhase, 1e-5f)
        }
    }

    @Test
    fun movementScalesTimeProportionallyWaitRunsFullAndAirborneFlowsUntilLanding() {
        val sim = newPlayingTimeFreezeSim()
        val frogStart = sim.animals.first { it.isAirborne && it.kind == AnimalKind.FROG }
        val frogY0 = frogStart.y

        // 1. Half-speed joystick push -> ~0.5x FLOW
        sim.input.moveY = 0.5f
        repeat(10) { sim.step(0.05f) }
        assertEquals(0.5f, sim.timeScale, 1e-4f)
        assertEquals(TimeFreezeState.FLOW, sim.timeFreezeState)
        assertEquals(0.25f, sim.simTime, 1e-3f)
        assertTrue("Airborne frog should move during FLOW", kotlin.math.abs(frogStart.y - frogY0) > 0.01f)

        // 2. Release joystick -> hard freeze again
        sim.input.moveY = 0f
        sim.step(0.05f)
        assertEquals(0f, sim.timeScale, 1e-5f)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)

        // 3. Hold Wait -> 1.0x WAIT while player stays stationary
        val px = sim.playerX
        val pz = sim.playerZ
        val simBeforeWait = sim.simTime
        sim.input.waitHeld = true
        repeat(10) { sim.step(0.05f) }
        assertEquals(1f, sim.timeScale, 1e-5f)
        assertEquals(TimeFreezeState.WAIT, sim.timeFreezeState)
        assertEquals(simBeforeWait + 0.5f, sim.simTime, 1e-3f)
        assertEquals(px, sim.playerX, 1e-4f)
        assertEquals(pz, sim.playerZ, 1e-4f)
        sim.input.waitHeld = false

        // 4. Jump with no joystick input -> AIR stays at 1.0x until landing, then refreezes
        sim.input.jumpQueued = true
        sim.step(0.05f)
        assertEquals(TimeFreezeState.AIR, sim.timeFreezeState)
        assertEquals(1f, sim.timeScale, 1e-5f)
        repeat(40) { sim.step(0.05f) }
        assertTrue("Player should have landed back on flat plain", sim.onGround)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.timeScale, 1e-5f)
    }

    @Test
    fun otherModesRemainRealTimeUnaffected() {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        repeat(5) { sim.step(0.05f) }
        assertEquals(1f, sim.timeScale, 1e-5f)
        assertEquals(TimeFreezeState.NONE, sim.timeFreezeState)
        assertTrue(sim.simTime >= 0.24f)
    }

    @Test
    fun debugWorldIncludesBowArrowsSnowballsAndFrozenMidArcProjectiles() {
        val sim = newPlayingTimeFreezeSim()
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.BOW))
        assertEquals(32, InventoryOps.countOf(sim.slots, ItemId.ARROW))
        assertEquals(16, InventoryOps.countOf(sim.slots, ItemId.SNOWBALL))

        assertTrue("Expected arrows and snowballs pre-spawned", sim.projectiles.size >= 4)
        assertTrue(sim.projectiles.any { it.fromPlayer && !it.isSnowball && it.trailCount >= 3 })
        assertTrue(sim.projectiles.any { it.fromPlayer && it.isSnowball && it.trailCount >= 3 })

        val snap = sim.projectiles.map { floatArrayOf(it.x, it.y, it.z, it.vx, it.vy, it.vz, it.life) }
        val snapTrailCounts = sim.projectiles.map { it.trailCount }
        repeat(20) { sim.step(0.05f) }

        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.simTime, 1e-5f)
        sim.projectiles.forEachIndexed { idx, p ->
            assertEquals(snap[idx][0], p.x, 1e-5f)
            assertEquals(snap[idx][1], p.y, 1e-5f)
            assertEquals(snap[idx][2], p.z, 1e-5f)
            assertEquals(snap[idx][3], p.vx, 1e-5f)
            assertEquals(snap[idx][4], p.vy, 1e-5f)
            assertEquals(snap[idx][5], p.vz, 1e-5f)
            assertEquals(snap[idx][6], p.life, 1e-5f)
            assertEquals(snapTrailCounts[idx], p.trailCount)
        }
    }

    @Test
    fun swingActionAdvancesWorldTimeForFullAnimationCycleThenRefreezes() {
        val sim = newPlayingTimeFreezeSim()
        val sampleProj = sim.projectiles.first { !it.isSnowball }
        val startX = sampleProj.x
        val startY = sampleProj.y
        val expectedCycle = 1f / GameSimulation.SWING_DECAY_RATE

        sim.input.attackQueued = true
        sim.step(0.016f)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertEquals(1f, sim.timeScale, 1e-5f)
        assertTrue("Swing animation should still be running after one frame", sim.swingProgress > 0.5f)
        assertTrue("Projectile should move during ACTION frame", kotlin.math.abs(sampleProj.x - startX) > 0.01f)

        // Continue stepping with no input until the swing completes
        var safety = 0
        while (sim.timeFreezeState == TimeFreezeState.ACTION && safety < 40) {
            sim.step(0.016f)
            safety++
        }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.timeScale, 1e-5f)
        assertEquals(0f, sim.swingProgress, 1e-5f)
        assertEquals("World time should advance exactly one full swing cycle", expectedCycle, sim.simTime, 1e-3f)
        assertTrue("Projectile arc should have progressed with gravity", sampleProj.y != startY)

        // Verify everything freezes cleanly again after the action beat
        val afterX = sampleProj.x
        val afterLife = sampleProj.life
        repeat(10) { sim.step(0.05f) }
        assertEquals(afterX, sampleProj.x, 1e-5f)
        assertEquals(afterLife, sampleProj.life, 1e-5f)
    }

    @Test
    fun firingBowAndThrowingSnowballProgressCycleAndEmptyBowStaysFrozen() {
        val sim = newPlayingTimeFreezeSim()
        val bowIdx = sim.slots.indexOfFirst { it.itemId == ItemId.BOW }
        val snowballIdx = sim.slots.indexOfFirst { it.itemId == ItemId.SNOWBALL }
        val arrowIdx = sim.slots.indexOfFirst { it.itemId == ItemId.ARROW }
        assertTrue(bowIdx >= 0 && snowballIdx >= 0 && arrowIdx >= 0)

        // 1. Fire bow from complete standstill
        val beforeCount = sim.projectiles.size
        sim.selectedHotbarIndex = bowIdx
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertEquals(beforeCount + 1, sim.projectiles.size)
        val firedArrow = sim.projectiles.last()
        assertTrue(firedArrow.trailCount >= 1)
        repeat(20) { sim.step(0.02f) }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertTrue("Fired arrow should record curved trail points during its action beat", firedArrow.trailCount >= 3)

        // 2. Empty bow click must NOT burn world time
        val simTimeBeforeEmpty = sim.simTime
        sim.slots[arrowIdx] = sim.slots[arrowIdx].copy(itemId = 0, count = 0)
        sim.bowCooldown = 0f
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.timeScale, 1e-5f)
        assertEquals(simTimeBeforeEmpty, sim.simTime, 1e-5f)

        // 3. Throw snowball from standstill
        sim.selectedHotbarIndex = snowballIdx
        val existingSet = sim.projectiles.toSet()
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        val thrown = sim.projectiles.lastOrNull { it !in existingSet }
        assertTrue("Expected newly thrown snowball projectile", thrown != null && thrown.isSnowball)
        repeat(20) { sim.step(0.02f) }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertTrue("Thrown snowball should record trail points", thrown!!.trailCount >= 3)
    }
}
