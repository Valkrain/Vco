package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CddaInventoryControls
import com.example.game.core.CddaLootTables
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaTerminalSystem
import com.example.game.core.CddaTileId
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CombatSkillResolver
import com.example.game.core.CommandBus
import com.example.game.core.ContainerCoord
import com.example.game.core.ContextActionKind
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.ProficiencyId
import com.example.game.core.RaycastHit
import com.example.game.core.SkillCategory
import com.example.game.core.SkillId
import com.example.game.core.TerminalState
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.ProjectileKind
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt
import kotlin.random.Random

class CddaPhase3CombatAndComputersTest {

    private fun newCddaSim(seed: Long = 4242L): GameSimulation {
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
        return sim
    }

    private fun buildOpenPlatform(sim: GameSimulation, cx: Int, cy: Int, cz: Int, halfSize: Int = 6) {
        for (x in (cx - halfSize)..(cx + halfSize)) {
            for (z in (cz - halfSize)..(cz + halfSize)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 4)) {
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
    }

    @Test
    fun allPhase3SkillsAndProficienciesAreRegisteredAndEncoded() {
        val expectedSkills = listOf(
            SkillId.MELEE, SkillId.UNARMED, SkillId.BASHING, SkillId.CUTTING, SkillId.PIERCING, SkillId.DODGE,
            SkillId.MARKSMANSHIP, SkillId.ARCHERY, SkillId.THROWING, SkillId.HANDGUNS, SkillId.SMGS,
            SkillId.SHOTGUNS, SkillId.RIFLES, SkillId.LAUNCHERS,
            SkillId.COMPUTERS,
        )
        for (skill in expectedSkills) {
            assertTrue("Missing skill $skill", SkillId.entries.contains(skill))
        }
        assertTrue(SkillId.entries.none { it.name in setOf("DRIVING", "SOCIAL", "BARTERING") })
        assertTrue(SkillId.entries.any { it.category == SkillCategory.COMBAT })
        assertTrue(SkillId.entries.any { it.category == SkillCategory.RANGED })
        assertTrue(SkillId.entries.any { it.category == SkillCategory.SOCIAL_TECH })

        val expectedProfs = listOf(
            ProficiencyId.MELEE_FORM,
            ProficiencyId.CRITICAL_STRIKES,
            ProficiencyId.EVASIVE_FOOTWORK,
            ProficiencyId.RECOIL_CONTROL,
            ProficiencyId.MARKSMANS_EYE,
            ProficiencyId.ORDNANCE_HANDLING,
            ProficiencyId.SYSTEM_HACKING,
            ProficiencyId.SECURITY_BYPASS,
        )
        for (prof in expectedProfs) {
            assertTrue("Missing proficiency $prof", ProficiencyId.entries.contains(prof))
        }

        val skills = PlayerSkills()
        skills.adjustXp(SkillId.SMGS, 240)
        skills.adjustXp(SkillId.COMPUTERS, 150)
        skills.adjustProficiencyXp(ProficiencyId.EVASIVE_FOOTWORK, 65)
        val encoded = skills.encode()
        val decoded = PlayerSkills()
        decoded.decode(encoded)
        assertEquals(240, decoded.getXp(SkillId.SMGS))
        assertEquals(150, decoded.getXp(SkillId.COMPUTERS))
        assertEquals(65, decoded.getProficiencyXp(ProficiencyId.EVASIVE_FOOTWORK))
    }

    @Test
    fun phase3GearCatalogSpecsRecipesAndReloadWork() {
        val gearIds = listOf(
            ItemId.COMBAT_KNIFE, ItemId.SPEAR, ItemId.SMG,
            ItemId.GRENADE_LAUNCHER, ItemId.GRENADE_40MM, ItemId.CDDA_COMPUTER_TERMINAL,
        )
        for (id in gearIds) {
            assertNotNull("Missing ItemDef for $id", ItemRegistry.get(id))
            val spec = CddaWeightAndEncumbrance.specFor(id)
            assertTrue("Weight must be > 0 for $id", spec.weightGrams > 0)
            assertTrue("Volume must be > 0 for $id", spec.volumeMl > 0)
        }
        for (recipeId in listOf("cdda_combat_knife", "cdda_spear", "cdda_smg", "cdda_grenade_launcher", "cdda_grenade_40mm")) {
            assertNotNull("Missing recipe $recipeId", CddaRecipeCatalog.findById(recipeId))
        }

        val sim = newCddaSim()
        sim.slots[0] = InventorySlot(ItemId.SMG, 1, durability = 0)
        sim.slots[9] = InventorySlot(ItemId.AMMO_9MM, 30)
        sim.slots[1] = InventorySlot(ItemId.GRENADE_LAUNCHER, 1, durability = 0)
        sim.slots[10] = InventorySlot(ItemId.GRENADE_40MM, 6)

        val smgSpec = CddaInventoryControls.loadedGearSpecFor(ItemId.SMG)
        assertNotNull(smgSpec)
        assertEquals(24, smgSpec!!.maxUnits)
        assertEquals(ItemId.AMMO_9MM, smgSpec.loadItemId)

        sim.progressionAndLootSystem.handleReloadSlot(0)
        assertEquals(24, sim.slots[0].durability)
        assertEquals(6, sim.slots[9].count)
        assertTrue("Reloading SMG should grant positive SMGS XP", sim.skills.getXp(SkillId.SMGS) > 0)

        sim.progressionAndLootSystem.handleUnloadSlot(0)
        assertEquals(0, sim.slots[0].durability)
        assertEquals(30, sim.slots[9].count + sim.slots.filter { it.itemId == ItemId.AMMO_9MM && it != sim.slots[9] }.sumOf { it.count })

        sim.progressionAndLootSystem.handleReloadSlot(1)
        assertEquals(4, sim.slots[1].durability)
        assertEquals(2, sim.slots[10].count)
        assertTrue("Reloading Grenade Launcher should grant positive LAUNCHERS XP", sim.skills.getXp(SkillId.LAUNCHERS) > 0)
    }

    @Test
    fun combatSkillScalingImprovesDamageCritSpreadAndCadence() {
        val rookie = PlayerSkills()
        val veteran = PlayerSkills()
        veteran.adjustXp(SkillId.MELEE, 700)
        veteran.adjustXp(SkillId.PIERCING, 700)
        veteran.adjustProficiencyXp(ProficiencyId.MELEE_FORM, 100)
        veteran.adjustProficiencyXp(ProficiencyId.CRITICAL_STRIKES, 100)
        veteran.adjustXp(SkillId.MARKSMANSHIP, 700)
        veteran.adjustXp(SkillId.SMGS, 700)
        veteran.adjustProficiencyXp(ProficiencyId.MARKSMANS_EYE, 100)
        veteran.adjustProficiencyXp(ProficiencyId.RECOIL_CONTROL, 100)

        assertEquals(SkillId.CUTTING, CombatSkillResolver.meleeSkillForItem(ItemId.COMBAT_KNIFE))
        assertEquals(SkillId.PIERCING, CombatSkillResolver.meleeSkillForItem(ItemId.SPEAR))
        assertEquals(SkillId.BASHING, CombatSkillResolver.meleeSkillForItem(ItemId.CROWBAR))
        assertEquals(SkillId.UNARMED, CombatSkillResolver.meleeSkillForItem(0))

        val rMelee = CombatSkillResolver.meleeProfile(ItemId.SPEAR, rookie)
        val vMelee = CombatSkillResolver.meleeProfile(ItemId.SPEAR, veteran)
        assertTrue(vMelee.damageMultiplier > rMelee.damageMultiplier)
        assertTrue(vMelee.critChance > rMelee.critChance)
        assertTrue(vMelee.cooldownMultiplier < rMelee.cooldownMultiplier)

        val rSmg = CombatSkillResolver.rangedProfile(ItemId.SMG, rookie)
        val vSmg = CombatSkillResolver.rangedProfile(ItemId.SMG, veteran)
        assertTrue(vSmg.damageMultiplier > rSmg.damageMultiplier)
        assertTrue(vSmg.spreadMultiplier < rSmg.spreadMultiplier)
        assertTrue(vSmg.cooldownMultiplier < rSmg.cooldownMultiplier)
        assertTrue(vSmg.velocityMultiplier > rSmg.velocityMultiplier)

        val (rookieReload, _) = CombatSkillResolver.reloadTimeAndXp(ItemId.SMG, 24, rookie)
        val (vetReload, _) = CombatSkillResolver.reloadTimeAndXp(ItemId.SMG, 24, veteran)
        assertTrue(vetReload < rookieReload)
    }

    @Test
    fun smgAndGrenadeLauncherFireAndGrantPositiveXp() {
        val sim = newCddaSim()
        buildOpenPlatform(sim, 0, 10, 0)
        sim.slots[0] = InventorySlot(ItemId.SMG, 1, durability = 10)
        sim.selectedHotbarIndex = 0
        assertTrue(sim.scavengerItemsHandler.isFirearm(ItemId.SMG))
        assertTrue(sim.scavengerItemsHandler.isFirearm(ItemId.GRENADE_LAUNCHER))
        val beforeProjCount = sim.projectiles.size
        assertTrue(sim.scavengerItemsHandler.tryFireGun(ItemId.SMG, 0.5f, 12.6f, 0.5f, 0f, 0f, -1f))
        assertEquals(9, sim.slots[0].durability)
        assertTrue(sim.skills.getXp(SkillId.SMGS) > 0)
        assertTrue(sim.skills.getXp(SkillId.MARKSMANSHIP) > 0)
        assertEquals(beforeProjCount + 1, sim.projectiles.size)

        // Fire 40mm Grenade Launcher
        sim.bowCooldown = 0f
        sim.slots[1] = InventorySlot(ItemId.GRENADE_LAUNCHER, 1, durability = 2)
        sim.selectedHotbarIndex = 1
        assertTrue(sim.scavengerItemsHandler.tryFireGun(ItemId.GRENADE_LAUNCHER, 0.5f, 12.6f, 0.5f, 0f, 0f, -1f))
        assertEquals(1, sim.slots[1].durability)
        val grenade = sim.projectiles.last()
        assertEquals(ProjectileKind.GRENADE, grenade.kind)
        assertEquals(0, grenade.bouncesLeft) // impact detonating
        assertTrue(sim.skills.getXp(SkillId.LAUNCHERS) > 0)

        // Whiff swing with Combat Knife still gives positive XP
        sim.selectedHotbarIndex = 2
        sim.slots[2] = InventorySlot(ItemId.COMBAT_KNIFE, 1)
        sim.attackCooldown = 0f
        sim.input.attackQueued = true
        sim.worldInteractionSystem.updateRaycastAndActions(0.02f)
        assertTrue("Whiffing knife should award positive MELEE XP", sim.skills.getXp(SkillId.MELEE) > 0)
        assertTrue("Whiffing knife should award positive CUTTING XP", sim.skills.getXp(SkillId.CUTTING) > 0)
    }

    @Test
    fun automaticDodgeSidestepsInOpenSpaceGrazesWhenBoxedInAndIgnoresHazards() {
        val sim = newCddaSim(seed = 99L)
        val cx = floor(sim.world.spawnX).toInt()
        val cy = floor(sim.world.spawnY).toInt() + 4
        val cz = floor(sim.world.spawnZ).toInt()
        buildOpenPlatform(sim, cx, cy, cz, halfSize = 5)
        // Raise Dodge to max + Evasive Footwork so dodge triggers reliably across attempts
        sim.skills.adjustXp(SkillId.DODGE, 1000)
        sim.skills.adjustProficiencyXp(ProficiencyId.EVASIVE_FOOTWORK, 100)
        val startX = sim.playerX
        val startZ = sim.playerZ
        val startHp = sim.health

        // Open space sidestep from threat to the north
        var dodged = false
        for (i in 0 until 20) {
            sim.invulnTimer = 0f
            sim.health = startHp
            sim.playerX = startX
            sim.playerZ = startZ
            sim.physicsSystem.damagePlayer(6f, threatX = startX, threatZ = startZ - 4f, dodgeable = true)
            val moved = sqrt((sim.playerX - startX) * (sim.playerX - startX) + (sim.playerZ - startZ) * (sim.playerZ - startZ))
            if (moved > 0.35f && sim.health == startHp) {
                dodged = true
                // Sidestep should be perpendicular (lateral X) rather than straight backward/forward
                assertTrue("Expected lateral sidestep", abs(sim.playerX - startX) > abs(sim.playerZ - startZ))
                break
            }
        }
        assertTrue("Expected high-skill player to automatically sidestep dodge in open space", dodged)

        // Box player in on left & right walls so sidestep is blocked -> graze (50% damage)
        sim.playerX = startX
        sim.playerY = cy + 1.0f
        sim.playerZ = startZ
        for (y in (cy + 1)..(cy + 3)) {
            for (z in (cz - 2)..(cz + 2)) {
                sim.world.setBlock(cx - 1, y, z, BlockId.CINDER_BLOCK)
                sim.world.setBlock(cx + 1, y, z, BlockId.CINDER_BLOCK)
            }
        }
        assertTrue(sim.isBlockSolidForMovement(cx - 1, cy + 1, cz))
        assertTrue(sim.isBlockSolidForMovement(cx + 1, cy + 1, cz))
        val armor = InventoryOps.totalArmorDefense(sim.slots)
        val armorScale = 1f - (armor / 28f).coerceIn(0f, 0.68f)
        val expectedGraze = (8f * CombatSkillResolver.GRAZE_DAMAGE_FACTOR * armorScale).coerceAtLeast(1f)
        var grazed = false
        for (i in 0 until 20) {
            sim.invulnTimer = 0f
            sim.health = 20f
            sim.playerX = startX
            sim.playerZ = startZ
            sim.physicsSystem.damagePlayer(8f, threatX = startX, threatZ = startZ - 4f, dodgeable = true)
            val taken = 20f - sim.health
            if (abs(taken - expectedGraze) < 0.05f) {
                grazed = true
                assertEquals(startX, sim.playerX, 0.05f)
                break
            }
        }
        assertTrue("Expected boxed-in dodge to graze for 50% damage without clipping through walls", grazed)

        // Environmental hazards are NOT dodgeable even with maxed Dodge skill
        sim.invulnTimer = 0f
        sim.health = 20f
        sim.playerX = startX
        sim.playerZ = startZ
        sim.physicsSystem.damagePlayer(6f, dodgeable = false)
        assertTrue("Hazard damage must not be dodged", sim.health < 20f)
    }

    @Test
    fun computerTerminalPromptHackSuccessFailLockoutAndLootWork() {
        val sim = newCddaSim()
        val cx = floor(sim.world.spawnX).toInt()
        val cy = floor(sim.world.spawnY).toInt() + 4
        val cz = floor(sim.world.spawnZ).toInt()
        buildOpenPlatform(sim, cx, cy, cz)
        sim.world.setBlock(cx, cy + 1, cz - 2, BlockId.COMPUTER_TERMINAL)
        val coord = ContainerCoord(cx, cy + 1, cz - 2)

        assertEquals(TerminalState.UNHACKED, CddaTerminalSystem.stateAt(coord, sim.unlockedContainers, sim.terminalLockouts))
        val preview = CddaTerminalSystem.previewHack(UrbanDistrict.COMMERCIAL, sim.skills)
        assertTrue(preview.successPercent in 22..98)
        assertTrue(preview.durationSeconds >= 1.3f)

        // Failed hack never lowers XP and sets lockout cooldown
        val failOutcome = CddaTerminalSystem.resolveHack(preview.copy(successChance = 0f), Random(1))
        assertFalse(failOutcome.succeeded)
        assertTrue(failOutcome.skillXpGain > 0)
        assertTrue(failOutcome.lockoutSeconds > 0f)
        assertTrue(failOutcome.profXpGains.values.all { it > 0 })

        // Verify simulation prompt + timed hack action
        sim.targetHit = RaycastHit(cx, cy + 1, cz - 2, 0, 0, 1, 2f)
        val prompt = sim.worldInteractionSystem.computeContextPrompt()
        assertNotNull(prompt)
        assertEquals(ContextActionKind.HACK_TERMINAL, prompt!!.kind)
        assertTrue("Expected % odds in terminal prompt", prompt.label.contains("%"))

        assertTrue(sim.progressionAndLootSystem.startHackTerminal(cx, cy + 1, cz - 2))
        assertEquals(TimedActionKind.HACK_TERMINAL, sim.activeCraft?.actionKind)

        // Raise Computers skill below MAX_XP (1000) so we can verify positive XP award on hack
        sim.skills.adjustXp(SkillId.COMPUTERS, 500)
        val beforeHackXp = sim.skills.getXp(SkillId.COMPUTERS)
        sim.skills.adjustProficiencyXp(ProficiencyId.SYSTEM_HACKING, 50)
        sim.skills.adjustProficiencyXp(ProficiencyId.SECURITY_BYPASS, 50)
        sim.activeCraft = sim.activeCraft?.copy(
            terminalPreview = preview.copy(successChance = 1f),
            duration = 0.2f,
            elapsed = 0f,
        )
        sim.progressionAndLootSystem.updateActiveCraft(0.25f)
        assertEquals(TerminalState.HACKED, CddaTerminalSystem.stateAt(coord, sim.unlockedContainers, sim.terminalLockouts))
        assertTrue("Hacking terminal should award Computers XP", sim.skills.getXp(SkillId.COMPUTERS) > beforeHackXp)

        // Verify lockout decays with advanceCddaTime
        val lockCoord = ContainerCoord(cx + 2, cy + 1, cz - 2)
        sim.terminalLockouts[lockCoord] = 10f
        sim.advanceCddaTime(11f)
        assertEquals(TerminalState.UNHACKED, CddaTerminalSystem.stateAt(lockCoord, sim.unlockedContainers, sim.terminalLockouts))

        // Verify tile IDs and loot pool
        assertTrue(CddaTileId.COMPUTER_TERMINAL in CddaTileId.FIRST..CddaTileId.LAST)
        assertTrue(CddaTileId.COMPUTER_TERMINAL_HACKED in CddaTileId.FIRST..CddaTileId.LAST)
        val drops = CddaLootTables.rollLoot(BlockId.COMPUTER_TERMINAL, UrbanDistrict.INDUSTRIAL, Random(7))
        assertTrue(drops.isNotEmpty())
        assertTrue(drops.all { ItemRegistry.get(it.itemId) != null })
        assertTrue("Tile ID must stay under 512 atlas limit", CddaTileId.LAST < 512)
    }
}
