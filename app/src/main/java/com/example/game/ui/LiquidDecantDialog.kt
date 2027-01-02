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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

private data class DecantTargetOption(
    val slotIndex: Int,
    val slot: InventorySlot,
    val statusLine: String,
    val blockReason: String?,
)

/** Container-to-container fluid transfer dialog enforcing potable/fuel domain separation. */
@Composable
internal fun LiquidDecantDialog(
    fromSlotIndex: Int,
    slots: List<InventorySlot>,
    onPourInto: (Int) -> Unit,
    onPourToFloor: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val fromSlot = slots.getOrNull(fromSlotIndex)
    val fromStatus = fromSlot?.let { CddaLiquidSystem.inspectorStatusLine(it) } ?: ""
    val fromName = fromSlot?.let { ItemRegistry.nameOf(it.itemId) } ?: ""

    val targets = (0 until 36).mapNotNull { idx ->
        if (idx == fromSlotIndex) return@mapNotNull null
        val s = slots.getOrNull(idx) ?: return@mapNotNull null
        if (s.isEmpty) return@mapNotNull null
        val line = CddaLiquidSystem.inspectorStatusLine(s) ?: return@mapNotNull null
        val reason = if (fromSlot != null) CddaLiquidSystem.decantBlockReason(fromSlot, s) else "Unavailable"
        DecantTargetOption(idx, s, line, reason)
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(10.dp))
                .border(1.5.dp, Color(0xFF38BDF8), RoundedCornerShape(10.dp))
                .padding(14.dp)
                .testTag("liquid_decant_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.decant_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.decant_dialog_from, fromName, fromStatus),
                style = MaterialTheme.typography.labelLarge,
                color = CrispIvory,
            )
            if (targets.isEmpty()) {
                Text(
                    text = stringResource(R.string.decant_dialog_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedMist,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(targets, key = { it.slotIndex }) { opt ->
                        val allowed = opt.blockReason == null
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                .border(
                                    width = 1.dp,
                                    color = if (allowed) VoidEmerald.copy(alpha = 0.7f) else SteelBorder,
                                    shape = RoundedCornerShape(8.dp),
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PixelItemIcon(opt.slot.itemId, Modifier.size(30.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ItemRegistry.nameOf(opt.slot.itemId),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (allowed) CrispIvory else MutedMist,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = opt.statusLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF38BDF8),
                                )
                                if (opt.blockReason != null) {
                                    Text(
                                        text = opt.blockReason,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFEF4444),
                                    )
                                }
                            }
                            Button(
                                onClick = { onPourInto(opt.slotIndex) },
                                enabled = allowed,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidEmerald,
                                    contentColor = ObsidianSlateDeep,
                                    disabledContainerColor = SteelSurface,
                                    disabledContentColor = MutedMist,
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_decant_target_${opt.slotIndex}"),
                            ) {
                                Text(
                                    text = stringResource(R.string.decant_dialog_transfer),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
            if (onPourToFloor != null) {
                Button(
                    onClick = onPourToFloor,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0E7490),
                        contentColor = CrispIvory,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_decant_pour_floor"),
                ) {
                    Text("Pour On Floor", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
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
                    .testTag("btn_decant_close"),
            ) {
                Text(stringResource(R.string.decant_dialog_close), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
