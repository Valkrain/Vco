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
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaWorldUnlockLedger
import com.example.game.core.CameraMode
import com.example.game.core.CddaCharacterBuild
import com.example.game.core.CddaCharacterRuntimeCodec
import com.example.game.core.CddaCharacterRuntimeState
import com.example.game.core.CddaCharacterSummary
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaProfessionId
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
    val cddaSaveVersion: Int = 0,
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
            worldSeed == other.worldSeed &&
            cddaSaveVersion == other.cddaSaveVersion &&
            snapshotBlob.contentEquals(other.snapshotBlob)
    }

    override fun hashCode(): Int = slotId.hashCode()
}

@Entity(
    tableName = "cdda_characters",
    indices = [Index("slotId")],
)
data class CddaCharacterEntity(
    @PrimaryKey val characterId: String,
    val slotId: String,
    val characterName: String,
    val professionName: String,
    val buildBlob: String,
    val runtimeBlob: String,
    val isAlive: Boolean = true,
    val isActiveInWorld: Boolean = false,
    val createdAt: Long = 0L,
    val lastPlayedAt: Long = 0L,
)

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
    val spoilSeconds: Float = 0f,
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
    val spoilSeconds: Float = 0f,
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

    @Query("SELECT * FROM cdda_characters ORDER BY isActiveInWorld DESC, lastPlayedAt DESC")
    fun observeAllCharacters(): Flow<List<CddaCharacterEntity>>

    @Query("SELECT * FROM cdda_characters WHERE slotId = :slotId ORDER BY isActiveInWorld DESC, lastPlayedAt DESC")
    fun observeCharactersForSlot(slotId: String): Flow<List<CddaCharacterEntity>>

    @Query("SELECT * FROM cdda_characters WHERE slotId = :slotId ORDER BY isActiveInWorld DESC, lastPlayedAt DESC")
    suspend fun getCharactersForSlot(slotId: String): List<CddaCharacterEntity>

    @Query("SELECT * FROM cdda_characters WHERE characterId = :characterId LIMIT 1")
    suspend fun getCharacter(characterId: String): CddaCharacterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCharacter(character: CddaCharacterEntity)

    @Query("UPDATE cdda_characters SET isActiveInWorld = 0 WHERE slotId = :slotId")
    suspend fun clearActiveCharacterForSlot(slotId: String)

    @Query("UPDATE cdda_characters SET isActiveInWorld = 1 WHERE characterId = :characterId")
    suspend fun markCharacterActive(characterId: String)

    @Query("DELETE FROM cdda_characters WHERE characterId = :characterId")
    suspend fun deleteCharacter(characterId: String)

    @Query("DELETE FROM cdda_characters WHERE slotId = :slotId")
    suspend fun deleteCharactersForSlot(slotId: String)

    @Query("DELETE FROM cdda_characters")
    suspend fun clearAllCharacters()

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
        CddaCharacterEntity::class,
    ],
    version = 19,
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

        internal val MIGRATION_17_18 = object : androidx.room.migration.Migration(17, 18) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `inventory_slots` ADD COLUMN `spoilSeconds` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `chest_slots` ADD COLUMN `spoilSeconds` REAL NOT NULL DEFAULT 0.0")
            }
        }

        internal val MIGRATION_18_19 = object : androidx.room.migration.Migration(18, 19) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `world_slots` ADD COLUMN `cddaSaveVersion` INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `cdda_characters` (
                        `characterId` TEXT NOT NULL,
                        `slotId` TEXT NOT NULL,
                        `characterName` TEXT NOT NULL,
                        `professionName` TEXT NOT NULL,
                        `buildBlob` TEXT NOT NULL,
                        `runtimeBlob` TEXT NOT NULL,
                        `isAlive` INTEGER NOT NULL,
                        `isActiveInWorld` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `lastPlayedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`characterId`)
                    )
                    """.trimIndent(),
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cdda_characters_slotId` ON `cdda_characters` (`slotId`)",
                )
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
                        MIGRATION_17_18,
                        MIGRATION_18_19,
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
    }
}

data class CddaCharacterDeleteResult(
    val deletedActiveCharacter: Boolean,
    val fallbackPayload: WorldLoadPayload?,
    val remainingInWorld: Int,
)

class WorldSaveRepository(private val dao: WorldSaveDao) {

    val metaFlow: Flow<WorldMetaEntity?> = dao.observeMeta()

    val slotsFlow: Flow<List<WorldSlotEntity>> = dao.observeWorldSlots()

    val charactersFlow: Flow<List<CddaCharacterEntity>> = dao.observeAllCharacters()

    private fun safeFloat(value: Float, fallback: Float, min: Float, max: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else fallback

    fun isLegacyIncompatibleSlot(entity: WorldSlotEntity): Boolean {
        val mode = runCatching { WorldMode.valueOf(entity.worldModeName) }.getOrDefault(WorldMode.FORGIVING)
        return mode == WorldMode.TIME_FREEZE_DEBUG && entity.cddaSaveVersion < CDDA_TIER5_SAVE_VERSION
    }

    fun isLegacyIncompatiblePayload(payload: WorldLoadPayload): Boolean =
        !payload.isNewWorld && CddaLockSystem.isLegacyCddaSave(payload.meta.worldMode, payload.meta.skillsBlob)

    fun CddaCharacterEntity.toSummary(): CddaCharacterSummary {
        val build = CddaCharacterBuild.deserialize(buildBlob)
        val prof = build?.profession
            ?: runCatching { CddaProfessionId.valueOf(professionName) }.getOrDefault(CddaProfessionId.EVACUEE)
        return CddaCharacterSummary(
            characterId = characterId,
            slotId = slotId,
            characterName = characterName.ifBlank { build?.characterName ?: "Survivor" },
            profession = prof,
            strength = build?.strength ?: CddaCharacterBuild.BASE_STAT,
            dexterity = build?.dexterity ?: CddaCharacterBuild.BASE_STAT,
            intelligence = build?.intelligence ?: CddaCharacterBuild.BASE_STAT,
            perception = build?.perception ?: CddaCharacterBuild.BASE_STAT,
            traitCount = build?.traits?.size ?: 0,
            isAlive = isAlive,
            isActiveInWorld = isActiveInWorld,
            createdAtMs = createdAt,
            lastPlayedAtMs = lastPlayedAt,
        )
    }

    suspend fun getAllSlots(): List<WorldSlotSummary> = withContext(Dispatchers.IO) {
        val slots = dao.getAllWorldSlots()
        val allChars = slots.associate { slot ->
            slot.slotId to dao.getCharactersForSlot(slot.slotId)
        }
        slots.map { entity ->
            val chars = allChars[entity.slotId].orEmpty()
            val activeChar = chars.firstOrNull { it.isActiveInWorld } ?: chars.firstOrNull()
            val mode = runCatching { WorldMode.valueOf(entity.worldModeName) }.getOrDefault(WorldMode.FORGIVING)
            val unlockCount = if (mode == WorldMode.TIME_FREEZE_DEBUG) {
                getWorldUnlocksForSlot(entity.slotId).totalCount()
            } else 0
            entity.toSummary(
                characterCount = chars.size,
                activeCharacterName = activeChar?.characterName.orEmpty(),
                worldUnlockCount = unlockCount,
            )
        }
    }

    private val dayNumberBySlot = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private val worldUnlocksBySlot = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun extractDayNumber(skillsBlob: String): Int {
        val clk = CddaLockSystem.extractMetaSection(skillsBlob, "CLK")?.toDoubleOrNull() ?: return 1
        if (!clk.isFinite() || clk < 0.0) return 1
        return (clk / 86_400.0).toInt().coerceAtLeast(0) + 1
    }

    suspend fun getDayNumberForSlot(slotId: String): Int = withContext(Dispatchers.IO) {
        dayNumberBySlot[slotId]?.let { return@withContext it }
        val entity = dao.getWorldSlot(slotId) ?: return@withContext 1
        val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull() ?: return@withContext 1
        val day = extractDayNumber(decoded.snapshot.meta.skillsBlob)
        dayNumberBySlot[slotId] = day
        day
    }

    suspend fun getWorldUnlocksForSlot(slotId: String): CddaWorldUnlockLedger = withContext(Dispatchers.IO) {
        worldUnlocksBySlot[slotId]?.let { return@withContext CddaWorldUnlockLedger.fromSerialized(it) }
        val entity = dao.getWorldSlot(slotId) ?: return@withContext CddaWorldUnlockLedger()
        val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull() ?: return@withContext CddaWorldUnlockLedger()
        val raw = CddaLockSystem.extractMetaSection(decoded.snapshot.meta.skillsBlob, "WUNL").orEmpty()
        worldUnlocksBySlot[slotId] = raw
        CddaWorldUnlockLedger.fromSerialized(raw)
    }

    suspend fun getCharactersForSlot(slotId: String): List<CddaCharacterSummary> = withContext(Dispatchers.IO) {
        dao.getCharactersForSlot(slotId).map { it.toSummary() }
    }

    fun WorldSlotEntity.toSummary(
        characterCount: Int = 0,
        activeCharacterName: String = "",
        worldUnlockCount: Int = 0,
    ): WorldSlotSummary {
        val mode = runCatching { WorldMode.valueOf(worldModeName) }.getOrDefault(WorldMode.FORGIVING)
        return WorldSlotSummary(
            slotId = slotId,
            worldName = worldName,
            worldMode = mode,
            blocksMined = blocksMined,
            phaseIndex = phaseIndex,
            discoveredBiomeCount = discoveredBiomeCount,
            isActive = isActive,
            createdAtMs = createdAt,
            lastSavedAtMs = lastSavedAt,
            worldSeed = worldSeed,
            isLegacyIncompatible = (mode == WorldMode.TIME_FREEZE_DEBUG && cddaSaveVersion < CDDA_TIER5_SAVE_VERSION),
            characterCount = characterCount,
            activeCharacterName = activeCharacterName,
            worldUnlockCount = worldUnlockCount,
        )
    }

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
            .map {
                it.slotIndex to InventorySlot(
                    it.itemId,
                    it.count,
                    it.durability,
                    it.enchant,
                    safeFloat(it.spoilSeconds, 0f, 0f, 1_000_000f),
                )
            }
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
            .filter { it.slotIndex in 0 until 27 && it.itemId > 0 && it.count > 0 }
            .map {
                ChestSlotSave(
                    it.packedCoord,
                    it.slotIndex,
                    it.itemId,
                    it.count,
                    it.durability,
                    it.enchant,
                    safeFloat(it.spoilSeconds, 0f, 0f, 1_000_000f),
                )
            }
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
        val extractedCddaVer = if (isStreaming) {
            CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "CVER")?.toIntOrNull() ?: 0
        } else 0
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
            cddaSaveVersion = extractedCddaVer,
        )

        if (isStreaming && extractedCddaVer >= CDDA_TIER5_SAVE_VERSION) {
            dayNumberBySlot[slotId] = extractDayNumber(normalizedMeta.skillsBlob)
            worldUnlocksBySlot[slotId] = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "WUNL").orEmpty()
            val charBuild = CddaCharacterBuild.deserialize(
                CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "CBLD"),
            ) ?: CddaCharacterBuild.defaultSurvivor(
                characterId = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "CHID")
                    ?.ifBlank { CddaCharacterBuild.DEFAULT_CHARACTER_ID }
                    ?: CddaCharacterBuild.DEFAULT_CHARACTER_ID,
            )
            val charId = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "CHID")
                ?.ifBlank { charBuild.characterId }
                ?: charBuild.characterId
            val normalizedBuild = charBuild.copy(characterId = charId)
            val isAlive = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "CALV") != "0"
            val flashlightOn = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "CFL") == "1"
            val existingChar = dao.getCharacter(charId)
            val pureSkills = CddaLockSystem.baseSkillsPart(normalizedMeta.skillsBlob)
                .split(',')
                .filter { tok -> tok.isNotBlank() && !tok.trim().startsWith("u:") }
                .joinToString(",")
            val survivalPart = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "SURV").orEmpty()
            val bionicsPart = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "BION").orEmpty()
            val mutationsPart = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "MUTS").orEmpty()
            val martialArtsPart = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "MART").orEmpty()
            val hazardPart = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "HAZD").orEmpty()
            val weakpointsPart = CddaLockSystem.extractMetaSection(normalizedMeta.skillsBlob, "WKPT").orEmpty()
            val slotPairs = normalizedSnapshot.slots.mapIndexedNotNull { idx, sl -> if (!sl.isEmpty) idx to sl else null }
            val runtimeBlob = CddaCharacterRuntimeCodec.encode(
                CddaCharacterRuntimeState(
                    playerX = safePlayerX,
                    playerY = metaEntity.playerY,
                    playerZ = safePlayerZ,
                    yaw = metaEntity.yaw,
                    pitch = metaEntity.pitch,
                    selectedHotbarIndex = metaEntity.selectedHotbarIndex,
                    flashlightOn = flashlightOn,
                    isAlive = isAlive,
                    skillsBlob = pureSkills,
                    survivalBlob = survivalPart,
                    slots = slotPairs,
                    bionicsBlob = bionicsPart,
                    mutationsBlob = mutationsPart,
                    martialArtsBlob = martialArtsPart,
                    hazardBlob = hazardPart,
                    weakpointsBlob = weakpointsPart,
                ),
            )
            dao.clearActiveCharacterForSlot(slotId)
            dao.upsertCharacter(
                CddaCharacterEntity(
                    characterId = charId,
                    slotId = slotId,
                    characterName = normalizedBuild.characterName,
                    professionName = normalizedBuild.profession.name,
                    buildBlob = normalizedBuild.serialize(),
                    runtimeBlob = runtimeBlob,
                    isAlive = isAlive,
                    isActiveInWorld = true,
                    createdAt = existingChar?.createdAt ?: now,
                    lastPlayedAt = now,
                ),
            )
        }

        if (!makeActive) {
            dao.upsertWorldSlot(worldSlotEntity)
            return@withContext
        }

        val chunkEntities = normalizedSnapshot.chunks.mapIndexed { idx, bytes -> ChunkDataEntity(idx, bytes) }
        val slotEntities = normalizedSnapshot.slots.mapIndexed { idx, slot ->
            InventorySlotEntity(
                idx,
                slot.itemId,
                slot.count,
                slot.durability,
                slot.enchant,
                safeFloat(slot.spoilSeconds, 0f, 0f, 1_000_000f),
            )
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
            .filter { it.slotIndex in 0 until 27 && it.itemId > 0 && it.count > 0 }
            .map {
                ChestSlotEntity(
                    it.packedCoord,
                    it.slotIndex,
                    it.itemId,
                    it.count,
                    it.durability,
                    it.enchant,
                    safeFloat(it.spoilSeconds, 0f, 0f, 1_000_000f),
                )
            }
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

    /** Overlays a specific CDDA character's build + runtime state onto a decoded persistent world snapshot. */
    private fun applyCharacterOverlayToWorld(
        baseSnapshot: SaveSnapshot,
        slotId: String,
        worldName: String,
        build: CddaCharacterBuild,
        runtime: CddaCharacterRuntimeState,
    ): Pair<SaveSnapshot, WorldLoadPayload> {
        val m = baseSnapshot.meta
        val sharedUnlocked = CddaLockSystem.decodeUnlocked(m.skillsBlob)
        val mergedSkillsBlob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = runtime.skillsBlob,
            unlocked = sharedUnlocked,
            survivalBlob = runtime.survivalBlob,
            zombieBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "ZOMB").orEmpty(),
            clockSeconds = CddaLockSystem.extractMetaSection(m.skillsBlob, "CLK")?.toDoubleOrNull(),
            ghostsBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "BLUE").orEmpty(),
            worldBoundsBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "WBND").orEmpty(),
            overmapBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "OMAP").orEmpty(),
            weatherBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "WTHR").orEmpty(),
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            activeCharacterId = build.characterId,
            characterBuildBlob = build.serialize(),
            characterAlive = runtime.isAlive,
            characterFlashlightOn = runtime.flashlightOn,
            worldUnlocksBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "WUNL").orEmpty(),
            bionicsBlob = runtime.bionicsBlob,
            mutationsBlob = runtime.mutationsBlob,
            powerGridBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "GRID").orEmpty(),
            trapsBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "TRAP").orEmpty(),
            metabolismBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "METB").orEmpty(),
            preservationBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "PRES").orEmpty(),
            fireBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "FIRE").orEmpty(),
            corpsesBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "CORP").orEmpty(),
            boilStationsBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "BOIL").orEmpty(),
            martialArtsBlob = runtime.martialArtsBlob,
            hazardBlob = runtime.hazardBlob,
            weakpointsBlob = runtime.weakpointsBlob,
            physicalFluidsBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "FLUIDS").orEmpty(),
            powerCablesBlob = CddaLockSystem.extractMetaSection(m.skillsBlob, "CABLES").orEmpty(),
        )
        val slotArray = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        for ((idx, sl) in runtime.slots) {
            if (idx in slotArray.indices) slotArray[idx] = sl
        }
        val updatedMeta = m.copy(
            slotId = slotId,
            worldName = worldName,
            playerX = runtime.playerX,
            playerY = runtime.playerY,
            playerZ = runtime.playerZ,
            yaw = runtime.yaw,
            pitch = runtime.pitch,
            selectedHotbarIndex = runtime.selectedHotbarIndex.coerceIn(0, 8),
            skillsBlob = mergedSkillsBlob,
        )
        val updatedSnap = baseSnapshot.copy(
            meta = updatedMeta,
            slots = slotArray,
        )
        val payload = WorldLoadPayload(
            meta = updatedMeta,
            chunks = updatedSnap.chunks.mapIndexed { idx, bytes -> idx to bytes },
            slots = runtime.slots,
            bossProgress = updatedSnap.bossProgress,
            animals = updatedSnap.animals,
            growthNodes = updatedSnap.growthNodes,
            waterFlow = updatedSnap.waterFlow,
            farmlandDryTimers = updatedSnap.farmlandDryTimers,
            fireTimers = updatedSnap.fireTimers,
            chestSlots = updatedSnap.chestSlots,
            signTexts = updatedSnap.signTexts,
            blockStates = updatedSnap.blockStates,
            isNewWorld = false,
        )
        return updatedSnap to payload
    }

    suspend fun switchToSlot(slotId: String): WorldLoadPayload? = withContext(Dispatchers.IO + NonCancellable) {
        val entity = dao.getWorldSlot(slotId) ?: return@withContext null
        if (isLegacyIncompatibleSlot(entity)) return@withContext null
        val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull() ?: return@withContext null
        if (CddaLockSystem.isLegacyCddaSave(decoded.snapshot.meta.worldMode, decoded.snapshot.meta.skillsBlob)) {
            return@withContext null
        }
        // For CDDA worlds, if an active character record exists, ensure it's loaded cleanly
        if (decoded.snapshot.meta.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val chars = dao.getCharactersForSlot(slotId)
            val chosen = chars.firstOrNull { it.isActiveInWorld && it.isAlive }
                ?: chars.firstOrNull { it.isActiveInWorld }
                ?: chars.firstOrNull { it.isAlive }
                ?: chars.firstOrNull()
            if (chosen != null) {
                val build = CddaCharacterBuild.deserialize(chosen.buildBlob)
                val runtime = CddaCharacterRuntimeCodec.decode(chosen.runtimeBlob)
                if (build != null && runtime != null) {
                    val (snap, payload) = applyCharacterOverlayToWorld(decoded.snapshot, entity.slotId, entity.worldName, build, runtime)
                    saveWorld(snap, makeActive = true)
                    return@withContext payload
                }
            }
        }
        val syncedSnap = decoded.snapshot.copy(
            meta = decoded.snapshot.meta.copy(slotId = entity.slotId, worldName = entity.worldName),
        )
        saveWorld(syncedSnap, makeActive = true)
        decoded.payload.copy(meta = syncedSnap.meta)
    }

    /** Switches to a specific survivor inside an existing persistent CDDA world, preserving shared world state. */
    suspend fun switchToCddaCharacter(slotId: String, characterId: String): WorldLoadPayload? =
        withContext(Dispatchers.IO + NonCancellable) {
            val entity = dao.getWorldSlot(slotId) ?: return@withContext null
            if (isLegacyIncompatibleSlot(entity)) return@withContext null
            val charEntity = dao.getCharacter(characterId)?.takeIf { it.slotId == slotId } ?: return@withContext null
            val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull() ?: return@withContext null
            val build = CddaCharacterBuild.deserialize(charEntity.buildBlob) ?: return@withContext null
            val runtime = CddaCharacterRuntimeCodec.decode(charEntity.runtimeBlob) ?: return@withContext null
            val (snap, payload) = applyCharacterOverlayToWorld(decoded.snapshot, entity.slotId, entity.worldName, build, runtime)
            saveWorld(snap, makeActive = true)
            payload
        }

    /** Adds a brand-new survivor into an existing persistent CDDA world without resetting terrain, chests, zombies, or clock. */
    suspend fun addNewCharacterToExistingWorld(slotId: String, build: CddaCharacterBuild): WorldLoadPayload? =
        withContext(Dispatchers.IO + NonCancellable) {
            val entity = dao.getWorldSlot(slotId) ?: return@withContext null
            if (isLegacyIncompatibleSlot(entity)) return@withContext null
            val decoded = runCatching { WorldBackupCodec.decode(entity.snapshotBlob) }.getOrNull() ?: return@withContext null
            val meta = decoded.snapshot.meta
            if (meta.worldMode != WorldMode.TIME_FREEZE_DEBUG) return@withContext null
            val runtime = CddaCharacterRuntimeCodec.buildStarterRuntimeForCharacter(
                build = build,
                spawnX = meta.spawnX,
                spawnY = meta.spawnY,
                spawnZ = meta.spawnZ,
            )
            val (snap, payload) = applyCharacterOverlayToWorld(decoded.snapshot, entity.slotId, entity.worldName, build, runtime)
            saveWorld(snap, makeActive = true)
            payload
        }

    /** Deletes a single survivor from a CDDA world while keeping the persistent world and other survivors intact. */
    suspend fun deleteCddaCharacter(slotId: String, characterId: String): CddaCharacterDeleteResult =
        withContext(Dispatchers.IO + NonCancellable) {
            val existing = dao.getCharacter(characterId)
            val wasActiveInWorld = existing?.isActiveInWorld == true
            val activeWorldMeta = dao.getMeta()
            val isCurrentLoadedWorld = activeWorldMeta?.slotId == slotId
            dao.deleteCharacter(characterId)
            val remaining = dao.getCharactersForSlot(slotId)
            if (wasActiveInWorld && remaining.isNotEmpty()) {
                val nextChar = remaining.firstOrNull { it.isAlive } ?: remaining.first()
                dao.clearActiveCharacterForSlot(slotId)
                dao.markCharacterActive(nextChar.characterId)
                val fallback = if (isCurrentLoadedWorld) {
                    switchToCddaCharacter(slotId, nextChar.characterId)
                } else {
                    // Refresh stored world slot snapshot to point to the next character without switching active world
                    val slotEntity = dao.getWorldSlot(slotId)
                    val decoded = slotEntity?.let { runCatching { WorldBackupCodec.decode(it.snapshotBlob) }.getOrNull() }
                    val build = CddaCharacterBuild.deserialize(nextChar.buildBlob)
                    val runtime = CddaCharacterRuntimeCodec.decode(nextChar.runtimeBlob)
                    if (slotEntity != null && decoded != null && build != null && runtime != null) {
                        val (snap, _) = applyCharacterOverlayToWorld(decoded.snapshot, slotEntity.slotId, slotEntity.worldName, build, runtime)
                        saveWorld(snap, makeActive = false)
                    }
                    null
                }
                return@withContext CddaCharacterDeleteResult(
                    deletedActiveCharacter = isCurrentLoadedWorld,
                    fallbackPayload = fallback,
                    remainingInWorld = remaining.size,
                )
            }
            CddaCharacterDeleteResult(
                deletedActiveCharacter = wasActiveInWorld && isCurrentLoadedWorld,
                fallbackPayload = null,
                remainingInWorld = remaining.size,
            )
        }

    suspend fun importBackupAsSlot(
        decoded: DecodedWorldBackup,
        activate: Boolean,
        overrideSlotId: String? = null,
        overrideWorldName: String? = null,
    ): WorldLoadPayload = withContext(Dispatchers.IO + NonCancellable) {
        if (CddaLockSystem.isLegacyCddaSave(decoded.snapshot.meta.worldMode, decoded.snapshot.meta.skillsBlob)) {
            throw IllegalStateException(
                "Pre-Tier-3B Cataclysm backup \"${decoded.summary.worldName}\" requires a v3 save and cannot be restored.",
            )
        }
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
        dao.deleteCharactersForSlot(slotId)
        dao.deleteWorldSlot(slotId)
        val remaining = dao.getAllWorldSlots()
        if (existing?.isActive == true) {
            val next = remaining.firstOrNull { !isLegacyIncompatibleSlot(it) }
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
        dao.clearAllCharacters()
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
