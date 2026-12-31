package com.example.game.core

/**
 * Pure, stateless Cataclysm rules governing which blocks and furniture zombies may bash
 * and the exact standard-timing damage math for zombie obstacle destruction.
 *
 * Hard guarantees:
 * - Stone, masonry, brick, concrete, asphalt, metal, steel, power-grid machinery,
 *   and all reinforced blocks are strictly immune (zero damage from any variant).
 * - Normal zombies break eligible blocks at the exact standard Cataclysm bare-hand
 *   destruction duration defined by [CddaBlockDestructionRules.bruteForceSeconds].
 * - Brutes (1.65x) and Armored Hulks (2.25x) bash eligible blocks faster, and multiple
 *   zombies naturally stack damage on the shared [BlockDamageSystem] durability pool.
 */
object CddaZombieBashingRules {

    const val NORMAL_VARIANT_SPEED_MULT: Float = 1.0f
    const val BRUTE_SPEED_MULT: Float = 1.65f
    const val HULK_SPEED_MULT: Float = 2.25f

    /**
     * Explicit allowlist of wood, glass, drywall, and soft wooden furniture/structures
     * that zombies can bash in Cataclysm mode.
     *
     * Every stone, masonry, concrete, asphalt, metal, steel, heavy electronics, terrain,
     * and reinforced block (including [BlockId.REINFORCED_DOOR], [BlockId.REINFORCED_BARRICADE],
     * [BlockId.REINFORCED_FRAME], [BlockId.CHAINLINK_FENCE], [BlockId.IRON_DOOR],
     * [BlockId.BUNKER_DOOR], [BlockId.BUILT_LOCKER], [BlockId.METAL_LOCKER],
     * [BlockId.WOOD_STOVE], [BlockId.SECURITY_SAFE], [BlockId.TOOL_BIN]) returns false.
     */
    fun isZombieBashable(blockId: Byte): Boolean = when (blockId) {
        // Glass & Windows
        BlockId.CRACKED_GLASS,
        BlockId.VOID_GLASS,
        BlockId.SOLAR_GLASS,
        BlockId.WINDOW_CURTAIN_CLOSED,
        // Wooden Doors, Barricades & Wooden Fences (Chainlink Fence is metal -> immune)
        BlockId.WOOD_DOOR,
        BlockId.PLYWOOD_BARRICADE,
        BlockId.FENCE,
        // Drywall & Wooden Structural Walls / Timber / Stairs / Decking
        BlockId.DRYWALL,
        BlockId.BARN_PLANK,
        BlockId.BRIDGE_DECK,
        BlockId.WOOD_STAIRS,
        BlockId.OAK_PLANKS,
        BlockId.BIRCH_PLANKS,
        BlockId.SPRUCE_PLANKS,
        BlockId.JUNGLE_PLANKS,
        BlockId.MANGROVE_PLANKS,
        BlockId.ACACIA_PLANKS,
        BlockId.DARK_OAK_PLANKS,
        BlockId.CHERRY_PLANKS,
        BlockId.PALE_OAK_PLANKS,
        BlockId.BAMBOO_PLANKS,
        BlockId.OAK_LOG,
        BlockId.BIRCH_LOG,
        BlockId.SPRUCE_LOG,
        BlockId.JUNGLE_LOG,
        BlockId.MANGROVE_LOG,
        BlockId.ACACIA_LOG,
        BlockId.DARK_OAK_LOG,
        BlockId.CHERRY_LOG,
        BlockId.PALE_OAK_LOG,
        // Wooden & Soft Furniture, Containers & Workstations (Metal lockers & wood stove -> immune)
        BlockId.CANVAS_COT,
        BlockId.WOODEN_TABLE,
        BlockId.STORAGE_CRATE,
        BlockId.CDDA_BOOKSHELF,
        BlockId.IMPROVISED_WORKBENCH,
        BlockId.SUPPLY_CRATE,
        BlockId.STORE_SHELF,
        BlockId.PARK_BENCH,
        BlockId.BOOKSHELF,
        BlockId.CHEST,
        BlockId.CRAFT_TABLE,
        BlockId.SMOKING_RACK,
        BlockId.BUTCHER_RACK,
        BlockId.WOODEN_CHAIR,
        BlockId.SOFA_COUCH,
        BlockId.BED_FRAME,
        BlockId.DRESSER_CABINET,
        BlockId.OFFICE_DESK,
        // Soft / Wooden Decor & Fixtures
        BlockId.COMMERCIAL_AWNING,
        BlockId.PAINTING,
        BlockId.SIGN,
        BlockId.LADDER -> true

        else -> false
    }

    /**
     * Vertical barriers, doors, windows, walls, and tall furniture that zombies cannot
     * magically step up onto even outdoors — forcing them either to bash through (if eligible)
     * or be held back (if immune).
     */
    fun isNoStepUpObstacle(blockId: Byte): Boolean = when (blockId) {
        BlockId.WOOD_DOOR,
        BlockId.IRON_DOOR,
        BlockId.REINFORCED_DOOR,
        BlockId.BUNKER_DOOR,
        BlockId.PLYWOOD_BARRICADE,
        BlockId.REINFORCED_BARRICADE,
        BlockId.FENCE,
        BlockId.CHAINLINK_FENCE,
        BlockId.CRACKED_GLASS,
        BlockId.VOID_GLASS,
        BlockId.SOLAR_GLASS,
        BlockId.WINDOW_CURTAIN_CLOSED,
        BlockId.DRYWALL,
        BlockId.BARN_PLANK,
        BlockId.OAK_PLANKS,
        BlockId.BIRCH_PLANKS,
        BlockId.SPRUCE_PLANKS,
        BlockId.JUNGLE_PLANKS,
        BlockId.MANGROVE_PLANKS,
        BlockId.ACACIA_PLANKS,
        BlockId.DARK_OAK_PLANKS,
        BlockId.CHERRY_PLANKS,
        BlockId.PALE_OAK_PLANKS,
        BlockId.BAMBOO_PLANKS,
        BlockId.OAK_LOG,
        BlockId.BIRCH_LOG,
        BlockId.SPRUCE_LOG,
        BlockId.JUNGLE_LOG,
        BlockId.MANGROVE_LOG,
        BlockId.ACACIA_LOG,
        BlockId.DARK_OAK_LOG,
        BlockId.CHERRY_LOG,
        BlockId.PALE_OAK_LOG,
        BlockId.STORAGE_CRATE,
        BlockId.SUPPLY_CRATE,
        BlockId.STORE_SHELF,
        BlockId.BOOKSHELF,
        BlockId.CDDA_BOOKSHELF,
        BlockId.CHEST,
        BlockId.CRAFT_TABLE,
        BlockId.IMPROVISED_WORKBENCH,
        BlockId.SMOKING_RACK,
        BlockId.BUTCHER_RACK,
        BlockId.WOODEN_CHAIR,
        BlockId.SOFA_COUCH,
        BlockId.BED_FRAME,
        BlockId.DRESSER_CABINET,
        BlockId.OFFICE_DESK,
        BlockId.WOODEN_TABLE,
        BlockId.PARK_BENCH,
        BlockId.METAL_LOCKER,
        BlockId.BUILT_LOCKER,
        BlockId.TOOL_BIN,
        BlockId.WOOD_STOVE,
        BlockId.SECURITY_SAFE,
        BlockId.REINFORCED_FRAME,
        BlockId.SANDBAG_WALL,
        BlockId.CORRUGATED_STEEL,
        BlockId.SCRAP_PANEL,
        BlockId.URBAN_BRICK,
        BlockId.BRICK_BLOCK,
        BlockId.CINDER_BLOCK,
        BlockId.CONCRETE_BRICK,
        BlockId.AUTODOC_RIG,
        BlockId.FUEL_GENERATOR,
        BlockId.BATTERY_BANK,
        BlockId.POWERED_MINIFRIDGE,
        BlockId.CHARGING_STATION,
        BlockId.COMPUTER_TERMINAL -> true

        else -> false
    }

    /** Speed multiplier relative to standard Cataclysm bare-hand destruction timing. */
    fun variantSpeedMultiplier(variant: ZombieVariant): Float = when (variant) {
        ZombieVariant.SKELETAL_JUGGERNAUT -> HULK_SPEED_MULT * 1.15f
        ZombieVariant.HULK -> HULK_SPEED_MULT
        ZombieVariant.BRUTE -> BRUTE_SPEED_MULT
        else -> NORMAL_VARIANT_SPEED_MULT
    }

    /** Discrete bash cadence (seconds between impacts) for animation, audio, debris, and noise. */
    fun bashSwingIntervalSeconds(variant: ZombieVariant): Float = when (variant) {
        ZombieVariant.RUNNER -> 0.95f
        ZombieVariant.GRABBER,
        ZombieVariant.SCREAMER -> 1.15f
        ZombieVariant.SHOCKER -> 1.20f
        ZombieVariant.SHAMBLER,
        ZombieVariant.SPITTER,
        ZombieVariant.SMOKER,
        ZombieVariant.NECROMANCER -> 1.25f
        ZombieVariant.BOOMER -> 1.32f
        ZombieVariant.BRUTE -> 1.35f
        ZombieVariant.HULK -> 1.45f
        ZombieVariant.SKELETAL_JUGGERNAUT -> 1.52f
    }

    /**
     * Exact standard Cataclysm bare-hand destruction duration in seconds for [blockId],
     * or +Infinity when zombies cannot damage the block.
     */
    fun standardDestructionSeconds(blockId: Byte): Float {
        if (!isZombieBashable(blockId)) return Float.POSITIVE_INFINITY
        return CddaBlockDestructionRules.bruteForceSeconds(
            blockId = blockId,
            heldItemId = 0,
            skills = null,
            cddaSpeed = CddaMovementAndTime.BASE_SPEED,
        )
    }

    /**
     * Effective destruction seconds for a single zombie of [variant] with [armIntegrityMultiplier]
     * (from [CreatureBodyState.attackDamageMultiplier]).
     */
    fun effectiveDestructionSeconds(
        blockId: Byte,
        variant: ZombieVariant,
        armIntegrityMultiplier: Float = 1.0f,
    ): Float {
        val standard = standardDestructionSeconds(blockId)
        if (!standard.isFinite()) return Float.POSITIVE_INFINITY
        val effectiveRate = variantSpeedMultiplier(variant) * armIntegrityMultiplier.coerceIn(0.25f, 1.25f)
        return (standard / effectiveRate).coerceAtLeast(1.0f)
    }

    /**
     * Damage applied on a single discrete bash strike so that cumulative DPS matches
     * [effectiveDestructionSeconds] against [maxBlockHp].
     */
    fun damagePerBashStrike(
        blockId: Byte,
        maxBlockHp: Float,
        variant: ZombieVariant,
        armIntegrityMultiplier: Float = 1.0f,
    ): Float {
        if (!isZombieBashable(blockId) || !maxBlockHp.isFinite() || maxBlockHp <= 0f) return 0f
        val totalSec = effectiveDestructionSeconds(blockId, variant, armIntegrityMultiplier)
        if (!totalSec.isFinite() || totalSec <= 0f) return 0f
        val interval = bashSwingIntervalSeconds(variant)
        return (interval / totalSec) * maxBlockHp
    }

    /** Acoustic loudness (dB) emitted on a zombie bash hit or final breach. */
    fun bashNoiseDb(blockId: Byte, variant: ZombieVariant, brokeBlock: Boolean): Float {
        val profile = CddaBlockDestructionRules.profileFor(blockId)
        val variantBonus = when (variant) {
            ZombieVariant.HULK -> if (brokeBlock) 12f else 9f
            ZombieVariant.BRUTE -> if (brokeBlock) 6f else 5f
            else -> 0f
        }
        return if (brokeBlock) {
            val base = if (BlockRegistry.isGlassBlock(blockId)) 60f else profile.noiseDb
            (base + variantBonus).coerceIn(42f, 76f)
        } else {
            val base = if (BlockRegistry.isGlassBlock(blockId)) 42f else profile.noiseDb * 0.78f
            (base + variantBonus).coerceIn(30f, 66f)
        }
    }

    /** True for structural doors, barricades, and walls (crimson breach warning vs amber for windows/furniture). */
    fun isBreachHighSeverity(blockId: Byte): Boolean = when (blockId) {
        BlockId.WOOD_DOOR,
        BlockId.PLYWOOD_BARRICADE,
        BlockId.DRYWALL,
        BlockId.BARN_PLANK,
        BlockId.OAK_PLANKS,
        BlockId.BIRCH_PLANKS,
        BlockId.SPRUCE_PLANKS,
        BlockId.JUNGLE_PLANKS,
        BlockId.MANGROVE_PLANKS,
        BlockId.ACACIA_PLANKS,
        BlockId.DARK_OAK_PLANKS,
        BlockId.CHERRY_PLANKS,
        BlockId.PALE_OAK_PLANKS,
        BlockId.BAMBOO_PLANKS,
        BlockId.OAK_LOG,
        BlockId.BIRCH_LOG,
        BlockId.SPRUCE_LOG,
        BlockId.JUNGLE_LOG,
        BlockId.MANGROVE_LOG,
        BlockId.ACACIA_LOG,
        BlockId.DARK_OAK_LOG,
        BlockId.CHERRY_LOG,
        BlockId.PALE_OAK_LOG -> true

        else -> false
    }

    /** Returns a concise breach verb matching the smashed block material. */
    fun breachVerb(blockId: Byte): String = when {
        BlockRegistry.isGlassBlock(blockId) -> "shattered"
        blockId == BlockId.WINDOW_CURTAIN_CLOSED || blockId == BlockId.COMMERCIAL_AWNING -> "tore down"
        blockId == BlockId.WOOD_DOOR || blockId == BlockId.PLYWOOD_BARRICADE -> "smashed through"
        else -> "smashed"
    }
}
