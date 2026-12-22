package com.example.game.core

import kotlin.math.abs
import kotlin.random.Random

/**
 * World-space record for a rare biome-landmark loot chest committed alongside chunk blocks.
 */
data class BiomeChestSpawn(
    val x: Int,
    val y: Int,
    val z: Int,
    val facing: Int,
    val slots: List<InventorySlot>,
)

/**
 * Builds truly rare (~10% roll chance, skipped on 7×7 footprints) biome-themed mini-landmarks
 * and optional tucked/buried loot chests populated strictly with biome-authentic supplies.
 */
internal object BiomeLandmarkGenerator {

    private const val CHEST_INSIDE_LANDMARK_CHANCE = 0.68f

    fun tryPlaceRareLandmark(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        subTheme: BiomeSubTheme,
        rng: Random,
    ): BiomeChestSpawn? {
        if (canvas.width < 9 && canvas.depth < 9) return null

        val anchor = findLandmarkAnchor(canvas, shape, rng) ?: return null
        val (ax, ay, az) = anchor
        val includeChest = rng.nextFloat() < CHEST_INSIDE_LANDMARK_CHANCE

        return when (canvas.kind) {
            BiomeKind.PLAINS_MEADOW -> buildPlainsCairnOrWell(canvas, ax, ay, az, includeChest, rng)
            BiomeKind.DESERT_OASIS -> buildDesertObeliskShrine(canvas, ax, ay, az, includeChest, rng)
            BiomeKind.SNOWY_TAIGA -> buildTaigaGlacialCairn(canvas, ax, ay, az, includeChest, rng)
            BiomeKind.SWAMP_BOG -> buildSwampBogShrine(canvas, ax, ay, az, includeChest, rng)
            BiomeKind.JUNGLE_CANOPY -> buildJungleOvergrownRelic(canvas, ax, ay, az, includeChest, rng)
            BiomeKind.OCEAN_REEF -> buildOceanSunkenMonument(canvas, shape, includeChest, rng)
        }
    }

    private fun findLandmarkAnchor(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        rng: Random,
    ): Triple<Int, Int, Int>? {
        val candidates = ArrayList<Triple<Int, Int, Int>>()
        for (lz in 3 until (canvas.depth - 1)) {
            for (lx in (-canvas.halfW + 1)..(canvas.halfW - 1)) {
                if (!shape.isInterior(lx, lz)) continue
                val topY = shape.topY(lx, lz)
                val base = canvas.get(lx, topY, lz)
                if (base == BlockId.AIR || base == BlockId.WATER || !BlockRegistry.isSolid(base)) continue
                // Require flat base & clear headroom so landmark never floats on slopes or clips trees
                var clear = true
                for (dx in -1..1) {
                    for (dz in -1..1) {
                        if (!shape.inMask(lx + dx, lz + dz)) {
                            clear = false
                            break
                        }
                        if (dz >= 0 && shape.topY(lx + dx, lz + dz) != topY) {
                            clear = false
                            break
                        }
                        val b = canvas.get(lx + dx, topY + 1, lz + dz)
                        if (b != BlockId.AIR && b != BlockId.SHORT_GRASS && b != BlockId.FERN &&
                            b != BlockId.POPPY && b != BlockId.DANDELION && b != BlockId.MOSS_CARPET
                        ) {
                            clear = false
                            break
                        }
                    }
                    if (!clear) break
                }
                if (clear && topY + 3 <= canvas.maxLy) {
                    candidates.add(Triple(lx, topY, lz))
                }
            }
        }
        if (candidates.isEmpty()) return null
        return candidates[rng.nextInt(candidates.size)]
    }

    private fun placeChestAt(
        canvas: BiomeLocalCanvas,
        lx: Int,
        ly: Int,
        lz: Int,
        localFaceDx: Int,
        localFaceDz: Int,
        rng: Random,
    ): BiomeChestSpawn? {
        if (!canvas.inLocalBounds(lx, ly, lz)) return null
        if (!canvas.set(lx, ly, lz, BlockId.CHEST)) return null
        val (wx, wy, wz) = canvas.worldCoord(lx, ly, lz)
        val facing = canvas.localDirectionToWorldFacing(localFaceDx, localFaceDz)
        val loot = rollBiomeLoot(canvas.kind, rng)
        return BiomeChestSpawn(wx, wy, wz, facing, loot)
    }

    // 1. Plains Meadow: Mossy Cobblestone cairn & timber post with tucked supply chest
    private fun buildPlainsCairnOrWell(
        canvas: BiomeLocalCanvas,
        ax: Int,
        ay: Int,
        az: Int,
        includeChest: Boolean,
        rng: Random,
    ): BiomeChestSpawn? {
        for (dx in -1..1) for (dz in -1..1) {
            if (abs(dx) + abs(dz) <= 1) {
                canvas.set(ax + dx, ay, az + dz, if ((dx + dz) % 2 == 0) BlockId.COBBLESTONE else BlockId.MOSS)
            }
        }
        canvas.set(ax - 1, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax + 1, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax, ay + 2, az + 1, BlockId.OAK_PLANKS)
        canvas.set(ax - 1, ay + 2, az + 1, BlockId.OAK_PLANKS)
        canvas.set(ax + 1, ay + 2, az + 1, BlockId.OAK_PLANKS)
        return if (includeChest) {
            placeChestAt(canvas, ax, ay + 1, az, localFaceDx = 0, localFaceDz = -1, rng = rng)
        } else {
            canvas.set(ax, ay + 1, az, BlockId.PUMPKIN)
            null
        }
    }

    // 2. Desert Oasis: Half-buried Sandstone obelisk shrine with sand-tucked treasure chest
    private fun buildDesertObeliskShrine(
        canvas: BiomeLocalCanvas,
        ax: Int,
        ay: Int,
        az: Int,
        includeChest: Boolean,
        rng: Random,
    ): BiomeChestSpawn? {
        for (dx in -1..1) for (dz in -1..1) {
            canvas.set(ax + dx, ay, az + dz, BlockId.SANDSTONE)
        }
        canvas.set(ax, ay + 1, az + 1, BlockId.SANDSTONE)
        canvas.set(ax, ay + 2, az + 1, BlockId.SANDSTONE)
        canvas.set(ax, ay + 3, az + 1, BlockId.SANDSTONE)
        canvas.set(ax - 1, ay + 1, az + 1, BlockId.SANDSTONE)
        canvas.set(ax + 1, ay + 1, az + 1, BlockId.SANDSTONE)

        if (!includeChest) return null
        val buried = rng.nextFloat() < 0.55f && ay - 1 >= canvas.minLy + 1 && canvas.isSolid(ax, ay - 2, az)
        return if (buried) {
            // Lightly buried 1 block beneath Red Sand / Sand marker at shrine base
            canvas.set(ax, ay, az, BlockId.RED_SAND)
            placeChestAt(canvas, ax, ay - 1, az, localFaceDx = 0, localFaceDz = -1, rng = rng)
        } else {
            placeChestAt(canvas, ax, ay + 1, az, localFaceDx = 0, localFaceDz = -1, rng = rng)
        }
    }

    // 3. Snowy Taiga: Glacial Blue/Packed Ice stone cairn with frostbound cache chest
    private fun buildTaigaGlacialCairn(
        canvas: BiomeLocalCanvas,
        ax: Int,
        ay: Int,
        az: Int,
        includeChest: Boolean,
        rng: Random,
    ): BiomeChestSpawn? {
        canvas.set(ax - 1, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax + 1, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax - 1, ay + 2, az + 1, BlockId.PACKED_ICE)
        canvas.set(ax + 1, ay + 2, az + 1, BlockId.PACKED_ICE)
        canvas.set(ax, ay + 3, az + 1, BlockId.BLUE_ICE)
        canvas.set(ax - 1, ay + 3, az + 1, BlockId.PACKED_ICE)
        canvas.set(ax + 1, ay + 3, az + 1, BlockId.PACKED_ICE)

        return if (includeChest) {
            placeChestAt(canvas, ax, ay + 1, az, localFaceDx = 0, localFaceDz = -1, rng = rng)
        } else {
            canvas.set(ax, ay + 1, az + 1, BlockId.BLUE_ICE)
            null
        }
    }

    // 4. Swamp Bog: Mossy Tuff & Cobbled Deepslate bog altar with sunken/tucked chest
    private fun buildSwampBogShrine(
        canvas: BiomeLocalCanvas,
        ax: Int,
        ay: Int,
        az: Int,
        includeChest: Boolean,
        rng: Random,
    ): BiomeChestSpawn? {
        for (dx in -1..1) for (dz in -1..1) {
            if (abs(dx) + abs(dz) <= 1) {
                canvas.set(ax + dx, ay, az + dz, BlockId.COBBLED_DEEPSLATE)
            }
        }
        canvas.set(ax - 1, ay + 1, az + 1, BlockId.TUFF)
        canvas.set(ax + 1, ay + 1, az + 1, BlockId.TUFF)
        canvas.set(ax, ay + 1, az + 1, BlockId.MOSS)
        canvas.set(ax, ay + 2, az + 1, BlockId.MOSS_CARPET)

        return if (includeChest) {
            placeChestAt(canvas, ax, ay + 1, az, localFaceDx = 0, localFaceDz = -1, rng = rng)
        } else {
            canvas.set(ax, ay + 1, az, BlockId.RED_MUSHROOM)
            null
        }
    }

    // 5. Jungle Canopy: Overgrown Cobblestone temple steps with relic chest
    private fun buildJungleOvergrownRelic(
        canvas: BiomeLocalCanvas,
        ax: Int,
        ay: Int,
        az: Int,
        includeChest: Boolean,
        rng: Random,
    ): BiomeChestSpawn? {
        for (dx in -1..1) for (dz in -1..1) {
            canvas.set(ax + dx, ay, az + dz, if ((dx + dz) % 2 == 0) BlockId.COBBLESTONE else BlockId.MOSS)
        }
        canvas.set(ax - 1, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax + 1, ay + 1, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax - 1, ay + 2, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax + 1, ay + 2, az + 1, BlockId.COBBLESTONE)
        canvas.set(ax, ay + 2, az + 1, BlockId.MOSS)
        canvas.set(ax, ay + 3, az + 1, BlockId.MOSS_CARPET)

        return if (includeChest) {
            placeChestAt(canvas, ax, ay + 1, az, localFaceDx = 0, localFaceDz = -1, rng = rng)
        } else {
            canvas.set(ax, ay + 1, az, BlockId.MELON)
            null
        }
    }

    // 6. Ocean Reef: Sunken Prismarine monument pillar with dry rim or seafloor treasure chest
    private fun buildOceanSunkenMonument(
        canvas: BiomeLocalCanvas,
        shape: IslandTerrainShape,
        includeChest: Boolean,
        rng: Random,
    ): BiomeChestSpawn? {
        // Prefer the far rim for a proud prismarine ruin arch + optional chest
        val farZ = (canvas.depth - 2).coerceAtLeast(3)
        val ax = 0
        if (!shape.inMask(ax, farZ)) return null
        canvas.set(ax - 1, 0, farZ, BlockId.PRISMARINE)
        canvas.set(ax, 0, farZ, BlockId.CALCITE)
        canvas.set(ax + 1, 0, farZ, BlockId.PRISMARINE)
        canvas.set(ax - 1, 1, farZ, BlockId.PRISMARINE)
        canvas.set(ax + 1, 1, farZ, BlockId.PRISMARINE)
        canvas.set(ax - 1, 2, farZ, BlockId.PRISMARINE)
        canvas.set(ax + 1, 2, farZ, BlockId.PRISMARINE)
        if (canvas.maxLy >= 3) {
            canvas.set(ax - 1, 3, farZ, BlockId.PRISMARINE)
            canvas.set(ax, 3, farZ, BlockId.CALCITE)
            canvas.set(ax + 1, 3, farZ, BlockId.PRISMARINE)
        }
        return if (includeChest) {
            placeChestAt(canvas, ax, 1, farZ, localFaceDx = 0, localFaceDz = -1, rng = rng)
        } else {
            canvas.set(ax, 1, farZ, BlockId.CORAL)
            null
        }
    }

    /**
     * Rolls 3 to 5 balanced, biome-pure loot stacks for a rare landmark chest.
     */
    fun rollBiomeLoot(kind: BiomeKind, rng: Random): List<InventorySlot> {
        val pool: List<Pair<Int, IntRange>> = when (kind) {
            BiomeKind.PLAINS_MEADOW -> listOf(
                ItemId.BREAD to 2..4,
                ItemId.APPLE to 2..4,
                ItemId.WHEAT_SEEDS to 3..6,
                ItemId.BONE_MEAL to 2..5,
                ItemId.IRON_INGOT to 1..3,
                ItemId.COAL to 3..6,
                ItemId.SAPLING_CHERRY to 1..2,
                ItemId.GOLDEN_APPLE to 1..1,
            )
            BiomeKind.DESERT_OASIS -> listOf(
                ItemId.GOLD_INGOT to 1..3,
                ItemId.COPPER_INGOT to 2..5,
                ItemId.BREAD to 2..3,
                ItemId.FLINT to 2..4,
                ItemId.BONE_MEAL to 2..4,
                ItemId.RAW_GOLD to 2..4,
                ItemId.STRING to 2..4,
                ItemId.PAPER to 2..5,
            )
            BiomeKind.SNOWY_TAIGA -> listOf(
                ItemId.IRON_INGOT to 2..4,
                ItemId.LAPIS to 2..5,
                ItemId.SNOWBALL to 4..8,
                ItemId.SAPLING_SPRUCE to 1..3,
                ItemId.MUSHROOM_STEW to 1..2,
                ItemId.ARROW to 4..8,
                ItemId.AMETHYST_SHARD to 1..2,
                ItemId.RAW_IRON to 2..4,
            )
            BiomeKind.SWAMP_BOG -> listOf(
                ItemId.SLIMEBALL to 2..4,
                ItemId.CLAY_BALL to 4..8,
                ItemId.MUSHROOM_STEW to 1..2,
                ItemId.COPPER_INGOT to 2..4,
                ItemId.COAL to 3..6,
                ItemId.SAPLING_MANGROVE to 1..2,
                ItemId.SAPLING_DARK_OAK to 1..2,
                ItemId.STRING to 2..4,
            )
            BiomeKind.JUNGLE_CANOPY -> listOf(
                ItemId.EMERALD to 1..3,
                ItemId.MELON_SLICE to 3..6,
                ItemId.SAPLING_JUNGLE to 1..2,
                ItemId.COPPER_INGOT to 2..4,
                ItemId.STICK to 4..8,
                ItemId.BOOK to 1..2,
                ItemId.ARROW to 4..8,
                ItemId.GOLDEN_APPLE to 1..1,
            )
            BiomeKind.OCEAN_REEF -> listOf(
                ItemId.LAPIS to 2..5,
                ItemId.GOLD_INGOT to 1..3,
                ItemId.CLAY_BALL to 4..8,
                ItemId.RAW_COD to 2..4,
                ItemId.RAW_SALMON to 2..4,
                ItemId.AMETHYST_SHARD to 1..3,
                ItemId.FLINT to 2..4,
                ItemId.PAPER to 2..5,
            )
        }
        val shuffled = pool.shuffled(rng)
        val slotCount = rng.nextInt(3, 6)
        return shuffled.take(slotCount).map { (itemId, qtyRange) ->
            InventorySlot(itemId = itemId, count = rng.nextInt(qtyRange.first, qtyRange.last + 1))
        }
    }
}
