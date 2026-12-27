package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaBlockDestructionRules
import com.example.game.core.CddaZombieBashingRules
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import kotlin.math.floor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CddaZombieBashingTest {

    private fun newCddaSim(seed: Long): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val input = InputState().apply {
            simPaused = false
            inTitleDiorama = false
            inPauseMenu = false
        }
        val sim = GameSimulation(
            input = input,
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.inPauseMenu = false
        sim.step(0.05f)
        return sim
    }

    private fun prepareFlatArena(sim: GameSimulation): Triple<Int, Int, Int> {
        sim.zombieAndStealthSystem.clearAll()
        sim.blockDamageSystem.clearAll()
        sim.drops.clear()
        sim.animals.clear()
        sim.primedTnts.clear()
        sim.projectiles.clear()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dx in -12..12) for (dz in -12..12) {
            sim.world.setBlock(px + dx, py - 1, pz + dz, BlockId.ASPHALT)
            for (dy in 0..4) {
                sim.world.setBlock(px + dx, py + dy, pz + dz, BlockId.AIR)
            }
        }
        sim.playerX = px + 0.5f
        sim.playerY = py.toFloat()
        sim.playerZ = pz + 0.5f
        sim.velX = 0f
        sim.velY = 0f
        sim.velZ = 0f
        sim.input.waitHeld = true
        return Triple(px, py, pz)
    }

    @Test
    fun `stone metal and reinforced blocks are strictly immune in rules and against live Armored Hulk`() {
        val immuneBlocks = listOf(
            BlockId.STONE,
            BlockId.COBBLESTONE,
            BlockId.URBAN_BRICK,
            BlockId.BRICK_BLOCK,
            BlockId.CINDER_BLOCK,
            BlockId.CONCRETE_BRICK,
            BlockId.SIDEWALK,
            BlockId.ASPHALT,
            BlockId.ASPHALT_STRIPE,
            BlockId.CORRUGATED_STEEL,
            BlockId.SCRAP_PANEL,
            BlockId.CHAINLINK_FENCE,
            BlockId.METAL_LOCKER,
            BlockId.BUILT_LOCKER,
            BlockId.TOOL_BIN,
            BlockId.WOOD_STOVE,
            BlockId.IRON_DOOR,
            BlockId.BUNKER_DOOR,
            BlockId.SECURITY_SAFE,
            BlockId.REINFORCED_DOOR,
            BlockId.REINFORCED_BARRICADE,
            BlockId.REINFORCED_FRAME,
            BlockId.SANDBAG_WALL,
            BlockId.AUTODOC_RIG,
            BlockId.FUEL_GENERATOR,
            BlockId.COMPUTER_TERMINAL,
        )
        for (bid in immuneBlocks) {
            assertFalse("Block $bid must NOT be zombie-bashable", CddaZombieBashingRules.isZombieBashable(bid))
            assertTrue(
                "Immune block $bid must have infinite destruction time",
                CddaZombieBashingRules.standardDestructionSeconds(bid).isInfinite(),
            )
            assertEquals(
                "Immune block $bid must receive 0 bash damage",
                0f,
                CddaZombieBashingRules.damagePerBashStrike(bid, 100f, ZombieVariant.HULK),
                0.0001f,
            )
        }

        // Verify live Armored Hulk simulation cannot damage, crack, break, or step over immune barriers
        val sim = newCddaSim(seed = 4101L)
        val (px, py, pz) = prepareFlatArena(sim)
        val liveCheckBlocks = listOf(
            BlockId.URBAN_BRICK,
            BlockId.CINDER_BLOCK,
            BlockId.CONCRETE_BRICK,
            BlockId.IRON_DOOR,
            BlockId.REINFORCED_DOOR,
            BlockId.REINFORCED_BARRICADE,
            BlockId.CHAINLINK_FENCE,
            BlockId.BUILT_LOCKER,
            BlockId.WOOD_STOVE,
        )
        for (bid in liveCheckBlocks) {
            sim.zombieAndStealthSystem.clearAll()
            sim.blockDamageSystem.clearAll()
            val bx = px + 3
            sim.world.setBlock(bx, py, pz, bid)
            sim.world.setBlock(bx, py + 1, pz, if (bid == BlockId.CHAINLINK_FENCE) BlockId.AIR else bid)
            val hulk = ZombieEntityState(
                id = 900 + (bid.toInt() and 0xFF),
                variant = ZombieVariant.HULK,
                x = bx + 1.55f,
                y = py.toFloat(),
                z = pz + 0.5f,
                aiState = ZombieAiState.CHASING,
                targetX = sim.playerX,
                targetY = sim.playerY,
                targetZ = sim.playerZ,
                investigateTimer = 30f,
            )
            sim.zombieAndStealthSystem.zombies.add(hulk)
            repeat(600) { sim.step(0.05f) } // 30 full seconds of Armored Hulk pressing against barrier
            assertEquals("Armored Hulk must never destroy immune block $bid", bid, sim.world.getBlock(bx, py, pz))
            assertEquals("Immune block $bid must take zero damage", 0f, sim.blockDamageSystem.getDamage(bx, py, pz), 0.0001f)
            assertTrue("Armored Hulk must remain blocked behind $bid (x=${hulk.x})", hulk.x > bx + 0.9f)
        }
    }

    @Test
    fun `single shambler breaks glass fence and wood door at standard destruction timing`() {
        val sim = newCddaSim(seed = 4102L)

        fun timeShamblerBreak(blockId: Byte, maxSeconds: Float): Float {
            val (px, py, pz) = prepareFlatArena(sim)
            val bx = px + 3
            sim.world.setBlock(bx, py, pz, blockId)
            val shambler = ZombieEntityState(
                id = 1001,
                variant = ZombieVariant.SHAMBLER,
                x = bx + 1.15f,
                y = py.toFloat(),
                z = pz + 0.5f,
                aiState = ZombieAiState.CHASING,
                targetX = sim.playerX,
                targetY = sim.playerY,
                targetZ = sim.playerZ,
                investigateTimer = 120f,
            )
            sim.zombieAndStealthSystem.zombies.add(shambler)
            var elapsed = 0f
            val dt = 0.05f
            while (sim.world.getBlock(bx, py, pz) == blockId && elapsed < maxSeconds) {
                sim.zombieAndStealthSystem.zombies.retainAll { it.id == shambler.id }
                sim.step(dt)
                elapsed += dt
            }
            assertEquals("Block $blockId should be broken within ${maxSeconds}s", BlockId.AIR, sim.world.getBlock(bx, py, pz))
            return elapsed
        }

        val glassStd = CddaBlockDestructionRules.bruteForceSeconds(BlockId.CRACKED_GLASS, heldItemId = 0)
        val glassElapsed = timeShamblerBreak(BlockId.CRACKED_GLASS, maxSeconds = 15f)
        assertTrue(
            "Shambler glass break ($glassElapsed s) must match standard timing (~$glassStd s)",
            glassElapsed in (glassStd - 1.5f)..(glassStd + 2.0f),
        )

        val fenceStd = CddaBlockDestructionRules.bruteForceSeconds(BlockId.FENCE, heldItemId = 0)
        val fenceElapsed = timeShamblerBreak(BlockId.FENCE, maxSeconds = 55f)
        assertTrue(
            "Shambler wooden fence break ($fenceElapsed s) must match standard timing (~$fenceStd s) without stepping over",
            fenceElapsed in (fenceStd - 2.5f)..(fenceStd + 3.0f),
        )

        val doorStd = CddaBlockDestructionRules.bruteForceSeconds(BlockId.WOOD_DOOR, heldItemId = 0)
        val doorElapsed = timeShamblerBreak(BlockId.WOOD_DOOR, maxSeconds = 75f)
        assertTrue(
            "Shambler wood door break ($doorElapsed s) must match standard timing (~$doorStd s)",
            doorElapsed in (doorStd - 3.0f)..(doorStd + 3.5f),
        )
    }

    @Test
    fun `brutes and hulks bash faster hordes stack damage and crippled arms slow bashing`() {
        val sim = newCddaSim(seed = 4103L)

        fun timeBreach(variants: List<ZombieVariant>, blockId: Byte = BlockId.WOOD_DOOR): Float {
            val (px, py, pz) = prepareFlatArena(sim)
            val bx = px + 3
            sim.world.setBlock(bx, py, pz, blockId)
            variants.forEachIndexed { idx, variant ->
                sim.zombieAndStealthSystem.zombies.add(
                    ZombieEntityState(
                        id = 2000 + idx,
                        variant = variant,
                        x = bx + 1.12f,
                        y = py.toFloat(),
                        z = pz + 0.5f + (idx - (variants.size - 1) * 0.5f) * 0.14f,
                        aiState = ZombieAiState.CHASING,
                        targetX = sim.playerX,
                        targetY = sim.playerY,
                        targetZ = sim.playerZ,
                        investigateTimer = 120f,
                    ),
                )
            }
            var elapsed = 0f
            while (sim.world.getBlock(bx, py, pz) == blockId && elapsed < 80f) {
                sim.zombieAndStealthSystem.zombies.retainAll { it.id in 2000..(2000 + variants.size) }
                sim.step(0.05f)
                elapsed += 0.05f
            }
            assertEquals("Barricade/door must break for $variants", BlockId.AIR, sim.world.getBlock(bx, py, pz))
            return elapsed
        }

        val shamblerTime = timeBreach(listOf(ZombieVariant.SHAMBLER))
        val bruteTime = timeBreach(listOf(ZombieVariant.BRUTE))
        val hulkTime = timeBreach(listOf(ZombieVariant.HULK))
        val pairTime = timeBreach(listOf(ZombieVariant.SHAMBLER, ZombieVariant.SHAMBLER))

        assertTrue("Brute ($bruteTime s) must break Wood Door faster than Shambler ($shamblerTime s)", bruteTime < shamblerTime * 0.72f)
        assertTrue("Hulk ($hulkTime s) must break Wood Door faster than Brute ($bruteTime s)", hulkTime < bruteTime * 0.85f)
        assertTrue("Two Shamblers ($pairTime s) must stack damage to break roughly twice as fast as one ($shamblerTime s)", pairTime < shamblerTime * 0.60f)

        // Arm damage slows bashing proportionally
        val healthyDmg = CddaZombieBashingRules.damagePerBashStrike(BlockId.WOOD_DOOR, 20f, ZombieVariant.SHAMBLER, 1.0f)
        val crippledZombie = ZombieEntityState(id = 2500, variant = ZombieVariant.SHAMBLER, x = 0f, y = 0f, z = 0f)
        crippledZombie.body.applyHit(LimbZone.LEFT_ARM, 50f)
        crippledZombie.body.applyHit(LimbZone.RIGHT_ARM, 50f)
        val crippledDmg = CddaZombieBashingRules.damagePerBashStrike(
            BlockId.WOOD_DOOR,
            20f,
            ZombieVariant.SHAMBLER,
            crippledZombie.body.attackDamageMultiplier(),
        )
        assertTrue("Crippled arms ($crippledDmg) must deal less bash damage than healthy arms ($healthyDmg)", crippledDmg < healthyDmg * 0.7f)
    }

    @Test
    fun `idle zombies do not bash while investigating zombies bash and draw nearby idle zombies without looping`() {
        val sim = newCddaSim(seed = 4104L)
        val (px, py, pz) = prepareFlatArena(sim)
        val bx = px + 5
        sim.world.setBlock(bx, py, pz, BlockId.CRACKED_GLASS)

        // 1. IDLE zombie walking into glass does not bash it (keep player far away behind opaque brick wall on flat floor)
        for (dz in -2..2) for (dy in 0..2) {
            sim.world.setBlock(px - 4, py + dy, pz + dz, BlockId.URBAN_BRICK)
        }
        sim.playerX = px - 10.5f
        sim.playerY = py.toFloat()
        sim.playerZ = pz + 0.5f
        sim.zombieAndStealthSystem.scentCells.clear()
        sim.zombieAndStealthSystem.noiseEvents.clear()

        val idleZombie = ZombieEntityState(
            id = 3001,
            variant = ZombieVariant.SHAMBLER,
            x = bx + 1.45f,
            y = py.toFloat(),
            z = pz + 0.5f,
            aiState = ZombieAiState.IDLE,
            wanderDirX = -1f,
            wanderDirZ = 0f,
            wanderTimer = 15f,
        )
        sim.zombieAndStealthSystem.zombies.add(idleZombie)
        repeat(180) {
            sim.zombieAndStealthSystem.zombies.retainAll { it.id == idleZombie.id }
            sim.step(0.05f)
        } // 9s
        assertEquals("Idle wandering zombie must NOT break glass", BlockId.CRACKED_GLASS, sim.world.getBlock(bx, py, pz))
        assertEquals("Idle wandering zombie must deal zero damage to glass", 0f, sim.blockDamageSystem.getDamage(bx, py, pz), 0.0001f)

        // 2. INVESTIGATING zombie bashes through glass and alerts a nearby IDLE zombie via bash noise
        val bystander = ZombieEntityState(
            id = 3002,
            variant = ZombieVariant.SHAMBLER,
            x = bx + 6.5f,
            y = py.toFloat(),
            z = pz + 0.5f,
            aiState = ZombieAiState.IDLE,
            wanderTimer = 20f,
        )
        sim.zombieAndStealthSystem.zombies.add(bystander)
        idleZombie.aiState = ZombieAiState.INVESTIGATING
        idleZombie.targetX = bx - 1.5f
        idleZombie.targetY = py.toFloat()
        idleZombie.targetZ = pz + 0.5f
        idleZombie.investigateTimer = 10f
        idleZombie.bashCooldown = 0.05f

        var steps = 0
        while (sim.world.getBlock(bx, py, pz) == BlockId.CRACKED_GLASS && steps < 220) {
            sim.step(0.05f)
            steps++
        }
        assertEquals("Investigating zombie must shatter glass blocking its path", BlockId.AIR, sim.world.getBlock(bx, py, pz))
        assertEquals(
            "Nearby idle zombie must be drawn to investigate bash noise",
            ZombieAiState.INVESTIGATING,
            bystander.aiState,
        )

        // 3. Anti-loop check: investigating zombie pounding a thick Wood Door eventually expires instead of self-refreshing forever
        val doorX = px + 8
        sim.zombieAndStealthSystem.clearAll()
        sim.blockDamageSystem.clearAll()
        sim.world.setBlock(doorX, py, pz, BlockId.WOOD_DOOR)
        val soloInvestigator = ZombieEntityState(
            id = 3003,
            variant = ZombieVariant.SHAMBLER,
            x = doorX + 1.05f,
            y = py.toFloat(),
            z = pz + 0.5f,
            aiState = ZombieAiState.INVESTIGATING,
            targetX = doorX - 1.5f,
            targetY = py.toFloat(),
            targetZ = pz + 0.5f,
            investigateTimer = 4.0f,
        )
        sim.zombieAndStealthSystem.zombies.add(soloInvestigator)
        repeat(120) { sim.step(0.05f) } // 6s > 4s timer
        assertEquals(
            "Solo investigating zombie must not infinitely refresh its own timer from its own bash noise",
            ZombieAiState.IDLE,
            soloInvestigator.aiState,
        )
        assertTrue(
            "Solo investigating zombie still damaged the door before losing interest",
            sim.blockDamageSystem.getDamageFraction(doorX, py, pz) > 0f,
        )
    }

    @Test
    fun `smashed storage crate spills stored items and upper window breaks above immune brick sill`() {
        val sim = newCddaSim(seed = 4105L)
        val (px, py, pz) = prepareFlatArena(sim)

        // 1. Storage Crate containing a Medkit spills its contents safely when smashed by a Hulk
        val crateX = px + 3
        sim.world.setBlock(crateX, py, pz, BlockId.STORAGE_CRATE)
        val packed = GrowthNode.packCoord(crateX, py, pz)
        val crateSlots = Array(18) { InventorySlot() }
        crateSlots[0] = InventorySlot(itemId = ItemId.MEDKIT, count = 2)
        sim.chestInventories[packed] = crateSlots

        val hulk = ZombieEntityState(
            id = 4001,
            variant = ZombieVariant.HULK,
            x = crateX + 1.15f,
            y = py.toFloat(),
            z = pz + 0.5f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            investigateTimer = 60f,
        )
        sim.zombieAndStealthSystem.zombies.add(hulk)
        var steps = 0
        while (sim.world.getBlock(crateX, py, pz) == BlockId.STORAGE_CRATE && steps < 600) {
            sim.step(0.05f)
            steps++
        }
        assertEquals("Hulk must smash wooden Storage Crate", BlockId.AIR, sim.world.getBlock(crateX, py, pz))
        assertTrue("Stored Medkits must spill onto the ground when crate is smashed", sim.drops.any { it.itemId == ItemId.MEDKIT && it.count >= 2 })
        assertTrue("Smashed Storage Crate must drop kindling salvage", sim.drops.any { it.itemId == ItemId.KINDLING })

        // 2. Head-height Cracked Glass window above immune Urban Brick sill: glass shatters while brick stays untouched
        sim.zombieAndStealthSystem.clearAll()
        sim.blockDamageSystem.clearAll()
        val winX = px + 3
        sim.world.setBlock(winX, py, pz, BlockId.URBAN_BRICK)
        sim.world.setBlock(winX, py + 1, pz, BlockId.CRACKED_GLASS)
        val shambler = ZombieEntityState(
            id = 4002,
            variant = ZombieVariant.SHAMBLER,
            x = winX + 1.12f,
            y = py.toFloat(),
            z = pz + 0.5f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            investigateTimer = 30f,
        )
        sim.zombieAndStealthSystem.zombies.add(shambler)
        steps = 0
        while (sim.world.getBlock(winX, py + 1, pz) == BlockId.CRACKED_GLASS && steps < 240) {
            sim.step(0.05f)
            steps++
        }
        assertEquals("Chasing zombie must shatter head-height window pane", BlockId.AIR, sim.world.getBlock(winX, py + 1, pz))
        assertEquals("Immune brick sill beneath window must remain intact", BlockId.URBAN_BRICK, sim.world.getBlock(winX, py, pz))
        assertEquals("Immune brick sill must take zero damage", 0f, sim.blockDamageSystem.getDamage(winX, py, pz), 0.0001f)
    }
}
