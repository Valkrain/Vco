package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CombatSkillResolver
import com.example.game.core.CommandBus
import com.example.game.core.CraftStation
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.SkillId
import com.example.game.core.SkillProgress
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieEvolutionTable
import com.example.game.core.ZombieVariant
import com.example.game.render.ZombieRigRenderer
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import com.example.game.sim.ProjectileKind
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CddaTier2SystemsTest {

    private fun newCddaSim(seed: Long = 7711L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.sprintUsingJoystick = false
        sim.zombieAndStealthSystem.clearAll()
        return sim
    }

    private fun buildOpenPlatform(sim: GameSimulation, halfSize: Int = 7): Triple<Int, Int, Int> {
        val cx = kotlin.math.floor(sim.world.spawnX).toInt()
        val cy = kotlin.math.floor(sim.world.spawnY).toInt().coerceAtLeast(1)
        val cz = kotlin.math.floor(sim.world.spawnZ).toInt()
        for (x in (cx - halfSize)..(cx + halfSize)) {
            for (z in (cz - halfSize)..(cz + halfSize)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 6)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
        sim.playerX = cx + 0.5f
        sim.playerY = cy + 1.0f
        sim.playerZ = cz + 0.5f
        sim.velX = 0f
        sim.velY = 0f
        sim.velZ = 0f
        sim.onGround = true
        sim.invulnTimer = 0f
        sim.dayTime = 0.28f // bright daylight
        return Triple(cx, cy, cz)
    }

    @Test
    fun skillBooksRespectLevelCapsLightAndNearbyRecipeGating() {
        val sim = newCddaSim()
        buildOpenPlatform(sim)
        // Clear inventory
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()

        // 1. Day-1 Basic recipes require no book
        assertTrue(CddaBookCatalog.requiredBooksForRecipe("cdda_improvised_spear").isEmpty())
        assertTrue(CddaBookCatalog.requiredBooksForRecipe("cdda_bandage_craft").isEmpty())

        // 2. Mid/High/Endgame recipe requires its specific book nearby
        val pikeBook = CddaBookCatalog.requiredBooksForRecipe("cdda_pike").firstOrNull()
        assertNotNull("cdda_pike must require a book", pikeBook)
        assertEquals(ItemId.BOOK_WORKSHOP_MANUAL, pikeBook!!.itemId)

        // Give ingredients for cdda_pike without the book -> crafting must fail!
        InventoryOps.addItem(sim.slots, ItemId.SPEAR, 1)
        InventoryOps.addItem(sim.slots, ItemId.REFINED_ALLOY, 1)
        InventoryOps.addItem(sim.slots, ItemId.STEEL_HARDWARE, 2)
        sim.progressionAndLootSystem.handleCraft("cdda_pike", CraftStation.INVENTORY)
        assertEquals("Crafting must be blocked without nearby book", null, sim.activeCraft)

        // Drop the book on the ground 2m away -> now unlocked without holding in pack!
        sim.spawnLootDrop(sim.playerX + 2.0f, sim.playerY + 0.2f, sim.playerZ, ItemId.BOOK_WORKSHOP_MANUAL, 1)
        assertTrue(ItemId.BOOK_WORKSHOP_MANUAL in sim.progressionAndLootSystem.availableBookIds())
        sim.progressionAndLootSystem.handleCraft("cdda_pike", CraftStation.INVENTORY)
        assertNotNull("Crafting must start when required book is nearby on ground", sim.activeCraft)
        sim.activeCraft = null

        // 3. Reading book trains skill up to maxSkillLevel and stops at cap
        sim.slots[9] = InventorySlot(ItemId.BOOK_FIRST_AID_MANUAL, 1)
        val medBook = CddaBookCatalog.specFor(ItemId.BOOK_FIRST_AID_MANUAL)!!
        sim.cddaSurvival.focus = 100f
        sim.skills.adjustXp(medBook.targetSkill, (medBook.maxSkillLevel - 1) * SkillProgress.XP_PER_LEVEL + 75)
        assertTrue(sim.progressionAndLootSystem.startReadBook(9))
        assertEquals(TimedActionKind.READ_BOOK, sim.activeCraft?.actionKind)
        // Complete reading
        sim.progressionAndLootSystem.updateActiveCraft(sim.activeCraft!!.duration + 0.2f)
        assertEquals(medBook.maxSkillLevel, sim.skills.getLevel(medBook.targetSkill))
        // Reading again at cap is refused
        assertFalse("Book must not train past maxSkillLevel", sim.progressionAndLootSystem.startReadBook(9))
    }

    @Test
    fun preloadedMagazineSwapFoulingJamClearAndCleaningKitWorkEndToEnd() {
        val sim = newCddaSim()
        buildOpenPlatform(sim)
        for (i in sim.slots.indices) sim.slots[i] = InventorySlot()

        // Put empty 9mm Pistol in hotbar 0 and a pre-loaded 10-round 9mm magazine in pack slot 9
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 0)
        sim.slots[9] = InventorySlot(ItemId.MAG_9MM, 1, durability = 10)
        sim.selectedHotbarIndex = 0

        // Tactical mag swap loads the 10 rounds from spare mag into pistol and leaves empty mag
        sim.progressionAndLootSystem.handleReloadSlot(0)
        assertEquals(10, sim.slots[0].durability)
        assertEquals(0, sim.slots[9].durability)

        // Force heavy fouling and a jam
        sim.slots[0] = sim.slots[0].copy(enchant = CddaFirearmSystem.packState(68, true))
        assertTrue(CddaFirearmSystem.isJammed(sim.slots[0]))
        val ammoBefore = sim.slots[0].durability
        // Firing while jammed refuses to shoot and does not expend ammo or spawn a bullet
        sim.projectiles.clear()
        assertFalse(sim.scavengerItemsHandler.tryFireGun(ItemId.PISTOL, sim.playerX, sim.playerY + 1.5f, sim.playerZ, 0f, 0f, -1f))
        assertEquals(ammoBefore, sim.slots[0].durability)
        assertTrue(sim.projectiles.isEmpty())

        // Clear jam timed action unjams the weapon
        assertTrue(sim.progressionAndLootSystem.startClearJam(0))
        assertEquals(TimedActionKind.CLEAR_JAM, sim.activeCraft?.actionKind)
        sim.progressionAndLootSystem.updateActiveCraft(sim.activeCraft!!.duration + 0.2f)
        assertFalse(CddaFirearmSystem.isJammed(sim.slots[0]))

        // Gun Cleaning Kit wipes fouling back down to 0 and consumes 1 kit from stack
        sim.slots[10] = InventorySlot(ItemId.GUN_CLEANING_KIT, 2)
        assertTrue(sim.progressionAndLootSystem.startCleanFirearm(10))
        assertEquals(TimedActionKind.CLEAN_FIREARM, sim.activeCraft?.actionKind)
        sim.progressionAndLootSystem.updateActiveCraft(sim.activeCraft!!.duration + 0.2f)
        assertEquals(0, CddaFirearmSystem.foulingOf(sim.slots[0]))
        assertEquals(1, sim.slots[10].count)
    }

    @Test
    fun twoTileReachWeaponsAndGrabBreakFreeWork() {
        val sim = newCddaSim()
        buildOpenPlatform(sim)

        assertEquals(2, ItemRegistry.get(ItemId.SPEAR)?.reachTiles)
        assertEquals(2, ItemRegistry.get(ItemId.PIKE)?.reachTiles)
        assertTrue(CombatSkillResolver.meleeReachDistance(ItemId.PIKE) > CombatSkillResolver.meleeReachDistance(ItemId.COMBAT_KNIFE))

        // Active grab + break free shoves nearby grabber back and clears grabbedTimer
        val grabber = ZombieEntityState(
            id = 50,
            variant = ZombieVariant.GRABBER,
            x = sim.playerX + 1.2f,
            y = sim.playerY,
            z = sim.playerZ,
            aiState = ZombieAiState.CHASING,
        )
        sim.zombieAndStealthSystem.zombies.add(grabber)
        sim.cddaSurvival.grabbedTimer = 1.2f
        sim.stamina = 80f
        val startDist = grabber.x - sim.playerX
        assertTrue(sim.zombieAndStealthSystem.tryBreakFreeFromGrab())
        assertEquals(0f, sim.cddaSurvival.grabbedTimer, 0.01f)
        assertTrue("Grabber should be shoved away on break free", (grabber.x - sim.playerX) > startDist + 0.5f)
    }

    @Test
    fun windowCurtainsBlockSightlinesAndCornerPeekingAutoCancelsOnMove() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildOpenPlatform(sim)

        // Place glass wall at (cx+1, cy+1, cz) -> clear LOS
        val wx = cx + 1
        val wy = cy + 1
        assertTrue(sim.world.setBlock(wx, wy, cz, BlockId.CRACKED_GLASS))
        assertTrue(sim.zombieAndStealthSystem.hasLineOfSight(cx + 0.5f, wy + 0.5f, cz + 0.5f, cx + 4.5f, wy + 0.5f, cz + 0.5f))

        // Close curtain -> blocks sightlines while remaining recessed for chunk meshing!
        assertTrue(sim.furnitureSystem.toggleWindowCurtain(wx, wy, cz))
        assertEquals(BlockId.WINDOW_CURTAIN_CLOSED, sim.world.getBlock(wx, wy, cz))
        assertTrue(BlockRegistry.blocksSight(BlockId.WINDOW_CURTAIN_CLOSED))
        assertFalse(sim.zombieAndStealthSystem.hasLineOfSight(cx + 0.5f, wy + 0.5f, cz + 0.5f, cx + 4.5f, wy + 0.5f, cz + 0.5f))

        // Open curtain again -> back to glass
        assertTrue(sim.furnitureSystem.toggleWindowCurtain(wx, wy, cz))
        assertEquals(BlockId.CRACKED_GLASS, sim.world.getBlock(wx, wy, cz))

        // Corner peeking shifts camera eye without moving player collider and cancels when moving
        sim.world.setBlock(cx, wy, cz - 1, BlockId.CINDER_BLOCK) // wall directly ahead (north)
        sim.world.setBlock(cx, wy + 1, cz - 1, BlockId.CINDER_BLOCK)
        sim.yaw = 0f
        val baseEye = sim.getEyePosition()
        assertTrue(sim.furnitureSystem.togglePeek())
        assertTrue(!sim.peekDirLabel.isNullOrEmpty())
        val peekEye = sim.getEyePosition()
        val eyeDelta = abs(peekEye.first - baseEye.first) + abs(peekEye.third - baseEye.third)
        assertTrue("Peek must offset camera eye around corner", eyeDelta > 0.5f)
        // Player movement auto-cancels peek
        sim.input.moveY = 1f
        sim.physicsSystem.updatePlayerPhysics(0.05f)
        assertTrue(sim.peekDirLabel.isNullOrEmpty())
        assertEquals(0f, sim.peekOffsetX, 0.001f)
    }

    @Test
    fun allSevenZombieVariantsHaveDistinctPalettesSpecialAttacksAndRoundTripAppearanceSeed() {
        val sim = newCddaSim()
        buildOpenPlatform(sim)

        // Verify all 12 variants exist (original 7 + Screamer + Smoker + Boomer + Necromancer + Skeletal Juggernaut), evolve on late days, and produce multiple palettes per variant
        assertEquals(12, ZombieVariant.entries.size)
        val day15Weights = ZombieEvolutionTable.weightsForDay(15)
        for (v in ZombieVariant.entries) {
            assertTrue("Missing evolution weight for $v", (day15Weights[v] ?: 0) > 0)
            val distinctPalettes = (0..3).map { seed -> ZombieRigRenderer.paletteFor(v, seed) }.toSet()
            assertTrue("Expected variable color palettes for $v", distinctPalettes.size >= 3)
        }

        // Spitter launches ACID_SPIT projectile & creates caustic AcidPool
        val spitter = ZombieEntityState(
            id = 101,
            variant = ZombieVariant.SPITTER,
            x = sim.playerX + 5.0f,
            y = sim.playerY,
            z = sim.playerZ,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            specialCooldown = 0f,
            appearanceSeed = 1337,
        )
        sim.zombieAndStealthSystem.zombies.add(spitter)
        sim.zombieAndStealthSystem.update(0.05f)
        assertTrue(sim.projectiles.any { it.kind == ProjectileKind.ACID_SPIT })

        // Acid pool burns player's leg when standing in it
        sim.zombieAndStealthSystem.spawnAcidPool(sim.playerX, sim.playerY, sim.playerZ)
        val healthBefore = sim.health
        sim.zombieAndStealthSystem.updateAcidPools(0.1f)
        assertTrue("Acid pool should damage player standing inside", sim.health < healthBefore)

        // Shocker launches ELECTRIC_BOLT
        sim.projectiles.clear()
        val shocker = ZombieEntityState(
            id = 102,
            variant = ZombieVariant.SHOCKER,
            x = sim.playerX - 4.0f,
            y = sim.playerY,
            z = sim.playerZ,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            specialCooldown = 0f,
            appearanceSeed = 2025,
        )
        sim.zombieAndStealthSystem.zombies.add(shocker)
        sim.zombieAndStealthSystem.update(0.05f)
        assertTrue(sim.projectiles.any { it.kind == ProjectileKind.ELECTRIC_BOLT })

        // Serialization preserves appearanceSeed & all 7 variants
        val blob = ZombieEvolutionTable.serializeEntities(sim.zombieAndStealthSystem.zombies, emptyList())
        val restoredZombies = mutableListOf<ZombieEntityState>()
        val restoredCorpses = mutableListOf<com.example.game.core.ZombieCorpseState>()
        var idSeq = 500
        ZombieEvolutionTable.deserializeEntities(blob, restoredZombies, restoredCorpses) { idSeq++ }
        assertEquals(2, restoredZombies.size)
        assertEquals(1337, restoredZombies.first { it.variant == ZombieVariant.SPITTER }.appearanceSeed)
        assertEquals(2025, restoredZombies.first { it.variant == ZombieVariant.SHOCKER }.appearanceSeed)
    }

    @Test
    fun smokeChokesUnmaskedPlayerFilteredByGasMaskAndUnsupportedRoofCollapsesIntoRubble() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildOpenPlatform(sim, halfSize = 10)

        // 1. Dense smoke blocks zombie LOS and drains stamina/emits cough noise without Gas Mask
        sim.farmingAndFireSystem.spawnSmokeCloud(sim.playerX, sim.playerY + 1.4f, sim.playerZ, density = 0.95f, ttl = 10f)
        val density = sim.farmingAndFireSystem.sampleSmokeDensityAt(sim.playerX, sim.playerY + 1.4f, sim.playerZ)
        assertTrue("Smoke density should be high at player eye level", density >= 0.7f)
        assertFalse(sim.zombieAndStealthSystem.hasLineOfSight(sim.playerX - 2f, sim.playerY + 1.4f, sim.playerZ, sim.playerX + 2f, sim.playerY + 1.4f, sim.playerZ))

        val staminaBefore = sim.stamina
        sim.zombieAndStealthSystem.lastNoiseDb = 0f
        sim.farmingAndFireSystem.updateSmokeClouds(0.5f)
        assertTrue("Unmasked player should lose stamina in choking smoke", sim.stamina < staminaBefore)
        assertTrue("Coughing should emit loud noise", sim.zombieAndStealthSystem.lastNoiseDb >= 40f)

        // Equipping Gas Mask protects completely against smoke stamina drain & damage
        sim.slots[ArmorSlot.HELMET.slotIndex] = InventorySlot(ItemId.GAS_MASK, 1, durability = 120)
        assertTrue(sim.farmingAndFireSystem.hasGasMaskEquipped())
        val staminaMaskedBefore = sim.stamina
        val healthMaskedBefore = sim.health
        sim.farmingAndFireSystem.updateSmokeClouds(0.5f)
        assertEquals(staminaMaskedBefore, sim.stamina, 0.01f)
        assertEquals(healthMaskedBefore, sim.health, 0.01f)

        // 2. Structural collapse: unsupported ceiling above removed pillar collapses into RUBBLE_PILE
        // Build a 3x3 plank roof at (cy+3) supported ONLY by a single pillar at (cx+3, cy+1..cy+2, cz)
        val px = cx + 3
        sim.world.setBlock(px, cy + 1, cz, BlockId.OAK_LOG)
        sim.world.setBlock(px, cy + 2, cz, BlockId.OAK_LOG)
        for (rx in (px - 1)..(px + 1)) for (rz in (cz - 1)..(cz + 1)) {
            sim.world.setBlock(rx, cy + 3, rz, BlockId.OAK_PLANKS)
        }
        // While pillar is intact, nothing collapses
        assertEquals(0, sim.farmingAndFireSystem.checkStructuralCollapse(px, cy, cz))
        // Remove the load-bearing pillar -> roof collapses!
        sim.world.setBlock(px, cy + 1, cz, BlockId.AIR)
        sim.world.setBlock(px, cy + 2, cz, BlockId.AIR)
        val collapsed = sim.farmingAndFireSystem.checkStructuralCollapse(px, cy + 2, cz)
        assertEquals("All 9 unsupported roof blocks must collapse", 9, collapsed)
        assertEquals(BlockId.AIR, sim.world.getBlock(px, cy + 3, cz))
        assertEquals(BlockId.RUBBLE_PILE, sim.world.getBlock(px, cy + 1, cz))
    }
}
