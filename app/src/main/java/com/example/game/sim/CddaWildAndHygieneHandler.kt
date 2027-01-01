package com.example.game.sim

import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaDirectionalSoundTracker
import com.example.game.core.CddaHygieneRules
import com.example.game.core.CddaStimulantState
import com.example.game.core.CddaTacticalLogBuffer
import com.example.game.core.CddaTileId
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CddaWildCorpse
import com.example.game.core.CddaWildEntity
import com.example.game.core.CddaWildRules
import com.example.game.core.CddaWildSpecies
import com.example.game.core.DirectionalSoundArc
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.LimbZone
import com.example.game.core.MoraleCategory
import com.example.game.core.SoundArcCategory
import com.example.game.core.SoundKind
import com.example.game.core.StimSubstance
import com.example.game.core.StimulantEffectSummary
import com.example.game.core.TacticalLogCategory
import com.example.game.core.TacticalLogEntry
import com.example.game.core.TileId
import com.example.game.core.ToolEnchant
import com.example.game.core.VicinityEntry
import com.example.game.core.VicinityEntryKind
import com.example.game.core.WashActionCheck
import com.example.game.core.WildAiState
import com.example.game.core.WildDisposition
import com.example.game.core.WorldMode
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Simulation handler orchestrating:
 * 1. CDDA Tactical Message Log ring buffer + Directional Sound Radar + Vicinity Loot/Corpse scanner
 * 2. Non-zombie CDDA Wildlife & Cataclysm Rival Threats (Deer, Wolf, Giant Wasp, Mi-Go) with zombie infighting
 * 3. Filthy zombie-dropped clothing penalties & Washboard+Soap+Water washing
 * 4. PG-13 Survival Stimulants (Coffee, Energy Drink, Painkillers, Combat Adrenaline Stim) with tolerance, crashes & withdrawal
 */
class CddaWildAndHygieneHandler(
    private val sim: GameSimulation,
) {
    val logBuffer = CddaTacticalLogBuffer(120)
    val soundTracker = CddaDirectionalSoundTracker(6)
    val stimulantState = CddaStimulantState()

    val wildEntities = ArrayList<CddaWildEntity>(12)
    val wildCorpses = ArrayList<CddaWildCorpse>(16)

    @Volatile var activeSoundArcs: List<DirectionalSoundArc> = emptyList()
    @Volatile var activeStimEffects: StimulantEffectSummary = StimulantEffectSummary()
    @Volatile var vicinitySnapshot: List<VicinityEntry> = emptyList()

    private var wildRng = kotlin.random.Random(7171L)
    private var nextWildId = 1
    private var nextWildCorpseId = 1
    private var spawnTimer = 4f
    private var lastSpawnAnchorX = Float.NaN
    private var lastSpawnAnchorZ = Float.NaN
    private var vicinityRefreshAccum = 0f
    private var hygieneTickAccum = 0f
    private var wasCrashing = false
    private var wasWithdrawing = false

    fun reset() {
        logBuffer.clear()
        soundTracker.clear()
        stimulantState.reset()
        wildEntities.clear()
        wildCorpses.clear()
        activeSoundArcs = emptyList()
        activeStimEffects = StimulantEffectSummary()
        vicinitySnapshot = emptyList()
        wildRng = kotlin.random.Random(sim.world.worldSeed xor 0x57494C44L)
        nextWildId = 1
        nextWildCorpseId = 1
        spawnTimer = 4f
        lastSpawnAnchorX = Float.NaN
        lastSpawnAnchorZ = Float.NaN
        vicinityRefreshAccum = 0f
        hygieneTickAccum = 0f
        wasCrashing = false
        wasWithdrawing = false
    }

    /** Formats current CDDA survival clock (e.g., "D1 08:24") for tactical log entries. */
    fun clockLabel(): String {
        val totalMin = (sim.worldElapsedSeconds / 60f).toInt().coerceAtLeast(0)
        val day = (totalMin / (24 * 60)) + 1
        val remMin = totalMin % (24 * 60)
        val hh = (remMin / 60).toString().padStart(2, '0')
        val mm = (remMin % 60).toString().padStart(2, '0')
        return "D$day $hh:$mm"
    }

    fun log(
        category: TacticalLogCategory,
        message: String,
        accentHex: Long = category.accentHex,
    ) {
        if (message.isBlank()) return
        logBuffer.append(category, message, clockLabel(), accentHex)
    }

    /** Emits a world-space acoustic cue into the directional edge-arc radar (and optionally the log). */
    fun emitDirectionalSound(
        worldX: Float,
        worldZ: Float,
        decibels: Float,
        category: SoundArcCategory,
        label: String,
        durationSec: Float = 2.1f,
        alsoLog: Boolean = false,
    ) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || decibels < 10f) return
        soundTracker.emit(worldX, worldZ, decibels, category, label, durationSec)
        if (alsoLog) {
            val dir = CddaDirectionalSoundTracker.cardinalDirection(sim.playerX, sim.playerZ, worldX, worldZ)
            log(TacticalLogCategory.SOUND, "$label ($dir)", category.accentHex)
        }
    }

    /** Alerts nearby fire/gunshot-fearing wildlife (Deer & Wolves) when a loud sound fires. */
    fun notifyLoudSound(x: Float, z: Float, decibels: Float) {
        if (decibels < 32f) return
        for (e in wildEntities) {
            if (e.isDead || !e.species.fearsFireAndGunfire) continue
            val dx = e.x - x
            val dz = e.z - z
            val distSq = dx * dx + dz * dz
            val range = if (e.species == CddaWildSpecies.DEER) 28f else 22f
            if (distSq <= range * range) {
                e.aiState = WildAiState.FLEEING
                e.fearTimer = maxOf(e.fearTimer, 8f)
                e.targetZombieId = -1
            }
        }
    }

    /** Per-frame HUD radar/log tick (always runs smoothly using real dt even during time-freeze). */
    fun tickRealTimeHud(dt: Float) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        logBuffer.tick(dt)
        activeSoundArcs = soundTracker.tickAndSnapshot(dt, sim.playerX, sim.playerZ, sim.yaw)
        vicinityRefreshAccum += dt
        if (vicinityRefreshAccum >= 0.25f) {
            vicinityRefreshAccum = 0f
            vicinitySnapshot = buildVicinityEntries()
        }
    }

    /** Immediately rebuilds [vicinitySnapshot] so HUD changes (e.g., item pickups) reflect with zero lag. */
    fun refreshVicinityNow() {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        vicinityRefreshAccum = 0f
        vicinitySnapshot = buildVicinityEntries()
    }

    /** Simulation tick driven by scaled CDDA world time. */
    fun tickWorld(dt: Float) {
        if (sim.worldMode != WorldMode.TIME_FREEZE_DEBUG || dt <= 0f) return
        tickStimulantsAndHygiene(dt)
        tickWildSpawning(dt)
        tickWildEntities(dt)
        tickWildCorpses(dt)
    }

    // -------------------------------------------------------------------------
    // Filthy Gear & Stimulant / Crash / Withdrawal Engine
    // -------------------------------------------------------------------------

    private fun tickStimulantsAndHygiene(dt: Float) {
        stimulantState.tick(dt)
        val fx = stimulantState.evaluateEffects()
        activeStimEffects = fx

        if (fx.isCrashing && !wasCrashing) {
            log(TacticalLogCategory.SURVIVAL, "Stimulant crash hits — sluggish & fatigued!", 0xFFF59E0B)
            sim.showToast("Stimulant crash — movement & stamina slowed!", 0xFFF59E0B)
        }
        if (fx.isWithdrawing && !wasWithdrawing) {
            log(TacticalLogCategory.HAZARD, "Withdrawal tremors setting in — aim & morale impaired.", 0xFFC084FC)
            sim.showToast("Withdrawal shakes — detoxing...", 0xFFC084FC)
        }
        wasCrashing = fx.isCrashing
        wasWithdrawing = fx.isWithdrawing

        hygieneTickAccum += dt
        if (hygieneTickAccum >= 1.0f) {
            val step = hygieneTickAccum
            hygieneTickAccum = 0f
            val filthyWorn = CddaHygieneRules.countFilthyWornGarments(sim.slots)
            if (filthyWorn > 0) {
                val pen = CddaHygieneRules.wornFilthyMoralePenalty(filthyWorn)
                sim.cddaSurvival.recordMoraleEvent(
                    id = "filthy_gear",
                    label = "Filthy Clothes ($filthyWorn)",
                    bonus = pen,
                    durationSeconds = 4f,
                    category = MoraleCategory.DISGUST,
                )
                // Wearing filthy gear accelerates untreated wound infection risk
                val infMult = CddaHygieneRules.woundInfectionRiskMultiplier(filthyWorn)
                if (infMult > 1.05f) {
                    val hasOpenBite = LimbZone.entries.any { z ->
                        val l = sim.cddaSurvival.limb(z)
                        l.hasDeepBite && !l.isInfected
                    }
                    if (hasOpenBite) {
                        sim.cddaSurvival.systemicInfection =
                            (sim.cddaSurvival.systemicInfection + step * (infMult - 1f) * 0.45f).coerceAtMost(100f)
                    }
                }
            }
            if (fx.moraleDelta != 0) {
                sim.cddaSurvival.recordMoraleEvent(
                    id = "stim_mood",
                    label = if (fx.moraleDelta > 0) "Adrenaline Rush" else fx.statusBadge.ifEmpty { "Stim Crash" },
                    bonus = fx.moraleDelta,
                    durationSeconds = 4f,
                    category = if (fx.moraleDelta > 0) MoraleCategory.COMFORT else MoraleCategory.PAIN,
                )
            }
            if (fx.painDampening > 1f && sim.cddaSurvival.pain > 0f) {
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - fx.painDampening * 0.045f * step).coerceAtLeast(0f)
            }
        }
    }

    /** Consumes Coffee, Energy Drink, Painkillers, or Combat Adrenaline Stim from inventory. */
    fun consumeStimulant(itemId: Int, preferredSlotIndex: Int = -1): Boolean {
        val idx = if (preferredSlotIndex in sim.slots.indices && sim.slots[preferredSlotIndex].itemId == itemId && sim.slots[preferredSlotIndex].count > 0) {
            preferredSlotIndex
        } else {
            sim.slots.indexOfFirst { !it.isEmpty && it.itemId == itemId }
        }
        if (idx < 0) {
            sim.showToast("None carried: ${ItemRegistry.nameOf(itemId)}", 0xFFF59E0B)
            return false
        }

        val outcome = when (itemId) {
            ItemId.BREWED_COFFEE -> {
                sim.cddaSurvival.thirst = (sim.cddaSurvival.thirst + 18f).coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_THIRST)
                sim.stamina = (sim.stamina + 18f).coerceAtMost(sim.maxStamina)
                stimulantState.applyDose(StimSubstance.CAFFEINE, rawPotency = 38f, toleranceGain = 10f, dependenceGain = 7f)
            }
            ItemId.ENERGY_DRINK -> {
                sim.cddaSurvival.thirst = (sim.cddaSurvival.thirst + 24f).coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_THIRST)
                sim.stamina = (sim.stamina + 34f).coerceAtMost(sim.maxStamina)
                stimulantState.applyDose(StimSubstance.CAFFEINE, rawPotency = 64f, toleranceGain = 18f, dependenceGain = 14f)
            }
            ItemId.PAINKILLERS -> {
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - 24f).coerceAtLeast(0f)
                stimulantState.applyDose(StimSubstance.PAINKILLER, rawPotency = 52f, toleranceGain = 16f, dependenceGain = 15f)
            }
            ItemId.COMBAT_STIM_INJECTOR -> {
                sim.stamina = sim.maxStamina
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - 32f).coerceAtLeast(0f)
                stimulantState.applyDose(StimSubstance.ADRENALINE, rawPotency = 82f, toleranceGain = 24f, dependenceGain = 22f)
            }
            ItemId.CIGARETTES -> {
                sim.cddaSurvival.recordMoraleEvent("nicotine_cig", "Cigarette", 10, 120f, MoraleCategory.COMFORT)
                stimulantState.applyDose(StimSubstance.NICOTINE, rawPotency = 46f, toleranceGain = 14f, dependenceGain = 16f)
            }
            ItemId.NICOTINE_GUM -> {
                sim.cddaSurvival.recordMoraleEvent("nicotine_gum", "Nicotine Gum", 7, 150f, MoraleCategory.COMFORT)
                stimulantState.applyDose(StimSubstance.NICOTINE, rawPotency = 34f, toleranceGain = 9f, dependenceGain = 8f)
            }
            ItemId.BEER_CAN -> {
                sim.cddaSurvival.thirst = (sim.cddaSurvival.thirst + 12f).coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_THIRST)
                sim.cddaSurvival.recordMoraleEvent("alcohol_beer", "Beer", 12, 160f, MoraleCategory.COMFORT)
                stimulantState.applyDose(StimSubstance.ALCOHOL, rawPotency = 36f, toleranceGain = 12f, dependenceGain = 13f)
            }
            ItemId.WHISKEY_BOTTLE -> {
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - 12f).coerceAtLeast(0f)
                sim.cddaSurvival.recordMoraleEvent("alcohol_whiskey", "Whiskey", 20, 210f, MoraleCategory.COMFORT)
                stimulantState.applyDose(StimSubstance.ALCOHOL, rawPotency = 64f, toleranceGain = 20f, dependenceGain = 22f)
            }
            ItemId.CODEINE_TABS -> {
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - 36f).coerceAtLeast(0f)
                stimulantState.applyDose(StimSubstance.OPIOID, rawPotency = 48f, toleranceGain = 16f, dependenceGain = 19f)
            }
            ItemId.MORPHINE_AUTOINJECTOR -> {
                sim.cddaSurvival.pain = (sim.cddaSurvival.pain - 68f).coerceAtLeast(0f)
                sim.cddaSurvival.recordMoraleEvent("opioid_morphine", "Morphine", 16, 180f, MoraleCategory.COMFORT)
                stimulantState.applyDose(StimSubstance.OPIOID, rawPotency = 84f, toleranceGain = 26f, dependenceGain = 28f)
            }
            ItemId.AMPHETAMINE_PILLS -> {
                sim.stamina = (sim.stamina + 48f).coerceAtMost(sim.maxStamina)
                sim.cddaSurvival.fatigue = (sim.cddaSurvival.fatigue - 28f).coerceAtLeast(0f)
                stimulantState.applyDose(StimSubstance.AMPHETAMINE, rawPotency = 76f, toleranceGain = 24f, dependenceGain = 25f)
            }
            else -> return false
        }

        val slot = sim.slots[idx]
        sim.slots[idx] = if (slot.count <= 1) InventorySlot() else slot.copy(count = slot.count - 1)
        activeStimEffects = stimulantState.evaluateEffects()
        sim.audio.playPickup()
        log(TacticalLogCategory.SURVIVAL, "${ItemRegistry.nameOf(itemId)}: ${outcome.summaryText}", outcome.substance.accentHex)
        sim.showToast(outcome.summaryText, outcome.substance.accentHex)
        sim.saveDirty = true
        return true
    }

    /** Washes a filthy garment using carried Washboard + Soap/Detergent + Clean Water. */
    fun washFilthyGarment(slotIndex: Int = -1): Boolean {
        val targetIdx = if (slotIndex in sim.slots.indices && CddaClothingAndArmor.isFilthy(sim.slots[slotIndex])) {
            slotIndex
        } else {
            CddaHygieneRules.findAllFilthyGarmentSlots(sim.slots).firstOrNull() ?: -1
        }
        if (targetIdx < 0) {
            sim.showToast("All carried and worn items are clean.", 0xFF34D399)
            return false
        }
        return when (val check = CddaHygieneRules.checkWashAction(sim.slots, targetIdx)) {
            is WashActionCheck.Blocked -> {
                sim.showToast("Cannot wash: ${check.reason}", 0xFFF59E0B)
                false
            }
            is WashActionCheck.Ready -> {
                val garmentName = ItemRegistry.nameOf(sim.slots[check.targetSlotIndex].itemId)
                sim.slots[check.targetSlotIndex] = CddaHygieneRules.applyWash(sim.slots[check.targetSlotIndex])
                val soap = sim.slots[check.soapSlotIndex]
                sim.slots[check.soapSlotIndex] = if (soap.count <= 1) InventorySlot() else soap.copy(count = soap.count - 1)
                val water = sim.slots[check.waterSlotIndex]
                sim.slots[check.waterSlotIndex] = if (water.count <= 1) InventorySlot() else water.copy(count = water.count - 1)
                sim.spawnBlockParticles(sim.playerX, sim.playerY + 1.0f, sim.playerZ, TileId.WATER_TILE, 10, 0.25f)
                sim.audio.playSplashChime()
                log(TacticalLogCategory.SURVIVAL, "Washed $garmentName clean with washboard & soap.", 0xFF34D399)
                sim.showToast("Washed $garmentName clean!", 0xFF34D399)
                sim.saveDirty = true
                true
            }
        }
    }

    /** Rolls a chance for a slain zombie to drop a FILTHY wearable garment on death. */
    fun maybeDropFilthyZombieGarment(x: Float, y: Float, z: Float) {
        if (wildRng.nextFloat() >= 0.30f) return
        val pool = intArrayOf(
            ItemId.CLOTH_HOOD,
            ItemId.PADDED_VEST,
            ItemId.CARGO_PANTS,
            ItemId.CANVAS_BOOTS,
            ItemId.THERMAL_UNDERSHIRT,
            ItemId.LEATHER_JACKET,
            ItemId.TACTICAL_GLOVES,
        )
        val itemId = pool[wildRng.nextInt(pool.size)]
        sim.spawnLootDrop(x, y + 0.42f, z, itemId, 1, enchant = CddaClothingAndArmor.FILTHY_BIT)
        log(TacticalLogCategory.LOOT, "Zombie dropped Filthy ${ItemRegistry.nameOf(itemId)}", 0xFFC08552)
    }

    // -------------------------------------------------------------------------
    // Vicinity Loot & Corpse Actions (within 3.2 blocks)
    // -------------------------------------------------------------------------

    fun buildVicinityEntries(radius: Float = 3.4f): List<VicinityEntry> {
        val out = ArrayList<VicinityEntry>(16)
        val rSq = radius * radius

        for (d in sim.drops) {
            if (!d.active || d.count <= 0) continue
            val dx = d.x - sim.playerX
            val dy = d.y - (sim.playerY + 0.5f)
            val dz = d.z - sim.playerZ
            val distSq = dx * dx + dz * dz
            if (distSq > rSq || kotlin.math.abs(dy) > 2.6f) continue
            val dist = sqrt(distSq)
            val isFilthy = (d.enchant and CddaClothingAndArmor.FILTHY_BIT) != 0
            val spec = CddaWeightAndEncumbrance.specFor(d.itemId)
            val name = ItemRegistry.nameOf(d.itemId)
            out.add(
                VicinityEntry(
                    key = "drop_${d.id}",
                    kind = VicinityEntryKind.GROUND_ITEM,
                    entityId = d.id.toInt(),
                    itemId = d.itemId,
                    count = d.count,
                    title = if (isFilthy) "$name (Filthy)" else name,
                    subtitle = "${(spec.weightGrams * d.count / 1000f).let { String.format("%.2f", it) }}kg · ${String.format("%.1f", dist)}m",
                    distanceMeters = dist,
                    weightGrams = spec.weightGrams * d.count,
                    isFilthy = isFilthy,
                    canTake = true,
                    accentHex = if (isFilthy) 0xFFC08552 else 0xFF38BDF8,
                ),
            )
        }

        for (c in sim.zombieAndStealthSystem.corpses) {
            val dx = c.x - sim.playerX
            val dz = c.z - sim.playerZ
            val distSq = dx * dx + dz * dz
            if (distSq > rSq || kotlin.math.abs(c.y - sim.playerY) > 2.5f) continue
            val dist = sqrt(distSq)
            val status = if (c.isPulped) "Pulped" else "Intact — may revive!"
            out.add(
                VicinityEntry(
                    key = "zcorpse_${c.id}",
                    kind = VicinityEntryKind.ZOMBIE_CORPSE,
                    entityId = c.id,
                    title = "${c.variant.label} Corpse",
                    subtitle = "$status · ${String.format("%.1f", dist)}m",
                    distanceMeters = dist,
                    isPulped = c.isPulped,
                    canPulp = !c.isPulped,
                    canButcher = true,
                    accentHex = if (c.isPulped) 0xFF64748B else c.variant.accentHex,
                ),
            )
        }

        for (wc in wildCorpses) {
            if (wc.isButchered) continue
            val dx = wc.x - sim.playerX
            val dz = wc.z - sim.playerZ
            val distSq = dx * dx + dz * dz
            if (distSq > rSq || kotlin.math.abs(wc.y - sim.playerY) > 2.5f) continue
            val dist = sqrt(distSq)
            out.add(
                VicinityEntry(
                    key = "wcorpse_${wc.id}",
                    kind = VicinityEntryKind.WILDLIFE_CORPSE,
                    entityId = wc.id,
                    title = "${wc.species.label} Carcass",
                    subtitle = "Ready to butcher · ${String.format("%.1f", dist)}m",
                    distanceMeters = dist,
                    canButcher = true,
                    accentHex = wc.species.accentHex,
                ),
            )
        }

        out.sortBy { it.distanceMeters }
        return out
    }

    fun pulpVicinityCorpse(corpseId: Int): Boolean {
        val c = sim.zombieAndStealthSystem.corpses.firstOrNull { it.id == corpseId } ?: return false
        if (c.isPulped) return false
        c.isPulped = true
        c.reviveTimerSeconds = Float.POSITIVE_INFINITY
        sim.spawnBlockParticles(c.x, c.y + 0.25f, c.z, CddaTileId.ZOMBIE_PULPED_REMAINS, 10, 0f)
        sim.audio.playBreak(SoundKind.GRASS)
        log(TacticalLogCategory.COMBAT, "Pulped ${c.variant.label} corpse — revival prevented.", 0xFF34D399)
        sim.showToast("Pulped ${c.variant.label} corpse!", 0xFF34D399)
        vicinitySnapshot = buildVicinityEntries()
        sim.saveDirty = true
        return true
    }

    fun butcherVicinityCorpse(kind: VicinityEntryKind, corpseId: Int): Boolean {
        return when (kind) {
            VicinityEntryKind.WILDLIFE_CORPSE -> {
                val wc = wildCorpses.firstOrNull { it.id == corpseId && !it.isButchered } ?: return false
                wc.isButchered = true
                val yields = CddaWildRules.butcherYields(wc.species)
                for ((itemId, cnt) in yields) {
                    val added = InventoryOps.addItem(sim.slots, itemId, cnt)
                    if (added < cnt) {
                        sim.spawnLootDrop(wc.x, wc.y + 0.35f, wc.z, itemId, cnt - added)
                    }
                }
                sim.spawnBlockParticles(wc.x, wc.y + 0.3f, wc.z, CddaTileId.ZOMBIE_PULPED_REMAINS, 12, 0f)
                sim.audio.playBreak(SoundKind.GRASS)
                val summary = yields.joinToString(", ") { "${it.second}x ${ItemRegistry.nameOf(it.first)}" }
                log(TacticalLogCategory.LOOT, "Butchered ${wc.species.label}: $summary", wc.species.accentHex)
                sim.showToast("Harvested ${wc.species.label}!", 0xFF34D399)
                vicinitySnapshot = buildVicinityEntries()
                sim.saveDirty = true
                true
            }
            VicinityEntryKind.ZOMBIE_CORPSE -> {
                val zc = sim.zombieAndStealthSystem.corpses.firstOrNull { it.id == corpseId } ?: return false
                zc.isPulped = true
                zc.reviveTimerSeconds = Float.POSITIVE_INFINITY
                sim.zombieAndStealthSystem.corpses.remove(zc)
                val addedBone = InventoryOps.addItem(sim.slots, ItemId.ANIMAL_BONE, 1)
                if (addedBone == 0) sim.spawnLootDrop(zc.x, zc.y + 0.35f, zc.z, ItemId.ANIMAL_BONE, 1)
                val addedRag = InventoryOps.addItem(sim.slots, ItemId.CLOTH_RAG, 1)
                if (addedRag == 0) sim.spawnLootDrop(zc.x, zc.y + 0.35f, zc.z, ItemId.CLOTH_RAG, 1)
                sim.audio.playBreak(SoundKind.GRASS)
                log(TacticalLogCategory.LOOT, "Dissected ${zc.variant.label} corpse (Bone, Cloth Rag).", 0xFF38BDF8)
                sim.showToast("Dissected ${zc.variant.label} corpse", 0xFF38BDF8)
                vicinitySnapshot = buildVicinityEntries()
                sim.saveDirty = true
                true
            }
            else -> false
        }
    }

    // -------------------------------------------------------------------------
    // Non-Zombie Wildlife & Rival Mutant AI (Deer, Wolf, Giant Wasp, Mi-Go)
    // -------------------------------------------------------------------------

    fun spawnWildEntity(species: CddaWildSpecies, x: Float, y: Float, z: Float): CddaWildEntity {
        val e = CddaWildEntity(
            id = nextWildId++,
            species = species,
            x = x,
            y = y,
            z = z,
            yaw = wildRng.nextFloat() * 360f,
            wanderAngle = wildRng.nextFloat() * (2f * PI.toFloat()),
        )
        wildEntities.add(e)
        return e
    }

    private fun tickWildSpawning(dt: Float) {
        if (lastSpawnAnchorX.isNaN() || lastSpawnAnchorZ.isNaN()) {
            lastSpawnAnchorX = sim.playerX
            lastSpawnAnchorZ = sim.playerZ
        }
        spawnTimer -= dt
        if (spawnTimer > 0f) return
        spawnTimer = 6.5f
        // Despawn far wildlife
        wildEntities.removeAll { e ->
            if (e.isDead) true else {
                val dx = e.x - sim.playerX
                val dz = e.z - sim.playerZ
                dx * dx + dz * dz > 62f * 62f
            }
        }
        if (wildEntities.size >= 6) return
        if (sim.playerY < 1f) return // Surface wildlife & rivals stay above ground

        // Only populate fresh wildlife/rivals as the survivor explores new ground (prevents spawning on waiting/reading players)
        val moveDx = sim.playerX - lastSpawnAnchorX
        val moveDz = sim.playerZ - lastSpawnAnchorZ
        if (moveDx * moveDx + moveDz * moveDz < 64f) return
        lastSpawnAnchorX = sim.playerX
        lastSpawnAnchorZ = sim.playerZ

        val ang = wildRng.nextFloat() * (2f * PI.toFloat())
        val dist = 22f + wildRng.nextFloat() * 20f
        val sx = sim.playerX + cos(ang) * dist
        val sz = sim.playerZ + sin(ang) * dist
        val gx = floor(sx).toInt()
        val gz = floor(sz).toInt()
        val tileDistrict = com.example.game.core.CddaDistrictGenerator.districtAt(sim.world.worldSeed, gx, gz)
        val spawnChance = CddaWildRules.spawnChanceForDistrict(tileDistrict)
        if (spawnChance <= 0f || (spawnChance < 1f && wildRng.nextFloat() >= spawnChance)) return
        val weights = CddaWildRules.spawnWeightsForDistrict(tileDistrict)
        val totalW = weights.values.sum()
        if (totalW <= 0) return

        var groundY = -1
        for (y in (sim.world.maxY - 2) downTo 1) {
            val b = sim.world.getBlock(gx, y, gz)
            if (b != BlockId.AIR && BlockRegistry.isSolid(b) &&
                sim.world.getBlock(gx, y + 1, gz) == BlockId.AIR &&
                sim.world.getBlock(gx, y + 2, gz) == BlockId.AIR
            ) {
                groundY = y + 1
                break
            }
        }
        if (groundY < 0) return
        val roll = wildRng.nextInt(totalW)
        var acc = 0
        var chosen: CddaWildSpecies? = null
        for ((sp, w) in weights) {
            acc += w
            if (roll < acc) {
                chosen = sp
                break
            }
        }
        val species = chosen ?: return
        if (CddaWildRules.isWildernessOnly(species) && !tileDistrict.isWild) return
        if (species == CddaWildSpecies.MI_GO &&
            wildEntities.count { !it.isDead && it.species == CddaWildSpecies.MI_GO } >= CddaWildRules.MAX_ACTIVE_MIGO
        ) {
            return
        }
        if (species == CddaWildSpecies.GIANT_WASP && !tileDistrict.isWild &&
            wildEntities.count { !it.isDead && it.species == CddaWildSpecies.GIANT_WASP } >= 2
        ) {
            return
        }
        spawnWildEntity(species, gx + 0.5f, groundY.toFloat(), gz + 0.5f)
    }

    private fun tickWildEntities(dt: Float) {
        if (wildEntities.isEmpty()) return
        val playerHasFire = isPlayerHoldingOrNearFire()
        val zombies = sim.zombieAndStealthSystem.zombies
        val iter = wildEntities.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            if (e.isDead) {
                iter.remove()
                continue
            }
            if (e.hurtFlash > 0f) e.hurtFlash = (e.hurtFlash - dt * 3.5f).coerceAtLeast(0f)
            if (e.attackAnim > 0f) e.attackAnim = (e.attackAnim - dt * 2.8f).coerceAtLeast(0f)
            if (e.attackCooldown > 0f) e.attackCooldown = (e.attackCooldown - dt).coerceAtLeast(0f)
            if (e.mimicGlowAnim > 0f) e.mimicGlowAnim = (e.mimicGlowAnim - dt * 0.9f).coerceAtLeast(0f)
            if (e.fearTimer > 0f) e.fearTimer = (e.fearTimer - dt).coerceAtLeast(0f)
            e.wingPhase += dt * (if (e.species == CddaWildSpecies.GIANT_WASP) 46f else 10f)

            val dxP = sim.playerX - e.x
            val dzP = sim.playerZ - e.z
            val distP = sqrt(dxP * dxP + dzP * dzP).coerceAtLeast(0.01f)

            // 1. Species-specific acoustic & special triggers
            if (e.species == CddaWildSpecies.GIANT_WASP && distP < 18f && e.mimicCooldown <= 0f) {
                e.mimicCooldown = 3.2f
                emitDirectionalSound(e.x, e.z, 26f, SoundArcCategory.WILDLIFE_OR_BUZZ, "Giant Wasp buzzing", 1.8f)
            } else if (e.species == CddaWildSpecies.MI_GO && distP < 26f && e.mimicCooldown <= 0f) {
                e.mimicCooldown = 7.5f + wildRng.nextFloat() * 4.5f
                e.mimicGlowAnim = 1f
                val phrase = CddaWildRules.MIGO_MIMIC_PHRASES[wildRng.nextInt(CddaWildRules.MIGO_MIMIC_PHRASES.size)]
                emitDirectionalSound(e.x, e.z, 38f, SoundArcCategory.MIGO_MIMICRY, "Mi-Go mimicry: $phrase", 2.8f, alsoLog = true)
            } else {
                e.mimicCooldown = (e.mimicCooldown - dt).coerceAtLeast(0f)
            }

            // 2. Find nearest zombie if this species brawls with zombies
            var nearestZombie: com.example.game.core.ZombieEntityState? = null
            var nearestZDist = Float.MAX_VALUE
            if (e.species.fightsZombies && zombies.isNotEmpty()) {
                val brawlRange = minOf(e.species.sightRange * 0.65f, 12.5f)
                for (z in zombies) {
                    if (z.hp <= 0f) continue
                    val zx = z.x - e.x
                    val zz = z.z - e.z
                    val zd = sqrt(zx * zx + zz * zz)
                    if (zd < nearestZDist && zd <= brawlRange) {
                        nearestZDist = zd
                        nearestZombie = z
                    }
                }
            }

            // 3. AI state transition & steering
            var moveDirX = 0f
            var moveDirZ = 0f
            var targetSpeed = 0f

            when (e.species) {
                CddaWildSpecies.DEER -> {
                    val spookRange = if (sim.input.isSneaking) 7.5f else 15.5f
                    if (e.fearTimer > 0f || distP < spookRange) {
                        e.aiState = WildAiState.FLEEING
                        e.fearTimer = maxOf(e.fearTimer, 4.5f)
                        moveDirX = -dxP / distP
                        moveDirZ = -dzP / distP
                        targetSpeed = e.species.sprintSpeed
                    } else {
                        e.wanderTimer -= dt
                        if (e.wanderTimer <= 0f) {
                            e.wanderTimer = 3f + wildRng.nextFloat() * 4f
                            e.aiState = if (wildRng.nextFloat() < 0.55f) WildAiState.GRAZING else WildAiState.WANDER
                            e.wanderAngle = wildRng.nextFloat() * (2f * PI.toFloat())
                        }
                        if (e.aiState == WildAiState.GRAZING) {
                            e.grazeTimer += dt
                        } else {
                            moveDirX = cos(e.wanderAngle)
                            moveDirZ = sin(e.wanderAngle)
                            targetSpeed = e.species.walkSpeed
                        }
                    }
                }
                CddaWildSpecies.WOLF -> {
                    if (e.fearTimer > 0f || (playerHasFire && distP < 11f)) {
                        e.aiState = WildAiState.FLEEING
                        e.fearTimer = maxOf(e.fearTimer, 5f)
                        moveDirX = -dxP / distP
                        moveDirZ = -dzP / distP
                        targetSpeed = e.species.sprintSpeed
                    } else if (nearestZombie != null && nearestZDist < distP) {
                        e.aiState = WildAiState.BRAWLING_ZOMBIE
                        val zx = nearestZombie.x - e.x
                        val zz = nearestZombie.z - e.z
                        val zd = nearestZDist.coerceAtLeast(0.01f)
                        moveDirX = zx / zd
                        moveDirZ = zz / zd
                        targetSpeed = e.species.sprintSpeed
                        if (zd <= e.species.attackRange && e.attackCooldown <= 0f) {
                            performWildAttackOnZombie(e, nearestZombie)
                        }
                    } else if (distP <= e.species.sightRange) {
                        e.aiState = if (distP > 7.5f) WildAiState.STALKING else WildAiState.CHASING
                        moveDirX = dxP / distP
                        moveDirZ = dzP / distP
                        targetSpeed = if (e.aiState == WildAiState.STALKING) e.species.walkSpeed * 1.15f else e.species.sprintSpeed
                        if (distP <= e.species.attackRange && e.attackCooldown <= 0f) {
                            performWildAttackOnPlayer(e)
                        }
                    } else {
                        stepWander(e, dt)
                        moveDirX = cos(e.wanderAngle)
                        moveDirZ = sin(e.wanderAngle)
                        targetSpeed = e.species.walkSpeed
                    }
                }
                CddaWildSpecies.GIANT_WASP, CddaWildSpecies.MI_GO -> {
                    if (nearestZombie != null && nearestZDist <= distP * 1.15f) {
                        e.aiState = WildAiState.BRAWLING_ZOMBIE
                        val zx = nearestZombie.x - e.x
                        val zz = nearestZombie.z - e.z
                        val zd = nearestZDist.coerceAtLeast(0.01f)
                        moveDirX = zx / zd
                        moveDirZ = zz / zd
                        targetSpeed = e.species.sprintSpeed
                        if (zd <= e.species.attackRange && e.attackCooldown <= 0f) {
                            performWildAttackOnZombie(e, nearestZombie)
                        }
                    } else if (distP <= e.species.sightRange) {
                        e.aiState = if (e.species == CddaWildSpecies.GIANT_WASP) WildAiState.HOVER_SWOOP else WildAiState.CHASING
                        moveDirX = dxP / distP
                        moveDirZ = dzP / distP
                        targetSpeed = e.species.sprintSpeed
                        if (distP <= e.species.attackRange && e.attackCooldown <= 0f) {
                            performWildAttackOnPlayer(e)
                        }
                    } else {
                        stepWander(e, dt)
                        moveDirX = cos(e.wanderAngle)
                        moveDirZ = sin(e.wanderAngle)
                        targetSpeed = e.species.walkSpeed
                    }
                }
            }

            // 4. Move with simple solid-block check & terrain snap
            e.vx = moveDirX * targetSpeed
            e.vz = moveDirZ * targetSpeed
            if (targetSpeed > 0.05f) {
                e.yaw = Math.toDegrees(atan2(moveDirX.toDouble(), moveDirZ.toDouble())).toFloat()
                e.animPhase += dt * (4.5f + targetSpeed * 1.25f)
                val nx = e.x + e.vx * dt
                val nz = e.z + e.vz * dt
                val bx = floor(nx).toInt()
                val by = floor(e.y).toInt()
                val bz = floor(nz).toInt()
                val blocked = BlockRegistry.isSolid(sim.world.getBlock(bx, by, bz))
                if (!blocked) {
                    e.x = nx
                    e.z = nz
                } else if (!BlockRegistry.isSolid(sim.world.getBlock(bx, by + 1, bz))) {
                    e.x = nx
                    e.z = nz
                    e.y = (by + 1).toFloat()
                } else {
                    e.wanderAngle += 1.4f
                }
                // Ground snap downward up to 2 blocks
                val gx = floor(e.x).toInt()
                val gz = floor(e.z).toInt()
                val curY = floor(e.y).toInt()
                if (curY > 1 && !BlockRegistry.isSolid(sim.world.getBlock(gx, curY - 1, gz))) {
                    e.y = (e.y - 8f * dt).coerceAtLeast(1f)
                }
            }
        }
    }

    private fun stepWander(e: CddaWildEntity, dt: Float) {
        e.aiState = WildAiState.WANDER
        e.wanderTimer -= dt
        if (e.wanderTimer <= 0f) {
            e.wanderTimer = 2.5f + wildRng.nextFloat() * 3.5f
            e.wanderAngle = wildRng.nextFloat() * (2f * PI.toFloat())
        }
    }

    private fun isPlayerHoldingOrNearFire(): Boolean {
        val held = sim.slots.getOrNull(sim.selectedHotbarIndex)?.itemId ?: 0
        if (held == (BlockId.TORCH.toInt() and 0xFF) || held == ItemId.CAMP_FLARE || held == ItemId.MOLOTOV_COCKTAIL) return true
        val px = floor(sim.playerX).toInt()
        val py = floor(sim.playerY).toInt()
        val pz = floor(sim.playerZ).toInt()
        for (dx in -3..3) for (dz in -3..3) {
            val b = sim.world.getBlock(px + dx, py, pz + dz)
            if (b == BlockId.CAMPFIRE || b == BlockId.FIRE) return true
        }
        return false
    }

    private fun performWildAttackOnZombie(e: CddaWildEntity, z: com.example.game.core.ZombieEntityState) {
        e.attackCooldown = e.species.attackCooldown
        e.attackAnim = 1f
        sim.zombieAndStealthSystem.damageZombie(z, e.species.attackDamage, e.x, e.z)
        // Zombie counter-swipes the rival creature!
        if (z.hp > 0f) {
            e.hp -= z.variant.attackDamage * 0.65f
            e.hurtFlash = 1f
            if (e.isDead) {
                onWildEntityKilled(e, byPlayer = false)
            }
        }
        emitDirectionalSound(e.x, e.z, 28f, SoundArcCategory.WILDLIFE_OR_BUZZ, "${e.species.label} fighting ${z.variant.label}", 1.8f)
    }

    private fun performWildAttackOnPlayer(e: CddaWildEntity) {
        e.attackCooldown = e.species.attackCooldown
        e.attackAnim = 1f
        val zone = LimbZone.entries[wildRng.nextInt(LimbZone.entries.size)]
        sim.cddaSurvival.applyLimbDamage(
            rawDamage = e.species.attackDamage,
            rng = wildRng,
            forcedLimb = zone,
            bleedChance = e.species.bleedChance,
            heavyBleedChance = if (e.species == CddaWildSpecies.MI_GO) e.species.bleedChance * 0.6f else 0.08f,
            deepBiteChance = if (e.species == CddaWildSpecies.WOLF) 0.25f else 0.05f,
        )
        if (e.species.venomPainOnHit > 0f) {
            sim.cddaSurvival.pain = (sim.cddaSurvival.pain + e.species.venomPainOnHit).coerceAtMost(100f)
        }
        sim.audio.playHurt()
        log(TacticalLogCategory.COMBAT, "${e.species.label} struck your ${zone.label} (${e.species.attackDamage.roundToInt()} dmg)!", e.species.accentHex)
        sim.showToast("${e.species.label} hit your ${zone.label}!", e.species.accentHex)
    }

    /** Raycasts against live wildlife/rivals for melee or ranged hits. Returns hit entity if struck. */
    fun findWildTargetAlongRay(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        maxDist: Float,
    ): CddaWildEntity? {
        var best: CddaWildEntity? = null
        var bestT = maxDist
        for (e in wildEntities) {
            if (e.isDead) continue
            val cy = e.y + 0.75f + e.species.hoverHeight
            val rx = e.x - ox
            val ry = cy - oy
            val rz = e.z - oz
            val proj = rx * dx + ry * dy + rz * dz
            if (proj < 0.1f || proj > bestT) continue
            val px = ox + dx * proj - e.x
            val py = oy + dy * proj - cy
            val pz = oz + dz * proj - e.z
            val hitR = 0.68f * e.species.widthScale
            if (px * px + pz * pz <= hitR * hitR && kotlin.math.abs(py) <= 0.95f * e.species.bodyScale) {
                bestT = proj
                best = e
            }
        }
        return best
    }

    fun damageWildEntity(e: CddaWildEntity, damage: Float, fromPlayer: Boolean = true) {
        if (e.isDead) return
        e.hp -= damage
        e.hurtFlash = 1f
        if (e.species == CddaWildSpecies.DEER) {
            e.aiState = WildAiState.FLEEING
            e.fearTimer = 8f
        }
        sim.spawnBlockParticles(e.x, e.y + 0.8f + e.species.hoverHeight, e.z, CddaTileId.ZOMBIE_PULPED_REMAINS, 6, 0f)
        if (fromPlayer) {
            log(TacticalLogCategory.COMBAT, "Hit ${e.species.label} for ${damage.roundToInt()} dmg.", e.species.accentHex)
        }
        if (e.isDead) {
            onWildEntityKilled(e, byPlayer = fromPlayer)
        }
    }

    private fun onWildEntityKilled(e: CddaWildEntity, byPlayer: Boolean) {
        wildCorpses.add(
            CddaWildCorpse(
                id = nextWildCorpseId++,
                species = e.species,
                x = e.x,
                y = e.y,
                z = e.z,
                yaw = e.yaw,
            ),
        )
        if (wildCorpses.size > 24) wildCorpses.removeAt(0)
        if (byPlayer) {
            sim.addXp(if (e.species == CddaWildSpecies.MI_GO) 35 else 14)
            log(TacticalLogCategory.COMBAT, "Downed ${e.species.label} — carcass ready to butcher.", 0xFF34D399)
            sim.showToast("${e.species.label} downed — butcher in Vicinity!", e.species.accentHex)
        }
        sim.saveDirty = true
    }

    private fun tickWildCorpses(dt: Float) {
        val it = wildCorpses.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.ageSeconds += dt
            if (c.isButchered || c.ageSeconds > 900f) {
                it.remove()
            }
        }
    }
}
