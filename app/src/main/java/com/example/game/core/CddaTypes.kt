package com.example.game.core

/** Dedicated lower-page tile IDs (256..275) inside the 16x32 (1024x2048) cel-shaded atlas for CDDA urban blocks. */
object CddaTileId {
    const val ASPHALT = 256
    const val ASPHALT_STRIPE = 257
    const val SIDEWALK = 258
    const val BRICK_WALL = 259
    const val DRYWALL = 260
    const val CORRUGATED_STEEL = 261
    const val CINDER_BLOCK = 262
    const val PLYWOOD_BOARD = 263
    const val CRACKED_GLASS = 264
    const val INDUSTRIAL_FLOOR = 265
    const val DEAD_TURF = 266
    const val RUBBLE = 267
    const val AWNING = 268
    const val CHAINLINK = 269
    const val CRATE_SIDE = 270
    const val LOCKER_FRONT = 271
    const val SHELF_FRONT = 272
    const val TOOLBIN_FRONT = 273
    const val BENCH_WOOD = 274
    const val STREET_CURB = 275
    const val FIRST = 256
    const val LAST = 275
}

/** Content scope separates fantasy Skyblock/Survival content from grounded CDDA urban content. */
enum class ContentScope {
    SHARED,
    FANTASY,
    CDDA;

    fun visibleIn(mode: WorldMode): Boolean = when (this) {
        SHARED -> true
        FANTASY -> mode != WorldMode.TIME_FREEZE_DEBUG
        CDDA -> mode == WorldMode.TIME_FREEZE_DEBUG
    }
}

/** Urban biome/district zones generated dynamically as the player explores the CDDA world. */
enum class UrbanDistrict(val label: String, val accentHex: Long) {
    RESIDENTIAL("RESIDENTIAL", 0xFF86A789),
    INDUSTRIAL("INDUSTRIAL", 0xFFD4A34A),
    COMMERCIAL("COMMERCIAL", 0xFF56B4D3),
    SOCIAL("SOCIAL", 0xFFC2955B),
    DERELICT("DERELICT", 0xFF94A3B8),
}
