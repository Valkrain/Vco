package com.example

import com.example.game.core.BlockId
import com.example.game.core.CDDA_TIER4_SAVE_VERSION
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaFireAndSmokeEngine
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaMetabolismState
import com.example.game.core.CddaPreservationSystem
import com.example.game.core.CddaSurvivalState
import com.example.game.core.DependencyTier
import com.example.game.core.FoodSpoilageEngine
import com.example.game.core.FreshnessTier
import com.example.game.core.InfectionStage
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.VitaminTier
import com.example.game.core.WeatherKind
import com.example.game.core.WeightTier
import com.example.game.core.WorldMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaTier4SurvivalSystemsTest {

    @Test
    fun metabolism_tracksCaloriesVitaminsDependencyAndRoundTrips() {
        val met = CddaMetabolismState()
        assertEquals(WeightTier.HEALTHY, met.weightTier)
        assertEquals(VitaminTier.HEALTHY, met.vitaminTier)
        assertEquals(DependencyTier.NONE, met.dependencyTier)

        // Repeated painkiller dosing builds dependency & issues clear warning
        var lastWarn: String? = null
        repeat(4) { lastWarn = met.onTakeMedication(ItemId.PAINKILLERS) }
        assertNotNull(lastWarn)
        assertEquals(DependencyTier.DEPENDENT, met.dependencyTier)

        // Abstaining past withdrawal onset activates gentle withdrawal
        met.tick(300f, exertionScale = 1.0f)
        assertEquals(DependencyTier.WITHDRAWAL, met.dependencyTier)
        assertTrue(met.moveSpeedMultiplier < 1.0f)
        assertTrue(met.moraleModifier < 0)

        // Long starvation drops calories to underweight & vitamins low
        val starver = CddaMetabolismState()
        starver.tick(2000f, exertionScale = 1.2f)
        assertEquals(WeightTier.UNDERWEIGHT, starver.weightTier)

        // Save/load round-trip preserves exact state
        val encoded = met.serialize()
        val restored = CddaMetabolismState()
        restored.deserialize(encoded)
        assertEquals(met.dependencyTier, restored.dependencyTier)
        assertEquals(met.weightTier, restored.weightTier)
        assertEquals(met.vitamins, restored.vitamins, 0.2f)
    }

    @Test
    fun metabolism_infectionStagesEscalateFromDeepBiteToSepsis() {
        val met = CddaMetabolismState()
        val surv = CddaSurvivalState()
        assertEquals(InfectionStage.NONE, met.computeInfectionStage(surv))

        surv.applyLimbDamage(
            rawDamage = 6f,
            rng = Random(7),
            forcedLimb = LimbZone.LEFT_ARM,
            bleedChance = 0f,
            heavyBleedChance = 0f,
            deepBiteChance = 1f,
        )
        assertEquals(InfectionStage.EXPOSED, met.computeInfectionStage(surv))

        surv.tick(
            dt = CddaSurvivalState.DEEP_BITE_TO_INFECTION_SECONDS + 5f,
            isMoving = false,
            isRunningOrSprinting = false,
            isOverburdened = false,
            nearCampfire = false,
        )
        assertEquals(InfectionStage.INFECTED, met.computeInfectionStage(surv))

        surv.systemicInfection = 62f
        assertEquals(InfectionStage.SEPSIS, met.computeInfectionStage(surv))
    }

    @Test
    fun preservation_rainFunnelFillsAndSmokingRackConvertsAndRoundTrips() {
        val pres = CddaPreservationSystem()
        pres.registerFunnel(2, 4, 2)
        pres.registerRack(5, 4, 5)
        assertTrue(pres.loadRack(5, 4, 5, ItemId.RAW_BEEF))

        // Rain fills sky-exposed funnel; campfire speeds smoking rack 3x
        pres.tick(
            dtSeconds = 30f,
            weather = WeatherKind.THUNDERSTORM,
            isSkyExposed = { _, _, _ -> true },
            isNearHeatSource = { _, _, _ -> true },
        )
        assertTrue((pres.rainFunnels.values.first().waterCharges) > 4f)
        assertTrue(pres.smokingRacks.values.first().ready)

        val drawn = pres.drawWaterFromFunnel(2, 4, 2, 3)
        assertEquals(3, drawn)

        val smoked = pres.retrieveFromRack(5, 4, 5)
        assertEquals(ItemId.SMOKED_RATION, smoked)
        assertNull(pres.retrieveFromRack(5, 4, 5))

        // Serialization round-trip
        pres.loadRack(5, 4, 5, ItemId.WILD_BERRIES)
        pres.tick(10f, WeatherKind.RAIN, { _, _, _ -> true }, { _, _, _ -> false })
        val raw = pres.serialize()
        val copy = CddaPreservationSystem()
        copy.deserialize(raw)
        assertEquals(pres.rainFunnels.size, copy.rainFunnels.size)
        assertEquals(pres.smokingRacks.values.first().inputItemId, copy.smokingRacks.values.first().inputItemId)
    }

    @Test
    fun freezing_haltsSpoilageBelowZeroAndThawsNearHeat() {
        val beefSlots = arrayOf(InventorySlot(ItemId.RAW_BEEF, 1, spoilSeconds = 10f))
        assertTrue(FoodSpoilageEngine.isFrozen(ItemId.RAW_BEEF, ambientTempC = -5f, nearHeat = false))
        assertFalse(FoodSpoilageEngine.isFrozen(ItemId.RAW_BEEF, ambientTempC = -5f, nearHeat = true))
        assertEquals("FROZEN", FoodSpoilageEngine.badgeLabel(beefSlots[0], ambientTempC = -5f, nearHeat = false))

        FoodSpoilageEngine.advanceSlots(beefSlots, dtSeconds = 600f, ambientTempC = -5f, isUnderground = false)
        assertEquals(10f, beefSlots[0].spoilSeconds, 0.01f)

        // When warmed by heat source, spoilage resumes normally
        FoodSpoilageEngine.advanceSlots(beefSlots, dtSeconds = 100f, ambientTempC = -5f, isUnderground = false, nearHeat = true)
        assertTrue(beefSlots[0].spoilSeconds > 10f)
        assertEquals(FreshnessTier.FRESH, FoodSpoilageEngine.tierFor(beefSlots[0]))
    }

    @Test
    fun fireAndSmoke_respectsFirebreaksCapsSpreadAndGasMaskProtects() {
        val fire = CddaFireAndSmokeEngine()
        assertTrue(CddaFireAndSmokeEngine.isFirebreak(BlockId.STONE))
        assertTrue(CddaFireAndSmokeEngine.isFirebreak(BlockId.BRICK_BLOCK))
        assertTrue(CddaFireAndSmokeEngine.isFirebreak(BlockId.WATER))
        assertFalse(CddaFireAndSmokeEngine.isFlammable(BlockId.STONE))
        assertTrue(CddaFireAndSmokeEngine.isFlammable(BlockId.PLYWOOD_BARRICADE))

        assertTrue(fire.ignite(0, 4, 0, BlockId.PLYWOOD_BARRICADE, durationSeconds = 8f))
        val res = fire.tickFires(
            dtSeconds = 4f,
            playerX = 0f,
            playerY = 4f,
            playerZ = 0f,
            getBlock = { x, y, z ->
                if (y == 4 && (x == 0 || x == 1) && z == 0) BlockId.PLYWOOD_BARRICADE else BlockId.STONE
            },
            rng = Random(1),
        )
        assertTrue(res.newlyIgnited.all { it.x == 1 && it.z == 0 })
        assertTrue(fire.activeFires.isNotEmpty())

        // Indoor smoke triggers coughing without mask, filtered with Gas Mask
        val unmasked = fire.sampleSmokeExposure(0.5f, 5.0f, 0.5f, isIndoors = true, wornFilterDefense = 0f)
        assertTrue(unmasked.isCoughing)
        assertFalse(unmasked.isProtectedByMask)

        val masked = fire.sampleSmokeExposure(0.5f, 5.0f, 0.5f, isIndoors = true, wornFilterDefense = 1.0f)
        assertFalse(masked.isCoughing)
        assertTrue(masked.isProtectedByMask)
        assertEquals(0f, fire.consumeInhalationTick(5f), 0.001f)

        // Legacy v4 rejected; v5 accepted
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0;CVER=$CDDA_TIER4_SAVE_VERSION"))
        assertFalse(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0;CVER=$CDDA_TIER5_SAVE_VERSION"))
    }
}
