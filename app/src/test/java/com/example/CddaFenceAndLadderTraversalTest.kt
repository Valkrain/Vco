package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaTraversalRules
import com.example.game.core.CommandBus
import com.example.game.core.ContextActionKind
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import com.example.game.core.SkillProgress
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.floor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CddaFenceAndLadderTraversalTest {

    private fun newSim(mode: WorldMode = WorldMode.TIME_FREEZE_DEBUG, seed: Long = 445566L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(mode, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.zombieAndStealthSystem.clearAll()
        return sim
    }

    /** Clears a flat stone arena around `(cx, floorY, cz)` so traversal tests have deterministic footing. */
    private fun clearFlatArena(sim: GameSimulation, cx: Int, floorY: Int, cz: Int, radius: Int = 5) {
        for (x in (cx - radius)..(cx + radius)) {
            for (z in (cz - radius)..(cz + radius)) {
                sim.world.setBlock(x, floorY, z, BlockId.STONE)
                for (y in (floorY + 1)..(floorY + 6)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
    }

    @Test
    fun jumpingCannotClearWoodenOrChainlinkFencesInCataclysmEvenAtMaxAthletics() {
        for (fenceBlock in listOf(BlockId.FENCE, BlockId.CHAINLINK_FENCE)) {
            val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
            val cx = floor(sim.playerX).toInt()
            val floorY = floor(sim.playerY).toInt() - 1
            val cz = floor(sim.playerZ).toInt()
            clearFlatArena(sim, cx, floorY, cz)

            // Max out Athletics (max jump height) + Parkour Expert
            sim.skills.adjustXp(SkillId.ATHLETICS, SkillProgress.MAX_XP)
            sim.skills.adjustProficiencyXp(ProficiencyId.PARKOUR_EXPERT, 1000)

            // Place a solid fence row along Z = cz - 1 at y = floorY + 1
            for (dx in -2..2) {
                sim.world.setBlock(cx + dx, floorY + 1, cz - 1, fenceBlock)
            }

            // Stand right in front of the fence looking straight toward -Z (yaw = 0)
            sim.playerX = cx + 0.5f
            sim.playerY = (floorY + 1).toFloat()
            sim.playerZ = cz + 0.45f
            sim.yaw = 0f
            sim.pitch = 0f
            sim.onGround = true
            sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f

            // Repeatedly sprint forward and spam jump for 3 seconds
            sim.input.moveY = 1.0f
            sim.input.isSprinting = true
            for (i in 0 until 120) {
                if (i % 15 == 0) {
                    sim.input.jumpQueued = true
                    sim.input.jumpHeld = true
                }
                sim.step(0.025f)
            }

            assertTrue(
                "Player must NEVER clear or perch atop $fenceBlock by jumping in Cataclysm (playerZ=${sim.playerZ}, fenceZ=${cz - 1})",
                sim.playerZ > (cz - 0.05f),
            )
            // Also verify direct landing/perching atop the fence cell is blocked
            assertTrue(
                "Tall fence hitbox must reject perching at y = fenceY + 1.0..1.9",
                sim.physicsSystem.collidesPlayer(cx + 0.5f, (floorY + 2).toFloat(), (cz - 1) + 0.5f),
            )
        }
    }

    @Test
    fun fenceClimbPromptStartsLiveTimedActionAdvancesWorldTimeAndMovesZombies() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val cx = floor(sim.playerX).toInt()
        val floorY = floor(sim.playerY).toInt() - 1
        val cz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, cx, floorY, cz, radius = 8)

        // High Athletics so climb reliably succeeds
        sim.skills.adjustXp(SkillId.ATHLETICS, SkillProgress.MAX_XP)

        // Wooden fence directly in front of player at (cx, floorY + 1, cz - 1)
        sim.world.setBlock(cx, floorY + 1, cz - 1, BlockId.FENCE)
        sim.playerX = cx + 0.5f
        sim.playerY = (floorY + 1).toFloat()
        sim.playerZ = cz + 0.45f
        sim.yaw = 0f
        sim.pitch = -18f // aiming directly at fence
        sim.onGround = true

        // Place a chasing zombie nearby (10 blocks away) so we verify live world movement
        val zombie = com.example.game.core.ZombieEntityState(
            id = 9101,
            variant = com.example.game.core.ZombieVariant.RUNNER,
            x = cx + 10.0f,
            y = (floorY + 1).toFloat(),
            z = cz + 0.45f,
            hp = 20f,
            aiState = com.example.game.core.ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            investigateTimer = 10f,
        )
        sim.zombieAndStealthSystem.zombies.add(zombie)
        val startZombieX = zombie.x

        sim.step(0.05f)
        val prompt = sim.worldInteractionSystem.computeContextPrompt()
        assertNotNull("Facing wooden fence should expose CLIMB FENCE prompt", prompt)
        assertEquals(ContextActionKind.CLIMB_FENCE, prompt?.kind)

        // Trigger climb via context action
        val startElapsed = sim.worldElapsedSeconds
        val startStamina = sim.stamina
        sim.commands.post(GameCommand.TriggerContextAction)
        sim.step(0.05f)

        assertEquals(TimedActionKind.CLIMB_FENCE, sim.activeCraft?.actionKind)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        assertTrue("Hands must be occupied while climbing fence", sim.isHandsOccupiedForTraversal())

        // While climbing, held weapons, hotbar switching, and mining must be locked out
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 12)
        sim.slots[1] = InventorySlot(ItemId.CROWBAR, 1, durability = 100)
        sim.selectedHotbarIndex = 0
        sim.commands.post(GameCommand.SelectHotbar(1))
        sim.input.attackQueued = true
        sim.input.isMining = true
        sim.step(0.05f)

        assertEquals("Hotbar slot must not change while climbing", 0, sim.selectedHotbarIndex)
        assertEquals("Pistol ammo must not fire while climbing", 12, sim.slots[0].durability)
        assertEquals("Cannot mine blocks while climbing", 0f, sim.breakProgress, 0.001f)
        sim.input.isMining = false

        // Advance until climb completes
        var steps = 0
        while (sim.activeCraft != null && steps < 200) {
            sim.step(0.05f)
            steps++
        }
        assertEquals(null, sim.activeCraft)
        assertFalse("Hands should be free after climb finishes", sim.isHandsOccupiedForTraversal())
        assertTrue("World clock must advance during fence climb", sim.worldElapsedSeconds > startElapsed + 1.0)
        assertTrue("Stamina must be spent climbing fence", sim.stamina < startStamina)
        assertTrue(
            "Nearby zombie must advance in live time while player climbs (startX=$startZombieX, nowX=${zombie.x})",
            abs(zombie.x - startZombieX) > 0.25f,
        )
    }

    @Test
    fun fenceClimbFailurePenaltiesApplyDamageOnlyOnSevereSlipOrLongFall() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val cx = floor(sim.playerX).toInt()
        val floorY = floor(sim.playerY).toInt() - 1
        val cz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, cx, floorY, cz)
        sim.world.setBlock(cx, floorY + 1, cz - 1, BlockId.CHAINLINK_FENCE)

        val preview = CddaTraversalRules.evaluateFenceClimb(
            world = sim.world,
            isSolidForMovement = { x, y, z -> sim.isBlockSolidForMovement(x, y, z) },
            px = cx + 0.5f,
            py = (floorY + 1).toFloat(),
            pz = cz + 0.45f,
            fx = cx,
            fy = floorY + 1,
            fz = cz - 1,
            skills = sim.skills,
            encumbranceRatio = 0.6f,
            staminaRatio = 0.8f,
            pain = 0f,
            limbMoveMult = 1f,
            hasParkourTrait = false,
            cddaSpeed = 100,
        )
        assertNotNull(preview)
        preview!!

        // 1. Standard failure (roll just past successChance, flat ground drop = 0): NO HP damage
        val standardFail = CddaTraversalRules.resolveFenceClimb(
            preview = preview,
            nearSideDropBlocks = 0,
            roll = (preview.successChance + 0.05f).coerceAtMost(0.99f),
        )
        assertFalse(standardFail.succeeded)
        assertFalse("Small fail margin should not be severe", standardFail.severeFailure)
        assertFalse(standardFail.longFall)
        assertEquals("Standard failure must deal 0 HP damage", 0f, standardFail.limbDamage, 0.0001f)
        assertTrue("Standard failure still makes clatter noise", standardFail.noiseDb > preview.noiseDb)
        assertTrue("Standard failure drains stamina", standardFail.staminaSpent > preview.staminaCost)

        // 2. Severe failure (roll >= successChance + 0.28): deals minor scrape damage
        val severeRoll = (preview.successChance + CddaTraversalRules.SEVERE_FAIL_MARGIN + 0.03f).coerceAtMost(0.999f)
        val lowChancePreview = preview.copy(successChance = 0.45f)
        val severeFail = CddaTraversalRules.resolveFenceClimb(
            preview = lowChancePreview,
            nearSideDropBlocks = 0,
            roll = 0.45f + CddaTraversalRules.SEVERE_FAIL_MARGIN + 0.04f,
        )
        assertFalse(severeFail.succeeded)
        assertTrue(severeFail.severeFailure)
        assertTrue("Severe slip should inflict minor limb damage", severeFail.limbDamage > 0f)

        // 3. Long fall (>= 3 blocks drop on near side): deals fall damage even on mild fail margin
        val longFallFail = CddaTraversalRules.resolveFenceClimb(
            preview = preview,
            nearSideDropBlocks = 3,
            roll = (preview.successChance + 0.04f).coerceAtMost(0.99f),
        )
        assertFalse(longFallFail.succeeded)
        assertTrue(longFallFail.longFall)
        assertTrue("3+ block slip fall must inflict fall damage", longFallFail.limbDamage >= 2.0f)
        assertTrue(severeRoll > 0f)
    }

    @Test
    fun situationalLadderGripAscendsDescendsAdvancesTimeAndLocksOutHeldItemsAndWeapons() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val cx = floor(sim.playerX).toInt()
        val floorY = floor(sim.playerY).toInt() - 1
        val cz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, cx, floorY, cz, radius = 5)

        // Build a 4-block vertical wall + ladder column at (cx, floorY+1..floorY+4, cz - 1)
        for (dy in 1..4) {
            sim.world.setBlock(cx, floorY + dy, cz - 2, BlockId.STONE)
            sim.world.setBlock(cx, floorY + dy, cz - 1, BlockId.LADDER)
        }

        // Stand right next to ladder base
        sim.playerX = cx + 0.5f
        sim.playerY = (floorY + 1).toFloat()
        sim.playerZ = cz + 0.35f
        sim.onGround = true

        val hudBeforeGrip = sim.computeLadderHudState()
        assertTrue("Standing beside ladder should expose situational ladder grip", hudBeforeGrip.nearLadder)
        assertFalse(hudBeforeGrip.isGripping)

        // Equip pistol & bandage to verify total hands lockout while gripped
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 10)
        sim.slots[1] = InventorySlot(ItemId.CROWBAR, 1, durability = 100)
        sim.slots[2] = InventorySlot(ItemId.WATER_BOTTLE, 2)
        sim.selectedHotbarIndex = 0
        sim.cddaSurvival.thirst = 50f

        // Toggle Grip Ladder ON
        sim.commands.post(GameCommand.ToggleLadderGrip)
        sim.step(0.05f)

        assertTrue("Player must be gripping ladder", sim.isGrippingLadder)
        assertTrue("Hands must be occupied on ladder", sim.isHandsOccupiedForTraversal())
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)

        // Attempt to fire gun, switch hotbar, mine, and drink while gripping -> ALL must be blocked!
        sim.input.attackQueued = true
        sim.input.isMining = true
        sim.commands.post(GameCommand.SelectHotbar(1))
        sim.commands.post(GameCommand.DrinkHydration(ItemId.WATER_BOTTLE))
        sim.step(0.05f)
        assertEquals("Pistol must not fire while on ladder", 10, sim.slots[0].durability)
        assertEquals("Hotbar must not switch while on ladder", 0, sim.selectedHotbarIndex)
        assertEquals("Water bottle must not be consumed while on ladder", 2, sim.slots[2].count)
        sim.input.isMining = false

        // Hold Climb Up -> ascends ladder AND advances world time (ACTION)
        val yBeforeClimb = sim.playerY
        val clockBeforeClimb = sim.worldElapsedSeconds
        sim.input.ladderClimbUpHeld = true
        repeat(20) { sim.step(0.05f) }
        sim.input.ladderClimbUpHeld = false

        assertTrue("Holding Climb Up must ascend ladder (before=$yBeforeClimb, after=${sim.playerY})", sim.playerY > yBeforeClimb + 1.5f)
        assertTrue("Climbing ladder must advance world clock", sim.worldElapsedSeconds > clockBeforeClimb + 0.5)

        // Stationary on rungs -> world time freezes again without falling
        val yAtMidRung = sim.playerY
        repeat(10) { sim.step(0.05f) }
        assertEquals(TimeFreezeState.FROZEN, sim.timeFreezeState)
        assertEquals("Stationary grip must hold vertical position", yAtMidRung, sim.playerY, 0.01f)

        // Hold Descend -> descends ladder safely
        sim.input.ladderClimbDownHeld = true
        repeat(15) { sim.step(0.05f) }
        sim.input.ladderClimbDownHeld = false
        assertTrue("Holding Descend must move player downward (mid=$yAtMidRung, now=${sim.playerY})", sim.playerY < yAtMidRung - 0.8f)

        // Release ladder explicitly -> hands are free again
        if (sim.isGrippingLadder) {
            sim.commands.post(GameCommand.ToggleLadderGrip)
            sim.step(0.05f)
        }
        assertFalse("Releasing ladder must clear grip", sim.isGrippingLadder)
        assertFalse("Hands must be free after releasing ladder", sim.isHandsOccupiedForTraversal())
    }

    @Test
    fun ascendingWallLadderToTopClimbsCleanlyOntoLedgeWithoutFalling() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val cx = floor(sim.playerX).toInt()
        val floorY = floor(sim.playerY).toInt() - 1
        val cz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, cx, floorY, cz, radius = 5)

        // 4-block stone wall at (cx, floorY+1..floorY+4, cz - 2), ladder at (cx, floorY+1..floorY+4, cz - 1)
        for (dy in 1..4) {
            sim.world.setBlock(cx, floorY + dy, cz - 2, BlockId.STONE)
            sim.world.setBlock(cx, floorY + dy, cz - 1, BlockId.LADDER)
        }
        val expectedLedgeY = (floorY + 5).toFloat()

        sim.playerX = cx + 0.5f
        sim.playerY = (floorY + 1).toFloat()
        sim.playerZ = cz + 0.35f
        sim.yaw = 0f // facing -Z toward wall
        sim.onGround = true

        sim.commands.post(GameCommand.ToggleLadderGrip)
        sim.step(0.05f)
        assertTrue(sim.isGrippingLadder)

        // Hold Climb Up all the way to the top of the ladder
        sim.input.ladderClimbUpHeld = true
        repeat(45) {
            if (sim.isGrippingLadder) sim.step(0.05f)
        }
        sim.input.ladderClimbUpHeld = false

        assertFalse("Reaching top of wall ladder should climb off and release grip", sim.isGrippingLadder)
        assertTrue("Player must stand grounded on top ledge", sim.onGround)
        assertEquals("Player must stand at top ledge height", expectedLedgeY, sim.playerY, 0.05f)
        assertEquals("Player must be centered on wall top cell Z", cz - 2, floor(sim.playerZ).toInt())

        // Wait 20 ticks after dismounting to confirm player does not fall back down
        sim.input.waitHeld = true
        repeat(20) { sim.step(0.05f) }
        sim.input.waitHeld = false
        assertTrue("Player must stay grounded after climbing off", sim.onGround)
        assertEquals("Player must not fall after climbing off", expectedLedgeY, sim.playerY, 0.05f)
    }

    @Test
    fun ascendingManholeHatchShaftClimbsOutOntoSidewalkOnlyWhenHatchOpen() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val cx = floor(sim.playerX).toInt()
        val deckY = floor(sim.playerY).toInt() + 3
        val cz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, cx, deckY - 5, cz, radius = 6)

        // Build enclosed 1x1 vertical shaft topped by a deck at deckY with MANHOLE_HATCH at (cx, deckY, cz)
        for (dx in -2..2) for (dz in -2..2) {
            sim.world.setBlock(cx + dx, deckY, cz + dz, BlockId.SIDEWALK)
            for (dy in 1..3) {
                sim.world.setBlock(cx + dx, deckY + dy, cz + dz, BlockId.AIR)
            }
        }
        sim.world.setBlock(cx, deckY, cz, BlockId.MANHOLE_HATCH)
        for (y in (deckY - 4)..(deckY - 1)) {
            sim.world.setBlock(cx + 1, y, cz, BlockId.CONCRETE_BRICK)
            sim.world.setBlock(cx, y, cz, BlockId.LADDER)
        }

        // Start gripping inside shaft beneath CLOSED manhole hatch -> cannot climb through closed hatch
        sim.playerX = cx + 0.5f
        sim.playerY = (deckY - 3).toFloat()
        sim.playerZ = cz + 0.5f
        sim.yaw = 90f // facing +X sidewalk
        sim.commands.post(GameCommand.ToggleLadderGrip)
        sim.step(0.05f)
        assertTrue(sim.isGrippingLadder)

        sim.input.ladderClimbUpHeld = true
        repeat(35) { sim.step(0.05f) }
        sim.input.ladderClimbUpHeld = false
        assertTrue("Closed manhole hatch must keep player below deck", sim.playerY < deckY - 0.5f)

        // Open manhole hatch -> holding Climb Up climbs smoothly out onto sidewalk deck at Y = deckY + 1
        sim.redstoneAndUtilitySystem.toggleManhole(cx, deckY, cz)
        assertTrue(sim.redstoneAndUtilitySystem.isManholeOpen(cx, deckY, cz))

        sim.input.ladderClimbUpHeld = true
        repeat(45) {
            if (sim.isGrippingLadder) sim.step(0.05f)
        }
        sim.input.ladderClimbUpHeld = false

        val expectedDeckTop = (deckY + 1).toFloat()
        assertFalse("Player must dismount cleanly onto sidewalk deck", sim.isGrippingLadder)
        assertTrue("Player must be grounded on sidewalk deck", sim.onGround)
        assertEquals("Player must stand on sidewalk deck top", expectedDeckTop, sim.playerY, 0.05f)
        assertTrue(
            "Player must have exited the shaft opening cell",
            floor(sim.playerX).toInt() != cx || floor(sim.playerZ).toInt() != cz,
        )

        // Confirm player stays grounded and can also detect the shaft ladder from the sidewalk edge
        sim.input.waitHeld = true
        repeat(15) { sim.step(0.05f) }
        sim.input.waitHeld = false
        assertEquals("Player must stay on sidewalk without falling back into shaft", expectedDeckTop, sim.playerY, 0.05f)
        assertTrue("Standing beside open manhole shaft should detect ladder for descending", sim.computeLadderHudState().nearLadder)
    }

    @Test
    fun grippingLadderPreventsSlippingIntoAirAllowsLandingWalkOffAndSafeTopRelease() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val cx = floor(sim.playerX).toInt()
        val floorY = floor(sim.playerY).toInt() - 1
        val cz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, cx, floorY, cz, radius = 6)

        // Tall 6-block wall + ladder at (cx, floorY+1..floorY+6, cz - 1), with an intermediate floor landing at floorY + 3 on +X side
        for (dy in 1..6) {
            sim.world.setBlock(cx, floorY + dy, cz - 2, BlockId.STONE)
            sim.world.setBlock(cx, floorY + dy, cz - 1, BlockId.LADDER)
        }
        sim.world.setBlock(cx + 1, floorY + 3, cz - 1, BlockId.OAK_PLANKS)
        sim.world.setBlock(cx + 2, floorY + 3, cz - 1, BlockId.OAK_PLANKS)

        // 1. Mid-ladder at floorY + 2 (open air on -X and +Z): pushing toward open air must NOT drop player off ladder
        sim.playerX = cx + 0.5f
        sim.playerY = (floorY + 2).toFloat()
        sim.playerZ = (cz - 1) + 0.5f
        sim.yaw = 0f
        sim.commands.post(GameCommand.ToggleLadderGrip)
        sim.step(0.05f)
        assertTrue(sim.isGrippingLadder)

        sim.input.moveX = -1f // push left into empty air
        repeat(15) { sim.step(0.05f) }
        sim.input.moveX = 0f
        assertTrue("Pushing into open air while gripping must keep player safely on ladder", sim.isGrippingLadder)
        assertEquals("Player X cell must remain on ladder column", cx, floor(sim.playerX).toInt())

        // 2. Climb to intermediate landing height (floorY + 3.6 -> within 0.65 lip step-up of floorY + 4.0) and walk right onto planks
        sim.playerY = (floorY + 3.65f)
        sim.input.moveX = 1f // push right (+X) onto intermediate landing
        repeat(20) {
            if (sim.isGrippingLadder) sim.step(0.05f)
        }
        sim.input.moveX = 0f
        assertFalse("Stepping horizontally onto intermediate landing must auto-dismount", sim.isGrippingLadder)
        assertTrue("Player must be grounded on intermediate landing", sim.onGround)
        assertEquals("Player must step up smoothly onto landing top", (floorY + 4).toFloat(), sim.playerY, 0.05f)
        assertEquals(cx + 1, floor(sim.playerX).toInt())

        // 3. Re-grip and position right near the top of the 6-block ladder, then tap Release -> safely steps onto top ledge!
        sim.playerX = cx + 0.5f
        sim.playerY = (floorY + 6.45f)
        sim.playerZ = (cz - 1) + 0.5f
        sim.yaw = 0f
        sim.isGrippingLadder = true
        sim.grippedLadderCoord = com.example.game.core.ContainerCoord(cx, floorY + 6, cz - 1)
        sim.onGround = false

        sim.commands.post(GameCommand.ToggleLadderGrip)
        sim.step(0.05f)
        assertFalse("Releasing at top of ladder must clear grip", sim.isGrippingLadder)
        assertTrue("Releasing at top of ladder must place player grounded on top ledge", sim.onGround)
        assertEquals("Top release must step onto top ledge height", (floorY + 7).toFloat(), sim.playerY, 0.05f)
        assertEquals(cz - 2, floor(sim.playerZ).toInt())
    }
}
