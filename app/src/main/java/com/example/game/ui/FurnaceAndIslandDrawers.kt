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
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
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
internal fun IslandUpgradesContent(
    hud: HudSnapshot,
    slotArray: Array<InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ProgressionRegistry.islandUpgrades, key = { it.tier }) { up ->
            val unlocked = hud.islandTier >= up.tier
            val isNext = hud.islandTier + 1 == up.tier
            val canAfford = isNext && InventoryOps.canAfford(slotArray, up.costs)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(
                        1.5.dp,
                        when {
                            unlocked -> VoidEmerald
                            canAfford -> SolarGold
                            else -> SteelBorder
                        },
                        RoundedCornerShape(8.dp),
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(if (unlocked) VoidEmerald.copy(alpha = 0.2f) else SteelSurface, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (unlocked) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.island_cd_unlocked),
                            tint = VoidEmerald,
                        )
                    } else {
                        Text(
                            stringResource(R.string.island_tier_badge, up.tier),
                            style = MaterialTheme.typography.titleLarge,
                            color = SolarGold,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(up.name, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Text(up.description, style = MaterialTheme.typography.bodyMedium, color = MutedMist)
                    if (!unlocked) {
                        Text(
                            text = up.costs.joinToString("  ·  ") { c ->
                                "${InventoryOps.labelFor(c)} ${InventoryOps.countFor(slotArray, c)}/${c.count}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canAfford) SolarGold else MutedMist,
                        )
                    }
                }
                if (unlocked) {
                    Text(
                        stringResource(R.string.island_status_built),
                        style = MaterialTheme.typography.labelLarge,
                        color = VoidEmerald,
                    )
                } else {
                    Button(
                        onClick = { onCommand(GameCommand.UpgradeIsland(up.tier)) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.height(48.dp).testTag("upgrade_tier_${up.tier}"),
                    ) {
                        Text(
                            stringResource(if (isNext) R.string.island_action_upgrade else R.string.island_action_locked),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
