package com.example.game.sim

import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.ContextActionKind
import com.example.game.core.ContextActionPrompt
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.RecipeIngredient
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.TouchInputMath
import com.example.game.core.WorldGrid
import kotlin.math.sqrt

/**
 * Owns crosshair & tap-to-interact raycasting, block mining/breaking, block & fluid placement,
 * air-bridging, food/milk/item use, context prompts, and End Portal socketing/entry.
 */
internal class WorldInteractionSystem(private val sim: GameSimulation) {
    private var breakingX = 0
    private var breakingY = -99
    private var breakingZ = 0
    private var placeHoldTimer = 0f

    fun resetTimers() {
        breakingX = 0
        breakingY = -99
        breakingZ = 0
        placeHoldTimer = 0f
    }

    fun updateRaycastAndActions(dt: Float) {
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        sim.targetHit = sim.world.raycast(ox, oy, oz, dx, dy, dz, 5.6f)
        val heldPlace = ItemRegistry.get(sim.slots[sim.selectedHotbarIndex].itemId)?.placeBlockId ?: BlockId.AIR
        sim.bridgePreviewTarget = if (sim.targetHit == null && sim.input.isSneaking && heldPlace != BlockId.AIR) {
            BlockMechanics.findAdjacentAirBridgeTarget(
                sim.world, ox, oy, oz, dx, dy, dz,
                sim.playerX, sim.playerY, sim.playerZ, GameSimulation.CROUCH_HEIGHT,
            )
        } else null

        val tapNdc = sim.input.pointerTapRay
        if (tapNdc != null) {
            sim.input.pointerTapRay = null
            val (ro, rd) = TouchInputMath.unprojectNdcRay(sim.renderInvVp, tapNdc.first, tapNdc.second)
            val tapCrystal = sim.combatAndAiSystem.findDragonCrystalInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val tapBoss = sim.combatAndAiSystem.findBossInMeleeCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val tapDragon = sim.combatAndAiSystem.findDragonInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val tapAnimal = sim.combatAndAiSystem.findAnimalInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
            val held = sim.slots[sim.selectedHotbarIndex]
            val animalInteract = tapAnimal != null && held.itemId in listOf(
                ItemId.BUCKET_EMPTY, ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE,
            )
            when {
                tapCrystal != null -> sim.combatAndAiSystem.smashDragonCrystal(tapCrystal)
                tapBoss != null -> sim.combatAndAiSystem.strikeBoss(tapBoss)
                tapDragon != null -> sim.combatAndAiSystem.strikeDragon(tapDragon)
                animalInteract -> handlePlaceOrUse(
                    ro[0], ro[1], ro[2], rd[0], rd[1], rd[2],
                    sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f),
                )
                tapAnimal != null -> sim.combatAndAiSystem.strikeAnimal(tapAnimal)
                else -> {
                    val tapHit = sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f)
                    if (tapHit != null) {
                        sim.targetHit = tapHit
                        handlePlaceOrUse(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], tapHit)
                    } else {
                        handlePlaceOrUse(ox, oy, oz, dx, dy, dz, null)
                    }
                }
            }
        }

        if (sim.input.placeQueued) {
            sim.input.placeQueued = false
            placeHoldTimer = GameSimulation.PLACE_REPEAT_INTERVAL
            handlePlaceOrUse(ox, oy, oz, dx, dy, dz, sim.targetHit)
        } else if (sim.input.isPlacing) {
            placeHoldTimer -= dt
            if (placeHoldTimer <= 0f) {
                placeHoldTimer = GameSimulation.PLACE_REPEAT_INTERVAL
                handlePlaceOrUse(ox, oy, oz, dx, dy, dz, sim.targetHit)
            }
        } else {
            placeHoldTimer = 0f
        }

        val ptrMining = sim.input.pointerMineActive
        val mox: Float
        val moy: Float
        val moz: Float
        val mdx: Float
        val mdy: Float
        val mdz: Float
        if (ptrMining) {
            val (ro, rd) = TouchInputMath.unprojectNdcRay(sim.renderInvVp, sim.input.pointerMineNdcX, sim.input.pointerMineNdcY)
            sim.targetHit = sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f)
            mox = ro[0]; moy = ro[1]; moz = ro[2]
            mdx = rd[0]; mdy = rd[1]; mdz = rd[2]
        } else {
            mox = ox; moy = oy; moz = oz
            mdx = dx; mdy = dy; mdz = dz
        }

        val hitBoss = sim.combatAndAiSystem.findBossInMeleeCone(mox, moy, moz, mdx, mdy, mdz)
        val hitCrystal = sim.combatAndAiSystem.findDragonCrystalInCone(mox, moy, moz, mdx, mdy, mdz)
        val hitDragon = sim.combatAndAiSystem.findDragonInCone(mox, moy, moz, mdx, mdy, mdz)
        val hitAnimal = sim.combatAndAiSystem.findAnimalInCone(mox, moy, moz, mdx, mdy, mdz)

        if (sim.input.attackQueued) {
            sim.input.attackQueued = false
            when {
                hitCrystal != null -> sim.combatAndAiSystem.smashDragonCrystal(hitCrystal)
                hitBoss != null -> sim.combatAndAiSystem.strikeBoss(hitBoss)
                hitDragon != null -> sim.combatAndAiSystem.strikeDragon(hitDragon)
                hitAnimal != null -> sim.combatAndAiSystem.strikeAnimal(hitAnimal)
                else -> {
                    sim.swingProgress = 1f
                    sim.audio.playSword()
                }
            }
        }

        if (sim.input.isMining || ptrMining) {
            if (hitCrystal != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.smashDragonCrystal(hitCrystal); sim.breakProgress = 0f; return }
            if (hitBoss != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.strikeBoss(hitBoss); sim.breakProgress = 0f; return }
            if (hitDragon != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.strikeDragon(hitDragon); sim.breakProgress = 0f; return }

            val hit = sim.targetHit
            if (hit == null) {
                sim.breakProgress = 0f
                return
            }
            val blockId = sim.world.getBlock(hit.x, hit.y, hit.z)
            if (blockId == BlockId.AIR || blockId == BlockId.BEDROCK || blockId == BlockId.ALTAR_PEDESTAL ||
                blockId == BlockId.PORTAL_FRAME || blockId == BlockId.PORTAL_VORTEX || blockId == BlockId.DRAGON_EGG
            ) {
                sim.breakProgress = 0f
                return
            }
            if (hit.x != breakingX || hit.y != breakingY || hit.z != breakingZ) {
                breakingX = hit.x; breakingY = hit.y; breakingZ = hit.z
                sim.breakProgress = 0f
            }
            if (sim.swingProgress <= 0.1f) sim.swingProgress = 1f
            val def = BlockRegistry.get(blockId)
            val heldDef = ItemRegistry.get(sim.slots[sim.selectedHotbarIndex].itemId)
            val heldToolType = heldDef?.toolType ?: ToolType.NONE
            val heldToolTier = heldDef?.toolTier ?: ToolTier.HAND
            val sufficient = BlockMechanics.isToolSufficient(def, heldToolType, heldToolTier)
            val speed = when {
                BlockRegistry.isLeafBlock(blockId) && heldToolType == ToolType.SHEARS -> 12.0f
                blockId == BlockId.BAMBOO && (heldToolType == ToolType.AXE || heldToolType == ToolType.SWORD) -> heldToolTier.speedMult
                !sufficient -> 0.42f
                heldDef != null && heldToolType == def.preferredTool && heldToolType != ToolType.NONE -> heldToolTier.speedMult
                heldDef != null && heldToolType == ToolType.PICKAXE && def.preferredTool == ToolType.NONE -> 1.3f
                else -> 1.0f
            }
            sim.breakProgress += (dt * speed) / def.hardness.coerceAtLeast(0.25f)
            sim.miningHitSoundTimer -= dt
            if (sim.miningHitSoundTimer <= 0f) {
                sim.miningHitSoundTimer = 0.24f
                sim.audio.playHit(def.sound)
                sim.spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 3, def.emissive)
            }
            if (sim.breakProgress >= 1f) {
                sim.breakProgress = 0f
                finishBreakBlock(hit.x, hit.y, hit.z, blockId)
            }
        } else {
            sim.breakProgress = (sim.breakProgress - dt * 3f).coerceAtLeast(0f)
        }
    }

    fun handleContextAction() {
        val prompt = computeContextPrompt() ?: return
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        when (prompt.kind) {
            ContextActionKind.MILK_COW, ContextActionKind.FEED_ANIMAL -> handlePlaceOrUse(ox, oy, oz, dx, dy, dz, sim.targetHit)
            ContextActionKind.SUMMON_ALTAR -> {
                val orbSlot = sim.slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
                if (orbSlot != null) sim.combatAndAiSystem.handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
            }
            ContextActionKind.SOCKET_EYE -> handleSocketEnderEye()
            ContextActionKind.ENTER_PORTAL -> handleEnterEndPortal()
            ContextActionKind.PLACE_ON_FACE -> handlePlaceOrUse(ox, oy, oz, dx, dy, dz, sim.targetHit)
            ContextActionKind.NONE -> Unit
        }
    }

    fun computeContextPrompt(): ContextActionPrompt? {
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val heldPlaceBlockId = ItemRegistry.get(heldId)?.placeBlockId ?: BlockId.AIR
        val hit = sim.targetHit
        if (hit != null && BlockMechanics.shouldBypassInteract(sim.input.isSneaking, sim.world.getBlock(hit.x, hit.y, hit.z), heldPlaceBlockId)) {
            return ContextActionPrompt(ContextActionKind.PLACE_ON_FACE, "PLACE ON FACE")
        }
        val nearAnimal = sim.combatAndAiSystem.findAnimalInCone(ox, oy, oz, dx, dy, dz)
        if (nearAnimal != null) {
            if (heldId == ItemId.BUCKET_EMPTY && nearAnimal.kind == AnimalKind.COW) {
                return ContextActionPrompt(ContextActionKind.MILK_COW, "MILK COW")
            }
            if (heldId in listOf(ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE)) {
                return ContextActionPrompt(ContextActionKind.FEED_ANIMAL, "FEED ${nearAnimal.kind.displayName.uppercase()}")
            }
        }
        val portalDist = sqrt(
            (sim.playerX - 0.5f) * (sim.playerX - 0.5f) + (sim.playerZ - (WorldGrid.PORTAL_Z + 0.5f)) * (sim.playerZ - (WorldGrid.PORTAL_Z + 0.5f)),
        )
        if (sim.portalUnlocked && portalDist < 4.5f) {
            if (sim.portalActive && sim.activeDragon == null) {
                return ContextActionPrompt(ContextActionKind.ENTER_PORTAL, "ENTER PORTAL")
            }
            if (!sim.portalActive && InventoryOps.countOf(sim.slots, ItemId.ENDER_EYE) > 0) {
                return ContextActionPrompt(ContextActionKind.SOCKET_EYE, "SOCKET EYE")
            }
        }
        val altarDist = sqrt(
            (sim.playerX - 0.5f) * (sim.playerX - 0.5f) + (sim.playerZ - (WorldGrid.ALTAR_Z + 0.5f)) * (sim.playerZ - (WorldGrid.ALTAR_Z + 0.5f)),
        )
        if (altarDist < 4.5f && sim.activeBoss == null && sim.activeDragon == null) {
            if (sim.slots.any { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }) {
                return ContextActionPrompt(ContextActionKind.SUMMON_ALTAR, "SUMMON BOSS")
            }
        }
        return null
    }

    fun finishBreakBlock(bx: Int, by: Int, bz: Int, blockId: Byte) {
        val def = BlockRegistry.get(blockId)
        sim.audio.playBreak(def.sound)
        sim.screenShake = 0.22f
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 14, def.emissive)

        val held = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        if (heldDef != null && heldDef.toolTier != ToolTier.HAND && heldDef.toolType != ToolType.NONE && held.durability > 0) {
            val nd = held.durability - 1
            sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                sim.showToast("${heldDef.name} broke!", 0xFFEF4444)
                InventorySlot()
            } else held.copy(durability = nd)
        }

        val isCore = (bx == WorldGrid.CORE_X && by == WorldGrid.CORE_Y && bz == WorldGrid.CORE_Z)
        var replaceBlock = BlockId.AIR

        if (blockId == BlockId.BONUS_CHEST) {
            sim.audio.playChest()
            val chestLoot = ProgressionRegistry.rollChestLoot(sim.phaseIndex, sim.rng)
            for (reward in chestLoot) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.9f, bz + 0.5f, reward.itemId, reward.count)
            }
            sim.addXp(def.xpDrop)
            sim.showToast("Milestone Chest opened!", 0xFFFBBF24)
        } else {
            val outcome = BlockMechanics.resolveBlockHarvest(
                blockId = blockId,
                toolType = heldDef?.toolType ?: ToolType.NONE,
                toolTier = heldDef?.toolTier ?: ToolTier.HAND,
                enchant = held.enchant,
                rng = sim.rng,
            )
            for ((itemId, qty) in outcome.drops) {
                if (qty > 0) sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, itemId, qty)
            }
            if (outcome.xp > 0) sim.addXp(outcome.xp)
            if (outcome.missingToolHint != null) sim.showToast(outcome.missingToolHint, 0xFFF59E0B)
            replaceBlock = outcome.replaceWithBlock
        }

        sim.growthNodes.remove(GrowthNode.packCoord(bx, by, bz))

        if (isCore) {
            sim.blocksMined++
            val newPhase = ProgressionRegistry.phaseForBlocks(sim.blocksMined)
            if (newPhase.index > sim.phaseIndex) {
                sim.phaseIndex = newPhase.index
                sim.audio.playLevelUp()
                sim.showToast("Phase ${sim.phaseIndex + 1}: ${newPhase.name}!", newPhase.accentHex.toLong() and 0xFFFFFFFFL)
                sim.spawnLootDrop(0.5f, 1.3f, 0.5f, ItemId.RELIC_DUST, 2)
                if (sim.phaseIndex >= ProgressionRegistry.END_PHASE_INDEX && !sim.portalUnlocked) {
                    sim.portalUnlocked = true
                    sim.world.buildEndPortalArch(active = false)
                    sim.showToast("End Portal Unlocked! Socket 6 Ender Eyes!", 0xFFA78BFA)
                }
            }
            val animalKind = ProgressionRegistry.rollAnimalSpawn(sim.phaseIndex, sim.rng)
            if (animalKind != null) {
                if (sim.animals.size < GameSimulation.MAX_ANIMALS) {
                    sim.combatAndAiSystem.spawnAnimal(animalKind, 0.5f, 1.15f, 0.5f)
                    sim.showToast("${animalKind.displayName} spawned!", 0xFF4ADE80)
                } else {
                    sim.spawnLootDrop(0.5f, 1.25f, 0.5f, animalKind.interactBonusItemId, 1)
                }
            }
            sim.coreBlockId = ProgressionRegistry.rollCoreBlock(sim.phaseIndex, sim.rng)
            sim.world.setBlock(bx, by, bz, sim.coreBlockId)
            BlockMechanics.trySproutSurfaceFlora(sim.world, sim.rng, sim.waterSources)
        } else {
            sim.world.setBlock(bx, by, bz, replaceBlock)
            if (replaceBlock == BlockId.WATER) {
                sim.registerWaterSource(bx, by, bz)
            } else if (replaceBlock == BlockId.AIR) {
                BlockMechanics.applyGravityAbove(sim.world, bx, by, bz)
            }
            sim.reconcileWaterFlow(allowResumeExpand = true)
        }
        sim.saveDirty = true
    }

    fun tryDrinkMilkBucket(): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.MILK_BUCKET) return false
        val def = ItemRegistry.get(ItemId.MILK_BUCKET) ?: return false
        val hadDebuffs = sim.burnTimer > 0f || sim.poisonTimer > 0f || sim.slowTimer > 0f
        sim.clearStatusEffects()
        sim.health = (sim.health + def.healAmount).coerceAtMost(sim.maxHealth)
        sim.hunger = (sim.hunger + def.hungerAmount).coerceAtMost(20f)
        sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
        sim.audio.playPickup()
        sim.showToast(if (hadDebuffs) "Drank Milk — Effects Cleared!" else "Drank ${def.name}", 0xFF34D399)
        sim.saveDirty = true
        return true
    }

    fun handlePlaceOrUse(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        hitOverride: RaycastHit?,
    ) {
        val held = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        val holdingPlaceableBlock = heldDef != null && heldDef.placeBlockId != BlockId.AIR

        // 1. Interact with nearby passive animal (feed/milk) — bypassed when crouched with a block
        val nearAnimal = sim.combatAndAiSystem.findAnimalInCone(ox, oy, oz, dx, dy, dz)
        if (nearAnimal != null && heldDef != null && !(sim.input.isSneaking && holdingPlaceableBlock)) {
            when {
                held.itemId == ItemId.BUCKET_EMPTY && nearAnimal.kind == AnimalKind.COW -> {
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.MILK_BUCKET, 1)
                    sim.audio.playPickup()
                    sim.showToast("Milked Cow!", 0xFFF8FAFC)
                    sim.saveDirty = true
                    return
                }
                held.itemId in listOf(ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE) -> {
                    val nc = held.count - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    nearAnimal.fedTimer = 20f
                    sim.audio.playPickup()
                    sim.spawnBlockParticles(nearAnimal.x, nearAnimal.y + 0.9f, nearAnimal.z, TileId.SWATCH_FIRE, 6, 0.9f)
                    val mate = sim.animals.firstOrNull {
                        it.id != nearAnimal.id && it.kind == nearAnimal.kind && it.fedTimer > 0f &&
                            sqrt((it.x - nearAnimal.x) * (it.x - nearAnimal.x) + (it.z - nearAnimal.z) * (it.z - nearAnimal.z)) < 4.5f
                    }
                    if (mate != null && sim.animals.size < GameSimulation.MAX_ANIMALS) {
                        mate.fedTimer = 0f
                        nearAnimal.fedTimer = 0f
                        sim.combatAndAiSystem.spawnAnimal(nearAnimal.kind, (nearAnimal.x + mate.x) * 0.5f, nearAnimal.y + 0.3f, (nearAnimal.z + mate.z) * 0.5f)
                        sim.showToast("Baby ${nearAnimal.kind.displayName} born!", 0xFF4ADE80)
                    } else {
                        sim.spawnLootDrop(nearAnimal.x, nearAnimal.y + 0.9f, nearAnimal.z, nearAnimal.kind.interactBonusItemId, 1)
                        sim.showToast("Fed ${nearAnimal.kind.displayName}!", 0xFF4ADE80)
                    }
                    sim.saveDirty = true
                    return
                }
            }
        }

        // 2. Ender Eye & Boss Altar Orb activation
        if (held.itemId == ItemId.ENDER_EYE) {
            handleSocketEnderEye()
            return
        }
        if (heldDef != null && heldDef.category == ItemCategory.ORB && heldDef.bossTier >= 0) {
            sim.combatAndAiSystem.handleSummonBoss(heldDef.bossTier)
            return
        }

        // 3. Food & Milk Bucket consumption
        if (held.itemId == ItemId.MILK_BUCKET) {
            tryDrinkMilkBucket()
            return
        }
        if (heldDef != null && heldDef.category == ItemCategory.FOOD) {
            if (sim.health < sim.maxHealth || sim.hunger < 20f) {
                sim.health = (sim.health + heldDef.healAmount).coerceAtMost(sim.maxHealth)
                sim.hunger = (sim.hunger + heldDef.hungerAmount).coerceAtMost(20f)
                val newCount = held.count - 1
                sim.slots[sim.selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
                sim.audio.playPickup()
                sim.showToast("Ate ${heldDef.name}", 0xFF34D399)
                sim.saveDirty = true
            }
            return
        }

        // 4. Bow ranged attack
        if (held.itemId == ItemId.BOW) {
            sim.tryFireBow(ox, oy, oz, dx, dy, dz)
            return
        }

        // 5. Block / Fluid / Seed / Sapling / Bone Meal placement & air-bridging
        val hit = hitOverride
        if (hit == null) {
            if (sim.input.isSneaking && holdingPlaceableBlock) {
                val airTarget = BlockMechanics.findAdjacentAirBridgeTarget(
                    sim.world, ox, oy, oz, dx, dy, dz,
                    sim.playerX, sim.playerY, sim.playerZ, GameSimulation.CROUCH_HEIGHT,
                ) ?: return
                val (ax, ay, az) = airTarget
                if (!WorldGrid.inBounds(ax, ay, az) || sim.world.getBlock(ax, ay, az) != BlockId.AIR) return
                sim.world.setBlock(ax, ay, az, heldDef!!.placeBlockId)
                sim.revertFarmlandBelowIfSolid(ax, ay, az, heldDef.placeBlockId)
                if (BlockRegistry.get(heldDef.placeBlockId).gravity) BlockMechanics.applyGravityAt(sim.world, ax, ay, az)
                sim.reconcileWaterFlow(allowResumeExpand = false)
                val newCount = held.count - 1
                sim.slots[sim.selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
                sim.swingProgress = 1f
                sim.audio.playPlace()
                sim.saveDirty = true
            }
            return
        }

        val hitBlock = sim.world.getBlock(hit.x, hit.y, hit.z)
        val bypassInteractive = BlockMechanics.shouldBypassInteract(sim.input.isSneaking, hitBlock, heldDef?.placeBlockId ?: BlockId.AIR)

        if (!bypassInteractive) {
            when (hitBlock) {
                BlockId.ALTAR_PEDESTAL -> {
                    val orbSlot = sim.slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
                    if (orbSlot != null) {
                        sim.combatAndAiSystem.handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
                    } else {
                        sim.showToast("Craft an Altar Orb to summon a boss!", 0xFFA78BFA)
                    }
                    return
                }
                BlockId.PORTAL_FRAME -> { handleSocketEnderEye(); return }
                BlockId.PORTAL_VORTEX -> { handleEnterEndPortal(); return }
                BlockId.CRAFT_TABLE -> { sim.onRequestOpenCraft(); return }
                BlockId.FURNACE -> { sim.onRequestOpenFurnace(); return }
                BlockId.BONUS_CHEST -> { sim.showToast("Hold Mine to break open Loot Chest!", 0xFFFBBF24); return }
            }
        }
        if (held.itemId == ItemId.FLINT_AND_STEEL) {
            sim.tryIgniteFire(hit.x + hit.nx, hit.y + hit.ny, hit.z + hit.nz)
            return
        }
        if (held.itemId == ItemId.BONE_MEAL) {
            sim.tryApplyBoneMeal(hit.x, hit.y, hit.z)
            return
        }
        if (heldDef?.toolType == ToolType.HOE) {
            sim.tryTillSoil(hit.x, hit.y, hit.z)
            return
        }

        val px = hit.x + hit.nx
        val py = hit.y + hit.ny
        val pz = hit.z + hit.nz
        if (!WorldGrid.inBounds(px, py, pz)) return

        when (held.itemId) {
            ItemId.BUCKET_WATER -> {
                val targetBlock = sim.world.getBlock(px, py, pz)
                val targetPacked = GrowthNode.packCoord(px, py, pz)
                val canPour = targetBlock == BlockId.AIR || targetBlock == BlockId.FIRE ||
                    (targetBlock == BlockId.WATER && targetPacked in sim.flowingWater && targetPacked !in sim.waterSources)
                if (canPour) {
                    sim.world.setBlock(px, py, pz, BlockId.WATER)
                    sim.registerWaterSource(px, py, pz)
                    val cobble = BlockMechanics.applyFluidReaction(sim.world, px, py, pz, BlockId.WATER)
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
                    sim.audio.playPlace()
                    if (cobble > 0) sim.showToast("Water + Lava = Cobblestone!", 0xFF38BDF8)
                    sim.saveDirty = true
                }
                return
            }
            ItemId.BUCKET_LAVA -> {
                if (sim.world.getBlock(px, py, pz) == BlockId.AIR) {
                    sim.world.setBlock(px, py, pz, BlockId.LAVA)
                    val cobble = BlockMechanics.applyFluidReaction(sim.world, px, py, pz, BlockId.LAVA)
                    sim.reconcileWaterFlow(allowResumeExpand = false)
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
                    sim.audio.playPlace()
                    if (cobble > 0) sim.showToast("Lava + Water = Cobblestone!", 0xFFFB923C)
                    sim.saveDirty = true
                }
                return
            }
            ItemId.BUCKET_EMPTY -> {
                val targetBlock = sim.world.getBlock(px, py, pz)
                if (targetBlock == BlockId.WATER) {
                    val targetPacked = GrowthNode.packCoord(px, py, pz)
                    if (targetPacked in sim.flowingWater && targetPacked !in sim.waterSources) {
                        sim.showToast("Scoop from the water source block!", 0xFF38BDF8)
                        return
                    }
                    sim.world.setBlock(px, py, pz, BlockId.AIR)
                    sim.waterSources.remove(targetPacked)
                    sim.sourceWave.remove(targetPacked)
                    sim.reconcileWaterFlow(allowResumeExpand = false)
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_WATER, 1)
                    sim.audio.playPickup()
                    sim.saveDirty = true
                } else if (targetBlock == BlockId.LAVA) {
                    sim.world.setBlock(px, py, pz, BlockId.AIR)
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_LAVA, 1)
                    sim.audio.playPickup()
                    sim.saveDirty = true
                }
                return
            }
            ItemId.WHEAT_SEEDS -> {
                if ((BlockRegistry.isFarmlandBlock(hitBlock) || hitBlock == BlockId.DIRT || hitBlock == BlockId.GRASS) &&
                    sim.world.getBlock(hit.x, hit.y + 1, hit.z) == BlockId.AIR
                ) {
                    sim.world.setBlock(hit.x, hit.y + 1, hit.z, BlockId.WHEAT_0)
                    sim.growthNodes[GrowthNode.packCoord(hit.x, hit.y + 1, hit.z)] = GrowthNode(hit.x, hit.y + 1, hit.z, BlockId.WHEAT_0)
                    sim.dryFarmlandTimers.remove(GrowthNode.packCoord(hit.x, hit.y, hit.z))
                    val nc = held.count - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    sim.audio.playPlace()
                    sim.saveDirty = true
                }
                return
            }
            ItemId.SAPLING_OAK, ItemId.SAPLING_BIRCH, ItemId.SAPLING_SPRUCE, ItemId.SAPLING_JUNGLE, ItemId.SAPLING_MANGROVE,
            ItemId.SAPLING_ACACIA, ItemId.SAPLING_DARK_OAK, ItemId.SAPLING_CHERRY, ItemId.SAPLING_PALE_OAK -> {
                val sapBlock = BlockRegistry.saplingBlockForItem(held.itemId)
                if (sapBlock != null &&
                    (hitBlock == BlockId.GRASS || hitBlock == BlockId.DIRT || hitBlock == BlockId.MOSS || hitBlock == BlockId.SNOW) &&
                    sim.world.getBlock(hit.x, hit.y + 1, hit.z) == BlockId.AIR
                ) {
                    sim.world.setBlock(hit.x, hit.y + 1, hit.z, sapBlock)
                    sim.growthNodes[GrowthNode.packCoord(hit.x, hit.y + 1, hit.z)] = GrowthNode(hit.x, hit.y + 1, hit.z, sapBlock)
                    val nc = held.count - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    sim.audio.playPlace()
                    sim.saveDirty = true
                }
                return
            }
        }

        if (heldDef == null || heldDef.placeBlockId == BlockId.AIR) return
        if (px == WorldGrid.CORE_X && py == WorldGrid.CORE_Y && pz == WorldGrid.CORE_Z) return
        val existingBlock = sim.world.getBlock(px, py, pz)
        if (existingBlock != BlockId.AIR && existingBlock != BlockId.WATER && existingBlock != BlockId.FIRE) return

        val hw = 0.28f
        val pH = if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT - 0.06f
        val overlaps = (sim.playerX + hw > px && sim.playerX - hw < px + 1f &&
            sim.playerY + pH > py && sim.playerY + 0.04f < py + 1f &&
            sim.playerZ + hw > pz && sim.playerZ - hw < pz + 1f)
        if (overlaps) return

        if (heldDef.placeBlockId == BlockId.CACTUS && !BlockMechanics.canPlaceCactus(sim.world, px, py, pz)) {
            sim.showToast("Cactus must be placed on Sand or Cactus!", 0xFF84CC16)
            return
        }
        if (heldDef.placeBlockId == BlockId.SUGAR_CANE && !BlockMechanics.canPlaceSugarCane(sim.world, px, py, pz)) {
            sim.showToast("Sugar Cane needs soil/sand next to Water!", 0xFF84CC16)
            return
        }

        sim.world.setBlock(px, py, pz, heldDef.placeBlockId)
        sim.revertFarmlandBelowIfSolid(px, py, pz, heldDef.placeBlockId)
        if (heldDef.placeBlockId == BlockId.CACTUS ||
            heldDef.placeBlockId == BlockId.SUGAR_CANE ||
            heldDef.placeBlockId == BlockId.BAMBOO ||
            heldDef.placeBlockId == BlockId.KELP
        ) {
            if (sim.canGrowPlantAt(px, py, pz)) {
                sim.growthNodes[GrowthNode.packCoord(px, py, pz)] = GrowthNode(px, py, pz, heldDef.placeBlockId, 0f)
            }
        }
        if (BlockRegistry.get(heldDef.placeBlockId).gravity) BlockMechanics.applyGravityAt(sim.world, px, py, pz)
        sim.reconcileWaterFlow(allowResumeExpand = false)
        val newCount = held.count - 1
        sim.slots[sim.selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
        sim.swingProgress = 1f
        sim.audio.playPlace()
        sim.saveDirty = true
    }

    fun handleSocketEnderEye() {
        if (!sim.portalUnlocked) {
            sim.showToast("Reach Phase 8 (The End) to unlock the End Portal!", 0xFFA78BFA)
            return
        }
        if (sim.portalActive) {
            handleEnterEndPortal()
            return
        }
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.ENDER_EYE, 1)))) {
            sim.showToast("Craft an Ender Eye first!", 0xFFA78BFA)
            return
        }
        sim.portalEyesSocketed = (sim.portalEyesSocketed + 1).coerceAtMost(ProgressionRegistry.END_PORTAL_REQUIRED_EYES)
        sim.audio.playUpgrade()
        sim.spawnBlockParticles(WorldGrid.PORTAL_X + 0.5f, WorldGrid.PORTAL_Y + 1.0f, WorldGrid.PORTAL_Z + 0.5f, TileId.SWATCH_VOID, 20, 1f)
        if (sim.portalEyesSocketed >= ProgressionRegistry.END_PORTAL_REQUIRED_EYES) {
            sim.portalActive = true
            sim.world.buildEndPortalArch(active = true)
            sim.audio.playBossHorn()
            sim.showToast("END PORTAL IGNITED! Enter to face the Dragon!", 0xFFC084FC)
        } else {
            sim.showToast("Ender Eye socketed (${sim.portalEyesSocketed}/6)!", 0xFF14B8A6)
        }
        sim.saveDirty = true
        sim.emitSaveSnapshot()
        sim.pushHudSnapshot()
    }

    fun handleEnterEndPortal() {
        if (!sim.portalActive) {
            sim.showToast("Socket all 6 Ender Eyes first (${sim.portalEyesSocketed}/6).", 0xFFA78BFA)
            return
        }
        if (sim.activeDragon != null) {
            sim.showToast("The Ender Void Dragon is already soaring above!", 0xFFC084FC)
            return
        }
        sim.activeBoss = null
        sim.activeDragon = ActiveDragonState(0.5f, 7.5f, -6f)
        sim.audio.playBossHorn()
        sim.screenShake = 0.7f
        sim.showToast("ENDER VOID DRAGON AWAKENS! Smash the 4 Crystals!", 0xFFC084FC)
        sim.pushHudSnapshot()
    }
}
