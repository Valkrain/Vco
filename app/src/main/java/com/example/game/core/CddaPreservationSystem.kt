package com.example.game.core

import kotlin.math.roundToInt

/** State of a placed Rain Funnel gathering clean water during rain or storms. */
data class RainFunnelState(
    val x: Int,
    val y: Int,
    val z: Int,
    val waterCharges: Float = 0f,
) {
    val wholeCharges: Int get() = waterCharges.toInt().coerceIn(0, CddaPreservationSystem.RAIN_FUNNEL_MAX_CHARGES)
    val isFull: Boolean get() = waterCharges >= CddaPreservationSystem.RAIN_FUNNEL_MAX_CHARGES - 0.01f
}

/** State of a placed Smoking & Drying Rack preserving fresh food into long-life rations. */
data class SmokingRackState(
    val x: Int,
    val y: Int,
    val z: Int,
    val inputItemId: Int = 0,
    val outputItemId: Int = 0,
    val progressSeconds: Float = 0f,
    val ready: Boolean = false,
) {
    val isOccupied: Boolean get() = inputItemId != 0
    val progressFraction: Float
        get() = if (ready) 1f else (progressSeconds / CddaPreservationSystem.SMOKING_DURATION_SECONDS).coerceIn(0f, 1f)
}

/** Compact UI prompt snapshot when targeting a Rain Funnel or Smoking Rack. */
data class PreservationPromptState(
    val isFunnel: Boolean,
    val x: Int,
    val y: Int,
    val z: Int,
    val title: String,
    val statusText: String,
    val actionLabel: String,
    val actionEnabled: Boolean,
    val progressFraction: Float = 0f,
    val secondaryLabel: String? = null,
    val secondaryEnabled: Boolean = false,
)

/**
 * Renewable water collection (Rain Funnel + multi-charge Water Jerrycan) and food preservation
 * (Smoking & Drying Rack) system for Cataclysm v4.
 */
class CddaPreservationSystem {
    val rainFunnels: LinkedHashMap<ContainerCoord, RainFunnelState> = LinkedHashMap()
    val smokingRacks: LinkedHashMap<ContainerCoord, SmokingRackState> = LinkedHashMap()

    fun reset() {
        rainFunnels.clear()
        smokingRacks.clear()
    }

    fun registerFunnel(x: Int, y: Int, z: Int) {
        val key = ContainerCoord(x, y, z)
        rainFunnels.getOrPut(key) { RainFunnelState(x, y, z, waterCharges = 0f) }
    }

    fun registerRack(x: Int, y: Int, z: Int) {
        val key = ContainerCoord(x, y, z)
        smokingRacks.getOrPut(key) { SmokingRackState(x, y, z) }
    }

    fun removeStation(x: Int, y: Int, z: Int) {
        val key = ContainerCoord(x, y, z)
        rainFunnels.remove(key)
        smokingRacks.remove(key)
    }

    /**
     * Advances outdoor rain funnels and smoking racks.
     * Funnels only accumulate when precipitation is active and the block is exposed to sky.
     * Racks dry slowly passively, or 3x faster beside a Campfire or Wood Stove.
     */
    fun tick(
        dtSeconds: Float,
        weather: WeatherKind,
        isSkyExposed: (Int, Int, Int) -> Boolean,
        isNearHeatSource: (Int, Int, Int) -> Boolean,
    ) {
        if (dtSeconds <= 0f) return
        val rainRate = when (weather) {
            WeatherKind.RAIN -> RAIN_FILL_RATE_NORMAL
            WeatherKind.THUNDERSTORM -> RAIN_FILL_RATE_STORM
            else -> 0f
        }
        if (rainRate > 0f) {
            val keys = rainFunnels.keys.toList()
            for (k in keys) {
                val st = rainFunnels[k] ?: continue
                if (st.isFull) continue
                if (!isSkyExposed(st.x, st.y, st.z)) continue
                rainFunnels[k] = st.copy(
                    waterCharges = (st.waterCharges + rainRate * dtSeconds)
                        .coerceAtMost(RAIN_FUNNEL_MAX_CHARGES.toFloat()),
                )
            }
        }

        val rackKeys = smokingRacks.keys.toList()
        for (k in rackKeys) {
            val st = smokingRacks[k] ?: continue
            if (!st.isOccupied || st.ready) continue
            val speed = if (isNearHeatSource(st.x, st.y, st.z)) SMOKING_HEAT_MULTIPLIER else 1.0f
            val next = (st.progressSeconds + dtSeconds * speed).coerceAtMost(SMOKING_DURATION_SECONDS)
            smokingRacks[k] = st.copy(
                progressSeconds = next,
                ready = next >= SMOKING_DURATION_SECONDS,
            )
        }
    }

    /** Drains up to [requested] whole water charges from a Rain Funnel and returns how many were drawn. */
    fun drawWaterFromFunnel(x: Int, y: Int, z: Int, requested: Int): Int {
        if (requested <= 0) return 0
        val key = ContainerCoord(x, y, z)
        val st = rainFunnels[key] ?: return 0
        val avail = st.wholeCharges
        if (avail <= 0) return 0
        val taken = avail.coerceAtMost(requested)
        rainFunnels[key] = st.copy(waterCharges = (st.waterCharges - taken.toFloat()).coerceAtLeast(0f))
        return taken
    }

    /** Loads a raw/fresh food item into an empty Smoking & Drying Rack. */
    fun loadRack(x: Int, y: Int, z: Int, itemId: Int): Boolean {
        val output = smokedOutputFor(itemId) ?: return false
        val key = ContainerCoord(x, y, z)
        val existing = smokingRacks[key] ?: SmokingRackState(x, y, z)
        if (existing.isOccupied) return false
        smokingRacks[key] = existing.copy(
            inputItemId = itemId,
            outputItemId = output,
            progressSeconds = 0f,
            ready = false,
        )
        return true
    }

    /** Retrieves the finished smoked/dried item from a rack and resets it, or returns null if not ready. */
    fun retrieveFromRack(x: Int, y: Int, z: Int): Int? {
        val key = ContainerCoord(x, y, z)
        val st = smokingRacks[key] ?: return null
        if (!st.ready || st.outputItemId == 0) return null
        val out = st.outputItemId
        smokingRacks[key] = SmokingRackState(x, y, z)
        return out
    }

    fun buildPrompt(
        blockId: Byte,
        x: Int,
        y: Int,
        z: Int,
        nearHeat: Boolean,
        hasJerrycanRoom: Boolean,
        hasSmokableInput: Boolean,
    ): PreservationPromptState? = when (blockId) {
        BlockId.RAIN_FUNNEL -> {
            registerFunnel(x, y, z)
            val st = rainFunnels[ContainerCoord(x, y, z)]!!
            val ch = st.wholeCharges
            PreservationPromptState(
                isFunnel = true,
                x = x,
                y = y,
                z = z,
                title = "Rain Funnel",
                statusText = "$ch / $RAIN_FUNNEL_MAX_CHARGES charges stored",
                actionLabel = if (hasJerrycanRoom && ch > 0) "Fill Jerrycan" else "Collect Water",
                actionEnabled = ch > 0,
                progressFraction = (st.waterCharges / RAIN_FUNNEL_MAX_CHARGES.toFloat()).coerceIn(0f, 1f),
            )
        }
        BlockId.SMOKING_RACK -> {
            registerRack(x, y, z)
            val st = smokingRacks[ContainerCoord(x, y, z)]!!
            when {
                st.ready -> PreservationPromptState(
                    isFunnel = false,
                    x = x,
                    y = y,
                    z = z,
                    title = "Smoking Rack",
                    statusText = "Ready: ${ItemRegistry.nameOf(st.outputItemId)}",
                    actionLabel = "Take Ration",
                    actionEnabled = true,
                    progressFraction = 1f,
                )
                st.isOccupied -> {
                    val pct = (st.progressFraction * 100f).roundToInt()
                    val heatHint = if (nearHeat) "Smoked by heat (3×)" else "Air drying (1×)"
                    PreservationPromptState(
                        isFunnel = false,
                        x = x,
                        y = y,
                        z = z,
                        title = "Smoking Rack",
                        statusText = "${ItemRegistry.nameOf(st.inputItemId)} • $pct% • $heatHint",
                        actionLabel = "Drying...",
                        actionEnabled = false,
                        progressFraction = st.progressFraction,
                    )
                }
                else -> PreservationPromptState(
                    isFunnel = false,
                    x = x,
                    y = y,
                    z = z,
                    title = "Smoking Rack",
                    statusText = if (hasSmokableInput) "Empty — place meat, fish, or berries" else "Need raw meat, fish, berries, or apple",
                    actionLabel = "Load Food",
                    actionEnabled = hasSmokableInput,
                    progressFraction = 0f,
                )
            }
        }
        else -> null
    }

    fun serialize(): String {
        val tokens = ArrayList<String>(rainFunnels.size + smokingRacks.size)
        for (f in rainFunnels.values) {
            val chTenths = (f.waterCharges * 10f).roundToInt().coerceIn(0, RAIN_FUNNEL_MAX_CHARGES * 10)
            tokens += "f:${f.x}:${f.y}:${f.z}:$chTenths"
        }
        for (r in smokingRacks.values) {
            val sec = r.progressSeconds.roundToInt().coerceAtLeast(0)
            val rdy = if (r.ready) 1 else 0
            tokens += "r:${r.x}:${r.y}:${r.z}:${r.inputItemId}:${r.outputItemId}:$sec:$rdy"
        }
        return tokens.joinToString(",")
    }

    fun deserialize(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        for (entry in raw.split(',')) {
            val p = entry.trim().split(':')
            when (p.getOrNull(0)) {
                "f" -> if (p.size == 5) {
                    val x = p[1].toIntOrNull() ?: continue
                    val y = p[2].toIntOrNull() ?: continue
                    val z = p[3].toIntOrNull() ?: continue
                    val ch = ((p[4].toIntOrNull() ?: 0) / 10f).coerceIn(0f, RAIN_FUNNEL_MAX_CHARGES.toFloat())
                    rainFunnels[ContainerCoord(x, y, z)] = RainFunnelState(x, y, z, ch)
                }
                "r" -> if (p.size == 8) {
                    val x = p[1].toIntOrNull() ?: continue
                    val y = p[2].toIntOrNull() ?: continue
                    val z = p[3].toIntOrNull() ?: continue
                    val inp = p[4].toIntOrNull() ?: 0
                    val out = p[5].toIntOrNull() ?: 0
                    val sec = (p[6].toIntOrNull() ?: 0).toFloat().coerceIn(0f, SMOKING_DURATION_SECONDS)
                    val rdy = p[7] == "1"
                    smokingRacks[ContainerCoord(x, y, z)] = SmokingRackState(x, y, z, inp, out, sec, rdy)
                }
            }
        }
    }

    companion object {
        const val WATER_JERRYCAN_MAX_CHARGES = 10
        const val RAIN_FUNNEL_MAX_CHARGES = 12
        const val RAIN_FILL_RATE_NORMAL = 0.085f
        const val RAIN_FILL_RATE_STORM = 0.19f
        const val SMOKING_DURATION_SECONDS = 75f
        const val SMOKING_HEAT_MULTIPLIER = 3.0f

        fun smokedOutputFor(itemId: Int): Int? = when (itemId) {
            ItemId.RAW_BEEF, ItemId.RAW_PORK, ItemId.RAW_COD, ItemId.RAW_SALMON,
            ItemId.ANIMAL_HEART, ItemId.ANIMAL_LIVER, ItemId.ANIMAL_KIDNEY -> ItemId.SMOKED_RATION
            ItemId.WILD_BERRIES, ItemId.APPLE, ItemId.MELON_SLICE -> ItemId.DRIED_BERRIES
            else -> null
        }

        fun isSmokable(itemId: Int): Boolean = smokedOutputFor(itemId) != null
    }
}
