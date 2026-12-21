package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.BiomeKind
import com.example.game.core.BiomeRegistry
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

@Composable
internal fun FurnaceContent(
    hud: HudSnapshot,
    slotArray: Array<InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    val packFuel = InventoryOps.totalFuelCharges(slotArray)
    val totalAvailableFuel = hud.furnaceFuelCharges + packFuel
    val activeRecipe = hud.activeFurnaceRecipeId?.let { id ->
        ProgressionRegistry.furnaceRecipes.find { it.id == id }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Fuel status + active smelting progress
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.dp, if (activeRecipe != null) SolarGold.copy(alpha = 0.7f) else SteelBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.furnace_fuel_status, hud.furnaceFuelCharges, packFuel),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (totalAvailableFuel > 0) SolarGold else CrimsonHeart,
                )
                if (activeRecipe != null) {
                    Text(
                        text = stringResource(
                            R.string.furnace_smelting_label,
                            ItemRegistry.nameOf(activeRecipe.outputItemId).uppercase(),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (activeRecipe != null) {
                LinearProgressIndicator(
                    progress = { hud.furnaceProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = SolarGold,
                    trackColor = SteelSurface,
                )
            }
            Text(
                text = stringResource(R.string.furnace_fuel_legend),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        }

        // Smelting & cooking list
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(ProgressionRegistry.furnaceRecipes, key = { it.id }) { recipe ->
                val have = InventoryOps.countOf(slotArray, recipe.inputItemId)
                val busy = activeRecipe != null
                val canStart = !busy && have >= 1 && totalAvailableFuel > 0
                val isCurrent = activeRecipe?.id == recipe.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                        .border(
                            1.dp,
                            when {
                                isCurrent -> SolarGold
                                canStart -> VoidEmerald.copy(alpha = 0.65f)
                                else -> SteelBorder
                            },
                            RoundedCornerShape(6.dp),
                        )
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PixelItemIcon(recipe.outputItemId, Modifier.size(34.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ItemRegistry.nameOf(recipe.outputItemId),
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispIvory,
                        )
                        Text(
                            text = stringResource(
                                R.string.furnace_recipe_cost,
                                ItemRegistry.nameOf(recipe.inputItemId),
                                have,
                                recipe.xpReward,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canStart) VoidEmerald else MutedMist,
                        )
                    }
                    Button(
                        onClick = { onCommand(GameCommand.StartSmelt(recipe.id)) },
                        enabled = canStart,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold,
                            contentColor = ObsidianSlateDeep,
                            disabledContainerColor = SteelSurface,
                            disabledContentColor = MutedMist,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("smelt_${recipe.id}"),
                    ) {
                        val actionLabel = when {
                            isCurrent -> stringResource(R.string.furnace_action_busy)
                            recipe.id.startsWith("cook_") -> stringResource(R.string.furnace_action_cook)
                            else -> stringResource(R.string.furnace_action_smelt)
                        }
                        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
internal fun BiomeAtlasContent(
    hud: HudSnapshot,
) {
    val discovered = hud.discoveredBiomeCount
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.5.dp, VoidEmerald.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Public, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.biome_atlas_progress, discovered, BiomeRegistry.TOTAL_BIOMES),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                        modifier = Modifier.testTag("biome_atlas_progress"),
                    )
                }
                Text(
                    text = stringResource(R.string.biome_atlas_deployed_total, hud.placedBiomeCounts.values.sum()),
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarGold,
                )
            }
            Text(
                text = stringResource(R.string.biome_atlas_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MutedMist,
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("biome_atlas_list"),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(BiomeKind.entries, key = { it.name }) { biome ->
                val isDiscovered = BiomeRegistry.isDiscovered(hud.discoveredBiomesMask, biome)
                val deployedCount = hud.placedBiomeCounts[biome] ?: 0
                val accent = Color(biome.accentHex)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                        .border(
                            1.5.dp,
                            if (isDiscovered) accent else SteelBorder,
                            RoundedCornerShape(8.dp),
                        )
                        .testTag("biome_atlas_card_${biome.name}")
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(
                                if (isDiscovered) accent.copy(alpha = 0.16f) else SteelSurface,
                                RoundedCornerShape(8.dp),
                            )
                            .border(
                                1.dp,
                                if (isDiscovered) accent.copy(alpha = 0.6f) else SteelBorder,
                                RoundedCornerShape(8.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        PixelItemIcon(biome.seedItemId, Modifier.size(34.dp))
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = biome.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isDiscovered) accent else CrispIvory,
                            )
                            Text(
                                text = biome.sizeClass.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianSlateDeep,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(if (biome.width >= 11) SolarGold else SteelBorder, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                        Text(
                            text = biome.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedMist,
                        )
                        Text(
                            text = stringResource(
                                R.string.biome_atlas_card_meta,
                                biome.width,
                                biome.totalHeight,
                                biome.width,
                                biome.heightAbove,
                                biome.depthBelow,
                                biome.minPhase + 1,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispIvory.copy(alpha = 0.85f),
                        )
                        if (biome.animalSynergies.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.biome_atlas_animals,
                                    biome.animalSynergies.joinToString(", ") { it.displayName },
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = VoidEmerald,
                            )
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (isDiscovered) R.string.biome_status_discovered else R.string.biome_status_uncharted,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isDiscovered) ObsidianSlateDeep else MutedMist,
                            modifier = Modifier
                                .background(
                                    if (isDiscovered) VoidEmerald else SteelSurface,
                                    RoundedCornerShape(4.dp),
                                )
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                        )
                        Text(
                            text = stringResource(R.string.biome_atlas_deployed_count, deployedCount),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (deployedCount > 0) SolarGold else MutedMist,
                        )
                    }
                }
            }
        }
    }
}
