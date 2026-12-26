package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.satishkumardhule.apexrash.BuildConfig
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashControlPreset
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashScreen
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashFrostShaders.backdropFrostedBlur
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private val Amber = Color(0xFFFF8F2B)
private val AmberBright = Color(0xFFFFCF6E)
private val NitroCyan = Color(0xFF4BE3FF)

@Composable
fun RashRaceScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onSteerDrag: (Float) -> Unit,
    onSteerButton: (Float) -> Unit,
    onSteerRelease: () -> Unit,
    onKick: () -> Unit,
    onStrike: () -> Unit,
    onSetNitro: (Boolean) -> Unit,
    onSetBrake: (Boolean) -> Unit,
    onTogglePause: () -> Unit,
    onCycleCamera: () -> Unit = {},
    onToggleMap: () -> Unit = {},
    onJoystickMove: (Float, Float) -> Unit = { _, _ -> },
    onJoystickRelease: () -> Unit = {},
    onTiltSample: (Float) -> Unit = {},
    onCalibrateTiltZero: () -> Unit = {}
) {
    BackHandler(onBack = onTogglePause)
    val rivalInRange = state.canStrikeLeft || state.canStrikeRight
    val curTrack = RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    val ctrl = state.controlConfig

    // Real DisplayManager-calibrated gravity/accelerometer steering when TILT mode is active
    RashTiltSensorEffect(
        enabled = state.screen == RashScreen.RACE && state.overlay is RashOverlay.None && ctrl.steerMode == RashSteerMode.TILT,
        onTiltDeg = onTiltSample
    )

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0C10))) {
        val overlayActive = state.overlay !is RashOverlay.None
        // 1. Lightweight Hardware-Accelerated 2.5D Canvas Engine (reflections, skid trails, skyscrapers, frost & AGSL shaders)
        ApexRashCanvas(
            state = state,
            onSteerDirect = onSteerDrag,
            onSteerRelease = onSteerRelease,
            modifier = Modifier
                .fillMaxSize()
                .backdropFrostedBlur(enabled = overlayActive, radiusPx = 24f)
        )

        // Subtle top-edge cinema scrim keeps telemetry sharp against bright HDR sky flares
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(126.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x9904060A),
                        0.65f to Color(0x4404060A),
                        1.0f to Color.Transparent
                    )
                )
        )

        // 2. Crisp Top Motorsport Telemetry HUD
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                RashPillIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(id = R.string.cd_back),
                    onClick = onBack,
                    bgColor = Color(0x9E0A0F18),
                    borderColor = Color(0x48FFFFFF),
                    tag = "rash_race_back"
                )

                // Position Medal & Compact Rear-View Radar & Cash Cluster
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    var posPop by remember { mutableFloatStateOf(1f) }
                    LaunchedEffect(state.position) {
                        posPop = 1.24f
                        kotlinx.coroutines.delay(90L)
                        posPop = 1f
                    }
                    val posScale by animateFloatAsState(
                        targetValue = posPop,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "posScale"
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xAA0A0F18),
                        border = BorderStroke(1.2.dp, Amber.copy(alpha = 0.72f)),
                        modifier = Modifier.scale(posScale)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                "${state.position}",
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = DisplayFontFamily, fontSize = 21.sp),
                                color = if (state.position <= 3) AmberBright else TextPrimary
                            )
                            Text(
                                "/${state.totalRacers}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                        }
                    }

                    if (state.pbDeltaSec != null) {
                        val ahead = state.pbDeltaSec <= 0f
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ahead) Color(0xCC0A261B) else Color(0xCC2C1116),
                            border = BorderStroke(1.dp, if (ahead) Color(0xFF62F5A8) else Color(0xFFFF6B7F)),
                            modifier = Modifier.testTag("pb_delta_badge")
                        ) {
                            Text(
                                text = String.format(Locale.US, "PB %+.1fs", state.pbDeltaSec),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                color = if (ahead) Color(0xFF62F5A8) else Color(0xFFFF6B7F),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                        }
                    } else if (state.gapToNextM > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xAA09141F),
                            border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.55f)),
                            modifier = Modifier.testTag("gap_distance_badge")
                        ) {
                            Text(
                                text = "-${state.gapToNextM}M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 10.sp
                                ),
                                color = if (state.gapToNextM < 30) AmberBright else NitroCyan,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                        }
                    }

                    // Live Curved RPM Tachometer + G1-G6 Gear + Speedometer!
                    val redline = state.rpm > 0.90f
                    val rpmStroke = remember {
                        androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 5.5f,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xAA0A0F18),
                        border = BorderStroke(
                            if (redline) 1.4.dp else 1.dp,
                            when {
                                state.isNitroActive -> NitroCyan
                                redline -> Color(0xFFFF3852)
                                else -> Color(0x40FFFFFF)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val rpmFrac = state.rpm.coerceIn(0f, 1f)
                            Box(contentAlignment = Alignment.Center) {
                                androidx.compose.foundation.Canvas(modifier = Modifier.size(36.dp)) {
                                    drawArc(
                                        color = Color(0xFF202836),
                                        startAngle = 135f,
                                        sweepAngle = 270f,
                                        useCenter = false,
                                        style = rpmStroke
                                    )
                                    drawArc(
                                        color = when {
                                            state.isNitroActive -> NitroCyan
                                            redline -> Color(0xFFFF3852)
                                            rpmFrac > 0.65f -> Amber
                                            else -> Color(0xFF62F5A8)
                                        },
                                        startAngle = 135f,
                                        sweepAngle = 270f * rpmFrac,
                                        useCenter = false,
                                        style = rpmStroke
                                    )
                                }
                                Text(
                                    "G${state.gear}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 10.sp
                                    ),
                                    color = if (redline) Color(0xFFFF6B7F) else AmberBright
                                )
                            }
                            Column {
                                Text(
                                    "${curTrack.displaySpeed(state.playerSpeed)}",
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily, fontSize = 19.sp),
                                    color = if (state.isNitroActive) NitroCyan else TextPrimary
                                )
                                Text(
                                    "${curTrack.speedUnitLabel} • ${curTrack.drivingSideLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 0.7.sp),
                                    color = if (state.isNitroActive) NitroCyan else if (curTrack.isLeftHandTraffic) Color(0xFF62E6FF) else TextSecondary,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("speed_unit_side_badge")
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xAA0A0F18),
                        border = BorderStroke(1.dp, Color(0xFF39D98A).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "$${state.raceCashEarned}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                            color = Color(0xFF62F5A8),
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)
                        )
                    }

                    if (state.heatStars > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xDD2E0C14),
                            border = BorderStroke(1.dp, Color(0xFFFF3852)),
                            modifier = Modifier.testTag("police_heat_stars")
                        ) {
                            Text(
                                text = "★".repeat(state.heatStars.coerceIn(1, 3)),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = Color(0xFFFF6B7F),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                RashPillIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDescription = stringResource(id = R.string.cd_pause_button),
                    onClick = onTogglePause,
                    bgColor = Color(0x9E0A0F18),
                    borderColor = Color(0x48FFFFFF),
                    tag = "rash_pause_button"
                )
            }

            // Labeled Distance + Integrity + Nitro triple micro-bar (clear at a glance!)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LabeledMicroBar(
                    label = "DIST",
                    progress = state.progress,
                    color = AmberBright,
                    modifier = Modifier.weight(1f)
                )
                LabeledMicroBar(
                    label = "HP",
                    progress = (state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f),
                    color = if (state.playerHp < 35) Color(0xFFFF4242) else Color(0xFF62F5A8),
                    modifier = Modifier.width(82.dp)
                )
                LabeledMicroBar(
                    label = "N2O",
                    progress = state.nitroFuel.coerceIn(0f, 1f),
                    color = NitroCyan,
                    modifier = Modifier.width(74.dp)
                )
            }

            state.upcomingFork?.let { fork ->
                val distToSplit = (fork.commitZ - state.playerZ).toInt().coerceAtLeast(0)
                val committed = state.activeBranch != RouteBranch.MAIN
                val leftFocused = if (committed) state.activeBranch == RouteBranch.LEFT else state.aimedBranch == RouteBranch.LEFT
                val rightFocused = if (committed) state.activeBranch == RouteBranch.RIGHT else state.aimedBranch == RouteBranch.RIGHT

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xE00A1019),
                    border = BorderStroke(
                        1.2.dp,
                        if (leftFocused) fork.left.archetype.accent.copy(alpha = 0.85f)
                        else fork.right.archetype.accent.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 8.dp)
                        .widthIn(max = 460.dp)
                        .testTag("fork_decision_pill")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Left branch choice
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (leftFocused) fork.left.archetype.accent.copy(alpha = 0.22f) else Color(0x44101622),
                            border = BorderStroke(
                                if (leftFocused) 1.2.dp else 0.7.dp,
                                fork.left.archetype.accent.copy(alpha = if (leftFocused) 0.95f else 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = "◀ ${fork.left.name}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                                    color = if (leftFocused) Color.White else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fork.left.perkTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = fork.left.archetype.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Center fork marker / distance countdown
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = if (committed) "LOCKED" else "FORK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 8.sp,
                                    letterSpacing = 0.9.sp
                                ),
                                color = if (committed) Color(0xFF62F5A8) else AmberBright
                            )
                            Text(
                                text = if (committed) state.activeBranch.name else "${distToSplit}M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 10.sp
                                ),
                                color = Color.White
                            )
                        }

                        // Right branch choice
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (rightFocused) fork.right.archetype.accent.copy(alpha = 0.22f) else Color(0x44101622),
                            border = BorderStroke(
                                if (rightFocused) 1.2.dp else 0.7.dp,
                                fork.right.archetype.accent.copy(alpha = if (rightFocused) 0.95f else 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "${fork.right.name} ▶",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                                    color = if (rightFocused) Color.White else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fork.right.perkTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                    color = fork.right.archetype.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Single smart priority strip so the highway horizon stays 100% unobstructed!
            when {
                state.bustMeter > 0.04f -> {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xDD2E0C14),
                        border = BorderStroke(1.dp, Color(0xFFFF3852)),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("BUSTING!", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily), color = Color(0xFFFF6B7F))
                            LinearProgressIndicator(
                                progress = { state.bustMeter },
                                modifier = Modifier.width(84.dp).height(5.dp).clip(RoundedCornerShape(999.dp)),
                                color = Color(0xFFFF3852),
                                trackColor = Color(0xFF471520)
                            )
                        }
                    }
                }

                state.radioCallout != null -> {
                    val callout = state.radioCallout
                    val isEvaded = callout.contains("EVADED", ignoreCase = true)
                    val dotColor = if (isEvaded) {
                        Color(0xFF62F5A8)
                    } else {
                        val wave = (kotlin.math.sin(state.raceTimeSec * 6f) + 1f) * 0.5f
                        androidx.compose.ui.graphics.lerp(Color(0xFF3E9BFF), Color(0xFFFF3852), wave)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isEvaded) Color(0xDD0B241A) else Color(0xE00C101A),
                        border = BorderStroke(1.2.dp, dotColor.copy(alpha = 0.92f)),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("police_radio_callout")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = callout,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.1.sp
                                ),
                                color = if (isEvaded) Color(0xFF62F5A8) else Color.White,
                                maxLines = 1
                            )
                        }
                    }
                }

                state.upcomingHazardLabel != null -> {
                    val hazLabel = state.upcomingHazardLabel
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xDE10131C),
                        border = BorderStroke(1.2.dp, state.upcomingHazardColor.copy(alpha = 0.9f)),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("upcoming_hazard_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = hazLabel,
                                tint = state.upcomingHazardColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$hazLabel • ${state.upcomingHazardDistM}M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = state.upcomingHazardColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                state.comboCount >= 2 -> {
                    var comboPop by remember { mutableFloatStateOf(1f) }
                    LaunchedEffect(state.comboCount) {
                        comboPop = 1.24f
                        kotlinx.coroutines.delay(90L)
                        comboPop = 1f
                    }
                    val comboScale by animateFloatAsState(
                        targetValue = comboPop,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                        label = "comboScale"
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xDD2A1708),
                        border = BorderStroke(1.dp, AmberBright),
                        modifier = Modifier.align(Alignment.CenterHorizontally).scale(comboScale)
                    ) {
                        Text(
                            "${state.comboCount}× COMBO",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.4.sp),
                            color = AmberBright,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                        )
                    }
                }

                state.activeBranch != RouteBranch.MAIN || state.drafting || state.playerY > 0.12f || state.isScrapingRail || state.surfaceGrip < 0.85f -> {
                    Row(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (state.activeBranch != RouteBranch.MAIN && state.activeForkIndex in state.forks.indices) {
                            val activeFork = state.forks[state.activeForkIndex]
                            val branchSpec = if (state.activeBranch == RouteBranch.LEFT) activeFork.left else activeFork.right
                            TelemetryChip("VIA ${branchSpec.archetype.shortTag}", branchSpec.archetype.accent, Color(0xD80D1624))
                        }
                        if (state.drafting) TelemetryChip("DRAFT", NitroCyan, Color(0xD808232E))
                        if (state.playerY > 0.12f) TelemetryChip("AIR ${String.format(Locale.US, "%.1fM", state.playerY)}", AmberBright, Color(0xD8281B09))
                        if (state.surfaceGrip < 0.85f && !state.offRoad) TelemetryChip("WET", Color(0xFF7BE8FF), Color(0xD80A2130))
                        if (state.isScrapingRail) TelemetryChip("RAIL", Color(0xFFFF6B57), Color(0xDD320E10))
                    }
                }
            }

            // Dynamic Event Banner (TAKEDOWN / GO! / FINAL 500M)
            state.eventBanner?.let { banner ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xDC0E121A),
                    border = BorderStroke(1.5.dp, state.eventBannerColor),
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            banner,
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 2.sp),
                            color = state.eventBannerColor
                        )
                        state.eventBannerSub?.let { sub ->
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Floating combat / near-miss popups
        state.popups.forEachIndexed { idx, pop ->
            val alpha = (1f - pop.age).coerceIn(0f, 1f)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(0, (-90 - pop.age * 70f - idx * 36f).toInt()) }
                    .alpha(alpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    pop.text,
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.6.sp),
                    color = pop.color
                )
                if (pop.subText.isNotEmpty()) {
                    Text(pop.subText, style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily), color = Color.White)
                }
            }
        }

        // Punchy 3-2-1 starting grid countdown badge
        if (state.countdownTimer > 0f) {
            val digit = when {
                state.countdownTimer > 1.2f -> "3"
                state.countdownTimer > 0.6f -> "2"
                else -> "1"
            }
            val localFrac = (state.countdownTimer % 0.6f) / 0.6f
            val countScale by animateFloatAsState(
                targetValue = 0.92f + localFrac * 0.34f,
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                label = "countdownScale"
            )
            Surface(
                shape = CircleShape,
                color = Color(0xD80A0D14),
                border = BorderStroke(3.dp, AmberBright),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(104.dp)
                    .scale(countScale)
                    .testTag("countdown_badge")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = digit,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 54.sp
                        ),
                        color = AmberBright
                    )
                }
            }
        }

        // 2a. Compact top-left PUBG-style Operator Badge & Live Elimination Kill-Feed
        val activeOp = remember(state.selectedOperatorId) {
            com.satishkumardhule.apexrash.rash.RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId }
                ?: com.satishkumardhule.apexrash.rash.RashCatalog.operators.first()
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 86.dp, start = 8.dp)
                .widthIn(max = 210.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xA80B0F16),
                border = BorderStroke(1.dp, activeOp.accentColor.copy(alpha = 0.65f)),
                modifier = Modifier.testTag("race_operator_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(activeOp.accentColor)
                    )
                    Text(
                        text = "${activeOp.callsign} • KO ${state.raceTakedowns}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = activeOp.accentColor,
                        maxLines = 1
                    )
                }
            }

            state.killFeed.forEachIndexed { idx, entry ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xAE0D1118),
                    border = BorderStroke(1.dp, Amber.copy(alpha = if (idx == 0) 0.72f else 0.35f)),
                    modifier = Modifier.testTag("race_killfeed_$idx")
                ) {
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = if (idx == 0) AmberBright else TextPrimary.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }

        // 2b. Compact top-right utility dock (tucked clear of the right lane!)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = 86.dp, end = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0x980A0F18),
                border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.68f)),
                modifier = Modifier
                    .width(48.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCycleCamera)
                    .testTag("cam_switch_button")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Switch camera view", tint = NitroCyan, modifier = Modifier.size(16.dp))
                    Text(
                        when (state.cameraView) {
                            com.satishkumardhule.apexrash.rash.RashCameraView.CHASE -> "CAM"
                            com.satishkumardhule.apexrash.rash.RashCameraView.LOW -> "LOW"
                            com.satishkumardhule.apexrash.rash.RashCameraView.HELMET -> "POV"
                            com.satishkumardhule.apexrash.rash.RashCameraView.AERIAL -> "SKY"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            if (state.showMap) {
                RashEdgeMinimap(
                    state = state,
                    onToggle = onToggleMap
                )
            } else {
                IconButton(
                    onClick = onToggleMap,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_toggle_button")
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0x900A0D12),
                        border = BorderStroke(1.dp, Color(0x66FFFFFF))
                    ) {
                        Icon(
                            Icons.Rounded.Map,
                            contentDescription = "Show edge map",
                            tint = Color.White,
                            modifier = Modifier.padding(8.dp).size(18.dp)
                        )
                    }
                }
            }
        }

        // 3. Customizable Two-Thumb Split Action Deck (Joystick / Touch Pads / Tilt + Handedness + Scale & Opacity)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Contextual target-lock prompt (only shows right when a rival is beside you!)
            if (rivalInRange) {
                val sideHint = when {
                    state.canStrikeLeft && state.canStrikeRight -> "◀ RIVALS IN RANGE ▶"
                    state.canStrikeLeft -> "◀ RIVAL LEFT • HIT NOW!"
                    else -> "RIVAL RIGHT • HIT NOW! ▶"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xDD2E1806),
                    border = BorderStroke(1.2.dp, AmberBright)
                ) {
                    Text(
                        text = sideHint,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = AmberBright,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            } else if (state.playerZ < 120f) {
                val tipText = when (ctrl.steerMode) {
                    RashSteerMode.JOYSTICK -> if (ctrl.joystickBrakePull) "THUMBSTICK TO STEER • PULL DOWN BRAKE • TAP KICK / STRIKE" else "THUMBSTICK TO STEER • HOLD NITRO • TAP KICK / STRIKE"
                    RashSteerMode.BUTTONS -> "HOLD ◀ ▶ OR DRAG ROAD TO STEER  •  TAP KICK / STRIKE BESIDE RIVALS"
                    RashSteerMode.TILT -> "TILT PHONE TO STEER • TAP CALIBRATE TO ZERO • TAP KICK / STRIKE"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xA6080C14),
                    border = BorderStroke(0.8.dp, Color(0x28FFFFFF))
                ) {
                    Text(
                        text = tipText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, letterSpacing = 0.5.sp),
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
            }

            val ctrlScale = ctrl.controlScale.coerceIn(0.80f, 1.25f)
            val hudAlpha = ctrl.hudOpacity.coerceIn(0.45f, 1.0f)
            val isLefty = ctrl.handedness == RashHandedness.LEFT_HANDED

            val steerDeck = @Composable {
                Column(
                    modifier = Modifier.offset(y = ctrl.steerYOffsetDp.dp),
                    horizontalAlignment = if (isLefty) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val brakeWidth = (128f * ctrlScale).coerceIn(106f, 160f).dp
                    val brakeHeight = (48f * ctrlScale).coerceAtLeast(48f).dp
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (state.isBraking) Color(0xCC6E1820) else Color(0xFF0D131D).copy(alpha = 0.65f * hudAlpha),
                        border = BorderStroke(1.dp, if (state.isBraking) Color(0xFFFF4242) else Color(0xFFFFFFFF).copy(alpha = 0.24f * hudAlpha)),
                        modifier = Modifier
                            .width(brakeWidth)
                            .height(brakeHeight)
                            .clip(RoundedCornerShape(12.dp))
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    onSetBrake(true)
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch == null || !ch.pressed) {
                                            onSetBrake(false)
                                            break
                                        }
                                        ch.consume()
                                    }
                                }
                            }
                            .testTag("rash_brake_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                "BRAKE",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.4.sp),
                                color = if (state.isBraking) Color.White else TextSecondary
                            )
                        }
                    }

                    when (ctrl.steerMode) {
                        RashSteerMode.JOYSTICK -> {
                            AnalogSteerJoystick(
                                style = ctrl.joystickStyle,
                                deadzone = ctrl.steerDeadzone,
                                brakePullEnabled = ctrl.joystickBrakePull,
                                isBraking = state.isBraking,
                                isNitroActive = state.isNitroActive,
                                hudOpacity = hudAlpha,
                                padSize = (136f * ctrlScale).coerceIn(112f, 170f).dp,
                                onMove = onJoystickMove,
                                onRelease = onJoystickRelease,
                                modifier = Modifier.testTag("rash_analog_joystick")
                            )
                        }
                        RashSteerMode.BUTTONS -> {
                            val padW = (64f * ctrlScale).coerceAtLeast(52f).dp
                            val padH = (60f * ctrlScale).coerceAtLeast(48f).dp
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SteerPad(
                                    isLeft = true,
                                    active = state.steerButtonDir < -0.5f,
                                    hudOpacity = hudAlpha,
                                    onPress = { onSteerButton(-1f) },
                                    onRelease = { onSteerButton(0f) },
                                    modifier = Modifier.width(padW).height(padH).testTag("rash_steer_left")
                                )
                                SteerPad(
                                    isLeft = false,
                                    active = state.steerButtonDir > 0.5f,
                                    hudOpacity = hudAlpha,
                                    onPress = { onSteerButton(1f) },
                                    onRelease = { onSteerButton(0f) },
                                    modifier = Modifier.width(padW).height(padH).testTag("rash_steer_right")
                                )
                            }
                        }
                        RashSteerMode.TILT -> {
                            TiltSteerHudWidget(
                                liveTiltDeg = state.liveTiltDeg,
                                zeroOffsetDeg = ctrl.tiltZeroOffsetDeg,
                                invertTilt = ctrl.invertTilt,
                                hudOpacity = hudAlpha,
                                onCalibrate = onCalibrateTiltZero
                            )
                        }
                    }
                }
            }

            val combatDeck = @Composable {
                Column(
                    modifier = Modifier.offset(y = ctrl.actionYOffsetDp.dp),
                    horizontalAlignment = if (isLefty) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val kickW = (86f * ctrlScale).coerceAtLeast(72f).dp
                    val strikeW = (92f * ctrlScale).coerceAtLeast(76f).dp
                    val combatH = (58f * ctrlScale).coerceAtLeast(48f).dp
                    val nitroW = (186f * ctrlScale).coerceIn(154f, 224f).dp
                    val nitroH = (52f * ctrlScale).coerceAtLeast(48f).dp

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val lockHint = when {
                            state.canStrikeLeft && !state.canStrikeRight -> "◀"
                            state.canStrikeRight && !state.canStrikeLeft -> "▶"
                            state.canStrikeLeft && state.canStrikeRight -> "◀▶"
                            else -> null
                        }
                        CombatButton(
                            label = if (lockHint != null) "$lockHint KICK" else "KICK",
                            isKickGlyph = true,
                            weapon = state.equippedWeapon,
                            accent = Amber,
                            glow = rivalInRange,
                            activePulse = if (state.attackIsKick) state.attackAnim else 0f,
                            hudOpacity = hudAlpha,
                            onClick = onKick,
                            modifier = Modifier.width(kickW).height(combatH).testTag("rash_kick_button")
                        )
                        CombatButton(
                            label = if (lockHint != null) "${state.equippedWeapon.displayName} $lockHint" else state.equippedWeapon.displayName,
                            isKickGlyph = false,
                            weapon = state.equippedWeapon,
                            accent = state.equippedWeapon.accent,
                            glow = rivalInRange,
                            activePulse = if (!state.attackIsKick) state.attackAnim else 0f,
                            hudOpacity = hudAlpha,
                            onClick = onStrike,
                            modifier = Modifier.width(strikeW).height(combatH).testTag("rash_strike_button")
                        )
                    }

                    val nitroFrac = state.nitroFuel.coerceIn(0f, 1f)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF07131C).copy(alpha = 0.72f * hudAlpha),
                        border = BorderStroke(
                            if (state.isNitroActive) 2.dp else 1.25.dp,
                            NitroCyan.copy(alpha = (if (nitroFrac > 0.1f) 0.92f else 0.35f) * hudAlpha)
                        ),
                        modifier = Modifier
                            .width(nitroW)
                            .height(nitroH)
                            .clip(RoundedCornerShape(14.dp))
                            .pointerInput(Unit) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    down.consume()
                                    onSetNitro(true)
                                    while (true) {
                                        val ev = awaitPointerEvent()
                                        val ch = ev.changes.firstOrNull { it.id == down.id }
                                        if (ch == null || !ch.pressed) {
                                            onSetNitro(false)
                                            break
                                        }
                                        ch.consume()
                                    }
                                }
                            }
                            .testTag("rash_nitro_button")
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fraction = nitroFrac)
                                    .background(
                                        Brush.horizontalGradient(
                                            if (state.isNitroActive) {
                                                listOf(Color(0xDD0B7A9E), Color(0xEE2CD8FF))
                                            } else {
                                                listOf(Color(0x660B4E69), Color(0x88159BC4))
                                            }
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = stringResource(id = R.string.cd_nitro_button),
                                    tint = if (state.isNitroActive) Color.White else NitroCyan,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "NITRO  ${(nitroFrac * 100f).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.2.sp),
                                    color = if (state.isNitroActive || nitroFrac > 0.65f) Color.White else NitroCyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                if (isLefty) {
                    combatDeck()
                    steerDeck()
                } else {
                    steerDeck()
                    combatDeck()
                }
            }
        }
    }
}

@Composable
private fun LabeledMicroBar(
    label: String,
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 8.sp,
                letterSpacing = 0.6.sp
            ),
            color = color.copy(alpha = 0.9f),
            maxLines = 1
        )
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(999.dp)),
            color = color,
            trackColor = Color(0xAA19202B)
        )
    }
}

@Composable
private fun SteerPad(
    isLeft: Boolean,
    active: Boolean,
    hudOpacity: Float = 0.90f,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = hudOpacity.coerceIn(0.45f, 1.0f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (active) Amber.copy(alpha = 0.38f) else Color(0xFF0D131D).copy(alpha = 0.65f * alpha),
        border = BorderStroke(if (active) 2.dp else 1.1.dp, if (active) AmberBright else Color(0xFFFFFFFF).copy(alpha = 0.24f * alpha)),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(isLeft) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onPress()
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) {
                            onRelease()
                            break
                        }
                        ch.consume()
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isLeft) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = if (isLeft) "Steer left" else "Steer right",
                tint = if (active) Color.White else AmberBright.copy(alpha = alpha),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun TelemetryChip(
    text: String,
    accent: Color,
    bg: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.85f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 9.sp,
                letterSpacing = 1.sp
            ),
            color = accent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun CombatButton(
    label: String,
    isKickGlyph: Boolean,
    weapon: RashWeapon,
    accent: Color,
    glow: Boolean,
    activePulse: Float,
    hudOpacity: Float = 0.90f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = activePulse > 0.08f
    val alpha = hudOpacity.coerceIn(0.45f, 1.0f)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            active -> accent.copy(alpha = 0.44f)
            glow -> accent.copy(alpha = 0.30f)
            else -> Color(0xFF0D131D).copy(alpha = 0.72f * alpha)
        },
        border = BorderStroke(
            if (glow || active) 2.dp else 1.1.dp,
            if (glow || active) accent else accent.copy(alpha = 0.54f * alpha)
        ),
        modifier = modifier
            .scale(if (active) 0.94f else 1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (activePulse > 0.05f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(activePulse.coerceIn(0f, 1f))
                        .background(accent.copy(alpha = 0.22f))
                )
            }
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val glyphColor = if (glow || active) Color.White else accent
                Canvas(modifier = Modifier.size(24.dp)) {
                    val w = size.width
                    val h = size.height
                    if (isKickGlyph) {
                        // Crisp armored boot silhouette with kick speed streaks
                        drawLine(glyphColor.copy(alpha = 0.55f), Offset(w * 0.08f, h * 0.42f), Offset(w * 0.26f, h * 0.42f), 2.dp.toPx(), StrokeCap.Round)
                        drawLine(glyphColor.copy(alpha = 0.55f), Offset(w * 0.04f, h * 0.62f), Offset(w * 0.22f, h * 0.62f), 2.dp.toPx(), StrokeCap.Round)
                        val boot = Path().apply {
                            moveTo(w * 0.28f, h * 0.20f)
                            lineTo(w * 0.50f, h * 0.20f)
                            lineTo(w * 0.54f, h * 0.54f)
                            lineTo(w * 0.88f, h * 0.60f)
                            quadraticTo(w * 0.95f, h * 0.72f, w * 0.86f, h * 0.82f)
                            lineTo(w * 0.26f, h * 0.82f)
                            close()
                        }
                        drawPath(boot, glyphColor)
                        drawRoundRect(
                            color = Color(0xFF0A0E14),
                            topLeft = Offset(w * 0.34f, h * 0.46f),
                            size = Size(w * 0.16f, h * 0.09f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    } else when (weapon) {
                        RashWeapon.FISTS -> {
                            // Clenched armored carbon-knuckle fist
                            drawRoundRect(
                                color = glyphColor,
                                topLeft = Offset(w * 0.22f, h * 0.32f),
                                size = Size(w * 0.56f, h * 0.44f),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                            drawRoundRect(
                                color = glyphColor.copy(alpha = 0.85f),
                                topLeft = Offset(w * 0.32f, h * 0.74f),
                                size = Size(w * 0.34f, h * 0.13f),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                            for (k in 0..3) {
                                val kx = w * (0.31f + k * 0.125f)
                                drawCircle(Color(0xFF0A0E14), 1.6.dp.toPx(), Offset(kx, h * 0.36f))
                                drawLine(Color(0xFF0A0E14), Offset(kx, h * 0.48f), Offset(kx, h * 0.66f), 1.2.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        RashWeapon.CHAIN -> {
                            // Interlocking roller chain links
                            for (lk in 0..2) {
                                rotate(degrees = -28f, pivot = Offset(w * (0.28f + lk * 0.22f), h * 0.50f)) {
                                    drawRoundRect(
                                        color = glyphColor,
                                        topLeft = Offset(w * (0.14f + lk * 0.22f), h * 0.38f),
                                        size = Size(w * 0.28f, h * 0.24f),
                                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                        style = Stroke(width = 2.4.dp.toPx())
                                    )
                                }
                            }
                        }
                        RashWeapon.PIPE -> {
                            // Heavy angled steel pipe
                            rotate(degrees = -34f, pivot = Offset(w * 0.50f, h * 0.50f)) {
                                drawRoundRect(
                                    color = glyphColor,
                                    topLeft = Offset(w * 0.12f, h * 0.41f),
                                    size = Size(w * 0.76f, h * 0.18f),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                                drawRoundRect(
                                    color = Color(0xFF0A0E14),
                                    topLeft = Offset(w * 0.16f, h * 0.43f),
                                    size = Size(w * 0.18f, h * 0.14f),
                                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                                )
                            }
                        }
                    }
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                    color = if (glow || active) Color.White else TextPrimary,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RashOverlayHost(
    state: RashUiState,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onNextTrack: (Int) -> Unit,
    onOpenTracks: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onGoHome: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseOverlay: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleEngine: () -> Unit = {},
    onToggleMusic: () -> Unit = {},
    onToggleHaptics: () -> Unit,
    onToggleCalmMode: () -> Unit = {},
    onSfxVolumeChange: (Float) -> Unit = {},
    onEngineVolumeChange: (Float) -> Unit = {},
    onMusicVolumeChange: (Float) -> Unit = {},
    onHapticIntensityChange: (Float) -> Unit = {},
    onOpenControls: () -> Unit = {},
    onSelectSteerMode: (RashSteerMode) -> Unit = {},
    onSelectJoystickStyle: (RashJoystickStyle) -> Unit = {},
    onSelectHandedness: (RashHandedness) -> Unit = {},
    onSteerSensitivityChange: (Float) -> Unit = {},
    onSteerDeadzoneChange: (Float) -> Unit = {},
    onControlScaleChange: (Float) -> Unit = {},
    onHudOpacityChange: (Float) -> Unit = {},
    onToggleRoadDrag: () -> Unit = {},
    onToggleJoystickBrakePull: () -> Unit = {},
    onToggleInvertTilt: () -> Unit = {},
    onTiltSample: (Float) -> Unit = {},
    onCalibrateTiltZero: () -> Unit = {},
    onAdjustSteerY: (Float) -> Unit = {},
    onAdjustActionY: (Float) -> Unit = {},
    onApplyControlPreset: (RashControlPreset) -> Unit = {},
    onResetControlDefaults: () -> Unit = {}
) {
    val overlay = state.overlay
    if (overlay is RashOverlay.None) return

    BackHandler(enabled = overlay is RashOverlay.Settings || overlay is RashOverlay.Controls) {
        onCloseOverlay()
    }

    // Keep hardware tilt sensor live while in Controls Studio for real-time zero calibration
    RashTiltSensorEffect(
        enabled = overlay is RashOverlay.Controls && state.controlConfig.steerMode == RashSteerMode.TILT,
        onTiltDeg = onTiltSample
    )

    val enterProgress = remember(overlay) { Animatable(0f) }
    LaunchedEffect(overlay) {
        enterProgress.snapTo(0f)
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing)
        )
    }
    val modalAccent = when (overlay) {
        RashOverlay.Paused -> Amber
        RashOverlay.Settings, RashOverlay.Controls -> NitroCyan
        is RashOverlay.RaceFinish -> if (overlay.place <= 3) AmberBright else Color(0xFF62F5A8)
        is RashOverlay.RaceFail -> Color(0xFFFF4B4B)
        RashOverlay.None -> Color(0x45FFFFFF)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(enterProgress.value)
            .background(Color(0x96040810))
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    if (overlay is RashOverlay.Settings || overlay is RashOverlay.Controls) onCloseOverlay()
                }
        )
        val cardScale = 0.94f + 0.06f * enterProgress.value
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (overlay is RashOverlay.Controls) 460.dp else 420.dp)
                .scale(cardScale)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    )
            )
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                border = BorderStroke(1.25.dp, modalAccent.copy(alpha = 0.62f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xF0151C28), Color(0xF40B0F17))
                        )
                    )
            ) {
            when (overlay) {
                RashOverlay.None -> Unit

                RashOverlay.Paused -> {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("PAUSED", style = MaterialTheme.typography.headlineMedium.copy(fontFamily = DisplayFontFamily, letterSpacing = 2.4.sp), color = AmberBright)
                        RashPrimaryCta(
                            text = "RESUME",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            onClick = onResume,
                            modifier = Modifier.fillMaxWidth().testTag("rash_resume_button")
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RashSecondaryModalButton("RESTART", onRetry, TextPrimary, Modifier.weight(1f))
                            RashSecondaryModalButton("CONTROLS", onOpenControls, NitroCyan, Modifier.weight(1f).testTag("pause_controls_button"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RashSecondaryModalButton("GARAGE", onOpenGarage, AmberBright, Modifier.weight(1f))
                            RashSecondaryModalButton("SOUND", onOpenSettings, TextSecondary, Modifier.weight(1f))
                            RashSecondaryModalButton("MENU", onGoHome, TextSecondary, Modifier.weight(1f))
                        }
                    }
                }

                RashOverlay.Settings -> {
                    Column(
                        modifier = Modifier
                            .padding(20.dp)
                            .heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("SETTINGS", style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 2.sp), color = NitroCyan)
                            RashPillIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Close",
                                onClick = onCloseOverlay,
                                bgColor = Color(0xFF151C28),
                                borderColor = Color(0x36FFFFFF)
                            )
                        }
                        HorizontalDivider(color = NitroCyan.copy(alpha = 0.22f))
                        RashSwitchRow(Icons.Rounded.MusicNote, "Track Music (${state.nowPlayingGenre})", state.musicEnabled, onToggleMusic, "rash_music_switch")
                        if (state.musicEnabled) {
                            RashIntensitySlider("Music Volume", state.musicVolume, NitroCyan, onMusicVolumeChange, "rash_music_slider")
                            Text(
                                "Now Playing: ${state.nowPlayingTrack}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = NitroCyan.copy(alpha = 0.85f)
                            )
                        } else {
                            Text(
                                "Spotify-friendly mode: SFX stay active",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = TextSecondary
                            )
                        }
                        RashSwitchRow(Icons.Rounded.Speed, "Engine Audio", state.engineEnabled, onToggleEngine, "rash_engine_switch")
                        if (state.engineEnabled) {
                            RashIntensitySlider("Engine Volume", state.engineVolume, Amber, onEngineVolumeChange, "rash_engine_slider")
                        }
                        RashSwitchRow(Icons.AutoMirrored.Rounded.VolumeUp, "Combat & UI SFX", state.soundEnabled, onToggleSound, "rash_sound_switch")
                        if (state.soundEnabled) {
                            RashIntensitySlider("SFX Volume", state.sfxVolume, Amber, onSfxVolumeChange, "rash_sfx_slider")
                        }
                        RashSwitchRow(Icons.Rounded.Vibration, "Haptics", state.hapticsEnabled, onToggleHaptics, "rash_haptics_switch")
                        if (state.hapticsEnabled) {
                            RashIntensitySlider("Haptic Intensity", state.hapticIntensity, NitroCyan, onHapticIntensityChange, "rash_haptics_slider")
                        }
                        RashSwitchRow(Icons.Rounded.AccessibilityNew, "Calm Mode (Less Shake/Flash)", state.calmMode, onToggleCalmMode, "rash_calm_switch")

                        // Direct launch into Mobile Control Customization & Joystick Studio
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0D1521),
                            border = BorderStroke(1.dp, NitroCyan.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 54.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenControls)
                                .testTag("settings_open_controls_button")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.Tune, contentDescription = null, tint = NitroCyan, modifier = Modifier.size(20.dp))
                                    Column {
                                        Text("MOBILE CONTROLS & JOYSTICK", style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily), color = Color.White)
                                        Text(
                                            "${state.controlConfig.steerMode.label} • ${state.controlConfig.handedness.label} • ${(state.controlConfig.steerSensitivity * 100).toInt()}% SENS",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = NitroCyan
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = NitroCyan, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = "Apex Rash v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = TextSecondary.copy(alpha = 0.72f),
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 2.dp)
                        )
                    }
                }

                RashOverlay.Controls -> {
                    RashControlsStudioModal(
                        state = state,
                        onClose = onCloseOverlay,
                        onSelectSteerMode = onSelectSteerMode,
                        onSelectJoystickStyle = onSelectJoystickStyle,
                        onSelectHandedness = onSelectHandedness,
                        onSensitivityChange = onSteerSensitivityChange,
                        onDeadzoneChange = onSteerDeadzoneChange,
                        onScaleChange = onControlScaleChange,
                        onOpacityChange = onHudOpacityChange,
                        onToggleRoadDrag = onToggleRoadDrag,
                        onToggleJoystickBrakePull = onToggleJoystickBrakePull,
                        onToggleInvertTilt = onToggleInvertTilt,
                        onCalibrateTiltZero = onCalibrateTiltZero,
                        onAdjustSteerY = onAdjustSteerY,
                        onAdjustActionY = onAdjustActionY,
                        onApplyPreset = onApplyControlPreset,
                        onResetDefaults = onResetControlDefaults
                    )
                }

                is RashOverlay.RaceFinish -> {
                    RashRaceFinishModal(
                        state = state,
                        overlay = overlay,
                        onNextTrack = onNextTrack,
                        onRetry = onRetry,
                        onOpenGarage = onOpenGarage,
                        onOpenTracks = onOpenTracks,
                        onOpenProfile = onOpenProfile
                    )
                }

                is RashOverlay.RaceFail -> {
                    RashRaceFailModal(
                        state = state,
                        overlay = overlay,
                        onRetry = onRetry,
                        onOpenGarage = onOpenGarage,
                        onOpenProfile = onOpenProfile,
                        onGoHome = onGoHome
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun RashSecondaryModalButton(
    label: String,
    onClick: () -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color(0xFF151B26),
            contentColor = textColor
        ),
        border = BorderStroke(1.dp, Color(0x32FFFFFF))
    ) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = DisplayFontFamily,
                letterSpacing = 1.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun RashSwitchRow(icon: ImageVector, label: String, checked: Boolean, onToggle: () -> Unit, tag: String) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f).padding(end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = Amber, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontFamily = BodyFontFamily), color = TextPrimary)
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(tag),
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF14110E), checkedTrackColor = Amber)
        )
    }
}

@Composable
private fun RashIntensitySlider(label: String, value: Float, accent: Color, onValueChange: (Float) -> Unit, tag: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 34.dp, end = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = BodyFontFamily), color = TextSecondary)
            Text("${(value * 100f).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily), color = accent)
        }
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color(0xFF283140)
            ),
            modifier = Modifier.fillMaxWidth().testTag(tag)
        )
    }
}
