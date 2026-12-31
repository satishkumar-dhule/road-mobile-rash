package com.satishkumardhule.apexrash.ui.rash.gl3d

import android.opengl.GLES30
import android.util.Log

/**
 * Production GLSL ES 3.0 shaders for sunlit stylized mid-poly 3D arcade racing:
 * - Real PCF soft shadow mapping pass
 * - Clearcoat PBR-inspired lighting (metalness 0.15, roughness 0.2, clearcoat 1.0, clearcoatRoughness 0.1)
 * - Procedural sky/horizon environment reflection map
 * - Hemisphere ambient + warm directional sunlight + exponential distance fog (FogExp2)
 * - ACESFilmicToneMapping + sRGB output
 * - Gradient sunlit sky dome with volumetric-style drifting clouds
 * - Unlit additive bloom / contact shadow / particle sprites
 */
object GlShaders {
    private const val TAG = "GlShaders"

    // 1. Directional Shadow Depth Pass
    const val DEPTH_VS = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        uniform mat4 uLightMVP;
        void main() {
            gl_Position = uLightMVP * vec4(aPos, 1.0);
        }
    """

    const val DEPTH_FS = """#version 300 es
        precision mediump float;
        void main() {
            // Hardware writes gl_FragCoord.z to depth buffer
        }
    """

    // 1b. Instanced Directional Shadow Depth Pass (trees & Jersey barriers in 1 draw call!)
    const val DEPTH_INST_VS = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 4) in vec4 aInstPosScale; // xyz = translation, w = uniform scale
        layout(location = 5) in float aInstRotY;    // yaw radians
        uniform mat4 uLightVP;
        void main() {
            float c = cos(aInstRotY);
            float s = sin(aInstRotY);
            vec3 sp = aPos * aInstPosScale.w;
            vec3 wp = vec3(
                sp.x * c + sp.z * s + aInstPosScale.x,
                sp.y + aInstPosScale.y,
                -sp.x * s + sp.z * c + aInstPosScale.z
            );
            gl_Position = uLightVP * vec4(wp, 1.0);
        }
    """

    // 2. Main Stylized PBR Clearcoat + PCF Shadows + FogExp2 + ACES Filmic Shader
    const val PBR_VS = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in vec3 aColor;

        uniform mat4 uModel;
        uniform mat4 uViewProj;
        uniform mat4 uLightVP;

        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        out vec3 vLocalPos;
        out vec2 vUv;
        out vec3 vColor;
        out vec4 vShadowCoord;

        void main() {
            vLocalPos = aPos;
            vec4 worldPos = uModel * vec4(aPos, 1.0);
            vWorldPos = worldPos.xyz;
            // Normal transform assumes uniform-friendly scales / rotations
            mat3 nMat = mat3(uModel);
            vWorldNormal = normalize(nMat * aNormal);
            vUv = aUv;
            vColor = aColor;
            vShadowCoord = uLightVP * worldPos;
            gl_Position = uViewProj * worldPos;
        }
    """

    // 2b. GPU-Instanced PBR Vertex Shader (pine trees, shrubs, concrete barriers — ~200 draws -> 3!)
    const val PBR_INST_VS = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in vec3 aColor;
        layout(location = 4) in vec4 aInstPosScale; // xyz = translation, w = uniform scale
        layout(location = 5) in float aInstRotY;    // yaw radians
        layout(location = 6) in vec3 aInstTint;     // per-instance RGB color modulation

        uniform mat4 uViewProj;
        uniform mat4 uLightVP;

        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        out vec3 vLocalPos;
        out vec2 vUv;
        out vec3 vColor;
        out vec4 vShadowCoord;

        void main() {
            vLocalPos = aPos;
            float c = cos(aInstRotY);
            float s = sin(aInstRotY);
            vec3 sp = aPos * aInstPosScale.w;
            vec3 wp = vec3(
                sp.x * c + sp.z * s + aInstPosScale.x,
                sp.y + aInstPosScale.y,
                -sp.x * s + sp.z * c + aInstPosScale.z
            );
            vec3 wn = vec3(
                aNormal.x * c + aNormal.z * s,
                aNormal.y,
                -aNormal.x * s + aNormal.z * c
            );
            vWorldPos = wp;
            vWorldNormal = normalize(wn);
            vUv = aUv;
            vColor = aColor * aInstTint;
            vShadowCoord = uLightVP * vec4(wp, 1.0);
            gl_Position = uViewProj * vec4(wp, 1.0);
        }
    """

    const val PBR_FS = """#version 300 es
        precision highp float;

        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        in vec3 vLocalPos;
        in vec2 vUv;
        in vec3 vColor;
        in vec4 vShadowCoord;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;        // Normalized direction TO the sun
        uniform vec3 uSunColor;
        uniform vec3 uSkyColor;
        uniform vec3 uGroundColor;
        uniform vec3 uFogColor;
        uniform float uFogDensity;

        uniform vec3 uTint;          // Car body clearcoat tint (multiplies vColor when uUseTint > 0.5)
        uniform float uUseTint;
        uniform float uMetalness;    // 0.15 for car paint
        uniform float uRoughness;    // 0.20 for car paint
        uniform float uClearcoat;    // 1.0 for car paint
        uniform float uClearcoatRoughness; // 0.10 for car paint
        uniform float uEnvStrength;  // Procedural sky/horizon reflection intensity
        uniform vec3 uEmissive;      // Self-illuminated brake lights / blinkers / headlights
        uniform float uAmbientBoost; // Foliage ambient lift so shaded pines stay rich cool green

        uniform sampler2D uAlbedoTex;
        uniform float uUseTex;
        uniform float uUsePackedRough; // 1.0 on highway asphalt: texture alpha encodes surface roughness
        uniform sampler2D uShadowMap;
        uniform float uShadowsEnabled;
        uniform sampler2D uEnvMap;
        uniform float uAlpha;
        uniform float uTime;
        uniform float uWetRoad;
        uniform float uDamage;       // 0.0 pristine -> 1.0 charred & crumpled wreck

        out vec4 fragColor;

        // Equirectangular PMREM-style Golden-Hour Sky/Horizon Environment Map Lookup
        vec3 sampleSkyEnv(vec3 R, float rough) {
            vec3 d = normalize(R);
            float u = atan(d.z, d.x) * 0.15915494 + 0.5;
            float v = asin(clamp(d.y, -1.0, 1.0)) * 0.31830989 + 0.5;
            float lod = clamp(rough * 5.0, 0.0, 5.0);
            vec3 envSample = textureLod(uEnvMap, vec2(u, 1.0 - v), lod).rgb;
            vec3 envLin = envSample * envSample;
            float rDotS = max(dot(d, uSunDir), 0.0001);
            envLin += uSunColor * (pow(rDotS, 18.0) * 0.55 + pow(rDotS, 128.0) * 2.8);
            return envLin;
        }

        // Fast 4-Tap Rotated Poisson PCF Soft Shadow Map (>55% fewer texture fetches than 3x3 grid!)
        float computeShadow(vec3 N, vec3 L) {
            if (uShadowsEnabled < 0.5) return 1.0;
            vec3 proj = vShadowCoord.xyz / max(vShadowCoord.w, 0.0001);
            proj = proj * 0.5 + 0.5;
            if (proj.z > 1.0 || proj.x < 0.0 || proj.x > 1.0 || proj.y < 0.0 || proj.y > 1.0) {
                return 1.0;
            }
            float bias = max(0.0020 * (1.0 - max(dot(N, L), 0.0)), 0.0007);
            vec2 texel = vec2(1.0 / 1024.0) * 1.38;
            float lit = 0.0;
            lit += (proj.z - bias <= texture(uShadowMap, proj.xy + vec2(-0.68, -0.34) * texel).r) ? 1.0 : 0.0;
            lit += (proj.z - bias <= texture(uShadowMap, proj.xy + vec2( 0.72, -0.26) * texel).r) ? 1.0 : 0.0;
            lit += (proj.z - bias <= texture(uShadowMap, proj.xy + vec2(-0.24,  0.74) * texel).r) ? 1.0 : 0.0;
            lit += (proj.z - bias <= texture(uShadowMap, proj.xy + vec2( 0.32,  0.62) * texel).r) ? 1.0 : 0.0;
            float shadow = lit * 0.25;
            float edge = max(abs(proj.x - 0.5), abs(proj.y - 0.5));
            float fade = 1.0 - smoothstep(0.40, 0.50, edge);
            return mix(1.0, shadow, fade * 0.92);
        }

        // Atmospheric cloud shadow projection drifting gently over the landscape
        float computeCloudShadow(vec3 wp) {
            vec2 cUv = wp.xz * 0.008 + vec2(uTime * 0.014, uTime * 0.007);
            float c1 = sin(cUv.x * 2.4 + cos(cUv.y * 2.0)) * 0.5 + 0.5;
            float c2 = cos(cUv.x * 4.8 - cUv.y * 3.6 + uTime * 0.02) * 0.5 + 0.5;
            float cCover = smoothstep(0.42, 0.78, c1 * 0.65 + c2 * 0.35);
            return mix(1.0, 0.72, cCover);
        }

        // Interleaved gradient noise micro-dither to eliminate 8-bit banding on sky & matte asphalt
        float filmDither(vec2 fragXY) {
            return fract(52.9829189 * fract(dot(fragXY, vec2(0.06711056, 0.00583715)))) - 0.5;
        }

        // Subtle cinema warm-key / cool-indigo shadow split-tone
        vec3 cinemaSplitTone(vec3 col) {
            float luma = dot(col, vec3(0.2126, 0.7152, 0.0722));
            vec3 shadowCool = vec3(0.90, 0.96, 1.08);
            vec3 highlightWarm = vec3(1.08, 1.02, 0.93);
            vec3 grade = mix(shadowCool, highlightWarm, smoothstep(0.08, 0.74, luma));
            return col * grade;
        }

        // GGX / Trowbridge-Reitz Normal Distribution Function for crisp automotive clearcoat highlights
        float distributionGGX(float NdotH, float roughness) {
            float a = roughness * roughness;
            float a2 = max(a * a, 0.0004);
            float denom = (NdotH * NdotH * (a2 - 1.0) + 1.0);
            return a2 / max(3.14159265 * denom * denom, 0.0001);
        }

        // Schlick-GGX Geometry Term
        float geometrySchlickGGX(float NdotX, float roughness) {
            float r = roughness + 1.0;
            float k = (r * r) * 0.125;
            return NdotX / max(NdotX * (1.0 - k) + k, 0.0001);
        }

        // ACES Filmic Tone Mapping
        vec3 acesFilm(vec3 x) {
            const float a = 2.51;
            const float b = 0.03;
            const float c = 2.43;
            const float d = 0.59;
            const float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(L + V);

            // Base linear albedo & optional packed asphalt gloss/roughness channel
            vec3 baseColor = (uUseTint > 0.5) ? (uTint * vColor) : vColor;
            float effRough = uRoughness;
            float effEnv = uEnvStrength;
            float asphaltGlint = (uUsePackedRough > 0.5) ? 0.28 : 0.38;
            if (uUseTex > 0.5) {
                vec4 texSample = texture(uAlbedoTex, vUv);
                baseColor *= texSample.rgb * texSample.rgb;
                if (uUsePackedRough > 0.5) {
                    // Asphalt alpha channel: low alpha in tire ruts = glossy sunset streak reflection!
                    float wetness = clamp(uWetRoad, 0.0, 1.0);
                    effRough = mix(clamp(texSample.a * 0.85, 0.18, 0.92), 0.08, wetness * 0.70);
                    effEnv = mix(mix(0.46, 0.06, effRough), 0.65, wetness * 0.78);
                    asphaltGlint = mix(asphaltGlint, 1.25, wetness * 0.85);
                }
            } else {
                baseColor = baseColor * baseColor;
            }

            // Gradual procedural vehicle wrecking (scuffs -> bare metal/soot -> charred hull + ember cracks)
            float dmg = clamp(uDamage, 0.0, 1.0);
            float dmgEmber = 0.0;
            float effClearcoat = uClearcoat;
            if (dmg > 0.02) {
                vec3 dp = vLocalPos * 3.4;
                float n1 = sin(dp.x * 3.1 + sin(dp.z * 2.7)) * 0.5 + 0.5;
                float n2 = cos(dp.z * 6.3 - dp.y * 5.2 + sin(dp.x * 4.8)) * 0.5 + 0.5;
                float scuff = n1 * 0.6 + n2 * 0.4;
                // Concentrate scorching near front engine bay (z < 0) and outer corners (|x| > 0.4)
                float hoodMask = smoothstep(0.65, -1.65, vLocalPos.z) * smoothstep(0.15, 0.72, vLocalPos.y);
                float sideScrape = smoothstep(0.45, 0.92, abs(vLocalPos.x));
                float damageField = clamp(scuff * 0.68 + hoodMask * 0.48 + sideScrape * 0.34, 0.0, 1.0);

                // Stage 1: matte primer scuffs & scratched clearcoat
                float s1 = smoothstep(0.10, 0.48, dmg) * smoothstep(0.42, 0.78, damageField);
                baseColor = mix(baseColor, vec3(0.24, 0.24, 0.26), s1 * 0.62);
                effRough = mix(effRough, 0.78, s1 * 0.85);
                effClearcoat = mix(effClearcoat, 0.08, s1 * 0.88);
                effEnv = mix(effEnv, 0.06, s1 * 0.75);

                // Stage 2: brushed bare steel dents & heavy dark oil soot across hood/fenders
                float s2 = smoothstep(0.38, 0.78, dmg) * smoothstep(0.32, 0.70, damageField);
                vec3 sootOrSteel = (n2 > 0.68 && sideScrape > 0.35) ? vec3(0.44, 0.45, 0.47) : vec3(0.06, 0.055, 0.05);
                baseColor = mix(baseColor, sootOrSteel, s2 * 0.82);
                effRough = mix(effRough, 0.92, s2 * 0.85);
                effClearcoat *= (1.0 - s2 * 0.88);

                // Stage 3: blackened charred shell + pulsing under-hood glowing fire cracks
                float s3 = smoothstep(0.74, 1.0, dmg);
                baseColor = mix(baseColor, vec3(0.032, 0.028, 0.026), s3 * (0.58 + hoodMask * 0.36));
                effClearcoat *= (1.0 - s3 * 0.95);
                float flicker = 0.68 + 0.32 * sin(uTime * 19.0 + dp.x * 5.0 + dp.z * 7.0);
                dmgEmber = s3 * hoodMask * smoothstep(0.56, 0.84, scuff) * flicker * 2.2;
            }

            float NdotL = max(dot(N, L), 0.0);
            float wrapNdotL = max((dot(N, L) + 0.28) / 1.28, 0.0);
            float diffLight = mix(NdotL, wrapNdotL, 0.32);
            float NdotV = max(dot(N, V), 0.001);
            float NdotH = max(dot(N, H), 0.0001);
            float shadow = computeShadow(N, L) * computeCloudShadow(vWorldPos);

            // Rich warm-sun vs cool-indigo hemisphere fill for crisp Forza-style depth
            float hemi = N.y * 0.5 + 0.5;
            vec3 skyFill = mix(uSkyColor * vec3(0.66, 0.80, 1.14), uSkyColor, shadow);
            vec3 ambient = mix(uGroundColor * 0.86, skyFill, hemi) * (0.72 * max(uAmbientBoost, 1.0));
            if (uAmbientBoost > 1.2) {
                ambient = max(ambient, vec3(0.20, 0.24, 0.22));
            }
            vec3 shadowTint = mix(vec3(0.46, 0.60, 0.88), vec3(1.0), shadow);
            ambient *= mix(shadowTint, vec3(1.0), clamp(uAmbientBoost - 1.0, 0.0, 0.65));

            // Punchy sunlit diffuse key
            vec3 diffuseColor = baseColor * (1.0 - uMetalness * 0.82);
            vec3 directDiff = diffuseColor * uSunColor * mix(diffLight * shadow, NdotL * shadow, 0.74) * 1.28;

            // Golden studio Fresnel rim on car shoulders, glass & sunlit foliage
            float rimFresnel = pow(clamp(1.0 - NdotV, 0.0001, 1.0), 2.8);
            vec3 rimLight = vec3(0.0);
            if (uAmbientBoost > 1.2) {
                rimLight = uSunColor * rimFresnel * max(dot(-V, L), 0.14) * 0.38;
            } else if (effClearcoat > 0.35) {
                rimLight = uSunColor * rimFresnel * max(dot(N, L) * 0.5 + 0.5, 0.28) * 0.34;
            }

            // Physically-based GGX microfacet specular + Schlick Fresnel
            float safeRough = clamp(effRough, 0.06, 0.96);
            vec3 F0 = mix(vec3(0.04), baseColor, uMetalness);
            float HdotV = max(dot(H, V), 0.0001);
            vec3 F = F0 + (1.0 - F0) * pow(clamp(1.0 - HdotV, 0.0001, 1.0), 5.0);
            float D = distributionGGX(NdotH, safeRough);
            float G = geometrySchlickGGX(NdotV, safeRough) * geometrySchlickGGX(max(NdotL, 0.001), safeRough);
            vec3 ggxSpec = (D * G * F) / max(4.0 * NdotV * max(NdotL, 0.001), 0.04);
            vec3 directSpec = min(ggxSpec, vec3(6.0)) * uSunColor * max(NdotL, 0.06) * mix(0.24, 1.0, shadow) * (asphaltGlint * 1.15);

            // Crisp automotive lacquer clearcoat layer + rich sky/horizon reflection
            vec3 clearcoatSpec = vec3(0.0);
            vec3 envContrib = vec3(0.0);
            if (effClearcoat > 0.01 || effEnv > 0.01) {
                vec3 R = reflect(-V, N);
                vec3 baseEnv = sampleSkyEnv(R, safeRough);
                vec3 ccEnv = (effClearcoat > 0.05) ? sampleSkyEnv(R, clamp(uClearcoatRoughness, 0.05, 0.8)) : baseEnv;
                float ccRoughSafe = clamp(uClearcoatRoughness, 0.06, 0.65);
                float ccD = distributionGGX(NdotH, ccRoughSafe);
                float ccFresnel = 0.06 + 0.94 * pow(clamp(1.0 - NdotV, 0.0001, 1.0), 3.6);
                clearcoatSpec = min(vec3(ccD * ccFresnel * 0.42), vec3(4.5)) * uSunColor * effClearcoat * NdotL * shadow;
                envContrib = mix(baseEnv, ccEnv, effClearcoat) * mix(0.20, ccFresnel, 0.86) * (effEnv + effClearcoat * 0.46);
            }

            vec3 dmgGlow = vec3(1.0, 0.34, 0.04) * dmgEmber;
            vec3 color = ambient * baseColor + directDiff + directSpec + clearcoatSpec + envContrib + rimLight + uEmissive + dmgGlow;

            // Height-aware aerial perspective haze (crystal-clear hero zone 0..104m, luminous golden fade 104..310m)
            float dist = length(uCamPos - vWorldPos);
            float fogT = clamp((dist - 104.0) / 206.0, 0.0, 1.0);
            float lowHeightBoost = 1.0 + clamp((4.8 - vWorldPos.y) * 0.08, 0.0, 0.34);
            float fogFactor = smoothstep(0.0, 1.0, fogT) * (0.48 + clamp(uFogDensity * 44.0, 0.0, 0.28)) * lowHeightBoost;
            vec3 linearFog = uFogColor * uFogColor;
            color = mix(color, linearFog, clamp(fogFactor, 0.0, 0.82));

            // Cinema split-tone + punchy ACESFilmicToneMapping + saturation lift + sRGB + micro-dither
            color = cinemaSplitTone(color);
            color = acesFilm(color * 1.12);
            float lumaOut = dot(color, vec3(0.2126, 0.7152, 0.0722));
            color = mix(vec3(lumaOut), color, 1.09);
            color = pow(max(color, vec3(0.0001)), vec3(0.4545));
            color += filmDither(gl_FragCoord.xy) / 255.0;
            fragColor = vec4(clamp(color, 0.0, 1.0), clamp(uAlpha, 0.05, 1.0));
        }
    """

    // 3. Sunlit Sky Dome with Soft Volumetric-Style Drifting Clouds
    const val SKY_VS = """#version 300 es
        precision highp float;
        layout(location = 0) in vec2 aPos;
        out vec2 vNdc;
        void main() {
            vNdc = aPos;
            gl_Position = vec4(aPos, 0.9999, 1.0);
        }
    """

    // 3. Fast Pre-Baked Biome-Driven Sky Dome (zero per-pixel FBM loops!)
    const val SKY_FS = """#version 300 es
        precision highp float;
        in vec2 vNdc;
        uniform mat4 uInvProj;
        uniform mat4 uInvViewRot;
        uniform vec3 uSunDir;
        uniform float uTime;
        uniform sampler2D uSkyTex;
        uniform vec3 uSkyTintTop;
        uniform vec3 uSkyTintHorizon;
        uniform vec3 uSunGlowColor;
        uniform float uSkyNightMix;
        out vec4 fragColor;

        void main() {
            vec4 clip = vec4(vNdc, 1.0, 1.0);
            vec4 eye = uInvProj * clip;
            vec3 dir = normalize((uInvViewRot * vec4(eye.xyz / eye.w, 0.0)).xyz);

            // Sample pre-baked equirectangular dome with gentle horizontal cloud drift
            float u = atan(dir.z, dir.x) * 0.15915494 + 0.5 + uTime * 0.0022;
            float v = asin(clamp(dir.y, -1.0, 1.0)) * 0.31830989 + 0.5;
            vec3 skyTex = texture(uSkyTex, vec2(u, 1.0 - v)).rgb;

            // Use pre-baked equirectangular dome for sculpted drifting cloud luminance tinted faithfully to the track biome
            float elev = clamp(dir.y * 1.45, 0.0, 1.0);
            vec3 biomeGrad = mix(uSkyTintHorizon, uSkyTintTop, pow(elev, 0.54));
            float cloudLuma = dot(skyTex, vec3(0.299, 0.587, 0.114));
            float cloudMask = smoothstep(0.56, 0.88, cloudLuma) * smoothstep(0.02, 0.22, dir.y);
            vec3 cloudLight = mix(uSkyTintHorizon, uSunGlowColor, 0.45) * (1.06 + 0.14 * (1.0 - uSkyNightMix));
            vec3 sky = mix(biomeGrad, mix(biomeGrad * 0.72, cloudLight, 0.68), cloudMask * 0.72);
            sky = mix(sky, sky * (0.90 + cloudLuma * 0.22), 0.35);

            // Dramatic biome-tinted sun disc, luminous horizon scatter band & warm/cool halo
            float sunDot = max(dot(dir, normalize(uSunDir)), 0.0001);
            float sunVis = 1.0 - uSkyNightMix * 0.68;
            float horizonBand = exp(-abs(dir.y) * 5.2);
            sky += mix(uSkyTintHorizon, uSunGlowColor, 0.55) * horizonBand * (0.28 * sunVis);
            sky += uSunGlowColor * pow(sunDot, 4.5) * (0.34 * sunVis);
            sky += uSunGlowColor * pow(sunDot, 36.0) * (0.52 * sunVis);
            sky += mix(uSunGlowColor, vec3(1.0, 0.98, 0.92), 0.65) * smoothstep(0.9962, 0.9991, sunDot) * (1.22 * sunVis);

            // Micro-dither sky gradients to eliminate 8-bit banding completely
            float skyDither = (fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5) / 255.0;
            fragColor = vec4(clamp(sky + skyDither, 0.0, 1.0), 1.0);
        }
    """

    // 4. Unlit Billboard / Contact Shadow / Bloom / Particles Shader
    const val SPRITE_VS = """#version 300 es
        precision highp float;
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec2 aUv;
        uniform mat4 uMVP;
        out vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SPRITE_FS = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform sampler2D uTex;
        uniform vec4 uColor;
        uniform float uUseTex;
        out vec4 fragColor;
        void main() {
            vec4 tex = (uUseTex > 0.5) ? texture(uTex, vUv) : vec4(1.0);
            vec4 outCol = tex * uColor;
            if (outCol.a < 0.01) discard;
            fragColor = outCol;
        }
    """

    fun compileProgram(vsSource: String, fsSource: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vsSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fsSource)
        if (vs == 0 || fs == 0) return 0
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val linked = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, linked, 0)
        if (linked[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
            GLES30.glDeleteProgram(prog)
            return 0
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            Log.e(TAG, "Shader compile error ($type): ${GLES30.glGetShaderInfoLog(shader)}")
            GLES30.glDeleteShader(shader)
            return 0
        }
        return shader
    }
}
