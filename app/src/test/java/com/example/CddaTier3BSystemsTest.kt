package com.example

import com.example.game.core.BionicId
import com.example.game.core.CDDA_TIER3A_SAVE_VERSION
import com.example.game.core.CDDA_TIER3B_SAVE_VERSION
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaBionicState
import com.example.game.core.CddaCharacterBuild
import com.example.game.core.CddaCharacterRuntimeCodec
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaMutationState
import com.example.game.core.CddaPowerGridManager
import com.example.game.core.CddaTrapKind
import com.example.game.core.CddaTrapManager
import com.example.game.core.CddaWorldUnlockLedger
import com.example.game.core.CharacterCreationMode
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.MutationId
import com.example.game.core.MutationLine
import com.example.game.core.PowerNodeKind
import com.example.game.core.WorldTechBlueprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaTier3BSystemsTest {

    @Test
    fun bionics_installPreviewAutodocPowerToggleAndRoundTrip() {
        val state = CddaBionicState()
        val bare = state.previewInstall(BionicId.SUBDERMAL_ARMOR, hasAnesthetic = false, nearPoweredAutodoc = false, electronicsLevel = 1, healthCareLevel = 1)
        val aided = state.previewInstall(BionicId.SUBDERMAL_ARMOR, hasAnesthetic = true, nearPoweredAutodoc = true, electronicsLevel = 1, healthCareLevel = 1)
        assertTrue(aided.successChance > bare.successChance + 0.35f)
        assertTrue(bare.missingAnestheticRisk)
        assertFalse(aided.missingAnestheticRisk)

        val storagePreview = state.previewInstall(BionicId.POWER_STORAGE, hasAnesthetic = true, nearPoweredAutodoc = true, electronicsLevel = 5, healthCareLevel = 5)
        val storageRes = state.resolveInstall(storagePreview, Random(1))
        assertTrue(storageRes.succeeded)
        assertTrue(state.maxPowerKj() > CddaBionicState.BASE_MAX_POWER_KJ)

        state.installed.add(BionicId.TARGETING)
        assertTrue(state.toggle(BionicId.TARGETING))
        assertTrue(state.isActive(BionicId.TARGETING))
        assertTrue(state.computeModifiers().rangedSpreadMult < 0.7f)

        val before = state.powerKj
        val tickRes = state.tick(dt = 2f, isMoving = false)
        assertTrue(tickRes.drainedOut.isEmpty())
        assertTrue(state.powerKj < before)

        val encoded = state.serialize()
        val restored = CddaBionicState().also { it.deserialize(encoded) }
        assertEquals(state.installed, restored.installed)
        assertEquals(state.active, restored.active)
        assertEquals(state.powerKj, restored.powerKj, 0.2f)

        assertTrue(state.uninstall(BionicId.TARGETING))
        assertFalse(state.isInstalled(BionicId.TARGETING))
    }

    @Test
    fun mutations_serumThresholdPurifierAndRoundTrip() {
        val state = CddaMutationState()
        val rng = Random(42)

        val r1 = state.injectSerum(MutationLine.BEAST, rng)
        val r2 = state.injectSerum(MutationLine.BEAST, rng)
        val r3 = state.injectSerum(MutationLine.BEAST, rng)
        assertNotNull(r1.gained)
        assertNotNull(r2.gained)
        assertEquals(MutationLine.BEAST, r3.crossedThreshold)
        assertEquals(MutationLine.BEAST, state.thresholdLine)
        assertTrue(MutationId.BEAST_THRESHOLD in state.mutations)
        assertTrue(state.computeModifiers().strBonus >= 2)

        // Add a random negative mutation so Purifier can target it; threshold stays protected
        state.mutations.add(MutationId.BEAST_FERAL_HUNGER)
        repeat(6) { state.injectPurifier(Random(it)) }
        assertTrue(MutationId.BEAST_THRESHOLD in state.mutations)

        val encoded = state.serialize()
        val restored = CddaMutationState().also { it.deserialize(encoded) }
        assertEquals(state.thresholdLine, restored.thresholdLine)
        assertEquals(state.mutations, restored.mutations)
        assertEquals(state.lineDoses, restored.lineDoses)
    }

    @Test
    fun traps_triggerMultiUseResetDisarmAndRoundTrip() {
        val mgr = CddaTrapManager()
        mgr.recordPlaced(10, 4, 12, CddaTrapKind.BEAR_TRAP)
        mgr.recordPlaced(11, 4, 12, CddaTrapKind.CALTROPS)
        mgr.recordPlaced(12, 4, 12, CddaTrapKind.TRIPWIRE_ALARM)

        val bear = mgr.triggerAt(10, 4, 12)
        assertNotNull(bear)
        assertEquals(26f, bear!!.damage, 0.01f)
        assertEquals(3, bear.bleedLevel)
        assertNull(mgr.trapAt(10, 4, 12)) // single-use consumed

        val cal1 = mgr.triggerAt(11, 4, 12)
        assertNotNull(cal1)
        assertFalse(cal1!!.consumed)
        assertTrue(mgr.trapAt(11, 4, 12)!!.armed) // multi-use caltrops remain armed

        val alarm = mgr.triggerAt(12, 4, 12)
        assertNotNull(alarm)
        assertTrue(alarm!!.noiseRadius >= 25f)

        mgr.recordPlaced(15, 4, 15, CddaTrapKind.NAILBOARD)
        val enc = mgr.serialize()
        val restored = CddaTrapManager().also { it.deserialize(enc) }
        assertEquals(2, restored.all().size) // caltrops + nailboard survived
        val disarmed = restored.disarmTrap(15, 4, 15)
        assertNotNull(disarmed)
        assertNull(restored.trapAt(15, 4, 15))
    }

    @Test
    fun powerGrid_solarClusterGeneratorMinifridgeAndRoundTrip() {
        val grid = CddaPowerGridManager()
        assertEquals(0f, CddaPowerGridManager.solarDaylightFactor(0.0f), 0.001f)
        assertTrue(CddaPowerGridManager.solarDaylightFactor(0.5f) > 0.95f)

        grid.placeNode(0, 4, 0, PowerNodeKind.SOLAR_PANEL)
        grid.placeNode(2, 4, 0, PowerNodeKind.BATTERY_BANK)
        grid.placeNode(4, 4, 0, PowerNodeKind.POWERED_MINIFRIDGE)
        grid.placeNode(6, 4, 0, PowerNodeKind.AUTODOC_RIG)
        grid.placeNode(8, 4, 0, PowerNodeKind.FUEL_GENERATOR, initialFuel = 40f)

        val noonSnap = grid.clusterSnapshotFor(0, 4, 0, dayTime = 0.5f, weatherSolarMult = 1f)!!
        assertEquals(5, noonSnap.nodeCount)
        assertTrue(noonSnap.isPowered)
        assertTrue(noonSnap.generationWatts > 400f)
        assertTrue(grid.isMinifridgePoweredNear(4f, 4f, 0f, dayTime = 0.5f, weatherSolarMult = 1f))
        assertTrue(grid.isAutodocPoweredNear(6f, 4f, 0f, dayTime = 0.5f, weatherSolarMult = 1f))

        val report = grid.tick(dt = 5f, dayTime = 0.5f, weatherSolarMult = 1f)
        assertEquals(1, report.activeGeneratorNoiseCoords.size)
        assertTrue(grid.nodeAt(8, 4, 0)!!.fuelPercent < 40f)

        val pulled = grid.consumeClusterChargeNear(5f, 4f, 0f, 50f)
        // Charging station absent -> 0 pulled
        assertEquals(0f, pulled, 0.001f)

        val enc = grid.serialize()
        val restored = CddaPowerGridManager().also { it.deserialize(enc) }
        assertEquals(5, restored.all().size)
        assertEquals(grid.nodeAt(2, 4, 0)!!.chargeKj, restored.nodeAt(2, 4, 0)!!.chargeKj, 0.2f)
    }

    @Test
    fun worldUnlocks_pointBuyAndStarterKitGrantAndRoundTrip() {
        val ledger = CddaWorldUnlockLedger()
        assertTrue(ledger.unlockBionic(BionicId.POWER_STORAGE))
        assertTrue(ledger.unlockSerumLine(MutationLine.ALPHA))
        assertTrue(ledger.unlockBlueprint(WorldTechBlueprint.SOLAR_STARTER))
        assertEquals(3, ledger.totalCount())

        val enc = ledger.serialize()
        val restored = CddaWorldUnlockLedger.fromSerialized(enc)
        assertEquals(3, restored.totalCount())
        assertEquals(3, restored.availableOptions().size)

        val build = CddaCharacterBuild(
            characterName = "Elena",
            creationMode = CharacterCreationMode.POINT_BUY,
            selectedWorldUnlocks = setOf("B:POWER_STORAGE", "T:SOLAR_STARTER"),
        )
        assertEquals(4, build.worldUnlockCost())
        val baseBuild = build.copy(selectedWorldUnlocks = emptySet())
        assertEquals(baseBuild.pointsRemaining() - 4, build.pointsRemaining())

        val slots = Array(42) { InventorySlot() }
        CddaCharacterRuntimeCodec.populateStarterSlotsForCharacter(build, slots)
        assertTrue(slots.any { it.itemId == ItemId.CBM_POWER_STORAGE })
        assertTrue(slots.any { it.itemId == ItemId.ITEM_SOLAR_PANEL })
    }

    @Test
    fun saveVersion_rejectsTier3ASaveAndAcceptsTier3B() {
        val legacyV3 = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "MELEE:1:0",
            unlocked = emptySet(),
            cddaSaveVersion = CDDA_TIER3B_SAVE_VERSION,
            characterBuildBlob = "",
        )
        val currentV4 = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "MELEE:1:0",
            unlocked = emptySet(),
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            characterBuildBlob = "",
            worldUnlocksBlob = "POWER_STORAGE|ALPHA|SOLAR_STARTER",
            bionicsBlob = "1200|0|POWER_STORAGE|",
            mutationsBlob = "||ALPHA_FOCUS",
            powerGridBlob = "0:4:0:SOLAR_PANEL:0:0:1",
            trapsBlob = "2:4:2:BEAR_TRAP:1:1:1",
            metabolismBlob = "0,820,0,0,0,0,0",
            preservationBlob = "f:1:4:2:50",
            fireBlob = "3:4:3:2:14",
        )
        assertTrue(CddaLockSystem.isLegacyCddaSave(com.example.game.core.WorldMode.TIME_FREEZE_DEBUG, legacyV3))
        assertFalse(CddaLockSystem.isLegacyCddaSave(com.example.game.core.WorldMode.TIME_FREEZE_DEBUG, currentV4))
        assertEquals("POWER_STORAGE|ALPHA|SOLAR_STARTER", CddaLockSystem.extractMetaSection(currentV4, "WUNL"))
        assertEquals("1200|0|POWER_STORAGE|", CddaLockSystem.extractMetaSection(currentV4, "BION"))
        assertEquals("||ALPHA_FOCUS", CddaLockSystem.extractMetaSection(currentV4, "MUTS"))
        assertEquals("0:4:0:SOLAR_PANEL:0:0:1", CddaLockSystem.extractMetaSection(currentV4, "GRID"))
        assertEquals("2:4:2:BEAR_TRAP:1:1:1", CddaLockSystem.extractMetaSection(currentV4, "TRAP"))
        assertEquals("0,820,0,0,0,0,0", CddaLockSystem.extractMetaSection(currentV4, "METB"))
        assertEquals("f:1:4:2:50", CddaLockSystem.extractMetaSection(currentV4, "PRES"))
        assertEquals("3:4:3:2:14", CddaLockSystem.extractMetaSection(currentV4, "FIRE"))
    }

    @Test
    fun thermal_climateControlAndDenseFurProtectLimbs() {
        val dryWinter = com.example.game.core.WeatherAndSeasonState().apply {
            forceWeather(
                targetWeather = com.example.game.core.WeatherKind.OVERCAST,
                targetSeason = com.example.game.core.CddaSeason.WINTER,
                dayInSeason = 1,
                dayTime = 0.85f,
            )
        }
        val blizzard = com.example.game.core.WeatherAndSeasonState().apply {
            forceWeather(
                targetWeather = com.example.game.core.WeatherKind.BLIZZARD,
                targetSeason = com.example.game.core.CddaSeason.WINTER,
                dayInSeason = 1,
                dayTime = 0.85f,
            )
        }
        val emptySlots = Array(42) { InventorySlot() }
        val bare = com.example.game.core.CddaSurvivalState()
        val furry = com.example.game.core.CddaSurvivalState()
        val climate = com.example.game.core.CddaSurvivalState()

        repeat(20) {
            bare.tickWeatherAndThermal(1f, dryWinter, emptySlots, isSheltered = false, isUnderground = false, nearHeatSource = false, inWater = false)
            furry.tickWeatherAndThermal(1f, dryWinter, emptySlots, isSheltered = false, isUnderground = false, nearHeatSource = false, inWater = false, extraWarmthC = 6.5f)
            climate.tickWeatherAndThermal(1f, blizzard, emptySlots, isSheltered = false, isUnderground = false, nearHeatSource = false, inWater = false, climateActive = true)
        }

        val bareTemp = bare.limb(com.example.game.core.LimbZone.TORSO).temperatureC
        val furTemp = furry.limb(com.example.game.core.LimbZone.TORSO).temperatureC
        val cliTemp = climate.limb(com.example.game.core.LimbZone.TORSO).temperatureC

        assertTrue("Dense Fur should keep torso warmer ($furTemp vs $bareTemp)", furTemp > bareTemp + 0.5f)
        assertTrue("Climate Control should hold torso near 37C ($cliTemp)", kotlin.math.abs(cliTemp - 37.0f) < 1.0f)
    }

    @Test
    fun lockSystem_multitoolImprovesAllTier3BTrapPreviews() {
        val skills = com.example.game.core.PlayerSkills()
        for (kind in CddaTrapKind.entries) {
            val base = CddaLockSystem.previewAction(kind.blockId, skills, hasLockpickKit = false, hasImprovisedPick = false, hasMultitool = false)
            val tool = CddaLockSystem.previewAction(kind.blockId, skills, hasLockpickKit = false, hasImprovisedPick = false, hasMultitool = true)
            assertTrue("${kind.label} multitool should raise success", tool.successChance > base.successChance)
            assertTrue("${kind.label} multitool should reduce duration", tool.durationSeconds < base.durationSeconds)
        }
    }

    @Test
    fun worklight_emissionRespondsToPoweredState() {
        val block = com.example.game.core.BlockId.POWERED_WORKLIGHT
        assertEquals(0, com.example.game.core.VoxelLightProps.emissionFor(block, worklightPowered = false))
        assertEquals(15, com.example.game.core.VoxelLightProps.emissionFor(block, worklightPowered = true))
    }
}

