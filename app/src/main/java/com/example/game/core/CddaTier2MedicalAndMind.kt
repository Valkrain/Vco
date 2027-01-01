package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/** Durability/presence state of corrective eyewear for NEAR_SIGHTED survivors. */
enum class GlassesCondition(val label: String, val code: String, val accentHex: Long) {
    INTACT("Intact", "I", 0xFF34D399),
    CRACKED("Cracked", "C", 0xFFF59E0B),
    LOST("Lost / Off", "L", 0xFFEF4444),
}

/** HUD snapshot for asthma inhaler & corrective glasses traits. */
data class TraitGearHudState(
    val isAsthmatic: Boolean = false,
    val asthmaAttackSeverity: Int = 0,
    val inhalerReliefSeconds: Int = 0,
    val inhalerCount: Int = 0,
    val isNearSighted: Boolean = false,
    val glassesCondition: GlassesCondition = GlassesCondition.LOST,
    val glassesEquipped: Boolean = false,
    val glassesStrapped: Boolean = false,
    val glassesItemCount: Int = 0,
    val strapItemCount: Int = 0,
    val visionBlurAlpha: Float = 0f,
    val accuracyPenaltyDeg: Float = 0f,
    val statusAlert: String = "",
)

/**
 * Interactive CDDA trait constraints for `ASTHMATIC` (bronchospasm/suffocation without rescue inhaler)
 * and `NEAR_SIGHTED` (edge blur, aim spread penalty, and head-hit crack/loss risk when unstrapped).
 */
class AsthmaAndGlassesState {
    /** Escalating airway constriction (0..100). Above 75 inflicts strict suffocation HP loss! */
    var asthmaAttackSeverity: Float = 0f
    var inhalerReliefSeconds: Float = 0f

    var glassesEquipped: Boolean = false
    var glassesCondition: GlassesCondition = GlassesCondition.LOST
    var glassesStrapped: Boolean = false
    var equippedGlassesItemId: Int = 0

    fun reset() {
        asthmaAttackSeverity = 0f
        inhalerReliefSeconds = 0f
        glassesEquipped = false
        glassesCondition = GlassesCondition.LOST
        glassesStrapped = false
        equippedGlassesItemId = 0
    }

    /** Returns suffocation HP damage to apply this tick (strict CDDA risk when untreated). */
    fun tickAsthma(
        dtSeconds: Float,
        isAsthmatic: Boolean,
        isSprinting: Boolean,
        inSmokeOrDust: Boolean,
        isSwimming: Boolean,
    ): Float {
        if (!isAsthmatic || dtSeconds <= 0f) {
            if (!isAsthmatic) {
                asthmaAttackSeverity = 0f
                inhalerReliefSeconds = 0f
            }
            return 0f
        }
        if (inhalerReliefSeconds > 0f) {
            inhalerReliefSeconds = (inhalerReliefSeconds - dtSeconds).coerceAtLeast(0f)
            asthmaAttackSeverity = (asthmaAttackSeverity - dtSeconds * 6.5f).coerceAtLeast(0f)
            return 0f
        }
        val triggerRate = when {
            inSmokeOrDust -> 4.6f
            isSwimming && isSprinting -> 3.4f
            isSprinting -> 2.1f
            inSmokeOrDust -> 3.8f
            else -> 0.25f
        }
        asthmaAttackSeverity = (asthmaAttackSeverity + triggerRate * dtSeconds).coerceIn(0f, 100f)
        // Strict CDDA suffocation risk: severe bronchospasm causes rapid HP loss
        return when {
            asthmaAttackSeverity >= 90f -> 4.2f * dtSeconds
            asthmaAttackSeverity >= 75f -> 1.8f * dtSeconds
            else -> 0f
        }
    }

    fun useRescueInhaler(): Boolean {
        inhalerReliefSeconds = 180f
        asthmaAttackSeverity = (asthmaAttackSeverity - 65f).coerceAtLeast(0f)
        return true
    }

    fun equipGlasses(itemId: Int) {
        if (itemId != ItemId.EYEGLASSES && itemId != ItemId.BIFOCALS) return
        glassesEquipped = true
        equippedGlassesItemId = itemId
        glassesCondition = GlassesCondition.INTACT
    }

    fun removeGlasses() {
        glassesEquipped = false
        glassesCondition = GlassesCondition.LOST
        equippedGlassesItemId = 0
    }

    /** Rolls head-hit risk to crack or knock off unstrapped eyeglasses. */
    fun rollHeadHitRisk(headDamage: Float, rng: Random): String? {
        if (!glassesEquipped || glassesCondition == GlassesCondition.LOST || headDamage < 3f) return null
        val baseChance = (headDamage / 24f).coerceIn(0.08f, 0.65f)
        val chance = if (glassesStrapped) baseChance * 0.25f else baseChance
        if (rng.nextFloat() >= chance) return null
        return if (glassesCondition == GlassesCondition.INTACT) {
            glassesCondition = GlassesCondition.CRACKED
            "Your glasses cracked from a head hit!"
        } else {
            glassesEquipped = false
            glassesCondition = GlassesCondition.LOST
            equippedGlassesItemId = 0
            "Your glasses shattered and fell off!"
        }
    }

    fun visionBlurAlpha(isNearSighted: Boolean): Float {
        if (!isNearSighted) return 0f
        return when {
            !glassesEquipped || glassesCondition == GlassesCondition.LOST -> 0.58f
            glassesCondition == GlassesCondition.CRACKED -> 0.26f
            else -> 0f
        }
    }

    fun accuracyPenaltyDeg(isNearSighted: Boolean): Float {
        if (!isNearSighted) return 0f
        return when {
            !glassesEquipped || glassesCondition == GlassesCondition.LOST -> 8.5f
            glassesCondition == GlassesCondition.CRACKED -> 3.2f
            else -> 0f
        }
    }

    fun hudSnapshot(isAsthmatic: Boolean, isNearSighted: Boolean, slots: Array<InventorySlot>): TraitGearHudState {
        var inhalers = 0
        var glassesCount = 0
        var straps = 0
        for (s in slots) {
            if (s.isEmpty) continue
            when (s.itemId) {
                ItemId.RESCUE_INHALER -> inhalers += s.count
                ItemId.EYEGLASSES, ItemId.BIFOCALS -> glassesCount += s.count
                ItemId.GLASSES_STRAP -> straps += s.count
            }
        }
        val blur = visionBlurAlpha(isNearSighted)
        val spread = accuracyPenaltyDeg(isNearSighted)
        val alert = when {
            isAsthmatic && asthmaAttackSeverity >= 75f -> "ASTHMA ATTACK — USE INHALER!"
            isAsthmatic && asthmaAttackSeverity >= 40f -> "Wheezing — Airways Tightening"
            isNearSighted && (!glassesEquipped || glassesCondition == GlassesCondition.LOST) -> "Near-Sighted Blur (No Glasses)"
            isNearSighted && glassesCondition == GlassesCondition.CRACKED -> "Cracked Glasses"
            else -> ""
        }
        return TraitGearHudState(
            isAsthmatic = isAsthmatic,
            asthmaAttackSeverity = asthmaAttackSeverity.roundToInt(),
            inhalerReliefSeconds = inhalerReliefSeconds.roundToInt(),
            inhalerCount = inhalers,
            isNearSighted = isNearSighted,
            glassesCondition = glassesCondition,
            glassesEquipped = glassesEquipped,
            glassesStrapped = glassesStrapped,
            glassesItemCount = glassesCount,
            strapItemCount = straps,
            visionBlurAlpha = blur,
            accuracyPenaltyDeg = spread,
            statusAlert = alert,
        )
    }

    fun encode(): String =
        "tgear_v1|${(asthmaAttackSeverity * 10f).roundToInt()}|${(inhalerReliefSeconds * 10f).roundToInt()}|" +
            "${if (glassesEquipped) 1 else 0}|${glassesCondition.code}|${if (glassesStrapped) 1 else 0}|$equippedGlassesItemId"

    fun decode(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val p = raw.split('|')
        if (p.size < 7 || p[0] != "tgear_v1") return
        asthmaAttackSeverity = (p[1].toIntOrNull() ?: 0) / 10f
        inhalerReliefSeconds = (p[2].toIntOrNull() ?: 0) / 10f
        glassesEquipped = p[3] == "1"
        glassesCondition = GlassesCondition.entries.firstOrNull { it.code == p[4] } ?: GlassesCondition.LOST
        glassesStrapped = p[5] == "1"
        equippedGlassesItemId = p[6].toIntOrNull() ?: 0
    }
}

/** Raw ambiguous symptoms shown before medical diagnosis. */
enum class IllnessSymptom(val label: String) {
    COUGHING("Persistent Cough"),
    FEVER("Fever / Warmth"),
    CHILLS("Chills & Shivering"),
    NAUSEA("Nausea"),
    FATIGUE_SPIKE("Fatigue Spike"),
    CONGESTION("Nasal Congestion"),
}

/** Common illnesses tracked with symptom-first mystery diagnosis. */
enum class CommonIllness(
    val code: String,
    val label: String,
    val cureHint: String,
    val symptoms: List<IllnessSymptom>,
    val accentHex: Long,
) {
    COMMON_COLD("cold", "Common Cold", "Cold & Flu Meds, Cough Syrup, or rest warmly.", listOf(IllnessSymptom.COUGHING, IllnessSymptom.CONGESTION), 0xFF38BDF8),
    INFLUENZA("flu", "Influenza", "Cold & Flu Meds + Rest + Hydration.", listOf(IllnessSymptom.FEVER, IllnessSymptom.CHILLS, IllnessSymptom.FATIGUE_SPIKE, IllnessSymptom.COUGHING), 0xFFFB7185),
    SINUS_FEVER("sinus", "Sinus Fever", "Cough Syrup or Antibiotics + clean rest.", listOf(IllnessSymptom.CONGESTION, IllnessSymptom.FEVER), 0xFFF59E0B),
    FOOD_POISONING("fpois", "Food Poisoning", "Hydrate, rest, or take Antibiotics / Antiseptic.", listOf(IllnessSymptom.NAUSEA, IllnessSymptom.CHILLS), 0xFFA3E635),
    PARASITES("para", "Intestinal Parasites", "Antibiotics or cooked herbal remedy.", listOf(IllnessSymptom.NAUSEA, IllnessSymptom.FATIGUE_SPIKE), 0xFFC084FC),
}

/** HUD snapshot for Symptoms & Diagnosis card in Medical drawer. */
data class IllnessHudState(
    val activeIllness: CommonIllness? = null,
    val diagnosed: Boolean = false,
    val severityPercent: Int = 0,
    val symptomLabels: List<String> = emptyList(),
    val displayTitle: String = "Healthy",
    val cureHint: String = "",
    val hasThermometer: Boolean = false,
    val coldFluMedsCount: Int = 0,
    val coughSyrupCount: Int = 0,
    val antibioticsCount: Int = 0,
    val hasActiveCondition: Boolean = false,
)

/** Tracks common respiratory/viral illnesses with ambiguous symptoms until diagnosed. */
class CommonIllnessState {
    var activeIllness: CommonIllness? = null
    var diagnosed: Boolean = false
    var severity: Float = 0f
    var remainingSeconds: Float = 0f

    fun reset() {
        activeIllness = null
        diagnosed = false
        severity = 0f
        remainingSeconds = 0f
    }

    fun contract(illness: CommonIllness, durationSeconds: Float = 420f, initialSeverity: Float = 42f) {
        activeIllness = illness
        diagnosed = false
        severity = initialSeverity.coerceIn(10f, 100f)
        remainingSeconds = durationSeconds.coerceIn(60f, 1200f)
    }

    /** Attempts symptom-based diagnosis using Health Care skill, Thermometer, and Medical book bonus. */
    fun diagnose(
        healthCareLevel: Int,
        hasThermometer: Boolean,
        hasMedBook: Boolean,
        rng: Random,
    ): Pair<Boolean, String> {
        val current = activeIllness ?: return true to "No active illness symptoms detected."
        if (diagnosed) return true to "Confirmed: ${current.label}. ${current.cureHint}"
        val chance = (0.35f + healthCareLevel * 0.14f + (if (hasThermometer) 0.35f else 0f) + (if (hasMedBook) 0.25f else 0f))
            .coerceIn(0.25f, 0.99f)
        return if (rng.nextFloat() < chance) {
            diagnosed = true
            true to "Diagnosed: ${current.label}. ${current.cureHint}"
        } else {
            false to "Diagnosis inconclusive — symptoms look ambiguous. Try a Thermometer or raise Health Care."
        }
    }

    fun treatWith(itemId: Int): String? {
        val cur = activeIllness ?: return null
        val effective = when (cur) {
            CommonIllness.COMMON_COLD -> itemId == ItemId.COLD_FLU_MEDS || itemId == ItemId.COUGH_SYRUP
            CommonIllness.INFLUENZA -> itemId == ItemId.COLD_FLU_MEDS
            CommonIllness.SINUS_FEVER -> itemId == ItemId.COUGH_SYRUP || itemId == ItemId.ANTIBIOTICS
            CommonIllness.FOOD_POISONING -> itemId == ItemId.ANTIBIOTICS || itemId == ItemId.ANTISEPTIC_VIAL
            CommonIllness.PARASITES -> itemId == ItemId.ANTIBIOTICS
        }
        return if (effective) {
            val label = if (diagnosed) cur.label else "illness"
            reset()
            "Treated $label — symptoms clearing rapidly."
        } else {
            // Mild symptomatic relief even if wrong med
            remainingSeconds = (remainingSeconds - 30f).coerceAtLeast(30f)
            severity = (severity - 8f).coerceAtLeast(10f)
            "Mild relief only — that medicine didn't target the root cause."
        }
    }

    fun tick(dtSeconds: Float, survival: CddaSurvivalState, isColdAndWet: Boolean, isResting: Boolean) {
        val cur = activeIllness ?: return
        if (dtSeconds <= 0f) return
        val recoveryRate = if (isResting) 1.75f else 1.0f
        remainingSeconds -= dtSeconds * recoveryRate
        if (remainingSeconds <= 0f) {
            reset()
            return
        }
        when (cur) {
            CommonIllness.COMMON_COLD -> {
                survival.fatigue = (survival.fatigue + 0.08f * dtSeconds).coerceIn(0f, CddaSurvivalState.MAX_FATIGUE)
                survival.recordMoraleEvent("illness_cold", if (diagnosed) "Common Cold" else "Sick (Coughing)", -6, 4f, MoraleCategory.PAIN)
            }
            CommonIllness.INFLUENZA -> {
                survival.fatigue = (survival.fatigue + 0.19f * dtSeconds).coerceIn(0f, CddaSurvivalState.MAX_FATIGUE)
                survival.thirst = (survival.thirst - 0.16f * dtSeconds).coerceIn(0f, CddaSurvivalState.MAX_THIRST)
                survival.recordMoraleEvent("illness_flu", if (diagnosed) "Influenza" else "Sick (Fever & Chills)", -14, 4f, MoraleCategory.PAIN)
            }
            CommonIllness.SINUS_FEVER -> {
                survival.focus = (survival.focus - 0.15f * dtSeconds).coerceAtLeast(CddaSurvivalState.MIN_FOCUS)
                survival.recordMoraleEvent("illness_sinus", if (diagnosed) "Sinus Fever" else "Sick (Congested)", -9, 4f, MoraleCategory.PAIN)
            }
            CommonIllness.FOOD_POISONING -> {
                survival.thirst = (survival.thirst - 0.25f * dtSeconds).coerceIn(0f, CddaSurvivalState.MAX_THIRST)
                survival.recordMoraleEvent("illness_fp", if (diagnosed) "Food Poisoning" else "Sick (Nausea)", -16, 4f, MoraleCategory.DISGUST)
            }
            CommonIllness.PARASITES -> {
                survival.fatigue = (survival.fatigue + 0.12f * dtSeconds).coerceIn(0f, CddaSurvivalState.MAX_FATIGUE)
                survival.recordMoraleEvent("illness_para", if (diagnosed) "Parasites" else "Sick (Fatigued)", -10, 4f, MoraleCategory.DISGUST)
            }
        }
        if (isColdAndWet) {
            remainingSeconds = (remainingSeconds + dtSeconds * 0.35f).coerceAtMost(1200f)
        }
    }

    /** Ambient exposure roll when player stays wet & freezing outdoors. */
    fun rollExposure(dtSeconds: Float, isColdAndWet: Boolean, rng: Random): CommonIllness? {
        if (activeIllness != null || !isColdAndWet || dtSeconds <= 0f) return null
        val chance = (0.0045f * dtSeconds).coerceAtMost(0.05f)
        if (rng.nextFloat() >= chance) return null
        val picked = if (rng.nextFloat() < 0.65f) CommonIllness.COMMON_COLD else CommonIllness.INFLUENZA
        contract(picked)
        return picked
    }

    fun hudSnapshot(slots: Array<InventorySlot>, metabolism: CddaMetabolismState? = null): IllnessHudState {
        var thermo = false
        var coldMeds = 0
        var syrup = 0
        var abx = 0
        for (s in slots) {
            if (s.isEmpty) continue
            when (s.itemId) {
                ItemId.THERMOMETER -> thermo = true
                ItemId.COLD_FLU_MEDS -> coldMeds += s.count
                ItemId.COUGH_SYRUP -> syrup += s.count
                ItemId.ANTIBIOTICS -> abx += s.count
            }
        }
        val effective = activeIllness ?: when {
            metabolism?.hasFoodPoisoning == true -> CommonIllness.FOOD_POISONING
            metabolism?.hasParasites == true -> CommonIllness.PARASITES
            else -> null
        }
        if (effective == null) {
            return IllnessHudState(
                hasThermometer = thermo,
                coldFluMedsCount = coldMeds,
                coughSyrupCount = syrup,
                antibioticsCount = abx,
            )
        }
        val isDiagnosed = if (activeIllness != null) diagnosed else true
        return IllnessHudState(
            activeIllness = effective,
            diagnosed = isDiagnosed,
            severityPercent = if (activeIllness != null) severity.roundToInt() else 50,
            symptomLabels = effective.symptoms.map { it.label },
            displayTitle = if (isDiagnosed) effective.label else "Undiagnosed Illness",
            cureHint = if (isDiagnosed) effective.cureHint else "Use Diagnose (Health Care / Thermometer / Medical Book) to identify.",
            hasThermometer = thermo,
            coldFluMedsCount = coldMeds,
            coughSyrupCount = syrup,
            antibioticsCount = abx,
            hasActiveCondition = true,
        )
    }

    fun encode(): String {
        val code = activeIllness?.code ?: "-"
        return "illn_v1|$code|${if (diagnosed) 1 else 0}|${(severity * 10f).roundToInt()}|${(remainingSeconds * 10f).roundToInt()}"
    }

    fun decode(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val p = raw.split('|')
        if (p.size < 5 || p[0] != "illn_v1") return
        activeIllness = CommonIllness.entries.firstOrNull { it.code == p[1] }
        diagnosed = p[2] == "1"
        severity = (p[3].toIntOrNull() ?: 0) / 10f
        remainingSeconds = (p[4].toIntOrNull() ?: 0) / 10f
    }
}

/** Mental / Morale threshold tiers matching strict CDDA rules. */
enum class MoraleThreshold(val label: String, val accentHex: Long) {
    ELATED("Elated", 0xFF34D399),
    CONTENT("Content", 0xFF38BDF8),
    LOW("Low", 0xFFF59E0B),
    DEPRESSED("Depressed", 0xFFFB7185),
    BROKEN("Broken", 0xFFEF4444),
}

/** HUD snapshot for Morale Thresholds, guilt, refusal state, and hallucinations. */
data class MentalHudState(
    val threshold: MoraleThreshold = MoraleThreshold.CONTENT,
    val moraleTotal: Int = 0,
    val blocksCraftAndRead: Boolean = false,
    val guiltSeconds: Int = 0,
    val hallucinationIntensity: Int = 0,
    val refusalReason: String = "",
)

/** Evaluates strict CDDA morale thresholds, guilt penalties, and non-destructive hallucination pressure. */
class MentalThresholdState {
    var guiltSeconds: Float = 0f
    var hallucinationIntensity: Float = 0f
    var lastMoraleTotal: Int = 0

    fun reset() {
        guiltSeconds = 0f
        hallucinationIntensity = 0f
        lastMoraleTotal = 0
    }

    fun recordGuilt(durationSeconds: Float = 120f) {
        guiltSeconds = maxOf(guiltSeconds, durationSeconds.coerceIn(10f, 600f))
    }

    fun thresholdFor(moraleTotal: Int): MoraleThreshold = when {
        moraleTotal >= 35 -> MoraleThreshold.ELATED
        moraleTotal >= -5 -> MoraleThreshold.CONTENT
        moraleTotal >= -24 -> MoraleThreshold.LOW
        moraleTotal >= -50 -> MoraleThreshold.DEPRESSED
        else -> MoraleThreshold.BROKEN
    }

    val threshold: MoraleThreshold get() = thresholdFor(lastMoraleTotal)

    /** Strict CDDA rule: Depressed or Broken morale blocks crafting & reading (emergency actions exempted). */
    val blocksCraftAndRead: Boolean
        get() = threshold == MoraleThreshold.DEPRESSED || threshold == MoraleThreshold.BROKEN

    fun tick(dtSeconds: Float, survival: CddaSurvivalState, withdrawalSeverity: Float) {
        if (dtSeconds <= 0f) return
        if (guiltSeconds > 0f) {
            guiltSeconds = (guiltSeconds - dtSeconds).coerceAtLeast(0f)
            survival.recordMoraleEvent("guilt_weight", "Guilt", -14, 4f, MoraleCategory.DISGUST)
        }
        lastMoraleTotal = survival.moraleTotal()
        val thr = thresholdFor(lastMoraleTotal)
        val targetHallucination = when {
            thr == MoraleThreshold.BROKEN -> 75f
            withdrawalSeverity >= 55f -> 45f
            thr == MoraleThreshold.DEPRESSED && survival.fatigue >= 80f -> 35f
            else -> 0f
        }
        hallucinationIntensity = if (hallucinationIntensity < targetHallucination) {
            (hallucinationIntensity + dtSeconds * 6f).coerceAtMost(targetHallucination)
        } else {
            (hallucinationIntensity - dtSeconds * 10f).coerceAtLeast(targetHallucination)
        }
    }

    fun shouldSpawnHallucination(dtSeconds: Float, rng: Random): Boolean {
        if (hallucinationIntensity < 25f || dtSeconds <= 0f) return false
        val chance = (hallucinationIntensity / 100f) * 0.14f * dtSeconds
        return rng.nextFloat() < chance
    }

    fun hudSnapshot(): MentalHudState {
        val thr = threshold
        val blocked = blocksCraftAndRead
        val reason = if (blocked) {
            "Too ${thr.label.lowercase()} to focus on crafting or reading. Eat, rest, treat pain, or raise morale."
        } else ""
        return MentalHudState(
            threshold = thr,
            moraleTotal = lastMoraleTotal,
            blocksCraftAndRead = blocked,
            guiltSeconds = guiltSeconds.roundToInt(),
            hallucinationIntensity = hallucinationIntensity.roundToInt(),
            refusalReason = reason,
        )
    }

    fun encode(): String =
        "mind_v1|${(guiltSeconds * 10f).roundToInt()}|${(hallucinationIntensity * 10f).roundToInt()}|$lastMoraleTotal"

    fun decode(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val p = raw.split('|')
        if (p.size < 4 || p[0] != "mind_v1") return
        guiltSeconds = (p[1].toIntOrNull() ?: 0) / 10f
        hallucinationIntensity = (p[2].toIntOrNull() ?: 0) / 10f
        lastMoraleTotal = p[3].toIntOrNull() ?: 0
    }
}
