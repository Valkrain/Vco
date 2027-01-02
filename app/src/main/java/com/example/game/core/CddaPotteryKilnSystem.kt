package com.example.game.core

import kotlin.math.roundToInt

/**
 * Tier 3 Wave 2B: Pottery & clay metallurgy kiln firing cycle.
 * Unfired clay pieces fire over realistic elapsed world time inside a fuel-fed Clay Kiln.
 */
enum class PotteryRecipeKind(
    val unfiredItemId: Int,
    val firedItemId: Int,
    val label: String,
    val cycleSeconds: Float,
) {
    JAR(ItemId.UNFIRED_CLAY_JAR, ItemId.CLAY_JAR, "Clay Jar", 4_200f),
    BOWL(ItemId.UNFIRED_CLAY_BOWL, ItemId.CLAY_BOWL, "Clay Bowl", 3_600f),
    CRUCIBLE(ItemId.UNFIRED_CRUCIBLE, ItemId.CLAY_CRUCIBLE, "Clay Crucible", 5_400f),
    INGOT_MOLD(ItemId.UNFIRED_INGOT_MOLD, ItemId.CLAY_INGOT_MOLD, "Ingot Mold", 5_400f);

    companion object {
        fun fromUnfiredItemId(itemId: Int): PotteryRecipeKind? = entries.firstOrNull { it.unfiredItemId == itemId }
        fun fromName(name: String): PotteryRecipeKind? = entries.firstOrNull { it.name == name }
    }
}

data class PotteryKilnRecord(
    val x: Int,
    val y: Int,
    val z: Int,
    var activeRecipe: PotteryRecipeKind? = null,
    var loadedCount: Int = 0,
    var fuelSeconds: Float = 0f,
    var usesCharcoalBoost: Boolean = false,
    var elapsedSec: Float = 0f,
    var readyItemId: Int = 0,
    var readyCount: Int = 0,
) {
    val coord: ContainerCoord get() = ContainerCoord(x, y, z)
    val isFiring: Boolean get() = activeRecipe != null && loadedCount > 0 && fuelSeconds > 0f
    val effectiveCycleSec: Float
        get() = (activeRecipe?.cycleSeconds ?: 4_200f) * (if (usesCharcoalBoost) 0.70f else 1.0f)
    val progressPercent: Int
        get() = if (activeRecipe == null) 0 else ((elapsedSec / effectiveCycleSec) * 100f).toInt().coerceIn(0, 100)
    val remainingMinutes: Int
        get() = if (activeRecipe == null) 0 else (((effectiveCycleSec - elapsedSec).coerceAtLeast(0f)) / 60f).roundToInt()
}

data class PotteryKilnHudState(
    val x: Int,
    val y: Int,
    val z: Int,
    val recipeLabel: String,
    val loadedCount: Int,
    val fuelMinutes: Int,
    val isFiring: Boolean,
    val usesCharcoalBoost: Boolean,
    val progressPercent: Int,
    val remainingMinutes: Int,
    val readyItemLabel: String,
    val readyCount: Int,
)

class CddaPotteryKilnManager {
    private val kilns = LinkedHashMap<ContainerCoord, PotteryKilnRecord>()

    fun clear() = kilns.clear()

    fun placeKiln(x: Int, y: Int, z: Int) {
        kilns[ContainerCoord(x, y, z)] = PotteryKilnRecord(x, y, z)
    }

    fun removeAt(x: Int, y: Int, z: Int): PotteryKilnRecord? = kilns.remove(ContainerCoord(x, y, z))

    fun kilnAt(x: Int, y: Int, z: Int): PotteryKilnRecord? = kilns[ContainerCoord(x, y, z)]

    fun loadPiece(x: Int, y: Int, z: Int, recipe: PotteryRecipeKind): Boolean {
        val k = kilns[ContainerCoord(x, y, z)] ?: return false
        if (k.readyCount > 0 && k.readyItemId != recipe.firedItemId) return false
        if (k.activeRecipe != null && k.activeRecipe != recipe && k.loadedCount > 0) return false
        if (k.loadedCount >= MAX_BATCH) return false
        k.activeRecipe = recipe
        k.loadedCount += 1
        return true
    }

    fun addFuel(x: Int, y: Int, z: Int, seconds: Float, isCharcoal: Boolean): Boolean {
        val k = kilns[ContainerCoord(x, y, z)] ?: return false
        if (seconds <= 0f) return false
        k.fuelSeconds = (k.fuelSeconds + seconds).coerceAtMost(MAX_FUEL_SECONDS)
        if (isCharcoal) k.usesCharcoalBoost = true
        return true
    }

    fun collectFired(x: Int, y: Int, z: Int): Pair<Int, Int>? {
        val k = kilns[ContainerCoord(x, y, z)] ?: return null
        if (k.readyCount <= 0 || k.readyItemId <= 0) return null
        val out = k.readyItemId to k.readyCount
        k.readyCount = 0
        k.readyItemId = 0
        return out
    }

    /** Advances all fueled clay kilns over realistic elapsed world time (including sleep/time-skip). */
    fun advanceTime(seconds: Float): Int {
        if (seconds <= 0f || kilns.isEmpty()) return 0
        var firedCount = 0
        for (k in kilns.values) {
            if (!k.isFiring) continue
            val burn = minOf(seconds, k.fuelSeconds)
            k.fuelSeconds = (k.fuelSeconds - burn).coerceAtLeast(0f)
            k.elapsedSec += burn
            val rec = k.activeRecipe ?: continue
            val cycle = k.effectiveCycleSec
            while (k.loadedCount > 0 && k.elapsedSec >= cycle) {
                k.elapsedSec -= cycle
                k.loadedCount -= 1
                k.readyItemId = rec.firedItemId
                k.readyCount += 1
                firedCount++
            }
            if (k.loadedCount == 0) {
                k.activeRecipe = null
                k.elapsedSec = 0f
                k.usesCharcoalBoost = false
            }
        }
        return firedCount
    }

    fun toHudState(k: PotteryKilnRecord): PotteryKilnHudState = PotteryKilnHudState(
        x = k.x,
        y = k.y,
        z = k.z,
        recipeLabel = k.activeRecipe?.label ?: "Empty",
        loadedCount = k.loadedCount,
        fuelMinutes = (k.fuelSeconds / 60f).roundToInt(),
        isFiring = k.isFiring,
        usesCharcoalBoost = k.usesCharcoalBoost,
        progressPercent = k.progressPercent,
        remainingMinutes = k.remainingMinutes,
        readyItemLabel = if (k.readyItemId > 0) ItemRegistry.get(k.readyItemId)?.name ?: "Ceramic" else "",
        readyCount = k.readyCount,
    )

    fun serialize(): String = kilns.values.joinToString(",") { k ->
        val recName = k.activeRecipe?.name ?: "NONE"
        "${k.x}:${k.y}:${k.z}:$recName:${k.loadedCount}:${k.fuelSeconds.roundToInt()}:${if (k.usesCharcoalBoost) 1 else 0}:${k.elapsedSec.roundToInt()}:${k.readyItemId}:${k.readyCount}"
    }

    fun deserialize(raw: String?) {
        clear()
        if (raw.isNullOrBlank()) return
        for (entry in raw.split(',')) {
            val t = entry.split(':')
            if (t.size < 10) continue
            val x = t[0].toIntOrNull() ?: continue
            val y = t[1].toIntOrNull() ?: continue
            val z = t[2].toIntOrNull() ?: continue
            val rec = if (t[3] == "NONE") null else PotteryRecipeKind.fromName(t[3])
            kilns[ContainerCoord(x, y, z)] = PotteryKilnRecord(
                x = x,
                y = y,
                z = z,
                activeRecipe = rec,
                loadedCount = t[4].toIntOrNull() ?: 0,
                fuelSeconds = (t[5].toIntOrNull() ?: 0).toFloat(),
                usesCharcoalBoost = t[6] == "1",
                elapsedSec = (t[7].toIntOrNull() ?: 0).toFloat(),
                readyItemId = t[8].toIntOrNull() ?: 0,
                readyCount = t[9].toIntOrNull() ?: 0,
            )
        }
    }

    companion object {
        const val MAX_BATCH = 4
        const val MAX_FUEL_SECONDS = 28_800f // 8 in-game hours
        fun hasCrucibleBonus(slots: List<InventorySlot>): Boolean =
            slots.any { it.itemId == ItemId.CLAY_CRUCIBLE && it.count > 0 }
    }
}
