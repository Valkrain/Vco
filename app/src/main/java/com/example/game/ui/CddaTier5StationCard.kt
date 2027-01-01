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
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.LocalFireDepartment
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
import com.example.game.core.ButcheryPromptState
import com.example.game.core.GameCommand
import com.example.game.core.HeatBoilPromptState
import com.example.game.core.HeatBoilRecipeKind
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

/** Compact contextual bar for Animal Butchery, Butcher's Racks, and Zombie Dissection. */
@Composable
internal fun ButcheryPromptCard(
    prompt: ButcheryPromptState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = if (prompt.rackCoord != null) Color(0xFFFB7185) else Color(0xFFF59E0B)
    val rack = prompt.rackCoord
    val hangLabel = prompt.hangOrUnhangLabel
    val dragLabel = prompt.dragOrDropLabel
    val treeHangLabel = prompt.treeHangLabel
    val corpseId = prompt.animalCorpseId
    val hasExtraAnimalRow = corpseId != null && (dragLabel != null || treeHangLabel != null)
    val hasRackButton = rack != null && hangLabel != null

    Column(
        modifier = modifier
            .widthIn(max = 420.dp)
            .background(ObsidianSlatePanel.copy(alpha = 0.92f), RoundedCornerShape(10.dp))
            .border(1.25.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .testTag("butchery_prompt_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ContentCut,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.height(18.dp),
            )
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = prompt.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = prompt.missingToolHint ?: prompt.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (prompt.missingToolHint != null) Color(0xFFEF4444) else MutedMist,
                    fontWeight = if (prompt.missingToolHint != null) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                )
            }

            prompt.primaryLabel?.let { prim ->
                val shortPrim = prim
                    .removeSuffix(" Corpse")
                    .removeSuffix(" corpse")
                Button(
                    onClick = {
                        when {
                            prompt.zombieCorpseId != null -> {
                                onCommand(GameCommand.DissectZombieCorpse(prompt.zombieCorpseId))
                            }
                            prompt.animalCorpseId != null -> {
                                if (prim.contains("Field Dress", ignoreCase = true)) {
                                    onCommand(GameCommand.FieldDressCorpse(prompt.animalCorpseId))
                                } else {
                                    onCommand(
                                        GameCommand.ButcherCorpse(
                                            corpseId = prompt.animalCorpseId,
                                            onRack = prompt.rackCoord != null,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                    enabled = prompt.primaryEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = ObsidianSlateDeep,
                        disabledContainerColor = SteelSurface,
                        disabledContentColor = MutedMist,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_butchery_primary"),
                ) {
                    Text(
                        text = shortPrim,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }

            prompt.secondaryLabel?.let { sec ->
                Button(
                    onClick = {
                        when {
                            prompt.zombieCorpseId != null -> {
                                onCommand(GameCommand.PulpNearbyCorpse)
                            }
                            prompt.animalCorpseId != null -> {
                                onCommand(
                                    GameCommand.ButcherCorpse(
                                        corpseId = prompt.animalCorpseId,
                                        onRack = prompt.rackCoord != null,
                                    ),
                                )
                            }
                        }
                    },
                    enabled = prompt.secondaryEnabled,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SteelSurface,
                        contentColor = CrispIvory,
                        disabledContainerColor = SteelSurface.copy(alpha = 0.5f),
                        disabledContentColor = MutedMist,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_butchery_secondary"),
                ) {
                    Text(
                        text = sec,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
        }

        if (prompt.progressFraction > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(ObsidianSlateDeep, RoundedCornerShape(2.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(prompt.progressFraction.coerceIn(0f, 1f))
                        .height(4.dp)
                        .background(accent, RoundedCornerShape(2.dp)),
                )
            }
        }

        if (hasRackButton || hasExtraAnimalRow) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (rack != null && hangLabel != null) {
                    Button(
                        onClick = {
                            onCommand(
                                GameCommand.InteractButcherRack(
                                    x = rack.x,
                                    y = rack.y,
                                    z = rack.z,
                                    hangNearest = !prompt.isRackHanging,
                                ),
                            )
                        },
                        enabled = prompt.hangOrUnhangEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidEmerald.copy(alpha = 0.28f),
                            contentColor = VoidEmerald,
                            disabledContainerColor = SteelSurface,
                            disabledContentColor = MutedMist,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_butcher_rack_hang"),
                    ) {
                        Text(hangLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                if (corpseId != null && dragLabel != null) {
                    Button(
                        onClick = { onCommand(GameCommand.ToggleDragCorpse(corpseId)) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (prompt.isDraggingThis) Color(0xFF0284C7) else SteelSurface,
                            contentColor = CrispIvory,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_butchery_drag"),
                    ) {
                        Text(dragLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
                if (corpseId != null && treeHangLabel != null) {
                    Button(
                        onClick = { onCommand(GameCommand.HangCorpseOnTree(corpseId)) },
                        enabled = prompt.treeHangEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidEmerald.copy(alpha = 0.28f),
                            contentColor = VoidEmerald,
                            disabledContainerColor = SteelSurface,
                            disabledContentColor = MutedMist,
                        ),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_butchery_tree_hang"),
                    ) {
                        Text(treeHangLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Bottom-docked contextual card for Campfire / Wood Stove water boiling and tallow rendering. */
@Composable
internal fun HeatBoilStationCard(
    prompt: HeatBoilPromptState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = when {
        prompt.canCollectOutput -> VoidEmerald
        prompt.activeRecipeKind == HeatBoilRecipeKind.RENDER_TALLOW -> SolarGold
        else -> Color(0xFF38BDF8)
    }

    Column(
        modifier = modifier
            .widthIn(max = 440.dp)
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.96f), RoundedCornerShape(10.dp))
            .border(1.5.dp, accent, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("heat_boil_station_card"),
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
                    text = "${prompt.blockName} · Boil & Render",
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

        if (prompt.canCollectOutput) {
            val rk = prompt.activeRecipeKind ?: HeatBoilRecipeKind.BOIL_WATER
            Button(
                onClick = {
                    onCommand(
                        GameCommand.InteractHeatStation(
                            x = prompt.x,
                            y = prompt.y,
                            z = prompt.z,
                            recipeKind = rk,
                            collect = true,
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidEmerald,
                    contentColor = ObsidianSlateDeep,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_heat_collect"),
            ) {
                Text(prompt.collectLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        } else if (prompt.activeRecipeKind == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        onCommand(
                            GameCommand.InteractHeatStation(
                                x = prompt.x,
                                y = prompt.y,
                                z = prompt.z,
                                recipeKind = HeatBoilRecipeKind.BOIL_WATER,
                                collect = false,
                            ),
                        )
                    },
                    enabled = prompt.canBoilWater,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF0284C7),
                        contentColor = CrispIvory,
                        disabledContainerColor = SteelSurface,
                        disabledContentColor = MutedMist,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_heat_boil_water"),
                ) {
                    Text(
                        text = if (prompt.availableMurkyCharges > 0) "Boil Water (${minOf(4, prompt.availableMurkyCharges)})" else "Boil Water",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Button(
                    onClick = {
                        onCommand(
                            GameCommand.InteractHeatStation(
                                x = prompt.x,
                                y = prompt.y,
                                z = prompt.z,
                                recipeKind = HeatBoilRecipeKind.RENDER_TALLOW,
                                collect = false,
                            ),
                        )
                    },
                    enabled = prompt.canRenderTallow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarGold,
                        contentColor = ObsidianSlateDeep,
                        disabledContainerColor = SteelSurface,
                        disabledContentColor = MutedMist,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("btn_heat_render_tallow"),
                ) {
                    Text(
                        text = "Render Oil (${prompt.availableTallowCount}/2)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
