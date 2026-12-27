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
    // Track 0 uses a real photographed golden-hour Manhattan skyline & Hudson sunset (img_sky_manhattan).
    // Skipping fake blocky procedural silhouette rectangles keeps the real horizon crisp and natural!
    if (track.index == 0) return

    val isSnow = biome.weather == RashWeather.SNOW
    val isDesert = track.isDesert
    val isUrban = track.isUrban

    // 1. Soft crepuscular sun shafts fanning gently above horizon ridge
    if (!biome.isNight || biome.weather == RashWeather.RAIN) {
        val sunX = (w * 0.62f + skyOffset * 28f).coerceIn(w * 0.15f, w * 0.85f)
        val sunAlpha = if (biome.isNight) 0.06f else 0.09f
        val rayBrush = SceneryDrawCache.sunRayBrushFor(biome.sunColor, sunAlpha)
        val raySpanY = (w * 0.55f).coerceAtLeast(1f)
        val rayTopY = horizonY - raySpanY
        withTransform({
            translate(left = 0f, top = rayTopY)
            scale(scaleX = 1f, scaleY = raySpanY, pivot = Offset.Zero)
        }) {
            for (k in 0..4) {
                val spread = (k - 2) * w * 0.14f
                tempPath.reset()
                tempPath.moveTo(sunX - 18f, 1f)
                tempPath.lineTo(sunX + 18f, 1f)
                tempPath.lineTo(sunX + spread + w * 0.08f, 0f)
                tempPath.lineTo(sunX + spread - w * 0.08f, 0f)
                tempPath.close()
                drawPath(tempPath, rayBrush)
            }
        }
    }

    // 2. Far parallax ridge silhouette (0.16x curve scroll)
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
            isDesert -> w * (0.05f + (if (idx % 3 == 0) 0.075f else 0.025f)) // flat desert mesas
            isSnow -> w * (0.06f + (idx % 4) * 0.042f)                        // soaring alpine peaks
            isUrban -> w * (0.035f + ((idx * 7) % 5) * 0.028f)                // distant city skyline
            else -> w * (0.04f + abs(sin(idx * 1.1f)) * 0.065f)
        }
        if (isDesert) {
            tempPath.lineTo(px - step * 0.35f, horizonY - peakH)
            tempPath.lineTo(px + step * 0.35f, horizonY - peakH)
        } else if (isUrban) {
            tempPath.lineTo(px, horizonY - peakH)
            tempPath.lineTo(px + step * 0.6f, horizonY - peakH)
            tempPath.lineTo(px + step * 0.6f, horizonY - 4f)
        } else {
            tempPath.lineTo(px, horizonY - peakH)
        }
    }
    tempPath.lineTo(w + 120f, horizonY + 8f)
    tempPath.close()
    drawPath(tempPath, color = biome.mountainFar.copy(alpha = 0.72f))

    // 3. Snow caps on snowy / high-altitude peaks worldwide
    if (isSnow) {
        val snowCol = Color(0xFFDCEBF5).copy(alpha = 0.55f)
        for (i in -1..10) {
            val px = i * step + farShiftMod
            val idx = ((i - farShiftIdx) % 12 + 12) % 12
            val peakH = w * (0.06f + (idx % 4) * 0.042f)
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

    // 4. Mid-ground parallax silhouette with glowing skyline windows on urban night tracks!
    val nearShift = (skyOffset * 76f) - playerX * 22f
    val nearStep = w / 6f
    val nearShiftMod = nearShift % nearStep
    val nearShiftIdx = (nearShift / nearStep).toInt()
    tempPath.reset()
    tempPath.moveTo(-140f, horizonY + 12f)
    for (i in -2..9) {
        val px = i * nearStep + nearShiftMod
        val idx = ((i - nearShiftIdx) % 10 + 10) % 10
        val ridgeH = w * (0.025f + ((idx * 3) % 4) * 0.022f)
        if (isUrban) {
            tempPath.lineTo(px, horizonY - ridgeH)
            tempPath.lineTo(px + nearStep * 0.45f, horizonY - ridgeH)
            tempPath.lineTo(px + nearStep * 0.45f, horizonY - ridgeH * 0.45f)
        } else {
            tempPath.lineTo(px, horizonY - ridgeH)
        }
    }
    tempPath.lineTo(w + 140f, horizonY + 12f)
    tempPath.close()
    drawPath(tempPath, color = biome.mountainNear.copy(alpha = 0.78f))
    if (biome.isNight && isUrban) {
        val winCol = (if (track.accent.red < 0.45f && track.accent.blue > 0.65f) Color(0xFF4BE3FF) else Color(0xFFFFC95C)).copy(alpha = 0.35f)
        val winSize = Size(4f, 3f)
        for (i in -1..8) {
            val px = i * nearStep + nearShiftMod
            val idx = ((i - nearShiftIdx) % 10 + 10) % 10
            if (idx % 2 == 0) {
                val ridgeH = w * (0.025f + ((idx * 3) % 4) * 0.022f)
                for (wy in 0..2) {
                    drawRect(
                        winCol,
                        Offset(px + 8f + wy * 10f, horizonY - ridgeH + 6f + wy * 7f),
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
    inTunnel: Boolean
) {
    if (weather == RashWeather.CLEAR || inTunnel) return
    val speedFactor = (speed / 130f).coerceIn(0.4f, 1.8f)
    when (weather) {
        RashWeather.RAIN -> {
            val count = 42
            val dx = lean * -10f - 4f
            val windX = timeSec * (110f - lean * 240f)
            val fallY = timeSec * (920f * speedFactor)
            for (i in 0 until count) {
                val seed = i * 73.13f
                val fx = ((seed * 19.7f + windX) % w + w) % w
                val fy = ((seed * 31.3f + fallY) % h + h) % h
                val len = 18f + (i % 4) * 8f
                val col = when (i % 3) {
                    0 -> SceneryDrawCache.rainCol0
                    1 -> SceneryDrawCache.rainCol1
                    else -> SceneryDrawCache.rainCol2
                }
                drawLine(
                    color = col,
                    start = Offset(fx, fy),
                    end = Offset(fx + dx, fy + len),
                    strokeWidth = 1.6f,
                    cap = StrokeCap.Round
                )
            }
        }
        RashWeather.SNOW -> {
            val count = 34
            val windShift = lean * timeSec * 40f
            for (i in 0 until count) {
                val seed = i * 51.7f
                val fx = ((seed * 23.1f + sin(timeSec * 1.4f + i) * 32f - windShift) % w + w) % w
                val fy = ((seed * 17.9f + timeSec * (180f + (i % 4) * 38f) * speedFactor) % h + h) % h
                val r = 2.0f + (i % 3) * 1.4f
                drawCircle(SceneryDrawCache.snowCol, r, Offset(fx, fy))
            }
        }
        RashWeather.DUST -> {
            val count = 20
            val bandH = h * 0.48f
            for (i in 0 until count) {
                val seed = i * 41.3f
                val fx = ((seed * 27.3f + timeSec * (240f + (i % 3) * 70f)) % w + w) % w
                val fy = h * 0.42f + (((seed * 13.7f + sin(timeSec + i) * 18f) % bandH) + bandH) % bandH
                drawCircle(SceneryDrawCache.dustCol, 2.5f + (i % 3) * 2.2f, Offset(fx, fy))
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
    tempPath: Path? = null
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
    drawPath(arrow, Color(0xFFFFD60A))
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
            // India-only: use photographed Indian posters; all other regions get procedural regional signs
            if (worldRegion == "INDIA") {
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
                // Procedural regional billboard: background + branded color band + white highlight bar
                val (bgCol, accentCol, labelAlpha) = when (worldRegion) {
                    "EUROPE"  -> Triple(Color(0xFF1A2238), Color(0xFF2563EB), 0.90f)
                    "ASIA"    -> Triple(Color(0xFF1C1322), Color(0xFFE63946), 0.88f)
                    "S.AMER"  -> Triple(Color(0xFF1E2A14), Color(0xFF16A34A), 0.86f)
                    "AFRICA"  -> Triple(Color(0xFF261C10), Color(0xFFF59E0B), 0.88f)
                    "OCEANIA" -> Triple(Color(0xFF0E2130), Color(0xFF06B6D4), 0.86f)
                    else      -> Triple(Color(0xFF171C26), Color(0xFF60A5FA), 0.84f) // USA/default
                }
                drawRect(mixFog(bgCol), Offset(bx, byTop), Size(bw, bh))
                // Bold accent top band (simulates brand or route number panel)
                drawRect(mixFog(accentCol).copy(alpha = 0.86f * (1f - fog)), Offset(bx, byTop), Size(bw, bh * 0.30f))
                // White highlight bar (simulates text/logo area)
                drawRect(Color.White.copy(alpha = labelAlpha * (1f - fog)), Offset(bx + bw * 0.08f, byTop + bh * 0.42f), Size(bw * 0.65f, bh * 0.14f))
                // Smaller secondary bar (sub-text)
                drawRect(Color.White.copy(alpha = (labelAlpha * 0.46f) * (1f - fog)), Offset(bx + bw * 0.08f, byTop + bh * 0.62f), Size(bw * 0.44f, bh * 0.09f))
                // Right-side logo circle (brand icon approximation)
                drawCircle(
                    mixFog(accentCol).copy(alpha = 0.72f * (1f - fog)),
                    bh * 0.22f,
                    Offset(bx + bw * 0.84f, byTop + bh * 0.55f)
                )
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
    checkered: Boolean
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
        // Beveled reflective highway sign panel with silver border & lane arrows
        withTransform({
            translate(left = midX - panelW * 0.5f, top = panelY)
            scale(scaleX = 1f, scaleY = panelH, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                SceneryDrawCache.gantrySignBrush,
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
        drawCircle(accent, (0.24f * ppm).coerceAtLeast(1.2f), Offset(leftX + 0.8f * ppm, beamBottomY - beamH * 0.88f))
        drawCircle(accent, (0.24f * ppm).coerceAtLeast(1.2f), Offset(rightX - 0.8f * ppm, beamBottomY - beamH * 0.88f))
    }
}
