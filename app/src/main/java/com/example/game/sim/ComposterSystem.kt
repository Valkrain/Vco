package com.example.game.sim

import com.example.R
import com.example.game.core.BlockId
import com.example.game.core.ComposterMechanics
import com.example.game.core.ContextActionKind
import com.example.game.core.ContextActionPrompt
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.TileId
import com.example.game.core.UiText

/**
 * Owns Composter block interaction (plant material filling with overfill consumption,
 * full-capacity rejection, Bone Meal timer activation, and Dirt collection), live
 * composting countdown ticks, HUD labels/prompts, and save/load timer rehydration.
 */
internal class ComposterSystem(private val sim: GameSimulation) {
    private var particleAccum = 0f

    fun resetTimers() {
        sim.composterTimers.clear()
        particleAccum = 0f
    }

    fun interact(bx: Int, by: Int, bz: Int) {
        if (sim.world.getBlock(bx, by, bz) != BlockId.COMPOSTER) return
        val packed = GrowthNode.packCoord(bx, by, bz)
        val state = sim.blockStates[packed] ?: 0
        val fill = ComposterMechanics.fillPercentOf(state)
        val stage = ComposterMechanics.stageOf(state)
        val held = sim.slots[sim.selectedHotbarIndex]

        when (stage) {
            ComposterMechanics.STAGE_READY -> {
                val leftover = InventoryOps.addItem(sim.slots, BlockId.DIRT.toInt(), 1)
                if (leftover > 0) {
                    sim.spawnLootDrop(bx + 0.5f, by + 1.05f, bz + 0.5f, BlockId.DIRT.toInt(), leftover)
                }
                sim.blockStates.remove(packed)
                sim.composterTimers.remove(packed)
                sim.world.markCoordDirty(bx, by, bz)
                sim.swingProgress = 1f
                sim.audio.playPickup()
                sim.spawnBlockParticles(bx + 0.5f, by + 0.95f, bz + 0.5f, TileId.DIRT, 10, 0f)
                sim.showToast(R.string.toast_composter_collected, 0xFF84CC16, fallback = "Collected 1× Dirt!")
                sim.saveDirty = true
                sim.pushHudSnapshot()
            }

            ComposterMechanics.STAGE_COMPOSTING -> {
                val secs = ComposterMechanics.displaySecondsRemaining(
                    sim.composterTimers[packed] ?: ComposterMechanics.remainingSecondsOf(state).toFloat(),
                )
                sim.showToast(
                    R.string.toast_composter_working,
                    0xFF4ADE80,
                    secs,
                    fallback = "Composting... ${secs}s left",
                )
            }

            ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL -> {
                if (held.itemId == ItemId.BONE_MEAL && held.count > 0) {
                    val nc = held.count - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    val duration = ComposterMechanics.COMPOST_DURATION_SECONDS
                    val durationSecs = ComposterMechanics.displaySecondsRemaining(duration)
                    sim.composterTimers[packed] = duration
                    sim.blockStates[packed] = ComposterMechanics.encodeState(
                        fillPercent = ComposterMechanics.MAX_FILL,
                        stage = ComposterMechanics.STAGE_COMPOSTING,
                        remainingSeconds = durationSecs,
                    )
                    sim.world.markCoordDirty(bx, by, bz)
                    sim.swingProgress = 1f
                    sim.audio.playUpgrade()
                    sim.spawnBlockParticles(bx + 0.5f, by + 0.95f, bz + 0.5f, TileId.SWATCH_GLOW_GREEN, 12, 0.85f)
                    sim.showToast(
                        R.string.toast_composter_started,
                        0xFF4ADE80,
                        durationSecs,
                        fallback = "Composting started (${durationSecs}s)!",
                    )
                    sim.saveDirty = true
                    sim.pushHudSnapshot()
                } else {
                    // Already at full capacity: refuse and do NOT consume any further plant material
                    sim.showToast(
                        R.string.toast_composter_already_full,
                        0xFFFBBF24,
                        fallback = "Composter is full! Add 1 Bone Meal to start.",
                    )
                }
            }

            else -> {
                // STAGE_FILLING (fill < 100)
                val addValue = ComposterMechanics.compostValueFor(held.itemId)
                if (addValue > 0 && held.count > 0) {
                    // Consume plant material even if fill + addValue exceeds 100 (overfill caps at 100)
                    val nc = held.count - 1
                    sim.slots[sim.selectedHotbarIndex] = if (nc <= 0) InventorySlot() else held.copy(count = nc)
                    val newFill = (fill + addValue).coerceAtMost(ComposterMechanics.MAX_FILL)
                    val newStage = if (newFill >= ComposterMechanics.MAX_FILL) {
                        ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL
                    } else {
                        ComposterMechanics.STAGE_FILLING
                    }
                    sim.blockStates[packed] = ComposterMechanics.encodeState(newFill, newStage, 0)
                    sim.world.markCoordDirty(bx, by, bz)
                    sim.swingProgress = 1f
                    sim.audio.playPlace()
                    sim.spawnBlockParticles(bx + 0.5f, by + 0.90f, bz + 0.5f, TileId.COMPOSTER_FILL, 8, 0f)
                    if (newStage == ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL) {
                        sim.spawnBlockParticles(bx + 0.5f, by + 0.98f, bz + 0.5f, TileId.SWATCH_GLOW_GREEN, 6, 0.65f)
                        sim.showToast(
                            R.string.toast_composter_full,
                            0xFF4ADE80,
                            fallback = "Composter full! Add 1 Bone Meal.",
                        )
                    } else {
                        sim.showToast(
                            R.string.toast_composter_added,
                            0xFF84CC16,
                            newFill,
                            fallback = "Composter: $newFill%",
                        )
                    }
                    sim.saveDirty = true
                    sim.pushHudSnapshot()
                } else {
                    sim.showToast(
                        R.string.toast_composter_need_plants,
                        0xFFF59E0B,
                        fill,
                        fallback = "Fill composter with plant material first ($fill%)!",
                    )
                }
            }
        }
    }

    fun update(dt: Float) {
        if (sim.composterTimers.isEmpty()) return
        particleAccum += dt
        val emitSparkle = particleAccum >= 0.55f
        if (emitSparkle) particleAccum = 0f

        val iter = sim.composterTimers.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            val packed = entry.key
            val bx = GrowthNode.unpackX(packed)
            val by = GrowthNode.unpackY(packed)
            val bz = GrowthNode.unpackZ(packed)
            if (sim.world.getBlock(bx, by, bz) != BlockId.COMPOSTER) {
                iter.remove()
                continue
            }
            val remaining = (entry.value - dt).coerceAtLeast(0f)
            if (remaining <= 0f) {
                iter.remove()
                sim.blockStates[packed] = ComposterMechanics.encodeState(
                    fillPercent = ComposterMechanics.MAX_FILL,
                    stage = ComposterMechanics.STAGE_READY,
                    remainingSeconds = 0,
                )
                sim.world.markCoordDirty(bx, by, bz)
                sim.spawnBlockParticles(bx + 0.5f, by + 0.98f, bz + 0.5f, TileId.DIRT, 10, 0f)
                sim.spawnBlockParticles(bx + 0.5f, by + 1.05f, bz + 0.5f, TileId.SWATCH_GLOW_GREEN, 8, 0.85f)
                sim.audio.playPickup()
                sim.showToast(R.string.toast_composter_ready, 0xFF4ADE80, fallback = "Compost ready! Collect 1× Dirt.")
                sim.saveDirty = true
            } else {
                entry.setValue(remaining)
                val secs = ComposterMechanics.displaySecondsRemaining(remaining)
                val prevSecs = ComposterMechanics.remainingSecondsOf(sim.blockStates[packed] ?: 0)
                if (secs != prevSecs) {
                    sim.blockStates[packed] = ComposterMechanics.encodeState(
                        fillPercent = ComposterMechanics.MAX_FILL,
                        stage = ComposterMechanics.STAGE_COMPOSTING,
                        remainingSeconds = secs,
                    )
                }
                if (emitSparkle) {
                    sim.spawnBlockParticles(bx + 0.5f, by + 0.96f, bz + 0.5f, TileId.SWATCH_GLOW_GREEN, 2, 0.7f)
                }
            }
        }
    }

    /** Drops any ready Dirt block when a Composter is broken and cleans up its active timer. */
    fun onComposterBroken(packed: Int, bx: Int, by: Int, bz: Int) {
        val state = sim.blockStates[packed] ?: 0
        if (ComposterMechanics.stageOf(state) == ComposterMechanics.STAGE_READY) {
            sim.spawnLootDrop(bx + 0.5f, by + 0.95f, bz + 0.5f, BlockId.DIRT.toInt(), 1)
        }
        sim.composterTimers.remove(packed)
    }

    /** Rehydrates live composting timers from persisted `blockStates` on world load. */
    fun hydrateTimerIfComposting(packed: Int) {
        val state = sim.blockStates[packed] ?: return
        if (ComposterMechanics.stageOf(state) == ComposterMechanics.STAGE_COMPOSTING) {
            val savedSecs = ComposterMechanics.remainingSecondsOf(state)
            sim.composterTimers[packed] = if (savedSecs > 0) savedSecs.toFloat() else 1f
        }
    }

    fun contextPromptFor(bx: Int, by: Int, bz: Int, heldItemId: Int): ContextActionPrompt {
        val packed = GrowthNode.packCoord(bx, by, bz)
        val state = sim.blockStates[packed] ?: 0
        val fill = ComposterMechanics.fillPercentOf(state)
        return when (ComposterMechanics.stageOf(state)) {
            ComposterMechanics.STAGE_READY -> ContextActionPrompt(
                ContextActionKind.USE_COMPOSTER,
                UiText.Resource(R.string.prompt_composter_collect, fallback = "COLLECT DIRT"),
            )
            ComposterMechanics.STAGE_COMPOSTING -> {
                val secs = ComposterMechanics.displaySecondsRemaining(
                    sim.composterTimers[packed] ?: ComposterMechanics.remainingSecondsOf(state).toFloat(),
                )
                ContextActionPrompt(
                    ContextActionKind.USE_COMPOSTER,
                    UiText.Resource(R.string.prompt_composter_working, listOf(secs), fallback = "COMPOSTING (${secs}s)"),
                )
            }
            ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL -> {
                if (heldItemId == ItemId.BONE_MEAL) {
                    ContextActionPrompt(
                        ContextActionKind.USE_COMPOSTER,
                        UiText.Resource(R.string.prompt_composter_add_bonemeal, fallback = "ADD BONE MEAL"),
                    )
                } else {
                    ContextActionPrompt(
                        ContextActionKind.USE_COMPOSTER,
                        UiText.Resource(R.string.prompt_composter_needs_bonemeal, fallback = "NEEDS BONE MEAL"),
                    )
                }
            }
            else -> {
                if (ComposterMechanics.isCompostable(heldItemId)) {
                    ContextActionPrompt(
                        ContextActionKind.USE_COMPOSTER,
                        UiText.Resource(R.string.prompt_composter_fill, listOf(fill), fallback = "ADD COMPOST ($fill%)"),
                    )
                } else {
                    ContextActionPrompt(
                        ContextActionKind.USE_COMPOSTER,
                        UiText.Resource(R.string.prompt_composter_status, listOf(fill), fallback = "COMPOSTER ($fill%)"),
                    )
                }
            }
        }
    }

    fun targetLabelFor(bx: Int, by: Int, bz: Int): String {
        val packed = GrowthNode.packCoord(bx, by, bz)
        val state = sim.blockStates[packed] ?: 0
        val fill = ComposterMechanics.fillPercentOf(state)
        return when (ComposterMechanics.stageOf(state)) {
            ComposterMechanics.STAGE_READY -> "Composter (Dirt Ready!)"
            ComposterMechanics.STAGE_COMPOSTING -> {
                val secs = ComposterMechanics.displaySecondsRemaining(
                    sim.composterTimers[packed] ?: ComposterMechanics.remainingSecondsOf(state).toFloat(),
                )
                "Composter (${secs}s)"
            }
            ComposterMechanics.STAGE_FULL_NEEDS_BONEMEAL -> "Composter (Full · Needs Bone Meal)"
            else -> if (fill > 0) "Composter ($fill%)" else "Composter"
        }
    }
}
