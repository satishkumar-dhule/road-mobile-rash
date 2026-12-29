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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.satishkumardhule.apexrash.rash.PettyAiState
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.RivalRider
import com.satishkumardhule.apexrash.rash.SignalDirection
import com.satishkumardhule.apexrash.rash.TrafficCar
import com.satishkumardhule.apexrash.rash.TrafficKind
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashActionSprites
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawCombatStrikeAirCut
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawRealCombatLimb
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawRivalCombatSwing
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawRivalStrikeAirCut
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawRealisticCrashPlayer
import com.satishkumardhule.apexrash.ui.rash.canvas2d.drawRealisticWreckedRival
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Exact real-world vehicle dimensions in meters so every car, truck, rival bike,
 * lane width (3.7m), guardrail (0.78m), and tree share a single metric projection.
 */
internal object MetricDims {
    const val ROAD_HALF_W = 7.4f      // 14.8m wide 4-lane highway (3.7m per lane)
    const val RAIL_OFFSET_X = 8.05f   // W-beam guardrail at road edge + 0.65m shoulder
    const val RAIL_HEIGHT = 0.78f     // Standard DOT W-beam guardrail height

    const val SEDAN_W = 1.82f
    const val SEDAN_H = 1.44f
    const val PICKUP_W = 2.05f
    const val PICKUP_H = 1.88f
    const val MUSCLE_W = 1.92f
    const val MUSCLE_H = 1.32f

    const val BIKE_W = 0.82f          // Superbike mirror-to-mirror width
    const val BIKE_H = 1.42f          // Ground to top of tucked rider helmet

    const val PALM_H = 9.5f
    const val PINE_H = 11.0f
    const val CACTUS_H = 4.8f
    const val ROCK_H = 1.9f
    const val LAMP_H = 7.6f
    const val BILLBOARD_W = 7.0f
    const val BILLBOARD_H = 3.4f
    const val BILLBOARD_ELEV = 4.2f
    const val GANTRY_CLEARANCE = 6.8f
}

private object VehicleDrawCache {
    val tempPath = Path()
    val carShadowBrush = Brush.radialGradient(
        listOf(Color.Black.copy(alpha = 0.78f), Color.Black.copy(alpha = 0.30f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val rivalShadowBrush = Brush.radialGradient(
        listOf(Color.Black.copy(alpha = 0.64f), Color.Black.copy(alpha = 0.16f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val playerShadowBrush = Brush.radialGradient(
        listOf(Color.Black, Color.Black.copy(alpha = 0.26f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val nitroGroundBrush = Brush.radialGradient(
        listOf(Color(0xFF4BE3FF).copy(alpha = 0.42f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val reflFadeBrush = Brush.verticalGradient(
        0f to Color.Transparent,
        0.65f to Color(0xFF0E131B).copy(alpha = 0.58f),
        1f to Color(0xFF0E131B).copy(alpha = 0.92f),
        startY = 0f,
        endY = 1f
    )
    val reflFadeRivalBrush = Brush.verticalGradient(
        0f to Color.Transparent,
        0.7f to Color(0xFF0E131B).copy(alpha = 0.62f),
        1f to Color(0xFF0E131B).copy(alpha = 0.90f),
        startY = 0f,
        endY = 1f
    )
    val headlightConeNightBrush = Brush.verticalGradient(
        listOf(Color(0xFFFFF7D6).copy(alpha = 0.50f), Color(0xFFFFF0B8).copy(alpha = 0.16f), Color.Transparent),
        startY = 0f,
        endY = 1f
    )
    val headlightConeDayBrush = Brush.verticalGradient(
        listOf(Color(0xFFFFF7D6).copy(alpha = 0.30f), Color(0xFFFFF0B8).copy(alpha = 0.08f), Color.Transparent),
        startY = 0f,
        endY = 1f
    )
    val headlightPoolNightBrush = Brush.radialGradient(
        listOf(Color(0x99FFF5CC), Color(0x44FFE596), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val headlightPoolDayBrush = Brush.radialGradient(
        listOf(Color(0x66FFF5CC), Color(0x28FFE596), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val xenonNightBrush = Brush.radialGradient(
        listOf(Color(0xFFFFFFFF).copy(alpha = 0.98f), Color(0xFFFFF0B8).copy(alpha = 0.62f), Color(0x88FFD97D).copy(alpha = 0.22f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val xenonDayBrush = Brush.radialGradient(
        listOf(Color(0xFFFFFFFF).copy(alpha = 0.92f), Color(0xFFFFE59E).copy(alpha = 0.48f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val glareStreakBrush = Brush.horizontalGradient(
        listOf(Color.Transparent, Color(0xDDFFF8DE), Color.Transparent),
        startX = 0f,
        endX = 1f
    )
    val windshieldBrush = Brush.verticalGradient(
        listOf(Color(0xFF0D1928), Color(0xFF1F3B58), Color(0xFF0A111A)),
        startY = 0f,
        endY = 1f
    )
    val oncomingDangerStroke = Stroke(width = 2.0f)
    val oncomingDangerAmber = Color(0xFFFFB74D)
    val grilleDarkCol = Color(0xFF0F131A)
    val bumperMaskCol = Color(0xFF1A2029)
    val grilleTrimCol = Color(0xFF8694A8)
    val headlightHousingCol = Color(0xFF161D26)
    val cabRoofMarkerCol = Color(0xFFFFB020)
    val windshieldGlareCol = Color(0x66D6EEFF)
    val tailNightBrush = Brush.radialGradient(
        listOf(Color(0xFFFF4D4D).copy(alpha = 0.612f), Color(0xFFFF1A1A).copy(alpha = 0.18f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val tailDayBrush = Brush.radialGradient(
        listOf(Color(0xFFFF4D4D).copy(alpha = 0.323f), Color(0xFFFF1A1A).copy(alpha = 0.095f), Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )
    val rivalHpCopBrush = Brush.horizontalGradient(listOf(Color(0xFF2B8CFF), Color(0xFF7BE8FF)))
    val rivalHpRiderBrush = Brush.horizontalGradient(listOf(Color(0xFFE03E2D), Color(0xFFFFA726)))
    val tireBrush = Brush.horizontalGradient(
        listOf(Color(0xFF0A0C10), Color(0xFF282F3B), Color(0xFF11141A)),
        startX = 0f,
        endX = 1f
    )
    val buckleBrush = Brush.linearGradient(listOf(Color(0xFFF1F5F9), Color(0xFF8B97A8)))
    val leatherBagBrush = Brush.verticalGradient(
        listOf(Color(0xFF3E312B), Color(0xFF211A16), Color(0xFF0E0B09)),
        startY = 0f,
        endY = 1f
    )
    val pannierBrush = Brush.verticalGradient(
        listOf(Color(0xFF475569), Color(0xFF1E293B), Color(0xFF0F172A)),
        startY = 0f,
        endY = 1f
    )
    val nitroFlameBrush = Brush.verticalGradient(
        listOf(Color(0xFFEAFBFF), Color(0xFF39D2FF), Color(0x00114DFF))
    )
    val hitFlashFilter = ColorFilter.tint(Color.White.copy(alpha = 0.85f), BlendMode.SrcAtop)
    val nightCarFilter = ColorFilter.tint(Color(0xFFB8C4DC), BlendMode.Modulate)

    private var lastBaseLight: Color = Color.Unspecified
    private var cachedBaseFilter: ColorFilter = nightCarFilter
    private var cachedRival1Filter: ColorFilter = nightCarFilter
    private var cachedRival2Filter: ColorFilter = nightCarFilter

    private fun ensureBaseLight(baseLight: Color) {
        if (baseLight == lastBaseLight) return
        lastBaseLight = baseLight
        cachedBaseFilter = ColorFilter.tint(baseLight, BlendMode.Modulate)
        cachedRival1Filter = ColorFilter.tint(lerp(baseLight, Color(0xFFD6E4FF), 0.45f), BlendMode.Modulate)
        cachedRival2Filter = ColorFilter.tint(lerp(baseLight, Color(0xFFFFE0B2), 0.45f), BlendMode.Modulate)
    }

    fun modulateFilterFor(baseLight: Color): ColorFilter {
        ensureBaseLight(baseLight)
        return cachedBaseFilter
    }

    fun rivalTintFilterFor(baseLight: Color, variant: Int): ColorFilter {
        ensureBaseLight(baseLight)
        return if (variant == 1) cachedRival1Filter else cachedRival2Filter
    }
}

internal fun DrawScope.drawTrafficCarPro(
    cx: Float,
    by: Float,
    ppm: Float,
    car: TrafficCar,
    isNight: Boolean,
    roadHalfW: Float,
    sedanSprite: ImageBitmap,
    suvSprite: ImageBitmap,
    truckSprite: ImageBitmap,
    reflectionAlpha: Float = 0f,
    timeSec: Float = 0f,
    tempPath: Path? = null,
    envTint: Color? = null,
    fogAlpha: Float = 0f,
    distM: Float = 0f,
    playerX: Float = 99f
) {
    if (car.kind == TrafficKind.BICYCLE || car.kind == TrafficKind.E_BIKE) {
        val spriteAlpha = (1f - fogAlpha * 0.68f).coerceIn(0.36f, 1f)
        drawTrafficCycleRear(
            cx = cx,
            by = by,
            ppm = ppm,
            car = car,
            isEBike = car.kind == TrafficKind.E_BIKE,
            timeSec = timeSec,
            spriteAlpha = spriteAlpha
        )
        return
    }
    val isTruck = car.kind == TrafficKind.HEAVY_TRUCK || (car.kind == TrafficKind.PICKUP && (car.id % 2 == 1))
    val sprite = when {
        isTruck -> truckSprite
        car.kind == TrafficKind.PICKUP -> suvSprite
        else -> sedanSprite
    }
    val realW = when {
        car.kind == TrafficKind.HEAVY_TRUCK -> 2.68f
        isTruck -> 2.45f
        car.kind == TrafficKind.PICKUP -> 2.08f
        car.kind == TrafficKind.MUSCLE -> 1.96f
        else -> MetricDims.SEDAN_W
    }
    val spriteAspect = sprite.height.toFloat() / sprite.width.coerceAtLeast(1).toFloat()
    val cw = realW * ppm
    val ch = (cw * spriteAspect).coerceAtLeast(4f)
    val beamStrength = (1f - fogAlpha * 0.22f).coerceIn(0.78f, 1f)
    val isHeadOnThreat = car.oncoming && distM in 8f..170f && abs(car.x - playerX) < 0.34f
    val threatPulse = if (isHeadOnThreat) 0.65f + 0.35f * abs(sin(timeSec * 18f)) else 0f

    // Horizon headlight beacons so oncoming cars glint unmistakably at 300-540m on 720p/1080p phones
    if (cw < 4f) {
        if (car.oncoming && ppm >= 0.8f) {
            val lampSpread = (cw * 0.36f).coerceAtLeast(2.2f)
            val lampY = by - (if (isTruck) 0.65f else 0.50f) * ppm.coerceAtLeast(1.8f)
            val beaconR = if (isNight) 7.5f else 6.0f
            val flareBrush = if (isNight) VehicleDrawCache.xenonNightBrush else VehicleDrawCache.xenonDayBrush
            for (side in -1..1 step 2) {
                val lx = cx + side * lampSpread
                withTransform({
                    translate(left = lx, top = lampY)
                    scale(scaleX = beaconR, scaleY = beaconR, pivot = Offset.Zero)
                }) {
                    drawCircle(brush = flareBrush, radius = 1f, center = Offset.Zero, alpha = beamStrength)
                }
                drawCircle(Color.White.copy(alpha = beamStrength), 1.9f, Offset(lx, lampY))
            }
        }
        return
    }

    // Tight, grounded tire-contact ambient occlusion shadow (replaces oversized floating oval)
    val shR = (cw * 0.56f).coerceAtLeast(0.5f)
    withTransform({
        translate(left = cx, top = by + ch * 0.01f)
        scale(scaleX = shR, scaleY = shR, pivot = Offset.Zero)
    }) {
        drawOval(
            brush = VehicleDrawCache.carShadowBrush,
            topLeft = Offset((-cw * 0.54f) / shR, (-ch * 0.06f) / shR),
            size = Size((cw * 1.08f) / shR, (ch * 0.11f) / shR)
        )
    }

    // Exact pixel-measured front-fascia lamp coordinates covering 100% of rear red taillights!
    val oncomingLampY = by - ch * when {
        isTruck -> 0.27f
        car.kind == TrafficKind.PICKUP -> 0.505f
        else -> 0.58f
    }
    val oncomingLampOx = cw * when {
        isTruck -> 0.31f
        car.kind == TrafficKind.PICKUP -> 0.36f
        else -> 0.325f
    }

    // Projected oncoming headlight beams + ground light pool visible right out toward the horizon (ppm > 2.2f!)
    if (car.oncoming && ppm > 2.2f) {
        val beamLen = (8.8f * ppm).coerceAtMost(roadHalfW * 1.18f)
        val spanY = (by + beamLen - oncomingLampY).coerceAtLeast(1f)
        val cone = tempPath ?: VehicleDrawCache.tempPath
        val beamBrush = if (isNight) VehicleDrawCache.headlightConeNightBrush else VehicleDrawCache.headlightConeDayBrush
        val poolBrush = if (isNight) VehicleDrawCache.headlightPoolNightBrush else VehicleDrawCache.headlightPoolDayBrush
        val coneAlpha = (beamStrength * (if (isHeadOnThreat) 1.0f else 0.92f)).coerceIn(0f, 1f)
        val poolW = cw * 1.52f
        val poolH = (ch * 0.32f).coerceAtLeast(4f)
        val poolR = (poolW * 0.55f).coerceAtLeast(1f)
        withTransform({
            translate(left = cx, top = by + poolH * 0.28f)
            scale(scaleX = poolR, scaleY = poolR, pivot = Offset.Zero)
        }) {
            drawOval(
                brush = poolBrush,
                topLeft = Offset((-poolW * 0.5f) / poolR, (-poolH * 0.5f) / poolR),
                size = Size(poolW / poolR, poolH / poolR),
                alpha = coneAlpha
            )
        }
        withTransform({
            translate(left = 0f, top = oncomingLampY)
            scale(scaleX = 1f, scaleY = spanY, pivot = Offset.Zero)
        }) {
            for (side in -1..1 step 2) {
                val lx = cx + side * oncomingLampOx
                cone.reset()
                cone.moveTo(lx - (0.18f * ppm).coerceAtLeast(1f), 0f)
                cone.lineTo(lx + (0.18f * ppm).coerceAtLeast(1f), 0f)
                cone.lineTo(lx + 1.05f * ppm, 1f)
                cone.lineTo(lx - 1.05f * ppm, 1f)
                cone.close()
                drawPath(cone, beamBrush, alpha = coneAlpha)
            }
        }
    }

    // Harmonize studio vehicle PNG lighting with the active track's sunlight/atmosphere!
    val baseTint = envTint ?: if (isNight) Color(0xFFB8C4DC) else Color.White
    val colorFilter = when {
        car.kind == TrafficKind.MUSCLE -> ColorFilter.tint(
            Color(
                red = (baseTint.red * (0.76f + car.color.red * 0.24f)).coerceIn(0.55f, 1f),
                green = (baseTint.green * (0.76f + car.color.green * 0.24f)).coerceIn(0.55f, 1f),
                blue = (baseTint.blue * (0.76f + car.color.blue * 0.24f)).coerceIn(0.55f, 1f)
            ),
            BlendMode.Modulate
        )
        envTint != null -> VehicleDrawCache.modulateFilterFor(baseTint)
        isNight -> VehicleDrawCache.nightCarFilter
        else -> null
    }
    val spriteAlpha = (1f - fogAlpha * (if (car.oncoming) 0.50f else 0.68f)).coerceIn(0.36f, 1f)

    // Inverted alpha-faded planar reflection on wet/icy asphalt (with soft vertical fade eliminating hard bottom edge)
    if (reflectionAlpha > 0.04f && ppm > 4.5f) {
        val reflH = (ch * 0.42f).coerceAtMost(92f).coerceAtLeast(1f)
        val rAlpha = (reflectionAlpha * 0.42f * spriteAlpha).coerceIn(0f, 0.24f)
        withTransform({
            scale(scaleX = 1f, scaleY = -1f, pivot = Offset(cx, by))
        }) {
            drawImage(
                image = sprite,
                dstOffset = IntOffset((cx - cw * 0.5f).roundToInt(), (by - reflH).roundToInt()),
                dstSize = IntSize(cw.roundToInt().coerceAtLeast(1), reflH.roundToInt().coerceAtLeast(1)),
                alpha = rAlpha,
                filterQuality = FilterQuality.Low
            )
        }
        withTransform({
            translate(left = cx - cw * 0.52f, top = by)
            scale(scaleX = 1f, scaleY = reflH, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = VehicleDrawCache.reflFadeBrush,
                topLeft = Offset.Zero,
                size = Size(cw * 1.04f, 1f + 1f / reflH)
            )
        }
    }

    // Photorealistic 3D CGI transparent vehicle render
    drawImage(
        image = sprite,
        dstOffset = IntOffset((cx - cw * 0.5f).roundToInt(), (by - ch).roundToInt()),
        dstSize = IntSize(cw.roundToInt().coerceAtLeast(1), ch.roundToInt().coerceAtLeast(1)),
        alpha = spriteAlpha,
        colorFilter = colorFilter,
        filterQuality = FilterQuality.High
    )

    // Front-fascia transformation for oncoming traffic: replaces rear taillights, spare tire,
    // exhaust tips, and painted truck tailgate with dark tinted windshield, front grille & bumper!
    if (car.oncoming && cw >= 7f) {
        val glassCol = VehicleDrawCache.windshieldBrush
        val glassGlare = VehicleDrawCache.windshieldGlareCol.copy(alpha = 0.40f * spriteAlpha)
        val darkGrille = VehicleDrawCache.grilleDarkCol.copy(alpha = spriteAlpha)
        val bumperMask = VehicleDrawCache.bumperMaskCol.copy(alpha = spriteAlpha)
        val trimCol = VehicleDrawCache.grilleTrimCol.copy(alpha = 0.85f * spriteAlpha)
        val housingCol = VehicleDrawCache.headlightHousingCol.copy(alpha = spriteAlpha)

        when {
            isTruck -> {
                // Dark front cab windshield covering top of rear tarp/red tailgate edge + diagonal sky reflection
                val wsTop = by - ch * 0.88f
                val wsH = (ch * 0.27f).coerceAtLeast(1f)
                val wsW = cw * 0.82f
                withTransform({
                    translate(left = cx - wsW * 0.5f, top = wsTop)
                    scale(scaleX = 1f, scaleY = wsH, pivot = Offset.Zero)
                }) {
                    drawRoundRect(glassCol, Offset.Zero, Size(wsW, 1f), CornerRadius(cw * 0.04f, (cw * 0.04f) / wsH), alpha = spriteAlpha)
                }
                drawLine(glassGlare, Offset(cx - wsW * 0.28f, wsTop + wsH * 0.14f), Offset(cx + wsW * 0.06f, wsTop + wsH * 0.86f), (cw * 0.08f).coerceAtLeast(1.2f), StrokeCap.Round)
                // Solid matte front cab face masking painted rear tailgate text & red/orange rear lamps
                drawRect(bumperMask, Offset(cx - cw * 0.45f, by - ch * 0.62f), Size(cw * 0.90f, ch * 0.46f))
                // Heavy horizontal chrome freight-truck grille slats
                val gLeft = cx - cw * 0.24f
                val gTop = by - ch * 0.50f
                val gW = cw * 0.48f
                val gH = ch * 0.24f
                drawRoundRect(darkGrille, Offset(gLeft, gTop), Size(gW, gH), CornerRadius(2f, 2f))
                for (bar in 0..3) {
                    val barY = gTop + gH * (0.18f + bar * 0.22f)
                    drawLine(trimCol, Offset(gLeft + 2f, barY), Offset(gLeft + gW - 2f, barY), (cw * 0.022f).coerceAtLeast(1f))
                }
                // 3 amber cab roof clearance marker lamps
                val markerY = by - ch * 0.91f
                val markerR = (cw * 0.026f).coerceAtLeast(1.2f)
                val markerCol = VehicleDrawCache.cabRoofMarkerCol.copy(alpha = beamStrength)
                for (m in -1..1) {
                    drawCircle(markerCol, markerR, Offset(cx + m * cw * 0.20f, markerY))
                }
            }
            car.kind == TrafficKind.PICKUP -> {
                // Tinted front SUV windshield + reflection slash
                val wsTop = by - ch * 0.86f
                val wsH = (ch * 0.24f).coerceAtLeast(1f)
                val wsW = cw * 0.70f
                withTransform({
                    translate(left = cx - wsW * 0.5f, top = wsTop)
                    scale(scaleX = 1f, scaleY = wsH, pivot = Offset.Zero)
                }) {
                    drawRoundRect(glassCol, Offset.Zero, Size(wsW, 1f), CornerRadius(cw * 0.05f, (cw * 0.05f) / wsH), alpha = spriteAlpha)
                }
                drawLine(glassGlare, Offset(cx - wsW * 0.24f, wsTop + wsH * 0.16f), Offset(cx + wsW * 0.08f, wsTop + wsH * 0.84f), (cw * 0.07f).coerceAtLeast(1f), StrokeCap.Round)
                // Mask rear spare wheel cover cleanly with sculpted SUV front grille & skid bumper
                drawRoundRect(bumperMask, Offset(cx - cw * 0.36f, by - ch * 0.62f), Size(cw * 0.72f, ch * 0.44f), CornerRadius(cw * 0.05f, cw * 0.05f))
                val gW = cw * 0.48f
                val gH = ch * 0.18f
                val gTop = by - ch * 0.53f
                drawRoundRect(darkGrille, Offset(cx - gW * 0.5f, gTop), Size(gW, gH), CornerRadius(2.5f, 2.5f))
                for (bar in 0..2) {
                    val barY = gTop + gH * (0.24f + bar * 0.26f)
                    drawLine(trimCol, Offset(cx - gW * 0.46f, barY), Offset(cx + gW * 0.46f, barY), (cw * 0.02f).coerceAtLeast(1f))
                }
                drawRect(trimCol.copy(alpha = 0.52f * spriteAlpha), Offset(cx - cw * 0.26f, by - ch * 0.25f), Size(cw * 0.52f, (ch * 0.05f).coerceAtLeast(1.5f)))
            }
            else -> {
                // Tinted front sedan windshield + diagonal sun glare slash
                val wsTop = by - ch * 0.89f
                val wsH = (ch * 0.20f).coerceAtLeast(1f)
                val wsW = cw * 0.68f
                withTransform({
                    translate(left = cx - wsW * 0.5f, top = wsTop)
                    scale(scaleX = 1f, scaleY = wsH, pivot = Offset.Zero)
                }) {
                    drawRoundRect(glassCol, Offset.Zero, Size(wsW, 1f), CornerRadius(cw * 0.05f, (cw * 0.05f) / wsH), alpha = spriteAlpha)
                }
                drawLine(glassGlare, Offset(cx - wsW * 0.22f, wsTop + wsH * 0.15f), Offset(cx + wsW * 0.10f, wsTop + wsH * 0.85f), (cw * 0.065f).coerceAtLeast(1f), StrokeCap.Round)
                // Dark front radiator grille masking trunk badge + lower bumper air-dam masking rear exhaust pipes
                val gW = cw * 0.40f
                val gH = ch * 0.18f
                val gTop = by - ch * 0.57f
                drawRoundRect(darkGrille, Offset(cx - gW * 0.5f, gTop), Size(gW, gH), CornerRadius(2.5f, 2.5f))
                drawLine(trimCol, Offset(cx - gW * 0.46f, gTop + gH * 0.34f), Offset(cx + gW * 0.46f, gTop + gH * 0.34f), (cw * 0.018f).coerceAtLeast(1f))
                drawLine(trimCol, Offset(cx - gW * 0.46f, gTop + gH * 0.68f), Offset(cx + gW * 0.46f, gTop + gH * 0.68f), (cw * 0.018f).coerceAtLeast(1f))
                drawRoundRect(bumperMask, Offset(cx - cw * 0.42f, by - ch * 0.26f), Size(cw * 0.84f, ch * 0.13f), CornerRadius(2f, 2f))
                // Alternating police grille takedown wig-wag strobes
                if (car.kind == TrafficKind.POLICE && ppm > 4.5f) {
                    val blueLeft = sin(timeSec * 16f + car.id) > 0f
                    val lc = if (blueLeft) Color(0xFF38A0FF) else Color.White
                    val rc = if (blueLeft) Color.White else Color(0xFFFF2E4C)
                    drawCircle(lc.copy(alpha = 0.88f), (cw * 0.048f).coerceAtLeast(1.8f), Offset(cx - gW * 0.30f, gTop + gH * 0.5f))
                    drawCircle(rc.copy(alpha = 0.88f), (cw * 0.048f).coerceAtLeast(1.8f), Offset(cx + gW * 0.30f, gTop + gH * 0.5f))
                }
            }
        }

        // Opaque dark headlight housing bezels completely covering measured rear red taillight lenses!
        val hw = cw * when {
            isTruck -> 0.19f
            car.kind == TrafficKind.PICKUP -> 0.17f
            else -> 0.27f
        }
        val hh = (ch * when {
            isTruck -> 0.11f
            car.kind == TrafficKind.PICKUP -> 0.18f
            else -> 0.16f
        }).coerceAtLeast(2.5f)
        for (side in -1..1 step 2) {
            val hx = cx + side * oncomingLampOx - hw * 0.5f
            drawRoundRect(housingCol, Offset(hx, oncomingLampY - hh * 0.5f), Size(hw, hh), CornerRadius(hh * 0.32f, hh * 0.32f))
        }
    }

    // Flashing red/blue lightbar strobes on police cruisers + yellow roof sign on NYC taxis
    if (car.kind == TrafficKind.POLICE && ppm > 3.5f) {
        val redOn = sin(timeSec * 12f + car.id) > 0f
        val lCol = if (redOn) Color(0xFFFF2442) else Color(0xFF2B8CFF)
        val rCol = if (redOn) Color(0xFF2B8CFF) else Color(0xFFFF2442)
        val barY = by - ch * 0.90f
        drawCircle(lCol.copy(alpha = 0.62f), cw * 0.24f, Offset(cx - cw * 0.16f, barY))
        drawCircle(rCol.copy(alpha = 0.62f), cw * 0.24f, Offset(cx + cw * 0.16f, barY))
        drawRoundRect(lCol, Offset(cx - cw * 0.22f, barY - ch * 0.03f), Size(cw * 0.20f, ch * 0.06f), CornerRadius(3f, 3f))
        drawRoundRect(rCol, Offset(cx + cw * 0.02f, barY - ch * 0.03f), Size(cw * 0.20f, ch * 0.06f), CornerRadius(3f, 3f))
    } else if (car.kind == TrafficKind.TAXI && ppm > 4.5f) {
        drawRoundRect(Color(0xFFFFD60A), Offset(cx - cw * 0.14f, by - ch * 0.95f), Size(cw * 0.28f, ch * 0.08f), CornerRadius(3f, 3f))
    }

    // Blazing oncoming xenon projector flares + hot-white cores + horizontal glare streak
    // OR live glowing LED red brake/tail lights on same-way traffic.
    if (car.oncoming) {
        val boost = if (isHeadOnThreat) 1f + threatPulse * 0.32f else 1f
        val flareR = (cw * (if (isNight) 0.44f else 0.36f) * boost).coerceAtLeast(6.5f)
        val coreR = (cw * 0.085f).coerceAtLeast(2.2f)
        val flareBrush = if (isNight) VehicleDrawCache.xenonNightBrush else VehicleDrawCache.xenonDayBrush
        for (side in -1..1 step 2) {
            val lx = cx + side * oncomingLampOx
            withTransform({
                translate(left = lx, top = oncomingLampY)
                scale(scaleX = flareR, scaleY = flareR, pivot = Offset.Zero)
            }) {
                drawCircle(brush = flareBrush, radius = 1f, center = Offset.Zero, alpha = beamStrength)
            }
            drawCircle(Color.White.copy(alpha = beamStrength), coreR, Offset(lx, oncomingLampY))
        }
        // Subtle horizontal anamorphic headlight glare streak linking both lamps when approaching
        if (ppm > 2.5f) {
            val streakW = cw * (if (isHeadOnThreat) 1.65f else 1.18f)
            val streakH = (cw * (if (isHeadOnThreat) 0.07f else 0.045f)).coerceIn(2f, 8f)
            withTransform({
                translate(left = cx - streakW * 0.5f, top = oncomingLampY - streakH * 0.5f)
                scale(scaleX = streakW, scaleY = 1f, pivot = Offset.Zero)
            }) {
                drawRect(
                    brush = VehicleDrawCache.glareStreakBrush,
                    topLeft = Offset.Zero,
                    size = Size(1f, streakH),
                    alpha = (if (isNight) 0.72f else 0.48f) * beamStrength
                )
            }
        }
        // Subtle amber/white closing-speed warning glint when oncoming car is inside player's lane!
        if (isHeadOnThreat) {
            val ringR = (cw * 0.62f).coerceIn(10f, 90f)
            val warnCol = VehicleDrawCache.oncomingDangerAmber.copy(alpha = (0.68f * threatPulse).coerceIn(0f, 1f))
            drawCircle(warnCol, ringR, Offset(cx, by - ch * 0.45f), style = VehicleDrawCache.oncomingDangerStroke)
            val tipY = by - ch - (6f + threatPulse * 5f)
            val chev = tempPath ?: VehicleDrawCache.tempPath
            chev.reset()
            chev.moveTo(cx, tipY + 9f)
            chev.lineTo(cx - 7f, tipY)
            chev.lineTo(cx + 7f, tipY)
            chev.close()
            drawPath(chev, warnCol)
        }
    } else if (ppm > 5f) {
        val lampY = by - ch * (if (isTruck) 0.32f else if (car.kind == TrafficKind.PICKUP) 0.49f else 0.53f)
        val lampOx = if (isTruck) cw * 0.30f else cw * 0.34f
        val bloomR = (cw * (if (isNight) 0.20f else 0.13f)).coerceAtLeast(0.5f)
        val tailBrush = if (isNight) VehicleDrawCache.tailNightBrush else VehicleDrawCache.tailDayBrush
        for (side in -1..1 step 2) {
            val ox = side * lampOx
            withTransform({
                translate(left = cx + ox, top = lampY)
                scale(scaleX = bloomR, scaleY = bloomR, pivot = Offset.Zero)
            }) {
                drawCircle(brush = tailBrush, radius = 1f, center = Offset.Zero)
            }
        }
        // Signal Trap: Petty Blocker amber turn-signal strobe, aggressive bracket & Baited/Wrecked VFX!
        when (car.aiState) {
            PettyAiState.SIGNAL_TRIGGERED, PettyAiState.SPEED_MATCH_BLOCK -> {
                val isLocked = car.aiState == PettyAiState.SPEED_MATCH_BLOCK
                val blinkOn = sin(timeSec * 11f + car.id) > 0f
                if (blinkOn && car.blinkerDir != SignalDirection.NONE) {
                    val bSide = car.blinkerDir.laneSign.toFloat()
                    val bx = cx + bSide * lampOx * 1.12f
                    val br = (cw * 0.14f).coerceIn(3f, 22f)
                    drawCircle(Color(0x88FFAA00), br * 1.9f, Offset(bx, lampY))
                    drawCircle(Color(0xFFFFC107), br, Offset(bx, lampY))
                }
                if (isLocked && cw >= 12f) {
                    val pulse = 0.65f + 0.35f * abs(sin(timeSec * 9f))
                    val warnCol = Color(0xFFF59E0B).copy(alpha = 0.85f * pulse)
                    val topY = by - ch - 4f
                    drawCircle(Color(0xFFFF3B30).copy(alpha = 0.85f * pulse), (cw * 0.08f).coerceIn(3f, 9f), Offset(cx, topY - 4f))
                    drawLine(warnCol, Offset(cx - cw * 0.48f, by - ch * 0.88f), Offset(cx - cw * 0.48f, by - ch * 0.60f), 2.5f)
                    drawLine(warnCol, Offset(cx + cw * 0.48f, by - ch * 0.88f), Offset(cx + cw * 0.48f, by - ch * 0.60f), 2.5f)
                }
            }
            PettyAiState.BAITED -> {
                if (cw >= 10f) {
                    drawCircle(Color(0x5522D3EE), (cw * 0.42f).coerceIn(8f, 44f), Offset(cx, by - ch * 0.55f))
                }
            }
            PettyAiState.WRECKED -> {
                if (cw >= 8f) {
                    for (p in 0 until 3) {
                        val lift = (timeSec * 2.4f + p * 0.33f) % 1f
                        val py = by - ch * (0.45f + lift * 0.72f)
                        val px = cx + sin(timeSec * 5f + p * 2.1f) * cw * 0.20f
                        val rad = (cw * (0.18f + lift * 0.24f)).coerceIn(4f, 34f)
                        drawCircle(Color(0xFF2B2E33).copy(alpha = (1f - lift) * 0.68f), rad, Offset(px, py))
                        if (p == 0) {
                            drawCircle(Color(0xFFFF7A18).copy(alpha = (1f - lift) * 0.78f), rad * 0.55f, Offset(px, py + 4f))
                        }
                    }
                }
            }
            PettyAiState.CRUISING -> Unit
        }
    }
}

internal fun DrawScope.drawRivalBikePro(
    cx: Float,
    by: Float,
    ppm: Float,
    rival: RivalRider,
    isTargetLocked: Boolean,
    timeSec: Float,
    rivalSprite: ImageBitmap,
    copSprite: ImageBitmap,
    reflectionAlpha: Float = 0f,
    envTint: Color? = null,
    fogAlpha: Float = 0f,
    actionSprites: RashActionSprites? = null
) {
    val sprite = if (rival.isCop) copSprite else rivalSprite
    val spriteH = (if (rival.isCop) 1.56f else 1.48f) * ppm
    if (spriteH < 6f) return
    val aspect = sprite.width.toFloat() / sprite.height.coerceAtLeast(1).toFloat()
    val spriteW = spriteH * aspect
    val s = spriteH / 102f
    val spriteAlpha = (1f - fogAlpha * 0.65f).coerceIn(0.30f, 1f)

    // Grounded tight tire-contact shadow beneath rival bike
    val rShR = (spriteW * 0.52f).coerceAtLeast(0.5f)
    withTransform({
        translate(left = cx + 2f * s, top = by)
        scale(scaleX = rShR, scaleY = rShR, pivot = Offset.Zero)
    }) {
        drawOval(
            brush = VehicleDrawCache.rivalShadowBrush,
            topLeft = Offset((-spriteW * 0.48f - 2f * s) / rShR, (-4.5f * s) / rShR),
            size = Size(spriteW / rShR, (9f * s) / rShR),
            alpha = spriteAlpha
        )
    }

    if (rival.wrecked && actionSprites != null) {
        val baseLight = envTint ?: Color.White
        val lightFilter = if (rival.hitFlash > 0.25f) {
            VehicleDrawCache.hitFlashFilter
        } else if (envTint != null) {
            VehicleDrawCache.modulateFilterFor(baseLight)
        } else null
        drawRealisticWreckedRival(
            crashBikeSprite = if (rival.isCop) actionSprites.crashCopBike else actionSprites.crashRivalBike,
            crashRiderSprite = actionSprites.crashRider,
            isCop = rival.isCop,
            cx = cx,
            by = by,
            spriteW = spriteW,
            spriteH = spriteH,
            s = s,
            wreckTimer = rival.wreckTimer,
            fallDir = if (rival.id % 2 == 0) 1f else -1f,
            timeSec = timeSec,
            spriteAlpha = spriteAlpha,
            lightFilter = lightFilter,
            envTint = envTint
        )
        return
    }

    // Photorealistic 3D full-pose rival/cop combat strike swap (zero 3rd cartoon vector arm!)
    val swingProg = if (rival.swingAnim > 0.05f && !rival.wrecked) (1f - rival.swingAnim).coerceIn(0f, 1f) else -1f
    val useRivalPose = actionSprites != null && swingProg in 0.06f..0.88f
    val activeSprite = if (useRivalPose) {
        if (rival.isCop) actionSprites.copBatonPose else actionSprites.rivalPunchPose
    } else {
        sprite
    }
    val activeAspect = activeSprite.width.toFloat() / activeSprite.height.coerceAtLeast(1).toFloat()
    val activeW = spriteH * activeAspect
    val poseMirrorX = if (useRivalPose && rival.swingSide < 0) -1f else 1f
    val swingTorque = if (useRivalPose) {
        -rival.swingSide * sin((swingProg * Math.PI).toFloat()) * 5.2f
    } else 0f

    val deg = if (rival.wrecked) rival.wreckSpin * 57f else rival.lean * 24f + swingTorque
    rotate(degrees = deg, pivot = Offset(cx, by - spriteH * 0.16f)) {
        val baseLight = envTint ?: Color.White
        val colorFilter = when {
            rival.hitFlash > 0.25f -> VehicleDrawCache.hitFlashFilter
            rival.isCop -> if (envTint != null) VehicleDrawCache.modulateFilterFor(baseLight) else null
            rival.id % 4 == 1 -> VehicleDrawCache.rivalTintFilterFor(baseLight, 1)
            rival.id % 4 == 2 -> VehicleDrawCache.rivalTintFilterFor(baseLight, 2)
            envTint != null -> VehicleDrawCache.modulateFilterFor(baseLight)
            else -> null
        }

        // Inverted planar reflection under rival/cop bikes synced to strike pose
        if (reflectionAlpha > 0.04f && !rival.wrecked && ppm > 4.5f) {
            val reflH = (spriteH * 0.36f).coerceAtMost(70f).coerceAtLeast(1f)
            withTransform({
                scale(scaleX = poseMirrorX, scaleY = -1f, pivot = Offset(cx, by))
            }) {
                drawImage(
                    image = activeSprite,
                    dstOffset = IntOffset((cx - activeW * 0.5f).roundToInt(), (by - reflH).roundToInt()),
                    dstSize = IntSize(activeW.roundToInt().coerceAtLeast(1), reflH.roundToInt().coerceAtLeast(1)),
                    alpha = (reflectionAlpha * 0.40f * spriteAlpha).coerceIn(0f, 0.22f),
                    filterQuality = FilterQuality.Low
                )
            }
            withTransform({
                translate(left = cx - spriteW * 0.56f, top = by)
                scale(scaleX = 1f, scaleY = reflH, pivot = Offset.Zero)
            }) {
                drawRect(
                    brush = VehicleDrawCache.reflFadeRivalBrush,
                    topLeft = Offset.Zero,
                    size = Size(spriteW * 1.12f, 1f + 1f / reflH)
                )
            }
        }

        // Motion-echo frame at strike snap peak
        if (useRivalPose && swingProg in 0.14f..0.40f) {
            val ghostShift = -rival.swingSide * 4.5f * s
            withTransform({
                translate(left = ghostShift, top = -1.2f * s)
                scale(scaleX = poseMirrorX, scaleY = 1f, pivot = Offset(cx, by))
            }) {
                drawImage(
                    image = activeSprite,
                    dstOffset = IntOffset((cx - activeW * 0.5f).roundToInt(), (by - spriteH).roundToInt()),
                    dstSize = IntSize(activeW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
                    alpha = 0.22f * spriteAlpha,
                    colorFilter = colorFilter,
                    filterQuality = FilterQuality.Medium
                )
            }
        }

        withTransform({
            scale(scaleX = poseMirrorX, scaleY = 1f, pivot = Offset(cx, by))
        }) {
            drawImage(
                image = activeSprite,
                dstOffset = IntOffset((cx - activeW * 0.5f).roundToInt(), (by - spriteH).roundToInt()),
                dstSize = IntSize(activeW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
                alpha = spriteAlpha,
                colorFilter = colorFilter,
                filterQuality = FilterQuality.High
            )
        }

        // Subtle soft layered taillight glow for depth & speed readability (no hard flat dot!)
        if (!rival.isCop && !rival.wrecked) {
            val tlCenter = Offset(cx, by - spriteH * 0.64f)
            drawCircle(Color(0xFFFF2424).copy(alpha = 0.14f * spriteAlpha), spriteW * 0.26f, tlCenter)
            drawCircle(Color(0xFFFF4D4D).copy(alpha = 0.28f * spriteAlpha), spriteW * 0.12f, tlCenter)
        }

        // Regional Boss golden aura & overhead crown marker
        if (rival.isBoss && !rival.wrecked) {
            val bp = 0.72f + abs(sin(timeSec * 5.2f)) * 0.28f
            val crownY = by - spriteH * 1.12f
            drawCircle(Color(0xFFFFC300).copy(alpha = 0.22f * bp), spriteW * 0.56f, Offset(cx, by - spriteH * 0.62f))
            val crown = VehicleDrawCache.tempPath
            crown.reset()
            crown.moveTo(cx - 10f * s, crownY + 5f * s)
            crown.lineTo(cx - 12f * s, crownY - 6f * s)
            crown.lineTo(cx - 4f * s, crownY - 1f * s)
            crown.lineTo(cx, crownY - 9f * s)
            crown.lineTo(cx + 4f * s, crownY - 1f * s)
            crown.lineTo(cx + 12f * s, crownY - 6f * s)
            crown.lineTo(cx + 10f * s, crownY + 5f * s)
            crown.close()
            drawPath(crown, Color(0xFFFFD166).copy(alpha = bp))
        }

        // Police Interceptor Red/Blue Alternating Strobe Light Bar flares
        if (rival.isCop) {
            val redOn = sin(rival.sirenPhase) > 0f
            val lCol = if (redOn) Color(0xFFFF2442) else Color(0xFF2B8CFF)
            val rCol = if (redOn) Color(0xFF2B8CFF) else Color(0xFFFF2442)
            val barY = by - spriteH * 0.61f
            drawCircle(lCol.copy(alpha = 0.58f), 22f * s, Offset(cx - spriteW * 0.14f, barY))
            drawCircle(rCol.copy(alpha = 0.58f), 22f * s, Offset(cx + spriteW * 0.14f, barY))
            drawRoundRect(lCol, Offset(cx - spriteW * 0.22f, barY - 2.5f * s), Size(spriteW * 0.20f, 5f * s), CornerRadius(2f * s, 2f * s))
            drawRoundRect(rCol, Offset(cx + spriteW * 0.02f, barY - 2.5f * s), Size(spriteW * 0.20f, 5f * s), CornerRadius(2f * s, 2f * s))
        }

        // Rival telegraph danger flare
        if (rival.telegraphTimer > 0f) {
            val p = 0.65f + abs(sin(timeSec * 22f)) * 0.35f
            drawCircle(Color(0xFFFF3838).copy(alpha = 0.40f * p), 32f * s, Offset(cx, by - spriteH * 0.64f))
            drawCircle(Color(0xFFFFCF33), 21f * s, Offset(cx, by - spriteH * 0.64f), style = Stroke(width = (3f * s).coerceAtLeast(1.5f)))
        }

        if (useRivalPose) {
            drawRivalStrikeAirCut(
                swingAnim = rival.swingAnim,
                swingSide = rival.swingSide,
                isCop = rival.isCop,
                cx = cx,
                by = by,
                baseBikeW = spriteW,
                spriteH = spriteH,
                s = s,
                spriteAlpha = spriteAlpha
            )
        } else if (rival.swingAnim > 0.05f && actionSprites == null) {
            drawRivalCombatSwing(
                cx = cx,
                by = by,
                spriteW = spriteW,
                spriteH = spriteH,
                s = s,
                swingAnim = rival.swingAnim,
                swingSide = rival.swingSide,
                jacketColor = rival.jacketColor,
                isCop = rival.isCop,
                spriteAlpha = spriteAlpha,
                envTint = envTint
            )
        }
    }

    // Lock-on Targeting Reticle when inside player's combat strike reach
    if (isTargetLocked && !rival.wrecked) {
        val pulse = 1f + sin(timeSec * 10f) * 0.05f
        val half = spriteW * 0.64f * pulse
        val cy = by - spriteH * 0.56f
        val arm = 10f * s
        val retCol = if (rival.isCop) Color(0xFF4BE3FF) else Color(0xFFFFCF6E)
        val stroke = (2.8f * s).coerceIn(2f, 4f)
        drawLine(retCol, Offset(cx - half, cy - half), Offset(cx - half + arm, cy - half), stroke)
        drawLine(retCol, Offset(cx - half, cy - half), Offset(cx - half, cy - half + arm), stroke)
        drawLine(retCol, Offset(cx + half, cy - half), Offset(cx + half - arm, cy - half), stroke)
        drawLine(retCol, Offset(cx + half, cy - half), Offset(cx + half, cy - half + arm), stroke)
        drawLine(retCol, Offset(cx - half, cy + half), Offset(cx - half + arm, cy + half), stroke)
        drawLine(retCol, Offset(cx - half, cy + half), Offset(cx - half, cy + half - arm), stroke)
        drawLine(retCol, Offset(cx + half, cy + half), Offset(cx + half - arm, cy + half), stroke)
        drawLine(retCol, Offset(cx + half, cy + half), Offset(cx + half, cy + half - arm), stroke)
    }

    // Compact rival HP bar
    if (!rival.wrecked && (rival.hp < rival.maxHp || isTargetLocked)) {
        val bw = (48f * s).coerceIn(30f, 82f)
        val frac = (rival.hp.toFloat() / rival.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val barY = by - spriteH - 12f
        drawRoundRect(Color(0xD80A0D12), Offset(cx - bw * 0.5f, barY), Size(bw, 6.5f), CornerRadius(3f, 3f))
        drawRoundRect(
            brush = if (rival.isCop) VehicleDrawCache.rivalHpCopBrush else VehicleDrawCache.rivalHpRiderBrush,
            topLeft = Offset(cx - bw * 0.5f + 1f, barY + 1f),
            size = Size((bw - 2f) * frac, 4.5f),
            cornerRadius = CornerRadius(2f, 2f)
        )
    }
}

internal fun DrawScope.drawPlayerBikePro(
    cx: Float,
    groundY: Float,
    ppm: Float,
    lean: Float,
    playerY: Float,
    pitch: Float,
    drafting: Boolean,
    tireSlip: Float,
    bikeColor: Color,
    accentColor: Color,
    nitro: Boolean,
    braking: Boolean,
    crashSpin: Float,
    attackAnim: Float,
    attackSide: Int,
    attackIsKick: Boolean,
    weapon: RashWeapon,
    timeSec: Float,
    playerSprite: ImageBitmap,
    reflectionAlpha: Float = 0f,
    tempPath: Path? = null,
    envTint: Color? = null,
    actionSprites: RashActionSprites? = null,
    crashTimer: Float = 0f,
    crashDuration: Float = 1.28f,
    fallDir: Float = 1f,
    shiftFlash: Float = 0f,
    invulnTimer: Float = 0f,
    bikeSpec: com.satishkumardhule.apexrash.rash.RashBikeSpec? = null
) {
    val vClass = bikeSpec?.vehicleClass ?: com.satishkumardhule.apexrash.rash.VehicleClass.SPORTBIKE
    val hScale = bikeSpec?.heightScale ?: 1.0f
    val wScale = bikeSpec?.widthScale ?: 1.0f
    val leanMult = bikeSpec?.maxLeanMult ?: 1.0f

    // Crisp chassis-scaled height & width reflecting real vehicle proportions (Trike/ATV wide, Dirt tall, Scoot compact!)
    val spriteH = 1.50f * ppm * hScale
    val aspect = playerSprite.width.toFloat() / playerSprite.height.coerceAtLeast(1).toFloat()
    val spriteW = spriteH * aspect * (wScale / hScale).coerceIn(0.82f, 1.55f)
    val s = spriteH / 148f
    val airLiftPx = playerY * ppm * 0.85f
    val shadowScale = (1f - playerY * 0.24f).coerceIn(0.45f, 1f)
    val shadowAlpha = (0.74f - playerY * 0.22f).coerceIn(0.20f, 0.74f)

    // Directional sun-offset soft penumbra + tight grounded contact occlusion shadow under rear tire
    val pShR = (spriteW * 0.60f * shadowScale).coerceAtLeast(0.5f)
    val pShCx = cx + lean * 8f * s
    val pShCy = groundY + 1.5f * s
    val pShW = spriteW * 1.18f * shadowScale
    val pShH = 16f * s * shadowScale
    withTransform({
        translate(left = pShCx + 10f * s, top = pShCy + 2f * s)
        scale(scaleX = pShR * 1.08f, scaleY = pShR, pivot = Offset.Zero)
    }) {
        drawOval(
            brush = VehicleDrawCache.playerShadowBrush,
            topLeft = Offset(-0.52f, (-7.5f * s * shadowScale) / pShR),
            size = Size(1.04f, pShH / pShR),
            alpha = shadowAlpha * 0.42f
        )
    }
    withTransform({
        translate(left = pShCx, top = pShCy)
        scale(scaleX = pShR, scaleY = pShR, pivot = Offset.Zero)
    }) {
        drawOval(
            brush = VehicleDrawCache.playerShadowBrush,
            topLeft = Offset((cx - spriteW * 0.56f * shadowScale - pShCx) / pShR, (groundY - 7f * s * shadowScale - pShCy) / pShR),
            size = Size(pShW / pShR, pShH / pShR),
            alpha = shadowAlpha
        )
    }

    // Subtle realistic road light reflection beneath bike (brake-light red, warm exhaust amber, faint blue N2O glow)
    if (playerY < 1.2f) {
        val underglowCol = when {
            nitro -> Color(0xFF66B2FF)
            braking -> Color(0xFFD9303E)
            tireSlip > 0.36f -> Color(0xFFD97B29)
            else -> Color(0xFF1B2028)
        }
        val ugAlpha = (when {
            nitro -> 0.24f
            braking || tireSlip > 0.36f -> 0.22f
            else -> 0.08f
        }) * (1f - (playerY / 1.2f).coerceIn(0f, 1f))
        val ugW = spriteW * 1.18f * shadowScale
        val ugH = 22f * s * shadowScale
        drawOval(
            color = underglowCol.copy(alpha = ugAlpha * 0.45f),
            topLeft = Offset(cx - ugW * 0.62f, groundY - ugH * 0.62f),
            size = Size(ugW * 1.24f, ugH * 1.24f)
        )
        drawOval(
            color = underglowCol.copy(alpha = ugAlpha),
            topLeft = Offset(cx - ugW * 0.40f, groundY - ugH * 0.38f),
            size = Size(ugW * 0.80f, ugH * 0.76f)
        )
    }

    // Rear tire slip / drift smoke puffs
    if (playerY <= 0.06f && tireSlip > 0.42f) {
        val smokeAlpha = ((tireSlip - 0.38f) * 0.58f).coerceIn(0f, 0.38f)
        for (p in 0..2) {
            val phase = (timeSec * 8f + p * 0.33f) % 1f
            val sx = cx - lean * 18f * s * phase + sin(timeSec * 12f + p * 2f) * 10f * s
            val sy = groundY + phase * 16f * s
            drawCircle(
                Color(0xFFD9DEE6).copy(alpha = smokeAlpha * (1f - phase)),
                radius = (9f + phase * 20f) * s,
                center = Offset(sx, sy)
            )
        }
    }

    val cy = groundY - airLiftPx - (pitch.coerceIn(-1f, 1f) * 4.5f * s)
    if (nitro) {
        val nW = 112f * s
        val nH = 36f * s
        val nR = (maxOf(nW, nH) * 0.5f).coerceAtLeast(0.5f)
        withTransform({
            translate(left = cx, top = groundY - 8f * s + nH * 0.5f)
            scale(scaleX = nR, scaleY = nR, pivot = Offset.Zero)
        }) {
            drawOval(
                brush = VehicleDrawCache.nitroGroundBrush,
                topLeft = Offset((-nW * 0.5f) / nR, (-nH * 0.5f) / nR),
                size = Size(nW / nR, nH / nR)
            )
        }
    }

    // Subtle aerodynamic slipstream wake ribbons
    if (drafting) {
        val wakeCol = Color(0xFF8CEEFF)
        val shift = (timeSec * 12f) % 1f
        val wakeAlpha = 0.42f * (1f - shift * 0.5f)
        val wakeStroke = (2.4f * s).coerceAtLeast(1.2f)
        for (side in -1..1 step 2) {
            val wx = cx + side * (spriteW * 0.52f + shift * 14f * s)
            val wyTop = cy - spriteH * (0.86f - shift * 0.14f)
            drawLine(
                wakeCol.copy(alpha = wakeAlpha),
                Offset(wx, wyTop),
                Offset(wx + side * 10f * s, wyTop + 56f * s),
                strokeWidth = wakeStroke,
                cap = StrokeCap.Round
            )
        }
    }

    // Select active full-pose photorealistic 3D CGI strike sprite when attacking (eliminates fake vector limb overlays)
    val strikeProg = if (attackAnim > 0.03f && crashSpin == 0f) (1f - attackAnim).coerceIn(0f, 1f) else -1f
    val usePoseSprite = actionSprites != null && strikeProg in 0.05f..0.86f
    val activeSprite = if (usePoseSprite) {
        when {
            attackIsKick -> actionSprites.kickPose
            weapon == RashWeapon.CHAIN -> actionSprites.chainPose
            weapon == RashWeapon.PIPE -> actionSprites.pipePose
            else -> actionSprites.punchPose
        }
    } else {
        playerSprite
    }
    val activeAspect = activeSprite.width.toFloat() / activeSprite.height.coerceAtLeast(1).toFloat()
    val activeW = spriteH * activeAspect * (wScale / hScale).coerceIn(0.82f, 1.55f)
    val poseMirrorX = if (usePoseSprite && attackSide < 0) -1f else 1f

    // Grounded inverted planar player bike reflection kept OUTSIDE lean rotate() with smooth asphalt melt fade
    if (reflectionAlpha > 0.04f && playerY <= 0.10f && crashSpin == 0f) {
        val reflH = (spriteH * 0.36f).coerceAtMost(84f).coerceAtLeast(1f)
        withTransform({
            scale(scaleX = poseMirrorX, scaleY = -1f, pivot = Offset(cx, groundY))
        }) {
            drawImage(
                image = activeSprite,
                dstOffset = IntOffset((cx - activeW * 0.5f).roundToInt(), (groundY - reflH).roundToInt()),
                dstSize = IntSize(activeW.roundToInt().coerceAtLeast(1), reflH.roundToInt().coerceAtLeast(1)),
                alpha = (reflectionAlpha * 0.40f).coerceIn(0f, 0.22f),
                filterQuality = FilterQuality.Low
            )
        }
        withTransform({
            translate(left = cx - spriteW * 0.58f, top = groundY)
            scale(scaleX = 1f, scaleY = reflH, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = VehicleDrawCache.reflFadeBrush,
                topLeft = Offset.Zero,
                size = Size(spriteW * 1.16f, 1f + 1f / reflH)
            )
        }
    }

    // Authentic 3-phase high-side ejection with RIDERLESS sliding bike & charcoal-suited remount recovery
    if (crashTimer > 0f && actionSprites != null) {
        drawRealisticCrashPlayer(
            playerSprite = playerSprite,
            crashBikeSprite = actionSprites.crashPlayerBike,
            crashRiderSprite = actionSprites.crashRider,
            cx = cx,
            groundY = groundY,
            spriteW = spriteW,
            spriteH = spriteH,
            s = s,
            crashTimer = crashTimer,
            crashDuration = crashDuration,
            fallDir = fallDir,
            timeSec = timeSec,
            envTint = envTint
        )
        return
    }

    val strikeTorque = if (attackAnim > 0.04f && crashSpin == 0f) {
        -attackSide * sin(((1f - attackAnim).coerceIn(0f, 1f) * Math.PI).toFloat()) * (if (attackIsKick) 5.5f else 3.5f)
    } else 0f
    val deg = if (crashSpin != 0f) crashSpin * 58f else lean * 28f * leanMult + strikeTorque
    rotate(degrees = deg, pivot = Offset(cx, cy - spriteH * 0.10f)) {
        // Sculpted 2.5D shaded vehicle class hardware layered seamlessly behind rider/chassis
        val metalDark = Color(0xFF191F29)
        val metalMid = Color(0xFF475366)
        val metalSpec = Color(0xFFB5C2D4)
        val paintHi = lerp(bikeColor, Color.White, 0.28f)
        val paintShade = lerp(bikeColor, Color.Black, 0.48f)

        fun drawTreadedWheel(wx: Float, wy: Float, tw: Float, th: Float, knobby: Boolean) {
            val safeTw = tw.coerceAtLeast(1f)
            withTransform({
                translate(left = wx, top = wy)
                scale(scaleX = safeTw, scaleY = 1f, pivot = Offset.Zero)
            }) {
                drawRoundRect(
                    brush = VehicleDrawCache.tireBrush,
                    topLeft = Offset.Zero,
                    size = Size(1f, th),
                    cornerRadius = CornerRadius(0.28f, tw * 0.28f)
                )
            }
            val ribs = if (knobby) 5 else 4
            val stepY = th / (ribs + 1)
            val ribStroke = (if (knobby) 2.2f else 1.4f) * s
            val ribDrop = if (knobby) 1.6f * s else 0.8f * s
            for (r in 1..ribs) {
                val ry = wy + r * stepY
                drawLine(
                    color = Color(0xFF07080B),
                    start = Offset(wx + tw * 0.15f, ry),
                    end = Offset(wx + tw * 0.85f, ry + ribDrop),
                    strokeWidth = ribStroke,
                    cap = StrokeCap.Round
                )
            }
            // Sidewall metallic rim bevel
            drawRoundRect(
                color = Color(0xFF6B7787).copy(alpha = 0.55f),
                topLeft = Offset(wx + tw * 0.16f, wy + th * 0.18f),
                size = Size(tw * 0.68f, th * 0.64f),
                cornerRadius = CornerRadius(tw * 0.20f, tw * 0.20f),
                style = Stroke(width = (1.1f * s).coerceAtLeast(0.8f))
            )
        }

        when (vClass) {
            com.satishkumardhule.apexrash.rash.VehicleClass.TRIKE -> {
                val tireW = spriteW * 0.23f
                val tireH = spriteH * 0.34f
                val lx = cx - spriteW * 0.44f
                val rx = cx + spriteW * 0.44f - tireW
                val ty = cy - tireH * 0.92f
                // CNC billet rear diff axle + swingarm crossbeam
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(metalSpec, metalMid, metalDark), ty + tireH * 0.40f, ty + tireH * 0.56f),
                    topLeft = Offset(cx - spriteW * 0.33f, ty + tireH * 0.42f),
                    size = Size(spriteW * 0.66f, 6.5f * s),
                    cornerRadius = CornerRadius(3f * s, 3f * s)
                )
                drawTreadedWheel(lx, ty, tireW, tireH, knobby = false)
                drawTreadedWheel(rx, ty, tireW, tireH, knobby = false)
                // Sculpted curved wheel arch fenders with specular top crest
                val fenderBrush = Brush.verticalGradient(listOf(paintHi, bikeColor, paintShade), ty - 5f * s, ty + tireH * 0.28f)
                for (idx in 0..1) {
                    val fx = (if (idx == 0) lx else rx) - tireW * 0.08f
                    drawRoundRect(
                        brush = fenderBrush,
                        topLeft = Offset(fx, ty - 4f * s),
                        size = Size(tireW * 1.16f, tireH * 0.28f),
                        cornerRadius = CornerRadius(5f * s, 5f * s)
                    )
                    drawLine(accentColor.copy(alpha = 0.85f), Offset(fx + 3f * s, ty - 1.5f * s), Offset(fx + tireW * 1.10f, ty - 1.5f * s), (1.4f * s).coerceAtLeast(1f))
                }
            }
            com.satishkumardhule.apexrash.rash.VehicleClass.QUAD_ATV -> {
                val tireW = spriteW * 0.23f
                val tireH = spriteH * 0.38f
                val lx = cx - spriteW * 0.48f
                val rx = cx + spriteW * 0.48f - tireW
                val ty = cy - tireH * 0.94f
                drawTreadedWheel(lx, ty, tireW, tireH, knobby = true)
                drawTreadedWheel(rx, ty, tireW, tireH, knobby = true)
                // Slanted molded mudguard flares
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(paintHi, bikeColor, paintShade), ty - tireH * 0.14f, ty + tireH * 0.16f),
                    topLeft = Offset(cx - spriteW * 0.45f, ty - tireH * 0.10f),
                    size = Size(spriteW * 0.90f, tireH * 0.24f),
                    cornerRadius = CornerRadius(6f * s, 6f * s)
                )
                // Tubular steel rear utility rack with cross-struts
                val rackY = ty - tireH * 0.15f
                drawRoundRect(
                    color = Color(0xFF1F2733),
                    topLeft = Offset(cx - spriteW * 0.47f, rackY),
                    size = Size(spriteW * 0.94f, 6.5f * s),
                    cornerRadius = CornerRadius(3f * s, 3f * s),
                    style = Stroke(width = (2.2f * s).coerceAtLeast(1.2f))
                )
                drawLine(accentColor.copy(alpha = 0.88f), Offset(cx - spriteW * 0.45f, rackY + 3f * s), Offset(cx + spriteW * 0.45f, rackY + 3f * s), (2.2f * s).coerceAtLeast(1.2f), StrokeCap.Round)
            }
            com.satishkumardhule.apexrash.rash.VehicleClass.CRUISER -> {
                val bagW = spriteW * 0.22f
                val bagH = (spriteH * 0.26f).coerceAtLeast(1f)
                val byBag = cy - spriteH * 0.48f
                val bagCorner = 5.5f * s
                for (side in -1..1 step 2) {
                    val bx = if (side < 0) cx - spriteW * 0.43f else cx + spriteW * 0.43f - bagW
                    // Contoured leather saddlebag body + flap bevel + metallic chrome buckle clasp
                    withTransform({
                        translate(left = bx, top = byBag)
                        scale(scaleX = 1f, scaleY = bagH, pivot = Offset.Zero)
                    }) {
                        drawRoundRect(
                            brush = VehicleDrawCache.leatherBagBrush,
                            topLeft = Offset.Zero,
                            size = Size(bagW, 1f),
                            cornerRadius = CornerRadius(bagCorner, bagCorner / bagH)
                        )
                    }
                    drawRoundRect(
                        color = Color(0xFF5A473E).copy(alpha = 0.55f),
                        topLeft = Offset(bx + 1.5f * s, byBag + 1.5f * s),
                        size = Size(bagW - 3f * s, bagH * 0.42f),
                        cornerRadius = CornerRadius(4f * s, 4f * s),
                        style = Stroke(width = (1.1f * s).coerceAtLeast(0.8f))
                    )
                    drawRoundRect(
                        brush = VehicleDrawCache.buckleBrush,
                        topLeft = Offset(bx + bagW * 0.36f, byBag + bagH * 0.36f),
                        size = Size(bagW * 0.28f, bagH * 0.16f),
                        cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
                    )
                    // Chrome cannon exhaust pipe with dark hollow bore
                    val ex = cx + side * spriteW * 0.30f
                    val ey = cy - spriteH * 0.21f
                    drawCircle(
                        brush = Brush.radialGradient(listOf(Color(0xFFF8FAFC), Color(0xFF94A3B8), Color(0xFF334155)), Offset(ex, ey), 7.2f * s),
                        radius = 7.2f * s,
                        center = Offset(ex, ey)
                    )
                    drawCircle(Color(0xFF090B10), 4.0f * s, Offset(ex, ey))
                }
            }
            com.satishkumardhule.apexrash.rash.VehicleClass.INTERCEPTOR -> {
                val py = cy - spriteH * 0.51f
                val ph = (spriteH * 0.16f).coerceAtLeast(1f)
                val pCorner = 4f * s
                // Hard-shell molded pursuit saddle panniers + lightbar housing
                for (side in -1..1 step 2) {
                    val px = if (side < 0) cx - spriteW * 0.42f else cx + spriteW * 0.20f
                    val pw = spriteW * 0.22f
                    withTransform({
                        translate(left = px, top = py)
                        scale(scaleX = 1f, scaleY = ph, pivot = Offset.Zero)
                    }) {
                        drawRoundRect(
                            brush = VehicleDrawCache.pannierBrush,
                            topLeft = Offset.Zero,
                            size = Size(pw, 1f),
                            cornerRadius = CornerRadius(pCorner, pCorner / ph)
                        )
                    }
                    drawLine(Color(0xFFE2E8F0).copy(alpha = 0.72f), Offset(px + 2f * s, py + 3f * s), Offset(px + pw - 2f * s, py + 3f * s), (1.3f * s).coerceAtLeast(1f))
                }
                val barY = cy - spriteH * 0.55f
                drawRoundRect(Color(0xFF0D131D), Offset(cx - spriteW * 0.33f, barY - 4f * s), Size(spriteW * 0.66f, 8f * s), CornerRadius(3f * s, 3f * s))
                val strobeOn = sin(timeSec * 16f) > 0f
                val strobeLeft = if (strobeOn) Color(0xFFFF2442) else Color(0xFF3B82F6)
                val strobeRight = if (strobeOn) Color(0xFF3B82F6) else Color(0xFFFF2442)
                drawCircle(strobeLeft.copy(alpha = 0.62f), 8.5f * s, Offset(cx - spriteW * 0.22f, barY))
                drawCircle(strobeRight.copy(alpha = 0.62f), 8.5f * s, Offset(cx + spriteW * 0.22f, barY))
                drawRoundRect(strobeLeft, Offset(cx - spriteW * 0.30f, barY - 2.4f * s), Size(spriteW * 0.24f, 4.8f * s), CornerRadius(2f * s, 2f * s))
                drawRoundRect(strobeRight, Offset(cx + spriteW * 0.06f, barY - 2.4f * s), Size(spriteW * 0.24f, 4.8f * s), CornerRadius(2f * s, 2f * s))
            }
            com.satishkumardhule.apexrash.rash.VehicleClass.DIRT_BIKE -> {
                // High-mount rally ducktail fender & side number plates
                val fy = cy - spriteH * 0.57f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(paintHi, accentColor, paintShade), fy, fy + 8f * s),
                    topLeft = Offset(cx - spriteW * 0.16f, fy),
                    size = Size(spriteW * 0.32f, 7.5f * s),
                    cornerRadius = CornerRadius(3.5f * s, 3.5f * s)
                )
            }
            com.satishkumardhule.apexrash.rash.VehicleClass.SUPER_SCOOTER -> {
                // Gloss-shaded touring tail-box with red reflector strip
                val tyBox = cy - spriteH * 0.58f
                val twBox = spriteW * 0.46f
                val thBox = spriteH * 0.17f
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(paintHi, bikeColor, paintShade), tyBox, tyBox + thBox),
                    topLeft = Offset(cx - twBox * 0.5f, tyBox),
                    size = Size(twBox, thBox),
                    cornerRadius = CornerRadius(7f * s, 7f * s)
                )
                drawRoundRect(
                    color = Color(0xFFFF3852).copy(alpha = 0.85f),
                    topLeft = Offset(cx - twBox * 0.32f, tyBox + thBox * 0.58f),
                    size = Size(twBox * 0.64f, 3.2f * s),
                    cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
                )
            }
            else -> Unit
        }

        val isCustomBody = vClass == com.satishkumardhule.apexrash.rash.VehicleClass.BICYCLE ||
            vClass == com.satishkumardhule.apexrash.rash.VehicleClass.E_BIKE ||
            vClass == com.satishkumardhule.apexrash.rash.VehicleClass.TRUCK
        val invulnPulse = if (invulnTimer > 0f && (sin(timeSec * 22f) > 0f)) 0.68f else 1f

        if (isCustomBody) {
            when (vClass) {
                com.satishkumardhule.apexrash.rash.VehicleClass.BICYCLE -> drawPlayerBicycleRear(
                    cx = cx,
                    cy = cy,
                    w = spriteW,
                    h = spriteH,
                    s = s,
                    bikeColor = bikeColor,
                    accentColor = accentColor,
                    timeSec = timeSec,
                    braking = braking,
                    nitro = nitro,
                    lean = lean,
                    invulnAlpha = invulnPulse
                )
                com.satishkumardhule.apexrash.rash.VehicleClass.E_BIKE -> drawPlayerEBikeRear(
                    cx = cx,
                    cy = cy,
                    w = spriteW,
                    h = spriteH,
                    s = s,
                    bikeColor = bikeColor,
                    accentColor = accentColor,
                    timeSec = timeSec,
                    braking = braking,
                    nitro = nitro,
                    lean = lean,
                    invulnAlpha = invulnPulse
                )
                else -> drawPlayerTruckRear(
                    cx = cx,
                    cy = cy,
                    w = spriteW,
                    h = spriteH,
                    s = s,
                    bikeColor = bikeColor,
                    accentColor = accentColor,
                    timeSec = timeSec,
                    braking = braking,
                    nitro = nitro,
                    rpm = if (shiftFlash > 0.2f) 0.98f else 0.72f,
                    isFreightRig = bikeSpec?.id == 15,
                    invulnAlpha = invulnPulse
                )
            }
        } else {
            // Dual Nitro afterburner cones with hot blue-white combustion core & exhaust shock diamonds
            if (nitro) {
                val flicker = 0.88f + abs(sin(timeSec * 31f)) * 0.28f
                val outerFlame = tempPath ?: VehicleDrawCache.tempPath
                for (side in -1..1 step 2) {
                    val ox = side * spriteW * 0.125f
                    val exY = cy - spriteH * 0.50f
                    val flameLen = 58f * s * flicker
                    outerFlame.reset()
                    outerFlame.moveTo(cx + ox - 8.2f * s, exY)
                    outerFlame.lineTo(cx + ox + 8.2f * s, exY)
                    outerFlame.lineTo(cx + ox, exY + flameLen)
                    outerFlame.close()
                    drawPath(outerFlame, VehicleDrawCache.nitroFlameBrush)
                    outerFlame.reset()
                    outerFlame.moveTo(cx + ox - 3.6f * s, exY + 1f * s)
                    outerFlame.lineTo(cx + ox + 3.6f * s, exY + 1f * s)
                    outerFlame.lineTo(cx + ox, exY + flameLen * 0.56f)
                    outerFlame.close()
                    drawPath(outerFlame, Color(0xFFEBFBFF).copy(alpha = 0.86f))
                    val diamondY1 = exY + (13f + (timeSec * 96f % 18f)) * s
                    val diamondY2 = exY + (28f + (timeSec * 96f % 18f)) * s
                    drawCircle(Color(0xFFFF9A38).copy(alpha = 0.56f), 4.4f * s, Offset(cx + ox, diamondY2))
                    drawCircle(Color(0xFF8CC8FF).copy(alpha = 0.72f), 4.0f * s, Offset(cx + ox, diamondY1))
                    drawCircle(Color(0xFFFFFFFF).copy(alpha = 0.90f), 2.4f * s, Offset(cx + ox, diamondY1))
                }
            }

            // Studio 3D CGI transparent bike + rider tinted smoothly into the active track's sunlight & vehicle class livery
            val effectiveTint = envTint ?: bikeColor.copy(alpha = 1f)
            val playerLightFilter = if (vClass == com.satishkumardhule.apexrash.rash.VehicleClass.SPORTBIKE && bikeSpec?.id == 0) {
                envTint?.let { VehicleDrawCache.modulateFilterFor(it) }
            } else {
                val mixCol = androidx.compose.ui.graphics.lerp(effectiveTint, bikeColor, 0.22f)
                ColorFilter.tint(mixCol, BlendMode.Modulate)
            }
            if (usePoseSprite && strikeProg in 0.14f..0.38f) {
                val ghostShift = -attackSide * 5.5f * s
                withTransform({
                    translate(left = ghostShift, top = -1.5f * s)
                    scale(scaleX = poseMirrorX, scaleY = 1f, pivot = Offset(cx, cy))
                }) {
                    drawImage(
                        image = activeSprite,
                        dstOffset = IntOffset((cx - activeW * 0.5f).roundToInt(), (cy - spriteH).roundToInt()),
                        dstSize = IntSize(activeW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
                        alpha = 0.20f * invulnPulse,
                        colorFilter = playerLightFilter,
                        filterQuality = FilterQuality.Medium
                    )
                }
            }
            withTransform({
                scale(scaleX = poseMirrorX, scaleY = 1f, pivot = Offset(cx, cy))
            }) {
                drawImage(
                    image = activeSprite,
                    dstOffset = IntOffset((cx - activeW * 0.5f).roundToInt(), (cy - spriteH).roundToInt()),
                    dstSize = IntSize(activeW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
                    alpha = invulnPulse,
                    colorFilter = playerLightFilter,
                    filterQuality = FilterQuality.High
                )
            }

            if (shiftFlash > 0.22f && !nitro) {
                val popA = ((shiftFlash - 0.22f) / 0.78f).coerceIn(0f, 1f)
                for (side in -1..1 step 2) {
                    val ox = side * spriteW * 0.125f
                    val exY = cy - spriteH * 0.50f
                    drawCircle(Color(0xFFFF7A18).copy(alpha = 0.58f * popA), (13f * popA) * s, Offset(cx + ox, exY))
                    drawCircle(Color(0xFFFFF4C7).copy(alpha = 0.85f * popA), (6.5f * popA) * s, Offset(cx + ox, exY))
                }
            }

            if (braking) {
                val tl = Offset(cx, cy - spriteH * 0.675f)
                drawCircle(Color(0xFFFF1A1A).copy(alpha = 0.28f), spriteW * 0.44f, tl)
                drawCircle(Color(0xFFFF3838).copy(alpha = 0.62f), spriteW * 0.19f, tl)
                drawCircle(Color(0xFFFFC2C2).copy(alpha = 0.55f), spriteW * 0.08f, tl)
                val rotorPt = Offset(cx + 2.5f * s, cy - spriteH * 0.24f)
                drawCircle(Color(0xFFFF5A1F).copy(alpha = 0.42f), 9.5f * s, rotorPt)
                drawCircle(Color(0xFFFFD18A).copy(alpha = 0.50f), 4.2f * s, rotorPt)
                drawOval(
                    color = Color(0xFFFF2438).copy(alpha = if (reflectionAlpha > 0.1f) 0.26f else 0.13f),
                    topLeft = Offset(cx - spriteW * 0.48f, cy - 4f * s),
                    size = Size(spriteW * 0.96f, 18f * s)
                )
            } else if (nitro) {
                for (side in -1..1 step 2) {
                    val ox = side * spriteW * 0.125f
                    drawCircle(Color(0xFF7BE8FF).copy(alpha = 0.85f), 6.8f * s, Offset(cx + ox, cy - spriteH * 0.50f))
                }
                drawOval(
                    color = Color(0xFF66B2FF).copy(alpha = 0.16f),
                    topLeft = Offset(cx - spriteW * 0.42f, cy - 4f * s),
                    size = Size(spriteW * 0.84f, 16f * s)
                )
            }
        }

        // Subtle aerodynamic strike air-cut trail (or graceful fallback if poses omitted in tests/previews)
        if (usePoseSprite) {
            drawCombatStrikeAirCut(
                strikeProg = strikeProg,
                attackSide = attackSide,
                attackIsKick = attackIsKick,
                weapon = weapon,
                cx = cx,
                cy = cy,
                baseBikeW = spriteW,
                spriteH = spriteH,
                s = s,
                accentColor = accentColor
            )
        } else if (attackAnim > 0.03f && actionSprites == null) {
            drawRealCombatLimb(
                attackAnim = attackAnim,
                attackSide = attackSide,
                attackIsKick = attackIsKick,
                weapon = weapon,
                cx = cx,
                cy = cy,
                spriteW = spriteW,
                spriteH = spriteH,
                s = s,
                accentColor = accentColor,
                envTint = envTint
            )
        }
    }
}
