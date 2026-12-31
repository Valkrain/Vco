package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Hardware
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.ActiveMetalworkHud
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaMetalworkSystem
import com.example.game.core.GameCommand
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.MetalworkStationKind
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

/**
 * Cel-shaded contextual dialog for placed Homestead Metalwork stations:
 * Charcoal Kiln, Makeshift Forge, and Iron Anvil.
 */
@Composable
internal fun MetalworkStationDialog(
    state: ActiveMetalworkHud,
    slots: List<InventorySlot>,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val slotArray = remember(slots) { slots.toTypedArray() }
    val accent = Color(state.kind.accentHex)
    val stationIcon = when (state.kind) {
        MetalworkStationKind.CHARCOAL_KILN -> Icons.Rounded.LocalFireDepartment
        MetalworkStationKind.MAKESHIFT_FORGE -> Icons.Rounded.LocalFireDepartment
        MetalworkStationKind.IRON_ANVIL -> Icons.Rounded.Hardware
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep.copy(alpha = 0.62f))
            .clickable(enabled = true) { onCommand(GameCommand.CloseMetalwork) }
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 440.dp)
                .heightIn(max = 520.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(ObsidianSlatePanel)
                .border(2.dp, accent, RoundedCornerShape(12.dp))
                .clickable(enabled = false) {}
                .padding(14.dp)
                .testTag("metalwork_station_dialog"),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = stationIcon,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp),
                    )
                    Column {
                        Text(
                            text = state.kind.label.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispIvory,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${state.x}, ${state.y}, ${state.z}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedMist,
                        )
                    }
                }
                IconButton(
                    onClick = { onCommand(GameCommand.CloseMetalwork) },
                    modifier = Modifier
                        .testTag("btn_metalwork_close")
                        .minimumInteractiveComponentSize(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.metalwork_close),
                        tint = CrispIvory,
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.kind == MetalworkStationKind.CHARCOAL_KILN) {
                    KilnSection(state = state, onCommand = onCommand)
                } else {
                    ForgeAndAnvilSection(
                        state = state,
                        slotArray = slotArray,
                        onCommand = onCommand,
                    )
                }
            }
        }
    }
}

@Composable
private fun KilnSection(
    state: ActiveMetalworkHud,
    onCommand: (GameCommand) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(
                    R.string.metalwork_kiln_logs,
                    state.activeWoodLogs,
                    CddaMetalworkSystem.MAX_KILN_LOGS,
                ),
                style = MaterialTheme.typography.labelLarge,
                color = CrispIvory,
            )
            Text(
                text = stringResource(R.string.metalwork_kiln_ready, state.readyCharcoal),
                style = MaterialTheme.typography.labelLarge,
                color = SolarGold,
            )
        }
        if (state.activeWoodLogs > 0) {
            val pct = (state.cookProgressRatio * 100f).roundToInt().coerceIn(0, 100)
            Text(
                text = stringResource(R.string.metalwork_kiln_progress, pct),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFB923C),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ObsidianSlatePanel),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(state.cookProgressRatio.coerceIn(0f, 1f))
                        .background(SolarGold, RoundedCornerShape(4.dp)),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = { onCommand(GameCommand.LoadKilnLog(state.x, state.y, state.z)) },
                enabled = state.woodLogsInInventory > 0 && state.activeWoodLogs < CddaMetalworkSystem.MAX_KILN_LOGS,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFB923C),
                    contentColor = ObsidianSlateDeep,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_kiln_load_log"),
            ) {
                Text(
                    text = stringResource(R.string.metalwork_kiln_load_log, state.woodLogsInInventory),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            OutlinedButton(
                onClick = { onCommand(GameCommand.CollectKilnCharcoal(state.x, state.y, state.z)) },
                enabled = state.readyCharcoal > 0,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_kiln_collect"),
            ) {
                Text(
                    text = stringResource(R.string.metalwork_kiln_collect, state.readyCharcoal),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.readyCharcoal > 0) VoidEmerald else MutedMist,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun ForgeAndAnvilSection(
    state: ActiveMetalworkHud,
    slotArray: Array<InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    // Nearby station status pills
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusChip(
            text = stringResource(if (state.nearbyHasForge) R.string.metalwork_status_forge_ok else R.string.metalwork_status_forge_missing),
            accent = if (state.nearbyHasForge) VoidEmerald else CrimsonHeart,
            modifier = Modifier.weight(1f),
        )
        StatusChip(
            text = stringResource(if (state.nearbyHasAnvil) R.string.metalwork_status_anvil_ok else R.string.metalwork_status_anvil_missing),
            accent = if (state.nearbyHasAnvil) VoidEmerald else MutedMist,
            modifier = Modifier.weight(1f),
        )
        StatusChip(
            text = stringResource(R.string.metalwork_status_charcoal, state.charcoalInInventory),
            accent = if (state.charcoalInInventory > 0) SolarGold else CrimsonHeart,
            modifier = Modifier.weight(1f),
        )
    }

    Text(
        text = stringResource(R.string.metalwork_recipes_header),
        style = MaterialTheme.typography.labelLarge,
        color = SolarGold,
        fontWeight = FontWeight.Bold,
    )

    CddaMetalworkSystem.FORGE_RECIPES.forEach { recipe ->
        val hasStation = state.nearbyHasForge && (!recipe.requiresAnvil || state.nearbyHasAnvil)
        val hasCharcoal = state.charcoalInInventory >= recipe.charcoalCost
        val hasIngredients = recipe.ingredients.all { InventoryOps.countOf(slotArray, it.itemId) >= it.count }
        val canCraft = hasStation && hasCharcoal && hasIngredients

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(
                    1.dp,
                    if (canCraft) VoidEmerald.copy(alpha = 0.6f) else SteelBorder,
                    RoundedCornerShape(8.dp),
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = recipe.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val ingSummary = recipe.ingredients.joinToString(" · ") {
                    "${ItemRegistry.nameOf(it.itemId)} ×${it.count}"
                }
                Text(
                    text = ingSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.metalwork_recipe_cost,
                        recipe.charcoalCost,
                        if (recipe.requiresAnvil) stringResource(R.string.metalwork_recipe_needs_anvil) else "",
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasStation && hasCharcoal) SolarGold else CrimsonHeart,
                )
            }
            Button(
                onClick = {
                    onCommand(
                        GameCommand.CraftForgeRecipe(
                            x = state.x,
                            y = state.y,
                            z = state.z,
                            recipeId = recipe.id,
                        ),
                    )
                },
                enabled = canCraft,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidEmerald,
                    contentColor = ObsidianSlateDeep,
                ),
                modifier = Modifier
                    .defaultMinSize(minWidth = 76.dp, minHeight = 48.dp)
                    .testTag("btn_forge_recipe_${recipe.id}"),
            ) {
                Text(
                    text = stringResource(R.string.metalwork_btn_forge),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (state.kind == MetalworkStationKind.IRON_ANVIL || state.nearbyHasAnvil) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.metalwork_reinforce_header),
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFF38BDF8),
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = stringResource(R.string.metalwork_reinforce_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )
        val hasPlateAndCoal = InventoryOps.countOf(slotArray, ItemId.STEEL_ARMOR_PLATE) >= 1 &&
            state.charcoalInInventory >= 1 &&
            state.nearbyHasAnvil
        val eligibleSlots = remember(slotArray) {
            slotArray.indices.filter { idx ->
                val s = slotArray[idx]
                !s.isEmpty && CddaClothingAndArmor.isGarment(s.itemId) && !CddaClothingAndArmor.isReinforced(s)
            }
        }
        if (eligibleSlots.isEmpty()) {
            Text(
                text = stringResource(R.string.metalwork_reinforce_empty),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        } else {
            eligibleSlots.take(6).forEach { slotIdx ->
                val garment = slotArray[slotIdx]
                val isFilthy = CddaClothingAndArmor.isFilthy(garment)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                        .border(1.dp, (if (isFilthy) FilthyBrown else Color(0xFF38BDF8)).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (isFilthy) FilthyBrown else Color(0xFF38BDF8),
                        modifier = Modifier.size(18.dp),
                    )
                    val rawName = ItemRegistry.nameOf(garment.itemId)
                    Text(
                        text = if (isFilthy) stringResource(R.string.item_name_filthy, rawName) else rawName,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isFilthy) FilthyBrown else CrispIvory,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Button(
                        onClick = {
                            onCommand(
                                GameCommand.ReinforceAtAnvil(
                                    x = state.x,
                                    y = state.y,
                                    z = state.z,
                                    slotIndex = slotIdx,
                                ),
                            )
                        },
                        enabled = hasPlateAndCoal,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8),
                            contentColor = ObsidianSlateDeep,
                        ),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 84.dp, minHeight = 48.dp)
                            .testTag("btn_anvil_reinforce_$slotIdx"),
                    ) {
                        Text(
                            text = stringResource(R.string.metalwork_btn_reinforce),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
