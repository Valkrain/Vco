package com.example.game.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.HudDrawer
import com.example.game.core.GameCommand
import com.example.game.core.HudElementId
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.game.core.asString
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun GameHudOverlay(
    hud: HudSnapshot,
    input: InputState,
    touchSettings: TouchSettings,
    onCommand: (GameCommand) -> Unit,
    onToggleDrawer: (HudDrawer) -> Unit,
    onTogglePause: () -> Unit,
    onCreateNewCharacterInWorld: () -> Unit = {},
    onOpenWorldsAndCharacters: () -> Unit = {},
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

        // 2. Subtle cool time-freeze vignette, hit flash & Void rescue screen vignettes
        val targetFreezeTint = if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            (1f - hud.timeScale.coerceIn(0f, 1f))
        } else {
            0f
        }
        val freezeTintAlpha by animateFloatAsState(
            targetValue = targetFreezeTint,
            animationSpec = tween(durationMillis = 160),
            label = "freezeTintAlpha",
        )
        if (freezeTintAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hud_time_freeze_tint")
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF38BDF8).copy(alpha = 0.03f * freezeTintAlpha),
                                Color(0xFF0EA5E9).copy(alpha = 0.16f * freezeTintAlpha),
                            ),
                        ),
                    ),
            )
        }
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
        val isCddaHud = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
        val tacHud = hud.tacticalHud
        val smokeDens = if (isCddaHud) tacHud.smokeDensity else 0f
        if (smokeDens > 0.18f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hud_smoke_vignette")
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF1F2937).copy(alpha = (0.14f * smokeDens).coerceIn(0f, 0.28f)),
                                Color(0xFF0F172A).copy(alpha = (0.58f * smokeDens).coerceIn(0f, 0.65f)),
                            ),
                        ),
                    ),
            )
        }
        val miasmaDens = if (isCddaHud && !tacHud.miasmaProtected) tacHud.miasmaIntensity else 0f
        if (miasmaDens > 0.20f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hud_miasma_vignette")
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFF65A30D).copy(alpha = (0.30f * miasmaDens).coerceIn(0f, 0.34f)),
                            ),
                        ),
                    ),
            )
        }
        val blurAlpha = if (isCddaHud) hud.traitGearHud.visionBlurAlpha else 0f
        if (blurAlpha > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hud_nearsighted_blur")
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFCBD5E1).copy(alpha = (blurAlpha * 0.42f).coerceIn(0f, 0.34f)),
                                Color(0xFF0F172A).copy(alpha = (blurAlpha * 0.56f).coerceIn(0f, 0.46f)),
                            ),
                        ),
                    ),
            )
        }
        if (isCddaHud && hud.hallucinationAlpha > 0.05f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hud_hallucination_vignette")
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                ArcaneAmethyst.copy(alpha = (hud.hallucinationAlpha * 0.35f).coerceIn(0f, 0.25f)),
                            ),
                        ),
                    ),
            )
        }
        if (isCddaHud && hud.zonesHud.editMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 68.dp)
                    .background(ObsidianSlatePanel.copy(alpha = 0.88f), RoundedCornerShape(10.dp))
                    .border(1.5.dp, Color(hud.zonesHud.activePaintKind.accentHex), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("hud_zone_edit_banner"),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ZONE: ${hud.zonesHud.activePaintKind.shortLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(hud.zonesHud.activePaintKind.accentHex),
                    fontWeight = FontWeight.Bold,
                )
                Button(
                    onClick = { onCommand(GameCommand.PaintZoneCornerHere) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(hud.zonesHud.activePaintKind.accentHex),
                        contentColor = ObsidianSlateDeep,
                    ),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_hud_mark_zone_corner"),
                ) {
                    Text(
                        if (hud.zonesHud.pendingCornerX == null) "Corner 1" else "Finish",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ToggleZoneEditMode) },
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("btn_hud_done_zone_edit"),
                ) {
                    Text("Done", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                }
            }
        }
        if (isCddaHud && tacHud.bileBlindnessSec > 0f) {
            val bileStrength = (tacHud.bileBlindnessSec / 14f).coerceIn(0.35f, 1f)
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("hud_bile_vignette"),
            ) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF84CC16).copy(alpha = 0.28f * bileStrength),
                            Color(0xFF4D7C0F).copy(alpha = 0.68f * bileStrength),
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.maxDimension * 0.62f,
                    ),
                )
                val blotches = listOf(
                    Triple(0.22f, 0.26f, 0.14f),
                    Triple(0.78f, 0.30f, 0.16f),
                    Triple(0.34f, 0.68f, 0.15f),
                    Triple(0.68f, 0.72f, 0.13f),
                    Triple(0.50f, 0.48f, 0.11f),
                )
                for ((bx, by, br) in blotches) {
                    val center = Offset(size.width * bx, size.height * by)
                    val radius = size.minDimension * br
                    drawCircle(
                        color = Color(0xFFA3E635).copy(alpha = 0.36f * bileStrength),
                        radius = radius,
                        center = center,
                    )
                    drawCircle(
                        color = Color(0xFF365314).copy(alpha = 0.42f * bileStrength),
                        radius = radius,
                        center = center,
                        style = Stroke(width = 3.dp.toPx()),
                    )
                }
            }
        }
        if (isCddaHud && tacHud.soundArcs.isNotEmpty()) {
            DirectionalSoundArcsOverlay(arcs = tacHud.soundArcs)
        }

        // 3. Center Crosshair / Staged Firearm Aim Reticle & Break Arc
        Box(modifier = Modifier.align(Alignment.Center)) {
            val isCddaBreaking = isCddaHud && hud.breakingStatusText.isNotEmpty()
            val breakArcColor = if (isCddaBreaking) SolarGold else VoidEmerald
            val aimSnap = tacHud.aimSnapshot
            if (isCddaHud && aimSnap.holdingFirearm) {
                val tierColor = Color(aimSnap.tier.accentHex)
                val animatedSpread by animateFloatAsState(
                    targetValue = aimSnap.reticleSpreadNorm.coerceIn(0.08f, 1f),
                    animationSpec = tween(durationMillis = 70),
                    label = "aimReticleSpread",
                )
                Canvas(
                    modifier = Modifier
                        .size(96.dp)
                        .testTag("hud_aim_reticle"),
                ) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    val gap = (5.dp + 24.dp * animatedSpread).toPx()
                    val arm = (9.dp + 3.dp * (1f - animatedSpread)).toPx()
                    val corner = 4.dp.toPx()
                    val strokeW = 2.4.dp.toPx()
                    val shadowW = 4.2.dp.toPx()
                    val shadowCol = Color(0xFF0F172A).copy(alpha = 0.78f)

                    fun drawBracket(dx: Float, dy: Float) {
                        val px = c.x + dx * gap
                        val py = c.y + dy * gap
                        val p1 = Offset(px + dx * arm, py)
                        val p2 = Offset(px, py)
                        val p3 = Offset(px, py + dy * arm)
                        // Dark cel outline
                        drawLine(shadowCol, p1, p2, strokeWidth = shadowW, cap = StrokeCap.Round)
                        drawLine(shadowCol, p2, p3, strokeWidth = shadowW, cap = StrokeCap.Round)
                        // Bright tier accent bracket
                        drawLine(tierColor, p1, p2, strokeWidth = strokeW, cap = StrokeCap.Round)
                        drawLine(tierColor, p2, p3, strokeWidth = strokeW, cap = StrokeCap.Round)
                    }
                    drawBracket(-1f, -1f)
                    drawBracket(1f, -1f)
                    drawBracket(-1f, 1f)
                    drawBracket(1f, 1f)

                    // Center sighting dot
                    drawCircle(shadowCol, radius = corner * 0.75f, center = c)
                    drawCircle(tierColor, radius = corner * 0.48f, center = c)
                }
                if (aimSnap.isAiming || aimSnap.progress > 0.05f) {
                    Text(
                        text = stringResource(R.string.hud_aim_tier_readout, aimSnap.tier.label, aimSnap.dispersionDeg),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = tierColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(top = 74.dp)
                            .background(ObsidianSlatePanel.copy(alpha = 0.92f), RoundedCornerShape(5.dp))
                            .border(1.dp, tierColor.copy(alpha = 0.85f), RoundedCornerShape(5.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                            .testTag("hud_aim_tier_pill"),
                    )
                }
            } else if (showCrosshair) {
                Canvas(modifier = Modifier.size(44.dp)) {
                    val c = Offset(size.width / 2f, size.height / 2f)
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(c.x - 8.dp.toPx(), c.y), Offset(c.x + 8.dp.toPx(), c.y), strokeWidth = 2.dp.toPx())
                    drawLine(Color.White.copy(alpha = 0.85f), Offset(c.x, c.y - 8.dp.toPx()), Offset(c.x, c.y + 8.dp.toPx()), strokeWidth = 2.dp.toPx())
                    if (hud.breakProgress > 0.01f) {
                        drawArc(
                            color = breakArcColor,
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
                        color = breakArcColor,
                        startAngle = -90f,
                        sweepAngle = 360f * hud.breakProgress,
                        useCenter = false,
                        topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                        size = Size(size.width - 8.dp.toPx(), size.height - 8.dp.toPx()),
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
            }
            if (isCddaBreaking) {
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(top = 50.dp)
                        .background(ObsidianSlatePanel.copy(alpha = 0.94f), RoundedCornerShape(6.dp))
                        .border(1.dp, SolarGold.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("cdda_breaking_status_pill"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = hud.breakingStatusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                    )
                    if (hud.breakingHintText.isNotEmpty()) {
                        val isBlockedHint = hud.breakingStatusText.contains("Blocked") || hud.breakingStatusText.contains("Locked")
                        Text(
                            text = hud.breakingHintText,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (isBlockedHint) CrimsonHeart else VoidEmerald,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else if (hud.targetBlockName.isNotEmpty() && showCrosshair && !(isCddaHud && aimSnap.holdingFirearm && aimSnap.isAiming)) {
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

        // 4. Inset-Safe HUD Chrome, Hotbar, Touch Controls & Victory Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            HudTopChrome(
                hud = hud,
                onCommand = onCommand,
                onToggleDrawer = onToggleDrawer,
                onTogglePause = onTogglePause,
            )

            if (smokeDens > 0.22f) {
                val filtered = hud.tacticalHud.gasMaskEquipped
                val smokeAccent = if (filtered) VoidEmerald else CrimsonHeart
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 56.dp)
                        .background(ObsidianSlatePanel.copy(alpha = 0.94f), RoundedCornerShape(16.dp))
                        .border(1.5.dp, smokeAccent, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                        .testTag("hud_smoke_status_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (filtered) {
                            stringResource(R.string.hud_smoke_filtered)
                        } else {
                            stringResource(R.string.hud_smoke_choking)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = smokeAccent,
                    )
                }
            }

            HudTouchControls(
                hud = hud,
                input = input,
                touchSettings = touchSettings,
                tapToInteract = tapToInteract,
                moveAlign = moveAlign,
                actionAlign = actionAlign,
                hudOffset = ::hudOffset,
                onCommand = onCommand,
            )

            HudStatusAndHotbar(
                hud = hud,
                touchSettings = touchSettings,
                hudOffset = ::hudOffset,
                onCommand = onCommand,
                onToggleDrawer = onToggleDrawer,
            )

            if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                hud.mountedHorse?.let { mount ->
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp)
                            .background(ObsidianSlatePanel.copy(alpha = 0.94f), RoundedCornerShape(10.dp))
                            .border(1.5.dp, Color(0xFF22D3EE), RoundedCornerShape(10.dp))
                            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                            .testTag("mounted_horse_pill"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "${mount.label} · Stamina ${mount.staminaPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = CrispIvory,
                            fontWeight = FontWeight.Bold,
                        )
                        Button(
                            onClick = { onCommand(GameCommand.ToggleMountHorse(mount.id)) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolarGold,
                                contentColor = ObsidianSlateDeep,
                            ),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_horse_dismount_pill"),
                        ) {
                            Text("DISMOUNT", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                val inspector = hud.powerGridInspector
                val trap = hud.targetedTrap
                val preservation = hud.targetedPreservation
                val butchery = hud.targetedButchery
                val heatStation = hud.targetedHeatStation
                when {
                    inspector != null -> PowerGridInspectorBar(
                        inspector = inspector,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    trap != null -> TrapPromptCard(
                        trap = trap,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    preservation != null -> PreservationPromptCard(
                        prompt = preservation,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    butchery != null -> ButcheryPromptCard(
                        prompt = butchery,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 56.dp, start = 12.dp, end = 12.dp),
                    )
                    heatStation != null -> HeatBoilStationCard(
                        prompt = heatStation,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    hud.targetedTanning != null -> TanningPromptCard(
                        station = hud.targetedTanning,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    hud.targetedKiln != null -> PotteryKilnPromptCard(
                        kiln = hud.targetedKiln,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    hud.inspectedLivestock != null -> LivestockPromptCard(
                        animal = hud.inspectedLivestock,
                        selectedHotbarIndex = hud.selectedHotbarIndex,
                        onCommand = onCommand,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp),
                    )
                    hud.targetedCrop != null -> {
                        val crop = hud.targetedCrop
                        val cropAccent = Color(crop.seasonFit.accentHex)
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 108.dp)
                                .background(ObsidianSlatePanel.copy(alpha = 0.92f), RoundedCornerShape(8.dp))
                                .border(1.dp, cropAccent.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("targeted_crop_chip"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = crop.toPromptLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispIvory,
                                fontWeight = FontWeight.Bold,
                            )
                            if (crop.protectedFromFrost) {
                                Text(
                                    text = "SHELTERED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoidEmerald,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (crop.fertilityTier < com.example.game.core.CddaAgricultureManager.MAX_FERTILITY_TIER) {
                                androidx.compose.material3.TextButton(
                                    onClick = { onCommand(GameCommand.FertilizeCropPlot(crop.x, crop.y, crop.z)) },
                                    modifier = Modifier.testTag("btn_crop_fertilize"),
                                ) {
                                    Text(
                                        text = "Fertilize",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SolarGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
                val activeTerminal = hud.activeTerminal
                if (activeTerminal != null) {
                    TerminalConsoleDialog(
                        state = activeTerminal,
                        onAction = { action ->
                            onCommand(
                                GameCommand.ExecuteTerminalAction(
                                    activeTerminal.x,
                                    activeTerminal.y,
                                    activeTerminal.z,
                                    action,
                                ),
                            )
                        },
                        onDismiss = { onCommand(GameCommand.DismissTerminal) },
                    )
                }
                val activeMetalwork = hud.activeMetalwork
                if (activeMetalwork != null) {
                    MetalworkStationDialog(
                        state = activeMetalwork,
                        slots = hud.slots,
                        onCommand = onCommand,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                if (hud.isHandsOccupied) {
                    val occupiedText = hud.handsOccupiedLabel.ifBlank {
                        stringResource(R.string.hud_hands_occupied_ladder)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 104.dp)
                            .background(ObsidianSlatePanel.copy(alpha = 0.94f), RoundedCornerShape(14.dp))
                            .border(1.5.dp, SolarGold, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag("hud_hands_occupied_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = occupiedText,
                            style = MaterialTheme.typography.labelSmall,
                            color = SolarGold,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            hud.biomePreview?.let { preview ->
                val badgeColor = if (preview.isValid) VoidEmerald else CrimsonHeart
                val statusText = if (preview.isValid) {
                    stringResource(R.string.hud_biome_preview_ready)
                } else {
                    preview.blockReason?.asString() ?: stringResource(R.string.preview_blocked_terrain)
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = if (hud.contextPrompt != null) 148.dp else 98.dp)
                        .background(ObsidianSlatePanel.copy(alpha = 0.94f), RoundedCornerShape(8.dp))
                        .border(1.5.dp, badgeColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("biome_preview_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${preview.kind.displayName} (${preview.footprintWidth}×${preview.footprintDepth})",
                        style = MaterialTheme.typography.labelLarge,
                        color = CrispIvory,
                    )
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = badgeColor,
                    )
                }
            }

            // Victory Summary Card after slaying the Ender Void Dragon
            if (hud.showVictoryBanner && hud.worldMode != WorldMode.TIME_FREEZE_DEBUG) {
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
                        Icon(
                            Icons.Rounded.EmojiEvents,
                            contentDescription = stringResource(R.string.hud_cd_victory),
                            tint = SolarGold,
                            modifier = Modifier.size(44.dp),
                        )
                        Text(
                            stringResource(R.string.hud_victory_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = SolarGold,
                        )
                        Text(
                            text = stringResource(R.string.hud_victory_body_count, hud.dragonDefeatedCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispIvory,
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCommand(GameCommand.DismissVictory) },
                                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_keep_building"),
                            ) {
                                Text(stringResource(R.string.hud_victory_keep_building), style = MaterialTheme.typography.labelLarge)
                            }
                            OutlinedButton(
                                onClick = {
                                    onCommand(GameCommand.DismissVictory)
                                    onCommand(GameCommand.EnterEndPortal)
                                },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_fight_again"),
                            ) {
                                Text(
                                    stringResource(R.string.hud_victory_fight_again),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ArcaneAmethyst,
                                )
                            }
                        }
                    }
                }
            }
            // CDDA Survivor Fallen Overlay (multi-character persistent world remains intact!)
            if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG && hud.cddaCharacterDead) {
                val fallenName = hud.characterHud.characterName.ifBlank { "Survivor" }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianSlateDeep.copy(alpha = 0.78f))
                        .testTag("cdda_character_fallen_overlay"),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 400.dp)
                            .background(ObsidianSlatePanel, RoundedCornerShape(12.dp))
                            .border(2.dp, CrimsonHeart, RoundedCornerShape(12.dp))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_fallen_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrimsonHeart,
                        )
                        Text(
                            text = stringResource(R.string.cdda_fallen_body, fallenName, hud.worldName),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CrispIvory,
                        )
                        Button(
                            onClick = onCreateNewCharacterInWorld,
                            colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_fallen_new_character"),
                        ) {
                            Text(
                                text = stringResource(R.string.cdda_fallen_new_char),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenWorldsAndCharacters,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_fallen_worlds_roster"),
                        ) {
                            Text(
                                text = stringResource(R.string.cdda_fallen_roster),
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF38BDF8),
                            )
                        }
                    }
                }
            }
        }
    }
}
