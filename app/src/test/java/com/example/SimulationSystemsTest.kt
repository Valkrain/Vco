package com.example

import com.example.game.audio.AudioVoicePool
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BossProgressRecord
import com.example.game.core.CommandBus
import com.example.game.core.ContextActionKind
import com.example.game.core.FireTimerSave
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.sim.BlockMechanics
import com.example.game.sim.EndCrystalState
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * Focused per-system JVM unit tests directly verifying each subsystem extracted from GameSimulation.
 */
class SimulationSystemsTest {

    private fun newSim(
        onHud: (HudSnapshot) -> Unit = {},
        onSave: (SaveSnapshot) -> Unit = {},
    ): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = onHud,
            onRequestSave = onSave,
            onRequestClearSave = {},
        )
    }

    // --- 1. BlockMechanics ---

    @Test
    fun blockMechanicsHarvestGravityAndFluidReaction() {
        val rng = Random(42)
        val noPickOutcome = BlockMechanics.resolveBlockHarvest(
            BlockId.DIAMOND_ORE, ToolType.PICKAXE, ToolTier.STONE, ToolEnchant.NONE, rng,
        )
        assertNotNull(noPickOutcome.missingToolHint)
        assertEquals(0, noPickOutcome.drops.size)

        val silkOutcome = BlockMechanics.resolveBlockHarvest(
            BlockId.GRASS, ToolType.SHOVEL, ToolTier.IRON, ToolEnchant.SILK_TOUCH, rng,
        )
        assertNull(silkOutcome.missingToolHint)
        assertEquals(listOf(BlockId.GRASS.toInt() to 1), silkOutcome.drops)

        val world = WorldGrid()
        world.setBlock(2, 0, 2, BlockId.STONE)
        world.setBlock(2, 3, 2, BlockId.SAND)
        val landedY = BlockMechanics.applyGravityAt(world, 2, 3, 2)
        assertEquals(1, landedY)
        assertEquals(BlockId.AIR, world.getBlock(2, 3, 2))
        assertEquals(BlockId.SAND, world.getBlock(2, 1, 2))

        world.setBlock(4, 1, 4, BlockId.LAVA)
        val reactions = BlockMechanics.applyFluidReaction(world, 5, 1, 4, BlockId.WATER)
        assertEquals(1, reactions)
        assertEquals(BlockId.COBBLESTONE, world.getBlock(4, 1, 4))
    }

    // --- 2. PlayerPhysicsSystem ---

    @Test
    fun playerPhysicsHeadroomWaterExtinguishArmorMitigationAndRegen() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)

        // Headroom check: block at y=2 above player feet at y=1 blocks standing up
        sim.world.setBlock(0, 2, 0, BlockId.STONE)
        assertFalse(sim.physicsSystem.canStandUp(0.5f, 1.0f, 0.5f))
        sim.world.setBlock(0, 2, 0, BlockId.AIR)
        assertTrue(sim.physicsSystem.canStandUp(0.5f, 1.0f, 0.5f))

        // Stepping into water extinguishes active Burn
        sim.world.setBlock(0, 1, 0, BlockId.WATER)
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        sim.burnTimer = 5.0f
        sim.physicsSystem.updatePlayerPhysics(0.05f)
        assertEquals(0f, sim.burnTimer, 0.001f)
        sim.world.setBlock(0, 1, 0, BlockId.AIR)

        // Armor mitigates incoming damage
        sim.health = 20f
        sim.invulnTimer = 0f
        sim.physicsSystem.damagePlayer(10f)
        val unarmoredDamage = 20f - sim.health

        sim.health = 20f
        sim.invulnTimer = 0f
        sim.slots[36] = InventorySlot(ItemId.DIAMOND_HELMET, 1)
        sim.slots[37] = InventorySlot(ItemId.DIAMOND_CHEST, 1)
        sim.physicsSystem.damagePlayer(10f)
        val armoredDamage = 20f - sim.health
        assertTrue("Expected armor to reduce damage ($armoredDamage < $unarmoredDamage)", armoredDamage < unarmoredDamage)

        // Hunger regeneration restores health after 5.5s when hunger >= 14
        sim.health = 16f
        sim.hunger = 18f
        sim.physicsSystem.updateHungerRegen(5.6f)
        assertEquals(17f, sim.health, 0.01f)
        assertTrue(sim.hunger < 18f)
    }

    // --- 3. WaterFlowSystem ---

    @Test
    fun waterFlowSystemExpandsInWavesAndRecedesWhenSourceRemoved() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        for (x in -2..2) for (z in -2..2) {
            sim.world.setBlock(x, 0, z, BlockId.STONE)
            sim.world.setBlock(x, 1, z, BlockId.AIR)
        }
        sim.world.setBlock(0, 1, 0, BlockId.WATER)
        sim.waterFlowSystem.registerWaterSource(0, 1, 0)
        assertTrue(sim.waterSources.contains(GrowthNode.packCoord(0, 1, 0)))

        // Advance wave timer
        sim.waterFlowSystem.updateWaterFlow(GameSimulation.WATER_SPREAD_INTERVAL + 0.05f)
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 1, 0))
        assertTrue(sim.flowingWater.isNotEmpty())

        // Remove source and reconcile -> flowing tiles dry up
        sim.world.setBlock(0, 1, 0, BlockId.AIR)
        sim.waterFlowSystem.reconcileWaterFlow()
        assertTrue(sim.waterSources.isEmpty())
        assertTrue(sim.flowingWater.isEmpty())
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 1, 0))
    }

    // --- 4. FarmingAndFireSystem ---

    @Test
    fun farmingAndFireSystemTillRevertBoneMealAndFireLifecycle() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.setBlock(2, 0, 2, BlockId.DIRT)
        sim.world.setBlock(2, 1, 2, BlockId.AIR)

        sim.slots[0] = InventorySlot(ItemId.WOOD_HOE, 1, durability = 60)
        sim.selectedHotbarIndex = 0
        assertTrue(sim.farmingAndFireSystem.tryTillSoil(2, 0, 2))
        assertEquals(BlockId.FARMLAND, sim.world.getBlock(2, 0, 2))
        assertTrue(sim.farmlandTiles.contains(GrowthNode.packCoord(2, 0, 2)))

        // Solid block above farmland immediately reverts it to Dirt
        sim.world.setBlock(2, 1, 2, BlockId.COBBLESTONE)
        sim.farmingAndFireSystem.revertFarmlandBelowIfSolid(2, 1, 2, BlockId.COBBLESTONE)
        assertEquals(BlockId.DIRT, sim.world.getBlock(2, 0, 2))

        // Bone Meal 33% chance progresses Wheat by 1 stage on success and fails on high roll
        sim.world.setBlock(3, 0, 2, BlockId.FARMLAND_WET)
        sim.world.setBlock(3, 1, 2, BlockId.WHEAT_0)
        sim.slots[0] = InventorySlot(ItemId.BONE_MEAL, 4)
        sim.selectedHotbarIndex = 0
        assertFalse(sim.farmingAndFireSystem.tryApplyBoneMeal(3, 1, 2, roll = 0.50f))
        assertEquals(BlockId.WHEAT_0, sim.world.getBlock(3, 1, 2))
        assertEquals(3, sim.slots[0].count)
        assertTrue(sim.farmingAndFireSystem.tryApplyBoneMeal(3, 1, 2, roll = 0.10f))
        assertEquals(BlockId.WHEAT_1, sim.world.getBlock(3, 1, 2))

        // Fire burns out on Stone but persists eternally on Netherrack
        sim.slots[0] = InventorySlot(ItemId.FLINT_AND_STEEL, 1, durability = 64)
        sim.selectedHotbarIndex = 0
        sim.world.setBlock(-2, 0, -2, BlockId.STONE)
        sim.world.setBlock(-2, 1, -2, BlockId.AIR)
        sim.world.setBlock(-2, 0, 0, BlockId.NETHERRACK)
        sim.world.setBlock(-2, 1, 0, BlockId.AIR)
        assertTrue(sim.farmingAndFireSystem.tryIgniteFire(-2, 1, -2))
        assertTrue(sim.farmingAndFireSystem.tryIgniteFire(-2, 1, 0))
        repeat(20) { sim.farmingAndFireSystem.updateFire(1.0f) }
        assertEquals(BlockId.AIR, sim.world.getBlock(-2, 1, -2))
        assertEquals(BlockId.FIRE, sim.world.getBlock(-2, 1, 0))
    }

    // --- 5. WorldInteractionSystem ---

    @Test
    fun worldInteractionContextPromptCoreBreakAndMilkBucket() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        // Sneaking with placeable block while targeting Furnace yields PLACE_ON_FACE prompt
        sim.world.setBlock(0, 1, -2, BlockId.FURNACE)
        sim.targetHit = RaycastHit(0, 1, -2, 0, 0, 1, 2.0f)
        sim.input.isSneaking = true
        sim.slots[0] = InventorySlot(BlockId.COBBLESTONE.toInt(), 8)
        sim.selectedHotbarIndex = 0
        val prompt = sim.worldInteractionSystem.computeContextPrompt()
        assertNotNull(prompt)
        assertEquals(ContextActionKind.PLACE_ON_FACE, prompt!!.kind)
        sim.input.isSneaking = false

        // Breaking the One Block core increments blocksMined and keeps core solid
        val beforeMined = sim.blocksMined
        val coreBefore = sim.world.getBlock(0, 0, 0)
        sim.worldInteractionSystem.finishBreakBlock(0, 0, 0, coreBefore)
        assertEquals(beforeMined + 1, sim.blocksMined)
        assertTrue(sim.world.getBlock(0, 0, 0) != BlockId.AIR)

        // Drinking Milk Bucket clears status effects and returns empty bucket
        sim.slots[0] = InventorySlot(ItemId.MILK_BUCKET, 1)
        sim.selectedHotbarIndex = 0
        sim.burnTimer = 4f; sim.poisonTimer = 3f; sim.slowTimer = 2f
        assertTrue(sim.worldInteractionSystem.tryDrinkMilkBucket())
        assertEquals(ItemId.BUCKET_EMPTY, sim.slots[0].itemId)
        assertEquals(0f, sim.burnTimer, 0.001f)
        assertEquals(0f, sim.poisonTimer, 0.001f)
        assertEquals(0f, sim.slowTimer, 0.001f)
    }

    // --- 6. ProgressionAndLootSystem ---

    @Test
    fun progressionSystemCraftSmeltXpAndLootPickup() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()

        // Craft Oak Planks from Oak Log
        val plankRecipe = ProgressionRegistry.recipes.first { it.outputItemId == BlockId.OAK_PLANKS.toInt() }
        for (ing in plankRecipe.ingredients) InventoryOps.addItem(sim.slots, ing.itemId, ing.count)
        sim.progressionAndLootSystem.handleCraft(plankRecipe.id)
        assertEquals(plankRecipe.outputCount, InventoryOps.countOf(sim.slots, BlockId.OAK_PLANKS.toInt()))

        // Start smelting Raw Iron with Coal and advance furnace to completion
        val ironSmelt = ProgressionRegistry.furnaceRecipes.first { it.outputItemId == ItemId.IRON_INGOT }
        InventoryOps.addItem(sim.slots, ironSmelt.inputItemId, 1)
        InventoryOps.addItem(sim.slots, ItemId.COAL, 1)
        assertTrue(sim.progressionAndLootSystem.handleStartSmelt(ironSmelt.id))
        sim.progressionAndLootSystem.updateFurnace(ironSmelt.cookSeconds + 0.1f)
        assertNull(sim.activeFurnaceRecipeId)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.IRON_INGOT))

        // XP level-up increases level and maxHealth
        val startLevel = sim.level
        val startMaxHp = sim.maxHealth
        sim.progressionAndLootSystem.addXp(startLevel * 35)
        assertEquals(startLevel + 1, sim.level)
        assertTrue(sim.maxHealth > startMaxHp)

        // Loot drop magnetizes and enters inventory
        sim.drops.clear()
        sim.progressionAndLootSystem.spawnLootDrop(sim.playerX, sim.playerY + 0.8f, sim.playerZ, ItemId.DIAMOND, 2)
        sim.drops[0].age = 0.5f
        sim.progressionAndLootSystem.updateLootDrops(0.05f)
        assertTrue(sim.drops.isEmpty())
        assertEquals(2, InventoryOps.countOf(sim.slots, ItemId.DIAMOND))
    }

    // --- 7. CombatAndAiSystem ---

    @Test
    fun combatSystemAnimalsBossDefeatAndBowArrowCrystalHit() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.animals.clear()

        // Spawn and defeat a Cow -> drops beef + leather
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 1.5f, 1.0f, 1.5f)
        assertEquals(1, sim.animals.size)
        val cow = sim.animals[0]
        sim.drops.clear()
        sim.combatAndAiSystem.applyDamageToAnimal(cow, 50f)
        assertTrue(sim.animals.isEmpty())
        assertTrue(sim.drops.any { it.itemId == ItemId.LEATHER })

        // Summon and defeat tier-0 Boss -> updates bossProgress & clears activeBoss
        val boss0 = ProgressionRegistry.bosses[0]
        InventoryOps.addItem(sim.slots, boss0.orbItemId, 1)
        sim.combatAndAiSystem.handleSummonBoss(boss0.id)
        assertNotNull(sim.activeBoss)
        sim.combatAndAiSystem.applyDamageToBoss(sim.activeBoss!!, boss0.maxHp + 10f)
        assertNull(sim.activeBoss)
        assertEquals(1, sim.bossProgress[0].defeatCount)

        // Bow fires an arrow projectile that shatters an End Crystal
        sim.portalActive = true
        sim.worldInteractionSystem.handleEnterEndPortal()
        val dragon = sim.activeDragon
        assertNotNull(dragon)
        val crystal: EndCrystalState = dragon!!.crystals[0]
        sim.slots[0] = InventorySlot(ItemId.BOW, 1, durability = 100)
        sim.slots[1] = InventorySlot(ItemId.ARROW, 5)
        sim.selectedHotbarIndex = 0
        sim.bowCooldown = 0f
        assertTrue(sim.combatAndAiSystem.tryFireBow(crystal.x, crystal.y - 0.1f, crystal.z + 3.0f, 0f, 0f, -1f))
        assertEquals(4, InventoryOps.countOf(sim.slots, ItemId.ARROW))
        repeat(20) { sim.combatAndAiSystem.updateProjectilesAndShockwaves(0.02f) }
        assertFalse("Expected bow arrow to shatter End Crystal", crystal.alive)
    }

    // --- 8. WorldPersistenceSystem ---

    @Test
    fun persistenceSystemRebuildsTrackedBlocksAndEmitsHudAndSaveSnapshots() {
        var lastHud: HudSnapshot? = null
        var lastSave: SaveSnapshot? = null
        val sim = newSim(onHud = { lastHud = it }, onSave = { lastSave = it })
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)

        // Core protection replaces air at (0,0,0)
        sim.world.setBlock(0, 0, 0, BlockId.AIR)
        sim.worldPersistenceSystem.ensureSolidCoreBlock()
        assertTrue(sim.world.getBlock(0, 0, 0) != BlockId.AIR)

        // Rebuild tracked world blocks recovers farmland, fire, and water indices
        sim.world.setBlock(1, 0, 1, BlockId.FARMLAND)
        sim.world.setBlock(1, 1, 1, BlockId.FIRE)
        sim.farmlandTiles.clear()
        sim.activeFireTimers.clear()
        sim.worldPersistenceSystem.rebuildTrackedWorldBlocks()
        assertTrue(sim.farmlandTiles.contains(GrowthNode.packCoord(1, 0, 1)))
        assertTrue(sim.activeFireTimers.containsKey(GrowthNode.packCoord(1, 1, 1)))

        // HUD and save snapshots emit current state
        sim.worldTime = 77.5f
        sim.worldPersistenceSystem.pushHudSnapshot()
        sim.worldPersistenceSystem.emitSaveSnapshot()
        assertNotNull(lastHud)
        assertNotNull(lastSave)
        assertEquals(77.5f, lastSave!!.meta.worldTime, 0.001f)
        assertEquals(WorldMode.CLASSIC, lastHud!!.worldMode)
    }

    // --- 9. AudioVoicePool & Reliability ---

    @Test
    fun audioVoicePoolCapsAllocationsReusesIdleVoicesAndReleasesAll() {
        var nowNs = 1_000_000_000L
        var created = 0
        var played = 0
        var stopped = 0
        var released = 0
        val pool = AudioVoicePool(
            maxVoices = 4,
            sampleRate = 22050,
            createVoice = { ++created },
            playOnVoice = { _, _ -> played++ },
            stopVoice = { stopped++ },
            releaseVoice = { released++ },
            clockNs = { nowNs },
        )
        val clip = ShortArray(2205) // 100ms @ 22050Hz

        // Burst of 20 rapid SFX calls never allocates beyond maxVoices = 4
        repeat(20) {
            assertTrue(pool.play(clip))
            nowNs += 5_000_000L
        }
        assertEquals(4, created)
        assertEquals(4, pool.allocatedCount)
        assertEquals(20, played)

        // Advancing clock past clip completion reuses idle voices cleanly
        nowNs += 500_000_000L
        assertTrue(pool.play(clip))
        assertEquals(4, created)

        // Releasing cleans up every allocated voice and blocks further playback
        pool.releaseAll()
        assertEquals(4, stopped)
        assertEquals(4, released)
        assertEquals(0, pool.allocatedCount)
        assertFalse(pool.play(clip))
    }

    @Test
    fun persistenceHydrationClampsAllBoundsRestoresFireAndDebuffsAndFlushesImmediately() {
        var flushedSave: SaveSnapshot? = null
        val sim = newSim(onSave = { flushedSave = it })
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        // Prepare chunk snapshot containing one valid FIRE voxel at (2, 1, 2)
        sim.world.setBlock(2, 0, 2, BlockId.STONE)
        sim.world.setBlock(2, 1, 2, BlockId.FIRE)
        val firePacked = GrowthNode.packCoord(2, 1, 2)
        val staleFirePacked = GrowthNode.packCoord(3, 1, 3)
        val chunkList = sim.world.chunks.mapIndexed { idx, bytes -> idx to bytes.copyOf() }

        val corruptedMeta = WorldMetaData(
            worldMode = WorldMode.CLASSIC,
            blocksMined = -15,
            phaseIndex = 99,
            islandTier = -4,
            dayTime = Float.NaN,
            worldTime = -25f,
            playerX = 999f,
            playerY = -50f,
            playerZ = Float.POSITIVE_INFINITY,
            yaw = Float.NaN,
            pitch = 160f,
            health = -10f,
            maxHealth = 120f,
            hunger = 50f,
            xp = -100,
            level = 0,
            selectedHotbarIndex = 99,
            lookSensitivity = 4.2f,
            fov = 12f,
            coreBlockId = 0,
            portalEyesSocketed = 42,
            dragonDefeatedCount = -2,
            dragonBestTimeMs = -500L,
            furnaceFuelCharges = -3,
            furnaceElapsed = Float.NaN,
            burnTimer = 4.5f,
            poisonTimer = 45f,
            slowTimer = Float.NaN,
        )
        val payload = WorldLoadPayload(
            meta = corruptedMeta,
            chunks = chunkList,
            slots = emptyList(),
            bossProgress = List(5) { BossProgressRecord(it) },
            fireTimers = listOf(
                FireTimerSave(firePacked, 11.25f),
                FireTimerSave(staleFirePacked, 6.0f),
            ),
            isNewWorld = false,
        )

        sim.applyLoadedWorld(payload)

        assertEquals(0, sim.blocksMined)
        assertEquals(ProgressionRegistry.phases.lastIndex, sim.phaseIndex)
        assertEquals(0, sim.islandTier)
        assertEquals(0.22f, sim.dayTime, 0.001f)
        assertEquals(0f, sim.worldTime, 0.001f)
        assertEquals(WorldGrid.WORLD_MAX_X.toFloat(), sim.playerX, 0.001f)
        assertEquals(1.0f, sim.playerY, 0.001f)
        assertEquals(1.35f, sim.playerZ, 0.001f)
        assertEquals(0f, sim.yaw, 0.001f)
        assertEquals(GameSimulation.MAX_PITCH_DEG, sim.pitch, 0.001f)
        assertEquals(36f, sim.maxHealth, 0.001f)
        assertEquals(1f, sim.health, 0.001f)
        assertEquals(20f, sim.hunger, 0.001f)
        assertEquals(0, sim.xp)
        assertEquals(1, sim.level)
        assertEquals(8, sim.selectedHotbarIndex)
        assertEquals(0.7f, sim.lookSensitivity, 0.001f)
        assertEquals(55f, sim.fov, 0.001f)
        assertTrue(sim.coreBlockId != BlockId.AIR)
        assertEquals(6, sim.portalEyesSocketed)
        assertEquals(0, sim.dragonDefeatedCount)
        assertEquals(0L, sim.dragonBestTimeMs)
        assertEquals(0, sim.furnaceFuelCharges)
        assertEquals(0f, sim.furnaceElapsed, 0.001f)

        // Status debuffs restored & clamped
        assertEquals(4.5f, sim.burnTimer, 0.001f)
        assertEquals(30f, sim.poisonTimer, 0.001f)
        assertEquals(0f, sim.slowTimer, 0.001f)

        // Fire timer restored only for active FIRE voxel, stale AIR coord filtered out
        assertEquals(11.25f, sim.activeFireTimers[firePacked]!!, 0.001f)
        assertNull(sim.activeFireTimers[staleFirePacked])

        // Direct GL-thread flushSaveNow() emits snapshot immediately and clears saveDirty
        sim.saveDirty = true
        sim.flushSaveNow()
        assertFalse(sim.saveDirty)
        assertNotNull(flushedSave)
        assertEquals(4.5f, flushedSave!!.meta.burnTimer, 0.001f)
        assertEquals(30f, flushedSave!!.meta.poisonTimer, 0.001f)
        assertEquals(1, flushedSave!!.fireTimers.size)
        assertEquals(11.25f, flushedSave!!.fireTimers[0].elapsedSeconds, 0.001f)
    }
}
