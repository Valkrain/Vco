package com.example.game.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.MilitaryTech
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SportsMartialArts
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.ItemRegistry
import com.example.game.core.MartialArtStyleId
import com.example.game.core.ProficiencyHudEntry
import com.example.game.core.SkillCategory
import com.example.game.core.SkillHudEntry
import com.example.game.core.WorldMode
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

@Composable
internal fun SkillsOverlayContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit = {},
) {
    val isCdda = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
    val categories = SkillCategory.entries
    var specialTab by remember { mutableStateOf<String?>(null) } // "CHARACTER", "MARTIAL_ARTS", or null
    var selectedCategory by remember { mutableStateOf(SkillCategory.CRAFTING) }
    val selectedIndex = when {
        isCdda && specialTab == "CHARACTER" -> 0
        isCdda && specialTab == "MARTIAL_ARTS" -> 1
        else -> categories.indexOf(selectedCategory).coerceAtLeast(0) + (if (isCdda) 2 else 0)
    }

    val totalLevels = remember(hud.skills) { hud.skills.sumOf { it.level } }
    val masteredCount = remember(hud.proficiencies) { hud.proficiencies.count { it.isMastered } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("skills_overlay_content"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Summary strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.skills_summary_title, totalLevels, masteredCount, hud.proficiencies.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarGold,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.skills_summary_rule),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
            Text(
                text = stringResource(R.string.skills_active_count, hud.skills.size),
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(VoidEmerald, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            )
        }

        if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val body = hud.bodyMedical
            val xpMult = body.focusXpMultiplier
            val focusBannerAccent = when {
                xpMult >= 1.08f -> VoidEmerald
                xpMult <= 0.85f -> Color(0xFFFB7185)
                else -> Color(0xFF38BDF8)
            }
            val signedMorale = if (body.morale > 0) "+${body.morale}" else "${body.morale}"
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, focusBannerAccent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("skills_focus_xp_banner"),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.skills_focus_xp_banner, body.focus, signedMorale, xpMult),
                    style = MaterialTheme.typography.labelLarge,
                    color = focusBannerAccent,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.skills_focus_xp_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
        }

        // Grouped category tab bar (minimum 48.dp touch target per tab)
        val activeAccent = when {
            isCdda && specialTab == "CHARACTER" -> Color(0xFF38BDF8)
            isCdda && specialTab == "MARTIAL_ARTS" -> Color(0xFFF59E0B)
            else -> categoryAccent(selectedCategory)
        }
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedIndex,
            containerColor = ObsidianSlateDeep,
            contentColor = activeAccent,
            edgePadding = 4.dp,
            divider = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SteelBorder),
                )
            },
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = false),
                    height = 3.dp,
                    color = activeAccent,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                .testTag("skills_category_tabs"),
        ) {
            if (isCdda) {
                val charActive = specialTab == "CHARACTER"
                val charAccent = Color(0xFF38BDF8)
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { specialTab = "CHARACTER" }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("skills_tab_character"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.skills_tab_character),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (charActive) charAccent else CrispIvory,
                        fontWeight = if (charActive) FontWeight.Bold else FontWeight.Normal,
                    )
                }
                val maActive = specialTab == "MARTIAL_ARTS"
                val maAccent = Color(0xFFF59E0B)
                val maCount = hud.tacticalHud.unlockedMartialArts.size
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { specialTab = "MARTIAL_ARTS" }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("skills_tab_martial_arts"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.skills_tab_martial_arts),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (maActive) maAccent else CrispIvory,
                            fontWeight = if (maActive) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (maCount > 0) {
                            Text(
                                text = "$maCount",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (maActive) ObsidianSlateDeep else maAccent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(
                                        if (maActive) maAccent else maAccent.copy(alpha = 0.2f),
                                        RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
            categories.forEach { category ->
                val count = hud.skills.count { it.category == category }
                val active = specialTab == null && category == selectedCategory
                val accent = categoryAccent(category)
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable {
                            specialTab = null
                            selectedCategory = category
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("skills_tab_${category.name.lowercase()}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) accent else CrispIvory,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        )
                        if (count > 0) {
                            Text(
                                text = "$count",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) ObsidianSlateDeep else accent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(
                                        if (active) accent else accent.copy(alpha = 0.2f),
                                        RoundedCornerShape(4.dp),
                                    )
                                    .padding(horizontal = 5.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
        }

        // Tab content
        if (isCdda && specialTab == "CHARACTER") {
            CharacterAndArmorTabContent(hud = hud, modifier = Modifier.weight(1f).fillMaxWidth())
        } else if (isCdda && specialTab == "MARTIAL_ARTS") {
            MartialArtsTabContent(
                hud = hud,
                onCommand = onCommand,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
        AnimatedContent(
            targetState = selectedCategory,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "skills_tab_content",
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { tabCategory ->
            val tabSkills = remember(hud.skills, tabCategory) {
                hud.skills.filter { it.category == tabCategory }
            }
            if (tabSkills.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                        .padding(20.dp)
                        .testTag("skills_empty_category_card"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MilitaryTech,
                        contentDescription = null,
                        tint = MutedMist,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.skills_empty_category_title, tabCategory.label),
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispIvory,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.skills_empty_category_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("skills_list_${tabCategory.name.lowercase()}"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(tabSkills, key = { it.id.name }) { skill ->
                        val linkedProfs = hud.proficiencies.filter { it.parentSkill == skill.id }
                        SkillCard(skill = skill, proficiencies = linkedProfs)
                    }
                }
            }
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MartialArtsTabContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tac = hud.tacticalHud
    val unlocked = tac.unlockedMartialArts
    val activeStyle = tac.activeMartialArt
    val allStyles = MartialArtStyleId.entries

    LazyColumn(
        modifier = modifier.testTag("martial_arts_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "ma_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Rounded.SportsMartialArts,
                        contentDescription = null,
                        tint = SolarGold,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(R.string.ma_section_header),
                        style = MaterialTheme.typography.labelLarge,
                        color = SolarGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = stringResource(R.string.ma_section_subtitle, unlocked.size, allStyles.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
                if (activeStyle != null) {
                    val maAccent = Color(activeStyle.accentHex)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.skills_ma_active_banner, activeStyle.displayName),
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(maAccent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("hud_martial_art_pill"),
                        )
                        if (tac.lastTechniqueLabel.isNotBlank()) {
                            val techColor = Color(tac.lastTechniqueAccentHex)
                            Text(
                                text = stringResource(R.string.skills_ma_last_tech, tac.lastTechniqueLabel.uppercase()),
                                style = MaterialTheme.typography.labelSmall,
                                color = techColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(techColor.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                    .border(1.dp, techColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        item(key = "ma_unstyled") {
            val isUnstyled = activeStyle == null
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isUnstyled) SteelSurface else ObsidianSlateDeep)
                    .border(if (isUnstyled) 1.5.dp else 1.dp, if (isUnstyled) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp))
                    .clickable { onCommand(GameCommand.SelectMartialArtStyle(null)) }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("martial_art_none"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.ma_unstyled_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.ma_unstyled_desc),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                    )
                }
                if (isUnstyled) {
                    Text(
                        text = stringResource(R.string.ma_active_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(VoidEmerald, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }

        items(allStyles, key = { "ma_${it.code}" }) { style ->
            val isUnlocked = style in unlocked
            val isActive = style == activeStyle
            val accent = Color(style.accentHex)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        if (isActive) accent.copy(alpha = 0.16f) else ObsidianSlateDeep,
                    )
                    .border(
                        width = if (isActive) 2.dp else 1.dp,
                        color = when {
                            isActive -> accent
                            isUnlocked -> accent.copy(alpha = 0.55f)
                            else -> SteelBorder
                        },
                        shape = RoundedCornerShape(8.dp),
                    )
                    .clickable(enabled = isUnlocked) {
                        onCommand(GameCommand.SelectMartialArtStyle(style))
                    }
                    .padding(12.dp)
                    .testTag(if (isUnlocked) "martial_art_${style.code}" else "martial_art_${style.code}_locked"),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = if (isUnlocked) Icons.Rounded.SportsMartialArts else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (isUnlocked) accent else MutedMist,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = style.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isUnlocked) accent else MutedMist,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = stringResource(
                            when {
                                isActive -> R.string.ma_active_badge
                                isUnlocked -> R.string.skills_prof_mastered
                                else -> R.string.ma_locked_badge
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) ObsidianSlateDeep else if (isUnlocked) accent else MutedMist,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .background(
                                if (isActive) accent else SteelSurface,
                                RoundedCornerShape(4.dp),
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                if (!isUnlocked) {
                    Text(
                        text = stringResource(R.string.ma_locked_manual_hint, ItemRegistry.nameOf(style.manualItemId)),
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarGold.copy(alpha = 0.85f),
                    )
                } else {
                    Text(
                        text = stringResource(
                            R.string.ma_weapons_line,
                            style.compatibleGroups.joinToString(", ") { it.label },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                    )
                    Text(
                        text = style.stanceSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        style.techniques.forEach { tech ->
                            val tCol = Color(tech.accentHex)
                            Text(
                                text = tech.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = tCol,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .background(tCol.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                    .border(1.dp, tCol.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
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
private fun CharacterAndArmorTabContent(
    hud: HudSnapshot,
    modifier: Modifier = Modifier,
) {
    val ch = hud.characterHud
    val zones = hud.zoneArmorHud
    val enc = hud.encumbrance
    LazyColumn(
        modifier = modifier.testTag("character_armor_sheet"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (ch != null) {
            item(key = "char_identity") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                        .border(1.5.dp, Color(ch.profession.accentHex).copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ch.characterName, style = MaterialTheme.typography.titleLarge, color = CrispIvory, fontWeight = FontWeight.Bold)
                            Text(ch.profession.label, style = MaterialTheme.typography.labelMedium, color = Color(ch.profession.accentHex))
                        }
                        Text(
                            text = ch.creationMode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color(ch.profession.accentHex), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.character_sheet_stats_header),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                        fontWeight = FontWeight.Bold,
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("STR", ch.effectiveStrength, ch.baseStrength),
                            Triple("DEX", ch.effectiveDexterity, ch.baseDexterity),
                            Triple("INT", ch.effectiveIntelligence, ch.baseIntelligence),
                            Triple("PER", ch.effectivePerception, ch.basePerception),
                        ).forEach { (code, eff, base) ->
                            val statCol = when {
                                eff > base -> VoidEmerald
                                eff < base -> Color(0xFFFB7185)
                                else -> Color(0xFF38BDF8)
                            }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(SteelSurface, RoundedCornerShape(6.dp))
                                    .border(1.dp, statCol.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(code, style = MaterialTheme.typography.labelSmall, color = MutedMist, fontWeight = FontWeight.Bold)
                                Text("$eff", style = MaterialTheme.typography.titleMedium, color = statCol, fontWeight = FontWeight.ExtraBold)
                                if (eff != base) {
                                    Text("base $base", style = MaterialTheme.typography.labelSmall, color = MutedMist)
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.character_sheet_traits_header),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                        fontWeight = FontWeight.Bold,
                    )
                    if (ch.traits.isEmpty()) {
                        Text(stringResource(R.string.character_sheet_no_traits), style = MaterialTheme.typography.bodySmall, color = MutedMist)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ch.traits.forEach { tr ->
                                val tCol = if (tr.isPositive) VoidEmerald else Color(0xFFFB7185)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(SteelSurface.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                        .border(1.dp, tCol.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(tr.label, style = MaterialTheme.typography.labelLarge, color = tCol, fontWeight = FontWeight.Bold)
                                    Text(tr.summary, style = MaterialTheme.typography.labelSmall, color = MutedMist, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "char_movement_load") {
            val loadAccent = if (enc.overburdened || enc.overVolume) Color(0xFFFB7185) else VoidEmerald
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.5.dp, loadAccent.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                    .padding(12.dp)
                    .testTag("character_movement_load_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.skills_movement_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = loadAccent,
                    fontWeight = FontWeight.Bold,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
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
                        modifier = Modifier
                            .background(SteelSurface, RoundedCornerShape(4.dp))
                            .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("hud_cdda_speed_pill"),
                    )
                    val warnRes = when {
                        enc.overburdened && enc.overVolume -> R.string.hud_enc_both
                        enc.overburdened -> R.string.hud_enc_overweight
                        enc.overVolume -> R.string.hud_enc_over_volume
                        else -> null
                    }
                    if (warnRes != null) {
                        Text(
                            text = stringResource(warnRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = CrispIvory,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Color(0xFFB91C1C), RoundedCornerShape(4.dp))
                                .border(1.dp, Color(0xFFFCA5A5), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("hud_enc_warning_pill"),
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.skills_enc_ok),
                            style = MaterialTheme.typography.labelSmall,
                            color = VoidEmerald,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(VoidEmerald.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (hud.gamepadConnected) {
                        Text(
                            text = stringResource(R.string.hud_pad_short),
                            style = MaterialTheme.typography.labelSmall,
                            color = ArcaneAmethyst,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(ArcaneAmethyst.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                                .border(1.dp, ArcaneAmethyst.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                .testTag("hud_gamepad_pill"),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(
                            R.string.skills_enc_weight,
                            enc.carriedWeightGrams / 1000f,
                            enc.weightCapacityGrams / 1000f,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (enc.overburdened) Color(0xFFFB7185) else MutedMist,
                    )
                    Text(
                        text = stringResource(
                            R.string.skills_enc_volume,
                            enc.carriedVolumeMl / 1000f,
                            enc.totalVolumeCapacityMl / 1000f,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (enc.overVolume) Color(0xFFFB7185) else MutedMist,
                    )
                }
                val cardioArrow = when {
                    hud.bodyMedical.cardioTrend > 0.01f -> "▲"
                    hud.bodyMedical.cardioTrend < -0.01f -> "▼"
                    else -> "▬"
                }
                Text(
                    text = stringResource(
                        R.string.character_cardio_summary,
                        kotlin.math.round(hud.bodyMedical.cardio).toInt(),
                        hud.bodyMedical.cardioTier.label,
                        cardioArrow,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(hud.bodyMedical.cardioTier.accentHex),
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("character_cardio_summary"),
                )
            }
        }
        item(key = "char_weakpoints") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.5.dp, SolarGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(12.dp)
                    .testTag("character_weakpoints_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.character_weakpoints_header),
                    style = MaterialTheme.typography.labelLarge,
                    color = SolarGold,
                    fontWeight = FontWeight.Bold,
                )
                if (hud.weakpoints.isEmpty()) {
                    Text(
                        text = stringResource(R.string.character_weakpoints_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedMist,
                    )
                } else {
                    hud.weakpoints.forEach { wp ->
                        val wpAccent = if (wp.mastered) VoidEmerald else Color(0xFF38BDF8)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SteelSurface.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                                .border(1.dp, wpAccent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${wp.variant.label} · ${wp.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = CrispIvory,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.character_weakpoint_stats,
                                        wp.armorBypassPercent,
                                        wp.critBonusPercent,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedMist,
                                )
                            }
                            if (wp.mastered) {
                                Text(
                                    text = stringResource(R.string.character_weakpoint_mastered),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianSlateDeep,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .background(VoidEmerald, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        item(key = "zone_armor_hdr") {
            Text(
                text = stringResource(R.string.character_sheet_armor_header),
                style = MaterialTheme.typography.labelLarge,
                color = SolarGold,
                fontWeight = FontWeight.Bold,
            )
        }
        items(zones, key = { it.zone.name }) { z ->
            val condCol = z.worstCondition?.let { Color(it.accentHex) } ?: MutedMist
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.dp, condCol.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("armor_zone_row_${z.zone.name.lowercase()}"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(z.zone.label, style = MaterialTheme.typography.titleSmall, color = CrispIvory, fontWeight = FontWeight.Bold)
                    Text(
                        text = stringResource(
                            R.string.character_sheet_zone_line,
                            z.coveragePercent,
                            z.cutDefense,
                            z.bashDefense,
                            z.acidDefense,
                            z.layerCount,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                    )
                }
                Text(
                    text = z.worstCondition?.let { "${it.shortTag} ${it.label}" } ?: "Bare",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (z.worstCondition != null) ObsidianSlateDeep else MutedMist,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .background(if (z.worstCondition != null) condCol else SteelSurface, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

private fun categoryAccent(category: SkillCategory): Color = when (category) {
    SkillCategory.CRAFTING -> SolarGold
    SkillCategory.SURVIVAL -> VoidEmerald
    SkillCategory.COMBAT -> Color(0xFFFB7185)
    SkillCategory.RANGED -> Color(0xFF38BDF8)
    SkillCategory.SOCIAL_TECH -> ArcaneAmethyst
}

@Composable
private fun SkillCard(
    skill: SkillHudEntry,
    proficiencies: List<ProficiencyHudEntry>,
) {
    val accent = Color(skill.accentHex)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(12.dp)
            .testTag("skill_card_${skill.id.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = skill.label.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.skills_level_badge, skill.level),
                style = MaterialTheme.typography.labelLarge,
                color = ObsidianSlateDeep,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Text(
            text = skill.description,
            style = MaterialTheme.typography.bodySmall,
            color = MutedMist,
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.skills_xp_fraction, skill.xp % skill.xpPerLevel, skill.xpPerLevel),
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                )
                Text(
                    text = stringResource(R.string.skills_total_xp, skill.xp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(SteelSurface),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(skill.progress.coerceIn(0f, 1f))
                        .background(accent, RoundedCornerShape(4.dp)),
                )
            }
        }

        if (proficiencies.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.skills_proficiencies_header),
                style = MaterialTheme.typography.labelSmall,
                color = CrispIvory,
                fontWeight = FontWeight.Bold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                proficiencies.forEach { prof ->
                    ProficiencyRow(prof = prof)
                }
            }
        }
    }
}

@Composable
private fun ProficiencyRow(prof: ProficiencyHudEntry) {
    val barColor = if (prof.isMastered) VoidEmerald else Color(0xFF38BDF8)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SteelSurface.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .border(1.dp, if (prof.isMastered) VoidEmerald.copy(alpha = 0.65f) else SteelBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("prof_row_${prof.id.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (prof.isMastered) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = barColor,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = prof.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = CrispIvory,
                )
            }
            Text(
                text = if (prof.isMastered) {
                    stringResource(R.string.skills_prof_mastered)
                } else {
                    stringResource(R.string.skills_prof_percent, prof.percent)
                },
                style = MaterialTheme.typography.labelSmall,
                color = barColor,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            text = prof.description,
            style = MaterialTheme.typography.labelSmall,
            color = MutedMist,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianSlateDeep),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(prof.progress.coerceIn(0f, 1f))
                    .background(barColor, RoundedCornerShape(3.dp)),
            )
        }
    }
}
