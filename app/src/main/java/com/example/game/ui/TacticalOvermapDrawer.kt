package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.NearbyMobEntry
import com.example.game.core.OvermapBlueprint
import com.example.game.core.OvermapFilterMode
import com.example.game.core.OvermapPinPreset
import com.example.game.core.OvermapSectorKey
import com.example.game.core.OvermapSpecialKind
import com.example.game.core.OvermapTile
import com.example.game.core.OvermapVisibility
import com.example.game.core.OvermapZTier
import com.example.game.core.TimeFreezeState
import com.example.game.core.UrbanDistrict
import com.example.game.core.VicinityEntry
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald

private const val GRID_COLS = 9
private const val GRID_ROWS = 7

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TacticalOvermapDrawer(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val overmap = hud.overmap
    val tac = hud.tacticalHud
    var activeTab by remember { mutableStateOf("MAP") }
    var activeTier by remember { mutableStateOf(overmap.currentZTier) }
    var filterMode by remember { mutableStateOf(OvermapFilterMode.ALL) }
    var centerOmX by remember { mutableIntStateOf(overmap.currentOmX) }
    var centerOmZ by remember { mutableIntStateOf(overmap.currentOmZ) }
    var selectedOmX by remember { mutableIntStateOf(overmap.currentOmX) }
    var selectedOmZ by remember { mutableIntStateOf(overmap.currentOmZ) }

    val existingNote = overmap.notes.find {
        it.omX == selectedOmX && it.omZ == selectedOmZ && it.zTier == activeTier
    }
    var noteDraft by remember(selectedOmX, selectedOmZ, activeTier, existingNote?.label) {
        mutableStateOf(existingNote?.label.orEmpty())
    }

    LaunchedEffect(overmap.currentOmX, overmap.currentOmZ) {
        // Keep viewport centered only if player hasn't panned away far
        if (kotlin.math.abs(centerOmX - overmap.currentOmX) > 24 ||
            kotlin.math.abs(centerOmZ - overmap.currentOmZ) > 24
        ) {
            centerOmX = overmap.currentOmX
            centerOmZ = overmap.currentOmZ
        }
    }

    val totalVicinityCount = tac.vicinityEntries.size + tac.nearbyMobs.size

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tactical_overmap_drawer"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Top-level Map / Vicinity tabs (48.dp touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val mapSelected = activeTab == "MAP"
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (mapSelected) Color(0xFF38BDF8).copy(alpha = 0.22f) else ObsidianSlateDeep)
                    .border(
                        if (mapSelected) 1.5.dp else 1.dp,
                        if (mapSelected) Color(0xFF38BDF8) else SteelBorder,
                        RoundedCornerShape(8.dp),
                    )
                    .testTag("tab_overmap_map")
                    .clickable { activeTab = "MAP" }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Rounded.Explore,
                    contentDescription = null,
                    tint = if (mapSelected) Color(0xFF38BDF8) else MutedMist,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.overmap_tab_map),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (mapSelected) Color(0xFF38BDF8) else CrispIvory,
                    fontWeight = if (mapSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
            val vicSelected = activeTab == "VICINITY"
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (vicSelected) SolarGold.copy(alpha = 0.22f) else ObsidianSlateDeep)
                    .border(
                        if (vicSelected) 1.5.dp else 1.dp,
                        if (vicSelected) SolarGold else SteelBorder,
                        RoundedCornerShape(8.dp),
                    )
                    .testTag("tab_overmap_vicinity")
                    .clickable { activeTab = "VICINITY" }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    Icons.Rounded.Inventory2,
                    contentDescription = null,
                    tint = if (vicSelected) SolarGold else MutedMist,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.overmap_tab_vicinity, totalVicinityCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (vicSelected) SolarGold else CrispIvory,
                    fontWeight = if (vicSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (activeTab == "VICINITY") {
            OvermapVicinityTabBody(
                items = tac.vicinityEntries,
                mobs = tac.nearbyMobs,
                onCommand = onCommand,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
            return@Column
        }

        // Header strip: current sector, explored counts, Center button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(
                        R.string.overmap_sector_coords,
                        overmap.currentOmX,
                        overmap.currentOmZ,
                        overmap.currentZTier.label,
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("overmap_player_coords"),
                )
                Text(
                    text = stringResource(
                        R.string.overmap_explored_counts,
                        overmap.visitedSurfaceCount,
                        overmap.visitedSubsurfaceCount,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(ObsidianSlatePanel)
                    .border(1.dp, VoidEmerald.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
                    .testTag("btn_overmap_center")
                    .clickable {
                        activeTier = overmap.currentZTier
                        centerOmX = overmap.currentOmX
                        centerOmZ = overmap.currentOmZ
                        selectedOmX = overmap.currentOmX
                        selectedOmZ = overmap.currentOmZ
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        Icons.Rounded.MyLocation,
                        contentDescription = stringResource(R.string.overmap_cd_center),
                        tint = VoidEmerald,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.overmap_btn_center),
                        style = MaterialTheme.typography.labelMedium,
                        color = CrispIvory,
                    )
                }
            }
        }

        // Z-Tier Selector Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OvermapZTier.entries.forEach { tier ->
                val selected = activeTier == tier
                val tierLabelRes = when (tier) {
                    OvermapZTier.SURFACE -> R.string.overmap_tier_surface
                    OvermapZTier.SHALLOW_SUB -> R.string.overmap_tier_shallow
                    OvermapZTier.DEEP_SUB -> R.string.overmap_tier_deep
                }
                val accent = when (tier) {
                    OvermapZTier.SURFACE -> VoidEmerald
                    OvermapZTier.SHALLOW_SUB -> SolarGold
                    OvermapZTier.DEEP_SUB -> Color(0xFF38BDF8)
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.22f) else ObsidianSlateDeep)
                        .border(1.5.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
                        .testTag("btn_overmap_tier_${tier.layerIndex}")
                        .clickable { activeTier = tier }
                        .padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(tierLabelRes),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) CrispIvory else MutedMist,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        // Filter Mode Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OvermapFilterMode.entries.forEach { mode ->
                val selected = filterMode == mode
                val labelRes = when (mode) {
                    OvermapFilterMode.ALL -> R.string.overmap_filter_all
                    OvermapFilterMode.VISITED -> R.string.overmap_filter_visited
                    OvermapFilterMode.CLEARED -> R.string.overmap_filter_cleared
                    OvermapFilterMode.NOTES -> R.string.overmap_filter_notes
                }
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) SolarGold.copy(alpha = 0.22f) else ObsidianSlateDeep)
                        .border(1.dp, if (selected) SolarGold else SteelBorder, RoundedCornerShape(8.dp))
                        .testTag("btn_overmap_filter_${mode.name.lowercase()}")
                        .clickable { filterMode = mode }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) SolarGold else MutedMist,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            val wideLayout = maxWidth >= 520.dp
            if (wideLayout) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OvermapGridSection(
                        hud = hud,
                        activeTier = activeTier,
                        filterMode = filterMode,
                        centerOmX = centerOmX,
                        centerOmZ = centerOmZ,
                        selectedOmX = selectedOmX,
                        selectedOmZ = selectedOmZ,
                        onPan = { dx, dz ->
                            centerOmX += dx
                            centerOmZ += dz
                        },
                        onSelectTile = { ox, oz ->
                            selectedOmX = ox
                            selectedOmZ = oz
                        },
                        modifier = Modifier
                            .weight(1.25f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    )
                    OvermapInspectorSection(
                        hud = hud,
                        activeTier = activeTier,
                        selectedOmX = selectedOmX,
                        selectedOmZ = selectedOmZ,
                        noteDraft = noteDraft,
                        onNoteDraftChange = { if (it.length <= 32) noteDraft = it },
                        onCommand = onCommand,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState()),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OvermapGridSection(
                        hud = hud,
                        activeTier = activeTier,
                        filterMode = filterMode,
                        centerOmX = centerOmX,
                        centerOmZ = centerOmZ,
                        selectedOmX = selectedOmX,
                        selectedOmZ = selectedOmZ,
                        onPan = { dx, dz ->
                            centerOmX += dx
                            centerOmZ += dz
                        },
                        onSelectTile = { ox, oz ->
                            selectedOmX = ox
                            selectedOmZ = oz
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OvermapInspectorSection(
                        hud = hud,
                        activeTier = activeTier,
                        selectedOmX = selectedOmX,
                        selectedOmZ = selectedOmZ,
                        noteDraft = noteDraft,
                        onNoteDraftChange = { if (it.length <= 32) noteDraft = it },
                        onCommand = onCommand,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OvermapEnvironmentStrip(hud: HudSnapshot) {
    val w = hud.weather
    val tac = hud.tacticalHud
    val (pillRes, pillBg, pillFg) = when (hud.timeFreezeState) {
        TimeFreezeState.FROZEN -> Triple(R.string.hud_time_frozen, Color(0xFF0C4A6E), Color(0xFFBAE6FD))
        TimeFreezeState.WAIT -> Triple(R.string.hud_time_wait, SolarGold, ObsidianSlateDeep)
        TimeFreezeState.AIR -> Triple(R.string.hud_time_air, ArcaneAmethyst, CrispIvory)
        TimeFreezeState.ACTION -> Triple(R.string.hud_time_action, VoidEmerald, ObsidianSlateDeep)
        TimeFreezeState.FLOW, TimeFreezeState.NONE -> Triple(R.string.hud_time_flow, VoidEmerald, ObsidianSlateDeep)
    }
    val weatherAccent = Color(w.weather.accentHex)
    val microTag = when {
        w.nearHeatSource -> stringResource(R.string.hud_weather_tag_fire)
        w.isUnderground -> stringResource(R.string.hud_weather_tag_sub)
        w.isSheltered -> stringResource(R.string.hud_weather_tag_shelter)
        else -> ""
    }
    val weatherText = if (microTag.isNotEmpty()) {
        stringResource(R.string.hud_weather_pill_tag, w.season.shortLabel, w.weather.shortLabel, w.feelsLikeTempC, microTag)
    } else {
        stringResource(R.string.hud_weather_pill, w.season.shortLabel, w.weather.shortLabel, w.feelsLikeTempC)
    }

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("overmap_env_strip"),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier
                .background(pillBg, RoundedCornerShape(4.dp))
                .border(1.dp, if (hud.timeFreezeState == TimeFreezeState.FROZEN) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("hud_time_scale_pill"),
        ) {
            Icon(
                Icons.Rounded.HourglassTop,
                contentDescription = stringResource(R.string.hud_cd_time_scale),
                tint = pillFg,
                modifier = Modifier.size(11.dp),
            )
            Text(
                text = stringResource(pillRes, hud.timeScale),
                style = MaterialTheme.typography.labelSmall,
                color = pillFg,
                maxLines = 1,
                softWrap = false,
            )
        }
        Text(
            text = weatherText,
            style = MaterialTheme.typography.labelSmall,
            color = weatherAccent,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .background(ObsidianSlatePanel, RoundedCornerShape(4.dp))
                .border(1.dp, weatherAccent.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("hud_weather_pill"),
        )
        Text(
            text = "${w.windDirectionLabel} ${w.windSpeedKmh} km/h",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFBAE6FD),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .background(ObsidianSlatePanel, RoundedCornerShape(4.dp))
                .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("hud_wind_pill"),
        )
        if (tac.nearbyWildCount > 0) {
            Text(
                text = stringResource(R.string.hud_wild_nearby_pill, tac.nearbyWildCount),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFA3E635),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(ObsidianSlatePanel, RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF84CC16).copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("hud_wild_nearby_pill"),
            )
        }
        if (hud.animalCount > 0) {
            Text(
                text = "ANIMALS ×${hud.animalCount}",
                style = MaterialTheme.typography.labelSmall,
                color = VoidEmerald,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(ObsidianSlatePanel, RoundedCornerShape(4.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("hud_animal_count_pill"),
            )
        }
        if (hud.nearMinifridgePowered) {
            Text(
                text = stringResource(R.string.overmap_env_cold_storage),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .background(ObsidianSlatePanel, RoundedCornerShape(4.dp))
                    .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("hud_minifridge_cooling_badge"),
            )
        }
    }
}

@Composable
private fun OvermapVicinityTabBody(
    items: List<VicinityEntry>,
    mobs: List<NearbyMobEntry>,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val takeableCount = remember(items) { items.count { it.canTake } }
    BoxWithConstraints(modifier = modifier.testTag("overmap_vicinity_tab_body")) {
        val wideLayout = maxWidth >= 560.dp
        if (wideLayout) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                VicinityItemsColumn(
                    items = items,
                    takeableCount = takeableCount,
                    onCommand = onCommand,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                VicinityMobsColumn(
                    mobs = mobs,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("overmap_vicinity_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item(key = "hdr_items") {
                    Text(
                        text = stringResource(R.string.vicinity_items_header, items.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = SolarGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (takeableCount > 0) {
                    item(key = "btn_take_all") {
                        Button(
                            onClick = { onCommand(GameCommand.PickupAllGroundDrops) },
                            colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_vicinity_take_all"),
                        ) {
                            Text(
                                text = stringResource(R.string.vicinity_take_all, takeableCount),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                if (items.isEmpty()) {
                    item(key = "empty_items") {
                        VicinityEmptyCard(
                            title = stringResource(R.string.vicinity_empty_title),
                            body = stringResource(R.string.vicinity_empty_body),
                        )
                    }
                } else {
                    items(items, key = { "item_${it.key}" }) { entry ->
                        VicinityRowCard(entry = entry, onCommand = onCommand)
                    }
                }
                item(key = "hdr_mobs") {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.vicinity_mobs_header, mobs.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFFB7185),
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (mobs.isEmpty()) {
                    item(key = "empty_mobs") {
                        VicinityEmptyCard(
                            title = stringResource(R.string.vicinity_mobs_empty_title),
                            body = stringResource(R.string.vicinity_mobs_empty_body),
                        )
                    }
                } else {
                    items(mobs, key = { "mob_${it.id}" }) { mob ->
                        NearbyMobRowCard(mob = mob)
                    }
                }
            }
        }
    }
}

@Composable
private fun VicinityItemsColumn(
    items: List<VicinityEntry>,
    takeableCount: Int,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.vicinity_items_header, items.size),
            style = MaterialTheme.typography.labelLarge,
            color = SolarGold,
            fontWeight = FontWeight.Bold,
        )
        if (takeableCount > 0) {
            Button(
                onClick = { onCommand(GameCommand.PickupAllGroundDrops) },
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_vicinity_take_all"),
            ) {
                Text(
                    text = stringResource(R.string.vicinity_take_all, takeableCount),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (items.isEmpty()) {
            VicinityEmptyCard(
                title = stringResource(R.string.vicinity_empty_title),
                body = stringResource(R.string.vicinity_empty_body),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("vicinity_loot_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(items, key = { it.key }) { entry ->
                    VicinityRowCard(entry = entry, onCommand = onCommand)
                }
            }
        }
    }
}

@Composable
private fun VicinityMobsColumn(
    mobs: List<NearbyMobEntry>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.vicinity_mobs_header, mobs.size),
            style = MaterialTheme.typography.labelLarge,
            color = Color(0xFFFB7185),
            fontWeight = FontWeight.Bold,
        )
        if (mobs.isEmpty()) {
            VicinityEmptyCard(
                title = stringResource(R.string.vicinity_mobs_empty_title),
                body = stringResource(R.string.vicinity_mobs_empty_body),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("vicinity_mobs_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(mobs, key = { it.id }) { mob ->
                    NearbyMobRowCard(mob = mob)
                }
            }
        }
    }
}

@Composable
private fun VicinityEmptyCard(
    title: String,
    body: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = title, style = MaterialTheme.typography.titleSmall, color = CrispIvory)
        Text(text = body, style = MaterialTheme.typography.labelSmall, color = MutedMist)
    }
}

@Composable
private fun NearbyMobRowCard(mob: NearbyMobEntry) {
    val accent = Color(mob.accentHex)
    val badgeColor = if (mob.isHostile) Color(0xFFFB7185) else Color(0xFFA3E635)
    val badgeText = stringResource(
        if (mob.isHostile) R.string.vicinity_mob_hostile else R.string.vicinity_mob_wildlife,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("vicinity_mob_row_${mob.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (mob.isHostile) Icons.Rounded.Warning else Icons.Rounded.Pets,
            contentDescription = badgeText,
            tint = accent,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = mob.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.vicinity_mob_distance, mob.distanceMeters, mob.cardinalDir),
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                    fontWeight = FontWeight.Bold,
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(badgeColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
                Text(
                    text = mob.kindLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF0F172A)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(mob.hpRatio.coerceIn(0f, 1f))
                        .background(accent, RoundedCornerShape(2.dp)),
                )
            }
        }
    }
}

@Composable
private fun OvermapGridSection(
    hud: HudSnapshot,
    activeTier: OvermapZTier,
    filterMode: OvermapFilterMode,
    centerOmX: Int,
    centerOmZ: Int,
    selectedOmX: Int,
    selectedOmZ: Int,
    onPan: (Int, Int) -> Unit,
    onSelectTile: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val overmap = hud.overmap
    val halfCols = GRID_COLS / 2
    val halfRows = GRID_ROWS / 2

    val gridTiles = remember(hud.worldSeed, centerOmX, centerOmZ) {
        List(GRID_ROWS) { row ->
            val oz = centerOmZ - halfRows + row
            List(GRID_COLS) { col ->
                val ox = centerOmX - halfCols + col
                OvermapBlueprint.tileAt(hud.worldSeed, ox, oz)
            }
        }
    }

    Column(
        modifier = modifier
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Pan North + Legend row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PanArrowButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDesc = stringResource(R.string.overmap_cd_pan_west),
                tag = "btn_overmap_pan_w",
                onClick = { onPan(-3, 0) },
            )
            PanArrowButton(
                icon = Icons.Rounded.KeyboardArrowUp,
                contentDesc = stringResource(R.string.overmap_cd_pan_north),
                tag = "btn_overmap_pan_n",
                onClick = { onPan(0, -3) },
            )
            PanArrowButton(
                icon = Icons.Rounded.KeyboardArrowDown,
                contentDesc = stringResource(R.string.overmap_cd_pan_south),
                tag = "btn_overmap_pan_s",
                onClick = { onPan(0, 3) },
            )
            PanArrowButton(
                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDesc = stringResource(R.string.overmap_cd_pan_east),
                tag = "btn_overmap_pan_e",
                onClick = { onPan(3, 0) },
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("overmap_grid"),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            gridTiles.forEach { rowTiles ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    rowTiles.forEach { tile ->
                        val vis = overmap.visibilityBySector[
                            OvermapSectorKey(tile.omX, tile.omZ, activeTier),
                        ] ?: OvermapVisibility.UNKNOWN
                        val isPlayerHere = tile.omX == overmap.currentOmX &&
                            tile.omZ == overmap.currentOmZ &&
                            activeTier == overmap.currentZTier
                        val isPlayerColumn = tile.omX == overmap.currentOmX &&
                            tile.omZ == overmap.currentOmZ &&
                            activeTier != overmap.currentZTier
                        val isSelected = tile.omX == selectedOmX && tile.omZ == selectedOmZ
                        val isWaypoint = overmap.activeWaypoint?.let {
                            it.omX == tile.omX && it.omZ == tile.omZ
                        } == true
                        val note = overmap.notes.find {
                            it.omX == tile.omX && it.omZ == tile.omZ && it.zTier == activeTier
                        }
                        val matchesFilter = when (filterMode) {
                            OvermapFilterMode.ALL -> true
                            OvermapFilterMode.VISITED -> vis == OvermapVisibility.VISITED
                            OvermapFilterMode.CLEARED -> note?.isCleared == true
                            OvermapFilterMode.NOTES -> note != null
                        }

                        OvermapSectorCell(
                            tile = tile,
                            activeTier = activeTier,
                            visibility = vis,
                            isPlayerHere = isPlayerHere,
                            isPlayerColumn = isPlayerColumn,
                            playerYawDeg = overmap.playerYawDeg,
                            isSelected = isSelected,
                            isWaypoint = isWaypoint,
                            noteAccentHex = note?.accentHex,
                            isCleared = note?.isCleared == true,
                            dimmedByFilter = !matchesFilter && !isPlayerHere,
                            onClick = { onSelectTile(tile.omX, tile.omZ) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Text(
            text = stringResource(R.string.overmap_legend_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PanArrowButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDesc: String,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianSlatePanel)
            .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDesc, tint = CrispIvory, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun OvermapSectorCell(
    tile: OvermapTile,
    activeTier: OvermapZTier,
    visibility: OvermapVisibility,
    isPlayerHere: Boolean,
    isPlayerColumn: Boolean,
    playerYawDeg: Float,
    isSelected: Boolean,
    isWaypoint: Boolean,
    noteAccentHex: Long?,
    isCleared: Boolean,
    dimmedByFilter: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val comp = tile.compound
    val isMultiCompound = comp != null && (comp.spanX > 1 || comp.spanZ > 1)
    val bgColor = sectorTileColor(tile, activeTier, visibility)
    val borderColor = when {
        isSelected -> CrispIvory
        isWaypoint -> Color(0xFF38BDF8)
        isPlayerHere -> VoidEmerald
        isCleared -> VoidEmerald.copy(alpha = 0.72f)
        isPlayerColumn -> VoidEmerald.copy(alpha = 0.55f)
        visibility != OvermapVisibility.UNKNOWN && activeTier == OvermapZTier.SURFACE && isMultiCompound -> SolarGold.copy(alpha = 0.65f)
        else -> Color(0xFF1F2937)
    }
    val borderWidth = if (isSelected || isWaypoint || isPlayerHere || isMultiCompound) 2.dp else 1.dp

    val isCompoundLabelTile = comp == null || (tile.omX == comp.labelOmX && tile.omZ == comp.labelOmZ)
    val codeLabel = when {
        visibility == OvermapVisibility.UNKNOWN -> "?"
        activeTier == OvermapZTier.SURFACE && tile.special != OvermapSpecialKind.NONE ->
            if (isCompoundLabelTile) tile.special.shortCode else ""
        activeTier == OvermapZTier.SHALLOW_SUB && tile.isSubwayStation -> "SUB"
        activeTier == OvermapZTier.SHALLOW_SUB && tile.hasManhole -> "MH"
        activeTier == OvermapZTier.DEEP_SUB && tile.special == OvermapSpecialKind.SCIENCE_LAB -> "LAB"
        activeTier == OvermapZTier.DEEP_SUB && tile.special == OvermapSpecialKind.MILITARY_BUNKER -> "BNK"
        activeTier == OvermapZTier.DEEP_SUB && tile.special == OvermapSpecialKind.MINE && isCompoundLabelTile -> "MIN"
        activeTier == OvermapZTier.DEEP_SUB && tile.special == OvermapSpecialKind.NUCLEAR_PLANT && isCompoundLabelTile -> "NUC"
        else -> ""
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (dimmedByFilter) 0.24f else 1f)
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .border(borderWidth, borderColor, RoundedCornerShape(4.dp))
            .testTag("overmap_cell_${tile.omX}_${tile.omZ}")
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (visibility != OvermapVisibility.UNKNOWN) {
                val alphaMul = if (visibility == OvermapVisibility.VISITED) 0.95f else 0.45f
                if (activeTier == OvermapZTier.SURFACE) {
                    if (tile.hasNorthRoad) {
                        drawRect(
                            color = Color(0xFF6B7280).copy(alpha = alphaMul),
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width, size.height * 0.16f),
                        )
                    }
                    if (tile.hasWestRoad) {
                        drawRect(
                            color = Color(0xFF6B7280).copy(alpha = alphaMul),
                            topLeft = Offset(0f, 0f),
                            size = Size(size.width * 0.16f, size.height),
                        )
                    }
                    if (tile.hasRiver) {
                        drawRect(
                            color = Color(0xFF0284C7).copy(alpha = alphaMul * 0.75f),
                            topLeft = Offset(size.width * 0.25f, 0f),
                            size = Size(size.width * 0.5f, size.height),
                        )
                    }
                    if (tile.hasManhole) {
                        drawCircle(
                            color = SolarGold.copy(alpha = alphaMul),
                            radius = size.minDimension * 0.12f,
                            center = Offset(size.width * 0.24f, size.height * 0.26f),
                        )
                    }
                } else if (activeTier == OvermapZTier.SHALLOW_SUB) {
                    if ((tile.sewerMask and OvermapBlueprint.DIR_NORTH) != 0) {
                        drawRect(
                            color = Color(0xFF10B981).copy(alpha = alphaMul * 0.85f),
                            topLeft = Offset(size.width * 0.22f, 0f),
                            size = Size(size.width * 0.16f, size.height),
                        )
                    }
                    if ((tile.sewerMask and OvermapBlueprint.DIR_EAST) != 0) {
                        drawRect(
                            color = Color(0xFF10B981).copy(alpha = alphaMul * 0.85f),
                            topLeft = Offset(0f, size.height * 0.22f),
                            size = Size(size.width, size.height * 0.16f),
                        )
                    }
                    if ((tile.subwayMask and OvermapBlueprint.DIR_NORTH) != 0) {
                        drawRect(
                            color = SolarGold.copy(alpha = alphaMul),
                            topLeft = Offset(size.width * 0.58f, 0f),
                            size = Size(size.width * 0.22f, size.height),
                        )
                    }
                    if ((tile.subwayMask and OvermapBlueprint.DIR_EAST) != 0) {
                        drawRect(
                            color = SolarGold.copy(alpha = alphaMul),
                            topLeft = Offset(0f, size.height * 0.58f),
                            size = Size(size.width, size.height * 0.22f),
                        )
                    }
                }
            }

            // Player directional chevron
            if (isPlayerHere) {
                rotate(degrees = playerYawDeg, pivot = center) {
                    val r = size.minDimension * 0.26f
                    val path = Path().apply {
                        moveTo(center.x, center.y - r)
                        lineTo(center.x + r * 0.78f, center.y + r * 0.85f)
                        lineTo(center.x, center.y + r * 0.35f)
                        lineTo(center.x - r * 0.78f, center.y + r * 0.85f)
                        close()
                    }
                    drawPath(path, color = VoidEmerald)
                }
            }

            // Note pip (top-right)
            if (noteAccentHex != null) {
                drawCircle(
                    color = Color(noteAccentHex),
                    radius = size.minDimension * 0.13f,
                    center = Offset(size.width * 0.82f, size.height * 0.20f),
                )
            }
            // Waypoint pip (bottom-right)
            if (isWaypoint) {
                drawCircle(
                    color = Color(0xFF38BDF8),
                    radius = size.minDimension * 0.14f,
                    center = Offset(size.width * 0.82f, size.height * 0.80f),
                )
            }
        }

        if (isCleared) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = VoidEmerald,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
                    .size(11.dp),
            )
        }

        if (codeLabel.isNotEmpty() && !isPlayerHere) {
            Text(
                text = codeLabel,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = if (visibility == OvermapVisibility.UNKNOWN) MutedMist.copy(alpha = 0.45f) else CrispIvory,
                maxLines = 1,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OvermapInspectorSection(
    hud: HudSnapshot,
    activeTier: OvermapZTier,
    selectedOmX: Int,
    selectedOmZ: Int,
    noteDraft: String,
    onNoteDraftChange: (String) -> Unit,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val overmap = hud.overmap
    val vis = overmap.visibilityBySector[
        OvermapSectorKey(selectedOmX, selectedOmZ, activeTier),
    ] ?: OvermapVisibility.UNKNOWN
    val tile = remember(hud.worldSeed, selectedOmX, selectedOmZ) {
        OvermapBlueprint.tileAt(hud.worldSeed, selectedOmX, selectedOmZ)
    }
    val existingNote = overmap.notes.find {
        it.omX == selectedOmX && it.omZ == selectedOmZ && it.zTier == activeTier
    }
    val isCurrentWaypoint = overmap.activeWaypoint?.let {
        it.omX == selectedOmX && it.omZ == selectedOmZ
    } == true

    val visLabelRes = when (vis) {
        OvermapVisibility.VISITED -> R.string.overmap_vis_visited
        OvermapVisibility.SCOUTED -> R.string.overmap_vis_scouted
        OvermapVisibility.UNKNOWN -> R.string.overmap_vis_unknown
    }
    val visColor = when (vis) {
        OvermapVisibility.VISITED -> VoidEmerald
        OvermapVisibility.SCOUTED -> SolarGold
        OvermapVisibility.UNKNOWN -> MutedMist
    }

    Column(
        modifier = modifier
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OvermapEnvironmentStrip(hud = hud)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.overmap_selected_header, selectedOmX, selectedOmZ, activeTier.label),
                style = MaterialTheme.typography.labelLarge,
                color = CrispIvory,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(visLabelRes),
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(visColor, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .testTag("overmap_selected_visibility"),
            )
        }

        if (vis == OvermapVisibility.UNKNOWN) {
            Text(
                text = stringResource(R.string.overmap_unexplored_title),
                style = MaterialTheme.typography.titleMedium,
                color = MutedMist,
            )
            Text(
                text = stringResource(R.string.overmap_unexplored_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MutedMist,
            )
        } else {
            val title = when {
                activeTier == OvermapZTier.SURFACE && tile.special != OvermapSpecialKind.NONE ->
                    "${tile.special.displayName} (${tile.district.label})"
                activeTier == OvermapZTier.SHALLOW_SUB && tile.isSubwayStation ->
                    stringResource(R.string.overmap_sub_metro_station)
                activeTier == OvermapZTier.SHALLOW_SUB && tile.subwayMask != 0 ->
                    stringResource(R.string.overmap_sub_metro_line)
                activeTier == OvermapZTier.SHALLOW_SUB && tile.hasManhole ->
                    stringResource(R.string.overmap_sub_sewer_manhole)
                activeTier == OvermapZTier.SHALLOW_SUB && tile.sewerMask != 0 ->
                    stringResource(R.string.overmap_sub_sewer)
                activeTier == OvermapZTier.SHALLOW_SUB && tile.hasBasement ->
                    stringResource(R.string.overmap_sub_basement)
                activeTier == OvermapZTier.DEEP_SUB && tile.special == OvermapSpecialKind.SCIENCE_LAB ->
                    stringResource(R.string.overmap_sub_lab)
                activeTier == OvermapZTier.DEEP_SUB && tile.special == OvermapSpecialKind.MILITARY_BUNKER ->
                    stringResource(R.string.overmap_sub_bunker)
                activeTier == OvermapZTier.DEEP_SUB ->
                    stringResource(R.string.overmap_sub_solid)
                else -> tile.district.label
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = Color(tile.district.accentHex),
                modifier = Modifier.testTag("overmap_selected_title"),
            )
            // Secondary detail bullets
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (tile.hasBasement) {
                    Text(stringResource(R.string.overmap_sub_basement), style = MaterialTheme.typography.bodySmall, color = MutedMist)
                }
                if (tile.hasManhole) {
                    Text(stringResource(R.string.overmap_sub_sewer_manhole), style = MaterialTheme.typography.bodySmall, color = SolarGold)
                } else if (tile.sewerMask != 0) {
                    Text(stringResource(R.string.overmap_sub_sewer), style = MaterialTheme.typography.bodySmall, color = VoidEmerald)
                }
                if (tile.isSubwayStation) {
                    Text(stringResource(R.string.overmap_sub_metro_station), style = MaterialTheme.typography.bodySmall, color = SolarGold)
                } else if (tile.subwayMask != 0) {
                    Text(stringResource(R.string.overmap_sub_metro_line), style = MaterialTheme.typography.bodySmall, color = SolarGold)
                }
                if (tile.special == OvermapSpecialKind.SCIENCE_LAB) {
                    Text(stringResource(R.string.overmap_sub_lab), style = MaterialTheme.typography.bodySmall, color = Color(0xFF22D3EE))
                } else if (tile.special == OvermapSpecialKind.MILITARY_BUNKER) {
                    Text(stringResource(R.string.overmap_sub_bunker), style = MaterialTheme.typography.bodySmall, color = Color(0xFFFB7185))
                }
                tile.compound?.let { comp ->
                    if (comp.spanX > 1 || comp.spanZ > 1) {
                        Text("Compound Footprint: ${comp.spanLabel} sectors", style = MaterialTheme.typography.bodySmall, color = SolarGold)
                    }
                }
                tile.special.hazardTag?.let { hazard ->
                    Text("Hazard: $hazard", style = MaterialTheme.typography.bodySmall, color = Color(0xFFFACC15))
                }
            }
        }

        // Waypoint actions
        val defaultWpLabel = when {
            vis == OvermapVisibility.UNKNOWN -> "Sector ($selectedOmX, $selectedOmZ)"
            tile.special != OvermapSpecialKind.NONE -> tile.special.displayName
            else -> tile.district.label
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    onCommand(
                        GameCommand.SetOvermapWaypoint(
                            omX = selectedOmX,
                            omZ = selectedOmZ,
                            zTier = activeTier,
                            label = noteDraft.trim().ifBlank { defaultWpLabel },
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0284C7),
                    contentColor = CrispIvory,
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_overmap_set_waypoint"),
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.overmap_set_waypoint), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            if (overmap.activeWaypoint != null) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ClearOvermapWaypoint) },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_overmap_clear_waypoint"),
                ) {
                    Text(
                        text = if (isCurrentWaypoint) stringResource(R.string.overmap_clear_waypoint) else stringResource(R.string.overmap_clear_waypoint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedMist,
                        maxLines = 1,
                    )
                }
            }
        }

        // Notes section
        OutlinedTextField(
            value = noteDraft,
            onValueChange = onNoteDraftChange,
            singleLine = true,
            label = { Text(stringResource(R.string.overmap_note_label)) },
            placeholder = { Text(stringResource(R.string.overmap_note_hint), color = MutedMist) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = CrispIvory,
                unfocusedTextColor = CrispIvory,
                focusedBorderColor = SolarGold,
                unfocusedBorderColor = SteelBorder,
                focusedLabelColor = SolarGold,
                unfocusedLabelColor = MutedMist,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_overmap_note"),
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OvermapPinPreset.entries.forEach { preset ->
                val labelRes = when (preset) {
                    OvermapPinPreset.SAFEHOUSE -> R.string.overmap_preset_safehouse
                    OvermapPinPreset.LOOTED -> R.string.overmap_preset_looted
                    OvermapPinPreset.HORDE -> R.string.overmap_preset_horde
                    OvermapPinPreset.LAB -> R.string.overmap_preset_lab
                    OvermapPinPreset.WATER -> R.string.overmap_preset_water
                }
                val presetLabel = stringResource(labelRes)
                val hex = preset.accentHex
                val isSelectedPreset = existingNote?.presetCode.equals(preset.code, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSelectedPreset) Color(hex).copy(alpha = 0.22f) else ObsidianSlatePanel)
                        .border(
                            if (isSelectedPreset) 1.75.dp else 1.dp,
                            Color(hex).copy(alpha = if (isSelectedPreset) 1f else 0.7f),
                            RoundedCornerShape(6.dp),
                        )
                        .testTag("btn_overmap_preset_${preset.code.lowercase()}")
                        .clickable {
                            onNoteDraftChange(presetLabel)
                            onCommand(
                                GameCommand.AddOvermapNote(
                                    omX = selectedOmX,
                                    omZ = selectedOmZ,
                                    zTier = activeTier,
                                    label = presetLabel,
                                    accentHex = hex,
                                    presetCode = preset.code,
                                    isCleared = existingNote?.isCleared == true,
                                ),
                            )
                        }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(presetLabel, style = MaterialTheme.typography.labelSmall, color = Color(hex), fontWeight = FontWeight.Bold)
                }
            }
        }

        // Toggle sector cleared status
        val isSectorCleared = existingNote?.isCleared == true
        OutlinedButton(
            onClick = {
                onCommand(GameCommand.ToggleOvermapCleared(selectedOmX, selectedOmZ, activeTier))
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("btn_overmap_toggle_cleared"),
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = if (isSectorCleared) VoidEmerald else MutedMist,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(if (isSectorCleared) R.string.overmap_unmark_cleared else R.string.overmap_mark_cleared),
                style = MaterialTheme.typography.labelMedium,
                color = if (isSectorCleared) VoidEmerald else CrispIvory,
                fontWeight = FontWeight.Bold,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = {
                    val text = noteDraft.trim()
                    if (text.isNotEmpty()) {
                        onCommand(
                            GameCommand.AddOvermapNote(
                                omX = selectedOmX,
                                omZ = selectedOmZ,
                                zTier = activeTier,
                                label = text,
                                accentHex = 0xFFF59E0BL,
                            ),
                        )
                    }
                },
                enabled = noteDraft.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SolarGold, contentColor = ObsidianSlateDeep),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("btn_overmap_save_note"),
            ) {
                Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.overmap_note_save), style = MaterialTheme.typography.labelMedium, maxLines = 1)
            }
            if (existingNote != null) {
                OutlinedButton(
                    onClick = {
                        onCommand(GameCommand.RemoveOvermapNote(selectedOmX, selectedOmZ, activeTier))
                    },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_overmap_delete_note"),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Color(0xFFFB7185), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.overmap_note_clear), style = MaterialTheme.typography.labelMedium, color = Color(0xFFFB7185))
                }
            }
        }

        overmap.activeWaypoint?.let { wp ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                    .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(16.dp))
                Text(
                    text = "${wp.label} · (${wp.omX}, ${wp.omZ})",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF38BDF8),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun sectorTileColor(
    tile: OvermapTile,
    activeTier: OvermapZTier,
    visibility: OvermapVisibility,
): Color {
    if (visibility == OvermapVisibility.UNKNOWN) return Color(0xFF0A0F18)
    val base = when (activeTier) {
        OvermapZTier.SURFACE -> when (tile.special) {
            OvermapSpecialKind.SCIENCE_LAB -> Color(0xFF0E7490)
            OvermapSpecialKind.MILITARY_BUNKER -> Color(0xFF991B1B)
            OvermapSpecialKind.HOSPITAL -> Color(0xFFBE123C)
            OvermapSpecialKind.RADIO_TOWER -> Color(0xFF7C3AED)
            OvermapSpecialKind.SUBWAY_STATION -> Color(0xFFB45309)
            OvermapSpecialKind.APARTMENT_TOWER -> Color(0xFF475569)
            OvermapSpecialKind.BRIDGE -> Color(0xFF0369A1)
            OvermapSpecialKind.POLICE_STATION -> Color(0xFF2563EB)
            OvermapSpecialKind.FIRE_STATION -> Color(0xFFDC2626)
            OvermapSpecialKind.PHARMACY -> Color(0xFF10B981)
            OvermapSpecialKind.GUN_STORE -> Color(0xFF78350F)
            OvermapSpecialKind.HARDWARE_STORE -> Color(0xFFEA580C)
            OvermapSpecialKind.LIBRARY -> Color(0xFF0D9488)
            OvermapSpecialKind.SCHOOL -> Color(0xFFD97706)
            OvermapSpecialKind.CHURCH -> Color(0xFF64748B)
            OvermapSpecialKind.SHOPPING_MALL -> Color(0xFFC026D3)
            OvermapSpecialKind.PRISON -> Color(0xFF374151)
            OvermapSpecialKind.MINE -> Color(0xFF57534E)
            OvermapSpecialKind.LANDFILL -> Color(0xFF65A30D)
            OvermapSpecialKind.NUCLEAR_PLANT -> Color(0xFFEAB308)
            OvermapSpecialKind.NONE -> when (tile.district) {
                UrbanDistrict.COMMERCIAL -> Color(0xFF334155)
                UrbanDistrict.RESIDENTIAL -> Color(0xFF3F4E4F)
                UrbanDistrict.SOCIAL -> Color(0xFF3B4D6B)
                UrbanDistrict.INDUSTRIAL -> Color(0xFF4B3F35)
                UrbanDistrict.DERELICT -> Color(0xFF3A3032)
                UrbanDistrict.FARM -> Color(0xFF4B6B2F)
                UrbanDistrict.FOREST -> Color(0xFF14532D)
                UrbanDistrict.WOODS -> Color(0xFF1A4731)
                UrbanDistrict.FIELD -> Color(0xFF3F6212)
                UrbanDistrict.RANCH -> Color(0xFF4D5E29)
                UrbanDistrict.SWAMP -> Color(0xFF1B4332)
            }
        }
        OvermapZTier.SHALLOW_SUB -> when {
            tile.isSubwayStation -> Color(0xFFB45309)
            tile.subwayMask != 0 -> Color(0xFF452B11)
            tile.sewerMask != 0 -> Color(0xFF12372A)
            tile.special == OvermapSpecialKind.NUCLEAR_PLANT -> Color(0xFFA16207)
            tile.special == OvermapSpecialKind.MINE -> Color(0xFF44403C)
            tile.hasBasement -> Color(0xFF283142)
            else -> Color(0xFF141821)
        }
        OvermapZTier.DEEP_SUB -> when (tile.special) {
            OvermapSpecialKind.SCIENCE_LAB -> Color(0xFF0E7490)
            OvermapSpecialKind.MILITARY_BUNKER -> Color(0xFF7F1D1D)
            OvermapSpecialKind.MINE -> Color(0xFF57534E)
            OvermapSpecialKind.NUCLEAR_PLANT -> Color(0xFFCA8A04)
            else -> Color(0xFF11141C)
        }
    }
    return if (visibility == OvermapVisibility.SCOUTED) base.copy(alpha = 0.55f) else base
}
