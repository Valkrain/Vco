package com.example.game.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.game.core.BlockId
import com.example.game.core.BossProgressRecord
import com.example.game.core.CameraMode
import com.example.game.core.FarmlandDryTimerSave
import com.example.game.core.GrowthNodeSave
import com.example.game.core.InventorySlot
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.SaveSnapshot
import com.example.game.core.WaterFlowSave
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Entity(tableName = "world_meta")
data class WorldMetaEntity(
    @PrimaryKey val id: Int = 0,
    val worldModeName: String = WorldMode.FORGIVING.name,
    val blocksMined: Int,
    val phaseIndex: Int,
    val islandTier: Int,
    val dayTime: Float,
    val worldTime: Float = 0f,
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val yaw: Float,
    val pitch: Float,
    val health: Float,
    val maxHealth: Float,
    val hunger: Float,
    val xp: Int,
    val level: Int,
    val selectedHotbarIndex: Int,
    val cameraModeName: String,
    val autoJump: Boolean,
    val lookSensitivity: Float,
    val fov: Float,
    val soundEnabled: Boolean,
    val showFps: Boolean,
    val coreBlockId: Int,
    val portalUnlocked: Boolean = false,
    val portalEyesSocketed: Int = 0,
    val portalActive: Boolean = false,
    val dragonDefeatedCount: Int = 0,
    val dragonBestTimeMs: Long = 0L,
    val activeFurnaceRecipeId: String? = null,
    val furnaceFuelCharges: Int = 0,
    val furnaceElapsed: Float = 0f,
    val lastSavedAt: Long,
)

@Entity(tableName = "world_chunks")
data class ChunkDataEntity(
    @PrimaryKey val chunkIndex: Int,
    val voxels: ByteArray,
)

@Entity(tableName = "inventory_slots")
data class InventorySlotEntity(
    @PrimaryKey val slotIndex: Int,
    val itemId: Int,
    val count: Int,
    val durability: Int,
    val enchant: Int = 0,
)

@Entity(tableName = "boss_progress")
data class BossProgressEntity(
    @PrimaryKey val bossId: Int,
    val defeatCount: Int,
    val bestKillTimeMs: Long,
    val trophyUnlocked: Boolean,
)

@Entity(tableName = "passive_animals")
data class PassiveAnimalEntity(
    @PrimaryKey val id: Int,
    val kindName: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val fedTimer: Float,
    val produceTimer: Float,
)

@Entity(tableName = "growth_nodes")
data class GrowthNodeEntity(
    @PrimaryKey val packedCoord: Int,
    val blockId: Int,
    val age: Float,
)

@Entity(tableName = "water_flow")
data class WaterFlowEntity(
    @PrimaryKey val packedCoord: Int,
    val isSource: Boolean,
    val wave: Int,
)

@Entity(tableName = "farmland_dry_timers")
data class FarmlandDryTimerEntity(
    @PrimaryKey val packedCoord: Int,
    val elapsedSeconds: Float,
)

@Dao
interface WorldSaveDao {
    @Query("SELECT * FROM world_meta WHERE id = 0 LIMIT 1")
    fun observeMeta(): Flow<WorldMetaEntity?>

    @Query("SELECT * FROM world_meta WHERE id = 0 LIMIT 1")
    suspend fun getMeta(): WorldMetaEntity?

    @Query("SELECT * FROM world_chunks")
    suspend fun getAllChunks(): List<ChunkDataEntity>

    @Query("SELECT * FROM inventory_slots")
    suspend fun getAllSlots(): List<InventorySlotEntity>

    @Query("SELECT * FROM boss_progress")
    suspend fun getAllBossProgress(): List<BossProgressEntity>

    @Query("SELECT * FROM passive_animals")
    suspend fun getAllAnimals(): List<PassiveAnimalEntity>

    @Query("SELECT * FROM growth_nodes")
    suspend fun getAllGrowthNodes(): List<GrowthNodeEntity>

    @Query("SELECT * FROM water_flow")
    suspend fun getAllWaterFlow(): List<WaterFlowEntity>

    @Query("SELECT * FROM farmland_dry_timers")
    suspend fun getAllFarmlandDryTimers(): List<FarmlandDryTimerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: WorldMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChunks(chunks: List<ChunkDataEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlots(slots: List<InventorySlotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBossProgress(records: List<BossProgressEntity>)

    @Query("DELETE FROM passive_animals")
    suspend fun clearAnimals()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAnimals(animals: List<PassiveAnimalEntity>)

    @Query("DELETE FROM growth_nodes")
    suspend fun clearGrowthNodes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGrowthNodes(nodes: List<GrowthNodeEntity>)

    @Query("DELETE FROM water_flow")
    suspend fun clearWaterFlow()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWaterFlow(entries: List<WaterFlowEntity>)

    @Query("DELETE FROM farmland_dry_timers")
    suspend fun clearFarmlandDryTimers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFarmlandDryTimers(entries: List<FarmlandDryTimerEntity>)

    @Query("DELETE FROM world_meta")
    suspend fun clearMeta()

    @Query("DELETE FROM world_chunks")
    suspend fun clearChunks()

    @Query("DELETE FROM inventory_slots")
    suspend fun clearSlots()

    @Query("DELETE FROM boss_progress")
    suspend fun clearBossProgress()

    @Transaction
    suspend fun saveWorldTransaction(
        meta: WorldMetaEntity,
        chunks: List<ChunkDataEntity>,
        slots: List<InventorySlotEntity>,
        bossProgress: List<BossProgressEntity>,
        animals: List<PassiveAnimalEntity>,
        growthNodes: List<GrowthNodeEntity>,
        waterFlow: List<WaterFlowEntity>,
        farmlandDryTimers: List<FarmlandDryTimerEntity>,
    ) {
        upsertMeta(meta)
        upsertChunks(chunks)
        upsertSlots(slots)
        upsertBossProgress(bossProgress)
        clearAnimals()
        if (animals.isNotEmpty()) upsertAnimals(animals)
        clearGrowthNodes()
        if (growthNodes.isNotEmpty()) upsertGrowthNodes(growthNodes)
        clearWaterFlow()
        if (waterFlow.isNotEmpty()) upsertWaterFlow(waterFlow)
        clearFarmlandDryTimers()
        if (farmlandDryTimers.isNotEmpty()) upsertFarmlandDryTimers(farmlandDryTimers)
    }

    @Transaction
    suspend fun clearAllTransaction() {
        clearMeta()
        clearChunks()
        clearSlots()
        clearBossProgress()
        clearAnimals()
        clearGrowthNodes()
        clearWaterFlow()
        clearFarmlandDryTimers()
    }
}

@Database(
    entities = [
        WorldMetaEntity::class,
        ChunkDataEntity::class,
        InventorySlotEntity::class,
        BossProgressEntity::class,
        PassiveAnimalEntity::class,
        GrowthNodeEntity::class,
        WaterFlowEntity::class,
        FarmlandDryTimerEntity::class,
    ],
    version = 8,
    exportSchema = false,
)
abstract class VoidCraftDatabase : RoomDatabase() {
    abstract fun worldSaveDao(): WorldSaveDao

    companion object {
        @Volatile
        private var INSTANCE: VoidCraftDatabase? = null

        fun getInstance(context: Context): VoidCraftDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoidCraftDatabase::class.java,
                    "voidcraft_offline.db",
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
    }
}

class WorldSaveRepository(private val dao: WorldSaveDao) {

    val metaFlow: Flow<WorldMetaEntity?> = dao.observeMeta()

    suspend fun loadWorld(): WorldLoadPayload = withContext(Dispatchers.IO) {
        val metaEntity = dao.getMeta()
        if (metaEntity == null) {
            return@withContext WorldLoadPayload(
                meta = WorldMetaData(),
                chunks = emptyList(),
                slots = emptyList(),
                bossProgress = List(5) { BossProgressRecord(it) },
                animals = emptyList(),
                growthNodes = emptyList(),
                waterFlow = emptyList(),
                farmlandDryTimers = emptyList(),
                isNewWorld = true,
            )
        }
        val cam = runCatching { CameraMode.valueOf(metaEntity.cameraModeName) }
            .getOrDefault(CameraMode.FIRST_PERSON)
        val mode = runCatching { WorldMode.valueOf(metaEntity.worldModeName) }
            .getOrDefault(WorldMode.FORGIVING)
        val safeMeta = WorldMetaData(
            worldMode = mode,
            blocksMined = metaEntity.blocksMined.coerceAtLeast(0),
            phaseIndex = metaEntity.phaseIndex.coerceIn(0, 7),
            islandTier = metaEntity.islandTier.coerceIn(0, 5),
            dayTime = metaEntity.dayTime.coerceIn(0f, 1f),
            worldTime = metaEntity.worldTime.coerceAtLeast(0f),
            playerX = metaEntity.playerX.coerceIn(WorldGrid.WORLD_MIN_X + 1f, WorldGrid.WORLD_MAX_X.toFloat()),
            playerY = metaEntity.playerY.coerceIn(1.0f, WorldGrid.WORLD_MAX_Y - 1f),
            playerZ = metaEntity.playerZ.coerceIn(WorldGrid.WORLD_MIN_Z + 1f, WorldGrid.WORLD_MAX_Z.toFloat()),
            yaw = metaEntity.yaw,
            pitch = metaEntity.pitch.coerceIn(-85f, 85f),
            health = metaEntity.health.coerceIn(1f, metaEntity.maxHealth.coerceAtLeast(20f)),
            maxHealth = metaEntity.maxHealth.coerceAtLeast(20f),
            hunger = metaEntity.hunger.coerceIn(0f, 20f),
            xp = metaEntity.xp.coerceAtLeast(0),
            level = metaEntity.level.coerceAtLeast(1),
            selectedHotbarIndex = metaEntity.selectedHotbarIndex.coerceIn(0, 8),
            cameraMode = cam,
            autoJump = metaEntity.autoJump,
            lookSensitivity = metaEntity.lookSensitivity.coerceIn(0.08f, 0.7f),
            fov = metaEntity.fov.coerceIn(55f, 95f),
            soundEnabled = metaEntity.soundEnabled,
            showFps = metaEntity.showFps,
            coreBlockId = metaEntity.coreBlockId.coerceIn(1, BlockId.MAX_ID).toByte(),
            portalUnlocked = metaEntity.portalUnlocked,
            portalEyesSocketed = metaEntity.portalEyesSocketed.coerceIn(0, 6),
            portalActive = metaEntity.portalActive,
            dragonDefeatedCount = metaEntity.dragonDefeatedCount.coerceAtLeast(0),
            dragonBestTimeMs = metaEntity.dragonBestTimeMs.coerceAtLeast(0L),
            activeFurnaceRecipeId = metaEntity.activeFurnaceRecipeId,
            furnaceFuelCharges = metaEntity.furnaceFuelCharges.coerceAtLeast(0),
            furnaceElapsed = metaEntity.furnaceElapsed.coerceAtLeast(0f),
        )
        val chunks = dao.getAllChunks()
            .filter { it.chunkIndex in 0 until WorldGrid.TOTAL_CHUNKS && it.voxels.size == WorldGrid.VOXELS_PER_CHUNK }
            .map { it.chunkIndex to it.voxels }
        val slots = dao.getAllSlots()
            .filter { it.slotIndex in 0 until 40 }
            .map { it.slotIndex to InventorySlot(it.itemId, it.count, it.durability, it.enchant) }
        val bosses = dao.getAllBossProgress()
            .filter { it.bossId in 0..4 }
            .map { BossProgressRecord(it.bossId, it.defeatCount, it.bestKillTimeMs, it.trophyUnlocked) }
        val mergedBosses = List(5) { id -> bosses.find { it.bossId == id } ?: BossProgressRecord(id) }
        val animals = dao.getAllAnimals().map {
            PassiveAnimalSave(it.id, it.kindName, it.x, it.y, it.z, it.yaw, it.fedTimer, it.produceTimer)
        }
        val growthNodes = dao.getAllGrowthNodes().map {
            GrowthNodeSave(it.packedCoord, it.blockId, it.age)
        }
        val waterFlow = dao.getAllWaterFlow().map {
            WaterFlowSave(it.packedCoord, it.isSource, it.wave)
        }
        val farmlandDryTimers = dao.getAllFarmlandDryTimers().map {
            FarmlandDryTimerSave(it.packedCoord, it.elapsedSeconds.coerceAtLeast(0f))
        }

        WorldLoadPayload(
            meta = safeMeta,
            chunks = chunks,
            slots = slots,
            bossProgress = mergedBosses,
            animals = animals,
            growthNodes = growthNodes,
            waterFlow = waterFlow,
            farmlandDryTimers = farmlandDryTimers,
            isNewWorld = chunks.isEmpty(),
        )
    }

    suspend fun saveWorld(snapshot: SaveSnapshot) = withContext(Dispatchers.IO) {
        val m = snapshot.meta
        val metaEntity = WorldMetaEntity(
            id = 0,
            worldModeName = m.worldMode.name,
            blocksMined = m.blocksMined,
            phaseIndex = m.phaseIndex,
            islandTier = m.islandTier,
            dayTime = m.dayTime,
            worldTime = m.worldTime.coerceAtLeast(0f),
            playerX = m.playerX,
            playerY = m.playerY,
            playerZ = m.playerZ,
            yaw = m.yaw,
            pitch = m.pitch,
            health = m.health,
            maxHealth = m.maxHealth,
            hunger = m.hunger,
            xp = m.xp,
            level = m.level,
            selectedHotbarIndex = m.selectedHotbarIndex,
            cameraModeName = m.cameraMode.name,
            autoJump = m.autoJump,
            lookSensitivity = m.lookSensitivity,
            fov = m.fov,
            soundEnabled = m.soundEnabled,
            showFps = m.showFps,
            coreBlockId = m.coreBlockId.toInt() and 0xFF,
            portalUnlocked = m.portalUnlocked,
            portalEyesSocketed = m.portalEyesSocketed,
            portalActive = m.portalActive,
            dragonDefeatedCount = m.dragonDefeatedCount,
            dragonBestTimeMs = m.dragonBestTimeMs,
            activeFurnaceRecipeId = m.activeFurnaceRecipeId,
            furnaceFuelCharges = m.furnaceFuelCharges,
            furnaceElapsed = m.furnaceElapsed,
            lastSavedAt = System.currentTimeMillis(),
        )
        val chunkEntities = snapshot.chunks.mapIndexed { idx, bytes -> ChunkDataEntity(idx, bytes) }
        val slotEntities = snapshot.slots.mapIndexed { idx, slot ->
            InventorySlotEntity(idx, slot.itemId, slot.count, slot.durability, slot.enchant)
        }
        val bossEntities = snapshot.bossProgress.map {
            BossProgressEntity(it.bossId, it.defeatCount, it.bestKillTimeMs, it.trophyUnlocked)
        }
        val animalEntities = snapshot.animals.map {
            PassiveAnimalEntity(it.id, it.kindName, it.x, it.y, it.z, it.yaw, it.fedTimer, it.produceTimer)
        }
        val growthEntities = snapshot.growthNodes.map {
            GrowthNodeEntity(it.packedCoord, it.blockId, it.age)
        }
        val waterFlowEntities = snapshot.waterFlow.map {
            WaterFlowEntity(it.packedCoord, it.isSource, it.wave)
        }
        val farmlandDryTimerEntities = snapshot.farmlandDryTimers.map {
            FarmlandDryTimerEntity(it.packedCoord, it.elapsedSeconds.coerceAtLeast(0f))
        }
        dao.saveWorldTransaction(
            meta = metaEntity,
            chunks = chunkEntities,
            slots = slotEntities,
            bossProgress = bossEntities,
            animals = animalEntities,
            growthNodes = growthEntities,
            waterFlow = waterFlowEntities,
            farmlandDryTimers = farmlandDryTimerEntities,
        )
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        dao.clearAllTransaction()
    }
}
