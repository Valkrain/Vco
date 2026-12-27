package com.example.game.core

import kotlin.math.roundToInt

/** Three-tier ambient lighting readout driving crafting, reading, medical, and gunsmith gating. */
enum class AmbientLightTier(
    val label: String,
    val shortLabel: String,
    val accentHex: Long,
) {
    BRIGHT("Bright Light", "BRIGHT", 0xFF34D399),
    DIM("Dim Light", "DIM", 0xFFF59E0B),
    DARK("Too Dark", "DARK", 0xFFEF4444),
}

/** Complexity class determining whether darkness blocks an action or merely slows it. */
enum class LightTaskKind {
    BASIC,
    COMPLEX,
}

data class AmbientLightReading(
    val effectiveLevel: Int = 15,
    val tier: AmbientLightTier = AmbientLightTier.BRIGHT,
    val sourceLabel: String = "Daylight",
) {
    val blocksComplexTasks: Boolean get() = tier == AmbientLightTier.DARK

    /** Duration multiplier applied to tasks under current lighting. */
    fun durationMultiplier(task: LightTaskKind): Float = when (tier) {
        AmbientLightTier.BRIGHT -> 1.0f
        AmbientLightTier.DIM -> if (task == LightTaskKind.COMPLEX) 1.25f else 1.35f
        AmbientLightTier.DARK -> if (task == LightTaskKind.COMPLEX) 1.0f else 1.85f
    }

    fun blockedReason(actionLabel: String): String =
        "Too dark to $actionLabel — need a flashlight, lit glowstick, weapon light, or nearby light."
}

/** Pure JVM evaluator for Cataclysm ambient light requirements. */
object CddaAmbientLight {
    const val BRIGHT_THRESHOLD = 7
    const val DIM_THRESHOLD = 3
    const val CAMP_FLARE_RADIUS = 8f

    /** Effective ambient light from sky, block light, held/equipped light gear, flares, and bionics. */
    fun evaluate(
        skyLightRaw: Int,
        blockLightRaw: Int,
        dayTime: Float,
        weatherSkyDarken: Float,
        heldItemId: Int,
        heldWeaponHasLightMod: Boolean,
        hasActiveFlareNear: Boolean,
        bionicFlashlightActive: Boolean,
        bionicNightVisionActive: Boolean,
        carriedLitGlowstick: Boolean = false,
    ): AmbientLightReading {
        val daylight = CddaPowerGridManager.solarDaylightFactor(dayTime)
        val weatherMult = (1f - weatherSkyDarken.coerceIn(0f, 0.72f) * 0.55f).coerceIn(0.35f, 1f)
        // Full moon / night sky retains faint ambient light outdoors (min 20% sky floor scaled by skyLight)
        val skyScale = (0.12f + daylight * 0.88f) * weatherMult
        val effectiveSky = (skyLightRaw.coerceIn(0, 15) * skyScale).roundToInt()

        var bestLevel = maxOf(effectiveSky, blockLightRaw.coerceIn(0, 15))
        var bestSource = when {
            effectiveSky >= blockLightRaw && effectiveSky >= BRIGHT_THRESHOLD -> "Daylight"
            blockLightRaw >= DIM_THRESHOLD -> "Local Light"
            effectiveSky >= DIM_THRESHOLD -> "Moonlight"
            else -> "Darkness"
        }

        fun consider(level: Int, source: String) {
            if (level > bestLevel) {
                bestLevel = level
                bestSource = source
            }
        }

        if (bionicFlashlightActive) consider(12, "Bionic Light")
        if (bionicNightVisionActive) consider(10, "Night Vision")
        if (heldWeaponHasLightMod) consider(11, "Weapon Light")
        if (hasActiveFlareNear) consider(11, "Camp Flare")
        if (carriedLitGlowstick) consider(8, "Glowstick")

        when (heldItemId) {
            ItemId.FLASHLIGHT -> consider(11, "Flashlight")
            ItemId.GLOWSTICK -> consider(9, "Glowstick")
            ItemId.CAMP_FLARE, ItemId.WELDING_TORCH -> consider(10, "Flare/Torch")
            ItemId.ITEM_POWERED_WORKLIGHT -> consider(11, "Worklight")
        }

        val clamped = bestLevel.coerceIn(0, 15)
        val tier = when {
            clamped >= BRIGHT_THRESHOLD -> AmbientLightTier.BRIGHT
            clamped >= DIM_THRESHOLD -> AmbientLightTier.DIM
            else -> AmbientLightTier.DARK
        }
        return AmbientLightReading(
            effectiveLevel = clamped,
            tier = tier,
            sourceLabel = if (tier == AmbientLightTier.DARK) "Darkness" else bestSource,
        )
    }

    /** Classifies whether a CDDA crafting recipe requires adequate light (COMPLEX) or is merely slowed (BASIC). */
    fun taskKindForRecipe(recipe: CddaCraftRecipe): LightTaskKind {
        val spec = recipe.skillSpec ?: return if (recipe.unlockTier == CddaUnlockTier.BASIC) LightTaskKind.BASIC else LightTaskKind.COMPLEX
        return when {
            recipe.unlockTier != CddaUnlockTier.BASIC -> LightTaskKind.COMPLEX
            spec.difficulty >= 2 -> LightTaskKind.COMPLEX
            spec.skill == SkillId.ELECTRONICS ||
                spec.skill == SkillId.APPLIED_SCIENCE ||
                spec.skill == SkillId.COMPUTERS ||
                spec.skill == SkillId.MECHANICS -> LightTaskKind.COMPLEX
            else -> LightTaskKind.BASIC
        }
    }

    /** Classifies medical items: splinting, antiseptic, sutures, and antibiotics require light; bandages/meds are basic. */
    fun taskKindForMedicalItem(itemId: Int): LightTaskKind = when (itemId) {
        ItemId.ANTISEPTIC_VIAL,
        ItemId.ANTIBIOTICS,
        ItemId.SPLINT,
        ItemId.MAKESHIFT_SPLINT,
        ItemId.TRAUMA_KIT,
        ItemId.MEDKIT -> LightTaskKind.COMPLEX
        else -> LightTaskKind.BASIC
    }
}
