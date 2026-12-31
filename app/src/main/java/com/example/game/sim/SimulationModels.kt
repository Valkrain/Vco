package com.example.game.sim

import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BossDef

class LootDrop(
    override var x: Float, override var y: Float, override var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    override val itemId: Int, override var count: Int,
    var age: Float = 0f,
    var active: Boolean = true,
    val id: Long = 0L,
    val enchant: Int = com.example.game.core.ToolEnchant.NONE,
) : com.example.game.core.PooledGroundDrop

class Particle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var size: Float, var life: Float, var maxLife: Float,
    val tileId: Int, val emissive: Float = 0f,
    val gravity: Float = 14f,
    val growRate: Float = 0f,
)

class ActiveCampFlare(
    var x: Float,
    var y: Float,
    var z: Float,
    var remainingSeconds: Float,
    val maxSeconds: Float = 45f,
    var noisePulseCooldown: Float = 0f,
    var fxCooldown: Float = 0f,
    var lightCoord: com.example.game.core.ContainerCoord? = null,
)

enum class ProjectileKind {
    ARROW, SNOWBALL, BULLET, PELLET, GRENADE, ACID_SPIT, ELECTRIC_BOLT,
    MOLOTOV, SMOKE_CANISTER, NOISEMAKER, WOOD_ARROW, STEEL_BOLT,
    BROADHEAD_ARROW, FIRE_ARROW, THROWING_KNIFE, STEEL_JAVELIN,
}

class Projectile(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var damage: Float, var life: Float,
    val tileId: Int,
    val fromPlayer: Boolean = false,
    val gravity: Float = 0f,
    val isSnowball: Boolean = false,
    val kind: ProjectileKind = if (isSnowball) ProjectileKind.SNOWBALL else ProjectileKind.ARROW,
    var fuseTimer: Float = 0f,
    var bouncesLeft: Int = 0,
    val sourceItemId: Int = 0,
    val isCrit: Boolean = false,
    val ammoVariant: com.example.game.core.AmmoVariant = com.example.game.core.AmmoVariant.STANDARD,
    var remainingPenetrations: Int = 0,
    var ricochetsLeft: Int = 0,
) {
    companion object {
        const val TRAIL_MAX_POINTS = 14
        const val TRAIL_SAMPLE_INTERVAL = 0.025f
    }

    val trailX = FloatArray(TRAIL_MAX_POINTS)
    val trailY = FloatArray(TRAIL_MAX_POINTS)
    val trailZ = FloatArray(TRAIL_MAX_POINTS)
    var trailCount: Int = 0
        private set
    private var trailHead: Int = 0
    var trailSampleAccum: Float = 0f

    /** Appends a world-space point into the ring buffer, overwriting the oldest point when full. */
    fun recordTrailPoint(px: Float, py: Float, pz: Float) {
        trailX[trailHead] = px
        trailY[trailHead] = py
        trailZ[trailHead] = pz
        trailHead = (trailHead + 1) % TRAIL_MAX_POINTS
        if (trailCount < TRAIL_MAX_POINTS) trailCount++
    }

    /** Maps logical index [0..trailCount-1] (0 = oldest, trailCount-1 = newest) to ring array slot. */
    fun trailRingIndex(logicalIndex: Int): Int {
        val start = if (trailCount == TRAIL_MAX_POINTS) trailHead else 0
        return (start + logicalIndex) % TRAIL_MAX_POINTS
    }

    /** Back-computes curved parabolic history points matching this projectile's exact velocity & gravity. */
    fun seedBallisticTrail(steps: Int = TRAIL_MAX_POINTS, stepDt: Float = TRAIL_SAMPLE_INTERVAL, minY: Float = 0.08f) {
        trailCount = 0
        trailHead = 0
        trailSampleAccum = 0f
        val count = steps.coerceIn(1, TRAIL_MAX_POINTS)
        for (i in count downTo 1) {
            val t = i * stepDt
            val px = x - vx * t
            val py = y - vy * t - 0.5f * gravity * t * t
            val pz = z - vz * t
            if (py >= minY) {
                recordTrailPoint(px, py, pz)
            }
        }
    }
}

class PrimedTntState(
    var x: Float,
    var y: Float,
    var z: Float,
    var vy: Float = 0.12f,
    var fuseTimer: Float = 3.5f,
    val blockX: Int,
    val blockY: Int,
    val blockZ: Int,
)

class FishingBobberState(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var inWater: Boolean = false,
    var waitTimer: Float = 4.5f,
    var biteWindowTimer: Float = 0f,
    var life: Float = 45f,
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
    val body: com.example.game.core.CreatureBodyState = com.example.game.core.CreatureBodyState(
        maxTotalHp = def.maxHp,
        anatomy = com.example.game.core.CreatureAnatomy.HUMANOID,
        allowDestruction = true,
        headDestructionIsFatal = false,
    ),
)

class PassiveAnimalEntityState(
    val id: Int,
    val kind: AnimalKind,
    var x: Float, var y: Float, var z: Float,
    var yaw: Float,
    var hp: Float = 8f,
    var walkTimer: Float = 0.35f,
    var walkDirX: Float = 0f,
    var walkDirZ: Float = 0f,
    var animPhase: Float = 0f,
    var fedTimer: Float = 0f,
    var produceTimer: Float = 22f,
    var hitFlash: Float = 0f,
    var vy: Float = 0f,
    var sizeScale: Float = 1.0f,
    var isBaby: Boolean = false,
    var growthTimer: Float = 0f,
    var isSheared: Boolean = false,
    var woolRegrowTimer: Float = 0f,
    var hopCooldown: Float = 0.8f,
    var bodyPitchDeg: Float = 0f,
    var isMoving: Boolean = false,
    var isAirborne: Boolean = false,
    var inWater: Boolean = false,
    var targetYaw: Float = yaw,
    var turnCooldown: Float = 0f,
    var stuckPauseTimer: Float = 0f,
    var blockedAngle: Float = Float.NaN,
    val maxHp: Float = hp.coerceAtLeast(5f),
    val body: com.example.game.core.CreatureBodyState = com.example.game.core.CreatureBodyState(
        maxTotalHp = hp.coerceAtLeast(5f),
        anatomy = com.example.game.core.CreatureAnatomy.forAnimalBodyType(kind.bodyType),
        allowDestruction = false,
        headDestructionIsFatal = false,
    ),
)

class GrowthNode(
    val x: Int, val y: Int, val z: Int,
    var blockId: Byte,
    var age: Float = 0f,
    var failedRolls: Int = 0,
) {
    fun packedCoord(): Int = packCoord(x, y, z)
    companion object {
        private const val WIDE_FLAG = 0x4000_0000

        /**
         * Packs signed voxel coordinates into a single Int:
         * - Values in [-64..191] keep the legacy 24-bit format (bit 30 = 0) for 100% Skyblock save compatibility.
         * - Wider coordinates (e.g. Traditional 160x64x160 at X/Z -80..79) set bit 30 and encode
         *   10-bit X/Z [-512..511] plus 8-bit Y [-128..127].
         */
        fun packCoord(x: Int, y: Int, z: Int): Int {
            return if (x in -64..191 && y in -64..191 && z in -64..191) {
                ((x + 64) and 0xFF) or (((y + 64) and 0xFF) shl 8) or (((z + 64) and 0xFF) shl 16)
            } else {
                WIDE_FLAG or
                    ((x + 512) and 0x3FF) or
                    (((z + 512) and 0x3FF) shl 10) or
                    (((y + 128) and 0xFF) shl 20)
            }
        }

        fun unpackX(p: Int): Int =
            if ((p and WIDE_FLAG) != 0) (p and 0x3FF) - 512 else (p and 0xFF) - 64

        fun unpackY(p: Int): Int =
            if ((p and WIDE_FLAG) != 0) ((p ushr 20) and 0xFF) - 128 else ((p ushr 8) and 0xFF) - 64

        fun unpackZ(p: Int): Int =
            if ((p and WIDE_FLAG) != 0) ((p ushr 10) and 0x3FF) - 512 else ((p ushr 16) and 0xFF) - 64
    }
}

class EndCrystalState(
    val x: Float, val y: Float, val z: Float,
    var alive: Boolean = true,
    var hitFlash: Float = 0f,
)

class ActiveDragonState(
    var x: Float, var y: Float, var z: Float,
    var yaw: Float = 0f,
    var hp: Float = 760f,
    val maxHp: Float = 760f,
    var orbitAngle: Float = 0f,
    var wingPhase: Float = 0f,
    var attackTimer: Float = 3.2f,
    var diving: Boolean = false,
    var diveTimer: Float = 0f,
    var hitFlash: Float = 0f,
    var spawnTimeMs: Long = System.currentTimeMillis(),
    val crystals: List<EndCrystalState> = listOf(
        EndCrystalState(-9f, 5.2f, -9f),
        EndCrystalState(9f, 5.2f, -9f),
        EndCrystalState(-9f, 5.2f, 9f),
        EndCrystalState(9f, 5.2f, 9f),
    ),
    val body: com.example.game.core.CreatureBodyState = com.example.game.core.CreatureBodyState(
        maxTotalHp = maxHp,
        anatomy = com.example.game.core.CreatureAnatomy.DRAGON,
        allowDestruction = true,
        headDestructionIsFatal = false,
    ),
)

data class HarvestOutcome(
    val drops: List<Pair<Int, Int>>,
    val xp: Int,
    val replaceWithBlock: Byte = BlockId.AIR,
    val missingToolHint: String? = null,
    val missingToolName: String? = null,
)
