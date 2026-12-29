package com.example

import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.BlockOrientation
import com.example.game.core.CddaBuildingVariants
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaRoomClearingRules
import com.example.game.core.CommandBus
import com.example.game.core.InputState
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.QuickDrawRigState
import com.example.game.core.UrbanDistrict
import com.example.game.core.WorldMode
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import com.example.game.sim.GrowthNode
import com.example.game.sim.ProjectileKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CddaRoomClearingAndBreachingTest {

    private fun newCddaSim(seed: Long = 774411L): GameSimulation {
        val audio = ProceduralAudioEngine().also { it.enabled = false }
        val sim = GameSimulation(
            input = InputState(),
            commands = CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, saveNow = false, worldSeed = seed)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.zombieAndStealthSystem.clearAll()
        return sim
    }

    private fun buildOpenPlatform(sim: GameSimulation, halfSize: Int = 7): Triple<Int, Int, Int> {
        val cx = kotlin.math.floor(sim.world.spawnX).toInt()
        val cy = kotlin.math.floor(sim.world.spawnY).toInt().coerceAtLeast(1)
        val cz = kotlin.math.floor(sim.world.spawnZ).toInt()
        for (x in (cx - halfSize)..(cx + halfSize)) {
            for (z in (cz - halfSize)..(cz + halfSize)) {
                sim.world.setBlock(x, cy, z, BlockId.ASPHALT)
                for (y in (cy + 1)..(cy + 5)) {
                    sim.world.setBlock(x, y, z, BlockId.AIR)
                }
            }
        }
        sim.playerX = cx + 0.5f
        sim.playerY = (cy + 1).toFloat()
        sim.playerZ = cz + 0.5f
        sim.onGround = true
        return Triple(cx, cy + 1, cz)
    }

    @Test
    fun twoBlockTallSolidDoorsSyncAndBlockSightlinesUntilOpened() {
        val sim = newCddaSim()
        val (bx, by, bz) = buildOpenPlatform(sim)
        val lowerState = BlockOrientation.withFacing(0, 0)
        sim.world.setBlock(bx, by, bz, BlockId.WOOD_DOOR)
        sim.world.setBlock(bx, by + 1, bz, BlockId.WOOD_DOOR)
        sim.redstoneAndUtilitySystem.syncDoorState(bx, by, bz, lowerState)

        val stLow = sim.blockStates[GrowthNode.packCoord(bx, by, bz)] ?: 0
        val stHigh = sim.blockStates[GrowthNode.packCoord(bx, by + 1, bz)] ?: 0
        assertFalse(BlockOrientation.isDoorUpperHalf(stLow))
        assertTrue(BlockOrientation.isDoorUpperHalf(stHigh))
        assertFalse(BlockOrientation.isDoorOpenBit(stLow))
        assertFalse(BlockOrientation.isDoorOpenBit(stHigh))

        // Closed solid two-block door blocks sightline across BOTH lower and upper halves
        assertFalse(
            "Closed lower door half must block LOS",
            sim.zombieAndStealthSystem.hasLineOfSight(bx + 0.5f, by + 0.5f, bz - 1.5f, bx + 0.5f, by + 0.5f, bz + 2.5f),
        )
        assertFalse(
            "Closed upper door half must be 100% solid and block LOS",
            sim.zombieAndStealthSystem.hasLineOfSight(bx + 0.5f, by + 1.5f, bz - 1.5f, bx + 0.5f, by + 1.5f, bz + 2.5f),
        )

        // Toggling the upper half opens BOTH halves atomically
        sim.playerX = bx + 0.5f
        sim.playerY = by.toFloat()
        sim.playerZ = bz - 0.5f
        sim.redstoneAndUtilitySystem.toggleWoodDoor(bx, by + 1, bz)
        val openLow = sim.blockStates[GrowthNode.packCoord(bx, by, bz)] ?: 0
        val openHigh = sim.blockStates[GrowthNode.packCoord(bx, by + 1, bz)] ?: 0
        assertTrue(BlockOrientation.isDoorOpenBit(openLow))
        assertTrue(BlockOrientation.isDoorOpenBit(openHigh))
        assertTrue(
            "Opened door must permit LOS through upper half",
            sim.zombieAndStealthSystem.hasLineOfSight(bx + 0.5f, by + 1.5f, bz - 1.5f, bx + 0.5f, by + 1.5f, bz + 2.5f),
        )

        // Generated urban buildings place matching 2-block-tall doors
        val voxels = HashMap<Triple<Int, Int, Int>, Byte>()
        val states = HashMap<Triple<Int, Int, Int>, Int>()
        CddaBuildingVariants.stampLot(
            worldSeed = 424242L,
            district = UrbanDistrict.RESIDENTIAL,
            cellX = 2,
            cellZ = 3,
            lotMinX = 0,
            lotMaxX = 15,
            lotMinZ = 0,
            lotMaxZ = 15,
            clipPut = { x, y, z, id -> voxels[Triple(x, y, z)] = id },
            clipState = { x, y, z, st -> states[Triple(x, y, z)] = st },
        )
        val lowerDoors = voxels.entries.filter { (k, id) ->
            BlockId.isDoorBlock(id) && !BlockOrientation.isDoorUpperHalf(states[k] ?: 0)
        }
        assertTrue("Expected generated residential building to contain doors", lowerDoors.isNotEmpty())
        for ((k, id) in lowerDoors) {
            val upperKey = Triple(k.first, k.second + 1, k.third)
            assertEquals("Every lower door half must have matching upper half", id, voxels[upperKey])
            assertTrue("Upper door half must set DOOR_UPPER_HALF_BIT", BlockOrientation.isDoorUpperHalf(states[upperKey] ?: 0))
        }
    }

    @Test
    fun doorwayListeningIsSilentAndDetectsFarSideZombiesWhileSafePeekingKeepsBodyConcealed() {
        val sim = newCddaSim()
        val (bx, by, bz) = buildOpenPlatform(sim)
        sim.world.setBlock(bx, by, bz, BlockId.WOOD_DOOR)
        sim.world.setBlock(bx, by + 1, bz, BlockId.WOOD_DOOR)
        sim.redstoneAndUtilitySystem.syncDoorState(bx, by, bz, BlockOrientation.withFacing(0, 0))

        sim.playerX = bx + 0.5f
        sim.playerY = by.toFloat()
        sim.playerZ = bz - 0.5f
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.noiseEvents.clear()

        // Quiet room check — zero noise emitted
        val quietReadout = sim.furnitureSystem.listenAtDoor(bx, by, bz)
        assertNotNull(quietReadout)
        assertTrue("Expected silence readout, got: $quietReadout", quietReadout!!.contains("Quiet", ignoreCase = true))
        assertTrue("Listening at a door must emit zero noise", sim.zombieAndStealthSystem.noiseEvents.isEmpty())

        // Spawn a Screamer on the far side of the door
        sim.zombieAndStealthSystem.zombies.add(
            ZombieEntityState(
                id = 901,
                variant = ZombieVariant.SCREAMER,
                x = bx + 0.5f,
                y = by.toFloat(),
                z = bz + 3.0f,
                yaw = 0f,
                hp = ZombieVariant.SCREAMER.maxHp,
            ),
        )
        val alertReadout = sim.furnitureSystem.listenAtDoor(bx, by, bz)
        assertNotNull(alertReadout)
        assertTrue("Expected Screamer/zombie audio cue, got: $alertReadout", alertReadout!!.contains("shrill", ignoreCase = true) || alertReadout.contains("1"))
        assertTrue("Listening must still emit zero noise", sim.zombieAndStealthSystem.noiseEvents.isEmpty())

        // Safe peeking around a corner moves camera offset without moving physical playerX/Y/Z
        sim.world.setBlock(bx - 1, by, bz, BlockId.URBAN_BRICK)
        sim.world.setBlock(bx - 1, by + 1, bz, BlockId.URBAN_BRICK)
        sim.world.setBlock(bx, by, bz, BlockId.AIR)
        sim.world.setBlock(bx, by + 1, bz, BlockId.AIR)
        sim.playerX = bx - 0.5f
        sim.playerZ = bz - 0.5f
        sim.yaw = 180f // looking +Z toward corner wall
        val origX = sim.playerX
        val origY = sim.playerY
        val origZ = sim.playerZ
        sim.furnitureSystem.togglePeek()
        assertFalse("Expected peek to activate near corner", sim.peekDirLabel.isNullOrEmpty())
        assertEquals(origX, sim.playerX, 0.001f)
        assertEquals(origY, sim.playerY, 0.001f)
        assertEquals(origZ, sim.playerZ, 0.001f)
    }

    @Test
    fun packDropStrictlyRequiresWornBackpackAndQuickDrawHolstersSwapCleanly() {
        val sim = newCddaSim()
        // Clear any starting backpack
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot()
        assertFalse("Should not be wearing backpack", sim.isWearingBackpack())
        assertFalse("Pack drop MUST fail when no backpack is worn", sim.dropWornBackpack())
        assertTrue("No dropped pack should spawn when refused", sim.droppedPacks.isEmpty())

        // Equip Scavenger Backpack + load items
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.SCAVENGER_BACKPACK, 1)
        sim.slots[10] = InventorySlot(ItemId.CANNED_FOOD, 3)
        assertTrue(sim.isWearingBackpack())
        assertTrue("Pack drop should succeed while wearing backpack", sim.dropWornBackpack())
        assertFalse("Backpack slot should now be empty", sim.isWearingBackpack())
        assertEquals(1, sim.droppedPacks.size)

        // Retrieve dropped pack
        assertTrue("Should retrieve nearby dropped pack", sim.retrieveDroppedPack(sim.droppedPacks.first().id))
        assertTrue("Backpack should be re-equipped after retrieve", sim.isWearingBackpack())
        assertEquals(ItemId.SCAVENGER_BACKPACK, sim.slots[ArmorSlot.BACK.slotIndex].itemId)
        assertTrue("Dropped pack list should be empty after retrieve", sim.droppedPacks.isEmpty())

        // Pistol Holster & Utility Sheath quick-draw compatibility and instant swaps
        sim.slots[0] = InventorySlot(ItemId.PISTOL_HOLSTER, 1)
        assertTrue(sim.roomClearingHandler.equipQuickDrawWearable(0))
        assertTrue(sim.quickDrawRig.wearingHolster)

        sim.slots[0] = InventorySlot(ItemId.UTILITY_SHEATH, 1)
        assertTrue(sim.roomClearingHandler.equipQuickDrawWearable(0))
        assertTrue(sim.quickDrawRig.wearingSheath)

        // Reject Rifle in Pistol Holster
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(ItemId.RIFLE, 1)
        assertFalse("Rifle must not fit in Pistol Holster", sim.quickDrawHolster())

        // Stow & draw Pistol
        sim.slots[0] = InventorySlot(ItemId.PISTOL, 1, durability = 12)
        assertTrue("Pistol should stow into holster", sim.quickDrawHolster())
        assertTrue("Hotbar slot should be empty after stowing pistol", sim.slots[0].isEmpty)
        assertEquals(ItemId.PISTOL, sim.quickDrawRig.holsteredSlot.itemId)

        assertTrue("Pistol should draw back out of holster", sim.quickDrawHolster())
        assertEquals(ItemId.PISTOL, sim.slots[0].itemId)
        assertEquals(12, sim.slots[0].durability)
        assertTrue(sim.quickDrawRig.holsteredSlot.isEmpty)

        // Stow & draw Combat Knife in Utility Sheath
        sim.slots[0] = InventorySlot(ItemId.COMBAT_KNIFE, 1, durability = 40)
        assertTrue("Combat Knife should fit in Utility Sheath", sim.quickDrawSheath())
        assertEquals(ItemId.COMBAT_KNIFE, sim.quickDrawRig.sheathedSlot.itemId)
        assertTrue("Combat Knife should draw back out of Utility Sheath", sim.quickDrawSheath())
        assertEquals(ItemId.COMBAT_KNIFE, sim.slots[0].itemId)
    }

    @Test
    fun molotovSmokeNoisemakerC4AndSilentArcheryWorkEndToEnd() {
        val sim = newCddaSim()
        val (cx, cy, cz) = buildOpenPlatform(sim)

        // 1. Molotov splash ignites floor
        val lit = sim.farmingAndFireSystem.spawnMolotovSplash(cx, cy, cz)
        assertTrue("Molotov splash must ignite at least 1 cell", lit >= 1)

        // 2. Smoke Grenade spawns persistent cloud that blocks zombie LOS
        sim.farmingAndFireSystem.spawnTacticalSmokeCloud(cx + 0.5f, cy.toFloat(), cz + 2.5f, radius = 4.2f, durationSec = 18f, peakDensity = 0.94f)
        assertTrue(
            "Smoke density inside tactical cloud must be high",
            sim.farmingAndFireSystem.sampleSmokeDensityAt(cx + 0.5f, cy + 0.5f, cz + 2.5f) > 0.5f,
        )
        assertFalse(
            "Tactical smoke cloud must break zombie line of sight",
            sim.zombieAndStealthSystem.hasLineOfSight(cx + 0.5f, cy + 0.6f, cz - 2.0f, cx + 0.5f, cy + 0.6f, cz + 6.0f),
        )

        // 3. Wind-up Noisemaker emits loud 76 dB lure pulses
        sim.zombieAndStealthSystem.noiseEvents.clear()
        sim.roomClearingHandler.spawnActiveNoisemaker(cx + 0.5f, cy.toFloat(), cz + 0.5f)
        assertTrue(sim.zombieAndStealthSystem.noiseEvents.any { it.decibels >= 70f })

        // 4. C4 Breaching Charge blasts BOTH halves of a locked Bunker Door
        val dx = cx - 2; val dy = cy; val dz = cz
        sim.world.setBlock(dx, dy, dz, BlockId.BUNKER_DOOR)
        sim.world.setBlock(dx, dy + 1, dz, BlockId.BUNKER_DOOR)
        sim.redstoneAndUtilitySystem.syncDoorState(dx, dy, dz, BlockOrientation.withFacing(0, 0))
        sim.playerX = dx + 1.5f; sim.playerY = dy.toFloat(); sim.playerZ = dz + 0.5f
        sim.selectedHotbarIndex = 0
        sim.slots[0] = InventorySlot(ItemId.C4_BREACHING_CHARGE, 1)
        assertTrue("C4 should arm on Bunker Door", sim.plantC4Charge(dx, dy, dz))
        assertEquals(1, sim.armedC4Charges.size)
        sim.roomClearingHandler.tick(CddaRoomClearingRules.C4_FUSE_SECONDS + 0.5f)
        assertEquals("C4 must clear lower Bunker Door half", BlockId.AIR, sim.world.getBlock(dx, dy, dz))
        assertEquals("C4 must clear upper Bunker Door half", BlockId.AIR, sim.world.getBlock(dx, dy + 1, dz))

        // 5. Survival Longbow & Compound Crossbow fire quietly (< 20 dB) with proper projectiles
        sim.zombieAndStealthSystem.noiseEvents.clear()
        sim.bowCooldown = 0f
        sim.slots[0] = InventorySlot(ItemId.SURVIVAL_LONGBOW, 1, durability = 100)
        sim.slots[1] = InventorySlot(ItemId.WOOD_ARROW, 5)
        assertTrue(sim.scavengerItemsHandler.tryFireCddaBowOrCrossbow(ItemId.SURVIVAL_LONGBOW, cx.toFloat(), cy + 1f, cz.toFloat(), 0f, 0f, -1f))
        assertTrue(sim.projectiles.any { it.kind == ProjectileKind.WOOD_ARROW })
        assertTrue("Longbow shot must stay quiet (< 20 dB)", sim.zombieAndStealthSystem.noiseEvents.all { it.decibels < 20f })

        sim.zombieAndStealthSystem.noiseEvents.clear()
        sim.bowCooldown = 0f
        sim.slots[0] = InventorySlot(ItemId.COMPOUND_CROSSBOW, 1, durability = 100)
        sim.slots[1] = InventorySlot(ItemId.STEEL_BOLT, 5)
        assertTrue(sim.scavengerItemsHandler.tryFireCddaBowOrCrossbow(ItemId.COMPOUND_CROSSBOW, cx.toFloat(), cy + 1f, cz.toFloat(), 0f, 0f, -1f))
        assertTrue(sim.projectiles.any { it.kind == ProjectileKind.STEEL_BOLT })
        assertTrue("Crossbow shot must stay quiet (< 20 dB)", sim.zombieAndStealthSystem.noiseEvents.all { it.decibels < 20f })
    }

    @Test
    fun shoveActiveBlockParryAndScreamerSmokerOnlyBehaveCorrectly() {
        // Confirm strictly NO Necromancer variant exists
        assertTrue(
            "Only Screamer and Smoker should be added; Necromancer must NOT exist",
            ZombieVariant.entries.none { it.name.contains("NECRO", ignoreCase = true) },
        )
        assertNotNull(ZombieVariant.entries.find { it == ZombieVariant.SCREAMER })
        assertNotNull(ZombieVariant.entries.find { it == ZombieVariant.SMOKER })

        val sim = newCddaSim()
        val (cx, cy, cz) = buildOpenPlatform(sim)
        sim.playerX = cx + 0.5f; sim.playerY = cy.toFloat(); sim.playerZ = cz + 0.5f; sim.yaw = 0f // facing -Z
        sim.stamina = 100f
        sim.cddaSurvival.grabbedTimer = 3.0f
        sim.zombieAndStealthSystem.zombies.clear()

        val z1 = ZombieEntityState(
            id = 501,
            variant = ZombieVariant.SHAMBLER,
            x = cx + 0.5f,
            y = cy.toFloat(),
            z = cz - 0.9f,
            yaw = 180f,
            hp = ZombieVariant.SHAMBLER.maxHp,
            aiState = ZombieAiState.CHASING,
        )
        sim.zombieAndStealthSystem.zombies.add(z1)

        // Shove breaks grab, knocks zombie back, and staggers it
        val zBefore = z1.z
        assertTrue(sim.performShove())
        assertEquals("Shove must break active zombie grab", 0f, sim.cddaSurvival.grabbedTimer, 0.001f)
        assertTrue("Shove must push zombie away along -Z", z1.z < zBefore)
        assertTrue("Shove must stagger zombie", z1.staggerTimer >= 0.8f)

        // Timed Parry (guard raised within 0.28s window) negates 100% damage and staggers attacker
        z1.staggerTimer = 0f
        sim.setActiveBlock(true)
        val (parryDmg, wasParried) = sim.roomClearingHandler.resolveIncomingMeleeDefense(z1, 18f)
        assertTrue("Immediate guard raise must trigger timed parry", wasParried)
        assertEquals(0f, parryDmg, 0.001f)
        assertTrue("Parry must stagger attacker", z1.staggerTimer >= CddaRoomClearingRules.PARRY_STAGGER_SEC * 0.9f)

        // Held Active Block (after parry window expires) mitigates damage cleanly
        sim.roomClearingHandler.tick(0.5f)
        val (blockDmg, blockParried) = sim.roomClearingHandler.resolveIncomingMeleeDefense(z1, 20f)
        assertFalse("Sustained guard after 0.5s should block, not parry", blockParried)
        assertTrue("Active block must substantially reduce incoming damage", blockDmg < 12f)
        sim.setActiveBlock(false)

        // Screamer shriek triggers 85 dB alert; Earplugs protect player from tinnitus
        val screamer = ZombieEntityState(
            id = 502,
            variant = ZombieVariant.SCREAMER,
            x = cx + 0.5f,
            y = cy.toFloat(),
            z = cz - 3.0f,
            yaw = 180f,
            hp = ZombieVariant.SCREAMER.maxHp,
            aiState = ZombieAiState.CHASING,
            specialCooldown = 0f,
        )
        sim.zombieAndStealthSystem.zombies.clear()
        sim.zombieAndStealthSystem.zombies.add(screamer)
        sim.zombieAndStealthSystem.noiseEvents.clear()
        sim.cddaSurvival.earplugsActive = true
        sim.cddaSurvival.tinnitusSeconds = 0f
        sim.zombieAndStealthSystem.update(0.05f)
        assertTrue("Screamer must emit loud >=80 dB shriek", sim.zombieAndStealthSystem.noiseEvents.any { it.decibels >= 80f })
        assertEquals("Earplugs must prevent Screamer tinnitus", 0f, sim.cddaSurvival.tinnitusSeconds, 0.001f)

        // Smoker emits smoke cloud on death
        val smoker = ZombieEntityState(
            id = 503,
            variant = ZombieVariant.SMOKER,
            x = cx + 2.5f,
            y = cy.toFloat(),
            z = cz + 2.5f,
            yaw = 0f,
            hp = 5f,
        )
        sim.zombieAndStealthSystem.zombies.add(smoker)
        sim.cddaFireAndSmoke.activeSmokeClouds.clear()
        assertTrue(sim.zombieAndStealthSystem.damageZombie(smoker, 50f))
        assertTrue(
            "Smoker death must burst a persistent smoke cloud",
            sim.cddaFireAndSmoke.activeSmokeClouds.isNotEmpty(),
        )
    }

    @Test
    fun droppedPacksAndQuickDrawRigRoundTripThroughSaveMetaBlob() {
        val sim = newCddaSim()
        sim.slots[ArmorSlot.BACK.slotIndex] = InventorySlot(ItemId.HIKING_PACK, 1, durability = 80)
        sim.slots[12] = InventorySlot(ItemId.BANDAGE, 4)
        assertTrue(sim.dropWornBackpack())

        val rig = QuickDrawRigState(
            wearingHolster = true,
            holsteredSlot = InventorySlot(ItemId.PISTOL, 1, durability = 10),
            wearingSheath = true,
            sheathedSlot = InventorySlot(ItemId.COMBAT_KNIFE, 1, durability = 35),
        )
        val merged = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "",
            unlocked = emptySet(),
            droppedPacksBlob = CddaRoomClearingRules.serializeDroppedPacks(sim.droppedPacks),
            quickDrawRigBlob = CddaRoomClearingRules.serializeQuickDrawRig(rig),
        )

        val decodedPacks = CddaRoomClearingRules.deserializeDroppedPacks(CddaLockSystem.extractMetaSection(merged, "PACK"))
        assertEquals(1, decodedPacks.size)
        assertEquals(ItemId.HIKING_PACK, decodedPacks[0].packSlot.itemId)
        assertTrue(decodedPacks[0].storedItems.any { it.itemId == ItemId.BANDAGE && it.count == 4 })

        val decodedRig = CddaRoomClearingRules.deserializeQuickDrawRig(CddaLockSystem.extractMetaSection(merged, "HLST"))
        assertTrue(decodedRig.wearingHolster)
        assertEquals(ItemId.PISTOL, decodedRig.holsteredSlot.itemId)
        assertEquals(10, decodedRig.holsteredSlot.durability)
        assertTrue(decodedRig.wearingSheath)
        assertEquals(ItemId.COMBAT_KNIFE, decodedRig.sheathedSlot.itemId)
    }
}
