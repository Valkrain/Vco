package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaCharacterRuntimeCodec
import com.example.game.core.CddaCharacterRuntimeState
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaDirectionalSoundTracker
import com.example.game.core.CddaHygieneRules
import com.example.game.core.CddaStimulantState
import com.example.game.core.CddaTacticalLogBuffer
import com.example.game.core.CddaTileId
import com.example.game.core.CddaWildCorpse
import com.example.game.core.CddaWildEntity
import com.example.game.core.CddaWildRules
import com.example.game.core.CddaWildSpecies
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.SoundArcCategory
import com.example.game.core.StimSubstance
import com.example.game.core.TacticalLogCategory
import com.example.game.core.VicinityEntryKind
import com.example.game.core.WashActionCheck
import com.example.game.core.WildAiState
import com.example.game.core.WorldMode
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.render.CddaItemMeshes
import com.example.game.render.CddaWildRigRenderer
import com.example.game.render.ItemIconAtlas
import com.example.game.render.ProceduralAtlasGenerator
import com.example.game.sim.GameSimulation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CddaLogWildHygieneStimTest {

    private fun newCddaSim(seed: Long = 881122L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = seed)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.zombieAndStealthSystem.clearAll()
        sim.wildHygieneHandler.wildEntities.clear()
        sim.wildHygieneHandler.wildCorpses.clear()
        return sim
    }

    private fun buildFlatArena(sim: GameSimulation, halfSize: Int = 8): Triple<Int, Int, Int> {
        val cx = kotlin.math.floor(sim.world.spawnX).toInt()
        val cy = kotlin.math.floor(sim.world.spawnY).toInt().coerceAtLeast(2)
        val cz = kotlin.math.floor(sim.world.spawnZ).toInt()
        for (x in (cx - halfSize)..(cx + halfSize)) {
            for (z in (cz - halfSize)..(cz + halfSize)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 5)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
        sim.playerX = cx + 0.5f
        sim.playerY = (cy + 1).toFloat()
        sim.playerZ = cz + 0.5f
        sim.onGround = true
        sim.yaw = 0f
        sim.pitch = 0f
        return Triple(cx, cy + 1, cz)
    }

    @Test
    fun tacticalLogBufferCoalescesSpamAgesOutTickerAndMaintainsCapacity() {
        val buf = CddaTacticalLogBuffer(maxEntries = 5)
        val first = buf.append(TacticalLogCategory.COMBAT, "Hit Zombie for 18", "D1 08:00")
        val dup = buf.append(TacticalLogCategory.COMBAT, "Hit Zombie for 18", "D1 08:01")
        assertEquals("Identical spam within 1.5s should coalesce", first.id, dup.id)
        assertEquals(1, buf.size())

        for (i in 1..7) {
            buf.append(TacticalLogCategory.SOUND, "Crash #$i", "D1 08:0$i")
        }
        assertEquals("Ring buffer must cap at maxEntries", 5, buf.size())
        assertEquals(3, buf.recentTickerEntries(limit = 3).size)

        // Advance time beyond 14s ticker freshness -> ticker clears while full history remains
        buf.tick(15f)
        assertTrue(buf.recentTickerEntries().isEmpty())
        assertEquals(5, buf.allEntriesNewestFirst().size)
    }

    @Test
    fun directionalSoundTrackerComputesRelativeBearingsAndCardinalDirections() {
        val tracker = CddaDirectionalSoundTracker(maxActiveArcs = 6)
        // Player at (0, 0) facing North (yaw = 0 -> forward = (0, -1), right = (+1, 0))
        tracker.emit(0f, -10f, 35f, SoundArcCategory.FOOTSTEP_OR_BASH, "Ahead", 2.0f)
        tracker.emit(10f, 0f, 40f, SoundArcCategory.SCREAM_OR_GUNFIRE, "Right", 2.0f)
        tracker.emit(-10f, 0f, 32f, SoundArcCategory.WILDLIFE_OR_BUZZ, "Left", 2.0f)
        tracker.emit(0f, 10f, 38f, SoundArcCategory.MIGO_MIMICRY, "Behind", 2.0f)

        val arcs = tracker.tickAndSnapshot(0.1f, playerX = 0f, playerZ = 0f, playerYawDeg = 0f)
        assertEquals(4, arcs.size)
        val byLabel = arcs.associateBy { it.label }
        assertTrue("Ahead should be ~0°", abs(byLabel["Ahead"]!!.relativeBearingDeg) < 2f)
        assertTrue("Right should be ~+90°", abs(byLabel["Right"]!!.relativeBearingDeg - 90f) < 2f)
        assertTrue("Left should be ~-90°", abs(byLabel["Left"]!!.relativeBearingDeg + 90f) < 2f)
        assertTrue("Behind should be ~±180°", abs(abs(byLabel["Behind"]!!.relativeBearingDeg) - 180f) < 2f)

        assertEquals("N", CddaDirectionalSoundTracker.cardinalDirection(0f, 0f, 0f, -12f))
        assertEquals("E", CddaDirectionalSoundTracker.cardinalDirection(0f, 0f, 12f, 0f))
        assertEquals("S", CddaDirectionalSoundTracker.cardinalDirection(0f, 0f, 0f, 12f))
        assertEquals("W", CddaDirectionalSoundTracker.cardinalDirection(0f, 0f, -12f, 0f))
        assertEquals("NE", CddaDirectionalSoundTracker.cardinalDirection(0f, 0f, 10f, -10f))
    }

    @Test
    fun wildlifeAndRivalsReactToFireInfightZombiesAndButcherIntoInventory() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildFlatArena(sim)
        val handler = sim.wildHygieneHandler

        // 1. Deer flees loud gunshot noise
        val deer = CddaWildEntity(
            id = 101,
            species = CddaWildSpecies.DEER,
            x = cx + 4.5f,
            y = cy.toFloat(),
            z = cz + 0.5f,
            hp = CddaWildSpecies.DEER.maxHp,
            maxHp = CddaWildSpecies.DEER.maxHp,
        )
        handler.wildEntities.add(deer)
        handler.notifyLoudSound(sim.playerX, sim.playerZ, decibels = 42f)
        assertEquals("Deer must spook into FLEEING on gunshot", WildAiState.FLEEING, deer.aiState)
        assertTrue(deer.fearTimer > 3f)

        // 2. Wolf fears fire / held torch when nearby
        val wolf = CddaWildEntity(
            id = 102,
            species = CddaWildSpecies.WOLF,
            x = cx + 3.0f,
            y = cy.toFloat(),
            z = cz + 0.5f,
            hp = CddaWildSpecies.WOLF.maxHp,
            maxHp = CddaWildSpecies.WOLF.maxHp,
        )
        handler.wildEntities.clear()
        handler.wildEntities.add(wolf)
        sim.slots[0] = InventorySlot(BlockId.TORCH.toInt() and 0xFF, 1)
        sim.selectedHotbarIndex = 0
        handler.tickWorld(0.2f)
        assertEquals("Wolf must recoil into FLEEING from held torch flame", WildAiState.FLEEING, wolf.aiState)

        // 3. Mi-Go fights nearby zombies in cross-species infighting
        val migo = CddaWildEntity(
            id = 103,
            species = CddaWildSpecies.MI_GO,
            x = cx + 5.0f,
            y = cy.toFloat(),
            z = cz + 0.5f,
            hp = CddaWildSpecies.MI_GO.maxHp,
            maxHp = CddaWildSpecies.MI_GO.maxHp,
            mimicCooldown = 0.05f,
        )
        val zombie = ZombieEntityState(
            id = 501,
            variant = ZombieVariant.SHAMBLER,
            x = cx + 5.6f,
            y = cy.toFloat(),
            z = cz + 0.5f,
            hp = 40f,
        )
        handler.wildEntities.clear()
        handler.wildEntities.add(migo)
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.zombies.add(zombie)
        val startZombieHp = zombie.hp
        repeat(10) {
            handler.tickWorld(0.25f)
        }
        assertTrue("Mi-Go must damage rival zombie during infighting", zombie.hp < startZombieHp)

        // 4. Killing Deer spawns a non-reviving wildlife carcass and butchering yields venison/pelt
        handler.wildCorpses.clear()
        val deer2 = CddaWildEntity(
            id = 104,
            species = CddaWildSpecies.DEER,
            x = sim.playerX + 1.4f,
            y = cy.toFloat(),
            z = sim.playerZ,
            hp = 10f,
            maxHp = CddaWildSpecies.DEER.maxHp,
        )
        handler.wildEntities.clear()
        handler.wildEntities.add(deer2)
        handler.damageWildEntity(deer2, 25f, fromPlayer = true)
        assertTrue("Deer must be dead after lethal hit", deer2.isDead)
        assertEquals("Killing deer must leave a butcherable carcass", 1, handler.wildCorpses.size)
        val corpse: CddaWildCorpse = handler.wildCorpses.first()
        sim.slots[1] = InventorySlot(ItemId.COMBAT_KNIFE, 1)
        val beforeMeat = sim.slots.filter { it.itemId == ItemId.RAW_BEEF }.sumOf { it.count }
        sim.commands.post(GameCommand.ButcherVicinityCorpse(VicinityEntryKind.WILDLIFE_CORPSE, corpse.id))
        sim.step(0.05f)
        assertTrue("Carcass must be marked butchered", corpse.isButchered)
        val afterMeat = sim.slots.filter { it.itemId == ItemId.RAW_BEEF }.sumOf { it.count }
        assertTrue("Butchering Deer must grant Raw Beef/Venison", afterMeat > beforeMeat)
    }

    @Test
    fun filthyGearFlagPenalizesHygieneBlocksWashWithoutKitAndCleansCleanly() {
        val sim = newCddaSim()
        buildFlatArena(sim)
        val baseJacket = InventorySlot(ItemId.LEATHER_JACKET, 1, durability = 120)
        val filthyJacket = CddaClothingAndArmor.markFilthy(baseJacket)
        assertTrue("FILTHY_BIT must be set", CddaClothingAndArmor.isFilthy(filthyJacket))
        assertEquals(
            "Durability value must remain unchanged when toggling FILTHY_BIT",
            CddaClothingAndArmor.currentDurabilityFor(baseJacket),
            CddaClothingAndArmor.currentDurabilityFor(filthyJacket),
        )

        // Place filthy jacket into worn chest slot 37 without wash supplies
        sim.slots[37] = filthyJacket
        assertEquals(1, CddaHygieneRules.countFilthyWornGarments(sim.slots))
        assertTrue(CddaHygieneRules.wornFilthyMoralePenalty(1) < 0)
        assertTrue(CddaHygieneRules.woundInfectionRiskMultiplier(1) > 1.3f)

        val blocked = CddaHygieneRules.checkWashAction(sim.slots, 37)
        assertTrue("Washing must be blocked without Washboard", blocked is WashActionCheck.Blocked)

        // Provide Washboard + Soap Bar + Water Bottle and wash via GameCommand
        sim.slots[0] = InventorySlot(ItemId.WASHBOARD, 1)
        sim.slots[1] = InventorySlot(ItemId.SOAP_BAR, 1)
        sim.slots[2] = InventorySlot(ItemId.WATER_BOTTLE, 1)
        assertTrue(CddaHygieneRules.checkWashAction(sim.slots, 37) is WashActionCheck.Ready)

        sim.commands.post(GameCommand.WashFilthyGarment(37))
        sim.step(0.05f)
        assertFalse("Filthy jacket must be clean after washing", CddaClothingAndArmor.isFilthy(sim.slots[37]))
        assertEquals(
            "Durability must be preserved after wash",
            120,
            CddaClothingAndArmor.currentDurabilityFor(sim.slots[37]),
        )
    }

    @Test
    fun pg13StimulantsApplyToleranceCrashesWithdrawalTremorAndPersistRoundTrip() {
        val state = CddaStimulantState()

        val dose1 = state.applyDose(StimSubstance.CAFFEINE, rawPotency = 42f, toleranceGain = 20f, dependenceGain = 15f)
        val dose2 = state.applyDose(StimSubstance.CAFFEINE, rawPotency = 42f, toleranceGain = 25f, dependenceGain = 20f)
        assertTrue(
            "Second dose must yield reduced potency due to tolerance",
            dose2.effectivePotency < dose1.effectivePotency,
        )
        assertTrue("Boosted stimulant must increase speed multiplier", state.evaluateEffects().speedMultiplier > 1.0f)

        // Push dependence high, drain active level across 15% threshold -> crash & withdrawal
        state.dependence = 55f
        state.caffeineActive = 16f
        state.tick(10f) // drops below 15% -> triggers crash
        assertTrue("Dropping below 15% active stimulant must trigger post-boost crash", state.crashSeconds > 0f)
        assertTrue("Crashing must reduce speed multiplier", state.evaluateEffects().speedMultiplier < 1.0f)

        // Let active levels empty fully while dependence > 20 -> withdrawal tremor rises
        state.caffeineActive = 0f
        state.adrenalineActive = 0f
        state.painkillerActive = 0f
        state.tick(25f)
        assertTrue("High dependence with zero active dose must build withdrawal", state.withdrawalSeverity > 0f)
        assertTrue("Withdrawal must introduce firearm aim tremor", state.evaluateEffects().aimTremorDeg > 0f)

        // Persistence round-trip via CddaCharacterRuntimeCodec
        val encodedStim = state.encode()
        val rt = CddaCharacterRuntimeState(playerX = 12f, playerY = 64f, playerZ = -8f, stimulantBlob = encodedStim)
        val decodedRt = CddaCharacterRuntimeCodec.decode(CddaCharacterRuntimeCodec.encode(rt))
        assertNotNull(decodedRt)
        val restored = CddaStimulantState().also { it.decode(decodedRt!!.stimulantBlob) }
        assertEquals(state.caffeineTolerance, restored.caffeineTolerance, 0.25f)
        assertEquals(state.dependence, restored.dependence, 0.25f)
        assertEquals(state.withdrawalSeverity, restored.withdrawalSeverity, 0.25f)
    }

    @Test
    fun allSixteenWildlifeTilesAndSixNewItemsHaveDistinctCelShadedVisualsAndMeshes() {
        val newItemIds = listOf(
            ItemId.WASHBOARD,
            ItemId.SOAP_BAR,
            ItemId.LIQUID_DETERGENT,
            ItemId.BREWED_COFFEE,
            ItemId.ENERGY_DRINK,
            ItemId.COMBAT_STIM_INJECTOR,
        )

        val iconStyles = HashSet<Any>()
        val iconHashes = HashSet<Long>()
        for (id in newItemIds) {
            val def = ItemRegistry.get(id)
            assertNotNull("Item $id must be registered", def)
            assertTrue("Item ${def!!.name} must have a unique IconStyle", iconStyles.add(def.iconStyle))
            assertTrue("Item ${def.name} must have a custom 3D mesh", CddaItemMeshes.hasCustomMesh(id))

            val px = ItemIconAtlas.renderIconPixels(id)
            assertEquals(64 * 64, px.size)
            val opaque = px.count { ((it ushr 24) and 0xFF) > 120 }
            assertTrue("Icon for ${def.name} must be richly painted ($opaque px)", opaque >= 220)
            var h = 1469598103934665603L
            for (c in px) h = (h xor c.toLong()) * 1099511628211L
            assertTrue("Icon pixels for ${def.name} must be visually distinct", iconHashes.add(h))
        }

        // All 4 wildlife/rival species use disjoint dedicated tile quads (423..438)
        val usedWildTiles = HashSet<Int>()
        for (species in CddaWildSpecies.entries) {
            val pal = CddaWildRigRenderer.paletteFor(species)
            for (tid in listOf(pal.faceTile, pal.coatTile, pal.accentTile, pal.limbTile)) {
                assertTrue("Tile $tid must be in dedicated wildlife range 423..438", tid in CddaTileId.WILD_DEER_FACE..CddaTileId.WILD_MIGO_WING)
                assertTrue("Tile $tid must not collide across wildlife species", usedWildTiles.add(tid))
            }
        }
        assertEquals(16, usedWildTiles.size)

        // Verify all 16 wildlife/mutant tiles are painted opaque, cel-shaded, normal-mapped, and unique
        val bundle = ProceduralAtlasGenerator.generatePixelBundle()
        val width = ProceduralAtlasGenerator.ATLAS_WIDTH
        val grid = ProceduralAtlasGenerator.GRID
        val tileSize = ProceduralAtlasGenerator.TILE_SIZE
        val tileHashes = HashMap<Long, Int>()
        for (tid in CddaTileId.WILD_DEER_FACE..CddaTileId.WILD_MIGO_WING) {
            val tx = (tid % grid) * tileSize
            val ty = (tid / grid) * tileSize
            var opaque = 0
            var nonFlatNormals = 0
            val colors = HashSet<Int>()
            var hash = 1125899906842597L
            for (ly in 0 until tileSize) {
                for (lx in 0 until tileSize) {
                    val idx = (ty + ly) * width + (tx + lx)
                    val argb = bundle.color[idx]
                    if (((argb ushr 24) and 0xFF) >= 240) opaque++
                    colors.add(argb)
                    hash = hash * 31L + argb.toLong()
                    val n = bundle.normal[idx]
                    val nx = (n ushr 16) and 0xFF
                    val ny = (n ushr 8) and 0xFF
                    if (abs(nx - 128) > 3 || abs(ny - 128) > 3) nonFlatNormals++
                }
            }
            assertEquals("Wildlife tile $tid must be fully opaque", 4096, opaque)
            assertTrue("Wildlife tile $tid must have rich cel-shaded colors (${colors.size})", colors.size >= 8)
            assertTrue("Wildlife tile $tid must have normal-map relief ($nonFlatNormals)", nonFlatNormals >= 120)
            assertTrue("Wildlife tile $tid duplicates another tile", tileHashes.put(hash, tid) == null)
        }
    }

    @Test
    fun wildlifeAndHighTierSpawnRulesEnforceWildernessAndRarity() {
        assertEquals(1, CddaWildRules.MAX_ACTIVE_MIGO)
        assertTrue(CddaWildRules.isWildernessOnly(CddaWildSpecies.WOLF))
        assertTrue(CddaWildRules.isWildernessOnly(CddaWildSpecies.DEER))
        assertFalse(CddaWildRules.isWildernessOnly(CddaWildSpecies.MI_GO))
        assertFalse(CddaWildRules.isWildernessOnly(CddaWildSpecies.GIANT_WASP))

        for (district in com.example.game.core.UrbanDistrict.entries) {
            val weights = CddaWildRules.spawnWeightsForDistrict(district)
            val chance = CddaWildRules.spawnChanceForDistrict(district)
            if (!district.isWild) {
                assertEquals("Timber wolves must not spawn in $district", 0, weights[CddaWildSpecies.WOLF] ?: 0)
                assertEquals("Deer must not spawn in $district", 0, weights[CddaWildSpecies.DEER] ?: 0)
            } else {
                assertTrue("Wilderness $district should spawn deer", (weights[CddaWildSpecies.DEER] ?: 0) > 0)
                assertTrue("Wilderness $district should spawn wolves", (weights[CddaWildSpecies.WOLF] ?: 0) > 0)
            }
            if (district == com.example.game.core.UrbanDistrict.RESIDENTIAL ||
                district == com.example.game.core.UrbanDistrict.COMMERCIAL ||
                district == com.example.game.core.UrbanDistrict.SOCIAL
            ) {
                assertEquals("Town district $district must have zero wildlife/rival spawn chance", 0f, chance, 0.0001f)
                assertTrue("Town district $district must have empty spawn table", weights.isEmpty())
            }
            val total = weights.values.sum()
            if (total > 0) {
                val effectiveMiGo = chance * ((weights[CddaWildSpecies.MI_GO] ?: 0).toFloat() / total.toFloat())
                assertTrue(
                    "Mi-Go effective spawn rate in $district must be rare (<= 3%), got $effectiveMiGo",
                    effectiveMiGo <= 0.031f,
                )
            }
        }

        // High-tier apex zombies remain rare even on day 5 and day 15
        for (day in listOf(5, 15)) {
            val zw = com.example.game.core.ZombieEvolutionTable.weightsForDay(day)
            val total = zw.values.sum().toFloat()
            for (apex in listOf(ZombieVariant.HULK, ZombieVariant.SKELETAL_JUGGERNAUT, ZombieVariant.NECROMANCER)) {
                val pct = (zw[apex] ?: 0) / total
                assertTrue("Apex zombie $apex on day $day must stay rare (<= 4%), got $pct", pct <= 0.04f)
            }
        }
    }
}
