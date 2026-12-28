package com.example

import com.example.game.core.AmmoVariant
import com.example.game.core.BlockId
import com.example.game.core.CddaAcousticAndSensory
import com.example.game.core.CddaFirearmMods
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaMetabolismState
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaSleepQualityEvaluator
import com.example.game.core.CddaSurvivalState
import com.example.game.core.ContainerCoord
import com.example.game.core.ContentScope
import com.example.game.core.FirearmFireMode
import com.example.game.core.FirearmModId
import com.example.game.core.FloorBrassManager
import com.example.game.core.FreshnessTier
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.SleepQualityTier
import com.example.game.core.TerminalActionKind
import com.example.game.core.VoxelLightProps
import com.example.game.core.WorldGrid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaSensoryBallisticsSleepTerminalTest {

    @Test
    fun wallAttenuationReducesNoiseByMaterialDensity() {
        val world = WorldGrid()
        val clearDb = CddaAcousticAndSensory.attenuatedNoiseDb(world, 5f, 10f, 5f, 12f, 10f, 5f, 80f)
        assertEquals(80f, clearDb, 0.01f)

        world.setBlock(8, 10, 5, BlockId.CONCRETE_BRICK)
        val concreteDb = CddaAcousticAndSensory.attenuatedNoiseDb(world, 5f, 10f, 5f, 12f, 10f, 5f, 80f)
        assertTrue("Expected concrete wall to dampen sound significantly, got $concreteDb", concreteDb < 68f)

        world.setBlock(8, 10, 5, BlockId.REINFORCED_FRAME)
        val bunkerDb = CddaAcousticAndSensory.attenuatedNoiseDb(world, 5f, 10f, 5f, 12f, 10f, 5f, 80f)
        assertTrue("Expected bunker frame to dampen more than concrete", bunkerDb < concreteDb)

        world.setBlock(8, 10, 5, BlockId.CRACKED_GLASS)
        val glassDb = CddaAcousticAndSensory.attenuatedNoiseDb(world, 5f, 10f, 5f, 12f, 10f, 5f, 80f)
        assertTrue("Expected glass to dampen less than concrete", glassDb > concreteDb)
    }

    @Test
    fun scentMaskingAcceleratesWithRainFireAndSmoke() {
        val calm = CddaAcousticAndSensory.scentDecayMultiplier(0f, nearFire = false, smokeDensity = 0f)
        val rainy = CddaAcousticAndSensory.scentDecayMultiplier(0.9f, nearFire = false, smokeDensity = 0f)
        val smokyFire = CddaAcousticAndSensory.scentDecayMultiplier(0f, nearFire = true, smokeDensity = 0.8f)
        val maxStorm = CddaAcousticAndSensory.scentDecayMultiplier(1f, nearFire = true, smokeDensity = 1f)

        assertEquals(1.0f, calm, 0.01f)
        assertTrue(rainy > 2.5f)
        assertTrue(smokyFire > 2.8f)
        assertEquals(5.0f, maxStorm, 0.01f)
    }

    @Test
    fun tinnitusTriggersOnLoudShotsAndEarplugsPreventIt() {
        assertEquals(0f, CddaAcousticAndSensory.tinnitusDurationForDb(65f, indoors = true, earplugsActive = false), 0.01f)
        val indoorShot = CddaAcousticAndSensory.tinnitusDurationForDb(84f, indoors = true, earplugsActive = false)
        assertTrue("Expected indoor shot >= 78dB to trigger tinnitus", indoorShot >= 4.0f)

        val outdoorShot = CddaAcousticAndSensory.tinnitusDurationForDb(84f, indoors = false, earplugsActive = false)
        assertEquals("84dB outdoors is below 86dB threshold", 0f, outdoorShot, 0.01f)

        val protectedShot = CddaAcousticAndSensory.tinnitusDurationForDb(108f, indoors = true, earplugsActive = true)
        assertEquals("Earplugs must prevent tinnitus trauma", 0f, protectedShot, 0.01f)
    }

    @Test
    fun firearmEnchantBitsCoexistAcrossFoulingJamModsFireModeAndAmmoVariant() {
        var slot = InventorySlot(ItemId.SMG, 1, durability = 20)
        slot = CddaFirearmMods.attach(slot, FirearmModId.BRASS_CATCHER).first
        slot = CddaFirearmMods.attach(slot, FirearmModId.SUPPRESSOR).first
        slot = CddaFirearmSystem.withFireMode(slot, FirearmFireMode.AUTO)
        slot = CddaFirearmSystem.withAmmoVariant(slot, AmmoVariant.AP)
        slot = slot.copy(enchant = CddaFirearmSystem.packState(fouling = 42, jammed = true, existingEnchant = slot.enchant))

        assertEquals(42, CddaFirearmSystem.foulingOf(slot))
        assertTrue(CddaFirearmSystem.isJammed(slot))
        assertTrue(CddaFirearmMods.hasMod(slot, FirearmModId.BRASS_CATCHER))
        assertTrue(CddaFirearmMods.hasMod(slot, FirearmModId.SUPPRESSOR))
        assertEquals(FirearmFireMode.AUTO, CddaFirearmSystem.fireModeOf(slot))
        assertEquals(AmmoVariant.AP, CddaFirearmSystem.ammoVariantOf(slot))

        // Clearing jam preserves fire mode, ammo variant, and mods
        val cleared = CddaFirearmSystem.clearJam(slot)
        assertFalse(CddaFirearmSystem.isJammed(cleared))
        assertEquals(FirearmFireMode.AUTO, CddaFirearmSystem.fireModeOf(cleared))
        assertEquals(AmmoVariant.AP, CddaFirearmSystem.ammoVariantOf(cleared))
        assertTrue(CddaFirearmMods.hasMod(cleared, FirearmModId.BRASS_CATCHER))
    }

    @Test
    fun apAndHollowPointBallisticDamageAndShotgunSlugs() {
        val base = 20f
        val stdVsHulk = CddaFirearmSystem.applyBallisticDamage(base, AmmoVariant.STANDARD, 0.55f)
        val apVsHulk = CddaFirearmSystem.applyBallisticDamage(base, AmmoVariant.AP, 0.55f)
        val hpVsHulk = CddaFirearmSystem.applyBallisticDamage(base, AmmoVariant.HOLLOW_POINT, 0.55f)
        assertTrue("AP should outperform Standard against armored Hulk", apVsHulk > stdVsHulk)
        assertTrue("Hollow-Point should underperform Standard against armor", hpVsHulk < stdVsHulk)

        val stdVsSoft = CddaFirearmSystem.applyBallisticDamage(base, AmmoVariant.STANDARD, 0f)
        val hpVsSoft = CddaFirearmSystem.applyBallisticDamage(base, AmmoVariant.HOLLOW_POINT, 0f)
        val apVsSoft = CddaFirearmSystem.applyBallisticDamage(base, AmmoVariant.AP, 0f)
        assertTrue("HP should outperform Standard against unarmored target", hpVsSoft > stdVsSoft)
        assertTrue("AP should slightly underperform Standard against unarmored target", apVsSoft < stdVsSoft)

        assertEquals(ItemId.SHOTGUN_SLUGS_AP, CddaFirearmSystem.ammoItemFor(ItemId.SHOTGUN, AmmoVariant.AP))
        assertEquals(ItemId.AMMO_9MM_HP, CddaFirearmSystem.ammoItemFor(ItemId.PISTOL, AmmoVariant.HOLLOW_POINT))
        assertEquals(ItemId.RIFLE_ROUNDS_AP, CddaFirearmSystem.ammoItemFor(ItemId.RIFLE, AmmoVariant.AP))
    }

    @Test
    fun shotgunHullsPersistAndGatherAlongsideBrass() {
        val mgr = FloorBrassManager()
        mgr.ejectBrass(4, 10, 4, 3)
        mgr.ejectShotgunHull(4, 10, 4, 2)
        val serialized = mgr.serialize()

        val restored = FloorBrassManager()
        restored.deserialize(serialized)
        val counts = restored.countCasingsWithin(4.5f, 10f, 4.5f, maxDist = 2.0f)
        assertEquals(3, counts.brass)
        assertEquals(2, counts.hulls)
        assertEquals(5, counts.total)

        val gathered = restored.gatherCasingsWithin(4.5f, 10f, 4.5f, maxDist = 2.0f, maxTake = 4)
        assertEquals(3, gathered.brass)
        assertEquals(1, gathered.hulls)
        assertEquals(1, restored.totalWithin(4.5f, 10f, 4.5f, maxDist = 2.0f))
    }

    @Test
    fun sleepQualityScoresEnvironmentAndEarplugsBufferNoise() {
        val restful = CddaSleepQualityEvaluator.evaluate(
            onCot = true,
            sheltered = true,
            nearHeatSource = true,
            ambientTempC = 10f,
            lightLevel = 0.08f,
            nearbyNoiseDb = 0f,
            earplugsActive = false,
        )
        assertEquals(SleepQualityTier.RESTFUL, restful.tier)
        assertFalse(restful.interruptedByNoise)

        val loudBare = CddaSleepQualityEvaluator.evaluate(
            onCot = false,
            sheltered = false,
            nearHeatSource = false,
            ambientTempC = 2f,
            lightLevel = 0.85f,
            nearbyNoiseDb = 62f,
            earplugsActive = false,
        )
        assertEquals(SleepQualityTier.POOR, loudBare.tier)
        assertTrue(loudBare.interruptedByNoise)

        val loudPlugged = CddaSleepQualityEvaluator.evaluate(
            onCot = false,
            sheltered = false,
            nearHeatSource = false,
            ambientTempC = 2f,
            lightLevel = 0.85f,
            nearbyNoiseDb = 62f,
            earplugsActive = true,
        )
        assertTrue(loudPlugged.earplugsBuffered)
        assertFalse("Earplugs should prevent moderate noise wake-up", loudPlugged.interruptedByNoise)
        assertTrue(loudPlugged.score > loudBare.score)
    }

    @Test
    fun foodPoisoningAndParasitesContaminateTickCureAndSerialize() {
        val meta = CddaMetabolismState()
        val survival = CddaSurvivalState()
        meta.triggerFoodPoisoning(180f)
        meta.triggerParasites(24f)
        assertTrue(meta.hasFoodPoisoning)
        assertTrue(meta.hasParasites)

        val raw = meta.serialize()
        val restored = CddaMetabolismState()
        restored.deserialize(raw)
        assertTrue(restored.hasFoodPoisoning)
        assertTrue(restored.hasParasites)
        assertEquals(24f, restored.parasiteSeverity, 0.2f)

        val thirstBefore = survival.thirst
        restored.tick(10f)
        restored.tickAilmentsOnSurvival(10f, survival)
        assertTrue("Food poisoning should drain thirst", survival.thirst < thirstBefore)
        assertTrue(restored.cureFoodPoisoning())
        assertFalse(restored.hasFoodPoisoning)
        assertTrue(restored.cureParasites())
        assertFalse(restored.hasParasites)

        // Ensure raw/rotten evaluation can trigger ailments cleanly
        val testMeta = CddaMetabolismState()
        val (p, par) = testMeta.evaluateContamination(ItemId.RAW_BEEF, FreshnessTier.ROTTEN, Random(1), 2.0f)
        assertTrue(p || par)
    }

    @Test
    fun survivalTinnitusAndEarplugsSerializeRoundTrip() {
        val s = CddaSurvivalState()
        s.tinnitusSeconds = 11.5f
        s.earplugsActive = true
        val raw = s.serialize()

        val restored = CddaSurvivalState()
        restored.deserialize(raw)
        assertEquals(11.5f, restored.tinnitusSeconds, 0.6f)
        assertTrue(restored.earplugsActive)

        val hud = restored.toHudState(canSleepSafely = true, sleepBlockedReason = "")
        assertTrue(hud.earplugsActive)
        assertTrue(hud.tinnitusSeconds > 0)
        assertTrue(hud.primaryAlertLabel.startsWith("TINNITUS"))

        restored.tick(
            dt = 15f,
            isMoving = false,
            isRunningOrSprinting = false,
            isOverburdened = false,
            nearCampfire = false,
        )
        assertEquals(0f, restored.tinnitusSeconds, 0.01f)
    }

    @Test
    fun terminalAutomationBitsAndDarkenedLightsEmission() {
        assertEquals(16, TerminalActionKind.TOGGLE_LIGHTS.bit)
        assertEquals(32, TerminalActionKind.LOCKDOWN_DOORS.bit)
        assertEquals(64, TerminalActionKind.SHUTDOWN_ALARMS.bit)

        assertEquals(15, VoxelLightProps.emissionFor(BlockId.LAB_FLUORESCENT, darkened = false))
        assertEquals(0, VoxelLightProps.emissionFor(BlockId.LAB_FLUORESCENT, darkened = true))
        assertEquals(0, VoxelLightProps.emissionFor(BlockId.EMERGENCY_LIGHT_RED, darkened = true))

        val blob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "",
            unlocked = emptySet(),
            darkenedLightsBlob = "1:2:3,4:5:6",
            lockedDownDoorsBlob = "7:8:9",
            silencedAlarmsBlob = "10:11:12",
        )
        assertEquals("1:2:3,4:5:6", CddaLockSystem.extractMetaSection(blob, "DLT"))
        assertEquals("7:8:9", CddaLockSystem.extractMetaSection(blob, "LKD"))
        assertEquals("10:11:12", CddaLockSystem.extractMetaSection(blob, "SAL"))
    }

    @Test
    fun newItemsAndRecipesAreRegisteredInCddaScope() {
        val newIds = listOf(
            ItemId.EARPLUGS,
            ItemId.AMMO_9MM_AP,
            ItemId.AMMO_9MM_HP,
            ItemId.RIFLE_ROUNDS_AP,
            ItemId.RIFLE_ROUNDS_HP,
            ItemId.SHOTGUN_SLUGS_AP,
            ItemId.SHOTGUN_HULL,
            ItemId.CHARCOAL_TABS,
            ItemId.ANTIPARASITIC_MEDS,
        )
        for (id in newIds) {
            val def = ItemRegistry.get(id)
            assertTrue("Missing ItemDef for $id", def != null)
            assertEquals("Expected CDDA scope for $id", ContentScope.CDDA, def!!.scope)
        }
        val recipeIds = CddaRecipeCatalog.allRecipes.map { it.id }.toSet()
        for (rid in listOf(
            "cdda_earplugs",
            "cdda_reload_9mm_ap",
            "cdda_reload_9mm_hp",
            "cdda_reload_rifle_ap",
            "cdda_reload_rifle_hp",
            "cdda_reload_shotgun_shells",
            "cdda_reload_shotgun_slugs_ap",
            "cdda_charcoal_tabs",
            "cdda_antiparasitic_meds",
        )) {
            assertTrue("Missing recipe $rid", rid in recipeIds)
        }
    }
}
