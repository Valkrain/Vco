package com.example.game.sim

import com.example.game.core.CddaFirearmMods
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.FirearmModId
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ProficiencyId
import com.example.game.core.SkillId
import com.example.game.core.SoundKind

/**
 * Handles ambient-light-gated, handheld-tool-gated attachment and removal of crafted
 * firearm modifications inside Cataclysm mode.
 */
internal object CddaFirearmModHandler {

    fun attachMod(sim: GameSimulation, firearmSlotIndex: Int, mod: FirearmModId) {
        if (firearmSlotIndex !in 0 until 36) return
        val gun = sim.slots[firearmSlotIndex]
        if (!CddaFirearmSystem.isFirearm(gun.itemId)) return
        if (gun.itemId !in mod.compatibleFirearms) {
            sim.showToast("${mod.label} is incompatible with this firearm.", 0xFFF59E0B)
            return
        }
        val light = sim.computeAmbientLightReading()
        if (light.blocksComplexTasks) {
            sim.showToast(light.blockedReason("modify a firearm"), 0xFFEF4444)
            return
        }
        val toolSlotIdx = CddaFirearmMods.findToolSlot(sim.slots, mod.requiredTool)
        if (toolSlotIdx < 0) {
            sim.showToast("Requires ${mod.requiredTool.label} to attach ${mod.label}.", 0xFFF59E0B)
            return
        }
        if (CddaFirearmMods.hasMod(gun, mod)) {
            sim.showToast("${mod.label} is already installed.", 0xFF94A3B8)
            return
        }
        val modSlotIdx = (0 until 36).firstOrNull { sim.slots[it].itemId == mod.itemId && sim.slots[it].count > 0 } ?: -1
        if (modSlotIdx < 0) {
            sim.showToast("Craft a ${mod.label} first (Gunsmith recipe).", 0xFFF59E0B)
            return
        }

        // Consume 1 crafted mod item
        val mSlot = sim.slots[modSlotIdx]
        sim.slots[modSlotIdx] = if (mSlot.count <= 1) InventorySlot() else mSlot.copy(count = mSlot.count - 1)

        // Attach mod (returning displaced mod in same slot if present)
        val (updatedGun, displaced) = CddaFirearmMods.attach(sim.slots[firearmSlotIndex], mod)
        sim.slots[firearmSlotIndex] = updatedGun
        if (displaced != null) {
            val leftover = InventoryOps.addItem(sim.slots, displaced.itemId, 1, 0)
            if (leftover > 0) sim.spawnLootDrop(sim.playerX, sim.playerY + 0.6f, sim.playerZ, displaced.itemId, leftover)
        }

        wearTool(sim, toolSlotIdx)
        sim.adjustSkillXp(SkillId.MECHANICS, 14, announce = false)
        sim.adjustProficiencyXp(ProficiencyId.METALWORKING, 10, announce = false)
        sim.audio.playHit(SoundKind.ORE)
        val swapSuffix = if (displaced != null) " (removed ${displaced.label})" else ""
        sim.showToast("Attached ${mod.label}$swapSuffix", 0xFF34D399)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    fun detachMod(sim: GameSimulation, firearmSlotIndex: Int, mod: FirearmModId) {
        if (firearmSlotIndex !in 0 until 36) return
        val gun = sim.slots[firearmSlotIndex]
        if (!CddaFirearmMods.hasMod(gun, mod)) return
        val light = sim.computeAmbientLightReading()
        if (light.blocksComplexTasks) {
            sim.showToast(light.blockedReason("remove a firearm mod"), 0xFFEF4444)
            return
        }
        val toolSlotIdx = CddaFirearmMods.findToolSlot(sim.slots, mod.requiredTool)
        if (toolSlotIdx < 0) {
            sim.showToast("Requires ${mod.requiredTool.label} to remove ${mod.label}.", 0xFFF59E0B)
            return
        }
        val updated = CddaFirearmMods.detach(gun, mod)
        val maxCap = CddaFirearmMods.effectiveMagCapacity(updated)
        sim.slots[firearmSlotIndex] = if (updated.durability > maxCap) updated.copy(durability = maxCap) else updated
        val leftover = InventoryOps.addItem(sim.slots, mod.itemId, 1, 0)
        if (leftover > 0) sim.spawnLootDrop(sim.playerX, sim.playerY + 0.6f, sim.playerZ, mod.itemId, leftover)

        wearTool(sim, toolSlotIdx)
        sim.audio.playLeverClick()
        sim.showToast("Removed ${mod.label}.", 0xFF94A3B8)
        sim.saveDirty = true
        sim.pushHudSnapshot()
    }

    private fun wearTool(sim: GameSimulation, toolSlotIdx: Int) {
        val tool = sim.slots[toolSlotIdx]
        if (tool.durability > 1) {
            sim.slots[toolSlotIdx] = tool.copy(durability = tool.durability - 1)
        } else if (tool.durability == 1) {
            sim.slots[toolSlotIdx] = InventorySlot()
            sim.showToast("Tool broke while working on firearm!", 0xFFEF4444)
        }
    }
}
