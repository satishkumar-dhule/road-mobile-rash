Shader "SignalTrap/ExhaustHeatHaze"
{
    Properties
    {
        [Header(Heat Distortion)]
        _DistortionStrength ("Heat Distortion Strength", Range(0.0, 0.06)) = 0.018
        _TurbulenceScale ("Turbulence Scale", Float) = 6.5
        _TurbulenceSpeed ("Turbulence Speed", Float) = 5.2
        _SoftDepthFade ("Depth Fade Distance (m)", Range(0.05, 2.0)) = 0.45
        [Toggle(_ENABLE_REFRACTION)] _EnableRefraction ("Enable Opaque Distortion", Float) = 1.0

        [Header(Nitro Plume Core)]
        [HDR] _NitroCoreColor ("Nitro Core HDR", Color) = (0.35, 1.85, 5.2, 1.0)
        [HDR] _NitroOuterColor ("Nitro Outer HDR", Color) = (4.0, 0.95, 0.15, 1.0)
        _NitroIntensity ("Nitro Intensity", Range(0.0, 3.0)) = 0.0
    }

    SubShader
    {
        Tags
        {
            "RenderPipeline" = "UniversalPipeline"
            "RenderType" = "Transparent"
            "Queue" = "Transparent+50"
            "IgnoreProjector" = "True"
        }
        LOD 150

        HLSLINCLUDE
        #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"

        CBUFFER_START(UnityPerMaterial)
            half _DistortionStrength;
            float _TurbulenceScale;
            float _TurbulenceSpeed;
            float _SoftDepthFade;
            half _EnableRefraction;
            half4 _NitroCoreColor;
            half4 _NitroOuterColor;
            half _NitroIntensity;
        CBUFFER_END
        ENDHLSL

        Pass
        {
            Name "ExhaustHeatHazePass"
            Tags { "LightMode" = "UniversalForward" }

            Blend SrcAlpha OneMinusSrcAlpha
            ZWrite Off
            ZTest LEqual
            Cull Off

            HLSLPROGRAM
            #pragma target 3.0
            #pragma vertex vert
            #pragma fragment frag
            #pragma shader_feature_local _ENABLE_REFRACTION
            #pragma multi_compile_instancing

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/DeclareDepthTexture.hlsl"
            #if defined(_ENABLE_REFRACTION)
                #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/DeclareOpaqueTexture.hlsl"
            #endif

            struct Attributes
            {
                float4 positionOS : POSITION;
                float2 uv         : TEXCOORD0;
                half4 color       : COLOR;
                UNITY_VERTEX_INPUT_INSTANCE_ID
            };

            struct Varyings
            {
                float4 positionCS : SV_POSITION;
                float2 uv         : TEXCOORD0;
                float4 screenPos  : TEXCOORD1;
                float eyeDepth    : TEXCOORD2;
                half4 color       : COLOR;
                UNITY_VERTEX_INPUT_INSTANCE_ID
                UNITY_VERTEX_OUTPUT_STEREO
            };

            Varyings vert(Attributes input)
            {
                Varyings output = (Varyings)0;
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_TRANSFER_INSTANCE_ID(input, output);
                UNITY_INITIALIZE_VERTEX_OUTPUT_STEREO(output);

                VertexPositionInputs posInputs = GetVertexPositionInputs(input.positionOS.xyz);
                output.positionCS = posInputs.positionCS;
                output.uv = input.uv;
                output.screenPos = ComputeScreenPos(posInputs.positionCS);
                output.eyeDepth = -posInputs.positionVS.z;
                output.color = input.color;
                return output;
            }

            half4 frag(Varyings input) : SV_Target
            {
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(input);

                float2 uv = input.uv;
                // Radial + longitudinal soft plume mask (uv.y = 0 at pipe tip, 1 at plume tail)
                half radial = 1.0h - smoothstep(0.05h, 0.5h, abs((half)uv.x - 0.5h));
                half axial = smoothstep(0.0h, 0.14h, (half)uv.y) * smoothstep(1.0h, 0.22h, (half)uv.y);
                half mask = radial * radial * axial * input.color.a;

                float2 screenUV = input.screenPos.xy / max(input.screenPos.w, 1e-4);
                float rawDepth = SampleSceneDepth(screenUV);
                float sceneEyeDepth = LinearEyeDepth(rawDepth, _ZBufferParams);
                half depthFade = saturate((half)((sceneEyeDepth - input.eyeDepth) / max(_SoftDepthFade, 0.05)));
                mask *= depthFade;

                float t = _Time.y * _TurbulenceSpeed;
                float waveX = sin(uv.y * _TurbulenceScale * 2.2 - t * 1.45 + uv.x * 5.0);
                float waveY = cos(uv.y * _TurbulenceScale * 1.6 - t * 2.1 - uv.x * 6.5);
                half2 offset = half2((half)waveX, (half)waveY) * (_DistortionStrength * mask);

                // Optional HDR nitro plume core blended from tip to tail
                half coreMask = pow(saturate(mask), 1.6h) * smoothstep(0.85h, 0.08h, (half)uv.y);
                half3 nitroRGB = lerp(_NitroOuterColor.rgb, _NitroCoreColor.rgb, coreMask) * (_NitroIntensity * mask);

                #if defined(_ENABLE_REFRACTION)
                    float2 refrUV = saturate(screenUV + offset * _EnableRefraction);
                    half3 distorted = SampleSceneColor(refrUV);
                    half3 finalRGB = distorted + nitroRGB;
                    half outAlpha = saturate(mask * 0.78h + _NitroIntensity * mask * 0.35h);
                    return half4(finalRGB, outAlpha);
                #else
                    half outAlpha = saturate(_NitroIntensity * mask * 0.65h + mask * 0.05h);
                    return half4(nitroRGB, outAlpha);
                #endif
            }
            ENDHLSL
        }
    }

    FallBack Off
}
