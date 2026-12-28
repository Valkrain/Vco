package com.example.game.core

import kotlin.math.roundToInt

/** Attachment slot category on a firearm. Only one mod per slot may be fitted at once. */
enum class FirearmModSlot(val label: String) {
    MUZZLE("Muzzle"),
    OPTIC("Optic"),
    MAGAZINE("Magazine"),
    UNDERBARREL("Underbarrel"),
    LIGHT("Rail Light"),
    CATCHER("Brass Catcher"),
}

/** Handheld tool required to attach or remove a firearm mod. */
enum class ModToolRequirement(
    val itemId: Int,
    val label: String,
) {
    WRENCH(ItemId.WRENCH, "Wrench"),
    SCREWDRIVER(ItemId.SCREWDRIVER, "Screwdriver"),
}

/** Craftable firearm attachment specifications with bitflags packed in upper bits of `InventorySlot.enchant`. */
enum class FirearmModId(
    val itemId: Int,
    val bitMask: Int,
    val label: String,
    val shortLabel: String,
    val slot: FirearmModSlot,
    val requiredTool: ModToolRequirement,
    val summary: String,
    val compatibleFirearms: Set<Int>,
    val noiseMult: Float = 1f,
    val spreadMult: Float = 1f,
    val critBonus: Float = 0f,
    val magCapMult: Float = 1f,
    val jamMult: Float = 1f,
    val cooldownMult: Float = 1f,
    val providesLight: Boolean = false,
    val catchesBrass: Boolean = false,
) {
    SUPPRESSOR(
        itemId = ItemId.MOD_SUPPRESSOR,
        bitMask = 0x0200,
        label = "Suppressor",
        shortLabel = "SUP",
        slot = FirearmModSlot.MUZZLE,
        requiredTool = ModToolRequirement.WRENCH,
        summary = "-65% noise · -10% recoil",
        compatibleFirearms = setOf(ItemId.PISTOL, ItemId.SMG, ItemId.RIFLE),
        noiseMult = 0.35f,
        cooldownMult = 0.90f,
    ),
    COMPENSATOR(
        itemId = ItemId.MOD_COMPENSATOR,
        bitMask = 0x0400,
        label = "Compensator",
        shortLabel = "CMP",
        slot = FirearmModSlot.MUZZLE,
        requiredTool = ModToolRequirement.WRENCH,
        summary = "-35% recoil · -15% spread",
        compatibleFirearms = setOf(ItemId.PISTOL, ItemId.SMG, ItemId.SHOTGUN, ItemId.RIFLE),
        spreadMult = 0.85f,
        cooldownMult = 0.72f,
    ),
    REFLEX_SIGHT(
        itemId = ItemId.MOD_REFLEX_SIGHT,
        bitMask = 0x0800,
        label = "Reflex Sight",
        shortLabel = "OPT",
        slot = FirearmModSlot.OPTIC,
        requiredTool = ModToolRequirement.SCREWDRIVER,
        summary = "-35% spread · +10% crit",
        compatibleFirearms = setOf(ItemId.PISTOL, ItemId.SMG, ItemId.SHOTGUN, ItemId.RIFLE),
        spreadMult = 0.65f,
        critBonus = 0.10f,
    ),
    EXTENDED_MAG(
        itemId = ItemId.MOD_EXTENDED_MAG,
        bitMask = 0x1000,
        label = "Extended Mag",
        shortLabel = "MAG+",
        slot = FirearmModSlot.MAGAZINE,
        requiredTool = ModToolRequirement.WRENCH,
        summary = "+50% mag capacity",
        compatibleFirearms = setOf(ItemId.PISTOL, ItemId.SMG, ItemId.SHOTGUN, ItemId.RIFLE),
        magCapMult = 1.5f,
    ),
    FOREGRIP(
        itemId = ItemId.MOD_FOREGRIP,
        bitMask = 0x2000,
        label = "Foregrip",
        shortLabel = "GRP",
        slot = FirearmModSlot.UNDERBARREL,
        requiredTool = ModToolRequirement.SCREWDRIVER,
        summary = "-25% recoil · -20% jam risk",
        compatibleFirearms = setOf(ItemId.SMG, ItemId.SHOTGUN, ItemId.RIFLE, ItemId.GRENADE_LAUNCHER),
        jamMult = 0.80f,
        cooldownMult = 0.78f,
    ),
    WEAPON_LIGHT(
        itemId = ItemId.MOD_WEAPON_LIGHT,
        bitMask = 0x4000,
        label = "Tactical Light",
        shortLabel = "LIT",
        slot = FirearmModSlot.LIGHT,
        requiredTool = ModToolRequirement.SCREWDRIVER,
        summary = "Integrated light (bright)",
        compatibleFirearms = setOf(ItemId.PISTOL, ItemId.SMG, ItemId.SHOTGUN, ItemId.RIFLE),
        providesLight = true,
    ),
    BRASS_CATCHER(
        itemId = ItemId.MOD_BRASS_CATCHER,
        bitMask = 0x8000,
        label = "Brass Catcher",
        shortLabel = "BRS",
        slot = FirearmModSlot.CATCHER,
        requiredTool = ModToolRequirement.SCREWDRIVER,
        summary = "Catches spent brass into pack",
        compatibleFirearms = setOf(ItemId.PISTOL, ItemId.SMG, ItemId.RIFLE),
        catchesBrass = true,
    );

    companion object {
        const val ALL_MODS_MASK = 0xFE00

        fun fromItemId(itemId: Int): FirearmModId? = entries.firstOrNull { it.itemId == itemId }

        fun compatibleWith(firearmItemId: Int): List<FirearmModId> =
            entries.filter { firearmItemId in it.compatibleFirearms }
    }
}

data class FirearmEffectiveStats(
    val noiseMult: Float = 1f,
    val spreadMult: Float = 1f,
    val critBonus: Float = 0f,
    val magCapMult: Float = 1f,
    val jamMult: Float = 1f,
    val cooldownMult: Float = 1f,
    val providesLight: Boolean = false,
    val catchesBrass: Boolean = false,
) {
    fun effectiveMagCapacity(baseCapacity: Int): Int =
        (baseCapacity * magCapMult).roundToInt().coerceAtLeast(baseCapacity)
}

object CddaFirearmMods {
    fun modBitsOf(slot: InventorySlot): Int =
        if (!CddaFirearmSystem.isFirearm(slot.itemId)) 0 else (slot.enchant and FirearmModId.ALL_MODS_MASK)

    fun hasMod(slot: InventorySlot, mod: FirearmModId): Boolean =
        CddaFirearmSystem.isFirearm(slot.itemId) && (slot.enchant and mod.bitMask) != 0

    fun installedMods(slot: InventorySlot): List<FirearmModId> =
        if (!CddaFirearmSystem.isFirearm(slot.itemId)) emptyList()
        else FirearmModId.entries.filter { (slot.enchant and it.bitMask) != 0 }

    fun installedCount(slot: InventorySlot): Int = installedMods(slot).size

    fun modInSlot(slot: InventorySlot, modSlot: FirearmModSlot): FirearmModId? =
        installedMods(slot).firstOrNull { it.slot == modSlot }

    fun providesLight(slot: InventorySlot): Boolean = hasMod(slot, FirearmModId.WEAPON_LIGHT)

    /** Returns updated firearm slot with [mod] installed and any previous mod in the same slot displaced. */
    fun attach(slot: InventorySlot, mod: FirearmModId): Pair<InventorySlot, FirearmModId?> {
        if (!CddaFirearmSystem.isFirearm(slot.itemId) || slot.itemId !in mod.compatibleFirearms) {
            return slot to null
        }
        val displaced = modInSlot(slot, mod.slot)?.takeIf { it != mod }
        val cleared = if (displaced != null) (slot.enchant and displaced.bitMask.inv()) else slot.enchant
        return slot.copy(enchant = cleared or mod.bitMask) to displaced
    }

    /** Returns updated firearm slot with [mod] removed. */
    fun detach(slot: InventorySlot, mod: FirearmModId): InventorySlot {
        if (!CddaFirearmSystem.isFirearm(slot.itemId)) return slot
        return slot.copy(enchant = slot.enchant and mod.bitMask.inv())
    }

    fun effectiveStats(slot: InventorySlot): FirearmEffectiveStats {
        val mods = installedMods(slot)
        if (mods.isEmpty()) return FirearmEffectiveStats()
        var noise = 1f
        var spread = 1f
        var crit = 0f
        var mag = 1f
        var jam = 1f
        var cd = 1f
        var light = false
        var catchesBrass = false
        for (m in mods) {
            noise *= m.noiseMult
            spread *= m.spreadMult
            crit += m.critBonus
            mag *= m.magCapMult
            jam *= m.jamMult
            cd *= m.cooldownMult
            if (m.providesLight) light = true
            if (m.catchesBrass) catchesBrass = true
        }
        return FirearmEffectiveStats(
            noiseMult = noise.coerceIn(0.25f, 1.5f),
            spreadMult = spread.coerceIn(0.35f, 1.5f),
            critBonus = crit.coerceIn(0f, 0.35f),
            magCapMult = mag.coerceIn(1f, 2.0f),
            jamMult = jam.coerceIn(0.5f, 1.5f),
            cooldownMult = cd.coerceIn(0.5f, 1.2f),
            providesLight = light,
            catchesBrass = catchesBrass,
        )
    }

    fun hasRequiredTool(slots: Array<InventorySlot>, req: ModToolRequirement): Boolean =
        findToolSlot(slots, req) >= 0

    fun findToolSlot(slots: Array<InventorySlot>, req: ModToolRequirement): Int {
        for (i in 0 until minOf(36, slots.size)) {
            val s = slots[i]
            if (s.itemId == req.itemId && s.count > 0) return i
        }
        return -1
    }

    fun baseMagCapacity(firearmItemId: Int): Int = when (firearmItemId) {
        ItemId.PISTOL -> 15
        ItemId.SMG -> 24
        ItemId.SHOTGUN -> 6
        ItemId.RIFLE -> 10
        ItemId.GRENADE_LAUNCHER -> 4
        else -> 0
    }

    fun effectiveMagCapacity(slot: InventorySlot): Int =
        effectiveStats(slot).effectiveMagCapacity(baseMagCapacity(slot.itemId))
}
