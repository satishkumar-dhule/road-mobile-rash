package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColor
import androidx.compose.animation.togetherWith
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
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import com.satishkumardhule.apexrash.rash.ExitResultStamp
import com.satishkumardhule.apexrash.rash.GameConstants
import com.satishkumardhule.apexrash.rash.PettyAiState
import com.satishkumardhule.apexrash.rash.PettyReactionPip
import com.satishkumardhule.apexrash.rash.PickupKind
import com.satishkumardhule.apexrash.rash.PolicePursuitState
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.rash.SignalDirection
import com.satishkumardhule.apexrash.rash.TrafficKind
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.util.Locale

private val HighwayGreen = Color(0xCC0D6E45)
private val HighwayGreenBright = Color(0xFF4ADE80)
private val SignalAmber = Color(0xFFF59E0B)
private val SleekGlassBg = Color(0x50080C14)
private val SleekGlassHairline = Color(0x2EFFECD2)
private val GpsMapBg = Color(0x550A101C)
private val GpsMapBlock = Color(0x401A2436)
private val GpsRoadFill = Color(0x991E2D45)

/**
 * Overhead stylized green highway exit sign showing live distance countdown (450m -> 200m -> 50m).
 */
@Composable
fun HighwayExitOverheadSign(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val ex = state.signalTrap.exitObjective ?: return
    val distM = state.signalTrap.exitDistanceM
    if (distM > 520) return
    val urgent = distM <= 120
    val borderColor = if (urgent) Color(0xFFE3F24A) else Color.White.copy(alpha = 0.94f)
    val sideArrow = if (ex.isRightSide) "↘" else "↙"

    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = HighwayGreen,
        border = BorderStroke(1.0.dp, if (urgent) borderColor else SleekGlassHairline),
        modifier = modifier
            .widthIn(min = 176.dp, max = 204.dp)
            .testTag("signal_trap_exit_sign")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = CutCornerShape(3.dp),
                    color = Color(0xFFFACC15)
                ) {
                    Text(
                        text = "EXIT ${ex.exitNumber}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black
                        ),
                        color = RashVoid,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                    )
                }
                Text(
                    text = ex.exitName,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (urgent) "$sideArrow EXIT NOW • ${distM}M" else "KEEP ${if (ex.isRightSide) "RIGHT" else "LEFT"} • ${distM}M $sideArrow",
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                ),
                color = if (urgent) Color(0xFFE3F24A) else Color(0xFFECFDF5),
                maxLines = 1
            )
        }
    }
}

/**
 * Classic top-bar dashboard turn signal indicator arrows (blinking green).
 */
@Composable
fun DashboardSignalArrows(
    activeSignal: SignalDirection,
    blinkOn: Boolean,
    modifier: Modifier = Modifier
) {
    val leftLit = activeSignal == SignalDirection.LEFT && blinkOn
    val rightLit = activeSignal == SignalDirection.RIGHT && blinkOn
    val leftScale by animateFloatAsState(
        targetValue = if (leftLit) 1.14f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "dashLeftArrow"
    )
    val rightScale by animateFloatAsState(
        targetValue = if (rightLit) 1.14f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "dashRightArrow"
    )
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .scale(leftScale)
                .clip(CircleShape)
                .background(if (leftLit) Color(0xFF22C55E).copy(alpha = 0.28f) else Color.Transparent)
                .testTag("dash_signal_left_indicator")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Left turn indicator",
                tint = when {
                    leftLit -> HighwayGreenBright
                    activeSignal == SignalDirection.LEFT -> HighwayGreen.copy(alpha = 0.72f)
                    else -> Color.White.copy(alpha = 0.22f)
                },
                modifier = Modifier.size(20.dp)
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .scale(rightScale)
                .clip(CircleShape)
                .background(if (rightLit) Color(0xFF22C55E).copy(alpha = 0.28f) else Color.Transparent)
                .testTag("dash_signal_right_indicator")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Right turn indicator",
                tint = when {
                    rightLit -> HighwayGreenBright
                    activeSignal == SignalDirection.RIGHT -> HighwayGreen.copy(alpha = 0.72f)
                    else -> Color.White.copy(alpha = 0.22f)
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Compact tactile Left/Right Turn Signal toggles (>= 48dp touch targets) positioned flush right above GAS.
 */
@Composable
fun SignalTrapTurnBar(
    activeSignal: SignalDirection,
    blinkOn: Boolean,
    baitedCount: Int,
    blockerCount: Int,
    onToggleSignal: (SignalDirection) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TurnSignalPad(
            isLeft = true,
            active = activeSignal == SignalDirection.LEFT,
            lit = activeSignal == SignalDirection.LEFT && blinkOn,
            onClick = { onToggleSignal(SignalDirection.LEFT) },
            tag = "signal_left_button"
        )

        TurnSignalPad(
            isLeft = false,
            active = activeSignal == SignalDirection.RIGHT,
            lit = activeSignal == SignalDirection.RIGHT && blinkOn,
            onClick = { onToggleSignal(SignalDirection.RIGHT) },
            tag = "signal_right_button"
        )
    }
}

@Composable
internal fun TurnSignalPad(
    isLeft: Boolean,
    active: Boolean,
    lit: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (lit) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "signalPulse"
    )
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = when {
            lit -> SignalAmber
            active -> Color(0x9E784905)
            else -> Color(0x6E101822)
        },
        border = BorderStroke(
            width = if (active) 2.dp else 1.3.dp,
            color = when {
                lit -> Color(0xFFFFF1A8)
                active -> SignalAmber
                else -> SignalAmber.copy(alpha = 0.72f)
            }
        ),
        modifier = Modifier
            .size(width = 56.dp, height = 48.dp)
            .scale(scale)
            .clip(CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp))
            .pointerInput(onClick) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val up = waitForUpOrCancellation()
                    if (up != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                }
            }
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isLeft) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = if (isLeft) "Toggle left turn signal" else "Toggle right turn signal",
                tint = if (lit) Color(0xFF1A1203) else if (active) Color(0xFFFDE68A) else SignalAmber,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

/**
 * Pro Car-Nav GPS display rendering the live curved highway spline (`navCurvePreview`),
 * cyan route guidance corridor, bypass exit fork, finish arch gate, glowing Nitro pickups,
 * Petty Blocker rings, and pulsing Red/Blue Police interceptor blips.
 */
@Composable
fun SignalTrapDashboardGps(
    state: RashUiState,
    modifier: Modifier = Modifier,
    onExpandMap: (() -> Unit)? = null
) {
    val trap = state.signalTrap
    val ex = trap.exitObjective
    val distM = trap.exitDistanceM
    val showExit = ex != null && distM in 0..520
    val hasActivePolice = state.policeUnits.any {
        it.state != PolicePursuitState.EVADED && it.state != PolicePursuitState.WRECKED
    }
    val policeFlashColor: Color = if (hasActivePolice) {
        val policeTransition = rememberInfiniteTransition(label = "gpsPolicePulse")
        val p by policeTransition.animateColor(
            initialValue = Color(0xFFEF4444),
            targetValue = Color(0xFF3B82F6),
            animationSpec = infiniteRepeatable(tween(210), RepeatMode.Reverse),
            label = "policeDotColor"
        )
        p
    } else {
        Color(0xFFEF4444)
    }

    val borderCol = when {
        state.isRerouting -> SignalAmber.copy(alpha = 0.78f)
        hasActivePolice -> policeFlashColor.copy(alpha = 0.85f)
        showExit && distM < 140 -> HighwayGreenBright.copy(alpha = 0.82f)
        else -> SleekGlassHairline
    }

    val loopPoints = remember(state.selectedTrackIndex, state.segments.size) {
        buildNormalizedCircuitLoop(state.selectedTrackIndex, state.segments, sampleCount = 96)
    }
    val accentCol = when {
        hasActivePolice -> policeFlashColor
        showExit -> HighwayGreenBright
        else -> RashCyan
    }
    val oppCount = state.traffic.count { it.aiState != PettyAiState.WRECKED } +
        state.rivals.count { !it.wrecked && !it.isCop }

    Surface(
        onClick = { onExpandMap?.invoke() },
        enabled = onExpandMap != null,
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
        color = SleekGlassBg,
        border = BorderStroke(width = 0.9.dp, color = borderCol),
        modifier = modifier
            .width(172.dp)
            .height(108.dp)
            .testTag("signal_trap_gps")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        state.isRerouting -> "MAP • REROUTE"
                        showExit -> "CIRCUIT • EXIT ${ex.exitNumber}"
                        else -> "CIRCUIT • $oppCount CARS"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.2.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = when {
                        state.isRerouting -> SignalAmber
                        showExit -> HighwayGreenBright
                        else -> RashCyan
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(modifier = Modifier.width(4.dp))
                val hdrDist = if (showExit) distM else state.navDistanceM
                Text(
                    text = if (hdrDist > 0) "${hdrDist}M" else "L${state.currentLap}",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontSize = 8.8.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (showExit && distM < 120) Color(0xFFE3F24A) else Color.White,
                    maxLines = 1
                )
            }

            CompleteCircuitRadarCanvas(
                loopPoints = loopPoints,
                state = state,
                isExpanded = false,
                accentColor = accentCol,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(CutCornerShape(4.dp))
            )

            // Bottom live nav instruction pill (Rerouting / Take Exit / Tap for Full Map)
            val navBarBg = when {
                state.isRerouting -> Color(0xD97C2D12)
                showExit -> HighwayGreen.copy(alpha = 0.92f)
                else -> Color(0xCC132038)
            }
            val navTextColor = when {
                state.isRerouting -> Color(0xFFFDE68A)
                showExit -> Color.White
                else -> RashCyan
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CutCornerShape(4.dp))
                    .background(navBarBg)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
                    .testTag("gps_nav_instruction"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (showExit) Icons.Rounded.TurnRight else Icons.Rounded.Navigation,
                    contentDescription = null,
                    tint = if (state.isRerouting) SignalAmber else if (showExit) HighwayGreenBright else RashCyan,
                    modifier = Modifier.size(11.dp)
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = state.navInstruction,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 7.8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.2.sp,
                        lineHeight = 9.sp
                    ),
                    color = navTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 1.8-second animated Picture-in-Picture (PIP) card showcasing the Petty Blocker driver's reaction.
 */
@Composable
fun PettyDriverReactionPip(
    pip: PettyReactionPip?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = pip != null,
        enter = fadeIn() + slideInHorizontally(initialOffsetX = { -it / 2 }),
        exit = fadeOut() + slideOutHorizontally(targetOffsetX = { -it / 2 }),
        modifier = modifier
    ) {
        val current = pip ?: return@AnimatedVisibility
        val accent = if (current.isBaited) RashCyan else SignalAmber
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = RashVoid.copy(alpha = 0.94f),
            border = BorderStroke(1.4.dp, accent),
            modifier = Modifier
                .widthIn(min = 184.dp, max = 204.dp)
                .testTag("petty_reaction_pip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Stylized mid-poly commuter driver gripping steering wheel inside car window frame
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(current.carColor.copy(alpha = 0.30f))
                ) {
                    Canvas(modifier = Modifier.size(32.dp)) {
                        val w = size.width
                        val h = size.height
                        drawCircle(accent, w * 0.46f, Offset(w * 0.5f, h * 0.5f), style = Stroke(width = 2f))
                        // Shoulders inside cabin
                        drawArc(
                            color = current.carColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = true,
                            topLeft = Offset(w * 0.16f, h * 0.62f),
                            size = Size(w * 0.68f, h * 0.42f)
                        )
                        // Head silhouette
                        drawCircle(Color(0xFFF3C6A5), w * 0.23f, Offset(w * 0.5f, h * 0.37f))
                        // Scowling brows / baited shocked face
                        if (current.isBaited) {
                            drawCircle(RashVoid, 2.5f, Offset(w * 0.41f, h * 0.35f))
                            drawCircle(RashVoid, 2.5f, Offset(w * 0.59f, h * 0.35f))
                            drawCircle(RashVoid, 3.0f, Offset(w * 0.50f, h * 0.49f), style = Stroke(width = 1.6f))
                        } else {
                            drawLine(RashVoid, Offset(w * 0.35f, h * 0.30f), Offset(w * 0.47f, h * 0.35f), 2.3f)
                            drawLine(RashVoid, Offset(w * 0.65f, h * 0.30f), Offset(w * 0.53f, h * 0.35f), 2.3f)
                            drawLine(RashVoid, Offset(w * 0.40f, h * 0.48f), Offset(w * 0.60f, h * 0.46f), 2.1f)
                        }
                        // Steering wheel rim + spoke
                        val wheelCenter = Offset(w * 0.5f, h * 0.76f)
                        val wheelR = w * 0.25f
                        drawCircle(Color(0xFF1E293B), wheelR, wheelCenter, style = Stroke(width = 3.2f))
                        drawCircle(Color(0xFF475569), wheelR * 0.32f, wheelCenter)
                        drawLine(Color(0xFF334155), Offset(w * 0.28f, h * 0.76f), Offset(w * 0.72f, h * 0.76f), 2.0f)
                        // White-knuckle hands gripping the wheel
                        drawCircle(Color(0xFFF3C6A5), w * 0.085f, Offset(w * 0.26f, h * 0.72f))
                        drawCircle(Color(0xFFF3C6A5), w * 0.085f, Offset(w * 0.74f, h * 0.72f))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = if (current.isBaited) "BAITED!" else "PETTY DRIVER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 8.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = accent,
                        maxLines = 1
                    )
                    Text(
                        text = "\"${current.driverLine}\"",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 9.5.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Punchy post-exit merge rating pill (CLEAN MERGE / AGGRESSIVE CUT / MISSED EXIT).
 */
@Composable
fun ExitResultBadge(
    stamp: ExitResultStamp?,
    modifier: Modifier = Modifier
) {
    val cur = stamp ?: return
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = RashVoid.copy(alpha = 0.92f),
        border = BorderStroke(1.4.dp, cur.quality.accent),
        modifier = modifier
            .widthIn(min = 184.dp)
            .testTag("exit_result_stamp")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = cur.quality.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                ),
                color = cur.quality.accent,
                maxLines = 1
            )
            Text(
                text = if (cur.cashDelta >= 0) "+$${cur.cashDelta}" else "-$${-cur.cashDelta}",
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact Top-Center motorsport glass pill showing Lap progress (1/3 or Endless),
 * live lap timer, and 3 sector status pips (S1-S3).
 */
@Composable
fun LapAndSectorPill(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val totalSecs = state.lapTimeSec.coerceAtLeast(0f)
    val mins = (totalSecs / 60f).toInt()
    val secs = totalSecs % 60f
    val formattedLap = String.format(Locale.US, "%d:%04.1f", mins, secs)
    val lapText = if (state.endlessMode) "LAP ${state.currentLap} • ∞" else "LAP ${state.currentLap}/${state.totalLaps}"

    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = SleekGlassBg,
        border = BorderStroke(0.9.dp, if (state.endlessMode) RashCyan.copy(alpha = 0.60f) else SleekGlassHairline),
        modifier = modifier.testTag("hud_lap_sector_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = lapText,
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp
                ),
                color = if (state.endlessMode) RashCyan else Color.White,
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(12.dp)
                    .background(Color.White.copy(alpha = 0.24f))
            )
            Text(
                text = formattedLap,
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = RashGold,
                maxLines = 1
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (s in 1..3) {
                    val lit = s <= state.sectorIndex
                    val active = s == state.sectorIndex
                    Box(
                        modifier = Modifier
                            .size(width = 11.dp, height = 5.dp)
                            .clip(CutCornerShape(1.5.dp))
                            .background(
                                when {
                                    active -> RashCyan
                                    lit -> HighwayGreenBright
                                    else -> Color.White.copy(alpha = 0.18f)
                                }
                            )
                    )
                }
            }
        }
    }
}

/**
 * Always-visible motorsport glass race position badge (e.g. P3 / 8) with podium accent colors.
 */
@Composable
fun RacePositionBadge(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val total = state.totalRacers.coerceAtLeast(1)
    val pos = state.position.coerceIn(1, total)
    val accent = when (pos) {
        1 -> RashGold
        2 -> Color(0xFFE2E8F0)
        3 -> Color(0xFFDF8B54)
        else -> RashCyan
    }

    var lastPos by remember { androidx.compose.runtime.mutableIntStateOf(pos) }
    var rankDelta by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(pos) {
        if (pos != lastPos && state.countdownTimer <= 0f) {
            rankDelta = lastPos - pos // positive = climbed up!
            lastPos = pos
            kotlinx.coroutines.delay(1400L)
            rankDelta = 0
        } else {
            lastPos = pos
        }
    }
    val deltaColor = if (rankDelta > 0) HighwayGreenBright else RashCrimson

    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = SleekGlassBg,
        border = BorderStroke(
            0.9.dp,
            when {
                rankDelta > 0 -> HighwayGreenBright.copy(alpha = 0.90f)
                rankDelta < 0 -> RashCrimson.copy(alpha = 0.85f)
                else -> accent.copy(alpha = if (pos <= 3) 0.88f else 0.50f)
            }
        ),
        modifier = modifier.testTag("hud_race_position_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "P",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accent.copy(alpha = 0.85f),
                maxLines = 1
            )
            AnimatedContent(
                targetState = pos,
                transitionSpec = {
                    fadeIn(tween(140)) togetherWith fadeOut(tween(120))
                },
                label = "racePositionDigit"
            ) { p ->
                Text(
                    text = "$p",
                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = accent,
                    maxLines = 1
                )
            }
            Text(
                text = "/$total",
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White.copy(alpha = 0.72f),
                maxLines = 1
            )
            if (rankDelta != 0) {
                Text(
                    text = if (rankDelta > 0) "▲" else "▼",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = deltaColor,
                    maxLines = 1,
                    modifier = Modifier.padding(start = 2.dp)
                )
            }
        }
    }
}

/**
 * Ultra-thin 2.5dp widescreen cinema race progress bar showing player & all rival positions.
 */
@Composable
fun CinemaProgressHairline(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val totalDist = state.trackLength.coerceAtLeast(GameConstants.LAP_LENGTH_M)
    Canvas(
        modifier = modifier
            .height(6.dp)
            .fillMaxWidth()
    ) {
        val midY = size.height * 0.5f
        val barH = 2.dp.toPx()
        // Subtle track baseline
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(0f, midY - barH * 0.5f),
            size = Size(size.width, barH),
            cornerRadius = CornerRadius(barH, barH)
        )
        // Player progress fill
        val pFrac = (state.playerZ / totalDist).coerceIn(0f, 1f)
        drawRoundRect(
            color = RashCyan.copy(alpha = 0.72f),
            topLeft = Offset(0f, midY - barH * 0.5f),
            size = Size(size.width * pFrac, barH),
            cornerRadius = CornerRadius(barH, barH)
        )
        // Independent rival position ticks
        for (i in state.rivals.indices) {
            val r = state.rivals[i]
            if (r.isCop) continue
            val rFrac = (r.z / totalDist).coerceIn(0f, 1f)
            drawCircle(
                color = r.bikeColor.copy(alpha = 0.90f),
                radius = 2.0.dp.toPx(),
                center = Offset(size.width * rFrac, midY)
            )
        }
        // Player hero dot
        drawCircle(
            color = Color.White,
            radius = 3.0.dp.toPx(),
            center = Offset(size.width * pFrac, midY)
        )
    }
}

/**
 * AAA Broadcast GT-style LED segmented tachometer bar with Launch Zone indicator and gear badge.
 */
@Composable
fun DashboardTachometerBar(
    rpm: Float,
    shiftFlash: Float,
    isCountdown: Boolean,
    gear: Int,
    modifier: Modifier = Modifier
) {
    val segCount = 10
    val activeSegs = (rpm.coerceIn(0f, 1f) * segCount).toInt()
    val isShiftFlashing = shiftFlash > 0.05f

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Gear badge
            Surface(
                shape = CutCornerShape(topEnd = 4.dp, bottomStart = 4.dp),
                color = if (isShiftFlashing) Color.White.copy(alpha = 0.85f) else Color(0x70000000),
                border = BorderStroke(0.6.dp, if (isShiftFlashing) RashCyan else Color(0x35FFFFFF)),
                modifier = Modifier.padding(bottom = 1.dp)
            ) {
                Text(
                    text = "G$gear",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    ),
                    color = if (isShiftFlashing) Color.Black else RashCyan,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }

            // Launch Zone or RPM label
            if (isCountdown) {
                Text(
                    text = if (rpm in 0.72f..0.91f) "★ LAUNCH ZONE ★" else "REV FOR BOOST",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = if (rpm in 0.72f..0.91f) Color(0xFF00F5D4) else Color(0xFFFFD8A8)
                )
            } else {
                Text(
                    text = "${(rpm * 9200).toInt()} RPM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White.copy(alpha = 0.55f)
                )
            }
        }

        // 10-Segment LED bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.5.dp),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            for (idx in 0 until segCount) {
                val isActive = idx < activeSegs
                val isLaunchSweetSpot = isCountdown && idx in 7..8
                val segColor = when {
                    isLaunchSweetSpot && isActive -> Color(0xFF00F5D4)
                    idx >= 8 -> if (isActive) Color(0xFFEF4444) else Color(0x25EF4444)
                    idx >= 6 -> if (isActive) Color(0xFFF59E0B) else Color(0x25F59E0B)
                    else -> if (isActive) Color(0xFF10B981) else Color(0x2510B981)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CutCornerShape(1.dp))
                        .background(segColor)
                )
            }
        }
    }
}

/**
 * Compact live drift slip-angle pill shown when rear tires break traction.
 */
@Composable
fun DriftAngleChip(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.isDrifting,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val deg = kotlin.math.abs(state.driftAngleDeg).toInt().coerceAtLeast(1)
        val charge = state.driftCharge.coerceIn(0f, 1f)
        val chipAccent = if (charge > 0.65f) RashGold else RashAmber
        Surface(
            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
            color = SleekGlassBg,
            border = BorderStroke(1.0.dp, chipAccent.copy(alpha = 0.88f)),
            modifier = Modifier.testTag("hud_drift_chip")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "DRIFT",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.8.sp
                    ),
                    color = chipAccent,
                    maxLines = 1
                )
                Text(
                    text = "${deg}°",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * 3-Level Police Heat badge strip + high-tension pulsing Red/Blue BUSTED proximity bar.
 */
@Composable
fun HeatAndBustHudCluster(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val activeCops = state.policeUnits.count {
        it.state != PolicePursuitState.EVADED && it.state != PolicePursuitState.WRECKED
    }
    val strobeActive = activeCops > 0 || state.bustMeter > 0.02f || state.bustedSlowMo
    val strobeColor: Color = if (strobeActive) {
        val inf = rememberInfiniteTransition(label = "heatBustStrobe")
        val c by inf.animateColor(
            initialValue = RashCrimson,
            targetValue = Color(0xFF3B82F6),
            animationSpec = infiniteRepeatable(tween(180), RepeatMode.Reverse),
            label = "bustStrobe"
        )
        c
    } else {
        RashCrimson
    }
    val heatBorder = when {
        state.heatLevel >= 3 -> RashCrimson
        state.heatLevel == 2 -> SignalAmber
        state.heatLevel == 1 -> RashGold.copy(alpha = 0.8f)
        else -> Color.White.copy(alpha = 0.24f)
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
            color = Color(0x880B1424),
            border = BorderStroke(1.dp, heatBorder),
            modifier = Modifier.testTag("hud_heat_meter")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalPolice,
                    contentDescription = "Police heat level",
                    tint = if (activeCops > 0) strobeColor else heatBorder,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (state.heatLevel > 0) "HEAT ${state.heatLevel}" else "CLEAR",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    ),
                    color = if (state.heatLevel > 0) heatBorder else TextSecondary,
                    maxLines = 1
                )
                for (lvl in 1..3) {
                    val lit = lvl <= state.heatLevel
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = when {
                            !lit -> Color.White.copy(alpha = 0.16f)
                            lvl == 3 -> RashCrimson
                            lvl == 2 -> SignalAmber
                            else -> RashGold
                        },
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.stealthGraceSec > 0.05f,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val secLeft = kotlin.math.ceil(state.stealthGraceSec).toInt().coerceAtLeast(1)
            Surface(
                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                color = Color(0xCC1E1B4B),
                border = BorderStroke(1.2.dp, RashGold),
                modifier = Modifier.testTag("hud_stealth_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = "Stealth radar jammer active",
                        tint = RashGold,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "STEALTH ${secLeft}S",
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.6.sp
                        ),
                        color = RashGold,
                        maxLines = 1
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.bustMeter > 0.02f || state.bustedSlowMo,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val fill = if (state.bustedSlowMo) 1f else state.bustMeter.coerceIn(0f, 1f)
            Surface(
                shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                color = Color(0xDC160910),
                border = BorderStroke(1.3.dp, strobeColor),
                modifier = Modifier
                    .width(164.dp)
                    .testTag("hud_bust_meter")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (state.bustedSlowMo) "BUSTED!" else "PULLING OVER!",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.7.sp
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                        Text(
                            text = "${(fill * 100f).toInt()}%",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = strobeColor,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CutCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fill)
                                .background(strobeColor)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ultra-minimal segmented vehicle integrity hairline fused cleanly along the bottom of the speedometer pill.
 */
@Composable
fun VehicleIntegrityHairline(
    hp: Int,
    maxHp: Int,
    modifier: Modifier = Modifier
) {
    val pct = (hp.toFloat() / maxHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        pct > 0.60f -> HighwayGreenBright
        pct > 0.30f -> Color(0xFFFBBF24)
        else -> Color(0xFFEF4444)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(3.5.dp)
            .testTag("hud_integrity_bar"),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        val segs = 10
        for (i in 0 until segs) {
            val segThresh = i.toFloat() / segs
            val lit = pct > segThresh + 0.01f
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (lit) barColor.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.14f))
            )
        }
    }
}

/**
 * Single priority-ordered top-center status slot so golden-hour sky stays clean and uncluttered.
 * Shows at most ONE highest-urgency active cue at any instant.
 */
private enum class HudPriorityCue {
    NONE,
    BUST,
    REAR_COP,
    BLOCKER,
    STEALTH,
    SHIELD,
    HEAT,
    DRAFT
}

@Composable
fun PriorityStatusSlot(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val cue = when {
        state.bustMeter > 0.02f || state.bustedSlowMo -> HudPriorityCue.BUST
        state.rearPoliceAlertM > 0 -> HudPriorityCue.REAR_COP
        state.signalTrap.activeBlockerCount > 0 -> HudPriorityCue.BLOCKER
        state.stealthGraceSec > 0.05f -> HudPriorityCue.STEALTH
        state.invulnTimer > 0.08f -> HudPriorityCue.SHIELD
        state.heatLevel > 0 -> HudPriorityCue.HEAT
        state.drafting || state.draftCharge > 0.12f -> HudPriorityCue.DRAFT
        else -> HudPriorityCue.NONE
    }

    AnimatedContent(
        targetState = cue,
        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
        label = "priorityStatusSlot",
        modifier = modifier
    ) { activeCue ->
        when (activeCue) {
            HudPriorityCue.NONE -> Spacer(modifier = Modifier.height(0.dp))
            HudPriorityCue.BUST -> {
                val inf = rememberInfiniteTransition(label = "slotBustStrobe")
                val strobe by inf.animateColor(
                    initialValue = RashCrimson,
                    targetValue = Color(0xFF3B82F6),
                    animationSpec = infiniteRepeatable(tween(180), RepeatMode.Reverse),
                    label = "slotBustCol"
                )
                val fill = if (state.bustedSlowMo) 1f else state.bustMeter.coerceIn(0f, 1f)
                Surface(
                    shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                    color = Color(0xBA160910),
                    border = BorderStroke(1.1.dp, strobe),
                    modifier = Modifier
                        .width(164.dp)
                        .testTag("hud_bust_meter")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (state.bustedSlowMo) "BUSTED!" else "PULLING OVER!",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.7.sp
                                ),
                                color = Color.White,
                                maxLines = 1
                            )
                            Text(
                                text = "${(fill * 100f).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = strobe,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CutCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(fill)
                                    .background(strobe)
                            )
                        }
                    }
                }
            }
            HudPriorityCue.REAR_COP -> RearPoliceAlertPill(distanceM = state.rearPoliceAlertM)
            HudPriorityCue.BLOCKER -> BlockerLockedAlertPill(visible = true)
            HudPriorityCue.STEALTH -> {
                val secLeft = kotlin.math.ceil(state.stealthGraceSec).toInt().coerceAtLeast(1)
                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = SleekGlassBg,
                    border = BorderStroke(1.0.dp, RashGold.copy(alpha = 0.85f)),
                    modifier = Modifier.testTag("hud_stealth_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = "Stealth radar jammer active",
                            tint = RashGold,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "STEALTH ${secLeft}S",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp
                            ),
                            color = RashGold,
                            maxLines = 1
                        )
                    }
                }
            }
            HudPriorityCue.SHIELD -> ImpactShieldPill(invulnSec = state.invulnTimer)
            HudPriorityCue.HEAT -> {
                val heatBorder = when {
                    state.heatLevel >= 3 -> RashCrimson
                    state.heatLevel == 2 -> SignalAmber
                    else -> RashGold.copy(alpha = 0.8f)
                }
                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = SleekGlassBg,
                    border = BorderStroke(1.0.dp, heatBorder.copy(alpha = 0.85f)),
                    modifier = Modifier.testTag("hud_heat_meter")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalPolice,
                            contentDescription = "Police heat level",
                            tint = heatBorder,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "HEAT ${state.heatLevel}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 8.5.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.6.sp
                            ),
                            color = heatBorder,
                            maxLines = 1
                        )
                        for (lvl in 1..3) {
                            val lit = lvl <= state.heatLevel
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = when {
                                    !lit -> Color.White.copy(alpha = 0.16f)
                                    lvl == 3 -> RashCrimson
                                    lvl == 2 -> SignalAmber
                                    else -> RashGold
                                },
                                modifier = Modifier.size(11.dp)
                            )
                        }
                    }
                }
            }
            HudPriorityCue.DRAFT -> SlipstreamDraftPill(
                drafting = state.drafting,
                draftingHeavyTruck = state.draftingHeavyTruck,
                draftCharge = state.draftCharge
            )
        }
    }
}

/**
 * Sleek vehicle structural integrity gauge (`#4ADE80 -> #FBBF24 -> #EF4444`) below speedometer.
 */
@Composable
fun VehicleIntegrityBar(
    hp: Int,
    maxHp: Int,
    modifier: Modifier = Modifier
) {
    val pct = (hp.toFloat() / maxHp.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val barColor = when {
        pct > 0.60f -> HighwayGreenBright
        pct > 0.30f -> Color(0xFFFBBF24)
        else -> Color(0xFFEF4444)
    }

    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = SleekGlassBg,
        border = BorderStroke(0.9.dp, if (pct <= 0.30f) barColor else SleekGlassHairline),
        modifier = modifier
            .width(184.dp)
            .testTag("hud_integrity_bar")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = "Vehicle integrity",
                tint = barColor,
                modifier = Modifier.size(12.dp)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(6.dp)
                    .clip(CutCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.14f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(pct)
                        .background(barColor)
                )
            }
            Text(
                text = "${(pct * 100f).toInt()}%",
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = barColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Calm cyan badge showing brief post-impact fair-play grace protection against chained pileup hits.
 */
@Composable
fun ImpactShieldPill(
    invulnSec: Float,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = invulnSec > 0.08f,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
            color = Color(0xBB082F49),
            border = BorderStroke(1.1.dp, RashCyan.copy(alpha = 0.85f)),
            modifier = Modifier.testTag("hud_grace_shield_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = "Impact protection active",
                    tint = RashCyan,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "SHIELD ${String.format(Locale.US, "%.1f", invulnSec)}S",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    ),
                    color = RashCyan,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Fair-play rear proximity warning when a pursuing police interceptor is closing from behind.
 */
@Composable
fun RearPoliceAlertPill(
    distanceM: Int,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = distanceM > 0,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val inf = rememberInfiniteTransition(label = "rearCopPulse")
        val accent by inf.animateColor(
            initialValue = RashCrimson,
            targetValue = Color(0xFF3B82F6),
            animationSpec = infiniteRepeatable(tween(240), RepeatMode.Reverse),
            label = "rearCopColor"
        )
        Surface(
            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
            color = Color(0xCC160912),
            border = BorderStroke(1.2.dp, accent),
            modifier = Modifier.testTag("hud_rear_police_alert")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalPolice,
                    contentDescription = "Police approaching from behind",
                    tint = accent,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = "REAR COP • ${distanceM}M",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    ),
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Aerodynamic slipstream & heavy-truck drafting charge gauge showing live Nitro trickle & slingshot readiness.
 */
@Composable
fun SlipstreamDraftPill(
    drafting: Boolean,
    draftingHeavyTruck: Boolean,
    draftCharge: Float,
    modifier: Modifier = Modifier
) {
    val visible = drafting || draftCharge > 0.12f
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val accent = if (draftingHeavyTruck) RashGold else RashCyan
        val label = when {
            draftingHeavyTruck -> "TRUCK DRAFT • +N2O"
            drafting -> "SLIPSTREAM • +N2O"
            else -> "SLINGSHOT READY"
        }
        val fill = draftCharge.coerceIn(0f, 1f)
        Surface(
            shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
            color = Color(0xC80B1424),
            border = BorderStroke(1.3.dp, accent),
            modifier = Modifier
                .width(166.dp)
                .testTag("hud_slipstream_pill")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 8.2.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    ),
                    color = accent,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CutCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fill)
                            .background(accent)
                    )
                }
            }
        }
    }
}

/**
 * Compact powerup icon legend tucked neatly beneath the Car-Nav GPS card.
 */
@Composable
fun PickupLegendStrip(
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
        color = Color(0x9909111E),
        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.22f)),
        modifier = modifier
            .width(188.dp)
            .testTag("hud_pickup_legend")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendChip(color = RashCyan, label = "N2O")
            LegendChip(color = RashGreen, label = "REPAIR")
            LegendChip(color = RashGold, label = "EVADE")
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 7.8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
            ),
            color = TextPrimary.copy(alpha = 0.90f),
            maxLines = 1
        )
    }
}

/**
 * Compact ultra-minimal glass warning pill alerting players to upcoming sharp bends, hairpins,
 * S-chicanes, or staggered Z-bend switchbacks with a directional arrow cue.
 */
@Composable
fun SharpTurnAlertPill(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val label = state.upcomingTurnLabel ?: return
    val isRight = label.contains("RIGHT")
    val isLeft = label.contains("LEFT")
    val isHard = label.contains("HAIRPIN") || label.contains("Z-BEND")
    val accent = if (isHard) Color(0xFFF97316) else RashAmber
    val arrowText = when {
        label.contains("Z-BEND") && isRight -> "↱"
        label.contains("Z-BEND") && isLeft -> "↰"
        label.contains("CHICANE") -> "⇄"
        isRight -> "↷"
        isLeft -> "↶"
        else -> "!"
    }
    Surface(
        shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
        color = SleekGlassBg.copy(alpha = 0.84f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.90f)),
        modifier = modifier.testTag("sharp_turn_alert_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = arrowText,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black
                ),
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.7.sp
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

/**
 * Sleek dual-branch Y-junction split indicator highlighting whichever branch the player is currently aimed into.
 */
@Composable
fun JunctionChoiceBanner(
    state: RashUiState,
    modifier: Modifier = Modifier
) {
    val fork = state.upcomingFork ?: return
    val distM = (fork.commitZ - state.playerZ).toInt().coerceAtLeast(0)
    val leftActive = state.aimedBranch == RouteBranch.LEFT
    val rightActive = state.aimedBranch == RouteBranch.RIGHT
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = SleekGlassBg.copy(alpha = 0.84f),
        border = BorderStroke(1.0.dp, RashCyan.copy(alpha = 0.72f)),
        modifier = modifier.testTag("junction_choice_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "← ${fork.left.name}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                ),
                color = if (leftActive) fork.left.archetype.accent else Color.White.copy(alpha = 0.56f),
                maxLines = 1
            )
            Text(
                text = "Y • ${distM}M",
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp
                ),
                color = RashGold,
                maxLines = 1
            )
            Text(
                text = "${fork.right.name} →",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Black
                ),
                color = if (rightActive) fork.right.archetype.accent else Color.White.copy(alpha = 0.56f),
                maxLines = 1
            )
        }
    }
}


