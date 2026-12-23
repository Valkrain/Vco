package com.example.game.render

import com.example.game.core.IconStyle
import com.example.game.core.ItemDef
import com.example.game.core.ItemId
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.lerpColor
import com.example.game.render.AtlasPainter.warmHighlight

/**
 * Painted 64x64 cel-shaded sprite painters for the 16 Time Freeze scavenger items.
 * Shares [ItemIconSprites.SpriteBuf] and the worn-steel / olive-drab / brass palette
 * so every HUD icon harmonizes with the 3D world and held viewmodels.
 */
internal object ScavengerIconSprites {
    private const val STEEL_DARK = 0xFF282F38.toInt()
    private const val STEEL_MID = 0xFF566270.toInt()
    private const val STEEL_HI = 0xFF9AA7B8.toInt()
    private const val STEEL_SPEC = 0xFFD9E3EE.toInt()

    private const val OLIVE_DARK = 0xFF394226.toInt()
    private const val OLIVE_MID = 0xFF5E6D3E.toInt()
    private const val OLIVE_HI = 0xFF8C9C62.toInt()

    private const val BRASS_DARK = 0xFF7B5C21.toInt()
    private const val BRASS_MID = 0xFFC89E44.toInt()
    private const val BRASS_HI = 0xFFF2D680.toInt()

    private const val CRIMSON_DARK = 0xFF7F1D1D.toInt()
    private const val CRIMSON_MID = 0xFFC53D36.toInt()
    private const val CRIMSON_HI = 0xFFEF6A62.toInt()

    private const val IVORY_DARK = 0xFFC4BDB0.toInt()
    private const val IVORY_MID = 0xFFF1ECE1.toInt()
    private const val IVORY_HI = 0xFFFFFFFF.toInt()

    fun paintIfScavenger(b: ItemIconSprites.SpriteBuf, def: ItemDef): Boolean {
        when (def.iconStyle) {
            IconStyle.PISTOL -> paintPistol(b)
            IconStyle.SHOTGUN -> paintShotgun(b)
            IconStyle.RIFLE -> paintRifle(b)
            IconStyle.AMMO_BOX -> paintAmmoBox(b, isRifle = def.id == ItemId.RIFLE_ROUNDS)
            IconStyle.SHELL -> paintShotgunShells(b)
            IconStyle.CROWBAR -> paintCrowbar(b)
            IconStyle.FLASHLIGHT -> paintFlashlight(b)
            IconStyle.GRENADE -> paintGrenade(b)
            IconStyle.BANDAGE -> paintBandage(b)
            IconStyle.MEDKIT -> paintMedkit(b)
            IconStyle.CAN_FOOD -> paintCannedFood(b)
            IconStyle.WATER_BOTTLE -> paintWaterBottle(b)
            IconStyle.SCRAP_METAL -> paintScrapMetal(b)
            IconStyle.DUCT_TAPE -> paintDuctTape(b)
            IconStyle.BATTERY -> paintBattery(b)
            else -> return false
        }
        return true
    }

    private fun paintPistol(b: ItemIconSprites.SpriteBuf) {
        // Olive tactical grip angled down-left
        b.fillPoly(floatArrayOf(17f, 27f, 23f, 12f), floatArrayOf(28f, 30f, 52f, 50f), OLIVE_DARK)
        b.fillPoly(floatArrayOf(19f, 25f, 21f, 14f), floatArrayOf(29f, 31f, 50f, 48f), OLIVE_MID)
        b.line(17f, 36f, 23f, 38f, 1.0f, OLIVE_HI)
        b.line(16f, 42f, 22f, 44f, 1.0f, OLIVE_HI)
        // Trigger guard + brass trigger
        b.strokeRoundRect(25f, 27f, 34f, 37f, 3f, 2.5f, STEEL_DARK)
        b.line(28f, 29f, 27f, 34f, 1.2f, BRASS_MID)
        // Heavy worn steel slide & barrel
        b.fillRoundRect(14f, 17f, 52f, 29f, 2.5f, STEEL_DARK)
        b.fillRoundRect(15f, 18f, 51f, 25f, 2.0f, STEEL_MID)
        b.line(18f, 20f, 48f, 20f, 1.8f, STEEL_HI)
        b.line(20f, 19f, 38f, 19f, 0.9f, STEEL_SPEC)
        // Slide serrations & brass ejection port
        for (x in floatArrayOf(19f, 22f, 25f)) {
            b.line(x, 20f, x, 26f, 0.9f, STEEL_DARK)
        }
        b.fillRoundRect(30f, 21f, 38f, 25f, 1f, BRASS_MID)
        b.line(31f, 22f, 37f, 22f, 0.7f, BRASS_HI)
        // Muzzle tip & iron sights
        b.fillRoundRect(51f, 20f, 55f, 25f, 1f, BRASS_DARK)
        b.fillRoundRect(46f, 14f, 50f, 18f, 0.8f, BRASS_HI)
        b.fillRoundRect(16f, 15f, 20f, 18f, 0.8f, STEEL_HI)
    }

    private fun paintShotgun(b: ItemIconSprites.SpriteBuf) {
        // Diagonal olive stock + worn steel barrel + pump forend
        b.line(8f, 52f, 23f, 37f, 6.0f, OLIVE_DARK)
        b.line(9f, 50f, 22f, 37f, 4.2f, OLIVE_MID)
        b.line(11f, 47f, 20f, 38f, 1.3f, OLIVE_HI)
        // Buttplate
        b.line(6f, 47f, 12f, 55f, 2.0f, BRASS_DARK)
        // Receiver & brass shell latch
        b.line(20f, 37f, 33f, 26f, 5.2f, STEEL_DARK)
        b.line(21f, 36f, 32f, 26f, 3.6f, STEEL_MID)
        b.line(25f, 33f, 30f, 28f, 1.6f, BRASS_MID)
        // Twin barrel + lower magazine tube
        b.line(31f, 26f, 56f, 11f, 2.6f, STEEL_DARK)
        b.line(32f, 25f, 55f, 11f, 1.5f, STEEL_HI)
        b.line(34f, 30f, 53f, 19f, 2.0f, STEEL_DARK)
        b.line(35f, 29f, 52f, 19f, 1.0f, STEEL_MID)
        // Olive ribbed pump forend
        b.line(37f, 28f, 47f, 22f, 3.8f, OLIVE_DARK)
        b.line(38f, 27f, 46f, 22f, 2.4f, OLIVE_MID)
        b.line(40f, 25f, 42f, 28f, 0.9f, OLIVE_DARK)
        b.line(43f, 23f, 45f, 26f, 0.9f, OLIVE_DARK)
        // Brass barrel clamp & bead sight
        b.line(48f, 16f, 51f, 20f, 1.4f, BRASS_HI)
        b.fillCircle(55f, 9f, 1.8f, BRASS_HI)
    }

    private fun paintRifle(b: ItemIconSprites.SpriteBuf) {
        // Long diagonal silhouette: olive stock -> dark steel receiver -> long barrel + optic scope
        b.line(7f, 54f, 22f, 40f, 5.2f, OLIVE_DARK)
        b.line(8f, 52f, 21f, 40f, 3.6f, OLIVE_MID)
        b.line(10f, 49f, 19f, 41f, 1.2f, OLIVE_HI)
        // Receiver & brass magazine curve
        b.line(21f, 40f, 36f, 28f, 4.6f, STEEL_DARK)
        b.line(22f, 39f, 35f, 28f, 3.0f, STEEL_MID)
        b.line(30f, 34f, 35f, 44f, 2.6f, BRASS_DARK)
        b.line(30f, 35f, 34f, 42f, 1.4f, BRASS_MID)
        // Long slender barrel + muzzle brake
        b.line(35f, 28f, 57f, 10f, 2.2f, STEEL_DARK)
        b.line(36f, 27f, 56f, 10f, 1.2f, STEEL_HI)
        b.line(54f, 12f, 58f, 9f, 2.8f, BRASS_MID)
        // Olive forend wrap
        b.line(34f, 30f, 45f, 21f, 3.2f, OLIVE_MID)
        b.line(36f, 28f, 43f, 22f, 1.1f, OLIVE_HI)
        // Brass-ringed tactical scope above receiver
        b.line(22f, 31f, 36f, 19f, 3.1f, STEEL_DARK)
        b.line(23f, 30f, 35f, 19f, 1.8f, STEEL_HI)
        b.fillCircle(36f, 19f, 2.6f, 0xFF38BDF8.toInt())
        b.fillCircle(35.3f, 18.2f, 1.1f, 0xFFE0F2FE.toInt())
        b.line(25f, 33f, 27f, 30f, 1.4f, BRASS_HI)
        b.line(31f, 28f, 33f, 25f, 1.4f, BRASS_HI)
    }

    private fun paintAmmoBox(b: ItemIconSprites.SpriteBuf, isRifle: Boolean) {
        val bodyDark = if (isRifle) STEEL_DARK else OLIVE_DARK
        val bodyMid = if (isRifle) STEEL_MID else OLIVE_MID
        val bodyHi = if (isRifle) STEEL_HI else OLIVE_HI
        // Steel/olive ammo tin
        b.fillRoundRect(10f, 20f, 54f, 52f, 4f, bodyDark)
        b.fillRoundRect(12f, 22f, 52f, 49f, 3f, bodyMid)
        // Painted hinged lid band
        b.fillRoundRect(10f, 18f, 54f, 29f, 3f, bodyDark)
        b.fillRoundRect(12f, 20f, 52f, 26f, 2f, bodyHi)
        b.fillRoundRect(27f, 24f, 37f, 31f, 1.5f, BRASS_MID)
        b.line(29f, 26f, 35f, 26f, 1.0f, BRASS_HI)
        // Stencil cartridge stripe on front
        b.fillRoundRect(16f, 35f, 48f, 45f, 2f, if (isRifle) BRASS_DARK else OLIVE_DARK)
        val xs = if (isRifle) floatArrayOf(22f, 32f, 42f) else floatArrayOf(21f, 28f, 36f, 43f)
        for (cx in xs) {
            val h = if (isRifle) 9f else 6f
            b.line(cx, 44f, cx, 44f - h, 2.0f, BRASS_MID)
            b.fillCircle(cx, 44f - h, if (isRifle) 1.5f else 2.0f, BRASS_HI)
        }
        // Standing brass cartridges tucked beside lid
        b.fillRoundRect(15f, 11f, 22f, 20f, 2f, BRASS_MID)
        b.fillCircle(18.5f, 11f, 3.2f, if (isRifle) STEEL_SPEC else BRASS_HI)
        b.fillRoundRect(24f, 9f, 31f, 20f, 2f, BRASS_MID)
        b.fillCircle(27.5f, 9f, 3.2f, if (isRifle) STEEL_SPEC else BRASS_HI)
    }

    private fun paintShotgunShells(b: ItemIconSprites.SpriteBuf) {
        val offsets = listOf(18f to 16f, 31f to 12f, 43f to 20f)
        for ((cx, topY) in offsets) {
            val botY = topY + 34f
            // Crimson hull
            b.fillRoundRect(cx - 5.5f, topY, cx + 5.5f, botY - 9f, 2.5f, CRIMSON_DARK)
            b.fillRoundRect(cx - 4.2f, topY + 1.2f, cx + 4.2f, botY - 9.5f, 2.0f, CRIMSON_MID)
            b.line(cx - 2.2f, topY + 3f, cx - 2.2f, botY - 12f, 1.3f, CRIMSON_HI)
            // Crimp lip
            b.fillRoundRect(cx - 4.5f, topY, cx + 4.5f, topY + 4f, 1.5f, STEEL_DARK)
            // Brass rim base
            b.fillRoundRect(cx - 6.0f, botY - 10f, cx + 6.0f, botY, 2.0f, BRASS_DARK)
            b.fillRoundRect(cx - 4.8f, botY - 9f, cx + 4.8f, botY - 1.2f, 1.4f, BRASS_MID)
            b.line(cx - 3.2f, botY - 7f, cx - 3.2f, botY - 2.5f, 1.1f, BRASS_HI)
        }
    }

    private fun paintCrowbar(b: ItemIconSprites.SpriteBuf) {
        // Curved hooked pry-bar in oxidized red enamel & worn steel tips
        b.line(15f, 50f, 42f, 21f, 4.4f, CRIMSON_DARK)
        b.line(15f, 50f, 42f, 21f, 2.9f, CRIMSON_MID)
        b.line(14f, 48f, 40f, 19f, 1.0f, CRIMSON_HI)
        // Upper shepherd hook
        b.line(42f, 21f, 49f, 13f, 4.0f, STEEL_DARK)
        b.line(49f, 13f, 43f, 8f, 3.6f, STEEL_DARK)
        b.line(43f, 8f, 35f, 12f, 3.0f, STEEL_HI)
        b.line(42f, 20f, 48f, 13f, 2.4f, STEEL_MID)
        b.line(48f, 13f, 43f, 9f, 2.0f, STEEL_SPEC)
        // Lower flat chisel pry tip
        b.line(15f, 50f, 10f, 56f, 4.0f, STEEL_DARK)
        b.line(15f, 50f, 11f, 55f, 2.5f, STEEL_HI)
    }

    private fun paintFlashlight(b: ItemIconSprites.SpriteBuf) {
        // Angled heavy steel flashlight with ribbed olive grip & glowing amber lens
        b.line(13f, 50f, 36f, 27f, 7.6f, STEEL_DARK)
        b.line(14f, 49f, 35f, 28f, 5.8f, STEEL_MID)
        b.line(17f, 46f, 32f, 31f, 4.6f, OLIVE_MID)
        b.line(16f, 44f, 30f, 30f, 1.5f, OLIVE_HI)
        // Brass thumb switch & tail cap
        b.fillCircle(26f, 33f, 3.0f, BRASS_HI)
        b.line(10f, 47f, 16f, 53f, 2.2f, BRASS_DARK)
        // Flared bezel head
        b.fillPoly(
            floatArrayOf(30f, 44f, 54f, 40f),
            floatArrayOf(22f, 36f, 22f, 9f),
            STEEL_DARK,
        )
        b.fillPoly(
            floatArrayOf(32f, 43f, 51f, 40f),
            floatArrayOf(23f, 34f, 22f, 11f),
            STEEL_MID,
        )
        // Warm glowing amber lens face
        b.line(41f, 12f, 51f, 22f, 4.0f, 0xFFF59E0B.toInt())
        b.line(42f, 13f, 50f, 21f, 2.2f, 0xFFFEF08A.toInt())
        b.fillCircle(45f, 16f, 2.4f, 0xFFFFFFFF.toInt())
    }

    private fun paintGrenade(b: ItemIconSprites.SpriteBuf) {
        // Cast olive-drab segmented fragmentation body
        b.fillCircle(32f, 37f, 18f, OLIVE_DARK)
        b.fillCircle(32f, 37f, 16f, OLIVE_MID)
        // Cel highlight dome
        b.fillCircle(26f, 30f, 8.5f, OLIVE_HI)
        // Segmented pineapple ribs
        for (ry in floatArrayOf(30f, 37f, 44f)) {
            b.line(16f, ry, 48f, ry, 1.4f, OLIVE_DARK)
        }
        for (rx in floatArrayOf(24f, 32f, 40f)) {
            b.line(rx, 21f, rx, 52f, 1.3f, OLIVE_DARK)
        }
        // Brass top collar & lever spoon
        b.fillRoundRect(25f, 14f, 39f, 22f, 2f, BRASS_DARK)
        b.fillRoundRect(26f, 15f, 38f, 20f, 1.5f, BRASS_MID)
        b.line(28f, 16f, 35f, 16f, 1.0f, BRASS_HI)
        b.line(37f, 16f, 48f, 29f, 2.4f, STEEL_MID)
        b.line(38f, 17f, 47f, 28f, 1.0f, STEEL_SPEC)
        // Pull ring
        b.strokeCircle(21f, 16f, 5.2f, 2.0f, STEEL_HI)
    }

    private fun paintBandage(b: ItemIconSprites.SpriteBuf) {
        // Rolled gauze cylinder with crimson cross tape
        b.fillRoundRect(11f, 19f, 48f, 46f, 11f, IVORY_DARK)
        b.fillRoundRect(13f, 21f, 46f, 42f, 9f, IVORY_MID)
        b.fillRoundRect(15f, 22f, 44f, 30f, 6f, IVORY_HI)
        // Hollow side swirl
        b.fillCircle(42f, 32f, 11f, IVORY_DARK)
        b.fillCircle(42f, 32f, 8.5f, IVORY_MID)
        b.strokeCircle(42f, 32f, 5.5f, 1.3f, IVORY_DARK)
        b.fillCircle(42f, 32f, 2.8f, STEEL_DARK)
        // Red medical tape cross strap
        b.fillRoundRect(22f, 23f, 28f, 43f, 1.5f, CRIMSON_MID)
        b.fillRoundRect(19f, 30f, 31f, 36f, 1.5f, CRIMSON_MID)
        b.line(23f, 25f, 23f, 41f, 1.0f, CRIMSON_HI)
    }

    private fun paintMedkit(b: ItemIconSprites.SpriteBuf) {
        // Handle loop
        b.strokeRoundRect(23f, 11f, 41f, 22f, 3f, 3.2f, STEEL_DARK)
        b.strokeRoundRect(24f, 12f, 40f, 21f, 2.5f, 1.4f, STEEL_HI)
        // Hard-shell ivory case with brass latches
        b.fillRoundRect(9f, 19f, 55f, 51f, 6f, IVORY_DARK)
        b.fillRoundRect(11f, 21f, 53f, 48f, 5f, IVORY_MID)
        b.line(15f, 23f, 49f, 23f, 2.0f, IVORY_HI)
        // Brass clasps
        b.fillRoundRect(17f, 18f, 23f, 25f, 1f, BRASS_MID)
        b.fillRoundRect(41f, 18f, 47f, 25f, 1f, BRASS_MID)
        // Bold crimson cross emblem
        b.fillRoundRect(27f, 27f, 37f, 43f, 2f, CRIMSON_DARK)
        b.fillRoundRect(24f, 30f, 40f, 40f, 2f, CRIMSON_DARK)
        b.fillRoundRect(28.5f, 28.5f, 35.5f, 41.5f, 1.5f, CRIMSON_MID)
        b.fillRoundRect(25.5f, 31.5f, 38.5f, 38.5f, 1.5f, CRIMSON_MID)
        b.line(30f, 30f, 34f, 30f, 1.1f, CRIMSON_HI)
    }

    private fun paintCannedFood(b: ItemIconSprites.SpriteBuf) {
        // Tin body
        b.fillRoundRect(16f, 16f, 48f, 51f, 5f, STEEL_DARK)
        b.fillRoundRect(18f, 18f, 46f, 49f, 4f, STEEL_MID)
        // Olive ration paper label
        b.fillRoundRect(18f, 26f, 46f, 42f, 2f, OLIVE_DARK)
        b.fillRoundRect(19f, 27f, 45f, 40f, 1.5f, OLIVE_MID)
        b.fillRoundRect(22f, 31f, 42f, 36f, 1.5f, BRASS_MID)
        b.line(24f, 33f, 38f, 33f, 1.2f, BRASS_HI)
        // Brushed steel rims & pull-tab
        b.fillRoundRect(15f, 14f, 49f, 22f, 4f, STEEL_DARK)
        b.fillRoundRect(17f, 16f, 47f, 20f, 3f, STEEL_HI)
        b.strokeCircle(36f, 18f, 3.0f, 1.3f, STEEL_SPEC)
        b.fillRoundRect(15f, 46f, 49f, 52f, 3f, STEEL_DARK)
        b.fillRoundRect(17f, 47f, 47f, 50f, 2f, STEEL_MID)
    }

    private fun paintWaterBottle(b: ItemIconSprites.SpriteBuf) {
        val waterDark = 0xFF0E7490.toInt()
        val waterMid = 0xFF38BDF8.toInt()
        val waterHi = 0xFFBAE6FD.toInt()
        // Olive cap & neck
        b.fillRoundRect(26f, 8f, 38f, 16f, 2f, OLIVE_DARK)
        b.fillRoundRect(27f, 9f, 37f, 14f, 1.5f, OLIVE_MID)
        b.line(29f, 10f, 34f, 10f, 1.0f, OLIVE_HI)
        // Translucent frosted canteen flask
        b.fillRoundRect(19f, 18f, 45f, 54f, 7f, STEEL_DARK)
        b.fillRoundRect(21f, 20f, 43f, 52f, 6f, 0xFFCBD5E1.toInt())
        // Inner cel-shaded clean water fill
        b.fillRoundRect(22f, 29f, 42f, 51f, 4f, waterDark)
        b.fillRoundRect(23f, 30f, 41f, 49f, 3.5f, waterMid)
        b.line(25f, 32f, 39f, 32f, 1.5f, waterHi)
        // Olive woven strap around bottle waist
        b.fillRoundRect(20f, 37f, 44f, 43f, 1.5f, OLIVE_DARK)
        b.fillRoundRect(21f, 38f, 43f, 42f, 1.0f, OLIVE_MID)
        b.fillRoundRect(29f, 37f, 35f, 43f, 1.0f, BRASS_MID)
        // Specular streak
        b.line(24f, 24f, 24f, 48f, 1.4f, 0xFFFFFFFF.toInt())
    }

    private fun paintScrapMetal(b: ItemIconSprites.SpriteBuf) {
        // Overlapping sheared steel plates, bent brass bracket & rivet
        val p1x = floatArrayOf(12f, 38f, 44f, 18f)
        val p1y = floatArrayOf(28f, 14f, 30f, 44f)
        b.fillPoly(p1x, p1y, STEEL_DARK)
        b.fillPoly(floatArrayOf(14f, 37f, 41f, 19f), floatArrayOf(29f, 16f, 29f, 41f), STEEL_MID)
        b.line(18f, 26f, 35f, 18f, 1.5f, STEEL_SPEC)
        // Lower bent plate
        val p2x = floatArrayOf(20f, 52f, 48f, 24f)
        val p2y = floatArrayOf(40f, 26f, 46f, 52f)
        b.fillPoly(p2x, p2y, STEEL_DARK)
        b.fillPoly(floatArrayOf(23f, 50f, 46f, 26f), floatArrayOf(41f, 29f, 44f, 49f), lerpColor(STEEL_MID, STEEL_HI, 0.35f))
        // Brass angle strip & rivet bolt
        b.line(31f, 26f, 48f, 42f, 3.0f, BRASS_DARK)
        b.line(31f, 26f, 48f, 42f, 1.8f, BRASS_MID)
        b.fillCircle(28f, 30f, 2.5f, BRASS_HI)
        b.fillCircle(44f, 38f, 2.5f, BRASS_HI)
    }

    private fun paintDuctTape(b: ItemIconSprites.SpriteBuf) {
        // Thick silvery-gray tape roll with peeled tail
        b.fillCircle(31f, 33f, 21f, STEEL_DARK)
        b.fillCircle(31f, 33f, 19f, 0xFF8C97A6.toInt())
        b.fillCircle(29f, 29f, 14f, 0xFFB8C2CE.toInt())
        // Inner cardboard core
        b.fillCircle(31f, 33f, 9.5f, coolShadow(0xFFA07855.toInt(), 0.25f))
        b.fillCircle(31f, 33f, 7.2f, 0xFF1F2937.toInt())
        // Specular sheen arc
        b.line(18f, 22f, 29f, 16f, 2.0f, 0xFFE8EEF5.toInt())
        // Trailing peeled tape strip extending bottom-right
        b.fillPoly(
            floatArrayOf(35f, 55f, 56f, 32f),
            floatArrayOf(47f, 46f, 53f, 54f),
            STEEL_DARK,
        )
        b.fillPoly(
            floatArrayOf(36f, 54f, 54f, 34f),
            floatArrayOf(48f, 47f, 52f, 53f),
            warmHighlight(0xFF94A0AD.toInt(), 0.18f),
        )
    }

    private fun paintBattery(b: ItemIconSprites.SpriteBuf) {
        // Heavy D-cell salvage battery: brass terminal cap, olive body, charge bar
        b.fillRoundRect(25f, 8f, 39f, 16f, 2f, BRASS_DARK)
        b.fillRoundRect(27f, 10f, 37f, 15f, 1.5f, BRASS_HI)
        // Cylinder shell
        b.fillRoundRect(16f, 14f, 48f, 54f, 5f, STEEL_DARK)
        b.fillRoundRect(18f, 16f, 46f, 52f, 4f, OLIVE_MID)
        // Top & bottom brass bands
        b.fillRoundRect(18f, 16f, 46f, 25f, 2f, BRASS_MID)
        b.line(20f, 18f, 43f, 18f, 1.2f, BRASS_HI)
        b.fillRoundRect(18f, 45f, 46f, 52f, 2f, STEEL_MID)
        // Lightning bolt / charge glyph in bright warm amber
        b.fillPoly(
            floatArrayOf(34f, 28f, 31f, 39f, 29f, 37f),
            floatArrayOf(28f, 36f, 36f, 43f, 35f, 35f),
            0xFFFACC15.toInt(),
        )
        b.line(22f, 27f, 22f, 43f, 1.4f, OLIVE_HI)
    }
}
