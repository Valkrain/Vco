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
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidEmerald

/** Bottom-docked contextual Trap Disarm / Reset prompt card offering both Devices skill check and Quick Disarm. */
@Composable
internal fun TrapPromptCard(
    trap: TargetedTrapHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (trap.armed) SolarGold else VoidEmerald
    val statusLabel = if (trap.armed) "ARMED" else "SPRUNG"

    Column(
        modifier = modifier
            .widthIn(max = 440.dp)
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
                tint = if (trap.armed) CrimsonHeart else VoidEmerald,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trap.trapKind.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Uses: ${trap.usesLeft} · Devices Lv ${trap.devicesLevel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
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

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (trap.armed) {
                Button(
                    onClick = { onCommand(GameCommand.AttemptDisarmTrap(trap.x, trap.y, trap.z)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarGold,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_trap_disarm_check"),
                ) {
                    Text(
                        text = "Disarm (${trap.disarmSuccessPercent}%)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            } else {
                Button(
                    onClick = { onCommand(GameCommand.DisarmOrResetTrap(trap.x, trap.y, trap.z, reset = true)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidEmerald,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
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
                    .weight(1f)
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
