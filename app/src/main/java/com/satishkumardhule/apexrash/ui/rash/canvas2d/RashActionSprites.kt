package com.satishkumardhule.apexrash.ui.rash.canvas2d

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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.satishkumardhule.apexrash.rash.RashWeapon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Bundled crash rider sprite + high-craft articulated combat & crash rendering.
 */
internal class RashActionSprites(
    val kickPose: ImageBitmap,
    val punchPose: ImageBitmap,
    val pipePose: ImageBitmap,
    val chainPose: ImageBitmap,
    val crashRider: ImageBitmap,
    val crashPlayerBike: ImageBitmap,
    val crashRivalBike: ImageBitmap,
    val crashCopBike: ImageBitmap,
    val rivalPunchPose: ImageBitmap,
    val copBatonPose: ImageBitmap
)

private fun easeOutCubic(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    val inv = 1f - t
    return 1f - inv * inv * inv
}

private fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun applyEnv(col: Color, envTint: Color?): Color =
    if (envTint != null) {
        Color(
            red = (col.red * envTint.red).coerceIn(0f, 1f),
            green = (col.green * envTint.green).coerceIn(0f, 1f),
            blue = (col.blue * envTint.blue).coerceIn(0f, 1f),
            alpha = col.alpha
        )
    } else col

private object ActionDrawCache {
    val scratchPath = Path()
    val darkContourStroke = Stroke(width = 2.4f, join = StrokeJoin.Round)
    val shadowBrush = Brush.radialGradient(
        listOf(Color.Black, Color.Transparent),
        center = Offset.Zero,
        radius = 1f
    )

    private var lastEnvTint: Color = Color.Unspecified
    private var hasCachedEnv: Boolean = false
    private var cachedLightFilter: ColorFilter? = null
    private var cachedSuitFilter: ColorFilter = ColorFilter.tint(Color(0xFF6B7078), BlendMode.Modulate)
    private var cachedCopRiderFilter: ColorFilter = ColorFilter.tint(Color(0.45f, 0.55f, 0.82f), BlendMode.Modulate)

    private fun ensureEnv(envTint: Color?) {
        val key = envTint ?: Color.Unspecified
        if (hasCachedEnv && key == lastEnvTint) return
        hasCachedEnv = true
        lastEnvTint = key
        cachedLightFilter = envTint?.let { ColorFilter.tint(it, BlendMode.Modulate) }
        val suitTint = envTint?.let {
            Color(
                red = (it.red * 0.44f).coerceIn(0.18f, 0.55f),
                green = (it.green * 0.45f).coerceIn(0.18f, 0.55f),
                blue = (it.blue * 0.48f).coerceIn(0.20f, 0.58f)
            )
        } ?: Color(0xFF6B7078)
        cachedSuitFilter = ColorFilter.tint(suitTint, BlendMode.Modulate)
        val base = envTint ?: Color.White
        cachedCopRiderFilter = ColorFilter.tint(
            Color(base.red * 0.45f, base.green * 0.55f, base.blue * 0.82f),
            BlendMode.Modulate
        )
    }

    fun lightFilterFor(envTint: Color?): ColorFilter? {
        ensureEnv(envTint)
        return cachedLightFilter
    }

    fun suitFilterFor(envTint: Color?): ColorFilter {
        ensureEnv(envTint)
        return cachedSuitFilter
    }

    fun copRiderFilterFor(envTint: Color?): ColorFilter {
        ensureEnv(envTint)
        return cachedCopRiderFilter
    }
}

private fun DrawScope.drawShadowOval(cx: Float, top: Float, w: Float, h: Float, alpha: Float) {
    val r = (maxOf(w, h) * 0.5f).coerceAtLeast(0.5f)
    val cy = top + h * 0.5f
    withTransform({
        translate(left = cx, top = cy)
        scale(scaleX = r, scaleY = r, pivot = Offset.Zero)
    }) {
        drawOval(
            brush = ActionDrawCache.shadowBrush,
            topLeft = Offset((-w * 0.5f) / r, (-h * 0.5f) / r),
            size = Size(w / r, h / r),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }
}

/**
 * Draws a tapered 2.5D leather limb segment connecting [start] -> [end] with directional
 * ridge highlights, fold shadow, and racing suit accent piping.
 */
private fun DrawScope.drawLeatherLimbSegment(
    start: Offset,
    end: Offset,
    rStart: Float,
    rEnd: Float,
    suitDark: Color,
    suitBase: Color,
    suitLit: Color,
    accent: Color,
    alpha: Float,
    drawPiping: Boolean = true
) {
    val dx = end.x - start.x
    val dy = end.y - start.y
    val len = hypot(dx, dy).coerceAtLeast(1f)
    val nx = -dy / len
    val ny = dx / len

    val bodyPath = ActionDrawCache.scratchPath
    bodyPath.reset()
    bodyPath.moveTo(start.x + nx * rStart, start.y + ny * rStart)
    bodyPath.lineTo(end.x + nx * rEnd, end.y + ny * rEnd)
    bodyPath.lineTo(end.x - nx * rEnd, end.y - ny * rEnd)
    bodyPath.lineTo(start.x - nx * rStart, start.y - ny * rStart)
    bodyPath.close()
    // Outer contour bevel shadow
    drawPath(
        path = bodyPath,
        color = suitDark.copy(alpha = alpha),
        style = ActionDrawCache.darkContourStroke
    )
    // Shaded cylindrical leather fill (lit from upper-back)
    drawPath(
        path = bodyPath,
        brush = Brush.linearGradient(
            0.0f to suitLit.copy(alpha = alpha),
            0.48f to suitBase.copy(alpha = alpha),
            1.0f to suitDark.copy(alpha = alpha),
            start = Offset(start.x + nx * rStart, start.y + ny * rStart),
            end = Offset(end.x - nx * rEnd, end.y - ny * rEnd)
        )
    )
    // Joint end caps
    drawCircle(suitBase.copy(alpha = alpha), rStart * 0.96f, start)
    drawCircle(suitBase.copy(alpha = alpha), rEnd * 0.95f, end)

    // Top specular leather crease
    drawLine(
        color = suitLit.copy(alpha = 0.55f * alpha),
        start = Offset(start.x + nx * rStart * 0.42f, start.y + ny * rStart * 0.42f),
        end = Offset(end.x + nx * rEnd * 0.42f, end.y + ny * rEnd * 0.42f),
        strokeWidth = (rEnd * 0.28f).coerceAtLeast(1.2f),
        cap = StrokeCap.Round
    )

    // Subtle orange/bike-matched racing piping strip along outer ridge
    if (drawPiping) {
        drawLine(
            color = accent.copy(alpha = 0.78f * alpha),
            start = Offset(start.x + nx * rStart * 0.72f, start.y + ny * rStart * 0.72f),
            end = Offset(end.x + nx * rEnd * 0.72f, end.y + ny * rEnd * 0.72f),
            strokeWidth = (rEnd * 0.16f).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Draws a sculpted armored moto boot oriented along [kickDirDeg] (side-on 3/4 view).
 */
private fun DrawScope.drawArmoredMotoBoot(
    ankle: Offset,
    kickDirDeg: Float,
    sideF: Float,
    scale: Float,
    accent: Color,
    alpha: Float,
    envTint: Color?
) {
    val bootLeather = applyEnv(Color(0xFF1A1E26), envTint)
    val bootLit = applyEnv(Color(0xFF394250), envTint)
    val bootDark = applyEnv(Color(0xFF0A0C10), envTint)
    val steel = applyEnv(Color(0xFFB5C0CD), envTint)
    val steelBright = applyEnv(Color(0xFFE6EEF6), envTint)

    withTransform({
        translate(left = ankle.x, top = ankle.y)
        scale(scaleX = sideF, scaleY = 1f, pivot = Offset.Zero)
        rotate(degrees = kickDirDeg, pivot = Offset.Zero)
    }) {
        // Tapered ankle-to-toe boot profile
        val bootW = 24f * scale
        val bootH = 14.5f * scale

        // Ground-facing tread sole (thick notched rubber)
        val solePath = ActionDrawCache.scratchPath
        solePath.reset()
        solePath.moveTo(-4f * scale, 4.2f * scale)
        solePath.lineTo(bootW * 0.92f, 3.6f * scale)
        solePath.lineTo(bootW * 0.98f, 6.2f * scale)
        solePath.lineTo(bootW * 0.42f, 6.6f * scale)
        solePath.lineTo(bootW * 0.25f, 5.2f * scale)
        solePath.lineTo(-5f * scale, 6.8f * scale)
        solePath.close()
        drawPath(solePath, Color(0xFF08090C).copy(alpha = alpha))

        // Main boot upper + reinforced heel & toe box
        val upperPath = ActionDrawCache.scratchPath
        upperPath.reset()
        upperPath.moveTo(-5.5f * scale, -6.5f * scale)
        upperPath.lineTo(5.5f * scale, -5.0f * scale)
        upperPath.lineTo(13.5f * scale, -1.2f * scale)
        upperPath.quadraticTo(bootW * 1.05f, -0.5f * scale, bootW * 0.95f, 4.0f * scale)
        upperPath.lineTo(-4.5f * scale, 4.5f * scale)
        upperPath.lineTo(-6.2f * scale, 0.5f * scale)
        upperPath.close()
        drawPath(
            path = upperPath,
            brush = Brush.verticalGradient(
                0f to bootLit.copy(alpha = alpha),
                0.55f to bootLeather.copy(alpha = alpha),
                1f to bootDark.copy(alpha = alpha)
            )
        )
        drawPath(
            path = upperPath,
            color = bootDark.copy(alpha = 0.85f * alpha),
            style = Stroke(width = (1.5f * scale).coerceAtLeast(1f), join = StrokeJoin.Round)
        )

        // Brushed steel toe-slider armor cap
        drawRoundRect(
            brush = Brush.linearGradient(listOf(steelBright.copy(alpha = alpha), steel.copy(alpha = alpha))),
            topLeft = Offset(bootW * 0.58f, -0.4f * scale),
            size = Size(bootW * 0.38f, 4.0f * scale),
            cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
        )

        // Molded heel counter & accent stripe
        drawRoundRect(
            color = bootLit.copy(alpha = 0.9f * alpha),
            topLeft = Offset(-5.5f * scale, -3.5f * scale),
            size = Size(6.5f * scale, 7.5f * scale),
            cornerRadius = CornerRadius(2f * scale, 2f * scale)
        )
        drawLine(
            color = steelBright.copy(alpha = 0.8f * alpha),
            start = Offset(-1f * scale, -3.2f * scale),
            end = Offset(7.5f * scale, -1.6f * scale),
            strokeWidth = (1.7f * scale).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
        drawLine(
            color = accent.copy(alpha = 0.85f * alpha),
            start = Offset(-3.5f * scale, -5.2f * scale),
            end = Offset(4.5f * scale, -4.0f * scale),
            strokeWidth = (1.5f * scale).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * Draws a clenched carbon-knuckle armored riding glove at [wrist].
 */
private fun DrawScope.drawArmoredFist(
    wrist: Offset,
    fistDirDeg: Float,
    sideF: Float,
    scale: Float,
    accent: Color,
    alpha: Float,
    envTint: Color?
) {
    val gloveDark = applyEnv(Color(0xFF14181F), envTint)
    val gloveLit = applyEnv(Color(0xFF343D4B), envTint)
    val carbon = applyEnv(Color(0xFF232832), envTint)
    val carbonSpec = applyEnv(Color(0xFFB5C3D4), envTint)

    withTransform({
        translate(left = wrist.x, top = wrist.y)
        scale(scaleX = sideF, scaleY = 1f, pivot = Offset.Zero)
        rotate(degrees = fistDirDeg, pivot = Offset.Zero)
    }) {
        // Gauntlet wrist cuff + Velcro strap
        drawRoundRect(
            color = gloveDark.copy(alpha = alpha),
            topLeft = Offset(-5.5f * scale, -5.8f * scale),
            size = Size(8.0f * scale, 11.4f * scale),
            cornerRadius = CornerRadius(2.4f * scale, 2.4f * scale)
        )
        drawLine(
            color = accent.copy(alpha = 0.85f * alpha),
            start = Offset(-1.8f * scale, -4.6f * scale),
            end = Offset(-1.8f * scale, 4.6f * scale),
            strokeWidth = (1.6f * scale).coerceAtLeast(1f),
            cap = StrokeCap.Round
        )

        // Clenched fist body
        drawRoundRect(
            brush = Brush.verticalGradient(
                0f to gloveLit.copy(alpha = alpha),
                0.6f to gloveDark.copy(alpha = alpha),
                1f to Color(0xFF090B0F).copy(alpha = alpha)
            ),
            topLeft = Offset(1.0f * scale, -6.8f * scale),
            size = Size(13.5f * scale, 12.6f * scale),
            cornerRadius = CornerRadius(4.2f * scale, 4.2f * scale)
        )
        // Wrapped thumb guard on lower edge
        drawRoundRect(
            color = gloveLit.copy(alpha = 0.92f * alpha),
            topLeft = Offset(1.8f * scale, 2.5f * scale),
            size = Size(9.0f * scale, 4.2f * scale),
            cornerRadius = CornerRadius(2.0f * scale, 2.0f * scale)
        )

        // Molded 4-ridge carbon-fiber knuckle shell
        drawRoundRect(
            color = carbon.copy(alpha = alpha),
            topLeft = Offset(8.0f * scale, -6.4f * scale),
            size = Size(6.4f * scale, 11.2f * scale),
            cornerRadius = CornerRadius(3.0f * scale, 3.0f * scale)
        )
        for (k in 0..3) {
            val ky = (-4.5f + k * 2.8f) * scale
            drawCircle(
                color = carbonSpec.copy(alpha = 0.65f * alpha),
                radius = 1.15f * scale,
                center = Offset(12.2f * scale, ky)
            )
        }
    }
}

/**
 * Draws a subtle aerodynamic air-cut motion streak near the extended boot/fist/weapon tip
 * during peak snap frames (paired with the photorealistic 3D CGI pose sprite).
 */
internal fun DrawScope.drawCombatStrikeAirCut(
    strikeProg: Float,
    attackSide: Int,
    attackIsKick: Boolean,
    weapon: RashWeapon,
    cx: Float,
    cy: Float,
    baseBikeW: Float,
    spriteH: Float,
    s: Float,
    accentColor: Color
) {
    if (strikeProg !in 0.12f..0.44f) return
    val u = ((strikeProg - 0.12f) / 0.32f).coerceIn(0f, 1f)
    val fade = sin(u * PI.toFloat()).coerceIn(0f, 1f)
    val sideF = if (attackSide >= 0) 1f else -1f
    val arcColor = when {
        attackIsKick -> accentColor
        weapon == RashWeapon.FISTS -> Color(0xFFF1F5F9)
        else -> weapon.accent
    }
    val tipX = cx + sideF * (baseBikeW * (if (attackIsKick) 0.92f else if (weapon == RashWeapon.CHAIN) 1.05f else 0.78f))
    val tipY = cy - spriteH * (if (attackIsKick) 0.44f else 0.70f)
    val path = ActionDrawCache.scratchPath
    path.reset()
    path.moveTo(tipX - sideF * 28f * s, tipY - 20f * s)
    path.quadraticTo(tipX + sideF * 8f * s, tipY - 6f * s, tipX + sideF * 14f * s, tipY + 18f * s)
    drawPath(
        path = path,
        color = arcColor.copy(alpha = 0.28f * fade),
        style = Stroke(width = (3.4f * s).coerceAtLeast(1.4f), cap = StrokeCap.Round)
    )
    drawPath(
        path = path,
        color = Color.White.copy(alpha = 0.18f * fade),
        style = Stroke(width = (1.5f * s).coerceAtLeast(0.8f), cap = StrokeCap.Round)
    )
}

/**
 * Fallback procedural combat limb renderer when full-pose sprites are unavailable.
 */
internal fun DrawScope.drawRealCombatLimb(
    attackAnim: Float,
    attackSide: Int,
    attackIsKick: Boolean,
    weapon: RashWeapon,
    cx: Float,
    cy: Float,
    spriteW: Float,
    spriteH: Float,
    s: Float,
    accentColor: Color,
    envTint: Color?
) {
    if (attackAnim <= 0.03f) return
    val p = (1f - attackAnim).coerceIn(0f, 1f) // 0 = chamber start, 1 = complete return
    val sideF = if (attackSide >= 0) 1f else -1f

    // Matched matte charcoal leather palette echoing img_char_player_bike.png
    val suitDark = applyEnv(Color(0xFF0C0F14), envTint)
    val suitBase = applyEnv(Color(0xFF1F242D), envTint)
    val suitLit = applyEnv(Color(0xFF3E4654), envTint)
    val trimAccent = applyEnv(accentColor, envTint)

    // 4-stage biomechanical melee envelope: quick chamber -> explosive snap -> recoil hold -> peg/bar return
    val ext: Float
    val chamberLift: Float
    val isSnapPeak: Boolean
    val fadeAlpha: Float
    when {
        p < 0.14f -> {
            val u = smoothStep(p / 0.14f)
            ext = 0.08f + 0.14f * u
            chamberLift = u
            isSnapPeak = false
            fadeAlpha = smoothStep((p / 0.06f).coerceIn(0f, 1f))
        }
        p < 0.38f -> {
            val u = easeOutCubic((p - 0.14f) / 0.24f)
            ext = 0.22f + 0.84f * u
            chamberLift = 1f - u * 0.45f
            isSnapPeak = u > 0.38f
            fadeAlpha = 1f
        }
        p < 0.58f -> {
            val u = (p - 0.38f) / 0.20f
            val weightBounce = sin(u * PI.toFloat()) * (if (weapon == RashWeapon.PIPE) 0.11f else 0.06f)
            ext = 1.06f - weightBounce
            chamberLift = 0.55f - u * 0.20f
            isSnapPeak = u < 0.38f
            fadeAlpha = 1f
        }
        else -> {
            val u = smoothStep((p - 0.58f) / 0.42f)
            ext = (1f - u)
            chamberLift = 0.35f * (1f - u)
            isSnapPeak = false
            fadeAlpha = (1f - smoothStep(((u - 0.42f) / 0.58f).coerceIn(0f, 1f))).coerceIn(0f, 1f)
        }
    }
    if (fadeAlpha <= 0.03f) return

    if (attackIsKick) {
        // Subtle seat/peg shadow occlusion while leg lifts off the rearset so there is NO duplicate boot!
        val pegMaskAlpha = (ext * 1.35f).coerceIn(0f, 0.72f) * fadeAlpha
        if (pegMaskAlpha > 0.05f) {
            drawOval(
                color = applyEnv(Color(0xFF101319), envTint).copy(alpha = pegMaskAlpha),
                topLeft = Offset(
                    cx + sideF * spriteW * 0.26f - spriteW * 0.14f,
                    cy - spriteH * 0.44f
                ),
                size = Size(spriteW * 0.28f, spriteH * 0.23f)
            )
        }

        // Exact rider pelvis/hip origin
        val hip = Offset(cx + sideF * spriteW * 0.21f, cy - spriteH * 0.44f)

        // Two-segment leg FK: knee chambers outward/up, then snaps wide toward opponent's fairing
        val thighReachX = (14f + 22f * ext) * s
        val thighDropY = (-10f * chamberLift + 4f * ext) * s
        val knee = Offset(hip.x + sideF * thighReachX, hip.y + thighDropY)

        // Lower leg unfolds sharply from tight knee bend into extended side boot
        val shinLen = (15f + 27f * ext) * s
        val shinAngleRad = (-0.42f + 0.56f * ext) // downward tucked -> crisp outward horizontal
        val ankle = Offset(
            knee.x + sideF * cos(shinAngleRad) * shinLen,
            knee.y + sin(shinAngleRad) * shinLen * 0.55f
        )

        // Aerodynamic boot trajectory smear ribbon at snap peak
        if (isSnapPeak) {
            val arcAlpha = (0.42f * (1f - (p - 0.18f).coerceAtLeast(0f) * 2.2f)).coerceIn(0f, 0.42f)
            if (arcAlpha > 0.03f) {
                val trailPath = ActionDrawCache.scratchPath
                trailPath.reset()
                trailPath.moveTo(hip.x + sideF * 18f * s, hip.y - 10f * s)
                trailPath.quadraticTo(
                    knee.x + sideF * 14f * s, knee.y - 12f * s,
                    ankle.x + sideF * 20f * s, ankle.y + 1f * s
                )
                drawPath(
                    path = trailPath,
                    color = trimAccent.copy(alpha = arcAlpha),
                    style = Stroke(width = (5.5f * s).coerceAtLeast(2f), cap = StrokeCap.Round)
                )
            }
        }

        // 1. Sculpted Armored Thigh
        drawLeatherLimbSegment(
            start = hip,
            end = knee,
            rStart = 9.5f * s,
            rEnd = 7.8f * s,
            suitDark = suitDark,
            suitBase = suitBase,
            suitLit = suitLit,
            accent = trimAccent,
            alpha = fadeAlpha
        )
        // 2. Sculpted Shin Guard
        drawLeatherLimbSegment(
            start = knee,
            end = ankle,
            rStart = 7.2f * s,
            rEnd = 5.4f * s,
            suitDark = suitDark,
            suitBase = suitBase,
            suitLit = suitLit,
            accent = trimAccent,
            alpha = fadeAlpha,
            drawPiping = false
        )
        // 3. Molded TPU Knee Slider Armor Puck
        drawCircle(suitDark.copy(alpha = fadeAlpha), 7.8f * s, knee)
        drawCircle(trimAccent.copy(alpha = 0.90f * fadeAlpha), 5.6f * s, Offset(knee.x + sideF * 1.2f * s, knee.y))
        drawCircle(Color.White.copy(alpha = 0.45f * fadeAlpha), 2.1f * s, Offset(knee.x + sideF * 1.8f * s, knee.y - 1.5f * s))

        // 4. Heavy Armored Combat Boot at ankle tip
        val bootRotDeg = atan2((ankle.y - knee.y).toDouble(), ((ankle.x - knee.x) * sideF).toDouble()).toFloat() * (180f / PI.toFloat())
        drawArmoredMotoBoot(
            ankle = ankle,
            kickDirDeg = bootRotDeg * 0.45f - 6f,
            sideF = sideF,
            scale = s * (0.94f + 0.14f * ext),
            accent = trimAccent,
            alpha = fadeAlpha,
            envTint = envTint
        )
    } else {
        // Exact rider shoulder socket on outer upper torso
        val shoulder = Offset(cx + sideF * spriteW * 0.25f, cy - spriteH * 0.72f)

        // Foreshortened rear-view haymaker/cross kinematics:
        // Elbow draws back cleanly, then snaps wide along a heavy horizontal arc
        val upperLen = (11f + 16f * ext) * s
        val elbowYOff = (7f * (1f - ext) - 4f * chamberLift + 2f * ext) * s
        val elbow = Offset(shoulder.x + sideF * upperLen, shoulder.y + elbowYOff)

        val foreLen = (10f + 24f * ext) * s
        val foreDropY = (5f * (1f - ext) - 5f * ext) * s
        val wrist = Offset(elbow.x + sideF * foreLen, elbow.y + foreDropY)

        // Sweeping fist / weapon motion arc
        if (isSnapPeak) {
            val arcCol = if (weapon == RashWeapon.FISTS) trimAccent else weapon.accent
            val arcAlpha = (0.44f * (1f - (p - 0.16f).coerceAtLeast(0f) * 2.1f)).coerceIn(0f, 0.44f)
            if (arcAlpha > 0.03f) {
                val tipReach = when (weapon) {
                    RashWeapon.PIPE -> 38f * s
                    RashWeapon.CHAIN -> 42f * s
                    RashWeapon.FISTS -> 12f * s
                }
                val arcPath = ActionDrawCache.scratchPath
                arcPath.reset()
                arcPath.moveTo(shoulder.x + sideF * 14f * s, shoulder.y + 12f * s)
                arcPath.quadraticTo(
                    elbow.x + sideF * (8f * s + tipReach * 0.4f), elbow.y - 16f * s,
                    wrist.x + sideF * tipReach, wrist.y - 2f * s
                )
                drawPath(
                    path = arcPath,
                    color = arcCol.copy(alpha = arcAlpha),
                    style = Stroke(width = (5.0f * s).coerceAtLeast(2f), cap = StrokeCap.Round)
                )
            }
        }

        // 1. Upper Arm + 2. Forearm Gauntlet
        drawLeatherLimbSegment(
            start = shoulder,
            end = elbow,
            rStart = 7.4f * s,
            rEnd = 6.2f * s,
            suitDark = suitDark,
            suitBase = suitBase,
            suitLit = suitLit,
            accent = trimAccent,
            alpha = fadeAlpha
        )
        drawLeatherLimbSegment(
            start = elbow,
            end = wrist,
            rStart = 6.0f * s,
            rEnd = 5.0f * s,
            suitDark = suitDark,
            suitBase = suitBase,
            suitLit = suitLit,
            accent = trimAccent,
            alpha = fadeAlpha
        )
        // Shoulder & Elbow Armor Cups hiding socket seams cleanly
        drawCircle(suitBase.copy(alpha = fadeAlpha), 7.8f * s, shoulder)
        drawCircle(suitLit.copy(alpha = 0.65f * fadeAlpha), 5.6f * s, Offset(shoulder.x, shoulder.y - 1.5f * s))
        drawCircle(suitDark.copy(alpha = fadeAlpha), 6.2f * s, elbow)
        drawCircle(suitLit.copy(alpha = 0.85f * fadeAlpha), 4.0f * s, elbow)

        val fistScale = s * (0.94f + 0.14f * ext)
        val armAngleDeg = atan2((wrist.y - elbow.y).toDouble(), ((wrist.x - elbow.x) * sideF).toDouble()).toFloat() * (180f / PI.toFloat())

        // 3. Weapon or Clenched Carbon-Knuckle Fist
        when (weapon) {
            RashWeapon.PIPE -> {
                val pipeAngle = armAngleDeg - 18f + 30f * ext
                withTransform({
                    translate(left = wrist.x, top = wrist.y)
                    scale(scaleX = sideF, scaleY = 1f, pivot = Offset.Zero)
                    rotate(degrees = pipeAngle, pivot = Offset.Zero)
                }) {
                    val pipeLen = 44f * s
                    val pipeR = 3.2f * s
                    // Machined brushed steel pipe cylinder
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            0f to applyEnv(Color(0xFF434B57), envTint).copy(alpha = fadeAlpha),
                            0.32f to applyEnv(Color(0xFFF0F5FA), envTint).copy(alpha = fadeAlpha),
                            0.68f to applyEnv(Color(0xFF8C97A6), envTint).copy(alpha = fadeAlpha),
                            1f to applyEnv(Color(0xFF282E38), envTint).copy(alpha = fadeAlpha),
                            startY = -pipeR,
                            endY = pipeR
                        ),
                        topLeft = Offset(-6f * s, -pipeR),
                        size = Size(pipeLen + 6f * s, pipeR * 2f),
                        cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
                    )
                    // Knurled grip handle behind glove + bore mouth
                    drawRoundRect(
                        color = Color(0xFF14161A).copy(alpha = fadeAlpha),
                        topLeft = Offset(-6f * s, -pipeR * 1.15f),
                        size = Size(12f * s, pipeR * 2.3f),
                        cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
                    )
                    drawCircle(Color(0xFF0A0C10).copy(alpha = fadeAlpha), pipeR * 0.65f, Offset(pipeLen, 0f))
                }
                drawArmoredFist(wrist, pipeAngle * 0.35f, sideF, fistScale, trimAccent, fadeAlpha, envTint)
            }
            RashWeapon.CHAIN -> {
                drawArmoredFist(wrist, armAngleDeg * 0.5f, sideF, fistScale, trimAccent, fadeAlpha, envTint)
                // Articulated 7-link heavy roller chain whipping dynamically behind wrist angle
                val steelLink = applyEnv(Color(0xFF6B7685), envTint)
                val steelSpec = applyEnv(Color(0xFFDDE5EE), envTint)
                val pinGold = applyEnv(Color(0xFFD4A857), envTint)
                val linkStep = 7.4f * s
                val whipLag = sin((p * 2.4f).coerceIn(0f, 1f) * PI.toFloat())
                var prevPt = Offset(wrist.x + sideF * 4f * s, wrist.y)
                for (lk in 0 until 7) {
                    val tFrac = (lk + 1) / 7f
                    val curlY = sin(tFrac * 3.1f + p * 5f) * 8f * s * whipLag + tFrac * tFrac * 10f * s * (1f - ext * 0.6f)
                    val curPt = Offset(
                        wrist.x + sideF * (6f * s + (lk + 1) * linkStep * (0.55f + 0.50f * ext)),
                        wrist.y + curlY
                    )
                    val ang = atan2((curPt.y - prevPt.y).toDouble(), (curPt.x - prevPt.x).toDouble()).toFloat() * (180f / PI.toFloat())
                    val mid = Offset((prevPt.x + curPt.x) * 0.5f, (prevPt.y + curPt.y) * 0.5f)
                    rotate(degrees = ang, pivot = mid) {
                        drawRoundRect(
                            color = Color(0xFF0E1117).copy(alpha = fadeAlpha),
                            topLeft = Offset(mid.x - 4.4f * s, mid.y - 2.6f * s),
                            size = Size(8.8f * s, 5.2f * s),
                            cornerRadius = CornerRadius(2.4f * s, 2.4f * s)
                        )
                        drawRoundRect(
                            color = steelLink.copy(alpha = fadeAlpha),
                            topLeft = Offset(mid.x - 3.8f * s, mid.y - 2.1f * s),
                            size = Size(7.6f * s, 4.2f * s),
                            cornerRadius = CornerRadius(2.0f * s, 2.0f * s),
                            style = Stroke(width = (1.5f * s).coerceAtLeast(1f))
                        )
                        drawCircle(steelSpec.copy(alpha = 0.8f * fadeAlpha), 1.0f * s, Offset(mid.x - 1.8f * s, mid.y))
                        drawCircle(pinGold.copy(alpha = 0.9f * fadeAlpha), 1.0f * s, Offset(mid.x + 1.8f * s, mid.y))
                    }
                    prevPt = curPt
                }
            }
            RashWeapon.FISTS -> {
                drawArmoredFist(
                    wrist = wrist,
                    fistDirDeg = armAngleDeg * 0.4f,
                    sideF = sideF,
                    scale = fistScale * 1.12f,
                    accent = trimAccent,
                    alpha = fadeAlpha,
                    envTint = envTint
                )
            }
        }
    }
}

/**
 * Renders a compact articulated leather arm & fist/baton swing for rival racers and police cops.
 */
internal fun DrawScope.drawRivalCombatSwing(
    cx: Float,
    by: Float,
    spriteW: Float,
    spriteH: Float,
    s: Float,
    swingAnim: Float,
    swingSide: Int,
    jacketColor: Color,
    isCop: Boolean,
    spriteAlpha: Float,
    envTint: Color?
) {
    if (swingAnim <= 0.04f) return
    val p = (1f - swingAnim).coerceIn(0f, 1f)
    val sideF = if (swingSide >= 0) 1f else -1f
    val ext = when {
        p < 0.25f -> easeOutCubic(p / 0.25f)
        p < 0.60f -> 1f - sin(((p - 0.25f) / 0.35f) * PI.toFloat()) * 0.08f
        else -> (1f - smoothStep((p - 0.60f) / 0.40f))
    }
    val suitBase = applyEnv(if (isCop) Color(0xFF1A2842) else jacketColor, envTint)
    val suitDark = lerp(suitBase, Color.Black, 0.48f)
    val suitLit = lerp(suitBase, Color.White, 0.26f)
    val shoulder = Offset(cx + sideF * spriteW * 0.24f, by - spriteH * 0.70f)
    val elbow = Offset(shoulder.x + sideF * (10f + 12f * ext) * s, shoulder.y + 4f * s * (1f - ext))
    val wrist = Offset(elbow.x + sideF * (8f + 18f * ext) * s, elbow.y - 3f * s * ext)

    val a = spriteAlpha * (1f - ((p - 0.70f) / 0.30f).coerceIn(0f, 1f))
    drawLeatherLimbSegment(shoulder, elbow, 5.5f * s, 4.6f * s, suitDark, suitBase, suitLit, Color(0xFFFFB74D), a, drawPiping = false)
    drawLeatherLimbSegment(elbow, wrist, 4.6f * s, 3.8f * s, suitDark, suitBase, suitLit, Color(0xFFFFB74D), a, drawPiping = false)
    if (isCop) {
        withTransform({
            translate(left = wrist.x, top = wrist.y)
            scale(scaleX = sideF, scaleY = 1f, pivot = Offset.Zero)
            rotate(degrees = -12f + 22f * ext, pivot = Offset.Zero)
        }) {
            drawRoundRect(
                color = Color(0xFF182235).copy(alpha = a),
                topLeft = Offset(-2f * s, -2.0f * s),
                size = Size(24f * s, 4.0f * s),
                cornerRadius = CornerRadius(1.5f * s, 1.5f * s)
            )
            drawCircle(Color(0xFF4BE3FF).copy(alpha = 0.85f * a), 2.5f * s, Offset(21f * s, 0f))
        }
    }
    drawArmoredFist(wrist, 0f, sideF, s * 0.78f, if (isCop) Color(0xFF4BE3FF) else Color(0xFFFFB74D), a, envTint)
}

/**
 * Subtle aerodynamic air-cut motion trail near a rival or police baton swing tip.
 */
internal fun DrawScope.drawRivalStrikeAirCut(
    swingAnim: Float,
    swingSide: Int,
    isCop: Boolean,
    cx: Float,
    by: Float,
    baseBikeW: Float,
    spriteH: Float,
    s: Float,
    spriteAlpha: Float
) {
    val prog = (1f - swingAnim).coerceIn(0f, 1f)
    if (prog !in 0.14f..0.48f) return
    val u = ((prog - 0.14f) / 0.34f).coerceIn(0f, 1f)
    val fade = sin(u * PI.toFloat()).coerceIn(0f, 1f) * spriteAlpha
    val sideF = if (swingSide >= 0) 1f else -1f
    val arcColor = if (isCop) Color(0xFF4BE3FF) else Color(0xFFFFB74D)
    val tipX = cx + sideF * (baseBikeW * (if (isCop) 0.94f else 0.78f))
    val tipY = by - spriteH * 0.70f
    val arcPath = ActionDrawCache.scratchPath
    arcPath.reset()
    arcPath.moveTo(tipX - sideF * 22f * s, tipY - 16f * s)
    arcPath.quadraticTo(tipX + sideF * 6f * s, tipY - 4f * s, tipX + sideF * 11f * s, tipY + 14f * s)
    drawPath(
        path = arcPath,
        color = arcColor.copy(alpha = 0.28f * fade),
        style = Stroke(width = (3.0f * s).coerceAtLeast(1.2f), cap = StrokeCap.Round)
    )
}

/**
 * 4-Phase physically grounded motorcycle crash & natural remount recovery:
 *  - Phase 1 (0.00..0.24): Lowside tip-out — riderless bike drops onto side throwing sparks; rider rolls clear.
 *  - Phase 2 (0.24..0.52): Asphalt skid & dust settle — riderless bike & charcoal-suited rider decelerate side-by-side.
 *  - Phase 3 (0.52..0.78): Staggered remount — rider steps onto pegs and seamlessly crossfades onto upright bike.
 *  - Phase 4 (0.78..1.00): Saddle settle & launch roll — crisp suspension dip straight into throttle control.
 */
internal fun DrawScope.drawRealisticCrashPlayer(
    playerSprite: ImageBitmap,
    crashBikeSprite: ImageBitmap,
    crashRiderSprite: ImageBitmap,
    cx: Float,
    groundY: Float,
    spriteW: Float,
    spriteH: Float,
    s: Float,
    crashTimer: Float,
    crashDuration: Float,
    fallDir: Float,
    timeSec: Float,
    envTint: Color?
) {
    val dur = crashDuration.coerceAtLeast(0.65f)
    val t = ((dur - crashTimer) / dur).coerceIn(0f, 1f)
    val lightFilter = ActionDrawCache.lightFilterFor(envTint)
    // Tint crash rider suit to match #78's matte dark charcoal leather
    val playerSuitFilter = ActionDrawCache.suitFilterFor(envTint)

    // 1. Heavy motorcycle kinematics: drop onto side -> skid flat with friction chatter -> lifted upright
    val bikeTiltDeg: Float
    val bikeSlideX: Float
    val bikeBounceY: Float
    val showSparks: Boolean
    val showDust: Boolean
    when {
        t < 0.24f -> {
            val u = easeOutCubic(t / 0.24f)
            bikeTiltDeg = fallDir * 72f * u
            bikeSlideX = -fallDir * 24f * s * u
            bikeBounceY = sin(u * PI.toFloat()) * 4f * s
            showSparks = u > 0.30f
            showDust = u > 0.45f
        }
        t < 0.52f -> {
            val u = (t - 0.24f) / 0.28f
            val chatter = sin(timeSec * 32f) * 2.0f * (1f - u)
            bikeTiltDeg = fallDir * (72f + chatter)
            bikeSlideX = -fallDir * (24f + 16f * easeOutCubic(u)) * s
            bikeBounceY = 0f
            showSparks = u < 0.78f
            showDust = true
        }
        t < 0.80f -> {
            val u = (t - 0.52f) / 0.28f
            val lift = smoothStep(u)
            val heaveDip = sin(u * PI.toFloat()) * 3.5f * s
            bikeTiltDeg = fallDir * 72f * (1f - lift)
            bikeSlideX = -fallDir * 40f * s * (1f - lift)
            bikeBounceY = -heaveDip
            showSparks = false
            showDust = u < 0.45f
        }
        else -> {
            val u = (t - 0.80f) / 0.20f
            val dip = sin(u * PI.toFloat()) * 6f * s * (1f - u * 0.45f)
            val microAlign = sin(u * PI.toFloat()) * exp(-u * 2.6f) * 4.5f
            bikeTiltDeg = fallDir * microAlign
            bikeSlideX = 0f
            bikeBounceY = dip
            showSparks = false
            showDust = false
        }
    }

    val bikeX = cx + bikeSlideX
    val bikeGroundY = groundY + bikeBounceY

    // Ground contact occlusion shadow following bike width as it tips onto its side
    val shadowSpread = 1f + (abs(bikeTiltDeg) / 72f) * 0.34f
    drawShadowOval(
        cx = bikeX,
        top = groundY - 8f * s,
        w = spriteW * 1.04f * shadowSpread,
        h = 16f * s,
        alpha = 0.68f
    )

    // Sliding friction dust puffs & metallic spark streak
    if (showDust) {
        for (d in 0..2) {
            val ph = ((timeSec * 4.2f + d * 0.34f) % 1f)
            drawCircle(
                color = Color(0xFFC2C8D0).copy(alpha = (1f - ph) * 0.26f),
                radius = (11f + ph * 22f) * s,
                center = Offset(bikeX - fallDir * (ph * 40f * s), groundY - ph * 14f * s)
            )
        }
    }
    if (showSparks) {
        val sparkBaseX = bikeX + fallDir * spriteW * 0.26f
        val sparkBaseY = groundY - 3f * s
        for (k in 0..5) {
            val phase = ((timeSec * 14f + k * 0.31f) % 1f)
            val sx = sparkBaseX - fallDir * (phase * 58f * s)
            val sy = sparkBaseY - abs(sin(k * 1.7f + timeSec * 16f)) * (12f + phase * 18f) * s
            val len = (9f + (k % 3) * 6f) * s
            val spCol = if (k % 3 == 0) Color(0xFFFFFFFF) else if (k % 2 == 0) Color(0xFFFFCF5C) else Color(0xFFFF7A26)
            drawLine(
                color = spCol.copy(alpha = (1f - phase) * 0.86f),
                start = Offset(sx, sy),
                end = Offset(sx + fallDir * len, sy + 1.5f * s),
                strokeWidth = (2.4f - phase * 1.2f).coerceAtLeast(1f) * s,
                cap = StrokeCap.Round
            )
        }
    }

    // Riderless motorcycle during slide (t < 0.62), seamlessly crossfading into mounted rider as they remount (0.62..0.76)
    val mountedBlend = smoothStep(((t - 0.62f) / 0.14f).coerceIn(0f, 1f))
    rotate(degrees = bikeTiltDeg, pivot = Offset(bikeX, bikeGroundY - spriteH * 0.12f)) {
        if (mountedBlend < 0.98f) {
            drawImage(
                image = crashBikeSprite,
                dstOffset = IntOffset((bikeX - spriteW * 0.5f).roundToInt(), (bikeGroundY - spriteH).roundToInt()),
                dstSize = IntSize(spriteW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
                alpha = 1f - mountedBlend,
                colorFilter = lightFilter,
                filterQuality = FilterQuality.High
            )
        }
        if (mountedBlend > 0.02f) {
            drawImage(
                image = playerSprite,
                dstOffset = IntOffset((bikeX - spriteW * 0.5f).roundToInt(), (bikeGroundY - spriteH).roundToInt()),
                dstSize = IntSize(spriteW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
                alpha = mountedBlend,
                colorFilter = lightFilter,
                filterQuality = FilterQuality.High
            )
        }
    }

    // 2. Rider separation ONLY during slide-out & ground recovery — steps naturally up onto the pegs (never duplicates!)
    val riderAspect = crashRiderSprite.width.toFloat() / crashRiderSprite.height.coerceAtLeast(1).toFloat()
    val riderH = spriteH * 0.66f
    val riderW = riderH * riderAspect

    val riderX: Float
    val riderLiftPx: Float
    val riderRotDeg: Float
    val riderAlpha: Float
    when {
        t < 0.28f -> {
            val u = t / 0.28f
            val e = easeOutCubic(u)
            riderX = cx + fallDir * (10f + 32f * e) * s
            riderLiftPx = sin(u * PI.toFloat()) * spriteH * 0.24f
            riderRotDeg = fallDir * (58f * e)
            riderAlpha = smoothStep((t / 0.08f).coerceIn(0f, 1f))
        }
        t < 0.52f -> {
            val u = (t - 0.28f) / 0.24f
            val e = easeOutCubic(u)
            riderX = cx + fallDir * (42f + 8f * e) * s
            riderLiftPx = (1f - e) * spriteH * 0.04f
            riderRotDeg = fallDir * (58f - 28f * e)
            riderAlpha = 1f
        }
        t < 0.72f -> {
            val u = (t - 0.52f) / 0.20f
            val step = smoothStep(u)
            riderX = cx + fallDir * (50f * (1f - step)) * s
            riderLiftPx = sin(u * PI.toFloat()) * spriteH * 0.16f
            riderRotDeg = fallDir * (30f * (1f - step))
            riderAlpha = (1f - mountedBlend).coerceIn(0f, 1f)
        }
        else -> {
            riderX = cx
            riderLiftPx = 0f
            riderRotDeg = 0f
            riderAlpha = 0f
        }
    }

    if (riderAlpha > 0.04f) {
        val rShScale = (1f - (riderLiftPx / (spriteH * 1.4f))).coerceIn(0.55f, 1f)
        drawShadowOval(
            cx = riderX,
            top = groundY - 6f * s,
            w = riderW * 0.88f * rShScale,
            h = 12f * s,
            alpha = 0.58f * rShScale * riderAlpha
        )

        val rCenterY = groundY - riderLiftPx - riderH * 0.44f
        withTransform({
            translate(left = riderX, top = rCenterY)
            scale(scaleX = fallDir, scaleY = 1f, pivot = Offset.Zero)
            rotate(degrees = riderRotDeg * fallDir, pivot = Offset.Zero)
        }) {
            drawImage(
                image = crashRiderSprite,
                dstOffset = IntOffset((-riderW * 0.5f).roundToInt(), (-riderH * 0.5f).roundToInt()),
                dstSize = IntSize(riderW.roundToInt().coerceAtLeast(1), riderH.roundToInt().coerceAtLeast(1)),
                alpha = riderAlpha,
                colorFilter = playerSuitFilter,
                filterQuality = FilterQuality.High
            )
        }
    }
}

/**
 * Separated riderless sliding bike + tumbling airborne rider for knocked-down rivals & cops!
 */
internal fun DrawScope.drawRealisticWreckedRival(
    crashBikeSprite: ImageBitmap,
    crashRiderSprite: ImageBitmap,
    isCop: Boolean,
    cx: Float,
    by: Float,
    spriteW: Float,
    spriteH: Float,
    s: Float,
    wreckTimer: Float,
    fallDir: Float,
    timeSec: Float,
    spriteAlpha: Float,
    lightFilter: ColorFilter?,
    envTint: Color?
) {
    // wreckTimer counts down from 3.2 -> 0.0
    val elapsed = (3.2f - wreckTimer).coerceIn(0f, 3.2f)
    val t = (elapsed / 1.45f).coerceIn(0f, 1f)

    // Sliding riderless bike settles rapidly onto its side (~84 deg) throwing sparks
    val bikeEase = easeOutCubic((t / 0.35f).coerceIn(0f, 1f))
    val bikeDeg = fallDir * 84f * bikeEase
    val bikeX = cx - fallDir * 22f * s * bikeEase

    if (t < 0.72f) {
        for (k in 0..3) {
            val ph = ((timeSec * 12f + k * 0.33f) % 1f)
            drawLine(
                Color(0xFFFFB74D).copy(alpha = (1f - ph) * spriteAlpha * 0.85f),
                Offset(bikeX + fallDir * spriteW * 0.25f - fallDir * ph * 34f * s, by - 4f * s - ph * 14f * s),
                Offset(bikeX + fallDir * spriteW * 0.25f - fallDir * ph * 22f * s, by - 3f * s - ph * 10f * s),
                strokeWidth = (2.0f * s).coerceAtLeast(1f),
                cap = StrokeCap.Round
            )
        }
    }

    rotate(degrees = bikeDeg, pivot = Offset(bikeX, by - spriteH * 0.14f)) {
        drawImage(
            image = crashBikeSprite,
            dstOffset = IntOffset((bikeX - spriteW * 0.5f).roundToInt(), (by - spriteH).roundToInt()),
            dstSize = IntSize(spriteW.roundToInt().coerceAtLeast(1), spriteH.roundToInt().coerceAtLeast(1)),
            alpha = spriteAlpha,
            colorFilter = lightFilter,
            filterQuality = FilterQuality.High
        )
    }

    // Separated rival/cop rider launched into parabolic tumble & asphalt slide
    val riderFilter = if (isCop) ActionDrawCache.copRiderFilterFor(envTint) else lightFilter

    val rAspect = crashRiderSprite.width.toFloat() / crashRiderSprite.height.coerceAtLeast(1).toFloat()
    val rH = spriteH * 0.70f
    val rW = rH * rAspect
    val rX = cx + fallDir * (14f + 46f * easeOutCubic(t)) * s
    val rLift = when {
        t < 0.42f -> sin((t / 0.42f) * PI.toFloat()) * spriteH * 0.68f
        t < 0.74f -> sin(((t - 0.42f) / 0.32f) * PI.toFloat()) * spriteH * 0.22f
        else -> 0f
    }
    val rRot = fallDir * (220f * easeOutCubic(t))
    val rShScale = (1f - rLift / (spriteH * 1.4f)).coerceIn(0.45f, 1f)

    drawShadowOval(
        cx = rX,
        top = by - 5f * s,
        w = rW * 0.90f * rShScale,
        h = 10f * s,
        alpha = 0.55f * rShScale * spriteAlpha
    )
    withTransform({
        translate(left = rX, top = by - rLift - rH * 0.46f)
        scale(scaleX = fallDir, scaleY = 1f, pivot = Offset.Zero)
        rotate(degrees = rRot * fallDir, pivot = Offset.Zero)
    }) {
        drawImage(
            image = crashRiderSprite,
            dstOffset = IntOffset((-rW * 0.5f).roundToInt(), (-rH * 0.5f).roundToInt()),
            dstSize = IntSize(rW.roundToInt().coerceAtLeast(1), rH.roundToInt().coerceAtLeast(1)),
            alpha = spriteAlpha,
            colorFilter = riderFilter,
            filterQuality = FilterQuality.High
        )
    }
}
