Shader "SignalTrap/WindshieldRain"
{
    Properties
    {
        [Header(Rain Flow Layers)]
        _RainIntensity ("Rain Intensity", Range(0.0, 1.0)) = 0.65
        _DropDensityA ("Primary Drop Density", Float) = 18.0
        _DropDensityB ("Secondary Micro Drop Density", Float) = 32.0
        _FlowSpeed ("Base Flow Speed", Float) = 0.55
        _VelocityShear ("Velocity Shear (XY)", Vector) = (0.0, 0.35, 0.0, 0.0)
        _RefractionStrength ("Refraction Strength", Range(0.0, 0.08)) = 0.024
        [Toggle(_ENABLE_REFRACTION)] _EnableRefraction ("Enable Opaque Refraction (Off on Low Tier)", Float) = 1.0

        [Header(Procedural Wiper Arc)]
        _WiperPhase ("Wiper Phase (0..1)", Range(0.0, 1.0)) = 0.0
        _WiperPivotLeft ("Left Wiper Pivot (UV)", Vector) = (0.28, -0.08, 0.0, 0.0)
        _WiperPivotRight ("Right Wiper Pivot (UV)", Vector) = (0.74, -0.08, 0.0, 0.0)
        _WiperRadius ("Wiper Radius", Range(0.2, 1.2)) = 0.72
        _WiperTrailWidth ("Wiper Trail Softness", Range(0.05, 0.8)) = 0.32
        _WiperClearStrength ("Wiper Clear Strength", Range(0.0, 1.0)) = 0.92
        _WiperActive ("Wiper Active (0/1)", Range(0.0, 1.0)) = 1.0

        [Header(Glass and Dashboard Fresnel)]
        _GlassTint ("Glass Tint", Color) = (0.85, 0.91, 0.96, 1.0)
        _DropletHighlightColor ("Droplet Specular Tint", Color) = (0.92, 0.96, 1.0, 1.0)
        _DashReflectionColor ("Dashboard Reflection Tint", Color) = (0.08, 0.10, 0.13, 1.0)
        _DashReflectionStrength ("Dashboard Reflection Strength", Range(0.0, 0.6)) = 0.18
        _GlareTint ("Sun Visor Glare Tint", Color) = (1.0, 0.88, 0.68, 1.0)
        _GlareStrength ("Sun Visor Glare Strength", Range(0.0, 0.8)) = 0.12
    }

    SubShader
    {
        Tags
        {
            "RenderPipeline" = "UniversalPipeline"
            "RenderType" = "Transparent"
            "Queue" = "Transparent+20"
            "IgnoreProjector" = "True"
        }
        LOD 200

        HLSLINCLUDE
        #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"

        CBUFFER_START(UnityPerMaterial)
            half _RainIntensity;
            float _DropDensityA;
            float _DropDensityB;
            float _FlowSpeed;
            float4 _VelocityShear;
            half _RefractionStrength;
            half _EnableRefraction;

            float _WiperPhase;
            float4 _WiperPivotLeft;
            float4 _WiperPivotRight;
            float _WiperRadius;
            float _WiperTrailWidth;
            half _WiperClearStrength;
            half _WiperActive;

            half4 _GlassTint;
            half4 _DropletHighlightColor;
            half4 _DashReflectionColor;
            half _DashReflectionStrength;
            half4 _GlareTint;
            half _GlareStrength;
        CBUFFER_END

        float4 _GlobalWindShear;
        ENDHLSL

        Pass
        {
            Name "WindshieldRainOverlay"
            Tags { "LightMode" = "UniversalForward" }

            Blend SrcAlpha OneMinusSrcAlpha
            ZWrite Off
            ZTest LEqual
            Cull Off

            HLSLPROGRAM
            #pragma target 3.5
            #pragma vertex vert
            #pragma fragment frag
            #pragma shader_feature_local _ENABLE_REFRACTION
            #pragma multi_compile_instancing

            #if defined(_ENABLE_REFRACTION)
                #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/DeclareOpaqueTexture.hlsl"
            #endif

            struct Attributes
            {
                float4 positionOS : POSITION;
                float3 normalOS   : NORMAL;
                float2 uv         : TEXCOORD0;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                float2 uv         : TEXCOORD0;
                float4 screenPos  : TEXCOORD1;
                half3 normalWS    : TEXCOORD2;
                float3 positionWS : TEXCOORD3;
                UNITY_VERTEX_INPUT_INSTANCE_ID
                UNITY_VERTEX_OUTPUT_STEREO
            };

            inline float Hash21(float2 p)
            {
                p = frac(p * float2(127.1, 311.7));
                p += dot(p, p + 34.23);
                return frac(p.x * p.y);
            }

            // Returns (offsetX, offsetY, mask) for an animated raindrop rivulet layer
            half3 RainLayer(float2 uv, float density, float t, float2 shear)
            {
                // Shear UV slightly horizontally/vertically as speed increases
                float2 radial = uv - float2(0.5, 0.45);
                float2 shearedUV = uv - radial * (shear.y * 0.25) - float2(shear.x * 0.12, 0.0);
                float2 st = shearedUV * float2(density, density * 0.42);
                st.y += t * _FlowSpeed;

                float2 gv = frac(st) - 0.5;
                float2 id = floor(st);
                float n = Hash21(id);

                float dropT = t * (0.85 + n * 0.65) + n * 6.2831;
                float wobble = sin(dropT * 1.9 + st.y * 3.0) * 0.18;
                float yPos = -sin(dropT + sin(dropT) * 0.5) * 0.34;
                float2 dropCenter = float2(wobble, yPos);

                float2 delta = gv - dropCenter;
                float2 dropDelta = delta * float2(1.0, 2.15);
                float dropDist = length(dropDelta);
                half dropMask = smoothstep(0.24h, 0.04h, (half)dropDist);

                // Trailing thin rivulet above the moving bead
                float trailDistX = abs(gv.x - wobble * smoothstep(0.0, 0.45, gv.y - yPos));
                float inTrailY = step(yPos, gv.y) * smoothstep(0.48, 0.05, gv.y - yPos);
                half trailMask = smoothstep(0.09h, 0.015h, (half)trailDistX) * (half)inTrailY * 0.55h;

                half2 dropOffset = (half2)(dropDelta * dropMask * 2.2 + float2(gv.x - wobble, 0.0) * trailMask * 1.1);
                half combinedMask = max(dropMask, trailMask);
                return half3(dropOffset, combinedMask);
            }

            // Procedural dual-arm wiper sweep clearing mask (returns 1 = wiped clean, 0 = wet)
            half EvaluateWiperArm(float2 uv, float2 pivot, float phase, float startAngle, float endAngle)
            {
                float2 rel = uv - pivot;
                float radius = length(rel);
                if (radius > _WiperRadius || rel.y < 0.0)
                {
                    return 0.0h;
                }

                float angle = atan2(rel.y, rel.x);
                float currentAngle = lerp(startAngle, endAngle, phase);
                // Distance behind the sweeping blade edge (phase sweeps 0->1->0)
                float minA = min(startAngle, endAngle);
                float maxA = max(startAngle, endAngle);
                float inArc = step(minA, angle) * step(angle, maxA);
                float distFromBlade = abs(angle - currentAngle);
                float radialMask = smoothstep(_WiperRadius, _WiperRadius - 0.045, radius);

                // Cleanest right behind the blade, gradually fills back over time
                float wiped = smoothstep(_WiperTrailWidth + 0.35, 0.015, distFromBlade) * inArc * radialMask;
                return (half)wiped;
            }

            Varyings vert(Attributes input)
            {
                Varyings output = (Varyings)0;
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_TRANSFER_INSTANCE_ID(input, output);
                UNITY_INITIALIZE_VERTEX_OUTPUT_STEREO(output);

                VertexPositionInputs posInputs = GetVertexPositionInputs(input.positionOS.xyz);
                output.positionCS = posInputs.positionCS;
                output.positionWS = posInputs.positionWS;
                output.normalWS = TransformObjectToWorldNormal(input.normalOS);
                output.uv = input.uv;
                output.screenPos = ComputeScreenPos(posInputs.positionCS);
                return output;
            }

            half4 frag(Varyings input) : SV_Target
            {
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(input);

                float2 uv = input.uv;
                float2 shear = _VelocityShear.xy + _GlobalWindShear.xy;
                float t = _Time.y;

                // Dual animated raindrop flow layers
                half3 layerA = RainLayer(uv, _DropDensityA, t, shear);
                half3 layerB = RainLayer(uv + float2(0.37, 0.19), _DropDensityB, t * 1.38, shear * 1.25);

                half2 totalOffset = layerA.xy * 0.72h + layerB.xy * 0.38h;
                half rainMask = saturate((layerA.z * 0.78h + layerB.z * 0.48h) * _RainIntensity);

                // Wiper arc clearing (left & right synced blades)
                half wipeL = EvaluateWiperArm(uv, _WiperPivotLeft.xy, _WiperPhase, 0.18, 2.38);
                half wipeR = EvaluateWiperArm(uv, _WiperPivotRight.xy, _WiperPhase, 0.22, 2.42);
                half wipeClear = saturate(max(wipeL, wipeR)) * _WiperActive * _WiperClearStrength;
                rainMask *= (1.0h - wipeClear);
                totalOffset *= (1.0h - wipeClear);

                // Subtle Fresnel dashboard reflection along lower windshield
                half3 viewDirWS = SafeNormalize(_WorldSpaceCameraPos - input.positionWS);
                half3 normalWS = SafeNormalize(input.normalWS);
                half fresnel = pow(1.0h - abs(dot(normalWS, viewDirWS)), 3.0h);
                half dashBand = (1.0h - smoothstep(0.0h, 0.46h, (half)uv.y)) * (0.45h + 0.55h * fresnel);
                half3 dashRefl = _DashReflectionColor.rgb * (dashBand * _DashReflectionStrength);

                // Upper sun-visor scatter glare
                half glareBand = smoothstep(0.55h, 1.0h, (half)uv.y) * smoothstep(0.85h, 0.25h, abs((half)uv.x - 0.5h));
                half3 glare = _GlareTint.rgb * (glareBand * _GlareStrength * (0.5h + 0.5h * rainMask));

                half3 dropSpec = _DropletHighlightColor.rgb * (rainMask * 0.55h);

                #if defined(_ENABLE_REFRACTION)
                    float2 screenUV = input.screenPos.xy / max(input.screenPos.w, 1e-4);
                    float2 refrUV = saturate(screenUV + totalOffset * (_RefractionStrength * _RainIntensity * _EnableRefraction));
                    half3 sceneColor = SampleSceneColor(refrUV);
                    half3 refracted = sceneColor * lerp(half3(1.0h, 1.0h, 1.0h), _GlassTint.rgb, rainMask * 0.35h) + dropSpec * 0.35h + dashRefl + glare;
                    half outAlpha = saturate(rainMask * 0.92h + dashBand * _DashReflectionStrength * 0.5h + glareBand * _GlareStrength * 0.35h);
                    return half4(refracted, outAlpha);
                #else
                    // Low-tier zero-grab fallback: crisp specular beads + dashboard tint
                    half3 fallbackColor = dropSpec + dashRefl + glare;
                    half fallbackAlpha = saturate(rainMask * 0.36h + dashBand * _DashReflectionStrength * 0.55h + glareBand * _GlareStrength * 0.30h);
                    return half4(fallbackColor, fallbackAlpha);
                #endif
            }
            ENDHLSL
        }
    }

    FallBack Off
}
