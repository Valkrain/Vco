package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.CraftStation
import com.example.game.core.CraftTab
import com.example.game.core.CddaCraftTab
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.core.PlayerSkills
import com.example.game.core.ProgressionRegistry
import com.example.game.core.SkillActionResolver
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolType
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
internal fun CraftAndPackContent(
    hud: HudSnapshot,
    slotArray: Array<InventorySlot>,
    station: CraftStation,
    onCommand: (GameCommand) -> Unit,
) {
    val isCdda = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
    var selectedTab by remember(station) {
        mutableStateOf(if (station == CraftStation.INVENTORY) CraftTab.BLOCKS else CraftTab.TOOLS)
    }
    var selectedCddaTab by remember { mutableStateOf(CddaCraftTab.SALVAGE) }
    var inspectedItem by remember {
        mutableStateOf(hud.slots.getOrNull(hud.selectedHotbarIndex)?.takeIf { !it.isEmpty })
    }
    LaunchedEffect(hud.selectedHotbarIndex) {
        inspectedItem = hud.slots.getOrNull(hud.selectedHotbarIndex)?.takeIf { !it.isEmpty }
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left: Armor + Inspector + Backpack + Hotbar
        Column(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.craft_armor_pack_hint), style = MaterialTheme.typography.labelSmall, color = MutedMist)
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ArmorSlot.entries.forEach { armor ->
                    val s = hud.slots.getOrNull(armor.slotIndex)
                    val desc = if (s != null && !s.isEmpty) {
                        stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(s.itemId), s.count)
                    } else {
                        armor.label
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianSlateDeep)
                            .border(1.dp, ArcaneAmethyst.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .semantics { contentDescription = desc }
                            .testTag("armor_slot_${armor.name.lowercase()}")
                            .clickable {
                                inspectedItem = s?.takeIf { !it.isEmpty }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (s != null && !s.isEmpty) {
                            PixelItemIcon(s.itemId, Modifier.size(30.dp))
                        } else {
                            Text(armor.label.take(1), style = MaterialTheme.typography.labelSmall, color = MutedMist)
                        }
                    }
                }
            }
            ItemInspectorBar(
                slot = inspectedItem,
                emptyHint = stringResource(R.string.inspector_empty_pack),
                cardTag = "pack_item_inspector",
                nameTag = "pack_item_inspector_name",
            )
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val slotSize = 48.dp
                val slotGap = 6.dp
                val columns = ((maxWidth + slotGap) / (slotSize + slotGap)).toInt().coerceIn(4, 9)
                val backpackRows = remember(columns) { (9..35).chunked(columns) }
                val hotbarRows = remember(columns) { (0..8).chunked(columns) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("pack_inventory_list"),
                    verticalArrangement = Arrangement.spacedBy(slotGap),
                ) {
                    // Backpack slots (9..35) wrapped cleanly at full 48dp size
                    items(backpackRows, key = { it.first() }) { rowIndices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(slotGap)) {
                            for (idx in rowIndices) {
                                val s = hud.slots.getOrNull(idx)
                                SlotBox(
                                    slot = s,
                                    selected = false,
                                    tag = "backpack_slot_$idx",
                                ) {
                                    inspectedItem = s?.takeIf { !it.isEmpty }
                                    onCommand(GameCommand.EquipOrUseSlot(idx))
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.craft_hotbar_header), style = MaterialTheme.typography.labelSmall, color = VoidEmerald)
                    }
                    items(hotbarRows, key = { "hotbar_${it.first()}" }) { rowIndices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(slotGap)) {
                            for (col in rowIndices) {
                                val s = hud.slots.getOrNull(col)
                                SlotBox(
                                    slot = s,
                                    selected = col == hud.selectedHotbarIndex,
                                    tag = "pack_hotbar_slot_$col",
                                ) {
                                    inspectedItem = s?.takeIf { !it.isEmpty }
                                    onCommand(GameCommand.SelectHotbar(col))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right: Categorized Crafting
        Column(modifier = Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isCdda) {
                val activeCraft = hud.activeCraft
                if (activeCraft != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.5.dp, SolarGold.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("cdda_active_craft_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.craft_active_progress,
                                    activeCraft.recipeName,
                                    activeCraft.remainingSeconds,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(SteelSurface),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(activeCraft.progress.coerceIn(0f, 1f))
                                        .background(SolarGold),
                                )
                            }
                        }
                        Button(
                            onClick = { onCommand(GameCommand.CancelCraft) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SteelSurface,
                                contentColor = CrispIvory,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_cancel_craft"),
                        ) {
                            Text(
                                text = stringResource(R.string.craft_cancel_action),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CddaCraftTab.entries.forEach { tab ->
                        val active = tab == selectedCddaTab
                        val accent = androidx.compose.ui.graphics.Color(0xFF38BDF8)
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) accent.copy(alpha = 0.25f) else SteelSurface)
                                .border(1.dp, if (active) accent else SteelBorder, RoundedCornerShape(6.dp))
                                .clickable { selectedCddaTab = tab }
                                .testTag("cdda_craft_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) accent else CrispIvory,
                            )
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CraftTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        val hasRecipes = remember(station, tab) {
                            ProgressionRegistry.recipesForStation(station, tab).isNotEmpty()
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) VoidEmerald.copy(alpha = 0.25f) else SteelSurface)
                                .border(1.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(6.dp))
                                .clickable { selectedTab = tab }
                                .testTag("craft_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    active -> VoidEmerald
                                    hasRecipes -> CrispIvory
                                    else -> MutedMist
                                },
                            )
                        }
                    }
                }
            }
            val playerSkillsSnapshot = remember(hud.skills, hud.proficiencies) {
                PlayerSkills().also { ps ->
                    hud.skills.forEach { s -> ps.adjustXp(s.id, s.xp) }
                    hud.proficiencies.forEach { p -> ps.adjustProficiencyXp(p.id, p.xp) }
                }
            }
            val recipes = remember(isCdda, station, selectedTab, selectedCddaTab) {
                if (isCdda) CddaRecipeCatalog.recipesForTab(selectedCddaTab)
                else ProgressionRegistry.recipesForStation(station, selectedTab)
            }
            LazyColumn(
                modifier = Modifier.weight(1f).testTag("craft_recipe_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!isCdda && station == CraftStation.WORKBENCH && selectedTab == CraftTab.TOOLS) {
                    item(key = "enchant_bar") {
                        val heldSlot = hud.slots.getOrNull(hud.selectedHotbarIndex)
                        val heldDef = heldSlot?.let { ItemRegistry.get(it.itemId) }
                        val canHoldEnchant = heldDef != null &&
                            heldDef.toolType != ToolType.NONE &&
                            heldDef.toolType != ToolType.SWORD
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                                .border(1.dp, ArcaneAmethyst.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val enchantHeader = if (canHoldEnchant) {
                                if (heldSlot!!.enchant != ToolEnchant.NONE) {
                                    stringResource(
                                        R.string.craft_enchant_held_with_tag,
                                        heldDef!!.name,
                                        ToolEnchant.displayName(heldSlot.enchant),
                                    )
                                } else {
                                    stringResource(R.string.craft_enchant_held, heldDef!!.name)
                                }
                            } else {
                                stringResource(R.string.craft_enchant_select_tool)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = enchantHeader,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcaneAmethyst,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.craft_bookshelf_power, hud.bookshelfCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.bookshelfCount > 0) VoidEmerald else MutedMist,
                                    modifier = Modifier.testTag("bookshelf_power_badge"),
                                )
                            }
                            Text(
                                text = stringResource(R.string.craft_enchant_odds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedMist,
                            )
                            val rollCosts = ProgressionRegistry.enchantRollCosts(hud.bookshelfCount)
                            val canRoll = InventoryOps.canAfford(slotArray, rollCosts)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = rollCosts.joinToString("  ") { ing ->
                                        val have = InventoryOps.countFor(slotArray, ing)
                                        "${InventoryOps.labelFor(ing)} $have/${ing.count}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (canRoll) ArcaneAmethyst else MutedMist,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onCommand(GameCommand.RollEnchantHeldTool) },
                                    enabled = canHoldEnchant && canRoll,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ArcaneAmethyst,
                                        contentColor = ObsidianSlateDeep,
                                        disabledContainerColor = SteelSurface,
                                        disabledContentColor = MutedMist,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("btn_roll_enchant"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.craft_roll_enchant),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
                if (!isCdda && recipes.isEmpty() && station == CraftStation.INVENTORY) {
                    item(key = "workbench_required_notice") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                .border(1.dp, SolarGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(14.dp)
                                .testTag("workbench_required_card"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PixelItemIcon(BlockId.CRAFT_TABLE.toInt(), Modifier.size(40.dp))
                            Text(
                                text = stringResource(R.string.craft_workbench_required_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = SolarGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.craft_workbench_required_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedMist,
                            )
                            Button(
                                onClick = { selectedTab = CraftTab.BLOCKS },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SolarGold,
                                    contentColor = ObsidianSlateDeep,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_goto_blocks_tab"),
                            ) {
                                Text(
                                    stringResource(R.string.craft_go_to_blocks),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                items(recipes, key = { it.id }) { recipe ->
                    val canCraft = InventoryOps.canAfford(slotArray, recipe.ingredients)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.dp, if (canCraft) VoidEmerald.copy(alpha = 0.65f) else SteelBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PixelItemIcon(recipe.outputItemId, Modifier.size(34.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.craft_output_qty,
                                    ItemRegistry.nameOf(recipe.outputItemId),
                                    recipe.outputCount,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispIvory,
                            )
                            Text(
                                text = recipe.ingredients.joinToString("  ") { ing ->
                                    val have = InventoryOps.countFor(slotArray, ing)
                                    "${InventoryOps.labelFor(ing)} $have/${ing.count}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canCraft) VoidEmerald else MutedMist,
                            )
                            val rSpec = if (isCdda) CddaRecipeCatalog.skillSpecForRecipe(recipe.id) else null
                            if (rSpec != null) {
                                val preview = SkillActionResolver.preview(rSpec, playerSkillsSnapshot)
                                Text(
                                    text = stringResource(
                                        R.string.skill_recipe_tag_diff,
                                        rSpec.skill.label,
                                        rSpec.difficulty,
                                        preview.successPercent,
                                        preview.retentionPercent,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarGold,
                                )
                                if (rSpec.requiredProficiencies.isNotEmpty()) {
                                    val profLine = rSpec.requiredProficiencies.joinToString(" · ") { prof ->
                                        if (playerSkillsSnapshot.isMastered(prof)) "✓ ${prof.label}"
                                        else "⚠ ${prof.label}"
                                    }
                                    val penaltyNote = if (preview.hasMissingProficiency) {
                                        stringResource(R.string.skill_recipe_missing_penalty, preview.delaySeconds)
                                    } else ""
                                    Text(
                                        text = "$profLine$penaltyNote",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (preview.hasMissingProficiency) androidx.compose.ui.graphics.Color(0xFFFBBF24) else VoidEmerald,
                                    )
                                }
                            }
                        }
                        val busyCrafting = isCdda && hud.activeCraft != null
                        Button(
                            onClick = { onCommand(GameCommand.Craft(recipe.id, station)) },
                            enabled = canCraft && !busyCrafting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidEmerald,
                                contentColor = ObsidianSlateDeep,
                                disabledContainerColor = SteelSurface,
                                disabledContentColor = MutedMist,
                            ),
                            modifier = Modifier.height(48.dp).testTag("craft_${recipe.id}"),
                        ) {
                            Text(stringResource(R.string.craft_action), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                if (station == CraftStation.INVENTORY && recipes.isNotEmpty()) {
                    val lockedCount = ProgressionRegistry.recipes.count {
                        it.tab == selectedTab && it.requiredStation == CraftStation.WORKBENCH
                    }
                    if (lockedCount > 0) {
                        item(key = "workbench_more_hint") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                                    .border(1.dp, SolarGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(10.dp)
                                    .testTag("workbench_locked_hint"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PixelItemIcon(BlockId.CRAFT_TABLE.toInt(), Modifier.size(28.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.craft_more_at_workbench, lockedCount),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SolarGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.craft_more_at_workbench_body),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedMist,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotBox(
    slot: InventorySlot?,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    val slotDesc = if (slot != null && !slot.isEmpty) {
        stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(slot.itemId), slot.count)
    } else {
        stringResource(R.string.craft_slot_empty)
    }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(ObsidianSlateDeep)
            .border(if (selected) 2.dp else 1.dp, if (selected) VoidEmerald else SteelBorder, RoundedCornerShape(6.dp))
            .semantics { contentDescription = slotDesc }
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        if (slot != null && !slot.isEmpty) {
            PixelItemIcon(slot.itemId, Modifier.size(30.dp).align(Alignment.Center))
            if (slot.count > 1) {
                Text(
                    "${slot.count}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                )
            }
        }
    }
}
