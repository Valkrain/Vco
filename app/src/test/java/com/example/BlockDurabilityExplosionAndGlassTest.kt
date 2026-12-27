package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BlockId
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.RaycastHit
import com.example.game.core.TileId
import com.example.game.core.WorldMode
import com.example.game.sim.GameSimulation
import com.example.game.sim.LootDrop
import com.example.game.sim.Projectile
import com.example.game.sim.ProjectileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.floor

class BlockDurabilityExplosionAndGlassTest {

    private fun newCddaSim(seed: Long = 1337L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = seed, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        return sim
    }

    private fun buildClearRoom(sim: GameSimulation): Triple<Int, Int, Int> {
        val cx = floor(sim.world.spawnX).toInt()
        val cy = floor(sim.world.spawnY).toInt() + 4
        val cz = floor(sim.world.spawnZ).toInt()
        for (x in (cx - 7)..(cx + 7)) {
            for (z in (cz - 7)..(cz + 7)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 6)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
        sim.playerX = cx + 0.5f
        sim.playerY = cy + 1.0f
        sim.playerZ = cz + 0.5f
        sim.yaw = 0f
        sim.pitch = 0f
        sim.velX = 0f
        sim.velY = 0f
        sim.velZ = 0f
        sim.onGround = true
        return Triple(cx, cy, cz)
    }

    @Test
    fun blockDurabilityPersistsAcrossMiningPausesTargetSwitchesAndBlockReplacement() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildClearRoom(sim)
        val bx = cx
        val by = cy + 2
        val bz = cz - 2
        sim.world.setBlock(bx, by, bz, BlockId.OAK_PLANKS)
        sim.world.setBlock(bx + 1, by, bz, BlockId.OAK_PLANKS)

        // Hold an axe so mining oak planks succeeds in CDDA mode
        sim.slots[0] = InventorySlot(ItemId.SCRAP_AXE, 1, durability = 200)
        sim.selectedHotbarIndex = 0
        sim.yaw = 0f
        sim.pitch = 0f

        val maxHp = sim.blockDamageSystem.maxDurability(BlockId.OAK_PLANKS)
        assertTrue(maxHp.isFinite() && maxHp > 0f)

        // Mine partially (2 short ticks so block is damaged, not yet broken)
        sim.input.isMining = true
        repeat(2) { sim.worldInteractionSystem.updateRaycastAndActions(0.05f) }
        val midDamage = sim.blockDamageSystem.getDamage(bx, by, bz)
        val midFrac = sim.blockDamageSystem.getDamageFraction(bx, by, bz)
        assertTrue("Expected partial damage on oak planks, got $midDamage / $maxHp", midDamage > 0f && midDamage < maxHp)
        assertEquals(midFrac, sim.breakProgress, 0.001f)
        assertEquals(BlockId.OAK_PLANKS, sim.world.getBlock(bx, by, bz))

        // Stop mining and step several frames — durability must NOT regenerate
        sim.input.isMining = false
        repeat(20) { sim.worldInteractionSystem.updateRaycastAndActions(0.05f) }
        assertEquals(midDamage, sim.blockDamageSystem.getDamage(bx, by, bz), 0.001f)

        // Turn to face neighbor block — first block stays damaged, neighbor is untouched
        sim.yaw = 26f
        sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        assertEquals(0f, sim.blockDamageSystem.getDamage(bx + 1, by, bz), 0.001f)
        assertEquals(midDamage, sim.blockDamageSystem.getDamage(bx, by, bz), 0.001f)
        assertEquals(0f, sim.breakProgress, 0.001f)

        // Turning back restores breakProgress immediately
        sim.yaw = 0f
        sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        assertEquals(midFrac, sim.breakProgress, 0.001f)

        // Replacing block with a different ID automatically clears stale durability entry
        sim.world.setBlock(bx, by, bz, BlockId.STONE)
        assertEquals(0f, sim.blockDamageSystem.getDamage(bx, by, bz), 0.001f)

        // Finishing mining destroys block and removes damage entry
        sim.world.setBlock(bx, by, bz, BlockId.OAK_PLANKS)
        sim.input.isMining = true
        repeat(600) {
            if (sim.world.getBlock(bx, by, bz) == BlockId.AIR) return@repeat
            sim.worldInteractionSystem.updateRaycastAndActions(0.05f)
        }
        assertEquals(BlockId.AIR, sim.world.getBlock(bx, by, bz))
        assertEquals(0f, sim.blockDamageSystem.getDamage(bx, by, bz), 0.001f)
    }

    @Test
    fun explosionDamagesBlocksRadiallyAndDestroysCloseItemsWhileFlingingOuterItems() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildClearRoom(sim)
        val by = cy + 1
        val ex = cx + 0.5f
        val ey = by + 0.5f
        val ez = cz + 0.5f

        // Place cinder block wall segments at distances 1, 2, 3, 4, and 6 (outside 4.5 radius)
        sim.world.setBlock(cx + 1, by, cz, BlockId.CINDER_BLOCK)
        sim.world.setBlock(cx + 2, by, cz, BlockId.CINDER_BLOCK)
        sim.world.setBlock(cx + 3, by, cz, BlockId.CINDER_BLOCK)
        sim.world.setBlock(cx + 4, by, cz, BlockId.CINDER_BLOCK)
        sim.world.setBlock(cx + 6, by, cz, BlockId.CINDER_BLOCK)
        // Put player far enough away not to respawn during detonation
        sim.playerX = cx - 6f
        sim.playerZ = cz - 6f

        sim.drops.clear()
        val closeDrop = LootDrop(ex + 0.6f, ey, ez, 0f, 0f, 0f, ItemId.BANDAGE, 1, id = 101L)
        val outerDrop = LootDrop(ex + 3.4f, ey, ez, 0f, 0f, 0f, ItemId.MEDKIT, 1, id = 102L)
        val safeDrop = LootDrop(ex + 6.0f, ey, ez, 0f, 0f, 0f, ItemId.CANNED_FOOD, 1, id = 103L)
        sim.drops.add(closeDrop)
        sim.drops.add(outerDrop)
        sim.drops.add(safeDrop)

        val grenade = Projectile(
            x = ex, y = ey, z = ez,
            vx = 0f, vy = 0f, vz = 0f,
            damage = 16.0f, life = 1f, tileId = TileId.MAT_OLIVE_DRAB,
            fromPlayer = true, kind = ProjectileKind.GRENADE, sourceItemId = ItemId.FRAG_GRENADE,
        )
        sim.scavengerItemsHandler.detonateGrenade(grenade)

        // Closest building block destroyed by blast core (may leave a non-solid RUBBLE_PILE sprite)
        val blastedCell = sim.world.getBlock(cx + 1, by, cz)
        assertTrue(
            "Expected destroyed CINDER_BLOCK to become AIR or RUBBLE_PILE, got $blastedCell",
            blastedCell == BlockId.AIR || blastedCell == BlockId.RUBBLE_PILE,
        )

        // Mid/outer blocks survive with strictly decreasing damage fraction as distance grows
        val d2 = sim.blockDamageSystem.getDamageFraction(cx + 2, by, cz)
        val d3 = sim.blockDamageSystem.getDamageFraction(cx + 3, by, cz)
        val d4 = sim.blockDamageSystem.getDamageFraction(cx + 4, by, cz)
        val d6 = sim.blockDamageSystem.getDamageFraction(cx + 6, by, cz)
        assertTrue("Expected block at dist 2 damaged, got $d2", d2 > 0.2f)
        assertTrue("Expected falloff d2 ($d2) > d3 ($d3)", d2 > d3)
        assertTrue("Expected falloff d3 ($d3) > d4 ($d4)", d3 > d4)
        assertEquals("Block outside blast radius must stay undamaged", 0f, d6, 0.001f)

        // Close ground item destroyed; outer item survives and is flung outward; safe item untouched
        assertFalse("Close ground item must be destroyed by explosion", sim.drops.any { it.id == 101L })
        val survivingOuter = sim.drops.firstOrNull { it.id == 102L }
        assertTrue("Outer ground item should survive", survivingOuter != null)
        assertTrue("Outer ground item should be knocked outward (+X), got vx=${survivingOuter!!.vx}", survivingOuter.vx > 0.5f)
        val untouchedSafe = sim.drops.firstOrNull { it.id == 103L }
        assertTrue("Item outside blast radius should survive untouched", untouchedSafe != null)
        assertEquals(0f, untouchedSafe!!.vx, 0.001f)
    }

    @Test
    fun bulletsAndPelletsDamageAndShatterGlassBlocksButNotSolidCover() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildClearRoom(sim)
        val gx = cx
        val gy = cy + 1
        val gz = cz - 2

        // 1. CRACKED_GLASS (maxHp = 7.0f): SMG bullet (5.5f) cracks on first hit, shatters on second
        sim.world.setBlock(gx, gy, gz, BlockId.CRACKED_GLASS)
        sim.projectiles.clear()
        sim.projectiles.add(
            Projectile(
                x = gx + 0.5f, y = gy + 0.5f, z = gz + 0.9f,
                vx = 0f, vy = 0f, vz = -30f,
                damage = 5.5f, life = 1f, tileId = TileId.MAT_BRASS,
                fromPlayer = true, gravity = 0f, kind = ProjectileKind.BULLET, sourceItemId = ItemId.SMG,
            ),
        )
        sim.combatAndAiSystem.updateProjectilesAndShockwaves(0.02f)
        assertEquals(BlockId.CRACKED_GLASS, sim.world.getBlock(gx, gy, gz))
        val afterFirst = sim.blockDamageSystem.getDamage(gx, gy, gz)
        assertEquals(5.5f, afterFirst, 0.01f)
        assertTrue(sim.projectiles.isEmpty())

        sim.projectiles.add(
            Projectile(
                x = gx + 0.5f, y = gy + 0.5f, z = gz + 0.9f,
                vx = 0f, vy = 0f, vz = -30f,
                damage = 5.5f, life = 1f, tileId = TileId.MAT_BRASS,
                fromPlayer = true, gravity = 0f, kind = ProjectileKind.BULLET, sourceItemId = ItemId.SMG,
            ),
        )
        sim.combatAndAiSystem.updateProjectilesAndShockwaves(0.02f)
        assertEquals("Second SMG hit should shatter CRACKED_GLASS", BlockId.AIR, sim.world.getBlock(gx, gy, gz))
        assertEquals(0f, sim.blockDamageSystem.getDamage(gx, gy, gz), 0.001f)

        // 2. VOID_GLASS (maxHp = 18.0f): Shotgun pellet damages without instant shatter
        sim.world.setBlock(gx, gy, gz, BlockId.VOID_GLASS)
        sim.projectiles.add(
            Projectile(
                x = gx + 0.5f, y = gy + 0.5f, z = gz + 0.9f,
                vx = 0f, vy = 0f, vz = -30f,
                damage = 6.0f, life = 1f, tileId = TileId.MAT_WORN_STEEL,
                fromPlayer = true, gravity = 0f, kind = ProjectileKind.PELLET, sourceItemId = ItemId.SHOTGUN,
            ),
        )
        sim.combatAndAiSystem.updateProjectilesAndShockwaves(0.02f)
        assertEquals(BlockId.VOID_GLASS, sim.world.getBlock(gx, gy, gz))
        assertEquals(6.0f, sim.blockDamageSystem.getDamage(gx, gy, gz), 0.01f)

        // 3. Solid cover (CINDER_BLOCK) is NOT damaged by regular bullets
        sim.world.setBlock(gx, gy, gz, BlockId.CINDER_BLOCK)
        sim.projectiles.add(
            Projectile(
                x = gx + 0.5f, y = gy + 0.5f, z = gz + 0.9f,
                vx = 0f, vy = 0f, vz = -30f,
                damage = 14.0f, life = 1f, tileId = TileId.MAT_BRASS,
                fromPlayer = true, gravity = 0f, kind = ProjectileKind.BULLET, sourceItemId = ItemId.RIFLE,
            ),
        )
        sim.combatAndAiSystem.updateProjectilesAndShockwaves(0.02f)
        assertEquals(BlockId.CINDER_BLOCK, sim.world.getBlock(gx, gy, gz))
        assertEquals(0f, sim.blockDamageSystem.getDamage(gx, gy, gz), 0.001f)
    }

    @Test
    fun variedBushAndRubbleSpritesAndExplosionRubblePopulateProperly() {
        // Atlas bounds and block metadata
        val expectedTiles = listOf(
            com.example.game.core.CddaTileId.FORAGE_BUSH_FULL,
            com.example.game.core.CddaTileId.FORAGE_BUSH_FULL_1,
            com.example.game.core.CddaTileId.FORAGE_BUSH_FULL_2,
            com.example.game.core.CddaTileId.FORAGE_BUSH_FULL_3,
            com.example.game.core.CddaTileId.FORAGE_BUSH_BARE,
            com.example.game.core.CddaTileId.FORAGE_BUSH_BARE_1,
            com.example.game.core.CddaTileId.FORAGE_BUSH_BARE_2,
            com.example.game.core.CddaTileId.FORAGE_BUSH_BARE_3,
            com.example.game.core.CddaTileId.RUBBLE_PILE_0,
            com.example.game.core.CddaTileId.RUBBLE_PILE_1,
            com.example.game.core.CddaTileId.RUBBLE_PILE_2,
            com.example.game.core.CddaTileId.RUBBLE_PILE_3,
        )
        assertTrue(com.example.game.core.CddaTileId.LAST < 512)
        for (tid in expectedTiles) {
            assertTrue("Tile $tid out of CDDA atlas range", tid in com.example.game.core.CddaTileId.FIRST..com.example.game.core.CddaTileId.LAST)
        }
        val rubbleDef = com.example.game.core.BlockRegistry.get(BlockId.RUBBLE_PILE)
        assertFalse(rubbleDef.solid)
        assertTrue(rubbleDef.translucent)
        assertEquals(com.example.game.core.RenderStyle.CROSS_QUAD, rubbleDef.renderStyle)
        assertTrue(com.example.game.core.BlockRegistry.isBuildingBlock(BlockId.URBAN_BRICK))
        assertTrue(com.example.game.core.BlockRegistry.isBuildingBlock(BlockId.DRYWALL))
        assertFalse(com.example.game.core.BlockRegistry.isBuildingBlock(BlockId.DIRT))

        // Blasting a brick building wall populates varied RUBBLE_PILE sprites over the floor
        val sim = newCddaSim(seed = 777L)
        val (cx, cy, cz) = buildClearRoom(sim)
        val by = cy + 1
        for (x in (cx - 1)..(cx + 1)) {
            for (y in by..(by + 2)) {
                sim.world.setBlock(x, y, cz - 1, BlockId.URBAN_BRICK)
            }
        }
        sim.playerX = cx + 6f
        sim.playerZ = cz + 6f
        sim.blockDamageSystem.applyExplosion(cx + 0.5f, by + 0.5f, cz + 0.2f, radius = 4.5f, peakBlockDamage = 80f)

        var rubbleCount = 0
        for (x in (cx - 4)..(cx + 4)) {
            for (z in (cz - 4)..(cz + 4)) {
                for (y in by..(by + 2)) {
                    if (sim.world.getBlock(x, y, z) == BlockId.RUBBLE_PILE) rubbleCount++
                }
            }
        }
        assertTrue("Expected explosion destroying brick building wall to scatter RUBBLE_PILE sprites, got $rubbleCount", rubbleCount > 0)

        // Blasting pure dirt (non-building blocks) should NOT spawn RUBBLE_PILE sprites
        val simDirt = newCddaSim(seed = 888L)
        val (dx, dy, dz) = buildClearRoom(simDirt)
        for (x in (dx - 1)..(dx + 1)) {
            simDirt.world.setBlock(x, dy + 1, dz - 1, BlockId.DIRT)
        }
        simDirt.playerX = dx + 6f
        simDirt.playerZ = dz + 6f
        simDirt.blockDamageSystem.applyExplosion(dx + 0.5f, dy + 1.5f, dz + 0.2f, radius = 4.5f, peakBlockDamage = 80f)
        var dirtRubble = 0
        for (x in (dx - 4)..(dx + 4)) {
            for (z in (dz - 4)..(dz + 4)) {
                for (y in (dy + 1)..(dy + 3)) {
                    if (simDirt.world.getBlock(x, y, z) == BlockId.RUBBLE_PILE) dirtRubble++
                }
            }
        }
        assertEquals("Blasting non-building dirt must not spawn building RUBBLE_PILE sprites", 0, dirtRubble)
    }
}
