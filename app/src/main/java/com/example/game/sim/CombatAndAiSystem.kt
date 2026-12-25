package com.example.game.sim

import com.example.R
import com.example.game.core.AnimalDimensions
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.BodyType
import com.example.game.core.BossAttackKind
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.SoundKind
import com.example.game.core.TileId
import com.example.game.core.WorldGrid
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Owns passive farm animals, summonable tier bosses, the Ender Void Dragon & healing crystals,
 * bow ranged attacks, and projectile/shockwave collision simulation.
 */
internal class CombatAndAiSystem(private val sim: GameSimulation) {
    fun handleSummonBoss(bossId: Int) {
        if (sim.activeBoss != null || sim.activeDragon != null) {
            sim.showToast(R.string.toast_finish_boss_first, 0xFFF59E0B, fallback = "Finish the active boss battle first!")
            return
        }
        val bossDef = ProgressionRegistry.bosses.find { it.id == bossId } ?: return
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(bossDef.orbItemId, 1)))) {
            val orbName = ItemRegistry.nameOf(bossDef.orbItemId)
            sim.showToast(R.string.toast_craft_boss_orb, 0xFFA78BFA, orbName, fallback = "Craft a $orbName first!")
            return
        }
        val altar = sim.findNearestAltarCoord()
        val sx = if (altar != null) altar.first + 0.5f else 0.5f
        val sy = if (altar != null) altar.second + 1.2f else 1.5f
        val sz = if (altar != null) altar.third + 0.5f else -2.2f
        sim.activeBoss = ActiveBossState(bossDef, sx, sy, sz, 180f, bossDef.maxHp)
        sim.audio.playBossHorn()
        sim.screenShake = 0.6f
        sim.spawnBlockParticles(sx, sy + 1f, sz, bossDef.accentTile, 32, 1f)
        sim.showToast(
            R.string.toast_boss_summoned,
            bossDef.accentColor.toLong() and 0xFFFFFFFFL,
            bossDef.name,
            fallback = "BOSS SUMMONED: ${bossDef.name}!",
        )
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun tryFireBow(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.BOW) return false
        if (sim.bowCooldown > 0f) return false
        if (InventoryOps.countOf(sim.slots, ItemId.ARROW) <= 0) {
            sim.showToast(R.string.toast_need_arrows, 0xFFF59E0B, fallback = "Need Arrows to fire Bow!")
            return false
        }
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len
        val ndy = dy / len
        val ndz = dz / len
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ItemId.ARROW, 1)))) return false
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.BOW, sim.skills)
        val speed = 22f * profile.velocityMultiplier
        val bowDef = ItemRegistry.get(ItemId.BOW)
        val baseDmg = bowDef?.attackDamage ?: 7.0f
        val (bowDmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            baseDmg, profile.damageMultiplier, profile.critChance, profile.critMultiplier, sim.rng
        )
        val arrow = Projectile(
            x = ox + ndx * 0.6f,
            y = oy + ndy * 0.6f,
            z = oz + ndz * 0.6f,
            vx = ndx * speed,
            vy = ndy * speed + 1.8f,
            vz = ndz * speed,
            damage = bowDmg,
            life = 3.5f,
            tileId = TileId.SWATCH_WOOD,
            fromPlayer = true,
            gravity = 12f,
            sourceItemId = ItemId.BOW,
            isCrit = crit,
        )
        arrow.recordTrailPoint(arrow.x, arrow.y, arrow.z)
        sim.projectiles.add(arrow)
        sim.adjustSkillXp(com.example.game.core.SkillId.MARKSMANSHIP, profile.fireMarksmanshipXp, announce = false)
        sim.adjustSkillXp(com.example.game.core.SkillId.ARCHERY, profile.fireWeaponXp, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.MARKSMANS_EYE, 3, announce = false)
        if (held.durability > 0) {
            val nd = held.durability - 1
            sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                val bowName = bowDef?.name ?: "Bow"
                sim.showToast(R.string.toast_tool_broke, 0xFFEF4444, bowName, fallback = "$bowName broke!")
                InventorySlot()
            } else {
                held.copy(durability = nd)
            }
        }
        sim.bowCooldown = 0.45f * profile.cooldownMultiplier
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    internal fun animalHalfWidth(a: PassiveAnimalEntityState): Float =
        AnimalDimensions.compute(a.kind, a.sizeScale, a.isBaby).halfWidth

    internal fun animalHeight(a: PassiveAnimalEntityState): Float =
        AnimalDimensions.compute(a.kind, a.sizeScale, a.isBaby).height

    private fun collidesAnimal(ax: Float, ay: Float, az: Float, hw: Float, h: Float): Boolean {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minY = floor(ay).toInt()
        val maxY = floor(ay + h - 0.002f).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.world.inBounds(x, y, z)) continue
            if (!sim.isBlockSolidForMovement(x, y, z)) continue
            val b = sim.world.getBlock(x, y, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, y, z) else 0
            if (BlockMechanics.blockIntersectsAabb(b, x, y, z, ax - hw, ay, az - hw, ax + hw, ay + h, az + hw, state)) {
                return true
            }
        }
        return false
    }

    private fun isAnimalInWater(ax: Float, ay: Float, az: Float, hw: Float, h: Float): Boolean {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minY = floor(ay + 0.04f).toInt()
        val maxY = floor(ay + h - 0.06f).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (sim.world.getBlock(x, y, z) == BlockId.WATER) return true
        }
        return false
    }

    private fun isAnimalUpperBodyInWater(ax: Float, ay: Float, az: Float, hw: Float, h: Float): Boolean {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minY = floor(ay + h * 0.45f).toInt()
        val maxY = floor(ay + h - 0.06f).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (sim.world.getBlock(x, y, z) == BlockId.WATER) return true
        }
        return false
    }

    private fun hasAnimalHazardOverlap(ax: Float, ay: Float, az: Float, hw: Float, h: Float): Boolean {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minY = floor(ay - 0.12f).toInt()
        val maxY = floor(ay + h - 0.02f).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            val b = sim.world.getBlock(x, y, z)
            if (b == BlockId.LAVA || b == BlockId.FIRE || b == BlockId.MAGMA || b == BlockId.CACTUS) {
                return true
            }
        }
        return false
    }

    private fun findAnimalFloorTopY(
        ax: Float,
        ay: Float,
        az: Float,
        hw: Float,
        maxGapBelow: Float = 0.08f,
    ): Float? {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        val minY = floor(ay - maxGapBelow).toInt()
        val maxY = floor(ay + 0.04f).toInt()
        var bestTop = Float.NEGATIVE_INFINITY
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.world.inBounds(x, y, z) || !sim.isBlockSolidForMovement(x, y, z)) continue
            val b = sim.world.getBlock(x, y, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, y, z) else 0
            val top = BlockMechanics.blockSupportTopAt(b, x, y, z, ax - hw, az - hw, ax + hw, az + hw, state) ?: continue
            if (top >= ay - maxGapBelow && top <= ay + 0.04f && top > bestTop) {
                bestTop = top
            }
        }
        return if (bestTop.isFinite()) bestTop else null
    }

    private fun resolveAnimalLandingY(
        ax: Float,
        prevY: Float,
        nextY: Float,
        az: Float,
        hw: Float,
        h: Float,
    ): Float? {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        val topCheckY = floor(prevY + 0.02f).toInt()
        val bottomCheckY = floor(nextY).toInt()
        var bestTop = Float.NEGATIVE_INFINITY
        for (checkY in topCheckY downTo bottomCheckY) {
            for (x in minX..maxX) for (z in minZ..maxZ) {
                if (!sim.isBlockSolidForMovement(x, checkY, z)) continue
                val b = sim.world.getBlock(x, checkY, z)
                val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, checkY, z) else 0
                val top = BlockMechanics.blockSupportTopAt(b, x, checkY, z, ax - hw, az - hw, ax + hw, az + hw, state) ?: continue
                if (top <= prevY + 0.06f && top > bestTop) bestTop = top
            }
        }
        if (!bestTop.isFinite()) return null
        return if (!collidesAnimal(ax, bestTop, az, hw, h)) bestTop else null
    }

    private fun findAnimalStepUpTopY(ax: Float, ay: Float, az: Float, hw: Float, h: Float): Float? {
        val minX = floor(ax - hw).toInt()
        val maxX = floor(ax + hw).toInt()
        val minZ = floor(az - hw).toInt()
        val maxZ = floor(az + hw).toInt()
        val footY = floor(ay + 0.05f).toInt()
        var bestTop = Float.NEGATIVE_INFINITY
        for (x in minX..maxX) for (z in minZ..maxZ) {
            if (!sim.isBlockSolidForMovement(x, footY, z)) continue
            val b = sim.world.getBlock(x, footY, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, footY, z) else 0
            val top = BlockMechanics.blockSupportTopAt(b, x, footY, z, ax - hw, az - hw, ax + hw, az + hw, state) ?: continue
            val rise = top - ay
            if (rise in 0.02f..BlockMechanics.STEP_HEIGHT && top > bestTop) {
                bestTop = top
            }
        }
        if (!bestTop.isFinite()) return null
        return if (!collidesAnimal(ax, bestTop, az, hw, h)) bestTop else null
    }

    private fun isSafeTargetSpot(
        ax: Float,
        ay: Float,
        az: Float,
        hw: Float,
        h: Float,
        isAquatic: Boolean,
    ): Boolean {
        if (hasAnimalHazardOverlap(ax, ay, az, hw, h)) return false
        val inWater = isAnimalInWater(ax, ay, az, hw, h)
        if (isAquatic) return inWater || findAnimalFloorTopY(ax, ay, az, 0.04f, 1.05f) != null
        if (inWater) return true
        return findAnimalFloorTopY(ax, ay, az, 0.04f, 1.05f) != null
    }

    private fun unstuckAnimalIfEmbedded(a: PassiveAnimalEntityState) {
        val hw = animalHalfWidth(a)
        val h = animalHeight(a)
        if (!collidesAnimal(a.x, a.y, a.z, hw, h)) return

        for (dy in floatArrayOf(0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 3.0f)) {
            val ty = a.y + dy
            if (!collidesAnimal(a.x, ty, a.z, hw, h)) {
                val snapped = findAnimalFloorTopY(a.x, ty, a.z, hw, 0.55f) ?: ty
                if (!collidesAnimal(a.x, snapped, a.z, hw, h)) {
                    a.y = snapped
                    a.vy = 0f
                    return
                }
            }
        }

        val dirs = arrayOf(
            1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f,
            0.707f to 0.707f, -0.707f to 0.707f, 0.707f to -0.707f, -0.707f to -0.707f,
        )
        for (dist in floatArrayOf(0.45f, 0.90f, 1.35f, 1.85f)) {
            for (dy in floatArrayOf(0f, 1.0f, -1.0f)) {
                val ty = a.y + dy
                for ((dx, dz) in dirs) {
                    val tx = a.x + dx * dist
                    val tz = a.z + dz * dist
                    if (!collidesAnimal(tx, ty, tz, hw, h) &&
                        !hasAnimalHazardOverlap(tx, ty, tz, hw, h) &&
                        (isAnimalInWater(tx, ty, tz, hw, h) || findAnimalFloorTopY(tx, ty, tz, hw, 1.2f) != null)
                    ) {
                        a.x = tx
                        a.y = findAnimalFloorTopY(tx, ty, tz, hw, 0.2f) ?: ty
                        a.z = tz
                        a.vy = 0f
                        return
                    }
                }
            }
        }
    }

    fun spawnAnimal(
        kind: AnimalKind,
        x: Float,
        y: Float,
        z: Float,
        sizeScale: Float = kind.rollSizeScale(sim.rng),
        isBaby: Boolean = false,
        growthTimer: Float = if (isBaby) AnimalDimensions.BABY_GROW_SECONDS else 0f,
    ) {
        if (sim.animals.size >= GameSimulation.MAX_ANIMALS) return
        val clampedSize = sizeScale.coerceIn(kind.minSizeVariance, kind.maxSizeVariance)
        val initialYaw = sim.rng.nextFloat() * 360f
        val animal = PassiveAnimalEntityState(
            id = sim.nextAnimalId++,
            kind = kind,
            x = x,
            y = y,
            z = z,
            yaw = initialYaw,
            hp = if (isBaby) 5f else 8f,
            sizeScale = clampedSize,
            isBaby = isBaby,
            growthTimer = if (isBaby) growthTimer.coerceAtLeast(1f) else 0f,
            hopCooldown = 0.7f + sim.rng.nextFloat() * 0.9f,
            targetYaw = initialYaw,
        )
        unstuckAnimalIfEmbedded(animal)
        sim.animals.add(animal)
        sim.saveDirty = true
    }

    private fun canAnimalStepPreview(
        a: PassiveAnimalEntityState,
        dx: Float,
        dz: Float,
        dist: Float,
    ): Boolean {
        val hw = animalHalfWidth(a)
        val h = animalHeight(a)
        val tx = a.x + dx * dist
        val tz = a.z + dz * dist
        val targetY = if (collidesAnimal(tx, a.y, tz, hw, h)) {
            findAnimalStepUpTopY(tx, a.y, tz, hw, h) ?: return false
        } else {
            a.y
        }
        return isSafeTargetSpot(tx, targetY, tz, hw, h, a.kind.isAquatic)
    }

    private fun shortestAngleDeltaDeg(fromDeg: Float, toDeg: Float): Float {
        var delta = (toDeg - fromDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return delta
    }

    private fun normalizeAngleDeg(deg: Float): Float = ((deg % 360f) + 360f) % 360f

    private fun pickWanderDirection(a: PassiveAnimalEntityState, avoidBlockedDir: Boolean = false): Boolean {
        val baseAngle = if (avoidBlockedDir && !a.blockedAngle.isNaN()) {
            a.blockedAngle + PI.toFloat() + (sim.rng.nextFloat() - 0.5f) * 0.6f
        } else {
            sim.rng.nextFloat() * 2f * PI.toFloat()
        }
        val step = PI.toFloat() / 6f // 30 degrees across 12 candidates
        val offsets = floatArrayOf(
            0f,
            step, -step,
            step * 2f, -step * 2f,
            step * 3f, -step * 3f,
            step * 4f, -step * 4f,
            step * 5f, -step * 5f,
            PI.toFloat(),
        )
        for (off in offsets) {
            val ang = baseAngle + off
            val dx = cos(ang)
            val dz = sin(ang)
            if (canAnimalStepPreview(a, dx, dz, 0.15f) && canAnimalStepPreview(a, dx, dz, 0.60f)) {
                a.walkDirX = dx
                a.walkDirZ = dz
                a.targetYaw = normalizeAngleDeg(Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat())
                a.blockedAngle = Float.NaN
                return true
            }
        }
        for (off in offsets) {
            val ang = baseAngle + off
            val dx = cos(ang)
            val dz = sin(ang)
            if (canAnimalStepPreview(a, dx, dz, 0.25f)) {
                a.walkDirX = dx
                a.walkDirZ = dz
                a.targetYaw = normalizeAngleDeg(Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat())
                a.blockedAngle = Float.NaN
                return true
            }
        }
        a.walkDirX = 0f
        a.walkDirZ = 0f
        return false
    }

    private fun tryAnimalMoveAxis(
        a: PassiveAnimalEntityState,
        hw: Float,
        h: Float,
        delta: Float,
        moveX: Boolean,
        inWater: Boolean,
    ): Boolean {
        if (delta == 0f) return true
        val tx = if (moveX) a.x + delta else a.x
        val tz = if (moveX) a.z else a.z + delta
        if (!collidesAnimal(tx, a.y, tz, hw, h)) {
            if (!isSafeTargetSpot(tx, a.y, tz, hw, h, a.kind.isAquatic)) return false
            if (a.kind.isAquatic && inWater && !isAnimalInWater(tx, a.y, tz, hw, h)) return false
            a.x = tx
            a.z = tz
            return true
        }
        val stepTop = findAnimalStepUpTopY(tx, a.y, tz, hw, h) ?: return false
        if (hasAnimalHazardOverlap(tx, stepTop, tz, hw, h)) return false
        a.x = tx
        a.z = tz
        a.y = stepTop
        a.vy = 0f
        return true
    }

    fun updateAnimals(dt: Float) {
        val it = sim.animals.iterator()
        while (it.hasNext()) {
            val a = it.next()
            if (a.hitFlash > 0f) a.hitFlash = (a.hitFlash - dt * 4f).coerceAtLeast(0f)
            if (a.fedTimer > 0f) a.fedTimer -= dt
            if (a.isBaby) {
                a.growthTimer -= dt
                if (a.growthTimer <= 0f) {
                    a.isBaby = false
                    a.growthTimer = 0f
                    a.hp = 8f
                    unstuckAnimalIfEmbedded(a)
                    sim.spawnBlockParticles(a.x, a.y + animalHeight(a) * 0.6f, a.z, TileId.SWATCH_GLOW_GREEN, 8, 0.8f)
                    sim.showToast(
                        R.string.toast_animal_grew_up,
                        0xFF4ADE80,
                        a.kind.displayName,
                        fallback = "${a.kind.displayName} grew up!",
                    )
                    sim.saveDirty = true
                }
            } else if (a.kind == AnimalKind.SHEEP && a.isSheared) {
                a.woolRegrowTimer -= dt
                if (a.woolRegrowTimer <= 0f) {
                    a.isSheared = false
                    a.woolRegrowTimer = 0f
                    sim.spawnBlockParticles(a.x, a.y + animalHeight(a) * 0.6f, a.z, TileId.FUR_SHEEP, 6, 0.3f)
                    sim.saveDirty = true
                }
            }

            unstuckAnimalIfEmbedded(a)

            val hw = animalHalfWidth(a)
            val h = animalHeight(a)
            val inWater = isAnimalInWater(a.x, a.y, a.z, hw, h)
            val upperInWater = inWater && isAnimalUpperBodyInWater(a.x, a.y, a.z, hw, h)
            a.inWater = inWater
            var onGround = false

            if (inWater) {
                val targetVy = if (a.kind.isAquatic) {
                    sin(sim.simTime * 2.2f + a.id) * 0.42f
                } else {
                    if (upperInWater) 2.4f else 0.0f
                }
                a.vy += (targetVy - a.vy) * (dt * 7f).coerceAtMost(1f)
                val nextY = a.y + a.vy * dt
                if (!collidesAnimal(a.x, nextY, a.z, hw, h)) {
                    a.y = nextY
                } else if (a.vy < 0f) {
                    val landTop = resolveAnimalLandingY(a.x, a.y, nextY, a.z, hw, h)
                    if (landTop != null) a.y = landTop
                    a.vy = 0f
                    onGround = true
                } else {
                    a.vy = 0f
                }
            } else {
                val supportTop = if (a.vy <= 0f) {
                    findAnimalFloorTopY(a.x, a.y, a.z, minOf(hw, 0.18f), maxGapBelow = BlockMechanics.STEP_HEIGHT)
                } else {
                    null
                }
                if (supportTop != null && !collidesAnimal(a.x, supportTop, a.z, hw, h)) {
                    a.y = supportTop
                    a.vy = 0f
                    onGround = true
                } else {
                    // Birds gently flutter-fall instead of plummeting rapidly
                    val maxFallSpeed = if (a.kind.bodyType == BodyType.BIRD) -2.6f else -16f
                    val gravity = if (a.kind.bodyType == BodyType.BIRD && a.vy < 0f) 6.5f else 18f
                    a.vy = (a.vy - gravity * dt).coerceAtLeast(maxFallSpeed)
                    val nextY = a.y + a.vy * dt
                    val landTop = if (a.vy <= 0f) resolveAnimalLandingY(a.x, a.y, nextY, a.z, hw, h) else null
                    if (landTop != null) {
                        a.y = landTop
                        a.vy = 0f
                        onGround = true
                    } else if (!collidesAnimal(a.x, nextY, a.z, hw, h)) {
                        a.y = nextY
                    } else {
                        a.vy = 0f
                        onGround = true
                    }
                }
            }
            a.isAirborne = !onGround && !inWater

            if (a.turnCooldown > 0f) a.turnCooldown = (a.turnCooldown - dt).coerceAtLeast(0f)
            if (a.stuckPauseTimer > 0f) a.stuckPauseTimer = (a.stuckPauseTimer - dt).coerceAtLeast(0f)

            val yawDelta = shortestAngleDeltaDeg(a.yaw, a.targetYaw)
            val maxTurn = 220f * dt
            a.yaw = if (abs(yawDelta) <= maxTurn) {
                normalizeAngleDeg(a.targetYaw)
            } else {
                normalizeAngleDeg(a.yaw + (if (yawDelta > 0f) maxTurn else -maxTurn))
            }

            if (a.stuckPauseTimer > 0f) {
                a.isMoving = false
            } else {
                a.walkTimer -= dt
                if (a.walkTimer <= 0f) {
                    if (sim.rng.nextFloat() < 0.28f) {
                        a.walkDirX = 0f
                        a.walkDirZ = 0f
                        a.walkTimer = 0.9f + sim.rng.nextFloat() * 1.4f
                    } else if (a.turnCooldown <= 0f) {
                        pickWanderDirection(a)
                        a.turnCooldown = 0.45f
                        a.walkTimer = 1.8f + sim.rng.nextFloat() * 2.4f
                    } else {
                        a.walkTimer = 0.35f
                    }
                }

                // Frogs move with periodic rhythmic hops when wandering on ground
                val wantsMove = a.walkDirX != 0f || a.walkDirZ != 0f
                if (a.kind.bodyType == BodyType.AMPHIBIAN && onGround && !inWater && wantsMove) {
                    a.hopCooldown -= dt
                    if (a.hopCooldown <= 0f) {
                        a.vy = 4.2f
                        a.isAirborne = true
                        a.hopCooldown = 1.1f + sim.rng.nextFloat() * 0.7f
                    }
                }

                var movedAny = false
                if (wantsMove) {
                    val baseSpd = when (a.kind.bodyType) {
                        BodyType.SWIMMER -> if (inWater) 1.75f else 0.52f
                        BodyType.BEAR -> 1.12f
                        BodyType.BIRD -> if (a.kind == AnimalKind.CHICKEN) 1.10f else 1.24f
                        BodyType.AMPHIBIAN -> if (a.isAirborne) 1.75f else if (inWater) 1.25f else 0.65f
                        BodyType.LIVESTOCK -> if (a.kind == AnimalKind.PIG) 1.25f else 1.35f
                    }
                    val spd = if (inWater && !a.kind.isAquatic) baseSpd * 0.72f else baseSpd
                    val stepX = a.walkDirX * spd * dt
                    val stepZ = a.walkDirZ * spd * dt
                    val movedX = stepX != 0f && tryAnimalMoveAxis(a, hw, h, stepX, moveX = true, inWater = inWater)
                    val movedZ = stepZ != 0f && tryAnimalMoveAxis(a, hw, h, stepZ, moveX = false, inWater = inWater)
                    movedAny = movedX || movedZ
                    if (movedAny) {
                        val animRate = when (a.kind.bodyType) {
                            BodyType.BEAR -> 4.6f
                            BodyType.BIRD -> 7.2f
                            else -> 6.0f
                        }
                        a.animPhase += dt * animRate
                    } else {
                        a.blockedAngle = atan2(a.walkDirZ.toDouble(), a.walkDirX.toDouble()).toFloat()
                        a.walkDirX = 0f
                        a.walkDirZ = 0f
                        if (a.turnCooldown <= 0f) {
                            a.stuckPauseTimer = 0.55f + sim.rng.nextFloat() * 0.55f
                            a.turnCooldown = 0.65f
                            pickWanderDirection(a, avoidBlockedDir = true)
                            a.walkTimer = 1.8f + sim.rng.nextFloat() * 2.0f
                        } else {
                            a.stuckPauseTimer = 0.45f
                            a.walkTimer = 0.55f
                        }
                    }
                }
                a.isMoving = movedAny
            }

            // Smooth archetype body pitch (Dolphin dive/surface pitch, Frog hop arc)
            val targetPitch = when {
                a.kind.bodyType == BodyType.SWIMMER -> (a.vy * 26f).coerceIn(-22f, 22f)
                a.kind.bodyType == BodyType.AMPHIBIAN && a.isAirborne -> (a.vy * 5f).coerceIn(-18f, 20f)
                else -> 0f
            }
            a.bodyPitchDeg += (targetPitch - a.bodyPitchDeg) * (dt * 8f).coerceAtMost(1f)
            if (a.y < -14f) it.remove()
        }
    }

    fun findAnimalInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): PassiveAnimalEntityState? {
        for (a in sim.animals) {
            val dims = AnimalDimensions.compute(a.kind, a.sizeScale, a.isBaby)
            val tx = a.x - ox; val ty = (a.y + dims.centerY) - oy; val tz = a.z - oz
            val dist = sqrt(tx * tx + ty * ty + tz * tz)
            if (dist < 4.0f) {
                val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
                if (dot > 0.78f || dist < 1.8f) return a
            }
        }
        return null
    }

    fun strikeAnimal(a: PassiveAnimalEntityState) {
        if (sim.attackCooldown > 0f) return
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val profile = com.example.game.core.CombatSkillResolver.meleeProfile(heldId, sim.skills)
        sim.attackCooldown = 0.34f * profile.cooldownMultiplier
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(heldId)
        val baseDmg = heldDef?.attackDamage ?: 2.5f
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            baseDmg, profile.damageMultiplier, profile.critChance, profile.critMultiplier, sim.rng
        )
        awardMeleeHitXp(profile, crit, a.x, a.y + animalHeight(a) * 0.6f, a.z)
        applyDamageToAnimal(a, dmg)
    }

    fun strikeZombie(z: com.example.game.core.ZombieEntityState) {
        if (sim.attackCooldown > 0f) return
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val profile = com.example.game.core.CombatSkillResolver.meleeProfile(heldId, sim.skills)
        val armMult = sim.cddaSurvival.armEfficiencyMultiplier()
        sim.attackCooldown = (0.34f * profile.cooldownMultiplier / armMult).coerceIn(0.18f, 0.75f)
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(heldId)
        val baseDmg = (heldDef?.attackDamage ?: 2.8f) * armMult
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            baseDmg, profile.damageMultiplier, profile.critChance, profile.critMultiplier, sim.rng
        )
        sim.cddaSurvival.addExertion(1.8f)
        sim.zombieAndStealthSystem.emitNoise(sim.playerX, sim.playerY, sim.playerZ, 26f)
        awardMeleeHitXp(profile, crit, z.x, z.y + 1.15f * z.variant.bodyScale, z.z)
        sim.zombieAndStealthSystem.damageZombie(
            z = z,
            damage = dmg,
            knockX = z.x - sim.playerX,
            knockZ = z.z - sim.playerZ,
            isCrit = crit,
        )
    }

    private fun awardMeleeHitXp(
        profile: com.example.game.core.MeleeCombatProfile,
        isCrit: Boolean,
        fx: Float,
        fy: Float,
        fz: Float,
    ) {
        sim.adjustSkillXp(com.example.game.core.SkillId.MELEE, profile.hitMeleeXp, announce = false)
        sim.adjustSkillXp(profile.weaponSkill, profile.hitWeaponXp, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.MELEE_FORM, 5, announce = false)
        if (isCrit) {
            sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.CRITICAL_STRIKES, 8, announce = false)
            sim.spawnBlockParticles(fx, fy, fz, TileId.SWATCH_GOLD, 6, 0.85f)
            sim.showToast("CRITICAL HIT!", 0xFFF59E0B)
        }
    }

    private fun awardRangedHitXp(p: Projectile) {
        if (p.sourceItemId == 0) return
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(p.sourceItemId, sim.skills)
        sim.adjustSkillXp(com.example.game.core.SkillId.MARKSMANSHIP, profile.hitMarksmanshipXp, announce = false)
        sim.adjustSkillXp(profile.weaponSkill, profile.hitWeaponXp, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.MARKSMANS_EYE, 5, announce = false)
        if (p.isCrit) {
            sim.spawnBlockParticles(p.x, p.y, p.z, TileId.SWATCH_GOLD, 6, 0.85f)
            sim.showToast("CRITICAL SHOT!", 0xFFF59E0B)
        }
    }

    fun applyDamageToAnimal(a: PassiveAnimalEntityState, dmg: Float) {
        a.hp -= dmg
        a.hitFlash = 1f
        sim.spawnBlockParticles(a.x, a.y + animalHeight(a) * 0.6f, a.z, a.kind.primaryTile, 6, 0f)
        if (a.hp <= 0f) {
            if (!a.isBaby) {
                if (!(a.kind == AnimalKind.SHEEP && a.isSheared)) {
                    sim.spawnLootDrop(a.x, a.y + 0.6f, a.z, a.kind.dropItemId, 1 + sim.rng.nextInt(2))
                }
                if (a.kind == AnimalKind.COW) sim.spawnLootDrop(a.x, a.y + 0.6f, a.z, ItemId.LEATHER, 1)
            }
            sim.redstoneAndUtilitySystem.pulseNearbySculk(a.x, a.y, a.z)
            sim.animals.remove(a)
            sim.saveDirty = true
        }
    }

    fun findBossInMeleeCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): ActiveBossState? {
        val b = sim.activeBoss ?: return null
        val tx = b.x - ox
        val ty = (b.y + 1.0f * b.def.scale) - oy
        val tz = b.z - oz
        val dist = sqrt(tx * tx + ty * ty + tz * tz)
        if (dist > 5.0f) return null
        val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
        return if (dot > 0.62f || dist < 2.2f) b else null
    }

    fun findDragonCrystalInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): EndCrystalState? {
        val d = sim.activeDragon ?: return null
        for (c in d.crystals) {
            if (!c.alive) continue
            val tx = c.x - ox; val ty = c.y - oy; val tz = c.z - oz
            val dist = sqrt(tx * tx + ty * ty + tz * tz)
            if (dist < 16f) {
                val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
                if (dot > 0.90f) return c
            }
        }
        return null
    }

    fun findDragonInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): ActiveDragonState? {
        val d = sim.activeDragon ?: return null
        val tx = d.x - ox; val ty = d.y - oy; val tz = d.z - oz
        val dist = sqrt(tx * tx + ty * ty + tz * tz)
        if (dist > 14f) return null
        val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
        return if (dot > 0.72f || dist < 4.5f) d else null
    }

    fun smashDragonCrystal(c: EndCrystalState) {
        c.alive = false
        sim.audio.playBreak(SoundKind.GLASS)
        sim.audio.playChest()
        sim.screenShake = 0.55f
        sim.spawnBlockParticles(c.x, c.y, c.z, TileId.SWATCH_VOID, 26, 1f)
        sim.activeDragon?.let {
            it.hp = (it.hp - 40f).coerceAtLeast(10f)
            it.hitFlash = 1f
        }
        sim.showToast(R.string.toast_crystal_shattered, 0xFFC084FC, fallback = "Void Crystal shattered! (-40 Dragon HP)")
    }

    fun strikeDragon(d: ActiveDragonState) {
        if (sim.attackCooldown > 0f) return
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val profile = com.example.game.core.CombatSkillResolver.meleeProfile(heldId, sim.skills)
        sim.attackCooldown = 0.34f * profile.cooldownMultiplier
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(heldId)
        val baseDmg = (heldDef?.attackDamage ?: 4f) * 1.45f
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            baseDmg, profile.damageMultiplier, profile.critChance, profile.critMultiplier, sim.rng
        )
        awardMeleeHitXp(profile, crit, d.x, d.y, d.z)
        applyDamageToDragon(d, dmg)
    }

    fun applyDamageToDragon(d: ActiveDragonState, dmg: Float) {
        d.hp -= dmg
        d.hitFlash = 1f
        sim.screenShake = 0.25f
        sim.spawnBlockParticles(d.x, d.y, d.z, TileId.DRAGON_SCALE, 10, 1f)
        if (d.hp <= 0f) {
            onDragonDefeated(d)
        }
    }

    private fun onDragonDefeated(d: ActiveDragonState) {
        sim.activeDragon = null
        sim.dragonDefeatedCount++
        val elapsed = (System.currentTimeMillis() - d.spawnTimeMs).coerceAtLeast(1000L)
        if (sim.dragonBestTimeMs == 0L || elapsed < sim.dragonBestTimeMs) sim.dragonBestTimeMs = elapsed
        sim.world.placeDragonEgg()
        sim.audio.playLevelUp()
        sim.audio.playUpgrade()
        sim.spawnBlockParticles(0.5f, 3.5f, 0.5f, TileId.DRAGON_EGG, 48, 1f)
        sim.addXp(650)
        sim.spawnLootDrop(sim.playerX, sim.playerY + 1.2f, sim.playerZ, ItemId.DRAGON_SCALE, 8)
        sim.spawnLootDrop(sim.playerX, sim.playerY + 1.2f, sim.playerZ, ItemId.MYTHRIL_INGOT, 10)
        sim.spawnLootDrop(sim.playerX, sim.playerY + 1.2f, sim.playerZ, ItemId.VOID_ELIXIR, 3)
        sim.showVictoryBanner = true
        sim.showToast(R.string.toast_dragon_slain, 0xFFFBBF24, fallback = "ENDER VOID DRAGON SLAIN! Egg monument raised!")
        sim.saveDirty = true
        sim.emitSaveSnapshot()
        sim.pushHudSnapshot()
    }

    fun updateDragon(dt: Float) {
        val d = sim.activeDragon ?: return
        d.wingPhase += dt * 4.8f
        if (d.hitFlash > 0f) d.hitFlash = (d.hitFlash - dt * 3.5f).coerceAtLeast(0f)

        val livingCrystals = d.crystals.count { it.alive }
        if (livingCrystals > 0) {
            d.hp = (d.hp + livingCrystals * 1.4f * dt).coerceAtMost(d.maxHp)
        }

        if (d.diving) {
            d.diveTimer -= dt
            val tx = sim.playerX - d.x; val ty = (sim.playerY + 2.2f) - d.y; val tz = sim.playerZ - d.z
            val dist = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.01f)
            d.x += (tx / dist) * 9.5f * dt
            d.y += (ty / dist) * 9.5f * dt
            d.z += (tz / dist) * 9.5f * dt
            d.yaw = Math.toDegrees(atan2(tx.toDouble(), (-tz).toDouble())).toFloat()
            if (dist < 2.2f) {
                sim.physicsSystem.damagePlayer(8.5f, threatX = d.x, threatZ = d.z, dodgeable = true)
                d.diving = false
            } else if (d.diveTimer <= 0f) {
                d.diving = false
            }
        } else {
            d.orbitAngle += dt * 0.65f
            val rad = 9.5f
            val tx = 0.5f + cos(d.orbitAngle) * rad
            val tz = sin(d.orbitAngle) * rad
            val ty = 5.4f + sin(d.orbitAngle * 2f) * 1.4f
            d.yaw = Math.toDegrees(atan2((tx - d.x).toDouble(), (-(tz - d.z)).toDouble())).toFloat()
            d.x += (tx - d.x) * (dt * 2.5f).coerceAtMost(1f)
            d.y += (ty - d.y) * (dt * 2.5f).coerceAtMost(1f)
            d.z += (tz - d.z) * (dt * 2.5f).coerceAtMost(1f)
        }

        d.attackTimer -= dt
        if (d.attackTimer <= 0f) {
            d.attackTimer = 3.2f
            if (sim.rng.nextFloat() < 0.42f) {
                d.diving = true
                d.diveTimer = 2.4f
            } else {
                val tx = sim.playerX - d.x; val ty = (sim.playerY + 1.0f) - d.y; val tz = sim.playerZ - d.z
                val dist = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.01f)
                sim.projectiles.add(Projectile(d.x, d.y, d.z, (tx / dist) * 8.4f, (ty / dist) * 8.4f, (tz / dist) * 8.4f, 6.5f, 3.8f, TileId.SWATCH_VOID))
            }
        }
    }

    fun strikeBoss(boss: ActiveBossState) {
        if (sim.attackCooldown > 0f) return
        val heldId = sim.slots[sim.selectedHotbarIndex].itemId
        val profile = com.example.game.core.CombatSkillResolver.meleeProfile(heldId, sim.skills)
        sim.attackCooldown = 0.34f * profile.cooldownMultiplier
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(heldId)
        val baseDmg = heldDef?.attackDamage ?: 2.5f
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            baseDmg, profile.damageMultiplier, profile.critChance, profile.critMultiplier, sim.rng
        )
        val kx = boss.x - sim.playerX
        val kz = boss.z - sim.playerZ
        val kl = sqrt(kx * kx + kz * kz).coerceAtLeast(0.01f)
        boss.x += (kx / kl) * 0.45f
        boss.z += (kz / kl) * 0.45f
        awardMeleeHitXp(profile, crit, boss.x, boss.y + 1.2f * boss.def.scale, boss.z)
        applyDamageToBoss(boss, dmg)
    }

    fun applyDamageToBoss(boss: ActiveBossState, dmg: Float) {
        boss.hp -= dmg
        boss.hitFlash = 1f
        sim.screenShake = 0.22f
        sim.spawnBlockParticles(boss.x, boss.y + 1.2f * boss.def.scale, boss.z, boss.def.accentTile, 10, 1f)
        if (boss.hp <= 0f) {
            onBossDefeated(boss)
        }
    }

    private fun onBossDefeated(boss: ActiveBossState) {
        sim.activeBoss = null
        sim.audio.playLevelUp()
        sim.audio.playChest()
        sim.spawnBlockParticles(boss.x, boss.y + 1.2f, boss.z, TileId.SWATCH_GOLD, 36, 1f)
        sim.addXp(boss.def.rewardXp)
        for (reward in boss.def.rewardItems) {
            sim.spawnLootDrop(boss.x, boss.y + 1.0f, boss.z, reward.itemId, reward.count)
        }
        val elapsed = (System.currentTimeMillis() - boss.spawnTimeMs).coerceAtLeast(500L)
        val prev = sim.bossProgress[boss.def.id]
        sim.bossProgress[boss.def.id] = prev.copy(
            defeatCount = prev.defeatCount + 1,
            bestKillTimeMs = if (prev.bestKillTimeMs == 0L) elapsed else minOf(prev.bestKillTimeMs, elapsed),
            trophyUnlocked = true,
        )
        sim.redstoneAndUtilitySystem.pulseNearbySculk(boss.x, boss.y, boss.z)
        sim.showToast(R.string.toast_boss_defeated, 0xFFFBBF24, boss.def.name, fallback = "${boss.def.name} DEFEATED! Trophy earned!")
        sim.saveDirty = true
        sim.emitSaveSnapshot()
        sim.pushHudSnapshot()
    }

    fun updateBoss(dt: Float) {
        val boss = sim.activeBoss ?: return
        if (boss.hitFlash > 0f) boss.hitFlash = (boss.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (boss.swingAnim > 0f) boss.swingAnim = (boss.swingAnim - dt * 3f).coerceAtLeast(0f)

        val dx = sim.playerX - boss.x
        val dz = sim.playerZ - boss.z
        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        boss.yaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()

        if (dist > 2.2f) {
            val spd = boss.def.moveSpeed
            boss.x = (boss.x + (dx / dist) * spd * dt).coerceIn(-12f, 12f)
            boss.z = (boss.z + (dz / dist) * spd * dt).coerceIn(-17f, 10f)
            boss.walkAnim += dt * 5.2f
        }
        val targetY = maxOf(sim.playerY, 0.9f) + if (boss.def.attackKind == BossAttackKind.VOLLEY) 0.8f else 0.0f
        boss.y += (targetY - boss.y) * (dt * 2.4f).coerceAtMost(1f)

        boss.attackTimer -= dt
        if (boss.attackTimer <= 0f) {
            boss.swingAnim = 1f
            when (boss.def.attackKind) {
                BossAttackKind.SLAM -> {
                    boss.attackTimer = 2.9f
                    sim.shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.8f, 6.2f, boss.def.damage, false, 0.35f, 0.9f, 0.55f))
                }
                BossAttackKind.CHARGE -> {
                    boss.attackTimer = 2.4f
                    boss.x = (boss.x + (dx / dist) * 2.5f).coerceIn(-12f, 12f)
                    boss.z = (boss.z + (dz / dist) * 2.5f).coerceIn(-17f, 10f)
                    if (dist < 4.2f) sim.physicsSystem.damagePlayer(boss.def.damage, threatX = boss.x, threatZ = boss.z, dodgeable = true)
                }
                BossAttackKind.VOLLEY -> {
                    boss.attackTimer = 2.5f
                    val dirX = dx / dist; val dirZ = dz / dist
                    for (angle in listOf(-0.22f, 0f, 0.22f)) {
                        val ca = cos(angle); val sa = sin(angle)
                        val vx = (dirX * ca - dirZ * sa) * 6.8f
                        val vz = (dirX * sa + dirZ * ca) * 6.8f
                        sim.projectiles.add(Projectile(boss.x, boss.y + 1.4f, boss.z, vx, -0.3f, vz, boss.def.damage * 0.75f, 3.0f, boss.def.accentTile))
                    }
                }
                BossAttackKind.FLAME_RING -> {
                    boss.attackTimer = 2.3f
                    sim.shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.8f, 7.2f, boss.def.damage, false, 1.0f, 0.45f, 0.12f))
                }
                BossAttackKind.TELEPORT_BARRAGE -> {
                    boss.attackTimer = 2.2f
                    val ang = sim.rng.nextFloat() * 2f * PI.toFloat()
                    boss.x = (sim.playerX + cos(ang) * 4.5f).coerceIn(-11f, 11f)
                    boss.z = (sim.playerZ + sin(ang) * 4.5f).coerceIn(-15f, 9f)
                    val ndx = sim.playerX - boss.x; val ndz = sim.playerZ - boss.z
                    val nd = sqrt(ndx * ndx + ndz * ndz).coerceAtLeast(0.01f)
                    sim.projectiles.add(Projectile(boss.x, boss.y + 1.6f, boss.z, (ndx / nd) * 8.2f, -0.4f, (ndz / nd) * 8.2f, boss.def.damage * 0.8f, 3.0f, boss.def.accentTile))
                    sim.shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.6f, 5.2f, boss.def.damage * 0.75f, false, 0.75f, 0.35f, 1.0f))
                }
            }
        }
    }

    fun updateProjectilesAndShockwaves(dt: Float) {
        val pit = sim.projectiles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            if (p.gravity != 0f) p.vy -= p.gravity * dt
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            p.life -= dt
            if (dt > 0f) {
                p.trailSampleAccum += dt
                if (p.trailSampleAccum >= Projectile.TRAIL_SAMPLE_INTERVAL) {
                    p.trailSampleAccum %= Projectile.TRAIL_SAMPLE_INTERVAL
                    p.recordTrailPoint(p.x, p.y, p.z)
                }
            }

            if (p.fromPlayer) {
                if (p.kind == ProjectileKind.GRENADE) {
                    p.fuseTimer -= dt
                    if (p.fuseTimer <= 0f) {
                        sim.scavengerItemsHandler.detonateGrenade(p)
                        pit.remove()
                        continue
                    }
                    val bx = floor(p.x).toInt()
                    val by = floor(p.y).toInt()
                    val bz = floor(p.z).toInt()
                    if (sim.world.inBounds(bx, by, bz) && BlockRegistry.isSolid(sim.world.getBlock(bx, by, bz))) {
                        if (p.bouncesLeft > 0) {
                            p.bouncesLeft--
                            p.y = by + 1.08f
                            p.vy = kotlin.math.abs(p.vy) * 0.45f
                            p.vx *= 0.62f
                            p.vz *= 0.62f
                            sim.spawnBlockParticles(p.x, p.y, p.z, TileId.MAT_OLIVE_DRAB, 2, 0f)
                        } else {
                            sim.scavengerItemsHandler.detonateGrenade(p)
                            pit.remove()
                            continue
                        }
                    }
                    // Impact-detonating 40mm grenades (bouncesLeft == 0) explode immediately on hitting entities
                    if (p.bouncesLeft == 0) {
                        val hitEntity = sim.animals.any { a ->
                            val adx = p.x - a.x; val ady = p.y - (a.y + 0.6f); val adz = p.z - a.z
                            adx * adx + ady * ady + adz * adz < 1.15f
                        } || sim.zombieAndStealthSystem.zombies.any { z ->
                            val zdx = p.x - z.x; val zdy = p.y - (z.y + 0.95f * z.variant.bodyScale); val zdz = p.z - z.z
                            val hr = 0.85f * z.variant.widthScale
                            zdx * zdx + zdz * zdz < hr * hr && abs(zdy) < 1.15f * z.variant.bodyScale
                        } || sim.activeBoss?.let { b ->
                            val bdx = p.x - b.x; val bdy = p.y - (b.y + 1.0f * b.def.scale); val bdz = p.z - b.z
                            val hr = 1.45f * b.def.scale
                            bdx * bdx + bdy * bdy + bdz * bdz < hr * hr
                        } == true || sim.activeDragon?.let { d ->
                            val ddx = p.x - d.x; val ddy = p.y - d.y; val ddz = p.z - d.z
                            ddx * ddx + ddy * ddy + ddz * ddz < 5.5f
                        } == true
                        if (hitEntity) {
                            awardRangedHitXp(p)
                            sim.scavengerItemsHandler.detonateGrenade(p)
                            pit.remove()
                            continue
                        }
                    }
                    if (p.life <= 0f) {
                        sim.scavengerItemsHandler.detonateGrenade(p)
                        pit.remove()
                    }
                    continue
                }
                val bx = floor(p.x).toInt()
                val by = floor(p.y).toInt()
                val bz = floor(p.z).toInt()
                if (sim.world.inBounds(bx, by, bz) && BlockRegistry.isSolid(sim.world.getBlock(bx, by, bz))) {
                    val isFirearmShot = p.kind == ProjectileKind.BULLET || p.kind == ProjectileKind.PELLET
                    if (!isFirearmShot || !sim.blockDamageSystem.applyProjectileHitToGlass(bx, by, bz, p.damage)) {
                        sim.spawnBlockParticles(p.x, p.y, p.z, p.tileId, 4, 0f)
                    }
                    pit.remove()
                    continue
                }
                val boss = sim.activeBoss
                if (boss != null) {
                    val bdx = p.x - boss.x
                    val bdy = p.y - (boss.y + 1.0f * boss.def.scale)
                    val bdz = p.z - boss.z
                    val hitR = 1.25f * boss.def.scale
                    if (bdx * bdx + bdy * bdy + bdz * bdz < hitR * hitR) {
                        val dmg = if (p.isSnowball) {
                            val kl = sqrt(p.vx * p.vx + p.vz * p.vz).coerceAtLeast(0.01f)
                            boss.x += (p.vx / kl) * 0.7f
                            boss.z += (p.vz / kl) * 0.7f
                            sim.spawnBlockParticles(p.x, p.y, p.z, TileId.SNOW, 8, 0.2f)
                            if (boss.def.id == 3) 6.0f else 1.5f
                        } else p.damage
                        if (!p.isSnowball) awardRangedHitXp(p)
                        applyDamageToBoss(boss, dmg)
                        pit.remove()
                        continue
                    }
                }
                val dragon = sim.activeDragon
                if (dragon != null) {
                    val crystal = dragon.crystals.firstOrNull { c ->
                        if (!c.alive) return@firstOrNull false
                        val cdx = p.x - c.x; val cdy = p.y - c.y; val cdz = p.z - c.z
                        cdx * cdx + cdy * cdy + cdz * cdz < 1.32f
                    }
                    if (crystal != null) {
                        smashDragonCrystal(crystal)
                        pit.remove()
                        continue
                    }
                    val ddx = p.x - dragon.x; val ddy = p.y - dragon.y; val ddz = p.z - dragon.z
                    if (ddx * ddx + ddy * ddy + ddz * ddz < 4.84f) {
                        val dmg = if (p.isSnowball) {
                            sim.spawnBlockParticles(p.x, p.y, p.z, TileId.ICE, 10, 0.4f)
                            4.5f
                        } else p.damage
                        if (!p.isSnowball) awardRangedHitXp(p)
                        applyDamageToDragon(dragon, dmg)
                        pit.remove()
                        continue
                    }
                }
                val hitZombie = sim.zombieAndStealthSystem.zombies.firstOrNull { z ->
                    val zdx = p.x - z.x
                    val zdy = p.y - (z.y + 0.95f * z.variant.bodyScale)
                    val zdz = p.z - z.z
                    val hr = 0.62f * z.variant.widthScale
                    zdx * zdx + zdz * zdz < hr * hr && abs(zdy) < 1.05f * z.variant.bodyScale
                }
                if (hitZombie != null) {
                    if (!p.isSnowball) awardRangedHitXp(p)
                    sim.zombieAndStealthSystem.damageZombie(
                        z = hitZombie,
                        damage = if (p.isSnowball) 1.0f else p.damage,
                        knockX = p.vx,
                        knockZ = p.vz,
                        isCrit = p.isCrit,
                    )
                    pit.remove()
                    continue
                }
                val hitAnimal = sim.animals.firstOrNull { a ->
                    val adx = p.x - a.x; val ady = p.y - (a.y + 0.6f); val adz = p.z - a.z
                    adx * adx + ady * ady + adz * adz < 0.72f
                }
                if (hitAnimal != null) {
                    if (p.isSnowball) {
                        sim.spawnBlockParticles(p.x, p.y, p.z, TileId.SNOW, 6, 0f)
                        applyDamageToAnimal(hitAnimal, 1.0f)
                    } else {
                        awardRangedHitXp(p)
                        applyDamageToAnimal(hitAnimal, p.damage)
                    }
                    pit.remove()
                    continue
                }
                if (p.life <= 0f) {
                    pit.remove()
                }
                continue
            }

            val d = sqrt((p.x - sim.playerX) * (p.x - sim.playerX) + (p.z - sim.playerZ) * (p.z - sim.playerZ))
            if (d < 0.78f && abs(p.y - (sim.playerY + 1.0f)) < 1.2f) {
                if (p.tileId == TileId.SWATCH_FIRE) {
                    sim.burnTimer = maxOf(sim.burnTimer, 4.5f)
                } else {
                    sim.poisonTimer = maxOf(sim.poisonTimer, 5.0f)
                }
                sim.physicsSystem.damagePlayer(p.damage, threatX = p.x, threatZ = p.z, dodgeable = true)
                pit.remove()
            } else if (p.life <= 0f) {
                pit.remove()
            }
        }

        val sit = sim.shockwaves.iterator()
        while (sit.hasNext()) {
            val s = sit.next()
            s.radius += dt * 7.2f
            if (!s.hitPlayer) {
                val d = sqrt((sim.playerX - s.x) * (sim.playerX - s.x) + (sim.playerZ - s.z) * (sim.playerZ - s.z))
                if (abs(d - s.radius) < 0.75f && sim.playerY < 2.1f) {
                    s.hitPlayer = true
                    sim.slowTimer = maxOf(sim.slowTimer, 4.0f)
                    sim.physicsSystem.damagePlayer(s.damage, threatX = s.x, threatZ = s.z, dodgeable = true)
                }
            }
            if (s.radius >= s.maxRadius) sit.remove()
        }
    }
}
