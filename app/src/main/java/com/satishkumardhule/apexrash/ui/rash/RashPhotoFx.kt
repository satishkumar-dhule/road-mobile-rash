package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sin

private val PoliceRed = Color(0xFFFF1F4B)
private val PoliceBlue = Color(0xFF00A8FF)
private val HazardAmber = Color(0xFFFFA000)
private val FireOrange = Color(0xFFFF5500)
private val ArcCyan = Color(0xFFD8F7FF)
private val TrophyGold = Color(0xFFFFD84D)
private val AcidVolt = Color(0xFFE3F24A)

private const val RAIN_COUNT = 18
private const val EMBER_COUNT = 14
private const val CONFETTI_COUNT = 16

/** Double-flash LED police strobe pattern (on - off - on - long pause). */
private fun strobeDouble(phase01: Float): Float {
    val p = phase01 % 1f
    return when {
        p in 0.00f..0.07f -> 1f
        p in 0.12f..0.19f -> 0.92f
        p in 0.20f..0.28f -> ((0.28f - p) / 0.08f) * 0.45f
        else -> 0f
    }
}

/**
 * Animated BUSTED police-intercept photo overlay:
 * alternating crimson/blue LED lightbar double-strobes, wet-road reflections,
 * sweeping volumetric searchlight, rain glints, and a blinking bodycam REC badge.
 */
@Composable
fun BustedPhotoFxOverlay(
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "bustedFx")
    val phaseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (calmMode) 2600 else 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bustedPhase"
    )
    val sweepState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bustedSweep"
    )

    val rainSeeds = remember { FloatArray(RAIN_COUNT) { ((it * 37 + 13) % 100) / 100f } }
    val beamPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = phaseState.value
        val sw = sweepState.value

        val redPulse = if (calmMode) 0.30f + 0.16f * sin(t * 2f * PI.toFloat()) else strobeDouble(t)
        val bluePulse = if (calmMode) 0.30f - 0.16f * sin(t * 2f * PI.toFloat()) else strobeDouble(t + 0.5f)

        // Sweeping volumetric police searchlight beam cutting diagonally from upper right
        val beamTipX = w * (0.18f + sw * 0.64f)
        beamPath.reset()
        beamPath.moveTo(w * 0.88f, -h * 0.08f)
        beamPath.lineTo(beamTipX - w * 0.14f, h * 1.05f)
        beamPath.lineTo(beamTipX + w * 0.14f, h * 1.05f)
        beamPath.close()
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.16f),
                0.7f to Color(0xFFB3E5FC).copy(alpha = 0.06f),
                1f to Color.Transparent
            )
        )

        // Left crimson patrol lightbar wash + sharp core LED nodes
        if (redPulse > 0.02f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PoliceRed.copy(alpha = 0.62f * redPulse),
                        PoliceRed.copy(alpha = 0.22f * redPulse),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.18f, h * 0.30f),
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = Offset(w * 0.18f, h * 0.30f)
            )
            // Twin bright LED strobe diode cores
            drawCircle(Color.White.copy(alpha = 0.92f * redPulse), radius = 4.dp.toPx(), center = Offset(w * 0.16f, h * 0.29f))
            drawCircle(Color.White.copy(alpha = 0.82f * redPulse), radius = 3.2.dp.toPx(), center = Offset(w * 0.20f, h * 0.29f))
            // Anamorphic horizontal lens flare streak
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, PoliceRed.copy(alpha = 0.85f * redPulse), Color.White.copy(alpha = 0.85f * redPulse), PoliceRed.copy(alpha = 0.85f * redPulse), Color.Transparent),
                    startX = w * 0.0f, endX = w * 0.44f
                ),
                start = Offset(w * 0.0f, h * 0.29f),
                end = Offset(w * 0.44f, h * 0.29f),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            // Wet asphalt shimmering red reflection
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to PoliceRed.copy(alpha = 0.22f * redPulse),
                    1f to PoliceRed.copy(alpha = 0.40f * redPulse)
                ),
                topLeft = Offset(0f, h * 0.62f),
                size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.38f)
            )
        }

        // Right interceptor blue lightbar wash + core LED nodes
        if (bluePulse > 0.02f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        PoliceBlue.copy(alpha = 0.65f * bluePulse),
                        PoliceBlue.copy(alpha = 0.24f * bluePulse),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.82f, h * 0.28f),
                    radius = w * 0.58f
                ),
                radius = w * 0.58f,
                center = Offset(w * 0.82f, h * 0.28f)
            )
            drawCircle(Color.White.copy(alpha = 0.92f * bluePulse), radius = 4.dp.toPx(), center = Offset(w * 0.80f, h * 0.27f))
            drawCircle(Color.White.copy(alpha = 0.82f * bluePulse), radius = 3.2.dp.toPx(), center = Offset(w * 0.84f, h * 0.27f))
            drawLine(
                brush = Brush.horizontalGradient(
                    listOf(Color.Transparent, PoliceBlue.copy(alpha = 0.85f * bluePulse), Color.White.copy(alpha = 0.85f * bluePulse), PoliceBlue.copy(alpha = 0.85f * bluePulse), Color.Transparent),
                    startX = w * 0.56f, endX = w
                ),
                start = Offset(w * 0.56f, h * 0.27f),
                end = Offset(w, h * 0.27f),
                strokeWidth = 2.6.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to PoliceBlue.copy(alpha = 0.22f * bluePulse),
                    1f to PoliceBlue.copy(alpha = 0.42f * bluePulse)
                ),
                topLeft = Offset(w * 0.44f, h * 0.62f),
                size = androidx.compose.ui.geometry.Size(w * 0.56f, h * 0.38f)
            )
        }

        // Glinting rain streaks catching red/blue light
        drawSlantedRain(w, h, t, rainSeeds, PoliceRed.copy(alpha = 0.32f * redPulse + 0.12f), PoliceBlue.copy(alpha = 0.32f * bluePulse + 0.12f))

        // Subtle animated frame edge glow mirroring active strobe side
        val edgeColor = if (redPulse >= bluePulse) PoliceRed else PoliceBlue
        val edgeAlpha = max(redPulse, bluePulse) * 0.55f
        if (edgeAlpha > 0.04f) {
            drawRect(
                color = edgeColor.copy(alpha = edgeAlpha),
                style = Stroke(width = 3.dp.toPx())
            )
        }
    }
}

/** Blinking dashcam REC badge for the top-right corner of the BUSTED card. */
@Composable
fun BustedRecBadge(
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "recBlink")
    val blink by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (calmMode) 1400 else 580, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "recAlpha"
    )
    Surface(
        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
        color = Color(0xD8090A0C),
        border = BorderStroke(1.dp, PoliceRed.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(7.dp)) {
                drawCircle(color = PoliceRed.copy(alpha = blink))
            }
            Text(
                text = "CAM-09",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.9.sp
                ),
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 1
            )
        }
    }
}

/**
 * Animated WRECKED crash-aftermath photo overlay:
 * blinking amber hazard lights, flickering engine fire glow, drifting smoke plumes,
 * rising hot embers, intermittent electric short-circuit arc flash, and sputtering headlamp.
 */
@Composable
fun WreckedPhotoFxOverlay(
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "wreckedFx")
    val cycleState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wreckedCycle"
    )
    val flickerState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (calmMode) 1800 else 430, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wreckedFlicker"
    )

    val emberSeeds = remember { FloatArray(EMBER_COUNT) { ((it * 29 + 7) % 100) / 100f } }
    val rainSeeds = remember { FloatArray(RAIN_COUNT) { ((it * 43 + 19) % 100) / 100f } }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = cycleState.value
        val f = flickerState.value

        // Blinking amber hazard flashers (~1.1 Hz double cycle)
        val hazardRaw = sin(t * 4f * PI.toFloat())
        val hazardOn = if (calmMode) (0.35f + 0.25f * hazardRaw) else if (hazardRaw > 0.1f) 1f else 0.08f

        // Organic flickering engine fire intensity
        val fireFlicker = 0.62f + 0.24f * sin(f * 2f * PI.toFloat()) + 0.14f * sin(f * 6f * PI.toFloat())

        // Soft drifting smoke puffs rising from the downed bike
        for (i in 0 until 3) {
            val sp = (t + i * 0.33f) % 1f
            val sx = w * (0.58f + sin(sp * 4f + i) * 0.08f)
            val sy = h * (0.76f - sp * 0.68f)
            val sr = w * (0.14f + sp * 0.16f)
            val sa = (1f - sp) * 0.24f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1412).copy(alpha = sa), Color.Transparent),
                    center = Offset(sx, sy),
                    radius = sr
                ),
                radius = sr,
                center = Offset(sx, sy)
            )
        }

        // Flickering fire glow from wrecked engine block
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    TrophyGold.copy(alpha = 0.44f * fireFlicker),
                    FireOrange.copy(alpha = 0.36f * fireFlicker),
                    Color.Transparent
                ),
                center = Offset(w * 0.62f, h * 0.72f),
                radius = w * 0.38f
            ),
            radius = w * 0.38f,
            center = Offset(w * 0.62f, h * 0.72f)
        )

        // Blinking twin amber hazard lights + wet road reflection
        val hCenterL = Offset(w * 0.30f, h * 0.68f)
        val hCenterR = Offset(w * 0.78f, h * 0.64f)
        if (hazardOn > 0.15f) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(HazardAmber.copy(alpha = 0.68f * hazardOn), HazardAmber.copy(alpha = 0.18f * hazardOn), Color.Transparent),
                    center = hCenterL,
                    radius = w * 0.20f
                ),
                radius = w * 0.20f,
                center = hCenterL
            )
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(HazardAmber.copy(alpha = 0.64f * hazardOn), HazardAmber.copy(alpha = 0.16f * hazardOn), Color.Transparent),
                    center = hCenterR,
                    radius = w * 0.22f
                ),
                radius = w * 0.22f,
                center = hCenterR
            )
            drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.92f * hazardOn), radius = 3.5.dp.toPx(), center = hCenterL)
            drawCircle(Color(0xFFFFF8E1).copy(alpha = 0.92f * hazardOn), radius = 3.5.dp.toPx(), center = hCenterR)
        }

        // Sputtering cracked headlamp beam on left-bottom corner
        val lampOn = if (calmMode) 0.35f else if ((t > 0.34f && t < 0.39f) || (t > 0.78f && t < 0.81f)) 0.08f else 0.42f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFFFF3C4).copy(alpha = lampOn), Color.Transparent),
                center = Offset(w * 0.22f, h * 0.60f),
                radius = w * 0.28f
            ),
            radius = w * 0.28f,
            center = Offset(w * 0.22f, h * 0.60f)
        )

        // Intermittent electric short-circuit spark arc (skipped in calmMode)
        if (!calmMode && (t in 0.44f..0.47f || t in 0.86f..0.885f)) {
            val ox = w * 0.56f
            val oy = h * 0.66f
            drawCircle(ArcCyan.copy(alpha = 0.88f), radius = 14.dp.toPx(), center = Offset(ox, oy))
            drawLine(ArcCyan, Offset(ox - 10.dp.toPx(), oy - 6.dp.toPx()), Offset(ox + 12.dp.toPx(), oy + 5.dp.toPx()), strokeWidth = 2.dp.toPx())
            drawLine(Color.White, Offset(ox - 6.dp.toPx(), oy + 8.dp.toPx()), Offset(ox + 8.dp.toPx(), oy - 9.dp.toPx()), strokeWidth = 1.6.dp.toPx())
        }

        // Rising hot ember sparks from the wreck
        for (i in 0 until EMBER_COUNT) {
            val seed = emberSeeds[i]
            val ep = (t * 1.4f + seed) % 1f
            val ex = w * (0.42f + seed * 0.42f + sin(ep * 6f + i) * 0.03f)
            val ey = h * (0.86f - ep * 0.82f)
            val ea = (1f - ep) * 0.90f
            drawCircle(
                color = (if ((i and 1) == 0) HazardAmber else FireOrange).copy(alpha = ea),
                radius = (1.1f + (i % 3) * 0.55f).dp.toPx(),
                center = Offset(ex, ey)
            )
        }

        // Warm lit rain streaks
        drawSlantedRain(w, h, t, rainSeeds, HazardAmber.copy(alpha = 0.24f), Color.White.copy(alpha = 0.14f))

        // Pulsing amber rim glow on frame
        drawRect(
            color = HazardAmber.copy(alpha = 0.18f + hazardOn * 0.34f),
            style = Stroke(width = 2.6.dp.toPx())
        )
    }
}

/** Blinking HAZARD tag for top-right corner of the WRECKED card. */
@Composable
fun WreckedHazardBadge(
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "hazBlink")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (calmMode) 1400 else 550, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hazAlpha"
    )
    Surface(
        shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
        color = Color(0xD8090A0C),
        border = BorderStroke(1.dp, HazardAmber.copy(alpha = 0.35f + pulse * 0.60f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Canvas(modifier = Modifier.size(7.dp)) {
                drawCircle(color = HazardAmber.copy(alpha = pulse))
            }
            Text(
                text = "HAZARD",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.9.sp
                ),
                color = HazardAmber.copy(alpha = 0.72f + pulse * 0.28f),
                maxLines = 1
            )
        }
    }
}

/**
 * Animated VICTORY finish-line photo overlay:
 * sweeping stadium spotlights, crisp camera flash bursts, rising gold/volt bokeh sparks,
 * and a traveling chrome sheen sweep.
 */
@Composable
fun VictoryPhotoFxOverlay(
    accent: Color,
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "victoryFx")
    val tState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "victoryT"
    )
    val seeds = remember { FloatArray(CONFETTI_COUNT) { ((it * 31 + 11) % 100) / 100f } }
    val beamPath = remember { Path() }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = tState.value

        // Two crisscrossing stadium spotlight beams sweeping behind the rider
        val swingA = sin(t * 2f * PI.toFloat())
        beamPath.reset()
        beamPath.moveTo(w * 0.14f, h * 1.05f)
        beamPath.lineTo(w * (0.36f + swingA * 0.22f) - w * 0.10f, -h * 0.1f)
        beamPath.lineTo(w * (0.36f + swingA * 0.22f) + w * 0.10f, -h * 0.1f)
        beamPath.close()
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                listOf(accent.copy(alpha = 0.22f), accent.copy(alpha = 0.04f), Color.Transparent)
            )
        )

        beamPath.reset()
        beamPath.moveTo(w * 0.86f, h * 1.05f)
        beamPath.lineTo(w * (0.64f - swingA * 0.22f) - w * 0.10f, -h * 0.1f)
        beamPath.lineTo(w * (0.64f - swingA * 0.22f) + w * 0.10f, -h * 0.1f)
        beamPath.close()
        drawPath(
            path = beamPath,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.18f), accent.copy(alpha = 0.05f), Color.Transparent)
            )
        )

        // Paparazzi camera flash pops (skipped in calmMode)
        if (!calmMode) {
            val flashPos = arrayOf(
                0.22f to 0.42f to 0.12f,
                0.78f to 0.36f to 0.46f,
                0.48f to 0.24f to 0.78f
            )
            for ((pos, startT) in flashPos) {
                val dt = (t - startT + 1f) % 1f
                if (dt < 0.06f) {
                    val alpha = (1f - dt / 0.06f) * 0.88f
                    val c = Offset(w * pos.first, h * pos.second)
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color.White.copy(alpha = alpha), accent.copy(alpha = alpha * 0.35f), Color.Transparent),
                            center = c,
                            radius = 30.dp.toPx()
                        ),
                        radius = 30.dp.toPx(),
                        center = c
                    )
                    drawLine(Color.White.copy(alpha = alpha), Offset(c.x - 16.dp.toPx(), c.y), Offset(c.x + 16.dp.toPx(), c.y), strokeWidth = 1.6.dp.toPx())
                    drawLine(Color.White.copy(alpha = alpha), Offset(c.x, c.y - 16.dp.toPx()), Offset(c.x, c.y + 16.dp.toPx()), strokeWidth = 1.6.dp.toPx())
                }
            }
        }

        // Rising golden / volt trophy bokeh sparks
        for (i in 0 until CONFETTI_COUNT) {
            val seed = seeds[i]
            val p = (t + seed) % 1f
            val x = w * (0.06f + seed * 0.88f + sin(p * 5f + i) * 0.025f)
            val y = h * (1.02f - p * 1.1f)
            val a = sin(p * PI.toFloat()) * 0.78f
            val col = if (i % 3 == 0) AcidVolt else if (i % 3 == 1) TrophyGold else Color.White
            drawCircle(
                color = col.copy(alpha = a),
                radius = (1.3f + (i % 3) * 0.8f).dp.toPx(),
                center = Offset(x, y)
            )
        }

        // Diagonal glossy victory sheen sweep
        val sheenX = -w * 0.35f + t * w * 1.7f
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = 0.20f), Color.Transparent),
                startX = sheenX - w * 0.14f,
                endX = sheenX + w * 0.14f
            ),
            start = Offset(sheenX + w * 0.08f, 0f),
            end = Offset(sheenX - w * 0.08f, h),
            strokeWidth = w * 0.18f
        )
    }
}

/**
 * Subtle living atmosphere over the HOME hero photo:
 * distant red/blue pursuit strobe flickering far down the highway mist +
 * breathing headlight halo + rain glints.
 */
@Composable
fun HomePhotoFxOverlay(
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "homePhotoFx")
    val tState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (calmMode) 3600 else 1850, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "homePhotoT"
    )
    val rainSeeds = remember { FloatArray(RAIN_COUNT) { ((it * 53 + 9) % 100) / 100f } }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = tState.value

        // Whisper-soft cool ambient horizon glow preserving moody rain photography
        val breath = 0.72f + 0.28f * sin(t * 2f * PI.toFloat())
        if (!calmMode) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0xFFB8C9DC).copy(alpha = 0.08f * breath), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.34f),
                    radius = w * 0.55f
                ),
                radius = w * 0.55f,
                center = Offset(w * 0.50f, h * 0.34f)
            )
        }

        // Subtle cinema rain catching natural overcast light
        drawSlantedRain(w, h, t, rainSeeds, Color.White.copy(alpha = 0.14f), Color(0xFFB8C9DC).copy(alpha = 0.09f))
    }
}

/**
 * Subtle living showroom bay FX over the GARAGE photo:
 * overhead lightbar hum/sheen, tiny blinking security LED, and floating sunlit dust motes.
 */
@Composable
fun GaragePhotoFxOverlay(
    accent: Color,
    calmMode: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "garagePhotoFx")
    val tState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "garagePhotoT"
    )
    val motes = remember { FloatArray(10) { ((it * 41 + 17) % 100) / 100f } }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val t = tState.value

        // Overhead concrete bay fluorescent tube flicker (very gentle realism)
        val tubeFlicker = if (calmMode || (t !in 0.62f..0.64f)) 0.20f else 0.08f
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = tubeFlicker),
                0.45f to accent.copy(alpha = 0.05f),
                1f to Color.Transparent
            ),
            size = androidx.compose.ui.geometry.Size(w, h * 0.55f)
        )

        // Sweeping showroom glossy spotlight beam across the bike
        val beamX = -w * 0.25f + t * w * 1.5f
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, accent.copy(alpha = 0.14f), Color.White.copy(alpha = 0.16f), accent.copy(alpha = 0.14f), Color.Transparent),
                startX = beamX - w * 0.18f,
                endX = beamX + w * 0.18f
            ),
            start = Offset(beamX + w * 0.06f, 0f),
            end = Offset(beamX - w * 0.06f, h),
            strokeWidth = w * 0.22f
        )

        // Tiny blinking red bike alarm/immobilizer LED pulse
        val ledOn = (t * 4f) % 1f < 0.22f
        if (ledOn) {
            val ledPos = Offset(w * 0.66f, h * 0.52f)
            drawCircle(
                brush = Brush.radialGradient(listOf(PoliceRed.copy(alpha = 0.72f), Color.Transparent), ledPos, 10.dp.toPx()),
                radius = 10.dp.toPx(),
                center = ledPos
            )
            drawCircle(Color.White.copy(alpha = 0.90f), radius = 2.dp.toPx(), center = ledPos)
        }

        // Drifting illuminated dust motes in the garage light cone
        for (i in motes.indices) {
            val s = motes[i]
            val mp = (t * 0.7f + s) % 1f
            val mx = w * (0.12f + s * 0.76f + sin(mp * 6f + i) * 0.02f)
            val my = h * (0.15f + mp * 0.72f)
            val ma = abs(sin(mp * PI.toFloat())) * 0.42f
            drawCircle(Color(0xFFFFF8DC).copy(alpha = ma), radius = 1.2.dp.toPx(), center = Offset(mx, my))
        }
    }
}

private fun DrawScope.drawSlantedRain(
    w: Float,
    h: Float,
    t: Float,
    seeds: FloatArray,
    colorA: Color,
    colorB: Color
) {
    val len = h * 0.12f
    for (i in seeds.indices) {
        val s = seeds[i]
        val ry = ((t * 2.2f + s * 1.3f) % 1.2f) - 0.15f
        val rx = (s + (i % 5) * 0.03f) % 1f
        val x0 = rx * w
        val y0 = ry * h
        drawLine(
            color = if ((i and 1) == 0) colorA else colorB,
            start = Offset(x0, y0),
            end = Offset(x0 - len * 0.24f, y0 + len),
            strokeWidth = 1.1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}
