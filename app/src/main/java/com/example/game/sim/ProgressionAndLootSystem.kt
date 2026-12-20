package com.example.game.sim

import com.example.game.core.BlockRegistry
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.TileId
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolType
import com.example.game.core.WorldMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Owns crafting, furnace smelting, tool enchanting, island upgrades, slot equipping,
 * XP leveling, dropped loot magnetism/physics, and block particle emitters.
 */
internal class ProgressionAndLootSystem(private val sim: GameSimulation) {
    fun handleEnchantHeldTool(enchant: Int) {
        val slot = sim.slots[sim.selectedHotbarIndex]
        val def = ItemRegistry.get(slot.itemId)
        if (def == null || def.toolType == ToolType.NONE || def.toolType == ToolType.SWORD) {
            sim.showToast("Hold a Pickaxe, Shovel, Axe, Hoe, or Shears!", 0xFFF59E0B)
            return
        }
        val costs = ProgressionRegistry.enchantCosts(enchant)
        if (costs.isEmpty()) return
        if (!InventoryOps.canAfford(sim.slots, costs)) {
            sim.showToast("Need more Lapis & gems to enchant!", 0xFFEF4444)
            return
        }
        if (slot.enchant == enchant) {
            sim.showToast("Already has ${ToolEnchant.displayName(enchant)}!", 0xFF94A3B8)
            return
        }
        InventoryOps.deduct(sim.slots, costs)
        sim.slots[sim.selectedHotbarIndex] = slot.copy(enchant = enchant)
        sim.audio.playLevelUp()
        sim.showToast("${def.name} enchanted: ${ToolEnchant.displayName(enchant)}!", 0xFFA78BFA)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleRollEnchantHeldTool() {
        val slot = sim.slots[sim.selectedHotbarIndex]
        val def = ItemRegistry.get(slot.itemId)
        if (def == null || def.toolType == ToolType.NONE || def.toolType == ToolType.SWORD) {
            sim.showToast("Hold a Pickaxe, Shovel, Axe, Hoe, or Shears!", 0xFFF59E0B)
            return
        }
        if (!InventoryOps.canAfford(sim.slots, ProgressionRegistry.ENCHANT_ROLL_COST)) {
            sim.showToast("Need 2 Lapis & 1 Amethyst Shard!", 0xFFEF4444)
            return
        }
        InventoryOps.deduct(sim.slots, ProgressionRegistry.ENCHANT_ROLL_COST)
        val rolled = ProgressionRegistry.rollToolEnchant(sim.rng, forCrafting = false)
        sim.slots[sim.selectedHotbarIndex] = slot.copy(enchant = rolled)
        sim.audio.playLevelUp()
        sim.showToast("${def.name} rolled ${ToolEnchant.displayName(rolled)}!", 0xFFA78BFA)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleStartSmelt(recipeId: String): Boolean {
        if (sim.activeFurnaceRecipeId != null) {
            sim.showToast("Furnace is already smelting!", 0xFFF59E0B)
            return false
        }
        val recipe = ProgressionRegistry.furnaceRecipes.find { it.id == recipeId } ?: return false
        if (InventoryOps.countOf(sim.slots, recipe.inputItemId) < 1) {
            sim.showToast("Need ${ItemRegistry.nameOf(recipe.inputItemId)}!", 0xFFEF4444)
            return false
        }
        if (sim.furnaceFuelCharges <= 0) {
            val loaded = InventoryOps.consumeOneFuelUnit(sim.slots)
            if (loaded <= 0) {
                sim.showToast("Need fuel (Coal, Log, Plank, or Stick)!", 0xFFEF4444)
                return false
            }
            sim.furnaceFuelCharges += loaded
        }
        InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(recipe.inputItemId, 1)))
        sim.furnaceFuelCharges = (sim.furnaceFuelCharges - 1).coerceAtLeast(0)
        sim.activeFurnaceRecipeId = recipe.id
        sim.furnaceElapsed = 0f
        sim.audio.playPlace()
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun updateFurnace(dt: Float) {
        val recipeId = sim.activeFurnaceRecipeId ?: return
        val recipe = ProgressionRegistry.furnaceRecipes.find { it.id == recipeId }
        if (recipe == null) {
            sim.activeFurnaceRecipeId = null
            sim.furnaceElapsed = 0f
            return
        }
        sim.furnaceElapsed += dt
        if (sim.furnaceElapsed >= recipe.cookSeconds) {
            sim.activeFurnaceRecipeId = null
            sim.furnaceElapsed = 0f
            val added = InventoryOps.addItem(sim.slots, recipe.outputItemId, 1)
            if (added < 1) {
                spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, recipe.outputItemId, 1)
            }
            if (recipe.xpReward > 0) addXp(recipe.xpReward)
            sim.audio.playPickup()
            sim.showToast("Smelted 1× ${ItemRegistry.nameOf(recipe.outputItemId)}!", 0xFFFB923C)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun handleCraft(recipeId: String) {
        val recipe = ProgressionRegistry.recipes.find { it.id == recipeId } ?: return
        if (!InventoryOps.deduct(sim.slots, recipe.ingredients)) {
            sim.showToast("Missing ingredients", 0xFFEF4444)
            return
        }
        val outDef = ItemRegistry.get(recipe.outputItemId)
        val enchantableTool = recipe.outputCount == 1 && outDef != null &&
            outDef.toolType != ToolType.NONE && outDef.toolType != ToolType.SWORD
        val rolledEnchant = if (enchantableTool) {
            ProgressionRegistry.rollToolEnchant(sim.rng, forCrafting = true)
        } else {
            ToolEnchant.NONE
        }
        val added = InventoryOps.addItem(sim.slots, recipe.outputItemId, recipe.outputCount, enchant = rolledEnchant)
        if (added < recipe.outputCount) {
            spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, recipe.outputItemId, recipe.outputCount - added)
        }
        if (rolledEnchant != ToolEnchant.NONE) {
            sim.audio.playLevelUp()
            sim.showToast("Lucky! Crafted ${ItemRegistry.nameOf(recipe.outputItemId)} (${ToolEnchant.displayName(rolledEnchant)})!", 0xFFA78BFA)
        } else {
            sim.audio.playCraft()
            sim.showToast("Crafted ${recipe.outputCount}× ${ItemRegistry.nameOf(recipe.outputItemId)}", 0xFF34D399)
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleIslandUpgrade(tier: Int) {
        if (tier != sim.islandTier + 1) return
        val def = ProgressionRegistry.islandUpgrades.find { it.tier == tier } ?: return
        if (!InventoryOps.deduct(sim.slots, def.costs)) {
            sim.showToast("Gather required materials first", 0xFFEF4444)
            return
        }
        sim.islandTier = tier
        sim.world.applyIslandUpgrade(tier)
        sim.audio.playUpgrade()
        spawnBlockParticles(0.5f, 1.2f, 0.5f, TileId.SWATCH_GLOW_GREEN, 24, 1f)
        sim.showToast("Unlocked: ${def.name}!", 0xFF34D399)
        sim.saveDirty = true
        sim.emitSaveSnapshot()
        sim.pushHudSnapshot()
    }

    fun handleEquipOrUseSlot(slotIndex: Int) {
        if (slotIndex !in 0 until 36) return
        val s = sim.slots[slotIndex]
        if (s.isEmpty) return
        val def = ItemRegistry.get(s.itemId) ?: return
        if (def.armorSlot != null) {
            val targetIdx = def.armorSlot.slotIndex
            val old = sim.slots[targetIdx]
            sim.slots[targetIdx] = s
            sim.slots[slotIndex] = old
            sim.audio.playPlace()
            sim.showToast("Equipped ${def.name}", 0xFF38BDF8)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else if (def.category == ItemCategory.FOOD) {
            sim.health = (sim.health + def.healAmount).coerceAtMost(sim.maxHealth)
            sim.hunger = (sim.hunger + def.hungerAmount).coerceAtMost(20f)
            val nc = s.count - 1
            sim.slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
            sim.audio.playPickup()
            sim.showToast("Healed with ${def.name}", 0xFF34D399)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else if (def.id == ItemId.ENDER_EYE) {
            sim.worldInteractionSystem.handleSocketEnderEye()
        } else if (def.category == ItemCategory.ORB) {
            sim.combatAndAiSystem.handleSummonBoss(def.bossTier)
        } else if (slotIndex in 9..35) {
            val old = sim.slots[sim.selectedHotbarIndex]
            sim.slots[sim.selectedHotbarIndex] = s
            sim.slots[slotIndex] = old
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun updateLootDrops(dt: Float) {
        val magnetRadius = if (sim.worldMode == WorldMode.CLASSIC) 2.2f else 3.2f
        val it = sim.drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.age += dt
            val dx = sim.playerX - d.x
            val dy = (sim.playerY + 0.9f) - d.y
            val dz = sim.playerZ - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)

            if (d.age > 0.25f && dist < magnetRadius) {
                val pull = 9.5f * dt
                d.x += (dx / dist) * pull
                d.y += (dy / dist) * pull
                d.z += (dz / dist) * pull
                if (dist < 0.75f) {
                    val added = InventoryOps.addItem(sim.slots, d.itemId, d.count)
                    if (added > 0) {
                        sim.audio.playPickup()
                        sim.saveDirty = true
                        it.remove()
                        continue
                    }
                }
            } else {
                d.vy = (d.vy - 18f * dt).coerceAtLeast(-12f)
                d.x += d.vx * dt
                d.y += d.vy * dt
                d.z += d.vz * dt
                d.vx *= 0.92f
                d.vz *= 0.92f
                val gx = floor(d.x).toInt()
                val gy = floor(d.y - 0.15f).toInt()
                val gz = floor(d.z).toInt()
                if (BlockRegistry.isSolid(sim.world.getBlock(gx, gy, gz)) && d.vy < 0f) {
                    d.y = gy + 1.15f
                    d.vy = 0f
                }
            }
            if (d.y < -12f) {
                if (sim.worldMode == WorldMode.CLASSIC) {
                    sim.showToast("${ItemRegistry.nameOf(d.itemId)} lost to the Void!", 0xFFEF4444)
                } else {
                    InventoryOps.addItem(sim.slots, d.itemId, d.count)
                }
                it.remove()
            } else if (d.age > 45f) {
                InventoryOps.addItem(sim.slots, d.itemId, d.count)
                it.remove()
            }
        }
    }

    fun addXp(amount: Int) {
        sim.xp += amount
        val req = sim.level * 35
        if (sim.xp >= req) {
            sim.xp -= req
            sim.level++
            sim.maxHealth = (20f + (sim.level - 1) * 1.0f).coerceAtMost(36f)
            sim.health = sim.maxHealth
            sim.audio.playLevelUp()
            sim.showToast("LEVEL ${sim.level}! +Max Heart", 0xFFFBBF24)
        }
    }

    fun spawnLootDrop(x: Float, y: Float, z: Float, itemId: Int, count: Int) {
        val ang = sim.rng.nextFloat() * 2f * PI.toFloat()
        val spd = if (sim.worldMode == WorldMode.CLASSIC) 0.4f + sim.rng.nextFloat() * 0.55f else 1.0f + sim.rng.nextFloat() * 1.1f
        sim.drops.add(LootDrop(x, y, z, cos(ang) * spd, 4.2f, sin(ang) * spd, itemId, count))
    }

    fun spawnBlockParticles(x: Float, y: Float, z: Float, tileId: Int, count: Int, emissive: Float) {
        for (i in 0 until count) {
            if (sim.particles.size >= 220) break
            sim.particles.add(
                Particle(
                    x = x + (sim.rng.nextFloat() - 0.5f) * 0.65f,
                    y = y + (sim.rng.nextFloat() - 0.5f) * 0.65f,
                    z = z + (sim.rng.nextFloat() - 0.5f) * 0.65f,
                    vx = (sim.rng.nextFloat() - 0.5f) * 3.8f,
                    vy = 1.5f + sim.rng.nextFloat() * 3.6f,
                    vz = (sim.rng.nextFloat() - 0.5f) * 3.8f,
                    size = 0.08f + sim.rng.nextFloat() * 0.08f,
                    life = 0.35f + sim.rng.nextFloat() * 0.35f,
                    maxLife = 0.7f,
                    tileId = tileId,
                    emissive = emissive,
                ),
            )
        }
    }

    fun updateParticles(dt: Float) {
        var i = sim.particles.size - 1
        while (i >= 0) {
            val p = sim.particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                sim.particles.removeAt(i)
            } else {
                p.vy -= 14f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
            i--
        }
    }
}
