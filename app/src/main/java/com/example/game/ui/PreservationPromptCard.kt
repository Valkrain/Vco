package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.GameCommand
import com.example.game.core.PreservationPromptState
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidEmerald

/** Bottom-docked contextual card for Rain Funnel collection and Smoking Rack loading/retrieval. */
@Composable
internal fun PreservationPromptCard(
    prompt: PreservationPromptState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (prompt.isFunnel) Color(0xFF38BDF8) else if (prompt.progressFraction >= 0.99f) VoidEmerald else SolarGold

    Column(
        modifier = modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("preservation_prompt_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (prompt.isFunnel) Icons.Rounded.WaterDrop else Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = accent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prompt.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = prompt.statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
        }

        if (prompt.progressFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(ObsidianSlateDeep, RoundedCornerShape(3.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(prompt.progressFraction.coerceIn(0f, 1f))
                        .height(6.dp)
                        .background(accent, RoundedCornerShape(3.dp)),
                )
            }
        }

        Button(
            onClick = {
                if (prompt.isFunnel) {
                    onCommand(GameCommand.InteractRainFunnel(prompt.x, prompt.y, prompt.z))
                } else {
                    onCommand(
                        GameCommand.InteractSmokingRack(
                            x = prompt.x,
                            y = prompt.y,
                            z = prompt.z,
                            retrieve = prompt.progressFraction >= 0.99f,
                        ),
                    )
                }
            },
            enabled = prompt.actionEnabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = ObsidianSlateDeep,
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("btn_preservation_action"),
        ) {
            Text(
                text = prompt.actionLabel,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
