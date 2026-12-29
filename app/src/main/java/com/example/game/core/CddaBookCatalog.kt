package com.example.game.core

/**
 * Catalog of reusable CDDA Skill Books, Technical Manuals, Magazines, and Lab/Ordnance File Folders.
 *
 * Rules:
 * - Each book/folder stays in the world as a physical reusable item.
 * - Studying a chapter consumes in-game time, requires sufficient light & Focus, and grants
 *   Skill XP ONLY up to that book's [maxSkillLevel] cap (and requires [minSkillLevel] to grasp).
 * - Basic Tier-0/1 recipes remain unlocked for every crafting skill from Day 1.
 * - Mid, High, and Endgame recipes mapped to a book/folder require that book/folder to be
 *   carried in the player's inventory OR nearby (within 5 tiles on the ground or in a nearby
 *   container/bookshelf) while crafting.
 */
data class CddaBookSpec(
    val itemId: Int,
    val title: String,
    val shortTag: String,
    val tier: CddaUnlockTier,
    val targetSkill: SkillId,
    val minSkillLevel: Int,
    val maxSkillLevel: Int,
    val chapterSeconds: Float,
    val xpPerChapter: Int,
    val moraleBonus: Int,
    val unlockedRecipeIds: Set<String>,
    val primaryColor: Int,
    val secondaryColor: Int,
    val isFolder: Boolean = false,
    val unlocksMartialArt: MartialArtStyleId? = null,
    val customIconStyle: IconStyle? = null,
) {
    val iconStyle: IconStyle get() = customIconStyle ?: if (isFolder) IconStyle.FILE_FOLDER else IconStyle.SKILL_BOOK
}

sealed interface BookStudyCheck {
    data object Ready : BookStudyCheck
    data class Blocked(val reason: String, val accentHex: Long = 0xFFF59E0B) : BookStudyCheck
}

object CddaBookCatalog {
    const val NEARBY_BOOK_RADIUS = 5.5f
    const val MIN_READ_LIGHT = 0.28f
    const val MIN_READ_FOCUS = 20

    val ALL_BOOKS: List<CddaBookSpec> = listOf(
        CddaBookSpec(
            itemId = ItemId.BOOK_SURVIVAL_GUIDE,
            title = "Preservation & Field Manual",
            shortTag = "FOOD 0-4",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.FOOD_HANDLING,
            minSkillLevel = 0,
            maxSkillLevel = 4,
            chapterSeconds = 2.8f,
            xpPerChapter = 36,
            moraleBonus = 6,
            unlockedRecipeIds = setOf("cdda_smoked_ration", "cdda_preserved_meal", "cdda_canned_stew", "cdda_berry_jam", "cdda_pickled_herbs"),
            primaryColor = 0xFF3E6B48.toInt(),
            secondaryColor = 0xFFE6D5A7.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_WORKSHOP_MANUAL,
            title = "Workshop Fabrication Guide",
            shortTag = "FAB 0-4",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.FABRICATION,
            minSkillLevel = 0,
            maxSkillLevel = 4,
            chapterSeconds = 3.0f,
            xpPerChapter = 38,
            moraleBonus = 4,
            unlockedRecipeIds = setOf("cdda_reinforced_crowbar", "cdda_pike", "cdda_chainlink", "cdda_steel_hardware"),
            primaryColor = 0xFF7C4A27.toInt(),
            secondaryColor = 0xFFF2C97D.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_TAILORING_MAGAZINE,
            title = "Tactical Stitching Monthly",
            shortTag = "TAILOR 0-4",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.TAILORING,
            minSkillLevel = 0,
            maxSkillLevel = 4,
            chapterSeconds = 2.5f,
            xpPerChapter = 35,
            moraleBonus = 8,
            unlockedRecipeIds = setOf(
                "cdda_repair_kit",
                "cdda_scavenger_backpack",
                "cdda_padded_vest",
                "cdda_cargo_pants",
                "cdda_leather_jacket",
                "cdda_tactical_gloves",
                "cdda_hiking_pack",
                "cdda_kevlar_plate",
            ),
            primaryColor = 0xFF8A3B52.toInt(),
            secondaryColor = 0xFFFDE68A.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_FIRST_AID_MANUAL,
            title = "Field Trauma & Triage Manual",
            shortTag = "MED 0-4",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.HEALTH_CARE,
            minSkillLevel = 0,
            maxSkillLevel = 4,
            chapterSeconds = 3.0f,
            xpPerChapter = 38,
            moraleBonus = 5,
            unlockedRecipeIds = setOf("cdda_medkit", "cdda_splint", "cdda_painkillers", "cdda_gas_mask"),
            primaryColor = 0xFFB91C1C.toInt(),
            secondaryColor = 0xFFF8FAFC.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_ELECTRONICS_TEXTBOOK,
            title = "Applied Circuitry Textbook",
            shortTag = "ELEC 1-6",
            tier = CddaUnlockTier.HIGH,
            targetSkill = SkillId.ELECTRONICS,
            minSkillLevel = 1,
            maxSkillLevel = 6,
            chapterSeconds = 3.6f,
            xpPerChapter = 44,
            moraleBonus = 3,
            unlockedRecipeIds = setOf("cdda_signal_radio", "cdda_welding_torch", "cdda_flashlight"),
            primaryColor = 0xFF1D4ED8.toInt(),
            secondaryColor = 0xFF93C5FD.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_MECHANICS_MANUAL,
            title = "Heavy Mechanics & Lockworks",
            shortTag = "MECH 1-6",
            tier = CddaUnlockTier.HIGH,
            targetSkill = SkillId.MECHANICS,
            minSkillLevel = 1,
            maxSkillLevel = 6,
            chapterSeconds = 3.6f,
            xpPerChapter = 44,
            moraleBonus = 3,
            unlockedRecipeIds = setOf("cdda_engine_part", "cdda_lockpick_kit", "cdda_reinforced_frame"),
            primaryColor = 0xFF334155.toInt(),
            secondaryColor = 0xFFF59E0B.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_GUNSMITH_DIGEST,
            title = "Gunsmith & Handloader Digest",
            shortTag = "GUNS 1-6",
            tier = CddaUnlockTier.HIGH,
            targetSkill = SkillId.MARKSMANSHIP,
            minSkillLevel = 1,
            maxSkillLevel = 6,
            chapterSeconds = 3.4f,
            xpPerChapter = 42,
            moraleBonus = 5,
            unlockedRecipeIds = setOf("cdda_gun_cleaning_kit", "cdda_mag_9mm", "cdda_mag_smg", "cdda_mag_rifle", "cdda_rifle_rounds", "cdda_smg"),
            primaryColor = 0xFF475569.toInt(),
            secondaryColor = 0xFFD97706.toInt(),
        ),
        CddaBookSpec(
            itemId = ItemId.FOLDER_PHARMA_DOSSIER,
            title = "Clinic Pharma File Folder",
            shortTag = "SCI 1-6",
            tier = CddaUnlockTier.HIGH,
            targetSkill = SkillId.APPLIED_SCIENCE,
            minSkillLevel = 1,
            maxSkillLevel = 6,
            chapterSeconds = 3.6f,
            xpPerChapter = 46,
            moraleBonus = 2,
            unlockedRecipeIds = setOf("cdda_antiseptic_vial", "cdda_trauma_kit", "cdda_antibiotics", "cdda_refined_alloy"),
            primaryColor = 0xFFD4B483.toInt(),
            secondaryColor = 0xFF10B981.toInt(),
            isFolder = true,
        ),
        CddaBookSpec(
            itemId = ItemId.FOLDER_MILITARY_ORDNANCE,
            title = "Ordnance Spec File Folder",
            shortTag = "ORD 2-9",
            tier = CddaUnlockTier.ENDGAME,
            targetSkill = SkillId.LAUNCHERS,
            minSkillLevel = 2,
            maxSkillLevel = 9,
            chapterSeconds = 4.2f,
            xpPerChapter = 54,
            moraleBonus = 2,
            unlockedRecipeIds = setOf("cdda_frag_grenade", "cdda_grenade_40mm", "cdda_grenade_launcher", "cdda_kevlar_vest", "cdda_steel_helmet"),
            primaryColor = 0xFF556B2F.toInt(),
            secondaryColor = 0xFFEF4444.toInt(),
            isFolder = true,
        ),
        CddaBookSpec(
            itemId = ItemId.FOLDER_LAB_SYNTHESIS,
            title = "Lab Synthesis Dossier",
            shortTag = "LAB 2-10",
            tier = CddaUnlockTier.ENDGAME,
            targetSkill = SkillId.COMPUTERS,
            minSkillLevel = 2,
            maxSkillLevel = 10,
            chapterSeconds = 4.4f,
            xpPerChapter = 56,
            moraleBonus = 4,
            unlockedRecipeIds = setOf("cdda_glowstick", "cdda_chemical_reagent"),
            primaryColor = 0xFF1E3A8A.toInt(),
            secondaryColor = 0xFF38BDF8.toInt(),
            isFolder = true,
        ),
        // Book-Unlocked Martial Arts Manuals
        CddaBookSpec(
            itemId = ItemId.BOOK_MA_BRAWLING,
            title = "Street Brawling Manual",
            shortTag = "STYLE · BRAWL",
            tier = CddaUnlockTier.BASIC,
            targetSkill = SkillId.MELEE,
            minSkillLevel = 0,
            maxSkillLevel = 3,
            chapterSeconds = 2.2f,
            xpPerChapter = 30,
            moraleBonus = 6,
            unlockedRecipeIds = emptySet(),
            primaryColor = 0xFF991B1B.toInt(),
            secondaryColor = 0xFFFCA5A5.toInt(),
            unlocksMartialArt = MartialArtStyleId.BRAWLING,
            customIconStyle = IconStyle.BOOK_MA_BRAWLING,
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_MA_BOXING,
            title = "Sweet Science Boxing",
            shortTag = "STYLE · BOXING",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.DODGE,
            minSkillLevel = 0,
            maxSkillLevel = 4,
            chapterSeconds = 2.6f,
            xpPerChapter = 34,
            moraleBonus = 7,
            unlockedRecipeIds = emptySet(),
            primaryColor = 0xFF1D4ED8.toInt(),
            secondaryColor = 0xFF93C5FD.toInt(),
            unlocksMartialArt = MartialArtStyleId.BOXING,
            customIconStyle = IconStyle.BOOK_MA_BOXING,
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_MA_KRAV_MAGA,
            title = "Krav Maga Field Manual",
            shortTag = "STYLE · KRAV",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.MELEE,
            minSkillLevel = 0,
            maxSkillLevel = 5,
            chapterSeconds = 2.8f,
            xpPerChapter = 38,
            moraleBonus = 6,
            unlockedRecipeIds = emptySet(),
            primaryColor = 0xFF4D7C0F.toInt(),
            secondaryColor = 0xFFD9F99D.toInt(),
            unlocksMartialArt = MartialArtStyleId.KRAV_MAGA,
            customIconStyle = IconStyle.BOOK_MA_KRAV_MAGA,
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_MA_ESKRIMA,
            title = "Eskrima Stick & Blade",
            shortTag = "STYLE · ESKRIMA",
            tier = CddaUnlockTier.MID,
            targetSkill = SkillId.MELEE,
            minSkillLevel = 0,
            maxSkillLevel = 5,
            chapterSeconds = 2.7f,
            xpPerChapter = 36,
            moraleBonus = 7,
            unlockedRecipeIds = emptySet(),
            primaryColor = 0xFFB45309.toInt(),
            secondaryColor = 0xFFFDE68A.toInt(),
            unlocksMartialArt = MartialArtStyleId.ESKRIMA,
            customIconStyle = IconStyle.BOOK_MA_ESKRIMA,
        ),
        CddaBookSpec(
            itemId = ItemId.BOOK_MA_SWORDSMANSHIP,
            title = "Fior di Battaglia",
            shortTag = "STYLE · SWORD",
            tier = CddaUnlockTier.HIGH,
            targetSkill = SkillId.MELEE,
            minSkillLevel = 0,
            maxSkillLevel = 6,
            chapterSeconds = 3.2f,
            xpPerChapter = 42,
            moraleBonus = 8,
            unlockedRecipeIds = emptySet(),
            primaryColor = 0xFF6B21A8.toInt(),
            secondaryColor = 0xFFE9D5FF.toInt(),
            unlocksMartialArt = MartialArtStyleId.MEDIEVAL_SWORDSMANSHIP,
            customIconStyle = IconStyle.BOOK_MA_SWORDSMANSHIP,
        ),
    )

    private val byItemId: Map<Int, CddaBookSpec> = ALL_BOOKS.associateBy { it.itemId }

    private val recipeToBooks: Map<String, List<CddaBookSpec>> = buildMap {
        val grouped = HashMap<String, MutableList<CddaBookSpec>>()
        for (book in ALL_BOOKS) {
            for (rid in book.unlockedRecipeIds) {
                grouped.getOrPut(rid) { mutableListOf() }.add(book)
            }
        }
        putAll(grouped)
    }

    fun isBook(itemId: Int): Boolean = byItemId.containsKey(itemId)

    fun specFor(itemId: Int): CddaBookSpec? = byItemId[itemId]

    fun requiredBooksForRecipe(recipeId: String): List<CddaBookSpec> =
        recipeToBooks[recipeId].orEmpty()

    /**
     * Returns true if [recipeId] is either a Day-1 BASIC recipe (no book required) OR
     * at least one of its required reference books is in [availableBookIds] (carried or nearby).
     */
    fun isRecipeUnlockedByBooks(recipeId: String, availableBookIds: Set<Int>): Boolean {
        val req = recipeToBooks[recipeId]
        if (req.isNullOrEmpty()) return true
        return req.any { it.itemId in availableBookIds }
    }

    /** Returns the unlock tier derived from the book catalog (BASIC if no book gates it). */
    fun unlockTierForRecipe(recipeId: String): CddaUnlockTier {
        val req = recipeToBooks[recipeId] ?: return CddaUnlockTier.BASIC
        return req.minByOrNull { it.tier.ordinal }?.tier ?: CddaUnlockTier.BASIC
    }

    /** Validates whether the player can study a chapter of [spec] under current skill, light, and focus. */
    fun checkCanStudy(
        spec: CddaBookSpec,
        currentSkillLevel: Int,
        ambientLight: Float,
        focus: Int,
        alreadyUnlockedStyle: Boolean = false,
    ): BookStudyCheck {
        if (ambientLight < MIN_READ_LIGHT) {
            return BookStudyCheck.Blocked("Too dark to read — use a flashlight, campfire, or daylight")
        }
        if (focus < MIN_READ_FOCUS) {
            return BookStudyCheck.Blocked("Focus too low ($focus) to study — rest or raise morale")
        }
        if (currentSkillLevel < spec.minSkillLevel) {
            return BookStudyCheck.Blocked(
                "Requires ${spec.targetSkill.label} Lv.${spec.minSkillLevel} to comprehend ${spec.title}",
            )
        }
        if (spec.unlocksMartialArt != null && !alreadyUnlockedStyle) {
            return BookStudyCheck.Ready
        }
        if (currentSkillLevel >= spec.maxSkillLevel) {
            return BookStudyCheck.Blocked(
                "Mastered ${spec.targetSkill.label} up to Lv.${spec.maxSkillLevel} (still works as a crafting reference)",
                accentHex = 0xFF34D399,
            )
        }
        return BookStudyCheck.Ready
    }
}
