package com.example.game.core

import kotlin.random.Random

/**
 * District-aware loot tables for CDDA urban containers (Supply Crate, Metal Locker, Store Shelf, Tool Bin).
 * Strictly returns CDDA-scoped items only — zero fantasy/Skyblock items can ever roll here.
 */
object CddaLootTables {
    data class Drop(val itemId: Int, val count: Int)

    private data class PoolEntry(val itemId: Int, val min: Int, val max: Int, val weight: Int)

    fun rollLoot(containerBlockId: Byte, district: UrbanDistrict, rng: Random): List<Drop> {
        val pool = poolFor(containerBlockId, district)
        val rollCount = when (containerBlockId) {
            BlockId.SUPPLY_CRATE -> 3
            BlockId.STORE_SHELF -> 3
            else -> 2
        }
        val totalWeight = pool.sumOf { it.weight }.coerceAtLeast(1)
        val out = ArrayList<Drop>(rollCount)
        repeat(rollCount) {
            var pick = rng.nextInt(totalWeight)
            var chosen = pool.first()
            for (entry in pool) {
                pick -= entry.weight
                if (pick < 0) {
                    chosen = entry
                    break
                }
            }
            val qty = if (chosen.max > chosen.min) rng.nextInt(chosen.min, chosen.max + 1) else chosen.min
            out.add(Drop(chosen.itemId, qty))
        }
        return out
    }

    private fun poolFor(containerBlockId: Byte, district: UrbanDistrict): List<PoolEntry> = when (containerBlockId) {
        BlockId.TOOL_BIN -> listOf(
            PoolEntry(ItemId.SCRAP_METAL, 2, 5, 22),
            PoolEntry(ItemId.NAILS, 4, 10, 20),
            PoolEntry(ItemId.COPPER_WIRE, 2, 4, 16),
            PoolEntry(ItemId.DUCT_TAPE, 1, 2, 14),
            PoolEntry(ItemId.BATTERY, 1, 2, 12),
            PoolEntry(ItemId.RUBBER, 1, 3, 12),
            PoolEntry(ItemId.CROWBAR, 1, 1, 4),
        )
        BlockId.STORE_SHELF -> listOf(
            PoolEntry(ItemId.CANNED_FOOD, 1, 3, 24),
            PoolEntry(ItemId.WATER_BOTTLE, 1, 3, 22),
            PoolEntry(ItemId.BANDAGE, 1, 2, 14),
            PoolEntry(ItemId.PLASTIC_SCRAP, 2, 4, 14),
            PoolEntry(ItemId.EMPTY_CAN, 1, 3, 12),
            PoolEntry(ItemId.BATTERY, 1, 2, 8),
            PoolEntry(ItemId.MEDKIT, 1, 1, 6),
        )
        BlockId.METAL_LOCKER -> listOf(
            PoolEntry(ItemId.AMMO_9MM, 6, 14, 18),
            PoolEntry(ItemId.SHOTGUN_SHELLS, 3, 8, 14),
            PoolEntry(ItemId.RIFLE_ROUNDS, 4, 10, 12),
            PoolEntry(ItemId.CLOTH_RAG, 2, 5, 16),
            PoolEntry(ItemId.BANDAGE, 1, 2, 14),
            PoolEntry(ItemId.CASING_POWDER, 2, 4, 12),
            PoolEntry(ItemId.FLASHLIGHT, 1, 1, 6),
            PoolEntry(ItemId.FRAG_GRENADE, 1, 2, 8),
        )
        else -> when (district) {
            UrbanDistrict.INDUSTRIAL -> listOf(
                PoolEntry(ItemId.SCRAP_METAL, 2, 6, 22),
                PoolEntry(ItemId.COPPER_WIRE, 2, 5, 16),
                PoolEntry(ItemId.RUBBER, 2, 4, 14),
                PoolEntry(ItemId.NAILS, 5, 12, 16),
                PoolEntry(ItemId.BATTERY, 1, 2, 14),
                PoolEntry(ItemId.DUCT_TAPE, 1, 2, 12),
                PoolEntry(ItemId.CASING_POWDER, 2, 4, 6),
            )
            UrbanDistrict.COMMERCIAL -> listOf(
                PoolEntry(ItemId.CANNED_FOOD, 1, 3, 20),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 20),
                PoolEntry(ItemId.PLASTIC_SCRAP, 2, 4, 16),
                PoolEntry(ItemId.GLASS_SHARD, 1, 3, 12),
                PoolEntry(ItemId.BANDAGE, 1, 2, 14),
                PoolEntry(ItemId.EMPTY_CAN, 1, 3, 10),
                PoolEntry(ItemId.AMMO_9MM, 4, 10, 8),
            )
            UrbanDistrict.RESIDENTIAL -> listOf(
                PoolEntry(ItemId.CLOTH_RAG, 2, 5, 22),
                PoolEntry(ItemId.WOOD_PLANK, 2, 5, 18),
                PoolEntry(ItemId.CANNED_FOOD, 1, 2, 16),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 2, 16),
                PoolEntry(ItemId.BANDAGE, 1, 2, 14),
                PoolEntry(ItemId.DUCT_TAPE, 1, 2, 8),
                PoolEntry(ItemId.NAILS, 3, 8, 6),
            )
            UrbanDistrict.SOCIAL -> listOf(
                PoolEntry(ItemId.WOOD_PLANK, 2, 5, 20),
                PoolEntry(ItemId.CLOTH_RAG, 2, 4, 18),
                PoolEntry(ItemId.WATER_BOTTLE, 1, 3, 18),
                PoolEntry(ItemId.CANNED_FOOD, 1, 2, 14),
                PoolEntry(ItemId.EMPTY_CAN, 1, 3, 14),
                PoolEntry(ItemId.BANDAGE, 1, 2, 10),
                PoolEntry(ItemId.MEDKIT, 1, 1, 6),
            )
            UrbanDistrict.DERELICT -> listOf(
                PoolEntry(ItemId.SCRAP_METAL, 2, 5, 20),
                PoolEntry(ItemId.GLASS_SHARD, 2, 4, 14),
                PoolEntry(ItemId.CASING_POWDER, 2, 5, 14),
                PoolEntry(ItemId.AMMO_9MM, 5, 12, 14),
                PoolEntry(ItemId.SHOTGUN_SHELLS, 3, 7, 12),
                PoolEntry(ItemId.WOOD_PLANK, 2, 4, 12),
                PoolEntry(ItemId.FRAG_GRENADE, 1, 1, 6),
                PoolEntry(ItemId.MEDKIT, 1, 1, 8),
            )
        }
    }
}
