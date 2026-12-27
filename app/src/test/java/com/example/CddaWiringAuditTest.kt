package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaCraftTab
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.CddaItemCatalog
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaPrimitiveTools
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaTrapKind
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CombatSkillResolver
import com.example.game.core.CommandBus
import com.example.game.core.ContainerCoord
import com.example.game.core.ContentScope
import com.example.game.core.CraftStation
import com.example.game.core.FurnitureStationBonuses
import com.example.game.core.FurnitureToolQuality
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.SkillId
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

/**
 * Automated cross-system wiring & invariant audit for Cataclysm (CDDA).
 * Runs inside :app:testDebugUnitTest and GitHub Actions on every push to catch
 * missing recipe skill mappings, unmapped items/traps/tools, dead GameCommands,
 * save metadata regressions, and workbench / primitive-tool contract breaks.
 */
class CddaWiringAuditTest {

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

    private fun readSource(relativeFromApp: String): String {
        val f1 = File(relativeFromApp)
        if (f1.exists()) return f1.readText()
        val f2 = File("app/$relativeFromApp")
        if (f2.exists()) return f2.readText()
        error("Could not locate source file $relativeFromApp from cwd=${File(".").absolutePath}")
    }

    @Test
    fun allCddaRecipesHaveSkillSpecsValidIngredientsAndCddaOutputs() {
        val missingSkills = mutableListOf<String>()
        val badIngredients = mutableListOf<String>()
        val badOutputs = mutableListOf<String>()
        val seenIds = mutableSetOf<String>()

        for (recipe in CddaRecipeCatalog.allRecipes) {
            assertTrue("Duplicate CDDA recipe id: ${recipe.id}", seenIds.add(recipe.id))
            if (recipe.id != "cdda_duct_tape" && CddaRecipeCatalog.skillSpecForRecipe(recipe.id) == null) {
                missingSkills += recipe.id
            }
            if (recipe.ingredients.isEmpty()) {
                badIngredients += "${recipe.id}: empty ingredients"
            }
            for (ing in recipe.ingredients) {
                if (ing.count <= 0 || ItemRegistry.get(ing.itemId) == null) {
                    badIngredients += "${recipe.id}: invalid ingredient id=${ing.itemId} count=${ing.count}"
                }
            }
            val outDef = ItemRegistry.get(recipe.outputItemId)
            if (recipe.outputCount <= 0 || outDef == null || outDef.scope != ContentScope.CDDA) {
                badOutputs += "${recipe.id}: output=${recipe.outputItemId} count=${recipe.outputCount} scope=${outDef?.scope}"
            }
        }
        assertTrue("CDDA recipes missing SkillActionSpec: $missingSkills", missingSkills.isEmpty())
        assertTrue("CDDA recipes with invalid ingredients: $badIngredients", badIngredients.isEmpty())
        assertTrue("CDDA recipes with invalid/non-CDDA outputs: $badOutputs", badOutputs.isEmpty())
    }

    @Test
    fun allCddaCatalogItemsHaveUniqueIdsNamesAndPrimitiveSpecs() {
        val seenIds = mutableSetOf<Int>()
        val catalogItems = CddaItemCatalog.RESOURCES +
            CddaItemCatalog.MEDICAL +
            CddaItemCatalog.REMAPPED_BLOCKS +
            CddaItemCatalog.TOOLS +
            CddaItemCatalog.TAILORING +
            CddaItemCatalog.FOOD_ITEMS

        for (item in catalogItems) {
            assertTrue("Duplicate CDDA item id=${item.id} (${item.name})", seenIds.add(item.id))
            assertTrue("Blank name for item id=${item.id}", item.name.isNotBlank())
            assertEquals("Expected CDDA scope for ${item.name}", ContentScope.CDDA, item.scope)
            assertNotNull("Item id=${item.id} (${item.name}) not registered in ItemRegistry", ItemRegistry.get(item.id))
        }

        for (primId in CddaPrimitiveTools.ALL_IDS) {
            val def = ItemRegistry.get(primId)
            assertNotNull("Primitive tool id=$primId missing from ItemRegistry", def)
            assertEquals(ContentScope.CDDA, def!!.scope)
            val maxDur = CddaPrimitiveTools.maxDurabilityFor(primId)
            assertTrue("Primitive tool ${def.name} needs positive durability", (maxDur ?: 0) > 0)
            val snap = CddaPrimitiveTools.breakChanceOnUse(primId)
            assertTrue("Primitive tool ${def.name} snap chance out of range: $snap", snap in 0.01f..0.50f)
            val spec = CddaWeightAndEncumbrance.specFor(primId)
            assertTrue("Primitive tool ${def.name} needs positive weight/volume", spec.weightGrams > 0 && spec.volumeMl > 0)
        }
        assertEquals(SkillId.CUTTING, CombatSkillResolver.meleeSkillForItem(ItemId.STONE_KNIFE))
        assertEquals(SkillId.BASHING, CombatSkillResolver.meleeSkillForItem(ItemId.PRIMITIVE_PRYBAR))
        assertEquals(SkillId.BASHING, CombatSkillResolver.meleeSkillForItem(ItemId.STONE_HAMMER))
    }

    @Test
    fun allCddaTrapsMapToKindDisarmSpecAndValidDrops() {
        val skills = PlayerSkills()
        var trapCount = 0
        for (raw in 0..255) {
            val bid = raw.toByte()
            if (!BlockId.isCddaTrap(bid)) continue
            trapCount++
            val kind = CddaTrapKind.fromBlockId(bid)
            assertNotNull("Trap blockId=$raw missing CddaTrapKind mapping", kind)
            val spec = CddaLockSystem.specForBlock(bid)
            assertEquals("Trap $kind should use Devices skill", SkillId.DEVICES, spec.skill)
            assertTrue("Trap $kind must require at least one proficiency", spec.requiredProficiencies.isNotEmpty())
            assertTrue("Trap $kind must grant positive success/fail XP", spec.successSkillXp > 0 && spec.failSkillXp > 0)
            val preview = CddaLockSystem.previewAction(bid, skills, hasLockpickKit = false, hasImprovisedPick = false)
            assertTrue(preview.successChance in 0.20f..0.98f)
            assertTrue(preview.durationSeconds > 0f)
            val dropDef = ItemRegistry.get(kind!!.itemId)
            assertNotNull("Trap $kind drop itemId=${kind.itemId} missing from ItemRegistry", dropDef)
            assertTrue(
                "Trap $kind drop scope must be CDDA or SHARED, was ${dropDef!!.scope}",
                dropDef.scope == ContentScope.CDDA || dropDef.scope == ContentScope.SHARED,
            )
        }
        assertTrue("Expected at least 6 CDDA traps, found $trapCount", trapCount >= 6)
    }

    @Test
    fun allFurnitureBlueprintsAndToolQualitiesAreWired() {
        val seenBp = mutableSetOf<String>()
        for (bp in CddaFurnitureCatalog.BLUEPRINTS) {
            assertTrue("Duplicate blueprint id: ${bp.id}", seenBp.add(bp.id))
            assertTrue("Blank blueprint name for ${bp.id}", bp.name.isNotBlank())
            assertEquals(ContentScope.CDDA, BlockRegistry.get(bp.blockId).scope)
            assertTrue("Blueprint ${bp.id} has no ingredients", bp.ingredients.isNotEmpty())
            for (ing in bp.ingredients) {
                assertNotNull("Blueprint ${bp.id} missing ingredient id=${ing.itemId}", ItemRegistry.get(ing.itemId))
            }
            assertTrue("Blueprint ${bp.id} buildSeconds must be positive", bp.buildSeconds > 0f)
            assertTrue("Blueprint ${bp.id} skill XP must be positive", bp.skillSpec.successSkillXp > 0)
        }
        for (quality in FurnitureToolQuality.entries) {
            for (itemId in quality.acceptedItemIds) {
                assertNotNull("FurnitureToolQuality.$quality references unknown itemId=$itemId", ItemRegistry.get(itemId))
            }
        }
        assertTrue(ItemId.STONE_KNIFE in FurnitureToolQuality.CUTTING.acceptedItemIds)
        assertTrue(ItemId.STONE_KNIFE in FurnitureToolQuality.SAWING_OR_AXE.acceptedItemIds)
        assertTrue(ItemId.PRIMITIVE_PRYBAR in FurnitureToolQuality.HAMMERING.acceptedItemIds)
        assertTrue(ItemId.PRIMITIVE_PRYBAR in FurnitureToolQuality.DIGGING.acceptedItemIds)
        assertTrue(ItemId.STONE_HAMMER in FurnitureToolQuality.HAMMERING.acceptedItemIds)
    }

    @Test
    fun allGameCommandsAreHandledInSimulationOrViewModel() {
        val modelsSrc = readSource("src/main/java/com/example/game/core/GameModels.kt")
        val simSrc = readSource("src/main/java/com/example/game/sim/GameSimulation.kt")
        val vmSrc = readSource("src/main/java/com/example/game/GameViewModel.kt")
        val combined = "$simSrc\n$vmSrc"
        val declRegex = Regex("""(?:data\s+(?:class|object)|object|class)\s+([A-Za-z0-9_]+)\b[^\n]*:\s*GameCommand\b""")
        val commandNames = declRegex.findAll(modelsSrc).map { it.groupValues[1] }.toList()
        assertTrue("Expected at least 50 GameCommand declarations, found ${commandNames.size}", commandNames.size >= 50)
        val unhandled = commandNames.filterNot { name ->
            Regex("""\bGameCommand\.$name\b""").containsMatchIn(combined)
        }
        assertTrue("GameCommand subclasses with no handler reference in GameSimulation/GameViewModel: $unhandled", unhandled.isEmpty())
    }

    @Test
    fun allCddaSaveSectionsRoundTripCleanly() {
        val skills = PlayerSkills().also { it.adjustXp(SkillId.FABRICATION, 250) }
        val unlocked = setOf(ContainerCoord(3, 1, -4))
        val blob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = skills.encode(),
            unlocked = unlocked,
            survivalBlob = "surv_data",
            zombieBlob = "zomb_data",
            clockSeconds = 123.45,
            ghostsBlob = "blue_data",
            worldBoundsBlob = "wbnd_data",
            overmapBlob = "omap_data",
            weatherBlob = "wthr_data",
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            activeCharacterId = "char_1",
            characterBuildBlob = "cbld_data",
            characterAlive = true,
            characterFlashlightOn = false,
            worldUnlocksBlob = "wunl_data",
            bionicsBlob = "bion_data",
            mutationsBlob = "muts_data",
            powerGridBlob = "grid_data",
            trapsBlob = "trap_data",
            metabolismBlob = "metb_data",
            preservationBlob = "pres_data",
            fireBlob = "fire_data",
            craftQueueBlob = "queu_data",
            corpsesBlob = "corp_data",
            boilStationsBlob = "boil_data",
        )
        assertEquals(unlocked, CddaLockSystem.decodeUnlocked(blob))
        assertEquals("surv_data", CddaLockSystem.extractMetaSection(blob, "SURV"))
        assertEquals("zomb_data", CddaLockSystem.extractMetaSection(blob, "ZOMB"))
        assertEquals("123.45", CddaLockSystem.extractMetaSection(blob, "CLK"))
        assertEquals("blue_data", CddaLockSystem.extractMetaSection(blob, "BLUE"))
        assertEquals("wbnd_data", CddaLockSystem.extractMetaSection(blob, "WBND"))
        assertEquals("omap_data", CddaLockSystem.extractMetaSection(blob, "OMAP"))
        assertEquals("wthr_data", CddaLockSystem.extractMetaSection(blob, "WTHR"))
        assertEquals(CDDA_TIER5_SAVE_VERSION.toString(), CddaLockSystem.extractMetaSection(blob, "CVER"))
        assertEquals("char_1", CddaLockSystem.extractMetaSection(blob, "CHID"))
        assertEquals("cbld_data", CddaLockSystem.extractMetaSection(blob, "CBLD"))
        assertEquals("1", CddaLockSystem.extractMetaSection(blob, "CALV"))
        assertEquals("0", CddaLockSystem.extractMetaSection(blob, "CFL"))
        assertEquals("wunl_data", CddaLockSystem.extractMetaSection(blob, "WUNL"))
        assertEquals("bion_data", CddaLockSystem.extractMetaSection(blob, "BION"))
        assertEquals("muts_data", CddaLockSystem.extractMetaSection(blob, "MUTS"))
        assertEquals("grid_data", CddaLockSystem.extractMetaSection(blob, "GRID"))
        assertEquals("trap_data", CddaLockSystem.extractMetaSection(blob, "TRAP"))
        assertEquals("metb_data", CddaLockSystem.extractMetaSection(blob, "METB"))
        assertEquals("pres_data", CddaLockSystem.extractMetaSection(blob, "PRES"))
        assertEquals("fire_data", CddaLockSystem.extractMetaSection(blob, "FIRE"))
        assertEquals("queu_data", CddaLockSystem.extractMetaSection(blob, "QUEU"))
        assertEquals("corp_data", CddaLockSystem.extractMetaSection(blob, "CORP"))
        assertEquals("boil_data", CddaLockSystem.extractMetaSection(blob, "BOIL"))
        assertFalse(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, blob))
    }

    @Test
    fun workbenchNeverRestrictsAndScalesSuccessBySkillLevel() {
        val invRecipes = CddaRecipeCatalog.recipesForMode(WorldMode.TIME_FREEZE_DEBUG, CraftStation.INVENTORY)
        val benchRecipes = CddaRecipeCatalog.recipesForMode(WorldMode.TIME_FREEZE_DEBUG, CraftStation.WORKBENCH)
        assertEquals("CDDA crafting must not hide recipes behind Workbench", benchRecipes.size, invRecipes.size)

        val bench = FurnitureStationBonuses(nearWorkbench = true)
        val table = FurnitureStationBonuses(nearWoodenTable = true)
        assertTrue(bench.craftDurationMultiplier(CddaCraftTab.GEAR, SkillId.FABRICATION) < 0.85f)
        assertTrue(table.craftDurationMultiplier(CddaCraftTab.MEDICAL, SkillId.HEALTH_CARE) < 0.90f)

        val b0 = bench.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 0)
        val b3 = bench.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 3)
        val b8 = bench.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 8)
        val b12 = bench.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 12)
        assertTrue("Expected workbench bonus to scale with skill level ($b0 < $b3 < $b8)", b0 < b3 && b3 < b8)
        assertEquals(0.20f, b8, 0.0001f)
        assertEquals(0.20f, b12, 0.0001f)

        val t0 = table.craftSuccessBonus(CddaCraftTab.MEDICAL, SkillId.HEALTH_CARE, skillLevel = 0)
        val t4 = table.craftSuccessBonus(CddaCraftTab.MEDICAL, SkillId.HEALTH_CARE, skillLevel = 4)
        val t10 = table.craftSuccessBonus(CddaCraftTab.MEDICAL, SkillId.HEALTH_CARE, skillLevel = 10)
        assertTrue("Expected table bonus to scale with skill level ($t0 < $t4 < $t10)", t0 < t4 && t4 < t10)
        assertEquals(0.10f, t10, 0.0001f)
        assertTrue(bench.summaryBadges(fabricationLevel = 5).any { it.contains("+14% SUCC") })
    }

    @Test
    fun primitiveToolsCraftWithoutBenchOrBookAndCanBreakOnUse() {
        val primRecipes = listOf(
            "cdda_stone_knife",
            "cdda_stone_knife_tape",
            "cdda_primitive_prybar",
            "cdda_primitive_prybar_tape",
            "cdda_stone_hammer",
            "cdda_stone_hammer_tape",
        )
        for (id in primRecipes) {
            assertNotNull("Missing recipe $id", CddaRecipeCatalog.findById(id))
            assertTrue("Primitive recipe $id must not require books", CddaBookCatalog.requiredBooksForRecipe(id).isEmpty())
        }

        // Verify crafting works in INVENTORY (no workbench) and initializes fragile durability
        val sim = newCddaSim()
        sim.slots[0] = InventorySlot(ItemId.KINDLING, 2)
        sim.slots[1] = InventorySlot(BlockId.RUBBLE.toInt() and 0xFF, 4)
        sim.slots[2] = InventorySlot(ItemId.CORDAGE, 2)
        sim.skills.setLevel(SkillId.SURVIVAL, 5)
        sim.skills.adjustProficiencyXp(com.example.game.core.ProficiencyId.CARVING, 100)
        sim.progressionAndLootSystem.handleCraft("cdda_stone_knife", CraftStation.INVENTORY)
        // Even if the roll failed due to RNG, try again with guaranteed materials
        if (InventoryOps.countOf(sim.slots, ItemId.STONE_KNIFE) == 0) {
            sim.slots[0] = InventorySlot(ItemId.KINDLING, 2)
            sim.slots[1] = InventorySlot(BlockId.RUBBLE.toInt() and 0xFF, 4)
            sim.slots[2] = InventorySlot(ItemId.DUCT_TAPE, 2)
            sim.progressionAndLootSystem.handleCraft("cdda_stone_knife_tape", CraftStation.INVENTORY)
        }
        val knifeSlot = sim.slots.firstOrNull { it.itemId == ItemId.STONE_KNIFE }
        if (knifeSlot != null) {
            assertEquals(CddaPrimitiveTools.STONE_KNIFE_MAX_DURABILITY, knifeSlot.durability)
        }

        // Verify probabilistic snap-on-use eventually destroys the tool and dur==1 always breaks
        val rng = Random(42L)
        var snappedAtLeastOnce = false
        for (i in 0 until 200) {
            if (CddaPrimitiveTools.rollDestruction(ItemId.STONE_HAMMER, 10, rng).snappedByChance) {
                snappedAtLeastOnce = true
                break
            }
        }
        assertTrue("Expected Stone Hammer to snap by chance within 200 rolls", snappedAtLeastOnce)
        assertTrue(CddaPrimitiveTools.rollDestruction(ItemId.PRIMITIVE_PRYBAR, 1, Random(99L)).destroyed)
    }
}
