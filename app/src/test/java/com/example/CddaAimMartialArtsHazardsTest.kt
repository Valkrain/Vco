package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AimTier
import com.example.game.core.BlockId
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaFirearmAimRules
import com.example.game.core.CddaHazardRules
import com.example.game.core.CddaHazardState
import com.example.game.core.CddaMartialArtsRules
import com.example.game.core.CddaMovableFurnitureRules
import com.example.game.core.CddaTileId
import com.example.game.core.CddaZombieBashingRules
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.MartialArtStanceTimers
import com.example.game.core.MartialArtStyleId
import com.example.game.core.MeleeTechniqueId
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.RadiationTier
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.render.CddaItemMeshes
import com.example.game.render.ItemIconAtlas
import com.example.game.render.ZombieRigRenderer
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaAimMartialArtsHazardsTest {

    private fun newCddaSim(seed: Long = 424242L): GameSimulation {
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
        return sim
    }

    private fun buildFlatArena(sim: GameSimulation, halfSize: Int = 7): Triple<Int, Int, Int> {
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
    fun stagedFirearmAimingProgressesTiersTightensDispersionAndResetsOnShot() {
        val sim = newCddaSim()
        buildFlatArena(sim)
        sim.slots[0] = InventorySlot(ItemId.RIFLE, 1)
        sim.selectedHotbarIndex = 0

        // Start un-aimed -> QUICK tier
        sim.aimHazardHandler.setAiming(false)
        sim.aimHazardHandler.tickAiming(0.05f)
        val quickSnap = sim.aimHazardHandler.firearmAimSnapshot
        assertTrue(quickSnap.holdingFirearm)
        assertEquals(AimTier.QUICK, quickSnap.tier)
        val quickDisp = quickSnap.dispersionDeg

        // Hold aim for ~0.85s -> CAREFUL tier
        sim.aimHazardHandler.setAiming(true)
        repeat(17) {
            sim.aimHazardHandler.tickAiming(0.05f)
        }
        val carefulSnap = sim.aimHazardHandler.firearmAimSnapshot
        assertEquals(AimTier.CAREFUL, carefulSnap.tier)
        assertTrue("CAREFUL dispersion should tighten vs QUICK", carefulSnap.dispersionDeg < quickDisp)

        // Continue holding aim -> PRECISE tier
        repeat(24) {
            sim.aimHazardHandler.tickAiming(0.05f)
        }
        val preciseSnap = sim.aimHazardHandler.firearmAimSnapshot
        assertEquals(AimTier.PRECISE, preciseSnap.tier)
        assertTrue("PRECISE dispersion should be tighter than CAREFUL", preciseSnap.dispersionDeg < carefulSnap.dispersionDeg)
        assertTrue("PRECISE should pull viewmodel closer to sight-line", preciseSnap.viewmodelCentering > 0.85f)

        // Consuming shot applies PRECISE damage/crit bonuses and knocks back steadiness via recoil
        val shot = sim.aimHazardHandler.consumeShotParams(sim.slots[0])
        assertEquals(AimTier.PRECISE, shot.tier)
        assertTrue(shot.damageMultiplier >= 1.35f)
        assertTrue(shot.critChanceBonus >= 0.25f)
        assertTrue("Recoil must kick aim progress back down", sim.aimHazardHandler.firearmAimSnapshot.progress < 0.55f)

        // Bile blindness widens dispersion significantly
        val clearShot = CddaFirearmAimRules.evaluateShot(ItemId.PISTOL, 0.95f, 0f, 3, 0, 0f, 0f, 0f, isBileBlinded = false)
        val biledShot = CddaFirearmAimRules.evaluateShot(ItemId.PISTOL, 0.95f, 0f, 3, 0, 0f, 0f, 0f, isBileBlinded = true)
        assertTrue("Boomer bile blindness must degrade firearm accuracy", biledShot.dispersionDeg > clearShot.dispersionDeg + 4f)
    }

    @Test
    fun liveFurnitureGrabEnforcesStrengthPushesPullsPreservesInventoryAndZombiesBashFurniture() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildFlatArena(sim)
        val fx = cx
        val fy = cy
        val fz = cz - 1

        // Place an Office Desk at (fx, fy, fz) with an item stored inside its chest inventory
        sim.world.setBlock(fx, fy, fz, BlockId.OFFICE_DESK)
        val origKey = GrowthNode.packCoord(fx, fy, fz)
        sim.blockStates[origKey] = 2
        val deskInv = Array(27) { InventorySlot() }
        deskInv[0] = InventorySlot(ItemId.CANNED_FOOD, 3)
        sim.chestInventories[origKey] = deskInv

        // Low strength blocks grabbing heavy desk
        sim.playerStrength = 4
        assertFalse("STR 4 must be too weak to grab Office Desk", sim.furnitureSystem.toggleGrabFurniture(fx, fy, fz))
        assertNull(sim.furnitureSystem.grabbedCoord)

        // Sufficient strength grabs it
        sim.playerStrength = 10
        assertTrue("STR 10 should grab Office Desk", sim.furnitureSystem.toggleGrabFurniture(fx, fy, fz))
        assertNotNull(sim.furnitureSystem.grabbedCoord)

        // Push forward into (fx, fy, fz - 1) after brief grab cooldown
        sim.furnitureSystem.tickGrabbedFurniture(0.25f)
        assertTrue(sim.furnitureSystem.tryPushGrabbed(0, -1))
        val pushedKey = GrowthNode.packCoord(fx, fy, fz - 1)
        assertEquals(BlockId.AIR, sim.world.getBlock(fx, fy, fz))
        assertEquals(BlockId.OFFICE_DESK, sim.world.getBlock(fx, fy, fz - 1))
        assertEquals(2, sim.blockStates[pushedKey])
        assertEquals(ItemId.CANNED_FOOD, sim.chestInventories[pushedKey]?.get(0)?.itemId)
        assertEquals(3, sim.chestInventories[pushedKey]?.get(0)?.count)

        // Step away -> pulls furniture from (fx, fy, fz - 1) into vacated tile (fx, fy, fz)
        sim.furnitureSystem.tickGrabbedFurniture(2.0f)
        sim.playerX = cx + 0.5f; sim.playerY = cy.toFloat(); sim.playerZ = cz + 0.5f
        assertTrue(
            sim.furnitureSystem.onPlayerSteppedCell(
                oldCellX = fx,
                oldCellY = fy,
                oldCellZ = fz,
                newCellX = cx,
                newCellY = cy,
                newCellZ = cz,
            ),
        )
        assertEquals(BlockId.OFFICE_DESK, sim.world.getBlock(fx, fy, fz))
        assertEquals(BlockId.AIR, sim.world.getBlock(fx, fy, fz - 1))
        assertEquals(ItemId.CANNED_FOOD, sim.chestInventories[origKey]?.get(0)?.itemId)

        // Release clears active grab
        sim.furnitureSystem.releaseGrabbedFurniture()
        assertNull(sim.furnitureSystem.grabbedCoord)

        // Pushed wooden furniture is bashable by zombies & blocks step-up
        assertTrue(CddaZombieBashingRules.isZombieBashable(BlockId.OFFICE_DESK))
        assertTrue(CddaZombieBashingRules.isZombieBashable(BlockId.WOODEN_TABLE))
        assertTrue(CddaZombieBashingRules.isZombieBashable(BlockId.DRESSER_CABINET))
        assertTrue(CddaZombieBashingRules.isNoStepUpObstacle(BlockId.OFFICE_DESK))
        assertTrue(CddaMovableFurnitureRules.ALL_MOVABLE.size >= 15)
    }

    @Test
    fun martialArtsStartUnstyledUnlockOnlyFromManualsTriggerTechniquesAndRoundTripCodec() {
        val sim = newCddaSim()
        val handler = sim.aimHazardHandler

        // Fresh survivor starts completely unstyled with zero unlocked martial arts
        assertTrue("Fresh character must start with zero unlocked styles", handler.unlockedStyles.isEmpty())
        assertNull("Fresh character must start unstyled", handler.activeStyle)
        assertFalse("Cannot select locked style before reading manual", handler.selectStyle(MartialArtStyleId.BOXING))

        // Every martial art style maps to a distinct readable manual in CddaBookCatalog
        for (style in MartialArtStyleId.entries) {
            val spec = CddaBookCatalog.specFor(style.manualItemId)
            assertNotNull("Missing book spec for $style", spec)
            assertEquals(style, spec?.unlocksMartialArt)
        }

        // Reading Krav Maga manual unlocks and auto-selects it
        val unlocked = handler.unlockStyleFromManual(MartialArtStyleId.KRAV_MAGA, "Krav Maga Field Manual")
        assertTrue(unlocked)
        assertTrue(MartialArtStyleId.KRAV_MAGA in handler.unlockedStyles)
        assertEquals(MartialArtStyleId.KRAV_MAGA, handler.activeStyle)

        // Compatible weapon (Combat Knife) receives style damage bonus & riposte counterattack after timed block parry
        val timers = MartialArtStanceTimers(onBlockCounterSec = 2.0f)
        val outcome = CddaMartialArtsRules.resolveStrike(
            activeStyle = MartialArtStyleId.KRAV_MAGA,
            unlockedStyles = setOf(MartialArtStyleId.KRAV_MAGA),
            heldItemId = ItemId.COMBAT_KNIFE,
            meleeLevel = 3,
            timers = timers,
            roll01 = 0.99f,
        )
        assertTrue(outcome.styleActive)
        assertEquals(MeleeTechniqueId.COUNTERATTACK, outcome.technique)
        assertEquals("RIPOSTE", outcome.stanceTriggeredLabel)
        assertTrue(outcome.damageMultiplier > 1.4f)

        // Incompatible heavy blade with Boxing gets neutral unstyled baseline
        val incompat = CddaMartialArtsRules.resolveStrike(
            activeStyle = MartialArtStyleId.BOXING,
            unlockedStyles = setOf(MartialArtStyleId.BOXING),
            heldItemId = ItemId.IRON_SWORD,
            meleeLevel = 4,
            timers = MartialArtStanceTimers(),
            roll01 = 0.05f,
        )
        assertFalse(incompat.styleActive)
        assertEquals(MeleeTechniqueId.NONE, incompat.technique)
        assertEquals(1f, incompat.damageMultiplier, 0.001f)

        // Codec round-trip preserves unlocked set and active style
        handler.unlockStyleFromManual(MartialArtStyleId.MEDIEVAL_SWORDSMANSHIP, "Fior di Battaglia")
        handler.selectStyle(MartialArtStyleId.MEDIEVAL_SWORDSMANSHIP)
        val encoded = CddaMartialArtsRules.encode(handler.unlockedStyles, handler.activeStyle)
        val (decUnlocked, decActive) = CddaMartialArtsRules.decode(encoded)
        assertEquals(setOf(MartialArtStyleId.KRAV_MAGA, MartialArtStyleId.MEDIEVAL_SWORDSMANSHIP), decUnlocked)
        assertEquals(MartialArtStyleId.MEDIEVAL_SWORDSMANSHIP, decActive)
    }

    @Test
    fun radiationMiasmaBoomerBileAndNecromancerRevivalWorkEndToEnd() {
        // 1. Radiation hotspots, shielding & antirad treatment
        val labRate = CddaHazardRules.ambientRadMsvPerHrAt(12345L, 4f, -24f, 4f, UrbanDistrict.INDUSTRIAL, OvermapSpecialKind.SCIENCE_LAB)
        assertTrue("Deep science lab must emit high radiation", labRate >= 70f)

        val haz = CddaHazardState()
        CddaHazardRules.stepRadiation(haz, ambientRateMsvPerHr = 120f, wearingHazmatOrMask = false, dtSec = 40f)
        assertTrue("Unshielded exposure must accumulate irradiation", haz.irradiationMsv >= 80f)
        assertEquals(RadiationTier.MODERATE, haz.radiationTier)

        val doseBeforePb = haz.irradiationMsv
        CddaHazardRules.applyPrussianBlue(haz)
        assertTrue("Prussian Blue must immediately flush mSv", haz.irradiationMsv < doseBeforePb - 40f)

        CddaHazardRules.applyPotassiumIodide(haz)
        val beforeShielded = haz.irradiationMsv
        CddaHazardRules.stepRadiation(haz, ambientRateMsvPerHr = 80f, wearingHazmatOrMask = true, dtSec = 10f)
        val shieldedGain = haz.irradiationMsv - beforeShielded
        assertTrue("Potassium Iodide + mask + Prussian Blue should sharply suppress net rad gain", shieldedGain < 2f)

        // Hazard codec round-trip
        haz.irradiationMsv = 112f
        haz.bileBlindnessSec = 9.5f
        val haz2 = CddaHazardState()
        haz2.decode(haz.encode())
        assertEquals(112f, haz2.irradiationMsv, 1f)
        assertEquals(9.5f, haz2.bileBlindnessSec, 0.2f)

        // 2. Corpse miasma drops to 0 when corpses are pulped
        val corpse = ZombieCorpseState(
            id = 1,
            variant = ZombieVariant.SHAMBLER,
            x = 11f,
            y = 4f,
            z = 10f,
            yaw = 0f,
            reviveTimerSeconds = ZombieCorpseState.DEFAULT_REVIVE_SECONDS - 60f,
            isPulped = false,
        )
        val miasmaActive = CddaHazardRules.computeMiasmaIntensity(10.5f, 4f, 10.5f, listOf(corpse))
        assertTrue("Unpulped rotting corpse nearby must emit miasma", miasmaActive > 0.30f)
        corpse.isPulped = true
        assertEquals(0f, CddaHazardRules.computeMiasmaIntensity(10.5f, 4f, 10.5f, listOf(corpse)), 0.001f)

        // 3. Boomer death burst blinds nearby survivor & Wipe Eyes clears it
        val sim = newCddaSim()
        buildFlatArena(sim)
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.corpses.clear()
        val boomer = ZombieEntityState(
            id = 701,
            variant = ZombieVariant.BOOMER,
            x = sim.playerX + 1.4f,
            y = sim.playerY,
            z = sim.playerZ,
            hp = 4f,
        )
        sim.zombieAndStealthSystem.zombies.add(boomer)
        sim.zombieAndStealthSystem.damageZombie(boomer, 20f, sim.playerX, sim.playerZ)
        assertTrue("Boomer death burst must apply bile blindness to close survivor", sim.aimHazardHandler.hazardState.bileBlindnessSec > 5f)

        sim.slots[2] = InventorySlot(ItemId.WATER_BOTTLE, 1)
        sim.commands.post(GameCommand.WipeBile)
        sim.step(0.05f)
        assertEquals("Water wipe must clear bile blindness completely", 0f, sim.aimHazardHandler.hazardState.bileBlindnessSec, 0.01f)

        // 4. Necromancer revives unpulped corpse with rising animation; pulped corpse is immune
        val necro = ZombieEntityState(
            id = 702,
            variant = ZombieVariant.NECROMANCER,
            x = sim.playerX + 6f,
            y = sim.playerY,
            z = sim.playerZ,
            aiState = ZombieAiState.CHASING,
        )
        val pulpedCorpse = ZombieCorpseState(801, ZombieVariant.RUNNER, sim.playerX + 5f, sim.playerY, sim.playerZ, 0f, isPulped = true)
        val freshCorpse = ZombieCorpseState(802, ZombieVariant.BRUTE, sim.playerX + 4.5f, sim.playerY, sim.playerZ, 0f, isPulped = false)
        sim.zombieAndStealthSystem.corpses.clear()
        sim.zombieAndStealthSystem.corpses.add(pulpedCorpse)
        sim.zombieAndStealthSystem.corpses.add(freshCorpse)

        assertNull("Pulped corpse must be immune to Necromancer revival", sim.zombieAndStealthSystem.reviveCorpseByNecromancer(necro, pulpedCorpse))
        val revived = sim.zombieAndStealthSystem.reviveCorpseByNecromancer(necro, freshCorpse)
        assertNotNull("Unpulped corpse must be revived by Necromancer", revived)
        assertEquals(ZombieVariant.BRUTE, revived!!.variant)
        assertTrue("Revived zombie must trigger rising-from-ground animation", revived.reviveRiseAnim >= 0.9f)
        assertFalse("Revived corpse must be removed from corpses list", freshCorpse in sim.zombieAndStealthSystem.corpses)
    }

    @Test
    fun allNewlyAddedItemsAndMobsHaveDistinctTexturesSilhouettesAndCustom3DMeshes() {
        val newItemIds = listOf(
            ItemId.GEIGER_COUNTER,
            ItemId.PRUSSIAN_BLUE,
            ItemId.POTASSIUM_IODIDE,
            ItemId.BOOK_MA_BRAWLING,
            ItemId.BOOK_MA_BOXING,
            ItemId.BOOK_MA_KRAV_MAGA,
            ItemId.BOOK_MA_ESKRIMA,
            ItemId.BOOK_MA_SWORDSMANSHIP,
        )

        val iconStyles = HashSet<Any>()
        val iconHashes = HashSet<Long>()
        for (id in newItemIds) {
            val def = ItemRegistry.get(id)
            assertNotNull("Item $id must be registered", def)
            assertTrue("Item ${def!!.name} must have a unique IconStyle", iconStyles.add(def.iconStyle))
            assertTrue("Item ${def.name} must have a bespoke 3D mesh in CddaItemMeshes", CddaItemMeshes.hasCustomMesh(id))

            val px = ItemIconAtlas.renderIconPixels(id)
            assertEquals(64 * 64, px.size)
            val opaque = px.count { ((it ushr 24) and 0xFF) > 120 }
            assertTrue("Icon for ${def.name} must be richly painted ($opaque px)", opaque >= 200)
            var h = 1469598103934665603L
            for (c in px) h = (h xor c.toLong()) * 1099511628211L
            assertTrue("Icon pixels for ${def.name} must be visually distinct from other new items", iconHashes.add(h))
        }

        // Boomer & Necromancer have unmistakably distinct silhouettes & cel-shaded palettes
        assertTrue("Boomer must be significantly wider/bloated", ZombieVariant.BOOMER.widthScale >= 1.35f)
        assertTrue("Necromancer must be taller & gaunt", ZombieVariant.NECROMANCER.bodyScale >= 1.12f && ZombieVariant.NECROMANCER.widthScale <= 0.88f)
        assertNotEquals(ZombieVariant.BOOMER.accentHex, ZombieVariant.NECROMANCER.accentHex)
        val boomerPal = ZombieRigRenderer.paletteFor(ZombieVariant.BOOMER, 0)
        val necroPal = ZombieRigRenderer.paletteFor(ZombieVariant.NECROMANCER, 0)
        assertEquals(CddaTileId.ZOMBIE_BOOMER_FACE, boomerPal.faceTile)
        assertEquals(CddaTileId.ZOMBIE_BOOMER_BILE, boomerPal.accentTile)
        assertEquals(CddaTileId.ZOMBIE_NECRO_FACE, necroPal.faceTile)
        assertEquals(CddaTileId.ZOMBIE_NECRO_RUNE, necroPal.accentTile)
    }
}
