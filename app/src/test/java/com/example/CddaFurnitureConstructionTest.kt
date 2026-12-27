package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaCraftTab
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CommandBus
import com.example.game.core.ContainerCoord
import com.example.game.core.FurnitureCategory
import com.example.game.core.FurnitureToolQuality
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.RecipeIngredient
import com.example.game.core.SaveSnapshot
import com.example.game.core.SkillId
import com.example.game.core.TimeFreezeState
import com.example.game.core.VoxelLightEngine
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import com.example.game.sim.LootDrop
import com.example.game.sim.TimedActionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor
import kotlin.math.hypot

class CddaFurnitureConstructionTest {

    private fun newCddaSim(seed: Long = 2026L): Pair<GameSimulation, MutableList<SaveSnapshot>> {
        val saves = mutableListOf<SaveSnapshot>()
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val input = InputState().apply {
            simPaused = false
            inTitleDiorama = false
            inPauseMenu = false
        }
        val sim = GameSimulation(
            input = input,
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = { saves += it },
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.inPauseMenu = false
        sim.step(0.05f)
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.corpses.clear()
        sim.drops.clear()
        for (i in 0 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.selectedHotbarIndex = 0
        sim.refreshCddaMovementStats()
        return sim to saves
    }

    private fun clearFlatArena(sim: GameSimulation, centerX: Int, baseY: Int, centerZ: Int, radius: Int = 5) {
        for (dz in -radius..radius) {
            for (dx in -radius..radius) {
                val x = centerX + dx
                val z = centerZ + dz
                if (!sim.world.inBounds(x, baseY, z)) continue
                sim.world.setBlock(x, baseY - 1, z, BlockId.ASPHALT)
                for (dy in 0..3) {
                    if (sim.world.inBounds(x, baseY + dy, z)) {
                        sim.world.setBlock(x, baseY + dy, z, BlockId.AIR)
                    }
                }
            }
        }
        sim.playerX = centerX + 0.5f
        sim.playerY = baseY.toFloat()
        sim.playerZ = centerZ + 0.5f
        sim.velX = 0f
        sim.velY = 0f
        sim.velZ = 0f
        sim.onGround = true
    }

    @Test
    fun catalogHasAllTwelveBlueprintsWithDistinctIdsBlocksAndDrops() {
        assertEquals(12, CddaFurnitureCatalog.BLUEPRINTS.size)
        assertEquals(5, CddaFurnitureCatalog.BLUEPRINTS.count { it.category == FurnitureCategory.SURVIVAL })
        assertEquals(3, CddaFurnitureCatalog.BLUEPRINTS.count { it.category == FurnitureCategory.HOMESTEAD })
        assertEquals(4, CddaFurnitureCatalog.BLUEPRINTS.count { it.category == FurnitureCategory.FORTIFICATION })

        assertEquals(12, CddaFurnitureCatalog.BLUEPRINTS.map { it.id }.toSet().size)
        assertEquals(12, CddaFurnitureCatalog.BLUEPRINTS.map { it.blockId }.toSet().size)
        for (bp in CddaFurnitureCatalog.BLUEPRINTS) {
            assertTrue("${bp.id} needs ingredients", bp.ingredients.isNotEmpty())
            assertTrue("${bp.id} needs deconstructDrops", bp.deconstructDrops.isNotEmpty())
            assertTrue("${bp.id} needs smashedDrops", bp.smashedDrops.isNotEmpty())
            assertTrue("${bp.id} deconstructDrops <= ingredients", bp.deconstructDrops.sumOf { it.count } <= bp.ingredients.sumOf { it.count })
            assertTrue("${bp.id} smashedDrops < deconstructDrops", bp.smashedDrops.sumOf { it.count } < bp.deconstructDrops.sumOf { it.count })
            assertTrue("${bp.id} registered in BlockRegistry", BlockRegistry.get(bp.blockId).name.isNotBlank())
        }
    }

    @Test
    fun packAndNearbyGroundDropPoolingCombinesResourcesAndIgnoresFarDrops() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.WOOD_PLANK, 2)
        slots[9] = InventorySlot(ItemId.NAILS, 3)

        val nearDrop = LootDrop(x = 2.0f, y = 1.0f, z = 0.0f, vx = 0f, vy = 0f, vz = 0f, itemId = ItemId.WOOD_PLANK, count = 3, id = 1L)
        val nearTool = LootDrop(x = -2.5f, y = 1.0f, z = 1.5f, vx = 0f, vy = 0f, vz = 0f, itemId = ItemId.CROWBAR, count = 1, id = 2L)
        val nearNails = LootDrop(x = 1.0f, y = 1.0f, z = 2.0f, vx = 0f, vy = 0f, vz = 0f, itemId = ItemId.NAILS, count = 4, id = 3L)
        val farWood = LootDrop(x = 6.0f, y = 1.0f, z = 0.0f, vx = 0f, vy = 0f, vz = 0f, itemId = ItemId.WOOD_PLANK, count = 20, id = 4L)
        val drops = mutableListOf(nearDrop, nearTool, nearNails, farWood)

        assertTrue(CddaFurnitureCatalog.hasToolQuality(slots, drops, 0f, 1f, 0f, FurnitureToolQuality.HAMMERING))
        assertEquals(5, CddaFurnitureCatalog.countItemWithGround(slots, drops, 0f, 1f, 0f, ItemId.WOOD_PLANK))

        val costs = listOf(RecipeIngredient(ItemId.WOOD_PLANK, 4), RecipeIngredient(ItemId.NAILS, 6))
        assertTrue(CddaFurnitureCatalog.canAffordWithGround(slots, drops, 0f, 1f, 0f, costs))

        val consumed = CddaFurnitureCatalog.deductWithGround(slots, drops, 0f, 1f, 0f, costs)
        assertEquals(4, consumed.first { it.itemId == ItemId.WOOD_PLANK }.count)
        assertEquals(6, consumed.first { it.itemId == ItemId.NAILS }.count)
        // Pack slots consumed first, remaining taken from near ground drops, far drop untouched
        assertTrue(slots[0].isEmpty)
        assertTrue(slots[9].isEmpty)
        assertEquals(1, nearDrop.count)
        assertEquals(1, nearNails.count)
        assertEquals(20, farWood.count)
    }

    @Test
    fun ghostBlueprintCostsNothingAndPersistsThroughSaveLoadRoundTrip() {
        val (sim, saves) = newCddaSim()
        val bx = floor(sim.playerX).toInt()
        val by = floor(sim.playerY).toInt()
        val bz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, bx, by, bz)

        // Player has NO materials and NO tools -> placing a ghost blueprint still succeeds at 0 cost
        sim.yaw = 0f
        sim.pitch = -5f
        sim.furnitureSystem.enterPlacement("canvas_cot")
        sim.furnitureSystem.rotatePlacement()
        val expectedFacing = sim.blueprintFacing
        assertTrue(sim.furnitureSystem.placeGhostBlueprint())
        assertEquals(1, sim.ghostBlueprints.size)
        val ghost = sim.ghostBlueprints.values.first()
        assertEquals("canvas_cot", ghost.blueprintId)
        assertEquals(expectedFacing, ghost.facing)
        assertEquals(BlockId.AIR, sim.world.getBlock(ghost.x, ghost.y, ghost.z))

        // Save and reload in a fresh simulation
        sim.emitSaveSnapshot()
        assertTrue("emitSaveSnapshot should produce a snapshot", saves.isNotEmpty())
        val snap = saves.last()
        assertTrue(snap.meta.skillsBlob.contains(";BLUE="))

        val (sim2, _) = newCddaSim()
        sim2.worldPersistenceSystem.applyLoadedWorld(
            WorldLoadPayload(
                meta = snap.meta,
                chunks = snap.chunks.mapIndexed { idx, arr -> idx to arr },
                slots = snap.slots.mapIndexedNotNull { idx, slot -> if (slot.isEmpty) null else idx to slot },
                bossProgress = snap.bossProgress,
                animals = snap.animals,
                growthNodes = snap.growthNodes,
                waterFlow = snap.waterFlow,
                farmlandDryTimers = snap.farmlandDryTimers,
                fireTimers = snap.fireTimers,
                chestSlots = snap.chestSlots,
                signTexts = snap.signTexts,
                blockStates = snap.blockStates,
                isNewWorld = false,
            ),
        )
        assertEquals(1, sim2.ghostBlueprints.size)
        val reloaded = sim2.ghostBlueprints[ContainerCoord(ghost.x, ghost.y, ghost.z)]
        assertNotNull(reloaded)
        assertEquals("canvas_cot", reloaded!!.blueprintId)
        assertEquals(expectedFacing, reloaded.facing)
    }

    @Test
    fun liveTimedBuildMovesZombiesCancelRefundsKeepingGhostAndCompletionSpawnsFurniture() {
        val (sim, _) = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, px, py, pz, radius = 6)

        val gx = px + 1
        val gz = pz
        sim.ghostBlueprints[ContainerCoord(gx, py, gz)] = com.example.game.core.PlacedGhostBlueprint(
            x = gx,
            y = py,
            z = gz,
            blueprintId = "wooden_table",
            facing = BlockOrientation.FACING_EAST,
        )

        // Provide hammer tool in pack + planks in pack + nails on nearby ground (within 4.5m)
        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1)
        sim.slots[1] = InventorySlot(ItemId.WOOD_PLANK, 5)
        sim.spawnLootDrop(sim.playerX + 1.2f, sim.playerY + 0.5f, sim.playerZ, ItemId.NAILS, 4)

        val z = ZombieEntityState(
            id = 404,
            variant = ZombieVariant.RUNNER,
            x = sim.playerX - 6.0f,
            y = py.toFloat(),
            z = sim.playerZ,
            hp = 20f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = py.toFloat(),
            targetZ = sim.playerZ,
            investigateTimer = 10f,
        )
        sim.zombieAndStealthSystem.zombies.add(z)
        val startZombieDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())

        assertTrue(sim.furnitureSystem.startBuildGhost(gx, py, gz))
        assertEquals(TimedActionKind.BUILD_FURNITURE, sim.activeCraft?.actionKind)

        // Step live partway: world unfreezes (ACTION) and zombie closes in!
        repeat(6) { sim.step(0.08f) }
        assertEquals(TimeFreezeState.ACTION, sim.timeFreezeState)
        val midDist = hypot((z.x - sim.playerX).toDouble(), (z.z - sim.playerZ).toDouble())
        assertTrue("Zombie must move while building furniture (start=$startZombieDist, mid=$midDist)", midDist < startZombieDist - 0.3)

        // Cancel build -> refunds all 5 planks & 4 nails and keeps ghost!
        sim.progressionAndLootSystem.handleCancelCraft()
        assertNull(sim.activeCraft)
        assertTrue("Ghost blueprint must remain after cancelling build", ContainerCoord(gx, py, gz) in sim.ghostBlueprints)
        val totalPlanks = InventoryOps.countOf(sim.slots, ItemId.WOOD_PLANK) + sim.drops.filter { it.itemId == ItemId.WOOD_PLANK }.sumOf { it.count }
        val totalNails = InventoryOps.countOf(sim.slots, ItemId.NAILS) + sim.drops.filter { it.itemId == ItemId.NAILS }.sumOf { it.count }
        assertEquals(5, totalPlanks)
        assertEquals(4, totalNails)

        // Restart and complete build
        assertTrue(sim.furnitureSystem.startBuildGhost(gx, py, gz))
        repeat(60) { if (sim.activeCraft != null) sim.step(0.08f) }
        assertNull(sim.activeCraft)
        assertFalse("Ghost must be removed after completion", ContainerCoord(gx, py, gz) in sim.ghostBlueprints)
        assertEquals(BlockId.WOODEN_TABLE, sim.world.getBlock(gx, py, gz))
        val state = sim.blockStates[GrowthNode.packCoord(gx, py, gz)] ?: 0
        assertEquals(BlockOrientation.FACING_EAST, BlockOrientation.facingFromState(state))
    }

    @Test
    fun deconstructRecoversHigherTierMaterialsWhileSmashAndExplosionDropScraps() {
        val (sim, _) = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, px, py, pz)

        // 1) Timed Deconstruct on Wooden Table (wear backpack so recovered planks & nails fit in pack)
        val tx = px + 1
        sim.world.setBlock(tx, py, pz, BlockId.WOODEN_TABLE)
        sim.slots[0] = InventorySlot(ItemId.CROWBAR, 1)
        sim.slots[com.example.game.core.ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.refreshCddaMovementStats()
        assertTrue(sim.furnitureSystem.startDeconstructFurniture(tx, py, pz))
        assertEquals(TimedActionKind.DECONSTRUCT_FURNITURE, sim.activeCraft?.actionKind)
        repeat(160) { if (sim.activeCraft != null) sim.step(0.05f) }
        assertEquals(BlockId.AIR, sim.world.getBlock(tx, py, pz))
        val recoveredPlanks = InventoryOps.countOf(sim.slots, ItemId.WOOD_PLANK) +
            sim.drops.filter { it.itemId == ItemId.WOOD_PLANK }.sumOf { it.count }
        val recoveredNails = InventoryOps.countOf(sim.slots, ItemId.NAILS) +
            sim.drops.filter { it.itemId == ItemId.NAILS }.sumOf { it.count }
        assertEquals(4, recoveredPlanks)
        assertEquals(3, recoveredNails)

        // 2) Direct Smash on Storage Crate -> spills stored items and yields lower-tier smashedDrops
        for (i in 1 until InventoryOps.TOTAL_SLOTS) sim.slots[i] = InventorySlot()
        sim.drops.clear()
        val cx = px - 2
        val packedCrate = GrowthNode.packCoord(cx, py, pz)
        sim.world.setBlock(cx, py, pz, BlockId.STORAGE_CRATE)
        sim.chestInventories[packedCrate] = Array(18) { InventorySlot() }.also {
            it[0] = InventorySlot(ItemId.MEDKIT, 2)
        }
        sim.worldInteractionSystem.finishBreakBlock(cx, py, pz, BlockId.STORAGE_CRATE)
        assertEquals(BlockId.AIR, sim.world.getBlock(cx, py, pz))
        assertNull(sim.chestInventories[packedCrate])
        assertTrue("Stored medkits must spill on smash", sim.drops.any { it.itemId == ItemId.MEDKIT && it.count == 2 })
        assertTrue("Smashed crate drops Kindling scrap instead of intact Wood Planks", sim.drops.any { it.itemId == ItemId.KINDLING })
        assertFalse(sim.drops.any { it.itemId == ItemId.WOOD_PLANK })

        // 3) Explosion on Metal Locker -> destroys locker and spills stored items deterministically
        sim.drops.clear()
        val lx = px
        val lz = pz + 2
        val packedLocker = GrowthNode.packCoord(lx, py, lz)
        sim.world.setBlock(lx, py, lz, BlockId.BUILT_LOCKER)
        sim.chestInventories[packedLocker] = Array(27) { InventorySlot() }.also {
            it[26] = InventorySlot(ItemId.RIFLE_ROUNDS, 12)
        }
        sim.blockDamageSystem.applyExplosion(
            cx = lx + 2.0f,
            cy = py + 0.5f,
            cz = lz + 0.5f,
            radius = 3.5f,
            peakBlockDamage = 250f,
            itemDestroyRadius = 0.5f,
            vaporizeDropRadius = 0.4f,
        )
        assertEquals(BlockId.AIR, sim.world.getBlock(lx, py, lz))
        assertNull(sim.chestInventories[packedLocker])
        assertTrue("Stored rifle rounds must spill on explosion", sim.drops.any { it.itemId == ItemId.RIFLE_ROUNDS && it.count == 12 })
    }

    @Test
    fun dragFurnitureMovesLockerPreserving27SlotsAndFacingAndRejectsAnchoredWalls() {
        val (sim, _) = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, px, py, pz)

        // Anchored Sandbag Wall cannot be dragged
        sim.world.setBlock(px, py, pz - 2, BlockId.SANDBAG_WALL)
        assertFalse(sim.furnitureSystem.startDragFurniture(px, py, pz - 2))

        // Movable 27-slot Built Locker preserves inventory & facing when dragged
        val lx = px + 1
        val lz = pz
        val oldPacked = GrowthNode.packCoord(lx, py, lz)
        sim.world.setBlock(lx, py, lz, BlockId.BUILT_LOCKER)
        sim.blockStates[oldPacked] = BlockOrientation.withFacing(0, BlockOrientation.FACING_WEST)
        sim.chestInventories[oldPacked] = Array(27) { InventorySlot() }.also {
            it[0] = InventorySlot(ItemId.CROWBAR, 1)
            it[26] = InventorySlot(ItemId.ANTIBIOTICS, 3)
        }

        assertTrue(sim.furnitureSystem.startDragFurniture(lx, py, lz))
        val active = sim.activeCraft!!
        assertEquals(TimedActionKind.DRAG_FURNITURE, active.actionKind)
        val destX = active.destX
        val destZ = active.destZ
        repeat(80) { if (sim.activeCraft != null) sim.step(0.05f) }

        assertNull(sim.activeCraft)
        assertEquals(BlockId.AIR, sim.world.getBlock(lx, py, lz))
        assertEquals(BlockId.BUILT_LOCKER, sim.world.getBlock(destX, py, destZ))
        val newPacked = GrowthNode.packCoord(destX, py, destZ)
        assertEquals(BlockOrientation.FACING_WEST, BlockOrientation.facingFromState(sim.blockStates[newPacked] ?: 0))
        val movedInv = sim.chestInventories[newPacked]
        assertNotNull(movedInv)
        assertEquals(27, movedInv!!.size)
        assertEquals(ItemId.CROWBAR, movedInv[0].itemId)
        assertEquals(ItemId.ANTIBIOTICS, movedInv[26].itemId)
        assertEquals(3, movedInv[26].count)
    }

    @Test
    fun furnitureUtilitiesProvideRestHeatCraftSpeedSkillXpDoorLatchAndTrapDefense() {
        val (sim, _) = newCddaSim()
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        clearFlatArena(sim, px, py, pz, radius = 7)

        // 1. Wood Stove provides campfire heat & light
        sim.world.setBlock(px + 2, py, pz, BlockId.WOOD_STOVE)
        VoxelLightEngine.recomputeAll(sim.world, furnaceLit = false)
        assertTrue(sim.isNearCampfire())
        assertTrue("Wood stove should illuminate surroundings", sim.world.getBlockLightRaw(px + 1, py, pz) >= 8)

        // 2. Improvised Workbench, Wooden Table, CDDA Bookshelf bonuses
        sim.world.setBlock(px - 2, py, pz, BlockId.IMPROVISED_WORKBENCH)
        sim.world.setBlock(px, py, pz + 2, BlockId.WOODEN_TABLE)
        sim.world.setBlock(px, py, pz - 2, BlockId.CDDA_BOOKSHELF)
        val bonuses = sim.furnitureSystem.computeStationBonuses()
        assertTrue(bonuses.nearWoodStove)
        assertTrue(bonuses.nearWorkbench)
        assertTrue(bonuses.nearWoodenTable)
        assertTrue(bonuses.nearBookshelf)
        assertEquals(0.80f, bonuses.craftDurationMultiplier(CddaCraftTab.GEAR, SkillId.FABRICATION), 0.01f)
        assertEquals(0.04f, bonuses.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 0), 0.001f)
        assertEquals(0.10f, bonuses.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 3), 0.001f)
        assertEquals(0.20f, bonuses.craftSuccessBonus(CddaCraftTab.GEAR, SkillId.FABRICATION, skillLevel = 8), 0.001f)
        assertEquals(0.88f, bonuses.craftDurationMultiplier(CddaCraftTab.MEDICAL, SkillId.HEALTH_CARE), 0.01f)
        assertEquals(1.15f, bonuses.skillXpMultiplier(), 0.001f)

        val xpGain = sim.adjustSkillXp(SkillId.FABRICATION, 100, announce = false)
        assertEquals(115, xpGain.delta)

        // 3. Canvas Cot improves sleep recovery
        sim.cddaSurvival.fatigue = 70f
        sim.handleRestOrSleep(2f)
        val fatigueAfterFloor = sim.cddaSurvival.fatigue

        sim.cddaSurvival.fatigue = 70f
        sim.world.setBlock(px + 1, py, pz + 1, BlockId.CANVAS_COT)
        sim.handleRestOrSleep(2f)
        val fatigueAfterCot = sim.cddaSurvival.fatigue
        assertTrue("Sleeping near Canvas Cot ($fatigueAfterCot) must recover more fatigue than floor ($fatigueAfterFloor)", fatigueAfterCot < fatigueAfterFloor)

        // 4. Reinforced Door opens/closes and interior Latch prevents opening until unlatched
        val dx = px + 1
        val dz = pz + 1
        val doorPacked = GrowthNode.packCoord(dx, py, dz)
        sim.world.setBlock(dx, py, dz, BlockId.REINFORCED_DOOR)
        sim.furnitureSystem.toggleDoorLatch(dx, py, dz)
        assertTrue(BlockOrientation.isDoorLatchedBit(sim.blockStates[doorPacked] ?: 0))
        assertFalse(BlockOrientation.isDoorOpenBit(sim.blockStates[doorPacked] ?: 0))
        sim.furnitureSystem.toggleReinforcedDoor(dx, py, dz) // unlatches & opens
        assertFalse(BlockOrientation.isDoorLatchedBit(sim.blockStates[doorPacked] ?: 0))
        assertTrue(BlockOrientation.isDoorOpenBit(sim.blockStates[doorPacked] ?: 0))

        // 5. Spike Trap damages & slows stepping zombie; chasing zombie bashes Plywood Barricade into scraps
        val trapX = px - 3
        val barX = px - 4
        sim.world.setBlock(trapX, py, pz, BlockId.SPIKE_TRAP)
        sim.world.setBlock(barX, py, pz, BlockId.PLYWOOD_BARRICADE)
        val trapZombie = ZombieEntityState(
            id = 777,
            variant = ZombieVariant.SHAMBLER,
            x = trapX + 0.5f,
            y = py.toFloat(),
            z = pz + 0.5f,
            hp = 24f,
            aiState = ZombieAiState.CHASING,
            targetX = sim.playerX,
            targetY = py.toFloat(),
            targetZ = sim.playerZ,
            investigateTimer = 10f,
        )
        sim.zombieAndStealthSystem.zombies.add(trapZombie)
        sim.input.waitHeld = true
        repeat(4) { sim.step(0.05f) }
        assertTrue("Spike trap must damage stepping zombie (hp=${trapZombie.hp})", trapZombie.hp < 24f)

        // Zombie directly behind Plywood Barricade (no-step-up obstacle) bashes through it at standard timing
        trapZombie.x = barX - 0.55f
        trapZombie.y = py.toFloat()
        trapZombie.vy = 0f
        trapZombie.z = pz + 0.5f
        trapZombie.aiState = ZombieAiState.CHASING
        sim.blockDamage.clear()
        sim.drops.clear()
        var steps = 0
        while (sim.world.getBlock(barX, py, pz) == BlockId.PLYWOOD_BARRICADE && steps < 1400) {
            sim.zombieAndStealthSystem.zombies.retainAll { it.id == trapZombie.id }
            sim.step(0.05f)
            steps++
            if (steps == 240) {
                assertEquals(
                    "Single shambler must not break Plywood Barricade in 12s under standard timing",
                    BlockId.PLYWOOD_BARRICADE,
                    sim.world.getBlock(barX, py, pz),
                )
                assertTrue(
                    "Barricade should accumulate persistent crack damage by 12s",
                    sim.blockDamageSystem.getDamageFraction(barX, py, pz) > 0.12f,
                )
            }
        }
        sim.input.waitHeld = false
        assertEquals("Zombie must bash through plywood barricade at standard timing", BlockId.AIR, sim.world.getBlock(barX, py, pz))
        assertTrue("Bashed barricade drops kindling scraps", sim.drops.any { it.itemId == ItemId.KINDLING })
    }
}
