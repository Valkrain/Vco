package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.CddaDistrictGenerator
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaTerminalSystem
import com.example.game.core.ContainerCoord
import com.example.game.core.ItemId
import com.example.game.core.OvermapBlueprint
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.OvermapZTier
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import com.example.game.core.TerminalActionKind
import com.example.game.core.TerminalHudState
import com.example.game.core.WorldMode

/**
 * Handles hacked `COMPUTER_TERMINAL` console modal state and its four persistent actions:
 * overmap intel/POI download, bunker door & safe unlocking, nearby trap disarming, and lore/salvage extraction.
 */
internal class CddaTerminalHandler(private val sim: GameSimulation) {

    fun openTerminal(x: Int, y: Int, z: Int): Boolean {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the terminal")
            return false
        }
        val coord = ContainerCoord(x, y, z)
        if (coord !in sim.unlockedContainers) {
            sim.progressionAndLootSystem.startHackTerminal(x, y, z)
            return false
        }
        sim.activeTerminalCoord = coord
        sim.activeTerminalShowLogs = false
        sim.audio.playLeverClick()
        sim.pushHudSnapshot()
        return true
    }

    fun dismissTerminal() {
        if (sim.activeTerminalCoord == null) return
        sim.activeTerminalCoord = null
        sim.activeTerminalShowLogs = false
        sim.pushHudSnapshot()
    }

    fun executeAction(x: Int, y: Int, z: Int, action: TerminalActionKind) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!sim.isBlockWithinCloseReach(x, y, z)) {
            sim.notifyTooFarToInteract("Move closer to the terminal")
            return
        }
        val coord = ContainerCoord(x, y, z)
        if (coord !in sim.unlockedContainers) {
            sim.showToast("Hack this terminal first to access controls", 0xFFF59E0B)
            return
        }
        when (action) {
            TerminalActionKind.DOWNLOAD_INTEL -> executeDownloadIntel(coord)
            TerminalActionKind.UNLOCK_SECURITY -> executeUnlockSecurity(coord)
            TerminalActionKind.DISARM_TRAPS -> executeDisarmTraps(coord)
            TerminalActionKind.READ_LOGS_SALVAGE -> executeReadLogsSalvage(coord)
        }
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun executeDownloadIntel(coord: ContainerCoord) {
        if (!CddaTerminalSystem.markFlag(sim.terminalFlags, coord, TerminalActionKind.DOWNLOAD_INTEL)) {
            sim.showToast("Sector intel already downloaded from this node", 0xFF94A3B8)
            return
        }
        val omX = Math.floorDiv(coord.x, CddaDistrictGenerator.GRID_PERIOD)
        val omZ = Math.floorDiv(coord.z, CddaDistrictGenerator.GRID_PERIOD)
        var newlyRevealed = 0
        newlyRevealed += sim.overmapState.scoutCircle(omX, omZ, OvermapZTier.SURFACE, CddaTerminalSystem.INTEL_SCOUT_RADIUS)
        newlyRevealed += sim.overmapState.scoutCircle(omX, omZ, OvermapZTier.SHALLOW_SUB, (CddaTerminalSystem.INTEL_SCOUT_RADIUS - 2).coerceAtLeast(3))
        newlyRevealed += sim.overmapState.scoutCircle(omX, omZ, OvermapZTier.DEEP_SUB, (CddaTerminalSystem.INTEL_SCOUT_RADIUS - 3).coerceAtLeast(2))
        val pois = sim.overmapState.scoutMatchingPois(
            worldSeed = sim.world.worldSeed,
            centerOmX = omX,
            centerOmZ = omZ,
            targetTier = OvermapZTier.SURFACE,
            searchRadius = CddaTerminalSystem.INTEL_POI_SEARCH_RADIUS,
        ) { tile -> tile.special != OvermapSpecialKind.NONE }
        // Also reveal military bunkers / science labs on deep tier
        sim.overmapState.scoutMatchingPois(
            worldSeed = sim.world.worldSeed,
            centerOmX = omX,
            centerOmZ = omZ,
            targetTier = OvermapZTier.DEEP_SUB,
            searchRadius = CddaTerminalSystem.INTEL_POI_SEARCH_RADIUS,
        ) { tile ->
            tile.special == OvermapSpecialKind.MILITARY_BUNKER || tile.special == OvermapSpecialKind.SCIENCE_LAB
        }
        sim.adjustSkillXp(SkillId.COMPUTERS, 24, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.SYSTEM_HACKING, 16, announce = false)
        sim.audio.playPickup()
        sim.showToast(
            "Intel downloaded: +$newlyRevealed sectors, ${pois.size} POI${if (pois.size == 1) "" else "s"} marked",
            0xFF34D399,
        )
    }

    private fun executeUnlockSecurity(coord: ContainerCoord) {
        if (!CddaTerminalSystem.markFlag(sim.terminalFlags, coord, TerminalActionKind.UNLOCK_SECURITY)) {
            sim.showToast("Security override already transmitted", 0xFF94A3B8)
            return
        }
        val r = CddaTerminalSystem.SECURITY_ACTION_RADIUS
        var unlockedSafes = 0
        var unlockedDoors = 0
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    val bid = sim.world.getBlock(wx, wy, wz)
                    when (bid) {
                        BlockId.SECURITY_SAFE, BlockId.METAL_LOCKER, BlockId.TOOL_BIN -> {
                            val tc = ContainerCoord(wx, wy, wz)
                            if (CddaLockSystem.isLocked(sim.world.worldSeed, wx, wy, wz, bid, sim.unlockedContainers)) {
                                sim.unlockedContainers.add(tc)
                                unlockedSafes++
                            }
                        }
                        BlockId.BUNKER_DOOR, BlockId.REINFORCED_DOOR, BlockId.WOOD_DOOR -> {
                            val packed = GrowthNode.packCoord(wx, wy, wz)
                            val cur = sim.blockStates[packed] ?: 0
                            if (!BlockOrientation.isDoorOpenBit(cur) || BlockOrientation.isDoorLatchedBit(cur)) {
                                sim.blockStates[packed] = (cur and BlockOrientation.DOOR_LATCH_BIT.inv()) or BlockOrientation.DOOR_OPEN_BIT
                                sim.world.markCoordDirty(wx, wy, wz)
                                unlockedDoors++
                            }
                        }
                    }
                }
            }
        }
        sim.adjustSkillXp(SkillId.COMPUTERS, 22, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.SECURITY_BYPASS, 18, announce = false)
        sim.audio.playChest()
        val msg = if (unlockedSafes + unlockedDoors > 0) {
            "Unlocked $unlockedDoors door${if (unlockedDoors == 1) "" else "s"} & $unlockedSafes lock${if (unlockedSafes == 1) "" else "s"}"
        } else {
            "Override sent — no locked doors or safes in range"
        }
        sim.showToast(msg, 0xFF34D399)
    }

    private fun executeDisarmTraps(coord: ContainerCoord) {
        if (!CddaTerminalSystem.markFlag(sim.terminalFlags, coord, TerminalActionKind.DISARM_TRAPS)) {
            sim.showToast("Trap sweep already executed from this terminal", 0xFF94A3B8)
            return
        }
        val r = CddaTerminalSystem.SECURITY_ACTION_RADIUS
        var disarmed = 0
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    val bid = sim.world.getBlock(wx, wy, wz)
                    if (BlockId.isCddaTrap(bid)) {
                        sim.cddaTraps.disarmTrap(wx, wy, wz)
                        sim.world.setBlock(wx, wy, wz, BlockId.AIR)
                        disarmed++
                    }
                }
            }
        }
        sim.adjustSkillXp(SkillId.COMPUTERS, 20, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.TRAP_DISARMING, 16, announce = false)
        sim.audio.playLeverClick()
        val msg = if (disarmed > 0) {
            "Disarmed $disarmed nearby trap${if (disarmed == 1) "" else "s"}"
        } else {
            "Sweep complete — no active traps in range"
        }
        sim.showToast(msg, 0xFF34D399)
    }

    private fun executeReadLogsSalvage(coord: ContainerCoord) {
        sim.activeTerminalShowLogs = true
        if (CddaTerminalSystem.markFlag(sim.terminalFlags, coord, TerminalActionKind.READ_LOGS_SALVAGE)) {
            sim.spawnLootDrop(coord.x + 0.5f, coord.y + 0.85f, coord.z + 0.5f, ItemId.CIRCUIT_BOARD, 1)
            sim.spawnLootDrop(coord.x + 0.5f, coord.y + 0.85f, coord.z + 0.5f, ItemId.BROKEN_ELECTRONICS, 1)
            val skillRes = sim.adjustSkillXp(SkillId.COMPUTERS, 30, announce = false)
            sim.adjustProficiencyXp(ProficiencyId.SYSTEM_HACKING, 18, announce = false)
            if (skillRes.leveledUp) sim.audio.playLevelUp() else sim.audio.playPickup()
            sim.showToast("Archive read — data modules salvaged (+${skillRes.delta} Computers XP)", 0xFF34D399)
        } else {
            sim.audio.playLeverClick()
        }
    }

    fun buildHudState(): TerminalHudState? {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return null
        val coord = sim.activeTerminalCoord ?: return null
        if (coord !in sim.unlockedContainers) {
            sim.activeTerminalCoord = null
            return null
        }
        val district = CddaDistrictGenerator.districtAt(sim.world.worldSeed, coord.x, coord.z)
        val r = CddaTerminalSystem.SECURITY_ACTION_RADIUS
        var lockedCount = 0
        var trapCount = 0
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    val bid = sim.world.getBlock(wx, wy, wz)
                    when {
                        BlockId.isCddaTrap(bid) -> trapCount++
                        (bid == BlockId.SECURITY_SAFE || bid == BlockId.METAL_LOCKER || bid == BlockId.TOOL_BIN) &&
                            CddaLockSystem.isLocked(sim.world.worldSeed, wx, wy, wz, bid, sim.unlockedContainers) -> lockedCount++
                        bid == BlockId.BUNKER_DOOR || bid == BlockId.REINFORCED_DOOR -> {
                            val st = sim.blockStates[GrowthNode.packCoord(wx, wy, wz)] ?: 0
                            if (!BlockOrientation.isDoorOpenBit(st) || BlockOrientation.isDoorLatchedBit(st)) lockedCount++
                        }
                    }
                }
            }
        }
        return TerminalHudState(
            x = coord.x,
            y = coord.y,
            z = coord.z,
            district = district,
            intelDone = CddaTerminalSystem.hasFlag(sim.terminalFlags, coord, TerminalActionKind.DOWNLOAD_INTEL),
            unlockDone = CddaTerminalSystem.hasFlag(sim.terminalFlags, coord, TerminalActionKind.UNLOCK_SECURITY),
            disarmDone = CddaTerminalSystem.hasFlag(sim.terminalFlags, coord, TerminalActionKind.DISARM_TRAPS),
            logsSalvaged = CddaTerminalSystem.hasFlag(sim.terminalFlags, coord, TerminalActionKind.READ_LOGS_SALVAGE),
            showLogs = sim.activeTerminalShowLogs,
            lore = CddaTerminalSystem.loreFor(district, sim.world.worldSeed, coord.x, coord.z),
            nearbyLockedCount = lockedCount,
            nearbyTrapCount = trapCount,
        )
    }
}
