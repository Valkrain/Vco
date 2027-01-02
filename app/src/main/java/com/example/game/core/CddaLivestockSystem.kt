package com.example.game.core

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Tier 3 Wave 2A: Cataclysm livestock husbandry & rideable horse mount system.
 * Covers Chickens (eggs), Goats (milk), Cattle (milk), and Horses (tame, saddle, saddlebags, ride).
 */
enum class LivestockSpecies(
    val label: String,
    val maxHealth: Float,
    val maxTrust: Int,
    val feedPerTame: Int,
    val productItemId: Int,
    val productLabel: String,
    val productCooldownSec: Float,
    val requiresBottleForProduct: Boolean,
    val breedCooldownSec: Float,
    val canRide: Boolean,
    val rideSpeedMultiplier: Float,
    val primaryColorHex: Long,
    val accentColorHex: Long,
) {
    CHICKEN(
        label = "Chicken",
        maxHealth = 12f,
        maxTrust = 100,
        feedPerTame = 2,
        productItemId = ItemId.CHICKEN_EGG,
        productLabel = "Collect Egg",
        productCooldownSec = 180f,
        requiresBottleForProduct = false,
        breedCooldownSec = 240f,
        canRide = false,
        rideSpeedMultiplier = 1f,
        primaryColorHex = 0xFFF5F5F4,
        accentColorHex = 0xFFDC2626,
    ),
    GOAT(
        label = "Goat",
        maxHealth = 36f,
        maxTrust = 100,
        feedPerTame = 3,
        productItemId = ItemId.MILK_BOTTLE,
        productLabel = "Milk Goat",
        productCooldownSec = 260f,
        requiresBottleForProduct = true,
        breedCooldownSec = 360f,
        canRide = false,
        rideSpeedMultiplier = 1f,
        primaryColorHex = 0xFFD6D3D1,
        accentColorHex = 0xFF57534E,
    ),
    CATTLE(
        label = "Cattle",
        maxHealth = 90f,
        maxTrust = 100,
        feedPerTame = 4,
        productItemId = ItemId.MILK_BOTTLE,
        productLabel = "Milk Cow",
        productCooldownSec = 220f,
        requiresBottleForProduct = true,
        breedCooldownSec = 420f,
        canRide = false,
        rideSpeedMultiplier = 1f,
        primaryColorHex = 0xFF78350F,
        accentColorHex = 0xFFFAF5FF,
    ),
    HORSE(
        label = "Horse",
        maxHealth = 110f,
        maxTrust = 100,
        feedPerTame = 4,
        productItemId = 0,
        productLabel = "",
        productCooldownSec = 0f,
        requiresBottleForProduct = false,
        breedCooldownSec = 480f,
        canRide = true,
        rideSpeedMultiplier = 1.62f,
        primaryColorHex = 0xFF92400E,
        accentColorHex = 0xFF451A03,
    );

    companion object {
        fun fromName(name: String): LivestockSpecies? = entries.firstOrNull { it.name == name }
    }
}

data class SaddlebagItem(
    val itemId: Int = 0,
    val count: Int = 0,
    val durability: Int = 100,
) {
    val isEmpty: Boolean get() = itemId <= 0 || count <= 0
}

data class LivestockEntity(
    val id: Int,
    val species: LivestockSpecies,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    var health: Float = species.maxHealth,
    var trust: Int = 0,
    var tamed: Boolean = false,
    var hunger: Float = 80f,
    var productReadySec: Float = species.productCooldownSec * 0.45f,
    var breedCooldownSec: Float = 0f,
    var tetherX: Int? = null,
    var tetherY: Int? = null,
    var tetherZ: Int? = null,
    var hasSaddle: Boolean = false,
    var hasSaddlebags: Boolean = false,
    val saddlebags: MutableList<SaddlebagItem> = MutableList(SADDLEBAG_SLOTS) { SaddlebagItem() },
    var stamina: Float = MAX_HORSE_STAMINA,
    var wanderTimer: Float = 2f,
    var targetDx: Float = 0f,
    var targetDz: Float = 0f,
    var walkPhase: Float = 0f,
) {
    val isTethered: Boolean get() = tetherX != null && tetherY != null && tetherZ != null
    val hasProductReady: Boolean get() = species.productItemId > 0 && tamed && productReadySec <= 0f
    val canBreed: Boolean get() = tamed && hunger >= 50f && breedCooldownSec <= 0f
    val canMount: Boolean get() = species.canRide && tamed && hasSaddle

    fun saddlebagSummary(): List<SaddlebagItem> = saddlebags.map { it.copy() }

    companion object {
        const val SADDLEBAG_SLOTS = 6
        const val MAX_HORSE_STAMINA = 120f
    }
}

data class LivestockHudState(
    val id: Int,
    val species: LivestockSpecies,
    val tamed: Boolean,
    val trust: Int,
    val hungerPercent: Int,
    val healthPercent: Int,
    val isTethered: Boolean,
    val hasProductReady: Boolean,
    val productCooldownSec: Int,
    val canBreed: Boolean,
    val hasSaddle: Boolean,
    val hasSaddlebags: Boolean,
    val canMount: Boolean,
    val isMounted: Boolean,
    val staminaPercent: Int,
    val saddlebags: List<SaddlebagItem> = emptyList(),
)

data class MountedHorseHudState(
    val id: Int,
    val label: String,
    val staminaPercent: Int,
    val hasSaddlebags: Boolean,
)

/**
 * Bounded manager for Cataclysm Wave 2A farm/ranch livestock & rideable horse mounts.
 * Persists cleanly via `;LIVE=` meta tags in WorldSaveDatabase.
 */
class CddaLivestockManager {
    val entities: MutableList<LivestockEntity> = ArrayList()
    var nextId: Int = 1
        private set
    var mountedId: Int = 0
        private set

    fun clear() {
        entities.clear()
        nextId = 1
        mountedId = 0
    }

    fun getById(id: Int): LivestockEntity? = entities.firstOrNull { it.id == id }

    fun mountedEntity(): LivestockEntity? = if (mountedId > 0) getById(mountedId) else null

    fun spawn(
        species: LivestockSpecies,
        x: Float,
        y: Float,
        z: Float,
        tamed: Boolean = false,
        hasSaddle: Boolean = false,
        hasSaddlebags: Boolean = false,
        productReadyNow: Boolean = false,
    ): LivestockEntity? {
        if (entities.size >= MAX_LIVESTOCK) return null
        val entity = LivestockEntity(
            id = nextId++,
            species = species,
            x = x,
            y = y,
            z = z,
            tamed = tamed,
            trust = if (tamed) species.maxTrust else 0,
            hasSaddle = hasSaddle && species.canRide,
            hasSaddlebags = hasSaddlebags && species.canRide,
            productReadySec = if (productReadyNow) 0f else species.productCooldownSec * 0.45f,
        )
        entities.add(entity)
        return entity
    }

    fun nearestTo(x: Float, y: Float, z: Float, maxDist: Float = 4.2f): LivestockEntity? {
        var best: LivestockEntity? = null
        var bestD2 = maxDist * maxDist
        for (e in entities) {
            val dx = e.x - x
            val dy = (e.y - y) * 0.6f
            val dz = e.z - z
            val d2 = dx * dx + dy * dy + dz * dz
            if (d2 <= bestD2) {
                bestD2 = d2
                best = e
            }
        }
        return best
    }

    /** Feeds an animal, restoring hunger and building trust until tamed. */
    fun feed(id: Int): Pair<Boolean, String> {
        val e = getById(id) ?: return false to "Animal not found."
        val trustStep = (e.species.maxTrust / e.species.feedPerTame.coerceAtLeast(1)) + 4
        val wasTamed = e.tamed
        e.hunger = (e.hunger + 38f).coerceAtMost(100f)
        e.health = (e.health + e.species.maxHealth * 0.15f).coerceAtMost(e.species.maxHealth)
        e.trust = (e.trust + trustStep).coerceAtMost(e.species.maxTrust)
        if (!e.tamed && e.trust >= e.species.maxTrust) {
            e.tamed = true
        }
        val msg = when {
            !wasTamed && e.tamed -> "Tamed ${e.species.label}!"
            e.tamed -> "Fed ${e.species.label} (${e.hunger.toInt()}% full)."
            else -> "Fed ${e.species.label} (Trust ${e.trust}%)."
        }
        return true to msg
    }

    /** Toggles a tether anchor at the given block coordinates (penning the animal within radius). */
    fun toggleTether(id: Int, anchorX: Int, anchorY: Int, anchorZ: Int): Pair<Boolean, String> {
        val e = getById(id) ?: return false to "Animal not found."
        if (e.isTethered) {
            e.tetherX = null
            e.tetherY = null
            e.tetherZ = null
            return true to "${e.species.label} untethered."
        }
        if (!e.tamed) return false to "Tame the ${e.species.label} before tethering."
        e.tetherX = anchorX
        e.tetherY = anchorY
        e.tetherZ = anchorZ
        return true to "${e.species.label} tethered to pen."
    }

    /** Collects an egg or milk product if ready. Returns the item ID produced or 0. */
    fun collectProduct(id: Int): Int {
        val e = getById(id) ?: return 0
        if (!e.hasProductReady || e.species.productItemId <= 0) return 0
        e.productReadySec = e.species.productCooldownSec
        return e.species.productItemId
    }

    /** Breeds two tamed, well-fed adults of the same species within range. */
    fun breedWithNearbyMate(id: Int): LivestockEntity? {
        val a = getById(id) ?: return null
        if (!a.canBreed || entities.size >= MAX_LIVESTOCK) return null
        val mate = entities.firstOrNull { b ->
            b.id != a.id && b.species == a.species && b.canBreed &&
                distanceSq(a.x, a.z, b.x, b.z) <= BREED_RADIUS * BREED_RADIUS
        } ?: return null
        a.breedCooldownSec = a.species.breedCooldownSec
        mate.breedCooldownSec = mate.species.breedCooldownSec
        a.hunger = (a.hunger - 22f).coerceAtLeast(0f)
        mate.hunger = (mate.hunger - 22f).coerceAtLeast(0f)
        return spawn(
            species = a.species,
            x = (a.x + mate.x) * 0.5f + 0.35f,
            y = a.y,
            z = (a.z + mate.z) * 0.5f + 0.35f,
            tamed = true,
            productReadyNow = false,
        )
    }

    fun equipSaddle(id: Int): Boolean {
        val e = getById(id) ?: return false
        if (!e.species.canRide || !e.tamed || e.hasSaddle) return false
        e.hasSaddle = true
        return true
    }

    fun equipSaddlebags(id: Int): Boolean {
        val e = getById(id) ?: return false
        if (!e.species.canRide || !e.tamed || e.hasSaddlebags) return false
        e.hasSaddlebags = true
        return true
    }

    fun addToSaddlebag(id: Int, itemId: Int, count: Int, durability: Int = 100): Int {
        val e = getById(id) ?: return 0
        if (!e.hasSaddlebags || itemId <= 0 || count <= 0) return 0
        var remaining = count
        // Stack onto matching slots first (for stackable non-durability items)
        for (i in e.saddlebags.indices) {
            if (remaining <= 0) break
            val s = e.saddlebags[i]
            val def = ItemRegistry.get(itemId)
            val maxStack = def?.maxStack ?: 16
            if (!s.isEmpty && s.itemId == itemId && maxStack > 1 && s.count < maxStack) {
                val add = minOf(remaining, maxStack - s.count)
                e.saddlebags[i] = s.copy(count = s.count + add)
                remaining -= add
            }
        }
        // Fill empty slots
        for (i in e.saddlebags.indices) {
            if (remaining <= 0) break
            val s = e.saddlebags[i]
            if (s.isEmpty) {
                val maxStack = ItemRegistry.get(itemId)?.maxStack ?: 16
                val add = minOf(remaining, maxStack)
                e.saddlebags[i] = SaddlebagItem(itemId, add, durability)
                remaining -= add
            }
        }
        return count - remaining
    }

    fun takeFromSaddlebag(id: Int, bagIndex: Int): SaddlebagItem? {
        val e = getById(id) ?: return null
        if (!e.hasSaddlebags || bagIndex !in e.saddlebags.indices) return null
        val cur = e.saddlebags[bagIndex]
        if (cur.isEmpty) return null
        e.saddlebags[bagIndex] = SaddlebagItem()
        return cur
    }

    fun mount(id: Int): Boolean {
        val e = getById(id) ?: return false
        if (!e.canMount) return false
        mountedId = id
        return true
    }

    fun dismount(): LivestockEntity? {
        if (mountedId <= 0) return null
        val prev = getById(mountedId)
        mountedId = 0
        return prev
    }

    fun rideSpeedMultiplier(): Float {
        val m = mountedEntity() ?: return 1f
        if (m.stamina <= 2f) return 1.08f
        return m.species.rideSpeedMultiplier
    }

    /** Advances timers, hunger, horse stamina, and gentle grazing/tether-bounded wandering. */
    fun tick(
        dt: Float,
        rng: Random,
        isSolidBlock: (Int, Int, Int) -> Boolean,
        playerMoving: Boolean = false,
        playerSprinting: Boolean = false,
    ) {
        if (dt <= 0f) return
        val iter = entities.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (e.health <= 0f) {
                if (mountedId == e.id) mountedId = 0
                iter.remove()
                continue
            }
            if (e.productReadySec > 0f && e.hunger > 15f) {
                e.productReadySec = (e.productReadySec - dt).coerceAtLeast(0f)
            }
            if (e.breedCooldownSec > 0f) {
                e.breedCooldownSec = (e.breedCooldownSec - dt).coerceAtLeast(0f)
            }
            e.hunger = (e.hunger - dt * HUNGER_DRAIN_PER_SEC).coerceAtLeast(0f)
            if (e.id == mountedId) {
                if (playerMoving) {
                    val drain = if (playerSprinting) 4.2f else 1.2f
                    e.stamina = (e.stamina - drain * dt).coerceAtLeast(0f)
                    e.walkPhase += dt * if (playerSprinting) 11f else 7f
                } else {
                    e.stamina = (e.stamina + 6.5f * dt).coerceAtMost(LivestockEntity.MAX_HORSE_STAMINA)
                }
                continue
            } else {
                e.stamina = (e.stamina + 4.5f * dt).coerceAtMost(LivestockEntity.MAX_HORSE_STAMINA)
            }

            // Simple tethered/free wander
            e.wanderTimer -= dt
            if (e.wanderTimer <= 0f) {
                e.wanderTimer = 2.0f + rng.nextFloat() * 3.0f
                val tx = e.tetherX
                val tz = e.tetherZ
                if (tx != null && tz != null && distanceSq(e.x, e.z, tx + 0.5f, tz + 0.5f) > TETHER_RADIUS * TETHER_RADIUS) {
                    val dx = (tx + 0.5f) - e.x
                    val dz = (tz + 0.5f) - e.z
                    val len = sqrt(dx * dx + dz * dz).coerceAtLeast(0.01f)
                    e.targetDx = dx / len
                    e.targetDz = dz / len
                } else if (rng.nextFloat() < 0.45f) {
                    e.targetDx = 0f
                    e.targetDz = 0f
                } else {
                    val angle = rng.nextFloat() * 6.2831855f
                    e.targetDx = cos(angle)
                    e.targetDz = sin(angle)
                }
            }
            if (e.targetDx != 0f || e.targetDz != 0f) {
                val speed = 0.72f
                val nx = e.x + e.targetDx * speed * dt
                val nz = e.z + e.targetDz * speed * dt
                val tx = e.tetherX
                val tz = e.tetherZ
                val outsideTether = tx != null && tz != null &&
                    distanceSq(nx, nz, tx + 0.5f, tz + 0.5f) > (TETHER_RADIUS + 0.6f) * (TETHER_RADIUS + 0.6f) &&
                    distanceSq(nx, nz, tx + 0.5f, tz + 0.5f) > distanceSq(e.x, e.z, tx + 0.5f, tz + 0.5f)
                val bx = floor(nx).toInt()
                val by = floor(e.y + 0.2f).toInt()
                val bz = floor(nz).toInt()
                if (!outsideTether && !isSolidBlock(bx, by, bz) && isSolidBlock(bx, by - 1, bz)) {
                    e.x = nx
                    e.z = nz
                    e.yaw = Math.toDegrees(atan2(-e.targetDx.toDouble(), e.targetDz.toDouble())).toFloat()
                    e.walkPhase += dt * 4.2f
                } else {
                    e.targetDx = 0f
                    e.targetDz = 0f
                }
            }
        }
    }

    fun toHudState(e: LivestockEntity): LivestockHudState = LivestockHudState(
        id = e.id,
        species = e.species,
        tamed = e.tamed,
        trust = e.trust,
        hungerPercent = e.hunger.toInt().coerceIn(0, 100),
        healthPercent = ((e.health / e.species.maxHealth) * 100f).toInt().coerceIn(0, 100),
        isTethered = e.isTethered,
        hasProductReady = e.hasProductReady,
        productCooldownSec = e.productReadySec.toInt().coerceAtLeast(0),
        canBreed = e.canBreed && entities.any { m ->
            m.id != e.id && m.species == e.species && m.canBreed &&
                distanceSq(e.x, e.z, m.x, m.z) <= BREED_RADIUS * BREED_RADIUS
        },
        hasSaddle = e.hasSaddle,
        hasSaddlebags = e.hasSaddlebags,
        canMount = e.canMount,
        isMounted = mountedId == e.id,
        staminaPercent = ((e.stamina / LivestockEntity.MAX_HORSE_STAMINA) * 100f).toInt().coerceIn(0, 100),
        saddlebags = if (e.hasSaddlebags) e.saddlebagSummary() else emptyList(),
    )

    fun toMountedHudState(): MountedHorseHudState? {
        val m = mountedEntity() ?: return null
        return MountedHorseHudState(
            id = m.id,
            label = m.species.label,
            staminaPercent = ((m.stamina / LivestockEntity.MAX_HORSE_STAMINA) * 100f).toInt().coerceIn(0, 100),
            hasSaddlebags = m.hasSaddlebags,
        )
    }

    /** Serializes livestock & saddlebags into a `;`-safe string for `;LIVE=`. */
    fun serialize(): String {
        if (entities.isEmpty()) return ""
        val header = "$nextId~$mountedId"
        val rows = entities.joinToString("|") { e ->
            val bag = e.saddlebags.joinToString(".") { "${it.itemId}:${it.count}:${it.durability}" }
            val tx = e.tetherX?.toString() ?: ""
            val ty = e.tetherY?.toString() ?: ""
            val tz = e.tetherZ?.toString() ?: ""
            listOf(
                e.id,
                e.species.name,
                fmt(e.x),
                fmt(e.y),
                fmt(e.z),
                fmt(e.yaw),
                fmt(e.health),
                e.trust,
                if (e.tamed) 1 else 0,
                fmt(e.hunger),
                fmt(e.productReadySec),
                fmt(e.breedCooldownSec),
                tx,
                ty,
                tz,
                if (e.hasSaddle) 1 else 0,
                if (e.hasSaddlebags) 1 else 0,
                fmt(e.stamina),
                bag,
            ).joinToString(",")
        }
        return "$header~$rows"
    }

    fun deserialize(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        val top = raw.split("~", limit = 3)
        if (top.size < 3) return
        nextId = top[0].toIntOrNull()?.coerceAtLeast(1) ?: 1
        mountedId = top[1].toIntOrNull() ?: 0
        for (row in top[2].split("|")) {
            if (row.isBlank()) continue
            val p = row.split(",")
            if (p.size < 19) continue
            val id = p[0].toIntOrNull() ?: continue
            val species = LivestockSpecies.fromName(p[1]) ?: continue
            val entity = LivestockEntity(
                id = id,
                species = species,
                x = p[2].toFloatOrNull() ?: continue,
                y = p[3].toFloatOrNull() ?: continue,
                z = p[4].toFloatOrNull() ?: continue,
                yaw = p[5].toFloatOrNull() ?: 0f,
                health = p[6].toFloatOrNull() ?: species.maxHealth,
                trust = p[7].toIntOrNull() ?: 0,
                tamed = p[8] == "1",
                hunger = p[9].toFloatOrNull() ?: 80f,
                productReadySec = p[10].toFloatOrNull() ?: 0f,
                breedCooldownSec = p[11].toFloatOrNull() ?: 0f,
                tetherX = p[12].toIntOrNull(),
                tetherY = p[13].toIntOrNull(),
                tetherZ = p[14].toIntOrNull(),
                hasSaddle = p[15] == "1",
                hasSaddlebags = p[16] == "1",
                stamina = p[17].toFloatOrNull() ?: LivestockEntity.MAX_HORSE_STAMINA,
            )
            val bagParts = p[18].split(".")
            for (i in 0 until minOf(LivestockEntity.SADDLEBAG_SLOTS, bagParts.size)) {
                val itemParts = bagParts[i].split(":")
                if (itemParts.size >= 3) {
                    entity.saddlebags[i] = SaddlebagItem(
                        itemId = itemParts[0].toIntOrNull() ?: 0,
                        count = itemParts[1].toIntOrNull() ?: 0,
                        durability = itemParts[2].toIntOrNull() ?: 100,
                    )
                }
            }
            entities.add(entity)
            if (id >= nextId) nextId = id + 1
        }
        if (mountedId > 0 && getById(mountedId)?.canMount != true) mountedId = 0
    }

    private fun fmt(v: Float): String = ((v * 100f).toInt() / 100f).toString()

    private fun distanceSq(ax: Float, az: Float, bx: Float, bz: Float): Float {
        val dx = ax - bx
        val dz = az - bz
        return dx * dx + dz * dz
    }

    companion object {
        const val MAX_LIVESTOCK = 18
        const val TETHER_RADIUS = 4.5f
        const val BREED_RADIUS = 6.5f
        private const val HUNGER_DRAIN_PER_SEC = 0.018f
    }
}
