package com.example.game.core

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Generated chest loot record using raw world coordinates so `core` stays decoupled from `sim`.
 */
data class GeneratedChestLoot(
    val x: Int,
    val y: Int,
    val z: Int,
    val slots: List<InventorySlot>,
)

/**
 * Spawn descriptor for starter passive mobs in a newly generated Traditional world.
 */
data class GeneratedAnimalSpawn(
    val kind: AnimalKind,
    val x: Float,
    val y: Float,
    val z: Float,
)

data class TraditionalWorldResult(
    val worldSeed: Long,
    val altarX: Int,
    val altarY: Int,
    val altarZ: Int,
    val portalX: Int,
    val portalY: Int,
    val portalZ: Int,
    val spawnX: Float,
    val spawnY: Float,
    val spawnZ: Float,
    val biomeCounts: Map<BiomeKind, Int>,
    val chestLoot: List<GeneratedChestLoot>,
    val animalSpawns: List<GeneratedAnimalSpawn>,
)

/**
 * Pure-Kotlin deterministic generator for Traditional Survival worlds:
 * 160x64x160 (X: -80..79, Y: -32..31, Z: -80..79, sea level Y=0) featuring
 * all 6 connected biomes, elevation changes, winding 3D caves, deep lava lakes,
 * abandoned mineshafts with loot chests, depth-tiered ore veins (stone + deepslate),
 * a surface Void Altar clearing, and a deep underground End Portal shrine.
 */
object TraditionalWorldGenerator {
    const val SIZE_X = WorldGrid.TRADITIONAL_MAX_X - WorldGrid.TRADITIONAL_MIN_X + 1 // 160
    const val SIZE_Z = WorldGrid.TRADITIONAL_MAX_Z - WorldGrid.TRADITIONAL_MIN_Z + 1 // 160
    const val MIN_X = WorldGrid.TRADITIONAL_MIN_X
    const val MAX_X = WorldGrid.TRADITIONAL_MAX_X
    const val MIN_Y = WorldGrid.TRADITIONAL_MIN_Y
    const val MAX_Y = WorldGrid.TRADITIONAL_MAX_Y
    const val MIN_Z = WorldGrid.TRADITIONAL_MIN_Z
    const val MAX_Z = WorldGrid.TRADITIONAL_MAX_Z
    const val SEA_LEVEL = WorldGrid.TRADITIONAL_SEA_LEVEL
    const val DEEPSLATE_TOP = -14

    fun generate(
        world: WorldGrid,
        seed: Long,
        onProgress: (String) -> Unit = {},
    ): TraditionalWorldResult {
        val rng = Random(seed)
        val s1 = seed * 6364136223846793005L + 1442695040888963407L
        val s2 = s1 * 2862933555777941757L + 3037000493L
        val s3 = s2 * 3935559000370003845L + 2691343689449507681L
        val s4 = s3 * 6364136223846793005L + 1L

        world.resize(
            newChunksX = WorldGrid.TRADITIONAL_CHUNKS_X,
            newChunksY = WorldGrid.TRADITIONAL_CHUNKS_Y,
            newChunksZ = WorldGrid.TRADITIONAL_CHUNKS_Z,
            newSeaLevel = SEA_LEVEL,
            traditional = true,
        )
        world.worldSeed = seed

        onProgress("Shaping biomes & hills…")
        val biomeMap = IntArray(SIZE_X * SIZE_Z)
        val heightMap = IntArray(SIZE_X * SIZE_Z)
        val biomeCounts = IntArray(BiomeKind.entries.size)

        // Precompute continuous climate maps with subtle warped gradients so every seed has all 6 biomes
        val spawnBiasAngle = ((s1 ushr 12) and 0xFFFFL).toFloat() / 65536f * (Math.PI.toFloat() * 2f)
        val dirX = cos(spawnBiasAngle)
        val dirZ = sin(spawnBiasAngle)
        val perpX = -dirZ
        val perpZ = dirX

        for (iz in 0 until SIZE_Z) {
            val wz = MIN_Z + iz
            for (ix in 0 until SIZE_X) {
                val wx = MIN_X + ix
                val idx = iz * SIZE_X + ix

                // Domain warp for organic coastlines and biome borders
                val warpX = fbm2(wx * 0.018f, wz * 0.018f, s1, 2) * 14f
                val warpZ = fbm2(wx * 0.018f, wz * 0.018f, s2, 2) * 14f
                val nx = wx + warpX
                val nz = wz + warpZ

                // Subtle oriented climate axes keep all 6 biomes organically present on any seed
                val distFromCenter = sqrt((wx * wx + wz * wz).toFloat())
                val axisLat = (nx * dirX + nz * dirZ) / 72f // -1..+1 warm vs cold
                val axisLon = (nx * perpX + nz * perpZ) / 72f // -1..+1 wet vs dry

                val temp = (fbm2(nx * 0.016f, nz * 0.016f, s1 xor 0x5A3CL, 3) * 0.9f + axisLat * 0.65f)
                    .coerceIn(-1f, 1f)
                val moist = (fbm2(nx * 0.017f, nz * 0.017f, s2 xor 0xA91FL, 3) * 0.9f + axisLon * 0.55f)
                    .coerceIn(-1f, 1f)
                val contBase = fbm2(nx * 0.014f, nz * 0.014f, s3, 3)
                // Keep center biased slightly inland for a welcoming dry spawn, with ocean bay on wet-edge
                val centerLandBoost = (1f - (distFromCenter / 38f)).coerceIn(0f, 1f) * 0.42f
                val oceanBayBias = if (axisLon > 0.44f && axisLat < 0.08f) -0.50f else 0f
                val cont = (contBase + centerLandBoost + oceanBayBias).coerceIn(-1f, 1f)

                val biome = pickBiome(temp, moist, cont, distFromCenter)
                biomeMap[idx] = biome.ordinal
                biomeCounts[biome.ordinal]++

                val detail = fbm2(wx * 0.045f, wz * 0.045f, s4, 3)
                val ridge = 1f - abs(fbm2(wx * 0.032f, wz * 0.032f, s3 xor 0x3377L, 2))
                var h = when (biome) {
                    BiomeKind.OCEAN_REEF -> {
                        val depth = -4.5f + detail * 4.5f - (-(cont + 0.12f)).coerceAtLeast(0f) * 6f
                        floor(depth).toInt().coerceIn(-11, -2)
                    }
                    BiomeKind.SWAMP_BOG -> {
                        val elev = 0.6f + detail * 2.4f
                        floor(elev).toInt().coerceIn(-2, 3)
                    }
                    BiomeKind.PLAINS_MEADOW -> {
                        val elev = 3.2f + detail * 4.5f + ridge * 2.2f
                        floor(elev).toInt().coerceIn(1, 9)
                    }
                    BiomeKind.DESERT_OASIS -> {
                        val dune = sin(wx * 0.09f + detail * 2.5f) * 1.4f + detail * 4.2f
                        floor(3.4f + dune + ridge * 2.0f).toInt().coerceIn(1, 11)
                    }
                    BiomeKind.JUNGLE_CANOPY -> {
                        val elev = 4.0f + detail * 5.2f + ridge * 3.8f
                        floor(elev).toInt().coerceIn(1, 12)
                    }
                    BiomeKind.SNOWY_TAIGA -> {
                        val elev = 5.5f + detail * 5.5f + ridge * 9.5f
                        floor(elev).toInt().coerceIn(2, 19)
                    }
                }
                // Gentle coast blend right near the map edge to prevent abrupt vertical walls
                val edgeDist = minOf(ix, SIZE_X - 1 - ix, iz, SIZE_Z - 1 - iz)
                if (edgeDist < 4 && h > 4) {
                    h = 2 + ((h - 2) * edgeDist) / 4
                }
                heightMap[idx] = h
            }
        }

        // Smooth heightmap lightly (2-pass 3x3 average) for natural connected biome transitions
        smoothHeights(heightMap, passes = 2)

        onProgress("Filling stone, deepslate & ocean…")
        fillTerrainStrata(world, biomeMap, heightMap, s1, s2, s3, rng)

        // Pick dry spawn near (0, 0)
        val spawnCell = findSpawnColumn(heightMap, biomeMap)
        val spawnWx = spawnCell.first
        val spawnWz = spawnCell.second
        val spawnGroundY = heightMap[cellIdx(spawnWx, spawnWz)]

        // Reserve surface Void Altar clearing and deep End Portal chamber coordinates
        val altarPos = findAltarSpot(heightMap, biomeMap, spawnWx, spawnWz, dirX, dirZ)
        val portalPos = findPortalSpot(spawnWx, spawnWz, altarPos.first, altarPos.third, dirX, dirZ)

        onProgress("Carving winding caves & lava lakes…")
        carveCavesAndLavaLakes(world, heightMap, spawnWx, spawnWz, s2, s3, s4, rng)

        onProgress("Building abandoned mineshafts…")
        val chestLoot = ArrayList<GeneratedChestLoot>()
        carveMineshafts(world, portalPos, rng, chestLoot)

        onProgress("Seeding ore veins…")
        placeOreVeins(world, heightMap, s1, rng)

        onProgress("Growing forests & coastlines…")
        decorateSurface(world, biomeMap, heightMap, spawnWx, spawnWz, altarPos, rng)

        onProgress("Raising altar & deep portal shrine…")
        buildVoidAltar(world, altarPos.first, altarPos.second, altarPos.third)
        buildDeepPortalShrine(world, portalPos.first, portalPos.second, portalPos.third)

        // Ensure spawn column and immediate standing headroom are clean and solid
        val finalSpawnY = findSafeSurfaceY(world, spawnWx, spawnWz, spawnGroundY)
        val spawnX = spawnWx + 0.5f
        val spawnY = finalSpawnY + 1.05f
        val spawnZ = spawnWz + 0.5f

        val animals = spawnStarterAnimals(world, heightMap, spawnWx, spawnWz, rng)

        onProgress("Computing sunlight & torch glow…")
        world.altarX = altarPos.first
        world.altarY = altarPos.second
        world.altarZ = altarPos.third
        world.portalX = portalPos.first
        world.portalY = portalPos.second
        world.portalZ = portalPos.third
        world.spawnX = spawnX
        world.spawnY = spawnY
        world.spawnZ = spawnZ
        world.furnacesLit = false
        VoxelLightEngine.recomputeAll(world, furnaceLit = false)
        world.markAllDirty()

        val biomeSummary = BiomeKind.entries.associateWith { biomeCounts[it.ordinal] }
        return TraditionalWorldResult(
            worldSeed = seed,
            altarX = altarPos.first,
            altarY = altarPos.second,
            altarZ = altarPos.third,
            portalX = portalPos.first,
            portalY = portalPos.second,
            portalZ = portalPos.third,
            spawnX = spawnX,
            spawnY = spawnY,
            spawnZ = spawnZ,
            biomeCounts = biomeSummary,
            chestLoot = chestLoot,
            animalSpawns = animals,
        )
    }

    private fun pickBiome(temp: Float, moist: Float, cont: Float, distFromCenter: Float): BiomeKind {
        if (cont < -0.14f && distFromCenter > 18f) return BiomeKind.OCEAN_REEF
        if (temp < -0.22f) return BiomeKind.SNOWY_TAIGA
        if (temp > 0.24f && moist < -0.05f) return BiomeKind.DESERT_OASIS
        if (temp > 0.02f && moist > 0.08f && cont >= -0.02f) return BiomeKind.JUNGLE_CANOPY
        if (moist > 0.20f && cont < 0.18f) return BiomeKind.SWAMP_BOG
        return BiomeKind.PLAINS_MEADOW
    }

    private fun smoothHeights(heightMap: IntArray, passes: Int) {
        val scratch = IntArray(SIZE_X * SIZE_Z)
        repeat(passes) {
            for (iz in 0 until SIZE_Z) {
                for (ix in 0 until SIZE_X) {
                    var sum = heightMap[iz * SIZE_X + ix] * 2
                    var count = 2
                    if (ix > 0) { sum += heightMap[iz * SIZE_X + (ix - 1)]; count++ }
                    if (ix < SIZE_X - 1) { sum += heightMap[iz * SIZE_X + (ix + 1)]; count++ }
                    if (iz > 0) { sum += heightMap[(iz - 1) * SIZE_X + ix]; count++ }
                    if (iz < SIZE_Z - 1) { sum += heightMap[(iz + 1) * SIZE_X + ix]; count++ }
                    scratch[iz * SIZE_X + ix] = Math.round(sum.toFloat() / count.toFloat())
                }
            }
            scratch.copyInto(heightMap)
        }
    }

    private fun fillTerrainStrata(
        world: WorldGrid,
        biomeMap: IntArray,
        heightMap: IntArray,
        s1: Long,
        s2: Long,
        s3: Long,
        rng: Random,
    ) {
        val entries = BiomeKind.entries
        for (iz in 0 until SIZE_Z) {
            val wz = MIN_Z + iz
            for (ix in 0 until SIZE_X) {
                val wx = MIN_X + ix
                val idx = iz * SIZE_X + ix
                val h = heightMap[idx].coerceIn(MIN_Y + 6, MAX_Y - 10)
                val biome = entries[biomeMap[idx]]

                val deepShift = ((hash2(wx, wz, s1) and 3) - 1) // -1..2
                val deepTop = DEEPSLATE_TOP + deepShift

                // Coastal beach detection: dry land at low elevation near ocean water
                val nearSea = h in 0..1 && hasNeighborBelow(heightMap, ix, iz, 0)

                // Bedrock floor
                setRaw(world, wx, MIN_Y, wz, BlockId.BEDROCK)
                if ((hash2(wx, wz, s2) and 3) == 0) {
                    setRaw(world, wx, MIN_Y + 1, wz, BlockId.BEDROCK)
                }

                for (wy in (MIN_Y + 1)..h) {
                    if (wy == MIN_Y + 1 && world.getBlock(wx, wy, wz) == BlockId.BEDROCK) continue
                    val block = when {
                        wy == h -> when {
                            h < SEA_LEVEL -> {
                                val r = hash2(wx, wz, s3) and 7
                                when {
                                    biome == BiomeKind.SWAMP_BOG && r < 4 -> BlockId.CLAY
                                    r < 2 -> BlockId.GRAVEL
                                    r == 2 -> BlockId.CLAY
                                    else -> BlockId.SAND
                                }
                            }
                            nearSea && biome != BiomeKind.SNOWY_TAIGA -> BlockId.SAND
                            biome == BiomeKind.DESERT_OASIS ->
                                if (fbm2(wx * 0.08f, wz * 0.08f, s2, 2) > 0.35f) BlockId.RED_SAND else BlockId.SAND
                            biome == BiomeKind.SNOWY_TAIGA -> BlockId.SNOW
                            biome == BiomeKind.SWAMP_BOG -> {
                                val p = fbm2(wx * 0.10f, wz * 0.10f, s1, 2)
                                when {
                                    p < -0.15f -> BlockId.MUD
                                    p > 0.32f -> BlockId.MOSS
                                    else -> BlockId.GRASS
                                }
                            }
                            biome == BiomeKind.JUNGLE_CANOPY -> {
                                val p = fbm2(wx * 0.09f, wz * 0.09f, s3, 2)
                                if (p < -0.10f) BlockId.PODZOL else if (p > 0.30f) BlockId.MOSS else BlockId.GRASS
                            }
                            else -> BlockId.GRASS
                        }
                        wy >= h - 3 -> when {
                            biome == BiomeKind.DESERT_OASIS -> if (wy >= h - 1) BlockId.SAND else BlockId.SANDSTONE
                            nearSea -> BlockId.SAND
                            biome == BiomeKind.SWAMP_BOG && wy == h - 1 -> BlockId.CLAY
                            else -> BlockId.DIRT
                        }
                        wy <= deepTop -> {
                            if (hash3(wx, wy, wz, s2) and 31 == 0) BlockId.BASALT else BlockId.DEEPSLATE
                        }
                        else -> {
                            val rockNoise = hash3(wx shr 2, wy shr 1, wz shr 2, s3) and 15
                            when (rockNoise) {
                                0 -> BlockId.GRANITE
                                1 -> BlockId.DIORITE
                                2 -> BlockId.ANDESITE
                                else -> BlockId.STONE
                            }
                        }
                    }
                    setRaw(world, wx, wy, wz, block)
                }

                // Sea level water fill (and frozen ice pond tops in Snowy Taiga)
                if (h < SEA_LEVEL) {
                    for (wy in (h + 1)..SEA_LEVEL) {
                        val isSurfaceFreeze = wy == SEA_LEVEL && biome == BiomeKind.SNOWY_TAIGA
                        setRaw(world, wx, wy, wz, if (isSurfaceFreeze) BlockId.ICE else BlockId.WATER)
                    }
                    // Underwater kelp, seagrass & coral on ocean floor
                    if (biome == BiomeKind.OCEAN_REEF && h <= -3) {
                        val r = rng.nextInt(100)
                        when {
                            r < 8 && h <= -4 -> {
                                val kelpH = rng.nextInt(2, (-h).coerceAtLeast(3).coerceAtMost(5))
                                for (k in 1..kelpH) {
                                    if (h + k < SEA_LEVEL) setRaw(world, wx, h + k, wz, BlockId.KELP)
                                }
                            }
                            r < 22 -> setRaw(world, wx, h + 1, wz, BlockId.SEAGRASS)
                            r < 26 && h <= -3 -> setRaw(world, wx, h + 1, wz, BlockId.CORAL)
                        }
                    }
                }
            }
        }
    }

    private fun hasNeighborBelow(heightMap: IntArray, ix: Int, iz: Int, threshold: Int): Boolean {
        for (dz in -2..2) {
            val nz = iz + dz
            if (nz !in 0 until SIZE_Z) continue
            for (dx in -2..2) {
                val nx = ix + dx
                if (nx !in 0 until SIZE_X) continue
                if (heightMap[nz * SIZE_X + nx] < threshold) return true
            }
        }
        return false
    }

    private fun carveCavesAndLavaLakes(
        world: WorldGrid,
        heightMap: IntArray,
        spawnWx: Int,
        spawnWz: Int,
        s2: Long,
        s3: Long,
        s4: Long,
        rng: Random,
    ) {
        // 1) Winding 3D "spaghetti" noise caves across the underground
        for (iz in 2 until SIZE_Z - 2) {
            val wz = MIN_Z + iz
            for (ix in 2 until SIZE_X - 2) {
                val wx = MIN_X + ix
                val surfaceH = heightMap[iz * SIZE_X + ix]
                // Never breach seabed directly under ocean water (avoid draining ocean into caves)
                val maxCarveY = if (surfaceH < SEA_LEVEL) (surfaceH - 4) else (surfaceH - 1)
                if (maxCarveY <= MIN_Y + 4) continue
                val nearSpawn = abs(wx - spawnWx) <= 4 && abs(wz - spawnWz) <= 4

                for (wy in (MIN_Y + 2)..maxCarveY) {
                    if (nearSpawn && wy >= surfaceH - 5) continue
                    val n1 = valueNoise3(wx * 0.068f, wy * 0.095f, wz * 0.068f, s2)
                    val n2 = valueNoise3(wx * 0.068f + 37.1f, wy * 0.095f - 19.3f, wz * 0.068f + 53.7f, s3)
                    val cavernBoost = if (wy in -26..-14) {
                        val c = valueNoise3(wx * 0.042f, wy * 0.06f, wz * 0.042f, s4)
                        if (c > 0.42f) 0.045f else 0f
                    } else 0f
                    val thresh = 0.088f + cavernBoost
                    if (abs(n1) < thresh && abs(n2) < thresh) {
                        setRaw(world, wx, wy, wz, if (wy <= -27) BlockId.LAVA else BlockId.AIR)
                    }
                }
            }
        }

        // 2) Guaranteed winding worm tunnels opening from dry surface hills down into deep mines
        val tunnelCount = 14
        for (t in 0 until tunnelCount) {
            var tx = rng.nextInt(MIN_X + 16, MAX_X - 16).toFloat()
            var tz = rng.nextInt(MIN_Z + 16, MAX_Z - 16).toFloat()
            val startH = heightMap[cellIdx(tx.toInt(), tz.toInt())]
            if (startH < 1) continue
            if (abs(tx - spawnWx) < 8 && abs(tz - spawnWz) < 8) {
                tx += 14f
            }
            var ty = startH.toFloat() + 0.5f
            var yaw = rng.nextFloat() * Math.PI.toFloat() * 2f
            var pitch = -0.35f - rng.nextFloat() * 0.28f
            val length = rng.nextInt(38, 66)

            for (step in 0 until length) {
                val radius = if (step < 6) 2 else if (rng.nextInt(100) < 18) 3 else 2
                val ix = tx.toInt()
                val iy = ty.toInt().coerceIn(MIN_Y + 3, MAX_Y - 3)
                val iz = tz.toInt()
                val hAt = if (ix in MIN_X..MAX_X && iz in MIN_Z..MAX_Z) heightMap[cellIdx(ix, iz)] else -1
                if (hAt < 0 && iy > hAt - 3) break

                for (dy in -radius..radius) {
                    val wy = iy + dy
                    if (wy <= MIN_Y + 1 || wy >= MAX_Y - 2) continue
                    for (dz in -radius..radius) {
                        val wz = iz + dz
                        if (wz !in (MIN_Z + 2)..(MAX_Z - 2)) continue
                        for (dx in -radius..radius) {
                            val wx = ix + dx
                            if (wx !in (MIN_X + 2)..(MAX_X - 2)) continue
                            val d2 = dx * dx + dy * dy + dz * dz
                            if (d2 <= radius * radius) {
                                val existing = world.getBlock(wx, wy, wz)
                                if (existing != BlockId.BEDROCK && existing != BlockId.WATER && existing != BlockId.ICE) {
                                    setRaw(world, wx, wy, wz, BlockId.AIR)
                                }
                            }
                        }
                    }
                }
                yaw += (rng.nextFloat() - 0.5f) * 0.42f
                pitch = (pitch + (rng.nextFloat() - 0.52f) * 0.16f).coerceIn(-0.65f, 0.22f)
                tx += cos(yaw) * cos(pitch) * 1.6f
                ty += sin(pitch) * 1.2f
                tz += sin(yaw) * cos(pitch) * 1.6f
                if (ty < MIN_Y + 5f) pitch = 0.15f
            }
        }

        // 3) Deep underground lava lakes at Y = -28..-26
        val lakeCount = 5
        for (l in 0 until lakeCount) {
            val lx = rng.nextInt(MIN_X + 20, MAX_X - 20)
            val lz = rng.nextInt(MIN_Z + 20, MAX_Z - 20)
            val lavaY = -27 + rng.nextInt(-1, 2) // -28..-26
            val rx = rng.nextInt(5, 9)
            val rz = rng.nextInt(5, 9)
            for (dz in -rz..rz) {
                val wz = lz + dz
                for (dx in -rx..rx) {
                    val wx = lx + dx
                    val ell = (dx * dx).toFloat() / (rx * rx) + (dz * dz).toFloat() / (rz * rz)
                    if (ell > 1.0f) continue
                    // Carve cavern dome above the lava lake
                    val domeTop = lavaY + (if (ell < 0.55f) 4 else 3)
                    for (wy in (lavaY - 1)..domeTop) {
                        if (wy <= MIN_Y + 1) continue
                        setRaw(world, wx, wy, wz, if (wy <= lavaY) BlockId.LAVA else BlockId.AIR)
                    }
                }
            }
        }
    }

    private fun carveMineshafts(
        world: WorldGrid,
        portalPos: Triple<Int, Int, Int>,
        rng: Random,
        outChests: MutableList<GeneratedChestLoot>,
    ) {
        val hubCount = 3
        val baseLevels = listOf(-10, -15, -19)
        for (h in 0 until hubCount) {
            var hx = rng.nextInt(-42, 43)
            var hz = rng.nextInt(-42, 43)
            if (abs(hx - portalPos.first) < 12 && abs(hz - portalPos.third) < 12) {
                hx = if (hx >= 0) -hx - 14 else -hx + 14
            }
            val hy = baseLevels[h] + rng.nextInt(-1, 2)

            // Central timber hub room (5x4x5)
            for (dy in 0..3) {
                for (dz in -2..2) {
                    for (dx in -2..2) {
                        setRaw(world, hx + dx, hy + dy, hz + dz, BlockId.AIR)
                    }
                }
            }
            for (dz in -2..2) {
                for (dx in -2..2) {
                    setRaw(world, hx + dx, hy - 1, hz + dz, BlockId.OAK_PLANKS)
                }
            }
            // Corner fence supports & torches in hub
            for (sx in listOf(-2, 2)) {
                for (sz in listOf(-2, 2)) {
                    setRaw(world, hx + sx, hy, hz + sz, BlockId.FENCE)
                    setRaw(world, hx + sx, hy + 1, hz + sz, BlockId.FENCE)
                    setRaw(world, hx + sx, hy + 2, hz + sz, BlockId.OAK_PLANKS)
                }
            }
            setRaw(world, hx, hy, hz - 2, BlockId.TORCH)
            setRaw(world, hx, hy, hz + 2, BlockId.TORCH)

            // 4 cardinal corridors branching from the hub
            val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            for ((ddx, ddz) in dirs) {
                val len = rng.nextInt(14, 25)
                val sideX = -ddz
                val sideZ = ddx
                for (step in 3..len) {
                    val cx = hx + ddx * step
                    val cz = hz + ddz * step
                    if (cx !in (MIN_X + 6)..(MAX_X - 6) || cz !in (MIN_Z + 6)..(MAX_Z - 6)) break
                    if (abs(cx - portalPos.first) < 7 && abs(cz - portalPos.third) < 7) break

                    for (w in -1..1) {
                        val wx = cx + sideX * w
                        val wz = cz + sideZ * w
                        // Walkway planks bridging caves & stone floors
                        setRaw(world, wx, hy - 1, wz, BlockId.OAK_PLANKS)
                        for (dy in 0..2) {
                            setRaw(world, wx, hy + dy, wz, BlockId.AIR)
                        }
                    }

                    // Support arch every 5 blocks
                    if (step % 5 == 0) {
                        val lx = cx - sideX
                        val lz = cz - sideZ
                        val rx = cx + sideX
                        val rz = cz + sideZ
                        setRaw(world, lx, hy, lz, BlockId.FENCE)
                        setRaw(world, lx, hy + 1, lz, BlockId.FENCE)
                        setRaw(world, rx, hy, rz, BlockId.FENCE)
                        setRaw(world, rx, hy + 1, rz, BlockId.FENCE)
                        for (w in -1..1) {
                            setRaw(world, cx + sideX * w, hy + 2, cz + sideZ * w, BlockId.OAK_PLANKS)
                        }
                        // Floor torch seated on plank walkway so corridors glow in deep dark caves
                        setRaw(world, cx, hy, cz, BlockId.TORCH)
                    }
                }

                // Place a loot chest near the end of 2 out of 4 branches (guaranteed 5-6 total)
                if (rng.nextInt(100) < 62 || (h == 0 && (ddx == 1 || ddz == 1))) {
                    val cStep = (len - 2).coerceAtLeast(5)
                    val chestX = hx + ddx * cStep + sideX
                    val chestZ = hz + ddz * cStep + sideZ
                    if (chestX in (MIN_X + 6)..(MAX_X - 6) && chestZ in (MIN_Z + 6)..(MAX_Z - 6)) {
                        setRaw(world, chestX, hy - 1, chestZ, BlockId.OAK_PLANKS)
                        setRaw(world, chestX, hy, chestZ, BlockId.CHEST)
                        outChests.add(GeneratedChestLoot(chestX, hy, chestZ, rollMineshaftLoot(rng)))
                    }
                }
            }
        }
    }

    private fun rollMineshaftLoot(rng: Random): List<InventorySlot> {
        val list = ArrayList<InventorySlot>()
        list.add(InventorySlot(BlockId.TORCH.toInt() and 0xFF, rng.nextInt(6, 15)))
        list.add(InventorySlot(ItemId.COAL, rng.nextInt(4, 12)))
        list.add(InventorySlot(BlockId.OAK_PLANKS.toInt() and 0xFF, rng.nextInt(6, 17)))
        if (rng.nextInt(100) < 85) list.add(InventorySlot(ItemId.IRON_INGOT, rng.nextInt(2, 7)))
        if (rng.nextInt(100) < 70) list.add(InventorySlot(ItemId.BREAD, rng.nextInt(2, 5)))
        if (rng.nextInt(100) < 65) list.add(InventorySlot(ItemId.WHEAT_SEEDS, rng.nextInt(3, 8)))
        if (rng.nextInt(100) < 60) list.add(InventorySlot(ItemId.GOLD_INGOT, rng.nextInt(1, 5)))
        if (rng.nextInt(100) < 48) list.add(InventorySlot(ItemId.REDSTONE, rng.nextInt(3, 9)))
        if (rng.nextInt(100) < 42) list.add(InventorySlot(ItemId.LAPIS, rng.nextInt(2, 7)))
        if (rng.nextInt(100) < 34) list.add(InventorySlot(ItemId.DIAMOND, rng.nextInt(1, 3)))
        if (rng.nextInt(100) < 28) list.add(InventorySlot(ItemId.EMERALD, rng.nextInt(1, 3)))
        if (rng.nextInt(100) < 38) {
            val pick = if (rng.nextBoolean()) ItemId.IRON_PICKAXE else ItemId.COPPER_PICKAXE
            list.add(InventorySlot(pick, 1, durability = ItemRegistry.get(pick)?.toolTier?.durability ?: 0))
        }
        return list.take(18)
    }

    private fun placeOreVeins(
        world: WorldGrid,
        heightMap: IntArray,
        s1: Long,
        rng: Random,
    ) {
        data class OreSpec(val stoneOre: Byte, val deepOre: Byte, val minY: Int, val maxY: Int, val veins: Int, val size: Int)
        val specs = listOf(
            OreSpec(BlockId.COAL_ORE, BlockId.DEEPSLATE_COAL_ORE, -18, 20, 145, 7),
            OreSpec(BlockId.COPPER_ORE, BlockId.DEEPSLATE_COPPER_ORE, -16, 16, 115, 6),
            OreSpec(BlockId.IRON_ORE, BlockId.DEEPSLATE_IRON_ORE, -26, 10, 130, 6),
            OreSpec(BlockId.GOLD_ORE, BlockId.DEEPSLATE_GOLD_ORE, -29, -3, 62, 5),
            OreSpec(BlockId.REDSTONE_ORE, BlockId.DEEPSLATE_REDSTONE_ORE, -30, -10, 65, 5),
            OreSpec(BlockId.LAPIS_ORE, BlockId.DEEPSLATE_LAPIS_ORE, -29, -6, 48, 5),
            OreSpec(BlockId.DIAMOND_ORE, BlockId.DEEPSLATE_DIAMOND_ORE, -31, -14, 42, 4),
            OreSpec(BlockId.EMERALD_ORE, BlockId.DEEPSLATE_EMERALD_ORE, -28, 4, 28, 3),
        )
        for (spec in specs) {
            for (v in 0 until spec.veins) {
                val vx = rng.nextInt(MIN_X + 3, MAX_X - 3)
                val vz = rng.nextInt(MIN_Z + 3, MAX_Z - 3)
                val top = (heightMap[cellIdx(vx, vz)] - 2).coerceAtMost(spec.maxY)
                if (top <= spec.minY) continue
                var cx = vx
                var cy = rng.nextInt(spec.minY, top + 1)
                var cz = vz
                for (b in 0 until spec.size) {
                    if (world.inBounds(cx, cy, cz)) {
                        val cur = world.getBlock(cx, cy, cz)
                        if (cur == BlockId.STONE || cur == BlockId.GRANITE || cur == BlockId.DIORITE || cur == BlockId.ANDESITE) {
                            setRaw(world, cx, cy, cz, spec.stoneOre)
                        } else if (cur == BlockId.DEEPSLATE) {
                            setRaw(world, cx, cy, cz, spec.deepOre)
                        }
                    }
                    when (rng.nextInt(6)) {
                        0 -> cx++
                        1 -> cx--
                        2 -> cy++
                        3 -> cy--
                        4 -> cz++
                        else -> cz--
                    }
                }
            }
        }
        // Scatter subtle amethyst crystal pockets deep underground
        for (g in 0 until 12) {
            val gx = rng.nextInt(MIN_X + 6, MAX_X - 6)
            val gz = rng.nextInt(MIN_Z + 6, MAX_Z - 6)
            val gy = rng.nextInt(-25, -14)
            if (((hash2(gx, gz, s1) and 1) == 0)) {
                setRaw(world, gx, gy, gz, BlockId.AMETHYST)
                setRaw(world, gx + 1, gy, gz, BlockId.AMETHYST)
                setRaw(world, gx, gy + 1, gz, BlockId.AMETHYST_CLUSTER)
            }
        }
    }

    private fun decorateSurface(
        world: WorldGrid,
        biomeMap: IntArray,
        heightMap: IntArray,
        spawnWx: Int,
        spawnWz: Int,
        altarPos: Triple<Int, Int, Int>,
        rng: Random,
    ) {
        val entries = BiomeKind.entries
        for (iz in 4 until SIZE_Z - 4) {
            val wz = MIN_Z + iz
            for (ix in 4 until SIZE_X - 4) {
                val wx = MIN_X + ix
                if (abs(wx - spawnWx) <= 4 && abs(wz - spawnWz) <= 4) continue
                if (abs(wx - altarPos.first) <= 5 && abs(wz - altarPos.third) <= 5) continue

                val h = heightMap[iz * SIZE_X + ix]
                if (h < 1 || h >= MAX_Y - 10) continue
                val ground = world.getBlock(wx, h, wz)
                if (ground == BlockId.AIR || ground == BlockId.WATER || ground == BlockId.ICE) continue
                if (world.getBlock(wx, h + 1, wz) != BlockId.AIR) continue

                val biome = entries[biomeMap[iz * SIZE_X + ix]]
                val roll = rng.nextInt(1000)

                when (biome) {
                    BiomeKind.PLAINS_MEADOW -> when {
                        roll < 10 && ground == BlockId.GRASS -> placeTree(world, wx, h + 1, wz, BlockId.OAK_LOG, rng.nextInt(4, 6))
                        roll < 110 && ground == BlockId.GRASS -> setRaw(world, wx, h + 1, wz, BlockId.SHORT_GRASS)
                        roll < 126 && ground == BlockId.GRASS -> setRaw(world, wx, h + 1, wz, BlockId.POPPY)
                        roll < 142 && ground == BlockId.GRASS -> setRaw(world, wx, h + 1, wz, BlockId.DANDELION)
                    }
                    BiomeKind.SNOWY_TAIGA -> when {
                        roll < 26 && (ground == BlockId.SNOW || ground == BlockId.DIRT) -> {
                            placeTree(world, wx, h + 1, wz, BlockId.SPRUCE_LOG, rng.nextInt(5, 8))
                        }
                        roll < 62 -> setRaw(world, wx, h + 1, wz, BlockId.FERN)
                        roll < 72 -> setRaw(world, wx, h + 1, wz, if (rng.nextBoolean()) BlockId.RED_MUSHROOM else BlockId.BROWN_MUSHROOM)
                    }
                    BiomeKind.JUNGLE_CANOPY -> when {
                        roll < 36 && (ground == BlockId.GRASS || ground == BlockId.PODZOL || ground == BlockId.MOSS) -> {
                            placeTree(world, wx, h + 1, wz, BlockId.JUNGLE_LOG, rng.nextInt(6, 9))
                        }
                        roll < 140 -> setRaw(world, wx, h + 1, wz, BlockId.FERN)
                        roll < 210 -> setRaw(world, wx, h + 1, wz, BlockId.SHORT_GRASS)
                    }
                    BiomeKind.SWAMP_BOG -> when {
                        roll < 18 && h >= 1 -> placeTree(world, wx, h + 1, wz, BlockId.OAK_LOG, rng.nextInt(4, 6))
                        roll < 42 && h == 1 && isAdjacentToWater(world, wx, 0, wz) -> {
                            val caneH = rng.nextInt(1, 4)
                            for (c in 1..caneH) setRaw(world, wx, h + c, wz, BlockId.SUGAR_CANE)
                        }
                        roll < 92 -> setRaw(world, wx, h + 1, wz, BlockId.MOSS_CARPET)
                        roll < 110 -> setRaw(world, wx, h + 1, wz, if (rng.nextBoolean()) BlockId.BROWN_MUSHROOM else BlockId.RED_MUSHROOM)
                    }
                    BiomeKind.DESERT_OASIS -> when {
                        roll < 14 && (ground == BlockId.SAND || ground == BlockId.RED_SAND) && hasClearNeighbors(world, wx, h + 1, wz) -> {
                            val cH = rng.nextInt(2, 4)
                            for (c in 1..cH) setRaw(world, wx, h + c, wz, BlockId.CACTUS)
                        }
                        roll < 36 && h == 1 && isAdjacentToWater(world, wx, 0, wz) -> {
                            val caneH = rng.nextInt(1, 3)
                            for (c in 1..caneH) setRaw(world, wx, h + c, wz, BlockId.SUGAR_CANE)
                        }
                    }
                    BiomeKind.OCEAN_REEF -> Unit
                }
            }
        }
    }

    private fun placeTree(world: WorldGrid, x: Int, baseY: Int, z: Int, logId: Byte, height: Int) {
        if (baseY + height + 2 >= MAX_Y) return
        // Avoid overlapping another trunk directly adjacent
        for (dz in -1..1) {
            for (dx in -1..1) {
                if (dx == 0 && dz == 0) continue
                if (world.getBlock(x + dx, baseY, z + dz) == logId) return
            }
        }
        val leavesId = BlockRegistry.leavesForLog(logId)
        for (dy in 0 until height) {
            setRaw(world, x, baseY + dy, z, logId)
        }
        val topY = baseY + height - 1
        for (dy in -1..2) {
            val r = if (dy <= 0) 2 else if (dy == 1) 1 else 0
            for (dz in -r..r) {
                for (dx in -r..r) {
                    if (abs(dx) == r && abs(dz) == r && dy == 0 && r == 2) continue
                    val wy = topY + dy
                    if (wy in MIN_Y..MAX_Y && world.getBlock(x + dx, wy, z + dz) == BlockId.AIR) {
                        setRaw(world, x + dx, wy, z + dz, leavesId)
                    }
                }
            }
        }
    }

    private fun isAdjacentToWater(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
        world.getBlock(x + 1, y, z) == BlockId.WATER ||
            world.getBlock(x - 1, y, z) == BlockId.WATER ||
            world.getBlock(x, y, z + 1) == BlockId.WATER ||
            world.getBlock(x, y, z - 1) == BlockId.WATER

    private fun hasClearNeighbors(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
        world.getBlock(x + 1, y, z) == BlockId.AIR &&
            world.getBlock(x - 1, y, z) == BlockId.AIR &&
            world.getBlock(x, y, z + 1) == BlockId.AIR &&
            world.getBlock(x, y, z - 1) == BlockId.AIR

    private fun findSpawnColumn(heightMap: IntArray, biomeMap: IntArray): Pair<Int, Int> {
        var bestX = 0
        var bestZ = 0
        var bestScore = Int.MAX_VALUE
        for (r in 0..24) {
            for (dz in -r..r) {
                for (dx in -r..r) {
                    if (abs(dx) != r && abs(dz) != r) continue
                    val h = heightMap[cellIdx(dx, dz)]
                    if (h < 1 || h > 10) continue
                    val b = BiomeKind.entries[biomeMap[cellIdx(dx, dz)]]
                    if (b == BiomeKind.OCEAN_REEF) continue
                    val pref = if (b == BiomeKind.PLAINS_MEADOW) 0 else 4
                    val score = r + pref + abs(h - 3)
                    if (score < bestScore) {
                        bestScore = score
                        bestX = dx
                        bestZ = dz
                    }
                }
            }
            if (bestScore <= 6) break
        }
        return bestX to bestZ
    }

    private fun findAltarSpot(
        heightMap: IntArray,
        biomeMap: IntArray,
        spawnWx: Int,
        spawnWz: Int,
        dirX: Float,
        dirZ: Float,
    ): Triple<Int, Int, Int> {
        val targetX = (spawnWx - dirX * 34f).toInt().coerceIn(MIN_X + 12, MAX_X - 12)
        val targetZ = (spawnWz - dirZ * 34f).toInt().coerceIn(MIN_Z + 12, MAX_Z - 12)
        for (r in 0..26) {
            for (dz in -r..r step 2) {
                for (dx in -r..r step 2) {
                    val wx = (targetX + dx).coerceIn(MIN_X + 10, MAX_X - 10)
                    val wz = (targetZ + dz).coerceIn(MIN_Z + 10, MAX_Z - 10)
                    val distSpawn = abs(wx - spawnWx) + abs(wz - spawnWz)
                    if (distSpawn < 22) continue
                    val h = heightMap[cellIdx(wx, wz)]
                    if (h in 1..14 && BiomeKind.entries[biomeMap[cellIdx(wx, wz)]] != BiomeKind.OCEAN_REEF) {
                        return Triple(wx, h + 1, wz)
                    }
                }
            }
        }
        val fallbackY = heightMap[cellIdx(targetX, targetZ)].coerceAtLeast(1) + 1
        return Triple(targetX, fallbackY, targetZ)
    }

    private fun findPortalSpot(
        spawnWx: Int,
        spawnWz: Int,
        altarX: Int,
        altarZ: Int,
        dirX: Float,
        dirZ: Float,
    ): Triple<Int, Int, Int> {
        var px = (spawnWx + dirX * 42f).toInt().coerceIn(MIN_X + 14, MAX_X - 14)
        var pz = (spawnWz + dirZ * 42f).toInt().coerceIn(MIN_Z + 14, MAX_Z - 14)
        if (abs(px - altarX) < 18 && abs(pz - altarZ) < 18) {
            px = (-px).coerceIn(MIN_X + 14, MAX_X - 14)
            pz = (-pz).coerceIn(MIN_Z + 14, MAX_Z - 14)
        }
        return Triple(px, -21, pz)
    }

    private fun buildVoidAltar(world: WorldGrid, ax: Int, ay: Int, az: Int) {
        val floorY = ay - 1
        for (dz in -2..2) {
            for (dx in -2..2) {
                val dist = abs(dx) + abs(dz)
                if (dist <= 3) {
                    setRaw(world, ax + dx, floorY, az + dz, if (dist <= 1) BlockId.OBSIDIAN else BlockId.DEEPSLATE)
                    setRaw(world, ax + dx, floorY - 1, az + dz, BlockId.BASALT)
                    for (dy in 0..4) {
                        setRaw(world, ax + dx, ay + dy, az + dz, BlockId.AIR)
                    }
                }
            }
        }
        setRaw(world, ax, ay, az, BlockId.ALTAR_PEDESTAL)
        for (sx in listOf(-2, 2)) {
            for (sz in listOf(-2, 2)) {
                setRaw(world, ax + sx, ay, az + sz, BlockId.OBSIDIAN)
                setRaw(world, ax + sx, ay + 1, az + sz, BlockId.OBSIDIAN)
                setRaw(world, ax + sx, ay + 2, az + sz, BlockId.LANTERN)
            }
        }
    }

    private fun buildDeepPortalShrine(world: WorldGrid, px: Int, py: Int, pz: Int) {
        val floorY = py - 1
        for (dy in -1..5) {
            for (dz in -4..4) {
                for (dx in -4..4) {
                    val isShell = dy == -1 || dy == 5 || abs(dx) == 4 || abs(dz) == 4
                    val block = if (isShell) BlockId.END_STONE else BlockId.AIR
                    setRaw(world, px + dx, py + dy, pz + dz, block)
                }
            }
        }
        // Subtle floor dais and 3x3 End Portal ring
        for (dz in -2..2) {
            for (dx in -2..2) {
                val isEdge = (abs(dx) == 2 && abs(dz) <= 1) || (abs(dz) == 2 && abs(dx) <= 1)
                if (isEdge) {
                    setRaw(world, px + dx, py, pz + dz, BlockId.PORTAL_FRAME)
                } else {
                    setRaw(world, px + dx, floorY, pz + dz, BlockId.OBSIDIAN)
                }
            }
        }
        for (sx in listOf(-3, 3)) {
            for (sz in listOf(-3, 3)) {
                setRaw(world, px + sx, py, pz + sz, BlockId.OBSIDIAN)
                setRaw(world, px + sx, py + 1, pz + sz, BlockId.OBSIDIAN)
                setRaw(world, px + sx, py + 2, pz + sz, BlockId.LANTERN)
            }
        }
    }

    private fun findSafeSurfaceY(world: WorldGrid, wx: Int, wz: Int, approxY: Int): Int {
        var y = approxY.coerceIn(1, MAX_Y - 4)
        while (y > 0 && !BlockRegistry.isSolid(world.getBlock(wx, y, wz))) y--
        while (y < MAX_Y - 3 && (BlockRegistry.isSolid(world.getBlock(wx, y + 1, wz)) || BlockRegistry.isSolid(world.getBlock(wx, y + 2, wz)))) {
            y++
        }
        if (!BlockRegistry.isSolid(world.getBlock(wx, y, wz))) {
            setRaw(world, wx, y, wz, BlockId.GRASS)
        }
        setRaw(world, wx, y + 1, wz, BlockId.AIR)
        setRaw(world, wx, y + 2, wz, BlockId.AIR)
        return y
    }

    private fun spawnStarterAnimals(
        world: WorldGrid,
        heightMap: IntArray,
        spawnWx: Int,
        spawnWz: Int,
        rng: Random,
    ): List<GeneratedAnimalSpawn> {
        val pool = listOf(AnimalKind.COW, AnimalKind.SHEEP, AnimalKind.PIG, AnimalKind.CHICKEN)
        val out = ArrayList<GeneratedAnimalSpawn>(12)
        for (attempt in 0 until 80) {
            if (out.size >= 12) break
            val ax = (spawnWx + rng.nextInt(-22, 23)).coerceIn(MIN_X + 6, MAX_X - 6)
            val az = (spawnWz + rng.nextInt(-22, 23)).coerceIn(MIN_Z + 6, MAX_Z - 6)
            if (abs(ax - spawnWx) < 3 && abs(az - spawnWz) < 3) continue
            val h = heightMap[cellIdx(ax, az)]
            if (h < 1 || h >= MAX_Y - 3) continue
            if (!BlockRegistry.isSolid(world.getBlock(ax, h, az))) continue
            if (BlockRegistry.isSolid(world.getBlock(ax, h + 1, az))) continue
            out.add(GeneratedAnimalSpawn(pool[out.size % pool.size], ax + 0.5f, h + 1.02f, az + 0.5f))
        }
        return out
    }

    private fun cellIdx(wx: Int, wz: Int): Int =
        (wz - MIN_Z).coerceIn(0, SIZE_Z - 1) * SIZE_X + (wx - MIN_X).coerceIn(0, SIZE_X - 1)

    private fun setRaw(world: WorldGrid, wx: Int, wy: Int, wz: Int, id: Byte) {
        if (!world.inBounds(wx, wy, wz)) return
        val ci = world.chunkIndex(world.toChunkX(wx), world.toChunkY(wy), world.toChunkZ(wz))
        val vi = WorldGrid.voxelIndex(world.toLocalX(wx), world.toLocalY(wy), world.toLocalZ(wz))
        world.chunks[ci][vi] = id
    }

    // ---- Pure Kotlin deterministic hashing & smooth value noise ----

    private fun hash2(x: Int, z: Int, seed: Long): Int {
        var h = seed xor (x.toLong() * 374761393L) xor (z.toLong() * 668265263L)
        h = (h xor (h ushr 13)) * 1274126177L
        return (h xor (h ushr 16)).toInt()
    }

    private fun hash3(x: Int, y: Int, z: Int, seed: Long): Int {
        var h = seed xor (x.toLong() * 374761393L) xor (y.toLong() * 2147483647L) xor (z.toLong() * 668265263L)
        h = (h xor (h ushr 13)) * 1274126177L
        return (h xor (h ushr 16)).toInt()
    }

    private fun valueNoise2(x: Float, z: Float, seed: Long): Float {
        val x0 = floor(x).toInt()
        val z0 = floor(z).toInt()
        val fx = x - x0
        val fz = z - z0
        val u = fx * fx * (3f - 2f * fx)
        val v = fz * fz * (3f - 2f * fz)
        val n00 = (hash2(x0, z0, seed) and 0xFFFF) / 32768f - 1f
        val n10 = (hash2(x0 + 1, z0, seed) and 0xFFFF) / 32768f - 1f
        val n01 = (hash2(x0, z0 + 1, seed) and 0xFFFF) / 32768f - 1f
        val n11 = (hash2(x0 + 1, z0 + 1, seed) and 0xFFFF) / 32768f - 1f
        val nx0 = n00 + (n10 - n00) * u
        val nx1 = n01 + (n11 - n01) * u
        return nx0 + (nx1 - nx0) * v
    }

    private fun fbm2(x: Float, z: Float, seed: Long, octaves: Int): Float {
        var amp = 0.5f
        var freq = 1f
        var sum = 0f
        var norm = 0f
        for (i in 0 until octaves) {
            sum += valueNoise2(x * freq, z * freq, seed + i * 7919L) * amp
            norm += amp
            amp *= 0.5f
            freq *= 2.02f
        }
        return if (norm > 0f) sum / norm else 0f
    }

    private fun valueNoise3(x: Float, y: Float, z: Float, seed: Long): Float {
        val x0 = floor(x).toInt()
        val y0 = floor(y).toInt()
        val z0 = floor(z).toInt()
        val fx = x - x0
        val fy = y - y0
        val fz = z - z0
        val ux = fx * fx * (3f - 2f * fx)
        val uy = fy * fy * (3f - 2f * fy)
        val uz = fz * fz * (3f - 2f * fz)

        fun n(dx: Int, dy: Int, dz: Int): Float =
            (hash3(x0 + dx, y0 + dy, z0 + dz, seed) and 0xFFFF) / 32768f - 1f

        val nx00 = n(0, 0, 0) + (n(1, 0, 0) - n(0, 0, 0)) * ux
        val nx10 = n(0, 1, 0) + (n(1, 1, 0) - n(0, 1, 0)) * ux
        val nx01 = n(0, 0, 1) + (n(1, 0, 1) - n(0, 0, 1)) * ux
        val nx11 = n(0, 1, 1) + (n(1, 1, 1) - n(0, 1, 1)) * ux
        val nxy0 = nx00 + (nx10 - nx00) * uy
        val nxy1 = nx01 + (nx11 - nx01) * uy
        return nxy0 + (nxy1 - nxy0) * uz
    }
}
