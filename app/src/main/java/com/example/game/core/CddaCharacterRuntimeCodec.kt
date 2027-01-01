package com.example.game.core

import kotlin.math.roundToInt

/**
 * Per-character persistent state stored in the Room `cdda_characters` table so multiple
 * independent survivors can share the same persistent CDDA world (terrain, chests, furniture,
 * zombies, corpses, clock, weather, and overmap) while keeping their own location, health/medical,
 * skills, and worn/carried inventory.
 */
data class CddaCharacterRuntimeState(
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val yaw: Float = 0f,
    val pitch: Float = -8f,
    val selectedHotbarIndex: Int = 0,
    val flashlightOn: Boolean = false,
    val isAlive: Boolean = true,
    val skillsBlob: String = "",
    val survivalBlob: String = "",
    val slots: List<Pair<Int, InventorySlot>> = emptyList(),
    val bionicsBlob: String = "",
    val mutationsBlob: String = "",
    val martialArtsBlob: String = "",
    val hazardBlob: String = "",
    val stimulantBlob: String = "",
    val weakpointsBlob: String = "",
    val containersBlob: String = "",
    val autoPickupBlob: String = "",
    val illnessBlob: String = "",
    val mentalBlob: String = "",
    val traitGearBlob: String = "",
)

object CddaCharacterRuntimeCodec {
    private const val PREFIX = "crun_v1"

    fun encode(state: CddaCharacterRuntimeState): String {
        val slotsBlob = state.slots
            .filter { (idx, slot) -> idx in 0 until InventoryOps.TOTAL_SLOTS && !slot.isEmpty }
            .joinToString(",") { (idx, s) ->
                val spTenths = (s.spoilSeconds.coerceAtLeast(0f) * 10f).roundToInt()
                "$idx:${s.itemId}:${s.count}:${s.durability}:${s.enchant}:$spTenths"
            }
        return listOf(
            PREFIX,
            formatFloat(state.playerX),
            formatFloat(state.playerY),
            formatFloat(state.playerZ),
            formatFloat(state.yaw),
            formatFloat(state.pitch),
            state.selectedHotbarIndex.coerceIn(0, 8).toString(),
            if (state.flashlightOn) "1" else "0",
            if (state.isAlive) "1" else "0",
            escapeField(state.skillsBlob),
            escapeField(state.survivalBlob),
            slotsBlob,
            escapeField(state.bionicsBlob),
            escapeField(state.mutationsBlob),
            escapeField(state.martialArtsBlob),
            escapeField(state.hazardBlob),
            escapeField(state.stimulantBlob),
            escapeField(state.weakpointsBlob),
            escapeField(state.containersBlob),
            escapeField(state.autoPickupBlob),
            escapeField(state.illnessBlob),
            escapeField(state.mentalBlob),
            escapeField(state.traitGearBlob),
        ).joinToString("\n")
    }

    fun decode(raw: String?): CddaCharacterRuntimeState? {
        if (raw.isNullOrBlank()) return null
        val lines = raw.split('\n')
        if (lines.size < 12 || lines[0] != PREFIX) return null
        val px = lines[1].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        val py = lines[2].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        val pz = lines[3].toFloatOrNull()?.takeIf { it.isFinite() } ?: return null
        val yaw = lines[4].toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
        val pitch = lines[5].toFloatOrNull()?.takeIf { it.isFinite() } ?: -8f
        val hotbar = lines[6].toIntOrNull()?.coerceIn(0, 8) ?: 0
        val flash = lines[7] == "1"
        val alive = lines[8] != "0"
        val skills = unescapeField(lines[9])
        val survival = unescapeField(lines[10])
        val slotsRaw = lines[11]
        val parsedSlots = ArrayList<Pair<Int, InventorySlot>>()
        if (slotsRaw.isNotBlank()) {
            for (token in slotsRaw.split(',')) {
                val p = token.split(':')
                if (p.size < 6) continue
                val idx = p[0].toIntOrNull() ?: continue
                val itemId = p[1].toIntOrNull() ?: continue
                val count = p[2].toIntOrNull() ?: continue
                val dur = p[3].toIntOrNull() ?: 0
                val ench = p[4].toIntOrNull() ?: 0
                val spTenths = p[5].toIntOrNull() ?: 0
                if (idx in 0 until InventoryOps.TOTAL_SLOTS && itemId > 0 && count > 0) {
                    parsedSlots.add(idx to InventorySlot(itemId, count, dur, ench, spTenths / 10f))
                }
            }
        }
        return CddaCharacterRuntimeState(
            playerX = px,
            playerY = py,
            playerZ = pz,
            yaw = yaw,
            pitch = pitch,
            selectedHotbarIndex = hotbar,
            flashlightOn = flash,
            isAlive = alive,
            skillsBlob = skills,
            survivalBlob = survival,
            slots = parsedSlots,
            bionicsBlob = lines.getOrNull(12)?.let { unescapeField(it) } ?: "",
            mutationsBlob = lines.getOrNull(13)?.let { unescapeField(it) } ?: "",
            martialArtsBlob = lines.getOrNull(14)?.let { unescapeField(it) } ?: "",
            hazardBlob = lines.getOrNull(15)?.let { unescapeField(it) } ?: "",
            stimulantBlob = lines.getOrNull(16)?.let { unescapeField(it) } ?: "",
            weakpointsBlob = lines.getOrNull(17)?.let { unescapeField(it) } ?: "",
            containersBlob = lines.getOrNull(18)?.let { unescapeField(it) } ?: "",
            autoPickupBlob = lines.getOrNull(19)?.let { unescapeField(it) } ?: "",
            illnessBlob = lines.getOrNull(20)?.let { unescapeField(it) } ?: "",
            mentalBlob = lines.getOrNull(21)?.let { unescapeField(it) } ?: "",
            traitGearBlob = lines.getOrNull(22)?.let { unescapeField(it) } ?: "",
        )
    }

    /** Populates a survivor's 44-slot inventory array with their profession's layered clothing and starter supplies. */
    fun populateStarterSlotsForCharacter(
        build: CddaCharacterBuild,
        targetSlots: Array<InventorySlot>,
    ): Int {
        for (i in targetSlots.indices) targetSlots[i] = InventorySlot()
        // Equip layered profession clothing into their exact CDDA ArmorSlots with fresh durability
        for (garmentId in build.profession.startingClothing) {
            val armorSlot = ItemRegistry.get(garmentId)?.armorSlot ?: continue
            val idx = armorSlot.slotIndex
            if (idx in targetSlots.indices) {
                targetSlots[idx] = CddaClothingAndArmor.initializedSlot(garmentId)
            }
        }
        // Populate profession starter gear + selected World Unlock kits into hotbar (0..8) then pack (9..35)
        val combinedGear = build.profession.startingGear +
            build.selectedWorldUnlocks.flatMap { CddaWorldUnlockLedger.grantedItemsForKey(it) }
        var nextIdx = 0
        for ((itemId, count) in combinedGear) {
            if (itemId <= 0 || count <= 0) continue
            val def = ItemRegistry.get(itemId)
            val maxStack = def?.maxStack ?: 64
            var remaining = count
            while (remaining > 0 && nextIdx < 36) {
                val stackCount = minOf(remaining, maxStack)
                val dur = when {
                    itemId == ItemId.FLASHLIGHT -> 100
                    CddaClothingAndArmor.specFor(itemId) != null -> CddaClothingAndArmor.specFor(itemId)!!.maxDurability
                    else -> def?.toolTier?.durability ?: 0
                }
                val enchant = when {
                    CddaFirearmSystem.isSpareMagazine(itemId) -> CddaFirearmSystem.magSpecForMagazine(itemId)?.maxRounds ?: 0
                    else -> ToolEnchant.NONE
                }
                targetSlots[nextIdx] = InventorySlot(
                    itemId = itemId,
                    count = stackCount,
                    durability = dur,
                    enchant = enchant,
                )
                remaining -= stackCount
                nextIdx++
            }
        }
        // Select first melee/ranged weapon or tool slot if present
        for (i in 0 until 9) {
            val s = targetSlots[i]
            if (!s.isEmpty && (CddaFirearmSystem.isFirearm(s.itemId) || ItemRegistry.get(s.itemId)?.attackDamage ?: 1f > 2f)) {
                return i
            }
        }
        return 0
    }

    /** Creates a fresh [CddaCharacterRuntimeState] at the given spawn coordinate for a brand-new survivor. */
    fun buildStarterRuntimeForCharacter(
        build: CddaCharacterBuild,
        spawnX: Float,
        spawnY: Float,
        spawnZ: Float,
    ): CddaCharacterRuntimeState {
        val slotsArr = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
        val selectedHotbar = populateStarterSlotsForCharacter(build, slotsArr)
        val skills = PlayerSkills()
        for ((skillId, level) in build.profession.startingSkills) {
            skills.setLevel(skillId, level)
        }
        val survival = CddaSurvivalState()
        survival.resetFull()
        val eff = build.computeEffectiveStats()
        survival.applyMaxHpMultipliers(eff.limbHpMultiplier, eff.vitalHpMultiplier, healToFull = true)
        val slotPairs = slotsArr.mapIndexedNotNull { idx, slot -> if (!slot.isEmpty) idx to slot else null }
        return CddaCharacterRuntimeState(
            playerX = spawnX,
            playerY = spawnY,
            playerZ = spawnZ,
            yaw = 0f,
            pitch = -8f,
            selectedHotbarIndex = selectedHotbar,
            flashlightOn = false,
            isAlive = true,
            skillsBlob = skills.encode(),
            survivalBlob = survival.serialize(),
            slots = slotPairs,
        )
    }

    private fun formatFloat(v: Float): String {
        val safe = if (v.isFinite()) v else 0f
        val hundredths = (safe * 100f).roundToInt()
        val sign = if (hundredths < 0) "-" else ""
        val abs = kotlin.math.abs(hundredths)
        return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')}"
    }

    private fun escapeField(s: String): String = s.replace("\\", "\\\\").replace("\n", "\\n")
    private fun unescapeField(s: String): String = s.replace("\\n", "\n").replace("\\\\", "\\")
}
