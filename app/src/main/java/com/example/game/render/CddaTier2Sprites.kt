package com.example.game.render

import com.example.game.core.IconStyle
import com.example.game.core.ItemDef
import com.example.game.render.AtlasPainter.lerpColor

/**
 * Painted 64x64 cel-shaded sprite painters for Tier 2 CDDA items:
 * Skill Books, Classified File Folders, Detachable Magazines, Gun Cleaning Kits, Gas Masks, and Steel Pikes.
 * Uses the exact same ink outlines and material palette as CddaResourceSprites for cohesive visual design.
 */
internal object CddaTier2Sprites {
    private const val INK = 0xFF282F38.toInt()
    private const val STEEL_DARK = 0xFF333D47.toInt()
    private const val STEEL_MID = 0xFF566270.toInt()
    private const val STEEL_HI = 0xFF9AA7B8.toInt()
    private const val STEEL_SPEC = 0xFFD9E3EE.toInt()
    private const val BRASS_MID = 0xFFC89E44.toInt()
    private const val BRASS_HI = 0xFFF2D680.toInt()
    private const val PAGE_CREAM = 0xFFF2E8D2.toInt()
    private const val PAGE_SHADE = 0xFFD0C2A4.toInt()

    fun paintIfTier2(b: ItemIconSprites.SpriteBuf, def: ItemDef): Boolean {
        when (def.iconStyle) {
            IconStyle.SKILL_BOOK -> paintSkillBook(b, def.primaryColor, def.secondaryColor)
            IconStyle.FILE_FOLDER -> paintFileFolder(b, def.primaryColor, def.secondaryColor)
            IconStyle.MAGAZINE_CLIP -> paintMagazineClip(b, def.primaryColor, def.secondaryColor)
            IconStyle.CLEANING_KIT -> paintCleaningKit(b)
            IconStyle.GAS_MASK -> paintGasMask(b)
            IconStyle.PIKE -> paintSteelPike(b)
            else -> return false
        }
        return true
    }

    private fun paintSkillBook(b: ItemIconSprites.SpriteBuf, coverColor: Int, accentColor: Int) {
        val coverDark = lerpColor(coverColor, INK, 0.42f)
        val coverHi = lerpColor(coverColor, 0xFFFFFFFF.toInt(), 0.22f)
        // Outer outline & page block
        b.fillRect(14, 10, 50, 54, INK)
        // Bottom page edge
        b.fillRect(18, 48, 48, 52, PAGE_SHADE)
        b.fillRect(19, 46, 48, 49, PAGE_CREAM)
        // Front cover
        b.fillRect(16, 12, 48, 47, coverColor)
        // Spine shading
        b.fillRect(16, 12, 22, 52, coverDark)
        b.line(22f, 13f, 22f, 47f, 1.4f, coverHi)
        // Emblem band & corner bookmark
        b.fillRect(25, 19, 45, 27, accentColor)
        b.fillRect(27, 21, 43, 25, lerpColor(accentColor, coverDark, 0.22f))
        b.line(26f, 33f, 43f, 33f, 1.5f, accentColor)
        b.line(26f, 38f, 39f, 38f, 1.3f, PAGE_CREAM)
        // Bookmark ribbon
        b.fillRect(39, 47, 43, 55, 0xFFDC2626.toInt())
    }

    private fun paintFileFolder(b: ItemIconSprites.SpriteBuf, folderColor: Int, stampColor: Int) {
        val dark = lerpColor(folderColor, INK, 0.42f)
        val hi = lerpColor(folderColor, 0xFFFFFFFF.toInt(), 0.20f)
        // Back tab & folder body
        b.fillRect(10, 14, 30, 22, INK)
        b.fillRect(12, 16, 28, 22, dark)
        b.fillRect(10, 20, 54, 52, INK)
        b.fillRect(12, 22, 52, 50, folderColor)
        b.fillRect(12, 22, 52, 25, hi)
        // Crisp white technical papers peeking out
        b.fillRect(16, 18, 49, 23, PAGE_CREAM)
        b.line(19f, 20f, 46f, 20f, 1.1f, PAGE_SHADE)
        // Classified diagonal stamp badge
        b.fillRect(18, 30, 46, 42, lerpColor(stampColor, INK, 0.25f))
        b.fillRect(20, 32, 44, 40, stampColor)
        b.line(23f, 36f, 41f, 36f, 1.8f, PAGE_CREAM)
        b.fillCircle(46f, 45f, 3.0f, STEEL_HI)
    }

    private fun paintMagazineClip(b: ItemIconSprites.SpriteBuf, bodyColor: Int, roundColor: Int) {
        val bodyHi = lerpColor(bodyColor, STEEL_HI, 0.38f)
        // Curved tactical magazine silhouette
        b.fillPoly(floatArrayOf(22f, 40f, 46f, 28f), floatArrayOf(14f, 12f, 48f, 52f), INK)
        b.fillPoly(floatArrayOf(24f, 38f, 43f, 29f), floatArrayOf(16f, 14f, 46f, 50f), bodyColor)
        b.line(26f, 18f, 31f, 48f, 1.5f, bodyHi)
        // Brass top cartridge peeking out of feed lips
        b.fillRect(24, 11, 38, 16, roundColor)
        b.fillRect(26, 12, 34, 14, BRASS_HI)
        // Witness slots
        b.fillCircle(34f, 24f, 1.8f, BRASS_MID)
        b.fillCircle(36f, 32f, 1.8f, BRASS_MID)
        b.fillCircle(38f, 40f, 1.8f, BRASS_MID)
        // Baseplate
        b.fillPoly(floatArrayOf(26f, 47f, 49f, 28f), floatArrayOf(48f, 44f, 51f, 54f), STEEL_DARK)
    }

    private fun paintCleaningKit(b: ItemIconSprites.SpriteBuf) {
        // Olive/slate hardcase pouch + brass cleaning rod + oil bottle
        b.fillRect(10, 18, 54, 50, INK)
        b.fillRect(12, 20, 52, 48, 0xFF36414F.toInt())
        b.fillRect(14, 22, 50, 26, STEEL_MID)
        // Brass rod diagonal inside/across case
        b.line(16f, 44f, 46f, 24f, 3.2f, BRASS_MID)
        b.line(16f, 44f, 46f, 24f, 1.2f, BRASS_HI)
        // Solvent oil bottle
        b.fillRect(36, 30, 48, 45, 0xFFD97706.toInt())
        b.fillRect(39, 25, 45, 31, STEEL_HI)
        // Cotton patch stack
        b.fillRect(16, 28, 28, 36, PAGE_CREAM)
        b.line(18f, 31f, 26f, 31f, 1.2f, PAGE_SHADE)
    }

    private fun paintGasMask(b: ItemIconSprites.SpriteBuf) {
        val rubber = 0xFF2B343D.toInt()
        val rubberHi = 0xFF475569.toInt()
        val lens = 0xFF38BDF8.toInt()
        val lensHi = 0xFFBAE6FD.toInt()
        // Facepiece dome
        b.fillCircle(32f, 30f, 18f, INK)
        b.fillCircle(32f, 30f, 16f, rubber)
        b.fillCircle(32f, 25f, 12f, rubberHi)
        // Twin circular eye lenses
        b.fillCircle(24f, 27f, 6.2f, INK)
        b.fillCircle(24f, 27f, 4.8f, lens)
        b.fillCircle(22.5f, 25.5f, 1.8f, lensHi)
        b.fillCircle(40f, 27f, 6.2f, INK)
        b.fillCircle(40f, 27f, 4.8f, lens)
        b.fillCircle(38.5f, 25.5f, 1.8f, lensHi)
        // Snout & dual filter canisters
        b.fillCircle(32f, 40f, 8.2f, INK)
        b.fillCircle(32f, 40f, 6.6f, STEEL_MID)
        b.fillCircle(32f, 40f, 3.8f, STEEL_DARK)
        b.fillRect(14, 37, 24, 48, INK)
        b.fillRect(16, 39, 22, 46, 0xFF4B5C3B.toInt())
        b.fillRect(40, 37, 50, 48, INK)
        b.fillRect(42, 39, 48, 46, 0xFF4B5C3B.toInt())
    }

    private fun paintSteelPike(b: ItemIconSprites.SpriteBuf) {
        val shaftDark = 0xFF5A391E.toInt()
        val shaftMid = 0xFF8C5B32.toInt()
        // Long reinforced shaft from bottom-left to top-right
        b.line(10f, 54f, 43f, 21f, 4.8f, INK)
        b.line(11f, 53f, 42f, 22f, 2.8f, shaftMid)
        b.line(12f, 52f, 41f, 23f, 1.1f, shaftDark)
        // Cross-guard lug & steel sleeve
        b.line(35f, 21f, 44f, 30f, 3.6f, STEEL_DARK)
        b.line(36f, 22f, 43f, 29f, 1.8f, STEEL_HI)
        // Long leaf-shaped armored pike blade
        b.fillPoly(floatArrayOf(39f, 55f, 46f, 37f), floatArrayOf(19f, 8f, 25f, 26f), INK)
        b.fillPoly(floatArrayOf(41f, 53f, 45f, 39f), floatArrayOf(20f, 11f, 24f, 25f), STEEL_HI)
        b.line(42f, 22f, 52f, 12f, 1.4f, STEEL_SPEC)
    }
}
