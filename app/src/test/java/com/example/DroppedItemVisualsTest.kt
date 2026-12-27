package com.example

import com.example.game.core.BlockId
import com.example.game.core.CddaBlockDestructionRules
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.CddaLootTables
import com.example.game.core.ContentScope
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.UrbanDistrict
import com.example.game.render.CddaItemMeshes
import com.example.game.render.DynamicVoxelBatch
import com.example.game.render.ProceduralAtlasGenerator
import com.example.game.render.ScavengerItemMeshes
import com.example.game.render.ViewmodelBuilder
import com.example.game.render.VoxelMesher
import com.example.game.render.VoxelShaders
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DroppedItemVisualsTest {

    @Test
    fun `world vertex shader transforms local entity positions and normals with uModel`() {
        val vs = VoxelShaders.WORLD_VERT
        assertTrue("WORLD_VERT must declare uniform mat4 uModel", vs.contains("uniform mat4 uModel;"))
        assertTrue(
            "WORLD_VERT must compute worldPos from uModel * vec4(aPos, 1.0)",
            vs.contains("uModel * vec4(aPos, 1.0)"),
        )
        assertTrue(
            "WORLD_VERT must compute camera distance from worldPos instead of raw local aPos",
            vs.contains("uCamPos - worldPos"),
        )
        assertTrue(
            "WORLD_VERT must assign vWorldPos from transformed worldPos",
            vs.contains("vWorldPos = worldPos;"),
        )
        assertTrue(
            "WORLD_VERT must transform normals by mat3(uModel)",
            vs.contains("mat3(uModel) * aNormal"),
        )
    }

    @Test
    fun `every cdda item has a dedicated item-specific 3D mesh with zero generic fallback`() {
        val batchNoHand = DynamicVoxelBatch(1536)
        val batchWithHand = DynamicVoxelBatch(1536)
        var checked = 0

        for (id in 1..600) {
            val def = ItemRegistry.get(id) ?: continue
            if (def.scope != ContentScope.CDDA) continue

            val hasDedicatedVisual =
                ScavengerItemMeshes.isScavengerItem(id) ||
                    CddaItemMeshes.hasCustomMesh(id) ||
                    def.placeBlockId != BlockId.AIR
            assertTrue(
                "CDDA item '${def.name}' ($id) must have a dedicated 3D mesh or block visual (never fallback gem/knight armor)",
                hasDedicatedVisual,
            )

            ViewmodelBuilder.buildHeldItem(batchNoHand, def, 0f, includeHand = false)
            ViewmodelBuilder.buildHeldItem(batchWithHand, def, 0f, includeHand = true)

            assertTrue("CDDA item '${def.name}' ($id) emitted too few vertices: ${batchNoHand.vertexCount}", batchNoHand.vertexCount >= 36)
            assertTrue(
                "CDDA item '${def.name}' ($id) exceeded dropped-item batch capacity (1024): ${batchNoHand.vertexCount}",
                batchNoHand.vertexCount < 1024,
            )
            assertTrue(
                "CDDA item '${def.name}' ($id) exceeded first-person batch capacity (1536): ${batchWithHand.vertexCount}",
                batchWithHand.vertexCount < 1500,
            )
            checked++
        }

        assertTrue("Expected at least 100 CDDA items, checked $checked", checked >= 100)
    }

    @Test
    fun `all items dropped from destruction deconstruction lockpicking and hacking render valid painted tiles`() {
        val droppedIds = LinkedHashSet<Int>()
        val rng = Random(42)

        // 1. Destruction (smashed) & Deconstruction (dismantle) across all block IDs
        for (rawId in 1..255) {
            val bid = rawId.toByte()
            CddaBlockDestructionRules.smashedSalvageDropsFor(bid, rng).forEach { droppedIds.add(it.itemId) }
            CddaLootTables.dismantleDropsFor(bid, rng).forEach { droppedIds.add(it.itemId) }
        }

        // 2. Furniture blueprints (both clean deconstruct & brute-force smashed drops)
        for (bp in CddaFurnitureCatalog.BLUEPRINTS) {
            bp.deconstructDrops.forEach { droppedIds.add(it.itemId) }
            bp.smashedDrops.forEach { droppedIds.add(it.itemId) }
        }

        // 3. Containers, Lockpicking, Safecracking & Terminal Hacking across all districts
        val containers = listOf(
            BlockId.SUPPLY_CRATE,
            BlockId.METAL_LOCKER,
            BlockId.STORE_SHELF,
            BlockId.TOOL_BIN,
            BlockId.SECURITY_SAFE,
            BlockId.COMPUTER_TERMINAL,
        )
        for (container in containers) {
            for (district in UrbanDistrict.entries) {
                repeat(40) {
                    CddaLootTables.rollLoot(container, district, rng).forEach { droppedIds.add(it.itemId) }
                }
            }
        }

        assertTrue("Expected broad set of dropped item IDs, got ${droppedIds.size}", droppedIds.size >= 40)

        val atlasW = ProceduralAtlasGenerator.ATLAS_WIDTH
        val atlasH = ProceduralAtlasGenerator.ATLAS_HEIGHT
        val pixels = ProceduralAtlasGenerator.generatePixels()
        val batch = DynamicVoxelBatch(1024)

        for (itemId in droppedIds) {
            val def = ItemRegistry.get(itemId)
            assertTrue("Dropped itemId $itemId must be registered in ItemRegistry", def != null)
            def!!
            ViewmodelBuilder.buildHeldItem(batch, def, 0.1f, includeHand = false)
            assertTrue("Dropped item '${def.name}' ($itemId) must emit 3D vertices", batch.vertexCount >= 36)

            val buf = batch.upload()
            val stride = VoxelMesher.FLOATS_PER_VERTEX
            var opaqueSamples = 0
            var v = 0
            while (v + 5 < batch.vertexCount) {
                var uMin = 1f
                var uMax = 0f
                var vMin = 1f
                var vMax = 0f
                for (k in 0..5) {
                    val u = buf.get((v + k) * stride + 6)
                    val tv = buf.get((v + k) * stride + 7)
                    assertTrue("UV out of [0,1] for '${def.name}' ($itemId): ($u, $tv)", u in 0f..1f && tv in 0f..1f)
                    if (u < uMin) uMin = u
                    if (u > uMax) uMax = u
                    if (tv < vMin) vMin = tv
                    if (tv > vMax) vMax = tv
                }
                val x0 = (uMin * (atlasW - 1)).toInt().coerceIn(0, atlasW - 1)
                val x1 = (uMax * (atlasW - 1)).toInt().coerceIn(0, atlasW - 1)
                val y0 = (vMin * (atlasH - 1)).toInt().coerceIn(0, atlasH - 1)
                val y1 = (vMax * (atlasH - 1)).toInt().coerceIn(0, atlasH - 1)
                val stepX = maxOf(1, (x1 - x0) / 8)
                val stepY = maxOf(1, (y1 - y0) / 8)
                var py = y0
                while (py <= y1) {
                    var px = x0
                    while (px <= x1) {
                        val argb = pixels[py * atlasW + px]
                        if (((argb ushr 24) and 0xFF) >= 200) opaqueSamples++
                        px += stepX
                    }
                    py += stepY
                }
                v += 6
            }
            assertTrue(
                "Dropped item '${def.name}' ($itemId) must sample opaque painted atlas texels",
                opaqueSamples > 0,
            )
        }
    }

    @Test
    fun `shadowed cdda tools weapons and gear render distinct geometry from generic templates`() {
        fun meshSignature(itemId: Int): FloatArray {
            val def = ItemRegistry.get(itemId)!!
            val batch = DynamicVoxelBatch(1024)
            ViewmodelBuilder.buildHeldItem(batch, def, 0f, includeHand = false)
            val buf = batch.upload()
            val out = FloatArray(buf.remaining())
            buf.get(out)
            return out
        }

        // Crowbar & Wrench must not be shadowed by generic pickaxe
        assertTrue("Crowbar must differ from Iron Pickaxe", !meshSignature(ItemId.CROWBAR).contentEquals(meshSignature(ItemId.IRON_PICKAXE)))
        assertTrue("Wrench must differ from Iron Pickaxe", !meshSignature(ItemId.WRENCH).contentEquals(meshSignature(ItemId.IRON_PICKAXE)))
        // Combat Knife & Pike must not be shadowed by generic sword
        assertTrue("Combat Knife must differ from Iron Sword", !meshSignature(ItemId.COMBAT_KNIFE).contentEquals(meshSignature(ItemId.IRON_SWORD)))
        assertTrue("Pike must differ from Diamond Sword", !meshSignature(ItemId.PIKE).contentEquals(meshSignature(ItemId.DIAMOND_SWORD)))
        // Glowstick must not be shadowed by wooden Torch
        assertTrue("Glowstick must differ from Torch", !meshSignature(ItemId.GLOWSTICK).contentEquals(meshSignature(BlockId.TORCH.toInt() and 0xFF)))
        // Gas Mask must not be shadowed by generic Iron Helmet
        assertTrue("Gas Mask must differ from Iron Helmet", !meshSignature(ItemId.GAS_MASK).contentEquals(meshSignature(ItemId.IRON_HELMET)))
        // Distinct salvage & loot items must not collapse into identical fallback gems
        val distinctIds = listOf(
            ItemId.CIRCUIT_BOARD,
            ItemId.WOOD_PLANK,
            ItemId.REFINED_ALLOY,
            ItemId.CBM_POWER_STORAGE,
            ItemId.BOOK_ELECTRONICS_TEXTBOOK,
            ItemId.MUTAGEN_VIAL,
            ItemId.SERUM_ALPHA,
        )
        for (i in distinctIds.indices) {
            for (j in i + 1 until distinctIds.size) {
                assertTrue(
                    "Items ${distinctIds[i]} and ${distinctIds[j]} must have distinct 3D meshes",
                    !meshSignature(distinctIds[i]).contentEquals(meshSignature(distinctIds[j])),
                )
            }
        }
    }
}
