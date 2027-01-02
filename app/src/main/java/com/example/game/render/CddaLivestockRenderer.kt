package com.example.game.render

import android.opengl.Matrix
import com.example.game.core.LivestockEntity
import com.example.game.core.LivestockSpecies
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.sim.GameSimulation
import kotlin.math.sin

/**
 * Cel-shaded voxel renderer for Wave 2A livestock (Chicken, Goat, Cattle, Rideable Horse).
 * Reuses host.entityBatch to avoid per-frame allocations.
 */
internal object CddaLivestockRenderer {
    fun drawAll(host: VoxelRenderer, sim: GameSimulation) {
        val entities = sim.cddaLivestock.entities
        if (entities.isEmpty()) return
        val batch = host.entityBatch
        for (e in entities) {
            // Hide the horse slightly below or render as mount beneath player
            batch.reset()
            val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, e.x, e.y + 0.6f, e.z)
            batch.setLight(sl, bl)
            buildRig(batch, e, mounted = (e.id == sim.cddaLivestock.mountedId))

            Matrix.setIdentityM(host.modelMatrix, 0)
            val yOff = if (e.id == sim.cddaLivestock.mountedId) -0.45f else 0f
            Matrix.translateM(host.modelMatrix, 0, e.x, e.y + yOff, e.z)
            Matrix.rotateM(host.modelMatrix, 0, -e.yaw, 0f, 1f, 0f)
            host.applyModelMatrix(host.modelMatrix)
            host.drawBatch(batch)
            host.resetModelMatrix()
        }
    }

    private fun buildRig(batch: DynamicVoxelBatch, e: LivestockEntity, mounted: Boolean) {
        val swing = sin(e.walkPhase) * (if (mounted) 0.16f else 0.10f)
        when (e.species) {
            LivestockSpecies.CHICKEN -> {
                val body = TileId.SWATCH_WHITE
                val beak = TileId.SWATCH_GOLD
                val comb = TileId.CORAL
                batch.addBox(0f, 0.30f, 0f, 0.34f, 0.28f, 0.42f, body, body, body)
                batch.addBox(0f, 0.50f, 0.18f, 0.22f, 0.22f, 0.22f, body, body, body)
                batch.addBox(0f, 0.64f, 0.20f, 0.08f, 0.10f, 0.14f, comb, comb, comb)
                batch.addBox(0f, 0.47f, 0.32f, 0.10f, 0.06f, 0.10f, beak, beak, beak)
                batch.addBox(-0.09f, 0.10f, swing * 0.5f, 0.06f, 0.20f, 0.06f, beak, beak, beak)
                batch.addBox(0.09f, 0.10f, -swing * 0.5f, 0.06f, 0.20f, 0.06f, beak, beak, beak)
            }
            LivestockSpecies.GOAT -> {
                val coat = TileId.STONE
                val horn = TileId.MAT_WORN_STEEL
                batch.addBox(0f, 0.58f, 0f, 0.44f, 0.40f, 0.78f, coat, coat, coat)
                batch.addBox(0f, 0.86f, 0.40f, 0.28f, 0.28f, 0.32f, coat, coat, coat)
                batch.addBox(-0.10f, 1.06f, 0.34f, 0.06f, 0.18f, 0.08f, horn, horn, horn)
                batch.addBox(0.10f, 1.06f, 0.34f, 0.06f, 0.18f, 0.08f, horn, horn, horn)
                addQuadLegs(batch, 0.14f, 0.28f, 0.24f, 0.46f, 0.12f, swing, horn)
            }
            LivestockSpecies.CATTLE -> {
                val hide = TileId.MAT_LEATHER_WRAP
                val patch = TileId.SWATCH_WHITE
                val hoof = TileId.MAT_WORN_STEEL
                batch.addBox(0f, 0.82f, 0f, 0.78f, 0.68f, 1.24f, hide, hide, hide)
                batch.addBox(0.12f, 0.90f, -0.10f, 0.56f, 0.32f, 0.48f, patch, patch, patch)
                batch.addBox(0f, 1.06f, 0.70f, 0.46f, 0.44f, 0.46f, hide, hide, hide)
                batch.addBox(-0.22f, 1.32f, 0.64f, 0.08f, 0.16f, 0.08f, patch, patch, patch)
                batch.addBox(0.22f, 1.32f, 0.64f, 0.08f, 0.16f, 0.08f, patch, patch, patch)
                addQuadLegs(batch, 0.24f, 0.42f, 0.32f, 0.62f, 0.18f, swing, hoof)
            }
            LivestockSpecies.HORSE -> {
                val coat = TileId.MAT_LEATHER_WRAP
                val mane = TileId.DARK_OAK_PLANKS
                val saddle = TileId.OAK_PLANKS
                val bag = TileId.MAT_OLIVE_DRAB
                // Torso
                batch.addBox(0f, 0.94f, 0f, 0.62f, 0.56f, 1.38f, coat, coat, coat)
                // Neck & head
                batch.addBox(0f, 1.34f, 0.62f, 0.34f, 0.64f, 0.36f, coat, coat, coat)
                batch.addBox(0f, 1.56f, 0.92f, 0.30f, 0.28f, 0.48f, coat, coat, coat)
                batch.addBox(0f, 1.44f, 0.44f, 0.12f, 0.56f, 0.14f, mane, mane, mane)
                // Tail
                batch.addBox(0f, 0.86f, -0.76f, 0.14f, 0.54f, 0.14f, mane, mane, mane)
                // Visible saddle
                if (e.hasSaddle) {
                    batch.addBox(0f, 1.24f, 0.0f, 0.68f, 0.14f, 0.58f, saddle, saddle, saddle)
                }
                // Visible saddlebags
                if (e.hasSaddlebags) {
                    batch.addBox(-0.38f, 0.98f, -0.26f, 0.18f, 0.32f, 0.36f, bag, bag, bag)
                    batch.addBox(0.38f, 0.98f, -0.26f, 0.18f, 0.32f, 0.36f, bag, bag, bag)
                }
                addQuadLegs(batch, 0.20f, 0.48f, 0.36f, 0.72f, 0.16f, swing, mane)
            }
        }
    }

    private fun addQuadLegs(
        batch: DynamicVoxelBatch,
        offX: Float,
        offZ: Float,
        centerY: Float,
        height: Float,
        width: Float,
        swing: Float,
        tile: Int,
    ) {
        batch.addBox(-offX, centerY, offZ + swing, width, height, width, tile, tile, tile)
        batch.addBox(offX, centerY, offZ - swing, width, height, width, tile, tile, tile)
        batch.addBox(-offX, centerY, -offZ - swing, width, height, width, tile, tile, tile)
        batch.addBox(offX, centerY, -offZ + swing, width, height, width, tile, tile, tile)
    }
}
