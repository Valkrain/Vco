package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.HudDrawer
import com.example.game.core.CameraMode
import com.example.game.core.CddaRoomClearingRules
import com.example.game.core.CompassHudState
import com.example.game.core.ContextActionKind
import com.example.game.core.FishingStateKind
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.ItemId
import com.example.game.core.OvermapWaypointBearing
import com.example.game.core.SegmentCondition
import com.example.game.core.TargetedCreatureHudState
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.game.core.asString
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

@Composable
internal fun BoxScope.HudTopChrome(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
    onToggleDrawer: (HudDrawer) -> Unit,
    onTogglePause: () -> Unit,
) {
    // Top Chrome Row: Left Phase/CDDA Status Column (weight 1f) + Right Quick Actions Row so pills wrap cleanly before buttons
    val isCdda = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
    Row(
        modifier = Modifier
            .align(Alignment.TopStart)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
    Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!isCdda) {
            Row(
                modifier = Modifier
                    .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("hud_phase_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Rounded.Explore,
                    contentDescription = stringResource(R.string.hud_cd_phase),
                    tint = VoidEmerald,
                    modifier = Modifier.size(16.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.hud_phase_short, hud.phaseIndex + 1, hud.phaseName),
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                    )
                    val span = (hud.nextPhaseBlocks - hud.phaseStartBlocks).coerceAtLeast(1)
                    val prog = ((hud.blocksMined - hud.phaseStartBlocks).toFloat() / span).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .width(116.dp)
                            .height(4.dp)
                            .background(ObsidianSlateDeep, RoundedCornerShape(2.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(prog)
                                .background(VoidEmerald, RoundedCornerShape(2.dp)),
                        )
                    }
                }
                Text(
                    text = if (hud.phaseIndex < 7) {
                        stringResource(R.string.hud_fraction, hud.blocksMined, hud.nextPhaseBlocks)
                    } else {
                        "${hud.blocksMined}"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = SolarGold,
                )
            }
        } else {
            val districtAccent = Color(hud.currentDistrict.accentHex)
            val om = hud.overmap
            val sectorTile = if (hud.worldSeed != 0L) {
                com.example.game.core.OvermapBlueprint.tileAt(hud.worldSeed, om.currentOmX, om.currentOmZ)
            } else null
            val zoneHeadline = if (sectorTile != null && sectorTile.special != com.example.game.core.OvermapSpecialKind.NONE) {
                stringResource(R.string.hud_cdda_zone_title_special, hud.currentDistrict.label, sectorTile.special.displayName)
            } else {
                hud.currentDistrict.label
            }
            val zShort = when (om.currentZTier) {
                com.example.game.core.OvermapZTier.SURFACE -> "Z0"
                com.example.game.core.OvermapZTier.SHALLOW_SUB -> "Z-1"
                com.example.game.core.OvermapZTier.DEEP_SUB -> "Z-2"
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 310.dp)
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.dp, districtAccent.copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("hud_cdda_zone_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.Rounded.Explore,
                        contentDescription = stringResource(R.string.hud_cd_cdda_zone),
                        tint = districtAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = zoneHeadline,
                        style = MaterialTheme.typography.labelLarge,
                        color = districtAccent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("hud_district_pill"),
                    )
                    Text(
                        text = stringResource(
                            R.string.hud_cdda_zone_meta,
                            zShort,
                            om.currentOmX,
                            om.currentOmZ,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag("hud_cdda_zone_detail"),
                    )
                }
            }
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hud_status_bar"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (!isCdda) {
                val (modeRes, modeColor) = when (hud.worldMode) {
                    WorldMode.CLASSIC -> R.string.hud_mode_classic to SolarGold
                    WorldMode.TRADITIONAL -> R.string.hud_mode_traditional to Color(0xFF2DD4BF)
                    WorldMode.TIME_FREEZE_DEBUG -> R.string.hud_mode_time_freeze to Color(0xFF38BDF8)
                    WorldMode.FORGIVING -> R.string.hud_mode_sky to VoidEmerald
                }
                Text(
                    text = stringResource(modeRes),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_mode_pill")
                        .background(modeColor, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            if (isCdda && hud.tacticalHud.bileBlindnessSec > 0f) {
                Text(
                    text = stringResource(R.string.hud_bile_pill, hud.tacticalHud.bileBlindnessSec.roundToInt().coerceAtLeast(1)),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_bile_pill")
                        .background(Color(0xFFA3E635), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            if (hud.isSprinting) {
                Text(
                    text = stringResource(R.string.hud_btn_sprint),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .background(SolarGold, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            } else if (hud.isRunning) {
                Text(
                    text = stringResource(R.string.hud_btn_run),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .background(Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            if (!isCdda && hud.inWater) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .testTag("hud_swim_pill")
                        .background(ArcaneAmethyst.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Icon(
                        Icons.Rounded.Water,
                        contentDescription = stringResource(R.string.hud_cd_swimming),
                        tint = CrispIvory,
                        modifier = Modifier.size(11.dp),
                    )
                    Text(
                        stringResource(R.string.hud_btn_swim),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (hud.showFps) {
                Text(
                    text = stringResource(R.string.hud_fps_coords, hud.fps, hud.dayTimeLabel, hud.coordsText),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_fps_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }

    // Top-Right Quick Actions Row (48dp touch targets)
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val showMedicalButton = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG ||
            hud.bodyMedical.limbs.any { it.needsAttention }
        if (showMedicalButton) {
            val medicalAlerts = hud.bodyMedical.urgentAlertCount
            Box {
                HudIconButton(
                    icon = Icons.Rounded.MedicalServices,
                    contentDesc = stringResource(R.string.hud_cd_body_medical),
                    tag = "btn_open_medical",
                    tint = if (medicalAlerts > 0) Color(0xFFFB7185) else VoidEmerald,
                    onClick = { onToggleDrawer(HudDrawer.MEDICAL) },
                )
                if (medicalAlerts > 0) {
                    Text(
                        text = "$medicalAlerts",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .background(Color(0xFFDC2626), RoundedCornerShape(6.dp))
                            .padding(horizontal = 4.dp),
                    )
                }
            }
        }
        if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            HudIconButton(
                icon = Icons.Rounded.MilitaryTech,
                contentDesc = stringResource(R.string.hud_cd_skills),
                tag = "btn_open_skills",
                tint = SolarGold,
                onClick = { onToggleDrawer(HudDrawer.SKILLS) },
            )
        }
        HudIconButton(
            icon = Icons.Rounded.Construction,
            contentDesc = stringResource(R.string.hud_cd_craft_pack),
            tag = "btn_open_craft",
            tint = SolarGold,
            onClick = { onToggleDrawer(HudDrawer.CRAFT) },
        )
        HudIconButton(
            icon = Icons.Rounded.Public,
            contentDesc = stringResource(
                if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) R.string.hud_cd_tactical_overmap else R.string.hud_cd_biome_atlas,
            ),
            tag = "btn_open_biomes",
            tint = if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) Color(0xFF38BDF8) else VoidEmerald,
            onClick = { onToggleDrawer(HudDrawer.BIOMES) },
        )
        if (hud.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            HudIconButton(
                icon = Icons.Rounded.AutoAwesome,
                contentDesc = stringResource(R.string.hud_cd_altar_portal),
                tag = "btn_open_altar",
                tint = ArcaneAmethyst,
                onClick = { onToggleDrawer(HudDrawer.ALTAR) },
            )
        }
        HudIconButton(
            icon = if (hud.cameraMode == CameraMode.FIRST_PERSON) Icons.Rounded.Videocam else Icons.Rounded.Person,
            contentDesc = stringResource(R.string.hud_cd_toggle_camera),
            tag = "btn_toggle_camera",
            tint = CrispIvory,
            onClick = { onCommand(GameCommand.ToggleCamera) },
        )
        HudIconButton(
            icon = Icons.Rounded.Pause,
            contentDesc = stringResource(R.string.hud_cd_pause),
            tag = "btn_pause",
            tint = MutedMist,
            onClick = onTogglePause,
        )
    }
    }

    // Top-Center Boss / Dragon Health Bar & Toast
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = if (isCdda) 54.dp else 0.dp)
            .widthIn(max = 320.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (isCdda) {
            hud.waypointBearing?.let { wp ->
                WaypointCompassRibbon(
                    bearing = wp,
                    onClick = { onToggleDrawer(HudDrawer.BIOMES) },
                )
            }
        }
        if (hud.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            hud.activeDragon?.let { dragon ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.5.dp, ArcaneAmethyst, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.hud_dragon_name), style = MaterialTheme.typography.labelLarge, color = ArcaneAmethyst)
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                            for (i in 0 until 4) {
                                Text(
                                    text = "◆",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (i < dragon.crystalsAlive) ArcaneAmethyst else SteelBorder,
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Text(
                                stringResource(R.string.hud_fraction, dragon.hp.roundToInt(), dragon.maxHp.roundToInt()),
                                style = MaterialTheme.typography.labelMedium,
                                color = CrispIvory,
                            )
                        }
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .background(ObsidianSlateDeep, RoundedCornerShape(3.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((dragon.hp / dragon.maxHp).coerceIn(0f, 1f))
                                .background(ArcaneAmethyst, RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }
            hud.activeBoss?.let { boss ->
                val bossColor = Color(boss.accentHex)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.5.dp, bossColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(boss.name.uppercase(), style = MaterialTheme.typography.labelLarge, color = bossColor)
                        Text(
                            stringResource(R.string.hud_fraction, boss.hp.roundToInt(), boss.maxHp.roundToInt()),
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispIvory,
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .background(ObsidianSlateDeep, RoundedCornerShape(3.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth((boss.hp / boss.maxHp).coerceIn(0f, 1f))
                                .background(bossColor, RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }
        }

        hud.targetCreature?.let { target ->
            TargetCreatureBodyStrip(target = target)
        }

        if (hud.compassState.visible) {
            CompassBearingStrip(
                compass = hud.compassState,
                onCycleTarget = { onCommand(GameCommand.CycleCompassTarget) },
            )
        }

        if (hud.fishingState.state != FishingStateKind.NONE) {
            val isBite = hud.fishingState.state == FishingStateKind.BITE
            val pillColor = if (isBite) SolarGold else ArcaneAmethyst
            Row(
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(ObsidianSlatePanel.copy(alpha = 0.94f))
                    .border(1.5.dp, pillColor, RoundedCornerShape(24.dp))
                    .testTag("btn_fishing_reel")
                    .clickable { onCommand(GameCommand.TriggerContextAction) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = if (isBite) stringResource(R.string.hud_fishing_reel_in) else stringResource(R.string.hud_fishing_waiting),
                    style = MaterialTheme.typography.labelLarge,
                    color = pillColor,
                )
            }
        }

        if (hud.targetSignPreview.isNotBlank()) {
            Text(
                text = hud.targetSignPreview,
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF2B1708),
                modifier = Modifier
                    .testTag("target_sign_preview")
                    .background(Color(0xFFC2955A), RoundedCornerShape(6.dp))
                    .border(1.5.dp, Color(0xFF5C3E22), RoundedCornerShape(6.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }

        AnimatedVisibility(
            visible = hud.activeCraft != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            hud.activeCraft?.let { ac ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.5.dp, SolarGold.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("hud_active_craft_bar"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = stringResource(R.string.craft_active_progress, ac.recipeName, ac.remainingSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarGold,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(ObsidianSlateDeep),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(ac.progress.coerceIn(0f, 1f))
                                    .background(SolarGold, RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onCommand(GameCommand.CancelCraft) }
                            .padding(horizontal = 8.dp)
                            .testTag("btn_hud_cancel_craft"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.craft_cancel_action),
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispIvory,
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = hud.toast != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            hud.toast?.let { t ->
                Text(
                    text = t.text.asString(),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(t.accentHex),
                    modifier = Modifier
                        .testTag("hud_toast_banner")
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.dp, Color(t.accentHex).copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }

    // Context-sensitive pop-up pill + Targeted Furniture Action Strip + CDDA Tier 2 Tactical Pills above hotbar
    val activePlacement = hud.activeBlueprintPlacement
    val targetedFurniture = hud.targetedFurnitureActions
    val tac = hud.tacticalHud
    val showCddaTacticalRow = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
    val hasOverlayPromptCard = hud.powerGridInspector != null ||
        hud.targetedTrap != null ||
        hud.targetedPreservation != null ||
        hud.targetedButchery != null ||
        hud.targetedHeatStation != null ||
        hud.targetedCrop != null ||
        hud.targetedTanning != null ||
        hud.targetedKiln != null ||
        hud.isHandsOccupied
    if (activePlacement != null) {
        CddaBlueprintPlacementBanner(
            placement = activePlacement,
            onCommand = onCommand,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    } else if (hud.contextPrompt != null || hud.secondaryContextPrompt != null || targetedFurniture != null || showCddaTacticalRow) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showCddaTacticalRow && !hasOverlayPromptCard) {
                CddaCompactLogTicker(
                    hud = hud,
                    onOpenDrawer = { onToggleDrawer(HudDrawer.LOG_VICINITY) },
                )
            }
            if (showCddaTacticalRow) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (tac.isGrabbed) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_break_free),
                            textColor = CrispIvory,
                            backgroundColor = Color(0xFF991B1B),
                            borderColor = CrimsonHeart,
                            borderWidth = 1.75.dp,
                            tag = "cdda_break_free_button",
                            onClick = { onCommand(GameCommand.BreakFreeFromGrab) },
                        )
                    }
                    if (tac.bileBlindnessSec > 0f) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_wipe_eyes),
                            textColor = ObsidianSlateDeep,
                            backgroundColor = Color(0xFFA3E635),
                            borderColor = CrispIvory,
                            borderWidth = 1.75.dp,
                            tag = "cdda_wipe_bile_button",
                            onClick = { onCommand(GameCommand.WipeBile) },
                        )
                    }
                    if (tac.grabbedFurnitureName.isNotBlank()) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_release_furniture, tac.grabbedFurnitureName.uppercase()),
                            textColor = ObsidianSlateDeep,
                            backgroundColor = SolarGold,
                            borderColor = CrispIvory,
                            borderWidth = 1.75.dp,
                            tag = "cdda_release_furniture_button",
                            onClick = { onCommand(GameCommand.ReleaseGrabbedFurniture) },
                        )
                    }
                    if (tac.heldGunJammed) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_clear_jam),
                            textColor = SolarGold,
                            backgroundColor = Color(0xFF7F1D1D),
                            borderColor = SolarGold,
                            borderWidth = 1.75.dp,
                            tag = "cdda_clear_jam_button",
                            onClick = { onCommand(GameCommand.ClearFirearmJam()) },
                        )
                    }
                    if (tac.canPeekHere || tac.isPeeking) {
                        CddaTacticalPill(
                            text = if (tac.isPeeking) {
                                stringResource(R.string.hud_unpeek, tac.peekLabel)
                            } else {
                                stringResource(R.string.hud_peek)
                            },
                            textColor = Color(0xFF38BDF8),
                            backgroundColor = if (tac.isPeeking) Color(0xFF0C4A6E) else ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = Color(0xFF38BDF8),
                            tag = "cdda_peek_button",
                            onClick = { onCommand(GameCommand.TogglePeek) },
                        )
                    }
                    // Strictly visible ONLY while wearing a backpack
                    if (tac.isWearingBackpack) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_drop_pack),
                            textColor = SolarGold,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = SolarGold,
                            tag = "cdda_drop_pack_button",
                            onClick = { onCommand(GameCommand.DropBackpack) },
                        )
                    }
                    val heldItemId = hud.slots.getOrNull(hud.selectedHotbarIndex)?.itemId ?: 0
                    val canShowHolster = tac.wearingHolster &&
                        !hud.isHandsOccupied &&
                        (tac.holsteredItemName.isNotBlank() || CddaRoomClearingRules.isHolsterCompatible(heldItemId))
                    if (canShowHolster) {
                        CddaTacticalPill(
                            text = tac.holsteredItemName.ifBlank { stringResource(R.string.hud_holster) },
                            textColor = VoidEmerald,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = VoidEmerald,
                            tag = "cdda_holster_button",
                            onClick = { onCommand(GameCommand.QuickDrawHolster) },
                        )
                    }
                    val canShowSheath = tac.wearingSheath &&
                        !hud.isHandsOccupied &&
                        (tac.sheathedItemName.isNotBlank() || CddaRoomClearingRules.isSheathCompatible(heldItemId))
                    if (canShowSheath) {
                        CddaTacticalPill(
                            text = tac.sheathedItemName.ifBlank { stringResource(R.string.hud_sheath) },
                            textColor = VoidEmerald,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = VoidEmerald,
                            tag = "cdda_sheath_button",
                            onClick = { onCommand(GameCommand.QuickDrawSheath) },
                        )
                    }
                    val threatPresent = tac.isGrabbed || tac.hasNearbyThreat || hud.targetCreature != null
                    // Close-quarters Shove: hidden until threat is in range, off cooldown, stamina available, and hands free
                    if (!hud.isHandsOccupied &&
                        threatPresent &&
                        tac.shoveCooldown <= 0f &&
                        hud.stamina >= CddaRoomClearingRules.SHOVE_STAMINA_COST
                    ) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_shove),
                            textColor = Color(0xFFF97316),
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = Color(0xFFF97316),
                            tag = "cdda_shove_button",
                            onClick = { onCommand(GameCommand.PerformShove) },
                        )
                    }
                    // Active Block / Timed Parry guard toggle: hidden until blocking or threat is present with stamina & free hands
                    if (tac.isBlocking ||
                        (!hud.isHandsOccupied && threatPresent && hud.stamina >= CddaRoomClearingRules.PARRY_STAMINA_COST)
                    ) {
                        CddaTacticalPill(
                            text = if (tac.isBlocking) stringResource(R.string.hud_blocking) else stringResource(R.string.hud_block),
                            textColor = if (tac.isBlocking) CrispIvory else Color(0xFF22D3EE),
                            backgroundColor = if (tac.isBlocking) Color(0xFF0E7490) else ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = Color(0xFF22D3EE),
                            borderWidth = if (tac.isBlocking) 1.75.dp else 1.25.dp,
                            tag = "cdda_block_button",
                            onClick = { onCommand(GameCommand.ToggleBlock) },
                        )
                    }
                    // Bow ammo cycle only applies to Survival Longbow (Compound Crossbow only uses steel bolts)
                    if (!hud.isHandsOccupied && heldItemId == ItemId.SURVIVAL_LONGBOW) {
                        val ammoColor = Color(hud.selectedBowAmmo.accentHex)
                        CddaTacticalPill(
                            text = stringResource(
                                R.string.hud_bow_ammo_pill,
                                hud.selectedBowAmmo.shortLabel,
                                hud.bowAmmoCount,
                            ),
                            textColor = if (hud.bowAmmoCount > 0) ammoColor else CrimsonHeart,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.92f),
                            borderColor = if (hud.bowAmmoCount > 0) ammoColor else CrimsonHeart,
                            tag = "btn_cycle_bow_ammo",
                            onClick = { onCommand(GameCommand.CycleBowAmmo) },
                        )
                    }
                    if (hud.isAimingThrow) {
                        CddaTacticalPill(
                            text = stringResource(R.string.hud_btn_cancel_throw),
                            textColor = CrispIvory,
                            backgroundColor = Color(0xFF7F1D1D),
                            borderColor = CrimsonHeart,
                            borderWidth = 1.75.dp,
                            tag = "btn_cancel_throw_aim",
                            onClick = { onCommand(GameCommand.CancelThrowAim) },
                        )
                    }
                    if (!hud.isHandsOccupied && hud.nearbyLodgedCount > 0) {
                        val pickupLabel = if (hud.nearbyLodgedCount > 1) {
                            stringResource(R.string.hud_pickup_lodged_multi, hud.nearestLodgedLabel.ifBlank { "ITEM" }, hud.nearbyLodgedCount - 1)
                        } else {
                            stringResource(R.string.hud_pickup_lodged, hud.nearestLodgedLabel.ifBlank { "ITEM" })
                        }
                        CddaTacticalPill(
                            text = pickupLabel,
                            textColor = VoidEmerald,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.94f),
                            borderColor = VoidEmerald,
                            tag = "btn_pickup_lodged",
                            onClick = { onCommand(GameCommand.PickupNearestLodgedProjectile) },
                        )
                    }
                    if (tac.heldWeaponReachTiles >= 2) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(ObsidianSlatePanel.copy(alpha = 0.90f))
                                .border(1.dp, Color(0xFF22D3EE), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("cdda_reach_badge"),
                        ) {
                            Text(
                                text = stringResource(R.string.hud_reach_2_tiles),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF22D3EE),
                            )
                        }
                    }
                }
            }
            if (hud.contextPrompt != null || hud.secondaryContextPrompt != null || targetedFurniture != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedVisibility(
                        visible = hud.contextPrompt != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        hud.contextPrompt?.let { prompt ->
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(ObsidianSlatePanel.copy(alpha = 0.94f))
                                    .border(1.5.dp, VoidEmerald, RoundedCornerShape(24.dp))
                                    .testTag("btn_context_action")
                                    .clickable { onCommand(GameCommand.TriggerContextAction) }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(18.dp))
                                Text(prompt.text.asString(), style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                            }
                        }
                    }
                    AnimatedVisibility(
                        visible = hud.secondaryContextPrompt != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        hud.secondaryContextPrompt?.let { prompt ->
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(ObsidianSlatePanel.copy(alpha = 0.94f))
                                    .border(1.5.dp, SolarGold, RoundedCornerShape(24.dp))
                                    .testTag("btn_context_secondary_action")
                                    .clickable { onCommand(GameCommand.TriggerSecondaryContextAction) }
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                val secIcon = if (prompt.kind == ContextActionKind.LISTEN_DOOR) {
                                    Icons.Rounded.Hearing
                                } else {
                                    Icons.Rounded.LocalGasStation
                                }
                                Icon(secIcon, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                                Text(prompt.text.asString(), style = MaterialTheme.typography.labelLarge, color = SolarGold)
                            }
                        }
                    }
                    if (targetedFurniture != null) {
                        CddaTargetedFurnitureStrip(
                            target = targetedFurniture,
                            onCommand = onCommand,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompassBearingStrip(
    compass: CompassHudState,
    onCycleTarget: () -> Unit,
) {
    val accent = Color(compass.targetAccentHex)
    val rel = compass.relativeAngleDeg.coerceIn(-90f, 90f)
    val dirArrow = when {
        rel < -22f -> "◀"
        rel > 22f -> "▶"
        else -> "◆"
    }
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSlatePanel.copy(alpha = 0.90f))
            .border(1.5.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(8.dp))
            .testTag("compass_bearing_strip")
            .clickable(onClick = onCycleTarget)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Rounded.Explore, contentDescription = stringResource(R.string.hud_cd_compass), tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = stringResource(R.string.hud_compass_bearing, compass.targetLabel.uppercase(), dirArrow, compass.distanceBlocks),
            style = MaterialTheme.typography.labelLarge,
            color = CrispIvory,
        )
    }
}

@Composable
private fun WaypointCompassRibbon(
    bearing: OvermapWaypointBearing,
    onClick: () -> Unit,
) {
    val accent = if (bearing.arrived) VoidEmerald else Color(0xFF38BDF8)
    val labelText = if (bearing.arrived) {
        stringResource(R.string.hud_waypoint_compass_arrived, bearing.label.uppercase())
    } else {
        stringResource(R.string.hud_waypoint_compass_label, bearing.label.uppercase(), bearing.distanceMeters)
    }
    Row(
        modifier = Modifier
            .testTag("hud_waypoint_compass")
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(ObsidianSlatePanel.copy(alpha = 0.92f))
                .border(1.5.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Navigation,
                contentDescription = stringResource(R.string.hud_cd_waypoint_compass),
                tint = accent,
                modifier = Modifier
                    .size(16.dp)
                    .rotate(if (bearing.arrived) 0f else bearing.relativeAngleDeg),
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = CrispIvory,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            if (bearing.targetZTier.layerIndex != 0) {
                Text(
                    text = stringResource(R.string.hud_waypoint_compass_tier, bearing.targetZTier.layerIndex),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = SolarGold,
                    modifier = Modifier
                        .background(ObsidianSlateDeep, RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                )
            }
        }
    }
}

@Composable
private fun HudIconButton(
    icon: ImageVector,
    contentDesc: String,
    tag: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSlatePanel)
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .testTag(tag)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = contentDesc, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun TargetCreatureBodyStrip(target: TargetedCreatureHudState) {
    val accent = Color(target.accentHex)
    val hpFraction = (target.hp / target.maxHp.coerceAtLeast(1f)).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlatePanel.copy(alpha = 0.92f), RoundedCornerShape(6.dp))
            .border(1.2.dp, accent.copy(alpha = 0.78f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("hud_target_creature_card"),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = target.name.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = CrispIvory,
                    maxLines = 1,
                    softWrap = false,
                )
                if (target.isCrawler) {
                    Text(
                        text = stringResource(R.string.hud_target_crawler),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = CrispIvory,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_target_crawler_badge")
                            .background(Color(0xFFDC2626), RoundedCornerShape(3.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                }
                if (target.lastHitLabel.isNotBlank()) {
                    Text(
                        text = target.lastHitLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarGold,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            Text(
                text = stringResource(
                    R.string.hud_target_hp_fraction,
                    target.hp.roundToInt(),
                    target.maxHp.roundToInt(),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(ObsidianSlateDeep, RoundedCornerShape(2.dp)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(hpFraction)
                    .background(accent, RoundedCornerShape(2.dp)),
            )
        }
        if (target.segments.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (seg in target.segments) {
                    val isDestroyed = seg.condition == SegmentCondition.DESTROYED
                    val isSevere = seg.condition == SegmentCondition.INJURED && seg.hpRatio < 0.34f
                    val borderColor = when {
                        isDestroyed -> Color(0xFFEF4444).copy(alpha = 0.65f)
                        isSevere -> Color(0xFFEF4444)
                        seg.condition == SegmentCondition.INJURED -> SolarGold
                        else -> VoidEmerald.copy(alpha = 0.65f)
                    }
                    val bgColor = when {
                        isDestroyed -> Color(0xFF1F1215)
                        isSevere -> Color(0xFFEF4444).copy(alpha = 0.22f)
                        seg.condition == SegmentCondition.INJURED -> SolarGold.copy(alpha = 0.16f)
                        else -> ObsidianSlateDeep.copy(alpha = 0.85f)
                    }
                    val textColor = when {
                        isDestroyed -> MutedMist
                        isSevere -> Color(0xFFFCA5A5)
                        seg.condition == SegmentCondition.INJURED -> SolarGold
                        else -> VoidEmerald
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(bgColor, RoundedCornerShape(4.dp))
                            .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                            .padding(vertical = 2.dp)
                            .testTag("hud_target_seg_${seg.zone.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = seg.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = textColor,
                            textDecoration = if (isDestroyed) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CddaTacticalPill(
    text: String,
    textColor: Color,
    backgroundColor: Color,
    borderColor: Color,
    tag: String,
    borderWidth: Dp = 1.25.dp,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .testTag(tag)
            .minimumInteractiveComponentSize()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(backgroundColor)
                .border(borderWidth, borderColor, RoundedCornerShape(15.dp))
                .padding(horizontal = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

