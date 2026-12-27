package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * CDDA Tier 3A Character Creation engine: Base Stats (STR/DEX/INT/PER), 8 Starting Professions,
 * 16 Positive/Negative Traits with mutual exclusions, 3 Creation Modes (Point-Buy, Quick Presets,
 * Freeform), effective stat derivation, and compact save serialization.
 */
const val CDDA_TIER3A_SAVE_VERSION = 2
const val CDDA_TIER3B_SAVE_VERSION = 3
const val CDDA_TIER4_SAVE_VERSION = 4
const val CDDA_TIER5_SAVE_VERSION = 5

enum class CharacterCreationMode(val label: String, val badge: String) {
    POINT_BUY("Point-Buy", "12 PTS"),
    PRESET("Quick Presets", "CURATED"),
    FREEFORM("Freeform", "SANDBOX"),
}

enum class CddaProfessionId(
    val label: String,
    val pointCost: Int,
    val tagline: String,
    val accentHex: Long,
    val presetStr: Int,
    val presetDex: Int,
    val presetInt: Int,
    val presetPer: Int,
    val presetTraits: Set<CddaTraitId>,
    val startingSkills: Map<SkillId, Int>,
    val startingClothing: List<Int>,
    val startingGear: List<Pair<Int, Int>>,
) {
    EVACUEE(
        label = "Evacuee Survivor",
        pointCost = 0,
        tagline = "Balanced shelter evacuee with layered everyday gear and reliable survival basics.",
        accentHex = 0xFF38BDF8,
        presetStr = 9,
        presetDex = 9,
        presetInt = 9,
        presetPer = 9,
        presetTraits = setOf(CddaTraitId.PACKMULE, CddaTraitId.QUICK_LEARNER, CddaTraitId.HEAVY_SLEEPER),
        startingSkills = mapOf(SkillId.SURVIVAL to 1),
        startingClothing = listOf(
            ItemId.CLOTH_HOOD,
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.PADDED_VEST,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.CROWBAR to 1,
            ItemId.FLASHLIGHT to 1,
            ItemId.WATER_BOTTLE to 2,
            ItemId.CANNED_FOOD to 2,
            ItemId.BANDAGE to 2,
            ItemId.SEWING_KIT to 1,
        ),
    ),
    BRAWLER(
        label = "Street Brawler",
        pointCost = 1,
        tagline = "Hard-hitting close-quarters fighter clad in heavy leather with strong melee instincts.",
        accentHex = 0xFFEF4444,
        presetStr = 12,
        presetDex = 10,
        presetInt = 7,
        presetPer = 8,
        presetTraits = setOf(CddaTraitId.TOUGH, CddaTraitId.INDEFATIGABLE, CddaTraitId.FAST_METABOLISM),
        startingSkills = mapOf(SkillId.MELEE to 2, SkillId.DODGE to 1, SkillId.CUTTING to 1),
        startingClothing = listOf(
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.LEATHER_JACKET,
            ItemId.TACTICAL_GLOVES,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.COMBAT_KNIFE to 1,
            ItemId.CROWBAR to 1,
            ItemId.PAINKILLERS to 2,
            ItemId.BANDAGE to 2,
            ItemId.WATER_BOTTLE to 1,
        ),
    ),
    BURGLAR(
        label = "Night Burglar",
        pointCost = 2,
        tagline = "Silent urban infiltrator equipped with lockpicks, night vision, and agile footwork.",
        accentHex = 0xFFA78BFA,
        presetStr = 8,
        presetDex = 12,
        presetInt = 9,
        presetPer = 11,
        presetTraits = setOf(CddaTraitId.NIGHT_VISION, CddaTraitId.LIGHT_STEP, CddaTraitId.PARKOUR_EXPERT, CddaTraitId.GLASS_JAW),
        startingSkills = mapOf(SkillId.DEVICES to 2, SkillId.DODGE to 2, SkillId.MELEE to 1),
        startingClothing = listOf(
            ItemId.CLOTH_HOOD,
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.TACTICAL_GLOVES,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.LOCKPICK_KIT to 1,
            ItemId.CROWBAR to 1,
            ItemId.FLASHLIGHT to 1,
            ItemId.COMBAT_KNIFE to 1,
            ItemId.BANDAGE to 1,
            ItemId.WATER_BOTTLE to 1,
        ),
    ),
    MECHANIC(
        label = "Garage Mechanic",
        pointCost = 2,
        tagline = "Skilled fabricator and gearsmith starting with rugged leather and repair kits.",
        accentHex = 0xFFF59E0B,
        presetStr = 11,
        presetDex = 9,
        presetInt = 11,
        presetPer = 8,
        presetTraits = setOf(CddaTraitId.PACKMULE, CddaTraitId.QUICK_LEARNER, CddaTraitId.HEAVY_SLEEPER),
        startingSkills = mapOf(SkillId.MECHANICS to 2, SkillId.FABRICATION to 2, SkillId.TAILORING to 1),
        startingClothing = listOf(
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.LEATHER_JACKET,
            ItemId.TACTICAL_GLOVES,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.WRENCH to 1,
            ItemId.CROWBAR to 1,
            ItemId.REPAIR_KIT to 1,
            ItemId.DUCT_TAPE to 2,
            ItemId.STEEL_HARDWARE to 4,
            ItemId.LEATHER_PATCH to 2,
        ),
    ),
    PARAMEDIC(
        label = "Field Paramedic",
        pointCost = 3,
        tagline = "Trauma specialist carrying full first-aid supplies and clinical triage training.",
        accentHex = 0xFF34D399,
        presetStr = 8,
        presetDex = 10,
        presetInt = 12,
        presetPer = 10,
        presetTraits = setOf(CddaTraitId.FAST_HEALER, CddaTraitId.QUICK_LEARNER, CddaTraitId.WEAK_STOMACH),
        startingSkills = mapOf(SkillId.HEALTH_CARE to 3, SkillId.SURVIVAL to 1, SkillId.TAILORING to 1),
        startingClothing = listOf(
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.PADDED_VEST,
            ItemId.TACTICAL_GLOVES,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.MEDKIT to 1,
            ItemId.TRAUMA_KIT to 1,
            ItemId.BANDAGE to 3,
            ItemId.ANTISEPTIC_VIAL to 2,
            ItemId.SPLINT to 1,
            ItemId.PAINKILLERS to 2,
            ItemId.FLASHLIGHT to 1,
        ),
    ),
    RANGER(
        label = "Park Ranger",
        pointCost = 3,
        tagline = "Wilderness scout equipped with a hiking pack, hunting rifle, and reach spear.",
        accentHex = 0xFF10B981,
        presetStr = 10,
        presetDex = 10,
        presetInt = 8,
        presetPer = 12,
        presetTraits = setOf(CddaTraitId.PARKOUR_EXPERT, CddaTraitId.INDEFATIGABLE, CddaTraitId.FAST_METABOLISM),
        startingSkills = mapOf(SkillId.SURVIVAL to 2, SkillId.MARKSMANSHIP to 2, SkillId.RIFLES to 2, SkillId.FOOD_HANDLING to 1),
        startingClothing = listOf(
            ItemId.CLOTH_HOOD,
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.LEATHER_JACKET,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.HIKING_PACK,
        ),
        startingGear = listOf(
            ItemId.RIFLE to 1,
            ItemId.MAG_RIFLE to 1,
            ItemId.RIFLE_ROUNDS to 10,
            ItemId.SPEAR to 1,
            ItemId.SMOKED_RATION to 2,
            ItemId.WATER_BOTTLE to 2,
        ),
    ),
    POLICE(
        label = "Police Officer",
        pointCost = 4,
        tagline = "Tactical responder wearing a Kevlar vest and combat helmet with service sidearm.",
        accentHex = 0xFF60A5FA,
        presetStr = 10,
        presetDex = 11,
        presetInt = 8,
        presetPer = 11,
        presetTraits = setOf(CddaTraitId.TOUGH, CddaTraitId.HEAVY_SLEEPER),
        startingSkills = mapOf(SkillId.MARKSMANSHIP to 2, SkillId.HANDGUNS to 2, SkillId.MELEE to 1, SkillId.DODGE to 1),
        startingClothing = listOf(
            ItemId.STEEL_HELMET,
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.KEVLAR_VEST,
            ItemId.TACTICAL_GLOVES,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.PISTOL to 1,
            ItemId.MAG_9MM to 2,
            ItemId.AMMO_9MM to 15,
            ItemId.GUN_CLEANING_KIT to 1,
            ItemId.FLASHLIGHT to 1,
            ItemId.BANDAGE to 2,
        ),
    ),
    RESEARCHER(
        label = "Lab Researcher",
        pointCost = 3,
        tagline = "High-intellect scientist equipped with a gas mask, reagents, and lab schematics.",
        accentHex = 0xFF2DD4BF,
        presetStr = 7,
        presetDex = 8,
        presetInt = 14,
        presetPer = 10,
        presetTraits = setOf(CddaTraitId.QUICK_LEARNER, CddaTraitId.NEAR_SIGHTED, CddaTraitId.WEAK_STOMACH),
        startingSkills = mapOf(SkillId.APPLIED_SCIENCE to 2, SkillId.ELECTRONICS to 2, SkillId.COMPUTERS to 2),
        startingClothing = listOf(
            ItemId.GAS_MASK,
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.PADDED_VEST,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.SCAVENGER_BACKPACK,
        ),
        startingGear = listOf(
            ItemId.GLOWSTICK to 3,
            ItemId.BATTERY to 2,
            ItemId.CHEMICAL_REAGENT to 2,
            ItemId.ANTISEPTIC_VIAL to 1,
            ItemId.LAB_BLUEPRINT to 1,
            ItemId.WATER_BOTTLE to 2,
        ),
    ),
}

enum class CddaTraitId(
    val label: String,
    val pointCost: Int,
    val summary: String,
    val conflictsWith: Set<String> = emptySet(),
) {
    // Positive traits (spend points)
    NIGHT_VISION(
        label = "Night Vision",
        pointCost = 2,
        summary = "See and read in dimmer light; wider ambient dark sight.",
        conflictsWith = setOf("NEAR_SIGHTED"),
    ),
    FAST_HEALER(
        label = "Fast Healer",
        pointCost = 2,
        summary = "+50% limb recovery while resting and faster wound mending.",
        conflictsWith = setOf("SLOW_HEALER"),
    ),
    PARKOUR_EXPERT(
        label = "Parkour Expert",
        pointCost = 2,
        summary = "-35% rough-terrain and rubble move cost penalties.",
        conflictsWith = setOf("CLUMSY"),
    ),
    LIGHT_STEP(
        label = "Light Step",
        pointCost = 2,
        summary = "-35% footstep noise decibels while moving or sneaking.",
        conflictsWith = setOf("CLUMSY"),
    ),
    PACKMULE(
        label = "Packmule",
        pointCost = 3,
        summary = "+25% storage volume across all worn pockets and backpacks.",
    ),
    QUICK_LEARNER(
        label = "Quick Learner",
        pointCost = 3,
        summary = "+25% faster book reading and +15% bonus skill XP gain.",
    ),
    INDEFATIGABLE(
        label = "Indefatigable",
        pointCost = 2,
        summary = "+25 max stamina and +20% stamina recovery rate.",
        conflictsWith = setOf("ASTHMATIC"),
    ),
    TOUGH(
        label = "Tough",
        pointCost = 3,
        summary = "+20% maximum HP across all six body zones.",
        conflictsWith = setOf("GLASS_JAW"),
    ),

    // Negative traits (refund points in Point-Buy)
    NEAR_SIGHTED(
        label = "Near-Sighted",
        pointCost = -2,
        summary = "Wider ranged spread and stricter ambient light needed to read.",
        conflictsWith = setOf("NIGHT_VISION"),
    ),
    SLOW_HEALER(
        label = "Slow Healer",
        pointCost = -2,
        summary = "-35% limb HP regeneration during sleep and rest.",
        conflictsWith = setOf("FAST_HEALER"),
    ),
    HEAVY_SLEEPER(
        label = "Heavy Sleeper",
        pointCost = -1,
        summary = "+15% faster fatigue build-up during long waking days.",
    ),
    ASTHMATIC(
        label = "Asthmatic",
        pointCost = -3,
        summary = "-20 max stamina and harsher smoke choking penalties.",
        conflictsWith = setOf("INDEFATIGABLE"),
    ),
    GLASS_JAW(
        label = "Glass Jaw",
        pointCost = -2,
        summary = "-20% maximum Head and Torso HP.",
        conflictsWith = setOf("TOUGH"),
    ),
    CLUMSY(
        label = "Clumsy",
        pointCost = -2,
        summary = "+18% louder footsteps and -15% dodge chance.",
        conflictsWith = setOf("PARKOUR_EXPERT", "LIGHT_STEP"),
    ),
    FAST_METABOLISM(
        label = "Fast Metabolism",
        pointCost = -2,
        summary = "+30% faster hunger and thirst drain.",
    ),
    WEAK_STOMACH(
        label = "Weak Stomach",
        pointCost = -1,
        summary = "Extra nausea and morale penalty from stale food or murky water.",
    ),
    ;

    val isPositive: Boolean get() = pointCost > 0
}

/** Runtime derived multipliers & effective stats computed from [CddaCharacterBuild] + live condition. */
data class EffectiveCharacterStats(
    val strength: Int = 8,
    val dexterity: Int = 8,
    val intelligence: Int = 8,
    val perception: Int = 8,
    val carryWeightCapacityGrams: Int = CddaWeightAndEncumbrance.weightCapacityGrams(8),
    val limbHpMultiplier: Float = 1f,
    val vitalHpMultiplier: Float = 1f,
    val meleeDamageMultiplier: Float = 1f,
    val dodgeBonus: Float = 0f,
    val rangedSpreadMultiplier: Float = 1f,
    val studySpeedMultiplier: Float = 1f,
    val xpGainMultiplier: Float = 1f,
    val craftSuccessBonus: Float = 0f,
    val noiseMultiplier: Float = 1f,
    val terrainMoveCostMultiplier: Float = 1f,
    val pocketVolumeMultiplier: Float = 1f,
    val maxStamina: Float = 100f,
    val staminaRegenMultiplier: Float = 1f,
    val healRateMultiplier: Float = 1f,
    val hungerThirstRateMultiplier: Float = 1f,
    val fatigueRateMultiplier: Float = 1f,
    val readingLightOffset: Float = 0f,
    val smokeVulnerabilityMultiplier: Float = 1f,
    val stomachVulnerabilityMultiplier: Float = 1f,
)

/**
 * Full persistent character build for a CDDA survivor.
 * Supports Point-Buy, Quick Presets, and Freeform creation modes.
 */
data class CddaCharacterBuild(
    val characterId: String = DEFAULT_CHARACTER_ID,
    val characterName: String = "Alex Mercer",
    val creationMode: CharacterCreationMode = CharacterCreationMode.POINT_BUY,
    val strength: Int = BASE_STAT,
    val dexterity: Int = BASE_STAT,
    val intelligence: Int = BASE_STAT,
    val perception: Int = BASE_STAT,
    val profession: CddaProfessionId = CddaProfessionId.EVACUEE,
    val traits: Set<CddaTraitId> = emptySet(),
    val saveVersion: Int = CDDA_TIER5_SAVE_VERSION,
    val selectedWorldUnlocks: Set<String> = emptySet(),
) {
    companion object {
        const val DEFAULT_CHARACTER_ID = "char_default"
        const val STARTING_POINTS = 12
        const val BASE_STAT = 8
        const val POINT_BUY_MIN_STAT = 4
        const val POINT_BUY_MAX_STAT = 16
        const val FREEFORM_MIN_STAT = 4
        const val FREEFORM_MAX_STAT = 20
        const val MAX_NEGATIVE_TRAIT_REFUND = 8
        const val SERIAL_PREFIX = "char_v2"

        fun fromPreset(
            profession: CddaProfessionId,
            characterName: String = SurvivorNameGenerator.randomName(),
            characterId: String = DEFAULT_CHARACTER_ID,
            mode: CharacterCreationMode = CharacterCreationMode.PRESET,
        ): CddaCharacterBuild = CddaCharacterBuild(
            characterId = characterId,
            characterName = characterName,
            creationMode = mode,
            strength = profession.presetStr,
            dexterity = profession.presetDex,
            intelligence = profession.presetInt,
            perception = profession.presetPer,
            profession = profession,
            traits = profession.presetTraits,
            saveVersion = CDDA_TIER5_SAVE_VERSION,
        )

        fun defaultSurvivor(characterId: String = DEFAULT_CHARACTER_ID): CddaCharacterBuild =
            CddaCharacterBuild(
                characterId = characterId,
                characterName = "Survivor",
                creationMode = CharacterCreationMode.POINT_BUY,
                strength = BASE_STAT,
                dexterity = BASE_STAT,
                intelligence = BASE_STAT,
                perception = BASE_STAT,
                profession = CddaProfessionId.EVACUEE,
                traits = emptySet(),
                saveVersion = CDDA_TIER5_SAVE_VERSION,
            )

        fun statPointCost(value: Int): Int {
            val delta = value - BASE_STAT
            return when {
                delta <= 0 -> delta // refunds 1 point per stat below 8
                delta <= 4 -> delta // 9..12 costs 1 pt each
                else -> 4 + (delta - 4) * 2 // 13+ costs 2 pts each like CDDA
            }
        }

        fun deserialize(raw: String?): CddaCharacterBuild? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split('|')
            if (parts.size < 10 || parts[0] != SERIAL_PREFIX) return null
            val charId = parts[1].ifBlank { DEFAULT_CHARACTER_ID }
            val name = parts[2].replace("%3B", ";").replace("%7C", "|").ifBlank { "Survivor" }
            val mode = runCatching { CharacterCreationMode.valueOf(parts[3]) }.getOrDefault(CharacterCreationMode.POINT_BUY)
            val str = parts[4].toIntOrNull()?.coerceIn(4, 20) ?: BASE_STAT
            val dex = parts[5].toIntOrNull()?.coerceIn(4, 20) ?: BASE_STAT
            val intl = parts[6].toIntOrNull()?.coerceIn(4, 20) ?: BASE_STAT
            val per = parts[7].toIntOrNull()?.coerceIn(4, 20) ?: BASE_STAT
            val prof = runCatching { CddaProfessionId.valueOf(parts[8]) }.getOrDefault(CddaProfessionId.EVACUEE)
            val traitSet = parts[9].split(',')
                .filter { it.isNotBlank() }
                .mapNotNull { runCatching { CddaTraitId.valueOf(it) }.getOrNull() }
                .toSet()
            val ver = parts.getOrNull(10)?.toIntOrNull() ?: CDDA_TIER5_SAVE_VERSION
            val unlocks = parts.getOrNull(11)?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                ?: emptySet()
            return CddaCharacterBuild(
                characterId = charId,
                characterName = name,
                creationMode = mode,
                strength = str,
                dexterity = dex,
                intelligence = intl,
                perception = per,
                profession = prof,
                traits = traitSet,
                saveVersion = ver,
                selectedWorldUnlocks = unlocks,
            )
        }
    }

    fun minStatForMode(): Int = if (creationMode == CharacterCreationMode.FREEFORM) FREEFORM_MIN_STAT else POINT_BUY_MIN_STAT
    fun maxStatForMode(): Int = if (creationMode == CharacterCreationMode.FREEFORM) FREEFORM_MAX_STAT else POINT_BUY_MAX_STAT

    fun totalStatPointsSpent(): Int =
        statPointCost(strength) + statPointCost(dexterity) + statPointCost(intelligence) + statPointCost(perception)

    fun negativeTraitRefund(): Int =
        traits.filter { !it.isPositive }.sumOf { -it.pointCost }.coerceAtMost(MAX_NEGATIVE_TRAIT_REFUND)

    fun positiveTraitCost(): Int =
        traits.filter { it.isPositive }.sumOf { it.pointCost }

    fun worldUnlockCost(): Int =
        selectedWorldUnlocks.sumOf { CddaWorldUnlockLedger.pointCostForKey(it) }

    fun pointsRemaining(): Int =
        STARTING_POINTS - totalStatPointsSpent() - profession.pointCost - positiveTraitCost() - worldUnlockCost() + negativeTraitRefund()

    fun isValidToLaunch(): Boolean {
        if (characterName.trim().isEmpty()) return false
        return when (creationMode) {
            CharacterCreationMode.POINT_BUY -> pointsRemaining() >= 0
            CharacterCreationMode.PRESET, CharacterCreationMode.FREEFORM -> true
        }
    }

    fun withStatClamped(
        str: Int = strength,
        dex: Int = dexterity,
        intl: Int = intelligence,
        per: Int = perception,
    ): CddaCharacterBuild {
        val lo = minStatForMode()
        val hi = maxStatForMode()
        return copy(
            strength = str.coerceIn(lo, hi),
            dexterity = dex.coerceIn(lo, hi),
            intelligence = intl.coerceIn(lo, hi),
            perception = per.coerceIn(lo, hi),
        )
    }

    fun conflictsFor(trait: CddaTraitId): Set<CddaTraitId> =
        traits.filter { existing ->
            existing != trait && (existing.name in trait.conflictsWith || trait.name in existing.conflictsWith)
        }.toSet()

    fun toggleTrait(trait: CddaTraitId): CddaCharacterBuild {
        if (trait in traits) {
            return copy(traits = traits - trait)
        }
        val cleaned = traits - conflictsFor(trait)
        return copy(traits = cleaned + trait)
    }

    fun hasTrait(trait: CddaTraitId): Boolean = trait in traits

    /** Computes effective live stats and all derived gameplay multipliers. */
    fun computeEffectiveStats(
        pain: Float = 0f,
        fatigue: Float = 0f,
        morale: Float = 0f,
    ): EffectiveCharacterStats {
        val painPen = when {
            pain >= 70f -> 3
            pain >= 40f -> 2
            pain >= 18f -> 1
            else -> 0
        }
        val fatiguePen = when {
            fatigue >= 85f -> 2
            fatigue >= 60f -> 1
            else -> 0
        }
        val moraleBonus = if (morale >= 30f) 1 else if (morale <= -35f) -1 else 0

        val effStr = (strength - painPen - (fatiguePen / 2)).coerceAtLeast(2)
        val effDex = (dexterity - painPen - fatiguePen).coerceAtLeast(2)
        val effInt = (intelligence - (painPen / 2) - fatiguePen + moraleBonus).coerceAtLeast(2)
        val effPer = (perception - (painPen / 2) - (fatiguePen / 2)).coerceAtLeast(2)

        val strDelta = effStr - BASE_STAT
        val dexDelta = effDex - BASE_STAT
        val intDelta = effInt - BASE_STAT
        val perDelta = effPer - BASE_STAT

        val toughMult = if (hasTrait(CddaTraitId.TOUGH)) 1.20f else 1f
        val glassJawMult = if (hasTrait(CddaTraitId.GLASS_JAW)) 0.80f else 1f
        val baseLimbHpMult = ((1f + strDelta * 0.04f) * toughMult).coerceIn(0.65f, 1.85f)
        val vitalHpMult = (baseLimbHpMult * glassJawMult).coerceIn(0.55f, 1.85f)

        val meleeMult = (1f + strDelta * 0.055f + dexDelta * 0.02f).coerceIn(0.60f, 1.90f)
        val clumsyDodge = if (hasTrait(CddaTraitId.CLUMSY)) -0.15f else 0f
        val dodgeBonus = (dexDelta * 0.025f + clumsyDodge).coerceIn(-0.25f, 0.30f)

        val nearSightedSpread = if (hasTrait(CddaTraitId.NEAR_SIGHTED)) 1.28f else 1f
        val rangedSpread = ((1f - perDelta * 0.045f - dexDelta * 0.02f) * nearSightedSpread).coerceIn(0.52f, 1.65f)

        val quickStudy = if (hasTrait(CddaTraitId.QUICK_LEARNER)) 1.25f else 1f
        val studySpeed = ((1f + intDelta * 0.05f) * quickStudy).coerceIn(0.65f, 2.0f)
        val xpMult = ((1f + intDelta * 0.025f) * if (hasTrait(CddaTraitId.QUICK_LEARNER)) 1.15f else 1f).coerceIn(0.75f, 1.65f)
        val craftSuccess = (intDelta * 0.02f + dexDelta * 0.01f).coerceIn(-0.15f, 0.25f)

        val noiseMult = when {
            hasTrait(CddaTraitId.LIGHT_STEP) -> 0.65f
            hasTrait(CddaTraitId.CLUMSY) -> 1.18f
            else -> 1f
        }
        val terrainMult = if (hasTrait(CddaTraitId.PARKOUR_EXPERT)) 0.65f else 1f
        val pocketMult = if (hasTrait(CddaTraitId.PACKMULE)) 1.25f else 1f

        val maxStamina = (100f + strDelta * 2.5f +
            (if (hasTrait(CddaTraitId.INDEFATIGABLE)) 25f else 0f) +
            (if (hasTrait(CddaTraitId.ASTHMATIC)) -20f else 0f)).coerceIn(60f, 160f)
        val staminaRegen = (if (hasTrait(CddaTraitId.INDEFATIGABLE)) 1.20f else 1f) *
            (if (hasTrait(CddaTraitId.ASTHMATIC)) 0.85f else 1f)

        val healMult = when {
            hasTrait(CddaTraitId.FAST_HEALER) -> 1.50f
            hasTrait(CddaTraitId.SLOW_HEALER) -> 0.65f
            else -> 1f
        }
        val hungerThirstMult = if (hasTrait(CddaTraitId.FAST_METABOLISM)) 1.30f else 1f
        val fatigueMult = if (hasTrait(CddaTraitId.HEAVY_SLEEPER)) 1.15f else 1f

        val lightOffset = when {
            hasTrait(CddaTraitId.NIGHT_VISION) -> -0.12f
            hasTrait(CddaTraitId.NEAR_SIGHTED) -> 0.08f
            else -> 0f
        } - (perDelta * 0.008f).coerceIn(-0.06f, 0.06f)

        val smokeVuln = if (hasTrait(CddaTraitId.ASTHMATIC)) 1.45f else 1f
        val stomachVuln = if (hasTrait(CddaTraitId.WEAK_STOMACH)) 1.50f else 1f

        return EffectiveCharacterStats(
            strength = effStr,
            dexterity = effDex,
            intelligence = effInt,
            perception = effPer,
            carryWeightCapacityGrams = CddaWeightAndEncumbrance.weightCapacityGrams(effStr),
            limbHpMultiplier = baseLimbHpMult,
            vitalHpMultiplier = vitalHpMult,
            meleeDamageMultiplier = meleeMult,
            dodgeBonus = dodgeBonus,
            rangedSpreadMultiplier = rangedSpread,
            studySpeedMultiplier = studySpeed,
            xpGainMultiplier = xpMult,
            craftSuccessBonus = craftSuccess,
            noiseMultiplier = noiseMult,
            terrainMoveCostMultiplier = terrainMult,
            pocketVolumeMultiplier = pocketMult,
            maxStamina = maxStamina,
            staminaRegenMultiplier = staminaRegen,
            healRateMultiplier = healMult,
            hungerThirstRateMultiplier = hungerThirstMult,
            fatigueRateMultiplier = fatigueMult,
            readingLightOffset = lightOffset,
            smokeVulnerabilityMultiplier = smokeVuln,
            stomachVulnerabilityMultiplier = stomachVuln,
        )
    }

    fun serialize(): String {
        val safeName = characterName.trim().replace("|", "%7C").replace(";", "%3B").ifEmpty { "Survivor" }
        val traitCsv = traits.joinToString(",") { it.name }
        val unlocksCsv = selectedWorldUnlocks.joinToString(",")
        return listOf(
            SERIAL_PREFIX,
            characterId,
            safeName,
            creationMode.name,
            strength.toString(),
            dexterity.toString(),
            intelligence.toString(),
            perception.toString(),
            profession.name,
            traitCsv,
            saveVersion.toString(),
            unlocksCsv,
        ).joinToString("|")
    }

    fun toHudState(effective: EffectiveCharacterStats = computeEffectiveStats()): CddaCharacterHudState =
        CddaCharacterHudState(
            characterId = characterId,
            characterName = characterName,
            profession = profession,
            creationMode = creationMode,
            baseStrength = strength,
            baseDexterity = dexterity,
            baseIntelligence = intelligence,
            basePerception = perception,
            effectiveStrength = effective.strength,
            effectiveDexterity = effective.dexterity,
            effectiveIntelligence = effective.intelligence,
            effectivePerception = effective.perception,
            traits = traits.toList(),
        )
}

/** UI-safe snapshot of the active CDDA survivor build carried inside [HudSnapshot]. */
data class CddaCharacterHudState(
    val characterId: String = CddaCharacterBuild.DEFAULT_CHARACTER_ID,
    val characterName: String = "Survivor",
    val profession: CddaProfessionId = CddaProfessionId.EVACUEE,
    val creationMode: CharacterCreationMode = CharacterCreationMode.POINT_BUY,
    val baseStrength: Int = CddaCharacterBuild.BASE_STAT,
    val baseDexterity: Int = CddaCharacterBuild.BASE_STAT,
    val baseIntelligence: Int = CddaCharacterBuild.BASE_STAT,
    val basePerception: Int = CddaCharacterBuild.BASE_STAT,
    val effectiveStrength: Int = CddaCharacterBuild.BASE_STAT,
    val effectiveDexterity: Int = CddaCharacterBuild.BASE_STAT,
    val effectiveIntelligence: Int = CddaCharacterBuild.BASE_STAT,
    val effectivePerception: Int = CddaCharacterBuild.BASE_STAT,
    val traits: List<CddaTraitId> = emptyList(),
    val bionicPowerKj: Float = 0f,
    val maxBionicPowerKj: Float = CddaBionicState.BASE_MAX_POWER_KJ,
    val bionicDrainPerSec: Float = 0f,
    val installedBionics: List<BionicId> = emptyList(),
    val activeBionics: Set<BionicId> = emptySet(),
    val adrenalineActiveSec: Float = 0f,
    val mutations: List<MutationId> = emptyList(),
    val mutationLineDoses: Map<MutationLine, Int> = emptyMap(),
    val thresholdLine: MutationLine? = null,
    val worldUnlockCount: Int = 0,
    val nearPoweredAutodoc: Boolean = false,
    val nearPoweredCharger: Boolean = false,
)

/** Summary row representing one survivor stored in a persistent CDDA world's character roster. */
data class CddaCharacterSummary(
    val characterId: String,
    val slotId: String,
    val characterName: String,
    val profession: CddaProfessionId,
    val strength: Int,
    val dexterity: Int,
    val intelligence: Int,
    val perception: Int,
    val traitCount: Int,
    val isAlive: Boolean,
    val isActiveInWorld: Boolean,
    val createdAtMs: Long,
    val lastPlayedAtMs: Long,
)

/** Destination context for the pre-entry CDDA Character Creator overlay. */
sealed interface CddaCharacterCreatorTarget {
    data class NewWorld(
        val customWorldName: String?,
        val customSeedInput: String?,
    ) : CddaCharacterCreatorTarget

    data class ExistingWorld(
        val slotId: String,
        val worldName: String,
        val dayNumber: Int = 1,
        val worldUnlockLedger: CddaWorldUnlockLedger = CddaWorldUnlockLedger(),
    ) : CddaCharacterCreatorTarget
}

object SurvivorNameGenerator {
    private val firstNames = listOf(
        "Alex", "Morgan", "Elena", "Marcus", "Sora", "Devon", "Nadia", "Caleb",
        "Tessa", "Rowan", "Kieran", "Mina", "Victor", "Claire", "Jude", "Hana",
    )
    private val lastNames = listOf(
        "Mercer", "Vance", "Kowalski", "Chen", "Sato", "Reyes", "Halvorsen", "Brooks",
        "Alvarez", "Patel", "Okafor", "Lindqvist", "Morales", "Keller", "Nolan", "Park",
    )

    fun randomName(rng: Random = Random.Default): String =
        "${firstNames[rng.nextInt(firstNames.size)]} ${lastNames[rng.nextInt(lastNames.size)]}"
}
