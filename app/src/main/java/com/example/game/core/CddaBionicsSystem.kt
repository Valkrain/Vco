package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

enum class BionicMode {
    PASSIVE,
    TOGGLE,
    ACTIVE,
}

enum class BionicId(
    val itemId: Int,
    val label: String,
    val summary: String,
    val mode: BionicMode,
    val powerCostKj: Float,
    val maxPowerBonusKj: Float,
    val installDifficulty: Int,
    val pointCost: Int,
    val accentHex: Long,
) {
    POWER_STORAGE(
        itemId = ItemId.CBM_POWER_STORAGE,
        label = "Power Storage Mk.I",
        summary = "+400 kJ maximum bionic energy capacitor.",
        mode = BionicMode.PASSIVE,
        powerCostKj = 0f,
        maxPowerBonusKj = 400f,
        installDifficulty = 1,
        pointCost = 2,
        accentHex = 0xFF22D3EE,
    ),
    BATTERY_CHARGER(
        itemId = ItemId.CBM_BATTERY_CHARGER,
        label = "Kinetic Trickle Charger",
        summary = "Generates +3.5 kJ/s bionic energy while moving.",
        mode = BionicMode.PASSIVE,
        powerCostKj = 0f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 3,
        accentHex = 0xFF38BDF8,
    ),
    TARGETING(
        itemId = ItemId.CBM_TARGETING,
        label = "Targeting Optics",
        summary = "Toggle: tightens ranged spread (-35%) while draining 1.2 kJ/s.",
        mode = BionicMode.TOGGLE,
        powerCostKj = 1.2f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFF0EA5E9,
    ),
    SUBDERMAL_ARMOR(
        itemId = ItemId.CBM_SUBDERMAL_ARMOR,
        label = "Subdermal Carbon Plating",
        summary = "Passive +2.5 Cut / +2.0 Bash armor across all body zones.",
        mode = BionicMode.PASSIVE,
        powerCostKj = 0f,
        maxPowerBonusKj = 0f,
        installDifficulty = 3,
        pointCost = 3,
        accentHex = 0xFF64748B,
    ),
    CLIMATE_CONTROL(
        itemId = ItemId.CBM_CLIMATE_CONTROL,
        label = "Internal Climate Control",
        summary = "Toggle: stabilizes body temperature against extreme cold/heat (1.0 kJ/s).",
        mode = BionicMode.TOGGLE,
        powerCostKj = 1.0f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFF34D399,
    ),
    PAINKILLER(
        itemId = ItemId.CBM_PAINKILLER,
        label = "Neural Pain Damper",
        summary = "Active (35 kJ): instantly relieves 40 pain.",
        mode = BionicMode.ACTIVE,
        powerCostKj = 35f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFFA78BFA,
    ),
    METABOLIC(
        itemId = ItemId.CBM_METABOLIC,
        label = "Metabolic Interchange",
        summary = "Active (0 kJ): converts stored hunger into +60 kJ bionic energy.",
        mode = BionicMode.ACTIVE,
        powerCostKj = 0f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFFF59E0B,
    ),
    MULTITOOL(
        itemId = ItemId.CBM_MULTITOOL,
        label = "Integrated Multitool",
        summary = "Passive: +10% crafting/repair speed and integrated lockpick bonus.",
        mode = BionicMode.PASSIVE,
        powerCostKj = 0f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFF94A3B8,
    ),
    FLASHLIGHT(
        itemId = ItemId.CBM_FLASHLIGHT,
        label = "Cranial Floodlight",
        summary = "Toggle: hands-free bright headlight (0.8 kJ/s, no batteries needed).",
        mode = BionicMode.TOGGLE,
        powerCostKj = 0.8f,
        maxPowerBonusKj = 0f,
        installDifficulty = 1,
        pointCost = 1,
        accentHex = 0xFFFACC15,
    ),
    ADRENALINE(
        itemId = ItemId.CBM_ADRENALINE,
        label = "Adrenaline Injector",
        summary = "Active (45 kJ): surges stamina +65 and +2 STR/DEX for 12s.",
        mode = BionicMode.ACTIVE,
        powerCostKj = 45f,
        maxPowerBonusKj = 0f,
        installDifficulty = 3,
        pointCost = 3,
        accentHex = 0xFFEF4444,
    ),
    SHOCK_ABSORB(
        itemId = ItemId.CBM_SHOCK_ABSORB,
        label = "Hydraulic Shock Absorbers",
        summary = "Passive: +15% max stamina and -25% knockback/bash recoil.",
        mode = BionicMode.PASSIVE,
        powerCostKj = 0f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFF38BDF8,
    ),
    BLOOD_FILTER(
        itemId = ItemId.CBM_BLOOD_FILTER,
        label = "Renal Blood Filter",
        summary = "Active (40 kJ): purges poison & boosts infection resistance.",
        mode = BionicMode.ACTIVE,
        powerCostKj = 40f,
        maxPowerBonusKj = 0f,
        installDifficulty = 2,
        pointCost = 2,
        accentHex = 0xFF2DD4BF,
    );

    companion object {
        fun fromItemId(itemId: Int): BionicId? = entries.firstOrNull { it.itemId == itemId }
        fun fromName(name: String): BionicId? = entries.firstOrNull { it.name == name }
    }
}

data class BionicInstallPreview(
    val bionic: BionicId,
    val successChance: Float,
    val durationSeconds: Float,
    val nearPoweredAutodoc: Boolean,
    val hasAnesthetic: Boolean,
    val missingAnestheticRisk: Boolean,
) {
    val successPercent: Int get() = (successChance * 100f).roundToInt().coerceIn(5, 99)
}

data class BionicInstallOutcome(
    val bionic: BionicId,
    val succeeded: Boolean,
    val consumedAnesthetic: Boolean,
    val painAdded: Float,
    val limbDamage: Float,
    val message: String,
)

data class BionicModifiers(
    val strBonus: Int = 0,
    val dexBonus: Int = 0,
    val rangedSpreadMult: Float = 1f,
    val cutArmorBonus: Float = 0f,
    val bashArmorBonus: Float = 0f,
    val maxStaminaMult: Float = 1f,
    val climateActive: Boolean = false,
    val headlightActive: Boolean = false,
    val multitoolPassive: Boolean = false,
)

data class BionicTickResult(
    val adrenalineExpired: Boolean = false,
    val drainedOut: List<BionicId> = emptyList(),
)

/** Per-character cybernetic bionic pool, installed CBMs, active toggles, and surgical install engine. */
class CddaBionicState {
    companion object {
        const val BASE_MAX_POWER_KJ = 200f
        const val ADRENALINE_DURATION_SEC = 12f
    }

    var powerKj: Float = 80f
    var adrenalineTimerSec: Float = 0f
    val installed: MutableSet<BionicId> = LinkedHashSet()
    val active: MutableSet<BionicId> = LinkedHashSet()

    fun maxPowerKj(): Float =
        BASE_MAX_POWER_KJ + installed.sumOf { it.maxPowerBonusKj.toDouble() }.toFloat()

    fun charge(amountKj: Float): Float {
        if (amountKj <= 0f) return 0f
        val max = maxPowerKj()
        val before = powerKj
        powerKj = (powerKj + amountKj).coerceIn(0f, max)
        return powerKj - before
    }

    fun consume(amountKj: Float): Boolean {
        if (amountKj <= 0f) return true
        if (powerKj < amountKj) return false
        powerKj = (powerKj - amountKj).coerceAtLeast(0f)
        return true
    }

    fun isInstalled(id: BionicId): Boolean = id in installed

    fun isActive(id: BionicId): Boolean = id in installed && id in active

    fun toggle(id: BionicId): Boolean {
        if (id !in installed || id.mode != BionicMode.TOGGLE) return false
        return if (id in active) {
            active.remove(id)
            true
        } else if (powerKj >= 2f) {
            active.add(id)
            true
        } else {
            false
        }
    }

    fun previewInstall(
        bionic: BionicId,
        hasAnesthetic: Boolean,
        nearPoweredAutodoc: Boolean,
        electronicsLevel: Int,
        healthCareLevel: Int,
    ): BionicInstallPreview {
        val base = 0.56f +
            (electronicsLevel * 0.06f) +
            (healthCareLevel * 0.065f) -
            (bionic.installDifficulty * 0.09f)
        val autodocBonus = if (nearPoweredAutodoc) 0.24f else 0f
        val anesBonus = if (hasAnesthetic) 0.14f else -0.10f
        val chance = (base + autodocBonus + anesBonus).coerceIn(0.18f, 0.98f)
        val duration = if (nearPoweredAutodoc) 3.2f else 5.0f
        return BionicInstallPreview(
            bionic = bionic,
            successChance = chance,
            durationSeconds = duration,
            nearPoweredAutodoc = nearPoweredAutodoc,
            hasAnesthetic = hasAnesthetic,
            missingAnestheticRisk = !hasAnesthetic && !nearPoweredAutodoc,
        )
    }

    fun resolveInstall(
        preview: BionicInstallPreview,
        rng: Random = Random.Default,
    ): BionicInstallOutcome {
        val bionic = preview.bionic
        if (bionic in installed) {
            return BionicInstallOutcome(bionic, succeeded = false, consumedAnesthetic = false, 0f, 0f, "${bionic.label} is already installed.")
        }
        val roll = rng.nextFloat()
        if (roll < preview.successChance) {
            installed.add(bionic)
            val bonusCharge = if (bionic == BionicId.POWER_STORAGE) 120f else 0f
            if (bonusCharge > 0f) charge(bonusCharge)
            val pain = if (preview.hasAnesthetic || preview.nearPoweredAutodoc) 6f else 22f
            return BionicInstallOutcome(
                bionic = bionic,
                succeeded = true,
                consumedAnesthetic = preview.hasAnesthetic,
                painAdded = pain,
                limbDamage = 0f,
                message = "Installed ${bionic.label}.",
            )
        }
        val pain = if (preview.hasAnesthetic) 18f else 38f
        val dmg = if (preview.nearPoweredAutodoc) 8f else 18f
        return BionicInstallOutcome(
            bionic = bionic,
            succeeded = false,
            consumedAnesthetic = preview.hasAnesthetic,
            painAdded = pain,
            limbDamage = dmg,
            message = "Surgery failed installing ${bionic.label} (-${dmg.roundToInt()} torso HP, +${pain.roundToInt()} pain).",
        )
    }

    fun uninstall(id: BionicId): Boolean {
        val removed = installed.remove(id)
        active.remove(id)
        powerKj = powerKj.coerceAtMost(maxPowerKj())
        return removed
    }

    fun computeModifiers(): BionicModifiers {
        val adrenaline = adrenalineTimerSec > 0f
        return BionicModifiers(
            strBonus = if (adrenaline) 2 else 0,
            dexBonus = if (adrenaline) 2 else 0,
            rangedSpreadMult = if (isActive(BionicId.TARGETING)) 0.65f else 1f,
            cutArmorBonus = if (BionicId.SUBDERMAL_ARMOR in installed) 2.5f else 0f,
            bashArmorBonus = if (BionicId.SUBDERMAL_ARMOR in installed) 2.0f else 0f,
            maxStaminaMult = if (BionicId.SHOCK_ABSORB in installed) 1.15f else 1f,
            climateActive = isActive(BionicId.CLIMATE_CONTROL),
            headlightActive = isActive(BionicId.FLASHLIGHT),
            multitoolPassive = BionicId.MULTITOOL in installed,
        )
    }

    fun tick(dt: Float, isMoving: Boolean): BionicTickResult {
        if (dt <= 0f) return BionicTickResult()
        var expired = false
        if (adrenalineTimerSec > 0f) {
            adrenalineTimerSec = (adrenalineTimerSec - dt).coerceAtLeast(0f)
            if (adrenalineTimerSec <= 0f) expired = true
        }
        if (isMoving && BionicId.BATTERY_CHARGER in installed) {
            charge(3.5f * dt)
        }
        val drained = mutableListOf<BionicId>()
        for (id in active.toList()) {
            if (id.mode != BionicMode.TOGGLE) continue
            val cost = id.powerCostKj * dt
            if (!consume(cost)) {
                active.remove(id)
                drained.add(id)
            }
        }
        return BionicTickResult(adrenalineExpired = expired, drainedOut = drained)
    }

    fun drainPerSecond(): Float =
        active.filter { it.mode == BionicMode.TOGGLE }.sumOf { it.powerCostKj.toDouble() }.toFloat()

    fun reset(startingPowerKj: Float = 80f) {
        installed.clear()
        active.clear()
        adrenalineTimerSec = 0f
        powerKj = startingPowerKj.coerceIn(0f, BASE_MAX_POWER_KJ)
    }

    /** Serializes into a compact `;`-safe string for `;BION=` sections. */
    fun serialize(): String {
        val instStr = installed.joinToString(",") { it.name }
        val actStr = active.joinToString(",") { it.name }
        val pwr = (powerKj * 10f).roundToInt()
        val adr = (adrenalineTimerSec * 10f).roundToInt()
        return "$pwr|$adr|$instStr|$actStr"
    }

    fun deserialize(encoded: String?) {
        reset(80f)
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split('|')
        val pwr = (parts.getOrNull(0)?.toIntOrNull() ?: 800) / 10f
        adrenalineTimerSec = ((parts.getOrNull(1)?.toIntOrNull() ?: 0) / 10f).coerceIn(0f, ADRENALINE_DURATION_SEC)
        parts.getOrNull(2)?.split(',')?.forEach { token ->
            BionicId.fromName(token.trim())?.let { installed.add(it) }
        }
        parts.getOrNull(3)?.split(',')?.forEach { token ->
            val id = BionicId.fromName(token.trim())
            if (id != null && id in installed && id.mode == BionicMode.TOGGLE) active.add(id)
        }
        powerKj = pwr.coerceIn(0f, maxPowerKj())
    }
}
