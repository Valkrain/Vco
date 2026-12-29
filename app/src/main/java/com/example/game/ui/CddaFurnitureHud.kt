package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.BlueprintPlacementHudState
import com.example.game.core.CddaFurnitureCatalog
import com.example.game.core.FurnitureBlueprint
import com.example.game.core.FurnitureCategory
import com.example.game.core.FurnitureToolQuality
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.core.TargetedFurnitureHudState
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

private val BlueprintCyan = Color(0xFF38BDF8)

@Composable
internal fun CddaBlueprintPlacementBanner(
    placement: BlueprintPlacementHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColor = if (placement.valid) VoidEmerald else CrimsonHeart
    Row(
        modifier = modifier
            .widthIn(max = 520.dp)
            .background(ObsidianSlatePanel.copy(alpha = 0.95f), RoundedCornerShape(10.dp))
            .border(1.5.dp, if (placement.valid) BlueprintCyan else CrimsonHeart, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("blueprint_placement_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = placement.name,
                style = MaterialTheme.typography.labelLarge,
                color = CrispIvory,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (placement.valid) {
                    stringResource(R.string.bp_banner_ready, placement.facingLabel)
                } else {
                    placement.invalidReason.ifBlank { placement.facingLabel }
                },
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            modifier = Modifier
                .height(48.dp)
                .widthIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SteelSurface)
                .border(1.dp, BlueprintCyan.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                .clickable { onCommand(GameCommand.RotateBlueprintPlacement) }
                .padding(horizontal = 10.dp)
                .testTag("btn_bp_rotate"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.bp_cd_rotate),
                tint = BlueprintCyan,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.bp_banner_rotate),
                style = MaterialTheme.typography.labelSmall,
                color = CrispIvory,
                fontWeight = FontWeight.Bold,
            )
        }
        Button(
            onClick = { onCommand(GameCommand.PlaceGhostBlueprint) },
            enabled = placement.valid,
            colors = ButtonDefaults.buttonColors(
                containerColor = VoidEmerald,
                contentColor = ObsidianSlateDeep,
                disabledContainerColor = SteelSurface,
                disabledContentColor = MutedMist,
            ),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .height(48.dp)
                .widthIn(min = 48.dp)
                .testTag("btn_bp_place"),
        ) {
            Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(4.dp))
            Text(
                text = stringResource(R.string.bp_banner_place),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(SteelSurface)
                .border(1.dp, CrimsonHeart.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                .clickable { onCommand(GameCommand.ExitBlueprintPlacement) }
                .testTag("btn_bp_exit"),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = stringResource(R.string.bp_cd_exit),
                tint = CrimsonHeart,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun CddaTargetedFurnitureStrip(
    target: TargetedFurnitureHudState,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.testTag("targeted_furniture_strip"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (target.isGhost) {
            TargetedActionPill(
                label = stringResource(R.string.furniture_ghost_clear),
                icon = Icons.Rounded.DeleteOutline,
                accent = CrimsonHeart,
                tag = "btn_ghost_clear",
                onClick = { onCommand(GameCommand.ClearGhostBlueprint(target.x, target.y, target.z)) },
            )
        } else {
            if (target.isDoor) {
                TargetedActionPill(
                    label = stringResource(
                        if (target.isDoorLatched) R.string.furniture_unlatch else R.string.furniture_latch,
                    ),
                    icon = if (target.isDoorLatched) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    accent = if (target.isDoorLatched) SolarGold else BlueprintCyan,
                    tag = "btn_door_latch",
                    onClick = { onCommand(GameCommand.ToggleDoorLatch(target.x, target.y, target.z)) },
                )
            }
            if (target.canGrab) {
                val grabLabel = when {
                    target.isGrabbed -> stringResource(R.string.furniture_release)
                    target.grabBlockedReason.isNotBlank() -> target.grabBlockedReason
                    else -> stringResource(R.string.furniture_grab_weight, target.grabWeightKg.toInt().coerceAtLeast(1))
                }
                val grabAccent = when {
                    target.isGrabbed -> SolarGold
                    target.grabBlockedReason.isNotBlank() -> CrimsonHeart
                    else -> VoidEmerald
                }
                TargetedActionPill(
                    label = grabLabel,
                    icon = Icons.Rounded.OpenWith,
                    accent = grabAccent,
                    tag = "btn_grab_furniture",
                    onClick = { onCommand(GameCommand.ToggleGrabFurniture(target.x, target.y, target.z)) },
                )
            } else if (target.canDrag) {
                TargetedActionPill(
                    label = stringResource(R.string.furniture_drag),
                    icon = Icons.Rounded.OpenWith,
                    accent = VoidEmerald,
                    tag = "btn_furniture_drag",
                    onClick = { onCommand(GameCommand.DragFurniture(target.x, target.y, target.z)) },
                )
            }
            if (target.canDeconstruct) {
                val dismantleLabel = when {
                    !target.hasDeconstructTool && target.deconstructBlockedReason.isNotBlank() ->
                        target.deconstructBlockedReason
                    target.deconstructDurationLabel.isNotBlank() ->
                        stringResource(R.string.furniture_dismantle_timed, target.deconstructDurationLabel)
                    else ->
                        stringResource(R.string.furniture_dismantle)
                }
                TargetedActionPill(
                    label = dismantleLabel,
                    icon = Icons.Rounded.Construction,
                    accent = if (target.hasDeconstructTool) SolarGold else CrimsonHeart,
                    tag = "btn_furniture_deconstruct",
                    onClick = { onCommand(GameCommand.DeconstructFurniture(target.x, target.y, target.z)) },
                )
            }
        }
    }
}

@Composable
private fun TargetedActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(ObsidianSlatePanel.copy(alpha = 0.94f))
            .border(1.5.dp, accent, RoundedCornerShape(24.dp))
            .semantics { contentDescription = label }
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = CrispIvory,
            fontWeight = FontWeight.Bold,
        )
    }
}

internal fun LazyListScope.cddaFurnitureBuildSection(
    hud: HudSnapshot,
    slotArray: Array<InventorySlot>,
    selectedCategory: FurnitureCategory?,
    onSelectCategory: (FurnitureCategory?) -> Unit,
    onSelectBlueprint: (FurnitureBlueprint) -> Unit,
) {
    item(key = "bp_header_bonuses") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                .border(1.dp, BlueprintCyan.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(8.dp)
                .testTag("cdda_build_station_card"),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.cdda_build_header),
                    style = MaterialTheme.typography.labelMedium,
                    color = BlueprintCyan,
                    fontWeight = FontWeight.Bold,
                )
                if (hud.placedGhostCount > 0) {
                    Text(
                        text = stringResource(R.string.cdda_build_ghost_count, hud.placedGhostCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(BlueprintCyan, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("cdda_placed_ghost_badge"),
                    )
                }
            }
            Text(
                text = stringResource(R.string.cdda_build_pool_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
            val fabLvl = hud.skills.firstOrNull { it.id == com.example.game.core.SkillId.FABRICATION }?.level ?: 0
            val survLvl = hud.skills.firstOrNull { it.id == com.example.game.core.SkillId.SURVIVAL }?.level ?: 0
            val bonusBadges = hud.stationBonuses.summaryBadges(fabricationLevel = fabLvl, survivalLevel = survLvl)
            if (bonusBadges.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("cdda_station_bonuses_row"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    bonusBadges.forEach { badge ->
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = VoidEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(VoidEmerald.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                .border(1.dp, VoidEmerald.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }

    item(key = "bp_category_filters") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("cdda_bp_category_row"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FurnitureCategoryChip(
                label = stringResource(R.string.cdda_build_cat_all),
                active = selectedCategory == null,
                tag = "btn_bp_cat_all",
                onClick = { onSelectCategory(null) },
            )
            FurnitureCategory.entries.forEach { cat ->
                FurnitureCategoryChip(
                    label = cat.label,
                    active = selectedCategory == cat,
                    tag = "btn_bp_cat_${cat.name.lowercase()}",
                    onClick = { onSelectCategory(cat) },
                )
            }
        }
    }

    val filtered = if (selectedCategory == null) {
        CddaFurnitureCatalog.BLUEPRINTS
    } else {
        CddaFurnitureCatalog.BLUEPRINTS.filter { it.category == selectedCategory }
    }

    items(filtered, key = { "bp_${it.id}" }) { bp ->
        val hasMats = CddaFurnitureCatalog.canAffordWithNearbyHud(slotArray, hud.nearbyGroundDrops, bp.ingredients)
        val hasTool = CddaFurnitureCatalog.hasToolQualityWithNearbyHud(slotArray, hud.nearbyGroundDrops, bp.toolQuality)
        val readyNow = hasMats && hasTool
        val accent = Color(bp.accentHex)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                .border(
                    1.dp,
                    if (readyNow) VoidEmerald.copy(alpha = 0.7f) else SteelBorder,
                    RoundedCornerShape(6.dp),
                )
                .padding(8.dp)
                .testTag("bp_card_${bp.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PixelItemIcon(bp.blockId.toInt() and 0xFF, Modifier.size(34.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = bp.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = stringResource(R.string.cdda_build_duration_badge, bp.buildSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = BlueprintCyan,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(if (bp.isMovable) R.string.cdda_build_movable else R.string.cdda_build_fixed),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (bp.isMovable) VoidEmerald else MutedMist,
                    )
                }
                Text(
                    text = bp.utilityTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = bp.ingredients.joinToString("  ") { ing ->
                        val have = CddaFurnitureCatalog.countItemWithNearbyHud(slotArray, hud.nearbyGroundDrops, ing.itemId)
                        "${ItemRegistry.nameOf(ing.itemId)} $have/${ing.count}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasMats) VoidEmerald else MutedMist,
                )
                if (bp.toolQuality != FurnitureToolQuality.NONE) {
                    Text(
                        text = stringResource(
                            if (hasTool) R.string.cdda_build_tool_ready else R.string.cdda_build_tool_missing,
                            bp.toolQuality.label,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasTool) VoidEmerald else SolarGold,
                    )
                }
            }
            Button(
                onClick = { onSelectBlueprint(bp) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (readyNow) BlueprintCyan else SteelSurface,
                    contentColor = if (readyNow) ObsidianSlateDeep else CrispIvory,
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .widthIn(min = 48.dp)
                    .testTag("btn_place_bp_${bp.id}"),
            ) {
                Text(
                    text = stringResource(R.string.cdda_build_place_btn),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    item(key = "bp_recipes_divider") {
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.cdda_build_recipes_header),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun FurnitureCategoryChip(
    label: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .widthIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) BlueprintCyan.copy(alpha = 0.24f) else SteelSurface)
            .border(1.dp, if (active) BlueprintCyan else SteelBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) BlueprintCyan else CrispIvory,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
        )
    }
}
