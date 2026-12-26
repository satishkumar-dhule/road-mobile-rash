package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// RashRender3D — pure-Kotlin DrawScope 2.5D projection helpers
// No Composables, no state, no OpenGL, no native code.
// ---------------------------------------------------------------------------

/**
 * Perspective-projected garage stage: hex floor grid, neon wall strips,
 * contact shadow ellipse, animated hex ring, and three-point highlight arcs.
 */
fun DrawScope.drawGarage3DStage(
    bikeAccent: Color,
    operatorAccent: Color,
    tiltX: Float,
    tiltY: Float,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f + tiltX * 0.5f
    val vpY = h * 0.40f   // vanishing point Y
    val floorY = h * 0.80f

    // --- Hex floor grid (8×8 tiles converging to vanishing point) ---
    val gridAlpha = 0.13f
    val gridColor = bikeAccent.copy(alpha = gridAlpha)
    for (col in -4..4) {
        val bx = cx + col * w * 0.12f
        drawLine(gridColor, Offset(cx + col * w * 0.02f, vpY), Offset(bx, floorY), strokeWidth = 1f)
    }
    for (row in 0..7) {
        val t = row / 7f
        val y = vpY + (floorY - vpY) * t
        val halfW = w * 0.5f * t
        drawLine(gridColor, Offset(cx - halfW, y), Offset(cx + halfW, y), strokeWidth = 1f)
    }

    // --- Neon wall strip-lights: left and right vertical lines fading top→bottom ---
    for (side in listOf(-1f, 1f)) {
        val sx = cx + side * w * 0.48f
        for (seg in 0..7) {
            val sy = h * (0.08f + seg * 0.11f)
            val alpha = (1f - seg / 8f) * 0.55f
            val c = if (side < 0) bikeAccent.copy(alpha = alpha) else operatorAccent.copy(alpha = alpha)
            drawLine(c, Offset(sx, sy), Offset(sx, sy + h * 0.09f), strokeWidth = 2.5f)
        }
    }

    // --- Contact ellipse shadow ---
    val shW = w * 0.32f
    val shH = h * 0.06f
    drawOval(
        color = Color.Black.copy(alpha = 0.52f),
        topLeft = Offset(cx - shW * 0.5f, floorY - shH * 0.5f),
        size = androidx.compose.ui.geometry.Size(shW, shH)
    )

    // --- Animated outer hex ring ---
    val hexR = w * 0.42f
    val hexAngleOff = timeSec * 0.4f
    val hexPath = Path()
    for (i in 0..6) {
        val a = hexAngleOff + i * (PI.toFloat() / 3f)
        val px = cx + hexR * cos(a)
        val py = floorY - hexR * 0.28f + hexR * 0.14f * sin(a)
        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
    }
    hexPath.close()
    drawPath(hexPath, color = bikeAccent.copy(alpha = 0.22f), style = Stroke(width = 1.6f))

    // --- Three-point studio highlight arcs above bike ---
    val arcYBase = vpY + (floorY - vpY) * 0.18f
    for (i in -1..1) {
        val ax = cx + i * w * 0.22f
        val ar = w * 0.10f
        val aColor = if (i == 0) bikeAccent.copy(alpha = 0.55f) else operatorAccent.copy(alpha = 0.30f)
        drawArc(
            color = aColor,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(ax - ar, arcYBase - ar * 0.5f),
            size = androidx.compose.ui.geometry.Size(ar * 2f, ar),
            style = Stroke(width = 1.8f)
        )
    }
}

/**
 * 3-step perspective podium with pulsing amber halo and optional crown.
 */
fun DrawScope.drawHome3DPodium(
    bikeAccent: Color,
    operatorAccent: Color,
    winStreak: Int,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val baseY = h * 0.78f
    val stepW = w * 0.22f
    val cx = w * 0.5f

    // Step heights: 2nd left, 1st center (tallest), 3rd right
    val heights = floatArrayOf(h * 0.22f, h * 0.32f, h * 0.17f)
    val offsets = floatArrayOf(-stepW * 1.1f, 0f, stepW * 1.1f)
    val colors = arrayOf(
        Color(0xFFC0C0C0),   // silver
        Color(0xFFFFD700),   // gold
        Color(0xFFCD7F32)    // bronze
    )

    // Pulsing amber halo behind position 1 (center)
    val haloPulse = (sin(timeSec * 2.2f) * 0.5f + 0.5f).coerceIn(0f, 1f)
    drawCircle(
        color = Color(0xFFFFB300).copy(alpha = 0.18f + haloPulse * 0.14f),
        radius = stepW * 1.0f,
        center = Offset(cx, baseY - heights[1] * 0.5f)
    )

    // Draw each step with foreshortened top face
    for (i in 0..2) {
        val stepX = cx + offsets[i] - stepW * 0.5f
        val stepTop = baseY - heights[i]
        val faceH = heights[i] * 0.14f   // foreshortened top face

        // Front face
        drawRect(
            color = colors[i].copy(alpha = 0.72f),
            topLeft = Offset(stepX, stepTop),
            size = androidx.compose.ui.geometry.Size(stepW, heights[i])
        )
        // Top face (foreshortened)
        val topPath = Path().apply {
            moveTo(stepX, stepTop)
            lineTo(stepX + stepW, stepTop)
            lineTo(stepX + stepW - stepW * 0.08f, stepTop - faceH)
            lineTo(stepX + stepW * 0.08f, stepTop - faceH)
            close()
        }
        drawPath(topPath, color = colors[i].copy(alpha = 0.90f))

        // Number plate (white rect)
        val plateW = stepW * 0.44f
        val plateH = heights[i] * 0.26f
        val plateCx = stepX + stepW * 0.5f - plateW * 0.5f
        val plateCy = stepTop + heights[i] * 0.28f
        drawRect(
            color = Color.White.copy(alpha = 0.85f),
            topLeft = Offset(plateCx, plateCy),
            size = androidx.compose.ui.geometry.Size(plateW, plateH)
        )

        // Step outline
        drawRect(
            color = colors[i].copy(alpha = 0.95f),
            topLeft = Offset(stepX, stepTop),
            size = androidx.compose.ui.geometry.Size(stepW, heights[i]),
            style = Stroke(width = 1.2f)
        )
    }

    // Crown above position 1 for win streak >= 3
    if (winStreak >= 3) {
        val crownCx = cx
        val crownBY = baseY - heights[1] - h * 0.085f
        val crownW = stepW * 0.52f
        val crownH = h * 0.055f
        val crownPath = Path().apply {
            moveTo(crownCx - crownW * 0.5f, crownBY)
            lineTo(crownCx - crownW * 0.5f, crownBY - crownH * 0.5f)
            lineTo(crownCx - crownW * 0.17f, crownBY - crownH)
            lineTo(crownCx, crownBY - crownH * 0.6f)
            lineTo(crownCx + crownW * 0.17f, crownBY - crownH)
            lineTo(crownCx + crownW * 0.5f, crownBY - crownH * 0.5f)
            lineTo(crownCx + crownW * 0.5f, crownBY)
            close()
        }
        drawPath(crownPath, color = Color(0xFFFFD700).copy(alpha = 0.90f))
        drawPath(crownPath, color = Color(0xFFFFD700), style = Stroke(width = 1.4f))
    }
}

/**
 * Stylized globe with lat/lon grid, glowing pin, terminator shadow, slow rotation.
 */
fun DrawScope.drawTracks3DGlobe(
    mapX: Float,
    mapY: Float,
    accentColor: Color,
    timeSec: Float,
    w: Float,
    h: Float,
) {
    val cx = w * 0.5f
    val cy = h * 0.5f
    val r = minOf(w, h) * 0.42f
    val rotShift = sin(timeSec * 0.15f) * w * 0.04f

    // Globe outline
    drawCircle(color = Color(0xFF0C1A2D), radius = r, center = Offset(cx, cy))
    drawCircle(color = accentColor.copy(alpha = 0.55f), radius = r, center = Offset(cx, cy), style = Stroke(width = 1.6f))

    // 5 latitude ellipses (foreshortened)
    for (lat in 1..5) {
        val frac = lat / 6f
        val latY = cy - r * (frac * 2f - 1f)
        val latR = r * kotlin.math.sqrt(1f - (frac * 2f - 1f) * (frac * 2f - 1f))
        val eH = latR * 0.28f
        drawOval(
            color = accentColor.copy(alpha = 0.12f),
            topLeft = Offset(cx - latR, latY - eH * 0.5f),
            size = androidx.compose.ui.geometry.Size(latR * 2f, eH),
            style = Stroke(width = 0.8f)
        )
    }

    // 8 longitude arcs (shifted by rotation)
    for (lon in 0 until 8) {
        val angle = lon * PI.toFloat() / 4f
        val x1 = cx + (r * cos(angle) + rotShift).coerceIn(cx - r, cx + r)
        val x2 = cx + (r * cos(angle + PI.toFloat() / 8f) + rotShift).coerceIn(cx - r, cx + r)
        drawLine(
            color = accentColor.copy(alpha = 0.10f),
            start = Offset(x1, cy - r),
            end = Offset(x2, cy + r),
            strokeWidth = 0.8f
        )
    }

    // Terminator shadow: left-half darker overlay
    drawArc(
        color = Color.Black.copy(alpha = 0.30f),
        startAngle = 90f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = Offset(cx - r, cy - r),
        size = androidx.compose.ui.geometry.Size(r * 2f, r * 2f)
    )

    // Glowing pin at projected mapX/mapY
    val pinX = cx - r + mapX * r * 2f + rotShift
    val pinY = cy - r + mapY * r * 2f
    val inGlobe = (pinX - cx) * (pinX - cx) + (pinY - cy) * (pinY - cy) < r * r
    if (inGlobe) {
        drawCircle(color = accentColor.copy(alpha = 0.35f), radius = 9f, center = Offset(pinX, pinY))
        drawCircle(color = accentColor, radius = 4f, center = Offset(pinX, pinY))
        drawCircle(color = Color.White, radius = 2f, center = Offset(pinX, pinY))
    }
}

/**
 * Compact victory podium (fits in ~54dp circle canvas) with place-sensitive colors
 * and sparkle dots on the winner's step.
 */
fun DrawScope.drawVictory3DPodium(
    place: Int,
    bikeAccent: Color,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val baseY = h * 0.82f
    val stepW = w * 0.24f
    val heights = floatArrayOf(h * 0.24f, h * 0.34f, h * 0.19f)
    val offsets = floatArrayOf(-stepW * 1.1f, 0f, stepW * 1.1f)
    val podiumColors = arrayOf(
        Color(0xFFC0C0C0),   // silver — 2nd
        Color(0xFFFFD700),   // gold   — 1st
        Color(0xFFCD7F32)    // bronze — 3rd
    )

    for (i in 0..2) {
        val stepX = cx + offsets[i] - stepW * 0.5f
        val stepTop = baseY - heights[i]
        drawRect(
            color = podiumColors[i].copy(alpha = 0.70f),
            topLeft = Offset(stepX, stepTop),
            size = androidx.compose.ui.geometry.Size(stepW, heights[i])
        )
        val faceH = heights[i] * 0.13f
        val topPath = Path().apply {
            moveTo(stepX, stepTop)
            lineTo(stepX + stepW, stepTop)
            lineTo(stepX + stepW - stepW * 0.07f, stepTop - faceH)
            lineTo(stepX + stepW * 0.07f, stepTop - faceH)
            close()
        }
        drawPath(topPath, color = podiumColors[i].copy(alpha = 0.90f))
        drawRect(
            color = podiumColors[i],
            topLeft = Offset(stepX, stepTop),
            size = androidx.compose.ui.geometry.Size(stepW, heights[i]),
            style = Stroke(width = 1f)
        )
    }

    // Map finish place (1,2,3) → step index (1,0,2) and draw sparkles on that step
    val winnerStep = when (place) { 1 -> 1; 2 -> 0; else -> 2 }
    val sparkCx = cx + offsets[winnerStep]
    val sparkCy = baseY - heights[winnerStep] - h * 0.06f
    for (i in 0 until 8) {
        val a = i * PI.toFloat() / 4f
        val dist = (12f + 6f * sin(timeSec * 6f + i)).coerceAtLeast(4f)
        val sx = sparkCx + cos(a) * dist
        val sy = sparkCy + sin(a) * dist * 0.6f
        drawCircle(color = bikeAccent.copy(alpha = 0.80f), radius = 2.2f, center = Offset(sx, sy))
    }
}

/**
 * Boss duel HUD widget: two motorcycle silhouettes facing each other with a
 * lightning bolt between them and alternating glow pulses.
 */
fun DrawScope.drawBoss3DDuel(
    bossAccent: Color,
    playerAccent: Color,
    timeSec: Float,
) {
    val w = size.width
    val h = size.height
    val midY = h * 0.52f

    // Player glow (left side) — pulse at 1.8 Hz
    val playerPulse = (sin(timeSec * 1.8f * 2f * PI.toFloat()) * 0.5f + 0.5f)
    drawCircle(
        color = playerAccent.copy(alpha = 0.18f + playerPulse * 0.16f),
        radius = w * 0.22f,
        center = Offset(w * 0.22f, midY)
    )

    // Boss glow (right side) — pulse at 2.5 Hz, offset phase
    val bossPulse = (sin(timeSec * 2.5f * 2f * PI.toFloat() + 1.2f) * 0.5f + 0.5f)
    drawCircle(
        color = bossAccent.copy(alpha = 0.18f + bossPulse * 0.16f),
        radius = w * 0.22f,
        center = Offset(w * 0.78f, midY)
    )

    // Player bike silhouette (simple angular shape, facing right)
    val pBike = Path().apply {
        val bx = w * 0.08f; val by = midY
        moveTo(bx, by + h * 0.08f)
        lineTo(bx + w * 0.08f, by + h * 0.08f)
        lineTo(bx + w * 0.12f, by - h * 0.04f)
        lineTo(bx + w * 0.06f, by - h * 0.09f)
        lineTo(bx + w * 0.01f, by - h * 0.09f)
        lineTo(bx - w * 0.02f, by - h * 0.04f)
        close()
    }
    drawPath(pBike, color = playerAccent.copy(alpha = 0.85f))
    drawPath(pBike, color = playerAccent, style = Stroke(width = 1.2f))

    // Boss bike silhouette (mirrored, facing left)
    val bbx = w * 0.92f; val bby = midY
    val bBike = Path().apply {
        moveTo(bbx, bby + h * 0.08f)
        lineTo(bbx - w * 0.08f, bby + h * 0.08f)
        lineTo(bbx - w * 0.12f, bby - h * 0.04f)
        lineTo(bbx - w * 0.06f, bby - h * 0.09f)
        lineTo(bbx - w * 0.01f, bby - h * 0.09f)
        lineTo(bbx + w * 0.02f, bby - h * 0.04f)
        close()
    }
    drawPath(bBike, color = bossAccent.copy(alpha = 0.85f))
    drawPath(bBike, color = bossAccent, style = Stroke(width = 1.2f))

    // Lightning bolt zigzag between them
    val lx1 = w * 0.38f; val lx2 = w * 0.62f
    val bolt = Path().apply {
        moveTo(lx1, midY - h * 0.10f)
        lineTo(w * 0.48f, midY)
        lineTo(w * 0.44f, midY)
        lineTo(lx2, midY + h * 0.10f)
        lineTo(w * 0.52f, midY)
        lineTo(w * 0.56f, midY)
        close()
    }
    drawPath(bolt, color = Color(0xFFFFE033).copy(alpha = 0.90f))
    drawPath(bolt, color = Color.White.copy(alpha = 0.70f), style = Stroke(width = 1.0f))
}
