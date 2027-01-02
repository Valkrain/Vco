package com.example.game.sim

import com.example.game.core.ActiveBossHud
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.BlockStateSave
import com.example.game.core.BossProgressRecord
import com.example.game.core.ChestSessionHud
import com.example.game.core.ChestSlotSave
import com.example.game.core.DragonHud
import com.example.game.core.FarmlandDryTimerSave
import com.example.game.core.FireTimerSave
import com.example.game.core.GrowthNodeSave
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PassiveAnimalSave
import com.example.game.core.ProgressionRegistry
import com.example.game.core.SaveSnapshot
import com.example.game.core.SignEditorHud
import com.example.game.core.SignTextSave
import com.example.game.core.WaterFlowSave
import com.example.game.core.TimeFreezeDebugWorldGenerator
import com.example.game.core.TimeFreezeState
import com.example.game.core.TraditionalWorldGenerator
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.core.WorldSeedCodec
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Owns new-world initialization, saved-world hydration, tracked-block index rebuilding,
 * core-block safety checks, atomic SaveSnapshot emission, and HudSnapshot publishing.
 */
internal class WorldPersistenceSystem(private val sim: GameSimulation) {
    fun initNewWorld(
        mode: WorldMode,
        saveNow: Boolean,
        slotId: String = WorldMetaData.DEFAULT_SLOT_ID,
        worldName: String = WorldMetaData.DEFAULT_WORLD_NAME,
        worldSeed: Long = 0L,
        characterBuild: com.example.game.core.CddaCharacterBuild? = null,
    ) {
        sim.slotId = slotId.ifBlank { WorldMetaData.DEFAULT_SLOT_ID }
        sim.worldName = worldName.ifBlank { WorldMetaData.DEFAULT_WORLD_NAME }
        sim.worldMode = mode
        sim.blocksMined = 0
        sim.phaseIndex = 0
        sim.discoveredBiomesMask = 0
        sim.seedBagDuplicateStreak = 0
        sim.placedBiomes.clear()
        sim.pendingBiomeRolls.clear()
        sim.biomePreview = null
        sim.dayTime = 0.22f
        sim.dayCount = 0
        sim.coreBlockId = BlockId.GRASS
        sim.portalUnlocked = false
        sim.portalEyesSocketed = 0
        sim.portalActive = false
        sim.dragonDefeatedCount = 0
        sim.dragonBestTimeMs = 0L
        sim.showVictoryBanner = false

        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        for (i in sim.bossProgress.indices) sim.bossProgress[i] = BossProgressRecord(i)
        sim.activeBoss = null
        sim.activeDragon = null
        sim.drops.clear()
        sim.particles.clear()
        sim.projectiles.clear()
        sim.shockwaves.clear()
        sim.animals.clear()
        sim.growthNodes.clear()
        sim.waterSources.clear()
        sim.flowingWater.clear()
        sim.sourceWave.clear()
        sim.lavaSources.clear()
        sim.flowingLava.clear()
        sim.lavaSourceWave.clear()
        sim.waterFlowSystem.resetTimer()
        sim.dryFarmlandTimers.clear()
        sim.chestInventories.clear()
        sim.signTexts.clear()
        sim.blockStates.clear()
        sim.poweredCoords.clear()
        sim.primedTnts.clear()
        sim.fishingBobber = null
        sim.coralDryTimers.clear()
        sim.activeChestCoord = null
        sim.activeSignCoord = null
        sim.activeJukeboxTrack = 0
        sim.activeJukeboxCoord = null
        sim.audio.stopJukebox()
        sim.composterSystem.resetTimers()
        sim.farmingAndFireSystem.resetTimers()
        sim.worldInteractionSystem.resetTimers()
        sim.physicsSystem.clearStatusEffects()
        sim.physicsSystem.resetTimers()
        sim.worldTime = 0f
        sim.simTime = 0f
        sim.timeScale = if (mode == WorldMode.TIME_FREEZE_DEBUG) 0f else 1f
        sim.timeFreezeState = if (mode == WorldMode.TIME_FREEZE_DEBUG) TimeFreezeState.FROZEN else TimeFreezeState.NONE
        sim.stamina = com.example.game.core.CddaMovementAndTime.MAX_STAMINA
        sim.maxStamina = com.example.game.core.CddaMovementAndTime.MAX_STAMINA
        sim.cddaSpeed = com.example.game.core.CddaMovementAndTime.BASE_SPEED
        sim.currentMoveCost = com.example.game.core.CddaMovementAndTime.BASE_MOVE_COST
        sim.currentMoveMode = com.example.game.core.CddaMoveMode.WALK
        sim.worldElapsedSeconds = com.example.game.core.CddaMovementAndTime.STARTING_CLOCK_SECONDS
        sim.flashlightOn = false
        sim.cddaBionics.reset()
        sim.cddaMutations.reset()
        sim.weakpoints.clear()
        sim.containerStore.clear()
        sim.activeContainerId = 0
        sim.zoneManager.clear()
        sim.zoneEditMode = false
        sim.zonePendingCornerX = null
        sim.zonePendingCornerZ = null
        sim.lastZoneSortSummary = ""
        sim.autoPickupSettings = com.example.game.core.AutoPickupSettings()
        sim.traitGearState.reset()
        sim.illnessState.reset()
        sim.mentalState.reset()
        sim.hallucinationAlpha = 0f
        sim.scentGrid.reset()
        sim.isDiving = false
        sim.isSinking = false
        sim.breathSeconds = com.example.game.core.CddaSwimmingRules.BASE_BREATH_SECONDS
        sim.maxBreathSeconds = com.example.game.core.CddaSwimmingRules.BASE_BREATH_SECONDS
        sim.aimHazardHandler.resetForNewCharacter()
        sim.wildHygieneHandler.reset()
        sim.furnitureSystem.releaseGrabbedFurniture(silent = true)
        sim.cddaTraps.clear()
        sim.cddaPowerGrid.clear()
        sim.pendingPowerCableSource = null
        sim.cddaPhysicalFluids.clear()
        sim.livestockHandler.clear()
        sim.cddaTanning.clear()
        sim.cddaPotteryKiln.clear()
        sim.cddaAgriculture.clear()
        sim.cddaBloodDecals.clear()
        sim.cddaFloorBrass.clear()
        sim.cddaWaterFixtures.clear()
        sim.cddaFuelFixtures.clear()
        sim.cddaMetabolism.reset()
        sim.cddaPreservation.reset()
        sim.cddaMetalwork.clear()
        sim.lodgedProjectiles.clear()
        sim.activeMetalworkCoord = null
        sim.isAimingThrow = false
        sim.throwPreviewArc = null
        sim.cddaFireAndSmoke.reset()
        sim.world.litWorklightCoords = emptySet()
        sim.world.darkenedLightCoords = emptySet()
        sim.worldUnlockLedger.clear()
        sim.cddaCraftQueue.clear()
        sim.cddaButchery.reset()
        sim.cddaBoilStations.reset()
        CddaFieldUtilities.clearCampFlares(sim)
        sim.activeTerminalCoord = null
        sim.activeTerminalShowLogs = false
        sim.terminalFlags.clear()
        sim.lockedDownDoors.clear()
        sim.silencedAlarms.clear()
        sim.droppedPacks.clear()
        sim.quickDrawRig = com.example.game.core.QuickDrawRigState()
        sim.armedC4Charges.clear()
        sim.activeNoisemakers.clear()
        sim.isBlocking = false
        sim.blockRaisedTimer = 0f
        sim.shoveCooldown = 0f
        sim.lastDoorListenReadout = ""
        sim.inspectedPowerNodeCoord = null
        sim.isGrippingLadder = false
        sim.grippedLadderCoord = null
        sim.input.waitHeld = false
        sim.input.isRunning = false
        sim.input.isSprinting = false
        sim.input.ladderClimbUpHeld = false
        sim.input.ladderClimbDownHeld = false
        sim.nextAnimalId = 1
        sim.activeFurnaceRecipeId = null
        sim.furnaceElapsed = 0f
        sim.furnaceFuelCharges = 0
        sim.cddaSurvival.resetFull()
        sim.zombieAndStealthSystem.clearAll()

        if (mode == WorldMode.TRADITIONAL) {
            val resolvedSeed = if (worldSeed != 0L) worldSeed else WorldSeedCodec.randomSeed()
            val gen = TraditionalWorldGenerator.generate(sim.world, resolvedSeed)
            for (chest in gen.chestLoot) {
                val packed = GrowthNode.packCoord(chest.x, chest.y, chest.z)
                val arr = Array(RedstoneAndUtilitySystem.CHEST_SLOTS) { InventorySlot() }
                chest.slots.take(arr.size).forEachIndexed { idx, slot -> arr[idx] = slot }
                sim.chestInventories[packed] = arr
            }
            for (sp in gen.animalSpawns) {
                if (sim.animals.size >= GameSimulation.MAX_ANIMALS) break
                sim.animals.add(
                    PassiveAnimalEntityState(
                        id = sim.nextAnimalId++,
                        kind = sp.kind,
                        x = sp.x,
                        y = sp.y,
                        z = sp.z,
                        yaw = 0f,
                        hp = 8f,
                        fedTimer = 0f,
                        produceTimer = 45f,
                        targetYaw = 0f,
                    ),
                )
            }
            sim.trackedAltars.clear()
            sim.trackedAltars.add(GrowthNode.packCoord(gen.altarX, gen.altarY, gen.altarZ))
            InventoryOps.addItem(sim.slots, ItemId.WOOD_PICKAXE, 1)
            InventoryOps.addItem(sim.slots, ItemId.WOOD_AXE, 1)
            InventoryOps.addItem(sim.slots, ItemId.WOOD_SWORD, 1)
            InventoryOps.addItem(sim.slots, BlockId.TORCH.toInt() and 0xFF, 16)
            InventoryOps.addItem(sim.slots, ItemId.BREAD, 6)
            InventoryOps.addItem(sim.slots, BlockId.OAK_PLANKS.toInt() and 0xFF, 16)
            sim.playerX = gen.spawnX
            sim.playerY = gen.spawnY
            sim.playerZ = gen.spawnZ
            sim.yaw = 0f
            sim.pitch = -8f
            sim.input.isSneaking = false
        } else if (mode == WorldMode.TIME_FREEZE_DEBUG) {
            val seed = if (worldSeed != 0L) worldSeed else WorldSeedCodec.randomSeed()
            val showcaseMobs = TimeFreezeDebugWorldGenerator.generate(
                world = sim.world,
                worldSeed = seed,
                generatedChunks = sim.cddaGeneratedChunks,
                initialRadiusChunks = sim.viewDistanceChunks,
            )
            sim.animals.addAll(showcaseMobs)
            sim.nextAnimalId = (showcaseMobs.maxOfOrNull { it.id } ?: 0) + 1
            sim.projectiles.addAll(
                TimeFreezeDebugWorldGenerator.buildShowcaseProjectiles(
                    originX = sim.world.spawnX,
                    originY = sim.world.spawnY,
                    originZ = sim.world.spawnZ,
                ),
            )
            sim.dayTime = 0.25f
            sim.currentDistrict = com.example.game.core.CddaDistrictGenerator.districtAt(
                worldSeed = sim.world.worldSeed,
                wx = floor(sim.world.spawnX).toInt(),
                wz = floor(sim.world.spawnZ).toInt(),
            )
            val resolvedBuild = characterBuild ?: com.example.game.core.CddaCharacterBuild.defaultSurvivor()
            sim.characterBuild = resolvedBuild
            sim.activeCharacterId = resolvedBuild.characterId
            sim.cddaCharacterDead = false
            val starterHotbar = if (characterBuild != null) {
                com.example.game.core.CddaCharacterRuntimeCodec.populateStarterSlotsForCharacter(
                    build = characterBuild,
                    targetSlots = sim.slots,
                )
            } else {
                populateClassicCddaDebugLoadout(sim.slots)
            }
            sim.selectedHotbarIndex = starterHotbar
            sim.playerX = sim.world.spawnX
            sim.playerY = sim.world.spawnY
            sim.playerZ = sim.world.spawnZ
            sim.yaw = 0f
            sim.pitch = -8f
            sim.input.isSneaking = false
            sim.overmapState.clear()
            sim.resetOvermapTracking()
            sim.updateOvermapScouting(announceElevation = false)
            sim.zombieAndStealthSystem.populateInitialChunks(sim.cddaGeneratedChunks)
            sim.refreshCddaMovementStats()
        } else {
            sim.world.resize(
                newChunksX = WorldGrid.CHUNKS_X,
                newChunksY = WorldGrid.CHUNKS_Y,
                newChunksZ = WorldGrid.CHUNKS_Z,
                newSeaLevel = WorldGrid.NO_SEA_LEVEL,
                traditional = false,
            )
            sim.world.worldSeed = 0L
            sim.world.altarX = WorldGrid.ALTAR_X
            sim.world.altarY = WorldGrid.ALTAR_Y
            sim.world.altarZ = WorldGrid.ALTAR_Z
            sim.world.portalX = WorldGrid.PORTAL_X
            sim.world.portalY = WorldGrid.PORTAL_Y
            sim.world.portalZ = WorldGrid.PORTAL_Z
            sim.world.spawnX = 0.5f
            sim.world.spawnY = 1.0f
            sim.world.spawnZ = if (mode == WorldMode.CLASSIC) 0.5f else 1.35f
            sim.world.generateStarterIsland(sim.coreBlockId, mode)
            sim.world.furnacesLit = false
            com.example.game.core.VoxelLightEngine.recomputeAll(sim.world, furnaceLit = false)

            InventoryOps.addItem(sim.slots, ItemId.WOOD_PICKAXE, 1)
            InventoryOps.addItem(sim.slots, ItemId.WOOD_SWORD, 1)
            InventoryOps.addItem(sim.slots, ItemId.APPLE, 4)
            if (mode == WorldMode.FORGIVING) {
                InventoryOps.addItem(sim.slots, BlockId.OAK_PLANKS.toInt(), 8)
                InventoryOps.addItem(sim.slots, ItemId.WHEAT_SEEDS, 2)
            } else {
                InventoryOps.addItem(sim.slots, BlockId.OAK_PLANKS.toInt(), 2)
            }
            sim.playerX = sim.world.spawnX
            sim.playerY = sim.world.spawnY
            sim.playerZ = sim.world.spawnZ
            sim.yaw = 0f
            sim.pitch = if (mode == WorldMode.CLASSIC) -65f else -20f
            sim.input.isSneaking = (mode == WorldMode.CLASSIC)
        }
        sim.weatherState.reset(sim.dayCount, sim.dayTime)

        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        sim.onGround = true
        sim.health = 20f; sim.maxHealth = 20f; sim.hunger = 20f
        sim.xp = 0; sim.level = 1
        sim.skills.reset()
        sim.resetAthleticsAccumulators()
        if (mode == WorldMode.TIME_FREEZE_DEBUG) {
            val build = sim.characterBuild
            for ((skillId, level) in build.profession.startingSkills) {
                val targetXp = (level * com.example.game.core.SkillProgress.XP_PER_LEVEL)
                    .coerceAtMost(com.example.game.core.SkillProgress.MAX_XP)
                val delta = targetXp - sim.skills.getXp(skillId)
                if (delta > 0) sim.skills.adjustXp(skillId, delta)
            }
            val eff = build.computeEffectiveStats()
            sim.cddaSurvival.applyMaxHpMultipliers(eff.limbHpMultiplier, eff.vitalHpMultiplier, healToFull = true)
            sim.syncScalarHealthFromLimbs()
            sim.refreshCddaMovementStats()
            sim.stamina = sim.maxStamina
        }
        sim.activeCraft = null
        sim.bushRegrowthTimers.clear()
        sim.unlockedContainers.clear()
        sim.terminalLockouts.clear()
        sim.blockDamage.clear()
        sim.ghostBlueprints.clear()
        sim.activeBlueprintId = null
        sim.blueprintPlacementPreview = null
        if (mode != WorldMode.TIME_FREEZE_DEBUG) {
            sim.overmapState.clear()
            sim.resetOvermapTracking()
            sim.selectedHotbarIndex = 0
            sim.characterBuild = com.example.game.core.CddaCharacterBuild.defaultSurvivor()
            sim.activeCharacterId = ""
            sim.cddaCharacterDead = false
        }
        sim.breakProgress = 0f
        sim.breakingStatusText = ""
        sim.breakingHintText = ""
        sim.hitFlashAlpha = 0f
        sim.voidRescueAlpha = 0f

        if (saveNow) {
            sim.hasExistingSave = true
            sim.saveDirty = true
            emitSaveSnapshot()
        }
        pushHudSnapshot()
    }

    private fun finiteFloat(value: Float, fallback: Float, min: Float, max: Float): Float =
        if (value.isFinite()) value.coerceIn(min, max) else fallback

    fun applyLoadedWorld(payload: WorldLoadPayload) {
        val m = payload.meta
        if (payload.isNewWorld) {
            sim.hasExistingSave = false
            initNewWorld(
                mode = WorldMode.FORGIVING,
                saveNow = false,
                slotId = m.slotId,
                worldName = m.worldName,
            )
            sim.loaded = true
            pushHudSnapshot()
            return
        }
        sim.hasExistingSave = true
        sim.slotId = m.slotId.ifBlank { WorldMetaData.DEFAULT_SLOT_ID }
        sim.worldName = m.worldName.ifBlank { WorldMetaData.DEFAULT_WORLD_NAME }
        sim.worldMode = m.worldMode
        sim.blocksMined = m.blocksMined.coerceAtLeast(0)
        sim.phaseIndex = m.phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)
        sim.discoveredBiomesMask = m.discoveredBiomesMask and com.example.game.core.BiomeRegistry.ALL_BIOMES_MASK
        sim.seedBagDuplicateStreak = m.seedBagDuplicateStreak.coerceAtLeast(0)
        sim.placedBiomes.clear()
        sim.placedBiomes.addAll(m.placedBiomes)
        sim.pendingBiomeRolls.clear()
        sim.biomePreview = null
        sim.dayTime = finiteFloat(m.dayTime, 0.22f, 0f, 1f)
        sim.worldTime = finiteFloat(m.worldTime, 0f, 0f, Float.MAX_VALUE)
        sim.simTime = sim.worldTime
        sim.timeScale = if (m.worldMode == WorldMode.TIME_FREEZE_DEBUG) 0f else 1f
        sim.timeFreezeState = if (m.worldMode == WorldMode.TIME_FREEZE_DEBUG) TimeFreezeState.FROZEN else TimeFreezeState.NONE
        sim.stamina = com.example.game.core.CddaMovementAndTime.MAX_STAMINA
        sim.maxStamina = com.example.game.core.CddaMovementAndTime.MAX_STAMINA
        sim.cddaSpeed = com.example.game.core.CddaMovementAndTime.BASE_SPEED
        sim.currentMoveCost = com.example.game.core.CddaMovementAndTime.BASE_MOVE_COST
        sim.currentMoveMode = com.example.game.core.CddaMoveMode.WALK
        val savedCddaClock = if (m.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CLK")
                ?.toDoubleOrNull()
                ?.takeIf { it.isFinite() && it >= 0.0 }
        } else {
            null
        }
        sim.worldElapsedSeconds = savedCddaClock ?: (
            com.example.game.core.CddaMovementAndTime.STARTING_CLOCK_SECONDS +
                sim.worldTime.toDouble().coerceAtLeast(0.0)
            )
        sim.flashlightOn = false
        sim.isGrippingLadder = false
        sim.grippedLadderCoord = null
        sim.input.waitHeld = false
        sim.input.isRunning = false
        sim.input.isSprinting = false
        sim.input.ladderClimbUpHeld = false
        sim.input.ladderClimbDownHeld = false
        // Derive lunar/day cycle position smoothly from elapsed world time without a DB schema migration
        sim.dayCount = if (savedCddaClock != null) {
            ((savedCddaClock - com.example.game.core.CddaMovementAndTime.STARTING_CLOCK_SECONDS)
                .coerceAtLeast(0.0) / 86_400.0).toInt().coerceAtLeast(0)
        } else {
            (sim.worldTime * com.example.game.core.CddaMovementAndTime.DAY_TIME_PER_SECOND).toInt().coerceAtLeast(0)
        }
        val isTrad = m.worldMode == WorldMode.TRADITIONAL
        val isStreaming = m.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val targetCx = if (m.chunksX > 0) m.chunksX else if (isTrad) WorldGrid.TRADITIONAL_CHUNKS_X else WorldGrid.CHUNKS_X
        val targetCy = if (m.chunksY > 0) m.chunksY else if (isTrad) WorldGrid.TRADITIONAL_CHUNKS_Y else WorldGrid.CHUNKS_Y
        val targetCz = if (m.chunksZ > 0) m.chunksZ else if (isTrad) WorldGrid.TRADITIONAL_CHUNKS_Z else WorldGrid.CHUNKS_Z
        sim.viewDistanceChunks = m.viewDistanceChunks.coerceIn(2, 10)
        if (isStreaming) {
            val wbParts = com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "WBND")?.split(',')
            val savedMinY = wbParts?.getOrNull(0)?.toIntOrNull()
            val savedCy = wbParts?.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 16) ?: targetCy
            val resolvedMinY = savedMinY ?: if (savedCy >= WorldGrid.CDDA_CHUNKS_Y) WorldGrid.CDDA_MIN_Y else -12
            sim.world.enableStreaming(newChunksY = savedCy, newSeaLevel = WorldGrid.NO_SEA_LEVEL, newMinY = resolvedMinY)
        } else {
            sim.world.resize(
                newChunksX = targetCx,
                newChunksY = targetCy,
                newChunksZ = targetCz,
                newSeaLevel = if (isTrad && m.seaLevel == WorldGrid.NO_SEA_LEVEL) WorldGrid.TRADITIONAL_SEA_LEVEL else m.seaLevel,
                traditional = isTrad,
            )
        }
        sim.world.worldSeed = m.worldSeed
        sim.world.altarX = m.altarX
        sim.world.altarY = m.altarY
        sim.world.altarZ = m.altarZ
        sim.world.portalX = m.portalX
        sim.world.portalY = m.portalY
        sim.world.portalZ = m.portalZ
        sim.world.spawnX = m.spawnX
        sim.world.spawnY = m.spawnY
        sim.world.spawnZ = m.spawnZ

        sim.playerX = if (isStreaming) {
            if (m.playerX.isFinite()) m.playerX else m.spawnX
        } else {
            finiteFloat(m.playerX, m.spawnX, sim.world.minX + 1f, sim.world.maxX.toFloat())
        }
        sim.playerY = finiteFloat(
            m.playerY,
            m.spawnY,
            if (isTrad || isStreaming) sim.world.minY + 1f else 1.0f,
            sim.world.maxY - 1f,
        )
        sim.playerZ = if (isStreaming) {
            if (m.playerZ.isFinite()) m.playerZ else m.spawnZ
        } else {
            finiteFloat(m.playerZ, m.spawnZ, sim.world.minZ + 1f, sim.world.maxZ.toFloat())
        }
        sim.yaw = if (m.yaw.isFinite()) m.yaw % 360f else 0f
        sim.pitch = finiteFloat(m.pitch, -18f, -GameSimulation.MAX_PITCH_DEG, GameSimulation.MAX_PITCH_DEG)
        sim.maxHealth = finiteFloat(m.maxHealth, 20f, 20f, 36f)
        sim.health = finiteFloat(m.health, sim.maxHealth, 1f, sim.maxHealth)
        sim.hunger = finiteFloat(m.hunger, 20f, 0f, 20f)
        sim.xp = m.xp.coerceAtLeast(0)
        sim.level = m.level.coerceAtLeast(1)
        val baseSkills = com.example.game.core.CddaLockSystem.baseSkillsPart(m.skillsBlob)
        sim.skills.decode(baseSkills)
        sim.unlockedContainers.clear()
        sim.unlockedContainers.addAll(com.example.game.core.CddaLockSystem.decodeUnlocked(baseSkills))
        sim.cddaSurvival.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "SURV"))
        sim.weatherState.reset(sim.dayCount, sim.dayTime)
        if (isStreaming) {
            sim.weatherState.deserialize(
                com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "WTHR"),
                sim.dayTime,
            )
        }
        sim.zombieAndStealthSystem.clearAll()
        com.example.game.core.ZombieEvolutionTable.deserializeEntities(
            encoded = com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "ZOMB"),
            outZombies = sim.zombieAndStealthSystem.zombies,
            outCorpses = sim.zombieAndStealthSystem.corpses,
            nextId = { sim.zombieAndStealthSystem.nextEntityId++ },
        )
        sim.zombieAndStealthSystem.decodePopulatedChunks(
            com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "ZPOP"),
        )
        if (isStreaming) {
            val loadedBuild = com.example.game.core.CddaCharacterBuild.deserialize(
                com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CBLD"),
            )
            sim.characterBuild = loadedBuild ?: com.example.game.core.CddaCharacterBuild.defaultSurvivor()
            sim.activeCharacterId = com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CHID")
                ?.ifBlank { sim.characterBuild.characterId }
                ?: sim.characterBuild.characterId
            sim.cddaCharacterDead = com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CALV") == "0"
            val cfl = com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CFL")
            sim.flashlightOn = cfl == "1"
            val eff = sim.characterBuild.computeEffectiveStats(
                pain = sim.cddaSurvival.effectivePain,
                fatigue = sim.cddaSurvival.fatigue,
                morale = sim.cddaSurvival.moraleTotal().toFloat(),
            )
            sim.effectiveStats = eff
            sim.cddaSurvival.applyMaxHpMultipliers(eff.limbHpMultiplier, eff.vitalHpMultiplier, healToFull = false)
            sim.syncScalarHealthFromLimbs()
            sim.cddaBionics.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "BION"))
            sim.cddaMutations.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "MUTS"))
            sim.cddaTraps.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "TRAP"))
            sim.cddaPowerGrid.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "GRID"))
            sim.cddaPowerGrid.deserializeCables(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CABLES"))
            sim.cddaPhysicalFluids.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "FLUIDS"))
            sim.cddaLivestock.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "LIVE"))
            sim.cddaTanning.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "TAN"))
            sim.cddaPotteryKiln.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "KILN"))
            sim.inspectedLivestockId = 0
            sim.cddaMetabolism.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "METB"))
            sim.cddaPreservation.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "PRES"))
            sim.cddaMetalwork.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "MW"))
            for (st in sim.cddaMetalwork.stations) {
                if (sim.world.inBounds(st.x, st.y, st.z)) {
                    sim.blockStates[GrowthNode.packCoord(st.x, st.y, st.z)] = st.kind.blockState
                }
            }
            com.example.game.core.CddaBallisticsAndThrowing.deserializeLodged(
                com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "LODG"),
                sim.lodgedProjectiles,
                nextId = { sim.nextLodgedId++ },
            )
            sim.cddaFireAndSmoke.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "FIRE"))
            sim.world.litWorklightCoords = emptySet()
            sim.syncWorklightLighting()
            sim.worldUnlockLedger.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "WUNL"))
            sim.cddaCraftQueue.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "QUEU"))
            sim.cddaCraftQueue.decodePaused(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "PCRF"))
            sim.cddaButchery.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CORP"))
            sim.cddaBoilStations.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "BOIL"))
            CddaFieldUtilities.clearCampFlares(sim)
            sim.activeTerminalCoord = null
            sim.activeTerminalShowLogs = false
            sim.terminalFlags.clear()
            sim.terminalFlags.putAll(
                com.example.game.core.CddaTerminalSystem.deserializeFlags(
                    com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "TERM"),
                ),
            )
            sim.cddaAgriculture.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "AGRI"))
            sim.cddaBloodDecals.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "BLD").orEmpty())
            sim.cddaFloorBrass.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "BRS").orEmpty())
            sim.cddaWaterFixtures.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "WFX").orEmpty())
            sim.cddaFuelFixtures.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "FFX").orEmpty())
            sim.world.darkenedLightCoords = decodeCoordSet(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "DLT"))
            sim.lockedDownDoors.clear()
            sim.lockedDownDoors.addAll(decodeCoordSet(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "LKD")))
            sim.silencedAlarms.clear()
            sim.silencedAlarms.addAll(decodeCoordSet(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "SAL")))
            sim.droppedPacks.clear()
            sim.droppedPacks.addAll(
                com.example.game.core.CddaRoomClearingRules.deserializeDroppedPacks(
                    com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "PACK"),
                ),
            )
            sim.quickDrawRig = com.example.game.core.CddaRoomClearingRules.deserializeQuickDrawRig(
                com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "HLST"),
            )
            sim.aimHazardHandler.resetForNewCharacter()
            sim.aimHazardHandler.restoreMartialArts(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "MART"))
            sim.aimHazardHandler.restoreHazards(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "HAZD"))
            sim.wildHygieneHandler.reset()
            sim.wildHygieneHandler.stimulantState.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "STIM"))
            sim.weakpoints.deserialize(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "WKPT"))
            sim.containerStore.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "CONT"))
            sim.activeContainerId = 0
            sim.zoneManager.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "ZONE"))
            sim.autoPickupSettings = com.example.game.core.AutoPickupSettings.decode(
                com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "APKP"),
            )
            sim.illnessState.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "ILLN"))
            sim.mentalState.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "MIND"))
            sim.traitGearState.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "TGR"))
            sim.containerStore.syncWithInventory(sim.slots)
            sim.scentGrid.reset()
            sim.isDiving = false
            sim.isSinking = false
            sim.maxBreathSeconds = com.example.game.core.CddaSwimmingRules.maxBreathSeconds(
                athleticsLevel = sim.skills.getLevel(com.example.game.core.SkillId.ATHLETICS),
                cardio = sim.cddaSurvival.cardio,
            )
            sim.breathSeconds = sim.maxBreathSeconds
            sim.furnitureSystem.releaseGrabbedFurniture(silent = true)
            sim.armedC4Charges.clear()
            sim.activeNoisemakers.clear()
            sim.isBlocking = false
            sim.blockRaisedTimer = 0f
            sim.shoveCooldown = 0f
            sim.lastDoorListenReadout = ""
            sim.inspectedPowerNodeCoord = null
            sim.refreshCddaMovementStats()
            sim.syncScalarHealthFromLimbs()
        } else {
            sim.cddaCharacterDead = false
            sim.cddaBionics.reset()
            sim.cddaMutations.reset()
            sim.weakpoints.clear()
            sim.containerStore.clear()
            sim.activeContainerId = 0
            sim.zoneManager.clear()
            sim.autoPickupSettings = com.example.game.core.AutoPickupSettings()
            sim.traitGearState.reset()
            sim.illnessState.reset()
            sim.mentalState.reset()
            sim.hallucinationAlpha = 0f
            sim.scentGrid.reset()
            sim.isDiving = false
            sim.isSinking = false
            sim.breathSeconds = com.example.game.core.CddaSwimmingRules.BASE_BREATH_SECONDS
            sim.maxBreathSeconds = com.example.game.core.CddaSwimmingRules.BASE_BREATH_SECONDS
            sim.cddaTraps.clear()
            sim.cddaPowerGrid.clear()
            sim.pendingPowerCableSource = null
            sim.cddaPhysicalFluids.clear()
            sim.livestockHandler.clear()
            sim.cddaTanning.clear()
            sim.cddaPotteryKiln.clear()
            sim.cddaAgriculture.clear()
            sim.cddaBloodDecals.clear()
            sim.cddaFloorBrass.clear()
            sim.cddaWaterFixtures.clear()
            sim.cddaFuelFixtures.clear()
            sim.cddaMetabolism.reset()
            sim.cddaPreservation.reset()
            sim.cddaMetalwork.clear()
            sim.lodgedProjectiles.clear()
            sim.cddaFireAndSmoke.reset()
            sim.world.litWorklightCoords = emptySet()
            sim.world.darkenedLightCoords = emptySet()
            sim.worldUnlockLedger.clear()
            sim.cddaCraftQueue.clearAll()
            sim.cddaButchery.reset()
            sim.cddaBoilStations.reset()
            CddaFieldUtilities.clearCampFlares(sim)
            sim.activeTerminalCoord = null
            sim.activeTerminalShowLogs = false
            sim.terminalFlags.clear()
            sim.lockedDownDoors.clear()
            sim.silencedAlarms.clear()
            sim.droppedPacks.clear()
            sim.quickDrawRig = com.example.game.core.QuickDrawRigState()
            sim.aimHazardHandler.resetForNewCharacter()
            sim.wildHygieneHandler.reset()
            sim.furnitureSystem.releaseGrabbedFurniture(silent = true)
            sim.armedC4Charges.clear()
            sim.activeNoisemakers.clear()
            sim.isBlocking = false
            sim.blockRaisedTimer = 0f
            sim.shoveCooldown = 0f
            sim.lastDoorListenReadout = ""
            sim.inspectedPowerNodeCoord = null
        }
        sim.terminalLockouts.clear()
        sim.blockDamage.clear()
        sim.ghostBlueprints.clear()
        sim.activeBlueprintId = null
        sim.blueprintPlacementPreview = null
        if (isStreaming) {
            val loadedGhosts = com.example.game.core.CddaFurnitureCatalog.decodeGhosts(
                com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "BLUE"),
            )
            for (g in loadedGhosts) {
                sim.ghostBlueprints[com.example.game.core.ContainerCoord(g.x, g.y, g.z)] = g
            }
            sim.overmapState.decode(com.example.game.core.CddaLockSystem.extractMetaSection(m.skillsBlob, "OMAP"))
            sim.resetOvermapTracking()
        } else {
            sim.overmapState.clear()
            sim.resetOvermapTracking()
        }
        sim.selectedHotbarIndex = m.selectedHotbarIndex.coerceIn(0, 8)
        sim.cameraMode = m.cameraMode
        sim.autoJump = m.autoJump
        sim.lookSensitivity = finiteFloat(m.lookSensitivity, 0.24f, 0.08f, 0.7f)
        sim.fov = finiteFloat(m.fov, 72f, 55f, 95f)
        sim.soundEnabled = m.soundEnabled
        sim.audio.enabled = m.soundEnabled
        sim.showFps = m.showFps
        sim.coreBlockId = if ((m.coreBlockId.toInt() and 0xFF) in 1..BlockId.MAX_ID) m.coreBlockId else BlockId.GRASS
        sim.portalUnlocked = m.portalUnlocked
        sim.portalEyesSocketed = m.portalEyesSocketed.coerceIn(0, 6)
        sim.portalActive = m.portalActive
        sim.dragonDefeatedCount = m.dragonDefeatedCount.coerceAtLeast(0)
        sim.dragonBestTimeMs = m.dragonBestTimeMs.coerceAtLeast(0L)
        sim.activeFurnaceRecipeId = m.activeFurnaceRecipeId
        sim.furnaceFuelCharges = m.furnaceFuelCharges.coerceAtLeast(0)
        sim.furnaceElapsed = finiteFloat(m.furnaceElapsed, 0f, 0f, 600f)
        sim.bowCooldown = 0f

        if (isStreaming) {
            sim.cddaGeneratedChunks.clear()
            val hadSavedPopulated = sim.zombieAndStealthSystem.populatedChunks.isNotEmpty()
            // Restore active streaming window from disk (or generate deterministically if missing)
            sim.updateCddaExploration()
            if (!hadSavedPopulated) {
                sim.zombieAndStealthSystem.markChunksPopulated(sim.cddaGeneratedChunks)
            }
            sim.currentDistrict = com.example.game.core.CddaDistrictGenerator.districtAt(
                worldSeed = sim.world.worldSeed,
                wx = floor(sim.playerX).toInt(),
                wz = floor(sim.playerZ).toInt(),
            )
        } else {
            val isLegacy18Layout = !isTrad && payload.chunks.size == WorldGrid.LEGACY_TOTAL_CHUNKS &&
                payload.chunks.all { it.first in 0 until WorldGrid.LEGACY_TOTAL_CHUNKS }
            for ((idx, bytes) in payload.chunks) {
                val targetIdx = if (isLegacy18Layout) {
                    WorldGrid.remapLegacy18ChunkIndex(idx) ?: continue
                } else {
                    idx
                }
                if (targetIdx in 0 until sim.world.totalChunks && bytes.size == WorldGrid.VOXELS_PER_CHUNK) {
                    bytes.copyInto(sim.world.chunks[targetIdx])
                }
            }
            if (!sim.world.isTraditional) {
                ensureSolidCoreBlock()
            }
        }
        sim.world.markAllDirty()
        sim.waterSources.clear()
        sim.flowingWater.clear()
        sim.sourceWave.clear()
        sim.lavaSources.clear()
        sim.flowingLava.clear()
        sim.lavaSourceWave.clear()
        sim.waterFlowSystem.resetTimer()
        for (wf in payload.waterFlow) {
            val wx = GrowthNode.unpackX(wf.packedCoord)
            val wy = GrowthNode.unpackY(wf.packedCoord)
            val wz = GrowthNode.unpackZ(wf.packedCoord)
            if (!sim.world.inBounds(wx, wy, wz)) continue
            val blockAt = sim.world.getBlock(wx, wy, wz)
            if (blockAt == BlockId.LAVA) {
                if (wf.isSource) {
                    sim.lavaSources.add(wf.packedCoord)
                    sim.lavaSourceWave[wf.packedCoord] = wf.wave.coerceIn(0, BlockMechanics.MAX_LAVA_WAVE)
                } else {
                    sim.flowingLava.add(wf.packedCoord)
                }
            } else {
                if (wf.isSource) {
                    sim.waterSources.add(wf.packedCoord)
                    sim.sourceWave[wf.packedCoord] = wf.wave.coerceIn(0, BlockMechanics.MAX_WATER_WAVE)
                } else {
                    sim.flowingWater.add(wf.packedCoord)
                }
            }
        }

        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        for ((idx, slot) in payload.slots) {
            if (idx in sim.slots.indices) sim.slots[idx] = slot
        }
        for (rec in payload.bossProgress) {
            if (rec.bossId in sim.bossProgress.indices) sim.bossProgress[rec.bossId] = rec
        }
        sim.animals.clear()
        for (a in payload.animals) {
            if (sim.animals.size >= GameSimulation.MAX_ANIMALS) break
            val kind = runCatching { AnimalKind.valueOf(a.kindName) }.getOrNull() ?: continue
            val safeSize = a.sizeScale.coerceIn(kind.minSizeVariance, kind.maxSizeVariance)
            val safeGrow = if (a.isBaby) a.growthTimer.coerceAtLeast(1f) else 0f
            sim.animals.add(
                PassiveAnimalEntityState(
                    id = a.id,
                    kind = kind,
                    x = a.x,
                    y = a.y,
                    z = a.z,
                    yaw = a.yaw,
                    hp = if (a.isBaby) 5f else 8f,
                    fedTimer = a.fedTimer,
                    produceTimer = a.produceTimer,
                    sizeScale = safeSize,
                    isBaby = a.isBaby,
                    growthTimer = safeGrow,
                    isSheared = a.isSheared,
                    woolRegrowTimer = if (a.isSheared) finiteFloat(a.woolRegrowTimer, GameSimulation.SHEEP_WOOL_REGROW_SECONDS, 0f, 600f) else 0f,
                    targetYaw = a.yaw,
                ),
            )
            if (a.id >= sim.nextAnimalId) sim.nextAnimalId = a.id + 1
        }
        sim.growthNodes.clear()
        for (g in payload.growthNodes) {
            val gx = GrowthNode.unpackX(g.packedCoord)
            val gy = GrowthNode.unpackY(g.packedCoord)
            val gz = GrowthNode.unpackZ(g.packedCoord)
            if (sim.world.inBounds(gx, gy, gz)) {
                sim.growthNodes[g.packedCoord] = GrowthNode(gx, gy, gz, g.blockId.toByte(), g.age, g.failedRolls.coerceAtLeast(0))
            }
        }
        sim.activeBoss = null
        sim.activeDragon = null
        sim.drops.clear()
        sim.projectiles.clear()
        sim.shockwaves.clear()
        sim.dryFarmlandTimers.clear()
        sim.farmingAndFireSystem.resetTimers()
        sim.worldInteractionSystem.resetTimers()
        sim.physicsSystem.clearStatusEffects()
        sim.physicsSystem.resetTimers()
        sim.burnTimer = finiteFloat(m.burnTimer, 0f, 0f, 30f)
        sim.poisonTimer = finiteFloat(m.poisonTimer, 0f, 0f, 30f)
        sim.slowTimer = finiteFloat(m.slowTimer, 0f, 0f, 30f)
        sim.chestInventories.clear()
        for (cs in payload.chestSlots) {
            if (cs.slotIndex in 0 until 27 && cs.itemId != 0 && cs.count > 0) {
                val arr = sim.chestInventories.getOrPut(cs.packedCoord) {
                    val cx = GrowthNode.unpackX(cs.packedCoord)
                    val cy = GrowthNode.unpackY(cs.packedCoord)
                    val cz = GrowthNode.unpackZ(cs.packedCoord)
                    val blockAt = if (sim.world.inBounds(cx, cy, cz)) sim.world.getBlock(cx, cy, cz) else BlockId.CHEST
                    val cap = maxOf(BlockId.storageCapacity(blockAt), cs.slotIndex + 1, RedstoneAndUtilitySystem.CHEST_SLOTS)
                    Array(cap) { InventorySlot() }
                }
                if (cs.slotIndex < arr.size) {
                    arr[cs.slotIndex] = InventorySlot(cs.itemId, cs.count, cs.durability, cs.enchant, cs.spoilSeconds)
                }
            }
        }
        sim.signTexts.clear()
        for (st in payload.signTexts) {
            val sx = GrowthNode.unpackX(st.packedCoord); val sy = GrowthNode.unpackY(st.packedCoord); val sz = GrowthNode.unpackZ(st.packedCoord)
            if (sim.world.inBounds(sx, sy, sz) && sim.world.getBlock(sx, sy, sz) == BlockId.SIGN && st.text.isNotBlank()) {
                sim.signTexts[st.packedCoord] = RedstoneAndUtilitySystem.normalizeSignText(st.text)
            }
        }
        sim.blockStates.clear()
        for (bs in payload.blockStates) {
            val bx = GrowthNode.unpackX(bs.packedCoord); val by = GrowthNode.unpackY(bs.packedCoord); val bz = GrowthNode.unpackZ(bs.packedCoord)
            if (sim.world.inBounds(bx, by, bz) && sim.world.getBlock(bx, by, bz) != BlockId.AIR) {
                sim.blockStates[bs.packedCoord] = bs.state
            }
        }
        sim.primedTnts.clear()
        sim.fishingBobber = null
        sim.coralDryTimers.clear()
        sim.activeChestCoord = null
        sim.activeSignCoord = null
        sim.activeJukeboxTrack = 0
        sim.activeJukeboxCoord = null
        sim.audio.stopJukebox()
        sim.composterSystem.resetTimers()
        rebuildTrackedWorldBlocks()
        for (timer in payload.farmlandDryTimers) {
            val tx = GrowthNode.unpackX(timer.packedCoord)
            val ty = GrowthNode.unpackY(timer.packedCoord)
            val tz = GrowthNode.unpackZ(timer.packedCoord)
            if (sim.world.inBounds(tx, ty, tz) && sim.world.getBlock(tx, ty, tz) == BlockId.FARMLAND) {
                sim.dryFarmlandTimers[timer.packedCoord] = finiteFloat(timer.elapsedSeconds, 0f, 0f, 28f)
            }
        }
        for (timer in payload.fireTimers) {
            val fx = GrowthNode.unpackX(timer.packedCoord)
            val fy = GrowthNode.unpackY(timer.packedCoord)
            val fz = GrowthNode.unpackZ(timer.packedCoord)
            if (sim.world.inBounds(fx, fy, fz) && sim.world.getBlock(fx, fy, fz) == BlockId.FIRE) {
                sim.activeFireTimers[timer.packedCoord] =
                    finiteFloat(timer.elapsedSeconds, 0f, 0f, GameSimulation.FIRE_BURNOUT_SECONDS)
            }
        }
        sim.redstoneAndUtilitySystem.recomputeRedstoneNetwork()
        sim.loaded = true
        pushHudSnapshot()
    }

    fun rebuildTrackedWorldBlocks() {
        sim.farmlandTiles.clear()
        sim.activeFireTimers.clear()
        sim.trackedCorals.clear()
        sim.trackedSculks.clear()
        sim.trackedBookshelves.clear()
        sim.trackedRedstoneBlocks.clear()
        sim.trackedAltars.clear()
        sim.trackedFurnaces.clear()
        sim.composterTimers.clear()
        for (cx in 0 until sim.world.chunksX) {
            val baseX = sim.world.originX(cx)
            for (cy in 0 until sim.world.chunksY) {
                val baseY = sim.world.originY(cy)
                for (cz in 0 until sim.world.chunksZ) {
                    val baseZ = sim.world.originZ(cz)
                    val chunk = sim.world.chunks[sim.world.chunkIndex(cx, cy, cz)]
                    for (ly in 0 until WorldGrid.CHUNK_SIZE) {
                        val wy = baseY + ly
                        for (lz in 0 until WorldGrid.CHUNK_SIZE) {
                            val wz = baseZ + lz
                            for (lx in 0 until WorldGrid.CHUNK_SIZE) {
                                val block = chunk[WorldGrid.voxelIndex(lx, ly, lz)]
                                val wx = baseX + lx
                                val packed = GrowthNode.packCoord(wx, wy, wz)
                                when (block) {
                                    BlockId.FARMLAND, BlockId.FARMLAND_WET -> sim.farmlandTiles.add(packed)
                                    BlockId.FIRE -> sim.activeFireTimers[packed] = 0f
                                    BlockId.CORAL -> sim.trackedCorals.add(packed)
                                    BlockId.SCULK -> sim.trackedSculks.add(packed)
                                    BlockId.BOOKSHELF -> sim.trackedBookshelves.add(packed)
                                    BlockId.ALTAR_PEDESTAL -> sim.trackedAltars.add(packed)
                                    BlockId.FURNACE -> sim.trackedFurnaces.add(packed)
                                    BlockId.COMPOSTER -> sim.composterSystem.hydrateTimerIfComposting(packed)
                                    BlockId.REDSTONE_WIRE, BlockId.REDSTONE_TORCH, BlockId.LEVER,
                                    BlockId.IRON_DOOR, BlockId.TNT -> sim.trackedRedstoneBlocks.add(packed)
                                    BlockId.LAVA -> {
                                        // Only auto-adopt legacy Skyblock lava blocks; natural Traditional lava lakes stay static
                                        if (!sim.world.isTraditional && packed !in sim.lavaSources && packed !in sim.flowingLava) {
                                            sim.lavaSources.add(packed)
                                            sim.lavaSourceWave[packed] = 0
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        val furnaceLit = sim.activeFurnaceRecipeId != null
        sim.world.furnacesLit = furnaceLit
        com.example.game.core.VoxelLightEngine.recomputeAll(sim.world, furnaceLit = furnaceLit)
    }

    /** Guarantees the repeatable One Block core at (0,0,0) is always solid so saves cannot trap players in a void loop. */
    fun ensureSolidCoreBlock() {
        val cur = sim.world.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z)
        if (!BlockRegistry.isSolid(cur)) {
            val safe = if (BlockRegistry.isSolid(sim.coreBlockId)) sim.coreBlockId else BlockId.GRASS
            sim.coreBlockId = safe
            sim.world.setBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z, safe)
            sim.saveDirty = true
        }
    }

    fun emitSaveSnapshot() {
        val chunkCopies = if (sim.world.isStreaming) {
            sim.flushDirtyStreamedColumns()
            emptyArray()
        } else {
            Array(sim.world.totalChunks) { i -> sim.world.chunks[i].copyOf() }
        }
        val slotCopies = Array(InventoryOps.TOTAL_SLOTS) { i -> sim.slots[i].copy() }
        val bossCopies = sim.bossProgress.toList()
        val animalCopies = sim.animals.map {
            PassiveAnimalSave(
                it.id, it.kind.name, it.x, it.y, it.z, it.yaw, it.fedTimer, it.produceTimer,
                sizeScale = it.sizeScale, isBaby = it.isBaby, growthTimer = it.growthTimer,
                isSheared = it.isSheared, woolRegrowTimer = it.woolRegrowTimer,
            )
        }
        val growthCopies = sim.growthNodes.values.map {
            GrowthNodeSave(it.packedCoord(), it.blockId.toInt(), it.age, it.failedRolls)
        }
        val waterFlowCopies = ArrayList<WaterFlowSave>(
            sim.waterSources.size + sim.flowingWater.size + sim.lavaSources.size + sim.flowingLava.size,
        )
        for (src in sim.waterSources) {
            waterFlowCopies.add(WaterFlowSave(src, isSource = true, wave = sim.sourceWave[src] ?: 0))
        }
        for (flw in sim.flowingWater) {
            if (flw !in sim.waterSources) {
                waterFlowCopies.add(WaterFlowSave(flw, isSource = false, wave = 0))
            }
        }
        for (src in sim.lavaSources) {
            waterFlowCopies.add(WaterFlowSave(src, isSource = true, wave = sim.lavaSourceWave[src] ?: 0))
        }
        for (flw in sim.flowingLava) {
            if (flw !in sim.lavaSources) {
                waterFlowCopies.add(WaterFlowSave(flw, isSource = false, wave = 0))
            }
        }
        val farmlandDryTimerCopies = sim.dryFarmlandTimers.map { (packed, elapsed) ->
            FarmlandDryTimerSave(packed, elapsed)
        }
        val fireTimerCopies = sim.activeFireTimers.map { (packed, elapsed) ->
            FireTimerSave(packed, elapsed)
        }
        val chestSlotCopies = ArrayList<ChestSlotSave>()
        for ((packed, arr) in sim.chestInventories) {
            arr.forEachIndexed { idx, s ->
                if (!s.isEmpty) {
                    chestSlotCopies.add(ChestSlotSave(packed, idx, s.itemId, s.count, s.durability, s.enchant, s.spoilSeconds))
                }
            }
        }
        val signTextCopies = sim.signTexts.map { (packed, txt) -> SignTextSave(packed, txt) }
        val blockStateCopies = sim.blockStates.map { (packed, state) -> BlockStateSave(packed, state) }
        val meta = WorldMetaData(
            slotId = sim.slotId,
            worldName = sim.worldName,
            worldMode = sim.worldMode,
            worldSeed = sim.world.worldSeed,
            chunksX = sim.world.chunksX,
            chunksY = sim.world.chunksY,
            chunksZ = sim.world.chunksZ,
            seaLevel = sim.world.seaLevel,
            altarX = sim.world.altarX,
            altarY = sim.world.altarY,
            altarZ = sim.world.altarZ,
            portalX = sim.world.portalX,
            portalY = sim.world.portalY,
            portalZ = sim.world.portalZ,
            spawnX = sim.world.spawnX,
            spawnY = sim.world.spawnY,
            spawnZ = sim.world.spawnZ,
            blocksMined = sim.blocksMined,
            phaseIndex = sim.phaseIndex,
            discoveredBiomesMask = sim.discoveredBiomesMask,
            seedBagDuplicateStreak = sim.seedBagDuplicateStreak,
            placedBiomes = sim.placedBiomes.toList(),
            dayTime = sim.dayTime,
            worldTime = sim.worldTime,
            playerX = sim.playerX,
            playerY = sim.playerY,
            playerZ = sim.playerZ,
            yaw = sim.yaw,
            pitch = sim.pitch,
            health = sim.health,
            maxHealth = sim.maxHealth,
            hunger = sim.hunger,
            xp = sim.xp,
            level = sim.level,
            selectedHotbarIndex = sim.selectedHotbarIndex,
            cameraMode = sim.cameraMode,
            autoJump = sim.autoJump,
            lookSensitivity = sim.lookSensitivity,
            fov = sim.fov,
            viewDistanceChunks = sim.viewDistanceChunks.coerceIn(2, 10),
            soundEnabled = sim.soundEnabled,
            showFps = sim.showFps,
            coreBlockId = sim.coreBlockId,
            portalUnlocked = sim.portalUnlocked,
            portalEyesSocketed = sim.portalEyesSocketed,
            portalActive = sim.portalActive,
            dragonDefeatedCount = sim.dragonDefeatedCount,
            dragonBestTimeMs = sim.dragonBestTimeMs,
            activeFurnaceRecipeId = sim.activeFurnaceRecipeId,
            furnaceFuelCharges = sim.furnaceFuelCharges,
            furnaceElapsed = sim.furnaceElapsed,
            burnTimer = sim.burnTimer,
            poisonTimer = sim.poisonTimer,
            slowTimer = sim.slowTimer,
            skillsBlob = com.example.game.core.CddaLockSystem.mergeSaveBlob(
                skillsBlob = sim.skills.encode(),
                unlocked = sim.unlockedContainers,
                survivalBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaSurvival.serialize() else "",
                zombieBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.ZombieEvolutionTable.serializeEntities(
                        sim.zombieAndStealthSystem.zombies,
                        sim.zombieAndStealthSystem.corpses,
                    )
                } else "",
                clockSeconds = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.worldElapsedSeconds else null,
                ghostsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.CddaFurnitureCatalog.encodeGhosts(sim.ghostBlueprints.values)
                } else "",
                worldBoundsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    "${sim.world.minY},${sim.world.chunksY}"
                } else "",
                overmapBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.overmapState.encode()
                } else "",
                weatherBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.weatherState.serialize()
                } else "",
                cddaSaveVersion = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.CDDA_TIER5_SAVE_VERSION
                } else null,
                activeCharacterId = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.activeCharacterId else "",
                characterBuildBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.characterBuild.serialize() else "",
                characterAlive = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) !sim.cddaCharacterDead else null,
                characterFlashlightOn = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.flashlightOn else null,
                worldUnlocksBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.worldUnlockLedger.serialize() else "",
                bionicsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaBionics.serialize() else "",
                mutationsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaMutations.serialize() else "",
                powerGridBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaPowerGrid.serialize() else "",
                trapsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaTraps.serialize() else "",
                metabolismBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaMetabolism.serialize() else "",
                preservationBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaPreservation.serialize() else "",
                metalworkBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaMetalwork.encode() else "",
                lodgedBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) com.example.game.core.CddaBallisticsAndThrowing.serializeLodged(sim.lodgedProjectiles) else "",
                fireBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaFireAndSmoke.serialize() else "",
                craftQueueBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaCraftQueue.encode() else "",
                pausedCraftBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaCraftQueue.encodePaused() else "",
                corpsesBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaButchery.serialize() else "",
                boilStationsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaBoilStations.serialize() else "",
                terminalFlagsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.CddaTerminalSystem.serializeFlags(sim.terminalFlags)
                } else "",
                agricultureBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaAgriculture.serialize() else "",
                bloodDecalsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaBloodDecals.serialize() else "",
                floorBrassBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaFloorBrass.serialize() else "",
                waterFixturesBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaWaterFixtures.serialize() else "",
                fuelFixturesBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.cddaFuelFixtures.serialize() else "",
                darkenedLightsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) encodeCoordSet(sim.world.darkenedLightCoords) else "",
                lockedDownDoorsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) encodeCoordSet(sim.lockedDownDoors) else "",
                silencedAlarmsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) encodeCoordSet(sim.silencedAlarms) else "",
                droppedPacksBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.CddaRoomClearingRules.serializeDroppedPacks(sim.droppedPacks)
                } else "",
                quickDrawRigBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.CddaRoomClearingRules.serializeQuickDrawRig(sim.quickDrawRig)
                } else "",
                martialArtsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.aimHazardHandler.encodeMartialArts()
                } else "",
                hazardBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.aimHazardHandler.encodeHazards()
                } else "",
                stimulantBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.wildHygieneHandler.stimulantState.encode()
                } else "",
                weakpointsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.weakpoints.serialize()
                } else "",
                containersBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.containerStore.encode()
                } else "",
                zonesBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.zoneManager.encode()
                } else "",
                autoPickupBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.autoPickupSettings.encode()
                } else "",
                illnessBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.illnessState.encode()
                } else "",
                mentalBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.mentalState.encode()
                } else "",
                traitGearBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.traitGearState.encode()
                } else "",
                physicalFluidsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.cddaPhysicalFluids.serialize()
                } else "",
                powerCablesBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.cddaPowerGrid.serializeCables()
                } else "",
                livestockBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.cddaLivestock.serialize()
                } else "",
                tanningBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.cddaTanning.serialize()
                } else "",
                kilnsBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.cddaPotteryKiln.serialize()
                } else "",
                zombiePopulatedChunksBlob = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.zombieAndStealthSystem.encodePopulatedChunks()
                } else "",
            ),
        )
        sim.onRequestSave(
            SaveSnapshot(
                meta = meta,
                chunks = chunkCopies,
                slots = slotCopies,
                bossProgress = bossCopies,
                animals = animalCopies,
                growthNodes = growthCopies,
                waterFlow = waterFlowCopies,
                farmlandDryTimers = farmlandDryTimerCopies,
                fireTimers = fireTimerCopies,
                chestSlots = chestSlotCopies,
                signTexts = signTextCopies,
                blockStates = blockStateCopies,
            ),
        )
    }

    fun pushHudSnapshot() {
        val curPhase = ProgressionRegistry.phases[sim.phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)]
        val nextPhase = ProgressionRegistry.nextPhase(sim.phaseIndex)
        val hit = sim.targetHit
        val targetName = if (hit != null) {
            val bid = sim.world.getBlock(hit.x, hit.y, hit.z)
            if (hit.x == 0 && hit.y == 0 && hit.z == 0) {
                "Core: ${BlockRegistry.get(bid).name}"
            } else if (bid == BlockId.PAINTING) {
                val variant = BlockOrientation.paintingVariant(sim.blockStates[GrowthNode.packCoord(hit.x, hit.y, hit.z)] ?: 0)
                ItemRegistry.paintingTitleForVariant(variant)
            } else if (bid == BlockId.COMPOSTER) {
                sim.composterSystem.targetLabelFor(hit.x, hit.y, hit.z)
            } else {
                BlockRegistry.get(bid).name
            }
        } else ""
        val signPreview = if (hit != null && sim.world.getBlock(hit.x, hit.y, hit.z) == BlockId.SIGN) {
            sim.redstoneAndUtilitySystem.getSignPreview(hit.x, hit.y, hit.z)
        } else ""
        val nearestAltar = sim.findNearestAltarCoord()
        val altarDist = if (nearestAltar != null) {
            val adx = sim.playerX - (nearestAltar.first + 0.5f)
            val ady = (sim.playerY + 0.5f) - (nearestAltar.second + 0.5f)
            val adz = sim.playerZ - (nearestAltar.third + 0.5f)
            sqrt(adx * adx + ady * ady + adz * adz)
        } else Float.POSITIVE_INFINITY
        val portalDist = sqrt(
            (sim.playerX - (sim.world.portalX + 0.5f)) * (sim.playerX - (sim.world.portalX + 0.5f)) +
                (sim.playerZ - (sim.world.portalZ + 0.5f)) * (sim.playerZ - (sim.world.portalZ + 0.5f)),
        )
        val isCddaMode = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val timeLabel = when {
            !isCddaMode && sim.activeDragon != null -> "The End"
            !isCddaMode && sim.activeBoss != null -> "Boss Wave"
            sim.dayTime in 0.12f..0.48f -> "Day"
            sim.dayTime in 0.48f..0.60f -> "Sunset"
            sim.dayTime in 0.0f..0.12f -> "Dawn"
            else -> "Night"
        }
        val b = if (isCddaMode) null else sim.activeBoss
        val bossHud = if (b != null) {
            ActiveBossHud(b.def.id, b.def.name, b.def.title, b.hp.coerceAtLeast(0f), b.def.maxHp, b.def.accentColor.toLong() and 0xFFFFFFFFL)
        } else null
        val dr = if (isCddaMode) null else sim.activeDragon
        val dragonHud = if (dr != null) {
            DragonHud(dr.hp.coerceAtLeast(0f), dr.maxHp, dr.crystals.count { it.alive })
        } else null
        val countsByBiome = sim.placedBiomes.groupingBy { it.kind }.eachCount()

        sim.onHudUpdate(
            HudSnapshot(
                loaded = sim.loaded,
                slotId = sim.slotId,
                worldName = sim.worldName,
                worldMode = sim.worldMode,
                worldSeed = sim.world.worldSeed,
                timeScale = sim.timeScale,
                timeFreezeState = sim.timeFreezeState,
                currentDistrict = sim.currentDistrict,
                blocksMined = sim.blocksMined,
                phaseIndex = sim.phaseIndex,
                phaseName = curPhase.name,
                nextPhaseBlocks = nextPhase?.minBlocks ?: (sim.blocksMined + 100),
                phaseStartBlocks = curPhase.minBlocks,
                discoveredBiomesMask = sim.discoveredBiomesMask,
                placedBiomeCounts = countsByBiome,
                biomePreview = sim.biomePreview,
                animalCount = sim.animals.size,
                coreBlockName = BlockRegistry.get(sim.coreBlockId).name,
                targetBlockName = targetName,
                targetDistance = hit?.distance ?: 0f,
                nearAltar = !isCddaMode && altarDist < 4.5f,
                nearPortal = !isCddaMode && portalDist < 4.5f,
                portalUnlocked = !isCddaMode && sim.portalUnlocked,
                portalEyesSocketed = if (isCddaMode) 0 else sim.portalEyesSocketed,
                portalActive = !isCddaMode && sim.portalActive,
                dragonDefeatedCount = if (isCddaMode) 0 else sim.dragonDefeatedCount,
                showVictoryBanner = !isCddaMode && sim.showVictoryBanner,
                breakProgress = sim.breakProgress.coerceIn(0f, 1f),
                breakingStatusText = if (isCddaMode) sim.breakingStatusText else "",
                breakingHintText = if (isCddaMode) sim.breakingHintText else "",
                health = sim.health,
                maxHealth = sim.maxHealth,
                hunger = sim.hunger,
                armorDefense = InventoryOps.totalArmorDefense(sim.slots),
                level = sim.level,
                xpProgress = (sim.xp.toFloat() / (sim.level * 35).coerceAtLeast(1)).coerceIn(0f, 1f),
                selectedHotbarIndex = sim.selectedHotbarIndex,
                cameraMode = sim.cameraMode,
                isSneaking = sim.input.isSneaking,
                isRunning = sim.input.isRunning,
                isSprinting = sim.input.isSprinting,
                inWater = sim.inWaterNow,
                burnSeconds = sim.burnTimer,
                poisonSeconds = sim.poisonTimer,
                slowSeconds = sim.slowTimer,
                gamepadConnected = sim.input.gamepadConnected,
                contextPrompt = sim.worldInteractionSystem.computeContextPrompt(),
                secondaryContextPrompt = sim.worldInteractionSystem.computeSecondaryContextPrompt(),
                hitFlashAlpha = sim.hitFlashAlpha,
                voidRescueAlpha = sim.voidRescueAlpha,
                dayTimeLabel = timeLabel,
                fps = sim.fpsCurrent,
                showFps = sim.showFps,
                soundEnabled = sim.soundEnabled,
                autoJump = sim.autoJump,
                lookSensitivity = sim.lookSensitivity,
                fov = sim.fov,
                viewDistanceChunks = sim.viewDistanceChunks,
                loadedChunkCount = if (sim.world.isStreaming) sim.world.streamedColumnCount() else (sim.world.chunksX * sim.world.chunksZ),
                slots = sim.slots.toList(),
                bossProgress = sim.bossProgress.toList(),
                activeBoss = bossHud,
                activeDragon = dragonHud,
                toast = sim.currentToast,
                hasExistingSave = sim.hasExistingSave,
                coordsText = "${floor(sim.playerX).toInt()}, ${floor(sim.playerY).toInt()}, ${floor(sim.playerZ).toInt()}",
                activeFurnaceRecipeId = sim.activeFurnaceRecipeId,
                furnaceProgress = sim.activeFurnaceRecipeId?.let { id ->
                    val dur = ProgressionRegistry.furnaceRecipes.find { it.id == id }?.cookSeconds ?: 4.0f
                    (sim.furnaceElapsed / dur).coerceIn(0f, 1f)
                } ?: 0f,
                furnaceFuelCharges = sim.furnaceFuelCharges,
                bookshelfCount = sim.redstoneAndUtilitySystem.countNearbyBookshelves(),
                compassState = sim.redstoneAndUtilitySystem.compassHudState(),
                fishingState = sim.redstoneAndUtilitySystem.fishingHudState(),
                skills = sim.skills.toSkillHudEntries(),
                proficiencies = sim.skills.toProficiencyHudEntries(),
                activeCraft = sim.activeCraft?.let { ac ->
                    val name = ac.labelOverride
                        ?: com.example.game.core.CddaRecipeCatalog.findById(ac.recipeId)
                            ?.let { "Crafting ${ItemRegistry.nameOf(it.outputItemId)}" }
                        ?: "Crafting Item"
                    com.example.game.core.ActiveCraftHudState(
                        recipeId = ac.recipeId,
                        recipeName = name,
                        elapsed = ac.elapsed,
                        duration = ac.duration,
                    )
                },
                activeChest = sim.activeChestCoord?.let { cp ->
                    val arr = sim.chestInventories[cp]
                    if (arr != null) {
                        val cx = GrowthNode.unpackX(cp)
                        val cy = GrowthNode.unpackY(cp)
                        val cz = GrowthNode.unpackZ(cp)
                        val blockAt = if (sim.world.inBounds(cx, cy, cz)) sim.world.getBlock(cx, cy, cz) else BlockId.CHEST
                        val title = when (blockAt) {
                            BlockId.STORAGE_CRATE -> "Storage Crate"
                            BlockId.SUPPLY_CRATE -> "Supply Crate"
                            BlockId.BUILT_LOCKER, BlockId.METAL_LOCKER -> "Metal Locker"
                            BlockId.STORE_SHELF -> "Store Shelf"
                            BlockId.TOOL_BIN -> "Tool Bin"
                            BlockId.SECURITY_SAFE -> "Security Safe"
                            BlockId.CDDA_BOOKSHELF, BlockId.BOOKSHELF -> "Bookshelf"
                            BlockId.OFFICE_DESK -> "Office Desk"
                            BlockId.DRESSER_CABINET -> "Dresser"
                            BlockId.KITCHEN_COUNTER -> "Kitchen Counter"
                            BlockId.WOODEN_TABLE -> "Wooden Table"
                            else -> "Chest"
                        }
                        ChestSessionHud(cp, arr.toList(), title = title)
                    } else null
                },
                activeSign = sim.activeSignCoord?.let { sp ->
                    SignEditorHud(sp, sim.signTexts[sp] ?: "")
                },
                targetSignPreview = signPreview,
                activeJukeboxTrack = sim.activeJukeboxTrack,
                cddaSpeed = sim.cddaSpeed,
                cddaMoveCost = sim.currentMoveCost,
                cddaMoveModeLabel = sim.currentMoveMode.label,
                stamina = sim.stamina,
                maxStamina = sim.maxStamina,
                cddaClockLabel = com.example.game.core.CddaMovementAndTime.formatClockLabel(sim.worldElapsedSeconds),
                nearCampfire = sim.isNearCampfire(),
                encumbrance = sim.cddaEncumbrance.toHudState(),
                nearbyGroundDrops = sim.progressionAndLootSystem.nearbyGroundDropsHud(),
                bodyMedical = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    val (canSleep, sleepReason) = sim.zombieAndStealthSystem.evaluateSleepSafety()
                    sim.cddaSurvival.toHudState(canSleep, sleepReason, sim.evaluateSleepQualityNow())
                } else {
                    sim.cddaSurvival.toHudState(canSleepSafely = true, sleepBlockedReason = "")
                },
                stealthState = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.zombieAndStealthSystem.computeStealthHudState()
                } else {
                    com.example.game.core.StealthHudState()
                },
                activeBlueprintPlacement = sim.furnitureSystem.placementHudState(),
                targetedFurnitureActions = sim.furnitureSystem.computeTargetedFurnitureHud(),
                stationBonuses = sim.furnitureSystem.computeStationBonuses(),
                placedGhostCount = sim.ghostBlueprints.size,
                overmap = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.overmapState.toHudSnapshot(sim.playerX, sim.playerY, sim.playerZ, sim.yaw)
                } else {
                    com.example.game.core.OvermapHudSnapshot()
                },
                weather = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.weatherState.toHudState(
                        isSheltered = sim.zombieAndStealthSystem.isPlayerSheltered(),
                        isUnderground = sim.playerY < 0f,
                        nearHeatSource = sim.isNearCampfire(),
                        survival = sim.cddaSurvival,
                    )
                } else {
                    com.example.game.core.WeatherHudState()
                },
                targetCreature = sim.aimedTargetCreatureHud ?: sim.recentTargetCreatureHud,
                tacticalHud = if (isCddaMode) {
                    val held = sim.slots[sim.selectedHotbarIndex]
                    com.example.game.core.CddaTacticalHudState(
                        availableBookIds = sim.progressionAndLootSystem.availableBookIds(),
                        heldGunJammed = com.example.game.core.CddaFirearmSystem.isJammed(held),
                        heldGunFouling = com.example.game.core.CddaFirearmSystem.foulingOf(held),
                        heldWeaponReachTiles = ItemRegistry.get(held.itemId)?.reachTiles ?: 1,
                        isGrabbed = sim.cddaSurvival.grabbedTimer > 0f,
                        isPeeking = !sim.peekDirLabel.isNullOrEmpty(),
                        peekLabel = sim.peekDirLabel.orEmpty(),
                        canPeekHere = sim.furnitureSystem.canPeekHere(),
                        smokeDensity = maxOf(
                            sim.farmingAndFireSystem.sampleSmokeDensityAt(sim.playerX, sim.playerY + 1.4f, sim.playerZ),
                            sim.cddaFireAndSmoke.lastSmokeExposure.density,
                        ),
                        gasMaskEquipped = sim.farmingAndFireSystem.hasGasMaskEquipped() ||
                            sim.cddaFireAndSmoke.lastSmokeExposure.isProtectedByMask,
                        isWearingBackpack = sim.isWearingBackpack(),
                        droppedPackCount = sim.droppedPacks.size,
                        wearingHolster = sim.quickDrawRig.wearingHolster,
                        holsteredItemName = sim.quickDrawRig.holsteredSlot.takeIf { !it.isEmpty }
                            ?.let { ItemRegistry.nameOf(it.itemId) }.orEmpty(),
                        wearingSheath = sim.quickDrawRig.wearingSheath,
                        sheathedItemName = sim.quickDrawRig.sheathedSlot.takeIf { !it.isEmpty }
                            ?.let { ItemRegistry.nameOf(it.itemId) }.orEmpty(),
                        isBlocking = sim.isBlocking,
                        shoveCooldown = sim.shoveCooldown,
                        armedC4Count = sim.armedC4Charges.size,
                        aimSnapshot = sim.aimHazardHandler.firearmAimSnapshot,
                        grabbedFurnitureName = sim.furnitureSystem.grabbedName,
                        grabbedFurnitureWeightKg = sim.furnitureSystem.grabbedWeightKg,
                        unlockedMartialArts = sim.aimHazardHandler.unlockedStyles.toList(),
                        activeMartialArt = sim.aimHazardHandler.activeStyle,
                        lastTechniqueLabel = sim.aimHazardHandler.lastTechniqueLabel,
                        lastTechniqueAccentHex = sim.aimHazardHandler.lastTechniqueAccentHex,
                        irradiationMsv = sim.aimHazardHandler.hazardState.irradiationMsv.toInt(),
                        ambientRadMsvPerHr = sim.aimHazardHandler.hazardState.ambientRadMsvPerHr.toInt(),
                        radiationTier = sim.aimHazardHandler.hazardState.radiationTier,
                        iodineProtected = sim.aimHazardHandler.hazardState.iodineProtectionSec > 0f,
                        hasGeigerCounter = sim.aimHazardHandler.hasGeigerCounter(),
                        miasmaIntensity = sim.aimHazardHandler.hazardState.miasmaIntensity,
                        miasmaProtected = sim.aimHazardHandler.hazardState.miasmaProtected,
                        bileBlindnessSec = sim.aimHazardHandler.hazardState.bileBlindnessSec,
                        hasPrussianBlue = sim.aimHazardHandler.hasPrussianBlue(),
                        hasPotassiumIodide = sim.aimHazardHandler.hasPotassiumIodide(),
                        tickerEntries = sim.wildHygieneHandler.logBuffer.recentTickerEntries(3),
                        logEntries = sim.wildHygieneHandler.logBuffer.allEntriesNewestFirst(),
                        vicinityEntries = sim.wildHygieneHandler.vicinitySnapshot,
                        soundArcs = sim.wildHygieneHandler.activeSoundArcs,
                        filthyWornCount = com.example.game.core.CddaHygieneRules.countFilthyWornGarments(sim.slots),
                        filthyTotalCount = com.example.game.core.CddaHygieneRules.findAllFilthyGarmentSlots(sim.slots).size,
                        canWashFilthyNow = com.example.game.core.CddaHygieneRules.findAllFilthyGarmentSlots(sim.slots).firstOrNull()?.let { idx ->
                            com.example.game.core.CddaHygieneRules.checkWashAction(sim.slots, idx) is com.example.game.core.WashActionCheck.Ready
                        } ?: false,
                        washBlockedReason = com.example.game.core.CddaHygieneRules.findAllFilthyGarmentSlots(sim.slots).firstOrNull()?.let { idx ->
                            (com.example.game.core.CddaHygieneRules.checkWashAction(sim.slots, idx) as? com.example.game.core.WashActionCheck.Blocked)?.reason ?: ""
                        } ?: "",
                        stimulantHud = sim.wildHygieneHandler.stimulantState.hudSnapshot(sim.slots),
                        nearbyWildCount = sim.wildHygieneHandler.wildEntities.count { !it.isDead },
                        nearbyMobs = buildNearbyMobsSnapshot(sim),
                        hasNearbyThreat = sim.cddaSurvival.grabbedTimer > 0f ||
                            sim.zombieAndStealthSystem.zombies.any { z ->
                                val dx = z.x - sim.playerX
                                val dy = z.y - sim.playerY
                                val dz = z.z - sim.playerZ
                                dx * dx + dz * dz <= 20.25f && kotlin.math.abs(dy) < 3.0f
                            } ||
                            sim.wildHygieneHandler.wildEntities.any { w ->
                                !w.isDead &&
                                    w.species.disposition != com.example.game.core.WildDisposition.PREY &&
                                    run {
                                        val dx = w.x - sim.playerX
                                        val dy = w.y - sim.playerY
                                        val dz = w.z - sim.playerZ
                                        dx * dx + dz * dz <= 20.25f && kotlin.math.abs(dy) < 3.0f
                                    }
                            },
                    )
                } else {
                    com.example.game.core.CddaTacticalHudState()
                },
                characterHud = if (isCddaMode) {
                    sim.characterBuild.toHudState(sim.effectiveStats).copy(
                        bionicPowerKj = sim.cddaBionics.powerKj,
                        maxBionicPowerKj = sim.cddaBionics.maxPowerKj(),
                        bionicDrainPerSec = sim.cddaBionics.drainPerSecond(),
                        installedBionics = sim.cddaBionics.installed.toList(),
                        activeBionics = sim.cddaBionics.active.toSet(),
                        adrenalineActiveSec = sim.cddaBionics.adrenalineTimerSec,
                        mutations = sim.cddaMutations.mutations.toList(),
                        mutationLineDoses = sim.cddaMutations.lineDoses.toMap(),
                        thresholdLine = sim.cddaMutations.thresholdLine,
                        worldUnlockCount = sim.worldUnlockLedger.totalCount(),
                        nearPoweredAutodoc = sim.cddaPowerGrid.isAutodocPoweredNear(
                            sim.playerX, sim.playerY, sim.playerZ, sim.dayTime, sim.weatherState.solarMultiplier(),
                        ),
                        nearPoweredCharger = sim.cddaPowerGrid.isChargerPoweredNear(
                            sim.playerX, sim.playerY, sim.playerZ, sim.dayTime, sim.weatherState.solarMultiplier(),
                        ),
                    )
                } else {
                    com.example.game.core.CddaCharacterHudState()
                },
                zoneArmorHud = if (isCddaMode) {
                    com.example.game.core.CddaClothingAndArmor.computeZoneArmorSummary(sim.slots)
                } else {
                    emptyList()
                },
                cddaCharacterDead = isCddaMode && sim.cddaCharacterDead,
                powerGridInspector = if (isCddaMode) {
                    sim.inspectedPowerNodeCoord?.let { c ->
                        val node = sim.cddaPowerGrid.nodeAt(c.x, c.y, c.z)
                        val cluster = sim.cddaPowerGrid.clusterSnapshotFor(c.x, c.y, c.z, sim.dayTime, sim.weatherState.solarMultiplier())
                        if (node != null && cluster != null) {
                            com.example.game.core.PowerGridInspectorHudState(
                                x = node.x,
                                y = node.y,
                                z = node.z,
                                nodeKind = node.kind,
                                nodeEnabled = node.enabled,
                                fuelPercent = node.fuelPercent,
                                cluster = cluster,
                                sensorMode = node.sensorMode,
                                sensorParam = node.sensorParam,
                                sensorTriggered = node.sensorTriggered,
                                nodeCableCount = sim.cddaPowerGrid.cableLinksFor(node.coord).size,
                                isPendingCableSource = sim.pendingPowerCableSource == node.coord,
                                hasPendingCableSource = sim.pendingPowerCableSource != null,
                            )
                        } else null
                    }
                } else null,
                targetedTrap = if (isCddaMode) {
                    val h = hit
                    val bid = if (h != null && sim.world.inBounds(h.x, h.y, h.z)) sim.world.getBlock(h.x, h.y, h.z) else BlockId.AIR
                    val rec = if (h != null) sim.cddaTraps.trapAt(h.x, h.y, h.z) else null
                    if (h != null && (BlockId.isCddaTrap(bid) || rec != null)) {
                        val kind = rec?.kind ?: com.example.game.core.CddaTrapKind.fromBlockId(bid)
                        if (kind != null) {
                            val hasKit = InventoryOps.countOf(sim.slots, ItemId.LOCKPICK_KIT) > 0
                            val hasPick = InventoryOps.countOf(sim.slots, ItemId.IMPROVISED_LOCKPICK) > 0
                            val hasMultitool = sim.cddaBionics.computeModifiers().multitoolPassive
                            val preview = com.example.game.core.CddaLockSystem.previewAction(
                                bid, sim.skills, hasKit, hasPick, hasMultitool,
                            )
                            val ammoLabel = when {
                                kind.isFluidTrap -> "Acid / Alcohol / Fuel"
                                kind.ammoItemId > 0 -> com.example.game.core.ItemRegistry.get(kind.ammoItemId)?.name ?: "Ammo"
                                else -> ""
                            }
                            com.example.game.core.TargetedTrapHudState(
                                x = h.x,
                                y = h.y,
                                z = h.z,
                                trapKind = kind,
                                armed = rec?.armed ?: true,
                                usesLeft = rec?.usesLeft ?: kind.defaultUses,
                                playerPlaced = rec?.playerPlaced ?: false,
                                disarmSuccessPercent = preview.successPercent,
                                devicesLevel = sim.skills.getLevel(com.example.game.core.SkillId.DEVICES),
                                loadedAmmo = rec?.loadedAmmo ?: 0,
                                maxAmmo = kind.maxAmmo,
                                ammoLabel = ammoLabel,
                                fluidPayload = rec?.fluidPayload,
                                canReload = kind.requiresReload && (rec?.loadedAmmo ?: 0) < kind.maxAmmo,
                                isPlayerSafe = rec?.playerPlaced == true,
                                usesPowerShock = kind.usesPowerShock,
                            )
                        } else null
                    } else null
                } else null,
                inspectedLivestock = if (isCddaMode) {
                    val target = sim.cddaLivestock.getById(sim.inspectedLivestockId)
                        ?: if (sim.cddaLivestock.mountedId == 0) sim.cddaLivestock.nearestTo(sim.playerX, sim.playerY, sim.playerZ, maxDist = 3.2f) else null
                    target?.let { sim.cddaLivestock.toHudState(it) }
                } else null,
                mountedHorse = if (isCddaMode) sim.cddaLivestock.toMountedHudState() else null,
                targetedTanning = if (isCddaMode && hit != null) {
                    sim.cddaTanning.stationAt(hit.x, hit.y, hit.z)?.let { sim.cddaTanning.toHudState(it) }
                } else null,
                targetedKiln = if (isCddaMode && hit != null) {
                    sim.cddaPotteryKiln.kilnAt(hit.x, hit.y, hit.z)?.let { sim.cddaPotteryKiln.toHudState(it) }
                } else null,
                hasClayCrucibleBonus = isCddaMode && com.example.game.core.CddaPotteryKilnManager.hasCrucibleBonus(sim.slots.toList()),
                nearMinifridgePowered = isCddaMode && sim.cddaPowerGrid.isMinifridgePoweredNear(
                    sim.playerX, sim.playerY, sim.playerZ, sim.dayTime, sim.weatherState.solarMultiplier(),
                ),
                worldUnlockLedger = if (isCddaMode) sim.worldUnlockLedger.copy() else com.example.game.core.CddaWorldUnlockLedger(),
                metabolismHud = if (isCddaMode) sim.cddaMetabolism.toHudState(sim.cddaSurvival) else com.example.game.core.CddaMetabolismHudState(),
                targetedPreservation = if (isCddaMode) {
                    val h = hit
                    val bid = if (h != null && sim.world.inBounds(h.x, h.y, h.z)) sim.world.getBlock(h.x, h.y, h.z) else BlockId.AIR
                    if (h != null && (bid == BlockId.RAIN_FUNNEL || (bid == BlockId.SMOKING_RACK && sim.cddaTanning.stationAt(h.x, h.y, h.z) == null))) {
                        val hasRoom = (0 until 36).any { idx ->
                            val st = com.example.game.core.CddaLiquidSystem.inspectSlot(sim.slots[idx])
                            st != null &&
                                st.domain == com.example.game.core.FluidDomain.POTABLE_CLASS &&
                                st.room > 0 &&
                                (st.isEmpty || st.fluid == com.example.game.core.FluidKind.CLEAN_WATER)
                        }
                        val hasSmokable = (0 until 36).any {
                            !sim.slots[it].isEmpty && com.example.game.core.CddaPreservationSystem.isSmokable(sim.slots[it].itemId)
                        }
                        val nearHeat = (-2..2).any { dx ->
                            (-2..2).any { dz ->
                                val bx = h.x + dx
                                val bz = h.z + dz
                                sim.world.inBounds(bx, h.y, bz) && (
                                    sim.world.getBlock(bx, h.y, bz) == BlockId.CAMPFIRE ||
                                        sim.world.getBlock(bx, h.y, bz) == BlockId.WOOD_STOVE
                                    )
                            }
                        }
                        sim.cddaPreservation.buildPrompt(
                            blockId = bid,
                            x = h.x,
                            y = h.y,
                            z = h.z,
                            nearHeat = nearHeat,
                            hasJerrycanRoom = hasRoom,
                            hasSmokableInput = hasSmokable,
                        )
                    } else null
                } else null,
                smokeCoughing = isCddaMode && sim.cddaFireAndSmoke.lastSmokeExposure.isCoughing,
                craftQueue = if (isCddaMode) sim.cddaCraftQueue.toHudList() else emptyList(),
                pausedCraft = if (isCddaMode) sim.cddaCraftQueue.toPausedHud() else null,
                targetedButchery = if (isCddaMode) sim.tier5Handler.buildButcheryPrompt() else null,
                targetedHeatStation = if (isCddaMode) sim.tier5Handler.buildHeatStationPrompt() else null,
                ladderHud = sim.computeLadderHudState(),
                isHandsOccupied = sim.isHandsOccupiedForTraversal(),
                handsOccupiedLabel = sim.handsOccupiedReasonLabel(),
                activeTerminal = if (isCddaMode) sim.terminalHandler.buildHudState() else null,
                ambientLight = if (isCddaMode) sim.computeAmbientLightReading() else com.example.game.core.AmbientLightReading(),
                targetedCrop = if (isCddaMode && hit != null) sim.farmingAndFireSystem.inspectCropAt(hit.x, hit.y, hit.z) else null,
                isHaulingCorpse = isCddaMode && sim.cddaButchery.isDragging(),
                hauledCorpseLabel = if (isCddaMode && sim.cddaButchery.isDragging()) {
                    sim.cddaButchery.draggedCorpseId?.let { sim.cddaButchery.findCorpseById(it)?.kind?.displayName }.orEmpty()
                } else "",
                spottedTrapWarning = if (isCddaMode) {
                    val found = sim.cddaTraps.nearestSpottedTrap(
                        sim.playerX, sim.playerY, sim.playerZ, maxDist = 7.5f,
                        getBlock = { bx, by, bz -> if (sim.world.inBounds(bx, by, bz)) sim.world.getBlock(bx, by, bz) else BlockId.AIR },
                    )
                    found?.first?.label.orEmpty()
                } else "",
                spottedTrapDistanceM = if (isCddaMode) {
                    val found = sim.cddaTraps.nearestSpottedTrap(
                        sim.playerX, sim.playerY, sim.playerZ, maxDist = 7.5f,
                        getBlock = { bx, by, bz -> if (sim.world.inBounds(bx, by, bz)) sim.world.getBlock(bx, by, bz) else BlockId.AIR },
                    )
                    found?.second ?: 0f
                } else 0f,
                selectedBowAmmo = sim.selectedBowAmmo,
                bowAmmoCount = if (isCddaMode) {
                    val held = sim.slots[sim.selectedHotbarIndex]
                    if (held.itemId == ItemId.COMPOUND_CROSSBOW) {
                        InventoryOps.countOf(sim.slots, ItemId.STEEL_BOLT)
                    } else {
                        InventoryOps.countOf(sim.slots, sim.selectedBowAmmo.itemId)
                    }
                } else 0,
                isAimingThrow = sim.isAimingThrow,
                nearbyLodgedCount = if (isCddaMode) sim.lodgedProjectiles.count { lp ->
                    val dx = lp.x - sim.playerX; val dz = lp.z - sim.playerZ
                    dx * dx + dz * dz <= 3.6f * 3.6f
                } else 0,
                nearestLodgedLabel = if (isCddaMode) {
                    sim.nearestLodgedProjectile()?.let { ItemRegistry.nameOf(it.itemId) }.orEmpty()
                } else "",
                waypointBearing = if (isCddaMode) {
                    sim.overmapState.computeWaypointBearing(sim.playerX, sim.playerZ, sim.yaw)
                } else null,
                activeMetalwork = if (isCddaMode) {
                    sim.activeMetalworkCoord?.let { coord ->
                        sim.cddaMetalwork.stationAt(coord.x, coord.y, coord.z)?.let { st ->
                            sim.cddaMetalwork.toHudSnapshot(st, sim.slots)
                        }
                    }
                } else null,
                weakpoints = if (isCddaMode) sim.weakpoints.toHudEntries() else emptyList(),
                scentHud = if (isCddaMode) sim.scentGrid.hudState() else com.example.game.core.ScentHudState(),
                waterDiveHud = if (isCddaMode) {
                    val athLv = sim.skills.getLevel(com.example.game.core.SkillId.ATHLETICS)
                    val totalEnc = sim.cddaEncumbrance.head.total +
                        sim.cddaEncumbrance.torso.total +
                        sim.cddaEncumbrance.legs.total +
                        sim.cddaEncumbrance.feet.total
                    val loadRatio = com.example.game.core.CddaSwimmingRules.buoyancyLoadRatio(
                        carriedWeightGrams = sim.cddaEncumbrance.carriedWeightGrams,
                        limbEncumbranceTotal = totalEnc,
                        athleticsLevel = athLv,
                    )
                    com.example.game.core.WaterDiveHudState(
                        inWater = sim.inWaterNow,
                        isDiving = sim.isDiving,
                        isSinking = sim.isSinking,
                        breathSeconds = sim.breathSeconds,
                        maxBreathSeconds = sim.maxBreathSeconds,
                        buoyancyLoadRatio = loadRatio,
                        canDive = sim.inWaterNow,
                    )
                } else com.example.game.core.WaterDiveHudState(),
                containersHud = if (isCddaMode) {
                    sim.containerStore.syncWithInventory(sim.slots)
                    sim.containerStore.buildHudSnapshot(sim.activeContainerId)
                } else com.example.game.core.ContainerBrowserHudState(),
                zonesHud = if (isCddaMode) {
                    com.example.game.core.ZonesHudState(
                        editMode = sim.zoneEditMode,
                        activePaintKind = sim.activeZonePaintKind,
                        pendingCornerX = sim.zonePendingCornerX,
                        pendingCornerZ = sim.zonePendingCornerZ,
                        zones = sim.zoneManager.allZones(),
                        pendingSortCount = sim.zoneManager.planSortFromInventory(sim.slots).size,
                        lastSortSummary = sim.lastZoneSortSummary,
                    )
                } else com.example.game.core.ZonesHudState(),
                autoPickupHud = if (isCddaMode) {
                    com.example.game.core.AutoPickupHudState(
                        enabled = sim.autoPickupSettings.enabled,
                        enabledCategories = sim.autoPickupSettings.enabledCategories,
                        whitelistCount = sim.autoPickupSettings.whitelistItemIds.size,
                        blacklistCount = sim.autoPickupSettings.blacklistItemIds.size,
                    )
                } else com.example.game.core.AutoPickupHudState(),
                traitGearHud = if (isCddaMode) {
                    val isAsthmatic = sim.characterBuild.traits.contains(com.example.game.core.CddaTraitId.ASTHMATIC)
                    val isNearSighted = sim.characterBuild.traits.contains(com.example.game.core.CddaTraitId.NEAR_SIGHTED)
                    sim.traitGearState.hudSnapshot(isAsthmatic, isNearSighted, sim.slots)
                } else com.example.game.core.TraitGearHudState(),
                illnessHud = if (isCddaMode) {
                    sim.illnessState.hudSnapshot(sim.slots, sim.cddaMetabolism)
                } else com.example.game.core.IllnessHudState(),
                mentalHud = if (isCddaMode) sim.mentalState.hudSnapshot() else com.example.game.core.MentalHudState(),
                hallucinationAlpha = if (isCddaMode) sim.hallucinationAlpha else 0f,
            ),
        )
    }

    private fun populateClassicCddaDebugLoadout(slots: Array<InventorySlot>): Int {
        for (i in slots.indices) slots[i] = InventorySlot()
        slots[0] = InventorySlot(ItemId.CROWBAR, 1, durability = ItemRegistry.get(ItemId.CROWBAR)?.toolTier?.durability ?: 0)
        slots[1] = InventorySlot(ItemId.PISTOL, 1)
        slots[2] = InventorySlot(ItemId.SHOTGUN, 1)
        slots[3] = InventorySlot(ItemId.RIFLE, 1)
        slots[4] = InventorySlot(ItemId.FRAG_GRENADE, 8)
        slots[5] = InventorySlot(ItemId.FLASHLIGHT, 1, durability = 100)
        slots[6] = InventorySlot(ItemId.BANDAGE, 6)
        slots[7] = InventorySlot(ItemId.CANNED_FOOD, 4)
        slots[8] = InventorySlot(ItemId.WATER_BOTTLE, 6)
        slots[9] = InventorySlot(ItemId.AMMO_9MM, 48)
        slots[10] = InventorySlot(ItemId.SHOTGUN_SHELLS, 24)
        slots[11] = InventorySlot(ItemId.RIFLE_ROUNDS, 24)
        slots[12] = InventorySlot(ItemId.MEDKIT, 2)
        slots[13] = InventorySlot(ItemId.SCRAP_METAL, 12)
        slots[14] = InventorySlot(ItemId.DUCT_TAPE, 6)
        slots[15] = InventorySlot(ItemId.BATTERY, 4)
        slots[com.example.game.core.ArmorSlot.CHEST.slotIndex] = com.example.game.core.CddaClothingAndArmor.initializedSlot(ItemId.PADDED_VEST)
        slots[com.example.game.core.ArmorSlot.LEGS.slotIndex] = com.example.game.core.CddaClothingAndArmor.initializedSlot(ItemId.CARGO_PANTS)
        slots[com.example.game.core.ArmorSlot.BOOTS.slotIndex] = com.example.game.core.CddaClothingAndArmor.initializedSlot(ItemId.CANVAS_BOOTS)
        slots[com.example.game.core.ArmorSlot.BACK.slotIndex] = com.example.game.core.CddaClothingAndArmor.initializedSlot(ItemId.SCAVENGER_BACKPACK)
        return 1
    }

    private fun encodeCoordSet(coords: Set<com.example.game.core.ContainerCoord>): String {
        if (coords.isEmpty()) return ""
        return coords.joinToString(",") { "${it.x}:${it.y}:${it.z}" }
    }

    private fun decodeCoordSet(raw: String?): Set<com.example.game.core.ContainerCoord> {
        if (raw.isNullOrBlank()) return emptySet()
        val out = HashSet<com.example.game.core.ContainerCoord>()
        for (part in raw.split(',')) {
            val t = part.split(':')
            if (t.size != 3) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            out.add(com.example.game.core.ContainerCoord(x, y, z))
        }
        return out
    }

    private fun buildNearbyMobsSnapshot(sim: GameSimulation): List<com.example.game.core.NearbyMobEntry> {
        val maxDistSq = 24f * 24f
        val list = ArrayList<com.example.game.core.NearbyMobEntry>()
        val px = sim.playerX
        val py = sim.playerY
        val pz = sim.playerZ

        for (z in sim.zombieAndStealthSystem.zombies) {
            if (z.hp <= 0f) continue
            val dx = z.x - px
            val dy = z.y - py
            val dz = z.z - pz
            val dSq = dx * dx + dz * dz
            if (dSq > maxDistSq || kotlin.math.abs(dy) >= 6f) continue
            val dist = kotlin.math.sqrt(dSq)
            val ratio = (z.hp / z.variant.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            list.add(
                com.example.game.core.NearbyMobEntry(
                    id = "z_${z.id}",
                    name = z.variant.label,
                    kindLabel = z.aiState.name.replace('_', ' '),
                    distanceMeters = dist,
                    cardinalDir = com.example.game.core.CddaDirectionalSoundTracker.cardinalDirection(px, pz, z.x, z.z),
                    hpRatio = ratio,
                    isHostile = true,
                    accentHex = z.variant.accentHex,
                ),
            )
        }

        for (w in sim.wildHygieneHandler.wildEntities) {
            if (w.isDead) continue
            val dx = w.x - px
            val dy = w.y - py
            val dz = w.z - pz
            val dSq = dx * dx + dz * dz
            if (dSq > maxDistSq || kotlin.math.abs(dy) >= 6f) continue
            val dist = kotlin.math.sqrt(dSq)
            val ratio = (w.hp / w.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val isHostile = w.species.disposition != com.example.game.core.WildDisposition.PREY
            list.add(
                com.example.game.core.NearbyMobEntry(
                    id = "w_${w.id}",
                    name = w.species.label,
                    kindLabel = w.species.disposition.name,
                    distanceMeters = dist,
                    cardinalDir = com.example.game.core.CddaDirectionalSoundTracker.cardinalDirection(px, pz, w.x, w.z),
                    hpRatio = ratio,
                    isHostile = isHostile,
                    accentHex = w.species.accentHex,
                ),
            )
        }

        list.sortBy { it.distanceMeters }
        return if (list.size <= 24) list else list.subList(0, 24)
    }
}
