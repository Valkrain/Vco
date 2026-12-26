package com.example.game.data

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
import com.example.game.core.ProgressionRegistry
import com.example.game.core.SaveSnapshot
import com.example.game.core.SignTextSave
import com.example.game.core.WaterFlowSave
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class BackupSummary(
    val worldMode: WorldMode,
    val blocksMined: Int,
    val phaseIndex: Int,
    val discoveredBiomeCount: Int,
    val savedAtMs: Long,
    val slotId: String = WorldMetaData.DEFAULT_SLOT_ID,
    val worldName: String = WorldMetaData.DEFAULT_WORLD_NAME,
    val worldSeed: Long = 0L,
) {
    val phaseName: String
        get() = ProgressionRegistry.phases[phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)].name
}

data class DecodedWorldBackup(
    val snapshot: SaveSnapshot,
    val payload: WorldLoadPayload,
    val summary: BackupSummary,
)

/**
 * Compact portable binary+GZIP codec for saving/restoring a complete VoidCraft world
 * outside private app storage (so saves survive uninstall & reinstall).
 */
object WorldBackupCodec {
    const val BACKUP_FILE_NAME = "voidcraft_save.vcraft"
    private const val MAGIC = 0x56435356 // "VCSV"
    private const val FORMAT_VERSION_V1 = 1
    private const val FORMAT_VERSION_V2 = 2
    private const val FORMAT_VERSION_V3 = 3
    private const val FORMAT_VERSION_V4 = 4
    private const val FORMAT_VERSION_V5 = 5
    private const val FORMAT_VERSION_V6 = 6
    private const val FORMAT_VERSION_V7 = 7
    private const val FORMAT_VERSION_V8 = 8
    private const val FORMAT_VERSION_V9 = 9
    private const val FORMAT_VERSION = 10
    private const val MAX_DECOMPRESSED_BYTES = 32L * 1024L * 1024L
    private const val MAX_SKILLS_BLOB_BYTES = 4 * 1024 * 1024

    private class BoundedInputStream(
        source: InputStream,
        private val maxBytes: Long,
    ) : FilterInputStream(source) {
        private var bytesRead = 0L

        override fun read(): Int {
            val b = super.read()
            if (b != -1) {
                bytesRead++
                if (bytesRead > maxBytes) {
                    throw IllegalArgumentException("VoidCraft backup exceeds maximum supported size")
                }
            }
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = super.read(b, off, len)
            if (n > 0) {
                bytesRead += n
                if (bytesRead > maxBytes) {
                    throw IllegalArgumentException("VoidCraft backup exceeds maximum supported size")
                }
            }
            return n
        }
    }

    fun backupFileNameForSlot(slotId: String): String {
        val clean = slotId.replace(Regex("[^a-zA-Z0-9_-]"), "_").trim('_').ifBlank { "default" }
        return if (clean == WorldMetaData.DEFAULT_SLOT_ID) {
            BACKUP_FILE_NAME
        } else {
            "voidcraft_${clean}.vcraft"
        }
    }

    private fun safeFloat(value: Float, fallback: Float, min: Float, max: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else fallback

    fun encode(snapshot: SaveSnapshot, savedAtMs: Long = System.currentTimeMillis()): ByteArray {
        val out = ByteArrayOutputStream(16_384)
        val headerOut = DataOutputStream(out)
        headerOut.writeInt(MAGIC)
        headerOut.writeInt(FORMAT_VERSION)
        headerOut.writeLong(savedAtMs)
        headerOut.flush()

        GZIPOutputStream(out).use { gz ->
            val d = DataOutputStream(gz)
            val m = snapshot.meta
            d.writeUTF(m.worldMode.name)
            d.writeInt(m.blocksMined.coerceAtLeast(0))
            d.writeInt(m.phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex))
            d.writeInt(m.discoveredBiomesMask and BiomeRegistry.ALL_BIOMES_MASK)
            d.writeFloat(safeFloat(m.dayTime, 0.22f, 0f, 1f))
            d.writeFloat(safeFloat(m.worldTime, 0f, 0f, Float.MAX_VALUE))
            d.writeFloat(m.playerX)
            d.writeFloat(m.playerY)
            d.writeFloat(m.playerZ)
            d.writeFloat(m.yaw)
            d.writeFloat(m.pitch)
            d.writeFloat(m.health)
            d.writeFloat(m.maxHealth)
            d.writeFloat(m.hunger)
            d.writeInt(m.xp.coerceAtLeast(0))
            d.writeInt(m.level.coerceAtLeast(1))
            d.writeInt(m.selectedHotbarIndex.coerceIn(0, 8))
            d.writeUTF(m.cameraMode.name)
            d.writeBoolean(m.autoJump)
            d.writeFloat(m.lookSensitivity)
            d.writeFloat(m.fov)
            d.writeBoolean(m.soundEnabled)
            d.writeBoolean(m.showFps)
            d.writeInt(m.coreBlockId.toInt() and 0xFF)
            d.writeBoolean(m.portalUnlocked)
            d.writeInt(m.portalEyesSocketed.coerceIn(0, 6))
            d.writeBoolean(m.portalActive)
            d.writeInt(m.dragonDefeatedCount.coerceAtLeast(0))
            d.writeLong(m.dragonBestTimeMs.coerceAtLeast(0L))
            d.writeUTF(m.activeFurnaceRecipeId ?: "")
            d.writeInt(m.furnaceFuelCharges.coerceAtLeast(0))
            d.writeFloat(m.furnaceElapsed)
            d.writeFloat(m.burnTimer)
            d.writeFloat(m.poisonTimer)
            d.writeFloat(m.slowTimer)

            d.writeInt(snapshot.chunks.size)
            snapshot.chunks.forEachIndexed { idx, bytes ->
                d.writeInt(idx)
                d.writeInt(bytes.size)
                d.write(bytes)
            }

            d.writeInt(snapshot.slots.size)
            snapshot.slots.forEachIndexed { idx, slot ->
                d.writeInt(idx)
                d.writeInt(slot.itemId)
                d.writeInt(slot.count)
                d.writeInt(slot.durability)
                d.writeInt(slot.enchant)
                d.writeFloat(safeFloat(slot.spoilSeconds, 0f, 0f, 1_000_000f))
            }

            d.writeInt(snapshot.bossProgress.size)
            for (bp in snapshot.bossProgress) {
                d.writeInt(bp.bossId)
                d.writeInt(bp.defeatCount)
                d.writeLong(bp.bestKillTimeMs)
                d.writeBoolean(bp.trophyUnlocked)
            }

            d.writeInt(snapshot.animals.size)
            for (a in snapshot.animals) {
                d.writeInt(a.id)
                d.writeUTF(a.kindName)
                d.writeFloat(a.x)
                d.writeFloat(a.y)
                d.writeFloat(a.z)
                d.writeFloat(a.yaw)
                d.writeFloat(a.fedTimer)
                d.writeFloat(a.produceTimer)
                d.writeFloat(a.sizeScale)
                d.writeBoolean(a.isBaby)
                d.writeFloat(a.growthTimer)
                d.writeBoolean(a.isSheared)
                d.writeFloat(a.woolRegrowTimer)
            }

            d.writeInt(snapshot.growthNodes.size)
            for (g in snapshot.growthNodes) {
                d.writeInt(g.packedCoord)
                d.writeInt(g.blockId)
                d.writeFloat(g.age)
                d.writeInt(g.failedRolls)
            }

            d.writeInt(snapshot.waterFlow.size)
            for (wf in snapshot.waterFlow) {
                d.writeInt(wf.packedCoord)
                d.writeBoolean(wf.isSource)
                d.writeInt(wf.wave)
            }

            d.writeInt(snapshot.farmlandDryTimers.size)
            for (ft in snapshot.farmlandDryTimers) {
                d.writeInt(ft.packedCoord)
                d.writeFloat(ft.elapsedSeconds)
            }

            d.writeInt(snapshot.fireTimers.size)
            for (ft in snapshot.fireTimers) {
                d.writeInt(ft.packedCoord)
                d.writeFloat(ft.elapsedSeconds)
            }

            d.writeInt(snapshot.chestSlots.size)
            for (cs in snapshot.chestSlots) {
                d.writeInt(cs.packedCoord)
                d.writeInt(cs.slotIndex)
                d.writeInt(cs.itemId)
                d.writeInt(cs.count)
                d.writeInt(cs.durability)
                d.writeInt(cs.enchant)
                d.writeFloat(safeFloat(cs.spoilSeconds, 0f, 0f, 1_000_000f))
            }

            d.writeInt(snapshot.signTexts.size)
            for (st in snapshot.signTexts) {
                d.writeInt(st.packedCoord)
                d.writeUTF(st.text.take(60))
            }

            d.writeInt(snapshot.blockStates.size)
            for (bs in snapshot.blockStates) {
                d.writeInt(bs.packedCoord)
                d.writeInt(bs.state)
            }
            // Format v2 trailer: multi-slot identity
            d.writeUTF(m.slotId.ifBlank { WorldMetaData.DEFAULT_SLOT_ID }.take(48))
            d.writeUTF(m.worldName.ifBlank { WorldMetaData.DEFAULT_WORLD_NAME }.take(32))
            // Format v3 trailer: biome seed streak & placed biome regions
            d.writeInt(m.seedBagDuplicateStreak.coerceAtLeast(0))
            d.writeInt(m.placedBiomes.size)
            for (region in m.placedBiomes) {
                d.writeInt(region.kind.ordinal)
                d.writeInt(region.minX)
                d.writeInt(region.maxX)
                d.writeInt(region.minY)
                d.writeInt(region.maxY)
                d.writeInt(region.minZ)
                d.writeInt(region.maxZ)
                d.writeInt(region.facingDx)
                d.writeInt(region.facingDz)
            }
            // Format v6 trailer: seed, dimensions, sea level, landmark & spawn coordinates
            d.writeLong(m.worldSeed)
            d.writeInt(m.chunksX)
            d.writeInt(m.chunksY)
            d.writeInt(m.chunksZ)
            d.writeInt(m.seaLevel)
            d.writeInt(m.altarX)
            d.writeInt(m.altarY)
            d.writeInt(m.altarZ)
            d.writeInt(m.portalX)
            d.writeInt(m.portalY)
            d.writeInt(m.portalZ)
            d.writeFloat(m.spawnX)
            d.writeFloat(m.spawnY)
            d.writeFloat(m.spawnZ)
            // Format v7 trailer: variable view distance in chunks
            d.writeInt(m.viewDistanceChunks.coerceIn(2, 10))
            // Format v9 trailer: length-prefixed UTF-8 skills/CDDA blob (supports >64 KB safely)
            val skillsBytes = m.skillsBlob.toByteArray(Charsets.UTF_8)
            d.writeInt(skillsBytes.size)
            d.write(skillsBytes)
            d.flush()
        }
        return out.toByteArray()
    }

    fun decode(bytes: ByteArray): DecodedWorldBackup {
        val rawIn = ByteArrayInputStream(bytes)
        val header = DataInputStream(rawIn)
        val magic = header.readInt()
        require(magic == MAGIC) { "Invalid VoidCraft backup file" }
        val version = header.readInt()
        require(version in FORMAT_VERSION_V1..FORMAT_VERSION) { "Unsupported VoidCraft backup version: $version" }
        val savedAtMs = header.readLong()

        GZIPInputStream(rawIn).use { gz ->
            val d = DataInputStream(BoundedInputStream(gz, MAX_DECOMPRESSED_BYTES))
            val worldMode = runCatching { WorldMode.valueOf(d.readUTF()) }.getOrDefault(WorldMode.FORGIVING)
            val blocksMined = d.readInt().coerceAtLeast(0)
            val phaseIndex = d.readInt().coerceIn(0, ProgressionRegistry.phases.lastIndex)
            val rawTierOrMask = d.readInt()
            val discoveredBiomesMask = if (version >= FORMAT_VERSION_V3) {
                rawTierOrMask and BiomeRegistry.ALL_BIOMES_MASK
            } else {
                0
            }
            val dayTime = safeFloat(d.readFloat(), 0.22f, 0f, 1f)
            val worldTime = safeFloat(d.readFloat(), 0f, 0f, Float.MAX_VALUE)
            val isTraditional = (worldMode == WorldMode.TRADITIONAL)
            val isStreaming = (worldMode == WorldMode.TIME_FREEZE_DEBUG)
            val rawPx = d.readFloat()
            val rawPy = d.readFloat()
            val rawPz = d.readFloat()
            val boundMinX = if (isTraditional) WorldGrid.TRADITIONAL_MIN_X else WorldGrid.WORLD_MIN_X
            val boundMaxX = if (isTraditional) WorldGrid.TRADITIONAL_MAX_X else WorldGrid.WORLD_MAX_X
            val boundMinY = when {
                isTraditional -> WorldGrid.TRADITIONAL_MIN_Y
                isStreaming -> WorldGrid.CDDA_MIN_Y
                else -> 1
            }
            val boundMaxY = when {
                isTraditional -> WorldGrid.TRADITIONAL_MAX_Y
                isStreaming -> WorldGrid.CDDA_MIN_Y + 8 * WorldGrid.CHUNK_SIZE - 1
                else -> WorldGrid.WORLD_MAX_Y
            }
            val boundMinZ = if (isTraditional) WorldGrid.TRADITIONAL_MIN_Z else WorldGrid.WORLD_MIN_Z
            val boundMaxZ = if (isTraditional) WorldGrid.TRADITIONAL_MAX_Z else WorldGrid.WORLD_MAX_Z
            val playerX = if (isStreaming) {
                if (rawPx.isFinite()) rawPx else 0.5f
            } else {
                safeFloat(rawPx, 0.5f, boundMinX + 1f, boundMaxX.toFloat())
            }
            val playerY = safeFloat(rawPy, 1.05f, boundMinY.toFloat(), boundMaxY - 1f)
            val playerZ = if (isStreaming) {
                if (rawPz.isFinite()) rawPz else 0.5f
            } else {
                safeFloat(rawPz, 1.35f, boundMinZ + 1f, boundMaxZ.toFloat())
            }
            val rawYaw = d.readFloat()
            val yaw = if (rawYaw.isFinite()) rawYaw % 360f else 0f
            val pitch = safeFloat(d.readFloat(), -18f, -89f, 89f)
            val rawHealth = d.readFloat()
            val maxHealth = safeFloat(d.readFloat(), 20f, 20f, 36f)
            val health = safeFloat(rawHealth, maxHealth, 1f, maxHealth)
            val hunger = safeFloat(d.readFloat(), 20f, 0f, 20f)
            val xp = d.readInt().coerceAtLeast(0)
            val level = d.readInt().coerceAtLeast(1)
            val selectedHotbarIndex = d.readInt().coerceIn(0, 8)
            val cameraMode = runCatching { CameraMode.valueOf(d.readUTF()) }.getOrDefault(CameraMode.FIRST_PERSON)
            val autoJump = d.readBoolean()
            val lookSensitivity = safeFloat(d.readFloat(), 0.24f, 0.08f, 0.7f)
            val fov = safeFloat(d.readFloat(), 72f, 55f, 95f)
            val soundEnabled = d.readBoolean()
            val showFps = d.readBoolean()
            val coreBlockId = d.readInt().coerceIn(1, BlockId.MAX_ID).toByte()
            val portalUnlocked = d.readBoolean()
            val portalEyesSocketed = d.readInt().coerceIn(0, 6)
            val portalActive = d.readBoolean()
            val dragonDefeatedCount = d.readInt().coerceAtLeast(0)
            val dragonBestTimeMs = d.readLong().coerceAtLeast(0L)
            val furnaceStr = d.readUTF()
            val activeFurnaceRecipeId = furnaceStr.ifEmpty { null }
            val furnaceFuelCharges = d.readInt().coerceAtLeast(0)
            val furnaceElapsed = safeFloat(d.readFloat(), 0f, 0f, 600f)
            val burnTimer = safeFloat(d.readFloat(), 0f, 0f, 30f)
            val poisonTimer = safeFloat(d.readFloat(), 0f, 0f, 30f)
            val slowTimer = safeFloat(d.readFloat(), 0f, 0f, 30f)

            val meta = WorldMetaData(
                worldMode = worldMode,
                blocksMined = blocksMined,
                phaseIndex = phaseIndex,
                discoveredBiomesMask = discoveredBiomesMask,
                dayTime = dayTime,
                worldTime = worldTime,
                playerX = playerX,
                playerY = playerY,
                playerZ = playerZ,
                yaw = yaw,
                pitch = pitch,
                health = health,
                maxHealth = maxHealth,
                hunger = hunger,
                xp = xp,
                level = level,
                selectedHotbarIndex = selectedHotbarIndex,
                cameraMode = cameraMode,
                autoJump = autoJump,
                lookSensitivity = lookSensitivity,
                fov = fov,
                soundEnabled = soundEnabled,
                showFps = showFps,
                coreBlockId = coreBlockId,
                portalUnlocked = portalUnlocked,
                portalEyesSocketed = portalEyesSocketed,
                portalActive = portalActive,
                dragonDefeatedCount = dragonDefeatedCount,
                dragonBestTimeMs = dragonBestTimeMs,
                activeFurnaceRecipeId = activeFurnaceRecipeId,
                furnaceFuelCharges = furnaceFuelCharges,
                furnaceElapsed = furnaceElapsed,
                burnTimer = burnTimer,
                poisonTimer = poisonTimer,
                slowTimer = slowTimer,
            )

            val expectedChunks = if (isTraditional) WorldGrid.TRADITIONAL_TOTAL_CHUNKS else WorldGrid.TOTAL_CHUNKS
            val chunkCount = d.readInt().coerceIn(0, maxOf(expectedChunks, WorldGrid.TRADITIONAL_TOTAL_CHUNKS) * 2)
            val chunkArray = Array(expectedChunks) { ByteArray(WorldGrid.VOXELS_PER_CHUNK) }
            val chunkPairs = ArrayList<Pair<Int, ByteArray>>(expectedChunks)
            repeat(chunkCount) {
                val rawIdx = d.readInt()
                val size = d.readInt()
                require(size in 0..WorldGrid.VOXELS_PER_CHUNK * 2) { "Corrupt chunk size: $size" }
                val buf = ByteArray(size)
                d.readFully(buf)
                val targetIdx = if (version <= FORMAT_VERSION_V2) {
                    WorldGrid.remapLegacy18ChunkIndex(rawIdx) ?: -1
                } else {
                    rawIdx
                }
                if (targetIdx in 0 until expectedChunks && size == WorldGrid.VOXELS_PER_CHUNK) {
                    chunkArray[targetIdx] = buf
                    chunkPairs.add(targetIdx to buf)
                }
            }

            val slotCount = d.readInt().coerceIn(0, InventoryOps.TOTAL_SLOTS * 2)
            val slotArray = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            val slotPairs = ArrayList<Pair<Int, InventorySlot>>(InventoryOps.TOTAL_SLOTS)
            repeat(slotCount) {
                val idx = d.readInt()
                val itemId = d.readInt()
                val count = d.readInt()
                val durability = d.readInt()
                val enchant = d.readInt()
                val spoil = if (version >= FORMAT_VERSION) safeFloat(d.readFloat(), 0f, 0f, 1_000_000f) else 0f
                if (idx in 0 until InventoryOps.TOTAL_SLOTS) {
                    val slot = InventorySlot(itemId, count, durability, enchant, spoil)
                    slotArray[idx] = slot
                    slotPairs.add(idx to slot)
                }
            }

            val bossCount = d.readInt().coerceIn(0, 16)
            val rawBosses = ArrayList<BossProgressRecord>(bossCount)
            repeat(bossCount) {
                val bossId = d.readInt()
                val defeatCount = d.readInt().coerceAtLeast(0)
                val bestKillTimeMs = d.readLong().coerceAtLeast(0L)
                val trophyUnlocked = d.readBoolean()
                if (bossId in 0..4) {
                    rawBosses.add(BossProgressRecord(bossId, defeatCount, bestKillTimeMs, trophyUnlocked))
                }
            }
            val mergedBosses = List(5) { id -> rawBosses.find { it.bossId == id } ?: BossProgressRecord(id) }

            val animalCount = d.readInt().coerceIn(0, 128)
            val animals = ArrayList<PassiveAnimalSave>(animalCount)
            repeat(animalCount) {
                animals.add(
                    PassiveAnimalSave(
                        id = d.readInt(),
                        kindName = d.readUTF(),
                        x = d.readFloat(),
                        y = d.readFloat(),
                        z = d.readFloat(),
                        yaw = d.readFloat(),
                        fedTimer = d.readFloat(),
                        produceTimer = d.readFloat(),
                        sizeScale = if (version >= FORMAT_VERSION_V4) safeFloat(d.readFloat(), 1.0f, 0.5f, 1.5f) else 1.0f,
                        isBaby = if (version >= FORMAT_VERSION_V4) d.readBoolean() else false,
                        growthTimer = if (version >= FORMAT_VERSION_V4) safeFloat(d.readFloat(), 0f, 0f, 600f) else 0f,
                        isSheared = if (version >= FORMAT_VERSION_V6) d.readBoolean() else false,
                        woolRegrowTimer = if (version >= FORMAT_VERSION_V6) safeFloat(d.readFloat(), 0f, 0f, 600f) else 0f,
                    ),
                )
            }

            val growthCount = d.readInt().coerceIn(0, 16_384)
            val growthNodes = ArrayList<GrowthNodeSave>(growthCount)
            repeat(growthCount) {
                growthNodes.add(
                    GrowthNodeSave(
                        packedCoord = d.readInt(),
                        blockId = d.readInt(),
                        age = d.readFloat(),
                        failedRolls = if (version >= FORMAT_VERSION_V6) d.readInt().coerceAtLeast(0) else 0,
                    ),
                )
            }

            val waterCount = d.readInt().coerceIn(0, 16_384)
            val waterFlow = ArrayList<WaterFlowSave>(waterCount)
            repeat(waterCount) {
                waterFlow.add(WaterFlowSave(d.readInt(), d.readBoolean(), d.readInt()))
            }

            val dryCount = d.readInt().coerceIn(0, 16_384)
            val farmlandDryTimers = ArrayList<FarmlandDryTimerSave>(dryCount)
            repeat(dryCount) {
                farmlandDryTimers.add(
                    FarmlandDryTimerSave(
                        d.readInt(),
                        safeFloat(d.readFloat(), 0f, 0f, 28f),
                    ),
                )
            }

            val fireCount = d.readInt().coerceIn(0, 4096)
            val fireTimers = ArrayList<FireTimerSave>(fireCount)
            repeat(fireCount) {
                fireTimers.add(
                    FireTimerSave(
                        d.readInt(),
                        safeFloat(d.readFloat(), 0f, 0f, 18f),
                    ),
                )
            }

            val chestCount = d.readInt().coerceIn(0, 16_384)
            val chestSlots = ArrayList<ChestSlotSave>(chestCount)
            repeat(chestCount) {
                val packed = d.readInt()
                val sIdx = d.readInt()
                val itemId = d.readInt()
                val count = d.readInt()
                val dur = d.readInt()
                val ench = d.readInt()
                val spoil = if (version >= FORMAT_VERSION) safeFloat(d.readFloat(), 0f, 0f, 1_000_000f) else 0f
                if (sIdx in 0 until 27 && itemId > 0 && count > 0) {
                    chestSlots.add(ChestSlotSave(packed, sIdx, itemId, count, dur, ench, spoil))
                }
            }

            val signCount = d.readInt().coerceIn(0, 4096)
            val signTexts = ArrayList<SignTextSave>(signCount)
            repeat(signCount) {
                signTexts.add(SignTextSave(d.readInt(), d.readUTF().take(60)))
            }

            val stateCount = d.readInt().coerceIn(0, 16_384)
            val blockStates = ArrayList<BlockStateSave>(stateCount)
            repeat(stateCount) {
                blockStates.add(BlockStateSave(d.readInt(), d.readInt()))
            }

            val slotId = if (version >= 2) {
                runCatching { d.readUTF() }.getOrDefault("").ifBlank { WorldMetaData.DEFAULT_SLOT_ID }
            } else {
                WorldMetaData.DEFAULT_SLOT_ID
            }
            val worldName = if (version >= 2) {
                runCatching { d.readUTF() }.getOrDefault("").ifBlank { WorldMetaData.DEFAULT_WORLD_NAME }
            } else {
                WorldMetaData.DEFAULT_WORLD_NAME
            }
            val duplicateStreak = if (version >= FORMAT_VERSION_V3) {
                d.readInt().coerceAtLeast(0)
            } else {
                0
            }
            val placedBiomes = if (version >= FORMAT_VERSION_V3) {
                val count = d.readInt().coerceIn(0, 512)
                val list = ArrayList<BiomeRegion>(count)
                repeat(count) {
                    val ord = d.readInt()
                    val minX = d.readInt()
                    val maxX = d.readInt()
                    val minY = d.readInt()
                    val maxY = d.readInt()
                    val minZ = d.readInt()
                    val maxZ = d.readInt()
                    val dx = d.readInt()
                    val dz = d.readInt()
                    val kind = BiomeRegistry.fromOrdinalOrNull(ord)
                    if (kind != null) {
                        list.add(BiomeRegion(kind, minX, maxX, minY, maxY, minZ, maxZ, dx, dz))
                    }
                }
                list
            } else {
                emptyList()
            }
            val worldSeed = if (version >= FORMAT_VERSION_V6) d.readLong() else 0L
            val chunksX = if (version >= FORMAT_VERSION_V6) d.readInt().coerceIn(1, 32) else if (isTraditional) WorldGrid.TRADITIONAL_CHUNKS_X else WorldGrid.CHUNKS_X
            val chunksY = if (version >= FORMAT_VERSION_V6) d.readInt().coerceIn(1, 16) else if (isTraditional) WorldGrid.TRADITIONAL_CHUNKS_Y else WorldGrid.CHUNKS_Y
            val chunksZ = if (version >= FORMAT_VERSION_V6) d.readInt().coerceIn(1, 32) else if (isTraditional) WorldGrid.TRADITIONAL_CHUNKS_Z else WorldGrid.CHUNKS_Z
            val seaLevel = if (version >= FORMAT_VERSION_V6) d.readInt() else if (isTraditional) WorldGrid.TRADITIONAL_SEA_LEVEL else WorldGrid.NO_SEA_LEVEL
            val altarX = if (version >= FORMAT_VERSION_V6) d.readInt() else WorldGrid.ALTAR_X
            val altarY = if (version >= FORMAT_VERSION_V6) d.readInt() else WorldGrid.ALTAR_Y
            val altarZ = if (version >= FORMAT_VERSION_V6) d.readInt() else WorldGrid.ALTAR_Z
            val portalX = if (version >= FORMAT_VERSION_V6) d.readInt() else WorldGrid.PORTAL_X
            val portalY = if (version >= FORMAT_VERSION_V6) d.readInt() else WorldGrid.PORTAL_Y
            val portalZ = if (version >= FORMAT_VERSION_V6) d.readInt() else WorldGrid.PORTAL_Z
            val spawnX = if (version >= FORMAT_VERSION_V6) safeFloat(d.readFloat(), 0.5f, boundMinX.toFloat(), boundMaxX.toFloat()) else 0.5f
            val spawnY = if (version >= FORMAT_VERSION_V6) safeFloat(d.readFloat(), 1.05f, boundMinY.toFloat(), boundMaxY.toFloat()) else 1.05f
            val spawnZ = if (version >= FORMAT_VERSION_V6) safeFloat(d.readFloat(), 1.35f, boundMinZ.toFloat(), boundMaxZ.toFloat()) else 1.35f
            val viewDistanceChunks = if (version >= FORMAT_VERSION_V7) d.readInt().coerceIn(2, 10) else 4
            val skillsBlob = when {
                version >= FORMAT_VERSION_V9 -> {
                    val len = d.readInt()
                    require(len in 0..MAX_SKILLS_BLOB_BYTES) { "Corrupt skills blob size: $len" }
                    val buf = ByteArray(len)
                    d.readFully(buf)
                    String(buf, Charsets.UTF_8)
                }
                version == FORMAT_VERSION_V8 -> d.readUTF()
                else -> ""
            }

            val parsedStreamMinY = if (isStreaming) {
                com.example.game.core.CddaLockSystem.extractMetaSection(skillsBlob, "WBND")
                    ?.split(',')?.firstOrNull()?.toIntOrNull()
            } else null
            val resolvedStreamMinY = parsedStreamMinY ?: if (chunksY >= WorldGrid.CDDA_CHUNKS_Y) WorldGrid.CDDA_MIN_Y else -12
            val resolvedStreamMaxY = resolvedStreamMinY + chunksY * WorldGrid.CHUNK_SIZE - 1
            val resolvedPlayerY = if (isStreaming) {
                safeFloat(rawPy, 1.05f, resolvedStreamMinY.toFloat(), resolvedStreamMaxY - 1f)
            } else {
                meta.playerY
            }
            val resolvedSpawnY = if (isStreaming) {
                safeFloat(spawnY, 1.05f, resolvedStreamMinY.toFloat(), resolvedStreamMaxY.toFloat())
            } else {
                spawnY
            }

            val resolvedMeta = meta.copy(
                slotId = slotId,
                worldName = worldName,
                seedBagDuplicateStreak = duplicateStreak,
                placedBiomes = placedBiomes,
                worldSeed = worldSeed,
                chunksX = chunksX,
                chunksY = chunksY,
                chunksZ = chunksZ,
                seaLevel = seaLevel,
                altarX = altarX,
                altarY = altarY,
                altarZ = altarZ,
                portalX = portalX,
                portalY = portalY,
                portalZ = portalZ,
                spawnX = spawnX,
                spawnY = resolvedSpawnY,
                spawnZ = spawnZ,
                playerY = resolvedPlayerY,
                viewDistanceChunks = viewDistanceChunks,
                skillsBlob = skillsBlob,
            )

            val snapshot = SaveSnapshot(
                meta = resolvedMeta,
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
            val payload = WorldLoadPayload(
                meta = resolvedMeta,
                chunks = chunkPairs,
                slots = slotPairs,
                bossProgress = mergedBosses,
                animals = animals,
                growthNodes = growthNodes,
                waterFlow = waterFlow,
                farmlandDryTimers = farmlandDryTimers,
                fireTimers = fireTimers,
                chestSlots = chestSlots,
                signTexts = signTexts,
                blockStates = blockStates,
                isNewWorld = !isStreaming && chunkPairs.isEmpty(),
            )
            val summary = BackupSummary(
                worldMode = worldMode,
                blocksMined = blocksMined,
                phaseIndex = phaseIndex,
                discoveredBiomeCount = BiomeRegistry.discoveredCount(discoveredBiomesMask),
                savedAtMs = savedAtMs,
                slotId = slotId,
                worldName = worldName,
                worldSeed = worldSeed,
            )
            return DecodedWorldBackup(snapshot, payload, summary)
        }
    }

    fun inspectSummary(bytes: ByteArray): BackupSummary? = runCatching { decode(bytes).summary }.getOrNull()
}
