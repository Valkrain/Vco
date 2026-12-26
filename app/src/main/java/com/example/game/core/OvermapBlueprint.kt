package com.example.game.core

import kotlin.math.abs

/**
 * Overmap Z-tiers displayed on the Tactical Overmap & tracked independently for exploration/scouting.
 * Aligned 1:1 with [CddaDistrictGenerator.GRID_PERIOD] (28x28 block sectors).
 */
enum class OvermapZTier(val label: String, val layerIndex: Int) {
    SURFACE("Surface (Z0)", 0),
    SHALLOW_SUB("Sewers & Metro (Z-1)", 1),
    DEEP_SUB("Bunkers & Labs (Z-2)", 2);

    companion object {
        fun forPlayerY(playerY: Float): OvermapZTier = when {
            playerY <= -15.5f -> DEEP_SUB
            playerY < -0.5f -> SHALLOW_SUB
            else -> SURFACE
        }
    }
}

enum class OvermapSpecialKind(val shortCode: String, val displayName: String) {
    NONE("", "District"),
    APARTMENT_TOWER("APT", "Apartment Tower"),
    HOSPITAL("HSP", "Field Hospital"),
    RADIO_TOWER("RAD", "Radio Tower"),
    SUBWAY_STATION("SUB", "Subway Station"),
    MILITARY_BUNKER("BNK", "Military Bunker"),
    SCIENCE_LAB("LAB", "Science Lab"),
    BRIDGE("BRG", "River Bridge");
}

data class OvermapTile(
    val omX: Int,
    val omZ: Int,
    val district: UrbanDistrict,
    val special: OvermapSpecialKind,
    val hasNorthRoad: Boolean,
    val hasWestRoad: Boolean,
    val hasRiver: Boolean,
    val hasBasement: Boolean,
    val sewerMask: Int,
    val hasManhole: Boolean,
    val subwayMask: Int,
    val isSubwayStation: Boolean,
    val surfaceFloors: Int,
) {
    val hasAnySubsurface: Boolean
        get() = hasBasement || sewerMask != 0 || subwayMask != 0 ||
            special == OvermapSpecialKind.MILITARY_BUNKER ||
            special == OvermapSpecialKind.SCIENCE_LAB

    val worldCenterX: Int get() = OvermapBlueprint.tileCenterWorldX(omX)
    val worldCenterZ: Int get() = OvermapBlueprint.tileCenterWorldZ(omZ)
}

/**
 * Deterministic, stateless CDDA Overmap blueprint aligned 1:1 with [CddaDistrictGenerator.GRID_PERIOD] (28x28 blocks).
 * Controls surface landmark upgrades (high-rises, hospitals, radio towers) and multi-tier underground networks:
 * - Basements (Y = -4..-1)
 * - Storm Sewers + street manholes (Y = -9..-5)
 * - Subway Metro corridors + Stations every 4-6 tiles (Y = -15..-10)
 * - Military Bunkers (Y = -24..-16, 1-2 per 16x16 macro-region)
 * - Deep Multi-Tier Science Labs (Y = -39..-16, <= 1 per 16x16 macro-region, <0.5%)
 */
object OvermapBlueprint {
    const val SECTOR_SIZE = CddaDistrictGenerator.GRID_PERIOD // 28
    const val MACRO_REGION_SIZE = 16
    const val METRO_LINE_SPACING = 8
    const val STATION_INTERVAL = 5

    // Cardinal bitmask constants (shared by sewerMask and subwayMask)
    const val DIR_NORTH = 1 // -Z
    const val DIR_EAST = 2  // +X
    const val DIR_SOUTH = 4 // +Z
    const val DIR_WEST = 8  // -X

    private data class MacroCacheKey(val seed: Long, val regX: Int, val regZ: Int)

    private data class MacroPoiMap(
        val scienceLabKey: Long?,
        val bunkerKeys: Set<Long>,
        val hospitalKeys: Set<Long>,
        val radioTowerKeys: Set<Long>,
    )

    private const val MAX_CACHE_ENTRIES = 64
    private val macroCache = object : LinkedHashMap<MacroCacheKey, MacroPoiMap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MacroCacheKey, MacroPoiMap>?): Boolean =
            size > MAX_CACHE_ENTRIES
    }

    fun worldToOvermapX(wx: Int): Int = CddaDistrictGenerator.cellCoord(wx)
    fun worldToOvermapZ(wz: Int): Int = CddaDistrictGenerator.cellCoord(wz)

    fun tileOriginX(omX: Int): Int = omX * SECTOR_SIZE
    fun tileOriginZ(omZ: Int): Int = omZ * SECTOR_SIZE

    fun tileCenterWorldX(omX: Int): Int = omX * SECTOR_SIZE + SECTOR_SIZE / 2
    fun tileCenterWorldZ(omZ: Int): Int = omZ * SECTOR_SIZE + SECTOR_SIZE / 2

    fun lotMinX(omX: Int): Int = omX * SECTOR_SIZE + CddaDistrictGenerator.ROAD_HALF + 3
    fun lotMaxX(omX: Int): Int = (omX + 1) * SECTOR_SIZE - CddaDistrictGenerator.ROAD_HALF - 4
    fun lotMinZ(omZ: Int): Int = omZ * SECTOR_SIZE + CddaDistrictGenerator.ROAD_HALF + 3
    fun lotMaxZ(omZ: Int): Int = (omZ + 1) * SECTOR_SIZE - CddaDistrictGenerator.ROAD_HALF - 4

    /** Sidewalk-shoulder manhole world coordinates when [OvermapTile.hasManhole] is true (never on asphalt). */
    fun manholeWorldPos(omX: Int, omZ: Int): Pair<Int, Int> {
        val sx = omX * SECTOR_SIZE + CddaDistrictGenerator.ROAD_HALF + 1 // +4 sidewalk shoulder
        val sz = omZ * SECTOR_SIZE + 13
        return sx to sz
    }

    fun isTileDryForStructure(worldSeed: Long, omX: Int, omZ: Int): Boolean {
        val lMinX = lotMinX(omX)
        val lMaxX = lotMaxX(omX)
        val lMinZ = lotMinZ(omZ)
        val lMaxZ = lotMaxZ(omZ)
        val midX = (lMinX + lMaxX) / 2
        val midZ = (lMinZ + lMaxZ) / 2
        val pts = arrayOf(
            midX to midZ,
            lMinX to lMinZ,
            lMaxX to lMinZ,
            lMinX to lMaxZ,
            lMaxX to lMaxZ,
        )
        for ((x, z) in pts) {
            if (CddaDistrictGenerator.riverDistanceAt(worldSeed, x, z) < 0.020f) return false
            if (CddaDistrictGenerator.waterBasinDepthAt(worldSeed, x, z) < 0) return false
            val dist = CddaDistrictGenerator.districtAt(worldSeed, x, z)
            if (dist.isWild && dist != UrbanDistrict.SWAMP && CddaDistrictGenerator.surfaceYAt(worldSeed, x, z) > 0) {
                return false
            }
        }
        return true
    }

    private fun metroLinesAt(omX: Int, omZ: Int): Int {
        var mask = 0
        val onNsTrunk = CddaDistrictGenerator.floorMod(omX, METRO_LINE_SPACING) == 0
        val onEwTrunk = CddaDistrictGenerator.floorMod(omZ, METRO_LINE_SPACING) == 0
        if (onNsTrunk) mask = mask or DIR_NORTH or DIR_SOUTH
        if (onEwTrunk) mask = mask or DIR_EAST or DIR_WEST
        return mask
    }

    private fun isSubwayStationSlot(worldSeed: Long, omX: Int, omZ: Int): Boolean {
        val onNs = CddaDistrictGenerator.floorMod(omX, METRO_LINE_SPACING) == 0
        val onEw = CddaDistrictGenerator.floorMod(omZ, METRO_LINE_SPACING) == 0
        if (!onNs && !onEw) return false
        val intervalHit = (onNs && onEw) ||
            (onNs && CddaDistrictGenerator.floorMod(omZ, STATION_INTERVAL) == 0) ||
            (onEw && CddaDistrictGenerator.floorMod(omX, STATION_INTERVAL) == 0)
        if (!intervalHit) return false
        return isTileDryForStructure(worldSeed, omX, omZ)
    }

    private fun packOmKey(omX: Int, omZ: Int): Long = WorldGrid.packColumnKey(omX, omZ)

    private fun macroPoiFor(worldSeed: Long, omX: Int, omZ: Int): MacroPoiMap {
        val regX = CddaDistrictGenerator.floorDiv(omX, MACRO_REGION_SIZE)
        val regZ = CddaDistrictGenerator.floorDiv(omZ, MACRO_REGION_SIZE)
        val key = MacroCacheKey(worldSeed, regX, regZ)
        synchronized(macroCache) {
            macroCache[key]?.let { return it }
        }
        val computed = computeMacroPoiMap(worldSeed, regX, regZ)
        synchronized(macroCache) {
            macroCache[key] = computed
        }
        return computed
    }

    private fun computeMacroPoiMap(worldSeed: Long, regX: Int, regZ: Int): MacroPoiMap {
        val baseX = regX * MACRO_REGION_SIZE
        val baseZ = regZ * MACRO_REGION_SIZE

        data class Slot(val omX: Int, val omZ: Int, val key: Long, val district: UrbanDistrict, val score: Float)
        val drySlots = ArrayList<Slot>(MACRO_REGION_SIZE * MACRO_REGION_SIZE)

        for (dz in 0 until MACRO_REGION_SIZE) {
            for (dx in 0 until MACRO_REGION_SIZE) {
                val ox = baseX + dx
                val oz = baseZ + dz
                // Never overlap a Subway Station lot
                if (isSubwayStationSlot(worldSeed, ox, oz)) continue
                if (!isTileDryForStructure(worldSeed, ox, oz)) continue
                val dist = CddaDistrictGenerator.districtAt(worldSeed, tileCenterWorldX(ox), tileCenterWorldZ(oz))
                val s = CddaDistrictGenerator.hash01(worldSeed xor 0x51A8L, ox, oz, 73)
                drySlots.add(Slot(ox, oz, packOmKey(ox, oz), dist, s))
            }
        }

        // 1) Science Lab: strictly <= 1 per 16x16 macro-region (< 0.5%)
        val labSlot = drySlots.maxByOrNull { slot ->
            val biomeBonus = when (slot.district) {
                UrbanDistrict.DERELICT, UrbanDistrict.INDUSTRIAL -> 2.0f
                UrbanDistrict.FOREST, UrbanDistrict.FIELD -> 1.2f
                else -> 0.2f
            }
            slot.score + biomeBonus
        }
        val labKey = labSlot?.key

        // 2) Military Bunkers: 1-2 per 16x16 macro-region (excluding labKey)
        val bunkerKeys = LinkedHashSet<Long>()
        val targetBunkers = if (CddaDistrictGenerator.hash01(worldSeed xor 0x7B3EL, regX, regZ, 19) > 0.35f) 2 else 1
        drySlots.asSequence()
            .filter { it.key != labKey }
            .sortedByDescending { slot ->
                val pref = when (slot.district) {
                    UrbanDistrict.DERELICT, UrbanDistrict.FIELD, UrbanDistrict.RANCH, UrbanDistrict.FOREST -> 1.5f
                    UrbanDistrict.INDUSTRIAL -> 1.0f
                    else -> 0.1f
                }
                CddaDistrictGenerator.hash01(worldSeed xor 0x9E37L, slot.omX, slot.omZ, 41) + pref
            }
            .take(targetBunkers)
            .forEach { bunkerKeys.add(it.key) }

        // 3) Field Hospitals: up to 2 per 16x16 macro-region in Social/Commercial
        val hospitalKeys = LinkedHashSet<Long>()
        drySlots.asSequence()
            .filter { it.key != labKey && it.key !in bunkerKeys && (it.district == UrbanDistrict.SOCIAL || it.district == UrbanDistrict.COMMERCIAL) }
            .sortedByDescending { CddaDistrictGenerator.hash01(worldSeed xor 0x3317L, it.omX, it.omZ, 61) }
            .take(2)
            .forEach { hospitalKeys.add(it.key) }

        // 4) Radio Towers: 2-3 per 16x16 macro-region on clearings/hills/edges
        val radioKeys = LinkedHashSet<Long>()
        drySlots.asSequence()
            .filter { it.key != labKey && it.key !in bunkerKeys && it.key !in hospitalKeys }
            .filter { it.district == UrbanDistrict.FIELD || it.district == UrbanDistrict.FOREST || it.district == UrbanDistrict.WOODS || it.district == UrbanDistrict.DERELICT || it.district == UrbanDistrict.INDUSTRIAL }
            .sortedByDescending { CddaDistrictGenerator.hash01(worldSeed xor 0x8F4DL, it.omX, it.omZ, 83) }
            .take(3)
            .forEach { radioKeys.add(it.key) }

        return MacroPoiMap(
            scienceLabKey = labKey,
            bunkerKeys = bunkerKeys,
            hospitalKeys = hospitalKeys,
            radioTowerKeys = radioKeys,
        )
    }

    fun tileAtWorld(worldSeed: Long, wx: Int, wz: Int): OvermapTile =
        tileAt(worldSeed, worldToOvermapX(wx), worldToOvermapZ(wz))

    fun tileAt(worldSeed: Long, omX: Int, omZ: Int): OvermapTile {
        val midX = tileCenterWorldX(omX)
        val midZ = tileCenterWorldZ(omZ)
        val district = CddaDistrictGenerator.districtAt(worldSeed, midX, midZ)
        val hasWestRoad = CddaDistrictGenerator.hasVerticalRoadEdge(worldSeed, omX, omZ)
        val hasNorthRoad = CddaDistrictGenerator.hasHorizontalRoadEdge(worldSeed, omX, omZ)

        var riverHit = CddaDistrictGenerator.isRiverAt(worldSeed, midX, midZ)
        if (!riverHit) {
            val lMinX = lotMinX(omX)
            val lMaxX = lotMaxX(omX)
            val lMinZ = lotMinZ(omZ)
            val lMaxZ = lotMaxZ(omZ)
            riverHit = CddaDistrictGenerator.isRiverAt(worldSeed, lMinX, lMinZ) ||
                CddaDistrictGenerator.isRiverAt(worldSeed, lMaxX, lMaxZ)
        }

        val metroMask = metroLinesAt(omX, omZ)
        val station = isSubwayStationSlot(worldSeed, omX, omZ)
        val key = packOmKey(omX, omZ)
        val macroPoi = macroPoiFor(worldSeed, omX, omZ)

        // Urban Storm Sewers run along continuous even avenues (omX % 2 == 0 or omZ % 2 == 0) in urban districts
        var sewerMask = 0
        if (district.isUrban) {
            if (CddaDistrictGenerator.floorMod(omX, 2) == 0) sewerMask = sewerMask or DIR_NORTH or DIR_SOUTH
            if (CddaDistrictGenerator.floorMod(omZ, 2) == 0) sewerMask = sewerMask or DIR_EAST or DIR_WEST
        }
        val manhole = if (sewerMask != 0 && CddaDistrictGenerator.floorMod(omX + omZ, 2) == 0) {
            val (mx, mz) = manholeWorldPos(omX, omZ)
            CddaDistrictGenerator.riverDistanceAt(worldSeed, mx, mz) >= 0.020f &&
                CddaDistrictGenerator.waterBasinDepthAt(worldSeed, mx, mz) >= 0 &&
                !CddaDistrictGenerator.isRoadAt(worldSeed, mx, mz)
        } else {
            false
        }

        val isDry = isTileDryForStructure(worldSeed, omX, omZ)
        val apartmentRoll = CddaDistrictGenerator.hash01(worldSeed xor 0x4E11L, omX, omZ, 19)
        val hasRoadBridge = riverHit && (hasWestRoad || hasNorthRoad)

        val special = when {
            station -> OvermapSpecialKind.SUBWAY_STATION
            key == macroPoi.scienceLabKey -> OvermapSpecialKind.SCIENCE_LAB
            key in macroPoi.bunkerKeys -> OvermapSpecialKind.MILITARY_BUNKER
            key in macroPoi.hospitalKeys -> OvermapSpecialKind.HOSPITAL
            key in macroPoi.radioTowerKeys -> OvermapSpecialKind.RADIO_TOWER
            hasRoadBridge -> OvermapSpecialKind.BRIDGE
            isDry && (district == UrbanDistrict.RESIDENTIAL || district == UrbanDistrict.COMMERCIAL) && apartmentRoll > 0.70f ->
                OvermapSpecialKind.APARTMENT_TOWER
            else -> OvermapSpecialKind.NONE
        }

        val surfaceFloors = when (special) {
            OvermapSpecialKind.APARTMENT_TOWER -> 4 + (abs((apartmentRoll * 100f).toInt()) % 3) // 4..6 floors
            OvermapSpecialKind.HOSPITAL -> 4
            OvermapSpecialKind.RADIO_TOWER -> 8
            OvermapSpecialKind.MILITARY_BUNKER, OvermapSpecialKind.SCIENCE_LAB, OvermapSpecialKind.SUBWAY_STATION -> 1
            else -> if (!isDry || !district.isUrban) 1 else when (district) {
                UrbanDistrict.COMMERCIAL -> 2
                UrbanDistrict.RESIDENTIAL -> 2
                else -> 1
            }
        }

        val basementRoll = CddaDistrictGenerator.hash01(worldSeed xor 0xB5E1L, omX, omZ, 37)
        val hasBasement = isDry &&
            special != OvermapSpecialKind.SUBWAY_STATION &&
            special != OvermapSpecialKind.MILITARY_BUNKER &&
            special != OvermapSpecialKind.SCIENCE_LAB &&
            special != OvermapSpecialKind.RADIO_TOWER &&
            special != OvermapSpecialKind.BRIDGE &&
            (special == OvermapSpecialKind.APARTMENT_TOWER ||
                special == OvermapSpecialKind.HOSPITAL ||
                (district.isUrban && district != UrbanDistrict.DERELICT && basementRoll > 0.50f))

        return OvermapTile(
            omX = omX,
            omZ = omZ,
            district = district,
            special = special,
            hasNorthRoad = hasNorthRoad,
            hasWestRoad = hasWestRoad,
            hasRiver = riverHit,
            hasBasement = hasBasement,
            sewerMask = sewerMask,
            hasManhole = manhole,
            subwayMask = metroMask,
            isSubwayStation = station,
            surfaceFloors = surfaceFloors,
        )
    }

    /** Convenience scan helper for tests & map items: finds all [OvermapTile]s in `[centerOmX-r..centerOmX+r]`. */
    fun scanRegion(worldSeed: Long, centerOmX: Int, centerOmZ: Int, radiusTiles: Int): List<OvermapTile> {
        val out = ArrayList<OvermapTile>((radiusTiles * 2 + 1) * (radiusTiles * 2 + 1))
        for (oz in (centerOmZ - radiusTiles)..(centerOmZ + radiusTiles)) {
            for (ox in (centerOmX - radiusTiles)..(centerOmX + radiusTiles)) {
                out.add(tileAt(worldSeed, ox, oz))
            }
        }
        return out
    }
}
