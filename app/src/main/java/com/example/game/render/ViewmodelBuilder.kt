package com.example.game.render

import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.core.RenderStyle
import com.example.game.core.TileId
import com.example.game.core.ToolTier
import com.example.game.core.ToolType

/**
 * Builds detailed, multi-box 3D voxel viewmodels for every held item in first-person view.
 * Pure geometry emitter over [DynamicVoxelBatch] with zero GL dependencies so every item
 * can be verified directly in JVM unit tests.
 */
object ViewmodelBuilder {
    fun buildHeldItem(batch: DynamicVoxelBatch, heldDef: ItemDef?, enchantGlow: Float = 0f) {
        batch.reset()
        when {
            heldDef == null -> drawEmptyHand(batch)
            heldDef.id in ItemId.PAINTING_POOL_START until (ItemId.PAINTING_POOL_START + ItemId.PAINTING_POOL_COUNT) -> {
                val tile = TileId.PAINTING_0 + (heldDef.id - ItemId.PAINTING_POOL_START)
                batch.addBox(0f, 0f, 0f, 0.40f, 0.40f, 0.05f, tile, tile, tile, emissive = enchantGlow * 0.4f)
            }
            heldDef.placeBlockId != BlockId.AIR -> drawHeldBlock(batch, BlockRegistry.get(heldDef.placeBlockId))
            heldDef.toolType == ToolType.PICKAXE -> drawPickaxe(batch, heldDef.toolTier, enchantGlow)
            heldDef.toolType == ToolType.AXE -> drawAxe(batch, heldDef.toolTier, enchantGlow)
            heldDef.toolType == ToolType.SHOVEL -> drawShovel(batch, heldDef.toolTier, enchantGlow)
            heldDef.toolType == ToolType.SWORD -> drawSword(batch, heldDef.toolTier, enchantGlow)
            heldDef.toolType == ToolType.SHEARS -> drawShears(batch, enchantGlow)
            heldDef.toolType == ToolType.HOE -> drawHoe(batch, heldDef.toolTier, enchantGlow)
            heldDef.id == ItemId.BOW -> drawBow(batch, enchantGlow)
            heldDef.id == ItemId.FLINT_AND_STEEL -> drawFlintAndSteel(batch, enchantGlow)
            heldDef.id == ItemId.COMPASS -> drawCompass(batch)
            heldDef.id == ItemId.FISHING_ROD -> drawFishingRod(batch)
            heldDef.armorSlot != null -> drawArmorPiece(batch, heldDef, enchantGlow)
            else -> drawDetailedNonBlockItem(batch, heldDef, enchantGlow)
        }
    }

    private fun drawHeldBlock(batch: DynamicVoxelBatch, bd: com.example.game.core.BlockDef) {
        val em = bd.emissive * 0.6f
        when (bd.renderStyle) {
            RenderStyle.TORCH -> {
                box(batch, 0f, -0.06f, 0f, 0.08f, 0.36f, 0.08f, TileId.SWATCH_WOOD)
                box(batch, 0f, 0.16f, 0f, 0.10f, 0.12f, 0.10f, TileId.SWATCH_GOLD, 0.95f)
            }
            RenderStyle.SLAB -> {
                batch.addBox(0f, -0.10f, 0f, 0.42f, 0.21f, 0.42f, bd.topTile, bd.sideTile, bd.bottomTile, emissive = em)
            }
            RenderStyle.STAIRS -> {
                batch.addBox(0f, -0.10f, 0f, 0.42f, 0.21f, 0.42f, bd.topTile, bd.sideTile, bd.bottomTile, emissive = em)
                batch.addBox(0f, 0.10f, -0.105f, 0.42f, 0.21f, 0.21f, bd.topTile, bd.sideTile, bd.bottomTile, emissive = em)
            }
            RenderStyle.FENCE -> {
                box(batch, -0.14f, 0f, 0f, 0.10f, 0.44f, 0.10f, bd.sideTile, em)
                box(batch, 0.14f, 0f, 0f, 0.10f, 0.44f, 0.10f, bd.sideTile, em)
                box(batch, 0f, 0.11f, 0f, 0.36f, 0.07f, 0.07f, bd.sideTile, em)
                box(batch, 0f, -0.06f, 0f, 0.36f, 0.07f, 0.07f, bd.sideTile, em)
            }
            RenderStyle.DOOR -> {
                batch.addBox(0f, 0f, 0f, 0.34f, 0.50f, 0.08f, bd.topTile, bd.frontTile, bd.bottomTile, emissive = em)
            }
            RenderStyle.SIGN -> {
                box(batch, 0f, -0.15f, 0f, 0.07f, 0.22f, 0.07f, TileId.OAK_PLANKS)
                batch.addBox(0f, 0.08f, 0f, 0.44f, 0.24f, 0.07f, TileId.OAK_PLANKS, bd.frontTile, TileId.OAK_PLANKS, emissive = em)
            }
            RenderStyle.WALL_PANEL -> {
                batch.addBox(0f, 0f, 0f, 0.40f, 0.40f, 0.05f, bd.frontTile, bd.frontTile, bd.frontTile, emissive = em)
            }
            RenderStyle.WIRE -> {
                box(batch, 0f, -0.06f, 0f, 0.28f, 0.06f, 0.28f, TileId.CORAL, 0.4f)
            }
            RenderStyle.LEVER -> {
                box(batch, 0f, -0.10f, 0f, 0.22f, 0.10f, 0.22f, TileId.STONE)
                box(batch, 0f, 0.08f, -0.04f, 0.07f, 0.28f, 0.07f, TileId.OAK_PLANKS)
            }
            else -> {
                batch.addBox(0f, 0f, 0f, 0.42f, 0.42f, 0.42f, bd.topTile, bd.sideTile, bd.bottomTile, emissive = em)
            }
        }
    }

    private fun box(
        batch: DynamicVoxelBatch,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        tile: Int,
        emissive: Float = 0f,
    ) {
        batch.addBox(cx, cy, cz, sx, sy, sz, tile, tile, tile, emissive = emissive)
    }

    private fun toolTierTile(tier: ToolTier): Int = when (tier) {
        ToolTier.WOOD -> TileId.SWATCH_WOOD
        ToolTier.STONE -> TileId.SWATCH_STONE
        ToolTier.COPPER -> TileId.SWATCH_FIRE
        ToolTier.IRON -> TileId.SWATCH_IRON
        ToolTier.GOLD -> TileId.SWATCH_GOLD
        ToolTier.DIAMOND -> TileId.SWATCH_DIAMOND
        ToolTier.VOID -> TileId.SWATCH_VOID
        ToolTier.DRAGON -> TileId.SWATCH_VOID
        ToolTier.HAND -> TileId.SWATCH_SKIN
    }

    private fun drawEmptyHand(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.24f, 0.24f, 0.56f, TileId.SWATCH_SKIN)
        box(batch, 0f, 0f, 0.26f, 0.26f, 0.26f, 0.10f, TileId.SWATCH_TUNIC)
    }

    private fun drawPickaxe(batch: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID) 0.7f else 0.1f)
        // Pommel + wooden shaft + reinforced collar
        box(batch, 0f, -0.36f, 0f, 0.10f, 0.08f, 0.10f, TileId.SWATCH_HAIR)
        box(batch, 0f, -0.08f, 0f, 0.075f, 0.52f, 0.075f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.19f, -0.02f, 0.13f, 0.12f, 0.12f, head, em)
        // Curved multi-box pick head
        box(batch, -0.14f, 0.18f, -0.04f, 0.17f, 0.10f, 0.09f, head, em)
        box(batch, 0.14f, 0.18f, -0.04f, 0.17f, 0.10f, 0.09f, head, em)
        box(batch, -0.24f, 0.12f, -0.05f, 0.10f, 0.08f, 0.07f, head, em)
        box(batch, 0.24f, 0.12f, -0.05f, 0.10f, 0.08f, 0.07f, head, em)
    }

    private fun drawAxe(batch: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID) 0.7f else 0.12f)
        // Handle + grip wrap
        box(batch, 0f, -0.35f, 0f, 0.095f, 0.09f, 0.095f, TileId.SWATCH_HAIR)
        box(batch, 0f, -0.06f, 0f, 0.075f, 0.54f, 0.075f, TileId.SWATCH_WOOD)
        // Socket collar
        box(batch, 0f, 0.20f, 0f, 0.12f, 0.14f, 0.12f, head, em)
        // Offset double-step axe blade + cutting beard
        box(batch, 0.11f, 0.20f, 0f, 0.16f, 0.24f, 0.09f, head, em)
        box(batch, 0.20f, 0.18f, 0f, 0.08f, 0.30f, 0.05f, head, em)
        box(batch, 0.11f, 0.06f, 0f, 0.12f, 0.10f, 0.07f, head, em)
    }

    private fun drawShovel(batch: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID) 0.7f else 0.1f)
        // Pommel + wooden shaft + collar
        box(batch, 0f, -0.35f, 0f, 0.11f, 0.07f, 0.08f, TileId.SWATCH_HAIR)
        box(batch, 0f, -0.09f, 0f, 0.07f, 0.48f, 0.07f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.14f, 0f, 0.11f, 0.09f, 0.09f, TileId.SWATCH_STONE)
        // Tapered spade blade + pointed tip
        box(batch, 0f, 0.27f, -0.01f, 0.24f, 0.20f, 0.06f, head, em)
        box(batch, 0f, 0.39f, -0.02f, 0.16f, 0.09f, 0.05f, head, em)
        box(batch, 0f, 0.45f, -0.02f, 0.08f, 0.06f, 0.04f, head, em)
    }

    private fun drawSword(batch: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val blade = toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID) 0.8f else 0.15f)
        // Pommel + grip + gold crossguard with side finials
        box(batch, 0f, -0.34f, 0f, 0.11f, 0.09f, 0.11f, TileId.SWATCH_GOLD)
        box(batch, 0f, -0.20f, 0f, 0.075f, 0.22f, 0.075f, TileId.SWATCH_HAIR)
        box(batch, 0f, -0.06f, 0f, 0.30f, 0.075f, 0.11f, TileId.SWATCH_GOLD)
        box(batch, -0.15f, -0.03f, 0f, 0.06f, 0.08f, 0.09f, TileId.SWATCH_GOLD)
        box(batch, 0.15f, -0.03f, 0f, 0.06f, 0.08f, 0.09f, TileId.SWATCH_GOLD)
        // Blade + tapered point
        box(batch, 0f, 0.26f, 0f, 0.11f, 0.56f, 0.05f, blade, em)
        box(batch, 0f, 0.57f, 0f, 0.075f, 0.10f, 0.04f, blade, em)
        box(batch, 0f, 0.64f, 0f, 0.04f, 0.07f, 0.03f, blade, em)
    }

    private fun drawShears(batch: DynamicVoxelBatch, enchantGlow: Float) {
        val em = maxOf(enchantGlow, 0.15f)
        // Crossed blades
        box(batch, -0.075f, 0.11f, 0.01f, 0.085f, 0.36f, 0.045f, TileId.SWATCH_IRON, em)
        box(batch, 0.075f, 0.11f, -0.01f, 0.085f, 0.36f, 0.045f, TileId.SWATCH_IRON, em)
        // Pivot bolt
        box(batch, 0f, -0.04f, 0f, 0.16f, 0.09f, 0.09f, TileId.SWATCH_STONE)
        // Twin finger-loop handles
        box(batch, -0.09f, -0.19f, 0f, 0.11f, 0.18f, 0.06f, TileId.SWATCH_PANTS)
        box(batch, 0.09f, -0.19f, 0f, 0.11f, 0.18f, 0.06f, TileId.SWATCH_PANTS)
    }

    private fun drawHoe(batch: DynamicVoxelBatch, tier: ToolTier, enchantGlow: Float) {
        val head = toolTierTile(tier)
        val em = maxOf(enchantGlow, if (tier == ToolTier.VOID) 0.7f else 0.1f)
        box(batch, 0f, -0.34f, 0f, 0.09f, 0.08f, 0.09f, TileId.SWATCH_HAIR)
        box(batch, 0f, -0.07f, 0f, 0.075f, 0.52f, 0.075f, TileId.SWATCH_WOOD)
        box(batch, 0.06f, 0.20f, -0.03f, 0.22f, 0.09f, 0.09f, head, em)
        box(batch, 0.19f, 0.17f, -0.04f, 0.10f, 0.13f, 0.07f, head, em)
    }

    private fun drawBow(batch: DynamicVoxelBatch, enchantGlow: Float) {
        // Leather grip + multi-segment curved wooden limbs
        box(batch, 0f, 0f, -0.05f, 0.08f, 0.18f, 0.09f, TileId.SWATCH_HAIR)
        box(batch, 0f, 0.16f, -0.01f, 0.065f, 0.18f, 0.075f, TileId.SWATCH_WOOD)
        box(batch, 0f, -0.16f, -0.01f, 0.065f, 0.18f, 0.075f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.31f, 0.05f, 0.055f, 0.18f, 0.065f, TileId.SWATCH_WOOD)
        box(batch, 0f, -0.31f, 0.05f, 0.055f, 0.18f, 0.065f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.41f, 0.11f, 0.05f, 0.09f, 0.055f, TileId.SWATCH_WOOD)
        box(batch, 0f, -0.41f, 0.11f, 0.05f, 0.09f, 0.055f, TileId.SWATCH_WOOD)
        // Taut bowstring
        box(batch, 0f, 0f, 0.14f, 0.025f, 0.80f, 0.025f, TileId.SWATCH_WHITE, enchantGlow)
    }

    private fun drawFlintAndSteel(batch: DynamicVoxelBatch, enchantGlow: Float) {
        val steelEm = maxOf(enchantGlow, 0.15f)
        // Curved C-shaped steel striker
        box(batch, -0.10f, 0.02f, 0f, 0.07f, 0.30f, 0.07f, TileId.SWATCH_IRON, steelEm)
        box(batch, -0.01f, 0.15f, 0f, 0.20f, 0.065f, 0.07f, TileId.SWATCH_IRON, steelEm)
        box(batch, -0.01f, -0.11f, 0f, 0.20f, 0.065f, 0.07f, TileId.SWATCH_IRON, steelEm)
        box(batch, 0.07f, 0.08f, 0f, 0.06f, 0.10f, 0.06f, TileId.SWATCH_STONE)
        // Angular dark flint shard held opposite the striker
        box(batch, 0.13f, -0.04f, -0.02f, 0.12f, 0.18f, 0.09f, TileId.SWATCH_PANTS)
        box(batch, 0.10f, 0.06f, -0.02f, 0.08f, 0.09f, 0.07f, TileId.SWATCH_SHADOW)
        // Warm glowing spark at strike point
        box(batch, 0.07f, 0.02f, -0.03f, 0.055f, 0.055f, 0.055f, TileId.SWATCH_FIRE, 0.80f)
    }

    private fun drawArmorPiece(batch: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float) {
        val mat = VoxelRenderer.armorTileForItem(def.id, TileId.SWATCH_IRON)
        val trim = if (mat == TileId.SWATCH_VOID) TileId.SWATCH_GLOW_GREEN else TileId.SWATCH_STONE
        val em = maxOf(enchantGlow, if (mat == TileId.SWATCH_VOID) 0.55f else 0.10f)
        when (def.armorSlot) {
            ArmorSlot.HELMET -> {
                // Crown + visor + cheek guards + nose guard
                box(batch, 0f, 0.14f, 0f, 0.34f, 0.10f, 0.32f, mat, em)
                box(batch, 0f, 0.02f, 0.13f, 0.34f, 0.22f, 0.06f, mat, em)
                box(batch, -0.14f, 0.01f, 0f, 0.06f, 0.24f, 0.30f, mat, em)
                box(batch, 0.14f, 0.01f, 0f, 0.06f, 0.24f, 0.30f, mat, em)
                box(batch, 0f, 0.09f, -0.14f, 0.34f, 0.08f, 0.06f, trim, em)
                box(batch, 0f, 0.01f, -0.14f, 0.07f, 0.12f, 0.05f, mat, em)
            }
            ArmorSlot.CHEST -> {
                // Breastplate + pauldrons + waist belt
                box(batch, 0f, 0.02f, 0f, 0.30f, 0.34f, 0.16f, mat, em)
                box(batch, -0.20f, 0.11f, 0f, 0.13f, 0.16f, 0.18f, mat, em)
                box(batch, 0.20f, 0.11f, 0f, 0.13f, 0.16f, 0.18f, mat, em)
                box(batch, 0f, 0.18f, 0f, 0.16f, 0.06f, 0.18f, trim, em)
                box(batch, 0f, -0.13f, 0f, 0.32f, 0.07f, 0.18f, TileId.SWATCH_HAIR)
            }
            ArmorSlot.LEGS -> {
                // Waist belt + twin armored leg plates + knee guards
                box(batch, 0f, 0.14f, 0f, 0.32f, 0.10f, 0.16f, TileId.SWATCH_HAIR)
                box(batch, -0.09f, -0.05f, 0f, 0.12f, 0.30f, 0.14f, mat, em)
                box(batch, 0.09f, -0.05f, 0f, 0.12f, 0.30f, 0.14f, mat, em)
                box(batch, -0.09f, -0.04f, -0.08f, 0.11f, 0.09f, 0.04f, trim, em)
                box(batch, 0.09f, -0.04f, -0.08f, 0.11f, 0.09f, 0.04f, trim, em)
            }
            ArmorSlot.BOOTS -> {
                // Pair of armored boots with toe caps & soles
                box(batch, -0.11f, 0.05f, 0.02f, 0.13f, 0.22f, 0.14f, mat, em)
                box(batch, -0.11f, -0.05f, -0.05f, 0.13f, 0.10f, 0.20f, mat, em)
                box(batch, -0.11f, -0.11f, -0.02f, 0.14f, 0.04f, 0.24f, TileId.SWATCH_PANTS)
                box(batch, 0.11f, 0.05f, 0.02f, 0.13f, 0.22f, 0.14f, mat, em)
                box(batch, 0.11f, -0.05f, -0.05f, 0.13f, 0.10f, 0.20f, mat, em)
                box(batch, 0.11f, -0.11f, -0.02f, 0.14f, 0.04f, 0.24f, TileId.SWATCH_PANTS)
            }
            null -> {}
        }
    }

    private fun drawDetailedNonBlockItem(batch: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float) {
        when (def.id) {
            // Buckets
            ItemId.BUCKET_EMPTY -> drawBucket(batch, fillTile = null, fillEmissive = 0f, enchantGlow = enchantGlow)
            ItemId.BUCKET_WATER -> drawBucket(batch, fillTile = TileId.WATER_TILE, fillEmissive = 0.15f, enchantGlow = enchantGlow)
            ItemId.BUCKET_LAVA -> drawBucket(batch, fillTile = TileId.LAVA_TILE, fillEmissive = 0.85f, enchantGlow = enchantGlow)
            ItemId.MILK_BUCKET -> drawBucket(batch, fillTile = TileId.SWATCH_WHITE, fillEmissive = 0.10f, enchantGlow = enchantGlow)

            // Food & Potion
            ItemId.APPLE -> drawApple(batch, TileId.CORAL, TileId.MANGROVE_PLANKS, 0.05f)
            ItemId.GOLDEN_APPLE -> drawApple(batch, TileId.SWATCH_GOLD, TileId.SWATCH_FIRE, maxOf(enchantGlow, 0.45f))
            ItemId.MELON_SLICE -> drawMelonSlice(batch)
            ItemId.BREAD -> drawBread(batch)
            ItemId.RAW_BEEF -> drawMeatCut(batch, TileId.MANGROVE_PLANKS, TileId.CORAL, TileId.SWATCH_WHITE)
            ItemId.COOKED_BEEF -> drawMeatCut(batch, TileId.SWATCH_HAIR, TileId.DARK_OAK_PLANKS, TileId.SWATCH_WOOD)
            ItemId.RAW_PORK -> drawMeatCut(batch, TileId.FUR_PIG, TileId.CHERRY_LEAVES, TileId.SWATCH_WHITE)
            ItemId.COOKED_PORK -> drawMeatCut(batch, TileId.SWATCH_WOOD, TileId.SWATCH_SKIN, TileId.SWATCH_WHITE)
            ItemId.MUSHROOM_STEW -> drawBowl(batch, filledWithStew = true)
            ItemId.RAW_COD -> drawMeatCut(batch, TileId.SWATCH_IRON, TileId.SWATCH_TIDE, TileId.SWATCH_WHITE)
            ItemId.COOKED_COD -> drawMeatCut(batch, TileId.SWATCH_WOOD, TileId.SWATCH_HAIR, TileId.SWATCH_WHITE)
            ItemId.RAW_SALMON -> drawMeatCut(batch, TileId.FUR_PIG, TileId.CORAL, TileId.SWATCH_WHITE)
            ItemId.COOKED_SALMON -> drawMeatCut(batch, TileId.SWATCH_FIRE, TileId.SWATCH_WOOD, TileId.SWATCH_SKIN)
            ItemId.VOID_ELIXIR -> drawVoidElixir(batch, enchantGlow)

            // Farming, Projectile & Organic Materials
            ItemId.ARROW -> drawArrow(batch)
            ItemId.STICK -> drawStick(batch)
            ItemId.STRING -> drawStringSpool(batch)
            ItemId.BOWL -> drawBowl(batch, filledWithStew = false)
            ItemId.PAPER -> drawPaper(batch)
            ItemId.BOOK -> drawBook(batch)
            ItemId.GUNPOWDER -> drawBoneMeal(batch)
            ItemId.WHEAT -> drawWheatSheaf(batch)
            ItemId.WHEAT_SEEDS -> drawSeedCluster(batch)
            ItemId.BONE_MEAL -> drawBoneMeal(batch)
            ItemId.LEATHER -> drawLeatherHide(batch)
            ItemId.FEATHER -> drawFeather(batch)
            ItemId.SLIMEBALL -> drawSlimeball(batch)
            ItemId.CLAY_BALL -> drawSculptedBall(batch, TileId.CLAY, TileId.SWATCH_STONE, 0f)
            ItemId.SNOWBALL -> drawSculptedBall(batch, TileId.SNOW, TileId.SWATCH_WHITE, 0.08f)

            // All 9 Saplings
            ItemId.SAPLING_OAK -> drawSapling(batch, TileId.OAK_LOG_SIDE, TileId.OAK_LEAVES)
            ItemId.SAPLING_BIRCH -> drawSapling(batch, TileId.BIRCH_SIDE, TileId.BIRCH_LEAVES)
            ItemId.SAPLING_SPRUCE -> drawSapling(batch, TileId.SPRUCE_SIDE, TileId.SPRUCE_LEAVES)
            ItemId.SAPLING_JUNGLE -> drawSapling(batch, TileId.JUNGLE_SIDE, TileId.JUNGLE_LEAVES)
            ItemId.SAPLING_MANGROVE -> drawSapling(batch, TileId.MANGROVE_SIDE, TileId.MANGROVE_LEAVES)
            ItemId.SAPLING_ACACIA -> drawSapling(batch, TileId.ACACIA_SIDE, TileId.ACACIA_LEAVES)
            ItemId.SAPLING_DARK_OAK -> drawSapling(batch, TileId.DARK_OAK_SIDE, TileId.DARK_OAK_LEAVES)
            ItemId.SAPLING_CHERRY -> drawSapling(batch, TileId.CHERRY_SIDE, TileId.CHERRY_LEAVES)
            ItemId.SAPLING_PALE_OAK -> drawSapling(batch, TileId.PALE_OAK_SIDE, TileId.PALE_OAK_LEAVES)

            // Smelted Ingots & Bricks
            ItemId.IRON_INGOT -> drawIngot(batch, TileId.SWATCH_IRON, TileId.SWATCH_WHITE, 0.12f)
            ItemId.GOLD_INGOT -> drawIngot(batch, TileId.SWATCH_GOLD, TileId.SWATCH_FIRE, 0.20f)
            ItemId.COPPER_INGOT -> drawIngot(batch, TileId.SWATCH_FIRE, TileId.SWATCH_WOOD, 0.12f)
            ItemId.MYTHRIL_INGOT -> drawIngot(batch, TileId.SWATCH_DIAMOND, TileId.SWATCH_TUNIC, 0.35f)
            ItemId.BRICK -> drawIngot(batch, TileId.BRICK_BLOCK, TileId.SWATCH_FIRE, 0f)

            // Gems, Shards, Raw Ores & Relics
            ItemId.COAL -> drawOreNugget(batch, TileId.SWATCH_SHADOW, TileId.SWATCH_PANTS, 0f)
            ItemId.REDSTONE -> drawCrystalCluster(batch, TileId.CORAL, TileId.REDSTONE_ORE, 0.55f)
            ItemId.LAPIS -> drawFacetedGem(batch, TileId.SWATCH_TUNIC, TileId.SWATCH_DIAMOND, 0.20f)
            ItemId.DIAMOND -> drawFacetedGem(batch, TileId.SWATCH_DIAMOND, TileId.SWATCH_WHITE, 0.45f)
            ItemId.EMERALD -> drawFacetedGem(batch, TileId.SWATCH_GLOW_GREEN, TileId.EMERALD_ORE, 0.45f)
            ItemId.QUARTZ -> drawCrystalCluster(batch, TileId.SWATCH_WHITE, TileId.CALCITE, 0.15f)
            ItemId.AMETHYST_SHARD -> drawCrystalCluster(batch, TileId.SWATCH_VOID, TileId.AMETHYST, 0.50f)
            ItemId.FLINT -> drawFlintChip(batch)
            ItemId.RAW_COPPER -> drawOreNugget(batch, TileId.SWATCH_FIRE, TileId.SWATCH_GLOW_GREEN, 0.08f)
            ItemId.RAW_IRON -> drawOreNugget(batch, TileId.SWATCH_SKIN, TileId.SWATCH_STONE, 0.08f)
            ItemId.RAW_GOLD -> drawOreNugget(batch, TileId.SWATCH_GOLD, TileId.SWATCH_STONE, 0.18f)
            ItemId.VOID_SHARD -> drawCrystalCluster(batch, TileId.SWATCH_VOID, TileId.VOID_CRYSTAL, 0.70f)
            ItemId.RELIC_DUST -> drawRelicDust(batch)
            ItemId.DRAGON_SCALE -> drawDragonScale(batch)

            // Ender Eye & Boss Orbs
            ItemId.ENDER_EYE -> drawEnderEye(batch)
            ItemId.ORB_MEADOW -> drawBossOrb(batch, TileId.SWATCH_GLOW_GREEN, TileId.MOSS)
            ItemId.ORB_CAVERN -> drawBossOrb(batch, TileId.SWATCH_DIAMOND, TileId.SWATCH_IRON)
            ItemId.ORB_OASIS -> drawBossOrb(batch, TileId.SWATCH_TIDE, TileId.PRISMARINE)
            ItemId.ORB_NETHER -> drawBossOrb(batch, TileId.SWATCH_FIRE, TileId.MAGMA)
            ItemId.ORB_VOID -> drawBossOrb(batch, TileId.SWATCH_VOID, TileId.VOID_CRYSTAL)

            // Random Seed Bag & Biome Seeds
            ItemId.RANDOM_SEED_BAG -> drawSeedBag(batch)
            ItemId.BIOME_SEED_PLAINS -> drawBiomeSeed(batch, TileId.SWATCH_GLOW_GREEN, TileId.MOSS)
            ItemId.BIOME_SEED_DESERT -> drawBiomeSeed(batch, TileId.SWATCH_GOLD, TileId.SANDSTONE)
            ItemId.BIOME_SEED_TAIGA -> drawBiomeSeed(batch, TileId.SWATCH_DIAMOND, TileId.SPRUCE_LEAVES)
            ItemId.BIOME_SEED_SWAMP -> drawBiomeSeed(batch, TileId.MUD, TileId.SWATCH_GLOW_GREEN)
            ItemId.BIOME_SEED_JUNGLE -> drawBiomeSeed(batch, TileId.JUNGLE_LEAVES, TileId.SWATCH_GLOW_GREEN)
            ItemId.BIOME_SEED_OCEAN -> drawBiomeSeed(batch, TileId.SWATCH_TIDE, TileId.PRISMARINE)

            else -> drawFacetedGem(batch, TileId.SWATCH_GOLD, TileId.SWATCH_WHITE, maxOf(enchantGlow, 0.25f))
        }
    }

    private fun drawCompass(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.26f, 0.26f, 0.09f, TileId.SWATCH_IRON, 0.12f)
        box(batch, 0f, 0f, -0.02f, 0.18f, 0.18f, 0.07f, TileId.SWATCH_PANTS)
        box(batch, 0.04f, 0.04f, -0.06f, 0.05f, 0.11f, 0.025f, TileId.CORAL, 0.5f)
        box(batch, 0f, 0f, -0.065f, 0.05f, 0.05f, 0.03f, TileId.SWATCH_GOLD, 0.2f)
    }

    private fun drawFishingRod(batch: DynamicVoxelBatch) {
        box(batch, 0f, -0.28f, 0f, 0.08f, 0.16f, 0.08f, TileId.SWATCH_HAIR)
        box(batch, 0f, 0.02f, -0.06f, 0.06f, 0.56f, 0.06f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.30f, -0.12f, 0.04f, 0.22f, 0.04f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.14f, -0.18f, 0.02f, 0.34f, 0.02f, TileId.SWATCH_WHITE)
        box(batch, 0f, -0.04f, -0.18f, 0.05f, 0.06f, 0.05f, TileId.SWATCH_IRON)
    }

    private fun drawBowl(batch: DynamicVoxelBatch, filledWithStew: Boolean) {
        box(batch, 0f, -0.08f, 0f, 0.24f, 0.05f, 0.24f, TileId.SWATCH_HAIR)
        box(batch, -0.13f, -0.01f, 0f, 0.05f, 0.14f, 0.28f, TileId.SWATCH_WOOD)
        box(batch, 0.13f, -0.01f, 0f, 0.05f, 0.14f, 0.28f, TileId.SWATCH_WOOD)
        box(batch, 0f, -0.01f, -0.13f, 0.28f, 0.14f, 0.05f, TileId.SWATCH_WOOD)
        box(batch, 0f, -0.01f, 0.13f, 0.28f, 0.14f, 0.05f, TileId.SWATCH_WOOD)
        if (filledWithStew) {
            box(batch, 0f, 0.02f, 0f, 0.22f, 0.08f, 0.22f, TileId.SWATCH_SKIN)
            box(batch, -0.04f, 0.06f, -0.02f, 0.06f, 0.04f, 0.06f, TileId.CORAL)
            box(batch, 0.05f, 0.06f, 0.03f, 0.06f, 0.04f, 0.06f, TileId.SWATCH_HAIR)
        }
    }

    private fun drawPaper(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.30f, 0.36f, 0.035f, TileId.SWATCH_WHITE, 0.06f)
        box(batch, 0f, 0.08f, -0.02f, 0.22f, 0.03f, 0.01f, TileId.SWATCH_STONE)
        box(batch, 0f, 0f, -0.02f, 0.22f, 0.03f, 0.01f, TileId.SWATCH_STONE)
        box(batch, 0f, -0.08f, -0.02f, 0.18f, 0.03f, 0.01f, TileId.SWATCH_STONE)
    }

    private fun drawBook(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.28f, 0.34f, 0.10f, TileId.SWATCH_HAIR)
        box(batch, 0.03f, 0f, 0f, 0.23f, 0.30f, 0.075f, TileId.SWATCH_WHITE)
        box(batch, -0.12f, 0f, 0f, 0.06f, 0.35f, 0.11f, TileId.SWATCH_WOOD)
        box(batch, -0.08f, 0f, -0.055f, 0.025f, 0.30f, 0.015f, TileId.SWATCH_GOLD, 0.2f)
    }

    private fun drawBucket(batch: DynamicVoxelBatch, fillTile: Int?, fillEmissive: Float, enchantGlow: Float) {
        val metal = TileId.SWATCH_IRON
        val rim = TileId.SWATCH_STONE
        val em = maxOf(enchantGlow, 0.08f)
        // Tapered hollow pail: base + 4 side walls + flared rim lip
        box(batch, 0f, -0.15f, 0f, 0.24f, 0.05f, 0.24f, rim, em)
        box(batch, -0.13f, 0.01f, 0f, 0.045f, 0.30f, 0.28f, metal, em)
        box(batch, 0.13f, 0.01f, 0f, 0.045f, 0.30f, 0.28f, metal, em)
        box(batch, 0f, 0.01f, -0.13f, 0.28f, 0.30f, 0.045f, metal, em)
        box(batch, 0f, 0.01f, 0.13f, 0.28f, 0.30f, 0.045f, metal, em)
        // Top rim highlight
        box(batch, 0f, 0.16f, -0.145f, 0.32f, 0.04f, 0.04f, rim, em)
        box(batch, 0f, 0.16f, 0.145f, 0.32f, 0.04f, 0.04f, rim, em)
        // Overhead arched wire handle
        box(batch, -0.16f, 0.22f, 0f, 0.03f, 0.14f, 0.03f, rim)
        box(batch, 0.16f, 0.22f, 0f, 0.03f, 0.14f, 0.03f, rim)
        box(batch, 0f, 0.29f, 0f, 0.34f, 0.03f, 0.03f, rim)
        // Dynamic liquid fill inside pail
        if (fillTile != null) {
            box(batch, 0f, 0.04f, 0f, 0.22f, 0.22f, 0.22f, fillTile, fillEmissive)
        } else {
            box(batch, 0f, -0.09f, 0f, 0.21f, 0.05f, 0.21f, TileId.SWATCH_PANTS)
        }
    }

    private fun drawApple(batch: DynamicVoxelBatch, primaryTile: Int, accentTile: Int, emissive: Float) {
        box(batch, 0f, 0.01f, 0f, 0.24f, 0.22f, 0.24f, primaryTile, emissive)
        box(batch, 0f, 0.02f, 0f, 0.28f, 0.16f, 0.20f, accentTile, emissive)
        box(batch, 0f, 0.02f, 0f, 0.20f, 0.16f, 0.28f, primaryTile, emissive)
        // Brown stem + green leaf
        box(batch, 0f, 0.16f, 0f, 0.045f, 0.10f, 0.045f, TileId.SWATCH_HAIR)
        box(batch, 0.08f, 0.18f, -0.02f, 0.11f, 0.045f, 0.07f, TileId.OAK_LEAVES, if (emissive > 0.3f) 0.25f else 0f)
    }

    private fun drawMelonSlice(batch: DynamicVoxelBatch) {
        // Curved green rind + pale inner rind + juicy red flesh + dark seeds
        box(batch, 0f, -0.10f, 0f, 0.32f, 0.06f, 0.09f, TileId.MELON_SIDE)
        box(batch, 0f, -0.05f, 0f, 0.28f, 0.04f, 0.085f, TileId.SWATCH_WHITE)
        box(batch, 0f, 0.03f, 0f, 0.24f, 0.12f, 0.08f, TileId.CORAL)
        box(batch, 0f, 0.12f, 0f, 0.14f, 0.08f, 0.075f, TileId.CORAL)
        box(batch, -0.05f, 0.03f, -0.045f, 0.03f, 0.03f, 0.02f, TileId.SWATCH_SHADOW)
        box(batch, 0.05f, 0.06f, -0.045f, 0.03f, 0.03f, 0.02f, TileId.SWATCH_SHADOW)
    }

    private fun drawBread(batch: DynamicVoxelBatch) {
        box(batch, 0f, -0.04f, 0f, 0.38f, 0.14f, 0.20f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.05f, 0f, 0.32f, 0.10f, 0.16f, TileId.OAK_PLANKS)
        // Scored crust ridges
        box(batch, -0.09f, 0.10f, 0f, 0.05f, 0.03f, 0.14f, TileId.SWATCH_GOLD)
        box(batch, 0.02f, 0.10f, 0f, 0.05f, 0.03f, 0.14f, TileId.SWATCH_GOLD)
        box(batch, 0.11f, 0.10f, 0f, 0.04f, 0.03f, 0.12f, TileId.SWATCH_GOLD)
    }

    private fun drawMeatCut(batch: DynamicVoxelBatch, bodyTile: Int, edgeTile: Int, marbleTile: Int) {
        box(batch, 0f, 0f, 0f, 0.32f, 0.10f, 0.24f, bodyTile)
        box(batch, 0.06f, 0.01f, -0.04f, 0.22f, 0.09f, 0.18f, edgeTile)
        box(batch, -0.09f, 0.02f, 0.05f, 0.09f, 0.08f, 0.08f, marbleTile)
        box(batch, 0.06f, 0.045f, -0.02f, 0.14f, 0.025f, 0.05f, marbleTile)
    }

    private fun drawVoidElixir(batch: DynamicVoxelBatch, enchantGlow: Float) {
        val em = maxOf(enchantGlow, 0.72f)
        // Glass flask base & body
        box(batch, 0f, -0.06f, 0f, 0.24f, 0.22f, 0.24f, TileId.VOID_GLASS, 0.2f)
        // Glowing emerald-violet liquid inside
        box(batch, 0f, -0.07f, 0f, 0.18f, 0.16f, 0.18f, TileId.SWATCH_GLOW_GREEN, em)
        box(batch, 0f, 0.01f, 0f, 0.15f, 0.06f, 0.15f, TileId.SWATCH_VOID, em)
        // Bottle neck + cork stopper
        box(batch, 0f, 0.11f, 0f, 0.11f, 0.12f, 0.11f, TileId.SWATCH_WHITE, 0.12f)
        box(batch, 0f, 0.19f, 0f, 0.085f, 0.07f, 0.085f, TileId.SWATCH_WOOD)
    }

    private fun drawArrow(batch: DynamicVoxelBatch) {
        // Wooden shaft
        box(batch, 0f, 0f, 0f, 0.045f, 0.66f, 0.045f, TileId.SWATCH_WOOD)
        // Stepped stone arrowhead
        box(batch, 0f, 0.34f, 0f, 0.12f, 0.09f, 0.05f, TileId.SWATCH_STONE)
        box(batch, 0f, 0.41f, 0f, 0.07f, 0.08f, 0.04f, TileId.SWATCH_IRON, 0.12f)
        // Crossed white feather fletching at tail
        box(batch, 0f, -0.28f, 0f, 0.16f, 0.13f, 0.03f, TileId.SWATCH_WHITE)
        box(batch, 0f, -0.28f, 0f, 0.03f, 0.13f, 0.16f, TileId.SWATCH_WHITE)
    }

    private fun drawStick(batch: DynamicVoxelBatch) {
        box(batch, 0f, -0.20f, 0f, 0.075f, 0.24f, 0.075f, TileId.SWATCH_HAIR)
        box(batch, 0.01f, 0.02f, 0f, 0.068f, 0.26f, 0.068f, TileId.SWATCH_WOOD)
        box(batch, 0.02f, 0.22f, 0f, 0.055f, 0.18f, 0.055f, TileId.SWATCH_WOOD)
        box(batch, -0.05f, 0.08f, 0f, 0.07f, 0.045f, 0.045f, TileId.SWATCH_HAIR)
    }

    private fun drawStringSpool(batch: DynamicVoxelBatch) {
        // Wooden spool flanges + wound white cord + loose thread
        box(batch, 0f, -0.12f, 0f, 0.22f, 0.045f, 0.22f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.12f, 0f, 0.22f, 0.045f, 0.22f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0f, 0f, 0.17f, 0.20f, 0.17f, TileId.SWATCH_WHITE)
        box(batch, 0.11f, -0.04f, -0.06f, 0.04f, 0.16f, 0.04f, TileId.SWATCH_IRON)
    }

    private fun drawWheatSheaf(batch: DynamicVoxelBatch) {
        // Bundled stalks + twine tie + heavy golden grain heads
        box(batch, -0.07f, 0f, 0f, 0.065f, 0.48f, 0.065f, TileId.SWATCH_GOLD)
        box(batch, 0f, 0.04f, -0.04f, 0.07f, 0.52f, 0.07f, TileId.SWATCH_GOLD)
        box(batch, 0.07f, -0.01f, 0.03f, 0.065f, 0.46f, 0.065f, TileId.OAK_PLANKS)
        box(batch, 0f, -0.06f, 0f, 0.22f, 0.065f, 0.16f, TileId.SWATCH_HAIR)
        box(batch, -0.08f, 0.26f, 0f, 0.09f, 0.13f, 0.09f, TileId.SWATCH_GOLD, 0.12f)
        box(batch, 0.04f, 0.29f, -0.03f, 0.09f, 0.14f, 0.09f, TileId.SWATCH_GOLD, 0.12f)
    }

    private fun drawSeedCluster(batch: DynamicVoxelBatch) {
        box(batch, -0.08f, -0.02f, 0.03f, 0.09f, 0.11f, 0.07f, TileId.OAK_LEAVES)
        box(batch, 0.06f, 0.03f, -0.02f, 0.09f, 0.12f, 0.07f, TileId.SWATCH_GLOW_GREEN)
        box(batch, 0f, -0.06f, -0.06f, 0.08f, 0.10f, 0.07f, TileId.SWATCH_GOLD)
        box(batch, 0.08f, -0.05f, 0.06f, 0.08f, 0.09f, 0.07f, TileId.OAK_LEAVES)
    }

    private fun drawBoneMeal(batch: DynamicVoxelBatch) {
        // Layered mineral powder pile + tiny bone shard accents
        box(batch, 0f, -0.09f, 0f, 0.30f, 0.09f, 0.26f, TileId.CALCITE)
        box(batch, 0f, -0.01f, 0f, 0.22f, 0.10f, 0.20f, TileId.SWATCH_WHITE, 0.08f)
        box(batch, 0f, 0.07f, 0f, 0.12f, 0.08f, 0.12f, TileId.SWATCH_WHITE, 0.12f)
        box(batch, -0.10f, -0.05f, -0.10f, 0.06f, 0.05f, 0.06f, TileId.SWATCH_STONE)
    }

    private fun drawLeatherHide(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.30f, 0.26f, 0.06f, TileId.SWATCH_WOOD)
        box(batch, -0.14f, 0.08f, 0.02f, 0.10f, 0.12f, 0.06f, TileId.SWATCH_HAIR)
        box(batch, 0.14f, -0.08f, 0.02f, 0.10f, 0.12f, 0.06f, TileId.SWATCH_HAIR)
        box(batch, 0f, 0f, -0.035f, 0.22f, 0.18f, 0.03f, TileId.SWATCH_SKIN)
    }

    private fun drawFeather(batch: DynamicVoxelBatch) {
        // Quill shaft + layered asymmetric barbs
        box(batch, -0.03f, -0.22f, 0f, 0.035f, 0.24f, 0.035f, TileId.SWATCH_IRON)
        box(batch, 0f, 0.02f, 0f, 0.13f, 0.32f, 0.035f, TileId.SWATCH_WHITE, 0.08f)
        box(batch, 0.04f, 0.18f, 0f, 0.11f, 0.18f, 0.03f, TileId.SWATCH_WHITE, 0.10f)
        box(batch, 0.07f, 0.29f, 0f, 0.06f, 0.10f, 0.025f, TileId.SWATCH_IRON)
    }

    private fun drawSlimeball(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.26f, 0.24f, 0.26f, TileId.SLIME_BLOCK, 0.20f)
        box(batch, 0f, 0f, 0f, 0.16f, 0.16f, 0.16f, TileId.SWATCH_GLOW_GREEN, 0.45f)
        box(batch, 0.09f, 0.08f, -0.09f, 0.08f, 0.08f, 0.08f, TileId.SWATCH_GLOW_GREEN, 0.35f)
        box(batch, -0.08f, -0.06f, 0.09f, 0.09f, 0.09f, 0.09f, TileId.SLIME_BLOCK, 0.18f)
    }

    private fun drawSculptedBall(batch: DynamicVoxelBatch, primaryTile: Int, highlightTile: Int, emissive: Float) {
        box(batch, 0f, 0f, 0f, 0.24f, 0.24f, 0.24f, primaryTile, emissive)
        box(batch, 0f, 0f, 0f, 0.28f, 0.16f, 0.16f, highlightTile, emissive)
        box(batch, 0f, 0f, 0f, 0.16f, 0.28f, 0.16f, primaryTile, emissive)
        box(batch, 0f, 0f, 0f, 0.16f, 0.16f, 0.28f, highlightTile, emissive)
    }

    private fun drawSapling(batch: DynamicVoxelBatch, logTile: Int, leafTile: Int) {
        // Tiny soil base + woody trunk + side twig + sculpted 3-tier miniature canopy
        box(batch, 0f, -0.22f, 0f, 0.14f, 0.06f, 0.14f, TileId.DIRT)
        box(batch, 0f, -0.06f, 0f, 0.075f, 0.28f, 0.075f, logTile)
        box(batch, 0.07f, 0.02f, 0f, 0.09f, 0.045f, 0.045f, logTile)
        box(batch, 0f, 0.11f, 0f, 0.28f, 0.14f, 0.26f, leafTile)
        box(batch, -0.04f, 0.21f, 0.02f, 0.20f, 0.12f, 0.20f, leafTile)
        box(batch, 0.03f, 0.29f, -0.02f, 0.12f, 0.08f, 0.12f, leafTile)
    }

    private fun drawIngot(batch: DynamicVoxelBatch, mainTile: Int, sheenTile: Int, emissive: Float) {
        // Trapezoidal smelter bar
        box(batch, 0f, -0.06f, 0f, 0.36f, 0.09f, 0.20f, mainTile, emissive)
        box(batch, 0f, 0.02f, 0f, 0.30f, 0.08f, 0.16f, mainTile, emissive)
        box(batch, 0f, 0.07f, 0f, 0.22f, 0.04f, 0.10f, sheenTile, emissive + 0.08f)
    }

    private fun drawFacetedGem(batch: DynamicVoxelBatch, mainTile: Int, sheenTile: Int, emissive: Float) {
        // Octahedral cut gemstone (pavilion + girdle + crown + highlight facet)
        box(batch, 0f, 0f, 0f, 0.24f, 0.12f, 0.20f, mainTile, emissive)
        box(batch, 0f, 0.10f, 0f, 0.16f, 0.10f, 0.14f, sheenTile, emissive + 0.10f)
        box(batch, 0f, 0.17f, 0f, 0.08f, 0.06f, 0.08f, sheenTile, emissive + 0.15f)
        box(batch, 0f, -0.10f, 0f, 0.16f, 0.10f, 0.14f, mainTile, emissive)
        box(batch, 0f, -0.17f, 0f, 0.08f, 0.06f, 0.08f, mainTile, emissive)
    }

    private fun drawCrystalCluster(batch: DynamicVoxelBatch, primaryTile: Int, baseTile: Int, emissive: Float) {
        // Three-spire crystal shard cluster
        box(batch, 0f, -0.12f, 0f, 0.24f, 0.09f, 0.22f, baseTile, emissive * 0.5f)
        box(batch, 0f, 0.06f, 0f, 0.11f, 0.30f, 0.11f, primaryTile, emissive)
        box(batch, 0f, 0.24f, 0f, 0.06f, 0.09f, 0.06f, primaryTile, emissive + 0.10f)
        box(batch, -0.10f, -0.01f, 0.04f, 0.085f, 0.20f, 0.085f, primaryTile, emissive * 0.85f)
        box(batch, 0.10f, 0.01f, -0.04f, 0.085f, 0.22f, 0.085f, baseTile, emissive * 0.85f)
    }

    private fun drawOreNugget(batch: DynamicVoxelBatch, primaryTile: Int, veinTile: Int, emissive: Float) {
        box(batch, 0f, 0f, 0f, 0.24f, 0.20f, 0.22f, primaryTile, emissive)
        box(batch, -0.09f, 0.06f, -0.06f, 0.13f, 0.13f, 0.13f, veinTile, emissive)
        box(batch, 0.10f, -0.04f, 0.07f, 0.12f, 0.12f, 0.12f, veinTile, emissive)
        box(batch, 0.03f, 0.11f, 0.04f, 0.10f, 0.09f, 0.10f, primaryTile, emissive)
    }

    private fun drawFlintChip(batch: DynamicVoxelBatch) {
        box(batch, 0f, -0.06f, 0f, 0.22f, 0.16f, 0.10f, TileId.SWATCH_PANTS)
        box(batch, 0f, 0.06f, 0f, 0.16f, 0.12f, 0.08f, TileId.SWATCH_SHADOW)
        box(batch, 0.01f, 0.15f, 0f, 0.09f, 0.09f, 0.06f, TileId.SWATCH_STONE)
    }

    private fun drawRelicDust(batch: DynamicVoxelBatch) {
        box(batch, 0f, -0.08f, 0f, 0.28f, 0.08f, 0.24f, TileId.SWATCH_GOLD, 0.45f)
        box(batch, 0f, 0f, 0f, 0.20f, 0.10f, 0.18f, TileId.GLOWSTONE, 0.65f)
        box(batch, -0.09f, 0.08f, -0.06f, 0.06f, 0.06f, 0.06f, TileId.SWATCH_GOLD, 0.80f)
        box(batch, 0.08f, 0.11f, 0.05f, 0.05f, 0.05f, 0.05f, TileId.SWATCH_WHITE, 0.85f)
    }

    private fun drawDragonScale(batch: DynamicVoxelBatch) {
        box(batch, 0f, 0f, 0f, 0.26f, 0.30f, 0.07f, TileId.DRAGON_SCALE, 0.25f)
        box(batch, 0f, -0.15f, 0f, 0.18f, 0.08f, 0.06f, TileId.DRAGON_SCALE, 0.25f)
        box(batch, 0f, 0.02f, -0.04f, 0.07f, 0.28f, 0.05f, TileId.SWATCH_VOID, 0.65f)
        box(batch, 0f, 0.16f, 0f, 0.14f, 0.06f, 0.06f, TileId.SWATCH_SHADOW)
    }

    private fun drawEnderEye(batch: DynamicVoxelBatch) {
        // Layered glowing ender sphere + vertical slit pupil
        box(batch, 0f, 0f, 0f, 0.26f, 0.26f, 0.26f, TileId.SWATCH_TIDE, 0.55f)
        box(batch, 0f, 0f, 0f, 0.30f, 0.18f, 0.18f, TileId.SWATCH_GLOW_GREEN, 0.65f)
        box(batch, 0f, 0f, -0.135f, 0.06f, 0.18f, 0.03f, TileId.SWATCH_SHADOW)
        box(batch, 0f, 0f, -0.145f, 0.03f, 0.10f, 0.02f, TileId.SWATCH_VOID, 0.85f)
    }

    private fun drawBossOrb(batch: DynamicVoxelBatch, coreTile: Int, accentTile: Int) {
        // Glowing faceted orb core + metallic arcane equator ring
        box(batch, 0f, 0f, 0f, 0.24f, 0.24f, 0.24f, coreTile, 0.72f)
        box(batch, 0f, 0f, 0f, 0.18f, 0.29f, 0.18f, accentTile, 0.55f)
        box(batch, 0f, 0f, 0f, 0.33f, 0.06f, 0.33f, TileId.SWATCH_GOLD, 0.35f)
        box(batch, 0f, 0.17f, 0f, 0.08f, 0.06f, 0.08f, TileId.SWATCH_WHITE, 0.80f)
    }

    private fun drawSeedBag(batch: DynamicVoxelBatch) {
        // Burlap pouch body + cinched leather tie + flared top + emerald sprout seal
        box(batch, 0f, -0.05f, 0f, 0.28f, 0.26f, 0.22f, TileId.SWATCH_WOOD)
        box(batch, 0f, 0.11f, 0f, 0.18f, 0.06f, 0.16f, TileId.SWATCH_HAIR)
        box(batch, 0f, 0.18f, 0f, 0.23f, 0.09f, 0.18f, TileId.OAK_PLANKS)
        box(batch, 0f, -0.03f, -0.12f, 0.09f, 0.12f, 0.04f, TileId.SWATCH_GLOW_GREEN, 0.45f)
        box(batch, -0.05f, 0.02f, -0.12f, 0.07f, 0.06f, 0.04f, TileId.OAK_LEAVES, 0.25f)
        box(batch, 0.05f, 0.02f, -0.12f, 0.07f, 0.06f, 0.04f, TileId.OAK_LEAVES, 0.25f)
    }

    private fun drawBiomeSeed(batch: DynamicVoxelBatch, primaryTile: Int, accentTile: Int) {
        // Faceted biome seed capsule + inner core + sprout leaf crest
        box(batch, 0f, -0.02f, 0f, 0.22f, 0.24f, 0.18f, primaryTile, 0.35f)
        box(batch, 0f, -0.02f, 0f, 0.15f, 0.32f, 0.14f, accentTile, 0.25f)
        box(batch, 0f, 0.18f, 0f, 0.045f, 0.12f, 0.045f, TileId.SWATCH_HAIR)
        box(batch, 0.06f, 0.21f, 0f, 0.10f, 0.055f, 0.06f, TileId.SWATCH_GLOW_GREEN, 0.35f)
    }
}
