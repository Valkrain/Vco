package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.HudDrawer
import com.example.game.core.ArmorSlot
import com.example.game.core.CraftTab
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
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

@Composable
fun TitleOverlay(
    hud: HudSnapshot,
    onPlay: () -> Unit,
    onNewWorld: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        ObsidianSlateDeep.copy(alpha = 0.35f),
                        Color.Transparent,
                        ObsidianSlateDeep.copy(alpha = 0.72f),
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .widthIn(max = 460.dp)
                .background(ObsidianSlatePanel.copy(alpha = 0.78f), RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                .padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "VOIDCRAFT ONE",
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 36.sp),
                color = CrispIvory,
            )
            Text(
                text = if (hud.hasExistingSave) {
                    "P${hud.phaseIndex + 1} ${hud.phaseName}  ·  ${hud.blocksMined} Core Breaks  ·  Island Tier ${hud.islandTier}"
                } else {
                    "Offline 3D One Block Survival"
                },
                style = MaterialTheme.typography.labelMedium,
                color = VoidEmerald,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onPlay,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("btn_play"),
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (hud.hasExistingSave) "CONTINUE WORLD" else "PLAY", style = MaterialTheme.typography.titleMedium)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { if (hud.hasExistingSave) confirmReset = true else onNewWorld() },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_new_world"),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("NEW WORLD", style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("btn_title_settings"),
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, tint = ArcaneAmethyst, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("SETTINGS", style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                }
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = ObsidianSlate,
            title = { Text("Reset Island?", color = CrispIvory, style = MaterialTheme.typography.titleLarge) },
            text = { Text("This will replace your offline saved VoidCraft One world with a fresh starter island.", color = MutedMist) },
            confirmButton = {
                Button(
                    onClick = { confirmReset = false; onNewWorld() },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonHeart, contentColor = CrispIvory),
                ) { Text("RESET") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("CANCEL", color = MutedMist) }
            },
        )
    }
}

@Composable
fun DrawerHost(
    drawer: HudDrawer,
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(onBack = onClose)
    val slotArray = remember(hud.slots) { hud.slots.toTypedArray() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlateDeep.copy(alpha = 0.65f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .background(ObsidianSlate, RoundedCornerShape(10.dp))
                .border(1.5.dp, SteelBorder, RoundedCornerShape(10.dp))
                .padding(12.dp),
        ) {
            // Drawer Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val (icon, title, tint) = when (drawer) {
                        HudDrawer.CRAFT -> Triple(Icons.Rounded.Construction, "CRAFT & PACK", SolarGold)
                        HudDrawer.ISLAND -> Triple(Icons.Rounded.Landscape, "ISLAND UPGRADES", VoidEmerald)
                        HudDrawer.ALTAR -> Triple(Icons.Rounded.AutoAwesome, "BOSS ALTAR", ArcaneAmethyst)
                        HudDrawer.SETTINGS -> Triple(Icons.Rounded.Settings, "SETTINGS", CrispIvory)
                    }
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, color = CrispIvory)
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("btn_close_drawer"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = CrispIvory)
                }
            }
            Spacer(Modifier.height(8.dp))

            when (drawer) {
                HudDrawer.CRAFT -> CraftAndPackContent(hud, slotArray, onCommand)
                HudDrawer.ISLAND -> IslandUpgradesContent(hud, slotArray, onCommand)
                HudDrawer.ALTAR -> BossAltarContent(hud, slotArray, onCommand)
                HudDrawer.SETTINGS -> SettingsContent(hud, onCommand)
            }
        }
    }
}

@Composable
private fun CraftAndPackContent(
    hud: HudSnapshot,
    slotArray: Array<com.example.game.core.InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(CraftTab.TOOLS) }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left: Armor + Backpack + Hotbar
        Column(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("ARMOR & PACK (tap to equip / move to hotbar)", style = MaterialTheme.typography.labelSmall, color = MutedMist)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ArmorSlot.entries.forEach { armor ->
                    val s = hud.slots.getOrNull(armor.slotIndex)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianSlateDeep)
                            .border(1.dp, ArcaneAmethyst.copy(alpha = 0.6f), RoundedCornerShape(6.dp)),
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
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                // Backpack rows (9..35)
                items((0..2).toList()) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0..8) {
                            val idx = 9 + row * 9 + col
                            val s = hud.slots.getOrNull(idx)
                            SlotBox(s, selected = false) { onCommand(GameCommand.EquipOrUseSlot(idx)) }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    Text("HOTBAR", style = MaterialTheme.typography.labelSmall, color = VoidEmerald)
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0..8) {
                            val s = hud.slots.getOrNull(col)
                            SlotBox(s, selected = col == hud.selectedHotbarIndex) { onCommand(GameCommand.SelectHotbar(col)) }
                        }
                    }
                }
            }
        }

        // Right: Categorized Crafting
        Column(modifier = Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CraftTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (active) VoidEmerald.copy(alpha = 0.25f) else SteelSurface)
                            .border(1.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(6.dp))
                            .clickable { selectedTab = tab },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(tab.label, style = MaterialTheme.typography.labelSmall, color = if (active) VoidEmerald else CrispIvory)
                    }
                }
            }
            val recipes = remember(selectedTab) { ProgressionRegistry.recipes.filter { it.tab == selectedTab } }
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                text = "${ItemRegistry.nameOf(recipe.outputItemId)} ×${recipe.outputCount}",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispIvory,
                            )
                            Text(
                                text = recipe.ingredients.joinToString("  ") { ing ->
                                    val have = InventoryOps.countOf(slotArray, ing.itemId)
                                    "${ItemRegistry.nameOf(ing.itemId)} $have/${ing.count}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canCraft) VoidEmerald else MutedMist,
                            )
                        }
                        Button(
                            onClick = { onCommand(GameCommand.Craft(recipe.id)) },
                            enabled = canCraft,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VoidEmerald,
                                contentColor = ObsidianSlateDeep,
                                disabledContainerColor = SteelSurface,
                                disabledContentColor = MutedMist,
                            ),
                            modifier = Modifier.height(48.dp).testTag("craft_${recipe.id}"),
                        ) {
                            Text("CRAFT", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotBox(
    slot: com.example.game.core.InventorySlot?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(ObsidianSlateDeep)
            .border(if (selected) 2.dp else 1.dp, if (selected) VoidEmerald else SteelBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
    ) {
        if (slot != null && !slot.isEmpty) {
            PixelItemIcon(slot.itemId, Modifier.size(26.dp).align(Alignment.Center))
            if (slot.count > 1) {
                Text(
                    "${slot.count}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun IslandUpgradesContent(
    hud: HudSnapshot,
    slotArray: Array<com.example.game.core.InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ProgressionRegistry.islandUpgrades, key = { it.tier }) { up ->
            val unlocked = hud.islandTier >= up.tier
            val isNext = hud.islandTier + 1 == up.tier
            val canAfford = isNext && InventoryOps.canAfford(slotArray, up.costs)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(
                        1.5.dp,
                        when {
                            unlocked -> VoidEmerald
                            canAfford -> SolarGold
                            else -> SteelBorder
                        },
                        RoundedCornerShape(8.dp),
                    )
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(if (unlocked) VoidEmerald.copy(alpha = 0.2f) else SteelSurface, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (unlocked) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Unlocked", tint = VoidEmerald)
                    } else {
                        Text("T${up.tier}", style = MaterialTheme.typography.titleLarge, color = SolarGold)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(up.name, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Text(up.description, style = MaterialTheme.typography.bodyMedium, color = MutedMist)
                    if (!unlocked) {
                        Text(
                            text = up.costs.joinToString("  ·  ") { c ->
                                "${ItemRegistry.nameOf(c.itemId)} ${InventoryOps.countOf(slotArray, c.itemId)}/${c.count}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canAfford) SolarGold else MutedMist,
                        )
                    }
                }
                if (unlocked) {
                    Text("BUILT", style = MaterialTheme.typography.labelLarge, color = VoidEmerald)
                } else {
                    Button(
                        onClick = { onCommand(GameCommand.UpgradeIsland(up.tier)) },
                        enabled = canAfford,
                        colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.height(48.dp).testTag("upgrade_tier_${up.tier}"),
                    ) {
                        Text(if (isNext) "UPGRADE" else "LOCKED", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun BossAltarContent(
    hud: HudSnapshot,
    slotArray: Array<com.example.game.core.InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text(
                text = "Craft an Altar Orb (in Craft → Orbs & Food) and activate it anytime to summon that tier's boss for trophies and rare relics.",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedMist,
            )
            Spacer(Modifier.height(4.dp))
        }
        items(ProgressionRegistry.bosses, key = { it.id }) { boss ->
            val rec = hud.bossProgress.getOrNull(boss.id)
            val orbCount = InventoryOps.countOf(slotArray, boss.orbItemId)
            val canSummon = orbCount > 0 && hud.activeBoss == null
            val accent = Color(boss.accentColor)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                    .border(1.5.dp, if (canSummon) accent else SteelBorder, RoundedCornerShape(8.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PixelItemIcon(boss.orbItemId, Modifier.size(42.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(boss.name, style = MaterialTheme.typography.titleMedium, color = accent)
                        if (rec?.trophyUnlocked == true) {
                            Icon(Icons.Rounded.EmojiEvents, contentDescription = "Defeated", tint = SolarGold, modifier = Modifier.size(16.dp))
                            Text("×${rec.defeatCount}", style = MaterialTheme.typography.labelSmall, color = SolarGold)
                        }
                    }
                    Text("${boss.title}  ·  ${boss.maxHp.toInt()} HP", style = MaterialTheme.typography.bodyMedium, color = MutedMist)
                    Text(
                        text = "${ItemRegistry.nameOf(boss.orbItemId)} owned: $orbCount",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (orbCount > 0) VoidEmerald else MutedMist,
                    )
                }
                Button(
                    onClick = { onCommand(GameCommand.SummonBoss(boss.id)) },
                    enabled = canSummon,
                    colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmethyst, contentColor = ObsidianSlateDeep),
                    modifier = Modifier.height(48.dp).testTag("summon_boss_${boss.id}"),
                ) {
                    Text(if (hud.activeBoss != null) "ACTIVE" else "SUMMON", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SettingsContent(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Look Sensitivity (${String.format("%.2f", hud.lookSensitivity)})", style = MaterialTheme.typography.titleMedium, color = CrispIvory)
            Slider(
                value = hud.lookSensitivity,
                onValueChange = {
                    onCommand(GameCommand.UpdateSettings(it, hud.fov, hud.soundEnabled, hud.showFps, hud.autoJump))
                },
                valueRange = 0.08f..0.60f,
                colors = SliderDefaults.colors(thumbColor = VoidEmerald, activeTrackColor = VoidEmerald),
            )
        }
        item {
            Text("Field of View (${hud.fov.toInt()}°)", style = MaterialTheme.typography.titleMedium, color = CrispIvory)
            Slider(
                value = hud.fov,
                onValueChange = {
                    onCommand(GameCommand.UpdateSettings(hud.lookSensitivity, it, hud.soundEnabled, hud.showFps, hud.autoJump))
                },
                valueRange = 58f..92f,
                colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
            )
        }
        item {
            ToggleRow("Sound Effects (Offline PCM)", hud.soundEnabled) {
                onCommand(GameCommand.UpdateSettings(hud.lookSensitivity, hud.fov, it, hud.showFps, hud.autoJump))
            }
        }
        item {
            ToggleRow("Auto-Jump 1-Block Ledges", hud.autoJump) {
                onCommand(GameCommand.UpdateSettings(hud.lookSensitivity, hud.fov, hud.soundEnabled, hud.showFps, it))
            }
        }
        item {
            ToggleRow("Show FPS & Coordinates", hud.showFps) {
                onCommand(GameCommand.UpdateSettings(hud.lookSensitivity, hud.fov, hud.soundEnabled, it, hud.autoJump))
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChanged: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
        Switch(
            checked = checked,
            onCheckedChange = onChanged,
            colors = SwitchDefaults.colors(checkedThumbColor = ObsidianSlateDeep, checkedTrackColor = VoidEmerald),
        )
    }
}

@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    onOpenSettings: () -> Unit,
    onSave: () -> Unit,
    onTitle: () -> Unit,
) {
    BackHandler(onBack = onResume)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlateDeep.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(ObsidianSlate, RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald, RoundedCornerShape(10.dp))
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("PAUSED", style = MaterialTheme.typography.headlineMedium, color = CrispIvory)
            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_resume"),
            ) { Text("RESUME", style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, tint = SolarGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("SAVE NOW", color = CrispIvory)
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, tint = ArcaneAmethyst, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("SETTINGS", color = CrispIvory)
            }
            TextButton(onClick = onTitle) { Text("SAVE & TITLE", color = MutedMist) }
        }
    }
}
