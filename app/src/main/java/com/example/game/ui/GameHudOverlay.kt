package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.HudDrawer
import com.example.game.core.CameraMode
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.ItemRegistry
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.ArmorSilver
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.HungerAmber
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    input: InputState,
    onCommand: (GameCommand) -> Unit,
    onToggleDrawer: (HudDrawer) -> Unit,
    onTogglePause: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Open-screen drag-to-look touch pad (isolated behind HUD controls)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val pointerId = down.id
                        var lastPos = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!change.pressed) break
                            val delta = change.position - lastPos
                            lastPos = change.position
                            input.addLookDelta(delta.x, delta.y)
                        }
                    }
                },
        )

        // 2. Hit flash & Void rescue screen vignettes
        if (hud.hitFlashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CrimsonHeart.copy(alpha = hud.hitFlashAlpha * 0.35f)),
            )
        }
        if (hud.voidRescueAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ArcaneAmethyst.copy(alpha = hud.voidRescueAlpha * 0.55f)),
            )
        }

        // 3. Center Crosshair & Circular Break Progress Arc
        Box(modifier = Modifier.align(Alignment.Center)) {
            Canvas(modifier = Modifier.size(44.dp)) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawLine(Color.White.copy(alpha = 0.85f), Offset(c.x - 8.dp.toPx(), c.y), Offset(c.x + 8.dp.toPx(), c.y), strokeWidth = 2.dp.toPx())
                drawLine(Color.White.copy(alpha = 0.85f), Offset(c.x, c.y - 8.dp.toPx()), Offset(c.x, c.y + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
                if (hud.breakProgress > 0.01f) {
                    drawArc(
                        color = VoidEmerald,
                        startAngle = -90f,
                        sweepAngle = 360f * hud.breakProgress,
                        useCenter = false,
                        topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                        size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            if (hud.targetBlockName.isNotEmpty()) {
                Text(
                    text = hud.targetBlockName,
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(top = 50.dp)
                        .background(ObsidianSlatePanel, RoundedCornerShape(4.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // 4. Inset-Safe HUD Chrome
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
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
                    Icon(Icons.Rounded.Explore, contentDescription = "Phase", tint = VoidEmerald, modifier = Modifier.size(16.dp))
                    Column {
                        Text(
                            text = "P${hud.phaseIndex + 1} · ${hud.phaseName}",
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
                        text = "${hud.blocksMined}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SolarGold,
                    )
                }
                if (hud.showFps) {
                    Text(
                        text = "${hud.fps} FPS · ${hud.dayTimeLabel} · ${hud.coordsText}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedMist,
                        modifier = Modifier
                            .background(ObsidianSlateDeep.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            // Top-Center Boss Health Bar / Toast
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 320.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                            Text("${boss.hp.roundToInt()}/${boss.maxHp.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = CrispIvory)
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

                AnimatedVisibility(
                    visible = hud.toast != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    hud.toast?.let { t ->
                        Text(
                            text = t.message,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(t.accentHex),
                            modifier = Modifier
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
                HudIconButton(
                    icon = Icons.Rounded.Construction,
                    contentDesc = "Craft & Pack",
                    tag = "btn_open_craft",
                    tint = SolarGold,
                    onClick = { onToggleDrawer(HudDrawer.CRAFT) },
                )
                HudIconButton(
                    icon = Icons.Rounded.Landscape,
                    contentDesc = "Island Upgrades",
                    tag = "btn_open_island",
                    tint = VoidEmerald,
                    onClick = { onToggleDrawer(HudDrawer.ISLAND) },
                )
                HudIconButton(
                    icon = Icons.Rounded.AutoAwesome,
                    contentDesc = "Boss Altar",
                    tag = "btn_open_altar",
                    tint = ArcaneAmethyst,
                    onClick = { onToggleDrawer(HudDrawer.ALTAR) },
                )
                HudIconButton(
                    icon = if (hud.cameraMode == CameraMode.FIRST_PERSON) Icons.Rounded.Videocam else Icons.Rounded.Person,
                    contentDesc = "Toggle Camera",
                    tag = "btn_toggle_camera",
                    tint = CrispIvory,
                    onClick = { onCommand(GameCommand.ToggleCamera) },
                )
                HudIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDesc = "Pause",
                    tag = "btn_pause",
                    tint = MutedMist,
                    onClick = onTogglePause,
                )
            }

            // Bottom-Left: Virtual Joystick + Sneak Toggle
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 8.dp, start = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                VirtualJoystick(input = input)
                Box(
                    modifier = Modifier
                        .size(width = 84.dp, height = 48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (hud.isSneaking) VoidEmerald.copy(alpha = 0.28f) else ObsidianSlatePanel)
                        .border(
                            1.5.dp,
                            if (hud.isSneaking) VoidEmerald else SteelBorder,
                            RoundedCornerShape(8.dp),
                        )
                        .testTag("btn_sneak")
                        .clickable { onCommand(GameCommand.ToggleSneak) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hud.isSneaking) "SNEAK ON" else "SNEAK",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.isSneaking) VoidEmerald else CrispIvory,
                    )
                }
            }

            // Bottom-Center: Status Bars + 9-Slot Hotbar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Favorite, contentDescription = "Health", tint = CrimsonHeart, modifier = Modifier.size(14.dp))
                        Text("${hud.health.roundToInt()}/${hud.maxHealth.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = CrispIvory)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.LocalFireDepartment, contentDescription = "Hunger", tint = HungerAmber, modifier = Modifier.size(14.dp))
                        Text("${hud.hunger.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = CrispIvory)
                    }
                    if (hud.armorDefense > 0f) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = "Armor", tint = ArmorSilver, modifier = Modifier.size(14.dp))
                            Text("${hud.armorDefense.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = ArmorSilver)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("LV${hud.level}", style = MaterialTheme.typography.labelMedium, color = VoidEmerald)
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(4.dp)
                                .background(ObsidianSlateDeep, RoundedCornerShape(2.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(hud.xpProgress)
                                    .background(SolarGold, RoundedCornerShape(2.dp)),
                            )
                        }
                    }
                }

                // 9-slot Hotbar + Pack shortcut
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                        .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                        .padding(3.dp),
                ) {
                    for (i in 0 until 9) {
                        val slot = hud.slots.getOrNull(i)
                        val selected = i == hud.selectedHotbarIndex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (selected) SteelHighlight.copy(alpha = 0.55f) else ObsidianSlateDeep.copy(alpha = 0.85f))
                                .border(
                                    if (selected) 2.dp else 1.dp,
                                    if (selected) VoidEmerald else SteelBorder,
                                    RoundedCornerShape(6.dp),
                                )
                                .testTag("hotbar_slot_$i")
                                .clickable { onCommand(GameCommand.SelectHotbar(i)) },
                        ) {
                            if (slot != null && !slot.isEmpty) {
                                PixelItemIcon(
                                    itemId = slot.itemId,
                                    modifier = Modifier
                                        .size(30.dp)
                                        .align(Alignment.Center),
                                )
                                if (slot.count > 1) {
                                    Text(
                                        text = "${slot.count}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = CrispIvory,
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 3.dp, bottom = 1.dp),
                                    )
                                }
                                // Tool durability strip
                                val maxDur = ItemRegistry.get(slot.itemId)?.toolTier?.durability ?: 0
                                if (maxDur > 0 && slot.durability in 1 until maxDur) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(Color.Black),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .fillMaxWidth((slot.durability.toFloat() / maxDur).coerceIn(0f, 1f))
                                                .background(VoidEmerald),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    // Compact Inventory Button
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(ObsidianSlateDeep.copy(alpha = 0.9f))
                            .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .testTag("btn_open_pack")
                            .clickable { onToggleDrawer(HudDrawer.CRAFT) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.GridView, contentDescription = "Backpack", tint = SolarGold, modifier = Modifier.size(22.dp))
                    }
                }
            }

            // Bottom-Right: Thumb Action Cluster (Mine Hold, Place Tap, Jump, Attack)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 8.dp, end = 4.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (hud.activeBoss != null) {
                        HoldActionCircle(
                            label = "HIT",
                            accent = CrimsonHeart,
                            sizeDp = 56,
                            tag = "btn_attack",
                            icon = { Icon(Icons.Rounded.SportsMartialArts, contentDescription = "Attack", tint = CrimsonHeart, modifier = Modifier.size(24.dp)) },
                            onPressChanged = { pressed -> if (pressed) input.attackQueued = true },
                        )
                    }
                    HoldActionCircle(
                        label = "PLACE",
                        accent = SolarGold,
                        sizeDp = 56,
                        tag = "btn_place",
                        icon = { Icon(Icons.Rounded.AddBox, contentDescription = "Place or Use", tint = SolarGold, modifier = Modifier.size(24.dp)) },
                        onPressChanged = { pressed -> if (pressed) input.placeQueued = true },
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    HoldActionCircle(
                        label = "JUMP",
                        accent = ArcaneAmethyst,
                        sizeDp = 58,
                        tag = "btn_jump",
                        icon = { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Jump", tint = ArcaneAmethyst, modifier = Modifier.size(26.dp)) },
                        onPressChanged = { pressed -> if (pressed) input.jumpQueued = true },
                    )
                    HoldActionCircle(
                        label = "MINE",
                        accent = VoidEmerald,
                        sizeDp = 76,
                        tag = "btn_mine",
                        icon = { Icon(Icons.Rounded.Construction, contentDescription = "Mine", tint = VoidEmerald, modifier = Modifier.size(30.dp)) },
                        onPressChanged = { pressed -> input.isMining = pressed },
                    )
                }
            }
        }
    }
}

@Composable
private fun HudIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
private fun HoldActionCircle(
    label: String,
    accent: Color,
    sizeDp: Int,
    tag: String,
    icon: @Composable () -> Unit,
    onPressChanged: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.38f) else ObsidianSlatePanel)
            .border(if (pressed) 2.5.dp else 1.5.dp, accent, CircleShape)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = true)
                    pressed = true
                    onPressChanged(true)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.changes.none { it.pressed }) break
                        }
                    } finally {
                        pressed = false
                        onPressChanged(false)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Text(label, fontSize = 8.sp, style = MaterialTheme.typography.labelSmall, color = CrispIvory)
        }
    }
}

@Composable
private fun VirtualJoystick(input: InputState) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    val maxRadius = 42f

    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(ObsidianSlatePanel.copy(alpha = 0.55f))
            .border(1.5.dp, SteelBorder, CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id
                    val center = Offset(size.width / 2f, size.height / 2f)
                    fun updateFrom(pos: Offset) {
                        var dx = pos.x - center.x
                        var dy = pos.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        val rPx = maxRadius * density
                        if (dist > rPx && dist > 0.01f) {
                            dx = dx / dist * rPx
                            dy = dy / dist * rPx
                        }
                        knobX = dx
                        knobY = dy
                        val nx = (dx / rPx).coerceIn(-1f, 1f)
                        val ny = (-dy / rPx).coerceIn(-1f, 1f)
                        input.moveX = if (kotlin.math.abs(nx) < 0.12f) 0f else nx
                        input.moveY = if (kotlin.math.abs(ny) < 0.12f) 0f else ny
                    }
                    updateFrom(down.position)
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull { it.id == pointerId } ?: break
                            if (!ch.pressed) break
                            ch.consume()
                            updateFrom(ch.position)
                        }
                    } finally {
                        knobX = 0f
                        knobY = 0f
                        input.moveX = 0f
                        input.moveY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(SteelHighlight.copy(alpha = 0.25f), radius = 16.dp.toPx(), center = c)
            drawCircle(
                color = VoidEmerald.copy(alpha = 0.85f),
                radius = 22.dp.toPx(),
                center = Offset(c.x + knobX, c.y + knobY),
            )
            drawCircle(
                color = CrispIvory.copy(alpha = 0.7f),
                radius = 22.dp.toPx(),
                center = Offset(c.x + knobX, c.y + knobY),
                style = Stroke(2.dp.toPx()),
            )
        }
    }
}
