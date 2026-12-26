package com.example.game.render

import com.example.game.core.AnimalDimensions
import com.example.game.core.AnimalKind
import com.example.game.core.BodyType
import com.example.game.core.LimbZone
import com.example.game.core.TileId
import com.example.game.sim.PassiveAnimalEntityState
import kotlin.math.sin

/**
 * Builds articulated 3D voxel meshes for passive animals across 5 shared body archetypes
 * (LIVESTOCK, BEAR, BIRD, SWIMMER, AMPHIBIAN). Visual proportions scale seamlessly from
 * AnimalDimensions and show per-segment injury shading while keeping wildlife limbs intact.
 */
internal object AnimalRigRenderer {
    fun buildAnimal(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        worldTime: Float,
    ) {
        val dims = AnimalDimensions.compute(a.kind, a.sizeScale, a.isBaby)
        val bs = a.kind.scale * dims.bodyScale
        val hs = a.kind.scale * dims.headScale
        when (a.kind.bodyType) {
            BodyType.LIVESTOCK -> buildLivestock(batch, a, bs, hs)
            BodyType.BEAR -> buildBear(batch, a, bs, hs)
            BodyType.BIRD -> buildBird(batch, a, bs, hs, worldTime)
            BodyType.SWIMMER -> buildSwimmer(batch, a, bs, hs, worldTime)
            BodyType.AMPHIBIAN -> buildAmphibian(batch, a, bs, hs, worldTime)
        }
    }

    private fun segTile(a: PassiveAnimalEntityState, zone: LimbZone, baseTile: Int): Int =
        if (a.body.isSeverelyInjured(zone)) TileId.NETHERRACK else baseTile

    private fun motionScale(a: PassiveAnimalEntityState, zone: LimbZone): Float = when {
        a.body.isSeverelyInjured(zone) -> 0.35f
        a.body.isInjured(zone) -> 0.62f
        else -> 1.0f
    }

    private fun addInjuryStripIfNeeded(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        zone: LimbZone,
        x: Float,
        y: Float,
        z: Float,
        w: Float,
        h: Float,
        d: Float,
    ) {
        if (!a.body.isInjured(zone)) return
        batch.addBox(x, y, z, w, h, d, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
    }

    /** Returns body roll/pitch degrees applied at the model matrix level for subtle archetype polish. */
    fun bodyRollDeg(a: PassiveAnimalEntityState): Float = when (a.kind.bodyType) {
        BodyType.BEAR -> if (a.isMoving && !a.inWater) sin(a.animPhase * 0.85f) * 3.4f else 0f
        BodyType.BIRD -> if (a.isMoving && !a.isAirborne) sin(a.animPhase * 1.4f) * 2.5f else 0f
        else -> 0f
    }

    /** Shared 4-legged livestock rig: Cow, Sheep, and stout lower-slung Pig. */
    private fun buildLivestock(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        bs: Float,
        hs: Float,
    ) {
        val p = a.kind.primaryTile
        val acc = a.kind.accentTile
        val isPig = a.kind == AnimalKind.PIG
        val legH = if (isPig) 0.24f else 0.38f
        val legW = if (isPig) 0.14f else 0.13f
        val bodySx = if (isPig) 0.50f else 0.52f
        val bodySy = if (isPig) 0.36f else 0.44f
        val bodySz = if (isPig) 0.66f else 0.74f
        val bodyY = legH + bodySy * 0.44f
        val legZ = bodySz * 0.32f
        val legX = bodySx * 0.34f
        val swing = if (a.isMoving) sin(a.animPhase) * 18f else 0f

        // 4 articulated legs resting on y = 0 (front -> LEFT/RIGHT_ARM, hind -> LEFT/RIGHT_LEG)
        val ly = legH * 0.5f * bs
        batch.addTransformedBox(-legX * bs, ly, -legZ * bs, legW * bs, legH * bs, legW * bs, swing * motionScale(a, LimbZone.LEFT_ARM), 0f, 0f, segTile(a, LimbZone.LEFT_ARM, acc))
        batch.addTransformedBox(legX * bs, ly, -legZ * bs, legW * bs, legH * bs, legW * bs, -swing * motionScale(a, LimbZone.RIGHT_ARM), 0f, 0f, segTile(a, LimbZone.RIGHT_ARM, acc))
        batch.addTransformedBox(-legX * bs, ly, legZ * bs, legW * bs, legH * bs, legW * bs, -swing * motionScale(a, LimbZone.LEFT_LEG), 0f, 0f, segTile(a, LimbZone.LEFT_LEG, acc))
        batch.addTransformedBox(legX * bs, ly, legZ * bs, legW * bs, legH * bs, legW * bs, swing * motionScale(a, LimbZone.RIGHT_LEG), 0f, 0f, segTile(a, LimbZone.RIGHT_LEG, acc))
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_ARM, -legX * bs, ly, -legZ * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_ARM, legX * bs, ly, -legZ * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_LEG, -legX * bs, ly, legZ * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_LEG, legX * bs, ly, legZ * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)

        // Torso
        val torsoTile = segTile(a, LimbZone.TORSO, p)
        batch.addBox(0f, bodyY * bs, 0f, bodySx * bs, bodySy * bs, bodySz * bs, torsoTile, torsoTile, torsoTile)
        if (a.kind == AnimalKind.SHEEP && !a.isSheared) {
            val fleeceTile = segTile(a, LimbZone.TORSO, TileId.FUR_SHEEP)
            batch.addBox(0f, (bodyY + 0.02f) * bs, 0f, (bodySx + 0.06f) * bs, (bodySy + 0.05f) * bs, (bodySz + 0.04f) * bs, fleeceTile, fleeceTile, fleeceTile)
        }
        addInjuryStripIfNeeded(batch, a, LimbZone.TORSO, 0f, (bodyY + bodySy * 0.34f) * bs, 0f, (bodySx + 0.08f) * bs, 0.08f * bs, 0.16f * bs)

        // Rear tail stub
        if (a.kind == AnimalKind.COW) {
            val wag = sin(a.animPhase * 0.7f) * 10f
            batch.addTransformedBox(0f, (bodyY - 0.04f) * bs, (bodySz * 0.5f + 0.04f) * bs, 0.06f * bs, 0.24f * bs, 0.06f * bs, 18f, 0f, wag, acc)
        } else if (isPig) {
            batch.addBox(0f, (bodyY + 0.06f) * bs, (bodySz * 0.5f + 0.04f) * bs, 0.08f * bs, 0.08f * bs, 0.09f * bs, TileId.MAT_CEL_SKIN, p, p)
        }

        // Head anchored flush against torso shoulders (baby head stays large relative to tiny body)
        val headSz = 0.34f
        val headSy = 0.32f
        val headSx = 0.34f
        val headY = (bodyY + bodySy * (if (isPig) 0.14f else 0.28f)) * bs + 0.06f * hs
        val headZ = -(bodySz * 0.5f) * bs - (headSz * 0.36f) * hs
        val bobY = if (a.isMoving) sin(a.animPhase * 2f) * 0.015f * hs else 0f
        val hy = headY + bobY

        val headTile = segTile(a, LimbZone.HEAD, p)
        batch.addBox(0f, hy, headZ, headSx * hs, headSy * hs, headSz * hs, headTile, headTile, if (a.kind == AnimalKind.SHEEP) segTile(a, LimbZone.HEAD, acc) else headTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.HEAD, 0f, hy + headSy * 0.42f * hs, headZ, (headSx * 0.65f) * hs, 0.06f * hs, 0.12f * hs)

        // Eyes
        val eyeZ = headZ - (headSz * 0.5f + 0.01f) * hs
        batch.addBox(-0.085f * hs, hy + 0.04f * hs, eyeZ, 0.055f * hs, 0.055f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        batch.addBox(0.085f * hs, hy + 0.04f * hs, eyeZ, 0.055f * hs, 0.055f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)

        when (a.kind) {
            AnimalKind.COW -> {
                batch.addBox(0f, hy - 0.07f * hs, headZ - (headSz * 0.5f + 0.03f) * hs, 0.22f * hs, 0.13f * hs, 0.08f * hs, TileId.MAT_CEL_SKIN, TileId.MAT_CEL_SKIN, TileId.MAT_LEATHER_WRAP)
                batch.addBox(-0.17f * hs, hy + 0.17f * hs, headZ + 0.02f * hs, 0.06f * hs, 0.10f * hs, 0.06f * hs, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(0.17f * hs, hy + 0.17f * hs, headZ + 0.02f * hs, 0.06f * hs, 0.10f * hs, 0.06f * hs, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
                batch.addBox(-0.21f * hs, hy + 0.07f * hs, headZ + 0.03f * hs, 0.09f * hs, 0.06f * hs, 0.05f * hs, headTile, headTile, headTile)
                batch.addBox(0.21f * hs, hy + 0.07f * hs, headZ + 0.03f * hs, 0.09f * hs, 0.06f * hs, 0.05f * hs, headTile, headTile, headTile)
            }
            AnimalKind.SHEEP -> {
                if (!a.isSheared) {
                    val crownTile = segTile(a, LimbZone.HEAD, TileId.FUR_SHEEP)
                    batch.addBox(0f, hy + 0.13f * hs, headZ + 0.02f * hs, 0.38f * hs, 0.13f * hs, 0.36f * hs, crownTile, crownTile, crownTile)
                }
                batch.addBox(-0.20f * hs, hy + 0.04f * hs, headZ + 0.03f * hs, 0.08f * hs, 0.06f * hs, 0.06f * hs, acc, acc, acc)
                batch.addBox(0.20f * hs, hy + 0.04f * hs, headZ + 0.03f * hs, 0.08f * hs, 0.06f * hs, 0.06f * hs, acc, acc, acc)
            }
            AnimalKind.PIG -> {
                val snoutZ = headZ - (headSz * 0.5f + 0.04f) * hs
                batch.addBox(0f, hy - 0.05f * hs, snoutZ, 0.18f * hs, 0.12f * hs, 0.09f * hs, TileId.MAT_CEL_SKIN, headTile, TileId.MAT_CEL_SKIN)
                batch.addBox(-0.045f * hs, hy - 0.05f * hs, snoutZ - 0.048f * hs, 0.03f * hs, 0.03f * hs, 0.015f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
                batch.addBox(0.045f * hs, hy - 0.05f * hs, snoutZ - 0.048f * hs, 0.03f * hs, 0.03f * hs, 0.015f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
            }
            else -> {}
        }
    }

    /** Heavy broad-shouldered bear rig shared by Polar Bear and Panda. */
    private fun buildBear(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        bs: Float,
        hs: Float,
    ) {
        val p = a.kind.primaryTile
        val acc = a.kind.accentTile
        val isPanda = a.kind == AnimalKind.PANDA
        val legH = 0.30f
        val legW = 0.18f
        val bodySx = 0.60f
        val bodySy = 0.46f
        val bodySz = 0.78f
        val bodyY = legH + bodySy * 0.44f
        val swing = if (a.isMoving) sin(a.animPhase * 0.85f) * 14f else 0f

        // Thick sturdy legs
        val ly = legH * 0.5f * bs
        batch.addTransformedBox(-0.20f * bs, ly, -0.25f * bs, legW * bs, legH * bs, legW * bs, swing * motionScale(a, LimbZone.LEFT_ARM), 0f, 0f, segTile(a, LimbZone.LEFT_ARM, acc))
        batch.addTransformedBox(0.20f * bs, ly, -0.25f * bs, legW * bs, legH * bs, legW * bs, -swing * motionScale(a, LimbZone.RIGHT_ARM), 0f, 0f, segTile(a, LimbZone.RIGHT_ARM, acc))
        batch.addTransformedBox(-0.20f * bs, ly, 0.25f * bs, legW * bs, legH * bs, legW * bs, -swing * motionScale(a, LimbZone.LEFT_LEG), 0f, 0f, segTile(a, LimbZone.LEFT_LEG, acc))
        batch.addTransformedBox(0.20f * bs, ly, 0.25f * bs, legW * bs, legH * bs, legW * bs, swing * motionScale(a, LimbZone.RIGHT_LEG), 0f, 0f, segTile(a, LimbZone.RIGHT_LEG, acc))
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_ARM, -0.20f * bs, ly, -0.25f * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_ARM, 0.20f * bs, ly, -0.25f * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_LEG, -0.20f * bs, ly, 0.25f * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_LEG, 0.20f * bs, ly, 0.25f * bs, (legW + 0.03f) * bs, 0.08f * bs, (legW + 0.03f) * bs)

        // Barrel torso + distinctive shoulder hump
        val torsoTile = segTile(a, LimbZone.TORSO, p)
        batch.addBox(0f, bodyY * bs, 0f, bodySx * bs, bodySy * bs, bodySz * bs, torsoTile, torsoTile, torsoTile)
        batch.addBox(0f, (bodyY + bodySy * 0.48f) * bs, -0.16f * bs, (bodySx * 0.88f) * bs, 0.12f * bs, 0.32f * bs, if (isPanda) segTile(a, LimbZone.TORSO, acc) else torsoTile, torsoTile, torsoTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.TORSO, 0f, (bodyY + 0.04f) * bs, 0f, (bodySx + 0.04f) * bs, 0.10f * bs, 0.18f * bs)
        // Stubby bear tail
        batch.addBox(0f, (bodyY + 0.08f) * bs, (bodySz * 0.5f + 0.04f) * bs, 0.12f * bs, 0.11f * bs, 0.10f * bs, torsoTile, torsoTile, torsoTile)

        // Broad rounded head anchored flush against shoulders
        val headSx = 0.40f
        val headSy = 0.34f
        val headSz = 0.36f
        val hy = (bodyY + 0.14f) * bs + 0.05f * hs
        val hz = -(bodySz * 0.5f) * bs - (headSz * 0.34f) * hs
        val headTile = segTile(a, LimbZone.HEAD, if (isPanda) TileId.FUR_POLAR else p)
        batch.addBox(0f, hy, hz, headSx * hs, headSy * hs, headSz * hs, headTile, headTile, headTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.HEAD, 0f, hy + headSy * 0.42f * hs, hz, (headSx * 0.6f) * hs, 0.07f * hs, 0.12f * hs)

        // Broad muzzle + dark nose
        val muzZ = hz - (headSz * 0.5f + 0.05f) * hs
        batch.addBox(0f, hy - 0.06f * hs, muzZ, 0.20f * hs, 0.14f * hs, 0.12f * hs, headTile, headTile, headTile)
        batch.addBox(0f, hy - 0.02f * hs, muzZ - 0.062f * hs, 0.09f * hs, 0.06f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)

        // Rounded ears
        val earTile = if (isPanda) TileId.SWATCH_SHADOW else headTile
        batch.addBox(-0.16f * hs, hy + 0.18f * hs, hz + 0.02f * hs, 0.11f * hs, 0.10f * hs, 0.08f * hs, earTile, earTile, earTile)
        batch.addBox(0.16f * hs, hy + 0.18f * hs, hz + 0.02f * hs, 0.11f * hs, 0.10f * hs, 0.08f * hs, earTile, earTile, earTile)

        // Eyes (Panda patches + crisp white glints)
        val eyeZ = hz - (headSz * 0.5f + 0.01f) * hs
        if (isPanda) {
            batch.addBox(-0.10f * hs, hy + 0.04f * hs, eyeZ, 0.12f * hs, 0.11f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
            batch.addBox(0.10f * hs, hy + 0.04f * hs, eyeZ, 0.12f * hs, 0.11f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
            batch.addBox(-0.09f * hs, hy + 0.05f * hs, eyeZ - 0.02f * hs, 0.035f * hs, 0.035f * hs, 0.015f * hs, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE)
            batch.addBox(0.09f * hs, hy + 0.05f * hs, eyeZ - 0.02f * hs, 0.035f * hs, 0.035f * hs, 0.015f * hs, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE, TileId.SWATCH_WHITE)
        } else {
            batch.addBox(-0.10f * hs, hy + 0.05f * hs, eyeZ, 0.055f * hs, 0.055f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
            batch.addBox(0.10f * hs, hy + 0.05f * hs, eyeZ, 0.055f * hs, 0.055f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        }
    }

    /** Compact bipedal winged bird rig shared by Chicken and Parrot. */
    private fun buildBird(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        bs: Float,
        hs: Float,
        worldTime: Float,
    ) {
        val p = a.kind.primaryTile
        val acc = a.kind.accentTile
        val isParrot = a.kind == AnimalKind.PARROT
        val legH = 0.25f
        val bodySx = if (isParrot) 0.36f else 0.42f
        val bodySy = if (isParrot) 0.42f else 0.38f
        val bodySz = if (isParrot) 0.44f else 0.50f
        val bodyY = legH + bodySy * 0.46f
        val waddle = if (a.isMoving && !a.isAirborne) sin(a.animPhase * 1.4f) * 20f else 0f

        // 2 slim legs with splayed feet at y = 0
        val ly = legH * 0.5f * bs
        val footX = 0.11f * bs
        val lLegTile = segTile(a, LimbZone.LEFT_LEG, acc)
        val rLegTile = segTile(a, LimbZone.RIGHT_LEG, acc)
        batch.addTransformedBox(-footX, ly, 0f, 0.07f * bs, legH * bs, 0.07f * bs, waddle * motionScale(a, LimbZone.LEFT_LEG), 0f, 0f, lLegTile)
        batch.addTransformedBox(footX, ly, 0f, 0.07f * bs, legH * bs, 0.07f * bs, -waddle * motionScale(a, LimbZone.RIGHT_LEG), 0f, 0f, rLegTile)
        batch.addBox(-footX, 0.02f * bs, -0.03f * bs, 0.12f * bs, 0.04f * bs, 0.16f * bs, lLegTile, lLegTile, lLegTile)
        batch.addBox(footX, 0.02f * bs, -0.03f * bs, 0.12f * bs, 0.04f * bs, 0.16f * bs, rLegTile, rLegTile, rLegTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_LEG, -footX, ly, 0f, 0.09f * bs, 0.06f * bs, 0.09f * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_LEG, footX, ly, 0f, 0.09f * bs, 0.06f * bs, 0.09f * bs)

        // Perched egg/oval torso
        val torsoTile = segTile(a, LimbZone.TORSO, p)
        batch.addBox(0f, bodyY * bs, 0f, bodySx * bs, bodySy * bs, bodySz * bs, torsoTile, torsoTile, torsoTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.TORSO, 0f, (bodyY + bodySy * 0.36f) * bs, 0f, (bodySx * 0.72f) * bs, 0.06f * bs, 0.14f * bs)

        // Hinged flapping wings (injured wings droop & flap more weakly)
        val baseFlap = when {
            a.isAirborne -> 26f + sin(worldTime * 22f + a.id) * 34f
            a.isMoving -> 6f + sin(a.animPhase * 1.8f) * 12f
            else -> 0f
        }
        val wingX = (bodySx * 0.5f + 0.045f) * bs
        val wingY = (bodyY + 0.04f) * bs
        batch.addTransformedBox(-wingX, wingY, 0.01f * bs, 0.08f * bs, 0.25f * bs, (bodySz * 0.80f) * bs, 0f, 0f, baseFlap * motionScale(a, LimbZone.LEFT_ARM), segTile(a, LimbZone.LEFT_ARM, p))
        batch.addTransformedBox(wingX, wingY, 0.01f * bs, 0.08f * bs, 0.25f * bs, (bodySz * 0.80f) * bs, 0f, 0f, -baseFlap * motionScale(a, LimbZone.RIGHT_ARM), segTile(a, LimbZone.RIGHT_ARM, p))
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_ARM, -wingX - 0.02f * bs, wingY, 0.01f * bs, 0.06f * bs, 0.10f * bs, 0.18f * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_ARM, wingX + 0.02f * bs, wingY, 0.01f * bs, 0.06f * bs, 0.10f * bs, 0.18f * bs)

        // Tail feathers
        if (isParrot) {
            batch.addTransformedBox(0f, (bodyY - 0.10f) * bs, (bodySz * 0.5f + 0.10f) * bs, 0.18f * bs, 0.07f * bs, 0.34f * bs, -28f, 0f, 0f, TileId.MAT_CRIMSON_LACQUER)
        } else {
            batch.addTransformedBox(0f, (bodyY + 0.08f) * bs, (bodySz * 0.5f + 0.05f) * bs, 0.18f * bs, 0.14f * bs, 0.14f * bs, 22f, 0f, 0f, torsoTile)
        }

        // Head perched flush atop torso front
        val headSz = 0.28f
        val hy = (bodyY + bodySy * 0.45f) * bs + 0.11f * hs
        val hz = -(bodySz * 0.34f) * bs - 0.06f * hs
        val headTile = segTile(a, LimbZone.HEAD, p)
        batch.addBox(0f, hy, hz, 0.28f * hs, 0.28f * hs, headSz * hs, headTile, headTile, headTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.HEAD, 0f, hy + 0.10f * hs, hz, 0.20f * hs, 0.05f * hs, 0.12f * hs)

        // Eyes
        val eyeZ = hz - (headSz * 0.5f + 0.01f) * hs
        batch.addBox(-0.08f * hs, hy + 0.04f * hs, eyeZ, 0.05f * hs, 0.05f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        batch.addBox(0.08f * hs, hy + 0.04f * hs, eyeZ, 0.05f * hs, 0.05f * hs, 0.03f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)

        // Golden beak
        val beakZ = hz - (headSz * 0.5f + 0.07f) * hs
        batch.addBox(0f, hy - 0.02f * hs, beakZ, 0.11f * hs, 0.09f * hs, 0.14f * hs, TileId.MAT_BURNISHED_GOLD, TileId.MAT_BURNISHED_GOLD, TileId.MAT_BURNISHED_GOLD)

        if (isParrot) {
            batch.addBox(0f, hy + 0.17f * hs, hz + 0.02f * hs, 0.08f * hs, 0.11f * hs, 0.16f * hs, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            batch.addBox(0f, hy - 0.06f * hs, beakZ - 0.05f * hs, 0.07f * hs, 0.07f * hs, 0.06f * hs, TileId.MAT_BURNISHED_GOLD, TileId.MAT_BURNISHED_GOLD, TileId.MAT_BURNISHED_GOLD)
        } else {
            batch.addBox(0f, hy + 0.17f * hs, hz - 0.01f * hs, 0.08f * hs, 0.10f * hs, 0.18f * hs, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            batch.addBox(0f, hy - 0.09f * hs, beakZ + 0.03f * hs, 0.08f * hs, 0.08f * hs, 0.07f * hs, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
        }
    }

    /** Legless streamlined aquatic swimmer rig (Dolphin) with undulating tail and flippers. */
    private fun buildSwimmer(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        bs: Float,
        hs: Float,
        worldTime: Float,
    ) {
        val p = a.kind.primaryTile
        val bodyY = 0.28f * bs
        val tailMotion = minOf(motionScale(a, LimbZone.LEFT_LEG), motionScale(a, LimbZone.RIGHT_LEG))
        val waveSpeed = (if (a.inWater) 6.5f else 9.0f) * (0.55f + 0.45f * tailMotion)
        val waveAmp = (if (a.inWater) 14f else 22f) * tailMotion
        val tailYaw = sin(worldTime * waveSpeed + a.id) * waveAmp
        val finPaddle = sin(worldTime * waveSpeed * 0.7f + a.id) * 10f

        // Streamlined main torpedo body (ZERO legs)
        val torsoTile = segTile(a, LimbZone.TORSO, p)
        batch.addBox(0f, bodyY, -0.02f * bs, 0.42f * bs, 0.36f * bs, 0.62f * bs, torsoTile, torsoTile, torsoTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.TORSO, 0f, bodyY + 0.17f * bs, -0.04f * bs, 0.34f * bs, 0.06f * bs, 0.18f * bs)
        // Tall swept dorsal fin
        batch.addTransformedBox(0f, bodyY + 0.26f * bs, 0.02f * bs, 0.08f * bs, 0.24f * bs, 0.24f * bs, -22f, 0f, 0f, torsoTile)
        // Angled pectoral flippers
        batch.addTransformedBox(-0.27f * bs, bodyY - 0.10f * bs, -0.10f * bs, 0.20f * bs, 0.06f * bs, 0.22f * bs, -10f, 20f, 24f + finPaddle * motionScale(a, LimbZone.LEFT_ARM), segTile(a, LimbZone.LEFT_ARM, p))
        batch.addTransformedBox(0.27f * bs, bodyY - 0.10f * bs, -0.10f * bs, 0.20f * bs, 0.06f * bs, 0.22f * bs, -10f, -20f, -24f - finPaddle * motionScale(a, LimbZone.RIGHT_ARM), segTile(a, LimbZone.RIGHT_ARM, p))
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_ARM, -0.28f * bs, bodyY - 0.08f * bs, -0.10f * bs, 0.12f * bs, 0.06f * bs, 0.12f * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_ARM, 0.28f * bs, bodyY - 0.08f * bs, -0.10f * bs, 0.12f * bs, 0.06f * bs, 0.12f * bs)

        // Tapered undulating tail peduncle + wide horizontal tail fluke
        val pedZ = 0.46f * bs
        batch.addTransformedBox(0f, bodyY - 0.01f * bs, pedZ, 0.24f * bs, 0.22f * bs, 0.42f * bs, 0f, tailYaw * 0.55f, 0f, segTile(a, LimbZone.LEFT_LEG, p))
        val flukeOffsetX = sin(tailYaw * 0.01745f) * 0.20f * bs
        batch.addTransformedBox(flukeOffsetX, bodyY - 0.02f * bs, 0.76f * bs, 0.54f * bs, 0.07f * bs, 0.22f * bs, 0f, tailYaw, 0f, segTile(a, LimbZone.RIGHT_LEG, p))
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_LEG, 0f, bodyY + 0.09f * bs, pedZ, 0.20f * bs, 0.06f * bs, 0.16f * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_LEG, flukeOffsetX, bodyY + 0.03f * bs, 0.76f * bs, 0.28f * bs, 0.06f * bs, 0.12f * bs)

        // Rounded melon head + elongated rostrum/snout anchored flush to torso front
        val headSz = 0.30f
        val hy = bodyY + 0.02f * hs
        val hz = -0.31f * bs - (headSz * 0.34f) * hs
        val headTile = segTile(a, LimbZone.HEAD, p)
        batch.addBox(0f, hy, hz, 0.34f * hs, 0.30f * hs, headSz * hs, headTile, headTile, headTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.HEAD, 0f, hy + 0.14f * hs, hz, 0.22f * hs, 0.05f * hs, 0.12f * hs)
        // Elongated dolphin snout
        batch.addBox(0f, hy - 0.06f * hs, hz - (headSz * 0.5f + 0.11f) * hs, 0.13f * hs, 0.09f * hs, 0.24f * hs, headTile, headTile, headTile)
        // Side eyes
        batch.addBox(-0.175f * hs, hy + 0.03f * hs, hz - 0.04f * hs, 0.03f * hs, 0.055f * hs, 0.055f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        batch.addBox(0.175f * hs, hy + 0.03f * hs, hz - 0.04f * hs, 0.03f * hs, 0.055f * hs, 0.055f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
    }

    /** Low crouched amphibian hopper rig (Frog) with breathing pulse and extending hind legs. */
    private fun buildAmphibian(
        batch: DynamicVoxelBatch,
        a: PassiveAnimalEntityState,
        bs: Float,
        hs: Float,
        worldTime: Float,
    ) {
        val p = a.kind.primaryTile
        val acc = a.kind.accentTile
        val breath = if (!a.isMoving && !a.isAirborne) sin(worldTime * 3.0f + a.id) * 0.018f * bs else 0f
        val legKick = if (a.isAirborne) 42f else if (a.isMoving) sin(a.animPhase * 1.5f) * 14f else 0f

        // Low wide crouched body with subtle breathing throat swell
        val bodyY = 0.20f * bs + breath * 0.5f
        val torsoTile = segTile(a, LimbZone.TORSO, p)
        batch.addBox(0f, bodyY, 0.04f * bs, 0.56f * bs, 0.26f * bs + breath, 0.50f * bs, torsoTile, torsoTile, torsoTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.TORSO, 0f, bodyY + 0.12f * bs, 0.04f * bs, 0.36f * bs, 0.05f * bs, 0.16f * bs)

        // Short splayed front legs anchored at y = 0
        val flTile = segTile(a, LimbZone.LEFT_ARM, p)
        val frTile = segTile(a, LimbZone.RIGHT_ARM, p)
        batch.addBox(-0.28f * bs, 0.09f * bs, -0.14f * bs, 0.10f * bs, 0.18f * bs, 0.10f * bs, flTile, flTile, acc)
        batch.addBox(0.28f * bs, 0.09f * bs, -0.14f * bs, 0.10f * bs, 0.18f * bs, 0.10f * bs, frTile, frTile, acc)
        batch.addBox(-0.30f * bs, 0.02f * bs, -0.18f * bs, 0.15f * bs, 0.04f * bs, 0.16f * bs, acc, acc, acc)
        batch.addBox(0.30f * bs, 0.02f * bs, -0.18f * bs, 0.15f * bs, 0.04f * bs, 0.16f * bs, acc, acc, acc)
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_ARM, -0.28f * bs, 0.10f * bs, -0.14f * bs, 0.12f * bs, 0.05f * bs, 0.12f * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_ARM, 0.28f * bs, 0.10f * bs, -0.14f * bs, 0.12f * bs, 0.05f * bs, 0.12f * bs)

        // Thick folded hind legs that kick straight back during hops
        val kickZ = if (a.isAirborne) 0.10f * bs else 0f
        batch.addTransformedBox(-0.32f * bs, 0.14f * bs, 0.18f * bs + kickZ, 0.14f * bs, 0.18f * bs, 0.28f * bs, -legKick * motionScale(a, LimbZone.LEFT_LEG), -12f, 0f, segTile(a, LimbZone.LEFT_LEG, p))
        batch.addTransformedBox(0.32f * bs, 0.14f * bs, 0.18f * bs + kickZ, 0.14f * bs, 0.18f * bs, 0.28f * bs, -legKick * motionScale(a, LimbZone.RIGHT_LEG), 12f, 0f, segTile(a, LimbZone.RIGHT_LEG, p))
        batch.addBox(-0.36f * bs, 0.025f * bs, 0.20f * bs + kickZ * 1.4f, 0.18f * bs, 0.05f * bs, 0.20f * bs, acc, acc, acc)
        batch.addBox(0.36f * bs, 0.025f * bs, 0.20f * bs + kickZ * 1.4f, 0.18f * bs, 0.05f * bs, 0.20f * bs, acc, acc, acc)
        addInjuryStripIfNeeded(batch, a, LimbZone.LEFT_LEG, -0.32f * bs, 0.18f * bs, 0.18f * bs + kickZ, 0.16f * bs, 0.06f * bs, 0.16f * bs)
        addInjuryStripIfNeeded(batch, a, LimbZone.RIGHT_LEG, 0.32f * bs, 0.18f * bs, 0.18f * bs + kickZ, 0.16f * bs, 0.06f * bs, 0.16f * bs)

        // Wide flat head seated low & forward on torso
        val headSz = 0.26f
        val hy = 0.24f * bs + 0.06f * hs
        val hz = -0.20f * bs - (headSz * 0.24f) * hs
        val headTile = segTile(a, LimbZone.HEAD, p)
        batch.addBox(0f, hy, hz, 0.48f * hs, 0.22f * hs, headSz * hs, headTile, headTile, headTile)
        addInjuryStripIfNeeded(batch, a, LimbZone.HEAD, 0f, hy + 0.10f * hs, hz, 0.30f * hs, 0.05f * hs, 0.12f * hs)
        // Broad mouth seam
        batch.addBox(0f, hy - 0.05f * hs, hz - (headSz * 0.5f + 0.01f) * hs, 0.38f * hs, 0.03f * hs, 0.025f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)

        // Prominent raised golden-rimmed frog eyes
        val ey = hy + 0.15f * hs
        val ez = hz - 0.04f * hs
        batch.addBox(-0.14f * hs, ey, ez, 0.14f * hs, 0.12f * hs, 0.13f * hs, acc, headTile, headTile)
        batch.addBox(0.14f * hs, ey, ez, 0.14f * hs, 0.12f * hs, 0.13f * hs, acc, headTile, headTile)
        batch.addBox(-0.14f * hs, ey + 0.01f * hs, ez - 0.068f * hs, 0.065f * hs, 0.065f * hs, 0.02f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
        batch.addBox(0.14f * hs, ey + 0.01f * hs, ez - 0.068f * hs, 0.065f * hs, 0.065f * hs, 0.02f * hs, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW, TileId.SWATCH_SHADOW)
    }
}
