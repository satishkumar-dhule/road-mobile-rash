Shader "SignalTrap/PoliceStrobeEmissive"
{
    Properties
    {
        [Header(Strobe Colors HDR)]
        [HDR] _ColorA ("Red Bar Color HDR", Color) = (8.5, 0.18, 0.12, 1.0)
        [HDR] _ColorB ("Blue Bar Color HDR", Color) = (0.14, 1.35, 9.5, 1.0)
        _BaseHousingColor ("Inactive Lens Base", Color) = (0.04, 0.04, 0.05, 1.0)
        _HdrIntensity ("Master HDR Multiplier", Range(0.0, 4.0)) = 1.45

        [Header(Timing and Pattern)]
        _PulseRate ("Pulse Rate (Hz)", Float) = 3.2
        _PhaseOffset ("Phase Offset (0..1)", Float) = 0.0
        _SplitPosition ("Red/Blue Split UV.x", Range(0.1, 0.9)) = 0.5
        _IdleFloor ("Off-Cycle Glow Floor", Range(0.0, 0.4)) = 0.08
        _UseVertexColorSplit ("Use Vertex Color R as Mask (0/1)", Range(0.0, 1.0)) = 0.0
    }

    SubShader
    {
        Tags
        {
            "RenderPipeline" = "UniversalPipeline"
            "RenderType" = "Opaque"
            "Queue" = "Geometry"
        }
        LOD 200

        HLSLINCLUDE
        #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"

        CBUFFER_START(UnityPerMaterial)
            half4 _ColorA;
            half4 _ColorB;
            half4 _BaseHousingColor;
            half _HdrIntensity;
            float _PulseRate;
            float _PhaseOffset;
            float _SplitPosition;
            half _IdleFloor;
            half _UseVertexColorSplit;
        CBUFFER_END

        // Global accessibility toggle driven by settings/WeatherAtmosphereController (outside UnityPerMaterial)
        float _CalmMode;
        ENDHLSL

        Pass
        {
            Name "StrobeEmissiveForward"
            Tags { "LightMode" = "UniversalForward" }

            Cull Back
            ZWrite On
            ZTest LEqual

            HLSLPROGRAM
            #pragma target 3.0
            #pragma vertex vert
            #pragma fragment frag
            #pragma multi_compile_fog
            #pragma multi_compile_instancing

            struct Attributes
            {
                float4 positionOS : POSITION;
                float3 normalOS   : NORMAL;
                float2 uv         : TEXCOORD0;
                half4 color       : COLOR;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                float2 uv         : TEXCOORD0;
                half4 color       : COLOR;
                half3 normalWS    : TEXCOORD1;
                float3 positionWS : TEXCOORD2;
                half fogFactor    : TEXCOORD3;
                UNITY_VERTEX_INPUT_INSTANCE_ID
                UNITY_VERTEX_OUTPUT_STEREO
            };

            // Realistic LED double-flash police strobe envelope over phase [0..1)
            inline half DoubleFlashPulse(float phase)
            {
                float p = frac(phase);
                float flash1 = smoothstep(0.0, 0.03, p) * (1.0 - smoothstep(0.09, 0.14, p));
                float flash2 = smoothstep(0.18, 0.21, p) * (1.0 - smoothstep(0.28, 0.34, p));
                return (half)saturate(flash1 + flash2);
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
                output.color = input.color;
                output.fogFactor = ComputeFogFactor(posInputs.positionCS.z);
                return output;
            }

            half4 frag(Varyings input) : SV_Target
            {
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(input);

                float phase = frac(_Time.y * _PulseRate + _PhaseOffset);
                half calm = saturate((half)_CalmMode);

                // In Calm Mode, eliminate harsh flashing and hold a steady gentle emergency glow
                half pulseA = lerp(DoubleFlashPulse(phase), 0.35h, calm);
                half pulseB = lerp(DoubleFlashPulse(phase + 0.5), 0.35h, calm);

                pulseA = max(pulseA, _IdleFloor);
                pulseB = max(pulseB, _IdleFloor);

                // Split red/blue either by UV.x or vertex color channel R
                float splitCoord = lerp(input.uv.x, (float)input.color.r, _UseVertexColorSplit);
                half sideMask = smoothstep(_SplitPosition - 0.03, _SplitPosition + 0.03, splitCoord);

                half3 activeEmissive = lerp(_ColorA.rgb * pulseA, _ColorB.rgb * pulseB, sideMask);

                // Slight Fresnel glossy lens boost
                half3 nWS = SafeNormalize(input.normalWS);
                half3 vWS = SafeNormalize(_WorldSpaceCameraPos - input.positionWS);
                half fresnel = pow(1.0h - saturate(dot(nWS, vWS)), 3.0h);

                half3 colorHDR = _BaseHousingColor.rgb + activeEmissive * _HdrIntensity * lerp(1.0h, 0.65h, calm) + fresnel * 0.22h;
                colorHDR = MixFog(colorHDR, input.fogFactor);
                return half4(colorHDR, 1.0h);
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

    FallBack Off
}
