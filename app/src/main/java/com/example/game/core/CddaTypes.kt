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
    // v6 Distinct Zombie Archetype Textures (343..384)
    const val ZOMBIE_SHAMBLER_FACE = 343
    const val ZOMBIE_SHAMBLER_SKIN = 344
    const val ZOMBIE_SHAMBLER_SKIN_PALE = 345
    const val ZOMBIE_SHAMBLER_SHIRT_FLANNEL = 346
    const val ZOMBIE_SHAMBLER_SHIRT_DENIM = 347
    const val ZOMBIE_SHAMBLER_SHIRT_HOODIE = 348
    const val ZOMBIE_SHAMBLER_PANTS = 349
    const val ZOMBIE_SHAMBLER_ACCENT = 350
    const val ZOMBIE_RUNNER_FACE = 351
    const val ZOMBIE_RUNNER_SKIN = 352
    const val ZOMBIE_RUNNER_JERSEY_ORANGE = 353
    const val ZOMBIE_RUNNER_JERSEY_TEAL = 354
    const val ZOMBIE_RUNNER_PANTS = 355
    const val ZOMBIE_RUNNER_ACCENT = 356
    const val ZOMBIE_GRABBER_FACE = 357
    const val ZOMBIE_GRABBER_SKIN = 358
    const val ZOMBIE_GRABBER_VEST = 359
    const val ZOMBIE_GRABBER_PANTS = 360
    const val ZOMBIE_GRABBER_ACCENT = 361
    const val ZOMBIE_BRUTE_FACE = 362
    const val ZOMBIE_BRUTE_SKIN = 363
    const val ZOMBIE_BRUTE_TORSO = 364
    const val ZOMBIE_BRUTE_PANTS = 365
    const val ZOMBIE_BRUTE_ARMOR = 366
    const val ZOMBIE_SPITTER_FACE = 367
    const val ZOMBIE_SPITTER_SKIN = 368
    const val ZOMBIE_SPITTER_TORSO = 369
    const val ZOMBIE_SPITTER_PANTS = 370
    const val ZOMBIE_SPITTER_SAC = 371
    const val ZOMBIE_SHOCKER_FACE = 372
    const val ZOMBIE_SHOCKER_SKIN = 373
    const val ZOMBIE_SHOCKER_TORSO = 374
    const val ZOMBIE_SHOCKER_PANTS = 375
    const val ZOMBIE_SHOCKER_COIL = 376
    const val ZOMBIE_HULK_FACE = 377
    const val ZOMBIE_HULK_SKIN = 378
    const val ZOMBIE_HULK_TORSO = 379
    const val ZOMBIE_HULK_PANTS = 380
    const val ZOMBIE_HULK_ARMOR = 381
    const val ZOMBIE_WOUNDED_FLESH = 382
    const val ZOMBIE_PULPED_REMAINS = 383
    const val ZOMBIE_BONE_SPIKE = 384
    // Water fixtures, fuel infrastructure, blood & brass overlays (385..392)
    const val RAIN_PUDDLE = 385
    const val TOILET_PORCELAIN = 386
    const val SINK_PORCELAIN = 387
    const val FUEL_BARREL_SIDE = 388
    const val FUEL_BARREL_TOP = 389
    const val GAS_PUMP_FRONT = 390
    const val BLOOD_DECAL = 391
    const val BRASS_CASING_DECAL = 392
    // Interior furniture & warm ceiling lamp tiles (393..402)
    const val WOOD_FURNITURE_DARK = 393
    const val SOFA_FABRIC = 394
    const val BED_QUILT = 395
    const val BED_PILLOW = 396
    const val COUNTER_TOP = 397
    const val COUNTER_CABINET = 398
    const val DRESSER_FRONT = 399
    const val BATHTUB_PORCELAIN = 400
    const val DESK_TOP = 401
    const val CEILING_LAMP_GLOW = 402
    // Dedicated Screamer & Smoker zombie textures (403..412)
    const val ZOMBIE_SCREAMER_FACE = 403
    const val ZOMBIE_SCREAMER_SKIN = 404
    const val ZOMBIE_SCREAMER_TORSO = 405
    const val ZOMBIE_SCREAMER_PANTS = 406
    const val ZOMBIE_SCREAMER_THROAT = 407
    const val ZOMBIE_SMOKER_FACE = 408
    const val ZOMBIE_SMOKER_SKIN = 409
    const val ZOMBIE_SMOKER_TORSO = 410
    const val ZOMBIE_SMOKER_PANTS = 411
    const val ZOMBIE_SMOKER_COAL = 412
    // Dedicated Boomer & Necromancer zombie textures (413..422)
    const val ZOMBIE_BOOMER_FACE = 413
    const val ZOMBIE_BOOMER_SKIN = 414
    const val ZOMBIE_BOOMER_TORSO = 415
    const val ZOMBIE_BOOMER_PANTS = 416
    const val ZOMBIE_BOOMER_BILE = 417
    const val ZOMBIE_NECRO_FACE = 418
    const val ZOMBIE_NECRO_SKIN = 419
    const val ZOMBIE_NECRO_ROBE = 420
    const val ZOMBIE_NECRO_SKIRT = 421
    const val ZOMBIE_NECRO_RUNE = 422
    // Dedicated CDDA Wildlife & Cataclysm Rival textures (423..438)
    const val WILD_DEER_FACE = 423
    const val WILD_DEER_COAT = 424
    const val WILD_DEER_BELLY = 425
    const val WILD_DEER_ANTLER = 426
    const val WILD_WOLF_FACE = 427
    const val WILD_WOLF_COAT = 428
    const val WILD_WOLF_BELLY = 429
    const val WILD_WOLF_PAW = 430
    const val WILD_WASP_FACE = 431
    const val WILD_WASP_BANDED = 432
    const val WILD_WASP_WING = 433
    const val WILD_WASP_CHITIN = 434
    const val WILD_MIGO_HEAD = 435
    const val WILD_MIGO_CARAPACE = 436
    const val WILD_MIGO_CREST = 437
    const val WILD_MIGO_WING = 438
    // Skeletal Juggernaut apex bone-plated zombie textures (439..443)
    const val ZOMBIE_JUGG_FACE = 439
    const val ZOMBIE_JUGG_BONE = 440
    const val ZOMBIE_JUGG_FLESH = 441
    const val ZOMBIE_JUGG_PLATE = 442
    const val ZOMBIE_JUGG_PANTS = 443
    // Homestead Metalwork Station textures (444..451)
    const val CHARCOAL_KILN_BODY = 444
    const val CHARCOAL_KILN_TOP = 445
    const val CHARCOAL_KILN_DOOR = 446
    const val FORGE_BRICK = 447
    const val FORGE_COALS = 448
    const val FORGE_BELLOWS = 449
    const val ANVIL_IRON = 450
    const val ANVIL_STUMP = 451
    // Insulated rubber gear swatch (452)
    const val RUBBER_HAZARD_SWATCH = 452
    const val FIRST = 256
    const val LAST = 452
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
