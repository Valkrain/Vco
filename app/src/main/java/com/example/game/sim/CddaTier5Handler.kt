package com.example.game.sim

import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaDisassemblyCatalog
import com.example.game.core.CddaInventoryControls
import com.example.game.core.CddaPrimitiveTools
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaToolRepairCatalog
import com.example.game.core.CraftStation
import com.example.game.core.DisassemblyCheck
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProficiencyId
import com.example.game.core.RecipeIngredient
import com.example.game.core.SkillId
import com.example.game.core.SoundKind
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolRepairCheck
import com.example.game.core.WorldMode

/**
 * Coordinates Cataclysm v5 simulation mechanics:
 * - Timed tool-gated item disassembly & component recovery
 * - Non-garment tool & melee-weapon repair & wear
 * - Multi-unit batch crafting queue execution
 * (Animal corpse butchery & unified liquid handling hook in as Steps 4 & 5 arrive.)
 */
internal class CddaTier5Handler(private val sim: GameSimulation) {
    private var drainingCraftQueue = false

    fun startDisassembleSlot(slotIndex: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (slotIndex !in 0 until 36) {
            sim.showToast("Move item into pack first", 0xFFF59E0B)
            return false
        }
        val slot = sim.slots[slotIndex]
        if (slot.isEmpty) return false

        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }

        val liquidState = com.example.game.core.CddaLiquidSystem.inspectSlot(slot)
        if (liquidState != null && !liquidState.isDiscreteBottle && !liquidState.isEmpty) {
            sim.showToast("Empty ${liquidState.fluid?.label ?: "liquid"} from ${ItemRegistry.nameOf(slot.itemId)} before disassembling!", 0xFFF59E0B)
            return false
        }

        val check = CddaDisassemblyCatalog.checkDisassembly(
            slots = sim.slots,
            slotIndex = slotIndex,
            skills = sim.skills,
            cddaSpeed = sim.cddaSpeed,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            groundDrops = sim.drops,
            hasMultitoolBionic = sim.cddaBionics.computeModifiers().multitoolPassive,
        )
        when (check) {
            is DisassemblyCheck.Blocked -> {
                sim.showToast(check.reason, 0xFFF59E0B)
                sim.pushHudSnapshot()
                return false
            }
            is DisassemblyCheck.Ready -> {
                sim.refreshCddaMovementStats()
                sim.activeCraft = ActiveCraftState(
                    recipeId = "disassemble_${slot.itemId}_$slotIndex",
                    station = CraftStation.INVENTORY,
                    ingredients = emptyList(),
                    elapsed = 0f,
                    duration = check.durationSeconds,
                    actionKind = TimedActionKind.DISASSEMBLE_ITEM,
                    labelOverride = check.label,
                    slotFrom = slotIndex,
                    actionCount = slot.itemId,
                )
                sim.audio.playHit(SoundKind.ORE)
                sim.showToast("${check.label} (${"%.1f".format(check.durationSeconds)}s)", 0xFF38BDF8)
                sim.pushHudSnapshot()
                return true
            }
        }
    }

    fun completeDisassembleSlot(active: ActiveCraftState) {
        val slotIdx = active.slotFrom
        if (slotIdx !in 0 until 36) {
            sim.pushHudSnapshot()
            return
        }
        val slot = sim.slots[slotIdx]
        if (slot.isEmpty || slot.itemId != active.actionCount) {
            sim.showToast("Disassembly cancelled — item moved", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val spec = CddaDisassemblyCatalog.specFor(slot.itemId) ?: run {
            sim.pushHudSnapshot()
            return
        }

        // Auto-unload rounds or battery safely before destroying the parent item.
        val unloadSummary = autoUnloadLoadedGear(slot)
        if (slot.itemId == ItemId.FLASHLIGHT) {
            val anotherLit = sim.slots.indices.any { idx ->
                idx != slotIdx && sim.slots[idx].itemId == ItemId.FLASHLIGHT && sim.slots[idx].durability > 0
            }
            if (!anotherLit) sim.flashlightOn = false
        }

        // Preserve filthy status so materials recovered from dirty items must be washed clean.
        val wasFilthy = CddaClothingAndArmor.isFilthy(slot)
        val yieldEnchant = if (wasFilthy) CddaClothingAndArmor.FILTHY_BIT else ToolEnchant.NONE

        // Deduct 1 unit of the target item.
        val left = slot.count - 1
        sim.slots[slotIdx] = if (left <= 0) InventorySlot() else slot.copy(count = left)

        val skillLv = sim.skills.getLevel(spec.skill)
        val profBonus = spec.proficiencies.maxOfOrNull { sim.skills.getProficiencyProgress(it).progress } ?: 0f
        val hasBionic = sim.cddaBionics.computeModifiers().multitoolPassive
        val successChance = (0.76f + skillLv * 0.045f + profBonus * 0.14f + (if (hasBionic) 0.06f else 0f))
            .coerceIn(0.70f, 0.99f)
        val succeeded = sim.rng.nextFloat() < successChance

        val yields = CddaDisassemblyCatalog.rollYields(spec, sim.skills, sim.rng, succeeded = succeeded)
        val skXp = if (succeeded) spec.skillXp else (spec.skillXp / 2).coerceAtLeast(4)
        val skRes = sim.adjustSkillXp(spec.skill, skXp, announce = false)
        val pXp = if (succeeded) spec.profXp else (spec.profXp / 2).coerceAtLeast(3)
        val mastered = ArrayList<String>()
        for (p in spec.proficiencies) {
            val pr = sim.adjustProficiencyXp(p, pXp, announce = false)
            if (pr.newlyMastered) mastered += p.label
        }

        val summaryParts = ArrayList<String>(yields.size)
        for (y in yields) {
            val added = sim.addCddaItem(y.itemId, y.count, enchant = yieldEnchant)
            if (added < y.count) {
                sim.spawnLootDrop(
                    sim.playerX,
                    sim.playerY + 0.85f,
                    sim.playerZ,
                    y.itemId,
                    y.count - added,
                    enchant = yieldEnchant,
                )
            }
            val itemName = ItemRegistry.nameOf(y.itemId)
            summaryParts += if (wasFilthy) "${y.count}× $itemName (Filthy)" else "${y.count}× $itemName"
        }

        sim.refreshCddaMovementStats()
        if (skRes.leveledUp || mastered.isNotEmpty()) {
            sim.audio.playLevelUp()
        } else if (succeeded) {
            sim.audio.playPickup()
        } else {
            sim.audio.playHit(SoundKind.ORE)
        }
        val milestone = buildString {
            if (skRes.leveledUp) append(" · ${spec.skill.label} Lv.${skRes.newLevel}!")
            if (mastered.isNotEmpty()) append(" · Mastered ${mastered.joinToString(", ")}!")
        }
        val prefix = if (succeeded) "Disassembled" else "Salvaged (rough)"
        val unloadTag = if (unloadSummary.isNotEmpty()) " (unloaded $unloadSummary)" else ""
        sim.showToast(
            "$prefix ${ItemRegistry.nameOf(active.actionCount)}$unloadTag: ${summaryParts.joinToString(", ")} (+${skRes.delta} ${spec.skill.label} XP)$milestone",
            when {
                wasFilthy -> 0xFFC08552
                succeeded -> 0xFF34D399
                else -> 0xFFF59E0B
            },
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun autoUnloadLoadedGear(slot: InventorySlot): String {
        val gearSpec = CddaInventoryControls.loadedGearSpecFor(slot.itemId) ?: return ""
        val units = CddaInventoryControls.loadedUnits(slot, gearSpec)
        if (units <= 0) return ""
        val added = sim.addCddaItem(gearSpec.loadItemId, units)
        if (added < units) {
            sim.spawnLootDrop(sim.playerX, sim.playerY + 0.8f, sim.playerZ, gearSpec.loadItemId, units - added)
        }
        return "${units}× ${ItemRegistry.nameOf(gearSpec.loadItemId)}"
    }

    fun startRepairToolSlot(slotIndex: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (slotIndex !in 0 until 36) {
            sim.showToast("Move tool into pack first", 0xFFF59E0B)
            return false
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val slot = sim.slots[slotIndex]
        if (slot.isEmpty) return false

        val check = CddaToolRepairCatalog.checkRepair(
            slots = sim.slots,
            slotIndex = slotIndex,
            mechanicsLevel = sim.skills.getLevel(SkillId.MECHANICS),
            fabricationLevel = sim.skills.getLevel(SkillId.FABRICATION),
            cddaSpeed = sim.cddaSpeed,
        )
        when (check) {
            is ToolRepairCheck.Blocked -> {
                sim.showToast(check.reason, 0xFFF59E0B)
                sim.pushHudSnapshot()
                return false
            }
            is ToolRepairCheck.Ready -> {
                sim.refreshCddaMovementStats()
                sim.activeCraft = ActiveCraftState(
                    recipeId = "repair_tool_${check.spec.itemId}_$slotIndex",
                    station = CraftStation.INVENTORY,
                    ingredients = emptyList(),
                    elapsed = 0f,
                    duration = check.durationSeconds,
                    actionKind = TimedActionKind.REPAIR_TOOL,
                    labelOverride = check.actionLabel,
                    slotFrom = slotIndex,
                    actionCount = check.spec.itemId,
                )
                sim.audio.playHit(SoundKind.ORE)
                sim.showToast("${check.actionLabel} (+${check.expectedGain} cond · ${"%.1f".format(check.durationSeconds)}s)", 0xFF38BDF8)
                sim.pushHudSnapshot()
                return true
            }
        }
    }

    fun completeRepairToolSlot(active: ActiveCraftState) {
        val slotIdx = active.slotFrom
        if (slotIdx !in 0 until 36) {
            sim.pushHudSnapshot()
            return
        }
        val slot = sim.slots[slotIdx]
        if (slot.isEmpty || slot.itemId != active.actionCount) {
            sim.showToast("Tool repair cancelled — item moved", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val xp = CddaToolRepairCatalog.applyRepair(
            slots = sim.slots,
            slotIndex = slotIdx,
            mechanicsLevel = sim.skills.getLevel(SkillId.MECHANICS),
            fabricationLevel = sim.skills.getLevel(SkillId.FABRICATION),
            cddaSpeed = sim.cddaSpeed,
        )
        if (xp <= 0) {
            sim.showToast("Need repair tool or materials to finish repair", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val mechXp = (xp / 2).coerceAtLeast(4)
        val fabXp = (xp - mechXp).coerceAtLeast(4)
        sim.adjustSkillXp(SkillId.MECHANICS, mechXp, announce = false)
        sim.adjustSkillXp(SkillId.FABRICATION, fabXp, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.METALWORKING, 8, announce = false)
        sim.refreshCddaMovementStats()
        sim.audio.playPlace()
        val pair = CddaToolRepairCatalog.conditionPair(sim.slots[slotIdx])
        val condStr = if (pair != null) " (${pair.first}/${pair.second})" else ""
        sim.showToast("Repaired ${ItemRegistry.nameOf(slot.itemId)}$condStr", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun applyToolWearInSelectedSlot(ticks: Int = 1) {
        applyToolWearInSlot(sim.selectedHotbarIndex, ticks)
    }

    fun applyToolWearInSlot(slotIndex: Int, ticks: Int = 1) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || ticks <= 0) return
        if (slotIndex !in sim.slots.indices) return
        repeat(ticks) {
            val slot = sim.slots[slotIndex]
            if (slot.isEmpty) return
            if (CddaPrimitiveTools.isPrimitiveTool(slot.itemId)) {
                sim.consumePrimitiveToolUse(slotIndex)
                if (sim.slots[slotIndex].isEmpty) return
                return@repeat
            }
            if (slot.itemId == ItemId.WELDING_TORCH) {
                if (slot.durability > 0) {
                    val nextCharge = (slot.durability - 1).coerceAtLeast(0)
                    sim.slots[slotIndex] = slot.copy(durability = nextCharge)
                    if (nextCharge == 0) {
                        sim.showToast("Welding Torch battery depleted", 0xFFF59E0B)
                    }
                    sim.saveDirty = true
                }
                return@repeat
            }
            if (!CddaToolRepairCatalog.isRepairableToolOrWeapon(slot.itemId)) return
            val outcome = CddaToolRepairCatalog.applyWear(slot, sim.rng)
            val name = ItemRegistry.nameOf(slot.itemId)
            if (outcome.destroyed) {
                sim.slots[slotIndex] = InventorySlot()
                sim.audio.playBreak(SoundKind.ORE)
                sim.showToast("$name broke!", 0xFFEF4444)
                sim.refreshCddaMovementStats()
                sim.saveDirty = true
                return
            } else {
                sim.slots[slotIndex] = slot.copy(durability = outcome.nextDurability)
                if (outcome.nextDurability <= 12 && outcome.nextDurability % 4 == 0) {
                    sim.showToast("$name is worn down (${outcome.nextDurability} left)", 0xFFF59E0B)
                }
            }
            sim.saveDirty = true
        }
    }

    fun handleCraftBatch(recipeId: String, station: CraftStation, requestedCount: Int) {
        val count = requestedCount.coerceIn(1, 20)
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            repeat(count) { sim.progressionAndLootSystem.handleCraft(recipeId, station) }
            return
        }
        val entry = CddaRecipeCatalog.findEntryById(recipeId) ?: return
        val availableBooks = sim.progressionAndLootSystem.availableBookIds()
        if (!com.example.game.core.CddaBookCatalog.isRecipeUnlockedByBooks(recipeId, availableBooks)) {
            val req = com.example.game.core.CddaBookCatalog.requiredBooksForRecipe(recipeId)
            sim.showToast("Requires nearby reference: ${req.joinToString(" or ") { it.title }}", 0xFFF59E0B)
            return
        }
        val nearCampfire = entry.requiresHeat && sim.isNearCampfire()
        val requiredIngredients = entry.effectiveIngredients(nearCampfire)
        if (sim.activeCraft == null && !InventoryOps.canAfford(sim.slots, requiredIngredients)) {
            if (entry.requiresHeat && !nearCampfire && InventoryOps.canAfford(sim.slots, entry.recipe.ingredients)) {
                val fuelName = ItemRegistry.nameOf(entry.fuelItemId)
                sim.showToast("Need 1× $fuelName or stand beside a lit Campfire!", 0xFFF59E0B)
            } else {
                sim.showToast("Missing ingredients", 0xFFEF4444)
            }
            return
        }

        val queued = sim.cddaCraftQueue.enqueue(recipeId, station, count)
        if (queued <= 0) {
            sim.showToast("Craft queue is full (${com.example.game.core.CddaCraftQueueManager.MAX_ENTRIES} batches max)", 0xFFF59E0B)
            return
        }
        if (sim.activeCraft == null) {
            tryStartNextQueuedCraft()
        } else {
            val name = ItemRegistry.nameOf(entry.recipe.outputItemId)
            sim.showToast("Queued ${queued}× $name", 0xFF38BDF8)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun handleCancelCraftQueue() {
        if (sim.cddaCraftQueue.isEmpty()) return
        sim.cddaCraftQueue.clear()
        sim.audio.playHit(SoundKind.WOOD)
        sim.showToast("Craft queue cleared", 0xFF94A3B8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleAutoQueueSubCrafts(recipeId: String, station: CraftStation) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val availableBooks = sim.progressionAndLootSystem.availableBookIds()
        val entry = CddaRecipeCatalog.findEntryById(recipeId) ?: return
        val nearCampfire = entry.requiresHeat && sim.isNearCampfire()
        val plan = com.example.game.core.CddaCraftQueueManager.resolveSubCraftPlan(
            targetRecipeId = recipeId,
            slots = sim.slots,
            availableBookIds = availableBooks,
            nearCampfire = nearCampfire,
        )
        if (plan == null || plan.isEmpty()) {
            sim.showToast("No craftable missing sub-parts found", 0xFFF59E0B)
            return
        }
        var totalSubUnits = 0
        // Enqueue target last, then prepend dependencies in reverse so leaf parts craft first
        sim.cddaCraftQueue.enqueueFront(recipeId, station, 1)
        for (step in plan.asReversed()) {
            totalSubUnits += sim.cddaCraftQueue.enqueueFront(step.recipeId, step.station, step.units)
        }
        val outName = ItemRegistry.nameOf(entry.recipe.outputItemId)
        sim.showToast("Queued $totalSubUnits sub-part(s) before $outName", 0xFF38BDF8)
        if (sim.activeCraft == null) {
            tryStartNextQueuedCraft()
        } else {
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun handleToggleDragCorpse(corpseId: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (sim.cddaButchery.draggedCorpseId == corpseId) {
            sim.cddaButchery.stopDragging()
            sim.showToast("Dropped carcass", 0xFF94A3B8)
        } else {
            val corpse = sim.cddaButchery.findCorpseById(corpseId) ?: return
            if (corpse.onRackCoord != null || corpse.hungOnTree) {
                sim.showToast("Unhang carcass before dragging", 0xFFF59E0B)
                return
            }
            if (sim.cddaButchery.startDragging(corpseId)) {
                sim.showToast("Hauling ${corpse.kind.displayName} (slower movement)", 0xFF38BDF8)
            }
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleHangCorpseOnTree(corpseId: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val corpse = sim.cddaButchery.findCorpseById(corpseId) ?: return
        if (corpse.hungOnTree) {
            sim.cddaButchery.unhangFromTree(corpseId)
            sim.showToast("Lowered ${corpse.kind.displayName} from tree", 0xFF94A3B8)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }
        if (!hasAdjacentTreeLog(corpse.x, corpse.y, corpse.z)) {
            sim.showToast("Drag carcass beside a tree trunk first", 0xFFF59E0B)
            return
        }
        if (InventoryOps.countOf(sim.slots, ItemId.CORDAGE) <= 0) {
            sim.showToast("Need 1× Cordage to tie carcass to a tree!", 0xFFF59E0B)
            return
        }
        if (sim.cddaButchery.hangOnTree(corpseId)) {
            InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.CORDAGE, 1)))
            sim.audio.playPlace()
            sim.showToast("Hung ${corpse.kind.displayName} from tree (+30% yield bonus!)", 0xFF34D399)
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    private fun hasAdjacentTreeLog(cx: Float, cy: Float, cz: Float): Boolean {
        val bx = kotlin.math.floor(cx.toDouble()).toInt()
        val by = kotlin.math.floor(cy.toDouble()).toInt()
        val bz = kotlin.math.floor(cz.toDouble()).toInt()
        for (dx in -2..2) for (dy in 0..2) for (dz in -2..2) {
            val tx = bx + dx
            val ty = by + dy
            val tz = bz + dz
            if (!sim.world.inBounds(tx, ty, tz)) continue
            val b = sim.world.getBlock(tx, ty, tz)
            if (b == com.example.game.core.BlockId.OAK_LOG ||
                b == com.example.game.core.BlockId.BIRCH_LOG ||
                b == com.example.game.core.BlockId.SPRUCE_LOG ||
                b == com.example.game.core.BlockId.DARK_OAK_LOG ||
                b == com.example.game.core.BlockId.PALE_OAK_LOG
            ) return true
        }
        return false
    }

    fun tryStartNextQueuedCraft() {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (drainingCraftQueue) return
        drainingCraftQueue = true
        try {
            while (sim.activeCraft == null && !sim.cddaCraftQueue.isEmpty()) {
                val next = sim.cddaCraftQueue.popNextUnit() ?: break
                val (recipeId, station) = next
                val entry = CddaRecipeCatalog.findEntryById(recipeId) ?: continue
                val nearCampfire = entry.requiresHeat && sim.isNearCampfire()
                val reqIngredients = entry.effectiveIngredients(nearCampfire)
                if (!InventoryOps.canAfford(sim.slots, reqIngredients)) {
                    sim.cddaCraftQueue.clear()
                    val name = ItemRegistry.nameOf(entry.recipe.outputItemId)
                    sim.showToast("Batch stopped — missing ingredients for $name", 0xFFF59E0B)
                    sim.saveDirty = true
                    sim.pushHudSnapshot()
                    break
                }
                val started = sim.progressionAndLootSystem.handleCraft(recipeId, station, fromQueue = true)
                if (!started) {
                    sim.cddaCraftQueue.clear()
                    break
                }
            }
        } finally {
            drainingCraftQueue = false
        }
    }

    fun startFieldDressCorpse(corpseId: Int): Boolean =
        startAnimalButchery(corpseId = corpseId, fieldDressOnly = true)

    fun startButcherCorpse(corpseId: Int, onRack: Boolean = false): Boolean =
        startAnimalButchery(corpseId = corpseId, fieldDressOnly = false, expectRack = onRack)

    private fun startAnimalButchery(
        corpseId: Int,
        fieldDressOnly: Boolean,
        expectRack: Boolean = false,
    ): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val corpse = sim.cddaButchery.findCorpseById(corpseId) ?: run {
            sim.showToast("Carcass no longer nearby", 0xFFF59E0B)
            return false
        }
        if (expectRack && corpse.onRackCoord == null) {
            sim.showToast("Hang carcass on Butcher's Rack first", 0xFFF59E0B)
            return false
        }
        val dx = corpse.x - sim.playerX
        val dy = corpse.y - sim.playerY
        val dz = corpse.z - sim.playerZ
        if (dx * dx + dy * dy + dz * dz > 16f) {
            sim.showToast("Move closer to the ${corpse.kind.displayName} carcass", 0xFFF59E0B)
            return false
        }
        val tool = com.example.game.core.ButcheryResolver.detectBestTool(
            slots = sim.slots,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            groundDrops = sim.drops,
            hasBionicMultitool = sim.cddaBionics.computeModifiers().multitoolPassive,
        )
        if (tool == null) {
            sim.showToast("Need a Stone Knife, Combat Knife, or Scrap Axe to butcher!", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.ButcheryResolver.actionDurationSeconds(
            corpse = corpse,
            fieldDressOnly = fieldDressOnly,
            tool = tool,
            survivalLevel = sim.skills.getLevel(SkillId.SURVIVAL),
            cddaSpeed = sim.cddaSpeed,
        )
        val stageLabel = when {
            fieldDressOnly -> "Field Dressing"
            corpse.stage == com.example.game.core.ButcheryStage.SKINNED -> "Quartering"
            else -> if (corpse.kind.bodyType == com.example.game.core.BodyType.BIRD) "Plucking" else "Skinning"
        }
        sim.activeCraft = ActiveCraftState(
            recipeId = "butcher_${corpse.id}_${corpse.stage.code}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = if (fieldDressOnly) TimedActionKind.FIELD_DRESS_ANIMAL else TimedActionKind.BUTCHER_ANIMAL,
            labelOverride = "$stageLabel ${corpse.kind.displayName}",
            corpseId = corpse.id,
        )
        sim.audio.playHit(SoundKind.GRASS)
        sim.showToast("$stageLabel ${corpse.kind.displayName} with ${tool.label} (${"%.1f".format(duration)}s)", 0xFF38BDF8)
        sim.pushHudSnapshot()
        return true
    }

    fun completeAnimalButchery(active: ActiveCraftState, fieldDressOnly: Boolean) {
        val corpse = sim.cddaButchery.findCorpseById(active.corpseId) ?: run {
            sim.pushHudSnapshot()
            return
        }
        val tool = com.example.game.core.ButcheryResolver.detectBestTool(
            slots = sim.slots,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            groundDrops = sim.drops,
            hasBionicMultitool = sim.cddaBionics.computeModifiers().multitoolPassive,
        ) ?: com.example.game.core.ButcheryToolTier.STONE

        val outcome = com.example.game.core.ButcheryResolver.resolveStageStep(
            corpse = corpse,
            fieldDressOnly = fieldDressOnly,
            tool = tool,
            survivalLevel = sim.skills.getLevel(SkillId.SURVIVAL),
            foodHandlingLevel = sim.skills.getLevel(SkillId.FOOD_HANDLING),
            carvingProgress = sim.skills.getProficiencyProgress(ProficiencyId.CARVING).progress,
            rng = sim.rng,
        )
        if (outcome.consumedCarcass) {
            sim.cddaButchery.removeCorpse(corpse.id)
        }
        sim.zombieAndStealthSystem.emitNoise(corpse.x, corpse.y, corpse.z, outcome.noiseEmit)
        if (sim.zombieAndStealthSystem.scentCells.size >= ZombieAndStealthSystem.MAX_SCENT_CELLS) {
            sim.zombieAndStealthSystem.scentCells.removeAt(0)
        }
        sim.zombieAndStealthSystem.scentCells.add(
            com.example.game.core.ScentCell(corpse.x, corpse.z, outcome.scentEmit),
        )
        sim.cddaSurvival.addExertion(2.4f)
        sim.spawnBlockParticles(
            corpse.x,
            corpse.y + 0.35f,
            corpse.z,
            com.example.game.core.TileId.MAT_CRIMSON_LACQUER,
            8,
            0f,
        )
        sim.cddaBloodDecals.addDecal(corpse.x, corpse.y, corpse.z, intensity = if (fieldDressOnly) 0.78f else 1.0f, variant = corpse.id and 3)
        sim.cddaButchery.spawnBloodPool(corpse.x, corpse.y, corpse.z, strength = if (fieldDressOnly) 75f else 95f)

        val parts = ArrayList<String>(outcome.drops.size)
        for (d in outcome.drops) {
            val added = sim.addCddaItem(d.itemId, d.count)
            if (added < d.count) {
                sim.spawnLootDrop(corpse.x, corpse.y + 0.55f, corpse.z, d.itemId, d.count - added)
            }
            parts += "${d.count}× ${ItemRegistry.nameOf(d.itemId)}"
        }
        sim.adjustSkillXp(SkillId.SURVIVAL, outcome.survivalXp, announce = false)
        if (outcome.foodHandlingXp > 0) sim.adjustSkillXp(SkillId.FOOD_HANDLING, outcome.foodHandlingXp, announce = false)
        if (outcome.carvingXp > 0) sim.adjustProficiencyXp(ProficiencyId.CARVING, outcome.carvingXp, announce = false)
        if (outcome.leatherworkingXp > 0) sim.adjustProficiencyXp(ProficiencyId.LEATHERWORKING, outcome.leatherworkingXp, announce = false)
        applyToolWearForCuttingTool(tool)

        sim.refreshCddaMovementStats()
        sim.audio.playPickup()
        val dropMsg = if (parts.isEmpty()) "" else ": ${parts.joinToString(", ")}"
        sim.showToast("${outcome.message}$dropMsg", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleInteractButcherRack(x: Int, y: Int, z: Int, hangNearest: Boolean) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the Butcher's Rack")
            return
        }
        val key = com.example.game.core.ContainerCoord(x, y, z)
        sim.cddaButchery.registerRack(x, y, z)
        val rack = sim.cddaButchery.butcherRacks[key] ?: return
        val cid = rack.hangingCorpseId
        if (hangNearest && cid == null) {
            val hung = sim.cddaButchery.hangNearestOnRack(x, y, z, sim.playerX, sim.playerY, sim.playerZ)
            if (hung != null) {
                sim.audio.playPlace()
                sim.showToast("Hung ${hung.kind.displayName} carcass on Butcher's Rack (+30% yield)", 0xFF34D399)
                sim.saveDirty = true
            } else {
                sim.showToast("Bring a downed animal carcass closer to hang on the rack", 0xFFF59E0B)
            }
        } else if (!hangNearest && cid != null) {
            val unhung = sim.cddaButchery.unhangFromRack(x, y, z)
            if (unhung != null) {
                sim.audio.playPlace()
                sim.showToast("Lowered ${unhung.kind.displayName} carcass", 0xFF94A3B8)
                sim.saveDirty = true
            }
        } else if (cid != null) {
            val corpse = sim.cddaButchery.findCorpseById(cid)
            if (corpse != null) {
                startButcherCorpse(cid, onRack = true)
                return
            }
        }
        sim.pushHudSnapshot()
    }

    fun startDissectZombieCorpse(corpseId: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val corpse = sim.zombieAndStealthSystem.findCorpseById(corpseId) ?: run {
            sim.showToast("Zombie corpse not found", 0xFFF59E0B)
            return false
        }
        if (corpse.isDissected) {
            sim.showToast("${corpse.variant.label} has already been dissected", 0xFF94A3B8)
            return false
        }
        val dx = corpse.x - sim.playerX
        val dy = corpse.y - sim.playerY
        val dz = corpse.z - sim.playerZ
        if (dx * dx + dy * dy + dz * dz > 12.25f) {
            sim.showToast("Move closer to dissect ${corpse.variant.label}", 0xFFF59E0B)
            return false
        }
        val tool = com.example.game.core.ButcheryResolver.detectBestTool(
            slots = sim.slots,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            groundDrops = sim.drops,
            hasBionicMultitool = sim.cddaBionics.computeModifiers().multitoolPassive,
        )
        if (tool == null) {
            sim.showToast("Need Stone Knife, Combat Knife, or Scrap Axe to dissect!", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.ButcheryResolver.dissectDurationSeconds(
            variant = corpse.variant,
            tool = tool,
            healthCareLevel = sim.skills.getLevel(SkillId.HEALTH_CARE),
            cddaSpeed = sim.cddaSpeed,
        )
        sim.activeCraft = ActiveCraftState(
            recipeId = "dissect_zombie_${corpse.id}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.DISSECT_ZOMBIE,
            labelOverride = "Dissecting ${corpse.variant.label}",
            corpseId = corpse.id,
        )
        sim.audio.playHit(SoundKind.GRASS)
        sim.showToast("Dissecting ${corpse.variant.label} (${"%.1f".format(duration)}s)", 0xFF38BDF8)
        sim.pushHudSnapshot()
        return true
    }

    fun completeZombieDissect(active: ActiveCraftState) {
        val corpse = sim.zombieAndStealthSystem.findCorpseById(active.corpseId) ?: run {
            sim.pushHudSnapshot()
            return
        }
        if (corpse.isDissected) {
            sim.pushHudSnapshot()
            return
        }
        val tool = com.example.game.core.ButcheryResolver.detectBestTool(
            slots = sim.slots,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            groundDrops = sim.drops,
            hasBionicMultitool = sim.cddaBionics.computeModifiers().multitoolPassive,
        ) ?: com.example.game.core.ButcheryToolTier.STONE

        val outcome = com.example.game.core.ButcheryResolver.resolveZombieDissect(
            variant = corpse.variant,
            tool = tool,
            survivalLevel = sim.skills.getLevel(SkillId.SURVIVAL),
            healthCareLevel = sim.skills.getLevel(SkillId.HEALTH_CARE),
            rng = sim.rng,
        )
        corpse.isDissected = true
        corpse.isPulped = true
        corpse.reviveTimerSeconds = Float.POSITIVE_INFINITY
        sim.zombieAndStealthSystem.emitNoise(corpse.x, corpse.y, corpse.z, 26f)
        sim.cddaSurvival.addExertion(2.6f)
        sim.spawnBlockParticles(
            corpse.x,
            corpse.y + 0.25f,
            corpse.z,
            com.example.game.core.TileId.MAT_CRIMSON_LACQUER,
            8,
            0f,
        )
        sim.cddaBloodDecals.addDecal(corpse.x, corpse.y, corpse.z, intensity = 0.92f, variant = corpse.id and 3)

        val parts = ArrayList<String>(outcome.drops.size)
        for (d in outcome.drops) {
            val added = sim.addCddaItem(d.itemId, d.count)
            if (added < d.count) {
                sim.spawnLootDrop(corpse.x, corpse.y + 0.45f, corpse.z, d.itemId, d.count - added)
            }
            parts += "${d.count}× ${ItemRegistry.nameOf(d.itemId)}"
        }
        val wpProgress = sim.weakpoints.recordDissection(
            variant = corpse.variant,
            healthCareLevel = sim.skills.getLevel(SkillId.HEALTH_CARE),
        )
        val wpPct = kotlin.math.round(wpProgress * 100f).toInt()
        sim.adjustSkillXp(SkillId.SURVIVAL, outcome.survivalXp, announce = false)
        sim.adjustSkillXp(outcome.secondarySkill, outcome.secondaryXp, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.CARVING, outcome.carvingXp, announce = false)
        applyToolWearForCuttingTool(tool)

        sim.refreshCddaMovementStats()
        sim.audio.playPickup()
        sim.showToast("${outcome.message}: ${parts.joinToString(", ")} · Weakpoint $wpPct%", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun applyToolWearForCuttingTool(tool: com.example.game.core.ButcheryToolTier) {
        val targetId = when (tool) {
            com.example.game.core.ButcheryToolTier.KNIFE -> ItemId.COMBAT_KNIFE
            com.example.game.core.ButcheryToolTier.STONE -> ItemId.STONE_KNIFE
            com.example.game.core.ButcheryToolTier.AXE -> ItemId.SCRAP_AXE
            com.example.game.core.ButcheryToolTier.BIONIC -> return
        }
        val idx = (0 until 36).firstOrNull { sim.slots[it].itemId == targetId } ?: return
        if (CddaPrimitiveTools.isPrimitiveTool(targetId)) {
            sim.consumePrimitiveToolUse(idx)
        } else if (CddaToolRepairCatalog.isRepairableToolOrWeapon(targetId)) {
            val outcome = CddaToolRepairCatalog.applyWear(sim.slots[idx], sim.rng)
            sim.slots[idx] = if (outcome.destroyed) InventorySlot() else sim.slots[idx].copy(durability = outcome.nextDurability)
        }
    }

    fun buildButcheryPrompt(): com.example.game.core.ButcheryPromptState? {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return null
        val tool = com.example.game.core.ButcheryResolver.detectBestTool(
            slots = sim.slots,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            groundDrops = sim.drops,
            hasBionicMultitool = sim.cddaBionics.computeModifiers().multitoolPassive,
        )
        val missingHint = if (tool == null) "Requires Stone Knife, Combat Knife, or Scrap Axe" else null

        val hit = sim.targetHit
        if (hit != null && sim.world.inBounds(hit.x, hit.y, hit.z) &&
            sim.world.getBlock(hit.x, hit.y, hit.z) == com.example.game.core.BlockId.BUTCHER_RACK
        ) {
            sim.cddaButchery.registerRack(hit.x, hit.y, hit.z)
            val key = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
            val rack = sim.cddaButchery.butcherRacks[key]
            val hung = rack?.hangingCorpseId?.let { sim.cddaButchery.findCorpseById(it) }
            if (hung != null) {
                val (prim, sec) = stageActionLabels(hung)
                return com.example.game.core.ButcheryPromptState(
                    title = "Butcher's Rack · ${hung.kind.displayName}",
                    subtitle = "${hung.stage.label} · +30% full harvest bonus",
                    progressFraction = hung.stage.code / 3f,
                    animalCorpseId = hung.id,
                    rackCoord = key,
                    primaryLabel = prim,
                    primaryEnabled = tool != null,
                    secondaryLabel = sec,
                    secondaryEnabled = tool != null,
                    hangOrUnhangLabel = "Unhang Carcass",
                    hangOrUnhangEnabled = true,
                    isRackHanging = true,
                    missingToolHint = missingHint,
                )
            }
            val nearbyCarcass = sim.cddaButchery.findNearestGroundCorpse(sim.playerX, sim.playerY, sim.playerZ, maxDist = 4.5f)
            return com.example.game.core.ButcheryPromptState(
                title = "Butcher's Rack",
                subtitle = if (nearbyCarcass != null) {
                    "Hang nearby ${nearbyCarcass.kind.displayName} for +30% meat, hide & fat yield"
                } else {
                    "Empty — drag or kill game nearby to hang carcass (+30% yield)"
                },
                rackCoord = key,
                hangOrUnhangLabel = if (nearbyCarcass != null) "Hang ${nearbyCarcass.kind.displayName}" else "Hang Carcass",
                hangOrUnhangEnabled = nearbyCarcass != null,
                isRackHanging = false,
            )
        }

        val groundCorpse = sim.cddaButchery.findNearestGroundCorpse(sim.playerX, sim.playerY, sim.playerZ)
        if (groundCorpse != null) {
            val (prim, sec) = stageActionLabels(groundCorpse)
            val rotWarn = if (groundCorpse.isRotten) " (ROTTEN — reduced yield)" else ""
            val isDraggingThis = sim.cddaButchery.draggedCorpseId == groundCorpse.id
            val nearTree = hasAdjacentTreeLog(groundCorpse.x, groundCorpse.y, groundCorpse.z)
            val hasCordage = InventoryOps.countOf(sim.slots, ItemId.CORDAGE) > 0
            val suspendedTag = if (groundCorpse.hungOnTree) " · Hung (+30% yield)" else ""
            return com.example.game.core.ButcheryPromptState(
                title = "${groundCorpse.kind.displayName} Carcass",
                subtitle = "Stage: ${groundCorpse.stage.label}$rotWarn$suspendedTag${if (tool != null) " · ${tool.label}" else ""}",
                progressFraction = groundCorpse.stage.code / 3f,
                animalCorpseId = groundCorpse.id,
                primaryLabel = prim,
                primaryEnabled = tool != null,
                secondaryLabel = sec,
                secondaryEnabled = tool != null,
                dragOrDropLabel = if (groundCorpse.hungOnTree) null else if (isDraggingThis) "Drop Carcass" else "Drag Carcass",
                isDraggingThis = isDraggingThis,
                treeHangLabel = when {
                    groundCorpse.hungOnTree -> "Lower from Tree"
                    nearTree -> "Hang w/ Cordage"
                    else -> null
                },
                treeHangEnabled = groundCorpse.hungOnTree || (nearTree && hasCordage),
                missingToolHint = missingHint,
            )
        }

        val zCorpse = sim.zombieAndStealthSystem.corpses.firstOrNull { c ->
            !c.isDissected && run {
                val dx = c.x - sim.playerX
                val dy = c.y - sim.playerY
                val dz = c.z - sim.playerZ
                dx * dx + dy * dy + dz * dz <= 7.5f
            }
        }
        if (zCorpse != null) {
            val stateHint = if (zCorpse.isPulped) "Pulped · Ready to dissect" else "Downed — pulp or dissect for samples"
            return com.example.game.core.ButcheryPromptState(
                title = "${zCorpse.variant.label} Corpse",
                subtitle = stateHint,
                zombieCorpseId = zCorpse.id,
                primaryLabel = "Dissect Corpse",
                primaryEnabled = tool != null,
                secondaryLabel = if (!zCorpse.isPulped) "Pulp Corpse" else null,
                secondaryEnabled = !zCorpse.isPulped,
                missingToolHint = missingHint,
            )
        }
        return null
    }

    private fun stageActionLabels(corpse: com.example.game.core.AnimalCorpseState): Pair<String, String?> =
        when (corpse.stage) {
            com.example.game.core.ButcheryStage.INTACT -> "Field Dress" to if (corpse.kind.bodyType == com.example.game.core.BodyType.BIRD) "Pluck Direct" else "Skin Direct"
            com.example.game.core.ButcheryStage.FIELD_DRESSED -> (if (corpse.kind.bodyType == com.example.game.core.BodyType.BIRD) "Pluck Carcass" else "Skin Hide") to null
            com.example.game.core.ButcheryStage.SKINNED -> "Quarter Meat" to null
            com.example.game.core.ButcheryStage.QUARTERED -> "Harvest Remains" to null
        }

    fun scoopNaturalWater(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || !sim.inWaterNow) return false
        val outcome = com.example.game.core.CddaLiquidSystem.scoopNaturalWater(sim.slots, maxChargesToScoop = 2)
        if (outcome.succeeded) {
            val elapsed = com.example.game.core.CddaMovementAndTime.actionSeconds(
                com.example.game.core.CddaMovementAndTime.COST_COLLECT_WATER,
                sim.cddaSpeed,
            )
            sim.advanceCddaTime(elapsed)
            sim.adjustSkillXp(SkillId.SURVIVAL, 6, announce = false)
            sim.adjustProficiencyXp(ProficiencyId.FORAGING, 5, announce = false)
            sim.audio.playPickup()
            sim.showToast("${outcome.message} (+${"%.1f".format(elapsed)}s)", outcome.accentHex)
            sim.refreshCddaMovementStats()
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return true
        }
        sim.showToast(outcome.message, outcome.accentHex)
        sim.pushHudSnapshot()
        return false
    }

    fun decantFluid(fromSlot: Int, toSlot: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        val outcome = com.example.game.core.CddaLiquidSystem.decant(sim.slots, fromSlot, toSlot)
        if (outcome.succeeded) {
            val elapsed = com.example.game.core.CddaMovementAndTime.actionSeconds(25, sim.cddaSpeed)
            sim.advanceCddaTime(elapsed)
            sim.audio.playPickup()
            sim.refreshCddaMovementStats()
            sim.saveDirty = true
        } else {
            sim.audio.playHit(SoundKind.WOOD)
        }
        sim.showToast(outcome.message, outcome.accentHex)
        sim.pushHudSnapshot()
        return outcome.succeeded
    }

    fun drinkLiquidSlot(slotIndex: Int): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || slotIndex !in sim.slots.indices) return false
        val slot = sim.slots[slotIndex]
        val st = com.example.game.core.CddaLiquidSystem.inspectSlot(slot) ?: return false
        if (st.domain != com.example.game.core.FluidDomain.POTABLE_CLASS) {
            sim.showToast("Cannot drink ${st.fluid?.label ?: "fuel"}!", 0xFFEF4444)
            return false
        }
        if (st.isEmpty || st.fluid == null) {
            sim.showToast("${ItemRegistry.nameOf(slot.itemId)} is empty — refill at a stream or Rain Funnel.", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        val carryTemp = sim.weatherState.effectiveAirTempC(
            sim.zombieAndStealthSystem.isPlayerSheltered(),
            sim.playerY < 0f,
            nearHeatSource = sim.isNearCampfire(),
        )
        if (com.example.game.core.FoodSpoilageEngine.isFrozen(slot.itemId, carryTemp, nearHeat = sim.isNearCampfire())) {
            sim.showToast("${ItemRegistry.nameOf(slot.itemId)} is FROZEN! Warm it near a Campfire or Stove.", 0xFF38BDF8)
            sim.pushHudSnapshot()
            return false
        }
        if (st.isDiscreteBottle) {
            return sim.applyCddaHydrationItem(slot.itemId, consumeFromSlotIndex = slotIndex).applied
        }
        val proxyItemId = com.example.game.core.CddaLiquidSystem.discreteBottleItemFor(st.fluid) ?: return false
        val outcome = sim.cddaSurvival.applyHydration(
            itemId = proxyItemId,
            rng = sim.rng,
            stomachVulnerabilityMultiplier = sim.effectiveStats.stomachVulnerabilityMultiplier,
        )
        if (!outcome.applied) {
            sim.showToast(outcome.message, outcome.accentHex)
            sim.pushHudSnapshot()
            return false
        }
        val spec = com.example.game.core.CddaLiquidSystem.specFor(slot.itemId) ?: return false
        val nextCharges = (st.charges - 1).coerceAtLeast(0)
        sim.slots[slotIndex] = slot.copy(
            durability = com.example.game.core.CddaLiquidSystem.packDurability(spec, st.fluid, nextCharges),
        )
        when (st.fluid) {
            com.example.game.core.FluidKind.CLEAN_WATER -> {
                sim.burnTimer = 0f
            }
            com.example.game.core.FluidKind.HERBAL_TEA -> {
                sim.stamina = (sim.stamina + 25f).coerceAtMost(sim.maxStamina)
                val eval = com.example.game.core.FoodSpoilageEngine.evaluateConsumption(ItemId.HERBAL_TEA, com.example.game.core.FreshnessTier.STABLE)
                sim.cddaSurvival.recordMoraleEvent(eval.moraleId, eval.moraleLabel, eval.moraleBonus, eval.moraleDurationSec, eval.moraleCategory)
                sim.adjustSkillXp(SkillId.FOOD_HANDLING, 6, announce = false)
            }
            com.example.game.core.FluidKind.MURKY_WATER -> {
                sim.poisonTimer = maxOf(sim.poisonTimer, 4.5f)
                val eval = com.example.game.core.FoodSpoilageEngine.evaluateConsumption(ItemId.MURKY_WATER, com.example.game.core.FreshnessTier.STABLE)
                sim.cddaSurvival.recordMoraleEvent(eval.moraleId, eval.moraleLabel, eval.moraleBonus, eval.moraleDurationSec, eval.moraleCategory)
            }
            else -> Unit
        }
        if (outcome.survivalXp > 0) sim.adjustSkillXp(SkillId.SURVIVAL, outcome.survivalXp, announce = false)
        val drinkSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
            com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
            sim.cddaSpeed,
        )
        sim.advanceCddaTime(drinkSec)
        sim.refreshCddaMovementStats()
        sim.audio.playPickup()
        sim.showToast("${outcome.message} ($nextCharges/${st.maxCharges} left)", outcome.accentHex)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun handleInteractHeatStation(
        x: Int,
        y: Int,
        z: Int,
        recipeKind: com.example.game.core.HeatBoilRecipeKind,
        collect: Boolean,
    ) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.world.inBounds(x, y, z)) return
        val bid = sim.world.getBlock(x, y, z)
        if (bid != com.example.game.core.BlockId.CAMPFIRE && bid != com.example.game.core.BlockId.WOOD_STOVE) {
            sim.showToast("Requires a lit Campfire or Wood Stove", 0xFFF59E0B)
            return
        }
        if (collect) {
            val job = sim.cddaBoilStations.collectJob(x, y, z)
            if (job == null) {
                sim.showToast("Nothing ready to collect yet", 0xFFF59E0B)
                sim.pushHudSnapshot()
                return
            }
            when (job.recipeKind) {
                com.example.game.core.HeatBoilRecipeKind.BOIL_WATER -> {
                    val unplaced = com.example.game.core.CddaLiquidSystem.depositCleanWaterCharges(sim.slots, job.charges)
                    val stored = job.charges - unplaced
                    sim.adjustSkillXp(SkillId.FOOD_HANDLING, 8, announce = false)
                    sim.adjustSkillXp(SkillId.SURVIVAL, 6, announce = false)
                    sim.adjustProficiencyXp(ProficiencyId.FOOD_PREP, 6, announce = false)
                    sim.audio.playPickup()
                    val msg = if (unplaced == 0) {
                        "Collected $stored Clean Water charges"
                    } else {
                        "Collected $stored Clean Water ($unplaced spilled — pack full)"
                    }
                    sim.showToast(msg, 0xFF38BDF8)
                }
                com.example.game.core.HeatBoilRecipeKind.RENDER_TALLOW -> {
                    val added = addOrRefillLampOil(job.charges)
                    sim.adjustSkillXp(SkillId.APPLIED_SCIENCE, 10, announce = false)
                    sim.adjustProficiencyXp(ProficiencyId.FOOD_PREP, 6, announce = false)
                    sim.audio.playPickup()
                    if (added > 0) {
                        sim.showToast("Collected Lamp Oil (+$added charges)", 0xFFFBBF24)
                    } else {
                        sim.spawnLootDrop(sim.playerX, sim.playerY + 0.7f, sim.playerZ, ItemId.LAMP_OIL, 1)
                        sim.showToast("Lamp Oil bottle dropped at your feet (pack full)", 0xFFFBBF24)
                    }
                }
            }
            sim.refreshCddaMovementStats()
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }

        if (sim.cddaBoilStations.jobAt(x, y, z) != null) {
            sim.showToast("Heat station is already busy", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        when (recipeKind) {
            com.example.game.core.HeatBoilRecipeKind.BOIL_WATER -> {
                if (!com.example.game.core.CddaLiquidSystem.hasCookingPot(sim.slots)) {
                    sim.showToast("Carry a Cooking Pot to boil Murky Water!", 0xFFF59E0B)
                    sim.pushHudSnapshot()
                    return
                }
                val taken = com.example.game.core.CddaLiquidSystem.deductMurkyWaterCharges(sim.slots, maxCharges = 4)
                if (taken <= 0) {
                    sim.showToast("No Murky Water in pack to boil", 0xFFF59E0B)
                    sim.pushHudSnapshot()
                    return
                }
                sim.cddaBoilStations.startJob(x, y, z, com.example.game.core.HeatBoilRecipeKind.BOIL_WATER, taken)
                sim.audio.playPlace()
                sim.showToast("Boiling $taken Murky Water charges (${recipeKind.durationSeconds.toInt()}s)", 0xFF38BDF8)
            }
            com.example.game.core.HeatBoilRecipeKind.RENDER_TALLOW -> {
                val cost = listOf(RecipeIngredient(ItemId.FAT_TALLOW, 2))
                if (!InventoryOps.canAfford(sim.slots, cost)) {
                    sim.showToast("Need 2× Fat Tallow to render Lamp Oil", 0xFFF59E0B)
                    sim.pushHudSnapshot()
                    return
                }
                InventoryOps.deduct(sim.slots, cost)
                sim.cddaBoilStations.startJob(x, y, z, com.example.game.core.HeatBoilRecipeKind.RENDER_TALLOW, 4)
                sim.audio.playPlace()
                sim.showToast("Rendering 2× Fat Tallow -> Lamp Oil (${recipeKind.durationSeconds.toInt()}s)", 0xFFFBBF24)
            }
        }
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun addOrRefillLampOil(charges: Int): Int {
        var rem = charges
        val spec = com.example.game.core.CddaLiquidSystem.specFor(ItemId.LAMP_OIL) ?: return 0
        for (i in 0 until 36) {
            if (rem <= 0) break
            val s = sim.slots[i]
            if (s.itemId != ItemId.LAMP_OIL || s.count <= 0) continue
            val st = com.example.game.core.CddaLiquidSystem.inspectSlot(s) ?: continue
            if (!st.isEmpty && st.fluid != com.example.game.core.FluidKind.LAMP_OIL) continue
            if (st.room <= 0) continue
            val put = minOf(rem, st.room)
            sim.slots[i] = s.copy(
                durability = com.example.game.core.CddaLiquidSystem.packDurability(spec, com.example.game.core.FluidKind.LAMP_OIL, st.charges + put),
            )
            rem -= put
        }
        if (rem > 0) {
            val dur = com.example.game.core.CddaLiquidSystem.packDurability(spec, com.example.game.core.FluidKind.LAMP_OIL, rem.coerceAtMost(spec.maxCharges))
            val added = InventoryOps.addItem(sim.slots, ItemId.LAMP_OIL, 1, durability = dur)
            if (added > 0) rem -= rem.coerceAtMost(spec.maxCharges)
        }
        return charges - rem
    }

    fun buildHeatStationPrompt(): com.example.game.core.HeatBoilPromptState? {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return null
        val coord = findTargetOrNearbyHeatCoord() ?: return null
        val bid = sim.world.getBlock(coord.x, coord.y, coord.z)
        val blockName = com.example.game.core.BlockRegistry.get(bid).name
        val job = sim.cddaBoilStations.jobAt(coord.x, coord.y, coord.z)
        val murkyCount = com.example.game.core.CddaLiquidSystem.countMurkyWaterCharges(sim.slots)
        val tallowCount = InventoryOps.countOf(sim.slots, ItemId.FAT_TALLOW)
        val hasPot = com.example.game.core.CddaLiquidSystem.hasCookingPot(sim.slots)
        if (job != null) {
            val collectLabel = if (job.recipeKind == com.example.game.core.HeatBoilRecipeKind.BOIL_WATER) {
                "Take Clean Water (${job.charges})"
            } else {
                "Take Lamp Oil"
            }
            val pct = kotlin.math.round(job.progressFraction * 100f).toInt()
            val status = if (job.ready) {
                "${job.recipeKind.label} ready!"
            } else {
                "${job.recipeKind.label} • $pct%"
            }
            return com.example.game.core.HeatBoilPromptState(
                x = coord.x,
                y = coord.y,
                z = coord.z,
                blockName = blockName,
                statusText = status,
                progressFraction = job.progressFraction,
                canBoilWater = false,
                availableMurkyCharges = murkyCount,
                canRenderTallow = false,
                availableTallowCount = tallowCount,
                canCollectOutput = job.ready,
                collectLabel = collectLabel,
                activeRecipeKind = job.recipeKind,
            )
        }
        val canBoil = hasPot && murkyCount > 0
        val canRender = tallowCount >= 2
        if (!canBoil && !canRender && murkyCount == 0 && tallowCount == 0) {
            // Only show idle station card when directly looking at the Campfire/Wood Stove or carrying inputs
            val hit = sim.targetHit
            if (hit == null || hit.x != coord.x || hit.y != coord.y || hit.z != coord.z) return null
        }
        val status = when {
            murkyCount > 0 && !hasPot -> "Carry a Cooking Pot to boil $murkyCount Murky Water"
            canBoil || canRender -> "Lit heat source ready — boil water or render fat"
            else -> "Stand beside lit $blockName with Murky Water + Pot or 2× Tallow"
        }
        return com.example.game.core.HeatBoilPromptState(
            x = coord.x,
            y = coord.y,
            z = coord.z,
            blockName = blockName,
            statusText = status,
            progressFraction = 0f,
            canBoilWater = canBoil,
            availableMurkyCharges = murkyCount,
            canRenderTallow = canRender,
            availableTallowCount = tallowCount,
            canCollectOutput = false,
            collectLabel = "",
        )
    }

    private fun findTargetOrNearbyHeatCoord(): com.example.game.core.ContainerCoord? {
        val hit = sim.targetHit
        if (hit != null && sim.world.inBounds(hit.x, hit.y, hit.z)) {
            val bid = sim.world.getBlock(hit.x, hit.y, hit.z)
            if (bid == com.example.game.core.BlockId.CAMPFIRE || bid == com.example.game.core.BlockId.WOOD_STOVE) {
                return com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
            }
        }
        val px = kotlin.math.floor(sim.playerX).toInt()
        val py = kotlin.math.floor(sim.playerY).toInt()
        val pz = kotlin.math.floor(sim.playerZ).toInt()
        var best: com.example.game.core.ContainerCoord? = null
        var bestDist = 11f
        for (dy in -1..1) {
            for (dx in -2..2) {
                for (dz in -2..2) {
                    val bx = px + dx
                    val by = py + dy
                    val bz = pz + dz
                    if (!sim.world.inBounds(bx, by, bz)) continue
                    val bid = sim.world.getBlock(bx, by, bz)
                    if (bid == com.example.game.core.BlockId.CAMPFIRE || bid == com.example.game.core.BlockId.WOOD_STOVE) {
                        val d = (dx * dx + dy * dy + dz * dz).toFloat()
                        if (d < bestDist) {
                            bestDist = d
                            best = com.example.game.core.ContainerCoord(bx, by, bz)
                        }
                    }
                }
            }
        }
        return best
    }

    fun cleanBloodDecal(decalId: Int): Boolean {
        val target = sim.cddaBloodDecals.decals.firstOrNull { it.id == decalId }
            ?: sim.cddaBloodDecals.findNearestWithin(sim.playerX, sim.playerY, sim.playerZ, maxDist = 1.9f)
            ?: return false
        if (!sim.isBlockWithinCloseReach(target.x, target.y, target.z)) {
            sim.notifyTooFarToInteract()
            return false
        }
        val ragIdx = sim.slots.indexOfFirst { it.itemId == ItemId.CLOTH_RAG && it.count > 0 }
        val consumedRag = if (ragIdx >= 0) {
            val s = sim.slots[ragIdx]
            sim.slots[ragIdx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
            true
        } else {
            false
        }
        val removed = sim.cddaBloodDecals.removeById(target.id)
        if (!removed) return false
        sim.zombieAndStealthSystem.scentCells.removeAll {
            kotlin.math.abs(it.x - (target.x + 0.5f)) <= 0.8f &&
                kotlin.math.abs(it.z - (target.z + 0.5f)) <= 0.8f
        }
        sim.advanceCddaTime(if (consumedRag) 6f else 14f)
        sim.audio.playPickup()
        sim.showToast(if (consumedRag) "Wiped blood stain clean (used 1 Cloth Rag)" else "Scrubbed blood stain away", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun drawWaterFixture(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract()
            return false
        }
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        if (!com.example.game.core.BlockId.isWaterFixture(bid)) return false
        val outcome = sim.cddaWaterFixtures.drawWater(x, y, z, bid, sim.slots, maxPull = 2)
        if (outcome.succeeded) {
            if (bid == com.example.game.core.BlockId.RAIN_PUDDLE && outcome.depleted) {
                sim.world.setBlock(x, y, z, com.example.game.core.BlockId.AIR)
                sim.cddaWaterFixtures.removeAt(x, y, z)
            }
            val elapsed = com.example.game.core.CddaMovementAndTime.actionSeconds(
                com.example.game.core.CddaMovementAndTime.COST_COLLECT_WATER,
                sim.cddaSpeed,
            )
            sim.advanceCddaTime(elapsed)
            sim.adjustSkillXp(SkillId.SURVIVAL, 4, announce = false)
            sim.audio.playPickup()
            sim.showToast("${outcome.message} (+${"%.1f".format(elapsed)}s)", outcome.accentHex)
            sim.refreshCddaMovementStats()
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return true
        }
        sim.showToast(outcome.message, outcome.accentHex)
        sim.pushHudSnapshot()
        return false
    }

    fun siphonFuelFixture(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract()
            return false
        }
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        val outcome = sim.cddaFuelFixtures.siphonIntoInventory(x, y, z, bid, sim.slots, maxPull = 4)
        if (outcome.succeeded) {
            sim.advanceCddaTime(12f)
            sim.adjustSkillXp(SkillId.MECHANICS, 5, announce = false)
            sim.audio.playPickup()
            sim.showToast(outcome.message, outcome.accentHex)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return true
        }
        sim.showToast(outcome.message, outcome.accentHex)
        sim.pushHudSnapshot()
        return false
    }

    fun refuelFuelBarrel(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract()
            return false
        }
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        val outcome = sim.cddaFuelFixtures.refuelBarrelFromInventory(x, y, z, bid, sim.slots, maxPush = 4)
        if (outcome.succeeded) {
            sim.advanceCddaTime(10f)
            sim.audio.playPickup()
            sim.showToast(outcome.message, outcome.accentHex)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return true
        }
        sim.showToast(outcome.message, outcome.accentHex)
        sim.pushHudSnapshot()
        return false
    }

    fun siphonGeneratorFuel(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract()
            return false
        }
        if (!sim.cddaFuelFixtures.hasSiphonPump(sim.slots)) {
            sim.showToast("Need Siphon Pump to siphon generator fuel", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        val node = sim.cddaPowerGrid.nodeAt(x, y, z) ?: return false
        val availableCharges = (node.fuelPercent / 10f).toInt().coerceAtLeast(0)
        if (availableCharges <= 0) {
            sim.showToast("Generator fuel tank is too low to siphon", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        val targetPull = minOf(availableCharges, 3)
        val poured = sim.cddaFuelFixtures.depositFuelIntoSlots(sim.slots, com.example.game.core.FluidKind.GASOLINE, targetPull)
        if (poured <= 0) {
            sim.showToast("Need a Fuel Can with free space", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        sim.cddaPowerGrid.siphonGeneratorFuel(x, y, z, poured * 10f)
        sim.advanceCddaTime(10f)
        sim.audio.playPickup()
        sim.showToast("Siphoned ${poured}× Gasoline from generator", 0xFFF59E0B)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun gatherNearbyBrass(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        val available = sim.cddaFloorBrass.countCasingsWithin(sim.playerX, sim.playerY, sim.playerZ, maxDist = 2.0f)
        if (available.total <= 0) return false
        val gathered = sim.cddaFloorBrass.gatherCasingsWithin(sim.playerX, sim.playerY, sim.playerZ, maxDist = 2.0f, maxTake = 32)
        if (gathered.total <= 0) return false
        val addedBrass = if (gathered.brass > 0) sim.addCddaItem(ItemId.BRASS_CASING, gathered.brass) else 0
        val addedHulls = if (gathered.hulls > 0) sim.addCddaItem(ItemId.SHOTGUN_HULL, gathered.hulls) else 0
        val leftBrass = gathered.brass - addedBrass
        val leftHulls = gathered.hulls - addedHulls
        if (leftBrass > 0 || leftHulls > 0) {
            val fx = kotlin.math.floor(sim.playerX.toDouble()).toInt()
            val fy = kotlin.math.floor(sim.playerY.toDouble()).toInt()
            val fz = kotlin.math.floor(sim.playerZ.toDouble()).toInt()
            sim.cddaFloorBrass.ejectCasing(fx, fy, fz, brass = leftBrass, hulls = leftHulls)
        }
        if (addedBrass + addedHulls <= 0) {
            sim.showToast("Pack full — free a slot to gather casings", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return false
        }
        val parts = ArrayList<String>(2)
        if (addedBrass > 0) parts += "${addedBrass}× Brass"
        if (addedHulls > 0) parts += "${addedHulls}× Hull${if (addedHulls == 1) "" else "s"}"
        sim.advanceCddaTime(3f)
        sim.audio.playPickup()
        sim.showToast("Gathered ${parts.joinToString(" & ")}", 0xFFF2D680)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }
}
