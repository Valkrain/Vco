package com.example.game.core

import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Homestead metalwork stations stored cleanly via BlockId.FURNACE + blockState (1..3). */
enum class MetalworkStationKind(
    val blockState: Int,
    val kitItemId: Int,
    val label: String,
    val accentHex: Long,
) {
    CHARCOAL_KILN(1, ItemId.CHARCOAL_KILN_KIT, "Charcoal Kiln", 0xFFF59E0B),
    MAKESHIFT_FORGE(2, ItemId.MAKESHIFT_FORGE_KIT, "Makeshift Forge", 0xFFFB923C),
    IRON_ANVIL(3, ItemId.IRON_ANVIL_KIT, "Iron Anvil", 0xFF94A3B8);

    companion object {
        fun fromBlockState(state: Int): MetalworkStationKind? =
            entries.firstOrNull { it.blockState == state }

        fun fromKitItem(itemId: Int): MetalworkStationKind? =
            entries.firstOrNull { it.kitItemId == itemId }
    }
}

/** Placed Charcoal Kiln, Makeshift Forge, or Iron Anvil instance. */
class MetalworkStationNode(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: MetalworkStationKind,
    var activeWoodLogs: Int = 0,
    var cookProgressSec: Float = 0f,
    var readyCharcoal: Int = 0,
    var embersGlow: Float = 0f,
) {
    val isKilnActive: Boolean get() = kind == MetalworkStationKind.CHARCOAL_KILN && activeWoodLogs > 0
}

/** Forging/smelting recipe available at a Makeshift Forge or Iron Anvil. */
data class ForgeRecipe(
    val id: String,
    val label: String,
    val outputItemId: Int,
    val outputCount: Int,
    val ingredients: List<RecipeIngredient>,
    val charcoalCost: Int,
    val requiresAnvil: Boolean,
    val fabricationXp: Int,
)

/** HUD snapshot projected for the contextual Kiln/Forge/Anvil modal card. */
data class ActiveMetalworkHud(
    val x: Int,
    val y: Int,
    val z: Int,
    val kind: MetalworkStationKind,
    val activeWoodLogs: Int,
    val cookProgressRatio: Float,
    val readyCharcoal: Int,
    val nearbyHasForge: Boolean,
    val nearbyHasAnvil: Boolean,
    val charcoalInInventory: Int,
    val woodLogsInInventory: Int,
)

/**
 * Pure Kotlin homestead charcoal kiln, smelting forge, and anvil crafting engine.
 * Persists cleanly inside the world save string as `;MW=...`.
 */
class CddaMetalworkSystem {
    companion object {
        const val COOK_SECONDS_PER_LOG = 35f
        const val CHARCOAL_PER_LOG = 4
        const val MAX_KILN_LOGS = 8
        const val STATION_PAIR_RADIUS = 5.5f

        val FORGE_RECIPES: List<ForgeRecipe> = listOf(
            ForgeRecipe(
                id = "smelt_iron_ingot",
                label = "Smelt Iron Ingot",
                outputItemId = ItemId.IRON_INGOT,
                outputCount = 1,
                ingredients = listOf(RecipeIngredient(ItemId.SCRAP_METAL, 3)),
                charcoalCost = 2,
                requiresAnvil = false,
                fabricationXp = 12,
            ),
            ForgeRecipe(
                id = "forge_broadhead_tips",
                label = "Broadhead Arrowheads (x6)",
                outputItemId = ItemId.BROADHEAD_ARROWHEAD,
                outputCount = 6,
                ingredients = listOf(RecipeIngredient(ItemId.IRON_INGOT, 1)),
                charcoalCost = 1,
                requiresAnvil = true,
                fabricationXp = 14,
            ),
            ForgeRecipe(
                id = "forge_throwing_knives",
                label = "Throwing Knives (x2)",
                outputItemId = ItemId.THROWING_KNIFE,
                outputCount = 2,
                ingredients = listOf(RecipeIngredient(ItemId.IRON_INGOT, 1), RecipeIngredient(ItemId.SCRAP_METAL, 1)),
                charcoalCost = 2,
                requiresAnvil = true,
                fabricationXp = 18,
            ),
            ForgeRecipe(
                id = "forge_steel_javelin",
                label = "Steel Javelin",
                outputItemId = ItemId.STEEL_JAVELIN,
                outputCount = 1,
                ingredients = listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.WOOD_PLANK, 1)),
                charcoalCost = 2,
                requiresAnvil = true,
                fabricationXp = 22,
            ),
            ForgeRecipe(
                id = "forge_armor_plate",
                label = "Steel Armor Plate",
                outputItemId = ItemId.STEEL_ARMOR_PLATE,
                outputCount = 1,
                ingredients = listOf(RecipeIngredient(ItemId.IRON_INGOT, 2), RecipeIngredient(ItemId.SCRAP_METAL, 2)),
                charcoalCost = 3,
                requiresAnvil = true,
                fabricationXp = 26,
            ),
            ForgeRecipe(
                id = "forge_crowbar",
                label = "Forged Crowbar",
                outputItemId = ItemId.CROWBAR,
                outputCount = 1,
                ingredients = listOf(RecipeIngredient(ItemId.IRON_INGOT, 2)),
                charcoalCost = 2,
                requiresAnvil = true,
                fabricationXp = 20,
            ),
            ForgeRecipe(
                id = "forge_steel_bolts",
                label = "Steel Crossbow Bolts (x8)",
                outputItemId = ItemId.STEEL_BOLT,
                outputCount = 8,
                ingredients = listOf(RecipeIngredient(ItemId.IRON_INGOT, 1), RecipeIngredient(ItemId.PLASTIC_SCRAP, 1)),
                charcoalCost = 1,
                requiresAnvil = true,
                fabricationXp = 16,
            ),
        )

        fun isWoodLogItem(itemId: Int): Boolean {
            val bid = itemId.toByte()
            return bid == BlockId.OAK_LOG ||
                bid == BlockId.BIRCH_LOG ||
                bid == BlockId.SPRUCE_LOG ||
                bid == BlockId.JUNGLE_LOG ||
                bid == BlockId.ACACIA_LOG ||
                bid == BlockId.DARK_OAK_LOG ||
                bid == BlockId.MANGROVE_LOG ||
                itemId == ItemId.WOOD_PLANK
        }

        fun countWoodFuel(slots: Array<InventorySlot>): Int {
            var total = 0
            for (s in slots) {
                if (!s.isEmpty && isWoodLogItem(s.itemId)) total += s.count
            }
            return total
        }

        fun deductOneWoodFuel(slots: Array<InventorySlot>): Boolean {
            for (i in slots.indices) {
                val s = slots[i]
                if (!s.isEmpty && isWoodLogItem(s.itemId)) {
                    slots[i] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                    return true
                }
            }
            return false
        }
    }

    val stations = ArrayList<MetalworkStationNode>()

    fun clear() = stations.clear()

    fun registerStation(x: Int, y: Int, z: Int, kind: MetalworkStationKind): MetalworkStationNode {
        stations.removeAll { it.x == x && it.y == y && it.z == z }
        val node = MetalworkStationNode(x, y, z, kind)
        stations.add(node)
        return node
    }

    fun unregisterStation(x: Int, y: Int, z: Int) {
        stations.removeAll { it.x == x && it.y == y && it.z == z }
    }

    fun stationAt(x: Int, y: Int, z: Int): MetalworkStationNode? =
        stations.firstOrNull { it.x == x && it.y == y && it.z == z }

    fun hasNearbyStation(x: Float, y: Float, z: Float, kind: MetalworkStationKind, radius: Float = STATION_PAIR_RADIUS): Boolean {
        val rSq = radius * radius
        for (st in stations) {
            if (st.kind != kind) continue
            val dx = (st.x + 0.5f) - x
            val dy = (st.y + 0.5f) - y
            val dz = (st.z + 0.5f) - z
            if (dx * dx + dy * dy + dz * dz <= rSq) return true
        }
        return false
    }

    fun tick(dt: Float): List<MetalworkStationNode> {
        if (dt <= 0f || stations.isEmpty()) return emptyList()
        val finished = ArrayList<MetalworkStationNode>()
        for (st in stations) {
            if (st.kind == MetalworkStationKind.CHARCOAL_KILN && st.activeWoodLogs > 0) {
                st.cookProgressSec += dt
                st.embersGlow = 0.85f
                while (st.cookProgressSec >= COOK_SECONDS_PER_LOG && st.activeWoodLogs > 0) {
                    st.cookProgressSec -= COOK_SECONDS_PER_LOG
                    st.activeWoodLogs--
                    st.readyCharcoal += CHARCOAL_PER_LOG
                    finished.add(st)
                }
                if (st.activeWoodLogs <= 0) {
                    st.cookProgressSec = 0f
                    st.embersGlow = 0.15f
                }
            } else if (st.kind == MetalworkStationKind.MAKESHIFT_FORGE && st.embersGlow > 0f) {
                st.embersGlow = (st.embersGlow - dt * 0.12f).coerceAtLeast(0f)
            }
        }
        return finished
    }

    fun loadLogIntoKiln(x: Int, y: Int, z: Int, slots: Array<InventorySlot>): Boolean {
        val st = stationAt(x, y, z) ?: return false
        if (st.kind != MetalworkStationKind.CHARCOAL_KILN) return false
        if (st.activeWoodLogs >= MAX_KILN_LOGS) return false
        if (!deductOneWoodFuel(slots)) return false
        st.activeWoodLogs++
        st.embersGlow = 0.9f
        return true
    }

    fun collectKilnCharcoal(x: Int, y: Int, z: Int, slots: Array<InventorySlot>): Int {
        val st = stationAt(x, y, z) ?: return 0
        if (st.kind != MetalworkStationKind.CHARCOAL_KILN || st.readyCharcoal <= 0) return 0
        val amount = st.readyCharcoal
        val added = InventoryOps.addItem(slots, ItemId.CHARCOAL_FUEL, amount)
        st.readyCharcoal = (amount - added).coerceAtLeast(0)
        return added
    }

    fun canCraftForgeRecipe(recipe: ForgeRecipe, station: MetalworkStationNode, slots: Array<InventorySlot>): String? {
        if (station.kind != MetalworkStationKind.MAKESHIFT_FORGE && station.kind != MetalworkStationKind.IRON_ANVIL) {
            return "Requires a Forge or Anvil."
        }
        val nearForge = hasNearbyStation(station.x + 0.5f, station.y + 0.5f, station.z + 0.5f, MetalworkStationKind.MAKESHIFT_FORGE)
        val nearAnvil = hasNearbyStation(station.x + 0.5f, station.y + 0.5f, station.z + 0.5f, MetalworkStationKind.IRON_ANVIL)
        if (!nearForge) return "Place a Makeshift Forge nearby."
        if (recipe.requiresAnvil && !nearAnvil) return "Place an Iron Anvil nearby."
        if (InventoryOps.countOf(slots, ItemId.CHARCOAL_FUEL) < recipe.charcoalCost) {
            return "Need ${recipe.charcoalCost} Hardwood Charcoal."
        }
        for (ing in recipe.ingredients) {
            if (InventoryOps.countOf(slots, ing.itemId) < ing.count) {
                return "Need ${ing.count}x ${ItemRegistry.nameOf(ing.itemId)}."
            }
        }
        return null
    }

    fun craftForgeRecipe(recipe: ForgeRecipe, station: MetalworkStationNode, slots: Array<InventorySlot>): Boolean {
        if (canCraftForgeRecipe(recipe, station, slots) != null) return false
        val toDeduct = recipe.ingredients + RecipeIngredient(ItemId.CHARCOAL_FUEL, recipe.charcoalCost)
        if (!InventoryOps.deduct(slots, toDeduct)) return false
        InventoryOps.addItem(slots, recipe.outputItemId, recipe.outputCount)
        station.embersGlow = 1.0f
        return true
    }

    /** Uses a Steel Armor Plate + Charcoal + nearby Anvil to reinforce a worn garment slot (`++`). */
    fun reinforceGarmentAtAnvil(station: MetalworkStationNode, slotIndex: Int, slots: Array<InventorySlot>): String? {
        if (slotIndex !in slots.indices) return "Invalid slot."
        val target = slots[slotIndex]
        if (target.isEmpty || !CddaClothingAndArmor.isGarment(target.itemId)) return "Select a wearable garment."
        if (CddaClothingAndArmor.isReinforced(target)) return "Already reinforced (++)."
        if (!hasNearbyStation(station.x + 0.5f, station.y + 0.5f, station.z + 0.5f, MetalworkStationKind.IRON_ANVIL)) {
            return "Requires an Iron Anvil nearby."
        }
        if (InventoryOps.countOf(slots, ItemId.STEEL_ARMOR_PLATE) < 1) return "Need 1x Steel Armor Plate."
        if (InventoryOps.countOf(slots, ItemId.CHARCOAL_FUEL) < 1) return "Need 1x Hardwood Charcoal."
        if (!InventoryOps.deduct(slots, listOf(RecipeIngredient(ItemId.STEEL_ARMOR_PLATE, 1), RecipeIngredient(ItemId.CHARCOAL_FUEL, 1)))) {
            return "Missing materials."
        }
        val upgraded = target.copy(enchant = (target.enchant and CddaClothingAndArmor.SHREDDED_BIT.inv()) or CddaClothingAndArmor.REINFORCED_BIT)
        val newMax = CddaClothingAndArmor.maxDurabilityFor(upgraded)
        slots[slotIndex] = upgraded.copy(durability = newMax)
        station.embersGlow = 1.0f
        return null
    }

    fun toHudSnapshot(station: MetalworkStationNode, slots: Array<InventorySlot>): ActiveMetalworkHud {
        val sx = station.x + 0.5f
        val sy = station.y + 0.5f
        val sz = station.z + 0.5f
        return ActiveMetalworkHud(
            x = station.x,
            y = station.y,
            z = station.z,
            kind = station.kind,
            activeWoodLogs = station.activeWoodLogs,
            cookProgressRatio = if (station.activeWoodLogs > 0) (station.cookProgressSec / COOK_SECONDS_PER_LOG).coerceIn(0f, 1f) else 0f,
            readyCharcoal = station.readyCharcoal,
            nearbyHasForge = hasNearbyStation(sx, sy, sz, MetalworkStationKind.MAKESHIFT_FORGE),
            nearbyHasAnvil = hasNearbyStation(sx, sy, sz, MetalworkStationKind.IRON_ANVIL),
            charcoalInInventory = InventoryOps.countOf(slots, ItemId.CHARCOAL_FUEL),
            woodLogsInInventory = countWoodFuel(slots),
        )
    }

    fun encode(): String {
        if (stations.isEmpty()) return ""
        return buildString {
            append("M1")
            for (st in stations.take(48)) {
                append('|')
                append(st.x).append(',')
                append(st.y).append(',')
                append(st.z).append(',')
                append(st.kind.blockState).append(',')
                append(st.activeWoodLogs).append(',')
                append(st.cookProgressSec.roundToInt()).append(',')
                append(st.readyCharcoal)
            }
        }
    }

    fun decode(raw: String?) {
        stations.clear()
        if (raw.isNullOrBlank()) return
        val tokens = raw.split('|')
        if (tokens.isEmpty() || tokens[0] != "M1") return
        for (i in 1 until tokens.size) {
            val p = tokens[i].split(',')
            if (p.size < 7) continue
            val x = p[0].toIntOrNull() ?: continue
            val y = p[1].toIntOrNull() ?: continue
            val z = p[2].toIntOrNull() ?: continue
            val kind = MetalworkStationKind.fromBlockState(p[3].toIntOrNull() ?: 0) ?: continue
            val logs = (p[4].toIntOrNull() ?: 0).coerceIn(0, MAX_KILN_LOGS)
            val prog = (p[5].toFloatOrNull() ?: 0f).coerceIn(0f, COOK_SECONDS_PER_LOG)
            val coal = (p[6].toIntOrNull() ?: 0).coerceAtLeast(0)
            stations.add(
                MetalworkStationNode(
                    x = x, y = y, z = z, kind = kind,
                    activeWoodLogs = logs, cookProgressSec = prog, readyCharcoal = coal,
                    embersGlow = if (logs > 0) 0.8f else 0f,
                ),
            )
        }
    }
}
