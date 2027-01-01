package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BleedingLevel
import com.example.game.core.BlockId
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaSurvivalState
import com.example.game.core.CommandBus
import com.example.game.core.FatigueTier
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.LimbZone
import com.example.game.core.PainTier
import com.example.game.core.ScentCell
import com.example.game.core.StealthAlertLevel
import com.example.game.core.ThirstTier
import com.example.game.core.WearinessTier
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieEvolutionTable
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.random.Random

class Part1SurvivalSystemsTest {

    private fun newCddaSim(seed: Long = 7171L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.sprintUsingJoystick = false
        return sim
    }

    private fun buildFlatArenaAtSpawn(sim: GameSimulation, halfSize: Int = 10): Triple<Int, Int, Int> {
        val cx = floor(sim.world.spawnX).toInt()
        val cy = floor(sim.world.spawnY).toInt() + 4
        val cz = floor(sim.world.spawnZ).toInt()
        for (x in (cx - halfSize)..(cx + halfSize)) {
            for (z in (cz - halfSize)..(cz + halfSize)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 5)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
        sim.playerX = cx + 0.5f
        sim.playerY = cy + 1.0f
        sim.playerZ = cz + 0.5f
        sim.velX = 0f
        sim.velY = 0f
        sim.velZ = 0f
        sim.onGround = true
        sim.invulnTimer = 0f
        return Triple(cx, cy, cz)
    }

    @Test
    fun newMedicalItemsAreRegisteredInCddaCatalog() {
        val ids = listOf(ItemId.SPLINT, ItemId.MAKESHIFT_SPLINT, ItemId.PAINKILLERS, ItemId.ANTIBIOTICS)
        for (id in ids) {
            assertNotNull("Expected medical item $id to be registered", ItemRegistry.get(id))
        }
    }

    @Test
    fun zombieEvolutionTableScalesAcrossSurvivalDays() {
        val day1 = ZombieEvolutionTable.weightsForDay(1)
        val day2 = ZombieEvolutionTable.weightsForDay(2)
        val day5 = ZombieEvolutionTable.weightsForDay(5)

        assertEquals(0, day1[ZombieVariant.BRUTE])
        assertTrue((day1[ZombieVariant.SHAMBLER] ?: 0) > (day1[ZombieVariant.RUNNER] ?: 0))
        assertTrue((day2[ZombieVariant.BRUTE] ?: 0) > 0)
        assertTrue((day5[ZombieVariant.BRUTE] ?: 0) > (day2[ZombieVariant.BRUTE] ?: 0))
        assertTrue((day5[ZombieVariant.GRABBER] ?: 0) > (day1[ZombieVariant.GRABBER] ?: 0))
    }

    @Test
    fun zombieKillSpawnsUnpulpedCorpseThatReanimatesUnlessPulpedOrBurned() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildFlatArenaAtSpawn(sim)
        val zs = sim.zombieAndStealthSystem
        zs.clearAll()

        val shambler = ZombieEntityState(
            id = 10,
            variant = ZombieVariant.SHAMBLER,
            x = cx + 2.5f,
            y = cy + 1.0f,
            z = cz + 0.5f,
            hp = 10f,
        )
        zs.zombies.add(shambler)

        val killed = zs.damageZombie(shambler, 30f, 1f, 0f, isCrit = true)
        assertTrue("Expected lethal strike to down zombie", killed)
        assertEquals(0, zs.zombies.size)
        assertEquals(1, zs.corpses.size)
        val corpse = zs.corpses.first()
        assertFalse(corpse.isPulped)

        // Advance past revive timer -> corpse reanimates into an active zombie
        corpse.reviveTimerSeconds = 2f
        zs.updateCorpses(3f)
        assertEquals("Unpulped corpse should reanimate", 1, zs.zombies.size)
        assertEquals(0, zs.corpses.size)

        // Down it again and pulp it -> must never reanimate
        val revived = zs.zombies.first()
        zs.damageZombie(revived, 50f, 1f, 0f, isCrit = false)
        assertEquals(1, zs.corpses.size)
        val corpse2 = zs.corpses.first()
        assertTrue(zs.pulpCorpse(corpse2))
        assertTrue(corpse2.isPulped)
        zs.updateCorpses(1000f)
        assertEquals("Pulped corpse must stay dead", 0, zs.zombies.size)

        // Corpse standing in campfire/fire gets neutralized automatically
        val burningCorpse = ZombieCorpseState(
            id = 99,
            variant = ZombieVariant.RUNNER,
            x = cx + 4.5f,
            y = cy + 1.0f,
            z = cz + 0.5f,
            isPulped = false,
            reviveTimerSeconds = 10f,
        )
        sim.world.setBlock(cx + 4, cy + 1, cz, BlockId.CAMPFIRE)
        zs.corpses.add(burningCorpse)
        zs.updateCorpses(1f)
        assertTrue("Fire/campfire should burn and neutralize unpulped corpse", burningCorpse.isPulped)
    }

    @Test
    fun stealthSightOcclusionNoiseAndScentDriveZombieAlertStates() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildFlatArenaAtSpawn(sim, halfSize = 12)
        val zs = sim.zombieAndStealthSystem
        zs.clearAll()

        // 1. Opaque wall blocks line of sight; open air allows LOS
        assertTrue(zs.hasLineOfSight(cx + 0.5f, cy + 2.2f, cz + 0.5f, cx + 8.5f, cy + 2.2f, cz + 0.5f))
        sim.world.setBlock(cx + 4, cy + 1, cz, BlockId.BRICK_BLOCK)
        sim.world.setBlock(cx + 4, cy + 2, cz, BlockId.BRICK_BLOCK)
        assertFalse("Opaque wall should block LOS", zs.hasLineOfSight(cx + 0.5f, cy + 2.2f, cz + 0.5f, cx + 8.5f, cy + 2.2f, cz + 0.5f))

        // 2. Crouching and bush/rubble cover shrink visibility radius
        sim.dayTime = 0.30f
        sim.flashlightOn = false
        sim.input.isSneaking = false
        val standingVis = zs.computePlayerVisibilityRadius()
        sim.input.isSneaking = true
        sim.world.setBlock(cx, cy + 1, cz, BlockId.RUBBLE_PILE)
        val stealthCoverVis = zs.computePlayerVisibilityRadius()
        assertTrue("Sneak + rubble cover should shrink visibility", stealthCoverVis < standingVis * 0.6f)

        // 3. Dynamic noise wakes idle zombie behind wall to INVESTIGATING
        val idleZ = ZombieEntityState(
            id = 20,
            variant = ZombieVariant.SHAMBLER,
            x = cx + 8.5f,
            y = cy + 1.0f,
            z = cz + 0.5f,
            aiState = ZombieAiState.IDLE,
        )
        zs.zombies.add(idleZ)
        zs.emitNoise(cx + 0.5f, cy + 1.5f, cz + 0.5f, 75f)
        assertEquals(ZombieAiState.INVESTIGATING, idleZ.aiState)
        assertEquals(StealthAlertLevel.INVESTIGATED, zs.computeStealthHudState().alertLevel)

        // 4. Scent cell attracts idle zombie even with no noise or LOS
        idleZ.aiState = ZombieAiState.IDLE
        idleZ.senseCooldown = 0f
        zs.noiseEvents.clear()
        zs.scentCells.add(ScentCell(x = cx + 6.5f, z = cz + 0.5f, strength = 65f))
        zs.update(0.2f)
        assertTrue(
            "Strong nearby scent trail should draw zombie to investigate",
            idleZ.aiState == ZombieAiState.INVESTIGATING || idleZ.aiState == ZombieAiState.CHASING,
        )
    }

    @Test
    fun sixLimbMedicalBleedingDeepBiteInfectionSplintAndPainkillersWork() {
        val surv = CddaSurvivalState()
        val rng = Random(1234)

        // Heavy bleeding + deep bite on Left Arm
        val hit = surv.applyLimbDamage(
            rawDamage = 18f,
            rng = rng,
            forcedLimb = LimbZone.LEFT_ARM,
            bleedChance = 1f,
            heavyBleedChance = 1f,
            deepBiteChance = 1f,
            arterialChance = 0f,
        )
        assertEquals(LimbZone.LEFT_ARM, hit.limb)
        assertEquals(BleedingLevel.HEAVY, hit.causedBleeding)
        assertTrue(hit.causedDeepBite)
        assertTrue(surv.hasActiveBleeding)
        assertTrue(surv.hasDeepBite)
        assertTrue(surv.pain > 15f)

        // Bleeding drains HP over time
        val hpBeforeTick = surv.limb(LimbZone.LEFT_ARM).currentHp
        surv.tick(dt = 5f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        assertTrue(surv.limb(LimbZone.LEFT_ARM).currentHp < hpBeforeTick)

        // Bandage stops bleeding and dresses wound
        val bandRes = surv.applyMedicalTreatment(ItemId.BANDAGE, LimbZone.LEFT_ARM, healthCareLevel = 2)
        assertTrue(bandRes.applied)
        assertEquals(BleedingLevel.NONE, surv.limb(LimbZone.LEFT_ARM).bleeding)
        assertTrue(surv.limb(LimbZone.LEFT_ARM).isBandaged)

        // Deep bite escalates to infection if left untreated past 240s
        surv.tick(dt = 250f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        assertFalse(surv.limb(LimbZone.LEFT_ARM).hasDeepBite)
        assertTrue(surv.limb(LimbZone.LEFT_ARM).isInfected)
        assertTrue(surv.hasInfection)

        // Antibiotics clear infection
        val abRes = surv.applyMedicalTreatment(ItemId.ANTIBIOTICS, LimbZone.LEFT_ARM, healthCareLevel = 2)
        assertTrue(abRes.applied)
        assertFalse(surv.limb(LimbZone.LEFT_ARM).isInfected)

        // Fracture on Left Leg increases speed penalty; Splint significantly reduces it
        surv.applyLimbDamage(rawDamage = 120f, rng = rng, forcedLimb = LimbZone.LEFT_LEG, bleedChance = 0f, heavyBleedChance = 0f, deepBiteChance = 0f)
        assertTrue(surv.limb(LimbZone.LEFT_LEG).isBroken)
        val brokenPenalty = surv.speedPenaltyPoints()
        val splintRes = surv.applyMedicalTreatment(ItemId.SPLINT, LimbZone.LEFT_LEG, healthCareLevel = 1)
        assertTrue(splintRes.applied)
        assertTrue(surv.limb(LimbZone.LEFT_LEG).isSplinted)
        assertTrue("Splint should lower broken leg speed penalty", surv.speedPenaltyPoints() < brokenPenalty)

        // Painkillers reduce effective pain
        surv.pain = 65f
        val effBefore = surv.effectivePain
        val pkRes = surv.applyMedicalTreatment(ItemId.PAINKILLERS, LimbZone.TORSO, healthCareLevel = 1)
        assertTrue(pkRes.applied)
        assertTrue(surv.effectivePain < effBefore)

        // Fatal Head damage triggers isVitalDead
        surv.applyLimbDamage(rawDamage = 150f, rng = rng, forcedLimb = LimbZone.HEAD, bleedChance = 0f, heavyBleedChance = 0f, deepBiteChance = 0f)
        assertTrue(surv.isVitalDead)
    }

    @Test
    fun thirstFatigueWearinessHydrationAndSleepSafetyBehaveCorrectly() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildFlatArenaAtSpawn(sim)
        val surv = sim.cddaSurvival
        val zs = sim.zombieAndStealthSystem
        zs.clearAll()

        // Sustained sprinting drains thirst and builds fatigue + weariness
        surv.tick(dt = 1800f, isMoving = true, isRunningOrSprinting = true, isOverburdened = true, nearCampfire = false)
        assertTrue("Thirst should drop significantly", surv.thirst < 50f)
        assertTrue("Fatigue should rise", surv.fatigue > 25f)
        assertTrue("Weariness should rise", surv.weariness > 30f)
        assertTrue(surv.thirstTier != ThirstTier.HYDRATED)
        assertTrue(surv.fatigueTier != FatigueTier.RESTED)
        assertTrue(surv.wearinessTier != WearinessTier.FRESH)

        // Water bottle restores hydration
        val thirstBefore = surv.thirst
        val drinkRes = surv.applyHydration(ItemId.WATER_BOTTLE, Random(99))
        assertTrue(drinkRes.applied)
        assertTrue(surv.thirst > thirstBefore + 30f)

        // Sleep is blocked when a hostile zombie is right nearby
        zs.zombies.add(ZombieEntityState(id = 40, variant = ZombieVariant.RUNNER, x = cx + 5.5f, y = cy + 1.0f, z = cz + 0.5f))
        val (safeWithZombie, reasonZombie) = zs.evaluateSleepSafety()
        assertFalse(safeWithZombie)
        assertTrue(reasonZombie.isNotBlank())

        // Remove zombie, add active bleeding -> still blocked
        zs.zombies.clear()
        surv.applyLimbDamage(rawDamage = 8f, rng = Random(7), forcedLimb = LimbZone.RIGHT_ARM, bleedChance = 1f, heavyBleedChance = 0f, deepBiteChance = 0f)
        val (safeWithBleed, reasonBleed) = zs.evaluateSleepSafety()
        assertFalse(safeWithBleed)
        assertTrue(reasonBleed.contains("bleeding", ignoreCase = true))

        // Stop bleeding -> sleep is safe and recovers fatigue, weariness, and limb HP
        surv.applyMedicalTreatment(ItemId.BANDAGE, LimbZone.RIGHT_ARM, healthCareLevel = 1)
        val (safeClean, _) = zs.evaluateSleepSafety()
        assertTrue(safeClean)
        val fatigueBefore = surv.fatigue
        val wearinessBefore = surv.weariness
        val restRes = surv.applyRest(hours = 8f, nearCampfire = true, sheltered = true)
        assertTrue(restRes.applied)
        assertTrue(surv.fatigue < fatigueBefore)
        assertTrue(surv.weariness < wearinessBefore)
    }

    @Test
    fun survivalAndZombieStateRoundTripThroughBackwardCompatibleSaveBlob() {
        val original = CddaSurvivalState()
        original.pain = 42f
        original.painkillerRelief = 18f
        original.systemicInfection = 25f
        original.thirst = 63f
        original.fatigue = 55f
        original.weariness = 31f
        original.applyLimbDamage(
            rawDamage = 30f,
            rng = Random(42),
            forcedLimb = LimbZone.RIGHT_LEG,
            bleedChance = 1f,
            heavyBleedChance = 0f,
            deepBiteChance = 1f,
        )

        val zombies = listOf(
            ZombieEntityState(1, ZombieVariant.GRABBER, 12.4f, 9.0f, -4.2f, 135f, 19.5f),
            ZombieEntityState(2, ZombieVariant.BRUTE, -8.1f, 9.0f, 14.3f, 270f, 44.0f),
        )
        val corpses = listOf(
            ZombieCorpseState(3, ZombieVariant.SHAMBLER, 2.2f, 9.0f, 3.3f, 90f, isPulped = false, reviveTimerSeconds = 180f),
            ZombieCorpseState(4, ZombieVariant.RUNNER, -1.5f, 9.0f, 6.7f, 45f, isPulped = true, reviveTimerSeconds = 420f),
        )

        val blob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "MELEE:120,SURVIVAL:80",
            unlocked = emptySet(),
            survivalBlob = original.serialize(),
            zombieBlob = ZombieEvolutionTable.serializeEntities(zombies, corpses),
        )

        // Base skills CSV stays isolated from appended metadata sections
        assertEquals("MELEE:120,SURVIVAL:80", CddaLockSystem.baseSkillsPart(blob))

        // Restore survival state
        val restoredSurv = CddaSurvivalState()
        restoredSurv.deserialize(CddaLockSystem.extractMetaSection(blob, "SURV"))
        assertEquals(63, restoredSurv.thirst.toInt())
        assertEquals(55, restoredSurv.fatigue.toInt())
        assertEquals(31, restoredSurv.weariness.toInt())
        assertEquals(25, restoredSurv.systemicInfection.toInt())
        assertTrue(restoredSurv.limb(LimbZone.RIGHT_LEG).hasDeepBite)
        assertEquals(BleedingLevel.LIGHT, restoredSurv.limb(LimbZone.RIGHT_LEG).bleeding)

        // Restore zombies & corpses
        val restoredZombies = mutableListOf<ZombieEntityState>()
        val restoredCorpses = mutableListOf<ZombieCorpseState>()
        var idSeq = 1
        ZombieEvolutionTable.deserializeEntities(
            CddaLockSystem.extractMetaSection(blob, "ZOMB"),
            restoredZombies,
            restoredCorpses,
            nextId = { idSeq++ },
        )
        assertEquals(2, restoredZombies.size)
        assertEquals(ZombieVariant.GRABBER, restoredZombies[0].variant)
        assertEquals(ZombieVariant.BRUTE, restoredZombies[1].variant)
        assertEquals(2, restoredCorpses.size)
        assertFalse(restoredCorpses[0].isPulped)
        assertTrue(restoredCorpses[1].isPulped)

        // Legacy blob without SURV/ZOMB falls back safely to defaults
        val legacyBlob = "MELEE:50;LOCKS=;TRAPS="
        assertNull(CddaLockSystem.extractMetaSection(legacyBlob, "SURV"))
        val legacySurv = CddaSurvivalState()
        legacySurv.deserialize(CddaLockSystem.extractMetaSection(legacyBlob, "SURV"))
        assertEquals(100, legacySurv.thirst.toInt())
        assertFalse(legacySurv.hasActiveBleeding)
    }

    @Test
    fun restCommandIsRoutedThroughGameSimulationWhenSafe() {
        val sim = newCddaSim()
        buildFlatArenaAtSpawn(sim)
        sim.zombieAndStealthSystem.clearAll()
        sim.cddaSurvival.fatigue = 70f
        sim.cddaSurvival.weariness = 50f
        val timeBefore = sim.worldElapsedSeconds

        sim.commands.post(GameCommand.RestOrSleep(1f))
        sim.step(0.016f)

        assertTrue("Rest should reduce fatigue", sim.cddaSurvival.fatigue < 70f)
        assertTrue("Rest should advance world clock", sim.worldElapsedSeconds > timeBefore)
    }

    @Test
    fun cddaClockStarterHotbarLockSuffixesAndLargeBackupRoundTripCleanly() {
        var savedSnap: com.example.game.core.SaveSnapshot? = null
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = { savedSnap = it },
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        assertEquals("Cataclysm mode should start holding Pistol (slot 1)", 1, sim.selectedHotbarIndex)

        // Advance clock by 3 full days via sleep/actions and unlock a container
        sim.zombieAndStealthSystem.clearAll()
        sim.unlockedContainers.add(com.example.game.core.ContainerCoord(12, 2, -8))
        sim.advanceCddaTime(3f * 86_400f)
        val expectedClock = sim.worldElapsedSeconds
        val expectedEvoDay = sim.zombieAndStealthSystem.currentEvolutionDay()
        assertTrue("Evolution day should advance past day 1", expectedEvoDay >= 4)

        sim.worldPersistenceSystem.emitSaveSnapshot()
        val snap = savedSnap!!

        // Direct decodeUnlocked on merged blob with ;SURV=/;ZOMB=/;CLK= must still recover coordinates
        val decodedDirect = CddaLockSystem.decodeUnlocked(snap.meta.skillsBlob)
        assertTrue(com.example.game.core.ContainerCoord(12, 2, -8) in decodedDirect)

        // Round-trip through a fresh simulation via WorldBackupCodec (including a >70KB skillsBlob test)
        val encoded = com.example.game.data.WorldBackupCodec.encode(snap)
        val restored = com.example.game.data.WorldBackupCodec.decode(encoded)
        val sim2 = newCddaSim()
        sim2.worldPersistenceSystem.applyLoadedWorld(restored.payload)
        assertEquals(expectedClock, sim2.worldElapsedSeconds, 0.05)
        assertEquals(expectedEvoDay, sim2.zombieAndStealthSystem.currentEvolutionDay())
        assertTrue(com.example.game.core.ContainerCoord(12, 2, -8) in sim2.unlockedContainers)

        // Verify >64 KB skillsBlob encodes and decodes without UTFDataFormatException
        val hugeSkillsBlob = buildString(90_000) {
            append("MELEE:100")
            for (i in 0 until 7_500) {
                append(",u:").append(i).append(":1:0")
            }
            append(";CLK=99999.50")
        }
        assertTrue(hugeSkillsBlob.toByteArray(Charsets.UTF_8).size > 65_535)
        val largeSnap = snap.copy(meta = snap.meta.copy(skillsBlob = hugeSkillsBlob))
        val largeDecoded = com.example.game.data.WorldBackupCodec.decode(
            com.example.game.data.WorldBackupCodec.encode(largeSnap),
        )
        assertEquals(hugeSkillsBlob, largeDecoded.snapshot.meta.skillsBlob)
    }
}
