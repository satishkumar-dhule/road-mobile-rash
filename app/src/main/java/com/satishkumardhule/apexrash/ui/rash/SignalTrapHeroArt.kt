package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin

/**
 * Stylized sunlit afternoon highway backdrop for the Signal Trap home screen.
 * Drawn procedurally inside DrawScope using relative canvas dimensions so it scales
 * cleanly across compact phones, foldables, and tablets.
 */
@Composable
fun SignalTrapHeroBackdrop(
    phase: Float,
    blinkOn: Boolean,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.45f

        // 1. Bright afternoon sky gradient
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to Color(0xFF1D6EC2),
                0.34f to Color(0xFF4CA5EC),
                0.68f to Color(0xFF9AD3F8),
                1.0f to Color(0xFFFDECC8)
            ),
            topLeft = Offset.Zero,
            size = Size(w, horizonY + h * 0.04f)
        )

        // Warm sun orb + soft halo in upper-left sky
        val sunCenter = Offset(w * 0.22f, h * 0.16f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0x66FFF6CF), Color(0x22FFE89C), Color.Transparent),
                center = sunCenter,
                radius = w * 0.42f
            ),
            radius = w * 0.42f,
            center = sunCenter
        )
        drawCircle(
            color = Color(0xFFFFF8DF),
            radius = w * 0.055f,
            center = sunCenter
        )

        // Soft volumetric clouds
        val drift = sin(phase * 6.283f) * w * 0.025f
        drawCloud(Offset(w * 0.64f + drift, h * 0.14f), w * 0.16f)
        drawCloud(Offset(w * 0.36f - drift * 0.7f, h * 0.23f), w * 0.12f)
        drawCloud(Offset(w * 0.84f + drift * 0.5f, h * 0.26f), w * 0.11f)

        // 2. Rolling sunlit green hills
        val farHill = Path().apply {
            moveTo(0f, horizonY + 8f)
            lineTo(0f, horizonY - h * 0.055f)
            cubicTo(w * 0.22f, horizonY - h * 0.10f, w * 0.42f, horizonY - h * 0.02f, w * 0.65f, horizonY - h * 0.07f)
            cubicTo(w * 0.82f, horizonY - h * 0.11f, w * 0.94f, horizonY - h * 0.04f, w, horizonY - h * 0.06f)
            lineTo(w, horizonY + 12f)
            close()
        }
        drawPath(farHill, Color(0xFF5FA675))

        val nearHill = Path().apply {
            moveTo(0f, h)
            lineTo(0f, horizonY - h * 0.01f)
            cubicTo(w * 0.28f, horizonY - h * 0.04f, w * 0.55f, horizonY + h * 0.02f, w * 0.80f, horizonY - h * 0.03f)
            lineTo(w, horizonY - h * 0.005f)
            lineTo(w, h)
            close()
        }
        drawPath(
            nearHill,
            brush = Brush.verticalGradient(
                horizonY - h * 0.04f to Color(0xFF4B9654),
                h to Color(0xFF2B6135)
            )
        )

        // 3. Perspective 4-lane asphalt highway
        val vpX = w * 0.50f
        val roadTopHalf = w * 0.055f
        val roadBotHalf = w * 0.72f

        val roadPath = Path().apply {
            moveTo(vpX - roadTopHalf, horizonY)
            lineTo(vpX + roadTopHalf, horizonY)
            lineTo(vpX + roadBotHalf, h)
            lineTo(vpX - roadBotHalf, h)
            close()
        }
        drawPath(
            roadPath,
            brush = Brush.verticalGradient(
                horizonY to Color(0xFF545E6B),
                h * 0.72f to Color(0xFF333B46),
                h to Color(0xFF222831)
            )
        )

        // Concrete Jersey shoulders
        for (side in listOf(-1f, 1f)) {
            val shoulder = Path().apply {
                moveTo(vpX + side * roadTopHalf, horizonY)
                lineTo(vpX + side * (roadTopHalf + w * 0.012f), horizonY)
                lineTo(vpX + side * (roadBotHalf + w * 0.08f), h)
                lineTo(vpX + side * roadBotHalf, h)
                close()
            }
            drawPath(shoulder, Color(0xFFB8C0C8))
        }

        // Stylized low-poly pine trees lining the highway
        val treeSteps = listOf(0.14f, 0.28f, 0.48f, 0.72f)
        for (t in treeSteps) {
            val ty = horizonY + (h - horizonY) * t * 0.78f
            val roadHalfAtT = roadTopHalf + (roadBotHalf - roadTopHalf) * t * 0.78f
            val treeH = h * (0.045f + t * 0.085f)
            drawPine(vpX - roadHalfAtT - w * (0.04f + t * 0.11f), ty, treeH)
            drawPine(vpX + roadHalfAtT + w * (0.04f + t * 0.11f), ty, treeH)
        }

        // True 4-lane one-way freeway lines: solid yellow left edge, solid white right edge, 3 dashed white dividers
        drawLine(
            color = Color(0xFFF6C343),
            start = Offset(vpX - roadTopHalf * 0.96f, horizonY + 2f),
            end = Offset(vpX - roadBotHalf * 0.96f, h),
            strokeWidth = 3.2f
        )
        drawLine(
            color = Color(0xE6F8FAFC),
            start = Offset(vpX + roadTopHalf * 0.96f, horizonY + 2f),
            end = Offset(vpX + roadBotHalf * 0.96f, h),
            strokeWidth = 3.2f
        )
        val dashStarts = listOf(0.08f, 0.24f, 0.46f, 0.74f)
        for (laneFrac in listOf(-0.50f, 0.0f, 0.50f)) {
            for (d in dashStarts) {
                val t0 = d
                val t1 = (d + 0.11f).coerceAtMost(0.98f)
                val y0 = horizonY + (h - horizonY) * t0
                val y1 = horizonY + (h - horizonY) * t1
                val x0 = vpX + (roadTopHalf + (roadBotHalf - roadTopHalf) * t0) * laneFrac
                val x1 = vpX + (roadTopHalf + (roadBotHalf - roadTopHalf) * t1) * laneFrac
                drawLine(
                    color = Color(0xD9F8FAFC),
                    start = Offset(x0, y0),
                    end = Offset(x1, y1),
                    strokeWidth = 2.5f + t0 * 4f,
                    cap = StrokeCap.Round
                )
            }
        }

        // 4. Overhead steel gantry + green highway exit sign
        val gantryT = 0.20f
        val gantryY = horizonY + (h - horizonY) * gantryT
        val gantryHalf = roadTopHalf + (roadBotHalf - roadTopHalf) * gantryT + w * 0.025f
        val beamY = gantryY - h * 0.095f
        drawLine(Color(0xFF475569), Offset(vpX - gantryHalf, gantryY), Offset(vpX - gantryHalf, beamY), strokeWidth = 5f)
        drawLine(Color(0xFF475569), Offset(vpX + gantryHalf, gantryY), Offset(vpX + gantryHalf, beamY), strokeWidth = 5f)
        drawLine(Color(0xFF64748B), Offset(vpX - gantryHalf, beamY), Offset(vpX + gantryHalf, beamY), strokeWidth = 6f)
        val signW = gantryHalf * 1.15f
        val signH = h * 0.052f
        val signLeft = vpX + gantryHalf * 0.08f
        drawRoundRect(
            color = Color(0xFF0E6F3C),
            topLeft = Offset(signLeft, beamY - signH * 0.45f),
            size = Size(signW, signH),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = Color(0xFFF8FAFC),
            topLeft = Offset(signLeft, beamY - signH * 0.45f),
            size = Size(signW, signH),
            cornerRadius = CornerRadius(6f, 6f),
            style = Stroke(width = 2.2f)
        )

        // 5. Coastal-teal Petty Blocker sedan ahead left + glossy crimson player sedan center-right
        drawStylizedSedan(
            cx = w * 0.39f,
            cy = h * 0.56f,
            carW = w * 0.145f,
            bodyColor = Color(0xFF149FA3),
            highlightColor = Color(0xFF53D6DA),
            signalRight = false,
            blinkOn = false
        )

        drawStylizedSedan(
            cx = w * 0.59f,
            cy = h * 0.65f,
            carW = w * 0.25f,
            bodyColor = Color(0xFFE1333B),
            highlightColor = Color(0xFFFF7A80),
            signalRight = true,
            blinkOn = blinkOn
        )
    }
}

private fun DrawScope.drawCloud(center: Offset, r: Float) {
    val c = Color(0xD9FFFFFF)
    drawCircle(c, radius = r * 0.56f, center = center)
    drawCircle(c, radius = r * 0.42f, center = Offset(center.x - r * 0.46f, center.y + r * 0.10f))
    drawCircle(c, radius = r * 0.44f, center = Offset(center.x + r * 0.48f, center.y + r * 0.12f))
}

private fun DrawScope.drawPine(cx: Float, baseY: Float, totalH: Float) {
    val trunkW = totalH * 0.12f
    drawRect(
        color = Color(0xFF5A3E2B),
        topLeft = Offset(cx - trunkW * 0.5f, baseY - totalH * 0.18f),
        size = Size(trunkW, totalH * 0.18f)
    )
    val tiers = listOf(
        Triple(0.16f, 0.46f, Color(0xFF1E5631)),
        Triple(0.36f, 0.38f, Color(0xFF287241)),
        Triple(0.56f, 0.28f, Color(0xFF348D52))
    )
    for ((yFrac, wFrac, col) in tiers) {
        val tierBase = baseY - totalH * yFrac
        val tierTop = tierBase - totalH * 0.38f
        val halfW = totalH * wFrac
        val p = Path().apply {
            moveTo(cx, tierTop)
            lineTo(cx + halfW, tierBase)
            lineTo(cx - halfW, tierBase)
            close()
        }
        drawPath(p, col)
    }
}

private fun DrawScope.drawStylizedSedan(
    cx: Float,
    cy: Float,
    carW: Float,
    bodyColor: Color,
    highlightColor: Color,
    signalRight: Boolean,
    blinkOn: Boolean
) {
    val carH = carW * 0.56f
    // Grounded soft contact AO shadow
    drawOval(
        brush = Brush.radialGradient(
            listOf(Color(0xC8090D14), Color(0x44090D14), Color.Transparent),
            center = Offset(cx, cy + carH * 0.48f),
            radius = carW * 0.68f
        ),
        topLeft = Offset(cx - carW * 0.66f, cy + carH * 0.26f),
        size = Size(carW * 1.32f, carH * 0.42f)
    )

    // Tires
    val tireW = carW * 0.16f
    val tireH = carH * 0.28f
    drawRoundRect(
        color = Color(0xFF14181F),
        topLeft = Offset(cx - carW * 0.44f, cy + carH * 0.22f),
        size = Size(tireW, tireH),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = Color(0xFF14181F),
        topLeft = Offset(cx + carW * 0.28f, cy + carH * 0.22f),
        size = Size(tireW, tireH),
        cornerRadius = CornerRadius(6f, 6f)
    )

    // Lower sculpted sedan body
    drawRoundRect(
        color = bodyColor,
        topLeft = Offset(cx - carW * 0.48f, cy - carH * 0.06f),
        size = Size(carW * 0.96f, carH * 0.42f),
        cornerRadius = CornerRadius(12f, 12f)
    )

    // Tapered cabin + rear glass
    val cabin = Path().apply {
        moveTo(cx - carW * 0.36f, cy - carH * 0.05f)
        lineTo(cx - carW * 0.24f, cy - carH * 0.38f)
        lineTo(cx + carW * 0.24f, cy - carH * 0.38f)
        lineTo(cx + carW * 0.36f, cy - carH * 0.05f)
        close()
    }
    drawPath(cabin, bodyColor)
    drawLine(
        color = highlightColor,
        start = Offset(cx - carW * 0.21f, cy - carH * 0.36f),
        end = Offset(cx + carW * 0.21f, cy - carH * 0.36f),
        strokeWidth = 3f,
        cap = StrokeCap.Round
    )

    val rearGlass = Path().apply {
        moveTo(cx - carW * 0.28f, cy - carH * 0.08f)
        lineTo(cx - carW * 0.19f, cy - carH * 0.32f)
        lineTo(cx + carW * 0.19f, cy - carH * 0.32f)
        lineTo(cx + carW * 0.28f, cy - carH * 0.08f)
        close()
    }
    drawPath(rearGlass, Color(0xFF1E293B))

    // Trunk sunlit specular stripe
    drawLine(
        color = highlightColor.copy(alpha = 0.85f),
        start = Offset(cx - carW * 0.34f, cy + carH * 0.01f),
        end = Offset(cx + carW * 0.34f, cy + carH * 0.01f),
        strokeWidth = 2.6f,
        cap = StrokeCap.Round
    )

    // Chrome rear bumper + license plate recess
    drawRoundRect(
        color = Color(0xFFDCE3EB),
        topLeft = Offset(cx - carW * 0.44f, cy + carH * 0.23f),
        size = Size(carW * 0.88f, carH * 0.08f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = Color(0xFFF8FAFC),
        topLeft = Offset(cx - carW * 0.11f, cy + carH * 0.07f),
        size = Size(carW * 0.22f, carH * 0.11f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    // Emissive red taillights
    val tailW = carW * 0.13f
    val tailH = carH * 0.10f
    drawRoundRect(
        color = Color(0xFFFF2B2B),
        topLeft = Offset(cx - carW * 0.43f, cy + carH * 0.05f),
        size = Size(tailW, tailH),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = Color(0xFFFF2B2B),
        topLeft = Offset(cx + carW * 0.30f, cy + carH * 0.05f),
        size = Size(tailW, tailH),
        cornerRadius = CornerRadius(4f, 4f)
    )

    // Blinking amber right turn signal with additive glow halo
    val amberPos = Offset(cx + carW * 0.39f, cy + carH * 0.18f)
    if (signalRight && blinkOn) {
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xCCFFAE00), Color(0x44FFAE00), Color.Transparent),
                center = amberPos,
                radius = carW * 0.18f
            ),
            radius = carW * 0.18f,
            center = amberPos
        )
    }
    drawCircle(
        color = if (signalRight && blinkOn) Color(0xFFFFB700) else Color(0xFF9A5800),
        radius = carW * 0.036f,
        center = amberPos
    )
}
