package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Warning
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import com.satishkumardhule.apexrash.BuildConfig
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.EffectiveGraphicsTier
import com.satishkumardhule.apexrash.rash.RashCameraView
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashControlPreset
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashGraphicsQuality
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashScreen
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashFrostShaders.backdropFrostedBlur
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.sin

// Hoisted immutable brushes and strokes (zero per-frame allocations)
private val TopCinemaScrimBrush = Brush.verticalGradient(
    0.0f to Color(0xAA04050B),
    0.65f to Color(0x4804050B),
    1.0f to Color.Transparent
)
private val OncomingEdgeLeftBrush = Brush.horizontalGradient(
    0.0f to Color(0xB8FF1E42),
    0.55f to Color(0x28FF1E42),
    1.0f to Color.Transparent
)
private val OncomingEdgeRightBrush = Brush.horizontalGradient(
    0.0f to Color.Transparent,
    0.45f to Color(0x28FF1E42),
    1.0f to Color(0xB8FF1E42)
)
private val ModalSurfaceBrush = Brush.verticalGradient(
    listOf(Color(0xF5191F28), Color(0xFA0B0D10))
)
private val RpmArcStroke = Stroke(width = 4.6f, cap = StrokeCap.Round)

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
    val curTrack = remember(state.selectedTrackIndex) { RashCatalog.trackByIndex(state.selectedTrackIndex) }
    val activeOp = remember(state.selectedOperatorId) { RashCatalog.operatorById(state.selectedOperatorId) }
    val ctrl = state.controlConfig
    val overlayActive = state.overlay !is RashOverlay.None

    // Real DisplayManager-calibrated gravity/accelerometer steering when TILT mode is active
    RashTiltSensorEffect(
        enabled = state.screen == RashScreen.RACE && !overlayActive && ctrl.steerMode == RashSteerMode.TILT,
        onTiltDeg = onTiltSample
    )

    // Allocation-free oncoming-lane proximity detector
    var oncomingDangerDist = Float.MAX_VALUE
    var oncomingSide = 0
    if (!overlayActive && state.countdownTimer <= 0f) {
        for (i in state.traffic.indices) {
            val car = state.traffic[i]
            if (car.oncoming && (car.branch == RouteBranch.MAIN || car.branch == state.activeBranch)) {
                val dz = car.z - state.playerZ
                if (dz in 4f..54f && abs(car.x - state.playerX) < 0.44f && dz < oncomingDangerDist) {
                    oncomingDangerDist = dz
                    oncomingSide = if (car.x < state.playerX) -1 else 1
                }
            }
        }
    }
    val hasOncomingDanger = oncomingDangerDist < 54f
    val dangerUrgency = if (hasOncomingDanger) ((54f - oncomingDangerDist) / 46f).coerceIn(0.22f, 1f) else 0f

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
    ) {
        val isCompactWidth = maxWidth < 400.dp
        val isShortHeight = maxHeight < 700.dp
        val screenWidthDp = maxWidth
        val sideDockTopPadding = if (isCompactWidth) 74.dp else 78.dp

        val activeQualityTier = remember(state.graphicsQuality, state.calmMode) {
            EffectiveGraphicsTier.resolve(state.graphicsQuality, Build.VERSION.SDK_INT, state.calmMode)
        }
        // 1. Hardware-Accelerated Multi-Pass Canvas Engine
        ApexRashCanvas(
            state = state,
            onSteerDirect = onSteerDrag,
            onSteerRelease = onSteerRelease,
            modifier = Modifier
                .fillMaxSize()
                .backdropFrostedBlur(enabled = overlayActive && activeQualityTier.enableFrostedBlur, radiusPx = 26f)
        )

        // Subtle top-edge cinema scrim keeps telemetry sharp against bright sky flares
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(106.dp)
                .align(Alignment.TopCenter)
                .background(TopCinemaScrimBrush)
        )

        // Emotional crimson oncoming danger edge glow (toned down in Calm Mode)
        if (hasOncomingDanger) {
            val edgeAlpha = dangerUrgency * (if (state.calmMode) 0.40f else 0.85f)
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(58.dp)
                    .align(if (oncomingSide < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .alpha(edgeAlpha)
                    .background(if (oncomingSide < 0) OncomingEdgeLeftBrush else OncomingEdgeRightBrush)
            )
        }

        // Subtle brushed-steel corner sightline brackets framing the live race view
        if (!overlayActive) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cw = 20.dp.toPx()
                val pad = 10.dp.toPx()
                val sw = 1.4.dp.toPx()
                val leftCol = if (state.isNitroActive) Color(0xFF53A9DB).copy(alpha = 0.72f) else Color(0x44C5CFD9)
                val rightCol = if (state.canStrikeLeft || state.canStrikeRight) Color(0xFFE8741E).copy(alpha = 0.80f) else Color(0x44C5CFD9)
                // Top-left
                drawLine(leftCol, Offset(pad, pad), Offset(pad + cw, pad), sw)
                drawLine(leftCol, Offset(pad, pad), Offset(pad, pad + cw), sw)
                // Top-right
                drawLine(rightCol, Offset(size.width - pad, pad), Offset(size.width - pad - cw, pad), sw)
                drawLine(rightCol, Offset(size.width - pad, pad), Offset(size.width - pad, pad + cw), sw)
                // Bottom-left
                drawLine(leftCol, Offset(pad, size.height - pad), Offset(pad + cw, size.height - pad), sw)
                drawLine(leftCol, Offset(pad, size.height - pad), Offset(pad, size.height - pad - cw), sw)
                // Bottom-right
                drawLine(rightCol, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - cw, size.height - pad), sw)
                drawLine(rightCol, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - cw), sw)
            }
        }

        // Boss duel 3D HUD widget — only shown on boss races
        if (state.isBossRace) {
            Spacer(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .size(width = 160.dp, height = 54.dp)
                    .padding(top = 2.dp)
                    .drawWithCache {
                        onDrawBehind {
                            drawBoss3DDuel(
                                bossAccent = activeOp.accentColor,
                                playerAccent = RashGold,
                                timeSec = state.raceTimeSec
                            )
                        }
                    }
            )
        }

        // 2. Slim Uncluttered Top Telemetry HUD (360dp-safe!)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Single unified telemetry capsule: Place | HP% + bar | Heat flames | RPM + Speed
                val redline = state.rpm > 0.90f
                val hpFrac = (state.playerHp.toFloat() / state.playerMaxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
                val hpPct = (hpFrac * 100f).toInt()
                val hpColor = when {
                    hpPct < 35 -> RashCrimson
                    hpPct < 60 -> RashGold
                    else -> RashGreen
                }
                val placeSuffix = when (state.position) {
                    1 -> "ST"
                    2 -> "ND"
                    3 -> "RD"
                    else -> "TH"
                }

                var posPop by remember { mutableFloatStateOf(1f) }
                LaunchedEffect(state.position) {
                    posPop = 1.22f
                    kotlinx.coroutines.delay(90L)
                    posPop = 1f
                }
                val posScale by animateFloatAsState(
                    targetValue = posPop,
                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                    label = "posScale"
                )

                Surface(
                    shape = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp, topEnd = 3.dp, bottomStart = 3.dp),
                    color = Color(0xD810141A),
                    border = BorderStroke(
                        if (redline || hpPct < 35 || state.isNitroActive) 1.5.dp else 1.0.dp,
                        when {
                            state.isNitroActive -> RashCyan
                            hpPct < 35 -> RashCrimson
                            redline -> RashCrimsonSoft
                            state.driftCharge > 0.2f -> Color(0xFFE8741E)
                            else -> Color(0x6664748B)
                        }
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isCompactWidth) 7.dp else 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Place (1st..8th)
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            modifier = Modifier.scale(posScale)
                        ) {
                            Text(
                                text = "${state.position}",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = if (isCompactWidth) 19.sp else 21.sp
                                ),
                                color = if (state.position == 1) RashGold else if (state.position <= 3) RashAmber else TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = placeSuffix,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 11.sp
                                ),
                                color = if (state.position <= 3) RashGold.copy(alpha = 0.88f) else TextMuted,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 1.dp)
                            )
                        }

                        // Thin steel separator
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(22.dp)
                                .background(RashBorder)
                        )

                        // Numeric HP% + Heart icon + color-coded bar
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = "Health",
                                tint = hpColor,
                                modifier = Modifier.size(13.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "$hpPct%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 11.sp
                                    ),
                                    color = hpColor,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .width(if (isCompactWidth) 34.dp else 44.dp)
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF1D2738))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .fillMaxWidth(hpFrac)
                                            .clip(CircleShape)
                                            .background(hpColor)
                                    )
                                }
                            }
                        }

                        // Heat flame pips (only shown during police heat)
                        if (state.heatStars > 0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(RashDangerSurface)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .testTag("police_heat_stars"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                val flames = state.heatStars.coerceIn(1, 3)
                                for (f in 0 until flames) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = "Heat level",
                                        tint = if (f == 0) RashGold else RashCrimson,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        // Mini RPM Arc + Gear + Speed + Unit (with lane arrow instead of raw LHT/RHT jargon)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val rpmFrac = state.rpm.coerceIn(0f, 1f)
                            Box(contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.size(28.dp)) {
                                    drawArc(
                                        color = Color(0xFF1E293B),
                                        startAngle = 135f,
                                        sweepAngle = 270f,
                                        useCenter = false,
                                        style = RpmArcStroke
                                    )
                                    drawArc(
                                        color = when {
                                            state.isNitroActive -> RashCyan
                                            redline -> RashCrimson
                                            rpmFrac > 0.65f -> RashAmber
                                            else -> RashGreen
                                        },
                                        startAngle = 135f,
                                        sweepAngle = 270f * rpmFrac,
                                        useCenter = false,
                                        style = RpmArcStroke
                                    )
                                }
                                Text(
                                    text = "${state.gear}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 11.sp
                                    ),
                                    color = if (redline) RashCrimsonSoft else RashGold
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${curTrack.displaySpeed(state.playerSpeed)}",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = if (isCompactWidth) 17.sp else 19.sp
                                    ),
                                    color = if (state.isNitroActive) RashCyan else TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = "${curTrack.speedUnitLabel} ${if (curTrack.isLeftHandTraffic) "←" else "→"}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        letterSpacing = 0.4.sp
                                    ),
                                    color = if (state.isNitroActive) RashCyan else if (curTrack.isLeftHandTraffic) RashCyanSoft else TextMuted,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("speed_unit_side_badge")
                                )
                            }
                        }
                    }
                }

                // Single Pause icon button (hardware back also triggers pause)
                RashPillIconButton(
                    icon = Icons.Rounded.Pause,
                    contentDescription = stringResource(id = R.string.cd_pause_button),
                    onClick = onTogglePause,
                    bgColor = Color(0xCC0A0F1A),
                    borderColor = RashBorder,
                    tag = "rash_pause_button"
                )
            }

            // Slim Progress Mini-Bar + Cash + PB/Gap Delta Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp),
                    color = Color(0xCC060818),
                    border = BorderStroke(0.9.dp, RashCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { state.progress },
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(CircleShape),
                            color = if (state.isNitroActive) RashCyan else Color(0xFFE8741E),
                            trackColor = Color(0xFF232B36)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Flag,
                            contentDescription = null,
                            tint = if (state.progress > 0.85f) RashGreen else RashGold,
                            modifier = Modifier.size(11.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = RashGreenSurface.copy(alpha = 0.88f),
                    border = BorderStroke(0.8.dp, RashGreen.copy(alpha = 0.50f))
                ) {
                    Text(
                        text = "$${state.raceCashEarned}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.5.sp
                        ),
                        color = RashGreen,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                if (state.pbDeltaSec != null) {
                    val ahead = state.pbDeltaSec <= 0f
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (ahead) RashGreenSurface else RashDangerSurface,
                        border = BorderStroke(0.8.dp, if (ahead) RashGreen else RashCrimsonSoft),
                        modifier = Modifier.testTag("pb_delta_badge")
                    ) {
                        Text(
                            text = String.format(Locale.US, "%+.1fs", state.pbDeltaSec),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                            color = if (ahead) RashGreen else RashCrimsonSoft,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (state.gapToNextM > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = RashCyanSurface.copy(alpha = 0.88f),
                        border = BorderStroke(0.8.dp, RashCyan.copy(alpha = 0.52f)),
                        modifier = Modifier.testTag("gap_distance_badge")
                    ) {
                        Text(
                            text = "-${state.gapToNextM}M",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                            color = if (state.gapToNextM < 30) RashGold else RashCyan,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Live Cyber Drift-Charge Nitro Burst meter (only appears when carving corners!)
            if (state.driftCharge > 0.05f) {
                Surface(
                    shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                    color = Color(0xCC12161C),
                    border = BorderStroke(1.dp, Color(0xFFE8741E).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("drift_charge_bar")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (state.driftCharge >= 0.85f) "BURST!" else "DRIFT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 11.sp,
                                letterSpacing = 1.sp
                            ),
                            color = if (state.driftCharge >= 0.85f) RashCyan else Color(0xFFE8741E),
                            maxLines = 1
                        )
                        LinearProgressIndicator(
                            progress = { state.driftCharge.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .width(84.dp)
                                .height(5.dp)
                                .clip(CircleShape),
                            color = if (state.driftCharge >= 0.85f) RashCyan else Color(0xFFE8741E),
                            trackColor = Color(0xFF2B2318)
                        )
                    }
                }
            }

            // Oncoming Danger Badge (instant intuitive directional alert!)
            if (hasOncomingDanger) {
                val distM = oncomingDangerDist.toInt().coerceAtLeast(1)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xEE2B0B14),
                    border = BorderStroke(1.3.dp, RashCrimson),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("oncoming_danger_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = "Oncoming vehicle danger",
                            tint = RashGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (oncomingSide < 0) "← ONCOMING ${distM}M" else "ONCOMING ${distM}M →",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 9.5.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }

            state.upcomingFork?.let { fork ->
                val distToSplit = (fork.commitZ - state.playerZ).toInt().coerceAtLeast(0)
                val committed = state.activeBranch != RouteBranch.MAIN
                val leftFocused = if (committed) state.activeBranch == RouteBranch.LEFT else state.aimedBranch == RouteBranch.LEFT
                val rightFocused = if (committed) state.activeBranch == RouteBranch.RIGHT else state.aimedBranch == RouteBranch.RIGHT

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xE00A1019),
                    border = BorderStroke(
                        1.1.dp,
                        if (leftFocused) fork.left.archetype.accent.copy(alpha = 0.85f)
                        else fork.right.archetype.accent.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 4.dp)
                        .widthIn(max = 440.dp)
                        .testTag("fork_decision_pill")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (leftFocused) fork.left.archetype.accent.copy(alpha = 0.22f) else Color(0x44101622),
                            border = BorderStroke(
                                if (leftFocused) 1.2.dp else 0.7.dp,
                                fork.left.archetype.accent.copy(alpha = if (leftFocused) 0.95f else 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(
                                    text = "◀ ${fork.left.name}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                                    color = if (leftFocused) Color.White else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fork.left.perkTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                    color = fork.left.archetype.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        ) {
                            Text(
                                text = if (committed) "LOCK" else "FORK",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 7.5.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = if (committed) RashGreen else RashGold
                            )
                            Text(
                                text = if (committed) state.activeBranch.name else "${distToSplit}M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp
                                ),
                                color = Color.White
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (rightFocused) fork.right.archetype.accent.copy(alpha = 0.22f) else Color(0x44101622),
                            border = BorderStroke(
                                if (rightFocused) 1.2.dp else 0.7.dp,
                                fork.right.archetype.accent.copy(alpha = if (rightFocused) 0.95f else 0.35f)
                            ),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = "${fork.right.name} ▶",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                                    color = if (rightFocused) Color.White else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = fork.right.perkTag,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp),
                                    color = fork.right.archetype.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Single smart priority strip so the highway horizon stays clear
            when {
                state.gunfireAlertTimer > 0.05f -> {
                    Surface(
                        shape = CutCornerShape(topStart = 5.dp, bottomEnd = 5.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        color = RashDangerSurface,
                        border = BorderStroke(1.3.dp, RashCrimson),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("gunfire_alert_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(RashGold)
                            )
                            Text(
                                text = "WARNING SHOTS!",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 1.sp
                                ),
                                color = RashGold,
                                maxLines = 1
                            )
                        }
                    }
                }

                state.bustMeter > 0.04f -> {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = RashDangerSurface,
                        border = BorderStroke(1.2.dp, RashCrimson),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text("BUSTING!", style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp), color = RashCrimsonSoft)
                            LinearProgressIndicator(
                                progress = { state.bustMeter },
                                modifier = Modifier
                                    .width(76.dp)
                                    .height(5.dp)
                                    .clip(CircleShape),
                                color = RashCrimson,
                                trackColor = Color(0xFF471520)
                            )
                        }
                    }
                }

                state.activeCoincidence != null -> {
                    val ev = state.activeCoincidence
                    val remFrac = (ev.timeLeft / ev.maxTime.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
                    Surface(
                        shape = CutCornerShape(topStart = 6.dp, bottomEnd = 6.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        color = Color(0xDC10141A),
                        border = BorderStroke(1.1.dp, ev.accent.copy(alpha = 0.88f)),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("coincidence_odds_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "${ev.label} • ×${String.format(Locale.US, "%.1f", ev.cashMult)}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = ev.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            LinearProgressIndicator(
                                progress = { remFrac },
                                modifier = Modifier
                                    .width(38.dp)
                                    .height(4.dp)
                                    .clip(CircleShape),
                                color = ev.accent,
                                trackColor = Color(0xFF232B36)
                            )
                        }
                    }
                }

                state.radioCallout != null -> {
                    val callout = state.radioCallout
                    val isEvaded = callout.contains("EVADED", ignoreCase = true)
                    val dotColor = if (isEvaded) {
                        RashGreen
                    } else {
                        val wave = (sin(state.raceTimeSec * 6f) + 1f) * 0.5f
                        lerp(RashCyanSoft, RashCrimson, wave)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isEvaded) RashGreenSurface else Color(0xE00C101A),
                        border = BorderStroke(1.1.dp, dotColor.copy(alpha = 0.92f)),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("police_radio_callout")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.9.sp
                                ),
                                color = if (isEvaded) RashGreen else Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                state.upcomingHazardLabel != null -> {
                    val hazLabel = state.upcomingHazardLabel
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xE00F1521),
                        border = BorderStroke(1.1.dp, state.upcomingHazardColor.copy(alpha = 0.92f)),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("upcoming_hazard_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = hazLabel,
                                tint = state.upcomingHazardColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "$hazLabel • ${state.upcomingHazardDistM}M",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.8.sp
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
                        border = BorderStroke(1.dp, RashGold),
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .scale(comboScale)
                    ) {
                        Text(
                            text = "${state.comboCount}× COMBO",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.2.sp),
                            color = RashGold,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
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
                            TelemetryChip(branchSpec.archetype.shortTag, branchSpec.archetype.accent, RashSurface.copy(alpha = 0.88f))
                        }
                        if (state.drafting) TelemetryChip("DRAFT", RashCyan, RashCyanSurface)
                        if (state.playerY > 0.12f) TelemetryChip("AIR ${String.format(Locale.US, "%.1fM", state.playerY)}", RashGold, Color(0xD8281B09))
                        if (state.surfaceGrip < 0.85f && !state.offRoad) TelemetryChip("WET", RashCyanSoft, RashCyanSurface)
                        if (state.isScrapingRail) TelemetryChip("RAIL", RashCrimsonSoft, RashDangerSurface)
                    }
                }
            }

            // Dynamic Event Banner (GO! / TAKEDOWN / FINAL 500M) with clean arrow cue instead of LHT/RHT jargon
            state.eventBanner?.let { banner ->
                val cleanSub = state.eventBannerSub?.let { raw ->
                    raw.replace("KEEP LEFT • LHT", "KEEP ←")
                        .replace("KEEP RIGHT • RHT", "KEEP →")
                        .replace(" • LHT", " ←")
                        .replace(" • RHT", " →")
                }
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = Color(0xE00C111C),
                    border = BorderStroke(1.4.dp, state.eventBannerColor),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 4.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 1.6.sp
                            ),
                            color = state.eventBannerColor,
                            maxLines = 1
                        )
                        if (!cleanSub.isNullOrBlank()) {
                            Text(
                                text = cleanSub,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Floating combat / near-miss popups (key(pop.id) preserved!)
        state.popups.forEachIndexed { idx, pop ->
            key(pop.id) {
                val alpha = (1f - pop.age).coerceIn(0f, 1f)
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset { IntOffset(0, (-86 - pop.age * 68f - idx * 34f).toInt()) }
                        .alpha(alpha),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pop.text,
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = DisplayFontFamily, letterSpacing = 1.4.sp),
                        color = pop.color,
                        maxLines = 1
                    )
                    if (pop.subText.isNotEmpty()) {
                        Text(
                            text = pop.subText,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Punchy 3-2-1 countdown + animated KEEP ← / KEEP → lane cue (replaces raw LHT/RHT jargon!)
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
            val infiniteLanePulse = rememberInfiniteTransition(label = "keepLanePulse")
            val arrowShift by infiniteLanePulse.animateFloat(
                initialValue = -5f,
                targetValue = 5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "keepLaneArrow"
            )
            val keepLeft = curTrack.isLeftHandTraffic
            val keepColor = if (keepLeft) RashCyan else RashGold
            val keepOffsetPx = if (keepLeft) -arrowShift else arrowShift

            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xDC080B12),
                    border = BorderStroke(3.dp, RashGold),
                    modifier = Modifier
                        .size(if (isShortHeight) 90.dp else 102.dp)
                        .scale(countScale)
                        .testTag("countdown_badge")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = digit,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = if (isShortHeight) 48.sp else 54.sp
                            ),
                            color = RashGold
                        )
                    }
                }

                // Animated directional lane badge replacing LHT/RHT acronym
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xE00A0F1A),
                    border = BorderStroke(1.4.dp, keepColor),
                    modifier = Modifier.testTag("keep_lane_cue")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (keepLeft) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = null,
                                tint = keepColor,
                                modifier = Modifier
                                    .size(17.dp)
                                    .offset { IntOffset(keepOffsetPx.toInt(), 0) }
                            )
                        }
                        Text(
                            text = if (keepLeft) "KEEP ←" else "KEEP →",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 13.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = keepColor,
                            maxLines = 1
                        )
                        if (!keepLeft) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = keepColor,
                                modifier = Modifier
                                    .size(17.dp)
                                    .offset { IntOffset(keepOffsetPx.toInt(), 0) }
                            )
                        }
                    }
                }
            }
        }

        // 2a. Compact top-left Operator Badge & Kill-Feed (clear below top HUD!)
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = sideDockTopPadding, start = 8.dp)
                .widthIn(max = if (isCompactWidth) 156.dp else 200.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = Color(0xBA0A0F1A),
                border = BorderStroke(1.dp, activeOp.accentColor.copy(alpha = 0.72f)),
                modifier = Modifier.testTag("race_operator_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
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
                        text = "${activeOp.callsign} • ${state.raceTakedowns} KO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 8.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = activeOp.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            state.killFeed.forEachIndexed { idx, entry ->
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = Color(0xB80C111C),
                    border = BorderStroke(0.9.dp, RashAmber.copy(alpha = if (idx == 0) 0.72f else 0.35f)),
                    modifier = Modifier.testTag("race_killfeed_$idx")
                ) {
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 8.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = if (idx == 0) RashGold else TextPrimary.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // 2b. Compact top-right utility dock (Camera + Minimap)
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(top = sideDockTopPadding, end = 6.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xBA0A0F1A),
                border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.68f)),
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onCycleCamera)
                    .testTag("cam_switch_button")
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Videocam, contentDescription = "Switch camera view", tint = RashCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = when (state.cameraView) {
                            RashCameraView.CHASE -> "CAM"
                            RashCameraView.LOW -> "LOW"
                            RashCameraView.HELMET -> "POV"
                            RashCameraView.AERIAL -> "SKY"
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
                        color = Color(0xB80A0F1A),
                        border = BorderStroke(1.dp, RashBorder)
                    ) {
                        Icon(
                            Icons.Rounded.Map,
                            contentDescription = "Show edge map",
                            tint = Color.White,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(18.dp)
                        )
                    }
                }
            }
        }

        // 3. Dynamic BoxWithConstraints Thumb-Zone Action Deck (zero overlap on 360dp even at 125% scale!)
        val ctrlScale = ctrl.controlScale.coerceIn(0.80f, 1.25f)
        val hudAlpha = ctrl.hudOpacity.coerceIn(0.45f, 1.0f)
        val isLefty = ctrl.handedness == RashHandedness.LEFT_HANDED
        val deckAvailableW = (screenWidthDp - 16.dp).coerceAtMost(584.dp)
        val maxSteerW = (deckAvailableW * 0.43f).coerceAtLeast(112.dp)
        val steerPadSize = (122f * ctrlScale).dp.coerceIn(104.dp, maxSteerW.coerceAtMost(156.dp))
        val dualPadW = ((maxSteerW - 6.dp) / 2f).coerceAtMost((60f * ctrlScale).dp).coerceAtLeast(50.dp)
        val dualPadH = (56f * ctrlScale).dp.coerceAtLeast(48.dp)
        val steerDeckW = when (ctrl.steerMode) {
            RashSteerMode.JOYSTICK -> steerPadSize
            RashSteerMode.BUTTONS -> dualPadW * 2 + 6.dp
            RashSteerMode.TILT -> 128.dp.coerceAtMost(maxSteerW)
        }
        val combatDeckW = (deckAvailableW - steerDeckW - 14.dp)
            .coerceAtMost((178f * ctrlScale).dp)
            .coerceAtLeast(146.dp)
        val kickW = ((combatDeckW - 6.dp) * 0.47f).coerceAtLeast(66.dp)
        val strikeW = ((combatDeckW - 6.dp) * 0.53f).coerceAtLeast(72.dp)
        val combatH = (56f * ctrlScale).dp.coerceAtLeast(48.dp)
        val nitroH = (50f * ctrlScale).dp.coerceAtLeast(48.dp)
        val brakeH = (48f * ctrlScale).dp.coerceAtLeast(48.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            // Crisp contextual target-lock or short launch tip
            if (rivalInRange) {
                val sideHint = when {
                    state.canStrikeLeft && state.canStrikeRight -> "◀ HIT ▶"
                    state.canStrikeLeft -> "◀ HIT"
                    else -> "HIT ▶"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xE02D1606),
                    border = BorderStroke(1.2.dp, RashGold)
                ) {
                    Text(
                        text = sideHint,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp
                        ),
                        color = RashGold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)
                    )
                }
            } else if (state.playerZ < 100f) {
                val tipText = when (ctrl.steerMode) {
                    RashSteerMode.JOYSTICK -> if (ctrl.joystickBrakePull) "DRAG STICK • ↓ BRAKE" else "DRAG STICK • HOLD NITRO"
                    RashSteerMode.BUTTONS -> "◀ ▶ STEER • TAP COMBAT"
                    RashSteerMode.TILT -> "TILT STEER • TAP ZERO"
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xAA080B12),
                    border = BorderStroke(0.8.dp, RashBorder)
                ) {
                    Text(
                        text = tipText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.6.sp),
                        color = TextSecondary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            }

            // Explicit BottomStart / BottomEnd anchoring eliminates dead gaps & guarantees zero collisions
            Box(modifier = Modifier.fillMaxWidth()) {
                // Steer Deck (Left standard, Right lefty)
                Column(
                    modifier = Modifier
                        .align(if (isLefty) Alignment.BottomEnd else Alignment.BottomStart)
                        .offset(y = ctrl.steerYOffsetDp.dp),
                    horizontalAlignment = if (isLefty) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RashBrakeButton(
                        isBraking = state.isBraking,
                        hudOpacity = hudAlpha,
                        onSetBrake = onSetBrake,
                        modifier = Modifier
                            .width(steerDeckW)
                            .height(brakeH)
                    )
                    when (ctrl.steerMode) {
                        RashSteerMode.JOYSTICK -> {
                            AnalogSteerJoystick(
                                style = ctrl.joystickStyle,
                                deadzone = ctrl.steerDeadzone,
                                brakePullEnabled = ctrl.joystickBrakePull,
                                isBraking = state.isBraking,
                                isNitroActive = state.isNitroActive,
                                hudOpacity = hudAlpha,
                                padSize = steerPadSize,
                                onMove = onJoystickMove,
                                onRelease = onJoystickRelease,
                                modifier = Modifier.testTag("rash_analog_joystick")
                            )
                        }
                        RashSteerMode.BUTTONS -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                RashSteerPad(
                                    isLeft = true,
                                    active = state.steerButtonDir < -0.5f,
                                    hudOpacity = hudAlpha,
                                    onPress = { onSteerButton(-1f) },
                                    onRelease = { onSteerButton(0f) },
                                    modifier = Modifier
                                        .width(dualPadW)
                                        .height(dualPadH)
                                        .testTag("rash_steer_left")
                                )
                                RashSteerPad(
                                    isLeft = false,
                                    active = state.steerButtonDir > 0.5f,
                                    hudOpacity = hudAlpha,
                                    onPress = { onSteerButton(1f) },
                                    onRelease = { onSteerButton(0f) },
                                    modifier = Modifier
                                        .width(dualPadW)
                                        .height(dualPadH)
                                        .testTag("rash_steer_right")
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

                // Combat & Electric Nitro Deck (Right standard, Left lefty)
                Column(
                    modifier = Modifier
                        .align(if (isLefty) Alignment.BottomStart else Alignment.BottomEnd)
                        .offset(y = ctrl.actionYOffsetDp.dp),
                    horizontalAlignment = if (isLefty) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val lockHint = when {
                        state.canStrikeLeft && !state.canStrikeRight -> "◀"
                        state.canStrikeRight && !state.canStrikeLeft -> "▶"
                        state.canStrikeLeft && state.canStrikeRight -> "◆"
                        else -> null
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RashCombatActionButton(
                            label = if (lockHint != null) "$lockHint KICK" else "KICK",
                            isKickGlyph = true,
                            weapon = state.equippedWeapon,
                            glow = rivalInRange,
                            activePulse = if (state.attackIsKick) state.attackAnim else 0f,
                            hudOpacity = hudAlpha,
                            onClick = onKick,
                            modifier = Modifier
                                .width(kickW)
                                .height(combatH)
                                .testTag("rash_kick_button")
                        )
                        RashCombatActionButton(
                            label = if (lockHint != null) "${state.equippedWeapon.displayName} $lockHint" else state.equippedWeapon.displayName,
                            isKickGlyph = false,
                            weapon = state.equippedWeapon,
                            glow = rivalInRange,
                            activePulse = if (!state.attackIsKick) state.attackAnim else 0f,
                            hudOpacity = hudAlpha,
                            onClick = onStrike,
                            modifier = Modifier
                                .width(strikeW)
                                .height(combatH)
                                .testTag("rash_strike_button")
                        )
                    }
                    RashNitroBoostButton(
                        nitroFuel = state.nitroFuel,
                        isNitroActive = state.isNitroActive,
                        hudOpacity = hudAlpha,
                        onSetNitro = onSetNitro,
                        modifier = Modifier
                            .width(combatDeckW)
                            .height(nitroH)
                    )
                }
            }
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
                fontSize = 8.5.sp,
                letterSpacing = 0.8.sp
            ),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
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
    onSelectGraphicsQuality: (RashGraphicsQuality) -> Unit = {},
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
    onResetControlDefaults: () -> Unit = {},
    onSelectDifficulty: (RashDifficulty) -> Unit = {}
) {
    val overlay = state.overlay
    if (overlay is RashOverlay.None) return

    // Preserve Pause -> Settings -> Pause return semantics via ViewModel's onCloseOverlay()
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
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        )
    }
    val modalAccent = when (overlay) {
        RashOverlay.Paused -> RashGold
        RashOverlay.Settings, RashOverlay.Controls -> RashCyan
        is RashOverlay.RaceFinish -> if (overlay.place <= 3) RashGold else RashGreen
        is RashOverlay.RaceFail -> RashCrimson
        RashOverlay.None -> RashBorder
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(enterProgress.value)
            .background(Color(0x9E04070E))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp),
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
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {}
                    )
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                border = BorderStroke(1.3.dp, modalAccent.copy(alpha = 0.68f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(ModalSurfaceBrush)
            ) {
                when (overlay) {
                    RashOverlay.None -> Unit

                    RashOverlay.Paused -> {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Pause, contentDescription = null, tint = RashGold, modifier = Modifier.size(22.dp))
                                Text(
                                    text = "PAUSED",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = DisplayFontFamily,
                                        letterSpacing = 2.2.sp
                                    ),
                                    color = RashGold
                                )
                            }
                            RashPrimaryCta(
                                text = "RESUME",
                                leadingIcon = Icons.Rounded.PlayArrow,
                                onClick = onResume,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("rash_resume_button")
                            )
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RashSecondaryModalButton("RESTART", Icons.Rounded.Refresh, onRetry, TextPrimary, Modifier.weight(1f))
                                RashSecondaryModalButton(
                                    label = "CONTROLS",
                                    icon = Icons.Rounded.Tune,
                                    onClick = onOpenControls,
                                    textColor = RashCyan,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("pause_controls_button")
                                )
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                RashSecondaryModalButton("GARAGE", Icons.Rounded.Build, onOpenGarage, RashGold, Modifier.weight(1f))
                                RashSecondaryModalButton("SOUND", Icons.AutoMirrored.Rounded.VolumeUp, onOpenSettings, TextSecondary, Modifier.weight(1f))
                                RashSecondaryModalButton("MENU", Icons.Rounded.Home, onGoHome, TextSecondary, Modifier.weight(1f))
                            }
                        }
                    }

                    RashOverlay.Settings -> {
                        val allOn = state.musicEnabled && state.engineEnabled && state.soundEnabled
                        val sfxOnly = !state.musicEnabled && (state.engineEnabled || state.soundEnabled)
                        val allMuted = !state.musicEnabled && !state.engineEnabled && !state.soundEnabled

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            // Ultra-Compact Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = RashCyanSurface,
                                        border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.62f))
                                    ) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.VolumeUp,
                                            contentDescription = null,
                                            tint = RashCyan,
                                            modifier = Modifier
                                                .padding(5.dp)
                                                .size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "SETTINGS",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 15.sp,
                                            letterSpacing = 1.6.sp
                                        ),
                                        color = RashCyan
                                    )
                                }
                                RashPillIconButton(
                                    icon = Icons.Rounded.Close,
                                    contentDescription = "Close",
                                    onClick = onCloseOverlay,
                                    bgColor = RashSurfaceElevated,
                                    borderColor = RashCyan.copy(alpha = 0.35f),
                                    iconSize = 18.dp
                                )
                            }

                            HorizontalDivider(color = RashCyan.copy(alpha = 0.22f))

                            // 1-Row Quick Audio Preset Bar
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AudioPresetChip(
                                    label = "ALL ON",
                                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                    active = allOn,
                                    accent = RashGreen,
                                    onClick = {
                                        if (!state.musicEnabled) onToggleMusic()
                                        if (!state.engineEnabled) onToggleEngine()
                                        if (!state.soundEnabled) onToggleSound()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                AudioPresetChip(
                                    label = "NO MUSIC",
                                    icon = Icons.Rounded.MusicOff,
                                    active = sfxOnly,
                                    accent = RashGold,
                                    onClick = {
                                        if (state.musicEnabled) onToggleMusic()
                                        if (!state.engineEnabled) onToggleEngine()
                                        if (!state.soundEnabled) onToggleSound()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                AudioPresetChip(
                                    label = "MUTE",
                                    icon = Icons.AutoMirrored.Rounded.VolumeOff,
                                    active = allMuted,
                                    accent = RashCrimsonSoft,
                                    onClick = {
                                        if (state.musicEnabled) onToggleMusic()
                                        if (state.engineEnabled) onToggleEngine()
                                        if (state.soundEnabled) onToggleSound()
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            // 4 ultra-compact combined Icon + Label + Slider + Switch rows (zero scroll)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RashSurface,
                                border = BorderStroke(1.dp, RashBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    CompactAudioSliderRow(
                                        icon = Icons.Rounded.MusicNote,
                                        label = "MUSIC",
                                        value = state.musicVolume,
                                        checked = state.musicEnabled,
                                        accent = RashCyan,
                                        onToggle = onToggleMusic,
                                        onValueChange = onMusicVolumeChange,
                                        switchTag = "rash_music_switch",
                                        sliderTag = "rash_music_slider"
                                    )
                                    HorizontalDivider(color = RashBorder.copy(alpha = 0.45f))
                                    CompactAudioSliderRow(
                                        icon = Icons.Rounded.Speed,
                                        label = "ENGINE",
                                        value = state.engineVolume,
                                        checked = state.engineEnabled,
                                        accent = RashAmber,
                                        onToggle = onToggleEngine,
                                        onValueChange = onEngineVolumeChange,
                                        switchTag = "rash_engine_switch",
                                        sliderTag = "rash_engine_slider"
                                    )
                                    HorizontalDivider(color = RashBorder.copy(alpha = 0.45f))
                                    CompactAudioSliderRow(
                                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                                        label = "SFX",
                                        value = state.sfxVolume,
                                        checked = state.soundEnabled,
                                        accent = RashGold,
                                        onToggle = onToggleSound,
                                        onValueChange = onSfxVolumeChange,
                                        switchTag = "rash_sound_switch",
                                        sliderTag = "rash_sfx_slider"
                                    )
                                    HorizontalDivider(color = RashBorder.copy(alpha = 0.45f))
                                    CompactAudioSliderRow(
                                        icon = Icons.Rounded.Vibration,
                                        label = "HAPTICS",
                                        value = state.hapticIntensity,
                                        checked = state.hapticsEnabled,
                                        accent = RashCyanSoft,
                                        onToggle = onToggleHaptics,
                                        onValueChange = onHapticIntensityChange,
                                        switchTag = "rash_haptics_switch",
                                        sliderTag = "rash_haptics_slider"
                                    )
                                }
                            }

                            // 5-Tier Difficulty Selector (compact single row, zero scroll)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                RashDifficulty.entries.forEach { diff ->
                                    val selected = state.difficulty == diff
                                    Surface(
                                        onClick = { onSelectDifficulty(diff) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) diff.accent.copy(alpha = 0.22f) else RashSurfaceElevated,
                                        border = BorderStroke(
                                            if (selected) 1.3.dp else 0.9.dp,
                                            if (selected) diff.accent else RashBorder
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("difficulty_${diff.name.lowercase(Locale.US)}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = diff.shortLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = DisplayFontFamily,
                                                    fontSize = 11.sp
                                                ),
                                                color = if (selected) diff.accent else TextSecondary,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            // Compact Calm Mode row
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (state.calmMode) RashSurfaceElevated else RashSurface,
                                border = BorderStroke(1.dp, if (state.calmMode) RashGreen.copy(alpha = 0.6f) else RashBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onToggleCalmMode)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, tint = RashGreen, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "CALM MODE",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                            color = TextPrimary,
                                            maxLines = 1
                                        )
                                    }
                                    Switch(
                                        checked = state.calmMode,
                                        onCheckedChange = { onToggleCalmMode() },
                                        modifier = Modifier.testTag("rash_calm_switch"),
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = RashNitroInk,
                                            checkedTrackColor = RashGreen,
                                            uncheckedThumbColor = TextMuted,
                                            uncheckedTrackColor = RashVoid
                                        )
                                    )
                                }
                            }

                            // Adaptive Graphics Quality Selector (AGSL ULTRA / BLUR HIGH / BALANCED)
                            val resolvedTier = EffectiveGraphicsTier.resolve(
                                state.graphicsQuality,
                                Build.VERSION.SDK_INT,
                                state.calmMode
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RashSurface,
                                border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.42f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "GRAPHICS",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 11.sp,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = resolvedTier.badge,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = DisplayFontFamily,
                                                fontSize = 11.sp
                                            ),
                                            color = RashCyan
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        RashGraphicsQuality.entries.forEach { opt ->
                                            val selected = state.graphicsQuality == opt
                                            Surface(
                                                onClick = { onSelectGraphicsQuality(opt) },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (selected) RashCyanSurface else RashSurfaceElevated,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) RashCyan else RashBorder
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("graphics_quality_${opt.name.lowercase()}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = opt.label,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontFamily = DisplayFontFamily,
                                                            fontSize = 11.sp
                                                        ),
                                                        color = if (selected) RashCyan else TextSecondary,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Direct Launch into Controls Studio
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = RashCyanSurface,
                                border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.66f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(onClick = onOpenControls)
                                    .testTag("settings_open_controls_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = RashCyan, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "CONTROLS • ${state.controlConfig.steerMode.label}",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = RashCyan, modifier = Modifier.size(17.dp))
                                }
                            }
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
private fun AudioPresetChip(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (active) accent.copy(alpha = 0.20f) else RashSurfaceElevated,
        border = BorderStroke(1.dp, if (active) accent else RashBorder),
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 5.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (active) accent else TextMuted, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
                color = if (active) accent else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactAudioSliderRow(
    icon: ImageVector,
    label: String,
    value: Float,
    checked: Boolean,
    accent: Color,
    onToggle: () -> Unit,
    onValueChange: (Float) -> Unit,
    switchTag: String,
    sliderTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) accent else TextMuted,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
            color = if (checked) TextPrimary else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(52.dp)
        )
        Slider(
            value = value.coerceIn(0f, 1f),
            onValueChange = onValueChange,
            enabled = checked,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = RashBorder,
                disabledThumbColor = TextMuted,
                disabledActiveTrackColor = RashBorder
            ),
            modifier = Modifier
                .weight(1f)
                .testTag(sliderTag)
        )
        Text(
            text = if (checked) "${(value * 100f).toInt()}%" else "OFF",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.5.sp),
            color = if (checked) accent else TextMuted,
            maxLines = 1,
            modifier = Modifier.width(28.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag(switchTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = RashNitroInk,
                checkedTrackColor = accent,
                uncheckedThumbColor = TextMuted,
                uncheckedTrackColor = RashVoid
            )
        )
    }
}

@Composable
private fun RashSecondaryModalButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = RashSurfaceElevated,
            contentColor = textColor
        ),
        border = BorderStroke(1.dp, RashBorder),
        contentPadding = PaddingValues(horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 10.sp,
                letterSpacing = 0.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
