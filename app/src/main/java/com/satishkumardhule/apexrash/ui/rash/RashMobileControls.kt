package com.satishkumardhule.apexrash.ui.rash

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

// Gritty Realistic Motorsport control palette (high contrast on dark asphalt)
private val CtrlCarbonVoid = Color(0xFF0B0D10)
private val CtrlSurface = Color(0xFF12161C)
private val CtrlElevated = Color(0xFF191F28)
private val CtrlBorder = Color(0xFF364252)
private val CtrlEmber = Color(0xFFE8741E)
private val CtrlAmber = Color(0xFFFF9A4A)
private val CtrlGold = Color(0xFFE5B23A)
private val CtrlNitroCyan = Color(0xFF53A9DB)
private val CtrlNitroSky = Color(0xFF8AC6EB)
private val CtrlNitroInk = Color(0xFF06131C)
private val CtrlCrimson = Color(0xFFD9303E)
private val CtrlBrakeRose = Color(0xFFF06470)
private val CtrlBrakeBg = Color(0xFF2B0B14)
private val CtrlMutedInk = Color(0xFF8EA3C2)

private val NitroActiveFillBrush = Brush.horizontalGradient(
    listOf(CtrlNitroCyan, CtrlNitroSky, CtrlNitroCyan)
)
private val NitroActiveBorderBrush = Brush.horizontalGradient(
    listOf(Color(0xFFDCFCFF), CtrlNitroCyan, Color(0xFFDCFCFF))
)

/**
 * Tactile CNC Motorsport Analog Thumbstick supporting both FLOATING (anchors under thumb)
 * and FIXED (locked base center) modes, multi-touch pointer isolation, radial deadzone ring,
 * directional steering arc, and optional pull-down braking indicator.
 */
@Composable
fun AnalogSteerJoystick(
    style: RashJoystickStyle,
    deadzone: Float,
    brakePullEnabled: Boolean,
    isBraking: Boolean,
    isNitroActive: Boolean,
    hudOpacity: Float,
    padSize: Dp = 128.dp,
    onMove: (nx: Float, ny: Float) -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = hudOpacity.coerceIn(0.42f, 1.0f)
    var active by remember { mutableStateOf(false) }
    var baseCenter by remember { mutableStateOf(Offset.Unspecified) }
    var puckOffset by remember { mutableStateOf(Offset.Zero) }
    var normX by remember { mutableStateOf(0f) }
    var normY by remember { mutableStateOf(0f) }
    val joyCd = stringResource(id = R.string.cd_joystick_pad)
    val scratchPath = remember { Path() }

    Box(
        modifier = modifier
            .size(padSize)
            .semantics { contentDescription = joyCd }
            .pointerInput(style, brakePullEnabled) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    val w = size.width.coerceAtLeast(1).toFloat()
                    val h = size.height.coerceAtLeast(1).toFloat()
                    val defaultCenter = Offset(w * 0.5f, h * 0.5f)
                    val maxTravel = (min(w, h) * 0.34f).coerceAtLeast(22f)

                    val anchor = if (style == RashJoystickStyle.FLOATING) {
                        Offset(
                            down.position.x.coerceIn(maxTravel * 0.65f, w - maxTravel * 0.65f),
                            down.position.y.coerceIn(maxTravel * 0.65f, h - maxTravel * 0.65f)
                        )
                    } else {
                        defaultCenter
                    }
                    active = true
                    baseCenter = anchor

                    fun updateFrom(pos: Offset) {
                        val dx = pos.x - anchor.x
                        val dy = pos.y - anchor.y
                        val dist = hypot(dx, dy)
                        val clamped = if (dist > maxTravel && dist > 0.001f) {
                            Offset(dx / dist * maxTravel, dy / dist * maxTravel)
                        } else {
                            Offset(dx, dy)
                        }
                        puckOffset = clamped
                        normX = (clamped.x / maxTravel).coerceIn(-1f, 1f)
                        normY = (clamped.y / maxTravel).coerceIn(-1f, 1f)
                        onMove(normX, normY)
                    }

                    updateFrom(down.position)
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id }
                        if (ch == null || !ch.pressed) {
                            active = false
                            baseCenter = Offset.Unspecified
                            puckOffset = Offset.Zero
                            normX = 0f
                            normY = 0f
                            onRelease()
                            break
                        }
                        ch.consume()
                        updateFrom(ch.position)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val baseR = min(w, h) * 0.42f
            val travelR = min(w, h) * 0.34f
            val center = if (active && baseCenter != Offset.Unspecified) baseCenter else Offset(w * 0.5f, h * 0.5f)
            val puckCenter = center + puckOffset
            val pullBraking = active && brakePullEnabled && normY > 0.72f && abs(normX) < 0.58f
            val accentCol = when {
                pullBraking || isBraking -> CtrlCrimson
                isNitroActive -> CtrlNitroCyan
                else -> CtrlGold
            }

            // Outer ambient glow halo when actively steering / braking / boosting
            if (active || isNitroActive || isBraking) {
                drawCircle(
                    brush = Brush.radialGradient(
                        0.68f to accentCol.copy(alpha = 0.22f * alpha),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = baseR * 1.18f
                    ),
                    radius = baseR * 1.18f,
                    center = center
                )
            }

            // Recessed carbon base well
            drawCircle(
                brush = Brush.radialGradient(
                    0f to CtrlCarbonVoid.copy(alpha = 0.88f * alpha),
                    0.74f to CtrlSurface.copy(alpha = 0.84f * alpha),
                    1f to CtrlElevated.copy(alpha = 0.72f * alpha),
                    center = center,
                    radius = baseR
                ),
                radius = baseR,
                center = center
            )

            // Machined outer bezel ring
            drawCircle(
                color = (if (active || isNitroActive) accentCol else CtrlBorder).copy(
                    alpha = (if (active) 0.92f else 0.76f) * alpha
                ),
                radius = baseR,
                center = center,
                style = Stroke(width = if (active) 2.2.dp.toPx() else 1.5.dp.toPx())
            )

            // Subtle inner deadzone boundary ring
            val dzR = (travelR * deadzone.coerceIn(0.03f, 0.25f)).coerceAtLeast(6.dp.toPx())
            drawCircle(
                color = Color(0x40F8FAFC).copy(alpha = 0.34f * alpha),
                radius = dzR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Left / Right directional chevron notches & lower Brake pull notch
            val chevronCol = accentCol.copy(alpha = (if (active) 0.88f else 0.48f) * alpha)
            val notch = 5.5.dp.toPx()
            val dirStep = baseR * 0.77f
            for (i in 0..1) {
                val dir = if (i == 0) -1f else 1f
                val nx = center.x + dir * dirStep
                scratchPath.reset()
                scratchPath.moveTo(nx, center.y - notch * 0.65f)
                scratchPath.lineTo(nx + dir * notch * 0.65f, center.y)
                scratchPath.lineTo(nx, center.y + notch * 0.65f)
                drawPath(scratchPath, chevronCol, style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round))
            }
            if (brakePullEnabled) {
                val bCol = (if (pullBraking) CtrlCrimson else CtrlBrakeRose.copy(alpha = 0.55f)).copy(alpha = alpha)
                drawArc(
                    color = bCol,
                    startAngle = 55f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR * 0.88f, center.y - baseR * 0.88f),
                    size = Size(baseR * 1.76f, baseR * 1.76f),
                    style = Stroke(width = if (pullBraking) 3.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
                // Downward chevron cue indicating pull-to-brake
                val by = center.y + baseR * 0.68f
                val bsz = 4.dp.toPx()
                scratchPath.reset()
                scratchPath.moveTo(center.x - bsz, by - bsz * 0.45f)
                scratchPath.lineTo(center.x, by + bsz * 0.55f)
                scratchPath.lineTo(center.x + bsz, by - bsz * 0.45f)
                drawPath(scratchPath, bCol, style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round))
            }

            // Live steering deflection arc along rim
            if (active && abs(normX) > 0.06f) {
                val startDeg = if (normX > 0f) -32f else -148f
                val sweepDeg = normX * 64f
                drawArc(
                    color = accentCol.copy(alpha = 0.94f * alpha),
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR, center.y - baseR),
                    size = Size(baseR * 2f, baseR * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Stem glow connecting base center to thumb puck
            if (active && puckOffset.getDistance() > 4f) {
                drawLine(
                    color = accentCol.copy(alpha = 0.42f * alpha),
                    start = center,
                    end = puckCenter,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Sculpted metallic anodized thumb puck
            val puckR = baseR * 0.43f
            drawCircle(
                color = Color(0x88000000).copy(alpha = alpha),
                radius = puckR * 1.08f,
                center = puckCenter + Offset(0f, 3.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0f to (if (active) accentCol else Color(0xFF566987)).copy(alpha = alpha),
                    0.55f to (if (active) (if (isNitroActive) CtrlNitroSky else if (pullBraking || isBraking) CtrlCrimson else CtrlEmber) else Color(0xFF283549)).copy(alpha = alpha),
                    1f to CtrlSurface.copy(alpha = alpha),
                    center = puckCenter - Offset(puckR * 0.25f, puckR * 0.25f),
                    radius = puckR * 1.25f
                ),
                radius = puckR,
                center = puckCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = (if (active) 0.78f else 0.36f) * alpha),
                radius = puckR,
                center = puckCenter,
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Center concave grip dimple
            drawCircle(
                color = CtrlCarbonVoid.copy(alpha = 0.65f * alpha),
                radius = puckR * 0.33f,
                center = puckCenter
            )
        }
    }
}

/**
 * Compact handlebar spirit-level indicator + tap-to-zero calibration pill shown
 * when Tilt/Gyro steering is active during a race.
 */
@Composable
fun TiltSteerHudWidget(
    liveTiltDeg: Float,
    zeroOffsetDeg: Float,
    invertTilt: Boolean,
    hudOpacity: Float,
    onCalibrate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val relDeg = ((liveTiltDeg - zeroOffsetDeg) * (if (invertTilt) -1f else 1f)).coerceIn(-35f, 35f)
    val frac = (relDeg / 28f).coerceIn(-1f, 1f)
    val alpha = hudOpacity.coerceIn(0.45f, 1f)
    val cdZero = stringResource(id = R.string.cd_tilt_calibrate)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CtrlSurface.copy(alpha = 0.84f * alpha),
        border = BorderStroke(1.2.dp, CtrlNitroCyan.copy(alpha = 0.72f * alpha)),
        modifier = modifier
            .width(128.dp)
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onCalibrate)
            .testTag("rash_tilt_calibrate")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = cdZero,
                    tint = CtrlNitroCyan,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (abs(relDeg) < 1.5f) "0°" else String.format(java.util.Locale.US, "%+.0f°", relDeg),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                    color = if (abs(frac) > 0.25f) CtrlGold else TextPrimary,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.CenterFocusStrong,
                    contentDescription = cdZero,
                    tint = CtrlMutedInk,
                    modifier = Modifier.size(14.dp)
                )
            }
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
            ) {
                val w = size.width
                val h = size.height
                drawLine(CtrlBorder, Offset(4f, h * 0.5f), Offset(w - 4f, h * 0.5f), 3.5.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0x88F8FAFC), Offset(w * 0.5f, 1f), Offset(w * 0.5f, h - 1f), 1.5.dp.toPx())
                val dotX = (w * 0.5f + frac * (w * 0.44f)).coerceIn(7f, w - 7f)
                drawCircle(CtrlGold, 4.5.dp.toPx(), Offset(dotX, h * 0.5f))
            }
            Text(
                text = "TAP ZERO",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.8.sp),
                color = CtrlMutedInk,
                maxLines = 1
            )
        }
    }
}

/**
 * Tactile steering button pad for Dual-Pad mode with press glow and >=48dp ergonomics.
 */
@Composable
fun RashSteerPad(
    isLeft: Boolean,
    active: Boolean,
    hudOpacity: Float = 0.90f,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = hudOpacity.coerceIn(0.45f, 1.0f)
    val pressScale by animateFloatAsState(
        targetValue = if (active) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "steerPadScale"
    )
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = if (active) CtrlEmber.copy(alpha = 0.40f) else CtrlSurface.copy(alpha = 0.76f * alpha),
        border = BorderStroke(
            if (active) 2.dp else 1.2.dp,
            if (active) CtrlGold else CtrlBorder.copy(alpha = 0.90f * alpha)
        ),
        modifier = modifier
            .scale(pressScale)
            .clip(RoundedCornerShape(15.dp))
            .pointerInput(isLeft) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onPress()
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                            ch.consume()
                        }
                    } finally {
                        onRelease()
                    }
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (active) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(CtrlGold.copy(alpha = 0.28f), Color.Transparent)
                            )
                        )
                )
            }
            Icon(
                imageVector = if (isLeft) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = if (isLeft) "Steer left" else "Steer right",
                tint = if (active) Color.White else CtrlGold.copy(alpha = alpha),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Slate-rose tactile Brake trigger with instant press response & crisp disc-stop vector glyph.
 */
@Composable
fun RashBrakeButton(
    isBraking: Boolean,
    hudOpacity: Float = 0.90f,
    onSetBrake: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val alpha = hudOpacity.coerceIn(0.45f, 1.0f)
    val pressScale by animateFloatAsState(
        targetValue = if (isBraking) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "brakeScale"
    )
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (isBraking) CtrlCrimson else CtrlBrakeBg.copy(alpha = 0.80f * alpha),
        border = BorderStroke(
            if (isBraking) 2.dp else 1.2.dp,
            if (isBraking) Color(0xFFFFB4C2) else CtrlBrakeRose.copy(alpha = 0.62f * alpha)
        ),
        modifier = modifier
            .scale(pressScale)
            .clip(RoundedCornerShape(13.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onSetBrake(true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                            ch.consume()
                        }
                    } finally {
                        onSetBrake(false)
                    }
                }
            }
            .testTag("rash_brake_button")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val iconTint = if (isBraking) Color.White else CtrlBrakeRose
            Canvas(modifier = Modifier.size(16.dp)) {
                val r = size.minDimension * 0.42f
                val c = Offset(size.width * 0.5f, size.height * 0.5f)
                drawCircle(color = iconTint, radius = r, center = c, style = Stroke(width = 1.9.dp.toPx()))
                drawCircle(color = iconTint, radius = r * 0.36f, center = c)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "BRAKE",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 1.1.sp
                ),
                color = if (isBraking) Color.White else CtrlBrakeRose,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Distinct color-coded tactile combat button:
 * - KICK uses energetic Amber (#FF9F1C / #FFC93C)
 * - STRIKE uses intense Crimson (#FF3B5C)
 * Features custom vector silhouettes, 1-word micro-labels, and press/range glow.
 */
@Composable
fun RashCombatActionButton(
    label: String,
    isKickGlyph: Boolean,
    weapon: RashWeapon,
    glow: Boolean,
    activePulse: Float,
    hudOpacity: Float = 0.90f,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val active = activePulse > 0.08f
    val alpha = hudOpacity.coerceIn(0.45f, 1.0f)
    val accent = if (isKickGlyph) CtrlAmber else CtrlCrimson
    val brightAccent = if (isKickGlyph) CtrlGold else Color(0xFFFF7A92)
    val pressScale by animateFloatAsState(
        targetValue = if (active) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessHigh),
        label = "combatScale"
    )
    val bootPath = remember { Path() }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            active -> accent.copy(alpha = 0.46f)
            glow -> accent.copy(alpha = 0.30f)
            else -> CtrlSurface.copy(alpha = 0.80f * alpha)
        },
        border = BorderStroke(
            if (glow || active) 2.dp else 1.25.dp,
            if (glow || active) brightAccent else accent.copy(alpha = 0.70f * alpha)
        ),
        modifier = modifier
            .scale(pressScale)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (glow || active) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                listOf(brightAccent.copy(alpha = if (active) 0.34f else 0.18f), Color.Transparent)
                            )
                        )
                )
            }
            if (activePulse > 0.05f) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(activePulse.coerceIn(0f, 1f))
                        .background(accent.copy(alpha = 0.24f))
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                val glyphColor = if (glow || active) Color.White else brightAccent
                Canvas(modifier = Modifier.size(22.dp)) {
                    val w = size.width
                    val h = size.height
                    if (isKickGlyph) {
                        drawLine(glyphColor.copy(alpha = 0.6f), Offset(w * 0.06f, h * 0.42f), Offset(w * 0.24f, h * 0.42f), 2.dp.toPx(), StrokeCap.Round)
                        drawLine(glyphColor.copy(alpha = 0.6f), Offset(w * 0.02f, h * 0.62f), Offset(w * 0.20f, h * 0.62f), 2.dp.toPx(), StrokeCap.Round)
                        bootPath.reset()
                        bootPath.moveTo(w * 0.28f, h * 0.18f)
                        bootPath.lineTo(w * 0.50f, h * 0.18f)
                        bootPath.lineTo(w * 0.54f, h * 0.52f)
                        bootPath.lineTo(w * 0.90f, h * 0.60f)
                        bootPath.quadraticTo(w * 0.96f, h * 0.72f, w * 0.86f, h * 0.82f)
                        bootPath.lineTo(w * 0.26f, h * 0.82f)
                        bootPath.close()
                        drawPath(bootPath, glyphColor)
                        drawRoundRect(
                            color = CtrlCarbonVoid,
                            topLeft = Offset(w * 0.34f, h * 0.46f),
                            size = Size(w * 0.16f, h * 0.09f),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                        )
                    } else when (weapon) {
                        RashWeapon.FISTS -> {
                            drawRoundRect(
                                color = glyphColor,
                                topLeft = Offset(w * 0.20f, h * 0.30f),
                                size = Size(w * 0.60f, h * 0.46f),
                                cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                            )
                            drawRoundRect(
                                color = glyphColor.copy(alpha = 0.86f),
                                topLeft = Offset(w * 0.31f, h * 0.74f),
                                size = Size(w * 0.36f, h * 0.14f),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                            for (k in 0..3) {
                                val kx = w * (0.30f + k * 0.13f)
                                drawCircle(CtrlCarbonVoid, 1.5.dp.toPx(), Offset(kx, h * 0.35f))
                                drawLine(CtrlCarbonVoid, Offset(kx, h * 0.48f), Offset(kx, h * 0.66f), 1.2.dp.toPx(), StrokeCap.Round)
                            }
                        }
                        RashWeapon.CHAIN -> {
                            for (lk in 0..2) {
                                rotate(degrees = -28f, pivot = Offset(w * (0.28f + lk * 0.22f), h * 0.50f)) {
                                    drawRoundRect(
                                        color = glyphColor,
                                        topLeft = Offset(w * (0.14f + lk * 0.22f), h * 0.38f),
                                        size = Size(w * 0.28f, h * 0.24f),
                                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                                        style = Stroke(width = 2.3.dp.toPx())
                                    )
                                }
                            }
                        }
                        RashWeapon.PIPE -> {
                            rotate(degrees = -34f, pivot = Offset(w * 0.50f, h * 0.50f)) {
                                drawRoundRect(
                                    color = glyphColor,
                                    topLeft = Offset(w * 0.10f, h * 0.40f),
                                    size = Size(w * 0.80f, h * 0.20f),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                                drawRoundRect(
                                    color = CtrlCarbonVoid,
                                    topLeft = Offset(w * 0.16f, h * 0.43f),
                                    size = Size(w * 0.18f, h * 0.14f),
                                    cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(1.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = if (glow || active) Color.White else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * High-contrast Tactical Steel-Blue NITRO boost button.
 * Guarantees strong contrast in every state:
 * - Active: solid steel-blue fill with dark ink.
 * - Ready idle: dark gunmetal surface with steel-blue label & separate bottom fuel gauge.
 * - Low (<10%): prompts FIND N₂O in racing amber.
 */
@Composable
fun RashNitroBoostButton(
    nitroFuel: Float,
    isNitroActive: Boolean,
    hudOpacity: Float = 0.90f,
    onSetNitro: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val frac = nitroFuel.coerceIn(0f, 1f)
    val hasFuel = frac >= 0.10f
    val alpha = hudOpacity.coerceIn(0.45f, 1.0f)
    val pressScale by animateFloatAsState(
        targetValue = if (isNitroActive) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessHigh),
        label = "nitroScale"
    )
    val labelInk = when {
        isNitroActive -> CtrlNitroInk
        hasFuel -> CtrlNitroCyan
        else -> CtrlMutedInk
    }
    val cdNitro = stringResource(id = R.string.cd_nitro_button)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            isNitroActive -> CtrlNitroCyan
            hasFuel -> Color(0xFF071A26).copy(alpha = 0.88f * alpha)
            else -> CtrlSurface.copy(alpha = 0.72f * alpha)
        },
        border = if (isNitroActive) {
            BorderStroke(2.2.dp, NitroActiveBorderBrush)
        } else {
            BorderStroke(
                1.3.dp,
                if (hasFuel) CtrlNitroCyan.copy(alpha = 0.82f * alpha) else CtrlBorder.copy(alpha = 0.65f * alpha)
            )
        },
        modifier = modifier
            .scale(pressScale)
            .clip(RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onSetNitro(true)
                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id }
                            if (ch == null || !ch.pressed) break
                            ch.consume()
                        }
                    } finally {
                        onSetNitro(false)
                    }
                }
            }
            .testTag("rash_nitro_button")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .let { if (isNitroActive) it.background(NitroActiveFillBrush) else it }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = cdNitro,
                        tint = labelInk,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (hasFuel) "NITRO" else "FIND N₂O",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = if (hasFuel) 13.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = if (hasFuel) labelInk else Color(0xFFE8741E),
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${(frac * 100f).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp
                        ),
                        color = labelInk,
                        maxLines = 1
                    )
                }

                // Separate bottom-edge gauge so text never crosses a half-lit background seam
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (isNitroActive) CtrlNitroInk.copy(alpha = 0.25f) else Color(0xFF142A3A))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(frac)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (isNitroActive) CtrlNitroInk else if (hasFuel) CtrlNitroCyan else CtrlMutedInk)
                    )
                }
            }
        }
    }
}

/**
 * Hardware SensorManager gravity/accelerometer tilt steering bridge that strictly uses
 * DisplayManager rotation remapping across portrait, landscape, reverse-landscape & foldables.
 */
@Composable
fun RashTiltSensorEffect(
    enabled: Boolean,
    onTiltDeg: (Float) -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        if (!enabled) {
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val displayManager = context.getSystemService(DisplayManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        var smoothedDeg = 0f
        var initialized = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rotation = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
                val (latG, vertG) = when (rotation) {
                    Surface.ROTATION_90 -> rawY to -rawX
                    Surface.ROTATION_180 -> -rawX to -rawY
                    Surface.ROTATION_270 -> -rawY to rawX
                    else -> rawX to rawY
                }
                // Steer angle in degrees relative to upright phone hold (-60..60)
                val deg = (atan2(-latG.toDouble(), hypot(vertG.toDouble(), event.values[2].toDouble()).coerceAtLeast(0.5)) * (180.0 / PI)).toFloat()
                    .coerceIn(-65f, 65f)
                smoothedDeg = if (!initialized) {
                    initialized = true
                    deg
                } else {
                    smoothedDeg + (deg - smoothedDeg) * 0.22f
                }
                onTiltDeg(smoothedDeg)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }
}
