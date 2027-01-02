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
import androidx.compose.material.icons.rounded.Pets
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
import com.example.game.core.ItemRegistry
import com.example.game.core.LivestockHudState
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.VoidEmerald

private val ArcCyan = Color(0xFF22D3EE)

/** Compact contextual card for Wave 2A livestock husbandry & rideable horse management. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun LivestockPromptCard(
    animal: LivestockHudState,
    selectedHotbarIndex: Int,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (animal.tamed) VoidEmerald else SolarGold
    val badge = if (animal.tamed) "TAMED" else "WILD ${animal.trust}%"

    Column(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("livestock_prompt_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Pets,
                contentDescription = null,
                tint = accent,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = animal.species.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                )
                val extras = buildString {
                    append("Fed ${animal.hungerPercent}% · HP ${animal.healthPercent}%")
                    if (animal.isTethered) append(" · Penned")
                    if (animal.species.canRide) append(" · Stamina ${animal.staminaPercent}%")
                }
                Text(
                    text = extras,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("livestock_status_badge"),
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onCommand(GameCommand.FeedLivestock(animal.id)) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidEmerald,
                    contentColor = ObsidianSlateDeep,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_livestock_feed"),
            ) {
                Text("Feed", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }

            if (animal.tamed) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ToggleTetherLivestock(animal.id)) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_livestock_tether"),
                ) {
                    Text(
                        text = if (animal.isTethered) "Untether" else "Tether",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (animal.hasProductReady && animal.species.productLabel.isNotBlank()) {
                Button(
                    onClick = { onCommand(GameCommand.CollectLivestockProduct(animal.id)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarGold,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_livestock_collect"),
                ) {
                    Text(
                        text = animal.species.productLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            if (animal.canBreed) {
                Button(
                    onClick = { onCommand(GameCommand.BreedLivestock(animal.id)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArcCyan,
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_livestock_breed"),
                ) {
                    Text("Breed", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }

            if (animal.species.canRide && animal.tamed) {
                if (!animal.hasSaddle) {
                    Button(
                        onClick = { onCommand(GameCommand.EquipHorseGear(animal.id, isSaddlebag = false)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold,
                            contentColor = ObsidianSlateDeep,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_horse_saddle"),
                    ) {
                        Text("Saddle", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = { onCommand(GameCommand.ToggleMountHorse(animal.id)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcCyan,
                            contentColor = ObsidianSlateDeep,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_horse_mount"),
                    ) {
                        Text(
                            text = if (animal.isMounted) "Dismount" else "Ride",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (!animal.hasSaddlebags) {
                    OutlinedButton(
                        onClick = { onCommand(GameCommand.EquipHorseGear(animal.id, isSaddlebag = true)) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_horse_saddlebags"),
                    ) {
                        Text("Add Bags", style = MaterialTheme.typography.labelLarge, color = CrispIvory, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(
                        onClick = { onCommand(GameCommand.TransferToSaddlebag(animal.id, selectedHotbarIndex, toBag = true)) },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_horse_stash_held"),
                    ) {
                        Text("Stash Held", style = MaterialTheme.typography.labelLarge, color = CrispIvory, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (animal.hasSaddlebags && animal.saddlebags.any { !it.isEmpty }) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                animal.saddlebags.forEachIndexed { idx, slot ->
                    if (!slot.isEmpty) {
                        val name = ItemRegistry.get(slot.itemId)?.name ?: "Item"
                        OutlinedButton(
                            onClick = { onCommand(GameCommand.TransferToSaddlebag(animal.id, idx, toBag = false)) },
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_saddlebag_take_$idx"),
                        ) {
                            Text(
                                text = "$name x${slot.count}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispIvory,
                            )
                        }
                    }
                }
            }
        }
    }
}
