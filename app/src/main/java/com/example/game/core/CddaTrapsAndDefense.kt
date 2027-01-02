package com.example.game.core

import kotlin.math.roundToInt

enum class CddaTrapKind(
    val blockId: Byte,
    val itemId: Int,
    val label: String,
    val damage: Float,
    val bleedLevel: Int,
    val slowSeconds: Float,
    val noiseRadius: Float,
    val defaultUses: Int,
    val disarmDifficulty: Int,
    val ammoItemId: Int = 0, // >0 means reloadable with real ammo
    val maxAmmo: Int = 0,
    val isFluidTrap: Boolean = false,
    val usesPowerShock: Boolean = false,
    val isExplosive: Boolean = false,
) {
    SNARE(BlockId.SNARE_TRAP, ItemId.CDDA_SNARE_TRAP, "Snare Trap", damage = 6f, bleedLevel = 0, slowSeconds = 3.5f, noiseRadius = 4f, defaultUses = 1, disarmDifficulty = 1),
    SPIKE(BlockId.SPIKE_TRAP, BlockId.SPIKE_TRAP.toInt() and 0xFF, "Spike Trap", damage = 14f, bleedLevel = 2, slowSeconds = 2.0f, noiseRadius = 5f, defaultUses = 2, disarmDifficulty = 1),
    BEAR_TRAP(BlockId.BEAR_TRAP, ItemId.ITEM_BEAR_TRAP, "Bear Trap", damage = 26f, bleedLevel = 3, slowSeconds = 5.0f, noiseRadius = 8f, defaultUses = 1, disarmDifficulty = 2),
    NAILBOARD(BlockId.NAILBOARD_TRAP, ItemId.ITEM_NAILBOARD_TRAP, "Nailboard Trap", damage = 12f, bleedLevel = 2, slowSeconds = 2.2f, noiseRadius = 5f, defaultUses = 3, disarmDifficulty = 1),
    CALTROPS(BlockId.CALTROPS, ItemId.ITEM_CALTROPS, "Caltrops", damage = 8f, bleedLevel = 1, slowSeconds = 3.8f, noiseRadius = 3f, defaultUses = 5, disarmDifficulty = 0),
    TRIPWIRE_ALARM(BlockId.TRIPWIRE_ALARM, ItemId.ITEM_TRIPWIRE_ALARM, "Tripwire Alarm", damage = 0f, bleedLevel = 0, slowSeconds = 0.5f, noiseRadius = 26f, defaultUses = 1, disarmDifficulty = 1),
    // Tier 3 Wave 2A: Expanded reloadable traps (reuse existing block slots with coordinate-keyed state records)
    LANDMINE(BlockId.CALTROPS, ItemId.ITEM_LANDMINE, "Landmine", damage = 68f, bleedLevel = 3, slowSeconds = 2.5f, noiseRadius = 34f, defaultUses = 1, disarmDifficulty = 3, isExplosive = true),
    SHOTGUN_TRAP(BlockId.TRIPWIRE_ALARM, ItemId.ITEM_SHOTGUN_TRAP, "Shotgun Trap", damage = 48f, bleedLevel = 3, slowSeconds = 1.6f, noiseRadius = 32f, defaultUses = 2, disarmDifficulty = 2, ammoItemId = ItemId.SHOTGUN_SHELLS, maxAmmo = 2),
    CROSSBOW_TRAP(BlockId.TRIPWIRE_ALARM, ItemId.ITEM_CROSSBOW_TRAP, "Crossbow Trap", damage = 32f, bleedLevel = 2, slowSeconds = 1.4f, noiseRadius = 6f, defaultUses = 3, disarmDifficulty = 2, ammoItemId = ItemId.STEEL_BOLT, maxAmmo = 3),
    SPIKED_PIT(BlockId.SPIKE_TRAP, ItemId.ITEM_SPIKED_PIT, "Spiked Pit", damage = 30f, bleedLevel = 3, slowSeconds = 4.6f, noiseRadius = 7f, defaultUses = 4, disarmDifficulty = 1),
    ELECTRIC_FENCE(BlockId.CHAINLINK_FENCE, ItemId.ITEM_ELECTRIC_FENCE, "Electric Fence", damage = 22f, bleedLevel = 0, slowSeconds = 2.4f, noiseRadius = 10f, defaultUses = 99, disarmDifficulty = 2, usesPowerShock = true),
    ACID_FIRE_TRAP(BlockId.NAILBOARD_TRAP, ItemId.ITEM_ACID_FIRE_TRAP, "Acid/Fire Trap", damage = 18f, bleedLevel = 0, slowSeconds = 2.0f, noiseRadius = 12f, defaultUses = 2, disarmDifficulty = 2, isFluidTrap = true, maxAmmo = 2);

    val requiresReload: Boolean get() = ammoItemId > 0 || isFluidTrap

    companion object {
        fun fromBlockId(blockId: Byte): CddaTrapKind? = entries.firstOrNull {
            it.blockId == blockId &&
                it != LANDMINE && it != SHOTGUN_TRAP && it != CROSSBOW_TRAP &&
                it != SPIKED_PIT && it != ELECTRIC_FENCE && it != ACID_FIRE_TRAP
        }
        fun fromName(name: String): CddaTrapKind? = entries.firstOrNull { it.name == name }
        fun fromPlaceItemId(itemId: Int): CddaTrapKind? = when (itemId) {
            ItemId.ITEM_LANDMINE -> LANDMINE
            ItemId.ITEM_SHOTGUN_TRAP -> SHOTGUN_TRAP
            ItemId.ITEM_CROSSBOW_TRAP -> CROSSBOW_TRAP
            ItemId.ITEM_SPIKED_PIT -> SPIKED_PIT
            ItemId.ITEM_ELECTRIC_FENCE -> ELECTRIC_FENCE
            ItemId.ITEM_ACID_FIRE_TRAP -> ACID_FIRE_TRAP
            else -> null
        }
    }
}

data class PlacedTrapRecord(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: CddaTrapKind,
    val armed: Boolean = true,
    val usesLeft: Int = kind.defaultUses,
    val playerPlaced: Boolean = true,
    val loadedAmmo: Int = if (kind.requiresReload) 1.coerceAtMost(kind.maxAmmo) else 0,
    val fluidPayload: FluidKind? = if (kind == CddaTrapKind.ACID_FIRE_TRAP) FluidKind.ACID else null,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
}

data class TrapTriggerResult(
    val kind: CddaTrapKind,
    val damage: Float,
    val bleedLevel: Int,
    val slowSeconds: Float,
    val noiseRadius: Float,
    val consumed: Boolean,
    val logMessage: String,
    val fluidPayload: FluidKind? = null,
    val isExplosive: Boolean = false,
    val usesPowerShock: Boolean = false,
)

/** Manages armed/sprung traps, real-ammo reloading, player safety, perception spotting, disarm/reset, and persistence. */
class CddaTrapManager {
    private val traps = LinkedHashMap<ContainerCoord, PlacedTrapRecord>()
    val spottedWorldTraps: MutableSet<ContainerCoord> = LinkedHashSet()

    fun all(): Collection<PlacedTrapRecord> = traps.values

    fun recordPlaced(
        x: Int,
        y: Int,
        z: Int,
        kind: CddaTrapKind,
        playerPlaced: Boolean = true,
        initialAmmo: Int = if (kind.requiresReload) 0 else 0,
        fluidPayload: FluidKind? = null,
    ) {
        val c = ContainerCoord(x, y, z)
        val clampedAmmo = initialAmmo.coerceIn(0, kind.maxAmmo)
        val armed = if (kind.requiresReload) clampedAmmo > 0 else true
        traps[c] = PlacedTrapRecord(
            x = x,
            y = y,
            z = z,
            kind = kind,
            armed = armed,
            usesLeft = if (kind.requiresReload) clampedAmmo else kind.defaultUses,
            playerPlaced = playerPlaced,
            loadedAmmo = clampedAmmo,
            fluidPayload = fluidPayload ?: if (kind.isFluidTrap && clampedAmmo > 0) FluidKind.ACID else null,
        )
        if (playerPlaced) spottedWorldTraps.remove(c)
    }

    fun removeAt(x: Int, y: Int, z: Int): PlacedTrapRecord? {
        val c = ContainerCoord(x, y, z)
        spottedWorldTraps.remove(c)
        return traps.remove(c)
    }

    fun trapAt(x: Int, y: Int, z: Int): PlacedTrapRecord? = traps[ContainerCoord(x, y, z)]

    /** Reloads an ammo/fluid trap and arms it immediately. Returns true if ammo/charges were added. */
    fun reloadTrap(x: Int, y: Int, z: Int, addCharges: Int, fluid: FluidKind? = null): Boolean {
        val c = ContainerCoord(x, y, z)
        val existing = traps[c] ?: return false
        if (!existing.kind.requiresReload || addCharges <= 0) return false
        val nextAmmo = (existing.loadedAmmo + addCharges).coerceIn(0, existing.kind.maxAmmo)
        if (nextAmmo <= existing.loadedAmmo && (fluid == null || fluid == existing.fluidPayload)) return false
        traps[c] = existing.copy(
            armed = nextAmmo > 0,
            loadedAmmo = nextAmmo,
            usesLeft = nextAmmo,
            fluidPayload = fluid ?: existing.fluidPayload,
        )
        return true
    }

    fun resetTrap(x: Int, y: Int, z: Int): Boolean {
        val c = ContainerCoord(x, y, z)
        val existing = traps[c] ?: return false
        if (existing.kind.requiresReload && existing.loadedAmmo <= 0) return false
        traps[c] = existing.copy(
            armed = true,
            usesLeft = if (existing.kind.requiresReload) existing.loadedAmmo else existing.kind.defaultUses,
        )
        return true
    }

    fun disarmTrap(x: Int, y: Int, z: Int): PlacedTrapRecord? {
        val c = ContainerCoord(x, y, z)
        spottedWorldTraps.remove(c)
        val existing = traps[c] ?: return null
        traps.remove(c)
        return existing
    }

    /** Triggers an armed trap at `(x,y,z)` if present. Returns null if absent, unloaded, or already sprung. */
    fun triggerAt(x: Int, y: Int, z: Int): TrapTriggerResult? {
        val c = ContainerCoord(x, y, z)
        val existing = traps[c] ?: return null
        if (!existing.armed) return null
        if (existing.kind.requiresReload && existing.loadedAmmo <= 0) return null
        if (!existing.kind.usesPowerShock && existing.usesLeft <= 0) return null

        val nextAmmo = if (existing.kind.requiresReload) (existing.loadedAmmo - 1).coerceAtLeast(0) else 0
        val nextUses = when {
            existing.kind.usesPowerShock -> existing.usesLeft
            existing.kind.requiresReload -> nextAmmo
            else -> (existing.usesLeft - 1).coerceAtLeast(0)
        }
        val staysArmed = when {
            existing.kind.usesPowerShock -> true
            existing.kind.requiresReload -> nextAmmo > 0
            else -> nextUses > 0 && (
                existing.kind == CddaTrapKind.CALTROPS ||
                    existing.kind == CddaTrapKind.NAILBOARD ||
                    existing.kind == CddaTrapKind.SPIKE ||
                    existing.kind == CddaTrapKind.SPIKED_PIT
                )
        }
        val consumedBlock = !existing.kind.usesPowerShock && !existing.kind.requiresReload && nextUses <= 0
        if (consumedBlock) {
            traps.remove(c)
            spottedWorldTraps.remove(c)
        } else {
            traps[c] = existing.copy(armed = staysArmed, usesLeft = nextUses, loadedAmmo = nextAmmo)
        }
        val msg = when (existing.kind) {
            CddaTrapKind.TRIPWIRE_ALARM -> "TRIPWIRE ALARM sounded! (${existing.kind.noiseRadius.roundToInt()}m)"
            CddaTrapKind.LANDMINE -> "LANDMINE DETONATED! (${existing.kind.damage.roundToInt()} dmg)"
            CddaTrapKind.SHOTGUN_TRAP -> "Shotgun Trap fired! ($nextAmmo/${existing.kind.maxAmmo} left)"
            CddaTrapKind.CROSSBOW_TRAP -> "Crossbow Trap loosed a bolt! ($nextAmmo/${existing.kind.maxAmmo} left)"
            CddaTrapKind.ELECTRIC_FENCE -> "Electric Fence shocked an intruder!"
            CddaTrapKind.ACID_FIRE_TRAP -> "${existing.fluidPayload?.label ?: "Acid"} Trap triggered! ($nextAmmo/${existing.kind.maxAmmo} left)"
            else -> "${existing.kind.label} sprung! (${existing.kind.damage.roundToInt()} dmg)"
        }
        return TrapTriggerResult(
            kind = existing.kind,
            damage = existing.kind.damage,
            bleedLevel = existing.kind.bleedLevel,
            slowSeconds = existing.kind.slowSeconds,
            noiseRadius = existing.kind.noiseRadius,
            consumed = consumedBlock,
            logMessage = msg,
            fluidPayload = existing.fluidPayload,
            isExplosive = existing.kind.isExplosive,
            usesPowerShock = existing.kind.usesPowerShock,
        )
    }

    /**
     * Evaluates a trap collision against the player. Player-placed traps NEVER harm the player;
     * world-generated (unregistered or playerPlaced=false) traps trigger normally.
     */
    fun triggerHostileForPlayer(x: Int, y: Int, z: Int, blockId: Byte): TrapTriggerResult? {
        val coord = ContainerCoord(x, y, z)
        val existing = traps[coord]
        if (existing != null && existing.playerPlaced) return null
        val kind = existing?.kind ?: CddaTrapKind.fromBlockId(blockId) ?: return null
        if (existing == null) {
            recordPlaced(x, y, z, kind, playerPlaced = false, initialAmmo = if (kind.requiresReload) 1 else 0)
        }
        return triggerAt(x, y, z)
    }

    /**
     * Passive Perception scan revealing nearby hidden/world-generated traps before stepping on them.
     * Player-placed traps are skipped (always safe and known).
     */
    fun scanHiddenTraps(
        px: Float,
        py: Float,
        pz: Float,
        perceptionStat: Int,
        lightFactor: Float,
        isSneaking: Boolean,
        getBlock: (Int, Int, Int) -> Byte,
    ): List<Pair<ContainerCoord, CddaTrapKind>> {
        val radius = spotRadiusFor(perceptionStat, lightFactor, isSneaking)
        val rInt = kotlin.math.ceil(radius).toInt().coerceIn(2, 7)
        val baseX = kotlin.math.floor(px).toInt()
        val baseY = kotlin.math.floor(py).toInt()
        val baseZ = kotlin.math.floor(pz).toInt()
        val rSq = radius * radius
        var newlySpotted: MutableList<Pair<ContainerCoord, CddaTrapKind>>? = null
        for (dy in -1..1) {
            for (dz in -rInt..rInt) {
                for (dx in -rInt..rInt) {
                    val wx = baseX + dx
                    val wy = baseY + dy
                    val wz = baseZ + dz
                    val ddx = (wx + 0.5f) - px
                    val ddz = (wz + 0.5f) - pz
                    if (ddx * ddx + ddz * ddz > rSq) continue
                    val coord = ContainerCoord(wx, wy, wz)
                    val existing = traps[coord]
                    if (existing != null && existing.playerPlaced) continue
                    if (existing != null && !existing.armed) continue
                    val kind = existing?.kind ?: CddaTrapKind.fromBlockId(getBlock(wx, wy, wz)) ?: continue
                    if (coord !in spottedWorldTraps) {
                        spottedWorldTraps.add(coord)
                        if (newlySpotted == null) newlySpotted = ArrayList(2)
                        newlySpotted.add(coord to kind)
                    }
                }
            }
        }
        return newlySpotted ?: emptyList()
    }

    /** Returns the closest currently spotted armed world trap within [maxDist], or null. */
    fun nearestSpottedTrap(
        px: Float,
        py: Float,
        pz: Float,
        maxDist: Float,
        getBlock: (Int, Int, Int) -> Byte,
    ): Pair<CddaTrapKind, Float>? {
        var bestKind: CddaTrapKind? = null
        var bestDist = maxDist
        val it = spottedWorldTraps.iterator()
        while (it.hasNext()) {
            val c = it.next()
            val rec = traps[c]
            val kind = rec?.kind ?: CddaTrapKind.fromBlockId(getBlock(c.x, c.y, c.z))
            if (kind == null || (rec != null && (rec.playerPlaced || !rec.armed))) {
                it.remove()
                continue
            }
            val dx = (c.x + 0.5f) - px
            val dy = (c.y + 0.5f) - py
            val dz = (c.z + 0.5f) - pz
            val d = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            if (d < bestDist) {
                bestDist = d
                bestKind = kind
            }
        }
        return bestKind?.let { it to bestDist }
    }

    fun clear() {
        traps.clear()
        spottedWorldTraps.clear()
    }

    /** Serializes into a compact `;`-safe string for `;TRAP=` sections (backward-compatible with 7-field legacy rows). */
    fun serialize(): String =
        traps.values.joinToString(",") { r ->
            val fluidCode = r.fluidPayload?.code ?: -1
            "${r.x}:${r.y}:${r.z}:${r.kind.name}:${if (r.armed) 1 else 0}:${r.usesLeft}:${if (r.playerPlaced) 1 else 0}:${r.loadedAmmo}:$fluidCode"
        }

    fun deserialize(encoded: String?) {
        clear()
        if (encoded.isNullOrBlank()) return
        for (entry in encoded.split(',')) {
            val t = entry.split(':')
            if (t.size < 7) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val kind = CddaTrapKind.fromName(t[3]) ?: continue
            val armed = t[4] == "1"
            val uses = t[5].toIntOrNull()?.coerceIn(0, 99) ?: kind.defaultUses
            val playerPlaced = t[6] == "1"
            val loadedAmmo = t.getOrNull(7)?.toIntOrNull()?.coerceIn(0, kind.maxAmmo) ?: if (kind.requiresReload) uses.coerceAtMost(kind.maxAmmo) else 0
            val fluidCode = t.getOrNull(8)?.toIntOrNull() ?: -1
            val fluid = if (fluidCode >= 0) FluidKind.fromCode(fluidCode) else null
            traps[ContainerCoord(x, y, z)] = PlacedTrapRecord(x, y, z, kind, armed, uses, playerPlaced, loadedAmmo, fluid)
        }
    }

    companion object {
        /** Computes Perception-scaled world trap detection radius in blocks. */
        fun spotRadiusFor(perceptionStat: Int, lightFactor: Float, isSneaking: Boolean): Float {
            val base = 2.0f + ((perceptionStat.coerceIn(4, 20) - 6) * 0.25f)
            val sneakBonus = if (isSneaking) 1.4f else 0f
            val lightMult = (0.45f + lightFactor.coerceIn(0f, 1f) * 0.65f)
            return ((base + sneakBonus) * lightMult).coerceIn(1.6f, 6.8f)
        }
    }
}
