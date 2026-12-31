Shader "SignalTrap/CarClearcoat"
{
    Properties
    {
        [Header(Base Paint and PBR)]
        _BaseColor ("Base Paint Color", Color) = (0.78, 0.08, 0.09, 1.0)
        _BaseMap ("Albedo Map", 2D) = "white" {}
        _MetallicGlossMap ("Metallic (R) Smoothness (A)", 2D) = "white" {}
        _Metallic ("Metallic", Range(0.0, 1.0)) = 0.72
        _Smoothness ("Base Smoothness", Range(0.0, 1.0)) = 0.65
        [Normal] _BumpMap ("Normal Map", 2D) = "bump" {}
        _BumpScale ("Normal Scale", Float) = 1.0
        _OcclusionMap ("Occlusion Map (G)", 2D) = "white" {}
        _OcclusionStrength ("Occlusion Strength", Range(0.0, 1.0)) = 1.0

        [Header(Metallic Flake Sparkle)]
        _FlakeColor ("Flake Tint", Color) = (1.0, 0.96, 0.92, 1.0)
        _FlakeStrength ("Flake Strength", Range(0.0, 1.0)) = 0.45
        _FlakeDensity ("Flake Density", Float) = 420.0
        _FlakeFadeStart ("Flake Fade Start (m)", Float) = 4.0
        _FlakeFadeEnd ("Flake Fade End (m)", Float) = 24.0

        [Header(Clearcoat and Iridescence)]
        _ClearcoatStrength ("Clearcoat Strength", Range(0.0, 1.0)) = 1.0
        _ClearcoatSmoothness ("Clearcoat Smoothness", Range(0.0, 1.0)) = 0.94
        _FresnelBias ("Grazing Fresnel Boost", Range(0.0, 1.0)) = 0.15
        _PrismTint ("Iridescent Shift Color", Color) = (0.18, 0.78, 1.0, 1.0)
        _PrismStrength ("Iridescent Strength", Range(0.0, 1.0)) = 0.0

        [Header(Bottom Up Grime and Wetness)]
        _GrimeColor ("Grime Color", Color) = (0.14, 0.12, 0.10, 1.0)
        _GrimeAmount ("Grime Amount", Range(0.0, 1.0)) = 0.15
        _GrimeHeight ("Grime Max Height (local m)", Float) = 0.55
        _GrimeSoftness ("Grime Softness (m)", Float) = 0.35
        _WetnessCoatBoost ("Wetness Smoothness Boost", Range(0.0, 1.0)) = 0.25

        [Header(Scuff and Damage Blend)]
        _DamageMaskMap ("Damage Mask (R)", 2D) = "black" {}
        _DamageColor ("Scuff / Primer Color", Color) = (0.28, 0.27, 0.26, 1.0)
        _DamageAmount ("Damage Amount", Range(0.0, 1.0)) = 0.0
        _DamageRoughness ("Damage Roughness", Range(0.0, 1.0)) = 0.85

        [Header(Emissive Lens Channels MPB)]
        _EmissionMaskMap ("Lens Mask (R:Brake G:DRL B:BlinkL A:BlinkR)", 2D) = "black" {}
        [HDR] _BrakeEmissionColor ("Brake Emission HDR", Color) = (4.5, 0.12, 0.08, 1.0)
        _BrakeIntensity ("Brake Intensity", Range(0.0, 4.0)) = 0.0
        [HDR] _DrlEmissionColor ("DRL / Headlight HDR", Color) = (3.8, 4.0, 4.5, 1.0)
        _DrlIntensity ("DRL Intensity", Range(0.0, 4.0)) = 1.0
        [HDR] _BlinkerEmissionColor ("Blinker Amber HDR", Color) = (5.0, 2.2, 0.05, 1.0)
        _BlinkerLeftIntensity ("Blinker Left Intensity", Range(0.0, 4.0)) = 0.0
        _BlinkerRightIntensity ("Blinker Right Intensity", Range(0.0, 4.0)) = 0.0
        [HDR] _UnderglowColor ("Bounce / Underglow Tint", Color) = (0.0, 0.0, 0.0, 1.0)
        _UnderglowIntensity ("Bounce / Underglow Intensity", Range(0.0, 2.0)) = 0.0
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
            half _Metallic;
            half _Smoothness;
            half _BumpScale;
            half _OcclusionStrength;

            half4 _FlakeColor;
            half _FlakeStrength;
            float _FlakeDensity;
            float _FlakeFadeStart;
            float _FlakeFadeEnd;

            half _ClearcoatStrength;
            half _ClearcoatSmoothness;
            half _FresnelBias;
            half4 _PrismTint;
            half _PrismStrength;

            half4 _GrimeColor;
            half _GrimeAmount;
            float _GrimeHeight;
            float _GrimeSoftness;
            half _WetnessCoatBoost;

            half4 _DamageColor;
            half _DamageAmount;
            half _DamageRoughness;

            half4 _BrakeEmissionColor;
            half _BrakeIntensity;
            half4 _DrlEmissionColor;
            half _DrlIntensity;
            half4 _BlinkerEmissionColor;
            half _BlinkerLeftIntensity;
            half _BlinkerRightIntensity;
            half4 _UnderglowColor;
            half _UnderglowIntensity;
        CBUFFER_END

        // Global weather wetness updated via WeatherAtmosphereController (outside UnityPerMaterial)
        float _Wetness;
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

            TEXTURE2D(_BaseMap);            SAMPLER(sampler_BaseMap);
            TEXTURE2D(_MetallicGlossMap);   SAMPLER(sampler_MetallicGlossMap);
            TEXTURE2D(_BumpMap);            SAMPLER(sampler_BumpMap);
            TEXTURE2D(_OcclusionMap);       SAMPLER(sampler_OcclusionMap);
            TEXTURE2D(_DamageMaskMap);      SAMPLER(sampler_DamageMaskMap);
            TEXTURE2D(_EmissionMaskMap);    SAMPLER(sampler_EmissionMaskMap);

            struct Attributes
            {
                float4 positionOS   : POSITION;
                float3 normalOS     : NORMAL;
                float4 tangentOS    : TANGENT;
                float2 uv           : TEXCOORD0;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS   : SV_POSITION;
                float2 uv           : TEXCOORD0;
                float3 positionWS   : TEXCOORD1;
                half3 normalWS      : TEXCOORD2;
                half4 tangentWS     : TEXCOORD3;
                float3 positionOS   : TEXCOORD4;
                half fogFactor      : TEXCOORD5;
                UNITY_VERTEX_INPUT_INSTANCE_ID
                UNITY_VERTEX_OUTPUT_STEREO
            };

            inline half3 Hash32(float2 p)
            {
                float3 p3 = frac(float3(p.xyx) * float3(0.1031, 0.1030, 0.0973));
                p3 += dot(p3, p3.yxz + 33.33);
                return half3(frac((p3.xxy + p3.yzz) * p3.zyx));
            }

            inline half3 SchlickFresnel(half cosTheta, half3 f0)
            {
                half t = saturate(1.0h - cosTheta);
                half t2 = t * t;
                return f0 + (1.0h - f0) * (t2 * t2 * t);
            }

            inline half DistributionGGX(half NdotH, half roughness)
            {
                half a = max(roughness * roughness, 0.002h);
                half a2 = a * a;
                half d = (NdotH * NdotH) * (a2 - 1.0h) + 1.0h;
                return a2 / max(PI * d * d, 1e-4h);
            }

            inline half GeometrySmithFast(half NdotV, half NdotL, half roughness)
            {
                half k = (roughness + 1.0h);
                k = (k * k) * 0.125h;
                half gv = NdotV / (NdotV * (1.0h - k) + k);
                half gl = NdotL / (NdotL * (1.0h - k) + k);
                return gv * gl;
            }

            half3 EvaluateCarLight(
                Light light,
                half3 N_base,
                half3 N_coat,
                half3 V,
                half3 diffuseColor,
                half3 f0,
                half baseRoughness,
                half coatRoughness,
                half coatStrength)
            {
                half3 L = normalize(light.direction);
                half NdotL = saturate(dot(N_base, L));
                half coatNdotL = saturate(dot(N_coat, L));
                if (NdotL <= 0.0h && coatNdotL <= 0.0h)
                {
                    return half3(0.0h, 0.0h, 0.0h);
                }

                half3 H = SafeNormalize(L + V);
                half NdotV = max(saturate(dot(N_base, V)), 1e-3h);
                half NdotH = saturate(dot(N_base, H));
                half HdotV = saturate(dot(H, V));

                half3 F = SchlickFresnel(HdotV, f0);
                half D = DistributionGGX(NdotH, baseRoughness);
                half G = GeometrySmithFast(NdotV, max(NdotL, 1e-3h), baseRoughness);
                half3 specBase = (D * G * F) / max(4.0h * NdotV * NdotL, 1e-3h);
                half3 kD = (1.0h - F);
                half3 baseBrdf = (kD * diffuseColor * INV_PI + specBase) * NdotL;

                // Clearcoat dielectric lobe (IOR ~ 1.5 => F0 = 0.04)
                half coatNdotV = max(saturate(dot(N_coat, V)), 1e-3h);
                half coatNdotH = saturate(dot(N_coat, H));
                half coatF = SchlickFresnel(HdotV, half3(0.04h, 0.04h, 0.04h)).r * coatStrength;
                half coatD = DistributionGGX(coatNdotH, coatRoughness);
                half coatG = GeometrySmithFast(coatNdotV, max(coatNdotL, 1e-3h), coatRoughness);
                half coatSpec = (coatD * coatG * coatF) / max(4.0h * coatNdotV * coatNdotL, 1e-3h) * coatNdotL;

                half atten = light.distanceAttenuation * light.shadowAttenuation;
                half3 attenuatedBase = baseBrdf * (1.0h - coatF);
                return (attenuatedBase + coatSpec.xxx) * light.color * atten;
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
                output.positionOS = input.positionOS.xyz;
                output.uv = TRANSFORM_TEX(input.uv, _BaseMap);
                output.normalWS = normInputs.normalWS;
                output.tangentWS = half4(normInputs.tangentWS, input.tangentOS.w * GetOddNegativeScale());
                output.fogFactor = ComputeFogFactor(posInputs.positionCS.z);
                return output;
            }

            half4 frag(Varyings input) : SV_Target
            {
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(input);

                half4 baseSample = SAMPLE_TEXTURE2D(_BaseMap, sampler_BaseMap, input.uv);
                half4 metalGloss = SAMPLE_TEXTURE2D(_MetallicGlossMap, sampler_MetallicGlossMap, input.uv);
                half3 normalTS = UnpackNormalScale(SAMPLE_TEXTURE2D(_BumpMap, sampler_BumpMap, input.uv), _BumpScale);
                half occSample = SAMPLE_TEXTURE2D(_OcclusionMap, sampler_OcclusionMap, input.uv).g;
                half occlusion = lerp(1.0h, occSample, _OcclusionStrength);
                half damageMask = SAMPLE_TEXTURE2D(_DamageMaskMap, sampler_DamageMaskMap, input.uv).r * _DamageAmount;
                half4 emissiveMask = SAMPLE_TEXTURE2D(_EmissionMaskMap, sampler_EmissionMaskMap, input.uv);

                // TBN construction
                half3 nWS = SafeNormalize(input.normalWS);
                half3 tWS = SafeNormalize(input.tangentWS.xyz);
                half3 bWS = cross(nWS, tWS) * input.tangentWS.w;
                half3x3 tbn = half3x3(tWS, bWS, nWS);

                half3 coatNormalWS = SafeNormalize(mul(normalTS, tbn));

                // Distance-faded procedural metallic flake sparkle normal perturbation
                float3 camOffset = _WorldSpaceCameraPos - input.positionWS;
                float viewDist = length(camOffset);
                half3 viewDirWS = half3(camOffset / max(viewDist, 1e-4));

                half flakeFade = 1.0h - smoothstep(_FlakeFadeStart, max(_FlakeFadeEnd, _FlakeFadeStart + 0.1), viewDist);
                half3 baseNormalWS = coatNormalWS;
                half flakeSparkle = 0.0h;
                if (_FlakeStrength > 0.001h && flakeFade > 0.001h)
                {
                    float2 flakeGrid = floor(input.uv * _FlakeDensity);
                    half3 h = Hash32(flakeGrid);
                    half3 flakeTS = SafeNormalize(half3((h.xy - 0.5h) * (0.45h * _FlakeStrength * flakeFade), 1.0h));
                    half3 combinedTS = SafeNormalize(normalTS + half3(flakeTS.xy, 0.0h));
                    baseNormalWS = SafeNormalize(mul(combinedTS, tbn));
                    flakeSparkle = smoothstep(0.72h, 0.98h, h.z) * flakeFade * _FlakeStrength;
                }

                // Bottom-up grime + global wetness interaction
                half wetness = saturate((half)_Wetness);
                half grimeHeightMask = 1.0h - smoothstep(_GrimeHeight - _GrimeSoftness, _GrimeHeight + _GrimeSoftness, input.positionOS.y);
                half grimeFactor = saturate(grimeHeightMask * _GrimeAmount * (0.65h + 0.65h * wetness));

                half3 paintAlbedo = baseSample.rgb * _BaseColor.rgb;
                paintAlbedo = lerp(paintAlbedo, paintAlbedo * _FlakeColor.rgb * 1.15h, flakeSparkle * 0.55h);

                // Iridescent / pearlescent grazing tint shift
                half coatNdotV = saturate(dot(coatNormalWS, viewDirWS));
                half fresnelGrazing = pow(1.0h - coatNdotV, 4.0h);
                paintAlbedo = lerp(paintAlbedo, lerp(paintAlbedo, _PrismTint.rgb, 0.65h), saturate(fresnelGrazing * _PrismStrength));

                // Apply grime & scuff damage
                half metallic = saturate(_Metallic * metalGloss.r);
                half smoothness = saturate(_Smoothness * metalGloss.a);
                half coatStrength = saturate(_ClearcoatStrength);
                half coatSmoothness = saturate(_ClearcoatSmoothness + wetness * _WetnessCoatBoost);

                paintAlbedo = lerp(paintAlbedo, _GrimeColor.rgb, grimeFactor);
                metallic = lerp(metallic, 0.0h, grimeFactor);
                smoothness = lerp(smoothness, 0.20h, grimeFactor);
                coatStrength = lerp(coatStrength, coatStrength * 0.25h, grimeFactor);

                paintAlbedo = lerp(paintAlbedo, _DamageColor.rgb, damageMask);
                metallic = lerp(metallic, 0.12h, damageMask);
                smoothness = lerp(smoothness, 1.0h - _DamageRoughness, damageMask);
                coatStrength = lerp(coatStrength, 0.0h, damageMask);

                // Slight wet darkening for road spray on lower panels
                paintAlbedo *= lerp(1.0h, 0.80h, grimeFactor * wetness);

                half baseRoughness = max(1.0h - smoothness, 0.04h);
                half coatRoughness = max(1.0h - coatSmoothness, 0.025h);
                half3 diffuseColor = paintAlbedo * (1.0h - metallic);
                half3 f0 = lerp(half3(0.04h, 0.04h, 0.04h), paintAlbedo, metallic);

                // Direct lighting (Main + Forward+ Additional Lights)
                float4 shadowCoord = TransformWorldToShadowCoord(input.positionWS);
                half4 shadowMask = half4(1.0h, 1.0h, 1.0h, 1.0h);
                Light mainLight = GetMainLight(shadowCoord, input.positionWS, shadowMask);
                half3 directLighting = EvaluateCarLight(
                    mainLight, baseNormalWS, coatNormalWS, viewDirWS,
                    diffuseColor, f0, baseRoughness, coatRoughness, coatStrength);

                #if defined(_ADDITIONAL_LIGHTS)
                    #if defined(_CLUSTER_LIGHT_LOOP) || defined(_FORWARD_PLUS)
                        InputData inputData = (InputData)0;
                        inputData.positionWS = input.positionWS;
                        inputData.normalizedScreenSpaceUV = GetNormalizedScreenSpaceUV(input.positionCS);
                        uint pixelLightCount = GetAdditionalLightsCount();
                        LIGHT_LOOP_BEGIN(pixelLightCount)
                            Light addLight = GetAdditionalLight(lightIndex, input.positionWS, shadowMask);
                            directLighting += EvaluateCarLight(
                                addLight, baseNormalWS, coatNormalWS, viewDirWS,
                                diffuseColor, f0, baseRoughness, coatRoughness, coatStrength);
                        LIGHT_LOOP_END
                    #else
                        uint pixelLightCount = GetAdditionalLightsCount();
                        for (uint lightIndex = 0u; lightIndex < pixelLightCount; ++lightIndex)
                        {
                            Light addLight = GetAdditionalLight(lightIndex, input.positionWS, shadowMask);
                            directLighting += EvaluateCarLight(
                                addLight, baseNormalWS, coatNormalWS, viewDirWS,
                                diffuseColor, f0, baseRoughness, coatRoughness, coatStrength);
                        }
                    #endif
                #endif

                // Indirect Diffuse (SH) & Glossy Environment Reflection (Base + Clearcoat)
                half3 sh = SampleSH(baseNormalWS);
                half3 indirectDiffuse = sh * diffuseColor * occlusion;

                half3 reflDirBase = reflect(-viewDirWS, baseNormalWS);
                half3 reflDirCoat = reflect(-viewDirWS, coatNormalWS);
                half3 envBase = GlossyEnvironmentReflection(reflDirBase, input.positionWS, baseRoughness, occlusion);
                half3 envCoat = GlossyEnvironmentReflection(reflDirCoat, input.positionWS, coatRoughness, occlusion);

                half3 fresnelBase = SchlickFresnel(coatNdotV, f0);
                half fresnelCoat = saturate(SchlickFresnel(coatNdotV, half3(0.04h, 0.04h, 0.04h)).r + _FresnelBias * fresnelGrazing) * coatStrength;

                half3 indirectSpec = envBase * fresnelBase * (1.0h - fresnelCoat) + envCoat * fresnelCoat;

                // Emissive LED lens channels driven via MaterialPropertyBlock
                half3 emission = half3(0.0h, 0.0h, 0.0h);
                emission += _BrakeEmissionColor.rgb * (emissiveMask.r * _BrakeIntensity);
                emission += _DrlEmissionColor.rgb * (emissiveMask.g * _DrlIntensity);
                emission += _BlinkerEmissionColor.rgb * (emissiveMask.b * _BlinkerLeftIntensity + emissiveMask.a * _BlinkerRightIntensity);

                // Subtle underglow upward bounce on lower rocker panels
                half underglowMask = 1.0h - smoothstep(0.05h, 0.45h, input.positionOS.y);
                emission += _UnderglowColor.rgb * (_UnderglowIntensity * underglowMask * saturate(1.0h - coatNormalWS.y));

                half3 colorHDR = directLighting + indirectDiffuse * (1.0h - fresnelCoat) + indirectSpec + emission;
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
