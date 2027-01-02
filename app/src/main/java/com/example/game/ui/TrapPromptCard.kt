package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.GameCommand
import com.example.game.core.TargetedTrapHudState
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidEmerald

private val ArcCyan = Color(0xFF22D3EE)

/** Bottom-docked contextual Trap prompt card with player-safe badge, ammo counter, reload, disarm, and re-arm actions. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrapPromptCard(
    trap: TargetedTrapHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when {
        trap.usesPowerShock -> ArcCyan
        trap.maxAmmo > 0 && trap.loadedAmmo <= 0 -> CrimsonHeart
        trap.armed -> SolarGold
        else -> VoidEmerald
    }
    val statusLabel = when {
        trap.usesPowerShock -> "LIVE GRID"
        trap.maxAmmo > 0 && trap.loadedAmmo <= 0 -> "EMPTY"
        trap.armed -> "ARMED"
        else -> "SPRUNG"
    }
    val subtitle = buildString {
        if (trap.maxAmmo > 0) {
            append("Ammo: ${trap.loadedAmmo}/${trap.maxAmmo}")
            if (trap.fluidPayload != null) append(" (${trap.fluidPayload.label})")
        } else if (trap.usesPowerShock) {
            append("Powered Shock Fence")
        } else {
            append("Uses: ${trap.usesLeft}")
        }
        append(" · Devices Lv ${trap.devicesLevel}")
    }

    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("trap_prompt_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (trap.isPlayerSafe) VoidEmerald else CrimsonHeart,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trap.trapKind.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
            if (trap.isPlayerSafe) {
                Text(
                    text = "SAFE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(VoidEmerald, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("trap_safe_badge"),
                )
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("trap_status_badge"),
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (trap.canReload) {
                Button(
                    onClick = { onCommand(GameCommand.ReloadTrap(trap.x, trap.y, trap.z)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_trap_reload"),
                ) {
                    Text(
                        text = "Reload",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (trap.armed) {
                Button(
                    onClick = { onCommand(GameCommand.AttemptDisarmTrap(trap.x, trap.y, trap.z)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarGold,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_trap_disarm_check"),
                ) {
                    Text(
                        text = "Disarm (${trap.disarmSuccessPercent}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else if (trap.maxAmmo == 0 || trap.loadedAmmo > 0) {
                Button(
                    onClick = { onCommand(GameCommand.DisarmOrResetTrap(trap.x, trap.y, trap.z, reset = true)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidEmerald,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_trap_rearm"),
                ) {
                    Text(
                        text = "Re-arm",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            OutlinedButton(
                onClick = { onCommand(GameCommand.DisarmOrResetTrap(trap.x, trap.y, trap.z, reset = false)) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_trap_quick_disarm"),
            ) {
                Text(
                    text = "Quick Disarm",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
