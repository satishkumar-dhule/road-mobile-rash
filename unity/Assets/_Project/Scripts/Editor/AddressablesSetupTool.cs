using System;
using System.Collections.Generic;
using SignalTrap.Gameplay.DataDefs;
using UnityEditor;
using UnityEngine;
#if ADDRESSABLES_EDITOR_ENABLED
using System.Reflection;
#endif

namespace SignalTrap.Editor
{
    /// <summary>
    /// Configures Addressables Play Asset Delivery (PAD) groups (<c>install-time</c>,
    /// <c>fast-follow</c>, and <c>on-demand</c>) per <c>docs/UNITY_6_URP_SPEC.md</c> §5.
    /// Guarded with <c>ADDRESSABLES_EDITOR_ENABLED</c> so the project compiles cleanly even
    /// before Addressables packages are imported.
    /// </summary>
    public static class AddressablesSetupTool
    {
        private readonly struct PadGroupSpec
        {
            public readonly string GroupName;
            public readonly string DeliveryMode;
            public readonly string Description;

            public PadGroupSpec(string groupName, string deliveryMode, string description)
            {
                GroupName = groupName;
                DeliveryMode = deliveryMode;
                Description = description;
            }
        }

        private static readonly PadGroupSpec[] BasePadGroups =
        {
            new PadGroupSpec(
                "PAD_InstallTime_Core",
                "install-time",
                "Core shared materials, traffic fleet, hero starter car, and Mumbai Wet Night vertical slice."),
            new PadGroupSpec(
                "PAD_FastFollow_Biomes",
                "fast-follow",
                "Additional hero cars and fast-follow biome corridors downloaded immediately post-install."),
            new PadGroupSpec(
                "PAD_OnDemand_DLC",
                "on-demand",
                "On-demand late-game biome corridors and seasonal livery/car packs.")
        };

        [MenuItem("SignalTrap/Setup Addressables PAD Groups", priority = 130)]
        public static void SetupPadGroups()
        {
#if ADDRESSABLES_EDITOR_ENABLED
            if (!TryConfigureGroupsViaReflection(out string report))
            {
                Debug.LogWarning($"[AddressablesSetupTool] {report}");
                return;
            }

            AssetDatabase.SaveAssets();
            AssetDatabase.Refresh();
            Debug.Log($"[AddressablesSetupTool] {report}");
#else
            Debug.LogWarning(
                "[AddressablesSetupTool] com.unity.addressables is not installed (ADDRESSABLES_EDITOR_ENABLED is not defined). " +
                "Install 'com.unity.addressables' (2.3.1+) and 'com.unity.addressables.android' (1.0.5+) via Package Manager " +
                "to configure install-time, fast-follow, and on-demand Play Asset Delivery groups.");
#endif
        }

#if ADDRESSABLES_EDITOR_ENABLED
        private static bool TryConfigureGroupsViaReflection(out string summary)
        {
            Type defaultObjectType = FindType("UnityEditor.AddressableAssets.AddressableAssetSettingsDefaultObject");
            Type settingsType = FindType("UnityEditor.AddressableAssets.Settings.AddressableAssetSettings");
            Type bundledSchemaType = FindType("UnityEditor.AddressableAssets.Settings.Schemas.BundledAssetGroupSchema");
            Type contentSchemaType = FindType("UnityEditor.AddressableAssets.Settings.Schemas.ContentUpdateGroupSchema");
            Type padSchemaType = FindType("UnityEditor.AddressableAssets.Android.PlayAssetDeliveryAddressableGroupSchema")
                                 ?? FindType("Unity.Addressables.Android.PlayAssetDeliveryAddressableGroupSchema");

            if (defaultObjectType == null || settingsType == null || bundledSchemaType == null || contentSchemaType == null)
            {
                summary = "Addressables Editor types could not be resolved. Ensure com.unity.addressables Editor assembly is compiled.";
                return false;
            }

            MethodInfo getSettingsMethod = defaultObjectType.GetMethod(
                "GetSettings",
                BindingFlags.Public | BindingFlags.Static,
                null,
                new[] { typeof(bool) },
                null);

            object settings = getSettingsMethod != null
                ? getSettingsMethod.Invoke(null, new object[] { true })
                : defaultObjectType.GetProperty("Settings", BindingFlags.Public | BindingFlags.Static)?.GetValue(null);

            if (settings == null)
            {
                summary = "Failed to load or create AddressableAssetSettingsDefaultObject.Settings.";
                return false;
            }

            List<PadGroupSpec> groups = new List<PadGroupSpec>(BasePadGroups);
            AppendBiomeDefGroups(groups);

            int configured = 0;
            foreach (PadGroupSpec spec in groups)
            {
                if (EnsureGroupConfigured(settings, settingsType, bundledSchemaType, contentSchemaType, padSchemaType, spec))
                {
                    configured++;
                }
            }

            EditorUtility.SetDirty((UnityEngine.Object)settings);
            summary = $"Configured {configured} Play Asset Delivery Addressables groups " +
                      $"(PAD Android schema {(padSchemaType != null ? "attached" : "not installed — using Bundled/ContentUpdate schemas")}).";
            return true;
        }

        private static bool EnsureGroupConfigured(
            object settings,
            Type settingsType,
            Type bundledSchemaType,
            Type contentSchemaType,
            Type padSchemaType,
            PadGroupSpec spec)
        {
            MethodInfo findGroupMethod = settingsType.GetMethod("FindGroup", new[] { typeof(string) });
            object group = findGroupMethod?.Invoke(settings, new object[] { spec.GroupName });

            if (group == null)
            {
                MethodInfo createGroupMethod = FindCreateGroupMethod(settingsType);
                if (createGroupMethod != null)
                {
                    group = createGroupMethod.Invoke(
                        settings,
                        new object[] { spec.GroupName, false, false, true, null, new[] { bundledSchemaType, contentSchemaType } });
                }
            }

            if (group == null)
            {
                Debug.LogWarning($"[AddressablesSetupTool] Could not create or find Addressables group '{spec.GroupName}'.");
                return false;
            }

            Type groupType = group.GetType();
            object bundledSchema = GetOrAddSchema(group, groupType, bundledSchemaType);
            object contentSchema = GetOrAddSchema(group, groupType, contentSchemaType);

            if (bundledSchema != null)
            {
                bundledSchemaType.GetProperty("IncludeInBuild")?.SetValue(bundledSchema, true);
            }

            bool isInstallTime = string.Equals(spec.DeliveryMode, "install-time", StringComparison.OrdinalIgnoreCase);
            if (contentSchema != null)
            {
                contentSchemaType.GetProperty("StaticContent")?.SetValue(contentSchema, isInstallTime);
            }

            if (padSchemaType != null)
            {
                object padSchema = GetOrAddSchema(group, groupType, padSchemaType);
                if (padSchema != null)
                {
                    PropertyInfo deliveryProp = padSchemaType.GetProperty("DeliveryMode")
                                                ?? padSchemaType.GetProperty("deliveryMode");
                    if (deliveryProp != null && deliveryProp.PropertyType.IsEnum)
                    {
                        string enumName = spec.DeliveryMode.ToLowerInvariant() switch
                        {
                            "fast-follow" => "FastFollow",
                            "on-demand" => "OnDemand",
                            _ => "InstallTime"
                        };
                        if (Enum.TryParse(deliveryProp.PropertyType, enumName, true, out object parsedEnum))
                        {
                            deliveryProp.SetValue(padSchema, parsedEnum);
                        }
                    }
                    EditorUtility.SetDirty((UnityEngine.Object)padSchema);
                }
            }

            EditorUtility.SetDirty((UnityEngine.Object)group);
            return true;
        }

        private static object GetOrAddSchema(object group, Type groupType, Type schemaType)
        {
            MethodInfo getSchema = groupType.GetMethod("GetSchema", new[] { typeof(Type) });
            object schema = getSchema?.Invoke(group, new object[] { schemaType });
            if (schema == null)
            {
                MethodInfo addSchema = groupType.GetMethod("AddSchema", new[] { typeof(Type), typeof(bool) });
                if (addSchema != null)
                {
                    schema = addSchema.Invoke(group, new object[] { schemaType, false });
                }
                else
                {
                    MethodInfo addSchemaSingle = groupType.GetMethod("AddSchema", new[] { typeof(Type) });
                    schema = addSchemaSingle?.Invoke(group, new object[] { schemaType });
                }
            }
            return schema;
        }

        private static void AppendBiomeDefGroups(List<PadGroupSpec> groups)
        {
            string[] guids = AssetDatabase.FindAssets("t:BiomeDef", new[] { "Assets/_Project/ScriptableObjects/Biomes" });
            HashSet<string> seen = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            foreach (PadGroupSpec existing in groups)
            {
                seen.Add(existing.GroupName);
            }

            foreach (string guid in guids)
            {
                string path = AssetDatabase.GUIDToAssetPath(guid);
                BiomeDef biome = AssetDatabase.LoadAssetAtPath<BiomeDef>(path);
                if (biome == null || string.IsNullOrWhiteSpace(biome.addressableGroup))
                {
                    continue;
                }

                if (seen.Add(biome.addressableGroup))
                {
                    string mode = string.IsNullOrWhiteSpace(biome.padDeliveryMode) ? "install-time" : biome.padDeliveryMode;
                    groups.Add(new PadGroupSpec(biome.addressableGroup, mode, biome.displayName));
                }
            }
        }

        private static MethodInfo FindCreateGroupMethod(Type settingsType)
        {
            foreach (MethodInfo method in settingsType.GetMethods(BindingFlags.Public | BindingFlags.Instance))
            {
                if (!string.Equals(method.Name, "CreateGroup", StringComparison.Ordinal))
                {
                    continue;
                }

                ParameterInfo[] parameters = method.GetParameters();
                if (parameters.Length == 6 &&
                    parameters[0].ParameterType == typeof(string) &&
                    parameters[1].ParameterType == typeof(bool) &&
                    parameters[5].ParameterType == typeof(Type[]))
                {
                    return method;
                }
            }
            return null;
        }

        private static Type FindType(string fullName)
        {
            foreach (Assembly asm in AppDomain.CurrentDomain.GetAssemblies())
            {
                Type t = asm.GetType(fullName, throwOnError: false);
                if (t != null)
                {
                    return t;
                }
            }
            return null;
        }
#endif
    }
}
