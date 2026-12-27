package com.example

import com.example.game.core.ArmorMaterial
import com.example.game.core.ArmorSlot
import com.example.game.core.CDDA_TIER5_SAVE_VERSION
import com.example.game.core.CddaCharacterBuild
import com.example.game.core.CddaCharacterRuntimeCodec
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaLockSystem
import com.example.game.core.CddaProfessionId
import com.example.game.core.CddaTraitId
import com.example.game.core.CharacterCreationMode
import com.example.game.core.DamageKind
import com.example.game.core.GarmentCondition
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.LimbZone
import com.example.game.core.TailoringActionCheck
import com.example.game.core.WorldMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class CddaTier3ASystemsTest {

    @Test
    fun pointBuyValidationNegativeRefundCapAndModeRules() {
        val base = CddaCharacterBuild.defaultSurvivor("char_1")
        assertEquals(CharacterCreationMode.POINT_BUY, base.creationMode)
        assertEquals(12, base.pointsRemaining())
        assertTrue(base.isValidToLaunch())

        // Raising stats past 12 costs 2 pts per point
        val highStr = base.copy(strength = 14) // (12-8)*1 + (14-12)*2 = 8
        assertEquals(8, highStr.totalStatPointsSpent())
        assertEquals(4, highStr.pointsRemaining())

        // Overspending blocks launch in Point-Buy, allows in Freeform and Preset
        val overspent = base.copy(
            strength = 16,
            dexterity = 16,
            profession = CddaProfessionId.POLICE,
        )
        assertTrue(overspent.pointsRemaining() < 0)
        assertFalse(overspent.isValidToLaunch())
        assertTrue(overspent.copy(creationMode = CharacterCreationMode.FREEFORM).isValidToLaunch())
        assertTrue(overspent.copy(creationMode = CharacterCreationMode.PRESET).isValidToLaunch())

        // Negative trait refund is capped at MAX_NEGATIVE_TRAIT_REFUND (8)
        val manyNegatives = base.copy(
            traits = setOf(
                CddaTraitId.ASTHMATIC, // +3
                CddaTraitId.NEAR_SIGHTED, // +2
                CddaTraitId.SLOW_HEALER, // +2
                CddaTraitId.GLASS_JAW, // +2
                CddaTraitId.CLUMSY, // +2
                CddaTraitId.FAST_METABOLISM, // +2
            ),
        )
        assertEquals(CddaCharacterBuild.MAX_NEGATIVE_TRAIT_REFUND, manyNegatives.negativeTraitRefund())

        // Blank name blocks launch in every mode
        assertFalse(base.copy(characterName = "   ", creationMode = CharacterCreationMode.FREEFORM).isValidToLaunch())
    }

    @Test
    fun traitMutualExclusionsAndEffectiveStatMultipliers() {
        val build = CddaCharacterBuild.defaultSurvivor("char_excl")
            .toggleTrait(CddaTraitId.TOUGH)
            .toggleTrait(CddaTraitId.NIGHT_VISION)
            .toggleTrait(CddaTraitId.LIGHT_STEP)
            .toggleTrait(CddaTraitId.INDEFATIGABLE)

        assertTrue(CddaTraitId.TOUGH in build.traits)
        assertTrue(CddaTraitId.NIGHT_VISION in build.traits)
        assertTrue(CddaTraitId.LIGHT_STEP in build.traits)
        assertTrue(CddaTraitId.INDEFATIGABLE in build.traits)

        // Toggling conflicting traits automatically removes the old ones
        val toggled = build
            .toggleTrait(CddaTraitId.GLASS_JAW)
            .toggleTrait(CddaTraitId.NEAR_SIGHTED)
            .toggleTrait(CddaTraitId.CLUMSY)
            .toggleTrait(CddaTraitId.ASTHMATIC)

        assertFalse(CddaTraitId.TOUGH in toggled.traits)
        assertTrue(CddaTraitId.GLASS_JAW in toggled.traits)
        assertFalse(CddaTraitId.NIGHT_VISION in toggled.traits)
        assertTrue(CddaTraitId.NEAR_SIGHTED in toggled.traits)
        assertFalse(CddaTraitId.LIGHT_STEP in toggled.traits)
        assertTrue(CddaTraitId.CLUMSY in toggled.traits)
        assertFalse(CddaTraitId.INDEFATIGABLE in toggled.traits)
        assertTrue(CddaTraitId.ASTHMATIC in toggled.traits)

        val boosted = build.copy(strength = 12, dexterity = 11, intelligence = 12, perception = 11)
        val healthyStats = boosted.computeEffectiveStats(pain = 0f, fatigue = 0f, morale = 0f)
        val hurtStats = boosted.computeEffectiveStats(pain = 75f, fatigue = 90f, morale = -40f)

        assertTrue(healthyStats.limbHpMultiplier > 1.2f)
        assertTrue(healthyStats.meleeDamageMultiplier > 1.1f)
        assertTrue(healthyStats.noiseMultiplier < 0.7f)
        assertTrue(healthyStats.maxStamina > 125f)
        assertTrue(healthyStats.readingLightOffset < 0f)

        // Pain & fatigue degrade effective stats
        assertTrue(hurtStats.strength < healthyStats.strength)
        assertTrue(hurtStats.dexterity < healthyStats.dexterity)
        assertTrue(hurtStats.intelligence < healthyStats.intelligence)
        assertTrue(hurtStats.perception < healthyStats.perception)
    }

    @Test
    fun characterBuildSerializeDeserializeRoundTrip() {
        val original = CddaCharacterBuild(
            characterId = "char_abc123",
            characterName = "Elena | Kowalski; Jr",
            creationMode = CharacterCreationMode.PRESET,
            strength = 11,
            dexterity = 10,
            intelligence = 13,
            perception = 9,
            profession = CddaProfessionId.RESEARCHER,
            traits = setOf(CddaTraitId.QUICK_LEARNER, CddaTraitId.NIGHT_VISION, CddaTraitId.WEAK_STOMACH),
            saveVersion = CDDA_TIER5_SAVE_VERSION,
        )
        val encoded = original.serialize()
        val decoded = CddaCharacterBuild.deserialize(encoded)
        assertNotNull(decoded)
        assertEquals(original, decoded)
        assertNull(CddaCharacterBuild.deserialize("legacy_v1|bad"))
        assertNull(CddaCharacterBuild.deserialize(""))
    }

    @Test
    fun runtimeCodecRoundTripAndStarterSlotPopulation() {
        val build = CddaCharacterBuild.fromPreset(
            profession = CddaProfessionId.POLICE,
            characterName = "Marcus Vance",
            characterId = "char_police_1",
        )
        val runtime = CddaCharacterRuntimeCodec.buildStarterRuntimeForCharacter(
            build = build,
            spawnX = 12.5f,
            spawnY = 4.25f,
            spawnZ = -7.75f,
        )
        assertTrue(runtime.isAlive)
        assertTrue(runtime.slots.any { (idx, s) -> idx == ArmorSlot.HELMET.slotIndex && s.itemId == ItemId.STEEL_HELMET })
        assertTrue(runtime.slots.any { (idx, s) -> idx == ArmorSlot.BASE_TORSO.slotIndex && s.itemId == ItemId.THERMAL_UNDERSHIRT })
        assertTrue(runtime.slots.any { (idx, s) -> idx == ArmorSlot.CHEST.slotIndex && s.itemId == ItemId.KEVLAR_VEST })
        assertTrue(runtime.slots.any { (idx, s) -> idx == ArmorSlot.HANDS.slotIndex && s.itemId == ItemId.TACTICAL_GLOVES })
        assertTrue(runtime.slots.any { (_, s) -> s.itemId == ItemId.PISTOL })

        val encoded = CddaCharacterRuntimeCodec.encode(runtime)
        val decoded = CddaCharacterRuntimeCodec.decode(encoded)
        assertNotNull(decoded)
        assertEquals(runtime.playerX, decoded!!.playerX, 0.01f)
        assertEquals(runtime.playerY, decoded.playerY, 0.01f)
        assertEquals(runtime.playerZ, decoded.playerZ, 0.01f)
        assertEquals(runtime.isAlive, decoded.isAlive)
        assertEquals(runtime.slots.size, decoded.slots.size)
        assertEquals(runtime.skillsBlob, decoded.skillsBlob)
        assertEquals(runtime.survivalBlob, decoded.survivalBlob)
    }

    @Test
    fun legacyCddaSaveDetectionAllowsV2AndTraditional() {
        val v5Blob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "MELEE:1:0",
            unlocked = emptySet(),
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            activeCharacterId = "char_v2",
            characterBuildBlob = CddaCharacterBuild.defaultSurvivor("char_v2").serialize(),
            characterAlive = true,
        )
        assertFalse(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, v5Blob))

        // Pre-v5 CDDA saves (no CVER, CVER=1..4) are invalidated
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0"))
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0;CVER=1"))
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0;CVER=2"))
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0;CVER=3"))
        assertTrue(CddaLockSystem.isLegacyCddaSave(WorldMode.TIME_FREEZE_DEBUG, "MELEE:1:0;CVER=4"))

        // Traditional and One-Block (Classic) saves are never flagged legacy
        assertFalse(CddaLockSystem.isLegacyCddaSave(WorldMode.TRADITIONAL, ""))
        assertFalse(CddaLockSystem.isLegacyCddaSave(WorldMode.CLASSIC, ""))
    }

    @Test
    fun layeredClothingCoverageRollDegradesOutermostFirstAndReducesVolume() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        // Equip outer leather jacket + inner thermal shirt + strapped backpack on TORSO
        slots[ArmorSlot.BACK.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.SCAVENGER_BACKPACK)
        slots[ArmorSlot.OUTER_TORSO.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.LEATHER_JACKET)
        slots[ArmorSlot.BASE_TORSO.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.THERMAL_UNDERSHIRT)

        val initialBackVol = CddaClothingAndArmor.effectiveStorageVolumeMl(slots[ArmorSlot.BACK.slotIndex])
        assertTrue(initialBackVol > 0)

        // Deterministic RNG that always rolls low (< coveragePercent) so every layer is hit
        val alwaysHitRng = object : Random() {
            override fun nextBits(bitCount: Int): Int = 0
        }

        val hit1 = CddaClothingAndArmor.resolveIncomingHit(
            slots = slots,
            hitZone = LimbZone.TORSO,
            rawDamage = 12f,
            damageKind = DamageKind.CUT,
            rng = alwaysHitRng,
        )
        assertTrue(hit1.absorbedDamage > 0f)
        assertTrue(hit1.finalFleshDamage < 12f)
        assertEquals(ItemId.SCAVENGER_BACKPACK, slots[ArmorSlot.BACK.slotIndex].itemId)
        assertEquals(
            ItemRegistryName(ItemId.SCAVENGER_BACKPACK),
            hit1.hitGarmentNames.first(),
        )
        assertTrue(CddaClothingAndArmor.currentDurabilityFor(slots[ArmorSlot.BACK.slotIndex]) < 100)

        // Repeated heavy hits push garments through SCUFFED -> TORN -> SHREDDED and drop capacity
        var sawTornOrShredded = false
        var sawStorageDrop = false
        repeat(10) {
            val r = CddaClothingAndArmor.resolveIncomingHit(
                slots = slots,
                hitZone = LimbZone.TORSO,
                rawDamage = 18f,
                damageKind = DamageKind.ACID,
                rng = alwaysHitRng,
            )
            if (r.newlyTornNames.isNotEmpty() || r.newlyShreddedNames.isNotEmpty()) sawTornOrShredded = true
            if (r.storageCapacityDropped) sawStorageDrop = true
        }
        assertTrue(sawTornOrShredded)
        assertTrue(sawStorageDrop)
        assertEquals(GarmentCondition.SHREDDED, CddaClothingAndArmor.conditionOf(slots[ArmorSlot.BACK.slotIndex]))
        assertTrue(CddaClothingAndArmor.effectiveStorageVolumeMl(slots[ArmorSlot.BACK.slotIndex]) < initialBackVol)

        val summary = CddaClothingAndArmor.computeZoneArmorSummary(slots)
        assertEquals(LimbZone.entries.size, summary.size)
        val torso = summary.first { it.zone == LimbZone.TORSO }
        assertEquals(3, torso.layerCount)
        assertEquals(GarmentCondition.SHREDDED, torso.worstCondition)
    }

    @Test
    fun tailoringRepairAndReinforceWithKevlarBookGating() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        // Shredded cloth pants need sewing kit + cloth rag
        val pantsSpec = CddaClothingAndArmor.specFor(ItemId.CARGO_PANTS)!!
        assertEquals(ArmorMaterial.CLOTH, pantsSpec.material)
        slots[ArmorSlot.LEGS.slotIndex] = InventorySlot(
            itemId = ItemId.CARGO_PANTS,
            count = 1,
            durability = 0,
            enchant = CddaClothingAndArmor.SHREDDED_BIT,
        )
        slots[0] = InventorySlot(ItemId.SEWING_KIT, 1)
        slots[1] = InventorySlot(ItemId.CLOTH_RAG, 1)
        slots[2] = InventorySlot(ItemId.FABRIC_PATCH, 2)

        assertEquals(GarmentCondition.SHREDDED, CddaClothingAndArmor.conditionOf(slots[ArmorSlot.LEGS.slotIndex]))
        assertTrue(CddaClothingAndArmor.checkRepair(slots, ArmorSlot.LEGS.slotIndex, tailoringLevel = 0) is TailoringActionCheck.Ready)
        assertTrue(CddaClothingAndArmor.applyRepair(slots, ArmorSlot.LEGS.slotIndex, tailoringLevel = 0))
        assertFalse(CddaClothingAndArmor.isShredded(slots[ArmorSlot.LEGS.slotIndex]))

        // Repair to full intact before reinforcing
        slots[ArmorSlot.LEGS.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.CARGO_PANTS)
        val intactCut = CddaClothingAndArmor.effectiveDefense(slots[ArmorSlot.LEGS.slotIndex], DamageKind.CUT)
        assertTrue(CddaClothingAndArmor.checkReinforce(slots, ArmorSlot.LEGS.slotIndex, tailoringLevel = 1) is TailoringActionCheck.Ready)
        assertTrue(CddaClothingAndArmor.applyReinforce(slots, ArmorSlot.LEGS.slotIndex, tailoringLevel = 1))
        assertEquals(GarmentCondition.REINFORCED, CddaClothingAndArmor.conditionOf(slots[ArmorSlot.LEGS.slotIndex]))
        assertTrue(CddaClothingAndArmor.effectiveDefense(slots[ArmorSlot.LEGS.slotIndex], DamageKind.CUT) > intactCut * 1.2f)

        // Kevlar vest reinforcement requires Tailoring Lv.3 AND BOOK_TAILORING_MAGAZINE nearby
        slots[ArmorSlot.CHEST.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.KEVLAR_VEST)
        slots[3] = InventorySlot(ItemId.KEVLAR_PLATE, 1)
        val noBook = CddaClothingAndArmor.checkReinforce(
            slots = slots,
            targetSlotIndex = ArmorSlot.CHEST.slotIndex,
            tailoringLevel = 3,
            availableBookIds = emptySet(),
        )
        assertTrue(noBook is TailoringActionCheck.Blocked)
        val withBook = CddaClothingAndArmor.checkReinforce(
            slots = slots,
            targetSlotIndex = ArmorSlot.CHEST.slotIndex,
            tailoringLevel = 3,
            availableBookIds = setOf(ItemId.BOOK_TAILORING_MAGAZINE),
        )
        assertTrue(withBook is TailoringActionCheck.Ready)
        assertTrue(
            CddaClothingAndArmor.applyReinforce(
                slots = slots,
                targetSlotIndex = ArmorSlot.CHEST.slotIndex,
                tailoringLevel = 3,
                availableBookIds = setOf(ItemId.BOOK_TAILORING_MAGAZINE),
            ),
        )
        assertTrue(CddaClothingAndArmor.isReinforced(slots[ArmorSlot.CHEST.slotIndex]))
    }

    @Test
    fun combinedArmorDefenseReflectsConditionAndFallback() {
        val slots = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        // Intact Leather Jacket: cut 4.2, bash 2.8 => avg 3.5
        slots[ArmorSlot.OUTER_TORSO.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.LEATHER_JACKET)
        val intactDef = CddaClothingAndArmor.computeCombinedArmorDefense(slots)
        assertEquals(3.5f, intactDef, 0.01f)

        // Reinforced (++) => 1.25x
        slots[ArmorSlot.OUTER_TORSO.slotIndex] = CddaClothingAndArmor.initializedSlot(ItemId.LEATHER_JACKET, reinforced = true)
        val reinforcedDef = CddaClothingAndArmor.computeCombinedArmorDefense(slots)
        assertEquals(4.375f, reinforcedDef, 0.01f)

        // Torn (durability ~30%) => 0.55x
        val maxDur = CddaClothingAndArmor.specFor(ItemId.LEATHER_JACKET)!!.maxDurability
        slots[ArmorSlot.OUTER_TORSO.slotIndex] = InventorySlot(
            itemId = ItemId.LEATHER_JACKET,
            count = 1,
            durability = (maxDur * 0.30f).toInt().coerceAtLeast(1),
        )
        val tornDef = CddaClothingAndArmor.computeCombinedArmorDefense(slots)
        assertEquals(1.925f, tornDef, 0.01f)

        // Shredded => 0.12x
        slots[ArmorSlot.OUTER_TORSO.slotIndex] = InventorySlot(
            itemId = ItemId.LEATHER_JACKET,
            count = 1,
            durability = 0,
            enchant = CddaClothingAndArmor.SHREDDED_BIT,
        )
        val shreddedDef = CddaClothingAndArmor.computeCombinedArmorDefense(slots)
        assertEquals(0.42f, shreddedDef, 0.01f)

        // Non-garment armor fallback sums ItemRegistry.armorDefense directly
        slots[ArmorSlot.HELMET.slotIndex] = InventorySlot(ItemId.IRON_HELMET, count = 1)
        val expectedFallback = com.example.game.core.ItemRegistry.get(ItemId.IRON_HELMET)!!.armorDefense
        assertEquals(shreddedDef + expectedFallback, CddaClothingAndArmor.computeCombinedArmorDefense(slots), 0.01f)
    }

    @Test
    fun flashlightFlagRoundTripsThroughMergeSaveBlob() {
        val onBlob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "MELEE:1:0",
            unlocked = emptySet(),
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            characterFlashlightOn = true,
        )
        assertEquals("1", CddaLockSystem.extractMetaSection(onBlob, "CFL"))

        val offBlob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = "MELEE:1:0",
            unlocked = emptySet(),
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            characterFlashlightOn = false,
        )
        assertEquals("0", CddaLockSystem.extractMetaSection(offBlob, "CFL"))
    }

    @Test
    fun applyLoadedWorldUpdatesEffectiveStatsAndFlashlightBeforeMaxHp() {
        val audio = com.example.game.audio.ProceduralAudioEngine().also { it.enabled = false }
        val input = com.example.game.core.InputState().apply {
            simPaused = false
            inTitleDiorama = false
            inPauseMenu = false
        }
        val capturedSaves = mutableListOf<com.example.game.core.SaveSnapshot>()
        val sim = com.example.game.sim.GameSimulation(
            input = input,
            commands = com.example.game.core.CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = { capturedSaves.add(it) },
            onRequestClearSave = {},
        )
        // Start with a TOUGH character
        val tough = CddaCharacterBuild.defaultSurvivor("char_tough").toggleTrait(CddaTraitId.TOUGH)
        sim.worldPersistenceSystem.initNewWorld(
            mode = WorldMode.TIME_FREEZE_DEBUG,
            worldSeed = 42L,
            saveNow = false,
            characterBuild = tough,
        )
        sim.flashlightOn = true
        sim.refreshCddaMovementStats()
        assertTrue(sim.effectiveStats.limbHpMultiplier > 1.15f)
        val toughTorsoMax = sim.cddaSurvival.limb(LimbZone.TORSO).maxHp

        // Capture a save snapshot for a GLASS_JAW character with flashlight off
        val glassJaw = CddaCharacterBuild.defaultSurvivor("char_glass").toggleTrait(CddaTraitId.GLASS_JAW)
        sim.worldPersistenceSystem.emitSaveSnapshot()
        val baseSnap = capturedSaves.last()
        val glassBlob = CddaLockSystem.mergeSaveBlob(
            skillsBlob = sim.skills.encode(),
            unlocked = emptySet(),
            survivalBlob = sim.cddaSurvival.serialize(),
            clockSeconds = sim.worldElapsedSeconds,
            cddaSaveVersion = CDDA_TIER5_SAVE_VERSION,
            activeCharacterId = glassJaw.characterId,
            characterBuildBlob = glassJaw.serialize(),
            characterAlive = true,
            characterFlashlightOn = false,
        )
        val glassPayload = com.example.game.core.WorldLoadPayload(
            meta = baseSnap.meta.copy(skillsBlob = glassBlob),
            chunks = baseSnap.chunks.mapIndexed { idx, bytes -> idx to bytes },
            slots = baseSnap.slots.mapIndexedNotNull { idx, s -> if (s.isEmpty) null else idx to s },
            bossProgress = baseSnap.bossProgress,
            isNewWorld = false,
        )

        // Load Glass Jaw while Tough is still active on sim
        sim.worldPersistenceSystem.applyLoadedWorld(glassPayload)
        assertFalse(sim.flashlightOn)
        assertTrue(sim.effectiveStats.vitalHpMultiplier < 1.0f)
        assertTrue(sim.cddaSurvival.limb(LimbZone.TORSO).maxHp < toughTorsoMax)
    }

    @Test
    fun idleSurvivalTickRefreshesEffectiveStatsOnPainDrift() {
        val audio = com.example.game.audio.ProceduralAudioEngine().also { it.enabled = false }
        val input = com.example.game.core.InputState().apply {
            simPaused = false
            inTitleDiorama = false
            inPauseMenu = false
        }
        val sim = com.example.game.sim.GameSimulation(
            input = input,
            commands = com.example.game.core.CommandBus(),
            audio = audio,
            onHudUpdate = {},
            onRequestSave = {},
            onRequestClearSave = {},
        )
        sim.worldPersistenceSystem.initNewWorld(WorldMode.TIME_FREEZE_DEBUG, worldSeed = 77L, saveNow = false)
        sim.input.inTitleDiorama = false
        sim.input.simPaused = false
        sim.input.inPauseMenu = false
        sim.zombieAndStealthSystem.zombies.clear()
        sim.refreshCddaMovementStats()
        val healthyStr = sim.effectiveStats.strength

        // Spike pain while standing completely still and advance >0.5s
        sim.cddaSurvival.pain = 70f
        repeat(12) { sim.step(0.05f) }
        assertTrue(sim.effectiveStats.strength < healthyStr)
    }

    private fun ItemRegistryName(itemId: Int): String =
        com.example.game.core.ItemRegistry.nameOf(itemId)
}
