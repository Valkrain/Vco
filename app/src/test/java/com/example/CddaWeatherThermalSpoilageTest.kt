package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.BodyThermalTier
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.CddaSeason
import com.example.game.core.CddaSurvivalState
import com.example.game.core.ChestSlotSave
import com.example.game.core.CommandBus
import com.example.game.core.FoodSpoilageEngine
import com.example.game.core.FreshnessTier
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.MoraleCategory
import com.example.game.core.SaveSnapshot
import com.example.game.core.SkillId
import com.example.game.core.WeatherAndSeasonState
import com.example.game.core.WeatherKind
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.data.VoidCraftDatabase
import com.example.game.data.WorldBackupCodec
import com.example.game.data.WorldSaveRepository
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.floor

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CddaWeatherThermalSpoilageTest {

    private fun newCddaSim(seed: Long = 909101L): GameSimulation {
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
        sim.zombieAndStealthSystem.clearAll()
        return sim
    }

    @Test
    fun extendedDayNightCycleLasts40MinutesActiveAndSyncsRest() {
        assertEquals(1f / 2400f, CddaMovementAndTime.DAY_TIME_PER_SECOND, 1e-7f)
        assertEquals(2400f, 1f / CddaMovementAndTime.DAY_TIME_PER_SECOND, 1e-2f)

        val sim = newCddaSim()
        val startDayTime = sim.dayTime
        // Advancing 1200 active seconds should progress exactly half a day (0.50)
        sim.advanceCddaTime(1200f)
        val expectedHalf = (startDayTime + 0.5f) % 1f
        assertEquals(expectedHalf, sim.dayTime, 1e-4f)

        // Rest for 8 hours should advance dayTime by 8/24 = 1/3 day, CDDA clock by 8h (28800s), and spoilage by 800s * rate
        sim.zombieAndStealthSystem.clearAll()
        sim.weatherState.forceWeather(WeatherKind.CLEAR, CddaSeason.SPRING, dayInSeason = 1, dayTime = sim.dayTime)
        val beforeRestDay = sim.dayTime
        val beforeRestElapsed = sim.worldElapsedSeconds
        sim.slots[0] = InventorySlot(ItemId.COOKED_RATION, 1, spoilSeconds = 0f)
        sim.cddaSurvival.fatigue = 60f
        sim.commands.post(GameCommand.RestOrSleep(8f))
        sim.step(0.05f)
        val expectedRestDay = (beforeRestDay + (8f / 24f)) % 1f
        assertEquals(expectedRestDay, sim.dayTime, 0.01f)
        assertEquals(beforeRestElapsed + 28800.0, sim.worldElapsedSeconds, 5.0)
        assertTrue("8h rest should advance food spoilage cleanly (${sim.slots[0].spoilSeconds}s)", sim.slots[0].spoilSeconds > 100f)
    }

    @Test
    fun seasonalTemperatureOrderingDiurnalNightDropAndRoofShelter() {
        val weather = WeatherAndSeasonState()

        weather.forceWeather(WeatherKind.CLEAR, CddaSeason.WINTER, dayInSeason = 1, dayTime = 0.25f)
        val winterDay = weather.ambientTempC
        weather.forceWeather(WeatherKind.CLEAR, CddaSeason.SPRING, dayInSeason = 1, dayTime = 0.25f)
        val springDay = weather.ambientTempC
        weather.forceWeather(WeatherKind.CLEAR, CddaSeason.SUMMER, dayInSeason = 1, dayTime = 0.25f)
        val summerDay = weather.ambientTempC
        weather.forceWeather(WeatherKind.CLEAR, CddaSeason.SUMMER, dayInSeason = 1, dayTime = 0.78f)
        val summerNight = weather.ambientTempC

        assertTrue("Winter ($winterDay) < Spring ($springDay) < Summer ($summerDay)", winterDay < springDay && springDay < summerDay)
        assertTrue("Summer night ($summerNight) should be cooler than summer day ($summerDay)", summerNight < summerDay - 4f)

        // Check roof shelter detection in simulation
        val sim = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dy in 1..10) {
            sim.world.setBlock(px, py + dy, pz, BlockId.AIR)
        }
        assertFalse("Open sky above player should not be sheltered", sim.zombieAndStealthSystem.isPlayerSheltered())

        sim.world.setBlock(px, py + 3, pz, BlockId.OAK_PLANKS)
        assertTrue("Solid roof within 1..8 blocks should shelter player", sim.zombieAndStealthSystem.isPlayerSheltered())

        // Exposed rain soaks player; roofed shelter keeps limbs dry
        val exposedState = CddaSurvivalState()
        val shelteredState = CddaSurvivalState()
        val emptySlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val rainWeather = WeatherAndSeasonState().apply {
            forceWeather(WeatherKind.THUNDERSTORM, CddaSeason.AUTUMN, dayTime = 0.35f)
        }
        repeat(60) {
            exposedState.tickWeatherAndThermal(
                dt = 1f,
                weatherState = rainWeather,
                slots = emptySlots,
                isSheltered = false,
                isUnderground = false,
                nearHeatSource = false,
                inWater = false,
            )
            shelteredState.tickWeatherAndThermal(
                dt = 1f,
                weatherState = rainWeather,
                slots = emptySlots,
                isSheltered = true,
                isUnderground = false,
                nearHeatSource = false,
                inWater = false,
            )
        }
        val maxExposedWet = exposedState.allLimbs().maxOf { it.wetness }
        val maxShelteredWet = shelteredState.allLimbs().maxOf { it.wetness }
        assertTrue("Exposed rain must soak limbs ($maxExposedWet%)", maxExposedWet > 35f)
        assertEquals("Sheltered limbs must stay dry", 0f, maxShelteredWet, 1e-4f)
    }

    @Test
    fun hardcoreHypothermiaHeatstrokeAndCampfireDryingWork() {
        val bareSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }

        // 1. Blizzard + bare clothing drives hypothermia/frostbite, speed penalty, and limb HP loss
        val coldState = CddaSurvivalState()
        val blizzard = WeatherAndSeasonState().apply {
            forceWeather(WeatherKind.BLIZZARD, CddaSeason.WINTER, dayTime = 0.78f)
        }
        val initialTorsoHp = coldState.limb(LimbZone.TORSO).currentHp
        repeat(400) {
            coldState.tickWeatherAndThermal(
                dt = 1f,
                weatherState = blizzard,
                slots = bareSlots,
                isSheltered = false,
                isUnderground = false,
                nearHeatSource = false,
                inWater = false,
            )
        }
        assertTrue(
            "Expected HYPOTHERMIA or FROSTBITE in winter blizzard, got ${coldState.bodyThermalTier()}",
            coldState.bodyThermalTier() == BodyThermalTier.HYPOTHERMIA || coldState.bodyThermalTier() == BodyThermalTier.FROSTBITE,
        )
        assertTrue("Hardcore hypothermia must penalize movement speed", coldState.speedPenaltyPoints() > 0)
        assertTrue("Hardcore cold must damage limb HP", coldState.limb(LimbZone.TORSO).currentHp < initialTorsoHp)

        // 2. Stepping beside a campfire under shelter dries wetness and warms limbs back up
        val wetBeforeFire = coldState.allLimbs().maxOf { it.wetness }
        val tempBeforeFire = coldState.allLimbs().minOf { it.temperatureC }
        repeat(240) {
            coldState.tickWeatherAndThermal(
                dt = 1f,
                weatherState = blizzard,
                slots = bareSlots,
                isSheltered = true,
                isUnderground = false,
                nearHeatSource = true,
                inWater = false,
            )
        }
        val tempAfterFire = coldState.allLimbs().minOf { it.temperatureC }
        val wetAfterFire = coldState.allLimbs().maxOf { it.wetness }
        assertTrue("Campfire should warm limbs ($tempBeforeFire -> $tempAfterFire)", tempAfterFire > tempBeforeFire + 2.5f)
        assertTrue("Campfire should dry wet limbs ($wetBeforeFire -> $wetAfterFire)", wetAfterFire < wetBeforeFire)

        // 3. Summer heatwave in heavy unbreathable armor causes overheating / heatstroke and extra thirst/stamina load
        val hotState = CddaSurvivalState()
        val heavySlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        heavySlots[ArmorSlot.HELMET.slotIndex] = InventorySlot(ItemId.IRON_HELMET, 1)
        heavySlots[ArmorSlot.CHEST.slotIndex] = InventorySlot(ItemId.IRON_CHEST, 1)
        heavySlots[ArmorSlot.LEGS.slotIndex] = InventorySlot(ItemId.IRON_LEGS, 1)
        heavySlots[ArmorSlot.BOOTS.slotIndex] = InventorySlot(ItemId.IRON_BOOTS, 1)

        val heatwave = WeatherAndSeasonState().apply {
            forceWeather(WeatherKind.HEATWAVE, CddaSeason.SUMMER, dayTime = 0.25f)
        }
        val thirstBefore = hotState.thirst
        repeat(360) {
            hotState.tickWeatherAndThermal(
                dt = 1f,
                weatherState = heatwave,
                slots = heavySlots,
                isSheltered = false,
                isUnderground = false,
                nearHeatSource = false,
                inWater = false,
            )
        }
        assertTrue(
            "Expected OVERHEATED or HEATSTROKE in summer heatwave + heavy armor, got ${hotState.bodyThermalTier()}",
            hotState.bodyThermalTier() == BodyThermalTier.OVERHEATED || hotState.bodyThermalTier() == BodyThermalTier.HEATSTROKE,
        )
        assertTrue("Overheating should accelerate thirst drain", hotState.thirst < thirstBefore)
        assertTrue("Overheating should apply thermal stamina drain", hotState.thermalStaminaDrainPerSec > 0f)
    }

    @Test
    fun moraleLedgerDrivesFocusAndScalesCddaSkillXp() {
        val sim = newCddaSim()
        val clearWeather = WeatherAndSeasonState().apply {
            forceWeather(WeatherKind.CLEAR, CddaSeason.SPRING, dayTime = 0.25f)
        }
        val emptySlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }

        // Neutral focus = 100 -> 1.0x multiplier
        assertEquals(100, sim.cddaSurvival.focus.toInt())
        assertEquals(1.0f, sim.cddaSurvival.focusXpMultiplier(), 1e-4f)

        // Positive morale raises Focus above 100 and accelerates XP gain
        sim.cddaSurvival.recordMoraleEvent("hot_meal", "Hot Meal", 40, 300f, MoraleCategory.FOOD)
        repeat(100) {
            sim.cddaSurvival.tickWeatherAndThermal(
                dt = 1f,
                weatherState = clearWeather,
                slots = emptySlots,
                isSheltered = true,
                isUnderground = false,
                nearHeatSource = true,
                inWater = false,
            )
        }
        assertTrue("Positive morale should lift Focus (${sim.cddaSurvival.focus})", sim.cddaSurvival.focus > 125f)
        val highMult = sim.cddaSurvival.focusXpMultiplier()
        assertTrue("High Focus should boost XP multiplier ($highMult)", highMult > 1.10f)

        val beforeHighXp = sim.skills.getXp(SkillId.FOOD_HANDLING)
        sim.adjustSkillXp(SkillId.FOOD_HANDLING, 100)
        val gainedHigh = sim.skills.getXp(SkillId.FOOD_HANDLING) - beforeHighXp
        assertTrue("High focus should award >100 XP for base 100 (got $gainedHigh)", gainedHigh > 100)

        // Severe misery drags Focus down and slows XP gain
        sim.cddaSurvival.resetFull()
        sim.cddaSurvival.recordMoraleEvent("ate_rotten", "Ate Rotten Food", -60, 400f, MoraleCategory.DISGUST)
        sim.cddaSurvival.pain = 50f
        repeat(120) {
            sim.cddaSurvival.tickWeatherAndThermal(
                dt = 1f,
                weatherState = clearWeather,
                slots = emptySlots,
                isSheltered = false,
                isUnderground = false,
                nearHeatSource = false,
                inWater = false,
            )
        }
        assertTrue("Misery should drop Focus (${sim.cddaSurvival.focus})", sim.cddaSurvival.focus < 60f)
        val lowMult = sim.cddaSurvival.focusXpMultiplier()
        assertTrue("Low Focus should cut XP multiplier ($lowMult)", lowMult < 0.70f)

        val beforeLowXp = sim.skills.getXp(SkillId.SURVIVAL)
        sim.adjustSkillXp(SkillId.SURVIVAL, 100)
        val gainedLow = sim.skills.getXp(SkillId.SURVIVAL) - beforeLowXp
        assertTrue("Low focus should award <80 XP for base 100 (got $gainedLow)", gainedLow < 80)
    }

    @Test
    fun foodSpoilageRatesCellarPreservationConsumptionAndDiscard() {
        // 1. Heatwave rots faster than room temp; underground cellar slows to <= 0.30x
        val heatRate = FoodSpoilageEngine.rotRateMultiplier(ambientTempC = 34f, isUnderground = false)
        val roomRate = FoodSpoilageEngine.rotRateMultiplier(ambientTempC = 18f, isUnderground = false)
        val cellarRate = FoodSpoilageEngine.rotRateMultiplier(ambientTempC = 18f, isUnderground = true)
        assertTrue("Heatwave ($heatRate) > Room ($roomRate)", heatRate > roomRate * 1.5f)
        assertTrue("Underground cellar ($cellarRate) <= 0.30x", cellarRate <= 0.30f + 1e-4f)

        // 2. Shelf-stable / sealed / canned items never spoil
        assertFalse(FoodSpoilageEngine.isPerishable(ItemId.CANNED_STEW))
        assertFalse(FoodSpoilageEngine.isPerishable(ItemId.PRESERVED_MEAL))
        assertFalse(FoodSpoilageEngine.isPerishable(ItemId.BERRY_JAM))
        assertTrue(FoodSpoilageEngine.isPerishable(ItemId.COOKED_RATION))
        assertTrue(FoodSpoilageEngine.isPerishable(ItemId.SMOKED_RATION))
        assertTrue(
            "Smoked Ration should last much longer than Cooked Ration",
            FoodSpoilageEngine.maxShelfLifeSeconds(ItemId.SMOKED_RATION) > FoodSpoilageEngine.maxShelfLifeSeconds(ItemId.COOKED_RATION) * 3f,
        )

        // 3. Stack merge blends spoilSeconds proportionally
        val blended = FoodSpoilageEngine.blendSpoilSeconds(existingCount = 2, existingSpoil = 100f, addedCount = 2, addedSpoil = 500f)
        assertEquals(300f, blended, 1e-3f)

        // 4. Fresh hot meal grants positive morale; rotten meal causes -35 morale, pain, infection & poison
        val sim = newCddaSim()
        sim.hunger = 8f
        sim.slots[0] = InventorySlot(ItemId.COOKED_RATION, 1, spoilSeconds = 10f)
        assertTrue(sim.consumeCddaFoodSlot(0))
        assertTrue("Fresh hot meal should boost morale (${sim.cddaSurvival.moraleTotal()})", sim.cddaSurvival.moraleTotal() >= 15)
        assertTrue("Consumed slot should now be empty", sim.slots[0].isEmpty)

        sim.cddaSurvival.resetFull()
        sim.hunger = 8f
        sim.slots[1] = InventorySlot(ItemId.COOKED_RATION, 1, spoilSeconds = 9999f)
        assertEquals(FreshnessTier.ROTTEN, FoodSpoilageEngine.tierFor(sim.slots[1]))
        assertTrue(sim.consumeCddaFoodSlot(1))
        assertTrue("Rotten food should crash morale (${sim.cddaSurvival.moraleTotal()})", sim.cddaSurvival.moraleTotal() <= -30)
        assertTrue("Rotten food should add pain (${sim.cddaSurvival.pain})", sim.cddaSurvival.pain >= 15f)
        assertTrue("Rotten food should add systemic infection (${sim.cddaSurvival.systemicInfection})", sim.cddaSurvival.systemicInfection >= 15f)
        assertTrue("Rotten food should inflict poison timer", sim.poisonTimer > 0f)

        // 5. DiscardSlot safely clears rotten food without eating it
        sim.slots[2] = InventorySlot(ItemId.RAW_BEEF, 3, spoilSeconds = 5000f)
        sim.commands.post(GameCommand.DiscardSlot(2))
        sim.step(0.05f)
        assertTrue("DiscardSlot should clear slot 2", sim.slots[2].isEmpty)
    }

    @Test
    fun persistenceRoundTripsWeatherSpoilSecondsAndMigration17To18() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, VoidCraftDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = WorldSaveRepository(db.worldSaveDao())
            val world = WorldGrid()
            world.generateStarterIsland(BlockId.GRASS, WorldMode.TIME_FREEZE_DEBUG)

            val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
            slots[0] = InventorySlot(ItemId.COOKED_RATION, 2, spoilSeconds = 1234.5f)
            slots[ArmorSlot.CHEST.slotIndex] = InventorySlot(ItemId.PADDED_VEST, 1)

            val cellarCoord = GrowthNode.packCoord(2, -4, 2)
            val weather = WeatherAndSeasonState().apply {
                forceWeather(WeatherKind.BLIZZARD, CddaSeason.WINTER, dayInSeason = 5, dayTime = 0.45f, durationSeconds = 333f)
            }
            val survival = CddaSurvivalState().apply {
                recordMoraleEvent("hot_meal", "Hot Meal", 18, 250f, MoraleCategory.FOOD)
                focus = 132f
            }
            val mergedBlob = CddaLockSystem.mergeSaveBlob(
                skillsBlob = "",
                unlocked = emptySet(),
                survivalBlob = survival.serialize(),
                weatherBlob = weather.serialize(),
            )

            val snapshot = SaveSnapshot(
                meta = WorldMetaData(
                    worldMode = WorldMode.TIME_FREEZE_DEBUG,
                    dayTime = 0.45f,
                    skillsBlob = mergedBlob,
                ),
                chunks = Array(WorldGrid.TOTAL_CHUNKS) { i -> world.chunks[i].copyOf() },
                slots = slots,
                bossProgress = emptyList(),
                chestSlots = listOf(
                    ChestSlotSave(cellarCoord, 0, ItemId.RAW_BEEF, 3, 0, 0, spoilSeconds = 456.25f),
                ),
            )

            // 1. Room v18 round-trip preserves spoilSeconds on inventory & chest slots
            repo.saveWorld(snapshot)
            val loadedRoom = repo.loadWorld()
            val roomSlot0 = loadedRoom.slots.first { it.first == 0 }.second
            assertEquals(1234.5f, roomSlot0.spoilSeconds, 0.01f)
            assertEquals(456.25f, loadedRoom.chestSlots.single().spoilSeconds, 0.01f)

            // 2. WorldBackupCodec v10 round-trip preserves spoilSeconds, weather blob, and v2 survival morale/focus
            val bytes = WorldBackupCodec.encode(snapshot)
            val decoded = WorldBackupCodec.decode(bytes)
            assertNotNull(decoded)
            val decodedSnap = decoded.snapshot
            assertEquals(1234.5f, decodedSnap.slots[0].spoilSeconds, 0.01f)
            assertEquals(456.25f, decodedSnap.chestSlots.single().spoilSeconds, 0.01f)

            val restoredWeather = WeatherAndSeasonState()
            restoredWeather.deserialize(CddaLockSystem.extractMetaSection(decodedSnap.meta.skillsBlob, "WTHR"), dayTime = 0.45f)
            assertEquals(WeatherKind.BLIZZARD, restoredWeather.weather)
            assertEquals(CddaSeason.WINTER, restoredWeather.season)
            assertEquals(5, restoredWeather.seasonDay)

            val restoredSurvival = CddaSurvivalState()
            restoredSurvival.deserialize(CddaLockSystem.extractMetaSection(decodedSnap.meta.skillsBlob, "SURV"))
            assertEquals(132f, restoredSurvival.focus, 0.5f)
            assertEquals(18, restoredSurvival.moraleTotal())
        } finally {
            db.close()
        }

        // 3. Verify MIGRATION_17_18 adds spoilSeconds column cleanly to v17 tables
        val rawDbFile = java.io.File(context.cacheDir, "test_v17_mig.db")
        rawDbFile.delete()
        try {
            val sqDb = android.database.sqlite.SQLiteDatabase.openOrCreateDatabase(rawDbFile, null)
            sqDb.execSQL(
                "CREATE TABLE `inventory_slots` (`slotIndex` INTEGER NOT NULL PRIMARY KEY, `itemId` INTEGER NOT NULL, `count` INTEGER NOT NULL, `durability` INTEGER NOT NULL, `enchant` INTEGER NOT NULL)",
            )
            sqDb.execSQL("INSERT INTO `inventory_slots` VALUES (0, 200, 1, 0, 0)")
            sqDb.execSQL(
                "CREATE TABLE `chest_slots` (`packedCoord` INTEGER NOT NULL, `slotIndex` INTEGER NOT NULL, `itemId` INTEGER NOT NULL, `count` INTEGER NOT NULL, `durability` INTEGER NOT NULL, `enchant` INTEGER NOT NULL, PRIMARY KEY(`packedCoord`, `slotIndex`))",
            )
            sqDb.execSQL("INSERT INTO `chest_slots` VALUES (10, 0, 200, 2, 0, 0)")
            sqDb.close()

            val compatHelper = androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory().create(
                androidx.sqlite.db.SupportSQLiteOpenHelper.Configuration.builder(context)
                    .name(rawDbFile.absolutePath)
                    .callback(
                        object : androidx.sqlite.db.SupportSQLiteOpenHelper.Callback(18) {
                            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {}
                            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
                        },
                    )
                    .build(),
            )
            val supportDb = compatHelper.writableDatabase
            VoidCraftDatabase.MIGRATION_17_18.migrate(supportDb)
            supportDb.query("SELECT spoilSeconds FROM inventory_slots WHERE slotIndex = 0").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0f, c.getFloat(0), 1e-4f)
            }
            supportDb.query("SELECT spoilSeconds FROM chest_slots WHERE packedCoord = 10 AND slotIndex = 0").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals(0f, c.getFloat(0), 1e-4f)
            }
            supportDb.close()
        } finally {
            rawDbFile.delete()
        }
    }
}
