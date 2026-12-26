package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalKind
import com.example.game.core.CommandBus
import com.example.game.core.CreatureAnatomy
import com.example.game.core.CreatureBodyPartMath
import com.example.game.core.CreatureBodyState
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.LimbZone
import com.example.game.core.ProgressionRegistry
import com.example.game.core.SegmentCondition
import com.example.game.core.WorldMode
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieEvolutionTable
import com.example.game.core.ZombieVariant
import com.example.game.sim.ActiveBossState
import com.example.game.sim.ActiveDragonState
import com.example.game.sim.GameSimulation
import com.example.game.sim.PassiveAnimalEntityState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatureBodyPartDamageTest {

    private fun newSim(mode: WorldMode = WorldMode.TIME_FREEZE_DEBUG, seed: Long = 8080L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(mode, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    @Test
    fun hitLocalizationResolvesDistinctBodySegmentsAcrossAnatomies() {
        // Standing humanoid facing -Z (yaw = 0 -> fwd = -Z, right = +X)
        assertEquals(
            LimbZone.HEAD,
            CreatureBodyPartMath.pickZoneFromHit(0f, 1.72f, 0f, 0f, 0f, 0f, 0f, 1.9f, CreatureAnatomy.HUMANOID),
        )
        assertEquals(
            LimbZone.TORSO,
            CreatureBodyPartMath.pickZoneFromHit(0f, 1.05f, 0f, 0f, 0f, 0f, 0f, 1.9f, CreatureAnatomy.HUMANOID),
        )
        assertEquals(
            LimbZone.LEFT_ARM,
            CreatureBodyPartMath.pickZoneFromHit(-0.35f, 1.15f, 0f, 0f, 0f, 0f, 0f, 1.9f, CreatureAnatomy.HUMANOID),
        )
        assertEquals(
            LimbZone.RIGHT_ARM,
            CreatureBodyPartMath.pickZoneFromHit(0.35f, 1.15f, 0f, 0f, 0f, 0f, 0f, 1.9f, CreatureAnatomy.HUMANOID),
        )
        assertEquals(
            LimbZone.LEFT_LEG,
            CreatureBodyPartMath.pickZoneFromHit(-0.18f, 0.35f, 0f, 0f, 0f, 0f, 0f, 1.9f, CreatureAnatomy.HUMANOID),
        )
        assertEquals(
            LimbZone.RIGHT_LEG,
            CreatureBodyPartMath.pickZoneFromHit(0.18f, 0.35f, 0f, 0f, 0f, 0f, 0f, 1.9f, CreatureAnatomy.HUMANOID),
        )

        // Dragon wings map to LEFT_ARM / RIGHT_ARM when hit laterally
        assertEquals(
            LimbZone.LEFT_ARM,
            CreatureBodyPartMath.pickZoneFromHit(-2.4f, 10f, 0f, 0f, 10f, 0f, 0f, 2.6f, CreatureAnatomy.DRAGON),
        )
        assertEquals(
            LimbZone.RIGHT_ARM,
            CreatureBodyPartMath.pickZoneFromHit(2.4f, 10f, 0f, 0f, 10f, 0f, 0f, 2.6f, CreatureAnatomy.DRAGON),
        )
        assertEquals(
            LimbZone.HEAD,
            CreatureBodyPartMath.pickZoneFromHit(0f, 10.4f, -3.2f, 0f, 10f, 0f, 0f, 2.6f, CreatureAnatomy.DRAGON),
        )

        // Aquatic head & tail fluke
        assertEquals(
            LimbZone.HEAD,
            CreatureBodyPartMath.pickZoneFromHit(0f, 0.3f, -0.5f, 0f, 0f, 0f, 0f, 0.7f, CreatureAnatomy.AQUATIC, entityWidth = 0.8f),
        )
        assertEquals(
            LimbZone.RIGHT_LEG,
            CreatureBodyPartMath.pickZoneFromHit(0f, 0.3f, 0.65f, 0f, 0f, 0f, 0f, 0.7f, CreatureAnatomy.AQUATIC, entityWidth = 0.8f),
        )
    }

    @Test
    fun wildlifeSegmentsCanBeInjuredAndSlowedButNeverDestroyed() {
        val sim = newSim(WorldMode.CLASSIC)
        val cow = PassiveAnimalEntityState(
            id = 501,
            kind = AnimalKind.COW,
            x = sim.playerX + 2f,
            y = sim.playerY,
            z = sim.playerZ,
            yaw = 0f,
            hp = 40f,
            maxHp = 40f,
            body = CreatureBodyState(40f, CreatureAnatomy.QUADRUPED, allowDestruction = false),
        )
        sim.animals.add(cow)

        assertEquals(1.0f, cow.body.speedMultiplier(), 0.001f)
        // Massive strike to hind left leg injures it severely but NEVER destroys/severs it on wildlife
        sim.combatAndAiSystem.applyDamageToAnimal(cow, 18f, hitZone = LimbZone.LEFT_LEG)
        assertTrue(cow.body.isInjured(LimbZone.LEFT_LEG))
        assertFalse(cow.body.isDestroyed(LimbZone.LEFT_LEG))
        assertEquals(0, cow.body.destroyedCount())
        assertTrue("Injured leg should reduce wildlife speed", cow.body.speedMultiplier() < 0.92f)
        assertEquals(SegmentCondition.INJURED, cow.body.segment(LimbZone.LEFT_LEG).condition)
        assertNotNull(sim.recentTargetCreatureHud)
        assertFalse(sim.recentTargetCreatureHud!!.isMonster)

        // Bird wing injury lowers wingEfficiency without ever destroying the wing
        val birdBody = CreatureBodyState(10f, CreatureAnatomy.AVIAN, allowDestruction = false)
        val res = birdBody.applyHit(LimbZone.LEFT_ARM, 99f, isCrit = true)
        assertFalse(res.newlyDestroyed)
        assertFalse(birdBody.isDestroyed(LimbZone.LEFT_ARM))
        assertTrue(birdBody.isSeverelyInjured(LimbZone.LEFT_ARM))
        assertTrue(birdBody.wingEfficiency() < 0.85f)
    }

    @Test
    fun zombieLegsSeveredCreatesCrawlerAndPreservesDestroyedLimbMaskAcrossCorpseAndSave() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val zs = sim.zombieAndStealthSystem
        zs.zombies.clear()
        zs.corpses.clear()
        val z = ZombieEntityState(
            id = 9001,
            variant = ZombieVariant.BRUTE,
            x = sim.playerX + 3f,
            y = sim.playerY,
            z = sim.playerZ,
            hp = ZombieVariant.BRUTE.maxHp,
        )
        zs.zombies.add(z)

        // Destroy both legs without killing the Brute outright
        val legBurst = ZombieVariant.BRUTE.maxHp * 0.30f
        zs.damageZombie(z, legBurst, 0f, 0f, isCrit = true, hitZone = LimbZone.LEFT_LEG)
        assertTrue("Left leg should be severed", z.body.isDestroyed(LimbZone.LEFT_LEG))
        assertFalse("One leg lost is not yet a crawler", z.body.isCrawler())
        assertTrue(z.body.speedMultiplier() < 0.70f)

        zs.damageZombie(z, legBurst, 0f, 0f, isCrit = true, hitZone = LimbZone.RIGHT_LEG)
        assertTrue("Right leg should be severed", z.body.isDestroyed(LimbZone.RIGHT_LEG))
        assertTrue("Both legs destroyed turns monster into crawler", z.body.isCrawler())
        assertEquals(0.24f, z.body.speedMultiplier(), 0.001f)
        assertTrue(sim.recentTargetCreatureHud?.isCrawler == true)

        // Serialize and deserialize round-trip preserves exact limb destruction
        val encoded = ZombieEvolutionTable.serializeEntities(zs.zombies, zs.corpses)
        val restoredZombies = mutableListOf<ZombieEntityState>()
        val restoredCorpses = mutableListOf<ZombieCorpseState>()
        var idGen = 1
        ZombieEvolutionTable.deserializeEntities(encoded, restoredZombies, restoredCorpses) { idGen++ }
        assertEquals(1, restoredZombies.size)
        assertTrue(restoredZombies.first().body.isCrawler())
        assertTrue(restoredZombies.first().body.isDestroyed(LimbZone.LEFT_LEG))
        assertTrue(restoredZombies.first().body.isDestroyed(LimbZone.RIGHT_LEG))

        // Kill via torso and confirm corpse inherits destroyedLimbMask and isn't auto-pulped
        zs.damageZombie(z, ZombieVariant.BRUTE.maxHp * 2f, 0f, 0f, isCrit = false, hitZone = LimbZone.TORSO)
        assertTrue(zs.corpses.isNotEmpty())
        val corpse = zs.corpses.last()
        assertFalse(corpse.isPulped)
        val expectedMask = (1 shl LimbZone.LEFT_LEG.ordinal) or (1 shl LimbZone.RIGHT_LEG.ordinal)
        assertTrue((corpse.destroyedLimbMask and expectedMask) == expectedMask)
    }

    @Test
    fun grabberLosesGrabWhenBothArmsDestroyedAndHeadDestructionDecapitatesZombie() {
        val sim = newSim(WorldMode.TIME_FREEZE_DEBUG)
        val zs = sim.zombieAndStealthSystem

        val grabber = ZombieEntityState(
            id = 9002,
            variant = ZombieVariant.GRABBER,
            x = sim.playerX + 2f,
            y = sim.playerY,
            z = sim.playerZ,
            hp = ZombieVariant.GRABBER.maxHp,
        )
        zs.zombies.add(grabber)
        assertTrue(grabber.body.canGrab())

        val armBurst = ZombieVariant.GRABBER.maxHp * 0.30f
        zs.damageZombie(grabber, armBurst, 0f, 0f, isCrit = true, hitZone = LimbZone.LEFT_ARM)
        zs.damageZombie(grabber, armBurst, 0f, 0f, isCrit = true, hitZone = LimbZone.RIGHT_ARM)
        assertFalse("Grabber without arms cannot grab", grabber.body.canGrab())
        assertTrue("Severed arms significantly reduce attack damage", grabber.body.attackDamageMultiplier() <= 0.45f)

        // Head destruction on standard zombie decapitates & neutralizes corpse immediately
        val shambler = ZombieEntityState(
            id = 9003,
            variant = ZombieVariant.SHAMBLER,
            x = sim.playerX + 2.5f,
            y = sim.playerY,
            z = sim.playerZ,
            hp = ZombieVariant.SHAMBLER.maxHp,
        )
        zs.zombies.add(shambler)
        zs.damageZombie(shambler, ZombieVariant.SHAMBLER.maxHp * 0.50f, 0f, 0f, isCrit = true, hitZone = LimbZone.HEAD)
        assertFalse("Decapitated zombie should be dead", zs.zombies.any { it.id == shambler.id })
        val corpse = zs.corpses.lastOrNull { it.variant == ZombieVariant.SHAMBLER }
        assertNotNull(corpse)
        assertTrue("Decapitated zombie corpse should be neutralized (pulped)", corpse!!.isPulped)
    }

    @Test
    fun bossAndDragonSegmentsCanBeDestroyedWithTacticalEffects() {
        val sim = newSim(WorldMode.CLASSIC)
        val bossDef = ProgressionRegistry.bosses.first()
        val boss = ActiveBossState(
            def = bossDef,
            x = sim.playerX + 3f,
            y = sim.playerY,
            z = sim.playerZ,
            yaw = 0f,
            hp = bossDef.maxHp,
        )
        sim.activeBoss = boss

        // Destroy left leg on boss -> speed slowdown
        val segDmg = bossDef.maxHp * 0.45f
        sim.combatAndAiSystem.applyDamageToBoss(boss, segDmg * 0.6f, hitZone = LimbZone.LEFT_LEG)
        sim.combatAndAiSystem.applyDamageToBoss(boss, segDmg * 0.6f, hitZone = LimbZone.LEFT_LEG)
        assertTrue(boss.body.isDestroyed(LimbZone.LEFT_LEG))
        assertTrue(boss.body.speedMultiplier() < 0.70f)

        // Dragon wing destruction cuts flight/wingEfficiency cleanly
        val dragon = ActiveDragonState(
            x = sim.playerX,
            y = sim.playerY + 12f,
            z = sim.playerZ,
            hp = 180f,
            maxHp = 180f,
            crystals = emptyList(),
        )
        sim.activeDragon = dragon
        assertEquals(1.0f, dragon.body.wingEfficiency(), 0.001f)
        sim.combatAndAiSystem.applyDamageToDragon(dragon, 70f, hitZone = LimbZone.LEFT_ARM)
        assertTrue("Heavy wing hit should destroy dragon wing", dragon.body.isDestroyed(LimbZone.LEFT_ARM))
        assertTrue("Destroyed wing reduces wingEfficiency", dragon.body.wingEfficiency() <= 0.65f)
    }

    @Test
    fun playerLimbsTakeLocalizedDamageInNonCddaAndCddaModesAndResetOnRespawn() {
        val sim = newSim(WorldMode.CLASSIC)
        val initialLegHp = sim.cddaSurvival.limb(LimbZone.LEFT_LEG).currentHp
        sim.physicsSystem.damagePlayer(6f, forcedLimb = LimbZone.LEFT_LEG)
        assertTrue(
            "Player leg should take localized damage even in Classic mode",
            sim.cddaSurvival.limb(LimbZone.LEFT_LEG).currentHp < initialLegHp,
        )
        sim.worldPersistenceSystem.pushHudSnapshot()
        assertTrue(sim.cddaSurvival.limb(LimbZone.LEFT_LEG).ratio < 1f)

        // Respawn restores all player limbs
        sim.physicsSystem.respawnPlayer()
        assertEquals(1f, sim.cddaSurvival.limb(LimbZone.LEFT_LEG).ratio, 0.001f)
    }

    @Test
    fun traditionalAndOneBlockBossesAndDragonAreDisabledInCddaMode() {
        var latestHud: HudSnapshot? = null
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val commands = CommandBus()
        val sim = GameSimulation(
            input = InputState(),
            commands = commands,
            audio = audio,
            onHudUpdate = { latestHud = it },
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 4242L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false

        val bossDef = ProgressionRegistry.bosses.first()
        // Direct summon & portal calls must be no-ops in CDDA
        sim.combatAndAiSystem.handleSummonBoss(bossDef.id)
        sim.worldInteractionSystem.handleSocketEnderEye()
        sim.worldInteractionSystem.handleEnterEndPortal()
        assertNull("Boss must not spawn via direct summon in CDDA", sim.activeBoss)
        assertNull("Ender Void Dragon must not spawn via portal in CDDA", sim.activeDragon)

        // Command-bus invocations must also be ignored
        commands.post(GameCommand.SummonBoss(bossDef.id))
        commands.post(GameCommand.SocketEnderEye)
        commands.post(GameCommand.EnterEndPortal)
        sim.step(0.05f)
        assertNull("Boss must not spawn via SummonBoss command in CDDA", sim.activeBoss)
        assertNull("Dragon must not spawn via EnterEndPortal command in CDDA", sim.activeDragon)

        // Even if injected into state, step() clears them and HUD never exposes them
        sim.activeBoss = ActiveBossState(
            def = bossDef,
            x = sim.playerX + 4f,
            y = sim.playerY,
            z = sim.playerZ,
            yaw = 0f,
            hp = bossDef.maxHp,
        )
        sim.activeDragon = ActiveDragonState(
            x = sim.playerX,
            y = sim.playerY + 12f,
            z = sim.playerZ,
            hp = 180f,
            maxHp = 180f,
            crystals = emptyList(),
        )
        sim.step(0.05f)
        assertNull("CDDA step() must clear any traditional boss state", sim.activeBoss)
        assertNull("CDDA step() must clear any Ender Void Dragon state", sim.activeDragon)

        sim.worldPersistenceSystem.pushHudSnapshot()
        val hud = latestHud
        assertNotNull(hud)
        assertNull(hud!!.activeBoss)
        assertNull(hud.activeDragon)
        assertFalse(hud.portalUnlocked)
        assertFalse(hud.portalActive)
        assertFalse(hud.nearAltar)
        assertFalse(hud.nearPortal)
        assertFalse(hud.showVictoryBanner)
    }
}
