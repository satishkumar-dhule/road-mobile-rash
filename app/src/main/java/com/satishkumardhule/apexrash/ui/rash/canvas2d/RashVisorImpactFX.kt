package com.satishkumardhule.apexrash.ui.rash.canvas2d

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Pre-computed spiderweb helmet-visor fractures cached once per viewport size (zero per-frame allocations).
 * Placed strictly along outer/corner glass zones so the central racing line stays razor clear!
 */
internal class VisorCrackCache {
    private var lastW = 0f
    private var lastH = 0f
    val zone1 = Path() // Primary upper-left spiderweb fracture
    val zone2 = Path() // Secondary right-edge impact fracture
    val zone3 = Path() // Severe lower-left web shards
    private var lastGlintWidth = -1f
    private var cachedGlintStroke = Stroke(width = 1.2f, cap = StrokeCap.Round)

    fun glintStrokeFor(width: Float): Stroke {
        if (width != lastGlintWidth) {
            lastGlintWidth = width
            cachedGlintStroke = Stroke(width = width, cap = StrokeCap.Round)
        }
        return cachedGlintStroke
    }

    fun ensureBuilt(w: Float, h: Float) {
        if (lastW == w && lastH == h) return
        lastW = w
        lastH = h
        buildWeb(zone1, w * 0.14f, h * 0.24f, minOf(w, h) * 0.28f, arms = 7, seed = 1.1f)
        buildWeb(zone2, w * 0.87f, h * 0.34f, minOf(w, h) * 0.25f, arms = 6, seed = 2.4f)
        buildWeb(zone3, w * 0.16f, h * 0.72f, minOf(w, h) * 0.24f, arms = 6, seed = 3.7f)
    }

    private fun buildWeb(path: Path, cx: Float, cy: Float, maxR: Float, arms: Int, seed: Float) {
        path.reset()
        val endXs = FloatArray(arms)
        val endYs = FloatArray(arms)
        val midXs = FloatArray(arms)
        val midYs = FloatArray(arms)
        for (i in 0 until arms) {
            val jitter = sin(i * 2.13f + seed) * 0.24f
            val ang = i * (2f * Math.PI.toFloat() / arms) + jitter
            val len = maxR * (0.68f + abs(cos(i * 1.7f + seed)) * 0.38f)
            val mx = cx + cos(ang) * len * 0.42f + sin(i * 3.1f + seed) * 12f
            val my = cy + sin(ang) * len * 0.42f + cos(i * 2.7f + seed) * 10f
            val ex = cx + cos(ang) * len
            val ey = cy + sin(ang) * len
            midXs[i] = mx; midYs[i] = my
            endXs[i] = ex; endYs[i] = ey
            path.moveTo(cx, cy)
            path.lineTo(mx, my)
            path.lineTo(ex, ey)
            // Secondary jagged fork branching off outer ray
            val forkAng = ang + (if (i % 2 == 0) 0.42f else -0.40f)
            path.moveTo(mx, my)
            path.lineTo(mx + cos(forkAng) * len * 0.38f, my + sin(forkAng) * len * 0.38f)
        }
        // Concentric shattered web rings linking adjacent radial cracks
        for (i in 0 until arms) {
            val next = (i + 1) % arms
            if (i % 2 == 0) {
                path.moveTo(midXs[i], midYs[i])
                path.lineTo(midXs[next], midYs[next])
            }
            if (i % 3 == 0) {
                path.moveTo(endXs[i] * 0.72f + cx * 0.28f, endYs[i] * 0.72f + cy * 0.28f)
                path.lineTo(endXs[next] * 0.72f + cx * 0.28f, endYs[next] * 0.72f + cy * 0.28f)
            }
        }
    }
}

internal object RashVisorImpactFX {

    private val DARK_CRACK_STROKE = Stroke(width = 2.6f, cap = StrokeCap.Round)
    private val SLOWMO_VIGNETTE_BRUSH = Brush.radialGradient(
        0.35f to Color.Transparent,
        1.0f to Color(0xFF04070D),
        center = Offset.Zero,
        radius = 1f
    )
    private val CHROMA_LEFT_BRUSH = Brush.horizontalGradient(
        0f to Color(0xFFFF2442),
        1f to Color.Transparent,
        startX = 0f,
        endX = 1f
    )
    private val CHROMA_RIGHT_BRUSH = Brush.horizontalGradient(
        0f to Color.Transparent,
        1f to Color(0xFF39E6FF),
        startX = 0f,
        endX = 1f
    )
    private val CHOPPER_BEAM_BRUSH = Brush.verticalGradient(
        0f to Color(0x36DCEFFF),
        0.65f to Color(0x22EAF6FF),
        1f to Color.Transparent,
        startY = 0f,
        endY = 1f
    )
    private val CHOPPER_SPOT_BRUSH = Brush.radialGradient(
        0f to Color(0x32FFFFFF),
        1f to Color.Transparent,
        center = Offset.Zero,
        radius = 1f
    )

    /**
     * Progressive shattered helmet-visor cracks triggered by crashes & low bike integrity.
     * Drawn as two passes (dark glass refraction bevel + crisp bright specular highlight).
     */
    fun DrawScope.drawVisorCracks(
        cache: VisorCrackCache,
        w: Float,
        h: Float,
        severity: Float, // 0..1
        impactFlash: Float
    ) {
        if (severity <= 0.04f) return
        cache.ensureBuilt(w, h)
        val a = (severity * 0.76f).coerceIn(0f, 0.80f)
        val glowBoost = (1f + impactFlash * 0.6f).coerceAtMost(1.45f)

        val glintStroke = cache.glintStrokeFor((1.2f * glowBoost).coerceAtMost(2.0f))

        // Zone 1 appears on first fall / moderate damage
        drawPath(cache.zone1, Color(0xFF0A0D12).copy(alpha = 0.36f * a), style = DARK_CRACK_STROKE)
        drawPath(cache.zone1, Color(0xFFEAF7FF).copy(alpha = 0.62f * a), style = glintStroke)

        // Zone 2 fractures appear on heavy fall or <65% integrity
        if (severity > 0.36f) {
            val a2 = ((severity - 0.36f) / 0.34f).coerceIn(0f, 1f)
            drawPath(cache.zone2, Color(0xFF0A0D12).copy(alpha = 0.38f * a2), style = DARK_CRACK_STROKE)
            drawPath(cache.zone2, Color(0xFFEAF7FF).copy(alpha = 0.65f * a2), style = glintStroke)
        }

        // Zone 3 critical shatter fractures on severe crashes / <35% integrity
        if (severity > 0.68f) {
            val a3 = ((severity - 0.68f) / 0.32f).coerceIn(0f, 1f)
            drawPath(cache.zone3, Color(0xFF0A0D12).copy(alpha = 0.40f * a3), style = DARK_CRACK_STROKE)
            drawPath(cache.zone3, Color(0xFFFFD8D0).copy(alpha = 0.65f * a3), style = glintStroke)
        }
    }

    /**
     * Smooth widescreen cinema letterbox bars & focus tint during bullet-time slo-mo moments
     * (takedowns, crashes, stunt air hang-time, and blistering near-misses).
     */
    fun DrawScope.drawSlowMoCinemaBars(
        w: Float,
        h: Float,
        slowMoTimer: Float
    ) {
        if (slowMoTimer <= 0.02f) return
        val intensity = (slowMoTimer / 0.35f).coerceIn(0f, 1f)
        val barH = h * 0.085f * intensity

        // Cool desaturated focus wash across frame
        drawRect(
            color = Color(0xFF0E1D2E).copy(alpha = 0.16f * intensity),
            size = Size(w, h)
        )
        // Subtle radial tunnel focus spotlight
        val vigR = (maxOf(w, h) * 0.68f).coerceAtLeast(1f)
        val vigCx = w * 0.5f
        val vigCy = h * 0.52f
        withTransform({
            translate(left = vigCx, top = vigCy)
            scale(scaleX = vigR, scaleY = vigR, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = SLOWMO_VIGNETTE_BRUSH,
                topLeft = Offset(-vigCx / vigR, -vigCy / vigR),
                size = Size(w / vigR, h / vigR),
                alpha = (0.42f * intensity).coerceIn(0f, 1f)
            )
        }
        // Smooth top/bottom action-cinema letterbox bars
        val barCol = Color(0xFF04060A).copy(alpha = 0.88f * intensity)
        drawRect(color = barCol, topLeft = Offset.Zero, size = Size(w, barH))
        drawRect(color = barCol, topLeft = Offset(0f, h - barH), size = Size(w, barH))
    }

    /**
     * Subtle Burnout-style RGB chromatic-split edge pulse during brutal collision frames.
     */
    fun DrawScope.drawCrashChromaticSplit(
        w: Float,
        h: Float,
        intensity: Float
    ) {
        if (intensity <= 0.04f) return
        val a = (intensity * 0.24f).coerceIn(0f, 0.26f)
        val band = w * 0.075f * intensity.coerceIn(0.3f, 1.0f)
        if (band <= 0.5f) return
        withTransform({
            scale(scaleX = band, scaleY = 1f, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = CHROMA_LEFT_BRUSH,
                topLeft = Offset.Zero,
                size = Size(1f, h),
                alpha = a
            )
        }
        withTransform({
            translate(left = w - band, top = 0f)
            scale(scaleX = band, scaleY = 1f, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = CHROMA_RIGHT_BRUSH,
                topLeft = Offset.Zero,
                size = Size(1f, h),
                alpha = a
            )
        }
    }

    /**
     * Flying gravel chunks & metallic debris bursting toward the camera during high-side crashes.
     */
    fun DrawScope.drawAsphaltDebris(
        w: Float,
        h: Float,
        crashTimer: Float,
        crashDuration: Float,
        timeSec: Float,
        calmMult: Float
    ) {
        if (crashTimer <= 0.15f || calmMult < 0.3f) return
        val t = ((crashDuration - crashTimer) / crashDuration).coerceIn(0f, 1f)
        if (t > 0.72f) return
        val fade = (1f - t / 0.72f).coerceIn(0f, 1f) * calmMult
        val cx = w * 0.5f
        val cy = h * 0.72f

        for (i in 0 until 10) {
            val ang = (i * 0.92f) + sin(i * 3.1f) * 0.4f
            val dist = (45f + t * (280f + (i % 5) * 95f)) * (if (i % 3 == 0) 1.25f else 0.9f)
            val gx = cx + cos(ang) * dist
            val gy = cy + sin(ang) * dist * 0.55f - sin(t * Math.PI.toFloat()) * (60f + (i % 4) * 32f)
            val r = (3.5f + (i % 3) * 3.0f) * (1f + t * 0.8f)
            val col = when (i % 4) {
                0 -> Color(0xFFFFB74D) // glowing hot spark chunk
                1 -> Color(0xFF3B4048) // dark gravel stone
                2 -> Color(0xFF707884) // shattered fairing chip
                else -> Color(0xFF1F2329) // rubber debris
            }
            drawCircle(
                color = col.copy(alpha = fade * (if (i % 4 == 0) 0.92f else 0.78f)),
                radius = r,
                center = Offset(gx + sin(timeSec * 8f + i) * 4f, gy)
            )
        }
    }

    /**
     * Sliding rain / water-puddle spray droplets clinging to the helmet visor and swept outward by airflow.
     */
    fun DrawScope.drawVisorWaterDroplets(
        w: Float,
        h: Float,
        splashTimer: Float,
        isRaining: Boolean,
        speed: Float,
        timeSec: Float
    ) {
        val baseAmt = when {
            splashTimer > 0.05f -> splashTimer.coerceIn(0f, 1f)
            isRaining && speed > 45f -> 0.46f
            else -> 0f
        }
        if (baseAmt <= 0.05f) return

        val count = if (splashTimer > 0.05f) 10 else 7
        val drift = (speed / 120f).coerceIn(0.4f, 1.8f)
        for (i in 0 until count) {
            val side = if (i % 2 == 0) -1f else 1f
            val cycle = ((timeSec * (0.45f + (i % 3) * 0.14f) * drift + i * 0.29f) % 1f)
            val sx = w * 0.5f + side * w * (0.20f + cycle * 0.28f)
            val sy = h * (0.14f + ((i * 37) % 68) / 100f) - cycle * 24f
            val r = (3.5f + (i % 4) * 2.4f) * (0.7f + baseAmt * 0.4f)
            val a = baseAmt * sin(cycle * Math.PI.toFloat()).coerceIn(0f, 1f) * 0.55f
            drawCircle(Color(0xFFCDEEFF).copy(alpha = a * 0.45f), r, Offset(sx, sy))
            drawCircle(Color.White.copy(alpha = a * 0.85f), r * 0.35f, Offset(sx - r * 0.28f, sy - r * 0.28f))
        }
    }

    /**
     * Sweeping volumetric police helicopter searchlight cone when wanted level reaches 2+ heat stars!
     */
    fun DrawScope.drawChopperSpotlight(
        w: Float,
        h: Float,
        horizonBaseY: Float,
        chopperSearchX: Float,
        heatStars: Int,
        timeSec: Float,
        tempPath: Path
    ) {
        if (heatStars < 2) return
        val sourceX = w * (0.5f + sin(timeSec * 0.35f) * 0.22f)
        val sourceY = -24f
        val targetX = (w * (0.5f + chopperSearchX * 0.36f)).coerceIn(w * 0.08f, w * 0.92f)
        val targetY = horizonBaseY + h * 0.26f
        val beamHalfW = w * (0.11f + (if (heatStars >= 4) 0.04f else 0f))
        val beamSpanY = (targetY - sourceY).coerceAtLeast(1f)

        tempPath.reset()
        tempPath.moveTo(sourceX - 10f, 0f)
        tempPath.lineTo(sourceX + 10f, 0f)
        tempPath.lineTo(targetX + beamHalfW, 1f)
        tempPath.lineTo(targetX - beamHalfW, 1f)
        tempPath.close()
        withTransform({
            translate(left = 0f, top = sourceY)
            scale(scaleX = 1f, scaleY = beamSpanY, pivot = Offset.Zero)
        }) {
            drawPath(tempPath, CHOPPER_BEAM_BRUSH)
        }
        val spotR = (beamHalfW * 1.15f).coerceAtLeast(1f)
        withTransform({
            translate(left = targetX, top = targetY - 12f)
            scale(scaleX = spotR, scaleY = spotR, pivot = Offset.Zero)
        }) {
            drawOval(
                brush = CHOPPER_SPOT_BRUSH,
                topLeft = Offset(-beamHalfW / spotR, -26f / spotR),
                size = Size((beamHalfW * 2f) / spotR, 52f / spotR)
            )
        }
    }

    /**
     * Progressive near-death tunnel vision & rhythmic double-pulse heartbeat vignette
     * when player integrity drops below 45% (intensified below 28%).
     */
    fun DrawScope.drawNearDeathTunnelVision(
        w: Float,
        h: Float,
        hpFrac: Float,
        timeSec: Float,
        calmMode: Boolean
    ) {
        if (hpFrac >= 0.45f) return
        val danger = ((0.45f - hpFrac) / 0.35f).coerceIn(0f, 1f)
        // Double-thump heartbeat curve: sharp lub-dub below 28% HP
        val beatRate = if (hpFrac < 0.25f) 1.55f else 1.12f
        val phase = (timeSec * beatRate) % 1f
        val lub = (1f - abs(phase - 0.14f) / 0.08f).coerceIn(0f, 1f)
        val dub = (1f - abs(phase - 0.30f) / 0.07f).coerceIn(0f, 1f) * 0.72f
        val pulse = if (calmMode) 0.25f else maxOf(lub, dub)

        val alphaEdge = ((danger * 0.48f) + (pulse * danger * 0.26f)).coerceIn(0f, 0.78f)
        val radius = (maxOf(w, h) * (0.76f - danger * 0.22f - pulse * danger * 0.06f)).coerceAtLeast(1f)
        val center = Offset(w * 0.5f, h * 0.50f)

        drawRect(
            brush = Brush.radialGradient(
                0.28f to Color.Transparent,
                0.72f to Color(0xFF4A0810).copy(alpha = alphaEdge * 0.52f),
                1.0f to Color(0xFF1A0205).copy(alpha = alphaEdge),
                center = center,
                radius = radius
            ),
            size = Size(w, h)
        )

        if (!calmMode && hpFrac < 0.28f) {
            val edgeW = w * (0.055f + danger * 0.05f + pulse * 0.03f)
            val edgeA = (danger * 0.28f + pulse * 0.18f).coerceIn(0f, 0.42f)
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color(0xFFD92638).copy(alpha = edgeA), Color.Transparent)),
                topLeft = Offset.Zero,
                size = Size(edgeW, h)
            )
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFD92638).copy(alpha = edgeA))),
                topLeft = Offset(w - edgeW, 0f),
                size = Size(edgeW, h)
            )
        }
    }

    /**
     * Directional hit arc on the left or right visor edge showing which side an impact struck from.
     */
    fun DrawScope.drawDirectionalImpactArc(
        w: Float,
        h: Float,
        hitSide: Int,
        alpha: Float,
        calmMult: Float
    ) {
        if (hitSide == 0 || alpha <= 0.03f) return
        val a = (alpha * 0.52f * calmMult).coerceIn(0f, 0.55f)
        val bandW = w * 0.18f
        val col = Color(0xFFFF3848)
        if (hitSide < 0) {
            drawRect(
                brush = Brush.horizontalGradient(listOf(col.copy(alpha = a), Color.Transparent)),
                topLeft = Offset.Zero,
                size = Size(bandW, h)
            )
        } else {
            drawRect(
                brush = Brush.horizontalGradient(listOf(Color.Transparent, col.copy(alpha = a))),
                topLeft = Offset(w - bandW, 0f),
                size = Size(bandW, h)
            )
        }
    }

    /**
     * Brief peripheral focus-dim & radial shock wash on hard collisions, kicks, punches, or gunfire hits.
     */
    fun DrawScope.drawImpactVisionShock(
        w: Float,
        h: Float,
        blurAmt: Float,
        calmMult: Float
    ) {
        if (blurAmt <= 0.03f) return
        val amt = (blurAmt * calmMult).coerceIn(0f, 1f)
        val cx = w * 0.5f
        val cy = h * 0.52f
        val outerR = (maxOf(w, h) * (0.72f - amt * 0.16f)).coerceAtLeast(1f)
        drawRect(
            brush = Brush.radialGradient(
                0.24f to Color.Transparent,
                0.78f to Color(0xFF0A0D14).copy(alpha = amt * 0.34f),
                1.0f to Color(0xFF050609).copy(alpha = amt * 0.58f),
                center = Offset(cx, cy),
                radius = outerR
            ),
            size = Size(w, h)
        )
    }

    /**
     * Clean emerald outer-rim recovery wash when collecting a roadside Health Pack.
     */
    fun DrawScope.drawHealRecoveryWash(
        w: Float,
        h: Float,
        healAlpha: Float
    ) {
        if (healAlpha <= 0.02f) return
        val a = (healAlpha * 0.36f).coerceIn(0f, 0.36f)
        val center = Offset(w * 0.5f, h * 0.5f)
        drawRect(
            brush = Brush.radialGradient(
                0.35f to Color.Transparent,
                1.0f to Color(0xFF2FB377).copy(alpha = a),
                center = center,
                radius = (maxOf(w, h) * 0.78f).coerceAtLeast(1f)
            ),
            size = Size(w, h)
        )
    }
}
