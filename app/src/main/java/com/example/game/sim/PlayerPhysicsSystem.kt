package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.InventoryOps
import com.example.game.core.ItemCategory
import com.example.game.core.ItemRegistry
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

    fun clearStatusEffects() {
        sim.burnTimer = 0f
        sim.poisonTimer = 0f
        sim.slowTimer = 0f
        burnTickAccum = 0f
        poisonTickAccum = 0f
    }

    fun resetTimers() {
        burnTickAccum = 0f
        poisonTickAccum = 0f
        hungerTimer = 0f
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
        val autoSprintActive = sim.input.sprintUsingJoystick && !sim.input.isSneaking && my > 0.35f && stickMag >= 0.88f
        if (stickMag < 0.25f) sim.input.isSprinting = false
        val sprintingNow = (sim.input.isSprinting || autoSprintActive) && !sim.input.isSneaking && my > 0.1f

        val feetBlock = sim.world.getBlock(floor(sim.playerX).toInt(), floor(sim.playerY + 0.15f).toInt(), floor(sim.playerZ).toInt())
        val bodyBlock = sim.world.getBlock(floor(sim.playerX).toInt(), floor(sim.playerY + 0.9f).toInt(), floor(sim.playerZ).toInt())
        val belowFeetBlock = sim.world.getBlock(floor(sim.playerX).toInt(), floor(sim.playerY - 0.12f).toInt(), floor(sim.playerZ).toInt())
        sim.inWaterNow = (feetBlock == BlockId.WATER || bodyBlock == BlockId.WATER)
        if (sim.inWaterNow && sim.burnTimer > 0f) {
            sim.burnTimer = 0f
            burnTickAccum = 0f
        }
        if (feetBlock == BlockId.LAVA || bodyBlock == BlockId.LAVA) {
            sim.burnTimer = maxOf(sim.burnTimer, 6.0f)
            if (sim.invulnTimer <= 0f) {
                damagePlayer(2.5f, canKill = true)
                sim.invulnTimer = 0.75f
            }
        } else if (feetBlock == BlockId.FIRE || bodyBlock == BlockId.FIRE) {
            sim.burnTimer = maxOf(sim.burnTimer, 4.0f)
            if (sim.invulnTimer <= 0f) {
                damagePlayer(1.5f, canKill = false)
                sim.invulnTimer = 0.85f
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

        val slowMult = if (sim.slowTimer > 0f) 0.65f else 1.0f
        val moveSpeed = when {
            sim.input.isSneaking -> 2.55f
            sim.inWaterNow -> if (sprintingNow) 4.4f else 3.4f
            sprintingNow -> 6.85f
            else -> 4.9f
        } * slowMult
        val targetVx = (fwdX * my + rightX * mx) * moveSpeed
        val targetVz = (fwdZ * my + rightZ * mx) * moveSpeed
        val accel = if (sim.inWaterNow) 10f else if (sim.onGround) 16f else 7.5f
        sim.velX += (targetVx - sim.velX) * (dt * accel).coerceAtMost(1f)
        sim.velZ += (targetVz - sim.velZ) * (dt * accel).coerceAtMost(1f)

        if (sim.input.jumpQueued) {
            sim.jumpBuffer = 0.14f
            sim.input.jumpQueued = false
        }

        if (sim.inWaterNow) {
            // Underwater swimming physics: hold Jump to ascend, hold Sneak to descend
            val targetVy = when {
                sim.input.jumpHeld -> 3.8f
                sim.input.isSneaking -> -3.2f
                else -> -0.65f
            }
            sim.velY += (targetVy - sim.velY) * (dt * 7f).coerceAtMost(1f)
            sim.onGround = false
        } else {
            if (sim.onGround) sim.coyoteTimer = 0.12f else sim.coyoteTimer = (sim.coyoteTimer - dt).coerceAtLeast(0f)
            if (sim.jumpBuffer > 0f) sim.jumpBuffer -= dt

            if (sim.jumpBuffer > 0f && sim.coyoteTimer > 0f) {
                sim.velY = 8.15f
                sim.onGround = false
                sim.coyoteTimer = 0f
                sim.jumpBuffer = 0f
            }

            sim.velY = (sim.velY - 22.5f * dt).coerceAtLeast(-28f)
        }

        val sneakGuardActive = sim.input.isSneaking && !sim.inWaterNow && sim.onGround

        val prevX = sim.playerX
        val rawDx = sim.velX * dt
        val dx = if (sneakGuardActive) clampSneakAxis(sim.playerX, sim.playerZ, rawDx, moveX = true) else rawDx
        if (sneakGuardActive && dx != rawDx) sim.velX = 0f
        sim.playerX += dx
        if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
            if (sim.autoJump && sim.onGround && !collidesPlayer(sim.playerX, sim.playerY + 1.05f, sim.playerZ)) {
                sim.velY = 6.2f
                sim.onGround = false
            }
            sim.playerX = prevX
            sim.velX = 0f
        }

        val prevZ = sim.playerZ
        val rawDz = sim.velZ * dt
        val dz = if (sneakGuardActive) clampSneakAxis(sim.playerX, sim.playerZ, rawDz, moveX = false) else rawDz
        if (sneakGuardActive && dz != rawDz) sim.velZ = 0f
        sim.playerZ += dz
        if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
            if (sim.autoJump && sim.onGround && !collidesPlayer(sim.playerX, sim.playerY + 1.05f, sim.playerZ)) {
                sim.velY = 6.2f
                sim.onGround = false
            }
            sim.playerZ = prevZ
            sim.velZ = 0f
        }

        val prevY = sim.playerY
        sim.playerY += sim.velY * dt
        if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) {
            if (sim.velY < 0f) {
                val impactVelY = sim.velY
                sim.playerY = floor(prevY).toFloat()
                if (collidesPlayer(sim.playerX, sim.playerY, sim.playerZ)) sim.playerY = prevY
                sim.onGround = true
                if (impactVelY < -4.2f) {
                    sim.trampleFarmland(
                        floor(sim.playerX).toInt(),
                        floor(sim.playerY - 0.05f).toInt(),
                        floor(sim.playerZ).toInt(),
                    )
                }
            } else {
                sim.playerY = prevY
            }
            sim.velY = 0f
        } else {
            sim.onGround = hasGroundBelow(sim.playerX, sim.playerY - 0.04f, sim.playerZ) && sim.velY <= 0f
        }

        val horizSpeed = sqrt(sim.velX * sim.velX + sim.velZ * sim.velZ)
        sim.walkAmount += ((if (sim.onGround) (horizSpeed / 4.8f).coerceIn(0f, 1f) else 0f) - sim.walkAmount) * (dt * 10f).coerceAtMost(1f)
        sim.walkBobPhase += dt * (4f + horizSpeed * 2.1f)

        // Check walking directly into an active End Portal vortex
        if (sim.portalActive && sim.activeDragon == null) {
            val pd = sqrt(
                (sim.playerX - (WorldGrid.PORTAL_X + 0.5f)) * (sim.playerX - (WorldGrid.PORTAL_X + 0.5f)) +
                    (sim.playerZ - (WorldGrid.PORTAL_Z + 0.5f)) * (sim.playerZ - (WorldGrid.PORTAL_Z + 0.5f)),
            )
            if (pd < 1.3f && abs(sim.playerY - WorldGrid.PORTAL_Y) < 1.2f) {
                sim.handleEnterEndPortal()
            }
        }

        // Classic vs Forgiving Void Hazard
        if (sim.playerY < -10.5f) {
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
                sim.showToast(if (lostCount > 0) "Fell in Void! Lost $lostCount items." else "Fell into the Void!", 0xFFEF4444)
                sim.saveDirty = true
            } else {
                damagePlayer(3f, canKill = false)
                sim.showToast("Rescued from the Void!", 0xFFA78BFA)
            }
        }
    }

    fun collidesPlayer(px: Float, py: Float, pz: Float, heightOverride: Float? = null): Boolean {
        val hw = GameSimulation.PLAYER_HALF_WIDTH
        val h = heightOverride ?: if (sim.input.isSneaking) GameSimulation.CROUCH_HEIGHT else GameSimulation.STAND_HEIGHT
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minY = floor(py + 0.02f).toInt()
        val maxY = floor(py + h).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (BlockRegistry.isSolid(sim.world.getBlock(x, y, z))) return true
        }
        return false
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
        val checkY = floor(py - 0.05f).toInt()
        for (sx in listOf(-hw, hw)) for (sz in listOf(-hw, hw)) {
            if (BlockRegistry.isSolid(sim.world.getBlock(floor(px + sx).toInt(), checkY, floor(pz + sz).toInt()))) return true
        }
        return false
    }

    fun getEyePosition(): Triple<Float, Float, Float> {
        val eyeOffset = if (sim.input.isSneaking) GameSimulation.CROUCH_EYE_OFFSET else GameSimulation.STAND_EYE_OFFSET
        return Triple(sim.playerX, sim.playerY + eyeOffset, sim.playerZ)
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
        sim.showToast("Defeated! Respawned at One Block.", 0xFFEF4444)
    }

    fun damagePlayer(rawAmount: Float, canKill: Boolean = true) {
        if (sim.invulnTimer > 0f) return
        sim.invulnTimer = 0.65f
        val armor = InventoryOps.totalArmorDefense(sim.slots)
        val reduced = (rawAmount * (1f - (armor / 28f).coerceIn(0f, 0.68f))).coerceAtLeast(1f)
        sim.health -= reduced
        sim.hitFlashAlpha = 0.75f
        sim.screenShake = 0.45f
        sim.audio.playHurt()
        if (sim.health <= 0f) {
            if (canKill) {
                respawnPlayer()
            } else {
                sim.health = 1f
            }
        }
    }

    fun updateHungerRegen(dt: Float) {
        hungerTimer += dt
        if (hungerTimer >= 5.5f) {
            hungerTimer = 0f
            if (sim.health < sim.maxHealth && sim.hunger >= 14f) {
                sim.health = (sim.health + 1f).coerceAtMost(sim.maxHealth)
                sim.hunger = (sim.hunger - 0.35f).coerceAtLeast(0f)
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
