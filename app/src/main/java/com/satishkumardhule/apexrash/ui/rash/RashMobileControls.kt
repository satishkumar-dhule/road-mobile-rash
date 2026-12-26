package com.satishkumardhule.apexrash.ui.rash

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashJoystickStyle
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

private val JoyAmber = Color(0xFFFF8F2B)
private val JoyAmberBright = Color(0xFFFFCF6E)
private val JoyNitroCyan = Color(0xFF4BE3FF)
private val JoyBrakeRed = Color(0xFFFF3852)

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
    padSize: Dp = 138.dp,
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
                    val maxTravel = (min(w, h) * 0.34f).coerceAtLeast(24f)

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
                pullBraking || isBraking -> JoyBrakeRed
                isNitroActive -> JoyNitroCyan
                else -> JoyAmberBright
            }

            // Recessed carbon base well
            drawCircle(
                brush = Brush.radialGradient(
                    0f to Color(0xCC06090E).copy(alpha = 0.85f * alpha),
                    0.78f to Color(0xBB0D131D).copy(alpha = 0.80f * alpha),
                    1f to Color(0x661E2736).copy(alpha = alpha),
                    center = center,
                    radius = baseR
                ),
                radius = baseR,
                center = center
            )

            // Machined outer bezel ring
            drawCircle(
                color = (if (active) accentCol else Color(0xFF475569)).copy(alpha = if (active) 0.82f * alpha else 0.48f * alpha),
                radius = baseR,
                center = center,
                style = Stroke(width = if (active) 2.2.dp.toPx() else 1.4.dp.toPx())
            )

            // Subtle inner deadzone boundary ring
            val dzR = (travelR * deadzone.coerceIn(0.03f, 0.25f)).coerceAtLeast(6.dp.toPx())
            drawCircle(
                color = Color(0x38FFFFFF).copy(alpha = 0.35f * alpha),
                radius = dzR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Left / Right directional chevron notches & lower Brake pull notch
            val chevronCol = accentCol.copy(alpha = (if (active) 0.78f else 0.40f) * alpha)
            val notch = 6.dp.toPx()
            for (dir in listOf(-1f, 1f)) {
                val nx = center.x + dir * (baseR * 0.78f)
                val p = Path().apply {
                    moveTo(nx, center.y - notch * 0.65f)
                    lineTo(nx + dir * notch * 0.65f, center.y)
                    lineTo(nx, center.y + notch * 0.65f)
                }
                drawPath(p, chevronCol, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            }
            if (brakePullEnabled) {
                drawArc(
                    color = (if (pullBraking) JoyBrakeRed else Color(0x55FF4242)).copy(alpha = alpha),
                    startAngle = 55f,
                    sweepAngle = 70f,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR * 0.88f, center.y - baseR * 0.88f),
                    size = Size(baseR * 1.76f, baseR * 1.76f),
                    style = Stroke(width = if (pullBraking) 3.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Live steering deflection arc along rim
            if (active && abs(normX) > 0.06f) {
                val startDeg = if (normX > 0f) -32f else -148f
                val sweepDeg = normX * 64f
                drawArc(
                    color = accentCol.copy(alpha = 0.90f * alpha),
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = Offset(center.x - baseR, center.y - baseR),
                    size = Size(baseR * 2f, baseR * 2f),
                    style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Stem shadow connecting base center to thumb puck
            if (active && puckOffset.getDistance() > 4f) {
                drawLine(
                    color = accentCol.copy(alpha = 0.36f * alpha),
                    start = center,
                    end = puckCenter,
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Sculpted metallic anodized thumb puck
            val puckR = baseR * 0.42f
            drawCircle(
                color = Color(0x70000000).copy(alpha = alpha),
                radius = puckR * 1.06f,
                center = puckCenter + Offset(0f, 3.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    0f to (if (active) accentCol else Color(0xFF475569)).copy(alpha = alpha),
                    0.55f to (if (active) JoyAmber else Color(0xFF283242)).copy(alpha = alpha),
                    1f to Color(0xFF121720).copy(alpha = alpha),
                    center = puckCenter - Offset(puckR * 0.25f, puckR * 0.25f),
                    radius = puckR * 1.25f
                ),
                radius = puckR,
                center = puckCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = (if (active) 0.72f else 0.32f) * alpha),
                radius = puckR,
                center = puckCenter,
                style = Stroke(width = 1.6.dp.toPx())
            )
            // Center concave grip dimple
            drawCircle(
                color = Color(0x6606080D).copy(alpha = alpha),
                radius = puckR * 0.34f,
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
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0D131D).copy(alpha = 0.72f * alpha),
        border = BorderStroke(1.1.dp, JoyNitroCyan.copy(alpha = 0.65f * alpha)),
        modifier = modifier
            .width(142.dp)
            .height(62.dp)
            .clickable(onClick = onCalibrate)
            .testTag("rash_tilt_calibrate")
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxSize().weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Icon(
                    imageVector = Icons.Rounded.ScreenRotation,
                    contentDescription = cdZero,
                    tint = JoyNitroCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (abs(relDeg) < 1.5f) "TILT 0°" else String.format(java.util.Locale.US, "%+.0f°", relDeg),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                    color = if (abs(frac) > 0.25f) JoyAmberBright else TextPrimary
                )
                Icon(
                    imageVector = Icons.Rounded.CenterFocusStrong,
                    contentDescription = cdZero,
                    tint = TextSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Canvas(modifier = Modifier.width(116.dp).height(12.dp)) {
                val w = size.width
                val h = size.height
                drawLine(Color(0xFF283344), Offset(4f, h * 0.5f), Offset(w - 4f, h * 0.5f), 4.dp.toPx(), StrokeCap.Round)
                drawLine(Color(0x66FFFFFF), Offset(w * 0.5f, 1f), Offset(w * 0.5f, h - 1f), 1.5.dp.toPx())
                val dotX = (w * 0.5f + frac * (w * 0.44f)).coerceIn(8f, w - 8f)
                drawCircle(JoyAmberBright, 5.dp.toPx(), Offset(dotX, h * 0.5f))
            }
            Text(
                text = "TAP TO ZERO",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 7.5.sp, letterSpacing = 0.9.sp),
                color = TextSecondary
            )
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
