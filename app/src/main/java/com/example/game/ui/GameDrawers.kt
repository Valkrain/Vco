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
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.game.core.ControlMode
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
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
    onNewWorld: (WorldMode) -> Unit,
    onOpenSettings: () -> Unit,
) {
    var showModePicker by remember { mutableStateOf(false) }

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
                    val modeTag = if (hud.worldMode == WorldMode.CLASSIC) "CLASSIC" else "FORGIVING"
                    "$modeTag  ·  P${hud.phaseIndex + 1} ${hud.phaseName}  ·  ${hud.blocksMined} Breaks  ·  T${hud.islandTier}"
                } else {
                    "Offline 3D Classic One Block Survival"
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
                    onClick = { showModePicker = true },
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

    if (showModePicker) {
        AlertDialog(
            onDismissRequest = { showModePicker = false },
            containerColor = ObsidianSlate,
            title = { Text("Choose World Mode", color = CrispIvory, style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hud.hasExistingSave) {
                        Text(
                            text = "Starting a new world replaces your existing offline save.",
                            color = CrimsonHeart,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    ModeOptionCard(
                        title = "CLASSIC ONE BLOCK",
                        badge = "STRICT",
                        accent = SolarGold,
                        description = "True single regenerating block over empty void. Sneak starts ON. Fallen items are lost forever and void falls lose 25% of loose stacks.",
                        tag = "btn_mode_classic",
                        onClick = {
                            showModePicker = false
                            onNewWorld(WorldMode.CLASSIC)
                        },
                    )
                    ModeOptionCard(
                        title = "FORGIVING SKY",
                        badge = "SAFE RIM",
                        accent = VoidEmerald,
                        description = "Starts on a 3×3 safety rim around the core. Void falls rescue you for -3 HP and automatically return dropped loot.",
                        tag = "btn_mode_forgiving",
                        onClick = {
                            showModePicker = false
                            onNewWorld(WorldMode.FORGIVING)
                        },
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showModePicker = false }) { Text("CANCEL", color = MutedMist) }
            },
        )
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    badge: String,
    accent: Color,
    description: String,
    tag: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianSlateDeep)
            .border(1.5.dp, accent.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
            .testTag(tag)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = CrispIvory)
            Text(
                badge,
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianSlateDeep,
                modifier = Modifier
                    .background(accent, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
        Text(description, style = MaterialTheme.typography.bodyMedium, color = MutedMist)
    }
}

@Composable
fun DrawerHost(
    drawer: HudDrawer,
    hud: HudSnapshot,
    touchSettings: TouchSettings,
    onUpdateTouchSettings: (TouchSettings) -> Unit,
    onOpenCustomizeControls: () -> Unit,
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
                        HudDrawer.FURNACE -> Triple(Icons.Rounded.LocalFireDepartment, "FURNACE", SolarGold)
                        HudDrawer.ISLAND -> Triple(Icons.Rounded.Landscape, "ISLAND UPGRADES", VoidEmerald)
                        HudDrawer.ALTAR -> Triple(Icons.Rounded.AutoAwesome, "ALTAR & PORTAL", ArcaneAmethyst)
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
                HudDrawer.FURNACE -> FurnaceContent(hud, slotArray, onCommand)
                HudDrawer.ISLAND -> IslandUpgradesContent(hud, slotArray, onCommand)
                HudDrawer.ALTAR -> BossAltarContent(hud, slotArray, onCommand)
                HudDrawer.SETTINGS -> SettingsContent(
                    hud = hud,
                    touchSettings = touchSettings,
                    onUpdateTouchSettings = onUpdateTouchSettings,
                    onOpenCustomizeControls = onOpenCustomizeControls,
                    onCommand = onCommand,
                )
            }
        }
    }
}

@Composable
private fun FurnaceContent(
    hud: HudSnapshot,
    slotArray: Array<com.example.game.core.InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    val packFuel = InventoryOps.totalFuelCharges(slotArray)
    val totalAvailableFuel = hud.furnaceFuelCharges + packFuel
    val activeRecipe = hud.activeFurnaceRecipeId?.let { id ->
        ProgressionRegistry.furnaceRecipes.find { it.id == id }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Fuel status + active smelting progress
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                .border(1.dp, if (activeRecipe != null) SolarGold.copy(alpha = 0.7f) else SteelBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "LIT CHARGES: ${hud.furnaceFuelCharges}   •   PACK FUEL: $packFuel",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (totalAvailableFuel > 0) SolarGold else CrimsonHeart,
                )
                if (activeRecipe != null) {
                    Text(
                        text = "SMELTING ${ItemRegistry.nameOf(activeRecipe.outputItemId).uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SolarGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (activeRecipe != null) {
                LinearProgressIndicator(
                    progress = { hud.furnaceProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = SolarGold,
                    trackColor = SteelSurface,
                )
            }
            Text(
                text = "Fuel values: Coal (8) · Logs (4) · Planks (2) · Stick (1)",
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        }

        // Smelting & cooking list
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(ProgressionRegistry.furnaceRecipes, key = { it.id }) { recipe ->
                val have = InventoryOps.countOf(slotArray, recipe.inputItemId)
                val busy = activeRecipe != null
                val canStart = !busy && have >= 1 && totalAvailableFuel > 0
                val isCurrent = activeRecipe?.id == recipe.id
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                        .border(
                            1.dp,
                            when {
                                isCurrent -> SolarGold
                                canStart -> VoidEmerald.copy(alpha = 0.65f)
                                else -> SteelBorder
                            },
                            RoundedCornerShape(6.dp),
                        )
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PixelItemIcon(recipe.outputItemId, Modifier.size(34.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ItemRegistry.nameOf(recipe.outputItemId),
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispIvory,
                        )
                        Text(
                            text = "${ItemRegistry.nameOf(recipe.inputItemId)} $have/1   •   +${recipe.xpReward} XP",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (canStart) VoidEmerald else MutedMist,
                        )
                    }
                    Button(
                        onClick = { onCommand(GameCommand.StartSmelt(recipe.id)) },
                        enabled = canStart,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold,
                            contentColor = ObsidianSlateDeep,
                            disabledContainerColor = SteelSurface,
                            disabledContentColor = MutedMist,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("smelt_${recipe.id}"),
                    ) {
                        val actionLabel = when {
                            isCurrent -> "BUSY..."
                            recipe.id.startsWith("cook_") -> "COOK"
                            else -> "SMELT"
                        }
                        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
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
                if (selectedTab == CraftTab.TOOLS) {
                    item(key = "enchant_bar") {
                        val heldSlot = hud.slots.getOrNull(hud.selectedHotbarIndex)
                        val heldDef = heldSlot?.let { ItemRegistry.get(it.itemId) }
                        val canHoldEnchant = heldDef != null &&
                            heldDef.toolType != com.example.game.core.ToolType.NONE &&
                            heldDef.toolType != com.example.game.core.ToolType.SWORD
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                                .border(1.dp, ArcaneAmethyst.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = if (canHoldEnchant) {
                                    "ENCHANT HELD: ${heldDef!!.name}" +
                                        if (heldSlot!!.enchant != com.example.game.core.ToolEnchant.NONE) {
                                            " (${com.example.game.core.ToolEnchant.displayName(heldSlot.enchant)})"
                                        } else ""
                                } else {
                                    "ENCHANT (Select a Pickaxe/Shovel/Axe/Hoe/Shears)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = ArcaneAmethyst,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Odds: Fortune I 45% · Fortune II 27% · Silk Touch 18% · Fortune III 10%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedMist,
                            )
                            val rollCosts = ProgressionRegistry.ENCHANT_ROLL_COST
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
                                        text = "ROLL ENCHANT",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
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
                                text = "${ItemRegistry.nameOf(recipe.outputItemId)} ×${recipe.outputCount}",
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
                                "${InventoryOps.labelFor(c)} ${InventoryOps.countFor(slotArray, c)}/${c.count}"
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
    var selectedTab by remember { mutableStateOf(0) } // 0 = Boss Altar, 1 = End Portal

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("BOSS ALTAR", "END PORTAL").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                val accent = if (idx == 0) ArcaneAmethyst else VoidEmerald
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) accent.copy(alpha = 0.25f) else SteelSurface)
                        .border(1.5.dp, if (active) accent else SteelBorder, RoundedCornerShape(6.dp))
                        .testTag(if (idx == 0) "tab_boss_altar" else "tab_end_portal")
                        .clickable { selectedTab = idx },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) accent else CrispIvory)
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        text = "Craft an Altar Orb (Craft → Farm & Orbs) and activate it anytime to summon that tier's boss for trophies, relics, and Ender Eyes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMist,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                items(ProgressionRegistry.bosses, key = { it.id }) { boss ->
                    val rec = hud.bossProgress.getOrNull(boss.id)
                    val orbCount = InventoryOps.countOf(slotArray, boss.orbItemId)
                    val canSummon = orbCount > 0 && hud.activeBoss == null && hud.activeDragon == null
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
                            Text(if (hud.activeBoss != null || hud.activeDragon != null) "ACTIVE" else "SUMMON", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            val eyesOwned = InventoryOps.countOf(slotArray, com.example.game.core.ItemId.ENDER_EYE)
            val needed = ProgressionRegistry.END_PORTAL_REQUIRED_EYES
            val canSocket = hud.portalUnlocked && hud.portalEyesSocketed < needed && eyesOwned > 0
            val canEnter = hud.portalActive && hud.activeDragon == null && hud.activeBoss == null

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                            .border(
                                1.5.dp,
                                when {
                                    hud.portalActive -> ArcaneAmethyst
                                    hud.portalUnlocked -> VoidEmerald
                                    else -> SteelBorder
                                },
                                RoundedCornerShape(8.dp),
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PixelItemIcon(com.example.game.core.ItemId.ENDER_EYE, Modifier.size(40.dp))
                                Column {
                                    Text("END PORTAL ARCH", style = MaterialTheme.typography.titleLarge, color = CrispIvory)
                                    Text(
                                        text = when {
                                            hud.portalActive -> "Portal ignited — Ender Void Dragon awaits!"
                                            hud.portalUnlocked -> "Unlocked! Socket $needed Ender Eyes to ignite."
                                            else -> "Unlocks at Phase 8 · The End (1,850 core breaks)"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (hud.portalUnlocked) VoidEmerald else MutedMist,
                                    )
                                }
                            }
                            if (hud.dragonDefeatedCount > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .background(SolarGold.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .border(1.dp, SolarGold, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(Icons.Rounded.EmojiEvents, contentDescription = "Dragon Slain", tint = SolarGold, modifier = Modifier.size(16.dp))
                                    Text("×${hud.dragonDefeatedCount}", style = MaterialTheme.typography.labelLarge, color = SolarGold)
                                }
                            }
                        }

                        // 6 Ender Eye Socket Pips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (i in 0 until needed) {
                                val filled = i < hud.portalEyesSocketed
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .background(
                                            if (filled) VoidEmerald.copy(alpha = 0.25f) else SteelSurface.copy(alpha = 0.5f),
                                            RoundedCornerShape(6.dp),
                                        )
                                        .border(
                                            1.5.dp,
                                            if (filled) VoidEmerald else SteelBorder,
                                            RoundedCornerShape(6.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (filled) {
                                        PixelItemIcon(com.example.game.core.ItemId.ENDER_EYE, Modifier.size(28.dp))
                                    } else {
                                        Text("${i + 1}", style = MaterialTheme.typography.labelMedium, color = MutedMist)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Ender Eyes owned: $eyesOwned  ·  Socketed: ${hud.portalEyesSocketed}/$needed",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (eyesOwned > 0 || hud.portalActive) VoidEmerald else MutedMist,
                            )
                            Text(
                                text = "Break progress: ${hud.blocksMined}/1850",
                                style = MaterialTheme.typography.labelMedium,
                                color = SolarGold,
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCommand(GameCommand.SocketEnderEye) },
                                enabled = canSocket,
                                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_socket_eye"),
                            ) {
                                Text(
                                    if (hud.portalEyesSocketed >= needed) "ALL SOCKETED" else "SOCKET EYE",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            Button(
                                onClick = { onCommand(GameCommand.EnterEndPortal) },
                                enabled = canEnter,
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmethyst, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_enter_portal"),
                            ) {
                                Text(
                                    when {
                                        hud.activeDragon != null -> "DRAGON ACTIVE"
                                        hud.dragonDefeatedCount > 0 -> "FIGHT AGAIN"
                                        else -> "ENTER PORTAL"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = "Tip: Smash all 4 hovering Void Crystals first so the Ender Void Dragon stops regenerating health. Defeating it raises the Dragon Egg trophy monument on your island.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMist,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsContent(
    hud: HudSnapshot,
    touchSettings: TouchSettings,
    onUpdateTouchSettings: (TouchSettings) -> Unit,
    onOpenCustomizeControls: () -> Unit,
    onCommand: (GameCommand) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Touch, 1 = Video & Audio

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("TOUCH CONTROLS", "VIDEO & AUDIO").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                val accent = if (idx == 0) VoidEmerald else SolarGold
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) accent.copy(alpha = 0.25f) else SteelSurface)
                        .border(1.5.dp, if (active) accent else SteelBorder, RoundedCornerShape(6.dp))
                        .testTag(if (idx == 0) "tab_settings_touch" else "tab_settings_video")
                        .clickable { selectedTab = idx },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) accent else CrispIvory)
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Text("CONTROL MODE", style = MaterialTheme.typography.labelLarge, color = VoidEmerald)
                }
                items(ControlMode.entries) { mode ->
                    val active = touchSettings.controlMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (active) VoidEmerald.copy(alpha = 0.14f) else ObsidianSlateDeep)
                            .border(1.5.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp))
                            .testTag("mode_${mode.name.lowercase()}")
                            .clickable { onUpdateTouchSettings(touchSettings.copy(controlMode = mode)) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, style = MaterialTheme.typography.titleMedium, color = if (active) VoidEmerald else CrispIvory)
                            Text(mode.subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedMist)
                        }
                        if (active) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = VoidEmerald, modifier = Modifier.size(22.dp))
                        }
                    }
                }
                item {
                    Button(
                        onClick = onOpenCustomizeControls,
                        colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmethyst, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("btn_customize_controls"),
                    ) {
                        Text("CUSTOMIZE CONTROLS (DRAG, SCALE, OPACITY)", style = MaterialTheme.typography.labelLarge)
                    }
                }
                item {
                    Text("Sensitivity (${touchSettings.sensitivity} / 100)", style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Slider(
                        value = touchSettings.sensitivity.toFloat(),
                        onValueChange = {
                            onUpdateTouchSettings(touchSettings.copy(sensitivity = it.toInt().coerceIn(0, 100)))
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(thumbColor = VoidEmerald, activeTrackColor = VoidEmerald),
                    )
                }
                item {
                    Text("Global Button Scale (${(touchSettings.globalScale * 100).toInt()}%)", style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Slider(
                        value = touchSettings.globalScale,
                        onValueChange = { onUpdateTouchSettings(touchSettings.copy(globalScale = it)) },
                        valueRange = 0.70f..1.50f,
                        colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
                    )
                }
                item {
                    Text("Global HUD Opacity (${(touchSettings.globalOpacity * 100).toInt()}%)", style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Slider(
                        value = touchSettings.globalOpacity,
                        onValueChange = { onUpdateTouchSettings(touchSettings.copy(globalOpacity = it)) },
                        valueRange = 0.25f..1.00f,
                        colors = SliderDefaults.colors(thumbColor = ArcaneAmethyst, activeTrackColor = ArcaneAmethyst),
                    )
                }
                item {
                    ToggleRow("Split Controls (Crosshair in D-Pad)", touchSettings.splitControls) {
                        onUpdateTouchSettings(touchSettings.copy(splitControls = it))
                    }
                }
                item {
                    ToggleRow("Auto-Jump 1-Block Ledges", touchSettings.autoJump) {
                        onUpdateTouchSettings(touchSettings.copy(autoJump = it))
                    }
                }
                item {
                    ToggleRow("Sprint Using Joystick", touchSettings.sprintUsingJoystick) {
                        onUpdateTouchSettings(touchSettings.copy(sprintUsingJoystick = it))
                    }
                }
                item {
                    ToggleRow("Static Joystick (Lock Anchor)", touchSettings.staticJoystick) {
                        onUpdateTouchSettings(touchSettings.copy(staticJoystick = it))
                    }
                }
                item {
                    ToggleRow("Toggle Crouch (Off = Hold)", touchSettings.toggleCrouch) {
                        onUpdateTouchSettings(touchSettings.copy(toggleCrouch = it))
                    }
                }
                item {
                    ToggleRow("Invert Y-Axis", touchSettings.invertYAxis) {
                        onUpdateTouchSettings(touchSettings.copy(invertYAxis = it))
                    }
                }
                item {
                    ToggleRow("Lefty Mode (Swap Zones)", touchSettings.leftyMode) {
                        onUpdateTouchSettings(touchSettings.copy(leftyMode = it))
                    }
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Text("Field of View (${hud.fov.toInt()}°)", style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Slider(
                        value = hud.fov,
                        onValueChange = {
                            onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), it, hud.soundEnabled, hud.showFps, touchSettings.autoJump))
                        },
                        valueRange = 58f..92f,
                        colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
                    )
                }
                item {
                    ToggleRow("Sound Effects (Offline PCM)", hud.soundEnabled) {
                        onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, it, hud.showFps, touchSettings.autoJump))
                    }
                }
                item {
                    ToggleRow("Show FPS & Coordinates", hud.showFps) {
                        onCommand(GameCommand.UpdateSettings(touchSettings.lookSensitivityMultiplier(), hud.fov, hud.soundEnabled, it, touchSettings.autoJump))
                    }
                }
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
