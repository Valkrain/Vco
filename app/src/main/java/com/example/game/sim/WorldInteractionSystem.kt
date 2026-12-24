package com.example.game.sim

import com.example.R
import com.example.game.core.AnimalKind
import com.example.game.core.BiomePreviewState
import com.example.game.core.BiomeRegistry
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.ContextActionKind
import com.example.game.core.ContextActionPrompt
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.TouchInputMath
import com.example.game.core.UiText
import com.example.game.core.WorldGrid
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Owns crosshair & tap-to-interact raycasting, block mining/breaking, and context prompts.
 * Delegates block/fluid/item placement, animal interaction, and End Portal actions to
 * [WorldPlacementAndUseHandler].
 */
internal class WorldInteractionSystem(private val sim: GameSimulation) {
    private val placementHandler = WorldPlacementAndUseHandler(sim)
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
        sim.targetHit = sim.world.raycast(ox, oy, oz, dx, dy, dz, 5.6f, includeNonSolid = true)
        val heldItemId = sim.slots[sim.selectedHotbarIndex].itemId
        val heldPlace = ItemRegistry.get(heldItemId)?.placeBlockId ?: BlockId.AIR
        sim.bridgePreviewTarget = if (sim.targetHit == null && sim.input.isSneaking && heldPlace != BlockId.AIR) {
            BlockMechanics.findAdjacentAirBridgeTarget(
                sim.world, ox, oy, oz, dx, dy, dz,
                sim.playerX, sim.playerY, sim.playerZ, GameSimulation.CROUCH_HEIGHT,
            )
        } else null
        sim.biomePreview = computeBiomePreviewNow()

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
                    sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f, includeNonSolid = true),
                )
                tapAnimal != null -> sim.combatAndAiSystem.strikeAnimal(tapAnimal)
                else -> {
                    val tapHit = sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f, includeNonSolid = true)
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
            sim.targetHit = sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], 6.4f, includeNonSolid = true)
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
            val heldId = sim.slots[sim.selectedHotbarIndex].itemId
            when {
                sim.scavengerItemsHandler.isFirearm(heldId) ->
                    sim.scavengerItemsHandler.tryFireGun(heldId, mox, moy, moz, mdx, mdy, mdz)
                heldId == ItemId.FRAG_GRENADE ->
                    sim.scavengerItemsHandler.tryThrowGrenade(mox, moy, moz, mdx, mdy, mdz)
                heldId == ItemId.FLASHLIGHT ->
                    sim.scavengerItemsHandler.tryUseUtilityOrSupply(heldId)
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
            if (blockId == BlockId.AIR || blockId == BlockId.BEDROCK ||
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
                (blockId == BlockId.SHORT_GRASS || blockId == BlockId.FERN || blockId == BlockId.POPPY ||
                    blockId == BlockId.DANDELION || blockId == BlockId.SEAGRASS) && heldToolType == ToolType.SHEARS -> 12.0f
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
        val hit = sim.targetHit
        when (prompt.kind) {
            ContextActionKind.MILK_COW, ContextActionKind.SHEAR_SHEEP, ContextActionKind.FEED_ANIMAL -> handlePlaceOrUse(ox, oy, oz, dx, dy, dz, hit)
            ContextActionKind.SUMMON_ALTAR -> {
                val orbSlot = sim.slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
                if (orbSlot != null) sim.combatAndAiSystem.handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
            }
            ContextActionKind.SOCKET_EYE -> handleSocketEnderEye()
            ContextActionKind.ENTER_PORTAL -> handleEnterEndPortal()
            ContextActionKind.PLACE_ON_FACE -> handlePlaceOrUse(ox, oy, oz, dx, dy, dz, hit)
            ContextActionKind.REEL_FISHING -> sim.redstoneAndUtilitySystem.castOrReelFishingRod(ox, oy, oz, dx, dy, dz)
            ContextActionKind.OPEN_CHEST -> hit?.let { sim.redstoneAndUtilitySystem.openChest(it.x, it.y, it.z) }
            ContextActionKind.EDIT_SIGN -> hit?.let { sim.redstoneAndUtilitySystem.openSign(it.x, it.y, it.z) }
            ContextActionKind.TOGGLE_DOOR -> hit?.let { sim.redstoneAndUtilitySystem.toggleWoodDoor(it.x, it.y, it.z) }
            ContextActionKind.TOGGLE_LEVER -> hit?.let { sim.redstoneAndUtilitySystem.toggleLever(it.x, it.y, it.z) }
            ContextActionKind.CYCLE_JUKEBOX -> hit?.let { sim.redstoneAndUtilitySystem.cycleJukeboxTrack(it.x, it.y, it.z) }
            ContextActionKind.USE_COMPOSTER -> hit?.let { sim.composterSystem.interact(it.x, it.y, it.z) }
            ContextActionKind.NONE -> Unit
        }
    }

    fun computeContextPrompt(): ContextActionPrompt? {
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        if (heldId == ItemId.FISHING_ROD && sim.fishingBobber != null) {
            val biting = (sim.fishingBobber?.biteWindowTimer ?: 0f) > 0f
            return ContextActionPrompt(
                ContextActionKind.REEL_FISHING,
                if (biting) "REEL IN!" else "REEL LINE",
            )
        }
        val heldPlaceBlockId = ItemRegistry.get(heldId)?.placeBlockId ?: BlockId.AIR
        val hit = sim.targetHit
        if (hit != null) {
            val hitBlock = sim.world.getBlock(hit.x, hit.y, hit.z)
            if (BlockMechanics.shouldBypassInteract(sim.input.isSneaking, hitBlock, heldPlaceBlockId)) {
                return ContextActionPrompt(
                    ContextActionKind.PLACE_ON_FACE,
                    UiText.Resource(R.string.prompt_place_on_face, fallback = "PLACE ON FACE"),
                )
            }
            when (hitBlock) {
                BlockId.CHEST -> return ContextActionPrompt(
                    ContextActionKind.OPEN_CHEST,
                    UiText.Resource(R.string.prompt_open_chest, fallback = "OPEN CHEST"),
                )
                BlockId.SIGN -> return ContextActionPrompt(
                    ContextActionKind.EDIT_SIGN,
                    UiText.Resource(R.string.prompt_edit_sign, fallback = "EDIT SIGN"),
                )
                BlockId.WOOD_DOOR -> {
                    val isOpen = sim.redstoneAndUtilitySystem.isDoorOpen(hit.x, hit.y, hit.z)
                    return ContextActionPrompt(
                        ContextActionKind.TOGGLE_DOOR,
                        if (isOpen) {
                            UiText.Resource(R.string.prompt_close_door, fallback = "CLOSE DOOR")
                        } else {
                            UiText.Resource(R.string.prompt_open_door, fallback = "OPEN DOOR")
                        },
                    )
                }
                BlockId.LEVER -> {
                    val isOn = ((sim.blockStates[GrowthNode.packCoord(hit.x, hit.y, hit.z)] ?: 0) and 1) != 0
                    return ContextActionPrompt(
                        ContextActionKind.TOGGLE_LEVER,
                        if (isOn) {
                            UiText.Resource(R.string.prompt_lever_off, fallback = "LEVER OFF")
                        } else {
                            UiText.Resource(R.string.prompt_lever_on, fallback = "LEVER ON")
                        },
                    )
                }
                BlockId.JUKEBOX -> return ContextActionPrompt(
                    ContextActionKind.CYCLE_JUKEBOX,
                    UiText.Resource(R.string.prompt_cycle_music, fallback = "CYCLE MUSIC"),
                )
                BlockId.COMPOSTER -> return sim.composterSystem.contextPromptFor(hit.x, hit.y, hit.z, heldId)
            }
        }
        val nearAnimal = sim.combatAndAiSystem.findAnimalInCone(ox, oy, oz, dx, dy, dz)
        if (nearAnimal != null) {
            if (heldId == ItemId.BUCKET_EMPTY && nearAnimal.kind == AnimalKind.COW && !nearAnimal.isBaby) {
                return ContextActionPrompt(
                    ContextActionKind.MILK_COW,
                    UiText.Resource(R.string.prompt_milk_cow, fallback = "MILK COW"),
                )
            }
            if (heldId == ItemId.SHEARS && nearAnimal.kind == AnimalKind.SHEEP && !nearAnimal.isBaby && !nearAnimal.isSheared) {
                return ContextActionPrompt(
                    ContextActionKind.SHEAR_SHEEP,
                    UiText.Resource(R.string.prompt_shear_sheep, fallback = "SHEAR SHEEP"),
                )
            }
            if (heldId in listOf(ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE)) {
                val animalUpper = if (nearAnimal.isBaby) "BABY ${nearAnimal.kind.displayName.uppercase()}" else nearAnimal.kind.displayName.uppercase()
                return ContextActionPrompt(
                    ContextActionKind.FEED_ANIMAL,
                    UiText.Resource(R.string.prompt_feed_animal, listOf(animalUpper), fallback = "FEED $animalUpper"),
                )
            }
        }
        val portalDist = sqrt(
            (sim.playerX - (sim.world.portalX + 0.5f)) * (sim.playerX - (sim.world.portalX + 0.5f)) +
                (sim.playerZ - (sim.world.portalZ + 0.5f)) * (sim.playerZ - (sim.world.portalZ + 0.5f)),
        )
        if (sim.portalUnlocked && portalDist < 4.5f) {
            if (sim.portalActive && sim.activeDragon == null) {
                return ContextActionPrompt(
                    ContextActionKind.ENTER_PORTAL,
                    UiText.Resource(R.string.prompt_enter_portal, fallback = "ENTER PORTAL"),
                )
            }
            if (!sim.portalActive && InventoryOps.countOf(sim.slots, ItemId.ENDER_EYE) > 0) {
                return ContextActionPrompt(
                    ContextActionKind.SOCKET_EYE,
                    UiText.Resource(R.string.prompt_socket_eye, fallback = "SOCKET EYE"),
                )
            }
        }
        val nearestAltar = sim.findNearestAltarCoord()
        val altarDist = if (nearestAltar != null) {
            val adx = sim.playerX - (nearestAltar.first + 0.5f)
            val ady = (sim.playerY + 0.5f) - (nearestAltar.second + 0.5f)
            val adz = sim.playerZ - (nearestAltar.third + 0.5f)
            sqrt(adx * adx + ady * ady + adz * adz)
        } else Float.POSITIVE_INFINITY
        if (altarDist < 4.5f && sim.activeBoss == null && sim.activeDragon == null) {
            if (sim.slots.any { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }) {
                return ContextActionPrompt(
                    ContextActionKind.SUMMON_ALTAR,
                    UiText.Resource(R.string.prompt_summon_boss, fallback = "SUMMON BOSS"),
                )
            }
        }
        return null
    }

    fun computeBiomePreviewNow(): BiomePreviewState? {
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val kind = BiomeRegistry.biomeForSeedItem(heldId) ?: return null
        val roll = sim.getOrCreatePendingBiomeRoll(kind)
        val (lookX, lookY, lookZ) = sim.getLookDirection()
        return BiomeRegistry.computeFreeAimPreview(
            kind = kind,
            footprint = roll.footprint,
            world = sim.world,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            lookX = lookX,
            lookY = lookY,
            lookZ = lookZ,
            existingRegions = sim.placedBiomes,
        )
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
                sim.showToast(R.string.toast_tool_broke, 0xFFEF4444, heldDef.name, fallback = "${heldDef.name} broke!")
                InventorySlot()
            } else held.copy(durability = nd)
        }

        val isCore = (bx == WorldGrid.CORE_X && by == WorldGrid.CORE_Y && bz == WorldGrid.CORE_Z)
        var replaceBlock = BlockId.AIR

        val packed = GrowthNode.packCoord(bx, by, bz)
        if (blockId == BlockId.BONUS_CHEST) {
            sim.audio.playChest()
            val chestLoot = ProgressionRegistry.rollChestLoot(sim.phaseIndex, sim.rng)
            for (reward in chestLoot) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.9f, bz + 0.5f, reward.itemId, reward.count)
            }
            sim.addXp(def.xpDrop)
            sim.showToast(R.string.toast_milestone_chest, 0xFFFBBF24, fallback = "Milestone Chest opened!")
        } else if (BlockId.isCddaContainer(blockId)) {
            sim.audio.playChest()
            val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
            val drops = com.example.game.core.CddaLootTables.rollLoot(blockId, district, sim.rng)
            for (d in drops) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, d.itemId, d.count)
            }
            sim.addXp(def.xpDrop)
            sim.showToast(
                R.string.toast_cdda_looted,
                district.accentHex,
                BlockRegistry.get(blockId).name,
                fallback = "Scavenged ${BlockRegistry.get(blockId).name}",
            )
        } else if (blockId == BlockId.CHEST) {
            sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, bx, by, bz)
            sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, BlockId.CHEST.toInt() and 0xFF, 1)
        } else if (blockId == BlockId.PAINTING) {
            val variant = BlockOrientation.paintingVariant(sim.blockStates.remove(packed) ?: 0)
            sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, ItemRegistry.paintingItemIdForVariant(variant), 1)
        } else {
            if (blockId == BlockId.COMPOSTER) {
                sim.composterSystem.onComposterBroken(packed, bx, by, bz)
            }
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
            if (outcome.missingToolName != null) {
                sim.showToast(
                    R.string.toast_requires_tool,
                    0xFFF59E0B,
                    outcome.missingToolName,
                    fallback = outcome.missingToolHint ?: "Requires ${outcome.missingToolName}!",
                )
            } else if (outcome.missingToolHint != null) {
                sim.showToast(outcome.missingToolHint, 0xFFF59E0B)
            }
            replaceBlock = outcome.replaceWithBlock
        }

        sim.growthNodes.remove(packed)
        sim.signTexts.remove(packed)
        sim.blockStates.remove(packed)
        if (sim.activeSignCoord == packed) sim.activeSignCoord = null

        if (isCore) {
            sim.blocksMined++
            val newPhase = ProgressionRegistry.phaseForBlocks(sim.blocksMined)
            if (newPhase.index > sim.phaseIndex) {
                sim.phaseIndex = newPhase.index
                sim.audio.playLevelUp()
                sim.showToast(
                    R.string.toast_phase_advance,
                    newPhase.accentHex.toLong() and 0xFFFFFFFFL,
                    sim.phaseIndex + 1,
                    newPhase.name,
                    fallback = "Phase ${sim.phaseIndex + 1}: ${newPhase.name}!",
                )
                sim.spawnLootDrop(0.5f, 1.3f, 0.5f, ItemId.RELIC_DUST, 2)
                if (sim.phaseIndex >= ProgressionRegistry.END_PHASE_INDEX && !sim.portalUnlocked) {
                    sim.portalUnlocked = true
                    sim.world.buildEndPortalArch(active = false)
                    sim.showToast(R.string.toast_portal_unlocked, 0xFFA78BFA, fallback = "End Portal Unlocked! Socket 6 Ender Eyes!")
                }
            }
            val animalKind = ProgressionRegistry.rollAnimalSpawn(sim.phaseIndex, sim.rng)
            if (animalKind != null) {
                if (sim.animals.size < GameSimulation.MAX_ANIMALS) {
                    sim.combatAndAiSystem.spawnAnimal(animalKind, 0.5f, 1.0f, 0.5f)
                    sim.showToast(
                        R.string.toast_animal_spawned,
                        0xFF4ADE80,
                        animalKind.displayName,
                        fallback = "${animalKind.displayName} spawned!",
                    )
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
                resolveSupportCascade(listOf(Triple(bx, by, bz)))
            }
            sim.reconcileWaterFlow(allowResumeExpand = true)
            sim.redstoneAndUtilitySystem.recomputeRedstoneNetwork()
            sim.redstoneAndUtilitySystem.pulseNearbySculk(bx + 0.5f, by + 0.5f, bz + 0.5f)
        }
        sim.saveDirty = true
    }

    /**
     * Convenience wrapper to resolve unsupported blocks above a single vacated cell.
     */
    fun breakUnsupportedAbove(bx: Int, startY: Int, bz: Int): Int =
        resolveSupportCascade(listOf(Triple(bx, startY, bz)))

    /**
     * Propagates gravity falls and pops any unsupported non-solid blocks (flora, crops, carpets,
     * fire, redstone wire, torches, redstone torches, signs, levers, ladders, paintings) and
     * plant columns (sugar cane, cactus, bamboo, kelp) connected to any vacated cell in [initialVacated].
     * Solid non-gravity blocks and water source blocks stay intact.
     */
    fun resolveSupportCascade(initialVacated: List<Triple<Int, Int, Int>>): Int {
        if (initialVacated.isEmpty()) return 0
        val queue = ArrayDeque<Triple<Int, Int, Int>>()
        val inQueue = HashSet<Int>()

        fun enqueue(x: Int, y: Int, z: Int) {
            if (!sim.world.inBounds(x, y, z)) return
            val key = GrowthNode.packCoord(x, y, z)
            if (inQueue.add(key)) queue.addLast(Triple(x, y, z))
        }

        fun enqueueNeighbors(x: Int, y: Int, z: Int) {
            enqueue(x + 1, y, z)
            enqueue(x - 1, y, z)
            enqueue(x, y + 1, z)
            enqueue(x, y - 1, z)
            enqueue(x, y, z + 1)
            enqueue(x, y, z - 1)
        }

        for ((vx, vy, vz) in initialVacated) {
            enqueueNeighbors(vx, vy, vz)
            var cy = vy + 1
            while (cy <= sim.world.maxY) {
                enqueue(vx, cy, vz)
                cy++
            }
        }

        var broken = 0
        while (queue.isNotEmpty()) {
            val (x, y, z) = queue.removeFirst()
            val packed = GrowthNode.packCoord(x, y, z)
            inQueue.remove(packed)
            if (!sim.world.inBounds(x, y, z)) continue
            if (x == WorldGrid.CORE_X && y == WorldGrid.CORE_Y && z == WorldGrid.CORE_Z) continue

            val id = sim.world.getBlock(x, y, z)
            if (id == BlockId.AIR) continue

            if (BlockRegistry.get(id).gravity) {
                if (!BlockRegistry.isSolid(sim.world.getBlock(x, y - 1, z))) {
                    val landedY = BlockMechanics.applyGravityAt(sim.world, x, y, z)
                    if (landedY != y) {
                        enqueueNeighbors(x, y, z)
                        if (landedY != Int.MIN_VALUE) enqueueNeighbors(x, landedY, z)
                    }
                }
                continue
            }

            if (BlockMechanics.isUnsupportedAt(sim.world, x, y, z)) {
                val def = BlockRegistry.get(id)
                sim.world.setBlock(x, y, z, BlockId.AIR)
                sim.growthNodes.remove(packed)
                sim.signTexts.remove(packed)
                if (sim.activeSignCoord == packed) sim.activeSignCoord = null

                if (id == BlockId.PAINTING) {
                    val variant = BlockOrientation.paintingVariant(sim.blockStates.remove(packed) ?: 0)
                    sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, ItemRegistry.paintingItemIdForVariant(variant), 1)
                } else {
                    sim.blockStates.remove(packed)
                    val outcome = BlockMechanics.resolveBlockHarvest(
                        blockId = id,
                        toolType = ToolType.NONE,
                        toolTier = ToolTier.HAND,
                        enchant = 0,
                        rng = sim.rng,
                    )
                    for ((itemId, qty) in outcome.drops) {
                        if (qty > 0) sim.spawnLootDrop(x + 0.5f, y + 0.5f, z + 0.5f, itemId, qty)
                    }
                    if (outcome.xp > 0) sim.addXp(outcome.xp)
                }
                sim.spawnBlockParticles(x + 0.5f, y + 0.5f, z + 0.5f, def.sideTile, 6, def.emissive)
                broken++
                enqueueNeighbors(x, y, z)
            }
        }
        return broken
    }

    fun tryDrinkMilkBucket(): Boolean = placementHandler.tryDrinkMilkBucket()

    fun handlePlaceOrUse(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        hitOverride: RaycastHit?,
    ) = placementHandler.handlePlaceOrUse(ox, oy, oz, dx, dy, dz, hitOverride)

    fun handleSocketEnderEye() = placementHandler.handleSocketEnderEye()

    fun handleEnterEndPortal() = placementHandler.handleEnterEndPortal()
}
