package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MilitaryTech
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
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.HudDrawer
import com.example.game.core.CameraMode
import com.example.game.core.CompassHudState
import com.example.game.core.FishingStateKind
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.game.core.asString
import com.example.ui.theme.ArcaneAmethyst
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
    // Top-left Phase Progress & Stats pill
    Column(
        modifier = Modifier.align(Alignment.TopStart),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier
                .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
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
        val isCdda = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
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
            if (isCdda) {
                val (pillRes, pillBg, pillFg) = when (hud.timeFreezeState) {
                    TimeFreezeState.FROZEN -> Triple(R.string.hud_time_frozen, Color(0xFF0C4A6E), Color(0xFFBAE6FD))
                    TimeFreezeState.WAIT -> Triple(R.string.hud_time_wait, SolarGold, ObsidianSlateDeep)
                    TimeFreezeState.AIR -> Triple(R.string.hud_time_air, ArcaneAmethyst, CrispIvory)
                    TimeFreezeState.ACTION -> Triple(R.string.hud_time_action, VoidEmerald, ObsidianSlateDeep)
                    TimeFreezeState.FLOW, TimeFreezeState.NONE -> Triple(R.string.hud_time_flow, VoidEmerald, ObsidianSlateDeep)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .testTag("hud_time_scale_pill")
                        .background(pillBg, RoundedCornerShape(4.dp))
                        .border(1.dp, if (hud.timeFreezeState == TimeFreezeState.FROZEN) Color(0xFF38BDF8) else Color.Transparent, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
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
                val districtAccent = Color(hud.currentDistrict.accentHex)
                Text(
                    text = hud.currentDistrict.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = districtAccent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_district_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.78f), RoundedCornerShape(4.dp))
                        .border(1.dp, districtAccent.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                Text(
                    text = stringResource(
                        R.string.hud_cdda_stats,
                        hud.cddaSpeed,
                        hud.cddaMoveCost,
                        hud.cddaMoveModeLabel,
                        hud.cddaClockLabel,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_cdda_speed_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.82f), RoundedCornerShape(4.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                val enc = hud.encumbrance
                if (enc.overburdened || enc.overVolume) {
                    val warnRes = when {
                        enc.overburdened && enc.overVolume -> R.string.hud_enc_both
                        enc.overburdened -> R.string.hud_enc_overweight
                        else -> R.string.hud_enc_over_volume
                    }
                    Text(
                        text = stringResource(warnRes),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_enc_warning_pill")
                            .background(Color(0xFFB91C1C), RoundedCornerShape(4.dp))
                            .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                val stealth = hud.stealthState
                val stealthAccent = Color(stealth.alertLevel.accentHex)
                Text(
                    text = if (stealth.unpulpedCorpseCount > 0) {
                        stringResource(
                            R.string.hud_stealth_corpses,
                            stealth.alertLevel.label,
                            stealth.evolutionDay,
                            stealth.unpulpedCorpseCount,
                        )
                    } else {
                        stringResource(
                            R.string.hud_stealth_pill,
                            stealth.alertLevel.label,
                            stealth.evolutionDay,
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = stealthAccent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_stealth_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.84f), RoundedCornerShape(4.dp))
                        .border(1.dp, stealthAccent.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                val body = hud.bodyMedical
                if (body.urgentAlertCount > 0 && body.primaryAlertLabel.isNotBlank()) {
                    val alertAccent = Color(body.primaryAlertAccentHex)
                    Text(
                        text = body.primaryAlertLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_medical_alert_pill")
                            .background(alertAccent.copy(alpha = 0.88f), RoundedCornerShape(4.dp))
                            .border(1.dp, CrispIvory.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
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
            if (!isCdda && hud.animalCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .testTag("hud_animal_count_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Icon(
                        Icons.Rounded.Pets,
                        contentDescription = stringResource(R.string.hud_cd_farm_animals),
                        tint = VoidEmerald,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        stringResource(R.string.common_number, hud.animalCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
            if (!isCdda && hud.gamepadConnected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .testTag("hud_gamepad_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                        .border(1.dp, ArcaneAmethyst, RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Icon(
                        Icons.Rounded.Gamepad,
                        contentDescription = stringResource(R.string.hud_cd_controller_connected),
                        tint = ArcaneAmethyst,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        stringResource(R.string.hud_pad_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = ArcaneAmethyst,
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

    // Top-Center Boss / Dragon Health Bar & Toast
    Column(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .widthIn(max = 320.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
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

    // Top-Right Quick Actions Row (48dp touch targets)
    Row(
        modifier = Modifier.align(Alignment.TopEnd),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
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
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .background(Color(0xFFDC2626), RoundedCornerShape(6.dp))
                            .padding(horizontal = 4.dp),
                    )
                }
            }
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
        HudIconButton(
            icon = Icons.Rounded.AutoAwesome,
            contentDesc = stringResource(R.string.hud_cd_altar_portal),
            tag = "btn_open_altar",
            tint = ArcaneAmethyst,
            onClick = { onToggleDrawer(HudDrawer.ALTAR) },
        )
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

    // Context-sensitive pop-up pill + Targeted Furniture Action Strip OR Blueprint Placement Banner above hotbar
    val activePlacement = hud.activeBlueprintPlacement
    val targetedFurniture = hud.targetedFurnitureActions
    if (activePlacement != null) {
        CddaBlueprintPlacementBanner(
            placement = activePlacement,
            onCommand = onCommand,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
        )
    } else if (hud.contextPrompt != null || targetedFurniture != null) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 96.dp),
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
            if (targetedFurniture != null) {
                CddaTargetedFurnitureStrip(
                    target = targetedFurniture,
                    onCommand = onCommand,
                )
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
