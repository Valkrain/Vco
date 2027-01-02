package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.core.TimeFreezeState
import com.example.game.core.VoxelLightEngine
import com.example.game.core.VoxelLightProps
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.Projectile
import com.example.game.sim.ProjectileKind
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
    private val projectileTrailBuf: FloatBuffer = ByteBuffer.allocateDirect(2 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val weatherLinesBuf: FloatBuffer = ByteBuffer.allocateDirect(MAX_WEATHER_STREAKS * 2 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val puddleQuadBuf: FloatBuffer = ByteBuffer.allocateDirect(6 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private val cableLineBuf: FloatBuffer = ByteBuffer.allocateDirect(MAX_CABLE_LINES * 2 * 3 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()
    private var projectileTrailFade = 0f
    private var lastOverlayWorldTime = 0f

    companion object {
        private const val MAX_WEATHER_STREAKS = 180
        private const val MAX_CABLE_LINES = 48
    }

    fun drawOverlays() {
        // Persistent crack stage overlays over all nearby damaged blocks
        val hit = sim.targetHit
        if (!sim.input.inTitleDiorama && sim.blockDamage.isNotEmpty()) {
            val maxDistSq = 32f * 32f
            val px = sim.playerX
            val py = sim.playerY
            val pz = sim.playerZ
            host.entityBatch.reset()
            var drawn = 0
            for ((coord, entry) in sim.blockDamage) {
                if (drawn >= 96) break
                val dx = (coord.x + 0.5f) - px
                val dy = (coord.y + 0.5f) - py
                val dz = (coord.z + 0.5f) - pz
                if (dx * dx + dy * dy + dz * dz > maxDistSq) continue
                if (!sim.world.inBounds(coord.x, coord.y, coord.z)) continue
                val currentBid = sim.world.getBlock(coord.x, coord.y, coord.z)
                if (currentBid != entry.blockId || sim.blockDamageSystem.isUnbreakable(currentBid)) continue
                val maxHp = sim.blockDamageSystem.maxDurability(currentBid)
                if (!maxHp.isFinite()) continue
                val frac = (entry.damage / maxHp).coerceIn(0f, 1f)
                if (frac <= 0.02f) continue
                val stage = (frac * 9.9f).toInt().coerceIn(0, 9)
                val (cSky, cBlk) = VoxelLightEngine.sampleEntityLight(sim.world, coord.x + 0.5f, coord.y + 0.5f, coord.z + 0.5f)
                host.entityBatch.setLight(cSky, cBlk)
                host.entityBatch.addBox(
                    coord.x + 0.5f, coord.y + 0.5f, coord.z + 0.5f,
                    1.015f, 1.015f, 1.015f,
                    TileId.CRACK_BASE + stage, TileId.CRACK_BASE + stage, TileId.CRACK_BASE + stage,
                )
                drawn++
            }
            if (drawn > 0) {
                GLES30.glUniform1f(host.uWorldAlphaCut, 0.1f)
                host.drawBatch(host.entityBatch)
                GLES30.glUniform1f(host.uWorldAlphaCut, 0.5f)
            }
        }

        // Fading crimson blood decals and gleaming floor-ejected brass casing clusters
        if (!sim.input.inTitleDiorama && (sim.cddaBloodDecals.decals.isNotEmpty() || sim.cddaFloorBrass.stacks.isNotEmpty())) {
            val px = sim.playerX
            val py = sim.playerY
            val pz = sim.playerZ
            val maxDistSq = 28f * 28f
            host.entityBatch.reset()
            var overlayDrawn = 0
            for (d in sim.cddaBloodDecals.decals) {
                if (overlayDrawn >= 96) break
                val dx = (d.x + 0.5f) - px
                val dy = (d.y + 0.1f) - py
                val dz = (d.z + 0.5f) - pz
                if (dx * dx + dy * dy + dz * dz > maxDistSq) continue
                val scale = (0.72f + (d.variant and 1) * 0.14f) * (0.55f + 0.45f * d.alpha)
                val (cSky, cBlk) = VoxelLightEngine.sampleEntityLight(sim.world, d.x + 0.5f, d.y + 0.15f, d.z + 0.5f)
                host.entityBatch.setLight(cSky, cBlk)
                host.entityBatch.addBox(
                    d.x + 0.5f, d.y + 0.02f, d.z + 0.5f,
                    scale, 0.015f, scale,
                    com.example.game.core.CddaTileId.BLOOD_DECAL,
                    com.example.game.core.CddaTileId.BLOOD_DECAL,
                    com.example.game.core.CddaTileId.BLOOD_DECAL,
                )
                overlayDrawn++
            }
            for (s in sim.cddaFloorBrass.stacks.values) {
                if (overlayDrawn >= 160) break
                val dx = (s.x + 0.5f) - px
                val dy = (s.y + 0.1f) - py
                val dz = (s.z + 0.5f) - pz
                if (dx * dx + dy * dy + dz * dz > maxDistSq) continue
                val scale = (0.48f + (s.count.coerceAtMost(8) * 0.045f))
                val (cSky, cBlk) = VoxelLightEngine.sampleEntityLight(sim.world, s.x + 0.5f, s.y + 0.15f, s.z + 0.5f)
                host.entityBatch.setLight(cSky, cBlk)
                host.entityBatch.addBox(
                    s.x + 0.5f, s.y + 0.028f, s.z + 0.5f,
                    scale, 0.018f, scale,
                    com.example.game.core.CddaTileId.BRASS_CASING_DECAL,
                    com.example.game.core.CddaTileId.BRASS_CASING_DECAL,
                    com.example.game.core.CddaTileId.BRASS_CASING_DECAL,
                )
                overlayDrawn++
            }
            if (overlayDrawn > 0) {
                GLES30.glUniform1f(host.uWorldAlphaCut, 0.15f)
                host.drawBatch(host.entityBatch)
                GLES30.glUniform1f(host.uWorldAlphaCut, 0.5f)
            }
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

        // Physical fluid puddles / ice sheets / boiling pools (color-tinted flat quads, zero per-frame allocations)
        if (!sim.input.inTitleDiorama && sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && sim.cddaPhysicalFluids.cells.isNotEmpty()) {
            val px = sim.playerX
            val py = sim.playerY
            val pz = sim.playerZ
            val maxDistSq = 28f * 28f
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
            GLES30.glDepthMask(false)
            puddleQuadBuf.position(0)
            puddleQuadBuf.put(0f).put(0.032f).put(0f)
            puddleQuadBuf.put(1f).put(0.032f).put(0f)
            puddleQuadBuf.put(1f).put(0.032f).put(1f)
            puddleQuadBuf.put(0f).put(0.032f).put(0f)
            puddleQuadBuf.put(1f).put(0.032f).put(1f)
            puddleQuadBuf.put(0f).put(0.032f).put(1f)
            puddleQuadBuf.position(0)
            GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, puddleQuadBuf)
            var drawn = 0
            for (c in sim.cddaPhysicalFluids.cells.values) {
                if (drawn >= 96) break
                val dx = (c.x + 0.5f) - px
                val dy = (c.y + 0.1f) - py
                val dz = (c.z + 0.5f) - pz
                if (dx * dx + dy * dy + dz * dz > maxDistSq) continue
                val hex = c.kind.accentHex.toInt()
                var r = ((hex ushr 16) and 0xFF) / 255f
                var g = ((hex ushr 8) and 0xFF) / 255f
                var b = (hex and 0xFF) / 255f
                val a = when (c.phase) {
                    com.example.game.core.FluidPhase.FROZEN -> {
                        r = r * 0.55f + 0.42f
                        g = g * 0.55f + 0.44f
                        b = b * 0.55f + 0.45f
                        0.80f
                    }
                    com.example.game.core.FluidPhase.BOILING -> {
                        r = minOf(1f, r + 0.18f)
                        g = minOf(1f, g + 0.18f)
                        b = minOf(1f, b + 0.18f)
                        0.72f
                    }
                    else -> (0.34f + c.depth * 0.11f).coerceAtMost(0.76f)
                }
                Matrix.setIdentityM(host.modelMatrix, 0)
                Matrix.translateM(host.modelMatrix, 0, c.x.toFloat(), c.y.toFloat(), c.z.toFloat())
                Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                GLES30.glUniform4f(host.uColColor, r, g, b, a)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 6)
                drawn++
            }
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        // Physical Power Grid extension cables bridging distant nodes
        if (!sim.input.inTitleDiorama && sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && sim.cddaPowerGrid.allCableLinks().isNotEmpty()) {
            cableLineBuf.clear()
            var count = 0
            for (link in sim.cddaPowerGrid.allCableLinks()) {
                if (count >= MAX_CABLE_LINES) break
                cableLineBuf.put(link.a.x + 0.5f).put(link.a.y + 0.55f).put(link.a.z + 0.5f)
                cableLineBuf.put(link.b.x + 0.5f).put(link.b.y + 0.55f).put(link.b.z + 0.5f)
                count++
            }
            if (count > 0) {
                cableLineBuf.flip()
                Matrix.setIdentityM(host.modelMatrix, 0)
                Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                GLES30.glUniform4f(host.uColColor, 0.98f, 0.72f, 0.14f, 0.92f)
                GLES30.glLineWidth(3.0f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, cableLineBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, count * 2)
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

        // Furniture Blueprint Placement wireframe & placed persistent ghost markers (CDDA mode)
        if (!sim.input.inTitleDiorama && sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val bpPreview = sim.blueprintPlacementPreview
            if (bpPreview != null) {
                Matrix.setIdentityM(host.modelMatrix, 0)
                Matrix.translateM(host.modelMatrix, 0, bpPreview.x.toFloat(), bpPreview.y.toFloat(), bpPreview.z.toFloat())
                Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                if (bpPreview.valid) {
                    GLES30.glUniform4f(host.uColColor, 0.18f, 0.88f, 0.65f, 0.92f)
                } else {
                    GLES30.glUniform4f(host.uColColor, 0.95f, 0.25f, 0.28f, 0.92f)
                }
                GLES30.glLineWidth(3.5f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)

                // Facing indicator tick from box center toward placed front
                val cx = bpPreview.x + 0.5f
                val cy = bpPreview.y + 0.5f
                val cz = bpPreview.z + 0.5f
                val (fx, fz) = when (bpPreview.facing and 0x3) {
                    com.example.game.core.BlockOrientation.FACING_WEST -> -0.58f to 0f
                    com.example.game.core.BlockOrientation.FACING_NORTH -> 0f to -0.58f
                    com.example.game.core.BlockOrientation.FACING_EAST -> 0.58f to 0f
                    else -> 0f to 0.58f
                }
                projectileTrailBuf.clear()
                projectileTrailBuf.put(cx).put(cy).put(cz)
                projectileTrailBuf.put(cx + fx).put(cy).put(cz + fz)
                projectileTrailBuf.flip()
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.vpMatrix, 0)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, projectileTrailBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
            }

            if (sim.ghostBlueprints.isNotEmpty()) {
                val px = sim.playerX
                val py = sim.playerY
                val pz = sim.playerZ
                val maxGhostDistSq = 36f * 36f
                val activeCraft = sim.activeCraft
                val pulse = 0.62f + 0.28f * sin(sim.worldTime * 3.8f)
                for (ghost in sim.ghostBlueprints.values) {
                    val dx = (ghost.x + 0.5f) - px
                    val dy = (ghost.y + 0.5f) - py
                    val dz = (ghost.z + 0.5f) - pz
                    if (dx * dx + dy * dy + dz * dz > maxGhostDistSq) continue
                    val isBuildingThis = activeCraft != null &&
                        activeCraft.actionKind == com.example.game.sim.TimedActionKind.BUILD_FURNITURE &&
                        activeCraft.targetX == ghost.x &&
                        activeCraft.targetY == ghost.y &&
                        activeCraft.targetZ == ghost.z
                    val heightScale = if (isBuildingThis) {
                        val frac = (activeCraft.elapsed / activeCraft.duration.coerceAtLeast(0.1f)).coerceIn(0.12f, 1.0f)
                        frac
                    } else {
                        1.0f
                    }
                    Matrix.setIdentityM(host.modelMatrix, 0)
                    Matrix.translateM(host.modelMatrix, 0, ghost.x.toFloat(), ghost.y.toFloat(), ghost.z.toFloat())
                    if (heightScale < 0.999f) {
                        Matrix.scaleM(host.modelMatrix, 0, 1f, heightScale, 1f)
                    }
                    Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                    GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                    if (isBuildingThis) {
                        GLES30.glUniform4f(host.uColColor, 0.98f, 0.75f, 0.14f, 0.95f)
                        GLES30.glLineWidth(3.8f)
                    } else {
                        GLES30.glUniform4f(host.uColColor, 0.22f, 0.74f, 0.97f, pulse)
                        GLES30.glLineWidth(2.8f)
                    }
                    GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
                    GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
                }
            }

            val dragActive = sim.activeCraft
            if (dragActive != null && dragActive.actionKind == com.example.game.sim.TimedActionKind.DRAG_FURNITURE) {
                Matrix.setIdentityM(host.modelMatrix, 0)
                Matrix.translateM(host.modelMatrix, 0, dragActive.destX.toFloat(), dragActive.destY.toFloat(), dragActive.destZ.toFloat())
                Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                GLES30.glUniform4f(host.uColColor, 0.20f, 0.92f, 0.55f, 0.90f)
                GLES30.glLineWidth(3.2f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
            }

            val grabbed = sim.furnitureSystem.grabbedCoord
            if (grabbed != null) {
                val gPulse = 0.65f + 0.30f * sin(sim.worldTime * 5.2f)
                Matrix.setIdentityM(host.modelMatrix, 0)
                Matrix.translateM(host.modelMatrix, 0, grabbed.x.toFloat(), grabbed.y.toFloat(), grabbed.z.toFloat())
                Matrix.multiplyMM(host.mvpMatrix, 0, host.vpMatrix, 0, host.modelMatrix, 0)
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.mvpMatrix, 0)
                GLES30.glUniform4f(host.uColColor, 0.98f, 0.80f, 0.20f, gPulse)
                GLES30.glLineWidth(4.2f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, wireCubeBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 24)
            }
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
            val altarPulse = 1.15f + sin(sim.simTime * 3f) * 0.14f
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
            val portalPulse = if (sim.portalActive) 2.2f + sin(sim.simTime * 5f) * 0.25f else 2.1f
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, sim.world.portalX + 0.5f, sim.world.portalY + 1.08f, sim.world.portalZ + 0.5f)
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
                val bob = sin(sim.simTime * 3.5f + c.x) * 0.25f
                crystalBeamBuf.put(c.x).put(c.y + bob).put(c.z)
                crystalBeamBuf.put(dragon.x).put(dragon.y).put(dragon.z)
                lineVerts += 2
            }
            if (lineVerts > 0) {
                crystalBeamBuf.flip()
                GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.vpMatrix, 0)
                val beamPulse = 0.65f + 0.30f * sin(sim.simTime * 7f)
                GLES30.glUniform4f(host.uColColor, 0.88f, 0.38f, 1.0f, beamPulse)
                GLES30.glLineWidth(4.0f)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, crystalBeamBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, lineVerts)
            }
        }

        // Subtle cool ice-cyan arc trails behind suspended projectiles when time is frozen
        drawFrozenProjectileTrails()

        // Roof-occluded 3D rain streaks and drifting snow flurries in CDDA weather
        drawWeatherPrecipitation()

        GLES30.glDisableVertexAttribArray(0)
    }

    private fun drawWeatherPrecipitation() {
        if (sim.input.inTitleDiorama || sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (sim.playerY < -1.5f) return
        val w = sim.weatherState.weather
        val rain = w.rainIntensity
        val snow = w.snowIntensity
        if (rain <= 0.01f && snow <= 0.01f) return

        val isSnow = snow > rain
        val intensity = maxOf(rain, snow).coerceIn(0f, 1f)
        val count = (48 + (MAX_WEATHER_STREAKS - 48) * intensity).toInt().coerceIn(0, MAX_WEATHER_STREAKS)
        val anchorX = kotlin.math.floor(sim.playerX)
        val anchorY = kotlin.math.floor(sim.playerY)
        val anchorZ = kotlin.math.floor(sim.playerZ)
        val t = sim.simTime
        val fallSpeed = if (isSnow) 2.2f else 15.5f
        val spanY = 14f
        val radiusXZ = 11.5f
        val streakLen = if (isSnow) 0.22f else 0.78f
        val slantX = if (isSnow) 0.10f else 0.16f
        val slantZ = if (isSnow) 0.08f else 0.10f

        weatherLinesBuf.clear()
        var vertCount = 0
        for (i in 0 until count) {
            val h1 = ((i * 73856093) xor 0x27d4eb2d) and 0x7FFFFFFF
            val h2 = ((i * 19349663) xor 0x165667b1) and 0x7FFFFFFF
            val h3 = ((i * 83492791) xor 0x45d9f3b) and 0x7FFFFFFF
            val rx = ((h1 % 1000) / 1000f - 0.5f) * 2f * radiusXZ
            val rz = ((h2 % 1000) / 1000f - 0.5f) * 2f * radiusXZ
            if (rx * rx + rz * rz < 1.3f) continue
            val yPhase = ((h3 % 1000) / 1000f) * spanY
            val rawY = ((yPhase - t * fallSpeed) % spanY + spanY) % spanY
            val sway = if (isSnow) sin(t * 2.1f + i * 0.7f) * 0.35f else 0f
            val x0 = anchorX + rx + sway
            val y0 = anchorY - 1.5f + rawY
            val z0 = anchorZ + rz + (if (isSnow) cos(t * 1.7f + i * 0.5f) * 0.30f else 0f)

            val bx = kotlin.math.floor(x0).toInt()
            val by = kotlin.math.floor(y0).toInt()
            val bz = kotlin.math.floor(z0).toInt()
            if (hasRoofOverhead(bx, by, bz)) continue

            weatherLinesBuf.put(x0).put(y0).put(z0)
            weatherLinesBuf.put(x0 + slantX).put(y0 - streakLen).put(z0 + slantZ)
            vertCount += 2
        }
        if (vertCount <= 0) return

        weatherLinesBuf.flip()
        GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.vpMatrix, 0)
        if (isSnow) {
            GLES30.glUniform4f(host.uColColor, 0.92f, 0.96f, 1.0f, 0.72f)
            GLES30.glLineWidth(3.2f)
        } else {
            GLES30.glUniform4f(host.uColColor, 0.64f, 0.82f, 0.98f, 0.44f)
            GLES30.glLineWidth(2.0f)
        }
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, weatherLinesBuf)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, vertCount)
    }

    private fun hasRoofOverhead(bx: Int, by: Int, bz: Int): Boolean {
        for (dy in 0..8) {
            val y = by + dy
            if (sim.world.inBounds(bx, y, bz) && com.example.game.core.BlockRegistry.isSolid(sim.world.getBlock(bx, y, bz))) {
                return true
            }
        }
        return false
    }

    private fun drawFrozenProjectileTrails() {
        val realDt = (sim.worldTime - lastOverlayWorldTime).coerceIn(0f, 0.1f)
        lastOverlayWorldTime = sim.worldTime
        val isFreezeDebug = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG && !sim.input.inTitleDiorama
        val targetFade = if (isFreezeDebug && sim.timeFreezeState == TimeFreezeState.FROZEN) 1f else 0f
        val blendRate = if (targetFade > projectileTrailFade) 9f else 7f
        projectileTrailFade += (targetFade - projectileTrailFade) * (realDt * blendRate).coerceAtMost(1f)
        if (!isFreezeDebug || projectileTrailFade <= 0.02f || sim.projectiles.isEmpty()) return

        GLES30.glUniformMatrix4fv(host.uColMvp, 1, false, host.vpMatrix, 0)
        for (p in sim.projectiles) {
            val count = p.trailCount
            if (count <= 0) continue
            val segTotal = count
            val lineWidth = when (p.kind) {
                ProjectileKind.BULLET -> 2.4f
                ProjectileKind.PELLET -> 1.8f
                ProjectileKind.GRENADE -> 3.4f
                ProjectileKind.MOLOTOV -> 3.6f
                ProjectileKind.SMOKE_CANISTER -> 3.2f
                ProjectileKind.NOISEMAKER -> 3.0f
                ProjectileKind.SNOWBALL -> 2.5f
                ProjectileKind.ARROW,
                ProjectileKind.WOOD_ARROW,
                ProjectileKind.BROADHEAD_ARROW,
                ProjectileKind.FIRE_ARROW,
                ProjectileKind.THROWING_KNIFE,
                ProjectileKind.STEEL_JAVELIN,
                ProjectileKind.STEEL_BOLT,
                -> 3.0f
                ProjectileKind.ACID_SPIT -> 3.2f
                ProjectileKind.ELECTRIC_BOLT -> 2.8f
            }
            GLES30.glLineWidth(lineWidth)
            for (i in 0 until segTotal) {
                val ri0 = p.trailRingIndex(i)
                val x0 = p.trailX[ri0]
                val y0 = p.trailY[ri0]
                val z0 = p.trailZ[ri0]
                val x1: Float
                val y1: Float
                val z1: Float
                if (i < count - 1) {
                    val ri1 = p.trailRingIndex(i + 1)
                    x1 = p.trailX[ri1]
                    y1 = p.trailY[ri1]
                    z1 = p.trailZ[ri1]
                } else {
                    x1 = p.x
                    y1 = p.y
                    z1 = p.z
                }
                val t = (i + 1).toFloat() / segTotal.toFloat()
                val alpha = (0.06f + 0.50f * t * t) * projectileTrailFade
                val (r, g, b) = when (p.kind) {
                    ProjectileKind.BULLET -> Triple(0.56f, 0.90f, 1.00f)
                    ProjectileKind.PELLET -> Triple(0.76f, 0.92f, 0.99f)
                    ProjectileKind.GRENADE -> Triple(0.32f, 0.78f, 0.96f)
                    ProjectileKind.MOLOTOV -> Triple(1.00f, 0.48f, 0.14f)
                    ProjectileKind.SMOKE_CANISTER -> Triple(0.74f, 0.78f, 0.84f)
                    ProjectileKind.NOISEMAKER -> Triple(0.98f, 0.80f, 0.22f)
                    ProjectileKind.SNOWBALL -> Triple(0.72f, 0.90f, 0.99f)
                    ProjectileKind.ARROW,
                    ProjectileKind.WOOD_ARROW,
                    -> Triple(0.38f, 0.80f, 0.99f)
                    ProjectileKind.BROADHEAD_ARROW -> Triple(0.95f, 0.34f, 0.34f)
                    ProjectileKind.FIRE_ARROW -> Triple(1.00f, 0.56f, 0.18f)
                    ProjectileKind.THROWING_KNIFE -> Triple(0.84f, 0.88f, 0.94f)
                    ProjectileKind.STEEL_JAVELIN -> Triple(0.68f, 0.78f, 0.90f)
                    ProjectileKind.STEEL_BOLT -> Triple(0.76f, 0.88f, 0.96f)
                    ProjectileKind.ACID_SPIT -> Triple(0.52f, 0.94f, 0.14f)
                    ProjectileKind.ELECTRIC_BOLT -> Triple(0.22f, 0.85f, 1.00f)
                }
                projectileTrailBuf.clear()
                projectileTrailBuf.put(x0).put(y0).put(z0)
                projectileTrailBuf.put(x1).put(y1).put(z1)
                projectileTrailBuf.flip()
                GLES30.glUniform4f(host.uColColor, r, g, b, alpha)
                GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, projectileTrailBuf)
                GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
            }
        }
    }

    fun drawFirstPersonViewmodel() {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
        GLES30.glUseProgram(host.worldProgram)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, host.atlasTexId)
        GLES30.glUniform1i(host.uWorldAtlas, 0)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        GLES30.glUniformMatrix4fv(host.uWorldModel, 1, false, host.identityMatrix, 0)
        GLES30.glUniform3f(host.uWorldCamPos, 0f, 0f, 0f)
        GLES30.glUniform1f(host.uWorldFogStart, 500f)
        GLES30.glUniform1f(host.uWorldFogEnd, 1000f)
        GLES30.glUniform1f(host.uWorldFlashOn, 0f)

        val heldSlot = sim.slots[sim.selectedHotbarIndex]
        val heldDef = ItemRegistry.get(heldSlot.itemId)
        val enchantGlow = if (heldSlot.enchant != 0) 0.55f else 0f
        val (ex, ey, ez) = sim.getEyePosition()
        val (eyeSky, eyeBlk) = VoxelLightEngine.sampleEntityLight(sim.world, ex, ey, ez)
        val flashlightActive = heldSlot.itemId == ItemId.FLASHLIGHT && sim.flashlightOn
        val heldGlow = if (flashlightActive) 0.95f else VoxelLightProps.heldItemLightLevel(heldSlot.itemId) * 0.85f
        ViewmodelBuilder.buildHeldItem(
            viewmodelBatch,
            heldDef,
            enchantGlow,
            includeHand = true,
            skyLight = eyeSky,
            blockLight = maxOf(eyeBlk, heldGlow),
            flashlightOn = flashlightActive,
        )

        val aimCenter = sim.aimHazardHandler.firearmAimSnapshot.viewmodelCentering.coerceIn(0f, 1f)
        val recoilKick = sim.aimHazardHandler.aimRecoilKick.coerceIn(0f, 1.35f)
        val swayDamp = 1f - aimCenter * 0.72f
        val bobX = sin(sim.walkBobPhase) * 0.035f * sim.walkAmount * swayDamp
        val bobY = abs(cos(sim.walkBobPhase)) * 0.03f * sim.walkAmount * swayDamp
        val swing = sin(sim.swingProgress * PI.toFloat())
        val techCode = sim.aimHazardHandler.activeTechniqueAnimCode

        // Distinct first-person swing arcs for each martial arts technique + centered ADS firearm stance
        var tx = (0.56f * (1f - aimCenter * 0.52f)) + bobX
        var ty = (-0.46f + aimCenter * 0.14f) + bobY
        var tz = (-1.12f + aimCenter * 0.14f) + recoilKick * 0.12f
        var rx = -18f * (1f - aimCenter * 0.82f) + recoilKick * 14f
        var ry = -24f * (1f - aimCenter * 0.88f)
        var rz = 0f

        when (techCode) {
            1 -> { // RAPID_STRIKE: crisp twin snap-jab thrust
                val dbl = abs(sin(sim.swingProgress * PI.toFloat() * 2f))
                tx -= dbl * 0.14f
                ty += dbl * 0.04f
                tz -= dbl * 0.30f
                rx -= dbl * 24f
                ry += dbl * 8f
            }
            2 -> { // BRUTAL_STRIKE: high windup + heavy overhead downward cleave
                val phase = 1f - sim.swingProgress
                tx -= swing * 0.28f
                ty += (if (phase < 0.35f) 0.22f * swing else -0.26f * swing)
                tz -= swing * 0.24f
                rx -= swing * 76f
                rz += swing * 18f
            }
            3 -> { // SWEEP_TRIP: wide horizontal low sweeping slash
                val sweepArc = sin((sim.swingProgress - 0.5f) * PI.toFloat())
                tx -= 0.18f + sweepArc * 0.42f
                ty -= 0.18f * swing
                tz -= swing * 0.18f
                rx -= swing * 22f
                ry += sweepArc * 56f
                rz -= swing * 48f
            }
            4 -> { // FEINT: quick deceptive side-hitch
                val hitch = sin(sim.swingProgress * PI.toFloat() * 1.5f)
                tx -= hitch * 0.24f
                ty += abs(hitch) * 0.08f
                tz -= swing * 0.14f
                ry -= hitch * 34f
                rz += hitch * 24f
            }
            5 -> { // COUNTERATTACK: angled parry rise into sharp forward riposte thrust
                tx -= swing * 0.32f
                ty += swing * 0.10f
                tz -= swing * 0.36f
                rx -= swing * 32f
                ry += swing * 28f
                rz -= swing * 32f
            }
            else -> {
                tx -= swing * 0.24f
                ty -= swing * 0.14f
                tz -= swing * 0.16f
                rx -= swing * 48f
                ry += swing * 18f
            }
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, tx, ty, tz)
        Matrix.rotateM(host.modelMatrix, 0, rx, 1f, 0f, 0f)
        Matrix.rotateM(host.modelMatrix, 0, ry, 0f, 1f, 0f)
        if (abs(rz) > 0.01f) Matrix.rotateM(host.modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.multiplyMM(host.mvpMatrix, 0, host.projMatrix, 0, host.modelMatrix, 0)
        GLES30.glUniformMatrix4fv(host.uWorldMvp, 1, false, host.mvpMatrix, 0)
        host.drawBatch(viewmodelBatch)
    }
}
