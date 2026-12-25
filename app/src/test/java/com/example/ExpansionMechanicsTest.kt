package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.CommandBus
import com.example.game.core.CompassTarget
import com.example.game.core.FishingStateKind
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolTier
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import com.example.game.data.WorldBackupCodec
import com.example.game.sim.ActiveBossState
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ExpansionMechanicsTest {

    private fun newSim(
        onOpenChest: () -> Unit = {},
        onOpenSign: () -> Unit = {},
    ): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
            onRequestOpenChest = onOpenChest,
            onRequestOpenSign = onOpenSign,
        )
    }

    @Test
    fun chestStoresTransfersDepositsTakesAllAndSpillsContentsOnBreak() {
        var openCount = 0
        val sim = newSim(onOpenChest = { openCount++ })
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        sim.world.setBlock(2, 1, 0, BlockId.CHEST)

        // Tap Chest opens modal
        sim.worldInteractionSystem.handlePlaceOrUse(
            0.5f, 2.5f, 0.5f, 1f, 0f, 0f,
            RaycastHit(2, 1, 0, -1, 0, 0, 2.0f),
        )
        assertEquals(1, openCount)
        val packed = GrowthNode.packCoord(2, 1, 0)
        assertEquals(packed, sim.activeChestCoord)

        // Transfer Iron from pack to chest, deposit matching, then take all
        sim.slots[0] = InventorySlot(ItemId.IRON_INGOT, 10)
        sim.slots[1] = InventorySlot(ItemId.IRON_INGOT, 5)
        sim.redstoneAndUtilitySystem.handleChestTransferSlot(fromChest = false, slotIndex = 0)
        assertTrue(sim.slots[0].isEmpty)
        sim.redstoneAndUtilitySystem.handleChestDepositMatching()
        assertTrue(sim.slots[1].isEmpty)
        assertEquals(15, sim.chestInventories[packed]!!.sumOf { if (it.itemId == ItemId.IRON_INGOT) it.count else 0 })

        sim.redstoneAndUtilitySystem.handleChestTakeAll()
        assertEquals(15, InventoryOps.countOf(sim.slots, ItemId.IRON_INGOT))
        assertTrue(sim.chestInventories[packed]!!.all { it.isEmpty })

        // Put Gold back in chest and break it -> spills contents + drops Chest
        sim.slots[2] = InventorySlot(ItemId.GOLD_INGOT, 4)
        sim.redstoneAndUtilitySystem.handleChestTransferSlot(fromChest = false, slotIndex = 2)
        sim.drops.clear()
        sim.worldInteractionSystem.finishBreakBlock(2, 1, 0, BlockId.CHEST)
        assertNull(sim.chestInventories[packed])
        assertTrue(sim.drops.any { it.itemId == ItemId.GOLD_INGOT && it.count == 4 })
        assertTrue(sim.drops.any { it.itemId == (BlockId.CHEST.toInt() and 0xFF) })
    }

    @Test
    fun signPersistsNormalizedThreeLineSixtyCharTextAndClearsOnBreak() {
        var signOpened = 0
        val sim = newSim(onOpenSign = { signOpened++ })
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.setBlock(3, 1, 0, BlockId.SIGN)
        val packed = GrowthNode.packCoord(3, 1, 0)

        sim.worldInteractionSystem.handlePlaceOrUse(
            0.5f, 2.5f, 0.5f, 1f, 0f, 0f,
            RaycastHit(3, 1, 0, -1, 0, 0, 2.0f),
        )
        assertEquals(1, signOpened)
        assertEquals(packed, sim.activeSignCoord)

        sim.redstoneAndUtilitySystem.updateSignText(packed, "Line1\nLine2\nLine3\nLine4Ignored")
        assertEquals("Line1\nLine2\nLine3", sim.redstoneAndUtilitySystem.getSignPreview(3, 1, 0))

        sim.redstoneAndUtilitySystem.updateSignText(packed, "A".repeat(80))
        assertEquals(60, sim.redstoneAndUtilitySystem.getSignPreview(3, 1, 0).length)

        sim.worldInteractionSystem.finishBreakBlock(3, 1, 0, BlockId.SIGN)
        assertEquals("", sim.redstoneAndUtilitySystem.getSignPreview(3, 1, 0))
    }

    @Test
    fun doorsRedstoneNetworkAndTntBlastWorkAndProtectCore() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.world.clear()
        for (x in -6..8) for (z in -6..6) sim.world.setBlock(x, 0, z, BlockId.STONE)

        // Wood Door toggles freely
        sim.world.setBlock(2, 1, 0, BlockId.WOOD_DOOR)
        assertFalse(sim.redstoneAndUtilitySystem.isDoorOpen(2, 1, 0))
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, RaycastHit(2, 1, 0, -1, 0, 0, 1.5f))
        assertTrue(sim.redstoneAndUtilitySystem.isDoorOpen(2, 1, 0))

        // Iron Door ignores hand tap and obeys Lever + Redstone Wire 8-block BFS
        sim.world.setBlock(5, 1, 0, BlockId.IRON_DOOR)
        sim.world.setBlock(4, 1, 0, BlockId.REDSTONE_WIRE)
        sim.world.setBlock(3, 1, 0, BlockId.LEVER)
        sim.worldPersistenceSystem.rebuildTrackedWorldBlocks()
        sim.redstoneAndUtilitySystem.recomputeRedstoneNetwork()
        assertFalse(sim.redstoneAndUtilitySystem.isDoorOpen(5, 1, 0))

        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, RaycastHit(3, 1, 0, -1, 0, 0, 2.0f))
        assertTrue(sim.redstoneAndUtilitySystem.isDoorOpen(5, 1, 0))
        assertTrue(GrowthNode.packCoord(4, 1, 0) in sim.poweredCoords)

        // Toggle Lever OFF closes Iron Door again
        sim.redstoneAndUtilitySystem.toggleLever(3, 1, 0)
        assertFalse(sim.redstoneAndUtilitySystem.isDoorOpen(5, 1, 0))

        // TNT ignited by Redstone Torch blasts crater, chain-ignites adjacent TNT, and protects (0,0,0) Core
        sim.world.setBlock(0, 0, 0, BlockId.GRASS) // Core block
        sim.world.setBlock(-1, 1, 0, BlockId.STONE)
        sim.world.setBlock(0, 1, 1, BlockId.STONE)
        sim.world.setBlock(1, 1, 0, BlockId.TNT)
        sim.world.setBlock(2, 1, 0, BlockId.TNT)
        sim.world.setBlock(0, 1, 0, BlockId.REDSTONE_TORCH)
        sim.worldPersistenceSystem.rebuildTrackedWorldBlocks()
        sim.redstoneAndUtilitySystem.recomputeRedstoneNetwork()
        assertTrue(sim.primedTnts.isNotEmpty())

        repeat(45) { sim.redstoneAndUtilitySystem.updatePrimedTnts(0.1f) }
        // Core must survive blast
        assertEquals(BlockId.GRASS, sim.world.getBlock(0, 0, 0))
        // Neighbor stone/TNT destroyed & chain-detonated
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 1, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 1, 1))
    }

    @Test
    fun slimeBounceLadderJukeboxBookshelfAndPaintingPoolWork() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.clear()
        for (x in -3..3) for (z in -3..3) sim.world.setBlock(x, 0, z, BlockId.STONE)

        // Slime bounce cancels fall damage & rebounds; Sneak dampens
        sim.world.setBlock(0, 0, 0, BlockId.SLIME_BLOCK)
        sim.playerX = 0.5f; sim.playerY = 9.0f; sim.playerZ = 0.5f
        sim.velY = -12f
        sim.onGround = false
        sim.input.isSneaking = false
        sim.health = 20f
        var rebounded = false
        for (step in 0 until 60) {
            sim.physicsSystem.updatePlayerPhysics(0.02f)
            if (sim.velY > 4f) {
                rebounded = true
                break
            }
        }
        assertTrue("Slime should rebound upward without fall damage", rebounded)
        assertEquals(20f, sim.health, 0.01f)

        // Ladder allows climbing and clears fall damage
        sim.world.setBlock(2, 1, 0, BlockId.LADDER)
        sim.world.setBlock(2, 2, 0, BlockId.LADDER)
        sim.playerX = 2.5f; sim.playerY = 1.2f; sim.playerZ = 0.5f
        sim.input.jumpHeld = true
        sim.physicsSystem.updatePlayerPhysics(0.05f)
        assertTrue("Should climb upward on ladder", sim.velY > 2.5f)
        sim.input.jumpHeld = false

        // Jukebox cycles tracks 1..5 -> Stop
        sim.world.setBlock(-1, 1, 0, BlockId.JUKEBOX)
        sim.redstoneAndUtilitySystem.cycleJukeboxTrack(-1, 1, 0)
        assertEquals(1, sim.activeJukeboxTrack)
        repeat(4) { sim.redstoneAndUtilitySystem.cycleJukeboxTrack(-1, 1, 0) }
        assertEquals(5, sim.activeJukeboxTrack)
        sim.redstoneAndUtilitySystem.cycleJukeboxTrack(-1, 1, 0)
        assertEquals(0, sim.activeJukeboxTrack)

        // Bookshelves reduce enchant roll cost and improve rare enchant odds
        val baseCost = ProgressionRegistry.enchantRollCosts(0).first().count
        for (i in 0 until 6) {
            sim.world.setBlock(-3 + i, 1, 2, BlockId.BOOKSHELF)
        }
        sim.worldPersistenceSystem.rebuildTrackedWorldBlocks()
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        assertEquals(6, sim.redstoneAndUtilitySystem.countNearbyBookshelves())
        val discountedCost = ProgressionRegistry.enchantRollCosts(6).first().count
        assertTrue("Bookshelves should discount roll cost ($discountedCost < $baseCost)", discountedCost < baseCost)

        // Painting craft yields a random variant (350..361), placing saves state, breaking drops matching variant
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        InventoryOps.addItem(sim.slots, ItemId.PAPER, 9)
        sim.progressionAndLootSystem.handleCraft("painting", com.example.game.core.CraftStation.WORKBENCH)
        val craftedSlot = sim.slots.first { !it.isEmpty }
        assertTrue(craftedSlot.itemId in ItemId.PAINTING_POOL_START until (ItemId.PAINTING_POOL_START + ItemId.PAINTING_POOL_COUNT))
        val expectedVariant = ItemRegistry.paintingVariantForItemId(craftedSlot.itemId)
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(BlockId.AIR.toInt(), 0) // clear then put in 0
        sim.slots[0] = craftedSlot
        sim.world.setBlock(0, 1, -2, BlockId.STONE)
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 0f, 0f, -1f, RaycastHit(0, 1, -2, 0, 0, 1, 2.0f))
        assertEquals(BlockId.PAINTING, sim.world.getBlock(0, 1, -1))
        assertEquals(expectedVariant, sim.blockStates[GrowthNode.packCoord(0, 1, -1)])
        sim.drops.clear()
        sim.worldInteractionSystem.finishBreakBlock(0, 1, -1, BlockId.PAINTING)
        assertTrue(sim.drops.any { it.itemId == craftedSlot.itemId })
    }

    @Test
    fun fishingRodCompassAndSnowballMechanicsWork() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.clear()
        for (x in -4..4) for (z in -4..4) sim.world.setBlock(x, 0, z, BlockId.STONE)
        for (x in -1..1) for (z in -3..-1) sim.world.setBlock(x, 0, z, BlockId.WATER)

        // Compass visible when in hotbar and cycles Core -> Altar -> Portal
        assertFalse(sim.redstoneAndUtilitySystem.compassHudState().visible)
        sim.slots[1] = InventorySlot(ItemId.COMPASS, 1)
        assertTrue(sim.redstoneAndUtilitySystem.compassHudState().visible)
        assertEquals(CompassTarget.CORE, sim.compassTarget)
        sim.selectedHotbarIndex = 1
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2f, 0.5f, 0f, 0f, -1f, null)
        assertEquals(CompassTarget.ALTAR, sim.compassTarget)
        sim.redstoneAndUtilitySystem.cycleCompassTarget()
        assertEquals(CompassTarget.PORTAL, sim.compassTarget)

        // Fishing Rod cast -> splash -> bite window -> reel catch
        sim.slots[0] = InventorySlot(ItemId.FISHING_ROD, 1, durability = 64)
        sim.selectedHotbarIndex = 0
        sim.redstoneAndUtilitySystem.castOrReelFishingRod(0.5f, 2.2f, 0.5f, 0f, -0.55f, -0.8f)
        assertNotNull(sim.fishingBobber)
        assertEquals(FishingStateKind.CAST, sim.redstoneAndUtilitySystem.fishingHudState().state)

        // Step until bobber splashes into water pond, then fast-forward waitTimer to trigger bite
        repeat(60) { sim.redstoneAndUtilitySystem.updateFishingBobber(0.02f) }
        assertTrue(sim.fishingBobber!!.inWater)
        sim.fishingBobber!!.waitTimer = 0.01f
        sim.redstoneAndUtilitySystem.updateFishingBobber(0.05f)
        assertEquals(FishingStateKind.BITE, sim.redstoneAndUtilitySystem.fishingHudState().state)

        val beforeXp = sim.xp
        sim.redstoneAndUtilitySystem.castOrReelFishingRod(0.5f, 2.2f, 0.5f, 0f, 0f, -1f)
        assertNull(sim.fishingBobber)
        assertTrue("Reeling bite should grant XP", sim.xp > beforeXp)
        assertEquals(63, sim.slots[0].durability)

        // Snowball deals extra bonus damage to Blaze/Cinder Warlord boss
        val blazeBossDef = ProgressionRegistry.bosses[3] // Blaze / Cinder Warlord
        val boss = ActiveBossState(blazeBossDef, x = 0.5f, y = 1.0f, z = -4.0f, yaw = 0f, hp = blazeBossDef.maxHp)
        sim.activeBoss = boss
        sim.slots[2] = InventorySlot(ItemId.SNOWBALL, 4)
        sim.selectedHotbarIndex = 2
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.0f, 0.5f, 0f, -0.05f, -1f, null)
        assertEquals(3, sim.slots[2].count)
        assertTrue(sim.projectiles.single().isSnowball)
        repeat(40) { sim.combatAndAiSystem.updateProjectilesAndShockwaves(0.02f) }
        assertTrue("Snowball should deal heavy bonus damage vs Cinder Warlord", blazeBossDef.maxHp - boss.hp >= 4.0f)
    }

    @Test
    fun biomePhysicsIceMagmaStairsWoolSculkCoralPumpkinAndBoneMealWork() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.clear()
        for (x in -6..10) for (z in -6..10) sim.world.setBlock(x, 0, z, BlockId.STONE)

        // Ice tiers boost move speed
        for (z in -6..10) sim.world.setBlock(0, 0, z, BlockId.BLUE_ICE)
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        sim.onGround = true
        sim.input.isSneaking = false
        sim.input.moveY = 1f
        repeat(15) { sim.physicsSystem.updatePlayerPhysics(0.05f) }
        val blueSpeed = kotlin.math.abs(sim.velZ)
        assertTrue("Blue ice should boost speed above standard 4.9f, got $blueSpeed", blueSpeed > 5.2f)
        sim.input.moveY = 0f; sim.velX = 0f; sim.velZ = 0f

        // Magma damages standing player but is safe when sneaking
        sim.world.setBlock(2, 0, 2, BlockId.MAGMA)
        sim.playerX = 2.5f; sim.playerY = 1.0f; sim.playerZ = 2.5f
        sim.onGround = true
        sim.invulnTimer = 0f
        sim.health = 20f
        sim.input.isSneaking = false
        sim.physicsSystem.updatePlayerPhysics(0.02f)
        assertTrue("Magma should hurt standing player", sim.health < 20f)
        val afterMagma = sim.health
        sim.invulnTimer = 0f
        sim.input.isSneaking = true
        sim.physicsSystem.updatePlayerPhysics(0.02f)
        assertEquals(afterMagma, sim.health, 0.001f)
        sim.input.isSneaking = false

        // Smooth step-up climbs Stone Slab (0.5f) and Wood Stairs (1.0f) without jumping or autoJump
        sim.autoJump = false
        sim.world.setBlock(4, 1, 0, BlockId.STONE_SLAB)
        sim.playerX = 3.85f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        sim.velX = 5.0f; sim.velY = 0f; sim.onGround = true
        sim.input.moveX = 0f; sim.input.moveY = 0f
        sim.physicsSystem.updatePlayerPhysics(0.04f)
        assertTrue("Should smoothly step onto slab/stairs (y=${sim.playerY})", sim.playerY >= 1.45f)

        // Wool cushions 80% of fall damage
        sim.world.setBlock(6, 0, 0, BlockId.WOOL_WHITE)
        sim.playerX = 6.5f; sim.playerY = 13.0f; sim.playerZ = 0.5f
        sim.velX = 0f; sim.velY = -12f; sim.onGround = false
        sim.health = 20f; sim.invulnTimer = 0f
        repeat(60) {
            sim.physicsSystem.updatePlayerPhysics(0.02f)
            if (sim.onGround) return@repeat
        }
        val woolDmg = 20f - sim.health
        assertTrue("Wool should reduce 9.5+ fall dmg down to ~1.9 (got $woolDmg)", woolDmg in 0.5f..3.2f)

        // Coral stays hydrated next to water, dries out to Dead Coral after 12s without water
        sim.world.setBlock(0, 1, 4, BlockId.CORAL)
        sim.world.setBlock(1, 1, 4, BlockId.WATER)
        sim.world.setBlock(4, 1, 4, BlockId.CORAL)
        sim.worldPersistenceSystem.rebuildTrackedWorldBlocks()
        repeat(26) { sim.redstoneAndUtilitySystem.updateCoralDryoutAndJukebox(0.5f) }
        assertEquals(BlockId.CORAL, sim.world.getBlock(0, 1, 4))
        assertEquals(BlockId.DEAD_CORAL, sim.world.getBlock(4, 1, 4))

        // Sculk pulses teal particles when nearby block breaks
        sim.world.setBlock(-2, 1, 4, BlockId.SCULK)
        sim.world.setBlock(-1, 1, 4, BlockId.STONE)
        sim.worldPersistenceSystem.rebuildTrackedWorldBlocks()
        sim.particles.clear()
        sim.worldInteractionSystem.finishBreakBlock(-1, 1, 4, BlockId.STONE)
        assertTrue("Expected Sculk pulse particles", sim.particles.size >= 6)

        // Shears carve Pumpkin -> Carved Pumpkin (wearable helmet & Jack-o'-Lantern recipe)
        sim.world.setBlock(-3, 1, 0, BlockId.PUMPKIN)
        sim.slots[0] = InventorySlot(ItemId.SHEARS, 1, durability = 100)
        sim.selectedHotbarIndex = 0
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, -1f, 0f, 0f, RaycastHit(-3, 1, 0, 1, 0, 0, 2.0f))
        assertEquals(BlockId.CARVED_PUMPKIN, sim.world.getBlock(-3, 1, 0))
        assertEquals(ArmorSlot.HELMET, ItemRegistry.get(BlockId.CARVED_PUMPKIN.toInt() and 0xFF)!!.armorSlot)

        // Bone Meal blooms Grass surface into flowers/ferns/short grass
        sim.world.setBlock(8, 0, 8, BlockId.GRASS)
        sim.world.setBlock(8, 1, 8, BlockId.AIR)
        sim.slots[0] = InventorySlot(ItemId.BONE_MEAL, 3)
        sim.selectedHotbarIndex = 0
        assertTrue(sim.farmingAndFireSystem.tryApplyBoneMeal(8, 0, 8, roll = 0.05f))
        val bloomed = sim.world.getBlock(8, 1, 8)
        assertTrue(bloomed in listOf(BlockId.SHORT_GRASS, BlockId.FERN, BlockId.POPPY, BlockId.DANDELION))
    }

    @Test
    fun copperAndDragonscaleGearAndUnobstructedDownwardWaterfallWork() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()

        // Copper tools & Dragonblade craft cleanly
        InventoryOps.addItem(sim.slots, ItemId.COPPER_INGOT, 3)
        InventoryOps.addItem(sim.slots, ItemId.STICK, 2)
        sim.progressionAndLootSystem.handleCraft("copper_pick", com.example.game.core.CraftStation.WORKBENCH)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.COPPER_PICKAXE))

        InventoryOps.addItem(sim.slots, ItemId.DRAGON_SCALE, 3)
        InventoryOps.addItem(sim.slots, ItemId.VOID_SHARD, 2)
        InventoryOps.addItem(sim.slots, ItemId.STICK, 1)
        sim.progressionAndLootSystem.handleCraft("dragon_sword", com.example.game.core.CraftStation.WORKBENCH)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.DRAGON_SWORD))
        assertTrue(ToolTier.DRAGON.swordDmg > ToolTier.VOID.swordDmg)

        // Downward unobstructed water flow: source at (0, 6, 0) in open air falls straight down
        // to WORLD_MIN_Y without mid-air horizontal fanning, and spreads horizontally upon hitting a basin!
        sim.world.clear()
        // Lower 3x3 stone catch basin at y = 2 so water falls 6 -> 5 -> 4 -> 3 and spreads on y = 3
        for (x in -2..2) for (z in -2..2) sim.world.setBlock(x, 2, z, BlockId.STONE)
        sim.world.setBlock(0, 6, 0, BlockId.WATER)
        sim.waterFlowSystem.registerWaterSource(0, 6, 0)
        repeat(45) { sim.waterFlowSystem.updateWaterFlow(GameSimulation.WATER_SPREAD_INTERVAL + 0.01f) }

        // Straight vertical column 6..3 filled
        for (y in 3..6) assertEquals(BlockId.WATER, sim.world.getBlock(0, y, 0))
        // Zero mid-air horizontal fanning at y = 5 or y = 4
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 5, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(1, 4, 0))
        // Horizontal spread on landing basin at y = 3, then falls off edge at x = 3 straight down!
        assertEquals(BlockId.WATER, sim.world.getBlock(1, 3, 0))
        assertEquals(BlockId.WATER, sim.world.getBlock(2, 3, 0))
        assertEquals(BlockId.WATER, sim.world.getBlock(3, 3, 0))
        assertEquals(BlockId.WATER, sim.world.getBlock(3, 0, 0))
        assertEquals(BlockId.WATER, sim.world.getBlock(3, WorldGrid.WORLD_MIN_Y, 0))
        // No horizontal fanning over bottom void boundary
        assertEquals(BlockId.AIR, sim.world.getBlock(4, WorldGrid.WORLD_MIN_Y, 0))

        // Removing source dries the entire 3D waterfall cleanly
        sim.world.setBlock(0, 6, 0, BlockId.AIR)
        sim.waterFlowSystem.reconcileWaterFlow(allowResumeExpand = false)
        assertEquals(BlockId.AIR, sim.world.getBlock(0, 4, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(2, 3, 0))
        assertEquals(BlockId.AIR, sim.world.getBlock(3, WorldGrid.WORLD_MIN_Y, 0))
        assertTrue(sim.flowingWater.isEmpty())
    }

    @Test
    fun spawnedAndElevatedAnimalsSettleAndRoamAcrossIslandBlocks() {
        val sim = newSim()
        sim.worldPersistenceSystem.initNewWorld(WorldMode.FORGIVING, saveNow = false)
        sim.world.clear()
        for (x in -4..4) for (z in -4..4) sim.world.setBlock(x, 0, z, BlockId.GRASS)
        // Add a raised 1-block step on one side to verify step-up traversal
        for (z in -2..2) sim.world.setBlock(2, 1, z, BlockId.OAK_PLANKS)

        // Simulate both a freshly spawned cow (y=1.0) and a legacy-hovering sheep (y=1.15)
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 0.5f, 1.0f, 0.5f)
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.SHEEP, 0.5f, 1.15f, -0.5f)

        repeat(240) { sim.combatAndAiSystem.updateAnimals(0.05f) } // 12 simulated seconds

        val cow = sim.animals[0]
        val sheep = sim.animals[1]
        val cowDist = kotlin.math.hypot((cow.x - 0.5f).toDouble(), (cow.z - 0.5f).toDouble())
        val sheepDist = kotlin.math.hypot((sheep.x - 0.5f).toDouble(), (sheep.z + 0.5f).toDouble())

        assertTrue("Expected cow to roam off spawn block, moved $cowDist", cowDist > 0.6)
        assertTrue("Expected legacy-hovering sheep to settle and roam, moved $sheepDist", sheepDist > 0.6)
        assertTrue("Sheep should settle onto surface y=1.0 or 2.0, got ${sheep.y}", sheep.y == 1.0f || sheep.y == 2.0f)
        assertTrue("Animals should animate walk phase", cow.animPhase > 0.5f && sheep.animPhase > 0.5f)
    }

    @Test
    fun portableBackupCodecRoundTripsFullSaveSnapshot() {
        var captured: SaveSnapshot? = null
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = ProceduralAudioEngine().also { it.enabled = false },
            onHudUpdate = {},
            onRequestSave = { captured = it },
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.CLASSIC, saveNow = false)
        sim.blocksMined = 321
        sim.phaseIndex = 4
        sim.discoveredBiomesMask = com.example.game.core.BiomeKind.PLAINS_MEADOW.bitMask or
            com.example.game.core.BiomeKind.DESERT_OASIS.bitMask
        sim.seedBagDuplicateStreak = 2
        sim.placedBiomes.add(
            com.example.game.core.BiomeRegion(
                kind = com.example.game.core.BiomeKind.PLAINS_MEADOW,
                minX = 9,
                maxX = 17,
                minY = -4,
                maxY = 5,
                minZ = -4,
                maxZ = 4,
                facingDx = 1,
                facingDz = 0,
            ),
        )
        sim.world.setBlock(3, 1, 2, BlockId.CHEST)
        val chestPacked = GrowthNode.packCoord(3, 1, 2)
        sim.chestInventories[chestPacked] = Array(18) { i ->
            if (i == 0) InventorySlot(ItemId.DRAGON_SCALE, 5) else InventorySlot()
        }
        sim.world.setBlock(4, 1, 2, BlockId.SIGN)
        sim.signTexts[GrowthNode.packCoord(4, 1, 2)] = "Sky Farm\nNorth"
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 0.5f, 1.0f, 0.5f)
        sim.flushSaveNow()

        val snap = captured!!
        val bytes = WorldBackupCodec.encode(snap, savedAtMs = 123456789L)
        val decoded = WorldBackupCodec.decode(bytes)

        assertEquals(123456789L, decoded.summary.savedAtMs)
        assertEquals(WorldMode.CLASSIC, decoded.payload.meta.worldMode)
        assertEquals(321, decoded.payload.meta.blocksMined)
        assertEquals(4, decoded.payload.meta.phaseIndex)
        assertEquals(2, decoded.summary.discoveredBiomeCount)
        assertEquals(sim.discoveredBiomesMask, decoded.payload.meta.discoveredBiomesMask)
        assertEquals(2, decoded.payload.meta.seedBagDuplicateStreak)
        assertEquals(1, decoded.payload.meta.placedBiomes.size)
        assertFalse(decoded.payload.isNewWorld)
        assertEquals(1, decoded.payload.animals.size)
        assertEquals("Sky Farm\nNorth", decoded.payload.signTexts.first { it.packedCoord == GrowthNode.packCoord(4, 1, 2) }.text)
        assertEquals(ItemId.DRAGON_SCALE, decoded.payload.chestSlots.first { it.packedCoord == chestPacked }.itemId)

        val restoredSim = newSim()
        restoredSim.worldPersistenceSystem.applyLoadedWorld(decoded.payload)
        assertEquals(321, restoredSim.blocksMined)
        assertEquals(sim.discoveredBiomesMask, restoredSim.discoveredBiomesMask)
        assertEquals(2, restoredSim.seedBagDuplicateStreak)
        assertEquals(1, restoredSim.placedBiomes.size)
        assertEquals(BlockId.CHEST, restoredSim.world.getBlock(3, 1, 2))
        assertEquals(5, restoredSim.chestInventories[chestPacked]!![0].count)
    }

    @Test
    fun externalBackupCandidateMatcherHandlesSafBinAndDuplicateNames() {
        assertTrue(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("voidcraft_save.vcraft", "application/vnd.voidcraft.save"))
        assertTrue(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("voidcraft_save.vcraft.bin", "application/octet-stream"))
        assertTrue(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("voidcraft_save.vcraft (1).bin", "application/octet-stream"))
        assertTrue(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("voidcraft_w_a1b2c3d4.vcraft", "application/vnd.voidcraft.save"))
        assertTrue(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("my_backup.vcraft", null))
        assertFalse(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("voidcraft_save.vcraft", android.provider.DocumentsContract.Document.MIME_TYPE_DIR))
        assertFalse(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName("notes.txt", "text/plain"))
        assertFalse(com.example.game.data.ExternalBackupManager.isCandidateBackupFileName(null, "application/octet-stream"))
    }

    @Test
    fun worldNameGeneratorProducesDistinctAdjectiveVerbNamesAndAvoidsRepeats() {
        val gen = com.example.game.core.WorldNameGenerator
        val totalCombinations = gen.ADJECTIVES.size * gen.VERBS.size
        assertTrue("Expected large Adjective x Verb pool (>10,000), got $totalCombinations", totalCombinations > 10_000)

        val adjSet = gen.ADJECTIVES.toSet()
        val verbSet = gen.VERBS.toSet()
        val generated = LinkedHashSet<String>()
        val history = mutableListOf<String>()

        repeat(500) {
            val name = gen.generateUnique(existingNames = history)
            val parts = name.split(' ')
            assertEquals("Expected exact 'Adjective Verb' format, got '$name'", 2, parts.size)
            assertTrue("Adjective '${parts[0]}' not in pool", parts[0] in adjSet)
            assertTrue("Verb '${parts[1]}' not in pool", parts[1] in verbSet)
            assertTrue("Generated duplicate world name: '$name'", generated.add(name))
            history.add(name)
        }

        // Case-insensitive collision exclusion
        val forbidden = listOf("crimson soar")
        val after = gen.resolveName("   ", forbidden)
        assertFalse(after.equals("Crimson Soar", ignoreCase = true))

        // Explicit custom name preserved & trimmed
        assertEquals("Sky Base", gen.resolveName("  Sky   Base  ", history))
    }

    @Test
    fun portableBackupCodecSupportsV3MultiSlotPerSlotFileNamesAndV2Remap() {
        assertEquals("voidcraft_save.vcraft", WorldBackupCodec.backupFileNameForSlot(com.example.game.core.WorldMetaData.DEFAULT_SLOT_ID))
        assertEquals("voidcraft_w_abc123.vcraft", WorldBackupCodec.backupFileNameForSlot("w_abc123"))

        var captured: SaveSnapshot? = null
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = ProceduralAudioEngine().also { it.enabled = false },
            onHudUpdate = {},
            onRequestSave = { captured = it },
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(
            mode = WorldMode.FORGIVING,
            saveNow = true,
            slotId = "w_abc123",
            worldName = "Astral Forge",
        )
        val encoded = WorldBackupCodec.encode(captured!!, savedAtMs = 424242L)
        val decoded = WorldBackupCodec.decode(encoded)

        assertEquals("w_abc123", decoded.summary.slotId)
        assertEquals("Astral Forge", decoded.summary.worldName)
        assertEquals("w_abc123", decoded.payload.meta.slotId)
        assertEquals("Astral Forge", decoded.payload.meta.worldName)

        // Synthetic v2 payload with legacy 18 chunks maps chunk 4 -> centered chunk index cleanly
        val v2Out = java.io.ByteArrayOutputStream()
        val header = java.io.DataOutputStream(v2Out)
        header.writeInt(0x56435356)
        header.writeInt(2)
        header.writeLong(777L)
        header.flush()
        java.util.zip.GZIPOutputStream(v2Out).use { gz ->
            val d = java.io.DataOutputStream(gz)
            d.writeUTF(WorldMode.CLASSIC.name)
            d.writeInt(88) // blocksMined
            d.writeInt(1) // phaseIndex
            d.writeInt(2) // legacy islandTier
            d.writeFloat(0.22f); d.writeFloat(10f)
            d.writeFloat(0.5f); d.writeFloat(1.05f); d.writeFloat(1.35f)
            d.writeFloat(0f); d.writeFloat(-18f)
            d.writeFloat(20f); d.writeFloat(20f); d.writeFloat(20f)
            d.writeInt(0); d.writeInt(1); d.writeInt(0)
            d.writeUTF("FIRST_PERSON")
            d.writeBoolean(true); d.writeFloat(0.24f); d.writeFloat(72f)
            d.writeBoolean(true); d.writeBoolean(false)
            d.writeInt(BlockId.GRASS.toInt())
            d.writeBoolean(false); d.writeInt(0); d.writeBoolean(false)
            d.writeInt(0); d.writeLong(0L)
            d.writeUTF(""); d.writeInt(0); d.writeFloat(0f)
            d.writeFloat(0f); d.writeFloat(0f); d.writeFloat(0f)
            d.writeInt(18) // legacy 18 chunks
            for (idx in 0 until 18) {
                val voxels = ByteArray(WorldGrid.VOXELS_PER_CHUNK)
                if (idx == 4) {
                    // Origin (0,0,0) inside legacy 3x2x3 chunk 4 is local (8, 12, 8)
                    val localIdx = (12 * 16 + 8) * 16 + 8
                    voxels[localIdx] = BlockId.DIAMOND_ORE
                }
                d.writeInt(idx)
                d.writeInt(voxels.size)
                d.write(voxels)
            }
            d.writeInt(0) // slots
            d.writeInt(0) // bosses
            d.writeInt(0) // animals
            d.writeInt(0) // growth
            d.writeInt(0) // water
            d.writeInt(0) // farmland
            d.writeInt(0) // fire
            d.writeInt(0) // chest
            d.writeInt(0) // sign
            d.writeInt(0) // blockstates
            d.writeUTF("w_legacy")
            d.writeUTF("Ancient Vault")
            d.flush()
        }
        val decodedV2 = WorldBackupCodec.decode(v2Out.toByteArray())
        assertEquals("w_legacy", decodedV2.summary.slotId)
        assertEquals("Ancient Vault", decodedV2.summary.worldName)
        assertEquals(0, decodedV2.summary.discoveredBiomeCount)
        assertEquals(WorldGrid.TOTAL_CHUNKS, decodedV2.snapshot.chunks.size)
        val restoredGrid = WorldGrid()
        for ((idx, voxels) in decodedV2.payload.chunks) {
            voxels.copyInto(restoredGrid.chunks[idx])
        }
        assertEquals(BlockId.DIAMOND_ORE, restoredGrid.getBlock(0, 0, 0))
    }
}
