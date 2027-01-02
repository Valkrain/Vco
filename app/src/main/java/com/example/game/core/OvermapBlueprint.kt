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

enum class OvermapSpecialKind(
    val shortCode: String,
    val displayName: String,
    val hazardTag: String? = null,
) {
    NONE("", "District"),
    APARTMENT_TOWER("APT", "Apartment Tower"),
    HOSPITAL("HSP", "Field Hospital"),
    RADIO_TOWER("RAD", "Radio Tower"),
    SUBWAY_STATION("SUB", "Subway Station"),
    MILITARY_BUNKER("BNK", "Military Bunker", "Radiation / Security"),
    SCIENCE_LAB("LAB", "Science Lab", "Radiation / Biohazard"),
    BRIDGE("BRG", "River Bridge"),
    // Tier 4 Item 21 — Expanded Overmap POIs
    POLICE_STATION("POL", "Police Station", "Security / Locks"),
    FIRE_STATION("FIR", "Fire Station"),
    PHARMACY("PHM", "Pharmacy"),
    GUN_STORE("GUN", "Gun Store", "Security / Locks"),
    HARDWARE_STORE("HDW", "Hardware Store"),
    LIBRARY("LIB", "Library"),
    SCHOOL("SCH", "School"),
    CHURCH("CHR", "Church"),
    SHOPPING_MALL("MAL", "Shopping Mall"),
    PRISON("PRS", "Prison", "High Security / Alarms"),
    MINE("MIN", "Mine", "Deep Shaft / Cave-In"),
    LANDFILL("LND", "Landfill", "Toxic Leachate / Miasma"),
    NUCLEAR_PLANT("NUC", "Nuclear Plant", "Severe Radiation");

    val isCompoundPoi: Boolean
        get() = when (this) {
            POLICE_STATION, FIRE_STATION, PHARMACY, GUN_STORE, HARDWARE_STORE,
            LIBRARY, SCHOOL, CHURCH, SHOPPING_MALL, PRISON, MINE, LANDFILL, NUCLEAR_PLANT -> true
            else -> false
        }
}

/**
 * Deterministic multi-lot compound footprint anchored at ([anchorOmX], [anchorOmZ]) spanning
 * ([spanX] x [spanZ]) overmap tiles. Internal streets strictly inside this rectangle are
 * suppressed so large buildings merge seamlessly across blocks.
 */
data class PoiCompound(
    val anchorOmX: Int,
    val anchorOmZ: Int,
    val spanX: Int,
    val spanZ: Int,
    val special: OvermapSpecialKind,
    val rotation: Int = 0,
    val shapeVariant: Int = 0,
) {
    val maxOmX: Int get() = anchorOmX + spanX - 1
    val maxOmZ: Int get() = anchorOmZ + spanZ - 1
    val spanLabel: String get() = "${spanX}×${spanZ}"

    fun isAnchor(omX: Int, omZ: Int): Boolean = omX == anchorOmX && omZ == anchorOmZ
    fun contains(omX: Int, omZ: Int): Boolean = omX in anchorOmX..maxOmX && omZ in anchorOmZ..maxOmZ

    /** Visual center tile for displaying a single merged overmap label without repeating per tile. */
    val labelOmX: Int get() = anchorOmX + (spanX - 1) / 2
    val labelOmZ: Int get() = anchorOmZ + (spanZ - 1) / 2

    val worldLotMinX: Int get() = OvermapBlueprint.lotMinX(anchorOmX)
    val worldLotMaxX: Int get() = OvermapBlueprint.lotMaxX(maxOmX)
    val worldLotMinZ: Int get() = OvermapBlueprint.lotMinZ(anchorOmZ)
    val worldLotMaxZ: Int get() = OvermapBlueprint.lotMaxZ(maxOmZ)

    val anchorKey: Long get() = WorldGrid.packColumnKey(anchorOmX, anchorOmZ)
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
    val compound: PoiCompound? = null,
) {
    val hasAnySubsurface: Boolean
        get() = hasBasement || sewerMask != 0 || subwayMask != 0 ||
            special == OvermapSpecialKind.MILITARY_BUNKER ||
            special == OvermapSpecialKind.SCIENCE_LAB ||
            special == OvermapSpecialKind.MINE ||
            special == OvermapSpecialKind.NUCLEAR_PLANT

    val worldCenterX: Int get() = OvermapBlueprint.tileCenterWorldX(omX)
    val worldCenterZ: Int get() = OvermapBlueprint.tileCenterWorldZ(omZ)
}

/**
 * Deterministic, stateless CDDA Overmap blueprint aligned 1:1 with [CddaDistrictGenerator.GRID_PERIOD] (28x28 blocks).
 * Controls surface landmark upgrades, multi-lot POI compounds (1x1 up to 3x3), and multi-tier underground networks:
 * - Basements (Y = -4..-1)
 * - Storm Sewers + street manholes (Y = -9..-5)
 * - Subway Metro corridors + Stations every 4-6 tiles (Y = -15..-10)
 * - Military Bunkers (Y = -24..-16, 1-2 per 16x16 macro-region)
 * - Deep Multi-Tier Science Labs (Y = -39..-16, <= 1 per 16x16 macro-region, <0.5%)
 * - Mine Multi-Level Shafts (Y = -28..-1 under MINE compounds)
 */
object OvermapBlueprint {
    const val SECTOR_SIZE = CddaDistrictGenerator.GRID_PERIOD // 28
    const val MACRO_REGION_SIZE = 16
    const val METRO_LINE_SPACING = 8
    const val STATION_INTERVAL = 5
    const val MAX_COMPOUND_SPAN = 3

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
        val compoundsByTile: Map<Long, PoiCompound>,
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

    /**
     * Non-recursive dryness check used by macro-region placement and road-edge suppression.
     * Never calls [CddaDistrictGenerator.isRoadAt] or [CddaDistrictGenerator.waterBasinDepthAt],
     * guaranteeing zero cyclic recursion with compound road suppression.
     */
    fun isTileDryNoRoadCheck(worldSeed: Long, omX: Int, omZ: Int): Boolean {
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
            if (CddaDistrictGenerator.rawWaterBasinDepthAt(worldSeed, x, z) < 0) return false
            val dist = CddaDistrictGenerator.districtAt(worldSeed, x, z)
            if (dist.isWild && dist != UrbanDistrict.SWAMP && CddaDistrictGenerator.rawHillHeightAt(worldSeed, x, z) > 0) {
                return false
            }
        }
        return true
    }

    fun isTileDryForStructure(worldSeed: Long, omX: Int, omZ: Int): Boolean =
        isTileDryNoRoadCheck(worldSeed, omX, omZ)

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
        return isTileDryNoRoadCheck(worldSeed, omX, omZ)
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

    /** Fast non-recursive compound lookup for a tile coordinate. */
    fun compoundAt(worldSeed: Long, omX: Int, omZ: Int): PoiCompound? =
        macroPoiFor(worldSeed, omX, omZ).compoundsByTile[packOmKey(omX, omZ)]

    /**
     * True if the N-S grid edge [lineX] along [cellZ] sits strictly between two tiles
     * owned by the SAME [PoiCompound] (so asphalt should be suppressed inside the campus).
     */
    fun isInternalCompoundVerticalEdge(worldSeed: Long, lineX: Int, cellZ: Int): Boolean {
        val left = compoundAt(worldSeed, lineX - 1, cellZ) ?: return false
        val right = compoundAt(worldSeed, lineX, cellZ) ?: return false
        return left.anchorOmX == right.anchorOmX && left.anchorOmZ == right.anchorOmZ
    }

    /**
     * True if the E-W grid edge [lineZ] along [cellX] sits strictly between two tiles
     * owned by the SAME [PoiCompound] (so asphalt should be suppressed inside the campus).
     */
    fun isInternalCompoundHorizontalEdge(worldSeed: Long, cellX: Int, lineZ: Int): Boolean {
        val north = compoundAt(worldSeed, cellX, lineZ - 1) ?: return false
        val south = compoundAt(worldSeed, cellX, lineZ) ?: return false
        return north.anchorOmX == south.anchorOmX && north.anchorOmZ == south.anchorOmZ
    }

    private fun computeMacroPoiMap(worldSeed: Long, regX: Int, regZ: Int): MacroPoiMap {
        val baseX = regX * MACRO_REGION_SIZE
        val baseZ = regZ * MACRO_REGION_SIZE

        data class Slot(val omX: Int, val omZ: Int, val key: Long, val district: UrbanDistrict, val score: Float)
        val drySlots = ArrayList<Slot>(MACRO_REGION_SIZE * MACRO_REGION_SIZE)
        val dryMap = HashMap<Long, Slot>(MACRO_REGION_SIZE * MACRO_REGION_SIZE)

        for (dz in 0 until MACRO_REGION_SIZE) {
            for (dx in 0 until MACRO_REGION_SIZE) {
                val ox = baseX + dx
                val oz = baseZ + dz
                if (isSubwayStationSlot(worldSeed, ox, oz)) continue
                if (!isTileDryNoRoadCheck(worldSeed, ox, oz)) continue
                val dist = CddaDistrictGenerator.districtAt(worldSeed, tileCenterWorldX(ox), tileCenterWorldZ(oz))
                val s = CddaDistrictGenerator.hash01(worldSeed xor 0x51A8L, ox, oz, 73)
                val slot = Slot(ox, oz, packOmKey(ox, oz), dist, s)
                drySlots.add(slot)
                dryMap[slot.key] = slot
            }
        }

        val reserved = HashSet<Long>()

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
        if (labKey != null) reserved.add(labKey)

        // 2) Military Bunkers: 1-2 per 16x16 macro-region
        val bunkerKeys = LinkedHashSet<Long>()
        val targetBunkers = if (CddaDistrictGenerator.hash01(worldSeed xor 0x7B3EL, regX, regZ, 19) > 0.35f) 2 else 1
        drySlots.asSequence()
            .filter { it.key !in reserved }
            .sortedByDescending { slot ->
                val pref = when (slot.district) {
                    UrbanDistrict.DERELICT, UrbanDistrict.FIELD, UrbanDistrict.RANCH, UrbanDistrict.FOREST -> 1.5f
                    UrbanDistrict.INDUSTRIAL -> 1.0f
                    else -> 0.1f
                }
                CddaDistrictGenerator.hash01(worldSeed xor 0x9E37L, slot.omX, slot.omZ, 41) + pref
            }
            .take(targetBunkers)
            .forEach {
                bunkerKeys.add(it.key)
                reserved.add(it.key)
            }

        // 3) Field Hospitals: up to 2 per 16x16 macro-region in Social/Commercial
        val hospitalKeys = LinkedHashSet<Long>()
        drySlots.asSequence()
            .filter { it.key !in reserved && (it.district == UrbanDistrict.SOCIAL || it.district == UrbanDistrict.COMMERCIAL) }
            .sortedByDescending { CddaDistrictGenerator.hash01(worldSeed xor 0x3317L, it.omX, it.omZ, 61) }
            .take(2)
            .forEach {
                hospitalKeys.add(it.key)
                reserved.add(it.key)
            }

        // 4) Radio Towers: 2-3 per 16x16 macro-region on clearings/hills/edges
        val radioKeys = LinkedHashSet<Long>()
        drySlots.asSequence()
            .filter { it.key !in reserved }
            .filter {
                it.district == UrbanDistrict.FIELD || it.district == UrbanDistrict.FOREST ||
                    it.district == UrbanDistrict.WOODS || it.district == UrbanDistrict.DERELICT ||
                    it.district == UrbanDistrict.INDUSTRIAL
            }
            .sortedByDescending { CddaDistrictGenerator.hash01(worldSeed xor 0x8F4DL, it.omX, it.omZ, 83) }
            .take(3)
            .forEach {
                radioKeys.add(it.key)
                reserved.add(it.key)
            }

        // 5) Tier 4 Item 21 Multi-Lot Compounds (strictly inside this 16x16 macro-region so
        //    no cross-region collision can occur and road suppression is always consistent!)
        val compoundsByTile = HashMap<Long, PoiCompound>()

        fun canReserveRect(ax: Int, az: Int, sx: Int, sz: Int): Boolean {
            if (ax < baseX || az < baseZ || ax + sx > baseX + MACRO_REGION_SIZE || az + sz > baseZ + MACRO_REGION_SIZE) {
                return false
            }
            for (dz in 0 until sz) {
                for (dx in 0 until sx) {
                    val k = packOmKey(ax + dx, az + dz)
                    if (k in reserved || k !in dryMap) return false
                }
            }
            return true
        }

        fun placeCompound(
            special: OvermapSpecialKind,
            maxCount: Int,
            spans: List<Pair<Int, Int>>,
            salt: Int,
            districtScore: (UrbanDistrict) -> Float,
            requirePreferred: Boolean = false,
            allowRotation: Boolean = true,
        ) {
            var placed = 0
            val candidates = drySlots.asSequence()
                .filter { it.key !in reserved }
                .map { slot ->
                    val dScore = districtScore(slot.district)
                    val h = CddaDistrictGenerator.hash01(worldSeed xor (salt.toLong() * 0x9E377L), slot.omX, slot.omZ, salt)
                    Triple(slot, dScore, dScore + h)
                }
                .filter { !requirePreferred || it.second > 0.45f }
                .sortedByDescending { it.third }
                .toList()

            for ((slot, _, _) in candidates) {
                if (placed >= maxCount) break
                if (slot.key in reserved) continue
                for ((sx, sz) in spans) {
                    if (canReserveRect(slot.omX, slot.omZ, sx, sz)) {
                        val rotRaw = ((CddaDistrictGenerator.hash01(worldSeed, slot.omX, slot.omZ, salt + 17) * 4f).toInt()) and 3
                        val rot = when {
                            !allowRotation -> 0
                            sx != sz -> if (rotRaw % 2 == 0) 0 else 2
                            else -> rotRaw
                        }
                        val shapeVariant = (CddaDistrictGenerator.hash01(worldSeed, slot.omX, slot.omZ, salt + 31) * 4f).toInt().coerceIn(0, 3)
                        val comp = PoiCompound(
                            anchorOmX = slot.omX,
                            anchorOmZ = slot.omZ,
                            spanX = sx,
                            spanZ = sz,
                            special = special,
                            rotation = rot,
                            shapeVariant = shapeVariant,
                        )
                        for (dz in 0 until sz) {
                            for (dx in 0 until sx) {
                                val k = packOmKey(slot.omX + dx, slot.omZ + dz)
                                reserved.add(k)
                                compoundsByTile[k] = comp
                            }
                        }
                        placed++
                        break
                    }
                }
            }
        }

        // Flagship Beyond-2x2 Campuses (placed first so they claim clean dry blocks)
        placeCompound(
            special = OvermapSpecialKind.SHOPPING_MALL,
            maxCount = 1,
            spans = listOf(3 to 3, 3 to 2, 2 to 3, 2 to 2),
            salt = 211,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.COMMERCIAL -> 2.4f
                    UrbanDistrict.SOCIAL -> 1.6f
                    UrbanDistrict.RESIDENTIAL -> 0.8f
                    else -> 0.1f
                }
            },
        )
        placeCompound(
            special = OvermapSpecialKind.PRISON,
            maxCount = 1,
            spans = listOf(3 to 2, 2 to 3, 2 to 2),
            salt = 223,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.DERELICT -> 2.2f
                    UrbanDistrict.INDUSTRIAL -> 1.9f
                    UrbanDistrict.FIELD, UrbanDistrict.RANCH -> 1.4f
                    else -> 0.15f
                }
            },
        )
        placeCompound(
            special = OvermapSpecialKind.NUCLEAR_PLANT,
            maxCount = 1,
            spans = listOf(3 to 2, 2 to 3, 2 to 2),
            salt = 227,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.INDUSTRIAL -> 2.4f
                    UrbanDistrict.DERELICT -> 1.8f
                    UrbanDistrict.FIELD -> 1.2f
                    else -> 0.1f
                }
            },
        )
        placeCompound(
            special = OvermapSpecialKind.LANDFILL,
            maxCount = 1,
            spans = listOf(3 to 2, 2 to 3, 2 to 2),
            salt = 229,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.DERELICT -> 2.3f
                    UrbanDistrict.INDUSTRIAL -> 1.7f
                    UrbanDistrict.FIELD, UrbanDistrict.SWAMP -> 1.3f
                    else -> 0.05f
                }
            },
        )
        placeCompound(
            special = OvermapSpecialKind.MINE,
            maxCount = 1,
            spans = listOf(2 to 2, 2 to 1),
            salt = 233,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.FOREST, UrbanDistrict.WOODS -> 2.2f
                    UrbanDistrict.INDUSTRIAL -> 1.9f
                    UrbanDistrict.RANCH, UrbanDistrict.FIELD -> 1.5f
                    else -> 0.05f
                }
            },
            allowRotation = false,
        )
        // 2x2 / 2x1 Civic Campus
        placeCompound(
            special = OvermapSpecialKind.SCHOOL,
            maxCount = 2,
            spans = listOf(2 to 2, 2 to 1, 1 to 2),
            salt = 239,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.RESIDENTIAL -> 2.2f
                    UrbanDistrict.SOCIAL -> 2.0f
                    UrbanDistrict.COMMERCIAL -> 1.0f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        // 2x1 / 1x2 / 1x1 Civic & Emergency POIs
        placeCompound(
            special = OvermapSpecialKind.POLICE_STATION,
            maxCount = 2,
            spans = listOf(2 to 1, 1 to 2, 1 to 1),
            salt = 241,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.SOCIAL -> 2.1f
                    UrbanDistrict.COMMERCIAL -> 1.9f
                    UrbanDistrict.RESIDENTIAL -> 0.9f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        placeCompound(
            special = OvermapSpecialKind.FIRE_STATION,
            maxCount = 2,
            spans = listOf(2 to 1, 1 to 2, 1 to 1),
            salt = 251,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.COMMERCIAL -> 2.0f
                    UrbanDistrict.SOCIAL -> 1.8f
                    UrbanDistrict.RESIDENTIAL -> 1.5f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        placeCompound(
            special = OvermapSpecialKind.CHURCH,
            maxCount = 2,
            spans = listOf(2 to 1, 1 to 2, 1 to 1),
            salt = 257,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.RESIDENTIAL -> 2.2f
                    UrbanDistrict.SOCIAL -> 1.9f
                    UrbanDistrict.FARM, UrbanDistrict.RANCH -> 0.8f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        placeCompound(
            special = OvermapSpecialKind.LIBRARY,
            maxCount = 2,
            spans = listOf(2 to 1, 1 to 2, 1 to 1),
            salt = 263,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.SOCIAL -> 2.4f
                    UrbanDistrict.COMMERCIAL -> 1.8f
                    UrbanDistrict.RESIDENTIAL -> 1.0f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        placeCompound(
            special = OvermapSpecialKind.HARDWARE_STORE,
            maxCount = 2,
            spans = listOf(2 to 1, 1 to 2, 1 to 1),
            salt = 269,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.INDUSTRIAL -> 2.2f
                    UrbanDistrict.COMMERCIAL -> 2.0f
                    UrbanDistrict.DERELICT -> 0.9f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        placeCompound(
            special = OvermapSpecialKind.PHARMACY,
            maxCount = 3,
            spans = listOf(1 to 1),
            salt = 271,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.COMMERCIAL -> 2.3f
                    UrbanDistrict.RESIDENTIAL -> 1.6f
                    UrbanDistrict.SOCIAL -> 1.4f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )
        placeCompound(
            special = OvermapSpecialKind.GUN_STORE,
            maxCount = 2,
            spans = listOf(1 to 1),
            salt = 277,
            districtScore = { d ->
                when (d) {
                    UrbanDistrict.COMMERCIAL -> 2.1f
                    UrbanDistrict.INDUSTRIAL -> 1.8f
                    UrbanDistrict.DERELICT -> 1.1f
                    else -> 0.05f
                }
            },
            requirePreferred = true,
        )

        return MacroPoiMap(
            scienceLabKey = labKey,
            bunkerKeys = bunkerKeys,
            hospitalKeys = hospitalKeys,
            radioTowerKeys = radioKeys,
            compoundsByTile = compoundsByTile,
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
        val compound = macroPoi.compoundsByTile[key]

        // Urban Storm Sewers run along continuous even avenues (omX % 2 == 0 or omZ % 2 == 0) in urban districts
        var sewerMask = 0
        if (district.isUrban) {
            if (CddaDistrictGenerator.floorMod(omX, 2) == 0) sewerMask = sewerMask or DIR_NORTH or DIR_SOUTH
            if (CddaDistrictGenerator.floorMod(omZ, 2) == 0) sewerMask = sewerMask or DIR_EAST or DIR_WEST
        }
        val manhole = if (sewerMask != 0 && compound == null && CddaDistrictGenerator.floorMod(omX + omZ, 2) == 0) {
            val (mx, mz) = manholeWorldPos(omX, omZ)
            CddaDistrictGenerator.riverDistanceAt(worldSeed, mx, mz) >= 0.020f &&
                CddaDistrictGenerator.rawWaterBasinDepthAt(worldSeed, mx, mz) >= 0 &&
                !CddaDistrictGenerator.isRoadAt(worldSeed, mx, mz)
        } else {
            false
        }

        val isDry = isTileDryNoRoadCheck(worldSeed, omX, omZ)
        val apartmentRoll = CddaDistrictGenerator.hash01(worldSeed xor 0x4E11L, omX, omZ, 19)
        val hasRoadBridge = riverHit && (hasWestRoad || hasNorthRoad)

        val special = when {
            station -> OvermapSpecialKind.SUBWAY_STATION
            key == macroPoi.scienceLabKey -> OvermapSpecialKind.SCIENCE_LAB
            key in macroPoi.bunkerKeys -> OvermapSpecialKind.MILITARY_BUNKER
            key in macroPoi.hospitalKeys -> OvermapSpecialKind.HOSPITAL
            key in macroPoi.radioTowerKeys -> OvermapSpecialKind.RADIO_TOWER
            compound != null -> compound.special
            hasRoadBridge -> OvermapSpecialKind.BRIDGE
            isDry && (district == UrbanDistrict.RESIDENTIAL || district == UrbanDistrict.COMMERCIAL) && apartmentRoll > 0.70f ->
                OvermapSpecialKind.APARTMENT_TOWER
            else -> OvermapSpecialKind.NONE
        }

        val surfaceFloors = when (special) {
            OvermapSpecialKind.APARTMENT_TOWER -> 4 + (abs((apartmentRoll * 100f).toInt()) % 3) // 4..6 floors
            OvermapSpecialKind.HOSPITAL -> 4
            OvermapSpecialKind.RADIO_TOWER -> 8
            OvermapSpecialKind.SHOPPING_MALL -> 2
            OvermapSpecialKind.SCHOOL -> 2
            OvermapSpecialKind.PRISON -> 2
            OvermapSpecialKind.POLICE_STATION -> 2
            OvermapSpecialKind.FIRE_STATION -> 2
            OvermapSpecialKind.LIBRARY -> 2
            OvermapSpecialKind.CHURCH -> 3
            OvermapSpecialKind.NUCLEAR_PLANT -> 3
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
            special != OvermapSpecialKind.LANDFILL &&
            (special == OvermapSpecialKind.APARTMENT_TOWER ||
                special == OvermapSpecialKind.HOSPITAL ||
                special == OvermapSpecialKind.MINE ||
                special == OvermapSpecialKind.NUCLEAR_PLANT ||
                (compound != null && compound.isAnchor(omX, omZ) &&
                    (special == OvermapSpecialKind.SHOPPING_MALL ||
                        special == OvermapSpecialKind.PRISON ||
                        special == OvermapSpecialKind.POLICE_STATION ||
                        special == OvermapSpecialKind.SCHOOL)) ||
                (compound == null && district.isUrban && district != UrbanDistrict.DERELICT && basementRoll > 0.50f))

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
            compound = compound,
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
