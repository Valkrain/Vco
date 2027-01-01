package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddBox
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.core.CddaBallisticsAndThrowing
import com.example.game.core.ControlMode
import com.example.game.core.GameCommand
import com.example.game.core.HudElementId
import com.example.game.core.HudSnapshot
import com.example.game.core.InputState
import com.example.game.core.TouchInputMath
import com.example.game.core.TouchSettings
import com.example.game.core.TimeFreezeState
import com.example.game.core.WorldMode
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.VoidEmerald
import kotlin.math.abs
import kotlin.math.sqrt

@Composable
internal fun BoxScope.HudTouchControls(
    hud: HudSnapshot,
    input: InputState,
    touchSettings: TouchSettings,
    tapToInteract: Boolean,
    moveAlign: Alignment,
    actionAlign: Alignment,
    hudOffset: (HudElementId) -> IntOffset,
    onCommand: (GameCommand) -> Unit,
) {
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

    // Dedicated Sneak/Crouch button anchored in the upper-left safe zone (upper-right in Lefty Mode),
    // far above the movement joystick so players cannot accidentally toggle crouch near a void edge.
    val sneakAlign = if (touchSettings.leftyMode) Alignment.TopEnd else Alignment.TopStart
    val sneakScale = touchSettings.effectiveScale(HudElementId.SNEAK)
    val sneakAlpha = touchSettings.effectiveOpacity(HudElementId.SNEAK)
    Box(
        modifier = Modifier
            .align(sneakAlign)
            .padding(
                top = 94.dp,
                start = if (touchSettings.leftyMode) 0.dp else 14.dp,
                end = if (touchSettings.leftyMode) 14.dp else 0.dp,
            )
            .offset { hudOffset(HudElementId.SNEAK) }
            .alpha(sneakAlpha)
            .size(
                width = (88f * sneakScale).coerceAtLeast(48f).dp,
                height = (48f * sneakScale).coerceAtLeast(48f).dp,
            )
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
            text = stringResource(if (hud.isSneaking) R.string.hud_btn_sneak_on else R.string.hud_btn_sneak),
            style = MaterialTheme.typography.labelSmall,
            color = if (hud.isSneaking) VoidEmerald else CrispIvory,
        )
    }

    // Independent Run Toggle button (mutually exclusive with Sneak and Sprint; unaffected by joystick push)
    val runScale = touchSettings.effectiveScale(HudElementId.SPRINT)
    val runAlpha = touchSettings.effectiveOpacity(HudElementId.SPRINT)
    Box(
        modifier = Modifier
            .align(moveAlign)
            .padding(
                bottom = 144.dp,
                start = if (touchSettings.leftyMode) 0.dp else 136.dp,
                end = if (touchSettings.leftyMode) 136.dp else 0.dp,
            )
            .alpha(runAlpha),
    ) {
        HoldActionCircle(
            label = stringResource(R.string.hud_btn_run),
            accent = if (hud.isRunning) VoidEmerald else Color(0xFF38BDF8),
            sizeDp = (48f * runScale).coerceAtLeast(48f),
            tag = "btn_run",
            icon = {
                Icon(
                    Icons.AutoMirrored.Rounded.DirectionsRun,
                    contentDescription = stringResource(R.string.hud_cd_run),
                    tint = if (hud.isRunning) VoidEmerald else Color(0xFF38BDF8),
                    modifier = Modifier.size((20f * runScale).dp),
                )
            },
            onPressChanged = { pressed ->
                if (pressed) onCommand(GameCommand.ToggleRun)
            },
        )
    }

    // Independent Sprint Toggle button (mutually exclusive with Sneak and Run; unaffected by joystick push)
    val sprintScale = touchSettings.effectiveScale(HudElementId.SPRINT)
    val sprintAlpha = touchSettings.effectiveOpacity(HudElementId.SPRINT)
    Box(
        modifier = Modifier
            .align(moveAlign)
            .padding(
                bottom = 144.dp,
                start = if (touchSettings.leftyMode) 0.dp else 192.dp,
                end = if (touchSettings.leftyMode) 192.dp else 0.dp,
            )
            .offset { hudOffset(HudElementId.SPRINT) }
            .alpha(sprintAlpha),
    ) {
        HoldActionCircle(
            label = stringResource(R.string.hud_btn_sprint),
            accent = if (hud.isSprinting) VoidEmerald else SolarGold,
            sizeDp = (50f * sprintScale).coerceAtLeast(48f),
            tag = "btn_sprint",
            icon = {
                Icon(
                    Icons.Rounded.Bolt,
                    contentDescription = stringResource(R.string.hud_cd_sprint),
                    tint = if (hud.isSprinting) VoidEmerald else SolarGold,
                    modifier = Modifier.size((20f * sprintScale).dp),
                )
            },
            onPressChanged = { pressed ->
                if (pressed) onCommand(GameCommand.ToggleSprint)
            },
        )
    }

    if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG) {
        val waitActive = hud.timeFreezeState == TimeFreezeState.WAIT
        Box(
            modifier = Modifier
                .align(moveAlign)
                .padding(
                    bottom = 144.dp,
                    start = if (touchSettings.leftyMode) 0.dp else 250.dp,
                    end = if (touchSettings.leftyMode) 250.dp else 0.dp,
                ),
        ) {
            HoldActionCircle(
                label = stringResource(R.string.hud_btn_wait),
                accent = if (waitActive) SolarGold else Color(0xFF38BDF8),
                sizeDp = 52f,
                tag = "btn_wait",
                icon = {
                    Icon(
                        Icons.Rounded.HourglassTop,
                        contentDescription = stringResource(R.string.hud_cd_wait),
                        tint = if (waitActive) SolarGold else Color(0xFF38BDF8),
                        modifier = Modifier.size(20.dp),
                    )
                },
                onPressChanged = { pressed -> input.waitHeld = pressed },
            )
        }
    }

    // Action Side Controls (hidden when hands are occupied on a ladder in CDDA mode)
    val handsOccupied = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG && hud.isHandsOccupied
    val handsDimFactor = 1f
    val jumpScale = touchSettings.effectiveScale(HudElementId.JUMP)
    val jumpAlpha = touchSettings.effectiveOpacity(HudElementId.JUMP) * handsDimFactor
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
            label = stringResource(if (hud.inWater) R.string.hud_btn_swim else R.string.hud_btn_jump),
            accent = ArcaneAmethyst,
            sizeDp = (58f * jumpScale).coerceAtLeast(48f),
            tag = "btn_jump",
            icon = {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = stringResource(R.string.hud_cd_jump),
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

    // Context-dependent Dive / Surface button (shown only while in water)
    AnimatedVisibility(
        visible = hud.waterDiveHud.inWater,
        modifier = Modifier
            .align(actionAlign)
            .padding(
                bottom = 86.dp,
                end = if (touchSettings.leftyMode) 0.dp else if (tapToInteract) 16.dp else 94.dp,
                start = if (touchSettings.leftyMode) if (tapToInteract) 16.dp else 94.dp else 0.dp,
            ),
    ) {
        val diving = hud.waterDiveHud.isDiving
        val diveAccent = if (diving) SolarGold else Color(0xFF38BDF8)
        HoldActionCircle(
            label = stringResource(if (diving) R.string.hud_btn_surface else R.string.hud_btn_dive),
            accent = diveAccent,
            sizeDp = 52f,
            tag = "btn_toggle_dive",
            icon = {
                Icon(
                    Icons.Rounded.Waves,
                    contentDescription = stringResource(R.string.hud_cd_dive),
                    tint = diveAccent,
                    modifier = Modifier.size(22.dp),
                )
            },
            onPressChanged = { pressed ->
                if (pressed) onCommand(GameCommand.ToggleDive)
            },
        )
    }

    // Dedicated Mine, Place, and Attack buttons (shown in Crosshair mode when hands are free)
    if (!tapToInteract && !handsOccupied) {
        val mineScale = touchSettings.effectiveScale(HudElementId.MINE)
        val mineAlpha = touchSettings.effectiveOpacity(HudElementId.MINE) * handsDimFactor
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
                label = stringResource(R.string.hud_btn_mine),
                accent = VoidEmerald,
                sizeDp = (74f * mineScale).coerceAtLeast(48f),
                tag = "btn_mine",
                icon = {
                    Icon(
                        Icons.Rounded.Construction,
                        contentDescription = stringResource(R.string.hud_cd_mine),
                        tint = VoidEmerald,
                        modifier = Modifier.size((28f * mineScale).dp),
                    )
                },
                onPressChanged = { pressed -> input.isMining = pressed },
            )
        }

        val placeScale = touchSettings.effectiveScale(HudElementId.PLACE)
        val placeAlpha = touchSettings.effectiveOpacity(HudElementId.PLACE) * handsDimFactor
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
                label = stringResource(R.string.hud_btn_place),
                accent = SolarGold,
                sizeDp = (56f * placeScale).coerceAtLeast(48f),
                tag = "btn_place",
                icon = {
                    Icon(
                        Icons.Rounded.AddBox,
                        contentDescription = stringResource(R.string.hud_cd_place_or_use),
                        tint = SolarGold,
                        modifier = Modifier.size((24f * placeScale).dp),
                    )
                },
                onPressChanged = { pressed ->
                    input.isPlacing = pressed
                    if (pressed) input.placeQueued = true
                },
            )
        }
    }

    val hasTraditionalBoss = hud.worldMode != WorldMode.TIME_FREEZE_DEBUG &&
        (hud.activeBoss != null || hud.activeDragon != null)
    if (!handsOccupied && (hasTraditionalBoss || !tapToInteract)) {
        val atkScale = touchSettings.effectiveScale(HudElementId.ATTACK)
        val atkAlpha = touchSettings.effectiveOpacity(HudElementId.ATTACK) * handsDimFactor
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
                label = stringResource(R.string.hud_btn_hit),
                accent = CrimsonHeart,
                sizeDp = (56f * atkScale).coerceAtLeast(48f),
                tag = "btn_attack",
                icon = {
                    Icon(
                        Icons.Rounded.SportsMartialArts,
                        contentDescription = stringResource(R.string.hud_cd_attack),
                        tint = CrimsonHeart,
                        modifier = Modifier.size((24f * atkScale).dp),
                    )
                },
                onPressChanged = { pressed -> if (pressed) input.attackQueued = true },
            )
        }
    }

    // Hold-to-Steady Firearm AIM button (shown whenever holding a firearm in CDDA mode)
    if (!handsOccupied && hud.worldMode == WorldMode.TIME_FREEZE_DEBUG && hud.tacticalHud.aimSnapshot.holdingFirearm) {
        val aimSnap = hud.tacticalHud.aimSnapshot
        val aimAccent = if (aimSnap.isAiming || aimSnap.progress > 0.05f) {
            Color(aimSnap.tier.accentHex)
        } else {
            Color(0xFF38BDF8)
        }
        val aimLabel = if (aimSnap.isAiming || aimSnap.progress > 0.05f) {
            aimSnap.tier.label
        } else {
            stringResource(R.string.hud_btn_aim)
        }
        Box(
            modifier = Modifier
                .align(actionAlign)
                .padding(
                    bottom = if (tapToInteract) 84.dp else 98.dp,
                    end = if (touchSettings.leftyMode) 0.dp else if (tapToInteract) 84.dp else 148.dp,
                    start = if (touchSettings.leftyMode) if (tapToInteract) 84.dp else 148.dp else 0.dp,
                )
                .alpha(handsDimFactor),
        ) {
            HoldActionCircle(
                label = aimLabel,
                accent = aimAccent,
                sizeDp = 56f,
                tag = "hud_aim_button",
                icon = {
                    Icon(
                        Icons.Rounded.GpsFixed,
                        contentDescription = stringResource(R.string.hud_cd_aim),
                        tint = aimAccent,
                        modifier = Modifier.size(22.dp),
                    )
                },
                onPressChanged = { pressed ->
                    input.isAimingHeld = pressed
                    onCommand(GameCommand.SetAiming(pressed))
                },
            )
        }
    }

    // Hold-to-aim parabolic arc, release-to-throw button for throwable items in CDDA mode
    val heldItemForThrow = hud.slots.getOrNull(hud.selectedHotbarIndex)?.itemId ?: 0
    if (!handsOccupied &&
        hud.worldMode == WorldMode.TIME_FREEZE_DEBUG &&
        !hud.tacticalHud.aimSnapshot.holdingFirearm &&
        (CddaBallisticsAndThrowing.isThrowable(heldItemForThrow) || hud.isAimingThrow)
    ) {
        val throwAccent = if (hud.isAimingThrow) SolarGold else Color(0xFFFB923C)
        Box(
            modifier = Modifier
                .align(actionAlign)
                .padding(
                    bottom = if (tapToInteract) 84.dp else 98.dp,
                    end = if (touchSettings.leftyMode) 0.dp else if (tapToInteract) 84.dp else 148.dp,
                    start = if (touchSettings.leftyMode) if (tapToInteract) 84.dp else 148.dp else 0.dp,
                )
                .alpha(handsDimFactor),
        ) {
            HoldActionCircle(
                label = stringResource(if (hud.isAimingThrow) R.string.hud_btn_release else R.string.hud_btn_throw),
                accent = throwAccent,
                sizeDp = 56f,
                tag = "hud_throw_aim_button",
                icon = {
                    Icon(
                        Icons.Rounded.NearMe,
                        contentDescription = stringResource(R.string.hud_cd_throw_aim),
                        tint = throwAccent,
                        modifier = Modifier.size(22.dp),
                    )
                },
                onPressChanged = { pressed ->
                    if (pressed) {
                        onCommand(GameCommand.BeginThrowAim)
                    } else {
                        onCommand(GameCommand.ReleaseThrowAim)
                    }
                },
            )
        }
    }

    // Situational Cataclysm Ladder Controls: Grip/Release toggle + dedicated Climb Up / Descend hold buttons
    if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG && hud.ladderHud.nearLadder) {
        val gripping = hud.ladderHud.isGripping
        val gripAccent = if (gripping) SolarGold else Color(0xFF38BDF8)
        Column(
            modifier = Modifier
                .align(actionAlign)
                .padding(
                    bottom = 166.dp,
                    end = if (touchSettings.leftyMode) 0.dp else 14.dp,
                    start = if (touchSettings.leftyMode) 14.dp else 0.dp,
                )
                .testTag("hud_ladder_controls"),
            horizontalAlignment = if (touchSettings.leftyMode) Alignment.Start else Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (gripping) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    HoldActionCircle(
                        label = stringResource(R.string.hud_ladder_climb_up),
                        accent = VoidEmerald,
                        sizeDp = 54f,
                        tag = "btn_ladder_up",
                        icon = {
                            Icon(
                                Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.hud_cd_ladder_up),
                                tint = VoidEmerald,
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        onPressChanged = { pressed -> input.ladderClimbUpHeld = pressed },
                    )
                    HoldActionCircle(
                        label = stringResource(R.string.hud_ladder_descend),
                        accent = Color(0xFF38BDF8),
                        sizeDp = 54f,
                        tag = "btn_ladder_down",
                        icon = {
                            Icon(
                                Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.hud_cd_ladder_down),
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(24.dp),
                            )
                        },
                        onPressChanged = { pressed -> input.ladderClimbDownHeld = pressed },
                    )
                }
            }
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 112.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (gripping) SolarGold.copy(alpha = 0.24f) else ObsidianSlatePanel.copy(alpha = 0.94f))
                    .border(1.5.dp, gripAccent, RoundedCornerShape(10.dp))
                    .clickable { onCommand(GameCommand.ToggleLadderGrip) }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("btn_ladder_grip"),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (gripping) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.hud_cd_ladder_grip),
                        tint = gripAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = stringResource(if (gripping) R.string.hud_ladder_release else R.string.hud_ladder_grip),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (gripping) SolarGold else CrispIvory,
                    )
                }
            }
        }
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
 * Classic Bedrock 4-Way Directional Arrow Pad with diagonal sliding and
 * double-tap forward sprint. Center hub is intentionally neutral so accidental
 * presses never toggle crouch near a void edge.
 */
@Composable
private fun ClassicDPad(
    input: InputState,
    scale: Float,
    onCommand: (GameCommand) -> Unit,
) {
    val cell = (46f * scale).coerceAtLeast(48f).dp
    var activeDir by remember { mutableStateOf(0f to 0f) }
    var lastForwardTapMs by remember { mutableLongStateOf(0L) }

    Box(
        modifier = Modifier
            .size(cell * 3)
            .testTag("classic_dpad")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    val pid = down.id
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val half = (size.width / 2f).coerceAtLeast(1f)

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
        DPadButton(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, activeDir.first < -0.3f, Modifier.size(cell).align(Alignment.CenterStart))
        // Right
        DPadButton(Icons.AutoMirrored.Rounded.KeyboardArrowRight, activeDir.first > 0.3f, Modifier.size(cell).align(Alignment.CenterEnd))
        // Neutral center hub (prevents accidental crouch near edges)
        Box(
            modifier = Modifier
                .size(cell * 0.72f)
                .align(Alignment.Center)
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianSlatePanel.copy(alpha = 0.48f))
                .border(1.dp, SteelBorder.copy(alpha = 0.45f), RoundedCornerShape(8.dp)),
        )
    }
}

@Composable
private fun DPadButton(
    icon: ImageVector,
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
