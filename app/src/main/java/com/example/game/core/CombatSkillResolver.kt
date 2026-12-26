package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/** Resolved scaling snapshot for a single melee strike or whiff. */
data class MeleeCombatProfile(
    val weaponSkill: SkillId,
    val damageMultiplier: Float,
    val critChance: Float,
    val critMultiplier: Float,
    val cooldownMultiplier: Float,
    val hitMeleeXp: Int,
    val hitWeaponXp: Int,
    val whiffMeleeXp: Int,
    val whiffWeaponXp: Int,
)

/** Resolved scaling snapshot for a ranged shot, bow draw, or thrown explosive. */
data class RangedCombatProfile(
    val weaponSkill: SkillId,
    val damageMultiplier: Float,
    val critChance: Float,
    val critMultiplier: Float,
    val spreadMultiplier: Float,
    val cooldownMultiplier: Float,
    val velocityMultiplier: Float,
    val fireMarksmanshipXp: Int,
    val fireWeaponXp: Int,
    val hitMarksmanshipXp: Int,
    val hitWeaponXp: Int,
)

/** Outcome of an automatic evasive Dodge roll against an incoming combat threat. */
data class DodgeRollResult(
    val dodged: Boolean,
    val chance: Float,
    val dodgeSkillXp: Int,
    val footworkProfXp: Int,
)

/**
 * Pure, deterministic combat math for Phase 3 skills (Melee, Ranged, Dodge) and reload speed.
 * Standing rule: misses, whiffs, and hits taken ALWAYS award smaller positive XP and never subtract XP.
 */
object CombatSkillResolver {
    const val BASE_DODGE_CHANCE = 0.08f
    const val MIN_DODGE_CHANCE = 0.05f
    const val MAX_DODGE_CHANCE = 0.55f
    const val GRAZE_DAMAGE_FACTOR = 0.50f
    const val DODGE_SIDESTEP_DISTANCE = 0.82f

    /** Classifies the player's held item into its governing melee weapon skill. */
    fun meleeSkillForItem(itemId: Int): SkillId {
        if (itemId == 0) return SkillId.UNARMED
        return when (itemId) {
            ItemId.COMBAT_KNIFE, ItemId.STONE_KNIFE -> SkillId.CUTTING
            ItemId.SPEAR, ItemId.PIKE -> SkillId.PIERCING
            ItemId.CROWBAR, ItemId.REINFORCED_CROWBAR, ItemId.WRENCH, ItemId.SCRAP_SHOVEL, ItemId.WELDING_TORCH,
            ItemId.PRIMITIVE_PRYBAR, ItemId.STONE_HAMMER -> SkillId.BASHING
            ItemId.SCRAP_AXE -> SkillId.CUTTING
            else -> {
                val def = ItemRegistry.get(itemId) ?: return SkillId.UNARMED
                when (def.toolType) {
                    ToolType.SWORD, ToolType.AXE, ToolType.SHEARS -> SkillId.CUTTING
                    ToolType.PICKAXE, ToolType.SHOVEL, ToolType.HOE -> SkillId.BASHING
                    else -> if (def.category == ItemCategory.WEAPON) SkillId.CUTTING else SkillId.UNARMED
                }
            }
        }
    }

    /** Returns effective melee raycast reach in blocks (5.0f for 2-tile spears/pikes, 3.8f standard). */
    fun meleeReachDistance(itemId: Int): Float {
        val reachTiles = ItemRegistry.get(itemId)?.reachTiles ?: 1
        return if (reachTiles >= 2) 5.0f else 3.8f
    }

    /** Classifies a firearm, bow, or thrown explosive into its governing ranged skill. */
    fun rangedSkillForItem(itemId: Int): SkillId = when (itemId) {
        ItemId.BOW -> SkillId.ARCHERY
        ItemId.PISTOL -> SkillId.HANDGUNS
        ItemId.SMG -> SkillId.SMGS
        ItemId.SHOTGUN -> SkillId.SHOTGUNS
        ItemId.RIFLE -> SkillId.RIFLES
        ItemId.GRENADE_LAUNCHER -> SkillId.LAUNCHERS
        ItemId.FRAG_GRENADE -> SkillId.THROWING
        else -> SkillId.MARKSMANSHIP
    }

    fun meleeProfile(itemId: Int, skills: PlayerSkills): MeleeCombatProfile {
        val weaponSkill = meleeSkillForItem(itemId)
        val meleeLv = skills.getLevel(SkillId.MELEE)
        val wepLv = skills.getLevel(weaponSkill)
        val formProg = skills.getProficiencyProgress(ProficiencyId.MELEE_FORM).progress
        val critProg = skills.getProficiencyProgress(ProficiencyId.CRITICAL_STRIKES).progress

        val dmgMult = (1.0f + meleeLv * 0.045f + wepLv * 0.065f + formProg * 0.12f).coerceIn(1.0f, 2.35f)
        val critChance = (0.04f + meleeLv * 0.015f + wepLv * 0.020f + critProg * 0.14f).coerceIn(0.04f, 0.55f)
        val critMult = (1.50f + critProg * 0.30f + wepLv * 0.03f).coerceIn(1.50f, 2.15f)
        val cdMult = (1.0f - meleeLv * 0.024f - wepLv * 0.018f - formProg * 0.08f).coerceIn(0.58f, 1.0f)

        return MeleeCombatProfile(
            weaponSkill = weaponSkill,
            damageMultiplier = dmgMult,
            critChance = critChance,
            critMultiplier = critMult,
            cooldownMultiplier = cdMult,
            hitMeleeXp = 10,
            hitWeaponXp = 14,
            whiffMeleeXp = 2,
            whiffWeaponXp = 3,
        )
    }

    fun rangedProfile(itemId: Int, skills: PlayerSkills): RangedCombatProfile {
        val weaponSkill = rangedSkillForItem(itemId)
        val marksLv = skills.getLevel(SkillId.MARKSMANSHIP)
        val wepLv = skills.getLevel(weaponSkill)
        val eyeProg = skills.getProficiencyProgress(ProficiencyId.MARKSMANS_EYE).progress
        val recoilProg = if (weaponSkill == SkillId.SMGS) skills.getProficiencyProgress(ProficiencyId.RECOIL_CONTROL).progress else 0f
        val ordProg = if (weaponSkill == SkillId.LAUNCHERS || weaponSkill == SkillId.THROWING) {
            skills.getProficiencyProgress(ProficiencyId.ORDNANCE_HANDLING).progress
        } else 0f

        val dmgMult = (1.0f + marksLv * 0.035f + wepLv * 0.055f + ordProg * 0.14f).coerceIn(1.0f, 2.15f)
        val critChance = (0.05f + marksLv * 0.018f + wepLv * 0.018f + eyeProg * 0.16f).coerceIn(0.05f, 0.55f)
        val critMult = (1.55f + eyeProg * 0.30f + marksLv * 0.02f).coerceIn(1.55f, 2.20f)
        val spreadMult = (1.0f - marksLv * 0.042f - wepLv * 0.048f - eyeProg * 0.14f - recoilProg * 0.18f).coerceIn(0.28f, 1.0f)
        val cdMult = (1.0f - marksLv * 0.016f - wepLv * 0.026f - recoilProg * 0.10f).coerceIn(0.58f, 1.0f)
        val velMult = (1.0f + wepLv * 0.025f + marksLv * 0.015f).coerceIn(1.0f, 1.45f)

        return RangedCombatProfile(
            weaponSkill = weaponSkill,
            damageMultiplier = dmgMult,
            critChance = critChance,
            critMultiplier = critMult,
            spreadMultiplier = spreadMult,
            cooldownMultiplier = cdMult,
            velocityMultiplier = velMult,
            fireMarksmanshipXp = 4,
            fireWeaponXp = 6,
            hitMarksmanshipXp = 10,
            hitWeaponXp = 14,
        )
    }

    /** Computes automatic Dodge odds from DODGE skill, EVASIVE_FOOTWORK, encumbrance, and stamina fatigue. */
    fun dodgeChance(
        skills: PlayerSkills,
        encumbranceRatio: Float,
        staminaRatio: Float,
        isSneaking: Boolean = false,
        dodgeBonus: Float = 0f,
    ): Float {
        val dodgeLv = skills.getLevel(SkillId.DODGE)
        val footworkProg = skills.getProficiencyProgress(ProficiencyId.EVASIVE_FOOTWORK).progress
        val base = BASE_DODGE_CHANCE + dodgeLv * 0.036f + footworkProg * 0.11f
        val encPenalty = (encumbranceRatio.coerceIn(0f, 1.5f) - 0.35f).coerceAtLeast(0f) * 0.22f
        val fatiguePenalty = if (staminaRatio < 0.25f) (0.25f - staminaRatio) * 0.35f else 0f
        val sneakPenalty = if (isSneaking) 0.03f else 0f
        return (base + dodgeBonus - encPenalty - fatiguePenalty - sneakPenalty).coerceIn(MIN_DODGE_CHANCE, MAX_DODGE_CHANCE)
    }

    fun rollDodge(
        skills: PlayerSkills,
        encumbranceRatio: Float,
        staminaRatio: Float,
        isSneaking: Boolean,
        rng: Random,
        dodgeBonus: Float = 0f,
    ): DodgeRollResult {
        val chance = dodgeChance(skills, encumbranceRatio, staminaRatio, isSneaking, dodgeBonus)
        val dodged = rng.nextFloat() < chance
        return DodgeRollResult(
            dodged = dodged,
            chance = chance,
            dodgeSkillXp = if (dodged) 18 else 6,
            footworkProfXp = if (dodged) 14 else 4,
        )
    }

    /** Computes scaled reload duration in seconds and positive XP earned for loading a weapon or tool. */
    fun reloadTimeAndXp(itemId: Int, unitsLoaded: Int, skills: PlayerSkills): Pair<Float, Int> {
        val skill = rangedSkillForItem(itemId)
        val lv = skills.getLevel(skill)
        val ordBonus = if (skill == SkillId.LAUNCHERS) {
            skills.getProficiencyProgress(ProficiencyId.ORDNANCE_HANDLING).progress * 0.18f
        } else 0f
        val baseSec = when (itemId) {
            ItemId.SHOTGUN -> 0.45f + unitsLoaded * 0.18f
            ItemId.SMG -> 1.15f + unitsLoaded * 0.02f
            ItemId.GRENADE_LAUNCHER -> 1.45f + unitsLoaded * 0.25f
            ItemId.RIFLE -> 1.10f + unitsLoaded * 0.04f
            ItemId.PISTOL -> 0.85f + unitsLoaded * 0.025f
            else -> 0.70f
        }
        val speedFactor = (1.0f - lv * 0.045f - ordBonus).coerceIn(0.45f, 1.0f)
        val sec = (baseSec * speedFactor).coerceIn(0.35f, 2.5f)
        val xp = (3 + unitsLoaded.coerceAtMost(8) / 2).coerceAtLeast(3)
        return sec to xp
    }

    /** Applies a random crit roll onto base damage scaled by [damageMultiplier]. */
    fun resolveHitDamage(
        baseDamage: Float,
        damageMultiplier: Float,
        critChance: Float,
        critMultiplier: Float,
        rng: Random,
    ): Pair<Float, Boolean> {
        val isCrit = rng.nextFloat() < critChance
        val dmg = baseDamage * damageMultiplier * (if (isCrit) critMultiplier else 1f)
        return dmg to isCrit
    }

    /** Formats a human-readable percentage label (e.g., "32%") for dodge/hack tooltips. */
    fun percentLabel(value: Float): String = "${(value * 100f).roundToInt().coerceIn(0, 100)}%"
}
