package com.example.game.core

import com.example.game.sim.PassiveAnimalEntityState
import com.example.game.sim.Projectile
import com.example.game.sim.ProjectileKind
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Deterministic CDDA urban survival world replacing the old flat Time Freeze debug plain.
 * Preserves Superhot-style time freeze mechanics, showcase mobs, and frozen mid-arc projectiles
 * inside a structured street grid surrounded by Residential, Industrial, Commercial, Social,
 * and Derelict districts.
 */
object TimeFreezeDebugWorldGenerator {
    const val HALF_EXTENT = 56
    const val SURFACE_Y = 0
    const val FLOOR_MIN_Y = -2
    const val DEFAULT_SEED = 40491L
    val PLAIN_BLOCK: Byte = BlockId.ASPHALT

    fun generate(
        world: WorldGrid,
        worldSeed: Long = DEFAULT_SEED,
        generatedChunks: MutableSet<Long>? = null,
        initialRadiusChunks: Int = 4,
    ): List<PassiveAnimalEntityState> {
        world.enableStreaming(
            newChunksY = WorldGrid.CDDA_CHUNKS_Y,
            newSeaLevel = WorldGrid.NO_SEA_LEVEL,
            newMinY = WorldGrid.CDDA_MIN_Y,
        )
        world.worldSeed = worldSeed
        world.altarX = WorldGrid.ALTAR_X
        world.altarY = WorldGrid.ALTAR_Y
        world.altarZ = WorldGrid.ALTAR_Z
        world.portalX = WorldGrid.PORTAL_X
        world.portalY = WorldGrid.PORTAL_Y
        world.portalZ = WorldGrid.PORTAL_Z
        val spawn = CddaDistrictGenerator.pickSpawnPoint(worldSeed)
        world.spawnX = spawn.x
        world.spawnY = spawn.y
        world.spawnZ = spawn.z

        val chunkSet = generatedChunks ?: HashSet()
        chunkSet.clear()
        CddaDistrictGenerator.ensureChunksAroundPlayer(
            world = world,
            playerX = world.spawnX,
            playerZ = world.spawnZ,
            worldSeed = worldSeed,
            generatedChunks = chunkSet,
            radiusChunks = initialRadiusChunks.coerceIn(2, 10),
        )

        // Ensure clear standing headroom around the randomized spawn tile without touching ground strata
        val spX = kotlin.math.floor(world.spawnX).toInt()
        val spY = kotlin.math.floor(world.spawnY).toInt()
        val spZ = kotlin.math.floor(world.spawnZ).toInt()
        for (dz in -2..2) {
            for (dx in -2..2) {
                for (dy in 0..2) {
                    val wy = spY + dy
                    if (wy in world.minY..world.maxY && world.getBlock(spX + dx, wy, spZ + dz) != BlockId.AIR) {
                        world.setBlock(spX + dx, wy, spZ + dz, BlockId.AIR)
                    }
                }
            }
        }

        world.furnacesLit = false
        world.markAllDirty()

        return buildShowcaseMobs(worldSeed, world.spawnX, world.spawnY, world.spawnZ)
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

    private fun buildShowcaseMobs(
        worldSeed: Long,
        originX: Float,
        originY: Float,
        originZ: Float,
    ): List<PassiveAnimalEntityState> {
        val baseGroundY = originY - 1f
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
            val mx = originX + (bp.x - 0.5f)
            val mz = originZ + (bp.z - 0.5f)
            val localGroundY = CddaDistrictGenerator.surfaceYAt(
                worldSeed,
                kotlin.math.floor(mx).toInt(),
                kotlin.math.floor(mz).toInt(),
            ).coerceAtLeast(0)
            val my = if (bp.airborne) {
                maxOf(localGroundY + 1f, baseGroundY + bp.y)
            } else {
                localGroundY + 1f
            }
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
                x = mx,
                y = my,
                z = mz,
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

    /** Pre-spawns crossing bullet tracers, a fanned 5-pellet buckshot spread, and a mid-air frag grenade relative to spawn. */
    fun buildShowcaseProjectiles(
        originX: Float = 0.5f,
        originY: Float = 1.0f,
        originZ: Float = 0.5f,
    ): List<Projectile> {
        val oxOff = originX - 0.5f
        val oyOff = originY - 1.0f
        val ozOff = originZ - 0.5f
        val list = ArrayList<Projectile>(8)
        // 1. Foreground high-speed brass bullet tracer crossing left-to-right
        val b1 = Projectile(
            x = -1.9f + oxOff, y = 2.52f + oyOff, z = -4.0f + ozOff,
            vx = 34f, vy = 0.6f, vz = -2.2f,
            damage = 7.5f, life = 2.4f,
            tileId = TileId.MAT_BRASS,
            fromPlayer = true, gravity = 2.5f,
            kind = ProjectileKind.BULLET,
        )
        b1.seedBallisticTrail(steps = 12, stepDt = 0.008f, minY = 0.12f + oyOff)
        list.add(b1)

        // 2. Mid-range rifle tracer streaking right-to-left
        val b2 = Projectile(
            x = 2.5f + oxOff, y = 2.18f + oyOff, z = -5.5f + ozOff,
            vx = -42f, vy = 1.1f, vz = 1.4f,
            damage = 14.0f, life = 2.6f,
            tileId = TileId.MAT_BRASS,
            fromPlayer = true, gravity = 1.5f,
            kind = ProjectileKind.BULLET,
        )
        b2.seedBallisticTrail(steps = 12, stepDt = 0.007f, minY = 0.12f + oyOff)
        list.add(b2)

        // 3. Fanned 5-pellet buckshot spread frozen mid-flight
        val spreadOffsets = listOf(
            Triple(0f, 0f, 0f),
            Triple(0.18f, 0.10f, -0.08f),
            Triple(-0.18f, 0.10f, 0.08f),
            Triple(0.12f, -0.14f, 0.06f),
            Triple(-0.12f, -0.14f, -0.06f),
        )
        for ((ox, oy, oz) in spreadOffsets) {
            val pellet = Projectile(
                x = 0.2f + ox + oxOff, y = 2.95f + oy + oyOff, z = -7.2f + oz + ozOff,
                vx = 24f + ox * 14f, vy = 1.0f + oy * 10f, vz = -4.5f + oz * 8f,
                damage = 3.5f, life = 2.0f,
                tileId = TileId.MAT_WORN_STEEL,
                fromPlayer = true, gravity = 4.0f,
                kind = ProjectileKind.PELLET,
            )
            pellet.seedBallisticTrail(steps = 10, stepDt = 0.009f, minY = 0.12f + oyOff)
            list.add(pellet)
        }

        // 4. Lobbed Frag Grenade arcing across foreground right-to-left mid-fuse
        val grenade = Projectile(
            x = 1.4f + oxOff, y = 2.38f + oyOff, z = -4.6f + ozOff,
            vx = -6.8f, vy = 2.6f, vz = -1.6f,
            damage = 16.0f, life = 3.2f,
            tileId = TileId.MAT_OLIVE_DRAB,
            fromPlayer = true, gravity = 14f,
            kind = ProjectileKind.GRENADE,
            fuseTimer = 0.9f,
            bouncesLeft = 2,
        )
        grenade.seedBallisticTrail(steps = Projectile.TRAIL_MAX_POINTS, stepDt = Projectile.TRAIL_SAMPLE_INTERVAL, minY = 0.12f + oyOff)
        list.add(grenade)

        return list
    }
}
