package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.ButcheryResolver
import com.example.game.core.ButcheryStage
import com.example.game.core.ButcheryToolTier
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaAnimalButcheryManager
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaCraftQueueManager
import com.example.game.core.CddaDisassemblyCatalog
import com.example.game.core.CddaHygieneRules
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaToolRepairCatalog
import com.example.game.core.CommandBus
import com.example.game.core.CraftStation
import com.example.game.core.DisassemblyCheck
import com.example.game.core.FluidKind
import com.example.game.core.GameCommand
import com.example.game.core.HeatBoilRecipeKind
import com.example.game.core.HeatBoilStationManager
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ProficiencyId
import com.example.game.core.SaveSnapshot
import com.example.game.core.SkillId
import com.example.game.core.WashActionCheck
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMode
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaTier5SystemsTest {

    private fun newCddaSim(onSave: (SaveSnapshot) -> Unit = {}): GameSimulation {
        val bus = CommandBus()
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = bus,
            audio = audio,
            onHudUpdate = {},
            onRequestSave = onSave,
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 5150L, saveNow = false)
        sim.rng = Random(5150L)
        for (i in 0 until 36) sim.slots[i] = InventorySlot()
        sim.slots[com.example.game.core.ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.HIKING_PACK, 1)
        sim.refreshCddaMovementStats()
        return sim
    }

    @Test
    fun disassembly_requiresToolAndUnloadsFirearmsAndBlocksNonEmptyVessels() {
        val sim = newCddaSim()
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 4)

        // Without SCREWING tool, disassembly is blocked.
        val blocked = CddaDisassemblyCatalog.checkDisassembly(sim.slots, 0, sim.skills, sim.cddaSpeed)
        assertTrue(blocked is DisassemblyCheck.Blocked)
        assertFalse(sim.tier5Handler.startDisassembleSlot(0))

        // Non-empty Cooking Pot cannot be disassembled until emptied.
        val potSpec = CddaLiquidSystem.specFor(ItemId.COOKING_POT)!!
        sim.slots[1] = InventorySlot(
            itemId = ItemId.COOKING_POT,
            count = 1,
            durability = CddaLiquidSystem.packDurability(potSpec, FluidKind.CLEAN_WATER, 3),
        )
        sim.slots[2] = InventorySlot(ItemId.WRENCH, 1)
        assertFalse(sim.tier5Handler.startDisassembleSlot(1))

        // Add Screwdriver -> Pistol disassembly starts & unloads its 4 rounds cleanly.
        sim.slots[3] = InventorySlot(ItemId.SCREWDRIVER, 1)
        assertTrue(sim.tier5Handler.startDisassembleSlot(0))
        val active = sim.activeCraft!!
        sim.activeCraft = null
        sim.tier5Handler.completeDisassembleSlot(active)

        assertNotEquals(ItemId.PISTOL, sim.slots[0].itemId)
        assertEquals(4, InventoryOps.countOf(sim.slots, ItemId.AMMO_9MM))
        assertTrue(
            InventoryOps.countOf(sim.slots, ItemId.STEEL_HARDWARE) > 0 ||
                InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL) > 0,
        )
        assertTrue(sim.skills.getXp(SkillId.MECHANICS) > 0)
    }

    @Test
    fun disassembly_rubberGarmentsAndFilthyTransferToMaterials() {
        // All 3 previously missing garments must now disassemble into rubber only.
        listOf(ItemId.RUBBER_BOOTS, ItemId.INSULATED_GLOVES, ItemId.HAZMAT_SUIT).forEach { id ->
            val spec = CddaDisassemblyCatalog.specFor(id)
            assertNotNull("Expected disassembly recipe for itemId=$id", spec)
            assertEquals(listOf(ItemId.RUBBER), spec!!.yields.map { it.itemId })
        }

        // Disassembling a filthy garment transfers FILTHY_BIT to recovered rubber without merging into clean rubber.
        val sim = newCddaSim()
        sim.slots[0] = CddaClothingAndArmor.initializedSlot(ItemId.HAZMAT_SUIT, filthy = true)
        sim.slots[1] = InventorySlot(ItemId.COMBAT_KNIFE, 1)
        sim.slots[2] = InventorySlot(ItemId.RUBBER, 2) // clean rubber stack
        assertTrue(sim.tier5Handler.startDisassembleSlot(0))
        val active = sim.activeCraft!!
        sim.activeCraft = null
        sim.tier5Handler.completeDisassembleSlot(active)

        val cleanRubberSlot = sim.slots[2]
        assertEquals(ItemId.RUBBER, cleanRubberSlot.itemId)
        assertEquals(2, cleanRubberSlot.count)
        assertFalse("Clean rubber stack must remain clean", CddaClothingAndArmor.isFilthy(cleanRubberSlot))

        val filthyRubberIdx = (0 until 36).firstOrNull {
            sim.slots[it].itemId == ItemId.RUBBER && CddaClothingAndArmor.isFilthy(sim.slots[it])
        }
        assertNotNull("Salvaged rubber from filthy hazmat suit must be filthy", filthyRubberIdx)
        assertEquals(0, CddaHygieneRules.countFilthyWornGarments(sim.slots))
        assertTrue(CddaHygieneRules.findAllFilthyGarmentSlots(sim.slots).contains(filthyRubberIdx!!))

        // Filthy rubber can be washed clean with Washboard + Soap + Clean Water.
        sim.slots[4] = InventorySlot(ItemId.WASHBOARD, 1)
        sim.slots[5] = InventorySlot(ItemId.SOAP_BAR, 1)
        sim.slots[6] = InventorySlot(ItemId.WATER_BOTTLE, 1)
        assertTrue(CddaHygieneRules.checkWashAction(sim.slots, filthyRubberIdx) is WashActionCheck.Ready)
        assertTrue(sim.wildHygieneHandler.washFilthyGarment(filthyRubberIdx))
        assertFalse("Washed rubber must no longer be filthy", CddaClothingAndArmor.isFilthy(sim.slots[filthyRubberIdx]))
    }

    @Test
    fun toolWearAndTimedRepair_restoresDurabilityAndGrantsXp() {
        val sim = newCddaSim()
        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1, durability = 120)
        sim.selectedHotbarIndex = 0

        // Combat/mining wear reduces condition from 120 -> 119.
        sim.tier5Handler.applyToolWearInSelectedSlot()
        assertEquals(119, sim.slots[0].durability)

        // Provide Wrench + Scrap Metal and run timed repair.
        sim.slots[1] = InventorySlot(ItemId.WRENCH, 1)
        sim.slots[2] = InventorySlot(ItemId.SCRAP_METAL, 2)
        assertTrue(sim.tier5Handler.startRepairToolSlot(0))
        val repairJob = sim.activeCraft!!
        sim.activeCraft = null
        sim.tier5Handler.completeRepairToolSlot(repairJob)

        assertTrue(sim.slots[0].durability > 119)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.SCRAP_METAL))
        assertTrue(sim.skills.getXp(SkillId.MECHANICS) > 0)
        assertTrue(sim.skills.getXp(SkillId.FABRICATION) > 0)

        // Exhausted metal tool snaps cleanly at 0 durability.
        val worn = InventorySlot(ItemId.CROWBAR, 1, durability = 1)
        val broken = CddaToolRepairCatalog.applyWear(worn, Random(99))
        assertTrue(broken.destroyed)
    }

    @Test
    fun batchCraftQueue_executesSequentiallyAutoStopsAndRoundTrips() {
        val queue = CddaCraftQueueManager()
        assertEquals(3, queue.enqueue("cdda_stone_knife", CraftStation.INVENTORY, 3))
        assertEquals(2, queue.enqueue("cdda_stone_knife", CraftStation.INVENTORY, 2))
        assertEquals(1, queue.size())
        assertEquals(5, queue.totalPendingUnits())

        val encoded = queue.encode()
        val restored = CddaCraftQueueManager()
        restored.decode(encoded)
        assertEquals(5, restored.totalPendingUnits())
        assertEquals("cdda_stone_knife" to CraftStation.INVENTORY, restored.popNextUnit())
        assertEquals(4, restored.totalPendingUnits())

        // Simulation integration: queue 3 stone knives with only enough ingredients for 2.
        val sim = newCddaSim()
        sim.skills.setLevel(SkillId.SURVIVAL, 8)
        sim.rng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
            override fun nextFloat(): Float = 0.01f
        }
        sim.world.setBlock(sim.playerX.toInt() + 1, sim.playerY.toInt(), sim.playerZ.toInt(), BlockId.CRAFT_TABLE)
        sim.slots[0] = InventorySlot(BlockId.RUBBLE.toInt() and 0xFF, 4)
        sim.slots[1] = InventorySlot(ItemId.CORDAGE, 2)
        sim.slots[2] = InventorySlot(ItemId.KINDLING, 2)

        sim.tier5Handler.handleCraftBatch("cdda_stone_knife", CraftStation.INVENTORY, 3)
        assertNotNull(sim.activeCraft)
        assertEquals(2, sim.cddaCraftQueue.totalPendingUnits())

        // Finish unit #1 -> auto-starts unit #2 (1 left in queue)
        sim.progressionAndLootSystem.updateActiveCraft(15f)
        assertNotNull(sim.activeCraft)
        assertEquals(1, sim.cddaCraftQueue.totalPendingUnits())

        // Finish unit #2 -> queue tries unit #3, sees missing ingredients, auto-clears cleanly
        sim.progressionAndLootSystem.updateActiveCraft(15f)
        assertNull(sim.activeCraft)
        assertTrue(sim.cddaCraftQueue.isEmpty())
        assertEquals(2, InventoryOps.countOf(sim.slots, ItemId.STONE_KNIFE))

        // CancelCraftQueue clears queued remainder
        sim.cddaCraftQueue.enqueue("cdda_stone_knife", CraftStation.INVENTORY, 4)
        sim.tier5Handler.handleCancelCraftQueue()
        assertTrue(sim.cddaCraftQueue.isEmpty())
    }

    @Test
    fun animalButchery_progressiveStagesRackBonusAndSerializeRoundTrip() {
        val mgr = CddaAnimalButcheryManager()
        val groundCow = mgr.spawnCorpse(AnimalKind.COW, 4f, 4f, 4f, yaw = 0f, sizeScale = 1.0f)
        val rackCow = mgr.spawnCorpse(AnimalKind.COW, 8f, 4f, 8f, yaw = 0f, sizeScale = 1.0f)
        mgr.registerRack(8, 4, 8)
        assertNotNull(mgr.hangNearestOnRack(8, 4, 8, 8f, 4f, 8f))

        // Field dress preserves carcass -> Skin -> Quarter harvests everything and consumes corpse.
        val dressOut = ButcheryResolver.resolveStageStep(
            corpse = groundCow,
            fieldDressOnly = true,
            tool = ButcheryToolTier.KNIFE,
            survivalLevel = 2,
            foodHandlingLevel = 1,
            carvingProgress = 0.2f,
            rng = Random(1),
        )
        assertFalse(dressOut.consumedCarcass)
        assertEquals(ButcheryStage.FIELD_DRESSED, groundCow.stage)
        assertTrue(dressOut.drops.any { it.itemId == ItemId.FAT_TALLOW })

        val skinOut = ButcheryResolver.resolveStageStep(
            corpse = groundCow,
            fieldDressOnly = false,
            tool = ButcheryToolTier.KNIFE,
            survivalLevel = 2,
            foodHandlingLevel = 1,
            carvingProgress = 0.2f,
            rng = Random(2),
        )
        assertEquals(ButcheryStage.SKINNED, skinOut.nextStage)
        assertTrue(skinOut.drops.any { it.itemId == ItemId.RAW_HIDE })

        // Compare quartering meat yield: Rack gives +30% bonus over ground!
        val quarterGround = ButcheryResolver.resolveStageStep(
            corpse = groundCow,
            fieldDressOnly = false,
            tool = ButcheryToolTier.KNIFE,
            survivalLevel = 2,
            foodHandlingLevel = 1,
            carvingProgress = 0.2f,
            rng = Random(3),
        )
        assertTrue(quarterGround.consumedCarcass)
        rackCow.stage = ButcheryStage.SKINNED
        val quarterRack = ButcheryResolver.resolveStageStep(
            corpse = rackCow,
            fieldDressOnly = false,
            tool = ButcheryToolTier.KNIFE,
            survivalLevel = 2,
            foodHandlingLevel = 1,
            carvingProgress = 0.2f,
            rng = Random(3),
        )
        val groundBeef = quarterGround.drops.first { it.itemId == ItemId.RAW_BEEF }.count
        val rackBeef = quarterRack.drops.first { it.itemId == ItemId.RAW_BEEF }.count
        assertTrue("Expected rack beef ($rackBeef) >= ground beef ($groundBeef)", rackBeef >= groundBeef)

        // Serialization round-trip preserves corpses & butcher racks
        val raw = mgr.serialize()
        val restored = CddaAnimalButcheryManager()
        restored.deserialize(raw)
        assertEquals(2, restored.animalCorpses.size)
        assertTrue(restored.butcherRacks.containsKey(com.example.game.core.ContainerCoord(8, 4, 8)))
    }

    @Test
    fun zombieDissection_grantsResearchYieldsAndPreventsRevive() {
        val sim = newCddaSim()
        val zc = ZombieCorpseState(
            id = 77,
            variant = ZombieVariant.SHOCKER,
            x = sim.playerX,
            y = sim.playerY,
            z = sim.playerZ,
            isPulped = false,
            reviveTimerSeconds = 30f,
        )
        sim.zombieAndStealthSystem.corpses.add(zc)
        sim.slots[0] = InventorySlot(ItemId.COMBAT_KNIFE, 1)

        assertTrue(sim.tier5Handler.startDissectZombieCorpse(77))
        val act = sim.activeCraft!!
        sim.activeCraft = null
        sim.tier5Handler.completeZombieDissect(act)

        assertTrue(zc.isDissected)
        assertTrue(zc.isPulped)
        assertTrue(sim.skills.getXp(SkillId.ELECTRONICS) > 0 || sim.skills.getXp(SkillId.SURVIVAL) > 0)
        assertTrue(
            InventoryOps.countOf(sim.slots, ItemId.BROKEN_ELECTRONICS) > 0 &&
                InventoryOps.countOf(sim.slots, ItemId.COPPER_WIRE) > 0,
        )
        // Cannot dissect same corpse twice
        assertFalse(sim.tier5Handler.startDissectZombieCorpse(77))
    }

    @Test
    fun liquidSystem_packsFluidKindsGuardsContaminationAndScoopsMurkyWater() {
        val jerrySpec = CddaLiquidSystem.specFor(ItemId.WATER_JERRYCAN)!!
        val fuelSpec = CddaLiquidSystem.specFor(ItemId.FUEL_CAN)!!

        // v4 backward compat: durability=5 on WATER_JERRYCAN means 5/10 Clean Water
        val v4Jerry = InventorySlot(ItemId.WATER_JERRYCAN, 1, durability = 5)
        val v4State = CddaLiquidSystem.inspectSlot(v4Jerry)!!
        assertEquals(FluidKind.CLEAN_WATER, v4State.fluid)
        assertEquals(5, v4State.charges)

        // Legacy durability=0 on FUEL_CAN means full Gasoline; packed 0 keeps it empty (>0 code shl 8)
        val fullFuel = InventorySlot(ItemId.FUEL_CAN, 1, durability = 0)
        assertEquals(10, CddaLiquidSystem.inspectSlot(fullFuel)!!.charges)
        val emptyFuelDur = CddaLiquidSystem.packDurability(fuelSpec, FluidKind.GASOLINE, 0)
        assertTrue(emptyFuelDur > 0)
        val emptyFuel = InventorySlot(ItemId.FUEL_CAN, 1, durability = emptyFuelDur)
        assertTrue(CddaLiquidSystem.inspectSlot(emptyFuel)!!.isEmpty)

        // Contamination guard: Clean Water cannot pour into Fuel Can, and Murky cannot pour into Clean
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = v4Jerry
        slots[1] = emptyFuel
        slots[2] = InventorySlot(ItemId.METAL_CANTEEN, 1, durability = 0)
        slots[3] = InventorySlot(
            ItemId.COOKING_POT,
            1,
            durability = CddaLiquidSystem.packDurability(
                CddaLiquidSystem.specFor(ItemId.COOKING_POT)!!,
                FluidKind.MURKY_WATER,
                2,
            ),
        )

        assertFalse(CddaLiquidSystem.decant(slots, 0, 1).succeeded)
        assertFalse(CddaLiquidSystem.decant(slots, 3, 0).succeeded)
        val goodPour = CddaLiquidSystem.decant(slots, 0, 2)
        assertTrue(goodPour.succeeded)
        assertEquals(3, goodPour.transferredCharges)
        assertEquals(2, CddaLiquidSystem.inspectSlot(slots[0])!!.charges)
        assertEquals(3, CddaLiquidSystem.inspectSlot(slots[2])!!.charges)

        // Natural water scoop requires carrying a container and never conjures free bottles
        val barePack = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        assertFalse(CddaLiquidSystem.scoopNaturalWater(barePack).succeeded)

        barePack[0] = InventorySlot(ItemId.EMPTY_BOTTLE, 1)
        val bottleScoop = CddaLiquidSystem.scoopNaturalWater(barePack)
        assertTrue(bottleScoop.succeeded)
        assertEquals(ItemId.MURKY_WATER, barePack[0].itemId)

        // Drinking murky water from a vessel triggers GI sickness (poisonTimer > 0)
        val sim = newCddaSim()
        sim.cddaSurvival.thirst = 50f
        sim.slots[0] = InventorySlot(
            ItemId.COOKING_POT,
            1,
            durability = CddaLiquidSystem.packDurability(
                CddaLiquidSystem.specFor(ItemId.COOKING_POT)!!,
                FluidKind.MURKY_WATER,
                3,
            ),
        )
        assertTrue(sim.tier5Handler.drinkLiquidSlot(0))
        assertTrue(sim.poisonTimer > 0f)
        assertEquals(2, CddaLiquidSystem.inspectSlot(sim.slots[0])!!.charges)
    }

    @Test
    fun heatBoilStation_boilsMurkyWaterAndRendersTallowAndRoundTrips() {
        val sim = newCddaSim()
        val cx = 2
        val cy = 4
        val cz = 2
        sim.world.setBlock(cx, cy, cz, BlockId.CAMPFIRE)
        sim.slots[0] = InventorySlot(ItemId.COOKING_POT, 1, durability = 0)
        sim.slots[1] = InventorySlot(ItemId.MURKY_WATER, 3)
        sim.slots[2] = InventorySlot(ItemId.FAT_TALLOW, 2)

        // Boil Murky Water -> converts 3 Murky Bottles to Empty Bottles, produces Clean Water on collect
        sim.tier5Handler.handleInteractHeatStation(cx, cy, cz, HeatBoilRecipeKind.BOIL_WATER, collect = false)
        assertNotNull(sim.cddaBoilStations.jobAt(cx, cy, cz))
        assertEquals(3, InventoryOps.countOf(sim.slots, ItemId.EMPTY_BOTTLE))

        // Tick to completion & round-trip via serialize/deserialize
        sim.cddaBoilStations.tick(20f) { x, y, z -> sim.world.getBlock(x, y, z) == BlockId.CAMPFIRE }
        assertTrue(sim.cddaBoilStations.jobAt(cx, cy, cz)!!.ready)
        val rawBoil = sim.cddaBoilStations.serialize()
        val cloned = HeatBoilStationManager()
        cloned.deserialize(rawBoil)
        assertTrue(cloned.jobAt(cx, cy, cz)!!.ready)

        sim.tier5Handler.handleInteractHeatStation(cx, cy, cz, HeatBoilRecipeKind.BOIL_WATER, collect = true)
        assertNull(sim.cddaBoilStations.jobAt(cx, cy, cz))
        // Clean water deposits into Cooking Pot in slot 0!
        val potState = CddaLiquidSystem.inspectSlot(sim.slots[0])!!
        assertEquals(FluidKind.CLEAN_WATER, potState.fluid)
        assertEquals(3, potState.charges)

        // Render Fat Tallow -> Lamp Oil
        sim.tier5Handler.handleInteractHeatStation(cx, cy, cz, HeatBoilRecipeKind.RENDER_TALLOW, collect = false)
        sim.cddaBoilStations.tick(25f) { x, y, z -> sim.world.getBlock(x, y, z) == BlockId.CAMPFIRE }
        sim.tier5Handler.handleInteractHeatStation(cx, cy, cz, HeatBoilRecipeKind.RENDER_TALLOW, collect = true)
        assertEquals(1, InventoryOps.countOf(sim.slots, ItemId.LAMP_OIL))
    }

    @Test
    fun saveSchemaV5_rejectsV4AndRoundTripsSimulationState() {
        assertEquals(5, CDDA_TIER5_SAVE_VERSION)
        val v4Blob = "0:0;CVER=4;MODE=CDDA;GEN=5;X=0;Y=4;Z=0"
        val v5Blob = "0:0;CVER=5;MODE=CDDA;GEN=5;X=0;Y=4;Z=0"
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, v4Blob))
        assertFalse(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, v5Blob))

        var capturedSave: SaveSnapshot? = null
        val sim = newCddaSim { capturedSave = it }
        sim.cddaCraftQueue.enqueue("cdda_stone_knife", CraftStation.INVENTORY, 2)
        sim.cddaButchery.spawnCorpse(AnimalKind.PIG, 5f, 4f, 5f, yaw = 0f, sizeScale = 1.0f)
        sim.cddaBoilStations.startJob(3, 4, 3, HeatBoilRecipeKind.BOIL_WATER, 2)
        sim.flushSaveNow()

        val snap = capturedSave!!
        assertTrue(snap.meta.skillsBlob.contains("CVER=$CDDA_TIER5_SAVE_VERSION"))
        assertTrue(snap.meta.skillsBlob.contains(";QUEU="))
        assertTrue(snap.meta.skillsBlob.contains(";CORP="))
        assertTrue(snap.meta.skillsBlob.contains(";BOIL="))

        // Restore into a fresh simulation
        val restored = newCddaSim()
        restored.applyLoadedWorld(
            WorldLoadPayload(
                meta = snap.meta,
                chunks = snap.chunks.mapIndexed { idx, bytes -> idx to bytes },
                slots = snap.slots.mapIndexed { idx, s -> idx to s },
                bossProgress = snap.bossProgress,
                animals = snap.animals,
                growthNodes = snap.growthNodes,
                waterFlow = snap.waterFlow,
                farmlandDryTimers = snap.farmlandDryTimers,
                fireTimers = snap.fireTimers,
                chestSlots = snap.chestSlots,
                signTexts = snap.signTexts,
                blockStates = snap.blockStates,
                isNewWorld = false,
            ),
        )
        assertEquals(2, restored.cddaCraftQueue.totalPendingUnits())
        assertEquals(1, restored.cddaButchery.animalCorpses.size)
        assertNotNull(restored.cddaBoilStations.jobAt(3, 4, 3))
    }
}
