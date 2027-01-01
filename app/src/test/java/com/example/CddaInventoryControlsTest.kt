package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.CddaInventoryControls
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PackSortMode
import com.example.game.core.RaycastHit
import com.example.game.core.SlotSwapOutcome
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.LootDrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaInventoryControlsTest {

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
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 445566L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.sprintUsingJoystick = false
        return sim
    }

    private fun clearAllSlots(sim: GameSimulation) {
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.drops.clear()
        sim.refreshCddaMovementStats()
    }

    @Test
    fun sortBackpackMergesStackablesAndPreservesQuickbarAndWornGear() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        // Quickbar & worn gear must stay untouched
        slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 10)
        slots[8] = InventorySlot(ItemId.WATER_BOTTLE, 1)
        slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        slots[ArmorSlot.LEGS.slotIndex] = InventorySlot(ItemId.CARGO_PANTS, 1)

        // Backpack slots with split stacks & mixed weight/volume/category
        slots[9] = InventorySlot(ItemId.BANDAGE, 2)
        slots[12] = InventorySlot(ItemId.CDDA_SECURITY_SAFE, 1) // very heavy
        slots[15] = InventorySlot(ItemId.BANDAGE, 3) // should merge with slot 9 -> 5
        slots[20] = InventorySlot(ItemId.WOOD_PLANK, 10) // bulky volume

        // Sort by weight descending
        CddaInventoryControls.sortBackpack(slots, PackSortMode.WEIGHT)
        assertEquals(ItemId.PISTOL, slots[0].itemId)
        assertEquals(10, slots[0].durability)
        assertEquals(ItemId.WATER_BOTTLE, slots[8].itemId)
        assertEquals(ItemId.SCAVENGER_BACKPACK, slots[ArmorSlot.BACK.slotIndex].itemId)
        assertEquals(ItemId.CARGO_PANTS, slots[ArmorSlot.LEGS.slotIndex].itemId)
        assertEquals(ItemId.CDDA_SECURITY_SAFE, slots[9].itemId)
        val mergedBandage = (9..35).map { slots[it] }.filter { it.itemId == ItemId.BANDAGE }
        assertEquals(1, mergedBandage.size)
        assertEquals(5, mergedBandage[0].count)
        assertTrue(slots[12].isEmpty) // packed contiguously at start of backpack

        // Sort by volume descending
        CddaInventoryControls.sortBackpack(slots, PackSortMode.VOLUME)
        val firstVol = CddaWeightAndEncumbrance.specFor(slots[9].itemId).volumeMl * slots[9].count
        val secondVol = CddaWeightAndEncumbrance.specFor(slots[10].itemId).volumeMl * slots[10].count
        assertTrue("Volume sort should place higher total volume first", firstVol >= secondVol)

        // Sort by category ascending
        CddaInventoryControls.sortBackpack(slots, PackSortMode.CATEGORY)
        val catOrdinals = (9..35)
            .map { slots[it] }
            .filter { !it.isEmpty }
            .map { ItemRegistry.get(it.itemId)?.category?.ordinal ?: Int.MAX_VALUE }
        assertEquals(catOrdinals.sorted(), catOrdinals)
    }

    @Test
    fun safeSwapOrStackMergesMatchingAndRejectsIncompatibleWornGear() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.AMMO_9MM, 10)
        slots[9] = InventorySlot(ItemId.AMMO_9MM, 15)
        slots[10] = InventorySlot(ItemId.WATER_BOTTLE, 1)
        slots[11] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)

        // Matching stackables merge
        val stackOutcome = CddaInventoryControls.safeSwapOrStack(slots, 9, 0)
        assertTrue(stackOutcome is SlotSwapOutcome.Stacked)
        assertEquals(25, slots[0].count)
        assertTrue(slots[9].isEmpty)

        // Reject non-armor into BACK slot
        val rejectOutcome = CddaInventoryControls.safeSwapOrStack(slots, 10, ArmorSlot.BACK.slotIndex)
        assertTrue(rejectOutcome is SlotSwapOutcome.Rejected)
        assertEquals(ItemId.WATER_BOTTLE, slots[10].itemId)
        assertTrue(slots[ArmorSlot.BACK.slotIndex].isEmpty)

        // Reject incompatible worn slot -> backpack swap back into worn slot
        val validWear = CddaInventoryControls.safeSwapOrStack(slots, 11, ArmorSlot.BACK.slotIndex)
        assertEquals(SlotSwapOutcome.Swapped, validWear)
        assertEquals(ItemId.SCAVENGER_BACKPACK, slots[ArmorSlot.BACK.slotIndex].itemId)

        val rejectReverse = CddaInventoryControls.safeSwapOrStack(slots, ArmorSlot.BACK.slotIndex, 10)
        assertTrue(rejectReverse is SlotSwapOutcome.Rejected)
        assertEquals(ItemId.SCAVENGER_BACKPACK, slots[ArmorSlot.BACK.slotIndex].itemId)
        assertEquals(ItemId.WATER_BOTTLE, slots[10].itemId)
    }

    @Test
    fun dropQuantitySpawnsUniqueNearbyGroundDropAndReducesEncumbrance() {
        val sim = newCddaSim()
        sim.step(0.05f)
        clearAllSlots(sim)
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.slots[0] = InventorySlot(ItemId.WATER_BOTTLE, 5)
        sim.refreshCddaMovementStats()

        val weightBefore = sim.cddaEncumbrance.carriedWeightGrams
        val volBefore = sim.cddaEncumbrance.carriedVolumeMl

        sim.progressionAndLootSystem.handleDropSlot(0, 2)
        repeat(60) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertEquals(3, sim.slots[0].count)
        assertTrue(sim.cddaEncumbrance.carriedWeightGrams < weightBefore)
        assertTrue(sim.cddaEncumbrance.carriedVolumeMl < volBefore)
        val firstDrops = sim.drops.filter { it.itemId == ItemId.WATER_BOTTLE }
        assertEquals(1, firstDrops.size)
        val firstDrop = firstDrops[0]
        assertTrue("Dropped item must start with negative age grace delay", firstDrop.age < 0f)
        assertEquals(2, firstDrop.count)

        sim.progressionAndLootSystem.handleDropSlot(0, 1)
        repeat(60) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertEquals(2, sim.slots[0].count)
        val allWaterDrops = sim.drops.filter { it.itemId == ItemId.WATER_BOTTLE }
        assertEquals(2, allWaterDrops.size)
        assertNotEquals("Each ground drop must have a unique id", allWaterDrops[0].id, allWaterDrops[1].id)

        val nearby = sim.progressionAndLootSystem.nearbyGroundDropsHud().filter { it.itemId == ItemId.WATER_BOTTLE }
        assertEquals(2, nearby.size)
        assertTrue(nearby.all { it.itemId == ItemId.WATER_BOTTLE })
    }

    @Test
    fun pickupGroundDropAndPickupAllEnforcePocketVolumeAndPartialPickup() {
        val sim = newCddaSim()
        clearAllSlots(sim)
        // Bare body only has 1,000 mL pocket space; each water bottle is 500 mL -> max 2 fit
        val dropA = LootDrop(
            x = sim.playerX + 1.0f,
            y = sim.playerY,
            z = sim.playerZ,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            itemId = ItemId.WATER_BOTTLE,
            count = 4,
            age = 1f,
            id = sim.nextDropId++,
        )
        val dropB = LootDrop(
            x = sim.playerX,
            y = sim.playerY,
            z = sim.playerZ + 1.0f,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            itemId = ItemId.WATER_BOTTLE,
            count = 2,
            age = 1f,
            id = sim.nextDropId++,
        )
        sim.drops.add(dropA)
        sim.drops.add(dropB)

        // Single drop partial pickup takes 2 of 4 and leaves 2 on the ground
        sim.progressionAndLootSystem.handlePickupGroundDrop(dropA.id)
        assertEquals(2, sim.slots.filter { it.itemId == ItemId.WATER_BOTTLE }.sumOf { it.count })
        val remainingA = sim.drops.find { it.id == dropA.id }
        assertEquals(2, remainingA?.count)

        // Equip backpack -> room for all remaining bottles
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.refreshCddaMovementStats()
        sim.progressionAndLootSystem.handlePickupAllGroundDrops()
        assertEquals(6, sim.slots.filter { it.itemId == ItemId.WATER_BOTTLE }.sumOf { it.count })
        assertTrue(sim.drops.isEmpty())
    }

    @Test
    fun pistolUnloadReloadRoundTripAndConsumesMagBeforeLooseAmmo() {
        val sim = newCddaSim()
        clearAllSlots(sim)
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 10)
        sim.slots[1] = InventorySlot(ItemId.AMMO_9MM, 8)
        sim.selectedHotbarIndex = 0
        sim.refreshCddaMovementStats()

        // Firing consumes loaded magazine round first, leaving loose pack ammo intact
        val fired = sim.scavengerItemsHandler.tryFireGun(
            ItemId.PISTOL,
            sim.playerX,
            sim.playerY + 1.5f,
            sim.playerZ,
            0f,
            0f,
            1f,
        )
        assertTrue(fired)
        assertEquals(9, sim.slots[0].durability)
        assertEquals(8, sim.slots[1].count)

        // Unload moves remaining 9 rounds back into loose pack ammo
        sim.progressionAndLootSystem.handleUnloadSlot(0)
        assertEquals(0, sim.slots[0].durability)
        assertEquals(17, sim.slots.filter { it.itemId == ItemId.AMMO_9MM }.sumOf { it.count })

        // Reload fills up to 15 rounds into the magazine, leaving 2 loose
        sim.progressionAndLootSystem.handleReloadSlot(0)
        assertEquals(15, sim.slots[0].durability)
        assertEquals(2, sim.slots.filter { it.itemId == ItemId.AMMO_9MM }.sumOf { it.count })
    }

    @Test
    fun flashlightUnloadBlocksPowerOnReloadRestoresAndOverflowDropsToGround() {
        val sim = newCddaSim()
        clearAllSlots(sim)
        // Starter flashlight spawns with 100 charge (1 battery) in new worlds
        val starterSim = newCddaSim()
        val flashlightIdx = starterSim.slots.indexOfFirst { it.itemId == ItemId.FLASHLIGHT }
        assertTrue("Starter loadout should include a flashlight", flashlightIdx >= 0)
        assertEquals(100, starterSim.slots[flashlightIdx].durability)

        // Test on bare-body sim stuffed to full volume so unloaded battery overflows to ground
        sim.slots[0] = InventorySlot(ItemId.FLASHLIGHT, 1, durability = 100)
        sim.slots[1] = InventorySlot(ItemId.WATER_BOTTLE, 2) // fills 1,000 mL bare-body volume
        sim.selectedHotbarIndex = 0
        sim.refreshCddaMovementStats()

        sim.progressionAndLootSystem.handleUnloadSlot(0)
        assertEquals(0, sim.slots[0].durability)
        assertEquals(1, sim.drops.count { it.itemId == ItemId.BATTERY })

        // With no battery loaded, turning flashlight ON must be blocked in TIME_FREEZE_DEBUG
        sim.flashlightOn = false
        sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.FLASHLIGHT)
        assertFalse("Flashlight with no battery should not turn on", sim.flashlightOn)

        // Reload battery from pack and confirm toggle works again
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.slots[2] = InventorySlot(ItemId.BATTERY, 1)
        sim.refreshCddaMovementStats()
        sim.progressionAndLootSystem.handleReloadSlot(0)
        assertEquals(100, sim.slots[0].durability)
        sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.FLASHLIGHT)
        assertTrue("Reloaded flashlight should turn on", sim.flashlightOn)
    }

    @Test
    fun cddaDisablesAllGroundAndContainerAutopickupWhileKeepingClassicAndForgivingAutopickup() {
        val sim = newCddaSim()
        clearAllSlots(sim)

        // Ensure solid ground beneath player so drops settle cleanly
        val px = kotlin.math.floor(sim.playerX).toInt()
        val py = kotlin.math.floor(sim.playerY).toInt()
        val pz = kotlin.math.floor(sim.playerZ).toInt()
        for (dx in -1..1) for (dz in -1..1) {
            sim.world.setBlock(px + dx, py - 1, pz + dz, BlockId.ASPHALT)
        }

        // 1) Spawn a drop directly beside/on the player and advance 55s (>45s old auto-collect threshold)
        //    -> MUST NOT magnet-pull, walk-over autopickup, or despawn into pack
        val nearDrop = LootDrop(
            x = sim.playerX + 0.1f,
            y = sim.playerY + 0.4f,
            z = sim.playerZ,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            itemId = ItemId.WATER_BOTTLE,
            count = 1,
            age = 0.5f,
            id = sim.nextDropId++,
        )
        sim.drops.add(nearDrop)
        repeat(1100) {
            sim.progressionAndLootSystem.updateLootDrops(0.05f)
        }
        assertEquals(0, InventoryOps.countOf(sim.slots, ItemId.WATER_BOTTLE))
        assertEquals(1, sim.drops.count { it.id == nearDrop.id })
        assertEquals(sim.playerX + 0.1f, nearDrop.x, 0.001f)
        assertEquals(1, sim.progressionAndLootSystem.nearbyGroundDropsHud().count { it.id == nearDrop.id })

        // 2) Subsurface ground drop (y = -25) must NOT be deleted/autopicked up by shallow void threshold
        sim.world.setBlock(px, -26, pz, BlockId.ASPHALT)
        val subDrop = LootDrop(
            x = sim.playerX,
            y = -25f,
            z = sim.playerZ,
            vx = 0f,
            vy = 0f,
            vz = 0f,
            itemId = ItemId.BANDAGE,
            count = 2,
            age = 1f,
            id = sim.nextDropId++,
        )
        sim.drops.add(subDrop)
        repeat(10) { sim.progressionAndLootSystem.updateLootDrops(0.1f) }
        assertTrue("Subsurface drop at y=-25 must stay on ground", sim.drops.any { it.id == subDrop.id })
        assertEquals(0, InventoryOps.countOf(sim.slots, ItemId.BANDAGE))

        // 3) Opening an unlocked SUPPLY_CRATE keeps the container intact, populates its inventory, and supports swapping
        val crateX = px + 1
        val crateZ = pz
        val cratePacked = com.example.game.sim.GrowthNode.packCoord(crateX, py, crateZ)
        sim.world.setBlock(crateX, py, crateZ, BlockId.SUPPLY_CRATE)
        sim.unlockedContainers.add(com.example.game.core.ContainerCoord(crateX, py, crateZ))
        val slotSnapshotBeforeCrate = sim.slots.map { it.copy() }
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        sim.worldInteractionSystem.handlePlaceOrUse(ox, oy, oz, dx, dy, dz, RaycastHit(crateX, py, crateZ, -1, 0, 0, 1f))
        assertEquals("Container block must stay intact when opened", BlockId.SUPPLY_CRATE, sim.world.getBlock(crateX, py, crateZ))
        assertEquals("Opening container must focus its inventory drawer", cratePacked, sim.activeChestCoord)
        val crateInv = sim.chestInventories[cratePacked]
        assertTrue("Opened crate must lazily populate loot slots", crateInv != null && crateInv.any { !it.isEmpty })
        assertEquals(
            "Opening crate must not auto-insert items into inventory",
            slotSnapshotBeforeCrate,
            sim.slots.toList(),
        )
        // Swap an item from player inventory into the crate's first occupied slot
        sim.slots[0] = InventorySlot(ItemId.BANDAGE, 3)
        val originalCrateItem = crateInv!![0]
        sim.redstoneAndUtilitySystem.handleChestSwapSlots(chestSlotIndex = 0, packSlotIndex = 0)
        assertEquals(ItemId.BANDAGE, crateInv[0].itemId)
        assertEquals(3, crateInv[0].count)
        assertEquals(originalCrateItem, sim.slots[0])
        // Clear slot 0 so subsequent manual pickup assertions start clean
        sim.slots[0] = InventorySlot()
        sim.activeChestCoord = null

        // 4) Manual pickup from inventory via PickupGroundDrop moves item to pack and advances clock
        val elapsedBefore = sim.worldElapsedSeconds
        sim.commands.queue.add(GameCommand.PickupGroundDrop(nearDrop.id))
        sim.step(0.05f)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.WATER_BOTTLE))
        assertFalse(sim.drops.any { it.id == nearDrop.id })
        assertTrue("Manual pickup should advance CDDA clock", sim.worldElapsedSeconds > elapsedBefore)

        // 5) Non-CDDA mode (FORGIVING) preserves normal magnet walk-over autopickup
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, worldSeed = 77L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        clearAllSlots(sim)
        sim.progressionAndLootSystem.spawnLootDrop(sim.playerX, sim.playerY + 0.8f, sim.playerZ, ItemId.DIAMOND, 2)
        sim.drops[0].age = 0.5f
        sim.progressionAndLootSystem.updateLootDrops(0.05f)
        assertTrue("Non-CDDA mode must keep magnet autopickup", sim.drops.isEmpty())
        assertEquals(2, InventoryOps.countOf(sim.slots, ItemId.DIAMOND))
    }

    @Test
    fun furnitureLootContainers_openIntactWithTailoredLoot() {
        val furnitureIds = listOf(
            BlockId.CDDA_BOOKSHELF to "Bookshelf",
            BlockId.BOOKSHELF to "Bookshelf",
            BlockId.OFFICE_DESK to "Office Desk",
            BlockId.DRESSER_CABINET to "Dresser",
            BlockId.KITCHEN_COUNTER to "Kitchen Counter",
            BlockId.WOODEN_TABLE to "Wooden Table",
        )
        var latestHud: com.example.game.core.HudSnapshot? = null
        val hudSim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = ProceduralAudioEngine().also { it.enabled = false },
            onHudUpdate = { latestHud = it },
            onRequestSave = {},
            onRequestClearSave = {},
        )
        hudSim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 445566L, saveNow = false)
        hudSim.input.inTitleDiorama = false
        hudSim.input.simPaused = false
        clearAllSlots(hudSim)
        val hpx = kotlin.math.floor(hudSim.playerX).toInt()
        val hpy = kotlin.math.floor(hudSim.playerY).toInt()
        val hpz = kotlin.math.floor(hudSim.playerZ).toInt()
        val (ox, oy, oz) = hudSim.getEyePosition()
        val (dx, dy, dz) = hudSim.getLookDirection()
        val bx = hpx + 1
        val bz = hpz
        val packed = com.example.game.sim.GrowthNode.packCoord(bx, hpy, bz)

        for ((blockId, expectedTitle) in furnitureIds) {
            hudSim.chestInventories.remove(packed)
            hudSim.world.setBlock(bx, hpy, bz, blockId)
            hudSim.worldInteractionSystem.handlePlaceOrUse(ox, oy, oz, dx, dy, dz, RaycastHit(bx, hpy, bz, -1, 0, 0, 1f))
            assertEquals("Furniture $expectedTitle must stay intact when opened", blockId, hudSim.world.getBlock(bx, hpy, bz))
            assertEquals("Furniture $expectedTitle must focus chest drawer", packed, hudSim.activeChestCoord)
            assertEquals("Drawer title must match", expectedTitle, latestHud?.activeChest?.title)
            val inv = hudSim.chestInventories[packed]
            assertTrue("Furniture $expectedTitle must lazily populate loot", inv != null && inv.any { !it.isEmpty })
            assertTrue(BlockId.isInteractiveWorldLootContainer(blockId))
            assertTrue(BlockId.storageCapacity(blockId) >= 12)
            hudSim.activeChestCoord = null
        }
    }

    @Test
    fun vicinityPickup_refreshesPublishedHudImmediately() {
        var latestHud: com.example.game.core.HudSnapshot? = null
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = ProceduralAudioEngine().also { it.enabled = false },
            onHudUpdate = { latestHud = it },
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 112233L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        clearAllSlots(sim)

        val dropA = LootDrop(sim.playerX + 0.4f, sim.playerY + 0.2f, sim.playerZ, 0f, 0f, 0f, ItemId.WATER_BOTTLE, 1, 1f, id = sim.nextDropId++)
        val dropB = LootDrop(sim.playerX - 0.4f, sim.playerY + 0.2f, sim.playerZ, 0f, 0f, 0f, ItemId.BANDAGE, 1, 1f, id = sim.nextDropId++)
        sim.drops.add(dropA)
        sim.drops.add(dropB)
        sim.wildHygieneHandler.refreshVicinityNow()
        sim.pushHudSnapshot()
        assertEquals(2, latestHud?.tacticalHud?.vicinityEntries?.count { it.canTake })

        // Single pickup must update published vicinity immediately (no tickRealTimeHud wait)
        sim.progressionAndLootSystem.handlePickupGroundDrop(dropA.id)
        val afterOne = latestHud?.tacticalHud?.vicinityEntries.orEmpty()
        assertFalse("Picked-up item must disappear from vicinity immediately", afterOne.any { it.entityId.toLong() == dropA.id })
        assertTrue("Other item must remain in vicinity", afterOne.any { it.entityId.toLong() == dropB.id })

        // Take-all pickup must clear vicinity immediately
        sim.progressionAndLootSystem.handlePickupAllGroundDrops()
        assertTrue(
            "Take all must clear vicinity list immediately",
            latestHud?.tacticalHud?.vicinityEntries.orEmpty().none { it.canTake },
        )
        assertTrue(latestHud?.nearbyGroundDrops.orEmpty().isEmpty())
    }

    @Test
    fun furnitureUsesOpaqueDepthPassWhileWindowsStayTranslucent() {
        val opaqueFurniture = listOf(
            BlockId.WOODEN_CHAIR,
            BlockId.SOFA_COUCH,
            BlockId.BED_FRAME,
            BlockId.KITCHEN_COUNTER,
            BlockId.DRESSER_CABINET,
            BlockId.BATHTUB,
            BlockId.OFFICE_DESK,
            BlockId.CEILING_LAMP,
            BlockId.POWERED_WORKLIGHT,
            BlockId.WINDOW_CURTAIN_CLOSED,
        )
        for (id in opaqueFurniture) {
            val def = com.example.game.core.BlockRegistry.get(id, WorldMode.TIME_FREEZE_DEBUG)
            assertFalse(
                "Furniture ${def.name} must render in opaque depth-writing pass so windows cannot draw through it",
                com.example.game.render.VoxelMesher.usesTranslucentPass(def),
            )
        }
        val translucentBlocks = listOf(
            BlockId.CRACKED_GLASS,
            BlockId.VOID_GLASS,
            BlockId.SOLAR_GLASS,
            BlockId.WATER,
            BlockId.CHAINLINK_FENCE,
            BlockId.RAIN_PUDDLE,
            BlockId.LADDER,
        )
        for (id in translucentBlocks) {
            val def = com.example.game.core.BlockRegistry.get(id, WorldMode.TIME_FREEZE_DEBUG)
            assertTrue(
                "Translucent/cutout block ${def.name} must remain in translucent pass",
                com.example.game.render.VoxelMesher.usesTranslucentPass(def),
            )
        }
    }
}
