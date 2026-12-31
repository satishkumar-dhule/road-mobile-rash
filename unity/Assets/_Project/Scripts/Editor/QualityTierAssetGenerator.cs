using SignalTrap.Core;
using SignalTrap.Rendering;
using UnityEditor;
using UnityEngine;

namespace SignalTrap.Editor
{
    /// <summary>
    /// Generates <c>Low.asset</c>, <c>Balanced.asset</c>, and <c>UltraLive.asset</c>
    /// under <c>Assets/_Project/ScriptableObjects/QualityTiers/</c> using
    /// <see cref="QualityTierDef.PopulateDefaults"/>.
    /// </summary>
    public static class QualityTierAssetGenerator
    {
        private const string OutputFolder = "Assets/_Project/ScriptableObjects/QualityTiers";

        [MenuItem("SignalTrap/Generate Quality Tiers", priority = 110)]
        public static void GenerateQualityTiers()
        {
            EnsureFolder(OutputFolder);

            CreateOrUpdateTierAsset(QualityTier.Low, $"{OutputFolder}/Low.asset");
            CreateOrUpdateTierAsset(QualityTier.Balanced, $"{OutputFolder}/Balanced.asset");
            CreateOrUpdateTierAsset(QualityTier.UltraLive, $"{OutputFolder}/UltraLive.asset");

            AssetDatabase.SaveAssets();
            AssetDatabase.Refresh();

            Debug.Log($"[QualityTierAssetGenerator] Generated Low, Balanced, and UltraLive assets in {OutputFolder}.");
        }

        private static void CreateOrUpdateTierAsset(QualityTier tier, string assetPath)
        {
            QualityTierDef def = AssetDatabase.LoadAssetAtPath<QualityTierDef>(assetPath);
            if (def == null)
            {
                def = ScriptableObject.CreateInstance<QualityTierDef>();
                AssetDatabase.CreateAsset(def, assetPath);
            }

            QualityTierDef.PopulateDefaults(def, tier);
            EditorUtility.SetDirty(def);
        }

        private static void EnsureFolder(string assetFolderPath)
        {
            if (AssetDatabase.IsValidFolder(assetFolderPath))
            {
                return;
            }

            string normalized = assetFolderPath.Replace('\\', '/').TrimEnd('/');
            int slash = normalized.LastIndexOf('/');
            if (slash <= 0)
            {
                return;
            }

            string parent = normalized.Substring(0, slash);
            string child = normalized.Substring(slash + 1);
            EnsureFolder(parent);
            if (!AssetDatabase.IsValidFolder(normalized))
            {
                AssetDatabase.CreateFolder(parent, child);
            }
        }
    }
}
