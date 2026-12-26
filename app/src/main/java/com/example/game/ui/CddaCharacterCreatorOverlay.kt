package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.CddaCharacterBuild
import com.example.game.core.CddaCharacterCreatorTarget
import com.example.game.core.CddaProfessionId
import com.example.game.core.CddaTraitId
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CharacterCreationMode
import com.example.game.core.SurvivorNameGenerator
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

private enum class CreatorSectionTab(val label: String) {
    IDENTITY("Identity & Stats"),
    PROFESSION("Profession"),
    TRAITS("Traits"),
    UNLOCKS("Unlocks"),
}

private val CddaCyan = Color(0xFF38BDF8)

/**
 * Full-screen pre-entry CDDA Character Creator shown before creating any new CDDA world
 * or before adding a new survivor into an existing persistent CDDA world.
 */
@Composable
fun CddaCharacterCreatorOverlay(
    target: CddaCharacterCreatorTarget,
    onCancel: () -> Unit,
    onLaunch: (CddaCharacterBuild) -> Unit,
) {
    BackHandler(onBack = onCancel)

    var build by remember(target) {
        mutableStateOf(
            CddaCharacterBuild(
                characterName = SurvivorNameGenerator.randomName(),
                creationMode = CharacterCreationMode.POINT_BUY,
                strength = CddaCharacterBuild.BASE_STAT,
                dexterity = CddaCharacterBuild.BASE_STAT,
                intelligence = CddaCharacterBuild.BASE_STAT,
                perception = CddaCharacterBuild.BASE_STAT,
                profession = CddaProfessionId.EVACUEE,
                traits = emptySet(),
            ),
        )
    }
    var activeTab by remember { mutableStateOf(CreatorSectionTab.IDENTITY) }

    val pointsLeft = remember(build) { build.pointsRemaining() }
    val effective = remember(build) { build.computeEffectiveStats() }
    val negativeRefund = remember(build) { build.negativeTraitRefund() }
    val canLaunch = remember(build) { build.isValidToLaunch() }
    val budgetColor = when {
        build.creationMode == CharacterCreationMode.FREEFORM -> ArcaneAmethyst
        build.creationMode == CharacterCreationMode.PRESET -> CddaCyan
        pointsLeft < 0 -> CrimsonHeart
        pointsLeft == 0 -> VoidEmerald
        else -> SolarGold
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        ObsidianSlateDeep,
                        Color(0xFF0A1624),
                        ObsidianSlateDeep,
                    ),
                ),
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp)
            .testTag("cdda_character_creator_overlay"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .background(ObsidianSlate, RoundedCornerShape(12.dp))
                .border(1.5.dp, CddaCyan.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = CddaCyan,
                    modifier = Modifier.size(26.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.creator_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val subtitle = when (target) {
                        is CddaCharacterCreatorTarget.NewWorld ->
                            target.customWorldName?.takeIf { it.isNotBlank() }
                                ?.let { stringResource(R.string.creator_subtitle_new_world_named, it) }
                                ?: stringResource(R.string.creator_subtitle_new_world)
                        is CddaCharacterCreatorTarget.ExistingWorld ->
                            stringResource(R.string.creator_subtitle_existing_world, target.worldName, target.dayNumber)
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = CddaCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Box(
                    modifier = Modifier
                        .background(budgetColor.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                        .border(1.5.dp, budgetColor, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("creator_points_badge"),
                ) {
                    Text(
                        text = when (build.creationMode) {
                            CharacterCreationMode.POINT_BUY -> stringResource(R.string.creator_pts_remaining, pointsLeft)
                            CharacterCreationMode.PRESET -> stringResource(R.string.creator_mode_preset_badge)
                            CharacterCreationMode.FREEFORM -> stringResource(R.string.creator_mode_freeform_badge)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = budgetColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
                IconButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("btn_creator_close"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_cancel),
                        tint = CrispIvory,
                    )
                }
            }

            // 3-way Creation Mode switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CharacterCreationMode.entries.forEach { mode ->
                    val selected = build.creationMode == mode
                    val accent = when (mode) {
                        CharacterCreationMode.POINT_BUY -> SolarGold
                        CharacterCreationMode.PRESET -> CddaCyan
                        CharacterCreationMode.FREEFORM -> ArcaneAmethyst
                    }
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) accent.copy(alpha = 0.22f) else ObsidianSlateDeep)
                            .border(if (selected) 2.dp else 1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                build = when (mode) {
                                    CharacterCreationMode.PRESET -> CddaCharacterBuild.fromPreset(
                                        profession = build.profession,
                                        characterName = build.characterName,
                                        mode = CharacterCreationMode.PRESET,
                                    )
                                    CharacterCreationMode.POINT_BUY -> build.copy(creationMode = mode).withStatClamped()
                                    CharacterCreationMode.FREEFORM -> build.copy(creationMode = mode)
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("creator_mode_${mode.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) accent else CrispIvory,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = mode.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) ObsidianSlateDeep else MutedMist,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(if (selected) accent else SteelSurface, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
            }

            // Section Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CreatorSectionTab.entries.forEach { tab ->
                    val active = activeTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) VoidEmerald.copy(alpha = 0.20f) else ObsidianSlateDeep)
                            .border(if (active) 1.5.dp else 1.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp))
                            .clickable { activeTab = tab }
                            .testTag("creator_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        val badgeSuffix = when {
                            tab == CreatorSectionTab.TRAITS && build.traits.isNotEmpty() -> " (${build.traits.size})"
                            tab == CreatorSectionTab.UNLOCKS && build.selectedWorldUnlocks.isNotEmpty() -> " (${build.selectedWorldUnlocks.size})"
                            else -> ""
                        }
                        Text(
                            text = "${tab.label}$badgeSuffix",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) VoidEmerald else CrispIvory,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Active Section Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                    .padding(10.dp),
            ) {
                when (activeTab) {
                    CreatorSectionTab.IDENTITY -> IdentityAndStatsSection(
                        build = build,
                        onNameChange = { name ->
                            if (name.length <= 24) build = build.copy(characterName = name)
                        },
                        onRandomName = {
                            build = build.copy(characterName = SurvivorNameGenerator.randomName())
                        },
                        onStatDelta = { stat, delta ->
                            build = when (stat) {
                                "STR" -> build.withStatClamped(str = build.strength + delta)
                                "DEX" -> build.withStatClamped(dex = build.dexterity + delta)
                                "INT" -> build.withStatClamped(intl = build.intelligence + delta)
                                else -> build.withStatClamped(per = build.perception + delta)
                            }
                        },
                        effectiveCarryWeight = CddaWeightAndEncumbrance.formatWeight(effective.carryWeightCapacityGrams),
                        meleePct = (effective.meleeDamageMultiplier * 100f).roundToInt(),
                        dodgePct = (effective.dodgeBonus * 100f).roundToInt(),
                        spreadPct = (effective.rangedSpreadMultiplier * 100f).roundToInt(),
                        studyPct = (effective.studySpeedMultiplier * 100f).roundToInt(),
                        noisePct = (effective.noiseMultiplier * 100f).roundToInt(),
                        hpPct = (effective.limbHpMultiplier * 100f).roundToInt(),
                    )
                    CreatorSectionTab.PROFESSION -> ProfessionSection(
                        selected = build.profession,
                        creationMode = build.creationMode,
                        onSelectProfession = { prof ->
                            build = if (build.creationMode == CharacterCreationMode.PRESET) {
                                CddaCharacterBuild.fromPreset(
                                    profession = prof,
                                    characterName = build.characterName,
                                    mode = CharacterCreationMode.PRESET,
                                )
                            } else {
                                build.copy(profession = prof)
                            }
                        },
                    )
                    CreatorSectionTab.TRAITS -> TraitsSection(
                        build = build,
                        negativeRefund = negativeRefund,
                        onToggleTrait = { trait ->
                            build = build.toggleTrait(trait)
                        },
                    )
                    CreatorSectionTab.UNLOCKS -> WorldUnlocksSection(
                        target = target,
                        build = build,
                        onToggleUnlock = { key ->
                            val next = build.selectedWorldUnlocks.toMutableSet()
                            if (!next.add(key)) next.remove(key)
                            build = build.copy(selectedWorldUnlocks = next)
                        },
                    )
                }
            }

            // Footer summary & Launch CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${build.characterName.ifBlank { "Unnamed" }} · ${build.profession.label}",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val unlockSuffix = if (build.selectedWorldUnlocks.isNotEmpty()) " · ${build.selectedWorldUnlocks.size} unlocks" else ""
                    val summaryLine = "STR ${build.strength} · DEX ${build.dexterity} · INT ${build.intelligence} · PER ${build.perception} · ${build.traits.size} traits$unlockSuffix"
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!canLaunch && build.creationMode == CharacterCreationMode.POINT_BUY) CrimsonHeart else MutedMist,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_creator_cancel"),
                ) {
                    Text(stringResource(R.string.action_cancel), color = MutedMist)
                }
                Button(
                    onClick = { onLaunch(build.copy(characterName = build.characterName.trim())) },
                    enabled = canLaunch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoidEmerald,
                        contentColor = ObsidianSlateDeep,
                        disabledContainerColor = SteelSurface,
                        disabledContentColor = MutedMist,
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_launch_cdda_character"),
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.creator_launch_survivor),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun IdentityAndStatsSection(
    build: CddaCharacterBuild,
    onNameChange: (String) -> Unit,
    onRandomName: () -> Unit,
    onStatDelta: (String, Int) -> Unit,
    effectiveCarryWeight: String,
    meleePct: Int,
    dodgePct: Int,
    spreadPct: Int,
    studyPct: Int,
    noisePct: Int,
    hpPct: Int,
) {
    val lo = build.minStatForMode()
    val hi = build.maxStatForMode()
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_identity_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "name_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = build.characterName,
                    onValueChange = onNameChange,
                    singleLine = true,
                    label = { Text(stringResource(R.string.creator_name_label)) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = CrispIvory,
                        unfocusedTextColor = CrispIvory,
                        focusedBorderColor = CddaCyan,
                        unfocusedBorderColor = SteelBorder,
                        focusedLabelColor = CddaCyan,
                        unfocusedLabelColor = MutedMist,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("input_creator_name"),
                )
                IconButton(
                    onClick = onRandomName,
                    modifier = Modifier
                        .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                        .border(1.dp, SolarGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                        .testTag("btn_creator_random_name"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = stringResource(R.string.creator_cd_random_name),
                        tint = SolarGold,
                    )
                }
            }
        }
        item(key = "stat_str") {
            StatStepperRow(
                code = "STR",
                title = "Strength",
                value = build.strength,
                minVal = lo,
                maxVal = hi,
                accent = Color(0xFFFB7185),
                effectNote = "Carry $effectiveCarryWeight · Melee ${meleePct}% · HP ${hpPct}%",
                onMinus = { onStatDelta("STR", -1) },
                onPlus = { onStatDelta("STR", +1) },
            )
        }
        item(key = "stat_dex") {
            StatStepperRow(
                code = "DEX",
                title = "Dexterity",
                value = build.dexterity,
                minVal = lo,
                maxVal = hi,
                accent = VoidEmerald,
                effectNote = "Dodge ${if (dodgePct >= 0) "+$dodgePct" else "$dodgePct"}% · Craft & Melee finesse",
                onMinus = { onStatDelta("DEX", -1) },
                onPlus = { onStatDelta("DEX", +1) },
            )
        }
        item(key = "stat_int") {
            StatStepperRow(
                code = "INT",
                title = "Intelligence",
                value = build.intelligence,
                minVal = lo,
                maxVal = hi,
                accent = CddaCyan,
                effectNote = "Study speed ${studyPct}% · Skill XP & crafting odds",
                onMinus = { onStatDelta("INT", -1) },
                onPlus = { onStatDelta("INT", +1) },
            )
        }
        item(key = "stat_per") {
            StatStepperRow(
                code = "PER",
                title = "Perception",
                value = build.perception,
                minVal = lo,
                maxVal = hi,
                accent = SolarGold,
                effectNote = "Gun spread ${spreadPct}% · Noise ${noisePct}%",
                onMinus = { onStatDelta("PER", -1) },
                onPlus = { onStatDelta("PER", +1) },
            )
        }
    }
}

@Composable
private fun StatStepperRow(
    code: String,
    title: String,
    value: Int,
    minVal: Int,
    maxVal: Int,
    accent: Color,
    effectNote: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    val costNext = CddaCharacterBuild.statPointCost(value + 1) - CddaCharacterBuild.statPointCost(value)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .width(46.dp)
                .background(accent.copy(alpha = 0.18f), RoundedCornerShape(6.dp))
                .border(1.dp, accent, RoundedCornerShape(6.dp))
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(code, style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.ExtraBold)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = CrispIvory, fontWeight = FontWeight.Bold)
            Text(effectNote, style = MaterialTheme.typography.labelSmall, color = MutedMist, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(
            onClick = onMinus,
            enabled = value > minVal,
            modifier = Modifier
                .size(48.dp)
                .background(SteelSurface, RoundedCornerShape(6.dp))
                .testTag("btn_stat_${code.lowercase()}_minus"),
        ) {
            Icon(Icons.Rounded.Remove, contentDescription = "Decrease $title", tint = if (value > minVal) CrispIvory else MutedMist)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(34.dp)) {
            Text(
                text = "$value",
                style = MaterialTheme.typography.titleMedium,
                color = CrispIvory,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.testTag("text_stat_${code.lowercase()}_val"),
            )
            Text(
                text = "+${costNext}pt",
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        }
        IconButton(
            onClick = onPlus,
            enabled = value < maxVal,
            modifier = Modifier
                .size(48.dp)
                .background(accent.copy(alpha = 0.22f), RoundedCornerShape(6.dp))
                .testTag("btn_stat_${code.lowercase()}_plus"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Increase $title", tint = if (value < maxVal) accent else MutedMist)
        }
    }
}

@Composable
private fun ProfessionSection(
    selected: CddaProfessionId,
    creationMode: CharacterCreationMode,
    onSelectProfession: (CddaProfessionId) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_prof_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(CddaProfessionId.entries, key = { it.name }) { prof ->
            val active = prof == selected
            val accent = Color(prof.accentHex)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) accent.copy(alpha = 0.16f) else ObsidianSlatePanel)
                    .border(if (active) 2.dp else 1.dp, if (active) accent else SteelBorder, RoundedCornerShape(8.dp))
                    .clickable { onSelectProfession(prof) }
                    .padding(10.dp)
                    .testTag("creator_prof_${prof.name.lowercase()}"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (active) Icons.Rounded.Check else Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(prof.label, style = MaterialTheme.typography.titleMedium, color = CrispIvory, fontWeight = FontWeight.Bold)
                    }
                    val costLabel = when {
                        creationMode == CharacterCreationMode.FREEFORM -> "FREE"
                        creationMode == CharacterCreationMode.PRESET -> "PRESET"
                        prof.pointCost == 0 -> "0 PTS"
                        else -> "${prof.pointCost} PTS"
                    }
                    Text(
                        text = costLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(accent, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(prof.tagline, style = MaterialTheme.typography.bodySmall, color = MutedMist)
                val skillsText = prof.startingSkills.entries.joinToString(" · ") { "${it.key.label} ${it.value}" }
                Text(
                    text = "Skills: $skillsText  ·  ${prof.startingClothing.size} worn layers  ·  ${prof.startingGear.size} gear items",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                )
            }
        }
    }
}

@Composable
private fun TraitsSection(
    build: CddaCharacterBuild,
    negativeRefund: Int,
    onToggleTrait: (CddaTraitId) -> Unit,
) {
    val positives = remember { CddaTraitId.entries.filter { it.isPositive } }
    val negatives = remember { CddaTraitId.entries.filter { !it.isPositive } }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_traits_list"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "hdr_pos") {
            Text(
                text = "POSITIVE TRAITS (SPEND POINTS)",
                style = MaterialTheme.typography.labelLarge,
                color = VoidEmerald,
                fontWeight = FontWeight.Bold,
            )
        }
        items(positives, key = { it.name }) { trait ->
            TraitRowCard(
                trait = trait,
                selected = build.hasTrait(trait),
                conflicts = build.conflictsFor(trait),
                onToggle = { onToggleTrait(trait) },
            )
        }
        item(key = "hdr_neg") {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "NEGATIVE TRAITS (GAIN POINTS)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color(0xFFFB7185),
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Refund: +$negativeRefund / +${CddaCharacterBuild.MAX_NEGATIVE_TRAIT_REFUND} max",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        items(negatives, key = { it.name }) { trait ->
            TraitRowCard(
                trait = trait,
                selected = build.hasTrait(trait),
                conflicts = build.conflictsFor(trait),
                onToggle = { onToggleTrait(trait) },
            )
        }
    }
}

@Composable
private fun TraitRowCard(
    trait: CddaTraitId,
    selected: Boolean,
    conflicts: Set<CddaTraitId>,
    onToggle: () -> Unit,
) {
    val accent = if (trait.isPositive) VoidEmerald else Color(0xFFFB7185)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else ObsidianSlatePanel)
            .border(if (selected) 2.dp else 1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("creator_trait_${trait.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.Check else if (conflicts.isNotEmpty()) Icons.Rounded.Warning else Icons.Rounded.Add,
            contentDescription = null,
            tint = if (selected) accent else if (conflicts.isNotEmpty()) SolarGold else MutedMist,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(trait.label, style = MaterialTheme.typography.labelLarge, color = CrispIvory, fontWeight = FontWeight.Bold)
            Text(trait.summary, style = MaterialTheme.typography.labelSmall, color = MutedMist)
            if (conflicts.isNotEmpty() && !selected) {
                Text(
                    text = "Replaces: ${conflicts.joinToString(", ") { it.label }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SolarGold,
                )
            }
        }
        val costText = if (trait.isPositive) "-${trait.pointCost}" else "+${-trait.pointCost}"
        Text(
            text = "$costText PT",
            style = MaterialTheme.typography.labelSmall,
            color = ObsidianSlateDeep,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier
                .background(accent, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun WorldUnlocksSection(
    target: CddaCharacterCreatorTarget,
    build: CddaCharacterBuild,
    onToggleUnlock: (String) -> Unit,
) {
    val ledger = (target as? CddaCharacterCreatorTarget.ExistingWorld)?.worldUnlockLedger
    val options = remember(ledger) { ledger?.availableOptions().orEmpty() }

    if (target !is CddaCharacterCreatorTarget.ExistingWorld) {
        Box(
            modifier = Modifier.fillMaxSize().testTag("creator_unlocks_empty_new_world"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "World Unlocks persist per world. Discover CBMs, serums, and tech rigs in play to unlock them for future survivors here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMist,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }

    if (options.isEmpty()) {
        Box(
            modifier = Modifier.fillMaxSize().testTag("creator_unlocks_empty_existing"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "No tech discovered in ${target.worldName} yet. Install CBMs, inject serums, or build power rigs to unlock them for future survivors.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMist,
                modifier = Modifier.padding(16.dp),
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("creator_unlocks_list"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(vertical = 2.dp),
    ) {
        items(options, key = { it.key }) { opt ->
            val selected = opt.key in build.selectedWorldUnlocks
            val accent = Color(opt.accentHex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) accent.copy(alpha = 0.20f) else ObsidianSlatePanel)
                    .border(if (selected) 2.dp else 1.dp, if (selected) accent else SteelBorder, RoundedCornerShape(8.dp))
                    .clickable { onToggleUnlock(opt.key) }
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("creator_unlock_${opt.key.replace(':', '_').lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Add,
                    contentDescription = null,
                    tint = if (selected) accent else MutedMist,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${opt.category.label}: ${opt.label}",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = opt.summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                    )
                }
                val costLabel = if (build.creationMode == CharacterCreationMode.FREEFORM) "FREE" else "-${opt.pointCost} PT"
                Text(
                    text = costLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .background(accent, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                )
            }
        }
    }
}

