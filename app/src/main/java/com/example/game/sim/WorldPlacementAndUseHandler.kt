package com.example.game.sim

import com.example.R
import com.example.game.core.AnimalDimensions
import com.example.game.core.AnimalKind
import com.example.game.core.BiomeChunkGenerator
import com.example.game.core.BiomeRegistry
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.ComposterMechanics
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.RecipeIngredient
import com.example.game.core.TileId
import com.example.game.core.ToolType
import com.example.game.core.UiText
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import kotlin.math.sqrt

/**
 * Handles right-click/use/place interactions: passive animal feeding & milking, consumables,
 * buckets & fluid reactions, block/seed/sapling/air-bridge placement, and End Portal activation.
 */
internal class WorldPlacementAndUseHandler(private val sim: GameSimulation) {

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
        if (hadDebuffs) {
            sim.showToast(R.string.toast_drank_milk_cleared, 0xFF34D399, fallback = "Drank Milk — Effects Cleared!")
        } else {
            sim.showToast(R.string.toast_drank_item, 0xFF34D399, def.name, fallback = "Drank ${def.name}")
        }
        sim.saveDirty = true
        return true
    }

    fun handlePlaceOrUse(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        hitOverride: RaycastHit?,
    ) {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return
        }
        val held = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        val holdingPlaceableBlock = heldDef != null && heldDef.placeBlockId != BlockId.AIR

        // 1. Interact with nearby passive animal (feed/milk) — bypassed when crouched with a block
        val nearAnimal = sim.combatAndAiSystem.findAnimalInCone(ox, oy, oz, dx, dy, dz)
        if (nearAnimal != null && heldDef != null && !(sim.input.isSneaking && holdingPlaceableBlock)) {
            when {
                held.itemId == ItemId.BUCKET_EMPTY && nearAnimal.kind == AnimalKind.COW && !nearAnimal.isBaby -> {
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.MILK_BUCKET, 1)
                    sim.audio.playPickup()
                    sim.showToast(R.string.toast_milked_cow, 0xFFF8FAFC, fallback = "Milked Cow!")
                    sim.saveDirty = true
                    return
                }
                held.itemId == ItemId.SHEARS && nearAnimal.kind == AnimalKind.SHEEP && !nearAnimal.isBaby && !nearAnimal.isSheared -> {
                    nearAnimal.isSheared = true
                    nearAnimal.woolRegrowTimer = GameSimulation.SHEEP_WOOL_REGROW_SECONDS
                    val woolCount = 1 + sim.rng.nextInt(2)
                    sim.spawnLootDrop(nearAnimal.x, nearAnimal.y + 0.7f, nearAnimal.z, BlockId.WOOL_WHITE.toInt(), woolCount)
                    sim.spawnBlockParticles(nearAnimal.x, nearAnimal.y + 0.6f, nearAnimal.z, TileId.FUR_SHEEP, 10, 0.45f)
                    sim.audio.playPlace()
                    sim.swingProgress = 1f
                    var toolBroke = false
                    if (held.durability > 0) {
                        val nd = held.durability - 1
                        sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                            toolBroke = true
                            sim.showToast(R.string.toast_tool_broke, 0xFFEF4444, heldDef.name, fallback = "${heldDef.name} broke!")
                            InventorySlot()
                        } else {
                            held.copy(durability = nd)
                        }
                    }
                    if (!toolBroke) {
                        sim.showToast(R.string.toast_sheared_sheep, 0xFFF8FAFC, fallback = "Sheared Sheep!")
                    }
                    sim.saveDirty = true
                    return
                }
                held.itemId in listOf(ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE) -> {
                    val nc = held.count - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    sim.audio.playPickup()
                    if (nearAnimal.isBaby) {
                        nearAnimal.growthTimer = (nearAnimal.growthTimer - AnimalDimensions.BABY_FEED_SPEEDUP_SECONDS).coerceAtLeast(0f)
                        sim.spawnBlockParticles(nearAnimal.x, nearAnimal.y + 0.6f, nearAnimal.z, TileId.SWATCH_GLOW_GREEN, 6, 0.8f)
                        if (nearAnimal.growthTimer <= 0f) {
                            nearAnimal.isBaby = false
                            nearAnimal.hp = 8f
                            sim.showToast(
                                R.string.toast_animal_grew_up,
                                0xFF4ADE80,
                                nearAnimal.kind.displayName,
                                fallback = "${nearAnimal.kind.displayName} grew up!",
                            )
                        } else {
                            sim.showToast(
                                R.string.toast_fed_baby_animal,
                                0xFF4ADE80,
                                nearAnimal.kind.displayName,
                                fallback = "Fed baby ${nearAnimal.kind.displayName}!",
                            )
                        }
                        sim.saveDirty = true
                        return
                    }
                    nearAnimal.fedTimer = 20f
                    sim.spawnBlockParticles(nearAnimal.x, nearAnimal.y + 0.9f, nearAnimal.z, TileId.SWATCH_FIRE, 6, 0.9f)
                    val mate = sim.animals.firstOrNull {
                        it.id != nearAnimal.id && !it.isBaby && it.kind == nearAnimal.kind && it.fedTimer > 0f &&
                            sqrt((it.x - nearAnimal.x) * (it.x - nearAnimal.x) + (it.z - nearAnimal.z) * (it.z - nearAnimal.z)) < 4.5f
                    }
                    if (mate != null && sim.animals.size < GameSimulation.MAX_ANIMALS) {
                        mate.fedTimer = 0f
                        nearAnimal.fedTimer = 0f
                        val avgParentSize = (nearAnimal.sizeScale + mate.sizeScale) * 0.5f
                        val childSize = (avgParentSize + (sim.rng.nextFloat() - 0.5f) * 0.06f)
                            .coerceIn(nearAnimal.kind.minSizeVariance, nearAnimal.kind.maxSizeVariance)
                        sim.combatAndAiSystem.spawnAnimal(
                            nearAnimal.kind,
                            (nearAnimal.x + mate.x) * 0.5f,
                            nearAnimal.y,
                            (nearAnimal.z + mate.z) * 0.5f,
                            sizeScale = childSize,
                            isBaby = true,
                        )
                        sim.showToast(
                            R.string.toast_baby_animal_born,
                            0xFF4ADE80,
                            nearAnimal.kind.displayName,
                            fallback = "Baby ${nearAnimal.kind.displayName} born!",
                        )
                    } else {
                        sim.showToast(
                            R.string.toast_fed_animal,
                            0xFF4ADE80,
                            nearAnimal.kind.displayName,
                            fallback = "Fed ${nearAnimal.kind.displayName}!",
                        )
                    }
                    sim.saveDirty = true
                    return
                }
            }
        }

        // 2. Ender Eye & Boss Altar Orb activation (Traditional & One-Block only — never in CDDA)
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            if (held.itemId == ItemId.ENDER_EYE) {
                handleSocketEnderEye()
                return
            }
            if (heldDef != null && heldDef.category == ItemCategory.ORB && heldDef.bossTier >= 0) {
                sim.combatAndAiSystem.handleSummonBoss(heldDef.bossTier)
                return
            }
        }

        // 2b. Random Seed Bag unpack & Biome Seed deployment
        if (held.itemId == ItemId.RANDOM_SEED_BAG) {
            sim.progressionAndLootSystem.handleUseRandomSeedBag(sim.selectedHotbarIndex)
            return
        }
        if (BiomeRegistry.biomeForSeedItem(held.itemId) != null) {
            tryDeployBiomeSeed()
            return
        }

        // 3. Food & Milk Bucket consumption (let aimed Composter consume compostable food or collect ready Dirt first)
        if (hitOverride != null && sim.world.getBlock(hitOverride.x, hitOverride.y, hitOverride.z) == BlockId.COMPOSTER) {
            val compState = sim.blockStates[GrowthNode.packCoord(hitOverride.x, hitOverride.y, hitOverride.z)] ?: 0
            val compBypass = BlockMechanics.shouldBypassInteract(sim.input.isSneaking, BlockId.COMPOSTER, heldDef?.placeBlockId ?: BlockId.AIR)
            if (!compBypass && (ComposterMechanics.isCompostable(held.itemId) || ComposterMechanics.stageOf(compState) == ComposterMechanics.STAGE_READY)) {
                sim.composterSystem.interact(hitOverride.x, hitOverride.y, hitOverride.z)
                return
            }
        }
        if (held.itemId == ItemId.MILK_BUCKET) {
            tryDrinkMilkBucket()
            return
        }
        if (heldDef != null && sim.scavengerItemsHandler.tryUseUtilityOrSupply(held.itemId)) {
            return
        }
        if (sim.scavengerItemsHandler.isFirearm(held.itemId)) {
            sim.scavengerItemsHandler.tryFireGun(held.itemId, ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.FRAG_GRENADE) {
            sim.scavengerItemsHandler.tryThrowGrenade(ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.MOLOTOV_COCKTAIL) {
            sim.scavengerItemsHandler.tryThrowMolotov(ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.SMOKE_GRENADE) {
            sim.scavengerItemsHandler.tryThrowSmokeGrenade(ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.WINDUP_NOISEMAKER) {
            sim.scavengerItemsHandler.tryThrowNoisemaker(ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.THROWING_KNIFE || held.itemId == ItemId.STEEL_JAVELIN) {
            sim.scavengerItemsHandler.tryThrowKnifeOrJavelin(held.itemId, ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.C4_BREACHING_CHARGE) {
            if (hitOverride != null && sim.isBlockInteractable(hitOverride.x, hitOverride.y, hitOverride.z)) {
                sim.plantC4Charge(hitOverride.x, hitOverride.y, hitOverride.z)
            } else {
                sim.showToast("Aim at a door, barricade, or wall to plant C4", 0xFFF59E0B)
            }
            return
        }
        if (held.itemId == ItemId.SURVIVAL_LONGBOW || held.itemId == ItemId.COMPOUND_CROSSBOW) {
            sim.scavengerItemsHandler.tryFireCddaBowOrCrossbow(held.itemId, ox, oy, oz, dx, dy, dz)
            return
        }
        if (heldDef != null && heldDef.category == ItemCategory.FOOD) {
            if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                if (sim.consumeCddaFoodSlot(sim.selectedHotbarIndex)) {
                    sim.swingProgress = 1f
                }
                return
            }
            if (sim.health < sim.maxHealth || sim.hunger < 20f) {
                sim.health = (sim.health + heldDef.healAmount).coerceAtMost(sim.maxHealth)
                sim.hunger = (sim.hunger + heldDef.hungerAmount).coerceAtMost(20f)
                val newCount = held.count - 1
                sim.slots[sim.selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, heldDef.name, fallback = "Ate ${heldDef.name}")
                sim.saveDirty = true
            }
            return
        }

        // 4. Bow, Fishing Rod, Compass & Snowball actions
        if (held.itemId == ItemId.BOW) {
            sim.tryFireBow(ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.FISHING_ROD) {
            sim.redstoneAndUtilitySystem.castOrReelFishingRod(ox, oy, oz, dx, dy, dz)
            return
        }
        if (held.itemId == ItemId.COMPASS) {
            sim.redstoneAndUtilitySystem.cycleCompassTarget()
            return
        }
        if (held.itemId == ItemId.SNOWBALL) {
            val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
            val ndx = dx / len; val ndy = dy / len; val ndz = dz / len
            val speed = 15f
            val snowball = Projectile(
                x = ox + ndx * 0.6f,
                y = oy + ndy * 0.6f,
                z = oz + ndz * 0.6f,
                vx = ndx * speed,
                vy = ndy * speed + 1.5f,
                vz = ndz * speed,
                damage = 1.5f,
                life = 3.0f,
                tileId = TileId.SNOW,
                fromPlayer = true,
                gravity = 14f,
                isSnowball = true,
            )
            snowball.recordTrailPoint(snowball.x, snowball.y, snowball.z)
            sim.projectiles.add(snowball)
            val nc = held.count - 1
            sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
            sim.swingProgress = 1f
            sim.audio.playSword()
            sim.saveDirty = true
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
                if (!sim.world.inBounds(ax, ay, az) || sim.world.getBlock(ax, ay, az) != BlockId.AIR) return
                if (heldDef.placeBlockId == BlockId.CACTUS && !BlockMechanics.canPlaceCactus(sim.world, ax, ay, az)) {
                    sim.showToast(R.string.toast_cactus_placement, 0xFF84CC16, fallback = "Cactus must be placed on Sand or Cactus!")
                    return
                }
                if (heldDef.placeBlockId == BlockId.SUGAR_CANE && !BlockMechanics.canPlaceSugarCane(sim.world, ax, ay, az)) {
                    sim.showToast(R.string.toast_sugarcane_placement, 0xFF84CC16, fallback = "Sugar Cane needs soil/sand next to Water!")
                    return
                }
                if (heldDef.placeBlockId == BlockId.BAMBOO && !BlockMechanics.canPlaceBamboo(sim.world, ax, ay, az)) {
                    sim.showToast(R.string.toast_bamboo_placement, 0xFF84CC16, fallback = "Bamboo must be placed on a solid block or Bamboo!")
                    return
                }
                if (BlockId.isDoorBlock(heldDef.placeBlockId) &&
                    (!sim.world.inBounds(ax, ay + 1, az) || sim.world.getBlock(ax, ay + 1, az) != BlockId.AIR)
                ) {
                    sim.showToast("Need 2 blocks clearance for door!", 0xFFF59E0B)
                    return
                }
                applyPlacementOrientation(
                    blockId = heldDef.placeBlockId,
                    heldItemId = held.itemId,
                    px = ax, py = ay, pz = az,
                    hitNx = 0, hitNz = 0,
                    lookDx = dx, lookDz = dz,
                )
                sim.world.setBlock(ax, ay, az, heldDef.placeBlockId)
                if (BlockId.isDoorBlock(heldDef.placeBlockId)) {
                    val baseSt = sim.blockStates[GrowthNode.packCoord(ax, ay, az)] ?: 0
                    sim.world.setBlock(ax, ay + 1, az, heldDef.placeBlockId)
                    sim.redstoneAndUtilitySystem.syncDoorState(ax, ay, az, baseSt)
                }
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

        if (!sim.isBlockInteractable(hit.x, hit.y, hit.z)) {
            sim.notifyTooFarToInteract()
            return
        }
        val hitBlock = sim.world.getBlock(hit.x, hit.y, hit.z)
        val bypassInteractive = BlockMechanics.shouldBypassInteract(sim.input.isSneaking, hitBlock, heldDef?.placeBlockId ?: BlockId.AIR)

        if (!bypassInteractive) {
            when (hitBlock) {
                BlockId.ALTAR_PEDESTAL -> {
                    if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) return
                    val orbSlot = sim.slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
                    if (orbSlot != null) {
                        sim.combatAndAiSystem.handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
                    } else {
                        sim.showToast(R.string.toast_need_altar_orb, 0xFFA78BFA, fallback = "Craft an Altar Orb to summon a boss!")
                    }
                    return
                }
                BlockId.PORTAL_FRAME -> { if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) handleSocketEnderEye(); return }
                BlockId.PORTAL_VORTEX -> { if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) handleEnterEndPortal(); return }
                BlockId.CRAFT_TABLE -> { sim.onRequestOpenCraft(); return }
                BlockId.FURNACE -> {
                    val mw = sim.cddaMetalwork.stationAt(hit.x, hit.y, hit.z)
                    if (mw != null) {
                        sim.activeMetalworkCoord = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
                        sim.audio.playLeverClick()
                        sim.pushHudSnapshot()
                    } else {
                        sim.onRequestOpenFurnace()
                    }
                    return
                }
                BlockId.BONUS_CHEST -> {
                    sim.showToast(R.string.toast_loot_chest_hint, 0xFFFBBF24, fallback = "Hold Mine to break open Loot Chest!")
                    return
                }
                BlockId.COMPUTER_TERMINAL -> {
                    val coord = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
                    if (coord in sim.unlockedContainers) {
                        sim.terminalHandler.openTerminal(hit.x, hit.y, hit.z)
                    } else {
                        sim.progressionAndLootSystem.startHackTerminal(hit.x, hit.y, hit.z)
                    }
                    return
                }
                BlockId.SUPPLY_CRATE, BlockId.METAL_LOCKER, BlockId.STORE_SHELF, BlockId.TOOL_BIN, BlockId.SECURITY_SAFE -> {
                    if (com.example.game.core.CddaLockSystem.isLocked(sim.world.worldSeed, hit.x, hit.y, hit.z, hitBlock, sim.unlockedContainers)) {
                        sim.progressionAndLootSystem.startLockAction(hit.x, hit.y, hit.z, hitBlock)
                        return
                    }
                    sim.swingProgress = 1f
                    sim.redstoneAndUtilitySystem.openChest(hit.x, hit.y, hit.z)
                    return
                }
                BlockId.CDDA_BOOKSHELF,
                BlockId.OFFICE_DESK,
                BlockId.DRESSER_CABINET,
                BlockId.KITCHEN_COUNTER,
                BlockId.WOODEN_TABLE -> {
                    sim.swingProgress = 1f
                    sim.redstoneAndUtilitySystem.openChest(hit.x, hit.y, hit.z)
                    return
                }
                BlockId.BOOKSHELF -> {
                    if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                        sim.swingProgress = 1f
                        sim.redstoneAndUtilitySystem.openChest(hit.x, hit.y, hit.z)
                        return
                    }
                }
                BlockId.SNARE_TRAP -> {
                    sim.progressionAndLootSystem.startLockAction(hit.x, hit.y, hit.z, hitBlock)
                    return
                }
                BlockId.BEAR_TRAP,
                BlockId.NAILBOARD_TRAP,
                BlockId.CALTROPS,
                BlockId.TRIPWIRE_ALARM -> {
                    val rec = sim.cddaTraps.trapAt(hit.x, hit.y, hit.z)
                    if (rec != null && !rec.armed) {
                        sim.cddaTraps.resetTrap(hit.x, hit.y, hit.z)
                        sim.audio.playLeverClick()
                        sim.showToast("${rec.kind.label} re-armed.", 0xFF34D399)
                    } else {
                        sim.cddaTraps.disarmTrap(hit.x, hit.y, hit.z)
                        val dropId = rec?.kind?.itemId ?: BlockRegistry.get(hitBlock).dropItemId
                        sim.world.setBlock(hit.x, hit.y, hit.z, BlockId.AIR)
                        if (dropId > 0) sim.spawnLootDrop(hit.x + 0.5f, hit.y + 0.35f, hit.z + 0.5f, dropId, 1)
                        sim.audio.playLeverClick()
                        sim.showToast("Disarmed ${BlockRegistry.get(hitBlock).name}.", 0xFF94A3B8)
                    }
                    sim.saveDirty = true
                    sim.pushHudSnapshot()
                    return
                }
                BlockId.SOLAR_PANEL,
                BlockId.BATTERY_BANK,
                BlockId.FUEL_GENERATOR,
                BlockId.POWERED_WORKLIGHT,
                BlockId.POWERED_MINIFRIDGE,
                BlockId.CHARGING_STATION,
                BlockId.AUTODOC_RIG,
                BlockId.MASTER_SWITCH,
                BlockId.DARKNESS_SENSOR,
                BlockId.MOTION_SENSOR,
                BlockId.TIMER_RELAY -> {
                    val kind = com.example.game.core.PowerNodeKind.fromBlockId(hitBlock)
                    if (kind != null && sim.cddaPowerGrid.nodeAt(hit.x, hit.y, hit.z) == null) {
                        sim.cddaPowerGrid.placeNode(hit.x, hit.y, hit.z, kind)
                    }
                    sim.inspectedPowerNodeCoord = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
                    sim.audio.playLeverClick()
                    sim.pushHudSnapshot()
                    return
                }
                BlockId.CHAINLINK_FENCE -> {
                    if (sim.cddaPowerGrid.nodeAt(hit.x, hit.y, hit.z) != null) {
                        sim.inspectedPowerNodeCoord = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
                        sim.audio.playLeverClick()
                        sim.pushHudSnapshot()
                        return
                    }
                }
                BlockId.THIRD_RAIL -> {
                    interactThirdRail(hit.x, hit.y, hit.z)
                    return
                }
                BlockId.CHEST -> { sim.redstoneAndUtilitySystem.openChest(hit.x, hit.y, hit.z); return }
                BlockId.SIGN -> { sim.redstoneAndUtilitySystem.openSign(hit.x, hit.y, hit.z); return }
                BlockId.WOOD_DOOR, BlockId.BUNKER_DOOR, BlockId.REINFORCED_DOOR -> {
                    val baseY = sim.redstoneAndUtilitySystem.doorBaseY(hit.x, hit.y, hit.z)
                    val st = sim.blockStates[GrowthNode.packCoord(hit.x, baseY, hit.z)]
                        ?: sim.world.getBlockState(hit.x, baseY, hit.z)
                    when {
                        BlockOrientation.isDoorBarricadedBit(st) -> sim.furnitureSystem.pryDoorBarricade(hit.x, baseY, hit.z)
                        BlockOrientation.isDoorLockedBit(st) -> sim.progressionAndLootSystem.startLockAction(hit.x, baseY, hit.z, hitBlock)
                        hitBlock == BlockId.REINFORCED_DOOR -> sim.furnitureSystem.toggleReinforcedDoor(hit.x, baseY, hit.z)
                        else -> sim.redstoneAndUtilitySystem.toggleWoodDoor(hit.x, baseY, hit.z)
                    }
                    return
                }
                BlockId.MANHOLE_HATCH -> { sim.redstoneAndUtilitySystem.toggleManhole(hit.x, hit.y, hit.z); return }
                BlockId.IRON_DOOR -> {
                    val baseY = sim.redstoneAndUtilitySystem.doorBaseY(hit.x, hit.y, hit.z)
                    val st = sim.blockStates[GrowthNode.packCoord(hit.x, baseY, hit.z)]
                        ?: sim.world.getBlockState(hit.x, baseY, hit.z)
                    when {
                        BlockOrientation.isDoorBarricadedBit(st) -> sim.furnitureSystem.pryDoorBarricade(hit.x, baseY, hit.z)
                        BlockOrientation.isDoorLockedBit(st) -> sim.progressionAndLootSystem.startLockAction(hit.x, baseY, hit.z, hitBlock)
                        else -> sim.showToast(
                            R.string.toast_iron_door_redstone,
                            0xFF94A3B8,
                            fallback = "Iron Door requires Redstone power!",
                        )
                    }
                    return
                }
                BlockId.LEVER -> { sim.redstoneAndUtilitySystem.toggleLever(hit.x, hit.y, hit.z); return }
                BlockId.JUKEBOX -> { sim.redstoneAndUtilitySystem.cycleJukeboxTrack(hit.x, hit.y, hit.z); return }
                BlockId.COMPOSTER -> { sim.composterSystem.interact(hit.x, hit.y, hit.z); return }
            }
        }
        if (held.itemId == ItemId.SHEARS && hitBlock == BlockId.PUMPKIN) {
            val carvedFacing = BlockOrientation.facingTowardPlayer(dx, dz, sim.yaw)
            sim.blockStates[GrowthNode.packCoord(hit.x, hit.y, hit.z)] = BlockOrientation.withFacing(0, carvedFacing)
            sim.world.setBlock(hit.x, hit.y, hit.z, BlockId.CARVED_PUMPKIN)
            sim.spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, TileId.CARVED_PUMPKIN_FRONT, 8, 0f)
            sim.spawnLootDrop(hit.x + 0.5f, hit.y + 0.9f, hit.z + 0.5f, ItemId.WHEAT_SEEDS, 2)
            sim.audio.playPlace()
            sim.swingProgress = 1f
            sim.showToast(R.string.toast_carved_pumpkin, 0xFFF97316, fallback = "Carved Pumpkin!")
            sim.saveDirty = true
            return
        }
        if (held.itemId == ItemId.FLINT_AND_STEEL) {
            if (hitBlock == BlockId.TNT) {
                if (sim.redstoneAndUtilitySystem.igniteTnt(hit.x, hit.y, hit.z) && held.durability > 0) {
                    val nd = held.durability - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) InventorySlot() else held.copy(durability = nd)
                }
                return
            }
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

        val replaceTarget = hitBlock == BlockId.SHORT_GRASS || hitBlock == BlockId.FERN
        val canReplaceFlora = holdingPlaceableBlock || held.itemId == ItemId.BUCKET_WATER || held.itemId == ItemId.BUCKET_LAVA
        val px = if (replaceTarget && canReplaceFlora) hit.x else hit.x + hit.nx
        val py = if (replaceTarget && canReplaceFlora) hit.y else hit.y + hit.ny
        val pz = if (replaceTarget && canReplaceFlora) hit.z else hit.z + hit.nz
        if (!sim.world.inBounds(px, py, pz)) return

        when (held.itemId) {
            ItemId.BUCKET_WATER -> {
                val targetBlock = sim.world.getBlock(px, py, pz)
                val targetPacked = GrowthNode.packCoord(px, py, pz)
                val canPour = targetBlock == BlockId.AIR || targetBlock == BlockId.FIRE ||
                    targetBlock == BlockId.SHORT_GRASS || targetBlock == BlockId.FERN ||
                    (targetBlock == BlockId.WATER && targetPacked in sim.flowingWater && targetPacked !in sim.waterSources)
                if (canPour) {
                    sim.world.setBlock(px, py, pz, BlockId.WATER)
                    sim.registerWaterSource(px, py, pz)
                    val cobble = BlockMechanics.applyFluidReaction(sim.world, px, py, pz, BlockId.WATER)
                    if (cobble > 0) {
                        sim.reconcileWaterFlow(allowResumeExpand = false)
                    }
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
                    sim.audio.playPlace()
                    if (cobble > 0) {
                        sim.showToast(R.string.toast_water_lava_cobble, 0xFF38BDF8, fallback = "Water + Lava = Cobblestone!")
                    }
                    sim.saveDirty = true
                }
                return
            }
            ItemId.BUCKET_LAVA -> {
                val targetBlock = sim.world.getBlock(px, py, pz)
                val targetPacked = GrowthNode.packCoord(px, py, pz)
                val canPour = targetBlock == BlockId.AIR || targetBlock == BlockId.FIRE ||
                    targetBlock == BlockId.SHORT_GRASS || targetBlock == BlockId.FERN ||
                    (targetBlock == BlockId.LAVA && targetPacked in sim.flowingLava && targetPacked !in sim.lavaSources)
                if (canPour) {
                    sim.world.setBlock(px, py, pz, BlockId.LAVA)
                    val cobble = BlockMechanics.applyFluidReaction(sim.world, px, py, pz, BlockId.LAVA)
                    if (sim.world.getBlock(px, py, pz) == BlockId.LAVA) {
                        sim.registerLavaSource(px, py, pz)
                    }
                    sim.reconcileWaterFlow(allowResumeExpand = false)
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_EMPTY, 1)
                    sim.audio.playPlace()
                    if (cobble > 0) {
                        sim.showToast(R.string.toast_lava_water_cobble, 0xFFFB923C, fallback = "Lava + Water = Cobblestone!")
                    }
                    sim.saveDirty = true
                }
                return
            }
            ItemId.BUCKET_EMPTY -> {
                val targetBlock = sim.world.getBlock(px, py, pz)
                if (targetBlock == BlockId.WATER) {
                    val targetPacked = GrowthNode.packCoord(px, py, pz)
                    if (targetPacked in sim.flowingWater && targetPacked !in sim.waterSources) {
                        sim.showToast(R.string.toast_scoop_water_source, 0xFF38BDF8, fallback = "Scoop from the water source block!")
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
                    val targetPacked = GrowthNode.packCoord(px, py, pz)
                    if (targetPacked in sim.flowingLava && targetPacked !in sim.lavaSources) {
                        sim.showToast(R.string.toast_scoop_lava_source, 0xFFFB923C, fallback = "Scoop from the lava source block!")
                        return
                    }
                    sim.world.setBlock(px, py, pz, BlockId.AIR)
                    sim.lavaSources.remove(targetPacked)
                    sim.lavaSourceWave.remove(targetPacked)
                    sim.reconcileWaterFlow(allowResumeExpand = false)
                    sim.slots[sim.selectedHotbarIndex] = InventorySlot(ItemId.BUCKET_LAVA, 1)
                    sim.audio.playPickup()
                    sim.saveDirty = true
                }
                return
            }
            ItemId.WHEAT_SEEDS,
            ItemId.CORN_SEEDS,
            ItemId.SEED_POTATO,
            ItemId.TOMATO_SEEDS,
            ItemId.FLAX_SEEDS,
            ItemId.HERB_SEEDS -> {
                if ((BlockRegistry.isFarmlandBlock(hitBlock) || hitBlock == BlockId.DIRT || hitBlock == BlockId.GRASS) &&
                    sim.world.getBlock(hit.x, hit.y + 1, hit.z) == BlockId.AIR
                ) {
                    sim.world.setBlock(hit.x, hit.y + 1, hit.z, BlockId.WHEAT_0)
                    sim.growthNodes[GrowthNode.packCoord(hit.x, hit.y + 1, hit.z)] = GrowthNode(hit.x, hit.y + 1, hit.z, BlockId.WHEAT_0)
                    val variant = com.example.game.core.CropVariant.fromSeedItemId(held.itemId)
                    if (variant != null && sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                        sim.cddaAgriculture.setCropVariant(hit.x, hit.y, hit.z, variant)
                    }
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

        val mwKind = com.example.game.core.MetalworkStationKind.fromKitItem(held.itemId)
        if (mwKind != null && sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            if (!sim.world.inBounds(px, py, pz) || BlockRegistry.isSolid(sim.world.getBlock(px, py, pz))) return
            val hwMw = 0.28f
            val pHMw = if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT - 0.06f
            val overlapsMw = (sim.playerX + hwMw > px && sim.playerX - hwMw < px + 1f &&
                sim.playerY + pHMw > py && sim.playerY + 0.04f < py + 1f &&
                sim.playerZ + hwMw > pz && sim.playerZ - hwMw < pz + 1f)
            if (overlapsMw) return
            sim.blockStates[GrowthNode.packCoord(px, py, pz)] = mwKind.blockState
            sim.world.setBlock(px, py, pz, BlockId.FURNACE)
            sim.cddaMetalwork.registerStation(px, py, pz, mwKind)
            val left = held.count - 1
            sim.slots[sim.selectedHotbarIndex] = if (left <= 0) InventorySlot() else held.copy(count = left)
            sim.audio.playPlace()
            sim.showToast("Placed ${mwKind.label}", mwKind.accentHex)
            sim.saveDirty = true
            sim.pushHudSnapshot()
            return
        }
        if (heldDef == null || heldDef.placeBlockId == BlockId.AIR) return
        if (px == WorldGrid.CORE_X && py == WorldGrid.CORE_Y && pz == WorldGrid.CORE_Z) return
        val existingBlock = sim.world.getBlock(px, py, pz)
        if (existingBlock != BlockId.AIR && existingBlock != BlockId.WATER && existingBlock != BlockId.LAVA &&
            existingBlock != BlockId.FIRE && existingBlock != BlockId.SHORT_GRASS && existingBlock != BlockId.FERN
        ) return

        val hw = 0.28f
        val pH = if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT - 0.06f
        val overlaps = (sim.playerX + hw > px && sim.playerX - hw < px + 1f &&
            sim.playerY + pH > py && sim.playerY + 0.04f < py + 1f &&
            sim.playerZ + hw > pz && sim.playerZ - hw < pz + 1f)
        if (overlaps) return

        if (heldDef.placeBlockId == BlockId.CACTUS && !BlockMechanics.canPlaceCactus(sim.world, px, py, pz)) {
            sim.showToast(R.string.toast_cactus_placement, 0xFF84CC16, fallback = "Cactus must be placed on Sand or Cactus!")
            return
        }
        if (heldDef.placeBlockId == BlockId.SUGAR_CANE && !BlockMechanics.canPlaceSugarCane(sim.world, px, py, pz)) {
            sim.showToast(R.string.toast_sugarcane_placement, 0xFF84CC16, fallback = "Sugar Cane needs soil/sand next to Water!")
            return
        }
        if (heldDef.placeBlockId == BlockId.BAMBOO && !BlockMechanics.canPlaceBamboo(sim.world, px, py, pz)) {
            sim.showToast(R.string.toast_bamboo_placement, 0xFF84CC16, fallback = "Bamboo must be placed on a solid block or Bamboo!")
            return
        }

        if (BlockId.isDoorBlock(heldDef.placeBlockId) &&
            (!sim.world.inBounds(px, py + 1, pz) || sim.world.getBlock(px, py + 1, pz) != BlockId.AIR)
        ) {
            sim.showToast("Need 2 blocks clearance for door!", 0xFFF59E0B)
            return
        }

        applyPlacementOrientation(
            blockId = heldDef.placeBlockId,
            heldItemId = held.itemId,
            px = px, py = py, pz = pz,
            hitNx = hit.nx, hitNz = hit.nz,
            lookDx = dx, lookDz = dz,
        )
        sim.world.setBlock(px, py, pz, heldDef.placeBlockId)
        if (BlockId.isDoorBlock(heldDef.placeBlockId)) {
            val baseSt = sim.blockStates[GrowthNode.packCoord(px, py, pz)] ?: 0
            sim.world.setBlock(px, py + 1, pz, heldDef.placeBlockId)
            sim.redstoneAndUtilitySystem.syncDoorState(px, py, pz, baseSt)
        }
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
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val placedTrapKind = com.example.game.core.CddaTrapKind.fromPlaceItemId(held.itemId)
                ?: com.example.game.core.CddaTrapKind.fromBlockId(heldDef.placeBlockId)
            placedTrapKind?.let { tk ->
                sim.cddaTraps.recordPlaced(px, py, pz, tk, playerPlaced = true)
                if (tk == com.example.game.core.CddaTrapKind.BEAR_TRAP || tk == com.example.game.core.CddaTrapKind.TRIPWIRE_ALARM || tk == com.example.game.core.CddaTrapKind.LANDMINE) {
                    if (sim.worldUnlockLedger.unlockBlueprint(com.example.game.core.WorldTechBlueprint.TRAP_CACHE)) {
                        sim.showToast("World Unlock: Perimeter Defense Kit!", 0xFFF59E0B)
                    }
                }
            }
            val placedPowerKind = com.example.game.core.PowerNodeKind.fromPlaceItemId(held.itemId)
                ?: com.example.game.core.PowerNodeKind.fromBlockId(heldDef.placeBlockId)
            placedPowerKind?.let { pk ->
                if (pk != com.example.game.core.PowerNodeKind.THIRD_RAIL_TAP) {
                    sim.cddaPowerGrid.placeNode(px, py, pz, pk)
                    val unlockedBp = when (pk) {
                        com.example.game.core.PowerNodeKind.SOLAR_PANEL,
                        com.example.game.core.PowerNodeKind.BATTERY_BANK -> com.example.game.core.WorldTechBlueprint.SOLAR_STARTER
                        com.example.game.core.PowerNodeKind.POWERED_MINIFRIDGE -> com.example.game.core.WorldTechBlueprint.MINIFRIDGE_KIT
                        com.example.game.core.PowerNodeKind.AUTODOC_RIG -> com.example.game.core.WorldTechBlueprint.AUTODOC_SCHEMATIC
                        else -> null
                    }
                    if (unlockedBp != null && sim.worldUnlockLedger.unlockBlueprint(unlockedBp)) {
                        sim.showToast("World Unlock: ${unlockedBp.label}!", 0xFF22D3EE)
                    }
                }
            }
            com.example.game.core.TanningStationKind.fromPlaceItemId(held.itemId)?.let { tk ->
                sim.cddaTanning.placeStation(px, py, pz, tk)
                sim.showToast("Placed ${tk.label}", 0xFF34D399)
            }
            if (held.itemId == ItemId.ITEM_CLAY_KILN) {
                sim.cddaPotteryKiln.placeKiln(px, py, pz)
                sim.showToast("Placed Clay Kiln", 0xFFF59E0B)
            }
        }
        sim.reconcileWaterFlow(allowResumeExpand = false)
        sim.redstoneAndUtilitySystem.recomputeRedstoneNetwork()
        val newCount = held.count - 1
        sim.slots[sim.selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
        sim.swingProgress = 1f
        sim.audio.playPlace()
        sim.saveDirty = true
    }

    internal fun interactThirdRail(x: Int, y: Int, z: Int) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || !sim.world.inBounds(x, y, z)) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the Third Rail")
            return
        }
        if (sim.world.getBlock(x, y, z) != BlockId.THIRD_RAIL) return
        val existing = sim.cddaPowerGrid.nodeAt(x, y, z)
        if (existing != null) {
            sim.inspectedPowerNodeCoord = com.example.game.core.ContainerCoord(x, y, z)
            sim.audio.playLeverClick()
            sim.pushHudSnapshot()
            return
        }
        if (!com.example.game.core.CddaPowerGridManager.canTapThirdRail(sim.skills)) {
            sim.showToast(com.example.game.core.CddaPowerGridManager.thirdRailRequirementMessage(), 0xFFF59E0B)
            return
        }
        sim.cddaPowerGrid.placeNode(x, y, z, com.example.game.core.PowerNodeKind.THIRD_RAIL_TAP)
        sim.syncWorklightLighting()
        sim.inspectedPowerNodeCoord = com.example.game.core.ContainerCoord(x, y, z)
        sim.adjustSkillXp(com.example.game.core.SkillId.ELECTRONICS, 24, announce = true)
        sim.adjustSkillXp(com.example.game.core.SkillId.DEVICES, 18, announce = true)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.WIRING, 18, announce = true)
        sim.spawnBlockParticles(x + 0.5f, y + 0.15f, z + 0.5f, com.example.game.core.TileId.SWATCH_DIAMOND, 8, 0.7f)
        sim.spawnBlockParticles(x + 0.5f, y + 0.15f, z + 0.5f, com.example.game.core.TileId.SWATCH_GOLD, 6, 0.7f)
        sim.audio.playLeverClick()
        sim.showToast("Third Rail tapped (400W) into local power grid!", 0xFF22D3EE)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun applyPlacementOrientation(
        blockId: Byte,
        heldItemId: Int,
        px: Int,
        py: Int,
        pz: Int,
        hitNx: Int,
        hitNz: Int,
        lookDx: Float,
        lookDz: Float,
    ) {
        val packed = GrowthNode.packCoord(px, py, pz)
        if (!BlockOrientation.isOrientedBlock(blockId)) {
            sim.blockStates.remove(packed)
            return
        }
        val baseFacing = BlockOrientation.facingTowardPlayer(lookDx, lookDz, sim.yaw)
        val facing = when {
            BlockOrientation.isWallPanelBlock(blockId) ->
                BlockOrientation.resolveWallPanelFacing(sim.world, px, py, pz, hitNx, hitNz, lookDx, lookDz, sim.yaw)
            blockId == BlockId.WINDOW_CURTAIN_CLOSED ->
                BlockOrientation.resolveWindowWallFacing(sim.world, px, py, pz, baseFacing)
            blockId == BlockId.SUBWAY_RAIL || blockId == BlockId.THIRD_RAIL ->
                BlockOrientation.resolveRailFacing(sim.world, px, py, pz, baseFacing)
            else -> baseFacing
        }
        val state = if (blockId == BlockId.PAINTING) {
            BlockOrientation.encodePaintingState(ItemRegistry.paintingVariantForItemId(heldItemId), facing)
        } else {
            BlockOrientation.withFacing(0, facing)
        }
        if (state != 0 || blockId == BlockId.PAINTING) {
            sim.blockStates[packed] = state
        } else {
            sim.blockStates.remove(packed)
        }
    }

    fun handleSocketEnderEye() {
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.portalUnlocked) {
            sim.showToast(R.string.toast_portal_locked, 0xFFA78BFA, fallback = "Reach Phase 8 (The End) to unlock the End Portal!")
            return
        }
        if (sim.portalActive) {
            handleEnterEndPortal()
            return
        }
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.ENDER_EYE, 1)))) {
            sim.showToast(R.string.toast_need_ender_eye, 0xFFA78BFA, fallback = "Craft an Ender Eye first!")
            return
        }
        sim.portalEyesSocketed = (sim.portalEyesSocketed + 1).coerceAtMost(ProgressionRegistry.END_PORTAL_REQUIRED_EYES)
        sim.audio.playUpgrade()
        sim.spawnBlockParticles(sim.world.portalX + 0.5f, sim.world.portalY + 1.0f, sim.world.portalZ + 0.5f, TileId.SWATCH_VOID, 20, 1f)
        if (sim.portalEyesSocketed >= ProgressionRegistry.END_PORTAL_REQUIRED_EYES) {
            sim.portalActive = true
            sim.world.buildEndPortalArch(active = true)
            sim.audio.playBossHorn()
            sim.showToast(R.string.toast_portal_ignited, 0xFFC084FC, fallback = "END PORTAL IGNITED! Enter to face the Dragon!")
        } else {
            sim.showToast(
                R.string.toast_eye_socketed,
                0xFF14B8A6,
                sim.portalEyesSocketed,
                fallback = "Ender Eye socketed (${sim.portalEyesSocketed}/6)!",
            )
        }
        sim.saveDirty = true
        sim.emitSaveSnapshot()
        sim.pushHudSnapshot()
    }

    private fun tryDeployBiomeSeed() {
        val held = sim.slots[sim.selectedHotbarIndex]
        val kind = BiomeRegistry.biomeForSeedItem(held.itemId) ?: return
        val preview = sim.worldInteractionSystem.computeBiomePreviewNow() ?: return
        if (!preview.isValid) {
            sim.showToast(
                preview.blockReason ?: UiText.Literal("Cannot deploy biome here"),
                0xFFEF4444,
            )
            return
        }

        val roll = sim.consumeAndAdvanceBiomeRoll(kind)
        val remaining = held.count - 1
        sim.slots[sim.selectedHotbarIndex] = if (remaining <= 0) InventorySlot() else held.copy(count = remaining)

        val report = BiomeChunkGenerator.generate(
            roll = roll,
            world = sim.world,
            edgeX = preview.edgeX,
            edgeY = preview.edgeY,
            edgeZ = preview.edgeZ,
            facingDx = preview.facingDx,
            facingDz = preview.facingDz,
        )
        for ((wx, wy, wz) in report.waterSourceCoords) {
            sim.registerWaterSource(wx, wy, wz)
        }
        for ((coord, blockId) in report.growthCoords) {
            val (gx, gy, gz) = coord
            val packed = GrowthNode.packCoord(gx, gy, gz)
            sim.growthNodes[packed] = GrowthNode(gx, gy, gz, blockId, 0f)
        }
        for (chest in report.chestSpawns) {
            val packed = GrowthNode.packCoord(chest.x, chest.y, chest.z)
            val arr = Array(RedstoneAndUtilitySystem.CHEST_SLOTS) { InventorySlot() }
            for (i in chest.slots.indices) {
                if (i < arr.size) arr[i] = chest.slots[i]
            }
            sim.chestInventories[packed] = arr
            sim.blockStates[packed] = BlockOrientation.withFacing(0, chest.facing)
        }
        for ((animalKind, pos) in report.animalSpawns) {
            if (sim.animals.size < GameSimulation.MAX_ANIMALS) {
                sim.combatAndAiSystem.spawnAnimal(animalKind, pos.first, pos.second, pos.third)
            }
        }

        sim.placedBiomes.add(preview.toRegion())
        val wasDiscovered = BiomeRegistry.isDiscovered(sim.discoveredBiomesMask, kind)
        sim.discoveredBiomesMask = BiomeRegistry.markDiscovered(sim.discoveredBiomesMask, kind)
        if (!wasDiscovered) {
            sim.seedBagDuplicateStreak = 0
        }
        sim.biomePreview = null
        sim.reconcileWaterFlow(allowResumeExpand = false)
        com.example.game.core.VoxelLightEngine.recomputeAll(sim.world, furnaceLit = sim.activeFurnaceRecipeId != null)
        sim.world.markAllDirty()

        val centerX = (preview.minX + preview.maxX + 1) * 0.5f
        val centerY = preview.edgeY + 1.5f
        val centerZ = (preview.minZ + preview.maxZ + 1) * 0.5f
        sim.spawnBlockParticles(centerX, centerY, centerZ, TileId.SWATCH_GLOW_GREEN, 28, 0.9f)
        sim.audio.playUpgrade()
        sim.swingProgress = 1f
        sim.showToast(
            R.string.toast_biome_deployed_subtheme,
            kind.accentHex,
            kind.displayName,
            report.subTheme.displayName,
            fallback = "Deployed ${kind.displayName} — ${report.subTheme.displayName}!",
        )
        sim.saveDirty = true
        sim.emitSaveSnapshot()
        sim.pushHudSnapshot()
    }

    fun handleEnterEndPortal() {
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.portalActive) {
            sim.showToast(
                R.string.toast_socket_all_eyes,
                0xFFA78BFA,
                sim.portalEyesSocketed,
                fallback = "Socket all 6 Ender Eyes first (${sim.portalEyesSocketed}/6).",
            )
            return
        }
        if (sim.activeDragon != null) {
            sim.showToast(R.string.toast_dragon_already_active, 0xFFC084FC, fallback = "The Ender Void Dragon is already soaring above!")
            return
        }
        sim.activeBoss = null
        sim.activeDragon = ActiveDragonState(0.5f, 7.5f, -6f)
        sim.audio.playBossHorn()
        sim.screenShake = 0.7f
        sim.showToast(
            R.string.toast_dragon_awakens,
            0xFFC084FC,
            fallback = "ENDER VOID DRAGON AWAKENS! Smash the 4 Crystals!",
        )
        sim.pushHudSnapshot()
    }
}
