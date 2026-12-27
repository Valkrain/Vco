package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.window.Dialog
import com.example.game.core.AmbientLightReading
import com.example.game.core.AmbientLightTier
import com.example.game.core.CddaFirearmMods
import com.example.game.core.FirearmModId
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

private val ModCyan = Color(0xFF38BDF8)

/**
 * Gunsmith attachment picker dialog for fitting or removing crafted firearm mods.
 * Requires appropriate handheld tools (Wrench or Screwdriver) and adequate lighting.
 */
@Composable
internal fun GunModPickerDialog(
    firearmSlotIndex: Int,
    firearmSlot: InventorySlot,
    slots: List<InventorySlot>,
    ambientLight: AmbientLightReading,
    onAttach: (FirearmModId) -> Unit,
    onDetach: (FirearmModId) -> Unit,
    onDismiss: () -> Unit,
) {
    val slotArray = slots.toTypedArray()
    val stats = CddaFirearmMods.effectiveStats(firearmSlot)
    val baseCap = CddaFirearmMods.baseMagCapacity(firearmSlot.itemId)
    val effCap = stats.effectiveMagCapacity(baseCap)
    val compatible = FirearmModId.compatibleWith(firearmSlot.itemId)
    val lightColor = Color(ambientLight.tier.accentHex)
    val darkBlocked = ambientLight.blocksComplexTasks

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(10.dp))
                .border(1.5.dp, ModCyan, RoundedCornerShape(10.dp))
                .padding(14.dp)
                .testTag("gun_mod_picker_dialog"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PixelItemIcon(firearmSlot.itemId, Modifier.size(32.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${ItemRegistry.nameOf(firearmSlot.itemId)} Mods",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (darkBlocked) {
                            "Too dark to modify firearms"
                        } else {
                            "Requires crafted mods & Wrench / Screwdriver"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (darkBlocked) CrimsonHeart else MutedMist,
                    )
                }
                Text(
                    text = ambientLight.tier.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = ObsidianSlateDeep,
                    modifier = Modifier
                        .background(lightColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("gun_mod_light_badge"),
                )
            }

            // Effective stat chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ModStatChip("Mag $effCap", if (effCap > baseCap) VoidEmerald else MutedMist)
                ModStatChip("Noise ${(stats.noiseMult * 100).roundToInt()}%", if (stats.noiseMult < 1f) VoidEmerald else MutedMist)
                ModStatChip("Spread ${(stats.spreadMult * 100).roundToInt()}%", if (stats.spreadMult < 1f) VoidEmerald else MutedMist)
                if (stats.critBonus > 0f) {
                    ModStatChip("+${(stats.critBonus * 100).roundToInt()}% Crit", SolarGold)
                }
                if (stats.jamMult < 1f) {
                    ModStatChip("Jam ${(stats.jamMult * 100).roundToInt()}%", VoidEmerald)
                }
                if (stats.providesLight) {
                    ModStatChip("Rail Light ON", SolarGold)
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(compatible, key = { it.name }) { mod ->
                    val installed = CddaFirearmMods.hasMod(firearmSlot, mod)
                    val ownedCount = InventoryOps.countOf(slotArray, mod.itemId)
                    val hasTool = CddaFirearmMods.hasRequiredTool(slotArray, mod.requiredTool)
                    val displaced = if (!installed) {
                        CddaFirearmMods.modInSlot(firearmSlot, mod.slot)
                    } else null
                    val canAttach = !darkBlocked && ownedCount > 0 && hasTool
                    val canDetach = !darkBlocked && hasTool

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                            .border(
                                width = 1.dp,
                                color = if (installed) VoidEmerald else SteelBorder,
                                shape = RoundedCornerShape(8.dp),
                            )
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PixelItemIcon(mod.itemId, Modifier.size(28.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = mod.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (installed) VoidEmerald else CrispIvory,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = mod.slot.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ModCyan,
                                )
                            }
                            Text(
                                text = mod.summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedMist,
                            )
                            val toolColor = if (hasTool) VoidEmerald else CrimsonHeart
                            val extra = buildString {
                                append("Tool: ${mod.requiredTool.label}")
                                if (!installed) append(" · Owned: $ownedCount")
                                if (displaced != null) append(" · Replaces ${displaced.shortLabel}")
                            }
                            Text(
                                text = extra,
                                style = MaterialTheme.typography.labelSmall,
                                color = toolColor,
                            )
                        }
                        if (installed) {
                            OutlinedButton(
                                onClick = { onDetach(mod) },
                                enabled = canDetach,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_detach_mod_${mod.name.lowercase()}"),
                            ) {
                                Text(
                                    text = "Remove",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (canDetach) SolarGold else MutedMist,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        } else {
                            Button(
                                onClick = { onAttach(mod) },
                                enabled = canAttach,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ModCyan,
                                    contentColor = ObsidianSlateDeep,
                                    disabledContainerColor = SteelBorder.copy(alpha = 0.45f),
                                    disabledContentColor = MutedMist,
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_attach_mod_${mod.name.lowercase()}"),
                            ) {
                                Text(
                                    text = "Attach",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_close_gun_mod_picker"),
                ) {
                    Text(
                        text = "Close",
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun ModStatChip(text: String, accent: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = accent,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .background(ObsidianSlateDeep, RoundedCornerShape(4.dp))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
    )
}
