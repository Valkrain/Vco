package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.ControlMode
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.TouchSettings
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.OutlinedButton
import com.example.game.core.WorldMode
import com.example.game.data.ExternalBackupUiState
import com.example.game.data.WorldBackupCodec

@Composable
internal fun SettingsContent(
    hud: HudSnapshot,
    touchSettings: TouchSettings,
    onUpdateTouchSettings: (TouchSettings) -> Unit,
    onOpenCustomizeControls: () -> Unit,
    onCommand: (GameCommand) -> Unit,
    externalBackup: ExternalBackupUiState = ExternalBackupUiState(),
    onPickBackupFolder: () -> Unit = {},
    onBackupNow: () -> Unit = {},
    onRestoreFromBackup: () -> Unit = {},
    onToggleBackupAutoSync: (Boolean) -> Unit = {},
    onUnlinkBackupFolder: () -> Unit = {},
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Touch, 1 = Video & Audio

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tabLabels = listOf(
                stringResource(R.string.settings_tab_touch),
                stringResource(R.string.settings_tab_video),
            )
            tabLabels.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                val accent = if (idx == 0) VoidEmerald else SolarGold
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) accent.copy(alpha = 0.25f) else SteelSurface)
                        .border(1.5.dp, if (active) accent else SteelBorder, RoundedCornerShape(6.dp))
                        .testTag(if (idx == 0) "tab_settings_touch" else "tab_settings_video")
                        .clickable { selectedTab = idx },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) accent else CrispIvory)
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.weight(1f).testTag("settings_touch_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.settings_control_mode_header),
                        style = MaterialTheme.typography.labelLarge,
                        color = VoidEmerald,
                    )
                }
                items(ControlMode.entries) { mode ->
                    val active = touchSettings.controlMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) VoidEmerald.copy(alpha = 0.14f) else ObsidianSlateDeep)
                            .border(1.5.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp))
                            .testTag("mode_${mode.name.lowercase()}")
                            .clickable { onUpdateTouchSettings(touchSettings.copy(controlMode = mode)) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.titleMedium, color = if (active) VoidEmerald else CrispIvory)
                            Text(mode.subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedMist)
                        }
                        if (active) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = stringResource(R.string.settings_cd_selected),
                                tint = VoidEmerald,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
                item {
                    Button(
                        onClick = onOpenCustomizeControls,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmethyst, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_customize_controls"),
                    ) {
                        Text(stringResource(R.string.settings_customize_controls), style = MaterialTheme.typography.labelLarge)
                    }
                }
                item {
                    Text(
                        stringResource(R.string.settings_sensitivity_label, touchSettings.sensitivity),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Slider(
                        value = touchSettings.sensitivity.toFloat(),
                        onValueChange = {
                            onUpdateTouchSettings(touchSettings.copy(sensitivity = it.toInt().coerceIn(0, 100)))
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(thumbColor = VoidEmerald, activeTrackColor = VoidEmerald),
                    )
                }
                item {
                    Text(
                        stringResource(R.string.settings_global_scale_label, (touchSettings.globalScale * 100).toInt()),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Slider(
                        value = touchSettings.globalScale,
                        onValueChange = { onUpdateTouchSettings(touchSettings.copy(globalScale = it)) },
                        valueRange = 0.70f..1.50f,
                        colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
                    )
                }
                item {
                    Text(
                        stringResource(R.string.settings_global_opacity_label, (touchSettings.globalOpacity * 100).toInt()),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Slider(
                        value = touchSettings.globalOpacity,
                        onValueChange = { onUpdateTouchSettings(touchSettings.copy(globalOpacity = it)) },
                        valueRange = 0.25f..1.00f,
                        colors = SliderDefaults.colors(thumbColor = ArcaneAmethyst, activeTrackColor = ArcaneAmethyst),
                    )
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_split), touchSettings.splitControls) {
                        onUpdateTouchSettings(touchSettings.copy(splitControls = it))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_auto_jump), touchSettings.autoJump) {
                        onUpdateTouchSettings(touchSettings.copy(autoJump = it))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_sprint_joystick), touchSettings.sprintUsingJoystick) {
                        onUpdateTouchSettings(touchSettings.copy(sprintUsingJoystick = it))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_static_joystick), touchSettings.staticJoystick) {
                        onUpdateTouchSettings(touchSettings.copy(staticJoystick = it))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_crouch), touchSettings.toggleCrouch) {
                        onUpdateTouchSettings(touchSettings.copy(toggleCrouch = it))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_invert_y), touchSettings.invertYAxis) {
                        onUpdateTouchSettings(touchSettings.copy(invertYAxis = it))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_lefty), touchSettings.leftyMode) {
                        onUpdateTouchSettings(touchSettings.copy(leftyMode = it))
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).testTag("settings_video_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text(
                        stringResource(R.string.settings_fov_label, hud.fov.toInt()),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Slider(
                        value = hud.fov,
                        onValueChange = {
                            onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), it, hud.soundEnabled, hud.showFps, touchSettings.autoJump, hud.viewDistanceChunks))
                        },
                        valueRange = 58f..92f,
                        colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
                    )
                }
                item {
                    val vd = hud.viewDistanceChunks.coerceIn(2, 10)
                    Text(
                        stringResource(R.string.settings_view_distance_label, vd, vd * 16),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Text(
                        stringResource(R.string.settings_view_distance_hint, hud.loadedChunkCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                    Slider(
                        value = vd.toFloat(),
                        onValueChange = {
                            val snapped = kotlin.math.round(it).toInt().coerceIn(2, 10)
                            if (snapped != hud.viewDistanceChunks) {
                                onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, hud.soundEnabled, hud.showFps, touchSettings.autoJump, snapped))
                            }
                        },
                        valueRange = 2f..10f,
                        steps = 7,
                        colors = SliderDefaults.colors(thumbColor = VoidEmerald, activeTrackColor = VoidEmerald),
                        modifier = Modifier.testTag("slider_view_distance"),
                    )
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_sound), hud.soundEnabled) {
                        onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, it, hud.showFps, touchSettings.autoJump, hud.viewDistanceChunks))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_fps), hud.showFps) {
                        onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, hud.soundEnabled, it, touchSettings.autoJump, hud.viewDistanceChunks))
                    }
                }
                item {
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
            }
        }
    }
}

@Composable
internal fun ExternalBackupSectionCard(
    externalBackup: ExternalBackupUiState,
    hasExistingSave: Boolean,
    onPickBackupFolder: () -> Unit,
    onBackupNow: () -> Unit,
    onRestoreFromBackup: () -> Unit,
    onToggleBackupAutoSync: (Boolean) -> Unit,
    onUnlinkBackupFolder: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(R.string.backup_section_header),
            style = MaterialTheme.typography.labelLarge,
            color = VoidEmerald,
        )
        Text(
            text = if (externalBackup.isLinked) {
                stringResource(R.string.backup_folder_linked, externalBackup.folderLabel)
            } else {
                stringResource(R.string.backup_folder_none)
            },
            style = MaterialTheme.typography.titleMedium,
            color = if (externalBackup.isLinked) VoidEmerald else CrispIvory,
        )
        externalBackup.remoteBackupSummary?.let { sum ->
            val modeTag = stringResource(
                when (sum.worldMode) {
                    WorldMode.CLASSIC -> R.string.hud_mode_classic
                    WorldMode.TRADITIONAL -> R.string.hud_mode_traditional
                    WorldMode.TIME_FREEZE_DEBUG -> R.string.hud_mode_time_freeze
                    WorldMode.FORGIVING -> R.string.hud_mode_forgiving
                },
            )
            Text(
                text = "${sum.worldName} · " + stringResource(
                    R.string.backup_remote_summary,
                    modeTag,
                    sum.phaseIndex + 1,
                    sum.phaseName,
                    sum.blocksMined,
                ),
                style = MaterialTheme.typography.labelMedium,
                color = SolarGold,
            )
        }
        if (externalBackup.availableBackups.size > 1) {
            Text(
                text = stringResource(R.string.backup_multi_count, externalBackup.availableBackups.size),
                style = MaterialTheme.typography.labelMedium,
                color = VoidEmerald,
            )
        }
        externalBackup.statusMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.labelMedium,
                color = ArcaneAmethyst,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPickBackupFolder,
                enabled = !externalBackup.isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_settings_select_backup_folder"),
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(if (externalBackup.isLinked) R.string.backup_change_folder else R.string.backup_select_folder),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            if (externalBackup.isLinked) {
                OutlinedButton(
                    onClick = onBackupNow,
                    enabled = !externalBackup.isBusy && hasExistingSave,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_settings_backup_now"),
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_save_now), style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                }
            }
        }
        if (externalBackup.isLinked) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRestoreFromBackup,
                    enabled = !externalBackup.isBusy && externalBackup.hasBackupFile,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("btn_settings_restore_backup"),
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = ArcaneAmethyst, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.backup_restore_now), style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                }
                OutlinedButton(
                    onClick = onUnlinkBackupFolder,
                    enabled = !externalBackup.isBusy,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_settings_unlink_backup"),
                ) {
                    Text(stringResource(R.string.backup_unlink_folder), style = MaterialTheme.typography.labelLarge, color = MutedMist)
                }
            }
            ToggleRow(
                label = stringResource(R.string.backup_auto_sync_toggle),
                checked = externalBackup.autoMirror,
                onChanged = onToggleBackupAutoSync,
            )
        }
        Text(
            stringResource(R.string.backup_dialog_desc, WorldBackupCodec.BACKUP_FILE_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MutedMist,
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
        Switch(
            checked = checked,
            onCheckedChange = onChanged,
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianSlateDeep, checkedTrackColor = VoidEmerald),
        )
    }
}
