package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.core.VoxelLightProps
import com.example.game.core.WorldGrid
import com.example.game.sim.GameSimulation
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders world-space wireframe & beacon overlays (block target box, air-bridge preview,
 * mining cracks, shockwave rings, altar/portal beacons, crystal beams) and the 3D
 * first-person held item/block viewmodel pass.
 */
internal class WorldOverlayAndViewmodelRenderer(
    private val host: VoxelRenderer,
    private val sim: GameSimulation,
) {
    private val viewmodelBatch = DynamicVoxelBatch(1536)
    private val wireCubeBuf: FloatBuffer = WireGeometry.buildUnitCubeLines()
    private val ringBuf: FloatBuffer = WireGeometry.buildRingVertices(36)
    private val crystalBeamBuf: FloatBuffer = ByteBuffer.allocateDirect(4 * 2 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    fun drawOverlays() {
        // Mining crack stage overlay directly over targeted block
        val hit = sim.targetHit
        if (hit != null && sim.breakProgress > 0.02f && !sim.input.inTitleDiorama) {
            val stage = (sim.breakProgress * 9.9f).toInt().coerceIn(0, 9)
            val (cSky, cBlk) = VoxelLightEngine.sampleEntityLight(sim.world, sim.playerX, sim.playerY + 1.0f, sim.playerZ)
            host.entityBatch.reset()
            host.entityBatch.setLight(cSky, cBlk)
            host.entityBatch.addBox(
                hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f,
                1.015f, 1.015f, 1.015f,
                TileId.CRACK_BASE + stage, TileId.CRACK_BASE + stage, TileId.CRACK_BASE + stage,
            )
            GLES30.glUniform1f(host.uWorldAlphaCut, 0.1f)
            host.drawBatch(host.entityBatch)
            GLES30.glUniform1f(host.uWorldAlphaCut, 0.5f)
        }

        // Solid Color Line / Beacon Pass
        GLES30.glUseProgram(host.colorProgram)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)

        // Block target selection wireframe
        if (hit != null && !sim.input.inTitleDiorama) {
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, hit.x.toFloat(), hit.y.toFloat(), hit.z.toFloat())
            Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
            GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
            GLES30.glUniform4f(host.uColColor, 0.25f, 0.95f, 0.72f, 0.92f)
            GLES30.glLineWidth(3.0f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
        } else if (!sim.input.inTitleDiorama && sim.biomePreview == null) {
            val bridgeTarget = sim.bridgePreviewTarget
            if (bridgeTarget != null) {
                Matrix.setIdentityM(host.modelMatrix, 0)
                Matrix.translateM(
                    host.modelMatrix,
                    0,
                    bridgeTarget.first.toFloat(),
                    bridgeTarget.second.toFloat(),
                    bridgeTarget.third.toFloat(),
                )
                Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                GLES30.glUniform4f(host.uColColor, 0.98f, 0.75f, 0.14f, 0.78f)
                GLES30.glLineWidth(2.5f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
            }
        }

        // Green / Red 3D AABB wireframe preview while aiming a Biome Seed off a bridge
        val biomePreview = sim.biomePreview
        if (biomePreview != null && !sim.input.inTitleDiorama) {
            val sx = (biomePreview.maxX - biomePreview.minX + 1).toFloat()
            val sy = (biomePreview.maxY - biomePreview.minY + 1).toFloat()
            val sz = (biomePreview.maxZ - biomePreview.minZ + 1).toFloat()
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(
                host.modelMatrix,
                0,
                biomePreview.minX.toFloat(),
                biomePreview.minY.toFloat(),
                biomePreview.minZ.toFloat(),
            )
            Matrix.scaleM(host.modelMatrix, 0, sx, sy, sz)
            Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
            GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
            if (biomePreview.isValid) {
                GLES30.glUniform4f(host.uColColor, 0.20f, 0.92f, 0.45f, 0.92f)
            } else {
                GLES30.glUniform4f(host.uColColor, 0.95f, 0.25f, 0.28f, 0.92f)
            }
            GLES30.glLineWidth(3.5f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
        }

        // Boss Shockwave Rings
        for (sw in sim.shockwaves) {
            val alpha = (1f - sw.radius / sw.maxRadius).coerceIn(0f, 1f)
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, sw.x, sw.y, sw.z)
            Matrix.scaleM(host.modelMatrix, 0, sw.radius, 1f, sw.radius)
            Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
            GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
            GLES30.glUniform4f(host.uColColor, sw.colorR, sw.colorG, sw.colorB, alpha * 0.95f)
            GLES30.glLineWidth(6.0f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, ringBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 72)
        }

        // Subtle glowing ring marking the nearest Boss Altar pedestal beacon when placed in-world
        val altar = sim.findNearestAltarCoord()
        if (altar != null) {
            val altarPulse = 1.15f + sin(sim.worldTime * 3f) * 0.14f
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, altar.first + 0.5f, altar.second + 1.08f, altar.third + 0.5f)
            Matrix.scaleM(host.modelMatrix, 0, altarPulse, 1f, altarPulse)
            Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
            GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
            GLES30.glUniform4f(host.uColColor, 0.72f, 0.54f, 1.0f, 0.78f)
            GLES30.glLineWidth(3.5f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, ringBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 72)
        }

        // Glowing teal/violet ring marking the End Portal when unlocked
        if (sim.portalUnlocked) {
            val portalPulse = if (sim.portalActive) 2.2f + sin(sim.worldTime * 5f) * 0.25f else 2.1f
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, WorldGrid.PORTAL_X + 0.5f, WorldGrid.PORTAL_Y + 1.08f, WorldGrid.PORTAL_Z + 0.5f)
            Matrix.scaleM(host.modelMatrix, 0, portalPulse, 1f, portalPulse)
            Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
            GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
            if (sim.portalActive) GLES30.glUniform4f(host.uColColor, 0.85f, 0.35f, 1.0f, 0.95f)
            else GLES30.glUniform4f(host.uColColor, 0.08f, 0.82f, 0.72f, 0.78f)
            GLES30.glLineWidth(4.5f)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, ringBuf)
            GLES30.glDrawArrays(GLES30.GL_LINES, 0, 72)
        }

        // Purple healing beam tethers from surviving Void Crystals to the Ender Void Dragon
        val dragon = sim.activeDragon
        if (dragon != null) {
            crystalBeamBuf.clear()
            var lineVerts = 0
            for (c in dragon.crystals) {
                if (!c.alive) continue
                val bob = sin(sim.worldTime * 3.5f + c.x) * 0.25f
                crystalBeamBuf.put(c.x).put(c.y + bob).put(c.z)
                crystalBeamBuf.put(dragon.x).put(dragon.y).put(dragon.z)
                lineVerts += 2
            }
            if (lineVerts > 0) {
                crystalBeamBuf.flip()
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.vpMatrix, 0)
                val beamPulse = 0.65f + 0.30f * sin(sim.worldTime * 7f)
                GLES30.glUniform4f(host.uColColor, 0.88f, 0.38f, 1.0f, beamPulse)
                GLES30.glLineWidth(4.0f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, crystalBeamBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, lineVerts)
            }
        }

        GLES30.glDisableVertexAttribArray(0)
    }

    fun drawFirstPersonViewmodel() {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(host.worldProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, host.atlasTexId)
        GLES30.glUniform1i(host.uWorldAtlas, 0)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniform1f(host.uWorldFogStart, 50f)
        GLES30.glUniform1f(host.uWorldFogEnd, 100f)

        val heldSlot = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(heldSlot.itemId)
        val enchantGlow = if (heldSlot.enchant != 0) 0.55f else 0f
        val (ex, ey, ez) = sim.getEyePosition()
        val (eyeSky, eyeBlk) = VoxelLightEngine.sampleEntityLight(sim.world, ex, ey, ez)
        val heldGlow = VoxelLightProps.heldItemLightLevel(heldSlot.itemId) * 0.85f
        ViewmodelBuilder.buildHeldItem(
            viewmodelBatch,
            heldDef,
            enchantGlow,
            includeHand = true,
            skyLight = eyeSky,
            blockLight = maxOf(eyeBlk, heldGlow),
        )

        val bobX = sin(sim.walkBobPhase) * 0.035f * sim.walkAmount
        val bobY = abs(cos(sim.walkBobPhase)) * 0.03f * sim.walkAmount
        val swing = sin(sim.swingProgress * PI.toFloat())
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, 0.56f + bobX - swing * 0.24f, -0.46f + bobY - swing * 0.14f, -1.12f - swing * 0.16f)
        Matrix.rotateM(host.modelMatrix, 0, -18f - swing * 48f, 1f, 0f, 0f)
        Matrix.rotateM(host.modelMatrix, 0, -24f + swing * 18f, 0f, 1f, 0f)
        Matrix.multiplyMM(host.mvpMatrix, 0, host.projMatrix, 0, host.modelMatrix, 0)
        GLES30.glUniformMatrix4fv(host.uWorldMvp, 1, false, host.mvpMatrix, 0)
        host.drawBatch(viewmodelBatch)
    }
}
