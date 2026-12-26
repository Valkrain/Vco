package com.example.game.render

import com.example.game.core.ArmorSlot
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.core.TileId
import com.example.game.core.ToolTier

/**
 * Sculpted multi-part 3D voxel meshes for non-block items, armor, gear, and relics.
 * Uses the 14 dedicated painted cel-shaded material tiles (TileId.MAT_*) and angled
 * [DynamicVoxelBatch.addTransformedBox] geometry so held items, third-person weapons,
 * and dropped world loot all share one cohesive painted cel-shaded style.
 */
internal object ViewmodelItemMeshes {
    fun armorMatTile(itemId: Int): Int = when (itemId) {
        ItemId.LEATHER_HELMET, ItemId.LEATHER_CHEST, ItemId.LEATHER_LEGS, ItemId.LEATHER_BOOTS -> TileId.MAT_LEATHER_WRAP
        ItemId.COPPER_HELMET, ItemId.COPPER_CHEST, ItemId.COPPER_LEGS, ItemId.COPPER_BOOTS -> TileId.MAT_BRUSHED_COPPER
        ItemId.IRON_HELMET, ItemId.IRON_CHEST, ItemId.IRON_LEGS, ItemId.IRON_BOOTS -> TileId.MAT_FORGED_IRON
        ItemId.GOLD_HELMET, ItemId.GOLD_CHEST, ItemId.GOLD_LEGS, ItemId.GOLD_BOOTS -> TileId.MAT_BURNISHED_GOLD
        ItemId.DIAMOND_HELMET, ItemId.DIAMOND_CHEST, ItemId.DIAMOND_LEGS, ItemId.DIAMOND_BOOTS -> TileId.MAT_DIAMOND_CRYSTAL
        ItemId.VOID_HELMET, ItemId.VOID_CHEST, ItemId.VOID_LEGS, ItemId.VOID_BOOTS -> TileId.MAT_VOID_CRYSTAL
        ItemId.DRAGON_HELMET, ItemId.DRAGON_CHEST, ItemId.DRAGON_LEGS, ItemId.DRAGON_BOOTS -> TileId.MAT_DRAGON_SHEEN
        else -> TileId.MAT_FORGED_IRON
    }

    fun toolTierTile(tier: ToolTier): Int = when (tier) {
        ToolTier.WOOD -> TileId.MAT_TURNED_WOOD
        ToolTier.STONE -> TileId.MAT_SCULPTED_STONE
        ToolTier.COPPER -> TileId.MAT_BRUSHED_COPPER
        ToolTier.IRON -> TileId.MAT_FORGED_IRON
        ToolTier.GOLD -> TileId.MAT_BURNISHED_GOLD
        ToolTier.DIAMOND -> TileId.MAT_DIAMOND_CRYSTAL
        ToolTier.VOID -> TileId.MAT_VOID_CRYSTAL
        ToolTier.DRAGON -> TileId.MAT_DRAGON_SHEEN
        ToolTier.HAND -> TileId.MAT_CEL_SKIN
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

    fun drawBow(b: DynamicVoxelBatch, enchantGlow: Float) {
        // Stitched leather grip + curved wooden limbs + nock tips + taut string
        box(b, 0f, 0f, -0.04f, 0.085f, 0.19f, 0.095f, TileId.MAT_LEATHER_WRAP)
        rbox(b, 0f, 0.16f, -0.01f, 0.068f, 0.20f, 0.072f, 20f, 0f, 0f, TileId.MAT_TURNED_WOOD)
        rbox(b, 0f, -0.16f, -0.01f, 0.068f, 0.20f, 0.072f, -20f, 0f, 0f, TileId.MAT_TURNED_WOOD)
        rbox(b, 0f, 0.32f, 0.055f, 0.055f, 0.19f, 0.062f, 34f, 0f, 0f, TileId.MAT_TURNED_WOOD)
        rbox(b, 0f, -0.32f, 0.055f, 0.055f, 0.19f, 0.062f, -34f, 0f, 0f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0.42f, 0.12f, 0.052f, 0.07f, 0.055f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0f, -0.42f, 0.12f, 0.052f, 0.07f, 0.055f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0f, 0f, 0.145f, 0.022f, 0.82f, 0.022f, TileId.SWATCH_WHITE, enchantGlow)
    }

    fun drawFlintAndSteel(b: DynamicVoxelBatch, enchantGlow: Float) {
        val em = maxOf(enchantGlow, 0.14f)
        // Curved C-shaped forged steel striker
        box(b, -0.10f, 0.02f, 0f, 0.068f, 0.28f, 0.068f, TileId.MAT_FORGED_IRON, em)
        rbox(b, -0.02f, 0.14f, 0f, 0.19f, 0.062f, 0.068f, 0f, 0f, -10f, TileId.MAT_FORGED_IRON, em)
        rbox(b, -0.02f, -0.10f, 0f, 0.19f, 0.062f, 0.068f, 0f, 0f, 10f, TileId.MAT_FORGED_IRON, em)
        // Chiseled flint shard
        rbox(b, 0.12f, -0.03f, -0.01f, 0.11f, 0.19f, 0.085f, 0f, 14f, -12f, TileId.MAT_SCULPTED_STONE)
        rbox(b, 0.09f, 0.06f, -0.01f, 0.075f, 0.09f, 0.065f, 0f, 0f, 18f, TileId.SWATCH_SHADOW)
        // Angled warm ignition spark
        rbox(b, 0.06f, 0.03f, 0.02f, 0.055f, 0.055f, 0.055f, 45f, 45f, 0f, TileId.SWATCH_FIRE, 0.90f)
    }

    fun drawShears(b: DynamicVoxelBatch, enchantGlow: Float) {
        val em = maxOf(enchantGlow, 0.14f)
        rbox(b, -0.06f, 0.11f, 0.015f, 0.075f, 0.36f, 0.042f, 0f, 0f, 18f, TileId.MAT_FORGED_IRON, em)
        rbox(b, 0.06f, 0.11f, -0.015f, 0.075f, 0.36f, 0.042f, 0f, 0f, -18f, TileId.MAT_FORGED_IRON, em)
        box(b, 0f, -0.04f, 0f, 0.15f, 0.09f, 0.085f, TileId.MAT_BURNISHED_GOLD, em)
        rbox(b, -0.10f, -0.18f, 0f, 0.11f, 0.18f, 0.058f, 0f, 0f, 10f, TileId.MAT_CRIMSON_LACQUER)
        rbox(b, 0.10f, -0.18f, 0f, 0.11f, 0.18f, 0.058f, 0f, 0f, -10f, TileId.MAT_CRIMSON_LACQUER)
    }

    fun drawCompass(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.27f, 0.27f, 0.095f, TileId.MAT_FORGED_IRON, 0.12f)
        box(b, 0f, 0.155f, 0f, 0.085f, 0.055f, 0.045f, TileId.MAT_BURNISHED_GOLD, 0.18f)
        box(b, 0f, 0f, 0.025f, 0.19f, 0.19f, 0.06f, TileId.SWATCH_PANTS)
        rbox(b, 0.035f, 0.035f, 0.062f, 0.048f, 0.11f, 0.025f, 0f, 0f, -35f, TileId.MAT_CRIMSON_LACQUER, 0.50f)
        box(b, 0f, 0f, 0.068f, 0.052f, 0.052f, 0.03f, TileId.MAT_BURNISHED_GOLD, 0.22f)
    }

    fun drawFishingRod(b: DynamicVoxelBatch) {
        box(b, 0f, -0.28f, 0f, 0.085f, 0.17f, 0.085f, TileId.MAT_LEATHER_WRAP)
        box(b, 0.045f, -0.20f, 0.04f, 0.075f, 0.075f, 0.075f, TileId.MAT_FORGED_IRON, 0.12f)
        rbox(b, 0f, 0.02f, -0.05f, 0.062f, 0.54f, 0.062f, 10f, 0f, 0f, TileId.MAT_TURNED_WOOD)
        rbox(b, 0f, 0.30f, -0.14f, 0.042f, 0.24f, 0.042f, 22f, 0f, 0f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0.15f, -0.20f, 0.02f, 0.36f, 0.02f, TileId.SWATCH_WHITE)
        box(b, 0f, -0.04f, -0.20f, 0.055f, 0.065f, 0.055f, TileId.MAT_CRIMSON_LACQUER, 0.25f)
    }

    fun drawArmorPiece(b: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float) {
        val mat = armorMatTile(def.id)
        val trim = when (mat) {
            TileId.MAT_VOID_CRYSTAL, TileId.MAT_DRAGON_SHEEN -> TileId.MAT_EMERALD_SHEEN
            TileId.MAT_BURNISHED_GOLD -> TileId.MAT_CRIMSON_LACQUER
            else -> TileId.MAT_BURNISHED_GOLD
        }
        val em = maxOf(enchantGlow, if (mat == TileId.MAT_VOID_CRYSTAL || mat == TileId.MAT_DRAGON_SHEEN) 0.55f else 0.10f)
        when (def.armorSlot) {
            ArmorSlot.HELMET -> {
                box(b, 0f, 0.14f, 0f, 0.34f, 0.10f, 0.32f, mat, em)
                box(b, 0f, 0.02f, -0.13f, 0.34f, 0.22f, 0.06f, mat, em)
                box(b, -0.14f, 0.01f, 0f, 0.06f, 0.24f, 0.30f, mat, em)
                box(b, 0.14f, 0.01f, 0f, 0.06f, 0.24f, 0.30f, mat, em)
                box(b, 0f, 0.09f, 0.14f, 0.34f, 0.075f, 0.055f, trim, em)
                box(b, 0f, 0.01f, 0.145f, 0.07f, 0.13f, 0.05f, mat, em)
            }
            ArmorSlot.CHEST, ArmorSlot.BASE_TORSO, ArmorSlot.OUTER_TORSO -> {
                box(b, 0f, 0.02f, 0f, 0.30f, 0.34f, 0.16f, mat, em)
                rbox(b, -0.20f, 0.11f, 0f, 0.14f, 0.15f, 0.19f, 0f, 0f, 16f, mat, em)
                rbox(b, 0.20f, 0.11f, 0f, 0.14f, 0.15f, 0.19f, 0f, 0f, -16f, mat, em)
                box(b, 0f, 0.18f, 0f, 0.18f, 0.06f, 0.18f, trim, em)
                box(b, 0f, -0.13f, 0f, 0.32f, 0.07f, 0.18f, TileId.MAT_LEATHER_WRAP)
            }
            ArmorSlot.HANDS -> {
                for (side in listOf(-0.11f, 0.11f)) {
                    box(b, side, 0.02f, 0f, 0.12f, 0.18f, 0.10f, mat, em)
                    box(b, side, -0.07f, 0f, 0.13f, 0.05f, 0.11f, trim, em)
                }
            }
            ArmorSlot.LEGS -> {
                box(b, 0f, 0.14f, 0f, 0.32f, 0.09f, 0.16f, TileId.MAT_LEATHER_WRAP)
                box(b, -0.09f, -0.05f, 0f, 0.12f, 0.30f, 0.14f, mat, em)
                box(b, 0.09f, -0.05f, 0f, 0.12f, 0.30f, 0.14f, mat, em)
                box(b, -0.09f, -0.04f, 0.08f, 0.11f, 0.09f, 0.04f, trim, em)
                box(b, 0.09f, -0.04f, 0.08f, 0.11f, 0.09f, 0.04f, trim, em)
            }
            ArmorSlot.BOOTS -> {
                for (side in listOf(-0.11f, 0.11f)) {
                    box(b, side, 0.05f, -0.02f, 0.13f, 0.22f, 0.14f, mat, em)
                    box(b, side, -0.05f, 0.05f, 0.13f, 0.10f, 0.20f, mat, em)
                    box(b, side, -0.11f, 0.02f, 0.14f, 0.04f, 0.24f, TileId.MAT_LEATHER_WRAP)
                    box(b, side, 0.14f, -0.02f, 0.14f, 0.04f, 0.15f, trim, em)
                }
            }
            ArmorSlot.BACK -> {
                // Cel-shaded field backpack with top lid flap, front utility pouch, side pockets & straps
                box(b, 0f, -0.02f, 0f, 0.28f, 0.34f, 0.16f, mat, em)
                box(b, 0f, 0.12f, 0.01f, 0.295f, 0.10f, 0.175f, trim, em)
                box(b, 0f, -0.06f, 0.095f, 0.21f, 0.16f, 0.055f, TileId.MAT_WOVEN_BURLAP)
                box(b, -0.155f, -0.04f, 0f, 0.055f, 0.18f, 0.11f, TileId.MAT_LEATHER_WRAP)
                box(b, 0.155f, -0.04f, 0f, 0.055f, 0.18f, 0.11f, TileId.MAT_LEATHER_WRAP)
                box(b, -0.075f, 0.055f, 0.098f, 0.036f, 0.065f, 0.022f, TileId.MAT_BRASS)
                box(b, 0.075f, 0.055f, 0.098f, 0.036f, 0.065f, 0.022f, TileId.MAT_BRASS)
                box(b, -0.09f, -0.01f, -0.095f, 0.05f, 0.28f, 0.035f, TileId.MAT_LEATHER_WRAP)
                box(b, 0.09f, -0.01f, -0.095f, 0.05f, 0.28f, 0.035f, TileId.MAT_LEATHER_WRAP)
            }
            null -> {}
        }
    }

    fun drawNonBlockItem(b: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float) {
        when (def.id) {
            ItemId.BUCKET_EMPTY -> drawBucket(b, null, 0f, enchantGlow)
            ItemId.BUCKET_WATER -> drawBucket(b, TileId.WATER_TILE, 0.15f, enchantGlow)
            ItemId.BUCKET_LAVA -> drawBucket(b, TileId.LAVA_TILE, 0.85f, enchantGlow)
            ItemId.MILK_BUCKET -> drawBucket(b, TileId.SWATCH_WHITE, 0.10f, enchantGlow)

            ItemId.APPLE -> drawApple(b, TileId.MAT_CRIMSON_LACQUER, TileId.CORAL, 0.05f)
            ItemId.GOLDEN_APPLE -> drawApple(b, TileId.MAT_BURNISHED_GOLD, TileId.SWATCH_FIRE, maxOf(enchantGlow, 0.45f))
            ItemId.MELON_SLICE -> drawMelonSlice(b)
            ItemId.BREAD -> drawBread(b)
            ItemId.RAW_BEEF -> drawMeatCut(b, TileId.MAT_CRIMSON_LACQUER, TileId.MANGROVE_PLANKS)
            ItemId.COOKED_BEEF -> drawMeatCut(b, TileId.MAT_LEATHER_WRAP, TileId.DARK_OAK_PLANKS)
            ItemId.RAW_PORK -> drawMeatCut(b, TileId.FUR_PIG, TileId.CHERRY_LEAVES)
            ItemId.COOKED_PORK -> drawMeatCut(b, TileId.MAT_TURNED_WOOD, TileId.MAT_CEL_SKIN)
            ItemId.MUSHROOM_STEW -> drawBowl(b, stew = true)
            ItemId.RAW_COD -> drawMeatCut(b, TileId.MAT_FORGED_IRON, TileId.SWATCH_TIDE)
            ItemId.COOKED_COD -> drawMeatCut(b, TileId.MAT_TURNED_WOOD, TileId.MAT_LEATHER_WRAP)
            ItemId.RAW_SALMON -> drawMeatCut(b, TileId.FUR_PIG, TileId.CORAL)
            ItemId.COOKED_SALMON -> drawMeatCut(b, TileId.MAT_BRUSHED_COPPER, TileId.MAT_TURNED_WOOD)
            ItemId.VOID_ELIXIR -> drawVoidElixir(b, enchantGlow)

            ItemId.ARROW -> drawArrow(b)
            ItemId.STICK -> drawStick(b)
            ItemId.STRING -> drawStringSpool(b)
            ItemId.BOWL -> drawBowl(b, stew = false)
            ItemId.PAPER -> drawPaper(b)
            ItemId.BOOK -> drawBook(b)
            ItemId.GUNPOWDER -> drawPowderPile(b, TileId.MAT_SCULPTED_STONE, TileId.SWATCH_SHADOW, 0f)
            ItemId.BONE_MEAL -> drawPowderPile(b, TileId.CALCITE, TileId.SWATCH_WHITE, 0.08f)
            ItemId.WHEAT -> drawWheatSheaf(b)
            ItemId.WHEAT_SEEDS -> drawSeedCluster(b)
            ItemId.LEATHER -> drawLeatherHide(b)
            ItemId.FEATHER -> drawFeather(b)
            ItemId.SLIMEBALL -> drawSculptedBall(b, TileId.SLIME_BLOCK, TileId.MAT_EMERALD_SHEEN, 0.30f)
            ItemId.CLAY_BALL -> drawSculptedBall(b, TileId.CLAY, TileId.MAT_SCULPTED_STONE, 0f)
            ItemId.SNOWBALL -> drawSculptedBall(b, TileId.SNOW, TileId.SWATCH_WHITE, 0.08f)

            ItemId.SAPLING_OAK -> drawSapling(b, TileId.OAK_LOG_SIDE, TileId.OAK_LEAVES)
            ItemId.SAPLING_BIRCH -> drawSapling(b, TileId.BIRCH_SIDE, TileId.BIRCH_LEAVES)
            ItemId.SAPLING_SPRUCE -> drawSapling(b, TileId.SPRUCE_SIDE, TileId.SPRUCE_LEAVES)
            ItemId.SAPLING_JUNGLE -> drawSapling(b, TileId.JUNGLE_SIDE, TileId.JUNGLE_LEAVES)
            ItemId.SAPLING_MANGROVE -> drawSapling(b, TileId.MANGROVE_SIDE, TileId.MANGROVE_LEAVES)
            ItemId.SAPLING_ACACIA -> drawSapling(b, TileId.ACACIA_SIDE, TileId.ACACIA_LEAVES)
            ItemId.SAPLING_DARK_OAK -> drawSapling(b, TileId.DARK_OAK_SIDE, TileId.DARK_OAK_LEAVES)
            ItemId.SAPLING_CHERRY -> drawSapling(b, TileId.CHERRY_SIDE, TileId.CHERRY_LEAVES)
            ItemId.SAPLING_PALE_OAK -> drawSapling(b, TileId.PALE_OAK_SIDE, TileId.PALE_OAK_LEAVES)

            ItemId.IRON_INGOT -> drawIngot(b, TileId.MAT_FORGED_IRON, TileId.SWATCH_WHITE, 0.14f)
            ItemId.GOLD_INGOT -> drawIngot(b, TileId.MAT_BURNISHED_GOLD, TileId.SWATCH_FIRE, 0.22f)
            ItemId.COPPER_INGOT -> drawIngot(b, TileId.MAT_BRUSHED_COPPER, TileId.MAT_BURNISHED_GOLD, 0.14f)
            ItemId.MYTHRIL_INGOT -> drawIngot(b, TileId.MAT_DIAMOND_CRYSTAL, TileId.SWATCH_TUNIC, 0.35f)
            ItemId.BRICK -> drawIngot(b, TileId.BRICK_BLOCK, TileId.MAT_BRUSHED_COPPER, 0f)

            ItemId.COAL -> drawOreNugget(b, TileId.SWATCH_SHADOW, TileId.MAT_SCULPTED_STONE, 0f)
            ItemId.REDSTONE -> drawCrystalCluster(b, TileId.MAT_CRIMSON_LACQUER, TileId.REDSTONE_ORE, 0.55f)
            ItemId.LAPIS -> drawFacetedGem(b, TileId.MAT_TUNIC_CUFF, TileId.MAT_DIAMOND_CRYSTAL, 0.22f)
            ItemId.DIAMOND -> drawFacetedGem(b, TileId.MAT_DIAMOND_CRYSTAL, TileId.SWATCH_WHITE, 0.45f)
            ItemId.EMERALD -> drawFacetedGem(b, TileId.MAT_EMERALD_SHEEN, TileId.EMERALD_ORE, 0.45f)
            ItemId.QUARTZ -> drawCrystalCluster(b, TileId.SWATCH_WHITE, TileId.CALCITE, 0.15f)
            ItemId.AMETHYST_SHARD -> drawCrystalCluster(b, TileId.MAT_VOID_CRYSTAL, TileId.AMETHYST, 0.52f)
            ItemId.FLINT -> drawFlintChip(b)
            ItemId.RAW_COPPER -> drawOreNugget(b, TileId.MAT_BRUSHED_COPPER, TileId.MAT_EMERALD_SHEEN, 0.08f)
            ItemId.RAW_IRON -> drawOreNugget(b, TileId.MAT_FORGED_IRON, TileId.MAT_SCULPTED_STONE, 0.08f)
            ItemId.RAW_GOLD -> drawOreNugget(b, TileId.MAT_BURNISHED_GOLD, TileId.MAT_SCULPTED_STONE, 0.18f)
            ItemId.VOID_SHARD -> drawCrystalCluster(b, TileId.MAT_VOID_CRYSTAL, TileId.MAT_DRAGON_SHEEN, 0.72f)
            ItemId.RELIC_DUST -> drawPowderPile(b, TileId.MAT_BURNISHED_GOLD, TileId.GLOWSTONE, 0.55f)
            ItemId.DRAGON_SCALE -> drawDragonScale(b)

            ItemId.ENDER_EYE -> drawEnderEye(b)
            ItemId.ORB_MEADOW -> drawBossOrb(b, TileId.MAT_EMERALD_SHEEN, TileId.MOSS)
            ItemId.ORB_CAVERN -> drawBossOrb(b, TileId.MAT_DIAMOND_CRYSTAL, TileId.MAT_FORGED_IRON)
            ItemId.ORB_OASIS -> drawBossOrb(b, TileId.SWATCH_TIDE, TileId.PRISMARINE)
            ItemId.ORB_NETHER -> drawBossOrb(b, TileId.MAT_BRUSHED_COPPER, TileId.MAGMA)
            ItemId.ORB_VOID -> drawBossOrb(b, TileId.MAT_VOID_CRYSTAL, TileId.MAT_DRAGON_SHEEN)

            ItemId.RANDOM_SEED_BAG -> drawSeedBag(b)
            ItemId.BIOME_SEED_PLAINS -> drawBiomeSeed(b, TileId.MAT_EMERALD_SHEEN, TileId.MOSS)
            ItemId.BIOME_SEED_DESERT -> drawBiomeSeed(b, TileId.MAT_BURNISHED_GOLD, TileId.SANDSTONE)
            ItemId.BIOME_SEED_TAIGA -> drawBiomeSeed(b, TileId.MAT_DIAMOND_CRYSTAL, TileId.SPRUCE_LEAVES)
            ItemId.BIOME_SEED_SWAMP -> drawBiomeSeed(b, TileId.MUD, TileId.MAT_EMERALD_SHEEN)
            ItemId.BIOME_SEED_JUNGLE -> drawBiomeSeed(b, TileId.JUNGLE_LEAVES, TileId.MAT_EMERALD_SHEEN)
            ItemId.BIOME_SEED_OCEAN -> drawBiomeSeed(b, TileId.SWATCH_TIDE, TileId.PRISMARINE)

            else -> drawFacetedGem(b, TileId.MAT_BURNISHED_GOLD, TileId.SWATCH_WHITE, maxOf(enchantGlow, 0.25f))
        }
    }

    private fun drawBucket(b: DynamicVoxelBatch, fillTile: Int?, fillEm: Float, enchantGlow: Float) {
        val em = maxOf(enchantGlow, 0.08f)
        box(b, 0f, -0.15f, 0f, 0.24f, 0.05f, 0.24f, TileId.MAT_SCULPTED_STONE, em)
        box(b, -0.13f, 0.01f, 0f, 0.045f, 0.30f, 0.28f, TileId.MAT_FORGED_IRON, em)
        box(b, 0.13f, 0.01f, 0f, 0.045f, 0.30f, 0.28f, TileId.MAT_FORGED_IRON, em)
        box(b, 0f, 0.01f, -0.13f, 0.28f, 0.30f, 0.045f, TileId.MAT_FORGED_IRON, em)
        box(b, 0f, 0.01f, 0.13f, 0.28f, 0.30f, 0.045f, TileId.MAT_FORGED_IRON, em)
        box(b, 0f, 0.16f, 0.145f, 0.32f, 0.04f, 0.04f, TileId.MAT_FORGED_IRON, em)
        box(b, 0f, 0.16f, -0.145f, 0.32f, 0.04f, 0.04f, TileId.MAT_FORGED_IRON, em)
        box(b, -0.15f, 0.22f, 0f, 0.03f, 0.14f, 0.03f, TileId.MAT_SCULPTED_STONE)
        box(b, 0.15f, 0.22f, 0f, 0.03f, 0.14f, 0.03f, TileId.MAT_SCULPTED_STONE)
        box(b, 0f, 0.29f, 0f, 0.32f, 0.032f, 0.032f, TileId.MAT_SCULPTED_STONE)
        if (fillTile != null) box(b, 0f, 0.04f, 0f, 0.22f, 0.22f, 0.22f, fillTile, fillEm)
        else box(b, 0f, -0.09f, 0f, 0.21f, 0.05f, 0.21f, TileId.SWATCH_PANTS)
    }

    private fun drawApple(b: DynamicVoxelBatch, primary: Int, accent: Int, em: Float) {
        box(b, 0f, 0.01f, 0f, 0.24f, 0.22f, 0.24f, primary, em)
        box(b, 0f, 0.02f, 0f, 0.28f, 0.16f, 0.20f, accent, em)
        box(b, 0f, 0.02f, 0f, 0.20f, 0.16f, 0.28f, primary, em)
        rbox(b, 0f, 0.16f, 0f, 0.042f, 0.11f, 0.042f, 0f, 0f, -12f, TileId.MAT_LEATHER_WRAP)
        rbox(b, 0.08f, 0.18f, 0.02f, 0.12f, 0.042f, 0.068f, 0f, 0f, 22f, TileId.OAK_LEAVES, if (em > 0.3f) 0.22f else 0f)
    }

    private fun drawMelonSlice(b: DynamicVoxelBatch) {
        box(b, 0f, -0.10f, 0f, 0.32f, 0.06f, 0.09f, TileId.MELON_SIDE)
        box(b, 0f, -0.05f, 0f, 0.28f, 0.04f, 0.085f, TileId.SWATCH_WHITE)
        box(b, 0f, 0.03f, 0f, 0.24f, 0.12f, 0.08f, TileId.MAT_CRIMSON_LACQUER)
        box(b, 0f, 0.12f, 0f, 0.14f, 0.08f, 0.075f, TileId.MAT_CRIMSON_LACQUER)
        box(b, -0.05f, 0.03f, 0.045f, 0.03f, 0.03f, 0.02f, TileId.SWATCH_SHADOW)
        box(b, 0.05f, 0.06f, 0.045f, 0.03f, 0.03f, 0.02f, TileId.SWATCH_SHADOW)
    }

    private fun drawBread(b: DynamicVoxelBatch) {
        box(b, 0f, -0.04f, 0f, 0.38f, 0.14f, 0.20f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0.05f, 0f, 0.32f, 0.10f, 0.16f, TileId.OAK_PLANKS)
        rbox(b, -0.09f, 0.10f, 0f, 0.045f, 0.03f, 0.14f, 0f, 18f, 0f, TileId.MAT_BURNISHED_GOLD)
        rbox(b, 0.02f, 0.10f, 0f, 0.045f, 0.03f, 0.14f, 0f, 18f, 0f, TileId.MAT_BURNISHED_GOLD)
        rbox(b, 0.11f, 0.10f, 0f, 0.04f, 0.03f, 0.12f, 0f, 18f, 0f, TileId.MAT_BURNISHED_GOLD)
    }

    private fun drawMeatCut(b: DynamicVoxelBatch, body: Int, edge: Int) {
        box(b, 0f, 0f, 0f, 0.32f, 0.10f, 0.24f, body)
        box(b, 0.06f, 0.01f, -0.04f, 0.22f, 0.09f, 0.18f, edge)
        box(b, -0.09f, 0.02f, 0.05f, 0.09f, 0.08f, 0.08f, TileId.SWATCH_WHITE)
    }

    private fun drawVoidElixir(b: DynamicVoxelBatch, enchantGlow: Float) {
        val em = maxOf(enchantGlow, 0.72f)
        box(b, 0f, -0.06f, 0f, 0.24f, 0.22f, 0.24f, TileId.VOID_GLASS, 0.2f)
        box(b, 0f, -0.07f, 0f, 0.18f, 0.16f, 0.18f, TileId.MAT_EMERALD_SHEEN, em)
        box(b, 0f, 0.01f, 0f, 0.15f, 0.06f, 0.15f, TileId.MAT_VOID_CRYSTAL, em)
        box(b, 0f, 0.11f, 0f, 0.11f, 0.12f, 0.11f, TileId.SWATCH_WHITE, 0.12f)
        box(b, 0f, 0.19f, 0f, 0.085f, 0.07f, 0.085f, TileId.MAT_TURNED_WOOD)
    }

    private fun drawArrow(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.042f, 0.66f, 0.042f, TileId.MAT_TURNED_WOOD)
        rbox(b, 0f, 0.35f, 0f, 0.10f, 0.10f, 0.045f, 0f, 0f, 45f, TileId.MAT_FORGED_IRON, 0.14f)
        box(b, 0f, -0.28f, 0f, 0.16f, 0.13f, 0.028f, TileId.SWATCH_WHITE)
        box(b, 0f, -0.28f, 0f, 0.028f, 0.13f, 0.16f, TileId.SWATCH_WHITE)
    }

    private fun drawStick(b: DynamicVoxelBatch) {
        box(b, 0f, -0.20f, 0f, 0.072f, 0.24f, 0.072f, TileId.MAT_LEATHER_WRAP)
        box(b, 0.01f, 0.02f, 0f, 0.066f, 0.26f, 0.066f, TileId.MAT_TURNED_WOOD)
        box(b, 0.02f, 0.22f, 0f, 0.055f, 0.18f, 0.055f, TileId.MAT_TURNED_WOOD)
        rbox(b, -0.05f, 0.08f, 0f, 0.08f, 0.04f, 0.04f, 0f, 0f, 34f, TileId.MAT_LEATHER_WRAP)
    }

    private fun drawStringSpool(b: DynamicVoxelBatch) {
        box(b, 0f, -0.12f, 0f, 0.22f, 0.045f, 0.22f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0.12f, 0f, 0.22f, 0.045f, 0.22f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, 0f, 0f, 0.17f, 0.20f, 0.17f, TileId.SWATCH_WHITE)
        rbox(b, 0.11f, -0.04f, 0.06f, 0.036f, 0.16f, 0.036f, 0f, 0f, -15f, TileId.SWATCH_WHITE)
    }

    private fun drawBowl(b: DynamicVoxelBatch, stew: Boolean) {
        box(b, 0f, -0.08f, 0f, 0.24f, 0.05f, 0.24f, TileId.MAT_LEATHER_WRAP)
        box(b, -0.13f, -0.01f, 0f, 0.05f, 0.14f, 0.28f, TileId.MAT_TURNED_WOOD)
        box(b, 0.13f, -0.01f, 0f, 0.05f, 0.14f, 0.28f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, -0.01f, -0.13f, 0.28f, 0.14f, 0.05f, TileId.MAT_TURNED_WOOD)
        box(b, 0f, -0.01f, 0.13f, 0.28f, 0.14f, 0.05f, TileId.MAT_TURNED_WOOD)
        if (stew) {
            box(b, 0f, 0.02f, 0f, 0.22f, 0.08f, 0.22f, TileId.MAT_CEL_SKIN)
            box(b, -0.04f, 0.06f, 0.02f, 0.06f, 0.04f, 0.06f, TileId.MAT_CRIMSON_LACQUER)
            box(b, 0.05f, 0.06f, -0.03f, 0.06f, 0.04f, 0.06f, TileId.MAT_LEATHER_WRAP)
        }
    }

    private fun drawPaper(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.30f, 0.36f, 0.032f, TileId.SWATCH_WHITE, 0.06f)
        for (y in listOf(0.08f, 0f, -0.08f)) {
            box(b, 0f, y, 0.02f, 0.22f, 0.028f, 0.01f, TileId.MAT_SCULPTED_STONE)
        }
    }

    private fun drawBook(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.28f, 0.34f, 0.10f, TileId.MAT_LEATHER_WRAP)
        box(b, 0.03f, 0f, 0f, 0.23f, 0.30f, 0.075f, TileId.SWATCH_WHITE)
        box(b, -0.12f, 0f, 0f, 0.06f, 0.35f, 0.11f, TileId.MAT_CRIMSON_LACQUER)
        box(b, -0.08f, 0f, 0.056f, 0.025f, 0.30f, 0.015f, TileId.MAT_BURNISHED_GOLD, 0.22f)
    }

    private fun drawPowderPile(b: DynamicVoxelBatch, primary: Int, accent: Int, em: Float) {
        box(b, 0f, -0.09f, 0f, 0.30f, 0.09f, 0.26f, primary, em)
        box(b, 0f, -0.01f, 0f, 0.22f, 0.10f, 0.20f, accent, em + 0.06f)
        box(b, 0f, 0.07f, 0f, 0.12f, 0.08f, 0.12f, accent, em + 0.12f)
        rbox(b, -0.10f, -0.04f, 0.10f, 0.055f, 0.055f, 0.055f, 25f, 15f, 0f, primary, em + 0.1f)
    }

    private fun drawWheatSheaf(b: DynamicVoxelBatch) {
        rbox(b, -0.07f, 0f, 0f, 0.062f, 0.48f, 0.062f, 0f, 0f, 8f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0f, 0.04f, -0.04f, 0.068f, 0.52f, 0.068f, TileId.MAT_BURNISHED_GOLD)
        rbox(b, 0.07f, -0.01f, 0.03f, 0.062f, 0.46f, 0.062f, 0f, 0f, -8f, TileId.OAK_PLANKS)
        box(b, 0f, -0.06f, 0f, 0.22f, 0.065f, 0.16f, TileId.MAT_LEATHER_WRAP)
        box(b, -0.09f, 0.25f, 0f, 0.09f, 0.13f, 0.09f, TileId.MAT_BURNISHED_GOLD, 0.12f)
        box(b, 0.04f, 0.29f, -0.03f, 0.09f, 0.14f, 0.09f, TileId.MAT_BURNISHED_GOLD, 0.12f)
    }

    private fun drawSeedCluster(b: DynamicVoxelBatch) {
        rbox(b, -0.08f, -0.02f, 0.03f, 0.09f, 0.11f, 0.07f, 0f, 0f, 16f, TileId.OAK_LEAVES)
        rbox(b, 0.06f, 0.03f, -0.02f, 0.09f, 0.12f, 0.07f, 0f, 0f, -14f, TileId.MAT_EMERALD_SHEEN)
        box(b, 0f, -0.06f, 0.06f, 0.08f, 0.10f, 0.07f, TileId.MAT_BURNISHED_GOLD)
        box(b, 0.08f, -0.05f, -0.06f, 0.08f, 0.09f, 0.07f, TileId.OAK_LEAVES)
    }

    private fun drawLeatherHide(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.30f, 0.26f, 0.055f, TileId.MAT_LEATHER_WRAP)
        rbox(b, -0.14f, 0.08f, 0.01f, 0.10f, 0.12f, 0.05f, 0f, 0f, 18f, TileId.MAT_LEATHER_WRAP)
        rbox(b, 0.14f, -0.08f, 0.01f, 0.10f, 0.12f, 0.05f, 0f, 0f, 18f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, 0f, 0.032f, 0.22f, 0.18f, 0.025f, TileId.MAT_TURNED_WOOD)
    }

    private fun drawFeather(b: DynamicVoxelBatch) {
        rbox(b, -0.02f, -0.18f, 0f, 0.034f, 0.28f, 0.034f, 0f, 0f, -18f, TileId.MAT_FORGED_IRON)
        rbox(b, 0.01f, 0.04f, 0f, 0.13f, 0.32f, 0.032f, 0f, 0f, -18f, TileId.SWATCH_WHITE, 0.08f)
        rbox(b, 0.06f, 0.18f, 0f, 0.10f, 0.18f, 0.028f, 0f, 0f, -20f, TileId.SWATCH_WHITE, 0.10f)
    }

    private fun drawSculptedBall(b: DynamicVoxelBatch, primary: Int, hi: Int, em: Float) {
        box(b, 0f, 0f, 0f, 0.24f, 0.24f, 0.24f, primary, em)
        rbox(b, 0f, 0f, 0f, 0.22f, 0.22f, 0.22f, 45f, 35f, 0f, hi, em + 0.08f)
    }

    private fun drawSapling(b: DynamicVoxelBatch, logTile: Int, leafTile: Int) {
        box(b, 0f, -0.22f, 0f, 0.14f, 0.06f, 0.14f, TileId.DIRT)
        box(b, 0f, -0.06f, 0f, 0.075f, 0.28f, 0.075f, logTile)
        rbox(b, 0.07f, 0.02f, 0f, 0.09f, 0.042f, 0.042f, 0f, 0f, 28f, logTile)
        box(b, 0f, 0.11f, 0f, 0.28f, 0.14f, 0.26f, leafTile)
        box(b, -0.04f, 0.21f, 0.02f, 0.20f, 0.12f, 0.20f, leafTile)
        box(b, 0.03f, 0.29f, -0.02f, 0.12f, 0.08f, 0.12f, leafTile)
    }

    private fun drawIngot(b: DynamicVoxelBatch, mainTile: Int, sheenTile: Int, em: Float) {
        box(b, 0f, -0.055f, 0f, 0.36f, 0.09f, 0.20f, mainTile, em)
        box(b, 0f, 0.025f, 0f, 0.30f, 0.08f, 0.16f, mainTile, em + 0.04f)
        box(b, 0f, 0.075f, 0f, 0.22f, 0.035f, 0.10f, sheenTile, em + 0.10f)
    }

    private fun drawFacetedGem(b: DynamicVoxelBatch, mainTile: Int, sheenTile: Int, em: Float) {
        rbox(b, 0f, 0f, 0f, 0.22f, 0.22f, 0.22f, 45f, 0f, 45f, mainTile, em)
        rbox(b, 0f, 0.09f, 0f, 0.14f, 0.14f, 0.14f, 45f, 0f, 45f, sheenTile, em + 0.12f)
    }

    private fun drawCrystalCluster(b: DynamicVoxelBatch, primary: Int, base: Int, em: Float) {
        box(b, 0f, -0.12f, 0f, 0.24f, 0.09f, 0.22f, base, em * 0.5f)
        rbox(b, 0f, 0.07f, 0f, 0.105f, 0.32f, 0.105f, 0f, 20f, 0f, primary, em)
        rbox(b, -0.10f, 0.00f, 0.04f, 0.082f, 0.22f, 0.082f, 10f, 0f, 24f, primary, em * 0.9f)
        rbox(b, 0.10f, 0.02f, -0.04f, 0.082f, 0.24f, 0.082f, -10f, 0f, -22f, base, em * 0.9f)
    }

    private fun drawOreNugget(b: DynamicVoxelBatch, primary: Int, vein: Int, em: Float) {
        box(b, 0f, 0f, 0f, 0.24f, 0.20f, 0.22f, primary, em)
        rbox(b, -0.09f, 0.06f, 0.06f, 0.13f, 0.13f, 0.13f, 18f, 22f, 0f, vein, em)
        rbox(b, 0.10f, -0.04f, -0.06f, 0.12f, 0.12f, 0.12f, -15f, 14f, 20f, vein, em)
    }

    private fun drawFlintChip(b: DynamicVoxelBatch) {
        rbox(b, 0f, -0.05f, 0f, 0.22f, 0.16f, 0.095f, 0f, 0f, 12f, TileId.MAT_SCULPTED_STONE)
        rbox(b, 0.01f, 0.07f, 0f, 0.15f, 0.12f, 0.075f, 0f, 0f, -18f, TileId.SWATCH_SHADOW)
    }

    private fun drawDragonScale(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.26f, 0.30f, 0.07f, TileId.MAT_DRAGON_SHEEN, 0.30f)
        rbox(b, 0f, -0.14f, 0f, 0.16f, 0.14f, 0.065f, 0f, 0f, 45f, TileId.MAT_DRAGON_SHEEN, 0.30f)
        box(b, 0f, 0.02f, 0.04f, 0.065f, 0.28f, 0.045f, TileId.MAT_VOID_CRYSTAL, 0.65f)
    }

    private fun drawEnderEye(b: DynamicVoxelBatch) {
        box(b, 0f, 0f, 0f, 0.26f, 0.26f, 0.26f, TileId.SWATCH_TIDE, 0.55f)
        rbox(b, 0f, 0f, 0f, 0.22f, 0.22f, 0.22f, 45f, 45f, 0f, TileId.MAT_EMERALD_SHEEN, 0.65f)
        box(b, 0f, 0f, 0.138f, 0.06f, 0.18f, 0.03f, TileId.SWATCH_SHADOW)
        box(b, 0f, 0f, 0.148f, 0.03f, 0.10f, 0.02f, TileId.MAT_VOID_CRYSTAL, 0.90f)
    }

    private fun drawBossOrb(b: DynamicVoxelBatch, coreTile: Int, accentTile: Int) {
        box(b, 0f, 0f, 0f, 0.24f, 0.24f, 0.24f, coreTile, 0.72f)
        rbox(b, 0f, 0f, 0f, 0.20f, 0.20f, 0.20f, 45f, 45f, 0f, accentTile, 0.55f)
        rbox(b, 0f, 0f, 0f, 0.36f, 0.055f, 0.36f, 18f, 0f, 12f, TileId.MAT_BURNISHED_GOLD, 0.35f)
    }

    private fun drawSeedBag(b: DynamicVoxelBatch) {
        box(b, 0f, -0.05f, 0f, 0.28f, 0.26f, 0.22f, TileId.MAT_WOVEN_BURLAP)
        box(b, 0f, 0.11f, 0f, 0.18f, 0.06f, 0.16f, TileId.MAT_LEATHER_WRAP)
        box(b, 0f, 0.18f, 0f, 0.23f, 0.09f, 0.18f, TileId.MAT_WOVEN_BURLAP)
        box(b, 0f, -0.03f, 0.12f, 0.09f, 0.12f, 0.04f, TileId.MAT_EMERALD_SHEEN, 0.45f)
        rbox(b, -0.05f, 0.03f, 0.12f, 0.075f, 0.055f, 0.04f, 0f, 0f, 24f, TileId.OAK_LEAVES, 0.25f)
        rbox(b, 0.05f, 0.03f, 0.12f, 0.075f, 0.055f, 0.04f, 0f, 0f, -24f, TileId.OAK_LEAVES, 0.25f)
    }

    private fun drawBiomeSeed(b: DynamicVoxelBatch, primary: Int, accent: Int) {
        box(b, 0f, -0.02f, 0f, 0.22f, 0.24f, 0.18f, primary, 0.35f)
        rbox(b, 0f, -0.02f, 0f, 0.17f, 0.28f, 0.15f, 0f, 45f, 0f, accent, 0.25f)
        box(b, 0f, 0.18f, 0f, 0.045f, 0.12f, 0.045f, TileId.MAT_LEATHER_WRAP)
        rbox(b, 0.06f, 0.21f, 0f, 0.11f, 0.05f, 0.06f, 0f, 0f, 24f, TileId.MAT_EMERALD_SHEEN, 0.35f)
    }
}
