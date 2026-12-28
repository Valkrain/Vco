package com.example

import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaBlockId
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.ClassicBlockId
import com.example.game.core.ContentScope
import com.example.game.core.ContextActionKind
import com.example.game.core.FluidKind
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockModeSeparationAndBarrelUiTest {

    @After
    fun restoreMode() {
        BlockRegistry.clearSlot(255.toByte())
        BlockRegistry.setActiveMode(WorldMode.FORGIVING)
    }

    @Test
    fun modeSeparatedBlockTablesExposeIndependentExpansionRangesAndStrictResolution() {
        val classicFree = BlockRegistry.freeIdsIn(WorldMode.CLASSIC)
        val cddaFree = BlockRegistry.freeIdsIn(WorldMode.TIME_FREEZE_DEBUG)

        // Classic keeps 164..255 completely free (92 slots); CDDA owns 164..254 and keeps 255 free.
        assertTrue(classicFree.containsAll((ClassicBlockId.EXPANSION_START..ClassicBlockId.EXPANSION_MAX).toList()))
        assertFalse(BlockRegistry.isRegistered(CddaBlockId.ASPHALT, WorldMode.CLASSIC))
        assertTrue(BlockRegistry.isRegistered(CddaBlockId.ASPHALT, WorldMode.TIME_FREEZE_DEBUG))
        assertEquals(BlockId.AIR, BlockRegistry.get(CddaBlockId.ASPHALT, WorldMode.CLASSIC).id)
        assertEquals(CddaBlockId.ASPHALT, BlockRegistry.get(CddaBlockId.ASPHALT, WorldMode.TIME_FREEZE_DEBUG).id)

        assertFalse(BlockRegistry.isRegistered(ClassicBlockId.COMPOSTER, WorldMode.TIME_FREEZE_DEBUG))
        assertTrue(BlockRegistry.isRegistered(ClassicBlockId.COMPOSTER, WorldMode.CLASSIC))
        assertTrue(BlockRegistry.isRegistered(CddaBlockId.WOODEN_CHAIR, WorldMode.TIME_FREEZE_DEBUG))
        assertFalse(BlockRegistry.isRegistered(CddaBlockId.WOODEN_CHAIR, WorldMode.CLASSIC))
        assertTrue(BlockRegistry.isRegistered(CddaBlockId.CEILING_LAMP, WorldMode.TIME_FREEZE_DEBUG))
        assertTrue(cddaFree.contains(255))
        assertTrue(cddaFree.contains(BlockId.COMPOSTER.toInt() and 0xFF))

        // Register a Classic-only block on byte 255 and ensure activeMode cleanly separates Classic vs CDDA.
        val testClassicId: Byte = 255.toByte()
        val testClassicDef = BlockDef(
            id = testClassicId,
            name = "Test Classic Pillar",
            topTile = 1,
            sideTile = 1,
            bottomTile = 1,
            hardness = 1.0f,
            scope = ContentScope.FANTASY,
        )
        val testCddaDef = BlockDef(
            id = testClassicId,
            name = "Test CDDA Bollard",
            topTile = 2,
            sideTile = 2,
            bottomTile = 2,
            hardness = 1.5f,
            scope = ContentScope.CDDA,
        )
        BlockRegistry.registerForMode(testClassicDef)
        BlockRegistry.registerForMode(testCddaDef)

        assertEquals("Test Classic Pillar", BlockRegistry.get(testClassicId, WorldMode.CLASSIC).name)
        assertEquals("Test CDDA Bollard", BlockRegistry.get(testClassicId, WorldMode.TIME_FREEZE_DEBUG).name)

        BlockRegistry.setActiveMode(WorldMode.CLASSIC)
        assertEquals("Test Classic Pillar", BlockRegistry.get(testClassicId).name)
        BlockRegistry.setActiveMode(WorldMode.TIME_FREEZE_DEBUG)
        assertEquals("Test CDDA Bollard", BlockRegistry.get(testClassicId).name)
    }

    @Test
    fun itemRegistrySkipsGhostMasterSwitchAndFuelFixtureBlockIds() {
        // Explicit CDDA items at 585..588 and 593 stay registered; byte 238..239 must not create duplicate block items.
        assertNotNull(ItemRegistry.get(ItemId.ITEM_MASTER_SWITCH))
        assertNotNull(ItemRegistry.get(ItemId.ITEM_FUEL_BARREL))
        assertNull(ItemRegistry.get(BlockId.MASTER_SWITCH.toInt() and 0xFF))
        assertNull(ItemRegistry.get(BlockId.DARKNESS_SENSOR.toInt() and 0xFF))
    }

    @Test
    fun fuelBarrelContextPromptsExposeBothRefuelAndSiphonInCloseReach() {
        val audio = com.example.game.audio.ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = com.example.game.core.InputState(),
            commands = com.example.game.core.CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false)
        assertEquals(WorldMode.TIME_FREEZE_DEBUG, BlockRegistry.activeMode)

        val bx = kotlin.math.floor(sim.playerX).toInt() + 1
        val by = kotlin.math.floor(sim.playerY).toInt()
        val bz = kotlin.math.floor(sim.playerZ).toInt()
        sim.world.setBlock(bx, by, bz, BlockId.FUEL_BARREL)
        sim.cddaFuelFixtures.setCharges(bx, by, bz, charges = 0, maxCharges = 40)
        sim.targetHit = com.example.game.core.RaycastHit(bx, by, bz, 0, 0, 0, 1.0f)

        // Empty barrel: primary prompt is directly REFUEL BARREL, no secondary prompt needed.
        val emptyPrimary = sim.worldInteractionSystem.computeContextPrompt()
        assertEquals(ContextActionKind.REFUEL_FUEL_BARREL, emptyPrimary?.kind)
        assertNull(sim.worldInteractionSystem.computeSecondaryContextPrompt())

        // Carry gasoline in a fuel can and trigger primary refuel action.
        val fuelSpec = CddaLiquidSystem.specFor(ItemId.FUEL_CAN)!!
        sim.slots[0] = InventorySlot(
            ItemId.FUEL_CAN,
            1,
            durability = CddaLiquidSystem.packDurability(fuelSpec, FluidKind.GASOLINE, 6),
        )
        sim.worldInteractionSystem.handleContextAction()
        assertTrue((sim.cddaFuelFixtures.stateFor(bx, by, bz, BlockId.FUEL_BARREL)?.charges ?: 0) > 0)

        // Partially filled barrel: primary = SIPHON, secondary = REFUEL BARREL.
        val partialPrimary = sim.worldInteractionSystem.computeContextPrompt()
        val partialSecondary = sim.worldInteractionSystem.computeSecondaryContextPrompt()
        assertEquals(ContextActionKind.SIPHON_FUEL_FIXTURE, partialPrimary?.kind)
        assertEquals(ContextActionKind.REFUEL_FUEL_BARREL, partialSecondary?.kind)

        // Triggering secondary refuel pours additional fuel into the barrel.
        val before = sim.cddaFuelFixtures.stateFor(bx, by, bz, BlockId.FUEL_BARREL)?.charges ?: 0
        sim.worldInteractionSystem.handleSecondaryContextAction()
        val after = sim.cddaFuelFixtures.stateFor(bx, by, bz, BlockId.FUEL_BARREL)?.charges ?: 0
        assertTrue(after > before)
    }
}
