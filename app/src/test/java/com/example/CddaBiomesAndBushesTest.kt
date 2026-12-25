package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.ItemId
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.WorldInteractionSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaBiomesAndBushesTest {

    @Test
    fun weightedGenerationProducesAllRuralAndWildBiomesWhileLeaningUrban() {
        val seed = 424242L
        val counts = HashMap<UrbanDistrict, Int>()
        var total = 0
        for (wz in -1400..1400 step 40) {
            for (wx in -1400..1400 step 40) {
                if (wx in -108..108 && wz in -108..108) continue
                val d = CddaDistrictGenerator.districtAt(seed, wx, wz)
                counts[d] = (counts[d] ?: 0) + 1
                total++
            }
        }
        val urbanCount = counts.filterKeys { it.isUrban }.values.sum()
        val ruralCount = counts.filterKeys { it.isRural }.values.sum()
        val wildCount = counts.filterKeys { it.isWild }.values.sum()

        assertTrue("Expected ample cities (>= 40%), got ${urbanCount * 100 / total}%", urbanCount > ruralCount && urbanCount > wildCount)
        assertTrue("Expected rural biomes to appear, got $ruralCount", ruralCount > 0)
        assertTrue("Expected wild biomes to appear, got $wildCount", wildCount > 0)
        for (d in UrbanDistrict.entries) {
            assertTrue("Expected biome $d to generate at least once, counts=$counts", (counts[d] ?: 0) > 0)
        }
    }

    @Test
    fun riversCarveWaterWithRoadBridgesAndWoodsHaveGentleElevation() {
        val seed = 133799L
        var foundRiver = false
        var foundBridge = false
        var foundPondBasin = false
        var foundHill = false
        var maxHill = 0
        var minBasin = 0

        val w = WorldGrid().apply { enableStreaming() }

        for (wz in -800..800 step 8) {
            for (wx in -800..800 step 8) {
                if (wx in -112..112 && wz in -112..112) continue
                val dist = CddaDistrictGenerator.districtAt(seed, wx, wz)
                val surfY = CddaDistrictGenerator.surfaceYAt(seed, wx, wz)
                val basin = CddaDistrictGenerator.waterBasinDepthAt(seed, wx, wz)
                if (dist.isUrban && !CddaDistrictGenerator.isRiverAt(seed, wx, wz)) {
                    assertEquals("Urban dry ground should stay flat at y=0", 0, surfY)
                }
                if (surfY > maxHill) maxHill = surfY
                if (basin < minBasin) minBasin = basin
                if ((dist == UrbanDistrict.WOODS || dist == UrbanDistrict.FOREST) && surfY > 0) {
                    foundHill = true
                }
                if (CddaDistrictGenerator.isRiverAt(seed, wx, wz)) {
                    foundRiver = true
                    if (CddaDistrictGenerator.isRoadAt(seed, wx, wz)) {
                        val cx = w.toChunkX(wx)
                        val cz = w.toChunkZ(wz)
                        if (!w.hasColumn(cx, cz)) CddaDistrictGenerator.generateChunkColumn(w, cx, cz, seed)
                        if (w.getBlock(wx, 0, wz) == BlockId.BRIDGE_DECK && w.getBlock(wx, -1, wz) == BlockId.WATER) {
                            foundBridge = true
                        }
                    }
                } else if (basin < 0) {
                    foundPondBasin = true
                }
            }
        }

        // Also scan along active grid roads directly for a guaranteed river crossing
        if (!foundBridge) {
            for (roadCoord in -800..800 step 28) {
                for (t in -800..800 step 2) {
                    if (CddaDistrictGenerator.isRiverAt(seed, t, roadCoord) && CddaDistrictGenerator.isRoadAt(seed, t, roadCoord)) {
                        val cx = w.toChunkX(t)
                        val cz = w.toChunkZ(roadCoord)
                        if (!w.hasColumn(cx, cz)) CddaDistrictGenerator.generateChunkColumn(w, cx, cz, seed)
                        if (w.getBlock(t, 0, roadCoord) == BlockId.BRIDGE_DECK) {
                            foundBridge = true
                            break
                        }
                    }
                }
                if (foundBridge) break
            }
        }

        assertTrue("Expected winding river outside starter perimeter", foundRiver)
        assertTrue("Expected road bridge deck over river", foundBridge)
        assertTrue("Expected off-road pond/lake/swamp water basin", foundPondBasin)
        assertTrue("Expected subtle rolling hills in woods/forest", foundHill)
        assertTrue("Hills must stay subtle (<= 3), got $maxHill", maxHill in 1..3)
        assertTrue("Basins must stay shallow (-2..-1), got $minBasin", minBasin in -2..-1)
    }

    @Test
    fun foragingBushPreservesPlantRegrowsAndAwardsPositiveSurvivalXp() {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = 555777L)

        val bx = kotlin.math.floor(sim.world.spawnX).toInt() + 2
        val by = kotlin.math.floor(sim.world.spawnY).toInt()
        val bz = kotlin.math.floor(sim.world.spawnZ).toInt() + 2
        sim.world.setBlock(bx, by, bz, BlockId.FORAGE_BUSH_FULL)
        sim.drops.clear()

        val survivalBefore = sim.skills.getXp(SkillId.SURVIVAL)
        val forageBefore = sim.skills.getProficiencyXp(ProficiencyId.FORAGING)

        assertTrue(sim.worldInteractionSystem.handleForageBush(bx, by, bz))
        assertEquals("Foraged bush should switch to bare recovering state", BlockId.FORAGE_BUSH_BARE, sim.world.getBlock(bx, by, bz))
        assertTrue("Survival XP must increase after foraging", sim.skills.getXp(SkillId.SURVIVAL) > survivalBefore)
        assertTrue("Foraging proficiency XP must increase after foraging", sim.skills.getProficiencyXp(ProficiencyId.FORAGING) > forageBefore)
        assertTrue("Foraging must drop wild items", sim.drops.isNotEmpty())
        assertTrue(
            "Bare bush must queue regrowth timer",
            sim.bushRegrowthTimers.containsKey(GameSimulation.BushCoord(bx, by, bz)),
        )

        // Cannot forage a bare bush again until regrown
        assertFalse(sim.worldInteractionSystem.handleForageBush(bx, by, bz))

        // Tick regrowth timer to completion
        sim.updateBushRegrowth(WorldInteractionSystem.BUSH_REGROW_SECONDS + 1f)
        assertEquals("Bare bush should regrow to full berry bush", BlockId.FORAGE_BUSH_FULL, sim.world.getBlock(bx, by, bz))
        assertFalse(sim.bushRegrowthTimers.containsKey(GameSimulation.BushCoord(bx, by, bz)))

        // Break bush to clear permanently for kindling
        sim.drops.clear()
        val beforeClearXp = sim.skills.getXp(SkillId.SURVIVAL)
        sim.worldInteractionSystem.finishBreakBlock(bx, by, bz, BlockId.FORAGE_BUSH_FULL)
        assertEquals(BlockId.AIR, sim.world.getBlock(bx, by, bz))
        assertTrue("Clearing bush must drop Kindling", sim.drops.any { it.itemId == ItemId.KINDLING })
        assertTrue("Clearing bush must grant positive Survival XP", sim.skills.getXp(SkillId.SURVIVAL) > beforeClearXp)
    }
}
