package com.example.game.sim

import com.example.R
import com.example.game.core.BiomeRegistry
import com.example.game.core.BlockRegistry
import com.example.game.core.CraftStation
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProficiencyId
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.SkillActionResolver
import com.example.game.core.SkillActionSpec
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
data class ActiveCraftState(
    val recipeId: String,
    val station: CraftStation,
    val ingredients: List<RecipeIngredient>,
    var elapsed: Float,
    val duration: Float,
)

internal class ProgressionAndLootSystem(private val sim: GameSimulation) {
    fun handleEnchantHeldTool(enchant: Int) {
        val slot = sim.slots[sim.selectedHotbarIndex]
        val def = ItemRegistry.get(slot.itemId)
        if (def == null || def.toolType == ToolType.NONE || def.toolType == ToolType.SWORD) {
            sim.showToast(R.string.toast_hold_enchantable_tool, 0xFFF59E0B, fallback = "Hold a Pickaxe, Shovel, Axe, Hoe, or Shears!")
            return
        }
        val bookshelfPower = sim.redstoneAndUtilitySystem.countNearbyBookshelves()
        val costs = ProgressionRegistry.enchantCosts(enchant, bookshelfPower)
        if (costs.isEmpty()) return
        if (!InventoryOps.canAfford(sim.slots, costs)) {
            sim.showToast(R.string.toast_need_enchant_materials, 0xFFEF4444, fallback = "Need more Lapis & gems to enchant!")
            return
        }
        if (slot.enchant == enchant) {
            val enchName = ToolEnchant.displayName(enchant)
            sim.showToast(R.string.toast_already_has_enchant, 0xFF94A3B8, enchName, fallback = "Already has $enchName!")
            return
        }
        InventoryOps.deduct(sim.slots, costs)
        sim.slots[sim.selectedHotbarIndex] = slot.copy(enchant = enchant)
        sim.audio.playLevelUp()
        val enchName = ToolEnchant.displayName(enchant)
        sim.showToast(R.string.toast_tool_enchanted, 0xFFA78BFA, def.name, enchName, fallback = "${def.name} enchanted: $enchName!")
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleRollEnchantHeldTool() {
        val slot = sim.slots[sim.selectedHotbarIndex]
        val def = ItemRegistry.get(slot.itemId)
        if (def == null || def.toolType == ToolType.NONE || def.toolType == ToolType.SWORD) {
            sim.showToast(R.string.toast_hold_enchantable_tool, 0xFFF59E0B, fallback = "Hold a Pickaxe, Shovel, Axe, Hoe, or Shears!")
            return
        }
        val bookshelfPower = sim.redstoneAndUtilitySystem.countNearbyBookshelves()
        val rollCosts = ProgressionRegistry.enchantRollCosts(bookshelfPower)
        if (!InventoryOps.canAfford(sim.slots, rollCosts)) {
            sim.showToast(R.string.toast_need_roll_materials, 0xFFEF4444, fallback = "Need more Lapis & Amethyst Shard!")
            return
        }
        InventoryOps.deduct(sim.slots, rollCosts)
        val rolled = ProgressionRegistry.rollToolEnchant(sim.rng, forCrafting = false, bookshelfPower = bookshelfPower)
        sim.slots[sim.selectedHotbarIndex] = slot.copy(enchant = rolled)
        sim.audio.playLevelUp()
        val rolledName = ToolEnchant.displayName(rolled)
        sim.showToast(R.string.toast_tool_rolled_enchant, 0xFFA78BFA, def.name, rolledName, fallback = "${def.name} rolled $rolledName!")
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleStartSmelt(recipeId: String): Boolean {
        if (sim.activeFurnaceRecipeId != null) {
            sim.showToast(R.string.toast_furnace_busy, 0xFFF59E0B, fallback = "Furnace is already smelting!")
            return false
        }
        val recipe = ProgressionRegistry.furnaceRecipes.find { it.id == recipeId } ?: return false
        if (InventoryOps.countOf(sim.slots, recipe.inputItemId) < 1) {
            val inputName = ItemRegistry.nameOf(recipe.inputItemId)
            sim.showToast(R.string.toast_need_item, 0xFFEF4444, inputName, fallback = "Need $inputName!")
            return false
        }
        if (sim.furnaceFuelCharges <= 0) {
            val loaded = InventoryOps.consumeOneFuelUnit(sim.slots)
            if (loaded <= 0) {
                sim.showToast(R.string.toast_need_fuel, 0xFFEF4444, fallback = "Need fuel (Coal, Log, Plank, or Stick)!")
                return false
            }
            sim.furnaceFuelCharges += loaded
        }
        InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(recipe.inputItemId, 1)))
        sim.furnaceFuelCharges = (sim.furnaceFuelCharges - 1).coerceAtLeast(0)
        sim.activeFurnaceRecipeId = recipe.id
        sim.furnaceElapsed = 0f
        sim.syncFurnaceLighting()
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
            sim.syncFurnaceLighting()
            return
        }
        sim.furnaceElapsed += dt
        if (sim.furnaceElapsed >= recipe.cookSeconds) {
            sim.activeFurnaceRecipeId = null
            sim.furnaceElapsed = 0f
            sim.syncFurnaceLighting()
            val added = InventoryOps.addItem(sim.slots, recipe.outputItemId, 1)
            if (added < 1) {
                spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, recipe.outputItemId, 1)
            }
            if (recipe.xpReward > 0) addXp(recipe.xpReward)
            sim.audio.playPickup()
            val outName = ItemRegistry.nameOf(recipe.outputItemId)
            sim.showToast(R.string.toast_smelted_item, 0xFFFB923C, outName, fallback = "Smelted 1× $outName!")
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun updateActiveCraft(dt: Float) {
        val active = sim.activeCraft ?: return
        active.elapsed += dt.coerceAtLeast(0f)
        if (active.elapsed >= active.duration) {
            sim.activeCraft = null
            val recipe = com.example.game.core.CddaRecipeCatalog.findById(active.recipeId)
            val spec = com.example.game.core.CddaRecipeCatalog.skillSpecForRecipe(active.recipeId)
            if (recipe == null) {
                refundIngredients(active.ingredients)
                sim.pushHudSnapshot()
                return
            }
            completeCraft(
                recipe = recipe,
                isCdda = true,
                recipeSpec = spec,
                consumedIngredients = active.ingredients,
            )
        }
    }

    fun handleCancelCraft() {
        val active = sim.activeCraft ?: return
        sim.activeCraft = null
        refundIngredients(active.ingredients)
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.showToast("Craft cancelled — ingredients returned", 0xFF94A3B8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun refundIngredients(ingredients: List<RecipeIngredient>) {
        for (ing in ingredients) {
            if (ing.count <= 0 || ing.itemId == 0) continue
            val added = InventoryOps.addItem(sim.slots, ing.itemId, ing.count)
            if (added < ing.count) {
                spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, ing.itemId, ing.count - added)
            }
        }
    }

    fun handleCraft(recipeId: String, station: CraftStation = CraftStation.WORKBENCH) {
        val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val recipe = if (isCdda) {
            com.example.game.core.CddaRecipeCatalog.findById(recipeId)
        } else {
            ProgressionRegistry.recipes.find { it.id == recipeId }
        } ?: return
        val baseOutName = ItemRegistry.nameOf(recipe.outputItemId)
        if (!isCdda && station == CraftStation.INVENTORY && recipe.requiredStation == CraftStation.WORKBENCH) {
            sim.showToast(R.string.toast_need_workbench, 0xFFF59E0B, baseOutName, fallback = "Use a placed Workbench to craft $baseOutName!")
            return
        }
        if (isCdda && sim.activeCraft != null) {
            val curName = com.example.game.core.CddaRecipeCatalog.findById(sim.activeCraft!!.recipeId)
                ?.let { ItemRegistry.nameOf(it.outputItemId) } ?: "item"
            sim.showToast("Already crafting $curName — wait or cancel", 0xFFF59E0B)
            return
        }
        if (!InventoryOps.deduct(sim.slots, recipe.ingredients)) {
            sim.showToast(R.string.toast_missing_ingredients, 0xFFEF4444, fallback = "Missing ingredients")
            return
        }
        val recipeSpec = if (isCdda) com.example.game.core.CddaRecipeCatalog.skillSpecForRecipe(recipe.id) else null
        if (recipeSpec != null) {
            val preview = SkillActionResolver.preview(recipeSpec, sim.skills)
            if (preview.delaySeconds > 0f) {
                sim.activeCraft = ActiveCraftState(
                    recipeId = recipe.id,
                    station = station,
                    ingredients = recipe.ingredients,
                    elapsed = 0f,
                    duration = preview.delaySeconds,
                )
                sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                val missLabel = preview.missingProficiencies.joinToString(", ") { it.label }
                sim.showToast("Crafting $baseOutName (${"%.1f".format(preview.delaySeconds)}s · missing $missLabel)", 0xFFF59E0B)
                sim.pushHudSnapshot()
                return
            }
        }
        completeCraft(
            recipe = recipe,
            isCdda = isCdda,
            recipeSpec = recipeSpec,
            consumedIngredients = recipe.ingredients,
        )
    }

    private fun completeCraft(
        recipe: com.example.game.core.CraftRecipe,
        isCdda: Boolean,
        recipeSpec: SkillActionSpec?,
        consumedIngredients: List<RecipeIngredient>,
    ) {
        if (recipeSpec != null) {
            val outcome = SkillActionResolver.resolveCraft(recipeSpec, sim.skills, consumedIngredients, sim.rng)
            val skillRes = sim.adjustSkillXp(recipeSpec.skill, outcome.skillXpGain, announce = false)
            val masteredLabels = ArrayList<String>()
            for ((prof, xpGain) in outcome.profXpGains) {
                val pRes = sim.adjustProficiencyXp(prof, xpGain, announce = false)
                if (pRes.newlyMastered) masteredLabels += prof.label
            }
            if (!outcome.succeeded) {
                refundIngredients(outcome.retainedIngredients)
                sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                val keptUnits = outcome.retainedIngredients.sumOf { it.count }
                val totalUnits = consumedIngredients.sumOf { it.count }
                val wasteNote = if (outcome.wastedExtras.isNotEmpty()) {
                    val wName = ItemRegistry.nameOf(outcome.wastedExtras.first().itemId)
                    " · extra waste: 1× $wName"
                } else ""
                val milestone = buildString {
                    if (skillRes.leveledUp) append(" · ${recipeSpec.skill.label} Lv.${skillRes.newLevel}!")
                    if (masteredLabels.isNotEmpty()) append(" · Mastered ${masteredLabels.joinToString(", ")}!")
                }
                if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp()
                sim.showToast(
                    "${recipeSpec.skill.label} failed! Kept $keptUnits/$totalUnits mats$wasteNote (+${skillRes.delta} XP)$milestone",
                    0xFFF59E0B,
                )
                sim.saveDirty = true
                sim.pushHudSnapshot()
                return
            }
            val outName = ItemRegistry.nameOf(recipe.outputItemId)
            val added = InventoryOps.addItem(sim.slots, recipe.outputItemId, recipe.outputCount)
            if (added < recipe.outputCount) {
                spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, recipe.outputItemId, recipe.outputCount - added)
            }
            sim.audio.playCraft()
            val milestone = buildString {
                if (skillRes.leveledUp) append(" · ${recipeSpec.skill.label} Lv.${skillRes.newLevel}!")
                if (masteredLabels.isNotEmpty()) append(" · Mastered ${masteredLabels.joinToString(", ")}!")
            }
            if (skillRes.leveledUp || masteredLabels.isNotEmpty()) {
                sim.audio.playLevelUp()
                sim.showToast("Crafted ${recipe.outputCount}× $outName$milestone", recipeSpec.skill.accentHex)
            } else {
                sim.showToast("Crafted ${recipe.outputCount}× $outName (+${skillRes.delta} ${recipeSpec.skill.label} XP)", 0xFF34D399)
            }
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }

        val actualOutputId = if (!isCdda && recipe.id == "painting") {
            ItemId.PAINTING_POOL_START + sim.rng.nextInt(ItemId.PAINTING_POOL_COUNT)
        } else {
            recipe.outputItemId
        }
        val outName = ItemRegistry.nameOf(actualOutputId)
        val outDef = ItemRegistry.get(actualOutputId)
        val enchantableTool = !isCdda && recipe.outputCount == 1 && outDef != null &&
            outDef.toolType != ToolType.NONE && outDef.toolType != ToolType.SWORD
        val rolledEnchant = if (enchantableTool) {
            val bookshelfPower = sim.redstoneAndUtilitySystem.countNearbyBookshelves()
            ProgressionRegistry.rollToolEnchant(sim.rng, forCrafting = true, bookshelfPower = bookshelfPower)
        } else {
            ToolEnchant.NONE
        }
        val added = InventoryOps.addItem(sim.slots, actualOutputId, recipe.outputCount, enchant = rolledEnchant)
        if (added < recipe.outputCount) {
            spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, actualOutputId, recipe.outputCount - added)
        }
        if (rolledEnchant != ToolEnchant.NONE) {
            sim.audio.playLevelUp()
            val enchName = ToolEnchant.displayName(rolledEnchant)
            sim.showToast(R.string.toast_lucky_craft, 0xFFA78BFA, outName, enchName, fallback = "Lucky! Crafted $outName ($enchName)!")
        } else {
            sim.audio.playCraft()
            sim.showToast(R.string.toast_crafted_item, 0xFF34D399, recipe.outputCount, outName, fallback = "Crafted ${recipe.outputCount}× $outName")
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleUseRandomSeedBag(slotIndex: Int = sim.selectedHotbarIndex): Boolean {
        if (slotIndex !in 0 until 36) return false
        val bagSlot = sim.slots[slotIndex]
        if (bagSlot.isEmpty || bagSlot.itemId != ItemId.RANDOM_SEED_BAG) return false

        val (picked, nextStreak) = BiomeRegistry.rollBiomeSeedFromBag(
            playerPhaseIndex = sim.phaseIndex,
            discoveredMask = sim.discoveredBiomesMask,
            duplicateStreak = sim.seedBagDuplicateStreak,
            rng = sim.rng,
        )
        val remaining = bagSlot.count - 1
        sim.slots[slotIndex] = if (remaining <= 0) InventorySlot() else bagSlot.copy(count = remaining)

        val added = InventoryOps.addItem(sim.slots, picked.seedItemId, 1)
        if (added < 1) {
            spawnLootDrop(sim.playerX, sim.playerY + 1.0f, sim.playerZ, picked.seedItemId, 1)
        }
        sim.seedBagDuplicateStreak = nextStreak
        sim.audio.playUpgrade()
        sim.showToast(
            R.string.toast_unpacked_seed,
            picked.accentHex,
            picked.displayName,
            fallback = "Unpacked: ${picked.displayName} Seed!",
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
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
            sim.showToast(R.string.toast_equipped_armor, 0xFF38BDF8, def.name, fallback = "Equipped ${def.name}")
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else if (def.category == ItemCategory.FOOD) {
            val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
            val isMedical = def.id == ItemId.BANDAGE || def.id == ItemId.MEDKIT || def.id == ItemId.HERBAL_POULTICE
            if (isCdda && isMedical) {
                val missingHp = (sim.maxHealth - sim.health).coerceAtLeast(0f)
                val med = SkillActionResolver.resolveMedicalUse(def.healAmount, missingHp, sim.skills)
                sim.health = (sim.health + med.healedAmount).coerceAtMost(sim.maxHealth)
                val skillRes = sim.adjustSkillXp(com.example.game.core.SkillId.HEALTH_CARE, med.skillXpGain, announce = false)
                val profRes = sim.adjustProficiencyXp(ProficiencyId.WOUND_CARE, med.woundCareXpGain, announce = false)
                val nc = s.count - 1
                sim.slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
                if (skillRes.leveledUp || profRes.newlyMastered) sim.audio.playLevelUp() else sim.audio.playPickup()
                val bonusTag = if (med.bonusPercent > 0) " (+${med.bonusPercent}%)" else ""
                val milestone = buildString {
                    if (skillRes.leveledUp) append(" · Health Care Lv.${skillRes.newLevel}!")
                    if (profRes.newlyMastered) append(" · Mastered Wound Care!")
                }
                sim.showToast(
                    "Used ${def.name}: +${"%.1f".format(med.healedAmount)} HP$bonusTag (+${skillRes.delta} XP)$milestone",
                    0xFF34D399,
                )
            } else {
                sim.health = (sim.health + def.healAmount).coerceAtMost(sim.maxHealth)
                sim.hunger = (sim.hunger + def.hungerAmount).coerceAtMost(20f)
                val nc = s.count - 1
                sim.slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
                sim.audio.playPickup()
                sim.showToast(R.string.toast_healed_with, 0xFF34D399, def.name, fallback = "Healed with ${def.name}")
            }
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else if (def.id == ItemId.RANDOM_SEED_BAG) {
            handleUseRandomSeedBag(slotIndex)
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
                    val lostName = ItemRegistry.nameOf(d.itemId)
                    sim.showToast(R.string.toast_lost_to_void, 0xFFEF4444, lostName, fallback = "$lostName lost to the Void!")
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
            sim.showToast(R.string.toast_level_up, 0xFFFBBF24, sim.level, fallback = "LEVEL ${sim.level}! +Max Heart")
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
