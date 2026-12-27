package com.satishkumardhule.apexrash.ui.rash.canvas2d

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.ShaderBrush

/**
 * Ordered Multi-Pass Android 13+ (API 33+) AGSL GPU Shader Suite.
 *
 * Strictly separates surface shading from post-processing:
 * 1. [ROAD_PBR_AGSL] — Pre-entity inverse-perspective asphalt PBR (aggregate grain,
 *    longitudinal tar seams, rubbered lane grooves, Schlick Fresnel puddle reflections
 *    of natural sky/sun/sodium lamps, and edge ambient occlusion). Drawn STRICTLY BENEATH
 *    entities so wet-road glare never bleeds onto bikes, riders, or cars.
 * 2. [FILMIC_POST_AGSL] — Lightweight post-entity ACES-inspired tonal grade, natural
 *    warm-highlight/cool-shadow contrast, subtle optical nitro/redline vignette, and dither.
 * 3. [SHOWROOM_STAGE_AGSL] — Architectural dark concrete garage bay shader for Home &
 *    Garage featuring subtle overhead softbox strips over a damp sealed floor.
 *
 * Zero CPU bitmap allocations; gracefully yields null on API < 33 or unsupported GPUs.
 */
internal object RashRenderShaders {

    private const val ROAD_PBR_AGSL = """
        uniform float2 uRes;
        uniform float uTime;
        uniform float uHorizonY;
        uniform float uPlayerX;
        uniform float uPlayerZ;
        uniform float uWetness;
        uniform float uIsCold;
        uniform float uIsNight;
        uniform float uCurveBias;
        uniform float uSunAzimuth;
        uniform float3 uSunColor;
        uniform float3 uHorizonColor;
        uniform float uSpeed;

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
            float belowHorizon = uv.y - uHorizonY;
            if (belowHorizon <= 0.002) {
                return half4(0.0, 0.0, 0.0, 0.0);
            }

            // Soft feathered mask right below the horizon line so skybox/haze seam dissolves cleanly
            float horizonMask = smoothstep(0.006, 0.055, belowHorizon);

            // True inverse-perspective 3D ground projection coupled gently to road curvature
            float perspZ = 1.0 / max(belowHorizon, 0.018);
            float roadCenterU = 0.5 + uCurveBias * (1.0 - clamp(belowHorizon * 2.2, 0.0, 1.0)) * 0.08;
            float dxNorm = uv.x - roadCenterU;
            float worldX = dxNorm * perspZ * 2.20 + uPlayerX * 0.44;
            float worldZ = perspZ * 2.65 + uPlayerZ * 0.36;

            // Corridor mask matching the 4-lane highway slab width vs gravel/sidewalk shoulder
            float corridorHalfW = 0.24 + belowHorizon * 1.15;
            float laneDist = abs(dxNorm) / max(corridorHalfW, 0.18);
            float asphaltMask = 1.0 - smoothstep(0.68, 1.04, laneDist);
            float shoulderAo = smoothstep(0.64, 0.88, laneDist) * (1.0 - smoothstep(0.88, 1.12, laneDist));

            // Anti-aliased Nyquist detail fade toward horizon
            float detailFade = clamp(1.0 - perspZ * 0.048, 0.0, 1.0);
            float farFogFade = clamp(1.0 - perspZ * 0.036, 0.08, 1.0);

            // Multi-octave weathered asphalt aggregate micro-grain + subtle tar patching
            float coarsePatch = valueNoise(float2(worldX * 0.95, worldZ * 0.45));
            float medGrain = valueNoise(float2(worldX * 4.6, worldZ * 2.2));
            float fineGrain = valueNoise(float2(worldX * 15.5, worldZ * 7.8));
            float micro = ((fineGrain - 0.5) * 0.20 + (medGrain - 0.5) * 0.14) * detailFade
                + (coarsePatch - 0.5) * 0.10;

            // Longitudinal tar crack seams & darkened rubbered tire tracks inside each lane
            float tarSeam = (1.0 - smoothstep(0.0, 0.045, abs(sin(worldX * 2.85 + coarsePatch * 0.65))))
                * smoothstep(0.54, 0.84, valueNoise(float2(worldX * 0.72, worldZ * 0.19)))
                * detailFade;
            float laneTrack = abs(sin((worldX - 0.32) * 3.14159));
            float rubberWear = smoothstep(0.70, 0.98, laneTrack) * asphaltMask * 0.13;

            // Grazing-angle Schlick Fresnel (F0 = 0.04 asphalt/water)
            float ndotv = clamp(belowHorizon / max(1.0 - uHorizonY, 0.25), 0.04, 1.0);
            float om = 1.0 - ndotv;
            float om2 = om * om;
            float fresnel = 0.04 + 0.96 * (om2 * om2 * om);

            // Organic rain puddles with darkened wet albedo (internal light absorption)
            float puddleField = valueNoise(float2(worldX * 0.42 + 3.7, worldZ * 0.20 + 1.1));
            float puddle = smoothstep(0.40, 0.76, puddleField) * asphaltMask * (0.20 + uWetness * 0.80);

            // Natural elongated sun/sky specular corridor down the wet asphalt
            float sunLineDelta = abs(dxNorm - uSunAzimuth * 0.22);
            float sunCorridor = exp(-sunLineDelta * sunLineDelta * (mix(24.0, 9.0, uWetness)));
            float ripple = valueNoise(float2(worldX * 7.2, worldZ * 3.5 - uTime * 0.55));
            float specGlint = smoothstep(0.62, 0.96, ripple) * detailFade * (0.16 + uWetness * 0.84);
            float sunLobe = sunCorridor * (0.20 + 0.80 * puddle + specGlint * 0.44) * fresnel;

            // Subtle warm sodium-vapor streetlamp pools reflected along outer wet shoulders at night/dusk
            float speedNorm = clamp(uSpeed / 160.0, 0.0, 1.0);
            float lampPulse = 0.5 + 0.5 * sin(worldZ * 0.42);
            float edgePool = smoothstep(0.45, 0.92, laneDist) * lampPulse * puddle;
            float sodiumStrength = (0.12 + uIsNight * 0.28 + uWetness * 0.22)
                * horizonMask * farFogFade * (0.30 + fresnel * 0.70);
            half3 sodiumAmber = half3(1.0, 0.68, 0.30);

            // Crisp natural sky/horizon tint for Fresnel puddles (cool overcast/ice tint on cold tracks)
            half3 sunTint = half3(uSunColor.x, uSunColor.y, uSunColor.z);
            half3 horTint = half3(uHorizonColor.x, uHorizonColor.y, uHorizonColor.z);
            half3 skyRefl = mix(horTint, sunTint, clamp(sunCorridor * 0.65, 0.0, 1.0));
            skyRefl = mix(skyRefl, half3(0.76, 0.86, 0.96), uIsCold * 0.40);

            // Aggregate mineral speckle (dark bitumen vs pale quartz grit)
            float grainSign = step(0.0, micro);
            half3 grainCol = mix(half3(0.04, 0.045, 0.052), half3(0.46, 0.47, 0.49), grainSign);
            float grainAlpha = abs(micro) * asphaltMask * 0.55;

            float darkenAmt = (puddle * 0.24 + rubberWear + tarSeam * 0.20 + shoulderAo * 0.24)
                * horizonMask * farFogFade;
            float specAmt = (sunLobe * (0.65 + uIsNight * 0.25) + puddle * fresnel * 0.42)
                * horizonMask * farFogFade;
            specAmt = specAmt / (specAmt + 0.55);

            // Subtle natural low-angle sheen along the road crown
            float crownSheen = (1.0 - smoothstep(0.0, 0.38, abs(dxNorm)))
                * (0.025 + uWetness * 0.045 + speedNorm * 0.025) * horizonMask;

            half3 rgb = grainCol * grainAlpha * horizonMask
                + skyRefl * (specAmt * 0.46 + crownSheen)
                + sodiumAmber * (edgePool * sodiumStrength * 0.62)
                + half3(0.020, 0.022, 0.026) * darkenAmt;
            float outAlpha = clamp(grainAlpha * horizonMask + darkenAmt + specAmt * 0.34 + crownSheen + edgePool * sodiumStrength * 0.42, 0.0, 0.54);
            return half4(rgb, outAlpha);
        }
    """

    private const val FILMIC_POST_AGSL = """
        uniform float2 uRes;
        uniform float uTime;
        uniform float uSpeedNorm;
        uniform float uNitro;
        uniform float uRedline;
        uniform float uCalmMult;
        uniform float uWetness;
        uniform float uIsNight;
        uniform float3 uAccentTint;

        half4 main(float2 coord) {
            float2 uv = coord / max(uRes, float2(1.0));
            float2 centered = uv - float2(0.5, 0.48);
            float dist = length(centered * float2(1.0, 0.88));

            // 1. Subtle natural optical lens vignette (keeps central asphalt razor clear)
            float vig = smoothstep(0.36, 0.90, dist);
            float speedVig = vig * (0.18 + uSpeedNorm * 0.20) * uCalmMult;

            // 2. Mild warm-amber/cool-xenon optical halation only on hard nitro or redline
            float edgeGlow = smoothstep(0.42, 0.94, dist) * (uNitro * 0.22 + uRedline * 0.18) * uCalmMult;
            half3 nitroCol = half3(0.46, 0.72, 0.95);
            half3 redCol = half3(0.92, 0.22, 0.18);
            half3 bloomCol = mix(nitroCol, redCol, clamp(uRedline * 0.80, 0.0, 1.0));

            // 3. Subtle natural dusk/atmospheric contrast grading (no neon tint, no scanlines)
            float topGrade = (1.0 - smoothstep(0.0, 0.42, uv.y)) * (0.045 + uIsNight * 0.035) * uCalmMult;
            float shadowWeight = smoothstep(0.62, 1.0, uv.y) * (0.065 + uWetness * 0.025) * uCalmMult;

            // 4. Fine anti-banding photographic dither
            float dither = (fract(sin(dot(coord, float2(12.9898, 78.233)) + uTime) * 43758.5453) - 0.5) * 0.010;

            half3 rgb = half3(0.022, 0.025, 0.032) * (speedVig + shadowWeight)
                + half3(0.03, 0.045, 0.07) * topGrade
                + bloomCol * edgeGlow
                + half3(dither);
            float alpha = clamp(speedVig + shadowWeight + edgeGlow * 0.65 + topGrade, 0.0, 0.36);
            return half4(rgb, alpha);
        }
    """

    private const val SHOWROOM_STAGE_AGSL = """
        uniform float2 uRes;
        uniform float uTime;
        uniform float uFloorY;
        uniform float3 uBikeColor;
        uniform float3 uAccentColor;
        uniform float uWetness;

        float hash21(float2 p) {
            p = fract(p * float2(127.1, 311.7));
            p += dot(p, p + 34.23);
            return fract(p.x * p.y);
        }

        half4 main(float2 coord) {
            float2 uv = coord / max(uRes, float2(1.0));
            float2 c = uv - float2(0.5, uFloorY);
            float isFloor = smoothstep(-0.02, 0.025, c.y);

            // Clean architectural overhead studio softbox light strips
            float sweepL = 0.32 + sin(uTime * 0.28) * 0.05;
            float sweepR = 0.68 - sin(uTime * 0.28) * 0.05;
            float boxL = exp(-pow((uv.x - sweepL) * 4.5, 2.0)) * (1.0 - smoothstep(0.0, 0.72, uv.y));
            float boxR = exp(-pow((uv.x - sweepR) * 4.5, 2.0)) * (1.0 - smoothstep(0.0, 0.72, uv.y));

            // Subtle sealed concrete expansion joints on garage floor
            float floorDepth = max(c.y, 0.015);
            float perspZ = 1.0 / floorDepth;
            float gx = c.x * perspZ * 0.85;
            float gz = perspZ * 0.48;
            float seam = smoothstep(0.955, 0.992, abs(sin(gx * 3.14159)))
                + smoothstep(0.960, 0.992, abs(sin(gz * 3.14159)));
            float seamFade = clamp(1.0 - perspZ * 0.07, 0.0, 1.0) * isFloor;

            // Natural sealed concrete dampness & soft reflection under the bike
            float halo = exp(-(c.x * c.x * 7.2 + c.y * c.y * 22.0));
            float floorStreakL = exp(-pow((uv.x - sweepL) * 5.2, 2.0)) * isFloor * (0.08 + uWetness * 0.10)
                * (1.0 - smoothstep(0.0, 0.42, c.y));
            float floorStreakR = exp(-pow((uv.x - sweepR) * 5.2, 2.0)) * isFloor * (0.08 + uWetness * 0.10)
                * (1.0 - smoothstep(0.0, 0.42, c.y));

            half3 coolSoftbox = half3(0.84, 0.89, 0.96);
            half3 warmSoftbox = half3(0.98, 0.86, 0.70);
            half3 bikeCol = half3(uBikeColor.x, uBikeColor.y, uBikeColor.z);
            half3 baseBg = mix(half3(0.065, 0.075, 0.092), half3(0.036, 0.042, 0.052), uv.y);

            // Micro concrete surface grain
            float grain = (hash21(floor(coord)) - 0.5) * 0.018;
            float horizonBand = exp(-pow(c.y * 9.5, 2.0)) * 0.10;

            half3 rgb = baseBg
                + coolSoftbox * (boxL * 0.10 + floorStreakL * 0.52 + horizonBand * 0.55)
                + warmSoftbox * (boxR * 0.08 + floorStreakR * 0.45 + horizonBand * 0.35)
                + bikeCol * (halo * 0.12)
                - half3(0.025, 0.028, 0.032) * (seam * seamFade * 0.65)
                + half3(grain);

            // Architectural edge vignette
            float vig = smoothstep(0.45, 0.96, length((uv - float2(0.5, 0.48)) * float2(1.05, 1.0)));
            rgb = mix(rgb, half3(0.028, 0.032, 0.040), vig * 0.58);
            return half4(clamp(rgb, half3(0.0), half3(1.0)), 1.0);
        }
    """

    class RoadPbrShaderHandle {
        val shader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(ROAD_PBR_AGSL) }.getOrNull()
        } else null
        val brush: ShaderBrush? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shader?.let { ShaderBrush(it) }
        } else null
    }

    class FilmicPostShaderHandle {
        val shader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(FILMIC_POST_AGSL) }.getOrNull()
        } else null
        val brush: ShaderBrush? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shader?.let { ShaderBrush(it) }
        } else null
    }

    class ShowroomShaderHandle {
        val shader: RuntimeShader? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(SHOWROOM_STAGE_AGSL) }.getOrNull()
        } else null
        val brush: ShaderBrush? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shader?.let { ShaderBrush(it) }
        } else null
    }
}
