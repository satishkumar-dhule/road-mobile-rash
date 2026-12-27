package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.satishkumardhule.apexrash.rash.GantrySignStyle
import com.satishkumardhule.apexrash.rash.RashBiome
import com.satishkumardhule.apexrash.rash.RashPropKind
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashWeather
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private object SceneryDrawCache {
    val fallbackPath = Path()
    val lampConeBrush = Brush.verticalGradient(
        listOf(Color(0x2EFFD87A), Color(0x0AFFD87A), Color.Transparent),
        startY = 0f,
        endY = 1f
    )
    val gantryPillarLeftBrush = Brush.horizontalGradient(
        listOf(Color(0xFF14181F), Color(0xFF475263), Color(0xFF1B2029)),
        startX = 0f,
        endX = 1f
    )
    val gantryPillarRightBrush = Brush.horizontalGradient(
        listOf(Color(0xFF1B2029), Color(0xFF475263), Color(0xFF14181F)),
        startX = 0f,
        endX = 1f
    )
    val gantrySignBrush = Brush.verticalGradient(
        listOf(Color(0xFF1D7A52), Color(0xFF0E442D)),
        startY = 0f,
        endY = 1f
    )
    val rainCol0 = Color(0xFFCAE9FF).copy(alpha = 0.24f)
    val rainCol1 = Color(0xFFCAE9FF).copy(alpha = 0.32f)
    val rainCol2 = Color(0xFFCAE9FF).copy(alpha = 0.40f)
    val snowCol = Color(0xFFEAF6FF).copy(alpha = 0.55f)
    val dustCol = Color(0xFFFFCF86).copy(alpha = 0.22f)

    private var lastSunColor: Color = Color.Unspecified
    private var lastSunAlpha: Float = -1f
    private var cachedSunRayBrush: Brush? = null

    fun sunRayBrushFor(sunColor: Color, sunAlpha: Float): Brush {
        val existing = cachedSunRayBrush
        if (existing != null && sunColor == lastSunColor && sunAlpha == lastSunAlpha) return existing
        val b = Brush.verticalGradient(
            listOf(Color.Transparent, sunColor.copy(alpha = sunAlpha)),
            startY = 0f,
            endY = 1f
        )
        lastSunColor = sunColor
        lastSunAlpha = sunAlpha
        cachedSunRayBrush = b
        return b
    }
}

internal fun DrawScope.drawParallaxVista(
    w: Float,
    horizonY: Float,
    skyOffset: Float,
    playerX: Float,
    track: RashTrack,
    biome: RashBiome,
    tempPath: Path
) {
    // Coastal/urban photo skyboxes already contain a real horizon; avoid drawing a second skyline.
    if (track.isUrban && track.biome.hasOceanLeft) return
    val isSnow = biome.weather == RashWeather.SNOW
    val isDesert = track.isDesert
    val isUrban = track.isUrban

    // 1. Natural atmospheric low sun/moon disc with Mie forward haze (biome-keyed)
    val sunX = (w * 0.50f + skyOffset * 26f).coerceIn(w * 0.18f, w * 0.82f)
    val sunR = (w * 0.14f).coerceIn(44f, 128f)
    val sunCy = horizonY - sunR * 0.22f
    val sunCore = when {
        isSnow -> Color(0xFFEAF2FA)
        biome.isNight -> Color(0xFFDCE6F2)
        else -> Color(0xFFFFE6BF)
    }
    val sunHalo = when {
        isSnow -> Color(0xFF9EB5CC)
        biome.isNight -> Color(0xFF6B7F96)
        else -> Color(0xFFD9955A)
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                sunCore.copy(alpha = if (biome.isNight) 0.30f else 0.48f),
                sunHalo.copy(alpha = if (biome.isNight) 0.14f else 0.24f),
                Color.Transparent
            ),
            center = Offset(sunX, sunCy),
            radius = sunR * 1.9f
        ),
        radius = sunR * 1.9f,
        center = Offset(sunX, sunCy)
    )
    drawCircle(
        color = sunCore.copy(alpha = if (biome.isNight) 0.55f else 0.72f),
        radius = sunR * 0.28f,
        center = Offset(sunX, sunCy)
    )

    // Soft atmospheric horizon cloud bank veil
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, sunHalo.copy(alpha = 0.16f), Color.Transparent),
            startY = horizonY - sunR * 0.9f,
            endY = horizonY + 12f
        ),
        topLeft = Offset(0f, horizonY - sunR * 0.9f),
        size = Size(w, sunR * 0.9f + 12f)
    )

    // 2. Far parallax mountain / mesa / skyline silhouette (0.16x curve scroll)
    val farShift = (skyOffset * 38f) - playerX * 12f
    val step = w / 8f
    val farShiftMod = farShift % step
    val farShiftIdx = (farShift / step).toInt()
    tempPath.reset()
    tempPath.moveTo(-120f, horizonY + 8f)
    for (i in -2..11) {
        val px = i * step + farShiftMod
        val idx = ((i - farShiftIdx) % 12 + 12) % 12
        val peakH = when {
            isDesert -> w * (0.055f + (if (idx % 3 == 0) 0.085f else 0.03f))
            isSnow -> w * (0.065f + (idx % 4) * 0.045f)
            else -> w * (0.050f + ((idx * 7) % 5) * 0.030f)
        }
        if (isDesert) {
            tempPath.lineTo(px - step * 0.35f, horizonY - peakH)
            tempPath.lineTo(px + step * 0.35f, horizonY - peakH)
        } else if (isUrban) {
            tempPath.lineTo(px, horizonY - peakH)
            tempPath.lineTo(px + step * 0.62f, horizonY - peakH)
            tempPath.lineTo(px + step * 0.62f, horizonY - 4f)
        } else {
            tempPath.lineTo(px, horizonY - peakH)
        }
    }
    tempPath.lineTo(w + 120f, horizonY + 8f)
    tempPath.close()
    val farRidgeCol = when {
        isSnow -> Color(0xFF283444)
        isDesert -> Color(0xFF332924)
        biome.isNight -> Color(0xFF141A22)
        else -> Color(0xFF26303B)
    }
    drawPath(tempPath, color = farRidgeCol.copy(alpha = 0.88f))

    // 3. Natural snow caps on alpine peaks
    if (isSnow) {
        val snowCol = Color(0xFFDCE6F0).copy(alpha = 0.42f)
        for (i in -1..10) {
            val px = i * step + farShiftMod
            val idx = ((i - farShiftIdx) % 12 + 12) % 12
            val peakH = w * (0.065f + (idx % 4) * 0.045f)
            if (peakH > w * 0.11f) {
                tempPath.reset()
                tempPath.moveTo(px, horizonY - peakH)
                tempPath.lineTo(px - step * 0.22f, horizonY - peakH * 0.68f)
                tempPath.lineTo(px + step * 0.22f, horizonY - peakH * 0.68f)
                tempPath.close()
                drawPath(tempPath, snowCol)
            }
        }
    }

    // 4. Mid-ground foothills / urban skyline silhouette with subtle warm tungsten & cool office lights
    val nearShift = (skyOffset * 76f) - playerX * 22f
    val nearStep = w / 6f
    val nearShiftMod = nearShift % nearStep
    val nearShiftIdx = (nearShift / nearStep).toInt()
    tempPath.reset()
    tempPath.moveTo(-140f, horizonY + 12f)
    for (i in -2..9) {
        val px = i * nearStep + nearShiftMod
        val idx = ((i - nearShiftIdx) % 10 + 10) % 10
        val ridgeH = w * (0.028f + ((idx * 3) % 4) * 0.024f)
        if (isUrban) {
            tempPath.lineTo(px, horizonY - ridgeH)
            tempPath.lineTo(px + nearStep * 0.48f, horizonY - ridgeH)
            tempPath.lineTo(px + nearStep * 0.48f, horizonY - ridgeH * 0.45f)
        } else {
            tempPath.lineTo(px, horizonY - ridgeH)
        }
    }
    tempPath.lineTo(w + 140f, horizonY + 12f)
    tempPath.close()
    val nearRidgeCol = when {
        isSnow -> Color(0xFF1A222C)
        isDesert -> Color(0xFF211B18)
        else -> Color(0xFF10141A)
    }
    drawPath(tempPath, color = nearRidgeCol.copy(alpha = 0.94f))

    if (isUrban) {
        val winSize = Size(4.5f, 2.5f)
        for (i in -1..8) {
            val px = i * nearStep + nearShiftMod
            val idx = ((i - nearShiftIdx) % 10 + 10) % 10
            val ridgeH = w * (0.028f + ((idx * 3) % 4) * 0.024f)
            val winCol = when (idx % 3) {
                0 -> Color(0xFFFFD8A6)
                1 -> Color(0xFFD5E1EE)
                else -> Color(0xFFFFCA80)
            }
            if (idx % 2 == 0) {
                for (wy in 0..2) {
                    drawRect(
                        winCol.copy(alpha = if (biome.isNight) 0.42f else 0.20f),
                        Offset(px + 8f + wy * 11f, horizonY - ridgeH + 6f + wy * 7f),
                        winSize
                    )
                }
            }
        }
    }
}

internal fun DrawScope.drawWeatherParticles(
    w: Float,
    h: Float,
    weather: RashWeather,
    speed: Float,
    lean: Float,
    timeSec: Float,
    inTunnel: Boolean,
    qualityScale: Float = 1.0f
) {
    if (weather == RashWeather.CLEAR || inTunnel) return
    val speedFactor = (speed / 130f).coerceIn(0.45f, 1.9f)
    val qScale = qualityScale.coerceIn(0.45f, 1.0f)
    when (weather) {
        RashWeather.RAIN -> {
            // Dual-plane parallax rainfall: fine distant sheet + fast wind-sheared foreground streaks
            val count = (52 * qScale).toInt().coerceAtLeast(18)
            val dx = lean * -12f - 5f
            val windX = timeSec * (120f - lean * 260f)
            val fallY = timeSec * (980f * speedFactor)
            for (i in 0 until count) {
                val depthTier = i % 3 // 0 = far, 1 = mid, 2 = near
                val layerMult = 0.68f + depthTier * 0.34f
                val seed = i * 73.13f
                val fx = ((seed * 19.7f + windX * layerMult) % w + w) % w
                val fy = ((seed * 31.3f + fallY * layerMult) % h + h) % h
                val len = (14f + depthTier * 11f + (i % 4) * 4f) * (0.85f + speedFactor * 0.25f)
                val col = when (depthTier) {
                    0 -> SceneryDrawCache.rainCol0
                    1 -> SceneryDrawCache.rainCol1
                    else -> SceneryDrawCache.rainCol2
                }
                drawLine(
                    color = col,
                    start = Offset(fx, fy),
                    end = Offset(fx + dx * layerMult, fy + len),
                    strokeWidth = 1.05f + depthTier * 0.55f,
                    cap = StrokeCap.Round
                )
            }
        }
        RashWeather.SNOW -> {
            val count = (40 * qScale).toInt().coerceAtLeast(16)
            val windShift = lean * timeSec * 44f
            for (i in 0 until count) {
                val depthTier = i % 3
                val layerMult = 0.62f + depthTier * 0.38f
                val seed = i * 51.7f
                val fx = ((seed * 23.1f + sin(timeSec * (1.1f + depthTier * 0.3f) + i) * (24f + depthTier * 12f) - windShift * layerMult) % w + w) % w
                val fy = ((seed * 17.9f + timeSec * (145f + depthTier * 58f) * speedFactor) % h + h) % h
                val r = 1.4f + depthTier * 1.25f + (i % 2) * 0.6f
                drawCircle(SceneryDrawCache.snowCol.copy(alpha = 0.30f + depthTier * 0.16f), r, Offset(fx, fy))
            }
        }
        RashWeather.DUST -> {
            val count = (26 * qScale).toInt().coerceAtLeast(10)
            val bandH = h * 0.50f
            for (i in 0 until count) {
                val depthTier = i % 3
                val seed = i * 41.3f
                val fx = ((seed * 27.3f + timeSec * (210f + depthTier * 95f) * speedFactor) % w + w) % w
                val fy = h * 0.40f + (((seed * 13.7f + sin(timeSec + i) * 20f) % bandH) + bandH) % bandH
                val r = 2.0f + depthTier * 2.1f
                drawCircle(SceneryDrawCache.dustCol.copy(alpha = 0.12f + depthTier * 0.06f), r, Offset(fx, fy))
            }
        }
        RashWeather.CLEAR -> Unit
    }
}

internal fun DrawScope.drawCornerChevron(
    roadCenterX: Float,
    screenY: Float,
    ppm: Float,
    side: Int,
    tempPath: Path? = null,
    accent: Color = Color(0xFFFFD60A)
) {
    if (ppm < 1.2f) return
    val baseX = roadCenterX + side * 9.0f * ppm
    val postH = 1.65f * ppm
    val boardW = 1.25f * ppm
    val boardH = 0.95f * ppm
    val by = screenY - postH
    drawLine(Color(0xFF424A56), Offset(baseX, screenY), Offset(baseX, by), (0.14f * ppm).coerceAtLeast(1f))
    drawRoundRect(
        Color(0xFF14181F),
        Offset(baseX - boardW * 0.5f, by - boardH),
        Size(boardW, boardH),
        CornerRadius(0.08f * ppm, 0.08f * ppm)
    )
    // Bright reflective yellow chevron arrow pointing INTO the curve (-side)
    val dir = -side.toFloat()
    val midY = by - boardH * 0.5f
    val arrow = tempPath ?: SceneryDrawCache.fallbackPath
    arrow.reset()
    arrow.moveTo(baseX - dir * boardW * 0.28f, by - boardH * 0.85f)
    arrow.lineTo(baseX + dir * boardW * 0.16f, by - boardH * 0.85f)
    arrow.lineTo(baseX + dir * boardW * 0.36f, midY)
    arrow.lineTo(baseX + dir * boardW * 0.16f, by - boardH * 0.15f)
    arrow.lineTo(baseX - dir * boardW * 0.28f, by - boardH * 0.15f)
    arrow.lineTo(baseX - dir * boardW * 0.04f, midY)
    arrow.close()
    drawPath(arrow, accent)
}

internal fun DrawScope.drawRoadsidePropMetric(
    roadCenterX: Float,
    screenY: Float,
    ppmBase: Float,
    side: Int,
    kind: RashPropKind,
    propScale: Float,
    bbColor: Color,
    isNight: Boolean,
    segIndex: Int = 0,
    rallyPoster: ImageBitmap? = null,
    highwayPoster: ImageBitmap? = null,
    tempPath: Path? = null,
    fogColor: Color = Color(0xFF5D6A80),
    fogAlpha: Float = 0f,
    allowIndianPosters: Boolean = false,
    worldRegion: String = "USA"
) {
    val ppm = ppmBase * propScale
    if (ppm < 0.7f) return
    val offsetM = when (kind) {
        RashPropKind.BILLBOARD -> 13.6f
        RashPropKind.BUTTE -> 22.0f
        RashPropKind.GRANDSTAND -> 16.5f
        RashPropKind.BRIDGE_TOWER -> 9.8f
        else -> 10.6f
    }
    val baseX = roadCenterX + side * offsetM * ppmBase
    val baseY = screenY
    val fog = fogAlpha.coerceIn(0f, 0.78f)
    fun mixFog(c: Color): Color = if (fog > 0.01f) androidx.compose.ui.graphics.lerp(c, fogColor, fog) else c
    val shadowAlpha = (0.48f * (1f - fog * 0.72f)).coerceIn(0f, 0.48f)

    // Soft grounded ambient-occlusion cast shadow for grounded roadside props
    if (kind != RashPropKind.TUNNEL_ARCH && kind != RashPropKind.BRIDGE_TOWER && shadowAlpha > 0.06f && ppm > 1.4f) {
        val shW = when (kind) {
            RashPropKind.BILLBOARD -> 6.8f * ppmBase
            RashPropKind.GRANDSTAND -> 11.2f * ppmBase
            RashPropKind.BUTTE -> 19.0f * ppm
            RashPropKind.LAMP -> 2.0f * ppm
            else -> 4.2f * ppm
        }
        val shH = (shW * 0.16f).coerceIn(2f, 20f)
        drawOval(
            color = Color.Black.copy(alpha = shadowAlpha * 0.72f),
            topLeft = Offset(baseX - shW * 0.54f, baseY - shH * 0.35f),
            size = Size(shW * 1.08f, shH)
        )
    }

    when (kind) {
        RashPropKind.PALM -> {
            val trunkH = MetricDims.PALM_H * ppm
            val lean = side * 1.55f * ppm
            val topX = baseX + lean
            val topY = baseY - trunkH
            val path = tempPath ?: SceneryDrawCache.fallbackPath
            // Curved tapered bark trunk (shadow edge + sunlit side)
            val trunkDark = mixFog(if (isNight) Color(0xFF1F1814) else Color(0xFF473120))
            val trunkLit = mixFog(if (isNight) Color(0xFF33261F) else Color(0xFF7D583B))
            path.reset()
            path.moveTo(baseX - 0.36f * ppm, baseY)
            path.quadraticTo(baseX + lean * 0.35f - 0.24f * ppm, baseY - trunkH * 0.55f, topX - 0.16f * ppm, topY)
            path.lineTo(topX + 0.16f * ppm, topY)
            path.quadraticTo(baseX + lean * 0.35f + 0.24f * ppm, baseY - trunkH * 0.55f, baseX + 0.36f * ppm, baseY)
            path.close()
            drawPath(path, trunkDark)
            drawLine(trunkLit, Offset(baseX + 0.14f * ppm, baseY), Offset(topX + 0.08f * ppm, topY), (0.16f * ppm).coerceAtLeast(1f), cap = StrokeCap.Round)

            // 9 layered arching palm fronds (dark drooping under-fronds + sunlit top canopy)
            val frondDark = mixFog(if (isNight) Color(0xFF0E2118) else Color(0xFF1B4528))
            val frondLit = mixFog(if (isNight) Color(0xFF193627) else Color(0xFF387542))
            for (k in 0..8) {
                val a = k * (2.0 * Math.PI / 9.0) + (segIndex % 3) * 0.25
                val cosA = cos(a).toFloat()
                val sinA = sin(a).toFloat()
                val reach = (3.0f + (k % 2) * 0.7f) * ppm
                val ex = topX + cosA * reach
                val ey = topY + sinA * (1.25f * ppm) + 1.45f * ppm
                val ctrlX = topX + cosA * (reach * 0.52f)
                val ctrlY = topY - 1.35f * ppm + sinA * (0.45f * ppm)
                path.reset()
                path.moveTo(topX, topY)
                path.quadraticTo(ctrlX, ctrlY, ex, ey)
                path.quadraticTo(ctrlX, ctrlY + 0.65f * ppm, topX, topY + 0.18f * ppm)
                path.close()
                drawPath(path, if (k % 2 == 0) frondLit else frondDark)
            }
        }
        RashPropKind.PINE -> {
            val totalH = MetricDims.PINE_H * ppm
            drawRect(
                mixFog(if (isNight) Color(0xFF1B1410) else Color(0xFF3E291A)),
                Offset(baseX - 0.34f * ppm, baseY - totalH * 0.18f),
                Size(0.68f * ppm, totalH * 0.18f)
            )
            val tri = tempPath ?: SceneryDrawCache.fallbackPath
            val deepNeedle = mixFog(if (isNight) Color(0xFF0E1D18) else Color(0xFF143124))
            val litNeedle = mixFog(if (isNight) Color(0xFF1A332A) else Color(0xFF28593F))
            val snowRim = mixFog(Color(0xFFD6E8F2))
            for (tier in 0..3) {
                val ty = baseY - totalH * (0.14f + tier * 0.20f)
                val tw = (3.15f - tier * 0.62f) * ppm
                val th = totalH * (0.36f - tier * 0.02f)
                // Full shadow bough silhouette
                tri.reset()
                tri.moveTo(baseX, ty - th)
                tri.lineTo(baseX - tw, ty + th * 0.08f)
                tri.lineTo(baseX - tw * 0.35f, ty)
                tri.lineTo(baseX, ty + th * 0.06f)
                tri.lineTo(baseX + tw * 0.35f, ty)
                tri.lineTo(baseX + tw, ty + th * 0.08f)
                tri.close()
                drawPath(tri, deepNeedle)
                // Sunlit side half-crown
                tri.reset()
                tri.moveTo(baseX, ty - th)
                tri.lineTo(baseX, ty + th * 0.06f)
                tri.lineTo(baseX + tw * 0.35f, ty)
                tri.lineTo(baseX + tw, ty + th * 0.08f)
                tri.close()
                drawPath(tri, litNeedle)
                // Subtle frost/highlight lip on upper branches
                if (tier >= 2 && ppm > 2.2f) {
                    drawLine(
                        snowRim.copy(alpha = 0.24f),
                        Offset(baseX, ty - th),
                        Offset(baseX + tw * 0.65f, ty - th * 0.25f),
                        strokeWidth = (0.18f * ppm).coerceAtLeast(1f),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        RashPropKind.CACTUS -> {
            val h = MetricDims.CACTUS_H * ppm
            val darkG = mixFog(if (isNight) Color(0xFF1A2D1E) else Color(0xFF2D5432))
            val litG = mixFog(if (isNight) Color(0xFF26402B) else Color(0xFF4E7D4A))
            val sw = (0.58f * ppm).coerceAtLeast(1.4f)
            val aw = (0.40f * ppm).coerceAtLeast(1.1f)
            // Main ribbed saguaro stem
            drawLine(darkG, Offset(baseX, baseY), Offset(baseX, baseY - h), sw, cap = StrokeCap.Round)
            drawLine(litG, Offset(baseX + sw * 0.18f, baseY), Offset(baseX + sw * 0.18f, baseY - h * 0.96f), sw * 0.36f, cap = StrokeCap.Round)
            // Left and right asymmetrical curved arms
            val armSide = if (segIndex % 2 == 0) 1f else -1f
            drawLine(darkG, Offset(baseX, baseY - h * 0.48f), Offset(baseX + armSide * 0.95f * ppm, baseY - h * 0.56f), aw, cap = StrokeCap.Round)
            drawLine(darkG, Offset(baseX + armSide * 0.95f * ppm, baseY - h * 0.56f), Offset(baseX + armSide * 0.95f * ppm, baseY - h * 0.86f), aw, cap = StrokeCap.Round)
            drawLine(darkG, Offset(baseX, baseY - h * 0.34f), Offset(baseX - armSide * 0.78f * ppm, baseY - h * 0.40f), aw * 0.88f, cap = StrokeCap.Round)
            drawLine(darkG, Offset(baseX - armSide * 0.78f * ppm, baseY - h * 0.40f), Offset(baseX - armSide * 0.78f * ppm, baseY - h * 0.64f), aw * 0.88f, cap = StrokeCap.Round)
        }
        RashPropKind.ACACIA,
        RashPropKind.EUCALYPTUS,
        RashPropKind.BAMBOO,
        RashPropKind.OLIVE_CYPRESS,
        RashPropKind.SALTBUSH,
        RashPropKind.KARST,
        RashPropKind.BASALT -> {
            val path = tempPath ?: SceneryDrawCache.fallbackPath
            when (kind) {
                RashPropKind.ACACIA -> {
                    val h = 9.2f * ppm
                    val trunk = mixFog(Color(0xFF6D4528))
                    val leaves = mixFog(Color(0xFF526B32))
                    drawLine(trunk, Offset(baseX, baseY), Offset(baseX - side * 0.35f * ppm, baseY - h), (0.42f * ppm).coerceAtLeast(1f))
                    drawLine(trunk, Offset(baseX - side * 0.15f * ppm, baseY - h * 0.55f), Offset(baseX - side * 1.25f * ppm, baseY - h * 0.82f), (0.22f * ppm).coerceAtLeast(1f))
                    drawLine(trunk, Offset(baseX - side * 0.18f * ppm, baseY - h * 0.72f), Offset(baseX + side * 1.0f * ppm, baseY - h * 0.92f), (0.20f * ppm).coerceAtLeast(1f))
                    drawOval(leaves, Offset(baseX - 3.0f * ppm, baseY - h - 1.2f * ppm), Size(6.0f * ppm, 2.5f * ppm))
                    drawOval(leaves.copy(alpha = 0.88f), Offset(baseX - 2.3f * ppm, baseY - h * 0.88f), Size(4.8f * ppm, 2.0f * ppm))
                }
                RashPropKind.EUCALYPTUS -> {
                    val h = 12.8f * ppm
                    drawLine(mixFog(Color(0xFF8A806C)), Offset(baseX, baseY), Offset(baseX + side * 0.25f * ppm, baseY - h), (0.52f * ppm).coerceAtLeast(1f))
                    val leaf = mixFog(if (isNight) Color(0xFF31554B) else Color(0xFF668477))
                    for (tier in 0..4) {
                        val y = baseY - h * (0.38f + tier * 0.13f)
                        val spread = (1.0f + tier * 0.22f) * ppm
                        drawOval(leaf, Offset(baseX - spread * 1.6f, y - 0.75f * ppm), Size(spread * 1.5f, 1.45f * ppm))
                        drawOval(leaf.copy(alpha = 0.86f), Offset(baseX + spread * 0.15f, y - 0.55f * ppm), Size(spread * 1.45f, 1.2f * ppm))
                    }
                }
                RashPropKind.BAMBOO -> {
                    val stalk = mixFog(Color(0xFF557A3A))
                    for (stalkIdx in -2..2) {
                        val x = baseX + stalkIdx * 0.68f * ppm
                        val h = (8.0f + (stalkIdx + 2) % 3 * 1.2f) * ppm
                        drawLine(stalk, Offset(x, baseY), Offset(x + side * 0.12f * ppm, baseY - h), (0.26f * ppm).coerceAtLeast(1f))
                        for (joint in 1..3) {
                            val y = baseY - h * joint / 4f
                            drawLine(mixFog(Color(0xFFB9C77A)), Offset(x - 0.20f * ppm, y), Offset(x + 0.20f * ppm, y), (0.10f * ppm).coerceAtLeast(1f))
                        }
                    }
                    drawLine(mixFog(Color(0xFF819B45)), Offset(baseX, baseY - 7.0f * ppm), Offset(baseX - side * 1.25f * ppm, baseY - 8.4f * ppm), (0.16f * ppm).coerceAtLeast(1f))
                    drawLine(mixFog(Color(0xFF819B45)), Offset(baseX, baseY - 7.5f * ppm), Offset(baseX + side * 1.35f * ppm, baseY - 8.6f * ppm), (0.16f * ppm).coerceAtLeast(1f))
                }
                RashPropKind.OLIVE_CYPRESS -> {
                    val h = 13.2f * ppm
                    path.reset()
                    path.moveTo(baseX, baseY - h)
                    path.lineTo(baseX - 1.65f * ppm, baseY - h * 0.70f)
                    path.lineTo(baseX - 1.05f * ppm, baseY - h * 0.68f)
                    path.lineTo(baseX - 2.0f * ppm, baseY - h * 0.38f)
                    path.lineTo(baseX - 1.15f * ppm, baseY - h * 0.40f)
                    path.lineTo(baseX - 2.4f * ppm, baseY)
                    path.lineTo(baseX + 2.4f * ppm, baseY)
                    path.lineTo(baseX + 1.15f * ppm, baseY - h * 0.40f)
                    path.lineTo(baseX + 2.0f * ppm, baseY - h * 0.38f)
                    path.lineTo(baseX + 1.05f * ppm, baseY - h * 0.68f)
                    path.lineTo(baseX + 1.65f * ppm, baseY - h * 0.70f)
                    path.close()
                    drawPath(path, mixFog(if (isNight) Color(0xFF17382C) else Color(0xFF315D3E)))
                }
                RashPropKind.SALTBUSH -> {
                    val stem = mixFog(Color(0xFF756348))
                    val leaf = mixFog(if (isNight) Color(0xFF62654A) else Color(0xFF9A9A68))
                    for (branch in -2..2) {
                        val x = baseX + branch * 0.52f * ppm
                        val h = (2.2f + (2 - kotlin.math.abs(branch)) * 0.55f) * ppm
                        drawLine(stem, Offset(baseX, baseY), Offset(x, baseY - h), (0.14f * ppm).coerceAtLeast(1f))
                        drawCircle(leaf, (0.58f * ppm).coerceAtLeast(1f), Offset(x, baseY - h))
                    }
                }
                RashPropKind.KARST, RashPropKind.BASALT -> {
                    val rh = (if (kind == RashPropKind.KARST) 6.8f else 5.2f) * ppm
                    val rw = rh * (if (kind == RashPropKind.KARST) 0.88f else 1.45f)
                    path.reset()
                    path.moveTo(baseX - rw * 0.52f, baseY)
                    path.lineTo(baseX - rw * 0.28f, baseY - rh * 0.66f)
                    path.lineTo(baseX - rw * 0.04f, baseY - rh)
                    path.lineTo(baseX + rw * 0.16f, baseY - rh * 0.54f)
                    path.lineTo(baseX + rw * 0.43f, baseY - rh * 0.84f)
                    path.lineTo(baseX + rw * 0.55f, baseY)
                    path.close()
                    val rock = if (kind == RashPropKind.KARST) Color(0xFF9A8770) else Color(0xFF454C55)
                    drawPath(path, mixFog(rock))
                    drawLine(mixFog(if (kind == RashPropKind.KARST) Color(0xFFD0B99A) else Color(0xFF7B8794)), Offset(baseX - rw * 0.04f, baseY - rh), Offset(baseX + rw * 0.16f, baseY - rh * 0.54f), (0.15f * ppm).coerceAtLeast(1f))
                }
                else -> Unit
            }
        }
        RashPropKind.ROCK -> {
            val rh = MetricDims.ROCK_H * ppm
            val rw = rh * 1.65f
            val p = tempPath ?: SceneryDrawCache.fallbackPath
            // Multi-faceted angular boulder silhouette
            p.reset()
            p.moveTo(baseX - rw * 0.52f, baseY)
            p.lineTo(baseX - rw * 0.44f, baseY - rh * 0.64f)
            p.lineTo(baseX - rw * 0.08f, baseY - rh)
            p.lineTo(baseX + rw * 0.36f, baseY - rh * 0.76f)
            p.lineTo(baseX + rw * 0.52f, baseY)
            p.close()
            drawPath(p, mixFog(Color(0xFF4A2B20)))
            // Sunlit upper facet
            p.reset()
            p.moveTo(baseX - rw * 0.08f, baseY - rh)
            p.lineTo(baseX + rw * 0.36f, baseY - rh * 0.76f)
            p.lineTo(baseX + rw * 0.14f, baseY - rh * 0.36f)
            p.lineTo(baseX - rw * 0.24f, baseY - rh * 0.45f)
            p.close()
            drawPath(p, mixFog(Color(0xFF8C5338)))
        }
        RashPropKind.BUTTE -> {
            val bh = 18.5f * ppm
            val bw = 17.5f * ppm
            val p = tempPath ?: SceneryDrawCache.fallbackPath
            p.reset()
            p.moveTo(baseX - bw * 0.58f, baseY)
            p.lineTo(baseX - bw * 0.40f, baseY - bh * 0.68f)
            p.lineTo(baseX - bw * 0.30f, baseY - bh)
            p.lineTo(baseX + bw * 0.28f, baseY - bh)
            p.lineTo(baseX + bw * 0.38f, baseY - bh * 0.65f)
            p.lineTo(baseX + bw * 0.56f, baseY)
            p.close()
            drawPath(
                p,
                Brush.verticalGradient(
                    listOf(mixFog(Color(0xFFE07A47)), mixFog(Color(0xFF9C4026)), mixFog(Color(0xFF522017))),
                    baseY - bh,
                    baseY
                )
            )
            // Deep shadow cliff flank for true 3D mesa volume
            p.reset()
            p.moveTo(baseX - bw * 0.58f, baseY)
            p.lineTo(baseX - bw * 0.40f, baseY - bh * 0.68f)
            p.lineTo(baseX - bw * 0.30f, baseY - bh)
            p.lineTo(baseX - bw * 0.04f, baseY - bh)
            p.lineTo(baseX - bw * 0.14f, baseY - bh * 0.42f)
            p.lineTo(baseX - bw * 0.02f, baseY)
            p.close()
            drawPath(p, mixFog(Color(0xFF3E1812)).copy(alpha = 0.52f))
            // Crisp sandstone horizontal strata bands
            drawLine(mixFog(Color(0xFF702818)).copy(alpha = 0.58f), Offset(baseX - bw * 0.40f, baseY - bh * 0.52f), Offset(baseX + bw * 0.40f, baseY - bh * 0.52f), (0.55f * ppm).coerceAtLeast(1f))
            drawLine(mixFog(Color(0xFFF5A96A)).copy(alpha = 0.42f), Offset(baseX - bw * 0.30f, baseY - bh * 0.80f), Offset(baseX + bw * 0.30f, baseY - bh * 0.80f), (0.42f * ppm).coerceAtLeast(1f))
        }
        RashPropKind.LAMP -> {
            val h = MetricDims.LAMP_H * ppm
            drawLine(mixFog(Color(0xFF3C4654)), Offset(baseX, baseY), Offset(baseX, baseY - h), strokeWidth = (0.30f * ppm).coerceAtLeast(1f))
            val armEnd = Offset(baseX - side * 2.1f * ppm, baseY - h)
            drawLine(mixFog(Color(0xFF6B7787)), Offset(baseX, baseY - h), armEnd, strokeWidth = (0.22f * ppm).coerceAtLeast(1f))
            val bulbColor = if (isNight) Color(0xFFFFD87A) else Color(0xFFFFEAB0)
            if (isNight && ppm > 2.0f) {
                val cone = tempPath ?: SceneryDrawCache.fallbackPath
                val coneH = (baseY - armEnd.y).coerceAtLeast(1f)
                cone.reset()
                cone.moveTo(armEnd.x - 0.30f * ppm, 0f)
                cone.lineTo(armEnd.x + 0.30f * ppm, 0f)
                cone.lineTo(armEnd.x + 3.4f * ppm, 1f)
                cone.lineTo(armEnd.x - 3.4f * ppm, 1f)
                cone.close()
                withTransform({
                    translate(left = 0f, top = armEnd.y)
                    scale(scaleX = 1f, scaleY = coneH, pivot = Offset.Zero)
                }) {
                    drawPath(cone, SceneryDrawCache.lampConeBrush)
                }
            }
            val glowBase = (if (isNight) 0.26f else 0.11f) * (1f - fog * 0.65f)
            drawCircle(bulbColor.copy(alpha = glowBase * 0.42f), 2.4f * ppm, armEnd)
            drawCircle(bulbColor.copy(alpha = glowBase), 1.05f * ppm, armEnd)
            drawCircle(Color(0xFFFFF9E8).copy(alpha = 1f - fog * 0.5f), (0.28f * ppm).coerceAtLeast(1.1f), armEnd)
        }
        RashPropKind.BILLBOARD -> {
            val bw = MetricDims.BILLBOARD_W * ppmBase * 1.25f
            val bh = MetricDims.BILLBOARD_H * ppmBase * 1.25f
            val elev = MetricDims.BILLBOARD_ELEV * ppmBase
            val pylonCol = mixFog(Color(0xFF343D4B))
            drawLine(pylonCol, Offset(baseX - bw * 0.3f, baseY), Offset(baseX - bw * 0.3f, baseY - elev), (0.38f * ppmBase).coerceAtLeast(1f))
            drawLine(pylonCol, Offset(baseX + bw * 0.3f, baseY), Offset(baseX + bw * 0.3f, baseY - elev), (0.38f * ppmBase).coerceAtLeast(1f))
            val bx = baseX - bw * 0.5f
            val byTop = baseY - elev - bh
            drawRoundRect(mixFog(Color(0xFF14181F)), Offset(bx - 0.18f * ppmBase, byTop - 0.18f * ppmBase), Size(bw + 0.36f * ppmBase, bh + 0.36f * ppmBase), CornerRadius(0.22f * ppmBase, 0.22f * ppmBase))
            if (allowIndianPosters && worldRegion == "INDIA") {
                val poster = if ((segIndex / 2) % 2 == 0) rallyPoster else highwayPoster
                if (poster != null && bw >= 6f && bh >= 4f) {
                    drawImage(
                        image = poster,
                        dstOffset = IntOffset(bx.toInt(), byTop.toInt()),
                        dstSize = IntSize(bw.toInt().coerceAtLeast(1), bh.toInt().coerceAtLeast(1))
                    )
                } else {
                    drawRect(mixFog(bbColor), Offset(bx, byTop), Size(bw, bh))
                    drawRect(Color.White.copy(alpha = 0.78f * (1f - fog)), Offset(bx + bw * 0.08f, byTop + bh * 0.62f), Size(bw * 0.60f, bh * 0.16f))
                }
            } else {
                val (bgCol, accentCol, labelAlpha) = when (worldRegion.uppercase()) {
                    "EUROPE" -> Triple(Color(0xFF1A2238), Color(0xFF2563EB), 0.90f)
                    "ASIA" -> Triple(Color(0xFF1C1322), Color(0xFFE63946), 0.88f)
                    "S.AMER" -> Triple(Color(0xFF1E2A14), Color(0xFF16A34A), 0.86f)
                    "AFRICA" -> Triple(Color(0xFF261C10), Color(0xFFF59E0B), 0.88f)
                    "OCEANIA" -> Triple(Color(0xFF0E2130), Color(0xFF06B6D4), 0.86f)
                    else -> Triple(Color(0xFF171C26), Color(0xFF60A5FA), 0.84f)
                }
                drawRect(mixFog(bgCol), Offset(bx, byTop), Size(bw, bh))
                drawRect(mixFog(accentCol).copy(alpha = 0.86f * (1f - fog)), Offset(bx, byTop), Size(bw, bh * 0.30f))
                drawRect(Color.White.copy(alpha = labelAlpha * (1f - fog)), Offset(bx + bw * 0.08f, byTop + bh * 0.42f), Size(bw * 0.65f, bh * 0.14f))
                drawRect(Color.White.copy(alpha = labelAlpha * 0.46f * (1f - fog)), Offset(bx + bw * 0.08f, byTop + bh * 0.62f), Size(bw * 0.44f, bh * 0.09f))
                drawCircle(mixFog(accentCol).copy(alpha = 0.72f * (1f - fog)), bh * 0.22f, Offset(bx + bw * 0.84f, byTop + bh * 0.55f))
            }
            if (fog > 0.04f) {
                drawRect(fogColor.copy(alpha = fog * 0.85f), Offset(bx, byTop), Size(bw, bh))
            }
            val bulbA = (if (isNight) 0.72f else 0.28f) * (1f - fog * 0.65f)
            drawCircle(Color(0xFFFFF4C7).copy(alpha = bulbA), (0.38f * ppmBase).coerceAtLeast(1.2f), Offset(baseX - bw * 0.25f, byTop - 0.25f * ppmBase))
            drawCircle(Color(0xFFFFF4C7).copy(alpha = bulbA), (0.38f * ppmBase).coerceAtLeast(1.2f), Offset(baseX + bw * 0.25f, byTop - 0.25f * ppmBase))
        }
        RashPropKind.GRANDSTAND -> {
            val sw = 10.5f * ppmBase
            val sh = 6.2f * ppmBase
            // Ground shadow beneath spectator deck
            drawOval(Color(0x55000000), Offset(baseX - sw * 0.56f, baseY - 0.35f * ppmBase), Size(sw * 1.12f, 0.7f * ppmBase))
            // Shaded concrete bleacher block + cantilevered awning roof
            drawRect(
                Brush.verticalGradient(listOf(mixFog(Color(0xFF2B3340)), mixFog(Color(0xFF141820))), baseY - sh, baseY),
                Offset(baseX - sw * 0.5f, baseY - sh),
                Size(sw, sh)
            )
            // Tiered seating rows with subtle spectator color dots
            val rowCol = mixFog(Color(0xFF475366))
            val rowStroke = (0.26f * ppmBase).coerceAtLeast(1f)
            for (r in 0..3) {
                val ry = baseY - sh * (0.20f + r * 0.19f)
                drawLine(rowCol, Offset(baseX - sw * 0.46f, ry), Offset(baseX + sw * 0.46f, ry), rowStroke)
            }
            // Angled steel canopy roof + truss support struts
            val roofCol = mixFog(Color(0xFFDCE4EF))
            drawRect(mixFog(Color(0xFF11151C)), Offset(baseX - sw * 0.56f, baseY - sh * 1.15f), Size(sw * 1.12f, sh * 0.24f))
            drawRect(roofCol, Offset(baseX - sw * 0.56f, baseY - sh * 1.18f), Size(sw * 1.12f, sh * 0.10f))
            val trussStroke = (0.14f * ppmBase).coerceAtLeast(1f)
            val trussCol = mixFog(Color(0xFF5D6A7D))
            drawLine(trussCol, Offset(baseX - sw * 0.44f, baseY - sh * 0.92f), Offset(baseX - sw * 0.36f, baseY - sh), trussStroke)
            drawLine(trussCol, Offset(baseX + sw * 0.44f, baseY - sh * 0.92f), Offset(baseX + sw * 0.36f, baseY - sh), trussStroke)
            // Floodlight towers
            val floodGlowCol = Color(0xFFFFF4C7).copy(alpha = 0.38f * (1f - fog * 0.6f))
            val floodCoreCol = Color(0xFFFFF4C7).copy(alpha = 1f - fog * 0.6f)
            val floodGlowR = (1.10f * ppmBase).coerceAtLeast(2.2f)
            val floodCoreR = (0.45f * ppmBase).coerceAtLeast(1.5f)
            for (fs in -1..1 step 2) {
                val lx = fs * sw * 0.40f
                val center = Offset(baseX + lx, baseY - sh * 1.26f)
                drawCircle(floodGlowCol, floodGlowR, center)
                drawCircle(floodCoreCol, floodCoreR, center)
            }
        }
        RashPropKind.TUNNEL_ARCH -> {
            val leftX = roadCenterX - 9.8f * ppmBase
            val rightX = roadCenterX + 9.8f * ppmBase
            val portalH = 8.4f * ppmBase
            val wallW = 2.9f * ppmBase
            // Shaded masonry portal buttresses
            drawRect(
                Brush.horizontalGradient(listOf(mixFog(Color(0xFF1A1816)), mixFog(Color(0xFF3A3631)), mixFog(Color(0xFF211F1C))), leftX - wallW, leftX + wallW * 0.25f),
                Offset(leftX - wallW, baseY - portalH * 1.35f), Size(wallW * 1.25f, portalH * 1.35f)
            )
            drawRect(
                Brush.horizontalGradient(listOf(mixFog(Color(0xFF211F1C)), mixFog(Color(0xFF3A3631)), mixFog(Color(0xFF1A1816))), rightX - wallW * 0.25f, rightX + wallW),
                Offset(rightX - wallW * 0.25f, baseY - portalH * 1.35f), Size(wallW * 1.25f, portalH * 1.35f)
            )
            // Cast stone crown beam + concrete cornice lip
            drawRect(
                Brush.verticalGradient(listOf(mixFog(Color(0xFF3D3934)), mixFog(Color(0xFF1B1917))), baseY - portalH * 1.38f, baseY - portalH * 0.90f),
                Offset(leftX - wallW, baseY - portalH * 1.38f),
                Size(rightX - leftX + wallW * 2f, portalH * 0.48f)
            )
            drawRect(mixFog(Color(0xFF57514A)), Offset(leftX - wallW, baseY - portalH * 1.41f), Size(rightX - leftX + wallW * 2f, 0.25f * ppmBase))
            // Warning height clearance stripe (alternating black/amber blocks)
            val spanW = rightX - leftX - 0.8f * ppmBase
            val segs = 12
            val segW = spanW / segs
            val warnAmber = mixFog(Color(0xFFFFC107))
            val warnDark = mixFog(Color(0xFF15161A))
            for (s in 0 until segs) {
                drawRect(
                    if (s % 2 == 0) warnAmber else warnDark,
                    Offset(leftX + 0.4f * ppmBase + s * segW, baseY - portalH * 0.94f),
                    Size(segW + 0.5f, 0.38f * ppmBase)
                )
            }
            // Twin recessed sodium vapor tunnel lamps
            val lampBoxCol = mixFog(Color(0xFF121418))
            val lampGlowCol = Color(0xFFFFB74D).copy(alpha = 0.78f * (1f - fog * 0.5f))
            val lampR = (0.62f * ppmBase).coerceAtLeast(1.8f)
            for (ls in -1..1 step 2) {
                val lx = ls * 3.5f
                drawRect(lampBoxCol, Offset(roadCenterX + lx * ppmBase - 0.85f * ppmBase, baseY - portalH * 0.88f), Size(1.7f * ppmBase, 0.45f * ppmBase))
                drawCircle(lampGlowCol, lampR, Offset(roadCenterX + lx * ppmBase, baseY - portalH * 0.82f))
            }
        }
        RashPropKind.BRIDGE_TOWER -> {
            val leftX = roadCenterX - 9.6f * ppmBase
            val rightX = roadCenterX + 9.6f * ppmBase
            val towerH = 21.0f * ppmBase
            val pylonW = 1.25f * ppmBase
            val steelDark = mixFog(if (isNight) Color(0xFF1F2B3A) else Color(0xFF8C251B))
            val steelCol = mixFog(if (isNight) Color(0xFF33445B) else Color(0xFFC0392B))
            val steelHi = mixFog(if (isNight) Color(0xFF607B9E) else Color(0xFFEB5E4E))
            // Pylons with 3D directional shading + concrete pier caissons
            drawRect(Brush.horizontalGradient(listOf(steelDark, steelHi, steelCol), leftX - pylonW * 0.5f, leftX + pylonW * 0.5f), Offset(leftX - pylonW * 0.5f, baseY - towerH), Size(pylonW, towerH))
            drawRect(Brush.horizontalGradient(listOf(steelCol, steelHi, steelDark), rightX - pylonW * 0.5f, rightX + pylonW * 0.5f), Offset(rightX - pylonW * 0.5f, baseY - towerH), Size(pylonW, towerH))
            val pierCol = mixFog(Color(0xFF474E59))
            drawRect(pierCol, Offset(leftX - pylonW * 0.85f, baseY - 2.2f * ppmBase), Size(pylonW * 1.7f, 2.2f * ppmBase))
            drawRect(pierCol, Offset(rightX - pylonW * 0.85f, baseY - 2.2f * ppmBase), Size(pylonW * 1.7f, 2.2f * ppmBase))
            // Upper & lower crossbeams + diagonal steel X-bracing
            drawRect(steelCol, Offset(leftX, baseY - towerH * 0.92f), Size(rightX - leftX, 0.95f * ppmBase))
            drawRect(steelCol, Offset(leftX, baseY - towerH * 0.58f), Size(rightX - leftX, 0.85f * ppmBase))
            val braceStroke = (0.28f * ppmBase).coerceAtLeast(1.2f)
            drawLine(steelDark, Offset(leftX + pylonW * 0.3f, baseY - towerH * 0.88f), Offset(rightX - pylonW * 0.3f, baseY - towerH * 0.58f), braceStroke)
            drawLine(steelCol, Offset(rightX - pylonW * 0.3f, baseY - towerH * 0.88f), Offset(leftX + pylonW * 0.3f, baseY - towerH * 0.58f), braceStroke)
            // Aviation warning strobe housings on pylon peaks
            val avCol = Color(0xFFFF2442).copy(alpha = 0.60f * (1f - fog * 0.5f))
            val avR = (0.90f * ppmBase).coerceAtLeast(1.5f)
            drawCircle(avCol, avR, Offset(leftX, baseY - towerH))
            drawCircle(avCol, avR, Offset(rightX, baseY - towerH))
            val cableStroke = (0.16f * ppmBase).coerceAtLeast(1f)
            val cableCol = mixFog(Color(0xFFCBD5E1)).copy(alpha = 0.72f * (1f - fog * 0.5f))
            drawLine(cableCol, Offset(leftX, baseY - towerH * 0.92f), Offset(leftX - 10f * ppmBase, baseY - 0.8f * ppmBase), cableStroke)
            drawLine(cableCol, Offset(rightX, baseY - towerH * 0.92f), Offset(rightX + 10f * ppmBase, baseY - 0.8f * ppmBase), cableStroke)
            drawLine(cableCol, Offset(leftX, baseY - towerH * 0.92f), Offset(leftX + 5.5f * ppmBase, baseY - 0.8f * ppmBase), cableStroke * 0.85f)
            drawLine(cableCol, Offset(rightX, baseY - towerH * 0.92f), Offset(rightX - 5.5f * ppmBase, baseY - 0.8f * ppmBase), cableStroke * 0.85f)
        }
        else -> Unit
    }
}

internal fun DrawScope.drawHighwayGantryMetric(
    roadCenterX: Float,
    screenY: Float,
    ppm: Float,
    accent: Color,
    checkered: Boolean,
    routeCode: String? = null,
    gantryStyle: GantrySignStyle = GantrySignStyle.GENERIC,
    routeCodePrefix: String? = null
) {
    if (ppm < 0.7f) return
    val leftX = roadCenterX - 9.2f * ppm
    val rightX = roadCenterX + 9.2f * ppm
    val beamBottomY = screenY - MetricDims.GANTRY_CLEARANCE * ppm
    val beamH = 1.65f * ppm
    val pillarW = (0.68f * ppm).coerceAtLeast(1f)
    val pillarH = screenY - beamBottomY

    // Cast road shadow beneath gantry overhead span
    drawRect(Color(0x38000000), Offset(leftX, screenY - 0.25f * ppm), Size(rightX - leftX, 0.52f * ppm))

    // Shaded steel stanchions with safety-yellow concrete base collars
    withTransform({
        translate(left = leftX, top = beamBottomY)
        scale(scaleX = pillarW, scaleY = 1f, pivot = Offset.Zero)
    }) {
        drawRect(SceneryDrawCache.gantryPillarLeftBrush, Offset.Zero, Size(1f, pillarH))
    }
    withTransform({
        translate(left = rightX - pillarW, top = beamBottomY)
        scale(scaleX = pillarW, scaleY = 1f, pivot = Offset.Zero)
    }) {
        drawRect(SceneryDrawCache.gantryPillarRightBrush, Offset.Zero, Size(1f, pillarH))
    }
    drawRect(Color(0xFFE0A81B), Offset(leftX - 0.14f * ppm, screenY - 1.1f * ppm), Size(pillarW + 0.28f * ppm, 1.1f * ppm))
    drawRect(Color(0xFFE0A81B), Offset(rightX - pillarW - 0.14f * ppm, screenY - 1.1f * ppm), Size(pillarW + 0.28f * ppm, 1.1f * ppm))

    // Overhead steel lattice truss beam
    drawRect(Color(0xFF161A22), Offset(leftX - 0.2f * ppm, beamBottomY - beamH), Size(rightX - leftX + 0.4f * ppm, beamH))
    drawRect(Color(0xFF394252), Offset(leftX - 0.2f * ppm, beamBottomY - beamH), Size(rightX - leftX + 0.4f * ppm, beamH * 0.12f))
    val trussSegs = 12
    val trussStep = (rightX - leftX) / trussSegs
    val trussStroke = (0.10f * ppm).coerceAtLeast(1f)
    for (t in 0 until trussSegs) {
        val x0 = leftX + t * trussStep
        val x1 = x0 + trussStep
        drawLine(Color(0xFF3D4759), Offset(x0, beamBottomY), Offset(x1, beamBottomY - beamH), trussStroke)
        drawLine(Color(0xFF28303E), Offset(x0, beamBottomY - beamH), Offset(x1, beamBottomY), trussStroke)
    }
    drawRect(accent, Offset(leftX + 0.2f * ppm, beamBottomY - beamH * 0.86f), Size(rightX - leftX - 0.4f * ppm, beamH * 0.16f))

    if (checkered) {
        val checkers = 14
        val cw = (rightX - leftX - 0.6f * ppm) / checkers
        for (c in 0 until checkers) {
            drawRect(
                color = if (c % 2 == 0) Color.White else Color(0xFF121417),
                topLeft = Offset(leftX + 0.3f * ppm + c * cw, beamBottomY - beamH * 0.50f),
                size = Size(cw, beamH * 0.46f)
            )
        }
    } else {
        val midX = (leftX + rightX) * 0.5f
        val panelW = 5.6f * ppm
        val panelH = (beamH * 0.64f).coerceAtLeast(1f)
        val panelY = beamBottomY - beamH * 0.66f
        val cornerR = 0.16f * ppm
        val (signTop, signBottom) = when (gantryStyle) {
            GantrySignStyle.INTERSTATE -> Color(0xFF17643E) to Color(0xFF0D3B2B)
            GantrySignStyle.US_ROUTE -> Color(0xFF245A8D) to Color(0xFF173856)
            GantrySignStyle.NHAI, GantrySignStyle.SE_ASIA_TOLL -> Color(0xFF18744D) to Color(0xFF10452F)
            GantrySignStyle.AUTOBAHN, GantrySignStyle.UK_A -> Color(0xFF17634B) to Color(0xFF0E3B30)
            GantrySignStyle.SHUTO -> Color(0xFF215F80) to Color(0xFF123C56)
            GantrySignStyle.SALIK -> Color(0xFF168C8C) to Color(0xFF075A61)
            GantrySignStyle.AU_SHIELD -> Color(0xFF234F88) to Color(0xFF15315B)
            GantrySignStyle.MERCOSUR -> Color(0xFF16704C) to Color(0xFF0F4934)
            GantrySignStyle.GENERIC -> Color(0xFF1D7A52) to Color(0xFF0E442D)
        }
        val signBrush = Brush.verticalGradient(listOf(signTop, signBottom), panelY, panelY + panelH)
        // Beveled reflective highway sign panel with pack-specific sign color and lane arrows
        withTransform({
            translate(left = midX - panelW * 0.5f, top = panelY)
            scale(scaleX = 1f, scaleY = panelH, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                signBrush,
                Offset.Zero,
                Size(panelW, 1f),
                CornerRadius(cornerR, cornerR / panelH)
            )
        }
        drawRoundRect(
            Color(0xFFDDE5EE),
            Offset(midX - panelW * 0.5f, panelY),
            Size(panelW, panelH),
            CornerRadius(cornerR, cornerR),
            style = Stroke(width = (0.08f * ppm).coerceAtLeast(1f))
        )
        drawRect(Color.White.copy(alpha = 0.88f), Offset(midX - panelW * 0.34f, panelY + panelH * 0.30f), Size(panelW * 0.68f, panelH * 0.18f))
        drawRect(Color.White.copy(alpha = 0.65f), Offset(midX - panelW * 0.22f, panelY + panelH * 0.58f), Size(panelW * 0.44f, panelH * 0.14f))
        val fullRouteCode = listOf(routeCodePrefix, routeCode)
            .filterNot { it.isNullOrBlank() }
            .joinToString("-")
        if (fullRouteCode.isNotBlank()) {
            // Compact route-code marker blocks preserve the prefix's regional identity without text rasterization.
            val codeHash = fullRouteCode.fold(0) { acc, c -> acc + c.code }
            val blocks = 3 + (codeHash % 3)
            val bW = panelW * 0.10f
            val gap = panelW * 0.03f
            val startX = midX - ((blocks * bW + (blocks - 1) * gap) * 0.5f)
            for (i in 0 until blocks) {
                val bx = startX + i * (bW + gap)
                drawRect(Color.White.copy(alpha = 0.78f), Offset(bx, panelY + panelH * 0.36f), Size(bW, panelH * 0.10f))
            }
        }
        drawCircle(accent, (0.24f * ppm).coerceAtLeast(1.2f), Offset(leftX + 0.8f * ppm, beamBottomY - beamH * 0.88f))
        drawCircle(accent, (0.24f * ppm).coerceAtLeast(1.2f), Offset(rightX - 0.8f * ppm, beamBottomY - beamH * 0.88f))
    }
}
