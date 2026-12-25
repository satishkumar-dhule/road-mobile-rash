package com.example.ui.rash.gl

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.rash.RashCameraView
import com.example.rash.RashCatalog
import com.example.rash.RashUiState
import com.example.rash.RashWeapon
import com.example.ui.rash.drawFirstPersonCockpit
import com.example.ui.rash.drawWeatherParticles
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Super-optimized native OpenGL ES 3D surface for Apex Rash:
 * - Opaque RGB888 EGL surface (no expensive RGBA window alpha compositor pass!)
 * - Smart internal resolution scaling capped near 720p for silky 60 FPS on emulators
 * - Crisp foreground Compose overlay rendering HIGH-IMPACT boot kicks, armored fist punches,
 *   whipping steel chain links, heavy chrome pipe swings, weather streaks, and cockpit HUD!
 */
@Composable
fun RashGlSurface(
    state: RashUiState,
    onSteerDrag: (Float) -> Unit,
    onSteerRelease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val res = context.resources
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { RashGlRenderer(context.applicationContext) }
    val kickBmp = remember { ImageBitmap.imageResource(res, R.drawable.img_action_kick) }
    val punchBmp = remember { ImageBitmap.imageResource(res, R.drawable.img_action_punch) }
    val chainBmp = remember { ImageBitmap.imageResource(res, R.drawable.img_action_chain) }
    val pipeBmp = remember { ImageBitmap.imageResource(res, R.drawable.img_action_pipe) }
    val glView = remember {
        RashGlTextureView(
            context = context,
            renderer = renderer,
            maxBufferWidthPx = 540
        )
    }

    val chevronPath = remember { Path() }
    val vignetteTunnelBrush = remember {
        Brush.radialGradient(
            0.0f to Color.Transparent,
            0.66f to Color.Transparent,
            1.0f to Color(0xFF04060A).copy(alpha = 0.72f)
        )
    }
    val vignetteNormalBrush = remember {
        Brush.radialGradient(
            0.0f to Color.Transparent,
            0.66f to Color.Transparent,
            1.0f to Color(0xFF04060A).copy(alpha = 0.24f)
        )
    }
    val horizonBloomBrush = remember {
        Brush.radialGradient(
            0.0f to Color(0xFFFFD98A).copy(alpha = 0.08f),
            0.55f to Color(0xFFFFA84A).copy(alpha = 0.02f),
            1.0f to Color.Transparent
        )
    }
    val slowMoBrush = remember {
        Brush.radialGradient(
            0.0f to Color.Transparent,
            0.64f to Color.Transparent,
            1.0f to Color(0xFF04070D)
        )
    }

    renderer.stateSnapshot = state

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    val track = RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    val biome = track.biome
    val playerBike = RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()

    Box(modifier = modifier) {
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = true)
                        // Never hijack touches from bottom thumb controls!
                        if (down.position.y > size.height * 0.72f) return@awaitEachGesture
                        val startX = down.position.x
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val fullRange = w * 0.24f
                        while (true) {
                            val ev = awaitPointerEvent()
                            val change = ev.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                onSteerRelease()
                                break
                            }
                            val raw = ((change.position.x - startX) / fullRange).coerceIn(-1f, 1f)
                            val steer = if (abs(raw) < 0.04f) 0f else raw
                            onSteerDrag(steer)
                        }
                    }
                }
        ) {
            val w = size.width
            val h = size.height
            if (w < 10f || h < 10f) return@Canvas
            val calmMult = if (state.calmMode) 0.15f else 1.0f

            // Weather atmosphere
            drawWeatherParticles(w, h, biome.weather, state.playerSpeed, state.playerLean, state.raceTimeSec, state.inTunnel)

            // Cinema optical lens vignette (softly grounds corners without obscuring gameplay)
            drawRect(
                brush = if (state.inTunnel) vignetteTunnelBrush else vignetteNormalBrush,
                size = size
            )

            // Subtle sunlit anamorphic lens bokeh rings along the sky axis during daytime
            if (!biome.isNight && !state.inTunnel && !state.calmMode) {
                val sunScreenX = w * (0.5f + state.skyOffset * 0.08f).coerceIn(0.22f, 0.78f)
                val sunScreenY = h * 0.24f
                val drift = sin(state.raceTimeSec * 0.8f) * 8f
                drawCircle(
                    color = biome.sunColor.copy(alpha = 0.045f),
                    radius = min(w, h) * 0.055f,
                    center = Offset(sunScreenX + (w * 0.5f - sunScreenX) * 0.45f + drift, sunScreenY + h * 0.14f)
                )
                drawCircle(
                    color = Color(0xFF7BE8FF).copy(alpha = 0.032f),
                    radius = min(w, h) * 0.032f,
                    center = Offset(sunScreenX + (w * 0.5f - sunScreenX) * 0.85f - drift * 0.7f, sunScreenY + h * 0.25f)
                )
            }

            // High-speed radial streaks (NFS 6 sunlit golden amber by day, cyan on nitro)
            if (state.playerSpeed > 132f || state.isNitroActive || state.drafting) {
                val intensity = (when {
                    state.isNitroActive -> 0.58f
                    state.drafting -> 0.42f
                    else -> ((state.playerSpeed - 132f) / 95f).coerceIn(0f, 0.34f)
                }) * calmMult
                val lineColor = when {
                    state.isNitroActive -> Color(0xFF7BE8FF)
                    !biome.isNight -> Color(0xFFFFD68A)
                    else -> Color.White
                }
                val cx = w * 0.5f
                val cy = h * 0.42f
                val count = if (state.isNitroActive) 16 else if (state.drafting) 12 else 9
                val phase = state.raceTimeSec * 14f
                for (k in 0 until count) {
                    val ang = k * (2.0 * Math.PI / count)
                    val inner = min(w, h) * (0.30f + ((phase + k * 0.7f) % 0.14f))
                    val outer = maxOf(w, h) * 0.88f
                    drawLine(
                        color = lineColor.copy(alpha = intensity * (0.30f + (k % 3) * 0.18f)),
                        start = Offset(cx + cos(ang).toFloat() * inner, cy + sin(ang).toFloat() * inner),
                        end = Offset(cx + cos(ang).toFloat() * outer, cy + sin(ang).toFloat() * outer),
                        strokeWidth = if (state.isNitroActive) 2.2f else 1.4f
                    )
                }
                // Subtle warm golden-hour horizon bloom for sunlit speed rush
                if (!biome.isNight && !state.inTunnel && !state.calmMode) {
                    val bloomAlpha = (intensity / 0.34f).coerceIn(0f, 1f)
                    drawCircle(
                        brush = horizonBloomBrush,
                        alpha = bloomAlpha,
                        radius = maxOf(w, h) * 0.38f,
                        center = Offset(w * 0.5f, h * 0.34f)
                    )
                }
            }

            // NFS 6: Sharp blind-curve warning chevrons pulsing upper-center
            if (abs(state.sharpCurveAhead) > 0.2f) {
                val sev = abs(state.sharpCurveAhead).coerceIn(0f, 1f)
                val dir = if (state.sharpCurveAhead > 0f) 1f else -1f
                val pulse = 0.58f + 0.42f * sin(state.raceTimeSec * (8f + sev * 6f))
                val chevCol = if (sev > 0.72f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                val cy = h * 0.27f
                val cx = w * 0.5f
                val sz = 16f + sev * 5f
                for (c in 0 until 2) {
                    val ox = cx + dir * (c * 20f - 10f)
                    chevronPath.reset()
                    chevronPath.moveTo(ox - dir * sz * 0.5f, cy - sz)
                    chevronPath.lineTo(ox + dir * sz * 0.5f, cy)
                    chevronPath.lineTo(ox - dir * sz * 0.5f, cy + sz)
                    // Dark subtle outline for skybox legibility
                    drawPath(
                        chevronPath,
                        Color(0xAA080B12).copy(alpha = (0.65f * pulse).coerceIn(0f, 0.8f)),
                        style = Stroke(width = 9f, cap = StrokeCap.Round)
                    )
                    drawPath(
                        chevronPath,
                        chevCol.copy(alpha = ((0.65f + c * 0.25f) * pulse).coerceIn(0f, 0.95f)),
                        style = Stroke(width = 4.6f, cap = StrokeCap.Round)
                    )
                }
            }

            // Deep water-puddle splash rooster tails
            if (state.waterSplashTimer > 0.02f && state.cameraView != RashCameraView.HELMET) {
                val splashA = state.waterSplashTimer.coerceIn(0f, 1f)
                val cx = w * 0.5f
                val pyBase = h * 0.78f
                for (side in listOf(-1f, 1f)) {
                    for (p in 0 until 6) {
                        val fan = 0.25f + p * 0.18f
                        drawCircle(
                            color = Color(0xFFE0F7FF).copy(alpha = splashA * (0.48f - p * 0.06f)),
                            radius = (12f + p * 7f) * splashA,
                            center = Offset(cx + side * (22f + fan * 95f * splashA), pyBase - 10f - (1f - fan * 0.5f) * 85f * splashA)
                        )
                    }
                }
            }

            // First-person cockpit visor + handlebars + raindrops
            if (state.cameraView == RashCameraView.HELMET) {
                drawFirstPersonCockpit(state, playerBike.primaryColor, playerBike.accentColor)
            }

            // === FIRST-PERSON HELMET POV FOREGROUND STRIKE (3rd-person renders directly on the 3D rider!) ===
            if (state.attackAnim > 0.02f && state.cameraView == RashCameraView.HELMET) {
                val activeBmp = when {
                    state.attackIsKick -> kickBmp
                    state.equippedWeapon == RashWeapon.CHAIN -> chainBmp
                    state.equippedWeapon == RashWeapon.PIPE -> pipeBmp
                    else -> punchBmp
                }
                drawCinematicCgiStrike(
                    w = w,
                    h = h,
                    bmp = activeBmp,
                    attackAnim = state.attackAnim,
                    side = if (state.attackSide >= 0) 1f else -1f,
                    isKick = state.attackIsKick,
                    weapon = state.equippedWeapon,
                    isCockpit = true,
                    timeSec = state.raceTimeSec
                )
            }

            // Subtle slow-motion edge darken during dramatic takedowns
            if (state.slowMoTimer > 0.02f && !state.calmMode) {
                val sm = (state.slowMoTimer / 0.58f).coerceIn(0f, 1f)
                drawRect(
                    brush = slowMoBrush,
                    alpha = 0.28f * sm,
                    size = size
                )
            }

            // Metallic spark streaks
            for (sp in state.sparks) {
                val sx = sp.x * w
                val sy = sp.y * h
                drawLine(
                    color = sp.color.copy(alpha = sp.life.coerceIn(0f, 1f)),
                    start = Offset(sx, sy),
                    end = Offset(sx - sp.vx * 22f, sy - sp.vy * 22f),
                    strokeWidth = sp.size * (0.5f + sp.life * 0.6f),
                    cap = StrokeCap.Round
                )
            }

            // Subtle police siren edge glow (smooth breathing wave, never a harsh full-screen strobe)
            if (state.bustMeter > 0.08f) {
                val wave = sin(state.raceTimeSec * 3.6f)
                val sirenCol = androidx.compose.ui.graphics.lerp(Color(0xFF2980FF), Color(0xFFFF2E4C), (wave + 1f) * 0.5f)
                val sirenAlpha = (0.11f * state.bustMeter * (0.45f + 0.55f * abs(wave)) * calmMult).coerceIn(0f, 0.12f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to sirenCol.copy(alpha = sirenAlpha),
                        0.16f to Color.Transparent,
                        0.84f to Color.Transparent,
                        1f to sirenCol.copy(alpha = sirenAlpha)
                    ),
                    size = size
                )
            }

            // Directional flanking threat chevrons
            val threatY = h * 0.64f
            if (state.threatLeft > 0.15f) {
                val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 8f)
                val col = if (state.threatLeft > 0.8f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                drawPath(
                    Path().apply { moveTo(34f, threatY - 22f); lineTo(14f, threatY); lineTo(34f, threatY + 22f) },
                    col.copy(alpha = (state.threatLeft * pulse).coerceIn(0f, 0.88f)),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
            if (state.threatRight > 0.15f) {
                val pulse = 0.65f + 0.35f * sin(state.raceTimeSec * 8f)
                val col = if (state.threatRight > 0.8f) Color(0xFFFF3852) else Color(0xFFFFB74D)
                drawPath(
                    Path().apply { moveTo(w - 34f, threatY - 22f); lineTo(w - 14f, threatY); lineTo(w - 34f, threatY + 22f) },
                    col.copy(alpha = (state.threatRight * pulse).coerceIn(0f, 0.88f)),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }

            // Zero full-screen impact or lightning flashes — keep highway 100% legible at all times!
        }
    }
}

/**
 * Renders razor-sharp photorealistic 3D CGI transparent action sprites for KICK, FIST PUNCH,
 * heavy forged steel CHAIN whip, and brushed steel PIPE swing — anchored naturally to the
 * rider with fast motion-blur ghost trails, whip rotation, and realistic radial impact sparks.
 */
private fun DrawScope.drawCinematicCgiStrike(
    w: Float,
    h: Float,
    bmp: ImageBitmap,
    attackAnim: Float,
    side: Float,
    isKick: Boolean,
    weapon: RashWeapon,
    isCockpit: Boolean,
    timeSec: Float
) {
    // Fast explosive Hollywood snap-out, heavy follow-through hang, smooth retraction
    val t = (1f - attackAnim).coerceIn(0f, 1f)
    val ext = when {
        t < 0.22f -> (t / 0.22f).let { 1f - (1f - it) * (1f - it) * (1f - it) } // explosive snap out
        t < 0.62f -> 1f + sin((t - 0.22f) / 0.40f * Math.PI).toFloat() * 0.08f // heavy impact hang
        else -> (1f - (t - 0.62f) / 0.38f).coerceIn(0f, 1f) // clean retract
    }
    val alpha = when {
        t < 0.08f -> (t / 0.08f).coerceIn(0f, 1f)
        t > 0.72f -> (1f - (t - 0.72f) / 0.28f).coerceIn(0f, 1f)
        else -> 1f
    }

    val scaleRef = min(w, h) / 480f
    val isWeaponLong = !isKick && (weapon == RashWeapon.CHAIN || weapon == RashWeapon.PIPE)
    val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
    val drawW = (if (isWeaponLong) 256f else if (isKick) 224f else 218f) * scaleRef * (if (isCockpit) 1.24f else 1.0f) * (0.86f + 0.16f * ext)
    val drawH = drawW / aspect.coerceAtLeast(0.4f)

    // Anchor at rider hip (kick) or shoulder (punch/chain/pipe); flips horizontally when side < 0
    val anchorX = w * 0.5f + side * (if (isCockpit) w * 0.14f else 16f * scaleRef)
    val anchorY = when {
        isKick -> if (isCockpit) h * 0.80f else h * 0.68f
        else -> if (isCockpit) h * 0.66f else h * 0.58f
    }
    val slideOut = (if (isWeaponLong) 44f else 36f) * scaleRef * ext
    val tiltDeg = if (isKick) {
        side * (-10f + 16f * ext)
    } else {
        side * (-14f + 22f * ext)
    }

    val dstSize = IntSize(drawW.toInt().coerceAtLeast(1), drawH.toInt().coerceAtLeast(1))
    val offsetX = (-drawW * 0.14f).toInt()
    val offsetY = (-drawH * 0.48f).toInt()

    // Motion-blur trailing ghost copy during rapid snap-out & recoil
    if (t < 0.70f) {
        val ghostLag = 24f * scaleRef * (1f - t * 0.5f)
        val ghostTilt = tiltDeg - side * 9f
        withTransform({
            translate(left = anchorX + side * (slideOut - ghostLag), top = anchorY + 8f * scaleRef)
            rotate(degrees = ghostTilt, pivot = Offset.Zero)
            scale(scaleX = side, scaleY = 1f, pivot = Offset.Zero)
        }) {
            drawImage(
                image = bmp,
                dstOffset = IntOffset(offsetX, offsetY),
                dstSize = dstSize,
                alpha = alpha * 0.34f,
                filterQuality = FilterQuality.Medium
            )
        }
    }

    // Main razor-sharp 3D CGI limb / weapon render
    withTransform({
        translate(left = anchorX + side * slideOut, top = anchorY)
        rotate(degrees = tiltDeg, pivot = Offset.Zero)
        scale(scaleX = side, scaleY = 1f, pivot = Offset.Zero)
    }) {
        drawImage(
            image = bmp,
            dstOffset = IntOffset(offsetX, offsetY),
            dstSize = dstSize,
            alpha = alpha,
            filterQuality = FilterQuality.High
        )
    }

    // Subtle realistic kinetic impact flare + directional spark streak at weapon/boot tip during peak extension
    if (ext > 0.78f && t in 0.14f..0.60f) {
        val tipX = anchorX + side * (slideOut + drawW * 0.80f)
        val tipY = anchorY - 12f * scaleRef
        val burst = ((1f - abs(t - 0.34f) / 0.24f).coerceIn(0f, 1f)) * alpha
        val glowCol = if (isKick) Color(0xFFFFB74D) else weapon.accent
        val glowR = 68f * scaleRef * (0.75f + burst * 0.45f)
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color.White.copy(alpha = 0.75f * burst),
                0.35f to glowCol.copy(alpha = 0.48f * burst),
                1.0f to Color.Transparent,
                center = Offset(tipX, tipY),
                radius = glowR
            ),
            radius = glowR,
            center = Offset(tipX, tipY)
        )
        // Fine metallic dust/spark streaks flying outward along impact vector
        for (k in 0 until 5) {
            val ang = (if (side > 0f) 0.0 else Math.PI) + (k - 2) * 0.28 + sin(timeSec * 12f + k) * 0.08
            val r0 = 14f * scaleRef
            val r1 = (44f + (k % 2) * 26f) * scaleRef * burst
            drawLine(
                color = (if (k % 2 == 0) Color.White else glowCol).copy(alpha = 0.82f * burst),
                start = Offset(tipX + cos(ang).toFloat() * r0, tipY + sin(ang).toFloat() * r0),
                end = Offset(tipX + cos(ang).toFloat() * r1, tipY + sin(ang).toFloat() * r1),
                strokeWidth = 2.6f * scaleRef,
                cap = StrokeCap.Round
            )
        }
    }
}
