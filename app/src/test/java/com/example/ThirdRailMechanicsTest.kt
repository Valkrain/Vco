package com.example

import com.example.game.core.BlockId
import com.example.game.core.CddaPowerGridManager
import com.example.game.core.PlayerSkills
import com.example.game.core.PowerNodeKind
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThirdRailMechanicsTest {

    @Test
    fun steppingOnThirdRailRequiresDirectGroundedContact() {
        // Direct grounded contact on the rail tile (exact floor, slight float drift, carpet height)
        assertTrue(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.THIRD_RAIL, 5.0f, onGround = true))
        assertTrue(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.THIRD_RAIL, 4.9999f, onGround = true))
        assertTrue(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.THIRD_RAIL, 5.08f, onGround = true))

        // Jumping / hovering over the rail must NOT shock
        assertFalse(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.THIRD_RAIL, 5.0f, onGround = false))
        assertFalse(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.THIRD_RAIL, 5.15f, onGround = false))

        // Standing elevated within the same voxel or on a block above must NOT shock
        assertFalse(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.THIRD_RAIL, 5.5f, onGround = true))
        assertFalse(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.AIR, 6.0f, onGround = true))

        // Adjacent non-rail block must NOT shock
        assertFalse(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.AIR, 5.0f, onGround = true))
        assertFalse(CddaPowerGridManager.isSteppingOnThirdRail(BlockId.STONE, 5.0f, onGround = true))
    }

    @Test
    fun thirdRailTapRequiresHighElectricalOrDevicesSkillOrProficiency() {
        val skills = PlayerSkills()
        assertFalse(CddaPowerGridManager.canTapThirdRail(skills))

        skills.setLevel(SkillId.ELECTRONICS, 2)
        skills.setLevel(SkillId.DEVICES, 2)
        assertFalse(CddaPowerGridManager.canTapThirdRail(skills))

        val highElectronics = PlayerSkills().apply { setLevel(SkillId.ELECTRONICS, 3) }
        assertTrue(CddaPowerGridManager.canTapThirdRail(highElectronics))

        val highDevices = PlayerSkills().apply { setLevel(SkillId.DEVICES, 3) }
        assertTrue(CddaPowerGridManager.canTapThirdRail(highDevices))

        val wiringMaster = PlayerSkills().apply {
            adjustProficiencyXp(ProficiencyId.WIRING, ProficiencyId.WIRING.xpToMaster)
        }
        assertTrue(CddaPowerGridManager.canTapThirdRail(wiringMaster))

        val assemblyMaster = PlayerSkills().apply {
            adjustProficiencyXp(ProficiencyId.ELECTRONICS_ASSEMBLY, ProficiencyId.ELECTRONICS_ASSEMBLY.xpToMaster)
        }
        assertTrue(CddaPowerGridManager.canTapThirdRail(assemblyMaster))
    }

    @Test
    fun tappedThirdRailPowersNearbyClusterAndRespectsSwitchToggle() {
        val grid = CddaPowerGridManager()
        // Untapped Third Rail is always live
        assertTrue(grid.isThirdRailLiveAt(10, 5, 10))

        // Place Third Rail tap + appliances + battery within LINK_RADIUS at midnight (no solar)
        grid.placeNode(10, 5, 10, PowerNodeKind.THIRD_RAIL_TAP)
        grid.placeNode(12, 5, 10, PowerNodeKind.POWERED_WORKLIGHT)
        grid.placeNode(14, 5, 10, PowerNodeKind.POWERED_MINIFRIDGE)
        grid.placeNode(16, 5, 10, PowerNodeKind.CHARGING_STATION)
        grid.placeNode(18, 5, 10, PowerNodeKind.AUTODOC_RIG)
        val battery = grid.placeNode(11, 5, 12, PowerNodeKind.BATTERY_BANK)
        battery.chargeKj = 0f

        val nightSnap = grid.clusterSnapshotFor(10, 5, 10, dayTime = 0.0f, weatherSolarMult = 0.2f)
        assertNotNull(nightSnap)
        assertEquals(400f, nightSnap!!.generationWatts, 0.01f)
        assertEquals(190f, nightSnap.loadWatts, 0.01f)
        assertEquals(210f, nightSnap.netWatts, 0.01f)
        assertTrue(nightSnap.isPowered)
        assertTrue(grid.isMinifridgePoweredNear(14.5f, 5.5f, 10.5f, dayTime = 0.0f, weatherSolarMult = 0.2f))
        assertTrue(grid.isAutodocPoweredNear(18.5f, 5.5f, 10.5f, dayTime = 0.0f, weatherSolarMult = 0.2f))
        assertTrue(grid.isChargerPoweredNear(16.5f, 5.5f, 10.5f, dayTime = 0.0f, weatherSolarMult = 0.2f))

        // Tick charges battery bank
        grid.tick(dt = 1.0f, dayTime = 0.0f, weatherSolarMult = 0.2f)
        assertTrue(battery.chargeKj > 1.0f)

        // Switching the tap OFF cuts both power output and live rail hazard
        assertEquals(false, grid.toggleEnabled(10, 5, 10))
        assertFalse(grid.isThirdRailLiveAt(10, 5, 10))
        val offSnap = grid.clusterSnapshotFor(10, 5, 10, dayTime = 0.0f, weatherSolarMult = 0.2f)!!
        assertEquals(0f, offSnap.generationWatts, 0.01f)

        // Round-trip serialization preserves THIRD_RAIL_TAP and disabled state
        val encoded = grid.serialize()
        val restored = CddaPowerGridManager()
        restored.deserialize(encoded)
        val restoredTap = restored.nodeAt(10, 5, 10)
        assertNotNull(restoredTap)
        assertEquals(PowerNodeKind.THIRD_RAIL_TAP, restoredTap!!.kind)
        assertFalse(restoredTap.enabled)
        assertFalse(restored.isThirdRailLiveAt(10, 5, 10))

        // Switching back ON restores power & live state
        assertEquals(true, restored.toggleEnabled(10, 5, 10))
        assertTrue(restored.isThirdRailLiveAt(10, 5, 10))
    }
}
