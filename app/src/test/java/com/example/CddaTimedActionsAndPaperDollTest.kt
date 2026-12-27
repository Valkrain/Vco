package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.CddaTimedInventoryActions
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class CddaTimedActionsAndPaperDollTest {
    private fun newCddaSim(seed: Long = 1337L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val input = InputState().apply {
            simPaused = false
            inTitleDiorama = false
            inPauseMenu = false
        }
        val commands = CommandBus()
        val sim = GameSimulation(
            input = input,
            commands = commands,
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
        // Clear any stray spawned zombies so tests control exact zombie positions
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.corpses.clear()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.selectedHotbarIndex = 0
        sim.rng = kotlin.random.Random(seed)
        sim.refreshCddaMovementStats()
        return sim
    }

    private fun spawnChasingZombie(sim: GameSimulation, distX: Float = 8.0f): ZombieEntityState {
        val z = ZombieEntityState(
            id = 9001,
            variant = ZombieVariant.RUNNER,
            x = sim.playerX + distX,
            y = sim.playerY,
            z = sim.playerZ,
            hp = 20f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            investigateTimer = 10f,
        )
        sim.zombieAndStealthSystem.zombies.add(z)
        return z
    }

    @Test
    fun hotbarSwitchTakesTimeScalesWithBulkMovesZombiesAndSupportsCancel() {
        val sim = newCddaSim()
        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1)
        sim.slots[1] = InventorySlot(ItemId.BANDAGE, 2)
        sim.slots[2] = InventorySlot(ItemId.RIFLE, 1)
        sim.refreshCddaMovementStats()

        // Selecting already-held slot 0 is instant
        sim.commands.post(GameCommand.SelectHotbar(0))
        sim.step(0.05f)
        assertNull("Selecting already-held hotbar item must be instant", sim.activeCraft)
        assertEquals(0, sim.selectedHotbarIndex)

        // Compare bulk timing: Rifle > Bandage
        val lightDur = CddaTimedInventoryActions.switchHotbarDuration(0, 1, sim.slots[0], sim.slots[1], sim.cddaSpeed)
        val heavyDur = CddaTimedInventoryActions.switchHotbarDuration(0, 2, sim.slots[0], sim.slots[2], sim.cddaSpeed)
        assertTrue("Switching to bulky Rifle ($heavyDur s) must take longer than light Bandage ($lightDur s)", heavyDur > lightDur)

        // Spawn a nearby chasing zombie and start switching to Rifle (slot 2)
        val z = spawnChasingZombie(sim, distX = 7.5f)
        val startDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        val startClock = sim.worldElapsedSeconds

        sim.commands.post(GameCommand.SelectHotbar(2))
        sim.step(0.05f)
        assertNotNull("Switching to unheld hotbar item must start a timed action", sim.activeCraft)
        assertEquals(TimedActionKind.SWITCH_HOTBAR, sim.activeCraft?.actionKind)
        assertEquals("Held slot must not flip before timer finishes", 0, sim.selectedHotbarIndex)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)

        // Advance partway and verify zombie is moving closer while switching
        repeat(6) { sim.step(0.08f) }
        val midDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        assertTrue("World must move and zombie must close distance while switching items (start=$startDist, mid=$midDist)", midDist < startDist - 0.3)
        assertTrue("CDDA clock must advance while switching items", sim.worldElapsedSeconds > startClock + 0.35)

        // Cancel mid-switch -> stays on slot 0
        sim.commands.post(GameCommand.CancelCraft)
        sim.step(0.05f)
        assertNull(sim.activeCraft)
        assertEquals("Cancelling switch must keep original held item", 0, sim.selectedHotbarIndex)

        // Now complete a switch to slot 1
        sim.commands.post(GameCommand.SelectHotbar(1))
        repeat(40) { if (sim.activeCraft != null || sim.selectedHotbarIndex != 1) sim.step(0.08f) }
        assertNull(sim.activeCraft)
        assertEquals("Completed hotbar switch must select target slot", 1, sim.selectedHotbarIndex)
    }

    @Test
    fun distinctTimingsAndLiveWorldMovementDuringPaperDollActionsEvenWithDrawerOpen() {
        val sim = newCddaSim()
        sim.slots[0] = InventorySlot(ItemId.SHOTGUN, 1)
        sim.slots[9] = InventorySlot(ItemId.PADDED_VEST, 1)
        sim.slots[10] = InventorySlot(ItemId.LEATHER_CHEST, 1)
        sim.refreshCddaMovementStats()

        // Verify distinct ordering of durations: Drop < Stow < Unequip Chest < Wear Chest < Change Worn Chest
        val dropDur = CddaTimedInventoryActions.dropItemDuration(0, 0, ItemId.SHOTGUN, 1, sim.cddaSpeed)
        val stowDur = CddaTimedInventoryActions.stowToPackDuration(ItemId.SHOTGUN, 1, sim.cddaSpeed)
        val unequipDur = CddaTimedInventoryActions.unequipRemoveDuration(ItemId.PADDED_VEST, ArmorSlot.CHEST, sim.cddaSpeed)
        val wearDur = CddaTimedInventoryActions.equipWearDuration(ItemId.PADDED_VEST, ArmorSlot.CHEST, InventorySlot(), sim.cddaSpeed)
        val changeDur = CddaTimedInventoryActions.equipWearDuration(
            ItemId.LEATHER_CHEST,
            ArmorSlot.CHEST,
            InventorySlot(ItemId.PADDED_VEST, 1),
            sim.cddaSpeed,
        )
        assertTrue("Drop ($dropDur) < Stow ($stowDur)", dropDur < stowDur)
        assertTrue("Stow ($stowDur) < Unequip Chest ($unequipDur)", stowDur < unequipDur)
        assertTrue("Unequip Chest ($unequipDur) < Wear Chest ($wearDur)", unequipDur < wearDur)
        assertTrue("Wear Chest ($wearDur) < Change Worn Chest ($changeDur)", wearDur < changeDur)

        // Simulate Pack / Paper Doll drawer open (simPaused = true, inPauseMenu = false)
        sim.input.simPaused = true
        sim.input.inPauseMenu = false
        val z = spawnChasingZombie(sim, distX = 28.0f)

        // Browsing with no active action keeps zombies frozen
        val browsingStartDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        repeat(5) { sim.step(0.1f) }
        val browsingEndDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        assertEquals("Zombies must stay frozen while merely browsing Pack drawer", browsingStartDist, browsingEndDist, 1e-3)

        // 1. Stow held Shotgun into pack -> timed STOW_TO_PACK + zombies move live!
        sim.commands.post(GameCommand.StowHeldItem)
        sim.step(0.05f)
        assertEquals(TimedActionKind.STOW_TO_PACK, sim.activeCraft?.actionKind)
        assertEquals("Item must stay in hand until stow finishes", ItemId.SHOTGUN, sim.slots[0].itemId)
        repeat(35) { if (sim.activeCraft != null) sim.step(0.08f) }
        assertTrue("Held hand slot should be empty after stow completes", sim.slots[0].isEmpty)
        assertTrue("Shotgun should be stored in pack (9..35)", (9..35).any { sim.slots[it].itemId == ItemId.SHOTGUN })
        val distAfterStow = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        assertTrue("Zombie must move closer while stowing inside Pack drawer (before=$browsingEndDist, after=$distAfterStow)", distAfterStow < browsingEndDist - 0.3)

        // 2. Equip Padded Vest via Paper Doll -> timed EQUIP_WEAR
        sim.commands.post(GameCommand.EquipOrUseSlot(9))
        sim.step(0.05f)
        assertEquals(TimedActionKind.EQUIP_WEAR, sim.activeCraft?.actionKind)
        assertTrue("Chest slot must remain empty until wear finishes", sim.slots[ArmorSlot.CHEST.slotIndex].isEmpty)
        repeat(100) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertEquals(ItemId.PADDED_VEST, sim.slots[ArmorSlot.CHEST.slotIndex].itemId)

        // 3. Swap/Change Chest Armor (slot 10 -> CHEST) -> timed SWAP_CHANGE
        sim.commands.post(GameCommand.SwapSlots(10, ArmorSlot.CHEST.slotIndex))
        sim.step(0.05f)
        assertEquals(TimedActionKind.SWAP_CHANGE, sim.activeCraft?.actionKind)
        repeat(120) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertEquals(ItemId.LEATHER_CHEST, sim.slots[ArmorSlot.CHEST.slotIndex].itemId)
        assertEquals(ItemId.PADDED_VEST, sim.slots[10].itemId)

        // 4. Pause menu (inPauseMenu = true) MUST freeze active actions & zombies
        sim.commands.post(GameCommand.UnequipSlot(ArmorSlot.CHEST.slotIndex))
        sim.step(0.05f)
        assertEquals(TimedActionKind.UNEQUIP_REMOVE, sim.activeCraft?.actionKind)
        val pausedDistBefore = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        sim.input.inPauseMenu = true
        repeat(6) { sim.step(0.05f) }
        val pausedDistAfter = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        assertEquals("Pause menu must freeze zombies even mid-action", pausedDistBefore, pausedDistAfter, 1e-3)
        assertNotNull("Pause menu must not finish action while paused", sim.activeCraft)

        // Unpause -> finishes unequip
        sim.input.inPauseMenu = false
        repeat(100) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertTrue("Chest slot should be empty after unequip finishes", sim.slots[ArmorSlot.CHEST.slotIndex].isEmpty)
    }

    @Test
    fun pulpingCorpseTakesTimeMovesWorldAndCancelsWhenWalkingAway() {
        val sim = newCddaSim()
        val corpse = ZombieCorpseState(
            id = 501,
            variant = ZombieVariant.SHAMBLER,
            x = sim.playerX + 1.0f,
            y = sim.playerY,
            z = sim.playerZ,
            reviveTimerSeconds = 180f,
            isPulped = false,
        )
        sim.zombieAndStealthSystem.corpses.add(corpse)
        val z = spawnChasingZombie(sim, distX = 8.5f)
        val startDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())

        // Trigger timed pulp via GameCommand
        sim.commands.post(GameCommand.PulpNearbyCorpse)
        sim.step(0.05f)
        assertNotNull("Pulping corpse must start a timed action", sim.activeCraft)
        assertEquals(TimedActionKind.PULP_CORPSE, sim.activeCraft?.actionKind)
        assertFalse("Corpse must not be pulped instantaneously", corpse.isPulped)
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)

        // Step partway -> zombie moves closer while pulping
        repeat(10) { sim.step(0.08f) }
        val midDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        assertTrue("Nearby zombie must move closer while player pulps corpse (start=$startDist, mid=$midDist)", midDist < startDist - 0.5)
        assertFalse("Corpse must still be unpulped midway", corpse.isPulped)

        // Complete pulping
        repeat(50) { if (sim.activeCraft != null) sim.step(0.08f) }
        assertNull(sim.activeCraft)
        assertTrue("Corpse must be pulped once timed action finishes", corpse.isPulped)

        // Second corpse: walking away >3.5m mid-pulp cancels the action cleanly
        val corpse2 = ZombieCorpseState(
            id = 502,
            variant = ZombieVariant.BRUTE,
            x = sim.playerX + 1.0f,
            y = sim.playerY,
            z = sim.playerZ,
            reviveTimerSeconds = 180f,
            isPulped = false,
        )
        sim.zombieAndStealthSystem.corpses.add(corpse2)
        sim.commands.post(GameCommand.PulpNearbyCorpse)
        sim.step(0.05f)
        assertEquals(TimedActionKind.PULP_CORPSE, sim.activeCraft?.actionKind)

        // Move player 5m away from corpse2
        sim.playerX += 5.0f
        sim.step(0.05f)
        assertNull("Moving away from corpse must cancel pulping", sim.activeCraft)
        assertFalse("Cancelled pulping must leave corpse unpulped", corpse2.isPulped)
    }
}
