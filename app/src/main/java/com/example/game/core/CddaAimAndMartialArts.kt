package com.example.game.core

import kotlin.math.roundToInt

/** Staged CDDA firearm aiming tiers advanced by holding Aim and consumed on Fire. */
enum class AimTier(
    val label: String,
    val accentHex: Long,
    val dispersionMult: Float,
    val damageMult: Float,
    val critBonus: Float,
) {
    QUICK("QUICK", 0xFF94A3B8, dispersionMult = 1.00f, damageMult = 1.00f, critBonus = 0.00f),
    CAREFUL("CAREFUL", 0xFFF59E0B, dispersionMult = 0.56f, damageMult = 1.18f, critBonus = 0.14f),
    PRECISE("PRECISE", 0xFF34D399, dispersionMult = 0.24f, damageMult = 1.38f, critBonus = 0.30f),
}

/** Snapshot of live firearm aiming state exposed to the HUD reticle and first-person renderer. */
data class FirearmAimSnapshot(
    val holdingFirearm: Boolean = false,
    val isAiming: Boolean = false,
    val progress: Float = 0f,
    val tier: AimTier = AimTier.QUICK,
    val dispersionDeg: Float = 4.5f,
    val reticleSpreadNorm: Float = 1f,
    val viewmodelCentering: Float = 0f,
)

/** Outcome of a single discharged firearm shot evaluated at the current steadiness tier. */
data class AimedShotParams(
    val tier: AimTier,
    val dispersionDeg: Float,
    val damageMultiplier: Float,
    val critChanceBonus: Float,
    val recoilKick: Float,
)

object CddaFirearmAimRules {
    const val CAREFUL_THRESHOLD = 0.42f
    const val PRECISE_THRESHOLD = 0.92f

    fun tierForProgress(progress: Float): AimTier = when {
        progress >= PRECISE_THRESHOLD -> AimTier.PRECISE
        progress >= CAREFUL_THRESHOLD -> AimTier.CAREFUL
        else -> AimTier.QUICK
    }

    /**
     * Advances or decays aim steadiness progress (`0f..1f`) over [dtSeconds].
     * Holding Aim steadily tightens dispersion based on Marksmanship skill, sights, pain,
     * arm encumbrance, and stamina. Rapid movement degrades steadiness.
     */
    fun stepAimProgress(
        currentProgress: Float,
        isAimingHeld: Boolean,
        isMovingFast: Boolean,
        dtSeconds: Float,
        marksmanshipLevel: Int,
        marksmansEyeProgress: Float,
        sightBonus: Float,
        armEncumbrance: Int,
        pain: Float,
        staminaRatio: Float,
    ): Float {
        if (dtSeconds <= 0f) return currentProgress.coerceIn(0f, 1f)
        if (!isAimingHeld) {
            return (currentProgress - dtSeconds * 1.85f).coerceIn(0f, 1f)
        }
        val skillFactor = 1f + marksmanshipLevel * 0.08f + marksmansEyeProgress * 0.22f + sightBonus.coerceIn(0f, 0.45f)
        val encPenalty = (1f - armEncumbrance * 0.0065f).coerceIn(0.58f, 1f)
        val painPenalty = (1f - (pain / 140f)).coerceIn(0.55f, 1f)
        val stamFactor = if (staminaRatio < 0.22f) 0.55f else 1f
        val moveFactor = if (isMovingFast) 0.25f else 1f
        // ~0.55–0.70s to CAREFUL (0.42), ~1.2–1.5s to PRECISE (0.92)
        val gainPerSec = 0.78f * skillFactor * encPenalty * painPenalty * stamFactor * moveFactor
        val next = if (isMovingFast && currentProgress > 0.48f) {
            currentProgress - dtSeconds * 0.65f
        } else {
            currentProgress + gainPerSec * dtSeconds
        }
        return next.coerceIn(0f, 1f)
    }

    /** Evaluates current dispersion angle (degrees) and shot multipliers for a held firearm. */
    fun evaluateShot(
        itemId: Int,
        aimProgress: Float,
        recoilPenalty: Float,
        marksmanshipLevel: Int,
        armEncumbrance: Int,
        pain: Float,
        sightDispersionBonus: Float,
        recoilControlProgress: Float,
        isBileBlinded: Boolean = false,
    ): AimedShotParams {
        val clampedProg = aimProgress.coerceIn(0f, 1f)
        val tier = tierForProgress(clampedProg)
        val baseDisp = when (itemId) {
            ItemId.SHOTGUN -> 6.8f
            ItemId.SMG -> 5.6f
            ItemId.PISTOL -> 4.8f
            ItemId.RIFLE -> 3.4f
            ItemId.COMPOUND_CROSSBOW -> 3.6f
            ItemId.SURVIVAL_LONGBOW -> 4.2f
            ItemId.GRENADE_LAUNCHER -> 5.2f
            else -> 4.8f
        }
        val skillMult = (1f - marksmanshipLevel * 0.045f).coerceIn(0.52f, 1f)
        val encAdd = armEncumbrance * 0.07f
        val painAdd = (pain / 35f).coerceAtLeast(0f)
        val bileAdd = if (isBileBlinded) 5.5f else 0f
        val sightMult = (1f - sightDispersionBonus.coerceIn(0f, 0.35f))
        val interpMult = 1f - clampedProg * 0.76f
        val dispersion = ((baseDisp * interpMult * skillMult * sightMult) + encAdd + painAdd + recoilPenalty * 2.4f + bileAdd)
            .coerceIn(0.35f, 16f)

        val baseRecoil = when (itemId) {
            ItemId.SHOTGUN -> 0.82f
            ItemId.RIFLE -> 0.74f
            ItemId.GRENADE_LAUNCHER -> 0.86f
            ItemId.SMG -> 0.42f
            ItemId.PISTOL -> 0.48f
            else -> 0.35f
        }
        val recoilKick = (baseRecoil * (1f - recoilControlProgress * 0.25f)).coerceIn(0.18f, 0.95f)
        return AimedShotParams(
            tier = tier,
            dispersionDeg = dispersion,
            damageMultiplier = tier.damageMult,
            critChanceBonus = tier.critBonus,
            recoilKick = recoilKick,
        )
    }

    fun buildSnapshot(
        holdingFirearm: Boolean,
        isAiming: Boolean,
        progress: Float,
        dispersionDeg: Float,
    ): FirearmAimSnapshot {
        if (!holdingFirearm) return FirearmAimSnapshot()
        val p = progress.coerceIn(0f, 1f)
        val tier = tierForProgress(p)
        val spreadNorm = ((dispersionDeg - 0.35f) / 7.5f).coerceIn(0.08f, 1f)
        return FirearmAimSnapshot(
            holdingFirearm = true,
            isAiming = isAiming,
            progress = p,
            tier = tier,
            dispersionDeg = dispersionDeg,
            reticleSpreadNorm = spreadNorm,
            viewmodelCentering = if (isAiming) (0.35f + p * 0.65f).coerceIn(0f, 1f) else (p * 0.45f),
        )
    }
}

/** Weapon compatibility groups for CDDA Martial Arts Styles. */
enum class MartialArtWeaponGroup(val label: String) {
    UNARMED("Unarmed"),
    LIGHT_BLADE("Knives & Daggers"),
    BLUNT_BATON("Clubs, Crowbars & Batons"),
    HEAVY_BLADE_POLE("Swords, Axes & Spears"),
}

/** Active melee combat techniques triggered by unlocked Martial Arts styles. */
enum class MeleeTechniqueId(
    val label: String,
    val shortTag: String,
    val accentHex: Long,
    val damageMult: Float,
    val moveCostMult: Float,
    val knockbackBonus: Float,
    val staggerSeconds: Float,
    val armorPierceBonus: Float,
    /** Drives distinct first-person weapon/fist swing arc animation in the renderer. */
    val swingAnimCode: Int,
) {
    NONE("", "", 0xFF94A3B8, 1f, 1f, 0f, 0f, 0f, 0),
    RAPID_STRIKE("Rapid Strike", "RAPID", 0xFF38BDF8, 0.85f, 0.62f, 0.15f, 0.25f, 0f, 1),
    BRUTAL_STRIKE("Brutal Strike", "BRUTAL", 0xFFEF4444, 1.48f, 1.15f, 1.35f, 1.10f, 0.22f, 2),
    SWEEP_TRIP("Sweep & Trip", "SWEEP", 0xFFF59E0B, 1.05f, 0.95f, 1.85f, 1.85f, 0.05f, 3),
    FEINT("Feint Recovery", "FEINT", 0xFFA855F7, 0.72f, 0.55f, 0.10f, 0.45f, 0.10f, 4),
    COUNTERATTACK("Counterattack", "COUNTER", 0xFF34D399, 1.40f, 0.70f, 0.95f, 1.25f, 0.28f, 5),
}

/** Five authentic CDDA Martial Arts Styles, all unlocked exclusively through found manuals. */
enum class MartialArtStyleId(
    val code: String,
    val displayName: String,
    val shortLabel: String,
    val accentHex: Long,
    val manualItemId: Int,
    val compatibleGroups: Set<MartialArtWeaponGroup>,
    val stanceSummary: String,
    val techniques: List<MeleeTechniqueId>,
    val baseDamageBonus: Float,
    val blockReductionBonus: Float,
    val moveCostBonus: Float,
) {
    BRAWLING(
        code = "brawl",
        displayName = "Brawling",
        shortLabel = "BRAWL",
        accentHex = 0xFFEF4444,
        manualItemId = ItemId.BOOK_MA_BRAWLING,
        compatibleGroups = setOf(MartialArtWeaponGroup.UNARMED, MartialArtWeaponGroup.BLUNT_BATON),
        stanceSummary = "On-Move: +18% strike damage & heavy brawling knockback",
        techniques = listOf(MeleeTechniqueId.RAPID_STRIKE, MeleeTechniqueId.BRUTAL_STRIKE, MeleeTechniqueId.FEINT),
        baseDamageBonus = 0.12f,
        blockReductionBonus = 0.08f,
        moveCostBonus = 0.04f,
    ),
    BOXING(
        code = "box",
        displayName = "Boxing",
        shortLabel = "BOXING",
        accentHex = 0xFF3B82F6,
        manualItemId = ItemId.BOOK_MA_BOXING,
        compatibleGroups = setOf(MartialArtWeaponGroup.UNARMED),
        stanceSummary = "On-Block / On-Dodge: +25% counter speed & crisp jab combos",
        techniques = listOf(MeleeTechniqueId.RAPID_STRIKE, MeleeTechniqueId.COUNTERATTACK, MeleeTechniqueId.FEINT),
        baseDamageBonus = 0.18f,
        blockReductionBonus = 0.14f,
        moveCostBonus = 0.14f,
    ),
    KRAV_MAGA(
        code = "krav",
        displayName = "Krav Maga",
        shortLabel = "KRAV",
        accentHex = 0xFF84CC16,
        manualItemId = ItemId.BOOK_MA_KRAV_MAGA,
        compatibleGroups = setOf(
            MartialArtWeaponGroup.UNARMED,
            MartialArtWeaponGroup.LIGHT_BLADE,
            MartialArtWeaponGroup.BLUNT_BATON,
        ),
        stanceSummary = "On-Block: Riposte counter + disabling takedown sweeps",
        techniques = listOf(MeleeTechniqueId.BRUTAL_STRIKE, MeleeTechniqueId.COUNTERATTACK, MeleeTechniqueId.SWEEP_TRIP),
        baseDamageBonus = 0.15f,
        blockReductionBonus = 0.18f,
        moveCostBonus = 0.08f,
    ),
    ESKRIMA(
        code = "eskrima",
        displayName = "Eskrima",
        shortLabel = "ESKRIMA",
        accentHex = 0xFFF59E0B,
        manualItemId = ItemId.BOOK_MA_ESKRIMA,
        compatibleGroups = setOf(MartialArtWeaponGroup.LIGHT_BLADE, MartialArtWeaponGroup.BLUNT_BATON),
        stanceSummary = "On-Move / On-Hit: Blistering stick & knife flurries with low sweeps",
        techniques = listOf(MeleeTechniqueId.RAPID_STRIKE, MeleeTechniqueId.SWEEP_TRIP, MeleeTechniqueId.COUNTERATTACK),
        baseDamageBonus = 0.14f,
        blockReductionBonus = 0.12f,
        moveCostBonus = 0.16f,
    ),
    MEDIEVAL_SWORDSMANSHIP(
        code = "sword",
        displayName = "Fior di Battaglia",
        shortLabel = "SWORD",
        accentHex = 0xFFC084FC,
        manualItemId = ItemId.BOOK_MA_SWORDSMANSHIP,
        compatibleGroups = setOf(MartialArtWeaponGroup.HEAVY_BLADE_POLE),
        stanceSummary = "On-Block: Armor-piercing heavy cleave & polearm sweeps",
        techniques = listOf(MeleeTechniqueId.BRUTAL_STRIKE, MeleeTechniqueId.SWEEP_TRIP, MeleeTechniqueId.COUNTERATTACK),
        baseDamageBonus = 0.20f,
        blockReductionBonus = 0.16f,
        moveCostBonus = 0.05f,
    );

    companion object {
        fun fromCode(code: String?): MartialArtStyleId? = entries.firstOrNull { it.code == code }
        fun forManualItem(itemId: Int): MartialArtStyleId? = entries.firstOrNull { it.manualItemId == itemId }
    }
}

/** Transient combat stance timers updated by movement, blocks, and dodges. */
data class MartialArtStanceTimers(
    var onBlockCounterSec: Float = 0f,
    var onMoveMomentumSec: Float = 0f,
    var lastTechnique: MeleeTechniqueId = MeleeTechniqueId.NONE,
    var lastTechniqueTimerSec: Float = 0f,
    var strikeChainCount: Int = 0,
) {
    fun tick(dt: Float) {
        if (onBlockCounterSec > 0f) onBlockCounterSec = (onBlockCounterSec - dt).coerceAtLeast(0f)
        if (onMoveMomentumSec > 0f) onMoveMomentumSec = (onMoveMomentumSec - dt).coerceAtLeast(0f)
        if (lastTechniqueTimerSec > 0f) {
            lastTechniqueTimerSec = (lastTechniqueTimerSec - dt).coerceAtLeast(0f)
            if (lastTechniqueTimerSec <= 0f) lastTechnique = MeleeTechniqueId.NONE
        }
    }
}

data class MartialArtStrikeOutcome(
    val styleActive: Boolean,
    val styleName: String,
    val technique: MeleeTechniqueId,
    val damageMultiplier: Float,
    val moveCostMultiplier: Float,
    val knockbackBonus: Float,
    val staggerSeconds: Float,
    val armorPierceBonus: Float,
    val stanceTriggeredLabel: String = "",
)

object CddaMartialArtsRules {

    fun weaponGroupFor(itemId: Int): MartialArtWeaponGroup? {
        if (itemId <= 0) return MartialArtWeaponGroup.UNARMED
        if (CddaFirearmSystem.isFirearm(itemId)) return null
        return when (itemId) {
            ItemId.COMBAT_KNIFE, ItemId.STONE_KNIFE -> MartialArtWeaponGroup.LIGHT_BLADE
            ItemId.CROWBAR, ItemId.REINFORCED_CROWBAR, ItemId.WRENCH, ItemId.STONE_HAMMER,
            ItemId.PRIMITIVE_PRYBAR -> MartialArtWeaponGroup.BLUNT_BATON
            ItemId.SCRAP_AXE, ItemId.PIKE, ItemId.SPEAR, ItemId.SCRAP_SHOVEL,
            ItemId.WOOD_SWORD, ItemId.STONE_SWORD, ItemId.IRON_SWORD, ItemId.DIAMOND_SWORD,
            ItemId.VOID_SWORD, ItemId.IRON_AXE, ItemId.DIAMOND_AXE -> MartialArtWeaponGroup.HEAVY_BLADE_POLE
            else -> {
                val def = ItemRegistry.get(itemId)
                if (def != null && def.attackDamage >= 4.5f) MartialArtWeaponGroup.HEAVY_BLADE_POLE
                else if (def != null && def.attackDamage >= 2.0f) MartialArtWeaponGroup.BLUNT_BATON
                else MartialArtWeaponGroup.UNARMED
            }
        }
    }

    fun isCompatible(style: MartialArtStyleId, itemId: Int): Boolean {
        val group = weaponGroupFor(itemId) ?: return false
        return group in style.compatibleGroups
    }

    /**
     * Resolves active style bonuses, stance buffs, and triggered weapon technique for a melee swing.
     * Characters without an unlocked & active compatible style receive neutral baseline multipliers.
     */
    fun resolveStrike(
        activeStyle: MartialArtStyleId?,
        unlockedStyles: Set<MartialArtStyleId>,
        heldItemId: Int,
        meleeLevel: Int,
        timers: MartialArtStanceTimers,
        roll01: Float,
    ): MartialArtStrikeOutcome {
        if (activeStyle == null || activeStyle !in unlockedStyles || !isCompatible(activeStyle, heldItemId)) {
            return MartialArtStrikeOutcome(
                styleActive = false,
                styleName = "",
                technique = MeleeTechniqueId.NONE,
                damageMultiplier = 1f,
                moveCostMultiplier = 1f,
                knockbackBonus = 0f,
                staggerSeconds = 0f,
                armorPierceBonus = 0f,
            )
        }

        var dmgMult = 1f + activeStyle.baseDamageBonus + meleeLevel * 0.025f
        var costMult = (1f - activeStyle.moveCostBonus).coerceAtLeast(0.65f)
        var stanceLabel = ""

        // Stance triggers
        val counterReady = timers.onBlockCounterSec > 0f && MeleeTechniqueId.COUNTERATTACK in activeStyle.techniques
        if (counterReady) {
            timers.onBlockCounterSec = 0f
            stanceLabel = "RIPOSTE"
        } else if (timers.onMoveMomentumSec > 0f && (activeStyle == MartialArtStyleId.BRAWLING || activeStyle == MartialArtStyleId.ESKRIMA)) {
            dmgMult += 0.16f
            stanceLabel = "MOMENTUM"
        }

        // Technique selection
        val technique = when {
            counterReady -> MeleeTechniqueId.COUNTERATTACK
            else -> {
                val procChance = (0.28f + meleeLevel * 0.045f).coerceAtMost(0.72f)
                if (roll01 < procChance && activeStyle.techniques.isNotEmpty()) {
                    val nonCounter = activeStyle.techniques.filter { it != MeleeTechniqueId.COUNTERATTACK }
                    val pool = nonCounter.ifEmpty { activeStyle.techniques }
                    val idx = ((timers.strikeChainCount + (roll01 * 100f).roundToInt()) % pool.size).coerceIn(0, pool.lastIndex)
                    pool[idx]
                } else {
                    MeleeTechniqueId.NONE
                }
            }
        }

        timers.strikeChainCount = (timers.strikeChainCount + 1) % 1000
        if (technique != MeleeTechniqueId.NONE) {
            timers.lastTechnique = technique
            timers.lastTechniqueTimerSec = 1.6f
            dmgMult *= technique.damageMult
            costMult *= technique.moveCostMult
        }

        return MartialArtStrikeOutcome(
            styleActive = true,
            styleName = activeStyle.displayName,
            technique = technique,
            damageMultiplier = dmgMult,
            moveCostMultiplier = costMult.coerceIn(0.45f, 1.35f),
            knockbackBonus = technique.knockbackBonus,
            staggerSeconds = technique.staggerSeconds,
            armorPierceBonus = technique.armorPierceBonus,
            stanceTriggeredLabel = stanceLabel,
        )
    }

    fun encode(unlocked: Set<MartialArtStyleId>, active: MartialArtStyleId?): String {
        val list = unlocked.map { it.code }.sorted().joinToString(",")
        val act = active?.takeIf { it in unlocked }?.code ?: ""
        return "ma1|$act|$list"
    }

    fun decode(raw: String?): Pair<Set<MartialArtStyleId>, MartialArtStyleId?> {
        if (raw.isNullOrBlank()) return emptySet<MartialArtStyleId>() to null
        val parts = raw.split('|')
        if (parts.size < 3 || parts[0] != "ma1") return emptySet<MartialArtStyleId>() to null
        val unlocked = parts[2].split(',')
            .mapNotNull { MartialArtStyleId.fromCode(it.trim()) }
            .toSet()
        val active = MartialArtStyleId.fromCode(parts[1].trim())?.takeIf { it in unlocked }
        return unlocked to active
    }
}
