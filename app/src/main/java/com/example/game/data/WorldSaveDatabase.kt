package com.example.game.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import com.example.game.core.BiomeRegion
import com.example.game.core.BiomeRegistry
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
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.SaveSnapshot
import com.example.game.core.SignTextSave
import com.example.game.core.StreamedColumn
import com.example.game.core.WaterFlowSave
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.core.WorldSlotSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Entity(tableName = "world_meta")
data class WorldMetaEntity(
    @PrimaryKey val id: Int = 0,
    val slotId: String = WorldMetaData.DEFAULT_SLOT_ID,
    val worldName: String = WorldMetaData.DEFAULT_WORLD_NAME,
    val worldModeName: String = WorldMode.FORGIVING.name,
    val blocksMined: Int,
    val phaseIndex: Int,
    val discoveredBiomesMask: Int = 0,
    val seedBagDuplicateStreak: Int = 0,
    val placedBiomesBlob: String = "",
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
    val burnTimer: Float = 0f,
    val poisonTimer: Float = 0f,
    val slowTimer: Float = 0f,
    val lastSavedAt: Long,
    val worldSeed: Long = 0L,
    val chunksX: Int = WorldGrid.CHUNKS_X,
    val chunksY: Int = WorldGrid.CHUNKS_Y,
    val chunksZ: Int = WorldGrid.CHUNKS_Z,
    val seaLevel: Int = WorldGrid.NO_SEA_LEVEL,
    val altarX: Int = WorldGrid.ALTAR_X,
    val altarY: Int = WorldGrid.ALTAR_Y,
    val altarZ: Int = WorldGrid.ALTAR_Z,
    val portalX: Int = WorldGrid.PORTAL_X,
    val portalY: Int = WorldGrid.PORTAL_Y,
    val portalZ: Int = WorldGrid.PORTAL_Z,
    val spawnX: Float = 0.5f,
    val spawnY: Float = 1.05f,
    val spawnZ: Float = 1.35f,
    val viewDistanceChunks: Int = 4,
    val skillsBlob: String = "",
)

@Entity(tableName = "world_slots")
data class WorldSlotEntity(
    @PrimaryKey val slotId: String,
    val worldName: String,
    val worldModeName: String,
    val blocksMined: Int,
    val phaseIndex: Int,
    val discoveredBiomeCount: Int,
    val isActive: Boolean,
    val createdAt: Long,
    val lastSavedAt: Long,
    val snapshotBlob: ByteArray,
    val worldSeed: Long = 0L,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is WorldSlotEntity) return false
        return slotId == other.slotId &&
            worldName == other.worldName &&
            worldModeName == other.worldModeName &&
            blocksMined == other.blocksMined &&
            phaseIndex == other.phaseIndex &&
            discoveredBiomeCount == other.discoveredBiomeCount &&
            isActive == other.isActive &&
            createdAt == other.createdAt &&
            lastSavedAt == other.lastSavedAt &&
            snapshotBlob.contentEquals(other.snapshotBlob)
    }

    override fun hashCode(): Int = slotId.hashCode()
}

@Entity(tableName = "world_chunks")
data class ChunkDataEntity(
    @PrimaryKey val chunkIndex: Int,
    val voxels: ByteArray,
)

@Entity(
    tableName = "streamed_chunks",
    primaryKeys = ["slotId", "chunkX", "chunkZ", "chunkY"],
    indices = [Index("slotId")],
)
data class StreamedChunkEntity(
    val slotId: String,
    val chunkX: Int,
    val chunkZ: Int,
    val chunkY: Int,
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
    val sizeScale: Float = 1.0f,
    val isBaby: Boolean = false,
    val growthTimer: Float = 0f,
    val isSheared: Boolean = false,
    val woolRegrowTimer: Float = 0f,
)

@Entity(tableName = "growth_nodes")
data class GrowthNodeEntity(
    @PrimaryKey val packedCoord: Int,
    val blockId: Int,
    val age: Float,
    val failedRolls: Int = 0,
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

@Entity(tableName = "fire_timers")
data class FireTimerEntity(
    @PrimaryKey val packedCoord: Int,
    val elapsedSeconds: Float,
)

@Entity(tableName = "chest_slots", primaryKeys = ["packedCoord", "slotIndex"])
data class ChestSlotEntity(
    val packedCoord: Int,
    val slotIndex: Int,
    val itemId: Int,
    val count: Int,
    val durability: Int,
    val enchant: Int = 0,
)

@Entity(tableName = "sign_texts")
data class SignTextEntity(
    @PrimaryKey val packedCoord: Int,
    val text: String,
)

@Entity(tableName = "block_states")
data class BlockStateEntity(
    @PrimaryKey val packedCoord: Int,
    val state: Int,
)

@Dao
interface WorldSaveDao {
    @Query("SELECT * FROM world_meta WHERE id = 0 LIMIT 1")
    fun observeMeta(): Flow<WorldMetaEntity?>

    @Query("SELECT * FROM world_meta WHERE id = 0 LIMIT 1")
    suspend fun getMeta(): WorldMetaEntity?

    @Query("SELECT * FROM world_slots ORDER BY isActive DESC, lastSavedAt DESC")
    fun observeWorldSlots(): Flow<List<WorldSlotEntity>>

    @Query("SELECT * FROM world_slots ORDER BY isActive DESC, lastSavedAt DESC")
    suspend fun getAllWorldSlots(): List<WorldSlotEntity>

    @Query("SELECT * FROM world_slots WHERE slotId = :slotId LIMIT 1")
    suspend fun getWorldSlot(slotId: String): WorldSlotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorldSlot(slot: WorldSlotEntity)

    @Query("UPDATE world_slots SET isActive = 0")
    suspend fun clearAllSlotActiveFlags()

    @Query("UPDATE world_slots SET isActive = 1 WHERE slotId = :slotId")
    suspend fun markSlotActive(slotId: String)

    @Query("DELETE FROM world_slots WHERE slotId = :slotId")
    suspend fun deleteWorldSlot(slotId: String)

    @Query("SELECT * FROM world_chunks")
    suspend fun getAllChunks(): List<ChunkDataEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreamedChunks(chunks: List<StreamedChunkEntity>)

    @Query("SELECT * FROM streamed_chunks WHERE slotId = :slotId AND chunkX = :cx AND chunkZ = :cz")
    suspend fun getStreamedColumn(slotId: String, cx: Int, cz: Int): List<StreamedChunkEntity>

    @Query("SELECT COUNT(*) FROM streamed_chunks WHERE slotId = :slotId")
    suspend fun getStreamedChunkCount(slotId: String): Int

    @Query("DELETE FROM streamed_chunks WHERE slotId = :slotId")
    suspend fun deleteStreamedChunksForSlot(slotId: String)

    @Query("DELETE FROM streamed_chunks")
    suspend fun clearAllStreamedChunks()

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

    @Query("SELECT * FROM fire_timers")
    suspend fun getAllFireTimers(): List<FireTimerEntity>

    @Query("SELECT * FROM chest_slots")
    suspend fun getAllChestSlots(): List<ChestSlotEntity>

    @Query("SELECT * FROM sign_texts")
    suspend fun getAllSignTexts(): List<SignTextEntity>

    @Query("SELECT * FROM block_states")
    suspend fun getAllBlockStates(): List<BlockStateEntity>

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

    @Query("DELETE FROM fire_timers")
    suspend fun clearFireTimers()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFireTimers(entries: List<FireTimerEntity>)

    @Query("DELETE FROM chest_slots")
    suspend fun clearChestSlots()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChestSlots(entries: List<ChestSlotEntity>)

    @Query("DELETE FROM sign_texts")
    suspend fun clearSignTexts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSignTexts(entries: List<SignTextEntity>)

    @Query("DELETE FROM block_states")
    suspend fun clearBlockStates()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBlockStates(entries: List<BlockStateEntity>)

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
        fireTimers: List<FireTimerEntity>,
        chestSlots: List<ChestSlotEntity>,
        signTexts: List<SignTextEntity>,
        blockStates: List<BlockStateEntity>,
        worldSlot: WorldSlotEntity? = null,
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
        clearFireTimers()
        if (fireTimers.isNotEmpty()) upsertFireTimers(fireTimers)
        clearChestSlots()
        if (chestSlots.isNotEmpty()) upsertChestSlots(chestSlots)
        clearSignTexts()
        if (signTexts.isNotEmpty()) upsertSignTexts(signTexts)
        clearBlockStates()
        if (blockStates.isNotEmpty()) upsertBlockStates(blockStates)
        if (worldSlot != null) {
            if (worldSlot.isActive) clearAllSlotActiveFlags()
            upsertWorldSlot(worldSlot)
        }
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
        clearFireTimers()
        clearChestSlots()
        clearSignTexts()
        clearBlockStates()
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
        FireTimerEntity::class,
        ChestSlotEntity::class,
        SignTextEntity::class,
        BlockStateEntity::class,
        WorldSlotEntity::class,
        StreamedChunkEntity::class,
    ],
    version = 17,
    exportSchema = false,
)
abstract class VoidCraftDatabase : RoomDatabase() {
    abstract fun worldSaveDao(): WorldSaveDao

    companion object {
        @Volatile
        private var INSTANCE: VoidCraftDatabase? = null

        internal val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE world_meta ADD COLUMN slotId TEXT NOT NULL DEFAULT '${WorldMetaData.DEFAULT_SLOT_ID}'",
                )
                db.execSQL(
                    "ALTER TABLE world_meta ADD COLUMN worldName TEXT NOT NULL DEFAULT '${WorldMetaData.DEFAULT_WORLD_NAME}'",
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `world_slots` (
                        `slotId` TEXT NOT NULL,
                        `worldName` TEXT NOT NULL,
                        `worldModeName` TEXT NOT NULL,
                        `blocksMined` INTEGER NOT NULL,
                        `phaseIndex` INTEGER NOT NULL,
                        `islandTier` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastSavedAt` INTEGER NOT NULL,
                        `snapshotBlob` BLOB NOT NULL,
                        PRIMARY KEY(`slotId`)
                    )
                    """.trimIndent(),
                )
            }
        }

        internal val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `world_meta_new` (
                        `id` INTEGER NOT NULL,
                        `slotId` TEXT NOT NULL,
                        `worldName` TEXT NOT NULL,
                        `worldModeName` TEXT NOT NULL,
                        `blocksMined` INTEGER NOT NULL,
                        `phaseIndex` INTEGER NOT NULL,
                        `discoveredBiomesMask` INTEGER NOT NULL,
                        `seedBagDuplicateStreak` INTEGER NOT NULL,
                        `placedBiomesBlob` TEXT NOT NULL,
                        `dayTime` REAL NOT NULL,
                        `worldTime` REAL NOT NULL,
                        `playerX` REAL NOT NULL,
                        `playerY` REAL NOT NULL,
                        `playerZ` REAL NOT NULL,
                        `yaw` REAL NOT NULL,
                        `pitch` REAL NOT NULL,
                        `health` REAL NOT NULL,
                        `maxHealth` REAL NOT NULL,
                        `hunger` REAL NOT NULL,
                        `xp` INTEGER NOT NULL,
                        `level` INTEGER NOT NULL,
                        `selectedHotbarIndex` INTEGER NOT NULL,
                        `cameraModeName` TEXT NOT NULL,
                        `autoJump` INTEGER NOT NULL,
                        `lookSensitivity` REAL NOT NULL,
                        `fov` REAL NOT NULL,
                        `soundEnabled` INTEGER NOT NULL,
                        `showFps` INTEGER NOT NULL,
                        `coreBlockId` INTEGER NOT NULL,
                        `portalUnlocked` INTEGER NOT NULL,
                        `portalEyesSocketed` INTEGER NOT NULL,
                        `portalActive` INTEGER NOT NULL,
                        `dragonDefeatedCount` INTEGER NOT NULL,
                        `dragonBestTimeMs` INTEGER NOT NULL,
                        `activeFurnaceRecipeId` TEXT,
                        `furnaceFuelCharges` INTEGER NOT NULL,
                        `furnaceElapsed` REAL NOT NULL,
                        `burnTimer` REAL NOT NULL,
                        `poisonTimer` REAL NOT NULL,
                        `slowTimer` REAL NOT NULL,
                        `lastSavedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `world_meta_new` (
                        `id`, `slotId`, `worldName`, `worldModeName`, `blocksMined`, `phaseIndex`,
                        `discoveredBiomesMask`, `seedBagDuplicateStreak`, `placedBiomesBlob`,
                        `dayTime`, `worldTime`, `playerX`, `playerY`, `playerZ`, `yaw`, `pitch`,
                        `health`, `maxHealth`, `hunger`, `xp`, `level`, `selectedHotbarIndex`,
                        `cameraModeName`, `autoJump`, `lookSensitivity`, `fov`, `soundEnabled`, `showFps`,
                        `coreBlockId`, `portalUnlocked`, `portalEyesSocketed`, `portalActive`,
                        `dragonDefeatedCount`, `dragonBestTimeMs`, `activeFurnaceRecipeId`,
                        `furnaceFuelCharges`, `furnaceElapsed`, `burnTimer`, `poisonTimer`, `slowTimer`,
                        `lastSavedAt`
                    )
                    SELECT
                        `id`, `slotId`, `worldName`, `worldModeName`, `blocksMined`, `phaseIndex`,
                        0, 0, '',
                        `dayTime`, `worldTime`, `playerX`, `playerY`, `playerZ`, `yaw`, `pitch`,
                        `health`, `maxHealth`, `hunger`, `xp`, `level`, `selectedHotbarIndex`,
                        `cameraModeName`, `autoJump`, `lookSensitivity`, `fov`, `soundEnabled`, `showFps`,
                        `coreBlockId`, `portalUnlocked`, `portalEyesSocketed`, `portalActive`,
                        `dragonDefeatedCount`, `dragonBestTimeMs`, `activeFurnaceRecipeId`,
                        `furnaceFuelCharges`, `furnaceElapsed`, `burnTimer`, `poisonTimer`, `slowTimer`,
                        `lastSavedAt`
                    FROM `world_meta`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `world_meta`")
                db.execSQL("ALTER TABLE `world_meta_new` RENAME TO `world_meta`")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `world_slots_new` (
                        `slotId` TEXT NOT NULL,
                        `worldName` TEXT NOT NULL,
                        `worldModeName` TEXT NOT NULL,
                        `blocksMined` INTEGER NOT NULL,
                        `phaseIndex` INTEGER NOT NULL,
                        `discoveredBiomeCount` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastSavedAt` INTEGER NOT NULL,
                        `snapshotBlob` BLOB NOT NULL,
                        PRIMARY KEY(`slotId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    """
                    INSERT INTO `world_slots_new` (
                        `slotId`, `worldName`, `worldModeName`, `blocksMined`, `phaseIndex`,
                        `discoveredBiomeCount`, `isActive`, `createdAt`, `lastSavedAt`, `snapshotBlob`
                    )
                    SELECT
                        `slotId`, `worldName`, `worldModeName`, `blocksMined`, `phaseIndex`,
                        0, `isActive`, `createdAt`, `lastSavedAt`, `snapshotBlob`
                    FROM `world_slots`
                    """.trimIndent(),
                )
                db.execSQL("DROP TABLE `world_slots`")
                db.execSQL("ALTER TABLE `world_slots_new` RENAME TO `world_slots`")

                // Remap legacy 3x2x3 chunk indices (0..17) onto centered 7x2x7 chunk indices (cx+2, cy, cz+2)
                db.execSQL("DELETE FROM `world_chunks` WHERE `chunkIndex` < 0 OR `chunkIndex` >= 18")
                db.execSQL(
                    """
                    UPDATE `world_chunks`
                    SET `chunkIndex` = ((`chunkIndex` / 9) * 49) + ((((`chunkIndex` / 3) % 3) + 2) * 7) + ((`chunkIndex` % 3) + 2) + 1000
                    """.trimIndent(),
                )
                db.execSQL("UPDATE `world_chunks` SET `chunkIndex` = `chunkIndex` - 1000")
            }
        }

        internal val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `passive_animals` ADD COLUMN `sizeScale` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `passive_animals` ADD COLUMN `isBaby` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `passive_animals` ADD COLUMN `growthTimer` REAL NOT NULL DEFAULT 0.0")
            }
        }

        internal val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `passive_animals` ADD COLUMN `isSheared` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `passive_animals` ADD COLUMN `woolRegrowTimer` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `growth_nodes` ADD COLUMN `failedRolls` INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `worldSeed` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `chunksX` INTEGER NOT NULL DEFAULT ${WorldGrid.CHUNKS_X}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `chunksY` INTEGER NOT NULL DEFAULT ${WorldGrid.CHUNKS_Y}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `chunksZ` INTEGER NOT NULL DEFAULT ${WorldGrid.CHUNKS_Z}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `seaLevel` INTEGER NOT NULL DEFAULT ${WorldGrid.NO_SEA_LEVEL}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `altarX` INTEGER NOT NULL DEFAULT ${WorldGrid.ALTAR_X}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `altarY` INTEGER NOT NULL DEFAULT ${WorldGrid.ALTAR_Y}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `altarZ` INTEGER NOT NULL DEFAULT ${WorldGrid.ALTAR_Z}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `portalX` INTEGER NOT NULL DEFAULT ${WorldGrid.PORTAL_X}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `portalY` INTEGER NOT NULL DEFAULT ${WorldGrid.PORTAL_Y}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `portalZ` INTEGER NOT NULL DEFAULT ${WorldGrid.PORTAL_Z}")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `spawnX` REAL NOT NULL DEFAULT 0.5")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `spawnY` REAL NOT NULL DEFAULT 1.05")
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `spawnZ` REAL NOT NULL DEFAULT 1.35")
                db.execSQL("ALTER TABLE `world_slots` ADD COLUMN `worldSeed` INTEGER NOT NULL DEFAULT 0")
            }
        }

        internal val MIGRATION_15_16 = object : androidx.room.migration.Migration(15, 16) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `viewDistanceChunks` INTEGER NOT NULL DEFAULT 4")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `streamed_chunks` (
                        `slotId` TEXT NOT NULL,
                        `chunkX` INTEGER NOT NULL,
                        `chunkZ` INTEGER NOT NULL,
                        `chunkY` INTEGER NOT NULL,
                        `voxels` BLOB NOT NULL,
                        PRIMARY KEY(`slotId`, `chunkX`, `chunkZ`, `chunkY`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_streamed_chunks_slotId` ON `streamed_chunks` (`slotId`)",
                )
            }
        }

        internal val MIGRATION_16_17 = object : androidx.room.migration.Migration(16, 17) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `world_meta` ADD COLUMN `skillsBlob` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): VoidCraftDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoidCraftDatabase::class.java,
                    "voidcraft_offline.db",
                )
                    .addMigrations(
                        MIGRATION_10_11,
                        MIGRATION_11_12,
                        MIGRATION_12_13,
                        MIGRATION_13_14,
                        MIGRATION_14_15,
                        MIGRATION_15_16,
                        MIGRATION_16_17,
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

class WorldSaveRepository(private val dao: WorldSaveDao) {

    val metaFlow: Flow<WorldMetaEntity?> = dao.observeMeta()

    val slotsFlow: Flow<List<WorldSlotEntity>> = dao.observeWorldSlots()

    private fun safeFloat(value: Float, fallback: Float, min: Float, max: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else fallback

    suspend fun getAllSlots(): List<WorldSlotSummary> = withContext(Dispatchers.IO) {
        dao.getAllWorldSlots().map { it.toSummary() }
    }

    fun WorldSlotEntity.toSummary(): WorldSlotSummary = WorldSlotSummary(
        slotId = slotId,
        worldName = worldName,
        worldMode = runCatching { WorldMode.valueOf(worldModeName) }.getOrDefault(WorldMode.FORGIVING),
        blocksMined = blocksMined,
        phaseIndex = phaseIndex,
        discoveredBiomeCount = discoveredBiomeCount,
        isActive = isActive,
        createdAtMs = createdAt,
        lastSavedAtMs = lastSavedAt,
        worldSeed = worldSeed,
    )

    private fun encodePlacedBiomes(regions: List<BiomeRegion>): String =
        regions.joinToString(";") { r ->
            "${r.kind.ordinal},${r.minX},${r.maxX},${r.minY},${r.maxY},${r.minZ},${r.maxZ},${r.facingDx},${r.facingDz}"
        }

    private fun decodePlacedBiomes(blob: String): List<BiomeRegion> {
        if (blob.isBlank()) return emptyList()
        val out = ArrayList<BiomeRegion>()
        for (entry in blob.split(';')) {
            val parts = entry.split(',')
            if (parts.size != 9) continue
            val kind = parts[0].toIntOrNull()?.let { BiomeRegistry.fromOrdinalOrNull(it) } ?: continue
            val minX = parts[1].toIntOrNull() ?: continue
            val maxX = parts[2].toIntOrNull() ?: continue
            val minY = parts[3].toIntOrNull() ?: continue
            val maxY = parts[4].toIntOrNull() ?: continue
            val minZ = parts[5].toIntOrNull() ?: continue
            val maxZ = parts[6].toIntOrNull() ?: continue
            val dx = parts[7].toIntOrNull() ?: continue
            val dz = parts[8].toIntOrNull() ?: continue
            out.add(BiomeRegion(kind, minX, maxX, minY, maxY, minZ, maxZ, dx, dz))
        }
        return out
    }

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
                fireTimers = emptyList(),
                isNewWorld = true,
            )
        }
        val cam = runCatching { CameraMode.valueOf(metaEntity.cameraModeName) }
            .getOrDefault(CameraMode.FIRST_PERSON)
        val mode = runCatching { WorldMode.valueOf(metaEntity.worldModeName) }
            .getOrDefault(WorldMode.FORGIVING)
        val safeMaxHealth = safeFloat(metaEntity.maxHealth, 20f, 20f, 36f)
        val isTraditional = (mode == WorldMode.TRADITIONAL)
        val isStreaming = (mode == WorldMode.TIME_FREEZE_DEBUG)
        val cxCount = if (metaEntity.chunksX > 0) metaEntity.chunksX else if (isTraditional) WorldGrid.TRADITIONAL_CHUNKS_X else WorldGrid.CHUNKS_X
        val cyCount = if (metaEntity.chunksY > 0) metaEntity.chunksY else if (isTraditional) WorldGrid.TRADITIONAL_CHUNKS_Y else WorldGrid.CHUNKS_Y
        val czCount = if (metaEntity.chunksZ > 0) metaEntity.chunksZ else if (isTraditional) WorldGrid.TRADITIONAL_CHUNKS_Z else WorldGrid.CHUNKS_Z
        val expectedChunks = cxCount * cyCount * czCount
        val minX = if (isTraditional) WorldGrid.TRADITIONAL_MIN_X else WorldGrid.WORLD_MIN_X
        val maxX = if (isTraditional) WorldGrid.TRADITIONAL_MAX_X else WorldGrid.WORLD_MAX_X
        val parsedStreamMinY = if (isStreaming) {
            com.example.game.core.CddaLockSystem.extractMetaSection(metaEntity.skillsBlob, "WBND")
                ?.split(',')?.firstOrNull()?.toIntOrNull()
        } else null
        val minY = when {
            isTraditional -> WorldGrid.TRADITIONAL_MIN_Y
            isStreaming -> parsedStreamMinY ?: if (cyCount >= WorldGrid.CDDA_CHUNKS_Y) WorldGrid.CDDA_MIN_Y else -12
            else -> 1
        }
        val maxY = when {
            isTraditional -> WorldGrid.TRADITIONAL_MAX_Y
            isStreaming -> minY + cyCount * WorldGrid.CHUNK_SIZE - 1
            else -> WorldGrid.WORLD_MAX_Y
        }
        val minZ = if (isTraditional) WorldGrid.TRADITIONAL_MIN_Z else WorldGrid.WORLD_MIN_Z
        val maxZ = if (isTraditional) WorldGrid.TRADITIONAL_MAX_Z else WorldGrid.WORLD_MAX_Z
        val resolvedPlayerX = if (isStreaming) {
            if (metaEntity.playerX.isFinite()) metaEntity.playerX else 0.5f
        } else {
            safeFloat(metaEntity.playerX, 0.5f, minX + 1f, maxX.toFloat())
        }
        val resolvedPlayerZ = if (isStreaming) {
            if (metaEntity.playerZ.isFinite()) metaEntity.playerZ else 0.5f
        } else {
            safeFloat(metaEntity.playerZ, 1.35f, minZ + 1f, maxZ.toFloat())
        }
        val safeMeta = WorldMetaData(
            slotId = metaEntity.slotId.ifBlank { WorldMetaData.DEFAULT_SLOT_ID },
            worldName = metaEntity.worldName.ifBlank { WorldMetaData.DEFAULT_WORLD_NAME },
            worldMode = mode,
            worldSeed = metaEntity.worldSeed,
            chunksX = cxCount,
            chunksY = cyCount,
            chunksZ = czCount,
            seaLevel = metaEntity.seaLevel,
            altarX = metaEntity.altarX,
            altarY = metaEntity.altarY,
            altarZ = metaEntity.altarZ,
            portalX = metaEntity.portalX,
            portalY = metaEntity.portalY,
            portalZ = metaEntity.portalZ,
            spawnX = safeFloat(metaEntity.spawnX, 0.5f, minX.toFloat(), maxX.toFloat()),
            spawnY = safeFloat(metaEntity.spawnY, 1.05f, minY.toFloat(), maxY.toFloat()),
            spawnZ = safeFloat(metaEntity.spawnZ, 1.35f, minZ.toFloat(), maxZ.toFloat()),
            blocksMined = metaEntity.blocksMined.coerceAtLeast(0),
            phaseIndex = metaEntity.phaseIndex.coerceIn(0, 7),
            discoveredBiomesMask = metaEntity.discoveredBiomesMask and BiomeRegistry.ALL_BIOMES_MASK,
            seedBagDuplicateStreak = metaEntity.seedBagDuplicateStreak.coerceAtLeast(0),
            placedBiomes = decodePlacedBiomes(metaEntity.placedBiomesBlob),
            dayTime = safeFloat(metaEntity.dayTime, 0.22f, 0f, 1f),
            worldTime = safeFloat(metaEntity.worldTime, 0f, 0f, Float.MAX_VALUE),
            playerX = resolvedPlayerX,
            playerY = safeFloat(metaEntity.playerY, 1.05f, minY.toFloat(), maxY - 1f),
            playerZ = resolvedPlayerZ,
            yaw = if (metaEntity.yaw.isFinite()) metaEntity.yaw % 360f else 0f,
            pitch = safeFloat(metaEntity.pitch, -18f, -89f, 89f),
            health = safeFloat(metaEntity.health, safeMaxHealth, 1f, safeMaxHealth),
            maxHealth = safeMaxHealth,
            hunger = safeFloat(metaEntity.hunger, 20f, 0f, 20f),
            xp = metaEntity.xp.coerceAtLeast(0),
            level = metaEntity.level.coerceAtLeast(1),
            selectedHotbarIndex = metaEntity.selectedHotbarIndex.coerceIn(0, 8),
            cameraMode = cam,
            autoJump = metaEntity.autoJump,
            lookSensitivity = safeFloat(metaEntity.lookSensitivity, 0.24f, 0.08f, 0.7f),
            fov = safeFloat(metaEntity.fov, 72f, 55f, 95f),
            viewDistanceChunks = metaEntity.viewDistanceChunks.coerceIn(2, 10),
            skillsBlob = metaEntity.skillsBlob,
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
            furnaceElapsed = safeFloat(metaEntity.furnaceElapsed, 0f, 0f, 600f),
            burnTimer = safeFloat(metaEntity.burnTimer, 0f, 0f, 30f),
            poisonTimer = safeFloat(metaEntity.poisonTimer, 0f, 0f, 30f),
            slowTimer = safeFloat(metaEntity.slowTimer, 0f, 0f, 30f),
        )
        val chunks = dao.getAllChunks()
            .filter { it.chunkIndex in 0 until expectedChunks && it.voxels.size == WorldGrid.VOXELS_PER_CHUNK }
            .map { it.chunkIndex to it.voxels }
        val slots = dao.getAllSlots()
            .filter { it.slotIndex in 0 until InventoryOps.TOTAL_SLOTS }
            .map { it.slotIndex to InventorySlot(it.itemId, it.count, it.durability, it.enchant) }
        val bosses = dao.getAllBossProgress()
            .filter { it.bossId in 0..4 }
            .map { BossProgressRecord(it.bossId, it.defeatCount, it.bestKillTimeMs, it.trophyUnlocked) }
        val mergedBosses = List(5) { id -> bosses.find { it.bossId == id } ?: BossProgressRecord(id) }
        val animals = dao.getAllAnimals().map {
            PassiveAnimalSave(
                it.id, it.kindName, it.x, it.y, it.z, it.yaw, it.fedTimer, it.produceTimer,
                sizeScale = safeFloat(it.sizeScale, 1.0f, 0.5f, 1.5f),
                isBaby = it.isBaby,
                growthTimer = safeFloat(it.growthTimer, 0f, 0f, 600f),
                isSheared = it.isSheared,
                woolRegrowTimer = safeFloat(it.woolRegrowTimer, 0f, 0f, 600f),
            )
        }
        val growthNodes = dao.getAllGrowthNodes().map {
            GrowthNodeSave(it.packedCoord, it.blockId, it.age, it.failedRolls.coerceAtLeast(0))
        }
        val waterFlow = dao.getAllWaterFlow().map {
            WaterFlowSave(it.packedCoord, it.isSource, it.wave)
        }
        val farmlandDryTimers = dao.getAllFarmlandDryTimers().map {
            FarmlandDryTimerSave(it.packedCoord, safeFloat(it.elapsedSeconds, 0f, 0f, 28f))
        }
        val fireTimers = dao.getAllFireTimers().map {
            FireTimerSave(it.packedCoord, safeFloat(it.elapsedSeconds, 0f, 0f, 18f))
        }
        val chestSlots = dao.getAllChestSlots()
            .filter { it.slotIndex in 0 until 18 && it.itemId > 0 && it.count > 0 }
            .map { ChestSlotSave(it.packedCoord, it.slotIndex, it.itemId, it.count, it.durability, it.enchant) }
        val signTexts = dao.getAllSignTexts().map {
            SignTextSave(it.packedCoord, it.text.take(60))
        }
        val blockStates = dao.getAllBlockStates().map {
            BlockStateSave(it.packedCoord, it.state)
        }

        val payload = WorldLoadPayload(
            meta = safeMeta,
            chunks = chunks,
            slots = slots,
            bossProgress = mergedBosses,
            animals = animals,
            growthNodes = growthNodes,
            waterFlow = waterFlow,
            farmlandDryTimers = farmlandDryTimers,
            fireTimers = fireTimers,
            chestSlots = chestSlots,
            signTexts = signTexts,
            blockStates = blockStates,
            isNewWorld = !isStreaming && chunks.isEmpty(),
        )
        // Migrate legacy v10 single-world row into world_slots on first load
        if (!payload.isNewWorld && dao.getAllWorldSlots().isEmpty()) {
            val slotArray = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            for ((idx, sl) in slots) {
                if (idx in slotArray.indices) slotArray[idx] = sl
            }
            val chunkArray = Array(WorldGrid.TOTAL_CHUNKS) { ByteArray(WorldGrid.VOXELS_PER_CHUNK) }
            for ((idx, bytes) in chunks) {
                if (idx in chunkArray.indices) chunkArray[idx] = bytes
            }
            val snap = SaveSnapshot(
                meta = safeMeta,
                chunks = chunkArray,
                slots = slotArray,
                bossProgress = mergedBosses,
                animals = animals,
                growthNodes = growthNodes,
                waterFlow = waterFlow,
                farmlandDryTimers = farmlandDryTimers,
                fireTimers = fireTimers,
                chestSlots = chestSlots,
                signTexts = signTexts,
                blockStates = blockStates,
            )
            val blob = WorldBackupCodec.encode(snap, savedAtMs = metaEntity.lastSavedAt)
            dao.upsertWorldSlot(
                WorldSlotEntity(
                    slotId = safeMeta.slotId,
                    worldName = safeMeta.worldName,
                    worldModeName = safeMeta.worldMode.name,
                    blocksMined = safeMeta.blocksMined,
                    phaseIndex = safeMeta.phaseIndex,
                    discoveredBiomeCount = BiomeRegistry.discoveredCount(safeMeta.discoveredBiomesMask),
                    isActive = true,
                    createdAt = metaEntity.lastSavedAt.coerceAtLeast(1L),
                    lastSavedAt = metaEntity.lastSavedAt.coerceAtLeast(1L),
                    snapshotBlob = blob,
                ),
            )
        }
        payload
    }

    suspend fun saveWorld(snapshot: SaveSnapshot, makeActive: Boolean = true) = withContext(Dispatchers.IO + NonCancellable) {
        val m = snapshot.meta
        val slotId = m.slotId.ifBlank { WorldMetaData.DEFAULT_SLOT_ID }
        val worldName = m.worldName.ifBlank { WorldMetaData.DEFAULT_WORLD_NAME }
        val now = System.currentTimeMillis()
        val existingSlot = dao.getWorldSlot(slotId)
        val createdAt = existingSlot?.createdAt ?: now
        val normalizedMeta = m.copy(slotId = slotId, worldName = worldName)
        val normalizedSnapshot = snapshot.copy(meta = normalizedMeta)

        val isTraditional = (normalizedMeta.worldMode == WorldMode.TRADITIONAL)
        val isStreaming = (normalizedMeta.worldMode == WorldMode.TIME_FREEZE_DEBUG)
        val minX = if (isTraditional) WorldGrid.TRADITIONAL_MIN_X else WorldGrid.WORLD_MIN_X
        val maxX = if (isTraditional) WorldGrid.TRADITIONAL_MAX_X else WorldGrid.WORLD_MAX_X
        val parsedStreamMinY = if (isStreaming) {
            com.example.game.core.CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "WBND")
                ?.split(',')?.firstOrNull()?.toIntOrNull()
        } else null
        val streamCy = if (normalizedMeta.chunksY > 0) normalizedMeta.chunksY else WorldGrid.CDDA_CHUNKS_Y
        val minY = when {
            isTraditional -> WorldGrid.TRADITIONAL_MIN_Y
            isStreaming -> parsedStreamMinY ?: if (streamCy >= WorldGrid.CDDA_CHUNKS_Y) WorldGrid.CDDA_MIN_Y else -12
            else -> 1
        }
        val maxY = when {
            isTraditional -> WorldGrid.TRADITIONAL_MAX_Y
            isStreaming -> minY + streamCy * WorldGrid.CHUNK_SIZE - 1
            else -> WorldGrid.WORLD_MAX_Y
        }
        val minZ = if (isTraditional) WorldGrid.TRADITIONAL_MIN_Z else WorldGrid.WORLD_MIN_Z
        val maxZ = if (isTraditional) WorldGrid.TRADITIONAL_MAX_Z else WorldGrid.WORLD_MAX_Z
        val safePlayerX = if (isStreaming) {
            if (normalizedMeta.playerX.isFinite()) normalizedMeta.playerX else 0.5f
        } else {
            safeFloat(normalizedMeta.playerX, 0.5f, minX + 1f, maxX.toFloat())
        }
        val safePlayerZ = if (isStreaming) {
            if (normalizedMeta.playerZ.isFinite()) normalizedMeta.playerZ else 0.5f
        } else {
            safeFloat(normalizedMeta.playerZ, 1.35f, minZ + 1f, maxZ.toFloat())
        }
        val safeMaxHealth = safeFloat(normalizedMeta.maxHealth, 20f, 20f, 36f)
        val metaEntity = WorldMetaEntity(
            id = 0,
            slotId = slotId,
            worldName = worldName,
            worldModeName = normalizedMeta.worldMode.name,
            blocksMined = normalizedMeta.blocksMined.coerceAtLeast(0),
            phaseIndex = normalizedMeta.phaseIndex.coerceIn(0, 7),
            discoveredBiomesMask = normalizedMeta.discoveredBiomesMask and BiomeRegistry.ALL_BIOMES_MASK,
            seedBagDuplicateStreak = normalizedMeta.seedBagDuplicateStreak.coerceAtLeast(0),
            placedBiomesBlob = encodePlacedBiomes(normalizedMeta.placedBiomes),
            dayTime = safeFloat(normalizedMeta.dayTime, 0.22f, 0f, 1f),
            worldTime = safeFloat(normalizedMeta.worldTime, 0f, 0f, Float.MAX_VALUE),
            playerX = safePlayerX,
            playerY = safeFloat(normalizedMeta.playerY, 1.05f, minY.toFloat(), maxY - 1f),
            playerZ = safePlayerZ,
            yaw = if (normalizedMeta.yaw.isFinite()) normalizedMeta.yaw % 360f else 0f,
            pitch = safeFloat(normalizedMeta.pitch, -18f, -89f, 89f),
            health = safeFloat(normalizedMeta.health, safeMaxHealth, 1f, safeMaxHealth),
            maxHealth = safeMaxHealth,
            hunger = safeFloat(normalizedMeta.hunger, 20f, 0f, 20f),
            xp = normalizedMeta.xp.coerceAtLeast(0),
            level = normalizedMeta.level.coerceAtLeast(1),
            selectedHotbarIndex = normalizedMeta.selectedHotbarIndex.coerceIn(0, 8),
            cameraModeName = normalizedMeta.cameraMode.name,
            autoJump = normalizedMeta.autoJump,
            lookSensitivity = safeFloat(normalizedMeta.lookSensitivity, 0.24f, 0.08f, 0.7f),
            fov = safeFloat(normalizedMeta.fov, 72f, 55f, 95f),
            soundEnabled = normalizedMeta.soundEnabled,
            showFps = normalizedMeta.showFps,
            coreBlockId = normalizedMeta.coreBlockId.toInt() and 0xFF,
            portalUnlocked = normalizedMeta.portalUnlocked,
            portalEyesSocketed = normalizedMeta.portalEyesSocketed.coerceIn(0, 6),
            portalActive = normalizedMeta.portalActive,
            dragonDefeatedCount = normalizedMeta.dragonDefeatedCount.coerceAtLeast(0),
            dragonBestTimeMs = normalizedMeta.dragonBestTimeMs.coerceAtLeast(0L),
            activeFurnaceRecipeId = normalizedMeta.activeFurnaceRecipeId,
            furnaceFuelCharges = normalizedMeta.furnaceFuelCharges.coerceAtLeast(0),
            furnaceElapsed = safeFloat(normalizedMeta.furnaceElapsed, 0f, 0f, 600f),
            burnTimer = safeFloat(normalizedMeta.burnTimer, 0f, 0f, 30f),
            poisonTimer = safeFloat(normalizedMeta.poisonTimer, 0f, 0f, 30f),
            slowTimer = safeFloat(normalizedMeta.slowTimer, 0f, 0f, 30f),
            lastSavedAt = now,
            worldSeed = normalizedMeta.worldSeed,
            chunksX = normalizedMeta.chunksX,
            chunksY = normalizedMeta.chunksY,
            chunksZ = normalizedMeta.chunksZ,
            seaLevel = normalizedMeta.seaLevel,
            altarX = normalizedMeta.altarX,
            altarY = normalizedMeta.altarY,
            altarZ = normalizedMeta.altarZ,
            portalX = normalizedMeta.portalX,
            portalY = normalizedMeta.portalY,
            portalZ = normalizedMeta.portalZ,
            spawnX = normalizedMeta.spawnX,
            spawnY = normalizedMeta.spawnY,
            spawnZ = normalizedMeta.spawnZ,
            viewDistanceChunks = normalizedMeta.viewDistanceChunks.coerceIn(2, 10),
            skillsBlob = normalizedMeta.skillsBlob,
        )
        val blob = WorldBackupCodec.encode(normalizedSnapshot, savedAtMs = now)
        val worldSlotEntity = WorldSlotEntity(
            slotId = slotId,
            worldName = worldName,
            worldModeName = metaEntity.worldModeName,
            blocksMined = metaEntity.blocksMined,
            phaseIndex = metaEntity.phaseIndex,
            discoveredBiomeCount = BiomeRegistry.discoveredCount(metaEntity.discoveredBiomesMask),
            isActive = makeActive,
            createdAt = createdAt,
            lastSavedAt = now,
            snapshotBlob = blob,
            worldSeed = normalizedMeta.worldSeed,
        )

        if (!makeActive) {
            dao.upsertWorldSlot(worldSlotEntity)
            return@withContext
        }

        val chunkEntities = normalizedSnapshot.chunks.mapIndexed { idx, bytes -> ChunkDataEntity(idx, bytes) }
        val slotEntities = normalizedSnapshot.slots.mapIndexed { idx, slot ->
            InventorySlotEntity(idx, slot.itemId, slot.count, slot.durability, slot.enchant)
        }
        val bossEntities = normalizedSnapshot.bossProgress.map {
            BossProgressEntity(it.bossId, it.defeatCount, it.bestKillTimeMs, it.trophyUnlocked)
        }
        val animalEntities = normalizedSnapshot.animals.map {
            PassiveAnimalEntity(
                it.id, it.kindName, it.x, it.y, it.z, it.yaw, it.fedTimer, it.produceTimer,
                sizeScale = safeFloat(it.sizeScale, 1.0f, 0.5f, 1.5f),
                isBaby = it.isBaby,
                growthTimer = safeFloat(it.growthTimer, 0f, 0f, 600f),
                isSheared = it.isSheared,
                woolRegrowTimer = safeFloat(it.woolRegrowTimer, 0f, 0f, 600f),
            )
        }
        val growthEntities = normalizedSnapshot.growthNodes.map {
            GrowthNodeEntity(it.packedCoord, it.blockId, it.age, it.failedRolls.coerceAtLeast(0))
        }
        val waterFlowEntities = normalizedSnapshot.waterFlow.map {
            WaterFlowEntity(it.packedCoord, it.isSource, it.wave)
        }
        val farmlandDryTimerEntities = normalizedSnapshot.farmlandDryTimers.map {
            FarmlandDryTimerEntity(it.packedCoord, safeFloat(it.elapsedSeconds, 0f, 0f, 28f))
        }
        val fireTimerEntities = normalizedSnapshot.fireTimers.map {
            FireTimerEntity(it.packedCoord, safeFloat(it.elapsedSeconds, 0f, 0f, 18f))
        }
        val chestSlotEntities = normalizedSnapshot.chestSlots
            .filter { it.slotIndex in 0 until 18 && it.itemId > 0 && it.count > 0 }
            .map { ChestSlotEntity(it.packedCoord, it.slotIndex, it.itemId, it.count, it.durability, it.enchant) }
        val signTextEntities = normalizedSnapshot.signTexts.map {
            SignTextEntity(it.packedCoord, it.text.take(60))
        }
        val blockStateEntities = normalizedSnapshot.blockStates.map {
            BlockStateEntity(it.packedCoord, it.state)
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
            fireTimers = fireTimerEntities,
            chestSlots = chestSlotEntities,
            signTexts = signTextEntities,
            blockStates = blockStateEntities,
            worldSlot = worldSlotEntity,
        )
    }

    suspend fun switchToSlot(slotId: String): WorldLoadPayload? = withContext(Dispatchers.IO + NonCancellable) {
        val entity = dao.getWorldSlot(slotId) ?: return@withContext null
        val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull() ?: return@withContext null
        val syncedSnap = decoded.snapshot.copy(
            meta = decoded.snapshot.meta.copy(slotId = entity.slotId, worldName = entity.worldName),
        )
        saveWorld(syncedSnap, makeActive = true)
        decoded.payload.copy(meta = syncedSnap.meta)
    }

    suspend fun importBackupAsSlot(
        decoded: DecodedWorldBackup,
        activate: Boolean,
        overrideSlotId: String? = null,
        overrideWorldName: String? = null,
    ): WorldLoadPayload = withContext(Dispatchers.IO + NonCancellable) {
        val targetSlotId = (overrideSlotId ?: decoded.summary.slotId).ifBlank { WorldMetaData.DEFAULT_SLOT_ID }
        val targetName = (overrideWorldName ?: decoded.summary.worldName).ifBlank { WorldMetaData.DEFAULT_WORLD_NAME }
        val snap = decoded.snapshot.copy(
            meta = decoded.snapshot.meta.copy(slotId = targetSlotId, worldName = targetName),
        )
        saveWorld(snap, makeActive = activate)
        decoded.payload.copy(meta = snap.meta)
    }

    suspend fun renameSlot(slotId: String, newName: String): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        val entity = dao.getWorldSlot(slotId) ?: return@withContext false
        val cleaned = newName.trim().take(28).ifEmpty { return@withContext false }
        val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull()
        val newBlob = if (decoded != null) {
            val updatedSnap = decoded.snapshot.copy(meta = decoded.snapshot.meta.copy(worldName = cleaned))
            WorldBackupCodec.encode(updatedSnap, savedAtMs = entity.lastSavedAt)
        } else {
            entity.snapshotBlob
        }
        dao.upsertWorldSlot(entity.copy(worldName = cleaned, snapshotBlob = newBlob))
        val curMeta = dao.getMeta()
        if (curMeta != null && curMeta.slotId == slotId) {
            dao.upsertMeta(curMeta.copy(worldName = cleaned))
        }
        true
    }

    suspend fun deleteSlot(slotId: String): WorldLoadPayload? = withContext(Dispatchers.IO + NonCancellable) {
        val existing = dao.getWorldSlot(slotId)
        dao.deleteStreamedChunksForSlot(slotId)
        dao.deleteWorldSlot(slotId)
        val remaining = dao.getAllWorldSlots()
        if (existing?.isActive == true) {
            val next = remaining.firstOrNull()
            if (next != null) {
                return@withContext switchToSlot(next.slotId)
            } else {
                dao.clearAllTransaction()
                return@withContext WorldLoadPayload(
                    meta = WorldMetaData(),
                    chunks = emptyList(),
                    slots = emptyList(),
                    bossProgress = List(5) { BossProgressRecord(it) },
                    isNewWorld = true,
                )
            }
        }
        null
    }

    suspend fun clearAll() = withContext(Dispatchers.IO + NonCancellable) {
        dao.clearAllTransaction()
        dao.clearAllStreamedChunks()
        dao.getAllWorldSlots().forEach { dao.deleteWorldSlot(it.slotId) }
    }

    suspend fun saveStreamedColumns(slotId: String, columns: List<StreamedColumn>) = withContext(Dispatchers.IO + NonCancellable) {
        if (columns.isEmpty()) return@withContext
        val entities = ArrayList<StreamedChunkEntity>(columns.size * 2)
        for (col in columns) {
            col.voxels.forEachIndexed { cy, bytes ->
                entities.add(StreamedChunkEntity(slotId, col.cx, col.cz, cy, bytes))
            }
        }
        dao.upsertStreamedChunks(entities)
    }

    suspend fun loadStreamedColumn(slotId: String, cx: Int, cz: Int, chunksY: Int): StreamedColumn? = withContext(Dispatchers.IO) {
        val rows = dao.getStreamedColumn(slotId, cx, cz)
        if (rows.isEmpty()) return@withContext null
        val col = StreamedColumn(cx, cz, chunksY)
        for (row in rows) {
            if (row.chunkY in 0 until chunksY && row.voxels.size == WorldGrid.VOXELS_PER_CHUNK) {
                row.voxels.copyInto(col.voxels[row.chunkY])
            }
        }
        col.hasGenerated = true
        col.needsSave = false
        col
    }

    suspend fun getStreamedChunkCount(slotId: String): Int = withContext(Dispatchers.IO) {
        dao.getStreamedChunkCount(slotId)
    }
}
