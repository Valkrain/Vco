package com.example.game.render

import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.ComposterMechanics
import com.example.game.core.RenderStyle
import com.example.game.core.TileId
import com.example.game.core.WorldGrid

/**
 * Dedicated 3D voxel geometry emitters for non-cubic architectural and utility blocks:
 * Slabs, Stairs, 4-way auto-connecting Fences (+X, -X, +Z, -Z), Torches, Doors, Signs, and Wall Panels.
 */
internal object VoxelShapeMeshers {
    private const val UV_TILE = ProceduralAtlasGenerator.UV_TILE
    private const val UV_TILE_Y = ProceduralAtlasGenerator.UV_TILE_Y
    private const val UV_INSET = ProceduralAtlasGenerator.UV_INSET
    private const val UV_INSET_Y = ProceduralAtlasGenerator.UV_INSET_Y

    private val FACE_LIGHT = floatArrayOf(0.92f, 0.86f, 1.0f, 0.72f, 0.90f, 0.84f)

    /** Bitmask of cardinal fence connections: bit 0 = +X, bit 1 = -X, bit 2 = +Z, bit 3 = -Z. */
    const val CONN_POS_X = 1
    const val CONN_NEG_X = 2
    const val CONN_POS_Z = 4
    const val CONN_NEG_Z = 8

    fun fenceConnectsTo(neighbor: Byte): Boolean =
        neighbor == BlockId.FENCE ||
            neighbor == BlockId.CHAINLINK_FENCE ||
            BlockRegistry.isFullCubeSolid(neighbor)

    fun fenceConnectionMask(world: WorldGrid, wx: Int, wy: Int, wz: Int): Int {
        var mask = 0
        if (fenceConnectsTo(world.getBlock(wx + 1, wy, wz))) mask = mask or CONN_POS_X
        if (fenceConnectsTo(world.getBlock(wx - 1, wy, wz))) mask = mask or CONN_NEG_X
        if (fenceConnectsTo(world.getBlock(wx, wy, wz + 1))) mask = mask or CONN_POS_Z
        if (fenceConnectsTo(world.getBlock(wx, wy, wz - 1))) mask = mask or CONN_NEG_Z
        return mask
    }

    fun emitShape(
        world: WorldGrid,
        wx: Int,
        wy: Int,
        wz: Int,
        def: BlockDef,
        sink: VoxelMesher.QuadSink,
    ) {
        when (def.renderStyle) {
            RenderStyle.SLAB -> emitSlab(wx, wy, wz, def, sink)
            RenderStyle.STAIRS -> emitStairs(world, wx, wy, wz, def, sink)
            RenderStyle.FENCE -> emitFence(world, wx, wy, wz, def, sink)
            RenderStyle.TORCH -> emitTorch(wx, wy, wz, def, sink)
            RenderStyle.DOOR -> emitDoor(world, wx, wy, wz, def, sink)
            RenderStyle.SIGN -> emitSign(world, wx, wy, wz, def, sink)
            RenderStyle.WALL_PANEL -> emitWallPanel(world, wx, wy, wz, def, sink)
            RenderStyle.WIRE -> emitWire(world, wx, wy, wz, def, sink)
            RenderStyle.LEVER -> emitLever(world, wx, wy, wz, def, sink)
            RenderStyle.COMPOSTER -> emitComposter(world, wx, wy, wz, def, sink)
            else -> Unit
        }
    }

    private fun emitSlab(wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        emitBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0f, y0 = 0f, z0 = 0f,
            x1 = 1f, y1 = 0.5f, z1 = 1f,
            topTile = def.topTile, sideTile = def.sideTile, bottomTile = def.bottomTile, frontTile = def.frontTile,
            emissive = def.emissive,
            fullFaceUv = false,
        )
    }

    private fun emitStairs(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val facing = BlockOrientation.facingFromState(world.getBlockState(wx, wy, wz))
        // Bottom full-depth tread
        emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0f, y0 = 0f, z0 = 0f,
            x1 = 1f, y1 = 0.5f, z1 = 1f,
            topTile = def.topTile, sideTile = def.sideTile, bottomTile = def.bottomTile, frontTile = def.frontTile,
            emissive = def.emissive,
            fullFaceUv = false,
            facing = facing,
        )
        // Rear upper step riser (rotated around cell center to match facing)
        emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0f, y0 = 0.5f, z0 = 0f,
            x1 = 1f, y1 = 1f, z1 = 0.5f,
            topTile = def.topTile, sideTile = def.sideTile, bottomTile = def.bottomTile, frontTile = def.frontTile,
            emissive = def.emissive,
            fullFaceUv = false,
            facing = facing,
        )
    }

    private fun emitFence(
        world: WorldGrid,
        wx: Int,
        wy: Int,
        wz: Int,
        def: BlockDef,
        sink: VoxelMesher.QuadSink,
    ) {
        val tile = def.sideTile
        val em = def.emissive

        val mask = fenceConnectionMask(world, wx, wy, wz)
        if (def.id == BlockId.CHAINLINK_FENCE) {
            emitChainlinkFence(wx, wy, wz, def, mask, sink)
            return
        }

        // Central vertical timber post
        emitBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.375f, y0 = 0f, z0 = 0.375f,
            x1 = 0.625f, y1 = 1f, z1 = 0.625f,
            topTile = tile, sideTile = tile, bottomTile = tile, frontTile = tile,
            emissive = em,
            fullFaceUv = false,
        )

        // +X (East) twin horizontal rails
        if ((mask and CONN_POS_X) != 0) {
            emitBox(sink, wx, wy, wz, 0.625f, 0.75f, 0.4375f, 1.0f, 0.9375f, 0.5625f, tile, tile, tile, tile, em, false)
            emitBox(sink, wx, wy, wz, 0.625f, 0.375f, 0.4375f, 1.0f, 0.5625f, 0.5625f, tile, tile, tile, tile, em, false)
        }
        // -X (West) twin horizontal rails
        if ((mask and CONN_NEG_X) != 0) {
            emitBox(sink, wx, wy, wz, 0.0f, 0.75f, 0.4375f, 0.375f, 0.9375f, 0.5625f, tile, tile, tile, tile, em, false)
            emitBox(sink, wx, wy, wz, 0.0f, 0.375f, 0.4375f, 0.375f, 0.5625f, 0.5625f, tile, tile, tile, tile, em, false)
        }
        // +Z (South) twin horizontal rails
        if ((mask and CONN_POS_Z) != 0) {
            emitBox(sink, wx, wy, wz, 0.4375f, 0.75f, 0.625f, 0.5625f, 0.9375f, 1.0f, tile, tile, tile, tile, em, false)
            emitBox(sink, wx, wy, wz, 0.4375f, 0.375f, 0.625f, 0.5625f, 0.5625f, 1.0f, tile, tile, tile, tile, em, false)
        }
        // -Z (North) twin horizontal rails
        if ((mask and CONN_NEG_Z) != 0) {
            emitBox(sink, wx, wy, wz, 0.4375f, 0.75f, 0.0f, 0.5625f, 0.9375f, 0.375f, tile, tile, tile, tile, em, false)
            emitBox(sink, wx, wy, wz, 0.4375f, 0.375f, 0.0f, 0.5625f, 0.5625f, 0.375f, tile, tile, tile, tile, em, false)
        }
    }

    /**
     * Chain-link fence emitter: slim galvanized steel post + continuous top/bottom tubular rails
     * + double-sided diamond-wire mesh panels bridging to each connected cardinal neighbor.
     */
    private fun emitChainlinkFence(
        wx: Int,
        wy: Int,
        wz: Int,
        def: BlockDef,
        mask: Int,
        sink: VoxelMesher.QuadSink,
    ) {
        val postTile = TileId.MAT_WORN_STEEL
        val meshTile = def.sideTile
        val em = def.emissive

        // Slim steel center post (always rendered so isolated ends & corners stay anchored)
        emitBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.4375f, y0 = 0f, z0 = 0.4375f,
            x1 = 0.5625f, y1 = 1f, z1 = 0.5625f,
            topTile = postTile, sideTile = postTile, bottomTile = postTile, frontTile = postTile,
            emissive = em,
            fullFaceUv = false,
        )

        val tx = (meshTile % 16) * UV_TILE
        val ty = (meshTile / 16) * UV_TILE_Y
        val spanU = UV_TILE - 2f * UV_INSET
        val spanV = UV_TILE_Y - 2f * UV_INSET_Y
        val uBase = tx + UV_INSET
        val vBot = ty + UV_INSET_Y + spanV
        val vTop = ty + UV_INSET_Y
        val yBot = wy + 0.0625f
        val yTop = wy + 0.9375f
        val zMid = wz + 0.5f
        val xMid = wx + 0.5f

        fun meshPanelX(x0: Float, x1: Float, u0Norm: Float, u1Norm: Float) {
            val u0 = uBase + u0Norm * spanU
            val u1 = uBase + u1Norm * spanU
            // +Z face
            sink.putQuad(x0, yBot, zMid, x1, yBot, zMid, x1, yTop, zMid, x0, yTop, zMid, 0f, 0f, 1f, u0, vBot, u1, vTop, em, FACE_LIGHT[4])
            // -Z face
            sink.putQuad(x1, yBot, zMid, x0, yBot, zMid, x0, yTop, zMid, x1, yTop, zMid, 0f, 0f, -1f, u0, vBot, u1, vTop, em, FACE_LIGHT[5])
        }

        fun meshPanelZ(z0: Float, z1: Float, u0Norm: Float, u1Norm: Float) {
            val u0 = uBase + u0Norm * spanU
            val u1 = uBase + u1Norm * spanU
            // +X face
            sink.putQuad(xMid, yBot, z1, xMid, yBot, z0, xMid, yTop, z0, xMid, yTop, z1, 1f, 0f, 0f, u0, vBot, u1, vTop, em, FACE_LIGHT[0])
            // -X face
            sink.putQuad(xMid, yBot, z0, xMid, yBot, z1, xMid, yTop, z1, xMid, yTop, z0, -1f, 0f, 0f, u0, vBot, u1, vTop, em, FACE_LIGHT[1])
        }

        // +X (East)
        if ((mask and CONN_POS_X) != 0) {
            emitBox(sink, wx, wy, wz, 0.5625f, 0.90f, 0.46f, 1.0f, 0.98f, 0.54f, postTile, postTile, postTile, postTile, em, false)
            emitBox(sink, wx, wy, wz, 0.5625f, 0.02f, 0.46f, 1.0f, 0.09f, 0.54f, postTile, postTile, postTile, postTile, em, false)
            meshPanelX(wx + 0.5625f, wx + 1.0f, 0.5625f, 1.0f)
        }
        // -X (West)
        if ((mask and CONN_NEG_X) != 0) {
            emitBox(sink, wx, wy, wz, 0.0f, 0.90f, 0.46f, 0.4375f, 0.98f, 0.54f, postTile, postTile, postTile, postTile, em, false)
            emitBox(sink, wx, wy, wz, 0.0f, 0.02f, 0.46f, 0.4375f, 0.09f, 0.54f, postTile, postTile, postTile, postTile, em, false)
            meshPanelX(wx.toFloat(), wx + 0.4375f, 0.0f, 0.4375f)
        }
        // +Z (South)
        if ((mask and CONN_POS_Z) != 0) {
            emitBox(sink, wx, wy, wz, 0.46f, 0.90f, 0.5625f, 0.54f, 0.98f, 1.0f, postTile, postTile, postTile, postTile, em, false)
            emitBox(sink, wx, wy, wz, 0.46f, 0.02f, 0.5625f, 0.54f, 0.09f, 1.0f, postTile, postTile, postTile, postTile, em, false)
            meshPanelZ(wz + 0.5625f, wz + 1.0f, 0.5625f, 1.0f)
        }
        // -Z (North)
        if ((mask and CONN_NEG_Z) != 0) {
            emitBox(sink, wx, wy, wz, 0.46f, 0.90f, 0.0f, 0.54f, 0.98f, 0.4375f, postTile, postTile, postTile, postTile, em, false)
            emitBox(sink, wx, wy, wz, 0.46f, 0.02f, 0.0f, 0.54f, 0.09f, 0.4375f, postTile, postTile, postTile, postTile, em, false)
            meshPanelZ(wz.toFloat(), wz + 0.4375f, 0.0f, 0.4375f)
        }
    }

    private fun emitTorch(wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val topSwatch = if (def.id == BlockId.REDSTONE_TORCH) TileId.CORAL else TileId.SWATCH_GOLD
        emitBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.4375f, y0 = 0f, z0 = 0.4375f,
            x1 = 0.5625f, y1 = 0.625f, z1 = 0.5625f,
            topTile = topSwatch, sideTile = def.sideTile, bottomTile = TileId.OAK_PLANKS, frontTile = def.sideTile,
            emissive = def.emissive,
            fullFaceUv = true,
        )
    }

    private fun emitDoor(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val state = world.getBlockState(wx, wy, wz)
        val isOpen = (state and 1) != 0
        val facing = BlockOrientation.facingFromState(state)
        if (isOpen) {
            // Swung 90 degrees open along its side hinge so the doorway center is passable
            emitRotatedBox(
                sink = sink,
                wx = wx, wy = wy, wz = wz,
                x0 = 0f, y0 = 0f, z0 = 0f,
                x1 = 0.1875f, y1 = 1f, z1 = 1f,
                topTile = def.topTile, sideTile = def.frontTile, bottomTile = def.bottomTile, frontTile = def.topTile,
                emissive = def.emissive,
                fullFaceUv = true,
                facing = facing,
                backTile = def.topTile,
            )
        } else {
            // Thin full-height doorway panel resting flush along the rear edge facing the player
            emitRotatedBox(
                sink = sink,
                wx = wx, wy = wy, wz = wz,
                x0 = 0f, y0 = 0f, z0 = 0f,
                x1 = 1f, y1 = 1f, z1 = 0.1875f,
                topTile = def.topTile, sideTile = def.topTile, bottomTile = def.bottomTile, frontTile = def.frontTile,
                emissive = def.emissive,
                fullFaceUv = true,
                facing = facing,
                backTile = def.frontTile,
            )
        }
    }

    private fun emitSign(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val facing = BlockOrientation.facingFromState(world.getBlockState(wx, wy, wz))
        // Support post
        emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.4375f, y0 = 0f, z0 = 0.4375f,
            x1 = 0.5625f, y1 = 0.50f, z1 = 0.5625f,
            topTile = TileId.OAK_PLANKS, sideTile = TileId.OAK_PLANKS, bottomTile = TileId.OAK_PLANKS, frontTile = TileId.OAK_PLANKS,
            emissive = def.emissive,
            fullFaceUv = false,
            facing = facing,
        )
        // Engraved signboard plaque facing the player
        emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.0625f, y0 = 0.46f, z0 = 0.4375f,
            x1 = 0.9375f, y1 = 0.92f, z1 = 0.5625f,
            topTile = TileId.OAK_PLANKS, sideTile = TileId.OAK_PLANKS, bottomTile = TileId.OAK_PLANKS, frontTile = def.frontTile,
            emissive = def.emissive,
            fullFaceUv = true,
            facing = facing,
            backTile = def.frontTile,
        )
    }

    private fun emitWallPanel(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val state = world.getBlockState(wx, wy, wz)
        val facing = BlockOrientation.facingFromState(state)
        val pad = if (def.id == BlockId.LADDER) 0f else 0.04f
        val y0 = wy + pad
        val y1 = wy + 1f - pad
        val tile = if (def.id == BlockId.PAINTING) {
            TileId.PAINTING_0 + BlockOrientation.paintingVariant(state)
        } else {
            def.frontTile
        }
        val tx = (tile % 16) * UV_TILE
        val ty = (tile / 16) * UV_TILE_Y
        val u0 = tx + UV_INSET
        val v0 = ty + UV_INSET_Y
        val u1 = tx + UV_TILE - UV_INSET
        val v1 = ty + UV_TILE_Y - UV_INSET_Y

        when (facing) {
            BlockOrientation.FACING_WEST -> {
                // Flush against +X wall, facing -X
                val z0 = wz + pad; val z1 = wz + 1f - pad
                val xFront = wx + 1f - 0.0625f; val xBack = wx + 1f - 0.01f
                sink.putQuad(xFront, y0, z0, xFront, y0, z1, xFront, y1, z1, xFront, y1, z0, -1f, 0f, 0f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[1])
                sink.putQuad(xBack, y0, z1, xBack, y0, z0, xBack, y1, z0, xBack, y1, z1, 1f, 0f, 0f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[0])
            }
            BlockOrientation.FACING_NORTH -> {
                // Flush against +Z wall, facing -Z
                val x0 = wx + pad; val x1 = wx + 1f - pad
                val zFront = wz + 1f - 0.0625f; val zBack = wz + 1f - 0.01f
                sink.putQuad(x1, y0, zFront, x0, y0, zFront, x0, y1, zFront, x1, y1, zFront, 0f, 0f, -1f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[5])
                sink.putQuad(x0, y0, zBack, x1, y0, zBack, x1, y1, zBack, x0, y1, zBack, 0f, 0f, 1f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[4])
            }
            BlockOrientation.FACING_EAST -> {
                // Flush against -X wall, facing +X
                val z0 = wz + pad; val z1 = wz + 1f - pad
                val xFront = wx + 0.0625f; val xBack = wx + 0.01f
                sink.putQuad(xFront, y0, z1, xFront, y0, z0, xFront, y1, z0, xFront, y1, z1, 1f, 0f, 0f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[0])
                sink.putQuad(xBack, y0, z0, xBack, y0, z1, xBack, y1, z1, xBack, y1, z0, -1f, 0f, 0f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[1])
            }
            else -> {
                // FACING_SOUTH: flush against -Z wall, facing +Z
                val x0 = wx + pad; val x1 = wx + 1f - pad
                val zFront = wz + 0.0625f; val zBack = wz + 0.01f
                sink.putQuad(x0, y0, zFront, x1, y0, zFront, x1, y1, zFront, x0, y1, zFront, 0f, 0f, 1f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[4])
                sink.putQuad(x1, y0, zBack, x0, y0, zBack, x0, y1, zBack, x1, y1, zBack, 0f, 0f, -1f, u0, v1, u1, v0, def.emissive, FACE_LIGHT[5])
            }
        }
    }

    private fun emitWire(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val powered = world.getBlockState(wx, wy, wz) != 0
        val tile = if (powered) TileId.REDSTONE_WIRE_ON else TileId.REDSTONE_WIRE_OFF
        val em = if (powered) 0.85f else 0.10f
        val tx = (tile % 16) * UV_TILE
        val ty = (tile / 16) * UV_TILE_Y
        val u0 = tx + UV_INSET
        val v0 = ty + UV_INSET_Y
        val u1 = tx + UV_TILE - UV_INSET
        val v1 = ty + UV_TILE_Y - UV_INSET_Y
        val y = wy + 0.03f
        sink.putQuad(
            wx.toFloat(), y, wz + 1f,
            wx + 1f, y, wz + 1f,
            wx + 1f, y, wz.toFloat(),
            wx.toFloat(), y, wz.toFloat(),
            0f, 1f, 0f,
            u0, v1, u1, v0,
            em, FACE_LIGHT[2],
        )
    }

    private fun emitLever(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val state = world.getBlockState(wx, wy, wz)
        val on = (state and 1) != 0
        val facing = BlockOrientation.facingFromState(state)
        // Cobble mounting plate
        emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.28f, y0 = 0f, z0 = 0.28f,
            x1 = 0.72f, y1 = 0.18f, z1 = 0.72f,
            topTile = TileId.COBBLE, sideTile = TileId.STONE, bottomTile = TileId.STONE, frontTile = TileId.STONE,
            emissive = 0f,
            fullFaceUv = false,
            facing = facing,
        )
        // Handle leaning away when OFF, toward player with red glow when ON
        val hz0 = if (on) 0.56f else 0.30f
        val hz1 = if (on) 0.70f else 0.44f
        val tipTile = if (on) TileId.CORAL else TileId.OAK_PLANKS
        emitRotatedBox(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = 0.44f, y0 = 0.18f, z0 = hz0,
            x1 = 0.56f, y1 = 0.68f, z1 = hz1,
            topTile = tipTile, sideTile = TileId.OAK_PLANKS, bottomTile = TileId.OAK_PLANKS, frontTile = TileId.OAK_PLANKS,
            emissive = if (on) 0.65f else def.emissive,
            fullFaceUv = false,
            facing = facing,
        )
    }

    private fun emitComposter(world: WorldGrid, wx: Int, wy: Int, wz: Int, def: BlockDef, sink: VoxelMesher.QuadSink) {
        val t = 0.125f
        val side = def.sideTile
        val rim = TileId.OAK_PLANKS
        val em = def.emissive

        // Solid wooden base floor
        emitBox(sink, wx, wy, wz, 0f, 0f, 0f, 1f, t, 1f, rim, side, rim, side, em, false)
        // Four open-top slatted bin walls (North, South, West, East)
        emitBox(sink, wx, wy, wz, 0f, t, 0f, 1f, 1f, t, rim, side, rim, side, em, false)
        emitBox(sink, wx, wy, wz, 0f, t, 1f - t, 1f, 1f, 1f, rim, side, rim, side, em, false)
        emitBox(sink, wx, wy, wz, 0f, t, t, t, 1f, 1f - t, rim, side, rim, side, em, false)
        emitBox(sink, wx, wy, wz, 1f - t, t, t, 1f, 1f, 1f - t, rim, side, rim, side, em, false)

        // Dynamic organic fill layer rising inside the hollow bin
        val state = world.getBlockState(wx, wy, wz)
        val fillPercent = ComposterMechanics.fillPercentOf(state)
        val stage = ComposterMechanics.stageOf(state)
        if (fillPercent > 0 || stage == ComposterMechanics.STAGE_READY) {
            val isReady = stage == ComposterMechanics.STAGE_READY
            val isComposting = stage == ComposterMechanics.STAGE_COMPOSTING
            val topY = if (isReady) {
                0.92f
            } else {
                0.18f + (fillPercent / ComposterMechanics.MAX_FILL.toFloat()) * 0.70f
            }
            val fillTile = if (isReady) TileId.DIRT else TileId.COMPOSTER_FILL
            val fillEmissive = when {
                isReady -> 0.10f
                isComposting -> 0.14f
                else -> 0f
            }
            emitBox(
                sink = sink,
                wx = wx, wy = wy, wz = wz,
                x0 = t, y0 = t, z0 = t,
                x1 = 1f - t, y1 = topY, z1 = 1f - t,
                topTile = fillTile, sideTile = fillTile, bottomTile = fillTile, frontTile = fillTile,
                emissive = fillEmissive,
                fullFaceUv = false,
            )
        }
    }

    private fun emitRotatedBox(
        sink: VoxelMesher.QuadSink,
        wx: Int,
        wy: Int,
        wz: Int,
        x0: Float,
        y0: Float,
        z0: Float,
        x1: Float,
        y1: Float,
        z1: Float,
        topTile: Int,
        sideTile: Int,
        bottomTile: Int,
        frontTile: Int,
        emissive: Float,
        fullFaceUv: Boolean,
        facing: Int,
        backTile: Int = sideTile,
    ) {
        val rx0: Float
        val rx1: Float
        val rz0: Float
        val rz1: Float
        val tilePx: Int
        val tileNx: Int
        val tilePz: Int
        val tileNz: Int
        when (facing and 0x3) {
            BlockOrientation.FACING_WEST -> {
                rx0 = 1f - z1; rx1 = 1f - z0
                rz0 = x0; rz1 = x1
                tileNx = frontTile; tilePx = backTile
                tilePz = sideTile; tileNz = sideTile
            }
            BlockOrientation.FACING_NORTH -> {
                rx0 = 1f - x1; rx1 = 1f - x0
                rz0 = 1f - z1; rz1 = 1f - z0
                tileNz = frontTile; tilePz = backTile
                tilePx = sideTile; tileNx = sideTile
            }
            BlockOrientation.FACING_EAST -> {
                rx0 = z0; rx1 = z1
                rz0 = 1f - x1; rz1 = 1f - x0
                tilePx = frontTile; tileNx = backTile
                tilePz = sideTile; tileNz = sideTile
            }
            else -> {
                rx0 = x0; rx1 = x1
                rz0 = z0; rz1 = z1
                tilePz = frontTile; tileNz = backTile
                tilePx = sideTile; tileNx = sideTile
            }
        }
        emitBoxFaces(
            sink = sink,
            wx = wx, wy = wy, wz = wz,
            x0 = rx0, y0 = y0, z0 = rz0,
            x1 = rx1, y1 = y1, z1 = rz1,
            topTile = topTile, bottomTile = bottomTile,
            tilePx = tilePx, tileNx = tileNx, tilePz = tilePz, tileNz = tileNz,
            emissive = emissive,
            fullFaceUv = fullFaceUv,
        )
    }

    private fun emitBox(
        sink: VoxelMesher.QuadSink,
        wx: Int,
        wy: Int,
        wz: Int,
        x0: Float,
        y0: Float,
        z0: Float,
        x1: Float,
        y1: Float,
        z1: Float,
        topTile: Int,
        sideTile: Int,
        bottomTile: Int,
        frontTile: Int,
        emissive: Float,
        fullFaceUv: Boolean,
        backTile: Int = sideTile,
    ) = emitBoxFaces(
        sink = sink,
        wx = wx, wy = wy, wz = wz,
        x0 = x0, y0 = y0, z0 = z0,
        x1 = x1, y1 = y1, z1 = z1,
        topTile = topTile, bottomTile = bottomTile,
        tilePx = sideTile, tileNx = sideTile, tilePz = frontTile, tileNz = backTile,
        emissive = emissive,
        fullFaceUv = fullFaceUv,
    )

    private fun emitBoxFaces(
        sink: VoxelMesher.QuadSink,
        wx: Int,
        wy: Int,
        wz: Int,
        x0: Float,
        y0: Float,
        z0: Float,
        x1: Float,
        y1: Float,
        z1: Float,
        topTile: Int,
        bottomTile: Int,
        tilePx: Int,
        tileNx: Int,
        tilePz: Int,
        tileNz: Int,
        emissive: Float,
        fullFaceUv: Boolean,
    ) {
        val bx0 = wx + x0
        val by0 = wy + y0
        val bz0 = wz + z0
        val bx1 = wx + x1
        val by1 = wy + y1
        val bz1 = wz + z1

        fun uvRect(tile: Int, uStart: Float, uEnd: Float, vStart: Float, vEnd: Float): FloatArray {
            val tx = (tile % 16) * UV_TILE
            val ty = (tile / 16) * UV_TILE_Y
            val span = UV_TILE - 2f * UV_INSET
            val spanY = UV_TILE_Y - 2f * UV_INSET_Y
            val us = if (fullFaceUv) 0f else uStart
            val ue = if (fullFaceUv) 1f else uEnd
            val vs = if (fullFaceUv) 0f else vStart
            val ve = if (fullFaceUv) 1f else vEnd
            return floatArrayOf(
                tx + UV_INSET + us * span,
                ty + UV_INSET_Y + (1f - vs) * spanY, // bottom V
                tx + UV_INSET + ue * span,
                ty + UV_INSET_Y + (1f - ve) * spanY, // top V
            )
        }

        // +X (East)
        val uPx = uvRect(tilePx, z0, z1, y0, y1)
        sink.putQuad(bx1, by0, bz1, bx1, by0, bz0, bx1, by1, bz0, bx1, by1, bz1, 1f, 0f, 0f, uPx[0], uPx[1], uPx[2], uPx[3], emissive, FACE_LIGHT[0])
        // -X (West)
        val uNx = uvRect(tileNx, z0, z1, y0, y1)
        sink.putQuad(bx0, by0, bz0, bx0, by0, bz1, bx0, by1, bz1, bx0, by1, bz0, -1f, 0f, 0f, uNx[0], uNx[1], uNx[2], uNx[3], emissive, FACE_LIGHT[1])
        // +Y (Top)
        val uPy = uvRect(topTile, x0, x1, z0, z1)
        sink.putQuad(bx0, by1, bz1, bx1, by1, bz1, bx1, by1, bz0, bx0, by1, bz0, 0f, 1f, 0f, uPy[0], uPy[1], uPy[2], uPy[3], emissive, FACE_LIGHT[2])
        // -Y (Bottom)
        val uNy = uvRect(bottomTile, x0, x1, z0, z1)
        sink.putQuad(bx0, by0, bz0, bx1, by0, bz0, bx1, by0, bz1, bx0, by0, bz1, 0f, -1f, 0f, uNy[0], uNy[1], uNy[2], uNy[3], emissive, FACE_LIGHT[3])
        // +Z (South/Front)
        val uPz = uvRect(tilePz, x0, x1, y0, y1)
        sink.putQuad(bx0, by0, bz1, bx1, by0, bz1, bx1, by1, bz1, bx0, by1, bz1, 0f, 0f, 1f, uPz[0], uPz[1], uPz[2], uPz[3], emissive, FACE_LIGHT[4])
        // -Z (North/Back)
        val uNz = uvRect(tileNz, x0, x1, y0, y1)
        sink.putQuad(bx1, by0, bz0, bx0, by0, bz0, bx0, by1, bz0, bx1, by1, bz0, 0f, 0f, -1f, uNz[0], uNz[1], uNz[2], uNz[3], emissive, FACE_LIGHT[5])
    }
}
