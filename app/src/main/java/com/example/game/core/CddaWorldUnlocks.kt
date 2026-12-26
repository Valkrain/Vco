package com.example.game.core

enum class WorldUnlockCategory(val label: String) {
    BIONIC("CBM"),
    SERUM_LINE("Serum"),
    TECH_BLUEPRINT("Tech"),
}

enum class WorldTechBlueprint(
    val label: String,
    val summary: String,
    val pointCost: Int,
    val accentHex: Long,
    val grantItems: List<Pair<Int, Int>>,
) {
    SOLAR_STARTER(
        label = "Solar Rig Kit",
        summary = "Start with 1 Solar Panel Array and 1 Battery Bank.",
        pointCost = 2,
        accentHex = 0xFF0EA5E9,
        grantItems = listOf(ItemId.ITEM_SOLAR_PANEL to 1, ItemId.ITEM_BATTERY_BANK to 1),
    ),
    TRAP_CACHE(
        label = "Perimeter Defense Kit",
        summary = "Start with 2 Bear Traps, 2 Nailboards, and 1 Tripwire Alarm.",
        pointCost = 2,
        accentHex = 0xFFF59E0B,
        grantItems = listOf(ItemId.ITEM_BEAR_TRAP to 2, ItemId.ITEM_NAILBOARD_TRAP to 2, ItemId.ITEM_TRIPWIRE_ALARM to 1),
    ),
    MINIFRIDGE_KIT(
        label = "Cold Storage Pack",
        summary = "Start with 1 Powered Minifridge and 1 Powered Worklight.",
        pointCost = 2,
        accentHex = 0xFF38BDF8,
        grantItems = listOf(ItemId.ITEM_POWERED_MINIFRIDGE to 1, ItemId.ITEM_POWERED_WORKLIGHT to 1),
    ),
    AUTODOC_SCHEMATIC(
        label = "Autodoc Field Rig",
        summary = "Start with 1 Autodoc Rig and 1 Anesthetic Kit.",
        pointCost = 3,
        accentHex = 0xFF34D399,
        grantItems = listOf(ItemId.ITEM_AUTODOC_RIG to 1, ItemId.ANESTHETIC_KIT to 1),
    );

    companion object {
        fun fromName(name: String): WorldTechBlueprint? = entries.firstOrNull { it.name == name }
    }
}

/** Represents one selectable world-unlocked perk available to future characters in the same world. */
data class WorldUnlockOption(
    val key: String, // "B:POWER_STORAGE", "S:ALPHA", "T:SOLAR_STARTER"
    val category: WorldUnlockCategory,
    val label: String,
    val summary: String,
    val pointCost: Int,
    val accentHex: Long,
)

/**
 * Persistent world-level discovery ledger shared across all characters in a single CDDA world slot.
 * Deleting or losing a character never erases world discoveries.
 */
class CddaWorldUnlockLedger {
    val unlockedBionics: MutableSet<BionicId> = LinkedHashSet()
    val unlockedSerumLines: MutableSet<MutationLine> = LinkedHashSet()
    val unlockedBlueprints: MutableSet<WorldTechBlueprint> = LinkedHashSet()

    fun isEmpty(): Boolean =
        unlockedBionics.isEmpty() && unlockedSerumLines.isEmpty() && unlockedBlueprints.isEmpty()

    fun totalCount(): Int =
        unlockedBionics.size + unlockedSerumLines.size + unlockedBlueprints.size

    fun unlockBionic(id: BionicId): Boolean = unlockedBionics.add(id)

    fun unlockSerumLine(line: MutationLine): Boolean = unlockedSerumLines.add(line)

    fun unlockBlueprint(bp: WorldTechBlueprint): Boolean = unlockedBlueprints.add(bp)

    fun availableOptions(): List<WorldUnlockOption> {
        val out = mutableListOf<WorldUnlockOption>()
        for (b in unlockedBionics) {
            out += WorldUnlockOption(
                key = "B:${b.name}",
                category = WorldUnlockCategory.BIONIC,
                label = b.label,
                summary = "Starts with ${b.label} canister + 1 Anesthetic.",
                pointCost = b.pointCost,
                accentHex = b.accentHex,
            )
        }
        for (s in unlockedSerumLines) {
            out += WorldUnlockOption(
                key = "S:${s.name}",
                category = WorldUnlockCategory.SERUM_LINE,
                label = "${s.label} Serum",
                summary = "Starts with 1 ${s.label} Serum vial.",
                pointCost = 2,
                accentHex = s.accentHex,
            )
        }
        for (bp in unlockedBlueprints) {
            out += WorldUnlockOption(
                key = "T:${bp.name}",
                category = WorldUnlockCategory.TECH_BLUEPRINT,
                label = bp.label,
                summary = bp.summary,
                pointCost = bp.pointCost,
                accentHex = bp.accentHex,
            )
        }
        return out
    }

    fun copy(): CddaWorldUnlockLedger = CddaWorldUnlockLedger().also {
        it.unlockedBionics.addAll(unlockedBionics)
        it.unlockedSerumLines.addAll(unlockedSerumLines)
        it.unlockedBlueprints.addAll(unlockedBlueprints)
    }

    fun clear() {
        unlockedBionics.clear()
        unlockedSerumLines.clear()
        unlockedBlueprints.clear()
    }

    /** Serializes into a compact `;`-safe string for `;WUNL=` sections. */
    fun serialize(): String {
        val b = unlockedBionics.joinToString(",") { it.name }
        val s = unlockedSerumLines.joinToString(",") { it.name }
        val t = unlockedBlueprints.joinToString(",") { it.name }
        return "$b|$s|$t"
    }

    fun deserialize(encoded: String?) {
        clear()
        if (encoded.isNullOrBlank()) return
        val parts = encoded.split('|')
        parts.getOrNull(0)?.split(',')?.forEach { token ->
            BionicId.fromName(token.trim())?.let { unlockedBionics.add(it) }
        }
        parts.getOrNull(1)?.split(',')?.forEach { token ->
            MutationLine.fromName(token.trim())?.let { unlockedSerumLines.add(it) }
        }
        parts.getOrNull(2)?.split(',')?.forEach { token ->
            WorldTechBlueprint.fromName(token.trim())?.let { unlockedBlueprints.add(it) }
        }
    }

    companion object {
        fun pointCostForKey(key: String): Int {
            val parts = key.split(':')
            if (parts.size != 2) return 0
            return when (parts[0]) {
                "B" -> BionicId.fromName(parts[1])?.pointCost ?: 0
                "S" -> if (MutationLine.fromName(parts[1]) != null) 2 else 0
                "T" -> WorldTechBlueprint.fromName(parts[1])?.pointCost ?: 0
                else -> 0
            }
        }

        fun grantedItemsForKey(key: String): List<Pair<Int, Int>> {
            val parts = key.split(':')
            if (parts.size != 2) return emptyList()
            return when (parts[0]) {
                "B" -> BionicId.fromName(parts[1])?.let { listOf(it.itemId to 1, ItemId.ANESTHETIC_KIT to 1) } ?: emptyList()
                "S" -> MutationLine.fromName(parts[1])?.let { listOf(it.serumItemId to 1) } ?: emptyList()
                "T" -> WorldTechBlueprint.fromName(parts[1])?.grantItems ?: emptyList()
                else -> emptyList()
            }
        }

        fun fromSerialized(encoded: String?): CddaWorldUnlockLedger =
            CddaWorldUnlockLedger().also { it.deserialize(encoded) }
    }
}
