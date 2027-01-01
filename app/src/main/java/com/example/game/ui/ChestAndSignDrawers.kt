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
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.FoodSpoilageEngine
import com.example.game.core.FreshnessTier
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.core.WorldMode
import com.example.game.sim.GrowthNode
import com.example.game.sim.RedstoneAndUtilitySystem
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

@Composable
internal fun ChestDrawerContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val isCdda = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
    val activeChest = hud.activeChest
    val isCoolStorage = isCdda && activeChest != null && GrowthNode.unpackY(activeChest.packedCoord) < 0
    val chestSlots = activeChest?.slots ?: List(18) { InventorySlot() }
    val chestRows = remember(chestSlots.size) { chestSlots.indices.chunked(6) }
    val chestTitle = activeChest?.title?.takeIf { it.isNotBlank() }
    var inspectedItem by remember { mutableStateOf<InventorySlot?>(null) }
    var swapMode by remember { mutableStateOf(false) }
    var selectedChestSlot by remember { mutableStateOf<Int?>(null) }
    var selectedPackSlot by remember { mutableStateOf<Int?>(null) }
    val swapAccent = Color(0xFF38BDF8)

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left: Dynamic-capacity Chest / Crate / Locker Storage + bulk & swap transfer buttons
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = when {
                        swapMode && selectedChestSlot != null -> "SWAP: tap an inventory slot to switch"
                        swapMode && selectedPackSlot != null -> "SWAP: tap a container slot to switch"
                        swapMode -> "SWAP MODE: pick a slot on either side"
                        chestTitle != null -> stringResource(R.string.chest_named_storage_hint, chestTitle.uppercase())
                        else -> stringResource(R.string.chest_storage_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (swapMode) swapAccent else SolarGold,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isCoolStorage) {
                    Text(
                        text = stringResource(R.string.chest_cool_storage_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .background(swapAccent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("chest_cool_storage_badge"),
                    )
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(
                        1.dp,
                        if (isCoolStorage || swapMode) swapAccent.copy(alpha = 0.7f) else SolarGold.copy(alpha = 0.5f),
                        RoundedCornerShape(8.dp),
                    )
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
                                accent = if (isCoolStorage) swapAccent else SolarGold,
                                isCdda = isCdda,
                                selected = swapMode && selectedChestSlot == idx,
                                onClick = {
                                    slot?.takeIf { !it.isEmpty }?.let { inspectedItem = it }
                                    if (swapMode) {
                                        val packIdx = selectedPackSlot
                                        if (packIdx != null) {
                                            onCommand(GameCommand.ChestSwapSlots(chestSlotIndex = idx, packSlotIndex = packIdx))
                                            selectedChestSlot = null
                                            selectedPackSlot = null
                                        } else {
                                            selectedChestSlot = if (selectedChestSlot == idx) null else idx
                                        }
                                    } else {
                                        onCommand(GameCommand.ChestTransferSlot(fromChest = true, slotIndex = idx))
                                    }
                                },
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        swapMode = !swapMode
                        selectedChestSlot = null
                        selectedPackSlot = null
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_chest_swap_mode"),
                ) {
                    Text(
                        text = if (swapMode) "SWAP ✓" else "SWAP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (swapMode) swapAccent else CrispIvory,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ChestDepositMatching) },
                    modifier = Modifier.weight(1f).height(48.dp).testTag("btn_chest_deposit"),
                ) {
                    Text(
                        stringResource(R.string.chest_action_deposit_matching),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        maxLines = 1,
                    )
                }
                Button(
                    onClick = { onCommand(GameCommand.ChestTakeAll) },
                    colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("btn_chest_take_all"),
                ) {
                    Text(
                        stringResource(R.string.chest_action_take_all),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            ItemInspectorBar(
                slot = inspectedItem,
                emptyHint = stringResource(R.string.inspector_empty_chest),
                cardTag = "chest_item_inspector",
                nameTag = "chest_item_inspector_name",
                isCdda = isCdda,
            )
        }

        // Right: Player Backpack & Hotbar (tap to deposit or swap with container)
        Column(
            modifier = Modifier.weight(1.05f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (swapMode) "INVENTORY · tap slot to switch" else stringResource(R.string.chest_pack_hint),
                style = MaterialTheme.typography.labelSmall,
                color = if (swapMode) swapAccent else VoidEmerald,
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
                                    isCdda = isCdda,
                                    selected = swapMode && selectedPackSlot == idx,
                                    onClick = {
                                        slot?.takeIf { !it.isEmpty }?.let { inspectedItem = it }
                                        if (swapMode) {
                                            val chestIdx = selectedChestSlot
                                            if (chestIdx != null) {
                                                onCommand(GameCommand.ChestSwapSlots(chestSlotIndex = chestIdx, packSlotIndex = idx))
                                                selectedChestSlot = null
                                                selectedPackSlot = null
                                            } else {
                                                selectedPackSlot = if (selectedPackSlot == idx) null else idx
                                            }
                                        } else {
                                            onCommand(GameCommand.ChestTransferSlot(fromChest = false, slotIndex = idx))
                                        }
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
    isCdda: Boolean = false,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val slotDesc = if (slot != null && !slot.isEmpty) {
        stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(slot.itemId), slot.count)
    } else {
        stringResource(R.string.craft_slot_empty)
    }
    val perishable = isCdda && slot != null && !slot.isEmpty && FoodSpoilageEngine.isPerishable(slot.itemId)
    val isFilthy = slot != null && !slot.isEmpty && CddaClothingAndArmor.isFilthy(slot)
    val freshnessTier = if (perishable) FoodSpoilageEngine.tierFor(slot) else FreshnessTier.STABLE
    val borderCol = when {
        selected -> Color(0xFF38BDF8)
        freshnessTier == FreshnessTier.ROTTEN -> Color(0xFFEF4444)
        isFilthy -> FilthyBrown
        slot != null && !slot.isEmpty -> accent.copy(alpha = 0.7f)
        else -> SteelBorder
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Color(0xFF0C4A6E) else ObsidianSlateDeep)
            .border(if (selected) 2.dp else 1.dp, borderCol, RoundedCornerShape(6.dp))
            .semantics { contentDescription = slotDesc }
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        if (slot != null && !slot.isEmpty) {
            PixelItemIcon(slot.itemId, Modifier.size(30.dp).align(Alignment.Center))
            if (isFilthy) {
                Text(
                    text = stringResource(R.string.slot_filthy_tag),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 2.dp, top = 2.dp)
                        .background(FilthyBrown, RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.dp),
                )
            }
            if (perishable) {
                val frac = FoodSpoilageEngine.freshnessFraction(slot)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(SteelSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (freshnessTier == FreshnessTier.ROTTEN) 1f else frac.coerceIn(0.06f, 1f))
                            .background(Color(freshnessTier.accentHex)),
                    )
                }
                if (freshnessTier == FreshnessTier.ROTTEN) {
                    Text(
                        text = stringResource(R.string.slot_rotten_tag),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 2.dp, top = 3.dp)
                            .background(Color(0xFFDC2626), RoundedCornerShape(3.dp))
                            .padding(horizontal = 2.dp),
                    )
                }
            }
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
