package com.example.game.core

import kotlin.random.Random

/**
 * Detachable pre-loaded magazine specs, firearm fouling accumulation, jam probability,
 * jam clearing, and Gun Cleaning Kit maintenance for CDDA firearms.
 *
 * State packing (zero Room DB schema changes):
 * - Spare magazines (`MAG_9MM`, `MAG_SMG`, `MAG_RIFLE`) store loaded round count in `InventorySlot.durability`.
 * - Firearms store loaded round count in `InventorySlot.durability` AND pack fouling (0..100)
 *   plus jammed state (bit 8 = 0x100) inside `InventorySlot.enchant` (unused on CDDA guns).
 */
data class DetachableMagSpec(
    val firearmItemId: Int,
    val magItemId: Int,
    val ammoItemId: Int,
    val maxRounds: Int,
    val swapSeconds: Float,
)

data class ShotFoulingResult(
    val updatedSlot: InventorySlot,
    val newlyJammed: Boolean,
    val fouling: Int,
)

enum class FirearmFireMode(
    val code: Int,
    val label: String,
    val shortLabel: String,
    val roundsPerTrigger: Int,
    val spreadMult: Float,
    val noiseMult: Float,
    val cooldownMult: Float,
) {
    SEMI(0, "Semi-Auto", "SEMI", 1, 1.00f, 1.00f, 1.00f),
    BURST(1, "3-Rnd Burst", "BURST", 3, 1.28f, 1.18f, 1.32f),
    AUTO(2, "Full Auto", "AUTO", 2, 1.48f, 1.24f, 0.72f);

    companion object {
        fun fromCode(code: Int): FirearmFireMode = entries.firstOrNull { it.code == code } ?: SEMI
    }
}

enum class AmmoVariant(
    val code: Int,
    val label: String,
    val shortLabel: String,
    val armorPierce: Float,
    val unarmoredDamageMult: Float,
    val armoredDamageMult: Float,
    val accentHex: Long,
) {
    STANDARD(0, "Standard", "STD", armorPierce = 0.0f, unarmoredDamageMult = 1.00f, armoredDamageMult = 1.00f, accentHex = 0xFFC89E44),
    AP(1, "Armor-Piercing", "AP", armorPierce = 0.70f, unarmoredDamageMult = 0.90f, armoredDamageMult = 1.18f, accentHex = 0xFF38BDF8),
    HOLLOW_POINT(2, "Hollow-Point", "HP", armorPierce = -0.25f, unarmoredDamageMult = 1.35f, armoredDamageMult = 0.65f, accentHex = 0xFFFB7185);

    companion object {
        fun fromCode(code: Int): AmmoVariant = entries.firstOrNull { it.code == code } ?: STANDARD
    }
}

object CddaFirearmSystem {
    const val FOULING_MASK = 0x7F
    const val JAMMED_BIT = 0x100
    const val FIRE_MODE_SHIFT = 16
    const val FIRE_MODE_MASK = 0x30000
    const val AMMO_VARIANT_SHIFT = 18
    const val AMMO_VARIANT_MASK = 0xC0000
    const val BALLISTICS_META_MASK = FIRE_MODE_MASK or AMMO_VARIANT_MASK
    const val MAX_FOULING = 100
    const val FOULING_WARN_THRESHOLD = 40
    const val JAM_RISK_THRESHOLD = 30

    val DETACHABLE_MAG_SPECS: List<DetachableMagSpec> = listOf(
        DetachableMagSpec(
            firearmItemId = ItemId.PISTOL,
            magItemId = ItemId.MAG_9MM,
            ammoItemId = ItemId.AMMO_9MM,
            maxRounds = 15,
            swapSeconds = 1.15f,
        ),
        DetachableMagSpec(
            firearmItemId = ItemId.SMG,
            magItemId = ItemId.MAG_SMG,
            ammoItemId = ItemId.AMMO_9MM,
            maxRounds = 24,
            swapSeconds = 1.35f,
        ),
        DetachableMagSpec(
            firearmItemId = ItemId.RIFLE,
            magItemId = ItemId.MAG_RIFLE,
            ammoItemId = ItemId.RIFLE_ROUNDS,
            maxRounds = 10,
            swapSeconds = 1.45f,
        ),
    )

    private val byFirearm: Map<Int, DetachableMagSpec> = DETACHABLE_MAG_SPECS.associateBy { it.firearmItemId }
    private val byMag: Map<Int, DetachableMagSpec> = DETACHABLE_MAG_SPECS.associateBy { it.magItemId }

    fun isFirearm(itemId: Int): Boolean =
        itemId == ItemId.PISTOL ||
            itemId == ItemId.SMG ||
            itemId == ItemId.SHOTGUN ||
            itemId == ItemId.RIFLE ||
            itemId == ItemId.GRENADE_LAUNCHER

    fun isSpareMagazine(itemId: Int): Boolean = byMag.containsKey(itemId)

    fun magSpecForFirearm(itemId: Int): DetachableMagSpec? = byFirearm[itemId]

    fun magSpecForMagazine(itemId: Int): DetachableMagSpec? = byMag[itemId]

    fun foulingOf(slot: InventorySlot): Int =
        if (!isFirearm(slot.itemId)) 0 else (slot.enchant and FOULING_MASK).coerceIn(0, MAX_FOULING)

    fun isJammed(slot: InventorySlot): Boolean =
        isFirearm(slot.itemId) && (slot.enchant and JAMMED_BIT) != 0

    fun packState(fouling: Int, jammed: Boolean, existingEnchant: Int = 0): Int {
        val clamped = fouling.coerceIn(0, MAX_FOULING)
        val preservedMods = existingEnchant and FirearmModId.ALL_MODS_MASK
        val preservedBallistics = existingEnchant and BALLISTICS_META_MASK
        val base = if (jammed) clamped or JAMMED_BIT else clamped
        return base or preservedMods or preservedBallistics
    }

    fun supportedFireModes(itemId: Int): List<FirearmFireMode> = when (itemId) {
        ItemId.SMG -> listOf(FirearmFireMode.SEMI, FirearmFireMode.BURST, FirearmFireMode.AUTO)
        ItemId.RIFLE -> listOf(FirearmFireMode.SEMI, FirearmFireMode.BURST)
        else -> listOf(FirearmFireMode.SEMI)
    }

    fun fireModeOf(slot: InventorySlot): FirearmFireMode {
        if (!isFirearm(slot.itemId)) return FirearmFireMode.SEMI
        val decoded = FirearmFireMode.fromCode((slot.enchant and FIRE_MODE_MASK) ushr FIRE_MODE_SHIFT)
        val supported = supportedFireModes(slot.itemId)
        return if (decoded in supported) decoded else supported.first()
    }

    fun withFireMode(slot: InventorySlot, mode: FirearmFireMode): InventorySlot {
        if (!isFirearm(slot.itemId)) return slot
        val supported = supportedFireModes(slot.itemId)
        val target = if (mode in supported) mode else supported.first()
        val cleared = slot.enchant and FIRE_MODE_MASK.inv()
        return slot.copy(enchant = cleared or ((target.code shl FIRE_MODE_SHIFT) and FIRE_MODE_MASK))
    }

    fun cycleFireMode(slot: InventorySlot): InventorySlot {
        val supported = supportedFireModes(slot.itemId)
        if (supported.size <= 1) return slot
        val cur = fireModeOf(slot)
        val nextIdx = (supported.indexOf(cur) + 1) % supported.size
        return withFireMode(slot, supported[nextIdx])
    }

    fun supportedAmmoVariants(itemId: Int): List<AmmoVariant> = when (itemId) {
        ItemId.PISTOL, ItemId.SMG, ItemId.RIFLE -> listOf(AmmoVariant.STANDARD, AmmoVariant.AP, AmmoVariant.HOLLOW_POINT)
        ItemId.SHOTGUN -> listOf(AmmoVariant.STANDARD, AmmoVariant.AP)
        else -> listOf(AmmoVariant.STANDARD)
    }

    fun ammoVariantOf(slot: InventorySlot): AmmoVariant {
        if (!isFirearm(slot.itemId)) return AmmoVariant.STANDARD
        val decoded = AmmoVariant.fromCode((slot.enchant and AMMO_VARIANT_MASK) ushr AMMO_VARIANT_SHIFT)
        val supported = supportedAmmoVariants(slot.itemId)
        return if (decoded in supported) decoded else AmmoVariant.STANDARD
    }

    fun withAmmoVariant(slot: InventorySlot, variant: AmmoVariant): InventorySlot {
        if (!isFirearm(slot.itemId)) return slot
        val supported = supportedAmmoVariants(slot.itemId)
        val target = if (variant in supported) variant else AmmoVariant.STANDARD
        val cleared = slot.enchant and AMMO_VARIANT_MASK.inv()
        return slot.copy(enchant = cleared or ((target.code shl AMMO_VARIANT_SHIFT) and AMMO_VARIANT_MASK))
    }

    fun cycleAmmoVariant(slot: InventorySlot): InventorySlot {
        val supported = supportedAmmoVariants(slot.itemId)
        if (supported.size <= 1) return slot
        val cur = ammoVariantOf(slot)
        val nextIdx = (supported.indexOf(cur) + 1) % supported.size
        return withAmmoVariant(slot, supported[nextIdx])
    }

    fun ammoItemFor(firearmItemId: Int, variant: AmmoVariant): Int = when (firearmItemId) {
        ItemId.PISTOL, ItemId.SMG -> when (variant) {
            AmmoVariant.AP -> ItemId.AMMO_9MM_AP
            AmmoVariant.HOLLOW_POINT -> ItemId.AMMO_9MM_HP
            AmmoVariant.STANDARD -> ItemId.AMMO_9MM
        }
        ItemId.SHOTGUN -> when (variant) {
            AmmoVariant.AP -> ItemId.SHOTGUN_SLUGS_AP
            else -> ItemId.SHOTGUN_SHELLS
        }
        ItemId.GRENADE_LAUNCHER -> ItemId.GRENADE_40MM
        else -> when (variant) {
            AmmoVariant.AP -> ItemId.RIFLE_ROUNDS_AP
            AmmoVariant.HOLLOW_POINT -> ItemId.RIFLE_ROUNDS_HP
            AmmoVariant.STANDARD -> ItemId.RIFLE_ROUNDS
        }
    }

    /** Applies AP/HP ballistic modifier against a target's armor rating (`0f..0.75f`). */
    fun applyBallisticDamage(baseDamage: Float, variant: AmmoVariant, targetArmor: Float): Float {
        val armor = targetArmor.coerceIn(0f, 0.75f)
        val effectiveArmor = when (variant) {
            AmmoVariant.AP -> armor * (1f - variant.armorPierce)
            AmmoVariant.HOLLOW_POINT -> (armor * 1.25f).coerceAtMost(0.82f)
            AmmoVariant.STANDARD -> armor
        }
        val mult = if (armor >= 0.25f) variant.armoredDamageMult else variant.unarmoredDamageMult
        return (baseDamage * mult * (1f - effectiveArmor)).coerceAtLeast(1f)
    }

    fun foulingPerShot(itemId: Int): Int = when (itemId) {
        ItemId.PISTOL -> 4
        ItemId.SMG -> 3
        ItemId.RIFLE -> 5
        ItemId.SHOTGUN -> 6
        ItemId.GRENADE_LAUNCHER -> 8
        else -> 0
    }

    /** Probability of a jam after firing at [fouling] level (0% below 30 fouling). */
    fun jamProbability(fouling: Int, skillLevel: Int): Float {
        if (fouling < JAM_RISK_THRESHOLD) return 0f
        val excess = (fouling - JAM_RISK_THRESHOLD) / (MAX_FOULING - JAM_RISK_THRESHOLD).toFloat()
        val baseChance = 0.03f + excess * excess * 0.27f
        val skillMitigation = (1f - skillLevel.coerceIn(0, 10) * 0.035f).coerceAtLeast(0.65f)
        return (baseChance * skillMitigation).coerceIn(0f, 0.35f)
    }

    fun applyShotFoulingAndJamRoll(
        slot: InventorySlot,
        skillLevel: Int,
        rng: Random,
        forceJamRoll: Float? = null,
    ): ShotFoulingResult {
        if (!isFirearm(slot.itemId)) return ShotFoulingResult(slot, false, 0)
        val nextFouling = (foulingOf(slot) + foulingPerShot(slot.itemId)).coerceAtMost(MAX_FOULING)
        val jamModMult = CddaFirearmMods.effectiveStats(slot).jamMult
        val prob = (jamProbability(nextFouling, skillLevel) * jamModMult).coerceIn(0f, 0.35f)
        val roll = forceJamRoll ?: rng.nextFloat()
        val jammed = prob > 0f && roll < prob
        return ShotFoulingResult(
            updatedSlot = slot.copy(enchant = packState(nextFouling, jammed, slot.enchant)),
            newlyJammed = jammed,
            fouling = nextFouling,
        )
    }

    fun clearJam(slot: InventorySlot): InventorySlot {
        if (!isFirearm(slot.itemId)) return slot
        val nextFouling = (foulingOf(slot) - 5).coerceAtLeast(0)
        return slot.copy(enchant = packState(nextFouling, jammed = false, slot.enchant))
    }

    fun cleanFirearm(slot: InventorySlot): InventorySlot {
        if (!isFirearm(slot.itemId)) return slot
        return slot.copy(enchant = packState(0, jammed = false, slot.enchant))
    }

    fun clearJamDuration(skillLevel: Int, cddaSpeed: Int): Float {
        val base = (1.65f - skillLevel.coerceIn(0, 10) * 0.08f).coerceAtLeast(0.75f)
        return CddaMovementAndTime.scaleDurationForSpeed(base, cddaSpeed).coerceAtLeast(0.55f)
    }

    fun cleanFirearmDuration(skillLevel: Int, cddaSpeed: Int): Float {
        val base = (2.8f - skillLevel.coerceIn(0, 10) * 0.12f).coerceAtLeast(1.2f)
        return CddaMovementAndTime.scaleDurationForSpeed(base, cddaSpeed).coerceAtLeast(0.9f)
    }

    /** Returns the slot index of the fullest pre-loaded spare magazine matching [firearmItemId], or -1 if none. */
    fun findBestLoadedSpareMagSlot(slots: Array<InventorySlot>, firearmItemId: Int): Int {
        val spec = magSpecForFirearm(firearmItemId) ?: return -1
        var bestIdx = -1
        var bestRounds = 0
        for (i in 0 until minOf(36, slots.size)) {
            val s = slots[i]
            if (s.itemId == spec.magItemId && s.durability > bestRounds) {
                bestRounds = s.durability
                bestIdx = i
            }
        }
        return bestIdx
    }

    /** Returns the slot index of any firearm in inventory needing cleaning or jam clearing (held preferred). */
    fun findBestFirearmToClean(slots: Array<InventorySlot>, selectedHotbarIndex: Int): Int {
        if (selectedHotbarIndex in slots.indices) {
            val held = slots[selectedHotbarIndex]
            if (isFirearm(held.itemId) && (foulingOf(held) > 0 || isJammed(held))) {
                return selectedHotbarIndex
            }
        }
        var bestIdx = -1
        var bestScore = 0
        for (i in 0 until minOf(36, slots.size)) {
            val s = slots[i]
            if (!isFirearm(s.itemId)) continue
            val score = foulingOf(s) + if (isJammed(s)) 120 else 0
            if (score > bestScore) {
                bestScore = score
                bestIdx = i
            }
        }
        return bestIdx
    }

    // ---- Cover penetration, ricochet, and burst/auto recoil climb ----

    enum class CoverBallisticOutcome { STOP, PENETRATE_THIN, RICOCHET }

    /**
     * Classifies how a firearm bullet/pellet interacts with a solid voxel [blockId].
     * Fragile/thin materials allow AP/standard pass-through; hard stone/metal deflects oblique shots.
     */
    fun classifyCoverImpact(
        blockId: Byte,
        ammoVariant: AmmoVariant,
        remainingPenetrations: Int,
        ricochetsLeft: Int,
        obliqueFactor: Float,
    ): CoverBallisticOutcome {
        val isFragile = blockId == BlockId.CRACKED_GLASS ||
            blockId == BlockId.WINDOW_CURTAIN_CLOSED ||
            BlockRegistry.isLeavesBlock(blockId) ||
            blockId == BlockId.SHORT_GRASS ||
            blockId == BlockId.WILD_GRASS_TUFT ||
            blockId == BlockId.SWAMP_REEDS
        if (isFragile && remainingPenetrations > 0) return CoverBallisticOutcome.PENETRATE_THIN

        val isThinWood = blockId == BlockId.OAK_PLANKS ||
            blockId == BlockId.BARN_PLANK ||
            blockId == BlockId.PLYWOOD_BARRICADE ||
            blockId == BlockId.WOOD_DOOR ||
            blockId == BlockId.SUPPLY_CRATE ||
            blockId == BlockId.STORAGE_CRATE
        if (isThinWood && remainingPenetrations > 0 && ammoVariant != AmmoVariant.HOLLOW_POINT) {
            return CoverBallisticOutcome.PENETRATE_THIN
        }

        val isHardSurface = blockId == BlockId.STONE ||
            blockId == BlockId.COBBLESTONE ||
            blockId == BlockId.CONCRETE_BRICK ||
            blockId == BlockId.BRICK_BLOCK ||
            blockId == BlockId.URBAN_BRICK ||
            blockId == BlockId.CORRUGATED_STEEL ||
            blockId == BlockId.REINFORCED_FRAME ||
            blockId == BlockId.BUNKER_DOOR ||
            blockId == BlockId.METAL_LOCKER ||
            blockId == BlockId.BUILT_LOCKER ||
            blockId == BlockId.SECURITY_SAFE
        if (isHardSurface && ricochetsLeft > 0 && obliqueFactor >= 0.48f) {
            return CoverBallisticOutcome.RICOCHET
        }
        return CoverBallisticOutcome.STOP
    }

    /** Starting penetration budget based on firearm & ammo type (AP pierces light cover). */
    fun initialPenetrationBudget(itemId: Int, variant: AmmoVariant): Int = when {
        variant == AmmoVariant.AP && itemId == ItemId.RIFLE -> 2
        variant == AmmoVariant.AP -> 1
        itemId == ItemId.RIFLE || itemId == ItemId.PISTOL || itemId == ItemId.SMG -> 1
        else -> 0
    }

    /** Damage retention after passing through a thin cover voxel. */
    fun penetrationDamageRetention(blockId: Byte, variant: AmmoVariant): Float {
        val base = when {
            blockId == BlockId.CRACKED_GLASS || blockId == BlockId.WINDOW_CURTAIN_CLOSED -> 0.88f
            BlockRegistry.isLeavesBlock(blockId) -> 0.90f
            else -> 0.62f
        }
        return if (variant == AmmoVariant.AP) (base + 0.10f).coerceAtMost(0.95f) else base
    }

    /** Pitch climb kick (degrees) added per fired shot in burst/auto chains. */
    fun recoilClimbKickDeg(itemId: Int, fireMode: FirearmFireMode, recoilControlProgress: Float, modCooldownMult: Float): Float {
        val base = when (itemId) {
            ItemId.RIFLE -> 1.85f
            ItemId.SHOTGUN -> 3.1f
            ItemId.SMG -> 1.05f
            ItemId.PISTOL -> 1.25f
            else -> 0.9f
        }
        val modeMult = when (fireMode) {
            FirearmFireMode.AUTO -> 1.22f
            FirearmFireMode.BURST -> 1.08f
            FirearmFireMode.SEMI -> 0.72f
        }
        val skillMitigation = (1f - recoilControlProgress.coerceIn(0f, 1f) * 0.42f)
        return (base * modeMult * skillMitigation * modCooldownMult.coerceIn(0.5f, 1.3f)).coerceIn(0.25f, 4.5f)
    }

    /** Decays accumulated recoil climb smoothly back toward 0 when not firing. */
    fun decayRecoilClimbDeg(currentDeg: Float, dt: Float): Float {
        if (currentDeg <= 0f || dt <= 0f) return 0f
        return (currentDeg - dt * 6.5f).coerceAtLeast(0f)
    }
}
