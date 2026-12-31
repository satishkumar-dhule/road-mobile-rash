using System;
using System.Collections.Generic;
using System.IO;
using UnityEditor;
using UnityEditor.Build;
using UnityEditor.Build.Reporting;
using UnityEngine;
using UnityEngine.Rendering;

namespace SignalTrap.Editor
{
    /// <summary>
    /// CI and local editor Android build entry points configured for ARM64 IL2CPP,
    /// minSdk 28, Vulkan primary (OpenGLES3 fallback), and ASTC texture compression.
    /// </summary>
    public static class AndroidBuildPipeline
    {
        private const string DefaultDebugApkPath = "Builds/Android/SignalTrap-Debug.apk";
        private const string DefaultEmulatorApkPath = "Builds/Android/SignalTrap-Emulator.apk";
        private const string DefaultReleaseAabPath = "Builds/Android/SignalTrap.aab";

        [MenuItem("SignalTrap/CI/Bootstrap All Assets & Scenes", priority = 190)]
        public static void BootstrapAll()
        {
            Debug.Log("[AndroidBuildPipeline] Running full headless bootstrap (Catalogs -> QualityTiers -> Clearcoat/Kitbash -> PAD -> Scenes)...");
            CatalogJsonImporter.ImportAll();
            QualityTierAssetGenerator.GenerateQualityTiers();
            KitbashPrefabBuilder.BuildAllModularPrefabs();
            AddressablesSetupTool.SetupPadGroups();
            VerticalSliceSceneBuilder.BuildVerticalSliceScenes();
            AssetDatabase.SaveAssets();
            Debug.Log("[AndroidBuildPipeline] Bootstrap complete.");
        }

        [MenuItem("SignalTrap/Build/Android Debug APK", priority = 200)]
        public static void BuildAndroidDebugApk()
        {
            ExecuteBuild(buildAppBundle: false, isDevelopment: true, emulatorCapture: false);
        }

        [MenuItem("SignalTrap/Build/Android Release AAB", priority = 201)]
        public static void BuildAndroidAab()
        {
            ExecuteBuild(buildAppBundle: true, isDevelopment: false, emulatorCapture: false);
        }

        public static void BootstrapAndBuildAndroidDebugApk()
        {
            BootstrapAll();
            ExecuteBuild(buildAppBundle: false, isDevelopment: true, emulatorCapture: false);
        }

        public static void BootstrapAndBuildAndroidAab()
        {
            BootstrapAll();
            ExecuteBuild(buildAppBundle: true, isDevelopment: false, emulatorCapture: false);
        }

        public static void BootstrapAndBuildEmulatorCaptureApk()
        {
            BootstrapAll();
            ExecuteBuild(buildAppBundle: false, isDevelopment: true, emulatorCapture: true);
        }

        private static void ExecuteBuild(bool buildAppBundle, bool isDevelopment, bool emulatorCapture)
        {
            string[] args = Environment.GetCommandLineArgs();
            string defaultOutput = buildAppBundle
                ? DefaultReleaseAabPath
                : (emulatorCapture ? DefaultEmulatorApkPath : DefaultDebugApkPath);
            string outputPath = ResolveOutputPath(args, defaultOutput, buildAppBundle);

            string[] scenes = CollectEnabledScenes();
            if (scenes.Length == 0)
            {
                FailBuild("No enabled scenes found in EditorBuildSettings. Run 'SignalTrap/Build Vertical Slice Scene' first.");
                return;
            }

            ConfigureAndroidPlayerSettings(args, buildAppBundle, emulatorCapture);

            string fullOutputPath = Path.GetFullPath(outputPath);
            string outputDirectory = Path.GetDirectoryName(fullOutputPath);
            if (!string.IsNullOrEmpty(outputDirectory))
            {
                Directory.CreateDirectory(outputDirectory);
            }

            BuildOptions options = isDevelopment
                ? BuildOptions.Development | BuildOptions.AllowDebugging
                : BuildOptions.None;

            BuildPlayerOptions playerOptions = new BuildPlayerOptions
            {
                scenes = scenes,
                locationPathName = fullOutputPath,
                target = BuildTarget.Android,
                targetGroup = BuildTargetGroup.Android,
                options = options
            };

            string archLabel = emulatorCapture ? "x86_64/GLES3" : "ARM64/Vulkan+GLES3";
            Debug.Log(
                $"[AndroidBuildPipeline] Starting Android {(buildAppBundle ? "AAB" : "APK")} build -> {fullOutputPath} " +
                $"({archLabel}, IL2CPP, minSdk 28, ASTC, Development={isDevelopment})");

            BuildReport report = BuildPipeline.BuildPlayer(playerOptions);
            BuildSummary summary = report.summary;

            if (summary.result != BuildResult.Succeeded || summary.totalErrors > 0)
            {
                FailBuild(
                    $"Android build failed with result '{summary.result}', " +
                    $"errors={summary.totalErrors}, warnings={summary.totalWarnings}.");
                return;
            }

            double sizeMb = summary.totalSize / (1024.0 * 1024.0);
            Debug.Log(
                $"[AndroidBuildPipeline] Build succeeded: {fullOutputPath} " +
                $"({sizeMb:F2} MB, duration={summary.totalTime.TotalSeconds:F1}s)");
        }

        private static void ConfigureAndroidPlayerSettings(string[] args, bool buildAppBundle, bool emulatorCapture)
        {
            if (EditorUserBuildSettings.activeBuildTarget != BuildTarget.Android)
            {
                EditorUserBuildSettings.SwitchActiveBuildTarget(BuildTargetGroup.Android, BuildTarget.Android);
            }

            PlayerSettings.colorSpace = ColorSpace.Linear;
            PlayerSettings.SetScriptingBackend(NamedBuildTarget.Android, ScriptingImplementation.IL2CPP);
            PlayerSettings.Android.targetArchitectures = emulatorCapture
                ? AndroidArchitecture.X86_64
                : AndroidArchitecture.ARM64;
            PlayerSettings.Android.minSdkVersion = AndroidSdkVersions.AndroidApiLevel28;
            PlayerSettings.Android.targetSdkVersion = AndroidSdkVersions.AndroidApiLevelAuto;

            PlayerSettings.SetUseDefaultGraphicsAPIs(BuildTarget.Android, false);
            PlayerSettings.SetGraphicsAPIs(
                BuildTarget.Android,
                emulatorCapture
                    ? new[] { GraphicsDeviceType.OpenGLES3 }
                    : new[] { GraphicsDeviceType.Vulkan, GraphicsDeviceType.OpenGLES3 });

            EditorUserBuildSettings.androidBuildSubtarget = MobileTextureSubtarget.ASTC;
            EditorUserBuildSettings.buildAppBundle = buildAppBundle;

            ApplyOptionalVersionCode(args);
            ConfigureKeystoreSigning(args);
        }

        private static void ApplyOptionalVersionCode(string[] args)
        {
            string rawBuildNumber = GetArgOrEnv(args, "-buildNumber", "BUILD_NUMBER")
                                    ?? GetArgOrEnv(args, "-versionCode", "GITHUB_RUN_NUMBER");

            if (!string.IsNullOrWhiteSpace(rawBuildNumber) && int.TryParse(rawBuildNumber, out int versionCode) && versionCode > 0)
            {
                PlayerSettings.Android.bundleVersionCode = versionCode;
            }
        }

        private static void ConfigureKeystoreSigning(string[] args)
        {
            string keystoreName = GetArgOrEnv(args, "-androidKeystoreName", "ANDROID_KEYSTORE_NAME")
                                  ?? GetArgOrEnv(args, "-keystoreName", "KEYSTORE_NAME");
            string keystorePass = GetArgOrEnv(args, "-androidKeystorePass", "ANDROID_KEYSTORE_PASS")
                                  ?? GetArgOrEnv(args, "-keystorePass", "KEYSTORE_PASS");
            string keyaliasName = GetArgOrEnv(args, "-androidKeyaliasName", "ANDROID_KEYALIAS_NAME")
                                  ?? GetArgOrEnv(args, "-keyaliasName", "KEYALIAS_NAME");
            string keyaliasPass = GetArgOrEnv(args, "-androidKeyaliasPass", "ANDROID_KEYALIAS_PASS")
                                  ?? GetArgOrEnv(args, "-keyaliasPass", "KEYALIAS_PASS");
            string keystoreBase64 = Environment.GetEnvironmentVariable("ANDROID_KEYSTORE_BASE64");

            if (string.IsNullOrWhiteSpace(keystoreName) && !string.IsNullOrWhiteSpace(keystoreBase64))
            {
                string tempKeystore = Path.Combine(Path.GetTempPath(), "signaltrap-ci-release.keystore");
                byte[] decoded = Convert.FromBase64String(keystoreBase64.Trim());
                File.WriteAllBytes(tempKeystore, decoded);
                keystoreName = tempKeystore;
            }
            else if (!string.IsNullOrWhiteSpace(keystoreName) && !File.Exists(keystoreName) && !string.IsNullOrWhiteSpace(keystoreBase64))
            {
                string dir = Path.GetDirectoryName(keystoreName);
                if (!string.IsNullOrEmpty(dir))
                {
                    Directory.CreateDirectory(dir);
                }
                byte[] decoded = Convert.FromBase64String(keystoreBase64.Trim());
                File.WriteAllBytes(keystoreName, decoded);
            }

            if (!string.IsNullOrWhiteSpace(keystoreName) &&
                !string.IsNullOrWhiteSpace(keystorePass) &&
                !string.IsNullOrWhiteSpace(keyaliasName) &&
                !string.IsNullOrWhiteSpace(keyaliasPass))
            {
                PlayerSettings.Android.useCustomKeystore = true;
                PlayerSettings.Android.keystoreName = keystoreName;
                PlayerSettings.Android.keystorePass = keystorePass;
                PlayerSettings.Android.keyaliasName = keyaliasName;
                PlayerSettings.Android.keyaliasPass = keyaliasPass;
                Debug.Log($"[AndroidBuildPipeline] Using custom Android keystore '{keystoreName}' (alias '{keyaliasName}').");
            }
            else
            {
                PlayerSettings.Android.useCustomKeystore = false;
                Debug.Log("[AndroidBuildPipeline] Custom keystore env vars/args not fully provided; using debug signing.");
            }
        }

        private static string ResolveOutputPath(string[] args, string defaultPath, bool buildAppBundle)
        {
            string explicitPath = GetArgOrEnv(args, "-customBuildPath", "CUSTOM_BUILD_PATH")
                                  ?? GetArgOrEnv(args, "-buildPath", "BUILD_PATH")
                                  ?? GetArgOrEnv(args, "-outputPath", "OUTPUT_PATH");

            if (string.IsNullOrWhiteSpace(explicitPath))
            {
                return defaultPath;
            }

            string ext = buildAppBundle ? ".aab" : ".apk";
            if (!explicitPath.EndsWith(".apk", StringComparison.OrdinalIgnoreCase) &&
                !explicitPath.EndsWith(".aab", StringComparison.OrdinalIgnoreCase))
            {
                return Path.Combine(explicitPath, $"SignalTrap{ext}");
            }

            return explicitPath;
        }

        private static string[] CollectEnabledScenes()
        {
            List<string> enabled = new List<string>();
            foreach (EditorBuildSettingsScene scene in EditorBuildSettings.scenes)
            {
                if (scene != null && scene.enabled && !string.IsNullOrWhiteSpace(scene.path))
                {
                    enabled.Add(scene.path);
                }
            }
            return enabled.ToArray();
        }

        private static string GetArgOrEnv(string[] args, string argFlag, string envVar)
        {
            if (args != null && !string.IsNullOrEmpty(argFlag))
            {
                for (int i = 0; i < args.Length - 1; i++)
                {
                    if (string.Equals(args[i], argFlag, StringComparison.OrdinalIgnoreCase))
                    {
                        string val = args[i + 1];
                        if (!string.IsNullOrWhiteSpace(val) && !val.StartsWith("-", StringComparison.Ordinal))
                        {
                            return val;
                        }
                    }
                }
            }

            if (!string.IsNullOrEmpty(envVar))
            {
                string envValue = Environment.GetEnvironmentVariable(envVar);
                if (!string.IsNullOrWhiteSpace(envValue))
                {
                    return envValue;
                }
            }

            return null;
        }

        private static void FailBuild(string message)
        {
            Debug.LogError($"[AndroidBuildPipeline] {message}");
            if (Application.isBatchMode)
            {
                EditorApplication.Exit(1);
            }
            else
            {
                throw new BuildFailedException(message);
            }
        }
    }
}
