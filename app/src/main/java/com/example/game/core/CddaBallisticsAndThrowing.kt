package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Selectable arrow/bolt ammo drawn directly from inventory stacks (no quiver slot). */
enum class BowAmmoType(
    val itemId: Int,
    val label: String,
    val shortLabel: String,
    val forCrossbow: Boolean,
    val damageMult: Float,
    val armorPiercing: Boolean,
    val ignitesTarget: Boolean,
    val accentHex: Long,
) {
    WOOD_ARROW(ItemId.WOOD_ARROW, "Wood Arrow", "WOOD", false, 1.0f, false, false, 0xFF9C6D46),
    BROADHEAD_ARROW(ItemId.BROADHEAD_ARROW, "Broadhead Arrow", "BROAD", false, 1.45f, true, false, 0xFFEF4444),
    FIRE_ARROW(ItemId.FIRE_ARROW, "Fire Arrow", "FIRE", false, 1.15f, false, true, 0xFFFB923C),
    STEEL_BOLT(ItemId.STEEL_BOLT, "Steel Bolt", "BOLT", true, 1.0f, true, false, 0xFF22D3EE);

    companion object {
        fun forItem(itemId: Int): BowAmmoType? = entries.firstOrNull { it.itemId == itemId }

        fun bowOptions(): List<BowAmmoType> = listOf(WOOD_ARROW, BROADHEAD_ARROW, FIRE_ARROW)

        fun nextAvailable(
            slots: Array<InventorySlot>,
            current: BowAmmoType,
            forCrossbow: Boolean,
        ): BowAmmoType {
            if (forCrossbow) return STEEL_BOLT
            val opts = bowOptions()
            val startIdx = opts.indexOf(current).takeIf { it >= 0 } ?: 0
            for (offset in 1..opts.size) {
                val cand = opts[(startIdx + offset) % opts.size]
                if (InventoryOps.countOf(slots, cand.itemId) > 0) return cand
            }
            return opts[(startIdx + 1) % opts.size]
        }

        fun resolveUsableAmmo(
            slots: Array<InventorySlot>,
            preferred: BowAmmoType,
            forCrossbow: Boolean,
        ): BowAmmoType? {
            if (forCrossbow) {
                return if (InventoryOps.countOf(slots, ItemId.STEEL_BOLT) > 0) STEEL_BOLT else null
            }
            if (!preferred.forCrossbow && InventoryOps.countOf(slots, preferred.itemId) > 0) {
                return preferred
            }
            return bowOptions().firstOrNull { InventoryOps.countOf(slots, it.itemId) > 0 }
        }
    }
}

/** Shared parabolic throw specification used by both live aim preview and actual launch. */
data class ThrowSpec(
    val itemId: Int,
    val speed: Float,
    val upBoost: Float,
    val gravity: Float,
    val damage: Float,
    val blastRadius: Float,
    val noiseDb: Float,
    val maxLife: Float = 4.0f,
    val accentHex: Long = 0xFFF59E0B,
)

/** Sampled parabolic arc rendered as cel-shaded beads while the player holds to aim a throwable. */
class ThrowPreviewArc(
    val points: FloatArray,
    val pointCount: Int,
    val landingX: Float,
    val landingY: Float,
    val landingZ: Float,
    val blastRadius: Float,
    val hitsEntity: Boolean,
    val sourceItemId: Int,
)

/** Physically lodged arrow, bolt, throwing knife, or javelin stuck in terrain or a corpse for pickup. */
class LodgedProjectile(
    val id: Int,
    val itemId: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val dirX: Float,
    val dirY: Float,
    val dirZ: Float,
    var ttl: Float = DEFAULT_TTL_SECONDS,
) {
    companion object {
        const val DEFAULT_TTL_SECONDS = 600f
    }
}

/** Pure Kotlin ballistics, parabolic throw preview, and lodged-projectile persistence helpers. */
object CddaBallisticsAndThrowing {
    private val THROW_SPECS: Map<Int, ThrowSpec> = listOf(
        ThrowSpec(ItemId.FRAG_GRENADE, speed = 13.0f, upBoost = 2.6f, gravity = 14.0f, damage = 16.0f, blastRadius = 3.8f, noiseDb = 96f, accentHex = 0xFFEF4444),
        ThrowSpec(ItemId.MOLOTOV_COCKTAIL, speed = 13.5f, upBoost = 2.5f, gravity = 13.5f, damage = 14.0f, blastRadius = 2.8f, noiseDb = 62f, accentHex = 0xFFFB923C),
        ThrowSpec(ItemId.SMOKE_GRENADE, speed = 13.0f, upBoost = 2.4f, gravity = 13.5f, damage = 0f, blastRadius = 3.5f, noiseDb = 22f, accentHex = 0xFFCBD5E1),
        ThrowSpec(ItemId.WINDUP_NOISEMAKER, speed = 12.0f, upBoost = 2.2f, gravity = 14.0f, damage = 0f, blastRadius = 2.2f, noiseDb = 72f, accentHex = 0xFFF59E0B),
        ThrowSpec(ItemId.THROWING_KNIFE, speed = 23.0f, upBoost = 1.6f, gravity = 10.5f, damage = 13.5f, blastRadius = 0.0f, noiseDb = 8f, accentHex = 0xFFCBD5E1),
        ThrowSpec(ItemId.STEEL_JAVELIN, speed = 21.0f, upBoost = 2.4f, gravity = 11.5f, damage = 19.5f, blastRadius = 0.0f, noiseDb = 11f, accentHex = 0xFF94A3B8),
    ).associateBy { it.itemId }

    fun specFor(itemId: Int): ThrowSpec? = THROW_SPECS[itemId]

    fun isThrowable(itemId: Int): Boolean = THROW_SPECS.containsKey(itemId)

    /** Integrates the exact Euler arc used by live projectiles to build a preview path. */
    fun sampleParabolicArc(
        spec: ThrowSpec,
        originX: Float,
        originY: Float,
        originZ: Float,
        dirX: Float,
        dirY: Float,
        dirZ: Float,
        isSolidBlock: (Int, Int, Int) -> Boolean,
        hitsTargetNear: (Float, Float, Float) -> Boolean = { _, _, _ -> false },
        maxSteps: Int = 28,
        stepDt: Float = 0.06f,
    ): ThrowPreviewArc {
        val len = sqrt(dirX * dirX + dirY * dirY + dirZ * dirZ).coerceAtLeast(0.001f)
        val ndx = dirX / len
        val ndy = dirY / len
        val ndz = dirZ / len
        var x = originX + ndx * 0.55f
        var y = originY + ndy * 0.55f - 0.06f
        var z = originZ + ndz * 0.55f
        var vx = ndx * spec.speed
        var vy = ndy * spec.speed + spec.upBoost
        val vz = ndz * spec.speed
        val pts = FloatArray((maxSteps + 1) * 3)
        var count = 0
        pts[0] = x; pts[1] = y; pts[2] = z
        count++
        var hitEntity = false
        for (i in 1..maxSteps) {
            vy -= spec.gravity * stepDt
            val nx = x + vx * stepDt
            val ny = y + vy * stepDt
            val nz = z + vz * stepDt
            val bx = floor(nx).toInt()
            val by = floor(ny).toInt()
            val bz = floor(nz).toInt()
            if (isSolidBlock(bx, by, bz)) {
                x = nx; y = ny; z = nz
                pts[count * 3] = x; pts[count * 3 + 1] = y; pts[count * 3 + 2] = z
                count++
                break
            }
            if (hitsTargetNear(nx, ny, nz)) {
                hitEntity = true
                x = nx; y = ny; z = nz
                pts[count * 3] = x; pts[count * 3 + 1] = y; pts[count * 3 + 2] = z
                count++
                break
            }
            x = nx; y = ny; z = nz
            pts[count * 3] = x; pts[count * 3 + 1] = y; pts[count * 3 + 2] = z
            count++
        }
        return ThrowPreviewArc(
            points = pts,
            pointCount = count,
            landingX = x,
            landingY = y,
            landingZ = z,
            blastRadius = spec.blastRadius,
            hitsEntity = hitEntity,
            sourceItemId = spec.itemId,
        )
    }

    fun recoverChanceFor(itemId: Int): Float = when (itemId) {
        ItemId.THROWING_KNIFE -> 0.92f
        ItemId.STEEL_JAVELIN -> 0.88f
        ItemId.STEEL_BOLT -> 0.82f
        ItemId.BROADHEAD_ARROW -> 0.78f
        ItemId.WOOD_ARROW -> 0.72f
        ItemId.FIRE_ARROW -> 0.40f
        else -> 0f
    }

    fun serializeLodged(items: List<LodgedProjectile>): String {
        if (items.isEmpty()) return ""
        return buildString {
            append("L1")
            for (lp in items.take(32)) {
                append('|')
                append(lp.itemId).append(',')
                append((lp.x * 100f).roundToInt()).append(',')
                append((lp.y * 100f).roundToInt()).append(',')
                append((lp.z * 100f).roundToInt()).append(',')
                append((lp.dirX * 100f).roundToInt()).append(',')
                append((lp.dirY * 100f).roundToInt()).append(',')
                append((lp.dirZ * 100f).roundToInt()).append(',')
                append(lp.ttl.roundToInt())
            }
        }
    }

    fun deserializeLodged(raw: String?, out: MutableList<LodgedProjectile>, nextId: () -> Int) {
        out.clear()
        if (raw.isNullOrBlank()) return
        val tokens = raw.split('|')
        if (tokens.isEmpty() || tokens[0] != "L1") return
        for (i in 1 until tokens.size) {
            val p = tokens[i].split(',')
            if (p.size < 8) continue
            val itemId = p[0].toIntOrNull() ?: continue
            val x = (p[1].toIntOrNull() ?: 0) / 100f
            val y = (p[2].toIntOrNull() ?: 0) / 100f
            val z = (p[3].toIntOrNull() ?: 0) / 100f
            val dx = (p[4].toIntOrNull() ?: 0) / 100f
            val dy = (p[5].toIntOrNull() ?: 0) / 100f
            val dz = (p[6].toIntOrNull() ?: 100) / 100f
            val ttl = (p[7].toFloatOrNull() ?: LodgedProjectile.DEFAULT_TTL_SECONDS).coerceAtLeast(5f)
            out.add(LodgedProjectile(nextId(), itemId, x, y, z, dx, dy, dz, ttl))
        }
    }
}
