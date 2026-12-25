package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaLootTables
import com.example.game.core.CommandBus
import com.example.game.core.ContentScope
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.SaveSnapshot
import com.example.game.core.SkillId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.data.WorldBackupCodec
import com.example.game.sim.BlockMechanics
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaToolsAndSkillsTest {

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
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = 551122L)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun simpleWoodenFurnitureAllowsBareHandsWhileStructuralBlocksRequireTools() {
        for (furniture in listOf(BlockId.SUPPLY_CRATE, BlockId.STORE_SHELF, BlockId.PARK_BENCH)) {
            val def = BlockRegistry.get(furniture)
            assertNull("Expected $furniture to allow bare hands", BlockMechanics.toolFailureReason(def, ToolType.NONE, ToolTier.HAND))
        }
        val brick = BlockRegistry.get(BlockId.URBAN_BRICK)
        assertTrue(BlockMechanics.toolFailureReason(brick, ToolType.NONE, ToolTier.HAND)!!.contains("Need"))
        assertTrue(BlockMechanics.toolFailureReason(brick, ToolType.AXE, ToolTier.IRON)!!.contains("Wrong tool type"))
        assertTrue(BlockMechanics.toolFailureReason(brick, ToolType.PICKAXE, ToolTier.WOOD)!!.contains("Tool too weak"))
        assertNull(BlockMechanics.toolFailureReason(brick, ToolType.PICKAXE, ToolTier.IRON))

        val barricade = BlockRegistry.get(BlockId.PLYWOOD_BARRICADE)
        assertTrue(BlockMechanics.toolFailureReason(barricade, ToolType.PICKAXE, ToolTier.IRON)!!.contains("Wrong tool type"))
        assertNull(BlockMechanics.toolFailureReason(barricade, ToolType.AXE, ToolTier.STONE))

        val asphalt = BlockRegistry.get(BlockId.ASPHALT)
        assertTrue(BlockMechanics.toolFailureReason(asphalt, ToolType.PICKAXE, ToolTier.STONE)!!.contains("Tool too weak"))
        assertNull(BlockMechanics.toolFailureReason(asphalt, ToolType.PICKAXE, ToolTier.IRON))
    }

    @Test
    fun wrongToolCapsCrackAnimationAtFirstCoupleFramesAndProtectsBlock() {
        val sim = newCddaSim()
        val spX = kotlin.math.floor(sim.world.spawnX).toInt()
        val spY = kotlin.math.floor(sim.world.spawnY).toInt()
        val spZ = kotlin.math.floor(sim.world.spawnZ).toInt()
        val tx = spX
        val ty = spY + 1
        val tz = spZ - 2
        sim.world.setBlock(tx, ty, tz, BlockId.PLYWOOD_BARRICADE)
        sim.playerX = sim.world.spawnX
        sim.playerY = sim.world.spawnY
        sim.playerZ = sim.world.spawnZ
        sim.yaw = 0f
        sim.pitch = 0f
        // Hold Crowbar (Iron Pickaxe) which is wrong tool type for Plywood Barricade (requires Axe/Hatchet)
        sim.selectedHotbarIndex = 0
        assertEquals(ItemId.CROWBAR, sim.slots[0].itemId)

        sim.input.isMining = true
        repeat(60) {
            sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        }
        assertTrue("Expected crack animation locked <= 0.18f, got ${sim.breakProgress}", sim.breakProgress <= 0.1801f)
        assertEquals("Barricade must not break with wrong tool", BlockId.PLYWOOD_BARRICADE, sim.world.getBlock(tx, ty, tz))
        assertNotNull("Expected player feedback toast", sim.currentToast)
        assertTrue(
            "Expected wrong-tool toast message, got: ${sim.currentToast!!.message}",
            sim.currentToast!!.message.contains("Wrong tool type"),
        )
    }

    @Test
    fun everyCddaBlockDropsRelevantCddaCraftingMaterials() {
        val allCddaBlocks = listOf(
            BlockId.ASPHALT, BlockId.ASPHALT_STRIPE, BlockId.SIDEWALK,
            BlockId.URBAN_BRICK, BlockId.DRYWALL, BlockId.CORRUGATED_STEEL,
            BlockId.CINDER_BLOCK, BlockId.PLYWOOD_BARRICADE, BlockId.CRACKED_GLASS,
            BlockId.INDUSTRIAL_FLOOR, BlockId.DEAD_TURF, BlockId.RUBBLE,
            BlockId.COMMERCIAL_AWNING, BlockId.CHAINLINK_FENCE, BlockId.SUPPLY_CRATE,
            BlockId.METAL_LOCKER, BlockId.STORE_SHELF, BlockId.TOOL_BIN,
            BlockId.PARK_BENCH, BlockId.SCRAP_PANEL,
        )
        val rng = Random(42L)
        for (blockId in allCddaBlocks) {
            val drops = CddaLootTables.dismantleDropsFor(blockId, rng)
            assertTrue("Expected crafting drops for block $blockId", drops.isNotEmpty())
            for (d in drops) {
                val def = ItemRegistry.get(d.itemId)
                assertNotNull("Missing ItemDef for drop ${d.itemId} from block $blockId", def)
                assertEquals(
                    "Block $blockId dropped non-CDDA item ${def!!.name} (${def.scope})",
                    ContentScope.CDDA,
                    def.scope,
                )
            }
        }
        assertEquals(ContentScope.CDDA, ItemRegistry.get(ItemId.SCRAP_AXE)?.scope)
        assertEquals(ContentScope.CDDA, ItemRegistry.get(ItemId.SCRAP_SHOVEL)?.scope)
    }

    @Test
    fun fabricationAndProficienciesPersistAndAwardPositiveXpOnSuccessAndFailure() {
        val skills = PlayerSkills()
        assertEquals(0, skills.getXp(SkillId.FABRICATION))
        assertEquals(0, skills.getLevel(SkillId.FABRICATION))
        assertEquals(0, skills.getProficiencyXp(com.example.game.core.ProficiencyId.BASIC_CARPENTRY))

        // Negative delta is clamped safely (standing rule: skills never drop on failure)
        val noDrop = skills.adjustXp(SkillId.FABRICATION, -25)
        assertEquals(0, noDrop.newXp)
        assertEquals(0, noDrop.delta)

        // Gain Fabrication XP past Lv.1 + partial Basic Carpentry mastery
        val up = skills.adjustXp(SkillId.FABRICATION, 120)
        assertTrue(up.leveledUp)
        assertEquals(1, skills.getLevel(SkillId.FABRICATION))
        val profUp = skills.adjustProficiencyXp(com.example.game.core.ProficiencyId.BASIC_CARPENTRY, 45)
        assertEquals(45, profUp.newXp)
        assertTrue(!profUp.newlyMastered)

        // Round-trip through s:/p: CSV and WorldBackupCodec
        val meta = WorldMetaData(
            worldMode = WorldMode.TIME_FREEZE_DEBUG,
            worldSeed = 551122L,
            skillsBlob = skills.encode(),
        )
        val snap = SaveSnapshot(
            meta = meta,
            chunks = emptyArray(),
            slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
            bossProgress = emptyList(),
        )
        val decoded = WorldBackupCodec.decode(WorldBackupCodec.encode(snap))
        val restored = PlayerSkills().also { it.decode(decoded.payload.meta.skillsBlob) }
        assertEquals(120, restored.getXp(SkillId.FABRICATION))
        assertEquals(45, restored.getProficiencyXp(com.example.game.core.ProficiencyId.BASIC_CARPENTRY))
        assertEquals(0, restored.getProficiencyXp(com.example.game.core.ProficiencyId.METALWORKING))

        // Failed wood dismantle attempt gives smaller positive XP gain (never lowers skill)
        val simFail = newCddaSim()
        simFail.world.setBlock(3, 1, -3, BlockId.PLYWOOD_BARRICADE)
        simFail.selectedHotbarIndex = 0 // Crowbar (wrong tool for barricade)
        simFail.worldInteractionSystem.finishBreakBlock(3, 1, -3, BlockId.PLYWOOD_BARRICADE)
        val failXp = simFail.skills.getXp(SkillId.FABRICATION)
        val failProfXp = simFail.skills.getProficiencyXp(com.example.game.core.ProficiencyId.BASIC_CARPENTRY)
        assertTrue("Expected positive Fabrication XP on failed attempt, got $failXp", failXp > 0)
        assertTrue("Expected positive Basic Carpentry XP on failed attempt, got $failProfXp", failProfXp > 0)

        // Successful wood dismantle gives higher XP gain than failed attempt
        val simOk = newCddaSim()
        simOk.selectedHotbarIndex = 6 // Bandage (hand-equivalent allowed for simple crate)
        simOk.world.setBlock(3, 1, -3, BlockId.SUPPLY_CRATE)
        val dropsBefore = simOk.drops.size
        simOk.worldInteractionSystem.finishBreakBlock(3, 1, -3, BlockId.SUPPLY_CRATE)
        val okXp = simOk.skills.getXp(SkillId.FABRICATION)
        val okProfXp = simOk.skills.getProficiencyXp(com.example.game.core.ProficiencyId.BASIC_CARPENTRY)
        assertTrue("Expected higher Fabrication XP on success ($okXp) than failure ($failXp)", okXp > failXp)
        assertTrue("Expected higher proficiency XP on success ($okProfXp) than failure ($failProfXp)", okProfXp > failProfXp)
        assertTrue("Expected crate loot + crafting material drops", simOk.drops.size > dropsBefore)
    }

    @Test
    fun missingProficiencyAddsDelayWasteRiskAndRetentionScalesWithMastery() {
        val spec = com.example.game.core.CddaRecipeCatalog.skillSpecForRecipe("cdda_barricade")!!
        val novice = PlayerSkills()
        val master = PlayerSkills().also {
            it.adjustXp(SkillId.FABRICATION, 500) // Lv.5
            it.adjustProficiencyXp(com.example.game.core.ProficiencyId.BASIC_CARPENTRY, 100) // Mastered
        }

        val novicePreview = com.example.game.core.SkillActionResolver.preview(spec, novice)
        val masterPreview = com.example.game.core.SkillActionResolver.preview(spec, master)

        assertTrue("Novice missing proficiency should have craft delay", novicePreview.delaySeconds > 0f)
        assertTrue("Novice missing proficiency should have waste risk", novicePreview.extraWasteChance > 0f)
        assertEquals(0f, masterPreview.delaySeconds, 0.001f)
        assertEquals(0f, masterPreview.extraWasteChance, 0.001f)
        assertTrue("Master odds (${masterPreview.successChance}) > novice (${novicePreview.successChance})", masterPreview.successChance > novicePreview.successChance)
        assertTrue("Master retention (${masterPreview.retentionRate}) > novice (${novicePreview.retentionRate})", masterPreview.retentionRate > novicePreview.retentionRate)

        // Timed craft starts when proficiency is missing and cancelling refunds all ingredients
        val sim = newCddaSim()
        InventoryOps.addItem(sim.slots, ItemId.WOOD_PLANK, 2)
        InventoryOps.addItem(sim.slots, ItemId.NAILS, 4)
        val planksBefore = InventoryOps.countOf(sim.slots, ItemId.WOOD_PLANK)
        val nailsBefore = InventoryOps.countOf(sim.slots, ItemId.NAILS)

        sim.progressionAndLootSystem.handleCraft("cdda_barricade")
        assertNotNull("Expected active timed craft when Basic Carpentry is missing", sim.activeCraft)
        assertEquals(planksBefore - 2, InventoryOps.countOf(sim.slots, ItemId.WOOD_PLANK))
        assertEquals(nailsBefore - 4, InventoryOps.countOf(sim.slots, ItemId.NAILS))

        sim.progressionAndLootSystem.handleCancelCraft()
        assertNull("Expected active craft cleared after cancel", sim.activeCraft)
        assertEquals(planksBefore, InventoryOps.countOf(sim.slots, ItemId.WOOD_PLANK))
        assertEquals(nailsBefore, InventoryOps.countOf(sim.slots, ItemId.NAILS))
    }

    @Test
    fun phase1SkillsItemsHealingAndPersistenceWorkEndToEnd() {
        // Verify all 6 new Phase 1 items are registered with CDDA scope
        for (id in listOf(
            ItemId.BROKEN_ELECTRONICS,
            ItemId.CIRCUIT_BOARD,
            ItemId.WILD_HERBS,
            ItemId.KINDLING,
            ItemId.HERBAL_POULTICE,
            ItemId.TINDER_BUNDLE,
        )) {
            val def = ItemRegistry.get(id)
            assertNotNull("Expected ItemDef for $id", def)
            assertEquals("Expected CDDA scope for ${def!!.name}", ContentScope.CDDA, def.scope)
        }

        // Verify all 4 Phase 1 skills & 9 proficiencies round-trip through s:/p: CSV
        val ps = PlayerSkills()
        ps.adjustXp(SkillId.FABRICATION, 110)
        ps.adjustXp(SkillId.ELECTRONICS, 240)
        ps.adjustXp(SkillId.HEALTH_CARE, 330)
        ps.adjustXp(SkillId.SURVIVAL, 85)
        ps.adjustProficiencyXp(com.example.game.core.ProficiencyId.WIRING, 60)
        ps.adjustProficiencyXp(com.example.game.core.ProficiencyId.WOUND_CARE, 100)
        ps.adjustProficiencyXp(com.example.game.core.ProficiencyId.FORAGING, 40)

        val restored = PlayerSkills().also { it.decode(ps.encode()) }
        assertEquals(110, restored.getXp(SkillId.FABRICATION))
        assertEquals(240, restored.getXp(SkillId.ELECTRONICS))
        assertEquals(330, restored.getXp(SkillId.HEALTH_CARE))
        assertEquals(85, restored.getXp(SkillId.SURVIVAL))
        assertEquals(60, restored.getProficiencyXp(com.example.game.core.ProficiencyId.WIRING))
        assertTrue(restored.isMastered(com.example.game.core.ProficiencyId.WOUND_CARE))
        assertEquals(40, restored.getProficiencyXp(com.example.game.core.ProficiencyId.FORAGING))

        // Health Care scaling increases healing amount and awards positive use XP
        val sim = newCddaSim()
        val bandageDef = ItemRegistry.get(ItemId.BANDAGE)!!
        sim.slots[8] = InventorySlot(ItemId.BANDAGE, 2)
        sim.health = 8f
        sim.progressionAndLootSystem.handleEquipOrUseSlot(8)
        val noviceHealed = sim.health - 8f
        val hcXpAfterFirst = sim.skills.getXp(SkillId.HEALTH_CARE)
        val wcXpAfterFirst = sim.skills.getProficiencyXp(com.example.game.core.ProficiencyId.WOUND_CARE)
        assertTrue("Expected positive Health Care XP on bandage use", hcXpAfterFirst > 0)
        assertTrue("Expected positive Wound Care XP on bandage use", wcXpAfterFirst > 0)
        assertEquals(bandageDef.healAmount, noviceHealed, 0.05f)

        // With higher Health Care + mastered Wound Care, healing must strictly exceed base heal
        sim.skills.adjustXp(SkillId.HEALTH_CARE, 500)
        sim.skills.adjustProficiencyXp(com.example.game.core.ProficiencyId.WOUND_CARE, 100)
        sim.health = 5f
        sim.progressionAndLootSystem.handleEquipOrUseSlot(8)
        val masterHealed = sim.health - 5f
        assertTrue("Expected scaled healing ($masterHealed) > base ($noviceHealed)", masterHealed > noviceHealed + 1f)

        // Foraging dead turf grants Survival + Foraging XP
        sim.selectedHotbarIndex = 6 // hand-equivalent allowed on DEAD_TURF
        sim.world.setBlock(4, 1, -4, BlockId.DEAD_TURF)
        sim.worldInteractionSystem.finishBreakBlock(4, 1, -4, BlockId.DEAD_TURF)
        assertTrue("Expected Survival XP from breaking turf", sim.skills.getXp(SkillId.SURVIVAL) > 0)
        assertTrue("Expected Foraging XP from breaking turf", sim.skills.getProficiencyXp(com.example.game.core.ProficiencyId.FORAGING) > 0)
    }
}
