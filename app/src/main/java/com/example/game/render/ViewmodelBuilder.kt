package com.example.game.render

import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.core.RenderStyle
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType

/**
 * Builds sculpted, multi-part 3D voxel viewmodels for every held item, third-person player
 * weapon/tool, and dropped world loot entity.
 *
 * When [includeHand] is true (first-person view), adds an articulated cel-shaded forearm,
 * royal-blue gold-trimmed tunic cuff, palm, and wrapped fingers tailored to the item's grip.
 * Pure geometry emitter over [DynamicVoxelBatch] with zero GL dependencies.
 */
object ViewmodelBuilder {
    internal enum class GripStyle { UNARMED, SHAFT, BOW, BLOCK, PALM, GUN }

    fun buildHeldItem(
        batch: DynamicVoxelBatch,
        heldDef: ItemDef?,
        enchantGlow: Float = 0f,
        includeHand: Boolean = true,
        skyLight: Float = 1f,
        blockLight: Float = 0f,
        flashlightOn: Boolean = false,
    ) {
        batch.reset()
        batch.setLight(skyLight, blockLight)
        val grip = when {
            heldDef == null -> GripStyle.UNARMED
            heldDef.id in ItemId.PAINTING_POOL_START until (ItemId.PAINTING_POOL_START + ItemId.PAINTING_POOL_COUNT) -> {
                val tile = TileId.PAINTING_0 + (heldDef.id - ItemId.PAINTING_POOL_START)
                batch.addBox(0f, 0.04f, 0f, 0.40f, 0.40f, 0.055f, tile, tile, tile, emissive = enchantGlow * 0.4f)
                GripStyle.BLOCK
            }
            ScavengerItemMeshes.isScavengerItem(heldDef.id) -> {
                ScavengerItemMeshes.draw(batch, heldDef, enchantGlow, flashlightOn)
                when {
                    ScavengerItemMeshes.isFirearm(heldDef.id) ||
                        heldDef.id == ItemId.FLASHLIGHT ||
                        heldDef.id == ItemId.WELDING_TORCH -> GripStyle.GUN
                    heldDef.id == ItemId.CROWBAR ||
                        heldDef.id == ItemId.REINFORCED_CROWBAR ||
                        heldDef.id == ItemId.WRENCH ||
                        heldDef.id == ItemId.COMBAT_KNIFE ||
                        heldDef.id == ItemId.SPEAR ||
                        heldDef.id == ItemId.CAMP_FLARE ||
                        heldDef.id == ItemId.IMPROVISED_LOCKPICK ||
                        heldDef.id == ItemId.STONE_KNIFE ||
                        heldDef.id == ItemId.PRIMITIVE_PRYBAR ||
                        heldDef.id == ItemId.STONE_HAMMER -> GripStyle.SHAFT
                    else -> GripStyle.PALM
                }
            }
            CddaItemMeshes.hasCustomMesh(heldDef.id) -> {
                CddaItemMeshes.draw(batch, heldDef, enchantGlow)
                CddaItemMeshes.preferredGrip(heldDef.id)
            }
            heldDef.placeBlockId != BlockId.AIR -> {
                val bd = BlockRegistry.get(heldDef.placeBlockId)
                drawHeldBlock(batch, bd)
                if (bd.renderStyle == RenderStyle.TORCH || bd.renderStyle == RenderStyle.LEVER) {
                    GripStyle.SHAFT
                } else {
                    GripStyle.BLOCK
                }
            }
            heldDef.toolType == ToolType.PICKAXE -> {
                drawPickaxe(batch, heldDef.toolTier, enchantGlow)
                GripStyle.SHAFT
            }
            heldDef.toolType == ToolType.AXE -> {
                drawAxe(batch, heldDef.toolTier, enchantGlow)
                GripStyle.SHAFT
            }
            heldDef.toolType == ToolType.SHOVEL -> {
                drawShovel(batch, heldDef.toolTier, enchantGlow)
                GripStyle.SHAFT
            }
            heldDef.toolType == ToolType.SWORD -> {
                drawSword(batch, heldDef.toolTier, enchantGlow)
                GripStyle.SHAFT
            }
            heldDef.toolType == ToolType.SHEARS -> {
                ViewmodelItemMeshes.drawShears(batch, enchantGlow)
                GripStyle.SHAFT
            }
            heldDef.toolType == ToolType.HOE -> {
                drawHoe(batch, heldDef.toolTier, enchantGlow)
                GripStyle.SHAFT
            }
            heldDef.id == ItemId.BOW -> {
                ViewmodelItemMeshes.drawBow(batch, enchantGlow)
                GripStyle.BOW
            }
            heldDef.id == ItemId.FLINT_AND_STEEL -> {
                ViewmodelItemMeshes.drawFlintAndSteel(batch, enchantGlow)
                GripStyle.PALM
            }
            heldDef.id == ItemId.COMPASS -> {
                ViewmodelItemMeshes.drawCompass(batch)
                GripStyle.PALM
            }
            heldDef.id == ItemId.FISHING_ROD -> {
                ViewmodelItemMeshes.drawFishingRod(batch)
                GripStyle.SHAFT
            }
            heldDef.armorSlot != null -> {
                ViewmodelItemMeshes.drawArmorPiece(batch, heldDef, enchantGlow)
                GripStyle.PALM
            }
            else -> {
                ViewmodelItemMeshes.drawNonBlockItem(batch, heldDef, enchantGlow)
                if (heldDef.id == ItemId.ARROW || heldDef.id == ItemId.STICK) GripStyle.SHAFT else GripStyle.PALM
            }
        }
        if (includeHand) {
            drawGrippingHand(batch, grip)
        }
    }

    private fun drawHeldBlock(batch: DynamicVoxelBatch, bd: BlockDef) {
        val em = bd.emissive * 0.6f
        when (bd.renderStyle) {
            RenderStyle.TORCH -> {
                box(batch, 0f, -0.06f, 0f, 0.085f, 0.38f, 0.085f, TileId.MAT_TURNED_WOOD)
                box(batch, 0f, 0.14f, 0f, 0.105f, 0.055f, 0.105f, TileId.SWATCH_SHADOW)
                batch.addTransformedBox(0f, 0.21f, 0f, 0.095f, 0.11f, 0.095f, 0f, 45f, 0f, TileId.SWATCH_GOLD, emissive = 0.95f)
            }
            RenderStyle.SLAB -> {
                batch.addBoxFaces(
                    0f, -0.10f, 0f, 0.42f, 0.21f, 0.42f,
                    bd.topTile, bd.bottomTile, bd.sideTile, bd.sideTile, bd.frontTile, bd.sideTile,
                    emissive = em,
                )
            }
            RenderStyle.STAIRS -> {
                batch.addBoxFaces(
                    0f, -0.10f, 0f, 0.42f, 0.21f, 0.42f,
                    bd.topTile, bd.bottomTile, bd.sideTile, bd.sideTile, bd.frontTile, bd.sideTile,
                    emissive = em,
                )
                batch.addBoxFaces(
                    0f, 0.10f, -0.105f, 0.42f, 0.21f, 0.21f,
                    bd.topTile, bd.bottomTile, bd.sideTile, bd.sideTile, bd.frontTile, bd.sideTile,
                    emissive = em,
                )
            }
            RenderStyle.FENCE -> {
                box(batch, -0.14f, 0f, 0f, 0.10f, 0.44f, 0.10f, bd.sideTile, em)
                box(batch, 0.14f, 0f, 0f, 0.10f, 0.44f, 0.10f, bd.sideTile, em)
                box(batch, 0f, 0.11f, 0f, 0.36f, 0.07f, 0.07f, bd.sideTile, em)
                box(batch, 0f, -0.06f, 0f, 0.36f, 0.07f, 0.07f, bd.sideTile, em)
            }
            RenderStyle.DOOR -> {
                batch.addBoxFaces(
                    0f, 0f, 0f, 0.34f, 0.50f, 0.08f,
                    bd.topTile, bd.bottomTile, bd.sideTile, bd.sideTile, bd.frontTile, bd.frontTile,
                    emissive = em,
                )
            }
            RenderStyle.SIGN -> {
                box(batch, 0f, -0.15f, 0f, 0.07f, 0.22f, 0.07f, TileId.MAT_TURNED_WOOD)
                batch.addBoxFaces(
                    0f, 0.08f, 0f, 0.44f, 0.24f, 0.07f,
                    TileId.OAK_PLANKS, TileId.OAK_PLANKS, TileId.OAK_PLANKS, TileId.OAK_PLANKS,
                    bd.frontTile, TileId.OAK_PLANKS, emissive = em,
                )
            }
            RenderStyle.WALL_PANEL -> {
                batch.addBox(0f, 0f, 0f, 0.40f, 0.40f, 0.05f, bd.frontTile, bd.frontTile, bd.frontTile, emissive = em)
            }
            RenderStyle.WIRE -> {
                box(batch, 0f, -0.06f, 0f, 0.28f, 0.06f, 0.28f, TileId.MAT_CRIMSON_LACQUER, 0.45f)
            }
            RenderStyle.LEVER -> {
                box(batch, 0f, -0.10f, 0f, 0.22f, 0.10f, 0.22f, TileId.MAT_SCULPTED_STONE)
                batch.addTransformedBox(0f, 0.08f, -0.04f, 0.07f, 0.28f, 0.07f, 22f, 0f, 0f, TileId.MAT_TURNED_WOOD)
            }
            RenderStyle.COMPOSTER -> {
                // Hollow 4-walled wooden composter bin matching the world mesh
                batch.addBoxFaces(0f, -0.15f, 0f, 0.42f, 0.07f, 0.42f, TileId.OAK_PLANKS, TileId.OAK_PLANKS, bd.sideTile, bd.sideTile, bd.sideTile, bd.sideTile, emissive = em)
                batch.addBoxFaces(0f, 0.04f, -0.18f, 0.42f, 0.36f, 0.06f, TileId.OAK_PLANKS, TileId.OAK_PLANKS, bd.sideTile, bd.sideTile, bd.sideTile, bd.sideTile, emissive = em)
                batch.addBoxFaces(0f, 0.04f, 0.18f, 0.42f, 0.36f, 0.06f, TileId.OAK_PLANKS, TileId.OAK_PLANKS, bd.sideTile, bd.sideTile, bd.sideTile, bd.sideTile, emissive = em)
                batch.addBoxFaces(-0.18f, 0.04f, 0f, 0.06f, 0.36f, 0.30f, TileId.OAK_PLANKS, TileId.OAK_PLANKS, bd.sideTile, bd.sideTile, bd.sideTile, bd.sideTile, emissive = em)
                batch.addBoxFaces(0.18f, 0.04f, 0f, 0.06f, 0.36f, 0.30f, TileId.OAK_PLANKS, TileId.OAK_PLANKS, bd.sideTile, bd.sideTile, bd.sideTile, bd.sideTile, emissive = em)
            }
            RenderStyle.CARPET -> {
                batch.addBoxFaces(
                    0f, -0.06f, 0f, 0.42f, 0.08f, 0.42f,
                    bd.topTile, bd.bottomTile, bd.sideTile, bd.sideTile, bd.frontTile, bd.sideTile,
                    emissive = em,
                )
            }
            RenderStyle.CROSS_QUAD -> {
                batch.addTransformedBox(0f, 0.02f, 0f, 0.36f, 0.36f, 0.045f, 0f, 45f, 0f, bd.frontTile, emissive = em)
                batch.addTransformedBox(0f, 0.02f, 0f, 0.36f, 0.36f, 0.045f, 0f, -45f, 0f, bd.frontTile, emissive = em)
            }
            else -> {
                // Use explicit per-face tiles so Workbench, Furnace, Chest & Carved Pumpkin face the player
                batch.addBoxFaces(
                    0f, 0.02f, 0f, 0.42f, 0.42f, 0.42f,
                    bd.topTile, bd.bottomTile, bd.sideTile, bd.sideTile, bd.frontTile, bd.sideTile,
                    emissive = em,
                )
            }
        }
    }

    private fun box(b: DynamicVoxelBatch, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, tile: Int, em: Float = 0f) {
        b.addBox(cx, cy, cz, sx, sy, sz, tile, tile, tile, emissive = em)
    }

    private fun rbox(
        b: DynamicVoxelBatch,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        tile: Int, em: Float = 0f,
    ) {
        b.addTransformedBox(cx, cy, cz, sx, sy, sz, rx, ry, rz, tile, emissive = em)
    }

    private fun drawPickaxe(b: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = ViewmodelItemMeshes.toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID || tier == ToolTier.DRAGON) 0.65f else 0.10f)
        box(b, 0f, -0.36f, 0f, 0.105f, 0.085f, 0.105f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0f, -0.22f, 0f, 0.088f, 0.20f, 0.088f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, 0.03f, 0f, 0.072f, 0.34f, 0.072f, TileId.MAT_TURNED_WOOD)
        // Reinforced center collar + angled tapered horns
        box(b, 0f, 0.21f, -0.01f, 0.135f, 0.125f, 0.125f, head, em)
        rbox(b, -0.145f, 0.19f, -0.02f, 0.18f, 0.095f, 0.088f, 0f, 0f, 14f, head, em)
        rbox(b, 0.145f, 0.19f, -0.02f, 0.18f, 0.095f, 0.088f, 0f, 0f, -14f, head, em)
        rbox(b, -0.26f, 0.13f, -0.03f, 0.11f, 0.068f, 0.062f, 0f, 0f, 34f, head, em)
        rbox(b, 0.26f, 0.13f, -0.03f, 0.11f, 0.068f, 0.062f, 0f, 0f, -34f, head, em)
    }

    private fun drawAxe(b: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = ViewmodelItemMeshes.toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID || tier == ToolTier.DRAGON) 0.65f else 0.12f)
        box(b, 0f, -0.35f, 0f, 0.10f, 0.085f, 0.10f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0f, -0.21f, 0f, 0.086f, 0.20f, 0.086f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, 0.04f, 0f, 0.072f, 0.34f, 0.072f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0.21f, 0f, 0.125f, 0.14f, 0.12f, head, em)
        // Beveled flaring axe head + cutting edge
        box(b, 0.11f, 0.20f, 0f, 0.16f, 0.23f, 0.085f, head, em)
        rbox(b, 0.21f, 0.19f, 0f, 0.085f, 0.31f, 0.046f, 0f, 0f, -4f, head, em)
        rbox(b, 0.12f, 0.06f, 0f, 0.12f, 0.095f, 0.062f, 0f, 0f, 16f, head, em)
        // Rear counter-spike
        rbox(b, -0.09f, 0.21f, 0f, 0.09f, 0.08f, 0.08f, 0f, 0f, 12f, head, em)
    }

    private fun drawShovel(b: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = ViewmodelItemMeshes.toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID || tier == ToolTier.DRAGON) 0.65f else 0.10f)
        box(b, 0f, -0.35f, 0f, 0.115f, 0.075f, 0.085f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, -0.09f, 0f, 0.070f, 0.46f, 0.070f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0.14f, 0f, 0.115f, 0.09f, 0.09f, TileId.MAT_FORGED_IRON)
        rbox(b, 0f, 0.28f, -0.01f, 0.24f, 0.21f, 0.055f, 8f, 0f, 0f, head, em)
        rbox(b, 0f, 0.41f, -0.025f, 0.15f, 0.11f, 0.045f, 8f, 0f, 45f, head, em)
    }

    private fun drawSword(b: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val blade = ViewmodelItemMeshes.toolTierTile(tier)
        val guardMat = if (tier == ToolTier.VOID || tier == ToolTier.DRAGON) TileId.MAT_VOID_CRYSTAL else TileId.MAT_BURNISHED_GOLD
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID || tier == ToolTier.DRAGON) 0.78f else 0.15f)
        // Sculpted pommel + leather grip + swept crossguard + fuller & tapered point
        box(b, 0f, -0.35f, 0f, 0.11f, 0.085f, 0.11f, guardMat, em * 0.4f)
        box(b, 0f, -0.20f, 0f, 0.076f, 0.22f, 0.076f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, -0.06f, 0f, 0.30f, 0.072f, 0.105f, guardMat, em * 0.4f)
        rbox(b, -0.16f, -0.03f, 0f, 0.068f, 0.085f, 0.088f, 0f, 0f, 22f, guardMat, em * 0.4f)
        rbox(b, 0.16f, -0.03f, 0f, 0.068f, 0.085f, 0.088f, 0f, 0f, -22f, guardMat, em * 0.4f)
        // Tapered double-edged blade + raised center fuller + diamond tip
        box(b, 0f, 0.26f, 0f, 0.12f, 0.56f, 0.042f, blade, em)
        box(b, 0f, 0.21f, 0f, 0.045f, 0.42f, 0.062f, guardMat, em * 0.6f)
        rbox(b, 0f, 0.57f, 0f, 0.095f, 0.095f, 0.038f, 0f, 0f, 45f, blade, em)
        box(b, 0f, 0.64f, 0f, 0.04f, 0.075f, 0.028f, blade, em)
    }

    private fun drawHoe(b: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = ViewmodelItemMeshes.toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID || tier == ToolTier.DRAGON) 0.65f else 0.10f)
        box(b, 0f, -0.34f, 0f, 0.095f, 0.08f, 0.095f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0f, -0.20f, 0f, 0.085f, 0.20f, 0.085f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, 0.04f, 0f, 0.072f, 0.34f, 0.072f, TileId.MAT_TURNED_WOOD)
        rbox(b, 0.08f, 0.20f, -0.02f, 0.24f, 0.085f, 0.088f, 0f, 0f, -6f, head, em)
        rbox(b, 0.20f, 0.15f, -0.03f, 0.09f, 0.15f, 0.065f, 0f, 0f, 18f, head, em)
    }

    /**
     * Articulated cel-shaded right forearm + royal-blue tunic cuff + skin palm + wrapped fingers.
     * Coordinates stay in local viewmodel space where the player looks along -Z and the item sits at origin.
     */
    private fun drawGrippingHand(b: DynamicVoxelBatch, grip: GripStyle) {
        val skin = TileId.MAT_CEL_SKIN
        val cuff = TileId.MAT_TUNIC_CUFF
        when (grip) {
            GripStyle.UNARMED -> {
                // Relaxed right forearm angled cleanly from bottom-right
                rbox(b, 0.10f, -0.14f, 0.22f, 0.22f, 0.22f, 0.44f, 12f, -14f, 0f, skin)
                rbox(b, 0.14f, -0.21f, 0.45f, 0.26f, 0.25f, 0.20f, 12f, -14f, 0f, cuff)
                // Softly curled fingers & thumb at fingertips
                for (i in 0..3) {
                    val fx = 0.01f + i * 0.052f
                    rbox(b, fx, -0.06f, 0.01f, 0.044f, 0.09f, 0.10f, 38f, -14f, 0f, skin)
                }
                rbox(b, -0.04f, -0.09f, 0.10f, 0.06f, 0.08f, 0.12f, 20f, 25f, 25f, skin)
            }
            GripStyle.SHAFT -> {
                // Forearm sweeping in from lower-right toward the handle
                rbox(b, 0.18f, -0.34f, 0.26f, 0.19f, 0.18f, 0.40f, 16f, -24f, -6f, skin)
                rbox(b, 0.26f, -0.42f, 0.46f, 0.23f, 0.22f, 0.18f, 16f, -24f, -6f, cuff)
                // Palm wrapping around the right side of the grip
                box(b, 0.065f, -0.21f, 0.015f, 0.095f, 0.16f, 0.13f, skin)
                // 4 curled fingers wrapping across the front (+Z) of the handle
                for (i in 0..3) {
                    val fy = -0.15f - i * 0.036f
                    rbox(b, -0.005f, fy, 0.065f, 0.115f, 0.034f, 0.052f, 0f, 12f, 0f, skin)
                }
                // Thumb bracing diagonally across upper-right edge
                rbox(b, 0.005f, -0.115f, -0.055f, 0.095f, 0.048f, 0.052f, -14f, -18f, 16f, skin)
            }
            GripStyle.BOW -> {
                rbox(b, 0.16f, -0.20f, 0.24f, 0.18f, 0.17f, 0.36f, 14f, -26f, 0f, skin)
                rbox(b, 0.24f, -0.28f, 0.44f, 0.22f, 0.21f, 0.18f, 14f, -26f, 0f, cuff)
                box(b, 0.05f, -0.01f, -0.04f, 0.085f, 0.15f, 0.12f, skin)
                for (i in 0..3) {
                    val fy = 0.04f - i * 0.036f
                    rbox(b, -0.015f, fy, 0.015f, 0.105f, 0.034f, 0.048f, 0f, 8f, 0f, skin)
                }
            }
            GripStyle.BLOCK -> {
                // Forearm bracing the lower-right side/corner of a held cube
                rbox(b, 0.29f, -0.24f, 0.28f, 0.19f, 0.18f, 0.40f, 14f, -22f, -8f, skin)
                rbox(b, 0.36f, -0.32f, 0.48f, 0.23f, 0.22f, 0.18f, 14f, -22f, -8f, cuff)
                // Palm & splayed fingers cupping the right face + front edge
                box(b, 0.225f, -0.10f, 0.08f, 0.065f, 0.16f, 0.15f, skin)
                for (i in 0..2) {
                    val fy = -0.04f - i * 0.042f
                    rbox(b, 0.16f, fy, 0.225f, 0.11f, 0.036f, 0.048f, 0f, 0f, -6f, skin)
                }
                rbox(b, 0.16f, 0.03f, 0.22f, 0.085f, 0.048f, 0.048f, 0f, 0f, 18f, skin)
            }
            GripStyle.PALM -> {
                // Open cradling hand supporting food, buckets, gems, orbs, armor & books
                rbox(b, 0.15f, -0.24f, 0.26f, 0.18f, 0.17f, 0.38f, 18f, -20f, 0f, skin)
                rbox(b, 0.22f, -0.33f, 0.46f, 0.22f, 0.21f, 0.18f, 18f, -20f, 0f, cuff)
                // Broad palm under base
                box(b, 0.03f, -0.16f, 0.05f, 0.20f, 0.068f, 0.18f, skin)
                // Curled side fingers cradling item
                for (i in 0..2) {
                    val fz = -0.01f + i * 0.05f
                    rbox(b, -0.09f, -0.11f, fz, 0.055f, 0.10f, 0.04f, 0f, 0f, -24f, skin)
                }
                rbox(b, 0.13f, -0.09f, 0.07f, 0.055f, 0.10f, 0.052f, 0f, 0f, 22f, skin)
            }
            GripStyle.GUN -> {
                // Tactical forward pistol/barrel grip extending cleanly from lower-right
                rbox(b, 0.12f, -0.22f, 0.28f, 0.17f, 0.16f, 0.36f, 12f, -14f, 0f, skin)
                rbox(b, 0.17f, -0.29f, 0.47f, 0.21f, 0.20f, 0.17f, 12f, -14f, 0f, cuff)
                box(b, 0.055f, -0.10f, 0.08f, 0.095f, 0.14f, 0.12f, skin)
                for (i in 0..2) {
                    val fy = -0.06f - i * 0.036f
                    rbox(b, -0.01f, fy, 0.11f, 0.095f, 0.032f, 0.048f, 0f, 10f, 0f, skin)
                }
                rbox(b, -0.03f, -0.02f, 0.03f, 0.046f, 0.046f, 0.09f, 12f, 0f, 0f, skin)
            }
        }
    }
}
