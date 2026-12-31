package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashHandedness
import com.satishkumardhule.apexrash.rash.RashOverlay
import com.satishkumardhule.apexrash.rash.RashSteerMode
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.SignalDirection
import com.satishkumardhule.apexrash.ui.rash.gl3d.SignalTrap3dView
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// Ultra-minimal smoked obsidian glass with whisper-fine warm cinema hairlines
private val GlassSurface = Color(0x50080C14)
private val GlassBorder = Color(0x2EFFECD2)
private val GasPaddleShape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
private val NitroPaddleShape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
private val GasEmeraldActive = Color(0xB816A34A)
private val GasEmeraldBorder = Color(0xB84ADE80)
private val GasEmeraldGlass = Color(0x600A1F14)
private val NitroCyanBorder = Color(0xBA4AD3E8)
private val NitroCyanGlass = Color(0x660A1922)
private val NitroCyanActive = Color(0xC20E7490)

/**
 * Signal Trap true 3D sunlit highway screen with non-overlapping glassmorphic HUD:
 * - Full-bleed OpenGL ES 3.0 3D highway scene (`SignalTrap3dView`).
 * - Top Row: Speedometer + blinking green turn-signal arrows | Overhead Exit Sign (flex slot) | Pause.
 * - Sub Row: Petty Driver Reaction PIP + "BLOCKING!" alert (left) | Non-truncating Dashboard GPS (right).
 * - Bottom-Left: Glassmorphic Left / Right steering buttons.
 * - Bottom-Right: Glassmorphic Turn Signal toggles above Brake & Gas pedals.
 */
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
    onCalibrateTiltZero: () -> Unit = {},
    onToggleSignal: (SignalDirection) -> Unit = {},
    onSetGas: (Boolean) -> Unit = {},
    onToggleMute: () -> Unit = {},
    onTriggerRam: () -> Unit = {},
    onAdvanceFtue: () -> Unit = {},
    onDismissFtue: () -> Unit = {},
    renderStateProvider: (() -> RashUiState)? = null
) {
    BackHandler(onBack = onTogglePause)
    val curTrack = remember(state.selectedTrackIndex) { RashCatalog.trackByIndex(state.selectedTrackIndex) }
    val overlayActive = state.overlay !is RashOverlay.None
    val trap = state.signalTrap
    val cfg = state.controlConfig
    val hudOpacity = cfg.hudOpacity.coerceIn(0.45f, 1f)
    val ctrlScale = cfg.controlScale.coerceIn(0.84f, 1.20f)
    val isLefty = cfg.handedness == RashHandedness.LEFT_HANDED
    val isAudioMuted = !state.soundEnabled && !state.engineEnabled && !state.musicEnabled
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state.shakeAmp) {
        if (state.shakeAmp > 0.18f) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    var showExpandedMap by remember { mutableStateOf(false) }
    RashTiltSensorEffect(
        enabled = !overlayActive && cfg.steerMode == RashSteerMode.TILT,
        onTiltDeg = onTiltSample
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed hardware-accelerated 3D sunlit highway viewport (OpenGL ES 3.0)
        SignalTrap3dView(
            state = state,
            onSteerDirect = onSteerDrag,
            onSteerRelease = onSteerRelease,
            modifier = Modifier.fillMaxSize(),
            renderStateProvider = renderStateProvider
        )

        // Cinema Post-Pass: Subtle optical lens vignette pulling focus to hero car & vanishing point
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.58f to Color.Transparent,
                        1.0f to Color(0x3B040810)
                    )
                )
        )

        // Subtle warm sunlit upper-left atmospheric bloom kiss on daylight/golden tracks
        if (!curTrack.biome.isNight && !overlayActive) {
            val flareAlpha = (0.10f + (state.playerSpeed / 160f).coerceIn(0f, 1f) * 0.05f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFFFFE6B8).copy(alpha = flareAlpha), Color.Transparent),
                            center = Offset(120f, 60f),
                            radius = 900f
                        )
                    )
            )
        }

        // Track rank climb flash shimmer (gold cinema edge glint)
        var lastCinemaPos by remember { mutableStateOf(state.position) }
        var showRankGlint by remember { mutableStateOf(false) }
        LaunchedEffect(state.position) {
            if (state.position < lastCinemaPos && state.countdownTimer <= 0f) {
                showRankGlint = true
                kotlinx.coroutines.delay(520L)
                showRankGlint = false
            }
            lastCinemaPos = state.position
        }
        val rankGlintAlpha by animateFloatAsState(
            targetValue = if (showRankGlint) 0.42f else 0f,
            animationSpec = tween(260),
            label = "rankGlint"
        )
        if (rankGlintAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 3.dp, color = Color(0xFFFACC15).copy(alpha = rankGlintAlpha))
            )
        }

        // Retracting Anamorphic Letterbox Cinema Bars during 3-2-1 countdown & wreck/busted slow-mo
        val cinemaBarsActive = !overlayActive && (state.countdownTimer > 0.05f || state.wreckSlowMo || state.bustedSlowMo)
        val letterboxH by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (cinemaBarsActive) 22.dp else 0.dp,
            animationSpec = tween(320),
            label = "letterboxBars"
        )
        if (letterboxH > 0.5.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(letterboxH)
                    .background(Color(0xE805070B))
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(letterboxH)
                    .background(Color(0xE805070B))
            )
        }

        // Delicate tapered radial speed streaks starting smoothly above 55 MPH (warm golden-white, cyan on Nitro)
        if (!state.calmMode && !overlayActive && (state.playerSpeed > 55f || state.isNitroActive)) {
            RadialSpeedLinesOverlay(
                speedMph = if (state.isNitroActive) (state.playerSpeed + 28f) else state.playerSpeed,
                isNitro = state.isNitroActive,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Active Nitro boost subtle cyan peripheral edge glow (or warm gold shimmer when drafting a Heavy Truck!)
        if (state.isNitroActive && !overlayActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 3.dp, color = RashCyan.copy(alpha = 0.42f))
            )
        } else if (state.drafting && !overlayActive) {
            val draftCol = if (state.draftingHeavyTruck) Color(0xFFFACC15) else RashCyan
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = if (state.draftingHeavyTruck) 3.dp else 2.dp, color = draftCol.copy(alpha = 0.34f))
            )
        }

        // Crimson damage flash peripheral vignette
        if (state.damageFlashAlpha > 0.02f) {
            val dmgAlpha = state.damageFlashAlpha.coerceIn(0f, 0.72f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0xFFEF4444).copy(alpha = dmgAlpha * 0.55f))
                        )
                    )
            )
        }

        // Emerald heal flash peripheral vignette on Health Pill repair
        if (state.healFlashAlpha > 0.02f) {
            val healAlpha = state.healFlashAlpha.coerceIn(0f, 0.72f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.Transparent, Color(0xFF22C55E).copy(alpha = healAlpha * 0.45f))
                        )
                    )
            )
        }

        // Police strobe border pulse during close bust pursuit or BUSTED slow-mo
        if ((state.bustedSlowMo || state.bustMeter > 0.30f) && !overlayActive) {
            val bustPulse = rememberInfiniteTransition(label = "bustScreenStrobe")
            val bustFlashColor by bustPulse.animateColor(
                initialValue = Color(0x55EF4444),
                targetValue = Color(0x553B82F6),
                animationSpec = infiniteRepeatable(tween(180), RepeatMode.Reverse),
                label = "bustVignetteColor"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 4.dp, color = bustFlashColor)
            )
        }

        // Safe-area non-overlapping landscape HUD chrome:
        // Top-Left: Speedometer + Vehicle Integrity + Exit Sign (+ PIP/alerts stacked beneath)
        // Top-Center: Lap/Sector Pill + 3-Level Police Heat & Bust Meter
        // Top-Right: Mute + Pause + Pro Curved Car-Nav GPS
        if (!overlayActive) {
            Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            // ── TOP-LEFT: Fused Speedometer + Integrity Hairline + Exit Sign ──
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                        color = GlassSurface,
                        border = BorderStroke(0.9.dp, if (state.isNitroActive) RashCyan.copy(alpha = 0.85f) else GlassBorder),
                        modifier = Modifier
                            .widthIn(min = 178.dp)
                            .testTag("hud_speedometer_card")
                    ) {
                        Column(
                            modifier = Modifier.width(178.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "${curTrack.displaySpeed(state.playerSpeed)}",
                                        style = MaterialTheme.typography.headlineMedium.merge(NumericTextStyle).copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 27.sp,
                                            fontWeight = FontWeight.Black,
                                            lineHeight = 27.sp
                                        ),
                                        color = if (state.isNitroActive) RashCyan else Color.White,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = curTrack.speedUnitLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 9.sp,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = Color(0xFFFFD8A8),
                                        maxLines = 1,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(18.dp)
                                        .background(Color.White.copy(alpha = 0.22f))
                                )

                                DashboardSignalArrows(
                                    activeSignal = trap.activeSignal,
                                    blinkOn = trap.signalBlinkOn
                                )
                            }

                            DashboardTachometerBar(
                                rpm = state.rpm,
                                shiftFlash = state.shiftFlash,
                                isCountdown = state.countdownTimer > 0f,
                                gear = state.gear,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                            )

                            // Slim segmented vehicle integrity hairline fused into bottom of speedometer pill
                            VehicleIntegrityHairline(
                                hp = state.playerHp,
                                maxHp = state.playerMaxHp
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = state.comboCount >= 1 && state.comboTimer > 0f,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        val comboAccent = if (state.comboCount >= 3) Color(0xFFFACC15) else Color(0xFF4ADE80)
                        Surface(
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                            color = GlassSurface,
                            border = BorderStroke(1.0.dp, comboAccent.copy(alpha = 0.85f)),
                            modifier = Modifier.testTag("hud_combo_badge")
                        ) {
                            Text(
                                text = "x${state.comboCount}",
                                style = MaterialTheme.typography.labelLarge.merge(NumericTextStyle).copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black
                                ),
                                color = comboAccent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                if (state.countdownTimer <= 0f) {
                    HighwayExitOverheadSign(state = state)
                    PettyDriverReactionPip(pip = trap.reactionPip)
                    ExitResultBadge(stamp = trap.exitStamp)
                }
            }

            // ── TOP-CENTER: Always-Visible Race Position + Lap/Sector Pill + Drift & Turn Alerts ──
            Column(
                modifier = Modifier.align(Alignment.TopCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RacePositionBadge(state = state)
                    LapAndSectorPill(state = state)
                }
                CinemaProgressHairline(
                    state = state,
                    modifier = Modifier.width(196.dp)
                )
                if (state.countdownTimer <= 0f) {
                    DriftAngleChip(state = state)
                    PriorityStatusSlot(state = state)
                    if (state.upcomingFork != null) {
                        JunctionChoiceBanner(state = state)
                    } else if (state.upcomingTurnLabel != null) {
                        SharpTurnAlertPill(state = state)
                    }
                }
            }

            // ── TOP-RIGHT: Circular Glass Mute + Pause + Compact Borderless Car-Nav GPS ──
            Column(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onCycleCamera,
                        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                        color = GlassSurface,
                        border = BorderStroke(0.9.dp, GlassBorder),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("camera_cycle_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Videocam,
                                contentDescription = "Switch camera angle",
                                tint = RashCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = state.cameraView.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.6.sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                    }
                    RaceMuteToggleButton(
                        muted = isAudioMuted,
                        onToggle = onToggleMute
                    )
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
                        color = GlassSurface,
                        border = BorderStroke(0.9.dp, GlassBorder)
                    ) {
                        IconButton(
                            onClick = onTogglePause,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("rash_pause_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pause,
                                contentDescription = "Pause",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }

                if (state.countdownTimer <= 0f) {
                    SignalTrapDashboardGps(
                        state = state,
                        onExpandMap = { showExpandedMap = true }
                    )
                }
            }
        }
        }

        if (showExpandedMap && !overlayActive) {
            ExpandedCircuitMapModal(
                state = state,
                trackName = curTrack.name,
                accentColor = curTrack.accent,
                onDismiss = { showExpandedMap = false }
            )
        }

        // ── CENTER: 3-2-1 Countdown ──
        if (state.countdownTimer > 0f) {
            val secs = state.countdownTimer.toInt().coerceAtLeast(0) + 1
            Surface(
                shape = CutCornerShape(topEnd = 18.dp, bottomStart = 18.dp),
                color = GlassSurface,
                border = BorderStroke(2.2.dp, Color(0xFFFACC15)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 26.dp)
                    .testTag("countdown_badge")
            ) {
                Text(
                    text = if (state.countdownTimer < 0.35f) "GO!" else "$secs",
                    style = MaterialTheme.typography.displayMedium.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 46.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = if (state.countdownTimer < 0.35f) Color(0xFF4ADE80) else Color(0xFFFACC15),
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 10.dp)
                )
            }
        }

        // ── UPPER-HORIZON CLEAR ZONE: Whisper-clean cinema caption toast ──
        AnimatedVisibility(
            visible = !overlayActive && state.countdownTimer <= 0f && state.eventBanner != null && !state.wreckSlowMo && !state.bustedSlowMo && state.overlay == RashOverlay.None,
            enter = fadeIn(tween(180)) + slideInVertically(initialOffsetY = { -it / 2 }),
            exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { -it / 2 }),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                .padding(top = 92.dp)
        ) {
            val title = state.eventBanner ?: return@AnimatedVisibility
            val sub = state.eventBannerSub
            Surface(
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                color = GlassSurface.copy(alpha = 0.72f),
                border = BorderStroke(0.9.dp, state.eventBannerColor.copy(alpha = 0.78f)),
                modifier = Modifier.testTag("hud_event_toast")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.5.sp,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = state.eventBannerColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!sub.isNullOrBlank()) {
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 9.sp,
                                letterSpacing = 0.9.sp
                            ),
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // ── FLOATING CINEMA POPUPS (clean hairline pills well above the hero car) ──
        if (!overlayActive && state.popups.isNotEmpty() && state.countdownTimer <= 0f) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    .padding(top = 136.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                state.popups.takeLast(2).forEach { popup ->
                    key(popup.id) {
                        val fade = (1f - (popup.age / 1.45f)).coerceIn(0f, 1f)
                        Surface(
                            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                            color = GlassSurface.copy(alpha = 0.62f * fade),
                            border = BorderStroke(0.8.dp, popup.color.copy(alpha = fade * 0.85f))
                        ) {
                            Text(
                                text = popup.text,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 11.5.sp,
                                    letterSpacing = 1.1.sp,
                                    fontWeight = FontWeight.Black
                                ),
                                color = popup.color.copy(alpha = fade),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // ── BOTTOM GLASSMORPHIC CONTROLS (honors steerMode, handedness, scale, opacity & Y offsets) ──
        if (!overlayActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                val steerAlign = if (isLefty) Alignment.BottomEnd else Alignment.BottomStart
                val pedalsAlign = if (isLefty) Alignment.BottomStart else Alignment.BottomEnd
                val pedalOpacity = (hudOpacity * 0.68f).coerceIn(0.45f, 0.76f)
                val btnHeight = (54f * ctrlScale.coerceIn(0.90f, 1.12f)).coerceAtLeast(48f).dp
                val gasHeight = (60f * ctrlScale.coerceIn(0.90f, 1.12f)).coerceAtLeast(52f).dp

                // Steering zone (Analog Joystick / Dual Thumb Pads / Tilt Bar)
                Box(
                    modifier = Modifier
                        .align(steerAlign)
                        .offset(y = cfg.steerYOffsetDp.dp)
                ) {
                    when (cfg.steerMode) {
                        RashSteerMode.JOYSTICK -> {
                            AnalogSteerJoystick(
                                style = cfg.joystickStyle,
                                deadzone = cfg.steerDeadzone,
                                brakePullEnabled = cfg.joystickBrakePull,
                                isBraking = state.isBraking,
                                isNitroActive = state.isNitroActive,
                                hudOpacity = hudOpacity,
                                padSize = (118f * ctrlScale).coerceIn(96f, 144f).dp,
                                onMove = onJoystickMove,
                                onRelease = onJoystickRelease,
                                modifier = Modifier.testTag("rash_analog_joystick")
                            )
                        }
                        RashSteerMode.BUTTONS -> {
                            val padW = (68f * ctrlScale).coerceIn(58f, 82f).dp
                            val padH = (56f * ctrlScale).coerceAtLeast(48f).dp
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                RashSteerPad(
                                    isLeft = true,
                                    active = state.steerButtonDir < -0.1f,
                                    hudOpacity = pedalOpacity,
                                    onPress = { onSteerButton(-1f) },
                                    onRelease = onSteerRelease,
                                    modifier = Modifier
                                        .size(width = padW, height = padH)
                                        .testTag("rash_steer_left")
                                )
                                RashSteerPad(
                                    isLeft = false,
                                    active = state.steerButtonDir > 0.1f,
                                    hudOpacity = pedalOpacity,
                                    onPress = { onSteerButton(1f) },
                                    onRelease = onSteerRelease,
                                    modifier = Modifier
                                        .size(width = padW, height = padH)
                                        .testTag("rash_steer_right")
                                )
                            }
                        }
                        RashSteerMode.TILT -> {
                            TiltSteerHudWidget(
                                liveTiltDeg = state.liveTiltDeg,
                                zeroOffsetDeg = cfg.tiltZeroOffsetDeg,
                                invertTilt = cfg.invertTilt,
                                hudOpacity = hudOpacity,
                                onCalibrate = onCalibrateTiltZero
                            )
                        }
                    }
                }

                // Boss Duel HP Indicator (on Regional Finale Boss Races)
                if (state.isBossRace && !state.bossName.isNullOrBlank()) {
                    Surface(
                        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                        color = GlassSurface,
                        border = BorderStroke(1.dp, RashCrimson.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 112.dp)
                            .widthIn(min = 180.dp, max = 260.dp)
                            .testTag("race_boss_bar")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "BOSS: ${state.bossName}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                    color = RashGold
                                )
                                Text(
                                    text = "${state.bossHp.toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                    color = RashCrimson
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (state.bossHp / 100f).coerceIn(0f, 1f) },
                                color = RashCrimson,
                                trackColor = Color.Black.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(CutCornerShape(2.dp))
                            )
                        }
                    }
                }

                // Live First-Time User Signal-Trap Coach Strip
                if (!state.tutorialCompleted && state.ftueStep < 3) {
                    val (stepTitle, stepBody) = when (state.ftueStep) {
                        0 -> "TIP 1/3 • SIGNAL TO BAIT BLOCKERS" to "Tap L/R Signals above Gas to fool blockers & gain N2O!"
                        1 -> "TIP 2/3 • TAKE THE 5TH-LANE EXIT" to "Follow overhead Exit gantries for cash & streak boosts!"
                        else -> "TIP 3/3 • SIDE-RAM RIVALS" to "Tap RAM when hugging rivals or stubborn blockers to clear a lane!"
                    }
                    Surface(
                        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                        color = Color(0xCC0C1524),
                        border = BorderStroke(1.2.dp, RashCyan.copy(alpha = 0.85f)),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 18.dp)
                            .widthIn(max = 320.dp)
                            .testTag("race_ftue_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stepTitle,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                    color = RashCyan,
                                    maxLines = 1
                                )
                                Text(
                                    text = stepBody,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = TextPrimary,
                                    maxLines = 2
                                )
                            }
                            Surface(
                                onClick = if (state.ftueStep >= 2) onDismissFtue else onAdvanceFtue,
                                shape = CutCornerShape(6.dp),
                                color = RashCyan,
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = if (state.ftueStep >= 2) "GOT IT" else "NEXT",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color(0xFF06101B),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }

                // Signal toggles + Side-Ram + N2O / Brake / Gas pedal cluster
                Column(
                    modifier = Modifier
                        .align(pedalsAlign)
                        .offset(y = cfg.actionYOffsetDp.dp),
                    horizontalAlignment = if (isLefty) Alignment.Start else Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val ramHot = state.canStrikeLeft || state.canStrikeRight
                        RamActionPad(
                            weaponLabel = state.equippedWeapon.displayName,
                            hot = ramHot,
                            activeAnim = state.attackAnim > 0.25f,
                            onTriggerRam = onTriggerRam
                        )
                        SignalTrapTurnBar(
                            activeSignal = trap.activeSignal,
                            blinkOn = trap.signalBlinkOn,
                            baitedCount = trap.baitedCount,
                            blockerCount = trap.activeBlockerCount,
                            onToggleSignal = onToggleSignal
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        val nitroBtn = @Composable {
                            NitroPedalButton(
                                nitroFuel = state.nitroFuel,
                                isNitroActive = state.isNitroActive,
                                onSetNitro = onSetNitro,
                                modifier = Modifier.size(width = 78.dp, height = btnHeight)
                            )
                        }
                        val brakeBtn = @Composable {
                            RashBrakeButton(
                                isBraking = state.isBraking,
                                hudOpacity = pedalOpacity,
                                onSetBrake = onSetBrake,
                                modifier = Modifier.size(width = 82.dp, height = btnHeight)
                            )
                        }
                        val gasBtn = @Composable {
                            GasPedalButton(
                                isGasActive = state.isGasActive,
                                onSetGas = onSetGas,
                                modifier = Modifier.size(width = 94.dp, height = gasHeight)
                            )
                        }
                        if (isLefty) {
                            gasBtn()
                            brakeBtn()
                            nitroBtn()
                        } else {
                            nitroBtn()
                            brakeBtn()
                            gasBtn()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RamActionPad(
    weaponLabel: String,
    hot: Boolean,
    activeAnim: Boolean,
    onTriggerRam: () -> Unit
) {
    val bg = when {
        activeAnim -> RashAmber.copy(alpha = 0.86f)
        hot -> RashAmber.copy(alpha = 0.42f)
        else -> GlassSurface
    }
    val border = if (hot || activeAnim) RashAmber else GlassBorder
    Surface(
        onClick = onTriggerRam,
        shape = NitroPaddleShape,
        color = bg,
        border = BorderStroke(1.2.dp, border),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag("race_ram_button")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SportsMartialArts,
                contentDescription = "Side ram or bash",
                tint = if (activeAnim) Color(0xFF140C00) else RashAmber,
                modifier = Modifier.size(16.dp)
            )
            Column {
                Text(
                    text = "RAM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (activeAnim) Color(0xFF140C00) else TextPrimary
                )
                Text(
                    text = weaponLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = if (activeAnim) Color(0xFF140C00) else TextSecondary,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Tactile multi-touch glowing cyan N2O Nitro trigger with live animated fuel fill bar.
 */
@Composable
private fun NitroPedalButton(
    nitroFuel: Float,
    isNitroActive: Boolean,
    onSetNitro: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val fuel = nitroFuel.coerceIn(0f, 1f)
    val hasFuel = fuel > 0.04f
    val pressScale by animateFloatAsState(
        targetValue = if (isNitroActive) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "nitroScale"
    )
    Surface(
        shape = NitroPaddleShape,
        color = when {
            isNitroActive -> NitroCyanActive
            hasFuel -> NitroCyanGlass
            else -> Color(0x6E101822)
        },
        border = BorderStroke(
            width = if (isNitroActive) 2.2.dp else 1.4.dp,
            color = when {
                isNitroActive -> Color.White
                hasFuel -> NitroCyanBorder.copy(alpha = 0.88f)
                else -> Color.White.copy(alpha = 0.22f)
            }
        ),
        modifier = modifier
            .scale(pressScale)
            .clip(NitroPaddleShape)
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
            // Subtle rising fuel gauge bar inside the trigger
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(Color.White.copy(alpha = 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fuel)
                        .background(if (isNitroActive) Color.White else NitroCyanBorder)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Nitro boost",
                    tint = when {
                        isNitroActive -> Color.White
                        hasFuel -> NitroCyanBorder
                        else -> Color.White.copy(alpha = 0.35f)
                    },
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = "N2O",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        letterSpacing = 0.8.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = when {
                        isNitroActive -> Color.White
                        hasFuel -> NitroCyanBorder
                        else -> Color.White.copy(alpha = 0.35f)
                    },
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Tactile semi-transparent glassmorphic emerald arcade Gas pedal trigger.
 */
@Composable
private fun GasPedalButton(
    isGasActive: Boolean,
    onSetGas: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val pressScale by animateFloatAsState(
        targetValue = if (isGasActive) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "gasScale"
    )
    Surface(
        shape = GasPaddleShape,
        color = if (isGasActive) GasEmeraldActive else GasEmeraldGlass,
        border = BorderStroke(
            width = if (isGasActive) 2.2.dp else 1.4.dp,
            color = if (isGasActive) Color.White else GasEmeraldBorder.copy(alpha = 0.85f)
        ),
        modifier = modifier
            .scale(pressScale)
            .clip(GasPaddleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onSetGas(true)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) {
                            onSetGas(false)
                            break
                        }
                        ch.consume()
                    }
                }
            }
            .testTag("rash_gas_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconTint = if (isGasActive) Color.White else GasEmeraldBorder
            Canvas(modifier = Modifier.size(18.dp)) {
                val w = size.width
                val h = size.height
                val chevron = Path().apply {
                    moveTo(w * 0.16f, h * 0.62f)
                    lineTo(w * 0.50f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.62f)
                }
                val chevron2 = Path().apply {
                    moveTo(w * 0.22f, h * 0.86f)
                    lineTo(w * 0.50f, h * 0.54f)
                    lineTo(w * 0.78f, h * 0.86f)
                }
                drawPath(chevron, iconTint, style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(chevron2, iconTint.copy(alpha = 0.72f), style = Stroke(width = 2.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "GAS",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 14.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Black
                ),
                color = if (isGasActive) Color.White else GasEmeraldBorder,
                maxLines = 1
            )
        }
    }
}

/**
 * Delicate tapered peripheral radial speed streaks above 55 MPH (warm golden sunset tint, cyan on Nitro).
 */
@Composable
private fun RadialSpeedLinesOverlay(
    speedMph: Float,
    isNitro: Boolean,
    modifier: Modifier = Modifier
) {
    val intensity = ((speedMph - 55f) / 70f).coerceIn(0f, 1f)
    val inf = rememberInfiniteTransition(label = "speedLines")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isNitro) 260 else 360, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "speedLinePhase"
    )
    Canvas(modifier = modifier) {
        val cx = size.width * 0.5f
        val cy = size.height * 0.46f
        val maxR = hypot(cx, cy) * 1.06f
        val lineCount = if (isNitro) 22 else 16
        for (i in 0 until lineCount) {
            val baseAngle = (i.toFloat() / lineCount) * (2.0 * PI)
            val shimmer = ((i * 0.37f + phase) % 1f)
            val innerR = maxR * (0.62f + shimmer * 0.16f)
            val outerR = (innerR + maxR * (0.14f + intensity * 0.16f)).coerceAtMost(maxR)
            val cosA = cos(baseAngle).toFloat()
            val sinA = sin(baseAngle).toFloat()
            val alpha = (0.05f + 0.17f * intensity) * (1f - shimmer * 0.52f)
            val baseColor = when {
                isNitro && i % 2 == 0 -> Color(0xFF67E8F9)
                isNitro -> Color.White
                i % 3 == 0 -> Color(0xFFFFD8A8)
                else -> Color(0xFFFFF7ED)
            }
            drawLine(
                color = baseColor.copy(alpha = alpha),
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * outerR, cy + sinA * outerR),
                strokeWidth = 1.1f + intensity * 1.3f,
                cap = StrokeCap.Round
            )
        }
    }
}

