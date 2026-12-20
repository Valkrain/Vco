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

@Composable
internal fun SettingsContent(
    hud: HudSnapshot,
    touchSettings: TouchSettings,
    onUpdateTouchSettings: (TouchSettings) -> Unit,
    onOpenCustomizeControls: () -> Unit,
    onCommand: (GameCommand) -> Unit,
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
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text(
                        stringResource(R.string.settings_fov_label, hud.fov.toInt()),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Slider(
                        value = hud.fov,
                        onValueChange = {
                            onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), it, hud.soundEnabled, hud.showFps, touchSettings.autoJump))
                        },
                        valueRange = 58f..92f,
                        colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
                    )
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_sound), hud.soundEnabled) {
                        onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, it, hud.showFps, touchSettings.autoJump))
                    }
                }
                item {
                    ToggleRow(stringResource(R.string.settings_toggle_fps), hud.showFps) {
                        onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, hud.soundEnabled, it, touchSettings.autoJump))
                    }
                }
            }
        }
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
