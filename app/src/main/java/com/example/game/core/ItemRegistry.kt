package com.example.game.core

enum class ItemCategory {
    BLOCK, MATERIAL, TOOL, WEAPON, ARMOR, FOOD, ORB
}

enum class ArmorSlot(val slotIndex: Int, val label: String, val cddaOnly: Boolean = false) {
    HELMET(36, "Helmet"),
    CHEST(37, "Chest"),
    LEGS(38, "Legs"),
    BOOTS(39, "Boots"),
    BACK(40, "Back"),
    BASE_TORSO(41, "Undershirt", cddaOnly = true),
    OUTER_TORSO(42, "Outer Coat", cddaOnly = true),
    HANDS(43, "Hands", cddaOnly = true),
}

enum class IconStyle {
    BLOCK_CUBE, INGOT, GEM, STICK, FOOD, PICKAXE, AXE, SHOVEL, SWORD, ARMOR, ORB, RELIC,
    BUCKET, SAPLING, WHEAT, EYE, SHEARS, HOE, ARROW, FLINT_STEEL, STRING, BOW,
    COMPASS, FISHING_ROD, BOWL, STEW, PAPER, BOOK, TORCH, DOOR, STAIRS, SLAB, FENCE, LADDER, SIGN, PAINTING,
    LEVER, BREAD, LEATHER, FEATHER, FISH, SEED_BAG, BIOME_SEED,
    PISTOL, SHOTGUN, RIFLE, AMMO_BOX, SHELL, GRENADE, FLASHLIGHT, CROWBAR,
    BANDAGE, MEDKIT, CAN_FOOD, WATER_BOTTLE, SCRAP_METAL, DUCT_TAPE, BATTERY,
    WOOD_PLANK, PLASTIC, CLOTH_RAG, GLASS_SHARD, RUBBER, WIRE, NAILS, EMPTY_CAN, GUNPOWDER_CAN,
    BROKEN_ELECTRONICS, CIRCUIT_BOARD, WILD_HERBS, KINDLING, HERBAL_POULTICE, TINDER_BUNDLE, WILD_BERRIES,
    LOCKPICK, LOCKPICK_KIT, STEEL_HARDWARE, WRENCH, WELDING_TORCH, ENGINE_PART,
    CHEMICAL_REAGENT, ANTISEPTIC_VIAL, REFINED_ALLOY, TRAUMA_KIT, SIGNAL_RADIO,
    DRIED_BERRIES, CAMP_FLARE,
    CORDAGE, FABRIC_PATCH, SEWING_KIT, REPAIR_KIT, BACKPACK,
    CLOTH_HOOD, PADDED_VEST, CARGO_PANTS, CANVAS_BOOTS,
    MURKY_WATER, HERBAL_TEA, COOKED_RATION, BERRY_JAM, PICKLED_HERBS, CANNED_STEW, CAMPFIRE,
    COMBAT_KNIFE, SPEAR, SMG, GRENADE_LAUNCHER, GRENADE_40MM, COMPUTER_TERMINAL,
    SPLINT, MAKESHIFT_SPLINT, PAINKILLERS, ANTIBIOTICS,
    GLOWSTICK, ROAD_MAP, METRO_MAP, LAB_BLUEPRINT,
    SKILL_BOOK, FILE_FOLDER, MAGAZINE_CLIP, CLEANING_KIT, GAS_MASK, PIKE,
    THERMAL_SHIRT, LEATHER_JACKET, KEVLAR_VEST, TACTICAL_GLOVES, STEEL_HELMET, HIKING_PACK,
    LEATHER_PATCH, KEVLAR_PLATE,
    TRAP_DEVICE, BARRICADE_BLOCK, SOLAR_PANEL_ICON, BATTERY_BANK_ICON, GENERATOR_ICON,
    WORKLIGHT_ICON, MINIFRIDGE_ICON, CHARGER_ICON, AUTODOC_ICON,
    FUEL_CAN, ANESTHETIC_KIT, MUTAGEN_VIAL, SERUM_VIAL, PURIFIER_VIAL, CBM_CANISTER,
    STONE_KNIFE, PRIMITIVE_PRYBAR, STONE_HAMMER,
    WATER_JERRYCAN, RAIN_FUNNEL_ICON, SMOKING_RACK_ICON,
    SCREWDRIVER_TOOL, COOKING_POT, METAL_CANTEEN, EMPTY_BOTTLE_ICON,
    RAW_HIDE, FAT_TALLOW, ANIMAL_BONE, SINEW_FIBER, LAMP_OIL, BUTCHER_RACK_ICON,
    RAW_HEART, RAW_LIVER, RAW_KIDNEY, SIPHON_PUMP, FUEL_BARREL_ICON, BRASS_CASING, BRASS_CATCHER_MOD,
    EARPLUGS, AMMO_AP, AMMO_HP, SHOTGUN_HULL, CHARCOAL_TABS, ANTIPARASITIC_MEDS,
    PISTOL_HOLSTER, UTILITY_SHEATH, MOLOTOV_COCKTAIL, SMOKE_GRENADE, WINDUP_NOISEMAKER,
    C4_BREACHING_CHARGE, SURVIVAL_LONGBOW, COMPOUND_CROSSBOW, WOOD_ARROW, STEEL_BOLT,
    GEIGER_COUNTER, PRUSSIAN_BLUE, POTASSIUM_IODIDE,
    BOOK_MA_BRAWLING, BOOK_MA_BOXING, BOOK_MA_KRAV_MAGA, BOOK_MA_ESKRIMA, BOOK_MA_SWORDSMANSHIP,
    WASHBOARD, SOAP_BAR, LIQUID_DETERGENT, BREWED_COFFEE, ENERGY_DRINK, COMBAT_STIM_INJECTOR,
    RUBBER_BOOTS, INSULATED_GLOVES, HAZMAT_SUIT,
    BROADHEAD_ARROW, FIRE_ARROW, BROADHEAD_ARROWHEAD, THROWING_KNIFE, STEEL_JAVELIN,
    CHARCOAL_FUEL, STEEL_ARMOR_PLATE, CHARCOAL_KILN_KIT, MAKESHIFT_FORGE_KIT, IRON_ANVIL_KIT,
}

object ItemId {
    // Blocks 1..162 map directly to unsigned (BlockId.toInt() and 0xFF)

    // Food (180..188)
    const val APPLE = 180
    const val GOLDEN_APPLE = 181
    const val VOID_ELIXIR = 182
    const val BREAD = 183
    const val RAW_BEEF = 184
    const val RAW_PORK = 185
    const val COOKED_BEEF = 186
    const val COOKED_PORK = 187
    const val MUSHROOM_STEW = 188

    // Classic One Block Farming, Buckets, Saplings & Drops (190..230)
    const val BUCKET_EMPTY = 190
    const val BUCKET_WATER = 191
    const val BUCKET_LAVA = 192
    const val MILK_BUCKET = 193
    const val WHEAT_SEEDS = 194
    const val WHEAT = 195
    const val BONE_MEAL = 196
    const val SAPLING_OAK = 197
    const val SAPLING_BIRCH = 198
    const val SAPLING_SPRUCE = 199
    const val SAPLING_JUNGLE = 200
    const val SAPLING_MANGROVE = 201
    const val SAPLING_ACACIA = 202
    const val SAPLING_DARK_OAK = 203
    const val SAPLING_CHERRY = 204
    const val SAPLING_PALE_OAK = 205
    const val LEATHER = 206
    const val FEATHER = 207
    const val SLIMEBALL = 208
    const val ENDER_EYE = 209
    const val DRAGON_SCALE = 210
    const val FLINT = 211
    const val CLAY_BALL = 212
    const val SNOWBALL = 213
    const val RAW_COPPER = 214
    const val RAW_IRON = 215
    const val RAW_GOLD = 216
    const val COPPER_INGOT = 217
    const val MELON_SLICE = 218
    const val ARROW = 219
    const val FLINT_AND_STEEL = 220
    const val STRING = 221
    const val GUNPOWDER = 222
    const val BRICK = 223
    const val BOWL = 224
    const val PAPER = 225
    const val BOOK = 226
    const val RAW_COD = 227
    const val COOKED_COD = 228
    const val RAW_SALMON = 229
    const val COOKED_SALMON = 230

    // Biome Expansion (231..237)
    const val RANDOM_SEED_BAG = 231
    const val BIOME_SEED_PLAINS = 232
    const val BIOME_SEED_DESERT = 233
    const val BIOME_SEED_TAIGA = 234
    const val BIOME_SEED_SWAMP = 235
    const val BIOME_SEED_JUNGLE = 236
    const val BIOME_SEED_OCEAN = 237

    // Tools & Weapons (240..279)
    const val WOOD_PICKAXE = 240
    const val WOOD_AXE = 241
    const val WOOD_SHOVEL = 242
    const val WOOD_SWORD = 243

    const val STONE_PICKAXE = 244
    const val STONE_AXE = 245
    const val STONE_SHOVEL = 246
    const val STONE_SWORD = 247

    const val IRON_PICKAXE = 248
    const val IRON_AXE = 249
    const val IRON_SHOVEL = 250
    const val IRON_SWORD = 251

    const val DIAMOND_PICKAXE = 252
    const val DIAMOND_AXE = 253
    const val DIAMOND_SHOVEL = 254
    const val DIAMOND_SWORD = 255

    const val VOID_PICKAXE = 256
    const val VOID_AXE = 257
    const val VOID_SHOVEL = 258
    const val VOID_SWORD = 259

    const val SHEARS = 260
    const val WOOD_HOE = 261
    const val STONE_HOE = 262
    const val IRON_HOE = 263
    const val DIAMOND_HOE = 264
    const val VOID_HOE = 265
    const val BOW = 266
    const val GOLD_PICKAXE = 267
    const val GOLD_AXE = 268
    const val GOLD_SHOVEL = 269
    const val GOLD_SWORD = 270
    const val GOLD_HOE = 271
    const val COMPASS = 272
    const val FISHING_ROD = 273
    const val COPPER_PICKAXE = 274
    const val COPPER_AXE = 275
    const val COPPER_SHOVEL = 276
    const val COPPER_SWORD = 277
    const val COPPER_HOE = 278
    const val DRAGON_SWORD = 279

    // Armor (290..317)
    const val LEATHER_HELMET = 290
    const val LEATHER_CHEST = 291
    const val LEATHER_LEGS = 292
    const val LEATHER_BOOTS = 293

    const val IRON_HELMET = 294
    const val IRON_CHEST = 295
    const val IRON_LEGS = 296
    const val IRON_BOOTS = 297

    const val DIAMOND_HELMET = 298
    const val DIAMOND_CHEST = 299
    const val DIAMOND_LEGS = 300
    const val DIAMOND_BOOTS = 301

    const val VOID_HELMET = 302
    const val VOID_CHEST = 303
    const val VOID_LEGS = 304
    const val VOID_BOOTS = 305

    const val GOLD_HELMET = 306
    const val GOLD_CHEST = 307
    const val GOLD_LEGS = 308
    const val GOLD_BOOTS = 309

    const val COPPER_HELMET = 310
    const val COPPER_CHEST = 311
    const val COPPER_LEGS = 312
    const val COPPER_BOOTS = 313

    const val DRAGON_HELMET = 314
    const val DRAGON_CHEST = 315
    const val DRAGON_LEGS = 316
    const val DRAGON_BOOTS = 317

    // Summonable Boss Altar Orbs (340..344)
    const val ORB_MEADOW = 340
    const val ORB_CAVERN = 341
    const val ORB_OASIS = 342
    const val ORB_NETHER = 343
    const val ORB_VOID = 344

    // Named Painting Variants (350..361, matching TileId.PAINTING_0..11)
    const val PAINTING_POOL_START = 350
    const val PAINTING_POOL_COUNT = 12

    // Materials (400..412 — cleanly above all BlockIds 1..255)
    const val STICK = 400
    const val COAL = 401
    const val IRON_INGOT = 402
    const val GOLD_INGOT = 403
    const val REDSTONE = 404
    const val LAPIS = 405
    const val DIAMOND = 406
    const val EMERALD = 407
    const val QUARTZ = 408
    const val AMETHYST_SHARD = 409
    const val MYTHRIL_INGOT = 410
    const val VOID_SHARD = 411
    const val RELIC_DUST = 412

    // Time Freeze Scavenger Arsenal & Supplies (420..435)
    const val PISTOL = 420
    const val SHOTGUN = 421
    const val RIFLE = 422
    const val AMMO_9MM = 423
    const val SHOTGUN_SHELLS = 424
    const val RIFLE_ROUNDS = 425
    const val CROWBAR = 426
    const val FLASHLIGHT = 427
    const val FRAG_GRENADE = 428
    const val BANDAGE = 429
    const val MEDKIT = 430
    const val CANNED_FOOD = 431
    const val WATER_BOTTLE = 432
    const val SCRAP_METAL = 433
    const val DUCT_TAPE = 434
    const val BATTERY = 435

    // CDDA base crafting resources (436..444)
    const val WOOD_PLANK = 436
    const val PLASTIC_SCRAP = 437
    const val CLOTH_RAG = 438
    const val GLASS_SHARD = 439
    const val RUBBER = 440
    const val COPPER_WIRE = 441
    const val NAILS = 442
    const val EMPTY_CAN = 443
    const val CASING_POWDER = 444

    // Non-overlapping ItemIds for CDDA blocks whose BlockIds sit at 180..183 (APPLE..BREAD)
    const val CDDA_STORE_SHELF = 445
    const val CDDA_TOOL_BIN = 446
    const val CDDA_PARK_BENCH = 447
    const val CDDA_SCRAP_PANEL = 448
    const val SCRAP_AXE = 449
    const val SCRAP_SHOVEL = 450

    // Phase 1 Electronics & Survival items (451..456)
    const val BROKEN_ELECTRONICS = 451
    const val CIRCUIT_BOARD = 452
    const val WILD_HERBS = 453
    const val KINDLING = 454
    const val HERBAL_POULTICE = 455
    const val TINDER_BUNDLE = 456
    const val WILD_BERRIES = 457

    // Phase 2A Devices, Mechanics, Applied Science & Phase 1 expansion items (458..473)
    const val IMPROVISED_LOCKPICK = 458
    const val LOCKPICK_KIT = 459
    const val STEEL_HARDWARE = 460
    const val WRENCH = 461
    const val WELDING_TORCH = 462
    const val ENGINE_PART = 463
    const val CHEMICAL_REAGENT = 464
    const val ANTISEPTIC_VIAL = 465
    const val REFINED_ALLOY = 466
    const val TRAUMA_KIT = 467
    const val SIGNAL_RADIO = 468
    const val DRIED_BERRIES = 469
    const val CAMP_FLARE = 470
    const val REINFORCED_CROWBAR = 471
    const val CDDA_SECURITY_SAFE = 472
    const val CDDA_REINFORCED_FRAME = 473
    const val CDDA_SNARE_TRAP = 474

    // Phase 2B Tailoring (475..483) & Food Handling (484..490)
    const val CORDAGE = 475
    const val FABRIC_PATCH = 476
    const val SEWING_KIT = 477
    const val REPAIR_KIT = 478
    const val SCAVENGER_BACKPACK = 479
    const val CLOTH_HOOD = 480
    const val PADDED_VEST = 481
    const val CARGO_PANTS = 482
    const val CANVAS_BOOTS = 483
    const val MURKY_WATER = 484
    const val HERBAL_TEA = 485
    const val COOKED_RATION = 486
    const val BERRY_JAM = 487
    const val PICKLED_HERBS = 488
    const val CANNED_STEW = 489
    const val CDDA_CAMPFIRE = 490

    // Phase 3 Combat weapons, 40mm ordnance & Computers terminal prop (491..496)
    const val COMBAT_KNIFE = 491
    const val SPEAR = 492
    const val SMG = 493
    const val GRENADE_LAUNCHER = 494
    const val GRENADE_40MM = 495
    const val CDDA_COMPUTER_TERMINAL = 496

    // Part 1 Limb Medicine & Survival Trauma items (497..500)
    const val SPLINT = 497
    const val MAKESHIFT_SPLINT = 498
    const val PAINKILLERS = 499
    const val ANTIBIOTICS = 500

    // Subsurface Lighting & Overmap Scouting (501..504)
    const val GLOWSTICK = 501
    const val ROAD_MAP = 502
    const val METRO_MAP = 503
    const val LAB_BLUEPRINT = 504

    // Phase 1 Preserved Food Extensions (505..506)
    const val SMOKED_RATION = 505
    const val PRESERVED_MEAL = 506

    // Tier 2 Skill Books, Technical Manuals & Classified File Folders (507..516)
    const val BOOK_SURVIVAL_GUIDE = 507
    const val BOOK_WORKSHOP_MANUAL = 508
    const val BOOK_TAILORING_MAGAZINE = 509
    const val BOOK_FIRST_AID_MANUAL = 510
    const val BOOK_ELECTRONICS_TEXTBOOK = 511
    const val BOOK_MECHANICS_MANUAL = 512
    const val BOOK_GUNSMITH_DIGEST = 513
    const val FOLDER_PHARMA_DOSSIER = 514
    const val FOLDER_MILITARY_ORDNANCE = 515
    const val FOLDER_LAB_SYNTHESIS = 516

    // Tier 2 Detachable Magazines, Firearm Maintenance, Smoke Protection & Polearm (517..522)
    const val MAG_9MM = 517
    const val MAG_SMG = 518
    const val MAG_RIFLE = 519
    const val GUN_CLEANING_KIT = 520
    const val GAS_MASK = 521
    const val PIKE = 522

    // Tier 3A Layered Clothing, Tactical Armor, Backpacks & Tailoring Patches (523..530)
    const val THERMAL_UNDERSHIRT = 523
    const val LEATHER_JACKET = 524
    const val KEVLAR_VEST = 525
    const val TACTICAL_GLOVES = 526
    const val STEEL_HELMET = 527
    const val HIKING_PACK = 528
    const val LEATHER_PATCH = 529
    const val KEVLAR_PLATE = 530

    // Tier 3B Traps & Reinforced Barricade (531..535)
    const val ITEM_BEAR_TRAP = 531
    const val ITEM_NAILBOARD_TRAP = 532
    const val ITEM_CALTROPS = 533
    const val ITEM_TRIPWIRE_ALARM = 534
    const val ITEM_REINFORCED_BARRICADE = 535

    // Tier 3B Base Power Grid & Autodoc Rig (536..542)
    const val ITEM_SOLAR_PANEL = 536
    const val ITEM_BATTERY_BANK = 537
    const val ITEM_FUEL_GENERATOR = 538
    const val ITEM_POWERED_WORKLIGHT = 539
    const val ITEM_POWERED_MINIFRIDGE = 540
    const val ITEM_CHARGING_STATION = 541
    const val ITEM_AUTODOC_RIG = 542

    // Tier 3B Fuel & Surgery Supplies (543..544)
    const val FUEL_CAN = 543
    const val ANESTHETIC_KIT = 544

    // Tier 3B Mutagens, Targeted Serums & Purifier (545..550)
    const val MUTAGEN_VIAL = 545
    const val SERUM_ALPHA = 546
    const val SERUM_BEAST = 547
    const val SERUM_MEDICAL = 548
    const val SERUM_CHITIN = 549
    const val PURIFIER_VIAL = 550

    // Tier 3B Bionic CBM Canisters (551..562)
    const val CBM_POWER_STORAGE = 551
    const val CBM_BATTERY_CHARGER = 552
    const val CBM_TARGETING = 553
    const val CBM_SUBDERMAL_ARMOR = 554
    const val CBM_CLIMATE_CONTROL = 555
    const val CBM_PAINKILLER = 556
    const val CBM_METABOLIC = 557
    const val CBM_MULTITOOL = 558
    const val CBM_FLASHLIGHT = 559
    const val CBM_ADRENALINE = 560
    const val CBM_SHOCK_ABSORB = 561
    const val CBM_BLOOD_FILTER = 562

    // Early-Game Fragile Primitive Tools (563..565)
    const val STONE_KNIFE = 563
    const val PRIMITIVE_PRYBAR = 564
    const val STONE_HAMMER = 565

    // v4 Renewable Water & Preservation (566..568)
    const val WATER_JERRYCAN = 566
    const val ITEM_RAIN_FUNNEL = 567
    const val ITEM_SMOKING_RACK = 568

    // v5 Disassembly, Butchery & Unified Liquids (569..578)
    const val SCREWDRIVER = 569
    const val COOKING_POT = 570
    const val METAL_CANTEEN = 571
    const val EMPTY_BOTTLE = 572
    const val RAW_HIDE = 573
    const val FAT_TALLOW = 574
    const val ANIMAL_BONE = 575
    const val SINEW = 576
    const val LAMP_OIL = 577
    const val ITEM_BUTCHER_RACK = 578

    // Craftable Firearm Mods (579..584)
    const val MOD_SUPPRESSOR = 579
    const val MOD_REFLEX_SIGHT = 580
    const val MOD_EXTENDED_MAG = 581
    const val MOD_FOREGRIP = 582
    const val MOD_COMPENSATOR = 583
    const val MOD_WEAPON_LIGHT = 584

    // Smart Invisible-Link Power-Grid Controls (585..588)
    const val ITEM_MASTER_SWITCH = 585
    const val ITEM_DARKNESS_SENSOR = 586
    const val ITEM_MOTION_SENSOR = 587
    const val ITEM_TIMER_RELAY = 588
    // Butchery Organs (589..591)
    const val ANIMAL_HEART = 589
    const val ANIMAL_LIVER = 590
    const val ANIMAL_KIDNEY = 591
    // Fuel Logistics (592..593)
    const val SIPHON_PUMP = 592
    const val ITEM_FUEL_BARREL = 593
    // Brass Retrieval & Firearm Mod (594..595)
    const val BRASS_CASING = 594
    const val MOD_BRASS_CATCHER = 595
    // Sensory Protection, Ballistics Variants, Shotgun Hulls & Medical Ailments (596..604)
    const val EARPLUGS = 596
    const val AMMO_9MM_AP = 597
    const val AMMO_9MM_HP = 598
    const val RIFLE_ROUNDS_AP = 599
    const val RIFLE_ROUNDS_HP = 600
    const val SHOTGUN_SLUGS_AP = 601
    const val SHOTGUN_HULL = 602
    const val CHARCOAL_TABS = 603
    const val ANTIPARASITIC_MEDS = 604
    // Room-Clearing & Breaching Gear: Quick-Draw Rigs, Throwables, C4 & Silent Archery (605..614)
    const val PISTOL_HOLSTER = 605
    const val UTILITY_SHEATH = 606
    const val MOLOTOV_COCKTAIL = 607
    const val SMOKE_GRENADE = 608
    const val WINDUP_NOISEMAKER = 609
    const val C4_BREACHING_CHARGE = 610
    const val SURVIVAL_LONGBOW = 611
    const val COMPOUND_CROSSBOW = 612
    const val WOOD_ARROW = 613
    const val STEEL_BOLT = 614
    // Radiation Gear & Book-Unlocked Martial Arts Manuals (615..622)
    const val GEIGER_COUNTER = 615
    const val PRUSSIAN_BLUE = 616
    const val POTASSIUM_IODIDE = 617
    const val BOOK_MA_BRAWLING = 618
    const val BOOK_MA_BOXING = 619
    const val BOOK_MA_KRAV_MAGA = 620
    const val BOOK_MA_ESKRIMA = 621
    const val BOOK_MA_SWORDSMANSHIP = 622
    // Hygiene Washing & Survival Stimulants (623..628)
    const val WASHBOARD = 623
    const val SOAP_BAR = 624
    const val LIQUID_DETERGENT = 625
    const val BREWED_COFFEE = 626
    const val ENERGY_DRINK = 627
    const val COMBAT_STIM_INJECTOR = 628
    // Insulated Shock/Acid Gear (629..631)
    const val RUBBER_BOOTS = 629
    const val INSULATED_GLOVES = 630
    const val HAZMAT_SUIT = 631
    // Expanded Archery & Silent Throwing (632..636; no quivers)
    const val BROADHEAD_ARROW = 632
    const val FIRE_ARROW = 633
    const val BROADHEAD_ARROWHEAD = 634
    const val THROWING_KNIFE = 635
    const val STEEL_JAVELIN = 636
    // Homestead Metalwork & Charcoal Processing (637..641)
    const val CHARCOAL_FUEL = 637
    const val STEEL_ARMOR_PLATE = 638
    const val CHARCOAL_KILN_KIT = 639
    const val MAKESHIFT_FORGE_KIT = 640
    const val IRON_ANVIL_KIT = 641
    // Tier 1 Arterial Hemostasis Supplies (642..643)
    const val TOURNIQUET = 642
    const val HEMOSTATIC_POWDER = 643
    // Tier 2 Nested Containers (644..649)
    const val MED_POUCH = 644
    const val AMMO_CAN = 645
    const val TACTICAL_POUCH = 646
    const val DUFFEL_BAG = 647
    const val CARDBOARD_BOX = 648
    const val TOOLBOX = 649
    // Tier 2 Asthma Inhaler & Corrective Glasses (650..653)
    const val RESCUE_INHALER = 650
    const val EYEGLASSES = 651
    const val BIFOCALS = 652
    const val GLASSES_STRAP = 653
    // Tier 2 Illness Diagnostics & Targeted Meds (654..656)
    const val THERMOMETER = 654
    const val COLD_FLU_MEDS = 655
    const val COUGH_SYRUP = 656
    // Tier 2 Classic CDDA Substances (657..663)
    const val CIGARETTES = 657
    const val NICOTINE_GUM = 658
    const val BEER_CAN = 659
    const val WHISKEY_BOTTLE = 660
    const val CODEINE_TABS = 661
    const val MORPHINE_AUTOINJECTOR = 662
    const val AMPHETAMINE_PILLS = 663
    // Tier 3 Wave 1: Expanded Fluids & Chemical Vessels (664..672)
    const val CHEMICAL_CAN = 664
    const val ACID_BOTTLE = 665
    const val BLEACH_BOTTLE = 666
    const val AMMONIA_BOTTLE = 667
    const val ALCOHOL_BOTTLE = 668
    const val SOLVENT_BOTTLE = 669
    const val BLOOD_VIAL = 670
    const val BARK_TANNIN_JUG = 671
    const val MILK_BOTTLE = 672
    // Tier 3 Wave 1: Power Grid Expansion, Appliances & Extension Cable (673..678)
    const val ITEM_EXTENSION_CABLE = 673
    const val ITEM_ELECTRIC_OVEN = 674
    const val ITEM_DEHYDRATOR = 675
    const val ITEM_WATER_HEATER = 676
    const val ITEM_WELDING_RIG = 677
    const val ITEM_ELECTRIC_FENCE = 678
    // Tier 3 Wave 2A: Expanded Reloadable Traps (679..683)
    const val ITEM_LANDMINE = 679
    const val ITEM_SHOTGUN_TRAP = 680
    const val ITEM_CROSSBOW_TRAP = 681
    const val ITEM_SPIKED_PIT = 682
    const val ITEM_ACID_FIRE_TRAP = 683
    // Tier 3 Wave 2A: Livestock Husbandry & Horse Riding (684..689)
    const val CHICKEN_EGG = 684
    const val ANIMAL_FEED = 685
    const val TETHER_ROPE = 686
    const val HORSE_SADDLE = 687
    const val SADDLEBAGS = 688
    const val RAW_CHICKEN = 689
    // Tier 3 Wave 2B: Expanded Agriculture (690..702)
    const val CORN_SEEDS = 690
    const val CORN_COB = 691
    const val SEED_POTATO = 692
    const val POTATO = 693
    const val TOMATO_SEEDS = 694
    const val TOMATO = 695
    const val FLAX_SEEDS = 696
    const val FLAX_FIBER = 697
    const val HERB_SEEDS = 698
    const val FERTILIZER_COMPOST = 699
    const val FERTILIZER_NITER = 700
    const val DIGGING_STICK = 701
    const val STEEL_PLOW = 702
    // Tier 3 Wave 2B: Realistic Leather Tanning Pipeline (703..706)
    const val CURED_HIDE = 703
    const val FUR_PELT = 704
    const val ITEM_CURING_RACK = 705
    const val ITEM_TANNING_VAT = 706
    // Tier 3 Wave 2B: Pottery & Clay Metallurgy (707..716)
    const val WET_CLAY = 707
    const val UNFIRED_CLAY_JAR = 708
    const val UNFIRED_CLAY_BOWL = 709
    const val UNFIRED_CRUCIBLE = 710
    const val UNFIRED_INGOT_MOLD = 711
    const val CLAY_JAR = 712
    const val CLAY_BOWL = 713
    const val CLAY_CRUCIBLE = 714
    const val CLAY_INGOT_MOLD = 715
    const val ITEM_CLAY_KILN = 716
}

data class ItemDef(
    val id: Int,
    val name: String,
    val category: ItemCategory,
    val maxStack: Int = 64,
    val placeBlockId: Byte = BlockId.AIR,
    val toolType: ToolType = ToolType.NONE,
    val toolTier: ToolTier = ToolTier.HAND,
    val attackDamage: Float = 2f,
    val armorSlot: ArmorSlot? = null,
    val armorDefense: Float = 0f,
    val warmthC: Float = 0f,
    val waterResistance: Float = 0f,
    val breathability: Float = 1f,
    val filterDefense: Float = 0f,
    val reachTiles: Int = 1,
    val healAmount: Float = 0f,
    val hungerAmount: Float = 0f,
    val primaryColor: Int = 0xFF94A3B8.toInt(),
    val secondaryColor: Int = 0xFF475569.toInt(),
    val iconStyle: IconStyle = IconStyle.BLOCK_CUBE,
    val bossTier: Int = -1,
    val scope: ContentScope = ContentScope.SHARED,
)

object ItemRegistry {
    private val map = HashMap<Int, ItemDef>(128)

    data class PaintingSpec(
        val variant: Int,
        val title: String,
        val tileId: Int,
        val primaryColor: Int,
        val secondaryColor: Int,
    )

    val PAINTING_VARIANTS: List<PaintingSpec> = listOf(
        PaintingSpec(0, "Sky Island", TileId.PAINTING_0, 0xFF38BDF8.toInt(), 0xFF4ADE80.toInt()),
        PaintingSpec(1, "Void Eclipse", TileId.PAINTING_1, 0xFF7C3AED.toInt(), 0xFF1E1B4B.toInt()),
        PaintingSpec(2, "Sunset Peaks", TileId.PAINTING_2, 0xFFF97316.toInt(), 0xFFFACC15.toInt()),
        PaintingSpec(3, "Emerald Creeper", TileId.PAINTING_3, 0xFF22C55E.toInt(), 0xFF14532D.toInt()),
        PaintingSpec(4, "Nether Portal", TileId.PAINTING_4, 0xFFA855F7.toInt(), 0xFF2E1065.toInt()),
        PaintingSpec(5, "Starlit Ocean", TileId.PAINTING_5, 0xFF0EA5E9.toInt(), 0xFF0F172A.toInt()),
        PaintingSpec(6, "Golden Crown", TileId.PAINTING_6, 0xFFFACC15.toInt(), 0xFF991B1B.toInt()),
        PaintingSpec(7, "Moss Golem", TileId.PAINTING_7, 0xFF4D8B46.toInt(), 0xFF6EE7B7.toInt()),
        PaintingSpec(8, "Ender Dragon", TileId.PAINTING_8, 0xFFE879F9.toInt(), 0xFF18181B.toInt()),
        PaintingSpec(9, "Cherry Blossom", TileId.PAINTING_9, 0xFFF9A8D4.toInt(), 0xFF3F222D.toInt()),
        PaintingSpec(10, "Obsidian Spire", TileId.PAINTING_10, 0xFF6366F1.toInt(), 0xFF1E1B2E.toInt()),
        PaintingSpec(11, "Crystal Cavern", TileId.PAINTING_11, 0xFF2DD4BF.toInt(), 0xFF134E4A.toInt()),
    )

    init {
        // Register placeable blocks 1..MAX_ID automatically (excluding non-placeable/protected blocks)
        val skipBlocks = setOf(
            BlockId.AIR, BlockId.BEDROCK, BlockId.BONUS_CHEST,
            BlockId.WATER, BlockId.LAVA, BlockId.WHEAT_0, BlockId.WHEAT_1, BlockId.WHEAT_2, BlockId.WHEAT_3,
            BlockId.SAPLING_OAK, BlockId.SAPLING_BIRCH, BlockId.SAPLING_SPRUCE, BlockId.SAPLING_JUNGLE, BlockId.SAPLING_MANGROVE,
            BlockId.SAPLING_ACACIA, BlockId.SAPLING_DARK_OAK, BlockId.SAPLING_CHERRY, BlockId.SAPLING_PALE_OAK,
            BlockId.PORTAL_FRAME, BlockId.PORTAL_VORTEX, BlockId.DRAGON_EGG, BlockId.FARMLAND_WET,
            BlockId.REDSTONE_WIRE,
            // Registered explicitly at ItemId 445..448 inside CddaItemCatalog so APPLE..BREAD (180..183) stay untouched
            BlockId.STORE_SHELF, BlockId.TOOL_BIN, BlockId.PARK_BENCH, BlockId.SCRAP_PANEL,
            // Rural/wild biome & bush blocks sit at 184..193 where RAW_BEEF..MILK_BUCKET live
            BlockId.FARM_LOAM, BlockId.CROP_ROW, BlockId.PASTURE_TURF, BlockId.SWAMP_MUD, BlockId.SWAMP_REEDS,
            BlockId.BARN_PLANK, BlockId.BRIDGE_DECK, BlockId.FORAGE_BUSH_FULL, BlockId.FORAGE_BUSH_BARE,
            BlockId.WILD_GRASS_TUFT,
            // Phase 2A blocks sit at 194..196 where WHEAT_SEEDS..BONE_MEAL live
            BlockId.SECURITY_SAFE, BlockId.REINFORCED_FRAME, BlockId.SNARE_TRAP,
            // Phase 2B campfire sits at 197 where SAPLING_OAK lives
            BlockId.CAMPFIRE,
            // Phase 3 computer terminal sits at 198 where SAPLING_BIRCH lives
            BlockId.COMPUTER_TERMINAL,
            // Sprite rubble pile sits at 199 where SAPLING_SPRUCE lives
            BlockId.RUBBLE_PILE,
            // CDDA constructed furniture & fortifications sit at 200..209 where SAPLING_JUNGLE..ENDER_EYE live
            BlockId.CANVAS_COT, BlockId.STORAGE_CRATE, BlockId.WOODEN_TABLE, BlockId.WOOD_STOVE,
            BlockId.BUILT_LOCKER, BlockId.CDDA_BOOKSHELF, BlockId.IMPROVISED_WORKBENCH,
            BlockId.REINFORCED_DOOR, BlockId.SPIKE_TRAP, BlockId.SANDBAG_WALL,
            // Subsurface blocks sit at 210..220 where DRAGON_SCALE..FLINT_AND_STEEL live
            BlockId.CONCRETE_BRICK, BlockId.SUBWAY_RAIL, BlockId.THIRD_RAIL, BlockId.MANHOLE_HATCH,
            BlockId.EMERGENCY_LIGHT_RED, BlockId.LAB_FLUORESCENT, BlockId.CHEMICAL_SPILL,
            BlockId.MURKY_SLUDGE, BlockId.METAL_GRATE, BlockId.BUNKER_DOOR, BlockId.GLOWSTICK_TORCH,
            // Tier 3B blocks sit at 222..233 where GUNPOWDER..BIOME_SEED_* live
            BlockId.BEAR_TRAP, BlockId.NAILBOARD_TRAP, BlockId.CALTROPS, BlockId.TRIPWIRE_ALARM,
            BlockId.REINFORCED_BARRICADE, BlockId.SOLAR_PANEL, BlockId.BATTERY_BANK,
            BlockId.FUEL_GENERATOR, BlockId.POWERED_WORKLIGHT, BlockId.POWERED_MINIFRIDGE,
            BlockId.CHARGING_STATION, BlockId.AUTODOC_RIG,
            // v4 Preservation & Fire Debris blocks sit at 234..236
            BlockId.RAIN_FUNNEL, BlockId.SMOKING_RACK, BlockId.ASH_DEBRIS,
            // v5 Field Butchery Station sits at 237
            BlockId.BUTCHER_RACK,
            // Smart Power-Grid Controls & Water/Fuel fixtures live at 238..246 (explicitly registered at 585..593 or non-placeable world fixtures)
            BlockId.MASTER_SWITCH, BlockId.DARKNESS_SENSOR, BlockId.MOTION_SENSOR, BlockId.TIMER_RELAY,
            BlockId.RAIN_PUDDLE, BlockId.TOILET, BlockId.SINK, BlockId.FUEL_BARREL, BlockId.GAS_PUMP,
            // Interior furniture & ceiling lamps (247..254) are world fixtures with material salvage drops
            BlockId.WOODEN_CHAIR, BlockId.SOFA_COUCH, BlockId.BED_FRAME, BlockId.KITCHEN_COUNTER,
            BlockId.DRESSER_CABINET, BlockId.BATHTUB, BlockId.OFFICE_DESK, BlockId.CEILING_LAMP,
        )
        for (id in 1..BlockId.MAX_ID) {
            val b = if (id <= ClassicBlockId.SHARED_CORE_MAX) {
                BlockRegistry.get(id.toByte(), WorldMode.FORGIVING)
            } else {
                BlockRegistry.get(id.toByte(), WorldMode.TIME_FREEZE_DEBUG)
            }
            if (b.id !in skipBlocks && b.id != BlockId.AIR) {
                val style = when (b.id) {
                    BlockId.TORCH, BlockId.REDSTONE_TORCH -> IconStyle.TORCH
                    BlockId.WOOD_DOOR, BlockId.IRON_DOOR -> IconStyle.DOOR
                    BlockId.WOOD_STAIRS, BlockId.COBBLE_STAIRS -> IconStyle.STAIRS
                    BlockId.STONE_SLAB -> IconStyle.SLAB
                    BlockId.FENCE -> IconStyle.FENCE
                    BlockId.LEVER -> IconStyle.LEVER
                    BlockId.LADDER -> IconStyle.LADDER
                    BlockId.SIGN -> IconStyle.SIGN
                    BlockId.PAINTING -> IconStyle.PAINTING
                    else -> IconStyle.BLOCK_CUBE
                }
                val isCarvedHelmet = b.id == BlockId.CARVED_PUMPKIN
                val stackLimit = if (b.id == BlockId.ALTAR_PEDESTAL) 16 else 64
                reg(
                    ItemDef(
                        id = id,
                        name = b.name,
                        category = ItemCategory.BLOCK,
                        maxStack = stackLimit,
                        placeBlockId = b.id,
                        armorSlot = if (isCarvedHelmet) ArmorSlot.HELMET else null,
                        armorDefense = if (isCarvedHelmet) 1.0f else 0f,
                        primaryColor = b.colorRgb,
                        secondaryColor = darken(b.colorRgb, 0.72f),
                        iconStyle = style,
                        scope = b.scope,
                    )
                )
            }
        }

        // Materials
        reg(ItemDef(ItemId.STICK, "Stick", ItemCategory.MATERIAL, primaryColor = 0xFFA47548.toInt(), secondaryColor = 0xFF6B4728.toInt(), iconStyle = IconStyle.STICK))
        reg(ItemDef(ItemId.COAL, "Coal", ItemCategory.MATERIAL, primaryColor = 0xFF3F444F.toInt(), secondaryColor = 0xFF1F232A.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.IRON_INGOT, "Iron Ingot", ItemCategory.MATERIAL, primaryColor = 0xFFDCE4EC.toInt(), secondaryColor = 0xFF8C98A8.toInt(), iconStyle = IconStyle.INGOT))
        reg(ItemDef(ItemId.GOLD_INGOT, "Gold Ingot", ItemCategory.MATERIAL, primaryColor = 0xFFFCD34D.toInt(), secondaryColor = 0xFFB45309.toInt(), iconStyle = IconStyle.INGOT))
        reg(ItemDef(ItemId.REDSTONE, "Redstone", ItemCategory.MATERIAL, placeBlockId = BlockId.REDSTONE_WIRE, primaryColor = 0xFFEF4444.toInt(), secondaryColor = 0xFF991B1B.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.LAPIS, "Lapis", ItemCategory.MATERIAL, primaryColor = 0xFF3B82F6.toInt(), secondaryColor = 0xFF1E3A8A.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.DIAMOND, "Diamond", ItemCategory.MATERIAL, primaryColor = 0xFF22D3EE.toInt(), secondaryColor = 0xFF0E7490.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.EMERALD, "Emerald", ItemCategory.MATERIAL, primaryColor = 0xFF34D399.toInt(), secondaryColor = 0xFF047857.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.QUARTZ, "Quartz", ItemCategory.MATERIAL, primaryColor = 0xFFF5EFE6.toInt(), secondaryColor = 0xFFC7BFB3.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.AMETHYST_SHARD, "Amethyst", ItemCategory.MATERIAL, primaryColor = 0xFFC084FC.toInt(), secondaryColor = 0xFF6B21A8.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.MYTHRIL_INGOT, "Mythril", ItemCategory.MATERIAL, primaryColor = 0xFF38BDF8.toInt(), secondaryColor = 0xFF0369A1.toInt(), iconStyle = IconStyle.INGOT))
        reg(ItemDef(ItemId.VOID_SHARD, "Void Crystal", ItemCategory.MATERIAL, primaryColor = 0xFFA78BFA.toInt(), secondaryColor = 0xFF4C1D95.toInt(), iconStyle = IconStyle.RELIC))
        reg(ItemDef(ItemId.RELIC_DUST, "Relic Dust", ItemCategory.MATERIAL, primaryColor = 0xFFFBBF24.toInt(), secondaryColor = 0xFF92400E.toInt(), iconStyle = IconStyle.RELIC))

        // Food
        reg(ItemDef(ItemId.APPLE, "Apple", ItemCategory.FOOD, maxStack = 32, healAmount = 4f, hungerAmount = 5f, primaryColor = 0xFFEF4444.toInt(), secondaryColor = 0xFF84CC16.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.GOLDEN_APPLE, "Gold Apple", ItemCategory.FOOD, maxStack = 16, healAmount = 10f, hungerAmount = 8f, primaryColor = 0xFFFBBF24.toInt(), secondaryColor = 0xFFD97706.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.VOID_ELIXIR, "Void Elixir", ItemCategory.FOOD, maxStack = 16, healAmount = 18f, hungerAmount = 10f, primaryColor = 0xFF34D399.toInt(), secondaryColor = 0xFFA78BFA.toInt(), iconStyle = IconStyle.ORB))
        reg(ItemDef(ItemId.BREAD, "Bread", ItemCategory.FOOD, maxStack = 32, healAmount = 5f, hungerAmount = 6f, primaryColor = 0xFFD99A4E.toInt(), secondaryColor = 0xFF8C5523.toInt(), iconStyle = IconStyle.BREAD))
        reg(ItemDef(ItemId.RAW_BEEF, "Beef", ItemCategory.FOOD, maxStack = 32, healAmount = 4f, hungerAmount = 5f, primaryColor = 0xFFDC4C4C.toInt(), secondaryColor = 0xFF7F1D1D.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.RAW_PORK, "Porkchop", ItemCategory.FOOD, maxStack = 32, healAmount = 4f, hungerAmount = 5f, primaryColor = 0xFFF48FB1.toInt(), secondaryColor = 0xFF9D174D.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.COOKED_BEEF, "Cooked Beef", ItemCategory.FOOD, maxStack = 32, healAmount = 8f, hungerAmount = 8f, primaryColor = 0xFF8D4925.toInt(), secondaryColor = 0xFF4A2511.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.COOKED_PORK, "Cooked Pork", ItemCategory.FOOD, maxStack = 32, healAmount = 8f, hungerAmount = 8f, primaryColor = 0xFFD99A6C.toInt(), secondaryColor = 0xFF7C4A27.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.MUSHROOM_STEW, "Mushroom Stew", ItemCategory.FOOD, maxStack = 1, healAmount = 7f, hungerAmount = 7f, primaryColor = 0xFFB87854.toInt(), secondaryColor = 0xFF7C4A27.toInt(), iconStyle = IconStyle.STEW))
        reg(ItemDef(ItemId.RAW_COD, "Raw Cod", ItemCategory.FOOD, maxStack = 32, healAmount = 2f, hungerAmount = 3f, primaryColor = 0xFFCBD5E1.toInt(), secondaryColor = 0xFF64748B.toInt(), iconStyle = IconStyle.FISH))
        reg(ItemDef(ItemId.COOKED_COD, "Cooked Cod", ItemCategory.FOOD, maxStack = 32, healAmount = 6f, hungerAmount = 6f, primaryColor = 0xFFD99A6C.toInt(), secondaryColor = 0xFF7C4A27.toInt(), iconStyle = IconStyle.FISH))
        reg(ItemDef(ItemId.RAW_SALMON, "Raw Salmon", ItemCategory.FOOD, maxStack = 32, healAmount = 2f, hungerAmount = 3f, primaryColor = 0xFFFB7185.toInt(), secondaryColor = 0xFF881337.toInt(), iconStyle = IconStyle.FISH))
        reg(ItemDef(ItemId.COOKED_SALMON, "Cooked Salmon", ItemCategory.FOOD, maxStack = 32, healAmount = 7f, hungerAmount = 7f, primaryColor = 0xFFF97316.toInt(), secondaryColor = 0xFF9A3412.toInt(), iconStyle = IconStyle.FISH))

        // Farming, Buckets, Animal Products & End Portal
        reg(ItemDef(ItemId.BUCKET_EMPTY, "Bucket", ItemCategory.MATERIAL, maxStack = 8, primaryColor = 0xFFCBD5E1.toInt(), secondaryColor = 0xFF64748B.toInt(), iconStyle = IconStyle.BUCKET))
        reg(ItemDef(ItemId.BUCKET_WATER, "Water Bucket", ItemCategory.MATERIAL, maxStack = 1, primaryColor = 0xFF38BDF8.toInt(), secondaryColor = 0xFF94A3B8.toInt(), iconStyle = IconStyle.BUCKET))
        reg(ItemDef(ItemId.BUCKET_LAVA, "Lava Bucket", ItemCategory.MATERIAL, maxStack = 1, primaryColor = 0xFFFF6D1F.toInt(), secondaryColor = 0xFF94A3B8.toInt(), iconStyle = IconStyle.BUCKET))
        reg(ItemDef(ItemId.MILK_BUCKET, "Milk Bucket", ItemCategory.FOOD, maxStack = 1, healAmount = 6f, hungerAmount = 4f, primaryColor = 0xFFF8FAFC.toInt(), secondaryColor = 0xFF94A3B8.toInt(), iconStyle = IconStyle.BUCKET))
        reg(ItemDef(ItemId.WHEAT_SEEDS, "Seeds", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF84CC16.toInt(), secondaryColor = 0xFF3F6212.toInt(), iconStyle = IconStyle.WHEAT))
        reg(ItemDef(ItemId.WHEAT, "Wheat", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFFACC15.toInt(), secondaryColor = 0xFFA16207.toInt(), iconStyle = IconStyle.WHEAT))
        reg(ItemDef(ItemId.BONE_MEAL, "Bone Meal", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFF1F5F9.toInt(), secondaryColor = 0xFFCBD5E1.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.SAPLING_OAK, "Oak Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF4ADE80.toInt(), secondaryColor = 0xFF6B4728.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_BIRCH, "Birch Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF86EFAC.toInt(), secondaryColor = 0xFFDAD5C8.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_SPRUCE, "Spruce Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF15803D.toInt(), secondaryColor = 0xFF4A3321.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_JUNGLE, "Jungle Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF84CC16.toInt(), secondaryColor = 0xFF6B5335.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_MANGROVE, "Mangrove Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF639447.toInt(), secondaryColor = 0xFF6D2E32.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_ACACIA, "Acacia Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF84A938.toInt(), secondaryColor = 0xFF69625A.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_DARK_OAK, "Dark Oak Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF3A752C.toInt(), secondaryColor = 0xFF3C2D1C.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_CHERRY, "Cherry Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFFF9A8D4.toInt(), secondaryColor = 0xFF40252C.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.SAPLING_PALE_OAK, "Pale Oak Sapling", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFFA3ACA0.toInt(), secondaryColor = 0xFF5D5753.toInt(), iconStyle = IconStyle.SAPLING))
        reg(ItemDef(ItemId.LEATHER, "Leather", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFB4693E.toInt(), secondaryColor = 0xFF6C391D.toInt(), iconStyle = IconStyle.LEATHER))
        reg(ItemDef(ItemId.FEATHER, "Feather", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFF8FAFC.toInt(), secondaryColor = 0xFF94A3B8.toInt(), iconStyle = IconStyle.FEATHER))
        reg(ItemDef(ItemId.SLIMEBALL, "Slimeball", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF4ADE80.toInt(), secondaryColor = 0xFF15803D.toInt(), iconStyle = IconStyle.ORB))
        reg(ItemDef(ItemId.ENDER_EYE, "Ender Eye", ItemCategory.ORB, maxStack = 16, primaryColor = 0xFF14B8A6.toInt(), secondaryColor = 0xFFA78BFA.toInt(), iconStyle = IconStyle.EYE))
        reg(ItemDef(ItemId.DRAGON_SCALE, "Dragon Scale", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFFC084FC.toInt(), secondaryColor = 0xFF3B0764.toInt(), iconStyle = IconStyle.RELIC))
        reg(ItemDef(ItemId.FLINT, "Flint", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF4B5563.toInt(), secondaryColor = 0xFF1F2937.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.CLAY_BALL, "Clay Ball", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF9BA5B8.toInt(), secondaryColor = 0xFF64748B.toInt(), iconStyle = IconStyle.ORB))
        reg(ItemDef(ItemId.SNOWBALL, "Snowball", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFFF8FAFC.toInt(), secondaryColor = 0xFFCBD5E1.toInt(), iconStyle = IconStyle.ORB))
        reg(ItemDef(ItemId.RAW_COPPER, "Raw Copper", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFD97752.toInt(), secondaryColor = 0xFF4ADE80.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.RAW_IRON, "Raw Iron", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFD6B49B.toInt(), secondaryColor = 0xFF8A6F5C.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.RAW_GOLD, "Raw Gold", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFFACC15.toInt(), secondaryColor = 0xFFB45309.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.COPPER_INGOT, "Copper Ingot", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFE07A4B.toInt(), secondaryColor = 0xFF9A4424.toInt(), iconStyle = IconStyle.INGOT))
        reg(ItemDef(ItemId.MELON_SLICE, "Melon Slice", ItemCategory.FOOD, maxStack = 64, healAmount = 2f, hungerAmount = 3f, primaryColor = 0xFFEF4444.toInt(), secondaryColor = 0xFF4ADE80.toInt(), iconStyle = IconStyle.FOOD))
        reg(ItemDef(ItemId.ARROW, "Arrow", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF4B5563.toInt(), secondaryColor = 0xFFF8FAFC.toInt(), iconStyle = IconStyle.ARROW))
        reg(ItemDef(ItemId.FLINT_AND_STEEL, "Flint & Steel", ItemCategory.TOOL, maxStack = 1, toolTier = ToolTier.STONE, primaryColor = 0xFFCBD5E1.toInt(), secondaryColor = 0xFF334155.toInt(), iconStyle = IconStyle.FLINT_STEEL))
        reg(ItemDef(ItemId.STRING, "String", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFE5E7EB.toInt(), secondaryColor = 0xFF9CA3AF.toInt(), iconStyle = IconStyle.STRING))
        reg(ItemDef(ItemId.GUNPOWDER, "Gunpowder", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF64748B.toInt(), secondaryColor = 0xFF334155.toInt(), iconStyle = IconStyle.GEM))
        reg(ItemDef(ItemId.BRICK, "Brick", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFB55342.toInt(), secondaryColor = 0xFF7A3227.toInt(), iconStyle = IconStyle.INGOT))
        reg(ItemDef(ItemId.BOWL, "Bowl", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFB0844E.toInt(), secondaryColor = 0xFF6B4728.toInt(), iconStyle = IconStyle.BOWL))
        reg(ItemDef(ItemId.PAPER, "Paper", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFF1F5F9.toInt(), secondaryColor = 0xFFCBD5E1.toInt(), iconStyle = IconStyle.PAPER))
        reg(ItemDef(ItemId.BOOK, "Book", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFF8C5332.toInt(), secondaryColor = 0xFFF1E8D5.toInt(), iconStyle = IconStyle.BOOK))

        // Tools & Swords
        registerToolSet(ItemId.WOOD_PICKAXE, ToolTier.WOOD, 0xFFB0844E.toInt(), 0xFF6B4728.toInt())
        registerToolSet(ItemId.STONE_PICKAXE, ToolTier.STONE, 0xFF9CA3AF.toInt(), 0xFF4B5563.toInt())
        registerToolSet(ItemId.COPPER_PICKAXE, ToolTier.COPPER, 0xFFE07A4B.toInt(), 0xFF9A4424.toInt())
        registerToolSet(ItemId.IRON_PICKAXE, ToolTier.IRON, 0xFFE2E8F0.toInt(), 0xFF64748B.toInt())
        registerToolSet(ItemId.GOLD_PICKAXE, ToolTier.GOLD, 0xFFFCD34D.toInt(), 0xFFB45309.toInt())
        registerToolSet(ItemId.DIAMOND_PICKAXE, ToolTier.DIAMOND, 0xFF22D3EE.toInt(), 0xFF0E7490.toInt())
        registerToolSet(ItemId.VOID_PICKAXE, ToolTier.VOID, 0xFFA78BFA.toInt(), 0xFF34D399.toInt())
        reg(ItemDef(ItemId.DRAGON_SWORD, "Dragonblade", ItemCategory.WEAPON, maxStack = 1, toolType = ToolType.SWORD, toolTier = ToolTier.DRAGON, attackDamage = ToolTier.DRAGON.swordDmg, primaryColor = 0xFFE879F9.toInt(), secondaryColor = 0xFF581C87.toInt(), iconStyle = IconStyle.SWORD))

        // Shears, Hoes, Bow, Compass & Fishing Rod
        reg(ItemDef(ItemId.SHEARS, "Shears", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.SHEARS, toolTier = ToolTier.IRON, attackDamage = 2f, primaryColor = 0xFFE2E8F0.toInt(), secondaryColor = 0xFF64748B.toInt(), iconStyle = IconStyle.SHEARS))
        reg(ItemDef(ItemId.WOOD_HOE, "Wood Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.WOOD, attackDamage = 2f, primaryColor = 0xFFB0844E.toInt(), secondaryColor = 0xFF6B4728.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.STONE_HOE, "Stone Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.STONE, attackDamage = 2f, primaryColor = 0xFF9CA3AF.toInt(), secondaryColor = 0xFF4B5563.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.COPPER_HOE, "Copper Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.COPPER, attackDamage = 2.8f, primaryColor = 0xFFE07A4B.toInt(), secondaryColor = 0xFF9A4424.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.IRON_HOE, "Iron Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.IRON, attackDamage = 3f, primaryColor = 0xFFE2E8F0.toInt(), secondaryColor = 0xFF64748B.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.GOLD_HOE, "Gold Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.GOLD, attackDamage = 2.5f, primaryColor = 0xFFFCD34D.toInt(), secondaryColor = 0xFFB45309.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.DIAMOND_HOE, "Diamond Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.DIAMOND, attackDamage = 3f, primaryColor = 0xFF22D3EE.toInt(), secondaryColor = 0xFF0E7490.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.VOID_HOE, "Void Hoe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.HOE, toolTier = ToolTier.VOID, attackDamage = 4f, primaryColor = 0xFFA78BFA.toInt(), secondaryColor = 0xFF34D399.toInt(), iconStyle = IconStyle.HOE))
        reg(ItemDef(ItemId.BOW, "Bow", ItemCategory.WEAPON, maxStack = 1, toolTier = ToolTier.WOOD, attackDamage = 7.0f, primaryColor = 0xFF9A6A3B.toInt(), secondaryColor = 0xFFE5E7EB.toInt(), iconStyle = IconStyle.BOW))
        reg(ItemDef(ItemId.COMPASS, "Compass", ItemCategory.TOOL, maxStack = 1, primaryColor = 0xFFCBD5E1.toInt(), secondaryColor = 0xFFEF4444.toInt(), iconStyle = IconStyle.COMPASS))
        reg(ItemDef(ItemId.FISHING_ROD, "Fishing Rod", ItemCategory.TOOL, maxStack = 1, toolTier = ToolTier.WOOD, primaryColor = 0xFF9A6A3B.toInt(), secondaryColor = 0xFFE5E7EB.toInt(), iconStyle = IconStyle.FISHING_ROD))

        // Armor
        registerArmorSet(ItemId.LEATHER_HELMET, "Leather", 0.75f, 0xFFB4693E.toInt(), 0xFF6C391D.toInt())
        registerArmorSet(ItemId.COPPER_HELMET, "Copper", 1.25f, 0xFFE07A4B.toInt(), 0xFF9A4424.toInt())
        registerArmorSet(ItemId.IRON_HELMET, "Iron", 1.5f, 0xFFCBD5E1.toInt(), 0xFF64748B.toInt())
        registerArmorSet(ItemId.GOLD_HELMET, "Gold", 1.15f, 0xFFFCD34D.toInt(), 0xFFB45309.toInt())
        registerArmorSet(ItemId.DIAMOND_HELMET, "Diamond", 2.5f, 0xFF22D3EE.toInt(), 0xFF0E7490.toInt())
        registerArmorSet(ItemId.VOID_HELMET, "Void", 3.5f, 0xFFA78BFA.toInt(), 0xFF34D399.toInt())
        registerArmorSet(ItemId.DRAGON_HELMET, "Dragonscale", 4.5f, 0xFFE879F9.toInt(), 0xFF581C87.toInt())

        // 12 Named Collectible Painting Variants (350..361)
        PAINTING_VARIANTS.forEachIndexed { idx, spec ->
            reg(
                ItemDef(
                    id = ItemId.PAINTING_POOL_START + idx,
                    name = "Painting: ${spec.title}",
                    category = ItemCategory.BLOCK,
                    maxStack = 16,
                    placeBlockId = BlockId.PAINTING,
                    primaryColor = spec.primaryColor,
                    secondaryColor = spec.secondaryColor,
                    iconStyle = IconStyle.PAINTING,
                )
            )
        }

        // Boss Altar Orbs
        reg(ItemDef(ItemId.ORB_MEADOW, "Moss Orb", ItemCategory.ORB, maxStack = 16, primaryColor = 0xFF4ADE80.toInt(), secondaryColor = 0xFF166534.toInt(), iconStyle = IconStyle.ORB, bossTier = 0))
        reg(ItemDef(ItemId.ORB_CAVERN, "Iron Orb", ItemCategory.ORB, maxStack = 16, primaryColor = 0xFF93C5FD.toInt(), secondaryColor = 0xFF334155.toInt(), iconStyle = IconStyle.ORB, bossTier = 1))
        reg(ItemDef(ItemId.ORB_OASIS, "Tide Orb", ItemCategory.ORB, maxStack = 16, primaryColor = 0xFF2DD4BF.toInt(), secondaryColor = 0xFF115E59.toInt(), iconStyle = IconStyle.ORB, bossTier = 2))
        reg(ItemDef(ItemId.ORB_NETHER, "Cinder Orb", ItemCategory.ORB, maxStack = 16, primaryColor = 0xFFFB923C.toInt(), secondaryColor = 0xFF991B1B.toInt(), iconStyle = IconStyle.ORB, bossTier = 3))
        reg(ItemDef(ItemId.ORB_VOID, "Void Orb", ItemCategory.ORB, maxStack = 16, primaryColor = 0xFFC084FC.toInt(), secondaryColor = 0xFF4C1D95.toInt(), iconStyle = IconStyle.ORB, bossTier = 4))

        // Biome Seed Bags & Overworld Biome Seeds
        reg(ItemDef(ItemId.RANDOM_SEED_BAG, "Random Seed Bag", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFFC2955B.toInt(), secondaryColor = 0xFF34D399.toInt(), iconStyle = IconStyle.SEED_BAG))
        reg(ItemDef(ItemId.BIOME_SEED_PLAINS, "Plains Meadow Seed", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFF4ADE80.toInt(), secondaryColor = 0xFF166534.toInt(), iconStyle = IconStyle.BIOME_SEED))
        reg(ItemDef(ItemId.BIOME_SEED_DESERT, "Desert Oasis Seed", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFFFBBF24.toInt(), secondaryColor = 0xFFB45309.toInt(), iconStyle = IconStyle.BIOME_SEED))
        reg(ItemDef(ItemId.BIOME_SEED_TAIGA, "Snowy Taiga Seed", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFF7DD3FC.toInt(), secondaryColor = 0xFF0369A1.toInt(), iconStyle = IconStyle.BIOME_SEED))
        reg(ItemDef(ItemId.BIOME_SEED_SWAMP, "Swamp Bog Seed", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFF34D399.toInt(), secondaryColor = 0xFF3F6212.toInt(), iconStyle = IconStyle.BIOME_SEED))
        reg(ItemDef(ItemId.BIOME_SEED_JUNGLE, "Jungle Canopy Seed", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFF84CC16.toInt(), secondaryColor = 0xFF14532D.toInt(), iconStyle = IconStyle.BIOME_SEED))
        reg(ItemDef(ItemId.BIOME_SEED_OCEAN, "Ocean Reef Seed", ItemCategory.MATERIAL, maxStack = 16, primaryColor = 0xFF2DD4BF.toInt(), secondaryColor = 0xFF0F766E.toInt(), iconStyle = IconStyle.BIOME_SEED))

        // Time Freeze Scavenger Arsenal & Supplies (420..435)
        val steel = 0xFF566270.toInt()
        val steelDark = 0xFF282F38.toInt()
        val olive = 0xFF5E6D3E.toInt()
        val oliveDark = 0xFF394226.toInt()
        val brass = 0xFFC89E44.toInt()
        val brassDark = 0xFF7B5C21.toInt()
        reg(ItemDef(ItemId.PISTOL, "Pistol", ItemCategory.WEAPON, maxStack = 1, attackDamage = 7.5f, primaryColor = steel, secondaryColor = brass, iconStyle = IconStyle.PISTOL, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.SHOTGUN, "Shotgun", ItemCategory.WEAPON, maxStack = 1, attackDamage = 17.5f, primaryColor = olive, secondaryColor = steelDark, iconStyle = IconStyle.SHOTGUN, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.RIFLE, "Rifle", ItemCategory.WEAPON, maxStack = 1, attackDamage = 14.0f, primaryColor = steel, secondaryColor = olive, iconStyle = IconStyle.RIFLE, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.AMMO_9MM, "9mm Ammo", ItemCategory.MATERIAL, maxStack = 64, primaryColor = olive, secondaryColor = brass, iconStyle = IconStyle.AMMO_BOX, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.SHOTGUN_SHELLS, "Shotgun Shells", ItemCategory.MATERIAL, maxStack = 64, primaryColor = 0xFFB83A32.toInt(), secondaryColor = brass, iconStyle = IconStyle.SHELL, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.RIFLE_ROUNDS, "Rifle Rounds", ItemCategory.MATERIAL, maxStack = 64, primaryColor = brass, secondaryColor = steelDark, iconStyle = IconStyle.AMMO_BOX, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.CROWBAR, "Crowbar", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.PICKAXE, toolTier = ToolTier.IRON, attackDamage = 6.0f, primaryColor = 0xFF9F352E.toInt(), secondaryColor = steel, iconStyle = IconStyle.CROWBAR, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.FLASHLIGHT, "Flashlight", ItemCategory.TOOL, maxStack = 1, primaryColor = steel, secondaryColor = 0xFFFDE68A.toInt(), iconStyle = IconStyle.FLASHLIGHT, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.FRAG_GRENADE, "Frag Grenade", ItemCategory.WEAPON, maxStack = 16, attackDamage = 16.0f, primaryColor = olive, secondaryColor = brass, iconStyle = IconStyle.GRENADE, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.BANDAGE, "Bandage", ItemCategory.FOOD, maxStack = 16, healAmount = 6.0f, primaryColor = 0xFFF1ECE1.toInt(), secondaryColor = 0xFFC53D36.toInt(), iconStyle = IconStyle.BANDAGE, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.MEDKIT, "Medkit", ItemCategory.FOOD, maxStack = 4, healAmount = 14.0f, primaryColor = 0xFFF4F1EA.toInt(), secondaryColor = 0xFFC53D36.toInt(), iconStyle = IconStyle.MEDKIT, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.CANNED_FOOD, "Canned Food", ItemCategory.FOOD, maxStack = 16, healAmount = 2.0f, hungerAmount = 7.0f, primaryColor = olive, secondaryColor = steel, iconStyle = IconStyle.CAN_FOOD, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.WATER_BOTTLE, "Water Bottle", ItemCategory.FOOD, maxStack = 16, hungerAmount = 4.0f, primaryColor = 0xFF56B4D3.toInt(), secondaryColor = oliveDark, iconStyle = IconStyle.WATER_BOTTLE, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.SCRAP_METAL, "Scrap Metal", ItemCategory.MATERIAL, maxStack = 64, primaryColor = steel, secondaryColor = brassDark, iconStyle = IconStyle.SCRAP_METAL, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.DUCT_TAPE, "Duct Tape", ItemCategory.MATERIAL, maxStack = 32, primaryColor = 0xFF94A0AD.toInt(), secondaryColor = steelDark, iconStyle = IconStyle.DUCT_TAPE, scope = ContentScope.CDDA))
        reg(ItemDef(ItemId.BATTERY, "Battery", ItemCategory.MATERIAL, maxStack = 16, primaryColor = olive, secondaryColor = brass, iconStyle = IconStyle.BATTERY, scope = ContentScope.CDDA))

        // CDDA base crafting resources (436..444)
        CddaItemCatalog.registerAll(::reg)
    }

    private fun registerToolSet(baseId: Int, tier: ToolTier, primary: Int, secondary: Int) {
        reg(ItemDef(baseId, "${tier.label} Pick", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.PICKAXE, toolTier = tier, attackDamage = tier.swordDmg * 0.6f, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.PICKAXE))
        reg(ItemDef(baseId + 1, "${tier.label} Axe", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.AXE, toolTier = tier, attackDamage = tier.swordDmg * 0.85f, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.AXE))
        reg(ItemDef(baseId + 2, "${tier.label} Shovel", ItemCategory.TOOL, maxStack = 1, toolType = ToolType.SHOVEL, toolTier = tier, attackDamage = tier.swordDmg * 0.5f, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.SHOVEL))
        reg(ItemDef(baseId + 3, "${tier.label} Sword", ItemCategory.WEAPON, maxStack = 1, toolType = ToolType.SWORD, toolTier = tier, attackDamage = tier.swordDmg, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.SWORD))
    }

    private fun registerArmorSet(baseId: Int, prefix: String, defEach: Float, primary: Int, secondary: Int) {
        val isLeather = prefix.equals("Leather", ignoreCase = true)
        val warmBase = if (isLeather) 3.8f else 2.2f
        val waterRes = if (isLeather) 0.45f else 0.65f
        val breath = if (isLeather) 0.72f else 0.40f
        reg(ItemDef(baseId, "$prefix Helm", ItemCategory.ARMOR, maxStack = 1, armorSlot = ArmorSlot.HELMET, armorDefense = defEach * 0.85f, warmthC = warmBase * 0.75f, waterResistance = waterRes, breathability = breath, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.ARMOR))
        reg(ItemDef(baseId + 1, "$prefix Chest", ItemCategory.ARMOR, maxStack = 1, armorSlot = ArmorSlot.CHEST, armorDefense = defEach * 1.4f, warmthC = warmBase * 1.55f, waterResistance = waterRes, breathability = breath, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.ARMOR))
        reg(ItemDef(baseId + 2, "$prefix Legs", ItemCategory.ARMOR, maxStack = 1, armorSlot = ArmorSlot.LEGS, armorDefense = defEach * 1.15f, warmthC = warmBase * 1.15f, waterResistance = waterRes, breathability = breath, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.ARMOR))
        reg(ItemDef(baseId + 3, "$prefix Boots", ItemCategory.ARMOR, maxStack = 1, armorSlot = ArmorSlot.BOOTS, armorDefense = defEach * 0.7f, warmthC = warmBase * 0.85f, waterResistance = (waterRes + 0.15f).coerceAtMost(0.95f), breathability = breath, primaryColor = primary, secondaryColor = secondary, iconStyle = IconStyle.ARMOR))
    }

    private fun reg(def: ItemDef) {
        val scoped = if (def.scope == ContentScope.SHARED && def.id !in 1..BlockId.MAX_ID) {
            def.copy(scope = ContentScope.FANTASY)
        } else {
            def
        }
        map[scoped.id] = scoped
    }

    fun paintingVariantForItemId(itemId: Int): Int =
        if (itemId in ItemId.PAINTING_POOL_START until (ItemId.PAINTING_POOL_START + ItemId.PAINTING_POOL_COUNT)) {
            itemId - ItemId.PAINTING_POOL_START
        } else 0

    fun paintingItemIdForVariant(variant: Int): Int =
        ItemId.PAINTING_POOL_START + variant.coerceIn(0, ItemId.PAINTING_POOL_COUNT - 1)

    fun paintingTitleForVariant(variant: Int): String =
        PAINTING_VARIANTS.getOrNull(variant)?.title ?: "Painting"

    fun get(id: Int): ItemDef? = map[id]

    fun nameOf(id: Int): String = map[id]?.name ?: "Empty"

    fun isPlaceable(id: Int): Boolean = (map[id]?.placeBlockId ?: BlockId.AIR) != BlockId.AIR

    private fun darken(argb: Int, factor: Float): Int {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb ushr 16) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val g = (((argb ushr 8) and 0xFF) * factor).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * factor).toInt().coerceIn(0, 255)
        return (a shl 24) or (r shl 16) or (g shl 8) or b
    }
}
