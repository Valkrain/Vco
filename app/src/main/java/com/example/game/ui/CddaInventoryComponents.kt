package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.core.NearbyGroundDropHud
import com.example.game.core.PackSortMode
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

/**
 * Compact CDDA Pack drawer toolbar with tap-to-move toggle and one-tap Backpack sort modes
 * (Weight, Volume, Category). All controls enforce 48.dp minimum touch targets.
 */
@Composable
internal fun CddaPackToolbar(
    moveModeActive: Boolean,
    heldSlot: InventorySlot?,
    activeSortMode: PackSortMode?,
    onToggleMoveMode: () -> Unit,
    onSort: (PackSortMode) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .testTag("cdda_pack_toolbar"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isMoving = moveModeActive || heldSlot != null
        val moveBg = if (isMoving) SolarGold.copy(alpha = 0.25f) else SteelSurface
        val moveBorder = if (isMoving) SolarGold else SteelBorder
        Box(
            modifier = Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(moveBg)
                .border(1.5.dp, moveBorder, RoundedCornerShape(6.dp))
                .clickable(onClick = onToggleMoveMode)
                .padding(horizontal = 10.dp)
                .testTag("btn_cdda_move_mode"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(if (isMoving) R.string.cdda_toolbar_moving else R.string.cdda_toolbar_move),
                style = MaterialTheme.typography.labelSmall,
                color = if (isMoving) SolarGold else CrispIvory,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = stringResource(R.string.cdda_toolbar_sort),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
            fontWeight = FontWeight.SemiBold,
        )
        PackSortMode.entries.forEach { mode ->
            val selected = activeSortMode == mode
            val accent = Color(0xFF38BDF8)
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (selected) accent.copy(alpha = 0.24f) else SteelSurface)
                    .border(1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(6.dp))
                    .clickable { onSort(mode) }
                    .padding(horizontal = 10.dp)
                    .testTag("btn_cdda_sort_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.shortLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) accent else CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/**
 * Dedicated Ground Drop Zone target shown in tap-to-move mode. Tapping while holding a slot
 * opens the mandatory Quantity Slider drop popup.
 */
@Composable
internal fun CddaGroundDropZone(
    heldSlot: InventorySlot?,
    onDropTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = heldSlot != null && !heldSlot.isEmpty
    val isFilthy = active && CddaClothingAndArmor.isFilthy(heldSlot)
    val bg = if (active) Color(0xFF7F1D1D).copy(alpha = 0.72f) else ObsidianSlateDeep
    val borderCol = if (active) Color(0xFFEF4444) else SteelBorder
    val label = if (active) {
        val rawName = ItemRegistry.nameOf(heldSlot.itemId)
        val displayName = if (isFilthy) stringResource(R.string.item_name_filthy, rawName) else rawName
        stringResource(R.string.cdda_drop_zone_active, displayName)
    } else {
        stringResource(R.string.cdda_drop_zone_idle)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(if (active) 2.dp else 1.dp, borderCol, RoundedCornerShape(6.dp))
            .clickable(enabled = active, onClick = onDropTap)
            .padding(horizontal = 10.dp)
            .testTag("cdda_ground_drop_zone"),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                isFilthy -> FilthyBrown
                active -> CrispIvory
                else -> MutedMist
            },
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * CDDA Nearby Ground Items pickup & drop panel (Advanced Inventory equivalent).
 */
@Composable
internal fun CddaNearbyGroundPanel(
    drops: List<NearbyGroundDropHud>,
    heldSlot: InventorySlot?,
    onDropHeldHere: () -> Unit,
    onPickupOne: (Long) -> Unit,
    onPickupAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.cdda_ground_header),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold,
            )
            if (drops.isNotEmpty()) {
                Button(
                    onClick = onPickupAll,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidEmerald,
                        contentColor = ObsidianSlateDeep,
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_ground_get_all"),
                ) {
                    Text(
                        text = stringResource(R.string.cdda_ground_get_all),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.cdda_ground_manual_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )
        if (heldSlot != null && !heldSlot.isEmpty) {
            CddaGroundDropZone(
                heldSlot = heldSlot,
                onDropTap = onDropHeldHere,
            )
        }
        if (drops.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(16.dp)
                    .testTag("cdda_ground_empty_state"),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.cdda_ground_empty_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.cdda_ground_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).testTag("cdda_ground_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(drops, key = { it.id }) { drop ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.dp, if (drop.isFilthy) FilthyBrown.copy(alpha = 0.75f) else SteelBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp)
                            .testTag("ground_item_row_${drop.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PixelItemIcon(drop.itemId, Modifier.size(32.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.craft_output_qty,
                                        ItemRegistry.nameOf(drop.itemId),
                                        drop.count,
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (drop.isFilthy) FilthyBrown else CrispIvory,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (drop.isFilthy) {
                                    Text(
                                        text = stringResource(R.string.vicinity_badge_filthy),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianSlateDeep,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier
                                            .background(FilthyBrown, RoundedCornerShape(4.dp))
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                    )
                                }
                            }
                            Text(
                                text = stringResource(
                                    R.string.cdda_ground_row_meta,
                                    CddaWeightAndEncumbrance.formatWeight(drop.totalWeightGrams),
                                    CddaWeightAndEncumbrance.formatVolume(drop.totalVolumeMl),
                                    drop.distance,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF38BDF8),
                            )
                        }
                        Button(
                            onClick = { onPickupOne(drop.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SteelSurface,
                                contentColor = CrispIvory,
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_ground_get_${drop.id}"),
                        ) {
                            Text(
                                text = stringResource(R.string.cdda_ground_get),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Mandatory Quantity Slider drop confirmation modal displayed before every drop in CDDA mode.
 * Shows exact count selector (`1..maxCount`), quick presets (`1`, `½`, `MAX`), and live
 * weight & volume freed preview.
 */
@Composable
internal fun CddaDropQuantityDialog(
    slot: InventorySlot,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    val maxCount = slot.count.coerceAtLeast(1)
    var sliderValue by remember(slot.itemId, maxCount) { mutableFloatStateOf(maxCount.toFloat()) }
    val chosenCount = sliderValue.roundToInt().coerceIn(1, maxCount)
    val unitSpec = CddaWeightAndEncumbrance.specFor(slot.itemId)
    val freedWeight = unitSpec.weightGrams * chosenCount
    val freedVolume = unitSpec.volumeMl * chosenCount
    val rawName = ItemRegistry.nameOf(slot.itemId)
    val isFilthy = CddaClothingAndArmor.isFilthy(slot)
    val itemName = if (isFilthy) stringResource(R.string.item_name_filthy, rawName) else rawName

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ObsidianSlateDeep,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(2.dp, Color(0xFFEF4444).copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                .testTag("cdda_drop_dialog"),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PixelItemIcon(slot.itemId, Modifier.size(38.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.cdda_drop_dialog_title, itemName),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isFilthy) FilthyBrown else CrispIvory,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(
                                R.string.cdda_drop_dialog_frees,
                                CddaWeightAndEncumbrance.formatWeight(freedWeight),
                                CddaWeightAndEncumbrance.formatVolume(freedVolume),
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = SolarGold,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("cdda_drop_dialog_frees"),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.cdda_drop_dialog_qty, chosenCount, maxCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
                if (maxCount > 1) {
                    Slider(
                        value = sliderValue,
                        onValueChange = { sliderValue = it },
                        valueRange = 1f..maxCount.toFloat(),
                        steps = (maxCount - 2).coerceAtLeast(0).coerceAtMost(30),
                        colors = SliderDefaults.colors(
                            thumbColor = SolarGold,
                            activeTrackColor = Color(0xFFEF4444),
                            inactiveTrackColor = SteelSurface,
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("cdda_drop_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val presets = listOf(
                            stringResource(R.string.cdda_drop_preset_one) to 1,
                            stringResource(R.string.cdda_drop_preset_half) to maxOf(1, maxCount / 2),
                            stringResource(R.string.cdda_drop_preset_max) to maxCount,
                        )
                        presets.forEach { (label, qty) ->
                            val selected = chosenCount == qty
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (selected) SolarGold.copy(alpha = 0.25f) else SteelSurface)
                                    .border(1.dp, if (selected) SolarGold else SteelBorder, RoundedCornerShape(6.dp))
                                    .clickable { sliderValue = qty.toFloat() }
                                    .testTag("btn_drop_preset_$label"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) SolarGold else CrispIvory,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SteelSurface,
                            contentColor = CrispIvory,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_drop_dialog_cancel"),
                    ) {
                        Text(stringResource(R.string.craft_cancel_action), style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { onConfirm(chosenCount) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFB91C1C),
                            contentColor = CrispIvory,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_drop_dialog_confirm"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_drop_dialog_confirm, chosenCount),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}
