package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.AnimalDimensions
import com.example.game.core.AnimalKind
import com.example.game.core.BlockId
import com.example.game.core.BodyType
import com.example.game.core.CommandBus
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.SaveSnapshot
import com.example.game.data.WorldBackupCodec
import com.example.game.render.AnimalRigRenderer
import com.example.game.render.DynamicVoxelBatch
import com.example.game.sim.GameSimulation
import com.example.game.sim.PassiveAnimalEntityState
import com.example.game.sim.WorldPlacementAndUseHandler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnimalBodyTypesTest {

    private fun newSim(onSave: (SaveSnapshot) -> Unit = {}): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        return GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = { _: HudSnapshot -> },
            onRequestSave = onSave,
            onRequestClearSave = {},
            onRequestOpenCraft = {},
        ).also {
            it.animals.clear()
        }
    }

    @Test
    fun `every animal maps to its intended shared body type`() {
        assertEquals(BodyType.LIVESTOCK, AnimalKind.COW.bodyType)
        assertEquals(BodyType.LIVESTOCK, AnimalKind.SHEEP.bodyType)
        assertEquals(BodyType.LIVESTOCK, AnimalKind.PIG.bodyType)
        assertEquals(BodyType.BEAR, AnimalKind.POLAR_BEAR.bodyType)
        assertEquals(BodyType.BEAR, AnimalKind.PANDA.bodyType)
        assertEquals(BodyType.BIRD, AnimalKind.CHICKEN.bodyType)
        assertEquals(BodyType.BIRD, AnimalKind.PARROT.bodyType)
        assertEquals(BodyType.SWIMMER, AnimalKind.DOLPHIN.bodyType)
        assertEquals(BodyType.AMPHIBIAN, AnimalKind.FROG.bodyType)
    }

    @Test
    fun `smaller animals have wider size variance and babies have larger head ratio smaller than adult head`() {
        fun span(k: AnimalKind) = k.maxSizeVariance - k.minSizeVariance
        assertTrue(span(AnimalKind.CHICKEN) > span(AnimalKind.SHEEP))
        assertTrue(span(AnimalKind.PARROT) > span(AnimalKind.COW))
        assertTrue(span(AnimalKind.FROG) > span(AnimalKind.POLAR_BEAR))
        assertTrue(span(AnimalKind.SHEEP) > span(AnimalKind.COW))

        for (kind in AnimalKind.entries) {
            for (s in listOf(kind.minSizeVariance, 1.0f, kind.maxSizeVariance)) {
                val adult = AnimalDimensions.compute(kind, s, isBaby = false)
                val baby = AnimalDimensions.compute(kind, s, isBaby = true)
                assertTrue("${kind.name} baby body must be smaller than adult body", baby.bodyScale < adult.bodyScale)
                assertTrue("${kind.name} baby head must be larger than baby body", baby.headScale > baby.bodyScale)
                assertTrue("${kind.name} baby head must remain smaller than adult head", baby.headScale < adult.headScale)
                assertTrue("${kind.name} baby height must be shorter than adult height", baby.height < adult.height)
            }
        }
    }

    @Test
    fun `all five archetype rigs emit valid geometry for adults and babies`() {
        val batch = DynamicVoxelBatch(4096)
        for (kind in AnimalKind.entries) {
            for (isBaby in listOf(false, true)) {
                val state = PassiveAnimalEntityState(
                    id = kind.ordinal + (if (isBaby) 100 else 0),
                    kind = kind,
                    x = 0f,
                    y = 0f,
                    z = 0f,
                    yaw = 0f,
                    sizeScale = 1.0f,
                    isBaby = isBaby,
                    isMoving = true,
                    isAirborne = kind.bodyType == BodyType.BIRD || kind.bodyType == BodyType.AMPHIBIAN,
                    inWater = kind.bodyType == BodyType.SWIMMER,
                    animPhase = 1.2f,
                )
                batch.reset()
                AnimalRigRenderer.buildAnimal(batch, state, worldTime = 2.5f)
                assertTrue("${kind.name} (baby=$isBaby) emitted empty geometry", batch.vertexCount >= 180)
                assertTrue("${kind.name} (baby=$isBaby) exceeded batch budget", batch.vertexCount < 3000)
            }
        }

        // Verify dolphin body stays sleek/legless (adult dolphin height <= 0.62 and strictly shorter than cow)
        val dolphinDims = AnimalDimensions.compute(AnimalKind.DOLPHIN, 1.0f, isBaby = false)
        val cowDims = AnimalDimensions.compute(AnimalKind.COW, 1.0f, isBaby = false)
        assertTrue(dolphinDims.height < cowDims.height)
        assertEquals(0.5152f, dolphinDims.height, 0.01f)
    }

    @Test
    fun `archetype movement polish covers bird flutter-fall frog hop dolphin swim pitch and baby lifecycle`() {
        val sim = newSim()
        for (x in -5..5) for (z in -5..5) {
            sim.world.setBlock(x, 0, z, BlockId.GRASS)
        }

        // 1. Bird flutter-fall caps downward speed much slower than livestock
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.CHICKEN, 0.5f, 8.0f, 0.5f, sizeScale = 1.0f)
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 2.5f, 8.0f, 0.5f, sizeScale = 1.0f)
        val chicken = sim.animals[0]
        val cow = sim.animals[1]
        repeat(10) { sim.combatAndAiSystem.updateAnimals(0.05f) }
        assertTrue("Chicken should flutter-fall gently (vy=${chicken.vy})", chicken.vy >= -2.65f)
        assertTrue("Cow should fall faster than chicken mid-air (cow=${cow.vy}, chicken=${chicken.vy})", cow.vy < chicken.vy)
        repeat(30) { sim.combatAndAiSystem.updateAnimals(0.05f) }
        assertTrue("Chicken should still be fluttering higher than cow (chicken.y=${chicken.y}, cow.y=${cow.y})", chicken.y > cow.y)

        // 2. Frog periodically hops while moving on ground
        sim.animals.clear()
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.FROG, 0.5f, 1.0f, 0.5f, sizeScale = 1.0f)
        val frog = sim.animals[0]
        frog.walkDirX = 1f
        frog.walkTimer = 10f
        frog.hopCooldown = 0.02f
        sim.combatAndAiSystem.updateAnimals(0.05f)
        assertTrue("Frog should initiate hop impulse (vy=${frog.vy})", frog.vy > 2.0f)
        assertTrue("Frog should mark airborne during hop", frog.isAirborne)

        // 3. Dolphin pitches smoothly when swimming vertically in water
        sim.animals.clear()
        for (x in -3..3) for (z in -3..3) for (y in 0..3) {
            sim.world.setBlock(x, y, z, BlockId.WATER)
        }
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.DOLPHIN, 0.5f, 2.0f, 0.5f, sizeScale = 1.0f)
        val dolphin = sim.animals[0]
        dolphin.vy = 0.8f
        repeat(6) { sim.combatAndAiSystem.updateAnimals(0.05f) }
        assertTrue("Dolphin should report inWater=true", dolphin.inWater)
        assertTrue("Dolphin should smoothly tilt bodyPitchDeg (${dolphin.bodyPitchDeg})", dolphin.bodyPitchDeg != 0f)

        // 4. Baby animal does not produce farm loot while growing, then matures to adult cleanly
        sim.animals.clear()
        for (x in -4..4) for (z in -4..4) {
            sim.world.setBlock(x, 0, z, BlockId.GRASS)
            for (y in 1..4) sim.world.setBlock(x, y, z, BlockId.AIR)
        }
        sim.drops.clear()
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.SHEEP, 0.5f, 1.0f, 0.5f, sizeScale = 1.0f, isBaby = true)
        val babySheep = sim.animals[0]
        babySheep.growthTimer = 0.1f
        babySheep.produceTimer = 0.01f
        sim.combatAndAiSystem.updateAnimals(0.05f)
        assertTrue("Baby sheep must stay baby before timer hits 0", babySheep.isBaby)
        assertTrue("Baby sheep must not passively drop wool", sim.drops.isEmpty())
        sim.combatAndAiSystem.updateAnimals(0.06f)
        assertFalse("Baby sheep must mature into adult when growthTimer expires", babySheep.isBaby)
    }

    @Test
    fun `breeding spawns baby and feeding baby speeds growth plus backup round-trip preserves fields`() {
        var captured: SaveSnapshot? = null
        val sim = newSim(onSave = { captured = it })
        for (x in -4..4) for (z in -4..4) {
            sim.world.setBlock(x, 0, z, BlockId.GRASS)
        }
        sim.playerX = 0.5f
        sim.playerY = 1.0f
        sim.playerZ = 2.0f
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 2.5f, 1.0f, 0.5f, sizeScale = 1.02f)
        sim.combatAndAiSystem.spawnAnimal(AnimalKind.COW, 0.5f, 1.0f, 0.5f, sizeScale = 0.98f)
        sim.animals[0].fedTimer = 15f
        sim.slots[0] = InventorySlot(ItemId.WHEAT, 5)
        sim.selectedHotbarIndex = 0

        // Breed the second adult cow (directly in front of player) with the first fed adult
        val placer = WorldPlacementAndUseHandler(sim)
        placer.handlePlaceOrUse(0.5f, 2.0f, 2.0f, 0f, -0.4f, -0.9f, null)
        assertEquals(3, sim.animals.size)
        val baby = sim.animals.last()
        assertTrue("Bred offspring must be a baby", baby.isBaby)
        assertTrue("Baby growthTimer must be positive", baby.growthTimer > 100f)

        // Feed the baby directly to speed up maturation
        val beforeTimer = baby.growthTimer
        sim.animals.removeAt(0)
        sim.animals.removeAt(0)
        placer.handlePlaceOrUse(baby.x, baby.y + 1.0f, baby.z + 1.5f, 0f, -0.4f, -0.9f, null)
        assertTrue("Feeding a baby must reduce growthTimer", baby.growthTimer < beforeTimer)

        // Round-trip save through backup codec v4
        sim.flushSaveNow()
        val decoded = WorldBackupCodec.decode(WorldBackupCodec.encode(captured!!, savedAtMs = 999L))
        assertEquals(1, decoded.payload.animals.size)
        val savedBaby = decoded.payload.animals[0]
        assertTrue(savedBaby.isBaby)
        assertEquals(baby.sizeScale, savedBaby.sizeScale, 1e-4f)
        assertEquals(baby.growthTimer, savedBaby.growthTimer, 1e-3f)
    }
}
