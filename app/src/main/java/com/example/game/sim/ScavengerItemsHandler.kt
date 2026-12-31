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
        itemId == ItemId.PISTOL ||
            itemId == ItemId.SMG ||
            itemId == ItemId.SHOTGUN ||
            itemId == ItemId.RIFLE ||
            itemId == ItemId.GRENADE_LAUNCHER

    fun tryFireGun(itemId: Int, ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        if (!isFirearm(itemId)) return false
        if (sim.bowCooldown > 0f) return false

        val held = sim.slots[sim.selectedHotbarIndex]
        val isCdda = sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG
        if (isCdda && held.itemId == itemId && com.example.game.core.CddaFirearmSystem.isJammed(held)) {
            sim.audio.playHit(com.example.game.core.SoundKind.ORE)
            sim.bowCooldown = 0.25f
            sim.showToast("${ItemRegistry.nameOf(itemId)} is JAMMED! Tap Clear Jam", 0xFFEF4444)
            return false
        }
        val fireMode = if (isCdda && held.itemId == itemId) {
            com.example.game.core.CddaFirearmSystem.fireModeOf(held)
        } else {
            com.example.game.core.FirearmFireMode.SEMI
        }
        var ammoVariant = if (isCdda && held.itemId == itemId) {
            com.example.game.core.CddaFirearmSystem.ammoVariantOf(held)
        } else {
            com.example.game.core.AmmoVariant.STANDARD
        }
        val stdAmmoId = when (itemId) {
            ItemId.PISTOL, ItemId.SMG -> ItemId.AMMO_9MM
            ItemId.SHOTGUN -> ItemId.SHOTGUN_SHELLS
            ItemId.GRENADE_LAUNCHER -> ItemId.GRENADE_40MM
            else -> ItemId.RIFLE_ROUNDS
        }
        var preferredAmmoId = if (isCdda) {
            com.example.game.core.CddaFirearmSystem.ammoItemFor(itemId, ammoVariant)
        } else stdAmmoId
        // If pulling from pack (not chambered) and selected AP/HP ammo is empty, fall back gracefully to standard
        var usingChamber = held.itemId == itemId && held.durability > 0
        if (!usingChamber && InventoryOps.countOf(sim.slots, preferredAmmoId) <= 0) {
            if (preferredAmmoId != stdAmmoId && InventoryOps.countOf(sim.slots, stdAmmoId) > 0) {
                preferredAmmoId = stdAmmoId
                ammoVariant = com.example.game.core.AmmoVariant.STANDARD
                sim.showToast("Out of ${ItemRegistry.nameOf(com.example.game.core.CddaFirearmSystem.ammoItemFor(itemId, com.example.game.core.CddaFirearmSystem.ammoVariantOf(held)))} — firing standard", 0xFFF59E0B)
            } else {
                val ammoName = ItemRegistry.nameOf(preferredAmmoId)
                sim.showToast(R.string.toast_need_ammo, 0xFFF59E0B, ammoName, fallback = "Out of $ammoName!")
                return false
            }
        }

        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(itemId, sim.skills)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len
        val ndy = dy / len
        val ndz = dz / len

        // Orthonormal basis perpendicular to aim direction for crisp spread/recoil cones
        val rightLen = sqrt(ndz * ndz + ndx * ndx).coerceAtLeast(0.001f)
        val rx = -ndz / rightLen
        val rz = ndx / rightLen
        val ux = -ndy * rz
        val uy = ndz * rx - ndx * rz
        val uz = ndy * rx

        val spawnX = ox + ndx * 0.65f
        val spawnY = oy + ndy * 0.65f - 0.04f
        val spawnZ = oz + ndz * 0.65f

        val traitSpreadMult = if (isCdda) sim.effectiveStats.rangedSpreadMultiplier else 1f
        val modStats = if (isCdda && held.itemId == itemId) {
            com.example.game.core.CddaFirearmMods.effectiveStats(held)
        } else {
            com.example.game.core.FirearmEffectiveStats()
        }
        val aimShot = if (isCdda) sim.aimHazardHandler.consumeShotParams(held) else null
        val aimSpreadMult = if (aimShot != null) {
            val bilePenalty = if (sim.aimHazardHandler.hazardState.bileBlindnessSec > 0f) 2.2f else 1f
            aimShot.tier.dispersionMult * bilePenalty
        } else 1f
        val aimDmgMult = aimShot?.damageMultiplier ?: 1f
        val aimCritBonus = aimShot?.critChanceBonus ?: 0f
        val effCritChance = (profile.critChance + modStats.critBonus + aimCritBonus).coerceIn(0f, 0.95f)
        val effSpreadMult = profile.spreadMultiplier * traitSpreadMult * modStats.spreadMult * fireMode.spreadMult * aimSpreadMult
        val effCooldownMult = profile.cooldownMultiplier * modStats.cooldownMult * fireMode.cooldownMult
        val effDamageMult = profile.damageMultiplier * aimDmgMult

        var updatedHeld = held
        var shotsFired = 0
        var newlyJammed = false
        var finalFouling = if (isCdda && held.itemId == itemId) com.example.game.core.CddaFirearmSystem.foulingOf(held) else 0
        val maxShots = fireMode.roundsPerTrigger.coerceIn(1, 3)

        val penBudget = com.example.game.core.CddaFirearmSystem.initialPenetrationBudget(itemId, ammoVariant)
        val ricochetBudget = if (itemId == ItemId.SHOTGUN && ammoVariant != com.example.game.core.AmmoVariant.AP) 0 else 1
        val recoilProg = sim.skills.getProficiencyProgress(com.example.game.core.ProficiencyId.RECOIL_CONTROL).progress

        for (shotIdx in 0 until maxShots) {
            if (isCdda && updatedHeld.itemId == itemId && com.example.game.core.CddaFirearmSystem.isJammed(updatedHeld)) {
                break
            }
            usingChamber = updatedHeld.itemId == itemId && updatedHeld.durability > 0
            if (usingChamber) {
                updatedHeld = updatedHeld.copy(durability = (updatedHeld.durability - 1).coerceAtLeast(0))
                sim.slots[sim.selectedHotbarIndex] = updatedHeld
            } else {
                if (InventoryOps.countOf(sim.slots, preferredAmmoId) <= 0) break
                if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(preferredAmmoId, 1)))) break
            }
            shotsFired++
            val climbOffset = (sim.firearmRecoilClimbDeg * 0.017453292f).coerceIn(0f, 0.24f)

            when (itemId) {
                ItemId.PISTOL -> {
                    val speed = 38f * profile.velocityMultiplier
                    val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
                        7.5f, effDamageMult, effCritChance, profile.critMultiplier, sim.rng
                    )
                    val jitter = 0.018f * effSpreadMult
                    val sx = ndx + rx * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter) + ux * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter + climbOffset)
                    val sy = ndy + uy * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter + climbOffset)
                    val sz = ndz + rz * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter) + uz * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter + climbOffset)
                    val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.001f)
                    val p = Projectile(
                        x = spawnX, y = spawnY, z = spawnZ,
                        vx = (sx / sl) * speed, vy = (sy / sl) * speed + 0.3f, vz = (sz / sl) * speed,
                        damage = dmg, life = 2.5f, tileId = TileId.MAT_BRASS,
                        fromPlayer = true, gravity = 2.5f, kind = ProjectileKind.BULLET,
                        sourceItemId = itemId, isCrit = crit, ammoVariant = ammoVariant,
                        remainingPenetrations = penBudget, ricochetsLeft = ricochetBudget,
                    )
                    p.recordTrailPoint(spawnX, spawnY, spawnZ)
                    sim.projectiles.add(p)
                    sim.bowCooldown = 0.22f * effCooldownMult
                    sim.screenShake = maxOf(sim.screenShake, 0.14f)
                }
                ItemId.SMG -> {
                    val speed = 36f * profile.velocityMultiplier
                    val spread = 0.052f * effSpreadMult
                    val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
                        5.5f, effDamageMult, effCritChance, profile.critMultiplier, sim.rng
                    )
                    val jx = (sim.rng.nextFloat() - 0.5f) * 2f * spread
                    val jy = (sim.rng.nextFloat() - 0.5f) * 2f * spread + climbOffset
                    val sx = ndx + rx * jx + ux * jy
                    val sy = ndy + uy * jy
                    val sz = ndz + rz * jx + uz * jy
                    val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.001f)
                    val p = Projectile(
                        x = spawnX, y = spawnY, z = spawnZ,
                        vx = (sx / sl) * speed, vy = (sy / sl) * speed + 0.22f, vz = (sz / sl) * speed,
                        damage = dmg, life = 2.2f, tileId = TileId.MAT_BRASS,
                        fromPlayer = true, gravity = 2.8f, kind = ProjectileKind.BULLET,
                        sourceItemId = itemId, isCrit = crit, ammoVariant = ammoVariant,
                        remainingPenetrations = penBudget, ricochetsLeft = ricochetBudget,
                    )
                    p.recordTrailPoint(spawnX, spawnY, spawnZ)
                    sim.projectiles.add(p)
                    sim.bowCooldown = 0.10f * effCooldownMult
                    sim.screenShake = maxOf(sim.screenShake, 0.10f + shotIdx * 0.03f)
                    sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.RECOIL_CONTROL, 3, announce = false)
                }
                ItemId.SHOTGUN -> {
                    if (ammoVariant == com.example.game.core.AmmoVariant.AP) {
                        // AP Slug: single high-impact armor-piercing projectile
                        val speed = 44f * profile.velocityMultiplier
                        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
                            17.5f, effDamageMult, effCritChance, profile.critMultiplier, sim.rng
                        )
                        val p = Projectile(
                            x = spawnX, y = spawnY, z = spawnZ,
                            vx = ndx * speed, vy = (ndy + climbOffset * 0.8f) * speed + 0.2f, vz = ndz * speed,
                            damage = dmg, life = 2.2f, tileId = TileId.MAT_WORN_STEEL,
                            fromPlayer = true, gravity = 2.2f, kind = ProjectileKind.BULLET,
                            sourceItemId = itemId, isCrit = crit, ammoVariant = ammoVariant,
                            remainingPenetrations = penBudget, ricochetsLeft = ricochetBudget,
                        )
                        p.recordTrailPoint(spawnX, spawnY, spawnZ)
                        sim.projectiles.add(p)
                    } else {
                        val speed = 30f * profile.velocityMultiplier
                        val spreadScale = effSpreadMult
                        val offsets = listOf(
                            0f to 0f,
                            0.065f to 0.015f,
                            -0.065f to 0.015f,
                            0.025f to 0.055f,
                            -0.025f to -0.050f,
                        )
                        for ((oxs, oys) in offsets) {
                            val sx = ndx + rx * (oxs * spreadScale) + ux * (oys * spreadScale + climbOffset * 0.7f)
                            val sy = ndy + uy * (oys * spreadScale + climbOffset * 0.7f)
                            val sz = ndz + rz * (oxs * spreadScale) + uz * (oys * spreadScale + climbOffset * 0.7f)
                            val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.001f)
                            val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
                                3.5f, effDamageMult, effCritChance, profile.critMultiplier, sim.rng
                            )
                            val p = Projectile(
                                x = spawnX, y = spawnY, z = spawnZ,
                                vx = (sx / sl) * speed, vy = (sy / sl) * speed + 0.4f, vz = (sz / sl) * speed,
                                damage = dmg, life = 1.8f, tileId = TileId.MAT_WORN_STEEL,
                                fromPlayer = true, gravity = 4.0f, kind = ProjectileKind.PELLET,
                                sourceItemId = itemId, isCrit = crit, ammoVariant = ammoVariant,
                                remainingPenetrations = 0, ricochetsLeft = 0,
                            )
                            p.recordTrailPoint(spawnX, spawnY, spawnZ)
                            sim.projectiles.add(p)
                        }
                    }
                    sim.bowCooldown = 0.55f * effCooldownMult
                    sim.screenShake = maxOf(sim.screenShake, 0.30f)
                }
                ItemId.GRENADE_LAUNCHER -> {
                    val speed = 22f * profile.velocityMultiplier
                    val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
                        18.5f, effDamageMult, effCritChance, profile.critMultiplier, sim.rng
                    )
                    val g = Projectile(
                        x = spawnX, y = spawnY, z = spawnZ,
                        vx = ndx * speed, vy = ndy * speed + 2.4f, vz = ndz * speed,
                        damage = dmg, life = 3.2f, tileId = TileId.SWATCH_GOLD,
                        fromPlayer = true, gravity = 12f, kind = ProjectileKind.GRENADE,
                        fuseTimer = 2.4f, bouncesLeft = 0,
                        sourceItemId = itemId, isCrit = crit,
                    )
                    g.recordTrailPoint(spawnX, spawnY, spawnZ)
                    sim.projectiles.add(g)
                    sim.bowCooldown = 0.68f * effCooldownMult
                    sim.screenShake = maxOf(sim.screenShake, 0.34f)
                    sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.ORDNANCE_HANDLING, 6, announce = false)
                }
                else -> {
                    val speed = 52f * profile.velocityMultiplier
                    val jitter = if (shotIdx > 0) 0.018f * effSpreadMult else 0f
                    val sx = ndx + rx * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter)
                    val sy = ndy + uy * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter + climbOffset)
                    val sz = ndz + rz * ((sim.rng.nextFloat() - 0.5f) * 2f * jitter)
                    val sl = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(0.001f)
                    val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
                        14.0f, effDamageMult, effCritChance, profile.critMultiplier, sim.rng
                    )
                    val p = Projectile(
                        x = spawnX, y = spawnY, z = spawnZ,
                        vx = (sx / sl) * speed, vy = (sy / sl) * speed + 0.15f, vz = (sz / sl) * speed,
                        damage = dmg, life = 3.0f, tileId = TileId.MAT_BRASS,
                        fromPlayer = true, gravity = 1.5f, kind = ProjectileKind.BULLET,
                        sourceItemId = itemId, isCrit = crit, ammoVariant = ammoVariant,
                        remainingPenetrations = penBudget, ricochetsLeft = ricochetBudget,
                    )
                    p.recordTrailPoint(spawnX, spawnY, spawnZ)
                    sim.projectiles.add(p)
                    sim.bowCooldown = 0.40f * effCooldownMult
                    sim.screenShake = maxOf(sim.screenShake, 0.22f + shotIdx * 0.04f)
                }
            }
            if (isCdda && itemId != ItemId.GRENADE_LAUNCHER) {
                val kick = com.example.game.core.CddaFirearmSystem.recoilClimbKickDeg(
                    itemId = itemId,
                    fireMode = fireMode,
                    recoilControlProgress = recoilProg,
                    modCooldownMult = modStats.cooldownMult,
                )
                sim.firearmRecoilClimbDeg = (sim.firearmRecoilClimbDeg + kick).coerceAtMost(12f)
            }

            if (isCdda && updatedHeld.itemId == itemId) {
                val skillLv = sim.skills.getLevel(profile.weaponSkill)
                val foulRes = com.example.game.core.CddaFirearmSystem.applyShotFoulingAndJamRoll(updatedHeld, skillLv, sim.rng)
                updatedHeld = foulRes.updatedSlot
                sim.slots[sim.selectedHotbarIndex] = updatedHeld
                finalFouling = foulRes.fouling
                if (foulRes.newlyJammed) newlyJammed = true
            }

            // Spent brass / shotgun hull retrieval
            if (isCdda && (itemId == ItemId.PISTOL || itemId == ItemId.SMG || itemId == ItemId.RIFLE)) {
                if (modStats.catchesBrass) {
                    val caught = sim.addCddaItem(ItemId.BRASS_CASING, 1)
                    if (caught <= 0) {
                        val fx = kotlin.math.floor(sim.playerX.toDouble()).toInt()
                        val fy = kotlin.math.floor(sim.playerY.toDouble()).toInt()
                        val fz = kotlin.math.floor(sim.playerZ.toDouble()).toInt()
                        sim.cddaFloorBrass.ejectBrass(fx, fy, fz, 1)
                    }
                } else {
                    val ejectX = kotlin.math.floor((sim.playerX + rx * 0.65f).toDouble()).toInt()
                    val ejectY = kotlin.math.floor(sim.playerY.toDouble()).toInt()
                    val ejectZ = kotlin.math.floor((sim.playerZ + rz * 0.65f).toDouble()).toInt()
                    sim.cddaFloorBrass.ejectBrass(ejectX, ejectY, ejectZ, 1)
                }
            } else if (isCdda && itemId == ItemId.SHOTGUN) {
                if (modStats.catchesBrass) {
                    val caught = sim.addCddaItem(ItemId.SHOTGUN_HULL, 1)
                    if (caught <= 0) {
                        val fx = kotlin.math.floor(sim.playerX.toDouble()).toInt()
                        val fy = kotlin.math.floor(sim.playerY.toDouble()).toInt()
                        val fz = kotlin.math.floor(sim.playerZ.toDouble()).toInt()
                        sim.cddaFloorBrass.ejectShotgunHull(fx, fy, fz, 1)
                    }
                } else {
                    val ejectX = kotlin.math.floor((sim.playerX + rx * 0.65f).toDouble()).toInt()
                    val ejectY = kotlin.math.floor(sim.playerY.toDouble()).toInt()
                    val ejectZ = kotlin.math.floor((sim.playerZ + rz * 0.65f).toDouble()).toInt()
                    sim.cddaFloorBrass.ejectShotgunHull(ejectX, ejectY, ejectZ, 1)
                }
            }
        }
        if (shotsFired <= 0) return false

        // Positive-only fire XP so even missed shots train Marksmanship + weapon skill
        sim.adjustSkillXp(com.example.game.core.SkillId.MARKSMANSHIP, profile.fireMarksmanshipXp * shotsFired, announce = false)
        sim.adjustSkillXp(profile.weaponSkill, profile.fireWeaponXp * shotsFired, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.MARKSMANS_EYE, 3 * shotsFired, announce = false)
        val gunNoiseDb = when (itemId) {
            ItemId.PISTOL -> 78f
            ItemId.SMG -> 82f
            ItemId.SHOTGUN -> 94f
            ItemId.GRENADE_LAUNCHER -> 84f
            else -> 92f
        } * modStats.noiseMult * fireMode.noiseMult
        sim.zombieAndStealthSystem.emitNoise(spawnX, spawnY, spawnZ, gunNoiseDb)
        if (isCdda) {
            val indoors = sim.zombieAndStealthSystem.isPlayerSheltered()
            val tinnitusDur = com.example.game.core.CddaAcousticAndSensory.tinnitusDurationForDb(
                effectiveDb = gunNoiseDb,
                indoors = indoors,
                earplugsActive = sim.cddaSurvival.earplugsActive,
            )
            if (tinnitusDur > 0f) {
                sim.cddaSurvival.tinnitusSeconds = maxOf(
                    sim.cddaSurvival.tinnitusSeconds,
                    tinnitusDur,
                ).coerceAtMost(com.example.game.core.CddaAcousticAndSensory.MAX_TINNITUS_SECONDS)
                sim.showToast("Ears ringing! Wear Earplugs indoors or when firing heavy guns.", 0xFFF59E0B)
            } else if (sim.cddaSurvival.earplugsActive && gunNoiseDb >= com.example.game.core.CddaAcousticAndSensory.TINNITUS_THRESHOLD_INDOOR_DB) {
                sim.showToast("Earplugs muffled gunfire blast", 0xFF22D3EE)
            }
        }
        if (newlyJammed) {
            sim.audio.playHit(com.example.game.core.SoundKind.ORE)
            sim.showToast("${ItemRegistry.nameOf(itemId)} JAMMED! (Fouling $finalFouling%)", 0xFFEF4444)
        }
        sim.spawnBlockParticles(spawnX, spawnY, spawnZ, TileId.SWATCH_GOLD, 2 + shotsFired, 0.9f)
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    fun tryThrowGrenade(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.FRAG_GRENADE || held.count <= 0) return false
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.FRAG_GRENADE, sim.skills)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len
        val ndy = dy / len
        val ndz = dz / len
        val speed = 13f * profile.velocityMultiplier
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            16.0f, profile.damageMultiplier, profile.critChance, profile.critMultiplier, sim.rng
        )
        val g = Projectile(
            x = ox + ndx * 0.6f,
            y = oy + ndy * 0.6f,
            z = oz + ndz * 0.6f,
            vx = ndx * speed,
            vy = ndy * speed + 2.6f,
            vz = ndz * speed,
            damage = dmg,
            life = 3.5f,
            tileId = TileId.MAT_OLIVE_DRAB,
            fromPlayer = true,
            gravity = 14f,
            kind = ProjectileKind.GRENADE,
            fuseTimer = 1.4f,
            bouncesLeft = 2,
            sourceItemId = ItemId.FRAG_GRENADE,
            isCrit = crit,
        )
        g.recordTrailPoint(g.x, g.y, g.z)
        sim.projectiles.add(g)
        sim.adjustSkillXp(com.example.game.core.SkillId.THROWING, profile.fireWeaponXp, announce = false)
        sim.adjustSkillXp(com.example.game.core.SkillId.MARKSMANSHIP, profile.fireMarksmanshipXp, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.ORDNANCE_HANDLING, 5, announce = false)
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
        sim.blockDamageSystem.applyExplosion(
            cx = p.x,
            cy = p.y,
            cz = p.z,
            radius = radius,
            peakBlockDamage = (peakDmg * 3.2f).coerceAtLeast(42f),
            itemDestroyRadius = 2.4f,
            vaporizeDropRadius = 1.7f,
        )
        sim.zombieAndStealthSystem.applyExplosionToZombies(p.x, p.y, p.z, radius, peakDmg)

        val animalHits = sim.animals.toList()
        for (a in animalHits) {
            val dist = sqrt((a.x - p.x) * (a.x - p.x) + (a.y + 0.5f - p.y) * (a.y + 0.5f - p.y) + (a.z - p.z) * (a.z - p.z))
            if (dist < radius) {
                val falloff = (1f - dist / radius).coerceIn(0.15f, 1f)
                sim.combatAndAiSystem.applyDamageToAnimal(
                    a,
                    peakDmg * falloff,
                    hitZone = com.example.game.core.CreatureBodyPartMath.pickExplosionZone(sim.rng),
                )
            }
        }
        val boss = sim.activeBoss
        if (boss != null) {
            val dist = sqrt((boss.x - p.x) * (boss.x - p.x) + (boss.y + 1.0f - p.y) * (boss.y + 1.0f - p.y) + (boss.z - p.z) * (boss.z - p.z))
            if (dist < radius + 0.8f) {
                val falloff = (1f - dist / (radius + 0.8f)).coerceIn(0.2f, 1f)
                sim.combatAndAiSystem.applyDamageToBoss(
                    boss,
                    peakDmg * falloff,
                    hitZone = com.example.game.core.CreatureBodyPartMath.pickExplosionZone(sim.rng),
                )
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
                sim.combatAndAiSystem.applyDamageToDragon(
                    dragon,
                    peakDmg * falloff,
                    hitZone = com.example.game.core.CreatureBodyPartMath.pickExplosionZone(sim.rng),
                )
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
        if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG && pDist < 14f) {
            val blastDb = com.example.game.core.CddaAcousticAndSensory.attenuatedNoiseDb(
                world = sim.world,
                x1 = p.x,
                y1 = p.y,
                z1 = p.z,
                x2 = sim.playerX,
                y2 = sim.playerY + 1.2f,
                z2 = sim.playerZ,
                sourceDb = (108f - pDist * 2.1f).coerceAtLeast(0f),
            )
            val indoors = sim.zombieAndStealthSystem.isPlayerSheltered()
            val tinDur = com.example.game.core.CddaAcousticAndSensory.tinnitusDurationForDb(
                effectiveDb = blastDb,
                indoors = indoors,
                earplugsActive = sim.cddaSurvival.earplugsActive,
            )
            if (tinDur > 0f) {
                sim.cddaSurvival.tinnitusSeconds = maxOf(
                    sim.cddaSurvival.tinnitusSeconds,
                    tinDur,
                ).coerceAtMost(com.example.game.core.CddaAcousticAndSensory.MAX_TINNITUS_SECONDS)
                sim.showToast("Explosion deafened your ears! (${tinDur.toInt()}s tinnitus)", 0xFFF59E0B)
            }
        }
    }

    fun tryThrowMolotov(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.MOLOTOV_COCKTAIL || held.count <= 0) return false
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.FRAG_GRENADE, sim.skills)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len; val ndy = dy / len; val ndz = dz / len
        val speed = 13.5f * profile.velocityMultiplier
        val m = Projectile(
            x = ox + ndx * 0.6f, y = oy + ndy * 0.6f, z = oz + ndz * 0.6f,
            vx = ndx * speed, vy = ndy * speed + 2.5f, vz = ndz * speed,
            damage = 14f * profile.damageMultiplier,
            life = 3.2f,
            tileId = TileId.SWATCH_FIRE,
            fromPlayer = true,
            gravity = 13.5f,
            kind = ProjectileKind.MOLOTOV,
            fuseTimer = 2.6f,
            bouncesLeft = 0,
            sourceItemId = ItemId.MOLOTOV_COCKTAIL,
        )
        m.recordTrailPoint(m.x, m.y, m.z)
        sim.projectiles.add(m)
        sim.adjustSkillXp(com.example.game.core.SkillId.THROWING, 5, announce = false)
        consumeOne(held)
        sim.swingProgress = 1f
        sim.audio.playSword()
        return true
    }

    fun detonateMolotov(p: Projectile) {
        val bx = kotlin.math.floor(p.x).toInt()
        val by = kotlin.math.floor(p.y).toInt()
        val bz = kotlin.math.floor(p.z).toInt()
        sim.farmingAndFireSystem.spawnMolotovSplash(bx, by, bz)
        sim.spawnBlockParticles(p.x, p.y + 0.2f, p.z, TileId.FIRE, 20, 1.0f)
        sim.audio.playHit(com.example.game.core.SoundKind.GLASS)
        sim.zombieAndStealthSystem.emitNoise(p.x, p.y, p.z, 48f)
        val burnRadius = 2.8f
        for (z in sim.zombieAndStealthSystem.zombies.toList()) {
            val d = sqrt((z.x - p.x) * (z.x - p.x) + (z.y + 0.7f - p.y) * (z.y + 0.7f - p.y) + (z.z - p.z) * (z.z - p.z))
            if (d <= burnRadius) {
                val falloff = (1f - d / burnRadius).coerceIn(0.3f, 1f)
                sim.zombieAndStealthSystem.damageZombie(z, p.damage * falloff)
            }
        }
        sim.showToast("Molotov shattered — fire spreading!", 0xFFF97316)
    }

    fun tryThrowSmokeGrenade(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.SMOKE_GRENADE || held.count <= 0) return false
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.FRAG_GRENADE, sim.skills)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len; val ndy = dy / len; val ndz = dz / len
        val speed = 13.0f * profile.velocityMultiplier
        val g = Projectile(
            x = ox + ndx * 0.6f, y = oy + ndy * 0.6f, z = oz + ndz * 0.6f,
            vx = ndx * speed, vy = ndy * speed + 2.4f, vz = ndz * speed,
            damage = 0f,
            life = 3.4f,
            tileId = TileId.COBBLE,
            fromPlayer = true,
            gravity = 13.5f,
            kind = ProjectileKind.SMOKE_CANISTER,
            fuseTimer = 1.1f,
            bouncesLeft = 2,
            sourceItemId = ItemId.SMOKE_GRENADE,
        )
        g.recordTrailPoint(g.x, g.y, g.z)
        sim.projectiles.add(g)
        sim.adjustSkillXp(com.example.game.core.SkillId.THROWING, 4, announce = false)
        consumeOne(held)
        sim.swingProgress = 1f
        sim.audio.playSword()
        return true
    }

    fun detonateSmokeCanister(p: Projectile) {
        sim.farmingAndFireSystem.spawnTacticalSmokeCloud(
            x = p.x,
            y = p.y.coerceAtLeast(0.2f),
            z = p.z,
            radius = com.example.game.core.CddaRoomClearingRules.SMOKE_GRENADE_RADIUS,
            durationSec = com.example.game.core.CddaRoomClearingRules.SMOKE_GRENADE_DURATION_SEC,
            peakDensity = 0.94f,
        )
        sim.audio.playLeverClick()
        sim.zombieAndStealthSystem.emitNoise(p.x, p.y, p.z, 22f)
        sim.showToast("Smoke screen deployed — sightlines blocked!", 0xFF94A3B8)
    }

    fun tryThrowNoisemaker(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != ItemId.WINDUP_NOISEMAKER || held.count <= 0) return false
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.FRAG_GRENADE, sim.skills)
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len; val ndy = dy / len; val ndz = dz / len
        val speed = 12.0f * profile.velocityMultiplier
        val n = Projectile(
            x = ox + ndx * 0.6f, y = oy + ndy * 0.6f, z = oz + ndz * 0.6f,
            vx = ndx * speed, vy = ndy * speed + 2.2f, vz = ndz * speed,
            damage = 0f,
            life = 3.0f,
            tileId = TileId.GOLD_BLOCK,
            fromPlayer = true,
            gravity = 14.0f,
            kind = ProjectileKind.NOISEMAKER,
            fuseTimer = 1.6f,
            bouncesLeft = 1,
            sourceItemId = ItemId.WINDUP_NOISEMAKER,
        )
        n.recordTrailPoint(n.x, n.y, n.z)
        sim.projectiles.add(n)
        sim.adjustSkillXp(com.example.game.core.SkillId.THROWING, 4, announce = false)
        consumeOne(held)
        sim.swingProgress = 1f
        sim.audio.playLeverClick()
        return true
    }

    /** Fires the silent Survival Longbow (Wood / Broadhead / Fire Arrow) or Compound Crossbow (Steel Bolt). */
    fun tryFireCddaBowOrCrossbow(
        itemId: Int,
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
    ): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        val isCrossbow = itemId == ItemId.COMPOUND_CROSSBOW
        if (!isCrossbow && itemId != ItemId.SURVIVAL_LONGBOW) return false
        if (sim.bowCooldown > 0f) return false

        val chosen = com.example.game.core.BowAmmoType.resolveUsableAmmo(
            sim.slots,
            sim.selectedBowAmmo,
            forCrossbow = isCrossbow,
        )
        if (chosen == null) {
            val missingName = if (isCrossbow) ItemRegistry.nameOf(ItemId.STEEL_BOLT) else "arrows"
            sim.showToast("Out of $missingName!", 0xFFF59E0B)
            return false
        }
        if (!isCrossbow) sim.selectedBowAmmo = chosen
        val ammoId = chosen.itemId
        if (!InventoryOps.deduct(sim.slots, listOf(RecipeIngredient(ammoId, 1)))) return false

        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len; val ndy = dy / len; val ndz = dz / len
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.BOW, sim.skills)
        val baseDmg = (if (isCrossbow) 16.5f else 11.5f) * chosen.damageMult
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            baseDmg, profile.damageMultiplier, profile.critChance + if (isCrossbow) 0.08f else 0.04f, profile.critMultiplier, sim.rng,
        )
        val speed = (if (isCrossbow) 36f else 27f) * profile.velocityMultiplier
        val pKind = when (chosen) {
            com.example.game.core.BowAmmoType.BROADHEAD_ARROW -> ProjectileKind.BROADHEAD_ARROW
            com.example.game.core.BowAmmoType.FIRE_ARROW -> ProjectileKind.FIRE_ARROW
            com.example.game.core.BowAmmoType.STEEL_BOLT -> ProjectileKind.STEEL_BOLT
            com.example.game.core.BowAmmoType.WOOD_ARROW -> ProjectileKind.WOOD_ARROW
        }
        val proj = Projectile(
            x = ox + ndx * 0.65f,
            y = oy + ndy * 0.65f - 0.03f,
            z = oz + ndz * 0.65f,
            vx = ndx * speed,
            vy = ndy * speed + if (isCrossbow) 0.7f else 1.5f,
            vz = ndz * speed,
            damage = dmg,
            life = 3.5f,
            tileId = when (chosen) {
                com.example.game.core.BowAmmoType.BROADHEAD_ARROW -> TileId.MAT_FORGED_IRON
                com.example.game.core.BowAmmoType.FIRE_ARROW -> TileId.SWATCH_FIRE
                com.example.game.core.BowAmmoType.STEEL_BOLT -> TileId.MAT_WORN_STEEL
                com.example.game.core.BowAmmoType.WOOD_ARROW -> TileId.SWATCH_WOOD
            },
            fromPlayer = true,
            gravity = if (isCrossbow) 5.5f else 9.5f,
            kind = pKind,
            sourceItemId = ammoId,
            isCrit = crit,
            ammoVariant = if (chosen.armorPiercing) {
                com.example.game.core.AmmoVariant.AP
            } else {
                com.example.game.core.AmmoVariant.STANDARD
            },
        )
        proj.recordTrailPoint(proj.x, proj.y, proj.z)
        sim.projectiles.add(proj)

        val noiseDb = if (isCrossbow) 14f else 11f
        sim.zombieAndStealthSystem.emitNoise(proj.x, proj.y, proj.z, noiseDb)
        sim.adjustSkillXp(com.example.game.core.SkillId.ARCHERY, if (isCrossbow) 4 else 6, announce = false)
        sim.adjustSkillXp(com.example.game.core.SkillId.MARKSMANSHIP, 4, announce = false)
        sim.adjustProficiencyXp(com.example.game.core.ProficiencyId.MARKSMANS_EYE, 3, announce = false)

        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId == itemId && held.durability > 0) {
            val nd = held.durability - 1
            sim.slots[sim.selectedHotbarIndex] = if (nd <= 0) {
                sim.showToast("${ItemRegistry.nameOf(itemId)} broke!", 0xFFEF4444)
                InventorySlot()
            } else {
                held.copy(durability = nd)
            }
        }
        sim.bowCooldown = (if (isCrossbow) 0.72f else 0.48f) * profile.cooldownMultiplier
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    /** Launches a silent parabolic Throwing Knife or Steel Javelin along the shared ThrowSpec curve. */
    fun tryThrowKnifeOrJavelin(
        itemId: Int,
        ox: Float,
        oy: Float,
        oz: Float,
        dx: Float,
        dy: Float,
        dz: Float,
    ): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
        val spec = com.example.game.core.CddaBallisticsAndThrowing.specFor(itemId) ?: return false
        val held = sim.slots[sim.selectedHotbarIndex]
        if (held.itemId != itemId || held.count <= 0) return false
        if (sim.bowCooldown > 0f) return false
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.001f)
        val ndx = dx / len; val ndy = dy / len; val ndz = dz / len
        val profile = com.example.game.core.CombatSkillResolver.rangedProfile(ItemId.FRAG_GRENADE, sim.skills)
        val (dmg, crit) = com.example.game.core.CombatSkillResolver.resolveHitDamage(
            spec.damage, profile.damageMultiplier, profile.critChance + 0.08f, profile.critMultiplier, sim.rng,
        )
        val isJavelin = itemId == ItemId.STEEL_JAVELIN
        val proj = Projectile(
            x = ox + ndx * 0.55f,
            y = oy + ndy * 0.55f - 0.06f,
            z = oz + ndz * 0.55f,
            vx = ndx * spec.speed,
            vy = ndy * spec.speed + spec.upBoost,
            vz = ndz * spec.speed,
            damage = dmg,
            life = spec.maxLife,
            tileId = if (isJavelin) TileId.MAT_WORN_STEEL else TileId.MAT_FORGED_IRON,
            fromPlayer = true,
            gravity = spec.gravity,
            kind = if (isJavelin) ProjectileKind.STEEL_JAVELIN else ProjectileKind.THROWING_KNIFE,
            sourceItemId = itemId,
            isCrit = crit,
            ammoVariant = if (isJavelin) com.example.game.core.AmmoVariant.AP else com.example.game.core.AmmoVariant.STANDARD,
        )
        proj.recordTrailPoint(proj.x, proj.y, proj.z)
        sim.projectiles.add(proj)
        sim.zombieAndStealthSystem.emitNoise(proj.x, proj.y, proj.z, spec.noiseDb)
        sim.adjustSkillXp(com.example.game.core.SkillId.THROWING, if (isJavelin) 7 else 5, announce = false)
        consumeOne(held)
        sim.bowCooldown = if (isJavelin) 0.52f else 0.34f
        sim.swingProgress = 1f
        sim.audio.playSword()
        sim.saveDirty = true
        return true
    }

    /** Returns true if the held item was recognized and handled as a scavenger utility or ration. */
    fun tryUseUtilityOrSupply(itemId: Int): Boolean {
        if (sim.isHandsOccupiedForTraversal()) {
            sim.notifyHandsOccupied()
            return false
        }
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
            ItemId.EARPLUGS -> {
                if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) return false
                sim.toggleEarplugs()
                true
            }
            ItemId.WATER_JERRYCAN,
            ItemId.COOKING_POT,
            ItemId.METAL_CANTEEN,
            -> {
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    if (sim.tier5Handler.drinkLiquidSlot(sim.selectedHotbarIndex)) {
                        sim.swingProgress = 1f
                    }
                    return true
                }
                false
            }
            in com.example.game.core.CddaSurvivalState.MEDICAL_ITEM_ID_SET -> {
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    val outcome = sim.applyCddaMedicalItem(itemId, targetLimb = null, consumeFromSlotIndex = sim.selectedHotbarIndex)
                    if (outcome.applied) {
                        sim.swingProgress = 1f
                    }
                    return true
                }
                if (!com.example.game.core.CddaSurvivalState.isWoundHealerItem(itemId)) return true
                val hasStatus = sim.burnTimer > 0f || sim.poisonTimer > 0f || sim.slowTimer > 0f
                val clearsStatus = itemId == ItemId.MEDKIT || itemId == ItemId.TRAUMA_KIT || itemId == ItemId.ANTISEPTIC_VIAL
                if (sim.health >= sim.maxHealth && (!clearsStatus || !hasStatus)) return true
                val def = ItemRegistry.get(itemId)
                val baseHeal = def?.healAmount?.takeIf { it > 0f } ?: 6.0f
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
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                val label = def?.name ?: "Medical Supply"
                sim.showToast("Used $label: +${"%.1f".format(med.healedAmount)} HP", 0xFF34D399)
                true
            }
            ItemId.DRIED_BERRIES -> {
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    if (sim.consumeCddaFoodSlot(sim.selectedHotbarIndex)) sim.swingProgress = 1f
                    return true
                }
                if (sim.health >= sim.maxHealth && sim.hunger >= 20f) return true
                sim.hunger = (sim.hunger + 5.0f).coerceAtMost(20f)
                sim.health = (sim.health + 3.0f).coerceAtMost(sim.maxHealth)
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, "Dried Berries", fallback = "Ate Dried Berries")
                true
            }
            ItemId.CANNED_FOOD -> {
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    if (sim.consumeCddaFoodSlot(sim.selectedHotbarIndex)) sim.swingProgress = 1f
                    return true
                }
                if (sim.health >= sim.maxHealth && sim.hunger >= 20f) return true
                sim.hunger = (sim.hunger + 7.0f).coerceAtMost(20f)
                sim.health = (sim.health + 2.0f).coerceAtMost(sim.maxHealth)
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, "Canned Food", fallback = "Ate Canned Food")
                true
            }
            ItemId.WATER_BOTTLE, ItemId.MURKY_WATER -> {
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    val outcome = sim.applyCddaHydrationItem(itemId, consumeFromSlotIndex = sim.selectedHotbarIndex)
                    if (outcome.applied) sim.swingProgress = 1f
                    return true
                }
                if (itemId == ItemId.WATER_BOTTLE) {
                    if (sim.hunger >= 20f && sim.burnTimer <= 0f) return true
                    sim.hunger = (sim.hunger + 4.0f).coerceAtMost(20f)
                    sim.burnTimer = 0f
                    consumeOne(held)
                    sim.swingProgress = 1f
                    sim.audio.playPickup()
                    sim.showToast(R.string.toast_used_item, 0xFF38BDF8, "Water Bottle", fallback = "Drank Water Bottle")
                } else {
                    sim.hunger = (sim.hunger + 1.5f).coerceAtMost(20f)
                    sim.poisonTimer = maxOf(sim.poisonTimer, 4.0f)
                    consumeOne(held)
                    sim.swingProgress = 1f
                    sim.audio.playPickup()
                    sim.showToast("Drank Murky Water — boil it first next time!", 0xFFF59E0B)
                }
                true
            }
            ItemId.HERBAL_TEA,
            ItemId.COOKED_RATION,
            ItemId.BERRY_JAM,
            ItemId.PICKLED_HERBS,
            ItemId.CANNED_STEW,
            ItemId.SMOKED_RATION,
            ItemId.PRESERVED_MEAL,
            -> {
                val def = ItemRegistry.get(held.itemId) ?: return false
                if (sim.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                    if (itemId == ItemId.HERBAL_TEA) {
                        val outcome = sim.applyCddaHydrationItem(itemId, consumeFromSlotIndex = sim.selectedHotbarIndex)
                        if (outcome.applied) sim.swingProgress = 1f
                    } else if (sim.consumeCddaFoodSlot(sim.selectedHotbarIndex)) {
                        sim.swingProgress = 1f
                    }
                    return true
                }
                if (sim.health >= sim.maxHealth && sim.hunger >= 20f && sim.stamina >= sim.maxStamina) return true
                sim.hunger = (sim.hunger + def.hungerAmount).coerceAtMost(20f)
                sim.health = (sim.health + def.healAmount).coerceAtMost(sim.maxHealth)
                consumeOne(held)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.showToast(R.string.toast_ate_food, 0xFF34D399, def.name, fallback = "Consumed ${def.name}")
                true
            }
            ItemId.SIGNAL_RADIO,
            ItemId.CAMP_FLARE,
            ItemId.REPAIR_KIT,
            ItemId.SEWING_KIT,
            -> CddaFieldUtilities.tryUse(sim, itemId, sim.selectedHotbarIndex)
            ItemId.ROAD_MAP,
            ItemId.METRO_MAP,
            ItemId.LAB_BLUEPRINT,
            -> tryUseMapItem(itemId, sim.selectedHotbarIndex)
            ItemId.GUN_CLEANING_KIT -> {
                sim.progressionAndLootSystem.startCleanFirearm(sim.selectedHotbarIndex)
                true
            }
            else -> when {
                com.example.game.core.CddaBookCatalog.isBook(itemId) -> {
                    sim.progressionAndLootSystem.startReadBook(sim.selectedHotbarIndex)
                    true
                }
                com.example.game.core.CddaFirearmSystem.isSpareMagazine(itemId) -> {
                    sim.progressionAndLootSystem.handleReloadSlot(sim.selectedHotbarIndex)
                    true
                }
                else -> false
            }
        }
    }

    fun tryUseMapItem(itemId: Int, slotIndex: Int): Boolean {
        if (slotIndex !in sim.slots.indices) return false
        val slot = sim.slots[slotIndex]
        if (slot.itemId != itemId || slot.count <= 0) return false
        if (sim.worldMode != com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) return false
        val omX = com.example.game.core.OvermapBlueprint.worldToOvermapX(kotlin.math.floor(sim.playerX).toInt())
        val omZ = com.example.game.core.OvermapBlueprint.worldToOvermapZ(kotlin.math.floor(sim.playerZ).toInt())
        when (itemId) {
            ItemId.ROAD_MAP -> {
                val revealed = sim.overmapState.scoutCircle(
                    omX, omZ, com.example.game.core.OvermapZTier.SURFACE, radius = 8,
                )
                sim.adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, 10, announce = false)
                sim.showToast(
                    "Road Map studied: revealed $revealed surface sectors!",
                    0xFF38BDF8,
                )
            }
            ItemId.METRO_MAP -> {
                val revealed = sim.overmapState.scoutCircle(
                    omX, omZ, com.example.game.core.OvermapZTier.SHALLOW_SUB, radius = 12,
                )
                val stations = sim.overmapState.scoutMatchingPois(
                    worldSeed = sim.world.worldSeed,
                    centerOmX = omX,
                    centerOmZ = omZ,
                    targetTier = com.example.game.core.OvermapZTier.SHALLOW_SUB,
                    searchRadius = 18,
                ) { it.isSubwayStation }
                for (st in stations) {
                    if (sim.overmapState.noteAt(st.omX, st.omZ, com.example.game.core.OvermapZTier.SHALLOW_SUB) == null) {
                        sim.overmapState.addNote(
                            st.omX,
                            st.omZ,
                            com.example.game.core.OvermapZTier.SHALLOW_SUB,
                            "Subway Station",
                            0xFFF59E0B,
                        )
                    }
                }
                sim.adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, 12, announce = false)
                sim.showToast(
                    "Metro Map studied: ${stations.size} stations & $revealed subsurface sectors!",
                    0xFFF59E0B,
                )
            }
            ItemId.LAB_BLUEPRINT -> {
                val revealed = sim.overmapState.scoutCircle(
                    omX, omZ, com.example.game.core.OvermapZTier.DEEP_SUB, radius = 14,
                )
                val pois = sim.overmapState.scoutMatchingPois(
                    worldSeed = sim.world.worldSeed,
                    centerOmX = omX,
                    centerOmZ = omZ,
                    targetTier = com.example.game.core.OvermapZTier.DEEP_SUB,
                    searchRadius = 24,
                ) {
                    it.special == com.example.game.core.OvermapSpecialKind.SCIENCE_LAB ||
                        it.special == com.example.game.core.OvermapSpecialKind.MILITARY_BUNKER
                }
                for (poi in pois) {
                    if (sim.overmapState.noteAt(poi.omX, poi.omZ, com.example.game.core.OvermapZTier.DEEP_SUB) == null) {
                        val accent = if (poi.special == com.example.game.core.OvermapSpecialKind.SCIENCE_LAB) {
                            0xFF22D3EE
                        } else {
                            0xFFEF4444
                        }
                        sim.overmapState.addNote(
                            poi.omX,
                            poi.omZ,
                            com.example.game.core.OvermapZTier.DEEP_SUB,
                            poi.special.displayName,
                            accent,
                        )
                    }
                }
                sim.adjustSkillXp(com.example.game.core.SkillId.ELECTRONICS, 14, announce = false)
                sim.adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, 8, announce = false)
                sim.showToast(
                    "Lab Blueprint decoded: ${pois.size} bunker/lab site(s) & $revealed deep sectors!",
                    0xFF34D399,
                )
            }
            else -> return false
        }
        val nc = slot.count - 1
        sim.slots[slotIndex] = if (nc <= 0) InventorySlot() else slot.copy(count = nc)
        sim.advanceCddaTime(
            com.example.game.core.CddaMovementAndTime.actionSeconds(
                com.example.game.core.CddaMovementAndTime.COST_USE_MEDICAL,
                sim.cddaSpeed,
            ),
        )
        sim.swingProgress = 1f
        sim.audio.playPickup()
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return true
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
