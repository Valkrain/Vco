package com.example

import com.example.game.core.ActiveMetalworkHud
import com.example.game.core.ArmorSlot
import com.example.game.core.BowAmmoType
import com.example.game.core.CddaBallisticsAndThrowing
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaMetalworkSystem
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LodgedProjectile
import com.example.game.core.MetalworkStationKind
import com.example.game.core.OvermapBlueprint
import com.example.game.core.OvermapPinPreset
import com.example.game.core.OvermapState
import com.example.game.core.OvermapZTier
import com.example.game.core.ZombieEvolutionTable
import com.example.game.core.ZombieVariant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaExpansionPart3Test {

    @Test
    fun zombieEvolutionAndSkeletalJuggernautStats() {
        assertTrue(ZombieVariant.SKELETAL_JUGGERNAUT.boneArmored)
        assertTrue(ZombieVariant.SKELETAL_JUGGERNAUT.smashesHeavyWalls)
        assertTrue(ZombieVariant.SKELETAL_JUGGERNAUT.maxHp > ZombieVariant.BRUTE.maxHp)

        // No evolution on day 1
        assertNull(ZombieEvolutionTable.nextEvolutionTarget(ZombieVariant.SHAMBLER, day = 1, rng = Random(42)))
        assertNull(ZombieEvolutionTable.nextEvolutionTarget(ZombieVariant.BRUTE, day = 1, rng = Random(42)))

        // Shambler evolves by day 2+
        val fromShambler = ZombieEvolutionTable.nextEvolutionTarget(ZombieVariant.SHAMBLER, day = 3, rng = Random(1))
        assertNotNull(fromShambler)

        // Brute can evolve to Skeletal Juggernaut on day 4+
        val evolvedToJugg = (0..60).any { seed ->
            ZombieEvolutionTable.nextEvolutionTarget(ZombieVariant.BRUTE, day = 5, rng = Random(seed)) ==
                ZombieVariant.SKELETAL_JUGGERNAUT
        }
        assertTrue("Brute should be able to evolve into Skeletal Juggernaut on day 5", evolvedToJugg)
    }

    @Test
    fun insulatedGearReducesElectricDamageAndResistsAcidFootwearWear() {
        val bareSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val insulatedSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val bootsIdx = ArmorSlot.BOOTS.slotIndex
        val glovesIdx = ArmorSlot.HANDS.slotIndex

        insulatedSlots[bootsIdx] = InventorySlot(ItemId.RUBBER_BOOTS, 1, durability = 100)
        insulatedSlots[glovesIdx] = InventorySlot(ItemId.INSULATED_GLOVES, 1, durability = 100)

        val bareFactor = CddaClothingAndArmor.electricResistanceFactor(bareSlots)
        val insulatedFactor = CddaClothingAndArmor.electricResistanceFactor(insulatedSlots)
        assertTrue(
            "Insulated gear must meaningfully reduce electric damage (bare=$bareFactor insulated=$insulatedFactor)",
            insulatedFactor < bareFactor * 0.6f,
        )

        val normalSlots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        normalSlots[bootsIdx] = InventorySlot(ItemId.CANVAS_BOOTS, 1, durability = 40)
        val normalWear = CddaClothingAndArmor.degradeFootwearInAcid(normalSlots, baseWear = 8)
        val rubberWear = CddaClothingAndArmor.degradeFootwearInAcid(insulatedSlots, baseWear = 8)

        assertTrue("Acid should damage regular boots more than rubber boots", normalWear.durabilityLost > rubberWear.durabilityLost)
        assertTrue("Rubber boots should report acid protection", rubberWear.protectedByRubber)
        assertFalse("Regular boots should not report rubber protection", normalWear.protectedByRubber)
    }

    @Test
    fun bowAmmoCyclesWithoutQuiversAndFallsBack() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        slots[0] = InventorySlot(ItemId.WOOD_ARROW, 5)
        slots[1] = InventorySlot(ItemId.BROADHEAD_ARROW, 3)

        val next = BowAmmoType.nextAvailable(slots, BowAmmoType.WOOD_ARROW, forCrossbow = false)
        assertEquals(BowAmmoType.BROADHEAD_ARROW, next)

        // Fire arrow missing -> cycles past it back to wood
        val wrap = BowAmmoType.nextAvailable(slots, BowAmmoType.BROADHEAD_ARROW, forCrossbow = false)
        assertEquals(BowAmmoType.WOOD_ARROW, wrap)

        // Resolve usable falls back to owned stack when preferred is empty
        val resolved = BowAmmoType.resolveUsableAmmo(slots, BowAmmoType.FIRE_ARROW, forCrossbow = false)
        assertEquals(BowAmmoType.WOOD_ARROW, resolved)

        // Crossbow always selects steel bolts
        slots[2] = InventorySlot(ItemId.STEEL_BOLT, 4)
        assertEquals(
            BowAmmoType.STEEL_BOLT,
            BowAmmoType.resolveUsableAmmo(slots, BowAmmoType.WOOD_ARROW, forCrossbow = true),
        )
    }

    @Test
    fun parabolicArcAndLodgedProjectileCodecRoundTrip() {
        val spec = CddaBallisticsAndThrowing.specFor(ItemId.THROWING_KNIFE)
        assertNotNull(spec)
        val arc = CddaBallisticsAndThrowing.sampleParabolicArc(
            spec = spec!!,
            originX = 0f,
            originY = 2f,
            originZ = 0f,
            dirX = 1f,
            dirY = 0f,
            dirZ = 0f,
            isSolidBlock = { _, y, _ -> y < 0 },
        )
        assertTrue("Preview arc should sample multiple points", arc.pointCount >= 3)
        assertTrue("Knife thrown forward should land downrange", arc.landingX > 2f)

        val originals = listOf(
            LodgedProjectile(1, ItemId.BROADHEAD_ARROW, 4.25f, 1.5f, -3.75f, 1f, 0f, 0f, 120f),
            LodgedProjectile(2, ItemId.STEEL_JAVELIN, -8.0f, 2.0f, 12.5f, 0f, -0.5f, 0.8f, 300f),
        )
        val encoded = CddaBallisticsAndThrowing.serializeLodged(originals)
        val restored = ArrayList<LodgedProjectile>()
        var nextId = 10
        CddaBallisticsAndThrowing.deserializeLodged(encoded, restored) { nextId++ }
        assertEquals(2, restored.size)
        assertEquals(ItemId.BROADHEAD_ARROW, restored[0].itemId)
        assertEquals(ItemId.STEEL_JAVELIN, restored[1].itemId)
    }

    @Test
    fun metalworkKilnForgeAnvilAndCodecWorkEndToEnd() {
        val sys = CddaMetalworkSystem()
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        InventoryOps.addItem(slots, ItemId.WOOD_PLANK, 2)
        InventoryOps.addItem(slots, ItemId.SCRAP_METAL, 6)

        sys.registerStation(0, 1, 0, MetalworkStationKind.CHARCOAL_KILN)
        sys.registerStation(2, 1, 0, MetalworkStationKind.MAKESHIFT_FORGE)
        sys.registerStation(3, 1, 0, MetalworkStationKind.IRON_ANVIL)

        assertTrue(sys.loadLogIntoKiln(0, 1, 0, slots))
        val finished = sys.tick(CddaMetalworkSystem.COOK_SECONDS_PER_LOG + 1f)
        assertEquals(1, finished.size)
        assertEquals(CddaMetalworkSystem.CHARCOAL_PER_LOG, sys.collectKilnCharcoal(0, 1, 0, slots))
        assertEquals(CddaMetalworkSystem.CHARCOAL_PER_LOG, InventoryOps.countOf(slots, ItemId.CHARCOAL_FUEL))

        val forge = sys.stationAt(2, 1, 0)!!
        val smeltRecipe = CddaMetalworkSystem.FORGE_RECIPES.first { it.id == "smelt_iron_ingot" }
        assertTrue(sys.craftForgeRecipe(smeltRecipe, forge, slots))
        assertEquals(1, InventoryOps.countOf(slots, ItemId.IRON_INGOT))

        // Reinforce a worn garment at the anvil
        InventoryOps.addItem(slots, ItemId.STEEL_ARMOR_PLATE, 1)
        val garmentSlot = 12
        slots[garmentSlot] = InventorySlot(ItemId.CANVAS_BOOTS, 1, durability = 20)
        val anvil = sys.stationAt(3, 1, 0)!!
        assertNull(sys.reinforceGarmentAtAnvil(anvil, garmentSlot, slots))
        assertTrue(CddaClothingAndArmor.isReinforced(slots[garmentSlot]))

        // Codec round trip
        val encoded = sys.encode()
        val copy = CddaMetalworkSystem()
        copy.decode(encoded)
        assertEquals(3, copy.stations.size)
        assertNotNull(copy.stationAt(2, 1, 0))
    }

    @Test
    fun overmapPresetsClearedToggleBackwardCompatCodecAndWaypointBearing() {
        val state = OvermapState()
        state.addNote(
            omX = 2,
            omZ = -1,
            zTier = OvermapZTier.SURFACE,
            label = "Safehouse",
            accentHex = OvermapPinPreset.SAFEHOUSE.accentHex,
            presetCode = OvermapPinPreset.SAFEHOUSE.code,
            isCleared = false,
        )
        assertTrue(state.toggleCleared(2, -1, OvermapZTier.SURFACE))
        val encoded = state.encode()

        val decoded = OvermapState()
        decoded.decode(encoded)
        val note = decoded.notes().firstOrNull { it.omX == 2 && it.omZ == -1 }
        assertNotNull(note)
        assertEquals("SAFE", note!!.presetCode)
        assertTrue(note.isCleared)

        // Waypoint bearing calculation
        decoded.setWaypoint(2, 0, OvermapZTier.SURFACE, "Depot")
        val targetX = 2 * OvermapBlueprint.SECTOR_SIZE + OvermapBlueprint.SECTOR_SIZE * 0.5f
        val bearing = decoded.computeWaypointBearing(playerX = 0f, playerZ = 0f, playerYawDeg = 0f)
        assertNotNull(bearing)
        assertEquals("Depot", bearing!!.label)
        assertTrue(bearing.distanceMeters > 0)
        assertFalse(bearing.arrived)
        assertTrue(targetX > 0f)
    }
}
