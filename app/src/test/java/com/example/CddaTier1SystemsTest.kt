package com.example

import com.example.game.core.BleedingLevel
import com.example.game.core.BloodShockTier
import com.example.game.core.CardioTier
import com.example.game.core.CddaCauterizeRules
import com.example.game.core.CddaCharacterRuntimeCodec
import com.example.game.core.CddaCharacterRuntimeState
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaScentGrid
import com.example.game.core.CddaSurvivalState
import com.example.game.core.CddaSwimmingRules
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.TailoringActionCheck
import com.example.game.core.WeakpointKnowledgeState
import com.example.game.core.ZombieVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaTier1SystemsTest {

    @Test
    fun arterialBleedBlocksStandardBandageAndDrainsBloodRapidly() {
        val surv = CddaSurvivalState()
        surv.applyLimbDamage(
            rawDamage = 18f,
            rng = Random(7),
            forcedLimb = LimbZone.LEFT_ARM,
            bleedChance = 1f,
            heavyBleedChance = 1f,
            arterialChance = 1f,
        )
        assertEquals(BleedingLevel.ARTERIAL, surv.limb(LimbZone.LEFT_ARM).bleeding)
        assertTrue(surv.hasArterialBleed)

        val bandageOut = surv.applyMedicalTreatment(ItemId.BANDAGE, LimbZone.LEFT_ARM)
        assertFalse(bandageOut.applied)
        val poulticeOut = surv.applyMedicalTreatment(ItemId.HERBAL_POULTICE, LimbZone.LEFT_ARM)
        assertFalse(poulticeOut.applied)

        val startBlood = surv.bloodVolume
        repeat(20) {
            surv.tick(dt = 1f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        }
        assertTrue("Blood should drop sharply under arterial bleed", surv.bloodVolume < startBlood - 30f)
        assertTrue(surv.bloodShockTier.isHazard)
    }

    @Test
    fun bloodCollapseTriggersLethalVitalDeath() {
        val surv = CddaSurvivalState()
        surv.applyLimbDamage(
            rawDamage = 15f,
            rng = Random(1),
            forcedLimb = LimbZone.RIGHT_LEG,
            bleedChance = 1f,
            heavyBleedChance = 1f,
            arterialChance = 1f,
        )
        repeat(60) {
            surv.tick(dt = 1f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        }
        assertTrue(surv.bloodVolume <= 0.1f)
        assertEquals(BloodShockTier.COLLAPSE, surv.bloodShockTier)
        assertTrue(surv.isVitalDead)
    }

    @Test
    fun tourniquetHaltsArterialLossAndCausesNecrosisAfterSafeWindow() {
        val surv = CddaSurvivalState()
        surv.applyLimbDamage(
            rawDamage = 14f,
            rng = Random(3),
            forcedLimb = LimbZone.RIGHT_ARM,
            bleedChance = 1f,
            heavyBleedChance = 1f,
            arterialChance = 1f,
        )
        val tqOut = surv.applyMedicalTreatment(ItemId.TOURNIQUET, LimbZone.RIGHT_ARM)
        assertTrue(tqOut.applied)
        assertTrue(surv.limb(LimbZone.RIGHT_ARM).tourniquetApplied)

        val bloodAtClamp = surv.bloodVolume
        val hpAtClamp = surv.limb(LimbZone.RIGHT_ARM).currentHp
        repeat(20) {
            surv.tick(dt = 1f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        }
        assertTrue("Tourniquet must prevent arterial blood loss", surv.bloodVolume >= bloodAtClamp - 0.1f)
        assertFalse(surv.limb(LimbZone.RIGHT_ARM).tourniquetDamageActive)

        // Advance past the 90s tourniquet safe threshold
        repeat(85) {
            surv.tick(dt = 1f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        }
        assertTrue(surv.limb(LimbZone.RIGHT_ARM).tourniquetDamageActive)
        assertTrue(surv.limb(LimbZone.RIGHT_ARM).currentHp < hpAtClamp)

        // Removing tourniquet before sealing warns that arterial bleed resumed
        val remOut = surv.removeTourniquet(LimbZone.RIGHT_ARM)
        assertTrue(remOut.applied)
        assertFalse(surv.limb(LimbZone.RIGHT_ARM).tourniquetApplied)
        assertEquals(BleedingLevel.ARTERIAL, surv.limb(LimbZone.RIGHT_ARM).bleeding)
    }

    @Test
    fun hemostaticPowderAndCauterizeSealArterialBleeds() {
        val surv = CddaSurvivalState()
        surv.applyLimbDamage(
            rawDamage = 10f,
            rng = Random(5),
            forcedLimb = LimbZone.LEFT_LEG,
            bleedChance = 1f,
            heavyBleedChance = 1f,
            arterialChance = 1f,
        )
        val hemoOut = surv.applyMedicalTreatment(ItemId.HEMOSTATIC_POWDER, LimbZone.LEFT_LEG)
        assertTrue(hemoOut.applied)
        assertEquals(BleedingLevel.NONE, surv.limb(LimbZone.LEFT_LEG).bleeding)

        surv.applyLimbDamage(
            rawDamage = 10f,
            rng = Random(9),
            forcedLimb = LimbZone.TORSO,
            bleedChance = 1f,
            heavyBleedChance = 1f,
            arterialChance = 1f,
        )
        val hpBefore = surv.limb(LimbZone.TORSO).currentHp
        val painBefore = surv.pain
        val cautOut = surv.cauterizeLimb(LimbZone.TORSO, "Welding Torch")
        assertTrue(cautOut.applied)
        assertEquals(BleedingLevel.NONE, surv.limb(LimbZone.TORSO).bleeding)
        assertTrue(surv.limb(LimbZone.TORSO).currentHp < hpBefore)
        assertTrue(surv.pain > painBefore)
    }

    @Test
    fun cauterizeToolCheckAcceptsWeldingTorchOrHeatedBlade() {
        val emptySlots = Array(10) { InventorySlot() }
        assertNull(CddaCauterizeRules.findToolLabel(emptySlots, nearFire = true))

        val knifeSlots = Array(10) { InventorySlot() }
        knifeSlots[0] = InventorySlot(ItemId.COMBAT_KNIFE, 1)
        assertNull(CddaCauterizeRules.findToolLabel(knifeSlots, nearFire = false))
        assertNotNull(CddaCauterizeRules.findToolLabel(knifeSlots, nearFire = true))

        val torchSlots = Array(10) { InventorySlot() }
        torchSlots[0] = InventorySlot(ItemId.WELDING_TORCH, 1)
        assertEquals("Welding Torch", CddaCauterizeRules.findToolLabel(torchSlots, nearFire = false))
    }

    @Test
    fun cardioImprovesWithExertionAndDecaysWhileSedentary() {
        val surv = CddaSurvivalState()
        val initial = surv.cardio
        repeat(60) {
            surv.addExertion(12f)
            surv.tick(dt = 1f, isMoving = true, isRunningOrSprinting = true, isOverburdened = false, nearCampfire = false)
        }
        assertTrue("Cardio should rise under sustained exertion", surv.cardio > initial)
        assertTrue(surv.cardioTrend > 0f)

        val peak = surv.cardio
        repeat(120) {
            surv.tick(dt = 1f, isMoving = false, isRunningOrSprinting = false, isOverburdened = false, nearCampfire = false)
        }
        assertTrue("Cardio should slowly decay while sedentary", surv.cardio < peak)
        assertEquals(CardioTier.OUT_OF_SHAPE, CardioTier.fromValue(25f))
        assertEquals(CardioTier.ATHLETE, CardioTier.fromValue(85f))
    }

    @Test
    fun weakpointsProgressViaDissectionAndCombatAndSerializeRoundTrip() {
        val wp = WeakpointKnowledgeState()
        assertEquals(0f, wp.armorBypassFraction(ZombieVariant.HULK), 1e-4f)

        wp.recordDissection(ZombieVariant.HULK, healthCareLevel = 2)
        val afterDissect = wp.progressFor(ZombieVariant.HULK)
        assertTrue(afterDissect >= 0.34f)
        assertTrue(wp.armorBypassFraction(ZombieVariant.HULK) > 0.2f)

        wp.recordCombatHit(ZombieVariant.HULK, isCrit = true)
        assertTrue(wp.progressFor(ZombieVariant.HULK) > afterDissect)

        val encoded = wp.serialize()
        val restored = WeakpointKnowledgeState()
        restored.deserialize(encoded)
        assertEquals(wp.progressFor(ZombieVariant.HULK), restored.progressFor(ZombieVariant.HULK), 0.002f)

        // Ensure CharacterRuntimeCodec persists weakpointsBlob and tolerates legacy blobs without line 17
        val runtime = CddaCharacterRuntimeState(playerX = 1f, playerY = 2f, playerZ = 3f, weakpointsBlob = encoded)
        val decoded = CddaCharacterRuntimeCodec.decode(CddaCharacterRuntimeCodec.encode(runtime))
        assertNotNull(decoded)
        assertEquals(encoded, decoded!!.weakpointsBlob)

        val legacy = CddaCharacterRuntimeCodec.encode(runtime).split('\n').take(17).joinToString("\n")
        assertEquals("", CddaCharacterRuntimeCodec.decode(legacy)!!.weakpointsBlob)
    }

    @Test
    fun scentGridDriftsDownwindAndScrubsInRainOrWater() {
        val grid = CddaScentGrid()
        repeat(6) {
            grid.step(
                dt = 0.5f,
                playerX = 10f,
                playerZ = 10f,
                isMoving = true,
                isSprinting = true,
                isInWater = false,
                isRaining = false,
                hasActiveBleed = true,
                hasArterialBleed = false,
                odorousFoodCount = 2,
                windAngleRad = 0f, // Blows +X (East)
                windSpeedMps = 8f,
            )
        }
        val downwind = grid.sampleAt(11f, 10f)
        val upwind = grid.sampleAt(9f, 10f)
        assertTrue("Downwind cell should carry more scent than upwind ($downwind vs $upwind)", downwind > upwind)
        val grad = grid.gradientDirectionAt(13f, 10f, threshold = 0.5f)
        assertNotNull("Expected downwind tile to carry a gradient back toward the plume", grad)
        assertTrue("Gradient from downwind should point upwind (dx < 0), got $grad", grad!!.first < 0f)

        val dryEmission = grid.lastPlayerEmission
        grid.step(
            dt = 0.5f, playerX = 10f, playerZ = 10f, isMoving = false, isSprinting = false,
            isInWater = false, isRaining = true, hasActiveBleed = true, hasArterialBleed = false,
            odorousFoodCount = 2, windAngleRad = 0f, windSpeedMps = 8f,
        )
        assertTrue("Rain should mask scent emission", grid.lastPlayerEmission < dryEmission)

        grid.step(
            dt = 0.5f, playerX = 10f, playerZ = 10f, isMoving = false, isSprinting = false,
            isInWater = true, isRaining = false, hasActiveBleed = true, hasArterialBleed = false,
            odorousFoodCount = 2, windAngleRad = 0f, windSpeedMps = 8f,
        )
        assertTrue("Water should wash scent even further", grid.lastPlayerEmission < dryEmission * 0.25f)
    }

    @Test
    fun swimmingRulesScaleBreathAndDetectSinking() {
        val lowBreath = CddaSwimmingRules.maxBreathSeconds(athleticsLevel = 0, cardio = 30f)
        val highBreath = CddaSwimmingRules.maxBreathSeconds(athleticsLevel = 6, cardio = 85f)
        assertTrue(highBreath > lowBreath + 15f)

        assertFalse(CddaSwimmingRules.isSinking(carriedWeightGrams = 6000, limbEncumbranceTotal = 10, athleticsLevel = 2))
        assertTrue(CddaSwimmingRules.isSinking(carriedWeightGrams = 40000, limbEncumbranceTotal = 45, athleticsLevel = 0))

        val lightSpeed = CddaSwimmingRules.swimSpeedMultiplier(5000, 5, athleticsLevel = 3)
        val heavySpeed = CddaSwimmingRules.swimSpeedMultiplier(35000, 40, athleticsLevel = 0)
        assertTrue(lightSpeed > heavySpeed)
    }

    @Test
    fun unfittedGarmentAddsEncumbrancePenaltyUntilTailoredToFit() {
        val slots = Array(44) { InventorySlot() }
        val baseGarment = CddaClothingAndArmor.initializedSlot(ItemId.CARGO_PANTS)
        val unfittedGarment = CddaClothingAndArmor.markUnfitted(baseGarment)
        assertTrue(CddaClothingAndArmor.isUnfitted(unfittedGarment))

        slots[com.example.game.core.ArmorSlot.LEGS.slotIndex] = baseGarment
        val encFitted = CddaWeightAndEncumbrance.computeState(slots, strength = 8).legs.base

        slots[com.example.game.core.ArmorSlot.LEGS.slotIndex] = unfittedGarment
        val encUnfitted = CddaWeightAndEncumbrance.computeState(slots, strength = 8).legs.base
        val penalty = CddaClothingAndArmor.unfittedEncumbrancePenalty(ItemId.CARGO_PANTS)
        assertEquals(encFitted + penalty, encUnfitted)

        // Requires sewing kit + tailoring material to fit
        slots[0] = InventorySlot(ItemId.SEWING_KIT, 1)
        slots[1] = InventorySlot(ItemId.CLOTH_RAG, 2)
        val check = CddaClothingAndArmor.checkFit(slots, com.example.game.core.ArmorSlot.LEGS.slotIndex, tailoringLevel = 3)
        assertTrue(check is TailoringActionCheck.Ready)
        assertTrue(CddaClothingAndArmor.applyFit(slots, com.example.game.core.ArmorSlot.LEGS.slotIndex, tailoringLevel = 3))
        assertFalse(CddaClothingAndArmor.isUnfitted(slots[com.example.game.core.ArmorSlot.LEGS.slotIndex]))
        val encAfterFit = CddaWeightAndEncumbrance.computeState(slots, strength = 8).legs.base
        assertEquals(encFitted, encAfterFit)
    }

    @Test
    fun survivalSerializationPreservesBloodCardioAndTourniquetWithLegacyFallback() {
        val surv = CddaSurvivalState()
        surv.applyLimbDamage(12f, Random(2), forcedLimb = LimbZone.LEFT_ARM, bleedChance = 1f, heavyBleedChance = 1f, arterialChance = 1f)
        surv.applyMedicalTreatment(ItemId.TOURNIQUET, LimbZone.LEFT_ARM)
        repeat(15) {
            surv.addExertion(10f)
            surv.tick(dt = 1f, isMoving = true, isRunningOrSprinting = true, isOverburdened = false, nearCampfire = false)
        }
        val encoded = surv.serialize()
        val restored = CddaSurvivalState()
        restored.deserialize(encoded)
        assertEquals(surv.bloodVolume, restored.bloodVolume, 0.25f)
        assertEquals(surv.cardio, restored.cardio, 0.25f)
        assertTrue(restored.limb(LimbZone.LEFT_ARM).tourniquetApplied)
        assertEquals(surv.limb(LimbZone.LEFT_ARM).tourniquetElapsedSec, restored.limb(LimbZone.LEFT_ARM).tourniquetElapsedSec, 0.25f)
    }
}
