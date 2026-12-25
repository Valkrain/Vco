package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.AthleticsModifiers
import com.example.game.core.BlockId
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor

class CddaPhase2BTest {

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
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 777123L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.sprintUsingJoystick = false
        return sim
    }

    @Test
    fun phase2BSkillsProficienciesAndItemsAreRegisteredWithoutCollisions() {
        assertTrue(SkillId.entries.contains(SkillId.TAILORING))
        assertTrue(SkillId.entries.contains(SkillId.FOOD_HANDLING))
        assertTrue(SkillId.entries.contains(SkillId.ATHLETICS))

        assertEquals(SkillId.TAILORING, ProficiencyId.SEWING.parentSkill)
        assertEquals(SkillId.TAILORING, ProficiencyId.LEATHERWORKING.parentSkill)
        assertEquals(SkillId.TAILORING, ProficiencyId.REPAIRING_FABRICS.parentSkill)
        assertEquals(SkillId.FOOD_HANDLING, ProficiencyId.FOOD_PREP.parentSkill)
        assertEquals(SkillId.FOOD_HANDLING, ProficiencyId.FOOD_PRESERVATION.parentSkill)
        assertEquals(SkillId.FOOD_HANDLING, ProficiencyId.FERMENTATION.parentSkill)
        assertEquals(SkillId.ATHLETICS, ProficiencyId.ATHLETES_FORM.parentSkill)
        assertEquals(SkillId.ATHLETICS, ProficiencyId.PARKOUR_EXPERT.parentSkill)

        // Campfire block sits at 197 without overwriting SAPLING_OAK
        assertEquals("Oak Sapling", ItemRegistry.get(ItemId.SAPLING_OAK)?.name)
        assertEquals(BlockId.CAMPFIRE, ItemRegistry.get(ItemId.CDDA_CAMPFIRE)?.placeBlockId)

        // Armor slots wired for Tailoring armor set
        assertEquals(ArmorSlot.HELMET, ItemRegistry.get(ItemId.CLOTH_HOOD)?.armorSlot)
        assertEquals(ArmorSlot.CHEST, ItemRegistry.get(ItemId.PADDED_VEST)?.armorSlot)
        assertEquals(ArmorSlot.LEGS, ItemRegistry.get(ItemId.CARGO_PANTS)?.armorSlot)
        assertEquals(ArmorSlot.BOOTS, ItemRegistry.get(ItemId.CANVAS_BOOTS)?.armorSlot)
        assertEquals(ArmorSlot.BACK, ItemRegistry.get(ItemId.SCAVENGER_BACKPACK)?.armorSlot)
        assertNotNull(ItemRegistry.get(ItemId.SCAVENGER_BACKPACK))
    }

    @Test
    fun scavengerBackpackLiftsEncumbranceThresholdAndTailoringArmorDefends() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        for (i in 0 until 30) {
            slots[i] = InventorySlot(ItemId.CLOTH_RAG, 1)
        }
        val baseEnc = CddaMovementAndTime.encumbranceMoveCost(slots, freeSlotsBonus = 0)
        assertEquals(18, baseEnc) // (30 - 24) * 3

        val withPackEnc = CddaMovementAndTime.encumbranceMoveCost(
            slots,
            freeSlotsBonus = CddaMovementAndTime.BACKPACK_FREE_SLOTS_BONUS,
        )
        assertEquals(0, withPackEnc) // 30 <= 32

        val sim = newCddaSim()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.slots[0] = InventorySlot(ItemId.CLOTH_HOOD, 1)
        sim.slots[1] = InventorySlot(ItemId.PADDED_VEST, 1)
        sim.slots[2] = InventorySlot(ItemId.CARGO_PANTS, 1)
        sim.slots[3] = InventorySlot(ItemId.CANVAS_BOOTS, 1)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(0)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(1)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(2)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(3)

        val totalDefense = InventoryOps.totalArmorDefense(sim.slots)
        assertEquals(4.5f, totalDefense, 1e-4f)
    }

    @Test
    fun dualHeatCookingConsumesKindlingAwayFromFireAndSkipsFuelNearCampfire() {
        val sim = newCddaSim()
        sim.skills.adjustXp(SkillId.FOOD_HANDLING, 5000)
        sim.skills.adjustProficiencyXp(ProficiencyId.FOOD_PREP, 100)

        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.slots[0] = InventorySlot(ItemId.MURKY_WATER, 2)
        sim.slots[1] = InventorySlot(ItemId.KINDLING, 2)

        assertFalse("Should not start near a campfire", sim.isNearCampfire())
        val entry = CddaRecipeCatalog.findEntryById("cdda_purify_water")!!
        assertEquals(2, entry.effectiveIngredients(nearCampfire = false).size)
        assertEquals(1, entry.effectiveIngredients(nearCampfire = true).size)

        // Away from campfire: deducts 1 Murky Water + 1 Kindling
        sim.progressionAndLootSystem.handleCraft("cdda_purify_water")
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.KINDLING))
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.MURKY_WATER))

        // Place a lit campfire next to the player
        val cx = floor(sim.playerX).toInt()
        val cy = floor(sim.playerY).toInt()
        val cz = floor(sim.playerZ).toInt()
        sim.world.setBlock(cx + 1, cy, cz, BlockId.CAMPFIRE)
        assertTrue("Should detect nearby campfire", sim.isNearCampfire())

        // Near campfire: skips Kindling consumption!
        sim.progressionAndLootSystem.handleCraft("cdda_purify_water")
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.KINDLING))
        assertEquals(0, InventoryOps.countOf(sim.slots, ItemId.MURKY_WATER))
    }

    @Test
    fun campfireGivesFasterCookTimeWhenMissingProficiency() {
        val sim = newCddaSim()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.slots[0] = InventorySlot(ItemId.MURKY_WATER, 2)
        sim.slots[1] = InventorySlot(ItemId.KINDLING, 2)

        sim.progressionAndLootSystem.handleCraft("cdda_purify_water")
        val noFireDuration = sim.activeCraft!!.duration
        sim.progressionAndLootSystem.handleCancelCraft()

        val cx = floor(sim.playerX).toInt()
        val cy = floor(sim.playerY).toInt()
        val cz = floor(sim.playerZ).toInt()
        sim.world.setBlock(cx + 1, cy, cz, BlockId.CAMPFIRE)

        sim.slots[0] = InventorySlot(ItemId.MURKY_WATER, 2)
        sim.progressionAndLootSystem.handleCraft("cdda_purify_water")
        val fireDuration = sim.activeCraft!!.duration
        assertTrue("Campfire cooking ($fireDuration) should be faster than kindling ($noFireDuration)", fireDuration < noFireDuration)
        sim.progressionAndLootSystem.handleCancelCraft()
        assertNull(sim.activeCraft)
    }

    @Test
    fun athleticsScalesSpeedModestlyStaminaJumpAndRoughTerrain() {
        val untrained = AthleticsModifiers.from(PlayerSkills())
        val maxedSkills = PlayerSkills().apply {
            adjustXp(SkillId.ATHLETICS, 1000)
            adjustProficiencyXp(ProficiencyId.ATHLETES_FORM, 100)
            adjustProficiencyXp(ProficiencyId.PARKOUR_EXPERT, 100)
        }
        val trained = AthleticsModifiers.from(maxedSkills)

        assertEquals(0, untrained.speedBonus)
        assertEquals(15, trained.speedBonus)
        assertEquals(100, CddaMovementAndTime.effectiveSpeed(1f, 100f, speedBonus = untrained.speedBonus))
        assertEquals(115, CddaMovementAndTime.effectiveSpeed(1f, 100f, speedBonus = trained.speedBonus))

        assertTrue("Trained sprint drain should drop significantly", trained.sprintDrainMultiplier <= 0.50f)
        assertTrue("Trained regen should improve", trained.staminaRegenMultiplier >= 1.30f)
        assertTrue("Trained jump velocity should improve", trained.jumpVelocityMultiplier >= 1.15f)

        val baseMud = CddaMovementAndTime.terrainMoveCostFor(BlockId.SWAMP_MUD, BlockId.AIR, penaltyReduction = 0f)
        val athMud = CddaMovementAndTime.terrainMoveCostFor(
            BlockId.SWAMP_MUD,
            BlockId.AIR,
            penaltyReduction = trained.roughTerrainReduction,
        )
        assertTrue("Athletics should cut mud drag ($athMud < $baseMud)", athMud < baseMud)
        assertEquals(100, CddaMovementAndTime.terrainMoveCostFor(BlockId.ASPHALT, BlockId.AIR, penaltyReduction = trained.roughTerrainReduction))
    }

    @Test
    fun athleticsAwardsPassivePositiveXpFromSprintingSwimmingAndJumping() {
        val sim = newCddaSim()
        assertEquals(0, sim.skills.getXp(SkillId.ATHLETICS))

        sim.recordAthleticsActivity(dt = 3.1f, sprinting = true, swimming = false, jumped = false)
        val afterSprint = sim.skills.getXp(SkillId.ATHLETICS)
        assertTrue("Sprinting should grant positive Athletics XP", afterSprint > 0)
        assertTrue("Sprinting should grant Athlete's Form XP", sim.skills.getProficiencyXp(ProficiencyId.ATHLETES_FORM) > 0)

        sim.recordAthleticsActivity(dt = 2.6f, sprinting = false, swimming = true, jumped = false)
        val afterSwim = sim.skills.getXp(SkillId.ATHLETICS)
        assertTrue("Swimming should grant additional Athletics XP", afterSwim > afterSprint)

        repeat(4) {
            sim.recordAthleticsActivity(dt = 0f, sprinting = false, swimming = false, jumped = true)
        }
        assertTrue("Jumping should grant additional Athletics XP", sim.skills.getXp(SkillId.ATHLETICS) > afterSwim)
        assertTrue("Jumping should grant Parkour Expert XP", sim.skills.getProficiencyXp(ProficiencyId.PARKOUR_EXPERT) > 0)
    }

    @Test
    fun cookedItemsAndMurkyWaterApplyExpectedEffects() {
        val sim = newCddaSim()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.slots[0] = InventorySlot(ItemId.MURKY_WATER, 1)
        sim.slots[1] = InventorySlot(ItemId.HERBAL_TEA, 1)
        sim.selectedHotbarIndex = 0
        sim.hunger = 10f
        sim.health = 10f
        sim.stamina = 40f
        val startClock = sim.worldElapsedSeconds

        sim.progressionAndLootSystem.handleEquipOrUseSlot(0)
        assertTrue("Murky water should apply brief poison warning timer", sim.poisonTimer > 0f)
        assertTrue("Drinking should advance CDDA clock", sim.worldElapsedSeconds > startClock)

        sim.progressionAndLootSystem.handleEquipOrUseSlot(1)
        assertTrue("Herbal tea should restore stamina", sim.stamina > 40f)
        assertTrue("Herbal tea should grant Food Handling XP", sim.skills.getXp(SkillId.FOOD_HANDLING) > 0)
    }
}
