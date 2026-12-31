using System.IO;
using UnityEditor;
using UnityEngine;
using UnityEngine.Rendering;

namespace SignalTrap.Editor
{
    /// <summary>
    /// Slice 1 (Stage 2) deep module: builds mobile-ready automotive Clearcoat material presets
    /// (both SRP-Batcher custom <c>SignalTrap/CarClearcoat</c> and stock <c>URP/Lit</c> Clear Coat)
    /// and enforces lightweight 128 px time-sliced/baked <see cref="ReflectionProbe"/> settings.
    /// </summary>
    public static class ClearcoatMaterialBuilder
    {
        public const string VehiclesMatDir = "Assets/_Project/Materials/Vehicles";
        public const string EnvMatDir = "Assets/_Project/Materials/Environment";

        public const string HeroPaintCustomPath = VehiclesMatDir + "/Mat_HeroPaint_Clearcoat_Custom.mat";
        public const string HeroPaintUrpLitPath = VehiclesMatDir + "/Mat_HeroPaint_URPLit_Clearcoat.mat";
        public const string PaintCrimsonPath = VehiclesMatDir + "/Mat_Paint_CrimsonPearl.mat";
        public const string PaintCoastalSilverPath = VehiclesMatDir + "/Mat_Paint_CoastalSilver.mat";
        public const string PaintMidnightCobaltPath = VehiclesMatDir + "/Mat_Paint_MidnightCobalt.mat";
        public const string TrafficSharedPath = VehiclesMatDir + "/Mat_Traffic_Shared.mat";
        public const string PoliceLiveryPath = VehiclesMatDir + "/Mat_Police_Interceptor.mat";
        public const string GlassTintedPath = VehiclesMatDir + "/Mat_Glass_Tinted.mat";
        public const string RubberTirePath = VehiclesMatDir + "/Mat_Rubber_Tire.mat";
        public const string ChromeTrimPath = VehiclesMatDir + "/Mat_Chrome_Trim.mat";
        public const string HeadlightEmissivePath = VehiclesMatDir + "/Mat_Emissive_Headlight.mat";
        public const string TaillightEmissivePath = VehiclesMatDir + "/Mat_Emissive_Taillight.mat";
        public const string StrobeBarPath = VehiclesMatDir + "/Mat_Emissive_StrobeBar.mat";

        public const string EnvConcretePath = EnvMatDir + "/Mat_Env_Concrete.mat";
        public const string EnvFacadeGlassPath = EnvMatDir + "/Mat_Env_FacadeGlass.mat";
        public const string EnvPalmTrunkPath = EnvMatDir + "/Mat_Env_PalmTrunk.mat";
        public const string EnvPalmFoliagePath = EnvMatDir + "/Mat_Env_PalmFoliage.mat";
        public const string EnvMetalPolePath = EnvMatDir + "/Mat_Env_MetalPole.mat";
        public const string EnvSodiumLampPath = EnvMatDir + "/Mat_Emissive_SodiumLamp.mat";

        private const int MobileProbeResolution = 128;

        [MenuItem("SignalTrap/LookDev/Build Clearcoat Material Presets", priority = 165)]
        public static void BuildClearcoatPresets()
        {
            EnsureFolder(VehiclesMatDir);
            EnsureFolder(EnvMatDir);

            Shader customClearcoat = Shader.Find("SignalTrap/CarClearcoat");
            Shader urpLit = Shader.Find("Universal Render Pipeline/Lit");
            Shader strobeShader = Shader.Find("SignalTrap/PoliceStrobeEmissive");

            Shader paintFallback = customClearcoat != null ? customClearcoat : urpLit;
            if (urpLit == null && customClearcoat == null)
            {
                Debug.LogError("[ClearcoatMaterialBuilder] Neither 'SignalTrap/CarClearcoat' nor 'Universal Render Pipeline/Lit' found.");
                return;
            }

            CreateOrUpdateCustomClearcoat(
                HeroPaintCustomPath, paintFallback,
                new Color(0.84f, 0.09f, 0.10f, 1f), metallic: 0.85f, smoothness: 0.88f,
                flakeStrength: 0.55f, clearcoatStrength: 1.0f, clearcoatSmoothness: 0.96f,
                prismStrength: 0.0f);

            CreateOrUpdateCustomClearcoat(
                PaintCrimsonPath, paintFallback,
                new Color(0.68f, 0.05f, 0.12f, 1f), metallic: 0.88f, smoothness: 0.90f,
                flakeStrength: 0.65f, clearcoatStrength: 1.0f, clearcoatSmoothness: 0.97f,
                prismStrength: 0.18f);

            CreateOrUpdateCustomClearcoat(
                PaintCoastalSilverPath, paintFallback,
                new Color(0.76f, 0.79f, 0.84f, 1f), metallic: 0.92f, smoothness: 0.90f,
                flakeStrength: 0.50f, clearcoatStrength: 1.0f, clearcoatSmoothness: 0.96f,
                prismStrength: 0.0f);

            CreateOrUpdateCustomClearcoat(
                PaintMidnightCobaltPath, paintFallback,
                new Color(0.06f, 0.16f, 0.42f, 1f), metallic: 0.86f, smoothness: 0.89f,
                flakeStrength: 0.58f, clearcoatStrength: 1.0f, clearcoatSmoothness: 0.96f,
                prismStrength: 0.22f);

            // Shared traffic atlas material tinted per-instance via MaterialPropertyBlock in TrafficViewPool.
            CreateOrUpdateCustomClearcoat(
                TrafficSharedPath, paintFallback,
                new Color(0.72f, 0.74f, 0.78f, 1f), metallic: 0.35f, smoothness: 0.72f,
                flakeStrength: 0.0f, clearcoatStrength: 0.65f, clearcoatSmoothness: 0.84f,
                prismStrength: 0.0f);

            CreateOrUpdateCustomClearcoat(
                PoliceLiveryPath, paintFallback,
                new Color(0.10f, 0.12f, 0.16f, 1f), metallic: 0.55f, smoothness: 0.84f,
                flakeStrength: 0.10f, clearcoatStrength: 0.95f, clearcoatSmoothness: 0.94f,
                prismStrength: 0.0f);

            // Stock URP/Lit Clear Coat preset for artists preferring Unity's built-in shader or Shader Graph ref.
            if (urpLit != null)
            {
                CreateOrUpdateUrpLitClearcoat(
                    HeroPaintUrpLitPath, urpLit,
                    new Color(0.84f, 0.09f, 0.10f, 1f), metallic: 0.85f, smoothness: 0.90f,
                    clearcoatMask: 1.0f, clearcoatSmoothness: 0.96f);

                CreateOrUpdateSimpleUrpLit(GlassTintedPath, urpLit, new Color(0.05f, 0.07f, 0.10f, 1f), 0.15f, 0.95f, Color.black);
                CreateOrUpdateSimpleUrpLit(RubberTirePath, urpLit, new Color(0.09f, 0.09f, 0.10f, 1f), 0.0f, 0.22f, Color.black);
                CreateOrUpdateSimpleUrpLit(ChromeTrimPath, urpLit, new Color(0.82f, 0.84f, 0.86f, 1f), 0.96f, 0.92f, Color.black);
                CreateOrUpdateSimpleUrpLit(HeadlightEmissivePath, urpLit, Color.white, 0.0f, 0.90f, new Color(3.6f, 3.8f, 4.2f, 1f));
                CreateOrUpdateSimpleUrpLit(TaillightEmissivePath, urpLit, new Color(0.75f, 0.06f, 0.06f, 1f), 0.0f, 0.88f, new Color(4.2f, 0.16f, 0.10f, 1f));

                CreateOrUpdateSimpleUrpLit(EnvConcretePath, urpLit, new Color(0.62f, 0.59f, 0.55f, 1f), 0.0f, 0.24f, Color.black);
                CreateOrUpdateSimpleUrpLit(EnvFacadeGlassPath, urpLit, new Color(0.14f, 0.24f, 0.34f, 1f), 0.20f, 0.90f, new Color(0.32f, 0.24f, 0.14f, 1f));
                CreateOrUpdateSimpleUrpLit(EnvPalmTrunkPath, urpLit, new Color(0.34f, 0.25f, 0.18f, 1f), 0.0f, 0.18f, Color.black);
                CreateOrUpdateSimpleUrpLit(EnvPalmFoliagePath, urpLit, new Color(0.16f, 0.38f, 0.14f, 1f), 0.0f, 0.34f, Color.black);
                CreateOrUpdateSimpleUrpLit(EnvMetalPolePath, urpLit, new Color(0.24f, 0.26f, 0.30f, 1f), 0.82f, 0.55f, Color.black);
                CreateOrUpdateSimpleUrpLit(EnvSodiumLampPath, urpLit, new Color(1.0f, 0.80f, 0.48f, 1f), 0.0f, 0.85f, new Color(4.5f, 2.8f, 0.9f, 1f));
            }

            if (strobeShader != null)
            {
                Material strobeMat = LoadOrCreateMaterial(StrobeBarPath, strobeShader);
                strobeMat.enableInstancing = true;
                EditorUtility.SetDirty(strobeMat);
            }
            else if (urpLit != null)
            {
                CreateOrUpdateSimpleUrpLit(StrobeBarPath, urpLit, Color.red, 0.1f, 0.9f, new Color(3.5f, 0.2f, 0.4f, 1f));
            }

            AssetDatabase.SaveAssets();
            Debug.Log("[ClearcoatMaterialBuilder] Clearcoat & modular environment material presets generated.");
        }

        /// <summary>
        /// Locks a <see cref="ReflectionProbe"/> to mobile-safe defaults:
        /// 128 px cubemap, IndividualFaces time-slicing (for realtime) or Baked mode, and tight clip distance.
        /// </summary>
        public static void ConfigureMobileReflectionProbe(
            ReflectionProbe probe,
            bool isBaked,
            Vector3 boxSize,
            bool boxProjection)
        {
            if (probe == null)
            {
                return;
            }

            probe.resolution = MobileProbeResolution;
            probe.size = boxSize;
            probe.boxProjection = boxProjection;
            probe.hdr = true;
            probe.intensity = 1.0f;
            probe.shadowDistance = 30f;
            probe.nearClipPlane = 0.3f;
            probe.farClipPlane = 120f;

            if (isBaked)
            {
                probe.mode = ReflectionProbeMode.Baked;
                probe.refreshMode = ReflectionProbeRefreshMode.OnAwake;
                probe.timeSlicingMode = ReflectionProbeTimeSlicingMode.AllFacesAtOnce;
            }
            else
            {
                probe.mode = ReflectionProbeMode.Realtime;
                probe.refreshMode = ReflectionProbeRefreshMode.ViaScripting;
                probe.timeSlicingMode = ReflectionProbeTimeSlicingMode.IndividualFaces;
            }
        }

        private static void CreateOrUpdateCustomClearcoat(
            string path,
            Shader shader,
            Color baseColor,
            float metallic,
            float smoothness,
            float flakeStrength,
            float clearcoatStrength,
            float clearcoatSmoothness,
            float prismStrength)
        {
            Material mat = LoadOrCreateMaterial(path, shader);
            mat.enableInstancing = true;
            SetColorIfPresent(mat, "_BaseColor", baseColor);
            SetFloatIfPresent(mat, "_Metallic", metallic);
            SetFloatIfPresent(mat, "_Smoothness", smoothness);
            SetFloatIfPresent(mat, "_FlakeStrength", flakeStrength);
            SetFloatIfPresent(mat, "_ClearcoatStrength", clearcoatStrength);
            SetFloatIfPresent(mat, "_ClearcoatSmoothness", clearcoatSmoothness);
            SetFloatIfPresent(mat, "_FresnelBias", 0.18f);
            SetFloatIfPresent(mat, "_PrismStrength", prismStrength);
            SetFloatIfPresent(mat, "_WetnessCoatBoost", 0.25f);
            EditorUtility.SetDirty(mat);
        }

        private static void CreateOrUpdateUrpLitClearcoat(
            string path,
            Shader urpLit,
            Color baseColor,
            float metallic,
            float smoothness,
            float clearcoatMask,
            float clearcoatSmoothness)
        {
            Material mat = LoadOrCreateMaterial(path, urpLit);
            mat.enableInstancing = true;
            SetFloatIfPresent(mat, "_WorkflowMode", 1f);
            SetColorIfPresent(mat, "_BaseColor", baseColor);
            SetFloatIfPresent(mat, "_Metallic", metallic);
            SetFloatIfPresent(mat, "_Smoothness", smoothness);
            SetFloatIfPresent(mat, "_ClearCoat", 1f);
            SetFloatIfPresent(mat, "_ClearCoatMask", clearcoatMask);
            SetFloatIfPresent(mat, "_ClearCoatSmoothness", clearcoatSmoothness);
            mat.EnableKeyword("_CLEARCOAT");
            mat.SetFloat("_EnvironmentReflections", 1f);
            mat.SetFloat("_SpecularHighlights", 1f);
            EditorUtility.SetDirty(mat);
        }

        private static void CreateOrUpdateSimpleUrpLit(
            string path,
            Shader urpLit,
            Color baseColor,
            float metallic,
            float smoothness,
            Color emissionColor)
        {
            Material mat = LoadOrCreateMaterial(path, urpLit);
            mat.enableInstancing = true;
            SetColorIfPresent(mat, "_BaseColor", baseColor);
            SetFloatIfPresent(mat, "_Metallic", metallic);
            SetFloatIfPresent(mat, "_Smoothness", smoothness);
            if (emissionColor.maxColorComponent > 0.01f)
            {
                SetColorIfPresent(mat, "_EmissionColor", emissionColor);
                mat.EnableKeyword("_EMISSION");
                mat.globalIlluminationFlags = MaterialGlobalIlluminationFlags.RealtimeEmissive;
            }
            else
            {
                SetColorIfPresent(mat, "_EmissionColor", Color.black);
                mat.DisableKeyword("_EMISSION");
            }
            EditorUtility.SetDirty(mat);
        }

        private static Material LoadOrCreateMaterial(string assetPath, Shader shader)
        {
            Material existing = AssetDatabase.LoadAssetAtPath<Material>(assetPath);
            if (existing != null)
            {
                if (existing.shader != shader)
                {
                    existing.shader = shader;
                }
                return existing;
            }

            Material created = new Material(shader);
            AssetDatabase.CreateAsset(created, assetPath);
            return created;
        }

        private static void SetFloatIfPresent(Material mat, string propertyName, float value)
        {
            if (mat.HasProperty(propertyName))
            {
                mat.SetFloat(propertyName, value);
            }
        }

        private static void SetColorIfPresent(Material mat, string propertyName, Color value)
        {
            if (mat.HasProperty(propertyName))
            {
                mat.SetColor(propertyName, value);
            }
        }

        private static void EnsureFolder(string assetDir)
        {
            if (AssetDatabase.IsValidFolder(assetDir))
            {
                return;
            }

            string normalized = assetDir.Replace('\\', '/');
            string[] parts = normalized.Split('/');
            string current = parts[0];
            for (int i = 1; i < parts.Length; i++)
            {
                string next = current + "/" + parts[i];
                if (!AssetDatabase.IsValidFolder(next))
                {
                    AssetDatabase.CreateFolder(current, parts[i]);
                }
                current = next;
            }
        }
    }
}
