package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.BlueprintPlacementHudState
import com.example.game.core.BlueprintPlacementPreview
import com.example.game.core.CddaCraftTab
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.ContainerCoord
import com.example.game.core.CraftStation
import com.example.game.core.FurnitureBlueprint
import com.example.game.core.FurnitureStationBonuses
import com.example.game.core.FurnitureSupportRule
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlacedGhostBlueprint
import com.example.game.core.SkillActionResolver
import com.example.game.core.SoundKind
import com.example.game.core.TargetedFurnitureHudState
import com.example.game.core.WorldMode
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Owns CDDA player-built furniture placement previews, persistent ghost blueprints,
 * live timed building / deconstruction / dragging, Pack+Ground resource pooling,
 * reinforced door latching, smash salvage, and nearby station bonuses.
 */
internal class CddaFurnitureSystem(private val sim: GameSimulation) {

    var grabbedCoord: ContainerCoord? = null
        private set
    var grabbedBlockId: Byte = BlockId.AIR
        private set
    var grabbedName: String = ""
        private set
    var grabbedWeightKg: Float = 0f
        private set
    private var grabStepCooldown: Float = 0f

    fun isGrabbingFurniture(): Boolean = grabbedCoord != null

    fun furnitureMoveSpeedScale(): Float {
        if (grabbedCoord == null) return 1f
        val ratio = (grabbedWeightKg / 65f).coerceIn(0f, 1f)
        return (0.68f - ratio * 0.24f).coerceIn(0.42f, 0.70f)
    }

    fun contentsWeightKgAt(x: Int, y: Int, z: Int): Float {
        val packed = GrowthNode.packCoord(x, y, z)
        val inv = sim.chestInventories[packed] ?: return 0f
        var grams = 0
        for (slot in inv) {
            if (!slot.isEmpty) {
                grams += com.example.game.core.CddaWeightAndEncumbrance.specFor(slot.itemId).weightGrams * slot.count
            }
        }
        return grams / 1000f
    }

    fun toggleGrabFurniture(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        val target = ContainerCoord(x, y, z)
        if (grabbedCoord == target) {
            releaseGrabbedFurniture(silent = false)
            return true
        }
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        val spec = com.example.game.core.CddaMovableFurnitureRules.specFor(bid) ?: run {
            sim.showToast("This fixture is bolted down and cannot be grabbed", 0xFFF59E0B)
            return false
        }
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.showToast("Move closer to grab ${spec.name}", 0xFFF59E0B)
            return false
        }
        val contentsKg = contentsWeightKgAt(x, y, z)
        val totalKg = spec.baseWeightKg + contentsKg
        val reqStr = com.example.game.core.CddaMovableFurnitureRules.requiredStrength(spec, contentsKg)
        if (!com.example.game.core.CddaMovableFurnitureRules.canGrab(spec, contentsKg, sim.playerStrength)) {
            sim.showToast(
                "Too heavy (${totalKg.toInt()} kg) — need STR $reqStr (empty container or boost STR)",
                0xFFEF4444,
            )
            return false
        }
        grabbedCoord = target
        grabbedBlockId = bid
        grabbedName = spec.name
        grabbedWeightKg = totalKg
        grabStepCooldown = 0.08f
        sim.audio.playHit(SoundKind.WOOD)
        sim.showToast("Grabbed ${spec.name} (${totalKg.toInt()} kg) — walk to push or pull", 0xFFFACC15)
        sim.pushHudSnapshot()
        return true
    }

    fun releaseGrabbedFurniture(silent: Boolean = false) {
        val prevName = grabbedName
        if (grabbedCoord == null) return
        grabbedCoord = null
        grabbedBlockId = BlockId.AIR
        grabbedName = ""
        grabbedWeightKg = 0f
        grabStepCooldown = 0f
        if (!silent && prevName.isNotBlank()) {
            sim.audio.playPlace()
            sim.showToast("Released $prevName", 0xFF94A3B8)
        }
        sim.pushHudSnapshot()
    }

    fun tickGrabbedFurniture(dt: Float) {
        val g = grabbedCoord ?: return
        if (grabStepCooldown > 0f) grabStepCooldown = (grabStepCooldown - dt).coerceAtLeast(0f)
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG ||
            !sim.world.inBounds(g.x, g.y, g.z) ||
            sim.world.getBlock(g.x, g.y, g.z) != grabbedBlockId
        ) {
            releaseGrabbedFurniture(silent = true)
            return
        }
        val dx = (g.x + 0.5f) - sim.playerX
        val dy = (g.y + 0.5f) - sim.playerY
        val dz = (g.z + 0.5f) - sim.playerZ
        if (dx * dx + dy * dy + dz * dz > 2.85f * 2.85f) {
            releaseGrabbedFurniture(silent = false)
        }
    }

    /** Attempts to push the currently grabbed furniture one tile in ([stepX], [stepZ]) when player walks into it. */
    fun tryPushGrabbed(stepX: Int, stepZ: Int): Boolean {
        val g = grabbedCoord ?: return false
        if (grabStepCooldown > 0f) return false
        if (abs(stepX) + abs(stepZ) != 1) return false
        val nx = g.x + stepX
        val ny = g.y
        val nz = g.z + stepZ
        return relocateGrabbedTile(g.x, g.y, g.z, nx, ny, nz)
    }

    /** Attempts to pull the currently grabbed furniture into the cell the player just vacated. */
    fun onPlayerSteppedCell(oldCellX: Int, oldCellY: Int, oldCellZ: Int, newCellX: Int, newCellY: Int, newCellZ: Int): Boolean {
        val g = grabbedCoord ?: return false
        if (grabStepCooldown > 0f) return false
        if (oldCellX == newCellX && oldCellZ == newCellZ) return false
        if (abs(g.y - oldCellY) > 1) return false
        // Only pull if grabbed furniture is orthogonally adjacent to old cell and not the new cell
        val manhattanOld = abs(g.x - oldCellX) + abs(g.z - oldCellZ)
        if (manhattanOld != 1) return false
        if (g.x == newCellX && g.z == newCellZ) return false
        return relocateGrabbedTile(g.x, g.y, g.z, oldCellX, g.y, oldCellZ)
    }

    private fun relocateGrabbedTile(sx: Int, sy: Int, sz: Int, dx: Int, dy: Int, dz: Int): Boolean {
        if (!sim.world.inBounds(sx, sy, sz) || !sim.world.inBounds(dx, dy, dz)) return false
        val bid = sim.world.getBlock(sx, sy, sz)
        if (bid != grabbedBlockId) {
            releaseGrabbedFurniture(silent = true)
            return false
        }
        val spec = com.example.game.core.CddaMovableFurnitureRules.specFor(bid) ?: return false
        if (!isReplaceableAir(sim.world.getBlock(dx, dy, dz))) return false
        if (!sim.world.inBounds(dx, dy - 1, dz) || !BlockRegistry.isSolid(sim.world.getBlock(dx, dy - 1, dz))) return false
        if (ContainerCoord(dx, dy, dz) in sim.ghostBlueprints) return false
        if (overlapsPlayer(dx, dy, dz)) return false

        val contentsKg = contentsWeightKgAt(sx, sy, sz)
        val oldPacked = GrowthNode.packCoord(sx, sy, sz)
        val newPacked = GrowthNode.packCoord(dx, dy, dz)
        val oldState = sim.blockStates.remove(oldPacked)
        if (oldState != null && oldState != 0) sim.blockStates[newPacked] = oldState else sim.blockStates.remove(newPacked)
        val inv = sim.chestInventories.remove(oldPacked)
        if (inv != null) sim.chestInventories[newPacked] = inv
        if (sim.activeChestCoord == oldPacked) sim.activeChestCoord = newPacked

        val prevDmg = sim.blockDamage.remove(ContainerCoord(sx, sy, sz))
        if (prevDmg != null) sim.blockDamage[ContainerCoord(dx, dy, dz)] = prevDmg

        sim.world.setBlock(sx, sy, sz, BlockId.AIR)
        sim.world.setBlock(dx, dy, dz, bid)

        grabbedCoord = ContainerCoord(dx, dy, dz)
        grabbedWeightKg = spec.baseWeightKg + contentsKg
        grabStepCooldown = com.example.game.core.CddaMovableFurnitureRules.stepCooldownSeconds(
            spec = spec,
            contentsWeightKg = contentsKg,
            playerStrength = sim.playerStrength,
            cddaSpeed = sim.cddaSpeed,
        )
        sim.audio.playHit(SoundKind.WOOD)
        sim.spawnBlockParticles(dx + 0.5f, dy + 0.12f, dz + 0.5f, BlockRegistry.get(bid).sideTile, 4, 0f)
        sim.cddaSurvival.addExertion(1.2f)
        sim.stamina = (sim.stamina - (1.4f + grabbedWeightKg * 0.04f)).coerceAtLeast(0f)
        sim.zombieAndStealthSystem.emitNoise(dx + 0.5f, dy + 0.5f, dz + 0.5f, spec.scrapeNoiseDb)
        sim.saveDirty = true
        return true
    }

    fun facingLabel(facing: Int): String = when (facing and 0x3) {
        BlockOrientation.FACING_WEST -> "W"
        BlockOrientation.FACING_NORTH -> "N"
        BlockOrientation.FACING_EAST -> "E"
        else -> "S"
    }

    fun enterPlacement(blueprintId: String) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val bp = CddaFurnitureCatalog.findById(blueprintId) ?: return
        val (_, _, _) = sim.getEyePosition()
        val (dx, _, dz) = sim.getLookDirection()
        sim.activeBlueprintId = bp.id
        sim.blueprintFacing = BlockOrientation.facingTowardPlayer(dx, dz, sim.yaw)
        updatePlacementPreview()
        sim.showToast("Blueprint Mode: ${bp.name} — aim & tap PLACE", bp.accentHex)
        sim.pushHudSnapshot()
    }

    fun rotatePlacement() {
        if (sim.activeBlueprintId == null) return
        sim.blueprintFacing = (sim.blueprintFacing + 1) and 0x3
        updatePlacementPreview()
        sim.audio.playPlace()
        sim.pushHudSnapshot()
    }

    fun exitPlacement() {
        if (sim.activeBlueprintId == null && sim.blueprintPlacementPreview == null) return
        sim.activeBlueprintId = null
        sim.blueprintPlacementPreview = null
        sim.pushHudSnapshot()
    }

    fun placementHudState(): BlueprintPlacementHudState? {
        val bpId = sim.activeBlueprintId ?: return null
        val bp = CddaFurnitureCatalog.findById(bpId) ?: return null
        val prev = sim.blueprintPlacementPreview
        return BlueprintPlacementHudState(
            blueprintId = bp.id,
            name = bp.name,
            valid = prev?.valid ?: false,
            invalidReason = prev?.invalidReason ?: "Aim at open floor",
            facingLabel = facingLabel(sim.blueprintFacing),
        )
    }

    fun updatePlacementPreview() {
        val bpId = sim.activeBlueprintId
        if (bpId == null || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            sim.blueprintPlacementPreview = null
            return
        }
        val bp = CddaFurnitureCatalog.findById(bpId)
        if (bp == null) {
            sim.activeBlueprintId = null
            sim.blueprintPlacementPreview = null
            return
        }

        val hit = sim.targetHit
        var tx: Int
        var ty: Int
        var tz: Int
        if (hit != null) {
            val hitBlock = sim.world.getBlock(hit.x, hit.y, hit.z)
            val replaceFlora = hitBlock == BlockId.SHORT_GRASS ||
                hitBlock == BlockId.FERN ||
                hitBlock == BlockId.WILD_GRASS_TUFT
            tx = if (replaceFlora) hit.x else hit.x + hit.nx
            ty = if (replaceFlora) hit.y else hit.y + hit.ny
            tz = if (replaceFlora) hit.z else hit.z + hit.nz
        } else {
            val (dx, _, dz) = sim.getLookDirection()
            val horizLen = sqrt(dx * dx + dz * dz).coerceAtLeast(0.001f)
            tx = floor(sim.playerX + (dx / horizLen) * 1.1f).toInt()
            tz = floor(sim.playerZ + (dz / horizLen) * 1.1f).toInt()
            ty = floor(sim.playerY).toInt()
            // Snap gently to standing floor within +/-1 block
            if (!BlockRegistry.isSolid(sim.world.getBlock(tx, ty - 1, tz)) &&
                BlockRegistry.isSolid(sim.world.getBlock(tx, ty - 2, tz))
            ) {
                ty -= 1
            }
        }

        val (valid, reason) = validateBlueprintCell(bp, tx, ty, tz)
        sim.blueprintPlacementPreview = BlueprintPlacementPreview(
            blueprintId = bp.id,
            x = tx,
            y = ty,
            z = tz,
            facing = sim.blueprintFacing,
            valid = valid,
            invalidReason = reason,
        )
    }

    private fun isReplaceableAir(blockId: Byte): Boolean =
        blockId == BlockId.AIR ||
            blockId == BlockId.SHORT_GRASS ||
            blockId == BlockId.FERN ||
            blockId == BlockId.WILD_GRASS_TUFT

    private fun overlapsPlayer(x: Int, y: Int, z: Int): Boolean {
        val hw = 0.28f
        val pH = if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT - 0.06f
        return sim.playerX + hw > x && sim.playerX - hw < x + 1f &&
            sim.playerY + pH > y && sim.playerY + 0.04f < y + 1f &&
            sim.playerZ + hw > z && sim.playerZ - hw < z + 1f
    }

    fun validateBlueprintCell(bp: FurnitureBlueprint, x: Int, y: Int, z: Int): Pair<Boolean, String> {
        if (!sim.world.inBounds(x, y, z)) return false to "Out of world bounds"
        if (!sim.isBlockWithinCloseReach(x, y, z)) return false to "Move closer to place blueprint"
        val cur = sim.world.getBlock(x, y, z)
        if (!isReplaceableAir(cur)) return false to "Space occupied"
        if (ContainerCoord(x, y, z) in sim.ghostBlueprints) return false to "Blueprint already here"
        if (overlapsPlayer(x, y, z)) return false to "Step back from target tile"
        val hasFloor = sim.world.inBounds(x, y - 1, z) && BlockRegistry.isSolid(sim.world.getBlock(x, y - 1, z))
        if (bp.supportRule == FurnitureSupportRule.FLOOR) {
            if (!hasFloor) return false to "Needs solid floor below"
        } else {
            val hasFrame = hasFloor ||
                (sim.world.inBounds(x + 1, y, z) && BlockRegistry.isSolid(sim.world.getBlock(x + 1, y, z))) ||
                (sim.world.inBounds(x - 1, y, z) && BlockRegistry.isSolid(sim.world.getBlock(x - 1, y, z))) ||
                (sim.world.inBounds(x, y, z + 1) && BlockRegistry.isSolid(sim.world.getBlock(x, y, z + 1))) ||
                (sim.world.inBounds(x, y, z - 1) && BlockRegistry.isSolid(sim.world.getBlock(x, y, z - 1))) ||
                (sim.world.inBounds(x, y + 1, z) && BlockRegistry.isSolid(sim.world.getBlock(x, y + 1, z)))
            if (!hasFrame) return false to "Needs wall frame or floor"
        }
        return true to ""
    }

    fun placeGhostBlueprint(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        updatePlacementPreview()
        val prev = sim.blueprintPlacementPreview ?: return false
        val bp = CddaFurnitureCatalog.findById(prev.blueprintId) ?: return false
        if (!prev.valid) {
            sim.showToast(prev.invalidReason.ifBlank { "Cannot place blueprint here" }, 0xFFEF4444)
            return false
        }
        if (sim.ghostBlueprints.size >= CddaFurnitureCatalog.MAX_PLACED_GHOSTS) {
            val firstKey = sim.ghostBlueprints.keys.firstOrNull()
            if (firstKey != null) sim.ghostBlueprints.remove(firstKey)
        }
        val coord = ContainerCoord(prev.x, prev.y, prev.z)
        sim.ghostBlueprints[coord] = PlacedGhostBlueprint(
            x = prev.x,
            y = prev.y,
            z = prev.z,
            blueprintId = bp.id,
            facing = prev.facing,
        )
        sim.activeBlueprintId = null
        sim.blueprintPlacementPreview = null
        sim.audio.playPlace()
        sim.swingProgress = 0.7f
        sim.showToast("Placed ${bp.name} blueprint — aim & tap BUILD", bp.accentHex)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun clearGhostBlueprint(x: Int, y: Int, z: Int): Boolean {
        val removed = sim.ghostBlueprints.remove(ContainerCoord(x, y, z)) ?: return false
        val bp = CddaFurnitureCatalog.findById(removed.blueprintId)
        sim.audio.playHit(SoundKind.WOOD)
        sim.showToast("Cleared ${bp?.name ?: "blueprint"}", 0xFF94A3B8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun findTargetedGhost(maxReach: Float = GameSimulation.CDDA_INTERACT_RAY_REACH): PlacedGhostBlueprint? {
        if (sim.ghostBlueprints.isEmpty() || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return null
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        val maxDist = (sim.targetHit?.distance ?: maxReach).coerceAtMost(maxReach)
        var t = 0.35f
        while (t <= maxDist) {
            val wx = floor(ox + dx * t).toInt()
            val wy = floor(oy + dy * t).toInt()
            val wz = floor(oz + dz * t).toInt()
            val ghost = sim.ghostBlueprints[ContainerCoord(wx, wy, wz)]
            if (ghost != null && sim.isBlockWithinCloseReach(wx, wy, wz)) return ghost
            t += 0.14f
        }
        return null
    }

    fun startBuildGhost(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        val ghost = sim.ghostBlueprints[ContainerCoord(x, y, z)] ?: return false
        val bp = CddaFurnitureCatalog.findById(ghost.blueprintId) ?: return false

        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.showToast("Move closer to build ${bp.name}", 0xFFF59E0B)
            return false
        }
        if (!isReplaceableAir(sim.world.getBlock(x, y, z))) {
            sim.showToast("Clear obstacles before building ${bp.name}", 0xFFEF4444)
            return false
        }
        if (overlapsPlayer(x, y, z)) {
            sim.showToast("Step out of the blueprint space first", 0xFFF59E0B)
            return false
        }
        if (!CddaFurnitureCatalog.hasToolQuality(sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, bp.toolQuality)) {
            sim.showToast("Need ${bp.toolQuality.label} tool in pack or within 4.5m", 0xFFEF4444)
            return false
        }
        if (!CddaFurnitureCatalog.canAffordWithGround(sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, bp.ingredients)) {
            val missing = bp.ingredients.firstOrNull {
                CddaFurnitureCatalog.countItemWithGround(sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, it.itemId) < it.count
            }
            val missMsg = if (missing != null) {
                val have = CddaFurnitureCatalog.countItemWithGround(sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, missing.itemId)
                "Need ${missing.count}× ${ItemRegistry.nameOf(missing.itemId)} (have $have)"
            } else {
                "Missing materials for ${bp.name}"
            }
            sim.showToast(missMsg, 0xFFEF4444)
            return false
        }

        val consumed = CddaFurnitureCatalog.deductWithGround(
            sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, bp.ingredients,
        )
        val bonuses = computeStationBonuses()
        val benchSuccess = bonuses.craftSuccessBonus(CddaCraftTab.BUILD, bp.skillSpec.skill, sim.skills.getLevel(bp.skillSpec.skill))
        val preview = SkillActionResolver.preview(bp.skillSpec, sim.skills, successBonus = benchSuccess)
        val profPenalty = if (preview.missingProficiencies.isNotEmpty()) 1.15f else 1.0f
        sim.refreshCddaMovementStats()
        val rawSec = bp.buildSeconds * profPenalty * bonuses.craftDurationMultiplier(CddaCraftTab.BUILD, bp.skillSpec.skill)
        val duration = CddaMovementAndTime.scaleDurationForSpeed(rawSec, sim.cddaSpeed).coerceAtLeast(0.8f)

        sim.activeCraft = ActiveCraftState(
            recipeId = "build_${bp.id}",
            station = CraftStation.WORKBENCH,
            ingredients = consumed,
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.BUILD_FURNITURE,
            labelOverride = "Building ${bp.name}",
            targetX = x,
            targetY = y,
            targetZ = z,
            targetBlockId = bp.blockId,
            blueprintId = bp.id,
            facing = ghost.facing,
            nextImpactElapsed = 0.55f,
        )
        sim.audio.playHit(SoundKind.WOOD)
        sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, bp.noiseDb)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    fun finishBuildGhost(active: ActiveCraftState) {
        val bp = CddaFurnitureCatalog.findById(active.blueprintId) ?: run {
            sim.pushHudSnapshot()
            return
        }
        val bx = active.targetX
        val by = active.targetY
        val bz = active.targetZ
        sim.ghostBlueprints.remove(ContainerCoord(bx, by, bz))
        if (!sim.world.inBounds(bx, by, bz) || !isReplaceableAir(sim.world.getBlock(bx, by, bz))) {
            // Unexpectedly blocked while building — refund consumed materials
            refundRecipeDrops(active.ingredients, bx, by, bz)
            sim.showToast("${bp.name} build blocked — materials returned", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }

        val packed = GrowthNode.packCoord(bx, by, bz)
        val state = BlockOrientation.withFacing(0, active.facing)
        if (BlockId.isDoorBlock(bp.blockId)) {
            if (!sim.world.inBounds(bx, by + 1, bz) || !isReplaceableAir(sim.world.getBlock(bx, by + 1, bz))) {
                refundRecipeDrops(active.ingredients, bx, by, bz)
                sim.showToast("${bp.name} needs 2 blocks headroom — materials returned", 0xFFF59E0B)
                sim.pushHudSnapshot()
                return
            }
            sim.world.setBlock(bx, by, bz, bp.blockId)
            sim.world.setBlock(bx, by + 1, bz, bp.blockId)
            sim.redstoneAndUtilitySystem.syncDoorState(bx, by, bz, state)
            sim.blockDamageSystem.clearDamage(bx, by, bz)
            sim.blockDamageSystem.clearDamage(bx, by + 1, bz)
        } else {
            if (state != 0) sim.blockStates[packed] = state else sim.blockStates.remove(packed)
            sim.world.setBlock(bx, by, bz, bp.blockId)
            sim.blockDamageSystem.clearDamage(bx, by, bz)
        }
        if (bp.containerSlots > 0) {
            sim.chestInventories[packed] = Array(bp.containerSlots) { InventorySlot() }
        }

        val def = BlockRegistry.get(bp.blockId)
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 12, def.emissive)
        sim.audio.playPlace()
        sim.zombieAndStealthSystem.emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, bp.noiseDb)
        sim.cddaSurvival.addExertion(1.5f)
        if (bp.toolQuality != com.example.game.core.FurnitureToolQuality.NONE) {
            val accepted = bp.toolQuality.acceptedItemIds
            val hasDurable = sim.slots.any { it.itemId in accepted && !com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(it.itemId) }
            if (!hasDurable) {
                val primSlot = if (sim.slots[sim.selectedHotbarIndex].itemId in accepted &&
                    com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(sim.slots[sim.selectedHotbarIndex].itemId)
                ) {
                    sim.selectedHotbarIndex
                } else {
                    sim.slots.indexOfFirst { it.itemId in accepted && com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(it.itemId) }
                }
                if (primSlot >= 0) {
                    sim.consumePrimitiveToolUse(primSlot)
                }
            }
        }

        val skillRes = sim.adjustSkillXp(bp.skillSpec.skill, bp.skillSpec.successSkillXp, announce = false)
        val mastered = ArrayList<String>()
        for (prof in bp.skillSpec.requiredProficiencies) {
            val pRes = sim.adjustProficiencyXp(prof, bp.skillSpec.successProfXp, announce = false)
            if (pRes.newlyMastered) mastered += prof.label
        }
        val extra = buildString {
            if (skillRes.leveledUp) append(" · ${bp.skillSpec.skill.label} Lv.${skillRes.newLevel}!")
            if (mastered.isNotEmpty()) append(" · Mastered ${mastered.joinToString(", ")}!")
        }
        if (skillRes.leveledUp || mastered.isNotEmpty()) sim.audio.playLevelUp()
        sim.showToast("Built ${bp.name} (+${skillRes.delta} ${bp.skillSpec.skill.label} XP)$extra", bp.accentHex)
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun startDeconstructFurniture(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        val target = com.example.game.core.CddaBlockDestructionRules.unifiedDeconstructTargetFor(bid) ?: return false
        if (BlockId.isCddaContainer(bid) &&
            com.example.game.core.CddaLockSystem.isLocked(sim.world.worldSeed, x, y, z, bid, sim.unlockedContainers)
        ) {
            sim.showToast("${target.name} is locked — unlock or crack it before dismantling", 0xFFF59E0B)
            return false
        }
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.showToast("Move closer to dismantle ${target.name}", 0xFFF59E0B)
            return false
        }
        if (!CddaFurnitureCatalog.hasToolQuality(sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, target.toolQuality)) {
            sim.showToast("Need ${target.toolQuality.label} tool to dismantle ${target.name}", 0xFFEF4444)
            return false
        }

        sim.refreshCddaMovementStats()
        val duration = com.example.game.core.CddaBlockDestructionRules.resolvedDeconstructSeconds(
            target = target,
            skills = sim.skills,
            cddaSpeed = sim.cddaSpeed,
        )
        sim.activeCraft = ActiveCraftState(
            recipeId = "decon_${target.id}",
            station = CraftStation.WORKBENCH,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.DECONSTRUCT_FURNITURE,
            labelOverride = "Dismantling ${target.name}",
            targetX = x,
            targetY = y,
            targetZ = z,
            targetBlockId = bid,
            blueprintId = target.id,
            nextImpactElapsed = 0.55f,
        )
        sim.audio.playHit(BlockRegistry.get(bid).sound)
        sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, target.noiseDb * 0.75f)
        sim.pushHudSnapshot()
        return true
    }

    fun finishDeconstructFurniture(active: ActiveCraftState) {
        val bx = active.targetX
        val by = active.targetY
        val bz = active.targetZ
        val bid = active.targetBlockId
        val target = com.example.game.core.CddaBlockDestructionRules.unifiedDeconstructTargetFor(bid, active.blueprintId)
        if (!sim.world.inBounds(bx, by, bz) || sim.world.getBlock(bx, by, bz) != bid || target == null) {
            sim.pushHudSnapshot()
            return
        }
        val packed = GrowthNode.packCoord(bx, by, bz)
        if (BlockId.isPlayerStorageBlock(bid) || bid == BlockId.CHEST) {
            sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, bx, by, bz)
        }
        if (target.isLootContainer || BlockId.isCddaContainer(bid)) {
            val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
            val special = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, bx, bz).special
            val intactLoot = com.example.game.core.CddaLootTables.rollPoiLoot(bid, district, special, sim.rng)
            for (d in intactLoot) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.70f, bz + 0.5f, d.itemId, d.count)
            }
        }

        sim.world.setBlock(bx, by, bz, BlockId.AIR)
        sim.blockStates.remove(packed)
        sim.growthNodes.remove(packed)
        sim.signTexts.remove(packed)
        sim.blockDamageSystem.clearDamage(bx, by, bz)
        if (BlockId.isDoorBlock(bid)) {
            sim.redstoneAndUtilitySystem.removePairedDoorHalf(bx, by, bz, bid)
        }
        val def = BlockRegistry.get(bid)
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 10, def.emissive)
        sim.audio.playBreak(def.sound)
        sim.zombieAndStealthSystem.emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, target.noiseDb)
        sim.cddaSurvival.addExertion(1.0f)

        // Apply light 1-durability tool wear on the matching tool in inventory (far gentler than brute-force bashing)
        applyLightDeconstructToolWear(target.toolQuality)

        // Recover intact structural materials
        val fixedDrops = target.fixedDrops
        if (fixedDrops != null) {
            for (drop in fixedDrops) {
                if (drop.count > 0) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.65f, bz + 0.5f, drop.itemId, drop.count)
                }
            }
        } else {
            val intactMats = com.example.game.core.CddaLootTables.dismantleDropsFor(bid, sim.rng)
            for (drop in intactMats) {
                if (drop.count > 0) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.65f, bz + 0.5f, drop.itemId, drop.count)
                }
            }
        }

        sim.worldInteractionSystem.resolveSupportCascade(listOf(Triple(bx, by, bz)))
        sim.reconcileWaterFlow(allowResumeExpand = true)

        val xp = sim.adjustSkillXp(target.skill, target.skillXp.coerceAtLeast(8), announce = false)
        val mastered = ArrayList<String>()
        for (prof in target.proficiencies) {
            val pRes = sim.adjustProficiencyXp(prof, target.profXp.coerceAtLeast(5), announce = false)
            if (pRes.newlyMastered) mastered += prof.label
        }
        if (xp.leveledUp || mastered.isNotEmpty()) sim.audio.playLevelUp()
        val extra = buildString {
            if (xp.leveledUp) append(" · ${target.skill.label} Lv.${xp.newLevel}!")
            if (mastered.isNotEmpty()) append(" · Mastered ${mastered.joinToString(", ")}!")
        }
        sim.showToast("Dismantled ${target.name} — recovered materials (+${xp.delta} ${target.skill.label} XP)$extra", target.accentHex)
        sim.refreshCddaMovementStats()
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun applyLightDeconstructToolWear(quality: com.example.game.core.FurnitureToolQuality) {
        if (quality == com.example.game.core.FurnitureToolQuality.NONE) return
        val accepted = quality.acceptedItemIds
        val packLimit = CddaFurnitureCatalog.PACK_SLOT_COUNT.coerceAtMost(sim.slots.size)
        val sel = sim.selectedHotbarIndex
        val slotIdx = when {
            sel in 0 until packLimit && sim.slots[sel].itemId in accepted -> sel
            else -> {
                val durableIdx = (0 until packLimit).firstOrNull { idx ->
                    val id = sim.slots[idx].itemId
                    id in accepted && !com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(id)
                }
                durableIdx ?: (0 until packLimit).firstOrNull { idx -> sim.slots[idx].itemId in accepted } ?: -1
            }
        }
        if (slotIdx >= 0) {
            sim.tier5Handler.applyToolWearInSlot(slotIdx, ticks = 1)
        }
    }

    fun findDragDestination(bx: Int, by: Int, bz: Int): Pair<Int, Int>? {
        val offsets = arrayOf(
            intArrayOf(1, 0),
            intArrayOf(-1, 0),
            intArrayOf(0, 1),
            intArrayOf(0, -1),
        )
        // Prefer pulling toward player if player stands >=1.3 blocks away along that direction, else pushing away
        val vxToPlayer = sim.playerX - (bx + 0.5f)
        val vzToPlayer = sim.playerZ - (bz + 0.5f)
        val sorted = offsets.sortedByDescending { off ->
            val nx = bx + off[0]
            val nz = bz + off[1]
            val distFromPlayerSq = (nx + 0.5f - sim.playerX) * (nx + 0.5f - sim.playerX) +
                (nz + 0.5f - sim.playerZ) * (nz + 0.5f - sim.playerZ)
            val pullDot = off[0] * vxToPlayer + off[1] * vzToPlayer
            if (overlapsPlayer(nx, by, nz)) -100f
            else pullDot + (distFromPlayerSq * 0.1f)
        }
        for (off in sorted) {
            val nx = bx + off[0]
            val nz = bz + off[1]
            if (!sim.world.inBounds(nx, by, nz)) continue
            if (!isReplaceableAir(sim.world.getBlock(nx, by, nz))) continue
            if (sim.world.inBounds(nx, by + 1, nz) && BlockRegistry.isSolid(sim.world.getBlock(nx, by + 1, nz))) continue
            if (!sim.world.inBounds(nx, by - 1, nz) || !BlockRegistry.isSolid(sim.world.getBlock(nx, by - 1, nz))) continue
            if (ContainerCoord(nx, by, nz) in sim.ghostBlueprints) continue
            if (overlapsPlayer(nx, by, nz)) continue
            return nx to nz
        }
        return null
    }

    private fun worldMovableFurnitureInfo(bid: Byte): Pair<String, Float>? = when (bid) {
        BlockId.SUPPLY_CRATE -> "Supply Crate" to 1.4f
        BlockId.STORE_SHELF -> "Store Shelf" to 1.8f
        BlockId.PARK_BENCH -> "Park Bench" to 1.5f
        else -> null
    }

    fun startDragFurniture(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.activeCraft != null) {
            sim.showToast("Finish or cancel current action first", 0xFFF59E0B)
            return false
        }
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        val bp = CddaFurnitureCatalog.blueprintForBlock(bid)
        val worldMovable = if (bp == null) worldMovableFurnitureInfo(bid) else null
        val furnName = bp?.name ?: worldMovable?.first ?: return false
        val baseDrag = bp?.dragSeconds ?: worldMovable?.second ?: run {
            sim.showToast("$furnName is anchored in place", 0xFFF59E0B)
            return false
        }
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.showToast("Move closer to drag $furnName", 0xFFF59E0B)
            return false
        }
        val dest = findDragDestination(x, y, z) ?: run {
            sim.showToast("No open adjacent floor tile to drag $furnName", 0xFFF59E0B)
            return false
        }

        sim.refreshCddaMovementStats()
        val duration = CddaMovementAndTime.scaleDurationForSpeed(baseDrag, sim.cddaSpeed).coerceAtLeast(0.6f)
        sim.activeCraft = ActiveCraftState(
            recipeId = "drag_${bp?.id ?: (bid.toInt() and 0xFF)}",
            station = CraftStation.INVENTORY,
            ingredients = emptyList(),
            elapsed = 0f,
            duration = duration,
            actionKind = TimedActionKind.DRAG_FURNITURE,
            labelOverride = "Dragging $furnName",
            targetX = x,
            targetY = y,
            targetZ = z,
            targetBlockId = bid,
            blueprintId = bp?.id ?: "",
            destX = dest.first,
            destY = y,
            destZ = dest.second,
            nextImpactElapsed = 0.55f,
        )
        sim.audio.playHit(SoundKind.WOOD)
        sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, 24f)
        sim.pushHudSnapshot()
        return true
    }

    fun finishDragFurniture(active: ActiveCraftState) {
        val sx = active.targetX
        val sy = active.targetY
        val sz = active.targetZ
        val dx = active.destX
        val dy = active.destY
        val dz = active.destZ
        val bid = active.targetBlockId
        val bp = CddaFurnitureCatalog.blueprintForBlock(bid) ?: CddaFurnitureCatalog.findById(active.blueprintId)
        if (!sim.world.inBounds(sx, sy, sz) || !sim.world.inBounds(dx, dy, dz) ||
            sim.world.getBlock(sx, sy, sz) != bid || !isReplaceableAir(sim.world.getBlock(dx, dy, dz))
        ) {
            sim.showToast("Could not move ${bp?.name ?: "furniture"} — path blocked", 0xFFF59E0B)
            sim.pushHudSnapshot()
            return
        }

        val oldPacked = GrowthNode.packCoord(sx, sy, sz)
        val newPacked = GrowthNode.packCoord(dx, dy, dz)
        val oldState = sim.blockStates.remove(oldPacked)
        if (oldState != null && oldState != 0) sim.blockStates[newPacked] = oldState else sim.blockStates.remove(newPacked)
        val inv = sim.chestInventories.remove(oldPacked)
        if (inv != null) sim.chestInventories[newPacked] = inv
        if (sim.activeChestCoord == oldPacked) sim.activeChestCoord = newPacked

        sim.blockDamageSystem.clearDamage(sx, sy, sz)
        sim.blockDamageSystem.clearDamage(dx, dy, dz)
        sim.world.setBlock(sx, sy, sz, BlockId.AIR)
        sim.world.setBlock(dx, dy, dz, bid)

        sim.audio.playPlace()
        sim.cddaSurvival.addExertion(2.0f)
        sim.zombieAndStealthSystem.emitNoise(dx + 0.5f, dy + 0.5f, dz + 0.5f, 22f)
        sim.showToast("Moved ${bp?.name ?: "furniture"}", bp?.accentHex ?: 0xFF34D399L)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun toggleReinforcedDoor(x: Int, y: Int, z: Int) {
        if (!sim.world.inBounds(x, y, z) || sim.world.getBlock(x, y, z) != BlockId.REINFORCED_DOOR) return
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to operate door")
            return
        }
        val baseY = sim.redstoneAndUtilitySystem.doorBaseY(x, y, z)
        val packed = GrowthNode.packCoord(x, baseY, z)
        if (com.example.game.core.ContainerCoord(x, baseY, z) in sim.lockedDownDoors ||
            com.example.game.core.ContainerCoord(x, baseY + 1, z) in sim.lockedDownDoors
        ) {
            sim.audio.playLeverClick()
            sim.showToast("Door sealed by terminal lockdown", 0xFFEF4444)
            return
        }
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
        val wasLatched = BlockOrientation.isDoorLatchedBit(cur)
        val next = if (wasLatched) {
            // Unlatch and swing open
            (cur and BlockOrientation.DOOR_LATCH_BIT.inv()) or BlockOrientation.DOOR_OPEN_BIT
        } else {
            cur xor BlockOrientation.DOOR_OPEN_BIT
        }
        sim.redstoneAndUtilitySystem.syncDoorState(x, baseY, z, next)
        sim.audio.playDoorToggle()
        if (wasLatched) sim.showToast("Unlatched & opened Reinforced Door", 0xFFEA8C55)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Pries timber barricade planks off a 2-block-tall door, yielding planks/nails with a tool or kindling by hand. */
    fun pryDoorBarricade(x: Int, y: Int, z: Int): Boolean {
        if (!sim.world.inBounds(x, y, z)) return false
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to pry barricade")
            return false
        }
        val bid = sim.world.getBlock(x, y, z)
        if (!BlockId.isDoorBlock(bid)) return false
        val baseY = sim.redstoneAndUtilitySystem.doorBaseY(x, y, z)
        val packed = GrowthNode.packCoord(x, baseY, z)
        val cur = sim.blockStates[packed] ?: sim.world.getBlockState(x, baseY, z)
        if (!BlockOrientation.isDoorBarricadedBit(cur)) return false
        val next = BlockOrientation.withDoorBarricaded(cur, false)
        sim.redstoneAndUtilitySystem.syncDoorState(x, baseY, z, next)
        val heldId = sim.slots.getOrNull(sim.selectedHotbarIndex)?.itemId ?: 0
        val hasPryTool = heldId == ItemId.CROWBAR ||
            heldId == ItemId.REINFORCED_CROWBAR ||
            heldId == ItemId.SCRAP_AXE ||
            heldId == ItemId.WRENCH ||
            com.example.game.core.ItemRegistry.get(heldId)?.toolType == com.example.game.core.ToolType.AXE
        if (hasPryTool) {
            sim.spawnLootDrop(x + 0.5f, baseY + 0.55f, z + 0.5f, ItemId.WOOD_PLANK, 2)
            sim.spawnLootDrop(x + 0.5f, baseY + 0.55f, z + 0.5f, ItemId.NAILS, 2)
        } else {
            sim.spawnLootDrop(x + 0.5f, baseY + 0.55f, z + 0.5f, ItemId.KINDLING, 2)
        }
        sim.spawnBlockParticles(x + 0.5f, baseY + 0.9f, z + 0.5f, com.example.game.core.CddaTileId.BENCH_WOOD, 10, 0f)
        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
        sim.zombieAndStealthSystem.emitNoise(x + 0.5f, baseY + 0.5f, z + 0.5f, 32f)
        val stillLocked = BlockOrientation.isDoorLockedBit(next)
        sim.showToast(
            if (stillLocked) "Pried off barricade — door is still locked" else "Pried off barricade planks",
            if (stillLocked) 0xFFF59E0B else 0xFF34D399,
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    /** Clears a door's lock bit across both lower and upper halves while preserving facing, open, latch, and barricade flags. */
    fun unlockDoor(x: Int, y: Int, z: Int): Boolean {
        if (!sim.world.inBounds(x, y, z)) return false
        val bid = sim.world.getBlock(x, y, z)
        if (!BlockId.isDoorBlock(bid)) return false
        val baseY = sim.redstoneAndUtilitySystem.doorBaseY(x, y, z)
        val packed = GrowthNode.packCoord(x, baseY, z)
        val cur = sim.blockStates[packed] ?: sim.world.getBlockState(x, baseY, z)
        if (!BlockOrientation.isDoorLockedBit(cur)) return false
        sim.redstoneAndUtilitySystem.syncDoorState(x, baseY, z, BlockOrientation.withDoorLocked(cur, false))
        sim.saveDirty = true
        return true
    }

    fun toggleDoorLatch(x: Int, y: Int, z: Int) {
        if (!sim.world.inBounds(x, y, z)) return
        if (!sim.isBlockInteractable(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to latch door")
            return
        }
        val bid = sim.world.getBlock(x, y, z)
        if (!BlockId.isDoorBlock(bid)) return
        val baseY = sim.redstoneAndUtilitySystem.doorBaseY(x, y, z)
        if (com.example.game.core.ContainerCoord(x, baseY, z) in sim.lockedDownDoors ||
            com.example.game.core.ContainerCoord(x, baseY + 1, z) in sim.lockedDownDoors
        ) {
            sim.audio.playLeverClick()
            sim.showToast("Door sealed by terminal lockdown", 0xFFEF4444)
            return
        }
        val packed = GrowthNode.packCoord(x, baseY, z)
        val cur = sim.blockStates[packed] ?: sim.world.getBlockState(x, baseY, z)
        if (BlockOrientation.isDoorBarricadedBit(cur) || BlockOrientation.isDoorLockedBit(cur)) {
            sim.audio.playLeverClick()
            sim.showToast("Door is already secured", 0xFFF59E0B)
            return
        }
        val nextLatched = !BlockOrientation.isDoorLatchedBit(cur)
        sim.redstoneAndUtilitySystem.syncDoorState(x, baseY, z, BlockOrientation.withDoorLatched(cur, nextLatched))
        sim.audio.playLeverClick()
        sim.showToast(
            if (nextLatched) "Door closed & latched!" else "Door unlatched",
            if (nextLatched) 0xFF34D399 else 0xFF94A3B8,
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    /** Toggles an intact/cracked window glass block between open view and opaque closed curtain. */
    fun toggleWindowCurtain(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || !sim.world.inBounds(x, y, z)) return false
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to operate curtain")
            return false
        }
        val bid = sim.world.getBlock(x, y, z)
        val packed = GrowthNode.packCoord(x, y, z)
        when (bid) {
            BlockId.CRACKED_GLASS, BlockId.VOID_GLASS, BlockId.SOLAR_GLASS -> {
                val glassCode = when (bid) {
                    BlockId.VOID_GLASS -> 1
                    BlockId.SOLAR_GLASS -> 2
                    else -> 0
                }
                val fromWinX = (x + 0.5f) - sim.playerX
                val fromWinZ = (z + 0.5f) - sim.playerZ
                val playerFacing = BlockOrientation.facingTowardPlayer(fromWinX, fromWinZ, sim.yaw)
                val curtainFacing = BlockOrientation.resolveWindowWallFacing(sim.world, x, y, z, playerFacing)
                sim.blockStates[packed] = BlockOrientation.withFacing(glassCode, curtainFacing)
                sim.world.setBlock(x, y, z, BlockId.WINDOW_CURTAIN_CLOSED)
                sim.audio.playPlace()
                sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, 10f)
                sim.showToast("Closed window curtain — sightlines & light blocked", 0xFF38BDF8)
                sim.saveDirty = true
                sim.pushHudSnapshot()
                return true
            }
            BlockId.WINDOW_CURTAIN_CLOSED -> {
                val state = sim.blockStates.remove(packed) ?: 0
                val restoreBlock = when (state and 3) {
                    1 -> BlockId.VOID_GLASS
                    2 -> BlockId.SOLAR_GLASS
                    else -> BlockId.CRACKED_GLASS
                }
                sim.world.setBlock(x, y, z, restoreBlock)
                sim.audio.playPlace()
                sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, 10f)
                sim.showToast("Opened window curtain", 0xFF94A3B8)
                sim.saveDirty = true
                sim.pushHudSnapshot()
                return true
            }
            else -> return false
        }
    }

    /** Computes all valid safe tactical peek camera offsets around corners, doorways, or stair shafts without moving collider. */
    fun computePeekCandidates(): List<Pair<Triple<Float, Float, Float>, String>> {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return emptyList()
        val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
        val fwdX = kotlin.math.sin(yawRad)
        val fwdZ = -kotlin.math.cos(yawRad)
        val rightX = -fwdZ
        val rightZ = fwdX
        val eyeBaseY = sim.playerY + if (sim.input.isSneaking) GameSimulation.CROUCH_EYE_OFFSET else GameSimulation.STAND_EYE_OFFSET

        fun isPassableForCamera(wx: Float, wy: Float, wz: Float): Boolean {
            val bx = floor(wx).toInt()
            val by = floor(wy).toInt()
            val bz = floor(wz).toInt()
            if (!sim.world.inBounds(bx, by, bz)) return false
            val bid = sim.world.getBlock(bx, by, bz)
            if (BlockId.isDoorBlock(bid)) return sim.redstoneAndUtilitySystem.isDoorOpen(bx, by, bz)
            return !BlockRegistry.isOpaque(bid)
        }

        val out = ArrayList<Pair<Triple<Float, Float, Float>, String>>(4)
        // 1. Stair/manhole shaft directly ahead (peek down or up a level safely)
        val aheadX = sim.playerX + fwdX * 0.95f
        val aheadZ = sim.playerZ + fwdZ * 0.95f
        val aheadBx = floor(aheadX).toInt()
        val aheadBz = floor(aheadZ).toInt()
        val footY = floor(sim.playerY).toInt()
        if (sim.world.inBounds(aheadBx, footY - 1, aheadBz)) {
            val belowAhead = sim.world.getBlock(aheadBx, footY - 1, aheadBz)
            if (!BlockRegistry.isSolid(belowAhead) && isPassableForCamera(aheadX, eyeBaseY - 0.55f, aheadZ)) {
                out += Triple(fwdX * 0.85f, -0.55f, fwdZ * 0.85f) to "Peeking Down"
            }
        }
        if (sim.world.inBounds(aheadBx, footY + 2, aheadBz)) {
            val aboveAhead = sim.world.getBlock(aheadBx, footY + 2, aheadBz)
            val blockAhead = sim.world.getBlock(aheadBx, footY, aheadBz)
            val isStairOrLadder = blockAhead == BlockId.LADDER || BlockMechanics.isStairBlock(blockAhead)
            if (isStairOrLadder && !BlockRegistry.isOpaque(aboveAhead) && isPassableForCamera(aheadX, eyeBaseY + 0.72f, aheadZ)) {
                out += Triple(fwdX * 0.72f, 0.72f, fwdZ * 0.72f) to "Peeking Up"
            }
        }
        // 2. Left/right corner & doorway lean (keeps physical player body hidden behind cover)
        val lateralCandidates = listOf(
            Triple(rightX * 0.90f, 0f, rightZ * 0.90f) to "Peeking Right",
            Triple(-rightX * 0.90f, 0f, -rightZ * 0.90f) to "Peeking Left",
            Triple(fwdX * 0.72f, 0.25f, fwdZ * 0.72f) to "Peeking Over",
        )
        for (cand in lateralCandidates) {
            val (ox, oy, oz) = cand.first
            if (isPassableForCamera(sim.playerX + ox, eyeBaseY + oy, sim.playerZ + oz)) {
                out += cand
            }
        }
        return out
    }

    /** Computes a safe tactical peek camera offset around a corner or down/up a stair shaft without moving collider. */
    fun computeBestPeekVector(): Pair<Triple<Float, Float, Float>, String>? =
        computePeekCandidates().firstOrNull()

    fun canPeekHere(): Boolean = sim.peekDirLabel != null || computeBestPeekVector() != null

    fun togglePeek(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        val candidates = computePeekCandidates()
        if (sim.peekDirLabel != null) {
            val curIdx = candidates.indexOfFirst { it.second == sim.peekDirLabel }
            if (curIdx >= 0 && curIdx + 1 < candidates.size) {
                val (vec, label) = candidates[curIdx + 1]
                sim.peekOffsetX = vec.first
                sim.peekOffsetY = vec.second
                sim.peekOffsetZ = vec.third
                sim.peekDirLabel = label
                sim.showToast("$label (body stays hidden in cover)", 0xFF38BDF8)
                sim.pushHudSnapshot()
                return true
            }
            cancelPeek(silent = false)
            return false
        }
        val best = candidates.firstOrNull()
        if (best == null) {
            sim.showToast("No open sightline to peek around here", 0xFFF59E0B)
            return false
        }
        val (vec, label) = best
        sim.peekOffsetX = vec.first
        sim.peekOffsetY = vec.second
        sim.peekOffsetZ = vec.third
        sim.peekDirLabel = label
        sim.showToast("$label (body stays hidden in cover)", 0xFF38BDF8)
        sim.pushHudSnapshot()
        return true
    }

    fun cancelPeek(silent: Boolean = true) {
        if (sim.peekDirLabel == null && sim.peekOffsetX == 0f && sim.peekOffsetY == 0f && sim.peekOffsetZ == 0f) return
        sim.peekOffsetX = 0f
        sim.peekOffsetY = 0f
        sim.peekOffsetZ = 0f
        sim.peekDirLabel = null
        if (!silent) {
            sim.showToast("Pulled back from peek", 0xFF94A3B8)
        }
        sim.pushHudSnapshot()
    }

    /**
     * Quietly presses an ear to a closed door for ~1 second to detect nearby zombies on the far side.
     * Emits zero noise and reports count, proximity, and distinctive vocal/movement cues.
     */
    fun listenAtDoor(bx: Int, by: Int, bz: Int): String? {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return null
        if (!sim.world.inBounds(bx, by, bz)) return null
        val bid = sim.world.getBlock(bx, by, bz)
        if (!BlockId.isDoorBlock(bid)) return null
        val baseY = sim.redstoneAndUtilitySystem.doorBaseY(bx, by, bz)
        if (sim.redstoneAndUtilitySystem.isDoorOpen(bx, baseY, bz)) {
            sim.showToast("Door is already open", 0xFF94A3B8)
            return null
        }
        if (!sim.isBlockWithinCloseReach(bx, baseY, bz)) {
            sim.notifyTooFarToInteract("Move closer to listen at the door")
            return null
        }

        val doorCenterX = bx + 0.5f
        val doorCenterZ = bz + 0.5f
        // Vector pointing from player through the door into the room beyond
        var throughX = doorCenterX - sim.playerX
        var throughZ = doorCenterZ - sim.playerZ
        val throughLen = kotlin.math.sqrt(throughX * throughX + throughZ * throughZ).coerceAtLeast(0.01f)
        throughX /= throughLen
        throughZ /= throughLen

        val hearingRadius = 8.5f
        var detectedCount = 0
        var nearestDist = Float.POSITIVE_INFINITY
        var hasHeavy = false
        var hasRaspy = false
        var hasShrill = false
        for (z in sim.zombieAndStealthSystem.zombies) {
            if (z.hp <= 0f) continue
            val dy = kotlin.math.abs(z.y - baseY.toFloat())
            if (dy > 2.6f) continue
            val dx = z.x - doorCenterX
            val dz = z.z - doorCenterZ
            val dist = kotlin.math.sqrt(dx * dx + dz * dz)
            if (dist > hearingRadius) continue
            // Count zombies on the far side of the door plane (or right against the door)
            val sideDot = dx * throughX + dz * throughZ
            if (sideDot < -0.35f) continue
            detectedCount++
            if (dist < nearestDist) nearestDist = dist
            when (z.variant) {
                com.example.game.core.ZombieVariant.BRUTE,
                com.example.game.core.ZombieVariant.HULK -> hasHeavy = true
                com.example.game.core.ZombieVariant.SMOKER -> hasRaspy = true
                com.example.game.core.ZombieVariant.SCREAMER -> hasShrill = true
                else -> Unit
            }
        }

        val readout = when {
            detectedCount == 0 -> "Quiet beyond the door — no movement heard."
            else -> {
                val proximity = when {
                    nearestDist <= 2.4f -> "right behind the door"
                    nearestDist <= 5.2f -> "close inside"
                    else -> "further inside"
                }
                val cues = buildList {
                    if (hasShrill) add("shrill chattering")
                    if (hasRaspy) add("wet raspy wheezing")
                    if (hasHeavy) add("heavy thudding")
                    if (isEmpty()) add(if (detectedCount == 1) "soft shuffling" else "multiple shuffling footsteps")
                }.joinToString(", ")
                "You hear $cues $proximity (~$detectedCount ${if (detectedCount == 1) "zombie" else "zombies"})."
            }
        }

        val listenSec = com.example.game.core.CddaMovementAndTime.scaleDurationForSpeed(1.0f, sim.cddaSpeed)
        sim.advanceCddaTime(listenSec)
        sim.lastDoorListenReadout = readout
        val color = when {
            detectedCount == 0 -> 0xFF34D399
            nearestDist <= 2.4f || hasShrill || hasHeavy -> 0xFFEF4444
            else -> 0xFFF59E0B
        }
        sim.showToast(readout, color)
        sim.pushHudSnapshot()
        return readout
    }

    fun spawnSmashedFurnitureDrops(x: Int, y: Int, z: Int, blockId: Byte) {
        val packed = GrowthNode.packCoord(x, y, z)
        if (BlockId.isPlayerStorageBlock(blockId)) {
            sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, x, y, z)
        }
        val bp = CddaFurnitureCatalog.blueprintForBlock(blockId) ?: return
        for (drop in bp.smashedDrops) {
            if (drop.count > 0) {
                sim.spawnLootDrop(x + 0.5f, y + 0.7f, z + 0.5f, drop.itemId, drop.count)
            }
        }
        sim.zombieAndStealthSystem.emitNoise(x + 0.5f, y + 0.5f, z + 0.5f, 48f)
    }

    fun computeStationBonuses(): FurnitureStationBonuses {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return FurnitureStationBonuses()
        val px = sim.playerX
        val py = sim.playerY
        val pz = sim.playerZ
        val cx = floor(px).toInt()
        val cy = floor(py).toInt()
        val cz = floor(pz).toInt()
        var nearWorkbench = false
        var nearTable = false
        var nearBookshelf = false
        var nearStove = false
        var nearCot = false
        for (dy in -2..2) {
            val y = cy + dy
            for (dz in -5..5) {
                for (dx in -5..5) {
                    val x = cx + dx
                    val z = cz + dz
                    if (!sim.world.inBounds(x, y, z)) continue
                    val bid = sim.world.getBlock(x, y, z)
                    if (bid == BlockId.AIR) continue
                    val dSq = (x + 0.5f - px) * (x + 0.5f - px) +
                        (y + 0.5f - py) * (y + 0.5f - py) +
                        (z + 0.5f - pz) * (z + 0.5f - pz)
                    when (bid) {
                        BlockId.IMPROVISED_WORKBENCH -> if (dSq <= 16f) nearWorkbench = true
                        BlockId.WOODEN_TABLE -> if (dSq <= 9.5f) nearTable = true
                        BlockId.CDDA_BOOKSHELF -> if (dSq <= 25f) nearBookshelf = true
                        BlockId.WOOD_STOVE -> if (dSq <= 25f) nearStove = true
                        BlockId.CANVAS_COT -> if (dSq <= 12.25f) nearCot = true
                    }
                }
            }
        }
        return FurnitureStationBonuses(
            nearWorkbench = nearWorkbench,
            nearWoodenTable = nearTable,
            nearBookshelf = nearBookshelf,
            nearWoodStove = nearStove,
            nearCanvasCot = nearCot,
        )
    }

    fun isNearBookshelf(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        return computeStationBonuses().nearBookshelf
    }

    fun isNearCanvasCot(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        return computeStationBonuses().nearCanvasCot
    }

    fun computeTargetedFurnitureHud(): TargetedFurnitureHudState? {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || sim.activeBlueprintId != null) return null
        val ghost = findTargetedGhost()
        if (ghost != null) {
            val bp = CddaFurnitureCatalog.findById(ghost.blueprintId)
            return TargetedFurnitureHudState(
                x = ghost.x,
                y = ghost.y,
                z = ghost.z,
                name = "${bp?.name ?: "Blueprint"} (Ghost)",
                isGhost = true,
                toolHint = bp?.toolQuality?.label ?: "",
            )
        }
        val hit = sim.targetHit ?: return null
        if (!sim.isBlockWithinCloseReach(hit.x, hit.y, hit.z)) return null
        val bid = sim.world.getBlock(hit.x, hit.y, hit.z)
        val bp = CddaFurnitureCatalog.blueprintForBlock(bid)
        val worldMovable = if (bp == null) worldMovableFurnitureInfo(bid) else null
        val movableSpec = com.example.game.core.CddaMovableFurnitureRules.specFor(bid)
        val decon = com.example.game.core.CddaBlockDestructionRules.unifiedDeconstructTargetFor(bid)
        if (bp == null && worldMovable == null && movableSpec == null && decon == null) return null

        val isLockedContainer = BlockId.isCddaContainer(bid) &&
            com.example.game.core.CddaLockSystem.isLocked(sim.world.worldSeed, hit.x, hit.y, hit.z, bid, sim.unlockedContainers)
        val canDeconstruct = decon != null && !isLockedContainer
        val canDrag = (bp?.isMovable == true || worldMovable != null) && findDragDestination(hit.x, hit.y, hit.z) != null
        val isDoor = BlockId.isDoorBlock(bid)
        val isGrabbedTarget = grabbedCoord == ContainerCoord(hit.x, hit.y, hit.z)
        val grabContentsKg = if (movableSpec != null) contentsWeightKgAt(hit.x, hit.y, hit.z) else 0f
        val grabTotalKg = (movableSpec?.baseWeightKg ?: 0f) + grabContentsKg
        val canGrab = movableSpec != null
        val grabBlocked = if (movableSpec != null && !isGrabbedTarget &&
            !com.example.game.core.CddaMovableFurnitureRules.canGrab(movableSpec, grabContentsKg, sim.playerStrength)
        ) {
            val reqStr = com.example.game.core.CddaMovableFurnitureRules.requiredStrength(movableSpec, grabContentsKg)
            "Need STR $reqStr"
        } else {
            ""
        }
        if (!canDeconstruct && !canDrag && !canGrab && !isDoor) return null

        val state = sim.blockStates[GrowthNode.packCoord(hit.x, hit.y, hit.z)] ?: 0
        val hasDeconTool = decon != null && CddaFurnitureCatalog.hasToolQuality(
            sim.slots, sim.drops, sim.playerX, sim.playerY, sim.playerZ, decon.toolQuality,
        )
        val durationLabel = if (decon != null && canDeconstruct) {
            val sec = com.example.game.core.CddaBlockDestructionRules.resolvedDeconstructSeconds(
                target = decon,
                skills = sim.skills,
                cddaSpeed = sim.cddaSpeed,
            )
            com.example.game.core.CddaBlockDestructionRules.formatDurationShort(sec)
        } else {
            ""
        }
        val toolHint = decon?.toolQuality?.label ?: if (canGrab) "Push/Pull" else if (canDrag) "Drag" else ""
        val blockedReason = if (canDeconstruct && !hasDeconTool) {
            "Need ${decon.toolQuality.label}"
        } else {
            ""
        }
        return TargetedFurnitureHudState(
            x = hit.x,
            y = hit.y,
            z = hit.z,
            name = bp?.name ?: movableSpec?.name ?: decon?.name ?: worldMovable?.first ?: BlockRegistry.get(bid).name,
            isGhost = false,
            canDeconstruct = canDeconstruct,
            canDrag = canDrag,
            isDoor = isDoor,
            isDoorLatched = isDoor && BlockOrientation.isDoorLatchedBit(state),
            toolHint = toolHint,
            deconstructDurationLabel = durationLabel,
            hasDeconstructTool = hasDeconTool,
            deconstructBlockedReason = blockedReason,
            canGrab = canGrab,
            isGrabbed = isGrabbedTarget,
            grabBlockedReason = grabBlocked,
            grabWeightKg = grabTotalKg,
        )
    }

    private fun distSqToBlock(x: Int, y: Int, z: Int): Float {
        val dx = (x + 0.5f) - sim.playerX
        val dy = (y + 0.5f) - sim.playerY
        val dz = (z + 0.5f) - sim.playerZ
        return dx * dx + dy * dy + dz * dz
    }

    private fun refundRecipeDrops(ingredients: List<com.example.game.core.RecipeIngredient>, x: Int, y: Int, z: Int) {
        for (ing in ingredients) {
            if (ing.count <= 0 || ing.itemId == 0) continue
            val added = sim.addCddaItem(ing.itemId, ing.count)
            if (added < ing.count) {
                sim.spawnLootDrop(x + 0.5f, y + 0.7f, z + 0.5f, ing.itemId, ing.count - added)
            }
        }
    }
}
