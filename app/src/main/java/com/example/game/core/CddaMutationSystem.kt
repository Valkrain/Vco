package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

enum class MutationLine(
    val label: String,
    val serumItemId: Int,
    val thresholdLabel: String,
    val accentHex: Long,
) {
    ALPHA("Alpha", ItemId.SERUM_ALPHA, "Prime Apex", 0xFF38BDF8),
    BEAST("Beast", ItemId.SERUM_BEAST, "Apex Predator", 0xFFF59E0B),
    MEDICAL("Medical", ItemId.SERUM_MEDICAL, "Deadened Vessel", 0xFF34D399),
    CHITIN("Chitin", ItemId.SERUM_CHITIN, "Carapace Hive", 0xFFA78BFA);

    companion object {
        fun fromSerumItemId(itemId: Int): MutationLine? = entries.firstOrNull { it.serumItemId == itemId }
        fun fromName(name: String): MutationLine? = entries.firstOrNull { it.name == name }
    }
}

enum class MutationId(
    val label: String,
    val line: MutationLine,
    val isPositive: Boolean,
    val isThreshold: Boolean,
    val summary: String,
) {
    // Alpha line
    ALPHA_FOCUS("Keen Intellect", MutationLine.ALPHA, true, false, "+2 INT and +1 PER."),
    ALPHA_PRIME("Prime Physique", MutationLine.ALPHA, true, false, "+2 STR and +1 DEX."),
    ALPHA_HIGH_METAB("Hyper-Metabolism", MutationLine.ALPHA, false, false, "+30% hunger/thirst drain."),
    ALPHA_THRESHOLD("Prime Apex", MutationLine.ALPHA, true, true, "Threshold: +1 all stats and +15% XP."),

    // Beast line
    BEAST_CLAWS("Retractable Claws", MutationLine.BEAST, true, false, "+28% unarmed & melee strike damage."),
    BEAST_FURRED("Dense Fur", MutationLine.BEAST, true, false, "+9°C natural thermal insulation."),
    BEAST_NOCTURNAL("Feral Night Sight", MutationLine.BEAST, true, false, "Strong dark/night reading & sight clarity."),
    BEAST_FERAL_HUNGER("Carnivore Appetite", MutationLine.BEAST, false, false, "+25% hunger drain."),
    BEAST_THRESHOLD("Apex Predator", MutationLine.BEAST, true, true, "Threshold: +2 STR, +8 speed, +15% melee."),

    // Medical line
    MED_REGEN("Accelerated Healing", MutationLine.MEDICAL, true, false, "+45% limb regeneration rate."),
    MED_PAIN_DAMP("Muted Nerves", MutationLine.MEDICAL, true, false, "-35% effective pain penalty."),
    MED_WEAK_STOMACH("Chem-Sensitive Gut", MutationLine.MEDICAL, false, false, "+40% spoilage illness risk."),
    MED_THRESHOLD("Deadened Vessel", MutationLine.MEDICAL, true, true, "Threshold: -65% pain & +20% vital HP."),

    // Chitin line
    CHITIN_SCALES("Chitinous Plates", MutationLine.CHITIN, true, false, "+2.8 Cut / +2.2 Bash natural armor."),
    CHITIN_LIGHT_BONES("Hollow Frames", MutationLine.CHITIN, false, false, "-12% limb max HP, +6 move speed."),
    CHITIN_ACID_RES("Alkaline Hide", MutationLine.CHITIN, true, false, "+4.5 Acid resistance."),
    CHITIN_THRESHOLD("Carapace Hive", MutationLine.CHITIN, true, true, "Threshold: +4.5 Cut / +3.5 Bash armor.");

    companion object {
        fun fromName(name: String): MutationId? = entries.firstOrNull { it.name == name }
    }
}

data class MutationModifiers(
    val strBonus: Int = 0,
    val dexBonus: Int = 0,
    val intBonus: Int = 0,
    val perBonus: Int = 0,
    val meleeDamageMult: Float = 1f,
    val limbHpMult: Float = 1f,
    val vitalHpMult: Float = 1f,
    val healRateMult: Float = 1f,
    val hungerThirstMult: Float = 1f,
    val painPenaltyMult: Float = 1f,
    val warmthC: Float = 0f,
    val readingLightOffset: Float = 0f,
    val speedBonus: Int = 0,
    val xpGainMult: Float = 1f,
    val stomachVulnMult: Float = 1f,
    val cutArmorBonus: Float = 0f,
    val bashArmorBonus: Float = 0f,
    val acidArmorBonus: Float = 0f,
)

data class MutationOutcome(
    val gained: MutationId? = null,
    val removed: MutationId? = null,
    val crossedThreshold: MutationLine? = null,
    val message: String,
)

/** Per-character mutagen/serum state, line dosage counters, threshold lock, and modifier computation. */
class CddaMutationState {
    companion object {
        const val THRESHOLD_DOSES = 3
    }

    val mutations: MutableSet<MutationId> = LinkedHashSet()
    val lineDoses: MutableMap<MutationLine, Int> = LinkedHashMap()
    var thresholdLine: MutationLine? = null

    fun doseCount(line: MutationLine): Int = lineDoses[line] ?: 0

    fun injectMutagen(rng: Random = Random.Default): MutationOutcome {
        val candidates = MutationId.entries.filter { !it.isThreshold && it !in mutations }
        if (candidates.isEmpty()) {
            return MutationOutcome(message = "Your genome resists further random mutation.")
        }
        val pick = candidates[rng.nextInt(candidates.size)]
        mutations.add(pick)
        lineDoses[pick.line] = doseCount(pick.line) + 1
        return MutationOutcome(
            gained = pick,
            message = "Mutated: ${pick.label} (${if (pick.isPositive) "+" else "-"}${pick.line.label}).",
        )
    }

    fun injectSerum(line: MutationLine, rng: Random = Random.Default): MutationOutcome {
        val doses = doseCount(line) + 1
        lineDoses[line] = doses

        if (thresholdLine == null && doses >= THRESHOLD_DOSES) {
            val apex = MutationId.entries.firstOrNull { it.line == line && it.isThreshold }
            if (apex != null) {
                thresholdLine = line
                mutations.add(apex)
                return MutationOutcome(
                    gained = apex,
                    crossedThreshold = line,
                    message = "THRESHOLD CROSSED: ${line.thresholdLabel} (${line.label})!",
                )
            }
        }

        val candidates = MutationId.entries.filter { it.line == line && !it.isThreshold && it !in mutations }
        if (candidates.isEmpty()) {
            return MutationOutcome(message = "${line.label} Serum stabilized (${doses}/${THRESHOLD_DOSES}).")
        }
        val positives = candidates.filter { it.isPositive }
        val pool = if (positives.isNotEmpty() && rng.nextFloat() < 0.72f) positives else candidates
        val pick = pool[rng.nextInt(pool.size)]
        mutations.add(pick)
        return MutationOutcome(
            gained = pick,
            message = "${line.label} Serum: gained ${pick.label}.",
        )
    }

    fun injectPurifier(rng: Random = Random.Default): MutationOutcome {
        val removable = mutations.filter { !it.isThreshold }
        if (removable.isEmpty()) {
            return MutationOutcome(message = "Purifier finds no non-threshold mutations to remove.")
        }
        // Prefer cleansing negative mutations slightly more often
        val negatives = removable.filter { !it.isPositive }
        val pool = if (negatives.isNotEmpty() && rng.nextFloat() < 0.65f) negatives else removable
        val pick = pool[rng.nextInt(pool.size)]
        mutations.remove(pick)
        return MutationOutcome(
            removed = pick,
            message = "Purifier cleansed ${pick.label}.",
        )
    }

    fun computeModifiers(): MutationModifiers {
        var str = 0
        var dex = 0
        var intel = 0
        var per = 0
        var melee = 1f
        var limbHp = 1f
        var vitalHp = 1f
        var heal = 1f
        var hunger = 1f
        var pain = 1f
        var warmth = 0f
        var lightOff = 0f
        var speed = 0
        var xp = 1f
        var stomach = 1f
        var cutArm = 0f
        var bashArm = 0f
        var acidArm = 0f

        for (m in mutations) {
            when (m) {
                MutationId.ALPHA_FOCUS -> { intel += 2; per += 1 }
                MutationId.ALPHA_PRIME -> { str += 2; dex += 1 }
                MutationId.ALPHA_HIGH_METAB -> hunger *= 1.30f
                MutationId.ALPHA_THRESHOLD -> { str += 1; dex += 1; intel += 1; per += 1; xp *= 1.15f }
                MutationId.BEAST_CLAWS -> melee *= 1.28f
                MutationId.BEAST_FURRED -> warmth += 9f
                MutationId.BEAST_NOCTURNAL -> lightOff -= 0.22f
                MutationId.BEAST_FERAL_HUNGER -> hunger *= 1.25f
                MutationId.BEAST_THRESHOLD -> { str += 2; speed += 8; melee *= 1.15f }
                MutationId.MED_REGEN -> heal *= 1.45f
                MutationId.MED_PAIN_DAMP -> pain *= 0.65f
                MutationId.MED_WEAK_STOMACH -> stomach *= 1.40f
                MutationId.MED_THRESHOLD -> { pain *= 0.35f; vitalHp *= 1.20f }
                MutationId.CHITIN_SCALES -> { cutArm += 2.8f; bashArm += 2.2f }
                MutationId.CHITIN_LIGHT_BONES -> { limbHp *= 0.88f; speed += 6 }
                MutationId.CHITIN_ACID_RES -> acidArm += 4.5f
                MutationId.CHITIN_THRESHOLD -> { cutArm += 4.5f; bashArm += 3.5f }
            }
        }
        return MutationModifiers(
            strBonus = str,
            dexBonus = dex,
            intBonus = intel,
            perBonus = per,
            meleeDamageMult = melee,
            limbHpMult = limbHp,
            vitalHpMult = vitalHp,
            healRateMult = heal,
            hungerThirstMult = hunger,
            painPenaltyMult = pain.coerceIn(0.15f, 1.5f),
            warmthC = warmth,
            readingLightOffset = lightOff,
            speedBonus = speed,
            xpGainMult = xp,
            stomachVulnMult = stomach,
            cutArmorBonus = cutArm,
            bashArmorBonus = bashArm,
            acidArmorBonus = acidArm,
        )
    }

    fun reset() {
        mutations.clear()
        lineDoses.clear()
        thresholdLine = null
    }

    /** Serializes into a compact `;`-safe string for `;MUTS=` sections. */
    fun serialize(): String {
        val muts = mutations.joinToString(",") { it.name }
        val doses = lineDoses.entries.filter { it.value > 0 }.joinToString(",") { "${it.key.name}:${it.value}" }
        val thr = thresholdLine?.name ?: ""
        return "$thr|$doses|$muts"
    }

    fun deserialize(encoded: String?) {
        reset()
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split('|')
        thresholdLine = parts.getOrNull(0)?.takeIf { it.isNotBlank() }?.let { MutationLine.fromName(it) }
        parts.getOrNull(1)?.split(',')?.forEach { token ->
            val kv = token.split(':')
            if (kv.size == 2) {
                val line = MutationLine.fromName(kv[0].trim())
                val count = kv[1].toIntOrNull()
                if (line != null && count != null && count > 0) lineDoses[line] = count
            }
        }
        parts.getOrNull(2)?.split(',')?.forEach { token ->
            MutationId.fromName(token.trim())?.let { mutations.add(it) }
        }
    }
}
