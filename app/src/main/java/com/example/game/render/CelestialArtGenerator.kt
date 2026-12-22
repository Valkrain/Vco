package com.example.game.render

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Synthesizes standalone 128x128 cel-shaded celestial artwork for the travelling Sun and Moon
 * matching the game's painted tonal-band visual style (warm highlights, cool shadows, crisp silhouettes).
 * Pure Kotlin so it runs identically on Android GL thread and headless JVM unit tests.
 */
object CelestialArtGenerator {
    const val TEX_SIZE = 128

    /** Descending smoothstep (1 at <= edgeLow, 0 at >= edgeHigh) since AtlasPainter.smoothstep assumes e0 < e1. */
    private fun invSmoothstep(edgeHigh: Float, edgeLow: Float, x: Float): Float =
        1f - AtlasPainter.smoothstep(edgeLow, edgeHigh, x)

    /** Generates a 128x128 ARGB cel-shaded Sun sprite with corona, 12 stylized rays, and layered solar core. */
    fun generateSunPixels(): IntArray {
        val pixels = IntArray(TEX_SIZE * TEX_SIZE)
        val half = (TEX_SIZE - 1) * 0.5f

        val coreIvory = AtlasPainter.argb(255, 255, 252, 224)
        val warmGold = AtlasPainter.argb(255, 255, 224, 102)
        val sunlitAmber = AtlasPainter.argb(255, 255, 178, 54)
        val deepFlare = AtlasPainter.argb(255, 240, 126, 36)
        val haloGold = AtlasPainter.argb(255, 255, 210, 118)

        for (y in 0 until TEX_SIZE) {
            for (x in 0 until TEX_SIZE) {
                val dx = (x - half) / half
                val dy = (y - half) / half
                val r = sqrt(dx * dx + dy * dy)
                val angle = atan2(dy, dx)
                val u = x / TEX_SIZE.toFloat()
                val v = y / TEX_SIZE.toFloat()
                val n = AtlasPainter.fbmTile(u * 2.2f, v * 2.2f, 4, seed = 701)

                var out = 0

                // Soft atmospheric outer glow
                if (r < 0.99f) {
                    val glow = (1f - r / 0.99f).coerceIn(0f, 1f)
                    val ga = (glow * glow * 0.50f * 255f).toInt()
                    if (ga > 0) {
                        out = AtlasPainter.argb(ga, 255, 216, 130)
                    }
                }

                // 12 alternating stylized cel-shaded sun rays (6 long primary + 6 shorter secondary)
                val rayFreq = angle * 6f
                val primaryWave = cos(rayFreq)
                val secondaryWave = cos(rayFreq + PI.toFloat())
                val rayReachPrimary = 0.56f + 0.34f * ((primaryWave * 0.5f + 0.5f).let { it * it * it })
                val rayReachSecondary = 0.54f + 0.21f * ((secondaryWave * 0.5f + 0.5f).let { it * it * it })
                val rayReach = maxOf(rayReachPrimary, rayReachSecondary)
                if (r in 0.44f..rayReach) {
                    val t = ((r - 0.44f) / (rayReach - 0.44f).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                    val edgeSoft = invSmoothstep(rayReach, rayReach - 0.05f, r)
                    val rayCol = when {
                        t < 0.35f -> AtlasPainter.lerpColor(warmGold, sunlitAmber, t / 0.35f)
                        t < 0.72f -> AtlasPainter.lerpColor(sunlitAmber, deepFlare, (t - 0.35f) / 0.37f)
                        else -> AtlasPainter.lerpColor(deepFlare, haloGold, (t - 0.72f) / 0.28f)
                    }
                    val rayAlpha = (1f - t * 0.42f) * edgeSoft
                    out = AtlasPainter.blendOver(out, rayCol, rayAlpha)
                }

                // Main layered cel-shaded solar disc
                val discR = 0.47f
                if (r <= discR + 0.025f) {
                    val aa = invSmoothstep(discR + 0.025f, discR - 0.012f, r)
                    val radial = (r / discR).coerceIn(0f, 1f)
                    // Offset highlight slightly toward upper-left to feel sculpted and painterly
                    val hlDist = sqrt((dx + 0.12f) * (dx + 0.12f) + (dy + 0.12f) * (dy + 0.12f))
                    val banded = radial * 0.75f + n * 0.25f

                    var col = when {
                        hlDist < 0.23f + n * 0.06f -> coreIvory
                        banded < 0.50f -> AtlasPainter.lerpColor(coreIvory, warmGold, (banded / 0.50f) * 0.65f)
                        banded < 0.76f -> warmGold
                        banded < 0.90f -> sunlitAmber
                        else -> deepFlare
                    }

                    // Crisp warm painted rim edge
                    if (r in (discR - 0.05f)..discR) {
                        col = AtlasPainter.lerpColor(col, coreIvory, 0.28f)
                    }
                    // Subtle painterly corona swirl strokes inside the disc
                    val swirl = sin(angle * 5f + r * 14f + n * 4f)
                    if (r in 0.26f..0.41f && swirl > 0.72f) {
                        col = AtlasPainter.warmHighlight(col, 0.26f)
                    }
                    out = AtlasPainter.blendOver(out, col, aa)
                }

                pixels[y * TEX_SIZE + x] = out
            }
        }
        return pixels
    }

    /** Generates a 128x128 ARGB cel-shaded cratered Moon sprite (phase shading applied live in the sky shader). */
    fun generateMoonPixels(): IntArray {
        val pixels = IntArray(TEX_SIZE * TEX_SIZE)
        val half = (TEX_SIZE - 1) * 0.5f

        val pearlHi = AtlasPainter.argb(255, 240, 247, 255)
        val moonSilver = AtlasPainter.argb(255, 206, 222, 244)
        val moonMid = AtlasPainter.argb(255, 168, 188, 218)
        val mareDark = AtlasPainter.argb(255, 126, 148, 184)
        val craterShadow = AtlasPainter.argb(255, 102, 122, 158)

        data class Crater(val cx: Float, val cy: Float, val r: Float, val depth: Float)
        val craters = listOf(
            Crater(-0.22f, -0.18f, 0.14f, 0.85f), // Upper mare basin
            Crater(0.20f, -0.14f, 0.11f, 0.70f),
            Crater(-0.08f, 0.18f, 0.13f, 0.80f),
            Crater(0.26f, 0.20f, 0.08f, 0.65f),
            Crater(-0.34f, 0.12f, 0.07f, 0.55f),
            Crater(0.05f, -0.34f, 0.065f, 0.55f),
            Crater(0.08f, 0.02f, 0.05f, 0.50f),
            Crater(-0.18f, 0.36f, 0.05f, 0.45f),
            Crater(0.36f, -0.02f, 0.045f, 0.45f),
            Crater(-0.02f, -0.06f, 0.09f, 0.40f),
        )

        // Organic mare patches (large dark lunar plains)
        val maria = listOf(
            Triple(-0.16f, -0.14f, 0.28f),
            Triple(0.18f, -0.06f, 0.22f),
            Triple(-0.04f, 0.22f, 0.19f),
        )

        for (y in 0 until TEX_SIZE) {
            for (x in 0 until TEX_SIZE) {
                val dx = (x - half) / half
                val dy = (y - half) / half
                val r = sqrt(dx * dx + dy * dy)
                val u = x / TEX_SIZE.toFloat()
                val v = y / TEX_SIZE.toFloat()
                val n = AtlasPainter.fbmTile(u * 2.5f, v * 2.5f, 4, seed = 919)

                var out = 0

                // Cool subtle moon halo (low alpha so new/crescent phases stay atmospheric)
                if (r < 0.94f) {
                    val glow = (1f - r / 0.94f).coerceIn(0f, 1f)
                    val ga = (glow * glow * 0.24f * 255f).toInt()
                    if (ga > 0) {
                        out = AtlasPainter.argb(ga, 184, 210, 250)
                    }
                }

                val discR = 0.60f
                if (r <= discR + 0.025f) {
                    val aa = invSmoothstep(discR + 0.025f, discR - 0.012f, r)

                    // Base cel-shaded spherical tonal bands
                    val sphereZ = sqrt((1f - (r / discR) * (r / discR)).coerceAtLeast(0f))
                    val baseShade = (sphereZ * 0.72f + n * 0.28f)
                    var col = when {
                        baseShade > 0.78f -> pearlHi
                        baseShade > 0.56f -> moonSilver
                        else -> moonMid
                    }

                    // Painted lunar maria plains
                    for ((mx, my, mr) in maria) {
                        val md = sqrt((dx - mx) * (dx - mx) + (dy - my) * (dy - my))
                        val wobble = (n - 0.5f) * 0.10f
                        if (md < mr + wobble) {
                            val edge = invSmoothstep(mr + wobble, mr + wobble - 0.05f, md)
                            col = AtlasPainter.lerpColor(col, mareDark, edge * 0.62f)
                        }
                    }

                    // Sculpted craters: dark shaded inner bowl + crisp sunlit rim highlight
                    for (c in craters) {
                        val cdx = dx - c.cx
                        val cdy = dy - c.cy
                        val cd = sqrt(cdx * cdx + cdy * cdy)
                        if (cd < c.r + 0.022f) {
                            if (cd < c.r) {
                                // Inner bowl darker toward upper-left shadow edge
                                val bowlBias = ((cdx + cdy) / c.r).coerceIn(-1f, 1f)
                                val bowlT = invSmoothstep(c.r, c.r * 0.25f, cd) * c.depth
                                val craterCol = if (bowlBias < -0.15f) craterShadow else mareDark
                                col = AtlasPainter.lerpColor(col, craterCol, bowlT * 0.70f)
                            } else {
                                // Crisp bright rim on the outer bottom-right sunlit lip
                                val rimT = invSmoothstep(c.r + 0.022f, c.r, cd)
                                val lip = if (cdx + cdy > 0f) 0.55f else 0.22f
                                col = AtlasPainter.lerpColor(col, pearlHi, rimT * lip)
                            }
                        }
                    }

                    // Crisp silver outer silhouette rim
                    if (r in (discR - 0.035f)..discR) {
                        col = AtlasPainter.lerpColor(col, pearlHi, 0.35f)
                    }

                    out = AtlasPainter.blendOver(out, col, aa)
                }

                pixels[y * TEX_SIZE + x] = out
            }
        }
        return pixels
    }

    /**
     * Computes horizontal crescent illumination factor in [-1..1] for moon phase 0..7:
     * 0=Full, 1=Waning Gibbous, 2=Third Quarter, 3=Waning Crescent,
     * 4=New Moon, 5=Waxing Crescent, 6=First Quarter, 7=Waxing Gibbous.
     */
    fun phaseAngleRadians(moonPhase: Int): Float =
        (((moonPhase % 8) + 8) % 8) * (PI.toFloat() * 0.25f)
}
