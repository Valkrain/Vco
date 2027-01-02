package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.InventoryOps
import com.example.game.core.ItemCategory
import com.example.game.core.ItemRegistry
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Owns player AABB movement, crouching/sneak edge-clamping, swimming, environmental hazards,
 * timed status debuffs (Burn, Poison, Slowness), damage mitigation, hunger regen, and void/death respawn.
 */
internal class PlayerPhysicsSystem(private val sim: GameSimulation) {
    private var burnTickAccum = 0f
    private var poisonTickAccum = 0f
    private var hungerTimer = 0f
    private var sludgeExposureAccum = 0f
    private var fallStartY: Float? = null

    fun clearStatusEffects() {
        sim.burnTimer = 0f
        sim.poisonTimer = 0f
        sim.slowTimer = 0f
        burnTickAccum = 0f
        poisonTickAccum = 0f
        sludgeExposureAccum = 0f
    }

    fun resetTimers() {
        burnTickAccum = 0f
        poisonTickAccum = 0f
        hungerTimer = 0f
        sludgeExposureAccum = 0f
        fallStartY = null
    }

    fun updatePlayerPhysics(dt: Float) {
        val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        val mx = sim.input.moveX
        val my = sim.input.moveY
        val stickMag = sqrt(mx * mx + my * my)
        if (stickMag > 0.12f && sim.peekDirLabel != null) {
            sim.furnitureSystem.cancelPeek(silent = true)
        }
        val runningNow = sim.input.isRunning && !sim.input.isSneaking && !sim.input.isSprinting
        val sprintingNow = sim.input.isSprinting && !sim.input.isSneaking

        val feetBlock = sim.world.getBlock(floor(sim.playerX).toInt(), floor(sim.playerY + 0.15f).toInt(), floor(sim.playerZ).toInt())
        val bodyBlock = sim.world.getBlock(floor(sim.playerX).toInt(), floor(sim.playerY + 0.9f).toInt(), floor(sim.playerZ).toInt())
        val belowFeetBlock = sim.world.getBlock(floor(sim.playerX).toInt(), floor(sim.playerY - 0.12f).toInt(), floor(sim.playerZ).toInt())
        val isCdda = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        if (isCdda && sim.isGrippingLadder) {
            val reachable = com.example.game.core.CddaTraversalRules.findReachableLadder(
                sim.world, sim.playerX, sim.playerY, sim.playerZ, sim::isBlockSolidForMovement,
            )
            if (reachable == null) {
                sim.isGrippingLadder = false
                sim.grippedLadderCoord = null
                sim.input.ladderClimbUpHeld = false
                sim.input.ladderClimbDownHeld = false
            } else {
                sim.grippedLadderCoord = com.example.game.core.ContainerCoord(reachable.first, reachable.second, reachable.third)
            }
        }
        val onLadder = if (isCdda) sim.isGrippingLadder else (feetBlock == BlockId.LADDER || bodyBlock == BlockId.LADDER)
        val prevInWater = sim.inWaterNow
        sim.inWaterNow = isPlayerInWater(sim.playerX, sim.playerY, sim.playerZ)
        if (!prevInWater && sim.inWaterNow) {
            if (sim.velY < -3.2f) sim.velY = (sim.velY * 0.30f).coerceAtLeast(-3.2f)
            sim.velX *= 0.65f
            sim.velZ *= 0.65f
            fallStartY = null
        }
        if (sim.inWaterNow && sim.burnTimer > 0f) {
            sim.burnTimer = 0f
            burnTickAccum = 0f
        }
        if (feetBlock == BlockId.LAVA || bodyBlock == BlockId.LAVA) {
            sim.burnTimer = maxOf(sim.burnTimer, 6.0f)
            if (sim.invulnTimer <= 0f) {
                val leg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                damagePlayer(2.5f, canKill = true, forcedLimb = leg)
                sim.invulnTimer = 0.75f
            }
        } else if (feetBlock == BlockId.FIRE || bodyBlock == BlockId.FIRE) {
            sim.burnTimer = maxOf(sim.burnTimer, 4.0f)
            if (sim.invulnTimer <= 0f) {
                val leg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                damagePlayer(1.5f, canKill = false, forcedLimb = leg)
                sim.invulnTimer = 0.85f
            }
        } else if (sim.onGround && belowFeetBlock == BlockId.MAGMA && !sim.input.isSneaking) {
            sim.burnTimer = maxOf(sim.burnTimer, 1.8f)
            if (sim.invulnTimer <= 0f) {
                val leg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                damagePlayer(1.0f, canKill = true, forcedLimb = leg)
                sim.invulnTimer = 0.9f
            }
        } else if (isTouchingCactus(sim.playerX, sim.playerY, sim.playerZ)) {
            sim.poisonTimer = maxOf(sim.poisonTimer, 5.0f)
            if (sim.invulnTimer <= 0f) {
                damagePlayer(1.5f, canKill = false)
                sim.invulnTimer = 0.7f
            }
        }
        if (belowFeetBlock == BlockId.SOUL_SAND && sim.onGround) {
            sim.slowTimer = maxOf(sim.slowTimer, 1.2f)
        }
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val railX = floor(sim.playerX).toInt()
            val railY = com.example.game.core.CddaPowerGridManager.thirdRailTileY(sim.playerY)
            val railZ = floor(sim.playerZ).toInt()
            val railFeetBlock = sim.world.getBlock(railX, railY, railZ)
            val onThirdRail = com.example.game.core.CddaPowerGridManager.isSteppingOnThirdRail(
                blockAtFeet = railFeetBlock,
                entityY = sim.playerY,
                onGround = sim.onGround,
            ) && sim.cddaPowerGrid.isThirdRailLiveAt(railX, railY, railZ)
            val onChemSpill = feetBlock == BlockId.CHEMICAL_SPILL || belowFeetBlock == BlockId.CHEMICAL_SPILL
            val onSludge = feetBlock == BlockId.MURKY_SLUDGE || belowFeetBlock == BlockId.MURKY_SLUDGE
            when {
                onThirdRail -> {
                    sim.slowTimer = maxOf(sim.slowTimer, 1.5f)
                    if (sim.invulnTimer <= 0f) {
                        sim.velY = maxOf(sim.velY, 3.2f)
                        val leg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                        damagePlayer(3.5f, canKill = true, forcedLimb = leg)
                        sim.invulnTimer = 0.75f
                        sim.spawnBlockParticles(sim.playerX, sim.playerY + 0.15f, sim.playerZ, com.example.game.core.TileId.SWATCH_DIAMOND, 6, 0.7f)
                        sim.spawnBlockParticles(sim.playerX, sim.playerY + 0.15f, sim.playerZ, com.example.game.core.TileId.SWATCH_GOLD, 4, 0.7f)
                        sim.showToast("Shocked by electrified Third Rail!", 0xFFF59E0B)
                    }
                }
                onChemSpill -> {
                    sim.poisonTimer = maxOf(sim.poisonTimer, 6.0f)
                    if (sim.invulnTimer <= 0f) {
                        val leg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                        damagePlayer(1.5f, canKill = true, forcedLimb = leg)
                        sim.invulnTimer = 0.90f
                        sim.showToast("Chemical burn from toxic spill!", 0xFF34D399)
                    }
                }
                onSludge -> {
                    sim.slowTimer = maxOf(sim.slowTimer, 1.6f)
                    sludgeExposureAccum += dt
                    if (sludgeExposureAccum >= 2.6f) {
                        sludgeExposureAccum = 0f
                        sim.poisonTimer = maxOf(sim.poisonTimer, 3.0f)
                        sim.showToast("Toxic sewer sludge is slowing & poisoning you!", 0xFF84CC16)
                    }
                }
                else -> sludgeExposureAccum = 0f
            }
            if (BlockId.isCddaTrap(feetBlock) && sim.invulnTimer <= 0f) {
                val tx = kotlin.math.floor(sim.playerX).toInt()
                val ty = kotlin.math.floor(sim.playerY).toInt()
                val tz = kotlin.math.floor(sim.playerZ).toInt()
                val triggered = sim.cddaTraps.triggerHostileForPlayer(tx, ty, tz, feetBlock)
                if (triggered != null) {
                    val leg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                    if (triggered.slowSeconds > 0f) sim.slowTimer = maxOf(sim.slowTimer, triggered.slowSeconds)
                    if (triggered.damage > 0f) {
                        damagePlayer(triggered.damage * 0.45f, canKill = true, forcedLimb = leg)
                        sim.cddaSurvival.pain = (sim.cddaSurvival.pain + triggered.damage * 0.4f)
                            .coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_PAIN)
                        if (triggered.bleedLevel > 0) {
                            sim.cddaSurvival.applyLimbDamage(
                                rawDamage = 0.5f,
                                rng = sim.rng,
                                forcedLimb = leg,
                                bleedChance = 1f,
                                heavyBleedChance = if (triggered.bleedLevel >= 3) 0.85f else 0.15f,
                                deepBiteChance = 0f,
                            )
                        }
                    } else {
                        sim.audio.playLeverClick()
                    }
                    sim.zombieAndStealthSystem.emitNoise(tx + 0.5f, ty + 0.25f, tz + 0.5f, triggered.noiseRadius * 3f)
                    sim.spawnBlockParticles(tx + 0.5f, ty + 0.25f, tz + 0.5f, BlockRegistry.get(feetBlock).sideTile, 8, 0f)
                    if (triggered.consumed && sim.world.inBounds(tx, ty, tz)) {
                        sim.world.setBlock(tx, ty, tz, BlockId.AIR)
                    }
                    sim.invulnTimer = 0.9f
                    sim.showToast(triggered.logMessage, if (triggered.damage > 0f) 0xFFEF4444 else 0xFFF59E0B)
                    sim.saveDirty = true
                }
            }
        } else {
            sludgeExposureAccum = 0f
        }

        val iceBoost = when (belowFeetBlock) {
            BlockId.BLUE_ICE -> 1.25f
            BlockId.PACKED_ICE -> 1.15f
            BlockId.ICE -> 1.08f
            else -> 1.0f
        }
        val slowMult = if (sim.slowTimer > 0f) 0.65f else 1.0f
        val moveSpeed = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val ath = com.example.game.core.AthleticsModifiers.from(sim.skills)
            val moving = stickMag > 0.03f
            val mode = when {
                sim.input.isSneaking -> com.example.game.core.CddaMoveMode.CROUCH
                sim.input.isSprinting -> {
                    if (sim.stamina > 0.5f) {
                        com.example.game.core.CddaMoveMode.SPRINT
                    } else {
                        if (moving) sim.input.isSprinting = false
                        com.example.game.core.CddaMoveMode.WALK
                    }
                }
                sim.input.isRunning -> {
                    if (sim.stamina > 0.5f) {
                        com.example.game.core.CddaMoveMode.RUN
                    } else {
                        if (moving) sim.input.isRunning = false
                        com.example.game.core.CddaMoveMode.WALK
                    }
                }
                else -> com.example.game.core.CddaMoveMode.WALK
            }
            val enc = sim.cddaEncumbrance
            val baseDelta = if (moving) {
                mode.staminaDeltaPerSec
            } else {
                com.example.game.core.CddaMovementAndTime.IDLE_STAMINA_REGEN_PER_SEC
            }
            val rawStaminaDelta = if (baseDelta < 0f) {
                baseDelta * ath.sprintDrainMultiplier * enc.staminaDrainMultiplier
            } else {
                baseDelta * ath.staminaRegenMultiplier * enc.staminaRegenMultiplier * sim.effectiveStats.staminaRegenMultiplier
            }
            val isFastGait = mode == com.example.game.core.CddaMoveMode.RUN || mode == com.example.game.core.CddaMoveMode.SPRINT
            val overburdenWalkDrain = if (enc.overburdened && moving && !isFastGait) {
                enc.overburdenedWalkDrainPerSec
            } else 0f
            sim.stamina = (sim.stamina + (rawStaminaDelta - overburdenWalkDrain) * dt).coerceIn(0f, sim.maxStamina)
            val xpDt = if (mode == com.example.game.core.CddaMoveMode.SPRINT) dt * 1.5f else dt
            sim.recordAthleticsActivity(
                dt = xpDt,
                sprinting = isFastGait && moving,
                swimming = sim.inWaterNow && moving,
                jumped = false,
            )
            sim.refreshCddaMovementStats(modeOverride = mode)
            val mult = com.example.game.core.CddaMovementAndTime.movementSpeedMultiplier(
                speed = sim.cddaSpeed,
                moveCost = sim.currentMoveCost,
            )
            com.example.game.core.CddaMovementAndTime.BASE_WALK_SPEED_MPS * mult * iceBoost
        } else {
            val leftLeg = sim.cddaSurvival.limb(com.example.game.core.LimbZone.LEFT_LEG)
            val rightLeg = sim.cddaSurvival.limb(com.example.game.core.LimbZone.RIGHT_LEG)
            var legMult = 1.0f
            for (leg in listOf(leftLeg, rightLeg)) {
                if (leg.isBroken) legMult -= 0.22f
                else if (leg.ratio < 0.65f) legMult -= 0.10f
            }
            val safeLegMult = legMult.coerceIn(0.55f, 1.0f)
            when {
                sim.inWaterNow -> when {
                    sim.input.isSneaking -> 1.75f
                    sprintingNow -> 3.15f
                    runningNow -> 2.65f
                    else -> 2.15f
                }
                sim.input.isSneaking -> 2.55f
                sprintingNow -> 7.85f * iceBoost
                runningNow -> 6.50f * iceBoost
                else -> 4.9f * iceBoost
            } * slowMult * safeLegMult
        }
        val climbingFenceNow = sim.isClimbingFence()
        val ladderMoveScale = if (isCdda && onLadder) 0.52f else 1.0f
        val haulingScale = if (isCdda && sim.cddaButchery.isDragging()) 0.56f else 1.0f
        val grabScale = if (isCdda) sim.furnitureSystem.furnitureMoveSpeedScale() else 1.0f
        val mountScale = if (isCdda) sim.cddaLivestock.rideSpeedMultiplier() else 1.0f
        val targetVx = if (climbingFenceNow) 0f else (fwdX * my + rightX * mx) * moveSpeed * ladderMoveScale * haulingScale * grabScale * mountScale
        val targetVz = if (climbingFenceNow) 0f else (fwdZ * my + rightZ * mx) * moveSpeed * ladderMoveScale * haulingScale * grabScale * mountScale
        val accel = when {
            sim.inWaterNow -> 6.5f
            onLadder -> 14f
            sim.onGround && belowFeetBlock == BlockId.BLUE_ICE -> 2.4f
            sim.onGround && belowFeetBlock == BlockId.PACKED_ICE -> 3.6f
            sim.onGround && belowFeetBlock == BlockId.ICE -> 5.0f
            sim.onGround -> 16f
            else -> 7.5f
        }
        sim.velX += (targetVx - sim.velX) * (dt * accel).coerceAtMost(1f)
        sim.velZ += (targetVz - sim.velZ) * (dt * accel).coerceAtMost(1f)
        if (targetVx == 0f && abs(sim.velX) < 0.002f) sim.velX = 0f
        if (targetVz == 0f && abs(sim.velZ) < 0.002f) sim.velZ = 0f

        if (sim.input.jumpQueued) {
            if (!climbingFenceNow && !(isCdda && onLadder)) {
                sim.jumpBuffer = 0.14f
            }
            sim.input.jumpQueued = false
        }

        val grippedAnchor = if (isCdda && onLadder) sim.grippedLadderCoord else null
        var cddaLadderTopExit: com.example.game.core.CddaTraversalRules.LadderTopExit? = null
        var cddaLadderMaxClimbY = Float.POSITIVE_INFINITY
        if (grippedAnchor != null) {
            val topLadderY = com.example.game.core.CddaTraversalRules.findTopOfLadderColumn(
                sim.world, grippedAnchor.x, grippedAnchor.y, grippedAnchor.z,
            )
            val preferDirX = if (stickMag > 0.15f) (fwdX * my + rightX * mx) else fwdX
            val preferDirZ = if (stickMag > 0.15f) (fwdZ * my + rightZ * mx) else fwdZ
            cddaLadderTopExit = com.example.game.core.CddaTraversalRules.findLadderTopExit(
                world = sim.world,
                isSolidForMovement = sim::isBlockSolidForMovement,
                supportTopAt = ::supportTopForBlock,
                collidesPlayerAt = { tx, ty, tz -> collidesPlayer(tx, ty, tz) },
                ladderX = grippedAnchor.x,
                topLadderY = topLadderY,
                ladderZ = grippedAnchor.z,
                preferDirX = preferDirX,
                preferDirZ = preferDirZ,
            )
            cddaLadderMaxClimbY = cddaLadderTopExit?.destY ?: (topLadderY + 1.0f)
        }

        if (onLadder) {
            fallStartY = null
            sim.jumpBuffer = 0f
            if (isCdda) {
                val upHeld = sim.input.ladderClimbUpHeld
                val downHeld = sim.input.ladderClimbDownHeld
                val atClimbCeiling = sim.playerY >= cddaLadderMaxClimbY - 0.01f
                sim.velY = when {
                    upHeld && !atClimbCeiling -> 3.2f
                    downHeld -> -3.0f
                    else -> 0f
                }
                if (sim.velY != 0f) {
                    val encMult = sim.cddaEncumbrance.staminaDrainMultiplier
                    sim.stamina = (sim.stamina - 2.4f * encMult * dt).coerceAtLeast(0f)
                    sim.recordAthleticsActivity(dt = dt * 0.65f, sprinting = false, swimming = false, jumped = false)
                }
                // Gently center onto the ladder column while climbing straight up so shaft/hatch rims don't snag
                if (upHeld && stickMag <= 0.08f && grippedAnchor != null) {
                    val cx = grippedAnchor.x + 0.5f
                    val cz = grippedAnchor.z + 0.5f
                    val blend = (dt * 6f).coerceAtMost(1f)
                    val nx = sim.playerX + (cx - sim.playerX) * blend
                    val nz = sim.playerZ + (cz - sim.playerZ) * blend
                    if (!collidesPlayer(nx, sim.playerY, nz)) {
                        sim.playerX = nx
                        sim.playerZ = nz
                    }
                }
            } else {
                sim.velY = when {
                    sim.input.jumpHeld || sim.input.moveY > 0.25f -> 3.6f
                    sim.input.isSneaking || sim.input.moveY < -0.25f -> -3.4f
                    else -> 0f
                }
            }
            sim.onGround = false
        } else if (sim.inWaterNow) {
            fallStartY = null
            val upperInWater = isUpperBodyInWater(sim.playerX, sim.playerY, sim.playerZ)
            val isCddaWater = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
            val athLevel = if (isCddaWater) sim.skills.getLevel(com.example.game.core.SkillId.ATHLETICS) else 0
            val totalLimbEnc = if (isCddaWater) {
                sim.cddaEncumbrance.head.total +
                    sim.cddaEncumbrance.torso.total +
                    sim.cddaEncumbrance.legs.total +
                    sim.cddaEncumbrance.feet.total
            } else 0
            val carriedWt = if (isCddaWater) sim.cddaEncumbrance.carriedWeightGrams else 0
            sim.maxBreathSeconds = com.example.game.core.CddaSwimmingRules.maxBreathSeconds(
                athleticsLevel = athLevel,
                cardio = sim.cddaSurvival.cardio,
            )
            sim.isSinking = isCddaWater && com.example.game.core.CddaSwimmingRules.isSinking(
                carriedWeightGrams = carriedWt,
                limbEncumbranceTotal = totalLimbEnc,
                athleticsLevel = athLevel,
            )
            val swimSpeedMult = if (isCddaWater) {
                com.example.game.core.CddaSwimmingRules.swimSpeedMultiplier(carriedWt, totalLimbEnc, athLevel)
            } else 1f
            val targetVy = when {
                sim.input.jumpHeld -> {
                    if (sim.isDiving && !upperInWater) sim.isDiving = false
                    (if (upperInWater) 4.2f else 4.8f) * swimSpeedMult.coerceIn(0.55f, 1.35f)
                }
                sim.input.isSneaking || sim.isDiving -> -2.8f * (if (sim.isSinking) 1.3f else 1f)
                sim.isSinking -> -1.9f
                else -> 0f
            }
            sim.velY += (targetVy - sim.velY) * (dt * 8.5f).coerceAtMost(1f)
            if (isCddaWater) {
                val headSubmerged = upperInWater || sim.isDiving
                if (headSubmerged) {
                    sim.breathSeconds = (sim.breathSeconds - dt).coerceAtLeast(0f)
                    if (sim.isDiving) {
                        sim.recordAthleticsActivity(dt = dt * 0.65f, sprinting = false, swimming = true, jumped = false)
                    }
                    if (sim.breathSeconds <= 0f) {
                        val drownDmg = com.example.game.core.CddaSwimmingRules.DROWNING_HP_PER_SEC * dt
                        sim.cddaSurvival.applyLimbDamage(
                            rawDamage = drownDmg,
                            rng = sim.rng,
                            forcedLimb = com.example.game.core.LimbZone.TORSO,
                            bleedChance = 0f,
                            heavyBleedChance = 0f,
                            deepBiteChance = 0f,
                            armorDefense = 0f,
                            arterialChance = 0f,
                        )
                        sim.syncScalarHealthFromLimbs()
                    }
                } else {
                    sim.breathSeconds = (sim.breathSeconds + dt * 5.2f).coerceAtMost(sim.maxBreathSeconds)
                }
            }
            sim.onGround = false
        } else {
            if (sim.isDiving) sim.isDiving = false
            sim.isSinking = false
            if (sim.breathSeconds < sim.maxBreathSeconds) {
                sim.breathSeconds = (sim.breathSeconds + dt * 7.0f).coerceAtMost(sim.maxBreathSeconds)
            }
            if (sim.onGround) {
                sim.coyoteTimer = 0.12f
                fallStartY = null
            } else {
                sim.coyoteTimer = (sim.coyoteTimer - dt).coerceAtLeast(0f)
                fallStartY = maxOf(fallStartY ?: sim.playerY, sim.playerY)
            }
            if (sim.jumpBuffer > 0f) sim.jumpBuffer -= dt

            if (sim.jumpBuffer > 0f && sim.coyoteTimer > 0f) {
                val jumpMult = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    com.example.game.core.AthleticsModifiers.from(sim.skills).jumpVelocityMultiplier
                } else 1f
                sim.velY = 8.15f * jumpMult
                sim.onGround = false
                sim.coyoteTimer = 0f
                sim.jumpBuffer = 0f
                if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    sim.recordAthleticsActivity(dt = 0f, sprinting = false, swimming = false, jumped = true)
                }
            }
        }

        val sneakGuardActive = sim.input.isSneaking && !sim.inWaterNow && !onLadder && sim.onGround

        val oldCellX = floor(sim.playerX).toInt()
        val oldCellY = floor(sim.playerY).toInt()
        val oldCellZ = floor(sim.playerZ).toInt()

        val prevX = sim.playerX
        val rawDx = sim.velX * dt
        val dx = if (sneakGuardActive) clampSneakAxis(sim.playerX, sim.playerZ, rawDx, moveX = true) else rawDx
        if (sneakGuardActive && dx != rawDx) sim.velX = 0f
        if (dx != 0f) {
            val nextX = sim.playerX + dx
            if (grippedAnchor != null && !canStepWhileGrippingLadder(nextX, sim.playerZ, grippedAnchor)) {
                sim.velX = 0f
            } else {
                sim.playerX = nextX
                if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
                    val pushStepX = if (dx > 0f) 1 else -1
                    val g = sim.furnitureSystem.grabbedCoord
                    val pushed = isCdda && g != null && g.x == oldCellX + pushStepX && g.z == oldCellZ &&
                        sim.furnitureSystem.tryPushGrabbed(pushStepX, 0)
                    if (!pushed || collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
                        if (!trySmoothStepUp(sim.playerX, sim.playerZ, allowLadderStepUp = onLadder)) {
                            if (sim.autoJump && sim.onGround && !sim.furnitureSystem.isGrabbingFurniture() &&
                                !collidesPlayer(sim.playerX, sim.playerY + 1.05f, sim.playerZ)
                            ) {
                                sim.velY = 6.2f
                                sim.onGround = false
                            }
                            sim.playerX = prevX
                            sim.velX = 0f
                        }
                    }
                }
            }
        }

        val prevZ = sim.playerZ
        val rawDz = sim.velZ * dt
        val dz = if (sneakGuardActive) clampSneakAxis(sim.playerX, sim.playerZ, rawDz, moveX = false) else rawDz
        if (sneakGuardActive && dz != rawDz) sim.velZ = 0f
        if (dz != 0f) {
            val nextZ = sim.playerZ + dz
            if (grippedAnchor != null && !canStepWhileGrippingLadder(sim.playerX, nextZ, grippedAnchor)) {
                sim.velZ = 0f
            } else {
                sim.playerZ = nextZ
                if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
                    val pushStepZ = if (dz > 0f) 1 else -1
                    val g = sim.furnitureSystem.grabbedCoord
                    val pushed = isCdda && g != null && g.z == oldCellZ + pushStepZ && g.x == floor(sim.playerX).toInt() &&
                        sim.furnitureSystem.tryPushGrabbed(0, pushStepZ)
                    if (!pushed || collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
                        if (!trySmoothStepUp(sim.playerX, sim.playerZ, allowLadderStepUp = onLadder)) {
                            if (sim.autoJump && sim.onGround && !sim.furnitureSystem.isGrabbingFurniture() &&
                                !collidesPlayer(sim.playerX, sim.playerY + 1.05f, sim.playerZ)
                            ) {
                                sim.velY = 6.2f
                                sim.onGround = false
                            }
                            sim.playerZ = prevZ
                            sim.velZ = 0f
                        }
                    }
                }
            }
        }

        if (isCdda) {
            val newCellX = floor(sim.playerX).toInt()
            val newCellY = floor(sim.playerY).toInt()
            val newCellZ = floor(sim.playerZ).toInt()
            if (newCellX != oldCellX || newCellZ != oldCellZ) {
                sim.furnitureSystem.onPlayerSteppedCell(oldCellX, oldCellY, oldCellZ, newCellX, newCellY, newCellZ)
                sim.aimHazardHandler.onPlayerMoveStep()
            }
        }

        val groundedSupportTop = if (!onLadder && !sim.inWaterNow && sim.onGround && sim.velY <= 0f) {
            findSupportingFloorTopY(sim.playerX, sim.playerY, sim.playerZ, maxGapBelow = BlockMechanics.STEP_HEIGHT)
        } else {
            null
        }

        if (groundedSupportTop != null && !collidesPlayer(sim.playerX, groundedSupportTop, sim.playerZ)) {
            sim.playerY = groundedSupportTop
            sim.velY = 0f
            sim.onGround = true
            fallStartY = null
        } else {
            if (!onLadder && !sim.inWaterNow) {
                sim.velY = (sim.velY - 22.5f * dt).coerceAtLeast(-28f)
            }
            val prevY = sim.playerY
            var nextY = prevY + sim.velY * dt
            if (isCdda && onLadder && sim.velY > 0f && nextY > cddaLadderMaxClimbY) {
                nextY = cddaLadderMaxClimbY
            }
            if (!onLadder && !sim.inWaterNow && sim.velY < -3.0f &&
                sweepsThroughWater(sim.playerX, prevY, nextY, sim.playerZ)
            ) {
                sim.velY = (sim.velY * 0.30f).coerceAtLeast(-3.2f)
                nextY = prevY + sim.velY * dt
                sim.inWaterNow = true
                fallStartY = null
            }
            sim.playerY = nextY
            if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
                if (sim.velY < 0f) {
                    val impactVelY = sim.velY
                    sim.playerY = resolveLandingY(sim.playerX, prevY, sim.playerZ)
                    val bx = floor(sim.playerX).toInt()
                    val by = floor(sim.playerY - 0.08f).toInt()
                    val bz = floor(sim.playerZ).toInt()
                    val landBlock = sim.world.getBlock(bx, by, bz)
                    val landFeetBlock = sim.world.getBlock(bx, floor(sim.playerY + 0.05f).toInt(), bz)
                    val landedInWater = sim.inWaterNow ||
                        landFeetBlock == BlockId.WATER ||
                        isPlayerInWater(sim.playerX, sim.playerY, sim.playerZ)

                    if (landBlock == BlockId.SLIME_BLOCK && !sim.input.isSneaking && impactVelY < -2.4f && !landedInWater) {
                        sim.velY = (-impactVelY * 0.85f).coerceIn(6.8f, 18f)
                        sim.onGround = false
                        fallStartY = null
                        sim.audio.playSlimeBounce()
                        sim.spawnBlockParticles(sim.playerX, sim.playerY, sim.playerZ, com.example.game.core.TileId.SLIME_BLOCK, 6, 0f)
                    } else {
                        sim.onGround = !landedInWater
                        sim.velY = 0f
                        if (isCdda && sim.isGrippingLadder && !landedInWater) {
                            // Reached solid floor at the base of the ladder — cleanly release grip
                            sim.isGrippingLadder = false
                            sim.grippedLadderCoord = null
                            sim.input.ladderClimbUpHeld = false
                            sim.input.ladderClimbDownHeld = false
                        }
                        val dropDist = if (landedInWater) 0f else (fallStartY ?: sim.playerY) - sim.playerY
                        fallStartY = null
                        if (dropDist > 3.5f && landBlock != BlockId.SLIME_BLOCK) {
                            var fallDmg = dropDist - 3.5f
                            val cushioned = landBlock == BlockId.WOOL_WHITE ||
                                landBlock == BlockId.WOOL_CARPET ||
                                landBlock == BlockId.MOSS_CARPET ||
                                landFeetBlock == BlockId.WOOL_CARPET ||
                                landFeetBlock == BlockId.MOSS_CARPET
                            if (cushioned) fallDmg *= 0.2f
                            if (fallDmg >= 0.5f) {
                                val primaryLeg = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                                val otherLeg = if (primaryLeg == com.example.game.core.LimbZone.LEFT_LEG) com.example.game.core.LimbZone.RIGHT_LEG else com.example.game.core.LimbZone.LEFT_LEG
                                if (fallDmg >= 3.5f) {
                                    // Heavy fall jars both legs
                                    sim.cddaSurvival.applyLimbDamage(
                                        rawDamage = fallDmg * 2.0f,
                                        rng = sim.rng,
                                        forcedLimb = otherLeg,
                                        bleedChance = 0.08f,
                                        heavyBleedChance = 0f,
                                        deepBiteChance = 0f,
                                        bluntFractureBonus = 1.4f,
                                    )
                                }
                                damagePlayer(fallDmg, canKill = true, forcedLimb = primaryLeg)
                            }
                        }
                        if (!landedInWater && impactVelY < -4.2f) {
                            sim.trampleFarmland(bx, by, bz)
                        }
                    }
                } else {
                    sim.playerY = prevY
                    sim.velY = 0f
                }
            } else {
                sim.onGround = false
            }
        }

        // Clean Cataclysm ladder dismount:
        // 1. Holding Climb Up to the top of the ladder automatically steps off onto the top ledge/deck.
        // 2. Stepping horizontally off the ladder column onto an adjacent solid landing automatically dismounts.
        if (isCdda && sim.isGrippingLadder) {
            if (sim.input.ladderClimbUpHeld &&
                cddaLadderTopExit != null &&
                sim.playerY >= cddaLadderTopExit.destY - 0.08f
            ) {
                fallStartY = null
                sim.completeLadderClimbOff(cddaLadderTopExit, toastMessage = "Climbed off ladder")
            } else if (grippedAnchor != null) {
                val cellX = floor(sim.playerX).toInt()
                val cellZ = floor(sim.playerZ).toInt()
                if (cellX != grippedAnchor.x || cellZ != grippedAnchor.z) {
                    val supportTop = findSupportingFloorTopY(sim.playerX, sim.playerY, sim.playerZ, maxGapBelow = 0.25f)
                    if (supportTop != null && !collidesPlayer(sim.playerX, supportTop, sim.playerZ)) {
                        sim.playerY = supportTop
                        sim.velY = 0f
                        sim.onGround = true
                        fallStartY = null
                        sim.isGrippingLadder = false
                        sim.grippedLadderCoord = null
                        sim.input.ladderClimbUpHeld = false
                        sim.input.ladderClimbDownHeld = false
                        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                        sim.showToast("Stepped off ladder", 0xFF34D399)
                        sim.pushHudSnapshot()
                    }
                }
            }
        }

        val horizSpeed = sqrt(sim.velX * sim.velX + sim.velZ * sim.velZ)
        sim.walkAmount += ((if (sim.onGround) (horizSpeed / 4.8f).coerceIn(0f, 1f) else 0f) - sim.walkAmount) * (dt * 10f).coerceAtMost(1f)
        if (horizSpeed < 0.01f && sim.walkAmount < 0.002f) {
            sim.walkAmount = 0f
        } else if (sim.walkAmount > 0f) {
            sim.walkBobPhase += dt * (4f + horizSpeed * 2.1f)
        }

        // Check walking directly into an active End Portal vortex (Traditional & One-Block only)
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG && sim.portalActive && sim.activeDragon == null) {
            val pd = sqrt(
                (sim.playerX - (sim.world.portalX + 0.5f)) * (sim.playerX - (sim.world.portalX + 0.5f)) +
                    (sim.playerZ - (sim.world.portalZ + 0.5f)) * (sim.playerZ - (sim.world.portalZ + 0.5f)),
            )
            if (pd < 1.3f && abs(sim.playerY - sim.world.portalY) < 1.2f) {
                sim.handleEnterEndPortal()
            }
        }

        // Classic vs Forgiving Void Hazard (disabled in deep Traditional & streaming CDDA worlds with bedrock floor)
        if (sim.world.isTraditional || sim.world.isStreaming) {
            if (sim.playerY < sim.world.minY - 4f) {
                sim.playerX = sim.world.spawnX
                sim.playerY = sim.world.spawnY
                sim.playerZ = sim.world.spawnZ
                sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
                sim.voidRescueAlpha = 1f
            }
        } else if (sim.playerY < -10.5f) {
            sim.ensureSolidCoreBlock()
            sim.playerX = 0.5f
            sim.playerY = 1.6f
            sim.playerZ = if (sim.worldMode == WorldMode.CLASSIC) 0.5f else 1.35f
            sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
            sim.voidRescueAlpha = 1f
            if (sim.worldMode == WorldMode.CLASSIC) {
                var lostCount = 0
                for (i in 0 until 36) {
                    val s = sim.slots[i]
                    val def = ItemRegistry.get(s.itemId)
                    if (!s.isEmpty && s.count > 1 && def?.category != ItemCategory.TOOL && def?.category != ItemCategory.WEAPON && def?.category != ItemCategory.ARMOR && def?.category != ItemCategory.ORB) {
                        val drop = maxOf(1, s.count / 4)
                        sim.slots[i] = s.copy(count = s.count - drop)
                        lostCount += drop
                    }
                }
                sim.health = sim.maxHealth * 0.5f
                sim.hitFlashAlpha = 0.9f
                sim.audio.playHurt()
                if (lostCount > 0) {
                    sim.showToast(R.string.toast_fell_void_lost, 0xFFEF4444, lostCount, fallback = "Fell in Void! Lost $lostCount items.")
                } else {
                    sim.showToast(R.string.toast_fell_void, 0xFFEF4444, fallback = "Fell into the Void!")
                }
                sim.saveDirty = true
            } else {
                damagePlayer(3f, canKill = false)
                sim.showToast(R.string.toast_void_rescue, 0xFFA78BFA, fallback = "Rescued from the Void!")
            }
        }
    }

    private fun isPlayerInWater(px: Float, py: Float, pz: Float, heightOverride: Float? = null): Boolean {
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val h = heightOverride ?: if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minY = floor(py + 0.05f).toInt()
        val maxY = floor(py + h - 0.10f).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (sim.world.getBlock(x, y, z) == BlockId.WATER) return true
        }
        return false
    }

    private fun isUpperBodyInWater(px: Float, py: Float, pz: Float): Boolean {
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val h = if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minY = floor(py + 0.65f).toInt()
        val maxY = floor(py + h - 0.10f).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (sim.world.getBlock(x, y, z) == BlockId.WATER) return true
        }
        return false
    }

    private fun sweepsThroughWater(px: Float, prevY: Float, nextY: Float, pz: Float): Boolean {
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val lowY = floor(minOf(prevY, nextY) + 0.05f).toInt()
        val highY = floor(maxOf(prevY, nextY) + 0.50f).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (y in lowY..highY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (sim.world.getBlock(x, y, z) == BlockId.WATER) return true
        }
        return false
    }

    fun collidesPlayer(px: Float, py: Float, pz: Float, heightOverride: Float? = null): Boolean {
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val h = heightOverride ?: if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT
        val tallFences = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        // In Cataclysm mode, wooden & chainlink fences project a 2.08-block anti-jump hitbox above their base cell.
        val minY = if (tallFences) floor(py - 1.15f).toInt() else floor(py).toInt()
        val maxY = floor(py + h - 0.002f).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.isBlockSolidForMovement(x, y, z)) continue
            val b = sim.world.getBlock(x, y, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, y, z) else 0
            if (BlockMechanics.blockIntersectsAabb(b, x, y, z, px - hw, py, pz - hw, px + hw, py + h, pz + hw, state, tallFences)) {
                return true
            }
        }
        return false
    }

    internal fun supportTopForBlock(x: Int, y: Int, z: Int): Float? {
        if (!sim.world.inBounds(x, y, z) || !sim.isBlockSolidForMovement(x, y, z)) return null
        val b = sim.world.getBlock(x, y, z)
        val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, y, z) else 0
        val tallFences = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        return BlockMechanics.blockSupportTopAt(
            blockId = b,
            bx = x,
            by = y,
            bz = z,
            minX = x + 0.25f,
            minZ = z + 0.25f,
            maxX = x + 0.75f,
            maxZ = z + 0.75f,
            blockState = state,
            tallFences = tallFences,
        )
    }

    internal fun findSupportingFloorTopY(
        px: Float,
        py: Float,
        pz: Float,
        hw: Float = GameSimulation.PLAYER_HALF_WIDTH,
        maxGapBelow: Float = 0.04f,
    ): Float? {
        val tallFences = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        val minY = floor(py - maxGapBelow).toInt()
        val maxY = floor(py + 0.02f).toInt()
        var bestTop = Float.NEGATIVE_INFINITY
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.isBlockSolidForMovement(x, y, z)) continue
            val b = sim.world.getBlock(x, y, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, y, z) else 0
            val top = BlockMechanics.blockSupportTopAt(b, x, y, z, px - hw, pz - hw, px + hw, pz + hw, state, tallFences) ?: continue
            if (top >= py - maxGapBelow && top <= py + 0.02f && top > bestTop) {
                bestTop = top
            }
        }
        return if (bestTop.isFinite()) bestTop else null
    }

    private fun canStepWhileGrippingLadder(nx: Float, nz: Float, anchor: com.example.game.core.ContainerCoord): Boolean {
        val cellX = floor(nx).toInt()
        val cellZ = floor(nz).toInt()
        if (cellX == anchor.x && cellZ == anchor.z) return true
        // Always allow moving back closer to the gripped ladder center
        val ax = anchor.x + 0.5f
        val az = anchor.z + 0.5f
        val curDistSq = (sim.playerX - ax) * (sim.playerX - ax) + (sim.playerZ - az) * (sim.playerZ - az)
        val nextDistSq = (nx - ax) * (nx - ax) + (nz - az) * (nz - az)
        if (nextDistSq <= curDistSq + 0.0001f) return true
        // Allow stepping into an adjacent ladder block
        val fy = floor(sim.playerY + 0.10f).toInt()
        if (sim.world.inBounds(cellX, fy, cellZ) && sim.world.getBlock(cellX, fy, cellZ) == BlockId.LADDER) return true
        // Allow stepping off onto a solid floor/landing (either level or within ladder lip step-up height)
        val support = findSupportingFloorTopY(nx, sim.playerY, nz, maxGapBelow = 0.45f)
        if (support != null && !collidesPlayer(nx, support, nz)) return true
        val ledgeTop = findLadderStepUpTargetY(nx, nz, maxRise = 0.65f)
        return ledgeTop != null && !collidesPlayer(nx, ledgeTop, nz)
    }

    private fun findLadderStepUpTargetY(px: Float, pz: Float, maxRise: Float): Float? {
        val tallFences = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val minX = floor(px - hw).toInt(); val maxX = floor(px + hw).toInt()
        val minZ = floor(pz - hw).toInt(); val maxZ = floor(pz + hw).toInt()
        val footY = floor(sim.playerY + 0.05f).toInt()
        var found = false
        var targetStepY = sim.playerY
        for (x in minX..maxX) for (z in minZ..maxZ) {
            if (!sim.isBlockSolidForMovement(x, footY, z)) continue
            val b = sim.world.getBlock(x, footY, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, footY, z) else 0
            val top = BlockMechanics.blockSupportTopAt(b, x, footY, z, px - hw, pz - hw, px + hw, pz + hw, state, tallFences) ?: continue
            val rise = top - sim.playerY
            if (rise in 0.02f..maxRise) {
                found = true
                targetStepY = maxOf(targetStepY, top)
            }
        }
        return if (found && targetStepY - sim.playerY <= maxRise) targetStepY else null
    }

    private fun trySmoothStepUp(px: Float, pz: Float, allowLadderStepUp: Boolean = false): Boolean {
        if (!sim.onGround && !allowLadderStepUp) return false
        val maxRise = if (allowLadderStepUp && !sim.onGround) 0.65f else BlockMechanics.STEP_HEIGHT
        val targetStepY = findLadderStepUpTargetY(px, pz, maxRise) ?: return false
        if (!collidesPlayer(px, targetStepY, pz)) {
            sim.playerY = targetStepY
            return true
        }
        return false
    }

    private fun resolveLandingY(px: Float, prevY: Float, pz: Float): Float {
        val tallFences = sim.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val minX = floor(px - hw).toInt(); val maxX = floor(px + hw).toInt()
        val minZ = floor(pz - hw).toInt(); val maxZ = floor(pz + hw).toInt()
        val topCheckY = floor(prevY + 0.02f).toInt()
        val bottomCheckY = floor(sim.playerY).toInt()
        var bestTop = Float.NEGATIVE_INFINITY
        for (checkY in topCheckY downTo bottomCheckY) {
            for (x in minX..maxX) for (z in minZ..maxZ) {
                if (!sim.isBlockSolidForMovement(x, checkY, z)) continue
                val b = sim.world.getBlock(x, checkY, z)
                val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, checkY, z) else 0
                val top = BlockMechanics.blockSupportTopAt(b, x, checkY, z, px - hw, pz - hw, px + hw, pz + hw, state, tallFences) ?: continue
                if (top <= prevY + 0.06f && top > bestTop) bestTop = top
            }
        }
        val candidate = if (bestTop.isFinite() && !collidesPlayer(px, bestTop, pz)) bestTop else prevY
        return if (!collidesPlayer(px, candidate, pz)) candidate else prevY
    }

    /** True if the player has sufficient headroom to stand up out of a 1.5-block-high space. */
    fun canStandUp(px: Float, py: Float, pz: Float): Boolean =
        !collidesPlayer(px, py, pz, heightOverride = GameSimulation.STAND_HEIGHT)

    private fun clampSneakAxis(baseX: Float, baseZ: Float, delta: Float, moveX: Boolean): Float {
        if (delta == 0f) return 0f
        val targetX = if (moveX) baseX + delta else baseX
        val targetZ = if (moveX) baseZ else baseZ + delta
        if (hasGroundBelow(targetX, sim.playerY, targetZ, GameSimulation.SNEAK_EDGE_OVERHANG)) return delta
        var lo = 0f
        var hi = 1f
        repeat(10) {
            val mid = (lo + hi) * 0.5f
            val testX = if (moveX) baseX + delta * mid else baseX
            val testZ = if (moveX) baseZ else baseZ + delta * mid
            if (hasGroundBelow(testX, sim.playerY, testZ, GameSimulation.SNEAK_EDGE_OVERHANG)) lo = mid else hi = mid
        }
        return if (lo > 0f) delta * lo else 0f
    }

    private fun hasGroundBelow(px: Float, py: Float, pz: Float, hw: Float = GameSimulation.PLAYER_HALF_WIDTH): Boolean {
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        val minY = floor(py - BlockMechanics.STEP_HEIGHT).toInt()
        val maxY = floor(py + 0.02f).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.isBlockSolidForMovement(x, y, z)) continue
            val b = sim.world.getBlock(x, y, z)
            val state = if (BlockMechanics.isStairBlock(b)) sim.world.getBlockState(x, y, z) else 0
            val top = BlockMechanics.blockSupportTopAt(b, x, y, z, px - hw, pz - hw, px + hw, pz + hw, state) ?: continue
            if (py - top in -0.06f..BlockMechanics.STEP_HEIGHT) return true
        }
        return false
    }

    fun getEyePosition(): Triple<Float, Float, Float> {
        val eyeOffset = if (sim.input.isSneaking) GameSimulation.CROUCH_EYE_OFFSET else GameSimulation.STAND_EYE_OFFSET
        return Triple(
            sim.playerX + sim.peekOffsetX,
            sim.playerY + eyeOffset + sim.peekOffsetY,
            sim.playerZ + sim.peekOffsetZ,
        )
    }

    fun getLookDirection(): Triple<Float, Float, Float> {
        val yr = Math.toRadians(sim.yaw.toDouble())
        val pr = Math.toRadians(sim.pitch.toDouble())
        val cosP = cos(pr).toFloat()
        return Triple(
            (sin(yr) * cosP).toFloat(),
            sin(pr).toFloat(),
            (-cos(yr) * cosP).toFloat(),
        )
    }

    fun updateStatusEffects(dt: Float) {
        if (sim.burnTimer > 0f) {
            sim.burnTimer = (sim.burnTimer - dt).coerceAtLeast(0f)
            burnTickAccum += dt
            while (burnTickAccum >= 1.0f) {
                burnTickAccum -= 1.0f
                applyStatusDamage(1.0f, canKill = true)
                if (sim.burnTimer <= 0f) break
            }
            if (sim.burnTimer <= 0f) burnTickAccum = 0f
        } else {
            burnTickAccum = 0f
        }

        if (sim.poisonTimer > 0f) {
            sim.poisonTimer = (sim.poisonTimer - dt).coerceAtLeast(0f)
            poisonTickAccum += dt
            while (poisonTickAccum >= 1.0f) {
                poisonTickAccum -= 1.0f
                if (sim.health > 1.0f) {
                    applyStatusDamage(1.0f, canKill = false)
                }
            }
            if (sim.poisonTimer <= 0f) poisonTickAccum = 0f
        } else {
            poisonTickAccum = 0f
        }

        if (sim.slowTimer > 0f) {
            sim.slowTimer = (sim.slowTimer - dt).coerceAtLeast(0f)
        }
    }

    private fun applyStatusDamage(amount: Float, canKill: Boolean) {
        sim.health -= amount
        sim.hitFlashAlpha = maxOf(sim.hitFlashAlpha, 0.45f)
        sim.audio.playHurt()
        if (sim.health <= 0f) {
            if (canKill) {
                respawnPlayer()
            } else {
                sim.health = 1f
            }
        } else if (!canKill && sim.health < 1f) {
            sim.health = 1f
        }
    }

    fun respawnPlayer() {
        sim.ensureSolidCoreBlock()
        sim.cddaSurvival.resetFull()
        sim.health = sim.maxHealth
        sim.hunger = 20f
        clearStatusEffects()
        sim.playerX = 0.5f; sim.playerY = 1.6f; sim.playerZ = if (sim.worldMode == WorldMode.CLASSIC) 0.5f else 1.35f
        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        sim.activeBoss = null
        sim.activeDragon = null
        sim.projectiles.clear()
        sim.shockwaves.clear()
        sim.voidRescueAlpha = 1f
        sim.showToast(R.string.toast_player_defeated, 0xFFEF4444, fallback = "Defeated! Respawned at One Block.")
    }

    /** Handles vital Head/Torso loss in Cataclysm mode: marks this survivor fallen in the persistent world. */
    internal fun handleCddaPlayerDeath() {
        sim.cddaCharacterDead = true
        sim.input.clearActions()
        sim.velX = 0f; sim.velY = 0f; sim.velZ = 0f
        sim.timeScale = 0f
        sim.timeFreezeState = TimeFreezeState.FROZEN
        sim.showToast("Survivor fallen! Switch or create a new character in this world.", 0xFFEF4444)
        sim.saveDirty = false
        sim.flushSaveNow()
        sim.pushHudSnapshot()
    }

    /**
     * Rolls automatic Dodge with literal collision-safe sidestep against an incoming zombie strike.
     * Returns true if the attack was completely dodged.
     */
    internal fun tryAutoDodgeIncomingAttack(
        attackerX: Float,
        attackerZ: Float,
        attackerLabel: String,
    ): Boolean {
        val weightRatio = if (sim.cddaEncumbrance.weightCapacityGrams > 0) {
            sim.cddaEncumbrance.carriedWeightGrams.toFloat() / sim.cddaEncumbrance.weightCapacityGrams.toFloat()
        } else 0f
        val limbEncRatio = ((sim.cddaEncumbrance.torso.total + sim.cddaEncumbrance.legs.total) / 140f).coerceIn(0f, 1.0f)
        val encRatio = maxOf(weightRatio, limbEncRatio)
        val stamRatio = (sim.stamina / sim.maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)
        val roll = com.example.game.core.CombatSkillResolver.rollDodge(
            skills = sim.skills,
            encumbranceRatio = encRatio,
            staminaRatio = stamRatio,
            isSneaking = sim.input.isSneaking,
            rng = sim.rng,
            dodgeBonus = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.effectiveStats.dodgeBonus else 0f,
        )
        val dodgeRes = sim.adjustSkillXp(com.example.game.core.SkillId.DODGE, roll.dodgeSkillXp, announce = false)
        val footRes = sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.EVASIVE_FOOTWORK, roll.footworkProfXp, announce = false)
        val milestone = buildString {
            if (dodgeRes.leveledUp) append(" · Dodge Lv.${dodgeRes.newLevel}!")
            if (footRes.newlyMastered) append(" · Mastered Evasive Footwork!")
        }
        if (roll.dodged) {
            val sidestepped = tryAutomaticSidestep(attackerX, attackerZ)
            if (sidestepped) {
                sim.invulnTimer = 0.42f
                sim.screenShake = maxOf(sim.screenShake, 0.10f)
                sim.audio.playPickup()
                sim.spawnBlockParticles(sim.playerX, sim.playerY + 0.9f, sim.playerZ, com.example.game.core.TileId.SWATCH_TIDE, 8, 0.65f)
                sim.showToast("DODGED $attackerLabel! (+${dodgeRes.delta} Dodge XP)$milestone", com.example.game.core.SkillId.DODGE.accentHex)
                return true
            }
        }
        return false
    }

    fun damagePlayer(
        rawAmount: Float,
        canKill: Boolean = true,
        threatX: Float? = null,
        threatZ: Float? = null,
        dodgeable: Boolean = false,
        forcedLimb: com.example.game.core.LimbZone? = null,
    ) {
        if (sim.invulnTimer > 0f) return
        if (sim.peekDirLabel != null) sim.furnitureSystem.cancelPeek(silent = true)
        var effectiveRaw = rawAmount
        if (dodgeable) {
            val weightRatio = if (sim.cddaEncumbrance.weightCapacityGrams > 0) {
                sim.cddaEncumbrance.carriedWeightGrams.toFloat() / sim.cddaEncumbrance.weightCapacityGrams.toFloat()
            } else 0f
            val limbEncRatio = ((sim.cddaEncumbrance.torso.total + sim.cddaEncumbrance.legs.total) / 140f).coerceIn(0f, 1.0f)
            val encRatio = maxOf(weightRatio, limbEncRatio)
            val stamRatio = (sim.stamina / sim.maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val roll = com.example.game.core.CombatSkillResolver.rollDodge(
                skills = sim.skills,
                encumbranceRatio = encRatio,
                staminaRatio = stamRatio,
                isSneaking = sim.input.isSneaking,
                rng = sim.rng,
                dodgeBonus = if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) sim.effectiveStats.dodgeBonus else 0f,
            )
            val dodgeRes = sim.adjustSkillXp(com.example.game.core.SkillId.DODGE, roll.dodgeSkillXp, announce = false)
            val footRes = sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.EVASIVE_FOOTWORK, roll.footworkProfXp, announce = false)
            val milestone = buildString {
                if (dodgeRes.leveledUp) append(" · Dodge Lv.${dodgeRes.newLevel}!")
                if (footRes.newlyMastered) append(" · Mastered Evasive Footwork!")
            }
            if (roll.dodged) {
                val sidestepped = tryAutomaticSidestep(threatX, threatZ)
                if (sidestepped) {
                    sim.invulnTimer = 0.45f
                    sim.screenShake = maxOf(sim.screenShake, 0.12f)
                    sim.audio.playPickup()
                    sim.spawnBlockParticles(sim.playerX, sim.playerY + 0.9f, sim.playerZ, com.example.game.core.TileId.SWATCH_TIDE, 8, 0.65f)
                    sim.showToast("DODGED! (+${dodgeRes.delta} Dodge XP)$milestone", com.example.game.core.SkillId.DODGE.accentHex)
                    return
                } else {
                    // Boxed in on both sides: take a 50% graze hit instead of full damage.
                    effectiveRaw *= com.example.game.core.CombatSkillResolver.GRAZE_DAMAGE_FACTOR
                    sim.spawnBlockParticles(sim.playerX, sim.playerY + 0.9f, sim.playerZ, com.example.game.core.TileId.SWATCH_GOLD, 6, 0.4f)
                    sim.showToast("GRAZED! (Boxed in · +${dodgeRes.delta} Dodge XP)$milestone", com.example.game.core.SkillId.DODGE.accentHex)
                }
            } else if (milestone.isNotEmpty()) {
                sim.showToast("Dodge practiced (+${dodgeRes.delta} Dodge XP)$milestone", com.example.game.core.SkillId.DODGE.accentHex)
            }
        }
        sim.invulnTimer = 0.65f
        val armor = InventoryOps.totalArmorDefense(sim.slots)
        val reduced = (effectiveRaw * (1f - (armor / 28f).coerceIn(0f, 0.68f))).coerceAtLeast(1f)
        if (sim.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            if (sim.activeCraft?.actionKind == TimedActionKind.CRAFT) {
                sim.progressionAndLootSystem.handlePauseActiveCraft()
            }
            val hit = sim.applyCddaArmorMitigatedHit(
                rawDamage = effectiveRaw * 3.0f,
                damageKind = com.example.game.core.DamageKind.BASH,
                forcedLimb = forcedLimb,
                bleedChance = 0.18f,
                heavyBleedChance = 0.05f,
                deepBiteChance = 0f,
            )
            sim.syncScalarHealthFromLimbs()
            sim.hitFlashAlpha = 0.72f
            sim.screenShake = 0.40f
            sim.audio.playHurt()
            if (hit.brokeLimb) {
                sim.showToast("Your ${hit.limb.label} was fractured!", 0xFFEF4444)
            }
            if ((hit.fatalVitalLoss || sim.health <= 0f) && canKill) {
                handleCddaPlayerDeath()
            } else if (!canKill && sim.health <= 0f) {
                sim.health = 1f
            }
            return
        }
        // Track per-limb player injuries across Classic, Forgiving, and Traditional modes as well
        val nonCddaHit = sim.cddaSurvival.applyLimbDamage(
            rawDamage = effectiveRaw * 3.2f,
            rng = sim.rng,
            forcedLimb = forcedLimb,
            bleedChance = 0f,
            heavyBleedChance = 0f,
            deepBiteChance = 0f,
            armorDefense = armor,
        )
        sim.health -= reduced
        sim.hitFlashAlpha = 0.75f
        sim.screenShake = 0.45f
        sim.audio.playHurt()
        if (nonCddaHit.brokeLimb && sim.health > 0f) {
            sim.showToast("${nonCddaHit.limb.label} injured!", 0xFFF59E0B)
        }
        if (sim.health <= 0f) {
            if (canKill) {
                respawnPlayer()
            } else {
                sim.health = 1f
            }
        }
    }

    /** Attempts a short collision-safe lateral sidestep perpendicular to the incoming threat. */
    private fun tryAutomaticSidestep(threatX: Float?, threatZ: Float?): Boolean {
        val dirX: Float
        val dirZ: Float
        if (threatX != null && threatZ != null) {
            val tx = sim.playerX - threatX
            val tz = sim.playerZ - threatZ
            val len = sqrt(tx * tx + tz * tz)
            if (len > 0.05f) {
                dirX = tx / len
                dirZ = tz / len
            } else {
                val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
                dirX = sin(yawRad)
                dirZ = -cos(yawRad)
            }
        } else {
            val yawRad = Math.toRadians(sim.yaw.toDouble()).toFloat()
            dirX = sin(yawRad)
            dirZ = -cos(yawRad)
        }
        // Perpendicular left & right vectors (random tie-break so consecutive dodges feel organic)
        val leftFirst = sim.rng.nextBoolean()
        val sides = if (leftFirst) {
            arrayOf(-dirZ to dirX, dirZ to -dirX)
        } else {
            arrayOf(dirZ to -dirX, -dirZ to dirX)
        }
        val dist = com.example.game.core.CombatSkillResolver.DODGE_SIDESTEP_DISTANCE
        val fractions = floatArrayOf(1.0f, 0.78f, 0.56f)
        for ((sx, sz) in sides) {
            for (frac in fractions) {
                val nx = sim.playerX + sx * dist * frac
                val nz = sim.playerZ + sz * dist * frac
                if (!collidesPlayer(nx, sim.playerY, nz)) {
                    // Respect sneak edge guard so a dodge while sneaking never steps off a cliff.
                    if (sim.input.isSneaking && !hasGroundBelow(nx, sim.playerY, nz)) continue
                    sim.playerX = nx
                    sim.playerZ = nz
                    return true
                }
            }
        }
        return false
    }

    private fun hasGroundBelow(px: Float, py: Float, pz: Float): Boolean {
        val checkY = floor(py - 0.12f).toInt()
        val bx = floor(px).toInt()
        val bz = floor(pz).toInt()
        return sim.world.inBounds(bx, checkY, bz) && com.example.game.core.BlockRegistry.isSolid(sim.world.getBlock(bx, checkY, bz))
    }

    fun updateHungerRegen(dt: Float) {
        hungerTimer += dt
        if (hungerTimer >= 5.5f) {
            hungerTimer = 0f
            if (sim.hunger >= 14f) {
                if (sim.health < sim.maxHealth) {
                    sim.health = (sim.health + 1f).coerceAtMost(sim.maxHealth)
                    sim.hunger = (sim.hunger - 0.35f).coerceAtLeast(0f)
                }
                if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
                    sim.cddaSurvival.healAllLimbsMildly(6f)
                }
            }
        }
    }

    private fun isTouchingCactus(px: Float, py: Float, pz: Float): Boolean {
        val reach = 0.34f
        val minX = floor(px - reach).toInt()
        val maxX = floor(px + reach).toInt()
        val minY = floor(py + 0.1f).toInt()
        val maxY = floor(py + 1.4f).toInt()
        val minZ = floor(pz - reach).toInt()
        val maxZ = floor(pz + reach).toInt()
        for (y in minY..maxY) for (z in minZ..maxZ) for (x in minX..maxX) {
            if (sim.world.getBlock(x, y, z) == BlockId.CACTUS) return true
        }
        return false
    }
}
