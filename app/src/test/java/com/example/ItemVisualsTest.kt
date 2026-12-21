package com.example

import com.example.game.core.BlockId
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.TileId
import com.example.game.render.DynamicVoxelBatch
import com.example.game.render.ItemIconAtlas
import com.example.game.render.ProceduralAtlasGenerator
import com.example.game.render.ViewmodelBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemVisualsTest {
    private val materialTiles = listOf(
        TileId.MAT_FORGED_IRON,
        TileId.MAT_BURNISHED_GOLD,
        TileId.MAT_DIAMOND_CRYSTAL,
        TileId.MAT_BRUSHED_COPPER,
        TileId.MAT_VOID_CRYSTAL,
        TileId.MAT_EMERALD_SHEEN,
        TileId.MAT_LEATHER_WRAP,
        TileId.MAT_TURNED_WOOD,
        TileId.MAT_SCULPTED_STONE,
        TileId.MAT_WOVEN_BURLAP,
        TileId.MAT_CEL_SKIN,
        TileId.MAT_TUNIC_CUFF,
        TileId.MAT_DRAGON_SHEEN,
        TileId.MAT_CRIMSON_LACQUER,
    )

    @Test
    fun `item material tiles occupy contiguous slots inside 16x16 atlas`() {
        assertEquals(244, TileId.COUNT)
        assertTrue(TileId.COUNT <= 256)
        assertEquals((230..243).toList(), materialTiles)
        val pixels = ProceduralAtlasGenerator.generatePixels()
        assertEquals(
            ProceduralAtlasGenerator.ATLAS_SIZE * ProceduralAtlasGenerator.ATLAS_SIZE,
            pixels.size,
        )
        for (tid in materialTiles) {
            val tx = (tid % ProceduralAtlasGenerator.GRID) * ProceduralAtlasGenerator.TILE_SIZE
            val ty = (tid / ProceduralAtlasGenerator.GRID) * ProceduralAtlasGenerator.TILE_SIZE
            var opaque = 0
            val distinct = HashSet<Int>()
            for (y in 0 until ProceduralAtlasGenerator.TILE_SIZE) {
                for (x in 0 until ProceduralAtlasGenerator.TILE_SIZE) {
                    val argb = pixels[(ty + y) * ProceduralAtlasGenerator.ATLAS_SIZE + (tx + x)]
                    if (((argb ushr 24) and 0xFF) >= 240) opaque++
                    distinct.add(argb)
                }
            }
            assertEquals("Tile $tid must be fully opaque 64x64", 4096, opaque)
            assertTrue("Tile $tid must contain painted cel-shaded variation (got ${distinct.size} colors)", distinct.size >= 3)
        }
    }

    @Test
    fun `every registered item produces a non-empty 64x64 atlas icon`() {
        var tested = 0
        for (id in 1..450) {
            val def = ItemRegistry.get(id) ?: continue
            val px = ItemIconAtlas.renderIconPixels(id)
            assertEquals("Icon for ${def.name} ($id) must be 64x64", 64 * 64, px.size)
            val opaque = px.count { ((it ushr 24) and 0xFF) > 120 }
            assertTrue("Icon for ${def.name} ($id) had too few opaque pixels: $opaque", opaque >= 120)
            tested++
        }
        assertTrue("Expected at least 150 registered items, got $tested", tested >= 150)

        // Spot-check that Workbench icon renders distinct side/front pixels from Oak Planks
        val wb = ItemIconAtlas.renderIconPixels(BlockId.CRAFT_TABLE.toInt() and 0xFF)
        val planks = ItemIconAtlas.renderIconPixels(BlockId.OAK_PLANKS.toInt() and 0xFF)
        assertTrue("Workbench icon must visually differ from Oak Planks", !wb.contentEquals(planks))
    }

    @Test
    fun `every registered item emits sculpted 3D geometry with and without gripping hand`() {
        val batchWithHand = DynamicVoxelBatch(1536)
        val batchNoHand = DynamicVoxelBatch(1536)

        // Unarmed hand emits visible forearm + cuff + fingers
        ViewmodelBuilder.buildHeldItem(batchWithHand, null, 0f, includeHand = true)
        ViewmodelBuilder.buildHeldItem(batchNoHand, null, 0f, includeHand = false)
        assertTrue("Unarmed first-person view must emit hand geometry", batchWithHand.vertexCount >= 180)
        assertEquals("Unarmed without hand should be empty", 0, batchNoHand.vertexCount)

        for (id in 1..450) {
            val def = ItemRegistry.get(id) ?: continue
            ViewmodelBuilder.buildHeldItem(batchNoHand, def, 0f, includeHand = false)
            ViewmodelBuilder.buildHeldItem(batchWithHand, def, 0f, includeHand = true)
            assertTrue("Item ${def.name} ($id) emitted empty 3D model", batchNoHand.vertexCount >= 36)
            assertTrue(
                "Item ${def.name} ($id) with hand (${batchWithHand.vertexCount}) must exceed without hand (${batchNoHand.vertexCount})",
                batchWithHand.vertexCount > batchNoHand.vertexCount,
            )
            assertTrue(
                "Item ${def.name} ($id) exceeded viewmodelBatch budget (${batchWithHand.vertexCount})",
                batchWithHand.vertexCount < 1500,
            )
        }

        // Verify iconic items like Workbench, Diamond Sword, Bow, Bucket, and Boss Orb
        for (spotId in listOf(
            BlockId.CRAFT_TABLE.toInt() and 0xFF,
            BlockId.FURNACE.toInt() and 0xFF,
            ItemId.DIAMOND_SWORD,
            ItemId.DIAMOND_PICKAXE,
            ItemId.BOW,
            ItemId.BUCKET_WATER,
            ItemId.ORB_VOID,
            ItemId.RANDOM_SEED_BAG,
        )) {
            val def = ItemRegistry.get(spotId)!!
            ViewmodelBuilder.buildHeldItem(batchWithHand, def, 0.25f, includeHand = true)
            assertTrue("Spot-check ${def.name} should be rich multi-part geometry", batchWithHand.vertexCount >= 216)
        }
    }
}
