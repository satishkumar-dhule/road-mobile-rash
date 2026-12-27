package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.satishkumardhule.apexrash.rash.RoadHazard
import com.satishkumardhule.apexrash.rash.RoadHazardKind
import kotlin.math.roundToInt
import kotlin.math.sin

private object HazardDrawCache {
    val fallbackPath = Path()
    val potholeBrush = Brush.radialGradient(
        listOf(Color(0xFF0A0B0E), Color(0xFF282B31), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val shadowBrush = Brush.radialGradient(
        listOf(Color.Black, Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val landslideShadowBrush = Brush.radialGradient(
        listOf(Color.Black.copy(alpha = 0.68f), Color.Black.copy(alpha = 0.22f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val oilShadowBrush = Brush.radialGradient(
        listOf(Color(0xD80A0C12), Color(0x990A0C12), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val oilSheenBrush = Brush.linearGradient(
        listOf(Color(0x557B2CBF), Color(0x5500B4D8), Color(0x554ADE80), Color(0x44FACC15))
    )
    val puddleBrush = Brush.radialGradient(
        listOf(Color(0x701B4F72), Color(0x4858A8D6), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val barricadeBoardBrush = Brush.verticalGradient(
        listOf(Color(0xFFF4F6F9), Color(0xFFCFD6DF)),
        startY = 0f,
        endY = 1f
    )
    val signalPoleLeftBrush = Brush.horizontalGradient(
        listOf(Color(0xFF191F28), Color(0xFF475366), Color(0xFF242B36)),
        startX = 0f,
        endX = 1f
    )
    val signalPoleRightBrush = Brush.horizontalGradient(
        listOf(Color(0xFF242B36), Color(0xFF475366), Color(0xFF191F28)),
        startX = 0f,
        endX = 1f
    )
    val rampBrush = Brush.verticalGradient(
        listOf(Color(0xFF3E4A59), Color(0xFF1F252E)),
        startY = 0f,
        endY = 1f
    )

    private var lastEnvTint: Color = Color.Unspecified
    private var lastEnvFilter: ColorFilter? = null

    fun envFilterFor(envTint: Color?): ColorFilter? {
        if (envTint == null) return null
        if (envTint == lastEnvTint) return lastEnvFilter
        val f = ColorFilter.tint(envTint, BlendMode.Modulate)
        lastEnvTint = envTint
        lastEnvFilter = f
        return f
    }
}

private fun DrawScope.drawRadialOval(
    brush: Brush,
    cx: Float,
    cy: Float,
    w: Float,
    h: Float,
    radius: Float,
    alpha: Float = 1f
) {
    val r = radius.coerceAtLeast(0.5f)
    withTransform({
        translate(left = cx, top = cy)
        scale(scaleX = r, scaleY = r, pivot = Offset.Zero)
    }) {
        drawOval(
            brush = brush,
            topLeft = Offset((-w * 0.5f) / r, (-h * 0.5f) / r),
            size = Size(w / r, h / r),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }
}

internal fun DrawScope.drawRoadHazardMetric(
    roadCenterX: Float,
    screenY: Float,
    ppm: Float,
    hazard: RoadHazard,
    isWet: Boolean,
    timeSec: Float,
    cattleSprite: ImageBitmap,
    pedestrianSprite: ImageBitmap,
    dogSprite: ImageBitmap,
    landslideSprite: ImageBitmap,
    tempPath: Path? = null,
    envTint: Color? = null,
    fogAlpha: Float = 0f,
    allowCattle: Boolean = true,
    allowDog: Boolean = true,
    barrierStyle: com.satishkumardhule.apexrash.rash.BarrierStyle = com.satishkumardhule.apexrash.rash.BarrierStyle.JERSEY
) {
    if (ppm < 1.0f) return
    val cx = roadCenterX + (hazard.x * MetricDims.ROAD_HALF_W) * ppm
    val spriteAlpha = (1f - fogAlpha * 0.66f).coerceIn(0.30f, 1f)
    val lightFilter = HazardDrawCache.envFilterFor(envTint)

    when (hazard.kind) {
        RoadHazardKind.POTHOLE -> {
            val pw = 1.85f * ppm
            val ph = 0.56f * ppm
            // Feathered cracked asphalt rim (no hard oval sticker edge!)
            drawRadialOval(
                brush = HazardDrawCache.potholeBrush,
                cx = cx,
                cy = screenY,
                w = pw * 1.32f,
                h = ph * 1.32f,
                radius = pw * 0.68f,
                alpha = spriteAlpha
            )
            // Standing rainwater sheen on wet roads
            if (isWet) {
                drawOval(
                    Color(0x664B88B8).copy(alpha = 0.36f * spriteAlpha),
                    Offset(cx - pw * 0.36f, screenY - ph * 0.24f),
                    Size(pw * 0.72f, ph * 0.44f)
                )
            }
            val crackStroke = (0.06f * ppm).coerceAtLeast(1f)
            val crackCol = Color(0xFF14161B).copy(alpha = 0.8f * spriteAlpha)
            drawLine(crackCol, Offset(cx - pw * 0.45f, screenY), Offset(cx - pw * 0.85f, screenY + ph * 0.4f), crackStroke)
            drawLine(crackCol, Offset(cx + pw * 0.42f, screenY - ph * 0.2f), Offset(cx + pw * 0.82f, screenY - ph * 0.48f), crackStroke)
        }

        RoadHazardKind.CATTLE -> {
            if (!allowCattle) {
                // Regional fallback: render pedestrian-style marker instead of India-only cattle asset.
                val ph = 1.72f * ppm
                val aspect = pedestrianSprite.width.toFloat() / pedestrianSprite.height.coerceAtLeast(1).toFloat()
                val pw = ph * aspect
                val bob = sin(timeSec * 6.0f + hazard.id) * 0.03f * ppm
                val shW = pw * 0.96f
                val shH = 0.18f * ppm
                drawRadialOval(HazardDrawCache.shadowBrush, cx, screenY, shW, shH, maxOf(shW, shH) * 0.5f, 0.52f * spriteAlpha)
                drawImage(
                    image = pedestrianSprite,
                    dstOffset = IntOffset((cx - pw * 0.5f).roundToInt(), (screenY - ph + bob).roundToInt()),
                    dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)),
                    alpha = spriteAlpha,
                    colorFilter = lightFilter,
                    filterQuality = FilterQuality.High
                )
                return
            }
            val bh = 1.44f * ppm
            val aspect = cattleSprite.width.toFloat() / cattleSprite.height.coerceAtLeast(1).toFloat()
            val bw = bh * aspect
            val bob = sin(timeSec * 5.0f + hazard.id) * 0.025f * ppm
            val facing = if (hazard.vx >= 0f) 1f else -1f
            val shH = 0.22f * ppm
            drawRadialOval(
                brush = HazardDrawCache.shadowBrush,
                cx = cx,
                cy = screenY,
                w = bw,
                h = shH,
                radius = maxOf(bw, shH) * 0.5f,
                alpha = 0.60f * spriteAlpha
            )
            scale(scaleX = facing, scaleY = 1f, pivot = Offset(cx, screenY)) {
                drawImage(
                    image = cattleSprite,
                    dstOffset = IntOffset((cx - bw * 0.5f).roundToInt(), (screenY - bh + bob).roundToInt()),
                    dstSize = IntSize(bw.roundToInt().coerceAtLeast(1), bh.roundToInt().coerceAtLeast(1)),
                    alpha = spriteAlpha,
                    colorFilter = lightFilter,
                    filterQuality = FilterQuality.High
                )
            }
            if (ppm > 8f) {
                drawCircle(Color(0xFFFFD60A).copy(alpha = 0.78f * spriteAlpha), (0.14f * ppm).coerceAtLeast(2.5f), Offset(cx, screenY - bh * 1.14f))
            }
        }

        RoadHazardKind.PEDESTRIAN -> {
            val ph = 1.72f * ppm
            val aspect = pedestrianSprite.width.toFloat() / pedestrianSprite.height.coerceAtLeast(1).toFloat()
            val pw = ph * aspect
            val bob = sin(timeSec * 6.5f + hazard.id) * 0.03f * ppm
            val facing = if (hazard.vx >= 0f) 1f else -1f
            val shW = pw * 0.96f
            val shH = 0.18f * ppm
            drawRadialOval(
                brush = HazardDrawCache.shadowBrush,
                cx = cx,
                cy = screenY,
                w = shW,
                h = shH,
                radius = maxOf(shW, shH) * 0.5f,
                alpha = 0.56f * spriteAlpha
            )
            scale(scaleX = facing, scaleY = 1f, pivot = Offset(cx, screenY)) {
                drawImage(
                    image = pedestrianSprite,
                    dstOffset = IntOffset((cx - pw * 0.5f).roundToInt(), (screenY - ph + bob).roundToInt()),
                    dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)),
                    alpha = spriteAlpha,
                    colorFilter = lightFilter,
                    filterQuality = FilterQuality.High
                )
            }
        }

        RoadHazardKind.LANDSLIDE -> {
            val aspect = landslideSprite.height.toFloat() / landslideSprite.width.coerceAtLeast(1).toFloat()
            val bw = 3.85f * ppm
            val bh = bw * aspect
            val shW = bw * 1.08f
            val shH = 0.42f * ppm
            drawRadialOval(
                brush = HazardDrawCache.landslideShadowBrush,
                cx = cx,
                cy = screenY + 0.01f * ppm,
                w = shW,
                h = shH,
                radius = maxOf(shW, shH) * 0.5f,
                alpha = spriteAlpha
            )
            drawImage(
                image = landslideSprite,
                dstOffset = IntOffset((cx - bw * 0.5f).roundToInt(), (screenY - bh * 0.96f).roundToInt()),
                dstSize = IntSize(bw.roundToInt().coerceAtLeast(1), bh.roundToInt().coerceAtLeast(1)),
                alpha = spriteAlpha,
                colorFilter = lightFilter,
                filterQuality = FilterQuality.High
            )
            val coneX = cx - bw * 0.52f
            val cone = tempPath ?: HazardDrawCache.fallbackPath
            cone.reset()
            cone.moveTo(coneX - 0.22f * ppm, screenY)
            cone.lineTo(coneX, screenY - 0.72f * ppm)
            cone.lineTo(coneX + 0.22f * ppm, screenY)
            cone.close()
            drawPath(cone, Color(0xFFFF6D00).copy(alpha = spriteAlpha))
            drawLine(
                Color.White.copy(alpha = spriteAlpha),
                Offset(coneX - 0.11f * ppm, screenY - 0.34f * ppm),
                Offset(coneX + 0.11f * ppm, screenY - 0.34f * ppm),
                strokeWidth = (0.10f * ppm).coerceAtLeast(1f)
            )
        }

        RoadHazardKind.BARRICADE -> {
            // Region-aware barrier/checkpoint (style from RashRegionPacks).
            val bw = 3.4f * ppm
            val bh = 1.18f * ppm
            val stroke = (0.14f * ppm).coerceAtLeast(1.4f)
            drawOval(Color(0x66000000), Offset(cx - bw * 0.52f, screenY - 0.10f * ppm), Size(bw * 1.04f, 0.22f * ppm))
            when (barrierStyle) {
                com.satishkumardhule.apexrash.rash.BarrierStyle.JERSEY,
                com.satishkumardhule.apexrash.rash.BarrierStyle.DESERT_BERM,
                com.satishkumardhule.apexrash.rash.BarrierStyle.STONE_WALL -> {
                    val bodyCol = when (barrierStyle) {
                        com.satishkumardhule.apexrash.rash.BarrierStyle.DESERT_BERM -> Color(0xFFB89A72)
                        com.satishkumardhule.apexrash.rash.BarrierStyle.STONE_WALL -> Color(0xFF8B8F96)
                        else -> Color(0xFFD7DCE2)
                    }
                    val stripeCol = when (barrierStyle) {
                        com.satishkumardhule.apexrash.rash.BarrierStyle.DESERT_BERM -> Color(0xFFE07A3F)
                        com.satishkumardhule.apexrash.rash.BarrierStyle.STONE_WALL -> Color(0xFFF2C14E)
                        else -> Color(0xFFE63946)
                    }
                    val baseW = bw * 0.96f
                    val baseH = bh * 0.72f
                    val topW = bw * 0.62f
                    val baseX = cx - baseW * 0.5f
                    val baseY = screenY - baseH
                    val p = tempPath ?: HazardDrawCache.fallbackPath
                    p.reset()
                    p.moveTo(baseX, screenY)
                    p.lineTo(baseX + baseW, screenY)
                    p.lineTo(cx + topW * 0.5f, baseY)
                    p.lineTo(cx - topW * 0.5f, baseY)
                    p.close()
                    drawPath(p, bodyCol)
                    drawLine(stripeCol, Offset(cx - topW * 0.28f, baseY + baseH * 0.28f), Offset(cx + topW * 0.28f, baseY + baseH * 0.28f), (0.10f * ppm).coerceAtLeast(1.2f))
                    drawLine(stripeCol, Offset(cx - topW * 0.20f, baseY + baseH * 0.52f), Offset(cx + topW * 0.20f, baseY + baseH * 0.52f), (0.10f * ppm).coerceAtLeast(1.2f))
                }
                else -> {
                    // A-frame/rail style barrier
                    drawLine(Color(0xFF47515E), Offset(cx - bw * 0.42f, screenY), Offset(cx - bw * 0.36f, screenY - bh), stroke)
                    drawLine(Color(0xFF282F38), Offset(cx - bw * 0.30f, screenY), Offset(cx - bw * 0.36f, screenY - bh), stroke * 0.8f)
                    drawLine(Color(0xFF47515E), Offset(cx + bw * 0.42f, screenY), Offset(cx + bw * 0.36f, screenY - bh), stroke)
                    drawLine(Color(0xFF282F38), Offset(cx + bw * 0.30f, screenY), Offset(cx + bw * 0.36f, screenY - bh), stroke * 0.8f)
                    val boardX = cx - bw * 0.48f
                    val boardY = screenY - bh * 0.92f
                    val boardW = bw * 0.96f
                    val boardH = (bh * 0.44f).coerceAtLeast(1f)
                    val cornerR = 0.08f * ppm
                    withTransform({
                        translate(left = boardX, top = boardY)
                        scale(scaleX = 1f, scaleY = boardH, pivot = Offset.Zero)
                    }) {
                        drawRoundRect(
                            HazardDrawCache.barricadeBoardBrush,
                            Offset.Zero,
                            Size(boardW, 1f),
                            CornerRadius(cornerR, cornerR / boardH)
                        )
                    }
                    val stripes = 5
                    val sw = boardW / stripes
                    val p = tempPath ?: HazardDrawCache.fallbackPath
                    val stripeCol = when (barrierStyle) {
                        com.satishkumardhule.apexrash.rash.BarrierStyle.TROPICAL_RAIL -> Color(0xFF2FA4A9)
                        com.satishkumardhule.apexrash.rash.BarrierStyle.SNOW_POLE -> Color(0xFF4FC3F7)
                        else -> Color(0xFFE63946)
                    }
                    for (i in 0 until stripes step 2) {
                        val sx0 = boardX + i * sw
                        p.reset()
                        p.moveTo(sx0 + sw * 0.22f, boardY)
                        p.lineTo((sx0 + sw * 0.88f).coerceAtMost(boardX + boardW), boardY)
                        p.lineTo((sx0 + sw * 0.66f).coerceAtMost(boardX + boardW), boardY + boardH)
                        p.lineTo(sx0, boardY + boardH)
                        p.close()
                        drawPath(p, stripeCol)
                    }
                    drawRoundRect(
                        Color(0xFF1F242D), Offset(boardX, boardY), Size(boardW, boardH),
                        CornerRadius(cornerR, cornerR), style = Stroke(width = (0.06f * ppm).coerceAtLeast(1f))
                    )
                }
            }
            // Alternating red/blue police beacon domes + dark base cups
            val redOn = sin(timeSec * 14f + hazard.id) > 0f
            val lCol = if (redOn) Color(0xFFFF2442) else Color(0xFF2B8CFF)
            val rCol = if (redOn) Color(0xFF2B8CFF) else Color(0xFFFF2442)
            for (side in -1..1 step 2) {
                val bx = side * bw * 0.36f
                val bCol = if (side < 0) lCol else rCol
                drawRect(Color(0xFF181C24), Offset(cx + bx - 0.18f * ppm, screenY - bh * 0.92f - 0.09f * ppm), Size(0.36f * ppm, 0.10f * ppm))
                drawCircle(bCol.copy(alpha = 0.55f), (0.65f * ppm).coerceAtLeast(3f), Offset(cx + bx, screenY - bh * 0.92f - 0.16f * ppm))
                drawCircle(bCol, (0.20f * ppm).coerceAtLeast(1.6f), Offset(cx + bx, screenY - bh * 0.92f - 0.16f * ppm))
            }
        }

        RoadHazardKind.TRAFFIC_SIGNAL -> {
            // Overhead steel junction signal gantry arching over the entire highway!
            val leftX = roadCenterX - 9.0f * ppm
            val rightX = roadCenterX + 9.0f * ppm
            val beamY = screenY - 6.6f * ppm
            val poleW = (0.44f * ppm).coerceAtLeast(1.5f)
            val poleH = screenY - beamY
            drawRect(Color(0x36000000), Offset(leftX, screenY - 0.18f * ppm), Size(rightX - leftX, 0.36f * ppm))
            withTransform({
                translate(left = leftX, top = beamY)
                scale(scaleX = poleW, scaleY = 1f, pivot = Offset.Zero)
            }) {
                drawRect(HazardDrawCache.signalPoleLeftBrush, Offset.Zero, Size(1f, poleH))
            }
            withTransform({
                translate(left = rightX - poleW, top = beamY)
                scale(scaleX = poleW, scaleY = 1f, pivot = Offset.Zero)
            }) {
                drawRect(HazardDrawCache.signalPoleRightBrush, Offset.Zero, Size(1f, poleH))
            }
            // Diagonal corner gussets
            drawLine(Color(0xFF3A4454), Offset(leftX + poleW * 0.5f, beamY + 1.2f * ppm), Offset(leftX + 1.3f * ppm, beamY), (0.16f * ppm).coerceAtLeast(1.2f))
            drawLine(Color(0xFF3A4454), Offset(rightX - poleW * 0.5f, beamY + 1.2f * ppm), Offset(rightX - 1.3f * ppm, beamY), (0.16f * ppm).coerceAtLeast(1.2f))
            drawLine(Color(0xFF4C5668), Offset(leftX, beamY), Offset(rightX, beamY), (0.36f * ppm).coerceAtLeast(1.8f))

            // Cycle: 0..4.5s GREEN, 4.5..6.0s AMBER, 6.0..9.5s RED
            val stateIdx = when {
                hazard.signalPhase < 4.5f -> 0
                hazard.signalPhase < 6.0f -> 1
                else -> 2
            }
            val lightCol = when (stateIdx) {
                0 -> Color(0xFF39E67A)
                1 -> Color(0xFFFFC107)
                else -> Color(0xFFFF2E4C)
            }
            val podBorderStroke = Stroke(width = (0.06f * ppm).coerceAtLeast(1f))
            val visorStroke = Stroke(width = (0.08f * ppm).coerceAtLeast(1.2f))

            // Two stacked signal pods with sun-shielding hooded visors above left & right lanes
            for (side in -1..1 step 2) {
                val sx = roadCenterX + (side * 3.2f) * ppm
                val podW = 0.96f * ppm
                val podH = 2.15f * ppm
                drawRoundRect(
                    Color(0xFF0E1117),
                    Offset(sx - podW * 0.5f, beamY - 0.3f * ppm),
                    Size(podW, podH),
                    CornerRadius(0.14f * ppm, 0.14f * ppm)
                )
                drawRoundRect(
                    Color(0xFF475366),
                    Offset(sx - podW * 0.5f, beamY - 0.3f * ppm),
                    Size(podW, podH),
                    CornerRadius(0.14f * ppm, 0.14f * ppm),
                    style = podBorderStroke
                )
                val glowY = beamY + (0.18f + (2 - stateIdx) * 0.62f) * ppm
                drawCircle(lightCol.copy(alpha = 0.55f), (0.85f * ppm).coerceAtLeast(4f), Offset(sx, glowY))
                for (lensIdx in 0..2) {
                    val ly = when (lensIdx) {
                        0 -> 0.18f
                        1 -> 0.80f
                        else -> 1.42f
                    }
                    val dimCol = when (lensIdx) {
                        0 -> Color(0xFF3A1216)
                        1 -> Color(0xFF3B2E10)
                        else -> Color(0xFF10301E)
                    }
                    val cY = beamY + ly * ppm
                    // Matte hooded visor arch above each lens
                    drawArc(
                        Color(0xFF090B0E),
                        startAngle = 190f, sweepAngle = 160f, useCenter = false,
                        topLeft = Offset(sx - 0.28f * ppm, cY - 0.29f * ppm),
                        size = Size(0.56f * ppm, 0.42f * ppm),
                        style = visorStroke
                    )
                    drawCircle(dimCol, (0.22f * ppm).coerceAtLeast(1.4f), Offset(sx, cY))
                }
                drawCircle(lightCol, (0.25f * ppm).coerceAtLeast(1.8f), Offset(sx, glowY))
            }
        }

        RoadHazardKind.OIL_SLICK -> {
            val ow = 2.75f * ppm
            val oh = 0.92f * ppm
            drawRadialOval(
                brush = HazardDrawCache.oilShadowBrush,
                cx = cx,
                cy = screenY,
                w = ow * 1.16f,
                h = oh * 1.12f,
                radius = ow * 0.60f,
                alpha = spriteAlpha
            )
            drawOval(
                HazardDrawCache.oilSheenBrush,
                Offset(cx - ow * 0.40f, screenY - oh * 0.36f),
                Size(ow * 0.80f, oh * 0.72f),
                alpha = spriteAlpha
            )
            val sheen = 0.5f + 0.5f * sin(timeSec * 4.5f + hazard.id)
            drawOval(Color.White.copy(alpha = (0.12f + sheen * 0.10f) * spriteAlpha), Offset(cx - ow * 0.22f, screenY - oh * 0.22f), Size(ow * 0.36f, oh * 0.22f))
        }

        RoadHazardKind.SPEED_BREAKER -> {
            val hw = 13.8f * ppm
            val hh = 0.48f * ppm
            val left = roadCenterX - hw * 0.5f
            val count = 10
            val sw = hw / count
            val yellowCol = Color(0xFFFFC107).copy(alpha = spriteAlpha)
            val darkCol = Color(0xFF1A1D22).copy(alpha = spriteAlpha)
            for (i in 0 until count) {
                drawRect(
                    color = if (i % 2 == 0) yellowCol else darkCol,
                    topLeft = Offset(left + i * sw, screenY - hh),
                    size = Size(sw + 0.5f, hh)
                )
            }
            drawLine(Color.White.copy(alpha = 0.35f * spriteAlpha), Offset(left, screenY - hh), Offset(left + hw, screenY - hh), (0.08f * ppm).coerceAtLeast(1f))
        }

        RoadHazardKind.WATER_PUDDLE -> {
            val pw = 4.9f * ppm
            val ph = 1.28f * ppm
            drawRadialOval(
                brush = HazardDrawCache.puddleBrush,
                cx = cx,
                cy = screenY,
                w = pw * 1.16f,
                h = ph * 1.12f,
                radius = pw * 0.58f,
                alpha = spriteAlpha
            )
            val rip = ((timeSec * 1.8f + hazard.id) % 1f)
            drawOval(
                Color.White.copy(alpha = (1f - rip) * 0.36f * spriteAlpha),
                Offset(cx - pw * 0.28f * rip, screenY - ph * 0.22f * rip),
                Size(pw * 0.56f * rip, ph * 0.44f * rip),
                style = Stroke(width = (0.07f * ppm).coerceAtLeast(1f))
            )
        }

        RoadHazardKind.ROADWORK_ZONE -> {
            // Grounded yellow/black chevron construction barrier with caged amber blinker beacon
            val bw = 3.2f * ppm
            val bh = 1.12f * ppm
            val stroke = (0.14f * ppm).coerceAtLeast(1.4f)
            drawOval(Color(0x66000000), Offset(cx - bw * 0.50f, screenY - 0.10f * ppm), Size(bw, 0.20f * ppm))
            drawLine(Color(0xFF47515E), Offset(cx - bw * 0.40f, screenY), Offset(cx - bw * 0.34f, screenY - bh), stroke)
            drawLine(Color(0xFF282F38), Offset(cx - bw * 0.28f, screenY), Offset(cx - bw * 0.34f, screenY - bh), stroke * 0.8f)
            drawLine(Color(0xFF47515E), Offset(cx + bw * 0.40f, screenY), Offset(cx + bw * 0.34f, screenY - bh), stroke)
            drawLine(Color(0xFF282F38), Offset(cx + bw * 0.28f, screenY), Offset(cx + bw * 0.34f, screenY - bh), stroke * 0.8f)
            val boardX = cx - bw * 0.48f
            val boardY = screenY - bh * 0.90f
            val boardW = bw * 0.96f
            val boardH = bh * 0.44f
            drawRoundRect(Color(0xFF1A1D22), Offset(boardX, boardY), Size(boardW, boardH), CornerRadius(0.08f * ppm, 0.08f * ppm))
            val sw = boardW / 5f
            val p = tempPath ?: HazardDrawCache.fallbackPath
            for (i in 0 until 5 step 2) {
                val sx0 = boardX + i * sw
                p.reset()
                p.moveTo(sx0 + sw * 0.22f, boardY)
                p.lineTo((sx0 + sw * 0.88f).coerceAtMost(boardX + boardW), boardY)
                p.lineTo((sx0 + sw * 0.66f).coerceAtMost(boardX + boardW), boardY + boardH)
                p.lineTo(sx0, boardY + boardH)
                p.close()
                drawPath(p, Color(0xFFFFB703))
            }
            drawRoundRect(Color(0xFF3E4550), Offset(boardX, boardY), Size(boardW, boardH), CornerRadius(0.08f * ppm, 0.08f * ppm), style = Stroke(width = (0.06f * ppm).coerceAtLeast(1f)))
            val blinkOn = sin(timeSec * 9f + hazard.id) > 0f
            drawRect(Color(0xFF181C24), Offset(cx - 0.18f * ppm, boardY - 0.10f * ppm), Size(0.36f * ppm, 0.10f * ppm))
            if (blinkOn) {
                drawCircle(Color(0xFFFFA726).copy(alpha = 0.55f), (0.62f * ppm).coerceAtLeast(3f), Offset(cx, boardY - 0.18f * ppm))
            }
            drawCircle(if (blinkOn) Color(0xFFFFD54F) else Color(0xFF664411), (0.20f * ppm).coerceAtLeast(1.6f), Offset(cx, boardY - 0.18f * ppm))
        }

        RoadHazardKind.DOG_PACK -> {
            if (!allowDog) {
                val ph = 1.72f * ppm
                val aspect = pedestrianSprite.width.toFloat() / pedestrianSprite.height.coerceAtLeast(1).toFloat()
                val pw = ph * aspect
                val bob = sin(timeSec * 6.2f + hazard.id) * 0.03f * ppm
                val shW = pw * 0.96f
                val shH = 0.18f * ppm
                drawRadialOval(HazardDrawCache.shadowBrush, cx, screenY, shW, shH, maxOf(shW, shH) * 0.5f, 0.52f * spriteAlpha)
                drawImage(
                    image = pedestrianSprite,
                    dstOffset = IntOffset((cx - pw * 0.5f).roundToInt(), (screenY - ph + bob).roundToInt()),
                    dstSize = IntSize(pw.roundToInt().coerceAtLeast(1), ph.roundToInt().coerceAtLeast(1)),
                    alpha = spriteAlpha,
                    colorFilter = lightFilter,
                    filterQuality = FilterQuality.High
                )
                return
            }
            // Pair of hyperrealistic tawny street dogs dashing fast across highway lanes
            val dh = 0.78f * ppm
            val aspect = dogSprite.width.toFloat() / dogSprite.height.coerceAtLeast(1).toFloat()
            val dw = dh * aspect
            val facing = if (hazard.vx >= 0f) 1f else -1f
            for (idx in 0..1) {
                val ox = if (idx == 0) 0f else -facing * 0.88f * ppm
                val oy = if (idx == 0) 0f else -0.05f * ppm
                val sc = if (idx == 0) 1.0f else 0.86f
                val hop = kotlin.math.abs(sin(timeSec * 14f + hazard.id + idx * 1.7f)) * 0.08f * ppm
                val dcx = cx + ox
                val curH = dh * sc
                val curW = dw * sc
                val shW = curW * 0.92f
                val shH = 0.16f * ppm
                drawRadialOval(
                    brush = HazardDrawCache.shadowBrush,
                    cx = dcx,
                    cy = screenY,
                    w = shW,
                    h = shH,
                    radius = maxOf(shW, shH) * 0.5f,
                    alpha = 0.50f * spriteAlpha
                )
                scale(scaleX = facing, scaleY = 1f, pivot = Offset(dcx, screenY)) {
                    drawImage(
                        image = dogSprite,
                        dstOffset = IntOffset((dcx - curW * 0.5f).roundToInt(), (screenY - curH - hop + oy).roundToInt()),
                        dstSize = IntSize(curW.roundToInt().coerceAtLeast(1), curH.roundToInt().coerceAtLeast(1)),
                        alpha = spriteAlpha,
                        colorFilter = lightFilter,
                        filterQuality = FilterQuality.High
                    )
                }
            }
        }

        RoadHazardKind.STUNT_RAMP -> {
            // Sloped construction stunt ramp with glowing cyan launch chevrons!
            val rw = 2.65f * ppm
            val rh = (0.98f * ppm).coerceAtLeast(1f)
            val p = tempPath ?: HazardDrawCache.fallbackPath
            p.reset()
            p.moveTo(-rw * 0.5f, 1f)
            p.lineTo(rw * 0.5f, 1f)
            p.lineTo(rw * 0.38f, 0f)
            p.lineTo(-rw * 0.38f, 0f)
            p.close()
            withTransform({
                translate(left = cx, top = screenY - rh)
                scale(scaleX = 1f, scaleY = rh, pivot = Offset.Zero)
            }) {
                drawPath(p, HazardDrawCache.rampBrush)
            }
            drawLine(Color(0xFF4BE3FF), Offset(cx - rw * 0.38f, screenY - rh), Offset(cx + rw * 0.38f, screenY - rh), (0.14f * ppm).coerceAtLeast(1.5f))
            val pulse = 0.55f + 0.45f * sin(timeSec * 8f)
            val chCol = Color(0xFF4BE3FF).copy(alpha = pulse)
            val stroke = Stroke(width = (0.10f * ppm).coerceAtLeast(1.5f), cap = StrokeCap.Round)
            for (k in 0..1) {
                val cy = screenY - rh * (0.28f + k * 0.34f)
                p.reset()
                p.moveTo(cx - rw * 0.22f, cy + rh * 0.14f)
                p.lineTo(cx, cy - rh * 0.08f)
                p.lineTo(cx + rw * 0.22f, cy + rh * 0.14f)
                drawPath(p, chCol, style = stroke)
            }
        }
    }
}
