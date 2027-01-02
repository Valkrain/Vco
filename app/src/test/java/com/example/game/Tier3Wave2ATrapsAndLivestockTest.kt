package com.example.game

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.game.core.BlockId
import com.example.game.core.CddaLivestockManager
import com.example.game.core.CddaTrapKind
import com.example.game.core.CddaTrapManager
import com.example.game.core.FluidKind
import com.example.game.core.GameCommand
import com.example.game.core.ItemId
import com.example.game.core.LivestockSpecies
import com.example.game.core.TargetedTrapHudState
import com.example.game.ui.LivestockPromptCard
import com.example.game.ui.TrapPromptCard
import com.example.ui.theme.VoidCraftTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Tier3Wave2ATrapsAndLivestockTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun playerSafeTraps_reloadWithRealAmmo_detonateAndPersistRoundTrip() {
        val traps = CddaTrapManager()

        // Reloadable shotgun trap starts unloaded and never harms the player
        traps.recordPlaced(4, 2, 6, CddaTrapKind.SHOTGUN_TRAP, playerPlaced = true)
        val unloaded = traps.trapAt(4, 2, 6)
        assertNotNull(unloaded)
        assertFalse(unloaded!!.armed)
        assertEquals(0, unloaded.loadedAmmo)
        assertNull(traps.triggerAt(4, 2, 6))
        assertNull(traps.triggerHostileForPlayer(4, 2, 6, BlockId.TRIPWIRE_ALARM))

        // Reloading with real shotgun shells arms it and consumes 1 shell per trigger
        assertTrue(traps.reloadTrap(4, 2, 6, 2))
        val armed = traps.trapAt(4, 2, 6)!!
        assertTrue(armed.armed)
        assertEquals(2, armed.loadedAmmo)
        assertNull(traps.triggerHostileForPlayer(4, 2, 6, BlockId.TRIPWIRE_ALARM))

        val shot1 = traps.triggerAt(4, 2, 6)
        assertNotNull(shot1)
        assertEquals(48f, shot1!!.damage, 0.01f)
        assertFalse(shot1.consumed)
        assertEquals(1, traps.trapAt(4, 2, 6)!!.loadedAmmo)

        // Acid/fire fluid trap stores fluid payload
        traps.recordPlaced(8, 2, 6, CddaTrapKind.ACID_FIRE_TRAP, playerPlaced = true)
        assertTrue(traps.reloadTrap(8, 2, 6, 1, fluid = FluidKind.ACID))
        assertEquals(FluidKind.ACID, traps.trapAt(8, 2, 6)!!.fluidPayload)

        // Landmine is explosive and player-safe when player-placed
        traps.recordPlaced(12, 2, 6, CddaTrapKind.LANDMINE, playerPlaced = true)
        assertNull(traps.triggerHostileForPlayer(12, 2, 6, BlockId.CALTROPS))

        // Spiked pit and electric fence mappings
        traps.recordPlaced(14, 2, 6, CddaTrapKind.SPIKED_PIT, playerPlaced = true)
        traps.recordPlaced(16, 2, 6, CddaTrapKind.ELECTRIC_FENCE, playerPlaced = true)
        assertEquals(CddaTrapKind.ELECTRIC_FENCE, CddaTrapKind.fromPlaceItemId(ItemId.ITEM_ELECTRIC_FENCE))

        // 9-field serialization round-trip preserves reload ammo and fluid payload
        val encoded = traps.serialize()
        val restored = CddaTrapManager()
        restored.deserialize(encoded)
        assertEquals(1, restored.trapAt(4, 2, 6)!!.loadedAmmo)
        assertEquals(FluidKind.ACID, restored.trapAt(8, 2, 6)!!.fluidPayload)
        assertTrue(restored.trapAt(12, 2, 6)!!.kind.isExplosive)
        assertTrue(restored.trapAt(16, 2, 6)!!.kind.usesPowerShock)

        // Legacy 7-field row remains deserializable
        val legacy = CddaTrapManager()
        legacy.deserialize("1:2:3:BEAR_TRAP:1:1:1")
        assertEquals(CddaTrapKind.BEAR_TRAP, legacy.trapAt(1, 2, 3)?.kind)

        // Landmine detonates on hostile target
        val boom = restored.triggerAt(12, 2, 6)
        assertNotNull(boom)
        assertTrue(boom!!.isExplosive)
        assertTrue(boom.consumed)
    }

    @Test
    fun livestockHusbandry_tameTetherProduceBreedRideAndPersist() {
        val mgr = CddaLivestockManager()
        val chicken = mgr.spawn(LivestockSpecies.CHICKEN, 2f, 4f, 2f, tamed = false, productReadyNow = true)!!
        val goat = mgr.spawn(LivestockSpecies.GOAT, 5f, 4f, 2f, tamed = true, productReadyNow = true)!!
        val cowA = mgr.spawn(LivestockSpecies.CATTLE, 8f, 4f, 2f, tamed = true, productReadyNow = true)!!
        val cowB = mgr.spawn(LivestockSpecies.CATTLE, 9f, 4f, 2f, tamed = true)!!
        val horse = mgr.spawn(LivestockSpecies.HORSE, 12f, 4f, 2f, tamed = false)!!

        // Taming chicken via feed unlocks egg collection
        assertEquals(0, mgr.collectProduct(chicken.id))
        mgr.feed(chicken.id)
        mgr.feed(chicken.id)
        assertTrue(chicken.tamed)
        assertEquals(ItemId.CHICKEN_EGG, mgr.collectProduct(chicken.id))

        // Milk goat and cattle
        assertEquals(ItemId.MILK_BOTTLE, mgr.collectProduct(goat.id))
        assertEquals(ItemId.MILK_BOTTLE, mgr.collectProduct(cowA.id))

        // Tether tamed animal to pen anchor
        val (tethered, _) = mgr.toggleTether(goat.id, 5, 4, 2)
        assertTrue(tethered)
        assertTrue(goat.isTethered)

        // Breed two tamed cattle
        val calf = mgr.breedWithNearbyMate(cowA.id)
        assertNotNull(calf)
        assertEquals(LivestockSpecies.CATTLE, calf!!.species)
        assertTrue(cowA.breedCooldownSec > 0f)
        assertTrue(cowB.breedCooldownSec > 0f)

        // Tame horse, equip saddle & saddlebags, transfer item, mount & tick stamina
        repeat(4) { mgr.feed(horse.id) }
        assertTrue(horse.tamed)
        assertFalse(mgr.mount(horse.id))
        assertTrue(mgr.equipSaddle(horse.id))
        assertTrue(mgr.equipSaddlebags(horse.id))
        assertEquals(3, mgr.addToSaddlebag(horse.id, ItemId.CANNED_FOOD, 3))
        assertTrue(mgr.mount(horse.id))
        assertTrue(mgr.rideSpeedMultiplier() > 1.3f)

        val beforeStamina = horse.stamina
        mgr.tick(2.0f, Random(7), isSolidBlock = { _, y, _ -> y <= 3 }, playerMoving = true, playerSprinting = true)
        assertTrue(horse.stamina < beforeStamina)

        // Persist via ;LIVE=
        val encoded = mgr.serialize()
        val restored = CddaLivestockManager()
        restored.deserialize(encoded)
        assertEquals(mgr.entities.size, restored.entities.size)
        assertEquals(horse.id, restored.mountedId)
        val rHorse = restored.getById(horse.id)!!
        assertTrue(rHorse.hasSaddle)
        assertTrue(rHorse.hasSaddlebags)
        assertEquals(ItemId.CANNED_FOOD, rHorse.saddlebags[0].itemId)
        assertEquals(3, rHorse.saddlebags[0].count)

        val taken = restored.takeFromSaddlebag(horse.id, 0)
        assertEquals(ItemId.CANNED_FOOD, taken?.itemId)
        assertNotNull(restored.dismount())
        assertEquals(0, restored.mountedId)
    }

    @Test
    fun trapAndLivestockCards_renderBadgesAndDispatchCommands() {
        val dispatched = mutableListOf<GameCommand>()
        val mgr = CddaLivestockManager()
        val horse = mgr.spawn(LivestockSpecies.HORSE, 0f, 4f, 0f, tamed = true, hasSaddle = true, hasSaddlebags = true)!!
        mgr.addToSaddlebag(horse.id, ItemId.CHICKEN_EGG, 2)
        val horseHud = mgr.toHudState(horse)

        composeRule.setContent {
            VoidCraftTheme {
                androidx.compose.foundation.layout.Column {
                    TrapPromptCard(
                        trap = TargetedTrapHudState(
                            x = 3, y = 4, z = 5,
                            trapKind = CddaTrapKind.SHOTGUN_TRAP,
                            armed = false,
                            usesLeft = 0,
                            playerPlaced = true,
                            disarmSuccessPercent = 80,
                            devicesLevel = 2,
                            loadedAmmo = 0,
                            maxAmmo = 2,
                            ammoLabel = "Shotgun Shells",
                            canReload = true,
                            isPlayerSafe = true,
                        ),
                        onCommand = { dispatched.add(it) },
                    )
                    LivestockPromptCard(
                        animal = horseHud,
                        selectedHotbarIndex = 0,
                        onCommand = { dispatched.add(it) },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("trap_safe_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_trap_reload").performClick()
        assertTrue(dispatched.any { it is GameCommand.ReloadTrap })

        composeRule.onNodeWithTag("livestock_status_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_horse_mount").performClick()
        assertTrue(dispatched.any { it is GameCommand.ToggleMountHorse })

        composeRule.onNodeWithTag("btn_saddlebag_take_0").performClick()
        assertTrue(dispatched.any { it is GameCommand.TransferToSaddlebag && !it.toBag })
    }
}
