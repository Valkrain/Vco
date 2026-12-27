package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.CddaBlockDestructionRules
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.CddaLootTables
import com.example.game.core.CommandBus
import com.example.game.core.DestructionTier
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PlayerSkills
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.random.Random

class CddaBlockDestructionOverhaulTest {

    private fun newSim(mode: WorldMode, seed: Long = 4040L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState().apply {
                simPaused = false
                inTitleDiorama = false
                inPauseMenu = false
            },
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(mode, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.inPauseMenu = false
        sim.step(0.05f)
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.corpses.clear()
        sim.drops.clear()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.selectedHotbarIndex = 0
        if (mode == WorldMode.TIME_FREEZE_DEBUG) {
            sim.refreshCddaMovementStats()
        }
        return sim
    }

    private fun buildFlatArena(sim: GameSimulation): Triple<Int, Int, Int> {
        val cx = floor(sim.world.spawnX).toInt()
        val cy = floor(sim.world.spawnY).toInt() + 4
        val cz = floor(sim.world.spawnZ).toInt()
        for (x in (cx - 7)..(cx + 7)) {
            for (z in (cz - 7)..(cz + 7)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 6)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
        sim.playerX = cx + 0.5f
        sim.playerY = cy + 1.0f
        sim.playerZ = cz + 0.5f
        sim.yaw = 0f
        sim.pitch = 0f
        sim.velX = 0f
        sim.velY = 0f
        sim.velZ = 0f
        sim.onGround = true
        return Triple(cx, cy, cz)
    }

    @Test
    fun classicModeBlockBreakingRemainsFastAndUntouched() {
        val sim = newSim(WorldMode.CLASSIC)
        val (cx, cy, cz) = buildFlatArena(sim)
        val bx = cx
        val by = cy + 2
        val bz = cz - 2
        sim.world.setBlock(bx, by, bz, BlockId.OAK_PLANKS)
        sim.slots[0] = InventorySlot(ItemId.IRON_AXE, 1)
        sim.selectedHotbarIndex = 0
        sim.yaw = 0f
        sim.pitch = 0f

        sim.input.isMining = true
        repeat(40) {
            if (sim.world.getBlock(bx, by, bz) == BlockId.AIR) return@repeat
            sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        }
        assertEquals("Classic mode oak planks should still break within ~2s", BlockId.AIR, sim.world.getBlock(bx, by, bz))
        assertEquals("Classic mode must not populate Cataclysm breaking status text", "", sim.breakingStatusText)
    }

    @Test
    fun fiveTierExtremeRealismDurationsAndToolModifiersScaleProperly() {
        val fragile = CddaBlockDestructionRules.profileFor(BlockId.CRACKED_GLASS)
        val light = CddaBlockDestructionRules.profileFor(BlockId.DRYWALL)
        val heavy = CddaBlockDestructionRules.profileFor(BlockId.METAL_LOCKER)
        val masonry = CddaBlockDestructionRules.profileFor(BlockId.URBAN_BRICK)
        val fortified = CddaBlockDestructionRules.profileFor(BlockId.BUNKER_DOOR)

        assertEquals(DestructionTier.TIER_0_FRAGILE, fragile.tier)
        assertEquals(DestructionTier.TIER_1_LIGHT, light.tier)
        assertEquals(DestructionTier.TIER_2_HEAVY, heavy.tier)
        assertEquals(DestructionTier.TIER_3_MASONRY, masonry.tier)
        assertEquals(DestructionTier.TIER_4_FORTIFIED, fortified.tier)

        assertTrue("Fragile base ${fragile.baseSeconds}s should be 2..8s", fragile.baseSeconds in 2f..8f)
        assertTrue("Light base ${light.baseSeconds}s should be 22..35s", light.baseSeconds in 22f..35f)
        assertTrue("Heavy base ${heavy.baseSeconds}s should be 45..75s", heavy.baseSeconds in 45f..75f)
        assertTrue("Masonry base ${masonry.baseSeconds}s should be 85..130s", masonry.baseSeconds in 85f..130f)
        assertTrue("Fortified base ${fortified.baseSeconds}s should be 140..190s", fortified.baseSeconds in 140f..190f)

        // Specialized breaching tools speed up destruction vs standard tools; primitive tools are slower (1.25x)
        val skills = PlayerSkills()
        val brickCrowbar = CddaBlockDestructionRules.bruteForceSeconds(BlockId.URBAN_BRICK, ItemId.CROWBAR, skills, 100)
        val brickReinforced = CddaBlockDestructionRules.bruteForceSeconds(BlockId.URBAN_BRICK, ItemId.REINFORCED_CROWBAR, skills, 100)
        val brickPrimitive = CddaBlockDestructionRules.bruteForceSeconds(BlockId.URBAN_BRICK, ItemId.STONE_HAMMER, skills, 100)
        assertTrue("Reinforced crowbar ($brickReinforced) must be faster than crowbar ($brickCrowbar)", brickReinforced < brickCrowbar)
        assertTrue("Crowbar ($brickCrowbar) must be faster than primitive tool ($brickPrimitive)", brickCrowbar < brickPrimitive)

        val steelCrowbar = CddaBlockDestructionRules.bruteForceSeconds(BlockId.BUNKER_DOOR, ItemId.CROWBAR, skills, 100)
        val steelTorch = CddaBlockDestructionRules.bruteForceSeconds(BlockId.BUNKER_DOOR, ItemId.WELDING_TORCH, skills, 100)
        assertTrue("Welding torch ($steelTorch) must breach fortified steel faster than crowbar ($steelCrowbar)", steelTorch < steelCrowbar)

        val woodCrowbar = CddaBlockDestructionRules.bruteForceSeconds(BlockId.BARN_PLANK, ItemId.CROWBAR, skills, 100)
        val woodAxe = CddaBlockDestructionRules.bruteForceSeconds(BlockId.BARN_PLANK, ItemId.SCRAP_AXE, skills, 100)
        assertTrue("Scrap axe ($woodAxe) must chop timber faster than crowbar ($woodCrowbar)", woodAxe < woodCrowbar)
    }

    @Test
    fun strictInvariantDeconstructAlwaysNoticeableAndAlwaysFasterThanBruteForceAcrossAllTargets() {
        val skills = PlayerSkills()
        val allBreachTools = listOf(
            ItemId.WELDING_TORCH,
            ItemId.REINFORCED_CROWBAR,
            ItemId.SCRAP_AXE,
            ItemId.SCRAP_SHOVEL,
            ItemId.CROWBAR,
            ItemId.WRENCH,
        )

        val allBlocks = CddaFurnitureCatalog.BLUEPRINTS.map { it.blockId } +
            CddaBlockDestructionRules.WORLD_DECONSTRUCT_SPECS.map { it.blockId }
        assertTrue("Expected >= 50 unified deconstructible targets, got ${allBlocks.size}", allBlocks.size >= 50)
        assertEquals("World deconstruct block IDs must be unique", CddaBlockDestructionRules.WORLD_DECONSTRUCT_SPECS.size, CddaBlockDestructionRules.WORLD_DECONSTRUCT_SPECS.map { it.blockId }.toSet().size)

        for (blockId in allBlocks) {
            val target = CddaBlockDestructionRules.unifiedDeconstructTargetFor(blockId)
            assertNotNull("Missing unified target for block $blockId", target)
            val deconSec = CddaBlockDestructionRules.resolvedDeconstructSeconds(target!!, skills, 100)
            assertTrue("${target.name} deconstruct duration ($deconSec) must be noticeable (>= 2.0s)", deconSec >= 2.0f)

            val bestBrute = allBreachTools.minOf { tool ->
                CddaBlockDestructionRules.bruteForceSeconds(blockId, tool, skills, 100)
            }
            val primitiveBrute = CddaBlockDestructionRules.bruteForceSeconds(blockId, ItemId.STONE_HAMMER, skills, 100)
            assertTrue(
                "${target.name}: decon ($deconSec) must be strictly faster than best-tool brute force ($bestBrute)",
                deconSec < bestBrute,
            )
            assertTrue(
                "${target.name}: best-tool brute force ($bestBrute) must be strictly faster than primitive brute force ($primitiveBrute)",
                bestBrute < primitiveBrute,
            )
        }

        // Natural terrain / wild flora excluded from world deconstruction
        assertNull(CddaBlockDestructionRules.unifiedDeconstructTargetFor(BlockId.DEAD_TURF))
        assertNull(CddaBlockDestructionRules.unifiedDeconstructTargetFor(BlockId.FORAGE_BUSH_FULL))
        assertNull(CddaBlockDestructionRules.unifiedDeconstructTargetFor(BlockId.RUBBLE_PILE))
    }

    @Test
    fun bruteForceBashingInflictsHeavyPeriodicToolWearAndYieldsDegradedRubbleDrops() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val (cx, cy, cz) = buildFlatArena(sim)
        val bx = cx
        val by = cy + 2
        val bz = cz - 2

        // Smash a Drywall Partition (Tier 1, ~28s with Crowbar, periodic wear every 9s + 1 finish tick = >= 4 wear ticks)
        sim.world.setBlock(bx, by, bz, BlockId.DRYWALL)
        val initialDurability = 100
        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1, durability = initialDurability)
        sim.selectedHotbarIndex = 0
        sim.yaw = 0f
        sim.pitch = 0f

        sim.input.isMining = true
        var sawStatus = false
        var sawDismantleHint = false
        var steps = 0
        while (sim.world.getBlock(bx, by, bz) == BlockId.DRYWALL && steps < 900) {
            sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
            if (sim.breakingStatusText.contains("Heavy Wear")) sawStatus = true
            if (sim.breakingHintText.contains("Dismantle")) sawDismantleHint = true
            steps++
        }
        sim.input.isMining = false

        assertEquals("Drywall should break after sustained bashing", BlockId.AIR, sim.world.getBlock(bx, by, bz))
        assertTrue("Expected Cataclysm breaking status text with heavy wear indicator", sawStatus)
        assertTrue("Expected Cataclysm dismantle hint during brute-force bashing", sawDismantleHint)
        assertTrue("Drywall bashing should take noticeable realistic time (> 15s = 300 steps), took $steps steps", steps > 300)

        val remainingDurability = sim.slots[0].durability
        val wearLost = initialDurability - remainingDurability
        assertTrue("Expected heavy multi-tick durability wear (>= 3 ticks), lost only $wearLost", wearLost >= 3)

        // Check rubble-focused salvage drops from smashed masonry/metal/electronics
        val rng = Random(42)
        val rubbleItemId = BlockId.RUBBLE.toInt() and 0xFF
        val brickSmash = CddaBlockDestructionRules.smashedSalvageDropsFor(BlockId.URBAN_BRICK, rng)
        assertTrue("Smashed brick must yield rubble", brickSmash.any { it.itemId == rubbleItemId })
        val lockerSmash = CddaBlockDestructionRules.smashedSalvageDropsFor(BlockId.METAL_LOCKER, rng)
        assertTrue("Smashed metal locker yields scrap metal", lockerSmash.any { it.itemId == ItemId.SCRAP_METAL })
        assertFalse("Smashed metal locker must not yield intact steel hardware", lockerSmash.any { it.itemId == ItemId.STEEL_HARDWARE })
        val terminalSmash = CddaBlockDestructionRules.smashedSalvageDropsFor(BlockId.COMPUTER_TERMINAL, rng)
        assertTrue("Smashed computer terminal yields broken electronics", terminalSmash.any { it.itemId == ItemId.BROKEN_ELECTRONICS })
    }

    @Test
    fun timedDeconstructionOfWorldStructuresAppliesLightWearRecoversIntactMaterialsAndRespectsLocks() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val (cx, cy, cz) = buildFlatArena(sim)
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.refreshCddaMovementStats()

        // 1. World Urban Brick Wall timed deconstruction (needs HAMMERING -> CROWBAR)
        val wx = cx + 2
        val wy = cy + 1
        val wz = cz
        sim.world.setBlock(wx, wy, wz, BlockId.URBAN_BRICK)
        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1, durability = 100)
        sim.selectedHotbarIndex = 0

        assertTrue("Urban brick wall must support timed deconstruction", sim.furnitureSystem.startDeconstructFurniture(wx, wy, wz))
        assertEquals(TimedActionKind.DECONSTRUCT_FURNITURE, sim.activeCraft?.actionKind)
        val expectedDuration = sim.activeCraft!!.duration
        assertTrue("Urban brick deconstruction should be noticeable (~10-16s), got $expectedDuration", expectedDuration in 9.5f..16.5f)

        repeat(400) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertNull(sim.activeCraft)
        assertEquals(BlockId.AIR, sim.world.getBlock(wx, wy, wz))
        assertEquals("Timed deconstruction should only apply 1-tick light tool wear", 99, sim.slots[0].durability)

        // 2. World Computer Terminal timed deconstruction (needs SCREWING -> SCREWDRIVER) yields intact electronics
        sim.drops.clear()
        val tx = cx - 2
        sim.world.setBlock(tx, wy, wz, BlockId.COMPUTER_TERMINAL)
        sim.unlockedContainers.add(com.example.game.core.ContainerCoord(tx, wy, wz))
        // Without screwdriver -> blocked!
        assertFalse("Computer terminal deconstruct requires screwing tool", sim.furnitureSystem.startDeconstructFurniture(tx, wy, wz))
        sim.slots[1] = InventorySlot(ItemId.SCREWDRIVER, 1, durability = 50)
        assertTrue(sim.furnitureSystem.startDeconstructFurniture(tx, wy, wz))
        repeat(400) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertEquals(BlockId.AIR, sim.world.getBlock(tx, wy, wz))
        assertEquals("Screwdriver should take only 1-tick wear", 49, sim.slots[1].durability)
        val recoveredAnyElectronics = InventoryOps.countOf(sim.slots, ItemId.COPPER_WIRE) +
            InventoryOps.countOf(sim.slots, ItemId.CIRCUIT_BOARD) +
            sim.drops.filter {
                it.itemId == ItemId.COPPER_WIRE || it.itemId == ItemId.CIRCUIT_BOARD
            }.sumOf { it.count }
        assertTrue("Deconstructing computer terminal should yield intact electronic components", recoveredAnyElectronics > 0)

        // 3. Locked Security Safe refuses deconstruction until unlocked
        val sx = cx
        val sz = cz + 2
        val safeCoord = com.example.game.core.ContainerCoord(sx, wy, sz)
        sim.world.setBlock(sx, wy, sz, BlockId.SECURITY_SAFE)
        sim.unlockedContainers.remove(safeCoord)
        sim.slots[2] = InventorySlot(ItemId.WELDING_TORCH, 1, durability = 100)
        assertFalse("Locked Security Safe must refuse timed deconstruction", sim.furnitureSystem.startDeconstructFurniture(sx, wy, sz))
        assertEquals(BlockId.SECURITY_SAFE, sim.world.getBlock(sx, wy, sz))

        // Unlocking allows timed deconstruction
        sim.unlockedContainers.add(safeCoord)
        assertTrue("Unlocked Security Safe should allow timed deconstruction with heavy breaching tool", sim.furnitureSystem.startDeconstructFurniture(sx, wy, sz))
        assertEquals(TimedActionKind.DECONSTRUCT_FURNITURE, sim.activeCraft?.actionKind)
    }
}
