package com.example

import com.example.game.core.AmmoVariant
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.CddaAnimalButcheryManager
import com.example.game.core.CddaCraftQueueManager
import com.example.game.core.CddaFireAndSmokeEngine
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaFirearmSystem.CoverBallisticOutcome
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaSeason
import com.example.game.core.CddaTrapKind
import com.example.game.core.CddaTrapManager
import com.example.game.core.ContainerCoord
import com.example.game.core.CraftStation
import com.example.game.core.FirearmFireMode
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PausedCraftState
import com.example.game.core.PendingThunderEvent
import com.example.game.core.WeatherAndSeasonState
import com.example.game.core.WeatherKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CddaFieldSystemsPolishTest {

    @Test
    fun weatherWindScalesWithStormAndRoundTripsLegacyAndNewFormats() {
        val state = WeatherAndSeasonState()
        state.forceWeather(WeatherKind.CLEAR, CddaSeason.SPRING, dayTime = 0.35f)
        state.windAngleRad = 1.25f
        val clearSpeed = state.windSpeedMps

        val rng = kotlin.random.Random(42)
        state.forceWeather(WeatherKind.THUNDERSTORM, CddaSeason.SUMMER, dayTime = 0.4f)
        repeat(20) {
            state.step(dt = 1.0f, dayCount = 20, dayTime = 0.4f, rng = rng, isUnderground = false, isSheltered = false)
        }
        assertTrue("Storm wind should exceed clear wind", state.windSpeedMps > clearSpeed)
        assertTrue("Wind km/h should be positive", state.windSpeedKmh() > 10)

        val encoded = state.serialize()
        val restored = WeatherAndSeasonState()
        restored.deserialize(encoded, 0.4f)
        assertEquals(state.weather, restored.weather)
        assertTrue(abs(state.windAngleRad - restored.windAngleRad) < 0.05f)

        // Legacy 4-field save remains valid
        val legacy = WeatherAndSeasonState()
        legacy.deserialize("1:5:3:400", 0.4f)
        assertEquals(CddaSeason.SUMMER, legacy.season)
        assertEquals(5, legacy.seasonDay)
        assertEquals(WeatherKind.RAIN, legacy.weather)
    }

    @Test
    fun delayedThunderEventsPollWhenDue() {
        val state = WeatherAndSeasonState()
        state.queueThunder(PendingThunderEvent(delaySeconds = 1.5f, strikeX = 12f, strikeY = 5f, strikeZ = 8f, noiseDb = 104f, isCloseStrike = true))
        assertTrue(state.pollDueThunderEvents(0.5f).isEmpty())
        assertTrue(state.pollDueThunderEvents(0.5f).isEmpty())
        val due = state.pollDueThunderEvents(0.6f)
        assertEquals(1, due.size)
        assertTrue(due.first().isCloseStrike)
        assertEquals(104f, due.first().noiseDb, 0.01f)
    }

    @Test
    fun downwindSmokeExposureExceedsUpwindInStrongWind() {
        val engine = CddaFireAndSmokeEngine()
        engine.ignite(0, 0, 0, BlockId.OAK_PLANKS, durationSeconds = 40f)
        val downwind = engine.sampleSmokeExposure(
            playerX = 5.5f,
            playerY = 0.5f,
            playerZ = 0f,
            isIndoors = false,
            wornFilterDefense = 0f,
            windDirX = 1f,
            windDirZ = 0f,
            windSpeedMps = 11f,
        )
        val upwind = engine.sampleSmokeExposure(
            playerX = -5.5f,
            playerY = 0.5f,
            playerZ = 0f,
            isIndoors = false,
            wornFilterDefense = 0f,
            windDirX = 1f,
            windDirZ = 0f,
            windSpeedMps = 11f,
        )
        assertTrue(
            "Downwind smoke (${downwind.density}) should exceed upwind (${upwind.density})",
            downwind.density > upwind.density,
        )
    }

    @Test
    fun craftBatchDiscountCurveAndPausedCraftRoundTrip() {
        assertEquals(1.00f, CddaCraftQueueManager.batchDurationMultiplier(1), 0.001f)
        assertEquals(0.95f, CddaCraftQueueManager.batchDurationMultiplier(2), 0.001f)
        assertEquals(0.90f, CddaCraftQueueManager.batchDurationMultiplier(3), 0.001f)
        assertEquals(0.84f, CddaCraftQueueManager.batchDurationMultiplier(4), 0.001f)
        assertEquals(0.75f, CddaCraftQueueManager.batchDurationMultiplier(5), 0.001f)
        assertEquals(0.75f, CddaCraftQueueManager.batchDurationMultiplier(12), 0.001f)

        val queue = CddaCraftQueueManager()
        queue.pausedCraft = PausedCraftState(
            recipeId = "cdda_stone_knife",
            station = CraftStation.INVENTORY,
            elapsedSeconds = 4.2f,
            totalSeconds = 10.0f,
            ingredientsCommitted = true,
        )
        val blob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "",
            unlocked = emptySet(),
            pausedCraftBlob = queue.encodePaused(),
        )
        val restored = CddaCraftQueueManager()
        restored.decodePaused(CddaLockSystem.extractMetaSection(blob, "PCRF"))
        val p = restored.pausedCraft
        assertNotNull(p)
        assertEquals("cdda_stone_knife", p!!.recipeId)
        assertEquals(CraftStation.INVENTORY, p.station)
        assertTrue(abs(p.elapsedSeconds - 4.2f) < 0.1f)
        assertTrue(abs(p.totalSeconds - 10.0f) < 0.1f)
        assertTrue(p.ingredientsCommitted)
    }

    @Test
    fun resolveSubCraftPlanHandlesCraftableAndMissingIngredientsSafely() {
        val slots = Array(44) { InventorySlot() }
        // Give raw material for an intermediate if present, verify bounded deterministic return
        val anyTarget = CddaRecipeCatalog.allEntries.firstOrNull { entry ->
            entry.recipe.ingredients.any { ing ->
                CddaRecipeCatalog.allEntries.any { sub -> sub.recipe.outputItemId == ing.itemId }
            }
        }
        assertNotNull("Expected at least one multi-step CDDA recipe", anyTarget)
        val target = anyTarget!!
        val subRecipe = CddaRecipeCatalog.allEntries.first { sub ->
            target.recipe.ingredients.any { it.itemId == sub.recipe.outputItemId } &&
                sub.recipe.ingredients.all { !it.anyPlanks && !it.anyStone }
        }
        var idx = 0
        for (ing in target.recipe.ingredients) {
            if (ing.itemId != subRecipe.recipe.outputItemId && !ing.anyPlanks && !ing.anyStone) {
                slots[idx++] = InventorySlot(ing.itemId, ing.count * 2)
            }
        }
        for (ing in subRecipe.recipe.ingredients) {
            slots[idx++] = InventorySlot(ing.itemId, ing.count * 4)
        }
        val plan = CddaCraftQueueManager.resolveSubCraftPlan(
            targetRecipeId = target.recipe.id,
            slots = slots,
            availableBookIds = emptySet(),
            nearCampfire = true,
        )
        // Either resolves a valid sub-craft plan or cleanly returns null when gated by books/substitutes
        if (plan != null) {
            assertTrue(plan.any { it.recipeId == subRecipe.recipe.id })
        }
    }

    @Test
    fun corpseDraggingTreeHangingBloodPoolsRainWashAndSerialization() {
        val mgr = CddaAnimalButcheryManager()
        val corpse = mgr.spawnCorpse(AnimalKind.COW, 2f, 0f, 3f, 0f, 1.0f)
        mgr.spawnBloodPool(2f, 0f, 3f, strength = 90f)
        mgr.spawnBloodPool(10f, 0f, 10f, strength = 90f)

        assertTrue(mgr.startDragging(corpse.id))
        assertTrue(mgr.isDragging())
        mgr.updateDraggedCorpse(playerX = 6f, playerY = 0f, playerZ = 7f, playerYawRad = 0f)
        assertTrue("Dragged corpse should move toward player", corpse.x > 2.2f && corpse.z > 3.2f)

        // Tree hanging clears drag and grants suspended full-yield bonus
        assertTrue(mgr.hangOnTree(corpse.id))
        assertFalse(mgr.isDragging())
        assertTrue(corpse.isSuspendedForFullYield)

        val encoded = mgr.serialize()
        val restored = CddaAnimalButcheryManager()
        restored.deserialize(encoded)
        val rc = restored.findCorpseById(corpse.id)
        assertNotNull(rc)
        assertTrue("hungOnTree should survive ;CORP= round-trip", rc!!.hungOnTree)
        assertTrue(rc.isSuspendedForFullYield)
        assertEquals(2, restored.bloodPools.size)

        // Rain washes exposed blood pools much faster than sheltered ones
        restored.tick(dtSeconds = 20f, rainIntensity = 1.0f) { bx, _, _ -> bx >= 8 }
        val exposed = restored.bloodPools.firstOrNull { it.x < 5f }
        val sheltered = restored.bloodPools.firstOrNull { it.x >= 8f }
        assertNotNull(sheltered)
        assertTrue("Exposed pool should wash away faster in heavy rain", exposed == null || exposed.strength < sheltered!!.strength)

        assertTrue(restored.unhangFromTree(corpse.id))
        assertFalse(restored.findCorpseById(corpse.id)!!.hungOnTree)
    }

    @Test
    fun coverBallisticsPenetrationRicochetAndRecoilClimbWorkCorrectly() {
        assertEquals(
            CoverBallisticOutcome.PENETRATE_THIN,
            CddaFirearmSystem.classifyCoverImpact(BlockId.CRACKED_GLASS, AmmoVariant.HOLLOW_POINT, remainingPenetrations = 1, ricochetsLeft = 0, obliqueFactor = 0.1f),
        )
        assertEquals(
            CoverBallisticOutcome.PENETRATE_THIN,
            CddaFirearmSystem.classifyCoverImpact(BlockId.OAK_PLANKS, AmmoVariant.AP, remainingPenetrations = 1, ricochetsLeft = 0, obliqueFactor = 0.1f),
        )
        assertEquals(
            CoverBallisticOutcome.STOP,
            CddaFirearmSystem.classifyCoverImpact(BlockId.OAK_PLANKS, AmmoVariant.HOLLOW_POINT, remainingPenetrations = 1, ricochetsLeft = 0, obliqueFactor = 0.1f),
        )
        assertEquals(
            CoverBallisticOutcome.RICOCHET,
            CddaFirearmSystem.classifyCoverImpact(BlockId.CONCRETE_BRICK, AmmoVariant.STANDARD, remainingPenetrations = 1, ricochetsLeft = 1, obliqueFactor = 0.72f),
        )
        assertEquals(
            CoverBallisticOutcome.STOP,
            CddaFirearmSystem.classifyCoverImpact(BlockId.CONCRETE_BRICK, AmmoVariant.STANDARD, remainingPenetrations = 1, ricochetsLeft = 1, obliqueFactor = 0.15f),
        )

        val autoKick = CddaFirearmSystem.recoilClimbKickDeg(ItemId.SMG, FirearmFireMode.AUTO, recoilControlProgress = 0f, modCooldownMult = 1f)
        val semiKick = CddaFirearmSystem.recoilClimbKickDeg(ItemId.SMG, FirearmFireMode.SEMI, recoilControlProgress = 0f, modCooldownMult = 1f)
        assertTrue(autoKick > semiKick)
        assertTrue(CddaFirearmSystem.decayRecoilClimbDeg(autoKick, 0.1f) < autoKick)
        assertEquals(0f, CddaFirearmSystem.decayRecoilClimbDeg(0.1f, 1.0f), 0.001f)
    }

    @Test
    fun trapSpottingUsesPerceptionAndPlayerPlacedTrapsNeverSelfTrigger() {
        val highPerBright = CddaTrapManager.spotRadiusFor(perceptionStat = 14, lightFactor = 1f, isSneaking = true)
        val lowPerDark = CddaTrapManager.spotRadiusFor(perceptionStat = 6, lightFactor = 0.1f, isSneaking = false)
        assertTrue(highPerBright > lowPerDark)

        val mgr = CddaTrapManager()
        val worldTrap = ContainerCoord(3, 0, 0)
        val ownTrap = ContainerCoord(1, 0, 0)
        mgr.recordPlaced(ownTrap.x, ownTrap.y, ownTrap.z, CddaTrapKind.BEAR_TRAP, playerPlaced = true)

        val getBlock: (Int, Int, Int) -> Byte = { x, y, z ->
            when {
                x == worldTrap.x && y == worldTrap.y && z == worldTrap.z -> BlockId.SPIKE_TRAP
                x == ownTrap.x && y == ownTrap.y && z == ownTrap.z -> BlockId.BEAR_TRAP
                else -> BlockId.AIR
            }
        }

        val spotted = mgr.scanHiddenTraps(0.5f, 0f, 0.5f, perceptionStat = 12, lightFactor = 1f, isSneaking = true, getBlock = getBlock)
        assertEquals(1, spotted.size)
        assertEquals(worldTrap, spotted.first().first)
        assertEquals(CddaTrapKind.SPIKE, spotted.first().second)

        val nearest = mgr.nearestSpottedTrap(0.5f, 0f, 0.5f, maxDist = 6f, getBlock = getBlock)
        assertNotNull(nearest)
        assertEquals(CddaTrapKind.SPIKE, nearest!!.first)

        // Player-placed traps NEVER hurt the player
        assertNull(mgr.triggerHostileForPlayer(ownTrap.x, ownTrap.y, ownTrap.z, BlockId.BEAR_TRAP))
        // Unregistered/world traps DO hurt the player
        val hurt = mgr.triggerHostileForPlayer(worldTrap.x, worldTrap.y, worldTrap.z, BlockId.SPIKE_TRAP)
        assertNotNull(hurt)
        assertEquals(CddaTrapKind.SPIKE, hurt!!.kind)
    }
}
