package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.GameConstants
import com.satishkumardhule.apexrash.rash.PettyAiState
import com.satishkumardhule.apexrash.rash.PickupKind
import com.satishkumardhule.apexrash.rash.PolicePursuitState
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RouteBranch
import com.satishkumardhule.apexrash.rash.TrackSegment
import com.satishkumardhule.apexrash.rash.TrafficKind
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val LoopBg = Color(0xCC060C16)
private val LoopTrackOuter = Color(0x6638BDF8)
private val LoopTrackTarmac = Color(0xFF1F2B3F)
private val LoopTrackCenter = Color(0x55E2E8F0)
private val ExitGreen = Color(0xFF4ADE80)
private val RivalMagenta = Color(0xFFFF3CAC)

/**
 * Generates a guaranteed closed, smooth, normalized 2D circuit polygon (`[x0, y0, x1, y1, ...]`)
 * derived deterministically from each track's real curvature segments so every track displays
 * a distinct complete race circuit silhouette on both the compact HUD radar, expanded map modal,
 * and track selection screen.
 */
fun buildNormalizedCircuitLoop(
    trackIndex: Int,
    segments: List<TrackSegment>,
    sampleCount: Int = 96
): FloatArray {
    val n = sampleCount.coerceAtLeast(32)
    val xs = FloatArray(n + 1)
    val ys = FloatArray(n + 1)

    // Integrate curved headings around the full loop, wrapping to 2*PI so it naturally closes
    var x = 0f
    var y = 0f
    var angle = -PI.toFloat() * 0.5f
    val baseTurn = (2.0 * PI / n).toFloat()
    val segCount = segments.size
    val seedPhase = trackIndex * 1.17f

    for (i in 0 until n) {
        xs[i] = x
        ys[i] = y
        val t = i.toFloat() / n
        val curveSample = if (segCount > 0) {
            val sIdx = ((t * segCount).toInt()).coerceIn(0, segCount - 1)
            segments[sIdx].curve
        } else {
            sin(t * 2f * PI.toFloat() * 2f + seedPhase) * 0.65f +
                cos(t * 2f * PI.toFloat() * 3f - seedPhase * 0.5f) * 0.35f
        }
        // Modulate turn rate smoothly so tracks exhibit real hairpins, fast sweepers & straights
        val turn = baseTurn + curveSample * (baseTurn * 1.65f)
        val stepLen = 1.0f + 0.14f * cos(t * 2f * PI.toFloat() * (2 + (trackIndex % 3)) + seedPhase)
        angle += turn
        x += cos(angle) * stepLen
        y += sin(angle) * stepLen
    }
    xs[n] = x
    ys[n] = y

    // Distribute closure error linearly so end joins start cleanly without a seam kink
    val errX = xs[n] - xs[0]
    val errY = ys[n] - ys[0]
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY

    for (i in 0 until n) {
        val frac = i.toFloat() / n
        xs[i] -= errX * frac
        ys[i] -= errY * frac
        if (xs[i] < minX) minX = xs[i]
        if (xs[i] > maxX) maxX = xs[i]
        if (ys[i] < minY) minY = ys[i]
        if (ys[i] > maxY) maxY = ys[i]
    }

    val spanX = (maxX - minX).coerceAtLeast(1e-3f)
    val spanY = (maxY - minY).coerceAtLeast(1e-3f)
    val pad = 0.11f
    val usable = 1f - pad * 2f
    val scale = min(usable / spanX, usable / spanY)
    val ox = (1f - spanX * scale) * 0.5f
    val oy = (1f - spanY * scale) * 0.5f

    val out = FloatArray(n * 2)
    for (i in 0 until n) {
        out[i * 2] = ox + (xs[i] - minX) * scale
        out[i * 2 + 1] = oy + (ys[i] - minY) * scale
    }
    return out
}

private fun sampleLoopProgress(loop: FloatArray, progress01: Float, out: FloatArray) {
    val n = loop.size / 2
    if (n <= 0) {
        out[0] = 0.5f; out[1] = 0.5f; out[2] = 0f; out[3] = -1f
        return
    }
    var p = progress01 % 1f
    if (p < 0f) p += 1f
    val idxF = p * n
    val i0 = idxF.toInt() % n
    val i1 = (i0 + 1) % n
    val frac = idxF - idxF.toInt()
    val x0 = loop[i0 * 2]
    val y0 = loop[i0 * 2 + 1]
    val x1 = loop[i1 * 2]
    val y1 = loop[i1 * 2 + 1]
    out[0] = x0 + (x1 - x0) * frac
    out[1] = y0 + (y1 - y0) * frac
    val dx = x1 - x0
    val dy = y1 - y0
    val len = hypot(dx, dy).coerceAtLeast(1e-5f)
    out[2] = dx / len
    out[3] = dy / len
}

/**
 * Reusable zero-allocation Canvas drawing a complete closed-loop circuit map with
 * player chevron, ALL active opponents/rivals, petty blockers, heavy trucks,
 * flashing Police Interceptors, pickups, sector markers, and exit bypass flag.
 */
@Composable
fun CompleteCircuitRadarCanvas(
    loopPoints: FloatArray,
    state: RashUiState,
    modifier: Modifier = Modifier,
    isExpanded: Boolean = false,
    accentColor: Color = RashCyan
) {
    val hasActivePolice = state.policeUnits.any {
        it.state != PolicePursuitState.EVADED && it.state != PolicePursuitState.WRECKED
    }
    val hasActiveBlocker = state.signalTrap.activeBlockerCount > 0 ||
        state.traffic.any { it.aiState == PettyAiState.SPEED_MATCH_BLOCK }

    val policeFlashColor: Color = if (hasActivePolice) {
        val t = rememberInfiniteTransition(label = "circuitCop")
        val c by t.animateColor(
            initialValue = Color(0xFFEF4444),
            targetValue = Color(0xFF3B82F6),
            animationSpec = infiniteRepeatable(tween(210), RepeatMode.Reverse),
            label = "circuitCopCol"
        )
        c
    } else Color(0xFFEF4444)

    val blockerPulseColor: Color = if (hasActiveBlocker) {
        val t = rememberInfiniteTransition(label = "circuitBlock")
        val c by t.animateColor(
            initialValue = RashAmber,
            targetValue = Color(0xFFEF4444),
            animationSpec = infiniteRepeatable(tween(260), RepeatMode.Reverse),
            label = "circuitBlockCol"
        )
        c
    } else Color(0xFFEF4444)

    val loopPath = remember { Path() }
    val chevronPath = remember { Path() }
    val sampleBuf = remember { FloatArray(4) }
    val lapLen = GameConstants.LAP_LENGTH_M.coerceAtLeast(100f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val n = loopPoints.size / 2
        if (n < 3) return@Canvas

        // Subtle radar backdrop + thin crosshairs
        drawRect(LoopBg, Offset.Zero, size)
        val gridCol = Color(0x18FFFFFF)
        drawLine(gridCol, Offset(w * 0.5f, 0f), Offset(w * 0.5f, h), 1f)
        drawLine(gridCol, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), 1f)

        // Build complete closed loop path
        loopPath.reset()
        for (i in 0 until n) {
            val px = loopPoints[i * 2] * w
            val py = loopPoints[i * 2 + 1] * h
            if (i == 0) loopPath.moveTo(px, py) else loopPath.lineTo(px, py)
        }
        loopPath.close()

        val outerStroke = if (isExpanded) 18f else 8.5f
        val innerStroke = if (isExpanded) 11.5f else 5.2f
        val guideStroke = if (isExpanded) 2.4f else 1.2f

        // Layered circuit track: outer neon edge, dark tarmac, subtle center racing line
        drawPath(
            loopPath,
            color = accentColor.copy(alpha = if (isExpanded) 0.42f else 0.34f),
            style = Stroke(width = outerStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            loopPath,
            color = LoopTrackTarmac,
            style = Stroke(width = innerStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawPath(
            loopPath,
            color = LoopTrackCenter,
            style = Stroke(width = guideStroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Sector ticks (S1 / S2 at 1/3 and 2/3 around loop)
        for (sIdx in 1..2) {
            sampleLoopProgress(loopPoints, sIdx / 3f, sampleBuf)
            val cx = sampleBuf[0] * w
            val cy = sampleBuf[1] * h
            val nx = -sampleBuf[3]
            val ny = sampleBuf[2]
            val tickLen = if (isExpanded) 9f else 4.5f
            drawLine(
                color = Color.White.copy(alpha = 0.45f),
                start = Offset(cx - nx * tickLen, cy - ny * tickLen),
                end = Offset(cx + nx * tickLen, cy + ny * tickLen),
                strokeWidth = if (isExpanded) 2f else 1.2f
            )
        }

        // Start/Finish Checkered Line at t = 0
        sampleLoopProgress(loopPoints, 0f, sampleBuf)
        val sfX = sampleBuf[0] * w
        val sfY = sampleBuf[1] * h
        val sfNx = -sampleBuf[3]
        val sfNy = sampleBuf[2]
        val sfLen = if (isExpanded) 11f else 5.5f
        drawLine(
            color = RashGold,
            start = Offset(sfX - sfNx * sfLen, sfY - sfNy * sfLen),
            end = Offset(sfX + sfNx * sfLen, sfY + sfNy * sfLen),
            strokeWidth = if (isExpanded) 4f else 2.2f
        )

        // Sharp-turn apex amber warning ticks derived from real segment curvature
        val segs = state.segments
        if (segs.isNotEmpty()) {
            val step = (segs.size / 36).coerceAtLeast(1)
            var sIdx = 0
            while (sIdx < segs.size) {
                val c = kotlin.math.abs(segs[sIdx].curve)
                if (c > 4.2f) {
                    sampleLoopProgress(loopPoints, sIdx.toFloat() / segs.size.toFloat(), sampleBuf)
                    val ax = sampleBuf[0] * w
                    val ay = sampleBuf[1] * h
                    drawCircle(RashAmber.copy(alpha = 0.72f), if (isExpanded) 4.2f else 2.2f, Offset(ax, ay))
                }
                sIdx += step
            }
        }

        // Y-Junction Split Markers (cyan diamonds) showing every fork around the complete circuit
        for (fi in state.forks.indices) {
            val fk = state.forks[fi]
            sampleLoopProgress(loopPoints, fk.startZ / lapLen, sampleBuf)
            val fx = sampleBuf[0] * w
            val fy = sampleBuf[1] * h
            val fr = if (isExpanded) 6.2f else 3.4f
            chevronPath.reset()
            chevronPath.moveTo(fx, fy - fr)
            chevronPath.lineTo(fx + fr, fy)
            chevronPath.lineTo(fx, fy + fr)
            chevronPath.lineTo(fx - fr, fy)
            chevronPath.close()
            drawPath(chevronPath, Color(0xFF06131F), style = Stroke(width = if (isExpanded) 2.2f else 1.2f))
            drawPath(chevronPath, RashCyan)
        }

        // Exit Bypass objective marker pinned to exact position on full circuit
        val ex = state.signalTrap.exitObjective
        if (ex != null) {
            sampleLoopProgress(loopPoints, ex.exitZ / lapLen, sampleBuf)
            val exX = sampleBuf[0] * w
            val exY = sampleBuf[1] * h
            val exR = if (isExpanded) 7.5f else 4.0f
            drawCircle(ExitGreen.copy(alpha = 0.34f), exR * 1.9f, Offset(exX, exY))
            drawCircle(ExitGreen, exR, Offset(exX, exY))
            drawCircle(Color(0xFF062012), exR * 0.45f, Offset(exX, exY))
        }

        // Powerup beacons around entire circuit (Health green +, Stealth gold ring, Nitro cyan dot)
        for (i in state.nitroPickups.indices) {
            val pk = state.nitroPickups[i]
            if (pk.collected) continue
            sampleLoopProgress(loopPoints, pk.z / lapLen, sampleBuf)
            val bx = sampleBuf[0] * w
            val by = sampleBuf[1] * h
            val lateralOffset = pk.x * (if (isExpanded) 4.2f else 1.8f)
            val px = bx + (-sampleBuf[3]) * lateralOffset
            val py = by + sampleBuf[2] * lateralOffset
            val pr = if (isExpanded) 5.0f else 2.5f
            when (pk.kind) {
                PickupKind.HEALTH -> drawCircle(RashGreen, pr, Offset(px, py))
                PickupKind.LOSE_POLICE -> drawCircle(RashGold, pr + 0.6f, Offset(px, py), style = Stroke(width = if (isExpanded) 2.2f else 1.3f))
                PickupKind.NITRO -> drawCircle(RashCyan, pr * 0.85f, Offset(px, py))
            }
        }

        // Plot ALL traffic & opponent vehicles around the complete circuit loop
        for (i in state.traffic.indices) {
            val car = state.traffic[i]
            if (car.branch != RouteBranch.MAIN && car.branch != state.activeBranch) continue
            sampleLoopProgress(loopPoints, car.z / lapLen, sampleBuf)
            val latOff = car.x * (if (isExpanded) 5.2f else 2.1f)
            val ox = sampleBuf[0] * w + (-sampleBuf[3]) * latOff
            val oy = sampleBuf[1] * h + sampleBuf[2] * latOff
            val isBlocking = car.aiState == PettyAiState.SPEED_MATCH_BLOCK
            when {
                car.isRival -> {
                    val rr = if (isExpanded) 7.2f else 4.0f
                    drawCircle(RivalMagenta.copy(alpha = 0.35f), rr * 1.9f, Offset(ox, oy))
                    chevronPath.reset()
                    chevronPath.moveTo(ox, oy - rr)
                    chevronPath.lineTo(ox + rr, oy)
                    chevronPath.lineTo(ox, oy + rr)
                    chevronPath.lineTo(ox - rr, oy)
                    chevronPath.close()
                    drawPath(chevronPath, Color.White, style = Stroke(width = if (isExpanded) 2.2f else 1.2f))
                    drawPath(chevronPath, RivalMagenta)
                }
                isBlocking -> {
                    val br = if (isExpanded) 6.5f else 3.6f
                    drawCircle(blockerPulseColor.copy(alpha = 0.34f), br * 1.9f, Offset(ox, oy))
                    drawCircle(blockerPulseColor, br, Offset(ox, oy))
                }
                car.kind == TrafficKind.HEAVY_TRUCK -> {
                    val tr = if (isExpanded) 4.8f else 2.4f
                    drawRect(Color(0xFFE2E8F0), Offset(ox - tr, oy - tr * 0.7f), Size(tr * 2f, tr * 1.4f))
                }
                else -> {
                    val cr = if (isExpanded) 3.4f else 1.9f
                    drawCircle(car.color.copy(alpha = 0.90f), cr, Offset(ox, oy))
                }
            }
        }

        // Dedicated competing Race Rivals (if populated)
        for (i in state.rivals.indices) {
            val rv = state.rivals[i]
            if (rv.wrecked) continue
            sampleLoopProgress(loopPoints, rv.z / lapLen, sampleBuf)
            val rx = sampleBuf[0] * w
            val ry = sampleBuf[1] * h
            val rr = if (isExpanded) 6.2f else 3.5f
            drawCircle(Color.White, rr + 1.1f, Offset(rx, ry))
            drawCircle(if (rv.isCop) policeFlashColor else RivalMagenta, rr, Offset(rx, ry))
        }

        // Active Police Interceptor units flashing Red/Blue anywhere on the circuit
        for (i in state.policeUnits.indices) {
            val cop = state.policeUnits[i]
            if (cop.state == PolicePursuitState.EVADED || cop.state == PolicePursuitState.WRECKED) continue
            sampleLoopProgress(loopPoints, cop.z / lapLen, sampleBuf)
            val latOff = cop.x * (if (isExpanded) 5.0f else 2.0f)
            val cx = sampleBuf[0] * w + (-sampleBuf[3]) * latOff
            val cy = sampleBuf[1] * h + sampleBuf[2] * latOff
            val cr = if (isExpanded) 6.4f else 3.5f
            drawCircle(policeFlashColor.copy(alpha = 0.42f), cr * 2.0f, Offset(cx, cy))
            drawCircle(Color.White, cr + 1.2f, Offset(cx, cy))
            drawCircle(policeFlashColor, cr, Offset(cx, cy))
        }

        // Player golden directional chevron aligned strictly to live circuit tangent
        sampleLoopProgress(loopPoints, state.playerZ / lapLen, sampleBuf)
        val pLat = state.playerX * (if (isExpanded) 5.2f else 2.1f)
        val px = sampleBuf[0] * w + (-sampleBuf[3]) * pLat
        val py = sampleBuf[1] * h + sampleBuf[2] * pLat
        val tx = sampleBuf[2]
        val ty = sampleBuf[3]
        val nx = -ty
        val ny = tx
        val headLen = if (isExpanded) 12.5f else 6.8f
        val tailLen = if (isExpanded) 7.5f else 4.2f
        val wingW = if (isExpanded) 7.5f else 4.2f

        // Halo pulse for instant eye-lock
        drawCircle(RashGold.copy(alpha = 0.28f), headLen * 1.45f, Offset(px, py))
        chevronPath.reset()
        chevronPath.moveTo(px + tx * headLen, py + ty * headLen)
        chevronPath.lineTo(px - tx * tailLen + nx * wingW, py - ty * tailLen + ny * wingW)
        chevronPath.lineTo(px - tx * (tailLen * 0.25f), py - ty * (tailLen * 0.25f))
        chevronPath.lineTo(px - tx * tailLen - nx * wingW, py - ty * tailLen - ny * wingW)
        chevronPath.close()
        drawPath(chevronPath, Color(0xFF070D18), style = Stroke(width = if (isExpanded) 3.4f else 2.0f))
        drawPath(chevronPath, RashGold)
    }
}

/**
 * Tap-to-expand full circuit radar modal showing the entire track map, live opponents,
 * police interceptors, powerups, and exit target without blocking race audio.
 */
@Composable
fun ExpandedCircuitMapModal(
    state: RashUiState,
    trackName: String,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val loopPoints = remember(state.selectedTrackIndex, state.segments.size) {
        buildNormalizedCircuitLoop(state.selectedTrackIndex, state.segments, sampleCount = 112)
    }
    val activeTrafficCount = state.traffic.count { it.aiState != PettyAiState.WRECKED }
    val activePoliceCount = state.policeUnits.count {
        it.state != PolicePursuitState.EVADED && it.state != PolicePursuitState.WRECKED
    }
    val rivalActive = state.traffic.any { it.isRival && it.aiState != PettyAiState.WRECKED } ||
        state.rivals.any { !it.wrecked && !it.isCop }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA6030711))
            .clickable(onClick = onDismiss)
            .testTag("expanded_circuit_map_modal"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CutCornerShape(topEnd = 18.dp, bottomStart = 18.dp),
            color = Color(0xEB0A1220),
            border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.72f)),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .widthIn(max = 560.dp)
                .padding(16.dp)
                .clickable(enabled = false, onClick = {})
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Map, contentDescription = null, tint = accentColor, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = trackName.uppercase(),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "LAP ${state.currentLap}/${if (state.endlessMode) "∞" else state.totalLaps} • $activeTrafficCount CARS • $activePoliceCount POLICE",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 10.sp),
                                color = Color(0xFF94A3B8),
                                maxLines = 1
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("close_circuit_map_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close map", tint = Color.White)
                    }
                }

                CompleteCircuitRadarCanvas(
                    loopPoints = loopPoints,
                    state = state,
                    isExpanded = true,
                    accentColor = accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(CutCornerShape(10.dp))
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MapLegendDot(RashGold, "YOU")
                    MapLegendDot(if (rivalActive) RivalMagenta else RashAmber, "RIVAL")
                    MapLegendDot(RashCrimson, "POLICE")
                    MapLegendDot(ExitGreen, "EXIT")
                    MapLegendDot(RashGreen, "HEAL")
                    MapLegendDot(RashCyan, "NITRO")
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 9.sp,
                letterSpacing = 0.5.sp
            ),
            color = Color(0xFFE2E8F0),
            maxLines = 1
        )
    }
}
