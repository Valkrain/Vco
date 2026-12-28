package com.example.game.core

import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** Progressive harvesting stages for downed Cataclysm wildlife carcasses. */
enum class ButcheryStage(val code: Int, val label: String) {
    INTACT(0, "Intact"),
    FIELD_DRESSED(1, "Field Dressed"),
    SKINNED(2, "Skinned"),
    QUARTERED(3, "Quartered");

    companion object {
        fun fromCode(code: Int): ButcheryStage = entries.firstOrNull { it.code == code } ?: INTACT
    }
}

/** Tool quality tier available in inventory or within reach for butchery/dissection. */
enum class ButcheryToolTier(
    val tier: Int,
    val label: String,
    val speedMultiplier: Float,
    val yieldMultiplier: Float,
) {
    STONE(1, "Stone Knife", speedMultiplier = 0.70f, yieldMultiplier = 0.85f),
    BIONIC(1, "Multitool Blade", speedMultiplier = 0.82f, yieldMultiplier = 0.92f),
    AXE(2, "Cutting Axe", speedMultiplier = 0.90f, yieldMultiplier = 1.00f),
    KNIFE(3, "Combat Knife", speedMultiplier = 1.18f, yieldMultiplier = 1.20f),
}

/** Persistent world carcass spawned when adult wildlife is killed in Cataclysm mode. */
class AnimalCorpseState(
    val id: Int,
    val kind: AnimalKind,
    var x: Float,
    var y: Float,
    var z: Float,
    var yaw: Float = 0f,
    val sizeScale: Float = 1.0f,
    var stage: ButcheryStage = ButcheryStage.INTACT,
    var decaySeconds: Float = DEFAULT_DECAY_SECONDS,
    var onRackCoord: ContainerCoord? = null,
    val appearanceSeed: Int = ((id * 2654435761L) and 0x7FFFL).toInt(),
) {
    val isRotten: Boolean get() = decaySeconds <= 0f

    companion object {
        const val DEFAULT_DECAY_SECONDS = 900f
        const val MAX_CARCASSES = 32
    }
}

/** Placed Butcher's Rack holding at most one suspended carcass for +30% full-yield harvesting. */
data class ButcherRackState(
    val x: Int,
    val y: Int,
    val z: Int,
    val hangingCorpseId: Int? = null,
)

/** Unified HUD prompt snapshot for nearby animal carcasses, Butcher's Racks, and Zombie Dissection. */
data class ButcheryPromptState(
    val title: String,
    val subtitle: String,
    val progressFraction: Float = 0f,
    val animalCorpseId: Int? = null,
    val rackCoord: ContainerCoord? = null,
    val zombieCorpseId: Int? = null,
    val primaryLabel: String? = null,
    val primaryEnabled: Boolean = false,
    val secondaryLabel: String? = null,
    val secondaryEnabled: Boolean = false,
    val hangOrUnhangLabel: String? = null,
    val hangOrUnhangEnabled: Boolean = false,
    val isRackHanging: Boolean = false,
    val missingToolHint: String? = null,
)

data class ButcheryDrop(val itemId: Int, val count: Int)

data class ButcheryOutcome(
    val drops: List<ButcheryDrop>,
    val nextStage: ButcheryStage,
    val consumedCarcass: Boolean,
    val survivalXp: Int,
    val foodHandlingXp: Int,
    val carvingXp: Int,
    val leatherworkingXp: Int,
    val scentEmit: Float,
    val noiseEmit: Float,
    val message: String,
)

data class ZombieDissectOutcome(
    val drops: List<ButcheryDrop>,
    val survivalXp: Int,
    val secondarySkill: SkillId,
    val secondaryXp: Int,
    val carvingXp: Int,
    val message: String,
)

object ButcheryResolver {
    const val TOOL_REACH_RADIUS = 4.5f
    const val CORPSE_INTERACT_RADIUS = 1.9f
    const val RACK_YIELD_BONUS = 0.30f

    fun detectBestTool(
        slots: Array<InventorySlot>,
        playerX: Float,
        playerY: Float,
        playerZ: Float,
        groundDrops: List<PooledGroundDrop>,
        hasBionicMultitool: Boolean = false,
    ): ButcheryToolTier? {
        var best: ButcheryToolTier? = if (hasBionicMultitool) ButcheryToolTier.BIONIC else null
        fun consider(itemId: Int) {
            val tier = when (itemId) {
                ItemId.COMBAT_KNIFE -> ButcheryToolTier.KNIFE
                ItemId.SCRAP_AXE,
                ItemId.IRON_AXE,
                ItemId.COPPER_AXE,
                ItemId.DIAMOND_AXE,
                ItemId.VOID_AXE,
                ItemId.GOLD_AXE,
                ItemId.STONE_AXE,
                ItemId.WOOD_AXE,
                -> ButcheryToolTier.AXE
                ItemId.STONE_KNIFE -> ButcheryToolTier.STONE
                else -> null
            } ?: return
            if (best == null || tier.tier > best!!.tier) {
                best = tier
            }
        }
        val limit = minOf(36, slots.size)
        for (i in 0 until limit) {
            val s = slots[i]
            if (!s.isEmpty) consider(s.itemId)
        }
        val rSq = TOOL_REACH_RADIUS * TOOL_REACH_RADIUS
        for (d in groundDrops) {
            if (d.count <= 0) continue
            val dx = d.x - playerX
            val dy = d.y - playerY
            val dz = d.z - playerZ
            if (dx * dx + dy * dy + dz * dz <= rSq) {
                consider(d.itemId)
            }
        }
        return best
    }

    fun actionDurationSeconds(
        corpse: AnimalCorpseState,
        fieldDressOnly: Boolean,
        tool: ButcheryToolTier,
        survivalLevel: Int,
        cddaSpeed: Int,
    ): Float {
        val sizeFactor = (corpse.kind.scale * corpse.sizeScale).coerceIn(0.6f, 1.4f)
        val baseSec = when {
            fieldDressOnly -> 2.1f
            corpse.stage == ButcheryStage.FIELD_DRESSED -> 2.4f
            corpse.stage == ButcheryStage.SKINNED -> 2.8f
            else -> 3.1f
        }
        val skillFactor = (1.0f - survivalLevel * 0.045f).coerceIn(0.55f, 1.0f)
        val rackFactor = if (corpse.onRackCoord != null) 0.85f else 1.0f
        val raw = (baseSec * sizeFactor * skillFactor * rackFactor / tool.speedMultiplier).coerceIn(1.0f, 6.2f)
        return CddaMovementAndTime.scaleDurationForSpeed(raw, cddaSpeed)
    }

    fun dissectDurationSeconds(
        variant: ZombieVariant,
        tool: ButcheryToolTier,
        healthCareLevel: Int,
        cddaSpeed: Int,
    ): Float {
        val baseSec = 2.6f * variant.bodyScale.coerceIn(0.9f, 1.45f)
        val skillFactor = (1.0f - healthCareLevel * 0.045f).coerceIn(0.58f, 1.0f)
        val raw = (baseSec * skillFactor / tool.speedMultiplier).coerceIn(1.2f, 5.8f)
        return CddaMovementAndTime.scaleDurationForSpeed(raw, cddaSpeed)
    }

    /** Executes one stage step (or direct quartering) on an [AnimalCorpseState]. */
    fun resolveStageStep(
        corpse: AnimalCorpseState,
        fieldDressOnly: Boolean,
        tool: ButcheryToolTier,
        survivalLevel: Int,
        foodHandlingLevel: Int,
        carvingProgress: Float,
        rng: Random,
    ): ButcheryOutcome {
        val rackBonus = if (corpse.onRackCoord != null) RACK_YIELD_BONUS else 0f
        val rottenPenalty = if (corpse.isRotten) 0.35f else 1.0f
        val skillMult = 1.0f + survivalLevel * 0.055f + foodHandlingLevel * 0.04f + carvingProgress * 0.14f
        val mult = (tool.yieldMultiplier + rackBonus) * skillMult * rottenPenalty

        fun scaledCount(baseMin: Int, baseMax: Int): Int {
            val roll = if (baseMax > baseMin) rng.nextInt(baseMin, baseMax + 1) else baseMin
            return (roll * mult).roundToInt().coerceAtLeast(if (rottenPenalty < 0.5f && roll > 0) 1 else 0)
        }

        val drops = ArrayList<ButcheryDrop>(5)
        if (fieldDressOnly && corpse.stage == ButcheryStage.INTACT) {
            val tallow = scaledCount(1, 2).coerceAtLeast(1)
            drops += ButcheryDrop(ItemId.FAT_TALLOW, tallow)
            if (corpse.kind != AnimalKind.CHICKEN && corpse.kind != AnimalKind.PARROT && corpse.kind != AnimalKind.FROG) {
                drops += ButcheryDrop(meatItemFor(corpse.kind), 1)
                if (!corpse.isRotten) {
                    drops += ButcheryDrop(ItemId.ANIMAL_HEART, 1)
                    drops += ButcheryDrop(ItemId.ANIMAL_LIVER, 1)
                    drops += ButcheryDrop(ItemId.ANIMAL_KIDNEY, if (corpse.onRackCoord != null) 2 else 1)
                }
            } else if (!corpse.isRotten && corpse.kind != AnimalKind.FROG) {
                drops += ButcheryDrop(ItemId.ANIMAL_HEART, 1)
            }
            corpse.stage = ButcheryStage.FIELD_DRESSED
            corpse.decaySeconds = (corpse.decaySeconds + 240f).coerceAtMost(AnimalCorpseState.DEFAULT_DECAY_SECONDS * 1.25f)
            return ButcheryOutcome(
                drops = drops,
                nextStage = ButcheryStage.FIELD_DRESSED,
                consumedCarcass = false,
                survivalXp = 16,
                foodHandlingXp = 10,
                carvingXp = 12,
                leatherworkingXp = 0,
                scentEmit = 18f,
                noiseEmit = 16f,
                message = "Field dressed ${corpse.kind.displayName}",
            )
        }

        if (corpse.stage == ButcheryStage.INTACT || corpse.stage == ButcheryStage.FIELD_DRESSED) {
            // Skin / pluck stage
            val groundSkipPenalty = if (corpse.stage == ButcheryStage.INTACT && corpse.onRackCoord == null) 0.72f else 1.0f
            when (corpse.kind) {
                AnimalKind.COW, AnimalKind.POLAR_BEAR, AnimalKind.PANDA -> {
                    val hides = (scaledCount(2, 3) * groundSkipPenalty).roundToInt().coerceAtLeast(1)
                    drops += ButcheryDrop(ItemId.RAW_HIDE, hides)
                    if (survivalLevel >= 2 || corpse.onRackCoord != null) {
                        drops += ButcheryDrop(ItemId.LEATHER, 1)
                    }
                }
                AnimalKind.PIG -> {
                    val hides = (scaledCount(1, 2) * groundSkipPenalty).roundToInt().coerceAtLeast(1)
                    drops += ButcheryDrop(ItemId.RAW_HIDE, hides)
                }
                AnimalKind.SHEEP -> {
                    drops += ButcheryDrop(BlockId.WOOL_WHITE.toInt() and 0xFF, scaledCount(2, 3).coerceAtLeast(1))
                    drops += ButcheryDrop(ItemId.RAW_HIDE, 1)
                }
                AnimalKind.CHICKEN, AnimalKind.PARROT -> {
                    drops += ButcheryDrop(ItemId.FEATHER, scaledCount(3, 5).coerceAtLeast(2))
                }
                AnimalKind.DOLPHIN -> {
                    drops += ButcheryDrop(ItemId.RAW_HIDE, 1)
                }
                AnimalKind.FROG -> {
                    drops += ButcheryDrop(ItemId.SLIMEBALL, scaledCount(1, 2).coerceAtLeast(1))
                }
            }
            corpse.stage = ButcheryStage.SKINNED
            return ButcheryOutcome(
                drops = drops,
                nextStage = ButcheryStage.SKINNED,
                consumedCarcass = false,
                survivalXp = 18,
                foodHandlingXp = 8,
                carvingXp = 14,
                leatherworkingXp = 10,
                scentEmit = 22f,
                noiseEmit = 18f,
                message = if (corpse.kind.bodyType == BodyType.BIRD) {
                    "Plucked ${corpse.kind.displayName}"
                } else {
                    "Skinned ${corpse.kind.displayName}"
                },
            )
        }

        // Quarter & bone harvest (SKINNED -> QUARTERED, finishes carcass)
        val meatId = meatItemFor(corpse.kind)
        val (meatMin, meatMax, boneMin, boneMax, sinewMin, sinewMax, tallowCount) = when (corpse.kind) {
            AnimalKind.COW -> intArrayOf(3, 5, 3, 4, 2, 3, 2)
            AnimalKind.POLAR_BEAR -> intArrayOf(3, 4, 3, 4, 2, 3, 3)
            AnimalKind.PANDA -> intArrayOf(2, 3, 2, 3, 2, 2, 2)
            AnimalKind.PIG -> intArrayOf(2, 4, 2, 3, 1, 2, 3)
            AnimalKind.SHEEP -> intArrayOf(2, 3, 2, 3, 2, 2, 1)
            AnimalKind.DOLPHIN -> intArrayOf(2, 3, 1, 2, 1, 2, 2)
            AnimalKind.CHICKEN, AnimalKind.PARROT -> intArrayOf(1, 2, 1, 1, 1, 1, 0)
            AnimalKind.FROG -> intArrayOf(1, 1, 1, 1, 0, 1, 0)
        }.let { arr ->
            Septet(arr[0], arr[1], arr[2], arr[3], arr[4], arr[5], arr[6])
        }
        val rackText = if (corpse.onRackCoord != null) " (Butcher's Rack +30%)" else ""
        if (!corpse.isRotten) {
            drops += ButcheryDrop(meatId, scaledCount(meatMin, meatMax).coerceAtLeast(1))
        } else {
            drops += ButcheryDrop(ItemId.FAT_TALLOW, 1)
        }
        drops += ButcheryDrop(ItemId.ANIMAL_BONE, scaledCount(boneMin, boneMax).coerceAtLeast(1))
        val sinewCount = scaledCount(sinewMin, sinewMax)
        if (sinewCount > 0) drops += ButcheryDrop(ItemId.SINEW, sinewCount)
        val fatYield = if (tallowCount > 0) (tallowCount * mult).roundToInt().coerceAtLeast(1) else 0
        if (fatYield > 0) drops += ButcheryDrop(ItemId.FAT_TALLOW, fatYield)
        // Bonus organ recovery during quartering for large/medium carcasses (especially fresh on rack)
        if (!corpse.isRotten && corpse.kind != AnimalKind.FROG) {
            when (corpse.kind) {
                AnimalKind.COW, AnimalKind.POLAR_BEAR, AnimalKind.PANDA, AnimalKind.PIG -> {
                    drops += ButcheryDrop(ItemId.ANIMAL_KIDNEY, 1)
                    if (corpse.onRackCoord != null || survivalLevel >= 2) {
                        drops += ButcheryDrop(ItemId.ANIMAL_LIVER, 1)
                    }
                }
                else -> {
                    if (rng.nextFloat() < 0.65f) drops += ButcheryDrop(ItemId.ANIMAL_LIVER, 1)
                }
            }
        }

        corpse.stage = ButcheryStage.QUARTERED
        return ButcheryOutcome(
            drops = drops,
            nextStage = ButcheryStage.QUARTERED,
            consumedCarcass = true,
            survivalXp = 22,
            foodHandlingXp = 18,
            carvingXp = 16,
            leatherworkingXp = 0,
            scentEmit = 30f,
            noiseEmit = 22f,
            message = "Quartered ${corpse.kind.displayName}$rackText",
        )
    }

    fun resolveZombieDissect(
        variant: ZombieVariant,
        tool: ButcheryToolTier,
        survivalLevel: Int,
        healthCareLevel: Int,
        rng: Random,
    ): ZombieDissectOutcome {
        val drops = ArrayList<ButcheryDrop>(5)
        drops += ButcheryDrop(ItemId.ANIMAL_BONE, if (variant == ZombieVariant.BRUTE || variant == ZombieVariant.HULK) 2 else 1)
        drops += ButcheryDrop(ItemId.SINEW, 1)
        drops += ButcheryDrop(ItemId.CLOTH_RAG, 1 + rng.nextInt(2))
        var secondarySkill = SkillId.HEALTH_CARE
        var secondaryXp = 18

        when (variant) {
            ZombieVariant.SHOCKER -> {
                drops += ButcheryDrop(ItemId.BROKEN_ELECTRONICS, 1 + rng.nextInt(2))
                drops += ButcheryDrop(ItemId.COPPER_WIRE, 1 + rng.nextInt(2))
                val cbmRoll = rng.nextFloat()
                if (cbmRoll < 0.18f + survivalLevel * 0.02f) {
                    val cbmId = if (rng.nextBoolean()) ItemId.CBM_POWER_STORAGE else ItemId.CBM_FLASHLIGHT
                    drops += ButcheryDrop(cbmId, 1)
                } else if (rng.nextFloat() < 0.40f) {
                    drops += ButcheryDrop(ItemId.CIRCUIT_BOARD, 1)
                }
                secondarySkill = SkillId.ELECTRONICS
                secondaryXp = 24
            }
            ZombieVariant.SPITTER -> {
                drops += ButcheryDrop(ItemId.CHEMICAL_REAGENT, 1 + rng.nextInt(2))
                if (rng.nextFloat() < 0.35f + healthCareLevel * 0.03f) {
                    drops += ButcheryDrop(ItemId.ANTISEPTIC_VIAL, 1)
                }
                secondarySkill = SkillId.APPLIED_SCIENCE
                secondaryXp = 22
            }
            ZombieVariant.HULK -> {
                drops += ButcheryDrop(ItemId.LEATHER, 1)
                drops += ButcheryDrop(ItemId.REFINED_ALLOY, 1)
                if (rng.nextFloat() < 0.38f) {
                    drops += ButcheryDrop(ItemId.MUTAGEN_VIAL, 1)
                }
                if (rng.nextFloat() < 0.22f) {
                    drops += ButcheryDrop(ItemId.CBM_SUBDERMAL_ARMOR, 1)
                }
                secondarySkill = SkillId.APPLIED_SCIENCE
                secondaryXp = 28
            }
            ZombieVariant.BRUTE -> {
                drops += ButcheryDrop(ItemId.LEATHER_PATCH, 1)
                drops += ButcheryDrop(ItemId.FAT_TALLOW, 1)
            }
            else -> {
                if (rng.nextFloat() < 0.12f) {
                    drops += ButcheryDrop(ItemId.MUTAGEN_VIAL, 1)
                }
            }
        }
        return ZombieDissectOutcome(
            drops = drops,
            survivalXp = 16,
            secondarySkill = secondarySkill,
            secondaryXp = secondaryXp,
            carvingXp = 16,
            message = "Dissected ${variant.label} (${tool.label})",
        )
    }

    private fun meatItemFor(kind: AnimalKind): Int = when (kind) {
        AnimalKind.PIG -> ItemId.RAW_PORK
        AnimalKind.CHICKEN, AnimalKind.PARROT, AnimalKind.DOLPHIN, AnimalKind.FROG -> ItemId.RAW_COD
        else -> ItemId.RAW_BEEF
    }

    private class Septet(
        val a: Int,
        val b: Int,
        val c: Int,
        val d: Int,
        val e: Int,
        val f: Int,
        val g: Int,
    ) {
        operator fun component1() = a
        operator fun component2() = b
        operator fun component3() = c
        operator fun component4() = d
        operator fun component5() = e
        operator fun component6() = f
        operator fun component7() = g
    }
}

/** Runtime manager for animal carcasses, Butcher's Racks, and `;CORP=` persistence. */
class CddaAnimalButcheryManager {
    val animalCorpses: MutableList<AnimalCorpseState> = ArrayList()
    val butcherRacks: LinkedHashMap<ContainerCoord, ButcherRackState> = LinkedHashMap()
    var nextCorpseId: Int = 1

    fun reset() {
        animalCorpses.clear()
        butcherRacks.clear()
        nextCorpseId = 1
    }

    fun registerRack(x: Int, y: Int, z: Int) {
        val k = ContainerCoord(x, y, z)
        butcherRacks.getOrPut(k) { ButcherRackState(x, y, z) }
    }

    fun removeRack(x: Int, y: Int, z: Int) {
        val k = ContainerCoord(x, y, z)
        val removed = butcherRacks.remove(k) ?: return
        val cid = removed.hangingCorpseId ?: return
        val corpse = findCorpseById(cid) ?: return
        corpse.onRackCoord = null
        corpse.x = x + 0.5f
        corpse.y = y.toFloat()
        corpse.z = z + 0.5f
    }

    fun spawnCorpse(
        kind: AnimalKind,
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        sizeScale: Float,
    ): AnimalCorpseState {
        if (animalCorpses.size >= AnimalCorpseState.MAX_CARCASSES) {
            val dropIdx = animalCorpses.indexOfFirst { it.onRackCoord == null }
            if (dropIdx >= 0) animalCorpses.removeAt(dropIdx)
        }
        val state = AnimalCorpseState(
            id = nextCorpseId++,
            kind = kind,
            x = x,
            y = y,
            z = z,
            yaw = yaw,
            sizeScale = sizeScale,
        )
        animalCorpses.add(state)
        return state
    }

    fun findCorpseById(corpseId: Int): AnimalCorpseState? =
        animalCorpses.firstOrNull { it.id == corpseId }

    fun findNearestGroundCorpse(px: Float, py: Float, pz: Float, maxDist: Float = ButcheryResolver.CORPSE_INTERACT_RADIUS): AnimalCorpseState? {
        var best: AnimalCorpseState? = null
        var bestDist = maxDist
        for (c in animalCorpses) {
            if (c.onRackCoord != null) continue
            val dx = c.x - px
            val dy = c.y - py
            val dz = c.z - pz
            val d = sqrt(dx * dx + dy * dy + dz * dz)
            if (d < bestDist) {
                bestDist = d
                best = c
            }
        }
        return best
    }

    fun hangNearestOnRack(x: Int, y: Int, z: Int, px: Float, py: Float, pz: Float): AnimalCorpseState? {
        registerRack(x, y, z)
        val key = ContainerCoord(x, y, z)
        val rack = butcherRacks[key] ?: return null
        if (rack.hangingCorpseId != null) return null
        val nearest = findNearestGroundCorpse(x + 0.5f, y.toFloat(), z + 0.5f, maxDist = 4.5f)
            ?: findNearestGroundCorpse(px, py, pz, maxDist = 4.0f)
            ?: return null
        nearest.onRackCoord = key
        nearest.x = x + 0.5f
        nearest.y = y.toFloat()
        nearest.z = z + 0.5f
        butcherRacks[key] = rack.copy(hangingCorpseId = nearest.id)
        return nearest
    }

    fun unhangFromRack(x: Int, y: Int, z: Int): AnimalCorpseState? {
        val key = ContainerCoord(x, y, z)
        val rack = butcherRacks[key] ?: return null
        val cid = rack.hangingCorpseId ?: return null
        butcherRacks[key] = rack.copy(hangingCorpseId = null)
        val c = findCorpseById(cid) ?: return null
        c.onRackCoord = null
        return c
    }

    fun removeCorpse(corpseId: Int) {
        val c = findCorpseById(corpseId) ?: return
        c.onRackCoord?.let { rc ->
            butcherRacks[rc]?.let { r ->
                if (r.hangingCorpseId == corpseId) butcherRacks[rc] = r.copy(hangingCorpseId = null)
            }
        }
        animalCorpses.removeAll { it.id == corpseId }
    }

    fun tick(dtSeconds: Float) {
        if (dtSeconds <= 0f || animalCorpses.isEmpty()) return
        val it = animalCorpses.iterator()
        while (it.hasNext()) {
            val c = it.next()
            c.decaySeconds -= dtSeconds
            if (c.decaySeconds <= -240f) {
                c.onRackCoord?.let { rc ->
                    butcherRacks[rc]?.let { r ->
                        if (r.hangingCorpseId == c.id) butcherRacks[rc] = r.copy(hangingCorpseId = null)
                    }
                }
                it.remove()
            }
        }
    }

    fun serialize(): String {
        if (animalCorpses.isEmpty() && butcherRacks.isEmpty()) return ""
        val sb = StringBuilder(128)
        sb.append("c1")
        for (c in animalCorpses.take(32)) {
            val rc = c.onRackCoord
            sb.append("|A:")
            sb.append(c.id).append(',')
            sb.append(c.kind.name).append(',')
            sb.append((c.x * 10f).roundToInt()).append(',')
            sb.append((c.y * 10f).roundToInt()).append(',')
            sb.append((c.z * 10f).roundToInt()).append(',')
            sb.append(c.yaw.roundToInt()).append(',')
            sb.append((c.sizeScale * 100f).roundToInt()).append(',')
            sb.append(c.stage.code).append(',')
            sb.append(c.decaySeconds.roundToInt()).append(',')
            if (rc != null) {
                sb.append("${rc.x}:${rc.y}:${rc.z}")
            } else {
                sb.append("none")
            }
            sb.append(',').append(c.appearanceSeed)
        }
        for (r in butcherRacks.values.take(24)) {
            sb.append("|R:")
            sb.append(r.x).append(',')
            sb.append(r.y).append(',')
            sb.append(r.z).append(',')
            sb.append(r.hangingCorpseId ?: -1)
        }
        return sb.toString()
    }

    fun deserialize(raw: String?) {
        reset()
        if (raw.isNullOrBlank()) return
        val tokens = raw.split('|')
        if (tokens.isEmpty() || tokens[0] != "c1") return
        var maxId = 0
        for (i in 1 until tokens.size) {
            val tok = tokens[i]
            if (tok.startsWith("A:")) {
                val p = tok.substring(2).split(',')
                if (p.size < 10) continue
                val id = p[0].toIntOrNull() ?: continue
                val kind = AnimalKind.entries.firstOrNull { it.name == p[1] } ?: continue
                val x = (p[2].toIntOrNull() ?: 0) / 10f
                val y = (p[3].toIntOrNull() ?: 0) / 10f
                val z = (p[4].toIntOrNull() ?: 0) / 10f
                val yaw = (p[5].toIntOrNull() ?: 0).toFloat()
                val scale = ((p[6].toIntOrNull() ?: 100) / 100f).coerceIn(0.6f, 1.5f)
                val stage = ButcheryStage.fromCode(p[7].toIntOrNull() ?: 0)
                val decay = (p[8].toIntOrNull() ?: 600).toFloat()
                val rcParts = p[9].split(':')
                val rackCoord = if (rcParts.size == 3) {
                    val rx = rcParts[0].toIntOrNull()
                    val ry = rcParts[1].toIntOrNull()
                    val rz = rcParts[2].toIntOrNull()
                    if (rx != null && ry != null && rz != null) ContainerCoord(rx, ry, rz) else null
                } else null
                val seed = p.getOrNull(10)?.toIntOrNull() ?: ((id * 2654435761L) and 0x7FFFL).toInt()
                if (id > maxId) maxId = id
                animalCorpses.add(
                    AnimalCorpseState(
                        id = id,
                        kind = kind,
                        x = x,
                        y = y,
                        z = z,
                        yaw = yaw,
                        sizeScale = scale,
                        stage = stage,
                        decaySeconds = decay,
                        onRackCoord = rackCoord,
                        appearanceSeed = seed,
                    ),
                )
            } else if (tok.startsWith("R:")) {
                val p = tok.substring(2).split(',')
                if (p.size < 4) continue
                val x = p[0].toIntOrNull() ?: continue
                val y = p[1].toIntOrNull() ?: continue
                val z = p[2].toIntOrNull() ?: continue
                val cid = p[3].toIntOrNull()?.takeIf { it > 0 }
                butcherRacks[ContainerCoord(x, y, z)] = ButcherRackState(x, y, z, cid)
            }
        }
        nextCorpseId = maxId + 1
    }
}
