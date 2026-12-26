package com.example.game.core

import kotlin.math.floor

enum class OvermapVisibility(val code: Char) {
    UNKNOWN('U'),
    SCOUTED('S'),
    VISITED('V');

    companion object {
        fun fromCode(ch: Char): OvermapVisibility = when (ch) {
            'V' -> VISITED
            'S' -> SCOUTED
            else -> UNKNOWN
        }
    }
}

data class OvermapSectorKey(
    val omX: Int,
    val omZ: Int,
    val zTier: OvermapZTier,
)

data class OvermapNote(
    val omX: Int,
    val omZ: Int,
    val zTier: OvermapZTier,
    val label: String,
    val accentHex: Long = 0xFFF59E0B,
)

data class OvermapWaypoint(
    val omX: Int,
    val omZ: Int,
    val zTier: OvermapZTier,
    val label: String,
)

data class OvermapHudSnapshot(
    val currentOmX: Int = 0,
    val currentOmZ: Int = 0,
    val currentZTier: OvermapZTier = OvermapZTier.SURFACE,
    val playerYawDeg: Float = 0f,
    val visibilityBySector: Map<OvermapSectorKey, OvermapVisibility> = emptyMap(),
    val notes: List<OvermapNote> = emptyList(),
    val activeWaypoint: OvermapWaypoint? = null,
    val visitedSurfaceCount: Int = 0,
    val visitedSubsurfaceCount: Int = 0,
)

/**
 * Tracks per-tier Overmap fog-of-war ([OvermapVisibility]), tactical player notes,
 * and an active compass-synced [OvermapWaypoint]. Serializes cleanly into `;OMAP=`.
 */
class OvermapState {
    private val visibilityMap = LinkedHashMap<OvermapSectorKey, OvermapVisibility>()
    private val notesList = ArrayList<OvermapNote>()
    var activeWaypoint: OvermapWaypoint? = null
        private set

    fun clear() {
        visibilityMap.clear()
        notesList.clear()
        activeWaypoint = null
    }

    fun visibilityAt(omX: Int, omZ: Int, zTier: OvermapZTier): OvermapVisibility =
        visibilityMap[OvermapSectorKey(omX, omZ, zTier)] ?: OvermapVisibility.UNKNOWN

    fun markVisited(omX: Int, omZ: Int, zTier: OvermapZTier): Boolean {
        val key = OvermapSectorKey(omX, omZ, zTier)
        val prev = visibilityMap[key] ?: OvermapVisibility.UNKNOWN
        if (prev == OvermapVisibility.VISITED) return false
        visibilityMap[key] = OvermapVisibility.VISITED
        return true
    }

    private fun markScouted(omX: Int, omZ: Int, zTier: OvermapZTier): Boolean {
        val key = OvermapSectorKey(omX, omZ, zTier)
        val prev = visibilityMap[key] ?: OvermapVisibility.UNKNOWN
        if (prev != OvermapVisibility.UNKNOWN) return false
        visibilityMap[key] = OvermapVisibility.SCOUTED
        return true
    }

    /** Scouts a square Chebyshev radius `[center-radius..center+radius]`. Returns newly revealed sectors. */
    fun scoutRadius(omX: Int, omZ: Int, zTier: OvermapZTier, radius: Int): Int {
        val r = radius.coerceIn(0, 24)
        var newlyRevealed = 0
        for (dz in -r..r) {
            for (dx in -r..r) {
                if (markScouted(omX + dx, omZ + dz, zTier)) newlyRevealed++
            }
        }
        return newlyRevealed
    }

    /** Scouts a circular Euclidean radius around `(omX, omZ)`. Returns newly revealed sectors. */
    fun scoutCircle(omX: Int, omZ: Int, zTier: OvermapZTier, radius: Int): Int {
        val r = radius.coerceIn(0, 24)
        val rSq = r * r + 1
        var newlyRevealed = 0
        for (dz in -r..r) {
            for (dx in -r..r) {
                if (dx * dx + dz * dz <= rSq) {
                    if (markScouted(omX + dx, omZ + dz, zTier)) newlyRevealed++
                }
            }
        }
        return newlyRevealed
    }

    /**
     * Scans `[centerOmX-searchRadius..centerOmX+searchRadius]` for matching POIs on [targetTier]
     * and scouts each match plus its 4-cardinal neighbors so landmarks stand out cleanly.
     */
    fun scoutMatchingPois(
        worldSeed: Long,
        centerOmX: Int,
        centerOmZ: Int,
        targetTier: OvermapZTier,
        searchRadius: Int,
        predicate: (OvermapTile) -> Boolean,
    ): List<OvermapTile> {
        val r = searchRadius.coerceIn(1, 32)
        val matched = ArrayList<OvermapTile>()
        for (oz in (centerOmZ - r)..(centerOmZ + r)) {
            for (ox in (centerOmX - r)..(centerOmX + r)) {
                val tile = OvermapBlueprint.tileAt(worldSeed, ox, oz)
                if (predicate(tile)) {
                    matched.add(tile)
                    markScouted(ox, oz, targetTier)
                    markScouted(ox + 1, oz, targetTier)
                    markScouted(ox - 1, oz, targetTier)
                    markScouted(ox, oz + 1, targetTier)
                    markScouted(ox, oz - 1, targetTier)
                }
            }
        }
        return matched
    }

    fun setWaypoint(omX: Int, omZ: Int, zTier: OvermapZTier, label: String) {
        val cleanLabel = sanitizeText(label).ifBlank { "Waypoint ($omX, $omZ)" }
        activeWaypoint = OvermapWaypoint(omX, omZ, zTier, cleanLabel)
    }

    fun clearWaypoint() {
        activeWaypoint = null
    }

    fun addNote(
        omX: Int,
        omZ: Int,
        zTier: OvermapZTier,
        label: String,
        accentHex: Long = 0xFFF59E0B,
    ) {
        val cleanLabel = sanitizeText(label).take(32)
        if (cleanLabel.isBlank()) return
        notesList.removeAll { it.omX == omX && it.omZ == omZ && it.zTier == zTier }
        if (notesList.size >= MAX_NOTES) {
            notesList.removeAt(0)
        }
        notesList.add(OvermapNote(omX, omZ, zTier, cleanLabel, accentHex))
    }

    fun removeNote(omX: Int, omZ: Int, zTier: OvermapZTier): Boolean =
        notesList.removeAll { it.omX == omX && it.omZ == omZ && it.zTier == zTier }

    fun noteAt(omX: Int, omZ: Int, zTier: OvermapZTier): OvermapNote? =
        notesList.find { it.omX == omX && it.omZ == omZ && it.zTier == zTier }

    fun notes(): List<OvermapNote> = notesList.toList()

    fun exploredCount(zTier: OvermapZTier, includeScouted: Boolean = false): Int {
        var count = 0
        for ((k, v) in visibilityMap) {
            if (k.zTier != zTier) continue
            if (v == OvermapVisibility.VISITED || (includeScouted && v == OvermapVisibility.SCOUTED)) {
                count++
            }
        }
        return count
    }

    fun toHudSnapshot(playerX: Float, playerY: Float, playerZ: Float, yawDeg: Float): OvermapHudSnapshot {
        val omX = OvermapBlueprint.worldToOvermapX(floor(playerX).toInt())
        val omZ = OvermapBlueprint.worldToOvermapZ(floor(playerZ).toInt())
        val zTier = OvermapZTier.forPlayerY(playerY)
        var surfVisited = 0
        var subVisited = 0
        for ((k, v) in visibilityMap) {
            if (v == OvermapVisibility.VISITED) {
                if (k.zTier == OvermapZTier.SURFACE) surfVisited++ else subVisited++
            }
        }
        var normYaw = yawDeg % 360f
        if (normYaw < 0f) normYaw += 360f
        return OvermapHudSnapshot(
            currentOmX = omX,
            currentOmZ = omZ,
            currentZTier = zTier,
            playerYawDeg = normYaw,
            visibilityBySector = LinkedHashMap(visibilityMap),
            notes = notesList.toList(),
            activeWaypoint = activeWaypoint,
            visitedSurfaceCount = surfVisited,
            visitedSubsurfaceCount = subVisited,
        )
    }

    fun encode(): String {
        val parts = ArrayList<String>(visibilityMap.size + notesList.size + 1)
        for ((key, vis) in visibilityMap) {
            if (vis == OvermapVisibility.UNKNOWN) continue
            parts.add("v:${key.omX}:${key.omZ}:${key.zTier.layerIndex}:${vis.code}")
        }
        for (note in notesList) {
            val safe = sanitizeToken(note.label)
            if (safe.isBlank()) continue
            parts.add("n:${note.omX}:${note.omZ}:${note.zTier.layerIndex}:${note.accentHex}:$safe")
        }
        activeWaypoint?.let { wp ->
            val safe = sanitizeToken(wp.label)
            parts.add("w:${wp.omX}:${wp.omZ}:${wp.zTier.layerIndex}:$safe")
        }
        return parts.joinToString(",")
    }

    fun decode(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        for (token in raw.split(',')) {
            if (token.isBlank()) continue
            val fields = token.split(':')
            when (fields.firstOrNull()) {
                "v" -> {
                    if (fields.size < 5) continue
                    val omX = fields[1].toIntOrNull() ?: continue
                    val omZ = fields[2].toIntOrNull() ?: continue
                    val tier = tierFromIndex(fields[3].toIntOrNull()) ?: continue
                    val vis = OvermapVisibility.fromCode(fields[4].firstOrNull() ?: 'U')
                    if (vis != OvermapVisibility.UNKNOWN) {
                        visibilityMap[OvermapSectorKey(omX, omZ, tier)] = vis
                    }
                }
                "n" -> {
                    if (fields.size < 6) continue
                    val omX = fields[1].toIntOrNull() ?: continue
                    val omZ = fields[2].toIntOrNull() ?: continue
                    val tier = tierFromIndex(fields[3].toIntOrNull()) ?: continue
                    val accent = fields[4].toLongOrNull() ?: 0xFFF59E0BL
                    val label = unsanitizeToken(fields[5]).take(32)
                    if (label.isNotBlank()) {
                        addNote(omX, omZ, tier, label, accent)
                    }
                }
                "w" -> {
                    if (fields.size < 5) continue
                    val omX = fields[1].toIntOrNull() ?: continue
                    val omZ = fields[2].toIntOrNull() ?: continue
                    val tier = tierFromIndex(fields[3].toIntOrNull()) ?: continue
                    val label = unsanitizeToken(fields[4]).ifBlank { "Waypoint ($omX, $omZ)" }
                    activeWaypoint = OvermapWaypoint(omX, omZ, tier, label)
                }
            }
        }
    }

    companion object {
        private const val MAX_NOTES = 64

        private fun tierFromIndex(idx: Int?): OvermapZTier? =
            OvermapZTier.entries.find { it.layerIndex == idx }

        private fun sanitizeText(s: String): String =
            s.replace(';', ' ')
                .replace('\n', ' ')
                .replace('\r', ' ')
                .trim()

        private fun sanitizeToken(s: String): String =
            sanitizeText(s)
                .replace('%', ' ')
                .replace(',', ' ')
                .replace(':', ' ')
                .trim()

        private fun unsanitizeToken(s: String): String = s.trim()
    }
}
