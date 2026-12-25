package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.core.ControlMode
import com.example.game.core.HudElementId
import com.example.game.core.HudElementPlacement
import com.example.game.core.TouchSettings
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlate
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

/**
 * Full-screen interactive Bedrock-style Customize Controls editor.
 * Every virtual button, movement pad, and hotbar can be dragged freely,
 * scaled individually, and tuned for opacity directly over the live 3D world.
 */
@Composable
fun TouchCustomizeOverlay(
    settings: TouchSettings,
    onUpdate: (TouchSettings) -> Unit,
    onDone: () -> Unit,
) {
    BackHandler(onBack = onDone)
    var selected by remember { mutableStateOf(HudElementId.MOVEMENT) }
    val density = LocalDensity.current.density

    val moveAlign = if (settings.leftyMode) Alignment.BottomEnd else Alignment.BottomStart
    val actionAlign = if (settings.leftyMode) Alignment.BottomStart else Alignment.BottomEnd
    val leftEdgePad = if (settings.leftyMode) 0.dp else 16.dp
    val rightEdgePad = if (settings.leftyMode) 16.dp else 0.dp

    fun updatePlacement(id: HudElementId, transform: (HudElementPlacement) -> HudElementPlacement) {
        val next = transform(settings.placementFor(id))
        val clamped = next.copy(
            offsetX = next.offsetX.coerceIn(-480f, 480f),
            offsetY = next.offsetY.coerceIn(-280f, 280f),
            scale = next.scale.coerceIn(0.65f, 1.65f),
            opacity = next.opacity.coerceIn(0.25f, 1.0f),
        )
        onUpdate(settings.copy(placements = settings.placements + (id to clamped)))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianSlateDeep.copy(alpha = 0.52f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(10.dp),
    ) {
        // Live draggable HUD items preview
        Box(modifier = Modifier.fillMaxSize()) {
            // Movement pad (Joystick or D-Pad)
            DraggablePreviewItem(
                id = HudElementId.MOVEMENT,
                selected = selected == HudElementId.MOVEMENT,
                settings = settings,
                modifier = Modifier
                    .align(moveAlign)
                    .padding(bottom = 66.dp, start = leftEdgePad, end = rightEdgePad),
                onSelect = { selected = HudElementId.MOVEMENT },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.MOVEMENT) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                val sz = (116f * scale).dp
                Box(
                    modifier = Modifier
                        .size(sz)
                        .alpha(alpha)
                        .clip(if (settings.controlMode == ControlMode.DPAD_TAP) RoundedCornerShape(14.dp) else CircleShape)
                        .background(ObsidianSlatePanel)
                        .border(2.dp, if (selected == HudElementId.MOVEMENT) VoidEmerald else SteelBorder, if (settings.controlMode == ControlMode.DPAD_TAP) RoundedCornerShape(14.dp) else CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (settings.controlMode == ControlMode.DPAD_TAP) Icons.Rounded.GridOn else Icons.Rounded.Gamepad,
                        contentDescription = stringResource(R.string.customize_cd_move_pad),
                        tint = VoidEmerald,
                        modifier = Modifier.size((32f * scale).dp),
                    )
                }
            }

            // Sneak (anchored upper-left high above movement pad; mirrors to upper-right in Lefty Mode)
            val sneakAlign = if (settings.leftyMode) Alignment.TopEnd else Alignment.TopStart
            DraggablePreviewItem(
                id = HudElementId.SNEAK,
                selected = selected == HudElementId.SNEAK,
                settings = settings,
                modifier = Modifier
                    .align(sneakAlign)
                    .padding(top = 76.dp, start = if (settings.leftyMode) 0.dp else 14.dp, end = if (settings.leftyMode) 14.dp else 0.dp),
                onSelect = { selected = HudElementId.SNEAK },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.SNEAK) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                Box(
                    modifier = Modifier
                        .size(
                            width = (88f * scale).coerceAtLeast(48f).dp,
                            height = (48f * scale).coerceAtLeast(48f).dp,
                        )
                        .alpha(alpha)
                        .clip(RoundedCornerShape(8.dp))
                        .background(ObsidianSlatePanel)
                        .border(2.dp, if (selected == HudElementId.SNEAK) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.hud_btn_sneak), style = MaterialTheme.typography.labelSmall, color = CrispIvory) }
            }

            // Sprint
            DraggablePreviewItem(
                id = HudElementId.SPRINT,
                selected = selected == HudElementId.SPRINT,
                settings = settings,
                modifier = Modifier
                    .align(moveAlign)
                    .padding(bottom = 144.dp, start = if (settings.leftyMode) 0.dp else 140.dp, end = if (settings.leftyMode) 140.dp else 0.dp),
                onSelect = { selected = HudElementId.SPRINT },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.SPRINT) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                PreviewCircle(stringResource(R.string.hud_btn_sprint), SolarGold, 50f * scale, alpha, selected == HudElementId.SPRINT) {
                    Icon(Icons.AutoMirrored.Rounded.DirectionsRun, contentDescription = null, tint = SolarGold, modifier = Modifier.size((20f * scale).dp))
                }
            }

            // Jump
            DraggablePreviewItem(
                id = HudElementId.JUMP,
                selected = selected == HudElementId.JUMP,
                settings = settings,
                modifier = Modifier
                    .align(actionAlign)
                    .padding(bottom = 16.dp, end = if (settings.leftyMode) 0.dp else 94.dp, start = if (settings.leftyMode) 94.dp else 0.dp),
                onSelect = { selected = HudElementId.JUMP },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.JUMP) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                PreviewCircle(stringResource(R.string.hud_btn_jump), ArcaneAmethyst, 58f * scale, alpha, selected == HudElementId.JUMP) {
                    Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = ArcaneAmethyst, modifier = Modifier.size((22f * scale).dp))
                }
            }

            // Mine
            DraggablePreviewItem(
                id = HudElementId.MINE,
                selected = selected == HudElementId.MINE,
                settings = settings,
                modifier = Modifier
                    .align(actionAlign)
                    .padding(bottom = 16.dp, end = if (settings.leftyMode) 0.dp else 10.dp, start = if (settings.leftyMode) 10.dp else 0.dp),
                onSelect = { selected = HudElementId.MINE },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.MINE) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                PreviewCircle(stringResource(R.string.hud_btn_mine), VoidEmerald, 74f * scale, alpha, selected == HudElementId.MINE) {
                    Icon(Icons.Rounded.Construction, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size((26f * scale).dp))
                }
            }

            // Place
            DraggablePreviewItem(
                id = HudElementId.PLACE,
                selected = selected == HudElementId.PLACE,
                settings = settings,
                modifier = Modifier
                    .align(actionAlign)
                    .padding(bottom = 98.dp, end = if (settings.leftyMode) 0.dp else 16.dp, start = if (settings.leftyMode) 16.dp else 0.dp),
                onSelect = { selected = HudElementId.PLACE },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.PLACE) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                PreviewCircle(stringResource(R.string.hud_btn_place), SolarGold, 56f * scale, alpha, selected == HudElementId.PLACE) {
                    Icon(Icons.Rounded.AddBox, contentDescription = null, tint = SolarGold, modifier = Modifier.size((22f * scale).dp))
                }
            }

            // Attack
            DraggablePreviewItem(
                id = HudElementId.ATTACK,
                selected = selected == HudElementId.ATTACK,
                settings = settings,
                modifier = Modifier
                    .align(actionAlign)
                    .padding(bottom = 98.dp, end = if (settings.leftyMode) 0.dp else 82.dp, start = if (settings.leftyMode) 82.dp else 0.dp),
                onSelect = { selected = HudElementId.ATTACK },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.ATTACK) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                PreviewCircle(stringResource(R.string.hud_btn_hit), CrimsonHeart, 56f * scale, alpha, selected == HudElementId.ATTACK) {
                    Icon(Icons.Rounded.SportsMartialArts, contentDescription = null, tint = CrimsonHeart, modifier = Modifier.size((22f * scale).dp))
                }
            }

            // Hotbar
            DraggablePreviewItem(
                id = HudElementId.HOTBAR,
                selected = selected == HudElementId.HOTBAR,
                settings = settings,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                onSelect = { selected = HudElementId.HOTBAR },
                onDragDp = { dx, dy -> updatePlacement(HudElementId.HOTBAR) { it.copy(offsetX = it.offsetX + dx, offsetY = it.offsetY + dy) } },
            ) { scale, alpha ->
                Row(
                    modifier = Modifier
                        .widthIn(min = 48.dp)
                        .heightIn(min = 48.dp)
                        .alpha(alpha)
                        .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                        .border(2.dp, if (selected == HudElementId.HOTBAR) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.DragIndicator, contentDescription = null, tint = VoidEmerald, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.customize_hotbar_label, (scale * 100).roundToInt()), style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                }
            }
        }

        // Top Docked Inspector Bar
        val cur = settings.placementFor(selected)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .background(ObsidianSlate.copy(alpha = 0.94f), RoundedCornerShape(10.dp))
                .border(1.5.dp, VoidEmerald, RoundedCornerShape(10.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(stringResource(R.string.customize_header, selected.label.uppercase()), style = MaterialTheme.typography.titleMedium, color = CrispIvory)
                    Text(stringResource(R.string.customize_subtitle), style = MaterialTheme.typography.labelSmall, color = MutedMist)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onUpdate(settings.copy(placements = settings.placements - selected)) },
                        modifier = Modifier.height(48.dp).testTag("btn_reset_element"),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = SolarGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.customize_reset_one), style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                    }
                    OutlinedButton(
                        onClick = { onUpdate(settings.copy(placements = emptyMap())) },
                        modifier = Modifier.height(48.dp).testTag("btn_reset_all_controls"),
                    ) {
                        Text(stringResource(R.string.customize_reset_all), style = MaterialTheme.typography.labelSmall, color = CrimsonHeart)
                    }
                    Button(
                        onClick = onDone,
                        colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                        modifier = Modifier.height(48.dp).testTag("btn_done_customize"),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.customize_done), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.customize_scale_label, (cur.scale * 100).roundToInt()), style = MaterialTheme.typography.labelSmall, color = VoidEmerald)
                    Slider(
                        value = cur.scale,
                        onValueChange = { v -> updatePlacement(selected) { it.copy(scale = v) } },
                        valueRange = 0.65f..1.65f,
                        modifier = Modifier.testTag("slider_customize_scale"),
                        colors = SliderDefaults.colors(thumbColor = VoidEmerald, activeTrackColor = VoidEmerald),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.customize_opacity_label, (cur.opacity * 100).roundToInt()), style = MaterialTheme.typography.labelSmall, color = SolarGold)
                    Slider(
                        value = cur.opacity,
                        onValueChange = { v -> updatePlacement(selected) { it.copy(opacity = v) } },
                        valueRange = 0.25f..1.0f,
                        modifier = Modifier.testTag("slider_customize_opacity"),
                        colors = SliderDefaults.colors(thumbColor = SolarGold, activeTrackColor = SolarGold),
                    )
                }
            }
        }
    }
}

@Composable
private fun DraggablePreviewItem(
    id: HudElementId,
    selected: Boolean,
    settings: TouchSettings,
    modifier: Modifier,
    onSelect: () -> Unit,
    onDragDp: (Float, Float) -> Unit,
    content: @Composable (scale: Float, alpha: Float) -> Unit,
) {
    val p = settings.placementFor(id)
    val density = LocalDensity.current.density
    val scale = settings.effectiveScale(id)
    val alpha = settings.effectiveOpacity(id)

    Box(
        modifier = modifier
            .offset { IntOffset((p.offsetX * density).roundToInt(), (p.offsetY * density).roundToInt()) }
            .testTag("customize_${id.name.lowercase()}")
            .clickable(onClick = onSelect)
            .pointerInput(id, density) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        onDragDp(dragAmount.x / density, dragAmount.y / density)
                    },
                )
            },
    ) {
        content(scale, alpha)
    }
}

@Composable
private fun PreviewCircle(
    label: String,
    accent: Color,
    sizeDp: Float,
    alpha: Float,
    selected: Boolean,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(sizeDp.coerceAtLeast(48f).dp)
            .alpha(alpha)
            .clip(CircleShape)
            .background(ObsidianSlatePanel)
            .border(if (selected) 2.5.dp else 1.5.dp, if (selected) VoidEmerald else accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            icon()
            Text(label, fontSize = 8.sp, style = MaterialTheme.typography.labelSmall, color = CrispIvory)
        }
    }
}
