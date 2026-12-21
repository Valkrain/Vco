package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemDef
import com.example.game.core.ItemRegistry
import com.example.game.core.ToolEnchant
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

/**
 * Compact dark-slate item readout showing an item's icon, full name, and quick stats
 * (category, tier, defense/heal, enchant, and stack count) inside inventory and chest drawers.
 */
@Composable
internal fun ItemInspectorBar(
    slot: InventorySlot?,
    emptyHint: String,
    cardTag: String,
    nameTag: String,
    modifier: Modifier = Modifier,
) {
    val activeSlot = slot?.takeIf { !it.isEmpty }
    val def = activeSlot?.let { ItemRegistry.get(it.itemId) }
    val isEnchanted = activeSlot != null && activeSlot.enchant != ToolEnchant.NONE
    val borderColor = when {
        isEnchanted -> ArcaneAmethyst.copy(alpha = 0.75f)
        activeSlot != null -> VoidEmerald.copy(alpha = 0.6f)
        else -> SteelBorder
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 42.dp)
            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(cardTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (activeSlot != null) {
            PixelItemIcon(
                itemId = activeSlot.itemId,
                modifier = Modifier.size(30.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                val baseName = def?.name ?: ItemRegistry.nameOf(activeSlot.itemId)
                Text(
                    text = baseName,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isEnchanted) ArcaneAmethyst else CrispIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag(nameTag),
                )
                val metaParts = buildInspectorMeta(def, activeSlot)
                if (metaParts.isNotEmpty()) {
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isEnchanted) ArcaneAmethyst.copy(alpha = 0.9f) else MutedMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        } else {
            Text(
                text = emptyHint,
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun buildInspectorMeta(def: ItemDef?, slot: InventorySlot): String {
    val parts = ArrayList<String>(3)
    if (def != null) {
        val catLabel = when (def.category) {
            ItemCategory.BLOCK -> stringResource(R.string.inspector_cat_block)
            ItemCategory.MATERIAL -> stringResource(R.string.inspector_cat_material)
            ItemCategory.TOOL -> stringResource(R.string.inspector_cat_tool, def.toolTier.label)
            ItemCategory.WEAPON -> stringResource(R.string.inspector_cat_weapon, def.attackDamage.roundToInt())
            ItemCategory.ARMOR -> stringResource(R.string.inspector_cat_armor, def.armorDefense.roundToInt().coerceAtLeast(1))
            ItemCategory.FOOD -> stringResource(R.string.inspector_cat_food, def.healAmount.roundToInt())
            ItemCategory.ORB -> stringResource(R.string.inspector_cat_orb)
        }
        parts.add(catLabel)
    }
    if (slot.enchant != ToolEnchant.NONE) {
        parts.add(ToolEnchant.displayName(slot.enchant))
    }
    if (slot.count > 1) {
        parts.add(stringResource(R.string.inspector_count_suffix, slot.count))
    }
    return parts.joinToString(" · ")
}
