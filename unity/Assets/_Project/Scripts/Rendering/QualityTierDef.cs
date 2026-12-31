using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Rendering
{
    public enum AntiAliasingMode
    {
        None = 0,
        FXAA = 1,
        SMAA = 2,
        MSAA2x = 3,
        MSAA4x = 4
    }

    [CreateAssetMenu(menuName = "SignalTrap/Quality Tier Def")]
    public sealed class QualityTierDef : ScriptableObject
    {
        public QualityTier tier = QualityTier.Balanced;
        public int targetFps = 60;

        [Range(0.5f, 1.0f)]
        public float minRenderScale = 0.70f;

        [Range(0.5f, 1.0f)]
        public float maxRenderScale = 0.85f;

        [Range(1, 4)]
        public int shadowCascades = 2;

        public int shadowResolution = 1024;
        public float shadowDistance = 65f;
        public bool enablePlanarReflection = true;

        [Range(0.0f, 1.0f)]
        public float reflectionScale = 0.25f;

        public bool enableMotionBlur;
        public bool enableAutoExposure = true;
        public bool enableMirrors = true;
        public float trafficDrawDistance = 190f;
        public bool enableVolumetricCones = true;
        public AntiAliasingMode aaMode = AntiAliasingMode.FXAA;

        public static void PopulateDefaults(QualityTierDef def, QualityTier tier)
        {
            if (def == null)
            {
                return;
            }

            def.tier = tier;
            switch (tier)
            {
                case QualityTier.Low:
                    def.targetFps = 30;
                    def.minRenderScale = 0.60f;
                    def.maxRenderScale = 0.70f;
                    def.shadowCascades = 1;
                    def.shadowResolution = 512;
                    def.shadowDistance = 35f;
                    def.enablePlanarReflection = false;
                    def.reflectionScale = 0f;
                    def.enableMotionBlur = false;
                    def.enableAutoExposure = false;
                    def.enableMirrors = false;
                    def.trafficDrawDistance = 120f;
                    def.enableVolumetricCones = false;
                    def.aaMode = AntiAliasingMode.None;
                    break;

                case QualityTier.Balanced:
                    def.targetFps = 60;
                    def.minRenderScale = 0.70f;
                    def.maxRenderScale = 0.85f;
                    def.shadowCascades = 2;
                    def.shadowResolution = 1024;
                    def.shadowDistance = 65f;
                    def.enablePlanarReflection = true;
                    def.reflectionScale = 0.25f;
                    def.enableMotionBlur = false;
                    def.enableAutoExposure = true;
                    def.enableMirrors = true;
                    def.trafficDrawDistance = 190f;
                    def.enableVolumetricCones = true;
                    def.aaMode = AntiAliasingMode.FXAA;
                    break;

                case QualityTier.UltraLive:
                    def.targetFps = 60;
                    def.minRenderScale = 0.85f;
                    def.maxRenderScale = 1.00f;
                    def.shadowCascades = 3;
                    def.shadowResolution = 2048;
                    def.shadowDistance = 110f;
                    def.enablePlanarReflection = true;
                    def.reflectionScale = 0.50f;
                    def.enableMotionBlur = true;
                    def.enableAutoExposure = true;
                    def.enableMirrors = true;
                    def.trafficDrawDistance = 280f;
                    def.enableVolumetricCones = true;
                    def.aaMode = AntiAliasingMode.MSAA2x;
                    break;

                default:
                    PopulateDefaults(def, QualityTier.Balanced);
                    break;
            }
        }
    }
}
