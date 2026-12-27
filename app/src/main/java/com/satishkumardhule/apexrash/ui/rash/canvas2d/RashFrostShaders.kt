package com.satishkumardhule.apexrash.ui.rash.canvas2d

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.cos
import kotlin.math.sin

/**
 * Android 12+ (API 31+) native GPU blur and Android 13+ (API 33+) AGSL RuntimeShader
 * helpers bringing the frosted-glass, ice-crystal, and shimmer aesthetic of the AI Studio
 * mini-animation directly into Apex Rash at locked 60 FPS.
 */
internal object RashFrostShaders {

    /**
     * Applies native GPU Gaussian blur (Android 12+ / API 31+) strictly when an overlay
     * (pause, finish, crash) is active, giving an authentic frosted-glass backdrop without
     * sacrificing gameplay clarity or frame rate during active racing.
     */
    fun Modifier.backdropFrostedBlur(enabled: Boolean, radiusPx: Float = 22f): Modifier =
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            this.graphicsLayer {
                renderEffect = RenderEffect
                    .createBlurEffect(radiusPx, radiusPx, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            }
        } else {
            this
        }

    /**
     * AGSL RuntimeShader (Android 13+ / API 33+) creating a subtle animated wet-asphalt /
     * glacial shimmer sheen with soft crystalline frost edges. Runs completely on the HWUI GPU
     * thread with zero CPU bitmap generation.
     */
    private const val SHIMMER_AGSL = """
        uniform float2 uRes;
        uniform float uTime;
        uniform float uHorizonY;
        uniform float uPlayerX;
        uniform float uPlayerZ;
        uniform float uStrength;
        uniform float uIsCold;
        uniform float3 uSunColor;
        uniform float3 uHorizonColor;
        uniform float uSpeed;

        // Fast GPU hash noise (zero texture fetch, crisp on Adreno/Mali)
        float hash21(float2 p) {
            p = fract(p * float2(127.1, 311.7));
            p += dot(p, p + 34.23);
            return fract(p.x * p.y);
        }

        float valueNoise(float2 p) {
            float2 i = floor(p);
            float2 f = fract(p);
            f = f * f * (3.0 - 2.0 * f);
            float a = hash21(i);
            float b = hash21(i + float2(1.0, 0.0));
            float c = hash21(i + float2(0.0, 1.0));
            float d = hash21(i + float2(1.0, 1.0));
            return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
        }

        half4 main(float2 coord) {
            float2 uv = coord / max(uRes, float2(1.0));

            // 1. Strict ground plane mask below horizon (smooth transition eliminates seam!)
            float belowHorizon = uv.y - uHorizonY;
            float roadMask = smoothstep(0.008, 0.065, belowHorizon);

            // 2. TRUE inverse-perspective 3D ground projection (locks texture strictly to asphalt world space!)
            float perspZ = 1.0 / max(belowHorizon, 0.022);
            float worldX = (uv.x - 0.5) * perspZ * 2.15 + uPlayerX * 0.45;
            float worldZ = perspZ * 2.4 + uPlayerZ * 0.34;

            // Fade high-frequency grain gracefully before horizon Nyquist aliasing
            float detailFade = clamp(1.0 - perspZ * 0.055, 0.0, 1.0);

            // 3. Multi-scale asphalt aggregate grain + subtle weathered tar variation
            float coarse = valueNoise(float2(worldX * 1.15, worldZ * 0.65));
            float fine = valueNoise(float2(worldX * 7.5, worldZ * 3.8));
            float grain = (fine - 0.5) * 0.14 * detailFade + (coarse - 0.5) * 0.06;

            // Subtle longitudinal road-surface wear variation strictly across center road corridor
            float laneCorridor = 1.0 - smoothstep(0.18, 0.46, abs(uv.x - 0.5) / max(0.32 + belowHorizon * 1.45, 0.25));

            // 4. Grazing-angle Schlick Fresnel reflection (F0 = 0.03) across organic damp patches
            float ndotv = clamp(belowHorizon / max(1.0 - uHorizonY, 0.25), 0.03, 1.0);
            float om = 1.0 - ndotv;
            float om2 = om * om;
            float fresnel = 0.03 + 0.97 * (om2 * om2 * om);

            float puddleNoise = valueNoise(float2(worldX * 0.48 + 4.3, worldZ * 0.22));
            float puddle = smoothstep(0.46, 0.78, puddleNoise) * laneCorridor;
            float dampSheen = (0.28 + puddle * 0.72) * fresnel * uStrength;

            // Subtle speed-reactive asphalt micro-glint
            float glint = smoothstep(0.68, 0.98, valueNoise(float2(worldX * 4.2, worldZ * 2.6 - uTime * 0.45))) * detailFade;
            float rawSpec = (dampSheen * 0.85 + glint * fresnel * uStrength * 0.45) * roadMask;
            float spec = rawSpec / (rawSpec + 0.68); // soft ACES-like highlight roll-off

            // Dark subtle grain modulates road depth; Fresnel paints horizon-matched sky sheen
            half3 sunTint = half3(uSunColor.x, uSunColor.y, uSunColor.z);
            half3 horTint = half3(uHorizonColor.x, uHorizonColor.y, uHorizonColor.z);
            half3 coldTint = half3(0.58, 0.90, 1.0);
            half3 reflColor = mix(mix(horTint, sunTint, 0.42), coldTint, uIsCold * 0.55);

            // Slight asphalt darkening inside wet puddles for realistic internal scattering loss!
            float darken = puddle * roadMask * uStrength * 0.14;
            float grainAlpha = abs(grain) * roadMask * laneCorridor * 0.48;
            float grainSign = step(0.0, grain);
            half3 grainRgb = mix(half3(0.03, 0.04, 0.05), half3(0.76, 0.78, 0.82), grainSign);

            // Edge crystalline frost rim strictly on cold/wet tracks
            float edgeX = min(uv.x, 1.0 - uv.x);
            float edgeY = min(uv.y, 1.0 - uv.y);
            float rim = 1.0 - smoothstep(0.0, 0.115, min(edgeX, edgeY * 1.35));
            float frostGrain = hash21(floor(coord * 0.5));
            float frostAlpha = rim * (0.28 + frostGrain * 0.72) * 0.10 * uIsCold;
            half3 frostCol = half3(0.80, 0.96, 1.0);

            float specAlpha = spec * 0.24;
            half3 rgb = grainRgb * grainAlpha + reflColor * specAlpha + frostCol * frostAlpha;
            float alpha = clamp(grainAlpha + darken + specAlpha + frostAlpha, 0.0, 0.34);
            return half4(rgb, alpha);
        }
    """

    class ShimmerShaderHandle {
        val shader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                RuntimeShader(SHIMMER_AGSL)
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }
        val brush: ShaderBrush? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shader?.let { ShaderBrush(it) }
        } else {
            null
        }

        /**
         * API 24-32 / shader-unavailable fallback: lightweight vertical sheen gradient.
         * Keeps wet-asphalt readability without AGSL/runtime-shader dependency.
         */
        fun fallbackBrush(w: Float, h: Float, horizonY: Float, cold: Boolean): androidx.compose.ui.graphics.Brush {
            val top = (h * horizonY).coerceIn(0f, h)
            val tint = if (cold) Color(0x66AEEBFF) else Color(0x55D8E7F5)
            return androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(Color.Transparent, tint.copy(alpha = 0.06f), tint, Color.Transparent),
                startY = top,
                endY = h
            )
        }
    }
}

/**
 * Pre-computed corner frost crystal dendrites, hairline ice fractures, and floating
 * specular bubbles cached once per viewport size — ZERO per-frame Path allocations.
 */
internal class FrostOverlayCache {
    private var lastW = 0f
    private var lastH = 0f
    val crystalPath = Path()
    val crackPath = Path()
    val bubbleSeeds = FloatArray(16 * 3) // xFrac, yFrac, radiusPx

    fun ensureBuilt(w: Float, h: Float) {
        if (lastW == w && lastH == h) return
        lastW = w
        lastH = h
        crystalPath.reset()
        crackPath.reset()

        val armLen = minOf(w, h) * 0.18f
        addCornerDendrite(0f, 0f, 0.45f, armLen)
        addCornerDendrite(0f, 0f, 1.05f, armLen * 0.85f)
        addCornerDendrite(w, 0f, 2.65f, armLen)
        addCornerDendrite(w, 0f, 2.08f, armLen * 0.82f)
        addCornerDendrite(0f, h, -0.55f, armLen * 0.68f)
        addCornerDendrite(w, h, -2.55f, armLen * 0.68f)

        crackPath.moveTo(0f, h * 0.62f)
        crackPath.lineTo(w * 0.08f, h * 0.64f)
        crackPath.lineTo(w * 0.13f, h * 0.68f)

        crackPath.moveTo(w, h * 0.22f)
        crackPath.lineTo(w * 0.90f, h * 0.25f)
        crackPath.lineTo(w * 0.85f, h * 0.29f)

        crackPath.moveTo(w * 0.74f, 0f)
        crackPath.lineTo(w * 0.76f, h * 0.07f)
        crackPath.lineTo(w * 0.73f, h * 0.12f)

        for (i in 0 until 16) {
            val side = if (i % 2 == 0) 0.02f + ((i * 37) % 100) * 0.0018f else 0.80f + ((i * 53) % 100) * 0.0018f
            bubbleSeeds[i * 3] = side
            bubbleSeeds[i * 3 + 1] = ((i * 71) % 100) / 100f
            bubbleSeeds[i * 3 + 2] = 2.0f + (i % 4) * 1.2f
        }
    }

    private fun addCornerDendrite(cx: Float, cy: Float, baseAngle: Float, len: Float) {
        val ex = cx + cos(baseAngle) * len
        val ey = cy + sin(baseAngle) * len
        crystalPath.moveTo(cx, cy)
        crystalPath.lineTo(ex, ey)
        for (step in 1..4) {
            val t = step * 0.22f
            val bx = cx + (ex - cx) * t
            val by = cy + (ey - cy) * t
            val subLen = len * (0.40f - step * 0.06f)
            val a1 = baseAngle + 0.62f
            val a2 = baseAngle - 0.62f
            crystalPath.moveTo(bx, by)
            crystalPath.lineTo(bx + cos(a1) * subLen, by + sin(a1) * subLen)
            crystalPath.moveTo(bx, by)
            crystalPath.lineTo(bx + cos(a2) * subLen, by + sin(a2) * subLen)
        }
    }
}

private val FROST_CRYSTAL_STROKE = Stroke(width = 1.4f, cap = StrokeCap.Round)
private val FROST_CRACK_STROKE = Stroke(width = 1.1f, cap = StrokeCap.Round)
private val FROST_BUBBLE_STROKE = Stroke(width = 0.9f)

internal fun DrawScope.drawFrostedFrame(
    cache: FrostOverlayCache,
    w: Float,
    h: Float,
    intensity: Float,
    timeSec: Float,
    tint: Color
) {
    if (intensity <= 0.02f) return
    cache.ensureBuilt(w, h)
    val a = intensity.coerceIn(0f, 1f)
    val bubbleFillCol = tint.copy(alpha = 0.13f * a)
    val bubbleRimCol = Color.White.copy(alpha = 0.22f * a)

    drawPath(
        path = cache.crystalPath,
        color = tint.copy(alpha = 0.26f * a),
        style = FROST_CRYSTAL_STROKE
    )
    drawPath(
        path = cache.crackPath,
        color = Color.White.copy(alpha = 0.18f * a),
        style = FROST_CRACK_STROKE
    )
    for (i in 0 until 16) {
        val bx = cache.bubbleSeeds[i * 3] * w + sin(timeSec * 0.8f + i) * 5f
        val by = ((cache.bubbleSeeds[i * 3 + 1] * h - timeSec * 14f) % h + h) % h
        val r = cache.bubbleSeeds[i * 3 + 2]
        val center = Offset(bx, by)
        drawCircle(
            color = bubbleFillCol,
            radius = r,
            center = center
        )
        drawCircle(
            color = bubbleRimCol,
            radius = r,
            center = center,
            style = FROST_BUBBLE_STROKE
        )
    }
}
