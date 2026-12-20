package com.example.game.sim

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ActiveBossHud
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.BossAttackKind
import com.example.game.core.BossDef
import com.example.game.core.BossProgressRecord
import com.example.game.core.CameraMode
import com.example.game.core.CommandBus
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.HudToast
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class LootDrop(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val itemId: Int, val count: Int,
    var age: Float = 0f,
    var active: Boolean = true,
)

class Particle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var size: Float, var life: Float, var maxLife: Float,
    val tileId: Int, val emissive: Float = 0f,
)

class Projectile(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var damage: Float, var life: Float,
    val tileId: Int,
)

class ShockwaveRing(
    var x: Float, var y: Float, var z: Float,
    var radius: Float, var maxRadius: Float,
    var damage: Float, var hitPlayer: Boolean = false,
    val colorR: Float, val colorG: Float, val colorB: Float,
)

class ActiveBossState(
    val def: BossDef,
    var x: Float, var y: Float, var z: Float,
    var yaw: Float,
    var hp: Float,
    var attackTimer: Float = 2.6f,
    var hitFlash: Float = 0f,
    var walkAnim: Float = 0f,
    var swingAnim: Float = 0f,
    var spawnTimeMs: Long = System.currentTimeMillis(),
)

/**
 * Pure GL-thread owned 60 Hz simulation engine.
 * Communicates outward only through throttled immutable HudSnapshot & SaveSnapshot callbacks.
 */
class GameSimulation(
    val input: InputState,
    val commands: CommandBus,
    private val audio: ProceduralAudioEngine,
    private val onHudUpdate: (HudSnapshot) -> Unit,
    private val onRequestSave: (SaveSnapshot) -> Unit,
    private val onRequestClearSave: () -> Unit,
) {
    val world = WorldGrid()
    val slots: Array<InventorySlot> = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
    val bossProgress: Array<BossProgressRecord> = Array(5) { BossProgressRecord(it) }

    val drops = mutableListOf<LootDrop>()
    val particles = ArrayList<Particle>(256)
    val projectiles = mutableListOf<Projectile>()
    val shockwaves = mutableListOf<ShockwaveRing>()

    var activeBoss: ActiveBossState? = null
    var targetHit: RaycastHit? = null

    // Player state
    var playerX = 0.5f
    var playerY = 1.05f
    var playerZ = 1.35f
    var velX = 0f
    var velY = 0f
    var velZ = 0f
    var yaw = 0f
    var pitch = -18f
    var onGround = false
    var coyoteTimer = 0f
    var jumpBuffer = 0f
    var walkBobPhase = 0f
    var walkAmount = 0f
    var swingProgress = 0f
    var miningHitSoundTimer = 0f
    var attackCooldown = 0f
    var invulnTimer = 0f
    var screenShake = 0f

    // Player stats & settings
    var loaded = false
    var hasExistingSave = false
    var blocksMined = 0
    var phaseIndex = 0
    var islandTier = 0
    var dayTime = 0.22f
    var health = 20f
    var maxHealth = 20f
    var hunger = 20f
    var xp = 0
    var level = 1
    var selectedHotbarIndex = 0
    var cameraMode = CameraMode.FIRST_PERSON
    var autoJump = true
    var lookSensitivity = 0.24f
    var fov = 72f
    var soundEnabled = true
    var showFps = true
    var coreBlockId: Byte = BlockId.GRASS

    // Break tracking
    private var breakingX = 0
    private var breakingY = -99
    private var breakingZ = 0
    var breakProgress = 0f

    // Visual pulses
    var worldTime = 0f
    var hitFlashAlpha = 0f
    var voidRescueAlpha = 0f
    var bossSkyBlend = 0f
    var fpsCurrent = 60

    // Timers
    private var hudAccum = 0f
    private var autoSaveTimer = 0f
    private var saveDirty = false
    private var hungerTimer = 0f
    private var toastIdCounter = 1L
    private var currentToast: HudToast? = null
    private var toastTimer = 0f
    private var rng = Random(System.currentTimeMillis())

    init {
        initNewWorld(saveNow = false)
    }

    fun initNewWorld(saveNow: Boolean) {
        blocksMined = 0
        phaseIndex = 0
        islandTier = 0
        dayTime = 0.22f
        coreBlockId = BlockId.GRASS
        world.generateStarterIsland(coreBlockId)
        for (i in slots.indices) slots[i] = InventorySlot()
        // Starter kit so the player feels empowered immediately
        InventoryOps.addItem(slots, ItemId.WOOD_PICKAXE, 1)
        InventoryOps.addItem(slots, ItemId.WOOD_SWORD, 1)
        InventoryOps.addItem(slots, BlockId.OAK_PLANKS.toInt(), 8)
        InventoryOps.addItem(slots, ItemId.APPLE, 4)

        for (i in bossProgress.indices) bossProgress[i] = BossProgressRecord(i)
        activeBoss = null
        drops.clear()
        particles.clear()
        projectiles.clear()
        shockwaves.clear()

        playerX = 0.5f; playerY = 1.05f; playerZ = 1.35f
        velX = 0f; velY = 0f; velZ = 0f
        yaw = 0f; pitch = -20f
        health = 20f; maxHealth = 20f; hunger = 20f
        xp = 0; level = 1
        selectedHotbarIndex = 0
        breakProgress = 0f
        hitFlashAlpha = 0f
        voidRescueAlpha = 0f
        if (saveNow) {
            hasExistingSave = true
            saveDirty = true
            emitSaveSnapshot()
        }
        pushHudSnapshot()
    }

    fun applyLoadedWorld(payload: WorldLoadPayload) {
        val m = payload.meta
        if (payload.isNewWorld) {
            hasExistingSave = false
            initNewWorld(saveNow = false)
            loaded = true
            pushHudSnapshot()
            return
        }
        hasExistingSave = true
        blocksMined = m.blocksMined
        phaseIndex = m.phaseIndex
        islandTier = m.islandTier
        dayTime = m.dayTime
        playerX = m.playerX; playerY = m.playerY; playerZ = m.playerZ
        yaw = m.yaw; pitch = m.pitch
        health = m.health; maxHealth = m.maxHealth; hunger = m.hunger
        xp = m.xp; level = m.level
        selectedHotbarIndex = m.selectedHotbarIndex
        cameraMode = m.cameraMode
        autoJump = m.autoJump
        lookSensitivity = m.lookSensitivity
        fov = m.fov
        soundEnabled = m.soundEnabled
        audio.enabled = m.soundEnabled
        showFps = m.showFps
        coreBlockId = m.coreBlockId

        world.clear()
        for ((idx, bytes) in payload.chunks) {
            if (idx in 0 until WorldGrid.TOTAL_CHUNKS && bytes.size == WorldGrid.VOXELS_PER_CHUNK) {
                bytes.copyInto(world.chunks[idx])
            }
        }
        // Always ensure core block matches meta
        if (world.getBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z) == BlockId.AIR) {
            world.setBlock(WorldGrid.CORE_X, WorldGrid.CORE_Y, WorldGrid.CORE_Z, coreBlockId)
        }
        world.markAllDirty()

        for (i in slots.indices) slots[i] = InventorySlot()
        for ((idx, slot) in payload.slots) {
            if (idx in slots.indices) slots[idx] = slot
        }
        for (rec in payload.bossProgress) {
            if (rec.bossId in bossProgress.indices) bossProgress[rec.bossId] = rec
        }
        activeBoss = null
        drops.clear()
        projectiles.clear()
        shockwaves.clear()
        loaded = true
        pushHudSnapshot()
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        worldTime += dt

        drainCommands()

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) currentToast = null
        }

        // Gentle sky cycle & boss atmosphere transition even in title screen
        dayTime = (dayTime + dt * 0.0022f) % 1f
        val targetBossBlend = if (activeBoss != null) 1f else 0f
        bossSkyBlend += (targetBossBlend - bossSkyBlend) * (dt * 2.5f).coerceAtMost(1f)

        if (input.simPaused || input.inTitleDiorama) {
            updateParticles(dt)
            hudAccum += dt
            if (hudAccum >= 0.12f) {
                hudAccum = 0f
                pushHudSnapshot()
            }
            return
        }

        // Smooth camera look from touch delta
        val (dx, dy) = input.consumeLookDelta()
        yaw = (yaw + dx * lookSensitivity) % 360f
        pitch = (pitch - dy * lookSensitivity).coerceIn(-85f, 85f)

        // Timers
        if (attackCooldown > 0f) attackCooldown -= dt
        if (invulnTimer > 0f) invulnTimer -= dt
        if (screenShake > 0f) screenShake = (screenShake - dt * 4.5f).coerceAtLeast(0f)
        if (hitFlashAlpha > 0f) hitFlashAlpha = (hitFlashAlpha - dt * 2.4f).coerceAtLeast(0f)
        if (voidRescueAlpha > 0f) voidRescueAlpha = (voidRescueAlpha - dt * 1.4f).coerceAtLeast(0f)
        if (swingProgress > 0f) swingProgress = (swingProgress - dt * 4.2f).coerceAtLeast(0f)

        updatePlayerPhysics(dt)
        updateRaycastAndActions(dt)
        updateLootDrops(dt)
        updateBoss(dt)
        updateProjectilesAndShockwaves(dt)
        updateParticles(dt)
        updateHungerRegen(dt)

        // Debounced offline save
        if (saveDirty) {
            autoSaveTimer += dt
            if (autoSaveTimer >= 4.0f) {
                autoSaveTimer = 0f
                saveDirty = false
                emitSaveSnapshot()
            }
        }

        hudAccum += dt
        if (hudAccum >= 0.066f) { // ~15 Hz HUD updates
            hudAccum = 0f
            pushHudSnapshot()
        }
    }

    private fun drainCommands() {
        while (true) {
            val cmd = commands.queue.poll() ?: break
            when (cmd) {
                is GameCommand.LoadWorld -> applyLoadedWorld(cmd.payload)
                GameCommand.StartPlaying -> {
                    input.inTitleDiorama = false
                    input.simPaused = false
                    hasExistingSave = true
                    pushHudSnapshot()
                }
                GameCommand.ReturnToTitle -> {
                    input.inTitleDiorama = true
                    input.simPaused = true
                    input.clearActions()
                    emitSaveSnapshot()
                    pushHudSnapshot()
                }
                GameCommand.NewWorld -> {
                    onRequestClearSave()
                    initNewWorld(saveNow = true)
                    showToast("Fresh Void Core initialized!", 0xFF34D399)
                }
                is GameCommand.SelectHotbar -> {
                    selectedHotbarIndex = cmd.index.coerceIn(0, 8)
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.ToggleCamera -> {
                    cameraMode = if (cameraMode == CameraMode.FIRST_PERSON) CameraMode.THIRD_PERSON else CameraMode.FIRST_PERSON
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.ToggleSneak -> {
                    input.isSneaking = !input.isSneaking
                    pushHudSnapshot()
                }
                is GameCommand.Craft -> handleCraft(cmd.recipeId)
                is GameCommand.UpgradeIsland -> handleIslandUpgrade(cmd.tier)
                is GameCommand.SummonBoss -> handleSummonBoss(cmd.bossId)
                is GameCommand.EquipOrUseSlot -> handleEquipOrUseSlot(cmd.slotIndex)
                is GameCommand.SwapSlots -> {
                    if (cmd.from in slots.indices && cmd.to in slots.indices && cmd.from != cmd.to) {
                        val tmp = slots[cmd.from]
                        slots[cmd.from] = slots[cmd.to]
                        slots[cmd.to] = tmp
                        saveDirty = true
                        pushHudSnapshot()
                    }
                }
                is GameCommand.UpdateSettings -> {
                    lookSensitivity = cmd.lookSensitivity.coerceIn(0.08f, 0.7f)
                    fov = cmd.fov.coerceIn(55f, 95f)
                    soundEnabled = cmd.soundEnabled
                    audio.enabled = cmd.soundEnabled
                    showFps = cmd.showFps
                    autoJump = cmd.autoJump
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.RequestSaveFlush -> {
                    saveDirty = false
                    emitSaveSnapshot()
                }
            }
        }
    }

    private fun updatePlayerPhysics(dt: Float) {
        val yawRad = Math.toRadians(yaw.toDouble()).toFloat()
        val fwdX = sin(yawRad)
        val fwdZ = -cos(yawRad)
        val rightX = cos(yawRad)
        val rightZ = sin(yawRad)

        val moveSpeed = if (input.isSneaking) 2.55f else 4.9f
        val mx = input.moveX
        val my = input.moveY
        val targetVx = (fwdX * my + rightX * mx) * moveSpeed
        val targetVz = (fwdZ * my + rightZ * mx) * moveSpeed
        val accel = if (onGround) 16f else 7.5f
        velX += (targetVx - velX) * (dt * accel).coerceAtMost(1f)
        velZ += (targetVz - velZ) * (dt * accel).coerceAtMost(1f)

        if (input.jumpQueued) {
            jumpBuffer = 0.14f
            input.jumpQueued = false
        }
        if (onGround) coyoteTimer = 0.12f else coyoteTimer = (coyoteTimer - dt).coerceAtLeast(0f)
        if (jumpBuffer > 0f) jumpBuffer -= dt

        if (jumpBuffer > 0f && coyoteTimer > 0f) {
            velY = 8.15f
            onGround = false
            coyoteTimer = 0f
            jumpBuffer = 0f
        }

        // Gravity
        velY = (velY - 22.5f * dt).coerceAtLeast(-28f)

        // Sneak ledge guard (prevents falling off floating island while sneaking!)
        val nextX = playerX + velX * dt
        val nextZ = playerZ + velZ * dt
        val dx = if (input.isSneaking && onGround && !hasGroundBelow(nextX, playerY, playerZ)) 0f else velX * dt
        val dz = if (input.isSneaking && onGround && !hasGroundBelow(playerX + dx, playerY, nextZ)) 0f else velZ * dt

        // Move X with collision & optional auto-jump step up
        val prevX = playerX
        playerX += dx
        if (collidesPlayer(playerX, playerY, playerZ)) {
            if (autoJump && onGround && !collidesPlayer(playerX, playerY + 1.05f, playerZ)) {
                velY = 6.2f
                onGround = false
            }
            playerX = prevX
            velX = 0f
        }

        // Move Z with collision
        val prevZ = playerZ
        playerZ += dz
        if (collidesPlayer(playerX, playerY, playerZ)) {
            if (autoJump && onGround && !collidesPlayer(playerX, playerY + 1.05f, playerZ)) {
                velY = 6.2f
                onGround = false
            }
            playerZ = prevZ
            velZ = 0f
        }

        // Move Y
        val prevY = playerY
        playerY += velY * dt
        if (collidesPlayer(playerX, playerY, playerZ)) {
            if (velY < 0f) {
                playerY = floor(prevY).toFloat()
                if (collidesPlayer(playerX, playerY, playerZ)) playerY = prevY
                onGround = true
            } else {
                playerY = prevY
            }
            velY = 0f
        } else {
            onGround = hasGroundBelow(playerX, playerY - 0.04f, playerZ) && velY <= 0f
        }

        // Walk bob animation
        val horizSpeed = sqrt(velX * velX + velZ * velZ)
        walkAmount += ((if (onGround) (horizSpeed / 4.8f).coerceIn(0f, 1f) else 0f) - walkAmount) * (dt * 10f).coerceAtMost(1f)
        walkBobPhase += dt * (4f + horizSpeed * 2.1f)

        // Void safety rescue
        if (playerY < -10.5f) {
            playerX = 0.5f
            playerY = 1.6f
            playerZ = 1.35f
            velX = 0f; velY = 0f; velZ = 0f
            voidRescueAlpha = 1f
            damagePlayer(3f, canKill = false)
            showToast("Rescued from the Void!", 0xFFA78BFA)
        }
    }

    private fun collidesPlayer(px: Float, py: Float, pz: Float): Boolean {
        val hw = 0.30f
        val h = if (input.isSneaking) 1.48f else 1.72f
        val minX = floor(px - hw).toInt()
        val maxX = floor(px + hw).toInt()
        val minY = floor(py + 0.02f).toInt()
        val maxY = floor(py + h).toInt()
        val minZ = floor(pz - hw).toInt()
        val maxZ = floor(pz + hw).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (BlockRegistry.isSolid(world.getBlock(x, y, z))) return true
        }
        return false
    }

    private fun hasGroundBelow(px: Float, py: Float, pz: Float): Boolean {
        val hw = 0.24f
        val checkY = floor(py - 0.05f).toInt()
        for (sx in listOf(-hw, hw)) for (sz in listOf(-hw, hw)) {
            if (BlockRegistry.isSolid(world.getBlock(floor(px + sx).toInt(), checkY, floor(pz + sz).toInt()))) return true
        }
        return false
    }

    fun getEyePosition(): Triple<Float, Float, Float> {
        val eyeOffset = if (input.isSneaking) 1.34f else 1.56f
        return Triple(playerX, playerY + eyeOffset, playerZ)
    }

    fun getLookDirection(): Triple<Float, Float, Float> {
        val yr = Math.toRadians(yaw.toDouble())
        val pr = Math.toRadians(pitch.toDouble())
        val cosP = cos(pr).toFloat()
        return Triple(
            (sin(yr) * cosP).toFloat(),
            sin(pr).toFloat(),
            (-cos(yr) * cosP).toFloat(),
        )
    }

    private fun updateRaycastAndActions(dt: Float) {
        val (ox, oy, oz) = getEyePosition()
        val (dx, dy, dz) = getLookDirection()
        targetHit = world.raycast(ox, oy, oz, dx, dy, dz, 5.6f)

        // Place / Use Food / Activate Altar
        if (input.placeQueued) {
            input.placeQueued = false
            handlePlaceOrUse()
        }

        // Dedicated Attack or Mine-hits-boss synergy
        val hitBossInCone = findBossInMeleeCone(ox, oy, oz, dx, dy, dz)
        if (input.attackQueued) {
            input.attackQueued = false
            if (hitBossInCone != null) {
                strikeBoss(hitBossInCone)
            } else {
                swingProgress = 1f
                audio.playSword()
            }
        }

        if (input.isMining) {
            // If aiming at boss and close enough, continuously strike boss with melee swing
            if (hitBossInCone != null && attackCooldown <= 0f) {
                strikeBoss(hitBossInCone)
                breakProgress = 0f
                return
            }
            val hit = targetHit
            if (hit == null) {
                breakProgress = 0f
                return
            }
            val blockId = world.getBlock(hit.x, hit.y, hit.z)
            if (blockId == BlockId.AIR || blockId == BlockId.BEDROCK || blockId == BlockId.ALTAR_PEDESTAL) {
                breakProgress = 0f
                return
            }
            if (hit.x != breakingX || hit.y != breakingY || hit.z != breakingZ) {
                breakingX = hit.x; breakingY = hit.y; breakingZ = hit.z
                breakProgress = 0f
            }
            if (swingProgress <= 0.1f) swingProgress = 1f
            val def = BlockRegistry.get(blockId)
            val heldDef = ItemRegistry.get(slots[selectedHotbarIndex].itemId)
            val speed = if (heldDef != null && heldDef.toolType == def.preferredTool && heldDef.toolType != ToolType.NONE) {
                heldDef.toolTier.speedMult
            } else if (heldDef != null && heldDef.toolType == ToolType.PICKAXE && def.preferredTool == ToolType.NONE) {
                1.3f
            } else {
                1.0f
            }
            breakProgress += (dt * speed) / def.hardness.coerceAtLeast(0.25f)
            miningHitSoundTimer -= dt
            if (miningHitSoundTimer <= 0f) {
                miningHitSoundTimer = 0.24f
                audio.playHit(def.sound)
                spawnBlockParticles(hit.x + 0.5f, hit.y + 0.5f, hit.z + 0.5f, def.sideTile, 3, def.emissive)
            }
            if (breakProgress >= 1f) {
                breakProgress = 0f
                finishBreakBlock(hit.x, hit.y, hit.z, blockId)
            }
        } else {
            breakProgress = (breakProgress - dt * 3f).coerceAtLeast(0f)
        }
    }

    private fun finishBreakBlock(bx: Int, by: Int, bz: Int, blockId: Byte) {
        val def = BlockRegistry.get(blockId)
        audio.playBreak(def.sound)
        screenShake = 0.25f
        spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, 14, def.emissive)

        // Durability tick on equipped tool
        val held = slots[selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)
        if (heldDef != null && heldDef.toolTier != ToolTier.HAND && heldDef.toolType != ToolType.NONE && held.durability > 0) {
            val nd = held.durability - 1
            slots[selectedHotbarIndex] = if (nd <= 0) {
                showToast("${heldDef.name} broke!", 0xFFEF4444)
                InventorySlot()
            } else held.copy(durability = nd)
        }

        if (blockId == BlockId.BONUS_CHEST) {
            audio.playChest()
            val chestLoot = ProgressionRegistry.rollChestLoot(phaseIndex, rng)
            for (reward in chestLoot) {
                spawnLootDrop(bx + 0.5f, by + 0.9f, bz + 0.5f, reward.itemId, reward.count)
            }
            addXp(def.xpDrop)
            showToast("Bonus Loot Chest opened!", 0xFFFBBF24)
        } else if (def.dropItemId > 0) {
            val qty = if (def.dropMax > def.dropMin) rng.nextInt(def.dropMin, def.dropMax + 1) else def.dropMin
            if (qty > 0) spawnLootDrop(bx + 0.5f, by + 0.85f, bz + 0.5f, def.dropItemId, qty)
            addXp(def.xpDrop)
        }

        val isCore = (bx == WorldGrid.CORE_X && by == WorldGrid.CORE_Y && bz == WorldGrid.CORE_Z)
        if (isCore) {
            blocksMined++
            val newPhase = ProgressionRegistry.phaseForBlocks(blocksMined)
            if (newPhase.index > phaseIndex) {
                phaseIndex = newPhase.index
                audio.playLevelUp()
                showToast("Phase ${phaseIndex + 1}: ${newPhase.name}!", newPhase.accentHex.toLong() and 0xFFFFFFFFL)
                // Bonus celebration drop on phase unlock
                spawnLootDrop(0.5f, 1.3f, 0.5f, ItemId.RELIC_DUST, 2)
            }
            coreBlockId = ProgressionRegistry.rollCoreBlock(phaseIndex, rng)
            world.setBlock(bx, by, bz, coreBlockId)
        } else {
            world.setBlock(bx, by, bz, BlockId.AIR)
        }
        saveDirty = true
    }

    private fun handlePlaceOrUse() {
        val held = slots[selectedHotbarIndex]
        val heldDef = ItemRegistry.get(held.itemId)

        // If holding an Altar Orb, summon its boss right away!
        if (heldDef != null && heldDef.category == ItemCategory.ORB && heldDef.bossTier >= 0) {
            handleSummonBoss(heldDef.bossTier)
            return
        }

        // If holding Food, consume it!
        if (heldDef != null && heldDef.category == ItemCategory.FOOD) {
            if (health < maxHealth || hunger < 20f) {
                health = (health + heldDef.healAmount).coerceAtMost(maxHealth)
                hunger = (hunger + heldDef.hungerAmount).coerceAtMost(20f)
                val newCount = held.count - 1
                slots[selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
                audio.playPickup()
                showToast("Ate ${heldDef.name}", 0xFF34D399)
                saveDirty = true
            }
            return
        }

        // Check placing block on target hit face
        val hit = targetHit ?: return
        if (world.getBlock(hit.x, hit.y, hit.z) == BlockId.ALTAR_PEDESTAL) {
            // Find any orb in inventory
            val orbSlot = slots.firstOrNull { ItemRegistry.get(it.itemId)?.bossTier ?: -1 >= 0 }
            if (orbSlot != null) {
                handleSummonBoss(ItemRegistry.get(orbSlot.itemId)!!.bossTier)
            } else {
                showToast("Craft an Altar Orb to summon a boss!", 0xFFA78BFA)
            }
            return
        }

        if (heldDef == null || heldDef.placeBlockId == BlockId.AIR) return
        val px = hit.x + hit.nx
        val py = hit.y + hit.ny
        val pz = hit.z + hit.nz
        if (!WorldGrid.inBounds(px, py, pz)) return
        if (px == WorldGrid.CORE_X && py == WorldGrid.CORE_Y && pz == WorldGrid.CORE_Z) return
        if (world.getBlock(px, py, pz) != BlockId.AIR) return

        // Do not trap player inside newly placed block
        val hw = 0.28f
        val pH = 1.65f
        val overlaps = (playerX + hw > px && playerX - hw < px + 1f &&
            playerY + pH > py && playerY < py + 1f &&
            playerZ + hw > pz && playerZ - hw < pz + 1f)
        if (overlaps) return

        world.setBlock(px, py, pz, heldDef.placeBlockId)
        val newCount = held.count - 1
        slots[selectedHotbarIndex] = if (newCount <= 0) InventorySlot() else held.copy(count = newCount)
        swingProgress = 1f
        audio.playPlace()
        saveDirty = true
    }

    private fun handleCraft(recipeId: String) {
        val recipe = ProgressionRegistry.recipes.find { it.id == recipeId } ?: return
        if (!InventoryOps.deduct(slots, recipe.ingredients)) {
            showToast("Missing ingredients", 0xFFEF4444)
            return
        }
        val added = InventoryOps.addItem(slots, recipe.outputItemId, recipe.outputCount)
        if (added < recipe.outputCount) {
            spawnLootDrop(playerX, playerY + 1.0f, playerZ, recipe.outputItemId, recipe.outputCount - added)
        }
        audio.playCraft()
        showToast("Crafted ${recipe.outputCount}× ${ItemRegistry.nameOf(recipe.outputItemId)}", 0xFF34D399)
        saveDirty = true
        pushHudSnapshot()
    }

    private fun handleIslandUpgrade(tier: Int) {
        if (tier != islandTier + 1) return
        val def = ProgressionRegistry.islandUpgrades.find { it.tier == tier } ?: return
        if (!InventoryOps.deduct(slots, def.costs)) {
            showToast("Gather required materials first", 0xFFEF4444)
            return
        }
        islandTier = tier
        world.applyIslandUpgrade(tier)
        audio.playUpgrade()
        spawnBlockParticles(0.5f, 1.2f, 0.5f, com.example.game.core.TileId.SWATCH_GLOW_GREEN, 24, 1f)
        showToast("Unlocked: ${def.name}!", 0xFF34D399)
        saveDirty = true
        emitSaveSnapshot()
        pushHudSnapshot()
    }

    private fun handleSummonBoss(bossId: Int) {
        if (activeBoss != null) {
            showToast("Defeat the active boss first!", 0xFFF59E0B)
            return
        }
        val bossDef = ProgressionRegistry.bosses.find { it.id == bossId } ?: return
        if (!InventoryOps.deduct(slots, listOf(com.example.game.core.RecipeIngredient(bossDef.orbItemId, 1)))) {
            showToast("Craft a ${ItemRegistry.nameOf(bossDef.orbItemId)} first!", 0xFFA78BFA)
            return
        }
        // Spawn safely either on the Boss Altar (if unlocked) or slightly north of the core
        val sx = if (islandTier >= 2) WorldGrid.ALTAR_X + 0.5f else 0.5f
        val sy = if (islandTier >= 2) WorldGrid.ALTAR_Y + 1.2f else 1.5f
        val sz = if (islandTier >= 2) WorldGrid.ALTAR_Z + 0.5f else -2.2f
        activeBoss = ActiveBossState(bossDef, sx, sy, sz, 180f, bossDef.maxHp)
        audio.playBossHorn()
        screenShake = 0.6f
        spawnBlockParticles(sx, sy + 1f, sz, bossDef.accentTile, 32, 1f)
        showToast("BOSS SUMMONED: ${bossDef.name}!", bossDef.accentColor.toLong() and 0xFFFFFFFFL)
        saveDirty = true
        pushHudSnapshot()
    }

    private fun handleEquipOrUseSlot(slotIndex: Int) {
        if (slotIndex !in 0 until 36) return
        val s = slots[slotIndex]
        if (s.isEmpty) return
        val def = ItemRegistry.get(s.itemId) ?: return
        if (def.armorSlot != null) {
            val targetIdx = def.armorSlot.slotIndex
            val old = slots[targetIdx]
            slots[targetIdx] = s
            slots[slotIndex] = old
            audio.playPlace()
            showToast("Equipped ${def.name}", 0xFF38BDF8)
            saveDirty = true
            pushHudSnapshot()
        } else if (def.category == ItemCategory.FOOD) {
            health = (health + def.healAmount).coerceAtMost(maxHealth)
            hunger = (hunger + def.hungerAmount).coerceAtMost(20f)
            val nc = s.count - 1
            slots[slotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
            audio.playPickup()
            showToast("Healed with ${def.name}", 0xFF34D399)
            saveDirty = true
            pushHudSnapshot()
        } else if (def.category == ItemCategory.ORB) {
            handleSummonBoss(def.bossTier)
        } else if (slotIndex in 9..35) {
            // Quick-swap backpack item into selected hotbar slot
            val old = slots[selectedHotbarIndex]
            slots[selectedHotbarIndex] = s
            slots[slotIndex] = old
            saveDirty = true
            pushHudSnapshot()
        }
    }

    private fun findBossInMeleeCone(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): ActiveBossState? {
        val b = activeBoss ?: return null
        val tx = b.x - ox
        val ty = (b.y + 1.0f * b.def.scale) - oy
        val tz = b.z - oz
        val dist = sqrt(tx * tx + ty * ty + tz * tz)
        if (dist > 5.0f) return null
        val dot = (tx * dx + ty * dy + tz * dz) / dist.coerceAtLeast(0.01f)
        return if (dot > 0.62f || dist < 2.2f) b else null
    }

    private fun strikeBoss(boss: ActiveBossState) {
        if (attackCooldown > 0f) return
        attackCooldown = 0.34f
        swingProgress = 1f
        audio.playSword()
        val heldDef = ItemRegistry.get(slots[selectedHotbarIndex].itemId)
        val dmg = heldDef?.attackDamage ?: 2.5f
        boss.hp -= dmg
        boss.hitFlash = 1f
        // Knockback away from player
        val kx = boss.x - playerX
        val kz = boss.z - playerZ
        val kl = sqrt(kx * kx + kz * kz).coerceAtLeast(0.01f)
        boss.x += (kx / kl) * 0.45f
        boss.z += (kz / kl) * 0.45f
        screenShake = 0.22f
        spawnBlockParticles(boss.x, boss.y + 1.2f * boss.def.scale, boss.z, boss.def.accentTile, 10, 1f)

        if (boss.hp <= 0f) {
            onBossDefeated(boss)
        }
    }

    private fun onBossDefeated(boss: ActiveBossState) {
        activeBoss = null
        audio.playLevelUp()
        audio.playChest()
        spawnBlockParticles(boss.x, boss.y + 1.2f, boss.z, com.example.game.core.TileId.SWATCH_GOLD, 36, 1f)
        addXp(boss.def.rewardXp)
        for (reward in boss.def.rewardItems) {
            spawnLootDrop(boss.x, boss.y + 1.0f, boss.z, reward.itemId, reward.count)
        }
        val elapsed = (System.currentTimeMillis() - boss.spawnTimeMs).coerceAtLeast(500L)
        val prev = bossProgress[boss.def.id]
        bossProgress[boss.def.id] = prev.copy(
            defeatCount = prev.defeatCount + 1,
            bestKillTimeMs = if (prev.bestKillTimeMs == 0L) elapsed else minOf(prev.bestKillTimeMs, elapsed),
            trophyUnlocked = true,
        )
        showToast("${boss.def.name} DEFEATED! Trophy earned!", 0xFFFBBF24)
        saveDirty = true
        emitSaveSnapshot()
        pushHudSnapshot()
    }

    private fun updateBoss(dt: Float) {
        val boss = activeBoss ?: return
        if (boss.hitFlash > 0f) boss.hitFlash = (boss.hitFlash - dt * 4f).coerceAtLeast(0f)
        if (boss.swingAnim > 0f) boss.swingAnim = (boss.swingAnim - dt * 3f).coerceAtLeast(0f)

        val dx = playerX - boss.x
        val dz = playerZ - boss.z
        val dist = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
        boss.yaw = Math.toDegrees(kotlin.math.atan2(dx.toDouble(), (-dz).toDouble())).toFloat()

        // Smooth hover / chase movement keeping boss safely within arena bounds
        if (dist > 2.2f) {
            val spd = boss.def.moveSpeed
            boss.x = (boss.x + (dx / dist) * spd * dt).coerceIn(-12f, 12f)
            boss.z = (boss.z + (dz / dist) * spd * dt).coerceIn(-17f, 10f)
            boss.walkAnim += dt * 5.2f
        }
        // Bob gracefully near player elevation so flying/floating bosses feel crisp over gaps
        val targetY = maxOf(playerY, 0.9f) + if (boss.def.attackKind == BossAttackKind.VOLLEY) 0.8f else 0.0f
        boss.y += (targetY - boss.y) * (dt * 2.4f).coerceAtMost(1f)

        // Attack cadence
        boss.attackTimer -= dt
        if (boss.attackTimer <= 0f) {
            boss.swingAnim = 1f
            when (boss.def.attackKind) {
                BossAttackKind.SLAM -> {
                    boss.attackTimer = 2.9f
                    shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.8f, 6.2f, boss.def.damage, false, 0.35f, 0.9f, 0.55f))
                }
                BossAttackKind.CHARGE -> {
                    boss.attackTimer = 2.4f
                    boss.x = (boss.x + (dx / dist) * 2.5f).coerceIn(-12f, 12f)
                    boss.z = (boss.z + (dz / dist) * 2.5f).coerceIn(-17f, 10f)
                    if (dist < 4.2f) damagePlayer(boss.def.damage)
                }
                BossAttackKind.VOLLEY -> {
                    boss.attackTimer = 2.5f
                    val dirX = dx / dist; val dirZ = dz / dist
                    for (angle in listOf(-0.22f, 0f, 0.22f)) {
                        val ca = cos(angle); val sa = sin(angle)
                        val vx = (dirX * ca - dirZ * sa) * 6.8f
                        val vz = (dirX * sa + dirZ * ca) * 6.8f
                        projectiles.add(Projectile(boss.x, boss.y + 1.4f, boss.z, vx, -0.3f, vz, boss.def.damage * 0.75f, 3.0f, boss.def.accentTile))
                    }
                }
                BossAttackKind.FLAME_RING -> {
                    boss.attackTimer = 2.3f
                    shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.8f, 7.2f, boss.def.damage, false, 1.0f, 0.45f, 0.12f))
                }
                BossAttackKind.TELEPORT_BARRAGE -> {
                    boss.attackTimer = 2.2f
                    val ang = rng.nextFloat() * 2f * PI.toFloat()
                    boss.x = (playerX + cos(ang) * 4.5f).coerceIn(-11f, 11f)
                    boss.z = (playerZ + sin(ang) * 4.5f).coerceIn(-15f, 9f)
                    val ndx = playerX - boss.x; val ndz = playerZ - boss.z
                    val nd = sqrt(ndx * ndx + ndz * ndz).coerceAtLeast(0.01f)
                    projectiles.add(Projectile(boss.x, boss.y + 1.6f, boss.z, (ndx / nd) * 8.2f, -0.4f, (ndz / nd) * 8.2f, boss.def.damage * 0.8f, 3.0f, boss.def.accentTile))
                    shockwaves.add(ShockwaveRing(boss.x, 1.05f, boss.z, 0.6f, 5.2f, boss.def.damage * 0.75f, false, 0.75f, 0.35f, 1.0f))
                }
            }
        }
    }

    private fun updateProjectilesAndShockwaves(dt: Float) {
        val pit = projectiles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt
            p.life -= dt
            val d = sqrt((p.x - playerX) * (p.x - playerX) + (p.z - playerZ) * (p.z - playerZ))
            if (d < 0.78f && abs(p.y - (playerY + 1.0f)) < 1.2f) {
                damagePlayer(p.damage)
                pit.remove()
            } else if (p.life <= 0f) {
                pit.remove()
            }
        }

        val sit = shockwaves.iterator()
        while (sit.hasNext()) {
            val s = sit.next()
            s.radius += dt * 7.2f
            if (!s.hitPlayer) {
                val d = sqrt((playerX - s.x) * (playerX - s.x) + (playerZ - s.z) * (playerZ - s.z))
                if (abs(d - s.radius) < 0.75f && playerY < 2.1f) {
                    s.hitPlayer = true
                    damagePlayer(s.damage)
                }
            }
            if (s.radius >= s.maxRadius) sit.remove()
        }
    }

    private fun damagePlayer(rawAmount: Float, canKill: Boolean = true) {
        if (invulnTimer > 0f) return
        invulnTimer = 0.65f
        val armor = InventoryOps.totalArmorDefense(slots)
        val reduced = (rawAmount * (1f - (armor / 28f).coerceIn(0f, 0.68f))).coerceAtLeast(1f)
        health -= reduced
        hitFlashAlpha = 0.75f
        screenShake = 0.45f
        audio.playHurt()
        if (health <= 0f) {
            if (canKill) {
                // Soft skyblock respawn: keep inventory, dismiss boss cleanly, full heal at spawn
                health = maxHealth
                hunger = 20f
                playerX = 0.5f; playerY = 1.6f; playerZ = 1.35f
                velX = 0f; velY = 0f; velZ = 0f
                activeBoss = null
                projectiles.clear()
                shockwaves.clear()
                voidRescueAlpha = 1f
                showToast("Fallen! Respawned at Void Core.", 0xFFEF4444)
            } else {
                health = 1f
            }
        }
    }

    private fun updateLootDrops(dt: Float) {
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.age += dt
            val dx = playerX - d.x
            val dy = (playerY + 0.9f) - d.y
            val dz = playerZ - d.z
            val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.01f)

            if (d.age > 0.25f && dist < 3.2f) {
                // Magnetic pull into player inventory
                val pull = 9.5f * dt
                d.x += (dx / dist) * pull
                d.y += (dy / dist) * pull
                d.z += (dz / dist) * pull
                if (dist < 0.75f) {
                    val added = InventoryOps.addItem(slots, d.itemId, d.count)
                    if (added > 0) {
                        audio.playPickup()
                        saveDirty = true
                        it.remove()
                        continue
                    }
                }
            } else {
                d.vy = (d.vy - 18f * dt).coerceAtLeast(-12f)
                d.x += d.vx * dt
                d.y += d.vy * dt
                d.z += d.vz * dt
                d.vx *= 0.92f
                d.vz *= 0.92f
                val gx = floor(d.x).toInt()
                val gy = floor(d.y - 0.15f).toInt()
                val gz = floor(d.z).toInt()
                if (BlockRegistry.isSolid(world.getBlock(gx, gy, gz)) && d.vy < 0f) {
                    d.y = gy + 1.15f
                    d.vy = 0f
                }
            }
            if (d.age > 45f || d.y < -12f) {
                // Auto-collect rather than losing Void Core drops over edge
                InventoryOps.addItem(slots, d.itemId, d.count)
                it.remove()
            }
        }
    }

    private fun updateHungerRegen(dt: Float) {
        hungerTimer += dt
        if (hungerTimer >= 5.5f) {
            hungerTimer = 0f
            if (health < maxHealth && hunger >= 14f) {
                health = (health + 1f).coerceAtMost(maxHealth)
                hunger = (hunger - 0.35f).coerceAtLeast(0f)
            }
        }
    }

    private fun addXp(amount: Int) {
        xp += amount
        val req = level * 35
        if (xp >= req) {
            xp -= req
            level++
            maxHealth = (20f + (level - 1) * 1.0f).coerceAtMost(36f)
            health = maxHealth
            audio.playLevelUp()
            showToast("LEVEL $level! +Max Heart", 0xFFFBBF24)
        }
    }

    private fun spawnLootDrop(x: Float, y: Float, z: Float, itemId: Int, count: Int) {
        val ang = rng.nextFloat() * 2f * PI.toFloat()
        val spd = 1.0f + rng.nextFloat() * 1.2f
        drops.add(LootDrop(x, y, z, cos(ang) * spd, 4.4f, sin(ang) * spd, itemId, count))
    }

    fun spawnBlockParticles(x: Float, y: Float, z: Float, tileId: Int, count: Int, emissive: Float) {
        for (i in 0 until count) {
            if (particles.size >= 220) break
            particles.add(
                Particle(
                    x = x + (rng.nextFloat() - 0.5f) * 0.65f,
                    y = y + (rng.nextFloat() - 0.5f) * 0.65f,
                    z = z + (rng.nextFloat() - 0.5f) * 0.65f,
                    vx = (rng.nextFloat() - 0.5f) * 3.8f,
                    vy = 1.5f + rng.nextFloat() * 3.6f,
                    vz = (rng.nextFloat() - 0.5f) * 3.8f,
                    size = 0.08f + rng.nextFloat() * 0.08f,
                    life = 0.35f + rng.nextFloat() * 0.35f,
                    maxLife = 0.7f,
                    tileId = tileId,
                    emissive = emissive,
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.vy -= 14f * dt
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
            }
            i--
        }
    }

    private fun showToast(message: String, accentHex: Long) {
        currentToast = HudToast(toastIdCounter++, message, accentHex)
        toastTimer = 2.6f
    }

    fun emitSaveSnapshot() {
        val chunkCopies = Array(WorldGrid.TOTAL_CHUNKS) { i -> world.chunks[i].copyOf() }
        val slotCopies = Array(InventoryOps.TOTAL_SLOTS) { i -> slots[i].copy() }
        val bossCopies = bossProgress.toList()
        val meta = WorldMetaData(
            blocksMined = blocksMined,
            phaseIndex = phaseIndex,
            islandTier = islandTier,
            dayTime = dayTime,
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            yaw = yaw,
            pitch = pitch,
            health = health,
            maxHealth = maxHealth,
            hunger = hunger,
            xp = xp,
            level = level,
            selectedHotbarIndex = selectedHotbarIndex,
            cameraMode = cameraMode,
            autoJump = autoJump,
            lookSensitivity = lookSensitivity,
            fov = fov,
            soundEnabled = soundEnabled,
            showFps = showFps,
            coreBlockId = coreBlockId,
        )
        onRequestSave(SaveSnapshot(meta, chunkCopies, slotCopies, bossCopies))
    }

    fun pushHudSnapshot() {
        val curPhase = ProgressionRegistry.phases[phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)]
        val nextPhase = ProgressionRegistry.nextPhase(phaseIndex)
        val hit = targetHit
        val targetName = if (hit != null) {
            val bid = world.getBlock(hit.x, hit.y, hit.z)
            if (hit.x == 0 && hit.y == 0 && hit.z == 0) "Core: ${BlockRegistry.get(bid).name}" else BlockRegistry.get(bid).name
        } else ""
        val altarDist = sqrt(
            (playerX - 0.5f) * (playerX - 0.5f) + (playerZ - (WorldGrid.ALTAR_Z + 0.5f)) * (playerZ - (WorldGrid.ALTAR_Z + 0.5f))
        )
        val timeLabel = when {
            activeBoss != null -> "Boss Wave"
            dayTime in 0.12f..0.48f -> "Day"
            dayTime in 0.48f..0.60f -> "Sunset"
            dayTime in 0.0f..0.12f -> "Dawn"
            else -> "Night"
        }
        val b = activeBoss
        val bossHud = if (b != null) {
            ActiveBossHud(
                bossId = b.def.id,
                name = b.def.name,
                title = b.def.title,
                hp = b.hp.coerceAtLeast(0f),
                maxHp = b.def.maxHp,
                accentHex = b.def.accentColor.toLong() and 0xFFFFFFFFL,
            )
        } else null

        onHudUpdate(
            HudSnapshot(
                loaded = loaded,
                blocksMined = blocksMined,
                phaseIndex = phaseIndex,
                phaseName = curPhase.name,
                nextPhaseBlocks = nextPhase?.minBlocks ?: (blocksMined + 100),
                phaseStartBlocks = curPhase.minBlocks,
                islandTier = islandTier,
                coreBlockName = BlockRegistry.get(coreBlockId).name,
                targetBlockName = targetName,
                targetDistance = hit?.distance ?: 0f,
                nearAltar = altarDist < 4.5f,
                breakProgress = breakProgress.coerceIn(0f, 1f),
                health = health,
                maxHealth = maxHealth,
                hunger = hunger,
                armorDefense = InventoryOps.totalArmorDefense(slots),
                level = level,
                xpProgress = (xp.toFloat() / (level * 35).coerceAtLeast(1)).coerceIn(0f, 1f),
                selectedHotbarIndex = selectedHotbarIndex,
                cameraMode = cameraMode,
                isSneaking = input.isSneaking,
                hitFlashAlpha = hitFlashAlpha,
                voidRescueAlpha = voidRescueAlpha,
                dayTimeLabel = timeLabel,
                fps = fpsCurrent,
                showFps = showFps,
                soundEnabled = soundEnabled,
                autoJump = autoJump,
                lookSensitivity = lookSensitivity,
                fov = fov,
                slots = slots.toList(),
                bossProgress = bossProgress.toList(),
                activeBoss = bossHud,
                toast = currentToast,
                hasExistingSave = hasExistingSave,
                coordsText = "${floor(playerX).toInt()}, ${floor(playerY).toInt()}, ${floor(playerZ).toInt()}",
            )
        )
    }
}
