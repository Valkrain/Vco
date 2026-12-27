package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CommandBus
import com.example.game.core.ContainerCoord
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PlacedGhostBlueprint
import com.example.game.core.RaycastHit
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor

class CddaCloseTileReachTest {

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
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = 90911L)
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dz in -5..5) {
            for (dx in -5..5) {
                sim.world.setBlock(px + dx, py - 1, pz + dz, BlockId.ASPHALT)
                for (dy in 0..3) {
                    sim.world.setBlock(px + dx, py + dy, pz + dz, BlockId.AIR)
                }
            }
        }
        sim.playerX = px + 0.5f
        sim.playerY = py.toFloat()
        sim.playerZ = pz + 0.5f
        sim.yaw = 0f // facing -Z
        sim.pitch = 0f
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun distantTilesAreRejectedForDismantleDeconstructBuildDragAndInteract() {
        val sim = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()

        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1, durability = 100)
        sim.slots[1] = InventorySlot(ItemId.SCREWDRIVER, 1, durability = 100)
        sim.slots[2] = InventorySlot(ItemId.WOOD_PLANK, 10)
        sim.slots[3] = InventorySlot(ItemId.NAILS, 10)
        sim.slots[4] = InventorySlot(ItemId.WATER_BOTTLE, 2)
        sim.selectedHotbarIndex = 0

        // Far target: 2 tiles away (outside immediate 1-tile ring)
        val farX = px
        val farZ = pz - 2
        sim.world.setBlock(farX, py + 1, farZ, BlockId.WOODEN_TABLE)
        sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        assertNull("Raycast must ignore blocks 2+ tiles away in CDDA mode", sim.targetHit)
        assertNull("Furniture HUD must stay hidden for distant blocks", sim.furnitureSystem.computeTargetedFurnitureHud())
        assertFalse("Dismantle must reject distant table", sim.furnitureSystem.startDeconstructFurniture(farX, py + 1, farZ))
        assertFalse("Drag must reject distant table", sim.furnitureSystem.startDragFurniture(farX, py + 1, farZ))

        // Far ghost blueprint
        sim.ghostBlueprints[ContainerCoord(farX, py, farZ)] = PlacedGhostBlueprint(
            x = farX, y = py, z = farZ, blueprintId = "wooden_table", facing = 0,
        )
        assertNull("Ghost finder must ignore distant blueprints", sim.furnitureSystem.findTargetedGhost())
        assertFalse("Build ghost must reject distant blueprint", sim.furnitureSystem.startBuildGhost(farX, py, farZ))

        // Far objects: door, curtain, terminal, chest, forage bush, trap, crop
        sim.world.setBlock(farX, py, farZ, BlockId.WOOD_DOOR)
        sim.redstoneAndUtilitySystem.toggleWoodDoor(farX, py, farZ)
        assertFalse("Distant door must stay closed", sim.redstoneAndUtilitySystem.isDoorOpen(farX, py, farZ))

        sim.world.setBlock(farX, py + 1, farZ, BlockId.CRACKED_GLASS)
        assertFalse("Distant curtain must not toggle", sim.furnitureSystem.toggleWindowCurtain(farX, py + 1, farZ))

        sim.world.setBlock(farX, py, farZ, BlockId.COMPUTER_TERMINAL)
        assertFalse("Distant terminal hack must be rejected", sim.progressionAndLootSystem.startHackTerminal(farX, py, farZ))
        assertFalse("Distant terminal open must be rejected", sim.terminalHandler.openTerminal(farX, py, farZ))

        sim.world.setBlock(farX, py, farZ, BlockId.CHEST)
        sim.redstoneAndUtilitySystem.openChest(farX, py, farZ)
        assertNull("Distant chest must not open", sim.activeChestCoord)

        sim.world.setBlock(farX, py, farZ, BlockId.FORAGE_BUSH_FULL)
        assertFalse("Distant forage bush must be rejected", sim.worldInteractionSystem.handleForageBush(farX, py, farZ))

        sim.world.setBlock(farX, py, farZ, BlockId.SNARE_TRAP)
        assertFalse("Distant trap disarm must be rejected", sim.progressionAndLootSystem.startLockAction(farX, py, farZ, BlockId.SNARE_TRAP))

        sim.world.setBlock(farX, py - 1, farZ, BlockId.FARMLAND)
        assertFalse("Distant crop watering must be rejected", sim.farmingAndFireSystem.waterCropAt(farX, py - 1, farZ))

        // Far hitOverride passed directly to handlePlaceOrUse must also be rejected
        sim.worldInteractionSystem.handlePlaceOrUse(
            sim.playerX, sim.playerY + 1.56f, sim.playerZ, 0f, 0f, -1f,
            RaycastHit(farX, py, farZ, 0, 0, 1, 2f),
        )
        assertNull(sim.activeChestCoord)
    }

    @Test
    fun immediatelyAdjacentAndDiagonalTilesRemainFullyInteractable() {
        val sim = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()

        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1, durability = 100)
        sim.world.setBlock(px, py + 1, pz - 1, BlockId.WOODEN_TABLE)
        sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        assertNotNull("Adjacent table must be targeted by raycast", sim.targetHit)
        assertEquals(pz - 1, sim.targetHit!!.z)
        assertNotNull("Furniture HUD must show for adjacent table", sim.furnitureSystem.computeTargetedFurnitureHud())
        assertTrue("Dismantle must succeed on adjacent table", sim.furnitureSystem.startDeconstructFurniture(px, py + 1, pz - 1))

        sim.progressionAndLootSystem.handleCancelCraft()

        // Diagonal adjacent tile (+1, 0, -1)
        assertTrue(sim.isBlockWithinCloseReach(px + 1, py, pz - 1))
        sim.world.setBlock(px + 1, py, pz - 1, BlockId.WOOD_DOOR)
        sim.redstoneAndUtilitySystem.toggleWoodDoor(px + 1, py, pz - 1)
        assertTrue("Diagonal adjacent door must open", sim.redstoneAndUtilitySystem.isDoorOpen(px + 1, py, pz - 1))

        // Directly below feet (manhole / floor) and overhead ceiling remain reachable
        assertTrue(sim.isBlockWithinCloseReach(px, py - 1, pz))
        assertTrue(sim.isBlockWithinCloseReach(px, py + 2, pz))
    }
}
