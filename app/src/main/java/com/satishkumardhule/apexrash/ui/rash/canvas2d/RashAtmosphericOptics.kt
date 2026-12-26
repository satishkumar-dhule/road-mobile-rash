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
     * Warm/cool horizon haze tuned to each track's real biome & skybox so the road vanishing
     * point dissolves smoothly into the sky without a cold grey seam across all 56 circuits.
     */
    fun computeHorizonFog(track: RashTrack): Color {
        val mix = when {
            track.index == 0 -> 0.44f
            track.isDesert -> 0.40f
            track.biome.weather == RashWeather.SNOW -> 0.34f
            track.biome.weather == RashWeather.RAIN -> 0.28f
            track.biome.isNight -> 0.24f
            else -> 0.36f
        }
        return lerp(track.biome.fogTint, track.biome.skyHorizon, mix)
    }

    /**
     * Ambient light color filter tinting neutral studio-lit vehicle/bike renders into the
     * active track's real sunlight, snow, monsoon, dust, or night illumination.
     */
    fun computeEnvTint(track: RashTrack): Color = when {
        track.index == 0 -> Color(0xFFFFE6C8) // Golden-hour Manhattan sunset
        track.biome.isNight && track.isUrban -> Color(0xFFBFCDE8) // Cool nocturnal neon city
        track.biome.isNight -> Color(0xFFB6C6DC) // Night highway twilight
        track.biome.weather == RashWeather.SNOW -> Color(0xFFDCEEFF) // Crisp glacial alpine daylight
        track.isDesert -> Color(0xFFFFD8B0) // Desert canyon/dune amber sun
        track.biome.weather == RashWeather.RAIN -> Color(0xFFCADAE8) // Overcast wet rain light
        track.isTropical -> Color(0xFFFFDFC0) // Warm coastal tropical sun
        else -> Color(0xFFFFE4C9) // Crisp sunlit highway
    }

    fun computeHorizonFog(trackIndex: Int, fogTint: Color, skyHorizon: Color): Color = when (trackIndex) {
        0 -> lerp(fogTint, skyHorizon, 0.44f) // Manhattan golden-hour peach-amber haze
        1 -> lerp(fogTint, skyHorizon, 0.36f) // Pacific Coast warm mist
        2 -> lerp(fogTint, skyHorizon, 0.32f) // Alpine crisp pale-cyan snow haze
        3 -> lerp(fogTint, skyHorizon, 0.25f) // Neo-Manhattan cool blue-violet smog
        4 -> lerp(fogTint, skyHorizon, 0.40f) // Red Rock sunlit desert dust haze
        else -> lerp(fogTint, skyHorizon, 0.28f)
    }

    fun computeEnvTint(trackIndex: Int): Color = when (trackIndex) {
        0 -> Color(0xFFFFE6C8) // Golden-hour Manhattan sunset
        1 -> Color(0xFFFFDFC0) // Warm coastal afternoon sun
        2 -> Color(0xFFDCEEFF) // Crisp glacial alpine daylight
        3 -> Color(0xFFBFCDE8) // Cool nocturnal neon city
        4 -> Color(0xFFFFD8B0) // Desert canyon amber sun
        else -> Color(0xFFB6C6DC) // Twilight finals overcast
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
        if (speed <= 115f && !isNitro) return
        val intensity = (if (isNitro) 0.58f else ((speed - 115f) / 110f).coerceIn(0f, 0.34f)) * calmMult
        if (intensity <= 0.02f) return

        val lineColor = if (isNitro) Color(0xFF7BE8FF) else lerp(Color.White, sunColor, 0.22f)
        val cx = w * 0.5f
        val cy = horizonBaseY
        val minDim = min(w, h)
        val maxDim = maxOf(w, h)
        val streakCount = if (isNitro) 24 else 16
        val speedNorm = (speed / 160f).coerceIn(0.6f, 2.2f)
        val phaseBase = timeSec * (7.5f * speedNorm)

        for (k in 0 until streakCount) {
            // Distribute rays strictly in left & right peripheral arcs (avoiding central vertical cone)
            val halfSide = if (k % 2 == 0) 0f else Math.PI.toFloat()
            val slot = (k / 2).toFloat() / (streakCount / 2).toFloat()
            val fanAngle = (slot - 0.5f) * 1.65f // ~±47 deg around horizontal periphery
            val ang = halfSide + fanAngle
            val dx = cos(ang)
            val dy = sin(ang)

            val cycle = ((phaseBase + k * 0.37f) % 1.0f)
            // Accelerating expansion matches perspective optical flow (faster outward)
            val rStart = minDim * (0.36f + cycle * cycle * 0.34f)
            val len = maxDim * (if (isNitro) 0.14f else 0.09f) * (0.55f + cycle * 0.85f)
            val rEnd = (rStart + len).coerceAtMost(maxDim * 0.96f)
            val edgeFade = sin(cycle * Math.PI.toFloat()).coerceIn(0f, 1f)

            drawLine(
                color = lineColor.copy(alpha = intensity * edgeFade * (0.28f + (k % 3) * 0.16f)),
                start = Offset(cx + dx * rStart, cy + dy * rStart),
                end = Offset(cx + dx * rEnd, cy + dy * rEnd),
                strokeWidth = (if (isNitro) 2.2f else 1.25f) * (0.6f + cycle * 0.7f),
                cap = StrokeCap.Round
            )
        }
    }
}
