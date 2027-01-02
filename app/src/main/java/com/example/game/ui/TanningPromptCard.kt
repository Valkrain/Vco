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
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.CddaTanningManager
import com.example.game.core.GameCommand
import com.example.game.core.TanningHudState
import com.example.game.core.TanningStationKind
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidEmerald

private val ArcCyan = Color(0xFF22D3EE)

/** Bottom-docked contextual card for Hide Curing Racks and Bark-Tannin Tanning Vats. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TanningPromptCard(
    station: TanningHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isVat = station.kind == TanningStationKind.TANNING_VAT
    val accent = when {
        station.outputReadyCount > 0 -> VoidEmerald
        station.loadedCount > 0 && (!isVat || station.hasTannin) -> SolarGold
        else -> ArcCyan
    }
    val statusText = when {
        station.outputReadyCount > 0 -> "READY"
        station.loadedCount == 0 -> "EMPTY"
        isVat && !station.hasTannin -> "NO TANNIN"
        else -> "${station.progressPercent}%"
    }
    val subtitle = buildString {
        append("Batch: ${station.loadedCount}/${CddaTanningManager.MAX_BATCH}")
        if (station.loadedCount > 0 && (!isVat || station.hasTannin)) {
            append(" · ~${station.remainingMinutes}m left")
        }
        if (isVat) {
            append(if (station.hasTannin) " · Tannin OK" else " · Needs Bark Tannin")
        }
        if (station.outputReadyCount > 0) {
            val outLabel = if (isVat && station.makeFurPelt) "Fur Pelt" else if (isVat) "Leather" else "Cured Hide"
            append(" · Ready: ${station.outputReadyCount}x $outLabel")
        }
    }

    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("tanning_prompt_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Layers,
                contentDescription = null,
                tint = accent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = station.kind.label,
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
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("tanning_status_badge"),
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (station.outputReadyCount > 0) {
                Button(
                    onClick = { onCommand(GameCommand.CollectTanningStation(station.x, station.y, station.z)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidEmerald,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_tanning_collect"),
                ) {
                    Text(
                        text = "Collect (${station.outputReadyCount})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Button(
                onClick = { onCommand(GameCommand.LoadTanningStation(station.x, station.y, station.z, makeFurPelt = false)) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SolarGold,
                    contentColor = ObsidianSlateDeep,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_tanning_load"),
            ) {
                Text(
                    text = when {
                        !isVat -> "Hang Raw Hide"
                        station.loadedCount > 0 && !station.hasTannin -> "Pour Tannin"
                        else -> "Soak Leather"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (isVat && station.loadedCount < CddaTanningManager.MAX_BATCH) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.LoadTanningStation(station.x, station.y, station.z, makeFurPelt = true)) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_tanning_load_pelt"),
                ) {
                    Text(
                        text = "Soak Fur Pelt",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
