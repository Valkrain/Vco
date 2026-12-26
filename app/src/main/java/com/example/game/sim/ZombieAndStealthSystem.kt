package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.CombatSkillResolver
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.NoiseEvent
import com.example.game.core.ProficiencyId
import com.example.game.core.ScentCell
import com.example.game.core.SkillId
import com.example.game.core.StealthAlertLevel
import com.example.game.core.StealthHudState
import com.example.game.core.TileId
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieEvolutionTable
import com.example.game.core.ZombieVariant
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Owns Cataclysm hostile zombie population, day-based evolution spawning,
 * unified sensory stealth (sight + dynamic noise + wind-drifted scent trails),
 * downed corpse revival, and corpse pulping.
 */
internal class ZombieAndStealthSystem(private val sim: GameSimulation) {
    companion object {
        const val MAX_ACTIVE_ZOMBIES = 12
        const val MAX_CORPSES = 36
        const val MAX_SCENT_CELLS = 28
        const val MAX_NOISE_EVENTS = 16
        const val ZOMBIE_HALF_WIDTH = 0.32f
        const val ZOMBIE_HEIGHT = 1.78f
        const val SLEEP_DANGER_RADIUS = 18f
    }

    val zombies = mutableListOf<ZombieEntityState>()
    val corpses = mutableListOf<ZombieCorpseState>()
    val noiseEvents = mutableListOf<NoiseEvent>()
    val scentCells = mutableListOf<ScentCell>()

    internal var nextEntityId = 1
    var windAngleRad: Float = 0.45f
    var lastNoiseDb: Float = 0f
    private var scentDepositAccum: Float = 0f
    private var footstepNoiseAccum: Float = 0f
    private var spawnAccum: Float = 0f
    private var stealthXpAccum: Float = 0f
    private val zombieTrapCooldowns = HashMap<Int, Float>()

    fun clearAll() {
        zombies.clear()
        corpses.clear()
        noiseEvents.clear()
        scentCells.clear()
        zombieTrapCooldowns.clear()
        nextEntityId = 1
        lastNoiseDb = 0f
        scentDepositAccum = 0f
        footstepNoiseAccum = 0f
        spawnAccum = 0f
        stealthXpAccum = 0f
    }

    fun currentEvolutionDay(): Int =
        ZombieEvolutionTable.survivalDayFromClock(sim.worldElapsedSeconds)

    /** Emits a dynamic noise pulse at ([x],[y],[z]) with radius proportional to [decibels]. */
    fun emitNoise(x: Float, y: Float, z: Float, decibels: Float) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || decibels <= 5f) return
        if (noiseEvents.size >= MAX_NOISE_EVENTS) {
            noiseEvents.removeAt(0)
        }
        noiseEvents.add(NoiseEvent(x, y, z, decibels, ttl = 2.6f))
        if (decibels > lastNoiseDb) lastNoiseDb = decibels
        // Immediately wake/alert zombies within effective hearing radius so gunfire/explosions feel snappy
        for (zEntity in zombies) {
            val dx = x - zEntity.x
            val dz = z - zEntity.z
            val dist = sqrt(dx * dx + dz * dz)
            val hearRadius = (decibels * 0.42f) * zEntity.variant.hearSensitivity
            if (dist <= hearRadius) {
                if (zEntity.aiState != ZombieAiState.CHASING) {
                    zEntity.aiState = ZombieAiState.INVESTIGATING
                    zEntity.targetX = x
                    zEntity.targetY = y
                    zEntity.targetZ = z
                    zEntity.investigateTimer = 10f
                }
            }
        }
    }

    /** Computes current visual detection radius (meters) accounting for daylight, underground darkness, flashlight/glowstick, crouching, and cover. */
    fun computePlayerVisibilityRadius(): Float {
        val isNight = sim.dayTime > 0.60f || sim.dayTime < 0.08f
        val isDuskOrDawn = !isNight && (sim.dayTime > 0.48f || sim.dayTime < 0.14f)
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY + 1.0f).toInt()
        val pz = floor(sim.playerZ).toInt()
        val localSky = com.example.game.core.VoxelLightEngine.sampleSkyLight(sim.world, px, py, pz)
        val localBlk = com.example.game.core.VoxelLightEngine.sampleBlockLight(sim.world, px, py, pz)
        val holdingGlowstick = sim.slots.getOrNull(sim.selectedHotbarIndex)?.itemId == ItemId.GLOWSTICK
        val inDarkSubsurface = sim.playerY < -0.5f && localSky < 0.20f

        var base = if (inDarkSubsurface) {
            when {
                sim.flashlightOn -> 18.0f
                holdingGlowstick -> 11.5f
                localBlk >= 0.45f -> 14.0f
                localBlk >= 0.18f -> 9.0f
                else -> 4.5f
            }
        } else {
            when {
                isNight && sim.flashlightOn -> 18.5f
                isNight && holdingGlowstick -> 11.0f
                isNight -> 6.5f
                isDuskOrDawn && sim.flashlightOn -> 17.0f
                isDuskOrDawn -> 11.5f
                else -> 16.0f
            }
        }
        if (sim.input.isSneaking) base *= 0.60f
        if (sim.input.isSprinting) base *= 1.18f
        if (isPlayerInCover()) base *= 0.72f
        return base.coerceIn(3.5f, 22f)
    }

    private fun isPlayerInCover(): Boolean {
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY + 0.2f).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dz in -1..1) for (dx in -1..1) {
            val b = sim.world.getBlock(px + dx, py, pz + dz)
            if (BlockId.isForageBush(b) || b == BlockId.RUBBLE_PILE || b == BlockId.SWAMP_REEDS) {
                return true
            }
        }
        return false
    }

    /** Fast stepped voxel occlusion check between eye-level world points. */
    fun hasLineOfSight(x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float): Boolean {
        val dx = x2 - x1
        val dy = y2 - y1
        val dz = z2 - z1
        val dist = sqrt(dx * dx + dy * dy + dz * dz)
        if (dist <= 0.6f) return true
        val steps = (dist * 2.2f).roundToInt().coerceIn(2, 48)
        for (i in 1 until steps) {
            val t = i.toFloat() / steps.toFloat()
            val sx = floor(x1 + dx * t).toInt()
            val sy = floor(y1 + dy * t).toInt()
            val sz = floor(z1 + dz * t).toInt()
            if (!sim.world.inBounds(sx, sy, sz)) continue
            val b = sim.world.getBlock(sx, sy, sz)
            if (BlockRegistry.isOpaque(b)) return false
        }
        return true
    }

    /** Populates initial wandering zombies in a safe ring (16..34 blocks away) on new CDDA world start. */
    fun seedInitialZombiesAroundPlayer(count: Int = 5) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val day = currentEvolutionDay()
        var attempts = 0
        while (zombies.size < count && attempts < count * 12) {
            attempts++
            trySpawnZombieNearPlayer(day, minRadius = 16f, maxRadius = 32f)
        }
    }

    fun trySpawnZombieNearPlayer(
        day: Int = currentEvolutionDay(),
        minRadius: Float = 18f,
        maxRadius: Float = 36f,
        forcedVariant: ZombieVariant? = null,
    ): ZombieEntityState? {
        if (zombies.size >= MAX_ACTIVE_ZOMBIES) return null
        val angle = sim.rng.nextFloat() * (2f * PI.toFloat())
        val dist = minRadius + sim.rng.nextFloat() * (maxRadius - minRadius)
        val wx = floor(sim.playerX + cos(angle) * dist).toInt()
        val wz = floor(sim.playerZ + sin(angle) * dist).toInt()
        if (!sim.world.inBounds(wx, 2, wz)) return null
        val groundY = findSurfaceSpawnY(wx, wz) ?: return null
        val variant = forcedVariant ?: if (groundY < -1) {
            pickSubsurfaceVariant(wx, wz, groundY, day)
        } else {
            ZombieEvolutionTable.pickVariantForDay(day, sim.rng)
        }
        val zEntity = ZombieEntityState(
            id = nextEntityId++,
            variant = variant,
            x = wx + 0.5f,
            y = groundY.toFloat(),
            z = wz + 0.5f,
            yaw = sim.rng.nextFloat() * 360f,
            hp = variant.maxHp,
        )
        zombies.add(zEntity)
        return zEntity
    }

    private fun pickSubsurfaceVariant(wx: Int, wz: Int, groundY: Int, day: Int): ZombieVariant {
        val om = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, wx, wz)
        val r = sim.rng.nextInt(100)
        return when {
            om.special == com.example.game.core.OvermapSpecialKind.MILITARY_BUNKER -> when {
                r < 45 -> ZombieVariant.BRUTE
                r < 75 -> ZombieVariant.RUNNER
                else -> ZombieVariant.GRABBER
            }
            om.special == com.example.game.core.OvermapSpecialKind.SCIENCE_LAB || groundY <= -20 -> when {
                r < 35 -> ZombieVariant.BRUTE
                r < 72 -> ZombieVariant.GRABBER
                else -> ZombieVariant.RUNNER
            }
            groundY in -18..-2 -> when {
                r < 35 -> ZombieVariant.GRABBER
                r < 70 -> ZombieVariant.RUNNER
                else -> ZombieVariant.SHAMBLER
            }
            else -> ZombieEvolutionTable.pickVariantForDay(day, sim.rng)
        }
    }

    private fun findSurfaceSpawnY(wx: Int, wz: Int): Int? {
        val top = (sim.world.maxY - 2).coerceAtMost(floor(sim.playerY).toInt() + 12)
        val bottom = (sim.world.minY + 1).coerceAtLeast(floor(sim.playerY).toInt() - 10)
        for (y in top downTo bottom) {
            val below = sim.world.getBlock(wx, y - 1, wz)
            val feet = sim.world.getBlock(wx, y, wz)
            val head = sim.world.getBlock(wx, y + 1, wz)
            if (BlockRegistry.isSolid(below) &&
                below != BlockId.WATER &&
                below != BlockId.LAVA &&
                !BlockRegistry.isSolid(feet) &&
                feet != BlockId.WATER &&
                !BlockRegistry.isSolid(head)
            ) {
                return y
            }
        }
        return null
    }

    /** Main per-tick sensory, zombie AI, and corpse revival update in CDDA mode. */
    fun update(dt: Float) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || dt <= 0f) return

        // Rotate world wind very gently and decay/drift scent cells downwind
        windAngleRad = (windAngleRad + dt * 0.012f) % (2f * PI.toFloat())
        val windX = cos(windAngleRad) * 0.35f
        val windZ = sin(windAngleRad) * 0.35f

        val scentIt = scentCells.iterator()
        while (scentIt.hasNext()) {
            val sc = scentIt.next()
            sc.x += windX * dt
            sc.z += windZ * dt
            sc.strength -= dt * 3.4f
            if (sc.strength <= 1f) scentIt.remove()
        }

        scentDepositAccum += dt
        if (scentDepositAccum >= 1.25f) {
            scentDepositAccum = 0f
            val baseScent = 55f + (if (sim.cddaSurvival.hasActiveBleeding) 35f else 0f) + (if (sim.input.isSprinting) 15f else 0f)
            if (scentCells.size >= MAX_SCENT_CELLS) scentCells.removeAt(0)
            scentCells.add(ScentCell(sim.playerX, sim.playerZ, baseScent.coerceAtMost(100f)))
        }

        // Decay noise events & HUD noise indicator
        lastNoiseDb = (lastNoiseDb - dt * 28f).coerceAtLeast(0f)
        val noiseIt = noiseEvents.iterator()
        while (noiseIt.hasNext()) {
            val ne = noiseIt.next()
            ne.ttl -= dt
            if (ne.ttl <= 0f) noiseIt.remove()
        }

        // Emit movement footstep noise based on gait
        val horizSpeed = sqrt(sim.velX * sim.velX + sim.velZ * sim.velZ)
        if (sim.onGround && horizSpeed > 0.35f) {
            footstepNoiseAccum += dt
            val interval = when {
                sim.input.isSprinting -> 0.34f
                sim.input.isRunning -> 0.45f
                sim.input.isSneaking -> 0.90f
                else -> 0.62f
            }
            if (footstepNoiseAccum >= interval) {
                footstepNoiseAccum = 0f
                val db = when {
                    sim.input.isSprinting -> 36f
                    sim.input.isRunning -> 24f
                    sim.input.isSneaking -> 7f
                    else -> 15f
                }
                emitNoise(sim.playerX, sim.playerY, sim.playerZ, db)
            }
        }

        // Periodic ambient spawning scaled by day evolution
        spawnAccum += dt
        if (spawnAccum >= 12f) {
            spawnAccum = 0f
            if (zombies.size < 8) {
                trySpawnZombieNearPlayer(currentEvolutionDay())
            }
        }

        val visRadius = computePlayerVisibilityRadius()
        val playerEyeY = sim.playerY + if (sim.input.isSneaking) GameSimulation.CROUCH_EYE_OFFSET else GameSimulation.STAND_EYE_OFFSET

        // Update active zombies
        val activeSnapshot = zombies.toList()
        var nearbyUnspottedForStealthXp = false
        for (z in activeSnapshot) {
            if (z !in zombies) continue
            if (z.hitFlash > 0f) z.hitFlash = (z.hitFlash - dt * 3.5f).coerceAtLeast(0f)
            if (z.swingAnim > 0f) z.swingAnim = (z.swingAnim - dt * 3.2f).coerceAtLeast(0f)
            if (z.attackCooldown > 0f) z.attackCooldown = (z.attackCooldown - dt).coerceAtLeast(0f)
            val prevTrapCd = zombieTrapCooldowns[z.id] ?: 0f
            if (prevTrapCd > 0f) {
                val nextTrapCd = prevTrapCd - dt
                if (nextTrapCd <= 0f) zombieTrapCooldowns.remove(z.id) else zombieTrapCooldowns[z.id] = nextTrapCd
            }

            val dxP = sim.playerX - z.x
            val dyP = sim.playerY - z.y
            val dzP = sim.playerZ - z.z
            val distHoriz = sqrt(dxP * dxP + dzP * dzP)

            // Despawn very far idle zombies to keep simulation centered on active neighborhood
            if (distHoriz > 62f && z.aiState == ZombieAiState.IDLE) {
                zombies.remove(z)
                zombieTrapCooldowns.remove(z.id)
                continue
            }

            // Staggered sensory perception check
            z.senseCooldown -= dt
            if (z.senseCooldown <= 0f) {
                z.senseCooldown = 0.28f
                evaluateZombieSenses(z, dxP, dyP, dzP, distHoriz, visRadius, playerEyeY)
            }

            if (sim.input.isSneaking && distHoriz in 4f..14f && z.aiState != ZombieAiState.CHASING) {
                nearbyUnspottedForStealthXp = true
            }

            updateZombieMovementAndAttack(z, dt, dxP, dyP, dzP, distHoriz)
        }

        if (nearbyUnspottedForStealthXp) {
            stealthXpAccum += dt
            if (stealthXpAccum >= 4.5f) {
                stealthXpAccum = 0f
                sim.adjustSkillXp(SkillId.SURVIVAL, 6, announce = false)
                sim.adjustSkillXp(SkillId.DODGE, 4, announce = false)
            }
        }

        updateCorpses(dt)
    }

    private fun evaluateZombieSenses(
        z: ZombieEntityState,
        dxP: Float,
        dyP: Float,
        dzP: Float,
        distHoriz: Float,
        visRadius: Float,
        playerEyeY: Float,
    ) {
        val effectiveSight = minOf(z.variant.sightRange, visRadius)
        // 1. Sight check (vision cone + close proximity awareness + voxel LOS)
        if (distHoriz <= effectiveSight && abs(dyP) <= 6.5f) {
            val yawRad = Math.toRadians(z.yaw.toDouble()).toFloat()
            val lookX = sin(yawRad)
            val lookZ = -cos(yawRad)
            val invD = 1f / distHoriz.coerceAtLeast(0.001f)
            val dot = lookX * (dxP * invD) + lookZ * (dzP * invD)
            val inFrontCone = dot >= 0.15f || distHoriz <= 4.2f || z.aiState == ZombieAiState.CHASING
            if (inFrontCone && hasLineOfSight(z.x, z.y + 1.55f, z.z, sim.playerX, playerEyeY, sim.playerZ)) {
                z.aiState = ZombieAiState.CHASING
                z.targetX = sim.playerX
                z.targetY = sim.playerY
                z.targetZ = sim.playerZ
                z.investigateTimer = 8.5f
                return
            }
        }

        // 2. Dynamic Noise check
        var loudestScore = 0f
        var heardEvent: NoiseEvent? = null
        for (ne in noiseEvents) {
            val ndx = ne.x - z.x
            val ndz = ne.z - z.z
            val ndist = sqrt(ndx * ndx + ndz * ndz)
            val radius = (ne.decibels * 0.42f) * z.variant.hearSensitivity
            if (ndist <= radius) {
                val score = (radius - ndist)
                if (score > loudestScore) {
                    loudestScore = score
                    heardEvent = ne
                }
            }
        }
        if (heardEvent != null && z.aiState != ZombieAiState.CHASING) {
            z.aiState = ZombieAiState.INVESTIGATING
            z.targetX = heardEvent.x
            z.targetY = heardEvent.y
            z.targetZ = heardEvent.z
            z.investigateTimer = 9f
            return
        }

        // 3. Wind-carried Scent Trail check (tracks strongest nearby odor cell)
        if (z.aiState != ZombieAiState.CHASING) {
            var bestCell: ScentCell? = null
            var bestStrength = 22f / z.variant.scentSensitivity
            for (sc in scentCells) {
                val sdx = sc.x - z.x
                val sdz = sc.z - z.z
                val sdist = sqrt(sdx * sdx + sdz * sdz)
                if (sdist <= 9.5f * z.variant.scentSensitivity) {
                    val eff = sc.strength - sdist * 3.5f
                    if (eff > bestStrength) {
                        bestStrength = eff
                        bestCell = sc
                    }
                }
            }
            if (bestCell != null) {
                z.aiState = ZombieAiState.INVESTIGATING
                z.targetX = bestCell.x
                z.targetY = z.y
                z.targetZ = bestCell.z
                z.investigateTimer = 6.5f
                return
            }
        }

        // Decay CHASING -> INVESTIGATING -> IDLE when target lost
        if (z.aiState == ZombieAiState.CHASING && distHoriz > effectiveSight * 1.15f) {
            z.aiState = ZombieAiState.INVESTIGATING
            z.investigateTimer = 7.0f
        }
    }

    private fun updateZombieMovementAndAttack(
        z: ZombieEntityState,
        dt: Float,
        dxP: Float,
        dyP: Float,
        dzP: Float,
        distHoriz: Float,
    ) {
        var moveDirX = 0f
        var moveDirZ = 0f
        var speed = 0f

        when (z.aiState) {
            ZombieAiState.CHASING -> {
                val tx = z.targetX - z.x
                val tz = z.targetZ - z.z
                val td = sqrt(tx * tx + tz * tz)
                if (td > z.variant.attackRange * 0.72f) {
                    moveDirX = tx / td
                    moveDirZ = tz / td
                    speed = z.variant.chaseSpeed
                }
                z.yaw = Math.toDegrees(atan2(dxP.toDouble(), (-dzP).toDouble())).toFloat()
                // Melee strike if close enough
                if (distHoriz <= z.variant.attackRange && abs(dyP) <= 1.8f && z.attackCooldown <= 0f) {
                    performZombieMeleeAttack(z, dxP, dzP)
                }
            }
            ZombieAiState.INVESTIGATING -> {
                z.investigateTimer -= dt
                val tx = z.targetX - z.x
                val tz = z.targetZ - z.z
                val td = sqrt(tx * tx + tz * tz)
                if (td > 1.1f && z.investigateTimer > 0f) {
                    moveDirX = tx / td
                    moveDirZ = tz / td
                    speed = z.variant.walkSpeed * 1.25f
                    z.yaw = Math.toDegrees(atan2(tx.toDouble(), (-tz).toDouble())).toFloat()
                } else {
                    z.aiState = ZombieAiState.IDLE
                }
            }
            ZombieAiState.IDLE -> {
                z.wanderTimer -= dt
                if (z.wanderTimer <= 0f) {
                    z.wanderTimer = 1.8f + sim.rng.nextFloat() * 3.0f
                    if (sim.rng.nextFloat() < 0.65f) {
                        val a = sim.rng.nextFloat() * (2f * PI.toFloat())
                        z.wanderDirX = cos(a)
                        z.wanderDirZ = sin(a)
                        z.yaw = Math.toDegrees(atan2(z.wanderDirX.toDouble(), (-z.wanderDirZ).toDouble())).toFloat()
                    } else {
                        z.wanderDirX = 0f
                        z.wanderDirZ = 0f
                    }
                }
                moveDirX = z.wanderDirX
                moveDirZ = z.wanderDirZ
                speed = if (moveDirX != 0f || moveDirZ != 0f) z.variant.walkSpeed else 0f
            }
        }

        // Check floor traps & slow-obstacle furniture at zombie's feet
        val fx = floor(z.x).toInt()
        val fy = floor(z.y + 0.12f).toInt()
        val fz = floor(z.z).toInt()
        if (sim.world.inBounds(fx, fy, fz)) {
            when (sim.world.getBlock(fx, fy, fz)) {
                BlockId.SPIKE_TRAP -> {
                    speed *= 0.55f
                    if ((zombieTrapCooldowns[z.id] ?: 0f) <= 0f) {
                        zombieTrapCooldowns[z.id] = 0.95f
                        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                        emitNoise(z.x, z.y, z.z, 26f)
                        if (damageZombie(z, 8f)) return
                    }
                }
                BlockId.SNARE_TRAP -> {
                    speed *= 0.40f
                    if ((zombieTrapCooldowns[z.id] ?: 0f) <= 0f) {
                        zombieTrapCooldowns[z.id] = 1.25f
                        sim.audio.playHit(com.example.game.core.SoundKind.GRASS)
                        if (damageZombie(z, 3.5f)) return
                    }
                }
                BlockId.WOODEN_TABLE -> {
                    speed *= 0.68f
                }
            }
        }

        // Apply horizontal movement with 1-block step-up and barrier/furniture bashing
        z.isMoving = speed > 0.05f
        if (z.isMoving) {
            val stepX = moveDirX * speed * dt
            val stepZ = moveDirZ * speed * dt
            val nextX = z.x + stepX
            val nextZ = z.z + stepZ
            val probeEdgeX = nextX + if (stepX >= 0f) ZOMBIE_HALF_WIDTH else -ZOMBIE_HALF_WIDTH
            val probeEdgeZ = nextZ + if (stepZ >= 0f) ZOMBIE_HALF_WIDTH else -ZOMBIE_HALF_WIDTH
            if (!collidesZombie(nextX, z.y, z.z)) {
                z.x = nextX
            } else if (!collidesZombie(nextX, z.y + 1.05f, z.z)) {
                z.x = nextX
                z.y += 1.02f
            } else if (z.aiState == ZombieAiState.CHASING) {
                tryBruteSmashAhead(z, probeEdgeX, z.z, dt)
            }

            if (!collidesZombie(z.x, z.y, nextZ)) {
                z.z = nextZ
            } else if (!collidesZombie(z.x, z.y + 1.05f, nextZ)) {
                z.z = nextZ
                z.y += 1.02f
            } else if (z.aiState == ZombieAiState.CHASING) {
                tryBruteSmashAhead(z, z.x, probeEdgeZ, dt)
            }
            z.animPhase += dt * (4.2f + speed * 1.4f)
        }

        // Vertical gravity & ground landing
        z.vy = (z.vy - 22f * dt).coerceAtLeast(-20f)
        val nextY = z.y + z.vy * dt
        if (z.vy <= 0f && collidesZombie(z.x, nextY, z.z)) {
            val groundCell = floor(nextY).toInt() + 1
            if (!collidesZombie(z.x, groundCell.toFloat(), z.z)) {
                z.y = groundCell.toFloat()
            }
            z.vy = 0f
        } else if (z.vy > 0f && collidesZombie(z.x, nextY, z.z)) {
            z.vy = 0f
        } else {
            z.y = nextY
        }
    }

    private fun tryBruteSmashAhead(z: ZombieEntityState, probeX: Float, probeZ: Float, dt: Float) {
        val bx = floor(probeX).toInt()
        val by = floor(z.y + 0.6f).toInt()
        val bz = floor(probeZ).toInt()
        if (!sim.world.inBounds(bx, by, bz)) return
        val bid = sim.world.getBlock(bx, by, bz)
        val isBashable = BlockRegistry.isGlassBlock(bid) ||
            bid == BlockId.PLYWOOD_BARRICADE ||
            bid == BlockId.WOOD_DOOR ||
            bid == BlockId.REINFORCED_DOOR ||
            BlockId.isCddaFurniture(bid)
        if (!isBashable) return
        if (!z.variant.breaksWeakBlocks && !BlockId.isCddaFurniture(bid) && bid != BlockId.WOOD_DOOR) return
        val bashDps = if (z.variant.breaksWeakBlocks) 18f else 5.5f
        val res = sim.blockDamageSystem.applyDamage(bx, by, bz, amount = bashDps * dt)
        if (res.destroyed) {
            if (com.example.game.core.CddaFurnitureCatalog.blueprintForBlock(bid) != null) {
                sim.furnitureSystem.spawnSmashedFurnitureDrops(bx, by, bz, bid)
            }
            sim.blockStates.remove(GrowthNode.packCoord(bx, by, bz))
            sim.world.setBlock(bx, by, bz, BlockId.AIR)
            sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, BlockRegistry.get(bid).sideTile, 10, 0f)
            emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, 52f)
            sim.saveDirty = true
        }
    }

    private fun performZombieMeleeAttack(z: ZombieEntityState, dxP: Float, dzP: Float) {
        z.attackCooldown = z.variant.attackCooldown
        z.swingAnim = 1.0f

        // Roll player automatic sidestep Dodge first!
        val dodged = sim.physicsSystem.tryAutoDodgeIncomingAttack(
            attackerX = z.x,
            attackerZ = z.z,
            attackerLabel = z.variant.label,
        )
        if (dodged) return

        val armorDef = com.example.game.core.InventoryOps.totalArmorDefense(sim.slots)
        val hit = sim.cddaSurvival.applyLimbDamage(
            rawDamage = z.variant.attackDamage,
            rng = sim.rng,
            bleedChance = z.variant.bleedChance,
            heavyBleedChance = z.variant.heavyBleedChance,
            deepBiteChance = z.variant.deepBiteChance,
            bluntFractureBonus = if (z.variant.knocksBack) 1.5f else 0f,
            armorDefense = armorDef,
        )
        sim.syncScalarHealthFromLimbs()
        sim.hitFlashAlpha = 0.68f
        sim.screenShake = maxOf(sim.screenShake, if (z.variant.knocksBack) 0.42f else 0.22f)
        sim.audio.playHurt()
        emitNoise(sim.playerX, sim.playerY, sim.playerZ, 28f)

        if (z.variant.grabsPlayer) {
            sim.cddaSurvival.grabbedTimer = maxOf(sim.cddaSurvival.grabbedTimer, 2.8f)
            sim.showToast("Grabber latched onto your ${hit.limb.label}!", 0xFFFB7185)
        } else if (hit.brokeLimb) {
            sim.showToast("${z.variant.label} fractured your ${hit.limb.label}!", 0xFFEF4444)
        } else if (hit.causedDeepBite) {
            sim.showToast("Deep Bite on ${hit.limb.label}! Clean with Antiseptic!", 0xFFFB7185)
        } else if (hit.causedBleeding != com.example.game.core.BleedingLevel.NONE) {
            sim.showToast("${hit.limb.label} is bleeding! Apply a Bandage", 0xFFEF4444)
        }

        if (z.variant.knocksBack) {
            val len = sqrt(dxP * dxP + dzP * dzP).coerceAtLeast(0.1f)
            sim.velX += (dxP / len) * 6.5f
            sim.velZ += (dzP / len) * 6.5f
            sim.velY = maxOf(sim.velY, 3.2f)
        }

        if (hit.fatalVitalLoss) {
            sim.physicsSystem.handleCddaPlayerDeath()
        }
        sim.saveDirty = true
    }

    /** Applies player melee/ranged/explosion damage to a zombie; spawns a revivable corpse on defeat. */
    fun damageZombie(
        z: ZombieEntityState,
        damage: Float,
        knockX: Float = 0f,
        knockZ: Float = 0f,
        isCrit: Boolean = false,
    ): Boolean {
        if (z.hp <= 0f) return false
        z.hp -= damage
        z.hitFlash = 1.0f
        z.aiState = ZombieAiState.CHASING
        z.targetX = sim.playerX
        z.targetY = sim.playerY
        z.targetZ = sim.playerZ
        z.investigateTimer = 10f
        val kLen = sqrt(knockX * knockX + knockZ * knockZ)
        if (kLen > 0.01f) {
            val push = if (z.variant == ZombieVariant.BRUTE) 0.25f else 0.55f
            val nx = z.x + (knockX / kLen) * push
            val nz = z.z + (knockZ / kLen) * push
            if (!collidesZombie(nx, z.y, nz)) {
                z.x = nx
                z.z = nz
            }
        }
        sim.spawnBlockParticles(z.x, z.y + 1.1f, z.z, if (isCrit) TileId.SWATCH_GOLD else TileId.SWATCH_FIRE, if (isCrit) 10 else 6, 0.3f)

        if (z.hp <= 0f) {
            zombies.remove(z)
            if (corpses.size >= MAX_CORPSES) {
                // Evict oldest pulped corpse first, else oldest corpse
                val pulpedIdx = corpses.indexOfFirst { it.isPulped }
                corpses.removeAt(if (pulpedIdx >= 0) pulpedIdx else 0)
            }
            corpses.add(
                ZombieCorpseState(
                    id = nextEntityId++,
                    variant = z.variant,
                    x = z.x,
                    y = z.y,
                    z = z.z,
                    yaw = z.yaw,
                    isPulped = false,
                    reviveTimerSeconds = ZombieCorpseState.DEFAULT_REVIVE_SECONDS * (0.85f + sim.rng.nextFloat() * 0.45f),
                ),
            )
            // Occasional practical scavenger drops
            if (sim.rng.nextFloat() < 0.45f) {
                sim.spawnLootDrop(z.x, z.y + 0.35f, z.z, ItemId.CLOTH_RAG, 1)
            }
            if (z.variant == ZombieVariant.BRUTE || sim.rng.nextFloat() < 0.22f) {
                val medDrop = if (sim.rng.nextFloat() < 0.5f) ItemId.PAINKILLERS else ItemId.BANDAGE
                sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, medDrop, 1)
            }
            sim.addXp(z.variant.combatXp)
            sim.showToast("${z.variant.label} downed — pulp the corpse so it can't rise!", z.variant.accentHex)
            sim.saveDirty = true
            return true
        }
        return false
    }

    /** Pulps an unpulped downed corpse permanently so it cannot reanimate. */
    fun pulpCorpse(corpse: ZombieCorpseState, advanceClock: Boolean = true): Boolean {
        if (corpse.isPulped) return false
        corpse.isPulped = true
        corpse.reviveTimerSeconds = Float.POSITIVE_INFINITY
        sim.spawnBlockParticles(corpse.x, corpse.y + 0.22f, corpse.z, com.example.game.core.CddaTileId.RUBBLE, 10, 0f)
        sim.audio.playHit(com.example.game.core.SoundKind.GRASS)
        sim.swingProgress = 1f
        emitNoise(corpse.x, corpse.y, corpse.z, 38f)
        sim.cddaSurvival.addExertion(3.2f)
        sim.adjustSkillXp(SkillId.MELEE, 10, announce = false)
        sim.adjustSkillXp(SkillId.SURVIVAL, 8, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.CRITICAL_STRIKES, 6, announce = false)
        if (advanceClock) {
            sim.advanceCddaTime(CddaMovementAndTime.actionSeconds(140, sim.cddaSpeed))
        }
        sim.showToast("${corpse.variant.label} corpse pulped — won't revive", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
    }

    /** Looks up a corpse by its unique runtime id. */
    fun findCorpseById(corpseId: Int): ZombieCorpseState? = corpses.firstOrNull { it.id == corpseId }

    /** Finds an unpulped corpse in front of the player or directly underfoot for pulping. */
    fun findNearbyUnpulpedCorpse(maxDist: Float = 2.75f): ZombieCorpseState? {
        var best: ZombieCorpseState? = null
        var bestDist = maxDist
        for (c in corpses) {
            if (c.isPulped) continue
            val dx = c.x - sim.playerX
            val dy = c.y - sim.playerY
            val dz = c.z - sim.playerZ
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d < bestDist) {
                bestDist = d
                best = c
            }
        }
        return best
    }

    /** Ray-sphere pick for melee swings against active zombies. */
    fun pickZombieInAim(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, reach: Float): ZombieEntityState? {
        var best: ZombieEntityState? = null
        var bestDist = reach
        for (z in zombies) {
            val cx = z.x
            val cy = z.y + 0.95f * z.variant.bodyScale
            val cz = z.z
            val vx = cx - ox
            val vy = cy - oy
            val vz = cz - oz
            val proj = vx * dx + vy * dy + vz * dz
            if (proj <= 0f || proj > bestDist) continue
            val px = ox + dx * proj - cx
            val py = oy + dy * proj - cy
            val pz = oz + dz * proj - cz
            val hitRadius = 0.65f * z.variant.widthScale
            if (px * px + pz * pz <= hitRadius * hitRadius && abs(py) <= 1.05f * z.variant.bodyScale) {
                bestDist = proj
                best = z
            }
        }
        return best
    }

    /** Handles corpse burning near fire/campfires and timed revival of unpulped corpses. */
    fun updateCorpses(dt: Float) {
        if (dt <= 0f || corpses.isEmpty()) return
        val it = corpses.iterator()
        while (it.hasNext()) {
            val c = it.next()
            if (c.isPulped) continue
            // Fire or campfire directly under/adjacent burns & destroys the corpse
            val cx = floor(c.x).toInt()
            val cy = floor(c.y + 0.2f).toInt()
            val cz = floor(c.z).toInt()
            val blockAt = sim.world.getBlock(cx, cy, cz)
            if (blockAt == BlockId.FIRE || blockAt == BlockId.CAMPFIRE || blockAt == BlockId.LAVA) {
                c.isPulped = true
                sim.spawnBlockParticles(c.x, c.y + 0.25f, c.z, TileId.SWATCH_FIRE, 10, 0.9f)
                continue
            }
            c.reviveTimerSeconds -= dt
            if (c.reviveTimerSeconds <= 0f && zombies.size < MAX_ACTIVE_ZOMBIES) {
                it.remove()
                val revived = ZombieEntityState(
                    id = nextEntityId++,
                    variant = c.variant,
                    x = c.x,
                    y = c.y,
                    z = c.z,
                    yaw = c.yaw,
                    hp = (c.variant.maxHp * 0.65f).coerceAtLeast(8f),
                    aiState = ZombieAiState.INVESTIGATING,
                    targetX = sim.playerX,
                    targetY = sim.playerY,
                    targetZ = sim.playerZ,
                    investigateTimer = 8f,
                )
                zombies.add(revived)
                val dist = sqrt((c.x - sim.playerX) * (c.x - sim.playerX) + (c.z - sim.playerZ) * (c.z - sim.playerZ))
                if (dist <= 26f) {
                    sim.showToast("An unpulped ${c.variant.label} corpse just reanimated!", 0xFFEF4444)
                }
                sim.saveDirty = true
            }
        }
    }

    /** Applies radial explosion damage to zombies and auto-pulps nearby corpses. */
    fun applyExplosionToZombies(cx: Float, cy: Float, cz: Float, radius: Float, peakDamage: Float) {
        emitNoise(cx, cy, cz, 95f)
        val snapshot = zombies.toList()
        for (z in snapshot) {
            val dx = z.x - cx
            val dy = (z.y + 0.9f) - cy
            val dz = z.z - cz
            val dist = sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < radius) {
                val falloff = (1f - dist / radius).coerceIn(0.15f, 1f)
                damageZombie(z, peakDamage * falloff, dx, dz, isCrit = falloff > 0.7f)
            }
        }
        for (c in corpses) {
            if (c.isPulped) continue
            val dx = c.x - cx
            val dz = c.z - cz
            if (dx * dx + dz * dz <= radius * radius) {
                c.isPulped = true
            }
        }
    }

    /** Checks whether it is safe for the player to rest/sleep right now. */
    fun evaluateSleepSafety(): Pair<Boolean, String> {
        if (sim.cddaSurvival.hasActiveBleeding) {
            return false to "Stop active bleeding before sleeping"
        }
        for (z in zombies) {
            val dx = z.x - sim.playerX
            val dz = z.z - sim.playerZ
            val dist = sqrt(dx * dx + dz * dz)
            if (z.aiState == ZombieAiState.CHASING && dist <= SLEEP_DANGER_RADIUS * 1.4f) {
                return false to "Hostile ${z.variant.label} is pursuing you!"
            }
            if (dist <= SLEEP_DANGER_RADIUS * 0.7f) {
                return false to "${z.variant.label} detected nearby (${dist.roundToInt()}m)"
            }
        }
        return true to ""
    }

    /** Checks whether the player has solid blocks overhead (indoor/sheltered rest bonus). */
    fun isPlayerSheltered(): Boolean {
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY + 1.8f).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dy in 1..6) {
            if (sim.world.inBounds(px, py + dy, pz) && BlockRegistry.isSolid(sim.world.getBlock(px, py + dy, pz))) {
                return true
            }
        }
        return false
    }

    fun computeStealthHudState(): StealthHudState {
        val anyChasing = zombies.any { it.aiState == ZombieAiState.CHASING }
        val anyInvestigating = zombies.any { it.aiState == ZombieAiState.INVESTIGATING }
        val level = when {
            anyChasing -> StealthAlertLevel.SPOTTED
            anyInvestigating -> StealthAlertLevel.INVESTIGATED
            lastNoiseDb >= 28f || sim.flashlightOn -> StealthAlertLevel.CAUTIOUS
            else -> StealthAlertLevel.HIDDEN
        }
        val currentScent = scentCells.lastOrNull()?.strength?.roundToInt() ?: 0
        return StealthHudState(
            alertLevel = level,
            visibilityRadius = computePlayerVisibilityRadius(),
            lastNoiseDb = lastNoiseDb.roundToInt(),
            scentStrength = currentScent,
            activeZombieCount = zombies.size,
            unpulpedCorpseCount = corpses.count { !it.isPulped },
            evolutionDay = currentEvolutionDay(),
        )
    }

    private fun collidesZombie(ax: Float, ay: Float, az: Float): Boolean {
        val hw = ZOMBIE_HALF_WIDTH
        val h = ZOMBIE_HEIGHT
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minY = floor(ay).toInt()
        val maxY = floor(ay + h - 0.02f).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.world.inBounds(x, y, z)) continue
            if (sim.isBlockSolidForMovement(x, y, z)) return true
        }
        return false
    }
}
