package com.example.game.sim

import com.example.R
import com.example.game.core.BiomeRegistry
import com.example.game.core.BlockId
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
enum class TimedActionKind {
    CRAFT,
    PICK_LOCK,
    CRACK_SAFE,
    DISARM_TRAP,
    HACK_TERMINAL,
    SWITCH_HOTBAR,
    EQUIP_WEAR,
    UNEQUIP_REMOVE,
    SWAP_CHANGE,
    STOW_TO_PACK,
    DROP_ITEM,
    PULP_CORPSE,
    BUILD_FURNITURE,
    DECONSTRUCT_FURNITURE,
    DRAG_FURNITURE,
    READ_BOOK,
    CLEAR_JAM,
    CLEAN_FIREARM,
    REPAIR_GARMENT,
    REINFORCE_GARMENT,
    FIT_GARMENT,
    DISASSEMBLE_ITEM,
    REPAIR_TOOL,
    FIELD_DRESS_ANIMAL,
    BUTCHER_ANIMAL,
    DISSECT_ZOMBIE,
    CLIMB_FENCE,
    SORT_TO_ZONE,
    DIAGNOSE_ILLNESS,
}

data class ActiveCraftState(
    val recipeId: String,
    val station: CraftStation,
    val ingredients: List<RecipeIngredient>,
    var elapsed: Float,
    val duration: Float,
    val actionKind: TimedActionKind = TimedActionKind.CRAFT,
    val labelOverride: String? = null,
    val targetX: Int = 0,
    val targetY: Int = 0,
    val targetZ: Int = 0,
    val targetBlockId: Byte = BlockId.AIR,
    val lockPreview: com.example.game.core.LockActionPreview? = null,
    val terminalPreview: com.example.game.core.TerminalHackPreview? = null,
    val fenceClimbPreview: com.example.game.core.FenceClimbPreview? = null,
    val slotFrom: Int = -1,
    val slotTo: Int = -1,
    val actionCount: Int = -1,
    val corpseId: Int = -1,
    var nextImpactElapsed: Float = 0.60f,
    val blueprintId: String = "",
    val destX: Int = 0,
    val destY: Int = 0,
    val destZ: Int = 0,
    val facing: Int = 0,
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
            sim.refreshCddaMovementStats()
            sim.saveDirty = true
            sim.pushHudSnapshot()
        }
    }

    fun startLockAction(bx: Int, by: Int, bz: Int, blockId: Byte): Boolean {
        if (!sim.isBlockInteractable(bx, by, bz)) {
            sim.notifyTooFarToInteract("Move closer to interact")
            return false
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val hasKit = InventoryOps.countOf(sim.slots, ItemId.LOCKPICK_KIT) > 0
        val hasPick = InventoryOps.countOf(sim.slots, ItemId.IMPROVISED_LOCKPICK) > 0
        val hasMultitool = sim.cddaBionics.computeModifiers().multitoolPassive
        val preview = com.example.game.core.CddaLockSystem.previewAction(blockId, sim.skills, hasKit, hasPick, hasMultitool)
        val kind = when {
            blockId == BlockId.SECURITY_SAFE -> TimedActionKind.CRACK_SAFE
            BlockId.isCddaTrap(blockId) -> TimedActionKind.DISARM_TRAP
            else -> TimedActionKind.PICK_LOCK
        }
        val label = when (kind) {
            TimedActionKind.CRACK_SAFE -> "Cracking Safe (${preview.successPercent}%)"
            TimedActionKind.DISARM_TRAP -> "Disarming Trap (${preview.successPercent}%)"
            else -> "Picking Lock (${preview.successPercent}%)"
        }
        sim.refreshCddaMovementStats()
        val scaledDuration = com.example.game.core.CddaMovementAndTime.scaleDurationForSpeed(preview.durationSeconds, sim.cddaSpeed)
        val targetY = if (BlockId.isDoorBlock(blockId)) sim.redstoneAndUtilitySystem.doorBaseY(bx, by, bz) else by
        sim.activeCraft = ActiveCraftState(
            recipeId = "lock_${blockId.toInt() and 0xFF}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = scaledDuration,
            actionKind = kind,
            labelOverride = label,
            targetX = bx,
            targetY = targetY,
            targetZ = bz,
            targetBlockId = blockId,
            lockPreview = preview,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.ORE)
        val missNote = if (preview.missingProficiencies.isNotEmpty()) {
            " · missing ${preview.missingProficiencies.joinToString(", ") { it.label }}"
        } else ""
        sim.showToast("$label$missNote", com.example.game.core.SkillId.DEVICES.accentHex)
        sim.pushHudSnapshot()
        return true
    }

    fun startHackTerminal(bx: Int, by: Int, bz: Int): Boolean {
        if (!sim.isBlockInteractable(bx, by, bz)) {
            sim.notifyTooFarToInteract("Move closer to the terminal")
            return false
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val coord = com.example.game.core.ContainerCoord(bx, by, bz)
        val state = com.example.game.core.CddaTerminalSystem.stateAt(coord, sim.unlockedContainers, sim.terminalLockouts)
        if (state == com.example.game.core.TerminalState.HACKED) {
            sim.activeTerminalCoord = coord
            sim.activeTerminalShowLogs = false
            sim.audio.playLeverClick()
            sim.pushHudSnapshot()
            return true
        }
        if (state == com.example.game.core.TerminalState.LOCKED_OUT) {
            val rem = kotlin.math.ceil((sim.terminalLockouts[coord] ?: 0f).toDouble()).toInt().coerceAtLeast(1)
            sim.showToast("Terminal locked out (${rem}s remaining)", 0xFFF59E0B)
            return false
        }
        val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
        val preview = com.example.game.core.CddaTerminalSystem.previewHack(district, sim.skills)
        val label = "Hacking Terminal (${preview.successPercent}%)"
        sim.refreshCddaMovementStats()
        val scaledDuration = com.example.game.core.CddaMovementAndTime.scaleDurationForSpeed(preview.durationSeconds, sim.cddaSpeed)
        sim.activeCraft = ActiveCraftState(
            recipeId = "hack_terminal",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = scaledDuration,
            actionKind = TimedActionKind.HACK_TERMINAL,
            labelOverride = label,
            targetX = bx,
            targetY = by,
            targetZ = bz,
            targetBlockId = BlockId.COMPUTER_TERMINAL,
            terminalPreview = preview,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.ORE)
        val missNote = if (preview.missingProficiencies.isNotEmpty()) {
            " · missing ${preview.missingProficiencies.joinToString(", ") { it.label }}"
        } else ""
        sim.showToast("$label$missNote", com.example.game.core.SkillId.COMPUTERS.accentHex)
        sim.pushHudSnapshot()
        return true
    }

    /** Starts a timed CDDA corpse-pulping action; world and nearby zombies keep moving while pulping. */
    fun startPulpCorpse(corpse: com.example.game.core.ZombieCorpseState): Boolean {
        if (corpse.isPulped) return false
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            return sim.zombieAndStealthSystem.pulpCorpse(corpse)
        }
        if (!sim.isBlockWithinCloseReach(floor(corpse.x).toInt(), floor(corpse.y).toInt(), floor(corpse.z).toInt())) {
            sim.notifyTooFarToInteract("Move closer to pulp corpse")
            return false
        }
        if (sim.activeCraft != null) {
            if (sim.activeCraft?.actionKind == TimedActionKind.PULP_CORPSE && sim.activeCraft?.corpseId == corpse.id) {
                return true
            }
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        sim.refreshCddaMovementStats()
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val meleeLevel = sim.skills.getLevel(com.example.game.core.SkillId.MELEE)
        val duration = com.example.game.core.CddaTimedInventoryActions.pulpCorpseDuration(
            heldItemId = heldId,
            meleeLevel = meleeLevel,
            cddaSpeed = sim.cddaSpeed,
        )
        val label = "Pulping ${corpse.variant.label}"
        sim.activeCraft = ActiveCraftState(
            recipeId = "pulp_corpse_${corpse.id}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.PULP_CORPSE,
            labelOverride = label,
            targetX = floor(corpse.x).toInt(),
            targetY = floor(corpse.y).toInt(),
            targetZ = floor(corpse.z).toInt(),
            corpseId = corpse.id,
            nextImpactElapsed = 0.58f,
        )
        sim.swingProgress = 0.85f
        sim.audio.playHit(com.example.game.core.SoundKind.GRASS)
        sim.spawnBlockParticles(corpse.x, corpse.y + 0.22f, corpse.z, com.example.game.core.CddaTileId.RUBBLE, 4, 0f)
        sim.zombieAndStealthSystem.emitNoise(corpse.x, corpse.y, corpse.z, 26f)
        sim.showToast("$label (${com.example.game.core.CddaTimedInventoryActions.formatSecondsShort(duration)})", 0xFFF59E0B)
        sim.pushHudSnapshot()
        return true
    }

    /** Evaluates whether the fence at `(fx, fy, fz)` can be climbed in Cataclysm mode. */
    fun evaluateFenceClimbAt(fx: Int, fy: Int, fz: Int): com.example.game.core.FenceClimbPreview? {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return null
        val enc = sim.cddaEncumbrance
        val weightRatio = if (enc.weightCapacityGrams > 0) {
            enc.carriedWeightGrams.toFloat() / enc.weightCapacityGrams.toFloat()
        } else 0f
        val limbEncRatio = ((enc.torso.total + enc.legs.total) / 140f).coerceIn(0f, 1.5f)
        val encRatio = maxOf(weightRatio, limbEncRatio)
        val staminaRatio = (sim.stamina / sim.maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val limbs = listOf(
            sim.cddaSurvival.limb(com.example.game.core.LimbZone.LEFT_ARM),
            sim.cddaSurvival.limb(com.example.game.core.LimbZone.RIGHT_ARM),
            sim.cddaSurvival.limb(com.example.game.core.LimbZone.LEFT_LEG),
            sim.cddaSurvival.limb(com.example.game.core.LimbZone.RIGHT_LEG),
        )
        var limbMult = 1.0f
        for (l in limbs) {
            if (l.isBroken) limbMult -= 0.22f
            else if (l.ratio < 0.70f) limbMult -= (0.70f - l.ratio) * 0.25f
        }
        return com.example.game.core.CddaTraversalRules.evaluateFenceClimb(
            world = sim.world,
            isSolidForMovement = { x, y, z -> sim.isBlockSolidForMovement(x, y, z) },
            px = sim.playerX,
            py = sim.playerY,
            pz = sim.playerZ,
            fx = fx,
            fy = fy,
            fz = fz,
            skills = sim.skills,
            encumbranceRatio = encRatio,
            staminaRatio = staminaRatio,
            pain = sim.cddaSurvival.pain,
            limbMoveMult = limbMult.coerceIn(0.25f, 1.0f),
            hasParkourTrait = sim.characterBuild.hasTrait(com.example.game.core.CddaTraitId.PARKOUR_EXPERT),
            cddaSpeed = sim.cddaSpeed,
        )
    }

    /** Starts a live timed Cataclysm fence climb that advances world time and occupies both hands. */
    fun startClimbFence(fx: Int, fy: Int, fz: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.isGrippingLadder) {
            sim.showToast("Release ladder first", 0xFFF59E0B)
            return false
        }
        if (sim.activeCraft != null) {
            if (sim.activeCraft?.actionKind == TimedActionKind.CLIMB_FENCE) return true
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        sim.refreshCddaMovementStats()
        val preview = evaluateFenceClimbAt(fx, fy, fz)
        if (preview == null) {
            sim.showToast("Cannot climb fence here — landing obstructed or out of reach", 0xFFF59E0B)
            return false
        }
        // Cancel active weapon/tool/movement inputs so both hands commit to climbing
        sim.input.isMining = false
        sim.input.pointerMineActive = false
        sim.input.attackQueued = false
        sim.input.placeQueued = false
        sim.input.isPlacing = false
        sim.input.jumpQueued = false
        sim.input.jumpHeld = false
        sim.velX = 0f
        sim.velZ = 0f

        val label = "Climbing ${preview.fenceName} (${preview.successPercent}%)"
        sim.activeCraft = ActiveCraftState(
            recipeId = "climb_fence_${fx}_${fy}_$fz",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = preview.durationSeconds,
            actionKind = TimedActionKind.CLIMB_FENCE,
            labelOverride = label,
            targetX = fx,
            targetY = fy,
            targetZ = fz,
            targetBlockId = preview.fenceBlockId,
            fenceClimbPreview = preview,
            nextImpactElapsed = 0.75f,
            destX = preview.destX,
            destY = preview.destY,
            destZ = preview.destZ,
        )
        val soundKind = BlockRegistry.get(preview.fenceBlockId).sound
        sim.audio.playHit(soundKind)
        sim.zombieAndStealthSystem.emitNoise(fx + 0.5f, fy + 0.5f, fz + 0.5f, preview.noiseDb * 0.7f)
        sim.showToast("$label · Hands occupied", preview.risk.accentHex)
        sim.pushHudSnapshot()
        return true
    }

    /** Switches active hotbar slot; takes timed world-moving action in CDDA mode for any item not already held. */
    fun handleSelectHotbar(targetIndex: Int, immediate: Boolean = false) {
        val clamped = targetIndex.coerceIn(0, 8)
        if (!immediate && sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        if (immediate || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            sim.selectedHotbarIndex = clamped
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }
        val currentIdx = sim.selectedHotbarIndex
        val currentSlot = sim.slots[currentIdx]
        val targetSlot = sim.slots[clamped]
        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.CddaTimedInventoryActions.switchHotbarDuration(
            currentHotbarIndex = currentIdx,
            targetHotbarIndex = clamped,
            currentHeldSlot = currentSlot,
            targetSlot = targetSlot,
            cddaSpeed = sim.cddaSpeed,
        )
        if (duration <= 0f) {
            // Already held in hand (or empty-to-empty): instant, and cancel any pending switch if tapping current slot
            if (sim.activeCraft?.actionKind == TimedActionKind.SWITCH_HOTBAR) {
                sim.activeCraft = null
            }
            sim.selectedHotbarIndex = clamped
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }
        val existing = sim.activeCraft
        if (existing != null && existing.actionKind != TimedActionKind.SWITCH_HOTBAR) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return
        }
        if (existing != null && existing.actionKind == TimedActionKind.SWITCH_HOTBAR && existing.slotTo == clamped) {
            return
        }
        val label = com.example.game.core.CddaTimedInventoryActions.switchHotbarLabel(currentSlot, targetSlot)
        sim.activeCraft = ActiveCraftState(
            recipeId = "switch_hotbar_$clamped",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.SWITCH_HOTBAR,
            labelOverride = label,
            slotFrom = currentIdx,
            slotTo = clamped,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.pushHudSnapshot()
    }

    /** Puts the currently held hotbar item back into the backpack grid (9..35), taking stow time in CDDA mode. */
    fun handleStowHeldItem(immediate: Boolean = false) {
        if (!immediate && sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        val heldIdx = sim.selectedHotbarIndex
        val heldSlot = sim.slots[heldIdx]
        if (heldSlot.isEmpty) {
            sim.showToast("Nothing held in hand to stow", 0xFF94A3B8)
            return
        }
        val targetPackIdx = findPackDestinationFor(heldSlot)
        if (targetPackIdx < 0) {
            sim.showToast("Pack is full — drop an item first", 0xFFF59E0B)
            return
        }
        if (immediate || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            performStowHeldImmediate(heldIdx, targetPackIdx)
            return
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return
        }
        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.CddaTimedInventoryActions.stowToPackDuration(
            itemId = heldSlot.itemId,
            count = heldSlot.count,
            cddaSpeed = sim.cddaSpeed,
        )
        val itemName = ItemRegistry.nameOf(heldSlot.itemId)
        sim.activeCraft = ActiveCraftState(
            recipeId = "stow_held_$heldIdx",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.STOW_TO_PACK,
            labelOverride = "Stowing $itemName",
            slotFrom = heldIdx,
            slotTo = targetPackIdx,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.pushHudSnapshot()
    }

    private fun findPackDestinationFor(heldSlot: InventorySlot): Int {
        val maxStack = ItemRegistry.get(heldSlot.itemId)?.maxStack ?: 64
        if (heldSlot.enchant == ToolEnchant.NONE && heldSlot.durability == 0 && maxStack > 1) {
            for (i in 9..35) {
                val s = sim.slots[i]
                if (!s.isEmpty && s.itemId == heldSlot.itemId && s.enchant == ToolEnchant.NONE && s.durability == 0 && s.count < maxStack) {
                    return i
                }
            }
        }
        for (i in 9..35) {
            if (sim.slots[i].isEmpty) return i
        }
        return -1
    }

    private fun performStowHeldImmediate(heldIdx: Int, targetPackIdx: Int) {
        if (heldIdx !in 0..8 || targetPackIdx !in 9..35) {
            sim.pushHudSnapshot()
            return
        }
        val heldSlot = sim.slots[heldIdx]
        if (heldSlot.isEmpty) {
            sim.pushHudSnapshot()
            return
        }
        val actualTarget = if (sim.slots[targetPackIdx].isEmpty || sim.slots[targetPackIdx].itemId == heldSlot.itemId) {
            targetPackIdx
        } else {
            findPackDestinationFor(heldSlot)
        }
        if (actualTarget < 0) {
            sim.showToast("Pack is full — drop an item first", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val itemName = ItemRegistry.nameOf(heldSlot.itemId)
        com.example.game.core.CddaInventoryControls.safeSwapOrStack(sim.slots, heldIdx, actualTarget)
        sim.refreshCddaMovementStats()
        sim.audio.playPlace()
        sim.showToast("Stowed $itemName into pack", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Swaps or stacks two inventory/equipment slots, taking specific gear-change time in CDDA mode. */
    fun handleSwapSlots(from: Int, to: Int, immediate: Boolean = false) {
        if (!immediate && sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        if (from !in sim.slots.indices || to !in sim.slots.indices || from == to) return
        val src = sim.slots[from]
        val dst = sim.slots[to]
        if (src.isEmpty && dst.isEmpty) return

        // Pre-validate armor compatibility so invalid moves are rejected immediately without a timer
        val srcArmor = com.example.game.core.ArmorSlot.entries.find { it.slotIndex == from }
        val dstArmor = com.example.game.core.ArmorSlot.entries.find { it.slotIndex == to }
        if (dstArmor != null && !src.isEmpty && ItemRegistry.get(src.itemId)?.armorSlot != dstArmor) {
            sim.showToast("${ItemRegistry.nameOf(src.itemId)} doesn't fit on ${dstArmor.label}", 0xFFF59E0B)
            return
        }
        if (srcArmor != null && !dst.isEmpty && ItemRegistry.get(dst.itemId)?.armorSlot != srcArmor) {
            sim.showToast("${ItemRegistry.nameOf(dst.itemId)} doesn't fit on ${srcArmor.label}", 0xFFF59E0B)
            return
        }

        if (immediate || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            performSwapSlotsImmediate(from, to)
            return
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return
        }
        sim.refreshCddaMovementStats()
        val (duration, label) = com.example.game.core.CddaTimedInventoryActions.swapChangePlan(
            fromIndex = from,
            toIndex = to,
            fromSlot = src,
            toSlot = dst,
            selectedHotbarIndex = sim.selectedHotbarIndex,
            cddaSpeed = sim.cddaSpeed,
        )
        sim.activeCraft = ActiveCraftState(
            recipeId = "swap_${from}_$to",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.SWAP_CHANGE,
            labelOverride = label,
            slotFrom = from,
            slotTo = to,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.pushHudSnapshot()
    }

    private fun performSwapSlotsImmediate(from: Int, to: Int) {
        when (val res = com.example.game.core.CddaInventoryControls.safeSwapOrStack(sim.slots, from, to)) {
            is com.example.game.core.SlotSwapOutcome.Rejected -> {
                sim.showToast(res.reason, 0xFFF59E0B)
            }
            com.example.game.core.SlotSwapOutcome.Swapped,
            is com.example.game.core.SlotSwapOutcome.Stacked,
            -> {
                sim.refreshCddaMovementStats()
                sim.audio.playPlace()
                sim.saveDirty = true
                sim.pushHudSnapshot()
            }
            com.example.game.core.SlotSwapOutcome.NoOp -> sim.pushHudSnapshot()
        }
    }

    fun updateActiveCraft(dt: Float) {
        val active = sim.activeCraft ?: return
        val isWorldTargetAction = active.actionKind == TimedActionKind.PICK_LOCK ||
            active.actionKind == TimedActionKind.CRACK_SAFE ||
            active.actionKind == TimedActionKind.DISARM_TRAP ||
            active.actionKind == TimedActionKind.HACK_TERMINAL ||
            active.actionKind == TimedActionKind.BUILD_FURNITURE ||
            active.actionKind == TimedActionKind.DECONSTRUCT_FURNITURE ||
            active.actionKind == TimedActionKind.DRAG_FURNITURE ||
            active.actionKind == TimedActionKind.CLIMB_FENCE
        if (isWorldTargetAction) {
            val dx = sim.playerX - (active.targetX + 0.5f)
            val dy = sim.playerY - active.targetY
            val dz = sim.playerZ - (active.targetZ + 0.5f)
            if (dx * dx + dy * dy + dz * dz > 56f) {
                sim.activeCraft = null
                if (active.actionKind == TimedActionKind.BUILD_FURNITURE) {
                    refundIngredients(active.ingredients)
                    sim.showToast("Build cancelled — moved away (materials returned)", 0xFF94A3B8)
                } else {
                    sim.showToast("Action cancelled — moved too far away", 0xFF94A3B8)
                }
                sim.pushHudSnapshot()
                return
            }
        }
        if (active.actionKind == TimedActionKind.CLIMB_FENCE &&
            active.elapsed + dt.coerceAtLeast(0f) >= active.nextImpactElapsed &&
            active.elapsed < active.duration
        ) {
            active.nextImpactElapsed += 0.85f
            val soundKind = BlockRegistry.get(active.targetBlockId).sound
            sim.audio.playHit(soundKind)
            val noiseDb = active.fenceClimbPreview?.noiseDb ?: 18f
            sim.zombieAndStealthSystem.emitNoise(active.targetX + 0.5f, active.targetY + 0.5f, active.targetZ + 0.5f, noiseDb * 0.65f)
        }
        val isFurnitureTimedAction = active.actionKind == TimedActionKind.BUILD_FURNITURE ||
            active.actionKind == TimedActionKind.DECONSTRUCT_FURNITURE ||
            active.actionKind == TimedActionKind.DRAG_FURNITURE
        if (isFurnitureTimedAction && active.elapsed + dt.coerceAtLeast(0f) >= active.nextImpactElapsed && active.elapsed < active.duration) {
            active.nextImpactElapsed += 0.65f
            sim.swingProgress = 0.85f
            val soundKind = if (active.targetBlockId != BlockId.AIR) BlockRegistry.get(active.targetBlockId).sound else com.example.game.core.SoundKind.WOOD
            val tileId = if (active.targetBlockId != BlockId.AIR) BlockRegistry.get(active.targetBlockId).sideTile else com.example.game.core.TileId.OAK_PLANKS
            sim.audio.playHit(soundKind)
            sim.spawnBlockParticles(active.targetX + 0.5f, active.targetY + 0.55f, active.targetZ + 0.5f, tileId, 3, 0f)
            sim.zombieAndStealthSystem.emitNoise(active.targetX + 0.5f, active.targetY + 0.5f, active.targetZ + 0.5f, 22f)
        }
        if (active.actionKind == TimedActionKind.PULP_CORPSE) {
            val corpse = sim.zombieAndStealthSystem.findCorpseById(active.corpseId)
            if (corpse == null || corpse.isPulped) {
                sim.activeCraft = null
                sim.pushHudSnapshot()
                return
            }
            val dx = sim.playerX - corpse.x
            val dy = sim.playerY - corpse.y
            val dz = sim.playerZ - corpse.z
            if (dx * dx + dy * dy + dz * dz > 12.25f) {
                sim.activeCraft = null
                sim.showToast("Pulping cancelled — moved away from corpse", 0xFF94A3B8)
                sim.pushHudSnapshot()
                return
            }
            val stepDt = dt.coerceAtLeast(0f)
            active.elapsed += stepDt
            if (active.elapsed >= active.nextImpactElapsed && active.elapsed < active.duration) {
                active.nextImpactElapsed += 0.62f
                sim.swingProgress = 0.85f
                sim.audio.playHit(com.example.game.core.SoundKind.GRASS)
                sim.spawnBlockParticles(corpse.x, corpse.y + 0.22f, corpse.z, com.example.game.core.CddaTileId.RUBBLE, 4, 0f)
                sim.zombieAndStealthSystem.emitNoise(corpse.x, corpse.y, corpse.z, 26f)
            }
            if (active.elapsed >= active.duration) {
                sim.activeCraft = null
                sim.zombieAndStealthSystem.pulpCorpse(corpse, advanceClock = false)
            }
            return
        }
        if (active.actionKind == TimedActionKind.READ_BOOK) {
            val hostileClose = sim.zombieAndStealthSystem.zombies.any { z ->
                val dx = z.x - sim.playerX
                val dz = z.z - sim.playerZ
                dx * dx + dz * dz <= 20.25f
            }
            if (hostileClose) {
                sim.activeCraft = null
                sim.showToast("Reading interrupted — hostile nearby!", 0xFFEF4444)
                sim.pushHudSnapshot()
                return
            }
            if (computeAmbientReadLight() - sim.effectiveStats.readingLightOffset < com.example.game.core.CddaBookCatalog.MIN_READ_LIGHT) {
                sim.activeCraft = null
                sim.showToast("Too dark to keep reading!", 0xFFF59E0B)
                sim.pushHudSnapshot()
                return
            }
            if (!sim.farmingAndFireSystem.hasGasMaskEquipped() &&
                sim.farmingAndFireSystem.sampleSmokeDensityAt(sim.playerX, sim.playerY + 1.4f, sim.playerZ) >= 0.35f
            ) {
                sim.activeCraft = null
                sim.showToast("Choking smoke interrupts your reading!", 0xFFF59E0B)
                sim.pushHudSnapshot()
                return
            }
        }

        val stepDt = dt.coerceAtLeast(0f)
        active.elapsed += stepDt
        if (active.elapsed >= active.duration) {
            sim.activeCraft = null
            when (active.actionKind) {
                TimedActionKind.SWITCH_HOTBAR -> {
                    if (active.slotTo in 0..8) {
                        sim.selectedHotbarIndex = active.slotTo
                        sim.audio.playPlace()
                        sim.saveDirty = true
                    }
                    sim.pushHudSnapshot()
                    return
                }
                TimedActionKind.EQUIP_WEAR -> {
                    performEquipArmorImmediate(active.slotFrom)
                    return
                }
                TimedActionKind.UNEQUIP_REMOVE -> {
                    performUnequipSlotImmediate(active.slotFrom)
                    return
                }
                TimedActionKind.SWAP_CHANGE -> {
                    performSwapSlotsImmediate(active.slotFrom, active.slotTo)
                    return
                }
                TimedActionKind.STOW_TO_PACK -> {
                    performStowHeldImmediate(active.slotFrom, active.slotTo)
                    return
                }
                TimedActionKind.DROP_ITEM -> {
                    performDropSlotImmediate(active.slotFrom, active.actionCount)
                    return
                }
                TimedActionKind.HACK_TERMINAL -> {
                    completeHackTerminal(active)
                    return
                }
                TimedActionKind.PICK_LOCK,
                TimedActionKind.CRACK_SAFE,
                TimedActionKind.DISARM_TRAP,
                -> {
                    completeLockAction(active)
                    return
                }
                TimedActionKind.BUILD_FURNITURE -> {
                    sim.furnitureSystem.finishBuildGhost(active)
                    return
                }
                TimedActionKind.DECONSTRUCT_FURNITURE -> {
                    sim.furnitureSystem.finishDeconstructFurniture(active)
                    return
                }
                TimedActionKind.DRAG_FURNITURE -> {
                    sim.furnitureSystem.finishDragFurniture(active)
                    return
                }
                TimedActionKind.READ_BOOK -> {
                    completeReadBook(active)
                    return
                }
                TimedActionKind.CLEAR_JAM -> {
                    completeClearJam(active)
                    return
                }
                TimedActionKind.CLEAN_FIREARM -> {
                    completeCleanFirearm(active)
                    return
                }
                TimedActionKind.REPAIR_GARMENT -> {
                    completeRepairGarment(active)
                    return
                }
                TimedActionKind.REINFORCE_GARMENT -> {
                    completeReinforceGarment(active)
                    return
                }
                TimedActionKind.FIT_GARMENT -> {
                    completeFitGarment(active)
                    return
                }
                TimedActionKind.DISASSEMBLE_ITEM -> {
                    sim.tier5Handler.completeDisassembleSlot(active)
                    return
                }
                TimedActionKind.REPAIR_TOOL -> {
                    sim.tier5Handler.completeRepairToolSlot(active)
                    return
                }
                TimedActionKind.FIELD_DRESS_ANIMAL -> {
                    sim.tier5Handler.completeAnimalButchery(active, fieldDressOnly = true)
                    return
                }
                TimedActionKind.BUTCHER_ANIMAL -> {
                    sim.tier5Handler.completeAnimalButchery(active, fieldDressOnly = false)
                    return
                }
                TimedActionKind.DISSECT_ZOMBIE -> {
                    sim.tier5Handler.completeZombieDissect(active)
                    return
                }
                TimedActionKind.CLIMB_FENCE -> {
                    completeClimbFence(active)
                    return
                }
                TimedActionKind.SORT_TO_ZONE -> {
                    completeSortToZone()
                    return
                }
                TimedActionKind.DIAGNOSE_ILLNESS -> {
                    completeDiagnoseIllness()
                    return
                }
                TimedActionKind.PULP_CORPSE -> return
                TimedActionKind.CRAFT -> {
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
        }
    }

    private fun completeLockAction(active: ActiveCraftState) {
        val preview = active.lockPreview ?: run {
            sim.pushHudSnapshot()
            return
        }
        val bx = active.targetX
        val by = active.targetY
        val bz = active.targetZ
        val blockId = active.targetBlockId
        val outcome = com.example.game.core.CddaLockSystem.resolveAction(preview, sim.rng)
        val skillRes = sim.adjustSkillXp(preview.spec.skill, outcome.skillXpGain, announce = false)
        val masteredLabels = ArrayList<String>()
        for ((prof, xpGain) in outcome.profXpGains) {
            val pRes = sim.adjustProficiencyXp(prof, xpGain, announce = false)
            if (pRes.newlyMastered) masteredLabels += prof.label
        }
        val milestone = buildString {
            if (skillRes.leveledUp) append(" · Devices Lv.${skillRes.newLevel}!")
            if (masteredLabels.isNotEmpty()) append(" · Mastered ${masteredLabels.joinToString(", ")}!")
        }

        if (!outcome.succeeded) {
            if (outcome.brokeImprovisedPick) {
                InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.IMPROVISED_LOCKPICK, 1)))
            }
            if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp() else sim.audio.playHit(com.example.game.core.SoundKind.ORE)
            val pickNote = if (outcome.brokeImprovisedPick) " · lockpick snapped!" else ""
            val failWord = when (active.actionKind) {
                TimedActionKind.CRACK_SAFE -> "Safe dial jammed"
                TimedActionKind.DISARM_TRAP -> "Trap slipped free"
                else -> "Lock resisted"
            }
            sim.showToast("$failWord$pickNote (+${skillRes.delta} Devices XP)$milestone", 0xFFF59E0B)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }

        if (active.actionKind == TimedActionKind.DISARM_TRAP) {
            val trapKind = com.example.game.core.CddaTrapKind.fromBlockId(blockId)
            val trapName = trapKind?.label ?: BlockRegistry.get(blockId).name
            if (sim.world.inBounds(bx, by, bz) && BlockId.isCddaTrap(sim.world.getBlock(bx, by, bz))) {
                val rec = sim.cddaTraps.disarmTrap(bx, by, bz)
                sim.world.setBlock(bx, by, bz, BlockId.AIR)
                sim.blockStates.remove(GrowthNode.packCoord(bx, by, bz))
                sim.blockDamageSystem.clearDamage(bx, by, bz)
                when (blockId) {
                    BlockId.SPIKE_TRAP -> {
                        val furnDrops = com.example.game.core.CddaFurnitureCatalog.blueprintForBlock(BlockId.SPIKE_TRAP)?.deconstructDrops
                            ?: emptyList()
                        for (d in furnDrops) {
                            spawnLootDrop(bx + 0.5f, by + 0.7f, bz + 0.5f, d.itemId, d.count)
                        }
                    }
                    BlockId.SNARE_TRAP -> {
                        for (d in com.example.game.core.CddaLootTables.dismantleDropsFor(BlockId.SNARE_TRAP, sim.rng)) {
                            spawnLootDrop(bx + 0.5f, by + 0.7f, bz + 0.5f, d.itemId, d.count)
                        }
                    }
                    else -> {
                        val dropId = rec?.kind?.itemId ?: trapKind?.itemId ?: BlockRegistry.get(blockId).dropItemId
                        if (dropId > 0) {
                            spawnLootDrop(bx + 0.5f, by + 0.5f, bz + 0.5f, dropId, 1)
                        }
                    }
                }
                sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, BlockRegistry.get(blockId).sideTile, 8, 0f)
            }
            if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp() else sim.audio.playPickup()
            sim.showToast("Disarmed $trapName (+${skillRes.delta} Devices XP)$milestone", com.example.game.core.SkillId.DEVICES.accentHex)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }

        // Lock picked on a door! Clear DOOR_LOCKED_BIT in place without destroying the door.
        if (BlockId.isDoorBlock(blockId)) {
            sim.furnitureSystem.unlockDoor(bx, by, bz)
            if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp() else sim.audio.playLeverClick()
            sim.showToast(
                "Unlocked ${BlockRegistry.get(blockId).name} (+${skillRes.delta} Devices XP)$milestone",
                com.example.game.core.SkillId.DEVICES.accentHex,
            )
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }

        // Lock picked or safe cracked! Mark coordinate permanently unlocked and drop loot onto the ground.
        sim.unlockedContainers.add(com.example.game.core.ContainerCoord(bx, by, bz))
        if (sim.world.inBounds(bx, by, bz) && sim.world.getBlock(bx, by, bz) == blockId) {
            val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
            val special = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, bx, bz).special
            val drops = com.example.game.core.CddaLootTables.rollPoiLoot(blockId, district, special, sim.rng)
            sim.world.setBlock(bx, by, bz, BlockId.AIR)
            for (d in drops) {
                val enchant = if (com.example.game.core.CddaClothingAndArmor.isGarment(d.itemId) && sim.rng.nextFloat() < 0.65f) {
                    com.example.game.core.CddaClothingAndArmor.UNFITTED_BIT
                } else 0
                spawnLootDrop(bx + 0.5f, by + 0.8f, bz + 0.5f, d.itemId, d.count, enchant = enchant)
            }
            sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, BlockRegistry.get(blockId).sideTile, 12, 0f)
        }
        if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp() else sim.audio.playChest()
        val verb = if (active.actionKind == TimedActionKind.CRACK_SAFE) "Cracked Safe" else "Unlocked ${BlockRegistry.get(blockId).name}"
        sim.showToast("$verb (+${skillRes.delta} Devices XP)$milestone", com.example.game.core.SkillId.DEVICES.accentHex)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun completeHackTerminal(active: ActiveCraftState) {
        val preview = active.terminalPreview ?: run {
            sim.pushHudSnapshot()
            return
        }
        val bx = active.targetX
        val by = active.targetY
        val bz = active.targetZ
        val coord = com.example.game.core.ContainerCoord(bx, by, bz)
        val outcome = com.example.game.core.CddaTerminalSystem.resolveHack(preview, sim.rng)
        val skillRes = sim.adjustSkillXp(com.example.game.core.SkillId.COMPUTERS, outcome.skillXpGain, announce = false)
        val masteredLabels = ArrayList<String>()
        for ((prof, xpGain) in outcome.profXpGains) {
            val pRes = sim.adjustProficiencyXp(prof, xpGain, announce = false)
            if (pRes.newlyMastered) masteredLabels += prof.label
        }
        val milestone = buildString {
            if (skillRes.leveledUp) append(" · Computers Lv.${skillRes.newLevel}!")
            if (masteredLabels.isNotEmpty()) append(" · Mastered ${masteredLabels.joinToString(", ")}!")
        }

        if (!outcome.succeeded) {
            sim.terminalLockouts[coord] = outcome.lockoutSeconds
            if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp() else sim.audio.playHit(com.example.game.core.SoundKind.ORE)
            val lockSec = outcome.lockoutSeconds.toInt()
            sim.showToast("Access denied — locked out ${lockSec}s (+${skillRes.delta} Computers XP)$milestone", 0xFFF59E0B)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }

        sim.unlockedContainers.add(coord)
        sim.terminalLockouts.remove(coord)
        sim.activeTerminalCoord = coord
        sim.activeTerminalShowLogs = false
        val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
        val special = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, bx, bz).special
        val drops = com.example.game.core.CddaLootTables.rollPoiLoot(BlockId.COMPUTER_TERMINAL, district, special, sim.rng)
        for (d in drops) {
            val enchant = if (com.example.game.core.CddaClothingAndArmor.isGarment(d.itemId) && sim.rng.nextFloat() < 0.65f) {
                com.example.game.core.CddaClothingAndArmor.UNFITTED_BIT
            } else 0
            spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, d.itemId, d.count, enchant = enchant)
        }
        sim.spawnBlockParticles(bx + 0.5f, by + 0.65f, bz + 0.5f, com.example.game.core.CddaTileId.COMPUTER_TERMINAL, 14, 0.7f)
        if (skillRes.leveledUp || masteredLabels.isNotEmpty()) sim.audio.playLevelUp() else sim.audio.playChest()
        sim.showToast("Terminal breached! Console unlocked (+${skillRes.delta} Computers XP)$milestone", com.example.game.core.SkillId.COMPUTERS.accentHex)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun completeClimbFence(active: ActiveCraftState) {
        val preview = active.fenceClimbPreview ?: run {
            sim.pushHudSnapshot()
            return
        }
        val fx = preview.fenceX
        val fy = preview.fenceY
        val fz = preview.fenceZ
        if (!sim.world.inBounds(fx, fy, fz) || !com.example.game.core.CddaTraversalRules.isClimbableFence(sim.world.getBlock(fx, fy, fz))) {
            sim.showToast("Fence was destroyed mid-climb", 0xFF94A3B8)
            sim.pushHudSnapshot()
            return
        }
        val destX = preview.destX
        val destY = preview.destY
        val destZ = preview.destZ
        val destBlocked = !sim.world.inBounds(destX, destY, destZ) ||
            !sim.world.inBounds(destX, destY + 1, destZ) ||
            sim.isBlockSolidForMovement(destX, destY, destZ) ||
            sim.isBlockSolidForMovement(destX, destY + 1, destZ)
        if (destBlocked) {
            sim.showToast("Landing blocked on far side of ${preview.fenceName}", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val nearX = floor(sim.playerX).toInt()
        val nearY = floor(sim.playerY + 0.05f).toInt()
        val nearZ = floor(sim.playerZ).toInt()
        val nearDropBlocks = com.example.game.core.CddaTraversalRules.dropBlocksBelow(
            world = sim.world,
            isSolidForMovement = { x, y, z -> sim.isBlockSolidForMovement(x, y, z) },
            x = nearX,
            startY = nearY,
            z = nearZ,
        )
        val outcome = com.example.game.core.CddaTraversalRules.resolveFenceClimb(preview, nearDropBlocks, sim.rng)
        sim.stamina = (sim.stamina - outcome.staminaSpent).coerceAtLeast(0f)
        sim.cddaSurvival.addExertion(if (outcome.succeeded) 0.14f else 0.22f)
        sim.zombieAndStealthSystem.emitNoise(fx + 0.5f, fy + 0.5f, fz + 0.5f, outcome.noiseDb)
        val athRes = sim.adjustSkillXp(com.example.game.core.SkillId.ATHLETICS, outcome.athleticsXp, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.PARKOUR_EXPERT, outcome.parkourXp, announce = false)
        val milestone = if (athRes.leveledUp) " · Athletics Lv.${athRes.newLevel}!" else ""

        if (outcome.succeeded) {
            sim.playerX = destX + 0.5f
            sim.playerY = destY.toFloat()
            sim.playerZ = destZ + 0.5f
            sim.velX = 0f
            sim.velY = 0f
            sim.velZ = 0f
            sim.onGround = true
            sim.audio.playPlace()
            sim.showToast("${outcome.summary}$milestone", outcome.accentHex)
        } else {
            // Stay on near side; only severe slips or long falls inflict HP/limb damage
            if (outcome.limbDamage > 0f) {
                val limbPool = if (outcome.longFall) {
                    listOf(com.example.game.core.LimbZone.LEFT_LEG, com.example.game.core.LimbZone.RIGHT_LEG)
                } else {
                    listOf(
                        com.example.game.core.LimbZone.LEFT_ARM,
                        com.example.game.core.LimbZone.RIGHT_ARM,
                        com.example.game.core.LimbZone.LEFT_LEG,
                        com.example.game.core.LimbZone.RIGHT_LEG,
                    )
                }
                val hitLimb = limbPool[sim.rng.nextInt(limbPool.size)]
                sim.cddaSurvival.applyLimbDamage(
                    rawDamage = outcome.limbDamage * 3.0f,
                    rng = sim.rng,
                    forcedLimb = hitLimb,
                    bleedChance = outcome.bleedChance,
                    heavyBleedChance = 0f,
                    deepBiteChance = 0f,
                    bluntFractureBonus = if (outcome.longFall) 1.25f else 0.5f,
                )
                sim.syncScalarHealthFromLimbs()
                sim.hitFlashAlpha = 0.45f
                sim.audio.playHurt()
            } else {
                sim.audio.playHit(BlockRegistry.get(preview.fenceBlockId).sound)
            }
            sim.showToast("${outcome.summary}$milestone", outcome.accentHex)
        }
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleCancelCraft() {
        val active = sim.activeCraft ?: return
        sim.activeCraft = null
        if (active.actionKind == TimedActionKind.CRAFT) {
            sim.cddaCraftQueue.clear()
            refundIngredients(active.ingredients)
            sim.showToast("Craft cancelled — ingredients returned", 0xFF94A3B8)
        } else if (active.actionKind == TimedActionKind.BUILD_FURNITURE) {
            refundIngredients(active.ingredients)
            sim.showToast("Build cancelled — materials returned (blueprint kept)", 0xFF94A3B8)
        } else {
            sim.showToast("Action cancelled", 0xFF94A3B8)
        }
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handlePauseActiveCraft() {
        val active = sim.activeCraft ?: return
        if (active.actionKind != TimedActionKind.CRAFT || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            handleCancelCraft()
            return
        }
        sim.cddaCraftQueue.pausedCraft = com.example.game.core.PausedCraftState(
            recipeId = active.recipeId,
            station = active.station,
            elapsedSeconds = active.elapsed.coerceIn(0f, (active.duration - 0.05f).coerceAtLeast(0f)),
            totalSeconds = active.duration.coerceAtLeast(0.5f),
            ingredientsCommitted = true,
        )
        sim.activeCraft = null
        val outName = com.example.game.core.CddaRecipeCatalog.findById(active.recipeId)
            ?.let { ItemRegistry.nameOf(it.outputItemId) } ?: "item"
        sim.showToast("Paused $outName (${(sim.cddaCraftQueue.pausedCraft!!.progressFraction * 100f).toInt()}%)", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleResumePausedCraft() {
        val paused = sim.cddaCraftQueue.pausedCraft ?: return
        if (sim.activeCraft != null) {
            sim.showToast("Finish or pause current action first", 0xFFF59E0B)
            return
        }
        val entry = com.example.game.core.CddaRecipeCatalog.findEntryById(paused.recipeId)
        if (entry == null) {
            sim.cddaCraftQueue.pausedCraft = null
            sim.pushHudSnapshot()
            return
        }
        val ingredientsToPay = if (paused.ingredientsCommitted) emptyList() else entry.effectiveIngredients(entry.requiresHeat && sim.isNearCampfire())
        if (ingredientsToPay.isNotEmpty() && !InventoryOps.deduct(sim.slots, ingredientsToPay)) {
            sim.showToast("Missing ingredients to resume", 0xFFEF4444)
            return
        }
        sim.cddaCraftQueue.pausedCraft = null
        sim.activeCraft = ActiveCraftState(
            recipeId = paused.recipeId,
            station = paused.station,
            ingredients = if (paused.ingredientsCommitted) entry.recipe.ingredients else ingredientsToPay,
            elapsed = paused.elapsedSeconds.coerceIn(0f, (paused.totalSeconds - 0.05f).coerceAtLeast(0f)),
            duration = paused.totalSeconds.coerceAtLeast(0.5f),
        )
        val outName = ItemRegistry.nameOf(entry.recipe.outputItemId)
        sim.showToast("Resumed crafting $outName", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleDiscardPausedCraft() {
        val paused = sim.cddaCraftQueue.pausedCraft ?: return
        sim.cddaCraftQueue.pausedCraft = null
        if (paused.ingredientsCommitted) {
            com.example.game.core.CddaRecipeCatalog.findEntryById(paused.recipeId)?.let { entry ->
                refundIngredients(entry.recipe.ingredients)
            }
            sim.showToast("Discarded paused craft — ingredients returned", 0xFF94A3B8)
        } else {
            sim.showToast("Discarded paused craft", 0xFF94A3B8)
        }
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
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

    fun handleCraft(
        recipeId: String,
        station: CraftStation = CraftStation.WORKBENCH,
        fromQueue: Boolean = false,
    ): Boolean {
        val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val cddaEntry = if (isCdda) com.example.game.core.CddaRecipeCatalog.findEntryById(recipeId) else null
        val recipe = if (isCdda) {
            cddaEntry?.recipe
        } else {
            ProgressionRegistry.recipes.find { it.id == recipeId }
        } ?: return false
        val baseOutName = ItemRegistry.nameOf(recipe.outputItemId)
        if (!isCdda && station == CraftStation.INVENTORY && recipe.requiredStation == CraftStation.WORKBENCH) {
            sim.showToast(R.string.toast_need_workbench, 0xFFF59E0B, baseOutName, fallback = "Use a placed Workbench to craft $baseOutName!")
            return false
        }
        if (isCdda) {
            val isEmergencyMedical = cddaEntry?.tab == com.example.game.core.CddaCraftTab.MEDICAL
            if (!isEmergencyMedical && (sim.cddaSurvival.blocksCraftAndRead || sim.mentalState.blocksCraftAndRead)) {
                val thr = if (sim.mentalState.blocksCraftAndRead) sim.mentalState.threshold else sim.cddaSurvival.moraleThreshold
                sim.showToast("Too ${thr.label.lowercase()} to craft! Raise morale first (emergency meds exempted).", 0xFFEF4444)
                return false
            }
            val availableBooks = availableBookIds()
            if (!com.example.game.core.CddaBookCatalog.isRecipeUnlockedByBooks(recipeId, availableBooks)) {
                val req = com.example.game.core.CddaBookCatalog.requiredBooksForRecipe(recipeId)
                val titles = req.joinToString(" or ") { it.title }
                sim.showToast("Requires nearby reference: $titles", 0xFFF59E0B)
                return false
            }
            val craftLight = sim.computeAmbientLightReading()
            val taskKind = cddaEntry?.let { com.example.game.core.CddaAmbientLight.taskKindForRecipe(it) }
                ?: com.example.game.core.LightTaskKind.BASIC
            if (taskKind == com.example.game.core.LightTaskKind.COMPLEX && craftLight.blocksComplexTasks) {
                sim.showToast(craftLight.blockedReason("craft $baseOutName"), 0xFFEF4444)
                return false
            }
        }
        if (isCdda && sim.activeCraft != null) {
            val curLabel = sim.activeCraft!!.labelOverride
                ?: com.example.game.core.CddaRecipeCatalog.findById(sim.activeCraft!!.recipeId)
                    ?.let { "Crafting ${ItemRegistry.nameOf(it.outputItemId)}" }
                ?: "action"
            sim.showToast("Busy: $curLabel — wait or cancel", 0xFFF59E0B)
            return false
        }
        val nearCampfire = isCdda && cddaEntry?.requiresHeat == true && sim.isNearCampfire()
        val requiredIngredients = if (cddaEntry != null) {
            cddaEntry.effectiveIngredients(nearCampfire)
        } else {
            recipe.ingredients
        }
        if (!InventoryOps.deduct(sim.slots, requiredIngredients)) {
            if (cddaEntry?.requiresHeat == true && !nearCampfire &&
                InventoryOps.canAfford(sim.slots, recipe.ingredients)
            ) {
                val fuelName = ItemRegistry.nameOf(cddaEntry.fuelItemId)
                sim.showToast("Need 1× $fuelName or stand beside a lit Campfire!", 0xFFF59E0B)
            } else {
                sim.showToast(R.string.toast_missing_ingredients, 0xFFEF4444, fallback = "Missing ingredients")
            }
            return false
        }
        val recipeSpec = cddaEntry?.skillSpec
        val stationBonuses = if (isCdda) sim.furnitureSystem.computeStationBonuses() else com.example.game.core.FurnitureStationBonuses()
        if (recipeSpec != null) {
            val skillLvl = sim.skills.getLevel(recipeSpec.skill)
            val successBonus = stationBonuses.craftSuccessBonus(cddaEntry.tab, recipeSpec.skill, skillLvl) + sim.effectiveStats.craftSuccessBonus
            val preview = SkillActionResolver.preview(recipeSpec, sim.skills, successBonus = successBonus)
            if (preview.delaySeconds > 0f) {
                sim.refreshCddaMovementStats()
                val multitoolMult = if (sim.cddaBionics.computeModifiers().multitoolPassive) 0.90f else 1.0f
                val speedMult = stationBonuses.craftDurationMultiplier(cddaEntry.tab, recipeSpec.skill) * multitoolMult
                val craftLightNow = sim.computeAmbientLightReading()
                val lightMult = craftLightNow.durationMultiplier(com.example.game.core.CddaAmbientLight.taskKindForRecipe(cddaEntry))
                val batchUnits = (sim.cddaCraftQueue.pendingBatchUnitsFor(recipe.id) + if (fromQueue) 1 else 0).coerceAtLeast(1)
                val batchMult = com.example.game.core.CddaCraftQueueManager.batchDurationMultiplier(batchUnits)
                val rawDelay = (if (nearCampfire) preview.delaySeconds * 0.75f else preview.delaySeconds) * speedMult * lightMult * batchMult
                val scaledDelay = com.example.game.core.CddaMovementAndTime.scaleDurationForSpeed(rawDelay, sim.cddaSpeed)
                sim.activeCraft = ActiveCraftState(
                    recipeId = recipe.id,
                    station = station,
                    ingredients = requiredIngredients,
                    elapsed = 0f,
                    duration = scaledDelay,
                )
                sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                val missLabel = preview.missingProficiencies.joinToString(", ") { it.label }
                val fireTag = if (nearCampfire) " · Stove/Campfire bonus" else ""
                val stationTag = stationBonuses.stationBonusTag(cddaEntry.tab, recipeSpec.skill, skillLvl)
                val toolTag = if (multitoolMult < 0.99f) " · Multitool" else ""
                val batchTag = if (batchMult < 0.99f) " · Batch -${((1f - batchMult) * 100f).toInt()}%" else ""
                sim.showToast("Crafting $baseOutName (${"%.1f".format(scaledDelay)}s$fireTag$stationTag$toolTag$batchTag · missing $missLabel)", 0xFFF59E0B)
                sim.pushHudSnapshot()
                return true
            }
        }
        completeCraft(
            recipe = recipe,
            isCdda = isCdda,
            recipeSpec = recipeSpec,
            consumedIngredients = requiredIngredients,
            successBonus = if (cddaEntry != null && recipeSpec != null) {
                stationBonuses.craftSuccessBonus(cddaEntry.tab, recipeSpec.skill, sim.skills.getLevel(recipeSpec.skill)) + sim.effectiveStats.craftSuccessBonus
            } else 0f,
            allowQueueAdvance = !fromQueue,
        )
        return true
    }

    private fun completeCraft(
        recipe: com.example.game.core.CraftRecipe,
        isCdda: Boolean,
        recipeSpec: SkillActionSpec?,
        consumedIngredients: List<RecipeIngredient>,
        successBonus: Float = 0f,
        allowQueueAdvance: Boolean = true,
    ) {
        if (recipeSpec != null) {
            val outcome = SkillActionResolver.resolveCraft(recipeSpec, sim.skills, consumedIngredients, sim.rng, successBonus = successBonus)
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
                if (isCdda && allowQueueAdvance) sim.tier5Handler.tryStartNextQueuedCraft()
                return
            }
            val outName = ItemRegistry.nameOf(recipe.outputItemId)
            val added = sim.addCddaItem(recipe.outputItemId, recipe.outputCount)
            if (added > 0 && com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(recipe.outputItemId)) {
                val primDur = com.example.game.core.CddaPrimitiveTools.defaultCraftedDurability(recipe.outputItemId)
                val idx = sim.slots.indexOfLast { it.itemId == recipe.outputItemId && it.count == 1 && (it.durability <= 0 || it.durability > primDur) }
                if (idx >= 0) {
                    sim.slots[idx] = sim.slots[idx].copy(durability = primDur)
                }
            }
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
            if (isCdda && allowQueueAdvance) sim.tier5Handler.tryStartNextQueuedCraft()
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

    fun handleEquipOrUseSlot(slotIndex: Int, immediate: Boolean = false) {
        if (!immediate && sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        if (slotIndex !in 0 until 36) return
        val s = sim.slots[slotIndex]
        if (s.isEmpty) return
        val def = ItemRegistry.get(s.itemId) ?: return
        val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        if (isCdda && (s.itemId == ItemId.PISTOL_HOLSTER || s.itemId == ItemId.UTILITY_SHEATH)) {
            sim.roomClearingHandler.equipQuickDrawWearable(slotIndex)
            return
        }
        if (def.armorSlot != null) {
            if (!isCdda || immediate) {
                performEquipArmorImmediate(slotIndex)
                return
            }
            if (sim.activeCraft != null) {
                sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
                return
            }
            val targetIdx = def.armorSlot.slotIndex
            val old = sim.slots[targetIdx]
            sim.refreshCddaMovementStats()
            val duration = com.example.game.core.CddaTimedInventoryActions.equipWearDuration(
                itemId = s.itemId,
                armorSlot = def.armorSlot,
                replacingSlot = old,
                cddaSpeed = sim.cddaSpeed,
            )
            val verb = if (old.isEmpty) "Wearing" else "Changing to"
            sim.activeCraft = ActiveCraftState(
                recipeId = "equip_wear_$slotIndex",
                station = CraftStation.INVENTORY,
                ingredients = emptyList(),
                elapsed = 0f,
                duration = duration,
                actionKind = TimedActionKind.EQUIP_WEAR,
                labelOverride = "$verb ${def.name}",
                slotFrom = slotIndex,
                slotTo = targetIdx,
            )
            sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
            sim.pushHudSnapshot()
        } else if (def.category == ItemCategory.FOOD ||
            (isCdda && com.example.game.core.CddaLiquidSystem.isMultiChargeVessel(def.id) &&
                com.example.game.core.CddaLiquidSystem.specFor(def.id)?.domain == com.example.game.core.FluidDomain.POTABLE_CLASS)
        ) {
            if (isCdda && def.id == ItemId.PRUSSIAN_BLUE) {
                sim.aimHazardHandler.takePrussianBlue()
                return
            } else if (isCdda && def.id == ItemId.POTASSIUM_IODIDE) {
                sim.aimHazardHandler.takePotassiumIodide()
                return
            } else if (isCdda && (def.id == ItemId.BREWED_COFFEE || def.id == ItemId.ENERGY_DRINK ||
                    def.id == ItemId.PAINKILLERS || def.id == ItemId.COMBAT_STIM_INJECTOR)
            ) {
                sim.wildHygieneHandler.consumeStimulant(def.id, slotIndex)
                return
            } else if (isCdda && com.example.game.core.CddaLiquidSystem.isMultiChargeVessel(def.id)) {
                sim.tier5Handler.drinkLiquidSlot(slotIndex)
                return
            } else if (isCdda && com.example.game.core.CddaSurvivalState.isMedicalItem(def.id)) {
                sim.applyCddaMedicalItem(def.id, targetLimb = null, consumeFromSlotIndex = slotIndex)
                return
            } else if (isCdda && com.example.game.core.CddaSurvivalState.isHydrationItem(def.id)) {
                sim.applyCddaHydrationItem(def.id, consumeFromSlotIndex = slotIndex)
                return
            } else if (isCdda) {
                sim.consumeCddaFoodSlot(slotIndex)
                return
            } else {
                sim.health = (sim.health + def.healAmount).coerceAtMost(sim.maxHealth)
                sim.hunger = (sim.hunger + def.hungerAmount).coerceAtMost(20f)
                val nc = s.count - 1
                sim.slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
                sim.audio.playPickup()
                sim.showToast(R.string.toast_healed_with, 0xFF34D399, def.name, fallback = "Healed with ${def.name}")
            }
            sim.refreshCddaMovementStats()
            sim.saveDirty = true
            sim.pushHudSnapshot()
        } else if (CddaFieldUtilities.isFieldUtility(def.id)) {
            CddaFieldUtilities.tryUse(sim, def.id, slotIndex)
        } else if (def.id == ItemId.ROAD_MAP || def.id == ItemId.METRO_MAP || def.id == ItemId.LAB_BLUEPRINT) {
            sim.scavengerItemsHandler.tryUseMapItem(def.id, slotIndex)
        } else if (isCdda && com.example.game.core.CddaBookCatalog.isBook(def.id)) {
            startReadBook(slotIndex)
        } else if (isCdda && def.id == ItemId.GUN_CLEANING_KIT) {
            startCleanFirearm(slotIndex)
        } else if (isCdda && com.example.game.core.CddaFirearmSystem.isSpareMagazine(def.id)) {
            handleReloadSlot(slotIndex)
        } else if (def.id == ItemId.RANDOM_SEED_BAG) {
            handleUseRandomSeedBag(slotIndex)
        } else if (!isCdda && def.id == ItemId.ENDER_EYE) {
            sim.worldInteractionSystem.handleSocketEnderEye()
        } else if (!isCdda && def.category == ItemCategory.ORB) {
            sim.combatAndAiSystem.handleSummonBoss(def.bossTier)
        } else if (slotIndex in 9..35) {
            handleSwapSlots(slotIndex, sim.selectedHotbarIndex, immediate = immediate || !isCdda)
        }
    }

    private fun performEquipArmorImmediate(slotIndex: Int) {
        if (slotIndex !in 0 until 36) {
            sim.pushHudSnapshot()
            return
        }
        val s = sim.slots[slotIndex]
        if (s.isEmpty) {
            sim.pushHudSnapshot()
            return
        }
        val def = ItemRegistry.get(s.itemId) ?: return
        val armorSlot = def.armorSlot ?: return
        val targetIdx = armorSlot.slotIndex
        val old = sim.slots[targetIdx]
        val equipped = if (s.durability <= 0 &&
            !com.example.game.core.CddaClothingAndArmor.isShredded(s) &&
            com.example.game.core.CddaClothingAndArmor.specFor(s.itemId) != null
        ) {
            s.copy(durability = com.example.game.core.CddaClothingAndArmor.maxDurabilityFor(s))
        } else {
            s
        }
        sim.slots[targetIdx] = equipped
        sim.slots[slotIndex] = old
        sim.audio.playPlace()
        sim.showToast(R.string.toast_equipped_armor, 0xFF38BDF8, def.name, fallback = "Equipped ${def.name}")
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun updateLootDrops(dt: Float) {
        val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val magnetRadius = if (sim.worldMode == WorldMode.CLASSIC) 2.2f else 3.2f
        val voidY = if (isCdda) sim.world.minY - 6f else -12f
        val it = sim.drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.age += dt
            val dx = sim.playerX - d.x
            val dy = (sim.playerY + 0.9f) - d.y
            val dz = sim.playerZ - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)

            val autoPickCdda = isCdda && sim.autoPickupSettings.shouldPickup(d.itemId) && dist < 2.1f && d.age > 0.35f
            if ((!isCdda && d.age > 0.25f && dist < magnetRadius) || autoPickCdda) {
                val pull = 9.5f * dt
                d.x += (dx / dist) * pull
                d.y += (dy / dist) * pull
                d.z += (dz / dist) * pull
                if (dist < 0.85f) {
                    val autoTarget = if (isCdda) sim.containerStore.findAutoInsertTarget(d.itemId, d.count) else 0
                    val added = if (autoTarget > 0) {
                        val res = sim.containerStore.insertItem(autoTarget, d.itemId, d.count)
                        if (res is com.example.game.core.ContainerOpResult.Success) res.movedCount else 0
                    } else {
                        if (isCdda) sim.addCddaItem(d.itemId, d.count, d.enchant) else InventoryOps.addItem(sim.slots, d.itemId, d.count)
                    }
                    if (added > 0) {
                        if (added < d.count) {
                            d.count -= added
                        } else {
                            it.remove()
                        }
                        sim.audio.playPickup()
                        sim.saveDirty = true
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
            if (d.y < voidY) {
                if (sim.worldMode == WorldMode.CLASSIC) {
                    val lostName = ItemRegistry.nameOf(d.itemId)
                    sim.showToast(R.string.toast_lost_to_void, 0xFFEF4444, lostName, fallback = "$lostName lost to the Void!")
                } else if (!isCdda) {
                    InventoryOps.addItem(sim.slots, d.itemId, d.count)
                }
                it.remove()
            } else if (!isCdda && d.age > 45f) {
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

    fun handleDropSlot(slotIndex: Int, count: Int = -1, immediate: Boolean = false) {
        if (!immediate && sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        if (slotIndex !in sim.slots.indices) return
        val s = sim.slots[slotIndex]
        if (s.isEmpty) return
        if (immediate || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            performDropSlotImmediate(slotIndex, count)
            return
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return
        }
        val dropCount = if (count <= 0) s.count else count.coerceAtMost(s.count)
        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.CddaTimedInventoryActions.dropItemDuration(
            slotIndex = slotIndex,
            selectedHotbarIndex = sim.selectedHotbarIndex,
            itemId = s.itemId,
            count = dropCount,
            cddaSpeed = sim.cddaSpeed,
        )
        val itemName = ItemRegistry.nameOf(s.itemId)
        sim.activeCraft = ActiveCraftState(
            recipeId = "drop_slot_$slotIndex",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.DROP_ITEM,
            labelOverride = "Dropping $itemName",
            slotFrom = slotIndex,
            actionCount = dropCount,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.pushHudSnapshot()
    }

    private fun performDropSlotImmediate(slotIndex: Int, count: Int = -1) {
        if (slotIndex !in sim.slots.indices) {
            sim.pushHudSnapshot()
            return
        }
        val s = sim.slots[slotIndex]
        if (s.isEmpty) {
            sim.pushHudSnapshot()
            return
        }
        val dropCount = if (count <= 0) s.count else count.coerceAtMost(s.count)
        val remaining = s.count - dropCount
        sim.slots[slotIndex] = if (remaining <= 0) InventorySlot() else s.copy(count = remaining)
        val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
        val fx = kotlin.math.sin(yawRad)
        val fz = -kotlin.math.cos(yawRad)
        sim.drops.add(
            LootDrop(
                x = sim.playerX + fx * 1.15f,
                y = sim.playerY + 0.85f,
                z = sim.playerZ + fz * 1.15f,
                vx = fx * 1.3f,
                vy = 1.8f,
                vz = fz * 1.3f,
                itemId = s.itemId,
                count = dropCount,
                age = -2.0f,
                id = sim.nextDropId++,
            ),
        )
        val itemName = ItemRegistry.nameOf(s.itemId)
        sim.refreshCddaMovementStats()
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.showToast("Dropped ${dropCount}× $itemName", 0xFF94A3B8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleUnequipSlot(armorSlotIndex: Int, immediate: Boolean = false) {
        val armorSlot = com.example.game.core.ArmorSlot.entries.find { it.slotIndex == armorSlotIndex } ?: return
        val worn = sim.slots[armorSlot.slotIndex]
        if (worn.isEmpty) return
        if (immediate || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            performUnequipSlotImmediate(armorSlotIndex)
            return
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return
        }
        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.CddaTimedInventoryActions.unequipRemoveDuration(
            itemId = worn.itemId,
            armorSlot = armorSlot,
            cddaSpeed = sim.cddaSpeed,
        )
        val itemName = ItemRegistry.nameOf(worn.itemId)
        sim.activeCraft = ActiveCraftState(
            recipeId = "unequip_${armorSlot.name.lowercase()}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.UNEQUIP_REMOVE,
            labelOverride = "Removing $itemName",
            slotFrom = armorSlotIndex,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.pushHudSnapshot()
    }

    private fun performUnequipSlotImmediate(armorSlotIndex: Int) {
        val armorSlot = com.example.game.core.ArmorSlot.entries.find { it.slotIndex == armorSlotIndex } ?: return
        val worn = sim.slots[armorSlot.slotIndex]
        if (worn.isEmpty) {
            sim.pushHudSnapshot()
            return
        }
        val itemName = ItemRegistry.nameOf(worn.itemId)
        var placed = false
        for (i in 0 until 36) {
            if (sim.slots[i].isEmpty) {
                sim.slots[i] = worn
                sim.slots[armorSlot.slotIndex] = InventorySlot()
                placed = true
                break
            }
        }
        if (!placed) {
            performDropSlotImmediate(armorSlot.slotIndex, worn.count)
            return
        }
        sim.refreshCddaMovementStats()
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && sim.cddaEncumbrance.overVolume) {
            spillExcessCarriedVolumeIfNeeded()
        }
        sim.audio.playPlace()
        val capNote = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && sim.cddaEncumbrance.overVolume) {
            " (over pocket space!)"
        } else ""
        sim.showToast("Removed $itemName$capNote", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Safely drops backpack items onto the ground if a torn/removed container lowers pocket volume capacity. */
    fun spillExcessCarriedVolumeIfNeeded(): Int {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return 0
        sim.refreshCddaMovementStats()
        if (!sim.cddaEncumbrance.overVolume) return 0
        var spilledCount = 0
        for (i in 35 downTo 9) {
            if (!sim.cddaEncumbrance.overVolume) break
            val slot = sim.slots[i]
            if (slot.isEmpty) continue
            val dropCount = slot.count
            sim.slots[i] = InventorySlot()
            sim.drops.add(
                LootDrop(
                    x = sim.playerX + (sim.rng.nextFloat() - 0.5f) * 0.9f,
                    y = sim.playerY + 0.55f,
                    z = sim.playerZ + (sim.rng.nextFloat() - 0.5f) * 0.9f,
                    vx = (sim.rng.nextFloat() - 0.5f) * 1.2f,
                    vy = 1.4f,
                    vz = (sim.rng.nextFloat() - 0.5f) * 1.2f,
                    itemId = slot.itemId,
                    count = dropCount,
                    age = -2.0f,
                    id = sim.nextDropId++,
                ),
            )
            spilledCount += dropCount
            sim.refreshCddaMovementStats()
        }
        if (spilledCount > 0) {
            sim.showToast("Pack capacity lost — spilled $spilledCount item(s) onto the ground!", 0xFFF59E0B)
            sim.saveDirty = true
        }
        return spilledCount
    }

    /** Starts a timed Tailoring repair on the garment in [slotIndex]. */
    fun startRepairGarment(slotIndex: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val tailoringLv = sim.skills.getLevel(com.example.game.core.SkillId.TAILORING)
        sim.refreshCddaMovementStats()
        when (val check = com.example.game.core.CddaClothingAndArmor.checkRepair(sim.slots, slotIndex, tailoringLv, sim.cddaSpeed)) {
            is com.example.game.core.TailoringActionCheck.Blocked -> {
                sim.showToast(check.reason, 0xFFF59E0B)
                return false
            }
            is com.example.game.core.TailoringActionCheck.Ready -> {
                sim.activeCraft = ActiveCraftState(
                    recipeId = "repair_garment_$slotIndex",
                    station = CraftStation.INVENTORY,
                    ingredients = emptyList(),
                    elapsed = 0f,
                    duration = check.durationSeconds,
                    actionKind = TimedActionKind.REPAIR_GARMENT,
                    labelOverride = check.actionLabel,
                    slotFrom = slotIndex,
                )
                sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                sim.showToast("${check.actionLabel} (${"%.1f".format(check.durationSeconds)}s)", 0xFF38BDF8)
                sim.pushHudSnapshot()
                return true
            }
        }
    }

    private fun completeRepairGarment(active: ActiveCraftState) {
        val slotIndex = active.slotFrom
        val tailoringLv = sim.skills.getLevel(com.example.game.core.SkillId.TAILORING)
        val ok = com.example.game.core.CddaClothingAndArmor.applyRepair(sim.slots, slotIndex, tailoringLv)
        if (ok) {
            val name = sim.slots.getOrNull(slotIndex)?.let { ItemRegistry.nameOf(it.itemId) } ?: "garment"
            sim.adjustSkillXp(com.example.game.core.SkillId.TAILORING, 22, announce = true)
            sim.refreshCddaMovementStats()
            sim.audio.playPickup()
            sim.showToast("Repaired $name!", 0xFF34D399)
            sim.saveDirty = true
        } else {
            sim.showToast("Could not complete garment repair", 0xFFF59E0B)
        }
        sim.pushHudSnapshot()
    }

    /** Starts a timed Tailoring `++` reinforcement on the garment in [slotIndex]. */
    fun startReinforceGarment(slotIndex: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val tailoringLv = sim.skills.getLevel(com.example.game.core.SkillId.TAILORING)
        val books = availableBookIds()
        sim.refreshCddaMovementStats()
        when (val check = com.example.game.core.CddaClothingAndArmor.checkReinforce(sim.slots, slotIndex, tailoringLv, books, sim.cddaSpeed)) {
            is com.example.game.core.TailoringActionCheck.Blocked -> {
                sim.showToast(check.reason, 0xFFF59E0B)
                return false
            }
            is com.example.game.core.TailoringActionCheck.Ready -> {
                sim.activeCraft = ActiveCraftState(
                    recipeId = "reinforce_garment_$slotIndex",
                    station = CraftStation.INVENTORY,
                    ingredients = emptyList(),
                    elapsed = 0f,
                    duration = check.durationSeconds,
                    actionKind = TimedActionKind.REINFORCE_GARMENT,
                    labelOverride = check.actionLabel,
                    slotFrom = slotIndex,
                )
                sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                sim.showToast("${check.actionLabel} (${"%.1f".format(check.durationSeconds)}s)", 0xFF38BDF8)
                sim.pushHudSnapshot()
                return true
            }
        }
    }

    private fun completeReinforceGarment(active: ActiveCraftState) {
        val slotIndex = active.slotFrom
        val tailoringLv = sim.skills.getLevel(com.example.game.core.SkillId.TAILORING)
        val books = availableBookIds()
        val ok = com.example.game.core.CddaClothingAndArmor.applyReinforce(sim.slots, slotIndex, tailoringLv, books)
        if (ok) {
            val name = sim.slots.getOrNull(slotIndex)?.let { ItemRegistry.nameOf(it.itemId) } ?: "garment"
            sim.adjustSkillXp(com.example.game.core.SkillId.TAILORING, 34, announce = true)
            sim.refreshCddaMovementStats()
            sim.audio.playPickup()
            sim.showToast("Reinforced $name (++)!", 0xFF34D399)
            sim.saveDirty = true
        } else {
            sim.showToast("Could not reinforce garment", 0xFFF59E0B)
        }
        sim.pushHudSnapshot()
    }

    /** Starts a timed Tailoring action to fit an unfitted garment in [slotIndex]. */
    fun startFitGarment(slotIndex: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val tailoringLv = sim.skills.getLevel(com.example.game.core.SkillId.TAILORING)
        sim.refreshCddaMovementStats()
        when (val check = com.example.game.core.CddaClothingAndArmor.checkFit(sim.slots, slotIndex, tailoringLv, sim.cddaSpeed)) {
            is com.example.game.core.TailoringActionCheck.Blocked -> {
                sim.showToast(check.reason, 0xFFF59E0B)
                return false
            }
            is com.example.game.core.TailoringActionCheck.Ready -> {
                sim.activeCraft = ActiveCraftState(
                    recipeId = "fit_garment_$slotIndex",
                    station = CraftStation.INVENTORY,
                    ingredients = emptyList(),
                    elapsed = 0f,
                    duration = check.durationSeconds,
                    actionKind = TimedActionKind.FIT_GARMENT,
                    labelOverride = check.actionLabel,
                    slotFrom = slotIndex,
                )
                sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                sim.showToast("${check.actionLabel} (${"%.1f".format(check.durationSeconds)}s)", 0xFF38BDF8)
                sim.pushHudSnapshot()
                return true
            }
        }
    }

    private fun completeFitGarment(active: ActiveCraftState) {
        val slotIndex = active.slotFrom
        val tailoringLv = sim.skills.getLevel(com.example.game.core.SkillId.TAILORING)
        val ok = com.example.game.core.CddaClothingAndArmor.applyFit(sim.slots, slotIndex, tailoringLv)
        if (ok) {
            val name = sim.slots.getOrNull(slotIndex)?.let { ItemRegistry.nameOf(it.itemId) } ?: "garment"
            sim.adjustSkillXp(com.example.game.core.SkillId.TAILORING, 26, announce = true)
            sim.refreshCddaMovementStats()
            sim.audio.playPickup()
            sim.showToast("Fitted $name — encumbrance reduced!", 0xFF34D399)
            sim.saveDirty = true
        } else {
            sim.showToast("Could not fit garment", 0xFFF59E0B)
        }
        sim.pushHudSnapshot()
    }

    fun handleSortPack(mode: com.example.game.core.PackSortMode) {
        com.example.game.core.CddaInventoryControls.sortBackpack(sim.slots, mode)
        sim.refreshCddaMovementStats()
        sim.audio.playPlace()
        sim.showToast("Sorted pack by ${mode.label}", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun nearbyGroundDropsHud(): List<com.example.game.core.NearbyGroundDropHud> {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || sim.drops.isEmpty()) return emptyList()
        val maxDist = com.example.game.core.CddaInventoryControls.GROUND_REACH_RADIUS
        val result = ArrayList<com.example.game.core.NearbyGroundDropHud>()
        for (d in sim.drops) {
            if (!d.active || d.count <= 0) continue
            val dx = sim.playerX - d.x
            val dy = (sim.playerY + 0.5f) - d.y
            val dz = sim.playerZ - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist <= maxDist) {
                val spec = com.example.game.core.CddaWeightAndEncumbrance.specFor(d.itemId)
                val isFilthy = (d.enchant and com.example.game.core.CddaClothingAndArmor.FILTHY_BIT) != 0
                result.add(
                    com.example.game.core.NearbyGroundDropHud(
                        id = d.id,
                        itemId = d.itemId,
                        count = d.count,
                        totalWeightGrams = spec.weightGrams * d.count,
                        totalVolumeMl = spec.volumeMl * d.count,
                        distance = dist,
                        isFilthy = isFilthy,
                    ),
                )
            }
        }
        result.sortBy { it.distance }
        return result
    }

    fun handlePickupGroundDrop(dropId: Long) {
        val idx = sim.drops.indexOfFirst { it.id == dropId && it.active && it.count > 0 }
        if (idx < 0) {
            sim.wildHygieneHandler.refreshVicinityNow()
            sim.pushHudSnapshot()
            return
        }
        val d = sim.drops[idx]
        val name = ItemRegistry.nameOf(d.itemId)
        val dx = sim.playerX - d.x
        val dy = (sim.playerY + 0.5f) - d.y
        val dz = sim.playerZ - d.z
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist > com.example.game.core.CddaInventoryControls.GROUND_REACH_RADIUS + 0.5f) {
            sim.showToast("Move closer to pick up $name", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }
        val added = sim.addCddaItem(d.itemId, d.count, d.enchant)
        if (added <= 0) {
            val state = sim.cddaEncumbrance
            val spec = com.example.game.core.CddaWeightAndEncumbrance.specFor(d.itemId)
            val msg = if (state.carriedWeightGrams + spec.weightGrams > state.maxPickupCapacityGrams) {
                "Too heavy to pick up $name!"
            } else {
                "Not enough pocket space for $name!"
            }
            sim.showToast(msg, 0xFFF59E0B)
            return
        }
        if (added >= d.count) {
            sim.drops.removeAt(idx)
        } else {
            d.count -= added
        }
        sim.refreshCddaMovementStats()
        val pickupSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
            com.example.game.core.CddaMovementAndTime.COST_PICKUP_ITEM,
            sim.cddaSpeed,
        )
        sim.advanceCddaTime(pickupSec)
        sim.audio.playPickup()
        val extra = if (d.count > 0 && sim.drops.any { it.id == dropId }) " (partial — pockets full)" else ""
        sim.showToast("Picked up ${added}× $name$extra (+${"%.1f".format(pickupSec)}s)", 0xFF34D399)
        sim.saveDirty = true
        sim.wildHygieneHandler.refreshVicinityNow()
        sim.pushHudSnapshot()
    }

    fun handlePickupAllGroundDrops() {
        val maxDist = com.example.game.core.CddaInventoryControls.GROUND_REACH_RADIUS
        var totalPicked = 0
        var stacksPicked = 0
        var blockedCount = 0
        val it = sim.drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            if (!d.active || d.count <= 0) continue
            val dx = sim.playerX - d.x
            val dy = (sim.playerY + 0.5f) - d.y
            val dz = sim.playerZ - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist > maxDist) continue
            val added = sim.addCddaItem(d.itemId, d.count, d.enchant)
            if (added > 0) {
                totalPicked += added
                stacksPicked++
                if (added >= d.count) {
                    it.remove()
                } else {
                    d.count -= added
                    blockedCount++
                }
            } else {
                blockedCount++
            }
        }
        sim.refreshCddaMovementStats()
        if (totalPicked > 0) {
            val pickupSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
                com.example.game.core.CddaMovementAndTime.COST_PICKUP_ITEM * stacksPicked.coerceIn(1, 6),
                sim.cddaSpeed,
            )
            sim.advanceCddaTime(pickupSec)
            sim.audio.playPickup()
            val note = if (blockedCount > 0) " · some stayed (full/heavy)" else ""
            sim.showToast("Picked up $totalPicked items$note (+${"%.1f".format(pickupSec)}s)", 0xFF34D399)
            sim.saveDirty = true
            sim.wildHygieneHandler.refreshVicinityNow()
            sim.pushHudSnapshot()
        } else if (blockedCount > 0) {
            sim.showToast("No room or too heavy for nearby items!", 0xFFF59E0B)
        }
    }

    fun handleUnloadSlot(slotIndex: Int) {
        if (slotIndex !in sim.slots.indices) return
        val s = sim.slots[slotIndex]
        if (s.isEmpty) return
        val spec = com.example.game.core.CddaInventoryControls.loadedGearSpecFor(s.itemId) ?: return
        val units = com.example.game.core.CddaInventoryControls.loadedUnits(s, spec)
        if (units <= 0) {
            sim.showToast("${ItemRegistry.nameOf(s.itemId)} is already empty", 0xFF94A3B8)
            return
        }
        sim.slots[slotIndex] = s.copy(durability = 0)
        if (s.itemId == ItemId.FLASHLIGHT) {
            sim.flashlightOn = false
        }
        val added = sim.addCddaItem(spec.loadItemId, units)
        val overflow = units - added
        if (overflow > 0) {
            spawnLootDrop(sim.playerX, sim.playerY + 0.8f, sim.playerZ, spec.loadItemId, overflow)
        }
        val loadName = ItemRegistry.nameOf(spec.loadItemId)
        val dropNote = if (overflow > 0) " ($overflow dropped)" else ""
        sim.refreshCddaMovementStats()
        sim.audio.playHit(com.example.game.core.SoundKind.ORE)
        sim.showToast("Unloaded ${units}× $loadName$dropNote", 0xFF38BDF8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Returns IDs of all skill books/folders currently in player's Pack OR within 5.5 tiles on ground or in nearby containers. */
    fun availableBookIds(): Set<Int> {
        val found = HashSet<Int>()
        for (i in 0 until minOf(36, sim.slots.size)) {
            val id = sim.slots[i].itemId
            if (com.example.game.core.CddaBookCatalog.isBook(id)) found.add(id)
        }
        val radiusSq = com.example.game.core.CddaBookCatalog.NEARBY_BOOK_RADIUS *
            com.example.game.core.CddaBookCatalog.NEARBY_BOOK_RADIUS
        for (d in sim.drops) {
            if (!d.active || d.count <= 0 || !com.example.game.core.CddaBookCatalog.isBook(d.itemId)) continue
            val dx = d.x - sim.playerX
            val dy = d.y - (sim.playerY + 0.5f)
            val dz = d.z - sim.playerZ
            if (dx * dx + dy * dy + dz * dz <= radiusSq) {
                found.add(d.itemId)
            }
        }
        for ((packed, containerSlots) in sim.chestInventories) {
            val cx = GrowthNode.unpackX(packed) + 0.5f
            val cy = GrowthNode.unpackY(packed) + 0.5f
            val cz = GrowthNode.unpackZ(packed) + 0.5f
            val dx = cx - sim.playerX
            val dy = cy - (sim.playerY + 0.5f)
            val dz = cz - sim.playerZ
            if (dx * dx + dy * dy + dz * dz <= radiusSq) {
                for (cs in containerSlots) {
                    if (!cs.isEmpty && com.example.game.core.CddaBookCatalog.isBook(cs.itemId)) {
                        found.add(cs.itemId)
                    }
                }
            }
        }
        return found
    }

    /** Computes current ambient light [0..1] available for reading books (daylight, flashlight, glowstick, campfires/lamps). */
    fun computeAmbientReadLight(): Float {
        if (sim.flashlightOn || sim.cddaBionics.computeModifiers().headlightActive) return 1.0f
        val heldId = sim.slots.getOrNull(sim.selectedHotbarIndex)?.itemId ?: 0
        if (heldId == ItemId.GLOWSTICK) return 0.78f
        if (sim.isNearCampfire()) return 0.85f
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY + 1.0f).toInt()
        val pz = floor(sim.playerZ).toInt()
        val blkLight = com.example.game.core.VoxelLightEngine.sampleBlockLight(sim.world, px, py, pz)
        val skyExposure = com.example.game.core.VoxelLightEngine.sampleSkyLight(sim.world, px, py, pz)
        val sunFactor = when {
            sim.dayTime in 0.14f..0.48f -> 1.0f
            sim.dayTime in 0.08f..0.60f -> 0.55f
            else -> 0.12f
        }
        return maxOf(blkLight, skyExposure * sunFactor).coerceIn(0f, 1f)
    }

    fun startReadBook(slotIndex: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        if (slotIndex !in 0 until 36) return false
        val slot = sim.slots[slotIndex]
        val spec = com.example.game.core.CddaBookCatalog.specFor(slot.itemId) ?: return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        if (sim.cddaSurvival.blocksCraftAndRead || sim.mentalState.blocksCraftAndRead) {
            val thr = if (sim.mentalState.blocksCraftAndRead) sim.mentalState.threshold else sim.cddaSurvival.moraleThreshold
            sim.showToast("Too ${thr.label.lowercase()} to concentrate on reading! Raise morale first.", 0xFFEF4444)
            return false
        }
        val currentLv = sim.skills.getLevel(spec.targetSkill)
        val ambientLight = sim.computeAmbientLightReading()
        if (ambientLight.blocksComplexTasks) {
            sim.showToast(ambientLight.blockedReason("read ${spec.title}"), 0xFFEF4444)
            return false
        }
        val light = maxOf(
            ambientLight.effectiveLevel / 15f,
            (computeAmbientReadLight() - sim.effectiveStats.readingLightOffset).coerceIn(0f, 1f),
        )
        val focus = sim.cddaSurvival.focus.toInt()
        val alreadyUnlockedStyle = spec.unlocksMartialArt?.let { sim.aimHazardHandler.isStyleUnlocked(it) } ?: false
        when (val check = com.example.game.core.CddaBookCatalog.checkCanStudy(spec, currentLv, light, focus, alreadyUnlockedStyle)) {
            is com.example.game.core.BookStudyCheck.Blocked -> {
                sim.showToast(check.reason, check.accentHex)
                return false
            }
            com.example.game.core.BookStudyCheck.Ready -> Unit
        }
        sim.refreshCddaMovementStats()
        val rawDuration = com.example.game.core.CddaMovementAndTime.scaleDurationForSpeed(spec.chapterSeconds, sim.cddaSpeed)
        val duration = (rawDuration / sim.effectiveStats.studySpeedMultiplier.coerceAtLeast(0.5f)).coerceAtLeast(0.6f)
        sim.activeCraft = ActiveCraftState(
            recipeId = "read_book_${spec.itemId}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.READ_BOOK,
            labelOverride = "Reading ${spec.title}",
            slotFrom = slotIndex,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        val styleNote = spec.unlocksMartialArt?.let { " · Unlocks ${it.displayName}" } ?: ""
        sim.showToast("Studying ${spec.title} (${spec.targetSkill.label} Lv.$currentLv/${spec.maxSkillLevel}$styleNote)", spec.targetSkill.accentHex)
        sim.pushHudSnapshot()
        return true
    }

    fun startSortToZone(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val plan = sim.zoneManager.planSortFromInventory(sim.slots)
        if (plan.isEmpty()) {
            sim.showToast("No pack items match painted ground zones", 0xFFF59E0B)
            return false
        }
        val dur = (0.8f + plan.size * 0.22f).coerceIn(1.0f, 4.5f)
        sim.activeCraft = ActiveCraftState(
            recipeId = "sort_to_zone",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = dur,
            actionKind = TimedActionKind.SORT_TO_ZONE,
            labelOverride = "Sorting ${plan.size} stack(s) to zones",
        )
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.pushHudSnapshot()
        return true
    }

    private fun completeSortToZone() {
        val plan = sim.zoneManager.planSortFromInventory(sim.slots)
        if (plan.isEmpty()) {
            sim.showToast("Nothing left to sort", 0xFF94A3B8)
            sim.pushHudSnapshot()
            return
        }
        var movedStacks = 0
        for (mv in plan) {
            val slot = sim.slots.getOrNull(mv.sourceSlotIndex) ?: continue
            if (slot.isEmpty || slot.itemId != mv.itemId) continue
            spawnLootDrop(mv.targetX + 0.5f, mv.targetY + 0.45f, mv.targetZ + 0.5f, slot.itemId, slot.count, slot.enchant)
            sim.slots[mv.sourceSlotIndex] = InventorySlot()
            movedStacks++
        }
        sim.lastZoneSortSummary = "Sorted $movedStacks stack(s) into painted zones"
        sim.showToast(sim.lastZoneSortSummary, 0xFF34D399)
        sim.audio.playPickup()
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun startDiagnoseIllness(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        sim.activeCraft = ActiveCraftState(
            recipeId = "diagnose_illness",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = 1.6f,
            actionKind = TimedActionKind.DIAGNOSE_ILLNESS,
            labelOverride = "Checking symptoms & vitals",
        )
        sim.pushHudSnapshot()
        return true
    }

    private fun completeDiagnoseIllness() {
        val hc = sim.skills.getLevel(com.example.game.core.SkillId.HEALTH_CARE)
        val hasThermo = sim.slots.any { !it.isEmpty && it.itemId == ItemId.THERMOMETER } ||
            sim.containerStore.countItemRecursive(ItemId.THERMOMETER) > 0
        val hasBook = availableBookIds().contains(ItemId.BOOK_FIRST_AID_MANUAL)
        val (ok, msg) = sim.illnessState.diagnose(hc, hasThermo, hasBook, sim.rng)
        if (ok) {
            sim.adjustSkillXp(com.example.game.core.SkillId.HEALTH_CARE, 10, announce = false)
            sim.audio.playPickup()
        }
        sim.showToast(msg, if (ok) 0xFF34D399 else 0xFFF59E0B)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun completeReadBook(active: ActiveCraftState) {
        val slot = sim.slots.getOrNull(active.slotFrom)
        val spec = slot?.let { com.example.game.core.CddaBookCatalog.specFor(it.itemId) }
        if (spec == null) {
            sim.pushHudSnapshot()
            return
        }
        val currentXp = sim.skills.getXp(spec.targetSkill)
        val maxXpCap = (spec.maxSkillLevel * com.example.game.core.SkillProgress.XP_PER_LEVEL)
            .coerceAtMost(com.example.game.core.SkillProgress.MAX_XP)
        val remainingCap = (maxXpCap - currentXp).coerceAtLeast(0)
        val scaledGain = kotlin.math.round(spec.xpPerChapter * sim.cddaSurvival.focusXpMultiplier()).toInt().coerceAtLeast(1)
        val appliedGain = minOf(scaledGain, remainingCap)
        val res = if (appliedGain > 0) {
            sim.skills.adjustXp(spec.targetSkill, appliedGain)
        } else {
            val lv = sim.skills.getLevel(spec.targetSkill)
            com.example.game.core.SkillChangeResult(spec.targetSkill, currentXp, currentXp, lv, lv)
        }
        // Drain a modest amount of Focus for concentrated reading and grant Morale bonus
        sim.cddaSurvival.focus = (sim.cddaSurvival.focus - 14f).coerceAtLeast(10f)
        if (spec.moraleBonus > 0) {
            sim.cddaSurvival.recordMoraleEvent(
                id = "read_${spec.itemId}",
                label = "Studied ${spec.title}",
                bonus = spec.moraleBonus,
                durationSeconds = 900f,
                category = com.example.game.core.MoraleCategory.COMFORT,
            )
        }
        val unlockedNewStyle = spec.unlocksMartialArt?.let { style ->
            sim.aimHazardHandler.unlockStyleFromManual(style, spec.title)
        } ?: false
        val capReached = res.newLevel >= spec.maxSkillLevel
        if (!unlockedNewStyle) {
            if (res.leveledUp) {
                sim.audio.playLevelUp()
                val capNote = if (capReached) " · Book mastered!" else ""
                sim.showToast("Finished chapter! ${spec.targetSkill.label} Lv.${res.newLevel}$capNote", spec.targetSkill.accentHex)
            } else {
                sim.audio.playPickup()
                sim.showToast("Studied ${spec.title} (+${res.delta} ${spec.targetSkill.label} XP)", spec.targetSkill.accentHex)
            }
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun startClearJam(slotIndex: Int = sim.selectedHotbarIndex): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        if (slotIndex !in 0 until 36) return false
        val slot = sim.slots[slotIndex]
        if (!com.example.game.core.CddaFirearmSystem.isJammed(slot)) {
            sim.showToast("${ItemRegistry.nameOf(slot.itemId)} is not jammed", 0xFF94A3B8)
            return false
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        sim.refreshCddaMovementStats()
        val skill = com.example.game.core.CombatSkillResolver.rangedSkillForItem(slot.itemId)
        val duration = com.example.game.core.CddaFirearmSystem.clearJamDuration(sim.skills.getLevel(skill), sim.cddaSpeed)
        sim.activeCraft = ActiveCraftState(
            recipeId = "clear_jam_$slotIndex",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.CLEAR_JAM,
            labelOverride = "Clearing ${ItemRegistry.nameOf(slot.itemId)} Jam",
            slotFrom = slotIndex,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.ORE)
        sim.showToast("Racking slide & clearing jam...", 0xFFF59E0B)
        sim.pushHudSnapshot()
        return true
    }

    private fun completeClearJam(active: ActiveCraftState) {
        val idx = active.slotFrom
        if (idx !in sim.slots.indices) {
            sim.pushHudSnapshot()
            return
        }
        val slot = sim.slots[idx]
        if (!com.example.game.core.CddaFirearmSystem.isFirearm(slot.itemId)) {
            sim.pushHudSnapshot()
            return
        }
        sim.slots[idx] = com.example.game.core.CddaFirearmSystem.clearJam(slot)
        val skill = com.example.game.core.CombatSkillResolver.rangedSkillForItem(slot.itemId)
        sim.adjustSkillXp(skill, 6, announce = false)
        sim.audio.playPlace()
        sim.showToast("${ItemRegistry.nameOf(slot.itemId)} jam cleared!", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun startCleanFirearm(cleaningKitSlot: Int, targetGunSlot: Int = -1): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        if (cleaningKitSlot !in 0 until 36 || sim.slots[cleaningKitSlot].itemId != ItemId.GUN_CLEANING_KIT) {
            sim.showToast("Need a Gun Cleaning Kit!", 0xFFF59E0B)
            return false
        }
        val gunSlotIdx = if (targetGunSlot in 0 until 36 && com.example.game.core.CddaFirearmSystem.isFirearm(sim.slots[targetGunSlot].itemId)) {
            targetGunSlot
        } else {
            com.example.game.core.CddaFirearmSystem.findBestFirearmToClean(sim.slots, sim.selectedHotbarIndex)
        }
        if (gunSlotIdx < 0) {
            sim.showToast("All firearms are already spotless!", 0xFF94A3B8)
            return false
        }
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        sim.refreshCddaMovementStats()
        val gunSlot = sim.slots[gunSlotIdx]
        val skill = com.example.game.core.CombatSkillResolver.rangedSkillForItem(gunSlot.itemId)
        val duration = com.example.game.core.CddaFirearmSystem.cleanFirearmDuration(sim.skills.getLevel(skill), sim.cddaSpeed)
        sim.activeCraft = ActiveCraftState(
            recipeId = "clean_firearm_$gunSlotIdx",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.CLEAN_FIREARM,
            labelOverride = "Cleaning ${ItemRegistry.nameOf(gunSlot.itemId)}",
            slotFrom = cleaningKitSlot,
            slotTo = gunSlotIdx,
        )
        sim.audio.playHit(com.example.game.core.SoundKind.ORE)
        sim.showToast("Cleaning ${ItemRegistry.nameOf(gunSlot.itemId)}...", 0xFF38BDF8)
        sim.pushHudSnapshot()
        return true
    }

    private fun completeCleanFirearm(active: ActiveCraftState) {
        val kitIdx = active.slotFrom
        val gunIdx = active.slotTo
        if (kitIdx !in sim.slots.indices || gunIdx !in sim.slots.indices) {
            sim.pushHudSnapshot()
            return
        }
        val kit = sim.slots[kitIdx]
        val gun = sim.slots[gunIdx]
        if (kit.itemId != ItemId.GUN_CLEANING_KIT || !com.example.game.core.CddaFirearmSystem.isFirearm(gun.itemId)) {
            sim.pushHudSnapshot()
            return
        }
        val nextKitCount = kit.count - 1
        sim.slots[kitIdx] = if (nextKitCount <= 0) InventorySlot() else kit.copy(count = nextKitCount)
        sim.slots[gunIdx] = com.example.game.core.CddaFirearmSystem.cleanFirearm(gun)
        sim.adjustSkillXp(com.example.game.core.SkillId.MECHANICS, 10, announce = false)
        sim.audio.playPickup()
        sim.showToast("${ItemRegistry.nameOf(gun.itemId)} cleaned & oiled (0% fouling)!", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun handleReloadSlot(slotIndex: Int) {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        if (slotIndex !in sim.slots.indices) return
        val s = sim.slots[slotIndex]
        if (s.isEmpty) return
        val spec = com.example.game.core.CddaInventoryControls.loadedGearSpecFor(s.itemId) ?: return
        val isFirearm = com.example.game.core.CddaFirearmSystem.isFirearm(s.itemId)
        val effectiveMaxUnits = if (isFirearm) {
            com.example.game.core.CddaFirearmMods.effectiveMagCapacity(s)
        } else {
            spec.maxUnits
        }
        val effectiveMaxDurability = effectiveMaxUnits * spec.chargePerUnit
        val currentUnits = com.example.game.core.CddaInventoryControls.loadedUnits(s, spec)
        val needed = effectiveMaxUnits - currentUnits
        if (needed <= 0) {
            sim.showToast("${ItemRegistry.nameOf(s.itemId)} is already full", 0xFF94A3B8)
            return
        }

        // Tactical fast reload: if reloading a magazine-fed firearm and a pre-loaded spare magazine
        // with more rounds than currently loaded is in inventory, swap magazines directly!
        val magSpec = com.example.game.core.CddaFirearmSystem.magSpecForFirearm(s.itemId)
        if (magSpec != null) {
            val spareIdx = com.example.game.core.CddaFirearmSystem.findBestLoadedSpareMagSlot(sim.slots, s.itemId)
            if (spareIdx >= 0 && spareIdx != slotIndex) {
                val spareSlot = sim.slots[spareIdx]
                if (spareSlot.durability > currentUnits) {
                    val incomingRounds = spareSlot.durability.coerceAtMost(effectiveMaxUnits)
                    sim.slots[slotIndex] = s.copy(durability = incomingRounds)
                    sim.slots[spareIdx] = spareSlot.copy(durability = currentUnits.coerceIn(0, magSpec.maxRounds))
                    val skill = com.example.game.core.CombatSkillResolver.rangedSkillForItem(s.itemId)
                    val speedFactor = (1f - sim.skills.getLevel(skill) * 0.045f).coerceIn(0.45f, 1.0f)
                    val swapSec = (magSpec.swapSeconds * speedFactor).coerceIn(0.45f, 1.8f)
                    if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                        sim.advanceCddaTime(swapSec)
                    }
                    sim.adjustSkillXp(skill, 6, announce = false)
                    sim.refreshCddaMovementStats()
                    sim.audio.playPlace()
                    val timeNote = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) " (+${"%.1f".format(swapSec)}s)" else ""
                    sim.showToast("Swapped spare mag: $incomingRounds/$effectiveMaxUnits rds$timeNote", 0xFF34D399)
                    sim.saveDirty = true
                    sim.pushHudSnapshot()
                    return
                }
            }
        }

        val available = InventoryOps.countOf(sim.slots, spec.loadItemId)
        val toLoad = minOf(needed, available)
        if (toLoad <= 0) {
            sim.showToast("Need ${ItemRegistry.nameOf(spec.loadItemId)} to reload!", 0xFFF59E0B)
            return
        }
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(spec.loadItemId, toLoad)))) return
        val nextDur = ((currentUnits + toLoad) * spec.chargePerUnit).coerceAtMost(effectiveMaxDurability)
        sim.slots[slotIndex] = s.copy(durability = nextDur)
        val isWeapon = spec.kind == com.example.game.core.GearLoadKind.AMMO
        val (reloadSec, reloadXp) = if (isWeapon) {
            com.example.game.core.CombatSkillResolver.reloadTimeAndXp(s.itemId, toLoad, sim.skills)
        } else {
            0.55f to 2
        }
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            sim.advanceCddaTime(reloadSec)
        }
        if (isWeapon) {
            val skill = com.example.game.core.CombatSkillResolver.rangedSkillForItem(s.itemId)
            sim.adjustSkillXp(skill, reloadXp, announce = false)
            if (s.itemId == ItemId.GRENADE_LAUNCHER) {
                sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.ORDNANCE_HANDLING, 4, announce = false)
            }
        }
        sim.refreshCddaMovementStats()
        sim.audio.playPlace()
        val timeNote = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) " (+${"%.1f".format(reloadSec)}s)" else ""
        sim.showToast("Loaded ${toLoad}× ${ItemRegistry.nameOf(spec.loadItemId)}$timeNote", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun spawnLootDrop(
        x: Float,
        y: Float,
        z: Float,
        itemId: Int,
        count: Int,
        enchant: Int = com.example.game.core.ToolEnchant.NONE,
    ) {
        val ang = sim.rng.nextFloat() * 2f * PI.toFloat()
        val spd = if (sim.worldMode == WorldMode.CLASSIC) 0.4f + sim.rng.nextFloat() * 0.55f else 1.0f + sim.rng.nextFloat() * 1.1f
        sim.drops.add(LootDrop(x, y, z, cos(ang) * spd, 4.2f, sin(ang) * spd, itemId, count, id = sim.nextDropId++, enchant = enchant))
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

    fun spawnSmokePlume(
        x: Float,
        y: Float,
        z: Float,
        windX: Float,
        windZ: Float,
        count: Int,
        scale: Float = 1f,
    ) {
        for (i in 0 until count) {
            if (sim.particles.size >= 220) break
            val life = (1.6f + sim.rng.nextFloat() * 1.4f) * scale.coerceIn(0.75f, 1.6f)
            sim.particles.add(
                Particle(
                    x = x + (sim.rng.nextFloat() - 0.5f) * 0.45f,
                    y = y + sim.rng.nextFloat() * 0.25f,
                    z = z + (sim.rng.nextFloat() - 0.5f) * 0.45f,
                    vx = windX * (0.45f + sim.rng.nextFloat() * 0.4f) + (sim.rng.nextFloat() - 0.5f) * 0.25f,
                    vy = 0.55f + sim.rng.nextFloat() * 0.55f,
                    vz = windZ * (0.45f + sim.rng.nextFloat() * 0.4f) + (sim.rng.nextFloat() - 0.5f) * 0.25f,
                    size = (0.16f + sim.rng.nextFloat() * 0.14f) * scale,
                    life = life,
                    maxLife = life,
                    tileId = com.example.game.core.TileId.SWATCH_STONE,
                    emissive = 0.04f,
                    gravity = -0.18f,
                    growRate = 0.16f,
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
                p.vy -= p.gravity * dt
                if (p.growRate != 0f) {
                    p.size = (p.size + p.growRate * dt).coerceAtMost(0.65f)
                }
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
            i--
        }
    }
}
