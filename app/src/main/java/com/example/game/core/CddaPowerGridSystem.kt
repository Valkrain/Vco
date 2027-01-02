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
    val isController: Boolean = false,
) {
    SOLAR_PANEL(BlockId.SOLAR_PANEL, "Solar Panel Array", maxChargeKj = 0f, nominalWatts = 120f),
    BATTERY_BANK(BlockId.BATTERY_BANK, "Storage Battery Bank", maxChargeKj = 2_000f, nominalWatts = 0f),
    FUEL_GENERATOR(BlockId.FUEL_GENERATOR, "Fuel Generator", maxChargeKj = 0f, nominalWatts = 320f, usesFuel = true, noiseRadius = 18f),
    POWERED_WORKLIGHT(BlockId.POWERED_WORKLIGHT, "Powered Worklight", maxChargeKj = 0f, nominalWatts = -25f),
    POWERED_MINIFRIDGE(BlockId.POWERED_MINIFRIDGE, "Powered Minifridge", maxChargeKj = 0f, nominalWatts = -45f),
    CHARGING_STATION(BlockId.CHARGING_STATION, "Charging Station", maxChargeKj = 0f, nominalWatts = -35f),
    AUTODOC_RIG(BlockId.AUTODOC_RIG, "Autodoc Rig", maxChargeKj = 0f, nominalWatts = -85f),
    THIRD_RAIL_TAP(BlockId.THIRD_RAIL, "Third Rail Power Tap", maxChargeKj = 0f, nominalWatts = 400f),
    MASTER_SWITCH(BlockId.MASTER_SWITCH, "Master Grid Switch", maxChargeKj = 0f, nominalWatts = 0f, isController = true),
    DARKNESS_SENSOR(BlockId.DARKNESS_SENSOR, "Darkness Sensor", maxChargeKj = 0f, nominalWatts = 0f, isController = true),
    MOTION_SENSOR(BlockId.MOTION_SENSOR, "Motion Sensor", maxChargeKj = 0f, nominalWatts = 0f, isController = true),
    TIMER_RELAY(BlockId.TIMER_RELAY, "Timer Relay", maxChargeKj = 0f, nominalWatts = 0f, isController = true),
    // Tier 3 Wave 1 appliances & electric fence (reuses existing block slots via coordinate-keyed node records)
    ELECTRIC_OVEN(BlockId.POWERED_MINIFRIDGE, "Electric Oven", maxChargeKj = 0f, nominalWatts = -120f),
    DEHYDRATOR(BlockId.POWERED_MINIFRIDGE, "Food Dehydrator", maxChargeKj = 0f, nominalWatts = -65f),
    WATER_HEATER(BlockId.CHARGING_STATION, "Water Heater", maxChargeKj = 0f, nominalWatts = -110f),
    WELDING_RIG(BlockId.AUTODOC_RIG, "Welding Rig", maxChargeKj = 0f, nominalWatts = -180f),
    ELECTRIC_FENCE(BlockId.CHAINLINK_FENCE, "Electric Fence", maxChargeKj = 0f, nominalWatts = -40f);

    companion object {
        fun fromBlockId(blockId: Byte): PowerNodeKind? = entries.firstOrNull {
            it.blockId == blockId &&
                it != ELECTRIC_OVEN && it != DEHYDRATOR && it != WATER_HEATER && it != WELDING_RIG && it != ELECTRIC_FENCE
        }
        fun fromName(name: String): PowerNodeKind? = entries.firstOrNull { it.name == name }
        fun fromPlaceItemId(itemId: Int): PowerNodeKind? = when (itemId) {
            ItemId.ITEM_ELECTRIC_OVEN -> ELECTRIC_OVEN
            ItemId.ITEM_DEHYDRATOR -> DEHYDRATOR
            ItemId.ITEM_WATER_HEATER -> WATER_HEATER
            ItemId.ITEM_WELDING_RIG -> WELDING_RIG
            ItemId.ITEM_ELECTRIC_FENCE -> ELECTRIC_FENCE
            else -> null
        }
    }
}

/** Explicit physical extension-cable edge bridging two power nodes across any distance up to [CddaPowerGridManager.MAX_CABLE_LENGTH]. */
data class PowerCableLink(
    val a: ContainerCoord,
    val b: ContainerCoord,
) {
    fun normalized(): PowerCableLink =
        if (compareCoords(a, b) <= 0) this else PowerCableLink(b, a)

    fun connects(c: ContainerCoord): Boolean = a == c || b == c
    fun other(c: ContainerCoord): ContainerCoord? = when (c) {
        a -> b
        b -> a
        else -> null
    }

    companion object {
        private fun compareCoords(p: ContainerCoord, q: ContainerCoord): Int {
            if (p.x != q.x) return p.x - q.x
            if (p.y != q.y) return p.y - q.y
            return p.z - q.z
        }
    }
}

/** Sensor / timer schedule modes encoded inside `PowerNodeState.sensorMode`. */
object PowerControlModes {
    // DARKNESS_SENSOR modes
    const val DARK_DUSK = 0      // active when daylight < 0.35
    const val DARK_NIGHT = 1     // active when daylight < 0.12
    const val DARK_ALWAYS = 2    // override active

    // TIMER_RELAY modes
    const val TIMER_NIGHT = 0    // active during dusk..dawn
    const val TIMER_DAY = 1      // active during dawn..dusk
    const val TIMER_PULSE = 2    // alternates ON/OFF every sensorParam seconds
    const val TIMER_ALWAYS = 3   // override active

    // MOTION_SENSOR default hold window (seconds)
    val MOTION_HOLD_OPTIONS = listOf(15, 30, 60)
    val TIMER_PULSE_OPTIONS = listOf(10, 30, 60)

    fun labelFor(kind: PowerNodeKind, mode: Int, param: Int): String = when (kind) {
        PowerNodeKind.DARKNESS_SENSOR -> when (mode) {
            DARK_NIGHT -> "Night Only"
            DARK_ALWAYS -> "Always On"
            else -> "Dusk-to-Dawn"
        }
        PowerNodeKind.MOTION_SENSOR -> "Hold ${param}s"
        PowerNodeKind.TIMER_RELAY -> when (mode) {
            TIMER_DAY -> "Day Window"
            TIMER_PULSE -> "Pulse ${param}s"
            TIMER_ALWAYS -> "Always On"
            else -> "Night Window"
        }
        PowerNodeKind.MASTER_SWITCH -> "Cluster Master"
        else -> ""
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
    var sensorMode: Int = 0,
    var sensorParam: Int = 30,
    var sensorTriggered: Boolean = false,
    var motionHoldTimer: Float = 0f,
    var pulseAccum: Float = 0f,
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
    val masterOff: Boolean = false,
    val automationControlled: Boolean = false,
    val automationActive: Boolean = true,
    val ovenCount: Int = 0,
    val dehydratorCount: Int = 0,
    val waterHeaterCount: Int = 0,
    val weldingRigCount: Int = 0,
    val electricFenceCount: Int = 0,
    val cableLinkCount: Int = 0,
    val isOverloaded: Boolean = false,
    val estimatedRuntimeSeconds: Int = -1, // -1 = indefinite / charging
) {
    val chargeRatio: Float get() = if (maxKj > 0f) (storedKj / maxKj).coerceIn(0f, 1f) else 0f
}

data class PowerGridTickReport(
    val activeGeneratorNoiseCoords: List<Pair<ContainerCoord, Float>>,
)

/**
 * Auto-clustered local Base Power Grid engine (radius = [LINK_RADIUS] blocks).
 * Links remain strictly invisible in the viewport. Supports solar daylight/weather output,
 * battery storage buffers, fuel generators, tapped Third Rails, minifridge spoilage slowdown,
 * worklights, charging stations, Autodoc rigs, and smart control nodes (Master Switch,
 * Darkness Sensor, Motion Sensor, Timer Relay).
 */
class CddaPowerGridManager {
    companion object {
        const val LINK_RADIUS = 10
        const val MAX_CABLE_LENGTH = 28
        const val MAX_CABLE_LINKS = 48
        const val MOTION_SENSOR_RADIUS = 8f
        const val MINIFRIDGE_SPOILAGE_MULTIPLIER = 0.12f
        const val GENERATOR_FUEL_BURN_PER_SEC = 0.18f
        const val DEFAULT_BUFFER_KJ = 60f
        const val THIRD_RAIL_MIN_SKILL_LEVEL = 3
        const val THIRD_RAIL_FOOT_Y_TOLERANCE = 0.25f
        const val ELECTRIC_FENCE_ZAP_KJ = 8f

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
    private val cableLinks = LinkedHashSet<PowerCableLink>()

    fun all(): Collection<PowerNodeState> = nodes.values
    fun allCableLinks(): Collection<PowerCableLink> = cableLinks

    fun linkCable(a: ContainerCoord, b: ContainerCoord): Boolean {
        if (a == b) return false
        if (a !in nodes || b !in nodes) return false
        val dx = abs(a.x - b.x)
        val dy = abs(a.y - b.y)
        val dz = abs(a.z - b.z)
        if (dx > MAX_CABLE_LENGTH || dy > MAX_CABLE_LENGTH || dz > MAX_CABLE_LENGTH) return false
        if (cableLinks.size >= MAX_CABLE_LINKS) return false
        return cableLinks.add(PowerCableLink(a, b).normalized())
    }

    fun unlinkCablesAt(coord: ContainerCoord): Int {
        val before = cableLinks.size
        cableLinks.removeAll { it.connects(coord) }
        return before - cableLinks.size
    }

    fun cableLinksFor(coord: ContainerCoord): List<PowerCableLink> =
        cableLinks.filter { it.connects(coord) }

    fun placeNode(x: Int, y: Int, z: Int, kind: PowerNodeKind, initialFuel: Float = 0f): PowerNodeState {
        val node = PowerNodeState(
            x = x,
            y = y,
            z = z,
            kind = kind,
            chargeKj = if (kind == PowerNodeKind.BATTERY_BANK) 250f else 0f,
            fuelPercent = if (kind.usesFuel) initialFuel.coerceIn(0f, 100f) else 0f,
            enabled = true,
            sensorMode = 0,
            sensorParam = if (kind == PowerNodeKind.MOTION_SENSOR || kind == PowerNodeKind.TIMER_RELAY) 30 else 0,
            sensorTriggered = kind == PowerNodeKind.TIMER_RELAY,
        )
        nodes[node.coord] = node
        return node
    }

    fun removeNode(x: Int, y: Int, z: Int): PowerNodeState? {
        val c = ContainerCoord(x, y, z)
        cableLinks.removeAll { it.connects(c) }
        return nodes.remove(c)
    }

    fun nodeAt(x: Int, y: Int, z: Int): PowerNodeState? = nodes[ContainerCoord(x, y, z)]

    /** Untapped Third Rails are always live; tapped rails respect their inspector ON/OFF switch & cluster master switch. */
    fun isThirdRailLiveAt(x: Int, y: Int, z: Int): Boolean {
        val node = nodes[ContainerCoord(x, y, z)] ?: return true
        if (node.kind != PowerNodeKind.THIRD_RAIL_TAP) return true
        if (!node.enabled) return false
        val masterOff = linkedClusterFrom(node).any { it.kind == PowerNodeKind.MASTER_SWITCH && !it.enabled }
        return !masterOff
    }

    fun toggleEnabled(x: Int, y: Int, z: Int): Boolean? {
        val n = nodes[ContainerCoord(x, y, z)] ?: return null
        n.enabled = !n.enabled
        return n.enabled
    }

    fun cycleSensorMode(x: Int, y: Int, z: Int): PowerNodeState? {
        val n = nodes[ContainerCoord(x, y, z)] ?: return null
        when (n.kind) {
            PowerNodeKind.DARKNESS_SENSOR -> n.sensorMode = (n.sensorMode + 1) % 3
            PowerNodeKind.TIMER_RELAY -> n.sensorMode = (n.sensorMode + 1) % 4
            PowerNodeKind.MOTION_SENSOR -> {
                val opts = PowerControlModes.MOTION_HOLD_OPTIONS
                val idx = opts.indexOf(n.sensorParam).takeIf { it >= 0 } ?: 0
                n.sensorParam = opts[(idx + 1) % opts.size]
            }
            else -> return null
        }
        return n
    }

    fun cycleSensorParam(x: Int, y: Int, z: Int): PowerNodeState? {
        val n = nodes[ContainerCoord(x, y, z)] ?: return null
        val opts = when (n.kind) {
            PowerNodeKind.MOTION_SENSOR -> PowerControlModes.MOTION_HOLD_OPTIONS
            PowerNodeKind.TIMER_RELAY -> PowerControlModes.TIMER_PULSE_OPTIONS
            else -> return null
        }
        val idx = opts.indexOf(n.sensorParam).takeIf { it >= 0 } ?: 0
        n.sensorParam = opts[(idx + 1) % opts.size]
        n.pulseAccum = 0f
        return n
    }

    fun refuelGenerator(x: Int, y: Int, z: Int, addedPercent: Float): Boolean {
        val n = nodes[ContainerCoord(x, y, z)] ?: return false
        if (!n.kind.usesFuel || n.fuelPercent >= 99.9f) return false
        n.fuelPercent = (n.fuelPercent + addedPercent).coerceIn(0f, 100f)
        return true
    }

    /** Extracts up to [maxPercent] fuel from a generator, returning the actual percent withdrawn. */
    fun siphonGeneratorFuel(x: Int, y: Int, z: Int, maxPercent: Float): Float {
        val n = nodes[ContainerCoord(x, y, z)] ?: return 0f
        if (!n.kind.usesFuel || n.fuelPercent <= 0.1f || maxPercent <= 0f) return 0f
        val take = minOf(n.fuelPercent, maxPercent)
        n.fuelPercent = (n.fuelPercent - take).coerceAtLeast(0f)
        return take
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
            for (link in cableLinks) {
                val neighborCoord = link.other(cur.coord) ?: continue
                if (neighborCoord in visited) continue
                val neighbor = nodes[neighborCoord] ?: continue
                visited.add(neighborCoord)
                queue.add(neighbor)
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

    private fun evaluateSensorActive(n: PowerNodeState, solarArc: Float): Boolean {
        if (!n.enabled) return false
        return when (n.kind) {
            PowerNodeKind.DARKNESS_SENSOR -> when (n.sensorMode) {
                PowerControlModes.DARK_NIGHT -> solarArc < 0.12f
                PowerControlModes.DARK_ALWAYS -> true
                else -> solarArc < 0.35f
            }
            PowerNodeKind.MOTION_SENSOR -> n.motionHoldTimer > 0.01f
            PowerNodeKind.TIMER_RELAY -> when (n.sensorMode) {
                PowerControlModes.TIMER_DAY -> solarArc >= 0.25f
                PowerControlModes.TIMER_PULSE -> n.sensorTriggered
                PowerControlModes.TIMER_ALWAYS -> true
                else -> solarArc < 0.25f
            }
            else -> false
        }
    }

    private fun snapshotOfCluster(cluster: List<PowerNodeState>, dayTime: Float, weatherSolarMult: Float): PowerClusterSnapshot {
        val solarArc = solarDaylightFactor(dayTime) * weatherSolarMult.coerceIn(0.15f, 1f)
        val masterOff = cluster.any { it.kind == PowerNodeKind.MASTER_SWITCH && !it.enabled }
        val activeAutomations = cluster.filter {
            it.enabled && (it.kind == PowerNodeKind.DARKNESS_SENSOR || it.kind == PowerNodeKind.MOTION_SENSOR || it.kind == PowerNodeKind.TIMER_RELAY)
        }
        val automationControlled = activeAutomations.isNotEmpty()
        val automationActive = !automationControlled || activeAutomations.any { evaluateSensorActive(it, solarArc) }

        var gen = 0f
        var load = 0f
        var stored = 0f
        var maxCap = 0f
        var activeGens = 0
        var fridges = 0
        var autodocs = 0
        var chargers = 0
        var worklights = 0
        var ovens = 0
        var dehydrators = 0
        var waterHeaters = 0
        var weldingRigs = 0
        var electricFences = 0

        for (n in cluster) {
            when (n.kind) {
                PowerNodeKind.SOLAR_PANEL -> if (n.enabled && !masterOff) gen += n.kind.nominalWatts * solarArc
                PowerNodeKind.BATTERY_BANK -> {
                    stored += n.chargeKj
                    maxCap += n.kind.maxChargeKj
                }
                PowerNodeKind.FUEL_GENERATOR -> if (n.enabled && !masterOff && n.fuelPercent > 0.01f) {
                    gen += n.kind.nominalWatts
                    activeGens++
                }
                PowerNodeKind.THIRD_RAIL_TAP -> if (n.enabled && !masterOff) {
                    gen += n.kind.nominalWatts
                    activeGens++
                }
                PowerNodeKind.POWERED_WORKLIGHT -> { worklights++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.POWERED_MINIFRIDGE -> { fridges++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.CHARGING_STATION -> { chargers++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.AUTODOC_RIG -> { autodocs++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.ELECTRIC_OVEN -> { ovens++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.DEHYDRATOR -> { dehydrators++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.WATER_HEATER -> { waterHeaters++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.WELDING_RIG -> { weldingRigs++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.ELECTRIC_FENCE -> { electricFences++; if (n.enabled && !masterOff && automationActive) load += -n.kind.nominalWatts }
                PowerNodeKind.MASTER_SWITCH,
                PowerNodeKind.DARKNESS_SENSOR,
                PowerNodeKind.MOTION_SENSOR,
                PowerNodeKind.TIMER_RELAY -> Unit
            }
        }
        val net = gen - load
        val isOverloaded = !masterOff && automationActive && load > gen && stored <= 1f
        val isPowered = !masterOff && automationActive && (stored > 1f || (gen > 0.1f && gen >= load))
        val clusterCoords = cluster.mapTo(HashSet()) { it.coord }
        val linkCount = cableLinks.count { it.a in clusterCoords && it.b in clusterCoords }
        val runtimeSec = if (net < -0.5f && stored > 0.5f) {
            val drainKjPerSec = (-net / 1000f) * 8f
            (stored / drainKjPerSec).roundToInt().coerceAtLeast(1)
        } else {
            -1
        }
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
            masterOff = masterOff,
            automationControlled = automationControlled,
            automationActive = automationActive,
            ovenCount = ovens,
            dehydratorCount = dehydrators,
            waterHeaterCount = waterHeaters,
            weldingRigCount = weldingRigs,
            electricFenceCount = electricFences,
            cableLinkCount = linkCount,
            isOverloaded = isOverloaded,
            estimatedRuntimeSeconds = runtimeSec,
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

    fun isNodePowered(x: Int, y: Int, z: Int, dayTime: Float, weatherSolarMult: Float): Boolean {
        val node = nodes[ContainerCoord(x, y, z)] ?: return false
        if (!node.enabled) return false
        return snapshotOfCluster(linkedClusterFrom(node), dayTime, weatherSolarMult).isPowered
    }

    fun isChargerPoweredNear(px: Float, py: Float, pz: Float, dayTime: Float, weatherSolarMult: Float, radius: Float = 6f): Boolean =
        isPoweredNodeNear(PowerNodeKind.CHARGING_STATION, px, py, pz, radius, dayTime, weatherSolarMult)

    fun isWeldingRigPoweredNear(px: Float, py: Float, pz: Float, dayTime: Float, weatherSolarMult: Float, radius: Float = 6f): Boolean =
        isPoweredNodeNear(PowerNodeKind.WELDING_RIG, px, py, pz, radius, dayTime, weatherSolarMult)

    /** Attempts to draw a shock burst from an ELECTRIC_FENCE cluster (ready for Wave 2 trap zaps). */
    fun triggerElectricFenceShock(x: Int, y: Int, z: Int, dayTime: Float, weatherSolarMult: Float): Boolean {
        val node = nodes[ContainerCoord(x, y, z)] ?: return false
        if (node.kind != PowerNodeKind.ELECTRIC_FENCE || !node.enabled) return false
        val cluster = linkedClusterFrom(node)
        val snap = snapshotOfCluster(cluster, dayTime, weatherSolarMult)
        if (!snap.isPowered) return false
        var remaining = ELECTRIC_FENCE_ZAP_KJ
        for (bat in cluster.filter { it.kind == PowerNodeKind.BATTERY_BANK }) {
            if (remaining <= 0.01f) break
            val take = minOf(remaining, bat.chargeKj)
            bat.chargeKj -= take
            remaining -= take
        }
        return true
    }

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

    /** Updates motion/darkness/timer controllers, generator fuel burn, and battery charging. */
    fun tick(
        dt: Float,
        dayTime: Float,
        weatherSolarMult: Float,
        motionPositions: List<Triple<Float, Float, Float>> = emptyList(),
    ): PowerGridTickReport {
        if (dt <= 0f || nodes.isEmpty()) return PowerGridTickReport(emptyList())
        val solarArc = solarDaylightFactor(dayTime) * weatherSolarMult.coerceIn(0.15f, 1f)
        val noiseList = mutableListOf<Pair<ContainerCoord, Float>>()
        val motionRSq = MOTION_SENSOR_RADIUS * MOTION_SENSOR_RADIUS

        for (cluster in allClusters()) {
            val masterOff = cluster.any { it.kind == PowerNodeKind.MASTER_SWITCH && !it.enabled }
            // Update smart control sensors & timer relays
            for (n in cluster) {
                when (n.kind) {
                    PowerNodeKind.DARKNESS_SENSOR -> {
                        n.sensorTriggered = !masterOff && n.enabled && evaluateSensorActive(n, solarArc)
                    }
                    PowerNodeKind.MOTION_SENSOR -> {
                        if (n.enabled && !masterOff) {
                            val sawMotion = motionPositions.any { (mx, my, mz) ->
                                val dx = (n.x + 0.5f) - mx
                                val dy = (n.y + 0.5f) - my
                                val dz = (n.z + 0.5f) - mz
                                dx * dx + dy * dy + dz * dz <= motionRSq
                            }
                            if (sawMotion) {
                                n.motionHoldTimer = n.sensorParam.coerceAtLeast(5).toFloat()
                            } else if (n.motionHoldTimer > 0f) {
                                n.motionHoldTimer = (n.motionHoldTimer - dt).coerceAtLeast(0f)
                            }
                        } else {
                            n.motionHoldTimer = 0f
                        }
                        n.sensorTriggered = n.enabled && !masterOff && n.motionHoldTimer > 0.01f
                    }
                    PowerNodeKind.TIMER_RELAY -> {
                        if (n.enabled && !masterOff) {
                            if (n.sensorMode == PowerControlModes.TIMER_PULSE) {
                                val interval = n.sensorParam.coerceAtLeast(5).toFloat()
                                n.pulseAccum += dt
                                if (n.pulseAccum >= interval) {
                                    n.pulseAccum -= interval
                                    n.sensorTriggered = !n.sensorTriggered
                                }
                            } else {
                                n.sensorTriggered = evaluateSensorActive(n, solarArc)
                            }
                        } else {
                            n.sensorTriggered = false
                        }
                    }
                    PowerNodeKind.FUEL_GENERATOR -> if (n.enabled && !masterOff && n.fuelPercent > 0.01f) {
                        n.fuelPercent = (n.fuelPercent - GENERATOR_FUEL_BURN_PER_SEC * dt).coerceAtLeast(0f)
                        if (n.fuelPercent > 0f) {
                            noiseList.add(n.coord to n.kind.noiseRadius)
                        }
                    }
                    else -> Unit
                }
            }
            val snap = snapshotOfCluster(cluster, dayTime, weatherSolarMult)
            if (masterOff) continue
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

    fun clear() {
        nodes.clear()
        cableLinks.clear()
    }

    /** Serializes into a compact `;`-safe string for `;GRID=` sections (backwards compatible with 7-field legacy rows). */
    fun serialize(): String =
        nodes.values.joinToString(",") { n ->
            "${n.x}:${n.y}:${n.z}:${n.kind.name}:${(n.chargeKj * 10f).roundToInt()}:${(n.fuelPercent * 10f).roundToInt()}:${if (n.enabled) 1 else 0}:${n.sensorMode}:${n.sensorParam}:${if (n.sensorTriggered) 1 else 0}"
        }

    fun serializeCables(): String =
        cableLinks.joinToString(",") { l ->
            "${l.a.x}:${l.a.y}:${l.a.z}:${l.b.x}:${l.b.y}:${l.b.z}"
        }

    fun deserializeCables(encoded: String?) {
        cableLinks.clear()
        if (encoded.isNullOrBlank()) return
        for (entry in encoded.split(',')) {
            val t = entry.split(':')
            if (t.size != 6) continue
            val ax = t[0].toIntOrNull() ?: continue
            val ay = t[1].toIntOrNull() ?: continue
            val az = t[2].toIntOrNull() ?: continue
            val bx = t[3].toIntOrNull() ?: continue
            val by = t[4].toIntOrNull() ?: continue
            val bz = t[5].toIntOrNull() ?: continue
            linkCable(ContainerCoord(ax, ay, az), ContainerCoord(bx, by, bz))
        }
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
            val sensorMode = t.getOrNull(7)?.toIntOrNull() ?: 0
            val sensorParam = t.getOrNull(8)?.toIntOrNull() ?: if (kind == PowerNodeKind.MOTION_SENSOR || kind == PowerNodeKind.TIMER_RELAY) 30 else 0
            val sensorTriggered = t.getOrNull(9) == "1"
            nodes[ContainerCoord(x, y, z)] = PowerNodeState(
                x = x,
                y = y,
                z = z,
                kind = kind,
                chargeKj = charge.coerceIn(0f, kind.maxChargeKj),
                fuelPercent = fuel.coerceIn(0f, 100f),
                enabled = enabled,
                sensorMode = sensorMode,
                sensorParam = sensorParam.coerceIn(0, 300),
                sensorTriggered = sensorTriggered,
            )
        }
    }
}
