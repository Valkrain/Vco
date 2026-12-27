package com.example.game.core

import kotlin.math.abs
import kotlin.math.roundToInt

enum class PowerNodeKind(
    val blockId: Byte,
    val label: String,
    val maxChargeKj: Float,
    val nominalWatts: Float, // positive = generates, negative = consumes
    val usesFuel: Boolean = false,
    val noiseRadius: Float = 0f,
) {
    SOLAR_PANEL(BlockId.SOLAR_PANEL, "Solar Panel Array", maxChargeKj = 0f, nominalWatts = 120f),
    BATTERY_BANK(BlockId.BATTERY_BANK, "Storage Battery Bank", maxChargeKj = 2_000f, nominalWatts = 0f),
    FUEL_GENERATOR(BlockId.FUEL_GENERATOR, "Fuel Generator", maxChargeKj = 0f, nominalWatts = 320f, usesFuel = true, noiseRadius = 18f),
    POWERED_WORKLIGHT(BlockId.POWERED_WORKLIGHT, "Powered Worklight", maxChargeKj = 0f, nominalWatts = -25f),
    POWERED_MINIFRIDGE(BlockId.POWERED_MINIFRIDGE, "Powered Minifridge", maxChargeKj = 0f, nominalWatts = -45f),
    CHARGING_STATION(BlockId.CHARGING_STATION, "Charging Station", maxChargeKj = 0f, nominalWatts = -35f),
    AUTODOC_RIG(BlockId.AUTODOC_RIG, "Autodoc Rig", maxChargeKj = 0f, nominalWatts = -85f),
    THIRD_RAIL_TAP(BlockId.THIRD_RAIL, "Third Rail Power Tap", maxChargeKj = 0f, nominalWatts = 400f);

    companion object {
        fun fromBlockId(blockId: Byte): PowerNodeKind? = entries.firstOrNull { it.blockId == blockId }
        fun fromName(name: String): PowerNodeKind? = entries.firstOrNull { it.name == name }
    }
}

data class PowerNodeState(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: PowerNodeKind,
    var chargeKj: Float = 0f,
    var fuelPercent: Float = 0f,
    var enabled: Boolean = true,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
}

data class PowerClusterSnapshot(
    val nodeCount: Int,
    val generationWatts: Float,
    val loadWatts: Float,
    val netWatts: Float,
    val storedKj: Float,
    val maxKj: Float,
    val isPowered: Boolean,
    val activeGeneratorCount: Int,
    val fridgeCount: Int,
    val autodocCount: Int,
    val chargerCount: Int,
    val worklightCount: Int,
) {
    val chargeRatio: Float get() = if (maxKj > 0f) (storedKj / maxKj).coerceIn(0f, 1f) else 0f
}

data class PowerGridTickReport(
    val activeGeneratorNoiseCoords: List<Pair<ContainerCoord, Float>>,
)

/**
 * Auto-clustered local Base Power Grid engine (radius = [LINK_RADIUS] blocks).
 * Handles solar daylight/weather output, battery storage buffers, fuel generators,
 * minifridge spoilage slowdown, worklights, charging stations, and Autodoc rigs.
 */
class CddaPowerGridManager {
    companion object {
        const val LINK_RADIUS = 10
        const val MINIFRIDGE_SPOILAGE_MULTIPLIER = 0.12f
        const val GENERATOR_FUEL_BURN_PER_SEC = 0.18f // ~9.2 min per full tank
        const val DEFAULT_BUFFER_KJ = 60f // tiny internal capacitor so solar runs appliances without a battery bank
        const val THIRD_RAIL_MIN_SKILL_LEVEL = 3
        const val THIRD_RAIL_FOOT_Y_TOLERANCE = 0.25f

        /** Block Y coordinate containing an entity's feet with a small float-rounding bias. */
        fun thirdRailTileY(entityY: Float): Int = kotlin.math.floor(entityY + 0.02f).toInt()

        /** True only when an entity is grounded directly on a Third Rail tile (never above, jumping, or adjacent). */
        fun isSteppingOnThirdRail(blockAtFeet: Byte, entityY: Float, onGround: Boolean): Boolean {
            if (!onGround || blockAtFeet != BlockId.THIRD_RAIL) return false
            val tileY = thirdRailTileY(entityY)
            return abs(entityY - tileY) <= THIRD_RAIL_FOOT_Y_TOLERANCE
        }

        /** True when the player has high Electronics/Devices skill or relevant electrical proficiency. */
        fun canTapThirdRail(skills: PlayerSkills): Boolean =
            skills.getLevel(SkillId.ELECTRONICS) >= THIRD_RAIL_MIN_SKILL_LEVEL ||
                skills.getLevel(SkillId.DEVICES) >= THIRD_RAIL_MIN_SKILL_LEVEL ||
                skills.isMastered(ProficiencyId.WIRING) ||
                skills.isMastered(ProficiencyId.ELECTRONICS_ASSEMBLY)

        fun thirdRailRequirementMessage(): String =
            "Need Electronics $THIRD_RAIL_MIN_SKILL_LEVEL, Devices $THIRD_RAIL_MIN_SKILL_LEVEL, or Wiring / Electronics Assembly proficiency to tap Third Rail"

        /** Daylight solar output factor [0..1] based on normalized world dayTime (0.25 dawn .. 0.5 noon .. 0.75 dusk). */
        fun solarDaylightFactor(dayTime: Float): Float {
            val t = ((dayTime % 1f) + 1f) % 1f
            if (t <= 0.22f || t >= 0.78f) return 0f
            val arc = kotlin.math.sin(((t - 0.22f) / 0.56f) * Math.PI).toFloat()
            return arc.coerceIn(0f, 1f)
        }
    }

    private val nodes = LinkedHashMap<ContainerCoord, PowerNodeState>()

    fun all(): Collection<PowerNodeState> = nodes.values

    fun placeNode(x: Int, y: Int, z: Int, kind: PowerNodeKind, initialFuel: Float = 0f): PowerNodeState {
        val node = PowerNodeState(
            x = x,
            y = y,
            z = z,
            kind = kind,
            chargeKj = if (kind == PowerNodeKind.BATTERY_BANK) 250f else 0f,
            fuelPercent = if (kind.usesFuel) initialFuel.coerceIn(0f, 100f) else 0f,
            enabled = true,
        )
        nodes[node.coord] = node
        return node
    }

    fun removeNode(x: Int, y: Int, z: Int): PowerNodeState? = nodes.remove(ContainerCoord(x, y, z))

    fun nodeAt(x: Int, y: Int, z: Int): PowerNodeState? = nodes[ContainerCoord(x, y, z)]

    /** Untapped Third Rails are always live; tapped rails respect their inspector ON/OFF switch. */
    fun isThirdRailLiveAt(x: Int, y: Int, z: Int): Boolean {
        val node = nodes[ContainerCoord(x, y, z)] ?: return true
        return node.kind != PowerNodeKind.THIRD_RAIL_TAP || node.enabled
    }

    fun toggleEnabled(x: Int, y: Int, z: Int): Boolean? {
        val n = nodes[ContainerCoord(x, y, z)] ?: return null
        n.enabled = !n.enabled
        return n.enabled
    }

    fun refuelGenerator(x: Int, y: Int, z: Int, addedPercent: Float): Boolean {
        val n = nodes[ContainerCoord(x, y, z)] ?: return false
        if (!n.kind.usesFuel || n.fuelPercent >= 99.9f) return false
        n.fuelPercent = (n.fuelPercent + addedPercent).coerceIn(0f, 100f)
        return true
    }

    private fun linkedClusterFrom(seed: PowerNodeState): List<PowerNodeState> {
        val visited = HashSet<ContainerCoord>()
        val queue = ArrayDeque<PowerNodeState>()
        queue.add(seed)
        visited.add(seed.coord)
        val out = mutableListOf<PowerNodeState>()
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            out.add(cur)
            for (other in nodes.values) {
                if (other.coord in visited) continue
                if (abs(other.x - cur.x) <= LINK_RADIUS &&
                    abs(other.y - cur.y) <= LINK_RADIUS &&
                    abs(other.z - cur.z) <= LINK_RADIUS
                ) {
                    visited.add(other.coord)
                    queue.add(other)
                }
            }
        }
        return out
    }

    private fun allClusters(): List<List<PowerNodeState>> {
        val seen = HashSet<ContainerCoord>()
        val clusters = mutableListOf<List<PowerNodeState>>()
        for (n in nodes.values) {
            if (n.coord in seen) continue
            val c = linkedClusterFrom(n)
            c.forEach { seen.add(it.coord) }
            clusters.add(c)
        }
        return clusters
    }

    private fun snapshotOfCluster(cluster: List<PowerNodeState>, dayTime: Float, weatherSolarMult: Float): PowerClusterSnapshot {
        val solarArc = solarDaylightFactor(dayTime) * weatherSolarMult.coerceIn(0.15f, 1f)
        var gen = 0f
        var load = 0f
        var stored = 0f
        var maxCap = 0f
        var activeGens = 0
        var fridges = 0
        var autodocs = 0
        var chargers = 0
        var worklights = 0

        for (n in cluster) {
            when (n.kind) {
                PowerNodeKind.SOLAR_PANEL -> if (n.enabled) gen += n.kind.nominalWatts * solarArc
                PowerNodeKind.BATTERY_BANK -> {
                    stored += n.chargeKj
                    maxCap += n.kind.maxChargeKj
                }
                PowerNodeKind.FUEL_GENERATOR -> if (n.enabled && n.fuelPercent > 0.01f) {
                    gen += n.kind.nominalWatts
                    activeGens++
                }
                PowerNodeKind.POWERED_WORKLIGHT -> { worklights++; if (n.enabled) load += -n.kind.nominalWatts }
                PowerNodeKind.POWERED_MINIFRIDGE -> { fridges++; if (n.enabled) load += -n.kind.nominalWatts }
                PowerNodeKind.CHARGING_STATION -> { chargers++; if (n.enabled) load += -n.kind.nominalWatts }
                PowerNodeKind.AUTODOC_RIG -> { autodocs++; if (n.enabled) load += -n.kind.nominalWatts }
                PowerNodeKind.THIRD_RAIL_TAP -> if (n.enabled) {
                    gen += n.kind.nominalWatts
                    activeGens++
                }
            }
        }
        val net = gen - load
        val isPowered = stored > 1f || (gen > 0.1f && gen >= load)
        return PowerClusterSnapshot(
            nodeCount = cluster.size,
            generationWatts = gen,
            loadWatts = load,
            netWatts = net,
            storedKj = stored,
            maxKj = maxCap,
            isPowered = isPowered,
            activeGeneratorCount = activeGens,
            fridgeCount = fridges,
            autodocCount = autodocs,
            chargerCount = chargers,
            worklightCount = worklights,
        )
    }

    fun clusterSnapshotFor(x: Int, y: Int, z: Int, dayTime: Float, weatherSolarMult: Float): PowerClusterSnapshot? {
        val node = nodes[ContainerCoord(x, y, z)] ?: return null
        return snapshotOfCluster(linkedClusterFrom(node), dayTime, weatherSolarMult)
    }

    fun isPoweredNodeNear(
        kind: PowerNodeKind,
        px: Float,
        py: Float,
        pz: Float,
        radius: Float,
        dayTime: Float,
        weatherSolarMult: Float,
    ): Boolean {
        val rSq = radius * radius
        for (n in nodes.values) {
            if (n.kind != kind || !n.enabled) continue
            val dx = (n.x + 0.5f) - px
            val dy = (n.y + 0.5f) - py
            val dz = (n.z + 0.5f) - pz
            if (dx * dx + dy * dy + dz * dz > rSq) continue
            val snap = snapshotOfCluster(linkedClusterFrom(n), dayTime, weatherSolarMult)
            if (snap.isPowered) return true
        }
        return false
    }

    fun isMinifridgePoweredNear(px: Float, py: Float, pz: Float, dayTime: Float, weatherSolarMult: Float, radius: Float = 8f): Boolean =
        isPoweredNodeNear(PowerNodeKind.POWERED_MINIFRIDGE, px, py, pz, radius, dayTime, weatherSolarMult)

    fun isAutodocPoweredNear(px: Float, py: Float, pz: Float, dayTime: Float, weatherSolarMult: Float, radius: Float = 6f): Boolean =
        isPoweredNodeNear(PowerNodeKind.AUTODOC_RIG, px, py, pz, radius, dayTime, weatherSolarMult)

    fun isChargerPoweredNear(px: Float, py: Float, pz: Float, dayTime: Float, weatherSolarMult: Float, radius: Float = 6f): Boolean =
        isPoweredNodeNear(PowerNodeKind.CHARGING_STATION, px, py, pz, radius, dayTime, weatherSolarMult)

    fun consumeClusterChargeNear(px: Float, py: Float, pz: Float, amountKj: Float, radius: Float = 6f): Float {
        if (amountKj <= 0f) return 0f
        val rSq = radius * radius
        val anchor = nodes.values.firstOrNull { n ->
            n.kind == PowerNodeKind.CHARGING_STATION && n.enabled && run {
                val dx = (n.x + 0.5f) - px
                val dy = (n.y + 0.5f) - py
                val dz = (n.z + 0.5f) - pz
                dx * dx + dy * dy + dz * dz <= rSq
            }
        } ?: return 0f
        var remaining = amountKj
        for (bat in linkedClusterFrom(anchor).filter { it.kind == PowerNodeKind.BATTERY_BANK }) {
            if (remaining <= 0.01f) break
            val take = minOf(remaining, bat.chargeKj)
            bat.chargeKj -= take
            remaining -= take
        }
        return amountKj - remaining
    }

    fun tick(dt: Float, dayTime: Float, weatherSolarMult: Float): PowerGridTickReport {
        if (dt <= 0f || nodes.isEmpty()) return PowerGridTickReport(emptyList())
        val noiseList = mutableListOf<Pair<ContainerCoord, Float>>()
        for (cluster in allClusters()) {
            // Burn generator fuel first
            for (n in cluster) {
                if (n.kind == PowerNodeKind.FUEL_GENERATOR && n.enabled && n.fuelPercent > 0.01f) {
                    n.fuelPercent = (n.fuelPercent - GENERATOR_FUEL_BURN_PER_SEC * dt).coerceAtLeast(0f)
                    if (n.fuelPercent > 0f) {
                        noiseList.add(n.coord to n.kind.noiseRadius)
                    }
                }
            }
            val snap = snapshotOfCluster(cluster, dayTime, weatherSolarMult)
            // 1 W = 1 J/s = 0.001 kJ/s; accelerated 8x so players visibly see charge rise & drain
            val deltaKj = (snap.netWatts / 1000f) * dt * 8f
            val batteries = cluster.filter { it.kind == PowerNodeKind.BATTERY_BANK }
            if (batteries.isNotEmpty()) {
                var rem = deltaKj
                if (rem > 0f) {
                    for (b in batteries) {
                        if (rem <= 0f) break
                        val room = (b.kind.maxChargeKj - b.chargeKj).coerceAtLeast(0f)
                        val add = minOf(rem, room)
                        b.chargeKj += add
                        rem -= add
                    }
                } else if (rem < 0f) {
                    var need = -rem
                    for (b in batteries) {
                        if (need <= 0f) break
                        val take = minOf(need, b.chargeKj)
                        b.chargeKj -= take
                        need -= take
                    }
                }
            }
        }
        return PowerGridTickReport(noiseList)
    }

    fun clear() = nodes.clear()

    /** Serializes into a compact `;`-safe string for `;GRID=` sections. */
    fun serialize(): String =
        nodes.values.joinToString(",") { n ->
            "${n.x}:${n.y}:${n.z}:${n.kind.name}:${(n.chargeKj * 10f).roundToInt()}:${(n.fuelPercent * 10f).roundToInt()}:${if (n.enabled) 1 else 0}"
        }

    fun deserialize(encoded: String?) {
        nodes.clear()
        if (encoded.isNullOrBlank()) return
        for (entry in encoded.split(',')) {
            val t = entry.split(':')
            if (t.size < 7) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val kind = PowerNodeKind.fromName(t[3]) ?: continue
            val charge = (t[4].toIntOrNull() ?: 0) / 10f
            val fuel = (t[5].toIntOrNull() ?: 0) / 10f
            val enabled = t[6] == "1"
            nodes[ContainerCoord(x, y, z)] = PowerNodeState(
                x = x,
                y = y,
                z = z,
                kind = kind,
                chargeKj = charge.coerceIn(0f, kind.maxChargeKj),
                fuelPercent = fuel.coerceIn(0f, 100f),
                enabled = enabled,
            )
        }
    }
}
