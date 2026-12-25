package com.example

import com.example.game.audio.AudioVoicePool
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BossProgressRecord
import com.example.game.core.CommandBus
import com.example.game.core.ContextActionKind
import com.example.game.core.CraftStation
import com.example.game.core.CraftTab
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
import com.example.game.render.VoxelRenderer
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
        onOpenCraft: () -> Unit = {},
    ): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = onHud,
            onRequestSave = onSave,
            onRequestClearSave = {},
            onRequestOpenCraft = onOpenCraft,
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

    @Test
    fun playerPhysicsStandingHasZeroVerticalJitterOnBlockAndSlab() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)

        // 1. Standing idle on a full block for 180 frames at 60Hz -> exact constant Y = 1.0f
        sim.playerX = 0.5f
        sim.playerY = 1.0f
        sim.playerZ = 0.5f
        sim.onGround = true
        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        val fullBlockYs = mutableListOf<Float>()
        repeat(180) {
            sim.physicsSystem.updatePlayerPhysics(1f / 60f)
            fullBlockYs.add(sim.playerY)
            assertTrue("Expected player to remain grounded on frame $it", sim.onGround)
            assertEquals("Expected zero velY while standing", 0f, sim.velY, 0f)
        }
        assertEquals(1.0f, fullBlockYs.minOrNull()!!, 0f)
        assertEquals(1.0f, fullBlockYs.maxOrNull()!!, 0f)
        assertEquals(0f, sim.walkAmount, 0f)

        // 2. Standing idle on a stone slab for 180 frames at 60Hz -> exact constant Y = 0.5f
        sim.world.setBlock(2, 0, 2, BlockId.STONE_SLAB)
        sim.playerX = 2.5f
        sim.playerY = 0.5f
        sim.playerZ = 2.5f
        sim.onGround = true
        sim.velY = 0f
        val slabYs = mutableListOf<Float>()
        repeat(180) {
            sim.physicsSystem.updatePlayerPhysics(1f / 60f)
            slabYs.add(sim.playerY)
            assertTrue(sim.onGround)
            assertEquals(0f, sim.velY, 0f)
        }
        assertEquals(0.5f, slabYs.minOrNull()!!, 0f)
        assertEquals(0.5f, slabYs.maxOrNull()!!, 0f)

        // 3. Landing from a fall onto Slime Block still bounces upward cleanly
        sim.world.setBlock(4, 0, 4, BlockId.SLIME_BLOCK)
        sim.playerX = 4.5f
        sim.playerY = 3.5f
        sim.playerZ = 4.5f
        sim.onGround = false
        sim.velY = -8.0f
        sim.input.isSneaking = false
        var bounced = false
        repeat(30) {
            sim.physicsSystem.updatePlayerPhysics(1f / 60f)
            if (sim.velY > 4.0f) bounced = true
        }
        assertTrue("Expected landing on Slime Block to still bounce", bounced)

        // 4. Walking off a block into empty air falls immediately
        sim.world.setBlock(6, 0, 6, BlockId.STONE)
        sim.world.setBlock(6, 0, 7, BlockId.AIR)
        sim.playerX = 6.5f
        sim.playerY = 1.0f
        sim.playerZ = 7.45f
        sim.onGround = true
        sim.velY = 0f
        repeat(5) { sim.physicsSystem.updatePlayerPhysics(1f / 60f) }
        assertFalse(sim.onGround)
        assertTrue("Expected player to fall when unsupported", sim.playerY < 1.0f)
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
            discoveredBiomesMask = 0xFFFF,
            seedBagDuplicateStreak = -2,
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
        assertEquals(com.example.game.core.BiomeRegistry.ALL_BIOMES_MASK, sim.discoveredBiomesMask)
        assertEquals(0, sim.seedBagDuplicateStreak)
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

    @Test
    fun bossAltarBeaconVisibilityTracksAltarPedestalBlock() {
        val world = WorldGrid()

        // Classic starter world has no Altar Pedestal -> beacon hidden until player crafts & places one
        world.generateStarterIsland(BlockId.GRASS, WorldMode.CLASSIC)
        assertFalse(VoxelRenderer.shouldRenderAltarBeacon(world))

        // Placing a crafted Altar Pedestal anywhere activates beacon rendering
        world.setBlock(4, 1, 2, BlockId.ALTAR_PEDESTAL)
        assertTrue(VoxelRenderer.shouldRenderAltarBeacon(world))

        // Breaking the pedestal block hides the beacon again
        world.setBlock(4, 1, 2, BlockId.AIR)
        assertFalse(VoxelRenderer.shouldRenderAltarBeacon(world))

        // Forgiving starter world includes distant altar base -> beacon shown
        world.generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING)
        assertTrue(VoxelRenderer.shouldRenderAltarBeacon(world))

        // Simulation dynamically locates nearest Altar Pedestal
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        assertNull(sim.findNearestAltarCoord())
        sim.world.setBlock(-6, 1, 3, BlockId.ALTAR_PEDESTAL)
        assertEquals(Triple(-6, 1, 3), sim.findNearestAltarCoord())
    }

    // --- 10. Crafting Station Gating ---

    @Test
    fun craftingStationGatingFiltersRecipesEnforcesTiersAndOpensWorkbench() {
        // 1. Exhaustive recipe tier invariant:
        //    - Every recipe with < 4 total ingredients is craftable in INVENTORY (and WORKBENCH)
        //    - Every recipe with >= 4 total ingredients (except craft_table itself) requires WORKBENCH
        //    - Smelting recipes remain strictly Furnace-exclusive (never in crafting lists)
        val inventoryRecipes = ProgressionRegistry.recipesForStation(CraftStation.INVENTORY)
        val workbenchRecipes = ProgressionRegistry.recipesForStation(CraftStation.WORKBENCH)
        val invIds = inventoryRecipes.map { it.id }.toSet()
        val wbIds = workbenchRecipes.map { it.id }.toSet()
        val furnaceIds = ProgressionRegistry.furnaceRecipes.map { it.id }.toSet()

        assertTrue(invIds.intersect(furnaceIds).isEmpty())
        assertTrue(wbIds.intersect(furnaceIds).isEmpty())

        for (recipe in ProgressionRegistry.recipes) {
            assertTrue("Expected ${recipe.id} to be craftable at WORKBENCH", recipe.id in wbIds)
            if (recipe.totalIngredientCount < 4 || recipe.id == "craft_table") {
                assertEquals(
                    "Expected ${recipe.id} (${recipe.totalIngredientCount} ingredients) to be INVENTORY",
                    CraftStation.INVENTORY,
                    recipe.requiredStation,
                )
                assertTrue("Expected ${recipe.id} in INVENTORY list", recipe.id in invIds)
            } else {
                assertEquals(
                    "Expected ${recipe.id} (${recipe.totalIngredientCount} ingredients) to require WORKBENCH",
                    CraftStation.WORKBENCH,
                    recipe.requiredStation,
                )
                assertFalse("Expected ${recipe.id} excluded from INVENTORY list", recipe.id in invIds)
            }
        }

        // Spot-check representative <4 vs 4+ recipes across tabs
        assertTrue("planks_oak" in invIds)          // 1 ingredient
        assertTrue("sticks" in invIds)              // 2 ingredients
        assertTrue("lantern" in invIds)             // 2 ingredients
        assertTrue("wood_shovel" in invIds)         // 3 ingredients
        assertTrue("wood_sword" in invIds)          // 3 ingredients
        assertTrue("bread" in invIds)               // 3 ingredients
        assertTrue("craft_table" in invIds)         // Workbench bootstrap exception
        assertFalse("clay_block_craft" in invIds)   // 4 ingredients -> Workbench
        assertFalse("furnace" in invIds)            // 8 ingredients -> Workbench
        assertFalse("wood_pick" in invIds)          // 5 ingredients -> Workbench
        assertFalse("golden_apple" in invIds)       // 4 ingredients -> Workbench
        assertFalse("orb_meadow" in invIds)         // 8 ingredients -> Workbench

        assertEquals(ProgressionRegistry.recipes.size, workbenchRecipes.size)

        // 2. Simulation enforcement: Inventory allows <4 recipes + craft_table, blocks 4+ without deducting ingredients
        var workbenchOpenRequested = false
        val sim = newSim(onOpenCraft = { workbenchOpenRequested = true })
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()

        // <4 ingredients + Workbench succeed from Inventory
        InventoryOps.addItem(sim.slots, BlockId.OAK_LOG.toInt(), 2)
        sim.progressionAndLootSystem.handleCraft("planks_oak", CraftStation.INVENTORY)
        assertEquals(4, InventoryOps.countOf(sim.slots, BlockId.OAK_PLANKS.toInt()))
        sim.progressionAndLootSystem.handleCraft("craft_table", CraftStation.INVENTORY)
        assertEquals(1, InventoryOps.countOf(sim.slots, BlockId.CRAFT_TABLE.toInt()))

        InventoryOps.addItem(sim.slots, ItemId.WHEAT, 3)
        sim.progressionAndLootSystem.handleCraft("bread", CraftStation.INVENTORY)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.BREAD))

        InventoryOps.addItem(sim.slots, BlockId.OAK_PLANKS.toInt(), 2)
        InventoryOps.addItem(sim.slots, ItemId.STICK, 1)
        sim.progressionAndLootSystem.handleCraft("wood_sword", CraftStation.INVENTORY)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.WOOD_SWORD))

        // 4+ ingredients (Furnace=8, Wood Pick=5, Clay Block=4) blocked from Inventory without consuming ingredients
        InventoryOps.addItem(sim.slots, BlockId.COBBLESTONE.toInt(), 8)
        InventoryOps.addItem(sim.slots, BlockId.OAK_PLANKS.toInt(), 3)
        InventoryOps.addItem(sim.slots, ItemId.STICK, 2)
        InventoryOps.addItem(sim.slots, ItemId.CLAY_BALL, 4)

        sim.progressionAndLootSystem.handleCraft("furnace", CraftStation.INVENTORY)
        assertEquals(0, InventoryOps.countOf(sim.slots, BlockId.FURNACE.toInt()))
        assertEquals(8, InventoryOps.countOf(sim.slots, BlockId.COBBLESTONE.toInt()))

        sim.progressionAndLootSystem.handleCraft("wood_pick", CraftStation.INVENTORY)
        assertEquals(0, InventoryOps.countOf(sim.slots, ItemId.WOOD_PICKAXE))
        assertEquals(3, InventoryOps.countOf(sim.slots, BlockId.OAK_PLANKS.toInt()))
        assertEquals(2, InventoryOps.countOf(sim.slots, ItemId.STICK))

        sim.progressionAndLootSystem.handleCraft("clay_block_craft", CraftStation.INVENTORY)
        assertEquals(0, InventoryOps.countOf(sim.slots, BlockId.CLAY.toInt()))
        assertEquals(4, InventoryOps.countOf(sim.slots, ItemId.CLAY_BALL))

        // Both <4 and 4+ ingredient recipes succeed from Workbench
        sim.progressionAndLootSystem.handleCraft("planks_oak", CraftStation.WORKBENCH)
        assertEquals(7, InventoryOps.countOf(sim.slots, BlockId.OAK_PLANKS.toInt()))
        sim.progressionAndLootSystem.handleCraft("furnace", CraftStation.WORKBENCH)
        assertEquals(1, InventoryOps.countOf(sim.slots, BlockId.FURNACE.toInt()))
        sim.progressionAndLootSystem.handleCraft("wood_pick", CraftStation.WORKBENCH)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.WOOD_PICKAXE))
        sim.progressionAndLootSystem.handleCraft("clay_block_craft", CraftStation.WORKBENCH)
        assertEquals(1, InventoryOps.countOf(sim.slots, BlockId.CLAY.toInt()))

        // 3. Interacting with a placed Workbench block triggers onRequestOpenCraft
        sim.animals.clear()
        sim.world.setBlock(0, 1, -2, BlockId.CRAFT_TABLE)
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot()
        sim.worldInteractionSystem.handlePlaceOrUse(
            ox = 0.5f, oy = 2.5f, oz = 0.5f,
            dx = 0f, dy = 0f, dz = -1f,
            hitOverride = RaycastHit(0, 1, -2, 0, 0, 1, 2.0f),
        )
        assertTrue(workbenchOpenRequested)
    }

    @Test
    fun randomSeedBagUnpacksToInventoryAndBiomeSeedDeploysViaBridgeSnap() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        sim.animals.clear()

        // 1. Place 1 Random Seed Bag in slot 0 and unpack it -> puts 1 specific Biome Seed in inventory (no world blocks yet)
        sim.slots[0] = InventorySlot(ItemId.RANDOM_SEED_BAG, 1)
        sim.selectedHotbarIndex = 0
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, hitOverride = null)

        assertEquals(0, InventoryOps.countOf(sim.slots, ItemId.RANDOM_SEED_BAG))
        val unpackedSeedItemId = com.example.game.core.BiomeKind.entries
            .map { it.seedItemId }
            .firstOrNull { InventoryOps.countOf(sim.slots, it) > 0 }
        assertNotNull("Expected unpacked Biome Seed in inventory", unpackedSeedItemId)
        assertTrue("Opening seed bag should NOT immediately place biome regions", sim.placedBiomes.isEmpty())

        // 2. Build a bridge outward along +X and stand on bridge block (10, 0, 0) aiming +X with Plains Meadow Seed
        for (x in 1..10) sim.world.setBlock(x, 0, 0, BlockId.OAK_PLANKS)
        sim.slots[0] = InventorySlot(ItemId.BIOME_SEED_PLAINS, 1)
        sim.selectedHotbarIndex = 0
        sim.playerX = 10.5f
        sim.playerY = 1.0f
        sim.playerZ = 0.5f
        sim.yaw = 90f // sin(90)=1 -> lookX=+1, cos(90)=0 -> lookZ=0 (wait: verify look direction sign first!)
        val (lx, _, lz) = sim.getLookDirection()
        val facing = com.example.game.core.BiomeRegistry.dominantCardinalFacing(lx, lz)
        if (facing != (1 to 0)) {
            // Adjust yaw to point strictly along +X
            sim.yaw = -90f
        }
        sim.worldInteractionSystem.updateRaycastAndActions(0.016f)
        val preview = sim.biomePreview
        assertNotNull("Expected active biome preview while holding biome seed", preview)
        assertTrue("Expected green preview at edge of bridge, got: ${preview?.blockReasonText}", preview!!.isValid)

        // Deploy via right-click/place action
        val (dx, dy, dz) = sim.getLookDirection()
        sim.worldInteractionSystem.handlePlaceOrUse(sim.playerX, sim.playerY + 1.5f, sim.playerZ, dx, dy, dz, hitOverride = null)

        assertEquals(0, InventoryOps.countOf(sim.slots, ItemId.BIOME_SEED_PLAINS))
        assertEquals(1, sim.placedBiomes.size)
        assertEquals(com.example.game.core.BiomeKind.PLAINS_MEADOW, sim.placedBiomes.single().kind)
        assertTrue(com.example.game.core.BiomeRegistry.isDiscovered(sim.discoveredBiomesMask, com.example.game.core.BiomeKind.PLAINS_MEADOW))
        val region = sim.placedBiomes.single()
        var placedBiomeBlocks = 0
        for (x in region.minX..region.maxX) {
            for (y in region.minY..region.maxY) {
                for (z in region.minZ..region.maxZ) {
                    if (sim.world.getBlock(x, y, z) != BlockId.AIR) placedBiomeBlocks++
                }
            }
        }
        assertTrue("Expected biome island terrain placed inside $region, got $placedBiomeBlocks blocks", placedBiomeBlocks > 10)
        assertEquals(BlockId.GRASS, sim.world.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z))
    }

    @Test
    fun waterSpreadIsGradualAndWaterBrakesFallAndSupportsColumnSwimming() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()

        // 1. Slow cascade (~2 blocks/sec = 0.50f interval): 0.25s does NOT spread yet; 0.52s advances 1 step
        for (x in -3..3) for (z in -3..3) sim.world.setBlock(x, 0, z, BlockId.STONE)
        sim.world.setBlock(0, 1, 0, BlockId.WATER)
        sim.waterFlowSystem.registerWaterSource(0, 1, 0)
        sim.waterFlowSystem.updateWaterFlow(0.25f)
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 1, 0))
        sim.waterFlowSystem.updateWaterFlow(0.27f)
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 1, 0))

        // 2. Falling from 10 blocks into 1-block-deep water brakes velocity & prevents fall damage
        sim.world.clear()
        for (x in -2..2) for (z in -2..2) {
            sim.world.setBlock(x, 0, z, BlockId.STONE)
            sim.world.setBlock(x, 1, z, BlockId.WATER)
        }
        sim.playerX = 0.5f; sim.playerY = 11.0f; sim.playerZ = 0.5f
        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        sim.health = sim.maxHealth
        repeat(60) { sim.physicsSystem.updatePlayerPhysics(0.05f) }
        assertEquals(sim.maxHealth, sim.health, 0.01f)
        assertTrue("Player should be inside water pool after falling in", sim.inWaterNow)

        // 3. Neutral buoyancy when idle, slow horizontal speed in water, and climbing a vertical water column via Jump
        sim.world.clear()
        for (x in -3..3) for (z in -3..3) {
            sim.world.setBlock(x, 0, z, BlockId.STONE)
            for (y in 1..4) sim.world.setBlock(x, y, z, BlockId.WATER)
        }
        sim.playerX = 0.5f; sim.playerY = 2.5f; sim.playerZ = 0.5f
        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        sim.input.jumpHeld = false
        sim.input.isSneaking = false
        repeat(20) { sim.physicsSystem.updatePlayerPhysics(0.05f) }
        assertTrue("Neutral buoyancy should keep player hovering without sinking (${sim.playerY})", kotlin.math.abs(sim.playerY - 2.5f) < 0.1f)

        // Horizontal movement in water is much slower than land sprint (6.85f) / walk (4.9f)
        sim.input.moveY = 1f
        repeat(16) { sim.physicsSystem.updatePlayerPhysics(0.05f) }
        val waterSpeed = kotlin.math.hypot(sim.velX.toDouble(), sim.velZ.toDouble())
        assertTrue("Water speed ($waterSpeed) should be noticeably slower than land movement", waterSpeed in 1.5..2.85)
        sim.input.moveY = 0f

        // Holding Jump climbs straight up a 1x1 vertical water column
        sim.world.clear()
        for (x in -2..2) for (z in -2..2) sim.world.setBlock(x, 0, z, BlockId.STONE)
        for (y in 1..6) sim.world.setBlock(0, y, 0, BlockId.WATER)
        sim.playerX = 0.5f; sim.playerY = 1.2f; sim.playerZ = 0.5f
        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        val startClimbY = sim.playerY
        sim.input.jumpHeld = true
        repeat(25) { sim.physicsSystem.updatePlayerPhysics(0.05f) }
        assertTrue("Holding jump should swim up water column ($startClimbY -> ${sim.playerY})", sim.playerY > startClimbY + 2.5f)
        sim.input.jumpHeld = false

        // Holding Sneak dives downward inside water
        val diveStartY = sim.playerY
        sim.input.isSneaking = true
        repeat(15) { sim.physicsSystem.updatePlayerPhysics(0.05f) }
        assertTrue("Holding sneak should dive down in water ($diveStartY -> ${sim.playerY})", sim.playerY < diveStartY - 1.0f)
        sim.input.isSneaking = false
    }

    @Test
    fun passiveMobsRespectWallsUnstuckWhenBuriedAndFloatInWaterPools() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.clear()
        sim.animals.clear()

        // 1. Stone floor with 2-high oak planks wall at x = 1: cow walking +X must never clip into x = 1
        for (x in -3..3) for (z in -3..3) sim.world.setBlock(x, 0, z, BlockId.GRASS)
        for (z in -3..3) {
            sim.world.setBlock(1, 1, z, BlockId.OAK_PLANKS)
            sim.world.setBlock(1, 2, z, BlockId.OAK_PLANKS)
        }
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 0.5f, 1.0f, 0.5f)
        val cow = sim.animals.single()
        cow.walkDirX = 1f; cow.walkDirZ = 0f; cow.walkTimer = 5f
        repeat(40) { sim.combatAndAiSystem.updateAnimals(0.05f) }
        assertTrue("Cow AABB must stop cleanly outside x=1 wall, x=${cow.x}", cow.x <= 0.72f)

        // 2. Placing a solid block over the cow pops it cleanly above instead of leaving it buried inside
        sim.world.setBlock(kotlin.math.floor(cow.x).toInt(), 1, kotlin.math.floor(cow.z).toInt(), BlockId.STONE)
        sim.combatAndAiSystem.updateAnimals(0.05f)
        assertTrue("Buried cow should be ejected onto block top y >= 2.0, got ${cow.y}", cow.y >= 1.98f)

        // 3. Land animal entering a deep water pool floats safely instead of sinking below floor
        sim.animals.clear()
        sim.world.clear()
        for (x in -2..2) for (z in -2..2) {
            sim.world.setBlock(x, 0, z, BlockId.STONE)
            for (y in 1..4) sim.world.setBlock(x, y, z, BlockId.WATER)
        }
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.SHEEP, 0.5f, 3.0f, 0.5f)
        val sheep = sim.animals.single()
        repeat(60) { sim.combatAndAiSystem.updateAnimals(0.05f) }
        assertTrue("Sheep should buoyantly float near top of pool (y > 3.5), got ${sheep.y}", sheep.y > 3.5f)

        // 4. Workbench uses distinct framed tool-rack side tile, not OAK_PLANKS
        val wbSide = com.example.game.core.BlockRegistry.getTileForFace(BlockId.CRAFT_TABLE, 0)
        assertEquals(com.example.game.core.TileId.CRAFT_TABLE_SIDE, wbSide)
        assertTrue(wbSide != com.example.game.core.TileId.OAK_PLANKS)
    }

    @Test
    fun nonSolidPlantRaycastAndSupportBreakCascades() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.clear()
        sim.drops.clear()
        sim.growthNodes.clear()

        // 1. Raycast: includeNonSolid=true hits wheat/grass/flower while skipping air/water/lava; false skips them
        sim.world.setBlock(3, 0, 0, BlockId.FARMLAND_WET)
        sim.world.setBlock(3, 1, 0, BlockId.WHEAT_3)
        sim.world.setBlock(2, 1, 0, BlockId.WATER)
        sim.world.setBlock(1, 1, 0, BlockId.LAVA)
        val hitNonSolid = sim.world.raycast(0.2f, 1.5f, 0.5f, 1f, 0f, 0f, 6f, includeNonSolid = true)
        assertNotNull("Raycast with includeNonSolid=true must hit wheat while skipping lava/water", hitNonSolid)
        assertEquals(3, hitNonSolid!!.x)
        assertEquals(1, hitNonSolid.y)
        assertEquals(0, hitNonSolid.z)
        assertNull("Raycast with includeNonSolid=false must skip non-solid wheat and fluids",
            sim.world.raycast(0.2f, 1.5f, 0.5f, 1f, 0f, 0f, 6f, includeNonSolid = false),
        )

        // 2. Breaking supporting farmland under ripe wheat harvests wheat + seeds and clears growth node
        val wheatKey = GrowthNode.packCoord(3, 1, 0)
        sim.growthNodes[wheatKey] = GrowthNode(3, 1, 0, BlockId.WHEAT_3, 0f)
        sim.worldInteractionSystem.finishBreakBlock(3, 0, 0, BlockId.FARMLAND_WET)
        assertEquals(BlockId.AIR, sim.world.getBlock(3, 1, 0))
        assertFalse(wheatKey in sim.growthNodes)
        assertTrue("Breaking farmland under ripe wheat must drop wheat", sim.drops.any { it.itemId == ItemId.WHEAT })
        assertTrue("Breaking farmland under ripe wheat must drop wheat seeds", sim.drops.any { it.itemId == ItemId.WHEAT_SEEDS })

        // 3. Breaking grass under poppy/short grass pops floating flora cleanly
        sim.drops.clear()
        sim.world.setBlock(5, 0, 0, BlockId.GRASS)
        sim.world.setBlock(5, 1, 0, BlockId.POPPY)
        sim.worldInteractionSystem.finishBreakBlock(5, 0, 0, BlockId.GRASS)
        assertEquals(BlockId.AIR, sim.world.getBlock(5, 1, 0))
        assertTrue("Breaking grass under poppy must drop poppy", sim.drops.any { it.itemId == (BlockId.POPPY.toInt() and 0xFF) })

        // 4. Breaking block under stacked sugar cane cascades upward through the entire stalk
        sim.drops.clear()
        sim.world.setBlock(7, 0, 0, BlockId.SAND)
        sim.world.setBlock(7, 1, 0, BlockId.SUGAR_CANE)
        sim.world.setBlock(7, 2, 0, BlockId.SUGAR_CANE)
        sim.world.setBlock(7, 3, 0, BlockId.SUGAR_CANE)
        sim.worldInteractionSystem.finishBreakBlock(7, 0, 0, BlockId.SAND)
        assertEquals(BlockId.AIR, sim.world.getBlock(7, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(7, 2, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(7, 3, 0))
        val caneDropped = sim.drops.filter { it.itemId == (BlockId.SUGAR_CANE.toInt() and 0xFF) }.sumOf { it.count }
        assertEquals(3, caneDropped)

        // 5. Sand falling away from beneath a cactus pops the cactus column
        sim.drops.clear()
        sim.world.setBlock(9, 0, 0, BlockId.STONE)
        sim.world.setBlock(9, 1, 0, BlockId.SAND)
        sim.world.setBlock(9, 2, 0, BlockId.CACTUS)
        sim.world.setBlock(9, 3, 0, BlockId.CACTUS)
        sim.worldInteractionSystem.finishBreakBlock(9, 0, 0, BlockId.STONE)
        assertEquals(BlockId.AIR, sim.world.getBlock(9, 2, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(9, 3, 0))
        val cactusDropped = sim.drops.filter { it.itemId == BlockId.CACTUS.toInt() }.sumOf { it.count }
        assertEquals(2, cactusDropped)

        // 6. Pure support predicate checks: wheat requires soil, solid non-gravity blocks & water stay
        val w = WorldGrid()
        w.setBlock(0, 0, 0, BlockId.STONE)
        w.setBlock(0, 1, 0, BlockId.WHEAT_2)
        assertTrue(BlockMechanics.isUnsupportedAt(w, 0, 1, 0))
        w.setBlock(0, 0, 0, BlockId.DIRT)
        assertFalse(BlockMechanics.isUnsupportedAt(w, 0, 1, 0))

        w.setBlock(4, 1, 0, BlockId.OAK_PLANKS)
        assertFalse("Solid non-gravity blocks must stay unsupported", BlockMechanics.isUnsupportedAt(w, 4, 1, 0))
        w.setBlock(4, 1, 1, BlockId.WATER)
        assertFalse("Water source blocks must stay unsupported", BlockMechanics.isUnsupportedAt(w, 4, 1, 1))

        // Floor-or-wall attachments & wall-only attachments drop when disconnected
        for (attachBlock in listOf(BlockId.TORCH, BlockId.REDSTONE_TORCH, BlockId.SIGN, BlockId.LEVER, BlockId.PAINTING, BlockId.LADDER)) {
            w.setBlock(2, 1, 0, attachBlock)
            assertTrue("Floating $attachBlock with no floor or wall must be unsupported", BlockMechanics.isUnsupportedAt(w, 2, 1, 0))
        }
        w.setBlock(1, 1, 0, BlockId.STONE) // add wall neighbor on -X
        for (attachBlock in listOf(BlockId.TORCH, BlockId.REDSTONE_TORCH, BlockId.SIGN, BlockId.LEVER, BlockId.PAINTING, BlockId.LADDER)) {
            w.setBlock(2, 1, 0, attachBlock)
            assertFalse("Wall-mounted $attachBlock attached to solid wall must stay", BlockMechanics.isUnsupportedAt(w, 2, 1, 0))
        }
        w.setBlock(1, 1, 0, BlockId.AIR)
        w.setBlock(2, 0, 0, BlockId.STONE) // floor only
        for (floorOrWall in listOf(BlockId.TORCH, BlockId.REDSTONE_TORCH, BlockId.SIGN, BlockId.LEVER)) {
            w.setBlock(2, 1, 0, floorOrWall)
            assertFalse("Floor-standing $floorOrWall must stay on solid floor", BlockMechanics.isUnsupportedAt(w, 2, 1, 0))
        }
        for (wallOnly in listOf(BlockId.PAINTING, BlockId.LADDER)) {
            w.setBlock(2, 1, 0, wallOnly)
            assertTrue("Wall-only $wallOnly with no adjacent wall must drop", BlockMechanics.isUnsupportedAt(w, 2, 1, 0))
        }

        // 7. Breaking a wall drops attached wall-mounted torch, sign (clearing text), and painting (exact variant!)
        sim.drops.clear()
        sim.world.setBlock(0, 3, 5, BlockId.STONE)
        sim.world.setBlock(1, 3, 5, BlockId.TORCH)
        sim.world.setBlock(-1, 3, 5, BlockId.SIGN)
        val signKey = GrowthNode.packCoord(-1, 3, 5)
        sim.signTexts[signKey] = "Hello"
        sim.world.setBlock(0, 3, 6, BlockId.PAINTING)
        val paintingKey = GrowthNode.packCoord(0, 3, 6)
        sim.blockStates[paintingKey] = 4 // Nether Portal variant
        val expectedPaintingItem = com.example.game.core.ItemRegistry.paintingItemIdForVariant(4)
        sim.worldInteractionSystem.finishBreakBlock(0, 3, 5, BlockId.STONE)
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 3, 5))
        assertEquals(BlockId.AIR, sim.world.getBlock(-1, 3, 5))
        assertFalse(signKey in sim.signTexts)
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 3, 6))
        assertFalse(paintingKey in sim.blockStates)
        assertTrue(sim.drops.any { it.itemId == (BlockId.TORCH.toInt() and 0xFF) })
        assertTrue(sim.drops.any { it.itemId == (BlockId.SIGN.toInt() and 0xFF) })
        assertTrue("Detached painting must drop its exact variant item", sim.drops.any { it.itemId == expectedPaintingItem })

        // 8. Water source block and solid non-gravity block stay when support underneath is removed
        sim.world.setBlock(-5, 0, 0, BlockId.STONE)
        sim.world.setBlock(-5, 1, 0, BlockId.WATER)
        sim.registerWaterSource(-5, 1, 0)
        sim.worldInteractionSystem.finishBreakBlock(-5, 0, 0, BlockId.STONE)
        assertEquals(BlockId.WATER, sim.world.getBlock(-5, 1, 0))
        assertTrue(GrowthNode.packCoord(-5, 1, 0) in sim.waterSources)

        sim.world.setBlock(-7, 0, 0, BlockId.STONE)
        sim.world.setBlock(-7, 1, 0, BlockId.OAK_PLANKS)
        sim.worldInteractionSystem.finishBreakBlock(-7, 0, 0, BlockId.STONE)
        assertEquals(BlockId.OAK_PLANKS, sim.world.getBlock(-7, 1, 0))

        // 9. Torch attached to the side of a falling sand block drops when the sand falls
        sim.drops.clear()
        sim.world.setBlock(-12, 0, 0, BlockId.STONE)
        sim.world.setBlock(-12, 1, 0, BlockId.SAND)
        sim.world.setBlock(-11, 1, 0, BlockId.TORCH)
        sim.worldInteractionSystem.finishBreakBlock(-12, 0, 0, BlockId.STONE)
        assertEquals(BlockId.AIR, sim.world.getBlock(-11, 1, 0))
        assertTrue(sim.drops.any { it.itemId == (BlockId.TORCH.toInt() and 0xFF) })

        // 10. Destroying flowers/flora with Shears or Silk Touch drops that exact unsigned item ID & can be picked up
        val flora = listOf(
            BlockId.SHORT_GRASS, BlockId.FERN, BlockId.POPPY, BlockId.DANDELION,
            BlockId.RED_MUSHROOM, BlockId.BROWN_MUSHROOM, BlockId.SEAGRASS, BlockId.KELP,
        )
        val rng = Random(7)
        for (flower in flora) {
            val expectedItemId = flower.toInt() and 0xFF
            val shearOut = BlockMechanics.resolveBlockHarvest(flower, ToolType.SHEARS, ToolTier.IRON, ToolEnchant.NONE, rng)
            assertEquals("Shears on $flower must drop self", listOf(expectedItemId to 1), shearOut.drops)
            val silkOut = BlockMechanics.resolveBlockHarvest(flower, ToolType.PICKAXE, ToolTier.DIAMOND, ToolEnchant.SILK_TOUCH, rng)
            assertEquals("Silk Touch on $flower must drop self", listOf(expectedItemId to 1), silkOut.drops)
            assertNotNull("Dropped item $expectedItemId must exist in ItemRegistry", com.example.game.core.ItemRegistry.get(expectedItemId))
            val testSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            assertEquals(1, InventoryOps.addItem(testSlots, expectedItemId, 1))
            assertEquals(1, InventoryOps.countOf(testSlots, expectedItemId))
        }

        // 11. Placing a block directly on SHORT_GRASS replaces it instead of floating above it
        sim.world.setBlock(11, 0, 0, BlockId.GRASS)
        sim.world.setBlock(11, 1, 0, BlockId.SHORT_GRASS)
        sim.world.setBlock(11, 2, 0, BlockId.AIR)
        sim.playerX = 11.5f; sim.playerY = 1.0f; sim.playerZ = 3.5f
        sim.slots[0] = InventorySlot(BlockId.OAK_PLANKS.toInt(), 4)
        sim.selectedHotbarIndex = 0
        sim.worldInteractionSystem.handlePlaceOrUse(
            11.5f, 1.5f, 3.5f, 0f, 0f, -1f,
            RaycastHit(11, 1, 0, 0, 1, 0, 2.5f),
        )
        assertEquals(BlockId.OAK_PLANKS, sim.world.getBlock(11, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(11, 2, 0))
        assertEquals(3, sim.slots[0].count)

        // 12. Bamboo requires a solid block (or bamboo) below; placement over air is blocked, and breaking base drops entire stalk
        sim.world.setBlock(14, 1, 0, BlockId.STONE) // wall to click side of
        sim.world.setBlock(15, 0, 0, BlockId.AIR)   // no solid block under target (15, 1, 0)
        sim.world.setBlock(15, 1, 0, BlockId.AIR)
        sim.playerX = 15.5f; sim.playerY = 1.0f; sim.playerZ = 3.5f
        sim.slots[0] = InventorySlot(BlockId.BAMBOO.toInt(), 4)
        sim.selectedHotbarIndex = 0
        sim.worldInteractionSystem.handlePlaceOrUse(
            15.5f, 1.5f, 3.5f, -1f, 0f, -1f,
            RaycastHit(14, 1, 0, 1, 0, 0, 2.0f),
        )
        assertEquals("Bamboo must not be placed without a solid block below", BlockId.AIR, sim.world.getBlock(15, 1, 0))
        assertEquals(4, sim.slots[0].count)

        sim.drops.clear()
        sim.world.setBlock(17, 0, 0, BlockId.DIRT)
        sim.world.setBlock(17, 1, 0, BlockId.BAMBOO)
        sim.world.setBlock(17, 2, 0, BlockId.BAMBOO)
        sim.world.setBlock(17, 3, 0, BlockId.BAMBOO)
        sim.worldInteractionSystem.finishBreakBlock(17, 0, 0, BlockId.DIRT)
        assertEquals(BlockId.AIR, sim.world.getBlock(17, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(17, 2, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(17, 3, 0))
        assertEquals(3, sim.drops.filter { it.itemId == BlockId.BAMBOO.toInt() }.sumOf { it.count })

        assertTrue(BlockMechanics.isUnsupportedAt(WorldGrid().apply { setBlock(0, 1, 0, BlockId.CACTUS) }, 0, 1, 0))
        assertTrue(BlockMechanics.isUnsupportedAt(WorldGrid().apply { setBlock(0, 1, 0, BlockId.BAMBOO) }, 0, 1, 0))
    }
}
