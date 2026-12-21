package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.CommandBus
import com.example.game.core.ContextActionKind
import com.example.game.core.GrowthNodeSave
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.SaveSnapshot
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.data.WorldBackupCodec
import com.example.game.sim.BlockMechanics
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GameplayFixesTest {

    private fun newSim(onSave: (SaveSnapshot) -> Unit = {}): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = { _: HudSnapshot -> },
            onRequestSave = onSave,
            onRequestClearSave = {},
            onRequestOpenCraft = {},
        ).also {
            it.world.generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING)
            it.input.simPaused = false
            it.input.inTitleDiorama = false
            it.animals.clear()
        }
    }

    private fun clearPlatform(sim: GameSimulation, minX: Int = -5, maxX: Int = 5, minZ: Int = -5, maxZ: Int = 5) {
        for (x in minX..maxX) for (z in minZ..maxZ) {
            sim.world.setBlock(x, 0, z, BlockId.GRASS)
            for (y in 1..6) sim.world.setBlock(x, y, z, BlockId.AIR)
        }
    }

    @Test
    fun `stair two-step geometry supports smooth ascent and descent including sneaking`() {
        val sim = newSim()
        clearPlatform(sim)
        // Place a wooden stair at (0, 1, 0): lower tread y=1.0..1.5 (z in 0..1), upper riser y=1.5..2.0 (z in 0..0.5)
        sim.world.setBlock(0, 1, 0, BlockId.WOOD_STAIRS)
        // Full landing platform behind upper riser at z in -4..-1 with top y=2.0
        for (z in -4..-1) sim.world.setBlock(0, 1, z, BlockId.OAK_PLANKS)

        // Check pure collider helpers directly
        assertNull(BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 0.6f, 0.8f, 0.9f)?.takeIf { it != 1.5f })
        assertEquals(1.5f, BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 0.6f, 0.8f, 0.9f)!!, 0.001f)
        assertEquals(2.0f, BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 0.1f, 0.8f, 0.4f)!!, 0.001f)
        assertFalse(BlockMechanics.blockIntersectsAabb(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 1.5f, 0.6f, 0.8f, 2.5f, 0.9f))
        assertTrue(BlockMechanics.blockIntersectsAabb(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 1.5f, 0.2f, 0.8f, 2.5f, 0.4f))

        // Walk UP from z=1.5 (y=1.0) northward (-Z) through stair to landing at z=-0.5 (y=2.0)
        sim.playerX = 0.5f
        sim.playerY = 1.0f
        sim.playerZ = 1.5f
        sim.yaw = 0f // facing -Z
        sim.onGround = true
        sim.input.moveY = 1f
        sim.autoJump = false
        var sawHalfStepUp = false
        repeat(45) {
            sim.physicsSystem.updatePlayerPhysics(0.02f)
            if (sim.playerY in 1.45f..1.55f) sawHalfStepUp = true
        }
        assertTrue("Expected player to step through 1.5 mid-tread going up", sawHalfStepUp)
        assertEquals("Expected player to reach y=2.0 top landing", 2.0f, sim.playerY, 0.02f)

        // Walk DOWN with sneak enabled southward (+Z) back onto y=1.0
        sim.input.moveY = -1f
        sim.input.isSneaking = true
        var sawHalfStepDown = false
        repeat(120) {
            sim.physicsSystem.updatePlayerPhysics(0.02f)
            if (sim.playerY in 1.45f..1.55f) sawHalfStepDown = true
        }
        assertTrue("Expected player to step through 1.5 mid-tread going down", sawHalfStepDown)
        assertEquals("Expected player to descend smoothly to y=1.0 while sneaking", 1.0f, sim.playerY, 0.02f)

        // Low ceiling at y=3.0 above stair should still block standing upward into upper riser
        sim.world.setBlock(0, 3, 0, BlockId.STONE)
        sim.input.isSneaking = false
        assertTrue(sim.physicsSystem.collidesPlayer(0.5f, 2.0f, 0.2f))
        assertFalse(sim.physicsSystem.collidesPlayer(0.5f, 1.0f, 1.4f))

        // Full 1.0 cliff drop while sneaking must still be clamped
        sim.world.setBlock(0, 1, 0, BlockId.AIR)
        sim.playerX = 0.5f
        sim.playerY = 2.0f
        sim.playerZ = -0.5f
        sim.onGround = true
        sim.input.isSneaking = true
        sim.input.moveY = -1f
        repeat(80) { sim.physicsSystem.updatePlayerPhysics(0.02f) }
        assertTrue("Sneak must keep player on top of 1-block ledge", sim.playerY >= 1.98f)
    }

    @Test
    fun `mob turns smoothly pauses at edge and never drops idle loot`() {
        val sim = newSim()
        // Tiny 2x2 platform so wandering sheep hits edges immediately
        for (x in -5..5) for (z in -5..5) for (y in 0..5) sim.world.setBlock(x, y, z, BlockId.AIR)
        for (x in 0..1) for (z in 0..1) sim.world.setBlock(x, 0, z, BlockId.GRASS)

        sim.combatAndAiSystem.spawnAnimal(AnimalKind.SHEEP, 1.0f, 1.0f, 1.0f)
        val sheep = sim.animals.single()
        val startYaw = 0f
        sheep.yaw = startYaw
        sheep.targetYaw = 180f
        sheep.walkTimer = 10f
        sheep.walkDirX = 0f
        sheep.walkDirZ = 0f

        // Smooth turning: single 0.05s frame rotates at most ~11 deg (220 deg/s), never snapping
        sim.combatAndAiSystem.updateAnimals(0.05f)
        val deltaAfterOneFrame = abs(((sheep.yaw - startYaw + 540f) % 360f) - 180f)
        assertTrue("Yaw must turn smoothly (got ${sheep.yaw}, delta=$deltaAfterOneFrame)", deltaAfterOneFrame in 5f..15f)

        // Force sheep against the +X edge and step: must pause with cooldown instead of vibrating
        sheep.x = 1.98f
        sheep.z = 1.0f
        sheep.walkDirX = 1f
        sheep.walkDirZ = 0f
        sheep.turnCooldown = 0f
        sheep.stuckPauseTimer = 0f
        sim.combatAndAiSystem.updateAnimals(0.05f)
        assertTrue("Blocked mob should enter stuckPauseTimer", sheep.stuckPauseTimer > 0f)
        assertTrue("Blocked mob should apply turnCooldown", sheep.turnCooldown > 0f)

        // Run for 120 simulated seconds: zero random wandering drops allowed
        sim.drops.clear()
        repeat(2400) {
            sim.combatAndAiSystem.updateAnimals(0.05f)
        }
        assertTrue("Passive mobs must never randomly drop resources while wandering", sim.drops.isEmpty())
    }

    @Test
    fun `plant growth uses slower intervals water boost and escalating failure chance`() {
        assertEquals(90f, BlockMechanics.growthIntervalSeconds(BlockId.WHEAT_0), 0.001f)
        assertEquals(110f, BlockMechanics.growthIntervalSeconds(BlockId.SUGAR_CANE), 0.001f)
        assertEquals(150f, BlockMechanics.growthIntervalSeconds(BlockId.SAPLING_OAK), 0.001f)
        assertEquals(3.0f, BlockMechanics.growthRateMultiplier(BlockId.WHEAT_0, true), 0.001f)
        assertEquals(1.0f, BlockMechanics.growthRateMultiplier(BlockId.SAPLING_OAK, true), 0.001f)

        val c0 = BlockMechanics.growthSuccessChance(BlockId.WHEAT_0, 0)
        val c1 = BlockMechanics.growthSuccessChance(BlockId.WHEAT_0, 1)
        val c2 = BlockMechanics.growthSuccessChance(BlockId.WHEAT_0, 2)
        val c10 = BlockMechanics.growthSuccessChance(BlockId.WHEAT_0, 10)
        assertTrue("Chance must rise after each failed roll", c0 < c1 && c1 < c2)
        assertEquals(1.0f, c10, 0.001f)

        // Verify water boost accumulates 3x age and hitting interval rolls probability cleanly
        val sim = newSim()
        sim.world.setBlock(0, 0, 0, BlockId.FARMLAND_WET)
        sim.world.setBlock(0, 1, 0, BlockId.WHEAT_0)
        val key = GrowthNode.packCoord(0, 1, 0)
        sim.growthNodes[key] = GrowthNode(0, 1, 0, BlockId.WHEAT_0, age = 0f, failedRolls = 0)
        sim.farmingAndFireSystem.updateGrowthNodes(10f)
        assertEquals("Wet wheat should advance 30s of age in 10s", 30f, sim.growthNodes[key]!!.age, 0.001f)
        assertEquals("Should still be WHEAT_0 well below 90s threshold", BlockId.WHEAT_0, sim.world.getBlock(0, 1, 0))

        // Force guaranteed success after 4 failed rolls
        sim.growthNodes[key] = GrowthNode(0, 1, 0, BlockId.WHEAT_0, age = 89f, failedRolls = 4)
        sim.farmingAndFireSystem.updateGrowthNodes(1f)
        assertEquals("Should advance to WHEAT_1 once chance reaches 1.0", BlockId.WHEAT_1, sim.world.getBlock(0, 1, 0))
        assertEquals("Advancing stage must reset failedRolls", 0, sim.growthNodes[key]!!.failedRolls)
    }

    @Test
    fun `cow milking sheep shearing wool regrowth and no feed bonus drop`() {
        val sim = newSim()
        clearPlatform(sim)
        sim.playerX = 0.5f
        sim.playerY = 1.0f
        sim.playerZ = 2.0f
        sim.yaw = 0f
        sim.pitch = -10f

        // 1. Cow milking with empty bucket yields milk bucket
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 0.5f, 1.0f, 0.5f)
        sim.slots[0] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.selectedHotbarIndex = 0
        assertEquals(ContextActionKind.MILK_COW, sim.worldInteractionSystem.computeContextPrompt()?.kind)
        sim.worldInteractionSystem.handleContextAction()
        assertEquals(ItemId.MILK_BUCKET, sim.slots[0].itemId)

        // 2. Feeding unmated cow spawns ZERO bonus items
        sim.drops.clear()
        sim.slots[0] = InventorySlot(ItemId.WHEAT, 3)
        sim.worldInteractionSystem.handleContextAction()
        assertTrue("Feeding unmated cow must not spawn bonus drop", sim.drops.isEmpty())

        // 3. Sheep shearing drops wool, marks isSheared, consumes durability, hides prompt, regrows after 160s
        sim.animals.clear()
        sim.drops.clear()
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.SHEEP, 0.5f, 1.0f, 0.5f)
        val sheep = sim.animals.single()
        sim.slots[0] = InventorySlot(ItemId.SHEARS, 1, durability = 10)
        assertEquals(ContextActionKind.SHEAR_SHEEP, sim.worldInteractionSystem.computeContextPrompt()?.kind)
        sim.worldInteractionSystem.handleContextAction()
        assertTrue("Sheep must be marked sheared", sheep.isSheared)
        assertEquals(GameSimulation.SHEEP_WOOL_REGROW_SECONDS, sheep.woolRegrowTimer, 0.001f)
        assertEquals(9, sim.slots[0].durability)
        assertTrue("Shearing must drop white wool", sim.drops.any { it.itemId == BlockId.WOOL_WHITE.toInt() && it.count in 1..2 })
        assertNull("Already sheared sheep must not show SHEAR_SHEEP prompt", sim.worldInteractionSystem.computeContextPrompt()?.takeIf { it.kind == ContextActionKind.SHEAR_SHEEP })

        // Killing a sheared sheep must NOT drop extra wool
        sim.drops.clear()
        sim.combatAndAiSystem.applyDamageToAnimal(sheep, 100f)
        assertTrue("Sheared sheep should not drop extra wool on death", sim.drops.none { it.itemId == BlockId.WOOL_WHITE.toInt() })

        // Regrowth restores wool after SHEEP_WOOL_REGROW_SECONDS
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.SHEEP, 0.5f, 1.0f, 0.5f)
        val regrowSheep = sim.animals.single()
        regrowSheep.isSheared = true
        regrowSheep.woolRegrowTimer = GameSimulation.SHEEP_WOOL_REGROW_SECONDS
        sim.combatAndAiSystem.updateAnimals(159f)
        assertTrue("Sheep stays sheared before regrowth completes", regrowSheep.isSheared)
        sim.combatAndAiSystem.updateAnimals(2f)
        assertFalse("Sheep wool must regrow once timer completes", regrowSheep.isSheared)
        assertEquals(0f, regrowSheep.woolRegrowTimer, 0.001f)
    }

    @Test
    fun `backup codec v5 round-trips sheep shearing and plant failedRolls`() {
        val world = WorldGrid().apply { generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING) }
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val coord = GrowthNode.packCoord(1, 1, 1)
        val snap = SaveSnapshot(
            meta = WorldMetaData(),
            chunks = Array(WorldGrid.TOTAL_CHUNKS) { i -> world.chunks[i].copyOf() },
            slots = slots,
            bossProgress = emptyList(),
            animals = listOf(
                PassiveAnimalSave(
                    id = 4,
                    kindName = AnimalKind.SHEEP.name,
                    x = 0.5f, y = 1.0f, z = 0.5f, yaw = 90f,
                    fedTimer = 0f, produceTimer = 10f,
                    sizeScale = 1.05f, isBaby = false, growthTimer = 0f,
                    isSheared = true, woolRegrowTimer = 87.5f,
                ),
            ),
            growthNodes = listOf(
                GrowthNodeSave(packedCoord = coord, blockId = BlockId.WHEAT_1.toInt(), age = 42.25f, failedRolls = 3),
            ),
        )
        val bytes = WorldBackupCodec.encode(snap)
        val decoded = WorldBackupCodec.decode(bytes)
        val a = decoded.payload.animals.single()
        assertTrue(a.isSheared)
        assertEquals(87.5f, a.woolRegrowTimer, 0.001f)
        assertEquals(1.05f, a.sizeScale, 0.001f)
        val g = decoded.payload.growthNodes.single()
        assertEquals(3, g.failedRolls)
        assertEquals(42.25f, g.age, 0.001f)
        assertNotNull(decoded.payload.meta)
    }
}
