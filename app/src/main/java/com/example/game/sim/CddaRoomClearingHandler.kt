package com.example.game.sim

import com.example.game.core.ActiveNoisemaker
import com.example.game.core.ArmedC4Charge
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.CddaRoomClearingRules
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.DroppedPackState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.LimbZone
import com.example.game.core.QuickDrawRigState
import com.example.game.core.SkillId
import com.example.game.core.SoundKind
import com.example.game.core.TileId
import com.example.game.core.WorldMode
import com.example.game.core.ZombieEntityState
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Simulation handler for Room-Clearing & Breaching mechanics:
 * - One-tap Pack Drop & Floor Pack Retrieval (strictly gated on wearing a backpack)
 * - Dedicated Pistol Holster & Utility Sheath quick-draw slots
 * - Armed C4 breaching charges & thrown Wind-Up Noisemakers
 * - Close-quarters Shove (knockback + stagger + grab break) & Active Block / Timed Parry
 */
class CddaRoomClearingHandler(private val sim: GameSimulation) {

    /** Returns true ONLY while the player is actively wearing a backpack in [ArmorSlot.BACK]. */
    fun isWearingBackpack(): Boolean {
        val back = sim.slots.getOrNull(ArmorSlot.BACK.slotIndex) ?: return false
        return !back.isEmpty && CddaRoomClearingRules.isWearableBackpack(back.itemId)
    }

    /**
     * Drops the currently worn backpack onto the floor along with excess non-hotbar items
     * so the player immediately sheds torso encumbrance and weight before entering melee.
     * Strictly unavailable (returns false) when not wearing a backpack.
     */
    fun dropWornBackpack(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!isWearingBackpack()) {
            sim.showToast("Wear a backpack to drop your pack", 0xFFF59E0B)
            return false
        }
        val backIdx = ArmorSlot.BACK.slotIndex
        val wornPack = sim.slots[backIdx]
        val packName = ItemRegistry.get(wornPack.itemId)?.name ?: "Backpack"
        sim.slots[backIdx] = InventorySlot()

        // Compute remaining un-packed pocket capacity from other worn clothing + base body allowance
        var baseVolCap = CddaWeightAndEncumbrance.BASE_BODY_VOLUME_ML
        for (slot in ArmorSlot.entries) {
            val s = sim.slots[slot.slotIndex]
            if (!s.isEmpty) {
                baseVolCap += CddaWeightAndEncumbrance.wornGearFor(s.itemId)?.storageVolumeMl ?: 0
            }
        }
        // Keep hotbar (0..8) intact; move non-hotbar pack items (9..35) into the dropped pack
        // until carried volume fits comfortably within base un-packed pockets.
        var carriedVol = 0
        for (i in 0..35) {
            val s = sim.slots[i]
            if (!s.isEmpty) {
                carriedVol += CddaWeightAndEncumbrance.specFor(s.itemId).volumeMl * s.count
            }
        }
        val stored = ArrayList<InventorySlot>()
        val packCandidates = (9..35)
            .filter { !sim.slots[it].isEmpty }
            .sortedByDescending { idx ->
                val s = sim.slots[idx]
                CddaWeightAndEncumbrance.specFor(s.itemId).volumeMl * s.count
            }
        for (idx in packCandidates) {
            if (carriedVol <= baseVolCap && stored.isNotEmpty()) break
            val s = sim.slots[idx]
            val vol = CddaWeightAndEncumbrance.specFor(s.itemId).volumeMl * s.count
            stored += s
            sim.slots[idx] = InventorySlot()
            carriedVol = (carriedVol - vol).coerceAtLeast(0)
        }

        val packId = sim.nextDroppedPackId++
        sim.droppedPacks += DroppedPackState(
            id = packId,
            x = sim.playerX,
            y = sim.playerY,
            z = sim.playerZ,
            packSlot = wornPack,
            storedItems = stored,
        )
        sim.refreshCddaMovementStats()
        sim.advanceCddaTime(CddaMovementAndTime.scaleDurationForSpeed(0.35f, sim.cddaSpeed))
        sim.audio.playPlace()
        sim.zombieAndStealthSystem.emitNoise(sim.playerX, sim.playerY, sim.playerZ, 18f)
        val countNote = if (stored.isEmpty()) "" else " (${stored.size} stowed stacks)"
        sim.showToast("Dropped $packName$countNote — encumbrance shed!", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun findNearestDroppedPack(maxDist: Float = 2.2f): DroppedPackState? {
        if (sim.droppedPacks.isEmpty()) return null
        var best: DroppedPackState? = null
        var bestD = maxDist
        for (p in sim.droppedPacks) {
            val dx = p.x - sim.playerX
            val dy = p.y - sim.playerY
            val dz = p.z - sim.playerZ
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d <= bestD) {
                bestD = d
                best = p
            }
        }
        return best
    }

    /** Retrieves a dropped floor backpack, re-equipping it if Back slot is free and restoring stowed items. */
    fun retrieveDroppedPack(packId: Int): Boolean {
        val idx = sim.droppedPacks.indexOfFirst { it.id == packId }
        if (idx < 0) return false
        val pack = sim.droppedPacks.removeAt(idx)
        val packName = ItemRegistry.get(pack.packSlot.itemId)?.name ?: "Backpack"
        val backIdx = ArmorSlot.BACK.slotIndex
        if (sim.slots[backIdx].isEmpty) {
            sim.slots[backIdx] = pack.packSlot
        } else {
            val rem = InventoryOps.addItem(sim.slots, pack.packSlot.itemId, pack.packSlot.count, pack.packSlot.durability)
            if (rem > 0) {
                sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, pack.packSlot.itemId, rem)
            }
        }
        var overflow = 0
        for (item in pack.storedItems) {
            if (item.isEmpty) continue
            val emptyIdx = (9..35).firstOrNull { sim.slots[it].isEmpty }
                ?: (0..8).firstOrNull { sim.slots[it].isEmpty }
            if (emptyIdx != null) {
                sim.slots[emptyIdx] = item
            } else {
                val rem = InventoryOps.addItem(sim.slots, item.itemId, item.count, item.durability)
                if (rem > 0) {
                    overflow++
                    sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, item.itemId, rem)
                }
            }
        }
        sim.refreshCddaMovementStats()
        sim.advanceCddaTime(CddaMovementAndTime.scaleDurationForSpeed(0.60f, sim.cddaSpeed))
        sim.audio.playPickup()
        val extraNote = if (overflow > 0) " ($overflow stacks spilled)" else ""
        sim.showToast("Retrieved $packName$extraNote", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    /** Equips a Pistol Holster or Utility Sheath from inventory into the dedicated quick-draw rig. */
    fun equipQuickDrawWearable(slotIndex: Int): Boolean {
        if (slotIndex !in sim.slots.indices) return false
        val s = sim.slots[slotIndex]
        if (s.isEmpty) return false
        return when (s.itemId) {
            ItemId.PISTOL_HOLSTER -> {
                if (sim.quickDrawRig.wearingHolster) {
                    sim.showToast("Already wearing a Pistol Holster", 0xFFF59E0B)
                    return false
                }
                sim.quickDrawRig = sim.quickDrawRig.copy(wearingHolster = true)
                sim.slots[slotIndex] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                sim.audio.playPickup()
                sim.showToast("Equipped Pistol Holster — 1-tap sidearm draw ready!", 0xFF38BDF8)
                sim.refreshCddaMovementStats()
                sim.saveDirty = true
                sim.pushHudSnapshot()
                true
            }
            ItemId.UTILITY_SHEATH -> {
                if (sim.quickDrawRig.wearingSheath) {
                    sim.showToast("Already wearing a Utility Sheath", 0xFFF59E0B)
                    return false
                }
                sim.quickDrawRig = sim.quickDrawRig.copy(wearingSheath = true)
                sim.slots[slotIndex] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                sim.audio.playPickup()
                sim.showToast("Equipped Utility Sheath — 1-tap blade/crowbar draw ready!", 0xFF38BDF8)
                sim.refreshCddaMovementStats()
                sim.saveDirty = true
                sim.pushHudSnapshot()
                true
            }
            else -> false
        }
    }

    /** Unequips the worn Holster or Sheath, returning both the rig and any stowed weapon to inventory. */
    fun unequipQuickDrawWearable(isHolster: Boolean): Boolean {
        val rig = sim.quickDrawRig
        if (isHolster) {
            if (!rig.wearingHolster) return false
            val stowed = rig.holsteredSlot
            sim.quickDrawRig = rig.copy(wearingHolster = false, holsteredSlot = InventorySlot())
            returnSlotToInventoryOrGround(stowed)
            returnSlotToInventoryOrGround(InventorySlot(ItemId.PISTOL_HOLSTER, 1))
            sim.showToast("Removed Pistol Holster", 0xFF94A3B8)
        } else {
            if (!rig.wearingSheath) return false
            val stowed = rig.sheathedSlot
            sim.quickDrawRig = rig.copy(wearingSheath = false, sheathedSlot = InventorySlot())
            returnSlotToInventoryOrGround(stowed)
            returnSlotToInventoryOrGround(InventorySlot(ItemId.UTILITY_SHEATH, 1))
            sim.showToast("Removed Utility Sheath", 0xFF94A3B8)
        }
        sim.audio.playPickup()
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    /** Instant 1-tap stow or draw from the Pistol Holster (sidearms: Pistol, SMG). */
    fun quickDrawHolster(): Boolean = quickDrawFromRig(isHolster = true)

    /** Instant 1-tap stow or draw from the Utility Sheath (blades & pry tools). */
    fun quickDrawSheath(): Boolean = quickDrawFromRig(isHolster = false)

    private fun quickDrawFromRig(isHolster: Boolean): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        val rig = sim.quickDrawRig
        val wearing = if (isHolster) rig.wearingHolster else rig.wearingSheath
        if (!wearing) {
            sim.showToast(if (isHolster) "Equip a Pistol Holster first" else "Equip a Utility Sheath first", 0xFFF59E0B)
            return false
        }
        val stowed = if (isHolster) rig.holsteredSlot else rig.sheathedSlot
        val heldIdx = sim.selectedHotbarIndex
        val held = sim.slots[heldIdx]
        val isCompat: (Int) -> Boolean = if (isHolster) {
            CddaRoomClearingRules::isHolsterCompatible
        } else {
            CddaRoomClearingRules::isSheathCompatible
        }
        val rigLabel = if (isHolster) "Holster" else "Sheath"

        if (stowed.isEmpty) {
            if (held.isEmpty || !isCompat(held.itemId)) {
                val hint = if (isHolster) "Hold a Pistol or SMG to holster" else "Hold a Knife, Crowbar, or Hatchet to sheath"
                sim.showToast(hint, 0xFFF59E0B)
                return false
            }
            sim.slots[heldIdx] = InventorySlot()
            sim.quickDrawRig = if (isHolster) rig.copy(holsteredSlot = held) else rig.copy(sheathedSlot = held)
            val name = ItemRegistry.get(held.itemId)?.name ?: "Weapon"
            sim.showToast("Stowed $name in $rigLabel", 0xFF94A3B8)
        } else {
            val drawnName = ItemRegistry.get(stowed.itemId)?.name ?: "Weapon"
            if (held.isEmpty || isCompat(held.itemId)) {
                sim.slots[heldIdx] = stowed
                sim.quickDrawRig = if (isHolster) rig.copy(holsteredSlot = held) else rig.copy(sheathedSlot = held)
            } else {
                // Move currently held bulky item into an open backpack slot so the quick-drawn weapon enters hands!
                val freeSlot = (9..35).firstOrNull { sim.slots[it].isEmpty }
                    ?: (0..8).firstOrNull { it != heldIdx && sim.slots[it].isEmpty }
                if (freeSlot == null) {
                    sim.showToast("No free slot to stow held item before quick-draw!", 0xFFEF4444)
                    return false
                }
                sim.slots[freeSlot] = held
                sim.slots[heldIdx] = stowed
                sim.quickDrawRig = if (isHolster) rig.copy(holsteredSlot = InventorySlot()) else rig.copy(sheathedSlot = InventorySlot())
            }
            sim.showToast("Quick-drew $drawnName!", 0xFF38BDF8)
        }

        sim.isBlocking = false
        sim.swingProgress = 0.7f
        sim.audio.playLeverClick()
        sim.advanceCddaTime(CddaMovementAndTime.scaleDurationForSpeed(0.25f, sim.cddaSpeed))
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    private fun returnSlotToInventoryOrGround(slot: InventorySlot) {
        if (slot.isEmpty) return
        val free = (0..35).firstOrNull { sim.slots[it].isEmpty }
        if (free != null) {
            sim.slots[free] = slot
        } else {
            sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, slot.itemId, slot.count)
        }
    }

    /** Plants an armed C4 breaching charge onto a closed door or breakable wall with a 4.0s countdown. */
    fun plantC4Charge(bx: Int, by: Int, bz: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!sim.world.inBounds(bx, by, bz)) return false
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.C4_BREACHING_CHARGE || held.count <= 0) return false
        val bid = sim.world.getBlock(bx, by, bz)
        if (bid == BlockId.AIR || bid == BlockId.BEDROCK || bid == BlockId.WATER || bid == BlockId.LAVA) return false
        val targetY = if (BlockId.isDoorBlock(bid)) sim.redstoneAndUtilitySystem.doorBaseY(bx, by, bz) else by
        if (sim.armedC4Charges.any { it.x == bx && it.y == targetY && it.z == bz }) {
            sim.showToast("C4 charge already armed here!", 0xFFF59E0B)
            return false
        }

        sim.slots[sim.selectedHotbarIndex] = if (held.count <= 1) InventorySlot() else held.copy(count = held.count - 1)
        val charge = ArmedC4Charge(
            id = sim.nextRoomClearingEntityId++,
            x = bx,
            y = targetY,
            z = bz,
            remainingSec = CddaRoomClearingRules.C4_FUSE_SECONDS,
        )
        sim.armedC4Charges += charge
        sim.audio.playLeverClick()
        sim.swingProgress = 0.8f
        sim.showToast("C4 ARMED (4.0s) — GET CLEAR!", 0xFFEF4444)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    /** Spawns a live ticking wind-up noisemaker that lures zombies away from doorways for 14 seconds. */
    fun spawnActiveNoisemaker(x: Float, y: Float, z: Float) {
        if (sim.activeNoisemakers.size >= 6) sim.activeNoisemakers.removeAt(0)
        sim.activeNoisemakers += ActiveNoisemaker(
            id = sim.nextRoomClearingEntityId++,
            x = x,
            y = y,
            z = z,
            remainingSec = CddaRoomClearingRules.NOISEMAKER_DURATION_SEC,
            pulseAccum = 0.1f,
        )
        sim.zombieAndStealthSystem.emitNoise(x, y, z, CddaRoomClearingRules.NOISEMAKER_PULSE_DB)
        sim.audio.playLeverClick()
        sim.showToast("Noisemaker active — luring zombies!", 0xFFF59E0B)
    }

    /** Advances armed C4 breaching charges, active noisemakers, and close-quarters combat timers. */
    fun tick(dt: Float) {
        if (dt <= 0f) return
        if (sim.shoveCooldown > 0f) sim.shoveCooldown = (sim.shoveCooldown - dt).coerceAtLeast(0f)
        if (sim.isBlocking) {
            sim.blockRaisedTimer += dt
            if (sim.stamina < 4f) {
                sim.isBlocking = false
            }
        } else {
            sim.blockRaisedTimer = 0f
        }

        // Tick armed C4 breaching charges
        if (sim.armedC4Charges.isNotEmpty()) {
            val detonate = ArrayList<ArmedC4Charge>()
            val it = sim.armedC4Charges.iterator()
            while (it.hasNext()) {
                val c = it.next()
                c.remainingSec -= dt
                c.beepAccum += dt
                val beepInterval = if (c.remainingSec <= 1.2f) 0.22f else 0.55f
                if (c.beepAccum >= beepInterval && c.remainingSec > 0f) {
                    c.beepAccum = 0f
                    sim.audio.playLeverClick()
                    sim.spawnBlockParticles(c.x + 0.5f, c.y + 0.7f, c.z + 0.5f, TileId.MAT_CRIMSON_LACQUER, 2, 1f)
                }
                if (c.remainingSec <= 0f) {
                    detonate += c
                    it.remove()
                }
            }
            for (c in detonate) {
                detonateC4(c)
            }
        }

        // Tick active wind-up noisemakers
        if (sim.activeNoisemakers.isNotEmpty()) {
            val it = sim.activeNoisemakers.iterator()
            while (it.hasNext()) {
                val n = it.next()
                n.remainingSec -= dt
                if (n.remainingSec <= 0f) {
                    it.remove()
                    continue
                }
                n.pulseAccum -= dt
                if (n.pulseAccum <= 0f) {
                    n.pulseAccum = CddaRoomClearingRules.NOISEMAKER_PULSE_INTERVAL_SEC
                    sim.zombieAndStealthSystem.emitNoise(n.x, n.y, n.z, CddaRoomClearingRules.NOISEMAKER_PULSE_DB)
                    sim.audio.playLeverClick()
                    sim.spawnBlockParticles(n.x, n.y + 0.35f, n.z, TileId.GOLD_BLOCK, 3, 0.9f)
                }
            }
        }
    }

    /** Detonates a shaped C4 breaching charge, blowing doors/barricades/walls cleanly and blasting nearby threats. */
    fun detonateC4(charge: ArmedC4Charge) {
        val cx = charge.x
        val cy = charge.y
        val cz = charge.z
        val wx = cx + 0.5f
        val wy = cy + 0.8f
        val wz = cz + 0.5f

        fun breachVoxel(bx: Int, by: Int, bz: Int, allowHeavyWall: Boolean) {
            if (!sim.world.inBounds(bx, by, bz)) return
            val bid = sim.world.getBlock(bx, by, bz)
            if (bid == BlockId.AIR || bid == BlockId.BEDROCK || bid == BlockId.WATER || bid == BlockId.LAVA) return
            if (bx == com.example.game.core.WorldGrid.CORE_X &&
                by == com.example.game.core.WorldGrid.CORE_Y &&
                bz == com.example.game.core.WorldGrid.CORE_Z
            ) return
            if (BlockId.isDoorBlock(bid)) {
                val baseY = sim.redstoneAndUtilitySystem.doorBaseY(bx, by, bz)
                sim.world.setBlock(bx, baseY, bz, BlockId.AIR)
                sim.blockStates.remove(GrowthNode.packCoord(bx, baseY, bz))
                sim.blockDamageSystem.clearDamage(bx, baseY, bz)
                sim.redstoneAndUtilitySystem.removePairedDoorHalf(bx, baseY, bz, bid)
                sim.spawnBlockParticles(bx + 0.5f, baseY + 0.9f, bz + 0.5f, BlockRegistry.get(bid).sideTile, 16, 0.5f)
                return
            }
            if (allowHeavyWall || BlockRegistry.get(bid).hardness <= 6.5f) {
                sim.world.setBlock(bx, by, bz, BlockId.AIR)
                sim.blockStates.remove(GrowthNode.packCoord(bx, by, bz))
                sim.blockDamageSystem.clearDamage(bx, by, bz)
                sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, BlockRegistry.get(bid).sideTile, 10, 0.4f)
            }
        }

        // Primary breach target (breaks even Bunker Doors, Reinforced Doors, and heavy concrete walls!)
        breachVoxel(cx, cy, cz, allowHeavyWall = true)
        breachVoxel(cx, cy + 1, cz, allowHeavyWall = true)
        // Secondary concussive clear around the breach
        for (dy in 0..1) {
            for (dz in -1..1) {
                for (dx in -1..1) {
                    if (dx == 0 && dz == 0) continue
                    if (dx * dx + dz * dz > 1) continue
                    val nx = cx + dx; val ny = cy + dy; val nz = cz + dz
                    if (!sim.world.inBounds(nx, ny, nz)) continue
                    val nb = sim.world.getBlock(nx, ny, nz)
                    if (BlockId.isDoorBlock(nb) || nb == BlockId.REINFORCED_BARRICADE || nb == BlockId.SANDBAG_WALL || BlockRegistry.isGlassBlock(nb)) {
                        breachVoxel(nx, ny, nz, allowHeavyWall = false)
                    }
                }
            }
        }

        // Blast nearby zombies with heavy concussive damage + stagger + knockback
        val blastRadius = 4.6f
        for (z in sim.zombieAndStealthSystem.zombies.toList()) {
            val dx = z.x - wx
            val dy = (z.y + 0.8f) - wy
            val dz = z.z - wz
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d <= blastRadius) {
                val falloff = (1f - d / blastRadius).coerceIn(0.25f, 1f)
                val dmg = 78f * falloff
                val nx = if (d > 0.05f) dx / d else 0f
                val nz = if (d > 0.05f) dz / d else 1f
                z.staggerTimer = maxOf(z.staggerTimer, 1.5f)
                sim.zombieAndStealthSystem.damageZombie(z, dmg, knockX = nx * 6f, knockZ = nz * 6f)
            }
        }

        // Warn/damage player if standing too close to the breaching blast
        val pdx = sim.playerX - wx
        val pdy = (sim.playerY + 0.8f) - wy
        val pdz = sim.playerZ - wz
        val pDist = sqrt(pdx * pdx + pdy * pdy + pdz * pdz)
        if (pDist < 3.2f) {
            val blastDmg = (26f * (1f - pDist / 3.2f)).coerceAtLeast(5f)
            val hit = sim.applyCddaArmorMitigatedHit(
                rawDamage = blastDmg,
                damageKind = com.example.game.core.DamageKind.BASH,
                forcedLimb = LimbZone.TORSO,
            )
            sim.syncScalarHealthFromLimbs()
            sim.hitFlashAlpha = 0.7f
            if (hit.fatalVitalLoss) sim.physicsSystem.handleCddaPlayerDeath()
        }

        sim.audio.playExplosion()
        sim.screenShake = 0.65f
        sim.shockwaves += ShockwaveRing(wx, wy, wz, 0.35f, 4.8f, 0f, false, 1f, 0.55f, 0.18f)
        sim.spawnBlockParticles(wx, wy, wz, TileId.FIRE, 24, 1f)
        sim.farmingAndFireSystem.spawnSmokeCloud(wx, wy + 0.3f, wz, density = 0.72f, ttl = 6.5f)
        sim.zombieAndStealthSystem.emitNoise(wx, wy, wz, CddaRoomClearingRules.C4_NOISE_DB)
        sim.showToast("C4 BREACH DETONATED!", 0xFFF97316)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Close-quarters Shove: costs stamina, breaks grabs, knocks back and staggers zombies in front cone. */
    fun performShove(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.shoveCooldown > 0f) return false
        if (sim.stamina < CddaRoomClearingRules.SHOVE_STAMINA_COST) {
            sim.showToast("Too winded to shove!", 0xFFF59E0B)
            return false
        }
        sim.furnitureSystem.cancelPeek(silent = true)
        sim.isBlocking = false
        sim.stamina = (sim.stamina - CddaRoomClearingRules.SHOVE_STAMINA_COST).coerceAtLeast(0f)
        sim.shoveCooldown = CddaRoomClearingRules.SHOVE_COOLDOWN_SEC
        sim.swingProgress = 1.0f
        sim.cddaSurvival.addExertion(1.8f)

        val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)

        val brokeGrab = sim.cddaSurvival.grabbedTimer > 0f
        if (brokeGrab) {
            sim.cddaSurvival.grabbedTimer = 0f
        }

        var shovedCount = 0
        for (z in sim.zombieAndStealthSystem.zombies) {
            if (z.hp <= 0f) continue
            val dx = z.x - sim.playerX
            val dz = z.z - sim.playerZ
            val dy = kotlin.math.abs(z.y - sim.playerY)
            if (dy > 1.8f) continue
            val dist = sqrt(dx * dx + dz * dz)
            if (dist > CddaRoomClearingRules.SHOVE_RANGE) continue
            val nx = if (dist > 0.01f) dx / dist else fwdX
            val nz = if (dist > 0.01f) dz / dist else fwdZ
            val dot = nx * fwdX + nz * fwdZ
            if (dot < 0.30f && dist > 1.15f) continue

            // Push back safely one small step at a time so zombies never clip inside solid walls
            val pushStep = CddaRoomClearingRules.SHOVE_KNOCKBACK / 4f
            for (s in 0 until 4) {
                val candX = z.x + nx * pushStep
                val candZ = z.z + nz * pushStep
                val bx = floor(candX).toInt()
                val by = floor(z.y + 0.3f).toInt()
                val bz = floor(candZ).toInt()
                if (sim.world.inBounds(bx, by, bz) && !sim.isBlockSolidForMovement(bx, by, bz)) {
                    z.x = candX
                    z.z = candZ
                } else {
                    break
                }
            }
            z.staggerTimer = maxOf(z.staggerTimer, CddaRoomClearingRules.SHOVE_STAGGER_SEC)
            z.attackCooldown = maxOf(z.attackCooldown, 1.05f)
            z.hitFlash = 0.45f
            sim.spawnBlockParticles(z.x, z.y + 1.0f, z.z, TileId.COBBLE, 5, 0f)
            shovedCount++
        }

        sim.audio.playHit(SoundKind.WOOD)
        sim.zombieAndStealthSystem.emitNoise(sim.playerX, sim.playerY + 1.0f, sim.playerZ, 26f)
        when {
            brokeGrab && shovedCount > 0 -> sim.showToast("Shoved free and staggered $shovedCount!", 0xFF34D399)
            shovedCount > 0 -> {
                sim.adjustSkillXp(SkillId.MELEE, 6 * shovedCount, announce = false)
                sim.showToast("Shoved back $shovedCount ${if (shovedCount == 1) "zombie" else "zombies"}!", 0xFF38BDF8)
            }
            brokeGrab -> sim.showToast("Shoved free from grab!", 0xFF34D399)
            else -> sim.showToast("Shove!", 0xFF94A3B8)
        }
        sim.pushHudSnapshot()
        return true
    }

    /** Raises or lowers active weapon guard; raising starts the 0.28s timed parry window. */
    fun setBlocking(active: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            sim.isBlocking = false
            return
        }
        if (active) {
            if (sim.stamina < CddaRoomClearingRules.PARRY_STAMINA_COST) {
                sim.showToast("Too exhausted to raise guard!", 0xFFF59E0B)
                sim.isBlocking = false
                return
            }
            sim.furnitureSystem.cancelPeek(silent = true)
            if (!sim.isBlocking) {
                sim.isBlocking = true
                sim.blockRaisedTimer = 0f
                sim.audio.playLeverClick()
            }
        } else {
            sim.isBlocking = false
            sim.blockRaisedTimer = 0f
        }
        sim.pushHudSnapshot()
    }

    /**
     * Resolves active block or timed parry against an incoming zombie melee strike.
     * Returns `(remainingDamage, wasParried)`.
     */
    fun resolveIncomingMeleeDefense(attacker: ZombieEntityState, rawDamage: Float): Pair<Float, Boolean> {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || !sim.isBlocking) {
            return rawDamage to false
        }
        if (sim.stamina < CddaRoomClearingRules.PARRY_STAMINA_COST) {
            sim.isBlocking = false
            return rawDamage to false
        }
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val meleeLevel = sim.skills.getLevel(SkillId.MELEE)

        // Timed Parry window (first 0.28s after raising guard): 0 damage + staggers attacker!
        if (sim.blockRaisedTimer <= CddaRoomClearingRules.PARRY_WINDOW_SEC) {
            sim.stamina = (sim.stamina - CddaRoomClearingRules.PARRY_STAMINA_COST).coerceAtLeast(0f)
            attacker.staggerTimer = maxOf(attacker.staggerTimer, CddaRoomClearingRules.PARRY_STAGGER_SEC)
            attacker.attackCooldown = maxOf(attacker.attackCooldown, 1.65f)
            attacker.hitFlash = 0.75f
            val dx = attacker.x - sim.playerX
            val dz = attacker.z - sim.playerZ
            val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
            val pushX = attacker.x + (dx / dist) * 0.9f
            val pushZ = attacker.z + (dz / dist) * 0.9f
            val bx = floor(pushX).toInt()
            val by = floor(attacker.y + 0.3f).toInt()
            val bz = floor(pushZ).toInt()
            if (sim.world.inBounds(bx, by, bz) && !sim.isBlockSolidForMovement(bx, by, bz)) {
                attacker.x = pushX
                attacker.z = pushZ
            }
            sim.swingProgress = 0.9f
            sim.audio.playHit(SoundKind.ORE)
            sim.spawnBlockParticles(attacker.x, attacker.y + 1.15f, attacker.z, TileId.GOLD_BLOCK, 10, 1.0f)
            sim.adjustSkillXp(SkillId.MELEE, 14, announce = false)
            sim.aimHazardHandler.onTimedBlockParry()
            sim.showToast("PARRIED ${attacker.variant.label}!", 0xFF38BDF8)
            sim.pushHudSnapshot()
            return 0f to true
        }

        // Held Active Block: absorbs 45..78% damage (+ active Martial Art block bonus) at stamina cost
        val mitigation = (CddaRoomClearingRules.blockMitigationFor(heldId, meleeLevel) +
            sim.aimHazardHandler.activeBlockBonus()).coerceIn(0.25f, 0.90f)
        sim.stamina = (sim.stamina - CddaRoomClearingRules.BLOCK_BASE_STAMINA_COST).coerceAtLeast(0f)
        if (sim.stamina < 4f) sim.isBlocking = false
        sim.audio.playHit(SoundKind.WOOD)
        sim.spawnBlockParticles(sim.playerX, sim.playerY + 1.1f, sim.playerZ, TileId.COBBLE, 5, 0f)
        val reduced = (rawDamage * (1f - mitigation)).coerceAtLeast(0.5f)
        sim.showToast("Blocked (${(mitigation * 100).toInt()}% absorbed)", 0xFF94A3B8)
        sim.pushHudSnapshot()
        return reduced to false
    }
}
