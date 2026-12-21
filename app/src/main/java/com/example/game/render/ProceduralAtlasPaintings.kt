package com.example.game.render

import com.example.game.core.TileId
import com.example.game.render.AtlasPainter.coolShadow
import com.example.game.render.AtlasPainter.paintBevel64
import com.example.game.render.AtlasPainter.paintCircle64
import com.example.game.render.AtlasPainter.paintLine64
import com.example.game.render.AtlasPainter.paintPoly64
import com.example.game.render.AtlasPainter.paintRect64
import com.example.game.render.AtlasPainter.warmHighlight
import kotlin.math.abs

/**
 * High-resolution (64x64) cel-shaded framed wall paintings for the procedural atlas.
 * Each canvas uses crisp flat tonal bands, warm sunlit highlights, cool shadows, and
 * a beveled hardwood frame matching the world aesthetic.
 */
internal object ProceduralAtlasPaintings {
    fun paintAll(c: AtlasCanvas) {
        val darkOak = 0xFF6B421E.toInt()
        val warmOak = 0xFFA87844.toInt()

        // Main Painting (204): Sunset Mountain Valley
        paintFramed(c, TileId.PAINTING, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 24f, 0f, 0xFF38BDF8.toInt())
            c.paintRect64(id, 6f, 20f, 58f, 32f, 0f, 0xFFFB923C.toInt())
            c.paintRect64(id, 6f, 30f, 58f, 40f, 0f, 0xFFFDA4AF.toInt())
            c.paintCircle64(id, 44f, 20f, 7.5f, 0xFFFEF08A.toInt())
            c.paintCircle64(id, 43f, 19f, 5.2f, 0xFFFFFFFF.toInt())
            // Layered mountain silhouettes
            c.paintPoly64(id, floatArrayOf(6f, 24f, 40f, 58f, 58f, 6f), floatArrayOf(38f, 20f, 35f, 28f, 48f, 48f), 0xFF475569.toInt())
            c.paintPoly64(id, floatArrayOf(6f, 24f, 26f, 6f), floatArrayOf(38f, 20f, 42f, 42f), 0xFF64748B.toInt())
            c.paintPoly64(id, floatArrayOf(20f, 24f, 29f), floatArrayOf(23.5f, 20f, 24.5f), 0xFFF1F5F9.toInt())
            // Meadow foreground
            c.paintRect64(id, 6f, 44f, 58f, 58f, 0f, 0xFF2E7D32.toInt())
            c.paintRect64(id, 6f, 44f, 58f, 49f, 0f, 0xFF4CAF50.toInt())
            c.paintCircle64(id, 18f, 48f, 5.5f, 0xFF15803D.toInt())
            c.paintCircle64(id, 49f, 47f, 6.5f, 0xFF15803D.toInt())
        }

        // 0: Sky Island
        paintFramed(c, TileId.PAINTING_0, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 34f, 0f, 0xFF38BDF8.toInt())
            c.paintRect64(id, 6f, 34f, 58f, 58f, 0f, 0xFF0284C7.toInt())
            // Fluffy cel clouds
            c.paintCircle64(id, 17f, 17f, 5f, 0xFFF8FAFC.toInt())
            c.paintCircle64(id, 23f, 15f, 6f, 0xFFF8FAFC.toInt())
            c.paintCircle64(id, 28f, 18f, 4.5f, 0xFFE0F2FE.toInt())
            c.paintCircle64(id, 48f, 22f, 4.5f, 0xFFF8FAFC.toInt())
            // Floating island chunk
            c.paintPoly64(id, floatArrayOf(15f, 49f, 42f, 32f, 21f), floatArrayOf(34f, 34f, 46f, 51f, 44f), 0xFF64748B.toInt())
            c.paintRect64(id, 15f, 34f, 49f, 40f, 2f, 0xFF7E5535.toInt())
            c.paintRect64(id, 14f, 31f, 50f, 36f, 2.5f, 0xFF4ADE80.toInt())
            c.paintRect64(id, 15f, 31f, 49f, 33.5f, 1f, 0xFF86EFAC.toInt())
            // Oak tree silhouette
            c.paintRect64(id, 29f, 22f, 34f, 32f, 1f, 0xFF6B4728.toInt())
            c.paintCircle64(id, 31.5f, 18f, 8.5f, 0xFF15803D.toInt())
            c.paintCircle64(id, 29.5f, 16f, 6.2f, 0xFF22C55E.toInt())
            c.paintCircle64(id, 27.5f, 14f, 3.0f, 0xFF86EFAC.toInt())
        }

        // 1: Void Eclipse
        paintFramed(c, TileId.PAINTING_1, 0xFF3B0764.toInt(), 0xFF7E22CE.toInt()) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF17143A.toInt())
            c.paintCircle64(id, 32f, 32f, 22f, 0xFF2E1065.toInt())
            c.paintCircle64(id, 32f, 32f, 16.5f, 0xFFC084FC.toInt())
            c.paintCircle64(id, 32f, 32f, 13.5f, 0xFFE879F9.toInt())
            c.paintCircle64(id, 32f, 32f, 11.2f, 0xFF090514.toInt())
            // Stars
            for ((sx, sy, sr) in listOf(
                Triple(13f, 14f, 1.4f),
                Triple(50f, 15f, 1.6f),
                Triple(15f, 48f, 1.3f),
                Triple(49f, 46f, 1.5f),
                Triple(24f, 11f, 1.1f),
            )) {
                c.paintCircle64(id, sx, sy, sr, 0xFFFEF08A.toInt())
            }
        }

        // 2: Sunset Peaks
        paintFramed(c, TileId.PAINTING_2, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 22f, 0f, 0xFFFB7185.toInt())
            c.paintRect64(id, 6f, 20f, 58f, 38f, 0f, 0xFFFB923C.toInt())
            c.paintCircle64(id, 42f, 21f, 8.5f, 0xFFFDE047.toInt())
            c.paintPoly64(id, floatArrayOf(6f, 22f, 37f, 52f, 58f, 58f, 6f), floatArrayOf(42f, 22f, 36f, 25f, 32f, 58f, 58f), 0xFF475569.toInt())
            c.paintPoly64(id, floatArrayOf(6f, 22f, 22f, 6f), floatArrayOf(42f, 22f, 46f, 46f), 0xFF64748B.toInt())
            c.paintRect64(id, 6f, 45f, 58f, 58f, 0f, 0xFF1E293B.toInt())
            c.paintLine64(id, 30f, 48f, 52f, 48f, 1.3f, 0xFFFCA5A5.toInt())
        }

        // 3: Emerald Creeper
        paintFramed(c, TileId.PAINTING_3, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF16A34A.toInt())
            c.paintRect64(id, 10f, 10f, 34f, 30f, 3f, 0xFF22C55E.toInt())
            c.paintRect64(id, 34f, 26f, 54f, 52f, 3f, 0xFF15803D.toInt())
            // Iconic blocky face
            c.paintRect64(id, 15f, 20f, 27f, 32f, 1.5f, 0xFF0F172A.toInt())
            c.paintRect64(id, 37f, 20f, 49f, 32f, 1.5f, 0xFF0F172A.toInt())
            c.paintRect64(id, 27f, 32f, 37f, 42f, 1f, 0xFF0F172A.toInt())
            c.paintRect64(id, 20f, 36f, 27f, 50f, 1f, 0xFF0F172A.toInt())
            c.paintRect64(id, 37f, 36f, 44f, 50f, 1f, 0xFF0F172A.toInt())
            c.paintRect64(id, 27f, 42f, 37f, 46f, 0.5f, 0xFF0F172A.toInt())
        }

        // 4: Nether Portal
        paintFramed(c, TileId.PAINTING_4, 0xFF1E1B4B.toInt(), 0xFF4C1D95.toInt()) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF450A0A.toInt())
            c.paintRect64(id, 6f, 46f, 58f, 58f, 0f, 0xFF7F1D1D.toInt())
            c.paintRect64(id, 13f, 11f, 51f, 51f, 3f, 0xFF1E293B.toInt())
            c.paintRect64(id, 19f, 17f, 45f, 45f, 2f, 0xFF7E22CE.toInt())
            c.paintCircle64(id, 32f, 31f, 10f, 0xFFA855F7.toInt())
            c.paintCircle64(id, 32f, 31f, 6f, 0xFFE879F9.toInt())
            c.paintCircle64(id, 29f, 28f, 2.5f, 0xFFFDF4FF.toInt())
        }

        // 5: Starlit Ocean
        paintFramed(c, TileId.PAINTING_5, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 33f, 0f, 0xFF0F172A.toInt())
            c.paintRect64(id, 6f, 33f, 58f, 58f, 0f, 0xFF0369A1.toInt())
            c.paintCircle64(id, 46f, 16f, 5.5f, 0xFFF8FAFC.toInt())
            for ((sx, sy) in listOf(14f to 13f, 26f to 18f, 18f to 24f, 35f to 12f)) {
                c.paintCircle64(id, sx, sy, 1.3f, 0xFFE0F2FE.toInt())
            }
            for (wy in listOf(35f, 43f, 51f)) {
                c.paintLine64(id, 8f, wy, 56f, wy, 2.2f, if (wy < 40f) 0xFF38BDF8.toInt() else 0xFF0284C7.toInt())
            }
            c.paintLine64(id, 36f, 35f, 52f, 35f, 1.4f, 0xFFE0F2FE.toInt())
        }

        // 6: Golden Crown
        paintFramed(c, TileId.PAINTING_6, 0xFF450A0A.toInt(), 0xFF991B1B.toInt()) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF7F1D1D.toInt())
            c.paintCircle64(id, 32f, 34f, 19f, 0xFF991B1B.toInt())
            val xs = floatArrayOf(14f, 17f, 26f, 32f, 38f, 47f, 50f, 14f)
            val ys = floatArrayOf(46f, 22f, 34f, 18f, 34f, 22f, 46f, 46f)
            c.paintPoly64(id, xs, ys, 0xFFD97706.toInt())
            c.paintRect64(id, 14f, 37f, 50f, 47f, 2f, 0xFFFACC15.toInt())
            c.paintLine64(id, 16f, 39f, 48f, 39f, 1.4f, 0xFFFEF08A.toInt())
            c.paintCircle64(id, 32f, 42f, 3.0f, 0xFF22D3EE.toInt())
            c.paintCircle64(id, 21f, 42f, 2.2f, 0xFFF43F5E.toInt())
            c.paintCircle64(id, 43f, 42f, 2.2f, 0xFF4ADE80.toInt())
        }

        // 7: Moss Golem
        paintFramed(c, TileId.PAINTING_7, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF1E293B.toInt())
            c.paintRect64(id, 12f, 36f, 52f, 56f, 4f, 0xFF3F6212.toInt())
            c.paintRect64(id, 14f, 36f, 50f, 46f, 3f, 0xFF4D8B46.toInt())
            c.paintRect64(id, 19f, 14f, 45f, 38f, 4f, 0xFF3F6212.toInt())
            c.paintRect64(id, 21f, 15f, 43f, 35f, 3f, 0xFF65A30D.toInt())
            c.paintCircle64(id, 26f, 25f, 3.0f, 0xFF6EE7B7.toInt())
            c.paintCircle64(id, 38f, 25f, 3.0f, 0xFF6EE7B7.toInt())
            c.paintRect64(id, 29f, 28f, 35f, 34f, 1f, 0xFF365314.toInt())
        }

        // 8: Ender Dragon
        paintFramed(c, TileId.PAINTING_8, 0xFF3B0764.toInt(), 0xFF7E22CE.toInt()) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF2E1065.toInt())
            // Wings
            c.paintPoly64(id, floatArrayOf(8f, 24f, 24f, 10f), floatArrayOf(22f, 28f, 42f, 36f), 0xFF3F3F46.toInt())
            c.paintPoly64(id, floatArrayOf(56f, 40f, 40f, 54f), floatArrayOf(22f, 28f, 42f, 36f), 0xFF3F3F46.toInt())
            // Head & body
            c.paintRect64(id, 23f, 16f, 41f, 50f, 3f, 0xFF18181B.toInt())
            c.paintRect64(id, 25f, 18f, 39f, 28f, 2f, 0xFF27272A.toInt())
            c.paintRect64(id, 25f, 23f, 30f, 26f, 0.8f, 0xFFE879F9.toInt())
            c.paintRect64(id, 34f, 23f, 39f, 26f, 0.8f, 0xFFE879F9.toInt())
            c.paintLine64(id, 26f, 16f, 24f, 10f, 1.8f, 0xFF52525B.toInt())
            c.paintLine64(id, 38f, 16f, 40f, 10f, 1.8f, 0xFF52525B.toInt())
        }

        // 9: Cherry Blossom
        paintFramed(c, TileId.PAINTING_9, darkOak, warmOak) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFFBAE6FD.toInt())
            c.paintRect64(id, 6f, 46f, 58f, 58f, 0f, 0xFF86EFAC.toInt())
            c.paintRect64(id, 29f, 29f, 36f, 50f, 1.5f, 0xFF40252C.toInt())
            c.paintCircle64(id, 23f, 24f, 10f, 0xFFF472B6.toInt())
            c.paintCircle64(id, 40f, 25f, 9f, 0xFFF472B6.toInt())
            c.paintCircle64(id, 32f, 19f, 11f, 0xFFF9A8D4.toInt())
            c.paintCircle64(id, 29f, 16f, 6.5f, 0xFFFBCFE0.toInt())
            // Floating petals
            for ((px, py) in listOf(14f to 36f, 48f to 38f, 20f to 42f, 44f to 33f)) {
                c.paintCircle64(id, px, py, 1.6f, 0xFFFCE7F3.toInt())
            }
        }

        // 10: Obsidian Spire
        paintFramed(c, TileId.PAINTING_10, 0xFF1E1B4B.toInt(), 0xFF4338CA.toInt()) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 30f, 0f, 0xFF312E81.toInt())
            c.paintRect64(id, 6f, 30f, 58f, 58f, 0f, 0xFF1E1B2E.toInt())
            c.paintPoly64(id, floatArrayOf(22f, 32f, 42f, 42f, 22f), floatArrayOf(54f, 11f, 54f, 58f, 58f), 0xFF111827.toInt())
            c.paintLine64(id, 29f, 20f, 25f, 52f, 1.5f, 0xFF6366F1.toInt())
            c.paintCircle64(id, 32f, 11f, 2.8f, 0xFFC084FC.toInt())
        }

        // 11: Crystal Cavern
        paintFramed(c, TileId.PAINTING_11, 0xFF134E4A.toInt(), 0xFF0F766E.toInt()) { id ->
            c.paintRect64(id, 6f, 6f, 58f, 58f, 0f, 0xFF1E293B.toInt())
            c.paintPoly64(id, floatArrayOf(14f, 20f, 27f, 25f, 16f), floatArrayOf(54f, 28f, 54f, 56f, 56f), 0xFF0D9488.toInt())
            c.paintPoly64(id, floatArrayOf(35f, 43f, 50f, 48f, 37f), floatArrayOf(54f, 18f, 54f, 56f, 56f), 0xFF2DD4BF.toInt())
            c.paintPoly64(id, floatArrayOf(24f, 31f, 37f), floatArrayOf(54f, 35f, 54f), 0xFF99F6E4.toInt())
            c.paintLine64(id, 42f, 24f, 39f, 49f, 1.5f, 0xFFCCFBF1.toInt())
        }
    }

    private fun paintFramed(
        c: AtlasCanvas,
        tileId: Int,
        frameDark: Int,
        frameLight: Int,
        drawArt: (Int) -> Unit,
    ) {
        c.clearTile(tileId, frameDark)
        // Warm outer hardwood frame
        c.paintRect64(tileId, 2f, 2f, 62f, 62f, 1f, frameLight)
        c.paintBevel64(tileId, warmHighlight(frameLight, 0.2f), coolShadow(frameDark, 0.22f), 3)
        // Recessed mat shadow
        c.paintRect64(tileId, 5f, 5f, 59f, 59f, 0.5f, coolShadow(frameDark, 0.3f))
        drawArt(tileId)
    }
}
