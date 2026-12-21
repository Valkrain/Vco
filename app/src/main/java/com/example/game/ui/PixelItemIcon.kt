package com.example.game.ui

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import com.example.game.core.ItemRegistry
import com.example.game.render.ItemIconAtlas

/**
 * Renders the cached 64x64 cel-shaded atlas-textured icon for any inventory, hotbar,
 * crafting, furnace, chest, or boss altar slot. Block items display real isometric
 * projections of the live 1024x1024 world atlas; non-block items display matching
 * 64x64 painted cel-shaded sprites.
 */
@Composable
fun PixelItemIcon(
    itemId: Int,
    modifier: Modifier = Modifier,
) {
    val def = ItemRegistry.get(itemId) ?: return
    val icon = remember(itemId) { ItemIconAtlas.getImageBitmap(itemId) } ?: return
    Image(
        bitmap = icon,
        contentDescription = def.name,
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.Medium,
        modifier = modifier,
    )
}
