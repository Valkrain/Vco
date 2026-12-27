package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaItemCatalog
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaLootTables
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CommandBus
import com.example.game.core.ContainerCoord
import com.example.game.core.ContentScope
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillCategory
import com.example.game.core.SkillId
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaPhase2ATest {

    private fun newCddaSim(): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun phase2ASkillsAndProficienciesSerializeAndDecodeCleanlyWithUnlockedCoords() {
        val skills = PlayerSkills()
        skills.adjustXp(SkillId.DEVICES, 145)
        skills.adjustXp(SkillId.MECHANICS, 210)
        skills.adjustXp(SkillId.APPLIED_SCIENCE, 95)
        skills.adjustProficiencyXp(ProficiencyId.LOCKPICKING, 65)
        skills.adjustProficiencyXp(ProficiencyId.SAFECRACKING, 100)
        skills.adjustProficiencyXp(ProficiencyId.WELDING, 40)
        skills.adjustProficiencyXp(ProficiencyId.METALLURGY, 80)

        assertEquals(SkillCategory.SOCIAL_TECH, SkillId.DEVICES.category)
        assertEquals(SkillCategory.CRAFTING, SkillId.MECHANICS.category)
        assertEquals(SkillCategory.CRAFTING, SkillId.APPLIED_SCIENCE.category)

        val unlocked = setOf(ContainerCoord(12, 1, -8), ContainerCoord(-33, 5, 21))
        val merged = CddaLockSystem.mergeSaveBlob(skills.encode(), unlocked)

        val decodedSkills = PlayerSkills()
        decodedSkills.decode(merged)
        assertEquals(145, decodedSkills.getXp(SkillId.DEVICES))
        assertEquals(210, decodedSkills.getXp(SkillId.MECHANICS))
        assertEquals(95, decodedSkills.getXp(SkillId.APPLIED_SCIENCE))
        assertEquals(65, decodedSkills.getProficiencyXp(ProficiencyId.LOCKPICKING))
        assertTrue(decodedSkills.isMastered(ProficiencyId.SAFECRACKING))
        assertEquals(40, decodedSkills.getProficiencyXp(ProficiencyId.WELDING))
        assertEquals(80, decodedSkills.getProficiencyXp(ProficiencyId.METALLURGY))

        val decodedCoords = CddaLockSystem.decodeUnlocked(merged)
        assertEquals(unlocked, decodedCoords)
    }

    @Test
    fun securitySafeStartsLockedSupportsTimedCrackingAndAlwaysAwardsPositiveDevicesXp() {
        val sim = newCddaSim()
        val bx = kotlin.math.floor(sim.playerX).toInt() + 1
        val by = kotlin.math.floor(sim.playerY).toInt()
        val bz = kotlin.math.floor(sim.playerZ).toInt()
        sim.world.setBlock(bx, by, bz, BlockId.SECURITY_SAFE)
        assertTrue(
            CddaLockSystem.isLocked(sim.world.worldSeed, bx, by, bz, BlockId.SECURITY_SAFE, sim.unlockedContainers),
        )

        // Lockpick kit improves success chance & speeds up action compared to bare hands
        val barePreview = CddaLockSystem.previewAction(BlockId.SECURITY_SAFE, sim.skills, hasLockpickKit = false, hasImprovisedPick = false)
        val kitPreview = CddaLockSystem.previewAction(BlockId.SECURITY_SAFE, sim.skills, hasLockpickKit = true, hasImprovisedPick = false)
        assertTrue("Lockpick Kit should increase success chance", kitPreview.successChance > barePreview.successChance)
        assertTrue("Lockpick Kit should reduce duration", kitPreview.durationSeconds < barePreview.durationSeconds)

        // Give Lockpick Kit and verify timed safe cracking completes and awards positive XP either way
        sim.slots[0] = InventorySlot(ItemId.LOCKPICK_KIT, 1)
        val xpBefore = sim.skills.getXp(SkillId.DEVICES)
        val started = sim.progressionAndLootSystem.startLockAction(bx, by, bz, BlockId.SECURITY_SAFE)
        assertTrue(started)
        assertEquals(TimedActionKind.CRACK_SAFE, sim.activeCraft?.actionKind)

        sim.progressionAndLootSystem.updateActiveCraft(sim.activeCraft!!.duration + 0.1f)
        assertTrue("Devices XP must strictly increase on both success and failure", sim.skills.getXp(SkillId.DEVICES) > xpBefore)
        assertTrue(
            "Safecracking proficiency XP must strictly increase",
            sim.skills.getProficiencyXp(ProficiencyId.SAFECRACKING) > 0,
        )
    }

    @Test
    fun snareTrapDisarmAndAllNewRecipesStayStrictlyCddaScoped() {
        val sim = newCddaSim()
        val tx = kotlin.math.floor(sim.playerX).toInt() + 1
        val ty = kotlin.math.floor(sim.playerY).toInt()
        val tz = kotlin.math.floor(sim.playerZ).toInt()
        sim.world.setBlock(tx, ty, tz, BlockId.SNARE_TRAP)
        sim.skills.adjustXp(SkillId.DEVICES, 800)
        sim.skills.adjustProficiencyXp(ProficiencyId.TRAP_DISARMING, 100)

        val devBefore = sim.skills.getXp(SkillId.DEVICES)
        assertTrue(sim.progressionAndLootSystem.startLockAction(tx, ty, tz, BlockId.SNARE_TRAP))
        assertEquals(TimedActionKind.DISARM_TRAP, sim.activeCraft?.actionKind)
        sim.progressionAndLootSystem.updateActiveCraft(sim.activeCraft!!.duration + 0.1f)
        assertTrue(sim.skills.getXp(SkillId.DEVICES) > devBefore)

        // Verify no item ID collisions with vanilla seeds (194..196)
        assertEquals("Seeds", ItemRegistry.get(ItemId.WHEAT_SEEDS)?.name)
        assertEquals("Wheat", ItemRegistry.get(ItemId.WHEAT)?.name)
        assertEquals("Bone Meal", ItemRegistry.get(ItemId.BONE_MEAL)?.name)
        assertEquals(BlockId.SECURITY_SAFE, ItemRegistry.get(ItemId.CDDA_SECURITY_SAFE)?.placeBlockId)
        assertEquals(BlockId.REINFORCED_FRAME, ItemRegistry.get(ItemId.CDDA_REINFORCED_FRAME)?.placeBlockId)
        assertEquals(BlockId.SNARE_TRAP, ItemRegistry.get(ItemId.CDDA_SNARE_TRAP)?.placeBlockId)

        // Every CDDA recipe now has a skillSpec and produces strictly CDDA-scoped outputs
        val unskilled = CddaRecipeCatalog.allRecipes.filter { r ->
            CddaRecipeCatalog.skillSpecForRecipe(r.id) == null && r.id != "cdda_duct_tape"
        }
        assertTrue("Expected all crafting/ammo/powder recipes to map to skills, missing: ${unskilled.map { it.id }}", unskilled.isEmpty())
        for (item in CddaItemCatalog.RESOURCES + CddaItemCatalog.MEDICAL + CddaItemCatalog.REMAPPED_BLOCKS + CddaItemCatalog.TOOLS) {
            assertEquals(ContentScope.CDDA, item.scope)
        }

        // Security safe rolls 4 high-tier CDDA drops
        val safeDrops = CddaLootTables.rollLoot(BlockId.SECURITY_SAFE, UrbanDistrict.INDUSTRIAL, Random(77L))
        assertEquals(4, safeDrops.size)
        for (d in safeDrops) {
            val def = ItemRegistry.get(d.itemId)
            assertNotNull(def)
            assertEquals(ContentScope.CDDA, def!!.scope)
        }

        // Antiseptic Vial heals + clears status + grants Health Care & Applied Science XP
        sim.health = 10f
        sim.poisonTimer = 5f
        sim.slots[0] = InventorySlot(ItemId.ANTISEPTIC_VIAL, 2)
        val vialsBefore = InventoryOps.countOf(sim.slots, ItemId.ANTISEPTIC_VIAL)
        val hcBefore = sim.skills.getXp(SkillId.HEALTH_CARE)
        val sciBefore = sim.skills.getXp(SkillId.APPLIED_SCIENCE)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(0)
        assertTrue(sim.health > 10f)
        assertEquals(0f, sim.poisonTimer, 0.001f)
        assertTrue(sim.skills.getXp(SkillId.HEALTH_CARE) > hcBefore)
        assertTrue(sim.skills.getXp(SkillId.APPLIED_SCIENCE) > sciBefore)
        assertEquals(1, sim.slots[0].count)
        assertEquals(vialsBefore - 1, InventoryOps.countOf(sim.slots, ItemId.ANTISEPTIC_VIAL))
        assertFalse(sim.worldMode == WorldMode.CLASSIC)
    }
}
