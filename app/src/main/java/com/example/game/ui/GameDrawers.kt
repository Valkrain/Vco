package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.game.core.WorldNameGenerator
import com.example.game.core.WorldSeedCodec
import com.example.game.core.WorldSlotSummary
import com.example.game.data.BackupSummary
import com.example.game.data.ExternalBackupUiState
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.game.HudDrawer
import com.example.game.core.CraftStation
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald

@Composable
fun TitleOverlay(
    hud: HudSnapshot,
    onPlay: () -> Unit,
    onNewWorld: (WorldMode) -> Unit,
    onOpenSettings: () -> Unit,
    externalBackup: ExternalBackupUiState = ExternalBackupUiState(),
    onPickBackupFolder: () -> Unit = {},
    onBackupNow: () -> Unit = {},
    onRestoreFromBackup: () -> Unit = {},
    onToggleBackupAutoSync: (Boolean) -> Unit = {},
    onUnlinkBackupFolder: () -> Unit = {},
    onNewWorldNamed: ((WorldMode, String?) -> Unit)? = null,
    onNewWorldWithSeed: ((WorldMode, String?, String?) -> Unit)? = null,
    worldSlots: List<WorldSlotSummary> = emptyList(),
    onSwitchSlot: (String, Boolean) -> Unit = { _, _ -> },
    onRenameSlot: (String, String) -> Unit = { _, _ -> },
    onDeleteSlot: (String) -> Unit = {},
    onRestoreExternalSlot: (BackupSummary) -> Unit = {},
    onPreviewRandomName: () -> String = { WorldNameGenerator.generateUnique() },
    onPreviewRandomSeed: () -> String = { WorldSeedCodec.randomSeed().toString() },
    legacySaveNotice: String? = null,
    onDismissLegacyNotice: () -> Unit = {},
    cddaCharactersBySlot: Map<String, List<com.example.game.core.CddaCharacterSummary>> = emptyMap(),
    onOpenCddaCreatorForNewWorld: ((String?, String?) -> Unit)? = null,
    onOpenCddaCreatorForExistingWorld: (String, String, Int) -> Unit = { _, _, _ -> },
    onSwitchCddaCharacter: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onDeleteCddaCharacter: (String, String) -> Unit = { _, _ -> },
) {
    var showModePicker by remember { mutableStateOf(false) }
    var newWorldNameDraft by remember { mutableStateOf("") }
    var newWorldSeedDraft by remember { mutableStateOf("") }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showWorldsDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ObsidianSlateDeep.copy(alpha = 0.35f),
                            Color.Transparent,
                            ObsidianSlateDeep.copy(alpha = 0.72f),
                        ),
                    ),
                )
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 460.dp)
                .verticalScroll(rememberScrollState())
                .background(ObsidianSlatePanel.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.title_brand),
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 34.sp),
                color = CrispIvory,
            )
            if (!legacySaveNotice.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF7F1D1D).copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                        .border(1.dp, Color(0xFFEF4444), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("legacy_save_notice_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = legacySaveNotice,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = onDismissLegacyNotice,
                        modifier = Modifier.testTag("btn_dismiss_legacy_notice"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_close), tint = CrispIvory, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (hud.hasExistingSave) {
                Text(
                    text = hud.worldName,
                    style = MaterialTheme.typography.titleMedium,
                    color = SolarGold,
                    modifier = Modifier.testTag("title_active_world_name"),
                )
            }
            Text(
                text = if (hud.hasExistingSave) {
                    val modeTag = stringResource(
                        when (hud.worldMode) {
                            WorldMode.CLASSIC -> R.string.hud_mode_classic
                            WorldMode.TRADITIONAL -> R.string.hud_mode_traditional
                            WorldMode.TIME_FREEZE_DEBUG -> R.string.hud_mode_time_freeze
                            WorldMode.FORGIVING -> R.string.hud_mode_forgiving
                        },
                    )
                    stringResource(
                        R.string.title_save_summary,
                        modeTag,
                        hud.phaseIndex + 1,
                        hud.phaseName,
                        hud.blocksMined,
                        hud.discoveredBiomeCount,
                    )
                } else {
                    stringResource(R.string.title_subtitle_fresh)
                },
                style = MaterialTheme.typography.labelMedium,
                color = VoidEmerald,
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_play"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(if (hud.hasExistingSave) R.string.title_continue_world else R.string.title_play),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        newWorldNameDraft = ""
                        newWorldSeedDraft = ""
                        showModePicker = true
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_new_world"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.title_new_world), style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                }
                OutlinedButton(
                    onClick = { showWorldsDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_title_worlds"),
                ) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (worldSlots.isNotEmpty()) {
                            stringResource(R.string.title_worlds, worldSlots.size)
                        } else {
                            stringResource(R.string.title_worlds_empty)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_title_settings"),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = ArcaneAmethyst, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.title_settings), style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                }
                OutlinedButton(
                    onClick = { showBackupDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_title_external_backup"),
                ) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (externalBackup.isLinked) {
                            stringResource(R.string.backup_title_button_linked, externalBackup.folderLabel)
                        } else {
                            stringResource(R.string.backup_title_button)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = stringResource(
                    R.string.title_version_badge,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.VERSION_CODE,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
                modifier = Modifier.testTag("title_version_badge"),
            )
        }
    }

    if (showBackupDialog) {
        AlertDialog(
            onDismissRequest = { showBackupDialog = false },
            containerColor = ObsidianSlate,
            title = {
                Text(
                    stringResource(R.string.backup_dialog_title),
                    color = CrispIvory,
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ExternalBackupSectionCard(
                        externalBackup = externalBackup,
                        hasExistingSave = hud.hasExistingSave,
                        onPickBackupFolder = onPickBackupFolder,
                        onBackupNow = onBackupNow,
                        onRestoreFromBackup = onRestoreFromBackup,
                        onToggleBackupAutoSync = onToggleBackupAutoSync,
                        onUnlinkBackupFolder = onUnlinkBackupFolder,
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showBackupDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_close_backup_dialog"),
                ) {
                    Text(stringResource(R.string.action_close), color = MutedMist)
                }
            },
        )
    }

    if (showWorldsDialog) {
        WorldSlotsDialog(
            worldSlots = worldSlots,
            externalBackup = externalBackup,
            onSwitchSlot = onSwitchSlot,
            onRenameSlot = onRenameSlot,
            onDeleteSlot = onDeleteSlot,
            onRestoreExternalSlot = onRestoreExternalSlot,
            onCreateNewWorld = {
                newWorldNameDraft = ""
                newWorldSeedDraft = ""
                showModePicker = true
            },
            onPreviewRandomName = onPreviewRandomName,
            onDismiss = { showWorldsDialog = false },
            cddaCharactersBySlot = cddaCharactersBySlot,
            onSwitchCddaCharacter = onSwitchCddaCharacter,
            onCreateCharacterInWorld = onOpenCddaCreatorForExistingWorld,
            onDeleteCddaCharacter = onDeleteCddaCharacter,
        )
    }

    if (showModePicker) {
        BackHandler { showModePicker = false }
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    stringResource(R.string.title_mode_dialog_title),
                    color = CrispIvory,
                    style = MaterialTheme.typography.titleLarge,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = newWorldNameDraft,
                            onValueChange = { if (it.length <= 28) newWorldNameDraft = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.worlds_name_label)) },
                            placeholder = { Text(stringResource(R.string.worlds_name_hint), color = MutedMist) },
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
                                .testTag("input_new_world_name"),
                        )
                        IconButton(
                            onClick = { newWorldNameDraft = onPreviewRandomName() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_shuffle_world_name"),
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        OutlinedTextField(
                            value = newWorldSeedDraft,
                            onValueChange = { if (it.length <= 32) newWorldSeedDraft = it },
                            singleLine = true,
                            label = { Text(stringResource(R.string.worlds_seed_label)) },
                            placeholder = { Text(stringResource(R.string.worlds_seed_hint), color = MutedMist) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = CrispIvory,
                                unfocusedTextColor = CrispIvory,
                                focusedBorderColor = Color(0xFF2DD4BF),
                                unfocusedBorderColor = SteelBorder,
                                focusedLabelColor = Color(0xFF2DD4BF),
                                unfocusedLabelColor = MutedMist,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("input_new_world_seed"),
                        )
                        IconButton(
                            onClick = { newWorldSeedDraft = onPreviewRandomSeed() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_shuffle_world_seed"),
                        ) {
                            Icon(
                                Icons.Rounded.Casino,
                                contentDescription = stringResource(R.string.worlds_cd_shuffle_seed),
                                tint = Color(0xFF2DD4BF),
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.worlds_seed_helper),
                        color = MutedMist,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    Text(
                        text = stringResource(R.string.worlds_non_destructive_note),
                        color = VoidEmerald,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    ModeOptionCard(
                        title = stringResource(R.string.title_mode_traditional_name),
                        badge = stringResource(R.string.title_mode_traditional_badge),
                        accent = Color(0xFF2DD4BF),
                        description = stringResource(R.string.title_mode_traditional_desc),
                        tag = "btn_mode_traditional",
                        onClick = {
                            showModePicker = false
                            val optionalName = newWorldNameDraft.trim().ifEmpty { null }
                            val optionalSeed = newWorldSeedDraft.trim().ifEmpty { null }
                            when {
                                onNewWorldWithSeed != null -> onNewWorldWithSeed(WorldMode.TRADITIONAL, optionalName, optionalSeed)
                                onNewWorldNamed != null -> onNewWorldNamed(WorldMode.TRADITIONAL, optionalName)
                                else -> onNewWorld(WorldMode.TRADITIONAL)
                            }
                        },
                    )
                    ModeOptionCard(
                        title = stringResource(R.string.title_mode_time_freeze_name),
                        badge = stringResource(R.string.title_mode_time_freeze_badge),
                        accent = Color(0xFF38BDF8),
                        description = stringResource(R.string.title_mode_time_freeze_desc),
                        tag = "btn_mode_time_freeze",
                        onClick = {
                            showModePicker = false
                            val optionalName = newWorldNameDraft.trim().ifEmpty { null }
                            val optionalSeed = newWorldSeedDraft.trim().ifEmpty { null }
                            when {
                                onOpenCddaCreatorForNewWorld != null -> onOpenCddaCreatorForNewWorld(optionalName, optionalSeed)
                                onNewWorldWithSeed != null -> onNewWorldWithSeed(WorldMode.TIME_FREEZE_DEBUG, optionalName, optionalSeed)
                                onNewWorldNamed != null -> onNewWorldNamed(WorldMode.TIME_FREEZE_DEBUG, optionalName)
                                else -> onNewWorld(WorldMode.TIME_FREEZE_DEBUG)
                            }
                        },
                    )
                    ModeOptionCard(
                        title = stringResource(R.string.title_mode_classic_name),
                        badge = stringResource(R.string.title_mode_classic_badge),
                        accent = SolarGold,
                        description = stringResource(R.string.title_mode_classic_desc),
                        tag = "btn_mode_classic",
                        onClick = {
                            showModePicker = false
                            val optionalName = newWorldNameDraft.trim().ifEmpty { null }
                            when {
                                onNewWorldWithSeed != null -> onNewWorldWithSeed(WorldMode.CLASSIC, optionalName, null)
                                onNewWorldNamed != null -> onNewWorldNamed(WorldMode.CLASSIC, optionalName)
                                else -> onNewWorld(WorldMode.CLASSIC)
                            }
                        },
                    )
                    ModeOptionCard(
                        title = stringResource(R.string.title_mode_forgiving_name),
                        badge = stringResource(R.string.title_mode_forgiving_badge),
                        accent = VoidEmerald,
                        description = stringResource(R.string.title_mode_forgiving_desc),
                        tag = "btn_mode_forgiving",
                        onClick = {
                            showModePicker = false
                            val optionalName = newWorldNameDraft.trim().ifEmpty { null }
                            when {
                                onNewWorldWithSeed != null -> onNewWorldWithSeed(WorldMode.FORGIVING, optionalName, null)
                                onNewWorldNamed != null -> onNewWorldNamed(WorldMode.FORGIVING, optionalName)
                                else -> onNewWorld(WorldMode.FORGIVING)
                            }
                        },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(
                        onClick = { showModePicker = false },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_cancel), color = MutedMist)
                    }
                }
            }
        }
    }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    badge: String,
    accent: Color,
    description: String,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSlateDeep)
            .border(1.5.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
            Text(
                badge,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                modifier = Modifier
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MutedMist)
    }
}

@Composable
fun DrawerHost(
    drawer: HudDrawer,
    hud: HudSnapshot,
    touchSettings: TouchSettings,
    onUpdateTouchSettings: (TouchSettings) -> Unit,
    onOpenCustomizeControls: () -> Unit,
    onCommand: (GameCommand) -> Unit,
    onClose: () -> Unit,
    externalBackup: ExternalBackupUiState = ExternalBackupUiState(),
    onPickBackupFolder: () -> Unit = {},
    onBackupNow: () -> Unit = {},
    onRestoreFromBackup: () -> Unit = {},
    onToggleBackupAutoSync: (Boolean) -> Unit = {},
    onUnlinkBackupFolder: () -> Unit = {},
) {
    BackHandler(onBack = onClose)
    val slotArray = remember(hud.slots) { hud.slots.toTypedArray() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlateDeep.copy(alpha = 0.65f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .background(ObsidianSlate, RoundedCornerShape(10.dp))
                .border(1.5.dp, SteelBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            // Drawer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (icon, titleRes, tint) = when (drawer) {
                        HudDrawer.CRAFT -> Triple(Icons.Rounded.Construction, R.string.drawer_title_craft, SolarGold)
                        HudDrawer.WORKBENCH -> Triple(Icons.Rounded.Handyman, R.string.drawer_title_workbench, VoidEmerald)
                        HudDrawer.FURNACE -> Triple(Icons.Rounded.LocalFireDepartment, R.string.drawer_title_furnace, SolarGold)
                        HudDrawer.BIOMES -> Triple(
                            Icons.Rounded.Public,
                            if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) R.string.drawer_title_tactical_overmap else R.string.drawer_title_biomes,
                            if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) Color(0xFF38BDF8) else VoidEmerald,
                        )
                        HudDrawer.ALTAR -> Triple(Icons.Rounded.AutoAwesome, R.string.drawer_title_altar, ArcaneAmethyst)
                        HudDrawer.SETTINGS -> Triple(Icons.Rounded.Settings, R.string.drawer_title_settings, CrispIvory)
                        HudDrawer.CHEST -> Triple(Icons.Rounded.Inventory2, R.string.drawer_title_chest, SolarGold)
                        HudDrawer.SIGN -> Triple(Icons.Rounded.EditNote, R.string.drawer_title_sign, VoidEmerald)
                        HudDrawer.SKILLS -> Triple(Icons.Rounded.MilitaryTech, R.string.drawer_title_skills, SolarGold)
                        HudDrawer.MEDICAL -> Triple(
                            Icons.Rounded.MedicalServices,
                            R.string.drawer_title_medical,
                            if (hud.bodyMedical.urgentAlertCount > 0) Color(0xFFFB7185) else VoidEmerald,
                        )
                        HudDrawer.LOG_VICINITY -> Triple(
                            Icons.AutoMirrored.Rounded.ListAlt,
                            R.string.drawer_title_log_vicinity,
                            Color(0xFF38BDF8),
                        )
                    }
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    val activeChestTitle = hud.activeChest?.title
                    val headerText = if (drawer == HudDrawer.CHEST && !activeChestTitle.isNullOrBlank()) {
                        activeChestTitle.uppercase()
                    } else {
                        stringResource(titleRes)
                    }
                    Text(headerText, style = MaterialTheme.typography.titleLarge, color = CrispIvory)
                    if (drawer == HudDrawer.CRAFT || drawer == HudDrawer.WORKBENCH) {
                        val badgeRes = if (drawer == HudDrawer.WORKBENCH) {
                            R.string.drawer_badge_workbench
                        } else {
                            R.string.drawer_badge_inventory
                        }
                        Text(
                            text = stringResource(badgeRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(tint, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("craft_station_badge"),
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("btn_close_drawer"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.drawer_cd_close), tint = CrispIvory)
                }
            }
            Spacer(Modifier.height(8.dp))

            when (drawer) {
                HudDrawer.CRAFT -> CraftAndPackContent(hud, slotArray, CraftStation.INVENTORY, onCommand, onCloseDrawer = onClose)
                HudDrawer.WORKBENCH -> CraftAndPackContent(hud, slotArray, CraftStation.WORKBENCH, onCommand, onCloseDrawer = onClose)
                HudDrawer.FURNACE -> FurnaceContent(hud, slotArray, onCommand)
                HudDrawer.BIOMES -> if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    TacticalOvermapDrawer(hud = hud, onCommand = onCommand)
                } else {
                    BiomeAtlasContent(hud)
                }
                HudDrawer.ALTAR -> if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    androidx.compose.runtime.LaunchedEffect(Unit) { onClose() }
                } else {
                    BossAltarContent(hud, slotArray, onCommand)
                }
                HudDrawer.SETTINGS -> SettingsContent(
                    hud = hud,
                    touchSettings = touchSettings,
                    onUpdateTouchSettings = onUpdateTouchSettings,
                    onOpenCustomizeControls = onOpenCustomizeControls,
                    onCommand = onCommand,
                    externalBackup = externalBackup,
                    onPickBackupFolder = onPickBackupFolder,
                    onBackupNow = onBackupNow,
                    onRestoreFromBackup = onRestoreFromBackup,
                    onToggleBackupAutoSync = onToggleBackupAutoSync,
                    onUnlinkBackupFolder = onUnlinkBackupFolder,
                )
                HudDrawer.CHEST -> ChestDrawerContent(hud, onCommand)
                HudDrawer.SIGN -> SignEditorContent(hud, onCommand, onClose)
                HudDrawer.SKILLS -> SkillsOverlayContent(hud, onCommand)
                HudDrawer.MEDICAL -> BodyMedicalDrawerContent(hud, onCommand)
                HudDrawer.LOG_VICINITY -> CddaLogAndVicinityDrawer(hud, onCommand)
            }
        }
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onOpenSettings: () -> Unit,
    onSave: () -> Unit,
    onTitle: () -> Unit,
) {
    BackHandler(onBack = onResume)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlateDeep.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(ObsidianSlate, RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald, RoundedCornerShape(10.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.pause_title), style = MaterialTheme.typography.headlineMedium, color = CrispIvory)
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_resume"),
            ) { Text(stringResource(R.string.pause_resume), style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.pause_save_now), color = CrispIvory)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = ArcaneAmethyst, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.pause_settings), color = CrispIvory)
            }
            TextButton(onClick = onTitle) { Text(stringResource(R.string.pause_save_and_title), color = MutedMist) }
        }
    }
}
