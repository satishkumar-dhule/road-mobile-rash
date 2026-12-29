package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.satishkumardhule.apexrash.rash.TrafficCar
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom photorealistic 2.5D procedural rear-view renderers for
 * Bicycles, E-Bikes, and Heavy Trucks (both playable & ambient traffic).
 */
internal fun DrawScope.drawPlayerBicycleRear(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    s: Float,
    bikeColor: Color,
    accentColor: Color,
    timeSec: Float,
    braking: Boolean,
    nitro: Boolean,
    lean: Float,
    invulnAlpha: Float
) {
    val tireW = (w * 0.14f).coerceAtLeast(3.5f * s)
    val tireH = h * 0.42f
    val wheelTop = cy - tireH
    val hiPaint = lerp(bikeColor, Color.White, 0.28f)
    val darkPaint = lerp(bikeColor, Color.Black, 0.45f)
    val cadence = sin(timeSec * 15.0f)
    val kneeBob = cadence * 6.5f * s
    val pedalTilt = cos(timeSec * 15.0f) * 3.5f * s

    // Slender racing / BMX rear tire & glossy deep-section carbon rim
    drawRoundRect(
        color = Color(0xFF0A0D12),
        topLeft = Offset(cx - tireW * 0.5f, wheelTop),
        size = Size(tireW, tireH),
        cornerRadius = CornerRadius(tireW * 0.45f, tireW * 0.45f),
        alpha = invulnAlpha
    )
    drawRoundRect(
        color = Color(0xFF28303D),
        topLeft = Offset(cx - tireW * 0.24f, wheelTop + tireH * 0.08f),
        size = Size(tireW * 0.48f, tireH * 0.84f),
        cornerRadius = CornerRadius(tireW * 0.2f, tireW * 0.2f),
        alpha = invulnAlpha
    )
    // Spinning cassette hub accent
    val hubY = cy - tireH * 0.46f
    drawLine(Color(0xFFCBD5E1), Offset(cx - tireW * 0.9f, hubY), Offset(cx + tireW * 0.9f, hubY), (2.4f * s).coerceAtLeast(1.2f), StrokeCap.Round, alpha = invulnAlpha)
    drawCircle(accentColor, (3.2f * s).coerceAtLeast(1.5f), Offset(cx, hubY), alpha = invulnAlpha)

    // Twin aero seatstays converging on the carbon seatpost
    val saddleY = cy - h * 0.53f
    val frameBrush = Brush.verticalGradient(listOf(hiPaint, bikeColor, darkPaint), saddleY, hubY)
    drawLine(frameBrush, Offset(cx - tireW * 0.82f, hubY), Offset(cx - 2.5f * s, saddleY + 6f * s), (3.4f * s).coerceAtLeast(1.6f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(frameBrush, Offset(cx + tireW * 0.82f, hubY), Offset(cx + 2.5f * s, saddleY + 6f * s), (3.4f * s).coerceAtLeast(1.6f), StrokeCap.Round, alpha = invulnAlpha)
    // Rear derailleur silhouette
    drawRoundRect(Color(0xFF1F2733), Offset(cx + tireW * 0.55f, hubY + 2f * s), Size(5f * s, 11f * s), CornerRadius(2f * s, 2f * s), alpha = invulnAlpha)

    // Animated left/right pedaling legs + shoes (gives unmistakable bicycle motion!)
    val lKneeX = cx - w * 0.20f - abs(cadence) * 2.5f * s
    val rKneeX = cx + w * 0.20f + abs(cadence) * 2.5f * s
    val lFootY = hubY + 4f * s + kneeBob
    val rFootY = hubY + 4f * s - kneeBob
    val lKneeY = saddleY + 18f * s + kneeBob * 0.55f
    val rKneeY = saddleY + 18f * s - kneeBob * 0.55f
    val legStroke = (10.5f * s).coerceAtLeast(4f)
    drawLine(Color(0xFF1A2029), Offset(cx - w * 0.14f, saddleY + 4f * s), Offset(lKneeX, lKneeY), legStroke, StrokeCap.Round, alpha = invulnAlpha)
    drawLine(Color(0xFF28313F), Offset(lKneeX, lKneeY), Offset(cx - w * 0.18f, lFootY), legStroke * 0.78f, StrokeCap.Round, alpha = invulnAlpha)
    drawLine(Color(0xFF1A2029), Offset(cx + w * 0.14f, saddleY + 4f * s), Offset(rKneeX, rKneeY), legStroke, StrokeCap.Round, alpha = invulnAlpha)
    drawLine(Color(0xFF28313F), Offset(rKneeX, rKneeY), Offset(cx + w * 0.18f, rFootY), legStroke * 0.78f, StrokeCap.Round, alpha = invulnAlpha)
    // Shoes
    drawRoundRect(accentColor, Offset(cx - w * 0.25f, lFootY - 3f * s), Size(10f * s, 6.5f * s), CornerRadius(3f * s, 3f * s), alpha = invulnAlpha)
    drawRoundRect(accentColor, Offset(cx + w * 0.13f, rFootY - 3f * s), Size(10f * s, 6.5f * s), CornerRadius(3f * s, 3f * s), alpha = invulnAlpha)

    // Narrow sculpted racing saddle + glowing under-saddle LED brake strobe
    drawRoundRect(Color(0xFF12161D), Offset(cx - 10f * s, saddleY), Size(20f * s, 7.5f * s), CornerRadius(4f * s, 4f * s), alpha = invulnAlpha)
    val ledCol = if (braking) Color(0xFFFF2438) else Color(0xFFB91C1C)
    drawCircle(ledCol.copy(alpha = if (braking) 0.72f else 0.35f), if (braking) 11f * s else 5f * s, Offset(cx, saddleY + 8f * s), alpha = invulnAlpha)
    drawRoundRect(if (braking) Color(0xFFFFB4B4) else Color(0xFFFF3852), Offset(cx - 4.5f * s, saddleY + 6.5f * s), Size(9f * s, 3.2f * s), CornerRadius(1.5f * s, 1.5f * s), alpha = invulnAlpha)

    // Drop handlebars curving outward + brake hoods
    val barY = cy - h * 0.68f + pedalTilt * 0.4f
    val barHalfW = w * 0.40f
    drawLine(Color(0xFF161B22), Offset(cx - barHalfW, barY), Offset(cx + barHalfW, barY), (4.5f * s).coerceAtLeast(2f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(accentColor, Offset(cx - barHalfW, barY), Offset(cx - barHalfW + 3f * s, barY + 13f * s), (4.2f * s).coerceAtLeast(1.8f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(accentColor, Offset(cx + barHalfW, barY), Offset(cx + barHalfW - 3f * s, barY + 13f * s), (4.2f * s).coerceAtLeast(1.8f), StrokeCap.Round, alpha = invulnAlpha)

    // Aero cyclist jersey back + racing stripes + leaned shoulders
    val torsoTop = cy - h * 0.80f + abs(pedalTilt) * 0.5f
    val torsoPath = Path().apply {
        moveTo(cx - w * 0.24f, torsoTop + 6f * s)
        lineTo(cx + w * 0.24f, torsoTop + 6f * s)
        lineTo(cx + w * 0.16f, saddleY + 4f * s)
        lineTo(cx - w * 0.16f, saddleY + 4f * s)
        close()
    }
    drawPath(torsoPath, Brush.verticalGradient(listOf(hiPaint, bikeColor, darkPaint), torsoTop, saddleY), alpha = invulnAlpha)
    drawLine(accentColor, Offset(cx, torsoTop + 8f * s), Offset(cx, saddleY + 1f * s), (3.5f * s).coerceAtLeast(1.5f), alpha = invulnAlpha)
    // Arms gripping bars
    drawLine(darkPaint, Offset(cx - w * 0.23f, torsoTop + 8f * s), Offset(cx - barHalfW + 2f * s, barY + 3f * s), (7.5f * s).coerceAtLeast(3f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(darkPaint, Offset(cx + w * 0.23f, torsoTop + 8f * s), Offset(cx + barHalfW - 2f * s, barY + 3f * s), (7.5f * s).coerceAtLeast(3f), StrokeCap.Round, alpha = invulnAlpha)

    // Sculpted teardrop aero cycling helmet with rear ventilation vents
    val helmCx = cx + lean * 2f * s
    val helmCy = cy - h * 0.90f
    drawOval(
        brush = Brush.radialGradient(listOf(hiPaint, bikeColor, Color(0xFF0E131B)), Offset(helmCx - 3f * s, helmCy - 4f * s), 18f * s),
        topLeft = Offset(helmCx - 13f * s, helmCy - 12f * s),
        size = Size(26f * s, 23f * s),
        alpha = invulnAlpha
    )
    for (v in -1..1) {
        drawLine(Color(0xFF0B0E14), Offset(helmCx + v * 5.2f * s, helmCy - 6f * s), Offset(helmCx + v * 4.2f * s, helmCy + 6f * s), (2.2f * s).coerceAtLeast(1f), StrokeCap.Round, alpha = invulnAlpha)
    }

    // Crisp aero draft-surge ribbons when using Nitro (zero fake exhaust flames!)
    if (nitro) {
        val pulse = 0.72f + 0.28f * sin(timeSec * 28f)
        for (side in -1..1 step 2) {
            val sx = cx + side * w * 0.34f
            drawLine(
                brush = Brush.verticalGradient(listOf(Color(0xFFBBF7D0), Color(0xFF22D3EE).copy(alpha = 0.55f), Color.Transparent), barY, cy + 28f * s),
                start = Offset(sx, barY),
                end = Offset(sx + side * 6f * s, cy + 28f * s * pulse),
                strokeWidth = (3.4f * s).coerceAtLeast(1.5f),
                cap = StrokeCap.Round
            )
        }
    }
}

internal fun DrawScope.drawPlayerEBikeRear(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    s: Float,
    bikeColor: Color,
    accentColor: Color,
    timeSec: Float,
    braking: Boolean,
    nitro: Boolean,
    lean: Float,
    invulnAlpha: Float
) {
    val tireW = (w * 0.24f).coerceAtLeast(6f * s)
    val tireH = h * 0.42f
    val wheelTop = cy - tireH
    val hiPaint = lerp(bikeColor, Color.White, 0.28f)
    val darkPaint = lerp(bikeColor, Color.Black, 0.52f)
    val hubY = cy - tireH * 0.45f
    val evPulse = 0.72f + 0.28f * abs(sin(timeSec * 12f))

    // Chunky fat-tire street wheel w/ deep knob tread + glowing electric hub ring
    drawRoundRect(Color(0xFF0A0D12), Offset(cx - tireW * 0.5f, wheelTop), Size(tireW, tireH), CornerRadius(tireW * 0.38f, tireW * 0.38f), alpha = invulnAlpha)
    for (r in 1..4) {
        val ry = wheelTop + (tireH * r / 5f)
        drawLine(Color(0xFF1F2733), Offset(cx - tireW * 0.42f, ry), Offset(cx + tireW * 0.42f, ry + 1f * s), (2.2f * s).coerceAtLeast(1f), alpha = invulnAlpha)
    }
    // Brushless rear hub motor glowing cyan ring
    drawCircle(accentColor.copy(alpha = 0.32f * evPulse), tireW * 0.68f, Offset(cx, hubY), alpha = invulnAlpha)
    drawCircle(accentColor.copy(alpha = 0.85f), tireW * 0.38f, Offset(cx, hubY), style = Stroke(width = (2.2f * s).coerceAtLeast(1.1f)), alpha = invulnAlpha)

    // Wide matte alloy swingarm + rear mudguard fender
    val swingColor = Brush.verticalGradient(listOf(Color(0xFF64748B), Color(0xFF1E293B)), wheelTop, hubY)
    drawLine(swingColor, Offset(cx - tireW * 0.68f, hubY), Offset(cx - tireW * 0.46f, cy - h * 0.46f), (5.5f * s).coerceAtLeast(2.4f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(swingColor, Offset(cx + tireW * 0.68f, hubY), Offset(cx + tireW * 0.46f, cy - h * 0.46f), (5.5f * s).coerceAtLeast(2.4f), StrokeCap.Round, alpha = invulnAlpha)

    // Curved rear fender + integrated lithium battery pack with animated charge LEDs
    val packY = cy - h * 0.56f
    val packW = w * 0.44f
    val packH = h * 0.14f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF0F172A)), packY, packY + packH),
        topLeft = Offset(cx - packW * 0.5f, packY),
        size = Size(packW, packH),
        cornerRadius = CornerRadius(5f * s, 5f * s),
        alpha = invulnAlpha
    )
    drawRoundRect(
        color = accentColor.copy(alpha = 0.65f),
        topLeft = Offset(cx - packW * 0.5f, packY),
        size = Size(packW, packH),
        cornerRadius = CornerRadius(5f * s, 5f * s),
        style = Stroke(width = (1.3f * s).coerceAtLeast(0.9f)),
        alpha = invulnAlpha
    )
    // 4 illuminated EV charge bar segments (flicker bright cyan when overvolt nitro is active!)
    val barCount = 4
    val segW = (packW - 12f * s) / barCount
    for (b in 0 until barCount) {
        val barCol = if (nitro) Color(0xFF7BE8FF) else if (b < 3) accentColor else Color(0xFF4ADE80)
        drawRoundRect(
            color = barCol.copy(alpha = if (nitro) 1f else 0.78f),
            topLeft = Offset(cx - packW * 0.5f + 4f * s + b * (segW + 1.3f * s), packY + packH * 0.30f),
            size = Size(segW - 1.5f * s, packH * 0.24f),
            cornerRadius = CornerRadius(1.5f * s, 1.5f * s),
            alpha = invulnAlpha
        )
    }

    // Horizontal LED brake bar integrated along lower edge of battery pack
    val brakeBarCol = if (braking) Color(0xFFFF2438) else Color(0xFFDC2626)
    if (braking) {
        drawCircle(Color(0xFFFF1A1A).copy(alpha = 0.38f), packW * 0.65f, Offset(cx, packY + packH * 0.85f), alpha = invulnAlpha)
    }
    drawRoundRect(
        color = if (braking) Color(0xFFFFB4B4) else brakeBarCol,
        topLeft = Offset(cx - packW * 0.38f, packY + packH * 0.74f),
        size = Size(packW * 0.76f, 3.6f * s),
        cornerRadius = CornerRadius(2f * s, 2f * s),
        alpha = invulnAlpha
    )

    // Wide swept riser handlebars + compact tech jacket rider silhouette
    val barY = cy - h * 0.67f
    val barHalfW = w * 0.44f
    drawLine(Color(0xFF1E293B), Offset(cx - barHalfW, barY), Offset(cx + barHalfW, barY), (5.2f * s).coerceAtLeast(2.2f), StrokeCap.Round, alpha = invulnAlpha)
    drawCircle(accentColor, (3.2f * s).coerceAtLeast(1.4f), Offset(cx - barHalfW, barY), alpha = invulnAlpha)
    drawCircle(accentColor, (3.2f * s).coerceAtLeast(1.4f), Offset(cx + barHalfW, barY), alpha = invulnAlpha)

    val torsoTop = cy - h * 0.81f
    val torsoPath = Path().apply {
        moveTo(cx - w * 0.27f, torsoTop + 5f * s)
        lineTo(cx + w * 0.27f, torsoTop + 5f * s)
        lineTo(cx + w * 0.19f, packY + 2f * s)
        lineTo(cx - w * 0.19f, packY + 2f * s)
        close()
    }
    drawPath(torsoPath, Brush.verticalGradient(listOf(hiPaint, bikeColor, darkPaint), torsoTop, packY), alpha = invulnAlpha)
    drawLine(accentColor.copy(alpha = 0.9f), Offset(cx - w * 0.14f, torsoTop + 10f * s), Offset(cx + w * 0.14f, torsoTop + 10f * s), (2.6f * s).coerceAtLeast(1.2f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(darkPaint, Offset(cx - w * 0.25f, torsoTop + 8f * s), Offset(cx - barHalfW + 2f * s, barY), (8.2f * s).coerceAtLeast(3f), StrokeCap.Round, alpha = invulnAlpha)
    drawLine(darkPaint, Offset(cx + w * 0.25f, torsoTop + 8f * s), Offset(cx + barHalfW - 2f * s, barY), (8.2f * s).coerceAtLeast(3f), StrokeCap.Round, alpha = invulnAlpha)

    // Sleek cyber full-face urban helmet w/ cyan LED strip
    val helmCx = cx + lean * 2f * s
    val helmCy = cy - h * 0.90f
    drawOval(
        brush = Brush.radialGradient(listOf(Color(0xFF475569), Color(0xFF0F172A), Color(0xFF05070B)), Offset(helmCx - 3f * s, helmCy - 4f * s), 20f * s),
        topLeft = Offset(helmCx - 14.5f * s, helmCy - 13f * s),
        size = Size(29f * s, 25f * s),
        alpha = invulnAlpha
    )
    drawLine(accentColor, Offset(helmCx - 8f * s, helmCy + 2f * s), Offset(helmCx + 8f * s, helmCy + 2f * s), (2.8f * s).coerceAtLeast(1.3f), StrokeCap.Round, alpha = invulnAlpha)

    // Overvolt electric ion arc surge on Nitro!
    if (nitro) {
        drawCircle(Color(0xFF22D3EE).copy(alpha = 0.30f * evPulse), w * 0.56f, Offset(cx, hubY + 4f * s))
        for (side in -1..1 step 2) {
            val zig = Path().apply {
                val sx = cx + side * packW * 0.38f
                moveTo(sx, packY + packH)
                lineTo(sx + side * 7f * s * evPulse, hubY + 4f * s)
                lineTo(sx - side * 4f * s, cy + 12f * s)
                lineTo(sx + side * 6f * s, cy + 28f * s)
            }
            drawPath(zig, Color(0xFFA5F3FC), style = Stroke(width = (2.8f * s).coerceAtLeast(1.3f), cap = StrokeCap.Round))
        }
    }
}

internal fun DrawScope.drawPlayerTruckRear(
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    s: Float,
    bikeColor: Color,
    accentColor: Color,
    timeSec: Float,
    braking: Boolean,
    nitro: Boolean,
    rpm: Float,
    isFreightRig: Boolean,
    invulnAlpha: Float
) {
    val hiPaint = lerp(bikeColor, Color.White, 0.24f)
    val darkPaint = lerp(bikeColor, Color.Black, 0.48f)
    val bodyW = w * 0.94f
    val tireW = bodyW * (if (isFreightRig) 0.24f else 0.22f)
    val tireH = h * 0.32f
    val tireTop = cy - tireH
    val leftTireX = cx - bodyW * 0.49f
    val rightTireX = cx + bodyW * 0.49f - tireW

    // 1. Solid heavy rear steel axle + differential pumpkin
    val axleY = cy - tireH * 0.42f
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0A0D12)), axleY - 5f * s, axleY + 7f * s),
        topLeft = Offset(cx - bodyW * 0.46f, axleY - 4f * s),
        size = Size(bodyW * 0.92f, 9f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s),
        alpha = invulnAlpha
    )
    drawCircle(Color(0xFF1E293B), 10.5f * s, Offset(cx, axleY + 1f * s), alpha = invulnAlpha)
    drawCircle(Color(0xFF64748B), 5.5f * s, Offset(cx, axleY + 1f * s), style = Stroke(width = 1.4f * s), alpha = invulnAlpha)

    // 2. Massive dual rear knobby tires + heavy rubber mudflaps
    for (tx in listOf(leftTireX, rightTireX)) {
        drawRoundRect(Color(0xFF090C10), Offset(tx, tireTop), Size(tireW, tireH), CornerRadius(5f * s, 5f * s), alpha = invulnAlpha)
        for (r in 1..5) {
            val ry = tireTop + tireH * r / 6f
            drawLine(Color(0xFF1E2530), Offset(tx + 2f * s, ry), Offset(tx + tireW - 2f * s, ry + 1f * s), (2.4f * s).coerceAtLeast(1.1f), alpha = invulnAlpha)
        }
        if (isFreightRig) {
            // Dual-wheel seam split down the middle
            drawLine(Color(0xFF030406), Offset(tx + tireW * 0.5f, tireTop + 2f * s), Offset(tx + tireW * 0.5f, cy - 2f * s), (2.2f * s).coerceAtLeast(1.2f), alpha = invulnAlpha)
        }
        // Mudflap behind wheel
        drawRect(Color(0xFF11151B), Offset(tx + 2f * s, cy - 10f * s), Size(tireW - 4f * s, 10f * s), alpha = invulnAlpha)
        drawLine(accentColor.copy(alpha = 0.65f), Offset(tx + 4f * s, cy - 3f * s), Offset(tx + tireW - 4f * s, cy - 3f * s), (1.8f * s).coerceAtLeast(1f), alpha = invulnAlpha)
    }

    // 3. Towering dual chrome vertical exhaust stacks (left & right of cab!)
    val stackW = (9.5f * s).coerceAtLeast(4f)
    val stackTop = cy - h * (if (isFreightRig) 1.04f else 0.90f)
    val stackBot = cy - h * 0.28f
    for (side in -1..1 step 2) {
        val sx = cx + side * bodyW * (if (isFreightRig) 0.45f else 0.40f) - stackW * 0.5f
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF475569), Color(0xFFF8FAFC), Color(0xFF64748B)), sx, sx + stackW),
            topLeft = Offset(sx, stackTop),
            size = Size(stackW, stackBot - stackTop),
            cornerRadius = CornerRadius(stackW * 0.3f, stackW * 0.3f),
            alpha = invulnAlpha
        )
        drawOval(Color(0xFF07090D), Offset(sx + 1f * s, stackTop - 1f * s), Size(stackW - 2f * s, 5.5f * s), alpha = invulnAlpha)
        // Subtle dark diesel soot puff at high RPM or fiery nitro plume!
        val stackCx = sx + stackW * 0.5f
        if (nitro) {
            val flicker = 0.85f + abs(sin(timeSec * 33f + side)) * 0.30f
            val fPath = Path().apply {
                moveTo(stackCx - 6f * s, stackTop)
                lineTo(stackCx + 6f * s, stackTop)
                lineTo(stackCx + side * 4f * s, stackTop - 44f * s * flicker)
                close()
            }
            drawPath(fPath, Brush.verticalGradient(listOf(Color(0x00FF7A18), Color(0xFFFF9A38), Color(0xFF7BE8FF)), stackTop - 44f * s * flicker, stackTop))
        } else if (rpm > 0.55f) {
            val puffPhase = (timeSec * 5f + (if (side < 0) 0f else 0.5f)) % 1f
            drawCircle(
                Color(0xFF1F242D).copy(alpha = 0.32f * (1f - puffPhase) * rpm),
                radius = (6f + puffPhase * 16f) * s,
                center = Offset(stackCx + side * puffPhase * 10f * s, stackTop - (4f + puffPhase * 28f) * s)
            )
        }
    }

    // 4. Sculpted cargo box (Freight Rig) OR lifted pickup bed + tinted cab window
    val bedBot = cy - h * 0.25f
    val bedTop = if (isFreightRig) cy - h * 0.96f else cy - h * 0.62f
    val bedH = bedBot - bedTop
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(hiPaint, bikeColor, darkPaint), bedTop, bedBot),
        topLeft = Offset(cx - bodyW * 0.48f, bedTop),
        size = Size(bodyW * 0.96f, bedH),
        cornerRadius = CornerRadius(6f * s, 6f * s),
        alpha = invulnAlpha
    )

    if (isFreightRig) {
        // Corrugated steel freight doors, vertical lock bars & DOT chevron bumper tape
        val midX = cx
        drawLine(Color(0xFF0A0D12), Offset(midX, bedTop + 4f * s), Offset(midX, bedBot - 4f * s), (3f * s).coerceAtLeast(1.5f), alpha = invulnAlpha)
        for (barSide in -1..1 step 2) {
            val lx = cx + barSide * bodyW * 0.14f
            drawLine(Color(0xFFE2E8F0), Offset(lx, bedTop + 8f * s), Offset(lx, bedBot - 6f * s), (2.6f * s).coerceAtLeast(1.2f), alpha = invulnAlpha)
        }
        // Subtle hazard reflective stripe across bottom door sill
        drawRect(accentColor, Offset(cx - bodyW * 0.45f, bedBot - 11f * s), Size(bodyW * 0.90f, 6.5f * s), alpha = invulnAlpha)
        // High contrast diagonal dark caution chevrons
        for (k in -4..4) {
            val chx = cx + k * bodyW * 0.09f
            drawLine(Color(0xFF11151C), Offset(chx, bedBot - 11f * s), Offset(chx + 6f * s, bedBot - 4.5f * s), (2.8f * s).coerceAtLeast(1.2f), alpha = invulnAlpha)
        }
        // Top amber clearance marker lights
        for (mx in listOf(-0.36f, 0f, 0.36f)) {
            val pt = Offset(cx + bodyW * mx, bedTop + 6f * s)
            drawCircle(Color(0xFFFFB020).copy(alpha = 0.48f), 7f * s, pt, alpha = invulnAlpha)
            drawCircle(Color(0xFFFFD166), 3.0f * s, pt, alpha = invulnAlpha)
        }
    } else {
        // Lifted 4x4 pickup cab upper profile + dark tinted rear glass + rollbar
        val cabW = bodyW * 0.80f
        val cabTop = cy - h * 0.92f
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(hiPaint, bikeColor, darkPaint), cabTop, bedTop + 4f * s),
            topLeft = Offset(cx - cabW * 0.5f, cabTop),
            size = Size(cabW, (bedTop - cabTop) + 6f * s),
            cornerRadius = CornerRadius(9f * s, 9f * s),
            alpha = invulnAlpha
        )
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFF0A1420), Color(0xFF1E3A5A), Color(0xFF090D14)), cabTop + 5f * s, bedTop - 2f * s),
            topLeft = Offset(cx - cabW * 0.42f, cabTop + 6f * s),
            size = Size(cabW * 0.84f, (bedTop - cabTop) * 0.72f),
            cornerRadius = CornerRadius(4f * s, 4f * s),
            alpha = invulnAlpha
        )
        // Tubular steel sport rollbar + roof amber markers
        drawLine(Color(0xFF0E131B), Offset(cx - bodyW * 0.41f, bedTop + 2f * s), Offset(cx - cabW * 0.42f, cabTop + 2f * s), (5f * s).coerceAtLeast(2f), StrokeCap.Round, alpha = invulnAlpha)
        drawLine(Color(0xFF0E131B), Offset(cx + bodyW * 0.41f, bedTop + 2f * s), Offset(cx + cabW * 0.42f, cabTop + 2f * s), (5f * s).coerceAtLeast(2f), StrokeCap.Round, alpha = invulnAlpha)
        for (mx in listOf(-0.24f, 0f, 0.24f)) {
            drawCircle(Color(0xFFFFB020), 2.8f * s, Offset(cx + bodyW * mx, cabTop - 1f * s), alpha = invulnAlpha)
        }
        // Tailgate bevel & accent stripe
        drawRect(accentColor, Offset(cx - bodyW * 0.44f, bedTop + bedH * 0.40f), Size(bodyW * 0.88f, 5.5f * s), alpha = invulnAlpha)
        drawRoundRect(Color(0xFF0F172A), Offset(cx - 14f * s, bedTop + 6f * s), Size(28f * s, 6f * s), CornerRadius(2f * s, 2f * s), alpha = invulnAlpha)
    }

    // 5. Heavy steel rear step bumper + license plate
    val bumperY = bedBot - 3f * s
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF64748B), Color(0xFF1F2937), Color(0xFF0B0E14)), bumperY, bumperY + 13f * s),
        topLeft = Offset(cx - bodyW * 0.50f, bumperY),
        size = Size(bodyW * 1.00f, 13f * s),
        cornerRadius = CornerRadius(3f * s, 3f * s),
        alpha = invulnAlpha
    )
    drawRoundRect(Color(0xFFE2E8F0), Offset(cx - 12f * s, bumperY + 3f * s), Size(24f * s, 8f * s), CornerRadius(1.5f * s, 1.5f * s), alpha = invulnAlpha)

    // 6. Wide glowing crimson brake tail-lights & asphalt bounce
    val tlY = bedBot - bedH * 0.36f
    val tlH = (bedH * 0.28f).coerceAtLeast(8f * s)
    for (side in -1..1 step 2) {
        val lx = if (side < 0) cx - bodyW * 0.47f else cx + bodyW * 0.47f - 10f * s
        if (braking) {
            drawCircle(Color(0xFFFF1A1A).copy(alpha = 0.46f), 26f * s, Offset(lx + 5f * s, tlY + tlH * 0.5f), alpha = invulnAlpha)
        }
        drawRoundRect(
            color = if (braking) Color(0xFFFFC2C2) else Color(0xFFDC2626),
            topLeft = Offset(lx, tlY),
            size = Size(10f * s, tlH),
            cornerRadius = CornerRadius(2.5f * s, 2.5f * s),
            alpha = invulnAlpha
        )
    }
    if (braking) {
        drawOval(Color(0xFFFF2438).copy(alpha = 0.22f), Offset(cx - bodyW * 0.52f, cy - 4f * s), Size(bodyW * 1.04f, 18f * s))
    }

    // 7. Extended side towing mirrors
    val mirY = cy - h * (if (isFreightRig) 0.72f else 0.76f)
    for (side in -1..1 step 2) {
        val mx = cx + side * bodyW * 0.52f
        drawRoundRect(Color(0xFF141820), Offset(if (side < 0) mx - 7f * s else mx, mirY), Size(7f * s, 12f * s), CornerRadius(2f * s, 2f * s), alpha = invulnAlpha)
    }
}

/** Crisp slender rear-view silhouette for ambient traffic bicycles & e-bikes on the highway shoulder. */
internal fun DrawScope.drawTrafficCycleRear(
    cx: Float,
    by: Float,
    ppm: Float,
    car: TrafficCar,
    isEBike: Boolean,
    timeSec: Float,
    spriteAlpha: Float
) {
    val ch = (1.62f * ppm).coerceAtLeast(5f)
    val cw = (ch * (if (isEBike) 0.48f else 0.38f)).coerceAtLeast(3f)
    val s = ch / 100f
    val accent = if (isEBike) Color(0xFF22D3EE) else car.color

    // Grounded tiny oval contact shadow
    drawOval(Color.Black.copy(alpha = 0.55f * spriteAlpha), Offset(cx - cw * 0.65f, by - 2.5f * s), Size(cw * 1.3f, 6f * s))

    // Rear tire
    val tireW = (if (isEBike) 14f else 8f) * s
    val tireH = ch * 0.40f
    drawRoundRect(Color(0xFF0A0D12), Offset(cx - tireW * 0.5f, by - tireH), Size(tireW, tireH), CornerRadius(tireW * 0.4f, tireW * 0.4f), alpha = spriteAlpha)
    if (isEBike) {
        drawCircle(accent.copy(alpha = 0.75f), tireW * 0.55f, Offset(cx, by - tireH * 0.45f), style = Stroke(width = (1.6f * s).coerceAtLeast(0.8f)), alpha = spriteAlpha)
    }
    // Frame + pedaling bob
    val bob = if (isEBike) 0f else sin(timeSec * 9f + car.id) * 2.5f * s
    drawLine(accent, Offset(cx - tireW * 0.55f, by - tireH * 0.45f), Offset(cx, by - ch * 0.56f), (2.4f * s).coerceAtLeast(1f), alpha = spriteAlpha)
    drawLine(accent, Offset(cx + tireW * 0.55f, by - tireH * 0.45f), Offset(cx, by - ch * 0.56f), (2.4f * s).coerceAtLeast(1f), alpha = spriteAlpha)

    // Rider back + helmet
    drawRoundRect(car.color, Offset(cx - cw * 0.34f, by - ch * 0.80f + bob), Size(cw * 0.68f, ch * 0.28f), CornerRadius(4f * s, 4f * s), alpha = spriteAlpha)
    drawCircle(Color(0xFF1E293B), cw * 0.24f, Offset(cx, by - ch * 0.90f + bob), alpha = spriteAlpha)

    // Blinking red rear safety LED strobe
    val blink = if (sin(timeSec * 10f + car.id) > 0f) 1f else 0.35f
    drawCircle(Color(0xFFFF2438).copy(alpha = 0.65f * blink), (6f * s).coerceAtLeast(1.8f), Offset(cx, by - ch * 0.52f), alpha = spriteAlpha)
    drawCircle(Color(0xFFFFB4B4), (2.2f * s).coerceAtLeast(1f), Offset(cx, by - ch * 0.52f), alpha = spriteAlpha)
}
