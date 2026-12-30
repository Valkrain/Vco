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
import com.example.game.core.CompassHudState
import com.example.game.core.ContextActionKind
import com.example.game.core.FishingStateKind
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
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
    var telemetryExpanded by remember { mutableStateOf(false) }
    var telemetryExpanded by remember { mutableStateOf(false) }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .testTag("hud_top_telemetry_toggle")
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .background(ObsidianSlatePanel.copy(alpha = 0.90f))
                        .border(
                            1.dp,
                            if (telemetryExpanded) Color(0xFF38BDF8) else SteelBorder,
                            RoundedCornerShape(6.dp),
                        )
                        .clickable { telemetryExpanded = !telemetryExpanded }
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (telemetryExpanded) R.string.hud_top_telemetry_less else R.string.hud_top_telemetry_more,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (telemetryExpanded) Color(0xFF38BDF8) else CrispIvory,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                    )
                    Icon(
                        imageVector = if (telemetryExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = stringResource(R.string.hud_cd_top_telemetry_toggle),
                        tint = if (telemetryExpanded) Color(0xFF38BDF8) else MutedMist,
                        modifier = Modifier.size(14.dp),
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
                val w = hud.weather
                val weatherAccent = Color(w.weather.accentHex)
                val microTag = when {
                    w.nearHeatSource -> stringResource(R.string.hud_weather_tag_fire)
                    w.isUnderground -> stringResource(R.string.hud_weather_tag_sub)
                    w.isSheltered -> stringResource(R.string.hud_weather_tag_shelter)
                    else -> ""
                }
                val weatherText = if (microTag.isNotEmpty()) {
                    stringResource(
                        R.string.hud_weather_pill_tag,
                        w.season.shortLabel,
                        w.weather.shortLabel,
                        w.feelsLikeTempC,
                        microTag,
                    )
                } else {
                    stringResource(
                        R.string.hud_weather_pill,
                        w.season.shortLabel,
                        w.weather.shortLabel,
                        w.feelsLikeTempC,
                    )
                }
                Text(
                    text = weatherText,
                    style = MaterialTheme.typography.labelSmall,
                    color = weatherAccent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .testTag("hud_weather_pill")
                        .background(ObsidianSlateDeep.copy(alpha = 0.84f), RoundedCornerShape(4.dp))
                        .border(1.dp, weatherAccent.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
                if (hud.isHaulingCorpse) {
                    Text(
                        text = if (hud.hauledCorpseLabel.isNotBlank()) "HAULING ${hud.hauledCorpseLabel.uppercase()}" else "HAULING",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_hauling_pill")
                            .background(Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (hud.spottedTrapWarning.isNotBlank()) {
                    val distStr = "%.1fm".format(hud.spottedTrapDistanceM)
                    Text(
                        text = "TRAP: ${hud.spottedTrapWarning} ($distStr)",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_trap_spotted_pill")
                            .background(SolarGold, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
                if (w.bodyThermalTier.isHazard || w.maxWetnessPercent >= 55) {
                    val thermalAccent = if (w.bodyThermalTier.isHazard) {
                        Color(w.bodyThermalTier.accentHex)
                    } else {
                        Color(0xFF38BDF8)
                    }
                    val thermalLabel = when {
                        w.bodyThermalTier.isHazard && w.maxWetnessPercent >= 25 -> stringResource(
                            R.string.hud_thermal_wet_pill,
                            w.bodyThermalTier.shortLabel,
                            w.maxWetnessPercent,
                        )
                        w.bodyThermalTier.isHazard -> w.bodyThermalTier.shortLabel
                        else -> stringResource(R.string.hud_wet_only_pill, w.maxWetnessPercent)
                    }
                    Text(
                        text = thermalLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_thermal_pill")
                            .background(thermalAccent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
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
                val topTac = hud.tacticalHud
                val showRadPill = (topTac.hasGeigerCounter && topTac.ambientRadMsvPerHr > 0) ||
                    topTac.irradiationMsv >= 15 || topTac.iodineProtected
                if (showRadPill) {
                    val radAccent = if (topTac.irradiationMsv >= 25) {
                        Color(topTac.radiationTier.accentHex)
                    } else if (topTac.ambientRadMsvPerHr > 0) {
                        Color(0xFFA3E635)
                    } else {
                        Color(0xFF38BDF8)
                    }
                    val radText = when {
                        topTac.irradiationMsv >= 15 && topTac.hasGeigerCounter && topTac.ambientRadMsvPerHr > 0 ->
                            stringResource(R.string.hud_rad_geiger_msv, topTac.irradiationMsv, topTac.ambientRadMsvPerHr)
                        topTac.irradiationMsv >= 15 ->
                            stringResource(R.string.hud_rad_msv, topTac.irradiationMsv)
                        topTac.hasGeigerCounter && topTac.ambientRadMsvPerHr > 0 ->
                            stringResource(R.string.hud_geiger_ambient, topTac.ambientRadMsvPerHr)
                        else -> stringResource(R.string.hud_rad_iodine_pill)
                    }
                    Text(
                        text = radText,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_radiation_pill")
                            .background(radAccent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (topTac.miasmaIntensity > 0.18f) {
                    val miasmaColor = if (topTac.miasmaProtected) VoidEmerald else Color(0xFF84CC16)
                    Text(
                        text = stringResource(
                            if (topTac.miasmaProtected) R.string.hud_miasma_mask_pill else R.string.hud_miasma_pill,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_miasma_pill")
                            .background(miasmaColor, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (topTac.bileBlindnessSec > 0f) {
                    Text(
                        text = stringResource(R.string.hud_bile_pill, topTac.bileBlindnessSec.roundToInt().coerceAtLeast(1)),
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
                if (topTac.filthyWornCount > 0) {
                    Text(
                        text = stringResource(R.string.hud_filthy_worn_pill, topTac.filthyWornCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_filthy_pill")
                            .background(Color(0xFF84CC16), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                val stimHud = topTac.stimulantHud
                if (stimHud.isWithdrawing || stimHud.isCrashing || stimHud.isBoosted) {
                    val stimAccent = when {
                        stimHud.isWithdrawing -> CrimsonHeart
                        stimHud.isCrashing -> SolarGold
                        stimHud.adrenalineLevel >= 20 -> Color(0xFFF97316)
                        else -> Color(0xFF38BDF8)
                    }
                    Text(
                        text = stimHud.statusLabel.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_stim_pill")
                            .background(stimAccent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                val activeMa = topTac.activeMartialArt
                if (activeMa != null && topTac.lastTechniqueLabel.isNotBlank()) {
                    val maAccent = Color(topTac.lastTechniqueAccentHex)
                    Text(
                        text = "${activeMa.shortLabel} · ${topTac.lastTechniqueLabel.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_martial_art_pill")
                            .background(maAccent, RoundedCornerShape(4.dp))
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
        if (isCdda) {
            AnimatedVisibility(
                visible = telemetryExpanded,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                val w = hud.weather
                val topTac = hud.tacticalHud
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hud_top_telemetry_details"),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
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
                            .background(ObsidianSlateDeep.copy(alpha = 0.86f), RoundedCornerShape(4.dp))
                            .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                    Text(
                        text = "${w.windDirectionLabel} ${w.windSpeedKmh} km/h",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBAE6FD),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .testTag("hud_wind_pill")
                            .background(ObsidianSlateDeep.copy(alpha = 0.86f), RoundedCornerShape(4.dp))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    val activeMa = topTac.activeMartialArt
                    if (activeMa != null && topTac.lastTechniqueLabel.isBlank()) {
                        val maAccent = Color(activeMa.accentHex)
                        Text(
                            text = activeMa.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = maAccent,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .testTag("hud_martial_art_pill")
                                .background(ObsidianSlateDeep.copy(alpha = 0.86f), RoundedCornerShape(4.dp))
                                .border(1.dp, maAccent.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    if (topTac.nearbyWildCount > 0) {
                        Text(
                            text = stringResource(R.string.hud_wild_nearby_pill, topTac.nearbyWildCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFA3E635),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .testTag("hud_wild_nearby_pill")
                                .background(ObsidianSlateDeep.copy(alpha = 0.86f), RoundedCornerShape(4.dp))
                                .border(1.dp, Color(0xFF84CC16).copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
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
                    if (tac.wearingHolster) {
                        CddaTacticalPill(
                            text = tac.holsteredItemName.ifBlank { stringResource(R.string.hud_holster) },
                            textColor = VoidEmerald,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = VoidEmerald,
                            tag = "cdda_holster_button",
                            onClick = { onCommand(GameCommand.QuickDrawHolster) },
                        )
                    }
                    if (tac.wearingSheath) {
                        CddaTacticalPill(
                            text = tac.sheathedItemName.ifBlank { stringResource(R.string.hud_sheath) },
                            textColor = VoidEmerald,
                            backgroundColor = ObsidianSlatePanel.copy(alpha = 0.90f),
                            borderColor = VoidEmerald,
                            tag = "cdda_sheath_button",
                            onClick = { onCommand(GameCommand.QuickDrawSheath) },
                        )
                    }
                    // Close-quarters Shove
                    CddaTacticalPill(
                        text = stringResource(R.string.hud_shove),
                        textColor = if (tac.shoveCooldown > 0f) MutedMist else Color(0xFFF97316),
                        backgroundColor = ObsidianSlatePanel.copy(alpha = if (tac.shoveCooldown > 0f) 0.55f else 0.90f),
                        borderColor = if (tac.shoveCooldown > 0f) MutedMist else Color(0xFFF97316),
                        tag = "cdda_shove_button",
                        enabled = tac.shoveCooldown <= 0f,
                        onClick = { onCommand(GameCommand.PerformShove) },
                    )
                    // Active Block / Timed Parry guard toggle
                    CddaTacticalPill(
                        text = if (tac.isBlocking) stringResource(R.string.hud_blocking) else stringResource(R.string.hud_block),
                        textColor = if (tac.isBlocking) CrispIvory else Color(0xFF22D3EE),
                        backgroundColor = if (tac.isBlocking) Color(0xFF0E7490) else ObsidianSlatePanel.copy(alpha = 0.90f),
                        borderColor = Color(0xFF22D3EE),
                        borderWidth = if (tac.isBlocking) 1.75.dp else 1.25.dp,
                        tag = "cdda_block_button",
                        onClick = { onCommand(GameCommand.ToggleBlock) },
                    )
                    if (tac.armedC4Count > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF7C2D12))
                                .border(1.25.dp, Color(0xFFF97316), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("cdda_c4_armed_badge"),
                        ) {
                            Text(
                                text = stringResource(R.string.hud_c4_armed, tac.armedC4Count),
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispIvory,
                            )
                        }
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

