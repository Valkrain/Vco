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
            TerminalActionKind.TOGGLE_LIGHTS -> executeToggleLights(coord)
            TerminalActionKind.LOCKDOWN_DOORS -> executeLockdownDoors(coord)
            TerminalActionKind.SHUTDOWN_ALARMS -> executeShutdownAlarms(coord)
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
                            val baseY = sim.redstoneAndUtilitySystem.doorBaseY(wx, wy, wz)
                            if (wy != baseY) continue
                            val packed = GrowthNode.packCoord(wx, baseY, wz)
                            val cur = sim.blockStates[packed] ?: sim.world.getBlockState(wx, baseY, wz)
                            val isBarricaded = BlockOrientation.isDoorBarricadedBit(cur)
                            val isLocked = BlockOrientation.isDoorLockedBit(cur)
                            if (isLocked || (!isBarricaded && (!BlockOrientation.isDoorOpenBit(cur) || BlockOrientation.isDoorLatchedBit(cur)))) {
                                val unlocked = cur and (BlockOrientation.DOOR_LATCH_BIT or BlockOrientation.DOOR_LOCKED_BIT).inv()
                                val next = if (isBarricaded) unlocked else (unlocked or BlockOrientation.DOOR_OPEN_BIT)
                                sim.redstoneAndUtilitySystem.syncDoorState(wx, baseY, wz, next)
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

    private fun isBuildingLightBlock(bid: Byte): Boolean =
        bid == BlockId.LAB_FLUORESCENT ||
            bid == BlockId.CEILING_LAMP ||
            bid == BlockId.EMERGENCY_LIGHT_RED ||
            bid == BlockId.GLOWSTONE ||
            bid == BlockId.LANTERN ||
            bid == BlockId.TORCH

    private fun isAutomatableDoorBlock(bid: Byte): Boolean =
        bid == BlockId.BUNKER_DOOR ||
            bid == BlockId.REINFORCED_DOOR ||
            bid == BlockId.WOOD_DOOR

    private fun executeToggleLights(coord: ContainerCoord) {
        val r = CddaTerminalSystem.SECURITY_ACTION_RADIUS
        val coords = ArrayList<ContainerCoord>()
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    if (isBuildingLightBlock(sim.world.getBlock(wx, wy, wz))) {
                        coords += ContainerCoord(wx, wy, wz)
                    }
                }
            }
        }
        val turningOff = coords.isNotEmpty() && coords.none { it in sim.world.darkenedLightCoords }
        val nextDark = sim.world.darkenedLightCoords.toMutableSet()
        for (c in coords) {
            val bid = sim.world.getBlock(c.x, c.y, c.z)
            val litEm = com.example.game.core.VoxelLightProps.emissionFor(bid, furnaceLit = sim.world.furnacesLit)
            if (turningOff) {
                if (nextDark.add(c)) {
                    sim.world.darkenedLightCoords = nextDark.toSet()
                    com.example.game.core.VoxelLightEngine.refreshSourceAt(sim.world, c.x, c.y, c.z, litEm, 0)
                }
            } else {
                if (nextDark.remove(c)) {
                    sim.world.darkenedLightCoords = nextDark.toSet()
                    com.example.game.core.VoxelLightEngine.refreshSourceAt(sim.world, c.x, c.y, c.z, 0, litEm)
                }
            }
        }
        sim.world.darkenedLightCoords = nextDark.toSet()
        sim.audio.playLeverClick()
        if (coords.isEmpty()) {
            sim.showToast("No controllable lights in range", 0xFF94A3B8)
        } else {
            val state = if (turningOff) "OFF" else "ON"
            sim.showToast("Building lights $state (${coords.size} fixture${if (coords.size == 1) "" else "s"})", if (turningOff) 0xFF94A3B8 else 0xFF34D399)
        }
    }

    private fun executeLockdownDoors(coord: ContainerCoord) {
        val r = CddaTerminalSystem.SECURITY_ACTION_RADIUS
        val coords = ArrayList<ContainerCoord>()
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    if (isAutomatableDoorBlock(sim.world.getBlock(wx, wy, wz))) {
                        val baseY = sim.redstoneAndUtilitySystem.doorBaseY(wx, wy, wz)
                        if (wy == baseY) coords += ContainerCoord(wx, baseY, wz)
                    }
                }
            }
        }
        val locking = coords.isNotEmpty() && coords.none { it in sim.lockedDownDoors }
        for (c in coords) {
            val packed = GrowthNode.packCoord(c.x, c.y, c.z)
            val cur = sim.blockStates[packed] ?: sim.world.getBlockState(c.x, c.y, c.z)
            if (locking) {
                sim.lockedDownDoors.add(c)
                sim.redstoneAndUtilitySystem.syncDoorState(c.x, c.y, c.z, BlockOrientation.withDoorLatched(cur, true))
            } else {
                sim.lockedDownDoors.remove(c)
                sim.redstoneAndUtilitySystem.syncDoorState(c.x, c.y, c.z, BlockOrientation.withDoorLatched(cur, false))
            }
        }
        sim.audio.playDoorToggle()
        if (coords.isEmpty()) {
            sim.showToast("No doors in lockdown range", 0xFF94A3B8)
        } else {
            sim.showToast(
                if (locking) "Lockdown ENGAGED (${coords.size} door${if (coords.size == 1) "" else "s"} sealed)"
                else "Lockdown LIFTED (${coords.size} door${if (coords.size == 1) "" else "s"} released)",
                if (locking) 0xFFEF4444 else 0xFF34D399,
            )
        }
    }

    private fun executeShutdownAlarms(coord: ContainerCoord) {
        val r = CddaTerminalSystem.SECURITY_ACTION_RADIUS
        val coords = ArrayList<ContainerCoord>()
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    if (sim.world.getBlock(wx, wy, wz) == BlockId.TRIPWIRE_ALARM) {
                        coords += ContainerCoord(wx, wy, wz)
                    }
                }
            }
        }
        val silencing = coords.isNotEmpty() && coords.none { it in sim.silencedAlarms }
        for (c in coords) {
            if (silencing) {
                sim.silencedAlarms.add(c)
            } else {
                sim.silencedAlarms.remove(c)
            }
        }
        sim.audio.playLeverClick()
        if (coords.isEmpty()) {
            sim.showToast("No tripwire alarms in range", 0xFF94A3B8)
        } else {
            sim.showToast(
                if (silencing) "Alarms SILENCED (${coords.size} sensor${if (coords.size == 1) "" else "s"})"
                else "Alarms RE-ARMED (${coords.size} sensor${if (coords.size == 1) "" else "s"})",
                if (silencing) 0xFF34D399 else 0xFFF59E0B,
            )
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
        var lightCount = 0
        var darkLightCount = 0
        var doorCount = 0
        var lockedDoorCount = 0
        var alarmCount = 0
        var silencedAlarmCount = 0
        for (dy in -4..4) {
            val wy = coord.y + dy
            for (dz in -r..r) {
                val wz = coord.z + dz
                for (dx in -r..r) {
                    val wx = coord.x + dx
                    if (!sim.world.inBounds(wx, wy, wz)) continue
                    val bid = sim.world.getBlock(wx, wy, wz)
                    val tc = ContainerCoord(wx, wy, wz)
                    if (isBuildingLightBlock(bid)) {
                        lightCount++
                        if (tc in sim.world.darkenedLightCoords) darkLightCount++
                    }
                    if (isAutomatableDoorBlock(bid) && wy == sim.redstoneAndUtilitySystem.doorBaseY(wx, wy, wz)) {
                        doorCount++
                        if (tc in sim.lockedDownDoors) lockedDoorCount++
                    }
                    if (bid == BlockId.TRIPWIRE_ALARM) {
                        alarmCount++
                        if (tc in sim.silencedAlarms) silencedAlarmCount++
                    }
                    when {
                        BlockId.isCddaTrap(bid) -> trapCount++
                        (bid == BlockId.SECURITY_SAFE || bid == BlockId.METAL_LOCKER || bid == BlockId.TOOL_BIN) &&
                            CddaLockSystem.isLocked(sim.world.worldSeed, wx, wy, wz, bid, sim.unlockedContainers) -> lockedCount++
                        (bid == BlockId.BUNKER_DOOR || bid == BlockId.REINFORCED_DOOR) &&
                            wy == sim.redstoneAndUtilitySystem.doorBaseY(wx, wy, wz) -> {
                            val st = sim.blockStates[GrowthNode.packCoord(wx, wy, wz)] ?: sim.world.getBlockState(wx, wy, wz)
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
            lightsOff = lightCount > 0 && darkLightCount > 0,
            nearbyLightCount = lightCount,
            doorsLockedDown = doorCount > 0 && lockedDoorCount > 0,
            nearbyDoorCount = doorCount,
            alarmsSilenced = alarmCount > 0 && silencedAlarmCount > 0,
            nearbyAlarmCount = alarmCount,
        )
    }
}
