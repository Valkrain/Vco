package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.CddaSubsurfaceGenerator
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.OvermapBlueprint
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RailAndCurtainOrientationTest {

    private fun newCddaSim(seed: Long = 1234L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.sprintUsingJoystick = false
        sim.zombieAndStealthSystem.clearAll()
        return sim
    }

    @Test
    fun subwayAndThirdRailSpawnOrientedWithCleanCrossingGap() {
        val region = OvermapBlueprint.scanRegion(worldSeed = 55555L, centerOmX = 0, centerOmZ = 0, radiusTiles = 16)
        val ewTile = region.first {
            (it.subwayMask and (OvermapBlueprint.DIR_EAST or OvermapBlueprint.DIR_WEST)) != 0 &&
                (it.subwayMask and (OvermapBlueprint.DIR_NORTH or OvermapBlueprint.DIR_SOUTH)) == 0
        }
        val nsTile = region.first {
            (it.subwayMask and (OvermapBlueprint.DIR_NORTH or OvermapBlueprint.DIR_SOUTH)) != 0 &&
                (it.subwayMask and (OvermapBlueprint.DIR_EAST or OvermapBlueprint.DIR_WEST)) == 0
        }
        val crossTile = region.firstOrNull {
            (it.subwayMask and (OvermapBlueprint.DIR_NORTH or OvermapBlueprint.DIR_SOUTH)) != 0 &&
                (it.subwayMask and (OvermapBlueprint.DIR_EAST or OvermapBlueprint.DIR_WEST)) != 0
        }

        fun scanTile(tileX: Int, tileZ: Int): Map<Long, Pair<Byte, Int>> {
            val ox = OvermapBlueprint.tileOriginX(tileX)
            val oz = OvermapBlueprint.tileOriginZ(tileZ)
            val xEnd = ox + OvermapBlueprint.SECTOR_SIZE - 1
            val zEnd = oz + OvermapBlueprint.SECTOR_SIZE - 1
            val blocks = HashMap<Long, Byte>()
            val states = HashMap<Long, Int>()
            fun key(x: Int, z: Int) = (x.toLong() shl 32) xor (z.toLong() and 0xFFFFFFFFL)
            CddaSubsurfaceGenerator.carveColumn(
                ox = ox,
                oz = oz,
                xEnd = xEnd,
                zEnd = zEnd,
                minY = -16,
                maxY = -10,
                worldSeed = 55555L,
                getBlock = { _, _, _ -> BlockId.AIR },
                put = { wx, wy, wz, id -> if (wy == -15) blocks[key(wx, wz)] = id },
                putState = { wx, wy, wz, st -> if (wy == -15) states[key(wx, wz)] = st },
            )
            val out = HashMap<Long, Pair<Byte, Int>>()
            for ((k, b) in blocks) {
                out[k] = b to (states[k] ?: 0)
            }
            return out
        }

        val ewMap = scanTile(ewTile.omX, ewTile.omZ)
        val ewThirdRails = ewMap.values.filter { it.first == BlockId.THIRD_RAIL }
        assertTrue("EW subway tunnel should spawn THIRD_RAIL", ewThirdRails.isNotEmpty())
        assertTrue("All EW third rails must face East/West", ewThirdRails.all {
            val f = BlockOrientation.facingFromState(it.second)
            f == BlockOrientation.FACING_EAST || f == BlockOrientation.FACING_WEST
        })
        val ewMainRails = ewMap.values.filter { it.first == BlockId.SUBWAY_RAIL }
        assertTrue("All EW main rails must face East/West", ewMainRails.all {
            val f = BlockOrientation.facingFromState(it.second)
            f == BlockOrientation.FACING_EAST || f == BlockOrientation.FACING_WEST
        })

        val nsMap = scanTile(nsTile.omX, nsTile.omZ)
        val nsThirdRails = nsMap.values.filter { it.first == BlockId.THIRD_RAIL }
        assertTrue("NS subway tunnel should spawn THIRD_RAIL", nsThirdRails.isNotEmpty())
        assertTrue("All NS third rails must face North/South", nsThirdRails.all {
            val f = BlockOrientation.facingFromState(it.second)
            f == BlockOrientation.FACING_SOUTH || f == BlockOrientation.FACING_NORTH
        })

        if (crossTile != null) {
            val crossMap = scanTile(crossTile.omX, crossTile.omZ)
            val midX = crossTile.worldCenterX
            val midZ = crossTile.worldCenterZ
            val cornerKey = ((midX - 1).toLong() shl 32) xor ((midZ - 1).toLong() and 0xFFFFFFFFL)
            assertFalse(
                "Crossing inner corner should not spawn THIRD_RAIL colliding with perpendicular tracks",
                crossMap[cornerKey]?.first == BlockId.THIRD_RAIL,
            )
        }
        assertTrue(BlockOrientation.isOrientedBlock(BlockId.THIRD_RAIL))
        assertTrue(BlockOrientation.isOrientedBlock(BlockId.SUBWAY_RAIL))
        assertTrue(BlockOrientation.isOrientedBlock(BlockId.WINDOW_CURTAIN_CLOSED))
    }

    @Test
    fun windowCurtainToggleUsesWallAxisFacingAndPreservesGlassType() {
        val sim = newCddaSim(seed = 1234L)
        val px = kotlin.math.floor(sim.playerX).toInt()
        val py = kotlin.math.floor(sim.playerY).toInt()
        val pz = kotlin.math.floor(sim.playerZ).toInt()
        val wy = py + 1
        for (dx in -4..4) {
            for (dz in -4..4) {
                sim.world.setBlock(px + dx, py, pz + dz, BlockId.ASPHALT)
                sim.world.setBlock(px + dx, wy, pz + dz, BlockId.AIR)
                sim.world.setBlock(px + dx, wy + 1, pz + dz, BlockId.AIR)
            }
        }

        // N-S wall with window at (px + 1, py + 1, pz) flanked by bricks at z-1 and z+1
        val nsX = px + 1
        val nsZ = pz
        sim.world.setBlock(nsX, wy, nsZ - 1, BlockId.CINDER_BLOCK)
        sim.world.setBlock(nsX, wy, nsZ + 1, BlockId.CINDER_BLOCK)
        sim.world.setBlock(nsX, wy, nsZ, BlockId.VOID_GLASS)
        assertTrue(sim.furnitureSystem.toggleWindowCurtain(nsX, wy, nsZ))
        assertEquals(BlockId.WINDOW_CURTAIN_CLOSED, sim.world.getBlock(nsX, wy, nsZ))
        val nsFacing = BlockOrientation.facingFromState(sim.blockStates[GrowthNode.packCoord(nsX, wy, nsZ)] ?: 0)
        assertEquals("Curtain in N-S wall viewed from West should face West", BlockOrientation.FACING_WEST, nsFacing)
        assertTrue(sim.furnitureSystem.toggleWindowCurtain(nsX, wy, nsZ))
        assertEquals("Reopening should restore VOID_GLASS", BlockId.VOID_GLASS, sim.world.getBlock(nsX, wy, nsZ))

        // E-W wall with window at (px, py + 1, pz - 1) flanked by bricks at x-1 and x+1
        val ewX = px
        val ewZ = pz - 1
        sim.world.setBlock(ewX - 1, wy, ewZ, BlockId.CINDER_BLOCK)
        sim.world.setBlock(ewX + 1, wy, ewZ, BlockId.CINDER_BLOCK)
        sim.world.setBlock(ewX, wy, ewZ, BlockId.SOLAR_GLASS)
        assertTrue(sim.furnitureSystem.toggleWindowCurtain(ewX, wy, ewZ))
        assertEquals(BlockId.WINDOW_CURTAIN_CLOSED, sim.world.getBlock(ewX, wy, ewZ))
        val ewFacing = BlockOrientation.facingFromState(sim.blockStates[GrowthNode.packCoord(ewX, wy, ewZ)] ?: 0)
        assertEquals("Curtain in E-W wall viewed from South should face South", BlockOrientation.FACING_SOUTH, ewFacing)
        assertTrue(sim.furnitureSystem.toggleWindowCurtain(ewX, wy, ewZ))
        assertEquals("Reopening should restore SOLAR_GLASS", BlockId.SOLAR_GLASS, sim.world.getBlock(ewX, wy, ewZ))
    }
}
