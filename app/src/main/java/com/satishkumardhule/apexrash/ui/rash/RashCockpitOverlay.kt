package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private object CockpitDrawCache {
    val fallbackPath = Path()
    val visorVignetteBrush = Brush.radialGradient(
        0.0f to Color.Transparent,
        0.70f to Color.Transparent,
        0.94f to Color(0x88080A0F),
        1.0f to Color(0xCC06080D),
        center = Offset.Zero,
        radius = 1f
    )
    val windscreenSheenBrush = Brush.horizontalGradient(
        listOf(Color.Transparent, Color(0x55A7DEFF), Color.Transparent)
    )
    val tripleClampBrush = Brush.horizontalGradient(
        listOf(Color(0xFF1A2029), Color(0xFF566375), Color(0xFF1A2029))
    )
    val gloveCuffBrush = Brush.verticalGradient(
        listOf(Color(0xFF28303D), Color(0xFF10131A))
    )
    val glovePalmBrush = Brush.verticalGradient(
        listOf(Color(0xFF2E3644), Color(0xFF12161E))
    )
    val gloveKnuckleBrush = Brush.horizontalGradient(
        listOf(Color(0xFF3E4959), Color(0xFF6B798E), Color(0xFF2D3542))
    )
    val pipeBrush = Brush.verticalGradient(
        listOf(Color(0xFF323A46), Color(0xFFF2F7FC), Color(0xFF8392A6), Color(0xFF1C222B))
    )
}

/**
 * First-person onboard helmet/cockpit view drawn when cameraView == HELMET.
 * Features clip-on handlebars, gloved hands, brake fluid reservoir, curved tinted
 * windscreen glass sheen, live shift-light LED array, and subtle visor edge framing.
 */
internal fun DrawScope.drawFirstPersonCockpit(
    state: RashUiState,
    bikeColor: Color,
    accentColor: Color,
    tempPath: Path? = null
) {
    val w = size.width
    val h = size.height
    val u = min(w, h) / 400f
    val steerRoll = state.playerLean * 10f
    val suspBounce = (state.suspOffset * 68f * u).coerceIn(-6f * u, 6f * u)
    val diveY = -state.pitch * 12f * u + suspBounce
    val dashCx = w * 0.5f
    val dashBaseY = h * 0.875f + diveY

    // Windscreen rain droplets streaking gently across visor during monsoon tracks
    val curTrack = RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    if (curTrack.biome.weather == com.satishkumardhule.apexrash.rash.RashWeather.RAIN && !state.inTunnel) {
        val dropSpeed = (state.playerSpeed / 90f).coerceIn(0.4f, 1.8f)
        for (i in 0 until 16) {
            val seed = i * 57.3f
            val dx = (w * 0.12f) + (((seed * 13.7f) % (w * 0.76f)))
            val dy = h - (((seed * 29.1f + state.raceTimeSec * 240f * dropSpeed) % h))
            drawLine(
                (if (i % 3 == 0) Color(0x55DCE6F2) else Color(0x44B6C6D8)),
                Offset(dx, dy),
                Offset(dx + (dx - w * 0.5f) * 0.04f, dy + 15f * u),
                strokeWidth = 2.0f * u,
                cap = StrokeCap.Round
            )
        }
    }

    // Curved dark inner helmet visor vignette around outer frame (keeps center crystal clear!)
    val vigR = (maxOf(w, h) * 0.72f).coerceAtLeast(1f)
    val vigCx = w * 0.5f
    val vigCy = h * 0.45f
    withTransform({
        translate(left = vigCx, top = vigCy)
        scale(scaleX = vigR, scaleY = vigR, pivot = Offset.Zero)
    }) {
        drawRect(
            brush = CockpitDrawCache.visorVignetteBrush,
            topLeft = Offset(-vigCx / vigR, -vigCy / vigR),
            size = Size(w / vigR, h / vigR)
        )
    }

    rotate(degrees = -steerRoll * 0.55f, pivot = Offset(dashCx, dashBaseY + 60f * u)) {
        // Subtle curved windscreen bubble top edge sheen
        drawArc(
            brush = CockpitDrawCache.windscreenSheenBrush,
            startAngle = -155f,
            sweepAngle = 130f,
            useCenter = false,
            topLeft = Offset(dashCx - 165f * u, dashBaseY - 220f * u),
            size = Size(330f * u, 210f * u),
            style = Stroke(width = 3.2f * u, cap = StrokeCap.Round)
        )

        // Sculpted upper fairing nose cowl framing the TFT dash (zero-alloc path reuse)
        val cowl = tempPath ?: CockpitDrawCache.fallbackPath
        cowl.reset()
        cowl.moveTo(dashCx - 178f * u, dashBaseY + 120f * u)
        cowl.lineTo(dashCx - 150f * u, dashBaseY - 56f * u)
        cowl.lineTo(dashCx - 66f * u, dashBaseY - 96f * u)
        cowl.lineTo(dashCx + 66f * u, dashBaseY - 96f * u)
        cowl.lineTo(dashCx + 150f * u, dashBaseY - 56f * u)
        cowl.lineTo(dashCx + 178f * u, dashBaseY + 120f * u)
        cowl.close()
        drawPath(
            cowl,
            Brush.verticalGradient(listOf(bikeColor.copy(alpha = 0.94f), Color(0xFF14181F)), dashBaseY - 96f * u, dashBaseY + 60f * u)
        )
        drawLine(accentColor.copy(alpha = 0.92f), Offset(dashCx - 64f * u, dashBaseY - 94f * u), Offset(dashCx + 64f * u, dashBaseY - 94f * u), 3f * u)

        // Brushed CNC alloy triple clamp, fork tops & steering stem nut
        drawRoundRect(
            CockpitDrawCache.tripleClampBrush,
            Offset(dashCx - 74f * u, dashBaseY - 38f * u),
            Size(148f * u, 16f * u),
            CornerRadius(6f * u, 6f * u)
        )
        for (side in -1..1 step 2) {
            val fx = side * 60f
            drawCircle(Color(0xFF10141B), 10f * u, Offset(dashCx + fx * u, dashBaseY - 30f * u))
            drawCircle(accentColor.copy(alpha = 0.85f), 6.5f * u, Offset(dashCx + fx * u, dashBaseY - 30f * u))
            drawCircle(Color(0xFFD6E0EC), 2.2f * u, Offset(dashCx + fx * u - 1.5f * u, dashBaseY - 31.5f * u))
        }
        drawCircle(Color(0xFF11151C), 9f * u, Offset(dashCx, dashBaseY - 26f * u))
        drawCircle(Color(0xFF8B99AC), 5.5f * u, Offset(dashCx, dashBaseY - 26f * u))

        // Clip-on racing handlebars + CNC levers + knurled grips + billet bar-ends
        drawLine(Color(0xFF0A0D12), Offset(dashCx - 208f * u, dashBaseY - 7f * u), Offset(dashCx - 64f * u, dashBaseY - 33f * u), 17f * u, StrokeCap.Round)
        drawLine(Color(0xFF4C5869), Offset(dashCx - 206f * u, dashBaseY - 10f * u), Offset(dashCx - 64f * u, dashBaseY - 35f * u), 6f * u, StrokeCap.Round)
        drawLine(Color(0xFF0A0D12), Offset(dashCx + 208f * u, dashBaseY - 7f * u), Offset(dashCx + 64f * u, dashBaseY - 33f * u), 17f * u, StrokeCap.Round)
        drawLine(Color(0xFF4C5869), Offset(dashCx + 206f * u, dashBaseY - 10f * u), Offset(dashCx + 64f * u, dashBaseY - 35f * u), 6f * u, StrokeCap.Round)
        // Clutch & Brake CNC alloy levers sweeping forward-outward
        drawLine(Color(0xFFB4C0D0), Offset(dashCx - 118f * u, dashBaseY - 31f * u), Offset(dashCx - 196f * u, dashBaseY - 21f * u), 4.2f * u, StrokeCap.Round)
        drawLine(Color(0xFFB4C0D0), Offset(dashCx + 118f * u, dashBaseY - 31f * u), Offset(dashCx + 196f * u, dashBaseY - 21f * u), 4.2f * u, StrokeCap.Round)
        // Anodized bar-end weights
        drawCircle(accentColor, 6.5f * u, Offset(dashCx - 212f * u, dashBaseY - 6f * u))
        drawCircle(accentColor, 6.5f * u, Offset(dashCx + 212f * u, dashBaseY - 6f * u))
        // Brake master cylinder fluid cup on right bar
        drawRoundRect(Color(0xFF1A2029), Offset(dashCx + 84f * u, dashBaseY - 58f * u), Size(20f * u, 16f * u), CornerRadius(4f * u, 4f * u))
        drawRoundRect(Color(0xFFD8B979).copy(alpha = 0.85f), Offset(dashCx + 88f * u, dashBaseY - 53f * u), Size(12f * u, 7f * u), CornerRadius(2f * u, 2f * u))

        // Sculpted armored gloves gripping bars (lift attacking hand off clip-on bar cleanly!)
        val swingingLeft = state.attackAnim > 0.05f && !state.attackIsKick && state.attackSide < 0
        val swingingRight = state.attackAnim > 0.05f && !state.attackIsKick && state.attackSide > 0
        val gripY = dashBaseY - 14f * u
        for (side in -1..1 step 2) {
            val isLeft = side < 0
            if ((isLeft && swingingLeft) || (!isLeft && swingingRight)) continue
            val s = side.toFloat()
            val gripX = dashCx + s * 166f * u
            // Cuff / wrist guard
            drawRoundRect(
                CockpitDrawCache.gloveCuffBrush,
                Offset(gripX - 16f * u + s * 6f * u, gripY + 4f * u),
                Size(32f * u, 24f * u),
                CornerRadius(9f * u, 9f * u)
            )
            // Main armored palm & fingers wrapped around grip
            drawRoundRect(
                CockpitDrawCache.glovePalmBrush,
                Offset(gripX - 24f * u, gripY - 18f * u),
                Size(48f * u, 33f * u),
                CornerRadius(12f * u, 12f * u)
            )
            // Molded carbon-fiber knuckle shell + 4 segmented finger ridges
            drawRoundRect(
                CockpitDrawCache.gloveKnuckleBrush,
                Offset(gripX - 18f * u, gripY - 15f * u),
                Size(36f * u, 9f * u),
                CornerRadius(4f * u, 4f * u)
            )
            for (fg in 0..3) {
                drawRoundRect(
                    Color(0xFF1A2029),
                    Offset(gripX - 16f * u + fg * 8.5f * u, gripY - 5f * u),
                    Size(7f * u, 12f * u),
                    CornerRadius(3f * u, 3f * u)
                )
            }
            // Inward thumb wrap
            drawRoundRect(
                Color(0xFF242B37),
                Offset(gripX - s * 22f * u - 6f * u, gripY - 8f * u),
                Size(13f * u, 16f * u),
                CornerRadius(5f * u, 5f * u)
            )
        }

        // Central Carbon/Steel TFT Race Instrument Cluster Bezel
        val dw = 152f * u
        val dh = 56f * u
        drawRoundRect(Color(0xFF10141A), Offset(dashCx - dw * 0.5f, dashBaseY - 84f * u), Size(dw, dh), CornerRadius(8f * u, 8f * u))
        drawRoundRect(Color(0xFF64748B).copy(alpha = 0.72f), Offset(dashCx - dw * 0.5f, dashBaseY - 84f * u), Size(dw, dh), CornerRadius(8f * u, 8f * u), style = Stroke(width = 1.6f * u))
        drawLine(Color(0xFFE3F24A).copy(alpha = 0.78f), Offset(dashCx - dw * 0.42f, dashBaseY - 28f * u), Offset(dashCx + dw * 0.42f, dashBaseY - 28f * u), 1.8f * u)

        // 10-LED MotoGP RPM Shift Light Array across top of TFT dash!
        val rpm = state.rpm.coerceIn(0f, 1f)
        val leds = 10
        val ledStep = (dw - 24f * u) / leds
        for (i in 0 until leds) {
            val thresh = (i + 1).toFloat() / leds
            val lit = rpm >= thresh
            val col = when {
                state.isNitroActive && lit -> Color(0xFF53A9DB)
                i >= 8 -> if (lit) Color(0xFFD9303E) else Color(0xFF331418)
                i >= 5 -> if (lit) Color(0xFFE5B23A) else Color(0xFF332810)
                else -> if (lit) Color(0xFF2FB377) else Color(0xFF102A1E)
            }
            val ledCenter = Offset(dashCx - dw * 0.5f + 16f * u + i * ledStep, dashBaseY - 72f * u)
            if (lit) {
                drawCircle(col.copy(alpha = 0.42f), 8.2f * u, ledCenter)
            }
            drawCircle(col, 3.6f * u, ledCenter)
        }

        // Combined Tire Grip / Traction Circle Load Bar along bottom of TFT dash
        val gripW = dw - 24f * u
        val gripFrac = state.gripLoad.coerceIn(0f, 1f)
        drawRoundRect(Color(0xFF1D2430), Offset(dashCx - gripW * 0.5f, dashBaseY - 40f * u), Size(gripW, 7f * u), CornerRadius(3f * u, 3f * u))
        val gripCol = when {
            state.gripLoad > 0.92f -> Color(0xFFFF3852)
            state.gripLoad > 0.72f -> Color(0xFFFFB74D)
            else -> Color(0xFF62F5A8)
        }
        drawRoundRect(gripCol, Offset(dashCx - gripW * 0.5f, dashBaseY - 40f * u), Size(gripW * gripFrac, 7f * u), CornerRadius(3f * u, 3f * u))

        // First-person articulated 2.5D shaded leather kick, carbon-knuckle fist, knurled pipe, or forged chain
        if (state.attackAnim > 0.04f) {
            val sideF = if (state.attackSide >= 0) 1f else -1f
            val p = (1f - state.attackAnim).coerceIn(0f, 1f)
            val ext = when {
                p < 0.16f -> (p / 0.16f) * 0.2f
                p < 0.42f -> 0.2f + 0.85f * (1f - (1f - ((p - 0.16f) / 0.26f)).let { it * it * it })
                p < 0.62f -> 1.05f - sin(((p - 0.42f) / 0.20f) * PI.toFloat()) * 0.08f
                else -> (1f - ((p - 0.62f) / 0.38f)).coerceIn(0f, 1f)
            }
            val a = (1f - ((p - 0.72f) / 0.28f).coerceIn(0f, 1f))
            if (state.attackIsKick) {
                // Shaded leather thigh & knee armor sweeping into reinforced racing boot
                val hip = Offset(dashCx + sideF * 116f * u, dashBaseY + 92f * u)
                val ankle = Offset(
                    dashCx + sideF * (138f + 78f * ext) * u,
                    dashBaseY + (48f - 94f * ext) * u
                )
                val mid = Offset((hip.x + ankle.x) * 0.5f, (hip.y + ankle.y) * 0.5f)
                // Drop shadow + shaded leather cylinder + specular highlight ridge + knee puck
                drawLine(Color(0xFF06080C).copy(alpha = 0.65f * a), hip, ankle, 36f * u, StrokeCap.Round)
                drawLine(
                    Brush.linearGradient(listOf(Color(0xFF28303D).copy(alpha = a), Color(0xFF14181F).copy(alpha = a)), hip, ankle),
                    hip, ankle, 30f * u, StrokeCap.Round
                )
                drawLine(Color(0xFF475468).copy(alpha = 0.55f * a), Offset(hip.x - sideF * 5f * u, hip.y - 4f * u), Offset(ankle.x - sideF * 4f * u, ankle.y - 3f * u), 8f * u, StrokeCap.Round)
                drawLine(accentColor.copy(alpha = 0.85f * a), Offset(hip.x + sideF * 4f * u, hip.y), Offset(ankle.x + sideF * 4f * u, ankle.y), 4.2f * u, StrokeCap.Round)
                // Molded knee slider puck
                drawOval(Color(0xFF394352).copy(alpha = a), Offset(mid.x - 14f * u, mid.y - 11f * u), Size(28f * u, 22f * u))
                drawOval(Color(0xFFD0DBE8).copy(alpha = 0.55f * a), Offset(mid.x - 8f * u, mid.y - 6f * u), Size(14f * u, 9f * u))
                withTransform({
                    translate(left = ankle.x, top = ankle.y)
                    scale(scaleX = sideF, scaleY = 1f, pivot = Offset.Zero)
                    rotate(degrees = -18f + 14f * ext, pivot = Offset.Zero)
                }) {
                    val boot = tempPath ?: CockpitDrawCache.fallbackPath
                    boot.reset()
                    boot.moveTo(-18f * u, -16f * u)
                    boot.lineTo(24f * u, -9f * u)
                    boot.quadraticTo(48f * u, -2f * u, 44f * u, 17f * u)
                    boot.lineTo(-20f * u, 19f * u)
                    boot.close()
                    drawPath(boot, Brush.verticalGradient(listOf(Color(0xFF2B3340).copy(alpha = a), Color(0xFF0E1117).copy(alpha = a)), -16f * u, 19f * u))
                    drawPath(boot, Color(0xFF080907).copy(alpha = a), style = Stroke(2.8f * u, join = StrokeJoin.Round))
                    // Lugged rubber sole + shin plate + titanium toe-slider
                    drawRoundRect(Color(0xFF090B0E).copy(alpha = a), Offset(-18f * u, 14f * u), Size(60f * u, 6f * u), CornerRadius(3f * u, 3f * u))
                    drawRoundRect(Color(0xFF515E72).copy(alpha = 0.8f * a), Offset(-14f * u, -12f * u), Size(14f * u, 20f * u), CornerRadius(4f * u, 4f * u))
                    drawRoundRect(Color(0xFFE3ECF6).copy(alpha = 0.92f * a), Offset(22f * u, 2f * u), Size(19f * u, 10f * u), CornerRadius(4f * u, 4f * u))
                }
            } else {
                // Shaded armored leather sleeve + forearm armor leading into weapon/fist
                val origin = Offset(dashCx + sideF * 168f * u, dashBaseY + 14f * u)
                val fistPos = Offset(
                    dashCx + sideF * (155f + 46f * ext) * u,
                    dashBaseY - (18f + 102f * ext) * u
                )
                drawLine(Color(0xFF07090D).copy(alpha = 0.65f * a), origin, fistPos, 29f * u, StrokeCap.Round)
                drawLine(
                    Brush.linearGradient(listOf(Color(0xFF28303D).copy(alpha = a), Color(0xFF14181F).copy(alpha = a)), origin, fistPos),
                    origin, fistPos, 24f * u, StrokeCap.Round
                )
                drawLine(Color(0xFF536073).copy(alpha = 0.50f * a), Offset(origin.x - sideF * 3f * u, origin.y - 3f * u), Offset(fistPos.x - sideF * 3f * u, fistPos.y - 3f * u), 6f * u, StrokeCap.Round)
                drawLine(accentColor.copy(alpha = 0.85f * a), Offset(origin.x + sideF * 3f * u, origin.y), Offset(fistPos.x + sideF * 3f * u, fistPos.y), 3.6f * u, StrokeCap.Round)
                val fistScale = 1f + 0.38f * ext
                withTransform({
                    translate(left = fistPos.x, top = fistPos.y)
                    scale(scaleX = sideF * fistScale, scaleY = fistScale, pivot = Offset.Zero)
                    rotate(degrees = -22f + 16f * ext, pivot = Offset.Zero)
                }) {
                    if (state.equippedWeapon == RashWeapon.PIPE) {
                        // Brushed steel pipe with crosshatched rubber grip and dark hollow end bore
                        drawRoundRect(
                            CockpitDrawCache.pipeBrush,
                            Offset(-14f * u, -8f * u),
                            Size(116f * u, 15f * u),
                            CornerRadius(4f * u, 4f * u)
                        )
                        drawOval(Color(0xFF0A0D12).copy(alpha = a), Offset(97f * u, -6f * u), Size(6f * u, 11f * u))
                        drawRoundRect(Color(0xFF161A22).copy(alpha = a), Offset(-12f * u, -8.5f * u), Size(28f * u, 16f * u), CornerRadius(3f * u, 3f * u))
                    } else if (state.equippedWeapon == RashWeapon.CHAIN) {
                        for (lk in 0..5) {
                            val lx = (12f + lk * 17f) * u
                            val ly = sin(lk * 0.9f + p * 8f) * 14f * u
                            drawRoundRect(
                                Color(0xFF0B0E14).copy(alpha = 0.7f * a),
                                Offset(lx - 1f * u, ly - 6f * u),
                                Size(17f * u, 12f * u),
                                CornerRadius(5f * u, 5f * u),
                                style = Stroke(width = 5.2f * u)
                            )
                            drawRoundRect(
                                Brush.verticalGradient(listOf(Color(0xFFDCE4EF).copy(alpha = a), Color(0xFF5D6A7E).copy(alpha = a))),
                                Offset(lx, ly - 5f * u),
                                Size(15f * u, 10f * u),
                                CornerRadius(4f * u, 4f * u),
                                style = Stroke(width = 3.2f * u)
                            )
                            drawCircle(Color(0xFFD99A46).copy(alpha = a), 1.8f * u, Offset(lx + 14f * u, ly))
                        }
                    }
                    // Foreshortened clenched carbon-knuckle glove
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF28303D).copy(alpha = a), Color(0xFF0E1218).copy(alpha = a))),
                        Offset(-18f * u, -15f * u), Size(38f * u, 30f * u), CornerRadius(9f * u, 9f * u)
                    )
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF525F73).copy(alpha = a), Color(0xFF222834).copy(alpha = a))),
                        Offset(4f * u, -14f * u), Size(16f * u, 26f * u), CornerRadius(6f * u, 6f * u)
                    )
                    for (k in 0..3) {
                        drawCircle(Color(0xFFD6E2F0).copy(alpha = 0.80f * a), 2.8f * u, Offset(13.5f * u, (-9f + k * 6f) * u))
                    }
                }
            }
        }
    }
}

/**
 * Ultra-slim translucent curved track spline minimap anchored flush along the far-right
 * safe perimeter margin so it NEVER overlaps the central highway, horizon, traffic, or rivals!
 */
@Composable
fun RashEdgeMinimap(
    state: RashUiState,
    onToggle: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CutCornerShape(topEnd = if (compact) 7.dp else 8.dp, bottomStart = if (compact) 7.dp else 8.dp),
        color = Color(0xB8090A0C),
        border = BorderStroke(
            1.dp,
            when {
                state.sirenActive -> Color(0xCCF53852)
                state.upcomingFork != null -> Color(0xCCF2BE4B)
                else -> Color(0x55FFFFFF)
            }
        ),
        modifier = modifier
            .width(if (compact) 44.dp else 56.dp)
            .height(if (compact) 96.dp else 176.dp)
            .clickable(onClick = onToggle)
            .testTag("rash_edge_minimap")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = if (compact) 3.dp else 5.dp, horizontal = if (compact) 3.dp else 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val remainM = ((state.trackLength - state.playerZ).coerceAtLeast(0f)).toInt()
            val topLabel = when {
                state.upcomingFork != null -> "FORK"
                state.activeBranch != com.satishkumardhule.apexrash.rash.RouteBranch.MAIN ->
                    if (state.activeBranch == com.satishkumardhule.apexrash.rash.RouteBranch.LEFT) "◀ L" else "R ▶"
                remainM >= 1000 -> "${String.format(java.util.Locale.US, "%.1f", remainM / 1000f)}K"
                else -> "${remainM}M"
            }
            Text(
                text = topLabel,
                color = if (state.upcomingFork != null) Color(0xFFFFCF6E) else Color(0xDDFFFFFF),
                fontFamily = DisplayFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 7.sp else 8.sp,
                maxLines = 1
            )

            val segSteps = 44
            val ptsX = remember { FloatArray(segSteps + 1) }
            val leftPtsX = remember { FloatArray(segSteps + 1) }
            val rightPtsX = remember { FloatArray(segSteps + 1) }
            val splitFracs = remember { FloatArray(segSteps + 1) }
            val entPt = remember { FloatArray(2) }
            val roadPath = remember { Path() }
            val leftBranchPath = remember { Path() }
            val rightBranchPath = remember { Path() }
            val arrowPath = remember { Path() }
            val roadBgStroke = remember { Stroke(width = 10f, cap = StrokeCap.Round) }
            val roadStroke = remember { Stroke(width = 4.6f, cap = StrokeCap.Round) }
            val branchActiveStroke = remember { Stroke(width = 5.2f, cap = StrokeCap.Round) }
            val branchIdleStroke = remember { Stroke(width = 3.6f, cap = StrokeCap.Round) }

            Canvas(modifier = Modifier.fillMaxSize().padding(top = 3.dp, bottom = 2.dp)) {
                val mw = size.width
                val mh = size.height
                val segments = state.segments
                if (segments.isEmpty()) return@Canvas
                val forks = state.forks
                val lastSegIdx = segments.lastIndex

                val segLen = RashCatalog.segmentLengthMeters
                val lookAheadM = 460f
                val lookBehindM = 55f
                val totalSpan = lookAheadM + lookBehindM

                fun forkSplitAt(z: Float): Float {
                    for (fi in 0 until forks.size) {
                        val f = forks[fi]
                        if (z >= f.startZ && z <= f.endZ) {
                            val ramp = 85f
                            val raw = when {
                                z < f.startZ + ramp -> ((z - f.startZ) / ramp).coerceIn(0f, 1f)
                                z > f.endZ - ramp -> ((f.endZ - z) / ramp).coerceIn(0f, 1f)
                                else -> 1f
                            }
                            return raw * raw * (3f - 2f * raw)
                        }
                    }
                    return 0f
                }

                // Single-pass spline computation + Y-split bifurcation points (zero GC!)
                var dxSum = 0f
                var curOff = 0f
                var maxAheadCurve = 0f
                val stepM = lookAheadM / segSteps
                val hasForks = forks.isNotEmpty()
                roadPath.reset()
                for (k in 0..segSteps) {
                    val mAhead = k * stepM
                    val zAtK = state.playerZ + mAhead
                    val sIdx = (zAtK / segLen).toInt().coerceIn(0, lastSegIdx)
                    val c = segments[sIdx].curve
                    val absC = abs(c)
                    if (absC > maxAheadCurve) maxAheadCurve = absC
                    dxSum += c * 0.14f
                    curOff += dxSum * 0.045f
                    val sf = if (hasForks) forkSplitAt(zAtK) else 0f
                    splitFracs[k] = sf
                    val cx = (mw * 0.5f + curOff * 1.05f).coerceIn(12f, mw - 12f)
                    ptsX[k] = cx
                    val sepPx = sf * (mw * 0.28f)
                    leftPtsX[k] = (cx - sepPx).coerceIn(5f, mw - 5f)
                    rightPtsX[k] = (cx + sepPx).coerceIn(5f, mw - 5f)
                    val py = mh * ((lookAheadM - mAhead) / totalSpan)
                    if (k == 0) roadPath.moveTo(cx, py) else roadPath.lineTo(cx, py)
                }

                // Main highway spline (dimmed where split is active)
                val splineColor = when {
                    maxAheadCurve > 3.4f -> Color(0x99FF6B57)
                    maxAheadCurve > 2.3f -> Color(0x99FFCF5C)
                    else -> Color(0x70E6EDF5)
                }
                drawPath(roadPath, Color(0x55000000), style = roadBgStroke)
                drawPath(roadPath, splineColor, style = roadStroke)

                // Draw diverging Y-split LEFT and RIGHT highway arms whenever any fork falls inside lookahead!
                var hasSplitInView = false
                if (hasForks) {
                    for (k in 0..segSteps) {
                        if (splitFracs[k] > 0.02f) {
                            hasSplitInView = true
                            break
                        }
                    }
                }
                if (hasSplitInView) {
                    var drawRun = false
                    leftBranchPath.reset()
                    rightBranchPath.reset()
                    for (k in 0..segSteps) {
                        val py = mh * ((lookAheadM - k * stepM) / totalSpan)
                        if (splitFracs[k] > 0.01f) {
                            if (!drawRun) {
                                val prevK = (k - 1).coerceAtLeast(0)
                                val prevPy = mh * ((lookAheadM - prevK * stepM) / totalSpan)
                                leftBranchPath.moveTo(ptsX[prevK], prevPy)
                                rightBranchPath.moveTo(ptsX[prevK], prevPy)
                                drawRun = true
                            }
                            leftBranchPath.lineTo(leftPtsX[k], py)
                            rightBranchPath.lineTo(rightPtsX[k], py)
                        } else if (drawRun) {
                            leftBranchPath.lineTo(ptsX[k], py)
                            rightBranchPath.lineTo(ptsX[k], py)
                            drawRun = false
                        }
                    }
                    val targetBranch = if (state.activeBranch != com.satishkumardhule.apexrash.rash.RouteBranch.MAIN) {
                        state.activeBranch
                    } else {
                        state.aimedBranch
                    }
                    val leftActive = targetBranch == com.satishkumardhule.apexrash.rash.RouteBranch.LEFT
                    val rightActive = targetBranch == com.satishkumardhule.apexrash.rash.RouteBranch.RIGHT
                    drawPath(
                        leftBranchPath,
                        if (leftActive) Color(0xEEFFCF6E) else Color(0x8864748B),
                        style = if (leftActive) branchActiveStroke else branchIdleStroke
                    )
                    drawPath(
                        rightBranchPath,
                        if (rightActive) Color(0xEE4BE3FF) else Color(0x8864748B),
                        style = if (rightActive) branchActiveStroke else branchIdleStroke
                    )
                }

                fun mapEntity(
                    z: Float,
                    normX: Float,
                    branch: com.satishkumardhule.apexrash.rash.RouteBranch = com.satishkumardhule.apexrash.rash.RouteBranch.MAIN,
                    out: FloatArray = entPt
                ): Boolean {
                    val dz = z - state.playerZ
                    if (dz < -lookBehindM || dz > lookAheadM) return false
                    val frac = (dz / lookAheadM).coerceIn(0f, 1f)
                    val idx = (frac * segSteps).toInt().coerceIn(0, segSteps)
                    val py = mh * ((lookAheadM - dz) / totalSpan)
                    val anchorX = when (branch) {
                        com.satishkumardhule.apexrash.rash.RouteBranch.LEFT -> if (splitFracs[idx] > 0.02f) leftPtsX[idx] else ptsX[idx]
                        com.satishkumardhule.apexrash.rash.RouteBranch.RIGHT -> if (splitFracs[idx] > 0.02f) rightPtsX[idx] else ptsX[idx]
                        com.satishkumardhule.apexrash.rash.RouteBranch.MAIN -> ptsX[idx]
                    }
                    out[0] = (anchorX + normX * 3.8f).coerceIn(3f, mw - 3f)
                    out[1] = py
                    return true
                }

                // Finish line tick when inside lookahead window
                val finDz = state.trackLength - state.playerZ
                if (finDz in 0f..lookAheadM && mapEntity(state.trackLength, 0f)) {
                    drawLine(Color(0xFFFFCF6E), Offset(entPt[0] - 8f, entPt[1]), Offset(entPt[0] + 8f, entPt[1]), strokeWidth = 3f)
                }

                // Faint traffic ticks on respective branches
                val oncomingDot = Color(0x88FF7A7A)
                val sameWayDot = Color(0x88B8C6D6)
                val traffic = state.traffic
                for (i in 0 until traffic.size) {
                    val car = traffic[i]
                    if (!mapEntity(car.z, car.x, car.branch)) continue
                    drawCircle(
                        color = if (car.oncoming) oncomingDot else sameWayDot,
                        radius = 1.8f,
                        center = Offset(entPt[0], entPt[1])
                    )
                }

                // Rival riders & police interceptors across BOTH branches!
                val rivals = state.rivals
                val copPulseWeight = smoothBeaconWeight(sin(state.raceTimeSec * 6f))
                val copPulseCol = androidx.compose.ui.graphics.lerp(Color(0xFF4DABF7), Color(0xFFFF2E4C), copPulseWeight)
                val rivalDotCol = Color(0xFFFF9F2E)
                for (i in 0 until rivals.size) {
                    val r = rivals[i]
                    if (r.wrecked) continue
                    if (!mapEntity(r.z, r.x, r.branch)) continue
                    drawCircle(
                        color = if (r.isCop) copPulseCol else rivalDotCol,
                        radius = if (r.isCop) 3.6f else 2.7f,
                        center = Offset(entPt[0], entPt[1])
                    )
                }

                // Live hazards on each branch
                val hazards = state.hazards
                for (i in 0 until hazards.size) {
                    val hz = hazards[i]
                    if (!mapEntity(hz.z, hz.x, hz.branch)) continue
                    val px = entPt[0]
                    val py = entPt[1]
                    val hzCol = when (hz.kind) {
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.TRAFFIC_SIGNAL ->
                            if (hz.signalPhase >= 6.0f) Color(0xFFFF2E4C) else Color(0xFF39E67A)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.BARRICADE -> Color(0xFFFF4D6D)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.LANDSLIDE -> Color(0xFFC49A6C)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.CATTLE -> Color(0xFFFFD60A)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.PEDESTRIAN -> Color(0xFF5EE8FF)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.OIL_SLICK -> Color(0xFFA78BFA)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.SPEED_BREAKER -> Color(0xFFFACC15)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.WATER_PUDDLE -> Color(0xFF38BDF8)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.ROADWORK_ZONE -> Color(0xFFFF9F1C)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.DOG_PACK -> Color(0xFFD49E66)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.STUNT_RAMP -> Color(0xFF4BE3FF)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.CHICANE_GATE -> Color(0xFFFF5E5B)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.SPIKE_STRIP -> Color(0xFFF43F5E)
                        com.satishkumardhule.apexrash.rash.RoadHazardKind.POTHOLE -> Color(0x998C96A3)
                    }
                    if (hz.kind == com.satishkumardhule.apexrash.rash.RoadHazardKind.TRAFFIC_SIGNAL || hz.kind == com.satishkumardhule.apexrash.rash.RoadHazardKind.SPEED_BREAKER || hz.kind == com.satishkumardhule.apexrash.rash.RoadHazardKind.SPIKE_STRIP) {
                        drawLine(hzCol, Offset(px - 5f, py), Offset(px + 5f, py), strokeWidth = 2.2f)
                    } else {
                        drawCircle(hzCol, if (hz.kind == com.satishkumardhule.apexrash.rash.RoadHazardKind.POTHOLE) 1.4f else 2.4f, Offset(px, py))
                    }
                }

                // Player bright white pointer arrow on active branch spline (zero-alloc cached path)
                val playerAnchorX = when (state.activeBranch) {
                    com.satishkumardhule.apexrash.rash.RouteBranch.LEFT -> if (splitFracs[0] > 0.02f) leftPtsX[0] else ptsX[0]
                    com.satishkumardhule.apexrash.rash.RouteBranch.RIGHT -> if (splitFracs[0] > 0.02f) rightPtsX[0] else ptsX[0]
                    com.satishkumardhule.apexrash.rash.RouteBranch.MAIN -> ptsX[0]
                }
                val pPtX = (playerAnchorX + state.playerX * 3.8f).coerceIn(4f, mw - 4f)
                val pPtY = mh * (lookAheadM / totalSpan)
                arrowPath.reset()
                arrowPath.moveTo(pPtX, pPtY - 5.5f)
                arrowPath.lineTo(pPtX - 4.2f, pPtY + 3.5f)
                arrowPath.lineTo(pPtX, pPtY + 1.5f)
                arrowPath.lineTo(pPtX + 4.2f, pPtY + 3.5f)
                arrowPath.close()
                drawPath(arrowPath, Color.White)
            }
        }
    }
}

/**
 * Smooth continuous wave in [0.22, 1.0] replacing jarring binary on/off strobes.
 */
private fun smoothBeaconWeight(sinVal: Float): Float =
    0.22f + 0.78f * ((sinVal + 1f) * 0.5f).coerceIn(0f, 1f)
