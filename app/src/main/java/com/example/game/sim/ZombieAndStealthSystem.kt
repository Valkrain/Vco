package com.example.game.sim

import com.example.game.core.AcidPoolNode
import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaBlockDestructionRules
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.CddaLootTables
import com.example.game.core.CddaMovementAndTime
import com.example.game.core.CddaTileId
import com.example.game.core.CddaZombieBashingRules
import com.example.game.core.CombatSkillResolver
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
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
        const val MAX_ACTIVE_ZOMBIES = 32
        private const val IDLE_ACTIVE_PHYSICS_RADIUS_SQ = 36f * 36f
        private const val DEFERRED_POPULATE_INTERVAL_SEC = 0.5f
        const val MAX_POPULATED_CHUNKS_SAVED = 4096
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
    val acidPools = mutableListOf<AcidPoolNode>()
    val electricArcs = mutableListOf<com.example.game.core.ElectricArcFlash>()
    val populatedChunks = HashSet<Long>()

    internal var nextEntityId = 1
    var windAngleRad: Float = 0.45f
    var lastNoiseDb: Float = 0f
    private var scentDepositAccum: Float = 0f
    private var footstepNoiseAccum: Float = 0f
    private var spawnAccum: Float = 0f
    private var stealthXpAccum: Float = 0f
    private var acidBurnCooldown: Float = 0f
    private var breachToastCooldown: Float = 0f
    private val zombieTrapCooldowns = HashMap<Int, Float>()
    private val activeSnapshotBuffer = ArrayList<ZombieEntityState>(MAX_ACTIVE_ZOMBIES)
    private val deferredChunkQueue = ArrayDeque<Long>()
    private val deferredChunkSet = HashSet<Long>()

    fun clearAll() {
        zombies.clear()
        corpses.clear()
        noiseEvents.clear()
        scentCells.clear()
        acidPools.clear()
        electricArcs.clear()
        zombieTrapCooldowns.clear()
        populatedChunks.clear()
        activeSnapshotBuffer.clear()
        deferredChunkQueue.clear()
        deferredChunkSet.clear()
        nextEntityId = 1
        lastNoiseDb = 0f
        scentDepositAccum = 0f
        footstepNoiseAccum = 0f
        spawnAccum = 0f
        stealthXpAccum = 0f
        acidBurnCooldown = 0f
        breachToastCooldown = 0f
    }

    fun currentEvolutionDay(): Int =
        ZombieEvolutionTable.survivalDayFromClock(sim.worldElapsedSeconds)

    /** Emits a dynamic noise pulse at ([x],[y],[z]) with radius proportional to [decibels]. */
    fun emitNoise(
        x: Float,
        y: Float,
        z: Float,
        decibels: Float,
        ignoreZombieId: Int? = null,
        fromZombieBash: Boolean = false,
    ) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || decibels <= 5f) return
        if (noiseEvents.size >= MAX_NOISE_EVENTS) {
            noiseEvents.removeAt(0)
        }
        noiseEvents.add(
            NoiseEvent(
                x = x,
                y = y,
                z = z,
                decibels = decibels,
                ttl = 2.6f,
                sourceZombieId = ignoreZombieId,
                fromZombieBash = fromZombieBash,
            ),
        )
        if (decibels > lastNoiseDb) lastNoiseDb = decibels
        // Forward acoustic cues to wildlife fear and the directional edge-arc sound radar
        sim.wildHygieneHandler.notifyLoudSound(x, z, decibels)
        val dxP = x - sim.playerX
        val dzP = z - sim.playerZ
        if (dxP * dxP + dzP * dzP > 2.25f) {
            val cat = when {
                fromZombieBash -> com.example.game.core.SoundArcCategory.FOOTSTEP_OR_BASH
                decibels >= 55f -> com.example.game.core.SoundArcCategory.SCREAM_OR_GUNFIRE
                else -> com.example.game.core.SoundArcCategory.FOOTSTEP_OR_BASH
            }
            val label = when {
                fromZombieBash -> "Something bashing nearby"
                decibels >= 68f -> "Loud roar or blast"
                else -> "Movement heard"
            }
            sim.wildHygieneHandler.emitDirectionalSound(x, z, decibels, cat, label, alsoLog = fromZombieBash || decibels >= 58f)
        }
        // Immediately wake/alert zombies within effective hearing radius so gunfire/breaches feel snappy
        for (zEntity in zombies) {
            if (ignoreZombieId != null && zEntity.id == ignoreZombieId) continue
            if (zEntity.aiState == ZombieAiState.CHASING) continue
            val dx = x - zEntity.x
            val dz = z - zEntity.z
            val dist = sqrt(dx * dx + dz * dz)
            val effectiveDb = com.example.game.core.CddaAcousticAndSensory.attenuatedNoiseDb(
                world = sim.world,
                x1 = x,
                y1 = y,
                z1 = z,
                x2 = zEntity.x,
                y2 = zEntity.y + 1.0f,
                z2 = zEntity.z,
                sourceDb = decibels,
            )
            val hearRadius = (effectiveDb * 0.42f) * zEntity.variant.hearSensitivity
            if (dist <= hearRadius) {
                // Prevent two nearby investigating zombies from endlessly refreshing each other's timer
                if (fromZombieBash && zEntity.aiState == ZombieAiState.INVESTIGATING && dist <= 3.5f) {
                    continue
                }
                zEntity.aiState = ZombieAiState.INVESTIGATING
                zEntity.targetX = x
                zEntity.targetY = y
                zEntity.targetZ = z
                zEntity.investigateTimer = 10f
            }
        }
    }

    /** Peak attenuated noise (dB) currently reaching the player within [maxDist], used for sleep quality & wake-ups. */
    fun peakNoiseDbNearPlayer(maxDist: Float = 24f): Float {
        var peak = 0f
        val maxSq = maxDist * maxDist
        val px = sim.playerX
        val py = sim.playerY + 1.2f
        val pz = sim.playerZ
        for (ne in noiseEvents) {
            if (ne.ttl <= 0f) continue
            val dx = ne.x - px
            val dz = ne.z - pz
            if (dx * dx + dz * dz > maxSq) continue
            val distAtten = sqrt(dx * dx + dz * dz) * 1.15f
            val heard = com.example.game.core.CddaAcousticAndSensory.attenuatedNoiseDb(
                world = sim.world,
                x1 = ne.x,
                y1 = ne.y,
                z1 = ne.z,
                x2 = px,
                y2 = py,
                z2 = pz,
                sourceDb = (ne.decibels - distAtten).coerceAtLeast(0f),
            )
            if (heard > peak) peak = heard
        }
        return peak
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

        val beamOn = sim.flashlightOn || sim.cddaBionics.computeModifiers().headlightActive
        val headlightOn = sim.cddaBionics.computeModifiers().headlightActive
        var base = if (inDarkSubsurface) {
            when {
                headlightOn -> 20.5f
                beamOn -> 18.0f
                holdingGlowstick -> 11.5f
                localBlk >= 0.45f -> 14.0f
                localBlk >= 0.18f -> 9.0f
                else -> 4.5f
            }
        } else {
            when {
                isNight && headlightOn -> 21.0f
                isNight && beamOn -> 18.5f
                isNight && holdingGlowstick -> 11.0f
                isNight -> 6.5f
                isDuskOrDawn && beamOn -> 18.0f
                isDuskOrDawn -> 11.5f
                else -> 16.0f
            }
        }
        if (sim.input.isSneaking) base *= 0.60f
        if (sim.input.isSprinting) base *= 1.18f
        if (isPlayerInCover()) base *= 0.72f
        if (sim.isDiving && sim.inWaterNow) base *= com.example.game.core.CddaSwimmingRules.DIVE_AGGRO_MULTIPLIER
        return base.coerceIn(1.5f, 22f)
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
            if (BlockRegistry.blocksSight(b)) return false
            if (BlockId.isDoorBlock(b) && !sim.redstoneAndUtilitySystem.isDoorOpen(sx, sy, sz)) return false
            if (sim.farmingAndFireSystem.sampleSmokeDensityAt(sx + 0.5f, sy + 0.5f, sz + 0.5f) >= 0.55f) return false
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

    /** Marks a set of chunk keys as already populated without spawning zombies. */
    fun markChunksPopulated(chunkKeys: Collection<Long>) {
        populatedChunks.addAll(chunkKeys)
    }

    /** Encodes populated chunk keys into a compact base-36 comma-separated save blob. */
    fun encodePopulatedChunks(): String {
        if (populatedChunks.isEmpty()) return ""
        return populatedChunks
            .take(MAX_POPULATED_CHUNKS_SAVED)
            .joinToString(",") { it.toString(36) }
    }

    /** Restores populated chunk keys from a saved ZPOP blob. */
    fun decodePopulatedChunks(blob: String?) {
        populatedChunks.clear()
        if (blob.isNullOrBlank()) return
        for (tok in blob.split(',')) {
            val trimmed = tok.trim()
            if (trimmed.isEmpty()) continue
            trimmed.toLongOrNull(36)?.let { populatedChunks.add(it) }
        }
    }

    /** Populates zombies for all newly generated initial chunks around spawn, closest-first. */
    fun populateInitialChunks(chunkKeys: Collection<Long>, minPlayerClearance: Float = 12f): Int {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return 0
        val playerCx = sim.world.toChunkX(floor(sim.playerX).toInt())
        val playerCz = sim.world.toChunkZ(floor(sim.playerZ).toInt())
        val sortedKeys = chunkKeys.sortedBy { key ->
            val dx = com.example.game.core.WorldGrid.unpackColumnX(key) - playerCx
            val dz = com.example.game.core.WorldGrid.unpackColumnZ(key) - playerCz
            dx * dx + dz * dz
        }
        var total = 0
        for (key in sortedKeys) {
            val cx = com.example.game.core.WorldGrid.unpackColumnX(key)
            val cz = com.example.game.core.WorldGrid.unpackColumnZ(key)
            total += populateChunkIfNeeded(cx, cz, minPlayerClearance = minPlayerClearance)
        }
        return total
    }

    /**
     * One-time biome-based zombie population when chunk ([cx], [cz]) is generated.
     * Once a chunk is marked in [populatedChunks], it is never repopulated so cleared areas stay cleared.
     * If [MAX_ACTIVE_ZOMBIES] is temporarily full, the chunk is left unmarked so it can populate once slots open.
     */
    fun populateChunkIfNeeded(
        cx: Int,
        cz: Int,
        minPlayerClearance: Float = 10f,
    ): Int {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return 0
        val key = com.example.game.core.WorldGrid.packColumnKey(cx, cz)
        if (populatedChunks.contains(key)) return 0
        if (zombies.size >= MAX_ACTIVE_ZOMBIES) {
            if (deferredChunkSet.add(key)) deferredChunkQueue.addLast(key)
            return 0
        }
        populatedChunks.add(key)
        deferredChunkSet.remove(key)

        val worldSeed = sim.world.worldSeed
        val chunkSize = com.example.game.core.WorldGrid.CHUNK_SIZE
        val baseWx = cx * chunkSize
        val baseWz = cz * chunkSize
        val centerWx = baseWx + chunkSize / 2
        val centerWz = baseWz + chunkSize / 2
        val district = CddaDistrictGenerator.districtAt(worldSeed, centerWx, centerWz)
        val overmap = com.example.game.core.OvermapBlueprint.tileAtWorld(worldSeed, centerWx, centerWz)

        val chunkSeed = (worldSeed xor (cx.toLong() * 0x9E3779B97F4A7C15UL.toLong()) xor (cz.toLong() * 0xBF58476D1CE4E5B9UL.toLong())) + 0x517CC1B727220A95L
        val chunkRng = kotlin.random.Random(chunkSeed)

        val targetCount = computeBiomeChunkSpawnCount(district, overmap.special, chunkRng)
        if (targetCount <= 0) return 0

        val day = currentEvolutionDay()
        var spawned = 0
        val clearanceSq = minPlayerClearance * minPlayerClearance
        var attempts = 0
        while (spawned < targetCount && zombies.size < MAX_ACTIVE_ZOMBIES && attempts < targetCount * 6) {
            attempts++
            val wx = baseWx + 1 + chunkRng.nextInt(chunkSize - 2)
            val wz = baseWz + 1 + chunkRng.nextInt(chunkSize - 2)
            val dx = (wx + 0.5f) - sim.playerX
            val dz = (wz + 0.5f) - sim.playerZ
            if (dx * dx + dz * dz < clearanceSq) continue
            if (!sim.world.inBounds(wx, 2, wz)) continue
            val groundY = findChunkSurfaceSpawnY(wx, wz) ?: continue
            val variant = pickVariantForBiome(district, overmap.special, groundY, day, chunkRng)
            zombies.add(
                ZombieEntityState(
                    id = nextEntityId++,
                    variant = variant,
                    x = wx + 0.5f,
                    y = groundY.toFloat(),
                    z = wz + 0.5f,
                    yaw = chunkRng.nextFloat() * 360f,
                    hp = variant.maxHp,
                ),
            )
            spawned++
        }
        return spawned
    }

    internal fun computeBiomeChunkSpawnCount(
        district: com.example.game.core.UrbanDistrict,
        special: com.example.game.core.OvermapSpecialKind,
        rng: kotlin.random.Random,
    ): Int {
        val roll = rng.nextInt(100)
        var count = when (district) {
            com.example.game.core.UrbanDistrict.COMMERCIAL,
            com.example.game.core.UrbanDistrict.SOCIAL,
            -> when {
                roll < 25 -> 2
                roll < 85 -> 1
                else -> 0
            }
            com.example.game.core.UrbanDistrict.INDUSTRIAL,
            com.example.game.core.UrbanDistrict.DERELICT,
            -> when {
                roll < 20 -> 2
                roll < 78 -> 1
                else -> 0
            }
            com.example.game.core.UrbanDistrict.RESIDENTIAL -> when {
                roll < 15 -> 2
                roll < 65 -> 1
                else -> 0
            }
            com.example.game.core.UrbanDistrict.FARM,
            com.example.game.core.UrbanDistrict.RANCH,
            -> if (roll < 25) 1 else 0
            com.example.game.core.UrbanDistrict.SWAMP -> if (roll < 20) 1 else 0
            com.example.game.core.UrbanDistrict.FIELD -> if (roll < 12) 1 else 0
            com.example.game.core.UrbanDistrict.WOODS,
            com.example.game.core.UrbanDistrict.FOREST,
            -> if (roll < 10) 1 else 0
        }
        if (special == com.example.game.core.OvermapSpecialKind.MILITARY_BUNKER ||
            special == com.example.game.core.OvermapSpecialKind.SCIENCE_LAB ||
            special == com.example.game.core.OvermapSpecialKind.HOSPITAL
        ) {
            count = (count + 1).coerceAtMost(3)
        }
        return count
    }

    private fun pickVariantForBiome(
        district: com.example.game.core.UrbanDistrict,
        special: com.example.game.core.OvermapSpecialKind,
        groundY: Int,
        day: Int,
        rng: kotlin.random.Random,
    ): ZombieVariant {
        if (groundY < -1) return pickSubsurfaceVariant(0, 0, groundY, day, rng)
        if (special == com.example.game.core.OvermapSpecialKind.MILITARY_BUNKER) {
            val r = rng.nextInt(100)
            return when {
                day >= 3 && r < 24 -> ZombieVariant.BRUTE
                r < 52 -> ZombieVariant.RUNNER
                r < 76 -> ZombieVariant.GRABBER
                r < 90 -> ZombieVariant.BOOMER
                else -> ZombieVariant.SHAMBLER
            }
        }
        if (special == com.example.game.core.OvermapSpecialKind.SCIENCE_LAB) {
            val r = rng.nextInt(100)
            return when {
                day >= 2 && r < 24 -> ZombieVariant.SHOCKER
                day >= 2 && r < 48 -> ZombieVariant.SPITTER
                r < 70 -> ZombieVariant.BOOMER
                r < 85 -> ZombieVariant.GRABBER
                else -> ZombieVariant.SHAMBLER
            }
        }
        val r = rng.nextInt(100)
        return when (district) {
            com.example.game.core.UrbanDistrict.SWAMP -> when {
                day >= 2 && r < 28 -> ZombieVariant.SPITTER
                r < 48 -> ZombieVariant.BOOMER
                r < 62 -> ZombieVariant.GRABBER
                else -> ZombieVariant.SHAMBLER
            }
            com.example.game.core.UrbanDistrict.INDUSTRIAL -> when {
                day >= 3 && r < 20 -> ZombieVariant.BRUTE
                day >= 2 && r < 34 -> ZombieVariant.SMOKER
                day >= 2 && r < 44 -> ZombieVariant.SHOCKER
                r < 62 -> ZombieVariant.GRABBER
                else -> ZombieEvolutionTable.pickVariantForDay(day, rng)
            }
            com.example.game.core.UrbanDistrict.SOCIAL -> when {
                r < 20 -> ZombieVariant.SCREAMER
                r < 42 -> ZombieVariant.RUNNER
                r < 56 -> ZombieVariant.GRABBER
                else -> ZombieEvolutionTable.pickVariantForDay(day, rng)
            }
            com.example.game.core.UrbanDistrict.DERELICT -> when {
                day >= 2 && r < 22 -> ZombieVariant.SPITTER
                r < 38 -> ZombieVariant.BOOMER
                day >= 2 && r < 52 -> ZombieVariant.SMOKER
                else -> ZombieEvolutionTable.pickVariantForDay(day, rng)
            }
            com.example.game.core.UrbanDistrict.WOODS,
            com.example.game.core.UrbanDistrict.FOREST,
            com.example.game.core.UrbanDistrict.FIELD,
            com.example.game.core.UrbanDistrict.FARM,
            com.example.game.core.UrbanDistrict.RANCH,
            -> when {
                r < 68 -> ZombieVariant.SHAMBLER
                r < 88 -> ZombieVariant.RUNNER
                else -> ZombieVariant.GRABBER
            }
            else -> ZombieEvolutionTable.pickVariantForDay(day, rng)
        }
    }

    private fun findChunkSurfaceSpawnY(wx: Int, wz: Int): Int? {
        val estSurface = CddaDistrictGenerator.surfaceYAt(sim.world.worldSeed, wx, wz)
        val top = (sim.world.maxY - 2).coerceAtMost(estSurface + 8)
        val bottom = (sim.world.minY + 1).coerceAtLeast(estSurface - 6)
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

    private fun pickSubsurfaceVariant(
        wx: Int,
        wz: Int,
        groundY: Int,
        day: Int,
        rng: kotlin.random.Random = sim.rng,
    ): ZombieVariant {
        val om = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, wx, wz)
        val r = rng.nextInt(100)
        return when {
            om.special == com.example.game.core.OvermapSpecialKind.MILITARY_BUNKER -> when {
                r < 8 -> ZombieVariant.HULK
                r < 34 -> ZombieVariant.BRUTE
                r < 62 -> ZombieVariant.RUNNER
                r < 80 -> ZombieVariant.BOOMER
                r < 84 -> ZombieVariant.NECROMANCER
                else -> ZombieVariant.GRABBER
            }
            om.special == com.example.game.core.OvermapSpecialKind.SCIENCE_LAB || groundY <= -20 -> when {
                r < 24 -> ZombieVariant.SHOCKER
                r < 48 -> ZombieVariant.SPITTER
                r < 68 -> ZombieVariant.BOOMER
                r < 74 -> ZombieVariant.NECROMANCER
                r < 88 -> ZombieVariant.BRUTE
                else -> ZombieVariant.GRABBER
            }
            groundY in -18..-2 -> when {
                r < 20 -> ZombieVariant.SPITTER
                r < 36 -> ZombieVariant.SHOCKER
                r < 52 -> ZombieVariant.BOOMER
                r < 64 -> ZombieVariant.NECROMANCER
                r < 80 -> ZombieVariant.GRABBER
                r < 92 -> ZombieVariant.RUNNER
                else -> ZombieVariant.SHAMBLER
            }
            else -> ZombieEvolutionTable.pickVariantForDay(day, rng)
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
        sim.scentGrid.activeTrackers = 0

        // Sync shared world wind from WeatherAndSeasonState and decay/drift scent cells downwind
        windAngleRad = sim.weatherState.windAngleRad
        val windSpeedScale = (sim.weatherState.windSpeedMps / 4.5f).coerceIn(0.35f, 2.8f)
        val windX = cos(windAngleRad) * 0.35f * windSpeedScale
        val windZ = sin(windAngleRad) * 0.35f * windSpeedScale

        val rainIntensity = sim.weatherState.weather.rainIntensity
        val nearFire = sim.isNearCampfire()
        val scentIt = scentCells.iterator()
        while (scentIt.hasNext()) {
            val sc = scentIt.next()
            sc.x += windX * dt
            sc.z += windZ * dt
            val smokeDensity = sim.farmingAndFireSystem.sampleSmokeDensityAt(sc.x, sim.playerY + 0.5f, sc.z)
            val maskMult = com.example.game.core.CddaAcousticAndSensory.scentDecayMultiplier(
                rainIntensity = rainIntensity,
                nearFire = nearFire,
                smokeDensity = smokeDensity,
            )
            sc.strength -= dt * 3.4f * maskMult
            if (sc.strength <= 1f) scentIt.remove()
        }

        scentDepositAccum += dt
        if (scentDepositAccum >= 1.25f) {
            scentDepositAccum = 0f
            val baseScent = 55f + (if (sim.cddaSurvival.hasActiveBleeding) 35f else 0f) + (if (sim.input.isSprinting) 15f else 0f)
            if (scentCells.size >= MAX_SCENT_CELLS) scentCells.removeAt(0)
            scentCells.add(ScentCell(sim.playerX, sim.playerZ, baseScent.coerceAtMost(100f)))
        }
        // Blood pools from downed/butchered carcasses emit strong downwind scent until washed by rain
        sim.bloodScentAccum += dt
        if (sim.bloodScentAccum >= 2.2f) {
            sim.bloodScentAccum = 0f
            var emitted = 0
            for (bp in sim.cddaButchery.bloodPools) {
                if (emitted >= 6 || bp.strength < 12f) continue
                if (scentCells.size >= MAX_SCENT_CELLS) scentCells.removeAt(0)
                scentCells.add(ScentCell(bp.x, bp.z, (bp.strength * 0.85f).coerceIn(12f, 95f)))
                emitted++
            }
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
                emitNoise(sim.playerX, sim.playerY, sim.playerZ, db * sim.effectiveStats.noiseMultiplier)
            }
        }

        // Zombies only populate once on chunk generation (or from unpulped corpse revival); cleared areas stay cleared.

        val visRadius = computePlayerVisibilityRadius()
        val playerEyeY = sim.playerY + if (sim.input.isSneaking) GameSimulation.CROUCH_EYE_OFFSET else GameSimulation.STAND_EYE_OFFSET

        if (breachToastCooldown > 0f) {
            breachToastCooldown = (breachToastCooldown - dt).coerceAtLeast(0f)
        }

        // Update active zombies using a reusable buffer (zero per-frame list allocation)
        val evictRadius = sim.viewDistanceChunks.coerceIn(2, 10) + 1
        val playerCx = sim.world.toChunkX(floor(sim.playerX).toInt())
        val playerCz = sim.world.toChunkZ(floor(sim.playerZ).toInt())
        val hasNoise = noiseEvents.isNotEmpty()
        activeSnapshotBuffer.clear()
        activeSnapshotBuffer.addAll(zombies)
        var nearbyUnspottedForStealthXp = false
        for (z in activeSnapshotBuffer) {
            if (z !in zombies) continue
            if (z.hitFlash > 0f) z.hitFlash = (z.hitFlash - dt * 3.5f).coerceAtLeast(0f)
            if (z.swingAnim > 0f) z.swingAnim = (z.swingAnim - dt * 3.2f).coerceAtLeast(0f)
            if (z.attackCooldown > 0f) z.attackCooldown = (z.attackCooldown - dt).coerceAtLeast(0f)
            if (z.specialCooldown > 0f) z.specialCooldown = (z.specialCooldown - dt).coerceAtLeast(0f)
            if (z.bashCooldown > 0f) z.bashCooldown = (z.bashCooldown - dt).coerceAtLeast(0f)
            if (z.staggerTimer > 0f) z.staggerTimer = (z.staggerTimer - dt).coerceAtLeast(0f)
            if (z.reviveRiseAnim > 0f) z.reviveRiseAnim = (z.reviveRiseAnim - dt * 0.85f).coerceAtLeast(0f)
            if (z.mutationFlash > 0f) z.mutationFlash = (z.mutationFlash - dt * 1.4f).coerceAtLeast(0f)
            val evolutionDay = ZombieEvolutionTable.survivalDayFromClock(sim.worldElapsedSeconds)
            if (evolutionDay >= 2 && z.variant != ZombieVariant.SKELETAL_JUGGERNAUT && z.hp > 0f) {
                z.evolutionTimer -= dt
                if (z.evolutionTimer <= 0f) {
                    val evolved = ZombieEvolutionTable.nextEvolutionTarget(z.variant, evolutionDay, sim.rng)
                    if (evolved != null && evolved != z.variant) {
                        val idx = zombies.indexOf(z)
                        if (idx >= 0) {
                            val hpFrac = (z.hp / z.variant.maxHp).coerceIn(0.35f, 1f)
                            val upgraded = ZombieEntityState(
                                id = z.id,
                                variant = evolved,
                                x = z.x,
                                y = z.y,
                                z = z.z,
                                yaw = z.yaw,
                                hp = (evolved.maxHp * hpFrac).coerceAtLeast(evolved.maxHp * 0.65f),
                                aiState = z.aiState,
                                targetX = z.targetX,
                                targetY = z.targetY,
                                targetZ = z.targetZ,
                                investigateTimer = z.investigateTimer,
                                evolutionTimer = ZombieEntityState.DEFAULT_EVOLUTION_SECONDS * 1.45f,
                                mutationFlash = 1.0f,
                                appearanceSeed = z.appearanceSeed,
                            )
                            zombies[idx] = upgraded
                            sim.spawnBlockParticles(z.x, z.y + 1.0f, z.z, com.example.game.core.CddaTileId.ZOMBIE_BONE_SPIKE, 10, 1.05f)
                            sim.wildHygieneHandler.log(
                                com.example.game.core.TacticalLogCategory.HAZARD,
                                "A nearby ${z.variant.label} mutates into a ${evolved.label}!",
                                evolved.accentHex,
                            )
                            continue
                        }
                    } else {
                        z.evolutionTimer = ZombieEntityState.DEFAULT_EVOLUTION_SECONDS
                    }
                }
            }
            val prevTrapCd = zombieTrapCooldowns[z.id] ?: 0f
            if (prevTrapCd > 0f) {
                val nextTrapCd = prevTrapCd - dt
                if (nextTrapCd <= 0f) zombieTrapCooldowns.remove(z.id) else zombieTrapCooldowns[z.id] = nextTrapCd
            }

            val dxP = sim.playerX - z.x
            val dyP = sim.playerY - z.y
            val dzP = sim.playerZ - z.z
            val distSq = dxP * dxP + dzP * dzP

            // Despawn idle zombies only once they leave the active streaming eviction ring
            // (so newly generated edge chunks at 64-90+ blocks never lose their zombies on the next tick).
            val zCx = sim.world.toChunkX(floor(z.x).toInt())
            val zCz = sim.world.toChunkZ(floor(z.z).toInt())
            if (z.aiState == ZombieAiState.IDLE &&
                (kotlin.math.abs(zCx - playerCx) > evictRadius || kotlin.math.abs(zCz - playerCz) > evictRadius)
            ) {
                zombies.remove(z)
                zombieTrapCooldowns.remove(z.id)
                continue
            }

            // Lightweight dormancy for far-away idle zombies (> 36m): skip per-frame collision/physics
            // and throttle sensory scans so distant fog zombies never cause stutter or jitter.
            val isFarIdle = z.aiState == ZombieAiState.IDLE && distSq > IDLE_ACTIVE_PHYSICS_RADIUS_SQ
            if (isFarIdle) {
                z.isMoving = false
                z.senseCooldown -= dt
                if (z.senseCooldown <= 0f) {
                    z.senseCooldown = if (hasNoise) 0.45f else 1.1f
                    if (hasNoise || distSq <= (visRadius + 4f) * (visRadius + 4f)) {
                        evaluateZombieSenses(z, dxP, dyP, dzP, sqrt(distSq), visRadius, playerEyeY)
                    }
                }
                continue
            }

            val distHoriz = sqrt(distSq)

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

        // Drain at most one deferred chunk per interval when zombie cap frees up (zero column-scan hitch)
        if (deferredChunkQueue.isNotEmpty() && zombies.size < MAX_ACTIVE_ZOMBIES) {
            spawnAccum += dt
            if (spawnAccum >= DEFERRED_POPULATE_INTERVAL_SEC) {
                spawnAccum = 0f
                while (deferredChunkQueue.isNotEmpty()) {
                    val key = deferredChunkQueue.removeFirst()
                    deferredChunkSet.remove(key)
                    if (populatedChunks.contains(key)) continue
                    val cx = com.example.game.core.WorldGrid.unpackColumnX(key)
                    val cz = com.example.game.core.WorldGrid.unpackColumnZ(key)
                    if (sim.world.isStreaming && !sim.world.hasColumn(cx, cz)) continue
                    populateChunkIfNeeded(cx, cz, minPlayerClearance = 16f)
                    break
                }
            }
        } else {
            spawnAccum = 0f
        }

        updateCorpses(dt)
        updateAcidPools(dt)
        updateElectricArcs(dt)
    }

    /** Spawns jagged cyan lightning arc flashes around an electric bolt impact point. */
    fun spawnElectricArcBurst(x: Float, y: Float, z: Float, count: Int = 3) {
        val baseSeed = sim.rng.nextInt(1, 9999)
        for (i in 0 until count) {
            if (electricArcs.size >= 18) electricArcs.removeAt(0)
            val ang = (sim.rng.nextFloat() * 6.28318f)
            val reach = 0.7f + sim.rng.nextFloat() * 1.15f
            electricArcs.add(
                com.example.game.core.ElectricArcFlash(
                    x1 = x,
                    y1 = y + 0.65f,
                    z1 = z,
                    x2 = x + kotlin.math.cos(ang) * reach,
                    y2 = floor(y) + 0.08f,
                    z2 = z + sin(ang) * reach,
                    ttl = 0.34f + sim.rng.nextFloat() * 0.14f,
                    maxTtl = 0.42f,
                    seed = baseSeed + i * 17,
                ),
            )
        }
    }

    private fun updateElectricArcs(dt: Float) {
        if (electricArcs.isEmpty()) return
        val it = electricArcs.iterator()
        while (it.hasNext()) {
            val arc = it.next()
            arc.ttl -= dt
            if (arc.ttl <= 0f) it.remove()
        }
    }

    /** Spawns or refreshes a caustic acid puddle left by an Acid Spitter. */
    fun spawnAcidPool(x: Float, y: Float, z: Float) {
        for (existing in acidPools) {
            val dx = existing.x - x
            val dz = existing.z - z
            if (dx * dx + dz * dz < 0.85f * 0.85f && abs(existing.y - y) < 1.2f) {
                existing.ttl = maxOf(existing.ttl, 9.0f)
                return
            }
        }
        if (acidPools.size >= 18) acidPools.removeAt(0)
        acidPools.add(AcidPoolNode(x = x, y = y, z = z, radius = 1.15f, ttl = 9.0f))
    }

    /** Decays acid pools and burns player legs/feet when standing in caustic puddles. */
    fun updateAcidPools(dt: Float) {
        if (acidBurnCooldown > 0f) acidBurnCooldown = (acidBurnCooldown - dt).coerceAtLeast(0f)
        if (acidPools.isEmpty()) return
        val it = acidPools.iterator()
        var playerInAcid = false
        while (it.hasNext()) {
            val pool = it.next()
            pool.ttl -= dt
            if (pool.ttl <= 0f) {
                it.remove()
                continue
            }
            val dx = sim.playerX - pool.x
            val dz = sim.playerZ - pool.z
            if (dx * dx + dz * dz <= pool.radius * pool.radius && abs(sim.playerY - pool.y) <= 1.25f) {
                playerInAcid = true
            }
        }
        if (playerInAcid && acidBurnCooldown <= 0f) {
            acidBurnCooldown = 0.85f
            val targetLeg = if (sim.rng.nextBoolean()) LimbZone.LEFT_LEG else LimbZone.RIGHT_LEG
            val hit = sim.applyCddaArmorMitigatedHit(
                rawDamage = 3.6f,
                damageKind = com.example.game.core.DamageKind.ACID,
                forcedLimb = targetLeg,
                bleedChance = 0.12f,
                heavyBleedChance = 0.0f,
                deepBiteChance = 0.0f,
            )
            sim.cddaSurvival.pain = (sim.cddaSurvival.pain + 3.0f).coerceAtMost(100f)
            sim.syncScalarHealthFromLimbs()
            sim.hitFlashAlpha = maxOf(sim.hitFlashAlpha, 0.35f)
            sim.spawnBlockParticles(sim.playerX, sim.playerY + 0.25f, sim.playerZ, CddaTileId.CHEMICAL_SPILL, 5, 0.85f)
            val bootAcid = com.example.game.core.CddaClothingAndArmor.degradeFootwearInAcid(sim.slots, baseWear = 5)
            when {
                bootAcid.newlyShredded && bootAcid.bootName != null -> {
                    sim.showToast("Acid melted your ${bootAcid.bootName}!", 0xFFEF4444)
                    sim.wildHygieneHandler.log(
                        com.example.game.core.TacticalLogCategory.HAZARD,
                        "Caustic acid melted your ${bootAcid.bootName}!",
                        0xFFEF4444,
                    )
                }
                bootAcid.newlyTorn && bootAcid.bootName != null -> {
                    sim.showToast("Acid is eating through your ${bootAcid.bootName}!", 0xFFF97316)
                }
                bootAcid.protectedByRubber && bootAcid.bootName != null -> {
                    sim.showToast("${bootAcid.bootName} resists the acid pool!", 0xFF84CC16)
                }
                else -> {
                    sim.showToast("Caustic acid burns your ${hit.limb.label}! Move out!", 0xFF84CC16)
                }
            }
            if (hit.fatalVitalLoss) {
                sim.physicsSystem.handleCddaPlayerDeath()
            }
        }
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
        val effectiveSight = minOf(z.variant.sightRange * z.body.sightMultiplier(), visRadius)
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
            if (ne.sourceZombieId != null && ne.sourceZombieId == z.id) continue
            val ndx = ne.x - z.x
            val ndz = ne.z - z.z
            val ndist = sqrt(ndx * ndx + ndz * ndz)
            if (ne.fromZombieBash && z.aiState == ZombieAiState.INVESTIGATING && ndist <= 3.5f) continue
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

        // 3. Wind-carried Scent Trail check (tracks strongest nearby odor cell; Boomer bile heavily boosts scent!)
        if (z.aiState != ZombieAiState.CHASING) {
            val bileActive = sim.aimHazardHandler.hazardState.bileBlindnessSec > 0f
            val bileBonus = if (bileActive) com.example.game.core.CddaHazardRules.BILE_SCENT_BONUS_BLOCKS else 0f
            if (bileActive && distHoriz <= (11.5f + bileBonus) * z.variant.scentSensitivity && abs(dyP) <= 6.5f) {
                z.aiState = ZombieAiState.INVESTIGATING
                z.targetX = sim.playerX
                z.targetY = sim.playerY
                z.targetZ = sim.playerZ
                z.investigateTimer = 8.5f
                return
            }
            var bestCell: ScentCell? = null
            var bestStrength = 22f / z.variant.scentSensitivity
            for (sc in scentCells) {
                val sdx = sc.x - z.x
                val sdz = sc.z - z.z
                val sdist = sqrt(sdx * sdx + sdz * sdz)
                if (sdist <= (9.5f + bileBonus) * z.variant.scentSensitivity) {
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
                sim.scentGrid.activeTrackers++
                return
            }
            if (!(sim.isDiving && sim.inWaterNow)) {
                val threshold = (14f / z.variant.scentSensitivity).coerceIn(5f, 24f)
                val grad = sim.scentGrid.gradientDirectionAt(z.x, z.z, threshold = threshold)
                if (grad != null) {
                    z.aiState = ZombieAiState.INVESTIGATING
                    z.targetX = z.x + grad.first * 3.5f
                    z.targetY = z.y
                    z.targetZ = z.z + grad.second * 3.5f
                    z.investigateTimer = 5.5f
                    sim.scentGrid.activeTrackers++
                    return
                }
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

        // Staggered zombies cannot advance, attack, or trigger specials until they recover
        if (z.staggerTimer > 0f) {
            z.isMoving = false
            z.vy = (z.vy - 22f * dt).coerceAtLeast(-20f)
            val nextY = z.y + z.vy * dt
            if (z.vy <= 0f && collidesZombie(z.x, nextY, z.z)) {
                val groundCell = floor(nextY).toInt() + 1
                if (!collidesZombie(z.x, groundCell.toFloat(), z.z)) z.y = groundCell.toFloat()
                z.vy = 0f
            } else if (z.vy > 0f && collidesZombie(z.x, nextY, z.z)) {
                z.vy = 0f
            } else {
                z.y = nextY
            }
            return
        }

        // Smoker continuously billows choking ash smoke that blocks sightlines while active nearby
        if (z.variant.emitsSmoke && z.specialCooldown <= 0f && (z.aiState == ZombieAiState.CHASING || distHoriz <= 14f)) {
            z.specialCooldown = 4.5f
            sim.farmingAndFireSystem.spawnTacticalSmokeCloud(
                x = z.x,
                y = z.y + 0.8f,
                z = z.z,
                radius = 3.6f,
                durationSec = 10f,
                peakDensity = 0.78f,
            )
        }

        when (z.aiState) {
            ZombieAiState.CHASING -> {
                val tx = z.targetX - z.x
                val tz = z.targetZ - z.z
                val td = sqrt(tx * tx + tz * tz)
                val clearMeleeLos = distHoriz <= 0.85f ||
                    hasLineOfSight(z.x, z.y + 1.15f, z.z, sim.playerX, sim.playerY + 1.0f, sim.playerZ)
                val preferredStopDist = when {
                    !clearMeleeLos -> 0.35f
                    z.variant.revivesCorpses && distHoriz in 5.0f..11.5f -> 6.4f
                    z.variant.spitsAcid && distHoriz in 3.6f..8.0f -> 4.2f
                    z.variant.spewsBile && distHoriz in 2.6f..5.6f -> 3.4f
                    else -> z.variant.attackRange * 0.72f
                }
                if (td > preferredStopDist && z.abilityWindup <= 0.01f) {
                    moveDirX = tx / td
                    moveDirZ = tz / td
                    speed = z.variant.chaseSpeed
                }
                z.yaw = Math.toDegrees(atan2(dxP.toDouble(), (-dzP).toDouble())).toFloat()
                // Screamer shriek: emits an 85 dB piercing alert calling nearby zombies and rattling unprotected ears
                if (z.variant.shrieksAlert &&
                    !z.body.isDestroyed(LimbZone.HEAD) &&
                    distHoriz <= 14.5f &&
                    abs(dyP) <= 5.0f &&
                    z.specialCooldown <= 0f
                ) {
                    triggerScreamerShriek(z, distHoriz)
                }
                // Boomer telegraphed bile spit: swells gut over 0.80s, then blinds & scents player
                if (z.variant.spewsBile &&
                    !z.body.isDestroyed(LimbZone.HEAD) &&
                    distHoriz <= 6.2f &&
                    abs(dyP) <= 3.5f &&
                    z.specialCooldown <= 0f &&
                    hasLineOfSight(z.x, z.y + 1.35f, z.z, sim.playerX, sim.playerY + 1.1f, sim.playerZ)
                ) {
                    z.abilityWindup = (z.abilityWindup + dt / 0.80f).coerceAtMost(1f)
                    if (sim.rng.nextFloat() < dt * 7f) {
                        sim.spawnBlockParticles(z.x, z.y + 1.35f, z.z, CddaTileId.ZOMBIE_BOOMER_BILE, 2, 0.5f)
                    }
                    if (z.abilityWindup >= 1f) {
                        triggerBoomerBileSpit(z, distHoriz)
                    }
                } else if (z.variant.spewsBile && z.abilityWindup > 0f) {
                    z.abilityWindup = (z.abilityWindup - dt * 2.2f).coerceAtLeast(0f)
                }
                // Ranged mutant specials (Spitter acid glob & Shocker electric arc)
                if (z.variant.spitsAcid &&
                    !z.body.isDestroyed(LimbZone.HEAD) &&
                    distHoriz in 2.6f..11.5f &&
                    abs(dyP) <= 4.5f &&
                    z.specialCooldown <= 0f &&
                    hasLineOfSight(z.x, z.y + 1.45f, z.z, sim.playerX, sim.playerY + 1.1f, sim.playerZ)
                ) {
                    launchSpitterAcidGlob(z, dxP, dyP, dzP, distHoriz)
                } else if (z.variant.firesElectricity &&
                    !z.body.isDestroyed(LimbZone.TORSO) &&
                    distHoriz in 2.1f..8.2f &&
                    abs(dyP) <= 4.0f &&
                    z.specialCooldown <= 0f &&
                    hasLineOfSight(z.x, z.y + 1.45f, z.z, sim.playerX, sim.playerY + 1.1f, sim.playerZ)
                ) {
                    launchShockerElectricBolt(z, dxP, dyP, dzP, distHoriz)
                }
                // Melee strike if close enough and unobstructed by a solid barrier
                if (distHoriz <= z.variant.attackRange && abs(dyP) <= 1.8f && z.attackCooldown <= 0f && clearMeleeLos && z.abilityWindup <= 0.05f) {
                    performZombieMeleeAttack(z, dxP, dzP)
                }
            }
            ZombieAiState.INVESTIGATING -> {
                z.investigateTimer -= dt
                val tx = z.targetX - z.x
                val tz = z.targetZ - z.z
                val td = sqrt(tx * tx + tz * tz)
                if (td > 0.55f && z.investigateTimer > 0f) {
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

        // Necromancer channeling: revives nearest unpulped corpse within 11.5 blocks
        if (z.variant.revivesCorpses && !z.body.isDestroyed(LimbZone.HEAD) && z.specialCooldown <= 0f) {
            val targetCorpse = findNearestRevivableCorpse(z.x, z.y, z.z, maxDist = 11.5f)
            if (targetCorpse != null && zombies.size < 14) {
                speed = 0f
                z.abilityWindup = (z.abilityWindup + dt / 1.10f).coerceAtMost(1f)
                if (sim.rng.nextFloat() < dt * 8f) {
                    sim.spawnBlockParticles(z.x, z.y + 1.75f, z.z, CddaTileId.ZOMBIE_NECRO_RUNE, 2, 0.95f)
                    sim.spawnBlockParticles(targetCorpse.x, targetCorpse.y + 0.45f, targetCorpse.z, CddaTileId.ZOMBIE_NECRO_RUNE, 2, 0.95f)
                }
                if (z.abilityWindup >= 1f) {
                    reviveCorpseByNecromancer(z, targetCorpse)
                }
            } else if (z.abilityWindup > 0f) {
                z.abilityWindup = (z.abilityWindup - dt * 2f).coerceAtLeast(0f)
            }
        }

        // Scale movement speed by leg integrity (crawlers move at ~24% speed)
        speed *= z.body.speedMultiplier()

        // Check floor traps & slow-obstacle furniture at zombie's feet
        val fx = floor(z.x).toInt()
        val fy = floor(z.y + 0.12f).toInt()
        val fz = floor(z.z).toInt()
        if (sim.world.inBounds(fx, fy, fz)) {
            val stepBlock = sim.world.getBlock(fx, fy, fz)
            when (stepBlock) {
                BlockId.SPIKE_TRAP -> {
                    speed *= 0.55f
                    if ((zombieTrapCooldowns[z.id] ?: 0f) <= 0f) {
                        zombieTrapCooldowns[z.id] = 0.95f
                        sim.audio.playHit(com.example.game.core.SoundKind.WOOD)
                        emitNoise(z.x, z.y, z.z, 26f)
                        val legZone = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                        if (damageZombie(z, 8f, hitZone = legZone)) return
                    }
                }
                BlockId.SNARE_TRAP -> {
                    speed *= 0.40f
                    if ((zombieTrapCooldowns[z.id] ?: 0f) <= 0f) {
                        zombieTrapCooldowns[z.id] = 1.25f
                        sim.audio.playHit(com.example.game.core.SoundKind.GRASS)
                        val legZone = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                        if (damageZombie(z, 3.5f, hitZone = legZone)) return
                    }
                }
                BlockId.BEAR_TRAP,
                BlockId.NAILBOARD_TRAP,
                BlockId.CALTROPS,
                BlockId.TRIPWIRE_ALARM,
                BlockId.SPIKE_TRAP,
                BlockId.CHAINLINK_FENCE -> {
                    val isElectricFenceBlock = stepBlock == BlockId.CHAINLINK_FENCE
                    val trapRec = sim.cddaTraps.trapAt(fx, fy, fz)
                    if (isElectricFenceBlock && trapRec?.kind != com.example.game.core.CddaTrapKind.ELECTRIC_FENCE) {
                        // Plain non-electrified fence
                    } else if (stepBlock == BlockId.TRIPWIRE_ALARM &&
                        trapRec?.kind == com.example.game.core.CddaTrapKind.TRIPWIRE_ALARM &&
                        com.example.game.core.ContainerCoord(fx, fy, fz) in sim.silencedAlarms
                    ) {
                        speed *= 0.85f
                    } else if (trapRec?.kind == com.example.game.core.CddaTrapKind.ELECTRIC_FENCE) {
                        if ((zombieTrapCooldowns[z.id] ?: 0f) <= 0f) {
                            val shocked = sim.cddaPowerGrid.triggerElectricFenceShock(
                                fx, fy, fz, sim.dayTime, sim.weatherState.solarMultiplier(),
                            )
                            if (shocked) {
                                zombieTrapCooldowns[z.id] = 1.1f
                                speed *= 0.35f
                                z.vy = maxOf(z.vy, 2.0f)
                                emitNoise(z.x, z.y, z.z, 10f)
                                sim.audio.playHit(com.example.game.core.SoundKind.ORE)
                                sim.spawnBlockParticles(z.x, z.y + 0.4f, z.z, TileId.SWATCH_DIAMOND, 6, 0.7f)
                                val shockDmg = trapRec.kind.damage
                                if (damageZombie(z, shockDmg, hitZone = com.example.game.core.LimbZone.TORSO)) return
                            }
                        }
                    } else {
                        val tr = sim.cddaTraps.triggerAt(fx, fy, fz)
                        if (tr != null) {
                            speed *= if (tr.kind == com.example.game.core.CddaTrapKind.BEAR_TRAP || tr.kind == com.example.game.core.CddaTrapKind.SPIKED_PIT) 0.22f else 0.50f
                            zombieTrapCooldowns[z.id] = tr.slowSeconds.coerceAtLeast(0.6f)
                            emitNoise(z.x, z.y, z.z, tr.noiseRadius)
                            sim.audio.playHit(
                                if (tr.kind == com.example.game.core.CddaTrapKind.TRIPWIRE_ALARM || tr.isExplosive) com.example.game.core.SoundKind.ORE else com.example.game.core.SoundKind.WOOD,
                            )
                            sim.showToast(tr.logMessage, if (tr.kind == com.example.game.core.CddaTrapKind.TRIPWIRE_ALARM) 0xFFF59E0B else 0xFFEF4444)
                            if (tr.consumed) {
                                sim.world.setBlock(fx, fy, fz, BlockId.AIR)
                            }
                            if (tr.isExplosive) {
                                sim.screenShake = maxOf(sim.screenShake, 0.45f)
                                sim.spawnBlockParticles(fx + 0.5f, fy + 0.4f, fz + 0.5f, TileId.SWATCH_FIRE, 14, 0.9f)
                                sim.farmingAndFireSystem.spawnSmokeCloud(fx + 0.5f, fy + 0.6f, fz + 0.5f, density = 0.85f, ttl = 6.0f)
                                val blastR2 = 3.8f * 3.8f
                                val nearby = zombies.filter { nz ->
                                    nz.id != z.id && (nz.x - z.x) * (nz.x - z.x) + (nz.z - z.z) * (nz.z - z.z) <= blastR2
                                }
                                for (nz in nearby) {
                                    damageZombie(nz, tr.damage * 0.55f, hitZone = com.example.game.core.LimbZone.TORSO)
                                }
                            }
                            if (tr.fluidPayload != null) {
                                val tempC = sim.weatherState.effectiveAirTempC(isSheltered = false, isUnderground = fy < 0, nearHeatSource = false)
                                val fl = tr.fluidPayload
                                sim.cddaPhysicalFluids.pourAt(fx, fy, fz, fl, amount = 4, ambientTempC = tempC)
                                if (fl.isFlammable && sim.world.inBounds(fx, fy, fz)) {
                                    sim.world.setBlock(fx, fy, fz, BlockId.FIRE)
                                    sim.cddaFireAndSmoke.ignite(fx, fy, fz, BlockId.CAMPFIRE, durationSeconds = 9f)
                                }
                            }
                            if (tr.damage > 0f) {
                                val legZone = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                                if (damageZombie(z, tr.damage, hitZone = legZone)) return
                            }
                            sim.saveDirty = true
                        } else {
                            speed *= 0.72f
                        }
                    }
                }
                BlockId.WOODEN_TABLE -> {
                    speed *= 0.68f
                }
            }
        }
        val railX = floor(z.x).toInt()
        val railY = com.example.game.core.CddaPowerGridManager.thirdRailTileY(z.y)
        val railZ = floor(z.z).toInt()
        val zombieOnGround = abs(z.vy) <= 0.05f && collidesZombie(z.x, z.y - 0.08f, z.z)
        if (sim.world.inBounds(railX, railY, railZ) &&
            !z.variant.firesElectricity &&
            com.example.game.core.CddaPowerGridManager.isSteppingOnThirdRail(
                blockAtFeet = sim.world.getBlock(railX, railY, railZ),
                entityY = z.y,
                onGround = zombieOnGround,
            ) &&
            sim.cddaPowerGrid.isThirdRailLiveAt(railX, railY, railZ)
        ) {
            speed *= 0.45f
            if ((zombieTrapCooldowns[z.id] ?: 0f) <= 0f) {
                zombieTrapCooldowns[z.id] = 0.85f
                z.vy = maxOf(z.vy, 2.2f)
                sim.audio.playHit(com.example.game.core.SoundKind.ORE)
                emitNoise(z.x, z.y, z.z, 18f)
                sim.spawnBlockParticles(z.x, z.y + 0.15f, z.z, TileId.SWATCH_DIAMOND, 6, 0.7f)
                sim.spawnBlockParticles(z.x, z.y + 0.15f, z.z, TileId.SWATCH_GOLD, 4, 0.7f)
                val legZone = if (sim.rng.nextBoolean()) com.example.game.core.LimbZone.LEFT_LEG else com.example.game.core.LimbZone.RIGHT_LEG
                if (damageZombie(z, 6f, hitZone = legZone)) return
            }
        }

        // Apply horizontal movement with 1-block step-up (blocked for legless crawlers and tall barriers) and obstacle bashing
        z.isMoving = speed > 0.05f
        if (z.isMoving) {
            val canStepUp = !z.body.isCrawler()
            val canBash = z.aiState == ZombieAiState.CHASING || z.aiState == ZombieAiState.INVESTIGATING
            val stepX = moveDirX * speed * dt
            val stepZ = moveDirZ * speed * dt
            val nextX = z.x + stepX
            val nextZ = z.z + stepZ
            val probeEdgeX = nextX + if (stepX >= 0f) ZOMBIE_HALF_WIDTH else -ZOMBIE_HALF_WIDTH
            val probeEdgeZ = nextZ + if (stepZ >= 0f) ZOMBIE_HALF_WIDTH else -ZOMBIE_HALF_WIDTH
            var bashedThisTick = false
            if (abs(stepX) > 0.0001f) {
                if (!collidesZombie(nextX, z.y, z.z)) {
                    z.x = nextX
                } else if (canStepUp &&
                    !isBlockedByNoStepUpObstacle(nextX, z.y, z.z) &&
                    !collidesZombie(nextX, z.y + 1.05f, z.z)
                ) {
                    z.x = nextX
                    z.y += 1.02f
                } else if (canBash) {
                    bashedThisTick = tryZombieBashAhead(z, probeEdgeX, z.z)
                }
            }

            if (abs(stepZ) > 0.0001f) {
                if (!collidesZombie(z.x, z.y, nextZ)) {
                    z.z = nextZ
                } else if (canStepUp &&
                    !isBlockedByNoStepUpObstacle(z.x, z.y, nextZ) &&
                    !collidesZombie(z.x, z.y + 1.05f, nextZ)
                ) {
                    z.z = nextZ
                    z.y += 1.02f
                } else if (!bashedThisTick && canBash) {
                    tryZombieBashAhead(z, z.x, probeEdgeZ)
                }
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

    private fun launchSpitterAcidGlob(z: ZombieEntityState, dxP: Float, dyP: Float, dzP: Float, distHoriz: Float) {
        z.specialCooldown = 3.8f
        z.swingAnim = 1.0f
        val safeDist = distHoriz.coerceAtLeast(0.5f)
        val horizSpeed = 10.5f
        val flightTime = (safeDist / horizSpeed).coerceIn(0.25f, 1.3f)
        val gravity = 7.5f
        val startY = z.y + 1.42f * z.variant.bodyScale
        val targetY = sim.playerY + 0.95f
        val vy = ((targetY - startY) + 0.5f * gravity * flightTime * flightTime) / flightTime
        sim.projectiles.add(
            Projectile(
                x = z.x + (dxP / safeDist) * 0.45f,
                y = startY,
                z = z.z + (dzP / safeDist) * 0.45f,
                vx = (dxP / safeDist) * horizSpeed,
                vy = vy,
                vz = (dzP / safeDist) * horizSpeed,
                damage = 7.5f,
                life = 2.4f,
                tileId = CddaTileId.CHEMICAL_SPILL,
                fromPlayer = false,
                gravity = gravity,
                kind = ProjectileKind.ACID_SPIT,
            ),
        )
        sim.spawnBlockParticles(z.x, startY, z.z, CddaTileId.CHEMICAL_SPILL, 6, 0.9f)
        emitNoise(z.x, z.y, z.z, 26f)
    }

    private fun launchShockerElectricBolt(z: ZombieEntityState, dxP: Float, dyP: Float, dzP: Float, distHoriz: Float) {
        z.specialCooldown = 3.2f
        z.swingAnim = 1.0f
        val startY = z.y + 1.45f * z.variant.bodyScale
        val dY = (sim.playerY + 1.05f) - startY
        val dist3d = sqrt(dxP * dxP + dY * dY + dzP * dzP).coerceAtLeast(0.5f)
        val speed = 15.5f
        sim.projectiles.add(
            Projectile(
                x = z.x + (dxP / dist3d) * 0.45f,
                y = startY,
                z = z.z + (dzP / dist3d) * 0.45f,
                vx = (dxP / dist3d) * speed,
                vy = (dY / dist3d) * speed,
                vz = (dzP / dist3d) * speed,
                damage = 9.0f,
                life = 1.2f,
                tileId = TileId.SWATCH_DIAMOND,
                fromPlayer = false,
                gravity = 0f,
                kind = ProjectileKind.ELECTRIC_BOLT,
            ),
        )
        sim.spawnBlockParticles(z.x, startY, z.z, TileId.SWATCH_DIAMOND, 9, 1.0f)
        emitNoise(z.x, z.y, z.z, 36f)
    }

    /** Screamer piercing shriek: alerts nearby zombies with 85 dB noise and shocks unprotected player ears. */
    private fun triggerScreamerShriek(z: ZombieEntityState, distHoriz: Float) {
        z.specialCooldown = 9.5f
        z.swingAnim = 1.0f
        emitNoise(z.x, z.y + 1.4f, z.z, 85f, ignoreZombieId = z.id)
        sim.spawnBlockParticles(z.x, z.y + 1.55f, z.z, TileId.MAT_CRIMSON_LACQUER, 10, 0.9f)
        sim.audio.playHurt()
        if (distHoriz <= 12f) {
            if (sim.cddaSurvival.earplugsActive) {
                sim.showToast("Screamer shriek muffled by your Earplugs!", 0xFF22D3EE)
            } else {
                sim.cddaSurvival.tinnitusSeconds = maxOf(sim.cddaSurvival.tinnitusSeconds, 5.5f)
                    .coerceAtMost(com.example.game.core.CddaAcousticAndSensory.MAX_TINNITUS_SECONDS)
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain + 5f).coerceAtMost(100f)
                sim.screenShake = maxOf(sim.screenShake, 0.36f)
                sim.showToast("SCREAMER SHRIEK! Nearby zombies alerted & ears ringing!", 0xFFF43F5E)
            }
        }
    }

    /** Boomer pressurized bile spit: blinds player with lime bile & draws nearby zombies via scent. */
    private fun triggerBoomerBileSpit(z: ZombieEntityState, distHoriz: Float) {
        z.abilityWindup = 0f
        z.specialCooldown = 6.5f
        z.swingAnim = 1.0f
        sim.audio.playHurt()
        sim.spawnBlockParticles(z.x, z.y + 1.45f, z.z, CddaTileId.ZOMBIE_BOOMER_BILE, 12, 0.75f)
        emitNoise(z.x, z.y + 1.2f, z.z, 44f, ignoreZombieId = z.id)
        if (distHoriz <= 6.5f) {
            sim.aimHazardHandler.applyBoomerBile(com.example.game.core.CddaHazardRules.BILE_BLIND_DEFAULT_SEC)
        }
    }

    /** Boomer explosive death burst: pops on defeat, splattering bile across 3.6 blocks. */
    private fun triggerBoomerDeathBurst(z: ZombieEntityState) {
        sim.spawnBlockParticles(z.x, z.y + 0.95f, z.z, CddaTileId.ZOMBIE_BOOMER_BILE, 18, 0.85f)
        emitNoise(z.x, z.y + 0.9f, z.z, 64f, ignoreZombieId = z.id)
        val dx = sim.playerX - z.x
        val dy = sim.playerY - z.y
        val dz = sim.playerZ - z.z
        val dist = sqrt(dx * dx + dz * dz)
        if (dist <= 3.6f && abs(dy) <= 2.4f) {
            sim.aimHazardHandler.applyBoomerBile(16f)
        }
    }

    fun findNearestRevivableCorpse(x: Float, y: Float, z: Float, maxDist: Float = 11.5f): ZombieCorpseState? {
        var best: ZombieCorpseState? = null
        var bestD2 = maxDist * maxDist
        for (c in corpses) {
            if (c.isPulped) continue
            if (abs(c.y - y) > 3.0f) continue
            val dx = c.x - x
            val dz = c.z - z
            val d2 = dx * dx + dz * dz
            if (d2 < bestD2) {
                bestD2 = d2
                best = c
            }
        }
        return best
    }

    /** Necromancer dark pulse: raises a fallen unpulped corpse back into active combat with rising animation. */
    fun reviveCorpseByNecromancer(necro: ZombieEntityState, corpse: ZombieCorpseState): ZombieEntityState? {
        if (corpse.isPulped) return null
        corpses.remove(corpse)
        necro.abilityWindup = 0f
        necro.specialCooldown = 7.5f
        necro.swingAnim = 1.0f
        val revived = ZombieEntityState(
            id = nextEntityId++,
            variant = corpse.variant,
            x = corpse.x,
            y = corpse.y,
            z = corpse.z,
            yaw = corpse.yaw,
            hp = corpse.variant.maxHp * 0.78f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            investigateTimer = 10f,
            appearanceSeed = corpse.appearanceSeed,
            reviveRiseAnim = 1.0f,
        ).also {
            it.body.applyDestroyedMask(corpse.destroyedLimbMask, intactRatio = 0.78f)
        }
        zombies.add(revived)
        sim.spawnBlockParticles(necro.x, necro.y + 1.65f, necro.z, CddaTileId.ZOMBIE_NECRO_RUNE, 10, 1.0f)
        sim.spawnBlockParticles(corpse.x, corpse.y + 0.55f, corpse.z, CddaTileId.ZOMBIE_NECRO_RUNE, 16, 1.0f)
        emitNoise(corpse.x, corpse.y + 0.8f, corpse.z, 34f, ignoreZombieId = necro.id)
        sim.audio.playLevelUp()
        sim.showToast("Necromancer revived a fallen ${corpse.variant.label}!", 0xFFA855F7)
        sim.saveDirty = true
        return revived
    }

    private fun isBlockedByNoStepUpObstacle(ax: Float, baseY: Float, az: Float): Boolean {
        val minX = floor(ax - ZOMBIE_HALF_WIDTH).toInt()
        val maxX = floor(ax + ZOMBIE_HALF_WIDTH).toInt()
        val minZ = floor(az - ZOMBIE_HALF_WIDTH).toInt()
        val maxZ = floor(az + ZOMBIE_HALF_WIDTH).toInt()
        val lowY = floor(baseY + 0.10f).toInt()
        val highY = floor(baseY + 1.35f).toInt()
        for (bx in minX..maxX) for (bz in minZ..maxZ) for (by in lowY..highY) {
            if (!sim.world.inBounds(bx, by, bz)) continue
            if (!sim.isBlockSolidForMovement(bx, by, bz)) continue
            if (CddaZombieBashingRules.isNoStepUpObstacle(sim.world.getBlock(bx, by, bz))) {
                return true
            }
        }
        return false
    }

    /**
     * Scans feet/waist and upper/head levels at the zombie's forward collision edge
     * for the highest-priority solid obstacle that zombies are allowed to bash.
     */
    private fun findBashableObstacleAhead(z: ZombieEntityState, probeX: Float, probeZ: Float): Triple<Int, Int, Int>? {
        val bx = floor(probeX).toInt()
        val bz = floor(probeZ).toInt()
        val waistY = floor(z.y + 0.35f).toInt()
        val headY = floor(z.y + 1.35f).toInt()
        val footY = floor(z.y).toInt()
        val candidateYs = if (z.body.isCrawler()) {
            intArrayOf(waistY, footY)
        } else {
            intArrayOf(waistY, headY, footY)
        }
        for (by in candidateYs) {
            if (!sim.world.inBounds(bx, by, bz)) continue
            if (!sim.isBlockSolidForMovement(bx, by, bz)) continue
            val bid = sim.world.getBlock(bx, by, bz)
            if (CddaZombieBashingRules.isZombieBashable(bid)) {
                return Triple(bx, by, bz)
            }
        }
        return null
    }

    /**
     * Executes a discrete standard-timing zombie bash strike against an eligible wooden,
     * glass, drywall, or soft furniture obstacle. Stone, metal, and reinforced blocks are
     * strictly untouched (zero damage, zero cracks).
     */
    private fun tryZombieBashAhead(z: ZombieEntityState, probeX: Float, probeZ: Float): Boolean {
        val target = findBashableObstacleAhead(z, probeX, probeZ) ?: return false
        val (bx, by, bz) = target
        val bid = sim.world.getBlock(bx, by, bz)
        val maxHp = sim.blockDamageSystem.maxDurability(bid)
        if (!maxHp.isFinite()) return false

        val toBlockX = (bx + 0.5f) - z.x
        val toBlockZ = (bz + 0.5f) - z.z
        if (toBlockX * toBlockX + toBlockZ * toBlockZ > 0.0004f) {
            z.yaw = Math.toDegrees(atan2(toBlockX.toDouble(), (-toBlockZ).toDouble())).toFloat()
        }

        if (z.bashCooldown > 0f) return true

        val dmg = CddaZombieBashingRules.damagePerBashStrike(
            blockId = bid,
            maxBlockHp = maxHp,
            variant = z.variant,
            armIntegrityMultiplier = z.body.attackDamageMultiplier(),
        )
        if (dmg <= 0f) return false

        z.bashCooldown = CddaZombieBashingRules.bashSwingIntervalSeconds(z.variant)
        z.swingAnim = 1.0f

        val def = BlockRegistry.get(bid)
        val res = sim.blockDamageSystem.applyDamage(bx, by, bz, amount = dmg)
        if (res.destroyed) {
            handleZombieBrokeBlock(z, bx, by, bz, bid, def)
        } else {
            sim.audio.playHit(def.sound)
            val particleCount = if (z.variant == ZombieVariant.HULK || z.variant == ZombieVariant.BRUTE) 5 else 3
            sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, particleCount, def.emissive)
            val hitNoise = CddaZombieBashingRules.bashNoiseDb(bid, z.variant, brokeBlock = false)
            emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, hitNoise, ignoreZombieId = z.id, fromZombieBash = true)
            sim.saveDirty = true
        }
        return true
    }

    private fun handleZombieBrokeBlock(
        z: ZombieEntityState,
        bx: Int,
        by: Int,
        bz: Int,
        bid: Byte,
        def: BlockDef,
    ) {
        val packed = GrowthNode.packCoord(bx, by, bz)
        sim.audio.playBreak(def.sound)
        val burstCount = if (z.variant == ZombieVariant.HULK) 16 else 12
        sim.spawnBlockParticles(bx + 0.5f, by + 0.5f, bz + 0.5f, def.sideTile, burstCount, def.emissive)

        // Preserve player storage items, roll degraded world-container loot, and drop smashed salvage
        if (BlockId.isPlayerStorageBlock(bid)) {
            sim.redstoneAndUtilitySystem.dropChestContentsOnBreak(packed, bx, by, bz)
        }
        when {
            BlockId.isCddaContainer(bid) -> {
                val district = CddaDistrictGenerator.districtAt(sim.world.worldSeed, bx, bz)
                val special = com.example.game.core.OvermapBlueprint.tileAtWorld(sim.world.worldSeed, bx, bz).special
                val rolled = CddaLootTables.rollPoiLoot(bid, district, special, sim.rng)
                val kept = if (rolled.size > 1) rolled.dropLast(1) else rolled
                for (drop in kept) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.75f, bz + 0.5f, drop.itemId, drop.count)
                }
                for (salvage in CddaBlockDestructionRules.smashedSalvageDropsFor(bid, sim.rng)) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.75f, bz + 0.5f, salvage.itemId, salvage.count)
                }
            }
            bid == BlockId.PAINTING -> {
                val variant = BlockOrientation.paintingVariant(sim.blockStates[packed] ?: 0)
                sim.spawnLootDrop(bx + 0.5f, by + 0.75f, bz + 0.5f, ItemRegistry.paintingItemIdForVariant(variant), 1)
            }
            CddaFurnitureCatalog.blueprintForBlock(bid) != null -> {
                val bp = CddaFurnitureCatalog.blueprintForBlock(bid)!!
                for (drop in bp.smashedDrops) {
                    if (drop.count > 0) {
                        sim.spawnLootDrop(bx + 0.5f, by + 0.7f, bz + 0.5f, drop.itemId, drop.count)
                    }
                }
            }
            else -> {
                for (salvage in CddaBlockDestructionRules.smashedSalvageDropsFor(bid, sim.rng)) {
                    sim.spawnLootDrop(bx + 0.5f, by + 0.75f, bz + 0.5f, salvage.itemId, salvage.count)
                }
            }
        }

        sim.growthNodes.remove(packed)
        sim.blockStates.remove(packed)
        sim.signTexts.remove(packed)
        if (sim.activeSignCoord == packed) sim.activeSignCoord = null
        sim.world.setBlock(bx, by, bz, BlockId.AIR)
        if (BlockId.isDoorBlock(bid)) {
            sim.redstoneAndUtilitySystem.removePairedDoorHalf(bx, by, bz, bid)
        }
        sim.worldInteractionSystem.resolveSupportCascade(listOf(Triple(bx, by, bz)))
        sim.reconcileWaterFlow(allowResumeExpand = true)
        if (BlockRegistry.isBuildingBlock(bid)) {
            sim.farmingAndFireSystem.checkStructuralCollapse(bx, by, bz)
        }

        val breakNoise = CddaZombieBashingRules.bashNoiseDb(bid, z.variant, brokeBlock = true)
        emitNoise(bx + 0.5f, by + 0.5f, bz + 0.5f, breakNoise, ignoreZombieId = z.id, fromZombieBash = false)

        val dxP = (bx + 0.5f) - sim.playerX
        val dzP = (bz + 0.5f) - sim.playerZ
        val distToPlayer = sqrt(dxP * dxP + dzP * dzP)
        if (distToPlayer <= 16f) {
            val baseShake = if (z.variant == ZombieVariant.HULK || z.variant == ZombieVariant.BRUTE) 0.24f else 0.14f
            val atten = (1f - distToPlayer / 20f).coerceIn(0.35f, 1f)
            sim.screenShake = maxOf(sim.screenShake, baseShake * atten)
            if (breachToastCooldown <= 0f) {
                breachToastCooldown = 1.8f
                val accent = if (CddaZombieBashingRules.isBreachHighSeverity(bid)) 0xFFEF4444L else 0xFFF59E0BL
                val verb = CddaZombieBashingRules.breachVerb(bid)
                sim.showToast("${z.variant.label} $verb ${def.name}!", accent)
            }
        }
        sim.saveDirty = true
    }

    private fun performZombieMeleeAttack(z: ZombieEntityState, dxP: Float, dzP: Float) {
        z.attackCooldown = z.variant.attackCooldown
        z.swingAnim = 1.0f

        if (z.isHallucination) {
            z.hp = 0f
            zombies.remove(z)
            sim.showToast("It flickers and vanishes — just a hallucination!", 0xFFA78BFA)
            return
        }
        // Roll player automatic sidestep Dodge first!
        val dodged = sim.physicsSystem.tryAutoDodgeIncomingAttack(
            attackerX = z.x,
            attackerZ = z.z,
            attackerLabel = z.variant.label,
        )
        if (dodged) return

        val atkMult = z.body.attackDamageMultiplier()
        val rawDmg = z.variant.attackDamage * atkMult
        val (defendedDmg, parried) = sim.roomClearingHandler.resolveIncomingMeleeDefense(z, rawDmg)
        if (parried) return

        val hitKind = if (z.variant == ZombieVariant.BRUTE || z.variant == ZombieVariant.HULK) {
            com.example.game.core.DamageKind.BASH
        } else {
            com.example.game.core.DamageKind.CUT
        }
        val wasBlocking = sim.isBlocking
        val hit = sim.applyCddaArmorMitigatedHit(
            rawDamage = defendedDmg,
            damageKind = hitKind,
            bleedChance = if (wasBlocking) z.variant.bleedChance * 0.25f else z.variant.bleedChance,
            heavyBleedChance = if (wasBlocking) 0f else z.variant.heavyBleedChance,
            deepBiteChance = if (wasBlocking) 0f else z.variant.deepBiteChance,
            bluntFractureBonus = if (wasBlocking) 0f else if (z.variant.smashesHeavyWalls) 2.2f else if (z.variant.knocksBack && atkMult >= 0.65f) 1.5f else 0f,
        )
        sim.syncScalarHealthFromLimbs()
        sim.hitFlashAlpha = if (wasBlocking) 0.28f else 0.68f
        val shake = when {
            wasBlocking -> 0.14f
            z.variant == ZombieVariant.HULK -> 0.58f
            z.variant.knocksBack && atkMult >= 0.65f -> 0.42f
            else -> 0.22f
        }
        sim.screenShake = maxOf(sim.screenShake, shake)
        sim.audio.playHurt()
        emitNoise(sim.playerX, sim.playerY, sim.playerZ, if (z.variant == ZombieVariant.HULK) 42f else 28f)

        if (!wasBlocking && z.variant.grabsPlayer && z.body.canGrab()) {
            sim.cddaSurvival.grabbedTimer = maxOf(sim.cddaSurvival.grabbedTimer, if (z.variant == ZombieVariant.HULK) 3.2f else 2.8f)
            sim.showToast("${z.variant.label} latched onto your ${hit.limb.label}!", 0xFFFB7185)
        } else if (hit.brokeLimb) {
            sim.showToast("${z.variant.label} fractured your ${hit.limb.label}!", 0xFFEF4444)
        } else if (hit.causedDeepBite) {
            sim.showToast("Deep Bite on ${hit.limb.label}! Clean with Antiseptic!", 0xFFFB7185)
        } else if (hit.causedBleeding != com.example.game.core.BleedingLevel.NONE) {
            sim.showToast("${hit.limb.label} is bleeding! Apply a Bandage", 0xFFEF4444)
        }

        if (z.variant.knocksBack && atkMult >= 0.65f) {
            val len = sqrt(dxP * dxP + dzP * dzP).coerceAtLeast(0.1f)
            val horizLaunch = if (z.variant == ZombieVariant.HULK) 9.0f else 6.5f
            val vertLaunch = if (z.variant == ZombieVariant.HULK) 4.2f else 3.2f
            sim.velX += (dxP / len) * horizLaunch
            sim.velZ += (dzP / len) * horizLaunch
            sim.velY = maxOf(sim.velY, vertLaunch)
        }

        if (hit.fatalVitalLoss) {
            sim.physicsSystem.handleCddaPlayerDeath()
        }
        sim.saveDirty = true
    }

    /** Breaks free from an active zombie grab using stamina/strength and shoves nearby grabbers back. */
    fun tryBreakFreeFromGrab(): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (sim.cddaSurvival.grabbedTimer <= 0f) return false
        val staminaCost = 10f
        if (sim.stamina < 4f) {
            sim.showToast("Too exhausted to break free — catch your breath!", 0xFFF59E0B)
            return false
        }
        sim.stamina = (sim.stamina - staminaCost).coerceAtLeast(0f)
        sim.cddaSurvival.addExertion(3.2f)
        val meleeLv = sim.skills.getLevel(SkillId.MELEE)
        val unarmedLv = sim.skills.getLevel(SkillId.UNARMED)
        val armEff = sim.cddaSurvival.armEfficiencyMultiplier()
        val strBonus = (sim.effectiveStats.strength - 8) * 0.03f
        val escapeChance = (0.68f + meleeLv * 0.04f + unarmedLv * 0.05f + strBonus) * armEff
        val brokeFree = sim.cddaSurvival.grabbedTimer <= 1.4f || sim.rng.nextFloat() < escapeChance.coerceIn(0.45f, 0.98f)
        sim.swingProgress = 1f
        sim.audio.playSword()
        emitNoise(sim.playerX, sim.playerY, sim.playerZ, 28f)
        sim.adjustSkillXp(SkillId.UNARMED, if (brokeFree) 12 else 5, announce = false)
        sim.adjustSkillXp(SkillId.MELEE, if (brokeFree) 8 else 3, announce = false)
        if (brokeFree) {
            sim.cddaSurvival.grabbedTimer = 0f
            for (z in zombies) {
                val dx = z.x - sim.playerX
                val dz = z.z - sim.playerZ
                val dist = sqrt(dx * dx + dz * dz)
                if (dist <= 3.0f && dist > 0.01f) {
                    val push = if (z.variant.knocksBack) 0.75f else 1.55f
                    val nx = z.x + (dx / dist) * push
                    val nz = z.z + (dz / dist) * push
                    if (!collidesZombie(nx, z.y, nz)) {
                        z.x = nx
                        z.z = nz
                    }
                    z.attackCooldown = maxOf(z.attackCooldown, 0.9f)
                }
            }
            sim.screenShake = maxOf(sim.screenShake, 0.18f)
            sim.showToast("Broke free and shoved zombie back!", 0xFF34D399)
        } else {
            sim.cddaSurvival.grabbedTimer = (sim.cddaSurvival.grabbedTimer - 1.2f).coerceAtLeast(0.5f)
            sim.showToast("Struggled against grab — tap BREAK FREE again!", 0xFFF59E0B)
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
        return brokeFree
    }

    /** Applies localized player melee/ranged/trap/explosion damage to a zombie body segment; spawns a revivable corpse on defeat. */
    fun damageZombie(
        z: ZombieEntityState,
        damage: Float,
        knockX: Float = 0f,
        knockZ: Float = 0f,
        isCrit: Boolean = false,
        hitZone: com.example.game.core.LimbZone? = null,
        ammoVariant: com.example.game.core.AmmoVariant? = null,
        attackDamageKind: com.example.game.core.DamageKind? = null,
    ): Boolean {
        if (z.hp <= 0f) return false
        if (z.isHallucination) {
            z.hp = 0f
            zombies.remove(z)
            sim.showToast("Your strike passes through smoke — a hallucination.", 0xFFA78BFA)
            return true
        }
        val targetZone = hitZone ?: com.example.game.core.LimbZone.TORSO
        val wpStrike = sim.weakpoints.rollWeakpointStrike(z.variant, sim.rng)
        var scaledDamage = if (ammoVariant != null) {
            val baseArmor = when (z.variant) {
                ZombieVariant.SKELETAL_JUGGERNAUT -> 0.72f
                ZombieVariant.HULK -> 0.55f
                ZombieVariant.BRUTE -> 0.30f
                ZombieVariant.SHOCKER -> 0.15f
                else -> 0f
            }
            val armor = (baseArmor * (1f - wpStrike.armorBypassFraction)).coerceIn(0f, 1f)
            com.example.game.core.CddaFirearmSystem.applyBallisticDamage(damage, ammoVariant, armor)
        } else {
            damage
        }
        // Skeletal Juggernaut bone armor heavily resists cut/pierce unless armor-piercing or blunt bash
        if (z.variant.boneArmored) {
            val baseBoneMult = when {
                ammoVariant == com.example.game.core.AmmoVariant.AP -> 1.05f
                attackDamageKind == com.example.game.core.DamageKind.BASH -> 1.25f
                attackDamageKind == com.example.game.core.DamageKind.CUT -> 0.45f
                ammoVariant == null && attackDamageKind == null -> 0.70f
                else -> 1.0f
            }
            val effBoneMult = if (baseBoneMult < 1f && wpStrike.triggered) {
                baseBoneMult + (1f - baseBoneMult) * wpStrike.armorBypassFraction
            } else baseBoneMult
            scaledDamage *= effBoneMult
        }
        if (wpStrike.triggered) {
            scaledDamage *= wpStrike.damageMultiplier
        }
        val effectiveCrit = isCrit || (wpStrike.triggered && sim.rng.nextFloat() < sim.weakpoints.critChanceBonus(z.variant))
        sim.weakpoints.recordCombatHit(z.variant, isCrit = effectiveCrit)
        val segHit = z.body.applyHit(targetZone, scaledDamage, isCrit = effectiveCrit)
        z.hp -= segHit.effectiveTotalDamage
        if (segHit.fatalSegmentDestroyed) {
            z.hp = 0f
        }
        if (wpStrike.triggered && z.hp > 0f) {
            sim.showToast(wpStrike.label, 0xFFFACC15)
        }
        z.hitFlash = 1.0f
        z.aiState = ZombieAiState.CHASING
        z.targetX = sim.playerX
        z.targetY = sim.playerY
        z.targetZ = sim.playerZ
        z.investigateTimer = 10f
        val kLen = sqrt(knockX * knockX + knockZ * knockZ)
        if (kLen > 0.01f) {
            val push = when (z.variant) {
                ZombieVariant.SKELETAL_JUGGERNAUT -> 0.06f
                ZombieVariant.HULK -> 0.10f
                ZombieVariant.BRUTE -> 0.25f
                else -> 0.55f
            }
            val nx = z.x + (knockX / kLen) * push
            val nz = z.z + (knockZ / kLen) * push
            if (!collidesZombie(nx, z.y, nz)) {
                z.x = nx
                z.z = nz
            }
        }
        val impactY = when (segHit.zone) {
            com.example.game.core.LimbZone.HEAD -> z.y + (if (z.body.isCrawler()) 0.55f else 1.62f) * z.variant.bodyScale
            com.example.game.core.LimbZone.LEFT_LEG, com.example.game.core.LimbZone.RIGHT_LEG -> z.y + 0.42f * z.variant.bodyScale
            else -> z.y + (if (z.body.isCrawler()) 0.40f else 1.05f) * z.variant.bodyScale
        }
        val particleTile = when {
            segHit.newlyDestroyed -> TileId.MAT_CRIMSON_LACQUER
            isCrit -> TileId.SWATCH_GOLD
            else -> TileId.SWATCH_FIRE
        }
        sim.spawnBlockParticles(z.x, impactY, z.z, particleTile, if (segHit.newlyDestroyed) 14 else if (isCrit) 10 else 6, if (isCrit) 0.45f else 0.18f)

        val statusLabel = when {
            segHit.newlyDestroyed -> "${segHit.zoneLabel} DESTROYED"
            segHit.newlyInjured -> "${segHit.zoneLabel} injured"
            else -> "Hit ${segHit.zoneLabel}"
        }
        if (z.hp > 0f) {
            when {
                segHit.becameCrawler -> sim.showToast("${z.variant.label} legs DESTROYED — crawling!", 0xFFEF4444)
                segHit.newlyDestroyed -> sim.showToast("${z.variant.label} ${segHit.zoneLabel} DESTROYED!", 0xFFEF4444)
                segHit.newlyInjured -> sim.showToast("${z.variant.label} ${segHit.zoneLabel} injured", 0xFFF59E0B)
            }
            sim.recordTargetCreatureHud(
                z.body.toHudState(
                    name = z.variant.label,
                    hp = z.hp,
                    maxHp = z.variant.maxHp,
                    accentHex = z.variant.accentHex,
                    lastHitLabel = statusLabel,
                ),
            )
            return false
        }

        // Defeated
        zombies.remove(z)
        if (corpses.size >= MAX_CORPSES) {
            val pulpedIdx = corpses.indexOfFirst { it.isPulped }
            corpses.removeAt(if (pulpedIdx >= 0) pulpedIdx else 0)
        }
        val decapitated = segHit.zone == com.example.game.core.LimbZone.HEAD && segHit.newlyDestroyed
        corpses.add(
            ZombieCorpseState(
                id = nextEntityId++,
                variant = z.variant,
                x = z.x,
                y = z.y,
                z = z.z,
                yaw = z.yaw,
                isPulped = decapitated,
                reviveTimerSeconds = if (decapitated) Float.POSITIVE_INFINITY else ZombieCorpseState.DEFAULT_REVIVE_SECONDS * (0.85f + sim.rng.nextFloat() * 0.45f),
                destroyedLimbMask = z.body.destroyedMask(),
                appearanceSeed = z.appearanceSeed,
            ),
        )
        if (sim.rng.nextFloat() < 0.45f) {
            sim.spawnLootDrop(z.x, z.y + 0.35f, z.z, ItemId.CLOTH_RAG, 1)
        }
        when {
            z.variant == ZombieVariant.HULK -> {
                sim.spawnLootDrop(z.x, z.y + 0.45f, z.z, if (sim.rng.nextBoolean()) ItemId.MEDKIT else ItemId.PAINKILLERS, 1)
            }
            z.variant == ZombieVariant.SHOCKER -> {
                sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, ItemId.BATTERY, 1)
            }
            z.variant == ZombieVariant.SPITTER && sim.rng.nextFloat() < 0.5f -> {
                sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, ItemId.ANTISEPTIC_VIAL, 1)
            }
            z.variant == ZombieVariant.SMOKER -> {
                sim.farmingAndFireSystem.spawnTacticalSmokeCloud(
                    x = z.x,
                    y = z.y + 0.6f,
                    z = z.z,
                    radius = 4.6f,
                    durationSec = 14f,
                    peakDensity = 0.90f,
                )
                sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, ItemId.COAL, 2)
            }
            z.variant == ZombieVariant.SCREAMER && sim.rng.nextFloat() < 0.45f -> {
                sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, ItemId.EARPLUGS, 1)
            }
            z.variant == ZombieVariant.BOOMER -> {
                triggerBoomerDeathBurst(z)
                if (sim.rng.nextFloat() < 0.45f) {
                    sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, ItemId.ANTISEPTIC_VIAL, 1)
                }
            }
            z.variant == ZombieVariant.NECROMANCER -> {
                sim.spawnBlockParticles(z.x, z.y + 1.1f, z.z, CddaTileId.ZOMBIE_NECRO_RUNE, 16, 0.95f)
                val dropId = if (sim.rng.nextBoolean()) ItemId.PRUSSIAN_BLUE else ItemId.POTASSIUM_IODIDE
                sim.spawnLootDrop(z.x, z.y + 0.45f, z.z, dropId, 1)
            }
            z.variant == ZombieVariant.BRUTE || sim.rng.nextFloat() < 0.22f -> {
                val medDrop = if (sim.rng.nextFloat() < 0.5f) ItemId.PAINKILLERS else ItemId.BANDAGE
                sim.spawnLootDrop(z.x, z.y + 0.4f, z.z, medDrop, 1)
            }
        }
        sim.wildHygieneHandler.maybeDropFilthyZombieGarment(z.x, z.y, z.z)
        sim.addXp(z.variant.combatXp)
        sim.recordTargetCreatureHud(null)
        if (decapitated) {
            sim.wildHygieneHandler.log(
                com.example.game.core.TacticalLogCategory.COMBAT,
                "${z.variant.label} head destroyed — will not revive.",
                0xFF34D399,
            )
            sim.showToast("${z.variant.label} HEAD DESTROYED — won't revive!", 0xFF34D399)
        } else {
            sim.wildHygieneHandler.log(
                com.example.game.core.TacticalLogCategory.COMBAT,
                "Downed ${z.variant.label} — pulp corpse to prevent revival.",
                z.variant.accentHex,
            )
            sim.showToast("${z.variant.label} downed — pulp the corpse so it can't rise!", z.variant.accentHex)
        }
        sim.saveDirty = true
        return true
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
    fun findNearbyUnpulpedCorpse(maxDist: Float = 2.0f): ZombieCorpseState? {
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

    /** Ray-sphere pick for melee swings against active zombies (adapts height for legless crawlers). */
    fun pickZombieInAim(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float, reach: Float): ZombieEntityState? {
        var best: ZombieEntityState? = null
        var bestDist = reach
        for (z in zombies) {
            val isCrawler = z.body.isCrawler()
            val cx = z.x
            val cy = z.y + (if (isCrawler) 0.42f else 0.95f) * z.variant.bodyScale
            val cz = z.z
            val vx = cx - ox
            val vy = cy - oy
            val vz = cz - oz
            val proj = vx * dx + vy * dy + vz * dz
            if (proj <= 0f || proj > bestDist) continue
            val px = ox + dx * proj - cx
            val py = oy + dy * proj - cy
            val pz = oz + dz * proj - cz
            val hitRadius = (if (isCrawler) 0.78f else 0.65f) * z.variant.widthScale
            val halfH = (if (isCrawler) 0.58f else 1.05f) * z.variant.bodyScale
            if (px * px + pz * pz <= hitRadius * hitRadius && abs(py) <= halfH) {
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
                    appearanceSeed = c.appearanceSeed,
                ).also {
                    it.body.applyDestroyedMask(c.destroyedLimbMask, intactRatio = 0.70f)
                }
                zombies.add(revived)
                val dist = sqrt((c.x - sim.playerX) * (c.x - sim.playerX) + (c.z - sim.playerZ) * (c.z - sim.playerZ))
                if (dist <= 26f) {
                    sim.showToast("An unpulped ${c.variant.label} corpse just reanimated!", 0xFFEF4444)
                }
                sim.saveDirty = true
            }
        }
    }

    /** Applies radial explosion damage across multiple zombie body segments and auto-pulps nearby corpses. */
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
                val totalBlast = peakDamage * falloff
                val z1 = com.example.game.core.CreatureBodyPartMath.pickExplosionZone(sim.rng, preferLowerBody = cy <= z.y + 0.6f)
                val z2 = com.example.game.core.CreatureBodyPartMath.pickExplosionZone(sim.rng, preferLowerBody = false)
                if (!damageZombie(z, totalBlast * 0.55f, dx, dz, isCrit = falloff > 0.7f, hitZone = z1)) {
                    damageZombie(z, totalBlast * 0.45f, dx * 0.3f, dz * 0.3f, isCrit = false, hitZone = z2)
                }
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

    /** Checks whether the player is underground or has solid blocks overhead (indoor/sheltered roof). */
    fun isPlayerSheltered(): Boolean {
        if (sim.playerY < 0f) return true
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY + 1.8f).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dy in 1..8) {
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
            lastNoiseDb >= 28f || sim.flashlightOn || sim.cddaBionics.computeModifiers().headlightActive -> StealthAlertLevel.CAUTIOUS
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
        val minBoxX = ax - hw
        val maxBoxX = ax + hw
        val minBoxY = ay
        val maxBoxY = ay + h - 0.02f
        val minBoxZ = az - hw
        val maxBoxZ = az + hw
        val minX = floor(minBoxX).toInt()
        val maxX = floor(maxBoxX).toInt()
        val minY = (floor(minBoxY).toInt() - 2).coerceAtLeast(sim.world.minY)
        val maxY = floor(maxBoxY).toInt()
        val minZ = floor(minBoxZ).toInt()
        val maxZ = floor(maxBoxZ).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            if (!sim.world.inBounds(x, y, z)) continue
            if (!sim.isBlockSolidForMovement(x, y, z)) continue
            val b = sim.world.getBlock(x, y, z)
            val state = sim.blockStates[GrowthNode.packCoord(x, y, z)] ?: 0
            if (BlockMechanics.blockIntersectsAabb(
                    blockId = b,
                    bx = x,
                    by = y,
                    bz = z,
                    minX = minBoxX,
                    minY = minBoxY,
                    minZ = minBoxZ,
                    maxX = maxBoxX,
                    maxY = maxBoxY,
                    maxZ = maxBoxZ,
                    blockState = state,
                    tallFences = true,
                )
            ) {
                return true
            }
        }
        return false
    }

    /** Spawns a non-destructive phantom hallucination zombie that vanishes harmlessly on strike or contact. */
    fun spawnHallucinationPhantom() {
        if (zombies.count { it.isHallucination } >= 2) return
        val angle = sim.rng.nextFloat() * (kotlin.math.PI.toFloat() * 2f)
        val dist = 6.0f + sim.rng.nextFloat() * 4.0f
        val px = sim.playerX + kotlin.math.cos(angle) * dist
        val pz = sim.playerZ + kotlin.math.sin(angle) * dist
        val py = sim.playerY
        val phantom = ZombieEntityState(
            id = -(1000 + sim.rng.nextInt(90000)),
            variant = ZombieVariant.SHAMBLER,
            x = px,
            y = py,
            z = pz,
            yaw = angle + kotlin.math.PI.toFloat(),
            hp = 1f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = sim.playerY,
            targetZ = sim.playerZ,
            isHallucination = true,
        )
        zombies.add(phantom)
    }
}
