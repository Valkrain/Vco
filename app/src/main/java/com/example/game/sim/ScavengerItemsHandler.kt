package com.example.game.sim

import com.example.R
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.RecipeIngredient
import com.example.game.core.TileId
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Handles scavenger-tier Time Freeze arsenal mechanics:
 * - Firearms (Pistol, Shotgun, Rifle) drawing directly from inventory ammo pools
 * - Thrown Frag Grenade with bouncing arc, fuse countdown, and blast shockwave
 * - Flashlight ON/OFF toggle (instant, does not burn frozen world time)
 * - Medical & Ration items (Bandage, Medkit, Canned Food, Water Bottle)
 */
internal class ScavengerItemsHandler(private val sim: GameSimulation) {

    fun isFirearm(itemId: Int): Boolean =
        itemId == ItemId.PISTOL || itemId == ItemId.SHOTGUN || itemId == ItemId.RIFLE

    fun tryFireGun(itemId: Int, ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (!isFirearm(itemId)) return false
        if (sim.bowCooldown > 0f) return false

        val ammoId = when (itemId) {
            ItemId.PISTOL -> ItemId.AMMO_9MM
            ItemId.SHOTGUN -> ItemId.SHOTGUN_SHELLS
            else -> ItemId.RIFLE_ROUNDS
        }
        val ammoName = ItemRegistry.nameOf(ammoId)
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId == itemId && held.durability > 0) {
            sim.slots[sim.selectedHotbarIndex] = held.copy(durability = (held.durability - 1).coerceAtLeast(0))
        } else {
            if (InventoryOps.countOf(sim.slots, ammoId) <= 0) {
                sim.showToast(R.string.toast_need_ammo, 0xFFF59E0B, ammoName, fallback = "Out of $ammoName!")
                return false
            }
            if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ammoId, 1)))) return false
        }

        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len
        val ndy = dy / len
        val ndz = dz / len

        // Orthonormal basis perpendicular to aim direction for crisp shotgun spread
        val rightLen = sqrt(ndz * ndz + ndx * ndx).coerceAtLeast(0.001f)
        val rx = -ndz / rightLen
        val rz = ndx / rightLen
        val ux = -ndy * rz
        val uy = ndz * rx - ndx * rz
        val uz = ndy * rx

        val spawnX = ox + ndx * 0.65f
        val spawnY = oy + ndy * 0.65f - 0.04f
        val spawnZ = oz + ndz * 0.65f

        when (itemId) {
            ItemId.PISTOL -> {
                val speed = 38f
                val p = Projectile(
                    x = spawnX, y = spawnY, z = spawnZ,
                    vx = ndx * speed, vy = ndy * speed + 0.3f, vz = ndz * speed,
                    damage = 7.5f, life = 2.5f, tileId = TileId.MAT_BRASS,
                    fromPlayer = true, gravity = 2.5f, kind = ProjectileKind.BULLET,
                )
                p.recordTrailPoint(spawnX, spawnY, spawnZ)
                sim.projectiles.add(p)
                sim.bowCooldown = 0.22f
                sim.screenShake = maxOf(sim.screenShake, 0.14f)
            }
            ItemId.SHOTGUN -> {
                val speed = 30f
                // Deterministic 5-pellet cross + center cone
                val offsets = listOf(
                    0f to 0f,
                    0.065f to 0.015f,
                    -0.065f to 0.015f,
                    0.025f to 0.055f,
                    -0.025f to -0.050f,
                )
                for ((oxs, oys) in offsets) {
                    val sx = ndx + rx * oxs + ux * oys
                    val sy = ndy + uy * oys
                    val sz = ndz + rz * oxs + uz * oys
                    val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.001f)
                    val p = Projectile(
                        x = spawnX, y = spawnY, z = spawnZ,
                        vx = (sx / sl) * speed, vy = (sy / sl) * speed + 0.4f, vz = (sz / sl) * speed,
                        damage = 3.5f, life = 1.8f, tileId = TileId.MAT_WORN_STEEL,
                        fromPlayer = true, gravity = 4.0f, kind = ProjectileKind.PELLET,
                    )
                    p.recordTrailPoint(spawnX, spawnY, spawnZ)
                    sim.projectiles.add(p)
                }
                sim.bowCooldown = 0.55f
                sim.screenShake = maxOf(sim.screenShake, 0.30f)
            }
            else -> {
                val speed = 52f
                val p = Projectile(
                    x = spawnX, y = spawnY, z = spawnZ,
                    vx = ndx * speed, vy = ndy * speed + 0.15f, vz = ndz * speed,
                    damage = 14.0f, life = 3.0f, tileId = TileId.MAT_BRASS,
                    fromPlayer = true, gravity = 1.5f, kind = ProjectileKind.BULLET,
                )
                p.recordTrailPoint(spawnX, spawnY, spawnZ)
                sim.projectiles.add(p)
                sim.bowCooldown = 0.40f
                sim.screenShake = maxOf(sim.screenShake, 0.22f)
            }
        }

        sim.spawnBlockParticles(spawnX, spawnY, spawnZ, TileId.SWATCH_GOLD, 3, 0.9f)
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    fun tryThrowGrenade(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.FRAG_GRENADE || held.count <= 0) return false
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len
        val ndy = dy / len
        val ndz = dz / len
        val speed = 13f
        val g = Projectile(
            x = ox + ndx * 0.6f,
            y = oy + ndy * 0.6f,
            z = oz + ndz * 0.6f,
            vx = ndx * speed,
            vy = ndy * speed + 2.6f,
            vz = ndz * speed,
            damage = 16.0f,
            life = 3.5f,
            tileId = TileId.MAT_OLIVE_DRAB,
            fromPlayer = true,
            gravity = 14f,
            kind = ProjectileKind.GRENADE,
            fuseTimer = 1.4f,
            bouncesLeft = 2,
        )
        g.recordTrailPoint(g.x, g.y, g.z)
        sim.projectiles.add(g)
        val nc = held.count - 1
        sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    fun detonateGrenade(p: Projectile) {
        val radius = 4.5f
        val peakDmg = p.damage
        sim.shockwaves.add(
            ShockwaveRing(
                x = p.x, y = p.y.coerceAtLeast(0.15f), z = p.z,
                radius = 0.25f, maxRadius = radius,
                damage = 0f, hitPlayer = true,
                colorR = 0.98f, colorG = 0.72f, colorB = 0.28f,
            )
        )
        sim.spawnBlockParticles(p.x, p.y, p.z, TileId.SWATCH_FIRE, 16, 1.0f)
        sim.spawnBlockParticles(p.x, p.y + 0.15f, p.z, TileId.STONE, 10, 0f)
        sim.audio.playExplosion()
        sim.screenShake = maxOf(sim.screenShake, 0.55f)

        val animalHits = sim.animals.toList()
        for (a in animalHits) {
            val dist = sqrt((a.x - p.x) * (a.x - p.x) + (a.y + 0.5f - p.y) * (a.y + 0.5f - p.y) + (a.z - p.z) * (a.z - p.z))
            if (dist < radius) {
                val falloff = (1f - dist / radius).coerceIn(0.15f, 1f)
                sim.combatAndAiSystem.applyDamageToAnimal(a, peakDmg * falloff)
            }
        }
        val boss = sim.activeBoss
        if (boss != null) {
            val dist = sqrt((boss.x - p.x) * (boss.x - p.x) + (boss.y + 1.0f - p.y) * (boss.y + 1.0f - p.y) + (boss.z - p.z) * (boss.z - p.z))
            if (dist < radius + 0.8f) {
                val falloff = (1f - dist / (radius + 0.8f)).coerceIn(0.2f, 1f)
                sim.combatAndAiSystem.applyDamageToBoss(boss, peakDmg * falloff)
            }
        }
        val dragon = sim.activeDragon
        if (dragon != null) {
            for (c in dragon.crystals) {
                if (!c.alive) continue
                val dist = sqrt((c.x - p.x) * (c.x - p.x) + (c.y - p.y) * (c.y - p.y) + (c.z - p.z) * (c.z - p.z))
                if (dist < radius) sim.combatAndAiSystem.smashDragonCrystal(c)
            }
            val dist = sqrt((dragon.x - p.x) * (dragon.x - p.x) + (dragon.y - p.y) * (dragon.y - p.y) + (dragon.z - p.z) * (dragon.z - p.z))
            if (dist < radius + 1.4f) {
                val falloff = (1f - dist / (radius + 1.4f)).coerceIn(0.2f, 1f)
                sim.combatAndAiSystem.applyDamageToDragon(dragon, peakDmg * falloff)
            }
        }
        val pdx = sim.playerX - p.x
        val pdy = (sim.playerY + 0.9f) - p.y
        val pdz = sim.playerZ - p.z
        val pDist = sqrt(pdx * pdx + pdy * pdy + pdz * pdz)
        if (pDist < 3.5f) {
            val falloff = (1f - pDist / 3.5f).coerceIn(0f, 1f)
            val safeDist = pDist.coerceAtLeast(0.1f)
            sim.velX += (pdx / safeDist) * 5.5f * falloff
            sim.velY = maxOf(sim.velY, 3.8f * falloff)
            sim.velZ += (pdz / safeDist) * 5.5f * falloff
            sim.physicsSystem.damagePlayer(4.0f * falloff)
        }
    }

    /** Returns true if the held item was recognized and handled as a scavenger utility or ration. */
    fun tryUseUtilityOrSupply(itemId: Int): Boolean {
        val held = sim.slots[sim.selectedHotbarIndex]
        return when (itemId) {
            ItemId.FLASHLIGHT -> {
                if (!sim.flashlightOn && sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG && held.durability <= 0) {
                    sim.showToast("No battery loaded — reload in Pack!", 0xFFF59E0B)
                    return true
                }
                sim.flashlightOn = !sim.flashlightOn
                if (sim.flashlightOn) {
                    sim.showToast(R.string.toast_flashlight_on, 0xFFFDE68A, fallback = "Flashlight ON")
                } else {
                    sim.showToast(R.string.toast_flashlight_off, 0xFF94A3B8, fallback = "Flashlight OFF")
                }
                sim.audio.playPickup()
                // Do NOT set swingProgress so toggling light keeps Time Freeze at 0.00x
                true
            }
            ItemId.BANDAGE, ItemId.MEDKIT, ItemId.ANTISEPTIC_VIAL, ItemId.TRAUMA_KIT -> {
                val hasStatus = sim.burnTimer > 0f || sim.poisonTimer > 0f || sim.slowTimer > 0f
                val clearsStatus = itemId != ItemId.BANDAGE
                if (sim.health >= sim.maxHealth && (!clearsStatus || !hasStatus)) return true
                val def = ItemRegistry.get(itemId)
                val baseHeal = when (itemId) {
                    ItemId.BANDAGE -> 6.0f
                    ItemId.MEDKIT -> 14.0f
                    ItemId.ANTISEPTIC_VIAL -> 5.0f
                    else -> 18.0f
                }
                val missingHp = (sim.maxHealth - sim.health).coerceAtLeast(0f)
                val med = com.example.game.core.SkillActionResolver.resolveMedicalUse(baseHeal, missingHp, sim.skills)
                sim.health = (sim.health + med.healedAmount).coerceAtMost(sim.maxHealth)
                if (clearsStatus) {
                    sim.burnTimer = 0f
                    sim.poisonTimer = 0f
                    sim.slowTimer = 0f
                }
                sim.adjustSkillXp(com.example.game.core.SkillId.HEALTH_CARE, med.skillXpGain, announce = false)
                sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.WOUND_CARE, med.woundCareXpGain, announce = false)
                if (itemId == ItemId.ANTISEPTIC_VIAL) {
                    sim.adjustSkillXp(com.example.game.core.SkillId.APPLIED_SCIENCE, 8, announce = false)
                    sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.PHARMACEUTICALS, 6, announce = false)
                }
                val medSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
                    com.example.game.core.CddaMovementAndTime.COST_USE_MEDICAL,
                    sim.cddaSpeed,
                )
                sim.advanceCddaTime(medSec)
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                val label = def?.name ?: "Medical Supply"
                sim.showToast("Used $label: +${"%.1f".format(med.healedAmount)} HP (+${med.skillXpGain} XP · +${"%.1f".format(medSec)}s)", 0xFF34D399)
                true
            }
            ItemId.DRIED_BERRIES -> {
                if (sim.health >= sim.maxHealth && sim.hunger >= 20f) return true
                sim.hunger = (sim.hunger + 5.0f).coerceAtMost(20f)
                sim.health = (sim.health + 3.0f).coerceAtMost(sim.maxHealth)
                sim.advanceCddaTime(
                    com.example.game.core.CddaMovementAndTime.actionSeconds(
                        com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
                        sim.cddaSpeed,
                    ),
                )
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, "Dried Berries", fallback = "Ate Dried Berries")
                true
            }
            ItemId.CANNED_FOOD -> {
                if (sim.health >= sim.maxHealth && sim.hunger >= 20f) return true
                sim.hunger = (sim.hunger + 7.0f).coerceAtMost(20f)
                sim.health = (sim.health + 2.0f).coerceAtMost(sim.maxHealth)
                sim.advanceCddaTime(
                    com.example.game.core.CddaMovementAndTime.actionSeconds(
                        com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
                        sim.cddaSpeed,
                    ),
                )
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, "Canned Food", fallback = "Ate Canned Food")
                true
            }
            ItemId.WATER_BOTTLE -> {
                if (sim.hunger >= 20f && sim.burnTimer <= 0f) return true
                sim.hunger = (sim.hunger + 4.0f).coerceAtMost(20f)
                sim.burnTimer = 0f
                sim.advanceCddaTime(
                    com.example.game.core.CddaMovementAndTime.actionSeconds(
                        com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
                        sim.cddaSpeed,
                    ),
                )
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_used_item, 0xFF38BDF8, "Water Bottle", fallback = "Drank Water Bottle")
                true
            }
            ItemId.MURKY_WATER -> {
                sim.hunger = (sim.hunger + 1.5f).coerceAtMost(20f)
                sim.poisonTimer = maxOf(sim.poisonTimer, 4.0f)
                sim.advanceCddaTime(
                    com.example.game.core.CddaMovementAndTime.actionSeconds(
                        com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
                        sim.cddaSpeed,
                    ),
                )
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast("Drank Murky Water — boil it first next time!", 0xFFF59E0B)
                true
            }
            ItemId.HERBAL_TEA,
            ItemId.COOKED_RATION,
            ItemId.BERRY_JAM,
            ItemId.PICKLED_HERBS,
            ItemId.CANNED_STEW,
            -> {
                val def = ItemRegistry.get(held.itemId) ?: return false
                if (sim.health >= sim.maxHealth && sim.hunger >= 20f && sim.stamina >= sim.maxStamina) return true
                sim.hunger = (sim.hunger + def.hungerAmount).coerceAtMost(20f)
                sim.health = (sim.health + def.healAmount).coerceAtMost(sim.maxHealth)
                if (held.itemId == ItemId.HERBAL_TEA) {
                    sim.stamina = (sim.stamina + 25f).coerceAtMost(sim.maxStamina)
                }
                sim.adjustSkillXp(com.example.game.core.SkillId.FOOD_HANDLING, 6, announce = false)
                sim.advanceCddaTime(
                    com.example.game.core.CddaMovementAndTime.actionSeconds(
                        com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
                        sim.cddaSpeed,
                    ),
                )
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, def.name, fallback = "Consumed ${def.name}")
                true
            }
            else -> false
        }
    }

    private fun consumeOne(held: InventorySlot) {
        val nc = held.count - 1
        sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
        sim.saveDirty = true
    }

    companion object {
        /** Helper for deterministic angled direction vectors when spawning showcase buckshot spreads. */
        fun spreadVelocity(
            baseSpeed: Float,
            yawRad: Float,
            pitchRad: Float,
        ): Triple<Float, Float, Float> {
            val cp = cos(pitchRad)
            return Triple(
                sin(yawRad) * cp * baseSpeed,
                sin(pitchRad) * baseSpeed,
                -cos(yawRad) * cp * baseSpeed,
            )
        }
    }
}
