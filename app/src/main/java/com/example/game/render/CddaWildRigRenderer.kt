package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.CddaTileId
import com.example.game.core.CddaWildCorpse
import com.example.game.core.CddaWildEntity
import com.example.game.core.CddaWildSpecies
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.core.WildAiState
import com.example.game.sim.GameSimulation
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bespoke cel-shaded 3D skeletal renderer for non-zombie CDDA wildlife & Cataclysm rival threats:
 * - White-Tail Deer: slender quadruped, raised neck, forked antlers, grazing dip & high-leap gallop
 * - Timber Wolf: low-slung canine, forward snout, bushy tail, prowling crouch & lunging bite
 * - Giant Wasp: hovering segmented insectoid, twin fluttering wing pairs, curved hazard stinger
 * - Mi-Go: tall asymmetric alien carapace, eyeless fungal head with mimicry glow crest, crab pincers
 */
internal object CddaWildRigRenderer {

    data class WildPalette(
        val faceTile: Int,
        val coatTile: Int,
        val accentTile: Int,
        val limbTile: Int,
    )

    fun paletteFor(species: CddaWildSpecies): WildPalette = when (species) {
        CddaWildSpecies.DEER -> WildPalette(
            faceTile = CddaTileId.WILD_DEER_FACE,
            coatTile = CddaTileId.WILD_DEER_COAT,
            accentTile = CddaTileId.WILD_DEER_BELLY,
            limbTile = CddaTileId.WILD_DEER_ANTLER,
        )
        CddaWildSpecies.WOLF -> WildPalette(
            faceTile = CddaTileId.WILD_WOLF_FACE,
            coatTile = CddaTileId.WILD_WOLF_COAT,
            accentTile = CddaTileId.WILD_WOLF_BELLY,
            limbTile = CddaTileId.WILD_WOLF_PAW,
        )
        CddaWildSpecies.GIANT_WASP -> WildPalette(
            faceTile = CddaTileId.WILD_WASP_FACE,
            coatTile = CddaTileId.WILD_WASP_BANDED,
            accentTile = CddaTileId.WILD_WASP_WING,
            limbTile = CddaTileId.WILD_WASP_CHITIN,
        )
        CddaWildSpecies.MI_GO -> WildPalette(
            faceTile = CddaTileId.WILD_MIGO_HEAD,
            coatTile = CddaTileId.WILD_MIGO_CARAPACE,
            accentTile = CddaTileId.WILD_MIGO_CREST,
            limbTile = CddaTileId.WILD_MIGO_WING,
        )
    }

    fun render(host: VoxelRenderer, sim: GameSimulation, entities: List<CddaWildEntity>, corpses: List<CddaWildCorpse>) {
        if (entities.isEmpty() && corpses.isEmpty()) return
        for (e in entities) {
            if (e.isDead) continue
            val dx = e.x - sim.playerX
            val dz = e.z - sim.playerZ
            if (dx * dx + dz * dz > 74f * 74f) continue
            drawLiveEntity(host, sim, e)
        }
        for (c in corpses) {
            if (c.isButchered) continue
            val dx = c.x - sim.playerX
            val dz = c.z - sim.playerZ
            if (dx * dx + dz * dz > 58f * 58f) continue
            drawCorpse(host, sim, c)
        }
    }

    private fun drawLiveEntity(host: VoxelRenderer, sim: GameSimulation, e: CddaWildEntity) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, e.x, e.y + 0.9f, e.z)
        batch.setLight(sl, bl)

        val pal = paletteFor(e.species)
        val hurtEm = if (e.hurtFlash > 0f) 0.55f else 0f
        when (e.species) {
            CddaWildSpecies.DEER -> buildDeerMesh(batch, e, pal, hurtEm)
            CddaWildSpecies.WOLF -> buildWolfMesh(batch, e, pal, hurtEm)
            CddaWildSpecies.GIANT_WASP -> buildGiantWaspMesh(batch, e, pal, hurtEm)
            CddaWildSpecies.MI_GO -> buildMiGoMesh(batch, e, pal, hurtEm)
        }
        flushBatch(host, batch, e.x, e.y, e.z, e.yaw)
    }

    private fun buildDeerMesh(b: DynamicVoxelBatch, e: CddaWildEntity, p: WildPalette, em: Float) {
        val moving = e.vx * e.vx + e.vz * e.vz > 0.08f
        val gallop = e.aiState == WildAiState.FLEEING
        val legSwing = if (moving) sin(e.animPhase) * (if (gallop) 36f else 22f) else 0f
        val bounce = if (gallop) kotlin.math.abs(sin(e.animPhase)) * 0.22f else if (moving) kotlin.math.abs(sin(e.animPhase)) * 0.04f else 0f
        val grazeDip = if (e.aiState == WildAiState.GRAZING) (0.5f + 0.5f * sin(e.grazeTimer * 1.8f)) * 42f else 0f

        // Slender elongated body + cream underbelly
        b.addBox(0f, 0.92f + bounce, 0f, 0.44f, 0.42f, 0.98f, p.coatTile, p.coatTile, p.coatTile, emissive = em)
        b.addBox(0f, 0.72f + bounce, 0f, 0.36f, 0.14f, 0.86f, p.accentTile, p.accentTile, p.accentTile, emissive = em)
        // White-tail flag (flares straight up when fleeing!)
        val tailPitch = if (gallop) -68f else -18f
        b.addTransformedBox(0f, 1.06f + bounce, -0.52f, 0.14f, 0.26f, 0.12f, tailPitch, 0f, 0f, p.accentTile, em)
        // Raised slender neck & deer head with snout and ears
        val neckPitch = -18f + grazeDip
        b.addTransformedBox(0f, 1.24f + bounce - grazeDip * 0.005f, 0.44f, 0.22f, 0.46f, 0.24f, neckPitch, 0f, 0f, p.coatTile, em)
        val headY = 1.48f + bounce - grazeDip * 0.011f
        val headZ = 0.58f + grazeDip * 0.005f
        b.addTransformedBox(0f, headY, headZ, 0.26f, 0.24f, 0.32f, grazeDip * 0.45f, 0f, 0f, p.faceTile, em)
        b.addTransformedBox(0f, headY - 0.04f, headZ + 0.20f, 0.16f, 0.14f, 0.20f, grazeDip * 0.45f, 0f, 0f, p.accentTile, em)
        // Flared ears
        b.addTransformedBox(-0.17f, headY + 0.13f, headZ - 0.04f, 0.08f, 0.18f, 0.08f, 0f, 0f, 26f, p.coatTile, em)
        b.addTransformedBox(0.17f, headY + 0.13f, headZ - 0.04f, 0.08f, 0.18f, 0.08f, 0f, 0f, -26f, p.coatTile, em)
        // Branching ivory stag antlers (unmistakable silhouette!)
        b.addTransformedBox(-0.12f, headY + 0.26f, headZ, 0.045f, 0.32f, 0.045f, -10f, 0f, 24f, p.limbTile, em)
        b.addTransformedBox(0.12f, headY + 0.26f, headZ, 0.045f, 0.32f, 0.045f, -10f, 0f, -24f, p.limbTile, em)
        b.addTransformedBox(-0.24f, headY + 0.36f, headZ + 0.05f, 0.04f, 0.22f, 0.04f, 14f, 0f, 44f, p.limbTile, em)
        b.addTransformedBox(0.24f, headY + 0.36f, headZ + 0.05f, 0.04f, 0.22f, 0.04f, 14f, 0f, -44f, p.limbTile, em)
        // 4 long slender legs
        b.addTransformedBox(-0.15f, 0.40f + bounce * 0.4f, 0.34f, 0.11f, 0.78f, 0.11f, legSwing, 0f, 0f, p.coatTile, em)
        b.addTransformedBox(0.15f, 0.40f + bounce * 0.4f, 0.34f, 0.11f, 0.78f, 0.11f, -legSwing, 0f, 0f, p.coatTile, em)
        b.addTransformedBox(-0.15f, 0.40f + bounce * 0.4f, -0.34f, 0.11f, 0.78f, 0.11f, -legSwing, 0f, 0f, p.coatTile, em)
        b.addTransformedBox(0.15f, 0.40f + bounce * 0.4f, -0.34f, 0.11f, 0.78f, 0.11f, legSwing, 0f, 0f, p.coatTile, em)
    }

    private fun buildWolfMesh(b: DynamicVoxelBatch, e: CddaWildEntity, p: WildPalette, em: Float) {
        val moving = e.vx * e.vx + e.vz * e.vz > 0.06f
        val stalk = e.aiState == WildAiState.STALKING
        val crouchY = if (stalk) -0.10f else 0f
        val swing = if (moving) sin(e.animPhase) * 28f else 0f
        val lungeZ = sin(e.attackAnim * PI.toFloat()) * 0.30f

        // Broad shaggy chest + lean hind torso + pale belly
        b.addBox(0f, 0.62f + crouchY, 0.12f + lungeZ, 0.42f, 0.38f, 0.46f, p.coatTile, p.coatTile, p.coatTile, emissive = em)
        b.addBox(0f, 0.58f + crouchY, -0.24f + lungeZ, 0.34f, 0.32f, 0.44f, p.coatTile, p.coatTile, p.coatTile, emissive = em)
        b.addBox(0f, 0.45f + crouchY, 0.04f + lungeZ, 0.30f, 0.12f, 0.66f, p.accentTile, p.accentTile, p.accentTile, emissive = em)
        // Canine head, forward snout & pointed ears
        val headPitch = if (stalk) 12f else -e.attackAnim * 18f
        b.addTransformedBox(0f, 0.76f + crouchY, 0.48f + lungeZ, 0.30f, 0.28f, 0.30f, headPitch, 0f, 0f, p.faceTile, em)
        b.addTransformedBox(0f, 0.70f + crouchY, 0.68f + lungeZ, 0.18f, 0.16f, 0.22f, headPitch, 0f, 0f, p.accentTile, em)
        b.addTransformedBox(-0.11f, 0.94f + crouchY, 0.42f + lungeZ, 0.08f, 0.14f, 0.07f, 0f, 0f, 10f, p.coatTile, em)
        b.addTransformedBox(0.11f, 0.94f + crouchY, 0.42f + lungeZ, 0.08f, 0.14f, 0.07f, 0f, 0f, -10f, p.coatTile, em)
        // Bushy tail (tucked when fleeing fire/gunshots!)
        val tailPitch = if (e.aiState == WildAiState.FLEEING) 42f else -14f + sin(e.animPhase * 0.7f) * 8f
        b.addTransformedBox(0f, 0.60f + crouchY, -0.58f + lungeZ, 0.14f, 0.15f, 0.44f, tailPitch, 0f, 0f, p.coatTile, em)
        // 4 sturdy legs with dark paws
        b.addTransformedBox(-0.15f, 0.26f + crouchY * 0.4f, 0.28f + lungeZ, 0.12f, 0.50f, 0.12f, swing, 0f, 0f, p.limbTile, em)
        b.addTransformedBox(0.15f, 0.26f + crouchY * 0.4f, 0.28f + lungeZ, 0.12f, 0.50f, 0.12f, -swing, 0f, 0f, p.limbTile, em)
        b.addTransformedBox(-0.14f, 0.26f + crouchY * 0.4f, -0.30f + lungeZ, 0.12f, 0.50f, 0.12f, -swing, 0f, 0f, p.limbTile, em)
        b.addTransformedBox(0.14f, 0.26f + crouchY * 0.4f, -0.30f + lungeZ, 0.12f, 0.50f, 0.12f, swing, 0f, 0f, p.limbTile, em)
    }

    private fun buildGiantWaspMesh(b: DynamicVoxelBatch, e: CddaWildEntity, p: WildPalette, em: Float) {
        val hoverY = e.species.hoverHeight + sin(e.animPhase * 2.2f) * 0.14f
        val swoopPitch = if (e.aiState == WildAiState.HOVER_SWOOP) 22f else 6f
        val stingCurl = sin(e.attackAnim * PI.toFloat()) * 36f
        // Rapid high-frequency wing blur flap!
        val wingFlap = sin(e.wingPhase) * 42f

        // Segmented glossy black thorax
        b.addTransformedBox(0f, hoverY + 0.34f, 0.08f, 0.34f, 0.30f, 0.42f, swoopPitch, 0f, 0f, p.limbTile, em)
        // Compound-eye insectoid head + antennae
        b.addTransformedBox(0f, hoverY + 0.30f, 0.42f, 0.28f, 0.28f, 0.26f, 14f, 0f, 0f, p.faceTile, em)
        b.addTransformedBox(-0.10f, hoverY + 0.48f, 0.54f, 0.03f, 0.22f, 0.03f, 34f, 0f, 18f, p.limbTile, em)
        b.addTransformedBox(0.10f, hoverY + 0.48f, 0.54f, 0.03f, 0.22f, 0.03f, 34f, 0f, -18f, p.limbTile, em)
        // Oversized yellow-and-black hazard abdomen + barbed stinger
        b.addTransformedBox(0f, hoverY + 0.24f - stingCurl * 0.003f, -0.44f, 0.38f, 0.34f, 0.64f, -18f - stingCurl, 0f, 0f, p.coatTile, em)
        b.addTransformedBox(0f, hoverY + 0.08f - stingCurl * 0.006f, -0.82f, 0.10f, 0.10f, 0.32f, -34f - stingCurl * 1.2f, 0f, 0f, p.limbTile, maxOf(em, 0.18f))
        // Twin fluttering cyan-veined wing pairs
        b.addTransformedBox(-0.46f, hoverY + 0.50f, 0.04f, 0.72f, 0.03f, 0.28f, 0f, -14f, 18f + wingFlap, p.accentTile, maxOf(em, 0.22f))
        b.addTransformedBox(0.46f, hoverY + 0.50f, 0.04f, 0.72f, 0.03f, 0.28f, 0f, 14f, -18f - wingFlap, p.accentTile, maxOf(em, 0.22f))
        b.addTransformedBox(-0.34f, hoverY + 0.46f, -0.14f, 0.52f, 0.03f, 0.20f, 0f, -26f, 10f - wingFlap * 0.7f, p.accentTile, maxOf(em, 0.18f))
        b.addTransformedBox(0.34f, hoverY + 0.46f, -0.14f, 0.52f, 0.03f, 0.20f, 0f, 26f, -10f + wingFlap * 0.7f, p.accentTile, maxOf(em, 0.18f))
        // 6 dangling jointed insect legs
        for (i in 0..2) {
            val zOff = 0.22f - i * 0.18f
            val legWiggle = sin(e.animPhase * 2f + i) * 10f
            b.addTransformedBox(-0.22f, hoverY + 0.08f, zOff, 0.05f, 0.34f, 0.05f, legWiggle, 0f, 22f, p.limbTile, em)
            b.addTransformedBox(0.22f, hoverY + 0.08f, zOff, 0.05f, 0.34f, 0.05f, -legWiggle, 0f, -22f, p.limbTile, em)
        }
    }

    private fun buildMiGoMesh(b: DynamicVoxelBatch, e: CddaWildEntity, p: WildPalette, em: Float) {
        val moving = e.vx * e.vx + e.vz * e.vz > 0.05f
        val twitch = sin(e.animPhase * 3.1f) * 4.5f
        val legSwing = if (moving) sin(e.animPhase) * 30f else 0f
        val slash = sin(e.attackAnim * PI.toFloat()) * 48f
        val crestGlow = maxOf(em, 0.28f + e.mimicGlowAnim * 0.65f)

        // Tall asymmetric pink-magenta segmented carapace torso
        b.addTransformedBox(0f, 1.18f, 0f, 0.48f, 0.78f, 0.36f, 8f, twitch * 0.6f, twitch * 0.4f, p.coatTile, em)
        // Bulbous eyeless fungal head + pulsing luminous teal mimicry crest
        b.addTransformedBox(0f, 1.78f, 0.10f, 0.44f, 0.42f, 0.44f, -6f, -twitch, 0f, p.faceTile, maxOf(em, 0.12f))
        b.addTransformedBox(0f, 2.04f, 0.08f, 0.32f, 0.18f, 0.34f, 0f, twitch * 1.4f, 0f, p.accentTile, crestGlow)
        // Ridged dorsal alien wings (folded asymmetrically behind shoulders)
        val wingBuzz = sin(e.wingPhase * 0.6f) * 8f
        b.addTransformedBox(-0.34f, 1.38f, -0.26f, 0.18f, 0.76f, 0.08f, -18f, -28f - wingBuzz, 22f, p.limbTile, em)
        b.addTransformedBox(0.34f, 1.38f, -0.26f, 0.18f, 0.76f, 0.08f, -18f, 28f + wingBuzz, -22f, p.limbTile, em)
        // Twin multi-jointed crab-like pincer arms!
        b.addTransformedBox(-0.38f, 1.24f, 0.22f, 0.14f, 0.56f, 0.14f, -48f - slash, 12f, 14f, p.coatTile, em)
        b.addTransformedBox(-0.44f, 1.06f, 0.56f, 0.18f, 0.16f, 0.36f, -10f - slash * 0.6f, -16f, 0f, p.accentTile, crestGlow)
        b.addTransformedBox(0.38f, 1.24f, 0.22f, 0.14f, 0.56f, 0.14f, -48f + slash * 0.5f, -12f, -14f, p.coatTile, em)
        b.addTransformedBox(0.44f, 1.06f, 0.56f, 0.18f, 0.16f, 0.36f, -10f + slash * 0.3f, 16f, 0f, p.accentTile, crestGlow)
        // Tall insectoid stalker legs
        b.addTransformedBox(-0.20f, 0.44f, 0.04f, 0.13f, 0.88f, 0.13f, legSwing, 0f, 6f, p.coatTile, em)
        b.addTransformedBox(0.20f, 0.44f, -0.04f, 0.13f, 0.88f, 0.13f, -legSwing, 0f, -6f, p.coatTile, em)
    }

    private fun drawCorpse(host: VoxelRenderer, sim: GameSimulation, c: CddaWildCorpse) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, c.x, c.y + 0.3f, c.z)
        batch.setLight(sl, bl)
        val p = paletteFor(c.species)
        // Fallen flat cel-shaded corpse silhouette distinct per species
        batch.addBox(0f, 0.16f, 0f, 0.54f, 0.26f, 0.88f, p.coatTile, p.coatTile, p.coatTile, emissive = 0f)
        batch.addBox(0f, 0.18f, 0.52f, 0.28f, 0.24f, 0.28f, p.faceTile, p.faceTile, p.faceTile, emissive = 0f)
        batch.addBox(-0.34f, 0.10f, 0.12f, 0.24f, 0.10f, 0.14f, p.limbTile, p.limbTile, p.limbTile, emissive = 0f)
        batch.addBox(0.34f, 0.10f, -0.14f, 0.24f, 0.10f, 0.14f, p.accentTile, p.accentTile, p.accentTile, emissive = 0f)
        flushBatch(host, batch, c.x, c.y, c.z, c.yaw)
    }

    private fun flushBatch(host: VoxelRenderer, batch: DynamicVoxelBatch, x: Float, y: Float, z: Float, yaw: Float) {
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, x, y, z)
        Matrix.rotateM(host.modelMatrix, 0, yaw, 0f, 1f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }
}
