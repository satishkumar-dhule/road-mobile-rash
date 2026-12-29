package com.satishkumardhule.apexrash.ui.rash

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import com.satishkumardhule.apexrash.rash.SignalDirection
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Procedural stylized mid-poly 3D-look renderer for Signal Trap's daylight highway overhaul:
 * - Vintage boxy sedans with glossy clearcoat paint, angled cabin, 4 rotating wheels,
 *   side mirrors, headlights/taillights, braking bloom, and bright blinking amber turn signals.
 * - Bright warm afternoon blue sky, sun glow, stylized clouds, and layered green rolling hills.
 * - Stylized low-poly pine trees with two-tone sunlit/shaded facets.
 * - Large overhead green highway exit sign gantries with readable signage.
 */
object StylizedCarRenderer {

    // Vibrant glossy vintage sedan palette (zero dark gloomy tones)
    val SEDAN_PALETTE: List<Color> = listOf(
        Color(0xFFE63946), // Vintage Cherry Red
        Color(0xFF00A6A6), // Retro Teal
        Color(0xFFF4B942), // Sunburst Yellow
        Color(0xFFF2E8CF), // Classic Cream
        Color(0xFF3A86FF), // Highway Sky Blue
        Color(0xFF52B788), // Coastal Mint
        Color(0xFFF3722C), // Burnt Tangerine
        Color(0xFF9B5DE5)  // Retro Lavender
    )

    val DAY_HORIZON_FOG = Color(0xFFCAE7FA)
    val DAY_SKY_ZENITH = Color(0xFF287FD6)
    val DAY_SKY_MID = Color(0xFF63B4F5)
    val DAY_SKY_HORIZON = Color(0xFFD5EEFD)
    val DAY_SUN_CORE = Color(0xFFFFFCE6)
    val DAY_SUN_HALO = Color(0xFFFFDF8E)
    val DAY_GRASS_EVEN = Color(0xFF62AA51)
    val DAY_GRASS_ODD = Color(0xFF519344)
    val DAY_ASPHALT_EVEN = Color(0xFF505762)
    val DAY_ASPHALT_ODD = Color(0xFF474E58)
    val DAY_SHOULDER_EVEN = Color(0xFFB7B9B2)
    val DAY_SHOULDER_ODD = Color(0xFFA9ACA4)
    val DAY_BARRIER_LIGHT = Color(0xFFDCE0E3)
    val DAY_BARRIER_MID = Color(0xFFC2C8CE)
    val DAY_BARRIER_SHADE = Color(0xFF98A0A8)

    private val SignTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val SignBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(18, 24, 30)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val tempHillPath = Path()
    private val tempCarPath = Path()
    private val tempTreePath = Path()

    /**
     * Bright warm-afternoon sky gradient, glowing sun disc, soft clouds, and 3 layered green hills.
     */
    fun DrawScope.drawDaylightSkyAndHills(
        w: Float,
        horizonY: Float,
        skyOffset: Float,
        playerX: Float,
        timeSec: Float
    ) {
        val skyH = (horizonY + 8f).coerceAtLeast(10f)
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to DAY_SKY_ZENITH,
                0.52f to DAY_SKY_MID,
                0.86f to DAY_SKY_HORIZON,
                1.0f to Color(0xFFEAF7FF)
            ),
            topLeft = Offset(-160f, -120f),
            size = Size(w + 320f, skyH + 120f)
        )

        // Warm afternoon sun positioned upper-left casting crisp natural warmth
        val sunX = (w * 0.24f + ((skyOffset * 10f - playerX * 16f).coerceIn(-65f, 65f)))
        val sunY = skyH * 0.26f
        val haloR = (w * 0.34f).coerceAtLeast(120f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to DAY_SUN_HALO.copy(alpha = 0.56f),
                0.35f to DAY_SUN_HALO.copy(alpha = 0.22f),
                1.0f to Color.Transparent,
                center = Offset(sunX, sunY),
                radius = haloR
            ),
            radius = haloR,
            center = Offset(sunX, sunY)
        )
        drawCircle(Color(0xFFFFF3C2), 34f, Offset(sunX, sunY))
        drawCircle(DAY_SUN_CORE, 24f, Offset(sunX, sunY))

        // Stylized puffy low-poly daylight clouds drifting slowly across the blue sky
        val cloudPan = (skyOffset * 20f - playerX * 14f)
        val cloudSpecs = floatArrayOf(
            0.14f, 0.19f, 1.0f,
            0.44f, 0.13f, 0.85f,
            0.74f, 0.21f, 1.18f,
            0.94f, 0.15f, 0.90f
        )
        var ci = 0
        while (ci < cloudSpecs.size) {
            val baseX = cloudSpecs[ci] * w + cloudPan + sin(timeSec * 0.08f + ci) * 14f
            val cy = skyH * cloudSpecs[ci + 1]
            val sc = cloudSpecs[ci + 2] * (w / 400f).coerceIn(0.85f, 1.6f)
            val wrappedX = (((baseX + 120f) % (w + 260f)) + (w + 260f)) % (w + 260f) - 120f
            val shadowCol = Color(0xFFD5ECFA)
            val topCol = Color(0xFFFFFFFF).copy(alpha = 0.94f)
            drawRoundRect(
                color = shadowCol,
                topLeft = Offset(wrappedX - 38f * sc, cy - 3f * sc),
                size = Size(76f * sc, 16f * sc),
                cornerRadius = CornerRadius(10f * sc, 10f * sc)
            )
            drawCircle(topCol, 16f * sc, Offset(wrappedX - 18f * sc, cy - 3f * sc))
            drawCircle(topCol, 22f * sc, Offset(wrappedX + 2f * sc, cy - 11f * sc))
            drawCircle(topCol, 15f * sc, Offset(wrappedX + 22f * sc, cy - 2f * sc))
            ci += 3
        }

        // Layer 1: Distant blue-green rolling hills
        drawRollingHillBand(
            w = w,
            baseY = horizonY + 2f,
            amp = (skyH * 0.19f).coerceIn(28f, 92f),
            phase = skyOffset * 0.65f + 0.4f,
            freq = 0.0052f,
            fill = Color(0xFF7CB494),
            crest = Color(0xFF9AC9AA),
            seed = 0.9f
        )
        // Layer 2: Mid sunlit emerald rolling hills
        drawRollingHillBand(
            w = w,
            baseY = horizonY + 3f,
            amp = (skyH * 0.13f).coerceIn(20f, 64f),
            phase = skyOffset * 1.15f + 2.1f,
            freq = 0.0074f,
            fill = Color(0xFF56A156),
            crest = Color(0xFF75BD63),
            seed = 1.8f
        )
        // Layer 3: Foreground vibrant rolling green hill shoulders
        drawRollingHillBand(
            w = w,
            baseY = horizonY + 4f,
            amp = (skyH * 0.075f).coerceIn(12f, 36f),
            phase = skyOffset * 1.75f + 3.6f,
            freq = 0.0095f,
            fill = Color(0xFF4C9542),
            crest = Color(0xFF74C257),
            seed = 3.1f
        )
    }

    private fun DrawScope.drawRollingHillBand(
        w: Float,
        baseY: Float,
        amp: Float,
        phase: Float,
        freq: Float,
        fill: Color,
        crest: Color,
        seed: Float
    ) {
        val steps = 20
        val startX = -140f
        val endX = w + 140f
        val stepW = (endX - startX) / steps
        tempHillPath.reset()
        tempHillPath.moveTo(startX, baseY + 40f)
        for (i in 0..steps) {
            val x = startX + i * stepW
            val ridge = (sin(x * freq + phase) * 0.58f + cos(x * freq * 1.9f + phase * 1.2f + seed) * 0.42f)
            val y = baseY - (0.35f + (ridge * 0.5f + 0.5f) * 0.65f) * amp
            tempHillPath.lineTo(x, y)
        }
        tempHillPath.lineTo(endX, baseY + 40f)
        tempHillPath.close()
        drawPath(tempHillPath, fill)

        // Subtle sunlit crest highlight strip for mid-poly warmth
        tempHillPath.reset()
        for (i in 0..steps) {
            val x = startX + i * stepW
            val ridge = (sin(x * freq + phase) * 0.58f + cos(x * freq * 1.9f + phase * 1.2f + seed) * 0.42f)
            val y = baseY - (0.35f + (ridge * 0.5f + 0.5f) * 0.65f) * amp
            if (i == 0) tempHillPath.moveTo(x, y) else tempHillPath.lineTo(x, y)
        }
        drawPath(tempHillPath, crest.copy(alpha = 0.55f), style = Stroke(width = 3.2f))
    }

    /**
     * Stylized low-poly pine tree with crisp sunlit left facets, shaded right facets, and ground shadow.
     */
    fun DrawScope.drawStylizedPineTree(
        roadCenterX: Float,
        groundY: Float,
        ppm: Float,
        side: Int,
        scale: Float,
        fogAlpha: Float,
        variant: Int
    ) {
        if (ppm < 0.85f) return
        val offsetX = (11.2f + (variant % 3) * 1.85f) * ppm * side
        val cx = roadCenterX + offsetX
        val treeH = (6.8f + (variant % 3) * 1.6f) * scale * ppm
        val baseW = (2.3f + (variant % 2) * 0.45f) * scale * ppm
        if (treeH < 6f || cx < -baseW * 2f || cx > size.width + baseW * 2f) return

        val trunkW = (baseW * 0.16f).coerceIn(1.5f, 18f)
        val trunkH = treeH * 0.24f

        val litColor = lerp(
            if (variant % 2 == 0) Color(0xFF43A44B) else Color(0xFF53B052),
            DAY_HORIZON_FOG,
            fogAlpha * 0.78f
        )
        val shadeColor = lerp(
            if (variant % 2 == 0) Color(0xFF266F35) else Color(0xFF2D7A3B),
            DAY_HORIZON_FOG,
            fogAlpha * 0.78f
        )
        val trunkColor = lerp(Color(0xFF6B472B), DAY_HORIZON_FOG, fogAlpha * 0.75f)
        val shadowColor = Color(0xFF1F3D1F).copy(alpha = (0.28f * (1f - fogAlpha)).coerceIn(0f, 0.28f))

        // Ground shadow offset to the right from warm afternoon sun
        drawOval(
            color = shadowColor,
            topLeft = Offset(cx - baseW * 0.25f, groundY - baseW * 0.13f),
            size = Size(baseW * 1.25f, baseW * 0.28f)
        )

        // Trunk
        drawRect(
            color = trunkColor,
            topLeft = Offset(cx - trunkW * 0.5f, groundY - trunkH),
            size = Size(trunkW, trunkH + 1f)
        )

        // 3 crisp low-poly stacked pine cone tiers split into sunlit left & shaded right facets
        val tiers = 3
        for (t in 0 until tiers) {
            val frac = t / tiers.toFloat()
            val tierW = baseW * (1.0f - frac * 0.30f)
            val tierBottom = groundY - trunkH * 0.78f - frac * (treeH * 0.56f)
            val tierTop = tierBottom - treeH * (0.40f - frac * 0.06f)

            // Sunlit left triangle
            tempTreePath.reset()
            tempTreePath.moveTo(cx, tierTop)
            tempTreePath.lineTo(cx - tierW, tierBottom)
            tempTreePath.lineTo(cx, tierBottom + tierW * 0.10f)
            tempTreePath.close()
            drawPath(tempTreePath, litColor)

            // Shaded right triangle
            tempTreePath.reset()
            tempTreePath.moveTo(cx, tierTop)
            tempTreePath.lineTo(cx + tierW, tierBottom)
            tempTreePath.lineTo(cx, tierBottom + tierW * 0.10f)
            tempTreePath.close()
            drawPath(tempTreePath, shadeColor)
        }
    }

    /**
     * Large stylized green overhead highway exit sign gantry spanning all 4 lanes.
     */
    fun DrawScope.drawGreenExitGantry(
        roadCenterX: Float,
        groundY: Float,
        ppm: Float,
        exitLabel: String,
        exitNum: String,
        isRightSide: Boolean,
        distLabel: String,
        checkered: Boolean,
        fogAlpha: Float
    ) {
        if (ppm < 1.1f) return
        val halfSpan = 9.2f * ppm
        val trussY = groundY - 6.9f * ppm
        val postW = (0.38f * ppm).coerceIn(2f, 16f)
        val beamH = (0.48f * ppm).coerceIn(2f, 18f)

        val steelCol = lerp(Color(0xFF98A3AF), DAY_HORIZON_FOG, fogAlpha * 0.75f)
        val steelDark = lerp(Color(0xFF6B7785), DAY_HORIZON_FOG, fogAlpha * 0.75f)

        // Left & right support truss columns
        for (s in -1..1 step 2) {
            val px = roadCenterX + s * halfSpan - postW * 0.5f
            drawRect(steelCol, Offset(px, trussY), Size(postW, groundY - trussY + 2f))
            drawRect(steelDark, Offset(px + postW * 0.65f, trussY), Size(postW * 0.35f, groundY - trussY + 2f))
        }
        // Horizontal truss beam
        drawRect(steelDark, Offset(roadCenterX - halfSpan, trussY), Size(halfSpan * 2f, beamH))
        drawRect(steelCol, Offset(roadCenterX - halfSpan, trussY), Size(halfSpan * 2f, beamH * 0.42f))

        if (checkered) {
            val cols = 12
            val signW = halfSpan * 1.32f
            val signH = (2.1f * ppm).coerceIn(10f, 84f)
            val sx = roadCenterX - signW * 0.5f
            val sy = trussY - signH * 0.32f
            drawRoundRect(Color(0xFF0E7A48), Offset(sx, sy), Size(signW, signH), CornerRadius(6f, 6f))
            val cellW = signW / cols
            for (c in 0 until cols) {
                drawRect(
                    if (c % 2 == 0) Color.White else Color(0xFF14191F),
                    Offset(sx + c * cellW, sy + signH * 0.72f),
                    Size(cellW + 0.5f, signH * 0.28f)
                )
            }
            if (signH > 22f) {
                drawIntoCanvas { canvas ->
                    SignTitlePaint.textSize = (signH * 0.40f).coerceIn(9f, 34f)
                    canvas.nativeCanvas.drawText("FINISH", roadCenterX, sy + signH * 0.48f, SignTitlePaint)
                }
            }
            return
        }

        // Large green overhead exit sign board positioned over exit lane side
        val boardW = (9.6f * ppm).coerceIn(30f, 340f)
        val boardH = (3.1f * ppm).coerceIn(12f, 118f)
        val boardCenterX = roadCenterX + (if (isRightSide) 2.2f else -2.2f) * ppm
        val bx = boardCenterX - boardW * 0.5f
        val by = trussY - boardH * 0.45f
        val greenFill = lerp(Color(0xFF0C7B47), DAY_HORIZON_FOG, fogAlpha * 0.55f)
        val borderCol = lerp(Color.White, DAY_HORIZON_FOG, fogAlpha * 0.55f)

        // Subtle back drop shadow plate
        drawRoundRect(
            color = Color(0x36000000),
            topLeft = Offset(bx + 2f, by + 4f),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(boardH * 0.14f, boardH * 0.14f)
        )
        // Green highway board
        drawRoundRect(
            color = greenFill,
            topLeft = Offset(bx, by),
            size = Size(boardW, boardH),
            cornerRadius = CornerRadius(boardH * 0.14f, boardH * 0.14f)
        )
        // Subtle sunlit upper sheen
        drawRoundRect(
            color = Color.White.copy(alpha = 0.08f),
            topLeft = Offset(bx, by),
            size = Size(boardW, boardH * 0.40f),
            cornerRadius = CornerRadius(boardH * 0.14f, boardH * 0.14f)
        )
        drawRoundRect(
            color = borderCol,
            topLeft = Offset(bx + 2f, by + 2f),
            size = Size((boardW - 4f).coerceAtLeast(1f), (boardH - 4f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(boardH * 0.11f, boardH * 0.11f),
            style = Stroke(width = (boardH * 0.055f).coerceIn(1f, 3.8f))
        )

        // Yellow EXIT tab sitting atop right (or left) corner of sign
        val tabW = boardW * 0.32f
        val tabH = boardH * 0.30f
        val tabX = if (isRightSide) bx + boardW - tabW else bx
        val tabY = by - tabH * 0.85f
        drawRoundRect(
            color = lerp(Color(0xFFFACC15), DAY_HORIZON_FOG, fogAlpha * 0.50f),
            topLeft = Offset(tabX, tabY),
            size = Size(tabW, tabH),
            cornerRadius = CornerRadius(tabH * 0.22f, tabH * 0.22f)
        )

        if (boardH > 18f) {
            drawIntoCanvas { canvas ->
                SignBadgePaint.textSize = (tabH * 0.62f).coerceIn(6f, 22f)
                canvas.nativeCanvas.drawText(
                    "EXIT $exitNum",
                    tabX + tabW * 0.5f,
                    tabY + tabH * 0.72f,
                    SignBadgePaint
                )

                SignTitlePaint.textSize = (boardH * 0.31f).coerceIn(7f, 30f)
                canvas.nativeCanvas.drawText(
                    exitLabel,
                    boardCenterX,
                    by + boardH * 0.46f,
                    SignTitlePaint
                )

                SignTitlePaint.textSize = (boardH * 0.26f).coerceIn(6f, 24f)
                val arrow = if (isRightSide) "↘" else "↙"
                canvas.nativeCanvas.drawText(
                    if (isRightSide) "$distLabel  $arrow" else "$arrow  $distLabel",
                    boardCenterX,
                    by + boardH * 0.80f,
                    SignTitlePaint
                )
            }
        }
    }

    /**
     * Procedural mid-poly vintage/boxy sedan with:
     * - Soft elliptical contact shadow
     * - 4 distinct rotating wheels with silver rims
     * - Glossy clearcoat paint chassis with crisp horizontal specular reflection
     * - Angled cabin/windshield with diagonal sky glare
     * - Side mirrors
     * - Headlights (oncoming) OR wide red brake lights with bloom (rear-facing)
     * - Bright blinking amber turn signals (left/right)
     * - Optional Petty Blocker alert glow & Wrecked spin-out smoke/fire puffs
     */
    fun DrawScope.drawStylizedSedan(
        cx: Float,
        groundY: Float,
        ppm: Float,
        bodyColor: Color,
        isPlayer: Boolean = false,
        oncoming: Boolean = false,
        isBraking: Boolean = false,
        blinkerDir: SignalDirection = SignalDirection.NONE,
        blinkOn: Boolean = false,
        isPettyBlocking: Boolean = false,
        isBaited: Boolean = false,
        isWrecked: Boolean = false,
        lean: Float = 0f,
        pitch: Float = 0f,
        wheelPhase: Float = 0f,
        timeSec: Float = 0f,
        fogAlpha: Float = 0f
    ) {
        if (ppm < 1.2f) return
        val carW = (if (isPlayer) 1.98f else 1.88f) * ppm
        val bodyH = (if (isPlayer) 0.72f else 0.68f) * ppm
        val cabinH = (if (isPlayer) 0.58f else 0.55f) * ppm
        val wheelR = (0.34f * ppm).coerceIn(2f, 34f)
        val wheelW = (0.28f * ppm).coerceIn(2f, 26f)

        if (carW < 4f || cx < -carW * 2f || cx > size.width + carW * 2f) return

        val paintBase = lerp(bodyColor, DAY_HORIZON_FOG, fogAlpha * 0.68f)
        val paintDark = lerp(paintBase, Color(0xFF1A1E24), 0.34f)
        val paintBright = lerp(paintBase, Color.White, 0.36f)
        val trimDark = lerp(Color(0xFF232830), DAY_HORIZON_FOG, fogAlpha * 0.65f)
        val glassTop = lerp(Color(0xFF5FA8D3), DAY_HORIZON_FOG, fogAlpha * 0.55f)
        val glassBot = lerp(Color(0xFF1D3557), DAY_HORIZON_FOG, fogAlpha * 0.55f)

        // Subtle body roll & pitch squat/dive on player sedan; arcade spin-out on wrecked cars
        val rollDeg = when {
            isWrecked -> sin(timeSec * 14f) * 32f + (timeSec * 190f) % 360f
            isPlayer -> (lean * 4.2f).coerceIn(-5.5f, 5.5f)
            else -> 0f
        }
        val squatPx = if (isPlayer) (-pitch * 0.055f * ppm) else 0f
        val yawShiftX = if (isPlayer) (lean * 0.08f * carW) else 0f
        val baseY = groundY - wheelR * 0.36f + squatPx
        val chBottom = baseY
        val chTop = chBottom - bodyH
        val cabinTop = chTop - cabinH

        // Clamped soft elliptical contact shadow directly underneath car
        val shadowAlpha = (0.38f * (1f - fogAlpha * 0.85f)).coerceIn(0f, 0.38f)
        drawOval(
            color = Color(0xFF10161D).copy(alpha = shadowAlpha),
            topLeft = Offset(cx - carW * 0.56f, groundY - wheelR * 0.34f),
            size = Size(carW * 1.12f, (wheelR * 0.66f).coerceAtLeast(3f))
        )

        rotate(degrees = if (isWrecked) rollDeg else rollDeg * 0.65f, pivot = Offset(cx, groundY - bodyH * 0.55f)) {
            // Subtle perspective peek of front wheels when player steers/rolls
            val frontPeek = if (isPlayer) yawShiftX * 0.55f else 0f
            val wheelColor = Color(0xFF1B1F24)
            val rimColor = Color(0xFFD5DCE3)

            // Front wheel pair (slightly inset, visible behind fenders on turn/perspective)
            val fwW = wheelW * 0.84f
            val fwH = wheelR * 1.05f
            val fOffsetX = carW * 0.42f
            for (side in -1..1 step 2) {
                val fx = cx + side * fOffsetX + frontPeek - fwW * 0.5f
                drawRoundRect(
                    color = wheelColor,
                    topLeft = Offset(fx, groundY - fwH * 1.08f),
                    size = Size(fwW, fwH),
                    cornerRadius = CornerRadius(fwW * 0.25f, fwW * 0.25f)
                )
            }

            // Rear (or outer) wheel pair with rotating tread bars & silver rims
            val rwW = wheelW
            val rwH = wheelR * 1.18f
            val rOffsetX = carW * 0.45f
            for (side in -1..1 step 2) {
                val rx = cx + side * rOffsetX - rwW * 0.5f
                val ry = groundY - rwH * 0.94f
                drawRoundRect(
                    color = wheelColor,
                    topLeft = Offset(rx, ry),
                    size = Size(rwW, rwH),
                    cornerRadius = CornerRadius(rwW * 0.22f, rwW * 0.22f)
                )
                // Moving horizontal tire tread grooves communicating wheel rotation speed
                val treadCount = 3
                for (ti in 0 until treadCount) {
                    val phase = ((wheelPhase + ti / treadCount.toFloat()) % 1f + 1f) % 1f
                    val ty = ry + rwH * (0.14f + phase * 0.72f)
                    drawLine(
                        color = Color(0xFF39414B),
                        start = Offset(rx + rwW * 0.14f, ty),
                        end = Offset(rx + rwW * 0.86f, ty),
                        strokeWidth = (rwH * 0.08f).coerceIn(1f, 3f)
                    )
                }
                // Crisp alloy wheel rim edge
                drawRect(
                    color = rimColor.copy(alpha = 0.75f),
                    topLeft = Offset(rx + if (side < 0) 0f else rwW * 0.78f, ry + rwH * 0.22f),
                    size = Size(rwW * 0.22f, rwH * 0.56f)
                )
            }

            // 1. Angled vintage mid-poly cabin & roof (shifted subtly by yaw on steering!)
            val roofHalfW = carW * 0.34f
            val baseHalfCabW = carW * 0.43f
            val cabCx = cx + yawShiftX * 0.45f
            tempCarPath.reset()
            tempCarPath.moveTo(cabCx - roofHalfW, cabinTop)
            tempCarPath.lineTo(cabCx + roofHalfW, cabinTop)
            tempCarPath.lineTo(cx + baseHalfCabW, chTop + bodyH * 0.06f)
            tempCarPath.lineTo(cx - baseHalfCabW, chTop + bodyH * 0.06f)
            tempCarPath.close()
            drawPath(
                tempCarPath,
                brush = Brush.verticalGradient(
                    0.0f to paintBright,
                    0.28f to paintBase,
                    1.0f to paintDark,
                    startY = cabinTop,
                    endY = chTop + bodyH * 0.06f
                )
            )
            // Glossy roof crown specular highlight
            drawLine(
                color = Color.White.copy(alpha = 0.55f),
                start = Offset(cabCx - roofHalfW * 0.78f, cabinTop + 2f),
                end = Offset(cabCx + roofHalfW * 0.78f, cabinTop + 2f),
                strokeWidth = (cabinH * 0.09f).coerceIn(1.2f, 4.5f),
                cap = StrokeCap.Round
            )

            // Angled windshield / rear glass with diagonal glossy sky reflection
            val winPadX = carW * 0.055f
            val winTopY = cabinTop + cabinH * 0.14f
            val winBotY = chTop - cabinH * 0.03f
            tempCarPath.reset()
            tempCarPath.moveTo(cabCx - roofHalfW + winPadX, winTopY)
            tempCarPath.lineTo(cabCx + roofHalfW - winPadX, winTopY)
            tempCarPath.lineTo(cx + baseHalfCabW - winPadX * 1.15f, winBotY)
            tempCarPath.lineTo(cx - baseHalfCabW + winPadX * 1.15f, winBotY)
            tempCarPath.close()
            drawPath(
                tempCarPath,
                brush = Brush.verticalGradient(
                    0.0f to glassTop,
                    1.0f to glassBot,
                    startY = winTopY,
                    endY = winBotY
                )
            )
            // Diagonal white sky glare sweep across windshield
            if (cabinH > 8f) {
                val gx1 = cabCx - roofHalfW * 0.35f
                val gx2 = cabCx + roofHalfW * 0.18f
                drawLine(
                    color = Color.White.copy(alpha = 0.38f),
                    start = Offset(gx1, winTopY + cabinH * 0.08f),
                    end = Offset(gx2, winBotY - cabinH * 0.05f),
                    strokeWidth = (carW * 0.055f).coerceIn(1.5f, 8f),
                    cap = StrokeCap.Butt
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(gx1 + carW * 0.14f, winTopY + cabinH * 0.08f),
                    end = Offset(gx2 + carW * 0.14f, winBotY - cabinH * 0.05f),
                    strokeWidth = (carW * 0.025f).coerceIn(1f, 3.5f),
                    cap = StrokeCap.Butt
                )
            }

            // 2. Side mirrors (protruding body-colored vintage wing mirrors)
            val mirrorW = (carW * 0.095f).coerceIn(3f, 18f)
            val mirrorH = (cabinH * 0.20f).coerceIn(2f, 14f)
            val mirrorY = chTop - mirrorH * 0.65f
            for (side in -1..1 step 2) {
                val mx = if (side < 0) cx - carW * 0.50f - mirrorW * 0.85f else cx + carW * 0.50f - mirrorW * 0.15f
                drawRoundRect(
                    color = paintDark,
                    topLeft = Offset(mx, mirrorY),
                    size = Size(mirrorW, mirrorH),
                    cornerRadius = CornerRadius(mirrorH * 0.30f, mirrorH * 0.30f)
                )
                drawRect(
                    color = glassTop.copy(alpha = 0.72f),
                    topLeft = Offset(mx + mirrorW * 0.16f, mirrorY + mirrorH * 0.20f),
                    size = Size(mirrorW * 0.68f, mirrorH * 0.58f)
                )
            }

            // 3. Lower boxy vintage sedan chassis with glossy clearcoat paint gradient
            val bodyR = CornerRadius(carW * 0.06f, carW * 0.06f)
            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to paintBright,
                    0.22f to paintBase,
                    0.76f to paintBase,
                    1.0f to paintDark,
                    startY = chTop,
                    endY = chBottom
                ),
                topLeft = Offset(cx - carW * 0.50f, chTop),
                size = Size(carW, bodyH),
                cornerRadius = bodyR
            )

            // Crisp clearcoat horizontal horizon reflection strip across trunk/hood lip
            drawRoundRect(
                color = Color.White.copy(alpha = 0.42f),
                topLeft = Offset(cx - carW * 0.46f, chTop + bodyH * 0.08f),
                size = Size(carW * 0.92f, (bodyH * 0.14f).coerceAtLeast(1.8f)),
                cornerRadius = CornerRadius(2f, 2f)
            )
            // Subtle lower body crease line
            drawLine(
                color = paintDark.copy(alpha = 0.60f),
                start = Offset(cx - carW * 0.48f, chTop + bodyH * 0.66f),
                end = Offset(cx + carW * 0.48f, chTop + bodyH * 0.66f),
                strokeWidth = (bodyH * 0.045f).coerceIn(1f, 3f)
            )

            // Chrome/charcoal lower bumper bar
            val bmpH = (bodyH * 0.20f).coerceAtLeast(3f)
            drawRoundRect(
                color = trimDark,
                topLeft = Offset(cx - carW * 0.52f, chBottom - bmpH),
                size = Size(carW * 1.04f, bmpH),
                cornerRadius = CornerRadius(bmpH * 0.3f, bmpH * 0.3f)
            )
            drawLine(
                color = Color.White.copy(alpha = 0.35f),
                start = Offset(cx - carW * 0.48f, chBottom - bmpH + 1f),
                end = Offset(cx + carW * 0.48f, chBottom - bmpH + 1f),
                strokeWidth = (bmpH * 0.20f).coerceIn(1f, 2.5f)
            )

            // License plate centered neatly
            val plateW = carW * 0.20f
            val plateH = bodyH * 0.20f
            drawRoundRect(
                color = Color(0xFFF4F1DE),
                topLeft = Offset(cx - plateW * 0.5f, chTop + bodyH * 0.44f),
                size = Size(plateW, plateH),
                cornerRadius = CornerRadius(2f, 2f)
            )
            drawRect(
                color = Color(0xFF2B59C3).copy(alpha = 0.8f),
                topLeft = Offset(cx - plateW * 0.42f, chTop + bodyH * 0.48f),
                size = Size(plateW * 0.84f, (plateH * 0.20f).coerceAtLeast(1f))
            )

            // 4. Expressive Lights & Blinking Amber Turn Signals
            val lightW = carW * 0.16f
            val lightH = bodyH * 0.22f
            val lightY = chTop + bodyH * 0.34f
            val sigW = carW * 0.085f
            val sigH = lightH * 0.88f
            val leftBlinking = blinkOn && blinkerDir == SignalDirection.LEFT
            val rightBlinking = blinkOn && blinkerDir == SignalDirection.RIGHT

            if (oncoming) {
                // Dark slatted vintage chrome grille
                val grW = carW * 0.34f
                val grH = bodyH * 0.24f
                val grX = cx - grW * 0.5f
                val grY = chTop + bodyH * 0.34f
                drawRoundRect(Color(0xFF1F242B), Offset(grX, grY), Size(grW, grH), CornerRadius(3f, 3f))
                for (g in 1..2) {
                    val sy = grY + grH * (g / 3f)
                    drawLine(Color(0xFFC5CFD9), Offset(grX + 2f, sy), Offset(grX + grW - 2f, sy), 1.4f)
                }
                // Glossy dual headlights
                for (side in -1..1 step 2) {
                    val lx = if (side < 0) cx - carW * 0.44f else cx + carW * 0.44f - lightW
                    drawCircle(
                        color = Color(0x55FFF6C2),
                        radius = lightW * 0.85f,
                        center = Offset(lx + lightW * 0.5f, lightY + lightH * 0.5f)
                    )
                    drawRoundRect(
                        color = Color(0xFFFFFCE0),
                        topLeft = Offset(lx, lightY),
                        size = Size(lightW, lightH),
                        cornerRadius = CornerRadius(lightH * 0.35f, lightH * 0.35f)
                    )
                }
            } else {
                // Wide ruby-red taillights (with blazing bloom when braking!)
                for (side in -1..1 step 2) {
                    val lx = if (side < 0) cx - carW * 0.41f else cx + carW * 0.41f - lightW
                    if (isBraking) {
                        drawCircle(
                            color = Color(0x88FF1E32),
                            radius = lightW * 1.15f,
                            center = Offset(lx + lightW * 0.5f, lightY + lightH * 0.5f)
                        )
                    }
                    drawRoundRect(
                        color = if (isBraking) Color(0xFFFF2436) else Color(0xFF9E1924),
                        topLeft = Offset(lx, lightY),
                        size = Size(lightW, lightH),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                    drawRoundRect(
                        color = if (isBraking) Color(0xFFFFD6DA) else Color(0xFFE03E48),
                        topLeft = Offset(lx + lightW * 0.14f, lightY + lightH * 0.18f),
                        size = Size(lightW * 0.72f, lightH * 0.32f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
            }

            // Outer amber turn-signal lenses (bright glowing strobe bloom when active!)
            for (side in -1..1 step 2) {
                val active = if (side < 0) leftBlinking else rightBlinking
                val sx = if (side < 0) cx - carW * 0.495f else cx + carW * 0.495f - sigW
                val sy = lightY + lightH * 0.06f
                if (active) {
                    drawCircle(
                        color = Color(0x88FFAA00),
                        radius = (sigW * 1.85f).coerceAtLeast(10f),
                        center = Offset(sx + sigW * 0.5f, sy + sigH * 0.5f)
                    )
                }
                drawRoundRect(
                    color = if (active) Color(0xFFFFC800) else Color(0xFFB56E18).copy(alpha = 0.72f),
                    topLeft = Offset(sx, sy),
                    size = Size(sigW, sigH),
                    cornerRadius = CornerRadius(2f, 2f)
                )
                if (active) {
                    drawCircle(
                        color = Color(0xFFFFF8DC),
                        radius = (sigW * 0.35f).coerceAtLeast(2.5f),
                        center = Offset(sx + sigW * 0.5f, sy + sigH * 0.5f)
                    )
                }
            }
        }

        // Stylized Petty Blocker pulsing amber alert badge above blocker sedan
        if (isPettyBlocking && !isWrecked) {
            val pulse = 0.65f + 0.35f * sin(timeSec * 14f)
            val iy = cabinTop - (0.38f * ppm).coerceIn(8f, 30f)
            val r = (0.24f * ppm).coerceIn(5f, 16f)
            drawCircle(Color(0x55F59E0B).copy(alpha = 0.45f * pulse), r * 1.45f, Offset(cx, iy))
            drawCircle(Color(0xFFF59E0B), r, Offset(cx, iy))
            drawLine(
                Color(0xFF14181F),
                Offset(cx, iy - r * 0.5f),
                Offset(cx, iy + r * 0.12f),
                strokeWidth = (r * 0.28f).coerceAtLeast(2f),
                cap = StrokeCap.Round
            )
            drawCircle(Color(0xFF14181F), (r * 0.16f).coerceAtLeast(1.4f), Offset(cx, iy + r * 0.46f))
        }

        // Brief cyan cue above a freshly baited blocker sedan
        if (isBaited && !isWrecked) {
            val iy = cabinTop - (0.42f * ppm).coerceIn(8f, 30f)
            val r = (0.22f * ppm).coerceIn(5f, 14f)
            drawCircle(Color(0xFF22D3EE), r, Offset(cx, iy), style = Stroke(width = 2.6f))
        }

        // Stylized volumetric low-poly fire & smoke puffs on wrecked blockers
        if (isWrecked) {
            val smokeBaseY = chTop - bodyH * 0.1f
            for (p in 0 until 5) {
                val lift = ((timeSec * 2.2f + p * 0.23f) % 1f)
                val px = cx + sin(timeSec * 5f + p * 1.7f) * carW * 0.24f
                val py = smokeBaseY - lift * (1.7f * ppm).coerceAtLeast(22f)
                val rad = (carW * (0.14f + lift * 0.24f)).coerceAtLeast(6f)
                val col = when {
                    p < 2 && lift < 0.45f -> if (p == 0) Color(0xFFFF7B00) else Color(0xFFFFD166)
                    p % 2 == 0 -> Color(0xFF5C646E).copy(alpha = (1f - lift) * 0.85f)
                    else -> Color(0xFFD5DCE3).copy(alpha = (1f - lift) * 0.72f)
                }
                drawCircle(col, rad, Offset(px, py))
            }
        }
    }
}
