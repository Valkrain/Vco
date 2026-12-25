package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.CddaTileId
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import kotlin.math.PI
import kotlin.math.sin

/**
 * Cel-shaded articulated voxel rig renderer for all four Cataclysm zombie archetypes
 * (Shambler, Runner, Grabber, Brute) plus downed intact corpses and crushed pulped remains.
 */
internal object ZombieRigRenderer {

    fun drawZombiesAndCorpses(host: VoxelRenderer, sim: GameSimulation) {
        val sys = sim.zombieAndStealthSystem
        if (sys.zombies.isEmpty() && sys.corpses.isEmpty()) return

        for (z in sys.zombies) {
            drawZombie(host, sim, z)
        }
        for (c in sys.corpses) {
            drawCorpse(host, sim, c)
        }
    }

    private fun paletteFor(variant: ZombieVariant): ZombiePalette = when (variant) {
        ZombieVariant.SHAMBLER -> ZombiePalette(
            skinTile = TileId.MAT_OLIVE_DRAB,
            shirtTile = TileId.SWATCH_PANTS,
            pantsTile = TileId.SWATCH_SHADOW,
            accentTile = TileId.MAT_WORN_STEEL,
            eyeTile = TileId.SWATCH_GOLD,
        )
        ZombieVariant.RUNNER -> ZombiePalette(
            skinTile = TileId.MOSS,
            shirtTile = TileId.CORAL,
            pantsTile = TileId.SWATCH_SHADOW,
            accentTile = TileId.SWATCH_GOLD,
            eyeTile = TileId.SWATCH_FIRE,
        )
        ZombieVariant.GRABBER -> ZombiePalette(
            skinTile = TileId.MAT_OLIVE_DRAB,
            shirtTile = TileId.SWATCH_TIDE,
            pantsTile = TileId.SWATCH_PANTS,
            accentTile = TileId.SWATCH_TIDE,
            eyeTile = TileId.SWATCH_DIAMOND,
        )
        ZombieVariant.BRUTE -> ZombiePalette(
            skinTile = TileId.DEEPSLATE,
            shirtTile = TileId.SWATCH_SHADOW,
            pantsTile = TileId.DEEPSLATE,
            accentTile = TileId.SWATCH_VOID,
            eyeTile = TileId.SWATCH_VOID,
        )
    }

    private data class ZombiePalette(
        val skinTile: Int,
        val shirtTile: Int,
        val pantsTile: Int,
        val accentTile: Int,
        val eyeTile: Int,
    )

    private fun drawZombie(host: VoxelRenderer, sim: GameSimulation, z: ZombieEntityState) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, z.x, z.y + 1.0f, z.z)
        batch.setLight(sl, bl)

        val pal = paletteFor(z.variant)
        val hs = z.variant.bodyScale
        val ws = z.variant.widthScale
        val walkSwing = if (z.isMoving) sin(z.animPhase) * 26f else 0f
        val armAttackSwing = sin(z.swingAnim * PI.toFloat()) * 42f
        val bodyBob = if (z.isMoving) kotlin.math.abs(sin(z.animPhase)) * 0.05f * hs else 0f
        val torsoLean = when (z.variant) {
            ZombieVariant.RUNNER -> -18f
            ZombieVariant.GRABBER -> -12f
            ZombieVariant.BRUTE -> -8f
            ZombieVariant.SHAMBLER -> -10f
        }

        // Legs
        val legW = 0.22f * ws
        val legH = 0.72f * hs
        val legOffsetX = 0.14f * ws
        batch.addTransformedBox(
            -legOffsetX, legH * 0.5f, 0f,
            legW, legH, legW,
            rotXDeg = walkSwing, rotYDeg = 0f, rotZDeg = 0f,
            tile = pal.pantsTile,
        )
        batch.addTransformedBox(
            legOffsetX, legH * 0.5f, 0f,
            legW, legH, legW,
            rotXDeg = -walkSwing, rotYDeg = 0f, rotZDeg = 0f,
            tile = pal.pantsTile,
        )

        // Torso
        val torsoW = 0.48f * ws
        val torsoH = 0.68f * hs
        val torsoD = 0.27f * ws
        val torsoY = legH + torsoH * 0.48f + bodyBob
        batch.addTransformedBox(
            0f, torsoY, 0f,
            torsoW, torsoH, torsoD,
            rotXDeg = torsoLean, rotYDeg = 0f, rotZDeg = 0f,
            tile = pal.shirtTile,
        )

        // Brute shoulder armor plates / Runner stripe / Grabber collar
        if (z.variant == ZombieVariant.BRUTE) {
            batch.addBox(-0.36f * ws, torsoY + 0.22f * hs, 0f, 0.28f * ws, 0.22f * hs, 0.34f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
            batch.addBox(0.36f * ws, torsoY + 0.22f * hs, 0f, 0.28f * ws, 0.22f * hs, 0.34f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
        } else if (z.variant == ZombieVariant.RUNNER) {
            batch.addBox(0f, torsoY + 0.05f * hs, -0.14f * ws, 0.34f * ws, 0.12f * hs, 0.04f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.2f)
        }

        // Arms — Grabber has extra-long outstretched grasping limbs; Shambler/Brute reach forward
        val armW = (if (z.variant == ZombieVariant.BRUTE) 0.24f else 0.17f) * ws
        val armLen = (if (z.variant == ZombieVariant.GRABBER) 0.86f else 0.66f) * hs
        val armX = torsoW * 0.5f + armW * 0.52f
        val armY = torsoY + 0.14f * hs
        val basePitch = when (z.variant) {
            ZombieVariant.GRABBER -> -86f
            ZombieVariant.RUNNER -> -42f + walkSwing * 1.1f
            ZombieVariant.BRUTE -> -62f
            ZombieVariant.SHAMBLER -> -74f
        }
        val leftArmPitch = basePitch - armAttackSwing
        val rightArmPitch = (if (z.variant == ZombieVariant.RUNNER) -42f - walkSwing * 1.1f else basePitch) - armAttackSwing
        batch.addTransformedBox(
            -armX, armY - 0.10f * hs, -armLen * 0.34f,
            armW, armLen, armW,
            rotXDeg = leftArmPitch, rotYDeg = 0f, rotZDeg = 4f,
            tile = pal.skinTile,
            topTile = pal.shirtTile,
        )
        batch.addTransformedBox(
            armX, armY - 0.10f * hs, -armLen * 0.34f,
            armW, armLen, armW,
            rotXDeg = rightArmPitch, rotYDeg = 0f, rotZDeg = -4f,
            tile = pal.skinTile,
            topTile = pal.shirtTile,
        )

        // Head + Glowing Alert Eyes
        val headSize = 0.44f * hs
        val headY = legH + torsoH + headSize * 0.48f + bodyBob
        batch.addBox(0f, headY, -0.04f * hs, headSize, headSize, headSize, pal.skinTile, pal.skinTile, pal.skinTile)
        val eyeEm = if (z.aiState == ZombieAiState.CHASING) 0.95f else 0.52f
        val eyeZ = -0.04f * hs - headSize * 0.51f
        batch.addBox(-0.10f * hs, headY + 0.04f * hs, eyeZ, 0.09f * hs, 0.06f * hs, 0.04f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = eyeEm)
        batch.addBox(0.10f * hs, headY + 0.04f * hs, eyeZ, 0.09f * hs, 0.06f * hs, 0.04f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = eyeEm)

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, z.x, z.y, z.z)
        Matrix.rotateM(host.modelMatrix, 0, -z.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
        GLES30.glUniformMatrix4fv(host.uWorldMvp, 1, false, host.mvpMatrix, 0)

        val fl = z.hitFlash
        GLES30.glUniform4f(host.uWorldTint, 1f + fl * 1.4f, 1f - fl * 0.25f, 1f - fl * 0.25f, 1f)
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniformMatrix4fv(host.uWorldMvp, 1, false, host.vpMatrix, 0)
    }

    private fun drawCorpse(host: VoxelRenderer, sim: GameSimulation, c: ZombieCorpseState) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, c.x, c.y + 0.2f, c.z)
        batch.setLight(sl, bl)

        val pal = paletteFor(c.variant)
        val s = c.variant.bodyScale

        if (c.isPulped) {
            // Flattened dark crushed remains — unmistakably safe & neutralized
            batch.addBox(0f, 0.05f, 0f, 0.82f * s, 0.09f, 1.05f * s, CddaTileId.RUBBLE, CddaTileId.RUBBLE, TileId.SWATCH_SHADOW)
            batch.addBox(-0.18f * s, 0.08f, 0.16f * s, 0.26f * s, 0.08f, 0.26f * s, pal.shirtTile, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
            batch.addBox(0.20f * s, 0.07f, -0.22f * s, 0.22f * s, 0.07f, 0.22f * s, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        } else {
            // Intact supine downed zombie corpse (warning: will reanimate unless pulped!)
            batch.addBox(0f, 0.13f, -0.05f, 0.46f * s, 0.24f, 0.64f * s, pal.shirtTile, pal.shirtTile, pal.shirtTile)
            batch.addBox(0f, 0.16f, -0.54f * s, 0.36f * s, 0.28f, 0.36f * s, pal.skinTile, pal.skinTile, pal.skinTile)
            batch.addBox(-0.14f * s, 0.11f, 0.56f * s, 0.18f * s, 0.19f, 0.62f * s, pal.pantsTile, pal.pantsTile, pal.pantsTile)
            batch.addBox(0.14f * s, 0.11f, 0.54f * s, 0.18f * s, 0.19f, 0.62f * s, pal.pantsTile, pal.pantsTile, pal.pantsTile)
            batch.addTransformedBox(-0.34f * s, 0.11f, -0.14f * s, 0.15f * s, 0.15f, 0.54f * s, 0f, 22f, 0f, pal.skinTile)
            batch.addTransformedBox(0.34f * s, 0.11f, -0.12f * s, 0.15f * s, 0.15f, 0.54f * s, 0f, -18f, 0f, pal.skinTile)
            // Subtle pulsing eye glint when close to reanimating (< 60s remaining)
            if (c.reviveTimerSeconds < 60f) {
                batch.addBox(0f, 0.31f, -0.56f * s, 0.20f * s, 0.05f, 0.06f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = 0.85f)
            }
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, c.x, c.y, c.z)
        Matrix.rotateM(host.modelMatrix, 0, -c.yaw, 0f, 1f, 0f)
        Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
        GLES30.glUniformMatrix4fv(host.uWorldMvp, 1, false, host.mvpMatrix, 0)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.drawBatch(batch)
        GLES30.glUniformMatrix4fv(host.uWorldMvp, 1, false, host.vpMatrix, 0)
    }
}
