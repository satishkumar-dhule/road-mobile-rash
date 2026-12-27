package com.satishkumardhule.apexrash.ui.rash.canvas2d

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.ShaderBrush

/**
 * Ordered Multi-Pass Android 13+ (API 33+) AGSL GPU Shader Suite.
 *
 * Strictly separates surface shading from post-processing:
 * 1. [ROAD_PBR_AGSL] — Pre-entity inverse-perspective asphalt PBR (aggregate grain,
 *    longitudinal tar seams, rubbered lane grooves, Schlick Fresnel puddle reflections,
 *    directional sun lobe, and edge ambient occlusion). Drawn STRICTLY BENEATH entities
 *    so wet-road glare never bleeds onto bikes, riders, or cars.
 * 2. [FILMIC_POST_AGSL] — Lightweight post-entity ACES-inspired tonal grade, atmospheric
 *    split-tone warmth, subtle nitro/redline edge halation, and radial speed vignette.
 * 3. [SHOWROOM_STAGE_AGSL] — Live dark-glass studio showroom shader for Home & Garage
 *    featuring sweeping ceiling softbox reflections over a dark polished wet floor.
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

            // Multi-octave asphalt aggregate micro-grain + subtle tar patching
            float coarsePatch = valueNoise(float2(worldX * 0.95, worldZ * 0.45));
            float medGrain = valueNoise(float2(worldX * 4.4, worldZ * 2.1));
            float fineGrain = valueNoise(float2(worldX * 14.5, worldZ * 7.2));
            float micro = ((fineGrain - 0.5) * 0.18 + (medGrain - 0.5) * 0.12) * detailFade
                + (coarsePatch - 0.5) * 0.09;

            // Subtle longitudinal tar crack seams & darkened rubbered tire tracks inside each lane
            float tarSeam = (1.0 - smoothstep(0.0, 0.05, abs(sin(worldX * 2.85 + coarsePatch * 0.6))))
                * smoothstep(0.55, 0.85, valueNoise(float2(worldX * 0.7, worldZ * 0.18)))
                * detailFade;
            float laneTrack = abs(sin((worldX - 0.32) * 3.14159));
            float rubberWear = smoothstep(0.72, 0.98, laneTrack) * asphaltMask * 0.11;

            // Grazing-angle Schlick Fresnel (F0 = 0.04 asphalt/water)
            float ndotv = clamp(belowHorizon / max(1.0 - uHorizonY, 0.25), 0.04, 1.0);
            float om = 1.0 - ndotv;
            float om2 = om * om;
            float fresnel = 0.04 + 0.96 * (om2 * om2 * om);

            // Organic puddles with darkened wet albedo (internal light absorption)
            float puddleField = valueNoise(float2(worldX * 0.42 + 3.7, worldZ * 0.20 + 1.1));
            float puddle = smoothstep(0.38, 0.74, puddleField) * asphaltMask * (0.28 + uWetness * 0.72);

            // Directional elongated sun/sky specular reflection path down the asphalt corridor
            float sunLineDelta = abs(dxNorm - uSunAzimuth * 0.22);
            float sunCorridor = exp(-sunLineDelta * sunLineDelta * (mix(22.0, 8.5, uWetness)));
            float ripple = valueNoise(float2(worldX * 6.8, worldZ * 3.4 - uTime * 0.65));
            float specGlint = smoothstep(0.60, 0.96, ripple) * detailFade * (0.22 + uWetness * 0.78);
            float sunLobe = sunCorridor * (0.22 + 0.78 * puddle + specGlint * 0.48) * fresnel;

            // Blazing cyberpunk dual-tone wet neon curb/billboard reflections projected across left & right lanes
            float speedNorm = clamp(uSpeed / 160.0, 0.0, 1.0);
            float neonWaveL = 0.50 + 0.50 * sin(worldZ * 0.48 - uTime * 2.4);
            float neonWaveR = 0.50 + 0.50 * cos(worldZ * 0.44 - uTime * 2.2);
            float leftEdgeRefl = smoothstep(0.32, 0.92, laneDist) * step(dxNorm, 0.0) * neonWaveL;
            float rightEdgeRefl = smoothstep(0.32, 0.92, laneDist) * step(0.0, dxNorm) * neonWaveR;
            float cyberStrength = (0.34 + uIsNight * 0.34 + uWetness * 0.36 + speedNorm * 0.24)
                * horizonMask * farFogFade * (0.35 + fresnel * 0.65);
            half3 cyberCyan = half3(0.0, 0.96, 1.0);
            half3 cyberMagenta = half3(1.0, 0.14, 0.54);
            half3 cyberViolet = half3(0.62, 0.24, 1.0);
            half3 neonRefl = cyberCyan * leftEdgeRefl * cyberStrength + cyberMagenta * rightEdgeRefl * cyberStrength;

            // Perspective synth-grid pulse sweeping across wet asphalt
            float gridLine = smoothstep(0.955, 0.992, abs(sin(worldZ * 0.72 - uTime * (1.2 + speedNorm * 3.8))));
            float gridAmt = gridLine * asphaltMask * horizonMask * farFogFade * (0.10 + speedNorm * 0.16);

            half3 sunTint = half3(uSunColor.x, uSunColor.y, uSunColor.z);
            half3 horTint = half3(uHorizonColor.x, uHorizonColor.y, uHorizonColor.z);
            half3 reflTint = mix(mix(horTint, cyberViolet, 0.42), mix(cyberCyan, cyberMagenta, 0.45), 0.45);

            float grainSign = step(0.0, micro);
            half3 grainCol = mix(half3(0.010, 0.014, 0.038), half3(0.68, 0.86, 1.0), grainSign);
            float grainAlpha = abs(micro) * asphaltMask * 0.62;

            float darkenAmt = (puddle * 0.22 + rubberWear + tarSeam * 0.18 + shoulderAo * 0.22)
                * horizonMask * farFogFade;
            float specAmt = (sunLobe * (0.82 + uIsNight * 0.42) + puddle * fresnel * 0.58)
                * horizonMask * farFogFade;
            specAmt = specAmt / (specAmt + 0.48);

            // Speed-keyed holographic cyan lane crown sheen
            float crownSheen = (1.0 - smoothstep(0.0, 0.34, abs(dxNorm)))
                * (0.04 + speedNorm * 0.12) * horizonMask;

            half3 rgb = grainCol * grainAlpha * horizonMask
                + reflTint * (specAmt * 0.48)
                + cyberCyan * (crownSheen + gridAmt * 0.72)
                + neonRefl * 0.78
                + half3(0.008, 0.010, 0.030) * darkenAmt;
            float outAlpha = clamp(grainAlpha * horizonMask + darkenAmt + specAmt * 0.38 + crownSheen + gridAmt + (leftEdgeRefl + rightEdgeRefl) * cyberStrength * 0.62, 0.0, 0.62);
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

            // 1. Deep obsidian radial depth vignette (keeps central racing line razor clear)
            float vig = smoothstep(0.32, 0.84, dist);
            float speedVig = vig * (0.24 + uSpeedNorm * 0.22) * uCalmMult;

            // 2. High-impact split-edge cyberpunk chromatic halation (electric cyan left / hot magenta right)
            float edgeGlow = smoothstep(0.34, 0.90, dist) * (0.10 + uSpeedNorm * 0.12 + uNitro * 0.30 + uRedline * 0.18) * uCalmMult;
            half3 leftCyan = half3(0.0, 0.96, 1.0);
            half3 rightMag = half3(1.0, 0.12, 0.54);
            half3 redCol = half3(1.0, 0.10, 0.26);
            float sideMix = smoothstep(-0.32, 0.32, centered.x);
            half3 cyberEdgeCol = mix(leftCyan, rightMag, sideMix);
            half3 bloomCol = mix(cyberEdgeCol, redCol, clamp(uRedline * 0.72, 0.0, 1.0));

            // 3. Electric violet-magenta sky top grade + deep midnight shadow crush
            float topBloom = (1.0 - smoothstep(0.0, 0.48, uv.y)) * (0.11 + uWetness * 0.05) * uCalmMult;
            half3 skyGrade = mix(half3(0.38, 0.08, 0.72), rightMag, smoothstep(0.25, 0.85, uv.y));
            float shadowCrush = smoothstep(0.55, 1.0, uv.y) * (0.09 + uIsNight * 0.04) * uCalmMult;

            // 4. Crisp holographic scanline weave + OLED anti-banding dither
            float scanline = (sin(coord.y * 1.45) * 0.5 + 0.5) * 0.055 * uCalmMult;
            float dither = (fract(sin(dot(coord, float2(12.9898, 78.233)) + uTime) * 43758.5453) - 0.5) * 0.012;

            half3 rgb = half3(0.014, 0.012, 0.045) * (speedVig + shadowCrush + scanline)
                + bloomCol * edgeGlow
                + skyGrade * topBloom
                + half3(dither);
            float alpha = clamp(speedVig + shadowCrush + edgeGlow * 0.82 + topBloom * 0.68 + scanline, 0.0, 0.48);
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

            // Dual sweeping cyberpunk neon softbox ceiling bars (electric cyan + hot magenta)
            float sweepL = 0.34 + sin(uTime * 0.52) * 0.16;
            float sweepR = 0.66 - sin(uTime * 0.52) * 0.16;
            float boxL = exp(-pow((uv.x - sweepL) * 4.8, 2.0)) * (1.0 - smoothstep(0.0, 0.72, uv.y));
            float boxR = exp(-pow((uv.x - sweepR) * 4.8, 2.0)) * (1.0 - smoothstep(0.0, 0.72, uv.y));
            float sideRimL = exp(-pow((uv.x - 0.05) * 6.0, 2.0)) * 0.44;
            float sideRimR = exp(-pow((uv.x - 0.95) * 6.0, 2.0)) * 0.44;

            // Perspective holographic neon floor grid + pulsing depth ring underneath bike
            float floorDepth = max(c.y, 0.015);
            float perspZ = 1.0 / floorDepth;
            float gx = c.x * perspZ * 1.05;
            float gz = perspZ * 0.58 - uTime * 0.42;
            float tile = smoothstep(0.91, 0.985, abs(sin(gx * 3.14159)))
                + smoothstep(0.92, 0.985, abs(sin(gz * 3.14159)));
            float tileFade = clamp(1.0 - perspZ * 0.065, 0.0, 1.0) * isFloor;

            // Subtle radial cyber energy ring pulsing out from the bike pedestal
            float pedDist = length(float2(c.x * 2.1, c.y * 5.2));
            float ringWave = exp(-pow((pedDist - fract(uTime * 0.32) * 1.45) * 12.0, 2.0)) * isFloor * 0.22;

            // Grazing-angle wet concrete reflection glow underneath bike pedestal
            float halo = exp(-(c.x * c.x * 6.8 + c.y * c.y * 20.0));
            float floorStreakL = exp(-pow((uv.x - sweepL) * 5.4, 2.0)) * isFloor * (0.14 + uWetness * 0.14)
                * (1.0 - smoothstep(0.0, 0.42, c.y));
            float floorStreakR = exp(-pow((uv.x - sweepR) * 5.4, 2.0)) * isFloor * (0.12 + uWetness * 0.12)
                * (1.0 - smoothstep(0.0, 0.42, c.y));

            half3 cyberCyan = half3(0.0, 0.94, 1.0);
            half3 cyberMagenta = half3(1.0, 0.16, 0.52);
            half3 bikeCol = half3(uBikeColor.x, uBikeColor.y, uBikeColor.z);
            half3 accCol = half3(uAccentColor.x, uAccentColor.y, uAccentColor.z);
            half3 baseBg = mix(half3(0.022, 0.028, 0.068), half3(0.012, 0.015, 0.036), uv.y);

            // Ultra-fine scanline horizon haze + micro grain
            float horizonBand = exp(-pow(c.y * 10.5, 2.0)) * 0.18;
            float grain = (hash21(floor(coord)) - 0.5) * 0.016;

            half3 rgb = baseBg
                + cyberCyan * (boxL * 0.14 + floorStreakL * 0.65 + sideRimL * 0.32 + ringWave + horizonBand * 0.45)
                + cyberMagenta * (boxR * 0.13 + floorStreakR * 0.58 + sideRimR * 0.32 + horizonBand * 0.35)
                + bikeCol * (halo * 0.24)
                + accCol * (halo * 0.14 + tile * tileFade * 0.11)
                + half3(grain);

            // Keep edges framed cleanly in deep obsidian cyber mood
            float vig = smoothstep(0.44, 0.96, length((uv - float2(0.5, 0.48)) * float2(1.05, 1.0)));
            rgb = mix(rgb, half3(0.010, 0.014, 0.028), vig * 0.62);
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
