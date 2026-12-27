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
    const val FARM_LOAM = 276
    const val CROP_ROW = 277
    const val PASTURE_TURF = 278
    const val SWAMP_MUD = 279
    const val SWAMP_REEDS = 280
    const val BARN_PLANK = 281
    const val BRIDGE_DECK = 282
    const val FORAGE_BUSH_FULL = 283
    const val FORAGE_BUSH_BARE = 284
    const val WILD_GRASS_TUFT = 285
    const val SECURITY_SAFE = 286
    const val REINFORCED_FRAME = 287
    const val SNARE_TRAP = 288
    const val CAMPFIRE = 289
    const val COMPUTER_TERMINAL = 290
    const val COMPUTER_TERMINAL_HACKED = 291
    const val FORAGE_BUSH_FULL_1 = 292
    const val FORAGE_BUSH_FULL_2 = 293
    const val FORAGE_BUSH_FULL_3 = 294
    const val FORAGE_BUSH_BARE_1 = 295
    const val FORAGE_BUSH_BARE_2 = 296
    const val FORAGE_BUSH_BARE_3 = 297
    const val RUBBLE_PILE_0 = 298
    const val RUBBLE_PILE_1 = 299
    const val RUBBLE_PILE_2 = 300
    const val RUBBLE_PILE_3 = 301
    const val CANVAS_COT_TOP = 302
    const val CANVAS_COT_SIDE = 303
    const val STORAGE_CRATE = 304
    const val WOODEN_TABLE = 305
    const val WOOD_STOVE_SIDE = 306
    const val WOOD_STOVE_FRONT = 307
    const val BUILT_LOCKER_FRONT = 308
    const val CDDA_BOOKSHELF_FRONT = 309
    const val WORKBENCH_TOP = 310
    const val WORKBENCH_SIDE = 311
    const val REINFORCED_DOOR = 312
    const val SPIKE_TRAP = 313
    const val SANDBAG_WALL = 314
    const val CONCRETE_BRICK = 315
    const val SUBWAY_RAIL_TOP = 316
    const val THIRD_RAIL_TOP = 317
    const val MANHOLE_HATCH = 318
    const val EMERGENCY_LIGHT_RED = 319
    const val LAB_FLUORESCENT = 320
    const val CHEMICAL_SPILL = 321
    const val MURKY_SLUDGE = 322
    const val METAL_GRATE = 323
    const val BUNKER_DOOR = 324
    const val GLOWSTICK_TORCH = 325
    const val CURTAIN_WINDOW = 326
    // Tier 3B Traps, Barricade, Power Grid & Autodoc (327..338)
    const val BEAR_TRAP = 327
    const val NAILBOARD_TRAP = 328
    const val CALTROPS = 329
    const val TRIPWIRE_ALARM = 330
    const val REINFORCED_BARRICADE = 331
    const val SOLAR_PANEL = 332
    const val BATTERY_BANK = 333
    const val FUEL_GENERATOR = 334
    const val POWERED_WORKLIGHT = 335
    const val POWERED_MINIFRIDGE = 336
    const val CHARGING_STATION = 337
    const val AUTODOC_RIG = 338
    // v4 Preservation & Fire Debris (339..341)
    const val RAIN_FUNNEL = 339
    const val SMOKING_RACK = 340
    const val ASH_DEBRIS = 341
    // v5 Butchery Station (342)
    const val BUTCHER_RACK = 342
    const val FIRST = 256
    const val LAST = 342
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

/** Urban, rural, and wild biome/district zones generated dynamically as the player explores the CDDA world. */
enum class UrbanDistrict(val label: String, val accentHex: Long) {
    RESIDENTIAL("RESIDENTIAL", 0xFF86A789),
    INDUSTRIAL("INDUSTRIAL", 0xFFD4A34A),
    COMMERCIAL("COMMERCIAL", 0xFF56B4D3),
    SOCIAL("SOCIAL", 0xFFC2955B),
    DERELICT("DERELICT", 0xFF94A3B8),
    FARM("FARM", 0xFFC99A4E),
    FIELD("FIELD", 0xFFB5B25C),
    RANCH("RANCH", 0xFFB07D56),
    WOODS("WOODS", 0xFF5E8C61),
    FOREST("FOREST", 0xFF3F6B4E),
    SWAMP("SWAMP", 0xFF5C6F5B);

    val isUrban: Boolean
        get() = this == RESIDENTIAL || this == INDUSTRIAL || this == COMMERCIAL || this == SOCIAL || this == DERELICT

    val isRural: Boolean
        get() = this == FARM || this == FIELD || this == RANCH

    val isWild: Boolean
        get() = this == WOODS || this == FOREST || this == SWAMP
}
