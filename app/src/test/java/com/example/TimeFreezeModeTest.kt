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

    private fun newPlayingTimeFreezeSim(worldSeed: Long? = null): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        if (worldSeed != null) {
            sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = worldSeed, saveNow = false)
        } else {
            sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        }
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun debugWorldIsUrbanCityWithClearSpawnIntersectionAndVariedShowcaseMobs() {
        val sim = newPlayingTimeFreezeSim()
        assertEquals(WorldMode.TIME_FREEZE_DEBUG, sim.worldMode)

        // Randomized procedural spawn has solid ground beneath clear sky and dirt->stone subsurface strata
        val spX = kotlin.math.floor(sim.world.spawnX).toInt()
        val spY = kotlin.math.floor(sim.world.spawnY).toInt()
        val spZ = kotlin.math.floor(sim.world.spawnZ).toInt()
        val groundY = spY - 1
        val spawnGround = sim.world.getBlock(spX, groundY, spZ)
        assertTrue("Expected solid ground under spawn, got $spawnGround", spawnGround != BlockId.AIR && spawnGround != BlockId.WATER)
        assertEquals(BlockId.AIR, sim.world.getBlock(spX, spY, spZ))
        assertEquals(BlockId.DIRT, sim.world.getBlock(spX, groundY - 1, spZ))
        assertEquals(BlockId.DIRT, sim.world.getBlock(spX, groundY - 3, spZ))
        assertEquals(BlockId.STONE, sim.world.getBlock(spX, groundY - 4, spZ))
        assertEquals(BlockId.STONE, sim.world.getBlock(spX, sim.world.minY, spZ))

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

        // 1. Subtle and half joystick pushes both flow at constant 1.0x speed
        sim.input.moveY = 0.1f
        repeat(5) { sim.step(0.05f) }
        assertEquals(1.0f, sim.timeScale, 1e-4f)
        assertEquals(TimeFreezeState.FLOW, sim.timeFreezeState)
        assertEquals(0.25f, sim.simTime, 1e-3f)

        sim.input.moveY = 0.5f
        repeat(5) { sim.step(0.05f) }
        assertEquals(1.0f, sim.timeScale, 1e-4f)
        assertEquals(TimeFreezeState.FLOW, sim.timeFreezeState)
        assertEquals(0.50f, sim.simTime, 1e-3f)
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
    fun debugWorldIncludesScavengerLoadoutAndFrozenBallisticShowcase() {
        val sim = newPlayingTimeFreezeSim()
        // Hotbar (0..8)
        assertEquals(ItemId.CROWBAR, sim.slots[0].itemId)
        assertEquals(ItemId.PISTOL, sim.slots[1].itemId)
        assertEquals(ItemId.SHOTGUN, sim.slots[2].itemId)
        assertEquals(ItemId.RIFLE, sim.slots[3].itemId)
        assertEquals(ItemId.FRAG_GRENADE, sim.slots[4].itemId)
        assertEquals(8, sim.slots[4].count)
        assertEquals(ItemId.FLASHLIGHT, sim.slots[5].itemId)
        assertEquals(ItemId.BANDAGE, sim.slots[6].itemId)
        assertEquals(ItemId.CANNED_FOOD, sim.slots[7].itemId)
        assertEquals(ItemId.WATER_BOTTLE, sim.slots[8].itemId)
        // Backpack (9..15)
        assertEquals(48, InventoryOps.countOf(sim.slots, ItemId.AMMO_9MM))
        assertEquals(24, InventoryOps.countOf(sim.slots, ItemId.SHOTGUN_SHELLS))
        assertEquals(24, InventoryOps.countOf(sim.slots, ItemId.RIFLE_ROUNDS))
        assertEquals(2, InventoryOps.countOf(sim.slots, ItemId.MEDKIT))
        assertEquals(12, InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL))
        assertEquals(6, InventoryOps.countOf(sim.slots, ItemId.DUCT_TAPE))
        assertEquals(4, InventoryOps.countOf(sim.slots, ItemId.BATTERY))

        // Showcase projectiles: 2 bullets, 5 buckshot pellets, 1 frag grenade
        assertEquals(8, sim.projectiles.size)
        assertEquals(2, sim.projectiles.count { it.kind == com.example.game.sim.ProjectileKind.BULLET && it.trailCount >= 3 })
        assertEquals(5, sim.projectiles.count { it.kind == com.example.game.sim.ProjectileKind.PELLET && it.trailCount >= 3 })
        assertEquals(1, sim.projectiles.count { it.kind == com.example.game.sim.ProjectileKind.GRENADE && it.trailCount >= 3 })

        val snap = sim.projectiles.map { floatArrayOf(it.x, it.y, it.z, it.vx, it.vy, it.vz, it.life, it.fuseTimer) }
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
            assertEquals(snap[idx][7], p.fuseTimer, 1e-5f)
            assertEquals(snapTrailCounts[idx], p.trailCount)
        }
    }

    @Test
    fun swingActionAdvancesWorldTimeForFullAnimationCycleThenRefreezes() {
        val sim = newPlayingTimeFreezeSim()
        sim.selectedHotbarIndex = 0 // Crowbar melee swing
        val sampleProj = sim.projectiles.first { it.kind == com.example.game.sim.ProjectileKind.GRENADE }
        val startX = sampleProj.x
        val startY = sampleProj.y
        val expectedCycle = 1f / GameSimulation.SWING_DECAY_RATE

        sim.input.attackQueued = true
        sim.step(0.016f)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertEquals(1f, sim.timeScale, 1e-5f)
        assertTrue("Swing animation should still be running after one frame", sim.swingProgress > 0.5f)
        assertTrue("Projectile should move during ACTION frame", kotlin.math.abs(sampleProj.x - startX) > 0.01f)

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

        val afterX = sampleProj.x
        val afterFuse = sampleProj.fuseTimer
        repeat(10) { sim.step(0.05f) }
        assertEquals(afterX, sampleProj.x, 1e-5f)
        assertEquals(afterFuse, sampleProj.fuseTimer, 1e-5f)
    }

    @Test
    fun firearmsDeductAmmoSpawnBulletsAndPelletsAndEmptyAmmoStaysFrozen() {
        val sim = newPlayingTimeFreezeSim()

        // 1. Pistol fires 1 fast bullet & consumes 1 9mm ammo
        sim.selectedHotbarIndex = 1
        val existingBeforePistol = sim.projectiles.toSet()
        sim.input.attackQueued = true
        sim.step(0.02f)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertEquals(47, InventoryOps.countOf(sim.slots, ItemId.AMMO_9MM))
        val pistolShot = sim.projectiles.lastOrNull { it !in existingBeforePistol }
        assertTrue("Expected Pistol bullet projectile", pistolShot?.kind == com.example.game.sim.ProjectileKind.BULLET)
        repeat(20) { sim.step(0.02f) }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)

        // 2. Shotgun fires 5-pellet spread & consumes 1 shell
        sim.selectedHotbarIndex = 2
        sim.bowCooldown = 0f
        val existingBeforeShotgun = sim.projectiles.toSet()
        sim.input.attackQueued = true
        sim.step(0.02f)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertEquals(23, InventoryOps.countOf(sim.slots, ItemId.SHOTGUN_SHELLS))
        val newPellets = sim.projectiles.filter { it !in existingBeforeShotgun }
        assertEquals(5, newPellets.count { it.kind == com.example.game.sim.ProjectileKind.PELLET })
        repeat(20) { sim.step(0.02f) }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)

        // 3. Empty Rifle ammo click must NOT burn world time
        sim.selectedHotbarIndex = 3
        sim.bowCooldown = 0f
        sim.slots[11] = sim.slots[11].copy(itemId = 0, count = 0)
        val simTimeBeforeEmpty = sim.simTime
        sim.input.attackQueued = true
        sim.step(0.02f)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.timeScale, 1e-5f)
        assertEquals(simTimeBeforeEmpty, sim.simTime, 1e-5f)
    }

    @Test
    fun flashlightTogglesWhileFrozenGrenadeDetonatesAndSuppliesRespectFullStats() {
        val sim = newPlayingTimeFreezeSim(worldSeed = TimeFreezeDebugWorldGenerator.DEFAULT_SEED)

        // 1. Flashlight toggles ON/OFF instantaneously without advancing simTime
        sim.selectedHotbarIndex = 5
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertTrue(sim.flashlightOn)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.simTime, 1e-5f)
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertTrue(!sim.flashlightOn)
        assertEquals(0f, sim.simTime, 1e-5f)

        // 2. Bandage at full HP does NOT consume item or burn world time
        sim.selectedHotbarIndex = 6
        sim.health = sim.maxHealth
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertEquals(6, sim.slots[6].count)
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals(0f, sim.simTime, 1e-5f)

        // 3. Bandage while injured heals +6 and runs full action cycle
        sim.health = 10f
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertEquals(16f, sim.health, 1e-4f)
        assertEquals(5, sim.slots[6].count)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        repeat(20) { sim.step(0.02f) }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)

        // 4. Water Bottle clears burn timer
        sim.selectedHotbarIndex = 8
        sim.burnTimer = 4f
        sim.input.placeQueued = true
        sim.step(0.02f)
        assertEquals(0f, sim.burnTimer, 1e-4f)
        assertEquals(5, sim.slots[8].count)
        repeat(20) { sim.step(0.02f) }

        // 5. Frag Grenade showcase detonates after holding WAIT past its fuse
        val grenadeCountBefore = sim.projectiles.count { it.kind == com.example.game.sim.ProjectileKind.GRENADE }
        assertEquals(1, grenadeCountBefore)
        var sawBlastEffect = false
        sim.input.waitHeld = true
        repeat(30) {
            sim.step(0.05f)
            if (sim.shockwaves.isNotEmpty() || sim.particles.isNotEmpty()) {
                sawBlastEffect = true
            }
        }
        sim.input.waitHeld = false
        assertEquals(0, sim.projectiles.count { it.kind == com.example.game.sim.ProjectileKind.GRENADE })
        assertTrue("Expected blast shockwave or particles after grenade detonation", sawBlastEffect)
    }
}
