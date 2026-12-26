package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.CddaCharacterSummary
import com.example.game.core.WorldMode
import com.example.game.core.WorldSlotSummary
import com.example.game.data.BackupSummary
import com.example.game.data.ExternalBackupUiState
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald

@Composable
internal fun WorldSlotsDialog(
    worldSlots: List<WorldSlotSummary>,
    externalBackup: ExternalBackupUiState,
    onSwitchSlot: (String, Boolean) -> Unit,
    onRenameSlot: (String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onRestoreExternalSlot: (BackupSummary) -> Unit,
    onCreateNewWorld: () -> Unit,
    onPreviewRandomName: () -> String,
    onDismiss: () -> Unit,
    cddaCharactersBySlot: Map<String, List<CddaCharacterSummary>> = emptyMap(),
    onSwitchCddaCharacter: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onCreateCharacterInWorld: (String, String, Int) -> Unit = { _, _, _ -> },
    onDeleteCddaCharacter: (String, String) -> Unit = { _, _ -> },
) {
    var renamingSlot by remember { mutableStateOf<WorldSlotSummary?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deletingSlot by remember { mutableStateOf<WorldSlotSummary?>(null) }
    var rosterSlotId by remember { mutableStateOf<String?>(null) }
    var deletingCharacter by remember { mutableStateOf<CddaCharacterSummary?>(null) }

    val externalOnlyBackups = remember(worldSlots, externalBackup.availableBackups) {
        val localIds = worldSlots.map { it.slotId }.toSet()
        externalBackup.availableBackups.filter { it.slotId !in localIds }
    }

    val handleBack = {
        when {
            deletingCharacter != null -> deletingCharacter = null
            rosterSlotId != null -> rosterSlotId = null
            renamingSlot != null -> renamingSlot = null
            deletingSlot != null -> deletingSlot = null
            else -> onDismiss()
        }
    }
    BackHandler(onBack = handleBack)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlateDeep.copy(alpha = 0.74f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .background(ObsidianSlate, RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val activeRename = renamingSlot
            val activeDelete = deletingSlot
            val activeDeleteChar = deletingCharacter
            val activeRosterSlot = rosterSlotId?.let { id -> worldSlots.find { it.slotId == id } }

            Text(
                text = when {
                    activeDeleteChar != null -> stringResource(R.string.roster_delete_title)
                    activeRosterSlot != null -> stringResource(R.string.roster_dialog_title, activeRosterSlot.worldName)
                    activeRename != null -> stringResource(R.string.worlds_rename_title)
                    activeDelete != null -> stringResource(R.string.worlds_delete_title)
                    else -> stringResource(R.string.worlds_dialog_title)
                },
                color = if (activeDelete != null || activeDeleteChar != null) CrimsonHeart else CrispIvory,
                style = MaterialTheme.typography.titleLarge,
            )

            when {
                activeRename != null -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = renameDraft,
                            onValueChange = { if (it.length <= 28) renameDraft = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.worlds_name_label)) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = CrispIvory,
                                unfocusedTextColor = CrispIvory,
                                focusedBorderColor = VoidEmerald,
                                unfocusedBorderColor = SteelBorder,
                                focusedLabelColor = VoidEmerald,
                                unfocusedLabelColor = MutedMist,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_rename_world_name"),
                        )
                        IconButton(
                            onClick = { renameDraft = onPreviewRandomName() },
                            modifier = Modifier.testTag("btn_shuffle_rename_world"),
                        ) {
                            Icon(
                                Icons.Rounded.Casino,
                                contentDescription = stringResource(R.string.worlds_cd_shuffle_name),
                                tint = SolarGold,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { renamingSlot = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_cancel), color = MutedMist)
                        }
                        TextButton(
                            onClick = {
                                val cleaned = renameDraft.trim()
                                if (cleaned.isNotEmpty()) {
                                    onRenameSlot(activeRename.slotId, cleaned)
                                }
                                renamingSlot = null
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_rename_world"),
                        ) {
                            Text(stringResource(R.string.action_save), color = VoidEmerald)
                        }
                    }
                }
                activeDeleteChar != null -> {
                    Text(
                        stringResource(R.string.roster_delete_confirm, activeDeleteChar.characterName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispIvory,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { deletingCharacter = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_cancel), color = MutedMist)
                        }
                        TextButton(
                            onClick = {
                                onDeleteCddaCharacter(activeDeleteChar.slotId, activeDeleteChar.characterId)
                                deletingCharacter = null
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_delete_character"),
                        ) {
                            Text(stringResource(R.string.action_delete), color = CrimsonHeart)
                        }
                    }
                }
                activeRosterSlot != null -> {
                    val rosterChars = cddaCharactersBySlot[activeRosterSlot.slotId].orEmpty()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.roster_shared_world_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8),
                        )
                        if (rosterChars.isEmpty()) {
                            Text(
                                text = stringResource(R.string.roster_empty_state),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedMist,
                            )
                        }
                        rosterChars.forEach { ch ->
                            val statusColor = if (ch.isAlive) VoidEmerald else CrimsonHeart
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                    .border(
                                        width = 1.5.dp,
                                        color = if (ch.isActiveInWorld) Color(0xFF38BDF8) else SteelBorder,
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .padding(10.dp)
                                    .testTag("roster_char_card_${ch.characterId}"),
                                verticalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = ch.characterName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispIvory,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (ch.isActiveInWorld) {
                                            Text(
                                                text = stringResource(R.string.worlds_active_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianSlateDeep,
                                                modifier = Modifier
                                                    .background(Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        Text(
                                            text = if (ch.isAlive) stringResource(R.string.roster_alive_badge) else stringResource(R.string.roster_fallen_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = ObsidianSlateDeep,
                                            modifier = Modifier
                                                .background(statusColor, RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = "${ch.profession.label}  ·  STR ${ch.strength} DEX ${ch.dexterity} INT ${ch.intelligence} PER ${ch.perception}  ·  ${ch.traitCount} traits",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedMist,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onSwitchCddaCharacter(activeRosterSlot.slotId, ch.characterId, true)
                                        },
                                        enabled = ch.isAlive,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (ch.isActiveInWorld) VoidEmerald else Color(0xFF38BDF8),
                                            contentColor = ObsidianSlateDeep,
                                        ),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_roster_play_${ch.characterId}"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            text = if (!ch.isAlive) stringResource(R.string.roster_fallen_badge)
                                            else if (ch.isActiveInWorld) stringResource(R.string.worlds_play_slot)
                                            else stringResource(R.string.roster_switch_char),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingCharacter = ch },
                                        modifier = Modifier.testTag("btn_roster_delete_${ch.characterId}"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.roster_cd_delete_char),
                                            tint = CrimsonHeart,
                                        )
                                    }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val slotId = activeRosterSlot.slotId
                                val name = activeRosterSlot.worldName
                                onDismiss()
                                onCreateCharacterInWorld(slotId, name, 1)
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_roster_new_character"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.roster_new_char_in_world), color = CrispIvory)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { rosterSlotId = null },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("btn_roster_back"),
                        ) {
                            Text(stringResource(R.string.action_back), color = MutedMist)
                        }
                    }
                }
                activeDelete != null -> {
                    Text(
                        stringResource(R.string.worlds_delete_confirm, activeDelete.worldName),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CrispIvory,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = { deletingSlot = null },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text(stringResource(R.string.action_cancel), color = MutedMist)
                        }
                        TextButton(
                            onClick = {
                                onDeleteSlot(activeDelete.slotId)
                                deletingSlot = null
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_confirm_delete_world"),
                        ) {
                            Text(stringResource(R.string.action_delete), color = CrimsonHeart)
                        }
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (worldSlots.isEmpty() && externalOnlyBackups.isEmpty()) {
                            Text(
                                stringResource(R.string.worlds_empty_state),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedMist,
                            )
                        }

                        worldSlots.forEach { slot ->
                            val modeTag = stringResource(
                                when (slot.worldMode) {
                                    WorldMode.CLASSIC -> R.string.hud_mode_classic
                                    WorldMode.TRADITIONAL -> R.string.hud_mode_traditional
                                    WorldMode.TIME_FREEZE_DEBUG -> R.string.hud_mode_time_freeze
                                    WorldMode.FORGIVING -> R.string.hud_mode_forgiving
                                },
                            )
                            val isLegacy = slot.isLegacyIncompatible
                            val isCddaWorld = slot.worldMode == WorldMode.TIME_FREEZE_DEBUG
                            val slotChars = if (isCddaWorld) cddaCharactersBySlot[slot.slotId].orEmpty() else emptyList()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                    .border(
                                        width = 1.5.dp,
                                        color = when {
                                            isLegacy -> CrimsonHeart
                                            slot.isActive -> VoidEmerald
                                            else -> SteelBorder
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                    .padding(10.dp)
                                    .testTag("world_slot_card_${slot.slotId}"),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = slot.worldName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CrispIvory,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (isLegacy) {
                                            Text(
                                                text = stringResource(R.string.worlds_legacy_incompatible_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = CrispIvory,
                                                modifier = Modifier
                                                    .background(CrimsonHeart, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("legacy_badge_${slot.slotId}"),
                                            )
                                        }
                                        if (slot.isActive && !isLegacy) {
                                            Text(
                                                text = stringResource(R.string.worlds_active_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianSlateDeep,
                                                modifier = Modifier
                                                    .background(VoidEmerald, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (isCddaWorld && !isLegacy && slot.worldUnlockCount > 0) {
                                            val unlockLabel = if (slot.worldUnlockCount == 1) "1 UNLOCK" else "${slot.worldUnlockCount} UNLOCKS"
                                            Text(
                                                text = unlockLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianSlateDeep,
                                                modifier = Modifier
                                                    .background(Color(0xFF22D3EE), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                                    .testTag("unlocks_badge_${slot.slotId}"),
                                            )
                                        }
                                        if (slot.worldMode == WorldMode.TRADITIONAL && slot.worldSeed != 0L) {
                                            Text(
                                                text = stringResource(R.string.worlds_seed_badge, slot.worldSeed),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianSlateDeep,
                                                modifier = Modifier
                                                    .background(Color(0xFF2DD4BF), RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                        if (slot.hasExternalBackup) {
                                            Text(
                                                text = stringResource(R.string.worlds_backed_up_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = ObsidianSlateDeep,
                                                modifier = Modifier
                                                    .background(SolarGold, RoundedCornerShape(4.dp))
                                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = stringResource(
                                        R.string.worlds_slot_stats,
                                        modeTag,
                                        slot.phaseIndex + 1,
                                        slot.phaseName,
                                        slot.blocksMined,
                                        slot.discoveredBiomeCount,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MutedMist,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Button(
                                        onClick = {
                                            onDismiss()
                                            onSwitchSlot(slot.slotId, true)
                                        },
                                        enabled = !isLegacy,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (slot.isActive) VoidEmerald else ArcaneAmethyst,
                                            contentColor = ObsidianSlateDeep,
                                        ),
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_slot_play_${slot.slotId}"),
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            stringResource(
                                                when {
                                                    isLegacy -> R.string.worlds_legacy_blocked_btn
                                                    slot.isActive -> R.string.worlds_play_slot
                                                    else -> R.string.worlds_load_slot
                                                },
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                        )
                                    }
                                    if (isCddaWorld && !isLegacy) {
                                        OutlinedButton(
                                            onClick = { rosterSlotId = slot.slotId },
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_slot_characters_${slot.slotId}"),
                                        ) {
                                            Icon(Icons.Rounded.Group, contentDescription = stringResource(R.string.roster_cd_open_roster), tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                text = "${slotChars.size}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color(0xFF38BDF8),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            renameDraft = slot.worldName
                                            renamingSlot = slot
                                        },
                                        modifier = Modifier.testTag("btn_slot_rename_${slot.slotId}"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.worlds_cd_rename),
                                            tint = SolarGold,
                                        )
                                    }
                                    IconButton(
                                        onClick = { deletingSlot = slot },
                                        modifier = Modifier.testTag("btn_slot_delete_${slot.slotId}"),
                                    ) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.worlds_cd_delete),
                                            tint = CrimsonHeart,
                                        )
                                    }
                                }
                            }
                        }

                        if (externalOnlyBackups.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.worlds_external_only_header),
                                style = MaterialTheme.typography.labelLarge,
                                color = SolarGold,
                            )
                            externalOnlyBackups.forEach { backup ->
                                val modeTag = stringResource(
                                    when (backup.worldMode) {
                                        WorldMode.CLASSIC -> R.string.hud_mode_classic
                                        WorldMode.TRADITIONAL -> R.string.hud_mode_traditional
                                        WorldMode.TIME_FREEZE_DEBUG -> R.string.hud_mode_time_freeze
                                        WorldMode.FORGIVING -> R.string.hud_mode_forgiving
                                    },
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                        .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(backup.worldName, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                                        Text(
                                            stringResource(
                                                R.string.worlds_slot_stats,
                                                modeTag,
                                                backup.phaseIndex + 1,
                                                backup.phaseName,
                                                backup.blocksMined,
                                                backup.discoveredBiomeCount,
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MutedMist,
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onRestoreExternalSlot(backup) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_restore_ext_slot_${backup.slotId}"),
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(stringResource(R.string.worlds_restore_external), color = CrispIvory)
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onCreateNewWorld()
                            },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_worlds_new_world"),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.worlds_new_slot), color = CrispIvory)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_close_worlds_dialog"),
                        ) {
                            Text(stringResource(R.string.action_close), color = MutedMist)
                        }
                    }
                }
            }
        }
    }
}
