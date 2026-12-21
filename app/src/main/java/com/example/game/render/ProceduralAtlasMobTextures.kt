package com.example.game.render

import com.example.game.core.TileId
import com.example.game.render.AtlasPainter.T
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
import com.example.game.render.AtlasPainter.lerpColor
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintHeightDome64
import com.example.game.render.AtlasPainter.paintHeightLine64
import com.example.game.render.AtlasPainter.paintHeightPoly64
import com.example.game.render.AtlasPainter.paintHeightRect64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintPoly64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Paints rich, cohesive 64x64 cel-shaded painterly textures for all passive farm animals
 * (TileId 105..111, 244..245), the Ender Void Dragon (112, 246), and all 5 summonable bosses
 * (247..251). Matches the world's flat tonal bands, warm sunlit highlights, cool slate shadows,
 * and crisp anti-aliased layered detailing established in AtlasPainter and ProceduralAtlasItemMaterials.
 */
internal object ProceduralAtlasMobTextures {
    fun paint(c: AtlasCanvas) {
        paintCowHide(c, TileId.FUR_COW)
        paintSheepFleece(c, TileId.FUR_SHEEP)
        paintPigSkin(c, TileId.FUR_PIG)
        paintChickenPlumage(c, TileId.FUR_CHICKEN)
        paintPandaCoat(c, TileId.FUR_PANDA)
        paintFrogSkin(c, TileId.FUR_FROG)
        paintPolarCoat(c, TileId.FUR_POLAR)
        paintDragonScale(c, TileId.DRAGON_SCALE)
        paintDolphinSkin(c, TileId.FUR_DOLPHIN)
        paintParrotPlumage(c, TileId.FUR_PARROT)
        paintDragonWing(c, TileId.DRAGON_WING)
        paintBossMossHide(c, TileId.BOSS_MOSS_HIDE)
        paintBossIronPlate(c, TileId.BOSS_IRON_PLATE)
        paintBossTideScale(c, TileId.BOSS_TIDE_SCALE)
        paintBossCinderCrust(c, TileId.BOSS_CINDER_CRUST)
        paintBossVoidChitin(c, TileId.BOSS_VOID_CHITIN)
    }

    /** Layered chocolate-umber hide with brushed fur strokes and rimmed cream Holstein patches. */
    private fun paintCowHide(c: AtlasCanvas, tid: Int) {
        val dark = 0xFF362217.toInt()
        val mid = 0xFF563827.toInt()
        val hi = 0xFF785139.toInt()
        val creamShadow = 0xFFD0C7B9.toInt()
        val creamMid = 0xFFEDE7DC.toInt()
        val creamHi = 0xFFFBF8F2.toInt()

        c.fillCelBands(tid, dark, mid, hi, 1330, period = 4)
        c.fillHeightBands(tid, 1330, period = 4, base = 0.50f, amp = 0.06f)
        // Brushed directional hide fur strokes (Holstein patches stay flush — zero false embossing)
        val rng = Random(1330)
        for (i in 0 until 42) {
            val sx = rng.nextFloat() * 64f
            val sy = rng.nextFloat() * 64f
            val len = 4.5f + rng.nextFloat() * 5f
            val dx = (rng.nextFloat() - 0.5f) * 2.2f
            val col = when (i % 3) {
                0 -> warmHighlight(hi, 0.14f)
                1 -> coolShadow(dark, 0.18f)
                else -> lerpColor(mid, hi, 0.5f)
            }
            c.paintLine64(tid, sx, sy, sx + dx, sy + len, 1.0f, col)
            c.paintHeightLine64(tid, sx, sy, sx + dx, sy + len, 1.1f, if (i % 2 == 0) 0.68f else 0.36f)
        }

        // Organic layered cowhide patches with shadow rims & sunlit tops
        paintCowPatch(
            c, tid,
            floatArrayOf(5f, 20f, 32f, 28f, 16f, 4f),
            floatArrayOf(8f, 4f, 14f, 29f, 33f, 20f),
            dark, creamShadow, creamMid, creamHi,
        )
        paintCowPatch(
            c, tid,
            floatArrayOf(34f, 52f, 61f, 56f, 40f, 31f),
            floatArrayOf(35f, 30f, 43f, 59f, 61f, 48f),
            dark, creamShadow, creamMid, creamHi,
        )
        paintCowPatch(
            c, tid,
            floatArrayOf(46f, 58f, 61f, 50f),
            floatArrayOf(4f, 2f, 13f, 15f),
            dark, creamShadow, creamMid, creamHi,
        )
        c.paintBevel64(tid, warmHighlight(hi, 0.12f), coolShadow(dark, 0.25f), 2)
    }

    private fun paintCowPatch(
        c: AtlasCanvas,
        tid: Int,
        xs: FloatArray,
        ys: FloatArray,
        rim: Int,
        shadow: Int,
        mid: Int,
        hi: Int,
    ) {
        val rimXs = FloatArray(xs.size) { xs[it] + 0.9f }
        val rimYs = FloatArray(ys.size) { ys[it] + 1.1f }
        c.paintPoly64(tid, rimXs, rimYs, rim)
        c.paintPoly64(tid, xs, ys, shadow)
        val cx = xs.average().toFloat()
        val cy = ys.average().toFloat()
        val midXs = FloatArray(xs.size) { lerpF(cx, xs[it], 0.88f) - 0.5f }
        val midYs = FloatArray(ys.size) { lerpF(cy, ys[it], 0.88f) - 0.6f }
        c.paintPoly64(tid, midXs, midYs, mid)
        val hiXs = FloatArray(xs.size) { lerpF(cx - 2f, xs[it] - 1.5f, 0.52f) }
        val hiYs = FloatArray(ys.size) { lerpF(cy - 2f, ys[it] - 1.5f, 0.52f) }
        c.paintPoly64(tid, hiXs, hiYs, hi)
        // Subtle fur tuft line inside cream patch
        c.paintLine64(tid, cx - 3f, cy - 1f, cx - 2f, cy + 4f, 0.9f, shadow)
        c.paintLine64(tid, cx + 2f, cy - 4f, cx + 3f, cy + 1f, 0.9f, shadow)
    }

    /** Dense plush wool rosettes with cool dove-grey under-shadow crescents and warm sunlit ivory puffs. */
    private fun paintSheepFleece(c: AtlasCanvas, tid: Int) {
        val deep = 0xFFBEB9AF.toInt()
        val shadow = 0xFFD9D4CA.toInt()
        val mid = 0xFFF2EEE6.toInt()
        val hi = 0xFFFFFFFF.toInt()

        c.fillCelBands(tid, shadow, mid, hi, 1331, period = 4)
        c.clearHeightTile(tid, 0.22f)
        // Staggered dense wool curl rows with slight jitter
        val rng = Random(1331)
        for (row in -1..5) {
            val rowOff = if (row % 2 == 0) 0f else 6.5f
            for (col in -1..5) {
                val cx = col * 13f + rowOff + (rng.nextFloat() - 0.5f) * 3.5f
                val cy = row * 12f + (rng.nextFloat() - 0.5f) * 3.0f
                val r = 7.2f + rng.nextFloat() * 1.8f
                c.paintCircle64(tid, cx + 1.0f, cy + 1.4f, r, deep)
                c.paintCircle64(tid, cx, cy, r - 0.9f, shadow)
                c.paintCircle64(tid, cx - 0.7f, cy - 0.9f, r - 2.0f, mid)
                // Inner sculpted curl crescent
                c.paintLine64(tid, cx - 2.4f, cy - 2.4f, cx + 1.6f, cy - 2.8f, 1.8f, hi)
                c.paintCircle64(tid, cx - 1.8f, cy - 2.1f, 2.0f, hi)
                // Tiny curl pocket crease
                c.paintLine64(tid, cx + 0.4f, cy + 1.6f, cx + 2.5f, cy + 0.6f, 0.9f, deep)
                // Plush dome relief + central curl dimple
                c.paintHeightDome64(tid, cx, cy, r, 0.24f, 0.92f)
                c.paintHeightLine64(tid, cx + 0.4f, cy + 1.6f, cx + 2.5f, cy + 0.6f, 0.9f, 0.28f)
            }
        }
        c.paintBevel64(tid, hi, deep, 2)
    }

    /** Detailed rose-peach pig hide with skin folds, directional bristle strokes, and blush mottling. */
    private fun paintPigSkin(c: AtlasCanvas, tid: Int) {
        val deep = 0xFFC76B86.toInt()
        val shadow = 0xFFDF86A1.toInt()
        val mid = 0xFFF3A4BC.toInt()
        val hi = 0xFFFDD0DE.toInt()

        c.fillCelBands(tid, shadow, mid, hi, 1332, period = 4)
        c.fillHeightBands(tid, 1332, period = 4, base = 0.50f, amp = 0.05f)
        // Soft blush tonal mottling (flush in height)
        for ((bx, by, br, col) in listOf(
            listOf(15f, 16f, 10f, lerpColor(mid, hi, 0.55f)),
            listOf(48f, 22f, 9f, lerpColor(mid, shadow, 0.45f)),
            listOf(22f, 47f, 11f, lerpColor(mid, shadow, 0.40f)),
            listOf(50f, 50f, 8f, lerpColor(mid, hi, 0.50f)),
        )) {
            c.paintCircle64(tid, bx as Float, by as Float, br as Float, col as Int)
        }
        // Subtle painted skin creases
        c.paintLine64(tid, 6f, 28f, 26f, 31f, 1.4f, deep)
        c.paintLine64(tid, 6f, 26.8f, 26f, 29.8f, 0.9f, hi)
        c.paintLine64(tid, 36f, 40f, 58f, 37f, 1.3f, deep)
        c.paintLine64(tid, 36f, 38.8f, 58f, 35.8f, 0.9f, hi)
        c.paintHeightLine64(tid, 6f, 28f, 26f, 31f, 1.5f, 0.24f)
        c.paintHeightLine64(tid, 6f, 26.6f, 26f, 29.6f, 1.2f, 0.68f)
        c.paintHeightLine64(tid, 36f, 40f, 58f, 37f, 1.5f, 0.24f)
        c.paintHeightLine64(tid, 36f, 38.6f, 58f, 35.6f, 1.2f, 0.68f)
        // Fine sparse pig bristles
        val rng = Random(1332)
        for (i in 0 until 28) {
            val sx = rng.nextFloat() * 58f + 3f
            val sy = rng.nextFloat() * 58f + 3f
            val dx = (rng.nextFloat() - 0.3f) * 3f
            c.paintLine64(tid, sx, sy, sx + dx, sy + 3.8f, 0.8f, if (i % 2 == 0) deep else warmHighlight(hi, 0.3f))
            c.paintHeightLine64(tid, sx, sy, sx + dx, sy + 3.8f, 0.8f, if (i % 2 == 0) 0.42f else 0.64f)
        }
        // Tiny warm mud-tinted bottom rim speckles for natural grounding
        for ((mx, my, mr) in listOf(Triple(10f, 59f, 2.2f), Triple(28f, 60f, 1.6f), Triple(49f, 58f, 2.0f))) {
            c.paintCircle64(tid, mx, my, mr, 0xFF9C6D63.toInt())
        }
        c.paintBevel64(tid, hi, deep, 2)
    }

    /** Layered scalloped white/ivory chicken feathers with cool slate under-shadows and quill highlights. */
    private fun paintChickenPlumage(c: AtlasCanvas, tid: Int) {
        val line = 0xFFB8C4D4.toInt()
        val shadow = 0xFFD9E2EC.toInt()
        val mid = 0xFFF1F5F9.toInt()
        val hi = 0xFFFFFFFF.toInt()
        val warmTip = 0xFFFFFBF2.toInt()

        c.fillCelBands(tid, shadow, mid, hi, 1333, period = 4)
        c.clearHeightTile(tid, 0.26f)
        for (row in 0..5) {
            val cy = row * 11.5f + 2f
            val off = if (row % 2 == 0) 0f else 8f
            for (col in -1..4) {
                val cx = col * 16f + off + 8f
                val ox = floatArrayOf(cx - 8.5f, cx + 8.5f, cx + 7.2f, cx, cx - 7.2f)
                val oy = floatArrayOf(cy - 6f, cy - 6f, cy + 4f, cy + 9.2f, cy + 4f)
                val mx = floatArrayOf(cx - 7.2f, cx + 7.2f, cx + 6.0f, cx, cx - 6.0f)
                val my = floatArrayOf(cy - 6f, cy - 6f, cy + 3f, cy + 7.6f, cy + 3f)
                c.paintPoly64(tid, ox, oy, line)
                c.paintPoly64(tid, mx, my, shadow)
                c.paintPoly64(
                    tid,
                    floatArrayOf(cx - 6.2f, cx + 6.2f, cx + 4.8f, cx - 0.5f, cx - 4.8f),
                    floatArrayOf(cy - 6f, cy - 6f, cy + 1.5f, cy + 5.8f, cy + 1.5f),
                    if ((row + col) % 2 == 0) mid else warmTip,
                )
                // Central feather quill & sunlit barb glint
                c.paintLine64(tid, cx, cy - 5f, cx, cy + 5.5f, 0.9f, shadow)
                c.paintLine64(tid, cx - 3.2f, cy - 1.5f, cx - 0.8f, cy + 3.2f, 1.1f, hi)
                // Layered feather shingle relief + central raised quill
                c.paintHeightPoly64(tid, ox, oy, 0.24f)
                c.paintHeightPoly64(tid, mx, my, 0.72f)
                c.paintHeightLine64(tid, cx, cy - 5f, cx, cy + 5.5f, 1.1f, 0.90f)
            }
        }
        c.paintBevel64(tid, hi, line, 2)
    }

    /** Fluffy charcoal-slate and snow-white panda fur with hand-painted tufted band transition. */
    private fun paintPandaCoat(c: AtlasCanvas, tid: Int) {
        val whiteDeep = 0xFFCBD5E1.toInt()
        val whiteMid = 0xFFF1F5F9.toInt()
        val whiteHi = 0xFFFFFFFF.toInt()
        val furBlack = 0xFF141821.toInt()
        val furCharcoal = 0xFF232A38.toInt()
        val furRim = 0xFF3E4A5E.toInt()

        c.fillCelBands(tid, whiteDeep, whiteMid, whiteHi, 1334, period = 4)
        c.fillHeightBands(tid, 1334, period = 4, base = 0.50f, amp = 0.06f)
        val rng = Random(1334)
        // White belly/flank brushed fur tufts (black saddle marking stays flush in height)
        for (i in 0 until 32) {
            val sx = rng.nextFloat() * 62f + 1f
            val sy = 22f + rng.nextFloat() * 40f
            val dx = (rng.nextFloat() - 0.5f) * 2.5f
            c.paintLine64(tid, sx, sy, sx + dx, sy + 5.5f, 1.2f, if (i % 3 == 0) whiteHi else whiteDeep)
            c.paintHeightLine64(tid, sx, sy, sx + dx, sy + 5.5f, 1.3f, if (i % 2 == 0) 0.70f else 0.34f)
        }
        // Dark shoulder/saddle band with jagged tufted fur edge instead of flat rectangle
        c.paintRect64(tid, 0f, 0f, 64f, 20f, 0f, furBlack)
        for (i in 0 until 26) {
            val sx = rng.nextFloat() * 64f
            val sy = rng.nextFloat() * 18f
            val dx = (rng.nextFloat() - 0.5f) * 2.4f
            c.paintLine64(tid, sx, sy, sx + dx, sy + 6f, 1.3f, if (i % 3 == 0) furRim else furCharcoal)
            c.paintHeightLine64(tid, sx, sy, sx + dx, sy + 6f, 1.3f, if (i % 2 == 0) 0.70f else 0.34f)
        }
        // Overlapping jagged fur fringe along y = 18..28
        var x = -2f
        while (x < 66f) {
            val w = 5.5f + rng.nextFloat() * 3.5f
            val tipY = 22f + rng.nextFloat() * 7.5f
            c.paintPoly64(tid, floatArrayOf(x, x + w, x + w * 0.5f), floatArrayOf(17f, 17f, tipY), furBlack)
            c.paintLine64(tid, x + w * 0.35f, 18f, x + w * 0.5f, tipY - 1.2f, 1.0f, furCharcoal)
            c.paintHeightLine64(tid, x + w * 0.35f, 18f, x + w * 0.5f, tipY - 1.2f, 1.1f, 0.66f)
            x += w * 0.72f
        }
        // White tuft highlights pushing up softly over edge
        for (i in 0 until 10) {
            val tx = i * 6.5f + 2f
            c.paintLine64(tid, tx, 27f + (i % 3) * 1.6f, tx + 0.8f, 34f, 1.4f, whiteHi)
            c.paintHeightLine64(tid, tx, 27f + (i % 3) * 1.6f, tx + 0.8f, 34f, 1.3f, 0.70f)
        }
        c.paintBevel64(tid, furRim, whiteDeep, 2)
    }

    /** Glossy amphibious emerald skin with shadow-rimmed mottled spots and wet diagonal glints. */
    private fun paintFrogSkin(c: AtlasCanvas, tid: Int) {
        val deep = 0xFF14532D.toInt()
        val dark = 0xFF15803D.toInt()
        val mid = 0xFF22C55E.toInt()
        val hi = 0xFF86EFAC.toInt()
        val bellyTint = 0xFFD9F99D.toInt()

        c.fillCelBands(tid, dark, mid, lerpColor(mid, hi, 0.55f), 1335, period = 3)
        c.fillHeightBands(tid, 1335, period = 3, base = 0.48f, amp = 0.05f)
        // Pale warm-olive lower sheen hinting at amphibian underbelly
        c.paintPoly64(
            tid,
            floatArrayOf(0f, 64f, 64f, 0f),
            floatArrayOf(52f, 48f, 64f, 64f),
            lerpColor(mid, bellyTint, 0.38f),
        )
        // Organic mottled olive/emerald frog spots & subtle wart bumps
        for ((fx, fy, fr) in listOf(
            Triple(15f, 17f, 6.2f),
            Triple(42f, 13f, 4.6f),
            Triple(48f, 34f, 6.8f),
            Triple(22f, 41f, 5.2f),
            Triple(10f, 52f, 3.6f),
            Triple(36f, 50f, 4.0f),
        )) {
            c.paintCircle64(tid, fx + 0.8f, fy + 1.1f, fr + 1.2f, deep)
            c.paintCircle64(tid, fx, fy, fr, dark)
            c.paintCircle64(tid, fx - fr * 0.25f, fy - fr * 0.25f, fr * 0.38f, mid)
            c.paintCircle64(tid, fx - fr * 0.32f, fy - fr * 0.35f, fr * 0.18f, hi)
            c.paintHeightDome64(tid, fx, fy, fr * 0.92f, 0.46f, 0.78f)
        }
        // Wet glossy specular streaks
        c.paintLine64(tid, 6f, 26f, 22f, 10f, 2.2f, 0xFFDCFCE7.toInt())
        c.paintLine64(tid, 32f, 42f, 46f, 28f, 1.8f, hi)
        c.paintBevel64(tid, hi, deep, 2)
    }

    /** Thick wind-swept arctic fur coat with glacial blue-slate under-layers and crisp snow tips. */
    private fun paintPolarCoat(c: AtlasCanvas, tid: Int) {
        val iceShadow = 0xFF9FB4C9.toInt()
        val blueMid = 0xFFCBD9E8.toInt()
        val snowMid = 0xFFEAF2FA.toInt()
        val whiteHi = 0xFFFFFFFF.toInt()

        c.fillCelBands(tid, blueMid, snowMid, whiteHi, 1336, period = 4)
        c.fillHeightBands(tid, 1336, period = 4, base = 0.44f, amp = 0.08f)
        val rng = Random(1336)
        // Layered wind-swept thick arctic tufts
        for (i in 0 until 54) {
            val sx = rng.nextFloat() * 64f
            val sy = rng.nextFloat() * 58f
            val dx = 2.0f + rng.nextFloat() * 3.8f
            val dy = 5.5f + rng.nextFloat() * 5.0f
            c.paintLine64(tid, sx + 0.9f, sy + 1.2f, sx + dx + 0.9f, sy + dy + 1.2f, 2.0f, iceShadow)
            c.paintLine64(tid, sx, sy, sx + dx, sy + dy, 1.6f, if (i % 3 == 0) whiteHi else snowMid)
            c.paintHeightLine64(tid, sx + 0.9f, sy + 1.2f, sx + dx + 0.9f, sy + dy + 1.2f, 1.8f, 0.28f)
            c.paintHeightLine64(tid, sx, sy, sx + dx, sy + dy, 1.7f, 0.80f)
            if (i % 4 == 0) {
                c.paintLine64(tid, sx - 0.5f, sy, sx + dx * 0.55f - 0.5f, sy + dy * 0.55f, 1.0f, whiteHi)
            }
        }
        c.paintBevel64(tid, whiteHi, iceShadow, 2)
    }

    /** Pointed overlapping obsidian dragon armor scales with violet bevel ridges and arcane seams. */
    private fun paintDragonScale(c: AtlasCanvas, tid: Int) {
        val voidInk = 0xFF0E0B1A.toInt()
        val obsidian = 0xFF1D1730.toInt()
        val violetRim = 0xFF5B21B6.toInt()
        val amethyst = 0xFF9333EA.toInt()
        val magentaHi = 0xFFE879F9.toInt()

        c.clearTile(tid, voidInk)
        c.clearHeightTile(tid, 0.14f)
        for (row in -1..5) {
            val cy = row * 12.5f + 4f
            val off = if (row % 2 == 0) 0f else 8f
            for (col in -1..5) {
                val cx = col * 16f + off + 8f
                // Pointed shield/diamond armor scale outline
                val ox = floatArrayOf(cx, cx + 8.6f, cx + 6.4f, cx, cx - 6.4f, cx - 8.6f)
                val oy = floatArrayOf(cy - 8.8f, cy - 2.6f, cy + 5.2f, cy + 9.4f, cy + 5.2f, cy - 2.6f)
                c.paintPoly64(tid, ox, oy, violetRim)
                // Inner beveled obsidian facet
                val ix = floatArrayOf(cx, cx + 6.8f, cx + 5.0f, cx, cx - 5.0f, cx - 6.8f)
                val iy = floatArrayOf(cy - 7.0f, cy - 1.8f, cy + 4.0f, cy + 7.4f, cy + 4.0f, cy - 1.8f)
                c.paintPoly64(tid, ix, iy, obsidian)
                // Left sunlit half-facet for crisp 3D cel relief
                val lx = floatArrayOf(cx, cx, cx - 5.0f, cx - 6.6f)
                val ly = floatArrayOf(cy - 6.8f, cy + 7.0f, cy + 3.8f, cy - 1.8f)
                c.paintPoly64(tid, lx, ly, lerpColor(obsidian, violetRim, 0.36f))
                // Center raised keel ridge & iridescent specular glint
                c.paintLine64(tid, cx, cy - 6.2f, cx, cy + 6.2f, 1.1f, amethyst)
                c.paintLine64(tid, cx - 3.6f, cy - 3.6f, cx - 0.6f, cy - 5.8f, 1.2f, magentaHi)
                if ((row + col) % 3 == 0) {
                    c.paintCircle64(tid, cx, cy + 8.6f, 1.1f, magentaHi)
                }
                // Armor scale relief: recessed rim, raised plate, crisp central keel
                c.paintHeightPoly64(tid, ox, oy, 0.32f)
                c.paintHeightPoly64(tid, ix, iy, 0.78f)
                c.paintHeightLine64(tid, cx, cy - 6.2f, cx, cy + 6.8f, 1.3f, 0.98f)
            }
        }
        c.paintBevel64(tid, amethyst, voidInk, 2)
    }

    /** Sleek glossy slate-blue dolphin skin with sea-mist underbelly wave sheen and water glints. */
    private fun paintDolphinSkin(c: AtlasCanvas, tid: Int) {
        val deep = 0xFF2E5470.toInt()
        val mid = 0xFF4D7EA1.toInt()
        val sky = 0xFF7FB3D5.toInt()
        val belly = 0xFFD9ECF7.toInt()
        val spec = 0xFFF4FBFF.toInt()

        c.fillCelBands(tid, deep, mid, sky, 244, period = 3)
        c.fillHeightBands(tid, 244, period = 3, base = 0.50f, amp = 0.04f)
        // Curved sleek underbelly countershading wave (flush in height)
        c.paintPoly64(
            tid,
            floatArrayOf(0f, 18f, 40f, 64f, 64f, 0f),
            floatArrayOf(46f, 42f, 47f, 40f, 64f, 64f),
            belly,
        )
        c.paintLine64(tid, 0f, 46f, 18f, 42f, 1.6f, lerpColor(sky, belly, 0.5f))
        c.paintLine64(tid, 18f, 42f, 40f, 47f, 1.6f, lerpColor(sky, belly, 0.5f))
        c.paintLine64(tid, 40f, 47f, 64f, 40f, 1.6f, lerpColor(sky, belly, 0.5f))

        // Glossy wet-water highlight bands
        c.paintLine64(tid, 4f, 18f, 52f, 8f, 3.6f, sky)
        c.paintLine64(tid, 8f, 16.5f, 46f, 9f, 1.6f, spec)
        c.paintLine64(tid, 14f, 28f, 42f, 22f, 1.2f, lerpColor(sky, spec, 0.65f))
        // Subtle ocean rake markings / playful freckles (faintly recessed)
        for ((rx, ry) in listOf(22f to 34f, 26f to 36f, 48f to 27f, 51f to 29f)) {
            c.paintLine64(tid, rx, ry, rx + 5f, ry + 1.2f, 0.9f, deep)
            c.paintHeightLine64(tid, rx, ry, rx + 5f, ry + 1.2f, 1.0f, 0.34f)
        }
        c.paintBevel64(tid, spec, deep, 2)
    }

    /** Vibrant tropical parrot plumage layering scarlet, emerald, cobalt, and sunlit gold feathers. */
    private fun paintParrotPlumage(c: AtlasCanvas, tid: Int) {
        val outline = 0xFF1E293B.toInt()
        val rowPalettes = listOf(
            Triple(0xFF991B1B.toInt(), 0xFFDC2626.toInt(), 0xFFFCA5A5.toInt()), // Scarlet
            Triple(0xFF991B1B.toInt(), 0xFFEF4444.toInt(), 0xFFFDE047.toInt()), // Scarlet -> Gold tips
            Triple(0xFF047857.toInt(), 0xFF10B981.toInt(), 0xFF86EFAC.toInt()), // Emerald
            Triple(0xFF1D4ED8.toInt(), 0xFF2563EB.toInt(), 0xFF60A5FA.toInt()), // Cobalt
            Triple(0xFF1E3A8A.toInt(), 0xFF3B82F6.toInt(), 0xFF93C5FD.toInt()), // Royal Azure
        )
        c.clearTile(tid, 0xFF7F1D1D.toInt())
        c.clearHeightTile(tid, 0.24f)
        for (row in 0..4) {
            val (dark, mid, hi) = rowPalettes[row]
            val cy = row * 13f + 5f
            val off = if (row % 2 == 0) 0f else 8f
            for (col in -1..4) {
                val cx = col * 16f + off + 8f
                val ox = floatArrayOf(cx - 8.5f, cx + 8.5f, cx + 6.8f, cx, cx - 6.8f)
                val oy = floatArrayOf(cy - 7f, cy - 7f, cy + 5f, cy + 10.5f, cy + 5f)
                val mx = floatArrayOf(cx - 7.1f, cx + 7.1f, cx + 5.6f, cx, cx - 5.6f)
                val my = floatArrayOf(cy - 7f, cy - 7f, cy + 3.8f, cy + 8.8f, cy + 3.8f)
                c.paintPoly64(tid, ox, oy, outline)
                c.paintPoly64(tid, mx, my, dark)
                c.paintPoly64(
                    tid,
                    floatArrayOf(cx - 5.8f, cx + 5.8f, cx + 4.4f, cx, cx - 4.4f),
                    floatArrayOf(cy - 6.5f, cy - 6.5f, cy + 2.5f, cy + 6.6f, cy + 2.5f),
                    mid,
                )
                // Bright cel barb highlight & central quill
                c.paintLine64(tid, cx, cy - 5.5f, cx, cy + 6.0f, 1.0f, dark)
                c.paintLine64(tid, cx - 3.5f, cy - 2f, cx - 0.8f, cy + 3.8f, 1.4f, hi)
                c.paintHeightPoly64(tid, ox, oy, 0.22f)
                c.paintHeightPoly64(tid, mx, my, 0.74f)
                c.paintHeightLine64(tid, cx, cy - 5.5f, cx, cy + 6.0f, 1.1f, 0.92f)
            }
        }
        c.paintBevel64(tid, 0xFFFDE047.toInt(), outline, 2)
    }

    /** Taut Ender Void Dragon wing membrane with dark plum folds, obsidian ribs, and luminous veins. */
    private fun paintDragonWing(c: AtlasCanvas, tid: Int) {
        val base = 0xFF1A102E.toInt()
        val fold = 0xFF2E1A52.toInt()
        val ribDark = 0xFF0B0814.toInt()
        val ribHi = 0xFF581C87.toInt()
        val veinGlow = 0xFFC084FC.toInt()
        val veinHot = 0xFFF5D0FE.toInt()

        c.fillCelBands(tid, base, fold, lerpColor(fold, ribHi, 0.35f), 246, period = 4)
        c.fillHeightBands(tid, 246, period = 4, base = 0.26f, amp = 0.05f)
        // Stretched membrane folds & radiating luminous veins
        for (i in 0..3) {
            val tx = 14f + i * 16f
            c.paintPoly64(
                tid,
                floatArrayOf(0f, tx, tx + 9f),
                floatArrayOf(0f, 64f, 64f),
                lerpColor(base, fold, if (i % 2 == 0) 0.7f else 0.15f),
            )
            c.paintHeightPoly64(tid, floatArrayOf(0f, tx, tx + 9f), floatArrayOf(0f, 64f, 64f), if (i % 2 == 0) 0.34f else 0.18f)
            // Subtle magenta arcane vein inside membrane bay
            c.paintLine64(tid, 4f, 6f, tx + 2f, 58f, 1.6f, veinGlow)
            c.paintLine64(tid, 6f, 8f, tx + 2.5f, 54f, 0.7f, veinHot)
            c.paintHeightLine64(tid, 4f, 6f, tx + 2f, 58f, 1.4f, 0.44f)
        }
        // Sculpted obsidian wing-bone ribs radiating diagonally
        val ribEnds = listOf(64f to 16f, 62f to 42f, 44f to 64f, 18f to 64f)
        for ((ex, ey) in ribEnds) {
            c.paintLine64(tid, 0f, 0f, ex, ey, 4.4f, ribDark)
            c.paintLine64(tid, 0f, 0f, ex, ey, 1.8f, ribHi)
            c.paintHeightLine64(tid, 0f, 0f, ex, ey, 4.2f, 0.88f)
            c.paintHeightLine64(tid, 0f, 0f, ex, ey, 1.8f, 0.98f)
        }
        // Leading-edge wing spar armor
        c.paintRect64(tid, 0f, 0f, 64f, 6f, 0f, ribDark)
        c.paintLine64(tid, 0f, 2f, 64f, 2f, 1.4f, veinGlow)
        c.paintHeightRect64(tid, 0f, 0f, 64f, 6f, 0f, 0.96f)
        c.paintBevel64(tid, veinGlow, ribDark, 2)
    }

    /** Moss Golem armor: ancient cracked temple stone draped in cel-shaded moss cushions and vines. */
    private fun paintBossMossHide(c: AtlasCanvas, tid: Int) {
        val stoneDark = 0xFF3E454A.toInt()
        val stoneMid = 0xFF606A70.toInt()
        val stoneHi = 0xFF8B979E.toInt()
        val mossDark = 0xFF1F5726.toInt()
        val mossMid = 0xFF3E8E3A.toInt()
        val mossHi = 0xFF84CC16.toInt()
        val rune = 0xFF6EE7B7.toInt()

        c.fillCelBands(tid, stoneDark, stoneMid, stoneHi, 247, period = 4)
        c.fillHeightBands(tid, 247, period = 4, base = 0.60f, amp = 0.10f)
        // Carved ancient slab seams
        c.paintLine64(tid, 0f, 32f, 64f, 32f, 2.8f, coolShadow(stoneDark, 0.35f))
        c.paintLine64(tid, 32f, 0f, 32f, 32f, 2.8f, coolShadow(stoneDark, 0.35f))
        c.paintLine64(tid, 16f, 32f, 16f, 64f, 2.6f, coolShadow(stoneDark, 0.35f))
        c.paintLine64(tid, 48f, 32f, 48f, 64f, 2.6f, coolShadow(stoneDark, 0.35f))
        c.paintHeightLine64(tid, 0f, 32f, 64f, 32f, 2.8f, 0.14f)
        c.paintHeightLine64(tid, 32f, 0f, 32f, 32f, 2.8f, 0.14f)
        c.paintHeightLine64(tid, 16f, 32f, 16f, 64f, 2.6f, 0.14f)
        c.paintHeightLine64(tid, 48f, 32f, 48f, 64f, 2.6f, 0.14f)
        // Glowing forest spirit rune in center (carved channel)
        c.paintLine64(tid, 32f, 14f, 22f, 24f, 2.0f, rune)
        c.paintLine64(tid, 32f, 14f, 42f, 24f, 2.0f, rune)
        c.paintCircle64(tid, 32f, 24f, 3.0f, 0xFFD1FAE5.toInt())
        c.paintHeightLine64(tid, 32f, 14f, 22f, 24f, 2.0f, 0.28f)
        c.paintHeightLine64(tid, 32f, 14f, 42f, 24f, 2.0f, 0.28f)
        c.paintHeightDome64(tid, 32f, 24f, 3.4f, 0.28f, 0.88f)

        // Lush overhanging cel-shaded moss cushions & hanging vines
        val rng = Random(247)
        for (i in 0 until 9) {
            val mx = i * 7.5f + 2f
            val my = 4f + rng.nextFloat() * 7f
            val r = 5.5f + rng.nextFloat() * 3.0f
            c.paintCircle64(tid, mx, my + 2.2f, r, mossDark)
            c.paintCircle64(tid, mx, my, r - 0.8f, mossMid)
            c.paintCircle64(tid, mx - 1.5f, my - 1.8f, r * 0.42f, mossHi)
            c.paintHeightDome64(tid, mx, my, r, 0.60f, 0.96f)
        }
        for ((vx, vh) in listOf(10f to 36f, 26f to 22f, 52f to 42f)) {
            c.paintLine64(tid, vx, 8f, vx + 1.5f, vh, 2.4f, mossDark)
            c.paintLine64(tid, vx - 0.5f, 8f, vx + 1.0f, vh - 2f, 1.4f, mossMid)
            c.paintCircle64(tid, vx + 1f, vh, 2.6f, mossHi)
            c.paintHeightLine64(tid, vx, 8f, vx + 1.5f, vh, 2.2f, 0.86f)
            c.paintHeightDome64(tid, vx + 1f, vh, 2.8f, 0.72f, 0.94f)
        }
        // Bottom mossy corner clumps
        c.paintCircle64(tid, 8f, 56f, 9f, mossDark)
        c.paintCircle64(tid, 8f, 54f, 7f, mossMid)
        c.paintCircle64(tid, 56f, 58f, 8f, mossDark)
        c.paintCircle64(tid, 56f, 56f, 6f, mossMid)
        c.paintHeightDome64(tid, 8f, 54f, 8.5f, 0.60f, 0.96f)
        c.paintHeightDome64(tid, 56f, 56f, 7.5f, 0.60f, 0.96f)
        c.paintBevel64(tid, stoneHi, stoneDark, 3)
    }

    /** Iron Warden armor: heavy riveted forged-steel plates with cyan energy seams and battle notches. */
    private fun paintBossIronPlate(c: AtlasCanvas, tid: Int) {
        val deep = 0xFF334155.toInt()
        val dark = 0xFF4F6075.toInt()
        val mid = 0xFF8C9EB3.toInt()
        val hi = 0xFFD6E2EE.toInt()
        val spec = 0xFFF8FAFC.toInt()
        val cyan = 0xFF38BDF8.toInt()
        val cyanHi = 0xFFE0F2FE.toInt()

        c.fillCelBands(tid, dark, mid, lerpColor(mid, hi, 0.4f), 248, period = 4)
        c.fillHeightBands(tid, 248, period = 4, base = 0.74f, amp = 0.04f)
        // Diagonal cel forged specular sheen
        c.paintLine64(tid, 4f, 56f, 56f, 4f, 5.2f, hi)
        c.paintLine64(tid, 12f, 58f, 58f, 12f, 2.0f, spec)

        // Recessed heavy armor seam cross with glowing sentinel core strip
        c.paintRect64(tid, 0f, 29f, 64f, 35f, 0f, deep)
        c.paintLine64(tid, 4f, 32f, 60f, 32f, 1.8f, cyan)
        c.paintLine64(tid, 18f, 32f, 46f, 32f, 0.9f, cyanHi)
        c.paintRect64(tid, 29f, 0f, 35f, 64f, 0f, deep)
        c.paintLine64(tid, 32f, 4f, 32f, 60f, 1.4f, lerpColor(deep, cyan, 0.7f))
        c.paintHeightRect64(tid, 0f, 29f, 64f, 35f, 0f, 0.14f)
        c.paintHeightRect64(tid, 29f, 0f, 35f, 64f, 0f, 0.14f)

        // Corner steel rivets with sunlit glint
        for ((rx, ry) in listOf(
            9f to 9f, 23f to 9f, 41f to 9f, 55f to 9f,
            9f to 23f, 55f to 23f,
            9f to 41f, 55f to 41f,
            9f to 55f, 23f to 55f, 41f to 55f, 55f to 55f,
        )) {
            c.paintCircle64(tid, rx + 0.7f, ry + 0.9f, 2.6f, deep)
            c.paintCircle64(tid, rx, ry, 2.2f, hi)
            c.paintCircle64(tid, rx - 0.7f, ry - 0.7f, 0.9f, spec)
            c.paintHeightDome64(tid, rx, ry, 2.8f, 0.74f, 1.0f)
        }
        // Subtle battle gouge
        c.paintLine64(tid, 12f, 14f, 24f, 22f, 1.5f, deep)
        c.paintLine64(tid, 12.6f, 15.2f, 24.6f, 23.2f, 0.8f, spec)
        c.paintHeightLine64(tid, 12f, 14f, 24f, 22f, 1.6f, 0.24f)
        c.paintBevel64(tid, spec, deep, 3)
    }

    /** Tide Leviathan armor: overlapping prismarine-aqua serpent scales with bioluminescent rims. */
    private fun paintBossTideScale(c: AtlasCanvas, tid: Int) {
        val abyss = 0xFF0A3A40.toInt()
        val deepTeal = 0xFF0F766E.toInt()
        val prism = 0xFF14B8A6.toInt()
        val aqua = 0xFF5EEAD4.toInt()
        val glint = 0xFFCCFBF1.toInt()
        val coral = 0xFFF59E0B.toInt()

        c.clearTile(tid, abyss)
        c.clearHeightTile(tid, 0.16f)
        for (row in -1..5) {
            val cy = row * 12.5f + 5f
            val off = if (row % 2 == 0) 0f else 8f
            for (col in -1..5) {
                val cx = col * 16f + off + 8f
                c.paintCircle64(tid, cx, cy, 9.2f, abyss)
                c.paintCircle64(tid, cx, cy - 0.8f, 8.0f, deepTeal)
                c.paintCircle64(tid, cx, cy - 1.6f, 6.4f, prism)
                // Bioluminescent lower wave rim arc
                c.paintLine64(tid, cx - 4.4f, cy + 3.4f, cx, cy + 5.6f, 1.4f, aqua)
                c.paintLine64(tid, cx, cy + 5.6f, cx + 4.4f, cy + 3.4f, 1.4f, aqua)
                // Sunlit sea-glass top glint
                c.paintCircle64(tid, cx - 2.0f, cy - 3.0f, 1.8f, glint)
                if ((row + col) % 5 == 0) {
                    c.paintCircle64(tid, cx, cy - 0.6f, 1.6f, coral)
                }
                c.paintHeightDome64(tid, cx, cy - 0.8f, 8.8f, 0.18f, 0.90f)
                c.paintHeightLine64(tid, cx - 4.4f, cy + 3.4f, cx, cy + 5.6f, 1.3f, 0.96f)
                c.paintHeightLine64(tid, cx, cy + 5.6f, cx + 4.4f, cy + 3.4f, 1.3f, 0.96f)
            }
        }
        c.paintBevel64(tid, aqua, abyss, 2)
    }

    /** Cinder Warlord armor: charred basalt plates split by glowing molten orange-amber fissures. */
    private fun paintBossCinderCrust(c: AtlasCanvas, tid: Int) {
        val ash = 0xFF1F1616.toInt()
        val charMid = 0xFF3A2422.toInt()
        val emberEdge = 0xFF7C2D12.toInt()
        val magmaRed = 0xFFEA580C.toInt()
        val magmaGold = 0xFFFACC15.toInt()
        val magmaHot = 0xFFFFFBEB.toInt()

        c.fillCelBands(tid, ash, charMid, lerpColor(charMid, emberEdge, 0.45f), 250, period = 4)
        c.fillHeightBands(tid, 250, period = 4, base = 0.80f, amp = 0.08f)
        // Diagonal glowing magma crack network (deeply recessed fissures between armor plates)
        val cracks = listOf(
            listOf(4f to 0f, 18f to 22f, 34f to 30f, 52f to 16f, 64f to 18f),
            listOf(34f to 30f, 28f to 48f, 44f to 64f),
            listOf(0f to 40f, 16f to 38f, 28f to 48f),
            listOf(52f to 16f, 58f to 44f, 64f to 52f),
        )
        for (path in cracks) {
            for (i in 0 until path.lastIndex) {
                val (x0, y0) = path[i]
                val (x1, y1) = path[i + 1]
                c.paintLine64(tid, x0, y0, x1, y1, 5.6f, emberEdge)
                c.paintHeightLine64(tid, x0, y0, x1, y1, 5.4f, 0.34f)
            }
        }
        for (path in cracks) {
            for (i in 0 until path.lastIndex) {
                val (x0, y0) = path[i]
                val (x1, y1) = path[i + 1]
                c.paintLine64(tid, x0, y0, x1, y1, 3.4f, magmaRed)
                c.paintHeightLine64(tid, x0, y0, x1, y1, 3.2f, 0.14f)
            }
        }
        for (path in cracks) {
            for (i in 0 until path.lastIndex) {
                val (x0, y0) = path[i]
                val (x1, y1) = path[i + 1]
                c.paintLine64(tid, x0, y0, x1, y1, 1.5f, magmaGold)
            }
        }
        // White-hot magma junctions & rising ember sparks
        for ((hx, hy, hr) in listOf(Triple(34f, 30f, 2.2f), Triple(52f, 16f, 1.8f), Triple(28f, 48f, 1.8f))) {
            c.paintCircle64(tid, hx, hy, hr, magmaHot)
        }
        // Crisp beveled plate edge highlight
        c.paintBevel64(tid, magmaRed, ash, 3)
    }

    /** Void Sovereign armor: carved royal-obsidian exoskeleton carapace etched with luminous runes. */
    private fun paintBossVoidChitin(c: AtlasCanvas, tid: Int) {
        val abyss = 0xFF100820.toInt()
        val plate = 0xFF231342.toInt()
        val rim = 0xFF581C87.toInt()
        val violet = 0xFFA855F7.toInt()
        val fuchsia = 0xFFE879F9.toInt()
        val star = 0xFFFDF4FF.toInt()

        c.fillCelBands(tid, abyss, plate, lerpColor(plate, rim, 0.5f), 251, period = 4)
        c.fillHeightBands(tid, 251, period = 4, base = 0.34f, amp = 0.06f)
        // Symmetrical carved sovereign diamond plate relief
        val ox = floatArrayOf(32f, 58f, 32f, 6f)
        val oy = floatArrayOf(4f, 32f, 60f, 32f)
        val ix = floatArrayOf(32f, 53f, 32f, 11f)
        val iy = floatArrayOf(9f, 32f, 55f, 32f)
        c.paintPoly64(tid, ox, oy, rim)
        c.paintPoly64(tid, ix, iy, plate)
        c.paintPoly64(tid, floatArrayOf(32f, 32f, 11f), floatArrayOf(9f, 55f, 32f), lerpColor(plate, rim, 0.42f))
        c.paintHeightPoly64(tid, ox, oy, 0.72f)
        c.paintHeightPoly64(tid, ix, iy, 0.90f)
        // Glowing arcane sovereign crown rune inside diamond (carved inlay)
        c.paintLine64(tid, 22f, 36f, 26f, 24f, 1.8f, fuchsia)
        c.paintLine64(tid, 26f, 24f, 32f, 32f, 1.8f, fuchsia)
        c.paintLine64(tid, 32f, 32f, 38f, 24f, 1.8f, fuchsia)
        c.paintLine64(tid, 38f, 24f, 42f, 36f, 1.8f, fuchsia)
        c.paintLine64(tid, 22f, 36f, 42f, 36f, 1.8f, violet)
        c.paintHeightLine64(tid, 22f, 36f, 26f, 24f, 1.8f, 0.44f)
        c.paintHeightLine64(tid, 26f, 24f, 32f, 32f, 1.8f, 0.44f)
        c.paintHeightLine64(tid, 32f, 32f, 38f, 24f, 1.8f, 0.44f)
        c.paintHeightLine64(tid, 38f, 24f, 42f, 36f, 1.8f, 0.44f)
        c.paintHeightLine64(tid, 22f, 36f, 42f, 36f, 1.8f, 0.44f)
        c.paintCircle64(tid, 32f, 18f, 2.6f, fuchsia)
        c.paintCircle64(tid, 32f, 18f, 1.3f, star)
        c.paintHeightDome64(tid, 32f, 18f, 3.0f, 0.80f, 1.0f)
        // Corner chevron armor inlays
        for ((cx, cy, sx, sy) in listOf(
            listOf(6f, 6f, 1f, 1f),
            listOf(58f, 6f, -1f, 1f),
            listOf(6f, 58f, 1f, -1f),
            listOf(58f, 58f, -1f, -1f),
        )) {
            val fx = cx as Float; val fy = cy as Float; val dx = sx as Float; val dy = sy as Float
            c.paintLine64(tid, fx, fy + dy * 12f, fx + dx * 12f, fy, 2.0f, violet)
            c.paintCircle64(tid, fx + dx * 3f, fy + dy * 3f, 1.4f, star)
            c.paintHeightLine64(tid, fx, fy + dy * 12f, fx + dx * 12f, fy, 2.0f, 0.72f)
        }
        c.paintBevel64(tid, fuchsia, abyss, 3)
    }

    private fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
