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
    private var wrongToolToastTimer = 0f
    private var miningWearAccumSeconds = 0f
    private var miningNoiseAccumSeconds = 0f

    fun resetTimers() {
        breakingX = 0
        breakingY = -99
        breakingZ = 0
        placeHoldTimer = 0f
        wrongToolToastTimer = 0f
        miningWearAccumSeconds = 0f
        miningNoiseAccumSeconds = 0f
        sim.breakingStatusText = ""
        sim.breakingHintText = ""
    }

    private fun dismantleSkillSpecFor(
        blockId: Byte,
        def: com.example.game.core.BlockDef,
    ): com.example.game.core.SkillActionSpec? = when {
        blockId == BlockId.SUPPLY_CRATE ||
            blockId == BlockId.STORE_SHELF ||
            blockId == BlockId.PARK_BENCH ||
            blockId == BlockId.PLYWOOD_BARRICADE ||
            def.sound == com.example.game.core.SoundKind.WOOD ||
            def.requiredTool == ToolType.AXE -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.FABRICATION,
            difficulty = if (blockId == BlockId.PLYWOOD_BARRICADE) 1 else 0,
            requiredProficiencies = listOf(com.example.game.core.ProficiencyId.BASIC_CARPENTRY),
            successSkillXp = if (blockId == BlockId.PLYWOOD_BARRICADE) 22 else 16,
            failSkillXp = 2,
            successProfXp = if (blockId == BlockId.PLYWOOD_BARRICADE) 18 else 12,
            failProfXp = 3,
        )
        blockId == BlockId.SECURITY_SAFE ||
            blockId == BlockId.REINFORCED_FRAME ||
            blockId == BlockId.METAL_LOCKER ||
            blockId == BlockId.TOOL_BIN ||
            blockId == BlockId.SCRAP_PANEL ||
            blockId == BlockId.CORRUGATED_STEEL -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.MECHANICS,
            difficulty = if (blockId == BlockId.SECURITY_SAFE || blockId == BlockId.REINFORCED_FRAME) 2 else 1,
            requiredProficiencies = listOf(
                if (blockId == BlockId.REINFORCED_FRAME) com.example.game.core.ProficiencyId.WELDING
                else com.example.game.core.ProficiencyId.BASIC_MECHANICS,
            ),
            successSkillXp = 22,
            failSkillXp = 3,
            successProfXp = 18,
            failProfXp = 4,
        )
        blockId == BlockId.SNARE_TRAP -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.DEVICES,
            difficulty = 1,
            requiredProficiencies = listOf(com.example.game.core.ProficiencyId.TRAP_DISARMING),
            successSkillXp = 20,
            failSkillXp = 3,
            successProfXp = 16,
            failProfXp = 4,
        )
        blockId == BlockId.COMPUTER_TERMINAL -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.COMPUTERS,
            difficulty = 2,
            requiredProficiencies = listOf(com.example.game.core.ProficiencyId.SYSTEM_HACKING),
            successSkillXp = 24,
            failSkillXp = 4,
            successProfXp = 18,
            failProfXp = 5,
        )
        blockId == BlockId.CHAINLINK_FENCE -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.FABRICATION,
            difficulty = 1,
            requiredProficiencies = listOf(com.example.game.core.ProficiencyId.METALWORKING),
            successSkillXp = 20,
            failSkillXp = 2,
            successProfXp = 16,
            failProfXp = 3,
        )
        blockId == BlockId.DRYWALL ||
            blockId == BlockId.INDUSTRIAL_FLOOR -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.ELECTRONICS,
            difficulty = 0,
            requiredProficiencies = listOf(com.example.game.core.ProficiencyId.WIRING),
            successSkillXp = 18,
            failSkillXp = 2,
            successProfXp = 14,
            failProfXp = 3,
        )
        blockId == BlockId.DEAD_TURF ||
            blockId == BlockId.RUBBLE ||
            blockId == BlockId.COMMERCIAL_AWNING ||
            BlockId.isForageBush(blockId) ||
            blockId == BlockId.CROP_ROW ||
            blockId == BlockId.SWAMP_REEDS ||
            blockId == BlockId.WILD_GRASS_TUFT ||
            blockId == BlockId.FARM_LOAM ||
            blockId == BlockId.PASTURE_TURF ||
            blockId == BlockId.SWAMP_MUD -> com.example.game.core.SkillActionSpec(
            skill = com.example.game.core.SkillId.SURVIVAL,
            difficulty = 0,
            requiredProficiencies = listOf(com.example.game.core.ProficiencyId.FORAGING),
            successSkillXp = if (blockId == BlockId.FORAGE_BUSH_FULL) 18 else 16,
            failSkillXp = 2,
            successProfXp = if (blockId == BlockId.FORAGE_BUSH_FULL) 16 else 14,
            failProfXp = 3,
        )
        else -> null
    }

    private fun awardDismantleXp(
        blockId: Byte,
        def: com.example.game.core.BlockDef,
        succeeded: Boolean,
        announce: Boolean,
    ): String {
        val spec = dismantleSkillSpecFor(blockId, def) ?: return ""
        val (skillXp, profXpMap) = com.example.game.core.SkillActionResolver.resolveDismantleXp(spec, succeeded)
        val res = sim.adjustSkillXp(spec.skill, skillXp, announce = announce)
        for ((prof, pXp) in profXpMap) {
            sim.adjustProficiencyXp(prof, pXp, announce = announce)
        }
        return if (res.leveledUp) " (${spec.skill.label} Lv.${res.newLevel}!)"
        else if (res.delta > 0) " (+${res.delta} ${spec.skill.label} XP)"
        else ""
    }

    fun updateRaycastAndActions(dt: Float) {
        val (ox, oy, oz) = sim.getEyePosition()
        val (dx, dy, dz) = sim.getLookDirection()
        val isCddaMode = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
        val blockRayReach = if (isCddaMode) GameSimulation.CDDA_INTERACT_RAY_REACH else 5.6f
        val tapBlockRayReach = if (isCddaMode) GameSimulation.CDDA_INTERACT_RAY_REACH else 6.4f
        sim.targetHit = sim.world.raycast(ox, oy, oz, dx, dy, dz, blockRayReach, includeNonSolid = true)
            ?.takeIf { sim.isBlockInteractable(it.x, it.y, it.z) }
        val heldItemId = sim.slots[sim.selectedHotbarIndex].itemId
        val heldPlace = ItemRegistry.get(heldItemId)?.placeBlockId ?: BlockId.AIR
        sim.bridgePreviewTarget = if (sim.targetHit == null && sim.input.isSneaking && heldPlace != BlockId.AIR) {
            BlockMechanics.findAdjacentAirBridgeTarget(
                sim.world, ox, oy, oz, dx, dy, dz,
                sim.playerX, sim.playerY, sim.playerZ, GameSimulation.CROUCH_HEIGHT,
            )
        } else null
        sim.biomePreview = computeBiomePreviewNow()
        sim.furnitureSystem.updatePlacementPreview()

        val handsOccupied = sim.isHandsOccupiedForTraversal()
        val tapNdc = sim.input.pointerTapRay
        if (tapNdc != null) {
            sim.input.pointerTapRay = null
            if (handsOccupied) {
                sim.notifyHandsOccupied()
            } else if (sim.activeBlueprintId != null) {
                sim.furnitureSystem.placeGhostBlueprint()
            } else {
                val (ro, rd) = TouchInputMath.unprojectNdcRay(sim.renderInvVp, tapNdc.first, tapNdc.second)
                val tapCrystal = sim.combatAndAiSystem.findDragonCrystalInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
                val tapBoss = sim.combatAndAiSystem.findBossInMeleeCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
                val tapDragon = sim.combatAndAiSystem.findDragonInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
                val tapZombieReach = com.example.game.core.CombatSkillResolver.meleeReachDistance(heldItemId)
                val tapZombie = sim.zombieAndStealthSystem.pickZombieInAim(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], reach = tapZombieReach)
                val tapAnimal = sim.combatAndAiSystem.findAnimalInCone(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2])
                val held = sim.slots[sim.selectedHotbarIndex]
                val animalInteract = tapAnimal != null && held.itemId in listOf(
                    ItemId.BUCKET_EMPTY, ItemId.WHEAT, ItemId.WHEAT_SEEDS, ItemId.APPLE,
                )
                when {
                    tapCrystal != null -> sim.combatAndAiSystem.smashDragonCrystal(tapCrystal)
                    tapBoss != null -> {
                        val z = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                            ro[0], ro[1], ro[2], rd[0], rd[1], rd[2],
                            tapBoss.x, tapBoss.y, tapBoss.z, tapBoss.yaw,
                            entityHeight = (if (tapBoss.body.isCrawler()) 1.15f else 2.25f) * tapBoss.def.scale,
                            anatomy = tapBoss.body.anatomy,
                            isCrawler = tapBoss.body.isCrawler(),
                            entityWidth = 1.35f * tapBoss.def.scale,
                        )
                        sim.combatAndAiSystem.strikeBoss(tapBoss, hitZone = z)
                    }
                    tapDragon != null -> {
                        val z = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                            ro[0], ro[1], ro[2], rd[0], rd[1], rd[2],
                            tapDragon.x, tapDragon.y - 0.8f, tapDragon.z, tapDragon.yaw,
                            entityHeight = 2.2f,
                            anatomy = tapDragon.body.anatomy,
                            entityWidth = 5.4f,
                        )
                        sim.combatAndAiSystem.strikeDragon(tapDragon, hitZone = z)
                    }
                    tapZombie != null -> {
                        val z = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                            ro[0], ro[1], ro[2], rd[0], rd[1], rd[2],
                            tapZombie.x, tapZombie.y, tapZombie.z, tapZombie.yaw,
                            entityHeight = (if (tapZombie.body.isCrawler()) 0.82f else 1.84f) * tapZombie.variant.bodyScale,
                            anatomy = tapZombie.body.anatomy,
                            isCrawler = tapZombie.body.isCrawler(),
                            entityWidth = 0.85f * tapZombie.variant.widthScale,
                        )
                        sim.combatAndAiSystem.strikeZombie(tapZombie, hitZone = z)
                    }
                    animalInteract -> handlePlaceOrUse(
                        ro[0], ro[1], ro[2], rd[0], rd[1], rd[2],
                        sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], tapBlockRayReach, includeNonSolid = true)
                            ?.takeIf { sim.isBlockInteractable(it.x, it.y, it.z) },
                    )
                    tapAnimal != null -> {
                        val dims = com.example.game.core.AnimalDimensions.compute(tapAnimal.kind, tapAnimal.sizeScale, tapAnimal.isBaby)
                        val z = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                            ro[0], ro[1], ro[2], rd[0], rd[1], rd[2],
                            tapAnimal.x, tapAnimal.y, tapAnimal.z, tapAnimal.yaw,
                            entityHeight = dims.height,
                            anatomy = tapAnimal.body.anatomy,
                            entityWidth = dims.halfWidth * 2f,
                        )
                        sim.combatAndAiSystem.strikeAnimal(tapAnimal, hitZone = z)
                    }
                    else -> {
                        val tapHit = sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], tapBlockRayReach, includeNonSolid = true)
                            ?.takeIf { sim.isBlockInteractable(it.x, it.y, it.z) }
                        if (tapHit != null) {
                            sim.targetHit = tapHit
                            handlePlaceOrUse(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], tapHit)
                        } else {
                            handlePlaceOrUse(ox, oy, oz, dx, dy, dz, null)
                        }
                    }
                }
            }
        }

        if (sim.input.placeQueued) {
            sim.input.placeQueued = false
            placeHoldTimer = GameSimulation.PLACE_REPEAT_INTERVAL
            if (handsOccupied) {
                sim.notifyHandsOccupied()
            } else if (sim.activeBlueprintId != null) {
                sim.furnitureSystem.placeGhostBlueprint()
            } else {
                handlePlaceOrUse(ox, oy, oz, dx, dy, dz, sim.targetHit)
            }
        } else if (sim.input.isPlacing && sim.activeBlueprintId == null) {
            if (handsOccupied) {
                placeHoldTimer = 0f
                sim.notifyHandsOccupied()
            } else {
                placeHoldTimer -= dt
                if (placeHoldTimer <= 0f) {
                    placeHoldTimer = GameSimulation.PLACE_REPEAT_INTERVAL
                    handlePlaceOrUse(ox, oy, oz, dx, dy, dz, sim.targetHit)
                }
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
            sim.targetHit = sim.world.raycast(ro[0], ro[1], ro[2], rd[0], rd[1], rd[2], tapBlockRayReach, includeNonSolid = true)
                ?.takeIf { sim.isBlockInteractable(it.x, it.y, it.z) }
            mox = ro[0]; moy = ro[1]; moz = ro[2]
            mdx = rd[0]; mdy = rd[1]; mdz = rd[2]
        } else {
            mox = ox; moy = oy; moz = oz
            mdx = dx; mdy = dy; mdz = dz
        }

        val hitBoss = sim.combatAndAiSystem.findBossInMeleeCone(mox, moy, moz, mdx, mdy, mdz)
        val hitCrystal = sim.combatAndAiSystem.findDragonCrystalInCone(mox, moy, moz, mdx, mdy, mdz)
        val hitDragon = sim.combatAndAiSystem.findDragonInCone(mox, moy, moz, mdx, mdy, mdz)
        val zombieMeleeReach = com.example.game.core.CombatSkillResolver.meleeReachDistance(heldItemId)
        val hitZombie = sim.zombieAndStealthSystem.pickZombieInAim(mox, moy, moz, mdx, mdy, mdz, reach = zombieMeleeReach)
        val hitAnimal = sim.combatAndAiSystem.findAnimalInCone(mox, moy, moz, mdx, mdy, mdz)

        // Live aimed creature HUD readout showing aimed segment and all 6 body segments
        sim.aimedTargetCreatureHud = when {
            hitBoss != null -> {
                val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                    mox, moy, moz, mdx, mdy, mdz,
                    hitBoss.x, hitBoss.y, hitBoss.z, hitBoss.yaw,
                    entityHeight = (if (hitBoss.body.isCrawler()) 1.15f else 2.25f) * hitBoss.def.scale,
                    anatomy = hitBoss.body.anatomy,
                    isCrawler = hitBoss.body.isCrawler(),
                    entityWidth = 1.35f * hitBoss.def.scale,
                )
                hitBoss.body.toHudState(
                    name = hitBoss.def.name,
                    hp = hitBoss.hp,
                    maxHp = hitBoss.def.maxHp,
                    accentHex = hitBoss.def.accentColor.toLong() and 0xFFFFFFFFL,
                    lastHitLabel = "Aim: ${hitBoss.body.anatomy.labelFor(aimZone)}",
                )
            }
            hitDragon != null -> {
                val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                    mox, moy, moz, mdx, mdy, mdz,
                    hitDragon.x, hitDragon.y - 0.8f, hitDragon.z, hitDragon.yaw,
                    entityHeight = 2.2f,
                    anatomy = hitDragon.body.anatomy,
                    entityWidth = 5.4f,
                )
                hitDragon.body.toHudState(
                    name = "Ender Void Dragon",
                    hp = hitDragon.hp,
                    maxHp = hitDragon.maxHp,
                    accentHex = 0xFFA78BFA,
                    lastHitLabel = "Aim: ${hitDragon.body.anatomy.labelFor(aimZone)}",
                )
            }
            hitZombie != null -> {
                val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                    mox, moy, moz, mdx, mdy, mdz,
                    hitZombie.x, hitZombie.y, hitZombie.z, hitZombie.yaw,
                    entityHeight = (if (hitZombie.body.isCrawler()) 0.82f else 1.84f) * hitZombie.variant.bodyScale,
                    anatomy = hitZombie.body.anatomy,
                    isCrawler = hitZombie.body.isCrawler(),
                    entityWidth = 0.85f * hitZombie.variant.widthScale,
                )
                hitZombie.body.toHudState(
                    name = hitZombie.variant.label,
                    hp = hitZombie.hp,
                    maxHp = hitZombie.variant.maxHp,
                    accentHex = hitZombie.variant.accentHex,
                    lastHitLabel = "Aim: ${hitZombie.body.anatomy.labelFor(aimZone)}",
                )
            }
            hitAnimal != null -> {
                val dims = com.example.game.core.AnimalDimensions.compute(hitAnimal.kind, hitAnimal.sizeScale, hitAnimal.isBaby)
                val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                    mox, moy, moz, mdx, mdy, mdz,
                    hitAnimal.x, hitAnimal.y, hitAnimal.z, hitAnimal.yaw,
                    entityHeight = dims.height,
                    anatomy = hitAnimal.body.anatomy,
                    entityWidth = dims.halfWidth * 2f,
                )
                hitAnimal.body.toHudState(
                    name = hitAnimal.kind.displayName,
                    hp = hitAnimal.hp,
                    maxHp = hitAnimal.maxHp,
                    accentHex = 0xFF34D399,
                    lastHitLabel = "Aim: ${hitAnimal.body.anatomy.labelFor(aimZone)}",
                )
            }
            else -> null
        }

        if (sim.input.attackQueued) {
            sim.input.attackQueued = false
            if (handsOccupied) {
                sim.notifyHandsOccupied()
            } else {
                val heldId = sim.slots[sim.selectedHotbarIndex].itemId
            when {
                sim.scavengerItemsHandler.isFirearm(heldId) ->
                    sim.scavengerItemsHandler.tryFireGun(heldId, mox, moy, moz, mdx, mdy, mdz)
                heldId == ItemId.FRAG_GRENADE ->
                    sim.scavengerItemsHandler.tryThrowGrenade(mox, moy, moz, mdx, mdy, mdz)
                heldId == ItemId.FLASHLIGHT ->
                    sim.scavengerItemsHandler.tryUseUtilityOrSupply(heldId)
                hitCrystal != null -> sim.combatAndAiSystem.smashDragonCrystal(hitCrystal)
                hitBoss != null -> {
                    val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                        mox, moy, moz, mdx, mdy, mdz,
                        hitBoss.x, hitBoss.y, hitBoss.z, hitBoss.yaw,
                        entityHeight = (if (hitBoss.body.isCrawler()) 1.15f else 2.25f) * hitBoss.def.scale,
                        anatomy = hitBoss.body.anatomy,
                        isCrawler = hitBoss.body.isCrawler(),
                        entityWidth = 1.35f * hitBoss.def.scale,
                    )
                    sim.combatAndAiSystem.strikeBoss(hitBoss, hitZone = aimZone)
                }
                hitDragon != null -> {
                    val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                        mox, moy, moz, mdx, mdy, mdz,
                        hitDragon.x, hitDragon.y - 0.8f, hitDragon.z, hitDragon.yaw,
                        entityHeight = 2.2f,
                        anatomy = hitDragon.body.anatomy,
                        entityWidth = 5.4f,
                    )
                    sim.combatAndAiSystem.strikeDragon(hitDragon, hitZone = aimZone)
                }
                hitZombie != null -> {
                    val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                        mox, moy, moz, mdx, mdy, mdz,
                        hitZombie.x, hitZombie.y, hitZombie.z, hitZombie.yaw,
                        entityHeight = (if (hitZombie.body.isCrawler()) 0.82f else 1.84f) * hitZombie.variant.bodyScale,
                        anatomy = hitZombie.body.anatomy,
                        isCrawler = hitZombie.body.isCrawler(),
                        entityWidth = 0.85f * hitZombie.variant.widthScale,
                    )
                    sim.combatAndAiSystem.strikeZombie(hitZombie, hitZone = aimZone)
                }
                hitAnimal != null -> {
                    val dims = com.example.game.core.AnimalDimensions.compute(hitAnimal.kind, hitAnimal.sizeScale, hitAnimal.isBaby)
                    val aimZone = com.example.game.core.CreatureBodyPartMath.pickZoneFromRay(
                        mox, moy, moz, mdx, mdy, mdz,
                        hitAnimal.x, hitAnimal.y, hitAnimal.z, hitAnimal.yaw,
                        entityHeight = dims.height,
                        anatomy = hitAnimal.body.anatomy,
                        entityWidth = dims.halfWidth * 2f,
                    )
                    sim.combatAndAiSystem.strikeAnimal(hitAnimal, hitZone = aimZone)
                }
                else -> {
                    val hitWild = if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        sim.wildHygieneHandler.findWildTargetAlongRay(mox, moy, moz, mdx, mdy, mdz, maxDist = 3.4f)
                    } else null
                    val nearbyCorpse = if (hitWild == null && sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        sim.zombieAndStealthSystem.findNearbyUnpulpedCorpse(maxDist = 2.4f)
                    } else null
                    if (hitWild != null && sim.attackCooldown <= 0f) {
                        val heldDef = ItemRegistry.get(heldId)
                        val dmg = (heldDef?.attackDamage ?: 3.5f) * sim.effectiveStats.meleeDamageMultiplier
                        sim.attackCooldown = 0.34f
                        sim.swingProgress = 1f
                        sim.audio.playSword()
                        sim.wildHygieneHandler.damageWildEntity(hitWild, dmg, fromPlayer = true)
                    } else if (nearbyCorpse != null) {
                        sim.progressionAndLootSystem.startPulpCorpse(nearbyCorpse)
                    } else {
                        val profile = com.example.game.core.CombatSkillResolver.meleeProfile(heldId, sim.skills)
                        sim.swingProgress = 1f
                        sim.audio.playSword()
                        // Positive-only XP rule: missed swings still practice Melee + governing weapon skill
                        if (sim.attackCooldown <= 0f) {
                            sim.attackCooldown = 0.28f * profile.cooldownMultiplier
                            sim.adjustSkillXp(com.example.game.core.SkillId.MELEE, profile.whiffMeleeXp, announce = false)
                            sim.adjustSkillXp(profile.weaponSkill, profile.whiffWeaponXp, announce = false)
                        }
                    }
                }
            }
            }
        }

        if (handsOccupied && (sim.input.isMining || ptrMining)) {
            sim.breakProgress = 0f
            sim.breakingStatusText = ""
            sim.breakingHintText = ""
            miningWearAccumSeconds = 0f
            miningNoiseAccumSeconds = 0f
            sim.notifyHandsOccupied()
            return
        }

        if (sim.input.isMining || ptrMining) {
            if (hitCrystal != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.smashDragonCrystal(hitCrystal); sim.breakProgress = 0f; sim.breakingStatusText = ""; sim.breakingHintText = ""; return }
            if (hitBoss != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.strikeBoss(hitBoss); sim.breakProgress = 0f; sim.breakingStatusText = ""; sim.breakingHintText = ""; return }
            if (hitDragon != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.strikeDragon(hitDragon); sim.breakProgress = 0f; sim.breakingStatusText = ""; sim.breakingHintText = ""; return }
            if (hitZombie != null && sim.attackCooldown <= 0f) { sim.combatAndAiSystem.strikeZombie(hitZombie); sim.breakProgress = 0f; sim.breakingStatusText = ""; sim.breakingHintText = ""; return }

            val hit = sim.targetHit
            if (hit == null || !sim.isBlockInteractable(hit.x, hit.y, hit.z)) {
                sim.breakProgress = 0f
                sim.breakingStatusText = ""
                sim.breakingHintText = ""
                miningWearAccumSeconds = 0f
                miningNoiseAccumSeconds = 0f
                return
            }
            val blockId = sim.world.getBlock(hit.x, hit.y, hit.z)
            if (sim.blockDamageSystem.isUnbreakable(blockId)) {
                sim.breakProgress = 0f
                sim.breakingStatusText = ""
                sim.breakingHintText = ""
                miningWearAccumSeconds = 0f
                miningNoiseAccumSeconds = 0f
                return
            }
            if (hit.x != breakingX || hit.y != breakingY || hit.z != breakingZ) {
                breakingX = hit.x; breakingY = hit.y; breakingZ = hit.z
                miningWearAccumSeconds = 0f
                miningNoiseAccumSeconds = 0f
                sim.breakProgress = sim.blockDamageSystem.getDamageFraction(hit.x, hit.y, hit.z)
            }
            if (sim.swingProgress <= 0.1f) sim.swingProgress = 1f
            val def = BlockRegistry.get(blockId)
            val maxHp = sim.blockDamageSystem.maxDurability(blockId)
            val heldSlot = sim.slots[sim.selectedHotbarIndex]
            val heldId = heldSlot.itemId
            val heldDef = ItemRegistry.get(heldId)
            val heldToolType = heldDef?.toolType ?: ToolType.NONE
            val heldToolTier = heldDef?.toolTier ?: ToolTier.HAND
            val isCdda = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
            if (isCdda && blockId == BlockId.SECURITY_SAFE &&
                com.example.game.core.CddaLockSystem.isLocked(sim.world.worldSeed, hit.x, hit.y, hit.z, blockId, sim.unlockedContainers)
            ) {
                val res = sim.blockDamageSystem.applyDamage(
                    hit.x, hit.y, hit.z,
                    dt * 0.40f * maxHp,
                    maxFractionCap = 0.16f,
                    allowBreak = false,
                )
                sim.breakProgress = res.fraction
                sim.breakingStatusText = "${def.name} · Locked"
                sim.breakingHintText = "Use CRACK SAFE first"
                sim.miningHitSoundTimer -= dt
                if (sim.miningHitSoundTimer <= 0f) {
                    sim.miningHitSoundTimer = 0.28f
                    sim.audio.playHit(def.sound)
                    sim.spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 2, 0f)
                }
                wrongToolToastTimer -= dt
                if (wrongToolToastTimer <= 0f) {
                    wrongToolToastTimer = 1.25f
                    val xpRes = sim.adjustSkillXp(com.example.game.core.SkillId.DEVICES, 2, announce = false)
                    sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.SAFECRACKING, 2, announce = false)
                    sim.showToast("Safe is locked! Use CRACK SAFE (+${xpRes.delta} Devices XP)", com.example.game.core.SkillId.DEVICES.accentHex)
                }
                return
            }
            val failureReason = if (isCdda) BlockMechanics.toolFailureReason(def, heldToolType, heldToolTier) else null
            if (isCdda && failureReason != null) {
                // Keep cracking animation locked to the first couple frames (stages 0..1) and block dismantling
                val res = sim.blockDamageSystem.applyDamage(
                    hit.x, hit.y, hit.z,
                    dt * 0.45f * maxHp,
                    maxFractionCap = 0.18f,
                    allowBreak = false,
                )
                sim.breakProgress = res.fraction
                sim.breakingStatusText = "${def.name} · Blocked"
                sim.breakingHintText = failureReason
                sim.miningHitSoundTimer -= dt
                if (sim.miningHitSoundTimer <= 0f) {
                    sim.miningHitSoundTimer = 0.28f
                    sim.audio.playHit(def.sound)
                    sim.spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 2, def.emissive)
                }
                wrongToolToastTimer -= dt
                if (wrongToolToastTimer <= 0f) {
                    wrongToolToastTimer = 1.25f
                    val suffix = awardDismantleXp(blockId, def, succeeded = false, announce = false)
                    sim.showToast("$failureReason$suffix", 0xFFF59E0B)
                }
                return
            }
            wrongToolToastTimer = (wrongToolToastTimer - dt).coerceAtLeast(0f)

            val dmgDelta: Float
            if (isCdda) {
                val profile = com.example.game.core.CddaBlockDestructionRules.profileFor(blockId)
                val totalSec = com.example.game.core.CddaBlockDestructionRules.bruteForceSeconds(
                    blockId = blockId,
                    heldItemId = heldId,
                    skills = sim.skills,
                    cddaSpeed = sim.cddaSpeed,
                )
                dmgDelta = (dt / totalSec) * maxHp

                // Periodic heavy tool durability wear while brute-forcing mid-to-high tier blocks
                if (profile.heavyWear && !heldSlot.isEmpty) {
                    miningWearAccumSeconds += dt
                    val wearStep = profile.tier.wearIntervalSeconds
                    while (miningWearAccumSeconds >= wearStep) {
                        miningWearAccumSeconds -= wearStep
                        sim.tier5Handler.applyToolWearInSelectedSlot(ticks = 1)
                    }
                }
                // Loud periodic bashing noise and survivor exertion
                miningNoiseAccumSeconds += dt
                if (miningNoiseAccumSeconds >= 2.2f) {
                    miningNoiseAccumSeconds -= 2.2f
                    sim.zombieAndStealthSystem.emitNoise(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, profile.noiseDb * 0.85f)
                    sim.cddaSurvival.addExertion(profile.tier.exertionPerPulse)
                }

                val res = sim.blockDamageSystem.applyDamage(hit.x, hit.y, hit.z, dmgDelta)
                sim.breakProgress = res.fraction
                val remainingSec = ((1f - res.fraction) * totalSec).coerceAtLeast(0.5f)
                val etaStr = com.example.game.core.CddaBlockDestructionRules.formatDurationShort(remainingSec)
                val wearSuffix = if (profile.heavyWear) " · Heavy Wear" else ""
                sim.breakingStatusText = "${def.name} (${profile.tier.label}) · $etaStr$wearSuffix"
                val deconTarget = com.example.game.core.CddaBlockDestructionRules.unifiedDeconstructTargetFor(blockId)
                sim.breakingHintText = if (deconTarget != null) {
                    val deconSec = com.example.game.core.CddaBlockDestructionRules.resolvedDeconstructSeconds(
                        deconTarget, sim.skills, sim.cddaSpeed,
                    )
                    "Dismantle faster (${com.example.game.core.CddaBlockDestructionRules.formatDurationShort(deconSec)})"
                } else {
                    ""
                }

                sim.miningHitSoundTimer -= dt
                if (sim.miningHitSoundTimer <= 0f) {
                    sim.miningHitSoundTimer = 0.28f
                    sim.audio.playHit(def.sound)
                    sim.spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 3, def.emissive)
                }
                if (res.destroyed) {
                    sim.breakProgress = 0f
                    sim.breakingStatusText = ""
                    sim.breakingHintText = ""
                    miningWearAccumSeconds = 0f
                    miningNoiseAccumSeconds = 0f
                    finishBreakBlock(hit.x, hit.y, hit.z, blockId)
                }
            } else {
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
                dmgDelta = dt * speed * BlockDamageSystem.HARDNESS_TO_HP_SCALE
                val res = sim.blockDamageSystem.applyDamage(hit.x, hit.y, hit.z, dmgDelta)
                sim.breakProgress = res.fraction
                sim.breakingStatusText = ""
                sim.breakingHintText = ""
                sim.miningHitSoundTimer -= dt
                if (sim.miningHitSoundTimer <= 0f) {
                    sim.miningHitSoundTimer = 0.24f
                    sim.audio.playHit(def.sound)
                    sim.spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 3, def.emissive)
                }
                if (res.destroyed) {
                    sim.breakProgress = 0f
                    finishBreakBlock(hit.x, hit.y, hit.z, blockId)
                }
            }
        } else {
            wrongToolToastTimer = 0f
            miningWearAccumSeconds = 0f
            miningNoiseAccumSeconds = 0f
            sim.breakingStatusText = ""
            sim.breakingHintText = ""
            val hit = sim.targetHit
            sim.breakProgress = if (hit != null) sim.blockDamageSystem.getDamageFraction(hit.x, hit.y, hit.z) else 0f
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
            ContextActionKind.TOGGLE_DOOR -> hit?.let {
                val bid = sim.world.getBlock(it.x, it.y, it.z)
                val packed = GrowthNode.packCoord(it.x, it.y, it.z)
                val st = sim.blockStates[packed] ?: sim.world.getBlockState(it.x, it.y, it.z)
                when {
                    BlockOrientation.isDoorBarricadedBit(st) -> sim.furnitureSystem.pryDoorBarricade(it.x, it.y, it.z)
                    bid == BlockId.REINFORCED_DOOR -> sim.furnitureSystem.toggleReinforcedDoor(it.x, it.y, it.z)
                    else -> sim.redstoneAndUtilitySystem.toggleWoodDoor(it.x, it.y, it.z)
                }
            }
            ContextActionKind.TOGGLE_MANHOLE -> hit?.let {
                sim.redstoneAndUtilitySystem.toggleManhole(it.x, it.y, it.z)
            }
            ContextActionKind.TOGGLE_LEVER -> hit?.let { sim.redstoneAndUtilitySystem.toggleLever(it.x, it.y, it.z) }
            ContextActionKind.CYCLE_JUKEBOX -> hit?.let { sim.redstoneAndUtilitySystem.cycleJukeboxTrack(it.x, it.y, it.z) }
            ContextActionKind.USE_COMPOSTER -> hit?.let { sim.composterSystem.interact(it.x, it.y, it.z) }
            ContextActionKind.FORAGE_BUSH -> hit?.let { handleForageBush(it.x, it.y, it.z) }
            ContextActionKind.PICK_LOCK -> hit?.let {
                sim.progressionAndLootSystem.startLockAction(it.x, it.y, it.z, sim.world.getBlock(it.x, it.y, it.z))
            }
            ContextActionKind.CRACK_SAFE -> hit?.let {
                sim.progressionAndLootSystem.startLockAction(it.x, it.y, it.z, BlockId.SECURITY_SAFE)
            }
            ContextActionKind.DISARM_TRAP -> hit?.let {
                sim.progressionAndLootSystem.startLockAction(it.x, it.y, it.z, sim.world.getBlock(it.x, it.y, it.z))
            }
            ContextActionKind.HACK_TERMINAL -> hit?.let {
                sim.progressionAndLootSystem.startHackTerminal(it.x, it.y, it.z)
            }
            ContextActionKind.THIRD_RAIL_TAP -> hit?.let {
                placementHandler.interactThirdRail(it.x, it.y, it.z)
            }
            ContextActionKind.COLLECT_WATER -> {
                sim.tier5Handler.scoopNaturalWater()
            }
            ContextActionKind.WATER_CROP -> hit?.let {
                sim.farmingAndFireSystem.waterCropAt(it.x, it.y, it.z)
            }
            ContextActionKind.PULP_CORPSE -> {
                val corpse = sim.zombieAndStealthSystem.findNearbyUnpulpedCorpse()
                if (corpse != null) sim.progressionAndLootSystem.startPulpCorpse(corpse)
            }
            ContextActionKind.BUTCHER_ANIMAL_CORPSE -> {
                val ac = sim.cddaButchery.findNearestGroundCorpse(sim.playerX, sim.playerY, sim.playerZ)
                if (ac != null) {
                    if (ac.stage == com.example.game.core.ButcheryStage.INTACT) {
                        sim.tier5Handler.startFieldDressCorpse(ac.id)
                    } else {
                        sim.tier5Handler.startButcherCorpse(ac.id, onRack = false)
                    }
                }
            }
            ContextActionKind.INTERACT_BUTCHER_RACK -> hit?.let {
                sim.tier5Handler.handleInteractButcherRack(it.x, it.y, it.z, hangNearest = true)
            }
            ContextActionKind.BUILD_GHOST -> {
                sim.furnitureSystem.findTargetedGhost()?.let { g ->
                    sim.furnitureSystem.startBuildGhost(g.x, g.y, g.z)
                }
            }
            ContextActionKind.SLEEP_COT -> sim.handleRestOrSleep(4.0f)
            ContextActionKind.USE_WORKBENCH, ContextActionKind.USE_STOVE -> sim.onRequestOpenCraft()
            ContextActionKind.TOGGLE_CURTAIN -> hit?.let { sim.furnitureSystem.toggleWindowCurtain(it.x, it.y, it.z) }
            ContextActionKind.CLIMB_FENCE -> findClimbableFenceAhead()?.let { p ->
                sim.progressionAndLootSystem.startClimbFence(p.fenceX, p.fenceY, p.fenceZ)
            }
            ContextActionKind.DRAW_WATER_FIXTURE -> hit?.let {
                sim.tier5Handler.drawWaterFixture(it.x, it.y, it.z)
            }
            ContextActionKind.SIPHON_FUEL_FIXTURE -> hit?.let {
                val bid = if (sim.world.inBounds(it.x, it.y, it.z)) sim.world.getBlock(it.x, it.y, it.z) else BlockId.AIR
                if (bid == BlockId.FUEL_GENERATOR) {
                    sim.tier5Handler.siphonGeneratorFuel(it.x, it.y, it.z)
                } else {
                    sim.tier5Handler.siphonFuelFixture(it.x, it.y, it.z)
                }
            }
            ContextActionKind.REFUEL_FUEL_BARREL -> hit?.let {
                sim.tier5Handler.refuelFuelBarrel(it.x, it.y, it.z)
            }
            ContextActionKind.GATHER_BRASS -> sim.tier5Handler.gatherNearbyBrass()
            ContextActionKind.CLEAN_BLOOD -> sim.cddaBloodDecals.findNearestWithin(sim.playerX, sim.playerY, sim.playerZ, maxDist = 1.9f)?.let { d ->
                sim.tier5Handler.cleanBloodDecal(d.id)
            }
            ContextActionKind.LISTEN_DOOR -> hit?.let {
                sim.furnitureSystem.listenAtDoor(it.x, it.y, it.z)
            }
            ContextActionKind.RETRIEVE_PACK -> {
                sim.findNearestDroppedPack(maxDist = 2.2f)?.let { pack ->
                    sim.retrieveDroppedPack(pack.id)
                }
            }
            ContextActionKind.PLANT_C4 -> hit?.let {
                sim.plantC4Charge(it.x, it.y, it.z)
            }
            ContextActionKind.NONE -> Unit
        }
    }

    fun computeSecondaryContextPrompt(): ContextActionPrompt? {
        if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) return null
        val hit = sim.targetHit ?: return null
        if (!sim.isBlockWithinCloseReach(hit.x, hit.y, hit.z)) return null
        if (!sim.world.inBounds(hit.x, hit.y, hit.z)) return null
        val bid = sim.world.getBlock(hit.x, hit.y, hit.z)
        if (BlockId.isDoorBlock(bid) && !sim.redstoneAndUtilitySystem.isDoorOpen(hit.x, hit.y, hit.z)) {
            return ContextActionPrompt(ContextActionKind.LISTEN_DOOR, "LISTEN AT DOOR")
        }
        if (bid == BlockId.FUEL_BARREL) {
            val st = sim.cddaFuelFixtures.stateFor(hit.x, hit.y, hit.z, bid) ?: return null
            if (st.charges in 1 until st.maxCharges) {
                return ContextActionPrompt(ContextActionKind.REFUEL_FUEL_BARREL, "REFUEL BARREL")
            }
        }
        return null
    }

    fun handleSecondaryContextAction() {
        val prompt = computeSecondaryContextPrompt() ?: return
        val hit = sim.targetHit ?: return
        when (prompt.kind) {
            ContextActionKind.LISTEN_DOOR -> sim.furnitureSystem.listenAtDoor(hit.x, hit.y, hit.z)
            ContextActionKind.REFUEL_FUEL_BARREL -> sim.tier5Handler.refuelFuelBarrel(hit.x, hit.y, hit.z)
            else -> Unit
        }
    }

    private fun findClimbableFenceAhead(): com.example.game.core.FenceClimbPreview? {
        if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) return null
        val hit = sim.targetHit
        if (hit != null && sim.world.inBounds(hit.x, hit.y, hit.z) &&
            com.example.game.core.CddaTraversalRules.isClimbableFence(sim.world.getBlock(hit.x, hit.y, hit.z))
        ) {
            sim.progressionAndLootSystem.evaluateFenceClimbAt(hit.x, hit.y, hit.z)?.let { return it }
        }
        val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
        val fwdX = kotlin.math.sin(yawRad)
        val fwdZ = -kotlin.math.cos(yawRad)
        val footY = floor(sim.playerY + 0.05f).toInt()
        for (dist in floatArrayOf(0.85f, 1.25f)) {
            val fx = floor(sim.playerX + fwdX * dist).toInt()
            val fz = floor(sim.playerZ + fwdZ * dist).toInt()
            for (fy in intArrayOf(footY, footY + 1, footY - 1)) {
                if (!sim.world.inBounds(fx, fy, fz)) continue
                if (com.example.game.core.CddaTraversalRules.isClimbableFence(sim.world.getBlock(fx, fy, fz))) {
                    sim.progressionAndLootSystem.evaluateFenceClimbAt(fx, fy, fz)?.let { return it }
                }
            }
        }
        return null
    }

    fun handleForageBush(bx: Int, by: Int, bz: Int): Boolean {
        if (!sim.world.inBounds(bx, by, bz)) return false
        if (!sim.isBlockInteractable(bx, by, bz)) {
            sim.notifyTooFarToInteract("Move closer to forage this bush")
            return false
        }
        if (sim.world.getBlock(bx, by, bz) != BlockId.FORAGE_BUSH_FULL) return false

        val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
        val survLevel = sim.skills.getLevel(com.example.game.core.SkillId.SURVIVAL)
        val forageProg = sim.skills.getProficiencyProgress(com.example.game.core.ProficiencyId.FORAGING).progress
        val bonusChance = (0.15f + survLevel * 0.08f + forageProg * 0.25f).coerceAtMost(0.85f)

        val berries = when (district) {
            com.example.game.core.UrbanDistrict.SWAMP -> if (sim.rng.nextFloat() < 0.55f) 1 else 0
            else -> 1 + if (sim.rng.nextFloat() < bonusChance) 1 else 0
        }
        val herbs = when (district) {
            com.example.game.core.UrbanDistrict.SWAMP -> 2 + if (sim.rng.nextFloat() < bonusChance) 1 else 0
            com.example.game.core.UrbanDistrict.FOREST, com.example.game.core.UrbanDistrict.WOODS ->
                1 + if (sim.rng.nextFloat() < bonusChance * 0.7f) 1 else 0
            else -> if (sim.rng.nextFloat() < 0.55f + bonusChance * 0.3f) 1 else 0
        }
        val kindling = if (sim.rng.nextFloat() < 0.45f) 1 else 0

        val parts = ArrayList<String>(3)
        if (berries > 0) {
            sim.spawnLootDrop(bx + 0.5f, by + 0.65f, bz + 0.5f, ItemId.WILD_BERRIES, berries)
            parts.add("${berries}× Berries")
        }
        if (herbs > 0) {
            sim.spawnLootDrop(bx + 0.5f, by + 0.65f, bz + 0.5f, ItemId.WILD_HERBS, herbs)
            parts.add("${herbs}× Herbs")
        }
        if (kindling > 0) {
            sim.spawnLootDrop(bx + 0.5f, by + 0.65f, bz + 0.5f, ItemId.KINDLING, kindling)
            parts.add("${kindling}× Kindling")
        }

        val def = BlockRegistry.get(BlockId.FORAGE_BUSH_FULL)
        sim.world.setBlock(bx, by, bz, BlockId.FORAGE_BUSH_BARE)
        sim.bushRegrowthTimers[GameSimulation.BushCoord(bx, by, bz)] = BUSH_REGROW_SECONDS
        sim.audio.playBreak(def.sound)
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 10, 0f)

        val forageSeconds = com.example.game.core.CddaMovementAndTime.actionSeconds(
            com.example.game.core.CddaMovementAndTime.COST_FORAGE_BUSH,
            sim.cddaSpeed,
        )
        sim.advanceCddaTime(forageSeconds)
        sim.swingProgress = 1f

        val skillRes = sim.adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, 20, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.FORAGING, 18, announce = false)
        val summary = if (parts.isEmpty()) "Wild Forage" else parts.joinToString(", ")
        val timeTag = "+${"%.1f".format(forageSeconds)}s"
        if (skillRes.leveledUp) {
            sim.audio.playLevelUp()
            sim.showToast("Foraged $summary · Survival Lv.${skillRes.newLevel}! ($timeTag)", com.example.game.core.SkillId.SURVIVAL.accentHex)
        } else {
            sim.showToast("Foraged $summary (+20 Survival · $timeTag)", com.example.game.core.SkillId.SURVIVAL.accentHex)
        }
        sim.saveDirty = true
        return true
    }

    fun computeContextPrompt(): ContextActionPrompt? {
        if (sim.activeBlueprintId != null) return null
        if (sim.isHandsOccupiedForTraversal()) return null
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
        val ghostHit = sim.furnitureSystem.findTargetedGhost()
        if (ghostHit != null) {
            val bp = com.example.game.core.CddaFurnitureCatalog.findById(ghostHit.blueprintId)
            return ContextActionPrompt(
                ContextActionKind.BUILD_GHOST,
                "BUILD ${bp?.name?.uppercase() ?: "BLUEPRINT"}",
            )
        }
        val heldPlaceBlockId = ItemRegistry.get(heldId)?.placeBlockId ?: BlockId.AIR
        val hit = sim.targetHit?.takeIf { sim.isBlockInteractable(it.x, it.y, it.z) }
        if (hit != null) {
            val hitBlock = sim.world.getBlock(hit.x, hit.y, hit.z)
            if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG &&
                heldId == ItemId.C4_BREACHING_CHARGE &&
                hitBlock != BlockId.AIR && hitBlock != BlockId.BEDROCK
            ) {
                return ContextActionPrompt(
                    ContextActionKind.PLANT_C4,
                    if (BlockId.isDoorBlock(hitBlock)) "PLANT C4 ON DOOR" else "PLANT C4 CHARGE",
                )
            }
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
                BlockId.STORAGE_CRATE -> return ContextActionPrompt(
                    ContextActionKind.OPEN_CHEST,
                    "OPEN CRATE",
                )
                BlockId.BUILT_LOCKER -> return ContextActionPrompt(
                    ContextActionKind.OPEN_CHEST,
                    "OPEN LOCKER",
                )
                BlockId.CANVAS_COT -> return ContextActionPrompt(
                    ContextActionKind.SLEEP_COT,
                    "SLEEP IN COT",
                )
                BlockId.IMPROVISED_WORKBENCH -> return ContextActionPrompt(
                    ContextActionKind.USE_WORKBENCH,
                    "WORKBENCH CRAFT",
                )
                BlockId.WOOD_STOVE -> return ContextActionPrompt(
                    ContextActionKind.USE_STOVE,
                    "COOK / CRAFT",
                )
                BlockId.BUTCHER_RACK -> {
                    val key = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
                    val rack = sim.cddaButchery.butcherRacks[key]
                    val label = if (rack?.hangingCorpseId != null) "BUTCHER CARCASS" else "HANG CARCASS"
                    return ContextActionPrompt(ContextActionKind.INTERACT_BUTCHER_RACK, label)
                }
                BlockId.RAIN_PUDDLE, BlockId.TOILET, BlockId.SINK -> {
                    val st = sim.cddaWaterFixtures.stateFor(hit.x, hit.y, hit.z, hitBlock)
                    val name = BlockRegistry.get(hitBlock).name.uppercase()
                    val label = if (st != null && st.charges > 0) "DRAW $name (${st.charges}/${st.maxCharges})" else "$name (DRY)"
                    return ContextActionPrompt(ContextActionKind.DRAW_WATER_FIXTURE, label)
                }
                BlockId.FUEL_BARREL -> {
                    val st = sim.cddaFuelFixtures.stateFor(hit.x, hit.y, hit.z, hitBlock)
                    return if (st != null && st.charges > 0) {
                        ContextActionPrompt(ContextActionKind.SIPHON_FUEL_FIXTURE, "SIPHON BARREL (${st.charges}/${st.maxCharges})")
                    } else {
                        ContextActionPrompt(ContextActionKind.REFUEL_FUEL_BARREL, "REFUEL BARREL (0/${st?.maxCharges ?: com.example.game.core.FuelFixtureManager.BARREL_CAPACITY})")
                    }
                }
                BlockId.GAS_PUMP -> {
                    val st = sim.cddaFuelFixtures.stateFor(hit.x, hit.y, hit.z, hitBlock)
                    val label = if (st != null && st.charges > 0) "SIPHON GAS PUMP (${st.charges}/${st.maxCharges})" else "GAS PUMP (EMPTY)"
                    return ContextActionPrompt(ContextActionKind.SIPHON_FUEL_FIXTURE, label)
                }
                BlockId.SIGN -> return ContextActionPrompt(
                    ContextActionKind.EDIT_SIGN,
                    UiText.Resource(R.string.prompt_edit_sign, fallback = "EDIT SIGN"),
                )
                BlockId.WOOD_DOOR -> {
                    val baseY = sim.redstoneAndUtilitySystem.doorBaseY(hit.x, hit.y, hit.z)
                    val state = sim.blockStates[GrowthNode.packCoord(hit.x, baseY, hit.z)]
                        ?: sim.world.getBlockState(hit.x, baseY, hit.z)
                    return when {
                        BlockOrientation.isDoorBarricadedBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "PRY BARRICADE",
                        )
                        BlockOrientation.isDoorLockedBit(state) -> ContextActionPrompt(
                            ContextActionKind.PICK_LOCK,
                            "PICK LOCK",
                        )
                        BlockOrientation.isDoorOpenBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            UiText.Resource(R.string.prompt_close_door, fallback = "CLOSE DOOR"),
                        )
                        else -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            UiText.Resource(R.string.prompt_open_door, fallback = "OPEN DOOR"),
                        )
                    }
                }
                BlockId.REINFORCED_DOOR -> {
                    val baseY = sim.redstoneAndUtilitySystem.doorBaseY(hit.x, hit.y, hit.z)
                    val state = sim.blockStates[GrowthNode.packCoord(hit.x, baseY, hit.z)]
                        ?: sim.world.getBlockState(hit.x, baseY, hit.z)
                    return when {
                        BlockOrientation.isDoorBarricadedBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "PRY BARRICADE",
                        )
                        BlockOrientation.isDoorLockedBit(state) -> ContextActionPrompt(
                            ContextActionKind.PICK_LOCK,
                            "PICK LOCK",
                        )
                        BlockOrientation.isDoorOpenBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "CLOSE DOOR",
                        )
                        BlockOrientation.isDoorLatchedBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "UNLATCH & OPEN",
                        )
                        else -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "OPEN DOOR",
                        )
                    }
                }
                BlockId.BUNKER_DOOR -> {
                    val baseY = sim.redstoneAndUtilitySystem.doorBaseY(hit.x, hit.y, hit.z)
                    val state = sim.blockStates[GrowthNode.packCoord(hit.x, baseY, hit.z)]
                        ?: sim.world.getBlockState(hit.x, baseY, hit.z)
                    return when {
                        BlockOrientation.isDoorBarricadedBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "PRY BARRICADE",
                        )
                        BlockOrientation.isDoorLockedBit(state) -> ContextActionPrompt(
                            ContextActionKind.PICK_LOCK,
                            "PICK LOCK",
                        )
                        BlockOrientation.isDoorOpenBit(state) -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "CLOSE VAULT DOOR",
                        )
                        else -> ContextActionPrompt(
                            ContextActionKind.TOGGLE_DOOR,
                            "OPEN VAULT DOOR",
                        )
                    }
                }
                BlockId.IRON_DOOR -> {
                    val baseY = sim.redstoneAndUtilitySystem.doorBaseY(hit.x, hit.y, hit.z)
                    val state = sim.blockStates[GrowthNode.packCoord(hit.x, baseY, hit.z)]
                        ?: sim.world.getBlockState(hit.x, baseY, hit.z)
                    if (BlockOrientation.isDoorBarricadedBit(state)) {
                        return ContextActionPrompt(ContextActionKind.TOGGLE_DOOR, "PRY BARRICADE")
                    }
                    if (BlockOrientation.isDoorLockedBit(state)) {
                        return ContextActionPrompt(ContextActionKind.PICK_LOCK, "PICK LOCK")
                    }
                }
                BlockId.MANHOLE_HATCH -> {
                    val isOpen = sim.redstoneAndUtilitySystem.isManholeOpen(hit.x, hit.y, hit.z)
                    return ContextActionPrompt(
                        ContextActionKind.TOGGLE_MANHOLE,
                        if (isOpen) "CLOSE MANHOLE" else "OPEN MANHOLE",
                    )
                }
                BlockId.CRACKED_GLASS, BlockId.VOID_GLASS, BlockId.SOLAR_GLASS -> {
                    if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        return ContextActionPrompt(
                            ContextActionKind.TOGGLE_CURTAIN,
                            "CLOSE CURTAIN",
                        )
                    }
                }
                BlockId.WINDOW_CURTAIN_CLOSED -> {
                    if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        return ContextActionPrompt(
                            ContextActionKind.TOGGLE_CURTAIN,
                            "OPEN CURTAIN",
                        )
                    }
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
                BlockId.FORAGE_BUSH_FULL -> return ContextActionPrompt(
                    ContextActionKind.FORAGE_BUSH,
                    UiText.Resource(R.string.prompt_forage_bush, fallback = "FORAGE BUSH"),
                )
                BlockId.FARMLAND, BlockId.FARMLAND_WET,
                BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2, BlockId.WHEAT_3,
                BlockId.MELON, BlockId.PUMPKIN -> {
                    if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        val cropInfo = sim.farmingAndFireSystem.inspectCropAt(hit.x, hit.y, hit.z)
                        if (cropInfo != null && sim.farmingAndFireSystem.hasCarriedWaterForCrop() && cropInfo.moisturePercent < 98) {
                            return ContextActionPrompt(
                                ContextActionKind.WATER_CROP,
                                "WATER · ${cropInfo.toPromptLabel()}",
                            )
                        }
                    }
                }
                BlockId.SECURITY_SAFE -> {
                    return if (com.example.game.core.CddaLockSystem.isLocked(sim.world.worldSeed, hit.x, hit.y, hit.z, hitBlock, sim.unlockedContainers)) {
                        ContextActionPrompt(
                            ContextActionKind.CRACK_SAFE,
                            UiText.Resource(R.string.prompt_crack_safe, fallback = "CRACK SAFE"),
                        )
                    } else {
                        ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN SAFE")
                    }
                }
                BlockId.METAL_LOCKER, BlockId.TOOL_BIN -> {
                    return if (com.example.game.core.CddaLockSystem.isLocked(sim.world.worldSeed, hit.x, hit.y, hit.z, hitBlock, sim.unlockedContainers)) {
                        ContextActionPrompt(
                            ContextActionKind.PICK_LOCK,
                            UiText.Resource(R.string.prompt_pick_lock, fallback = "PICK LOCK"),
                        )
                    } else {
                        val label = if (hitBlock == BlockId.TOOL_BIN) "OPEN TOOL BIN" else "OPEN LOCKER"
                        ContextActionPrompt(ContextActionKind.OPEN_CHEST, label)
                    }
                }
                BlockId.SUPPLY_CRATE -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN CRATE")
                BlockId.STORE_SHELF -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN SHELF")
                BlockId.CDDA_BOOKSHELF -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN BOOKSHELF")
                BlockId.BOOKSHELF -> if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN BOOKSHELF")
                }
                BlockId.OFFICE_DESK -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN DESK")
                BlockId.DRESSER_CABINET -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN DRESSER")
                BlockId.KITCHEN_COUNTER -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN COUNTER")
                BlockId.WOODEN_TABLE -> return ContextActionPrompt(ContextActionKind.OPEN_CHEST, "OPEN TABLE")
                BlockId.SNARE_TRAP, BlockId.SPIKE_TRAP -> return ContextActionPrompt(
                    ContextActionKind.DISARM_TRAP,
                    UiText.Resource(R.string.prompt_disarm_trap, fallback = "DISARM TRAP"),
                )
                BlockId.FENCE, BlockId.CHAINLINK_FENCE -> {
                    if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        val preview = sim.progressionAndLootSystem.evaluateFenceClimbAt(hit.x, hit.y, hit.z)
                        if (preview != null) {
                            val secLabel = "%.1f".format(preview.durationSeconds)
                            return ContextActionPrompt(
                                ContextActionKind.CLIMB_FENCE,
                                "CLIMB FENCE (~${secLabel}s · ${preview.successPercent}%)",
                            )
                        }
                    }
                }
                BlockId.COMPUTER_TERMINAL -> {
                    val coord = com.example.game.core.ContainerCoord(hit.x, hit.y, hit.z)
                    val state = com.example.game.core.CddaTerminalSystem.stateAt(coord, sim.unlockedContainers, sim.terminalLockouts)
                    when (state) {
                        com.example.game.core.TerminalState.UNHACKED -> {
                            val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, hit.x, hit.z)
                            val preview = com.example.game.core.CddaTerminalSystem.previewHack(district, sim.skills)
                            return ContextActionPrompt(
                                ContextActionKind.HACK_TERMINAL,
                                UiText.Resource(
                                    R.string.prompt_hack_terminal,
                                    listOf(preview.successPercent),
                                    fallback = "HACK TERMINAL (${preview.successPercent}%)",
                                ),
                            )
                        }
                        com.example.game.core.TerminalState.LOCKED_OUT -> {
                            val rem = kotlin.math.ceil((sim.terminalLockouts[coord] ?: 0f).toDouble()).toInt().coerceAtLeast(1)
                            return ContextActionPrompt(
                                ContextActionKind.HACK_TERMINAL,
                                UiText.Resource(
                                    R.string.prompt_terminal_locked_out,
                                    listOf(rem),
                                    fallback = "LOCKED OUT (${rem}s)",
                                ),
                            )
                        }
                        com.example.game.core.TerminalState.HACKED -> {
                            return ContextActionPrompt(
                                ContextActionKind.HACK_TERMINAL,
                                UiText.Resource(
                                    R.string.prompt_open_terminal,
                                    emptyList(),
                                    fallback = "OPEN TERMINAL",
                                ),
                            )
                        }
                    }
                }
                BlockId.THIRD_RAIL -> {
                    if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                        val existing = sim.cddaPowerGrid.nodeAt(hit.x, hit.y, hit.z)
                        return when {
                            existing != null -> ContextActionPrompt(
                                ContextActionKind.THIRD_RAIL_TAP,
                                UiText.Resource(R.string.prompt_inspect_rail_tap, fallback = "INSPECT RAIL TAP"),
                            )
                            com.example.game.core.CddaPowerGridManager.canTapThirdRail(sim.skills) -> ContextActionPrompt(
                                ContextActionKind.THIRD_RAIL_TAP,
                                UiText.Resource(R.string.prompt_tap_third_rail, fallback = "TAP THIRD RAIL (400W)"),
                            )
                            else -> ContextActionPrompt(
                                ContextActionKind.THIRD_RAIL_TAP,
                                UiText.Resource(R.string.prompt_third_rail_locked, fallback = "THIRD RAIL (ELEC/DEV 3)"),
                            )
                        }
                    }
                }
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
        if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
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
        }
        if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
            val nearPack = sim.findNearestDroppedPack(maxDist = 2.2f)
            if (nearPack != null) {
                val packName = ItemRegistry.get(nearPack.packSlot.itemId)?.name?.uppercase() ?: "PACK"
                return ContextActionPrompt(ContextActionKind.RETRIEVE_PACK, "PICK UP $packName")
            }
            val animalCorpse = sim.cddaButchery.findNearestGroundCorpse(sim.playerX, sim.playerY, sim.playerZ)
            if (animalCorpse != null) {
                val actLabel = when (animalCorpse.stage) {
                    com.example.game.core.ButcheryStage.INTACT -> "FIELD DRESS"
                    com.example.game.core.ButcheryStage.FIELD_DRESSED -> "SKIN CARCASS"
                    else -> "QUARTER MEAT"
                }
                return ContextActionPrompt(ContextActionKind.BUTCHER_ANIMAL_CORPSE, actLabel)
            }
            val corpse = sim.zombieAndStealthSystem.findNearbyUnpulpedCorpse()
            if (corpse != null) {
                return ContextActionPrompt(
                    ContextActionKind.PULP_CORPSE,
                    UiText.Resource(R.string.prompt_pulp_corpse, fallback = "PULP CORPSE"),
                )
            }
            if (sim.inWaterNow) {
                return ContextActionPrompt(
                    ContextActionKind.COLLECT_WATER,
                    UiText.Resource(R.string.prompt_collect_water, fallback = "COLLECT WATER"),
                )
            }
            val fencePreview = findClimbableFenceAhead()
            if (fencePreview != null) {
                val secLabel = "%.1f".format(fencePreview.durationSeconds)
                return ContextActionPrompt(
                    ContextActionKind.CLIMB_FENCE,
                    "CLIMB FENCE (~${secLabel}s · ${fencePreview.successPercent}%)",
                )
            }
            val casingsNearby = sim.cddaFloorBrass.countCasingsWithin(sim.playerX, sim.playerY, sim.playerZ, maxDist = 2.0f)
            if (casingsNearby.total > 0) {
                val label = when {
                    casingsNearby.brass > 0 && casingsNearby.hulls > 0 -> "GATHER ${casingsNearby.brass} BRASS · ${casingsNearby.hulls} HULL"
                    casingsNearby.hulls > 0 -> "GATHER ${casingsNearby.hulls} SHOTGUN HULL${if (casingsNearby.hulls == 1) "" else "S"}"
                    else -> com.example.game.core.formatBrassPromptLabel(casingsNearby.brass).uppercase()
                }
                return ContextActionPrompt(
                    ContextActionKind.GATHER_BRASS,
                    label,
                )
            }
            val bloodNearby = sim.cddaBloodDecals.findNearestWithin(sim.playerX, sim.playerY, sim.playerZ, maxDist = 1.9f)
            if (bloodNearby != null) {
                return ContextActionPrompt(
                    ContextActionKind.CLEAN_BLOOD,
                    "CLEAN BLOOD STAIN",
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
        val held = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
            val failure = BlockMechanics.toolFailureReason(
                def,
                heldDef?.toolType ?: ToolType.NONE,
                heldDef?.toolTier ?: ToolTier.HAND,
            )
            if (failure != null) {
                sim.audio.playHit(def.sound)
                sim.showToast(failure, 0xFFF59E0B)
                awardDismantleXp(blockId, def, succeeded = false, announce = false)
                return
            }
        }
        sim.audio.playBreak(def.sound)
        sim.screenShake = 0.22f
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 14, def.emissive)
        val isCddaMode = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
        val cddaProfile = if (isCddaMode) com.example.game.core.CddaBlockDestructionRules.profileFor(blockId) else null
        if (isCddaMode && cddaProfile != null) {
            val noiseDb = if (BlockRegistry.isGlassBlock(blockId)) 58f else cddaProfile.noiseDb
            sim.zombieAndStealthSystem.emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, noiseDb)
            sim.cddaSurvival.addExertion(1.2f + cddaProfile.tier.exertionPerPulse)
        }

        if (isCddaMode &&
            (com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(held.itemId) ||
                held.itemId == ItemId.WELDING_TORCH ||
                com.example.game.core.CddaToolRepairCatalog.isRepairableToolOrWeapon(held.itemId))
        ) {
            val finishTicks = cddaProfile?.tier?.finishingWearTicks ?: 1
            sim.tier5Handler.applyToolWearInSelectedSlot(ticks = finishTicks)
        } else if (heldDef != null && heldDef.toolTier != ToolTier.HAND && heldDef.toolType != ToolType.NONE && held.durability > 0) {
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
            val wasLocked = com.example.game.core.CddaLockSystem.isLocked(
                sim.world.worldSeed, bx, by, bz, blockId, sim.unlockedContainers,
            )
            if (wasLocked) sim.unlockedContainers.add(com.example.game.core.ContainerCoord(bx, by, bz))
            sim.audio.playChest()
            val district = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
            val special = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, bx, bz).special
            val drops = com.example.game.core.CddaLootTables.rollPoiLoot(blockId, district, special, sim.rng)
            // Brute-force smashing damages part of the container's contents compared to careful deconstruction
            val keptDrops = when {
                isCddaMode && wasLocked && drops.size > 2 -> drops.dropLast(2)
                isCddaMode && drops.size > 1 -> drops.dropLast(1)
                else -> drops
            }
            for (d in keptDrops) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, d.itemId, d.count)
            }
            val matDrops = if (isCddaMode) {
                com.example.game.core.CddaBlockDestructionRules.smashedSalvageDropsFor(blockId, sim.rng)
            } else {
                com.example.game.core.CddaLootTables.dismantleDropsFor(blockId, sim.rng)
            }
            for (d in matDrops) {
                sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, d.itemId, d.count)
            }
            sim.addXp(def.xpDrop)
            val spec = dismantleSkillSpecFor(blockId, def)
            if (spec != null) {
                awardDismantleXp(blockId, def, succeeded = true, announce = true)
            } else {
                sim.showToast(
                    R.string.toast_cdda_looted,
                    district.accentHex,
                    BlockRegistry.get(blockId).name,
                    fallback = "Smashed ${BlockRegistry.get(blockId).name}",
                )
            }
        } else if (blockId == BlockId.CHEST) {
            sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, bx, by, bz)
            if (isCddaMode) {
                for (d in com.example.game.core.CddaBlockDestructionRules.smashedSalvageDropsFor(blockId, sim.rng)) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, d.itemId, d.count)
                }
            } else {
                sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, BlockId.CHEST.toInt() and 0xFF, 1)
            }
        } else if (blockId == BlockId.PAINTING) {
            val variant = BlockOrientation.paintingVariant(sim.blockStates.remove(packed) ?: 0)
            sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, ItemRegistry.paintingItemIdForVariant(variant), 1)
        } else if (isCddaMode) {
            if (com.example.game.core.CddaFurnitureCatalog.blueprintForBlock(blockId) != null) {
                sim.furnitureSystem.spawnSmashedFurnitureDrops(bx, by, bz, blockId)
                if (def.xpDrop > 0) sim.addXp(def.xpDrop)
                awardDismantleXp(blockId, def, succeeded = true, announce = true)
            } else if (blockId == BlockId.WHEAT_3) {
                val plot = sim.cddaAgriculture.get(bx, by - 1, bz)
                val variant = plot?.cropVariant ?: com.example.game.core.CropVariant.WHEAT
                val bonus = com.example.game.core.CddaAgricultureManager.fertilityYieldBonus(plot?.fertilityTier ?: 0)
                val qty = variant.baseYield + bonus
                sim.spawnLootDrop(bx + 0.5f, by + 0.55f, bz + 0.5f, variant.harvestItemId, qty)
                sim.spawnLootDrop(bx + 0.5f, by + 0.55f, bz + 0.5f, variant.seedItemId, 1 + sim.rng.nextInt(2))
                if (def.xpDrop > 0) sim.addXp(def.xpDrop)
                awardDismantleXp(blockId, def, succeeded = true, announce = true)
            } else {
                if (BlockId.isPlayerStorageBlock(blockId)) {
                    sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, bx, by, bz)
                }
                if (blockId == BlockId.SMOKING_RACK || blockId == BlockId.COMPOSTER) {
                    val removedTan = sim.cddaTanning.removeAt(bx, by, bz)
                    if (removedTan != null && removedTan.outputReadyCount > 0) {
                        val outId = if (removedTan.kind == com.example.game.core.TanningStationKind.TANNING_VAT && removedTan.makeFurPelt) ItemId.FUR_PELT else removedTan.kind.outputItemId
                        sim.spawnLootDrop(bx + 0.5f, by + 0.8f, bz + 0.5f, outId, removedTan.outputReadyCount)
                    }
                }
                if (blockId == BlockId.FURNACE) {
                    val removedKiln = sim.cddaPotteryKiln.removeAt(bx, by, bz)
                    if (removedKiln != null && removedKiln.readyCount > 0 && removedKiln.readyItemId > 0) {
                        sim.spawnLootDrop(bx + 0.5f, by + 0.8f, bz + 0.5f, removedKiln.readyItemId, removedKiln.readyCount)
                    }
                }
                val matDrops = com.example.game.core.CddaBlockDestructionRules.smashedSalvageDropsFor(blockId, sim.rng)
                for (d in matDrops) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, d.itemId, d.count)
                }
                if (def.xpDrop > 0) sim.addXp(def.xpDrop)
                awardDismantleXp(blockId, def, succeeded = true, announce = true)
            }
            replaceBlock = BlockId.AIR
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
        sim.blockDamageSystem.clearDamage(bx, by, bz)
        if (BlockId.isForageBush(blockId)) {
            sim.bushRegrowthTimers.remove(GameSimulation.BushCoord(bx, by, bz))
        }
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
            if (replaceBlock == BlockId.AIR && BlockId.isDoorBlock(blockId)) {
                sim.redstoneAndUtilitySystem.removePairedDoorHalf(bx, by, bz, blockId)
            }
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

    companion object {
        const val BUSH_REGROW_SECONDS = 120f
    }
}
