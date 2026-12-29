package com.example.game.core

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/** Active burning voxel tracked in the bounded hybrid fire spread engine. */
data class ActiveFireCell(
    val x: Int,
    val y: Int,
    val z: Int,
    val burnSeconds: Float = 0f,
    val durationSeconds: Float = CddaFireAndSmokeEngine.DEFAULT_BURN_DURATION_SEC,
)

/** Outcome of one bounded fire spread tick. */
data class FireTickResult(
    val newlyIgnited: List<ContainerCoord> = emptyList(),
    val burnedOut: List<ContainerCoord> = emptyList(),
)

/** Smoke exposure sample at the player's head position. */
data class SmokeExposureState(
    val density: Float = 0f,
    val isIndoors: Boolean = false,
    val isProtectedByMask: Boolean = false,
    val isCoughing: Boolean = false,
)

/** Persistent smoke cloud emitted by smoke grenades or Smoker zombies. */
data class ActiveSmokeCloud(
    val x: Float,
    val y: Float,
    val z: Float,
    val radius: Float = 4.6f,
    val peakDensity: Float = 0.92f,
    val remainingSec: Float = 22.0f,
    val totalDurationSec: Float = 22.0f,
)

/**
 * Bounded hybrid fire spread & indoor smoke hazard engine for Cataclysm v4.
 * - Real destructive spread across flammable wood/foliage/furniture/barricade blocks.
 * - Stone, concrete, brick, metal, dirt, and water act as natural firebreaks.
 * - Active burning cell set and per-tick spread count are strictly capped for mobile frame rate.
 * - Enclosed indoor smoke lingers thicker and causes coughing/inhalation harm unless wearing a Gas Mask.
 * - Also tracks bounded tactical/Smoker smoke clouds that obscure zombie sightlines and drift with wind.
 */
class CddaFireAndSmokeEngine {
    val activeFires: LinkedHashMap<ContainerCoord, ActiveFireCell> = LinkedHashMap()
    val activeSmokeClouds: MutableList<ActiveSmokeCloud> = ArrayList()

    /** Cooldown accumulator between spread pulses. */
    private var spreadAccumSec: Float = 0f
    private var coughAccumSec: Float = 0f

    var lastSmokeExposure: SmokeExposureState = SmokeExposureState()
        private set

    fun reset() {
        activeFires.clear()
        activeSmokeClouds.clear()
        spreadAccumSec = 0f
        coughAccumSec = 0f
        lastSmokeExposure = SmokeExposureState()
    }

    /** Spawns a bounded persistent smoke cloud (used by smoke grenades and Smoker zombies). */
    fun spawnSmokeCloud(
        x: Float,
        y: Float,
        z: Float,
        radius: Float = 4.6f,
        durationSec: Float = 22.0f,
        peakDensity: Float = 0.92f,
    ) {
        if (activeSmokeClouds.size >= MAX_SMOKE_CLOUDS) {
            activeSmokeClouds.removeAt(0)
        }
        val dur = durationSec.coerceAtLeast(2.0f)
        activeSmokeClouds += ActiveSmokeCloud(
            x = x,
            y = y,
            z = z,
            radius = radius.coerceIn(1.8f, 7.5f),
            peakDensity = peakDensity.coerceIn(0.25f, 1.0f),
            remainingSec = dur,
            totalDurationSec = dur,
        )
    }

    /** Advances persistent smoke clouds with gentle wind drift and fade-out. */
    fun tickSmokeClouds(
        dtSeconds: Float,
        windDirX: Float = 0f,
        windDirZ: Float = 0f,
        windSpeedMps: Float = 0f,
    ) {
        if (dtSeconds <= 0f || activeSmokeClouds.isEmpty()) return
        val drift = (windSpeedMps * 0.045f).coerceIn(0f, 0.45f) * dtSeconds
        val it = activeSmokeClouds.listIterator()
        while (it.hasNext()) {
            val c = it.next()
            val nextRem = c.remainingSec - dtSeconds
            if (nextRem <= 0f) {
                it.remove()
            } else {
                it.set(
                    c.copy(
                        x = c.x + windDirX * drift,
                        z = c.z + windDirZ * drift,
                        remainingSec = nextRem,
                    ),
                )
            }
        }
    }

    /** Samples smoke density contributed strictly by tactical/Smoker smoke clouds at a world point. */
    fun sampleSmokeCloudDensityAt(wx: Float, wy: Float, wz: Float): Float {
        if (activeSmokeClouds.isEmpty()) return 0f
        var sum = 0f
        for (c in activeSmokeClouds) {
            val dx = wx - c.x
            val dy = (wy - c.y) * 1.15f
            val dz = wz - c.z
            val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            if (dist >= c.radius) continue
            val lifeFade = (c.remainingSec / (c.totalDurationSec * 0.25f).coerceAtLeast(1f)).coerceIn(0.15f, 1f)
            val falloff = (1f - dist / c.radius).coerceIn(0f, 1f)
            sum += c.peakDensity * falloff * lifeFade
        }
        return sum.coerceIn(0f, 1f)
    }

    /** Attempts to ignite a flammable coordinate if within bounded active cap. */
    fun ignite(
        x: Int,
        y: Int,
        z: Int,
        blockId: Byte,
        durationSeconds: Float = DEFAULT_BURN_DURATION_SEC,
    ): Boolean {
        if (!isFlammable(blockId)) return false
        if (activeFires.size >= MAX_ACTIVE_FIRES) return false
        val key = ContainerCoord(x, y, z)
        if (key in activeFires) return false
        activeFires[key] = ActiveFireCell(x, y, z, 0f, durationSeconds.coerceAtLeast(4f))
        return true
    }

    fun extinguish(x: Int, y: Int, z: Int) {
        activeFires.remove(ContainerCoord(x, y, z))
    }

    /**
     * Advances burning cells, spreads to bounded adjacent flammable blocks near the player,
     * and burns expired cells out to ash debris or air.
     */
    fun tickFires(
        dtSeconds: Float,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        getBlock: (Int, Int, Int) -> Byte,
        rng: Random = Random.Default,
        windDirX: Float = 0f,
        windDirZ: Float = 0f,
        windSpeedMps: Float = 0f,
    ): FireTickResult {
        if (dtSeconds <= 0f || activeFires.isEmpty()) return FireTickResult()
        val newlyIgnited = ArrayList<ContainerCoord>()
        val burnedOut = ArrayList<ContainerCoord>()

        spreadAccumSec += dtSeconds
        val allowSpread = spreadAccumSec >= SPREAD_INTERVAL_SECONDS
        if (allowSpread) spreadAccumSec = 0f
        var spreadsThisTick = 0

        val windLen = kotlin.math.sqrt(windDirX * windDirX + windDirZ * windDirZ)
        val wnx = if (windLen > 0.001f) windDirX / windLen else 0f
        val wnz = if (windLen > 0.001f) windDirZ / windLen else 0f
        val windBiasStrength = (windSpeedMps / 12f).coerceIn(0f, 0.85f)

        val snapshot = activeFires.values.toList()
        for (cell in snapshot) {
            // Only advance fires within active simulation radius around the player.
            if (abs(cell.x - playerX) > ACTIVE_RADIUS_BLOCKS ||
                abs(cell.z - playerZ) > ACTIVE_RADIUS_BLOCKS ||
                abs(cell.y - playerY) > ACTIVE_RADIUS_VERTICAL
            ) continue

            val block = getBlock(cell.x, cell.y, cell.z)
            if (!isActiveFuel(block)) {
                activeFires.remove(ContainerCoord(cell.x, cell.y, cell.z))
                continue
            }

            if (allowSpread && spreadsThisTick < MAX_SPREADS_PER_TICK && activeFires.size + newlyIgnited.size < MAX_ACTIVE_FIRES) {
                for (offset in SPREAD_OFFSETS) {
                    if (spreadsThisTick >= MAX_SPREADS_PER_TICK) break
                    if (activeFires.size + newlyIgnited.size >= MAX_ACTIVE_FIRES) break
                    val nx = cell.x + offset[0]
                    val ny = cell.y + offset[1]
                    val nz = cell.z + offset[2]
                    val nKey = ContainerCoord(nx, ny, nz)
                    if (nKey in activeFires || nKey in newlyIgnited) continue
                    val nBlock = getBlock(nx, ny, nz)
                    if (!isFlammable(nBlock)) continue
                    val baseChance = spreadChanceFor(nBlock)
                    val windDot = if (windLen > 0.001f) (offset[0] * wnx + offset[2] * wnz) else 0f
                    val windMult = (1.0f + windDot * windBiasStrength * 1.15f).coerceIn(0.32f, 1.95f)
                    if (rng.nextFloat() < (baseChance * windMult).coerceIn(0.04f, 0.92f)) {
                        newlyIgnited += nKey
                        spreadsThisTick++
                    }
                }
            }

            val nextAge = cell.burnSeconds + dtSeconds
            if (nextAge >= cell.durationSeconds) {
                activeFires.remove(ContainerCoord(cell.x, cell.y, cell.z))
                burnedOut += ContainerCoord(cell.x, cell.y, cell.z)
            } else {
                activeFires[ContainerCoord(cell.x, cell.y, cell.z)] = cell.copy(burnSeconds = nextAge)
            }
        }

        for (c in newlyIgnited) {
            val dur = DEFAULT_BURN_DURATION_SEC + rng.nextFloat() * 6f
            activeFires[c] = ActiveFireCell(c.x, c.y, c.z, 0f, dur)
        }
        return FireTickResult(newlyIgnited = newlyIgnited, burnedOut = burnedOut)
    }

    /**
     * Evaluates smoke density at player head height from nearby active fires, campfires, or tactical smoke clouds.
     * Enclosed indoor rooms retain thicker smoke that dissipates slowly.
     */
    fun sampleSmokeExposure(
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        isIndoors: Boolean,
        wornFilterDefense: Float,
        extraHeatSources: List<ContainerCoord> = emptyList(),
        windDirX: Float = 0f,
        windDirZ: Float = 0f,
        windSpeedMps: Float = 0f,
    ): SmokeExposureState {
        val windLen = kotlin.math.sqrt(windDirX * windDirX + windDirZ * windDirZ)
        val wnx = if (windLen > 0.001f) windDirX / windLen else 0f
        val wnz = if (windLen > 0.001f) windDirZ / windLen else 0f
        val windFactor = if (isIndoors) 0.15f else (windSpeedMps / 10f).coerceIn(0f, 1.0f)

        fun plumeContribution(srcX: Float, srcY: Float, srcZ: Float, baseRadius: Float, weight: Float): Float {
            val rx = playerX - srcX
            val ry = playerY - srcY
            val rz = playerZ - srcZ
            val dist = kotlin.math.sqrt(rx * rx + ry * ry + rz * rz)
            val effectiveRadius = baseRadius * (1f + windFactor * 0.45f)
            if (dist > effectiveRadius) return 0f
            val hDist = kotlin.math.sqrt(rx * rx + rz * rz)
            val windAlign = if (windLen > 0.001f && hDist > 0.35f) {
                (rx * wnx + rz * wnz) / hDist
            } else 0f
            val dirMult = (1.0f + windAlign * windFactor * 0.72f).coerceIn(0.30f, 1.65f)
            return (1f - dist / effectiveRadius) * weight * dirMult
        }

        var raw = 0f
        for (cell in activeFires.values) {
            raw += plumeContribution(cell.x + 0.5f, cell.y + 0.5f, cell.z + 0.5f, SMOKE_RADIUS_BLOCKS, 0.65f)
        }
        for (src in extraHeatSources) {
            if (isIndoors) {
                raw += plumeContribution(src.x + 0.5f, src.y + 0.5f, src.z + 0.5f, 4.5f, 0.35f)
            }
        }
        val envFactor = if (isIndoors) 1.55f else 0.72f
        val cloudDensity = sampleSmokeCloudDensityAt(playerX, playerY, playerZ)
        val density = (raw * envFactor + cloudDensity).coerceIn(0f, 1f)
        val protected = wornFilterDefense >= GAS_MASK_THRESHOLD
        val coughing = density >= COUGH_DENSITY_THRESHOLD && !protected
        lastSmokeExposure = SmokeExposureState(
            density = density,
            isIndoors = isIndoors,
            isProtectedByMask = protected && density >= COUGH_DENSITY_THRESHOLD,
            isCoughing = coughing,
        )
        return lastSmokeExposure
    }

    /** Returns inhalation HP damage to apply this tick (0f if protected by Gas Mask or clear air). */
    fun consumeInhalationTick(dtSeconds: Float): Float {
        val st = lastSmokeExposure
        if (!st.isCoughing || dtSeconds <= 0f) {
            coughAccumSec = 0f
            return 0f
        }
        coughAccumSec += dtSeconds
        if (coughAccumSec < COUGH_DAMAGE_INTERVAL_SEC) return 0f
        coughAccumSec = 0f
        return if (st.density >= 0.70f) 2.2f else 1.0f
    }

    fun serialize(): String =
        activeFires.values.joinToString(",") { f ->
            "${f.x}:${f.y}:${f.z}:${f.burnSeconds.roundToInt()}:${f.durationSeconds.roundToInt()}"
        }

    fun deserialize(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        for (entry in raw.split(',')) {
            if (activeFires.size >= MAX_ACTIVE_FIRES) break
            val p = entry.trim().split(':')
            if (p.size != 5) continue
            val x = p[0].toIntOrNull() ?: continue
            val y = p[1].toIntOrNull() ?: continue
            val z = p[2].toIntOrNull() ?: continue
            val age = (p[3].toIntOrNull() ?: 0).toFloat().coerceAtLeast(0f)
            val dur = (p[4].toIntOrNull() ?: DEFAULT_BURN_DURATION_SEC.toInt()).toFloat().coerceAtLeast(4f)
            activeFires[ContainerCoord(x, y, z)] = ActiveFireCell(x, y, z, age, dur)
        }
    }

    companion object {
        const val MAX_ACTIVE_FIRES = 48
        const val MAX_SMOKE_CLOUDS = 16
        const val MAX_SPREADS_PER_TICK = 2
        const val SPREAD_INTERVAL_SECONDS = 3.5f
        const val DEFAULT_BURN_DURATION_SEC = 14f
        const val ACTIVE_RADIUS_BLOCKS = 28f
        const val ACTIVE_RADIUS_VERTICAL = 12f
        const val SMOKE_RADIUS_BLOCKS = 6.5f
        const val COUGH_DENSITY_THRESHOLD = 0.30f
        const val GAS_MASK_THRESHOLD = 0.50f
        const val COUGH_DAMAGE_INTERVAL_SEC = 2.6f

        private val SPREAD_OFFSETS = arrayOf(
            intArrayOf(1, 0, 0),
            intArrayOf(-1, 0, 0),
            intArrayOf(0, 0, 1),
            intArrayOf(0, 0, -1),
            intArrayOf(0, 1, 0),
        )

        /** True for cells that are actively burning as FIRE blocks or still-flammable fuel blocks. */
        fun isActiveFuel(blockId: Byte): Boolean = blockId == BlockId.FIRE || isFlammable(blockId)

        /** Returns true for flammable blocks; stone, concrete, brick, metal, dirt, and water are firebreaks. */
        fun isFlammable(blockId: Byte): Boolean {
            if (isFirebreak(blockId)) return false
            return BlockRegistry.isFlammableBlock(blockId) ||
                blockId == BlockId.REINFORCED_BARRICADE ||
                blockId == BlockId.SMOKING_RACK ||
                blockId == BlockId.BUTCHER_RACK ||
                blockId == BlockId.NAILBOARD_TRAP
        }

        fun isFirebreak(blockId: Byte): Boolean = when (blockId) {
            BlockId.AIR,
            BlockId.WATER,
            BlockId.STONE,
            BlockId.COBBLESTONE,
            BlockId.DIRT,
            BlockId.GRASS,
            BlockId.SAND,
            BlockId.GRAVEL,
            BlockId.BEDROCK,
            BlockId.BRICK_BLOCK,
            BlockId.URBAN_BRICK,
            BlockId.CINDER_BLOCK,
            BlockId.CONCRETE_BRICK,
            BlockId.CORRUGATED_STEEL,
            BlockId.ASPHALT,
            BlockId.ASPHALT_STRIPE,
            BlockId.SIDEWALK,
            BlockId.INDUSTRIAL_FLOOR,
            BlockId.SANDBAG_WALL,
            BlockId.BUNKER_DOOR,
            BlockId.ASH_DEBRIS,
            BlockId.RAIN_FUNNEL,
            -> true
            else -> false
        }

        private fun spreadChanceFor(blockId: Byte): Float = when {
            BlockRegistry.isLeavesBlock(blockId) -> 0.45f
            blockId == BlockId.WILD_GRASS_TUFT || blockId == BlockId.WINDOW_CURTAIN_CLOSED -> 0.50f
            blockId == BlockId.PLYWOOD_BARRICADE || blockId == BlockId.SUPPLY_CRATE -> 0.34f
            blockId == BlockId.REINFORCED_BARRICADE -> 0.16f
            else -> 0.25f
        }
    }
}
