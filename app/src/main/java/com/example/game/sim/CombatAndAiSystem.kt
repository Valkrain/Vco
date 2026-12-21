package com.example.game.sim

import com.example.R
import com.example.game.core.AnimalKind
import com.example.game.core.BlockRegistry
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
        val speed = 22f
        val bowDef = ItemRegistry.get(ItemId.BOW)
        val bowDmg = bowDef?.attackDamage ?: 7.0f
        sim.projectiles.add(
            Projectile(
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
            ),
        )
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
        sim.bowCooldown = 0.45f
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    fun spawnAnimal(kind: AnimalKind, x: Float, y: Float, z: Float) {
        if (sim.animals.size >= GameSimulation.MAX_ANIMALS) return
        val bx = floor(x).toInt()
        val bz = floor(z).toInt()
        var spawnY = y
        val baseY = floor(y - 0.02f).toInt()
        if (sim.isBlockSolidForMovement(bx, baseY + 1, bz)) {
            for (dy in 1..4) {
                val ty = baseY + dy
                if (BlockRegistry.isSolid(sim.world.getBlock(bx, ty, bz)) && !sim.isBlockSolidForMovement(bx, ty + 1, bz)) {
                    spawnY = (ty + 1).toFloat()
                    break
                }
            }
        }
        sim.animals.add(PassiveAnimalEntityState(sim.nextAnimalId++, kind, x, spawnY, z, sim.rng.nextFloat() * 360f))
        sim.saveDirty = true
    }

    private fun findStandableGroundY(curX: Float, curZ: Float, nx: Float, nz: Float, curGroundY: Int): Int? {
        val bx = floor(nx).toInt()
        val bz = floor(nz).toInt()
        val curBx = floor(curX).toInt()
        val curBz = floor(curZ).toInt()

        fun isCellStandable(cx: Int, gy: Int, cz: Int): Boolean {
            if (!WorldGrid.inBounds(cx, gy, cz) || !WorldGrid.inBounds(cx, gy + 1, cz)) return false
            val support = sim.world.getBlock(cx, gy, cz)
            if (!BlockRegistry.isSolid(support) || support == com.example.game.core.BlockId.MAGMA) return false
            if (sim.isBlockSolidForMovement(cx, gy + 1, cz)) return false
            val above = sim.world.getBlock(cx, gy + 1, cz)
            if (above == com.example.game.core.BlockId.LAVA || above == com.example.game.core.BlockId.FIRE) return false
            return true
        }

        if (isCellStandable(bx, curGroundY, bz)) return curGroundY
        if ((bx != curBx || bz != curBz) &&
            !sim.isBlockSolidForMovement(curBx, curGroundY + 2, curBz) &&
            isCellStandable(bx, curGroundY + 1, bz)
        ) {
            return curGroundY + 1
        }
        if ((bx != curBx || bz != curBz) &&
            !sim.isBlockSolidForMovement(bx, curGroundY + 1, bz) &&
            isCellStandable(bx, curGroundY - 1, bz)
        ) {
            return curGroundY - 1
        }
        return null
    }

    private fun pickWanderDirection(a: PassiveAnimalEntityState, curGroundY: Int): Boolean {
        val baseAngle = sim.rng.nextFloat() * 2f * PI.toFloat()
        val offsets = floatArrayOf(0f, 0.78f, -0.78f, 1.57f, -1.57f, 2.35f, -2.35f, 3.14f)
        for (off in offsets) {
            val ang = baseAngle + off
            val dx = cos(ang)
            val dz = sin(ang)
            if (findStandableGroundY(a.x, a.z, a.x + dx * 0.45f, a.z + dz * 0.45f, curGroundY) != null) {
                a.walkDirX = dx
                a.walkDirZ = dz
                a.yaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
                return true
            }
        }
        // Fallback so even on a single 1x1 block the mob paces within the block bounds
        val dx = cos(baseAngle)
        val dz = sin(baseAngle)
        if (findStandableGroundY(a.x, a.z, a.x + dx * 0.08f, a.z + dz * 0.08f, curGroundY) != null) {
            a.walkDirX = dx
            a.walkDirZ = dz
            a.yaw = Math.toDegrees(atan2(dx.toDouble(), (-dz).toDouble())).toFloat()
            return true
        }
        a.walkDirX = 0f
        a.walkDirZ = 0f
        return false
    }

    fun updateAnimals(dt: Float) {
        val it = sim.animals.iterator()
        while (it.hasNext()) {
            val a = it.next()
            if (a.hitFlash > 0f) a.hitFlash = (a.hitFlash - dt * 4f).coerceAtLeast(0f)
            if (a.fedTimer > 0f) a.fedTimer -= dt
            a.produceTimer -= dt
            if (a.produceTimer <= 0f) {
                a.produceTimer = 32f + sim.rng.nextFloat() * 16f
                sim.spawnLootDrop(a.x, a.y + 0.6f, a.z, a.kind.interactBonusItemId, 1)
            }

            // Gravity & ground-snap so spawned or saved animals settle onto solid terrain
            val curBx = floor(a.x).toInt()
            val curBz = floor(a.z).toInt()
            val checkSupportY = floor(a.y - 0.02f).toInt()
            val groundedOnSupport = abs(a.y - (checkSupportY + 1f)) <= 0.08f &&
                BlockRegistry.isSolid(sim.world.getBlock(curBx, checkSupportY, curBz)) &&
                !sim.isBlockSolidForMovement(curBx, checkSupportY + 1, curBz)
            if (groundedOnSupport) {
                a.y = (checkSupportY + 1).toFloat()
                a.vy = 0f
            } else {
                a.vy = (a.vy - 18f * dt).coerceAtLeast(-16f)
                val nextY = a.y + a.vy * dt
                val landY = floor(nextY - 0.01f).toInt()
                if (a.vy <= 0f &&
                    BlockRegistry.isSolid(sim.world.getBlock(curBx, landY, curBz)) &&
                    !sim.isBlockSolidForMovement(curBx, landY + 1, curBz)
                ) {
                    a.y = (landY + 1).toFloat()
                    a.vy = 0f
                } else {
                    a.y = nextY
                }
            }

            val groundY = floor(a.y - 0.02f).toInt()
            a.walkTimer -= dt
            if (a.walkTimer <= 0f) {
                if (sim.rng.nextFloat() < 0.28f) {
                    a.walkDirX = 0f
                    a.walkDirZ = 0f
                    a.walkTimer = 0.9f + sim.rng.nextFloat() * 1.4f
                } else {
                    pickWanderDirection(a, groundY)
                    a.walkTimer = 1.8f + sim.rng.nextFloat() * 2.4f
                }
            }

            if (a.walkDirX != 0f || a.walkDirZ != 0f) {
                val spd = if (a.kind == AnimalKind.CHICKEN) 1.1f else 1.35f
                val nx = a.x + a.walkDirX * spd * dt
                val nz = a.z + a.walkDirZ * spd * dt
                val nextGroundY = findStandableGroundY(a.x, a.z, nx, nz, groundY)
                if (nextGroundY != null) {
                    a.x = nx
                    a.z = nz
                    if (nextGroundY != groundY) {
                        a.y = (nextGroundY + 1).toFloat()
                        a.vy = 0f
                    }
                    a.animPhase += dt * 6f
                } else if (!pickWanderDirection(a, groundY)) {
                    a.walkTimer = 0.45f
                }
            }
            if (a.y < -12f) it.remove()
        }
    }

    fun findAnimalInCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): PassiveAnimalEntityState? {
        for (a in sim.animals) {
            val tx = a.x - ox; val ty = (a.y + 0.5f) - oy; val tz = a.z - oz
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
        sim.attackCooldown = 0.34f
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(sim.slots[sim.selectedHotbarIndex].itemId)
        val dmg = heldDef?.attackDamage ?: 2.5f
        applyDamageToAnimal(a, dmg)
    }

    fun applyDamageToAnimal(a: PassiveAnimalEntityState, dmg: Float) {
        a.hp -= dmg
        a.hitFlash = 1f
        sim.spawnBlockParticles(a.x, a.y + 0.5f, a.z, a.kind.primaryTile, 6, 0f)
        if (a.hp <= 0f) {
            sim.spawnLootDrop(a.x, a.y + 0.6f, a.z, a.kind.dropItemId, 1 + sim.rng.nextInt(2))
            if (a.kind == AnimalKind.COW) sim.spawnLootDrop(a.x, a.y + 0.6f, a.z, ItemId.LEATHER, 1)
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
        sim.attackCooldown = 0.34f
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(sim.slots[sim.selectedHotbarIndex].itemId)
        val dmg = (heldDef?.attackDamage ?: 4f) * 1.45f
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
                sim.physicsSystem.damagePlayer(8.5f)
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
        sim.attackCooldown = 0.34f
        sim.swingProgress = 1f
        sim.audio.playSword()
        val heldDef = ItemRegistry.get(sim.slots[sim.selectedHotbarIndex].itemId)
        val dmg = heldDef?.attackDamage ?: 2.5f
        val kx = boss.x - sim.playerX
        val kz = boss.z - sim.playerZ
        val kl = sqrt(kx * kx + kz * kz).coerceAtLeast(0.01f)
        boss.x += (kx / kl) * 0.45f
        boss.z += (kz / kl) * 0.45f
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
                    if (dist < 4.2f) sim.physicsSystem.damagePlayer(boss.def.damage)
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

            if (p.fromPlayer) {
                val bx = floor(p.x).toInt()
                val by = floor(p.y).toInt()
                val bz = floor(p.z).toInt()
                if (WorldGrid.inBounds(bx, by, bz) && BlockRegistry.isSolid(sim.world.getBlock(bx, by, bz))) {
                    sim.spawnBlockParticles(p.x, p.y, p.z, p.tileId, 4, 0f)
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
                        applyDamageToDragon(dragon, dmg)
                        pit.remove()
                        continue
                    }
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
                sim.physicsSystem.damagePlayer(p.damage)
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
                    sim.physicsSystem.damagePlayer(s.damage)
                }
            }
            if (s.radius >= s.maxRadius) sit.remove()
        }
    }
}
