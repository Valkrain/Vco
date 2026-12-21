package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BlockStateSave
import com.example.game.core.BossProgressRecord
import com.example.game.core.CameraMode
import com.example.game.core.ChestSlotSave
import com.example.game.core.FarmlandDryTimerSave
import com.example.game.core.FireTimerSave
import com.example.game.core.GrowthNodeSave
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.SaveSnapshot
import com.example.game.core.SignTextSave
import com.example.game.core.ToolEnchant
import com.example.game.core.WaterFlowSave
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.data.VoidCraftDatabase
import com.example.game.data.WorldMetaEntity
import com.example.game.data.WorldSaveRepository
import com.example.game.sim.GrowthNode
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36]) // Keep pinned to 36; Robolectric 4.16.1 does not support API 37
class WorldSaveDatabaseRobolectricTest {

    private lateinit var db: VoidCraftDatabase
    private lateinit var repository: WorldSaveRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, VoidCraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = WorldSaveRepository(db.worldSaveDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun buildSampleSnapshot(): SaveSnapshot {
        val world = WorldGrid()
        world.generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING)
        world.setBlock(2, 0, 2, BlockId.FARMLAND)
        world.setBlock(3, 1, 3, BlockId.FIRE)
        world.setBlock(1, 1, 0, BlockId.CHEST)
        world.setBlock(-1, 1, 0, BlockId.SIGN)
        world.setBlock(0, 1, 1, BlockId.PAINTING)

        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.DIAMOND_PICKAXE, 1, durability = 200, enchant = ToolEnchant.SILK_TOUCH)
        slots[1] = InventorySlot(ItemId.MILK_BUCKET, 1)

        val fireCoord = GrowthNode.packCoord(3, 1, 3)
        val farmlandCoord = GrowthNode.packCoord(2, 0, 2)
        val growthCoord = GrowthNode.packCoord(1, 1, 1)
        val waterCoord = GrowthNode.packCoord(-1, 1, 0)
        val chestCoord = GrowthNode.packCoord(1, 1, 0)
        val signCoord = GrowthNode.packCoord(-1, 1, 0)
        val paintingCoord = GrowthNode.packCoord(0, 1, 1)

        return SaveSnapshot(
            meta = WorldMetaData(
                worldMode = WorldMode.CLASSIC,
                blocksMined = 321,
                phaseIndex = 2,
                islandTier = 1,
                dayTime = 0.64f,
                worldTime = 412.5f,
                playerX = 1.5f,
                playerY = 2.0f,
                playerZ = -1.5f,
                yaw = 90f,
                pitch = -12f,
                health = 14.5f,
                maxHealth = 22f,
                hunger = 17f,
                xp = 25,
                level = 3,
                selectedHotbarIndex = 4,
                cameraMode = CameraMode.THIRD_PERSON,
                burnTimer = 5.25f,
                poisonTimer = 3.75f,
                slowTimer = 1.5f,
            ),
            chunks = Array(WorldGrid.TOTAL_CHUNKS) { i -> world.chunks[i].copyOf() },
            slots = slots,
            bossProgress = List(5) { id -> BossProgressRecord(id, defeatCount = if (id == 0) 2 else 0, trophyUnlocked = id == 0) },
            animals = listOf(PassiveAnimalSave(1, AnimalKind.COW.name, 1.5f, 1.0f, 1.5f, 45f, 12f, 20f)),
            growthNodes = listOf(GrowthNodeSave(growthCoord, BlockId.WHEAT_1.toInt(), 9.5f)),
            waterFlow = listOf(WaterFlowSave(waterCoord, isSource = true, wave = 2)),
            farmlandDryTimers = listOf(FarmlandDryTimerSave(farmlandCoord, 14.0f)),
            fireTimers = listOf(FireTimerSave(fireCoord, 8.75f)),
            chestSlots = listOf(ChestSlotSave(chestCoord, 2, ItemId.COPPER_INGOT, 12, 0, 0)),
            signTexts = listOf(SignTextSave(signCoord, "Sky Base\nNorth Farm")),
            blockStates = listOf(BlockStateSave(paintingCoord, 7)),
        )
    }

    @Test
    fun saveAndLoadRoundTripPreservesAllTablesFireTimersAndStatusDebuffs() = runTest {
        val snapshot = buildSampleSnapshot()
        repository.saveWorld(snapshot)

        val loaded = repository.loadWorld()
        assertFalse(loaded.isNewWorld)
        assertEquals(WorldMode.CLASSIC, loaded.meta.worldMode)
        assertEquals(321, loaded.meta.blocksMined)
        assertEquals(412.5f, loaded.meta.worldTime, 0.001f)
        assertEquals(4, loaded.meta.selectedHotbarIndex)
        assertEquals(5.25f, loaded.meta.burnTimer, 0.001f)
        assertEquals(3.75f, loaded.meta.poisonTimer, 0.001f)
        assertEquals(1.5f, loaded.meta.slowTimer, 0.001f)

        assertEquals(WorldGrid.TOTAL_CHUNKS, loaded.chunks.size)
        assertEquals(ItemId.DIAMOND_PICKAXE, loaded.slots.first { it.first == 0 }.second.itemId)
        assertEquals(ToolEnchant.SILK_TOUCH, loaded.slots.first { it.first == 0 }.second.enchant)
        assertEquals(2, loaded.bossProgress[0].defeatCount)
        assertEquals(1, loaded.animals.size)
        assertEquals(1, loaded.growthNodes.size)
        assertEquals(1, loaded.waterFlow.size)
        assertEquals(14.0f, loaded.farmlandDryTimers.single().elapsedSeconds, 0.001f)
        assertEquals(8.75f, loaded.fireTimers.single().elapsedSeconds, 0.001f)
        assertEquals(ItemId.COPPER_INGOT, loaded.chestSlots.single().itemId)
        assertEquals(12, loaded.chestSlots.single().count)
        assertEquals("Sky Base\nNorth Farm", loaded.signTexts.single().text)
        assertEquals(7, loaded.blockStates.single().state)
    }

    @Test
    fun clearAllWipesAllTwelveTablesAtomically() = runTest {
        repository.saveWorld(buildSampleSnapshot())
        repository.clearAll()

        val dao = db.worldSaveDao()
        assertNull(dao.getMeta())
        assertTrue(dao.getAllChunks().isEmpty())
        assertTrue(dao.getAllSlots().isEmpty())
        assertTrue(dao.getAllBossProgress().isEmpty())
        assertTrue(dao.getAllAnimals().isEmpty())
        assertTrue(dao.getAllGrowthNodes().isEmpty())
        assertTrue(dao.getAllWaterFlow().isEmpty())
        assertTrue(dao.getAllFarmlandDryTimers().isEmpty())
        assertTrue(dao.getAllFireTimers().isEmpty())
        assertTrue(dao.getAllChestSlots().isEmpty())
        assertTrue(dao.getAllSignTexts().isEmpty())
        assertTrue(dao.getAllBlockStates().isEmpty())
        assertTrue(repository.loadWorld().isNewWorld)
    }

    @Test
    fun loadWorldClampsCorruptedDatabaseRowSafely() = runTest {
        val dao = db.worldSaveDao()
        dao.upsertMeta(
            WorldMetaEntity(
                id = 0,
                worldModeName = "INVALID_MODE",
                blocksMined = -99,
                phaseIndex = 42,
                islandTier = 99,
                dayTime = Float.POSITIVE_INFINITY,
                worldTime = -10f,
                playerX = -999f,
                playerY = 999f,
                playerZ = Float.NEGATIVE_INFINITY,
                yaw = Float.POSITIVE_INFINITY,
                pitch = -200f,
                health = 0f,
                maxHealth = 99f,
                hunger = -5f,
                xp = -40,
                level = -1,
                selectedHotbarIndex = -4,
                cameraModeName = "BAD_CAM",
                autoJump = true,
                lookSensitivity = 10f,
                fov = 200f,
                soundEnabled = true,
                showFps = true,
                coreBlockId = 999,
                burnTimer = 99f,
                poisonTimer = -3f,
                slowTimer = Float.NEGATIVE_INFINITY,
                lastSavedAt = 1L,
            ),
        )

        val loaded = repository.loadWorld()
        assertEquals(WorldMode.FORGIVING, loaded.meta.worldMode)
        assertEquals(CameraMode.FIRST_PERSON, loaded.meta.cameraMode)
        assertEquals(0, loaded.meta.selectedHotbarIndex)
        assertEquals(0, loaded.meta.blocksMined)
        assertEquals(7, loaded.meta.phaseIndex)
        assertEquals(5, loaded.meta.islandTier)
        assertEquals(0.22f, loaded.meta.dayTime, 0.001f)
        assertEquals(0f, loaded.meta.worldTime, 0.001f)
        assertEquals(36f, loaded.meta.maxHealth, 0.001f)
        assertEquals(1f, loaded.meta.health, 0.001f)
        assertEquals(0f, loaded.meta.hunger, 0.001f)
        assertEquals(0, loaded.meta.xp)
        assertEquals(1, loaded.meta.level)
        assertEquals(0.7f, loaded.meta.lookSensitivity, 0.001f)
        assertEquals(95f, loaded.meta.fov, 0.001f)
        assertEquals(30f, loaded.meta.burnTimer, 0.001f)
        assertEquals(0f, loaded.meta.poisonTimer, 0.001f)
        assertEquals(0f, loaded.meta.slowTimer, 0.001f)
    }

    @Test
    fun multiSlotSaveSwitchRenameDeletePreserveOtherSlots() = runTest {
        val snapA = buildSampleSnapshot().let {
            it.copy(
                meta = it.meta.copy(
                    slotId = "w_alpha",
                    worldName = "Amber Forge",
                    blocksMined = 120,
                    worldMode = WorldMode.CLASSIC,
                ),
            )
        }
        val snapB = buildSampleSnapshot().let {
            it.copy(
                meta = it.meta.copy(
                    slotId = "w_beta",
                    worldName = "Cobalt Drift",
                    blocksMined = 480,
                    worldMode = WorldMode.FORGIVING,
                ),
            )
        }

        repository.saveWorld(snapA, makeActive = true)
        repository.saveWorld(snapB, makeActive = true)

        val slots = repository.getAllSlots()
        assertEquals(2, slots.size)
        val activeB = slots.first { it.slotId == "w_beta" }
        val inactiveA = slots.first { it.slotId == "w_alpha" }
        assertTrue(activeB.isActive)
        assertFalse(inactiveA.isActive)
        assertEquals(120, inactiveA.blocksMined)
        assertEquals(480, activeB.blocksMined)

        // Switching back to A loads A's progress without losing B
        val switchedToA = repository.switchToSlot("w_alpha")!!
        assertEquals("w_alpha", switchedToA.meta.slotId)
        assertEquals("Amber Forge", switchedToA.meta.worldName)
        assertEquals(120, switchedToA.meta.blocksMined)

        // Renaming active slot A updates both slot list and active world_meta
        assertTrue(repository.renameSlot("w_alpha", "Solar Spire"))
        val loadedAfterRename = repository.loadWorld()
        assertEquals("Solar Spire", loadedAfterRename.meta.worldName)
        assertEquals("Solar Spire", repository.getAllSlots().first { it.slotId == "w_alpha" }.worldName)

        // Deleting active slot A automatically switches cleanly to remaining slot B
        val fallback = repository.deleteSlot("w_alpha")!!
        assertEquals("w_beta", fallback.meta.slotId)
        assertEquals("Cobalt Drift", fallback.meta.worldName)
        assertEquals(480, fallback.meta.blocksMined)
        assertEquals(1, repository.getAllSlots().size)
    }
}
