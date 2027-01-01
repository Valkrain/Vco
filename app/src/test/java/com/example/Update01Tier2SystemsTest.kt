package com.example

import com.example.game.core.AsthmaAndGlassesState
import com.example.game.core.AutoPickupSettings
import com.example.game.core.BaseZoneKind
import com.example.game.core.BaseZoneManager
import com.example.game.core.CddaCharacterRuntimeCodec
import com.example.game.core.CddaCharacterRuntimeState
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaStimulantState
import com.example.game.core.CddaSurvivalState
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CommonIllness
import com.example.game.core.CommonIllnessState
import com.example.game.core.ContainerOpResult
import com.example.game.core.GlassesCondition
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.MentalThresholdState
import com.example.game.core.MoraleCategory
import com.example.game.core.MoraleThreshold
import com.example.game.core.NestedContainerStore
import com.example.game.core.PocketCategory
import com.example.game.core.PocketRule
import com.example.game.core.StimSubstance
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class Update01Tier2SystemsTest {

    @Test
    fun nestedContainers_supportRecursiveNestingCycleProtectionAndDepthCap() {
        val store = NestedContainerStore()
        val box = store.createContainer(ItemId.CARDBOARD_BOX)!!
        val duffel = store.createContainer(ItemId.DUFFEL_BAG)!!
        val pouch = store.createContainer(ItemId.MED_POUCH)!!
        val tact = store.createContainer(ItemId.TACTICAL_POUCH)!!

        // 4-level nesting chain: box -> duffel -> tact -> pouch
        assertTrue(store.insertItem(box.containerId, ItemId.DUFFEL_BAG, 1, childContainerId = duffel.containerId) is ContainerOpResult.Success)
        assertTrue(store.insertItem(duffel.containerId, ItemId.TACTICAL_POUCH, 1, childContainerId = tact.containerId) is ContainerOpResult.Success)
        assertTrue(store.insertItem(tact.containerId, ItemId.MED_POUCH, 1, childContainerId = pouch.containerId) is ContainerOpResult.Success)

        assertEquals(0, store.depthOf(box.containerId))
        assertEquals(1, store.depthOf(duffel.containerId))
        assertEquals(2, store.depthOf(tact.containerId))
        assertEquals(3, store.depthOf(pouch.containerId))

        // Insert bandages into innermost pouch and confirm recursive weight roll-up
        assertTrue(store.insertItem(pouch.containerId, ItemId.BANDAGE, 4) is ContainerOpResult.Success)
        val bandageWeight = CddaWeightAndEncumbrance.specFor(ItemId.BANDAGE).weightGrams * 4
        assertTrue(store.contentsWeightGrams(box.containerId) > bandageWeight)
        assertEquals(4, store.countItemRecursive(ItemId.BANDAGE))

        // Cycle prevention: box cannot go inside itself or inside pouch
        assertTrue(store.wouldCycle(box.containerId, box.containerId))
        assertTrue(store.wouldCycle(box.containerId, pouch.containerId))
        val cycleRes = store.insertItem(pouch.containerId, ItemId.CARDBOARD_BOX, 1, childContainerId = box.containerId)
        assertTrue(cycleRes is ContainerOpResult.Rejected)

        // Rigid ammo can vs flexible pouch exterior volume
        val ammoCan = store.createContainer(ItemId.AMMO_CAN)!!
        val emptyRigidVol = store.exteriorVolumeMl(ammoCan.containerId)
        val emptyFlexVol = store.exteriorVolumeMl(duffel.containerId)
        val ammoSpec = NestedContainerStore.specFor(ItemId.AMMO_CAN)!!
        assertTrue("Rigid ammo can occupies full shell", emptyRigidVol >= ammoSpec.innerVolumeMl)
        assertTrue("Empty flexible duffel compresses smaller than full ammo can", emptyFlexVol < emptyRigidVol)

        // Enforce MAX_NEST_DEPTH = 8
        var parentId = pouch.containerId
        var depthRejected = false
        for (i in 0 until 10) {
            val child = store.createContainer(ItemId.MED_POUCH) ?: break
            val res = store.insertItem(parentId, ItemId.MED_POUCH, 1, childContainerId = child.containerId)
            if (res is ContainerOpResult.Rejected) {
                depthRejected = true
                break
            }
            parentId = child.containerId
        }
        assertTrue("Nesting beyond MAX_NEST_DEPTH must be rejected", depthRejected)

        // Round-trip encode/decode preserves nested structure & contents
        val encoded = store.encode()
        val restored = NestedContainerStore()
        restored.decode(encoded)
        assertEquals(4, restored.countItemRecursive(ItemId.BANDAGE))
        assertTrue(restored.contentsWeightGrams(box.containerId) > bandageWeight)
    }

    @Test
    fun nestedContainers_pocketAutoInsertRulesUnloadAndWeightIntegration() {
        val store = NestedContainerStore()
        val med = store.createContainer(ItemId.MED_POUCH)!!
        val gen = store.createContainer(ItemId.DUFFEL_BAG)!!
        store.updateRule(med.containerId, PocketRule(autoInsert = true, allowedCategory = PocketCategory.MEDS, priority = 9))
        store.updateRule(gen.containerId, PocketRule(autoInsert = true, allowedCategory = PocketCategory.ALL, priority = 3))

        assertEquals(med.containerId, store.findAutoInsertTarget(ItemId.BANDAGE, 1))
        assertEquals(gen.containerId, store.findAutoInsertTarget(ItemId.WOOD_PLANK, 1))

        assertTrue(store.insertItem(med.containerId, ItemId.BANDAGE, 2) is ContainerOpResult.Success)
        val nested = store.createContainer(ItemId.TACTICAL_POUCH)!!
        assertTrue(store.insertItem(med.containerId, ItemId.TACTICAL_POUCH, 1, childContainerId = nested.containerId) is ContainerOpResult.Success)

        val unloaded = store.unloadAll(med.containerId, includeNested = false)
        assertEquals(1, unloaded.size)
        assertEquals(ItemId.BANDAGE, unloaded[0].itemId)
        assertEquals(0, store.countItemRecursive(ItemId.BANDAGE))

        // Verify extraCarriedWeightGrams bumps encumbrance weight
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(itemId = ItemId.DUFFEL_BAG, count = 1)
        val baseEnc = CddaWeightAndEncumbrance.computeState(slots, extraCarriedWeightGrams = 0)
        val loadedEnc = CddaWeightAndEncumbrance.computeState(slots, extraCarriedWeightGrams = 4500)
        assertEquals(baseEnc.carriedWeightGrams + 4500, loadedEnc.carriedWeightGrams)
    }

    @Test
    fun zoneManager_paintsClampsSortsAndAutoPickupFilters() {
        val mgr = BaseZoneManager()
        val foodZone = mgr.paintZone(BaseZoneKind.FOOD, x1 = 0, z1 = 0, x2 = 40, z2 = 40, y = 4)
        assertEquals(BaseZoneManager.MAX_ZONE_SPAN, foodZone.width)
        assertEquals(BaseZoneManager.MAX_ZONE_SPAN, foodZone.depth)
        val medsZone = mgr.paintZone(BaseZoneKind.MEDS, x1 = 20, z1 = 0, x2 = 22, z2 = 2, y = 4)
        assertEquals(medsZone.id, mgr.zoneAt(21, 1)?.id)

        assertEquals(BaseZoneKind.MEDS, BaseZoneManager.classifyItem(ItemId.RESCUE_INHALER))
        assertEquals(BaseZoneKind.TRASH, BaseZoneManager.classifyItem(ItemId.EMPTY_CAN))
        assertEquals(BaseZoneKind.FUEL, BaseZoneManager.classifyItem(ItemId.CHARCOAL_FUEL))

        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.APPLE, 5)          // hotbar — excluded
        slots[9] = InventorySlot(ItemId.APPLE, 3)          // pack -> FOOD zone
        slots[10] = InventorySlot(ItemId.BANDAGE, 2)       // pack -> MEDS zone
        slots[11] = InventorySlot(ItemId.EMPTY_CAN, 1)     // pack -> no TRASH zone
        slots[37] = InventorySlot(ItemId.APPLE, 1)         // worn — excluded

        val plan = mgr.planSortFromInventory(slots)
        assertEquals(2, plan.size)
        assertEquals(setOf(9, 10), plan.map { it.sourceSlotIndex }.toSet())

        val ap = AutoPickupSettings(
            enabled = true,
            enabledCategories = setOf(BaseZoneKind.MEDS),
            whitelistItemIds = setOf(ItemId.EMPTY_CAN),
            blacklistItemIds = setOf(ItemId.BANDAGE),
        )
        assertTrue(ap.shouldPickup(ItemId.RESCUE_INHALER))
        assertFalse(ap.shouldPickup(ItemId.BANDAGE))
        assertTrue(ap.shouldPickup(ItemId.EMPTY_CAN))
        assertFalse(ap.shouldPickup(ItemId.APPLE))

        val decodedAp = AutoPickupSettings.decode(ap.encode())
        assertEquals(ap, decodedAp)

        val restored = BaseZoneManager()
        restored.decode(mgr.encode())
        assertEquals(2, restored.allZones().size)
        assertEquals(BaseZoneKind.MEDS, restored.zoneAt(21, 1)?.kind)
    }

    @Test
    fun asthmaAndGlasses_enforceStrictSuffocationBlurAndStrapProtection() {
        val gear = AsthmaAndGlassesState()
        var totalDmg = 0f
        repeat(35) {
            totalDmg += gear.tickAsthma(dtSeconds = 1f, isAsthmatic = true, isSprinting = false, inSmokeOrDust = true, isSwimming = false)
        }
        assertTrue("Smoke exposure should drive severe asthma attack", gear.asthmaAttackSeverity >= 75f)
        assertTrue("Strict CDDA asthma attack should deal suffocation damage", totalDmg > 0f)

        assertTrue(gear.useRescueInhaler())
        val afterInhalerDmg = gear.tickAsthma(dtSeconds = 2f, isAsthmatic = true, isSprinting = true, inSmokeOrDust = true, isSwimming = false)
        assertEquals(0f, afterInhalerDmg, 0.001f)
        assertTrue(gear.inhalerReliefSeconds > 0f)

        // Near-sighted penalty & strap durability
        assertTrue(gear.visionBlurAlpha(isNearSighted = true) > 0.5f)
        assertTrue(gear.accuracyPenaltyDeg(isNearSighted = true) > 5f)
        gear.equipGlasses(ItemId.EYEGLASSES)
        assertEquals(0f, gear.visionBlurAlpha(isNearSighted = true), 0.001f)
        assertEquals(0f, gear.accuracyPenaltyDeg(isNearSighted = true), 0.001f)

        // Unstrapped vs strapped crack probability check over deterministic rolls
        var unstrappedCracks = 0
        repeat(100) { seed ->
            val g = AsthmaAndGlassesState().apply { equipGlasses(ItemId.EYEGLASSES); glassesStrapped = false }
            if (g.rollHeadHitRisk(14f, Random(seed)) != null) unstrappedCracks++
        }
        var strappedCracks = 0
        repeat(100) { seed ->
            val g = AsthmaAndGlassesState().apply { equipGlasses(ItemId.EYEGLASSES); glassesStrapped = true }
            if (g.rollHeadHitRisk(14f, Random(seed)) != null) strappedCracks++
        }
        assertTrue("Strapped glasses should crack far less often ($strappedCracks vs $unstrappedCracks)", strappedCracks < unstrappedCracks)

        val encoded = gear.encode()
        val restored = AsthmaAndGlassesState()
        restored.decode(encoded)
        assertEquals(gear.glassesEquipped, restored.glassesEquipped)
        assertEquals(gear.glassesCondition, restored.glassesCondition)
        assertEquals(gear.inhalerReliefSeconds, restored.inhalerReliefSeconds, 0.2f)
    }

    @Test
    fun commonIllness_hidesNameUntilDiagnosedAndRequiresTargetedCure() {
        val state = CommonIllnessState()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        state.contract(CommonIllness.INFLUENZA)

        val undiagHud = state.hudSnapshot(slots)
        assertFalse(undiagHud.diagnosed)
        assertEquals("Undiagnosed Illness", undiagHud.displayTitle)
        assertTrue(undiagHud.symptomLabels.isNotEmpty())

        // High skill + thermometer + medical book should diagnose cleanly
        val (ok, msg) = state.diagnose(healthCareLevel = 5, hasThermometer = true, hasMedBook = true, rng = Random(1))
        assertTrue(ok)
        assertTrue(msg.contains("Influenza"))
        assertEquals("Influenza", state.hudSnapshot(slots).displayTitle)

        // Wrong med gives mild relief only; targeted med cures Influenza
        val wrongMsg = state.treatWith(ItemId.COUGH_SYRUP)
        assertNotNull(wrongMsg)
        assertNotNull(state.activeIllness)

        val rightMsg = state.treatWith(ItemId.COLD_FLU_MEDS)
        assertNotNull(rightMsg)
        assertNull(state.activeIllness)

        // Codec round-trip
        state.contract(CommonIllness.SINUS_FEVER)
        state.diagnosed = true
        val restored = CommonIllnessState()
        restored.decode(state.encode())
        assertEquals(CommonIllness.SINUS_FEVER, restored.activeIllness)
        assertTrue(restored.diagnosed)
    }

    @Test
    fun stimulants_trackSevenClassicProfilesAndDecodeLegacyStimV1() {
        val stim = CddaStimulantState()
        stim.applyDose(StimSubstance.ALCOHOL, rawPotency = 45f, toleranceGain = 10f, dependenceGain = 12f)
        stim.applyDose(StimSubstance.NICOTINE, rawPotency = 35f, toleranceGain = 8f, dependenceGain = 14f)
        stim.applyDose(StimSubstance.OPIOID, rawPotency = 60f, toleranceGain = 14f, dependenceGain = 22f)
        stim.applyDose(StimSubstance.OPIOID, rawPotency = 20f, toleranceGain = 6f, dependenceGain = 12f)
        stim.applyDose(StimSubstance.AMPHETAMINE, rawPotency = 55f, toleranceGain = 12f, dependenceGain = 18f)

        assertTrue(stim.profile(StimSubstance.ALCOHOL).active > 0f)
        assertTrue(stim.profile(StimSubstance.NICOTINE).dependence > 0f)
        assertTrue(stim.profile(StimSubstance.OPIOID).dependence > stim.profile(StimSubstance.ALCOHOL).dependence)
        assertEquals(0f, stim.profile(StimSubstance.CAFFEINE).active, 0.001f)

        // Independent tick decays doses into crash & withdrawal without mutating unrelated caffeine
        repeat(420) { stim.tick(1f) }
        assertTrue(stim.profile(StimSubstance.OPIOID).withdrawalSeverity > 0f || stim.profile(StimSubstance.OPIOID).crashSeconds > 0f)

        val encodedV2 = stim.encode()
        assertTrue(encodedV2.startsWith("stim_v2|"))
        val restored = CddaStimulantState()
        restored.decode(encodedV2)
        assertEquals(stim.profile(StimSubstance.OPIOID).tolerance, restored.profile(StimSubstance.OPIOID).tolerance, 0.2f)
        assertEquals(stim.profile(StimSubstance.NICOTINE).dependence, restored.profile(StimSubstance.NICOTINE).dependence, 0.2f)

        // Legacy stim_v1 compatibility
        val legacy = CddaStimulantState()
        legacy.decode("stim_v1|500|300|200|150|100|50|400|120|250")
        assertEquals(50f, legacy.caffeineActive, 0.2f)
        assertEquals(30f, legacy.painkillerActive, 0.2f)
        assertEquals(20f, legacy.adrenalineActive, 0.2f)
    }

    @Test
    fun mentalThresholds_enforceStrictRefusalGuiltAndHallucinationFlags() {
        val surv = CddaSurvivalState()
        val mental = MentalThresholdState()
        surv.recordMoraleEvent("trauma", "Severe Grief", -40, 120f, MoraleCategory.PAIN)
        mental.recordGuilt(90f)
        mental.tick(2f, surv, withdrawalSeverity = 60f)

        assertEquals(MoraleThreshold.BROKEN, mental.threshold)
        assertTrue(mental.blocksCraftAndRead)
        assertTrue(surv.blocksCraftAndRead)
        assertTrue(mental.hallucinationIntensity > 0f)

        val phantom = ZombieEntityState(
            id = -1001,
            variant = ZombieVariant.SHAMBLER,
            x = 0f,
            y = 4f,
            z = 6f,
            yaw = 0f,
            hp = 1f,
            aiState = ZombieAiState.CHASING,
            isHallucination = true,
        )
        assertTrue(phantom.isHallucination)

        val restored = MentalThresholdState()
        restored.decode(mental.encode())
        assertEquals(mental.lastMoraleTotal, restored.lastMoraleTotal)
        assertEquals(mental.guiltSeconds, restored.guiltSeconds, 0.2f)
    }

    @Test
    fun codecs_preserveLegacyCompatibilityAndRoundTripTier2Blobs() {
        // CddaCharacterRuntimeCodec legacy 12-line decode succeeds with empty Tier 2 defaults
        val legacy12 = listOf("crun_v1", "1.0", "4.0", "2.0", "0.0", "-8.0", "0", "0", "1", "", "", "").joinToString("\n")
        val decLegacy = CddaCharacterRuntimeCodec.decode(legacy12)
        assertNotNull(decLegacy)
        assertEquals("", decLegacy!!.containersBlob)
        assertEquals("", decLegacy.illnessBlob)

        // Full round-trip including all Tier 2 runtime lines
        val full = CddaCharacterRuntimeState(
            playerX = 3f,
            playerY = 5f,
            playerZ = -2f,
            containersBlob = "cont_v1|2||",
            autoPickupBlob = AutoPickupSettings(enabled = true).encode(),
            illnessBlob = "illn_v1|cold|1|400|3000",
            mentalBlob = "mind_v1|100|200|-35",
            traitGearBlob = "tgear_v1|100|0|1|I|1|651",
        )
        val decFull = CddaCharacterRuntimeCodec.decode(CddaCharacterRuntimeCodec.encode(full))!!
        assertEquals(full.containersBlob, decFull.containersBlob)
        assertEquals(full.autoPickupBlob, decFull.autoPickupBlob)
        assertEquals(full.illnessBlob, decFull.illnessBlob)
        assertEquals(full.mentalBlob, decFull.mentalBlob)
        assertEquals(full.traitGearBlob, decFull.traitGearBlob)

        // CddaLockSystem.mergeSaveBlob carries all 6 Tier 2 tags
        val merged = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "",
            unlocked = emptySet(),
            containersBlob = full.containersBlob,
            zonesBlob = "zone_v1|2|1,F,0,0,2,2,4",
            autoPickupBlob = full.autoPickupBlob,
            illnessBlob = full.illnessBlob,
            mentalBlob = full.mentalBlob,
            traitGearBlob = full.traitGearBlob,
        )
        assertEquals(full.containersBlob, CddaLockSystem.extractMetaSection(merged, "CONT"))
        assertEquals("zone_v1|2|1,F,0,0,2,2,4", CddaLockSystem.extractMetaSection(merged, "ZONE"))
        assertEquals(full.autoPickupBlob, CddaLockSystem.extractMetaSection(merged, "APKP"))
        assertEquals(full.illnessBlob, CddaLockSystem.extractMetaSection(merged, "ILLN"))
        assertEquals(full.mentalBlob, CddaLockSystem.extractMetaSection(merged, "MIND"))
        assertEquals(full.traitGearBlob, CddaLockSystem.extractMetaSection(merged, "TGR"))
    }
}
