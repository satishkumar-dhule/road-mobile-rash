package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashControlConfig
import com.satishkumardhule.apexrash.rash.RashControlPreset
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashEmberSoft
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs

private val PreviewBgBrush = Brush.verticalGradient(
    listOf(RashSurfaceElevated, RashSurface, RashVoid)
)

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
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = SETUP, 1 = TUNING

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val isWide = maxWidth >= 560.dp
        val isShort = maxHeight < 520.dp
        val isNarrow = maxWidth < 340.dp

        val headerRow = @Composable {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = RashCyanSurface,
                        border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = RashCyan,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "CONTROL STUDIO",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 15.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = RashCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${cfg.steerMode.label} • ${cfg.handedness.label}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                RashPillIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onClose,
                    bgColor = RashSurfaceElevated,
                    borderColor = RashBorder,
                    iconSize = 19.dp,
                    tag = "controls_close_button"
                )
            }
        }

        val steerModeSelector = @Composable {
            Surface(
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                color = RashVoid,
                border = BorderStroke(1.dp, RashBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RashSteerMode.entries.forEach { mode ->
                        val active = cfg.steerMode == mode
                        val modeIcon = when (mode) {
                            RashSteerMode.JOYSTICK -> Icons.Rounded.SportsEsports
                            RashSteerMode.BUTTONS -> Icons.Rounded.TouchApp
                            RashSteerMode.TILT -> Icons.Rounded.ScreenRotation
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp))
                                .background(if (active) RashCyan else Color.Transparent)
                                .clickable { onSelectSteerMode(mode) }
                                .testTag("steer_mode_${mode.name.lowercase()}")
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                tint = if (active) RashNitroInk else TextSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.4.sp
                                ),
                                color = if (active) RashNitroInk else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        val tabsBar = @Composable {
            CompactSegmentedTabs(
                tabs = listOf("SETUP", "TUNING"),
                selectedIndex = selectedTab,
                onSelect = { selectedTab = it },
                accentColor = RashGold,
                selectedContentColor = RashInk,
                icons = listOf(Icons.Rounded.SportsEsports, Icons.Rounded.Tune),
                tagPrefix = "ctrl_tab"
            )
        }

        val footerActions = @Composable {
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
                    shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = RashSurfaceElevated,
                        contentColor = TextSecondary
                    ),
                    border = BorderStroke(1.dp, RashBorder)
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("RESET", style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontSize = 12.sp))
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

        val tabBodyContent: @Composable () -> Unit = {
            if (selectedTab == 0) {
                // 2x2 Quick Presets (no horizontal scrolling hidden off-edge!)
                val presets = RashControlPreset.entries
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (row in 0..1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0..1) {
                                val preset = presets[row * 2 + col]
                                val selected = when (preset) {
                                    RashControlPreset.PRO_STICK -> cfg.steerMode == RashSteerMode.JOYSTICK && cfg.handedness == RashHandedness.STANDARD && cfg.joystickStyle == RashJoystickStyle.FLOATING
                                    RashControlPreset.ARCADE_PADS -> cfg.steerMode == RashSteerMode.BUTTONS && cfg.handedness == RashHandedness.STANDARD
                                    RashControlPreset.GYRO_TILT -> cfg.steerMode == RashSteerMode.TILT
                                    RashControlPreset.LEFTY_PRO -> cfg.steerMode == RashSteerMode.JOYSTICK && cfg.handedness == RashHandedness.LEFT_HANDED
                                }
                                val pIcon = when (preset) {
                                    RashControlPreset.PRO_STICK -> Icons.Rounded.SportsEsports
                                    RashControlPreset.ARCADE_PADS -> Icons.Rounded.TouchApp
                                    RashControlPreset.GYRO_TILT -> Icons.Rounded.ScreenRotation
                                    RashControlPreset.LEFTY_PRO -> Icons.Rounded.SwapHoriz
                                }
                                Surface(
                                    shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                                    color = if (selected) RashAmber.copy(alpha = 0.22f) else RashSurfaceElevated,
                                    border = BorderStroke(1.dp, if (selected) RashGold else RashBorder),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
                                        .clickable { onApplyPreset(preset) }
                                        .testTag("preset_${preset.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = pIcon,
                                            contentDescription = null,
                                            tint = if (selected) RashGold else TextMuted,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 9.5.sp
                                            ),
                                            color = if (selected) RashGold else TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Mode-Specific Options
                if (cfg.steerMode == RashSteerMode.JOYSTICK) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RashJoystickStyle.entries.forEach { js ->
                            val active = cfg.joystickStyle == js
                            Surface(
                                shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                                color = if (active) RashCyanSurface else RashSurfaceElevated,
                                border = BorderStroke(1.dp, if (active) RashCyan else RashBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
                                    .clickable { onSelectJoystickStyle(js) }
                                    .testTag("joy_style_${js.name.lowercase()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = js.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 9.5.sp
                                        ),
                                        color = if (active) RashCyan else TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                } else if (cfg.steerMode == RashSteerMode.TILT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                            color = RashCyanSurface,
                            border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
                                .clickable(onClick = onCalibrateTiltZero)
                                .testTag("ctrl_calibrate_tilt_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = null, tint = RashCyan, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "ZERO ${String.format(Locale.US, "%.0f°", cfg.tiltZeroOffsetDeg)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                        Surface(
                            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                            color = if (cfg.invertTilt) RashAmber.copy(alpha = 0.22f) else RashSurfaceElevated,
                            border = BorderStroke(1.dp, if (cfg.invertTilt) RashGold else RashBorder),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
                                .clickable(onClick = onToggleInvertTilt)
                                .testTag("ctrl_invert_tilt_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.ScreenRotation,
                                    contentDescription = null,
                                    tint = if (cfg.invertTilt) RashGold else TextSecondary,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (cfg.invertTilt) "INVERTED" else "NORMAL",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                    color = if (cfg.invertTilt) RashGold else TextPrimary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Handedness Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RashHandedness.entries.forEach { hand ->
                        val active = cfg.handedness == hand
                        Surface(
                            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                            color = if (active) RashCyanSurface else RashSurfaceElevated,
                            border = BorderStroke(1.dp, if (active) RashCyan else RashBorder),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
                                .clickable { onSelectHandedness(hand) }
                                .testTag("hand_${hand.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    Icons.Rounded.SwapHoriz,
                                    contentDescription = null,
                                    tint = if (active) RashCyan else TextMuted,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = hand.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                    color = if (active) TextPrimary else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                // Compact side-by-side switch pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (cfg.steerMode == RashSteerMode.JOYSTICK) {
                        CompactTogglePill(
                            label = "↓ BRAKE",
                            checked = cfg.joystickBrakePull,
                            onToggle = onToggleJoystickBrakePull,
                            tag = "ctrl_joy_brake_switch",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    CompactTogglePill(
                        label = "ROAD DRAG",
                        checked = cfg.roadDragEnabled,
                        onToggle = onToggleRoadDrag,
                        tag = "ctrl_road_drag_switch",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                // TUNING TAB: compact 2x2 slider grid + Y offset steppers (zero-scroll on 320dp landscape!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactGridSliderTile(
                        label = "SENS",
                        valueText = "${(cfg.steerSensitivity * 100f).toInt()}%",
                        value = ((cfg.steerSensitivity - 0.60f) / 1.05f).coerceIn(0f, 1f),
                        accent = RashGold,
                        onFractionChange = { f -> onSensitivityChange(0.60f + f * 1.05f) },
                        tag = "ctrl_sensitivity_slider",
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridSliderTile(
                        label = "DEAD",
                        valueText = "${(cfg.steerDeadzone * 100f).toInt()}%",
                        value = (cfg.steerDeadzone / 0.22f).coerceIn(0f, 1f),
                        accent = RashCyan,
                        onFractionChange = { f -> onDeadzoneChange(f * 0.22f) },
                        tag = "ctrl_deadzone_slider",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactGridSliderTile(
                        label = "SIZE",
                        valueText = "${(cfg.controlScale * 100f).toInt()}%",
                        value = ((cfg.controlScale - 0.80f) / 0.45f).coerceIn(0f, 1f),
                        accent = RashEmberSoft,
                        onFractionChange = { f -> onScaleChange(0.80f + f * 0.45f) },
                        tag = "ctrl_scale_slider",
                        modifier = Modifier.weight(1f)
                    )
                    CompactGridSliderTile(
                        label = "ALPHA",
                        valueText = "${(cfg.hudOpacity * 100f).toInt()}%",
                        value = ((cfg.hudOpacity - 0.45f) / 0.55f).coerceIn(0f, 1f),
                        accent = RashGreen,
                        onFractionChange = { f -> onOpacityChange(0.45f + f * 0.55f) },
                        tag = "ctrl_opacity_slider",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
        }

        if (isWide) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                headerRow()
                HorizontalDivider(color = RashCyan.copy(alpha = 0.22f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left Pane: Interactive Sandbox + Steer Mode + Actions
                    Column(
                        modifier = Modifier.weight(0.88f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        ControlLayoutPreviewSandbox(
                            cfg = cfg,
                            liveTiltDeg = state.liveTiltDeg,
                            previewJoyX = previewJoyX,
                            previewJoyY = previewJoyY,
                            previewHeight = if (isShort) 114.dp else 136.dp,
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
                        steerModeSelector()
                        footerActions()
                    }
                    // Right Pane: SETUP | TUNING tabs + scrollable options
                    Column(
                        modifier = Modifier.weight(1.12f),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        tabsBar()
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            tabBodyContent()
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = if (isShort) 490.dp else 576.dp)
                    .padding(horizontal = if (isNarrow) 10.dp else 14.dp, vertical = if (isShort) 8.dp else 11.dp),
                verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 7.dp)
            ) {
                headerRow()
                HorizontalDivider(color = RashCyan.copy(alpha = 0.22f))
                ControlLayoutPreviewSandbox(
                    cfg = cfg,
                    liveTiltDeg = state.liveTiltDeg,
                    previewJoyX = previewJoyX,
                    previewJoyY = previewJoyY,
                    previewHeight = if (isShort) 74.dp else 94.dp,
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
                steerModeSelector()
                tabsBar()
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    tabBodyContent()
                }
                footerActions()
            }
        }
    }
}

@Composable
private fun ControlLayoutPreviewSandbox(
    cfg: RashControlConfig,
    liveTiltDeg: Float,
    previewJoyX: Float,
    previewJoyY: Float,
    previewHeight: Dp = 94.dp,
    onPreviewJoyMove: (Float, Float) -> Unit,
    onPreviewJoyRelease: () -> Unit,
    onCalibrateTiltZero: () -> Unit
) {
    val isLefty = cfg.handedness == RashHandedness.LEFT_HANDED
    val steerMag = abs(previewJoyX)
    Surface(
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
        color = RashVoid,
        border = BorderStroke(1.1.dp, RashBorder),
        modifier = Modifier
            .fillMaxWidth()
            .height(previewHeight)
            .testTag("controls_preview_sandbox")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(PreviewBgBrush, Offset.Zero, size)
                val steerShift = previewJoyX * 24f
                drawLine(RashCyan.copy(alpha = 0.28f), Offset(w * 0.44f, 0f), Offset(w * 0.14f + steerShift, h), 1.4.dp.toPx())
                drawLine(RashCyan.copy(alpha = 0.28f), Offset(w * 0.56f, 0f), Offset(w * 0.86f + steerShift, h), 1.4.dp.toPx())
                drawLine(RashGold.copy(alpha = 0.36f), Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f + steerShift, h), 1.8.dp.toPx())
            }

            Surface(
                shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                color = RashVoid.copy(alpha = 0.85f),
                border = BorderStroke(0.8.dp, RashBorder),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 5.dp)
            ) {
                Text(
                    text = if (cfg.steerMode == RashSteerMode.JOYSTICK) {
                        if (steerMag > 0.05f) String.format(Locale.US, "LIVE %+.0f%%", previewJoyX * 100f)
                        else "DRAG TEST • ${cfg.joystickStyle.label}"
                    } else {
                        "PREVIEW • ${cfg.handedness.label}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                    color = RashGold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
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
                            padSize = (68f * cfg.controlScale.coerceIn(0.84f, 1.12f)).dp,
                            onMove = onPreviewJoyMove,
                            onRelease = onPreviewJoyRelease
                        )
                    }
                    RashSteerMode.BUTTONS -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            repeat(2) { idx ->
                                Surface(
                                    shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
                                    color = RashSurface.copy(alpha = cfg.hudOpacity),
                                    border = BorderStroke(1.dp, RashGold.copy(alpha = 0.78f * cfg.hudOpacity)),
                                    modifier = Modifier.size((38f * cfg.controlScale.coerceIn(0.85f, 1.12f)).dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (idx == 0) "◀" else "▶",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                            color = RashGold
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
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("SIG L" to RashGold, "SIG R" to RashCyan).forEach { (lbl, col) ->
                            Surface(
                                shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                                color = RashSurface.copy(alpha = cfg.hudOpacity),
                                border = BorderStroke(1.dp, col.copy(alpha = 0.76f * cfg.hudOpacity)),
                                modifier = Modifier
                                    .width((46f * cfg.controlScale.coerceIn(0.85f, 1.12f)).dp)
                                    .height((26f * cfg.controlScale.coerceIn(0.85f, 1.12f)).dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(lbl, style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp), color = col)
                                }
                            }
                        }
                    }
                    Surface(
                        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                        color = RashCyan.copy(alpha = 0.90f * cfg.hudOpacity),
                        modifier = Modifier
                            .width((96f * cfg.controlScale.coerceIn(0.85f, 1.12f)).dp)
                            .height((22f * cfg.controlScale.coerceIn(0.85f, 1.12f)).dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("NITRO", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp), color = RashNitroInk)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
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
private fun CompactTogglePill(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        color = if (checked) RashSurfaceElevated else RashSurface,
        border = BorderStroke(1.dp, if (checked) RashCyan.copy(alpha = 0.55f) else RashBorder),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp))
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                color = if (checked) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 4.dp)
            )
            Switch(
                checked = checked,
                onCheckedChange = { onToggle() },
                modifier = Modifier.testTag(tag),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = RashNitroInk,
                    checkedTrackColor = RashCyan,
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = RashVoid
                )
            )
        }
    }
}

@Composable
private fun CompactSliderRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    value: Float,
    accent: Color,
    onFractionChange: (Float) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
            color = TextSecondary,
            maxLines = 1,
            modifier = Modifier.width(38.dp)
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onFractionChange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF2B3444)
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(tag)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
            color = accent,
            maxLines = 1,
            modifier = Modifier.width(34.dp)
        )
    }
}

@Composable
private fun CompactGridSliderTile(
    label: String,
    valueText: String,
    value: Float,
    accent: Color,
    onFractionChange: (Float) -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        color = RashSurfaceElevated,
        border = BorderStroke(1.dp, RashBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp,
                    letterSpacing = 0.5.sp
                ),
                color = TextSecondary,
                maxLines = 1
            )
            Slider(
                value = value.coerceIn(0f, 1f),
                onValueChange = onFractionChange,
                colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = Color(0xFF2B3444)
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag(tag)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp
                ),
                color = accent,
                maxLines = 1
            )
        }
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
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        color = RashSurfaceElevated,
        border = BorderStroke(1.dp, RashBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp))
                    .clickable(onClick = onDec),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "Lower $label", tint = TextPrimary, modifier = Modifier.size(17.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp, letterSpacing = 0.4.sp), color = TextSecondary, maxLines = 1)
                Text(
                    text = String.format(Locale.US, "%+.0fdp", -offsetDp),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                    color = RashGold,
                    maxLines = 1
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp))
                    .clickable(onClick = onInc),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Raise $label", tint = TextPrimary, modifier = Modifier.size(17.dp))
            }
        }
    }
}
