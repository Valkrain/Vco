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
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Water
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.HudDrawer
import com.example.game.core.CameraMode
import com.example.game.core.ControlMode
import com.example.game.core.GameCommand
import com.example.game.core.HudElementId
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.ItemRegistry
import com.example.game.core.TouchInputMath
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.ArmorSilver
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.HungerAmber
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StatusBurnOrange
import com.example.ui.theme.StatusPoisonGreen
import com.example.ui.theme.StatusSlowFrost
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.VoidEmerald
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    input: InputState,
    touchSettings: TouchSettings,
    onCommand: (GameCommand) -> Unit,
    onToggleDrawer: (HudDrawer) -> Unit,
    onTogglePause: () -> Unit,
) {
    val density = LocalDensity.current.density
    val tapToInteract = touchSettings.isTapToInteract()
    val showCrosshair = touchSettings.shouldShowCrosshair()
    val moveAlign = if (touchSettings.leftyMode) Alignment.BottomEnd else Alignment.BottomStart
    val actionAlign = if (touchSettings.leftyMode) Alignment.BottomStart else Alignment.BottomEnd

    fun hudOffset(id: HudElementId): IntOffset {
        val p = touchSettings.placementFor(id)
        return IntOffset((p.offsetX * density).roundToInt(), (p.offsetY * density).roundToInt())
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Open-screen Gesture Surface: Camera rotation + Tap-to-Interact (tap place/attack, hold mine)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(tapToInteract, touchSettings.staticJoystick, touchSettings.leftyMode) {
                    val slopPx = 14f * density
                    coroutineScope {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val pointerId = down.id
                            val startPos = down.position
                            var lastPos = down.position
                            var dragged = false
                            var holdMining = false
                            val viewW = size.width.coerceAtLeast(1).toFloat()
                            val viewH = size.height.coerceAtLeast(1).toFloat()

                            fun ndcOf(pos: Offset): Pair<Float, Float> {
                                val nx = (pos.x / viewW) * 2f - 1f
                                val ny = 1f - (pos.y / viewH) * 2f
                                return nx.coerceIn(-1f, 1f) to ny.coerceIn(-1f, 1f)
                            }

                            val holdJob = if (tapToInteract) {
                                launch {
                                    delay(210L)
                                    if (!dragged) {
                                        holdMining = true
                                        val (nx, ny) = ndcOf(lastPos)
                                        input.pointerMineNdcX = nx
                                        input.pointerMineNdcY = ny
                                        input.pointerMineActive = true
                                    }
                                }
                            } else null

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                    if (!change.pressed) break
                                    val delta = change.position - lastPos
                                    val totalDist = (change.position - startPos).getDistance()
                                    lastPos = change.position

                                    if (!dragged && totalDist > slopPx && !holdMining) {
                                        dragged = true
                                        holdJob?.cancel()
                                    }
                                    if (holdMining) {
                                        val (nx, ny) = ndcOf(change.position)
                                        input.pointerMineNdcX = nx
                                        input.pointerMineNdcY = ny
                                        input.addLookDelta(delta.x * 0.45f, delta.y * 0.45f)
                                    } else if (dragged || !tapToInteract) {
                                        input.addLookDelta(delta.x, delta.y)
                                    }
                                }
                                if (tapToInteract && !dragged && !holdMining) {
                                    input.pointerTapRay = ndcOf(lastPos)
                                }
                            } finally {
                                holdJob?.cancel()
                                if (holdMining) {
                                    input.pointerMineActive = false
                                }
                            }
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

        // 3. Optional Center Crosshair (Crosshair mode or D-Pad Split Controls) & Break Arc
        Box(modifier = Modifier.align(Alignment.Center)) {
            if (showCrosshair) {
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
            } else if (hud.breakProgress > 0.01f) {
                // Subtle break progress ring even in Tap-to-Interact mode
                Canvas(modifier = Modifier.size(42.dp)) {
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
            if (hud.targetBlockName.isNotEmpty() && showCrosshair) {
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
                        text = if (hud.phaseIndex < 7) "${hud.blocksMined}/${hud.nextPhaseBlocks}" else "${hud.blocksMined}",
                        style = MaterialTheme.typography.labelMedium,
                        color = SolarGold,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    val isClassic = hud.worldMode == WorldMode.CLASSIC
                    val modeColor = if (isClassic) SolarGold else VoidEmerald
                    Text(
                        text = if (isClassic) "CLASSIC" else "SKY",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        modifier = Modifier
                            .background(modeColor, RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                    if (hud.isSprinting) {
                        Text(
                            text = "SPRINT",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianSlateDeep,
                            modifier = Modifier
                                .background(SolarGold, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    if (hud.inWater) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier
                                .background(ArcaneAmethyst.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Icon(Icons.Rounded.Water, contentDescription = "Swimming", tint = CrispIvory, modifier = Modifier.size(11.dp))
                            Text("SWIM", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                        }
                    }
                    if (hud.animalCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .background(ObsidianSlateDeep.copy(alpha = 0.7f), RoundedCornerShape(4.dp))
                                .border(1.dp, SteelBorder, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Icon(Icons.Rounded.Pets, contentDescription = "Farm Animals", tint = VoidEmerald, modifier = Modifier.size(12.dp))
                            Text("${hud.animalCount}", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                        }
                    }
                    if (hud.gamepadConnected) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .background(ObsidianSlateDeep.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                                .border(1.dp, ArcaneAmethyst, RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Icon(Icons.Rounded.Gamepad, contentDescription = "Controller Connected", tint = ArcaneAmethyst, modifier = Modifier.size(12.dp))
                            Text("PAD", style = MaterialTheme.typography.labelSmall, color = ArcaneAmethyst)
                        }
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
                            Text("ENDER VOID DRAGON", style = MaterialTheme.typography.labelLarge, color = ArcaneAmethyst)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
                                for (i in 0 until 4) {
                                    Text(
                                        text = "◆",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (i < dragon.crystalsAlive) ArcaneAmethyst else SteelBorder,
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                                Text("${dragon.hp.roundToInt()}/${dragon.maxHp.roundToInt()}", style = MaterialTheme.typography.labelMedium, color = CrispIvory)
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
                    contentDesc = "Altar & Portal",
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

            // Context-sensitive pop-up pill above hotbar (Feed / Milk / Portal / Altar)
            AnimatedVisibility(
                visible = hud.contextPrompt != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp),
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
                        Text(prompt.label, style = MaterialTheme.typography.labelLarge, color = CrispIvory)
                    }
                }
            }

            // Movement Pad (Analog Joystick OR Classic 4-Way D-Pad with center sneak)
            val moveScale = touchSettings.effectiveScale(HudElementId.MOVEMENT)
            val moveAlpha = touchSettings.effectiveOpacity(HudElementId.MOVEMENT)
            Box(
                modifier = Modifier
                    .align(moveAlign)
                    .padding(
                        bottom = 66.dp,
                        start = if (touchSettings.leftyMode) 0.dp else 16.dp,
                        end = if (touchSettings.leftyMode) 16.dp else 0.dp,
                    )
                    .offset { hudOffset(HudElementId.MOVEMENT) }
                    .alpha(moveAlpha),
            ) {
                if (touchSettings.controlMode == ControlMode.DPAD_TAP) {
                    ClassicDPad(
                        input = input,
                        scale = moveScale,
                        isSneaking = hud.isSneaking,
                        toggleCrouch = touchSettings.toggleCrouch,
                        onCommand = onCommand,
                    )
                } else {
                    AnalogJoystick(
                        input = input,
                        scale = moveScale,
                        staticMode = touchSettings.staticJoystick,
                    )
                }
            }

            // Dedicated Sneak button (visible in Joystick modes; D-Pad has built-in center Sneak)
            if (touchSettings.controlMode != ControlMode.DPAD_TAP) {
                val sneakScale = touchSettings.effectiveScale(HudElementId.SNEAK)
                val sneakAlpha = touchSettings.effectiveOpacity(HudElementId.SNEAK)
                Box(
                    modifier = Modifier
                        .align(moveAlign)
                        .padding(
                            bottom = 10.dp,
                            start = if (touchSettings.leftyMode) 0.dp else 30.dp,
                            end = if (touchSettings.leftyMode) 30.dp else 0.dp,
                        )
                        .offset { hudOffset(HudElementId.SNEAK) }
                        .alpha(sneakAlpha)
                        .size(width = (88f * sneakScale).dp, height = (48f * sneakScale).coerceAtLeast(48f).dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (hud.isSneaking) VoidEmerald.copy(alpha = 0.28f) else ObsidianSlatePanel)
                        .border(1.5.dp, if (hud.isSneaking) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp))
                        .testTag("btn_sneak")
                        .pointerInput(touchSettings.toggleCrouch) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = true)
                                if (touchSettings.toggleCrouch) {
                                    onCommand(GameCommand.ToggleSneak)
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        if (ev.changes.none { it.pressed }) break
                                    }
                                } else {
                                    onCommand(GameCommand.SetSneak(true))
                                    try {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            if (ev.changes.none { it.pressed }) break
                                        }
                                    } finally {
                                        onCommand(GameCommand.SetSneak(false))
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (hud.isSneaking) "SNEAK ON" else "SNEAK",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hud.isSneaking) VoidEmerald else CrispIvory,
                    )
                }
            }

            // Dedicated Sprint Toggle button (shown above move pad)
            val sprintScale = touchSettings.effectiveScale(HudElementId.SPRINT)
            val sprintAlpha = touchSettings.effectiveOpacity(HudElementId.SPRINT)
            Box(
                modifier = Modifier
                    .align(moveAlign)
                    .padding(
                        bottom = 188.dp,
                        start = if (touchSettings.leftyMode) 0.dp else 28.dp,
                        end = if (touchSettings.leftyMode) 28.dp else 0.dp,
                    )
                    .offset { hudOffset(HudElementId.SPRINT) }
                    .alpha(sprintAlpha),
            ) {
                HoldActionCircle(
                    label = if (hud.isSprinting) "RUN" else "SPRINT",
                    accent = if (hud.isSprinting) VoidEmerald else SolarGold,
                    sizeDp = (50f * sprintScale).coerceAtLeast(48f),
                    tag = "btn_sprint",
                    icon = {
                        Icon(
                            Icons.Rounded.DirectionsRun,
                            contentDescription = "Sprint",
                            tint = if (hud.isSprinting) VoidEmerald else SolarGold,
                            modifier = Modifier.size((20f * sprintScale).dp),
                        )
                    },
                    onPressChanged = { pressed ->
                        if (pressed) onCommand(GameCommand.SetSprint(!hud.isSprinting))
                    },
                )
            }

            // Bottom-Center: Status Bars + 9-Slot Hotbar (individually movable/scalable)
            val hotbarScale = touchSettings.effectiveScale(HudElementId.HOTBAR)
            val hotbarAlpha = touchSettings.effectiveOpacity(HudElementId.HOTBAR)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
                    .offset { hudOffset(HudElementId.HOTBAR) }
                    .alpha(hotbarAlpha),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val hasDebuffs = hud.burnSeconds > 0.05f || hud.poisonSeconds > 0.05f || hud.slowSeconds > 0.05f
                AnimatedVisibility(
                    visible = hasDebuffs,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (hud.burnSeconds > 0.05f) {
                            StatusEffectBadge(
                                icon = Icons.Rounded.LocalFireDepartment,
                                label = "BURN",
                                seconds = ceil(hud.burnSeconds).toInt().coerceAtLeast(1),
                                accent = StatusBurnOrange,
                                tag = "debuff_burn_badge",
                            )
                        }
                        if (hud.poisonSeconds > 0.05f) {
                            StatusEffectBadge(
                                icon = Icons.Rounded.Science,
                                label = "POISON",
                                seconds = ceil(hud.poisonSeconds).toInt().coerceAtLeast(1),
                                accent = StatusPoisonGreen,
                                tag = "debuff_poison_badge",
                            )
                        }
                        if (hud.slowSeconds > 0.05f) {
                            StatusEffectBadge(
                                icon = Icons.Rounded.AcUnit,
                                label = "SLOW",
                                seconds = ceil(hud.slowSeconds).toInt().coerceAtLeast(1),
                                accent = StatusSlowFrost,
                                tag = "debuff_slow_badge",
                            )
                        }
                    }
                }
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
                val slotPx = (48f * hotbarScale).coerceIn(48f, 62f).dp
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
                                .size(slotPx)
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
                                        .size((slotPx.value * 0.62f).dp)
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
                                if (slot.enchant != com.example.game.core.ToolEnchant.NONE) {
                                    Text(
                                        text = com.example.game.core.ToolEnchant.shortLabel(slot.enchant),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ArcaneAmethyst,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(start = 2.dp, top = 1.dp),
                                    )
                                }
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
                    Box(
                        modifier = Modifier
                            .size(slotPx)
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

            // Action Side Controls (individually offset/scaled/opacity-controlled)
            val jumpScale = touchSettings.effectiveScale(HudElementId.JUMP)
            val jumpAlpha = touchSettings.effectiveOpacity(HudElementId.JUMP)
            Box(
                modifier = Modifier
                    .align(actionAlign)
                    .padding(
                        bottom = 16.dp,
                        end = if (touchSettings.leftyMode) 0.dp else if (tapToInteract) 16.dp else 94.dp,
                        start = if (touchSettings.leftyMode) if (tapToInteract) 16.dp else 94.dp else 0.dp,
                    )
                    .offset { hudOffset(HudElementId.JUMP) }
                    .alpha(jumpAlpha),
            ) {
                HoldActionCircle(
                    label = if (hud.inWater) "SWIM" else "JUMP",
                    accent = ArcaneAmethyst,
                    sizeDp = (58f * jumpScale).coerceAtLeast(48f),
                    tag = "btn_jump",
                    icon = {
                        Icon(
                            Icons.Rounded.ArrowUpward,
                            contentDescription = "Jump",
                            tint = ArcaneAmethyst,
                            modifier = Modifier.size((24f * jumpScale).dp),
                        )
                    },
                    onPressChanged = { pressed ->
                        input.jumpHeld = pressed
                        if (pressed) input.jumpQueued = true
                    },
                )
            }

            // Dedicated Mine, Place, and Attack buttons (shown in Crosshair mode; Attack also shown during bosses)
            if (!tapToInteract) {
                val mineScale = touchSettings.effectiveScale(HudElementId.MINE)
                val mineAlpha = touchSettings.effectiveOpacity(HudElementId.MINE)
                Box(
                    modifier = Modifier
                        .align(actionAlign)
                        .padding(
                            bottom = 16.dp,
                            end = if (touchSettings.leftyMode) 0.dp else 10.dp,
                            start = if (touchSettings.leftyMode) 10.dp else 0.dp,
                        )
                        .offset { hudOffset(HudElementId.MINE) }
                        .alpha(mineAlpha),
                ) {
                    HoldActionCircle(
                        label = "MINE",
                        accent = VoidEmerald,
                        sizeDp = (74f * mineScale).coerceAtLeast(48f),
                        tag = "btn_mine",
                        icon = { Icon(Icons.Rounded.Construction, contentDescription = "Mine", tint = VoidEmerald, modifier = Modifier.size((28f * mineScale).dp)) },
                        onPressChanged = { pressed -> input.isMining = pressed },
                    )
                }

                val placeScale = touchSettings.effectiveScale(HudElementId.PLACE)
                val placeAlpha = touchSettings.effectiveOpacity(HudElementId.PLACE)
                Box(
                    modifier = Modifier
                        .align(actionAlign)
                        .padding(
                            bottom = 98.dp,
                            end = if (touchSettings.leftyMode) 0.dp else 16.dp,
                            start = if (touchSettings.leftyMode) 16.dp else 0.dp,
                        )
                        .offset { hudOffset(HudElementId.PLACE) }
                        .alpha(placeAlpha),
                ) {
                    HoldActionCircle(
                        label = "PLACE",
                        accent = SolarGold,
                        sizeDp = (56f * placeScale).coerceAtLeast(48f),
                        tag = "btn_place",
                        icon = { Icon(Icons.Rounded.AddBox, contentDescription = "Place or Use", tint = SolarGold, modifier = Modifier.size((24f * placeScale).dp)) },
                        onPressChanged = { pressed ->
                            input.isPlacing = pressed
                            if (pressed) input.placeQueued = true
                        },
                    )
                }
            }

            if (hud.activeBoss != null || hud.activeDragon != null || !tapToInteract) {
                val atkScale = touchSettings.effectiveScale(HudElementId.ATTACK)
                val atkAlpha = touchSettings.effectiveOpacity(HudElementId.ATTACK)
                Box(
                    modifier = Modifier
                        .align(actionAlign)
                        .padding(
                            bottom = if (tapToInteract) 84.dp else 98.dp,
                            end = if (touchSettings.leftyMode) 0.dp else if (tapToInteract) 18.dp else 82.dp,
                            start = if (touchSettings.leftyMode) if (tapToInteract) 18.dp else 82.dp else 0.dp,
                        )
                        .offset { hudOffset(HudElementId.ATTACK) }
                        .alpha(atkAlpha),
                ) {
                    HoldActionCircle(
                        label = "HIT",
                        accent = CrimsonHeart,
                        sizeDp = (56f * atkScale).coerceAtLeast(48f),
                        tag = "btn_attack",
                        icon = { Icon(Icons.Rounded.SportsMartialArts, contentDescription = "Attack", tint = CrimsonHeart, modifier = Modifier.size((24f * atkScale).dp)) },
                        onPressChanged = { pressed -> if (pressed) input.attackQueued = true },
                    )
                }
            }

            // Victory Summary Card after slaying the Ender Void Dragon
            if (hud.showVictoryBanner) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianSlateDeep.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 380.dp)
                            .background(ObsidianSlatePanel, RoundedCornerShape(12.dp))
                            .border(2.dp, SolarGold, RoundedCornerShape(12.dp))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = "Victory", tint = SolarGold, modifier = Modifier.size(44.dp))
                        Text("DRAGON SLAIN!", style = MaterialTheme.typography.headlineMedium, color = SolarGold)
                        Text(
                            text = "The Dragon Egg monument now rises above your island. Total victories: ${hud.dragonDefeatedCount}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispIvory,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCommand(GameCommand.DismissVictory) },
                                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_keep_building"),
                            ) { Text("KEEP BUILDING", style = MaterialTheme.typography.labelLarge) }
                            OutlinedButton(
                                onClick = {
                                    onCommand(GameCommand.DismissVictory)
                                    onCommand(GameCommand.EnterEndPortal)
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_fight_again"),
                            ) { Text("FIGHT AGAIN", style = MaterialTheme.typography.labelLarge, color = ArcaneAmethyst) }
                        }
                    }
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
    sizeDp: Float,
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

/**
 * 360-degree Analog Thumbstick supporting both Static (fixed anchor) and Floating
 * (re-anchors where thumb touches down) modes.
 */
@Composable
private fun AnalogJoystick(
    input: InputState,
    scale: Float,
    staticMode: Boolean,
) {
    var anchorX by remember { mutableStateOf(0f) }
    var anchorY by remember { mutableStateOf(0f) }
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    val sizeDp = (116f * scale).coerceAtLeast(88f)
    val maxRadius = 42f * scale

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(ObsidianSlatePanel.copy(alpha = 0.55f))
            .border(1.5.dp, SteelBorder, CircleShape)
            .testTag("virtual_joystick")
            .pointerInput(staticMode, scale) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pointerId = down.id
                    val fixedCenter = Offset(size.width / 2f, size.height / 2f)
                    val center = if (staticMode) fixedCenter else down.position
                    anchorX = center.x - fixedCenter.x
                    anchorY = center.y - fixedCenter.y

                    fun updateFrom(pos: Offset) {
                        var dx = pos.x - center.x
                        var dy = pos.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        val rPx = maxRadius * density
                        if (dist > rPx && dist > 0.01f) {
                            dx = dx / dist * rPx
                            dy = dy / dist * rPx
                        }
                        knobX = anchorX + dx
                        knobY = anchorY + dy
                        val nx = (dx / rPx).coerceIn(-1f, 1f)
                        val ny = (-dy / rPx).coerceIn(-1f, 1f)
                        input.moveX = if (abs(nx) < 0.12f) 0f else nx
                        input.moveY = if (abs(ny) < 0.12f) 0f else ny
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
                        anchorX = 0f; anchorY = 0f
                        knobX = 0f; knobY = 0f
                        input.moveX = 0f; input.moveY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(SteelHighlight.copy(alpha = 0.25f), radius = (16f * scale).dp.toPx(), center = Offset(c.x + anchorX, c.y + anchorY))
            drawCircle(
                color = VoidEmerald.copy(alpha = 0.85f),
                radius = (22f * scale).dp.toPx(),
                center = Offset(c.x + knobX, c.y + knobY),
            )
            drawCircle(
                color = CrispIvory.copy(alpha = 0.7f),
                radius = (22f * scale).dp.toPx(),
                center = Offset(c.x + knobX, c.y + knobY),
                style = Stroke(2.dp.toPx()),
            )
        }
    }
}

/**
 * Classic Bedrock 4-Way Directional Arrow Pad with diagonal sliding,
 * double-tap forward sprint, and integrated center Sneak/Crouch button.
 */
@Composable
private fun ClassicDPad(
    input: InputState,
    scale: Float,
    isSneaking: Boolean,
    toggleCrouch: Boolean,
    onCommand: (GameCommand) -> Unit,
) {
    val cell = (46f * scale).coerceAtLeast(48f).dp
    var activeDir by remember { mutableStateOf(0f to 0f) }
    var lastForwardTapMs by remember { mutableLongStateOf(0L) }

    Box(
        modifier = Modifier
            .size(cell * 3)
            .testTag("classic_dpad")
            .pointerInput(toggleCrouch) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pid = down.id
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val half = (size.width / 2f).coerceAtLeast(1f)
                    val centerRadius = size.width / 6.2f

                    val distFromCenter = (down.position - Offset(cx, cy)).getDistance()
                    if (distFromCenter < centerRadius) {
                        // Central Sneak/Crouch button
                        if (toggleCrouch) {
                            onCommand(GameCommand.ToggleSneak)
                            while (true) {
                                val ev = awaitPointerEvent()
                                if (ev.changes.none { it.id == pid && it.pressed }) break
                            }
                        } else {
                            onCommand(GameCommand.SetSneak(true))
                            try {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    if (ev.changes.none { it.id == pid && it.pressed }) break
                                }
                            } finally {
                                onCommand(GameCommand.SetSneak(false))
                            }
                        }
                        return@awaitEachGesture
                    }

                    fun applyDir(pos: Offset, isInitialTap: Boolean) {
                        val nx = ((pos.x - cx) / half).coerceIn(-1f, 1f)
                        val ny = (-(pos.y - cy) / half).coerceIn(-1f, 1f)
                        val dir = TouchInputMath.dpadDirectionForOffset(nx, ny, deadzone = 0.20f)
                        activeDir = dir
                        input.moveX = dir.first
                        input.moveY = dir.second
                        if (isInitialTap && dir.second > 0.7f && abs(dir.first) < 0.3f) {
                            val now = System.currentTimeMillis()
                            if (now - lastForwardTapMs < 320L) {
                                onCommand(GameCommand.SetSprint(true))
                            }
                            lastForwardTapMs = now
                        }
                    }

                    applyDir(down.position, isInitialTap = true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == pid } ?: break
                            if (!ch.pressed) break
                            ch.consume()
                            applyDir(ch.position, isInitialTap = false)
                        }
                    } finally {
                        activeDir = 0f to 0f
                        input.moveX = 0f
                        input.moveY = 0f
                    }
                }
            },
    ) {
        // Up
        DPadButton(Icons.Rounded.KeyboardArrowUp, activeDir.second > 0.3f, Modifier.size(cell).align(Alignment.TopCenter))
        // Down
        DPadButton(Icons.Rounded.KeyboardArrowDown, activeDir.second < -0.3f, Modifier.size(cell).align(Alignment.BottomCenter))
        // Left
        DPadButton(Icons.Rounded.KeyboardArrowLeft, activeDir.first < -0.3f, Modifier.size(cell).align(Alignment.CenterStart))
        // Right
        DPadButton(Icons.Rounded.KeyboardArrowRight, activeDir.first > 0.3f, Modifier.size(cell).align(Alignment.CenterEnd))
        // Center Sneak / Crouch
        Box(
            modifier = Modifier
                .size(cell)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isSneaking) VoidEmerald.copy(alpha = 0.38f) else ObsidianSlatePanel)
                .border(1.5.dp, if (isSneaking) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Sneak", tint = if (isSneaking) VoidEmerald else CrispIvory, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun DPadButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    active: Boolean,
    modifier: Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) VoidEmerald.copy(alpha = 0.42f) else ObsidianSlatePanel.copy(alpha = 0.85f))
            .border(1.5.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(8.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (active) VoidEmerald else CrispIvory, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun StatusEffectBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    seconds: Int,
    accent: Color,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .testTag(tag)
            .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = "$label $seconds seconds",
            tint = accent,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = "$label ${seconds}s",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
        )
    }
}
