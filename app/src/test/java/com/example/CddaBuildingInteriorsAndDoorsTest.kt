package com.example

import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaBlockDestructionRules
import com.example.game.core.CddaBuildingVariants
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaLootTables
import com.example.game.core.ItemId
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.OvermapTile
import com.example.game.core.PlayerSkills
import com.example.game.core.UrbanDistrict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaBuildingInteriorsAndDoorsTest {

    private data class TripleKey(val x: Int, val y: Int, val z: Int)

    private class CapturedLot(
        val voxels: HashMap<TripleKey, Byte> = HashMap(),
        val states: HashMap<TripleKey, Int> = HashMap(),
    ) {
        fun get(x: Int, y: Int, z: Int): Byte = voxels[TripleKey(x, y, z)] ?: BlockId.AIR
        fun state(x: Int, y: Int, z: Int): Int = states[TripleKey(x, y, z)] ?: 0
        fun count(id: Byte): Int = voxels.values.count { it == id }
        fun countAny(vararg ids: Byte): Int {
            val set = ids.toSet()
            return voxels.values.count { it in set }
        }
    }

    private fun captureLot(
        seed: Long,
        district: UrbanDistrict,
        cellX: Int,
        cellZ: Int,
    ): CapturedLot {
        val lot = CapturedLot()
        CddaBuildingVariants.stampLot(
            worldSeed = seed,
            district = district,
            cellX = cellX,
            cellZ = cellZ,
            lotMinX = 0,
            lotMaxX = 15,
            lotMinZ = 0,
            lotMaxZ = 15,
            clipPut = { x, y, z, id -> lot.voxels[TripleKey(x, y, z)] = id },
            clipState = { x, y, z, st -> lot.states[TripleKey(x, y, z)] = st },
        )
        return lot
    }

    private fun captureSpecial(
        seed: Long,
        special: OvermapSpecialKind,
        district: UrbanDistrict,
    ): CapturedLot {
        val lot = CapturedLot()
        val tile = OvermapTile(
            omX = 2,
            omZ = 3,
            district = district,
            special = special,
            hasNorthRoad = true,
            hasWestRoad = false,
            hasRiver = false,
            hasBasement = false,
            sewerMask = 0,
            hasManhole = false,
            subwayMask = 0,
            isSubwayStation = special == OvermapSpecialKind.SUBWAY_STATION,
            surfaceFloors = if (special == OvermapSpecialKind.APARTMENT_TOWER) 5 else 2,
        )
        CddaBuildingVariants.stampSpecialStructure(
            worldSeed = seed,
            tile = tile,
            lotMinX = 0,
            lotMaxX = 15,
            lotMinZ = 0,
            lotMaxZ = 15,
            clipPut = { x, y, z, id -> lot.voxels[TripleKey(x, y, z)] = id },
            clipState = { x, y, z, st -> lot.states[TripleKey(x, y, z)] = st },
        )
        return lot
    }

    private fun findCellForVariant(
        seed: Long,
        district: UrbanDistrict,
        variant: Int,
    ): Pair<Int, Int>? {
        for (cz in -40..40) {
            for (cx in -40..40) {
                if (CddaBuildingVariants.archetypeFor(seed, district, cx, cz) == variant) {
                    return cx to cz
                }
            }
        }
        return null
    }

    @Test
    fun newFurnitureBlocksHaveRegistryDeconstructBruteForceAndDrops() {
        val newBlocks = listOf(
            BlockId.WOODEN_CHAIR,
            BlockId.SOFA_COUCH,
            BlockId.BED_FRAME,
            BlockId.KITCHEN_COUNTER,
            BlockId.DRESSER_CABINET,
            BlockId.BATHTUB,
            BlockId.OFFICE_DESK,
            BlockId.CEILING_LAMP,
        )
        val candidateTools = listOf(
            ItemId.SCRAP_AXE,
            ItemId.WRENCH,
            ItemId.REINFORCED_CROWBAR,
            ItemId.WELDING_TORCH,
        )
        val skills = PlayerSkills()

        for (blockId in newBlocks) {
            val def = BlockRegistry.get(blockId)
            assertTrue("Block $blockId should have a non-blank name", def.name.isNotBlank())

            val spec = CddaBlockDestructionRules.unifiedDeconstructTargetFor(blockId)
            assertNotNull("Block ${def.name} must have a WORLD_DECONSTRUCT_SPECS entry", spec)
            val deconSec = CddaBlockDestructionRules.resolvedDeconstructSeconds(spec!!, skills, cddaSpeed = 100)

            val bestToolSec = candidateTools.minOf { tool ->
                CddaBlockDestructionRules.bruteForceSeconds(blockId, tool, skills)
            }
            val bareHandSec = CddaBlockDestructionRules.bruteForceSeconds(blockId, 0, skills)

            assertTrue(
                "${def.name}: deconstruct ($deconSec) must be faster than best tool brute-force ($bestToolSec)",
                deconSec < bestToolSec,
            )
            assertTrue(
                "${def.name}: best tool brute-force ($bestToolSec) must be <= bare-hand ($bareHandSec)",
                bestToolSec <= bareHandSec,
            )

            val cleanDrops = CddaLootTables.dismantleDropsFor(blockId, Random(42))
            val smashDrops = CddaBlockDestructionRules.smashedSalvageDropsFor(blockId, Random(42))
            assertTrue("${def.name}: clean dismantle drops must not be empty", cleanDrops.isNotEmpty())
            assertTrue("${def.name}: smashed salvage drops must not be empty", smashDrops.isNotEmpty())
        }
    }

    @Test
    fun doorStateBitsRoundTripIndependentlyOfFacingAndOpenBits() {
        for (facing in 0..3) {
            val base = BlockOrientation.withFacing(0, facing)
            val locked = BlockOrientation.withDoorLocked(base, true)
            assertTrue(BlockOrientation.isDoorLockedBit(locked))
            assertFalse(BlockOrientation.isDoorOpenBit(locked))
            assertFalse(BlockOrientation.isDoorBarricadedBit(locked))
            assertEquals(facing, BlockOrientation.facingFromState(locked))

            val barricaded = BlockOrientation.withDoorBarricaded(locked, true)
            assertTrue(BlockOrientation.isDoorLockedBit(barricaded))
            assertTrue(BlockOrientation.isDoorBarricadedBit(barricaded))
            assertFalse(BlockOrientation.isDoorOpenBit(barricaded))
            assertEquals(facing, BlockOrientation.facingFromState(barricaded))

            val unbarricaded = BlockOrientation.withDoorBarricaded(barricaded, false)
            assertFalse(BlockOrientation.isDoorBarricadedBit(unbarricaded))
            assertTrue(BlockOrientation.isDoorLockedBit(unbarricaded))
            assertEquals(facing, BlockOrientation.facingFromState(unbarricaded))

            val unlocked = BlockOrientation.withDoorLocked(unbarricaded, false)
            assertFalse(BlockOrientation.isDoorLockedBit(unlocked))
            assertFalse(BlockOrientation.isDoorBarricadedBit(unlocked))
            assertEquals(facing, BlockOrientation.facingFromState(unlocked))
        }
    }

    @Test
    fun lockSystemSupportsAllDoorTiersWithScalingDifficulty() {
        val skills = PlayerSkills()
        val wood = CddaLockSystem.previewAction(BlockId.WOOD_DOOR, skills, hasLockpickKit = true, hasImprovisedPick = false)
        val reinforced = CddaLockSystem.previewAction(BlockId.REINFORCED_DOOR, skills, hasLockpickKit = true, hasImprovisedPick = false)
        val iron = CddaLockSystem.previewAction(BlockId.IRON_DOOR, skills, hasLockpickKit = true, hasImprovisedPick = false)
        val bunker = CddaLockSystem.previewAction(BlockId.BUNKER_DOOR, skills, hasLockpickKit = true, hasImprovisedPick = false)

        assertEquals(1, wood.spec.difficulty)
        assertEquals(2, reinforced.spec.difficulty)
        assertEquals(2, iron.spec.difficulty)
        assertEquals(3, bunker.spec.difficulty)
        assertTrue(wood.durationSeconds < reinforced.durationSeconds)
        assertTrue(reinforced.durationSeconds < bunker.durationSeconds)
        assertTrue(wood.spec.successSkillXp < reinforced.spec.successSkillXp)
        assertTrue(reinforced.spec.successSkillXp < bunker.spec.successSkillXp)
    }

    @Test
    fun urbanSocialSpecialAndRuralEnclosedBuildingsHaveRoomsDoorsFurnitureAndLights() {
        val seed = 918273L
        val lightingBlocks = byteArrayOf(
            BlockId.CEILING_LAMP,
            BlockId.LAB_FLUORESCENT,
            BlockId.EMERGENCY_LIGHT_RED,
        )
        val doorBlocks = byteArrayOf(
            BlockId.WOOD_DOOR,
            BlockId.REINFORCED_DOOR,
            BlockId.IRON_DOOR,
            BlockId.BUNKER_DOOR,
        )

        val lotsToCheck = listOf(
            Triple("RES v0", UrbanDistrict.RESIDENTIAL, 0),
            Triple("RES v1", UrbanDistrict.RESIDENTIAL, 1),
            Triple("RES v2", UrbanDistrict.RESIDENTIAL, 2),
            Triple("RES v3", UrbanDistrict.RESIDENTIAL, 3),
            Triple("COM v0", UrbanDistrict.COMMERCIAL, 0),
            Triple("COM v1", UrbanDistrict.COMMERCIAL, 1),
            Triple("COM v2", UrbanDistrict.COMMERCIAL, 2),
            Triple("COM v3", UrbanDistrict.COMMERCIAL, 3),
            Triple("IND v0", UrbanDistrict.INDUSTRIAL, 0),
            Triple("IND v1", UrbanDistrict.INDUSTRIAL, 1),
            Triple("IND v2", UrbanDistrict.INDUSTRIAL, 2),
            Triple("IND v3", UrbanDistrict.INDUSTRIAL, 3),
            Triple("SOC v2", UrbanDistrict.SOCIAL, 2),
            Triple("FARM v1", UrbanDistrict.FARM, 1),
            Triple("RANCH v1", UrbanDistrict.RANCH, 1),
            Triple("FOREST v0", UrbanDistrict.FOREST, 0),
            Triple("FOREST v2", UrbanDistrict.FOREST, 2),
            Triple("SWAMP v0", UrbanDistrict.SWAMP, 0),
        )

        var sawClosedIntact = false
        var sawLocked = false
        var sawBarricadedLocked = false
        var sawCurtain = false
        var totalDoorChecks = 0

        for ((label, district, variant) in lotsToCheck) {
            val cell = findCellForVariant(seed, district, variant)
            assertNotNull("Expected a cell for $label", cell)
            val lot = captureLot(seed, district, cell!!.first, cell.second)
            assertTrue("$label should have lighting fixtures", lot.countAny(*lightingBlocks) > 0)
            if (lot.count(BlockId.WINDOW_CURTAIN_CLOSED) > 0) sawCurtain = true

            // Inspect any placed door states
            for ((k, id) in lot.voxels) {
                if (id in doorBlocks) {
                    totalDoorChecks++
                    val st = lot.state(k.x, k.y, k.z)
                    val locked = BlockOrientation.isDoorLockedBit(st)
                    val barricaded = BlockOrientation.isDoorBarricadedBit(st)
                    if (!locked && !barricaded) sawClosedIntact = true
                    if (locked && !barricaded) sawLocked = true
                    if (locked && barricaded) sawBarricadedLocked = true
                }
            }
        }

        // Also scan extra residential lots to confirm all door states appear deterministically across the city
        for (cz in 0..14) {
            for (cx in 0..14) {
                val lot = captureLot(seed, UrbanDistrict.RESIDENTIAL, cx, cz)
                for ((k, id) in lot.voxels) {
                    if (id in doorBlocks) {
                        val st = lot.state(k.x, k.y, k.z)
                        val locked = BlockOrientation.isDoorLockedBit(st)
                        val barricaded = BlockOrientation.isDoorBarricadedBit(st)
                        if (!locked && !barricaded) sawClosedIntact = true
                        if (locked && !barricaded) sawLocked = true
                        if (locked && barricaded) sawBarricadedLocked = true
                    }
                }
                if (lot.count(BlockId.WINDOW_CURTAIN_CLOSED) > 0) sawCurtain = true
            }
        }

        assertTrue("Expected doors placed across lots", totalDoorChecks > 0)
        assertTrue("Expected some closed intact doors", sawClosedIntact)
        assertTrue("Expected some locked doors", sawLocked)
        assertTrue("Expected some barricaded+locked doors", sawBarricadedLocked)
        assertTrue("Expected some closed curtains on windows", sawCurtain)

        // Special landmarks
        val specials = listOf(
            OvermapSpecialKind.APARTMENT_TOWER to UrbanDistrict.RESIDENTIAL,
            OvermapSpecialKind.HOSPITAL to UrbanDistrict.COMMERCIAL,
            OvermapSpecialKind.RADIO_TOWER to UrbanDistrict.FOREST,
            OvermapSpecialKind.SUBWAY_STATION to UrbanDistrict.COMMERCIAL,
            OvermapSpecialKind.MILITARY_BUNKER to UrbanDistrict.INDUSTRIAL,
            OvermapSpecialKind.SCIENCE_LAB to UrbanDistrict.INDUSTRIAL,
        )
        for ((special, district) in specials) {
            val lot = captureSpecial(seed, special, district)
            assertTrue("$special should have doors", lot.countAny(*doorBlocks) > 0)
            assertTrue("$special should have lights", lot.countAny(*lightingBlocks) > 0)
        }

        // Verify Res v0 NW kitchen counter is NOT overwritten by a supply crate
        val res0Cell = findCellForVariant(seed, UrbanDistrict.RESIDENTIAL, 0)!!
        val res0Lot = captureLot(seed, UrbanDistrict.RESIDENTIAL, res0Cell.first, res0Cell.second)
        assertTrue("RES v0 should retain at least 2 kitchen counters", res0Lot.count(BlockId.KITCHEN_COUNTER) >= 2)
    }

    @Test
    fun gabledHousesHaveSolidCeilingsAboveLampsAndStairGuardRails() {
        val seed = 918273L
        val residentialVariants = listOf(0, 1, 2, 3)
        for (variant in residentialVariants) {
            val cell = findCellForVariant(seed, UrbanDistrict.RESIDENTIAL, variant)
            assertNotNull("Expected a cell for RES v$variant", cell)
            val lot = captureLot(seed, UrbanDistrict.RESIDENTIAL, cell!!.first, cell.second)
            val lamps = lot.voxels.filterValues { it == BlockId.CEILING_LAMP }.keys
            assertTrue("RES v$variant should have ceiling lamps", lamps.isNotEmpty())
            for (lamp in lamps) {
                val above = lot.get(lamp.x, lamp.y + 1, lamp.z)
                assertTrue(
                    "RES v$variant ceiling lamp at $lamp must sit flush under a solid ceiling block, found $above",
                    above != BlockId.AIR,
                )
            }
            val secondFloorLamps = lamps.filter { it.y >= 5 }
            assertTrue("RES v$variant should have second-floor lamps mounted at y=7", secondFloorLamps.all { it.y == 7 })
            val secondFloorRails = lot.voxels.entries.count { (k, id) -> k.y == 5 && id == BlockId.FENCE }
            assertTrue("RES v$variant should have stairwell fence guard rails on second floor", secondFloorRails >= 2)
        }

        // Rural gabled houses with ceilings should also mount every ceiling lamp under a solid ceiling block
        val ruralGabledHouses = listOf(
            Triple("FARM v1", UrbanDistrict.FARM, 1),
            Triple("RANCH v1", UrbanDistrict.RANCH, 1),
            Triple("FOREST v0", UrbanDistrict.FOREST, 0),
        )
        for ((label, district, variant) in ruralGabledHouses) {
            val cell = findCellForVariant(seed, district, variant)
            assertNotNull("Expected a cell for $label", cell)
            val lot = captureLot(seed, district, cell!!.first, cell.second)
            val lamps = lot.voxels.filterValues { it == BlockId.CEILING_LAMP }.keys
            assertTrue("$label should have ceiling lamps", lamps.isNotEmpty())
            for (lamp in lamps) {
                val above = lot.get(lamp.x, lamp.y + 1, lamp.z)
                assertTrue(
                    "$label ceiling lamp at $lamp must sit flush under a solid ceiling block, found $above",
                    above != BlockId.AIR,
                )
            }
        }
    }
}

