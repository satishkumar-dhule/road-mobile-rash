package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashControlConfig
import com.satishkumardhule.apexrash.rash.RashControlPreset
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import kotlin.math.abs

private val CtrlAmber = Color(0xFFFF8F2B)
private val CtrlAmberBright = Color(0xFFFFCF6E)
private val CtrlCyan = Color(0xFF4BE3FF)

@Composable
fun RashControlsStudioModal(
    state: RashUiState,
    onClose: () -> Unit,
    onSelectSteerMode: (RashSteerMode) -> Unit,
    onSelectJoystickStyle: (RashJoystickStyle) -> Unit,
    onSelectHandedness: (RashHandedness) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onDeadzoneChange: (Float) -> Unit,
    onScaleChange: (Float) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onToggleRoadDrag: () -> Unit,
    onToggleJoystickBrakePull: () -> Unit,
    onToggleInvertTilt: () -> Unit,
    onCalibrateTiltZero: () -> Unit,
    onAdjustSteerY: (Float) -> Unit,
    onAdjustActionY: (Float) -> Unit,
    onApplyPreset: (RashControlPreset) -> Unit,
    onResetDefaults: () -> Unit
) {
    val cfg = state.controlConfig
    var previewJoyX by remember { mutableFloatStateOf(0f) }
    var previewJoyY by remember { mutableFloatStateOf(0f) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 590.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CONTROL STUDIO",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = DisplayFontFamily,
                        letterSpacing = 2.sp
                    ),
                    color = CtrlCyan
                )
                Text(
                    text = "${cfg.steerMode.label} • ${cfg.handedness.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            RashPillIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close",
                onClick = onClose,
                bgColor = Color(0xFF151C28),
                borderColor = Color(0x36FFFFFF),
                tag = "controls_close_button"
            )
        }

        HorizontalDivider(color = CtrlCyan.copy(alpha = 0.22f))

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Live Interactive Control Layout & Ergonomics Sandbox Preview
            ControlLayoutPreviewSandbox(
                cfg = cfg,
                liveTiltDeg = state.liveTiltDeg,
                previewJoyX = previewJoyX,
                previewJoyY = previewJoyY,
                onPreviewJoyMove = { nx, ny ->
                    previewJoyX = nx
                    previewJoyY = ny
                },
                onPreviewJoyRelease = {
                    previewJoyX = 0f
                    previewJoyY = 0f
                },
                onCalibrateTiltZero = onCalibrateTiltZero
            )

            // 2. Primary Steering Mode Selector (directly under preview for immediate visual feedback)
            Text(
                text = "STEERING INPUT",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    letterSpacing = 1.2.sp
                ),
                color = CtrlCyan
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RashSteerMode.entries.forEach { mode ->
                    val active = cfg.steerMode == mode
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = if (active) CtrlCyan.copy(alpha = 0.20f) else Color(0xFF0E141F),
                        border = BorderStroke(1.2.dp, if (active) CtrlCyan else Color(0x30FFFFFF)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .clickable { onSelectSteerMode(mode) }
                            .testTag("steer_mode_${mode.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                                color = if (active) Color.White else TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = mode.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                color = if (active) CtrlCyan else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // 3. One-Tap Mobile Ergonomic Presets
            Text(
                text = "QUICK PRESETS",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    letterSpacing = 1.2.sp
                ),
                color = CtrlAmberBright
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RashControlPreset.entries.forEach { preset ->
                    val selected = when (preset) {
                        RashControlPreset.PRO_STICK -> cfg.steerMode == RashSteerMode.JOYSTICK && cfg.handedness == RashHandedness.STANDARD && cfg.joystickStyle == RashJoystickStyle.FLOATING
                        RashControlPreset.ARCADE_PADS -> cfg.steerMode == RashSteerMode.BUTTONS && cfg.handedness == RashHandedness.STANDARD
                        RashControlPreset.GYRO_TILT -> cfg.steerMode == RashSteerMode.TILT
                        RashControlPreset.LEFTY_PRO -> cfg.steerMode == RashSteerMode.JOYSTICK && cfg.handedness == RashHandedness.LEFT_HANDED
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) CtrlAmber.copy(alpha = 0.22f) else Color(0xFF0E141F),
                        border = BorderStroke(1.1.dp, if (selected) CtrlAmberBright else Color(0x2EFFFFFF)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onApplyPreset(preset) }
                            .testTag("preset_${preset.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                color = if (selected) CtrlAmberBright else TextPrimary
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // 4. Mode-Specific Options (Joystick Style OR Tilt Calibration)
            if (cfg.steerMode == RashSteerMode.JOYSTICK) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RashJoystickStyle.entries.forEach { js ->
                        val active = cfg.joystickStyle == js
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) CtrlAmber.copy(alpha = 0.20f) else Color(0xFF0E141F),
                            border = BorderStroke(1.dp, if (active) CtrlAmberBright else Color(0x28FFFFFF)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelectJoystickStyle(js) }
                                .testTag("joy_style_${js.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = js.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                    color = if (active) CtrlAmberBright else TextPrimary
                                )
                                Text(
                                    text = js.subtitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                ControlToggleRow(
                    label = "Pull Thumbstick Down to Brake",
                    checked = cfg.joystickBrakePull,
                    onToggle = onToggleJoystickBrakePull,
                    tag = "ctrl_joy_brake_switch"
                )
            } else if (cfg.steerMode == RashSteerMode.TILT) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0D1724),
                        border = BorderStroke(1.dp, CtrlCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onCalibrateTiltZero)
                            .testTag("ctrl_calibrate_tilt_button")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = CtrlCyan, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "ZERO TILT (${String.format(java.util.Locale.US, "%.0f°", cfg.tiltZeroOffsetDeg)})",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (cfg.invertTilt) CtrlAmber.copy(alpha = 0.22f) else Color(0xFF0E141F),
                        border = BorderStroke(1.dp, if (cfg.invertTilt) CtrlAmberBright else Color(0x2EFFFFFF)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onToggleInvertTilt)
                            .testTag("ctrl_invert_tilt_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = if (cfg.invertTilt) CtrlAmberBright else TextSecondary, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (cfg.invertTilt) "INVERTED" else "NORMAL",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                color = if (cfg.invertTilt) CtrlAmberBright else TextPrimary
                            )
                        }
                    }
                }
            }

            // 5. Handedness & Upper-Screen Road Drag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RashHandedness.entries.forEach { hand ->
                    val active = cfg.handedness == hand
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) CtrlCyan.copy(alpha = 0.18f) else Color(0xFF0E141F),
                        border = BorderStroke(1.dp, if (active) CtrlCyan else Color(0x28FFFFFF)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectHandedness(hand) }
                            .testTag("hand_${hand.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = if (active) CtrlCyan else TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = hand.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                color = if (active) Color.White else TextPrimary
                            )
                        }
                    }
                }
            }

            ControlToggleRow(
                label = "Swipe Upper Road to Steer",
                checked = cfg.roadDragEnabled,
                onToggle = onToggleRoadDrag,
                tag = "ctrl_road_drag_switch"
            )

            // 6. Precision Sliders (Sensitivity, Deadzone, Scale, Opacity)
            ControlSliderRow(
                label = "Steering Sensitivity",
                valueText = "${(cfg.steerSensitivity * 100f).toInt()}%",
                value = ((cfg.steerSensitivity - 0.60f) / 1.05f).coerceIn(0f, 1f),
                accent = CtrlAmberBright,
                onFractionChange = { f -> onSensitivityChange(0.60f + f * 1.05f) },
                tag = "ctrl_sensitivity_slider"
            )
            ControlSliderRow(
                label = "Center Deadzone",
                valueText = "${(cfg.steerDeadzone * 100f).toInt()}%",
                value = (cfg.steerDeadzone / 0.22f).coerceIn(0f, 1f),
                accent = CtrlCyan,
                onFractionChange = { f -> onDeadzoneChange(f * 0.22f) },
                tag = "ctrl_deadzone_slider"
            )
            ControlSliderRow(
                label = "Control Size Scale",
                valueText = "${(cfg.controlScale * 100f).toInt()}%",
                value = ((cfg.controlScale - 0.80f) / 0.45f).coerceIn(0f, 1f),
                accent = CtrlAmber,
                onFractionChange = { f -> onScaleChange(0.80f + f * 0.45f) },
                tag = "ctrl_scale_slider"
            )
            ControlSliderRow(
                label = "HUD Control Opacity",
                valueText = "${(cfg.hudOpacity * 100f).toInt()}%",
                value = ((cfg.hudOpacity - 0.45f) / 0.55f).coerceIn(0f, 1f),
                accent = Color(0xFF62F5A8),
                onFractionChange = { f -> onOpacityChange(0.45f + f * 0.55f) },
                tag = "ctrl_opacity_slider"
            )

            // 7. Thumb Vertical Reach Offset Steppers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VerticalReachStepper(
                    label = "STEER Y",
                    offsetDp = cfg.steerYOffsetDp,
                    onDec = { onAdjustSteerY(4f) },
                    onInc = { onAdjustSteerY(-4f) },
                    modifier = Modifier.weight(1f)
                )
                VerticalReachStepper(
                    label = "COMBAT Y",
                    offsetDp = cfg.actionYOffsetDp,
                    onDec = { onAdjustActionY(4f) },
                    onInc = { onAdjustActionY(-4f) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Footer actions: Reset + Done
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onResetDefaults,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("ctrl_reset_button"),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color(0xFF151B26),
                    contentColor = TextSecondary
                ),
                border = BorderStroke(1.dp, Color(0x32FFFFFF))
            ) {
                Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(5.dp))
                Text("RESET", style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily))
            }
            RashPrimaryCta(
                text = "DONE",
                onClick = onClose,
                height = 48.dp,
                fontSizeSp = 13f,
                modifier = Modifier
                    .weight(1.3f)
                    .testTag("ctrl_done_button")
            )
        }
    }
}

@Composable
private fun ControlLayoutPreviewSandbox(
    cfg: RashControlConfig,
    liveTiltDeg: Float,
    previewJoyX: Float,
    previewJoyY: Float,
    onPreviewJoyMove: (Float, Float) -> Unit,
    onPreviewJoyRelease: () -> Unit,
    onCalibrateTiltZero: () -> Unit
) {
    val isLefty = cfg.handedness == RashHandedness.LEFT_HANDED
    val steerDotCount = abs(previewJoyX)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0A0F18),
        border = BorderStroke(1.1.dp, Color(0x36FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .height(114.dp)
            .testTag("controls_preview_sandbox")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Perspective highway horizon & lane stripes behind live controls preview
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.verticalGradient(listOf(Color(0xFF0D1420), Color(0xFF151B24), Color(0xFF0B0E14))),
                    Offset.Zero,
                    size
                )
                val steerShift = previewJoyX * 26f
                drawLine(Color(0x444BE3FF), Offset(w * 0.44f, 0f), Offset(w * 0.14f + steerShift, h), 1.5.dp.toPx())
                drawLine(Color(0x444BE3FF), Offset(w * 0.56f, 0f), Offset(w * 0.86f + steerShift, h), 1.5.dp.toPx())
                drawLine(Color(0x55FFCF6E), Offset(w * 0.50f, h * 0.10f), Offset(w * 0.50f + steerShift, h), 2.dp.toPx())
            }

            // Preview tag pill at top
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color(0xAA080C12),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
            ) {
                Text(
                    text = if (cfg.steerMode == RashSteerMode.JOYSTICK) {
                        if (steerDotCount > 0.05f) String.format(java.util.Locale.US, "LIVE TEST  •  STEER %+.0f%%", previewJoyX * 100f)
                        else "TEST JOYSTICK HERE  •  ${cfg.joystickStyle.label}"
                    } else {
                        "LAYOUT PREVIEW  •  ${cfg.handedness.label}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                    color = CtrlAmberBright,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }

            val steerSlot = @Composable {
                when (cfg.steerMode) {
                    RashSteerMode.JOYSTICK -> {
                        AnalogSteerJoystick(
                            style = cfg.joystickStyle,
                            deadzone = cfg.steerDeadzone,
                            brakePullEnabled = cfg.joystickBrakePull,
                            isBraking = cfg.joystickBrakePull && previewJoyY > 0.72f && abs(previewJoyX) < 0.58f,
                            isNitroActive = false,
                            hudOpacity = cfg.hudOpacity,
                            padSize = (82f * cfg.controlScale.coerceIn(0.82f, 1.15f)).dp,
                            onMove = onPreviewJoyMove,
                            onRelease = onPreviewJoyRelease
                        )
                    }
                    RashSteerMode.BUTTONS -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            repeat(2) { idx ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF0D131D).copy(alpha = cfg.hudOpacity),
                                    border = BorderStroke(1.dp, CtrlAmberBright.copy(alpha = 0.75f * cfg.hudOpacity)),
                                    modifier = Modifier.size((44f * cfg.controlScale).dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (idx == 0) "◀" else "▶",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                            color = CtrlAmberBright
                                        )
                                    }
                                }
                            }
                        }
                    }
                    RashSteerMode.TILT -> {
                        TiltSteerHudWidget(
                            liveTiltDeg = liveTiltDeg,
                            zeroOffsetDeg = cfg.tiltZeroOffsetDeg,
                            invertTilt = cfg.invertTilt,
                            hudOpacity = cfg.hudOpacity,
                            onCalibrate = onCalibrateTiltZero
                        )
                    }
                }
            }

            val actionSlot = @Composable {
                Column(
                    horizontalAlignment = if (isLefty) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf("KICK" to CtrlAmber, "STRIKE" to CtrlCyan).forEach { (lbl, col) ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF0D131D).copy(alpha = cfg.hudOpacity),
                                border = BorderStroke(1.dp, col.copy(alpha = 0.72f * cfg.hudOpacity)),
                                modifier = Modifier
                                    .width((54f * cfg.controlScale).dp)
                                    .height((34f * cfg.controlScale).dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp), color = col)
                                }
                            }
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF081A26).copy(alpha = cfg.hudOpacity),
                        border = BorderStroke(1.dp, CtrlCyan.copy(alpha = 0.85f * cfg.hudOpacity)),
                        modifier = Modifier
                            .width((113f * cfg.controlScale).dp)
                            .height((28f * cfg.controlScale).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("NITRO", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp), color = CtrlCyan)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (isLefty) {
                    actionSlot()
                    steerSlot()
                } else {
                    steerSlot()
                    actionSlot()
                }
            }
        }
    }
}

@Composable
private fun ControlToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = CtrlCyan, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = BodyFontFamily), color = TextPrimary)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF14110E), checkedTrackColor = CtrlAmber)
        )
    }
}

@Composable
private fun ControlSliderRow(
    label: String,
    valueText: String,
    value: Float,
    accent: Color,
    onFractionChange: (Float) -> Unit,
    tag: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = BodyFontFamily), color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily), color = accent)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onFractionChange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF283140)
            ),
            modifier = Modifier.fillMaxWidth().testTag(tag)
        )
    }
}

@Composable
private fun VerticalReachStepper(
    label: String,
    offsetDp: Float,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF0E141F),
        border = BorderStroke(1.dp, Color(0x28FFFFFF)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Lower $label", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.8.sp), color = TextSecondary)
                Text(
                    text = String.format(java.util.Locale.US, "%+.0fdp", -offsetDp),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                    color = CtrlAmberBright
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Raise $label", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
