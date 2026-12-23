package com.example.game.core

import com.example.game.sim.PassiveAnimalEntityState
import com.example.game.sim.Projectile
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic flat single-block test world for exercising Superhot-style time freeze mechanics
 * alongside varied passive mob states (walking, turning, idling, and mid-air hopping/fluttering).
 */
object TimeFreezeDebugWorldGenerator {
    const val HALF_EXTENT = 48
    const val SURFACE_Y = 0
    const val FLOOR_MIN_Y = -2
    val PLAIN_BLOCK: Byte = BlockId.GRASS

    fun generate(world: WorldGrid): List<PassiveAnimalEntityState> {
        world.resize(
            newChunksX = WorldGrid.CHUNKS_X,
            newChunksY = WorldGrid.CHUNKS_Y,
            newChunksZ = WorldGrid.CHUNKS_Z,
            newSeaLevel = WorldGrid.NO_SEA_LEVEL,
            traditional = false,
        )
        world.clear()
        world.worldSeed = 0L
        world.altarX = WorldGrid.ALTAR_X
        world.altarY = WorldGrid.ALTAR_Y
        world.altarZ = WorldGrid.ALTAR_Z
        world.portalX = WorldGrid.PORTAL_X
        world.portalY = WorldGrid.PORTAL_Y
        world.portalZ = WorldGrid.PORTAL_Z
        world.spawnX = 0.5f
        world.spawnY = (SURFACE_Y + 1).toFloat()
        world.spawnZ = 0.5f

        for (wy in FLOOR_MIN_Y..SURFACE_Y) {
            for (wz in -HALF_EXTENT until HALF_EXTENT) {
                for (wx in -HALF_EXTENT until HALF_EXTENT) {
                    world.setBlock(wx, wy, wz, PLAIN_BLOCK)
                }
            }
        }

        world.furnacesLit = false
        VoxelLightEngine.recomputeAll(world, furnaceLit = false)
        world.markAllDirty()

        return buildShowcaseMobs()
    }

    private data class MobBlueprint(
        val kind: AnimalKind,
        val x: Float,
        val y: Float,
        val z: Float,
        val headingDeg: Float,
        val turnDeltaDeg: Float,
        val moving: Boolean,
        val vy: Float = 0f,
        val airborne: Boolean = false,
        val animPhase: Float = 0f,
        val walkTimer: Float = 2.0f,
        val hopCooldown: Float = 0.9f,
    )

    private fun buildShowcaseMobs(): List<PassiveAnimalEntityState> {
        val blueprints = listOf(
            // Forward row: immediately visible from spawn (player faces -Z)
            MobBlueprint(AnimalKind.FROG, -2.5f, 1.55f, -5.0f, 35f, 45f, moving = true, vy = 3.1f, airborne = true, animPhase = 1.1f, hopCooldown = 1.1f),
            MobBlueprint(AnimalKind.FROG, 0.5f, 1.88f, -6.2f, -15f, -30f, moving = true, vy = -0.6f, airborne = true, animPhase = 2.3f, hopCooldown = 1.2f),
            MobBlueprint(AnimalKind.FROG, 3.2f, 1.0f, -5.2f, 120f, -60f, moving = true, vy = 0f, airborne = false, animPhase = 0.4f, hopCooldown = 0.15f),
            // Mid-range walking & turning ring
            MobBlueprint(AnimalKind.COW, -4.5f, 1.0f, -7.8f, 90f, 0f, moving = true, animPhase = 0.9f, walkTimer = 3.2f),
            MobBlueprint(AnimalKind.SHEEP, 4.8f, 1.0f, -8.2f, -110f, 75f, moving = true, animPhase = 2.0f, walkTimer = 2.4f),
            MobBlueprint(AnimalKind.PIG, -1.2f, 1.0f, -9.8f, 20f, -90f, moving = true, animPhase = 1.6f, walkTimer = 2.8f),
            MobBlueprint(AnimalKind.CHICKEN, 2.0f, 1.0f, -8.6f, -45f, 55f, moving = true, animPhase = 3.1f, walkTimer = 1.9f),
            MobBlueprint(AnimalKind.PARROT, -0.4f, 2.15f, -4.6f, 65f, 40f, moving = true, vy = -0.4f, airborne = true, animPhase = 0.8f, walkTimer = 2.6f),
            // Slow-turning large bears + peripheral grazers
            MobBlueprint(AnimalKind.POLAR_BEAR, -7.5f, 1.0f, -4.5f, 40f, 120f, moving = true, animPhase = 1.4f, walkTimer = 3.8f),
            MobBlueprint(AnimalKind.PANDA, 7.2f, 1.0f, -4.0f, -60f, -110f, moving = false, animPhase = 0.0f, walkTimer = 1.1f),
            MobBlueprint(AnimalKind.COW, 6.5f, 1.0f, 2.5f, -150f, 45f, moving = true, animPhase = 2.7f, walkTimer = 3.0f),
            MobBlueprint(AnimalKind.SHEEP, -6.5f, 1.0f, 3.0f, 165f, -50f, moving = true, animPhase = 0.5f, walkTimer = 2.5f),
            MobBlueprint(AnimalKind.PIG, 1.5f, 1.0f, 6.2f, 0f, 130f, moving = false, animPhase = 0.0f, walkTimer = 0.8f),
            MobBlueprint(AnimalKind.CHICKEN, -2.8f, 1.0f, 5.5f, 135f, -70f, moving = true, animPhase = 4.2f, walkTimer = 2.1f),
        )

        return blueprints.mapIndexed { idx, bp ->
            val rad = bp.headingDeg * (PI.toFloat() / 180f)
            val dx = if (bp.moving) sin(rad) else 0f
            val dz = if (bp.moving) -cos(rad) else 0f
            val targetYaw = if (bp.moving) {
                (((atan2(dx.toDouble(), (-dz).toDouble()) * 180.0 / PI).toFloat() + bp.turnDeltaDeg) % 360f + 360f) % 360f
            } else {
                (((bp.headingDeg + bp.turnDeltaDeg) % 360f) + 360f) % 360f
            }
            PassiveAnimalEntityState(
                id = idx + 1,
                kind = bp.kind,
                x = bp.x,
                y = bp.y,
                z = bp.z,
                yaw = ((bp.headingDeg % 360f) + 360f) % 360f,
                hp = 8f,
                fedTimer = 0f,
                produceTimer = 45f,
                sizeScale = 1.0f,
                vy = bp.vy,
                walkDirX = dx,
                walkDirZ = dz,
                walkTimer = bp.walkTimer,
                animPhase = bp.animPhase,
                hopCooldown = bp.hopCooldown,
                isMoving = bp.moving,
                isAirborne = bp.airborne,
                targetYaw = targetYaw,
                turnCooldown = 0.25f,
            )
        }
    }

    /** Pre-spawns crossing mid-arc arrows and lobbed snowballs with seeded curved trails inside the spawn sightline. */
    fun buildShowcaseProjectiles(): List<Projectile> {
        val list = listOf(
            // Foreground left-to-right arrow arcing across the plain
            Projectile(
                x = -2.2f, y = 2.55f, z = -4.2f,
                vx = 14f, vy = 1.2f, vz = -1.4f,
                damage = 7.0f, life = 3.0f,
                tileId = TileId.SWATCH_WOOD,
                fromPlayer = true, gravity = 12f, isSnowball = false,
            ),
            // Mid-range right-to-left lower arrow crossing behind it
            Projectile(
                x = 2.6f, y = 2.05f, z = -5.6f,
                vx = -15f, vy = 2.3f, vz = 1.1f,
                damage = 7.0f, life = 3.0f,
                tileId = TileId.SWATCH_WOOD,
                fromPlayer = true, gravity = 12f, isSnowball = false,
            ),
            // High distant arrow soaring over the showcase mobs
            Projectile(
                x = -0.8f, y = 3.25f, z = -8.6f,
                vx = 12f, vy = 3.0f, vz = 0.4f,
                damage = 7.0f, life = 3.2f,
                tileId = TileId.SWATCH_WOOD,
                fromPlayer = true, gravity = 12f, isSnowball = false,
            ),
            // Foreground lobbed snowball rising left-center
            Projectile(
                x = -1.1f, y = 2.15f, z = -3.8f,
                vx = 6.2f, vy = 2.8f, vz = -2.0f,
                damage = 1.5f, life = 2.8f,
                tileId = TileId.SNOW,
                fromPlayer = true, gravity = 14f, isSnowball = true,
            ),
            // Mid-range snowball descending right-center
            Projectile(
                x = 1.85f, y = 2.40f, z = -4.9f,
                vx = -5.6f, vy = -1.3f, vz = -1.4f,
                damage = 1.5f, life = 2.6f,
                tileId = TileId.SNOW,
                fromPlayer = true, gravity = 14f, isSnowball = true,
            ),
        )
        for (p in list) {
            p.seedBallisticTrail(steps = Projectile.TRAIL_MAX_POINTS, stepDt = Projectile.TRAIL_SAMPLE_INTERVAL, minY = 0.12f)
        }
        return list
    }
}
