package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.BionicId
import com.example.game.core.BionicMode
import com.example.game.core.CddaBionicState
import com.example.game.core.CddaMutationState
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.ItemId
import com.example.game.core.MutationLine
import com.example.game.core.SkillId
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

private val BionicCyan = Color(0xFF22D3EE)

@Composable
internal fun BionicsTabContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val ch = hud.characterHud
    val maxKj = ch.maxBionicPowerKj.coerceAtLeast(1f)
    val ratio = (ch.bionicPowerKj / maxKj).coerceIn(0f, 1f)
    val hasAnesthetic = remember(hud.slots) { hud.slots.any { it.itemId == ItemId.ANESTHETIC_KIT && it.count > 0 } }
    val carriedCbms = remember(hud.slots) {
        hud.slots.mapIndexedNotNull { idx, slot ->
            if (slot.isEmpty) null else BionicId.fromItemId(slot.itemId)?.let { idx to it }
        }
    }
    val elecLv = hud.skills.firstOrNull { it.id == SkillId.ELECTRONICS }?.level ?: 0
    val hcLv = hud.skills.firstOrNull { it.id == SkillId.HEALTH_CARE }?.level ?: 0
    val previewHelper = remember { CddaBionicState() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("medical_bionics_tab_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Capacitor Energy Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                .border(1.5.dp, BionicCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "BIONIC POWER",
                    style = MaterialTheme.typography.labelLarge,
                    color = BionicCyan,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "${ch.bionicPowerKj.roundToInt()} / ${ch.maxBionicPowerKj.roundToInt()} kJ",
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("bionic_power_text"),
                )
            }
            LinearProgressIndicator(
                progress = { ratio },
                color = BionicCyan,
                trackColor = ObsidianSlateDeep,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val drainStr = if (ch.bionicDrainPerSec > 0.05f) {
                    "Drain: -${String.format("%.1f", ch.bionicDrainPerSec)} kJ/s"
                } else {
                    "Drain: Idle"
                }
                Text(text = drainStr, style = MaterialTheme.typography.labelSmall, color = MutedMist)
                if (ch.nearPoweredAutodoc) {
                    Text(
                        text = "Autodoc Powered (+24%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoidEmerald,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (hasAnesthetic) {
                    Text(
                        text = "Anesthetic Ready (+14%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = BionicCyan,
                    )
                }
            }
        }

        // Installed CBMs
        Text(
            text = "INSTALLED CBMs (${ch.installedBionics.size})",
            style = MaterialTheme.typography.labelMedium,
            color = CrispIvory,
            fontWeight = FontWeight.Bold,
        )
        if (ch.installedBionics.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "No bionics installed yet. Scavenge CBM canisters from safes or terminals.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedMist,
                )
            }
        } else {
            ch.installedBionics.forEach { b ->
                val active = b in ch.activeBionics
                val accent = Color(b.accentHex)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                        .border(1.5.dp, if (active) accent else SteelBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = b.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = b.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedMist,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        when (b.mode) {
                            BionicMode.TOGGLE -> Button(
                                onClick = { onCommand(GameCommand.ToggleBionic(b)) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (active) accent else ObsidianSlateDeep,
                                    contentColor = if (active) ObsidianSlateDeep else CrispIvory,
                                ),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_toggle_bionic_${b.name.lowercase()}"),
                            ) {
                                Text(if (active) "ON" else "OFF", fontWeight = FontWeight.Bold)
                            }
                            BionicMode.ACTIVE -> Button(
                                onClick = { onCommand(GameCommand.ActivateBionic(b)) },
                                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_activate_bionic_${b.name.lowercase()}"),
                            ) {
                                Text(
                                    if (b.powerCostKj > 0f) "ACTIVATE (${b.powerCostKj.roundToInt()} kJ)" else "ACTIVATE",
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            BionicMode.PASSIVE -> Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .background(VoidEmerald.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                                    .border(1.dp, VoidEmerald.copy(alpha = 0.6f), RoundedCornerShape(8.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("PASSIVE", style = MaterialTheme.typography.labelMedium, color = VoidEmerald, fontWeight = FontWeight.Bold)
                            }
                        }
                        OutlinedButton(
                            onClick = { onCommand(GameCommand.UninstallBionic(b)) },
                            modifier = Modifier.height(48.dp).testTag("btn_uninstall_bionic_${b.name.lowercase()}"),
                        ) {
                            Text("Remove", color = CrimsonHeart, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Carried CBM Canisters ready for surgery
        Text(
            text = "CARRIED CBM CANISTERS (${carriedCbms.size})",
            style = MaterialTheme.typography.labelMedium,
            color = CrispIvory,
            fontWeight = FontWeight.Bold,
        )
        if (carriedCbms.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "No CBM canisters in your pack.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedMist,
                )
            }
        } else {
            carriedCbms.forEach { (slotIdx, b) ->
                val already = b in ch.installedBionics
                val preview = previewHelper.previewInstall(b, hasAnesthetic, ch.nearPoweredAutodoc, elecLv, hcLv)
                val accent = Color(b.accentHex)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = b.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                        val riskNote = if (preview.missingAnestheticRisk) " · High Pain Risk" else ""
                        Text(
                            text = if (already) "Already installed" else "Success: ${preview.successPercent}%$riskNote",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (already) MutedMist else if (preview.successPercent >= 75) VoidEmerald else SolarGold,
                        )
                    }
                    Button(
                        onClick = { onCommand(GameCommand.InstallBionic(slotIdx)) },
                        enabled = !already,
                        colors = ButtonDefaults.buttonColors(containerColor = BionicCyan, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.height(48.dp).testTag("btn_install_bionic_$slotIdx"),
                    ) {
                        Text(if (already) "Installed" else "Install", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MutationsTabContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val ch = hud.characterHud
    val carriedInjectables = remember(hud.slots) {
        hud.slots.mapIndexedNotNull { idx, slot ->
            if (slot.isEmpty) null else when {
                slot.itemId == ItemId.MUTAGEN_VIAL -> Triple(idx, "Mutagen Vial", ArcaneAmethyst)
                slot.itemId == ItemId.PURIFIER_VIAL -> Triple(idx, "Purifier Vial", VoidEmerald)
                else -> MutationLine.fromSerumItemId(slot.itemId)?.let { line ->
                    Triple(idx, "${line.label} Serum", Color(line.accentHex))
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("medical_mutations_tab_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Threshold Progress Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                .border(1.5.dp, ArcaneAmethyst.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SERUM THRESHOLD PROGRESS",
                    style = MaterialTheme.typography.labelLarge,
                    color = ArcaneAmethyst,
                    fontWeight = FontWeight.Bold,
                )
                ch.thresholdLine?.let { thr ->
                    Text(
                        text = thr.thresholdLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(thr.accentHex),
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            MutationLine.entries.forEach { line ->
                val doses = ch.mutationLineDoses[line] ?: 0
                val accent = Color(line.accentHex)
                val prog = (doses.toFloat() / CddaMutationState.THRESHOLD_DOSES.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(line.label, style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                        Text(
                            text = if (ch.thresholdLine == line) "THRESHOLD" else "$doses / ${CddaMutationState.THRESHOLD_DOSES}",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { prog },
                        color = accent,
                        trackColor = ObsidianSlateDeep,
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    )
                }
            }
        }

        // Quick Inject Carried Serums / Mutagen / Purifier
        Text(
            text = "INJECTABLES (${carriedInjectables.size})",
            style = MaterialTheme.typography.labelMedium,
            color = CrispIvory,
            fontWeight = FontWeight.Bold,
        )
        if (carriedInjectables.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "No mutagen, serum, or purifier vials in your pack.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedMist,
                )
            }
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                carriedInjectables.forEach { (slotIdx, label, accent) ->
                    Button(
                        onClick = { onCommand(GameCommand.InjectMutagenItem(slotIdx)) },
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.height(48.dp).testTag("btn_inject_mutagen_$slotIdx"),
                    ) {
                        Text("Inject $label", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Active Mutations List
        Text(
            text = "ACTIVE MUTATIONS (${ch.mutations.size})",
            style = MaterialTheme.typography.labelMedium,
            color = CrispIvory,
            fontWeight = FontWeight.Bold,
        )
        if (ch.mutations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(12.dp),
            ) {
                Text(
                    text = "Baseline human genome. Inject mutagen or targeted serums to evolve.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedMist,
                )
            }
        } else {
            ch.mutations.forEach { m ->
                val accent = if (m.isThreshold) SolarGold else if (m.isPositive) Color(m.line.accentHex) else CrimsonHeart
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                        .border(1.5.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = m.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (m.isThreshold) "APEX" else if (m.isPositive) m.line.label else "DRAWBACK",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = m.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                }
            }
        }
    }
}
