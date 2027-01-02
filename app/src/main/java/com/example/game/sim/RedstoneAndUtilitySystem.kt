package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.CompassHudState
import com.example.game.core.CompassTarget
import com.example.game.core.FishingHudState
import com.example.game.core.FishingStateKind
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Owns Chest 18-slot storage, editable Signs, Doors & Levers, Redstone signal propagation,
 * Primed TNT craters, Fishing Rod bobber loop, Jukebox tracks, Bookshelf power, Coral dry-out,
 * Sculk pulses, and live Compass bearings.
 */
internal class RedstoneAndUtilitySystem(private val sim: GameSimulation) {
    private var jukeboxParticleTimer = 0f
    private var coralCheckAccum = 0f

    companion object {
        const val CHEST_SLOTS = 18
        const val TNT_FUSE_SECONDS = 3.5f
        const val TNT_RADIUS = 3.5f
        const val CORAL_DRY_SECONDS = 12.0f
        const val JUKEBOX_TRACK_COUNT = 5

        private val JUKEBOX_TITLES = arrayOf(
            "Stopped",
            "Skyblock Dawn",
            "Cavern Pulse",
            "Ocean Breeze",
            "Nether Forge",
            "Void Waltz",
        )

        private val CARDINAL_OFFSETS_3D = arrayOf(
            intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0),
            intArrayOf(0, 1, 0), intArrayOf(0, -1, 0),
            intArrayOf(0, 0, 1), intArrayOf(0, 0, -1),
        )

        fun normalizeSignText(raw: String): String {
            val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n').take(3)
            val joined = lines.joinToString("\n")
            return if (joined.length > 60) joined.substring(0, 60) else joined
        }
    }

    fun jukeboxTitle(track: Int): String = JUKEBOX_TITLES.getOrElse(track) { "Track $track" }

    /** Resolves the lower-half Y anchor of a 2-block-tall door (handles taps on either lower or upper half). */
    fun doorBaseY(x: Int, y: Int, z: Int): Int {
        if (!sim.world.inBounds(x, y, z)) return y
        val b = sim.world.getBlock(x, y, z)
        if (!BlockId.isDoorBlock(b)) return y
        val st = sim.blockStates[GrowthNode.packCoord(x, y, z)] ?: sim.world.getBlockState(x, y, z)
        if (BlockOrientation.isDoorUpperHalf(st) && sim.world.inBounds(x, y - 1, z) && sim.world.getBlock(x, y - 1, z) == b) {
            return y - 1
        }
        if (sim.world.inBounds(x, y - 1, z) && sim.world.getBlock(x, y - 1, z) == b) {
            val belowSt = sim.blockStates[GrowthNode.packCoord(x, y - 1, z)] ?: sim.world.getBlockState(x, y - 1, z)
            if (!BlockOrientation.isDoorUpperHalf(belowSt)) return y - 1
        }
        return y
    }

    /** Writes [baseState] to the lower door half and mirrors matching facing/open/lock/barricade bits to the upper half. */
    fun syncDoorState(x: Int, y: Int, z: Int, baseState: Int) {
        val baseY = doorBaseY(x, y, z)
        if (!sim.world.inBounds(x, baseY, z)) return
        val b = sim.world.getBlock(x, baseY, z)
        if (!BlockId.isDoorBlock(b)) return
        val lowerSt = BlockOrientation.withDoorUpperHalf(baseState, false)
        sim.blockStates[GrowthNode.packCoord(x, baseY, z)] = lowerSt
        sim.world.markCoordDirty(x, baseY, z)
        if (sim.world.inBounds(x, baseY + 1, z) && sim.world.getBlock(x, baseY + 1, z) == b) {
            val upperSt = BlockOrientation.withDoorUpperHalf(baseState, true)
            sim.blockStates[GrowthNode.packCoord(x, baseY + 1, z)] = upperSt
            sim.world.markCoordDirty(x, baseY + 1, z)
        }
    }

    /** Clears the paired upper or lower half when either voxel of a 2-block-tall door is destroyed or deconstructed. */
    fun removePairedDoorHalf(x: Int, y: Int, z: Int, brokenDoorId: Byte) {
        if (!BlockId.isDoorBlock(brokenDoorId)) return
        val candidates = intArrayOf(y + 1, y - 1)
        for (ny in candidates) {
            if (!sim.world.inBounds(x, ny, z)) continue
            if (sim.world.getBlock(x, ny, z) == brokenDoorId) {
                val packed = GrowthNode.packCoord(x, ny, z)
                sim.blockStates.remove(packed)
                sim.blockDamage.remove(com.example.game.core.ContainerCoord(x, ny, z))
                sim.lockedDownDoors.remove(com.example.game.core.ContainerCoord(x, ny, z))
                sim.world.setBlock(x, ny, z, BlockId.AIR)
                break
            }
        }
    }

    fun isDoorOpen(x: Int, y: Int, z: Int): Boolean {
        val b = sim.world.getBlock(x, y, z)
        if (!BlockId.isDoorBlock(b)) return false
        val baseY = doorBaseY(x, y, z)
        val st = sim.blockStates[GrowthNode.packCoord(x, baseY, z)] ?: sim.world.getBlockState(x, baseY, z)
        return (st and 1) != 0
    }

    fun toggleWoodDoor(x: Int, y: Int, z: Int) {
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to operate door")
            return
        }
        val baseY = doorBaseY(x, y, z)
        if (com.example.game.core.ContainerCoord(x, baseY, z) in sim.lockedDownDoors ||
            com.example.game.core.ContainerCoord(x, baseY + 1, z) in sim.lockedDownDoors
        ) {
            sim.audio.playLeverClick()
            sim.showToast("Door sealed by terminal lockdown", 0xFFEF4444)
            return
        }
        val packed = GrowthNode.packCoord(x, baseY, z)
        val cur = sim.blockStates[packed] ?: sim.world.getBlockState(x, baseY, z)
        if (BlockOrientation.isDoorBarricadedBit(cur)) {
            sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
            sim.showToast("Door is barricaded — pry off planks first", 0xFFF59E0B)
            return
        }
        if (BlockOrientation.isDoorLockedBit(cur)) {
            sim.audio.playLeverClick()
            sim.showToast("Door is locked — pick lock or smash", 0xFFF59E0B)
            return
        }
        val next = cur xor 1
        syncDoorState(x, baseY, z, next)
        sim.audio.playDoorToggle()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun isManholeOpen(x: Int, y: Int, z: Int): Boolean {
        if (sim.world.getBlock(x, y, z) != BlockId.MANHOLE_HATCH) return false
        return ((sim.blockStates[GrowthNode.packCoord(x, y, z)] ?: 0) and 1) != 0
    }

    fun toggleManhole(x: Int, y: Int, z: Int) {
        if (sim.world.getBlock(x, y, z) != BlockId.MANHOLE_HATCH) return
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to operate manhole")
            return
        }
        val packed = GrowthNode.packCoord(x, y, z)
        val cur = sim.blockStates[packed] ?: 0
        val next = cur xor 1
        sim.blockStates[packed] = next
        sim.world.markCoordDirty(x, y, z)
        sim.audio.playDoorToggle()
        val opened = (next and 1) != 0
        if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
            sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, 18f)
        }
        sim.showToast(
            if (opened) "Manhole opened — climb down ladder" else "Manhole cover closed",
            if (opened) 0xFF38BDF8 else 0xFF94A3B8,
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun toggleLever(x: Int, y: Int, z: Int) {
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to flip lever")
            return
        }
        val packed = GrowthNode.packCoord(x, y, z)
        val cur = sim.blockStates[packed] ?: 0
        val next = cur xor 1
        sim.blockStates[packed] = next
        sim.world.markCoordDirty(x, y, z)
        sim.audio.playLeverClick()
        recomputeRedstoneNetwork()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun cycleJukeboxTrack(x: Int, y: Int, z: Int) {
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to use jukebox")
            return
        }
        val packed = GrowthNode.packCoord(x, y, z)
        val cur = sim.activeJukeboxTrack.coerceIn(0, JUKEBOX_TRACK_COUNT)
        val next = (cur + 1) % (JUKEBOX_TRACK_COUNT + 1)
        sim.blockStates[packed] = next
        sim.activeJukeboxTrack = next
        if (next == 0) {
            sim.activeJukeboxCoord = null
            sim.audio.stopJukebox()
            sim.showToast(R.string.toast_jukebox_stopped, 0xFF94A3B8, fallback = "Jukebox stopped")
        } else {
            sim.activeJukeboxCoord = packed
            sim.audio.playJukeboxTrack(next)
            sim.spawnBlockParticles(x + 0.5f, y + 1.15f, z + 0.5f, TileId.SWATCH_GLOW_GREEN, 8, 1f)
            val title = jukeboxTitle(next)
            sim.showToast(R.string.toast_jukebox_playing, 0xFFC084FC, title, fallback = "Now Playing: $title")
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun chestCapacityForCoord(packed: Int): Int {
        val wx = GrowthNode.unpackX(packed)
        val wy = GrowthNode.unpackY(packed)
        val wz = GrowthNode.unpackZ(packed)
        val bid = if (sim.world.inBounds(wx, wy, wz)) sim.world.getBlock(wx, wy, wz) else BlockId.CHEST
        return BlockId.storageCapacity(bid).coerceAtLeast(CHEST_SLOTS)
    }

    fun openChest(x: Int, y: Int, z: Int) {
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to open container")
            return
        }
        val bid = if (sim.world.inBounds(x, y, z)) sim.world.getBlock(x, y, z) else BlockId.CHEST
        val packed = GrowthNode.packCoord(x, y, z)
        val cap = chestCapacityForCoord(packed)
        val existing = sim.chestInventories[packed]
        val isFirstLootOpen = existing == null && BlockId.isInteractiveWorldLootContainer(bid)
        if (existing == null || existing.size < cap) {
            val next = Array(cap) { InventorySlot() }
            existing?.forEachIndexed { idx, slot -> if (idx < next.size) next[idx] = slot }
            if (isFirstLootOpen) {
                val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, x, z)
                val special = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, x, z).special
                val drops = com.example.game.core.CddaLootTables.rollPoiLoot(bid, district, special, sim.rng)
                for (d in drops) {
                    val slot = InventorySlot(d.itemId, d.count)
                    insertSlotPreserving(next, next.size, slot)
                }
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    val openSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
                        com.example.game.core.CddaMovementAndTime.COST_OPEN_CONTAINER,
                        sim.cddaSpeed,
                    )
                    sim.advanceCddaTime(openSec)
                }
                sim.saveDirty = true
            }
            sim.chestInventories[packed] = next
        }
        sim.activeChestCoord = packed
        sim.audio.playChest()
        sim.onRequestOpenChest()
        sim.pushHudSnapshot()
    }

    fun handleChestTransferSlot(fromChest: Boolean, slotIndex: Int) {
        val packed = sim.activeChestCoord ?: return
        val cap = chestCapacityForCoord(packed)
        val chest = sim.chestInventories.getOrPut(packed) { Array(cap) { InventorySlot() } }
        if (fromChest) {
            if (slotIndex !in chest.indices) return
            val src = chest[slotIndex]
            if (src.isEmpty) return
            chest[slotIndex] = insertSlotPreserving(sim.slots, 36, src)
        } else {
            if (slotIndex !in 0 until 36) return
            val src = sim.slots[slotIndex]
            if (src.isEmpty) return
            sim.slots[slotIndex] = insertSlotPreserving(chest, chest.size, src)
        }
        sim.audio.playPickup()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Directly switches the contents of a container slot and a player inventory slot (works even when both sides are full). */
    fun handleChestSwapSlots(chestSlotIndex: Int, packSlotIndex: Int) {
        val packed = sim.activeChestCoord ?: return
        val cap = chestCapacityForCoord(packed)
        val chest = sim.chestInventories.getOrPut(packed) { Array(cap) { InventorySlot() } }
        if (chestSlotIndex !in chest.indices || packSlotIndex !in 0 until 36) return
        val fromChest = chest[chestSlotIndex]
        val fromPack = sim.slots[packSlotIndex]
        if (fromChest.isEmpty && fromPack.isEmpty) return
        chest[chestSlotIndex] = fromPack
        sim.slots[packSlotIndex] = fromChest
        sim.audio.playPickup()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleChestDepositMatching() {
        val packed = sim.activeChestCoord ?: return
        val cap = chestCapacityForCoord(packed)
        val chest = sim.chestInventories.getOrPut(packed) { Array(cap) { InventorySlot() } }
        val existingIds = chest.mapNotNull { if (it.isEmpty) null else it.itemId }.toSet()
        if (existingIds.isEmpty()) return
        var moved = false
        for (i in 0 until 36) {
            val s = sim.slots[i]
            if (!s.isEmpty && s.itemId in existingIds) {
                val rem = insertSlotPreserving(chest, chest.size, s)
                if (rem != s) {
                    sim.slots[i] = rem
                    moved = true
                }
            }
        }
        if (moved) {
            sim.audio.playPickup()
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun handleChestTakeAll() {
        val packed = sim.activeChestCoord ?: return
        val chest = sim.chestInventories[packed] ?: return
        var moved = false
        for (i in chest.indices) {
            val s = chest[i]
            if (!s.isEmpty) {
                val rem = insertSlotPreserving(sim.slots, 36, s)
                if (rem != s) {
                    chest[i] = rem
                    moved = true
                }
            }
        }
        if (moved) {
            sim.audio.playPickup()
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun dropChestContentsOnBreak(packed: Int, bx: Int, by: Int, bz: Int) {
        val chest = sim.chestInventories.remove(packed) ?: return
        if (sim.activeChestCoord == packed) sim.activeChestCoord = null
        for (s in chest) {
            if (!s.isEmpty) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.7f, bz + 0.5f, s.itemId, s.count)
            }
        }
    }

    private fun insertSlotPreserving(dest: Array<InventorySlot>, destLimit: Int, src: InventorySlot): InventorySlot {
        val maxStack = ItemRegistry.get(src.itemId)?.maxStack ?: 64
        var rem = src.count
        if (src.enchant == ToolEnchant.NONE && src.durability == 0) {
            for (i in 0 until destLimit) {
                if (rem <= 0) break
                val d = dest[i]
                if (d.itemId == src.itemId && d.enchant == ToolEnchant.NONE && d.durability == 0 && d.count < maxStack) {
                    val add = minOf(rem, maxStack - d.count)
                    val blended = com.example.game.core.FoodSpoilageEngine.blendSpoilSeconds(
                        d.count,
                        d.spoilSeconds,
                        add,
                        src.spoilSeconds,
                    )
                    dest[i] = d.copy(count = d.count + add, spoilSeconds = blended)
                    rem -= add
                }
            }
        }
        for (i in 0 until destLimit) {
            if (rem <= 0) break
            if (dest[i].isEmpty) {
                val add = minOf(rem, maxStack)
                dest[i] = src.copy(count = add)
                rem -= add
            }
        }
        return if (rem <= 0) InventorySlot() else src.copy(count = rem)
    }

    fun openSign(x: Int, y: Int, z: Int) {
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to read sign")
            return
        }
        sim.activeSignCoord = GrowthNode.packCoord(x, y, z)
        sim.onRequestOpenSign()
        sim.pushHudSnapshot()
    }

    fun updateSignText(packedCoord: Int, rawText: String) {
        val wx = GrowthNode.unpackX(packedCoord)
        val wy = GrowthNode.unpackY(packedCoord)
        val wz = GrowthNode.unpackZ(packedCoord)
        if (!sim.world.inBounds(wx, wy, wz) || sim.world.getBlock(wx, wy, wz) != BlockId.SIGN) return
        val normalized = normalizeSignText(rawText)
        if (normalized.isBlank()) sim.signTexts.remove(packedCoord) else sim.signTexts[packedCoord] = normalized
        if (sim.activeSignCoord == packedCoord) sim.activeSignCoord = null
        sim.audio.playPlace()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun getSignPreview(x: Int, y: Int, z: Int): String =
        sim.signTexts[GrowthNode.packCoord(x, y, z)] ?: ""

    fun countNearbyBookshelves(): Int {
        var count = 0
        for (p in sim.trackedBookshelves) {
            val bx = GrowthNode.unpackX(p)
            val by = GrowthNode.unpackY(p)
            val bz = GrowthNode.unpackZ(p)
            if (sim.world.getBlock(bx, by, bz) != BlockId.BOOKSHELF) continue
            val nearPlayer = abs(bx + 0.5f - sim.playerX) <= 5.5f &&
                abs(by + 0.5f - sim.playerY) <= 4.5f &&
                abs(bz + 0.5f - sim.playerZ) <= 5.5f
            if (nearPlayer) {
                count++
                if (count >= 6) return 6
            }
        }
        return count
    }

    fun recomputeRedstoneNetwork() {
        val newPowered = HashSet<Int>()
        val distMap = HashMap<Int, Int>()
        val queue = ArrayDeque<Int>()

        for (p in sim.trackedRedstoneBlocks.toList()) {
            val x = GrowthNode.unpackX(p)
            val y = GrowthNode.unpackY(p)
            val z = GrowthNode.unpackZ(p)
            val b = sim.world.getBlock(x, y, z)
            val isEmitter = b == BlockId.REDSTONE_TORCH ||
                (b == BlockId.LEVER && ((sim.blockStates[p] ?: 0) and 1) != 0)
            if (isEmitter) {
                newPowered.add(p)
                distMap[p] = 0
                queue.add(p)
            }
        }

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val dist = distMap[cur] ?: 8
            if (dist >= 8) continue
            val cx = GrowthNode.unpackX(cur)
            val cy = GrowthNode.unpackY(cur)
            val cz = GrowthNode.unpackZ(cur)
            for (off in CARDINAL_OFFSETS_3D) {
                val nx = cx + off[0]; val ny = cy + off[1]; val nz = cz + off[2]
                if (!sim.world.inBounds(nx, ny, nz)) continue
                val nb = sim.world.getBlock(nx, ny, nz)
                val np = GrowthNode.packCoord(nx, ny, nz)
                newPowered.add(np)
                if (nb == BlockId.REDSTONE_WIRE && dist + 1 < (distMap[np] ?: 99)) {
                    distMap[np] = dist + 1
                    queue.add(np)
                }
            }
        }

        val changedWires = (sim.poweredCoords + newPowered).filter { p ->
            (p in sim.poweredCoords) != (p in newPowered) &&
                sim.world.getBlock(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p)) == BlockId.REDSTONE_WIRE
        }
        sim.poweredCoords.clear()
        sim.poweredCoords.addAll(newPowered)
        for (p in changedWires) {
            sim.world.markCoordDirty(GrowthNode.unpackX(p), GrowthNode.unpackY(p), GrowthNode.unpackZ(p))
        }

        for (p in sim.trackedRedstoneBlocks.toList()) {
            val x = GrowthNode.unpackX(p); val y = GrowthNode.unpackY(p); val z = GrowthNode.unpackZ(p)
            when (sim.world.getBlock(x, y, z)) {
                BlockId.IRON_DOOR -> {
                    val baseY = doorBaseY(x, y, z)
                    if (y == baseY) {
                        val upperPacked = GrowthNode.packCoord(x, baseY + 1, z)
                        val wantOpen = if (p in sim.poweredCoords || upperPacked in sim.poweredCoords) 1 else 0
                        val fullSt = sim.blockStates[p] ?: sim.world.getBlockState(x, baseY, z)
                        if (!BlockOrientation.isDoorLockedBit(fullSt) && !BlockOrientation.isDoorBarricadedBit(fullSt)) {
                            val cur = fullSt and 1
                            if (cur != wantOpen) {
                                syncDoorState(x, baseY, z, fullSt xor 1)
                                sim.audio.playDoorToggle()
                            }
                        }
                    }
                }
                BlockId.TNT -> {
                    if (p in sim.poweredCoords) igniteTnt(x, y, z, TNT_FUSE_SECONDS)
                }
            }
        }
    }

    fun igniteTnt(x: Int, y: Int, z: Int, fuseSeconds: Float = TNT_FUSE_SECONDS): Boolean {
        if (!sim.world.inBounds(x, y, z) || sim.world.getBlock(x, y, z) != BlockId.TNT) return false
        sim.world.setBlock(x, y, z, BlockId.AIR)
        sim.primedTnts.add(
            PrimedTntState(
                x = x + 0.5f, y = y.toFloat(), z = z + 0.5f,
                vy = 2.6f, fuseTimer = fuseSeconds,
                blockX = x, blockY = y, blockZ = z,
            ),
        )
        sim.audio.playFuseHiss()
        sim.spawnBlockParticles(x + 0.5f, y + 0.9f, z + 0.5f, TileId.FIRE, 8, 0.8f)
        sim.saveDirty = true
        return true
    }

    fun updatePrimedTnts(dt: Float) {
        if (sim.primedTnts.isEmpty()) return
        val detonateQueue = mutableListOf<PrimedTntState>()
        val it = sim.primedTnts.iterator()
        while (it.hasNext()) {
            val tnt = it.next()
            tnt.fuseTimer -= dt
            tnt.vy = (tnt.vy - 18f * dt).coerceAtLeast(-20f)
            val nextY = tnt.y + tnt.vy * dt
            val checkX = floor(tnt.x).toInt()
            val checkY = floor(nextY - 0.02f).toInt()
            val checkZ = floor(tnt.z).toInt()
            if (tnt.vy < 0f && sim.world.inBounds(checkX, checkY, checkZ) && BlockRegistry.isSolid(sim.world.getBlock(checkX, checkY, checkZ))) {
                tnt.y = (checkY + 1).toFloat()
                tnt.vy = 0f
            } else {
                tnt.y = nextY
            }
            if (sim.rng.nextFloat() < 0.35f) {
                sim.spawnBlockParticles(tnt.x, tnt.y + 0.95f, tnt.z, TileId.FIRE, 1, 0.7f)
            }
            if (tnt.y < sim.world.minY - 4f) {
                it.remove()
            } else if (tnt.fuseTimer <= 0f) {
                it.remove()
                detonateQueue.add(tnt)
            }
        }
        for (tnt in detonateQueue) {
            detonateTnt(tnt.x, tnt.y + 0.5f, tnt.z)
        }
    }

    private fun detonateTnt(cx: Float, cy: Float, cz: Float) {
        sim.audio.playExplosion()
        sim.screenShake = maxOf(sim.screenShake, 0.85f)
        sim.spawnBlockParticles(cx, cy, cz, TileId.FIRE, 24, 1f)
        sim.spawnBlockParticles(cx, cy, cz, TileId.SWATCH_STONE, 16, 0f)

        sim.blockDamageSystem.applyExplosion(
            cx = cx,
            cy = cy,
            cz = cz,
            radius = TNT_RADIUS + 0.75f,
            peakBlockDamage = 78f,
            itemDestroyRadius = 2.4f,
            vaporizeDropRadius = 1.6f,
        )

        // Entity damage & knockback within blast radius
        val blastEntityRadius = 5.0f
        val pdx = sim.playerX - cx; val pdy = (sim.playerY + 0.8f) - cy; val pdz = sim.playerZ - cz
        val pDist = sqrt(pdx * pdx + pdy * pdy + pdz * pdz)
        if (pDist < blastEntityRadius) {
            val factor = 1f - (pDist / blastEntityRadius)
            sim.physicsSystem.damagePlayer((factor * 10f).coerceAtLeast(1.5f))
            val len = pDist.coerceAtLeast(0.25f)
            sim.velX += (pdx / len) * 9f * factor
            sim.velY = maxOf(sim.velY, 5.5f * factor)
            sim.velZ += (pdz / len) * 9f * factor
        }
        sim.activeBoss?.let { b ->
            val bd = sqrt((b.x - cx) * (b.x - cx) + (b.z - cz) * (b.z - cz))
            if (bd < blastEntityRadius + 1.2f) sim.combatAndAiSystem.applyDamageToBoss(b, 24f * (1f - bd / 6.5f).coerceIn(0.25f, 1f))
        }
        sim.activeDragon?.let { d ->
            val dd = sqrt((d.x - cx) * (d.x - cx) + (d.y - cy) * (d.y - cy) + (d.z - cz) * (d.z - cz))
            if (dd < blastEntityRadius + 2.5f) sim.combatAndAiSystem.applyDamageToDragon(d, 28f * (1f - dd / 8f).coerceIn(0.25f, 1f))
        }
        for (a in sim.animals.toList()) {
            val ad = sqrt((a.x - cx) * (a.x - cx) + (a.z - cz) * (a.z - cz))
            if (ad < blastEntityRadius) sim.combatAndAiSystem.applyDamageToAnimal(a, 12f)
        }

        sim.reconcileWaterFlow(allowResumeExpand = true)
        recomputeRedstoneNetwork()
        sim.saveDirty = true
    }

    fun castOrReelFishingRod(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float) {
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.FISHING_ROD) return
        val active = sim.fishingBobber
        if (active == null) {
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val speed = 11.5f
            sim.fishingBobber = FishingBobberState(
                x = ox + (dx / len) * 0.6f,
                y = oy + (dy / len) * 0.6f,
                z = oz + (dz / len) * 0.6f,
                vx = (dx / len) * speed,
                vy = (dy / len) * speed + 2.8f,
                vz = (dz / len) * speed,
                waitTimer = 3.0f + sim.rng.nextFloat() * 5.0f,
            )
            sim.swingProgress = 1f
            sim.audio.playSword()
            sim.pushHudSnapshot()
            return
        }
        val bx = active.x; val by = active.y; val bz = active.z
        val caught = active.inWater && active.biteWindowTimer > 0f
        sim.fishingBobber = null
        if (caught) {
            val def = ItemRegistry.get(ItemId.FISHING_ROD)
            if (held.durability > 0) {
                val nd = held.durability - 1
                sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                    sim.showToast(R.string.toast_fishing_rod_broke, 0xFFEF4444, fallback = "Fishing Rod broke!")
                    InventorySlot()
                } else held.copy(durability = nd)
            }
            val (itemId, qty, xp) = rollFishingCatch()
            val added = InventoryOps.addItem(sim.slots, itemId, qty)
            if (added < qty) sim.spawnLootDrop(sim.playerX, sim.playerY + 1f, sim.playerZ, itemId, qty - added)
            sim.addXp(xp)
            sim.spawnBlockParticles(bx, by + 0.25f, bz, TileId.WATER_TILE, 14, 0.3f)
            sim.audio.playPickup()
            val itemName = ItemRegistry.nameOf(itemId)
            sim.showToast(R.string.toast_fishing_caught, 0xFF38BDF8, qty, itemName, fallback = "Caught ${qty}× $itemName!")
            sim.saveDirty = true
        } else {
            sim.audio.playPickup()
        }
        sim.pushHudSnapshot()
    }

    private fun rollFishingCatch(): Triple<Int, Int, Int> {
        val roll = sim.rng.nextFloat()
        return when {
            roll < 0.58f -> {
                val fish = if (sim.rng.nextFloat() < 0.65f) ItemId.RAW_COD else ItemId.RAW_SALMON
                Triple(fish, 1, 4)
            }
            roll < 0.82f -> {
                val t = sim.rng.nextFloat()
                when {
                    sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG && sim.phaseIndex >= 6 && t < 0.14f -> Triple(ItemId.ENDER_EYE, 1, 14)
                    t < 0.35f -> Triple(ItemId.LAPIS, 2, 10)
                    t < 0.55f -> Triple(ItemId.EMERALD, 1, 12)
                    t < 0.75f -> Triple(ItemId.RELIC_DUST, 2, 10)
                    t < 0.90f -> Triple(ItemId.GOLD_INGOT, 1, 10)
                    else -> Triple(BlockId.PRISMARINE.toInt(), 2, 10)
                }
            }
            else -> {
                val j = sim.rng.nextInt(4)
                val item = when (j) {
                    0 -> ItemId.STRING
                    1 -> ItemId.BOWL
                    2 -> ItemId.LEATHER
                    else -> ItemId.BONE_MEAL
                }
                Triple(item, 1, 2)
            }
        }
    }

    fun updateFishingBobber(dt: Float) {
        val b = sim.fishingBobber ?: return
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        if (heldId != ItemId.FISHING_ROD) {
            sim.fishingBobber = null
            return
        }
        val dist = sqrt((b.x - sim.playerX) * (b.x - sim.playerX) + (b.z - sim.playerZ) * (b.z - sim.playerZ))
        if (dist > 24f || b.y < sim.world.minY - 4f) {
            sim.fishingBobber = null
            return
        }
        if (!b.inWater) {
            b.life -= dt
            if (b.life <= 0f) { sim.fishingBobber = null; return }
            b.vy -= 18f * dt
            b.x += b.vx * dt; b.y += b.vy * dt; b.z += b.vz * dt
            val wx = floor(b.x).toInt(); val wy = floor(b.y).toInt(); val wz = floor(b.z).toInt()
            if (sim.world.inBounds(wx, wy, wz)) {
                val blk = sim.world.getBlock(wx, wy, wz)
                if (blk == BlockId.WATER) {
                    b.inWater = true
                    b.vx = 0f; b.vy = 0f; b.vz = 0f
                    b.y = wy + 0.85f
                    sim.spawnBlockParticles(b.x, b.y + 0.1f, b.z, TileId.WATER_TILE, 10, 0f)
                    sim.audio.playSplashChime()
                } else if (BlockRegistry.isSolid(blk)) {
                    b.vx = 0f; b.vy = 0f; b.vz = 0f
                    b.life = minOf(b.life, 1.5f)
                }
            }
        } else {
            val wx = floor(b.x).toInt(); val wy = floor(b.y - 0.1f).toInt(); val wz = floor(b.z).toInt()
            if (!sim.world.inBounds(wx, wy, wz) || sim.world.getBlock(wx, wy, wz) != BlockId.WATER) {
                sim.fishingBobber = null
                return
            }
            if (b.biteWindowTimer > 0f) {
                b.biteWindowTimer -= dt
                b.y = wy + 0.56f + kotlin.math.sin(sim.simTime * 22f) * 0.08f
                if (b.biteWindowTimer <= 0f) {
                    b.y = wy + 0.85f
                    b.waitTimer = 3.0f + sim.rng.nextFloat() * 5.0f
                    sim.showToast(R.string.toast_fishing_slipped, 0xFF94A3B8, fallback = "Fish slipped away...")
                }
            } else {
                b.waitTimer -= dt
                b.y = wy + 0.85f + kotlin.math.sin(sim.simTime * 3.5f) * 0.03f
                if (b.waitTimer <= 0f) {
                    b.biteWindowTimer = 1.8f
                    b.y = wy + 0.58f
                    sim.spawnBlockParticles(b.x, wy + 1.0f, b.z, TileId.WATER_TILE, 16, 0.2f)
                    sim.audio.playSplashChime()
                    sim.showToast(R.string.toast_fishing_bite, 0xFF22D3EE, fallback = "Bite! REEL IN!")
                }
            }
        }
    }

    fun fishingHudState(): FishingHudState {
        val b = sim.fishingBobber ?: return FishingHudState()
        return if (b.inWater && b.biteWindowTimer > 0f) {
            FishingHudState(FishingStateKind.BITE, b.biteWindowTimer)
        } else {
            FishingHudState(FishingStateKind.CAST, 0f)
        }
    }

    fun cycleCompassTarget() {
        if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
            sim.compassTarget = CompassTarget.CORE
            sim.audio.playLeverClick()
            sim.showToast("Set tactical waypoints from the Overmap!", 0xFF38BDF8)
            sim.pushHudSnapshot()
            return
        }
        val entries = CompassTarget.entries
        sim.compassTarget = entries[(sim.compassTarget.ordinal + 1) % entries.size]
        sim.audio.playLeverClick()
        sim.showToast(
            R.string.toast_compass_target,
            sim.compassTarget.accentHex,
            sim.compassTarget.label,
            fallback = "Compass: ${sim.compassTarget.label}",
        )
        sim.pushHudSnapshot()
    }

    fun compassHudState(): CompassHudState {
        val hasCompass = (0 until 9).any { sim.slots[it].itemId == ItemId.COMPASS }
        val isCdda = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
        val wp = if (isCdda) sim.overmapState.activeWaypoint else null
        if (isCdda && wp != null) {
            val tx = com.example.game.core.OvermapBlueprint.tileCenterWorldX(wp.omX) + 0.5f
            val tz = com.example.game.core.OvermapBlueprint.tileCenterWorldZ(wp.omZ) + 0.5f
            val dx = tx - sim.playerX
            val dz = tz - sim.playerZ
            val dist = sqrt(dx * dx + dz * dz).toInt()
            val targetWorldYaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
            var rel = (targetWorldYaw - sim.yaw) % 360f
            if (rel > 180f) rel -= 360f
            if (rel < -180f) rel += 360f
            var normYaw = sim.yaw % 360f
            if (normYaw < 0f) normYaw += 360f
            return CompassHudState(
                visible = true,
                playerYawDeg = normYaw,
                targetLabel = wp.label,
                targetAccentHex = 0xFF38BDF8L,
                relativeAngleDeg = rel,
                distanceBlocks = dist,
            )
        }
        if (!hasCompass) return CompassHudState(visible = false)
        val nearestAltar = sim.findNearestAltarCoord()
        val (tx, tz) = when (sim.compassTarget) {
            CompassTarget.CORE -> if (sim.world.isTraditional) sim.world.spawnX to sim.world.spawnZ else WorldGrid.CORE_X + 0.5f to WorldGrid.CORE_Z + 0.5f
            CompassTarget.ALTAR -> (nearestAltar?.first ?: sim.world.altarX) + 0.5f to (nearestAltar?.third ?: sim.world.altarZ) + 0.5f
            CompassTarget.PORTAL -> sim.world.portalX + 0.5f to sim.world.portalZ + 0.5f
        }
        val dx = tx - sim.playerX
        val dz = tz - sim.playerZ
        val dist = sqrt(dx * dx + dz * dz).toInt()
        val targetWorldYaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
        var rel = (targetWorldYaw - sim.yaw) % 360f
        if (rel > 180f) rel -= 360f
        if (rel < -180f) rel += 360f
        var normYaw = sim.yaw % 360f
        if (normYaw < 0f) normYaw += 360f
        return CompassHudState(
            visible = true,
            playerYawDeg = normYaw,
            targetLabel = sim.compassTarget.label,
            targetAccentHex = sim.compassTarget.accentHex,
            relativeAngleDeg = rel,
            distanceBlocks = dist,
        )
    }

    fun pulseNearbySculk(wx: Float, wy: Float, wz: Float) {
        if (sim.trackedSculks.isEmpty()) return
        for (p in sim.trackedSculks) {
            val sx = GrowthNode.unpackX(p); val sy = GrowthNode.unpackY(p); val sz = GrowthNode.unpackZ(p)
            if (sim.world.getBlock(sx, sy, sz) != BlockId.SCULK) continue
            val dx = sx + 0.5f - wx; val dy = sy + 0.5f - wy; val dz = sz + 0.5f - wz
            if (dx * dx + dy * dy + dz * dz <= 36f) {
                sim.spawnBlockParticles(sx + 0.5f, sy + 1.05f, sz + 0.5f, TileId.SCULK, 6, 1.0f)
            }
        }
    }

    fun updateCoralDryoutAndJukebox(dt: Float) {
        if (sim.activeJukeboxTrack > 0) {
            val jPacked = sim.activeJukeboxCoord
            val valid = jPacked != null && sim.world.getBlock(
                GrowthNode.unpackX(jPacked),
                GrowthNode.unpackY(jPacked),
                GrowthNode.unpackZ(jPacked),
            ) == BlockId.JUKEBOX
            if (!valid) {
                sim.activeJukeboxTrack = 0
                sim.activeJukeboxCoord = null
                sim.audio.stopJukebox()
            } else {
                jukeboxParticleTimer += dt
                if (jukeboxParticleTimer >= 0.65f) {
                    jukeboxParticleTimer = 0f
                    val jx = GrowthNode.unpackX(jPacked); val jy = GrowthNode.unpackY(jPacked); val jz = GrowthNode.unpackZ(jPacked)
                    val tile = if (sim.rng.nextBoolean()) TileId.SWATCH_GLOW_GREEN else TileId.SWATCH_GOLD
                    sim.spawnBlockParticles(jx + 0.5f, jy + 1.2f, jz + 0.5f, tile, 2, 1f)
                }
            }
        }

        if (sim.trackedCorals.isEmpty()) return
        coralCheckAccum += dt
        if (coralCheckAccum < 0.5f) return
        val elapsed = coralCheckAccum
        coralCheckAccum = 0f
        var changed = false
        for (p in sim.trackedCorals.toList()) {
            val x = GrowthNode.unpackX(p); val y = GrowthNode.unpackY(p); val z = GrowthNode.unpackZ(p)
            if (sim.world.getBlock(x, y, z) != BlockId.CORAL) {
                sim.trackedCorals.remove(p)
                sim.coralDryTimers.remove(p)
                continue
            }
            val nearWater = CARDINAL_OFFSETS_3D.any { off ->
                sim.world.getBlock(x + off[0], y + off[1], z + off[2]) == BlockId.WATER
            }
            if (nearWater) {
                sim.coralDryTimers.remove(p)
            } else {
                val t = (sim.coralDryTimers[p] ?: 0f) + elapsed
                if (t >= CORAL_DRY_SECONDS) {
                    sim.world.setBlock(x, y, z, BlockId.DEAD_CORAL)
                    sim.trackedCorals.remove(p)
                    sim.coralDryTimers.remove(p)
                    sim.spawnBlockParticles(x + 0.5f, y + 0.5f, z + 0.5f, TileId.DEAD_CORAL, 6, 0f)
                    changed = true
                } else {
                    sim.coralDryTimers[p] = t
                }
            }
        }
        if (changed) sim.saveDirty = true
    }
}
