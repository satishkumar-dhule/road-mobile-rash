Shader "SignalTrap/RoadAsphaltWet"
{
    Properties
    {
        [Header(Asphalt PBR Maps)]
        _BaseColor ("Asphalt Tint", Color) = (0.78, 0.80, 0.84, 1.0)
        _BaseMap ("Albedo Map", 2D) = "gray" {}
        [Normal] _BumpMap ("Normal Map", 2D) = "bump" {}
        _BumpScale ("Normal Scale", Float) = 1.0
        _ORDMap ("ORD Mask (R:AO G:Roughness B:DirtWet A:PuddleHeight)", 2D) = "white" {}

        [Header(Macro Variation Breakup)]
        _MacroScaleMid ("Macro Mid Scale", Float) = 0.173
        _MacroScaleFar ("Macro Far Scale", Float) = 0.041
        _MacroContrast ("Macro Variation Strength", Range(0.0, 0.6)) = 0.24

        [Header(4 Lane Tire Rut Wear)]
        _RoadHalfWidth ("Road Half Width (m)", Float) = 7.10
        _RutDarken ("Tire Rut Darken", Range(0.0, 0.6)) = 0.28
        _RutSmoothnessBoost ("Tire Rut Smoothness Boost", Range(0.0, 0.5)) = 0.22

        [Header(Wetness Puddles and Ripples)]
        _LocalWetnessOffset ("Local Wetness Offset", Range(-1.0, 1.0)) = 0.0
        _PuddleThreshold ("Puddle Threshold", Range(0.0, 1.0)) = 0.42
        _PuddleSoftness ("Puddle Softness", Range(0.02, 0.4)) = 0.16
        _PuddleSmoothness ("Puddle Smoothness", Range(0.5, 1.0)) = 0.96
        _WetDarken ("Wet Asphalt Darken", Range(0.0, 0.7)) = 0.42
        _RippleScale ("Ripple Tile Scale", Float) = 1.65
        _RippleSpeed ("Ripple Speed", Float) = 2.35
        _RippleStrength ("Ripple Normal Strength", Range(0.0, 1.0)) = 0.35

        [Header(Planar Reflection)]
        _ReflectionDistort ("Planar UV Distortion", Range(0.0, 0.15)) = 0.032
        _ReflectionIntensity ("Planar Reflection Intensity", Range(0.0, 1.5)) = 0.90
        _StreakAnisotropy ("Wet Light Streak Boost", Range(0.5, 3.0)) = 1.65
    }

    SubShader
    {
        Tags
        {
            "RenderPipeline" = "UniversalPipeline"
            "RenderType" = "Opaque"
            "Queue" = "Geometry"
        }
        LOD 300

        HLSLINCLUDE
        #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"

        CBUFFER_START(UnityPerMaterial)
            float4 _BaseMap_ST;
            half4 _BaseColor;
            half _BumpScale;

            float _MacroScaleMid;
            float _MacroScaleFar;
            half _MacroContrast;

            float _RoadHalfWidth;
            half _RutDarken;
            half _RutSmoothnessBoost;

            half _LocalWetnessOffset;
            half _PuddleThreshold;
            half _PuddleSoftness;
            half _PuddleSmoothness;
            half _WetDarken;
            float _RippleScale;
            float _RippleSpeed;
            half _RippleStrength;

            half _ReflectionDistort;
            half _ReflectionIntensity;
            half _StreakAnisotropy;
        CBUFFER_END

        // Global properties driven by PlanarWetReflection and WeatherAtmosphereController
        float _Wetness;
        float _PlanarReflEnabled;
        ENDHLSL

        Pass
        {
            Name "ForwardLit"
            Tags { "LightMode" = "UniversalForward" }

            Cull Back
            ZWrite On
            ZTest LEqual

            HLSLPROGRAM
            #pragma target 3.5
            #pragma vertex vert
            #pragma fragment frag

            #pragma multi_compile _ _MAIN_LIGHT_SHADOWS _MAIN_LIGHT_SHADOWS_CASCADE _MAIN_LIGHT_SHADOWS_SCREEN
            #pragma multi_compile _ _ADDITIONAL_LIGHTS_VERTEX _ADDITIONAL_LIGHTS
            #pragma multi_compile _ _CLUSTER_LIGHT_LOOP
            #pragma multi_compile _ _FORWARD_PLUS
            #pragma multi_compile_fragment _ _ADDITIONAL_LIGHT_SHADOWS
            #pragma multi_compile_fragment _ _SHADOWS_SOFT _SHADOWS_SOFT_LOW _SHADOWS_SOFT_MEDIUM _SHADOWS_SOFT_HIGH
            #pragma multi_compile_fog
            #pragma multi_compile_instancing

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Lighting.hlsl"

            TEXTURE2D(_BaseMap);              SAMPLER(sampler_BaseMap);
            TEXTURE2D(_BumpMap);              SAMPLER(sampler_BumpMap);
            TEXTURE2D(_ORDMap);               SAMPLER(sampler_ORDMap);
            TEXTURE2D(_PlanarReflectionTex);  SAMPLER(sampler_PlanarReflectionTex);

            struct Attributes
            {
                float4 positionOS : POSITION;
                float3 normalOS   : NORMAL;
                float4 tangentOS  : TANGENT;
                float2 uv         : TEXCOORD0;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                float2 uv         : TEXCOORD0;
                float3 positionWS : TEXCOORD1;
                half3 normalWS    : TEXCOORD2;
                half4 tangentWS   : TEXCOORD3;
                float4 screenPos  : TEXCOORD4;
                half fogFactor    : TEXCOORD5;
                UNITY_VERTEX_INPUT_INSTANCE_ID
                UNITY_VERTEX_OUTPUT_STEREO
            };

            inline float2 RotateUV(float2 uv, float s, float c)
            {
                return float2(uv.x * c - uv.y * s, uv.x * s + uv.y * c);
            }

            inline float Hash21(float2 p)
            {
                p = frac(p * float2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return frac(p.x * p.y);
            }

            inline half2 RaindropRippleNormal(float2 worldXZ, float timeVal)
            {
                float2 p = worldXZ * _RippleScale;
                float2 cell = floor(p);
                float2 localUV = frac(p) - 0.5;

                float rnd = Hash21(cell);
                float phase = frac(timeVal * _RippleSpeed * (0.45 + 0.35 * rnd) + rnd * 6.2831);
                float2 dropOffset = (float2(Hash21(cell + 17.3), Hash21(cell + 43.7)) - 0.5) * 0.48;
                float2 dVec = localUV - dropOffset;
                float dist = length(dVec);

                float ringRadius = phase * 0.48;
                float band = dist - ringRadius;
                float env = saturate(1.0 - phase);
                float mask = exp(-band * band * 260.0) * env;
                float wave = sin(band * 58.0) * mask;
                float2 dir = dVec / max(dist, 0.015);
                return half2(dir * wave);
            }

            inline half DistributionGGX(half NdotH, half roughness)
            {
                half a = max(roughness * roughness, 0.002h);
                half a2 = a * a;
                half d = (NdotH * NdotH) * (a2 - 1.0h) + 1.0h;
                return a2 / max(PI * d * d, 1e-4h);
            }

            inline half SchlickFresnelScalar(half cosTheta, half f0)
            {
                half t = saturate(1.0h - cosTheta);
                half t2 = t * t;
                return f0 + (1.0h - f0) * (t2 * t2 * t);
            }

            inline half3 EvaluateRoadLight(
                Light light,
                half3 N,
                half3 V,
                half3 albedo,
                half roughness,
                half puddleMask,
                half wetness)
            {
                half3 L = normalize(light.direction);
                half NdotL = saturate(dot(N, L));
                if (NdotL <= 0.0h)
                {
                    return half3(0.0h, 0.0h, 0.0h);
                }

                half3 H = SafeNormalize(L + V);
                half NdotV = max(saturate(dot(N, V)), 1e-3h);
                half NdotH = saturate(dot(N, H));
                half HdotV = saturate(dot(H, V));

                half f0 = lerp(0.04h, 0.022h, puddleMask);
                half F = SchlickFresnelScalar(HdotV, f0);
                half D = DistributionGGX(NdotH, roughness);
                // Slightly boost forward grazing wet-asphalt light streaks along highway view
                half streakBoost = lerp(1.0h, _StreakAnisotropy, saturate(wetness * (1.0h - NdotV)));
                half spec = (D * F * streakBoost) / max(4.0h * NdotV * NdotL + 0.08h, 0.08h);
                half3 diff = albedo * INV_PI * (1.0h - F);

                half atten = light.distanceAttenuation * light.shadowAttenuation;
                return (diff + spec.xxx) * light.color * (NdotL * atten);
            }

            Varyings vert(Attributes input)
            {
                Varyings output = (Varyings)0;
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_TRANSFER_INSTANCE_ID(input, output);
                UNITY_INITIALIZE_VERTEX_OUTPUT_STEREO(output);

                VertexPositionInputs posInputs = GetVertexPositionInputs(input.positionOS.xyz);
                VertexNormalInputs normInputs = GetVertexNormalInputs(input.normalOS, input.tangentOS);

                output.positionCS = posInputs.positionCS;
                output.positionWS = posInputs.positionWS;
                output.uv = TRANSFORM_TEX(input.uv, _BaseMap);
                output.normalWS = normInputs.normalWS;
                output.tangentWS = half4(normInputs.tangentWS, input.tangentOS.w * GetOddNegativeScale());
                output.screenPos = ComputeScreenPos(posInputs.positionCS);
                output.fogFactor = ComputeFogFactor(posInputs.positionCS.z);
                return output;
            }

            half4 frag(Varyings input) : SV_Target
            {
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(input);

                float2 worldXZ = input.positionWS.xz;

                // 3-scale macro variation breakup (rotated non-harmonic octaves kill tiling at 140 mph)
                half3 baseNear = SAMPLE_TEXTURE2D(_BaseMap, sampler_BaseMap, input.uv).rgb;
                float2 uvMid = RotateUV(worldXZ * _MacroScaleMid, 0.615, 0.788);
                float2 uvFar = RotateUV(worldXZ * _MacroScaleFar, -0.491, 0.871);
                half macroMid = SAMPLE_TEXTURE2D(_BaseMap, sampler_BaseMap, uvMid).r;
                half macroFar = SAMPLE_TEXTURE2D(_BaseMap, sampler_BaseMap, uvFar).g;
                half macroBreakup = lerp(1.0h, (macroMid * 0.6h + macroFar * 0.4h) * 1.65h, _MacroContrast);

                // Packed ORD mask: R=AO, G=Roughness, B=Dirt/Wetness, A=PuddleHeight
                half4 ord = SAMPLE_TEXTURE2D(_ORDMap, sampler_ORDMap, input.uv);
                half ao = ord.r;
                half roughness = ord.g;
                half dirtWetBias = ord.b;
                half puddleHeight = ord.a;

                half3 albedo = baseNear * _BaseColor.rgb * macroBreakup;

                // 4-lane tire-rut wear tracks aligned with GameConstants LANE_CENTERS_NORM (-0.65,-0.22,0.22,0.65)
                half normX = (half)(input.positionWS.x / max(_RoadHalfWidth, 1.0));
                half laneDist0 = abs(abs(normX + 0.65h) - 0.12h);
                half laneDist1 = abs(abs(normX + 0.22h) - 0.12h);
                half laneDist2 = abs(abs(normX - 0.22h) - 0.12h);
                half laneDist3 = abs(abs(normX - 0.65h) - 0.12h);
                half minRutDist = min(min(laneDist0, laneDist1), min(laneDist2, laneDist3));
                half rutMask = 1.0h - smoothstep(0.03h, 0.10h, minRutDist);
                rutMask *= step(abs(normX), 0.96h);

                albedo *= lerp(1.0h, 1.0h - _RutDarken, rutMask);

                // Global wetness + ORD puddle mask
                half wetness = saturate((half)_Wetness + _LocalWetnessOffset);
                half effectivePuddleField = puddleHeight * (0.45h + 0.55h * wetness) + dirtWetBias * 0.25h * wetness + rutMask * 0.18h * wetness;
                half thresh = lerp(1.05h, _PuddleThreshold, wetness);
                half puddleMask = smoothstep(thresh - _PuddleSoftness, thresh + _PuddleSoftness, effectivePuddleField) * smoothstep(0.02h, 0.18h, wetness);

                // Darken damp asphalt & boost smoothness in tire ruts and puddles
                half dampMask = saturate(wetness * (0.55h + 0.45h * dirtWetBias) + puddleMask * 0.45h);
                albedo *= lerp(1.0h, 1.0h - _WetDarken, dampMask);

                half smoothness = saturate((1.0h - roughness) + rutMask * _RutSmoothnessBoost + dampMask * 0.22h);
                smoothness = lerp(smoothness, _PuddleSmoothness, puddleMask);
                half finalRoughness = max(1.0h - smoothness, 0.03h);

                // Base normal + puddle flattening + dual-phase concentric raindrop ripples
                half3 normalTS = UnpackNormalScale(SAMPLE_TEXTURE2D(_BumpMap, sampler_BumpMap, input.uv), _BumpScale);
                normalTS.xy *= lerp(1.0h, 0.12h, puddleMask);

                if (puddleMask > 0.01h && _RippleStrength > 0.001h && wetness > 0.08h)
                {
                    half2 rippleA = RaindropRippleNormal(worldXZ, _Time.y);
                    half2 rippleB = RaindropRippleNormal(worldXZ + float2(3.71, -2.19), _Time.y + 0.41);
                    half2 ripple = (rippleA + rippleB) * (_RippleStrength * puddleMask * wetness);
                    normalTS.xy += ripple;
                }
                normalTS = SafeNormalize(normalTS);

                half3 nWS = SafeNormalize(input.normalWS);
                half3 tWS = SafeNormalize(input.tangentWS.xyz);
                half3 bWS = cross(nWS, tWS) * input.tangentWS.w;
                half3 normalWS = SafeNormalize(mul(normalTS, half3x3(tWS, bWS, nWS)));
                half3 viewDirWS = SafeNormalize(_WorldSpaceCameraPos - input.positionWS);

                // Direct lighting (Main + Forward+ Additional Lights)
                float4 shadowCoord = TransformWorldToShadowCoord(input.positionWS);
                half4 shadowMask = half4(1.0h, 1.0h, 1.0h, 1.0h);
                Light mainLight = GetMainLight(shadowCoord, input.positionWS, shadowMask);
                half3 directLighting = EvaluateRoadLight(
                    mainLight, normalWS, viewDirWS, albedo, finalRoughness, puddleMask, wetness);

                #if defined(_ADDITIONAL_LIGHTS)
                    #if defined(_CLUSTER_LIGHT_LOOP) || defined(_FORWARD_PLUS)
                        InputData inputData = (InputData)0;
                        inputData.positionWS = input.positionWS;
                        inputData.normalizedScreenSpaceUV = GetNormalizedScreenSpaceUV(input.positionCS);
                        uint pixelLightCount = GetAdditionalLightsCount();
                        LIGHT_LOOP_BEGIN(pixelLightCount)
                            Light addLight = GetAdditionalLight(lightIndex, input.positionWS, shadowMask);
                            directLighting += EvaluateRoadLight(
                                addLight, normalWS, viewDirWS, albedo, finalRoughness, puddleMask, wetness);
                        LIGHT_LOOP_END
                    #else
                        uint pixelLightCount = GetAdditionalLightsCount();
                        for (uint lightIndex = 0u; lightIndex < pixelLightCount; ++lightIndex)
                        {
                            Light addLight = GetAdditionalLight(lightIndex, input.positionWS, shadowMask);
                            directLighting += EvaluateRoadLight(
                                addLight, normalWS, viewDirWS, albedo, finalRoughness, puddleMask, wetness);
                        }
                    #endif
                #endif

                // Indirect diffuse + Fresnel reflection (Planar RT on UltraLive/Balanced, Crisp Specular Fallback on Low)
                half3 indirectDiffuse = SampleSH(normalWS) * albedo * ao;
                half NdotV = saturate(dot(normalWS, viewDirWS));
                half reflFresnel = SchlickFresnelScalar(NdotV, lerp(0.04h, 0.025h, puddleMask));

                half3 reflDir = reflect(-viewDirWS, normalWS);
                half3 envRefl = GlossyEnvironmentReflection(reflDir, input.positionWS, finalRoughness, ao);

                half3 reflectionColor = envRefl;
                if (_PlanarReflEnabled > 0.5 && (puddleMask > 0.01h || dampMask > 0.20h))
                {
                    float2 screenUV = input.screenPos.xy / max(input.screenPos.w, 1e-4);
                    // Planar mirror camera flips V relative to main screen; distort using puddle/ripple normal
                    float2 planarUV = float2(screenUV.x, screenUV.y);
                    planarUV += normalTS.xy * (_ReflectionDistort * (0.45h + 0.55h * puddleMask));
                    planarUV = saturate(planarUV);
                    half3 planarSample = SAMPLE_TEXTURE2D(_PlanarReflectionTex, sampler_PlanarReflectionTex, planarUV).rgb;
                    half planarBlend = saturate((puddleMask * 0.85h + (1.0h - finalRoughness) * dampMask * 0.45h) * _ReflectionIntensity);
                    reflectionColor = lerp(envRefl, planarSample, planarBlend);
                }

                half reflWeight = saturate(reflFresnel * lerp(0.65h, 1.35h, max(puddleMask, dampMask * 0.5h)));
                half3 colorHDR = directLighting + indirectDiffuse * (1.0h - reflWeight * 0.5h) + reflectionColor * reflWeight;
                colorHDR = MixFog(colorHDR, input.fogFactor);
                return half4(max(colorHDR, half3(0.0h, 0.0h, 0.0h)), 1.0h);
            }
            ENDHLSL
        }

        Pass
        {
            Name "ShadowCaster"
            Tags { "LightMode" = "ShadowCaster" }

            ZWrite On
            ZTest LEqual
            ColorMask 0
            Cull Back

            HLSLPROGRAM
            #pragma target 3.0
            #pragma vertex ShadowPassVertex
            #pragma fragment ShadowPassFragment
            #pragma multi_compile_instancing
            #pragma multi_compile_vertex _ _CASTING_PUNCTUAL_LIGHT_SHADOW

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Shadows.hlsl"

            float3 _LightDirection;
            float3 _LightPosition;

            struct Attributes
            {
                float4 positionOS : POSITION;
                float3 normalOS   : NORMAL;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            Varyings ShadowPassVertex(Attributes input)
            {
                Varyings output = (Varyings)0;
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_TRANSFER_INSTANCE_ID(input, output);

                float3 positionWS = TransformObjectToWorld(input.positionOS.xyz);
                float3 normalWS = TransformObjectToWorldNormal(input.normalOS);

                #if _CASTING_PUNCTUAL_LIGHT_SHADOW
                    float3 lightDirWS = normalize(_LightPosition - positionWS);
                #else
                    float3 lightDirWS = _LightDirection;
                #endif

                float4 positionCS = TransformWorldToHClip(ApplyShadowBias(positionWS, normalWS, lightDirWS));
                #if UNITY_REVERSED_Z
                    positionCS.z = min(positionCS.z, UNITY_NEAR_CLIP_VALUE);
                #else
                    positionCS.z = max(positionCS.z, UNITY_NEAR_CLIP_VALUE);
                #endif

                output.positionCS = positionCS;
                return output;
            }

            half4 ShadowPassFragment(Varyings input) : SV_Target
            {
                return 0;
            }
            ENDHLSL
        }

        Pass
        {
            Name "DepthOnly"
            Tags { "LightMode" = "DepthOnly" }

            ZWrite On
            ColorMask R
            Cull Back

            HLSLPROGRAM
            #pragma target 3.0
            #pragma vertex DepthOnlyVertex
            #pragma fragment DepthOnlyFragment
            #pragma multi_compile_instancing

            struct Attributes
            {
                float4 positionOS : POSITION;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                UNITY_VERTEX_INPUT_INSTANCE_ID
                UNITY_VERTEX_OUTPUT_STEREO
            };

            Varyings DepthOnlyVertex(Attributes input)
            {
                Varyings output = (Varyings)0;
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_TRANSFER_INSTANCE_ID(input, output);
                UNITY_INITIALIZE_VERTEX_OUTPUT_STEREO(output);
                output.positionCS = TransformObjectToHClip(input.positionOS.xyz);
                return output;
            }

            half4 DepthOnlyFragment(Varyings input) : SV_Target
            {
                return 0;
            }
            ENDHLSL
        }
    }

    FallBack "Hidden/Universal Render Pipeline/FallbackError"
}
