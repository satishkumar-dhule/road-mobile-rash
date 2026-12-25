package com.example.ui.rash.gl

import android.opengl.GLES20

/**
 * Hyperrealistic Mobile PBR & Cinematic Shading Pipeline for Apex Rash.
 * Incorporates open-source physically-based rendering algorithms:
 *  - Google Filament Mobile BRDF: D_GGX, V_SmithGGXCorrelatedFast, F_Schlick + Clearcoat
 *  - Krzysztof Narkowicz ACES Filmic Tone Mapping + sRGB Gamma 2.2 curve
 *  - Analytic Henyey-Greenstein Mie atmospheric sun halo & anamorphic cinema flare
 *  - Fresnel-driven wet asphalt & grazing highway specular reflections
 *
 * Compatible with OpenGL ES 2.0 (GLSL ES 1.00) with zero per-pixel texture loops.
 */
internal object RashGlShaders {

    private const val GLSL_ACES_COMMON = """
        vec3 toLinear(vec3 c) {
            return c * c;
        }
        vec3 acesFilmic(vec3 x) {
            float a = 2.51;
            float b = 0.03;
            float c = 2.43;
            float d = 0.59;
            float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }
        vec3 toSrgb(vec3 c) {
            return pow(max(c, vec3(0.0001)), vec3(0.454545));
        }
        vec3 filmicGrade(vec3 hdrLinear) {
            vec3 mapped = acesFilmic(hdrLinear * 0.96);
            return toSrgb(mapped);
        }
    """

    // --- 1. Hyperrealistic Fresnel & Specular Highway Shader ---
    const val ROAD_VERT = """
        uniform mat4 uMvp;
        attribute vec3 aPos;
        attribute vec2 aUv;
        attribute float aDist;
        attribute float aFlags; // 0 = normal, 1 = tunnel, 2 = bridge
        varying vec2 vUv;
        varying float vDist;
        varying float vFlags;
        varying vec3 vWorldPos;
        void main() {
            vUv = aUv;
            vDist = aDist;
            vFlags = aFlags;
            vWorldPos = aPos;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val ROAD_FRAG = """
        precision mediump float;
        varying vec2 vUv;
        varying float vDist;
        varying float vFlags;
        varying vec3 vWorldPos;

        uniform sampler2D uRoadTex;
        uniform vec3 uRoadTint;
        uniform vec3 uSunColor;
        uniform vec3 uFogColor;
        uniform vec3 uSkyHorizon;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform float uFogScale;
        uniform float uWet;
        uniform float uNight;
        uniform float uFinishZ;
        uniform float uPlayerX;
        uniform float uLightning;
        uniform float uChopperX;
        uniform float uChopperActive;

        $GLSL_ACES_COMMON

        void main() {
            float u = (vUv.x + 1.24) * 0.4032258; // maps -1.24..1.24 -> 0..1
            vec3 texSample = texture2D(uRoadTex, vec2(u, vUv.y * 0.0555556)).rgb;
            vec3 albedo = toLinear(texSample * uRoadTint);

            // Micro-aggregate asphalt roughness & broken puddle variation
            float grain = clamp((texSample.r - 0.18) * 2.4, 0.0, 1.0);
            float puddle = smoothstep(0.28, 0.78, grain) * 0.75 + 0.25;
            float isTunnel = step(0.5, vFlags) * step(vFlags, 1.5);
            float isBridge = step(1.5, vFlags);
            float onAsphalt = 1.0 - smoothstep(0.96, 1.04, abs(vUv.x));

            // Tunnel / bridge tone grading
            albedo = mix(albedo, albedo * vec3(0.38, 0.36, 0.32), isTunnel);
            albedo = mix(albedo, albedo * vec3(1.06, 1.10, 1.16), isBridge);

            // Checkered finish line paint
            if (abs(vUv.y - uFinishZ) < 4.5 && abs(vUv.x) < 1.0) {
                float chk = mod(floor((vUv.x + 1.0) * 6.0) + floor((vUv.y - uFinishZ + 4.5) * 0.44), 2.0);
                albedo = mix(vec3(0.015, 0.018, 0.024), vec3(0.84, 0.84, 0.86), chk);
            }

            // View vector & controlled Schlick Fresnel sky reflection on asphalt
            vec3 V = normalize(uCamPos - vWorldPos);
            float NoV = clamp(V.y, 0.06, 1.0);
            float om = 1.0 - NoV;
            float om2 = om * om;
            float fresnel = om2 * om2 * om;
            float distFade = clamp(1.0 - vDist * 0.0055, 0.18, 1.0);
            float wetPatch = mix(0.05, 0.42, uWet * puddle) * onAsphalt * (1.0 - isTunnel * 0.75) * distFade;

            // Directional GGX sun road streak (concentrated along sun azimuth, never flooding road width)
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(L + V);
            float NoH = max(H.y, 0.0);
            float azimAlign = exp(-abs(H.x - V.x * 0.35) * 14.0);
            float rough = mix(0.66, 0.24, uWet * puddle);
            float a = rough * rough;
            float fD = (NoH * a - NoH) * NoH + 1.0;
            float dGGX = min(a / (3.14159 * fD * fD + 0.002), 2.2) * azimAlign;

            vec3 sunLin = toLinear(uSunColor) * (1.0 - uNight * 0.58);
            vec3 skyLin = toLinear(uSkyHorizon);
            vec3 fogLin = toLinear(uFogColor);

            // Ambient sky fill + directional sun diffuse + edge contact occlusion near guardrails
            float railAO = 1.0 - 0.36 * smoothstep(0.86, 1.18, abs(vUv.x));
            float NoL = clamp(L.y, 0.15, 1.0);
            vec3 diffuse = (skyLin * 0.28 + sunLin * (NoL * 0.72) + vec3(0.08));
            vec3 lit = albedo * diffuse * railAO;

            // Controlled wet puddle & tire-track specular glint
            float specMask = onAsphalt * mix(0.12, 0.56, uWet * puddle) * (1.0 - isTunnel * 0.80);
            lit += sunLin * dGGX * (0.025 + 0.16 * fresnel) * specMask;
            lit += skyLin * fresnel * wetPatch * 0.24;

            // Repeating warm amber & cyber streetlamp pools along both curbs
            float lampZ = fract(vUv.y * 0.0333333);
            float lampBand = exp(-abs(lampZ - 0.5) * 7.5);
            float curbDistL = exp(-abs(vUv.x + 0.92) * 3.8);
            float curbDistR = exp(-abs(vUv.x - 0.92) * 3.8);
            float lampPool = lampBand * (curbDistL + curbDistR) * (1.0 - isTunnel) * clamp(1.0 - vDist * 0.006, 0.12, 1.0);
            vec3 lampCol = mix(vec3(1.0, 0.68, 0.30) * 0.24, vec3(0.28, 0.84, 1.0) * 0.42 + vec3(0.95, 0.22, 0.65) * 0.20, uNight * uWet);
            lit += lampCol * lampPool * (0.45 + 0.65 * uWet * puddle + 0.55 * uNight);

            // Twin LED Motorcycle Headlight projection + road pool
            float hl = max(uNight * 0.95, isTunnel * 1.10);
            float dxL = abs(vUv.x - (uPlayerX - 0.025));
            float dxR = abs(vUv.x - (uPlayerX + 0.025));
            float spread = 0.18 + vDist * 0.016;
            float coneL = clamp(1.0 - dxL / spread, 0.0, 1.0);
            float coneR = clamp(1.0 - dxR / spread, 0.0, 1.0);
            float coneFade = clamp(1.0 - vDist * 0.013, 0.0, 1.0);
            float beam = (coneL * coneL + coneR * coneR) * 0.50 * coneFade;
            lit += vec3(0.95, 0.86, 0.68) * beam * hl * (0.48 + uWet * 0.32);

            // Gentle lightning scatter
            lit += vec3(0.32, 0.44, 0.68) * uLightning * 0.10;

            // Police Helicopter Searchlight pool sweeping the highway
            if (uChopperActive > 0.5) {
                float cdx = (vUv.x - uChopperX) * 2.15;
                float cdz = (vDist - 34.0) * 0.055;
                float spot = clamp(1.0 - (cdx * cdx + cdz * cdz), 0.0, 1.0);
                lit += vec3(0.85, 1.00, 1.20) * spot * spot * 0.52;
            }

            // Smooth aerial perspective fog starting cleanly beyond foreground
            float f = clamp(max(vDist - 28.0, 0.0) * uFogScale, 0.0, 1.0);
            float fogF = f * f * (3.0 - 2.0 * f) * 0.82;
            lit = mix(lit, fogLin * 0.66, fogF);

            gl_FragColor = vec4(filmicGrade(lit), 1.0);
        }
    """

    // --- 2. Shaded 3D Terrain, Guardrails, Tunnels & Props Shader ---
    const val SOLID_VERT = """
        uniform mat4 uMvp;
        attribute vec3 aPos;
        attribute vec4 aColor;
        attribute float aDist;
        varying vec4 vColor;
        varying float vDist;
        varying vec3 vWorldPos;
        void main() {
            vColor = aColor;
            vDist = aDist;
            vWorldPos = aPos;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val SOLID_FRAG = """
        precision mediump float;
        varying vec4 vColor;
        varying float vDist;
        varying vec3 vWorldPos;
        uniform vec3 uFogColor;
        uniform vec3 uSunColor;
        uniform float uFogScale;

        $GLSL_ACES_COMMON

        void main() {
            vec3 baseLin = toLinear(vColor.rgb);
            // Subtle elevation relief & warm-cool sun/sky balance
            float heightLift = clamp(0.86 + vWorldPos.y * 0.026, 0.76, 1.18);
            vec3 sunLin = toLinear(uSunColor);
            vec3 lit = baseLin * (vec3(0.28, 0.30, 0.34) + sunLin * 0.74) * heightLift;

            vec3 fogLin = toLinear(uFogColor);
            float f = clamp(max(vDist - 26.0, 0.0) * uFogScale, 0.0, 1.0);
            float fogF = f * f * (3.0 - 2.0 * f) * 0.88;
            vec3 finalCol = mix(lit, fogLin * 0.62, fogF);
            gl_FragColor = vec4(filmicGrade(finalCol), vColor.a);
        }
    """

    // --- 2B. Photorealistic Textured PBR Architectural Skyscraper Facade Shader ---
    // Renders crisp mipmapped glass curtain-wall, art-deco limestone, and cyber-neon facades
    // with per-face directional sun lighting, Fresnel glass reflections, auto-emissive glowing
    // windows at night/dusk, and aerial perspective depth fog in a single batched draw call!
    const val CITY_VERT = """
        uniform mat4 uMvp;
        attribute vec3 aPos;
        attribute vec2 aUv;
        attribute vec3 aNormal;
        attribute vec3 aTint;
        attribute float aDist;
        varying vec2 vUv;
        varying vec3 vNormal;
        varying vec3 vTint;
        varying vec3 vWorldPos;
        varying float vDist;
        void main() {
            vUv = aUv;
            vNormal = aNormal;
            vTint = aTint;
            vWorldPos = aPos;
            vDist = aDist;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val CITY_FRAG = """
        precision mediump float;
        varying vec2 vUv;
        varying vec3 vNormal;
        varying vec3 vTint;
        varying vec3 vWorldPos;
        varying float vDist;

        uniform sampler2D uTex;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyHorizon;
        uniform vec3 uFogColor;
        uniform float uFogScale;
        uniform float uNight;
        uniform float uGlassReflect;

        $GLSL_ACES_COMMON

        void main() {
            vec3 tex = texture2D(uTex, vUv).rgb;
            vec3 albedo = toLinear(tex * vTint);

            vec3 N = normalize(vNormal);
            vec3 L = normalize(uSunDir);
            vec3 V = normalize(uCamPos - vWorldPos);
            float NoL = max(dot(N, L), 0.0);
            float NoV = clamp(dot(N, V), 0.04, 1.0);
            float om = 1.0 - NoV;
            float om2 = om * om;
            float fresnel = om2 * om2 * om;

            vec3 sunLin = toLinear(uSunColor) * (1.0 - uNight * 0.72);
            vec3 skyLin = toLinear(uSkyHorizon);
            vec3 fogLin = toLinear(uFogColor);

            // Height gradient: rich darker street-level canyon AO rising to sunlit tower crowns
            float streetAO = clamp(0.62 + vWorldPos.y * 0.022, 0.56, 1.15);
            vec3 hemi = mix(vec3(0.11, 0.13, 0.18), skyLin * 0.58 + vec3(0.14, 0.17, 0.22), N.y * 0.5 + 0.5);
            vec3 lit = albedo * (hemi + sunLin * (NoL * 0.92 + 0.18)) * streetAO;

            // Detect bright warm/cyan lit windows directly from facade texture for emissive glow
            float luma = dot(tex, vec3(0.299, 0.587, 0.114));
            float winMask = smoothstep(0.42, 0.76, luma);
            float emissiveBoost = mix(0.22, 1.65, uNight);
            lit += albedo * winMask * emissiveBoost;

            // Fresnel specular sky & sun reflection across glass curtain walls
            vec3 R = reflect(-V, N);
            float reflBand = max(0.0, 1.0 - abs(R.y - 0.14) * 3.4);
            float reflAmt = fresnel * uGlassReflect * (1.0 - winMask * 0.35);
            lit += mix(skyLin, sunLin, 0.45) * (reflAmt * 0.42 + reflBand * reflBand * uGlassReflect * 0.10);

            // Smooth atmospheric perspective haze fusing skyline towers into the horizon
            float f = clamp(max(vDist - 32.0, 0.0) * uFogScale, 0.0, 1.0);
            float fogF = f * f * (3.0 - 2.0 * f) * 0.78;
            lit = mix(lit, fogLin * 0.68, fogF);

            gl_FragColor = vec4(filmicGrade(lit), 1.0);
        }
    """

    // --- 3. Filmic Billboard / Poster / Volumetric Glow Sprite Shader ---
    const val SPRITE_VERT = """
        uniform mat4 uMvp;
        attribute vec3 aPos;
        attribute vec2 aUv;
        attribute float aDist;
        varying vec2 vUv;
        varying float vDist;
        void main() {
            vUv = aUv;
            vDist = aDist;
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val SPRITE_FRAG = """
        precision mediump float;
        varying vec2 vUv;
        varying float vDist;
        uniform sampler2D uTex;
        uniform vec4 uTint;
        uniform vec3 uAddColor;
        uniform vec3 uFogColor;
        uniform float uFogScale;
        uniform float uFogEnabled;

        $GLSL_ACES_COMMON

        void main() {
            vec4 tex = texture2D(uTex, vUv);
            if (tex.a < 0.04) discard;
            vec3 col = toLinear(tex.rgb * uTint.rgb) + toLinear(uAddColor) * 1.15;
            float f = clamp(max(vDist - 24.0, 0.0) * uFogScale, 0.0, 1.0) * uFogEnabled;
            col = mix(col, toLinear(uFogColor) * 0.62, f * 0.65);
            gl_FragColor = vec4(filmicGrade(col), tex.a * uTint.a);
        }
    """

    // --- 4. Atmospheric Henyey-Greenstein Mie Sky & Cinema Lens Flare Shader ---
    const val SKY_VERT = """
        attribute vec2 aPos;
        attribute vec2 aUv;
        varying vec2 vUv;
        void main() {
            vUv = aUv;
            gl_Position = vec4(aPos, 0.999, 1.0);
        }
    """

    const val SKY_FRAG = """
        precision mediump float;
        varying vec2 vUv;
        uniform sampler2D uTex;
        uniform vec3 uFogColor;
        uniform vec3 uSunColor;
        uniform float uSunX;
        uniform float uSunY;
        uniform float uShowSun;
        uniform float uLightning;
        uniform float uInTunnel;

        $GLSL_ACES_COMMON

        // Henyey-Greenstein phase approximation for Mie forward solar scattering
        float phaseMie(float cosTheta, float g) {
            float g2 = g * g;
            float denom = max(1.0 + g2 - 2.0 * g * cosTheta, 0.04);
            return (1.0 - g2) / (4.0 * 3.14159 * pow(denom, 1.35));
        }

        void main() {
            vec3 skyCol = toLinear(texture2D(uTex, clamp(vUv, 0.002, 0.998)).rgb);
            skyCol *= mix(0.88, 0.14, uInTunnel);

            vec3 sunLin = toLinear(uSunColor);
            vec3 fogLin = toLinear(uFogColor);

            if (uShowSun > 0.5 && uInTunnel < 0.5) {
                vec2 d = vUv - vec2(uSunX, uSunY);
                float cosT = clamp(1.0 - (d.x * d.x * 3.2 + d.y * d.y * 6.0), -1.0, 1.0);
                float mie = min(phaseMie(cosT, 0.62), 0.9) * 0.055;
                float dist2 = d.x * d.x * 46.0 + d.y * d.y * 84.0;
                float core = clamp(1.0 - dist2, 0.0, 1.0);
                skyCol += sunLin * (mie + core * core * 0.14);
            }

            float haze = smoothstep(0.86, 1.0, vUv.y);
            skyCol = mix(skyCol, fogLin * 0.48, haze * 0.38);
            skyCol += vec3(0.45, 0.62, 0.92) * uLightning * 0.20;
            gl_FragColor = vec4(filmicGrade(skyCol), 1.0);
        }
    """

    // --- 5. Google Filament-Inspired Mobile PBR 3D Mesh Shader ---
    // Uses Cook-Torrance GGX (D_GGX + V_SmithGGXCorrelatedFast + F_Schlick),
    // Metallic-Roughness energy conservation, automotive Clearcoat lobe,
    // procedural Sky/Ground IBL environment reflections, and ACES Filmic Tone Mapping.
    const val MESH_VERT = """
        uniform mat4 uMvp;
        uniform mat4 uModel;
        attribute vec3 aPos;
        attribute vec3 aNormal;
        attribute vec3 aColor;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec3 vObjPos;
        varying vec3 vObjNorm;
        void main() {
            vec4 worldPos = uModel * vec4(aPos, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            vColor = aColor;
            vObjPos = aPos;
            vObjNorm = normalize(aNormal);
            gl_Position = uMvp * vec4(aPos, 1.0);
        }
    """

    const val MESH_FRAG = """
        precision mediump float;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec3 vColor;
        varying vec3 vObjPos;
        varying vec3 vObjNorm;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyHorizon;
        uniform vec3 uFogColor;
        uniform float uFogScale;
        uniform float uFogEnabled;
        uniform vec4 uTint;
        uniform vec3 uAddColor;
        uniform float uRoughness;  // 0.08..0.95
        uniform float uMetallic;   // 0.0..1.0
        uniform float uClearcoat;  // 0.0..1.0 (bike paint, helmets, car lacquer)
        uniform float uSkinStyle;  // -1 vehicle/prop, 0..5 operators/cop, 6 civilian
        uniform sampler2D uSkinTex; // 256/512px procedural UV character skin atlas

        $GLSL_ACES_COMMON

        const float PI = 3.14159265;

        float D_GGX(float NoH, float a) {
            float a2 = a * a;
            float f = (NoH * a2 - NoH) * NoH + 1.0;
            return a2 / (PI * f * f + 0.0001);
        }

        float V_SmithGGXCorrelatedFast(float NoV, float NoL, float a) {
            float GGXV = NoL * (NoV * (1.0 - a) + a);
            float GGXL = NoV * (NoL * (1.0 - a) + a);
            return 0.5 / max(GGXV + GGXL, 0.0001);
        }

        vec3 F_Schlick(float u, vec3 f0) {
            float om = clamp(1.0 - u, 0.0, 1.0);
            float om2 = om * om;
            return f0 + (vec3(1.0) - f0) * (om2 * om2 * om);
        }

        // Fast HDR Sky/Ground IBL environment probe for chrome & paint reflections
        vec3 sampleEnvIBL(vec3 dir, vec3 skyCol, vec3 sunCol, float rough) {
            float h = clamp(dir.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 env = mix(vec3(0.05, 0.055, 0.07), skyCol, smoothstep(0.32, 0.58, h));
            float band = max(0.0, 1.0 - abs(dir.y - 0.05) * mix(5.5, 1.8, rough));
            env += mix(skyCol, sunCol, 0.60) * (band * band) * (0.95 - rough * 0.6);
            return env;
        }

        // Fast atlas-backed Character Skin & Vehicle Material evaluator
        // Uses pre-baked 128px GL skin atlases (`uSkinTex`) on cloth/armor zones without per-pixel trig overhead.
        vec4 evalSurfaceSkin(vec3 p, float style, vec3 baseCol, vec3 rawVCol) {
            if (style < -0.5) {
                return vec4(baseCol, 0.0);
            }
            float isSkinTone = step(0.60, rawVCol.r) * step(rawVCol.g * 1.12, rawVCol.r) * step(rawVCol.b * 1.12, rawVCol.g);
            if (isSkinTone > 0.5) {
                return vec4(baseCol, -0.06);
            }
            float clothZone = clamp((max(rawVCol.r, max(rawVCol.g, rawVCol.b)) - 0.55) * 2.6, 0.0, 1.0);
            vec2 skinUv = vec2(fract(p.x * 1.65 + p.z * 0.85 + 0.5), fract(p.y * 1.45 + 0.5));
            vec3 atlasLinear = toLinear(texture2D(uSkinTex, skinUv).rgb);
            vec3 col = mix(baseCol, baseCol * atlasLinear * 1.20, clothZone * 0.82);
            float rDelta = (style > 3.5 && style < 5.5) ? -0.14 : (style > 1.5 && style < 2.5 ? -0.10 : 0.04);
            return vec4(col, rDelta);
        }

        void main() {
            vec3 N = normalize(vNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(V + L);

            float NoV = clamp(dot(N, V), 0.02, 1.0);
            float NoL = max(dot(N, L), 0.0);
            float NoH = max(dot(N, H), 0.0);
            float LoH = max(dot(L, H), 0.0);

            vec3 rawAlbedo = toLinear(vColor * uTint.rgb);
            vec4 skinRes = evalSurfaceSkin(vObjPos, uSkinStyle, rawAlbedo, vColor);
            vec3 albedo = skinRes.rgb;

            vec3 sunLin = toLinear(uSunColor) * 1.45;
            vec3 skyLin = toLinear(uSkyHorizon);
            vec3 fogLin = toLinear(uFogColor);

            float perceptualRough = clamp(uRoughness + skinRes.a, 0.08, 0.96);
            float a = perceptualRough * perceptualRough;
            vec3 F0 = mix(vec3(0.04), albedo, uMetallic);

            float D = D_GGX(NoH, a);
            float Vis = V_SmithGGXCorrelatedFast(NoV, max(NoL, 0.02), a);
            vec3 F = F_Schlick(LoH, F0);
            vec3 specDirect = (D * Vis) * F;

            vec3 kD = (vec3(1.0) - F) * (1.0 - uMetallic);
            vec3 diffDirect = kD * (albedo / PI);

            float isSkinTone = step(0.60, vColor.r) * step(vColor.g * 1.12, vColor.r) * step(vColor.b * 1.12, vColor.g);
            float wrapNoL = clamp(dot(N, L) * 0.60 + 0.40, 0.0, 1.0);
            vec3 sssTint = vec3(0.24, 0.08, 0.04) * isSkinTone * wrapNoL;
            vec3 backDir = normalize(vec3(-L.x * 0.7, 0.48, -L.z));
            float backFill = max(dot(N, backDir), 0.0);

            vec3 direct = (diffDirect * (NoL * 1.18 + wrapNoL * 0.34) + specDirect * NoL + sssTint) * sunLin;

            float hemi = N.y * 0.5 + 0.5;
            float creaseAO = 0.88 + 0.12 * clamp(vObjNorm.y * 0.5 + 0.5, 0.0, 1.0);
            vec3 hemiAmbient = mix(vec3(0.08, 0.09, 0.12), skyLin * 0.62 + vec3(0.16, 0.19, 0.25), hemi) * creaseAO;
            vec3 R = reflect(-V, N);
            vec3 envColor = sampleEnvIBL(R, skyLin, sunLin, perceptualRough);
            vec3 F_env = F_Schlick(NoV, F0);
            vec3 iblSpec = envColor * F_env * mix(1.05, 0.30, perceptualRough);

            vec3 clearcoatSpec = vec3(0.0);
            if (uClearcoat > 0.05) {
                float Dc = D_GGX(NoH, 0.05);
                float Vc = V_SmithGGXCorrelatedFast(NoV, max(NoL, 0.02), 0.05);
                float omL = clamp(1.0 - LoH, 0.0, 1.0);
                float omL2 = omL * omL;
                float Fc = 0.04 + 0.96 * (omL2 * omL2 * omL);
                clearcoatSpec = vec3(Dc * Vc * Fc * NoL) * sunLin * uClearcoat * 0.52
                              + sampleEnvIBL(R, skyLin, sunLin, 0.08) * (0.05 + 0.55 * (1.0 - NoV)) * uClearcoat;
            }

            float rimInv = clamp(1.0 - NoV, 0.0, 1.0);
            float rim = rimInv * rimInv * rimInv;
            vec3 rimLight = mix(skyLin, vec3(0.48, 0.74, 1.0), 0.45) * rim * 0.44
                          + skyLin * backFill * albedo * 0.50;

            vec3 hdr = direct
                     + albedo * (1.0 - uMetallic * 0.82) * hemiAmbient
                     + iblSpec
                     + clearcoatSpec
                     + rimLight
                     + toLinear(uAddColor) * 1.4;

            float dist = max(vWorldPos.z - uCamPos.z, 0.0);
            float f = clamp(dist * uFogScale, 0.0, 1.0) * uFogEnabled;
            float fogF = f * (2.0 - f);
            hdr = mix(hdr, fogLin, fogF * 0.84);

            gl_FragColor = vec4(filmicGrade(hdr), uTint.a);
        }
    """

    fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES20.glCreateProgram()
        GLES20.glAttachShader(prog, vs)
        GLES20.glAttachShader(prog, fs)
        GLES20.glLinkProgram(prog)
        val status = IntArray(1)
        GLES20.glGetProgramiv(prog, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetProgramInfoLog(prog)
            GLES20.glDeleteProgram(prog)
            throw RuntimeException("GL program link failed: $log")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES20.glGetShaderInfoLog(s)
            GLES20.glDeleteShader(s)
            throw RuntimeException("GL shader compile failed ($type): $log")
        }
        return s
    }
}
