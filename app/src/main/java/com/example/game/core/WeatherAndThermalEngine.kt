package com.example.game.core

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.random.Random

/** Four 7-day CDDA seasons driving temperature baselines and weather probabilities. */
enum class CddaSeason(
    val label: String,
    val shortLabel: String,
    val baseDayTempC: Float,
    val baseNightTempC: Float,
    val rainWeight: Float,
    val snowWeight: Float,
    val heatwaveWeight: Float,
) {
    SPRING(
        label = "Spring",
        shortLabel = "SPR",
        baseDayTempC = 14f,
        baseNightTempC = 4f,
        rainWeight = 0.34f,
        snowWeight = 0f,
        heatwaveWeight = 0f,
    ),
    SUMMER(
        label = "Summer",
        shortLabel = "SUM",
        baseDayTempC = 26f,
        baseNightTempC = 15f,
        rainWeight = 0.22f,
        snowWeight = 0f,
        heatwaveWeight = 0.22f,
    ),
    AUTUMN(
        label = "Autumn",
        shortLabel = "AUT",
        baseDayTempC = 12f,
        baseNightTempC = 1f,
        rainWeight = 0.38f,
        snowWeight = 0.06f,
        heatwaveWeight = 0f,
    ),
    WINTER(
        label = "Winter",
        shortLabel = "WIN",
        baseDayTempC = -2f,
        baseNightTempC = -13f,
        rainWeight = 0.06f,
        snowWeight = 0.45f,
        heatwaveWeight = 0f,
    );

    companion object {
        const val DAYS_PER_SEASON = 7

        fun forDayCount(dayCount: Int): Pair<CddaSeason, Int> {
            val safeDay = dayCount.coerceAtLeast(0)
            val seasonIdx = (safeDay / DAYS_PER_SEASON) % entries.size
            val dayInSeason = (safeDay % DAYS_PER_SEASON) + 1
            return entries[seasonIdx] to dayInSeason
        }
    }
}

/** Dynamic surface weather conditions with thermal, wind chill, fog, and precipitation profiles. */
enum class WeatherKind(
    val label: String,
    val shortLabel: String,
    val tempOffsetC: Float,
    val windChillC: Float,
    val rainIntensity: Float,
    val snowIntensity: Float,
    val fogDensity: Float,
    val skyDarken: Float,
    val accentHex: Long,
    val baseWindMps: Float = 2.8f,
) {
    CLEAR(
        label = "Clear",
        shortLabel = "CLR",
        tempOffsetC = 2.0f,
        windChillC = 0f,
        rainIntensity = 0f,
        snowIntensity = 0f,
        fogDensity = 0f,
        skyDarken = 0f,
        accentHex = 0xFF38BDF8,
        baseWindMps = 2.6f,
    ),
    OVERCAST(
        label = "Overcast",
        shortLabel = "CLD",
        tempOffsetC = -2.0f,
        windChillC = -1.5f,
        rainIntensity = 0f,
        snowIntensity = 0f,
        fogDensity = 0.16f,
        skyDarken = 0.35f,
        accentHex = 0xFF94A3B8,
        baseWindMps = 4.2f,
    ),
    FOG(
        label = "Dense Fog",
        shortLabel = "FOG",
        tempOffsetC = -1.5f,
        windChillC = -1.0f,
        rainIntensity = 0f,
        snowIntensity = 0f,
        fogDensity = 0.68f,
        skyDarken = 0.22f,
        accentHex = 0xFFCBD5E1,
        baseWindMps = 1.1f,
    ),
    RAIN(
        label = "Rain",
        shortLabel = "RAIN",
        tempOffsetC = -4.5f,
        windChillC = -3.0f,
        rainIntensity = 0.65f,
        snowIntensity = 0f,
        fogDensity = 0.34f,
        skyDarken = 0.48f,
        accentHex = 0xFF38BDF8,
        baseWindMps = 6.2f,
    ),
    THUNDERSTORM(
        label = "Thunderstorm",
        shortLabel = "STORM",
        tempOffsetC = -6.5f,
        windChillC = -6.0f,
        rainIntensity = 1.0f,
        snowIntensity = 0f,
        fogDensity = 0.46f,
        skyDarken = 0.68f,
        accentHex = 0xFF60A5FA,
        baseWindMps = 11.4f,
    ),
    SNOW(
        label = "Snowfall",
        shortLabel = "SNOW",
        tempOffsetC = -5.0f,
        windChillC = -3.5f,
        rainIntensity = 0f,
        snowIntensity = 0.65f,
        fogDensity = 0.32f,
        skyDarken = 0.32f,
        accentHex = 0xFFBAE6FD,
        baseWindMps = 5.4f,
    ),
    BLIZZARD(
        label = "Blizzard",
        shortLabel = "BLIZZ",
        tempOffsetC = -9.5f,
        windChillC = -8.5f,
        rainIntensity = 0f,
        snowIntensity = 1.0f,
        fogDensity = 0.78f,
        skyDarken = 0.56f,
        accentHex = 0xFF93C5FD,
        baseWindMps = 13.8f,
    ),
    HEATWAVE(
        label = "Heatwave",
        shortLabel = "HEAT",
        tempOffsetC = 11.0f,
        windChillC = 0f,
        rainIntensity = 0f,
        snowIntensity = 0f,
        fogDensity = 0.08f,
        skyDarken = 0f,
        accentHex = 0xFFF59E0B,
        baseWindMps = 1.8f,
    );

    val isWetPrecipitation: Boolean get() = rainIntensity > 0f || snowIntensity > 0f
}

/** Whole-body core/extremity thermal state derived from per-limb temperatures (37.0°C baseline). */
enum class BodyThermalTier(
    val label: String,
    val shortLabel: String,
    val accentHex: Long,
    val isHazard: Boolean,
) {
    FROSTBITE("Frostbite", "FROSTBITE", 0xFF60A5FA, true),
    HYPOTHERMIA("Hypothermia", "HYPOTHERMIA", 0xFF38BDF8, true),
    FREEZING("Freezing", "FREEZING", 0xFF7DD3FC, true),
    CHILLY("Chilly", "CHILLY", 0xFFBAE6FD, true),
    COMFORTABLE("Comfortable", "COMFORT", 0xFF34D399, false),
    WARM("Warm", "WARM", 0xFFFBBF24, false),
    OVERHEATED("Overheated", "OVERHEAT", 0xFFF59E0B, true),
    HEATSTROKE("Heatstroke", "HEATSTROKE", 0xFFEF4444, true),
}

/** Delayed acoustic thunder boom spawned when an outdoor thunderstorm lightning bolt strikes. */
data class PendingThunderEvent(
    var delaySeconds: Float,
    val strikeX: Float,
    val strikeY: Float,
    val strikeZ: Float,
    val noiseDb: Float,
    val isCloseStrike: Boolean,
)

/** Immutable weather & thermal HUD projection carried inside [HudSnapshot]. */
data class WeatherHudState(
    val season: CddaSeason = CddaSeason.SPRING,
    val seasonDay: Int = 1,
    val weather: WeatherKind = WeatherKind.CLEAR,
    val ambientTempC: Int = 15,
    val feelsLikeTempC: Int = 15,
    val rainIntensity: Float = 0f,
    val snowIntensity: Float = 0f,
    val fogDensity: Float = 0f,
    val skyDarken: Float = 0f,
    val isSheltered: Boolean = false,
    val isUnderground: Boolean = false,
    val nearHeatSource: Boolean = false,
    val isDrying: Boolean = false,
    val bodyThermalTier: BodyThermalTier = BodyThermalTier.COMFORTABLE,
    val maxWetnessPercent: Int = 0,
    val minLimbTempC: Float = 37.0f,
    val maxLimbTempC: Float = 37.0f,
    val thunderFlashAlpha: Float = 0f,
    val windDirectionLabel: String = "E",
    val windSpeedKmh: Int = 9,
)

/**
 * Deterministic seasonal weather front engine + CDDA microclimate / thermal calculator.
 * Front durations and diurnal temperature curves are calibrated for 40-minute active day/night cycles.
 */
class WeatherAndSeasonState {
    var season: CddaSeason = CddaSeason.SPRING
        private set
    var seasonDay: Int = 1
        private set
    var weather: WeatherKind = WeatherKind.CLEAR
        private set
    var frontRemainingSeconds: Float = 720f
    var ambientTempC: Float = 15f
        private set
    var windChillC: Float = 0f
        private set
    var thunderCooldownSec: Float = 18f
    var thunderFlashAlpha: Float = 0f
        private set
    /** Shared world wind direction in radians (0 = +X East, PI/2 = +Z South). */
    var windAngleRad: Float = 0.45f
    /** Shared world wind speed in meters per second, scaled smoothly by active weather. */
    var windSpeedMps: Float = WeatherKind.CLEAR.baseWindMps
        private set
    /** True on the single tick a thunderstorm lightning flash triggered (consumed by simulation). */
    var lastLightningTriggered: Boolean = false
        private set
    private val pendingThunders = ArrayList<PendingThunderEvent>(4)

    fun reset(dayCount: Int = 0, dayTime: Float = 0.22f) {
        val (s, d) = CddaSeason.forDayCount(dayCount)
        season = s
        seasonDay = d
        weather = WeatherKind.CLEAR
        frontRemainingSeconds = 720f
        thunderCooldownSec = 18f
        thunderFlashAlpha = 0f
        windAngleRad = 0.45f
        windSpeedMps = WeatherKind.CLEAR.baseWindMps
        lastLightningTriggered = false
        pendingThunders.clear()
        recomputeTemperature(dayTime)
    }

    fun windDirX(): Float = cos(windAngleRad)
    fun windDirZ(): Float = kotlin.math.sin(windAngleRad)
    fun windSpeedKmh(): Int = (windSpeedMps * 3.6f).roundToInt().coerceAtLeast(0)
    fun windCardinalLabel(): String = cardinalFromRadians(windAngleRad)

    fun queueThunder(event: PendingThunderEvent) {
        if (pendingThunders.size >= 6) pendingThunders.removeAt(0)
        pendingThunders.add(event)
    }

    fun clearPendingThunder() {
        pendingThunders.clear()
    }

    fun consumeLightningTriggered(): Boolean {
        val triggered = lastLightningTriggered
        lastLightningTriggered = false
        return triggered
    }

    /** Advances queued delayed thunder events and returns those that arrive on this tick. */
    fun pollDueThunderEvents(dt: Float): List<PendingThunderEvent> {
        if (dt <= 0f || pendingThunders.isEmpty()) return emptyList()
        var due: MutableList<PendingThunderEvent>? = null
        val it = pendingThunders.iterator()
        while (it.hasNext()) {
            val ev = it.next()
            ev.delaySeconds -= dt
            if (ev.delaySeconds <= 0f) {
                if (due == null) due = ArrayList(2)
                due.add(ev)
                it.remove()
            }
        }
        return due ?: emptyList()
    }

    /** Forces a specific weather & season (used for deterministic tests and edge transitions). */
    fun forceWeather(
        targetWeather: WeatherKind,
        targetSeason: CddaSeason = season,
        dayInSeason: Int = seasonDay,
        dayTime: Float = 0.25f,
        durationSeconds: Float = 600f,
    ) {
        season = targetSeason
        seasonDay = dayInSeason.coerceIn(1, CddaSeason.DAYS_PER_SEASON)
        weather = targetWeather
        frontRemainingSeconds = durationSeconds.coerceAtLeast(30f)
        recomputeTemperature(dayTime)
    }

    /** Advances active weather fronts, lightning flashes, and diurnal air temperature. */
    fun step(
        dt: Float,
        dayCount: Int,
        dayTime: Float,
        rng: Random,
        isUnderground: Boolean,
        isSheltered: Boolean,
    ): Boolean {
        val (s, d) = CddaSeason.forDayCount(dayCount)
        val seasonChanged = (s != season)
        season = s
        seasonDay = d

        if (thunderFlashAlpha > 0f) {
            thunderFlashAlpha = (thunderFlashAlpha - dt * 2.2f).coerceAtLeast(0f)
        }

        if (dt > 0f) {
            frontRemainingSeconds -= dt
            // Gently rotate shared wind direction (faster shifts during storms/blizzards)
            val turnRate = when (weather) {
                WeatherKind.THUNDERSTORM, WeatherKind.BLIZZARD -> 0.028f
                WeatherKind.RAIN, WeatherKind.SNOW -> 0.016f
                else -> 0.010f
            }
            val twoPi = (2.0 * PI).toFloat()
            windAngleRad = ((windAngleRad + dt * turnRate) % twoPi + twoPi) % twoPi
            val targetWind = weather.baseWindMps
            val blend = (dt * 0.45f).coerceIn(0f, 1f)
            windSpeedMps += (targetWind - windSpeedMps) * blend
        }

        var weatherChanged = false
        if (frontRemainingSeconds <= 0f || seasonChanged) {
            val prev = weather
            weather = rollNextWeather(season, prev, rng)
            frontRemainingSeconds = 420f + rng.nextFloat() * 540f
            weatherChanged = (weather != prev)
        }

        var lightningTriggered = false
        if (weather == WeatherKind.THUNDERSTORM && dt > 0f) {
            thunderCooldownSec -= dt
            if (thunderCooldownSec <= 0f) {
                thunderCooldownSec = 12f + rng.nextFloat() * 24f
                if (!isUnderground) {
                    thunderFlashAlpha = if (isSheltered) 0.35f else 0.78f
                    lightningTriggered = true
                }
            }
        }
        lastLightningTriggered = lightningTriggered

        recomputeTemperature(dayTime)
        return weatherChanged || lightningTriggered
    }

    fun recomputeTemperature(dayTime: Float) {
        val diurnal = diurnalFactor(dayTime)
        val baseAir = season.baseNightTempC + (season.baseDayTempC - season.baseNightTempC) * diurnal
        ambientTempC = baseAir + weather.tempOffsetC
        windChillC = weather.windChillC
    }

    /** Weather-driven sunlight multiplier [0.15..1.0] for solar panel arrays. */
    fun solarMultiplier(): Float = when (weather) {
        WeatherKind.HEATWAVE, WeatherKind.CLEAR -> 1.0f
        WeatherKind.FOG -> 0.58f
        WeatherKind.OVERCAST -> 0.52f
        WeatherKind.SNOW -> 0.42f
        WeatherKind.RAIN -> 0.34f
        WeatherKind.BLIZZARD -> 0.24f
        WeatherKind.THUNDERSTORM -> 0.20f
    }

    /** Computes local feels-like air temperature accounting for roofs, cellars, and campfires/stoves. */
    fun effectiveAirTempC(
        isSheltered: Boolean,
        isUnderground: Boolean,
        nearHeatSource: Boolean,
    ): Float {
        var temp = if (isUnderground) {
            // Subsurface tunnels stay cool and buffered from winter freezes or summer heatwaves
            minOf(ambientTempC, 12f).coerceIn(7f, 13f)
        } else if (isSheltered) {
            val bufferedCold = if (ambientTempC < 14f) 3.5f else 0f
            val bufferedHeat = if (ambientTempC > 26f) -2.5f else 0f
            ambientTempC + bufferedCold + bufferedHeat
        } else {
            ambientTempC + windChillC
        }
        if (nearHeatSource) {
            temp += when {
                isSheltered || isUnderground -> 18.0f
                else -> 13.5f
            }
        }
        return temp.coerceIn(-30f, 52f)
    }

    /**
     * Dry-bulb food/liquid storage temperature (excludes wind chill, which cools living skin
     * but cannot freeze inanimate food or water above 0°C air temperature).
     */
    fun foodStorageTempC(
        isSheltered: Boolean,
        isUnderground: Boolean,
        nearHeatSource: Boolean,
    ): Float {
        var temp = if (isUnderground) {
            minOf(ambientTempC, 12f).coerceIn(7f, 13f)
        } else if (isSheltered) {
            val bufferedCold = if (ambientTempC < 14f) 3.5f else 0f
            val bufferedHeat = if (ambientTempC > 26f) -2.5f else 0f
            ambientTempC + bufferedCold + bufferedHeat
        } else {
            ambientTempC
        }
        if (nearHeatSource) {
            temp += if (isSheltered || isUnderground) 18.0f else 13.5f
        }
        return temp.coerceIn(-30f, 52f)
    }

    fun toHudState(
        isSheltered: Boolean,
        isUnderground: Boolean,
        nearHeatSource: Boolean,
        survival: CddaSurvivalState,
    ): WeatherHudState {
        val feelsLike = effectiveAirTempC(isSheltered, isUnderground, nearHeatSource)
        val limbs = survival.allLimbs()
        val maxWet = limbs.maxOfOrNull { it.wetness } ?: 0f
        val minTemp = limbs.minOfOrNull { it.temperatureC } ?: 37.0f
        val maxTemp = limbs.maxOfOrNull { it.temperatureC } ?: 37.0f
        return WeatherHudState(
            season = season,
            seasonDay = seasonDay,
            weather = weather,
            ambientTempC = ambientTempC.roundToInt(),
            feelsLikeTempC = feelsLike.roundToInt(),
            rainIntensity = weather.rainIntensity,
            snowIntensity = weather.snowIntensity,
            fogDensity = weather.fogDensity,
            skyDarken = weather.skyDarken,
            isSheltered = isSheltered,
            isUnderground = isUnderground,
            nearHeatSource = nearHeatSource,
            isDrying = maxWet >= 3f && (nearHeatSource || (isSheltered && !weather.isWetPrecipitation)),
            bodyThermalTier = survival.bodyThermalTier(),
            maxWetnessPercent = maxWet.roundToInt().coerceIn(0, 100),
            minLimbTempC = minTemp,
            maxLimbTempC = maxTemp,
            thunderFlashAlpha = thunderFlashAlpha,
            windDirectionLabel = windCardinalLabel(),
            windSpeedKmh = windSpeedKmh(),
        )
    }

    fun serialize(): String =
        "${season.ordinal}:$seasonDay:${weather.ordinal}:${frontRemainingSeconds.roundToInt()}:${(windAngleRad * 100f).roundToInt()}"

    fun deserialize(encoded: String?, dayTime: Float) {
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split(':')
        if (parts.size < 4) return
        val sIdx = (parts[0].toIntOrNull() ?: 0).coerceIn(0, CddaSeason.entries.lastIndex)
        val dInS = (parts[1].toIntOrNull() ?: 1).coerceIn(1, CddaSeason.DAYS_PER_SEASON)
        val wIdx = (parts[2].toIntOrNull() ?: 0).coerceIn(0, WeatherKind.entries.lastIndex)
        val rem = (parts[3].toFloatOrNull() ?: 720f).coerceIn(30f, 3600f)
        season = CddaSeason.entries[sIdx]
        seasonDay = dInS
        weather = WeatherKind.entries[wIdx]
        frontRemainingSeconds = rem
        windSpeedMps = weather.baseWindMps
        val rawWind = parts.getOrNull(4)?.toIntOrNull()
        if (rawWind != null) {
            val twoPi = (2.0 * PI).toFloat()
            windAngleRad = ((rawWind / 100f) % twoPi + twoPi) % twoPi
        }
        recomputeTemperature(dayTime)
    }

    companion object {
        private val CARDINAL_8 = arrayOf("E", "SE", "S", "SW", "W", "NW", "N", "NE")

        fun cardinalFromRadians(angleRad: Float): String {
            val twoPi = (2.0 * PI).toFloat()
            val norm = ((angleRad % twoPi) + twoPi) % twoPi
            val idx = ((norm / twoPi) * 8f + 0.5f).toInt() and 7
            return CARDINAL_8[idx]
        }
        /**
         * Smooth diurnal warmth curve mapped to the 40-min sky arc:
         * `dayTime 0.00..0.12` dawn, `0.12..0.48` daylight (warmest around `0.33`),
         * `0.48..0.60` sunset, `0.60..1.00` deep night (coldest around `0.83`).
         */
        fun diurnalFactor(dayTime: Float): Float {
            val phase = ((dayTime - 0.33f) * 2.0f * PI).toFloat()
            return (0.5f + 0.5f * cos(phase)).coerceIn(0f, 1f)
        }

        private fun rollNextWeather(
            season: CddaSeason,
            current: WeatherKind,
            rng: Random,
        ): WeatherKind {
            val r = rng.nextFloat()
            // Encourage multi-stage build-up (e.g., Overcast -> Rain/Snow -> Storm/Blizzard -> Clear)
            if (current == WeatherKind.RAIN && rng.nextFloat() < 0.30f) return WeatherKind.THUNDERSTORM
            if (current == WeatherKind.SNOW && rng.nextFloat() < 0.25f) return WeatherKind.BLIZZARD

            return when {
                r < season.heatwaveWeight -> WeatherKind.HEATWAVE
                r < season.heatwaveWeight + season.snowWeight -> {
                    if (rng.nextFloat() < 0.28f) WeatherKind.BLIZZARD else WeatherKind.SNOW
                }
                r < season.heatwaveWeight + season.snowWeight + season.rainWeight -> {
                    if (rng.nextFloat() < 0.26f) WeatherKind.THUNDERSTORM else WeatherKind.RAIN
                }
                r < season.heatwaveWeight + season.snowWeight + season.rainWeight + 0.14f -> WeatherKind.FOG
                r < season.heatwaveWeight + season.snowWeight + season.rainWeight + 0.34f -> WeatherKind.OVERCAST
                else -> WeatherKind.CLEAR
            }
        }

        fun wornStatsForSlot(armorSlot: ArmorSlot, slots: Array<InventorySlot>): ThermalClothingStats {
            val idx = armorSlot.slotIndex
            if (idx !in slots.indices) return ThermalClothingStats()
            val slot = slots[idx]
            if (slot.isEmpty) return ThermalClothingStats()
            val def = ItemRegistry.get(slot.itemId) ?: return ThermalClothingStats()
            val condWarmthMult = CddaClothingAndArmor.conditionOf(slot).warmthMult
            return ThermalClothingStats(
                warmthC = def.warmthC * condWarmthMult,
                waterResistance = (def.waterResistance * condWarmthMult).coerceIn(0f, 0.98f),
                breathability = def.breathability.coerceIn(0.25f, 1f),
            )
        }

        fun thermalStatsForZone(zone: LimbZone, slots: Array<InventorySlot>): ThermalClothingStats {
            val armorSlot = when (zone) {
                LimbZone.HEAD -> ArmorSlot.HELMET
                LimbZone.TORSO -> ArmorSlot.CHEST
                LimbZone.LEFT_ARM, LimbZone.RIGHT_ARM -> ArmorSlot.CHEST
                LimbZone.LEFT_LEG, LimbZone.RIGHT_LEG -> ArmorSlot.LEGS
            }
            val primary = wornStatsForSlot(armorSlot, slots)
            return when {
                zone.isArm -> {
                    val base = wornStatsForSlot(ArmorSlot.BASE_TORSO, slots)
                    val outer = wornStatsForSlot(ArmorSlot.OUTER_TORSO, slots)
                    val hands = wornStatsForSlot(ArmorSlot.HANDS, slots)
                    ThermalClothingStats(
                        warmthC = (primary.warmthC + base.warmthC + outer.warmthC) * 0.55f + hands.warmthC * 0.70f,
                        waterResistance = maxOf(primary.waterResistance * 0.85f, outer.waterResistance * 0.90f, hands.waterResistance * 0.65f),
                        breathability = primary.breathability,
                    )
                }
                zone.isLeg -> {
                    val boots = wornStatsForSlot(ArmorSlot.BOOTS, slots)
                    ThermalClothingStats(
                        warmthC = primary.warmthC + boots.warmthC * 0.55f,
                        waterResistance = (primary.waterResistance * 0.7f + boots.waterResistance * 0.3f).coerceIn(0f, 0.95f),
                        breathability = ((primary.breathability + boots.breathability) * 0.5f).coerceIn(0.25f, 1f),
                    )
                }
                zone == LimbZone.TORSO -> {
                    val base = wornStatsForSlot(ArmorSlot.BASE_TORSO, slots)
                    val outer = wornStatsForSlot(ArmorSlot.OUTER_TORSO, slots)
                    val pack = wornStatsForSlot(ArmorSlot.BACK, slots)
                    ThermalClothingStats(
                        warmthC = primary.warmthC + base.warmthC + outer.warmthC + pack.warmthC,
                        waterResistance = maxOf(primary.waterResistance, outer.waterResistance, pack.waterResistance * 0.65f),
                        breathability = (minOf(primary.breathability, outer.breathability) * 0.9f).coerceIn(0.25f, 1f),
                    )
                }
                else -> primary
            }
        }
    }
}

data class ThermalClothingStats(
    val warmthC: Float = 0f,
    val waterResistance: Float = 0f,
    val breathability: Float = 1f,
)
