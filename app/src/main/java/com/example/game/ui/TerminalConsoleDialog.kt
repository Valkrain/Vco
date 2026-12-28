package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.game.core.TerminalActionKind
import com.example.game.core.TerminalHudState
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

/**
 * Interactive dark-slate phosphor-emerald console modal opened after hacking
 * (or revisiting) a `COMPUTER_TERMINAL` block in Cataclysm mode.
 */
@Composable
internal fun TerminalConsoleDialog(
    state: TerminalHudState,
    onAction: (TerminalActionKind) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald, RoundedCornerShape(10.dp))
                .padding(14.dp)
                .verticalScroll(rememberScrollState())
                .testTag("terminal_console_dialog"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.terminal_console_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = VoidEmerald,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    Text(
                        text = stringResource(
                            R.string.terminal_console_subtitle,
                            state.district.label.uppercase(),
                            state.x,
                            state.y,
                            state.z,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }

            TerminalActionRow(
                icon = Icons.Outlined.Map,
                title = stringResource(R.string.terminal_action_intel_title),
                detail = if (state.intelDone) {
                    stringResource(R.string.terminal_status_completed)
                } else {
                    stringResource(R.string.terminal_action_intel_desc)
                },
                buttonLabel = if (state.intelDone) {
                    stringResource(R.string.terminal_btn_done)
                } else {
                    stringResource(R.string.terminal_btn_run)
                },
                enabled = !state.intelDone,
                tag = "btn_terminal_download_intel",
                onClick = { onAction(TerminalActionKind.DOWNLOAD_INTEL) },
            )

            TerminalActionRow(
                icon = Icons.Outlined.LockOpen,
                title = stringResource(R.string.terminal_action_unlock_title),
                detail = if (state.unlockDone) {
                    stringResource(R.string.terminal_status_completed)
                } else {
                    stringResource(R.string.terminal_action_unlock_desc, state.nearbyLockedCount)
                },
                buttonLabel = if (state.unlockDone) {
                    stringResource(R.string.terminal_btn_done)
                } else {
                    stringResource(R.string.terminal_btn_run)
                },
                enabled = !state.unlockDone,
                tag = "btn_terminal_unlock_security",
                onClick = { onAction(TerminalActionKind.UNLOCK_SECURITY) },
            )

            TerminalActionRow(
                icon = Icons.Outlined.Security,
                title = stringResource(R.string.terminal_action_disarm_title),
                detail = if (state.disarmDone) {
                    stringResource(R.string.terminal_status_completed)
                } else {
                    stringResource(R.string.terminal_action_disarm_desc, state.nearbyTrapCount)
                },
                buttonLabel = if (state.disarmDone) {
                    stringResource(R.string.terminal_btn_done)
                } else {
                    stringResource(R.string.terminal_btn_run)
                },
                enabled = !state.disarmDone,
                tag = "btn_terminal_disarm_traps",
                onClick = { onAction(TerminalActionKind.DISARM_TRAPS) },
            )

            TerminalActionRow(
                icon = Icons.AutoMirrored.Outlined.Article,
                title = stringResource(R.string.terminal_action_logs_title),
                detail = if (state.logsSalvaged) {
                    stringResource(R.string.terminal_action_logs_desc_read)
                } else {
                    stringResource(R.string.terminal_action_logs_desc_new)
                },
                buttonLabel = stringResource(R.string.terminal_btn_read),
                enabled = true,
                tag = "btn_terminal_read_logs",
                onClick = { onAction(TerminalActionKind.READ_LOGS_SALVAGE) },
            )

            TerminalActionRow(
                icon = Icons.Outlined.Lightbulb,
                title = stringResource(R.string.terminal_action_lights_title),
                detail = stringResource(
                    R.string.terminal_action_lights_desc,
                    state.nearbyLightCount,
                    stringResource(if (state.lightsOff) R.string.terminal_btn_toggle_off else R.string.terminal_btn_toggle_on),
                ),
                buttonLabel = stringResource(
                    if (state.lightsOff) R.string.terminal_btn_toggle_off else R.string.terminal_btn_toggle_on,
                ),
                enabled = state.nearbyLightCount > 0,
                activeAccent = !state.lightsOff,
                tag = "btn_terminal_toggle_lights",
                onClick = { onAction(TerminalActionKind.TOGGLE_LIGHTS) },
            )

            TerminalActionRow(
                icon = Icons.Outlined.Lock,
                title = stringResource(R.string.terminal_action_lockdown_title),
                detail = stringResource(
                    R.string.terminal_action_lockdown_desc,
                    state.nearbyDoorCount,
                    stringResource(if (state.doorsLockedDown) R.string.terminal_btn_toggle_on else R.string.terminal_btn_toggle_off),
                ),
                buttonLabel = stringResource(
                    if (state.doorsLockedDown) R.string.terminal_btn_toggle_on else R.string.terminal_btn_toggle_off,
                ),
                enabled = state.nearbyDoorCount > 0,
                activeAccent = state.doorsLockedDown,
                tag = "btn_terminal_lockdown_doors",
                onClick = { onAction(TerminalActionKind.LOCKDOWN_DOORS) },
            )

            TerminalActionRow(
                icon = Icons.Outlined.NotificationsOff,
                title = stringResource(R.string.terminal_action_alarms_title),
                detail = stringResource(
                    R.string.terminal_action_alarms_desc,
                    state.nearbyAlarmCount,
                    stringResource(if (state.alarmsSilenced) R.string.terminal_btn_toggle_off else R.string.terminal_btn_toggle_on),
                ),
                buttonLabel = stringResource(
                    if (state.alarmsSilenced) R.string.terminal_btn_toggle_off else R.string.terminal_btn_toggle_on,
                ),
                enabled = state.nearbyAlarmCount > 0,
                activeAccent = state.alarmsSilenced,
                tag = "btn_terminal_shutdown_alarms",
                onClick = { onAction(TerminalActionKind.SHUTDOWN_ALARMS) },
            )

            if (state.showLogs) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                        .border(1.dp, VoidEmerald.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                        .testTag("terminal_lore_panel"),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = state.lore.header,
                        style = MaterialTheme.typography.labelLarge,
                        color = VoidEmerald,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                    )
                    state.lore.lines.forEach { line ->
                        Text(
                            text = "> $line",
                            style = MaterialTheme.typography.bodySmall,
                            color = CrispIvory,
                            fontFamily = FontFamily.Monospace,
                        )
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
                    .testTag("btn_terminal_close"),
            ) {
                Text(
                    text = stringResource(R.string.terminal_console_close),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun TerminalActionRow(
    icon: ImageVector,
    title: String,
    detail: String,
    buttonLabel: String,
    enabled: Boolean,
    tag: String,
    activeAccent: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(
                width = 1.dp,
                color = if (enabled && activeAccent) VoidEmerald.copy(alpha = 0.55f) else SteelBorder,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = if (enabled && activeAccent) VoidEmerald else MutedMist,
        )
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
                containerColor = if (activeAccent) VoidEmerald else SteelSurface,
                contentColor = if (activeAccent) ObsidianSlateDeep else CrispIvory,
                disabledContainerColor = SteelSurface,
                disabledContentColor = MutedMist,
            ),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(tag),
        ) {
            Text(
                text = buttonLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
