package com.example

import com.example.game.core.AmbientLightTier
import com.example.game.core.BlockId
import com.example.game.core.CddaAgricultureManager
import com.example.game.core.CddaAmbientLight
import com.example.game.core.CddaFirearmMods
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaPowerGridManager
import com.example.game.core.CddaSeason
import com.example.game.core.CropPlotState
import com.example.game.core.CropSeasonFit
import com.example.game.core.FirearmModId
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LightTaskKind
import com.example.game.core.ModToolRequirement
import com.example.game.core.PowerControlModes
import com.example.game.core.PowerNodeKind
import com.example.game.core.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaLightAgriModsGridTest {

    @Test
    fun ambientLight_blocksComplexInDark_andSlowsBasic() {
        val dark = CddaAmbientLight.evaluate(
            skyLightRaw = 0,
            blockLightRaw = 0,
            dayTime = 0.0f, // night
            weatherSkyDarken = WeatherKind.CLEAR.skyDarken,
            heldItemId = 0,
            heldWeaponHasLightMod = false,
            hasActiveFlareNear = false,
            bionicFlashlightActive = false,
            bionicNightVisionActive = false,
        )
        assertEquals(AmbientLightTier.DARK, dark.tier)
        assertTrue(dark.blocksComplexTasks)
        assertTrue(dark.durationMultiplier(LightTaskKind.BASIC) > 1.5f)

        val dim = CddaAmbientLight.evaluate(
            skyLightRaw = 0,
            blockLightRaw = 6,
            dayTime = 0.0f,
            weatherSkyDarken = WeatherKind.CLEAR.skyDarken,
            heldItemId = 0,
            heldWeaponHasLightMod = false,
            hasActiveFlareNear = false,
            bionicFlashlightActive = false,
            bionicNightVisionActive = false,
        )
        assertEquals(AmbientLightTier.DIM, dim.tier)
        assertFalse(dim.blocksComplexTasks)
        assertTrue(dim.durationMultiplier(LightTaskKind.BASIC) > 1.0f)

        val brightWeaponLight = CddaAmbientLight.evaluate(
            skyLightRaw = 0,
            blockLightRaw = 0,
            dayTime = 0.0f,
            weatherSkyDarken = WeatherKind.THUNDERSTORM.skyDarken,
            heldItemId = ItemId.PISTOL,
            heldWeaponHasLightMod = true,
            hasActiveFlareNear = false,
            bionicFlashlightActive = false,
            bionicNightVisionActive = false,
        )
        assertEquals(AmbientLightTier.BRIGHT, brightWeaponLight.tier)
        assertEquals(1.0f, brightWeaponLight.durationMultiplier(LightTaskKind.COMPLEX), 0.001f)
    }

    @Test
    fun agriculture_seasonFit_moisture_frost_andSerialization() {
        assertEquals(CropSeasonFit.OPTIMAL, CddaAgricultureManager.seasonFit(CddaAgricultureManager.WHEAT_SPEC, CddaSeason.SPRING))
        assertEquals(CropSeasonFit.MARGINAL, CddaAgricultureManager.seasonFit(CddaAgricultureManager.WHEAT_SPEC, CddaSeason.SUMMER))
        assertEquals(CropSeasonFit.OFF_SEASON, CddaAgricultureManager.seasonFit(CddaAgricultureManager.WHEAT_SPEC, CddaSeason.WINTER))
        assertEquals(CropSeasonFit.OPTIMAL, CddaAgricultureManager.seasonFit(CddaAgricultureManager.MELON_SPEC, CddaSeason.SUMMER))
        assertEquals(CropSeasonFit.OFF_SEASON, CddaAgricultureManager.seasonFit(CddaAgricultureManager.MELON_SPEC, CddaSeason.AUTUMN))

        // Heatwave drains moisture faster
        val normalPlot = CropPlotState(moisture = 80f)
        val heatPlot = CropPlotState(moisture = 80f)
        CddaAgricultureManager.stepPlot(
            normalPlot, CddaAgricultureManager.MELON_SPEC, dt = 10f,
            ambientTempC = 22f, isRaining = false, nearWater = false,
            isSheltered = false, nearHeatSource = false, isHeatwave = false,
        )
        CddaAgricultureManager.stepPlot(
            heatPlot, CddaAgricultureManager.MELON_SPEC, dt = 10f,
            ambientTempC = 34f, isRaining = false, nearWater = false,
            isSheltered = false, nearHeatSource = false, isHeatwave = true,
        )
        assertTrue(heatPlot.moisture < normalPlot.moisture)

        // Rain refills unsheltered plot
        val rainPlot = CropPlotState(moisture = 20f)
        CddaAgricultureManager.stepPlot(
            rainPlot, CddaAgricultureManager.WHEAT_SPEC, dt = 3f,
            ambientTempC = 14f, isRaining = true, nearWater = false,
            isSheltered = false, nearHeatSource = false, isHeatwave = false,
        )
        assertTrue(rainPlot.moisture > 60f)

        // Exposed freezing crop accumulates frost and eventually withers; shelter protects it
        val exposed = CropPlotState(moisture = 50f)
        val sheltered = CropPlotState(moisture = 50f)
        var withered = false
        for (i in 0 until 25) {
            if (CddaAgricultureManager.stepPlot(
                    exposed, CddaAgricultureManager.MELON_SPEC, dt = 2f,
                    ambientTempC = -6f, isRaining = false, nearWater = false,
                    isSheltered = false, nearHeatSource = false, isHeatwave = false,
                )
            ) {
                withered = true
            }
            val shelterWithered = CddaAgricultureManager.stepPlot(
                sheltered, CddaAgricultureManager.MELON_SPEC, dt = 2f,
                ambientTempC = -6f, isRaining = false, nearWater = false,
                isSheltered = true, nearHeatSource = false, isHeatwave = false,
            )
            assertFalse(shelterWithered)
        }
        assertTrue(withered)
        assertEquals(0f, sheltered.frostDamage, 0.001f)

        // ;AGRI= round-trip serialization
        val mgr = CddaAgricultureManager()
        mgr.getOrCreate(10, 64, 12).apply {
            moisture = 42f
            frostDamage = 17f
        }
        val blob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "test:1",
            unlocked = emptySet(),
            agricultureBlob = mgr.serialize(),
        )
        val restored = CddaAgricultureManager()
        restored.deserialize(CddaLockSystem.extractMetaSection(blob, "AGRI"))
        val loaded = restored.get(10, 64, 12)
        assertNotNull(loaded)
        assertEquals(42f, loaded!!.moisture, 0.5f)
        assertEquals(17f, loaded.frostDamage, 0.5f)
    }

    @Test
    fun firearmMods_attachSwapDetach_preserveUpperBits_andToolChecks() {
        val base = InventorySlot(ItemId.PISTOL, 1, durability = 10, enchant = CddaFirearmSystem.packState(25, false))
        val (withSup, disp1) = CddaFirearmMods.attach(base, FirearmModId.SUPPRESSOR)
        assertNull(disp1)
        assertTrue(CddaFirearmMods.hasMod(withSup, FirearmModId.SUPPRESSOR))
        assertEquals(25, CddaFirearmSystem.foulingOf(withSup))

        // Replacing same muzzle slot displaces suppressor
        val (withComp, disp2) = CddaFirearmMods.attach(withSup, FirearmModId.COMPENSATOR)
        assertEquals(FirearmModId.SUPPRESSOR, disp2)
        assertFalse(CddaFirearmMods.hasMod(withComp, FirearmModId.SUPPRESSOR))
        assertTrue(CddaFirearmMods.hasMod(withComp, FirearmModId.COMPENSATOR))

        // Stack extended mag + reflex sight + weapon light
        val (withMag, _) = CddaFirearmMods.attach(withComp, FirearmModId.EXTENDED_MAG)
        val (withOptic, _) = CddaFirearmMods.attach(withMag, FirearmModId.REFLEX_SIGHT)
        val (withLight, _) = CddaFirearmMods.attach(withOptic, FirearmModId.WEAPON_LIGHT)

        val stats = CddaFirearmMods.effectiveStats(withLight)
        assertTrue(stats.providesLight)
        assertTrue(stats.spreadMult < 0.65f)
        assertTrue(stats.critBonus >= 0.10f)
        assertEquals(23, CddaFirearmMods.effectiveMagCapacity(withLight)) // 15 * 1.5 rounded = 23

        // Fouling, jam, clearJam, and cleanFirearm must preserve mod bits
        val shotRes = CddaFirearmSystem.applyShotFoulingAndJamRoll(withLight, skillLevel = 0, rng = Random(1), forceJamRoll = 0f)
        assertTrue(CddaFirearmMods.hasMod(shotRes.updatedSlot, FirearmModId.EXTENDED_MAG))
        assertTrue(CddaFirearmMods.hasMod(shotRes.updatedSlot, FirearmModId.WEAPON_LIGHT))
        val cleared = CddaFirearmSystem.clearJam(shotRes.updatedSlot)
        assertTrue(CddaFirearmMods.hasMod(cleared, FirearmModId.REFLEX_SIGHT))
        val cleaned = CddaFirearmSystem.cleanFirearm(cleared)
        assertTrue(CddaFirearmMods.hasMod(cleaned, FirearmModId.COMPENSATOR))
        assertEquals(0, CddaFirearmSystem.foulingOf(cleaned))

        // Detach removes only target bit
        val afterDetach = CddaFirearmMods.detach(cleaned, FirearmModId.WEAPON_LIGHT)
        assertFalse(CddaFirearmMods.hasMod(afterDetach, FirearmModId.WEAPON_LIGHT))
        assertTrue(CddaFirearmMods.hasMod(afterDetach, FirearmModId.EXTENDED_MAG))

        // Tool checks
        val inv = Array(36) { InventorySlot() }
        assertFalse(CddaFirearmMods.hasRequiredTool(inv, ModToolRequirement.WRENCH))
        inv[0] = InventorySlot(ItemId.WRENCH, 1)
        assertTrue(CddaFirearmMods.hasRequiredTool(inv, ModToolRequirement.WRENCH))
        assertFalse(CddaFirearmMods.hasRequiredTool(inv, ModToolRequirement.SCREWDRIVER))
    }

    @Test
    fun powerGrid_masterSwitch_sensors_timer_andBackCompatSerialization() {
        val grid = CddaPowerGridManager()
        grid.placeNode(0, 64, 0, PowerNodeKind.BATTERY_BANK).chargeKj = 500f
        grid.placeNode(2, 64, 0, PowerNodeKind.POWERED_WORKLIGHT)
        val master = grid.placeNode(1, 64, 0, PowerNodeKind.MASTER_SWITCH)

        // Powered when master is ON
        assertTrue(grid.clusterSnapshotFor(2, 64, 0, dayTime = 0.0f, weatherSolarMult = 1f)!!.isPowered)

        // Master OFF cuts cluster & third rail taps
        master.enabled = false
        val cutSnap = grid.clusterSnapshotFor(2, 64, 0, dayTime = 0.0f, weatherSolarMult = 1f)!!
        assertTrue(cutSnap.masterOff)
        assertFalse(cutSnap.isPowered)
        master.enabled = true

        // Add darkness sensor (Dusk-to-Dawn)
        val dark = grid.placeNode(3, 64, 0, PowerNodeKind.DARKNESS_SENSOR)
        grid.tick(dt = 0.5f, dayTime = 0.5f, weatherSolarMult = 1f) // midday
        assertFalse(dark.sensorTriggered)
        grid.tick(dt = 0.5f, dayTime = 0.0f, weatherSolarMult = 1f) // night
        assertTrue(dark.sensorTriggered)

        // Add motion sensor and verify hold countdown
        val motion = grid.placeNode(4, 64, 0, PowerNodeKind.MOTION_SENSOR)
        motion.sensorParam = 15
        grid.tick(
            dt = 1.0f,
            dayTime = 0.0f,
            weatherSolarMult = 1f,
            motionPositions = listOf(Triple(4.5f, 64f, 0.5f)),
        )
        assertTrue(motion.sensorTriggered)
        grid.tick(dt = 16.0f, dayTime = 0.0f, weatherSolarMult = 1f, motionPositions = emptyList())
        assertFalse(motion.sensorTriggered)

        // Timer relay pulse toggles cleanly
        val timer = grid.placeNode(5, 64, 0, PowerNodeKind.TIMER_RELAY)
        timer.sensorMode = PowerControlModes.TIMER_PULSE
        timer.sensorParam = 10
        val initState = timer.sensorTriggered
        grid.tick(dt = 11.0f, dayTime = 0.0f, weatherSolarMult = 1f)
        assertTrue(timer.sensorTriggered != initState)

        // Round-trip 10-field serialization
        val encoded = grid.serialize()
        val restored = CddaPowerGridManager()
        restored.deserialize(encoded)
        assertEquals(PowerControlModes.TIMER_PULSE, restored.nodeAt(5, 64, 0)!!.sensorMode)
        assertEquals(10, restored.nodeAt(5, 64, 0)!!.sensorParam)

        // Legacy 7-field row still parses cleanly
        val legacyGrid = CddaPowerGridManager()
        legacyGrid.deserialize("10:64:10:SOLAR_PANEL:0:0:1")
        assertNotNull(legacyGrid.nodeAt(10, 64, 10))
        assertEquals(PowerNodeKind.SOLAR_PANEL, legacyGrid.nodeAt(10, 64, 10)!!.kind)
    }
}
