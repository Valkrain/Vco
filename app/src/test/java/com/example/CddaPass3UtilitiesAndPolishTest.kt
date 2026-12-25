package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CommandBus
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.render.DynamicVoxelBatch
import com.example.game.render.ScavengerItemMeshes
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CddaPass3UtilitiesAndPolishTest {

    private fun newCddaSim(onHud: (HudSnapshot) -> Unit = {}): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = onHud,
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun signalRadioRequiresBatteryScansZombiesAndWorksFromHotbarAndPack() {
        var lastHud: HudSnapshot? = null
        val sim = newCddaSim { lastHud = it }
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.zombies.add(
            ZombieEntityState(
                id = 701,
                variant = ZombieVariant.SHAMBLER,
                x = sim.playerX + 12f,
                y = sim.playerY,
                z = sim.playerZ,
            ),
        )

        // Low battery rejects without consuming or awarding XP
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(ItemId.SIGNAL_RADIO, 1, durability = 10)
        val xpBefore = sim.skills.getXp(SkillId.ELECTRONICS)
        assertTrue(sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.SIGNAL_RADIO))
        assertEquals(10, sim.slots[0].durability)
        assertEquals(xpBefore, sim.skills.getXp(SkillId.ELECTRONICS))
        assertTrue(lastHud?.toast?.message?.contains("battery low", ignoreCase = true) == true)

        // Charged radio deducts 15 battery, reports hostile count, spawns shockwave, awards XP
        sim.slots[0] = InventorySlot(ItemId.SIGNAL_RADIO, 1, durability = 60)
        val shockBefore = sim.shockwaves.size
        assertTrue(sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.SIGNAL_RADIO))
        assertEquals(45, sim.slots[0].durability)
        assertTrue(sim.shockwaves.size > shockBefore)
        assertTrue(sim.skills.getXp(SkillId.ELECTRONICS) > xpBefore)
        assertTrue(sim.skills.getProficiencyXp(ProficiencyId.WIRING) > 0)
        assertTrue(
            "Expected hostile scan report, got: ${lastHud?.toast?.message}",
            lastHud?.toast?.message?.contains("1 hostile") == true,
        )

        // Also usable directly from a Pack slot (> 8)
        sim.slots[12] = InventorySlot(ItemId.SIGNAL_RADIO, 1, durability = 30)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(12)
        assertEquals(15, sim.slots[12].durability)
    }

    @Test
    fun campFlareConsumesChargeEmitsDecoyNoiseAheadAndGrantsXp() {
        val sim = newCddaSim()
        sim.yaw = 0f // facing -Z (sin(0)=0, -cos(0)=-1)
        sim.zombieAndStealthSystem.zombies.clear()
        // Place a zombie near the flare landing zone (playerZ - 9) so decoy noise alerts it
        val decoyZ = sim.playerZ - 9f
        val zombie = ZombieEntityState(
            id = 702,
            variant = ZombieVariant.SHAMBLER,
            x = sim.playerX + 2f,
            y = sim.playerY,
            z = decoyZ - 2f,
            aiState = ZombieAiState.IDLE,
        )
        sim.zombieAndStealthSystem.zombies.add(zombie)
        sim.cddaSurvival.weariness = 20f

        sim.selectedHotbarIndex = 1
        sim.slots[1] = InventorySlot(ItemId.CAMP_FLARE, 2)
        val survBefore = sim.skills.getXp(SkillId.SURVIVAL)
        val throwBefore = sim.skills.getXp(SkillId.THROWING)
        val shockBefore = sim.shockwaves.size

        assertTrue(sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.CAMP_FLARE))
        assertEquals(1, sim.slots[1].count)
        assertTrue(sim.shockwaves.size > shockBefore)
        assertTrue(sim.cddaSurvival.weariness < 20f)
        assertTrue(sim.skills.getXp(SkillId.SURVIVAL) > survBefore)
        assertTrue(sim.skills.getXp(SkillId.THROWING) > throwBefore)

        // Step zombie AI briefly so it reacts to the 68 dB decoy noise pulse
        zombie.senseCooldown = 0f
        sim.zombieAndStealthSystem.update(0.1f)
        assertEquals(ZombieAiState.INVESTIGATING, zombie.aiState)
        assertTrue(
            "Zombie should investigate near flare Z ($decoyZ), got ${zombie.targetZ}",
            abs(zombie.targetZ - decoyZ) < 1.5f,
        )
    }

    @Test
    fun repairKitRepairsMostDamagedToolAndIgnoresLoadedGearDurability() {
        val sim = newCddaSim()
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()

        // Loaded firearm & flashlight have partial durability representing ammo/battery — must NOT be repaired
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 3)
        sim.slots[1] = InventorySlot(ItemId.FLASHLIGHT, 1, durability = 25)
        sim.slots[2] = InventorySlot(ItemId.REPAIR_KIT, 2)

        // With no worn tools, Repair Kit should reject without consuming itself
        sim.progressionAndLootSystem.handleEquipOrUseSlot(2)
        assertEquals(2, sim.slots[2].count)
        assertEquals(3, sim.slots[0].durability)
        assertEquals(25, sim.slots[1].durability)

        // Add two worn tools: Crowbar (20% left) and Combat Knife (60% left); kit should repair the worse one
        val crowbarMax = ItemRegistry.get(ItemId.CROWBAR)!!.toolTier.durability
        val knifeMax = ItemRegistry.get(ItemId.COMBAT_KNIFE)!!.toolTier.durability
        val crowbarStart = (crowbarMax * 0.20f).toInt().coerceAtLeast(1)
        val knifeStart = (knifeMax * 0.60f).toInt().coerceAtLeast(1)
        sim.slots[3] = InventorySlot(ItemId.CROWBAR, 1, durability = crowbarStart)
        sim.slots[4] = InventorySlot(ItemId.COMBAT_KNIFE, 1, durability = knifeStart)

        val fabBefore = sim.skills.getXp(SkillId.FABRICATION)
        val tailBefore = sim.skills.getXp(SkillId.TAILORING)

        sim.progressionAndLootSystem.handleEquipOrUseSlot(2)
        assertEquals(1, sim.slots[2].count)
        assertTrue("Crowbar should be repaired above $crowbarStart", sim.slots[3].durability > crowbarStart)
        assertEquals("Less worn knife should be untouched", knifeStart, sim.slots[4].durability)
        assertEquals("Pistol ammo durability must remain untouched", 3, sim.slots[0].durability)
        assertTrue(sim.skills.getXp(SkillId.FABRICATION) > fabBefore)
        assertTrue(sim.skills.getXp(SkillId.TAILORING) > tailBefore)
        assertTrue(sim.skills.getProficiencyXp(ProficiencyId.REPAIRING_FABRICS) > 0)
    }

    @Test
    fun sewingKitIsReusableAndStitchesBandagesOrFabricPatchesFromRags() {
        val sim = newCddaSim()
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()
        sim.slots[0] = InventorySlot(ItemId.SEWING_KIT, 1)
        sim.slots[1] = InventorySlot(ItemId.CLOTH_RAG, 5)

        // With 0 bandages in pack, Sewing Kit stitches a Bandage first
        sim.selectedHotbarIndex = 0
        assertTrue(sim.scavengerItemsHandler.tryUseUtilityOrSupply(ItemId.SEWING_KIT))
        assertEquals("Sewing Kit must be reusable", 1, sim.slots[0].count)
        assertEquals(3, InventoryOps.countOf(sim.slots, ItemId.CLOTH_RAG))
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.BANDAGE))
        assertTrue(sim.skills.getXp(SkillId.TAILORING) > 0)
        assertTrue(sim.skills.getProficiencyXp(ProficiencyId.SEWING) > 0)

        // Give >= 2 bandages and ensure no active bleeding -> next stitch produces a Fabric Patch
        sim.slots[2] = InventorySlot(ItemId.BANDAGE, 3)
        sim.progressionAndLootSystem.handleEquipOrUseSlot(0)
        assertEquals("Sewing Kit remains reusable", 1, sim.slots[0].count)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.CLOTH_RAG))
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.FABRIC_PATCH))

        // Only 1 rag left -> rejects cleanly without consuming remaining rag
        sim.progressionAndLootSystem.handleEquipOrUseSlot(0)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.CLOTH_RAG))
    }

    @Test
    fun allNewlyAddedCddaHeldItemsHaveSculptedScavengerMeshes() {
        val newlyMeshedIds = intArrayOf(
            ItemId.SPLINT,
            ItemId.MAKESHIFT_SPLINT,
            ItemId.PAINKILLERS,
            ItemId.ANTIBIOTICS,
            ItemId.ANTISEPTIC_VIAL,
            ItemId.TRAUMA_KIT,
            ItemId.HERBAL_POULTICE,
            ItemId.MURKY_WATER,
            ItemId.HERBAL_TEA,
            ItemId.REINFORCED_CROWBAR,
            ItemId.WRENCH,
            ItemId.WELDING_TORCH,
            ItemId.SIGNAL_RADIO,
            ItemId.CAMP_FLARE,
            ItemId.REPAIR_KIT,
            ItemId.SEWING_KIT,
            ItemId.LOCKPICK_KIT,
            ItemId.IMPROVISED_LOCKPICK,
        )
        val batch = DynamicVoxelBatch(maxVertices = 2048)
        for (id in newlyMeshedIds) {
            val def = ItemRegistry.get(id)
            assertNotNull("ItemDef missing for id=$id", def)
            assertTrue(
                "ScavengerItemMeshes.isScavengerItem should be true for ${def!!.name}",
                ScavengerItemMeshes.isScavengerItem(id),
            )
            batch.reset()
            ScavengerItemMeshes.draw(batch, def, enchantGlow = 0f, flashlightOn = false)
            assertTrue(
                "ScavengerItemMeshes.draw emitted 0 vertices for ${def.name}",
                batch.vertexCount > 0,
            )
        }
    }

    @Test
    fun cddaPropItemsHaveExplicitWeightAndVolumeSpecs() {
        val shelf = CddaWeightAndEncumbrance.specFor(ItemId.CDDA_STORE_SHELF)
        val toolBin = CddaWeightAndEncumbrance.specFor(ItemId.CDDA_TOOL_BIN)
        val bench = CddaWeightAndEncumbrance.specFor(ItemId.CDDA_PARK_BENCH)
        val scrapPanel = CddaWeightAndEncumbrance.specFor(ItemId.CDDA_SCRAP_PANEL)

        assertEquals(8500, shelf.weightGrams)
        assertEquals(6500, shelf.volumeMl)
        assertEquals(9200, toolBin.weightGrams)
        assertEquals(6000, toolBin.volumeMl)
        assertEquals(11000, bench.weightGrams)
        assertEquals(8000, bench.volumeMl)
        assertEquals(5400, scrapPanel.weightGrams)
        assertEquals(3200, scrapPanel.volumeMl)
    }

    @Test
    fun scavengerBackpackEmits3dArmorViewmodelGeometry() {
        val def = requireNotNull(ItemRegistry.get(ItemId.SCAVENGER_BACKPACK))
        val batch = DynamicVoxelBatch(maxVertices = 2048)
        com.example.game.render.ViewmodelItemMeshes.drawArmorPiece(batch, def, enchantGlow = 0f)
        assertTrue(
            "SCAVENGER_BACKPACK should emit 3D held mesh geometry",
            batch.vertexCount > 0,
        )
    }
}
