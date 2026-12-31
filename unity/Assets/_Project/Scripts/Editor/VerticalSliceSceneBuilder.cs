using System.Collections.Generic;
using SignalTrap.Audio;
using SignalTrap.Gameplay;
using SignalTrap.Rendering;
using SignalTrap.UI;
using UnityEditor;
using UnityEditor.SceneManagement;
using UnityEngine;
using UnityEngine.Rendering;
using UnityEngine.SceneManagement;
using UnityEngine.UIElements;
#if URP_ENABLED
using UnityEngine.Rendering.Universal;
#endif

namespace SignalTrap.Editor
{
    /// <summary>
    /// Scaffolds the 3 vertical slice scenes (<c>Boot.unity</c>, <c>GarageShowroom.unity</c>,
    /// and <c>Biome_MumbaiWetNight.unity</c>) under <c>Assets/_Project/Scenes/</c> and
    /// registers them in <see cref="EditorBuildSettings.scenes"/>.
    /// </summary>
    public static class VerticalSliceSceneBuilder
    {
        private const string ScenesFolder = "Assets/_Project/Scenes";
        private const string BootScenePath = ScenesFolder + "/Boot.unity";
        private const string GarageScenePath = ScenesFolder + "/GarageShowroom.unity";
        private const string MumbaiScenePath = ScenesFolder + "/Biome_MumbaiWetNight.unity";

        private const string MainMenuUxmlPath = "Assets/_Project/UI/MainMenu.uxml";
        private const string GarageUxmlPath = "Assets/_Project/UI/GarageShowroom.uxml";
        private const string RaceHudUxmlPath = "Assets/_Project/UI/RaceHud.uxml";
        private const string DashClusterUxmlPath = "Assets/_Project/UI/DashCluster.uxml";

        [MenuItem("SignalTrap/Build Vertical Slice Scene", priority = 120)]
        public static void BuildVerticalSliceScenes()
        {
            EnsureFolder(ScenesFolder);

            BuildBootScene();
            BuildGarageShowroomScene();
            BuildMumbaiWetNightScene();
            RegisterBuildSettingsScenes();

            AssetDatabase.SaveAssets();
            AssetDatabase.Refresh();

            Debug.Log("[VerticalSliceSceneBuilder] Scaffolded Boot.unity, GarageShowroom.unity, and Biome_MumbaiWetNight.unity and updated EditorBuildSettings.scenes.");
        }

        private static void BuildBootScene()
        {
            Scene scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);

            GameObject cameraGo = new GameObject("Main Camera");
            cameraGo.tag = "MainCamera";
            Camera cam = cameraGo.AddComponent<Camera>();
            cam.clearFlags = CameraClearFlags.SolidColor;
            cam.backgroundColor = new Color(0.03f, 0.05f, 0.09f, 1f);
            cameraGo.AddComponent<AudioListener>();
#if URP_ENABLED
            cameraGo.AddComponent<UniversalAdditionalCameraData>();
#endif

            GameObject gameFlowGo = new GameObject("GameFlow");
            gameFlowGo.AddComponent<GameFlowController>();

            GameObject renderingGo = new GameObject("GraphicsTierManager");
            renderingGo.AddComponent<GraphicsTierManager>();
            renderingGo.AddComponent<ShaderWarmupRunner>();

            GameObject audioGo = new GameObject("AudioSystem");
            audioGo.AddComponent<ProceduralFallbackAudio>();
            audioGo.AddComponent<FmodVehicleAudio>();
            audioGo.AddComponent<FmodAmbienceBridge>();

            GameObject mainMenuUi = CreateUiObject<MainMenuController>("MainMenuUI", MainMenuUxmlPath);
            mainMenuUi.AddComponent<MenuFlowBridge>();

            EditorSceneManager.SaveScene(scene, BootScenePath);
        }

        private static void BuildGarageShowroomScene()
        {
            Scene scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);

            GameObject cameraGo = new GameObject("ShowroomCamera");
            cameraGo.tag = "MainCamera";
            cameraGo.transform.position = new Vector3(3.6f, 1.45f, -4.4f);
            cameraGo.transform.LookAt(new Vector3(0f, 0.65f, 0f));
            cameraGo.AddComponent<Camera>();
            cameraGo.AddComponent<AudioListener>();
#if URP_ENABLED
            cameraGo.AddComponent<UniversalAdditionalCameraData>();
#endif

            GameObject keyLightGo = new GameObject("ShowroomKeyLight");
            keyLightGo.transform.rotation = Quaternion.Euler(32f, -42f, 0f);
            Light keyLight = keyLightGo.AddComponent<Light>();
            keyLight.type = LightType.Directional;
            keyLight.intensity = 1.6f;
            keyLight.color = new Color(1.0f, 0.94f, 0.86f, 1f);
            keyLight.shadows = LightShadows.Soft;

#if URP_ENABLED
            GameObject volumeGo = new GameObject("ShowroomVolume");
            Volume volume = volumeGo.AddComponent<Volume>();
            volume.isGlobal = true;
#endif

            GameObject probeGo = new GameObject("ShowroomReflectionProbe");
            probeGo.transform.position = new Vector3(0f, 1.5f, 0f);
            ReflectionProbe probe = probeGo.AddComponent<ReflectionProbe>();
            ClearcoatMaterialBuilder.ConfigureMobileReflectionProbe(probe, isBaked: false, new Vector3(24f, 12f, 24f), boxProjection: true);

            GameObject renderingGo = new GameObject("GraphicsTierManager");
            renderingGo.AddComponent<GraphicsTierManager>();

            GameObject turntableGo = new GameObject("GarageTurntable");
            turntableGo.AddComponent<GarageTurntableController>();

            GameObject showroomVehicleGo = new GameObject("ShowroomVehicle");
            showroomVehicleGo.transform.SetParent(turntableGo.transform, false);
            showroomVehicleGo.AddComponent<VehicleController>();

            GameObject garageUi = CreateUiObject<GarageShowroomController>("GarageShowroomUI", GarageUxmlPath);
            garageUi.AddComponent<MenuFlowBridge>();

            EditorSceneManager.SaveScene(scene, GarageScenePath);
        }

        private static void BuildMumbaiWetNightScene()
        {
            Scene scene = EditorSceneManager.NewScene(NewSceneSetup.EmptyScene, NewSceneMode.Single);

            GameObject sunGo = new GameObject("Directional Sun");
            sunGo.transform.rotation = Quaternion.Euler(4.5f, 248f, 0f);
            Light sun = sunGo.AddComponent<Light>();
            sun.type = LightType.Directional;
            sun.intensity = 0.45f;
            sun.color = new Color(1.0f, 0.729f, 0.451f, 1f);
            sun.shadows = LightShadows.Soft;

#if URP_ENABLED
            GameObject volumeGo = new GameObject("Global Volume");
            Volume volume = volumeGo.AddComponent<Volume>();
            volume.isGlobal = true;
#endif

            GameObject probeGo = new GameObject("EnvironmentReflectionProbe");
            probeGo.transform.position = new Vector3(0f, 3f, 0f);
            ReflectionProbe probe = probeGo.AddComponent<ReflectionProbe>();
            ClearcoatMaterialBuilder.ConfigureMobileReflectionProbe(probe, isBaked: true, new Vector3(60f, 25f, 200f), boxProjection: true);

            GameObject roadSplineGo = new GameObject("RoadSplineRoot");
            roadSplineGo.AddComponent<RoadSplineGenerator>();

            GameObject sessionGo = new GameObject("RaceSession");
            sessionGo.AddComponent<RaceSessionController>();
            sessionGo.AddComponent<GraphicsTierManager>();
            sessionGo.AddComponent<WeatherController>();

            GameObject playerGo = new GameObject("PlayerVehicle");
            playerGo.AddComponent<VehicleController>();
            playerGo.AddComponent<PlayerInputController>();
            playerGo.AddComponent<ProceduralFallbackAudio>();
            playerGo.AddComponent<FmodVehicleAudio>();

            GameObject cameraRigGo = new GameObject("LiveViewCameraRig");
            cameraRigGo.AddComponent<LiveViewCameraRig>();
            cameraRigGo.AddComponent<PlanarReflectionController>();
            cameraRigGo.AddComponent<MirrorRenderTargetController>();

            GameObject mainCamGo = new GameObject("Main Camera");
            mainCamGo.transform.SetParent(cameraRigGo.transform, false);
            mainCamGo.transform.localPosition = new Vector3(0f, 1.35f, -3.8f);
            mainCamGo.tag = "MainCamera";
            mainCamGo.AddComponent<Camera>();
            mainCamGo.AddComponent<AudioListener>();
#if URP_ENABLED
            mainCamGo.AddComponent<UniversalAdditionalCameraData>();
#endif

            GameObject trafficPoolGo = new GameObject("TrafficPool");
            trafficPoolGo.AddComponent<TrafficViewPool>();

            GameObject policePoolGo = new GameObject("PolicePool");
            policePoolGo.AddComponent<PoliceViewPool>();

            GameObject ambienceGo = new GameObject("AmbienceAudio");
            ambienceGo.AddComponent<FmodAmbienceBridge>();

            GameObject raceHudUi = CreateUiObject<RaceHudController>("RaceHudUI", RaceHudUxmlPath);
            CreateUiObject<DashClusterController>("DashClusterUI", DashClusterUxmlPath);
            raceHudUi.AddComponent<RaceUiBridge>();

            EditorSceneManager.SaveScene(scene, MumbaiScenePath);
        }

        private static GameObject CreateUiObject<TController>(string objectName, string uxmlPath)
            where TController : MonoBehaviour
        {
            GameObject go = new GameObject(objectName);
            UIDocument doc = go.AddComponent<UIDocument>();

            VisualTreeAsset uxml = AssetDatabase.LoadAssetAtPath<VisualTreeAsset>(uxmlPath);
            if (uxml != null)
            {
                doc.visualTreeAsset = uxml;
            }
            else
            {
                Debug.LogWarning($"[VerticalSliceSceneBuilder] UXML asset not found at '{uxmlPath}'.");
            }

            if (go.GetComponent<TController>() == null)
            {
                go.AddComponent<TController>();
            }

            return go;
        }

        private static void RegisterBuildSettingsScenes()
        {
            List<EditorBuildSettingsScene> scenes = new List<EditorBuildSettingsScene>
            {
                new EditorBuildSettingsScene(BootScenePath, true),
                new EditorBuildSettingsScene(GarageScenePath, true),
                new EditorBuildSettingsScene(MumbaiScenePath, true)
            };

            EditorBuildSettings.scenes = scenes.ToArray();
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
