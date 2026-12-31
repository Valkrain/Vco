package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.DirectionalSoundArc
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.TacticalLogCategory
import com.example.game.core.TacticalLogEntry
import com.example.game.core.VicinityEntry
import com.example.game.core.VicinityEntryKind
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Compact 3-line translucent CDDA message ticker sitting above the bottom HUD bar.
 * Tapping anywhere on the 48.dp+ ticker opens the unified [CddaLogAndVicinityDrawer].
 */
@Composable
fun CddaCompactLogTicker(
    hud: HudSnapshot,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tac = hud.tacticalHud
    val ticker = tac.tickerEntries
    val borderAccent = ticker.lastOrNull()?.let { Color(it.accentHex).copy(alpha = 0.72f) }
        ?: SteelBorder.copy(alpha = 0.8f)

    Row(
        modifier = modifier
            .widthIn(min = 210.dp, max = 380.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSlatePanel.copy(alpha = 0.84f))
            .border(1.2.dp, borderAccent, RoundedCornerShape(8.dp))
            .testTag("hud_log_ticker")
            .clickable(onClick = onOpenDrawer)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ListAlt,
            contentDescription = stringResource(R.string.hud_cd_log_vicinity),
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(16.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            if (ticker.isEmpty()) {
                Text(
                    text = stringResource(R.string.hud_log_ticker_empty),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                ticker.takeLast(3).forEachIndexed { idx, entry ->
                    val alpha = when {
                        ticker.size <= 1 -> 1f
                        idx == ticker.takeLast(3).lastIndex -> 1f
                        idx == ticker.takeLast(3).lastIndex - 1 -> 0.84f
                        else -> 0.66f
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = entry.category.shortCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(entry.accentHex).copy(alpha = alpha),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispIvory.copy(alpha = alpha),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Full-screen non-interactive overlay painting cel-outlined tapered directional edge arcs
 * around the center radar perimeter for off-screen CDDA sound events.
 */
@Composable
fun DirectionalSoundArcsOverlay(
    arcs: List<DirectionalSoundArc>,
    modifier: Modifier = Modifier,
) {
    if (arcs.isEmpty()) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("hud_sound_arcs_overlay"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val radius = min(size.width, size.height) * 0.37f
            val arcBoxSize = Size(radius * 2f, radius * 2f)
            val topLeft = Offset(cx - radius, cy - radius)

            for (arc in arcs) {
                val alpha = (arc.alpha * (0.45f + 0.55f * arc.intensity)).coerceIn(0.08f, 0.95f)
                val accent = Color(arc.category.accentHex)
                val sweep = 18f + 22f * arc.intensity
                // Compose drawArc 0 deg = East (3 o'clock), -90 deg = North (12 o'clock / straight ahead)
                val centerDeg = -90f + arc.relativeBearingDeg
                val startDeg = centerDeg - sweep * 0.5f
                val strokeW = (5.dp + 4.dp * arc.intensity).toPx()
                val outlineW = strokeW + 4.dp.toPx()

                // Dark cel-shaded ink casing
                drawArc(
                    color = Color(0xFF0F172A).copy(alpha = alpha * 0.85f),
                    startAngle = startDeg,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcBoxSize,
                    style = Stroke(width = outlineW, cap = StrokeCap.Round),
                )
                // Bright semantic acoustic sweep
                drawArc(
                    color = accent.copy(alpha = alpha),
                    startAngle = startDeg,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcBoxSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round),
                )
                // Directional chevron pip at peak of arc
                val rad = Math.toRadians(centerDeg.toDouble())
                val pipR = radius + 10.dp.toPx()
                val px = cx + (cos(rad) * pipR).toFloat()
                val py = cy + (sin(rad) * pipR).toFloat()
                drawCircle(
                    color = Color(0xFF0F172A).copy(alpha = alpha * 0.9f),
                    radius = (5.5f + 2.5f * arc.intensity).dp.toPx(),
                    center = Offset(px, py),
                )
                drawCircle(
                    color = accent.copy(alpha = alpha),
                    radius = (3.6f + 1.8f * arc.intensity).dp.toPx(),
                    center = Offset(px, py),
                )
            }
        }
    }
}

/** Standalone Message Log drawer displaying CDDA tactical history and active field notices. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CddaLogAndVicinityDrawer(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val tac = hud.tacticalHud
    var selectedCategory by remember { mutableStateOf<TacticalLogCategory?>(null) }
    val hasNotices = tac.armedC4Count > 0 ||
        hud.spottedTrapWarning.isNotBlank() ||
        hud.isHaulingCorpse ||
        hud.nearMinifridgePowered

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("drawer_log_vicinity"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (hasNotices) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SolarGold.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("log_active_notices_strip"),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = stringResource(R.string.log_notices_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (tac.armedC4Count > 0) {
                        Text(
                            text = stringResource(R.string.hud_c4_armed, tac.armedC4Count),
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispIvory,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color(0xFF7C2D12), RoundedCornerShape(6.dp))
                                .border(1.dp, Color(0xFFF97316), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("cdda_c4_armed_badge"),
                        )
                    }
                    if (hud.spottedTrapWarning.isNotBlank()) {
                        val distStr = "%.1fm".format(hud.spottedTrapDistanceM)
                        Text(
                            text = "TRAP: ${hud.spottedTrapWarning} ($distStr)",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(SolarGold, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("hud_trap_spotted_pill"),
                        )
                    }
                    if (hud.isHaulingCorpse) {
                        Text(
                            text = if (hud.hauledCorpseLabel.isNotBlank()) {
                                "HAULING ${hud.hauledCorpseLabel.uppercase()}"
                            } else {
                                "HAULING"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("hud_hauling_pill"),
                        )
                    }
                    if (hud.nearMinifridgePowered) {
                        Text(
                            text = stringResource(R.string.overmap_env_cold_storage),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                                .border(1.dp, Color(0xFF38BDF8), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }

        TacticalLogTabBody(
            entries = tac.logEntries,
            selectedCategory = selectedCategory,
            onSelectCategory = { selectedCategory = it },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DrawerModeTab(
    label: String,
    selected: Boolean,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else ObsidianSlateDeep)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (selected) accent else MutedMist, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) accent else CrispIvory,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TacticalLogTabBody(
    entries: List<TacticalLogEntry>,
    selectedCategory: TacticalLogCategory?,
    onSelectCategory: (TacticalLogCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = remember(entries, selectedCategory) {
        if (selectedCategory == null) entries else entries.filter { it.category == selectedCategory }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Category filter chips (all >= 48.dp height)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            LogFilterChip(
                label = stringResource(R.string.log_filter_all),
                accent = CrispIvory,
                selected = selectedCategory == null,
                tag = "log_filter_all",
                onClick = { onSelectCategory(null) },
            )
            TacticalLogCategory.entries.forEach { cat ->
                LogFilterChip(
                    label = cat.label.uppercase(),
                    accent = Color(cat.accentHex),
                    selected = selectedCategory == cat,
                    tag = "log_filter_${cat.name.lowercase()}",
                    onClick = { onSelectCategory(cat) },
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.log_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Text(
                        text = stringResource(R.string.log_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(8.dp)
                    .testTag("tactical_log_list"),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                items(filtered, key = { it.id }) { entry ->
                    val accent = Color(entry.accentHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlatePanel.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = entry.clockLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MutedMist,
                        )
                        Text(
                            text = entry.category.shortCode,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(accent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                        Text(
                            text = entry.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrispIvory,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogFilterChip(
    label: String,
    accent: Color,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else ObsidianSlateDeep)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else CrispIvory,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun VicinityLootTabBody(
    entries: List<VicinityEntry>,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val takeableCount = remember(entries) { entries.count { it.canTake } }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stringResource(R.string.vicinity_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Text(
                        text = stringResource(R.string.vicinity_empty_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("vicinity_loot_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(entries, key = { it.key }) { entry ->
                    VicinityRowCard(entry = entry, onCommand = onCommand)
                }
            }
        }
    }
}

@Composable
internal fun VicinityRowCard(
    entry: VicinityEntry,
    onCommand: (GameCommand) -> Unit,
) {
    val accent = Color(entry.accentHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("vicinity_row_${entry.key}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (entry.kind == VicinityEntryKind.GROUND_ITEM && entry.itemId > 0) {
            PixelItemIcon(itemId = entry.itemId, modifier = Modifier.size(30.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(accent.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                    .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (entry.kind == VicinityEntryKind.ZOMBIE_CORPSE) "Z" else "W",
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (entry.isFilthy) FilthyBrown else CrispIvory,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (entry.isFilthy) {
                    VicinityStatusPill(stringResource(R.string.vicinity_badge_filthy), FilthyBrown)
                }
                if (entry.isSpoiled) {
                    VicinityStatusPill(stringResource(R.string.vicinity_badge_spoiled), CrimsonHeart)
                }
                if (entry.isPulped) {
                    VicinityStatusPill(stringResource(R.string.vicinity_badge_pulped), MutedMist)
                }
            }
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (entry.canTake) {
                Button(
                    onClick = { onCommand(GameCommand.PickupGroundDrop(entry.entityId.toLong())) },
                    colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_vicinity_take_${entry.entityId}"),
                ) {
                    Text(stringResource(R.string.vicinity_action_take), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (entry.canPulp) {
                Button(
                    onClick = { onCommand(GameCommand.PulpVicinityCorpse(entry.entityId)) },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonHeart, contentColor = CrispIvory),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_vicinity_pulp_${entry.entityId}"),
                ) {
                    Text(stringResource(R.string.vicinity_action_pulp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (entry.canButcher) {
                val isZombie = entry.kind == VicinityEntryKind.ZOMBIE_CORPSE
                OutlinedButton(
                    onClick = {
                        if (isZombie) {
                            onCommand(GameCommand.DissectZombieCorpse(entry.entityId))
                        } else {
                            onCommand(GameCommand.ButcherVicinityCorpse(entry.kind, entry.entityId))
                        }
                    },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_vicinity_butcher_${entry.key}"),
                ) {
                    Text(
                        text = stringResource(if (isZombie) R.string.vicinity_action_dissect else R.string.vicinity_action_butcher),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isZombie) ArcaneAmethyst else SolarGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun VicinityStatusPill(text: String, accent: Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = ObsidianSlateDeep,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .background(accent, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}
