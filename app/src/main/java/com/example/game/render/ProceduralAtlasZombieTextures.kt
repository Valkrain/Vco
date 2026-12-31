package com.example.game.render

import com.example.game.core.CddaTileId
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.fillCelBands
import com.example.game.render.AtlasPainter.fillHeightBands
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hand-painted 64x64 cel-shaded zombie textures (color + heightmap for tangent-space normal
 * baking) matching [ProceduralAtlasMobTextures] and [ProceduralAtlasCddaTiles].
 *
 * Paints Shambler, Runner, Grabber, and Brute here and delegates Spitter, Shocker, Hulk,
 * and shared wound/pulp/bone details to [ProceduralAtlasMutantZombieTextures].
 */
internal object ProceduralAtlasZombieTextures {

    fun paint(c: AtlasCanvas) {
        paintShambler(c)
        paintRunner(c)
        paintGrabber(c)
        paintBrute(c)
        ProceduralAtlasMutantZombieTextures.paint(c)
        ProceduralAtlasCddaWildTextures.paint(c)
        ProceduralAtlasCddaExpansionTextures.paint(c)
    }

    // -------------------------------------------------------------------------
    // Shared Painting Helpers (consistent cel-shaded style + height relief)
    // -------------------------------------------------------------------------

    internal fun AtlasCanvas.paintPolyXY(tile: Int, pts: FloatArray, color: Int) {
        val n = pts.size / 2
        paintPoly64(tile, FloatArray(n) { pts[it * 2] }, FloatArray(n) { pts[it * 2 + 1] }, color)
    }

    internal fun AtlasCanvas.paintHeightPolyXY(tile: Int, pts: FloatArray, h: Float) {
        val n = pts.size / 2
        paintHeightPoly64(tile, FloatArray(n) { pts[it * 2] }, FloatArray(n) { pts[it * 2 + 1] }, h)
    }

    internal fun paintSkinBase(
        c: AtlasCanvas,
        tile: Int,
        dark: Int,
        mid: Int,
        light: Int,
        bruise: Int,
        vein: Int,
        seed: Int,
        veinCount: Int = 5,
    ) {
        c.fillCelBands(tile, dark, mid, light, seed, period = 4)
        c.fillHeightBands(tile, seed, period = 4, base = 0.52f, amp = 0.14f)
        val r = Random(seed * 31 + 7)
        for (i in 0 until 7) {
            val bx = 6f + r.nextFloat() * 52f
            val by = 6f + r.nextFloat() * 52f
            val br = 4.5f + r.nextFloat() * 6.5f
            c.paintCircle64(tile, bx, by, br, bruise, aa = 2.6f)
            c.paintHeightDome64(tile, bx, by, br, 0.50f, 0.42f)
        }
        for (i in 0 until veinCount) {
            var x = 6f + r.nextFloat() * 52f
            var y = 4f + r.nextFloat() * 56f
            var ang = r.nextFloat() * 6.283f
            repeat(3) {
                val len = 6f + r.nextFloat() * 8f
                val nx = (x + cos(ang) * len).coerceIn(3f, 61f)
                val ny = (y + sin(ang) * len).coerceIn(3f, 61f)
                c.paintLine64(tile, x, y, nx, ny, 1.3f, vein)
                c.paintHeightLine64(tile, x, y, nx, ny, 1.4f, 0.68f)
                x = nx
                y = ny
                ang += (r.nextFloat() - 0.5f) * 1.1f
            }
        }
        c.paintBevel64(tile, warmHighlight(light, 0.10f), coolShadow(dark, 0.18f), 2)
    }

    /** Paints sunken undead eye sockets aligned to ZombieRigRenderer's 3D alert eyes (~u=17,47, v=26). */
    internal fun paintEyeSockets(
        c: AtlasCanvas,
        tile: Int,
        socketOuter: Int,
        socketInner: Int,
        browHighlight: Int,
        socketY: Float = 26f,
        leftX: Float = 17.5f,
        rightX: Float = 46.5f,
        rx: Float = 7.8f,
        ry: Float = 6.2f,
    ) {
        for (ex in listOf(leftX, rightX)) {
            c.paintLine64(tile, ex - rx - 1.5f, socketY - ry - 1.8f, ex + rx + 1.5f, socketY - ry - 1.0f, 3.0f, browHighlight)
            c.paintHeightLine64(tile, ex - rx - 1.5f, socketY - ry - 1.8f, ex + rx + 1.5f, socketY - ry - 1.0f, 3.4f, 0.84f)
            c.paintRect64(tile, ex - rx, socketY - ry, ex + rx, socketY + ry, 4.0f, socketOuter)
            c.paintRect64(tile, ex - rx * 0.72f, socketY - ry * 0.68f, ex + rx * 0.72f, socketY + ry * 0.68f, 3.0f, socketInner)
            c.paintHeightRect64(tile, ex - rx, socketY - ry, ex + rx, socketY + ry, 3.5f, 0.22f)
        }
    }

    internal fun paintGrimaceMouth(
        c: AtlasCanvas,
        tile: Int,
        gumColor: Int,
        cavityColor: Int,
        toothColor: Int,
        yTop: Float = 43f,
        yBot: Float = 55f,
        xLeft: Float = 15f,
        xRight: Float = 49f,
        toothCount: Int = 6,
    ) {
        c.paintRect64(tile, xLeft - 2f, yTop - 2f, xRight + 2f, yBot + 2f, 4f, gumColor)
        c.paintRect64(tile, xLeft, yTop, xRight, yBot, 3f, cavityColor)
        c.paintHeightRect64(tile, xLeft, yTop, xRight, yBot, 3f, 0.20f)
        val span = xRight - xLeft - 4f
        val step = span / toothCount
        for (i in 0 until toothCount) {
            val tx = xLeft + 2.5f + i * step
            val topLen = if (i % 2 == 0) 4.4f else 3.2f
            val botLen = if (i % 2 == 1) 4.0f else 2.8f
            c.paintRect64(tile, tx, yTop + 0.6f, tx + step * 0.64f, yTop + topLen, 0.8f, toothColor)
            c.paintRect64(tile, tx + 0.6f, yBot - botLen, tx + step * 0.62f, yBot - 0.6f, 0.8f, coolShadow(toothColor, 0.14f))
            c.paintHeightRect64(tile, tx, yTop + 0.6f, tx + step * 0.64f, yTop + topLen, 0.8f, 0.78f)
        }
    }

    internal fun paintPantsBase(
        c: AtlasCanvas,
        tile: Int,
        dark: Int,
        mid: Int,
        light: Int,
        seamColor: Int,
        grimeColor: Int,
        tearSkin: Int?,
        seed: Int,
    ) {
        c.fillCelBands(tile, dark, mid, light, seed, period = 4)
        c.fillHeightBands(tile, seed, period = 4, base = 0.50f, amp = 0.10f)
        c.paintRect64(tile, 0f, 0f, 64f, 8f, 0f, coolShadow(dark, 0.20f))
        c.paintLine64(tile, 0f, 8.5f, 64f, 8.5f, 1.4f, seamColor)
        c.paintHeightRect64(tile, 0f, 0f, 64f, 8f, 0f, 0.70f)
        c.paintLine64(tile, 32f, 9f, 32f, 63f, 2.0f, coolShadow(dark, 0.22f))
        c.paintLine64(tile, 34f, 9f, 34f, 63f, 1.1f, seamColor)
        c.paintHeightLine64(tile, 32f, 9f, 32f, 63f, 2.2f, 0.34f)
        c.paintLine64(tile, 6f, 33f, 26f, 35f, 1.8f, coolShadow(dark, 0.16f))
        c.paintLine64(tile, 38f, 35f, 58f, 33f, 1.8f, coolShadow(dark, 0.16f))
        if (tearSkin != null) {
            c.paintPolyXY(tile, floatArrayOf(10f, 29f, 24f, 31f, 22f, 41f, 11f, 39f), coolShadow(dark, 0.35f))
            c.paintPolyXY(tile, floatArrayOf(12f, 31f, 22f, 32.5f, 20.5f, 39f, 12.5f, 37.5f), tearSkin)
            c.paintHeightPolyXY(tile, floatArrayOf(12f, 31f, 22f, 32.5f, 20.5f, 39f, 12.5f, 37.5f), 0.35f)
        }
        c.paintRect64(tile, 0f, 54f, 64f, 64f, 0f, grimeColor)
        c.paintLine64(tile, 0f, 53.5f, 64f, 55.5f, 2.4f, grimeColor)
        c.paintBevel64(tile, warmHighlight(light, 0.08f), coolShadow(dark, 0.24f), 2)
    }

    // -------------------------------------------------------------------------
    // 1. SHAMBLER (343..350) — Decayed civilian undead with flannel/denim/hoodie
    // -------------------------------------------------------------------------

    private fun paintShambler(c: AtlasCanvas) {
        // 343: Shambler Face
        val face = CddaTileId.ZOMBIE_SHAMBLER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF515E48.toInt(), mid = 0xFF6A7A5E.toInt(), light = 0xFF849474.toInt(),
            bruise = 0xFF3E493A.toInt(), vein = 0xFF3A4435.toInt(), seed = 4101, veinCount = 4,
        )
        c.paintRect64(face, 0f, 0f, 64f, 10f, 0f, 0xFF2B241E.toInt())
        c.paintPolyXY(face, floatArrayOf(0f, 9f, 18f, 15f, 30f, 9f, 44f, 14f, 64f, 8f, 64f, 0f, 0f, 0f), 0xFF3A3027.toInt())
        c.paintHeightRect64(face, 0f, 0f, 64f, 10f, 0f, 0.72f)
        c.paintCircle64(face, 11f, 39f, 6f, 0xFF45513E.toInt(), aa = 2.5f)
        c.paintCircle64(face, 53f, 39f, 6f, 0xFF45513E.toInt(), aa = 2.5f)
        c.paintPolyXY(face, floatArrayOf(32f, 29f, 28f, 38f, 36f, 38f), 0xFF353D31.toInt())
        c.paintHeightPolyXY(face, floatArrayOf(32f, 29f, 28f, 38f, 36f, 38f), 0.30f)
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF2B3228.toInt(), socketInner = 0xFF141813.toInt(),
            browHighlight = 0xFF8C9C7B.toInt(),
        )
        c.paintCircle64(face, 34f, 56f, 7f, 0xFF5B2527.toInt(), aa = 2.6f)
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF4A2525.toInt(), cavityColor = 0xFF1A0D0E.toInt(),
            toothColor = 0xFFD9CFAF.toInt(),
        )

        // 344 & 345: Shambler Skin & Pale Skin
        paintSkinBase(
            c, CddaTileId.ZOMBIE_SHAMBLER_SKIN,
            dark = 0xFF505E47.toInt(), mid = 0xFF697A5D.toInt(), light = 0xFF829474.toInt(),
            bruise = 0xFF424E3C.toInt(), vein = 0xFF364234.toInt(), seed = 4102, veinCount = 6,
        )
        paintSkinBase(
            c, CddaTileId.ZOMBIE_SHAMBLER_SKIN_PALE,
            dark = 0xFF6D6A56.toInt(), mid = 0xFF89846D.toInt(), light = 0xFFA29C84.toInt(),
            bruise = 0xFF565548.toInt(), vein = 0xFF484B3F.toInt(), seed = 4103, veinCount = 6,
        )

        // 346: Shambler Flannel Shirt
        run {
            val t = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_FLANNEL
            c.fillCelBands(t, 0xFF5E2225.toInt(), 0xFF7D2E32.toInt(), 0xFF973B3F.toInt(), 4104, period = 4)
            c.fillHeightBands(t, 4104, period = 4, base = 0.50f, amp = 0.09f)
            for (stripe in listOf(12f, 32f, 52f)) {
                c.paintRect64(t, stripe - 3f, 0f, stripe + 3f, 64f, 0f, 0xFF3C171B.toInt())
                c.paintRect64(t, 0f, stripe - 3f, 64f, stripe + 3f, 0f, 0xFF431A1E.toInt())
                c.paintLine64(t, stripe, 0f, stripe, 64f, 1.2f, 0xFFC08A4B.toInt())
                c.paintLine64(t, 0f, stripe, 64f, stripe, 1.2f, 0xFFC08A4B.toInt())
            }
            c.paintPolyXY(t, floatArrayOf(22f, 0f, 42f, 0f, 32f, 13f), 0xFF5A6850.toInt())
            c.paintLine64(t, 21f, 0f, 32f, 14f, 2.4f, 0xFF361417.toInt())
            c.paintLine64(t, 43f, 0f, 32f, 14f, 2.4f, 0xFF361417.toInt())
            c.paintPolyXY(t, floatArrayOf(18f, 26f, 45f, 31f, 42f, 46f, 20f, 42f), 0xFF281012.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(18f, 26f, 45f, 31f, 42f, 46f, 20f, 42f), 0.28f)
            for (ry in listOf(31f, 36.5f, 41.5f)) {
                c.paintLine64(t, 22f, ry, 41f, ry + 1.5f, 2.0f, 0xFFC9BE9E.toInt())
                c.paintHeightLine64(t, 22f, ry, 41f, ry + 1.5f, 2.0f, 0.72f)
            }
            c.paintBevel64(t, 0xFFA8494D.toInt(), 0xFF361316.toInt(), 2)
        }

        // 347: Shambler Denim Jacket
        run {
            val t = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_DENIM
            c.fillCelBands(t, 0xFF34495E.toInt(), 0xFF45607A.toInt(), 0xFF5A7894.toInt(), 4105, period = 4)
            c.fillHeightBands(t, 4105, period = 4, base = 0.52f, amp = 0.10f)
            c.paintRect64(t, 24f, 0f, 40f, 64f, 0f, 0xFF8A8574.toInt())
            c.paintCircle64(t, 33f, 36f, 9f, 0xFF5C2A2A.toInt(), aa = 2.6f)
            c.paintHeightRect64(t, 24f, 0f, 40f, 64f, 0f, 0.36f)
            c.paintLine64(t, 23f, 0f, 23f, 64f, 2.4f, 0xFF253545.toInt())
            c.paintLine64(t, 41f, 0f, 41f, 64f, 2.4f, 0xFF253545.toInt())
            for (by in listOf(14f, 28f, 42f, 54f)) {
                c.paintCircle64(t, 19.5f, by, 2.1f, 0xFFD4A64A.toInt())
                c.paintHeightDome64(t, 19.5f, by, 2.2f, 0.54f, 0.86f)
            }
            c.paintRect64(t, 5f, 18f, 18f, 32f, 1.5f, 0xFF3D556D.toInt())
            c.paintLine64(t, 5f, 22f, 18f, 22f, 1.5f, 0xFF243444.toInt())
            c.paintRect64(t, 46f, 18f, 59f, 32f, 1.5f, 0xFF3D556D.toInt())
            c.paintLine64(t, 46f, 22f, 59f, 22f, 1.5f, 0xFF243444.toInt())
            c.paintBevel64(t, 0xFF6B8BA8.toInt(), 0xFF22303E.toInt(), 2)
        }

        // 348: Shambler Zip Hoodie
        run {
            val t = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_HOODIE
            c.fillCelBands(t, 0xFF3B433E.toInt(), 0xFF4F5952.toInt(), 0xFF66736A.toInt(), 4106, period = 4)
            c.fillHeightBands(t, 4106, period = 4, base = 0.50f, amp = 0.11f)
            c.paintLine64(t, 32f, 0f, 32f, 64f, 2.2f, 0xFF232825.toInt())
            c.paintLine64(t, 32f, 0f, 32f, 64f, 0.9f, 0xFF94A3B8.toInt())
            c.paintLine64(t, 26f, 0f, 24f, 21f, 1.6f, 0xFFC8C2B0.toInt())
            c.paintLine64(t, 38f, 0f, 40f, 18f, 1.6f, 0xFFC8C2B0.toInt())
            c.paintRect64(t, 10f, 43f, 54f, 59f, 3f, 0xFF434C46.toInt())
            c.paintLine64(t, 10f, 43f, 54f, 43f, 1.8f, 0xFF282E2A.toInt())
            c.paintPolyXY(t, floatArrayOf(38f, 16f, 56f, 25f, 53f, 31f, 36f, 22f), 0xFF4B2122.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(38f, 16f, 56f, 25f, 53f, 31f, 36f, 22f), 0.30f)
            c.paintBevel64(t, 0xFF76857B.toInt(), 0xFF262B28.toInt(), 2)
        }

        // 349: Shambler Frayed Jeans
        paintPantsBase(
            c, CddaTileId.ZOMBIE_SHAMBLER_PANTS,
            dark = 0xFF2A3649.toInt(), mid = 0xFF394A63.toInt(), light = 0xFF4E6482.toInt(),
            seamColor = 0xFF9F8154.toInt(), grimeColor = 0xFF2F2A24.toInt(),
            tearSkin = 0xFF697A5D.toInt(), seed = 4107,
        )

        // 350: Shambler Belt / Coat Hem Accent
        run {
            val t = CddaTileId.ZOMBIE_SHAMBLER_ACCENT
            c.fillCelBands(t, 0xFF3E2D20.toInt(), 0xFF563F2D.toInt(), 0xFF6E533D.toInt(), 4108, period = 3)
            c.fillHeightBands(t, 4108, period = 3, base = 0.56f, amp = 0.12f)
            c.paintRect64(t, 0f, 16f, 64f, 48f, 0f, 0xFF463223.toInt())
            c.paintLine64(t, 0f, 17f, 64f, 17f, 2.0f, 0xFF281B12.toInt())
            c.paintLine64(t, 0f, 47f, 64f, 47f, 2.0f, 0xFF281B12.toInt())
            c.paintRect64(t, 22f, 15f, 42f, 49f, 3f, 0xFF9E8348.toInt())
            c.paintRect64(t, 27f, 21f, 37f, 43f, 2f, 0xFF332419.toInt())
            c.paintHeightRect64(t, 22f, 15f, 42f, 49f, 3f, 0.86f)
            c.paintBevel64(t, 0xFF80634A.toInt(), 0xFF241810.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 2. RUNNER (351..356) — Athletic sprinter zombie (sweatband, hi-vis jersey)
    // -------------------------------------------------------------------------

    private fun paintRunner(c: AtlasCanvas) {
        // 351: Runner Face
        val face = CddaTileId.ZOMBIE_RUNNER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF616B51.toInt(), mid = 0xFF7B8767.toInt(), light = 0xFF95A37E.toInt(),
            bruise = 0xFF4E5542.toInt(), vein = 0xFF5A2B2B.toInt(), seed = 4201, veinCount = 5,
        )
        c.paintRect64(face, 0f, 4f, 64f, 15f, 0f, 0xFFE65C2E.toInt())
        c.paintRect64(face, 0f, 8f, 64f, 11.5f, 0f, 0xFFFDE047.toInt())
        c.paintLine64(face, 0f, 15.5f, 64f, 15.5f, 1.6f, 0xFF9A3412.toInt())
        c.paintHeightRect64(face, 0f, 4f, 64f, 15f, 0f, 0.78f)
        c.paintLine64(face, 5f, 37f, 17f, 44f, 2.4f, 0xFF48523D.toInt())
        c.paintLine64(face, 59f, 37f, 47f, 44f, 2.4f, 0xFF48523D.toInt())
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF332724.toInt(), socketInner = 0xFF190E0E.toInt(),
            browHighlight = 0xFFA2B08B.toInt(),
        )
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF742525.toInt(), cavityColor = 0xFF21090B.toInt(),
            toothColor = 0xFFF2EBD8.toInt(), yTop = 41f, yBot = 56f, xLeft = 12f, xRight = 52f, toothCount = 7,
        )

        // 352: Runner Skin
        paintSkinBase(
            c, CddaTileId.ZOMBIE_RUNNER_SKIN,
            dark = 0xFF5D694E.toInt(), mid = 0xFF778564.toInt(), light = 0xFF93A37C.toInt(),
            bruise = 0xFF4A533E.toInt(), vein = 0xFF434C38.toInt(), seed = 4202, veinCount = 7,
        )

        // 353: Runner Orange Hi-Vis Track Jersey
        run {
            val t = CddaTileId.ZOMBIE_RUNNER_JERSEY_ORANGE
            c.fillCelBands(t, 0xFFC2410C.toInt(), 0xFFEA580C.toInt(), 0xFFFB923C.toInt(), 4203, period = 4)
            c.fillHeightBands(t, 4203, period = 4, base = 0.52f, amp = 0.08f)
            c.paintRect64(t, 0f, 0f, 10f, 64f, 0f, 0xFF27272A.toInt())
            c.paintRect64(t, 54f, 0f, 64f, 64f, 0f, 0xFF27272A.toInt())
            c.paintPolyXY(t, floatArrayOf(10f, 44f, 54f, 14f, 54f, 26f, 10f, 56f), 0xFFF8FAFC.toInt())
            c.paintPolyXY(t, floatArrayOf(10f, 48f, 54f, 18f, 54f, 22f, 10f, 52f), 0xFFFACC15.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(10f, 44f, 54f, 14f, 54f, 26f, 10f, 56f), 0.72f)
            c.paintRect64(t, 20f, 0f, 44f, 7f, 0f, 0xFF18181B.toInt())
            c.paintLine64(t, 32f, 7f, 32f, 26f, 2.0f, 0xFF18181B.toInt())
            c.paintCircle64(t, 42f, 49f, 8f, 0xFF6B1E1E.toInt(), aa = 2.4f)
            c.paintBevel64(t, 0xFFFDBA74.toInt(), 0xFF7C2D12.toInt(), 2)
        }

        // 354: Runner Electric-Teal Windbreaker Jersey
        run {
            val t = CddaTileId.ZOMBIE_RUNNER_JERSEY_TEAL
            c.fillCelBands(t, 0xFF0F766E.toInt(), 0xFF14B8A6.toInt(), 0xFF2DD4BF.toInt(), 4204, period = 4)
            c.fillHeightBands(t, 4204, period = 4, base = 0.52f, amp = 0.08f)
            c.paintPolyXY(t, floatArrayOf(0f, 24f, 32f, 38f, 64f, 24f, 64f, 34f, 32f, 48f, 0f, 34f), 0xFF1E293B.toInt())
            c.paintPolyXY(t, floatArrayOf(0f, 27f, 32f, 41f, 64f, 27f, 64f, 31f, 32f, 45f, 0f, 31f), 0xFFBEF264.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(0f, 24f, 32f, 38f, 64f, 24f, 64f, 34f, 32f, 48f, 0f, 34f), 0.72f)
            c.paintRect64(t, 18f, 0f, 46f, 7f, 0f, 0xFF0F172A.toInt())
            c.paintLine64(t, 32f, 7f, 32f, 64f, 1.8f, 0xFF0F172A.toInt())
            c.paintCircle64(t, 18f, 50f, 7f, 0xFF5E1D21.toInt(), aa = 2.5f)
            c.paintBevel64(t, 0xFF5EEAD4.toInt(), 0xFF115E59.toInt(), 2)
        }

        // 355: Runner Track Pants
        val pants = CddaTileId.ZOMBIE_RUNNER_PANTS
        paintPantsBase(
            c, pants,
            dark = 0xFF1E222B.toInt(), mid = 0xFF2B313D.toInt(), light = 0xFF3E4657.toInt(),
            seamColor = 0xFF64748B.toInt(), grimeColor = 0xFF262321.toInt(),
            tearSkin = 0xFF778564.toInt(), seed = 4205,
        )
        c.paintRect64(pants, 3f, 8f, 8f, 56f, 0f, 0xFFFACC15.toInt())
        c.paintRect64(pants, 56f, 8f, 61f, 56f, 0f, 0xFFFACC15.toInt())
        c.paintHeightRect64(pants, 3f, 8f, 8f, 56f, 0f, 0.72f)
        c.paintHeightRect64(pants, 56f, 8f, 61f, 56f, 0f, 0.72f)

        // 356: Runner Hi-Vis Trim / Headband Accent
        run {
            val t = CddaTileId.ZOMBIE_RUNNER_ACCENT
            c.fillCelBands(t, 0xFFD97706.toInt(), 0xFFF59E0B.toInt(), 0xFFFDE047.toInt(), 4206, period = 3)
            c.fillHeightBands(t, 4206, period = 3, base = 0.56f, amp = 0.08f)
            c.paintRect64(t, 0f, 22f, 64f, 42f, 0f, 0xFFF8FAFC.toInt())
            c.paintLine64(t, 0f, 22f, 64f, 22f, 2.0f, 0xFF92400E.toInt())
            c.paintLine64(t, 0f, 42f, 64f, 42f, 2.0f, 0xFF92400E.toInt())
            c.paintHeightRect64(t, 0f, 22f, 64f, 42f, 0f, 0.76f)
            c.paintBevel64(t, 0xFFFEF08A.toInt(), 0xFFB45309.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 3. GRABBER (357..361) — Pale sinewy stalker in torn tactical webbing
    // -------------------------------------------------------------------------

    private fun paintGrabber(c: AtlasCanvas) {
        // 357: Grabber Face
        val face = CddaTileId.ZOMBIE_GRABBER_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF566B68.toInt(), mid = 0xFF728B87.toInt(), light = 0xFF90ABA6.toInt(),
            bruise = 0xFF3E4E4E.toInt(), vein = 0xFF2D4347.toInt(), seed = 4301, veinCount = 6,
        )
        c.paintLine64(face, 8f, 34f, 16f, 58f, 2.6f, 0xFF425452.toInt())
        c.paintLine64(face, 56f, 34f, 48f, 58f, 2.6f, 0xFF425452.toInt())
        c.paintHeightLine64(face, 8f, 34f, 16f, 58f, 2.6f, 0.74f)
        c.paintHeightLine64(face, 56f, 34f, 48f, 58f, 2.6f, 0.74f)
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF202D2F.toInt(), socketInner = 0xFF0B1316.toInt(),
            browHighlight = 0xFFA2BCB7.toInt(), rx = 8.4f, ry = 7.0f,
        )
        c.paintPolyXY(face, floatArrayOf(32f, 30f, 29f, 38f, 35f, 38f), 0xFF2A383A.toInt())
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF39323A.toInt(), cavityColor = 0xFF101318.toInt(),
            toothColor = 0xFFD0D8D4.toInt(), yTop = 44f, yBot = 57f, xLeft = 14f, xRight = 50f, toothCount = 8,
        )

        // 358: Grabber Skin
        val skin = CddaTileId.ZOMBIE_GRABBER_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF4E6462.toInt(), mid = 0xFF6B8582.toInt(), light = 0xFF88A4A0.toInt(),
            bruise = 0xFF38484B.toInt(), vein = 0xFF243A40.toInt(), seed = 4302, veinCount = 8,
        )
        for (tx in listOf(16f, 32f, 48f)) {
            c.paintLine64(skin, tx, 2f, tx + 1.5f, 62f, 2.0f, 0xFF475C5A.toInt())
            c.paintHeightLine64(skin, tx, 2f, tx + 1.5f, 62f, 2.2f, 0.76f)
        }

        // 359: Grabber Tactical Webbing Vest
        run {
            val t = CddaTileId.ZOMBIE_GRABBER_VEST
            c.fillCelBands(t, 0xFF1F2B30.toInt(), 0xFF2B3B42.toInt(), 0xFF3B4F58.toInt(), 4303, period = 4)
            c.fillHeightBands(t, 4303, period = 4, base = 0.48f, amp = 0.10f)
            for (sx in listOf(14f, 50f)) {
                c.paintRect64(t, sx - 5f, 0f, sx + 5f, 64f, 0f, 0xFF3B5A56.toInt())
                c.paintLine64(t, sx - 5f, 0f, sx - 5f, 64f, 1.4f, 0xFF172424.toInt())
                c.paintLine64(t, sx + 5f, 0f, sx + 5f, 64f, 1.4f, 0xFF172424.toInt())
                c.paintHeightRect64(t, sx - 5f, 0f, sx + 5f, 64f, 0f, 0.76f)
            }
            for (py in listOf(18f, 34f, 48f)) {
                c.paintRect64(t, 6f, py, 58f, py + 7f, 1.5f, 0xFF2E4745.toInt())
                c.paintLine64(t, 6f, py, 58f, py, 1.4f, 0xFF537874.toInt())
                c.paintHeightRect64(t, 6f, py, 58f, py + 7f, 1.5f, 0.80f)
            }
            c.paintRect64(t, 26f, 29f, 38f, 41f, 2f, 0xFF64748B.toInt())
            c.paintRect64(t, 29f, 32f, 35f, 38f, 1f, 0xFF1E293B.toInt())
            c.paintHeightRect64(t, 26f, 29f, 38f, 41f, 2f, 0.90f)
            c.paintBevel64(t, 0xFF4D6670.toInt(), 0xFF141D21.toInt(), 2)
        }

        // 360: Grabber Cargo Pants
        val pants = CddaTileId.ZOMBIE_GRABBER_PANTS
        paintPantsBase(
            c, pants,
            dark = 0xFF25302D.toInt(), mid = 0xFF33423E.toInt(), light = 0xFF465954.toInt(),
            seamColor = 0xFF5C736D.toInt(), grimeColor = 0xFF1F2422.toInt(),
            tearSkin = null, seed = 4304,
        )
        c.paintRect64(pants, 5f, 21f, 21f, 39f, 2f, 0xFF2B3835.toInt())
        c.paintLine64(pants, 5f, 25f, 21f, 25f, 1.8f, 0xFF1B2422.toInt())
        c.paintHeightRect64(pants, 5f, 21f, 21f, 39f, 2f, 0.72f)
        c.paintRect64(pants, 43f, 21f, 59f, 39f, 2f, 0xFF2B3835.toInt())
        c.paintLine64(pants, 43f, 25f, 59f, 25f, 1.8f, 0xFF1B2422.toInt())
        c.paintHeightRect64(pants, 43f, 21f, 59f, 39f, 2f, 0.72f)

        // 361: Grabber Harness Webbing & Claw-Glove Wraps Accent
        run {
            val t = CddaTileId.ZOMBIE_GRABBER_ACCENT
            c.fillCelBands(t, 0xFF224240.toInt(), 0xFF2F5B58.toInt(), 0xFF437A76.toInt(), 4305, period = 3)
            c.fillHeightBands(t, 4305, period = 3, base = 0.56f, amp = 0.12f)
            for (wy in listOf(12f, 28f, 44f)) {
                c.paintLine64(t, 0f, wy, 64f, wy + 8f, 4.2f, 0xFF1C2E2E.toInt())
                c.paintLine64(t, 0f, wy, 64f, wy + 8f, 1.6f, 0xFF67A6A0.toInt())
                c.paintHeightLine64(t, 0f, wy, 64f, wy + 8f, 4.2f, 0.82f)
            }
            c.paintBevel64(t, 0xFF5D9994.toInt(), 0xFF162B2A.toInt(), 2)
        }
    }

    // -------------------------------------------------------------------------
    // 4. BRUTE (362..366) — Massive scarred heavy mutant + bolted shoulder plates
    // -------------------------------------------------------------------------

    private fun paintBrute(c: AtlasCanvas) {
        // 362: Brute Face
        val face = CddaTileId.ZOMBIE_BRUTE_FACE
        paintSkinBase(
            c, face,
            dark = 0xFF424A4E.toInt(), mid = 0xFF586268.toInt(), light = 0xFF717D84.toInt(),
            bruise = 0xFF3E354A.toInt(), vein = 0xFF2D333B.toInt(), seed = 4401, veinCount = 6,
        )
        c.paintRect64(face, 4f, 10f, 60f, 21f, 4f, 0xFF6B777F.toInt())
        c.paintLine64(face, 5f, 21f, 59f, 21f, 2.8f, 0xFF272D33.toInt())
        c.paintHeightRect64(face, 4f, 10f, 60f, 21f, 4f, 0.88f)
        paintEyeSockets(
            c, face,
            socketOuter = 0xFF22262E.toInt(), socketInner = 0xFF0E1015.toInt(),
            browHighlight = 0xFF7D8A94.toInt(), socketY = 27f, rx = 7.4f, ry = 5.4f,
        )
        c.paintLine64(face, 12f, 14f, 50f, 46f, 3.2f, 0xFF6A252F.toInt())
        c.paintLine64(face, 13f, 15f, 49f, 45f, 1.3f, 0xFF9E4451.toInt())
        c.paintHeightLine64(face, 12f, 14f, 50f, 46f, 3.0f, 0.26f)
        paintGrimaceMouth(
            c, face,
            gumColor = 0xFF4B2830.toInt(), cavityColor = 0xFF190C11.toInt(),
            toothColor = 0xFFDDD4BC.toInt(), yTop = 44f, yBot = 56f, xLeft = 13f, xRight = 51f, toothCount = 6,
        )

        // 363: Brute Skin
        val skin = CddaTileId.ZOMBIE_BRUTE_SKIN
        paintSkinBase(
            c, skin,
            dark = 0xFF3E474C.toInt(), mid = 0xFF556066.toInt(), light = 0xFF6D7A82.toInt(),
            bruise = 0xFF453954.toInt(), vein = 0xFF2B3138.toInt(), seed = 4402, veinCount = 7,
        )
        for (my in listOf(14f, 30f, 46f)) {
            c.paintLine64(skin, 6f, my, 58f, my + 3f, 2.2f, 0xFF323A40.toInt())
            c.paintHeightLine64(skin, 6f, my, 58f, my + 3f, 2.5f, 0.76f)
        }

        // 364: Brute Torso
        run {
            val t = CddaTileId.ZOMBIE_BRUTE_TORSO
            c.fillCelBands(t, 0xFF262A34.toInt(), 0xFF343A47.toInt(), 0xFF464E5E.toInt(), 4403, period = 4)
            c.fillHeightBands(t, 4403, period = 4, base = 0.56f, amp = 0.12f)
            c.paintPolyXY(t, floatArrayOf(18f, 4f, 46f, 4f, 42f, 40f, 32f, 46f, 22f, 40f), 0xFF556066.toInt())
            c.paintLine64(t, 32f, 6f, 32f, 42f, 2.2f, 0xFF363D42.toInt())
            c.paintLine64(t, 20f, 26f, 44f, 26f, 2.0f, 0xFF3B4349.toInt())
            c.paintHeightPolyXY(t, floatArrayOf(18f, 4f, 46f, 4f, 42f, 40f, 32f, 46f, 22f, 40f), 0.72f)
            c.paintRect64(t, 0f, 48f, 64f, 60f, 0f, 0xFF1F232C.toInt())
            c.paintRect64(t, 24f, 47f, 40f, 61f, 2f, 0xFF7C6B98.toInt())
            c.paintHeightRect64(t, 24f, 47f, 40f, 61f, 2f, 0.88f)
            for (by in listOf(14f, 30f)) {
                c.paintRect64(t, 4f, by, 17f, by + 6f, 1.5f, 0xFF5B5073.toInt())
                c.paintRect64(t, 47f, by, 60f, by + 6f, 1.5f, 0xFF5B5073.toInt())
                c.paintHeightRect64(t, 4f, by, 17f, by + 6f, 1.5f, 0.82f)
                c.paintHeightRect64(t, 47f, by, 60f, by + 6f, 1.5f, 0.82f)
            }
            c.paintBevel64(t, 0xFF586275.toInt(), 0xFF161920.toInt(), 2)
        }

        // 365: Brute Heavy Work Trousers
        val pants = CddaTileId.ZOMBIE_BRUTE_PANTS
        paintPantsBase(
            c, pants,
            dark = 0xFF21242D.toInt(), mid = 0xFF2E3340.toInt(), light = 0xFF414859.toInt(),
            seamColor = 0xFF6B7280.toInt(), grimeColor = 0xFF1A1B20.toInt(),
            tearSkin = null, seed = 4404,
        )
        c.paintRect64(pants, 7f, 27f, 26f, 43f, 3f, 0xFF3E4554.toInt())
        c.paintRect64(pants, 38f, 27f, 57f, 43f, 3f, 0xFF3E4554.toInt())
        c.paintHeightRect64(pants, 7f, 27f, 26f, 43f, 3f, 0.78f)
        c.paintHeightRect64(pants, 38f, 27f, 57f, 43f, 3f, 0.78f)

        // 366: Brute Bolted Scrap-Iron Shoulder Armor
        run {
            val t = CddaTileId.ZOMBIE_BRUTE_ARMOR
            c.fillCelBands(t, 0xFF3E3554.toInt(), 0xFF564B73.toInt(), 0xFF726494.toInt(), 4405, period = 3)
            c.fillHeightBands(t, 4405, period = 3, base = 0.60f, amp = 0.14f)
            c.paintLine64(t, 0f, 32f, 64f, 32f, 3.0f, 0xFF241E33.toInt())
            c.paintLine64(t, 0f, 34f, 64f, 34f, 1.4f, 0xFF9384BA.toInt())
            c.paintLine64(t, 14f, 12f, 48f, 24f, 1.6f, 0xFF9CA3AF.toInt())
            c.paintHeightLine64(t, 0f, 32f, 64f, 32f, 3.0f, 0.34f)
            for ((rx, ry) in listOf(9f to 9f, 55f to 9f, 9f to 55f, 55f to 55f, 32f to 16f, 32f to 48f)) {
                c.paintCircle64(t, rx, ry, 3.2f, 0xFF221D2E.toInt())
                c.paintCircle64(t, rx - 0.6f, ry - 0.6f, 2.2f, 0xFFA5B4FC.toInt())
                c.paintHeightDome64(t, rx, ry, 3.2f, 0.60f, 0.94f)
            }
            c.paintBevel64(t, 0xFF8B7DB0.toInt(), 0xFF201A2E.toInt(), 3)
        }
    }
}
