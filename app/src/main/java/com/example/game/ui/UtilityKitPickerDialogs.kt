package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.PlayerSkills
import com.example.game.core.SewingKitChoice
import com.example.game.sim.CddaFieldUtilities
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

/**
 * Target-picker dialog for choosing which damaged tool/weapon to restore with a Repair Kit.
 */
@Composable
internal fun RepairKitPickerDialog(
    slots: List<InventorySlot>,
    skills: PlayerSkills,
    onSelectTarget: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val targets = CddaFieldUtilities.listRepairTargets(slots, skills)
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(10.dp))
                .border(1.5.dp, SolarGold, RoundedCornerShape(10.dp))
                .padding(14.dp)
                .testTag("repair_kit_picker_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.repair_picker_title),
                style = MaterialTheme.typography.titleMedium,
                color = SolarGold,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.repair_picker_subtitle),
                style = MaterialTheme.typography.labelLarge,
                color = CrispIvory,
            )
            if (targets.isEmpty()) {
                Text(
                    text = stringResource(R.string.repair_picker_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedMist,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(targets, key = { it.slotIndex }) { opt ->
                        val ratio = (opt.currentDur.toFloat() / opt.maxDur.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                .border(1.dp, SolarGold.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PixelItemIcon(opt.itemId, Modifier.size(30.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = opt.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrispIvory,
                                    fontWeight = FontWeight.Bold,
                                )
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp),
                                    color = SolarGold,
                                    trackColor = SteelSurface,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.repair_picker_restore_line,
                                        opt.currentDur,
                                        opt.maxDur,
                                        opt.projectedDur,
                                        opt.maxDur,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoidEmerald,
                                )
                            }
                            Button(
                                onClick = { onSelectTarget(opt.slotIndex) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SolarGold,
                                    contentColor = ObsidianSlateDeep,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_repair_target_${opt.slotIndex}"),
                            ) {
                                Text(
                                    text = stringResource(R.string.repair_picker_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SteelSurface,
                    contentColor = CrispIvory,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_repair_picker_close"),
            ) {
                Text(stringResource(R.string.picker_dialog_close), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * Target-picker dialog for choosing what to stitch or mend with a Sewing Kit.
 */
@Composable
internal fun SewingKitPickerDialog(
    slots: List<InventorySlot>,
    onChoose: (SewingKitChoice, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val slotArray = slots.toTypedArray()
    val ragCount = InventoryOps.countOf(slotArray, ItemId.CLOTH_RAG)
    val canStitch = ragCount >= 2
    val garments = CddaFieldUtilities.listDamagedGarments(slots)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 430.dp)
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald, RoundedCornerShape(10.dp))
                .padding(14.dp)
                .testTag("sewing_kit_picker_dialog"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.sewing_picker_title),
                style = MaterialTheme.typography.titleMedium,
                color = VoidEmerald,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.sewing_picker_rags, ragCount),
                style = MaterialTheme.typography.labelLarge,
                color = if (canStitch) CrispIvory else SolarGold,
            )

            SewingRecipeRow(
                itemId = ItemId.BANDAGE,
                title = stringResource(R.string.sewing_option_bandage),
                detail = stringResource(R.string.sewing_option_cost_rags),
                enabled = canStitch,
                tag = "btn_sewing_bandage",
                onClick = { onChoose(SewingKitChoice.BANDAGE, -1) },
            )
            SewingRecipeRow(
                itemId = ItemId.FABRIC_PATCH,
                title = stringResource(R.string.sewing_option_patch),
                detail = stringResource(R.string.sewing_option_cost_rags),
                enabled = canStitch,
                tag = "btn_sewing_patch",
                onClick = { onChoose(SewingKitChoice.FABRIC_PATCH, -1) },
            )

            if (garments.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.sewing_picker_garments_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarGold,
                    fontWeight = FontWeight.Bold,
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(garments, key = { it.slotIndex }) { g ->
                        val ratio = (g.currentDur.toFloat() / g.maxDur.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PixelItemIcon(g.itemId, Modifier.size(28.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = if (g.isWorn) "${g.name} (Worn)" else g.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrispIvory,
                                    fontWeight = FontWeight.Bold,
                                )
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp),
                                    color = VoidEmerald,
                                    trackColor = SteelSurface,
                                )
                                Text(
                                    text = "${g.currentDur}/${g.maxDur}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedMist,
                                )
                            }
                            Button(
                                onClick = { onChoose(SewingKitChoice.MEND_GARMENT, g.slotIndex) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidEmerald,
                                    contentColor = ObsidianSlateDeep,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_sewing_mend_${g.slotIndex}"),
                            ) {
                                Text(
                                    text = stringResource(R.string.sewing_picker_mend_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SteelSurface,
                    contentColor = CrispIvory,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_sewing_picker_close"),
            ) {
                Text(stringResource(R.string.picker_dialog_close), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SewingRecipeRow(
    itemId: Int,
    title: String,
    detail: String,
    enabled: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = if (enabled) VoidEmerald.copy(alpha = 0.65f) else SteelBorder,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PixelItemIcon(itemId, Modifier.size(30.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) CrispIvory else MutedMist,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        }
        Button(
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = VoidEmerald,
                contentColor = ObsidianSlateDeep,
                disabledContainerColor = SteelSurface,
                disabledContentColor = MutedMist,
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(tag),
        ) {
            Text(
                text = stringResource(R.string.sewing_picker_stitch_action),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
