package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.sim.RedstoneAndUtilitySystem
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald

@Composable
internal fun ChestDrawerContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val chestSlots = hud.activeChest?.slots ?: List(18) { InventorySlot() }
    val chestRows = remember(chestSlots.size) { chestSlots.indices.chunked(6) }
    val chestTitle = hud.activeChest?.title?.takeIf { it.isNotBlank() }
    var inspectedItem by remember { mutableStateOf<InventorySlot?>(null) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left: Dynamic-capacity Chest / Crate / Locker Storage + bulk transfer buttons
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (chestTitle != null) {
                    stringResource(R.string.chest_named_storage_hint, chestTitle.uppercase())
                } else {
                    stringResource(R.string.chest_storage_hint)
                },
                style = MaterialTheme.typography.labelSmall,
                color = SolarGold,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SolarGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (rowIndices in chestRows) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        for (idx in rowIndices) {
                            val slot = chestSlots.getOrNull(idx)
                            ChestSlotTile(
                                slot = slot,
                                tag = "chest_slot_$idx",
                                accent = SolarGold,
                                onClick = {
                                    slot?.takeIf { !it.isEmpty }?.let { inspectedItem = it }
                                    onCommand(GameCommand.ChestTransferSlot(fromChest = true, slotIndex = idx))
                                },
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ChestDepositMatching) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("btn_chest_deposit"),
                ) {
                    Text(
                        stringResource(R.string.chest_action_deposit_matching),
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispIvory,
                    )
                }
                Button(
                    onClick = { onCommand(GameCommand.ChestTakeAll) },
                    colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("btn_chest_take_all"),
                ) {
                    Text(
                        stringResource(R.string.chest_action_take_all),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            ItemInspectorBar(
                slot = inspectedItem,
                emptyHint = stringResource(R.string.inspector_empty_chest),
                cardTag = "chest_item_inspector",
                nameTag = "chest_item_inspector_name",
            )
        }

        // Right: Player Backpack & Hotbar (tap to deposit into Chest)
        Column(
            modifier = Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.chest_pack_hint),
                style = MaterialTheme.typography.labelSmall,
                color = VoidEmerald,
            )
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val slotSize = 48.dp
                val slotGap = 6.dp
                val cols = ((maxWidth + slotGap) / (slotSize + slotGap)).toInt().coerceIn(4, 9)
                val rows = remember(cols) { (0 until 36).chunked(cols) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("chest_pack_list"),
                    verticalArrangement = Arrangement.spacedBy(slotGap),
                ) {
                    items(rows, key = { it.first() }) { rowIndices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(slotGap)) {
                            for (idx in rowIndices) {
                                val slot = hud.slots.getOrNull(idx)
                                ChestSlotTile(
                                    slot = slot,
                                    tag = "chest_pack_slot_$idx",
                                    accent = VoidEmerald,
                                    onClick = {
                                        slot?.takeIf { !it.isEmpty }?.let { inspectedItem = it }
                                        onCommand(GameCommand.ChestTransferSlot(fromChest = false, slotIndex = idx))
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChestSlotTile(
    slot: InventorySlot?,
    tag: String,
    accent: Color,
    onClick: () -> Unit,
) {
    val slotDesc = if (slot != null && !slot.isEmpty) {
        stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(slot.itemId), slot.count)
    } else {
        stringResource(R.string.craft_slot_empty)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianSlateDeep)
            .border(1.dp, if (slot != null && !slot.isEmpty) accent.copy(alpha = 0.7f) else SteelBorder, RoundedCornerShape(6.dp))
            .semantics { contentDescription = slotDesc }
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        if (slot != null && !slot.isEmpty) {
            PixelItemIcon(slot.itemId, Modifier.size(30.dp).align(Alignment.Center))
            if (slot.count > 1) {
                Text(
                    text = "${slot.count}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                )
            }
        }
    }
}

@Composable
internal fun SignEditorContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
    onClose: () -> Unit,
) {
    val signSession = hud.activeSign
    var draft by remember(signSession?.packedCoord) {
        mutableStateOf(signSession?.text.orEmpty())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Engraved Oak Sign Board Live Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .background(Color(0xFFA87B46), RoundedCornerShape(8.dp))
                .border(2.dp, Color(0xFF5C3E22), RoundedCornerShape(8.dp))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = draft.ifBlank { stringResource(R.string.sign_placeholder) },
                style = MaterialTheme.typography.titleMedium,
                color = if (draft.isBlank()) Color(0xFF5C3E22) else Color(0xFF2B1708),
                textAlign = TextAlign.Center,
            )
        }

        OutlinedTextField(
            value = draft,
            onValueChange = { incoming ->
                draft = RedstoneAndUtilitySystem.normalizeSignText(incoming)
            },
            label = { Text(stringResource(R.string.sign_field_label)) },
            maxLines = 3,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = CrispIvory,
                unfocusedTextColor = CrispIvory,
                focusedBorderColor = VoidEmerald,
                unfocusedBorderColor = SteelBorder,
                focusedLabelColor = VoidEmerald,
                unfocusedLabelColor = MutedMist,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("input_sign_text"),
        )

        Text(
            text = stringResource(R.string.sign_char_count, draft.length),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_cancel_sign"),
            ) {
                Text(stringResource(R.string.action_cancel), color = MutedMist)
            }
            Button(
                onClick = {
                    val coord = signSession?.packedCoord
                    if (coord != null) {
                        onCommand(GameCommand.UpdateSignText(coord, draft))
                    }
                    onClose()
                },
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_save_sign"),
            ) {
                Text(stringResource(R.string.sign_action_save), fontWeight = FontWeight.Bold)
            }
        }
    }
}
