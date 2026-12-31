Shader "SignalTrap/VolumetricLightCone"
{
    Properties
    {
        [Header(Beam Appearance)]
        [HDR] _Color ("Beam Color HDR", Color) = (1.0, 0.86, 0.62, 0.32)
        _Intensity ("Beam Intensity", Range(0.0, 6.0)) = 1.15
        _AxialFalloff ("Axial Falloff Power", Range(0.5, 5.0)) = 2.1
        _TipFade ("Tip Soft Fade", Range(0.0, 0.4)) = 0.08

        [Header(Soft Edge and Depth Fade)]
        _FresnelPower ("Edge Fresnel Power", Range(0.5, 6.0)) = 2.35
        _DepthFadeDistance ("Scene Depth Fade (m)", Range(0.1, 8.0)) = 1.85
        _CameraNearFade ("Camera Near Fade (m)", Range(0.2, 6.0)) = 1.4
        _HazeNoiseSpeed ("Dust Drift Speed", Float) = 0.25
        _HazeNoiseStrength ("Dust Variation Strength", Range(0.0, 0.6)) = 0.18
    }

    SubShader
    {
        Tags
        {
            "RenderPipeline" = "UniversalPipeline"
            "RenderType" = "Transparent"
            "Queue" = "Transparent+10"
            "IgnoreProjector" = "True"
        }
        LOD 150

        HLSLINCLUDE
        #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/Core.hlsl"

        CBUFFER_START(UnityPerMaterial)
            half4 _Color;
            half _Intensity;
            half _AxialFalloff;
            half _TipFade;
            half _FresnelPower;
            float _DepthFadeDistance;
            float _CameraNearFade;
            float _HazeNoiseSpeed;
            half _HazeNoiseStrength;
        CBUFFER_END
        ENDHLSL

        Pass
        {
            Name "VolumetricBeamAdditive"
            Tags { "LightMode" = "UniversalForward" }

            Blend SrcAlpha One
            ZWrite Off
            ZTest LEqual
            Cull Back

            HLSLPROGRAM
            #pragma target 3.0
            #pragma vertex vert
            #pragma fragment frag
            #pragma multi_compile_fog
            #pragma multi_compile_instancing

            #include "Packages/com.unity.render-pipelines.universal/ShaderLibrary/DeclareDepthTexture.hlsl"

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
                float3 positionWS : TEXCOORD1;
                half3 normalWS    : TEXCOORD2;
                float4 screenPos  : TEXCOORD3;
                float eyeDepth    : TEXCOORD4;
                half fogFactor    : TEXCOORD5;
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
                output.positionWS = posInputs.positionWS;
                output.normalWS = TransformObjectToWorldNormal(input.normalOS);
                output.uv = input.uv;
                output.screenPos = ComputeScreenPos(posInputs.positionCS);
                output.eyeDepth = -posInputs.positionVS.z;
                output.fogFactor = ComputeFogFactor(posInputs.positionCS.z);
                return output;
            }

            half4 frag(Varyings input) : SV_Target
            {
                UNITY_SETUP_INSTANCE_ID(input);
                UNITY_SETUP_STEREO_EYE_INDEX_POST_VERTEX(input);

                half3 nWS = SafeNormalize(input.normalWS);
                half3 vWS = SafeNormalize(_WorldSpaceCameraPos - input.positionWS);

                // Soft silhouette edge vanish via view-angle Fresnel
                half ndotv = abs(dot(nWS, vWS));
                half edgeFade = pow(saturate(ndotv), _FresnelPower);

                // Axial falloff from emitter apex (uv.y = 0 or 1 depending on mesh; assume 1 = apex, 0 = far mouth)
                half tipFade = smoothstep(1.0h, 1.0h - max(_TipFade, 0.001h), (half)input.uv.y);
                half axial = pow(saturate((half)input.uv.y), _AxialFalloff) * tipFade;

                // Cheap drifting air haze shimmer (zero raymarching)
                float driftA = sin(input.uv.y * 14.0 - _Time.y * _HazeNoiseSpeed + input.uv.x * 6.2831);
                float driftB = sin(input.positionWS.y * 1.3 + input.positionWS.z * 0.45 + _Time.y * (_HazeNoiseSpeed * 0.6));
                half haze = lerp(1.0h, 0.72h + 0.28h * (half)(0.5 * (driftA + driftB)), _HazeNoiseStrength);

                // Soft depth intersection against road and vehicles
                float2 screenUV = input.screenPos.xy / max(input.screenPos.w, 1e-4);
                float rawSceneDepth = SampleSceneDepth(screenUV);
                float sceneEyeDepth = LinearEyeDepth(rawSceneDepth, _ZBufferParams);
                half depthFade = saturate((half)((sceneEyeDepth - input.eyeDepth) / max(_DepthFadeDistance, 0.05)));

                // Fade gently when camera enters the cone
                half camFade = saturate((half)((input.eyeDepth - 0.15) / max(_CameraNearFade, 0.1)));

                half alpha = saturate(_Color.a * edgeFade * axial * depthFade * camFade * haze);
                half3 beamRGB = _Color.rgb * _Intensity;
                beamRGB = MixFogColor(beamRGB, half3(0.0h, 0.0h, 0.0h), input.fogFactor);
                return half4(beamRGB, alpha);
            }
            ENDHLSL
        }
    }

    FallBack Off
}
