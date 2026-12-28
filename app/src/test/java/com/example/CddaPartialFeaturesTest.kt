package com.example

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaFireAndSmokeEngine
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaTerminalSystem
import com.example.game.core.CddaTrapKind
import com.example.game.core.CddaTrapManager
import com.example.game.core.ContainerCoord
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.RenderStyle
import com.example.game.core.SkillId
import com.example.game.core.TerminalActionKind
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldGrid
import com.example.game.render.VoxelMesher
import com.example.game.render.VoxelShapeMeshers
import com.example.game.sim.ActiveCampFlare
import com.example.game.sim.CddaFieldUtilities
import com.example.game.sim.Particle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaPartialFeaturesTest {

    @Test
    fun hostileTrapOnlyHurtsPlayer() {
        val mgr = CddaTrapManager()
        mgr.recordPlaced(2, 1, 2, CddaTrapKind.BEAR_TRAP, playerPlaced = true)
        assertNull(mgr.triggerHostileForPlayer(2, 1, 2, BlockId.BEAR_TRAP))

        // World-generated hostile trap hurts player
        mgr.recordPlaced(4, 1, 4, CddaTrapKind.NAILBOARD, playerPlaced = false)
        val hostileHit = mgr.triggerHostileForPlayer(4, 1, 4, BlockId.NAILBOARD_TRAP)
        assertNotNull(hostileHit)
        assertTrue(hostileHit!!.damage > 0f)

        // Unregistered world-placed trap is treated as hostile and hurts player
        val unregHit = mgr.triggerHostileForPlayer(7, 1, 7, BlockId.CALTROPS)
        assertNotNull(unregHit)
        assertEquals(CddaTrapKind.CALTROPS, unregHit!!.kind)
    }

    @Test
    fun fireEngineKeepsConvertedFireActiveAndRespectsFirebreaks() {
        val engine = CddaFireAndSmokeEngine()
        val blocks = HashMap<ContainerCoord, Byte>()
        blocks[ContainerCoord(0, 1, 0)] = BlockId.OAK_PLANKS
        blocks[ContainerCoord(1, 1, 0)] = BlockId.OAK_PLANKS
        blocks[ContainerCoord(-1, 1, 0)] = BlockId.STONE
        blocks[ContainerCoord(0, 1, 1)] = BlockId.WATER

        assertTrue(engine.ignite(0, 1, 0, BlockId.OAK_PLANKS, durationSeconds = 6f))
        // Convert origin cell to real FIRE block like GameSimulation does
        blocks[ContainerCoord(0, 1, 0)] = BlockId.FIRE
        assertTrue(CddaFireAndSmokeEngine.isActiveFuel(BlockId.FIRE))

        var spreadHappened = false
        val rng = Random(42)
        repeat(12) {
            val res = engine.tickFires(
                dtSeconds = 1.0f,
                playerX = 0.5f,
                playerY = 1.0f,
                playerZ = 0.5f,
                getBlock = { x, y, z -> blocks[ContainerCoord(x, y, z)] ?: BlockId.AIR },
                rng = rng,
            )
            for (c in res.newlyIgnited) {
                assertFalse("Stone/Water must never ignite: $c", c == ContainerCoord(-1, 1, 0) || c == ContainerCoord(0, 1, 1))
                blocks[c] = BlockId.FIRE
                spreadHappened = true
            }
            for (c in res.burnedOut) {
                blocks[c] = BlockId.ASH_DEBRIS
            }
        }
        assertTrue("Expected fire to spread to adjacent oak planks while origin stays BlockId.FIRE", spreadHappened)
        assertEquals(BlockId.ASH_DEBRIS, blocks[ContainerCoord(0, 1, 0)])
    }

    @Test
    fun terminalActionFlagsPersistAndEnforceIdempotency() {
        val flags = HashMap<ContainerCoord, Int>()
        val coord = ContainerCoord(12, 1, -8)

        assertFalse(CddaTerminalSystem.hasFlag(flags, coord, TerminalActionKind.DOWNLOAD_INTEL))
        assertTrue(CddaTerminalSystem.markFlag(flags, coord, TerminalActionKind.DOWNLOAD_INTEL))
        assertFalse("Second mark must report already-done", CddaTerminalSystem.markFlag(flags, coord, TerminalActionKind.DOWNLOAD_INTEL))
        assertTrue(CddaTerminalSystem.markFlag(flags, coord, TerminalActionKind.UNLOCK_SECURITY))
        assertTrue(CddaTerminalSystem.markFlag(flags, coord, TerminalActionKind.DISARM_TRAPS))
        assertTrue(CddaTerminalSystem.markFlag(flags, coord, TerminalActionKind.READ_LOGS_SALVAGE))

        val encoded = CddaTerminalSystem.serializeFlags(flags)
        val merged = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "comp:1",
            unlocked = setOf(coord),
            terminalFlagsBlob = encoded,
        )
        val extracted = CddaLockSystem.extractMetaSection(merged, "TERM")
        val restored = CddaTerminalSystem.deserializeFlags(extracted)
        val oneShotActions = listOf(
            TerminalActionKind.DOWNLOAD_INTEL,
            TerminalActionKind.UNLOCK_SECURITY,
            TerminalActionKind.DISARM_TRAPS,
            TerminalActionKind.READ_LOGS_SALVAGE,
        )
        for (action in oneShotActions) {
            assertTrue("Expected $action restored", CddaTerminalSystem.hasFlag(restored, coord, action))
        }
        assertFalse(CddaTerminalSystem.hasFlag(restored, coord, TerminalActionKind.TOGGLE_LIGHTS))
        assertFalse(CddaTerminalSystem.hasFlag(restored, coord, TerminalActionKind.LOCKDOWN_DOORS))
        assertFalse(CddaTerminalSystem.hasFlag(restored, coord, TerminalActionKind.SHUTDOWN_ALARMS))

        for (district in listOf(UrbanDistrict.INDUSTRIAL, UrbanDistrict.COMMERCIAL, UrbanDistrict.RESIDENTIAL)) {
            val lore = CddaTerminalSystem.loreFor(district, 12345L, 10, 20)
            assertTrue(lore.header.isNotBlank())
            assertTrue(lore.lines.isNotEmpty())
        }
    }

    @Test
    fun repairAndSewingOptionBuildersSelectOnlyEligibleItems() {
        val skills = PlayerSkills().also { it.adjustXp(SkillId.FABRICATION, 200) }
        val maxCrowbar = ItemRegistry.get(ItemId.CROWBAR)!!.toolTier.durability
        val damagedCrowbar = InventorySlot(ItemId.CROWBAR, 1, durability = (maxCrowbar / 2).coerceAtLeast(1))
        val fullCrowbar = InventorySlot(ItemId.CROWBAR, 1, durability = maxCrowbar)
        val loadedPistol = InventorySlot(ItemId.PISTOL, 1, durability = 3)
        val vest = CddaClothingAndArmor.initializedSlot(ItemId.PADDED_VEST).let {
            val max = CddaClothingAndArmor.maxDurabilityFor(it)
            it.copy(durability = (max - 15).coerceAtLeast(1))
        }
        val slots = MutableList(44) { InventorySlot() }
        slots[0] = damagedCrowbar
        slots[1] = fullCrowbar
        slots[2] = loadedPistol
        slots[36] = vest

        val repairTargets = CddaFieldUtilities.listRepairTargets(slots, skills)
        assertEquals(listOf(0), repairTargets.map { it.slotIndex })
        assertTrue(repairTargets.first().projectedDur > damagedCrowbar.durability)

        val garments = CddaFieldUtilities.listDamagedGarments(slots)
        assertEquals(listOf(36), garments.map { it.slotIndex })
        assertTrue(garments.first().isWorn)
    }

    @Test
    fun campFlareAndSmokeParticleDefaultsAreConfigured() {
        val flare = ActiveCampFlare(x = 1f, y = 2f, z = 3f, remainingSeconds = 45f)
        assertEquals(45f, flare.maxSeconds, 0.001f)
        val smoke = Particle(0f, 1f, 0f, 0.1f, 0.6f, 0f, 0.2f, 2f, 2f, 0, gravity = -0.18f, growRate = 0.16f)
        assertTrue(smoke.gravity < 0f)
        assertTrue(smoke.growRate > 0f)
    }

    @Test
    fun customPlacedCddaMachinesEmitNonEmptyValidGeometry() {
        val styledBlocks = listOf(
            BlockId.COMPUTER_TERMINAL,
            BlockId.WINDOW_CURTAIN_CLOSED,
            BlockId.SOLAR_PANEL,
            BlockId.BATTERY_BANK,
            BlockId.FUEL_GENERATOR,
            BlockId.POWERED_WORKLIGHT,
            BlockId.POWERED_MINIFRIDGE,
            BlockId.CHARGING_STATION,
            BlockId.AUTODOC_RIG,
            BlockId.RAIN_FUNNEL,
            BlockId.SMOKING_RACK,
            BlockId.BUTCHER_RACK,
        )
        val world = WorldGrid()
        for (bid in styledBlocks) {
            val def = BlockRegistry.get(bid)
            assertTrue("${def.name} must not use CUBE style", def.renderStyle != RenderStyle.CUBE)
            var quads = 0
            val sink = object : VoxelMesher.QuadSink {
                override fun putQuad(
                    x0: Float, y0: Float, z0: Float,
                    x1: Float, y1: Float, z1: Float,
                    x2: Float, y2: Float, z2: Float,
                    x3: Float, y3: Float, z3: Float,
                    nx: Float, ny: Float, nz: Float,
                    u0: Float, vBottom: Float, u1: Float, vTop: Float,
                    emissive: Float,
                    light: Float,
                ) {
                    assertTrue("Invalid u0 for ${def.name}: $u0", u0 in 0f..1f)
                    assertTrue("Invalid u1 for ${def.name}: $u1", u1 in 0f..1f)
                    assertTrue("Invalid vBottom for ${def.name}: $vBottom", vBottom in 0f..1f)
                    assertTrue("Invalid vTop for ${def.name}: $vTop", vTop in 0f..1f)
                    quads++
                }
            }
            VoxelShapeMeshers.emitShape(world, 0, 1, 0, def, sink)
            assertTrue("${def.name} emitted $quads quads (expected > 6)", quads > 6)
        }
    }
}
