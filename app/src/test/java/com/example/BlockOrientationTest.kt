package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.BlockStateSave
import com.example.game.core.CommandBus
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.WorldGrid
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import com.example.game.data.WorldBackupCodec
import com.example.game.render.VoxelMesher
import com.example.game.sim.BlockMechanics
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BlockOrientationTest {

    private fun newSim(): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = { _: HudSnapshot -> },
            onRequestSave = {},
            onRequestClearSave = {},
            onRequestOpenCraft = {},
        ).also {
            it.world.generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING)
            it.input.simPaused = false
            it.input.inTitleDiorama = false
            it.animals.clear()
        }
    }

    private fun clearPlatform(sim: GameSimulation, minX: Int = -5, maxX: Int = 5, minZ: Int = -5, maxZ: Int = 5) {
        sim.world.clear()
        sim.blockStates.clear()
        for (x in minX..maxX) for (z in minZ..maxZ) {
            sim.world.setBlock(x, 0, z, BlockId.GRASS)
        }
    }

    @Test
    fun `facingTowardPlayer resolves all four cardinals and straight-down yaw fallback`() {
        // Looking North (-Z) -> block faces South (+Z) toward player
        assertEquals(BlockOrientation.FACING_SOUTH, BlockOrientation.facingTowardPlayer(0f, -1f, 0f))
        // Looking East (+X) -> block faces West (-X) toward player
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingTowardPlayer(1f, 0f, 90f))
        // Looking South (+Z) -> block faces North (-Z) toward player
        assertEquals(BlockOrientation.FACING_NORTH, BlockOrientation.facingTowardPlayer(0f, 1f, 180f))
        // Looking West (-X) -> block faces East (+X) toward player
        assertEquals(BlockOrientation.FACING_EAST, BlockOrientation.facingTowardPlayer(-1f, 0f, 270f))

        // Straight-down / straight-up look vector falls back cleanly to yaw
        assertEquals(BlockOrientation.FACING_SOUTH, BlockOrientation.facingTowardPlayer(0f, 0f, 0f))
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingTowardPlayer(0f, 0f, 90f))
        assertEquals(BlockOrientation.FACING_NORTH, BlockOrientation.facingTowardPlayer(0f, 0f, 180f))
        assertEquals(BlockOrientation.FACING_EAST, BlockOrientation.facingTowardPlayer(0f, 0f, 270f))
    }

    @Test
    fun `placing chests furnaces jack-o-lanterns and carving pumpkins orient front face toward player`() {
        val sim = newSim()
        clearPlatform(sim)

        data class DirCase(
            val dx: Float,
            val dz: Float,
            val yaw: Float,
            val expectedFacing: Int,
            val expectedFrontFace: Int,
            val targetX: Int,
            val targetZ: Int,
        )

        val cases = listOf(
            DirCase(0f, -1f, 0f, BlockOrientation.FACING_SOUTH, 4, 0, -2),
            DirCase(1f, 0f, 90f, BlockOrientation.FACING_WEST, 1, 2, 0),
            DirCase(0f, 1f, 180f, BlockOrientation.FACING_NORTH, 5, 0, 2),
            DirCase(-1f, 0f, 270f, BlockOrientation.FACING_EAST, 0, -2, 0),
        )

        val orientedCubes = listOf(BlockId.CHEST, BlockId.FURNACE, BlockId.JACK_O_LANTERN)
        for (blockId in orientedCubes) {
            val def = BlockRegistry.get(blockId)
            for (c in cases) {
                clearPlatform(sim)
                sim.playerX = 0.5f
                sim.playerY = 1.0f
                sim.playerZ = 0.5f
                sim.yaw = c.yaw
                sim.selectedHotbarIndex = 0
                sim.slots[0] = InventorySlot(blockId.toInt() and 0xFF, 4)

                // Place onto top face of floor block (targetX, 0, targetZ) -> placed at (targetX, 1, targetZ)
                val hit = RaycastHit(c.targetX, 0, c.targetZ, 0, 1, 0, 2.5f)
                sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, c.dx, -0.3f, c.dz, hit)

                assertEquals(blockId, sim.world.getBlock(c.targetX, 1, c.targetZ))
                val state = sim.world.getBlockState(c.targetX, 1, c.targetZ)
                assertEquals(
                    "Block $blockId facing mismatch for yaw=${c.yaw}",
                    c.expectedFacing,
                    BlockOrientation.facingFromState(state),
                )

                // Verify BlockRegistry maps frontTile exclusively to the face pointing toward the player
                val horizontalFaces = intArrayOf(0, 1, 4, 5)
                for (face in horizontalFaces) {
                    val expectedTile = if (face == c.expectedFrontFace) def.frontTile else def.sideTile
                    assertEquals(
                        "Face $face tile mismatch for block $blockId facing=${c.expectedFacing}",
                        expectedTile,
                        BlockRegistry.getTileForFace(blockId, face, state),
                    )
                }
            }
        }

        // Shearing a pumpkin into a carved pumpkin should orient the carved face toward the player
        clearPlatform(sim)
        sim.world.setBlock(2, 1, 0, BlockId.PUMPKIN)
        sim.playerX = 0.5f
        sim.playerY = 1.0f
        sim.playerZ = 0.5f
        sim.yaw = 90f // Looking +X (East) -> carved face should point -X (FACING_WEST)
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(ItemId.SHEARS, 1, durability = 10)
        val pumpkinHit = RaycastHit(2, 1, 0, -1, 0, 0, 1.5f)
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, pumpkinHit)

        assertEquals(BlockId.CARVED_PUMPKIN, sim.world.getBlock(2, 1, 0))
        val carvedState = sim.world.getBlockState(2, 1, 0)
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(carvedState))
        val carvedDef = BlockRegistry.get(BlockId.CARVED_PUMPKIN)
        assertEquals(carvedDef.frontTile, BlockRegistry.getTileForFace(BlockId.CARVED_PUMPKIN, 1, carvedState))
        assertEquals(carvedDef.sideTile, BlockRegistry.getTileForFace(BlockId.CARVED_PUMPKIN, 4, carvedState))
    }

    @Test
    fun `oriented stairs rotate two-step collision and allow smooth traversal in all directions`() {
        val sim = newSim()

        // 1. Test FACING_WEST (-X lower open step, +X upper riser 0.5..1.0)
        clearPlatform(sim)
        val westState = BlockOrientation.withFacing(0, BlockOrientation.FACING_WEST)
        sim.world.setBlock(0, 1, 0, BlockId.WOOD_STAIRS)
        sim.blockStates[GrowthNode.packCoord(0, 1, 0)] = westState
        // Landing platform behind upper riser (+X side) at x in 1..8
        for (x in 1..8) {
            sim.world.setBlock(x, 0, 0, BlockId.GRASS)
            sim.world.setBlock(x, 1, 0, BlockId.OAK_PLANKS)
        }

        // Direct collider check: low half at x in [0.1, 0.4] -> 1.5f; high half at x in [0.6, 0.9] -> 2.0f
        assertEquals(
            1.5f,
            BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.1f, 0.2f, 0.4f, 0.8f, westState)!!,
            0.001f,
        )
        assertEquals(
            2.0f,
            BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.6f, 0.2f, 0.9f, 0.8f, westState)!!,
            0.001f,
        )
        assertFalse(BlockMechanics.blockIntersectsAabb(BlockId.WOOD_STAIRS, 0, 1, 0, 0.1f, 1.5f, 0.2f, 0.4f, 2.5f, 0.8f, westState))
        assertTrue(BlockMechanics.blockIntersectsAabb(BlockId.WOOD_STAIRS, 0, 1, 0, 0.6f, 1.5f, 0.2f, 0.9f, 2.5f, 0.8f, westState))

        // Walk UP eastward (+X) from x=-1.0 to landing around x=+2.5
        sim.playerX = -1.0f
        sim.playerY = 1.0f
        sim.playerZ = 0.5f
        sim.yaw = 90f // forward is +X
        sim.onGround = true
        sim.autoJump = false
        sim.input.isSneaking = false
        sim.input.moveY = 1f
        var sawMidUp = false
        repeat(40) {
            sim.physicsSystem.updatePlayerPhysics(0.02f)
            if (sim.playerY in 1.45f..1.55f) sawMidUp = true
        }
        assertTrue("Expected mid-tread ascent on FACING_WEST stairs", sawMidUp)
        assertEquals("Expected top landing on FACING_WEST stairs", 2.0f, sim.playerY, 0.02f)

        // Walk DOWN westward (-X) back to y=1.0
        sim.input.moveY = -1f
        var sawMidDown = false
        repeat(60) {
            sim.physicsSystem.updatePlayerPhysics(0.02f)
            if (sim.playerY in 1.45f..1.55f) sawMidDown = true
        }
        assertTrue("Expected mid-tread descent on FACING_WEST stairs", sawMidDown)
        assertEquals("Expected ground level after descending FACING_WEST stairs", 1.0f, sim.playerY, 0.02f)

        // 2. Test FACING_NORTH (-Z lower open step, +Z upper riser 0.5..1.0)
        val northState = BlockOrientation.withFacing(0, BlockOrientation.FACING_NORTH)
        assertEquals(
            1.5f,
            BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 0.1f, 0.8f, 0.4f, northState)!!,
            0.001f,
        )
        assertEquals(
            2.0f,
            BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.2f, 0.6f, 0.8f, 0.9f, northState)!!,
            0.001f,
        )

        // 3. Test FACING_EAST (+X lower open step, -X upper riser 0.0..0.5)
        val eastState = BlockOrientation.withFacing(0, BlockOrientation.FACING_EAST)
        assertEquals(
            1.5f,
            BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.6f, 0.2f, 0.9f, 0.8f, eastState)!!,
            0.001f,
        )
        assertEquals(
            2.0f,
            BlockMechanics.blockSupportTopAt(BlockId.WOOD_STAIRS, 0, 1, 0, 0.1f, 0.2f, 0.4f, 0.8f, eastState)!!,
            0.001f,
        )
    }

    @Test
    fun `door and lever toggling preserve facing bits`() {
        val sim = newSim()
        clearPlatform(sim)

        // Place WOOD_DOOR while facing East (+X) -> FACING_WEST
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        sim.yaw = 90f
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(BlockId.WOOD_DOOR.toInt() and 0xFF, 2)
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, RaycastHit(2, 0, 0, 0, 1, 0, 2.0f))

        assertEquals(BlockId.WOOD_DOOR, sim.world.getBlock(2, 1, 0))
        val doorInitial = sim.world.getBlockState(2, 1, 0)
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(doorInitial))
        assertEquals(0, doorInitial and 1)

        // Toggle door open and closed -> facing must stay FACING_WEST
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, RaycastHit(2, 1, 0, -1, 0, 0, 1.5f))
        val doorOpen = sim.world.getBlockState(2, 1, 0)
        assertEquals(1, doorOpen and 1)
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(doorOpen))

        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, RaycastHit(2, 1, 0, -1, 0, 0, 1.5f))
        val doorClosed = sim.world.getBlockState(2, 1, 0)
        assertEquals(0, doorClosed and 1)
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(doorClosed))

        // Place LEVER while facing South (+Z) -> FACING_NORTH
        sim.yaw = 180f
        sim.slots[0] = InventorySlot(BlockId.LEVER.toInt() and 0xFF, 2)
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 0f, 0f, 1f, RaycastHit(0, 0, 2, 0, 1, 0, 2.0f))

        assertEquals(BlockId.LEVER, sim.world.getBlock(0, 1, 2))
        val leverInitial = sim.world.getBlockState(0, 1, 2)
        assertEquals(BlockOrientation.FACING_NORTH, BlockOrientation.facingFromState(leverInitial))
        assertEquals(0, leverInitial and 1)

        // Flip lever ON -> facing stays FACING_NORTH
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 0f, 0f, 1f, RaycastHit(0, 1, 2, 0, 0, -1, 1.5f))
        val leverOn = sim.world.getBlockState(0, 1, 2)
        assertEquals(1, leverOn and 1)
        assertEquals(BlockOrientation.FACING_NORTH, BlockOrientation.facingFromState(leverOn))
    }

    @Test
    fun `wall mounted painting on rotated wall preserves variant on break and meshes with outward normal`() {
        val sim = newSim()
        clearPlatform(sim)

        // Build a wall at x=3, y=1..2, z=0; place painting on its -X face (normal -1, 0, 0 -> FACING_WEST)
        sim.world.setBlock(3, 1, 0, BlockId.STONE)
        sim.world.setBlock(3, 2, 0, BlockId.STONE)
        val paintingVariant = 7
        val paintingItemId = ItemId.PAINTING_POOL_START + paintingVariant
        sim.playerX = 0.5f; sim.playerY = 1.0f; sim.playerZ = 0.5f
        sim.yaw = 90f
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(paintingItemId, 1)

        val wallHit = RaycastHit(3, 1, 0, -1, 0, 0, 2.5f)
        sim.worldInteractionSystem.handlePlaceOrUse(0.5f, 2.5f, 0.5f, 1f, 0f, 0f, wallHit)

        assertEquals(BlockId.PAINTING, sim.world.getBlock(2, 1, 0))
        val packed = GrowthNode.packCoord(2, 1, 0)
        val state = sim.blockStates[packed] ?: 0
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(state))
        assertEquals(paintingVariant, BlockOrientation.paintingVariant(state))
        assertEquals(state, sim.world.getBlockState(2, 1, 0))

        // Verify VoxelMesher emits painting geometry flush against the +X wall (x near 2.94) facing -X
        val chunkMesh = VoxelMesher.buildChunkMesh(
            sim.world,
            WorldGrid.worldToChunkX(2),
            WorldGrid.worldToChunkY(1),
            WorldGrid.worldToChunkZ(0),
        )
        assertTrue(chunkMesh.opaqueVertexCount > 0)
        val buf = chunkMesh.opaqueBuffer!!
        var foundWestFacingPaintingVert = false
        for (v in 0 until chunkMesh.opaqueVertexCount) {
            val base = v * VoxelMesher.FLOATS_PER_VERTEX
            val vx = buf.get(base)
            val vy = buf.get(base + 1)
            val vz = buf.get(base + 2)
            val nx = buf.get(base + 3)
            if (vx in 2.85f..2.98f && vy in 1.0f..2.0f && vz in 0.0f..1.0f && abs(nx - (-1f)) < 0.01f) {
                foundWestFacingPaintingVert = true
                break
            }
        }
        assertTrue("Expected west-facing painting front quad near x=2.94 with normal (-1,0,0)", foundWestFacingPaintingVert)

        // Breaking the rotated painting must drop the exact matching painting item ID
        sim.drops.clear()
        sim.worldInteractionSystem.finishBreakBlock(2, 1, 0, BlockId.PAINTING)
        assertTrue(
            "Expected break drop for painting itemId=$paintingItemId (variant $paintingVariant)",
            sim.drops.any { it.itemId == paintingItemId },
        )
        assertNotNull(ItemRegistry.get(paintingItemId))
    }

    @Test
    fun `voxel mesher rotates stairs doors signs levers ladders and chests cleanly`() {
        val world = WorldGrid()
        world.clear()
        val states = HashMap<Int, Int>()
        world.blockStateLookup = { x, y, z -> states[GrowthNode.packCoord(x, y, z)] ?: 0 }

        // Place each oriented block with non-default facing in the same chunk
        world.setBlock(1, 1, 1, BlockId.CHEST)
        states[GrowthNode.packCoord(1, 1, 1)] = BlockOrientation.withFacing(0, BlockOrientation.FACING_EAST)

        world.setBlock(3, 1, 1, BlockId.WOOD_STAIRS)
        states[GrowthNode.packCoord(3, 1, 1)] = BlockOrientation.withFacing(0, BlockOrientation.FACING_WEST)

        world.setBlock(5, 1, 1, BlockId.WOOD_DOOR)
        states[GrowthNode.packCoord(5, 1, 1)] = BlockOrientation.withFacing(1, BlockOrientation.FACING_NORTH) // open + north

        world.setBlock(7, 1, 1, BlockId.SIGN)
        states[GrowthNode.packCoord(7, 1, 1)] = BlockOrientation.withFacing(0, BlockOrientation.FACING_EAST)

        world.setBlock(9, 1, 1, BlockId.LEVER)
        states[GrowthNode.packCoord(9, 1, 1)] = BlockOrientation.withFacing(1, BlockOrientation.FACING_WEST)

        world.setBlock(11, 1, 1, BlockId.LADDER)
        states[GrowthNode.packCoord(11, 1, 1)] = BlockOrientation.withFacing(0, BlockOrientation.FACING_NORTH)

        val mesh = VoxelMesher.buildChunkMesh(
            world,
            WorldGrid.worldToChunkX(1),
            WorldGrid.worldToChunkY(1),
            WorldGrid.worldToChunkZ(1),
        )
        assertTrue("Expected opaque vertices for oriented shapes", mesh.opaqueVertexCount > 100)
        val buf = mesh.opaqueBuffer!!

        // Verify FACING_WEST stair at (3, 1, 1) puts upper riser (y=2.0) on x in [3.5, 4.0], NOT [3.0, 3.45]
        var hasHighStepEastHalf = false
        var hasHighStepWestHalf = false
        for (v in 0 until mesh.opaqueVertexCount) {
            val base = v * VoxelMesher.FLOATS_PER_VERTEX
            val vx = buf.get(base)
            val vy = buf.get(base + 1)
            val vz = buf.get(base + 2)
            if (vx in 3.0f..4.0f && vz in 1.0f..2.0f && vy > 1.95f) {
                if (vx >= 3.49f) hasHighStepEastHalf = true
                if (vx <= 3.45f) hasHighStepWestHalf = true
            }
        }
        assertTrue("FACING_WEST stair upper riser must cover x in [3.5..4.0]", hasHighStepEastHalf)
        assertFalse("FACING_WEST stair must leave x in [3.0..3.45] open above y=1.5", hasHighStepWestHalf)
    }

    @Test
    fun `backup codec preserves packed orientation block states across round trip`() {
        val world = WorldGrid().apply { generateStarterIsland(BlockId.GRASS, WorldMode.FORGIVING) }
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val chestCoord = GrowthNode.packCoord(1, 1, 1)
        val stairCoord = GrowthNode.packCoord(2, 1, 1)
        val doorCoord = GrowthNode.packCoord(3, 1, 1)
        val paintingCoord = GrowthNode.packCoord(4, 1, 1)

        val chestState = BlockOrientation.withFacing(0, BlockOrientation.FACING_WEST)
        val stairState = BlockOrientation.withFacing(0, BlockOrientation.FACING_NORTH)
        val doorState = BlockOrientation.withFacing(1, BlockOrientation.FACING_EAST)
        val paintingState = BlockOrientation.encodePaintingState(9, BlockOrientation.FACING_WEST)

        val snap = SaveSnapshot(
            meta = WorldMetaData(),
            chunks = Array(WorldGrid.TOTAL_CHUNKS) { i -> world.chunks[i].copyOf() },
            slots = slots,
            bossProgress = emptyList(),
            blockStates = listOf(
                BlockStateSave(chestCoord, chestState),
                BlockStateSave(stairCoord, stairState),
                BlockStateSave(doorCoord, doorState),
                BlockStateSave(paintingCoord, paintingState),
            ),
        )

        val bytes = WorldBackupCodec.encode(snap)
        val decoded = WorldBackupCodec.decode(bytes)
        val restored = decoded.payload.blockStates.associate { it.packedCoord to it.state }

        assertEquals(chestState, restored[chestCoord])
        assertEquals(stairState, restored[stairCoord])
        assertEquals(doorState, restored[doorCoord])
        assertEquals(paintingState, restored[paintingCoord])
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(restored[paintingCoord]!!))
        assertEquals(9, BlockOrientation.paintingVariant(restored[paintingCoord]!!))
    }
}
