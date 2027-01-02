package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.GameCommand
import com.example.game.core.PowerGridInspectorHudState
import com.example.game.core.PowerNodeKind
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

private val GridCyan = Color(0xFF22D3EE)

/** Bottom-docked compact Base Power Grid inspector card matching ObsidianSlate styling. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PowerGridInspectorBar(
    inspector: PowerGridInspectorHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cluster = inspector.cluster
    val statusColor = when {
        cluster.masterOff -> CrimsonHeart
        cluster.isOverloaded -> CrimsonHeart
        cluster.isPowered -> VoidEmerald
        else -> SolarGold
    }
    val statusLabel = when {
        cluster.masterOff -> "MASTER OFF"
        cluster.isOverloaded -> "OVERLOADED"
        cluster.isPowered -> "POWERED"
        cluster.automationControlled && !cluster.automationActive -> "STANDBY"
        else -> "OFFLINE"
    }
    val netSign = if (cluster.netWatts >= 0f) "+" else ""
    val applianceActionLabel = when (inspector.nodeKind) {
        PowerNodeKind.ELECTRIC_OVEN -> "Cook / Boil"
        PowerNodeKind.DEHYDRATOR -> "Dehydrate"
        PowerNodeKind.WATER_HEATER -> "Purify Water"
        PowerNodeKind.WELDING_RIG -> "Weld Repair"
        else -> null
    }

    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, if (cluster.isPowered) GridCyan else SteelBorder, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("power_grid_inspector_bar"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = statusColor,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = inspector.nodeKind.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
                val cableSuffix = if (cluster.cableLinkCount > 0) " · ${cluster.cableLinkCount} cable(s)" else ""
                Text(
                    text = "Cluster: ${cluster.nodeCount} nodes$cableSuffix · $statusLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                )
            }
            if (inspector.nodeKind.isController) {
                val pillText = when (inspector.nodeKind) {
                    PowerNodeKind.MASTER_SWITCH -> if (inspector.nodeEnabled) "ON" else "OFF"
                    else -> if (inspector.sensorTriggered) "TRIGGERED" else "STANDBY"
                }
                val pillColor = when {
                    inspector.nodeKind == PowerNodeKind.MASTER_SWITCH -> if (inspector.nodeEnabled) VoidEmerald else CrimsonHeart
                    inspector.sensorTriggered -> VoidEmerald
                    else -> SolarGold
                }
                Text(
                    text = pillText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianSlateDeep,
                    modifier = Modifier
                        .background(pillColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("power_node_status_pill"),
                )
            }
            IconButton(
                onClick = { onCommand(GameCommand.DismissPowerInspector) },
                modifier = Modifier.testTag("btn_dismiss_power_inspector"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close power inspector",
                    tint = CrispIvory,
                )
            }
        }

        // Power Flow Stats
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Gen: ${cluster.generationWatts.roundToInt()} W",
                style = MaterialTheme.typography.labelSmall,
                color = VoidEmerald,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Load: ${cluster.loadWatts.roundToInt()} W",
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonHeart,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Net: $netSign${cluster.netWatts.roundToInt()} W",
                style = MaterialTheme.typography.labelSmall,
                color = if (cluster.netWatts >= 0f) GridCyan else SolarGold,
                fontWeight = FontWeight.Bold,
            )
        }

        if (cluster.maxKj > 0f) {
            val runtimeSuffix = if (cluster.estimatedRuntimeSeconds > 0) " · ~${cluster.estimatedRuntimeSeconds}s left" else ""
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Battery Bank: ${cluster.storedKj.roundToInt()} / ${cluster.maxKj.roundToInt()} kJ$runtimeSuffix",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
                LinearProgressIndicator(
                    progress = { cluster.chargeRatio },
                    color = GridCyan,
                    trackColor = ObsidianSlateDeep,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
            }
        }

        if (inspector.nodeKind.usesFuel) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Fuel Tank: ${inspector.fuelPercent.roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                )
                LinearProgressIndicator(
                    progress = { (inspector.fuelPercent / 100f).coerceIn(0f, 1f) },
                    color = SolarGold,
                    trackColor = ObsidianSlateDeep,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                )
            }
        }

        if (inspector.nodeKind.isController) {
            val modeText = com.example.game.core.PowerControlModes.labelFor(
                inspector.nodeKind,
                inspector.sensorMode,
                inspector.sensorParam,
            )
            if (modeText.isNotEmpty()) {
                Text(
                    text = "Control Mode: $modeText",
                    style = MaterialTheme.typography.labelSmall,
                    color = GridCyan,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("power_node_mode_label"),
                )
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = { onCommand(GameCommand.TogglePowerNode(inspector.x, inspector.y, inspector.z)) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (inspector.nodeEnabled) GridCyan else ObsidianSlateDeep,
                    contentColor = if (inspector.nodeEnabled) ObsidianSlateDeep else CrispIvory,
                ),
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_toggle_power_node"),
            ) {
                Text(if (inspector.nodeEnabled) "Switch OFF" else "Switch ON", fontWeight = FontWeight.Bold)
            }
            if (applianceActionLabel != null) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.UsePowerAppliance(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_use_power_appliance"),
                ) {
                    Text(applianceActionLabel, color = VoidEmerald, fontWeight = FontWeight.Bold)
                }
            }
            val linkLabel = when {
                inspector.isPendingCableSource -> "Cancel Link"
                inspector.hasPendingCableSource -> "Connect Cable"
                else -> "Link Cable"
            }
            OutlinedButton(
                onClick = { onCommand(GameCommand.LinkPowerCable(inspector.x, inspector.y, inspector.z)) },
                modifier = Modifier.heightIn(min = 48.dp).testTag("btn_link_power_cable"),
            ) {
                Text(linkLabel, color = GridCyan, fontWeight = FontWeight.Bold)
            }
            if (inspector.nodeCableCount > 0) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.CutPowerCables(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_cut_power_cables"),
                ) {
                    Text("Cut Cables (${inspector.nodeCableCount})", color = CrimsonHeart, fontWeight = FontWeight.Bold)
                }
            }
            if (inspector.nodeKind == PowerNodeKind.DARKNESS_SENSOR || inspector.nodeKind == PowerNodeKind.TIMER_RELAY) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.CyclePowerNodeMode(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_cycle_power_mode"),
                ) {
                    Text("Cycle Mode", color = GridCyan, fontWeight = FontWeight.Bold)
                }
            }
            if (inspector.nodeKind == PowerNodeKind.MOTION_SENSOR ||
                (inspector.nodeKind == PowerNodeKind.TIMER_RELAY &&
                    inspector.sensorMode == com.example.game.core.PowerControlModes.TIMER_PULSE)
            ) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.CyclePowerNodeParam(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_cycle_power_param"),
                ) {
                    Text(
                        if (inspector.nodeKind == PowerNodeKind.MOTION_SENSOR) "Hold ${inspector.sensorParam}s" else "${inspector.sensorParam}s",
                        color = SolarGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (inspector.nodeKind.usesFuel) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.RefuelPowerGenerator(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_refuel_generator"),
                ) {
                    Text("Refuel (+50%)", color = SolarGold, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onCommand(GameCommand.SiphonGeneratorFuel(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_siphon_generator"),
                ) {
                    Text("Siphon Fuel", color = GridCyan, fontWeight = FontWeight.Bold)
                }
            }
            if (inspector.nodeKind == PowerNodeKind.CHARGING_STATION) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ChargeFromStation(inspector.x, inspector.y, inspector.z)) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_charge_from_station"),
                ) {
                    Text("Recharge Gear", color = GridCyan, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
