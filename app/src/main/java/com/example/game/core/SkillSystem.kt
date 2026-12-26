package com.example.game.core

import java.util.EnumMap
import kotlin.math.roundToInt
import kotlin.random.Random

/** High-level skill categories matching the CDDA skills roadmap. */
enum class SkillCategory(val label: String) {
    CRAFTING("Crafting"),
    SURVIVAL("Survival"),
    COMBAT("Combat"),
    RANGED("Ranged"),
    SOCIAL_TECH("Social & Tech"),
}

/**
 * Extensible player skill registry.
 * Step 0 starts cleanly with [FABRICATION]; future phases append additional skills here.
 */
enum class SkillId(
    val label: String,
    val category: SkillCategory,
    val description: String,
    val accentHex: Long,
) {
    FABRICATION(
        label = "Fabrication",
        category = SkillCategory.CRAFTING,
        description = "Crafting and dismantling with wood, stone, scrap metal, and hand tools.",
        accentHex = 0xFFD4A34A,
    ),
    ELECTRONICS(
        label = "Electronics",
        category = SkillCategory.CRAFTING,
        description = "Salvaging, wiring, and assembling circuits, batteries, and lights.",
        accentHex = 0xFF38BDF8,
    ),
    HEALTH_CARE(
        label = "Health Care",
        category = SkillCategory.SURVIVAL,
        description = "Applying dressings, preparing medical kits, and maximizing healing.",
        accentHex = 0xFF34D399,
    ),
    SURVIVAL(
        label = "Survival",
        category = SkillCategory.SURVIVAL,
        description = "Foraging wild materials, preparing rations, and building firestarters.",
        accentHex = 0xFF84CC16,
    ),
    DEVICES(
        label = "Devices",
        category = SkillCategory.SOCIAL_TECH,
        description = "Picking locked containers, cracking safes, and disarming traps.",
        accentHex = 0xFFA78BFA,
    ),
    MECHANICS(
        label = "Mechanics",
        category = SkillCategory.CRAFTING,
        description = "Machining hardware, welding reinforced frames, and salvaging engine parts.",
        accentHex = 0xFFEA8C55,
    ),
    APPLIED_SCIENCE(
        label = "Applied Science",
        category = SkillCategory.CRAFTING,
        description = "Mixing reagents, synthesizing antiseptics, smelting alloys, and loading powder.",
        accentHex = 0xFF2DD4BF,
    ),
    TAILORING(
        label = "Tailoring",
        category = SkillCategory.CRAFTING,
        description = "Sewing cordage, patches, scavenger backpacks, and padded survival armor.",
        accentHex = 0xFFE879A0,
    ),
    FOOD_HANDLING(
        label = "Food Handling",
        category = SkillCategory.SURVIVAL,
        description = "Purifying murky water, cooking rations, and preserving wild harvests.",
        accentHex = 0xFFF59E0B,
    ),
    ATHLETICS(
        label = "Athletics",
        category = SkillCategory.SURVIVAL,
        description = "Conditioning speed, sprint endurance, jumping height, and rough-terrain agility.",
        accentHex = 0xFF38BDF8,
    ),
    // Phase 3 Combat (Melee & Dodge)
    MELEE(
        label = "Melee",
        category = SkillCategory.COMBAT,
        description = "Close-quarters timing, guard discipline, and overall melee damage and cadence.",
        accentHex = 0xFFFB7185,
    ),
    UNARMED(
        label = "Unarmed",
        category = SkillCategory.COMBAT,
        description = "Bare-handed strikes, shoves, and efficient grapple escapes in tight rooms.",
        accentHex = 0xFFF43F5E,
    ),
    BASHING(
        label = "Bashing",
        category = SkillCategory.COMBAT,
        description = "Heavy swinging power with crowbars, wrenches, hammers, and blunt tools.",
        accentHex = 0xFFEA8C55,
    ),
    CUTTING(
        label = "Cutting",
        category = SkillCategory.COMBAT,
        description = "Clean slashing arcs with knives, swords, axes, and edged salvage blades.",
        accentHex = 0xFFE11D48,
    ),
    PIERCING(
        label = "Piercing",
        category = SkillCategory.COMBAT,
        description = "Precise thrusting strikes and critical weak-point attacks with spears and blades.",
        accentHex = 0xFFF97316,
    ),
    DODGE(
        label = "Dodge",
        category = SkillCategory.COMBAT,
        description = "Automatic evasive sidesteps to slip past incoming enemy strikes, shots, and blasts.",
        accentHex = 0xFF2DD4BF,
    ),
    // Phase 3 Ranged
    MARKSMANSHIP(
        label = "Marksmanship",
        category = SkillCategory.RANGED,
        description = "Breath control, recoil steadiness, spread tightening, and critical aim across all ranged arms.",
        accentHex = 0xFF38BDF8,
    ),
    ARCHERY(
        label = "Archery",
        category = SkillCategory.RANGED,
        description = "Draw speed, arrow velocity, and flat flight trajectories for bows.",
        accentHex = 0xFF84CC16,
    ),
    THROWING(
        label = "Throwing",
        category = SkillCategory.RANGED,
        description = "Arc accuracy, throw range, and explosive placement for grenades and snowballs.",
        accentHex = 0xFFF59E0B,
    ),
    HANDGUNS(
        label = "Handguns",
        category = SkillCategory.RANGED,
        description = "Fast sight recovery, tight aim, and brisk magazine reloads with pistols.",
        accentHex = 0xFF60A5FA,
    ),
    SMGS(
        label = "SMGs",
        category = SkillCategory.RANGED,
        description = "Rapid-fire burst control, spread suppression, and drum/mag reloads for submachine guns.",
        accentHex = 0xFF22D3EE,
    ),
    SHOTGUNS(
        label = "Shotguns",
        category = SkillCategory.RANGED,
        description = "Tightened buckshot patterns, heavy stagger impact, and shell-loading rhythm.",
        accentHex = 0xFFFB923C,
    ),
    RIFLES(
        label = "Rifles",
        category = SkillCategory.RANGED,
        description = "Precision long-range marksmanship, armor-piercing crits, and bolt-action cadence.",
        accentHex = 0xFF818CF8,
    ),
    LAUNCHERS(
        label = "Launchers",
        category = SkillCategory.RANGED,
        description = "40mm ordnance ranging, blast efficiency, and safe breech reloading.",
        accentHex = 0xFFF43F5E,
    ),
    // Phase 3 Social & Tech
    COMPUTERS(
        label = "Computers",
        category = SkillCategory.SOCIAL_TECH,
        description = "Bypassing security consoles, decrypting locked terminals, and salvaging digital caches.",
        accentHex = 0xFFC084FC,
    ),
}

/**
 * Specialized proficiencies attached to a parent [SkillId].
 * Missing required proficiencies slow crafting, lower success odds, and risk extra waste.
 */
enum class ProficiencyId(
    val label: String,
    val parentSkill: SkillId,
    val xpToMaster: Int,
    val description: String,
) {
    BASIC_CARPENTRY(
        label = "Basic Carpentry",
        parentSkill = SkillId.FABRICATION,
        xpToMaster = 100,
        description = "Fastening planks and panels cleanly with nails and hand tools.",
    ),
    CARVING(
        label = "Carving",
        parentSkill = SkillId.FABRICATION,
        xpToMaster = 100,
        description = "Shaping wooden tool handles, shafts, and improvised frames.",
    ),
    METALWORKING(
        label = "Metalworking",
        parentSkill = SkillId.FABRICATION,
        xpToMaster = 100,
        description = "Working, bending, and assembling scrap metal hardware cleanly.",
    ),
    ELECTRONICS_ASSEMBLY(
        label = "Electronics Assembly",
        parentSkill = SkillId.ELECTRONICS,
        xpToMaster = 100,
        description = "Fitting circuit boards, cells, and lenses into working gear.",
    ),
    WIRING(
        label = "Wiring",
        parentSkill = SkillId.ELECTRONICS,
        xpToMaster = 100,
        description = "Stripping, splicing, and salvaging copper wire safely.",
    ),
    WOUND_CARE(
        label = "Wound Care",
        parentSkill = SkillId.HEALTH_CARE,
        xpToMaster = 100,
        description = "Wrapping injuries and boosting HP restored by medical supplies.",
    ),
    FIRST_AID_PREP(
        label = "First Aid Prep",
        parentSkill = SkillId.HEALTH_CARE,
        xpToMaster = 100,
        description = "Preparing sterile bandages, poultices, and emergency kits.",
    ),
    FORAGING(
        label = "Foraging",
        parentSkill = SkillId.SURVIVAL,
        xpToMaster = 100,
        description = "Spotting useful wild herbs, kindling, and scrap outdoors.",
    ),
    FIRECRAFT(
        label = "Firecraft",
        parentSkill = SkillId.SURVIVAL,
        xpToMaster = 100,
        description = "Building reliable tinder bundles and heating survival rations.",
    ),
    LOCKPICKING(
        label = "Lockpicking",
        parentSkill = SkillId.DEVICES,
        xpToMaster = 100,
        description = "Working tumblers on locked lockers and heavy tool bins.",
    ),
    SAFECRACKING(
        label = "Safecracking",
        parentSkill = SkillId.DEVICES,
        xpToMaster = 100,
        description = "Manipulating reinforced dial vaults and high-security safes.",
    ),
    TRAP_DISARMING(
        label = "Trap Disarming",
        parentSkill = SkillId.DEVICES,
        xpToMaster = 100,
        description = "Safely disabling tripwires, snares, and rigged alarm traps.",
    ),
    BASIC_MECHANICS(
        label = "Basic Mechanics",
        parentSkill = SkillId.MECHANICS,
        xpToMaster = 100,
        description = "Assembling bolts, hinges, wrenches, and simple assemblies.",
    ),
    WELDING(
        label = "Welding",
        parentSkill = SkillId.MECHANICS,
        xpToMaster = 100,
        description = "Joining structural steel frames, grates, and reinforced plating.",
    ),
    VEHICLE_REPAIR(
        label = "Vehicle Repair",
        parentSkill = SkillId.MECHANICS,
        xpToMaster = 100,
        description = "Rebuilding and maintaining salvaged engine parts and drivetrains.",
    ),
    PRINCIPLES_OF_CHEMISTRY(
        label = "Principles of Chemistry",
        parentSkill = SkillId.APPLIED_SCIENCE,
        xpToMaster = 100,
        description = "Handling solvents, reagents, and volatile powder mixtures safely.",
    ),
    PHARMACEUTICALS(
        label = "Pharmaceuticals",
        parentSkill = SkillId.APPLIED_SCIENCE,
        xpToMaster = 100,
        description = "Compounding clean antiseptics and clinical-grade medical supplies.",
    ),
    METALLURGY(
        label = "Metallurgy",
        parentSkill = SkillId.APPLIED_SCIENCE,
        xpToMaster = 100,
        description = "Refining scrap into dense, high-strength alloy stock.",
    ),
    SEWING(
        label = "Sewing",
        parentSkill = SkillId.TAILORING,
        xpToMaster = 100,
        description = "Stitching cordage, patches, backpacks, and padded cloth gear cleanly.",
    ),
    LEATHERWORKING(
        label = "Leatherworking",
        parentSkill = SkillId.TAILORING,
        xpToMaster = 100,
        description = "Reinforcing scavenger armor plates, straps, and heavy boots.",
    ),
    REPAIRING_FABRICS(
        label = "Repairing Fabrics",
        parentSkill = SkillId.TAILORING,
        xpToMaster = 100,
        description = "Mending torn garments and assembling reliable field repair kits.",
    ),
    FOOD_PREP(
        label = "Food Prep",
        parentSkill = SkillId.FOOD_HANDLING,
        xpToMaster = 100,
        description = "Boiling murky water, steeping tea, and cooking hearty camp rations.",
    ),
    FOOD_PRESERVATION(
        label = "Food Preservation",
        parentSkill = SkillId.FOOD_HANDLING,
        xpToMaster = 100,
        description = "Simmering jams and canning stews that stay safe for travel.",
    ),
    FERMENTATION(
        label = "Fermentation",
        parentSkill = SkillId.FOOD_HANDLING,
        xpToMaster = 100,
        description = "Pickling wild herbs and botanicals for steady nutrition.",
    ),
    ATHLETES_FORM(
        label = "Athlete's Form",
        parentSkill = SkillId.ATHLETICS,
        xpToMaster = 100,
        description = "Efficient stride and breathing that cut sprint stamina drain and boost recovery.",
    ),
    PARKOUR_EXPERT(
        label = "Parkour Expert",
        parentSkill = SkillId.ATHLETICS,
        xpToMaster = 100,
        description = "Explosive jumps and fluid footwork across rubble, reeds, and mud.",
    ),
    // Phase 3 Combat, Ranged & Computers proficiencies
    MELEE_FORM(
        label = "Melee Form",
        parentSkill = SkillId.MELEE,
        xpToMaster = 100,
        description = "Balanced stance and swing recovery that raise melee damage and lower cooldown.",
    ),
    CRITICAL_STRIKES(
        label = "Critical Strikes",
        parentSkill = SkillId.PIERCING,
        xpToMaster = 100,
        description = "Spotting weak seams for sharper critical hits with blades, spears, and blunt tools.",
    ),
    EVASIVE_FOOTWORK(
        label = "Evasive Footwork",
        parentSkill = SkillId.DODGE,
        xpToMaster = 100,
        description = "Sharp lateral pivots that improve automatic sidestep dodge odds under fire.",
    ),
    RECOIL_CONTROL(
        label = "Recoil Control",
        parentSkill = SkillId.SMGS,
        xpToMaster = 100,
        description = "Controlling muzzle climb during rapid SMG bursts and tight follow-up shots.",
    ),
    MARKSMANS_EYE(
        label = "Marksman's Eye",
        parentSkill = SkillId.MARKSMANSHIP,
        xpToMaster = 100,
        description = "Consistent sight picture for tighter spread and higher ranged critical-hit chance.",
    ),
    ORDNANCE_HANDLING(
        label = "Ordnance Handling",
        parentSkill = SkillId.LAUNCHERS,
        xpToMaster = 100,
        description = "Safe loading and accurate placement of 40mm rounds and thrown grenades.",
    ),
    SYSTEM_HACKING(
        label = "System Hacking",
        parentSkill = SkillId.COMPUTERS,
        xpToMaster = 100,
        description = "Reading console prompts, cracking passwords, and speeding up terminal hacks.",
    ),
    SECURITY_BYPASS(
        label = "Security Bypass",
        parentSkill = SkillId.COMPUTERS,
        xpToMaster = 100,
        description = "Slipping past lockouts and encrypted security layers on commercial and lab terminals.",
    ),
}

data class SkillProgress(val xp: Int = 0) {
    val level: Int
        get() = (xp / XP_PER_LEVEL).coerceIn(0, MAX_LEVEL)

    val progressToNext: Float
        get() = if (level >= MAX_LEVEL) 1f else ((xp % XP_PER_LEVEL).coerceAtLeast(0) / XP_PER_LEVEL.toFloat()).coerceIn(0f, 1f)

    companion object {
        const val XP_PER_LEVEL = 100
        const val MAX_LEVEL = 10
        const val MAX_XP = MAX_LEVEL * XP_PER_LEVEL
    }
}

data class ProficiencyProgress(val xp: Int = 0, val xpToMaster: Int = 100) {
    val clampedXp: Int
        get() = xp.coerceIn(0, xpToMaster.coerceAtLeast(1))

    val progress: Float
        get() = (clampedXp.toFloat() / xpToMaster.coerceAtLeast(1)).coerceIn(0f, 1f)

    val percent: Int
        get() = (progress * 100f).roundToInt().coerceIn(0, 100)

    val isMastered: Boolean
        get() = clampedXp >= xpToMaster.coerceAtLeast(1)
}

data class SkillChangeResult(
    val skill: SkillId,
    val oldXp: Int,
    val newXp: Int,
    val oldLevel: Int,
    val newLevel: Int,
) {
    val delta: Int get() = newXp - oldXp
    val leveledUp: Boolean get() = newLevel > oldLevel
}

data class ProficiencyChangeResult(
    val proficiency: ProficiencyId,
    val oldXp: Int,
    val newXp: Int,
    val newlyMastered: Boolean,
) {
    val delta: Int get() = newXp - oldXp
}

/** Declarative skill & proficiency requirements attached to recipes and dismantle actions. */
data class SkillActionSpec(
    val skill: SkillId,
    val difficulty: Int = 1,
    val requiredProficiencies: List<ProficiencyId> = emptyList(),
    val successSkillXp: Int = 25,
    val failSkillXp: Int = 6,
    val successProfXp: Int = 18,
    val failProfXp: Int = 6,
)

/** Computed odds, penalties, and retention rates shared by simulation and UI previews. */
data class SkillActionPreview(
    val skill: SkillId,
    val difficulty: Int,
    val successChance: Float,
    val missingProficiencies: List<ProficiencyId>,
    val delaySeconds: Float,
    val retentionRate: Float,
    val extraWasteChance: Float,
) {
    val hasMissingProficiency: Boolean get() = missingProficiencies.isNotEmpty()
    val successPercent: Int get() = (successChance * 100f).roundToInt().coerceIn(0, 100)
    val retentionPercent: Int get() = (retentionRate * 100f).roundToInt().coerceIn(0, 100)
}

data class SkillActionOutcome(
    val succeeded: Boolean,
    val preview: SkillActionPreview,
    val skillXpGain: Int,
    val profXpGains: Map<ProficiencyId, Int>,
    val retainedIngredients: List<RecipeIngredient>,
    val wastedExtras: List<RecipeIngredient>,
)

data class MedicalUseOutcome(
    val healedAmount: Float,
    val skillXpGain: Int,
    val woundCareXpGain: Int,
    val bonusPercent: Int,
)

/**
 * Pure, deterministic-friendly rules engine for skills & proficiencies.
 * Standing rule: failed attempts NEVER lower a skill or proficiency; they grant smaller positive XP.
 */
object SkillActionResolver {

    fun preview(spec: SkillActionSpec, skills: PlayerSkills, successBonus: Float = 0f): SkillActionPreview {
        val level = skills.getLevel(spec.skill)
        val totalProfs = spec.requiredProficiencies.size
        val missing = spec.requiredProficiencies.filter { !skills.isMastered(it) }
        val masteredRatio = if (totalProfs == 0) 1f else {
            val sum = spec.requiredProficiencies.sumOf { skills.getProficiencyProgress(it).progress.toDouble() }.toFloat()
            (sum / totalProfs).coerceIn(0f, 1f)
        }

        val baseChance = (0.76f + (level - spec.difficulty) * 0.055f).coerceIn(0.45f, 0.99f)
        val missingPenalty = missing.size * 0.14f
        val successChance = (baseChance - missingPenalty + successBonus).coerceIn(0.25f, 0.99f)

        val delaySeconds = if (missing.isEmpty()) 0f else (1.2f + missing.size * 0.8f).coerceAtMost(3.2f)
        val retentionRate = (0.25f + level * 0.055f + masteredRatio * 0.25f).coerceIn(0.20f, 0.90f)
        val extraWasteChance = if (missing.isEmpty()) 0f else {
            (0.15f + missing.size * 0.20f - level * 0.02f).coerceIn(0.10f, 0.65f)
        }

        return SkillActionPreview(
            skill = spec.skill,
            difficulty = spec.difficulty,
            successChance = successChance,
            missingProficiencies = missing,
            delaySeconds = delaySeconds,
            retentionRate = retentionRate,
            extraWasteChance = extraWasteChance,
        )
    }

    fun resolveCraft(
        spec: SkillActionSpec,
        skills: PlayerSkills,
        ingredients: List<RecipeIngredient>,
        rng: Random,
        successBonus: Float = 0f,
    ): SkillActionOutcome {
        val preview = preview(spec, skills, successBonus = successBonus)
        val succeeded = rng.nextFloat() < preview.successChance
        val skillGain = if (succeeded) spec.successSkillXp.coerceAtLeast(1) else spec.failSkillXp.coerceAtLeast(1)
        val profGainEach = if (succeeded) spec.successProfXp.coerceAtLeast(1) else spec.failProfXp.coerceAtLeast(1)
        val profGains = LinkedHashMap<ProficiencyId, Int>()
        for (prof in spec.requiredProficiencies) {
            profGains[prof] = profGainEach
        }

        if (succeeded) {
            return SkillActionOutcome(
                succeeded = true,
                preview = preview,
                skillXpGain = skillGain,
                profXpGains = profGains,
                retainedIngredients = emptyList(),
                wastedExtras = emptyList(),
            )
        }

        // Scaled retention on failure: higher skill & proficiency mastery retain more units.
        val retainedCounts = IntArray(ingredients.size)
        for (i in ingredients.indices) {
            val qty = ingredients[i].count.coerceAtLeast(0)
            var kept = 0
            for (u in 0 until qty) {
                if (rng.nextFloat() < preview.retentionRate) kept++
            }
            retainedCounts[i] = kept
        }

        val wastedExtras = ArrayList<RecipeIngredient>()
        if (preview.hasMissingProficiency && rng.nextFloat() < preview.extraWasteChance) {
            val candidateIdx = retainedCounts.indices.firstOrNull { retainedCounts[it] > 0 }
            if (candidateIdx != null) {
                retainedCounts[candidateIdx]--
                val base = ingredients[candidateIdx]
                wastedExtras += base.copy(count = 1)
            }
        }

        val retained = ArrayList<RecipeIngredient>()
        for (i in ingredients.indices) {
            val kept = retainedCounts[i]
            if (kept > 0) retained += ingredients[i].copy(count = kept)
        }

        return SkillActionOutcome(
            succeeded = false,
            preview = preview,
            skillXpGain = skillGain,
            profXpGains = profGains,
            retainedIngredients = retained,
            wastedExtras = wastedExtras,
        )
    }

    fun resolveDismantleXp(
        spec: SkillActionSpec,
        succeeded: Boolean,
    ): Pair<Int, Map<ProficiencyId, Int>> {
        val skillXp = if (succeeded) spec.successSkillXp.coerceAtLeast(1) else spec.failSkillXp.coerceAtLeast(1)
        val profXp = if (succeeded) spec.successProfXp.coerceAtLeast(1) else spec.failProfXp.coerceAtLeast(1)
        val profMap = LinkedHashMap<ProficiencyId, Int>()
        for (p in spec.requiredProficiencies) {
            profMap[p] = profXp
        }
        return skillXp to profMap
    }

    /**
     * Scales medical consumable healing by Health Care level and Wound Care mastery.
     * Awards positive Health Care + Wound Care XP on every use (lower when topping off minor damage).
     */
    fun resolveMedicalUse(
        baseHeal: Float,
        missingHp: Float,
        skills: PlayerSkills,
    ): MedicalUseOutcome {
        val hcLevel = skills.getLevel(SkillId.HEALTH_CARE)
        val wcProgress = skills.getProficiencyProgress(ProficiencyId.WOUND_CARE).progress
        val mult = 1f + hcLevel * 0.08f + wcProgress * 0.20f
        val healed = (baseHeal * mult).coerceAtLeast(baseHeal)
        val significant = missingHp >= baseHeal * 0.4f
        val skillXp = if (significant) 20 else 6
        val profXp = if (significant) 16 else 5
        return MedicalUseOutcome(
            healedAmount = healed,
            skillXpGain = skillXp,
            woundCareXpGain = profXp,
            bonusPercent = ((mult - 1f) * 100f).roundToInt().coerceAtLeast(0),
        )
    }
}

/**
 * Athletics scaling modifiers wired into CDDA movement, stamina, and jump formulas.
 * Moderate base speed bonus (+1.5/lv, capped at +15 → SPD 100..115) paired with
 * substantial stamina efficiency, regen, jump height, and rough-terrain agility gains.
 */
data class AthleticsModifiers(
    val speedBonus: Int,
    val sprintDrainMultiplier: Float,
    val staminaRegenMultiplier: Float,
    val jumpVelocityMultiplier: Float,
    val roughTerrainReduction: Float,
) {
    companion object {
        fun from(skills: PlayerSkills): AthleticsModifiers {
            val lv = skills.getLevel(SkillId.ATHLETICS).coerceIn(0, SkillProgress.MAX_LEVEL)
            val formProg = skills.getProficiencyProgress(ProficiencyId.ATHLETES_FORM).progress
            val parkourProg = skills.getProficiencyProgress(ProficiencyId.PARKOUR_EXPERT).progress

            val speedBonus = (lv * 1.5f).roundToInt().coerceIn(0, 15)
            val sprintDrainMult = (1.0f - lv * 0.04f - formProg * 0.15f).coerceIn(0.45f, 1.0f)
            val staminaRegenMult = (1.0f + lv * 0.025f + formProg * 0.10f).coerceIn(1.0f, 1.35f)
            val jumpVelocityMult = (1.0f + lv * 0.011f + parkourProg * 0.05f).coerceIn(1.0f, 1.16f)
            val roughReduction = (lv * 0.025f + parkourProg * 0.15f).coerceIn(0f, 0.40f)

            return AthleticsModifiers(
                speedBonus = speedBonus,
                sprintDrainMultiplier = sprintDrainMult,
                staminaRegenMultiplier = staminaRegenMult,
                jumpVelocityMultiplier = jumpVelocityMult,
                roughTerrainReduction = roughReduction,
            )
        }
    }
}

class PlayerSkills {
    private val skillXpMap = EnumMap<SkillId, Int>(SkillId::class.java)
    private val profXpMap = EnumMap<ProficiencyId, Int>(ProficiencyId::class.java)

    fun reset() {
        skillXpMap.clear()
        profXpMap.clear()
    }

    fun getXp(skill: SkillId): Int = skillXpMap[skill] ?: 0

    fun getLevel(skill: SkillId): Int = SkillProgress(getXp(skill)).level

    fun getProgress(skill: SkillId): SkillProgress = SkillProgress(getXp(skill))

    fun getProficiencyXp(prof: ProficiencyId): Int = profXpMap[prof] ?: 0

    fun getProficiencyProgress(prof: ProficiencyId): ProficiencyProgress =
        ProficiencyProgress(getProficiencyXp(prof), prof.xpToMaster)

    fun isMastered(prof: ProficiencyId): Boolean = getProficiencyProgress(prof).isMastered

    fun setLevel(skill: SkillId, level: Int) {
        val clamped = level.coerceIn(0, SkillProgress.MAX_LEVEL)
        skillXpMap[skill] = clamped * SkillProgress.XP_PER_LEVEL
    }

    /**
     * Adjusts [skill] XP, clamping safely to [0, MAX_XP].
     * Gameplay callers always pass positive deltas (smaller on failure, higher on success).
     */
    fun adjustXp(skill: SkillId, delta: Int): SkillChangeResult {
        val oldXp = getXp(skill)
        val oldLevel = SkillProgress(oldXp).level
        val safeDelta = delta.coerceAtLeast(0)
        val newXp = (oldXp + safeDelta).coerceIn(0, SkillProgress.MAX_XP)
        skillXpMap[skill] = newXp
        val newLevel = SkillProgress(newXp).level
        return SkillChangeResult(skill, oldXp, newXp, oldLevel, newLevel)
    }

    /**
     * Adjusts [prof] mastery XP, clamping safely to [0, prof.xpToMaster].
     * Positive-only progression: failures grant smaller gains and never reduce mastery.
     */
    fun adjustProficiencyXp(prof: ProficiencyId, delta: Int): ProficiencyChangeResult {
        val oldXp = getProficiencyXp(prof)
        val wasMastered = oldXp >= prof.xpToMaster
        val safeDelta = delta.coerceAtLeast(0)
        val newXp = (oldXp + safeDelta).coerceIn(0, prof.xpToMaster)
        profXpMap[prof] = newXp
        val nowMastered = newXp >= prof.xpToMaster
        return ProficiencyChangeResult(
            proficiency = prof,
            oldXp = oldXp,
            newXp = newXp,
            newlyMastered = !wasMastered && nowMastered,
        )
    }

    fun toSkillHudEntries(): List<SkillHudEntry> = SkillId.entries.map { skill ->
        val prog = getProgress(skill)
        SkillHudEntry(
            id = skill,
            label = skill.label,
            category = skill.category,
            description = skill.description,
            accentHex = skill.accentHex,
            level = prog.level,
            xp = prog.xp,
            xpPerLevel = SkillProgress.XP_PER_LEVEL,
            progress = prog.progressToNext,
        )
    }

    fun toProficiencyHudEntries(): List<ProficiencyHudEntry> = ProficiencyId.entries.map { prof ->
        val prog = getProficiencyProgress(prof)
        ProficiencyHudEntry(
            id = prof,
            label = prof.label,
            parentSkill = prof.parentSkill,
            description = prof.description,
            xp = prog.clampedXp,
            xpToMaster = prof.xpToMaster,
            percent = prog.percent,
            progress = prog.progress,
            isMastered = prog.isMastered,
        )
    }

    /** Encodes both skills (`s:ID:xp`) and proficiencies (`p:ID:xp`) into a single CSV blob. */
    fun encode(): String {
        val parts = ArrayList<String>()
        for (skill in SkillId.entries) {
            val v = getXp(skill)
            if (v > 0) parts += "s:${skill.name}:$v"
        }
        for (prof in ProficiencyId.entries) {
            val v = getProficiencyXp(prof)
            if (v > 0) parts += "p:${prof.name}:$v"
        }
        return parts.joinToString(",")
    }

    /** Decodes `s:ID:xp` and `p:ID:xp` entries cleanly (no legacy migrations while testing). */
    fun decode(blob: String) {
        skillXpMap.clear()
        profXpMap.clear()
        if (blob.isBlank()) return
        for (part in blob.split(',')) {
            val tokens = part.trim().split(':')
            if (tokens.size != 3) continue
            val kind = tokens[0]
            val name = tokens[1]
            val value = tokens[2].toIntOrNull() ?: continue
            when (kind) {
                "s" -> {
                    val skill = SkillId.entries.firstOrNull { it.name == name } ?: continue
                    skillXpMap[skill] = value.coerceIn(0, SkillProgress.MAX_XP)
                }
                "p" -> {
                    val prof = ProficiencyId.entries.firstOrNull { it.name == name } ?: continue
                    profXpMap[prof] = value.coerceIn(0, prof.xpToMaster)
                }
            }
        }
    }

    fun copyFrom(other: PlayerSkills) {
        skillXpMap.clear()
        profXpMap.clear()
        for (skill in SkillId.entries) {
            val v = other.getXp(skill)
            if (v > 0) skillXpMap[skill] = v
        }
        for (prof in ProficiencyId.entries) {
            val v = other.getProficiencyXp(prof)
            if (v > 0) profXpMap[prof] = v
        }
    }
}
