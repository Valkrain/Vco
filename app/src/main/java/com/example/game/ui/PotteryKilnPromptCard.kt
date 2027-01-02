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
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import com.example.game.core.CddaPotteryKilnManager
import com.example.game.core.GameCommand
import com.example.game.core.PotteryKilnHudState
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidEmerald

private val ArcCyan = Color(0xFF22D3EE)

/** Bottom-docked contextual card for fuel-fed Clay Kilns firing pottery, crucibles, and ingot molds. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PotteryKilnPromptCard(
    kiln: PotteryKilnHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when {
        kiln.readyCount > 0 -> VoidEmerald
        kiln.isFiring -> SolarGold
        kiln.loadedCount > 0 && kiln.fuelMinutes <= 0 -> CrimsonHeart
        else -> ArcCyan
    }
    val statusText = when {
        kiln.readyCount > 0 -> "READY"
        kiln.isFiring -> "${kiln.progressPercent}%"
        kiln.loadedCount > 0 -> "NO FUEL"
        else -> "IDLE"
    }
    val subtitle = buildString {
        append("${kiln.recipeLabel} (${kiln.loadedCount}/${CddaPotteryKilnManager.MAX_BATCH})")
        append(" · Fuel: ${kiln.fuelMinutes}m")
        if (kiln.usesCharcoalBoost) append(" · Charcoal 1.3×")
        if (kiln.isFiring) append(" · ~${kiln.remainingMinutes}m left")
        if (kiln.readyCount > 0) append(" · Ready: ${kiln.readyCount}x ${kiln.readyItemLabel}")
    }

    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("kiln_prompt_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = null,
                tint = accent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Clay Kiln",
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
                    .testTag("kiln_status_badge"),
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (kiln.readyCount > 0) {
                Button(
                    onClick = { onCommand(GameCommand.CollectPotteryKiln(kiln.x, kiln.y, kiln.z)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidEmerald,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_kiln_collect"),
                ) {
                    Text(
                        text = "Collect (${kiln.readyCount})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Button(
                onClick = { onCommand(GameCommand.LoadPotteryKiln(kiln.x, kiln.y, kiln.z)) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = ArcCyan,
                    contentColor = ObsidianSlateDeep,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_kiln_load"),
            ) {
                Text(
                    text = "Load Clay",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
            OutlinedButton(
                onClick = { onCommand(GameCommand.FuelPotteryKiln(kiln.x, kiln.y, kiln.z)) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_kiln_fuel"),
            ) {
                Text(
                    text = "Stoke Fuel",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
