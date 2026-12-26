package com.example.game.render

import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.core.TileId

/**
 * Sculpted multi-part 3D voxel meshes for Time Freeze & CDDA scavenger items using
 * the dedicated painted cel-shaded material tiles (MAT_WORN_STEEL, MAT_OLIVE_DRAB,
 * MAT_BRASS, MAT_CRIMSON_LACQUER, MAT_TURNED_WOOD, MAT_EMERALD_SHEEN, SWATCH_WHITE).
 */
internal object ScavengerItemMeshes {
    fun isScavengerItem(id: Int): Boolean =
        id in ItemId.PISTOL..ItemId.CASING_POWDER ||
            id == ItemId.COMBAT_KNIFE ||
            id == ItemId.SPEAR ||
            id == ItemId.SMG ||
            id == ItemId.GRENADE_LAUNCHER ||
            id == ItemId.GRENADE_40MM ||
            id == ItemId.SPLINT ||
            id == ItemId.MAKESHIFT_SPLINT ||
            id == ItemId.PAINKILLERS ||
            id == ItemId.ANTIBIOTICS ||
            id == ItemId.ANTISEPTIC_VIAL ||
            id == ItemId.TRAUMA_KIT ||
            id == ItemId.HERBAL_POULTICE ||
            id == ItemId.MURKY_WATER ||
            id == ItemId.HERBAL_TEA ||
            id == ItemId.REINFORCED_CROWBAR ||
            id == ItemId.WRENCH ||
            id == ItemId.WELDING_TORCH ||
            id == ItemId.SIGNAL_RADIO ||
            id == ItemId.CAMP_FLARE ||
            id == ItemId.REPAIR_KIT ||
            id == ItemId.SEWING_KIT ||
            id == ItemId.LOCKPICK_KIT ||
            id == ItemId.IMPROVISED_LOCKPICK ||
            id == ItemId.STONE_KNIFE ||
            id == ItemId.PRIMITIVE_PRYBAR ||
            id == ItemId.STONE_HAMMER

    fun isFirearm(id: Int): Boolean =
        id == ItemId.PISTOL || id == ItemId.SMG || id == ItemId.SHOTGUN || id == ItemId.RIFLE || id == ItemId.GRENADE_LAUNCHER

    private fun box(b: DynamicVoxelBatch, cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, tile: Int, em: Float = 0f) {
        b.addBox(cx, cy, cz, sx, sy, sz, tile, tile, tile, emissive = em)
    }

    private fun rbox(
        b: DynamicVoxelBatch,
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        rx: Float, ry: Float, rz: Float,
        tile: Int, em: Float = 0f,
    ) {
        b.addTransformedBox(cx, cy, cz, sx, sy, sz, rx, ry, rz, tile, emissive = em)
    }

    fun draw(b: DynamicVoxelBatch, def: ItemDef, enchantGlow: Float, flashlightOn: Boolean = false) {
        val steel = TileId.MAT_WORN_STEEL
        val olive = TileId.MAT_OLIVE_DRAB
        val brass = TileId.MAT_BRASS
        val crimson = TileId.MAT_CRIMSON_LACQUER
        val ivory = TileId.SWATCH_WHITE
        val em = maxOf(enchantGlow, 0.08f)

        when (def.id) {
            ItemId.PISTOL -> {
                // Olive grip angled slightly toward the viewer
                rbox(b, 0f, -0.10f, 0.06f, 0.075f, 0.22f, 0.10f, 16f, 0f, 0f, olive)
                // Trigger guard & brass trigger
                box(b, 0f, -0.05f, -0.03f, 0.042f, 0.08f, 0.095f, steel)
                box(b, 0f, -0.03f, -0.02f, 0.024f, 0.055f, 0.025f, brass)
                // Heavy gunmetal slide & barrel
                box(b, 0f, 0.06f, -0.11f, 0.092f, 0.105f, 0.42f, steel, em)
                box(b, 0f, 0.085f, -0.07f, 0.096f, 0.042f, 0.11f, brass, em)
                // Barrel tip & sights
                box(b, 0f, 0.055f, -0.34f, 0.058f, 0.058f, 0.07f, brass)
                box(b, 0f, 0.125f, -0.28f, 0.026f, 0.032f, 0.028f, brass, 0.2f)
                box(b, 0f, 0.125f, 0.07f, 0.064f, 0.028f, 0.026f, steel)
            }
            ItemId.SHOTGUN -> {
                // Olive stock behind receiver
                rbox(b, 0f, -0.07f, 0.22f, 0.085f, 0.14f, 0.28f, -12f, 0f, 0f, olive)
                box(b, 0f, -0.10f, 0.36f, 0.09f, 0.16f, 0.035f, brass)
                // Steel receiver + twin barrel + under-tube
                box(b, 0f, 0.03f, -0.02f, 0.105f, 0.12f, 0.28f, steel, em)
                box(b, 0f, 0.035f, -0.03f, 0.11f, 0.045f, 0.09f, brass, em)
                box(b, 0f, 0.065f, -0.38f, 0.062f, 0.062f, 0.56f, steel, em)
                box(b, 0f, -0.01f, -0.32f, 0.052f, 0.052f, 0.44f, steel)
                // Olive ribbed pump forend + brass barrel clamp & bead sight
                box(b, 0f, -0.01f, -0.30f, 0.098f, 0.088f, 0.22f, olive)
                box(b, 0f, 0.028f, -0.50f, 0.078f, 0.11f, 0.04f, brass)
                box(b, 0f, 0.11f, -0.63f, 0.026f, 0.03f, 0.026f, brass, 0.25f)
            }
            ItemId.RIFLE -> {
                // Olive buttstock & grip
                rbox(b, 0f, -0.04f, 0.24f, 0.078f, 0.14f, 0.26f, -8f, 0f, 0f, olive)
                rbox(b, 0f, -0.11f, 0.07f, 0.065f, 0.16f, 0.085f, 16f, 0f, 0f, olive)
                // Steel receiver & curved brass magazine
                box(b, 0f, 0.04f, -0.06f, 0.094f, 0.11f, 0.34f, steel, em)
                rbox(b, 0f, -0.10f, -0.11f, 0.058f, 0.18f, 0.095f, -14f, 0f, 0f, brass)
                // Long olive handguard + slim barrel + brass muzzle brake
                box(b, 0f, 0.035f, -0.33f, 0.086f, 0.088f, 0.26f, olive)
                box(b, 0f, 0.05f, -0.56f, 0.044f, 0.044f, 0.36f, steel, em)
                box(b, 0f, 0.05f, -0.75f, 0.064f, 0.064f, 0.085f, brass)
                // Scope mount & cyan glass lens
                box(b, 0f, 0.125f, -0.04f, 0.068f, 0.058f, 0.26f, steel)
                box(b, 0f, 0.105f, -0.09f, 0.075f, 0.042f, 0.035f, brass)
                box(b, 0f, 0.105f, 0.02f, 0.075f, 0.042f, 0.035f, brass)
                box(b, 0f, 0.125f, -0.175f, 0.052f, 0.045f, 0.018f, TileId.SWATCH_TIDE, 0.65f)
            }
            ItemId.CROWBAR -> {
                // Iconic red-enamel shaft + steel chisel base + curved shepherd hook
                box(b, 0f, -0.06f, 0f, 0.058f, 0.56f, 0.058f, crimson, em * 0.5f)
                rbox(b, 0f, -0.36f, -0.03f, 0.072f, 0.11f, 0.042f, -26f, 0f, 0f, steel, em)
                rbox(b, 0f, 0.24f, -0.05f, 0.062f, 0.12f, 0.058f, 34f, 0f, 0f, steel, em)
                rbox(b, 0f, 0.30f, -0.13f, 0.062f, 0.058f, 0.11f, 12f, 0f, 0f, steel, em)
                rbox(b, 0f, 0.24f, -0.20f, 0.068f, 0.09f, 0.042f, -28f, 0f, 0f, steel, em)
            }
            ItemId.FLASHLIGHT -> {
                val lensEm = if (flashlightOn) 1.0f else 0.22f
                val lensTile = if (flashlightOn) TileId.SWATCH_WHITE else TileId.SWATCH_GOLD
                // Olive grip tube + steel head + brass switch & tail ring
                rbox(b, 0f, -0.02f, 0.12f, 0.098f, 0.098f, 0.34f, 0f, 0f, 0f, olive)
                box(b, 0f, -0.02f, 0.30f, 0.106f, 0.106f, 0.042f, brass)
                box(b, 0f, 0.042f, 0.06f, 0.048f, 0.034f, 0.058f, brass, if (flashlightOn) 0.55f else 0.1f)
                box(b, 0f, -0.02f, -0.10f, 0.145f, 0.145f, 0.14f, steel, em)
                box(b, 0f, -0.02f, -0.175f, 0.115f, 0.115f, 0.025f, lensTile, lensEm)
            }
            ItemId.FRAG_GRENADE -> {
                box(b, 0f, -0.02f, 0f, 0.19f, 0.23f, 0.19f, olive)
                box(b, 0f, -0.02f, 0f, 0.205f, 0.045f, 0.205f, steel)
                box(b, 0f, 0.12f, 0f, 0.11f, 0.08f, 0.11f, brass)
                rbox(b, 0.095f, 0.05f, 0f, 0.032f, 0.20f, 0.055f, 0f, 0f, -14f, steel)
                box(b, -0.085f, 0.13f, 0f, 0.065f, 0.065f, 0.025f, steel)
            }
            ItemId.AMMO_9MM, ItemId.RIFLE_ROUNDS -> {
                val body = if (def.id == ItemId.RIFLE_ROUNDS) steel else olive
                box(b, 0f, -0.03f, 0f, 0.26f, 0.19f, 0.18f, body)
                box(b, 0f, 0.06f, 0f, 0.275f, 0.06f, 0.195f, brass)
                box(b, 0f, 0.02f, 0.098f, 0.07f, 0.055f, 0.02f, brass)
                // Standing sample rounds peeking off the top edge
                box(b, -0.07f, 0.12f, -0.03f, 0.042f, 0.09f, 0.042f, brass)
                box(b, 0f, 0.12f, -0.03f, 0.042f, 0.09f, 0.042f, brass)
            }
            ItemId.SHOTGUN_SHELLS -> {
                for (dx in floatArrayOf(-0.075f, 0f, 0.075f)) {
                    box(b, dx, 0.02f, 0f, 0.058f, 0.16f, 0.058f, crimson)
                    box(b, dx, -0.08f, 0f, 0.064f, 0.065f, 0.064f, brass)
                }
            }
            ItemId.BANDAGE -> {
                box(b, 0f, 0f, 0f, 0.22f, 0.14f, 0.14f, ivory)
                box(b, 0f, 0f, 0f, 0.07f, 0.152f, 0.152f, crimson)
            }
            ItemId.MEDKIT -> {
                box(b, 0f, -0.01f, 0f, 0.30f, 0.22f, 0.13f, ivory)
                box(b, 0f, 0.13f, 0f, 0.12f, 0.06f, 0.04f, steel)
                box(b, -0.09f, 0.105f, 0f, 0.048f, 0.04f, 0.14f, brass)
                box(b, 0.09f, 0.105f, 0f, 0.048f, 0.04f, 0.14f, brass)
                box(b, 0f, -0.01f, 0.068f, 0.048f, 0.125f, 0.016f, crimson)
                box(b, 0f, -0.01f, 0.068f, 0.125f, 0.048f, 0.016f, crimson)
            }
            ItemId.CANNED_FOOD -> {
                box(b, 0f, 0f, 0f, 0.20f, 0.24f, 0.20f, steel)
                box(b, 0f, 0f, 0f, 0.21f, 0.14f, 0.21f, olive)
                box(b, 0f, 0f, 0.108f, 0.12f, 0.055f, 0.016f, brass)
            }
            ItemId.WATER_BOTTLE -> {
                box(b, 0f, -0.02f, 0f, 0.16f, 0.28f, 0.16f, TileId.SWATCH_TIDE)
                box(b, 0f, -0.02f, 0f, 0.17f, 0.06f, 0.17f, olive)
                box(b, 0f, 0.14f, 0f, 0.088f, 0.06f, 0.088f, olive)
            }
            ItemId.SCRAP_METAL -> {
                rbox(b, -0.03f, 0f, 0.01f, 0.26f, 0.065f, 0.18f, 8f, 18f, -12f, steel)
                rbox(b, 0.05f, 0.05f, -0.02f, 0.22f, 0.055f, 0.15f, -10f, -12f, 14f, steel)
                box(b, 0.04f, 0.085f, 0.02f, 0.075f, 0.035f, 0.12f, brass)
            }
            ItemId.DUCT_TAPE -> {
                box(b, 0f, -0.02f, 0f, 0.24f, 0.13f, 0.24f, TileId.MAT_FORGED_IRON)
                box(b, 0f, -0.02f, 0f, 0.11f, 0.14f, 0.11f, TileId.MAT_TURNED_WOOD)
                rbox(b, 0.16f, -0.05f, 0.08f, 0.16f, 0.12f, 0.025f, 0f, -25f, 0f, TileId.MAT_FORGED_IRON)
            }
            ItemId.BATTERY -> {
                box(b, 0f, -0.02f, 0f, 0.16f, 0.25f, 0.16f, olive)
                box(b, 0f, 0.08f, 0f, 0.168f, 0.06f, 0.168f, brass)
                box(b, 0f, -0.12f, 0f, 0.168f, 0.05f, 0.168f, steel)
                box(b, 0f, 0.14f, 0f, 0.08f, 0.05f, 0.08f, brass)
            }
            ItemId.WOOD_PLANK -> {
                rbox(b, 0f, 0f, 0f, 0.34f, 0.065f, 0.18f, 6f, 12f, -10f, TileId.MAT_TURNED_WOOD)
                rbox(b, 0.02f, 0.055f, 0.02f, 0.30f, 0.055f, 0.14f, -4f, -8f, 6f, TileId.MAT_TURNED_WOOD)
            }
            ItemId.PLASTIC_SCRAP -> {
                rbox(b, 0f, 0f, 0f, 0.26f, 0.06f, 0.20f, 10f, -16f, 8f, TileId.SWATCH_TIDE)
                box(b, -0.05f, 0.04f, 0.02f, 0.12f, 0.04f, 0.10f, steel)
            }
            ItemId.CLOTH_RAG -> {
                box(b, 0f, -0.01f, 0f, 0.24f, 0.08f, 0.20f, ivory)
                box(b, 0.02f, 0.03f, -0.02f, 0.18f, 0.05f, 0.15f, TileId.MAT_WOVEN_BURLAP)
            }
            ItemId.GLASS_SHARD -> {
                rbox(b, 0f, 0.02f, 0f, 0.14f, 0.26f, 0.032f, 0f, 12f, 18f, TileId.SWATCH_TIDE, 0.35f)
            }
            ItemId.RUBBER -> {
                rbox(b, 0f, 0f, 0f, 0.28f, 0.09f, 0.16f, 8f, 0f, -10f, TileId.MAT_FORGED_IRON)
            }
            ItemId.COPPER_WIRE -> {
                box(b, 0f, 0f, 0f, 0.22f, 0.10f, 0.22f, TileId.MAT_BRUSHED_COPPER)
                box(b, 0f, 0.02f, 0f, 0.11f, 0.11f, 0.11f, olive)
            }
            ItemId.NAILS -> {
                for (dx in floatArrayOf(-0.06f, 0f, 0.06f)) {
                    rbox(b, dx, 0f, 0f, 0.03f, 0.22f, 0.03f, 8f, 0f, dx * 80f, steel)
                    box(b, dx, 0.11f, 0f, 0.06f, 0.025f, 0.06f, steel)
                }
            }
            ItemId.EMPTY_CAN -> {
                box(b, 0f, 0f, 0f, 0.18f, 0.22f, 0.18f, steel)
                box(b, 0f, 0.115f, 0f, 0.14f, 0.025f, 0.14f, TileId.MAT_FORGED_IRON)
            }
            ItemId.CASING_POWDER -> {
                box(b, 0f, -0.02f, 0f, 0.20f, 0.24f, 0.16f, olive)
                box(b, 0f, 0f, 0.088f, 0.14f, 0.09f, 0.016f, brass)
                box(b, 0f, 0.13f, 0f, 0.09f, 0.06f, 0.09f, brass)
            }
            ItemId.COMBAT_KNIFE -> {
                // Olive grip + brass guard + clipped steel combat blade
                box(b, 0f, -0.16f, 0f, 0.068f, 0.20f, 0.072f, olive)
                box(b, 0f, -0.27f, 0f, 0.078f, 0.038f, 0.082f, brass)
                box(b, 0f, -0.045f, 0f, 0.056f, 0.034f, 0.16f, brass)
                box(b, 0f, 0.16f, -0.01f, 0.024f, 0.36f, 0.078f, steel, em)
                rbox(b, 0f, 0.35f, 0.004f, 0.022f, 0.10f, 0.056f, -22f, 0f, 0f, steel, em)
            }
            ItemId.SPEAR -> {
                // Long turned-wood shaft + cordage collar + steel leaf blade
                box(b, 0f, -0.12f, 0f, 0.048f, 0.78f, 0.048f, TileId.MAT_TURNED_WOOD)
                box(b, 0f, 0.27f, 0f, 0.068f, 0.055f, 0.068f, brass)
                box(b, 0f, 0.42f, 0f, 0.026f, 0.24f, 0.096f, steel, em)
                rbox(b, 0f, 0.54f, 0f, 0.022f, 0.11f, 0.062f, 0f, 0f, 0f, steel, em)
            }
            ItemId.SMG -> {
                // Compact folding stock + steel receiver + vertical brass mag + stubby barrel
                box(b, 0f, 0.04f, 0.22f, 0.048f, 0.062f, 0.22f, steel)
                box(b, 0f, -0.02f, 0.33f, 0.054f, 0.14f, 0.032f, steel)
                rbox(b, 0f, -0.09f, 0.08f, 0.066f, 0.18f, 0.088f, 16f, 0f, 0f, olive)
                box(b, 0f, 0.045f, -0.06f, 0.102f, 0.12f, 0.34f, steel, em)
                box(b, 0f, 0.06f, -0.06f, 0.108f, 0.042f, 0.095f, brass, em)
                // Long 9mm vertical magazine
                box(b, 0f, -0.12f, -0.14f, 0.058f, 0.22f, 0.082f, brass)
                // Perforated shroud & muzzle
                box(b, 0f, 0.048f, -0.32f, 0.072f, 0.072f, 0.18f, steel, em)
                box(b, 0f, 0.048f, -0.43f, 0.052f, 0.052f, 0.055f, brass)
                box(b, 0f, 0.125f, -0.26f, 0.028f, 0.038f, 0.028f, brass, 0.25f)
            }
            ItemId.GRENADE_LAUNCHER -> {
                // Olive buttstock + brass rotary drum + wide 40mm barrel
                rbox(b, 0f, -0.05f, 0.26f, 0.088f, 0.15f, 0.28f, -10f, 0f, 0f, olive)
                rbox(b, 0f, -0.11f, 0.08f, 0.068f, 0.18f, 0.092f, 16f, 0f, 0f, steel)
                // Rotary cylinder
                box(b, 0f, 0.03f, -0.08f, 0.19f, 0.19f, 0.20f, brass, em)
                box(b, 0f, 0.03f, -0.08f, 0.20f, 0.05f, 0.12f, steel)
                // Stubby wide barrel + orange ordnance ring + foregrip
                box(b, 0f, 0.05f, -0.34f, 0.115f, 0.115f, 0.34f, olive, em)
                box(b, 0f, 0.05f, -0.42f, 0.122f, 0.122f, 0.04f, TileId.SWATCH_GOLD, 0.35f)
                box(b, 0f, 0.05f, -0.52f, 0.125f, 0.125f, 0.04f, brass)
                box(b, 0f, -0.08f, -0.30f, 0.062f, 0.16f, 0.072f, olive)
            }
            ItemId.GRENADE_40MM -> {
                box(b, 0f, -0.06f, 0f, 0.16f, 0.18f, 0.16f, brass)
                box(b, 0f, 0.05f, 0f, 0.15f, 0.06f, 0.15f, olive)
                box(b, 0f, 0.14f, 0f, 0.13f, 0.11f, 0.13f, TileId.SWATCH_GOLD, 0.30f)
                box(b, 0f, -0.155f, 0f, 0.175f, 0.025f, 0.175f, brass)
            }
            ItemId.SPLINT -> {
                // Molded orthopedic brace: twin steel rails + padded ivory cuff & crimson straps
                box(b, -0.095f, 0f, 0f, 0.042f, 0.36f, 0.052f, steel)
                box(b, 0.095f, 0f, 0f, 0.042f, 0.36f, 0.052f, steel)
                box(b, 0f, 0f, 0f, 0.17f, 0.30f, 0.085f, ivory)
                box(b, 0f, 0.09f, 0f, 0.225f, 0.045f, 0.098f, crimson)
                box(b, 0f, -0.09f, 0f, 0.225f, 0.045f, 0.098f, crimson)
            }
            ItemId.MAKESHIFT_SPLINT -> {
                // Lashed wooden slats wrapped with burlap cloth ties
                rbox(b, -0.07f, 0f, 0f, 0.065f, 0.36f, 0.042f, 0f, 0f, 4f, TileId.MAT_TURNED_WOOD)
                rbox(b, 0.07f, 0.01f, 0f, 0.065f, 0.34f, 0.042f, 0f, 0f, -4f, TileId.MAT_TURNED_WOOD)
                box(b, 0f, 0.08f, 0f, 0.21f, 0.055f, 0.075f, TileId.MAT_WOVEN_BURLAP)
                box(b, 0f, -0.08f, 0f, 0.21f, 0.055f, 0.075f, TileId.MAT_WOVEN_BURLAP)
            }
            ItemId.PAINKILLERS -> {
                // Amber pharmacy pill bottle with white child-proof cap & label
                box(b, 0f, -0.03f, 0f, 0.145f, 0.21f, 0.145f, TileId.MAT_BRUSHED_COPPER)
                box(b, 0f, -0.03f, 0.075f, 0.115f, 0.11f, 0.014f, ivory)
                box(b, 0f, -0.03f, 0.084f, 0.06f, 0.024f, 0.008f, crimson)
                box(b, 0f, 0.105f, 0f, 0.16f, 0.065f, 0.16f, ivory)
            }
            ItemId.ANTIBIOTICS -> {
                // Clinical blister-box pack with emerald-teal medical band
                box(b, 0f, -0.01f, 0f, 0.24f, 0.16f, 0.10f, ivory)
                box(b, 0f, 0.045f, 0f, 0.246f, 0.045f, 0.106f, TileId.MAT_EMERALD_SHEEN)
                box(b, -0.065f, -0.03f, 0.054f, 0.048f, 0.032f, 0.012f, TileId.SWATCH_TIDE)
                box(b, 0.01f, -0.03f, 0.054f, 0.048f, 0.032f, 0.012f, TileId.SWATCH_TIDE)
                box(b, 0.075f, -0.03f, 0.054f, 0.036f, 0.036f, 0.012f, crimson)
            }
            ItemId.ANTISEPTIC_VIAL -> {
                // Glass apothecary vial glowing pale cyan with brass collar & cork stopper
                box(b, 0f, -0.04f, 0f, 0.13f, 0.19f, 0.13f, TileId.SWATCH_TIDE, 0.28f)
                box(b, 0f, 0.075f, 0f, 0.082f, 0.055f, 0.082f, brass)
                box(b, 0f, 0.125f, 0f, 0.068f, 0.055f, 0.068f, TileId.MAT_LEATHER_WRAP)
                box(b, 0f, -0.04f, 0.068f, 0.085f, 0.07f, 0.012f, ivory)
            }
            ItemId.TRAUMA_KIT -> {
                // Heavy olive tactical trauma pouch with crimson cross & brass buckles
                box(b, 0f, -0.01f, 0f, 0.30f, 0.23f, 0.15f, olive)
                box(b, 0f, 0.13f, 0f, 0.13f, 0.05f, 0.045f, steel)
                box(b, -0.10f, 0.02f, 0.078f, 0.042f, 0.17f, 0.018f, brass)
                box(b, 0.10f, 0.02f, 0.078f, 0.042f, 0.17f, 0.018f, brass)
                box(b, 0f, 0f, 0.078f, 0.044f, 0.115f, 0.016f, crimson, 0.18f)
                box(b, 0f, 0f, 0.078f, 0.115f, 0.044f, 0.016f, crimson, 0.18f)
            }
            ItemId.HERBAL_POULTICE -> {
                // Crushed herb wrap in woven cloth with green leaf accents
                box(b, 0f, -0.01f, 0f, 0.22f, 0.11f, 0.18f, TileId.MAT_WOVEN_BURLAP)
                box(b, 0f, 0.045f, 0f, 0.16f, 0.055f, 0.13f, TileId.MAT_EMERALD_SHEEN)
                rbox(b, 0.05f, 0.075f, 0.02f, 0.11f, 0.028f, 0.06f, 0f, 24f, 12f, TileId.OAK_LEAVES)
            }
            ItemId.MURKY_WATER -> {
                // Scavenged bottle filled with cloudy brownish water & weathered cap
                box(b, 0f, -0.02f, 0f, 0.16f, 0.27f, 0.16f, TileId.MUD)
                box(b, 0f, 0.06f, 0f, 0.165f, 0.055f, 0.165f, TileId.SWATCH_TIDE)
                box(b, 0f, 0.135f, 0f, 0.088f, 0.06f, 0.088f, steel)
            }
            ItemId.HERBAL_TEA -> {
                // Camp tin mug filled with warm herbal brew and side handle
                box(b, 0f, -0.02f, 0f, 0.18f, 0.21f, 0.18f, steel)
                box(b, 0f, 0.088f, 0f, 0.145f, 0.022f, 0.145f, TileId.MAT_EMERALD_SHEEN, 0.20f)
                box(b, 0.115f, -0.01f, 0f, 0.055f, 0.12f, 0.036f, brass)
            }
            ItemId.REINFORCED_CROWBAR -> {
                // Heavy forged-steel shaft with brass grip wrap & reinforced twin claw
                box(b, 0f, -0.06f, 0f, 0.068f, 0.60f, 0.068f, steel, em)
                box(b, 0f, -0.18f, 0f, 0.078f, 0.18f, 0.078f, brass)
                box(b, 0f, 0.06f, 0f, 0.076f, 0.12f, 0.076f, crimson, em * 0.5f)
                rbox(b, 0f, -0.38f, -0.035f, 0.085f, 0.12f, 0.048f, -26f, 0f, 0f, TileId.MAT_FORGED_IRON, em)
                rbox(b, 0f, 0.26f, -0.055f, 0.074f, 0.13f, 0.068f, 34f, 0f, 0f, TileId.MAT_FORGED_IRON, em)
                rbox(b, 0f, 0.32f, -0.145f, 0.074f, 0.064f, 0.12f, 12f, 0f, 0f, TileId.MAT_FORGED_IRON, em)
                rbox(b, 0f, 0.26f, -0.22f, 0.082f, 0.10f, 0.046f, -28f, 0f, 0f, brass, em)
            }
            ItemId.WRENCH -> {
                // Heavy mechanic's crescent wrench with steel bar and U-jaw head
                box(b, 0f, -0.06f, 0f, 0.048f, 0.48f, 0.076f, steel, em)
                box(b, 0f, -0.18f, 0f, 0.056f, 0.16f, 0.084f, crimson)
                box(b, 0f, 0.21f, 0f, 0.052f, 0.11f, 0.165f, TileId.MAT_FORGED_IRON, em)
                box(b, 0f, 0.28f, -0.055f, 0.052f, 0.09f, 0.052f, steel, em)
                box(b, 0f, 0.28f, 0.055f, 0.052f, 0.09f, 0.052f, steel, em)
                box(b, 0f, 0.20f, 0f, 0.062f, 0.045f, 0.048f, brass)
            }
            ItemId.WELDING_TORCH -> {
                // Pressurized crimson fuel canister + brass valve + angled copper torch nozzle + glowing tip
                box(b, 0f, -0.11f, 0.05f, 0.12f, 0.24f, 0.12f, crimson)
                box(b, 0f, 0.04f, 0.04f, 0.085f, 0.075f, 0.095f, brass)
                box(b, 0f, 0.06f, -0.12f, 0.046f, 0.046f, 0.28f, TileId.MAT_BRUSHED_COPPER, em)
                box(b, 0f, 0.06f, -0.28f, 0.062f, 0.062f, 0.07f, steel)
                box(b, 0f, 0.06f, -0.335f, 0.042f, 0.042f, 0.055f, TileId.SWATCH_TIDE, 0.85f)
            }
            ItemId.SIGNAL_RADIO -> {
                // Rugged field transceiver: olive chassis, speaker grille, cyan frequency LCD, whip antenna
                box(b, 0f, -0.02f, 0f, 0.20f, 0.26f, 0.11f, olive)
                box(b, 0f, 0.045f, 0.06f, 0.14f, 0.065f, 0.014f, TileId.SWATCH_TIDE, 0.55f)
                box(b, 0f, -0.065f, 0.06f, 0.14f, 0.085f, 0.014f, steel)
                box(b, -0.055f, 0.13f, 0f, 0.045f, 0.045f, 0.045f, brass)
                box(b, 0.065f, 0.23f, -0.01f, 0.024f, 0.26f, 0.024f, steel)
                box(b, 0.065f, 0.365f, -0.01f, 0.036f, 0.036f, 0.036f, crimson, 0.45f)
            }
            ItemId.CAMP_FLARE -> {
                // Crimson road flare cylinder with gold hazard stripe & bright ignition cap
                box(b, 0f, -0.02f, 0f, 0.082f, 0.38f, 0.082f, crimson)
                box(b, 0f, 0.04f, 0f, 0.088f, 0.055f, 0.088f, TileId.SWATCH_GOLD, 0.30f)
                box(b, 0f, -0.215f, 0f, 0.088f, 0.035f, 0.088f, steel)
                box(b, 0f, 0.195f, 0f, 0.072f, 0.06f, 0.072f, TileId.SWATCH_FIRE, 0.90f)
            }
            ItemId.REPAIR_KIT -> {
                // Metal field toolbox with crimson lid, brass latches & carrying handle
                box(b, 0f, -0.03f, 0f, 0.30f, 0.18f, 0.17f, steel)
                box(b, 0f, 0.07f, 0f, 0.31f, 0.06f, 0.18f, crimson)
                box(b, 0f, 0.125f, 0f, 0.13f, 0.045f, 0.038f, TileId.MAT_FORGED_IRON)
                box(b, -0.09f, 0.055f, 0.094f, 0.042f, 0.048f, 0.016f, brass)
                box(b, 0.09f, 0.055f, 0.094f, 0.042f, 0.048f, 0.016f, brass)
            }
            ItemId.SEWING_KIT -> {
                // Compact stitched leather roll with crimson spool & steel needles
                box(b, 0f, -0.01f, 0f, 0.24f, 0.14f, 0.14f, TileId.MAT_LEATHER_WRAP)
                box(b, -0.06f, 0.075f, 0f, 0.072f, 0.075f, 0.072f, crimson)
                box(b, -0.06f, 0.115f, 0f, 0.082f, 0.018f, 0.082f, TileId.MAT_TURNED_WOOD)
                rbox(b, 0.06f, 0.08f, 0f, 0.018f, 0.15f, 0.018f, 0f, 0f, -18f, steel, 0.25f)
                box(b, 0f, -0.01f, 0.074f, 0.048f, 0.048f, 0.014f, brass)
            }
            ItemId.LOCKPICK_KIT -> {
                // Folded leather pick wallet displaying steel tension wrench & brass picks
                box(b, 0f, -0.02f, 0f, 0.23f, 0.20f, 0.07f, TileId.MAT_LEATHER_WRAP)
                box(b, -0.065f, 0.11f, 0f, 0.022f, 0.14f, 0.022f, steel, em)
                box(b, 0f, 0.12f, 0f, 0.022f, 0.16f, 0.022f, brass, em)
                box(b, 0.065f, 0.11f, 0f, 0.022f, 0.14f, 0.022f, steel, em)
                box(b, 0.082f, 0.175f, 0f, 0.048f, 0.02f, 0.022f, steel, em)
            }
            ItemId.IMPROVISED_LOCKPICK -> {
                // Bent wire pick & improvised brass tension clip
                box(b, 0f, -0.04f, 0f, 0.032f, 0.34f, 0.032f, steel, em)
                rbox(b, 0f, 0.145f, -0.03f, 0.028f, 0.08f, 0.028f, 45f, 0f, 0f, steel, em)
                box(b, 0f, -0.15f, 0f, 0.052f, 0.10f, 0.052f, brass)
            }
            ItemId.STONE_KNIFE -> {
                // Lashed wooden grip, cordage wrap, and chipped stone blade
                box(b, 0f, -0.16f, 0f, 0.068f, 0.22f, 0.058f, TileId.MAT_TURNED_WOOD)
                box(b, 0f, -0.04f, 0f, 0.082f, 0.05f, 0.072f, TileId.MAT_LEATHER_WRAP)
                rbox(b, 0.01f, 0.12f, 0f, 0.066f, 0.26f, 0.032f, 0f, 0f, -6f, TileId.STONE, em)
                rbox(b, 0.024f, 0.24f, 0f, 0.042f, 0.09f, 0.028f, 0f, 0f, -14f, steel, em)
            }
            ItemId.PRIMITIVE_PRYBAR -> {
                // Sturdy wood lever shaft lashed to a wedged stone claw tip
                box(b, 0f, -0.06f, 0f, 0.064f, 0.56f, 0.064f, TileId.MAT_TURNED_WOOD)
                box(b, 0f, 0.18f, 0f, 0.082f, 0.055f, 0.082f, TileId.MAT_LEATHER_WRAP)
                rbox(b, 0f, 0.27f, -0.03f, 0.058f, 0.15f, 0.038f, 38f, 0f, 0f, TileId.STONE, em)
            }
            ItemId.STONE_HAMMER -> {
                // Wood handle, cordage cross-lashing, and heavy bound cobble head
                box(b, 0f, -0.08f, 0f, 0.068f, 0.50f, 0.068f, TileId.MAT_TURNED_WOOD)
                box(b, 0f, 0.16f, 0f, 0.22f, 0.125f, 0.125f, TileId.STONE, em)
                box(b, 0f, 0.16f, 0f, 0.095f, 0.14f, 0.138f, TileId.MAT_LEATHER_WRAP)
            }
        }
    }
}
