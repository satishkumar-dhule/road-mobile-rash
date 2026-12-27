package com.satishkumardhule.apexrash.ui.rash.canvas2d

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashWeather
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Research-backed optical, atmospheric, and perceptual helpers:
 * 1. Hillaire (2020) / Bruneton exponential Beer-Lambert aerial perspective & Mie horizon scattering.
 * 2. Ambient biome color-grading tints harmonizing studio PNG sprites with skybox lighting.
 * 3. Pretto & Chatziastros peripheral optic-flow velocity streaks (strictly outside central foveal vision).
 */
internal object RashAtmosphericOptics {

    // 1-entry unit-space brush caches (safe on single Compose draw thread; change only on track switch)
    private var lastMieSun: Color = Color.Unspecified
    private var lastMieFog: Color = Color.Unspecified
    private var lastMieAlpha: Float = -1f
    private var cachedMieBrush: Brush? = null

    private var lastHazeFog: Color = Color.Unspecified
    private var lastHazeGround: Color = Color.Unspecified
    private var cachedHazeBrush: Brush? = null

    private var lastVeilFog: Color = Color.Unspecified
    private var lastVeilSun: Color = Color.Unspecified
    private var lastVeilNight: Boolean = false
    private var cachedVeilBrush: Brush? = null

    private fun mieBrushFor(sunColor: Color, horizonFog: Color, peakAlpha: Float): Brush {
        val existing = cachedMieBrush
        if (existing != null && sunColor == lastMieSun && horizonFog == lastMieFog && peakAlpha == lastMieAlpha) {
            return existing
        }
        val b = Brush.radialGradient(
            0.0f to sunColor.copy(alpha = peakAlpha),
            0.42f to horizonFog.copy(alpha = peakAlpha * 0.45f),
            1.0f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f
        )
        lastMieSun = sunColor
        lastMieFog = horizonFog
        lastMieAlpha = peakAlpha
        cachedMieBrush = b
        return b
    }

    private fun hazeBrushFor(horizonFog: Color, groundBase: Color): Brush {
        val existing = cachedHazeBrush
        if (existing != null && horizonFog == lastHazeFog && groundBase == lastHazeGround) {
            return existing
        }
        val b = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.38f to horizonFog.copy(alpha = 0.28f),
            0.76f to horizonFog.copy(alpha = 0.72f),
            1.0f to groundBase,
            startY = 0f,
            endY = 1f
        )
        lastHazeFog = horizonFog
        lastHazeGround = groundBase
        cachedHazeBrush = b
        return b
    }

    private fun veilBrushFor(horizonFog: Color, sunColor: Color, isNight: Boolean): Brush {
        val existing = cachedVeilBrush
        if (existing != null && horizonFog == lastVeilFog && sunColor == lastVeilSun && isNight == lastVeilNight) {
            return existing
        }
        val veilTint = if (isNight) horizonFog else lerp(horizonFog, sunColor, 0.22f)
        val b = Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.28f to veilTint.copy(alpha = 0.54f),
            0.55f to horizonFog.copy(alpha = 0.34f),
            1.0f to Color.Transparent,
            startY = 0f,
            endY = 1f
        )
        lastVeilFog = horizonFog
        lastVeilSun = sunColor
        lastVeilNight = isNight
        cachedVeilBrush = b
        return b
    }

    /**
     * Electric cyberpunk horizon haze blending every track biome toward neon indigo/magenta dusk
     * so the highway vanishing point radiates intense Blade-Runner atmosphere.
     */
    fun computeHorizonFog(track: RashTrack): Color {
        val base = lerp(track.biome.fogTint, track.biome.skyHorizon, 0.35f)
        val cyberMood = when {
            track.biome.weather == RashWeather.SNOW -> Color(0xFF0E294D)
            track.isDesert -> Color(0xFF3A0F3B)
            track.biome.weather == RashWeather.RAIN -> Color(0xFF091B3A)
            else -> Color(0xFF1A0B38)
        }
        return lerp(base, cyberMood, 0.58f)
    }

    /**
     * Neon-dusk ambient color filter harmonizing studio-lit bikes & cars with the cyberpunk world.
     */
    fun computeEnvTint(track: RashTrack): Color = when {
        track.biome.weather == RashWeather.SNOW -> Color(0xFFB3E8FF)
        track.isDesert -> Color(0xFFFFB3DE)
        track.biome.weather == RashWeather.RAIN -> Color(0xFF9BE6FF)
        track.biome.isNight && track.isUrban -> Color(0xFF9FD6FF)
        track.biome.isNight -> Color(0xFFB3BFFF)
        track.isTropical -> Color(0xFFFFC4EA)
        else -> Color(0xFFB8D8FF)
    }

    fun computeHorizonFog(trackIndex: Int, fogTint: Color, skyHorizon: Color): Color {
        val base = lerp(fogTint, skyHorizon, 0.30f)
        val mood = when (trackIndex % 4) {
            0 -> Color(0xFF1B0C3C)
            1 -> Color(0xFF091F3E)
            2 -> Color(0xFF2D0A38)
            else -> Color(0xFF0B1638)
        }
        return lerp(base, mood, 0.58f)
    }

    fun computeEnvTint(trackIndex: Int): Color = when (trackIndex % 4) {
        0 -> Color(0xFFB4DCFF)
        1 -> Color(0xFFFFB8DF)
        2 -> Color(0xFFA0F0FF)
        else -> Color(0xFFC8B8FF)
    }

    /**
     * Physically-based Beer-Lambert atmospheric fog density: `1 - exp(-density * max(0, dist - start))`.
     * Keeps foreground road tack-sharp while smoothly scattering distant geometry toward the horizon.
     */
    fun aerialScattering(distM: Float, startM: Float, density: Float, maxFog: Float = 0.78f): Float {
        val d = (distM - startM).coerceAtLeast(0f)
        if (d <= 0f) return 0f
        return (1f - exp(-density * d)).coerceIn(0f, maxFog)
    }

    /**
     * Subtle Mie forward-scattering horizon glow & multi-stop skybox-to-ground seam dissolve.
     */
    fun DrawScope.drawMieHorizonScattering(
        w: Float,
        horizonBaseY: Float,
        h: Float,
        skyOffset: Float,
        sunColor: Color,
        horizonFog: Color,
        groundBase: Color,
        isNight: Boolean,
        inTunnel: Boolean,
        isManhattanSky: Boolean
    ) {
        // Directional Mie lobe around sun azimuth (kept gentle on Manhattan so it kisses the photo sun)
        if (!inTunnel) {
            val sunX = w * (0.50f + (skyOffset * 0.08f).coerceIn(-0.22f, 0.22f))
            val sunY = horizonBaseY - h * (if (isManhattanSky) 0.02f else 0.055f)
            val lobeR = w * (if (isManhattanSky) 0.34f else 0.38f)
            if (lobeR > 0.5f) {
                val peakAlpha = when {
                    isNight -> 0.08f
                    isManhattanSky -> 0.14f
                    else -> 0.22f
                }
                val mieBrush = mieBrushFor(sunColor, horizonFog, peakAlpha)
                withTransform({
                    translate(left = sunX, top = sunY)
                    scale(scaleX = lobeR, scaleY = lobeR, pivot = Offset.Zero)
                }) {
                    drawCircle(
                        brush = mieBrush,
                        radius = 1f,
                        center = Offset.Zero
                    )
                }
            }
        }

        // Smooth vertical aerial-perspective dissolve eliminating any hard photo-to-terrain edge
        val hazeTop = horizonBaseY - h * (if (isManhattanSky) 0.055f else 0.085f)
        val hazeEnd = horizonBaseY + h * 0.025f
        val hazeH = (hazeEnd - hazeTop).coerceAtLeast(16f)
        val hazeBrush = hazeBrushFor(horizonFog, groundBase)
        withTransform({
            translate(left = 0f, top = hazeTop)
            scale(scaleX = 1f, scaleY = hazeH, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = hazeBrush,
                topLeft = Offset(-120f, 0f),
                size = Size(w + 240f, 1f)
            )
        }
    }

    /**
     * Post-road horizon mist veil softening the abrupt termination of the far geometry node (62 segments)
     * into the sky horizon using matching Mie scattering color.
     */
    fun DrawScope.drawHorizonVeil(
        w: Float,
        horizonBaseY: Float,
        h: Float,
        horizonFog: Color,
        sunColor: Color,
        isNight: Boolean
    ) {
        val top = horizonBaseY - h * 0.022f
        val end = horizonBaseY + h * 0.115f
        val veilH = (end - top).coerceAtLeast(24f)
        val veilBrush = veilBrushFor(horizonFog, sunColor, isNight)
        withTransform({
            translate(left = 0f, top = top)
            scale(scaleX = 1f, scaleY = veilH, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = veilBrush,
                topLeft = Offset(-120f, 0f),
                size = Size(w + 240f, 1f)
            )
        }
    }

    /**
     * Perceptually grounded peripheral optic-flow velocity streaks (Pretto & Chatziastros):
     * streams strictly in the outer peripheral visual field (`|cos(ang)| > 0.48`) so the player's
     * foveal road & traffic sightline remains razor clear while boosting high-speed immersion.
     */
    fun DrawScope.drawPeripheralOpticFlow(
        w: Float,
        h: Float,
        horizonBaseY: Float,
        speed: Float,
        isNitro: Boolean,
        timeSec: Float,
        calmMult: Float,
        sunColor: Color
    ) {
        if (speed <= 78f && !isNitro) return
        val intensity = (if (isNitro) 0.92f else ((speed - 78f) / 100f).coerceIn(0f, 0.62f)) * calmMult
        if (intensity <= 0.02f) return

        val cyanStreak = Color(0xFF00F0FF)
        val magentaStreak = Color(0xFFFF2A85)
        val violetStreak = Color(0xFFB56BFF)
        val cx = w * 0.5f
        val cy = horizonBaseY
        val minDim = min(w, h)
        val maxDim = maxOf(w, h)
        val streakCount = if (isNitro) 36 else 22
        val speedNorm = (speed / 135f).coerceIn(0.75f, 2.8f)
        val phaseBase = timeSec * (9.4f * speedNorm)

        for (k in 0 until streakCount) {
            val halfSide = if (k % 2 == 0) 0f else Math.PI.toFloat()
            val slot = (k / 2).toFloat() / (streakCount / 2).toFloat()
            val fanAngle = (slot - 0.5f) * 1.82f
            val ang = halfSide + fanAngle
            val dx = cos(ang)
            val dy = sin(ang)

            val cycle = ((phaseBase + k * 0.37f) % 1.0f)
            val rStart = minDim * (0.31f + cycle * cycle * 0.38f)
            val len = maxDim * (if (isNitro) 0.22f else 0.13f) * (0.55f + cycle * 0.95f)
            val rEnd = (rStart + len).coerceAtMost(maxDim * 0.98f)
            val edgeFade = sin(cycle * Math.PI.toFloat()).coerceIn(0f, 1f)
            val lineColor = when (k % 3) {
                0 -> cyanStreak
                1 -> magentaStreak
                else -> if (isNitro) Color.White else violetStreak
            }

            drawLine(
                color = lineColor.copy(alpha = intensity * edgeFade * (0.42f + (k % 3) * 0.20f)),
                start = Offset(cx + dx * rStart, cy + dy * rStart),
                end = Offset(cx + dx * rEnd, cy + dy * rEnd),
                strokeWidth = (if (isNitro) 3.4f else 1.9f) * (0.65f + cycle * 0.85f),
                cap = StrokeCap.Round
            )
        }
    }
}
