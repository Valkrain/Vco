package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.BleedingLevel
import com.example.game.core.CameraMode
import com.example.game.core.ItemRegistry
import com.example.game.core.LimbZone
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.core.VoxelLightProps
import com.example.game.core.WorldMode
import com.example.game.sim.ActiveBossState
import com.example.game.sim.ActiveDragonState
import com.example.game.sim.GameSimulation
import com.example.game.sim.PassiveAnimalEntityState
import com.example.game.sim.Projectile
import com.example.game.sim.ProjectileKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders dynamic world entities, loot drops, particles, projectiles, farm animals,
 * the third-person player avatar, summonable bosses, and the Ender Void Dragon + crystals.
 */
internal class EntityAndBossRenderer(
    private val host: VoxelRenderer,
    private val sim: GameSimulation,
) {
    private val heldItemBatch = DynamicVoxelBatch(1024)

    fun drawDynamicEntities() {
        val batch = host.entityBatch
        batch.reset()

        // Particles
        for (p in sim.particles) {
            val scale = (p.life / p.maxLife).coerceIn(0.2f, 1f) * p.size
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, p.x, p.y, p.z)
            batch.setLight(sl, bl)
            batch.addBox(p.x, p.y, p.z, scale, scale, scale, p.tileId, p.tileId, p.tileId, emissive = p.emissive)
        }

        // Hostile energy projectiles, Snowballs & compact buckshot pellets
        for (p in sim.projectiles) {
            if (!p.fromPlayer || p.kind == ProjectileKind.SNOWBALL || p.kind == ProjectileKind.PELLET) {
                val sz = when {
                    !p.fromPlayer -> 0.36f
                    p.kind == ProjectileKind.PELLET -> 0.11f
                    else -> 0.24f
                }
                val em = when {
                    !p.fromPlayer -> 1.0f
                    p.kind == ProjectileKind.PELLET -> 0.72f
                    else -> 0.20f
                }
                val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, p.x, p.y, p.z)
                batch.setLight(sl, bl)
                batch.addBox(p.x, p.y, p.z, sz, sz, sz, p.tileId, p.tileId, p.tileId, emissive = em)
            }
        }

        // Flashing Primed TNT entities
        for (tnt in sim.primedTnts) {
            val flashOn = ((tnt.fuseTimer * 7f).toInt() % 2 == 0)
            val topTile = if (flashOn) TileId.TNT_FLASH else TileId.TNT_TOP
            val sideTile = if (flashOn) TileId.TNT_FLASH else TileId.TNT_SIDE
            val botTile = if (flashOn) TileId.TNT_FLASH else TileId.TNT_BOTTOM
            val em = if (flashOn) 0.95f else 0.15f
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, tnt.x, tnt.y, tnt.z)
            batch.setLight(sl, bl)
            batch.addBox(tnt.x, tnt.y, tnt.z, 0.94f, 0.94f, 0.94f, topTile, sideTile, botTile, emissive = em)
        }

        // Fishing Bobber & multi-segment cast line
        val bobber = sim.fishingBobber
        if (bobber != null) {
            val sinkOffset = if (bobber.biteWindowTimer > 0f) -0.14f + sin(sim.simTime * 22f) * 0.06f else sin(sim.simTime * 3.5f) * 0.03f
            val bx = bobber.x
            val by = bobber.y + sinkOffset
            val bz = bobber.z
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, bx, by, bz)
            batch.setLight(sl, bl)
            batch.addBox(bx, by + 0.06f, bz, 0.16f, 0.10f, 0.16f, TileId.CORAL, TileId.CORAL, TileId.CORAL, emissive = if (bobber.biteWindowTimer > 0f) 0.8f else 0.2f)
            batch.addBox(bx, by - 0.03f, bz, 0.16f, 0.08f, 0.16f, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, emissive = 0.2f)
            val hx = sim.playerX + 0.25f
            val hy = sim.playerY + 1.25f
            val hz = sim.playerZ
            for (step in 1..6) {
                val t = step / 7f
                val sag = sin(t * PI.toFloat()) * 0.18f
                batch.addBox(
                    hx + (bx - hx) * t,
                    hy + (by - hy) * t - sag,
                    hz + (bz - hz) * t,
                    0.03f, 0.03f, 0.03f,
                    TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE,
                )
            }
        }

        // Persistent burning CDDA ground Camp Flares
        for (flare in sim.activeCampFlares) {
            val flicker = 0.88f + sin(sim.simTime * 24f + flare.x * 3f) * 0.12f
            batch.setLight(1f, 1f)
            batch.addBox(flare.x, flare.y + 0.06f, flare.z, 0.24f, 0.10f, 0.10f, TileId.CORAL, TileId.CORAL, TileId.CORAL, emissive = 0.35f)
            batch.addBox(flare.x + 0.12f, flare.y + 0.08f, flare.z, 0.11f * flicker, 0.14f * flicker, 0.11f * flicker, TileId.SWATCH_FIRE, TileId.SWATCH_FIRE, TileId.SWATCH_GOLD, emissive = 1.0f)
        }

        // Dropped floor backpacks (CDDA tactical pack drop)
        for (pack in sim.droppedPacks) {
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, pack.x, pack.y + 0.25f, pack.z)
            batch.setLight(sl, bl)
            val packTile = if (pack.packSlot.itemId == com.example.game.core.ItemId.HIKING_PACK) TileId.MAT_OLIVE_DRAB else TileId.MAT_LEATHER_WRAP
            batch.addBox(pack.x, pack.y + 0.22f, pack.z, 0.44f, 0.44f, 0.28f, packTile, packTile, packTile, emissive = 0.08f)
            batch.addBox(pack.x, pack.y + 0.46f, pack.z, 0.34f, 0.08f, 0.22f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.12f)
        }

        // Armed blinking C4 breaching charges
        for (c4 in sim.armedC4Charges) {
            val blinkOn = ((sim.simTime * (if (c4.remainingSec <= 1.2f) 14f else 5f)).toInt() % 2 == 0)
            val wx = c4.x + 0.5f
            val wy = c4.y + 0.65f
            val wz = c4.z + 0.5f
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, wx, wy, wz)
            batch.setLight(sl, bl)
            batch.addBox(wx, wy, wz, 0.32f, 0.22f, 0.32f, TileId.MAT_OLIVE_DRAB, TileId.MAT_OLIVE_DRAB, TileId.MAT_OLIVE_DRAB, emissive = 0.15f)
            val ledTile = if (blinkOn) TileId.MAT_CRIMSON_LACQUER else TileId.MAT_FORGED_IRON
            batch.addBox(wx, wy + 0.13f, wz, 0.11f, 0.07f, 0.11f, ledTile, ledTile, ledTile, emissive = if (blinkOn) 1.0f else 0.1f)
        }

        // Active wind-up noisemaker lures
        for (nm in sim.activeNoisemakers) {
            val pulse = 1f + sin(sim.simTime * 18f + nm.x) * 0.12f
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, nm.x, nm.y + 0.15f, nm.z)
            batch.setLight(sl, bl)
            batch.addBox(nm.x, nm.y + 0.12f, nm.z, 0.24f * pulse, 0.20f, 0.24f * pulse, TileId.GOLD_BLOCK, TileId.MAT_BRASS, TileId.MAT_FORGED_IRON, emissive = 0.45f)
        }

        // Persistent tactical & Smoker smoke clouds
        for (cloud in sim.cddaFireAndSmoke.activeSmokeClouds) {
            val lifeRatio = (cloud.remainingSec / cloud.totalDurationSec.coerceAtLeast(1f)).coerceIn(0.15f, 1f)
            val puffR = (cloud.radius * 0.46f * (0.75f + 0.25f * lifeRatio)).coerceIn(0.6f, 2.2f)
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, cloud.x, cloud.y + 0.8f, cloud.z)
            batch.setLight(sl, bl)
            val drift = sin(sim.simTime * 1.4f + cloud.x) * 0.18f
            batch.addBox(cloud.x + drift, cloud.y + 0.65f, cloud.z, puffR, puffR * 0.85f, puffR, TileId.COBBLE, TileId.COBBLE, TileId.COBBLE, emissive = 0.05f)
            batch.addBox(cloud.x - drift * 0.7f, cloud.y + 1.35f, cloud.z + drift * 0.5f, puffR * 0.78f, puffR * 0.72f, puffR * 0.78f, TileId.STONE, TileId.STONE, TileId.STONE, emissive = 0.04f)
        }

        // Void Core glowing floating mini rune frame around (0,0,0) (hidden on the flat single-block debug plain)
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            batch.setLight(1f, 1f)
            val pulse = 1.035f + sin(sim.simTime * 3.5f) * 0.015f
            batch.addBox(0.5f, 0.5f, 0.5f, pulse, pulse, pulse, TileId.VOID_CORE_OVERLAY, TileId.VOID_CORE_OVERLAY, TileId.VOID_CORE_OVERLAY, emissive = 1f)
        }

        // Draw floating Trophy Crystal above the nearest Boss Altar for each defeated boss tier (non-CDDA only)
        val altarCoord = if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) sim.findNearestAltarCoord() else null
        if (altarCoord != null) {
            for (i in 0..4) {
                if (sim.bossProgress[i].trophyUnlocked) {
                    val ang = sim.simTime * 1.1f + i * (2f * PI.toFloat() / 5f)
                    val rx = altarCoord.first + 0.5f + cos(ang) * 1.4f
                    val rz = altarCoord.third + 0.5f + sin(ang) * 1.4f
                    val ry = altarCoord.second + 1.55f + sin(sim.simTime * 2.5f + i) * 0.14f
                    val tTile = when (i) {
                        0 -> TileId.SWATCH_GLOW_GREEN
                        1 -> TileId.SWATCH_DIAMOND
                        2 -> TileId.SWATCH_TIDE
                        3 -> TileId.SWATCH_FIRE
                        else -> TileId.SWATCH_VOID
                    }
                    batch.addBox(rx, ry, rz, 0.22f, 0.34f, 0.22f, tTile, tTile, tTile, emissive = 1f)
                }
            }
        }

        host.drawBatch(batch)

        // Sculpted spinning & bobbing dropped 3D world loot models
        drawDroppedLoot()

        // Velocity-aligned player Arrows, Bullet tracers, Throwables & Bolts
        for (p in sim.projectiles) {
            if (!p.fromPlayer) continue
            when (p.kind) {
                ProjectileKind.ARROW,
                ProjectileKind.WOOD_ARROW,
                ProjectileKind.BROADHEAD_ARROW,
                ProjectileKind.FIRE_ARROW,
                ProjectileKind.THROWING_KNIFE,
                ProjectileKind.STEEL_JAVELIN,
                ProjectileKind.STEEL_BOLT,
                -> drawArrowProjectile(p)
                ProjectileKind.BULLET -> drawBulletProjectile(p)
                ProjectileKind.GRENADE,
                ProjectileKind.MOLOTOV,
                ProjectileKind.SMOKE_CANISTER,
                ProjectileKind.NOISEMAKER,
                -> drawGrenadeProjectile(p)
                else -> Unit
            }
        }

        // Articulated Passive Farm Animals
        for (animal in sim.animals) {
            drawPassiveAnimal(animal)
        }

        // Articulated Cataclysm Zombies, Corpses & Non-Zombie Wildlife / Rival Threats
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            ZombieRigRenderer.drawZombiesAndCorpses(host, sim)
            CddaWildRigRenderer.render(
                host,
                sim,
                sim.wildHygieneHandler.wildEntities,
                sim.wildHygieneHandler.wildCorpses,
            )
            CddaExpansionWorldRenderer.drawWorldEntities(host, sim)
            CddaLivestockRenderer.drawAll(host, sim)
        }

        // Articulated Third-Person Player Rig
        if (sim.cameraMode == CameraMode.THIRD_PERSON || sim.input.inTitleDiorama) {
            drawPlayerAvatar()
        }

        // Articulated Active Boss & Ender Void Dragon (Traditional & One-Block only — never in CDDA)
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            val boss = sim.activeBoss
            if (boss != null) {
                drawBossModel(boss)
            }
            val dragon = sim.activeDragon
            if (dragon != null) {
                drawDragonAndCrystals(dragon)
            }
        }
    }

    private fun drawPassiveAnimal(a: PassiveAnimalEntityState) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, a.x, a.y + 0.6f, a.z)
        batch.setLight(sl, bl)
        AnimalRigRenderer.buildAnimal(batch, a, sim.simTime)

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, a.x, a.y, a.z)
        Matrix.rotateM(host.modelMatrix, 0, -a.yaw, 0f, 1f, 0f)
        val pitch = a.bodyPitchDeg
        if (pitch != 0f) Matrix.rotateM(host.modelMatrix, 0, pitch, 1f, 0f, 0f)
        val roll = AnimalRigRenderer.bodyRollDeg(a)
        if (roll != 0f) Matrix.rotateM(host.modelMatrix, 0, roll, 0f, 0f, 1f)
        host.applyModelMatrix(host.modelMatrix)
        val fl = a.hitFlash
        GLES30.glUniform4f(host.uWorldTint, 1f + fl * 1.4f, 1f - fl * 0.2f, 1f - fl * 0.2f, 1f)
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }

    private fun drawDragonAndCrystals(d: ActiveDragonState) {
        val batch = host.entityBatch
        // Draw 4 glowing Void Crystals hovering above arena perimeter
        batch.reset()
        for (c in d.crystals) {
            if (!c.alive) continue
            val bob = sin(sim.simTime * 3.5f + c.x) * 0.25f
            batch.addBox(c.x, c.y + bob, c.z, 0.95f, 1.35f, 0.95f, TileId.VOID_CRYSTAL, TileId.VOID_CRYSTAL, TileId.VOID_CRYSTAL, emissive = 1f)
        }
        host.drawBatch(batch)

        // Draw Articulated Flapping Ender Void Dragon (reflects injured/destroyed wings, claws, head, torso)
        batch.reset()
        val (dSky, dBlk) = VoxelLightEngine.sampleEntityLight(sim.world, d.x, d.y, d.z)
        batch.setLight(maxOf(dSky, 0.45f), dBlk)
        val s = TileId.DRAGON_SCALE
        val glow = TileId.SWATCH_VOID
        val flap = sin(d.wingPhase) * (0.9f * d.body.wingEfficiency())
        val tailWave = sin(sim.simTime * 5f) * 0.35f

        val torsoTile = if (d.body.isSeverelyInjured(LimbZone.TORSO)) TileId.NETHERRACK else s
        // Torso
        batch.addBox(0f, 0f, 0f, 1.6f, 1.3f, 3.6f, torsoTile, torsoTile, torsoTile, emissive = 0.22f)
        if (d.body.isInjured(LimbZone.TORSO)) {
            batch.addBox(0f, 0.1f, -0.3f, 1.72f, 0.34f, 0.9f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, emissive = 0.25f)
        }
        // Spine ridges
        batch.addBox(0f, 0.85f, -0.8f, 0.32f, 0.45f, 0.5f, glow, glow, glow, emissive = 1f)
        batch.addBox(0f, 0.85f, 0.2f, 0.32f, 0.45f, 0.5f, glow, glow, glow, emissive = 1f)
        batch.addBox(0f, 0.85f, 1.2f, 0.32f, 0.45f, 0.5f, glow, glow, glow, emissive = 1f)
        // Neck & Head with glowing eyes (or severed crimson neck stump if head destroyed)
        batch.addBox(0f, 0.28f, -2.5f, 0.88f, 0.82f, 1.6f, s, s, s, emissive = 0.25f)
        if (!d.body.isDestroyed(LimbZone.HEAD)) {
            val headTile = if (d.body.isSeverelyInjured(LimbZone.HEAD)) TileId.NETHERRACK else s
            batch.addBox(0f, 0.40f, -3.7f, 1.15f, 0.92f, 1.4f, headTile, headTile, headTile, emissive = 0.25f)
            if (d.body.isInjured(LimbZone.HEAD)) {
                batch.addBox(0f, 0.72f, -3.6f, 0.85f, 0.22f, 0.75f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, emissive = 0.35f)
            }
            val eyeTile = if (d.body.isInjured(LimbZone.HEAD)) TileId.MAT_CRIMSON_LACQUER else glow
            batch.addBox(-0.34f, 0.55f, -4.42f, 0.26f, 0.16f, 0.1f, eyeTile, eyeTile, eyeTile, emissive = 1f)
            batch.addBox(0.34f, 0.55f, -4.42f, 0.26f, 0.16f, 0.1f, eyeTile, eyeTile, eyeTile, emissive = 1f)
        } else {
            batch.addBox(0f, 0.34f, -3.35f, 0.72f, 0.64f, 0.36f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW, emissive = 0.4f)
        }
        // Lower Talons / Claws (LEFT_LEG & RIGHT_LEG)
        if (!d.body.isDestroyed(LimbZone.LEFT_LEG)) {
            val lcTile = if (d.body.isSeverelyInjured(LimbZone.LEFT_LEG)) TileId.NETHERRACK else s
            batch.addBox(-0.74f, -0.82f, -0.55f, 0.42f, 0.74f, 0.48f, lcTile, lcTile, glow, emissive = 0.2f)
            if (d.body.isInjured(LimbZone.LEFT_LEG)) {
                batch.addBox(-0.74f, -0.78f, -0.55f, 0.48f, 0.20f, 0.52f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
        } else {
            batch.addBox(-0.74f, -0.58f, -0.55f, 0.36f, 0.22f, 0.36f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW)
        }
        if (!d.body.isDestroyed(LimbZone.RIGHT_LEG)) {
            val rcTile = if (d.body.isSeverelyInjured(LimbZone.RIGHT_LEG)) TileId.NETHERRACK else s
            batch.addBox(0.74f, -0.82f, -0.55f, 0.42f, 0.74f, 0.48f, rcTile, rcTile, glow, emissive = 0.2f)
            if (d.body.isInjured(LimbZone.RIGHT_LEG)) {
                batch.addBox(0.74f, -0.78f, -0.55f, 0.48f, 0.20f, 0.52f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
        } else {
            batch.addBox(0.74f, -0.58f, -0.55f, 0.36f, 0.22f, 0.36f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW)
        }
        // Undulating Tail
        batch.addBox(tailWave * 0.5f, -0.1f, 2.5f, 0.72f, 0.65f, 1.8f, s, s, s)
        batch.addBox(tailWave, -0.15f, 4.1f, 0.46f, 0.42f, 1.6f, glow, s, s, emissive = 0.5f)
        // Huge Flapping Wings (LEFT_ARM & RIGHT_ARM — omitted with severed crimson wing-root stumps if destroyed)
        val wing = TileId.DRAGON_WING
        if (!d.body.isDestroyed(LimbZone.LEFT_ARM)) {
            val lwTile = if (d.body.isSeverelyInjured(LimbZone.LEFT_ARM)) TileId.NETHERRACK else wing
            val lFlap = flap * if (d.body.isInjured(LimbZone.LEFT_ARM)) 0.55f else 1f
            batch.addBoxFaces(-2.2f, 0.4f + lFlap * 0.7f, -0.3f, 2.8f, 0.22f, 2.2f, lwTile, lwTile, s, s, glow, s, emissive = 0.22f)
            batch.addBoxFaces(-4.4f, 0.6f + lFlap * 1.6f, 0.2f, 2.2f, 0.16f, 1.8f, lwTile, lwTile, glow, s, s, s, emissive = 0.38f)
            if (d.body.isInjured(LimbZone.LEFT_ARM)) {
                batch.addBox(-2.1f, 0.52f + lFlap * 0.7f, -0.3f, 0.75f, 0.16f, 1.4f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, emissive = 0.3f)
            }
        } else {
            batch.addBox(-1.05f, 0.38f, -0.3f, 0.55f, 0.34f, 0.95f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW, emissive = 0.35f)
        }
        if (!d.body.isDestroyed(LimbZone.RIGHT_ARM)) {
            val rwTile = if (d.body.isSeverelyInjured(LimbZone.RIGHT_ARM)) TileId.NETHERRACK else wing
            val rFlap = flap * if (d.body.isInjured(LimbZone.RIGHT_ARM)) 0.55f else 1f
            batch.addBoxFaces(2.2f, 0.4f + rFlap * 0.7f, -0.3f, 2.8f, 0.22f, 2.2f, rwTile, rwTile, s, s, glow, s, emissive = 0.22f)
            batch.addBoxFaces(4.4f, 0.6f + rFlap * 1.6f, 0.2f, 2.2f, 0.16f, 1.8f, rwTile, rwTile, s, glow, s, s, emissive = 0.38f)
            if (d.body.isInjured(LimbZone.RIGHT_ARM)) {
                batch.addBox(2.1f, 0.52f + rFlap * 0.7f, -0.3f, 0.75f, 0.16f, 1.4f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, emissive = 0.3f)
            }
        } else {
            batch.addBox(1.05f, 0.38f, -0.3f, 0.55f, 0.34f, 0.95f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW, emissive = 0.35f)
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, d.x, d.y, d.z)
        Matrix.rotateM(host.modelMatrix, 0, -d.yaw, 0f, 1f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        val fl = d.hitFlash
        GLES30.glUniform4f(host.uWorldTint, 1f + fl * 1.5f, 1f + fl * 1.5f, 1f + fl * 1.5f, 1f)
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }

    private fun drawPlayerAvatar() {
        val batch = host.entityBatch
        batch.reset()
        val heldSlot = sim.slots[sim.selectedHotbarIndex]
        val heldGlow = VoxelLightProps.heldItemLightLevel(heldSlot.itemId) * 0.85f
        val (pSky, pBlk) = VoxelLightEngine.sampleEntityLight(sim.world, sim.playerX, sim.playerY + 1.0f, sim.playerZ)
        batch.setLight(pSky, maxOf(pBlk, heldGlow * 0.55f))
        val helmTile = VoxelRenderer.armorTileForItem(sim.slots[36].itemId, TileId.SWATCH_HAIR)
        val chestTile = VoxelRenderer.armorTileForItem(sim.slots[37].itemId, TileId.SWATCH_TUNIC)
        val legsTile = VoxelRenderer.armorTileForItem(sim.slots[38].itemId, TileId.SWATCH_PANTS)
        val bootsTile = VoxelRenderer.armorTileForItem(sim.slots[39].itemId, TileId.SWATCH_SHADOW)
        val swing = sin(sim.walkBobPhase) * 0.18f * sim.walkAmount
        val armSwing = sin(sim.swingProgress * PI.toFloat()) * 0.55f

        // Legs
        batch.addBox(-0.14f, 0.36f, swing, 0.22f, 0.72f, 0.22f, legsTile, legsTile, bootsTile)
        batch.addBox(0.14f, 0.36f, -swing, 0.22f, 0.72f, 0.22f, legsTile, legsTile, bootsTile)
        // Torso
        batch.addBox(0f, 1.05f, 0f, 0.48f, 0.68f, 0.26f, chestTile, chestTile, chestTile)
        // Arms
        batch.addBox(-0.36f, 1.04f, -swing * 0.8f, 0.18f, 0.64f, 0.18f, chestTile, chestTile, TileId.SWATCH_SKIN)
        batch.addBox(0.36f, 1.04f, swing * 0.8f - armSwing * 0.4f, 0.18f, 0.64f, 0.18f, chestTile, chestTile, TileId.SWATCH_SKIN)
        // Head
        batch.addBox(0f, 1.62f, 0f, 0.44f, 0.44f, 0.44f, helmTile, TileId.SWATCH_SKIN, TileId.SWATCH_SKIN)

        // Subtle injury / bandage cuffs on injured player limbs in third-person view
        fun limbMarkerTile(zone: LimbZone): Int? {
            val l = sim.cddaSurvival.limb(zone)
            return when {
                l.isSplinted || l.isBandaged -> TileId.SWATCH_WHITE
                l.isBroken || l.bleeding != BleedingLevel.NONE || l.ratio < 0.68f -> TileId.MAT_CRIMSON_LACQUER
                else -> null
            }
        }
        limbMarkerTile(LimbZone.LEFT_LEG)?.let { t -> batch.addBox(-0.14f, 0.38f, swing, 0.25f, 0.11f, 0.25f, t, t, t) }
        limbMarkerTile(LimbZone.RIGHT_LEG)?.let { t -> batch.addBox(0.14f, 0.38f, -swing, 0.25f, 0.11f, 0.25f, t, t, t) }
        limbMarkerTile(LimbZone.TORSO)?.let { t -> batch.addBox(0f, 1.06f, 0f, 0.51f, 0.12f, 0.29f, t, t, t) }
        limbMarkerTile(LimbZone.LEFT_ARM)?.let { t -> batch.addBox(-0.36f, 1.00f, -swing * 0.8f, 0.21f, 0.11f, 0.21f, t, t, t) }
        limbMarkerTile(LimbZone.RIGHT_ARM)?.let { t -> batch.addBox(0.36f, 1.00f, swing * 0.8f - armSwing * 0.4f, 0.21f, 0.11f, 0.21f, t, t, t) }
        limbMarkerTile(LimbZone.HEAD)?.let { t -> batch.addBox(0f, 1.78f, 0f, 0.47f, 0.08f, 0.47f, t, t, t) }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, sim.playerX, sim.playerY, sim.playerZ)
        Matrix.rotateM(host.modelMatrix, 0, -sim.yaw, 0f, 1f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        host.drawBatch(batch)

        // Real equipped sculpted 3D item/weapon/block attached to the swinging right hand
        val heldDef = ItemRegistry.get(heldSlot.itemId)
        if (heldDef != null) {
            val enchantGlow = if (heldSlot.enchant != 0) 0.55f else 0f
            ViewmodelBuilder.buildHeldItem(
                heldItemBatch,
                heldDef,
                enchantGlow,
                includeHand = false,
                skyLight = pSky,
                blockLight = maxOf(pBlk, heldGlow),
            )
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, sim.playerX, sim.playerY, sim.playerZ)
            Matrix.rotateM(host.modelMatrix, 0, -sim.yaw, 0f, 1f, 0f)
            Matrix.translateM(host.modelMatrix, 0, 0.38f, 0.86f, -0.26f - armSwing * 0.35f)
            Matrix.rotateM(host.modelMatrix, 0, -34f - armSwing * 52f, 1f, 0f, 0f)
            val s = if (heldDef.placeBlockId != 0.toByte()) 0.72f else 0.90f
            Matrix.scaleM(host.modelMatrix, 0, s, s, s)
            host.applyModelMatrix(host.modelMatrix)
            host.drawBatch(heldItemBatch)
        }
        host.resetModelMatrix()
    }

    private fun drawDroppedLoot() {
        if (sim.drops.isEmpty()) return
        for (d in sim.drops) {
            val def = ItemRegistry.get(d.itemId) ?: continue
            val bob = sin(sim.simTime * 4f + d.age * 2f) * 0.08f
            val spinDeg = sim.simTime * 85f + d.age * 110f
            val em = VoxelRenderer.lootEmissiveForItem(d.itemId)
            val (dSky, dBlk) = VoxelLightEngine.sampleEntityLight(sim.world, d.x, d.y + 0.25f, d.z)
            ViewmodelBuilder.buildHeldItem(
                heldItemBatch,
                def,
                enchantGlow = em,
                includeHand = false,
                skyLight = dSky,
                blockLight = dBlk,
            )
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, d.x, d.y + bob, d.z)
            Matrix.rotateM(host.modelMatrix, 0, spinDeg, 0f, 1f, 0f)
            val s = if (def.placeBlockId != 0.toByte()) 0.68f else 0.88f
            Matrix.scaleM(host.modelMatrix, 0, s, s, s)
            host.applyModelMatrix(host.modelMatrix)
            host.drawBatch(heldItemBatch)
        }
        host.resetModelMatrix()
    }

    private fun drawArrowProjectile(p: Projectile) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, p.x, p.y, p.z)
        batch.setLight(sl, bl)
        // Distinct velocity-aligned silhouettes for arrows, broadheads, fire arrows, bolts, knives, and javelins
        when (p.kind) {
            ProjectileKind.THROWING_KNIFE -> {
                batch.addBox(0f, 0f, -0.14f, 0.04f, 0.08f, 0.30f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.25f)
                batch.addBox(0f, 0f, 0.04f, 0.10f, 0.12f, 0.04f, TileId.MAT_FORGED_IRON, TileId.MAT_FORGED_IRON, TileId.MAT_FORGED_IRON)
                batch.addBox(0f, 0f, 0.16f, 0.05f, 0.06f, 0.20f, TileId.MAT_LEATHER_WRAP, TileId.MAT_LEATHER_WRAP, TileId.MAT_LEATHER_WRAP)
            }
            ProjectileKind.STEEL_JAVELIN -> {
                batch.addBox(0f, 0f, 0f, 0.055f, 0.055f, 1.18f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0f, 0f, -0.66f, 0.09f, 0.09f, 0.24f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.22f)
                batch.addBox(0f, 0f, 0.50f, 0.08f, 0.08f, 0.14f, TileId.MAT_BRASS, TileId.MAT_BRASS, TileId.MAT_BRASS)
            }
            ProjectileKind.BROADHEAD_ARROW -> {
                batch.addBox(0f, 0f, 0f, 0.055f, 0.055f, 0.68f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0f, 0f, -0.37f, 0.14f, 0.06f, 0.18f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.25f)
                batch.addBox(0f, 0f, 0.28f, 0.16f, 0.04f, 0.14f, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, emissive = 0.08f)
            }
            ProjectileKind.FIRE_ARROW -> {
                batch.addBox(0f, 0f, 0f, 0.055f, 0.055f, 0.68f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0f, 0f, -0.36f, 0.13f, 0.13f, 0.16f, TileId.SWATCH_FIRE, TileId.SWATCH_GOLD, TileId.SWATCH_FIRE, emissive = 0.95f)
                batch.addBox(0f, 0f, 0.28f, 0.16f, 0.04f, 0.14f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, emissive = 0.2f)
            }
            ProjectileKind.STEEL_BOLT -> {
                batch.addBox(0f, 0f, 0f, 0.05f, 0.05f, 0.48f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.14f)
                batch.addBox(0f, 0f, -0.26f, 0.09f, 0.09f, 0.12f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, emissive = 0.45f)
                batch.addBox(0f, 0f, 0.18f, 0.15f, 0.04f, 0.12f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD)
            }
            else -> {
                // Wooden shaft, stone tip pointing toward -Z, pale feather fletching at +Z
                batch.addBox(0f, 0f, 0f, 0.06f, 0.06f, 0.68f, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, emissive = 0.08f)
                batch.addBox(0f, 0f, -0.36f, 0.09f, 0.09f, 0.12f, TileId.SWATCH_STONE, TileId.SWATCH_STONE, TileId.SWATCH_STONE, emissive = 0.08f)
                batch.addBox(0f, 0f, 0.28f, 0.16f, 0.04f, 0.14f, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, emissive = 0.08f)
            }
        }

        val horiz = sqrt(p.vx * p.vx + p.vz * p.vz).toDouble()
        val yawDeg = Math.toDegrees(atan2(p.vx.toDouble(), (-p.vz).toDouble())).toFloat()
        val pitchDeg = Math.toDegrees(atan2(p.vy.toDouble(), horiz.coerceAtLeast(0.0001))).toFloat()
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, p.x, p.y, p.z)
        Matrix.rotateM(host.modelMatrix, 0, -yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(host.modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawBulletProjectile(p: Projectile) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, p.x, p.y, p.z)
        batch.setLight(sl, bl)
        // Brass tracer core + bright hot nose + slim worn-steel jacket
        batch.addBox(0f, 0f, 0.14f, 0.055f, 0.055f, 0.34f, TileId.MAT_BRASS, TileId.MAT_BRASS, TileId.MAT_BRASS, emissive = 0.85f)
        batch.addBox(0f, 0f, -0.06f, 0.075f, 0.075f, 0.16f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, emissive = 0.95f)
        batch.addBox(0f, 0f, 0.36f, 0.036f, 0.036f, 0.22f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.50f)

        val horiz = sqrt(p.vx * p.vx + p.vz * p.vz).toDouble()
        val yawDeg = Math.toDegrees(atan2(p.vx.toDouble(), (-p.vz).toDouble())).toFloat()
        val pitchDeg = Math.toDegrees(atan2(p.vy.toDouble(), horiz.coerceAtLeast(0.0001))).toFloat()
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, p.x, p.y, p.z)
        Matrix.rotateM(host.modelMatrix, 0, -yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(host.modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawGrenadeProjectile(p: Projectile) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, p.x, p.y, p.z)
        batch.setLight(sl, bl)
        val blink = p.fuseTimer > 0f && p.fuseTimer < 0.6f && ((p.fuseTimer * 10f).toInt() % 2 == 0)
        val bodyEm = if (blink) 0.7f else 0.14f
        batch.addBox(0f, 0f, 0f, 0.20f, 0.24f, 0.20f, TileId.MAT_OLIVE_DRAB, TileId.MAT_OLIVE_DRAB, TileId.MAT_OLIVE_DRAB, emissive = bodyEm)
        batch.addBox(0f, 0f, 0f, 0.215f, 0.045f, 0.215f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = bodyEm)
        batch.addBox(0f, 0.14f, 0f, 0.11f, 0.075f, 0.11f, TileId.MAT_BRASS, TileId.MAT_BRASS, TileId.MAT_BRASS, emissive = if (blink) 0.95f else 0.25f)
        batch.addBox(0.11f, 0.04f, 0f, 0.032f, 0.18f, 0.055f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = 0.1f)

        val spin = (p.life * 220f) % 360f
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, p.x, p.y, p.z)
        Matrix.rotateM(host.modelMatrix, 0, spin, 0.4f, 1f, 0.2f)
        host.applyModelMatrix(host.modelMatrix)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawBossModel(boss: ActiveBossState) {
        val batch = host.entityBatch
        batch.reset()
        val (bSky, bBlk) = VoxelLightEngine.sampleEntityLight(sim.world, boss.x, boss.y + 1.0f, boss.z)
        batch.setLight(bSky, bBlk)
        val p = boss.def.primaryTile
        val a = boss.def.accentTile
        val s = boss.def.scale
        val crawler = boss.body.isCrawler()
        val yDrop = if (crawler) -0.68f * s else 0f
        val step = sin(boss.walkAnim) * (if (crawler) 0.08f else 0.22f)
        val slam = sin(boss.swingAnim * PI.toFloat()) * 0.48f

        fun bossTile(zone: LimbZone, base: Int): Int =
            if (boss.body.isSeverelyInjured(zone)) TileId.NETHERRACK else base

        // Heavy articulated legs (or severed hip stumps)
        if (!boss.body.isDestroyed(LimbZone.LEFT_LEG)) {
            val lt = bossTile(LimbZone.LEFT_LEG, p)
            batch.addBox(-0.28f * s, 0.42f * s, step, 0.30f * s, 0.84f * s, 0.30f * s, lt, lt, a)
            if (boss.body.isInjured(LimbZone.LEFT_LEG)) {
                batch.addBox(-0.28f * s, 0.46f * s, step, 0.34f * s, 0.14f * s, 0.34f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
        } else {
            batch.addBox(-0.28f * s, (0.76f * s + yDrop).coerceAtLeast(0.10f * s), 0f, 0.26f * s, 0.18f * s, 0.26f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW)
        }
        if (!boss.body.isDestroyed(LimbZone.RIGHT_LEG)) {
            val rt = bossTile(LimbZone.RIGHT_LEG, p)
            batch.addBox(0.28f * s, 0.42f * s, -step, 0.30f * s, 0.84f * s, 0.30f * s, rt, rt, a)
            if (boss.body.isInjured(LimbZone.RIGHT_LEG)) {
                batch.addBox(0.28f * s, 0.46f * s, -step, 0.34f * s, 0.14f * s, 0.34f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
        } else {
            batch.addBox(0.28f * s, (0.76f * s + yDrop).coerceAtLeast(0.10f * s), 0f, 0.26f * s, 0.18f * s, 0.26f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW)
        }

        // Armored Torso + glowing core chest
        val torsoTile = bossTile(LimbZone.TORSO, p)
        batch.addBox(0f, 1.18f * s + yDrop, 0f, 0.92f * s, 0.86f * s, 0.56f * s, torsoTile, torsoTile, torsoTile)
        batch.addBox(0f, 1.20f * s + yDrop, -0.26f * s, 0.36f * s, 0.36f * s, 0.16f * s, a, a, a, emissive = 1.0f)
        if (boss.body.isInjured(LimbZone.TORSO)) {
            batch.addBox(0f, 1.00f * s + yDrop, -0.30f * s, 0.62f * s, 0.16f * s, 0.08f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
        }

        // Massive Shoulders & Arms (or severed shoulder stumps)
        if (!boss.body.isDestroyed(LimbZone.LEFT_ARM)) {
            val laTile = bossTile(LimbZone.LEFT_ARM, p)
            batch.addBox(-0.68f * s, 1.16f * s + yDrop - slam * 0.4f, -slam * 0.5f, 0.34f * s, 0.98f * s, 0.34f * s, a, laTile, a)
            if (boss.body.isInjured(LimbZone.LEFT_ARM)) {
                batch.addBox(-0.68f * s, 1.16f * s + yDrop - slam * 0.4f, -slam * 0.5f, 0.38f * s, 0.16f * s, 0.38f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
        } else {
            batch.addBox(-0.56f * s, 1.40f * s + yDrop, 0f, 0.22f * s, 0.28f * s, 0.28f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW)
        }
        if (!boss.body.isDestroyed(LimbZone.RIGHT_ARM)) {
            val raTile = bossTile(LimbZone.RIGHT_ARM, p)
            batch.addBox(0.68f * s, 1.16f * s + yDrop - slam * 0.4f, -slam * 0.5f, 0.34f * s, 0.98f * s, 0.34f * s, a, raTile, a)
            if (boss.body.isInjured(LimbZone.RIGHT_ARM)) {
                batch.addBox(0.68f * s, 1.16f * s + yDrop - slam * 0.4f, -slam * 0.5f, 0.38f * s, 0.16f * s, 0.38f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
        } else {
            batch.addBox(0.56f * s, 1.40f * s + yDrop, 0f, 0.22f * s, 0.28f * s, 0.28f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW)
        }

        // Crowned Head + Glowing Eyes (or shattered crimson neck stump)
        if (!boss.body.isDestroyed(LimbZone.HEAD)) {
            val hTile = bossTile(LimbZone.HEAD, p)
            batch.addBox(0f, 1.88f * s + yDrop, 0f, 0.58f * s, 0.56f * s, 0.56f * s, a, hTile, hTile)
            if (boss.body.isInjured(LimbZone.HEAD)) {
                batch.addBox(0f, 2.08f * s + yDrop, -0.14f * s, 0.46f * s, 0.14f * s, 0.36f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
            batch.addBox(-0.14f * s, 1.92f * s + yDrop, -0.29f * s, 0.12f * s, 0.08f * s, 0.06f * s, a, a, a, emissive = 1.0f)
            batch.addBox(0.14f * s, 1.92f * s + yDrop, -0.29f * s, 0.12f * s, 0.08f * s, 0.06f * s, a, a, a, emissive = 1.0f)
            // Floating Crown Halo Spikes
            batch.addBox(0f, 2.38f * s + yDrop + sin(sim.simTime * 4f) * 0.08f, 0f, 0.72f * s, 0.12f * s, 0.72f * s, a, a, a, emissive = 0.95f)
        } else {
            batch.addBox(0f, 1.66f * s + yDrop, 0f, 0.36f * s, 0.20f * s, 0.36f * s, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.SWATCH_SHADOW, emissive = 0.4f)
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, boss.x, boss.y, boss.z)
        Matrix.rotateM(host.modelMatrix, 0, -boss.yaw, 0f, 1f, 0f)
        host.applyModelMatrix(host.modelMatrix)

        val flash = boss.hitFlash
        GLES30.glUniform4f(host.uWorldTint, 1f + flash * 1.5f, 1f + flash * 1.5f, 1f + flash * 1.5f, 1f)
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }
}
