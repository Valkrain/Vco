package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.game.core.BlockId
import com.example.game.core.IconStyle
import com.example.game.core.ItemRegistry

/**
 * Draws crisp pixel-voxel item icons directly from the same ItemRegistry color table
 * used by the 3D texture atlas so HUD icons and 3D world graphics share one visual style.
 */
@Composable
fun PixelItemIcon(
    itemId: Int,
    modifier: Modifier = Modifier,
) {
    val def = ItemRegistry.get(itemId) ?: return
    val primary = Color(def.primaryColor)
    val secondary = Color(def.secondaryColor)
    val highlight = Color(
        red = (primary.red + 0.25f).coerceAtMost(1f),
        green = (primary.green + 0.25f).coerceAtMost(1f),
        blue = (primary.blue + 0.25f).coerceAtMost(1f),
        alpha = 1f,
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.5f

        when (def.iconStyle) {
            IconStyle.BLOCK_CUBE -> {
                val top = Path().apply {
                    moveTo(cx, h * 0.14f)
                    lineTo(w * 0.84f, h * 0.34f)
                    lineTo(cx, h * 0.54f)
                    lineTo(w * 0.16f, h * 0.34f)
                    close()
                }
                val left = Path().apply {
                    moveTo(w * 0.16f, h * 0.34f)
                    lineTo(cx, h * 0.54f)
                    lineTo(cx, h * 0.86f)
                    lineTo(w * 0.16f, h * 0.66f)
                    close()
                }
                val right = Path().apply {
                    moveTo(cx, h * 0.54f)
                    lineTo(w * 0.84f, h * 0.34f)
                    lineTo(w * 0.84f, h * 0.66f)
                    lineTo(cx, h * 0.86f)
                    close()
                }
                drawPath(top, highlight)
                drawPath(left, primary)
                drawPath(right, secondary)
                drawPath(top, Color.Black.copy(alpha = 0.25f), style = Stroke(w * 0.03f))
                if (itemId == (BlockId.CRAFT_TABLE.toInt() and 0xFF)) {
                    val darkOak = Color(0xFF5C3E22)
                    val ironTool = Color(0xFFDCE4EC)
                    val handleWood = Color(0xFF78350F)
                    drawPath(top, darkOak, style = Stroke(w * 0.035f))
                    // Subtle 3x3 grid hint on top face
                    drawLine(darkOak, Offset(w * 0.38f, h * 0.24f), Offset(w * 0.62f, h * 0.44f), strokeWidth = w * 0.025f)
                    drawLine(darkOak, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.38f, h * 0.44f), strokeWidth = w * 0.025f)
                    // Framed oak outline & hanging saw + hammer on front-left & front-right cube faces
                    drawPath(left, darkOak, style = Stroke(w * 0.035f))
                    drawPath(right, darkOak, style = Stroke(w * 0.035f))
                    drawLine(Color(0xFF334155), Offset(w * 0.20f, h * 0.43f), Offset(w * 0.46f, h * 0.59f), strokeWidth = w * 0.03f)
                    // Hanging saw (left face)
                    drawRect(handleWood, Offset(w * 0.24f, h * 0.48f), Size(w * 0.07f, h * 0.05f))
                    drawRect(ironTool, Offset(w * 0.25f, h * 0.53f), Size(w * 0.05f, h * 0.14f))
                    // Hanging hammer (left face right side) & tool accent (right face)
                    drawRect(ironTool, Offset(w * 0.36f, h * 0.55f), Size(w * 0.10f, h * 0.05f))
                    drawRect(handleWood, Offset(w * 0.40f, h * 0.60f), Size(w * 0.03f, h * 0.13f))
                    drawLine(Color(0xFF334155), Offset(w * 0.54f, h * 0.59f), Offset(w * 0.80f, h * 0.43f), strokeWidth = w * 0.03f)
                    drawRect(ironTool, Offset(w * 0.63f, h * 0.55f), Size(w * 0.09f, h * 0.05f))
                    drawRect(handleWood, Offset(w * 0.66f, h * 0.60f), Size(w * 0.03f, h * 0.12f))
                }
            }
            IconStyle.PICKAXE -> {
                drawLine(Color(0xFF9C6E42), Offset(w * 0.22f, h * 0.80f), Offset(w * 0.72f, h * 0.28f), strokeWidth = w * 0.11f)
                val head = Path().apply {
                    moveTo(w * 0.24f, h * 0.24f)
                    lineTo(w * 0.76f, h * 0.20f)
                    lineTo(w * 0.82f, h * 0.58f)
                    lineTo(w * 0.68f, h * 0.42f)
                    lineTo(w * 0.56f, h * 0.34f)
                    lineTo(w * 0.36f, h * 0.34f)
                    close()
                }
                drawPath(head, primary)
                drawPath(head, secondary, style = Stroke(w * 0.04f))
            }
            IconStyle.AXE -> {
                drawLine(Color(0xFF9C6E42), Offset(w * 0.24f, h * 0.82f), Offset(w * 0.68f, h * 0.28f), strokeWidth = w * 0.11f)
                drawRect(primary, Offset(w * 0.44f, h * 0.18f), Size(w * 0.36f, h * 0.32f))
                drawRect(highlight, Offset(w * 0.68f, h * 0.18f), Size(w * 0.12f, h * 0.32f))
            }
            IconStyle.SHOVEL -> {
                drawLine(Color(0xFF9C6E42), Offset(w * 0.24f, h * 0.80f), Offset(w * 0.62f, h * 0.40f), strokeWidth = w * 0.10f)
                drawRect(primary, Offset(w * 0.54f, h * 0.16f), Size(w * 0.28f, h * 0.28f))
            }
            IconStyle.SWORD -> {
                drawLine(Color(0xFF8B5E34), Offset(w * 0.18f, h * 0.82f), Offset(w * 0.38f, h * 0.62f), strokeWidth = w * 0.10f)
                drawLine(Color(0xFFFBBF24), Offset(w * 0.26f, h * 0.52f), Offset(w * 0.48f, h * 0.74f), strokeWidth = w * 0.09f)
                drawLine(primary, Offset(w * 0.38f, h * 0.62f), Offset(w * 0.82f, h * 0.18f), strokeWidth = w * 0.15f)
                drawLine(highlight, Offset(w * 0.40f, h * 0.60f), Offset(w * 0.80f, h * 0.20f), strokeWidth = w * 0.05f)
            }
            IconStyle.INGOT -> {
                val p = Path().apply {
                    moveTo(w * 0.24f, h * 0.34f)
                    lineTo(w * 0.76f, h * 0.34f)
                    lineTo(w * 0.88f, h * 0.68f)
                    lineTo(w * 0.12f, h * 0.68f)
                    close()
                }
                drawPath(p, primary)
                drawRect(highlight, Offset(w * 0.28f, h * 0.38f), Size(w * 0.44f, h * 0.12f))
                drawPath(p, secondary, style = Stroke(w * 0.04f))
            }
            IconStyle.GEM, IconStyle.RELIC -> {
                val p = Path().apply {
                    moveTo(cx, h * 0.12f)
                    lineTo(w * 0.82f, cy)
                    lineTo(cx, h * 0.88f)
                    lineTo(w * 0.18f, cy)
                    close()
                }
                drawPath(p, primary)
                val shine = Path().apply {
                    moveTo(cx, h * 0.18f)
                    lineTo(w * 0.68f, cy)
                    lineTo(cx, h * 0.48f)
                    lineTo(w * 0.32f, cy)
                    close()
                }
                drawPath(shine, highlight)
                drawPath(p, secondary, style = Stroke(w * 0.04f))
            }
            IconStyle.STICK -> {
                drawLine(primary, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.76f, h * 0.22f), strokeWidth = w * 0.13f)
            }
            IconStyle.FOOD -> {
                drawCircle(primary, radius = w * 0.28f, center = Offset(cx, h * 0.56f))
                drawRect(Color(0xFF7B4B2A), Offset(cx - w * 0.04f, h * 0.16f), Size(w * 0.08f, h * 0.16f))
                drawRect(secondary, Offset(cx + w * 0.04f, h * 0.16f), Size(w * 0.18f, h * 0.10f))
                drawCircle(highlight, radius = w * 0.07f, center = Offset(w * 0.38f, h * 0.46f))
            }
            IconStyle.ARMOR -> {
                drawRect(primary, Offset(w * 0.20f, h * 0.22f), Size(w * 0.60f, h * 0.56f))
                drawRect(secondary, Offset(w * 0.36f, h * 0.22f), Size(w * 0.28f, h * 0.18f))
                drawRect(highlight, Offset(w * 0.24f, h * 0.26f), Size(w * 0.10f, h * 0.46f))
            }
            IconStyle.ORB -> {
                drawCircle(secondary, radius = w * 0.36f, center = Offset(cx, cy))
                drawCircle(primary, radius = w * 0.28f, center = Offset(cx, cy))
                drawCircle(highlight, radius = w * 0.12f, center = Offset(w * 0.40f, h * 0.40f))
                drawCircle(Color.White.copy(alpha = 0.6f), radius = w * 0.36f, center = Offset(cx, cy), style = Stroke(w * 0.04f))
            }
            IconStyle.BUCKET -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.28f)
                    lineTo(w * 0.78f, h * 0.28f)
                    lineTo(w * 0.68f, h * 0.84f)
                    lineTo(w * 0.32f, h * 0.84f)
                    close()
                }
                drawPath(p, secondary)
                drawRect(primary, Offset(w * 0.26f, h * 0.28f), Size(w * 0.48f, h * 0.20f))
                drawPath(p, Color.White.copy(alpha = 0.35f), style = Stroke(w * 0.04f))
            }
            IconStyle.SAPLING -> {
                drawRect(secondary, Offset(cx - w * 0.06f, h * 0.48f), Size(w * 0.12f, h * 0.38f))
                drawCircle(primary, radius = w * 0.24f, center = Offset(cx, h * 0.34f))
                drawCircle(highlight, radius = w * 0.11f, center = Offset(w * 0.42f, h * 0.28f))
            }
            IconStyle.WHEAT -> {
                drawLine(secondary, Offset(w * 0.30f, h * 0.84f), Offset(w * 0.40f, h * 0.26f), strokeWidth = w * 0.09f)
                drawLine(primary, Offset(cx, h * 0.84f), Offset(cx, h * 0.18f), strokeWidth = w * 0.10f)
                drawLine(highlight, Offset(w * 0.70f, h * 0.84f), Offset(w * 0.60f, h * 0.26f), strokeWidth = w * 0.09f)
            }
            IconStyle.EYE -> {
                drawCircle(secondary, radius = w * 0.38f, center = Offset(cx, cy))
                drawCircle(primary, radius = w * 0.30f, center = Offset(cx, cy))
                drawRect(Color(0xFF0F172A), Offset(cx - w * 0.06f, cy - h * 0.16f), Size(w * 0.12f, h * 0.32f))
                drawCircle(Color.White.copy(alpha = 0.75f), radius = w * 0.08f, center = Offset(w * 0.38f, h * 0.36f))
            }
            IconStyle.SHEARS -> {
                drawLine(secondary, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.74f, h * 0.24f), strokeWidth = w * 0.13f)
                drawLine(primary, Offset(w * 0.74f, h * 0.78f), Offset(w * 0.24f, h * 0.24f), strokeWidth = w * 0.13f)
                drawCircle(highlight, radius = w * 0.09f, center = Offset(cx, cy))
            }
            IconStyle.HOE -> {
                drawLine(Color(0xFF9C6E42), Offset(w * 0.22f, h * 0.80f), Offset(w * 0.68f, h * 0.30f), strokeWidth = w * 0.10f)
                val blade = Path().apply {
                    moveTo(w * 0.38f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.42f)
                    lineTo(w * 0.64f, h * 0.34f)
                    lineTo(w * 0.38f, h * 0.34f)
                    close()
                }
                drawPath(blade, primary)
                drawPath(blade, secondary, style = Stroke(w * 0.04f))
            }
            IconStyle.ARROW -> {
                // Wooden shaft
                drawLine(Color(0xFF9C6E42), Offset(w * 0.22f, h * 0.80f), Offset(w * 0.74f, h * 0.26f), strokeWidth = w * 0.09f)
                // White feather fletching
                drawLine(secondary, Offset(w * 0.16f, h * 0.68f), Offset(w * 0.30f, h * 0.74f), strokeWidth = w * 0.08f)
                drawLine(secondary, Offset(w * 0.28f, h * 0.84f), Offset(w * 0.34f, h * 0.68f), strokeWidth = w * 0.08f)
                // Flint arrowhead
                val tip = Path().apply {
                    moveTo(w * 0.84f, h * 0.16f)
                    lineTo(w * 0.58f, h * 0.24f)
                    lineTo(w * 0.76f, h * 0.42f)
                    close()
                }
                drawPath(tip, primary)
            }
            IconStyle.FLINT_STEEL -> {
                // Iron C-striker
                drawArc(
                    color = primary,
                    startAngle = 140f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.18f),
                    size = Size(w * 0.50f, h * 0.58f),
                    style = Stroke(width = w * 0.12f),
                )
                // Dark flint piece
                val flint = Path().apply {
                    moveTo(w * 0.56f, h * 0.42f)
                    lineTo(w * 0.84f, h * 0.54f)
                    lineTo(w * 0.74f, h * 0.84f)
                    lineTo(w * 0.46f, h * 0.70f)
                    close()
                }
                drawPath(flint, secondary)
                // Spark accent
                drawCircle(Color(0xFFFACC15), radius = w * 0.07f, center = Offset(w * 0.62f, h * 0.30f))
            }
            IconStyle.STRING -> {
                // Coiled pale twine strands with crisp knot highlights
                drawArc(
                    color = secondary,
                    startAngle = 200f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = Offset(w * 0.18f, h * 0.24f),
                    size = Size(w * 0.54f, h * 0.54f),
                    style = Stroke(width = w * 0.11f),
                )
                drawArc(
                    color = primary,
                    startAngle = 30f,
                    sweepAngle = 250f,
                    useCenter = false,
                    topLeft = Offset(w * 0.28f, h * 0.18f),
                    size = Size(w * 0.52f, h * 0.52f),
                    style = Stroke(width = w * 0.10f),
                )
                drawLine(highlight, Offset(w * 0.30f, h * 0.78f), Offset(w * 0.78f, h * 0.66f), strokeWidth = w * 0.07f)
            }
            IconStyle.BOW -> {
                // Taut pale bowstring
                drawLine(secondary, Offset(w * 0.26f, h * 0.18f), Offset(w * 0.80f, h * 0.74f), strokeWidth = w * 0.055f)
                // Curved wooden limb
                val limb = Path().apply {
                    moveTo(w * 0.24f, h * 0.18f)
                    quadraticTo(w * 0.78f, h * 0.16f, w * 0.80f, h * 0.74f)
                }
                drawPath(limb, primary, style = Stroke(width = w * 0.12f))
                drawPath(limb, highlight, style = Stroke(width = w * 0.04f))
                // Leather grip at center of limb
                drawLine(Color(0xFF4B2E1E), Offset(w * 0.60f, h * 0.30f), Offset(w * 0.70f, h * 0.42f), strokeWidth = w * 0.13f)
            }
            IconStyle.COMPASS -> {
                drawCircle(Color(0xFF475569), radius = w * 0.36f, center = Offset(cx, cy))
                drawCircle(primary, radius = w * 0.31f, center = Offset(cx, cy), style = Stroke(w * 0.08f))
                drawCircle(Color(0xFF1E293B), radius = w * 0.24f, center = Offset(cx, cy))
                drawLine(secondary, Offset(cx, cy), Offset(w * 0.68f, h * 0.30f), strokeWidth = w * 0.09f)
                drawLine(Color(0xFFF8FAFC), Offset(cx, cy), Offset(w * 0.32f, h * 0.70f), strokeWidth = w * 0.08f)
                drawCircle(Color(0xFFFCD34D), radius = w * 0.06f, center = Offset(cx, cy))
            }
            IconStyle.FISHING_ROD -> {
                drawLine(primary, Offset(w * 0.20f, h * 0.82f), Offset(w * 0.74f, h * 0.20f), strokeWidth = w * 0.10f)
                drawLine(highlight, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.72f, h * 0.22f), strokeWidth = w * 0.035f)
                drawLine(secondary, Offset(w * 0.74f, h * 0.20f), Offset(w * 0.78f, h * 0.66f), strokeWidth = w * 0.045f)
                drawArc(
                    color = Color(0xFFCBD5E1),
                    startAngle = 0f,
                    sweepAngle = 200f,
                    useCenter = false,
                    topLeft = Offset(w * 0.64f, h * 0.60f),
                    size = Size(w * 0.18f, h * 0.20f),
                    style = Stroke(w * 0.055f),
                )
            }
            IconStyle.BOWL -> {
                val bowl = Path().apply {
                    moveTo(w * 0.14f, h * 0.44f)
                    lineTo(w * 0.86f, h * 0.44f)
                    lineTo(w * 0.72f, h * 0.78f)
                    lineTo(w * 0.28f, h * 0.78f)
                    close()
                }
                drawPath(bowl, primary)
                drawRect(secondary, Offset(w * 0.22f, h * 0.44f), Size(w * 0.56f, h * 0.12f))
                drawPath(bowl, secondary, style = Stroke(w * 0.04f))
            }
            IconStyle.STEW -> {
                val bowl = Path().apply {
                    moveTo(w * 0.14f, h * 0.46f)
                    lineTo(w * 0.86f, h * 0.46f)
                    lineTo(w * 0.72f, h * 0.80f)
                    lineTo(w * 0.28f, h * 0.80f)
                    close()
                }
                drawPath(bowl, secondary)
                drawRect(primary, Offset(w * 0.20f, h * 0.40f), Size(w * 0.60f, h * 0.14f))
                drawCircle(Color(0xFFDC453E), radius = w * 0.08f, center = Offset(w * 0.38f, h * 0.42f))
                drawCircle(Color(0xFF9C724E), radius = w * 0.08f, center = Offset(w * 0.60f, h * 0.44f))
            }
            IconStyle.PAPER -> {
                drawRect(secondary, Offset(w * 0.22f, h * 0.16f), Size(w * 0.58f, h * 0.70f))
                drawRect(primary, Offset(w * 0.20f, h * 0.14f), Size(w * 0.56f, h * 0.68f))
                for (ry in listOf(0.30f, 0.46f, 0.62f)) {
                    drawLine(Color(0xFF94A3B8), Offset(w * 0.28f, h * ry), Offset(w * 0.66f, h * ry), strokeWidth = w * 0.045f)
                }
            }
            IconStyle.BOOK -> {
                drawRect(primary, Offset(w * 0.20f, h * 0.16f), Size(w * 0.60f, h * 0.68f))
                drawRect(secondary, Offset(w * 0.28f, h * 0.22f), Size(w * 0.48f, h * 0.56f))
                drawRect(primary, Offset(w * 0.20f, h * 0.16f), Size(w * 0.14f, h * 0.68f))
                drawLine(Color(0xFFFCD34D), Offset(w * 0.34f, h * 0.24f), Offset(w * 0.34f, h * 0.76f), strokeWidth = w * 0.045f)
            }
            IconStyle.TORCH -> {
                drawRect(Color(0xFF8C5E34), Offset(cx - w * 0.08f, h * 0.38f), Size(w * 0.16f, h * 0.48f))
                drawRect(Color(0xFF5C3A1B), Offset(cx, h * 0.38f), Size(w * 0.08f, h * 0.48f))
                drawRect(Color(0xFFFB923C), Offset(cx - w * 0.12f, h * 0.22f), Size(w * 0.24f, h * 0.20f))
                drawRect(Color(0xFFFDE047), Offset(cx - w * 0.08f, h * 0.14f), Size(w * 0.16f, h * 0.18f))
            }
            IconStyle.DOOR -> {
                drawRect(secondary, Offset(w * 0.24f, h * 0.12f), Size(w * 0.52f, h * 0.76f))
                drawRect(primary, Offset(w * 0.28f, h * 0.16f), Size(w * 0.44f, h * 0.68f))
                drawRect(Color(0xFF334155), Offset(w * 0.34f, h * 0.22f), Size(w * 0.32f, h * 0.20f))
                drawCircle(highlight, radius = w * 0.055f, center = Offset(w * 0.64f, h * 0.54f))
            }
            IconStyle.STAIRS -> {
                drawRect(secondary, Offset(w * 0.16f, h * 0.52f), Size(w * 0.68f, h * 0.32f))
                drawRect(primary, Offset(w * 0.16f, h * 0.52f), Size(w * 0.34f, h * 0.32f))
                drawRect(highlight, Offset(w * 0.48f, h * 0.20f), Size(w * 0.36f, h * 0.34f))
                drawRect(Color.Black.copy(alpha = 0.25f), Offset(w * 0.16f, h * 0.52f), Size(w * 0.68f, h * 0.32f), style = Stroke(w * 0.035f))
            }
            IconStyle.SLAB -> {
                val top = Path().apply {
                    moveTo(cx, h * 0.36f)
                    lineTo(w * 0.84f, h * 0.52f)
                    lineTo(cx, h * 0.68f)
                    lineTo(w * 0.16f, h * 0.52f)
                    close()
                }
                val left = Path().apply {
                    moveTo(w * 0.16f, h * 0.52f)
                    lineTo(cx, h * 0.68f)
                    lineTo(cx, h * 0.84f)
                    lineTo(w * 0.16f, h * 0.68f)
                    close()
                }
                val right = Path().apply {
                    moveTo(cx, h * 0.68f)
                    lineTo(w * 0.84f, h * 0.52f)
                    lineTo(w * 0.84f, h * 0.68f)
                    lineTo(cx, h * 0.84f)
                    close()
                }
                drawPath(top, highlight)
                drawPath(left, primary)
                drawPath(right, secondary)
            }
            IconStyle.FENCE -> {
                drawRect(primary, Offset(w * 0.20f, h * 0.18f), Size(w * 0.16f, h * 0.66f))
                drawRect(primary, Offset(w * 0.64f, h * 0.18f), Size(w * 0.16f, h * 0.66f))
                drawRect(highlight, Offset(w * 0.14f, h * 0.32f), Size(w * 0.72f, h * 0.12f))
                drawRect(secondary, Offset(w * 0.14f, h * 0.56f), Size(w * 0.72f, h * 0.12f))
            }
            IconStyle.LADDER -> {
                drawRect(primary, Offset(w * 0.24f, h * 0.14f), Size(w * 0.12f, h * 0.72f))
                drawRect(primary, Offset(w * 0.64f, h * 0.14f), Size(w * 0.12f, h * 0.72f))
                for (ry in listOf(0.24f, 0.44f, 0.64f)) {
                    drawRect(highlight, Offset(w * 0.26f, h * ry), Size(w * 0.48f, h * 0.09f))
                }
            }
            IconStyle.SIGN -> {
                drawRect(secondary, Offset(cx - w * 0.07f, h * 0.52f), Size(w * 0.14f, h * 0.34f))
                drawRect(primary, Offset(w * 0.14f, h * 0.20f), Size(w * 0.72f, h * 0.38f))
                drawLine(secondary, Offset(w * 0.24f, h * 0.32f), Offset(w * 0.76f, h * 0.32f), strokeWidth = w * 0.05f)
                drawLine(secondary, Offset(w * 0.24f, h * 0.46f), Offset(w * 0.64f, h * 0.46f), strokeWidth = w * 0.05f)
            }
            IconStyle.PAINTING -> {
                drawRect(secondary, Offset(w * 0.14f, h * 0.18f), Size(w * 0.72f, h * 0.64f))
                drawRect(Color(0xFF38BDF8), Offset(w * 0.22f, h * 0.26f), Size(w * 0.56f, h * 0.26f))
                drawRect(Color(0xFF4CAF50), Offset(w * 0.22f, h * 0.52f), Size(w * 0.56f, h * 0.22f))
                drawCircle(Color(0xFFFDE047), radius = w * 0.08f, center = Offset(w * 0.64f, h * 0.36f))
            }
            IconStyle.FISH -> {
                val tail = Path().apply {
                    moveTo(w * 0.14f, h * 0.28f)
                    lineTo(w * 0.34f, cy)
                    lineTo(w * 0.14f, h * 0.72f)
                    close()
                }
                val body = Path().apply {
                    moveTo(w * 0.28f, cy)
                    lineTo(w * 0.56f, h * 0.26f)
                    lineTo(w * 0.86f, cy)
                    lineTo(w * 0.56f, h * 0.74f)
                    close()
                }
                drawPath(tail, secondary)
                drawPath(body, primary)
                drawCircle(highlight, radius = w * 0.08f, center = Offset(w * 0.58f, h * 0.42f))
                drawCircle(Color(0xFF0F172A), radius = w * 0.055f, center = Offset(w * 0.72f, h * 0.46f))
            }
            IconStyle.SEED_BAG -> {
                // Burlap seed pouch + cinched neck + twine cord + emerald sprout emblem
                val pouch = Path().apply {
                    moveTo(w * 0.34f, h * 0.30f)
                    lineTo(w * 0.66f, h * 0.30f)
                    lineTo(w * 0.80f, h * 0.78f)
                    lineTo(w * 0.66f, h * 0.86f)
                    lineTo(w * 0.34f, h * 0.86f)
                    lineTo(w * 0.20f, h * 0.78f)
                    close()
                }
                drawPath(pouch, primary)
                // Flared top ruffle
                drawRect(highlight, Offset(w * 0.30f, h * 0.16f), Size(w * 0.40f, h * 0.14f))
                // Cinch band
                drawRect(secondary, Offset(w * 0.30f, h * 0.28f), Size(w * 0.40f, h * 0.08f))
                // Pouched shading & crisp border
                drawRect(secondary.copy(alpha = 0.35f), Offset(cx, h * 0.36f), Size(w * 0.22f, h * 0.46f))
                drawPath(pouch, secondary, style = Stroke(w * 0.04f))
                // Emerald sprout crest on front
                drawRect(Color(0xFF4ADE80), Offset(cx - w * 0.04f, h * 0.52f), Size(w * 0.08f, h * 0.20f))
                drawCircle(Color(0xFF86EFAC), radius = w * 0.10f, center = Offset(w * 0.42f, h * 0.52f))
                drawCircle(Color(0xFF22C55E), radius = w * 0.10f, center = Offset(w * 0.58f, h * 0.52f))
            }
            IconStyle.BIOME_SEED -> {
                // Faceted biome seed pod matching the biome's primary/secondary palette + leaf crest
                val pod = Path().apply {
                    moveTo(cx, h * 0.22f)
                    lineTo(w * 0.78f, h * 0.48f)
                    lineTo(w * 0.70f, h * 0.82f)
                    lineTo(cx, h * 0.90f)
                    lineTo(w * 0.30f, h * 0.82f)
                    lineTo(w * 0.22f, h * 0.48f)
                    close()
                }
                drawPath(pod, primary)
                val core = Path().apply {
                    moveTo(cx, h * 0.34f)
                    lineTo(w * 0.64f, h * 0.54f)
                    lineTo(cx, h * 0.78f)
                    lineTo(w * 0.36f, h * 0.54f)
                    close()
                }
                drawPath(core, highlight)
                drawPath(pod, secondary, style = Stroke(w * 0.045f))
                // Top sprout crest
                drawLine(secondary, Offset(cx, h * 0.26f), Offset(cx, h * 0.12f), strokeWidth = w * 0.07f)
                drawCircle(highlight, radius = w * 0.09f, center = Offset(w * 0.60f, h * 0.18f))
            }
        }
    }
}
