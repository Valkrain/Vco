package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.BleedingLevel
import com.example.game.core.BodyMedicalHudState
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.LimbHealthState
import com.example.game.core.LimbZone
import com.example.game.core.MoraleEntry
import com.example.game.core.StealthHudState
import com.example.game.core.WeatherHudState
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

private val CelInkOutline = Color(0xFF0F172A)
private val HydrationCyan = Color(0xFF38BDF8)

private val TreatmentItemIds = com.example.game.core.CddaSurvivalState.MEDICAL_ITEM_IDS
private val HydrationItemIds = com.example.game.core.CddaSurvivalState.HYDRATION_ITEM_IDS

@Composable
fun BodyMedicalDrawerContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val body = hud.bodyMedical
    val stealth = hud.stealthState
    val defaultZone = remember(body.limbs) {
        body.limbs.firstOrNull { it.needsAttention }?.zone ?: LimbZone.TORSO
    }
    var selectedLimb by remember { mutableStateOf(defaultZone) }
    val selectedState = remember(body.limbs, selectedLimb) {
        body.limbs.firstOrNull { it.zone == selectedLimb } ?: LimbHealthState(selectedLimb)
    }
    val itemCounts = remember(hud.slots) {
        val counts = HashMap<Int, Int>(16)
        for (slot in hud.slots) {
            if (!slot.isEmpty) {
                counts[slot.itemId] = (counts[slot.itemId] ?: 0) + slot.count
            }
        }
        counts
    }

    var activeSection by remember { mutableStateOf("LIMBS") }
    val cbmCount = hud.characterHud.installedBionics.size
    val mutCount = hud.characterHud.mutations.size
    val statusAlertCount = body.urgentAlertCount +
        (if (hud.weather.bodyThermalTier.isHazard || hud.weather.maxWetnessPercent >= 55) 1 else 0) +
        (if (hud.tacticalHud.irradiationMsv >= 15 || hud.tacticalHud.miasmaIntensity > 0.18f || hud.tacticalHud.bileBlindnessSec > 0f) 1 else 0) +
        (if (hud.tacticalHud.filthyWornCount > 0) 1 else 0) +
        (if (hud.tacticalHud.stimulantHud.isWithdrawing || hud.tacticalHud.stimulantHud.isCrashing) 1 else 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("body_medical_drawer"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MedicalSummaryBanner(body = body, stealth = stealth)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val limbsLabel = stringResource(R.string.medical_tab_limbs)
            val statusLabel = stringResource(R.string.medical_tab_status)
            val tabs = listOf(
                Triple("LIMBS", limbsLabel, VoidEmerald),
                Triple("STATUS", if (statusAlertCount > 0) "$statusLabel ($statusAlertCount)" else statusLabel, SolarGold),
                Triple("BIONICS", if (cbmCount > 0) "Bionics ($cbmCount)" else "Bionics", Color(0xFF22D3EE)),
                Triple("MUTATIONS", if (mutCount > 0) "Mutations ($mutCount)" else "Mutations", ArcaneAmethyst),
            )
            tabs.forEach { (key, label, accent) ->
                val selected = activeSection == key
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) accent.copy(alpha = 0.22f) else ObsidianSlateDeep)
                        .border(if (selected) 1.5.dp else 1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
                        .clickable { activeSection = key }
                        .padding(horizontal = 4.dp)
                        .testTag("medical_tab_${key.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) accent else CrispIvory,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSection) {
                "STATUS" -> StatusTabContent(
                    hud = hud,
                    itemCounts = itemCounts,
                    onCommand = onCommand,
                )
                "BIONICS" -> BionicsTabContent(hud = hud, onCommand = onCommand)
                "MUTATIONS" -> MutationsTabContent(hud = hud, onCommand = onCommand)
                else -> {
                    val wideLayout = maxWidth >= 560.dp
                    if (wideLayout) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(0.45f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LimbSilhouettePanel(
                                    limbs = body.limbs,
                                    selected = selectedLimb,
                                    onSelect = { selectedLimb = it },
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .weight(0.55f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState())
                                    .testTag("medical_status_column"),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SelectedLimbTreatmentCard(
                                    limb = selectedState,
                                    itemCounts = itemCounts,
                                    onApply = { itemId ->
                                        onCommand(GameCommand.ApplyMedicalTreatment(itemId, selectedLimb))
                                    },
                                    onCommand = onCommand,
                                )
                                MoraleAndFocusCard(
                                    body = body,
                                    weather = hud.weather,
                                    mental = hud.mentalHud,
                                )
                                SurvivalVitalsAndRestCard(
                                    hud = hud,
                                    itemCounts = itemCounts,
                                    onCommand = onCommand,
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .testTag("medical_status_column"),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LimbSilhouettePanel(
                                limbs = body.limbs,
                                selected = selectedLimb,
                                onSelect = { selectedLimb = it },
                            )
                            SelectedLimbTreatmentCard(
                                limb = selectedState,
                                itemCounts = itemCounts,
                                onApply = { itemId ->
                                    onCommand(GameCommand.ApplyMedicalTreatment(itemId, selectedLimb))
                                },
                                onCommand = onCommand,
                            )
                            MoraleAndFocusCard(
                                body = body,
                                weather = hud.weather,
                                mental = hud.mentalHud,
                            )
                            SurvivalVitalsAndRestCard(
                                hud = hud,
                                itemCounts = itemCounts,
                                onCommand = onCommand,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusTabContent(
    hud: HudSnapshot,
    itemCounts: Map<Int, Int>,
    onCommand: (GameCommand) -> Unit,
) {
    val body = hud.bodyMedical
    val weather = hud.weather
    val stealth = hud.stealthState
    val tac = hud.tacticalHud

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("medical_status_tab_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Alerts & Active Conditions Card
        val alertBorder = if (body.urgentAlertCount > 0) Color(body.primaryAlertAccentHex) else SteelBorder
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.5.dp, alertBorder, RoundedCornerShape(8.dp))
                .padding(10.dp)
                .testTag("status_alerts_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = stringResource(R.string.medical_status_alerts_header),
                style = MaterialTheme.typography.labelLarge,
                color = if (body.urgentAlertCount > 0) Color(body.primaryAlertAccentHex) else VoidEmerald,
                fontWeight = FontWeight.Bold,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (body.urgentAlertCount > 0 && body.primaryAlertLabel.isNotBlank()) {
                    StatusBadgeChip(
                        text = body.primaryAlertLabel,
                        accent = Color(body.primaryAlertAccentHex),
                        tag = "hud_medical_alert_pill",
                    )
                }
                if (tac.bileBlindnessSec > 0f) {
                    StatusBadgeChip(
                        text = stringResource(R.string.hud_bile_pill, tac.bileBlindnessSec.roundToInt().coerceAtLeast(1)),
                        accent = Color(0xFFA3E635),
                        tag = "status_bile_badge",
                    )
                }
                if (tac.miasmaIntensity > 0.18f) {
                    StatusBadgeChip(
                        text = stringResource(
                            if (tac.miasmaProtected) R.string.medical_status_miasma_masked else R.string.medical_status_miasma_active,
                        ),
                        accent = if (tac.miasmaProtected) VoidEmerald else Color(0xFF84CC16),
                        tag = "hud_miasma_pill",
                    )
                }
                if (tac.filthyWornCount > 0) {
                    StatusBadgeChip(
                        text = stringResource(R.string.hud_filthy_worn_pill, tac.filthyWornCount),
                        accent = FilthyBrown,
                        tag = "hud_filthy_pill",
                    )
                }
                val stimHud = tac.stimulantHud
                if (stimHud.isWithdrawing || stimHud.isCrashing || stimHud.isBoosted) {
                    val stimAccent = when {
                        stimHud.isWithdrawing -> CrimsonHeart
                        stimHud.isCrashing -> SolarGold
                        stimHud.adrenalineLevel >= 20 -> Color(0xFFF97316)
                        else -> HydrationCyan
                    }
                    StatusBadgeChip(
                        text = stimHud.statusLabel.uppercase(),
                        accent = stimAccent,
                        tag = "hud_stim_pill",
                    )
                }
                if (body.urgentAlertCount == 0 && tac.bileBlindnessSec <= 0f && tac.miasmaIntensity <= 0.18f &&
                    tac.filthyWornCount == 0 && !tac.stimulantHud.isWithdrawing && !tac.stimulantHud.isCrashing
                ) {
                    StatusBadgeChip(
                        text = stringResource(R.string.medical_status_all_clear),
                        accent = VoidEmerald,
                    )
                }
            }
        }

        // Thermal & Wetness Card
        val thermalAccent = if (weather.bodyThermalTier.isHazard) {
            Color(weather.bodyThermalTier.accentHex)
        } else if (weather.maxWetnessPercent >= 55) {
            HydrationCyan
        } else {
            SteelBorder
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.5.dp, thermalAccent, RoundedCornerShape(8.dp))
                .padding(10.dp)
                .testTag("status_thermal_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.medical_status_thermal_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (thermalAccent == SteelBorder) HydrationCyan else thermalAccent,
                    fontWeight = FontWeight.Bold,
                )
                StatusBadgeChip(
                    text = stringResource(
                        R.string.medical_status_feels_like,
                        weather.bodyThermalTier.label.uppercase(),
                        weather.feelsLikeTempC,
                    ),
                    accent = Color(weather.bodyThermalTier.accentHex),
                    tag = "hud_thermal_pill",
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StatusBadgeChip(
                    text = stringResource(R.string.medical_status_wetness, weather.maxWetnessPercent),
                    accent = if (weather.maxWetnessPercent >= 55) HydrationCyan else MutedMist,
                )
                if (weather.nearHeatSource) {
                    StatusBadgeChip(stringResource(R.string.medical_thermal_fire), SolarGold)
                }
                if (weather.isUnderground) {
                    StatusBadgeChip(stringResource(R.string.medical_thermal_underground), HydrationCyan)
                } else if (weather.isSheltered) {
                    StatusBadgeChip(stringResource(R.string.medical_thermal_sheltered), VoidEmerald)
                }
                if (weather.isDrying || body.isDrying) {
                    StatusBadgeChip(stringResource(R.string.medical_thermal_drying), SolarGold)
                }
            }
        }

        // Stealth & Threat Card
        val stealthAccent = Color(stealth.alertLevel.accentHex)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.5.dp, stealthAccent.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                .padding(10.dp)
                .testTag("status_stealth_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.medical_status_stealth_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = stealthAccent,
                    fontWeight = FontWeight.Bold,
                )
                StatusBadgeChip(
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
                    accent = stealthAccent,
                    tag = "hud_stealth_pill",
                )
            }
            Text(
                text = stringResource(
                    R.string.medical_stealth_summary,
                    stealth.alertLevel.label,
                    stealth.evolutionDay,
                    stealth.activeZombieCount,
                    stealth.unpulpedCorpseCount,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
            val scent = hud.scentHud
            val scentAccent = Color(scent.accentHex)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B1220), RoundedCornerShape(6.dp))
                    .border(1.dp, scentAccent.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("status_scent_row"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.medical_scent_line,
                        scent.label,
                        scent.intensityPercent,
                        scent.windCardinal,
                        scent.windSpeedMps,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = scentAccent,
                    fontWeight = FontWeight.SemiBold,
                )
                if (scent.maskingLabel.isNotBlank()) {
                    Text(
                        text = scent.maskingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = HydrationCyan,
                    )
                }
                if (scent.trackingCount > 0) {
                    Text(
                        text = stringResource(R.string.medical_scent_trackers, scent.trackingCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonHeart,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Blood Volume, Shock, Cardio & Breath Card
        val bloodAccent = Color(body.bloodShockTier.accentHex)
        val bloodBorder = if (body.hasArterialBleed || body.bloodShockTier.isHazard) bloodAccent else SteelBorder
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.5.dp, bloodBorder, RoundedCornerShape(8.dp))
                .padding(10.dp)
                .testTag("blood_volume_card"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.medical_blood_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = bloodAccent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(
                        R.string.medical_blood_value,
                        body.bloodVolumePercent,
                        body.bloodShockTier.label.uppercase(),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = bloodAccent,
                    fontWeight = FontWeight.Bold,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(Color(0xFF1E293B), RoundedCornerShape(4.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((body.bloodVolumePercent / 100f).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(bloodAccent, RoundedCornerShape(4.dp)),
                )
            }
            if (body.hasArterialBleed) {
                Text(
                    text = stringResource(R.string.medical_arterial_warning),
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonHeart,
                    fontWeight = FontWeight.Bold,
                )
            }
            val cardioAccent = Color(body.cardioTier.accentHex)
            val cardioTrendArrow = when {
                body.cardioTrend > 0.01f -> "▲"
                body.cardioTrend < -0.01f -> "▼"
                else -> "▬"
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("cardio_status_row"),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.medical_cardio_row,
                        body.cardio.roundToInt(),
                        body.cardioTier.label.uppercase(),
                        cardioTrendArrow,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = cardioAccent,
                    fontWeight = FontWeight.SemiBold,
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .background(Color(0xFF1E293B), RoundedCornerShape(3.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((body.cardio / 100f).coerceIn(0f, 1f))
                            .fillMaxHeight()
                            .background(cardioAccent, RoundedCornerShape(3.dp)),
                    )
                }
            }
            if (hud.waterDiveHud.inWater) {
                val breath = hud.waterDiveHud
                val breathAccent = when {
                    breath.breathRatio <= 0.25f || breath.isSinking -> CrimsonHeart
                    breath.breathRatio <= 0.55f -> SolarGold
                    else -> HydrationCyan
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("breath_status_row"),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = stringResource(
                            R.string.medical_breath_row,
                            breath.breathSeconds.roundToInt(),
                            breath.maxBreathSeconds.roundToInt(),
                            if (breath.isSinking) stringResource(R.string.medical_breath_sinking) else "",
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = breathAccent,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .background(Color(0xFF1E293B), RoundedCornerShape(3.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(breath.breathRatio.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(breathAccent, RoundedCornerShape(3.dp)),
                        )
                    }
                }
            }
        }

        MetabolismStatusCard(metabolism = hud.metabolismHud)

        if (hud.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
            RadiationAndHazardsCard(
                hud = hud,
                itemCounts = itemCounts,
                onCommand = onCommand,
            )
            FilthyGearHygieneCard(
                hud = hud,
                onCommand = onCommand,
            )
            StimulantsAndDependenceCard(
                hud = hud,
                onCommand = onCommand,
            )
            TraitGearCard(
                hud = hud,
                onCommand = onCommand,
            )
            IllnessDiagnosisCard(
                hud = hud,
                onCommand = onCommand,
            )
        }
    }
}

@Composable
private fun MetabolismStatusCard(
    metabolism: com.example.game.core.CddaMetabolismHudState,
) {
    val borderAccent = if (metabolism.hasActiveWarning) SolarGold else SteelBorder
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
            .border(1.dp, borderAccent, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("metabolism_status_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "Metabolism & Nutrition",
            style = MaterialTheme.typography.titleSmall,
            color = CrispIvory,
            fontWeight = FontWeight.Bold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MetabolismBadge(
                label = metabolism.weightTier.label,
                color = Color(metabolism.weightTier.accentHex),
                modifier = Modifier.weight(1f),
                tag = "metabolism_weight_badge",
            )
            MetabolismBadge(
                label = "Vit ${metabolism.vitamins.toInt()}%",
                color = Color(metabolism.vitaminTier.accentHex),
                modifier = Modifier.weight(1f),
                tag = "metabolism_vitamin_badge",
            )
            MetabolismBadge(
                label = metabolism.dependencyTier.label,
                color = Color(metabolism.dependencyTier.accentHex),
                modifier = Modifier.weight(1f),
                tag = "metabolism_dependency_badge",
            )
        }
        if (metabolism.infectionStage != com.example.game.core.InfectionStage.NONE) {
            Text(
                text = "Infection: ${metabolism.infectionStage.label}",
                style = MaterialTheme.typography.labelMedium,
                color = Color(metabolism.infectionStage.accentHex),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("metabolism_infection_alert"),
            )
        }
        if (metabolism.hasFoodPoisoning) {
            Text(
                text = "Food Poisoning (${metabolism.foodPoisoningSeconds}s) — Take Charcoal Tabs",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFF84CC16),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("metabolism_food_poisoning_alert"),
            )
        }
        if (metabolism.hasParasites) {
            Text(
                text = "Parasites (${metabolism.parasiteSeverity}%) — Take Antiparasitic Meds",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFA855F7),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("metabolism_parasites_alert"),
            )
        }
        if (metabolism.warningTip.isNotEmpty()) {
            Text(
                text = metabolism.warningTip,
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
                modifier = Modifier.testTag("metabolism_warning_tip"),
            )
        }
    }
}

@Composable
private fun RadiationAndHazardsCard(
    hud: HudSnapshot,
    itemCounts: Map<Int, Int>,
    onCommand: (GameCommand) -> Unit,
) {
    val tac = hud.tacticalHud
    val radColor = Color(tac.radiationTier.accentHex)
    val pbCount = itemCounts[ItemId.PRUSSIAN_BLUE] ?: 0
    val kiCount = itemCounts[ItemId.POTASSIUM_IODIDE] ?: 0
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(
                1.5.dp,
                if (tac.irradiationMsv >= 25 || tac.bileBlindnessSec > 0f) radColor else SteelBorder,
                RoundedCornerShape(8.dp),
            )
            .padding(10.dp)
            .testTag("radiation_hazard_card"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.medical_rad_header),
                style = MaterialTheme.typography.labelLarge,
                color = radColor,
                fontWeight = FontWeight.Bold,
            )
            StatusBadgeChip(
                text = stringResource(R.string.medical_rad_accumulated, tac.irradiationMsv, tac.radiationTier.label),
                accent = radColor,
                tag = "medical_radiation_badge",
            )
        }
        Text(
            text = if (tac.hasGeigerCounter) {
                stringResource(R.string.medical_rad_ambient_geiger, tac.ambientRadMsvPerHr)
            } else {
                stringResource(R.string.medical_rad_geiger_missing)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (tac.hasGeigerCounter && tac.ambientRadMsvPerHr > 0) Color(0xFFA3E635) else MutedMist,
        )
        if (tac.iodineProtected) {
            StatusBadgeChip(
                text = stringResource(R.string.medical_rad_iodine_shield),
                accent = HydrationCyan,
                tag = "medical_iodine_shield_badge",
            )
        }
        if (tac.bileBlindnessSec > 0f) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.medical_rad_bile_active, tac.bileBlindnessSec.roundToInt().coerceAtLeast(1)),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA3E635),
                    fontWeight = FontWeight.Bold,
                )
                Button(
                    onClick = { onCommand(GameCommand.WipeBile) },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFA3E635), contentColor = ObsidianSlateDeep),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_medical_wipe_bile"),
                ) {
                    Text(stringResource(R.string.medical_btn_wipe_eyes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MedicalActionButton(
                itemId = ItemId.PRUSSIAN_BLUE,
                label = ItemRegistry.nameOf(ItemId.PRUSSIAN_BLUE),
                count = pbCount,
                tag = "btn_prussian_blue",
                onClick = { onCommand(GameCommand.TakePrussianBlue) },
                modifier = Modifier.weight(1f),
            )
            MedicalActionButton(
                itemId = ItemId.POTASSIUM_IODIDE,
                label = ItemRegistry.nameOf(ItemId.POTASSIUM_IODIDE),
                count = kiCount,
                tag = "btn_potassium_iodide",
                onClick = { onCommand(GameCommand.TakePotassiumIodide) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun FilthyGearHygieneCard(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val tac = hud.tacticalHud
    val hasFilthy = tac.filthyTotalCount > 0
    val accent = if (tac.filthyWornCount > 0) FilthyBrown else if (hasFilthy) SolarGold else VoidEmerald
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, if (hasFilthy) accent else SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("filthy_hygiene_card"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.medical_hygiene_header),
                style = MaterialTheme.typography.labelLarge,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            StatusBadgeChip(
                text = if (hasFilthy) {
                    stringResource(R.string.medical_hygiene_filthy_badge, tac.filthyTotalCount, tac.filthyWornCount)
                } else {
                    stringResource(R.string.medical_hygiene_clean_badge)
                },
                accent = accent,
                tag = "medical_hygiene_badge",
            )
        }
        Text(
            text = stringResource(if (hasFilthy) R.string.medical_hygiene_penalty_hint else R.string.medical_hygiene_clean_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )
        if (hasFilthy) {
            if (!tac.canWashFilthyNow && tac.washBlockedReason.isNotBlank()) {
                Text(
                    text = tac.washBlockedReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("medical_wash_blocked_reason"),
                )
            }
            Button(
                onClick = { onCommand(GameCommand.WashFilthyGarment(-1)) },
                enabled = tac.canWashFilthyNow,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_wash_filthy_gear"),
            ) {
                Text(
                    text = stringResource(R.string.medical_btn_wash_filthy),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StimulantsAndDependenceCard(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val stim = hud.tacticalHud.stimulantHud
    val accent = when {
        stim.isWithdrawing -> CrimsonHeart
        stim.isCrashing -> SolarGold
        stim.adrenalineLevel > 0 -> Color(0xFFF97316)
        stim.caffeineLevel > 0 -> Color(0xFF84CC16)
        stim.painkillerLevel > 0 -> HydrationCyan
        else -> SteelBorder
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, accent, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("stimulants_card"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.medical_stim_header),
                style = MaterialTheme.typography.labelLarge,
                color = if (accent == SteelBorder) HydrationCyan else accent,
                fontWeight = FontWeight.Bold,
            )
            StatusBadgeChip(
                text = stim.statusLabel.uppercase(),
                accent = if (accent == SteelBorder) VoidEmerald else accent,
                tag = "medical_stim_status_badge",
            )
        }
        if (stim.isCrashing || stim.isWithdrawing) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (stim.isCrashing) {
                    StatusBadgeChip(
                        text = stringResource(R.string.medical_stim_crash_badge, stim.crashSecondsRemaining),
                        accent = SolarGold,
                        tag = "medical_stim_crash_badge",
                    )
                }
                if (stim.isWithdrawing) {
                    StatusBadgeChip(
                        text = stringResource(R.string.medical_stim_withdrawal_badge, stim.withdrawalSeverity),
                        accent = CrimsonHeart,
                        tag = "medical_stim_withdrawal_badge",
                    )
                }
            }
        }
        VitalBarRow(
            label = stringResource(R.string.medical_stim_caffeine_bar, stim.caffeineTolerance),
            valueText = "${stim.caffeineLevel}%",
            progress = (stim.caffeineLevel / 100f).coerceIn(0f, 1f),
            accent = Color(0xFF84CC16),
        )
        VitalBarRow(
            label = stringResource(R.string.medical_stim_painkiller_bar, stim.painkillerTolerance),
            valueText = "${stim.painkillerLevel}%",
            progress = (stim.painkillerLevel / 100f).coerceIn(0f, 1f),
            accent = HydrationCyan,
        )
        VitalBarRow(
            label = stringResource(R.string.medical_stim_adrenaline_bar, stim.adrenalineTolerance),
            valueText = "${stim.adrenalineLevel}%",
            progress = (stim.adrenalineLevel / 100f).coerceIn(0f, 1f),
            accent = Color(0xFFF97316),
        )
        Text(
            text = stringResource(R.string.medical_stim_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MedicalActionButton(
                itemId = ItemId.BREWED_COFFEE,
                label = ItemRegistry.nameOf(ItemId.BREWED_COFFEE),
                count = stim.coffeeCount,
                tag = "btn_use_coffee",
                onClick = { onCommand(GameCommand.ConsumeStimulant(ItemId.BREWED_COFFEE)) },
                modifier = Modifier.weight(1f),
            )
            MedicalActionButton(
                itemId = ItemId.ENERGY_DRINK,
                label = ItemRegistry.nameOf(ItemId.ENERGY_DRINK),
                count = stim.energyDrinkCount,
                tag = "btn_use_energy_drink",
                onClick = { onCommand(GameCommand.ConsumeStimulant(ItemId.ENERGY_DRINK)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            MedicalActionButton(
                itemId = ItemId.PAINKILLERS,
                label = ItemRegistry.nameOf(ItemId.PAINKILLERS),
                count = stim.painkillerCount,
                tag = "btn_use_painkillers",
                onClick = { onCommand(GameCommand.ConsumeStimulant(ItemId.PAINKILLERS)) },
                modifier = Modifier.weight(1f),
            )
            MedicalActionButton(
                itemId = ItemId.COMBAT_STIM_INJECTOR,
                label = ItemRegistry.nameOf(ItemId.COMBAT_STIM_INJECTOR),
                count = stim.combatStimCount,
                tag = "btn_use_combat_stim",
                onClick = { onCommand(GameCommand.ConsumeStimulant(ItemId.COMBAT_STIM_INJECTOR)) },
                modifier = Modifier.weight(1f),
            )
        }
        // Classic CDDA expanded substances: Alcohol, Nicotine, Opioids, Amphetamines
        val expanded = stim.profiles.filter {
            it.substance == com.example.game.core.StimSubstance.NICOTINE ||
                it.substance == com.example.game.core.StimSubstance.ALCOHOL ||
                it.substance == com.example.game.core.StimSubstance.OPIOID ||
                it.substance == com.example.game.core.StimSubstance.AMPHETAMINE
        }
        expanded.forEach { row ->
            VitalBarRow(
                label = "${row.substance.label} (Tol ${row.tolerancePercent}% · Dep ${row.dependencePercent}%${if (row.withdrawalPercent >= 12) " · WD ${row.withdrawalPercent}%" else ""})",
                valueText = "${row.activePercent}%",
                progress = (row.activePercent / 100f).coerceIn(0f, 1f),
                accent = Color(row.substance.accentHex),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            expanded.forEach { row ->
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ConsumeStimulant(row.quickUseItemId)) },
                    enabled = row.inventoryCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_use_sub_${row.substance.id}"),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = "${row.substance.label} (${row.inventoryCount})",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (row.inventoryCount > 0) Color(row.substance.accentHex) else MutedMist,
                    )
                }
            }
        }
    }
}

@Composable
private fun MetabolismBadge(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    tag: String,
) {
    Box(
        modifier = modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .border(1.dp, color.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MedicalSummaryBanner(
    body: BodyMedicalHudState,
    stealth: StealthHudState,
) {
    val healthAccent = limbRatioColor(body.overallHealthPercent / 100f, broken = false)
    val painAccent = Color(body.painTier.accentHex)
    val stealthAccent = Color(stealth.alertLevel.accentHex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatusBadgeChip(
                text = stringResource(R.string.medical_overall_health, body.overallHealthPercent),
                accent = healthAccent,
                tag = "medical_overall_health_badge",
            )
            StatusBadgeChip(
                text = stringResource(R.string.medical_pain_badge, body.pain, body.painTier.label),
                accent = painAccent,
                tag = "medical_pain_badge",
            )
            if (body.painRelief > 0) {
                StatusBadgeChip(
                    text = stringResource(R.string.medical_pain_relief, body.painRelief),
                    accent = HydrationCyan,
                )
            }
            if (body.systemicInfectionPercent > 0) {
                StatusBadgeChip(
                    text = stringResource(R.string.medical_infection_badge, body.systemicInfectionPercent),
                    accent = ArcaneAmethyst,
                    tag = "medical_infection_badge",
                )
            }
            if (body.tinnitusSeconds > 0) {
                StatusBadgeChip(
                    text = stringResource(R.string.medical_tinnitus_badge, body.tinnitusSeconds),
                    accent = Color(0xFFF59E0B),
                    tag = "medical_tinnitus_badge",
                )
            }
            if (body.earplugsActive) {
                StatusBadgeChip(
                    text = stringResource(R.string.medical_earplugs_badge),
                    accent = Color(0xFF22D3EE),
                    tag = "medical_earplugs_badge",
                )
            }
            if (body.grabbedSeconds > 0.05f) {
                StatusBadgeChip(
                    text = stringResource(R.string.medical_grabbed_badge),
                    accent = CrimsonHeart,
                )
            }
        }
        Text(
            text = stringResource(
                R.string.medical_stealth_summary,
                stealth.alertLevel.label,
                stealth.evolutionDay,
                stealth.activeZombieCount,
                stealth.unpulpedCorpseCount,
            ),
            style = MaterialTheme.typography.labelSmall,
            color = stealthAccent,
            modifier = Modifier.testTag("medical_stealth_summary"),
        )
    }
}

@Composable
private fun LimbSilhouettePanel(
    limbs: List<LimbHealthState>,
    selected: LimbZone,
    onSelect: (LimbZone) -> Unit,
) {
    val limbByZone = remember(limbs) { limbs.associateBy { it.zone } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.medical_silhouette_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )

        // Interactive Cel-Shaded 6-Limb Silhouette (48dp+ touch overlays over crisp Canvas art)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .width(190.dp)
                    .height(210.dp),
            ) {
                drawCelHumanoidSilhouette(
                    limbByZone = limbByZone,
                    selected = selected,
                )
            }

            // Accessible 48dp+ hit zones positioned over the silhouette limbs
            Column(
                modifier = Modifier.width(204.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                LimbHitTarget(
                    state = limbByZone[LimbZone.HEAD] ?: LimbHealthState(LimbZone.HEAD),
                    onClick = { onSelect(LimbZone.HEAD) },
                    modifier = Modifier.size(width = 64.dp, height = 52.dp),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LimbHitTarget(
                        state = limbByZone[LimbZone.LEFT_ARM] ?: LimbHealthState(LimbZone.LEFT_ARM),
                        onClick = { onSelect(LimbZone.LEFT_ARM) },
                        modifier = Modifier.size(width = 56.dp, height = 76.dp),
                    )
                    LimbHitTarget(
                        state = limbByZone[LimbZone.TORSO] ?: LimbHealthState(LimbZone.TORSO),
                        onClick = { onSelect(LimbZone.TORSO) },
                        modifier = Modifier.size(width = 72.dp, height = 76.dp),
                    )
                    LimbHitTarget(
                        state = limbByZone[LimbZone.RIGHT_ARM] ?: LimbHealthState(LimbZone.RIGHT_ARM),
                        onClick = { onSelect(LimbZone.RIGHT_ARM) },
                        modifier = Modifier.size(width = 56.dp, height = 76.dp),
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LimbHitTarget(
                        state = limbByZone[LimbZone.LEFT_LEG] ?: LimbHealthState(LimbZone.LEFT_LEG),
                        onClick = { onSelect(LimbZone.LEFT_LEG) },
                        modifier = Modifier.size(width = 62.dp, height = 78.dp),
                    )
                    LimbHitTarget(
                        state = limbByZone[LimbZone.RIGHT_LEG] ?: LimbHealthState(LimbZone.RIGHT_LEG),
                        onClick = { onSelect(LimbZone.RIGHT_LEG) },
                        modifier = Modifier.size(width = 62.dp, height = 78.dp),
                    )
                }
            }
        }

        // 2x3 Quick-Select Limb Status Grid
        val rows = remember(limbs) { limbs.chunked(2) }
        for (pair in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (limb in pair) {
                    LimbStatusTile(
                        limb = limb,
                        selected = limb.zone == selected,
                        onClick = { onSelect(limb.zone) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun LimbHitTarget(
    state: LimbHealthState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pct = (state.ratio * 100f).roundToInt()
    val cd = stringResource(R.string.medical_cd_limb_zone, state.zone.label, pct)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .semantics { contentDescription = cd }
            .testTag("limb_canvas_${state.zone.shortLabel.lowercase()}")
            .clickable(onClick = onClick),
    )
}

@Composable
private fun LimbStatusTile(
    limb: LimbHealthState,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hpColor = limbRatioColor(limb.ratio, limb.isBroken)
    val borderColor = if (selected) SolarGold else if (limb.needsAttention) CrimsonHeart.copy(alpha = 0.75f) else SteelBorder
    val pct = (limb.ratio * 100f).roundToInt()

    Column(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) ObsidianSlatePanel else ObsidianSlateDeep)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(6.dp))
            .testTag("limb_select_${limb.zone.shortLabel.lowercase()}")
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = limb.zone.label,
                style = MaterialTheme.typography.labelMedium,
                color = CrispIvory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$pct%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = hpColor,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(CelInkOutline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(limb.ratio)
                    .background(hpColor, RoundedCornerShape(2.dp)),
            )
        }
        val wetPct = limb.wetness.roundToInt().coerceIn(0, 100)
        val thermalText = if (wetPct >= 5) {
            stringResource(R.string.medical_limb_temp_wet, limb.temperatureC, wetPct)
        } else {
            stringResource(R.string.medical_limb_temp, limb.temperatureC)
        }
        Text(
            text = thermalText,
            style = MaterialTheme.typography.labelSmall,
            color = limbThermalColor(limb.temperatureC, wetPct),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("limb_thermal_${limb.zone.shortLabel.lowercase()}"),
        )
        val tagText = buildLimbShortCondition(limb)
        if (tagText.isNotEmpty()) {
            Text(
                text = tagText,
                style = MaterialTheme.typography.labelSmall,
                color = if (limb.bleeding != BleedingLevel.NONE || limb.isBroken) CrimsonHeart else SolarGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedLimbTreatmentCard(
    limb: LimbHealthState,
    itemCounts: Map<Int, Int>,
    onApply: (Int) -> Unit,
    onCommand: (GameCommand) -> Unit,
) {
    val hpColor = limbRatioColor(limb.ratio, limb.isBroken)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.medical_treatments_header, limb.zone.label.uppercase()),
                style = MaterialTheme.typography.labelLarge,
                color = SolarGold,
            )
            Text(
                text = stringResource(R.string.medical_limb_hp_fraction, limb.currentHp.roundToInt(), limb.maxHp.roundToInt()),
                style = MaterialTheme.typography.labelLarge,
                color = hpColor,
            )
        }

        // Wound Condition Badges
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (limb.bleeding != BleedingLevel.NONE) {
                StatusBadgeChip(limb.bleeding.label.uppercase(), CrimsonHeart)
            }
            if (limb.hasDeepBite) {
                StatusBadgeChip(stringResource(R.string.medical_status_deep_bite).uppercase(), SolarGold)
            }
            if (limb.isInfected) {
                StatusBadgeChip(stringResource(R.string.medical_status_infected).uppercase(), ArcaneAmethyst)
            }
            if (limb.isBroken) {
                val labelRes = if (limb.isSplinted) R.string.medical_status_splinted else R.string.medical_status_broken
                StatusBadgeChip(stringResource(labelRes).uppercase(), if (limb.isSplinted) HydrationCyan else CrimsonHeart)
            }
            val selectedWetPct = limb.wetness.roundToInt().coerceIn(0, 100)
            val selectedThermalLabel = if (selectedWetPct >= 5) {
                stringResource(R.string.medical_limb_temp_wet, limb.temperatureC, selectedWetPct)
            } else {
                stringResource(R.string.medical_limb_temp, limb.temperatureC)
            }
            StatusBadgeChip(
                text = selectedThermalLabel,
                accent = limbThermalColor(limb.temperatureC, selectedWetPct),
                tag = "selected_limb_thermal_badge",
            )
            if (limb.isBandaged) {
                StatusBadgeChip(stringResource(R.string.medical_status_bandaged).uppercase(), VoidEmerald)
            }
            if (!limb.needsAttention && !limb.isBandaged) {
                StatusBadgeChip(stringResource(R.string.medical_status_healthy).uppercase(), VoidEmerald)
            }
        }

        if (limb.bleeding == BleedingLevel.ARTERIAL && !limb.tourniquetApplied) {
            Text(
                text = stringResource(R.string.medical_arterial_warning),
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonHeart,
                fontWeight = FontWeight.Bold,
            )
        }
        if (limb.tourniquetApplied) {
            val tqWarn = limb.tourniquetDamageActive ||
                limb.tourniquetElapsedSec >= com.example.game.core.CddaSurvivalState.TOURNIQUET_SAFE_SECONDS * 0.75f
            val tqColor = if (tqWarn) CrimsonHeart else SolarGold
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(
                        R.string.medical_tq_timer,
                        limb.tourniquetElapsedSec.roundToInt(),
                        com.example.game.core.CddaSurvivalState.TOURNIQUET_SAFE_SECONDS.roundToInt(),
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = tqColor,
                    fontWeight = FontWeight.Bold,
                )
                if (limb.tourniquetDamageActive) {
                    Text(
                        text = stringResource(R.string.medical_tq_necrosis),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonHeart,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        // Dedicated Arterial / Hemostasis Quick Controls (48dp touch targets)
        val tqCount = itemCounts[ItemId.TOURNIQUET] ?: 0
        val hemoCount = itemCounts[ItemId.HEMOSTATIC_POWDER] ?: 0
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!limb.tourniquetApplied) {
                Button(
                    onClick = { onCommand(GameCommand.ApplyTourniquet(limb.zone)) },
                    enabled = tqCount > 0 && (limb.bleeding == BleedingLevel.ARTERIAL || limb.bleeding == BleedingLevel.HEAVY),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonHeart.copy(alpha = 0.25f),
                        contentColor = CrimsonHeart,
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("btn_apply_tourniquet"),
                ) {
                    Text(
                        text = stringResource(R.string.medical_btn_tourniquet, tqCount),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            } else {
                Button(
                    onClick = { onCommand(GameCommand.RemoveTourniquet(limb.zone)) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolarGold.copy(alpha = 0.28f),
                        contentColor = SolarGold,
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("btn_remove_tourniquet"),
                ) {
                    Text(
                        text = stringResource(R.string.medical_btn_remove_tq),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                    )
                }
            }
            Button(
                onClick = { onCommand(GameCommand.ApplyHemostatic(limb.zone)) },
                enabled = hemoCount > 0 && limb.bleeding != BleedingLevel.NONE,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VoidEmerald.copy(alpha = 0.24f),
                    contentColor = VoidEmerald,
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_apply_hemostatic"),
            ) {
                Text(
                    text = stringResource(R.string.medical_btn_hemostatic, hemoCount),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            Button(
                onClick = { onCommand(GameCommand.CauterizeLimb(limb.zone)) },
                enabled = limb.bleeding != BleedingLevel.NONE,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFB923C).copy(alpha = 0.24f),
                    contentColor = Color(0xFFFB923C),
                ),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_cauterize_limb"),
            ) {
                Text(
                    text = stringResource(R.string.medical_btn_cauterize),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }

        // Treatment Action Grid (48dp+ touch targets)
        val rows = remember { TreatmentItemIds.chunked(3) }
        for (rowIds in rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (itemId in rowIds) {
                    val count = itemCounts[itemId] ?: 0
                    val name = ItemRegistry.get(itemId)?.name ?: "Med"
                    MedicalActionButton(
                        itemId = itemId,
                        label = name,
                        count = count,
                        tag = "btn_med_$itemId",
                        onClick = { onApply(itemId) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoraleAndFocusCard(
    body: BodyMedicalHudState,
    weather: WeatherHudState,
    mental: com.example.game.core.MentalHudState = com.example.game.core.MentalHudState(),
) {
    val moraleSigned = if (body.morale > 0) "+${body.morale}" else "${body.morale}"
    val moraleAccent = when {
        body.morale >= 10 -> VoidEmerald
        body.morale <= -10 -> CrimsonHeart
        body.morale < 0 -> SolarGold
        else -> CrispIvory
    }
    val focusAccent = when {
        body.focus >= 120 -> VoidEmerald
        body.focus >= 85 -> HydrationCyan
        body.focus >= 55 -> SolarGold
        else -> CrimsonHeart
    }
    val thermalAccent = Color(weather.bodyThermalTier.accentHex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("body_morale_focus_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.medical_morale_focus_header),
                style = MaterialTheme.typography.labelLarge,
                color = ArcaneAmethyst,
            )
            StatusBadgeChip(
                text = "${mental.threshold.label.uppercase()} · ${stringResource(R.string.medical_morale_signed, moraleSigned)}",
                accent = Color(mental.threshold.accentHex),
                tag = "body_morale_badge",
            )
        }

        if (mental.blocksCraftAndRead) {
            Text(
                text = mental.refusalReason,
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonHeart,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CrimsonHeart.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                    .border(1.dp, CrimsonHeart.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                    .padding(6.dp)
                    .testTag("morale_refusal_banner"),
            )
        }
        if (mental.guiltSeconds > 0 || mental.hallucinationIntensity >= 25) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (mental.guiltSeconds > 0) {
                    StatusBadgeChip("GUILT ${mental.guiltSeconds}s", SolarGold, tag = "morale_guilt_badge")
                }
                if (mental.hallucinationIntensity >= 25) {
                    StatusBadgeChip("HALLUCINATIONS ${mental.hallucinationIntensity}%", ArcaneAmethyst, tag = "morale_hallucination_badge")
                }
            }
        }

        VitalBarRow(
            label = stringResource(R.string.medical_focus_xp_badge, body.focus, body.focusXpMultiplier),
            valueText = "${body.focus}/200",
            progress = (body.focus / 200f).coerceIn(0f, 1f),
            accent = focusAccent,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            StatusBadgeChip(
                text = "${weather.bodyThermalTier.label.uppercase()} · ${weather.feelsLikeTempC}°C",
                accent = thermalAccent,
                tag = "body_thermal_tier_badge",
            )
            if (weather.nearHeatSource) {
                StatusBadgeChip(stringResource(R.string.medical_thermal_fire), SolarGold)
            }
            if (weather.isUnderground) {
                StatusBadgeChip(stringResource(R.string.medical_thermal_underground), HydrationCyan)
            } else if (weather.isSheltered) {
                StatusBadgeChip(stringResource(R.string.medical_thermal_sheltered), VoidEmerald)
            }
            if (weather.isDrying || body.isDrying) {
                StatusBadgeChip(stringResource(R.string.medical_thermal_drying), SolarGold)
            }
        }

        if (body.moraleEntries.isEmpty()) {
            Text(
                text = stringResource(R.string.medical_morale_empty_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                body.moraleEntries.forEach { entry ->
                    MoraleMoodletChip(entry)
                }
            }
        }
    }
}

@Composable
private fun MoraleMoodletChip(entry: MoraleEntry) {
    val accent = if (entry.bonus >= 0) VoidEmerald else Color(entry.category.accentHex)
    val signed = if (entry.bonus >= 0) "+${entry.bonus}" else "${entry.bonus}"
    val mins = (entry.remainingSeconds / 60f).roundToInt().coerceAtLeast(1)
    StatusBadgeChip(
        text = "${entry.label} $signed (${mins}m)",
        accent = accent,
        tag = "morale_moodlet_${entry.id}",
    )
}

@Composable
private fun SurvivalVitalsAndRestCard(
    hud: HudSnapshot,
    itemCounts: Map<Int, Int>,
    onCommand: (GameCommand) -> Unit,
) {
    val body = hud.bodyMedical
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.medical_vitals_header),
            style = MaterialTheme.typography.labelLarge,
            color = HydrationCyan,
        )

        VitalBarRow(
            label = stringResource(R.string.medical_vital_thirst, body.thirstTier.label),
            valueText = "${body.thirst.roundToInt()}%",
            progress = (body.thirst / 100f).coerceIn(0f, 1f),
            accent = Color(body.thirstTier.accentHex),
        )
        VitalBarRow(
            label = stringResource(R.string.medical_vital_hunger),
            valueText = "${hud.hunger.roundToInt()}/20",
            progress = (hud.hunger / 20f).coerceIn(0f, 1f),
            accent = SolarGold,
        )
        VitalBarRow(
            label = stringResource(R.string.medical_vital_fatigue, body.fatigueTier.label),
            valueText = "${body.fatigue.roundToInt()}%",
            progress = (body.fatigue / 100f).coerceIn(0f, 1f),
            accent = Color(body.fatigueTier.accentHex),
        )
        VitalBarRow(
            label = stringResource(R.string.medical_vital_weariness, body.wearinessTier.label),
            valueText = "${body.weariness.roundToInt()}%",
            progress = (body.weariness / 100f).coerceIn(0f, 1f),
            accent = Color(body.wearinessTier.accentHex),
        )

        Text(
            text = stringResource(R.string.medical_hydration_header),
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (drinkId in HydrationItemIds) {
                val count = itemCounts[drinkId] ?: 0
                val name = ItemRegistry.get(drinkId)?.name ?: "Drink"
                MedicalActionButton(
                    itemId = drinkId,
                    label = name,
                    count = count,
                    tag = "btn_drink_$drinkId",
                    onClick = { onCommand(GameCommand.DrinkHydration(drinkId)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val sqAccent = Color(body.sleepQualityTier.accentHex)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(sqAccent.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                .border(1.dp, sqAccent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("medical_sleep_quality_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(
                    R.string.medical_sleep_quality,
                    body.sleepQualityTier.label,
                    body.sleepQualityScore,
                ),
                style = MaterialTheme.typography.labelSmall,
                color = sqAccent,
                fontWeight = FontWeight.Bold,
            )
            if (body.sleepQualitySummary.isNotBlank()) {
                Text(
                    text = body.sleepQualitySummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!body.canSleepSafely && body.sleepBlockedReason.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CrimsonHeart.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                    .border(1.dp, CrimsonHeart.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
                    .testTag("medical_sleep_blocked_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(Icons.Rounded.Warning, contentDescription = null, tint = CrimsonHeart, modifier = Modifier.size(16.dp))
                Text(
                    text = body.sleepBlockedReason,
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                )
            }
        } else {
            Text(
                text = stringResource(R.string.medical_sleep_safe_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = { onCommand(GameCommand.RestOrSleep(1f)) },
                enabled = body.canSleepSafely,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_rest_1h"),
            ) {
                Icon(Icons.Rounded.Hotel, contentDescription = null, tint = HydrationCyan, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.medical_rest_1h), style = MaterialTheme.typography.labelLarge, color = CrispIvory)
            }
            Button(
                onClick = { onCommand(GameCommand.RestOrSleep(8f)) },
                enabled = body.canSleepSafely,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_sleep_8h"),
            ) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.medical_sleep_8h), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun MedicalActionButton(
    itemId: Int,
    label: String,
    count: Int,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val enabled = count > 0
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) ObsidianSlatePanel else ObsidianSlateDeep)
            .border(1.dp, if (enabled) VoidEmerald.copy(alpha = 0.65f) else SteelBorder.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
            .alpha(if (enabled) 1f else 0.45f)
            .testTag(tag)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        PixelItemIcon(itemId = itemId, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = CrispIvory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = stringResource(R.string.medical_item_count, count),
                style = MaterialTheme.typography.labelSmall,
                color = if (enabled) SolarGold else MutedMist,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun VitalBarRow(
    label: String,
    valueText: String,
    progress: Float,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = CrispIvory)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(CelInkOutline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(accent, RoundedCornerShape(3.dp)),
            )
        }
    }
}

@Composable
private fun StatusBadgeChip(
    text: String,
    accent: Color,
    tag: String? = null,
) {
    val base = Modifier
        .background(accent.copy(alpha = 0.18f), RoundedCornerShape(4.dp))
        .border(1.dp, accent.copy(alpha = 0.8f), RoundedCornerShape(4.dp))
        .padding(horizontal = 6.dp, vertical = 2.dp)
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = accent,
        fontWeight = FontWeight.Bold,
        modifier = if (tag != null) base.testTag(tag) else base,
    )
}

private fun limbRatioColor(ratio: Float, broken: Boolean): Color = when {
    broken || ratio <= 0.01f -> CrimsonHeart
    ratio >= 0.75f -> VoidEmerald
    ratio >= 0.42f -> SolarGold
    else -> Color(0xFFFB7185)
}

private fun limbThermalColor(tempC: Float, wetPct: Int): Color = when {
    tempC <= 33.5f -> Color(0xFF60A5FA)
    tempC <= 35.5f -> HydrationCyan
    tempC >= 39.5f -> CrimsonHeart
    tempC >= 38.4f -> SolarGold
    wetPct >= 35 -> HydrationCyan
    else -> MutedMist
}

private fun buildLimbShortCondition(limb: LimbHealthState): String {
    val parts = ArrayList<String>(3)
    if (limb.bleeding == BleedingLevel.ARTERIAL) parts.add("ART BLD")
    else if (limb.bleeding == BleedingLevel.HEAVY) parts.add("HVY BLD")
    else if (limb.bleeding == BleedingLevel.LIGHT) parts.add("BLEED")
    if (limb.tourniquetApplied) parts.add("TQ")
    if (limb.isInfected) parts.add("INFECT")
    else if (limb.hasDeepBite) parts.add("BITE")
    if (limb.isBroken) parts.add(if (limb.isSplinted) "SPLINT" else "BROKEN")
    else if (limb.isBandaged) parts.add("BAND")
    return parts.joinToString(" · ")
}

private fun DrawScope.drawCelHumanoidSilhouette(
    limbByZone: Map<LimbZone, LimbHealthState>,
    selected: LimbZone,
) {
    val cx = size.width * 0.5f
    val outline = Stroke(width = 3.2f)
    val selectedStroke = Stroke(width = 4.2f)

    fun drawZoneBox(zone: LimbZone, left: Float, top: Float, w: Float, h: Float, radius: Float) {
        val state = limbByZone[zone] ?: LimbHealthState(zone)
        val fill = limbRatioColor(state.ratio, state.isBroken)
        val isSel = zone == selected
        val r = CornerRadius(radius, radius)

        // Base cel fill
        drawRoundRect(color = fill.copy(alpha = 0.86f), topLeft = Offset(left, top), size = Size(w, h), cornerRadius = r)
        // Top-left cel specular sheen
        drawRoundRect(
            color = Color.White.copy(alpha = 0.18f),
            topLeft = Offset(left + 3f, top + 3f),
            size = Size((w - 6f).coerceAtLeast(2f), (h * 0.28f).coerceAtLeast(2f)),
            cornerRadius = CornerRadius(radius * 0.6f, radius * 0.6f),
        )
        // Dark cel ink outline
        drawRoundRect(color = CelInkOutline, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = r, style = outline)
        if (isSel) {
            drawRoundRect(
                color = SolarGold,
                topLeft = Offset(left - 3f, top - 3f),
                size = Size(w + 6f, h + 6f),
                cornerRadius = CornerRadius(radius + 2f, radius + 2f),
                style = selectedStroke,
            )
        }
        // Wound markers
        if (state.bleeding != BleedingLevel.NONE) {
            drawCircle(color = CrimsonHeart, radius = 5.5f, center = Offset(left + w - 7f, top + 8f))
            drawCircle(color = CelInkOutline, radius = 5.5f, center = Offset(left + w - 7f, top + 8f), style = Stroke(1.8f))
        }
        if (state.isInfected || state.hasDeepBite) {
            val biteColor = if (state.isInfected) ArcaneAmethyst else SolarGold
            drawCircle(color = biteColor, radius = 5f, center = Offset(left + 8f, top + h - 8f))
        }
        if (state.isSplinted) {
            drawLine(
                color = HydrationCyan,
                start = Offset(left + 4f, top + h * 0.5f),
                end = Offset(left + w - 4f, top + h * 0.5f),
                strokeWidth = 4f,
            )
        }
    }

    val headW = size.width * 0.24f
    val headH = size.height * 0.21f
    val torsoW = size.width * 0.32f
    val torsoH = size.height * 0.34f
    val armW = size.width * 0.15f
    val armH = size.height * 0.33f
    val legW = size.width * 0.15f
    val legH = size.height * 0.36f

    val headTop = size.height * 0.03f
    val torsoTop = headTop + headH + size.height * 0.025f
    val legTop = torsoTop + torsoH + size.height * 0.025f

    drawZoneBox(LimbZone.HEAD, cx - headW * 0.5f, headTop, headW, headH, 12f)
    drawZoneBox(LimbZone.TORSO, cx - torsoW * 0.5f, torsoTop, torsoW, torsoH, 10f)
    drawZoneBox(LimbZone.LEFT_ARM, cx - torsoW * 0.5f - armW - 7f, torsoTop + 2f, armW, armH, 9f)
    drawZoneBox(LimbZone.RIGHT_ARM, cx + torsoW * 0.5f + 7f, torsoTop + 2f, armW, armH, 9f)
    drawZoneBox(LimbZone.LEFT_LEG, cx - torsoW * 0.5f + 1f, legTop, legW, legH, 9f)
    drawZoneBox(LimbZone.RIGHT_LEG, cx + torsoW * 0.5f - legW - 1f, legTop, legW, legH, 9f)
}
