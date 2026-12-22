package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CommandBus
import com.example.game.core.ComposterMechanics
import com.example.game.core.ContextActionKind
import com.example.game.core.CraftStation
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMode
import com.example.game.render.VoxelMesher
import com.example.game.sim.BlockMechanics
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposterTest {
    private fun createSim(onSave: (SaveSnapshot) -> Unit = {}): GameSimulation {
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = ProceduralAudioEngine().apply { enabled = false },
            onHudUpdate = {},
            onRequestSave = onSave,
            onRequestClearSave = {},
        )
        sim.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        return sim
    }

    @Test
    fun `plant values scale from flowers and seeds lowest up to moss adding a quarter of full`() {
        val seeds = ComposterMechanics.compostValueFor(ItemId.WHEAT_SEEDS)
        val poppy = ComposterMechanics.compostValueFor(BlockId.POPPY.toInt() and 0xFF)
        val dandelion = ComposterMechanics.compostValueFor(BlockId.DANDELION.toInt() and 0xFF)
        val sapling = ComposterMechanics.compostValueFor(ItemId.SAPLING_OAK)
        val leaves = ComposterMechanics.compostValueFor(BlockId.OAK_LEAVES.toInt() and 0xFF)
        val wheat = ComposterMechanics.compostValueFor(ItemId.WHEAT)
        val pumpkin = ComposterMechanics.compostValueFor(BlockId.PUMPKIN.toInt() and 0xFF)
        val moss = ComposterMechanics.compostValueFor(BlockId.MOSS.toInt() and 0xFF)

        assertTrue("Seeds must be compostable", seeds > 0)
        assertEquals("Poppy and Seeds share lowest tier", seeds, poppy)
        assertEquals("Dandelion and Seeds share lowest tier", seeds, dandelion)
        assertTrue("Saplings add more than flowers/seeds", sapling > seeds)
        assertEquals("Leaves match sapling tier", sapling, leaves)
        assertTrue("Wheat adds more than saplings", wheat > sapling)
        assertTrue("Pumpkin adds more than wheat", pumpkin > wheat)
        assertTrue("Moss adds more than pumpkin", moss > pumpkin)
        assertEquals("Moss adds exactly 1/4 of full capacity", ComposterMechanics.MAX_FILL / 4, moss)

        // Non-plant materials are rejected
        assertEquals(0, ComposterMechanics.compostValueFor(BlockId.COBBLESTONE.toInt()))
        assertEquals(0, ComposterMechanics.compostValueFor(BlockId.DIRT.toInt()))
        assertEquals(0, ComposterMechanics.compostValueFor(ItemId.BONE_MEAL))
        assertEquals(0, ComposterMechanics.compostValueFor(ItemId.IRON_INGOT))
    }

    @Test
    fun `four moss blocks fill composter and full workflow produces collectable dirt`() {
        val sim = createSim()
        val cx = 2
        val cy = 1
        val cz = 0
        sim.world.setBlock(cx, cy, cz, BlockId.COMPOSTER)
        val packed = GrowthNode.packCoord(cx, cy, cz)
        val hit = RaycastHit(cx, cy, cz, 0, 1, 0, 2f)

        // Put 6 Moss Blocks in slot 0
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(BlockId.MOSS.toInt() and 0xFF, 6)

        // 4 Moss Blocks -> 25%, 50%, 75%, 100% (FULL_NEEDS_BONEMEAL)
        for (expectedFill in listOf(25, 50, 75, 100)) {
            sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
            val state = sim.blockStates[packed] ?: 0
            assertEquals(expectedFill, ComposterMechanics.fillPercentOf(state))
        }
        assertEquals("4 Moss consumed, 2 remaining", 2, sim.slots[0].count)
        assertEquals(ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL, ComposterMechanics.stageOf(sim.blockStates[packed] ?: 0))

        // Attempting to add another Moss Block once full MUST NOT consume it
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Full composter must not accept more plant material", 2, sim.slots[0].count)

        // Add 1 Bone Meal to start the compost timer
        sim.slots[1] = InventorySlot(ItemId.BONE_MEAL, 3)
        sim.selectedHotbarIndex = 1
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Exactly 1 Bone Meal consumed", 2, sim.slots[1].count)
        assertEquals(ComposterMechanics.STAGE_COMPOSTING, ComposterMechanics.stageOf(sim.blockStates[packed] ?: 0))
        assertTrue("Active timer registered", (sim.composterTimers[packed] ?: 0f) > 0f)

        // Attempting to add more Bone Meal or plants while composting consumes nothing
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Extra Bone Meal must not be consumed while composting", 2, sim.slots[1].count)
        sim.selectedHotbarIndex = 0
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Plants must not be consumed while composting", 2, sim.slots[0].count)

        // Advance timer to completion
        sim.composterSystem.update(ComposterMechanics.COMPOST_DURATION_SECONDS + 0.25f)
        assertEquals(ComposterMechanics.STAGE_READY, ComposterMechanics.stageOf(sim.blockStates[packed] ?: 0))
        assertFalse("Timer removed once ready", packed in sim.composterTimers)

        // Collect dirt with empty hand
        val dirtBefore = InventoryOps.countOf(sim.slots, BlockId.DIRT.toInt())
        sim.slots[2] = InventorySlot()
        sim.selectedHotbarIndex = 2
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)

        assertEquals("Player receives 1 Dirt block", dirtBefore + 1, InventoryOps.countOf(sim.slots, BlockId.DIRT.toInt()))
        assertEquals("Composter resets to empty (0%)", 0, ComposterMechanics.fillPercentOf(sim.blockStates[packed] ?: 0))
        assertEquals(ComposterMechanics.STAGE_FILLING, ComposterMechanics.stageOf(sim.blockStates[packed] ?: 0))
    }

    @Test
    fun `overfilling consumes the plant material that hits full then rejects all subsequent plants`() {
        val sim = createSim()
        val cx = 2
        val cy = 1
        val cz = 0
        sim.world.setBlock(cx, cy, cz, BlockId.COMPOSTER)
        val packed = GrowthNode.packCoord(cx, cy, cz)
        val hit = RaycastHit(cx, cy, cz, 0, 1, 0, 2f)

        // Fill to 90% using 3 Moss (75%) + 1 Apple (15%) -> 90%
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(BlockId.MOSS.toInt() and 0xFF, 5)
        repeat(3) { sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit) }
        assertEquals(75, ComposterMechanics.fillPercentOf(sim.blockStates[packed] ?: 0))

        // Compostable food (Apple) should feed the composter even if player is hungry!
        sim.hunger = 10f
        sim.slots[1] = InventorySlot(ItemId.APPLE, 2)
        sim.selectedHotbarIndex = 1
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Apple added to composter, not eaten", 10f, sim.hunger, 0.001f)
        assertEquals(1, sim.slots[1].count)
        assertEquals(90, ComposterMechanics.fillPercentOf(sim.blockStates[packed] ?: 0))

        // Bone Meal before 100% must be rejected and NOT consumed
        sim.slots[2] = InventorySlot(ItemId.BONE_MEAL, 2)
        sim.selectedHotbarIndex = 2
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Bone Meal not consumed before full", 2, sim.slots[2].count)
        assertEquals(ComposterMechanics.STAGE_FILLING, ComposterMechanics.stageOf(sim.blockStates[packed] ?: 0))

        // Overfill: at 90%, adding 1 Moss (+25 = 115) MUST still consume the Moss and cap at 100%
        sim.selectedHotbarIndex = 0
        val mossBeforeOverfill = sim.slots[0].count
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Overfilling consumes the plant material", mossBeforeOverfill - 1, sim.slots[0].count)
        assertEquals("Fill capped at 100%", 100, ComposterMechanics.fillPercentOf(sim.blockStates[packed] ?: 0))
        assertEquals(ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL, ComposterMechanics.stageOf(sim.blockStates[packed] ?: 0))

        // Once full/overfilled, adding any further plant (Seeds, Flowers, Moss, Apple) MUST NOT be consumed
        sim.slots[3] = InventorySlot(ItemId.WHEAT_SEEDS, 4)
        sim.selectedHotbarIndex = 3
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Seeds rejected once full", 4, sim.slots[3].count)

        sim.selectedHotbarIndex = 1
        sim.handlePlaceOrUse(0.5f, 2f, 0.5f, 1f, -0.3f, 0f, hit)
        assertEquals("Apple rejected once full", 1, sim.slots[1].count)
    }

    @Test
    fun `breaking a ready composter drops both composter and ready dirt block`() {
        val sim = createSim()
        val cx = 3
        val cy = 1
        val cz = 0
        sim.world.setBlock(cx, cy, cz, BlockId.COMPOSTER)
        val packed = GrowthNode.packCoord(cx, cy, cz)
        sim.blockStates[packed] = ComposterMechanics.encodeState(100, ComposterMechanics.STAGE_READY, 0)
        sim.drops.clear()

        sim.worldInteractionSystem.finishBreakBlock(cx, cy, cz, BlockId.COMPOSTER)

        assertTrue("Composter block dropped", sim.drops.any { it.itemId == (BlockId.COMPOSTER.toInt() and 0xFF) })
        assertTrue("Ready Dirt block dropped", sim.drops.any { it.itemId == (BlockId.DIRT.toInt() and 0xFF) })
        assertFalse("Block state cleaned up", packed in sim.blockStates)
    }

    @Test
    fun `save and load preserves composter fill and active composting timer`() {
        var lastSave: SaveSnapshot? = null
        val sim = createSim { lastSave = it }
        val cx = 2
        val cy = 1
        val cz = 1
        sim.world.setBlock(cx, cy, cz, BlockId.COMPOSTER)
        val packed = GrowthNode.packCoord(cx, cy, cz)
        sim.blockStates[packed] = ComposterMechanics.encodeState(100, ComposterMechanics.STAGE_COMPOSTING, 8)
        sim.composterTimers[packed] = 8.0f

        sim.emitSaveSnapshot()
        val snap = lastSave!!

        val reloaded = createSim()
        reloaded.applyLoadedWorld(
            WorldLoadPayload(
                isNewWorld = false,
                meta = snap.meta,
                chunks = snap.chunks.mapIndexed { idx, bytes -> idx to bytes },
                slots = snap.slots.mapIndexed { idx, slot -> idx to slot },
                bossProgress = snap.bossProgress,
                animals = snap.animals,
                growthNodes = snap.growthNodes,
                waterFlow = snap.waterFlow,
                farmlandDryTimers = snap.farmlandDryTimers,
                fireTimers = snap.fireTimers,
                chestSlots = snap.chestSlots,
                signTexts = snap.signTexts,
                blockStates = snap.blockStates,
            ),
        )

        assertEquals(ComposterMechanics.STAGE_COMPOSTING, ComposterMechanics.stageOf(reloaded.blockStates[packed] ?: 0))
        assertTrue("Reloaded composter timer rehydrated", (reloaded.composterTimers[packed] ?: 0f) >= 7.5f)

        reloaded.composterSystem.update(8.5f)
        assertEquals(ComposterMechanics.STAGE_READY, ComposterMechanics.stageOf(reloaded.blockStates[packed] ?: 0))
    }

    @Test
    fun `composter is craftable, interactive, has context prompts, and renders rising fill mesh`() {
        val sim = createSim()
        // Craft composter from 7 birch planks at workbench
        sim.slots[0] = InventorySlot(BlockId.BIRCH_PLANKS.toInt(), 7)
        sim.progressionAndLootSystem.handleCraft("composter", CraftStation.WORKBENCH)
        assertEquals(1, InventoryOps.countOf(sim.slots, BlockId.COMPOSTER.toInt() and 0xFF))

        assertTrue(BlockMechanics.isInteractiveBlock(BlockId.COMPOSTER))
        assertTrue(BlockRegistry.isSolid(BlockId.COMPOSTER))

        val cx = 1
        val cy = 1
        val cz = 0
        sim.world.setBlock(cx, cy, cz, BlockId.COMPOSTER)
        val packed = GrowthNode.packCoord(cx, cy, cz)
        sim.targetHit = RaycastHit(cx, cy, cz, 0, 1, 0, 2f)

        val emptyMesh = VoxelMesher.buildChunkMesh(
            sim.world,
            WorldGrid.worldToChunkX(cx),
            WorldGrid.worldToChunkY(cy),
            WorldGrid.worldToChunkZ(cz),
        )

        sim.blockStates[packed] = ComposterMechanics.encodeState(50, ComposterMechanics.STAGE_FILLING, 0)
        val filledMesh = VoxelMesher.buildChunkMesh(
            sim.world,
            WorldGrid.worldToChunkX(cx),
            WorldGrid.worldToChunkY(cy),
            WorldGrid.worldToChunkZ(cz),
        )
        assertTrue(
            "Filled composter emits interior fill box vertices (${filledMesh.opaqueVertexCount} > ${emptyMesh.opaqueVertexCount})",
            filledMesh.opaqueVertexCount > emptyMesh.opaqueVertexCount,
        )

        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(BlockId.MOSS.toInt() and 0xFF, 1)
        val fillPrompt = sim.worldInteractionSystem.computeContextPrompt()
        assertEquals(ContextActionKind.USE_COMPOSTER, fillPrompt?.kind)
        assertTrue(fillPrompt?.label?.contains("50%") == true)

        sim.blockStates[packed] = ComposterMechanics.encodeState(100, ComposterMechanics.STAGE_READY, 0)
        val readyPrompt = sim.worldInteractionSystem.computeContextPrompt()
        assertEquals(ContextActionKind.USE_COMPOSTER, readyPrompt?.kind)
        assertEquals("COLLECT DIRT", readyPrompt?.label)
    }
}
