package com.example.game.sim

import com.example.game.core.BlockRegistry
import com.example.game.core.CddaLivestockManager
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LivestockSpecies
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldMode
import kotlin.math.floor

/**
 * Simulation handler for Wave 2A livestock husbandry (Chickens, Goats, Cattle) and rideable Horses.
 */
internal class CddaLivestockHandler(private val sim: GameSimulation) {
    private var spawnScanAccum = 0f

    fun clear() {
        sim.cddaLivestock.clear()
        sim.inspectedLivestockId = 0
        spawnScanAccum = 0f
    }

    fun inspectLivestock(id: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val e = sim.cddaLivestock.getById(id) ?: return
        sim.inspectedLivestockId = e.id
        sim.audio.playLeverClick()
        sim.pushHudSnapshot()
    }

    fun dismissCard() {
        if (sim.inspectedLivestockId != 0) {
            sim.inspectedLivestockId = 0
            sim.pushHudSnapshot()
        }
    }

    fun feedLivestock(id: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val e = sim.cddaLivestock.getById(id) ?: return
        val feedIdx = sim.slots.indexOfFirst {
            it.count > 0 && (
                it.itemId == ItemId.ANIMAL_FEED ||
                    it.itemId == ItemId.WILD_HERBS ||
                    it.itemId == ItemId.WILD_BERRIES
                )
        }
        if (feedIdx < 0) {
            sim.showToast("Need Animal Feed, Wild Herbs, or Berries.", 0xFFF59E0B)
            return
        }
        val slot = sim.slots[feedIdx]
        val next = slot.count - 1
        sim.slots[feedIdx] = if (next <= 0) InventorySlot() else slot.copy(count = next)
        val (ok, msg) = sim.cddaLivestock.feed(id)
        if (ok) {
            sim.audio.playPickup()
            sim.adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, 10)
            sim.showToast(msg, 0xFF34D399)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else {
            sim.showToast(msg, 0xFFF59E0B)
        }
    }

    fun toggleTether(id: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val e = sim.cddaLivestock.getById(id) ?: return
        if (!e.isTethered && InventoryOps.countOf(sim.slots, ItemId.TETHER_ROPE) <= 0 &&
            InventoryOps.countOf(sim.slots, ItemId.CORDAGE) <= 0
        ) {
            sim.showToast("Need Tether Rope or Cordage to pen ${e.species.label}.", 0xFFF59E0B)
            return
        }
        val anchorX = floor(sim.playerX).toInt()
        val anchorY = floor(sim.playerY).toInt()
        val anchorZ = floor(sim.playerZ).toInt()
        val (ok, msg) = sim.cddaLivestock.toggleTether(id, anchorX, anchorY, anchorZ)
        sim.audio.playLeverClick()
        sim.showToast(msg, if (ok) 0xFF22D3EE else 0xFFF59E0B)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun collectProduct(id: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val e = sim.cddaLivestock.getById(id) ?: return
        if (!e.hasProductReady) {
            sim.showToast("${e.species.label} has nothing ready yet.", 0xFF94A3B8)
            return
        }
        if (e.species.requiresBottleForProduct) {
            val bottleIdx = sim.slots.indexOfFirst { it.itemId == ItemId.EMPTY_BOTTLE && it.count > 0 }
            if (bottleIdx < 0) {
                sim.showToast("Need an Empty Bottle to milk ${e.species.label}.", 0xFFF59E0B)
                return
            }
            val b = sim.slots[bottleIdx]
            val left = b.count - 1
            sim.slots[bottleIdx] = if (left <= 0) InventorySlot() else b.copy(count = left)
        }
        val itemId = sim.cddaLivestock.collectProduct(id)
        if (itemId <= 0) return
        val added = InventoryOps.addItem(sim.slots, itemId, 1)
        if (added < 1) {
            sim.spawnLootDrop(e.x, e.y + 0.5f, e.z, itemId, 1)
        }
        sim.audio.playPickup()
        val label = com.example.game.core.ItemRegistry.get(itemId)?.name ?: "item"
        sim.showToast("Collected $label from ${e.species.label}!", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun breedLivestock(id: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val baby = sim.cddaLivestock.breedWithNearbyMate(id)
        if (baby == null) {
            sim.showToast("Need a second tamed, well-fed mate nearby.", 0xFFF59E0B)
            return
        }
        sim.audio.playLevelUp()
        sim.showToast("A new ${baby.species.label} was born!", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun equipHorseGear(id: Int, isSaddlebag: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val e = sim.cddaLivestock.getById(id) ?: return
        if (!e.species.canRide) return
        if (!e.tamed) {
            sim.showToast("Tame the horse first by feeding it.", 0xFFF59E0B)
            return
        }
        val targetItem = if (isSaddlebag) ItemId.SADDLEBAGS else ItemId.HORSE_SADDLE
        val slotIdx = sim.slots.indexOfFirst { it.itemId == targetItem && it.count > 0 }
        if (slotIdx < 0) {
            val need = if (isSaddlebag) "Leather Saddlebags" else "Horse Saddle"
            sim.showToast("Need $need in your inventory.", 0xFFF59E0B)
            return
        }
        val ok = if (isSaddlebag) sim.cddaLivestock.equipSaddlebags(id) else sim.cddaLivestock.equipSaddle(id)
        if (!ok) {
            sim.showToast(if (isSaddlebag) "Saddlebags already equipped." else "Saddle already equipped.", 0xFF94A3B8)
            return
        }
        val s = sim.slots[slotIdx]
        val next = s.count - 1
        sim.slots[slotIdx] = if (next <= 0) InventorySlot() else s.copy(count = next)
        sim.audio.playPlace()
        sim.showToast(
            if (isSaddlebag) "Equipped saddlebags (6 slots)!" else "Saddled horse! Ready to ride.",
            0xFF34D399,
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun toggleMount(id: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (sim.cddaLivestock.mountedId > 0) {
            val prev = sim.cddaLivestock.dismount()
            sim.audio.playLeverClick()
            sim.showToast("Dismounted ${prev?.species?.label ?: "mount"}.", 0xFF94A3B8)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }
        val e = sim.cddaLivestock.getById(id) ?: return
        if (!e.canMount) {
            sim.showToast("Tame and saddle the horse before riding.", 0xFFF59E0B)
            return
        }
        if (sim.cddaLivestock.mount(id)) {
            sim.inspectedLivestockId = 0
            sim.audio.playPickup()
            sim.showToast("Mounted ${e.species.label}! Faster travel & reduced stamina drain.", 0xFF22D3EE)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun transferSaddlebag(horseId: Int, slotIndex: Int, toBag: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val e = sim.cddaLivestock.getById(horseId) ?: return
        if (!e.hasSaddlebags) {
            sim.showToast("Equip saddlebags first.", 0xFFF59E0B)
            return
        }
        if (toBag) {
            if (slotIndex !in sim.slots.indices) return
            val inv = sim.slots[slotIndex]
            if (inv.isEmpty) return
            val moved = sim.cddaLivestock.addToSaddlebag(horseId, inv.itemId, inv.count, inv.durability)
            if (moved <= 0) {
                sim.showToast("Saddlebags are full.", 0xFFF59E0B)
                return
            }
            val left = inv.count - moved
            sim.slots[slotIndex] = if (left <= 0) InventorySlot() else inv.copy(count = left)
            sim.audio.playPickup()
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else {
            val taken = sim.cddaLivestock.takeFromSaddlebag(horseId, slotIndex) ?: return
            val added = InventoryOps.addItem(sim.slots, taken.itemId, taken.count)
            if (added < taken.count) {
                sim.spawnLootDrop(sim.playerX, sim.playerY + 0.5f, sim.playerZ, taken.itemId, taken.count - added)
            }
            sim.audio.playPickup()
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun tick(dt: Float, movingNow: Boolean, sprintingNow: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        sim.cddaLivestock.tick(
            dt = dt,
            rng = sim.rng,
            isSolidBlock = { x, y, z ->
                sim.world.inBounds(x, y, z) && BlockRegistry.isSolid(sim.world.getBlock(x, y, z), sim.worldMode)
            },
            playerMoving = movingNow,
            playerSprinting = sprintingNow,
        )
        // Keep ridden horse anchored beneath the player
        val mounted = sim.cddaLivestock.mountedEntity()
        if (mounted != null) {
            mounted.x = sim.playerX
            mounted.y = sim.playerY
            mounted.z = sim.playerZ
            mounted.yaw = sim.yaw
        }
        // Clear card if player walked far away or entity disappeared
        if (sim.inspectedLivestockId > 0) {
            val inspected = sim.cddaLivestock.getById(sim.inspectedLivestockId)
            if (inspected == null) {
                sim.inspectedLivestockId = 0
            } else {
                val dx = inspected.x - sim.playerX
                val dz = inspected.z - sim.playerZ
                if (dx * dx + dz * dz > 49f) {
                    sim.inspectedLivestockId = 0
                }
            }
        }
        // Periodic farm/ranch/field ambient livestock spawning
        spawnScanAccum += dt
        if (spawnScanAccum >= 8f) {
            spawnScanAccum = 0f
            trySpawnNearRuralDistrict()
        }
    }

    private fun trySpawnNearRuralDistrict() {
        if (sim.cddaLivestock.entities.size >= CddaLivestockManager.MAX_LIVESTOCK) return
        val px = floor(sim.playerX).toInt()
        val pz = floor(sim.playerZ).toInt()
        val dist = com.example.game.core.CddaDistrictGenerator.districtAt(
            worldSeed = sim.world.worldSeed,
            wx = px,
            wz = pz,
        )
        if (dist != UrbanDistrict.FARM && dist != UrbanDistrict.RANCH && dist != UrbanDistrict.FIELD) return
        val nearby = sim.cddaLivestock.entities.count { e ->
            val dx = e.x - sim.playerX
            val dz = e.z - sim.playerZ
            dx * dx + dz * dz <= 32f * 32f
        }
        if (nearby >= 4) return
        val ox = px + (sim.rng.nextInt(15) - 7)
        val oz = pz + (sim.rng.nextInt(15) - 7)
        val dxp = (ox + 0.5f) - sim.playerX
        val dzp = (oz + 0.5f) - sim.playerZ
        if (dxp * dxp + dzp * dzp < 16f) return
        val groundY = findSurfaceY(ox, oz) ?: return
        val species = when (dist) {
            UrbanDistrict.RANCH -> when (sim.rng.nextInt(10)) {
                0, 1, 2, 3 -> LivestockSpecies.HORSE
                4, 5, 6 -> LivestockSpecies.CATTLE
                7, 8 -> LivestockSpecies.GOAT
                else -> LivestockSpecies.CHICKEN
            }
            UrbanDistrict.FARM -> when (sim.rng.nextInt(10)) {
                0, 1, 2, 3 -> LivestockSpecies.CHICKEN
                4, 5, 6 -> LivestockSpecies.GOAT
                7, 8 -> LivestockSpecies.CATTLE
                else -> LivestockSpecies.HORSE
            }
            else -> when (sim.rng.nextInt(4)) {
                0 -> LivestockSpecies.HORSE
                1 -> LivestockSpecies.GOAT
                else -> LivestockSpecies.CHICKEN
            }
        }
        sim.cddaLivestock.spawn(
            species = species,
            x = ox + 0.5f,
            y = groundY + 1f,
            z = oz + 0.5f,
            tamed = false,
            productReadyNow = species.productItemId > 0,
        )
    }

    private fun findSurfaceY(wx: Int, wz: Int): Int? {
        if (!sim.world.inBounds(wx, 10, wz)) return null
        val startY = (floor(sim.playerY).toInt() + 10).coerceAtMost(sim.world.maxY - 2)
        val endY = (floor(sim.playerY).toInt() - 10).coerceAtLeast(sim.world.minY + 1)
        for (y in startY downTo endY) {
            val b = sim.world.getBlock(wx, y, wz)
            val above = sim.world.getBlock(wx, y + 1, wz)
            if (BlockRegistry.isSolid(b, sim.worldMode) && !BlockRegistry.isSolid(above, sim.worldMode)) {
                return y
            }
        }
        return null
    }
}
