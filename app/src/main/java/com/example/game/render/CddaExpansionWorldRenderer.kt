package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.CddaTileId
import com.example.game.core.ItemId
import com.example.game.core.LodgedProjectile
import com.example.game.core.MetalworkStationKind
import com.example.game.core.MetalworkStationNode
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.sim.GameSimulation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Renders the 3D cel-shaded homestead metalwork stations (Charcoal Kiln, Makeshift Forge,
 * Iron Anvil), lodged arrows/bolts/throwing knives/javelins stuck in terrain or corpses,
 * live hold-to-aim parabolic throw preview beads + landing ring, and crackling Shocker
 * ground-lightning arc bursts.
 */
internal object CddaExpansionWorldRenderer {

    fun drawWorldEntities(host: VoxelRenderer, sim: GameSimulation) {
        val stations = sim.cddaMetalwork.stations
        val lodged = sim.lodgedProjectiles
        val arcs = sim.zombieAndStealthSystem.electricArcs
        val preview = sim.throwPreviewArc

        if (stations.isEmpty() && lodged.isEmpty() && arcs.isEmpty() && preview == null) return

        val t = sim.worldElapsedSeconds.toFloat()
        val px = sim.playerX
        val pz = sim.playerZ

        for (st in stations) {
            val dx = (st.x + 0.5f) - px
            val dz = (st.z + 0.5f) - pz
            if (dx * dx + dz * dz > 54f * 54f) continue
            drawMetalworkStation(host, sim, st, t)
        }
        for (lp in lodged) {
            val dx = lp.x - px
            val dz = lp.z - pz
            if (dx * dx + dz * dz > 36f * 36f) continue
            drawLodgedProjectile(host, sim, lp, t)
        }
        if (arcs.isNotEmpty()) {
            drawElectricArcs(host, sim, t)
        }
        if (preview != null && preview.pointCount > 0) {
            drawThrowPreviewArc(host, sim, preview, t)
        }
    }

    private fun drawMetalworkStation(
        host: VoxelRenderer,
        sim: GameSimulation,
        st: MetalworkStationNode,
        t: Float,
    ) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, st.x + 0.5f, st.y + 0.6f, st.z + 0.5f)
        batch.setLight(sl, maxOf(bl, if (st.embersGlow > 0.1f) 0.55f else 0f))

        when (st.kind) {
            MetalworkStationKind.CHARCOAL_KILN -> {
                val active = st.isKilnActive
                val pulse = if (active) 0.65f + sin(t * 5.4f + st.x) * 0.25f else 0.08f
                // Heavy domed clay/masonry kiln base + tapered upper ring + top vent chimney
                batch.addBox(0f, 0.26f, 0f, 0.92f, 0.52f, 0.92f, CddaTileId.CHARCOAL_KILN_BODY, CddaTileId.CHARCOAL_KILN_BODY, CddaTileId.CHARCOAL_KILN_BODY)
                batch.addBox(0f, 0.62f, 0f, 0.72f, 0.26f, 0.72f, CddaTileId.CHARCOAL_KILN_BODY, CddaTileId.CHARCOAL_KILN_TOP, CddaTileId.CHARCOAL_KILN_BODY)
                batch.addBox(0f, 0.86f, 0f, 0.34f, 0.24f, 0.34f, CddaTileId.CHARCOAL_KILN_TOP, CddaTileId.CHARCOAL_KILN_TOP, CddaTileId.CHARCOAL_KILN_BODY)
                // Riveted iron front door + amber slit glow
                batch.addBox(0f, 0.24f, 0.47f, 0.44f, 0.42f, 0.08f, CddaTileId.CHARCOAL_KILN_DOOR, CddaTileId.CHARCOAL_KILN_DOOR, CddaTileId.CHARCOAL_KILN_DOOR)
                if (active || st.readyCharcoal > 0) {
                    val glowTile = if (active) TileId.SWATCH_FIRE else TileId.SWATCH_GOLD
                    batch.addBox(0f, 0.19f, 0.515f, 0.26f, 0.06f, 0.03f, glowTile, glowTile, glowTile, emissive = pulse)
                    if (active) {
                        val puffY = 1.04f + ((t * 0.55f + st.x * 0.3f) % 0.45f)
                        batch.addBox(sin(t * 2.2f) * 0.05f, puffY, 0f, 0.20f, 0.16f, 0.20f, TileId.SWATCH_SHADOW, CddaTileId.ASH_DEBRIS, TileId.SWATCH_SHADOW)
                    }
                }
            }
            MetalworkStationKind.MAKESHIFT_FORGE -> {
                val glow = 0.72f + sin(t * 8.5f + st.z) * 0.20f
                val bellowsPump = abs(sin(t * 2.4f + st.x)) * 0.05f
                // Four brick corner legs + thick hearth deck + low brick backsplash hood
                batch.addBox(-0.34f, 0.20f, -0.32f, 0.20f, 0.40f, 0.20f, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK)
                batch.addBox(0.34f, 0.20f, -0.32f, 0.20f, 0.40f, 0.20f, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK)
                batch.addBox(-0.34f, 0.20f, 0.32f, 0.20f, 0.40f, 0.20f, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK)
                batch.addBox(0.34f, 0.20f, 0.32f, 0.20f, 0.40f, 0.20f, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK)
                batch.addBox(0f, 0.44f, 0f, 0.94f, 0.16f, 0.88f, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK)
                // Glowing bed of hot forge coals
                batch.addBox(-0.08f, 0.56f, 0f, 0.56f, 0.12f, 0.52f, CddaTileId.FORGE_COALS, CddaTileId.FORGE_COALS, CddaTileId.FORGE_COALS, emissive = glow)
                batch.addBox(-0.08f, 0.65f + sin(t * 11f) * 0.02f, 0f, 0.22f, 0.12f, 0.22f, TileId.SWATCH_FIRE, TileId.SWATCH_GOLD, TileId.SWATCH_FIRE, emissive = 0.95f)
                // Back heat shield + animated side leather bellows
                batch.addBox(0f, 0.72f, -0.34f, 0.84f, 0.44f, 0.14f, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK, CddaTileId.FORGE_BRICK)
                batch.addTransformedBox(0.36f, 0.60f + bellowsPump, 0.08f, 0.22f, 0.20f + bellowsPump * 1.4f, 0.38f, 0f, 0f, -12f, CddaTileId.FORGE_BELLOWS)
            }
            MetalworkStationKind.IRON_ANVIL -> {
                // Iron-banded oak stump base
                batch.addBox(0f, 0.24f, 0f, 0.60f, 0.48f, 0.60f, CddaTileId.ANVIL_STUMP, CddaTileId.ANVIL_STUMP, CddaTileId.ANVIL_STUMP)
                // Forged anvil foot, narrow waist, broad flat face, tapered horn & heel
                batch.addBox(0f, 0.54f, 0f, 0.48f, 0.12f, 0.36f, CddaTileId.ANVIL_IRON, CddaTileId.ANVIL_IRON, CddaTileId.ANVIL_IRON)
                batch.addBox(0f, 0.68f, 0f, 0.26f, 0.18f, 0.24f, CddaTileId.ANVIL_IRON, CddaTileId.ANVIL_IRON, CddaTileId.ANVIL_IRON)
                batch.addBox(0f, 0.82f, 0f, 0.54f, 0.14f, 0.30f, CddaTileId.ANVIL_IRON, TileId.MAT_WORN_STEEL, CddaTileId.ANVIL_IRON)
                // Conical bick/horn pointing +X and square heel pointing -X
                batch.addBox(0.38f, 0.83f, 0f, 0.24f, 0.10f, 0.16f, CddaTileId.ANVIL_IRON, TileId.MAT_WORN_STEEL, CddaTileId.ANVIL_IRON)
                batch.addBox(0.54f, 0.83f, 0f, 0.14f, 0.06f, 0.08f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL)
                batch.addBox(-0.34f, 0.83f, 0f, 0.18f, 0.11f, 0.26f, CddaTileId.ANVIL_IRON, TileId.MAT_WORN_STEEL, CddaTileId.ANVIL_IRON)
            }
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, st.x + 0.5f, st.y.toFloat(), st.z + 0.5f)
        host.applyModelMatrix(host.modelMatrix)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawLodgedProjectile(
        host: VoxelRenderer,
        sim: GameSimulation,
        lp: LodgedProjectile,
        t: Float,
    ) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, lp.x, lp.y + 0.12f, lp.z)
        batch.setLight(sl, bl)

        val glint = 0.25f + abs(sin(t * 3.5f + lp.id)) * 0.35f
        when (lp.itemId) {
            ItemId.THROWING_KNIFE -> {
                // Sleek steel blade embedded forward (-Z) + wrapped dark hilt (+Z)
                batch.addBox(0f, 0f, -0.10f, 0.03f, 0.07f, 0.28f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = glint * 0.5f)
                batch.addBox(0f, 0f, 0.05f, 0.08f, 0.11f, 0.03f, TileId.MAT_FORGED_IRON, TileId.MAT_FORGED_IRON, TileId.MAT_FORGED_IRON)
                batch.addBox(0f, 0f, 0.14f, 0.045f, 0.055f, 0.18f, TileId.MAT_LEATHER_WRAP, TileId.MAT_LEATHER_WRAP, TileId.MAT_LEATHER_WRAP)
            }
            ItemId.STEEL_JAVELIN -> {
                // Long steel-tipped throwing spear
                batch.addBox(0f, 0f, 0f, 0.05f, 0.05f, 1.12f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0f, 0f, -0.64f, 0.08f, 0.08f, 0.24f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = glint * 0.45f)
                batch.addBox(0f, 0f, 0.48f, 0.07f, 0.07f, 0.14f, TileId.MAT_BRASS, TileId.MAT_BRASS, TileId.MAT_BRASS)
            }
            ItemId.BROADHEAD_ARROW -> {
                batch.addBox(0f, 0f, 0f, 0.05f, 0.05f, 0.68f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0f, 0f, -0.37f, 0.13f, 0.05f, 0.16f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, emissive = glint * 0.5f)
                batch.addBox(0f, 0f, 0.28f, 0.16f, 0.04f, 0.14f, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE)
            }
            ItemId.FIRE_ARROW -> {
                batch.addBox(0f, 0f, 0f, 0.05f, 0.05f, 0.68f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0f, 0f, -0.36f, 0.11f, 0.11f, 0.14f, TileId.SWATCH_FIRE, TileId.SWATCH_GOLD, TileId.SWATCH_FIRE, emissive = 0.85f)
                batch.addBox(0f, 0f, 0.28f, 0.15f, 0.04f, 0.14f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD)
            }
            ItemId.STEEL_BOLT -> {
                batch.addBox(0f, 0f, 0f, 0.05f, 0.05f, 0.48f, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL, TileId.MAT_WORN_STEEL)
                batch.addBox(0f, 0f, -0.26f, 0.09f, 0.09f, 0.12f, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, emissive = glint)
                batch.addBox(0f, 0f, 0.18f, 0.14f, 0.04f, 0.12f, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD, TileId.SWATCH_GOLD)
            }
            else -> {
                batch.addBox(0f, 0f, 0f, 0.055f, 0.055f, 0.66f, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD, TileId.SWATCH_WOOD)
                batch.addBox(0f, 0f, -0.35f, 0.085f, 0.085f, 0.12f, TileId.SWATCH_STONE, TileId.SWATCH_STONE, TileId.SWATCH_STONE)
                batch.addBox(0f, 0f, 0.27f, 0.15f, 0.04f, 0.14f, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE)
            }
        }

        val horiz = sqrt(lp.dirX * lp.dirX + lp.dirZ * lp.dirZ).toDouble()
        val yawDeg = Math.toDegrees(atan2(lp.dirX.toDouble(), (-lp.dirZ).toDouble())).toFloat()
        val pitchDeg = Math.toDegrees(atan2(lp.dirY.toDouble(), horiz.coerceAtLeast(0.0001))).toFloat()
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, lp.x, lp.y, lp.z)
        Matrix.rotateM(host.modelMatrix, 0, -yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(host.modelMatrix, 0, pitchDeg, 1f, 0f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawElectricArcs(host: VoxelRenderer, sim: GameSimulation, t: Float) {
        val batch = host.entityBatch
        batch.reset()
        batch.setLight(0.95f, 1.0f)
        var count = 0
        for (arc in sim.zombieAndStealthSystem.electricArcs) {
            val fade = (arc.ttl / arc.maxTtl.coerceAtLeast(0.05f)).coerceIn(0f, 1f)
            val segs = 4
            var prevX = arc.x1
            var prevY = arc.y1
            var prevZ = arc.z1
            for (s in 1..segs) {
                val f = s.toFloat() / segs.toFloat()
                val jitter = if (s == segs) 0f else sin(t * 48f + arc.seed * 3.1f + s * 2.7f) * 0.24f
                val nx = arc.x1 + (arc.x2 - arc.x1) * f + jitter
                val ny = arc.y1 + (arc.y2 - arc.y1) * f + abs(jitter) * 0.5f
                val nz = arc.z1 + (arc.z2 - arc.z1) * f - jitter * 0.7f
                val mx = (prevX + nx) * 0.5f
                val my = (prevY + ny) * 0.5f
                val mz = (prevZ + nz) * 0.5f
                val dx = nx - prevX
                val dy = ny - prevY
                val dz = nz - prevZ
                val segLen = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.05f)
                val thickness = (0.045f + 0.035f * fade)
                batch.addBox(mx, my, mz, thickness, thickness, segLen * 0.9f, TileId.SWATCH_DIAMOND, TileId.SWATCH_WHITE, TileId.SWATCH_DIAMOND, emissive = 1.0f)
                prevX = nx
                prevY = ny
                prevZ = nz
                count++
            }
        }
        if (count == 0) return
        Matrix.setIdentityM(host.modelMatrix, 0)
        host.applyModelMatrix(host.modelMatrix)
        GLES30.glUniform4f(host.uWorldTint, 0.72f, 0.96f, 1.0f, 1f)
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }

    private fun drawThrowPreviewArc(
        host: VoxelRenderer,
        sim: GameSimulation,
        preview: com.example.game.core.ThrowPreviewArc,
        t: Float,
    ) {
        val batch = host.entityBatch
        batch.reset()
        batch.setLight(0.95f, 0.9f)
        val beadTile = if (preview.hitsEntity) TileId.SWATCH_FIRE else TileId.SWATCH_GOLD
        val pulse = 1.0f + sin(t * 9.0f) * 0.16f

        for (i in 1 until preview.pointCount) {
            val x = preview.points[i * 3]
            val y = preview.points[i * 3 + 1]
            val z = preview.points[i * 3 + 2]
            val sz = if (i % 2 == 0) 0.095f else 0.07f
            batch.addBox(x, y, z, sz * pulse, sz * pulse, sz * pulse, beadTile, beadTile, beadTile, emissive = 0.92f)
        }

        // Landing ring (blast radius for explosive/smoke/molotov, tight crosshair ring for knives/javelins)
        val ringR = if (preview.blastRadius > 0.25f) preview.blastRadius else 0.42f
        val ringSegs = 12
        val ry = preview.landingY + 0.08f
        for (i in 0 until ringSegs) {
            val ang = (i.toFloat() / ringSegs.toFloat()) * (2f * PI.toFloat()) + t * 0.8f
            val rx = preview.landingX + cos(ang) * ringR
            val rz = preview.landingZ + sin(ang) * ringR
            batch.addBox(rx, ry, rz, 0.14f, 0.05f, 0.14f, beadTile, beadTile, beadTile, emissive = 0.95f)
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        host.applyModelMatrix(host.modelMatrix)
        if (preview.hitsEntity) {
            GLES30.glUniform4f(host.uWorldTint, 1.0f, 0.55f, 0.35f, 1f)
        } else {
            GLES30.glUniform4f(host.uWorldTint, 1.0f, 0.90f, 0.45f, 1f)
        }
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }
}
