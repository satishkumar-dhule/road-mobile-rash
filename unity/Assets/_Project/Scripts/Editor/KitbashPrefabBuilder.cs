using UnityEditor;
using UnityEngine;

namespace SignalTrap.Editor
{
    /// <summary>
    /// Slice 1 (Stage 1) deep module: generates modular kitbashed base prefabs and Prefab Variants
    /// (hero/traffic vehicles, police interceptor, hotel facades, palm trees, streetlamps) with
    /// mobile-tuned <see cref="LODGroup"/> transitions, socket anchors, GPU-instanced shared materials,
    /// and <see cref="StaticEditorFlags"/> on static environment props.
    /// Ready to swap in licensed CAD/FBX meshes (<c>EXT-01</c>) without breaking scripts or sockets.
    /// </summary>
    public static class KitbashPrefabBuilder
    {
        private const string HeroDir = "Assets/_Project/Prefabs/HeroCars";
        private const string TrafficDir = "Assets/_Project/Prefabs/Traffic";
        private const string PoliceDir = "Assets/_Project/Prefabs/Police";
        private const string EnvDir = "Assets/_Project/Prefabs/Environment";

        private const StaticEditorFlags EnvStaticFlags =
            StaticEditorFlags.BatchingStatic |
            StaticEditorFlags.OccluderStatic |
            StaticEditorFlags.OccludeeStatic;

        [MenuItem("SignalTrap/Kitbash/Build Modular Prefab Variants", priority = 160)]
        public static void BuildAllModularPrefabs()
        {
            ClearcoatMaterialBuilder.BuildClearcoatPresets();

            EnsureFolder(HeroDir);
            EnsureFolder(TrafficDir);
            EnsureFolder(PoliceDir);
            EnsureFolder(EnvDir);

            Material heroPaint = LoadMat(ClearcoatMaterialBuilder.HeroPaintCustomPath);
            Material crimsonPaint = LoadMat(ClearcoatMaterialBuilder.PaintCrimsonPath);
            Material silverPaint = LoadMat(ClearcoatMaterialBuilder.PaintCoastalSilverPath);
            Material cobaltPaint = LoadMat(ClearcoatMaterialBuilder.PaintMidnightCobaltPath);
            Material trafficMat = LoadMat(ClearcoatMaterialBuilder.TrafficSharedPath);
            Material policeMat = LoadMat(ClearcoatMaterialBuilder.PoliceLiveryPath);
            Material glassMat = LoadMat(ClearcoatMaterialBuilder.GlassTintedPath);
            Material tireMat = LoadMat(ClearcoatMaterialBuilder.RubberTirePath);
            Material chromeMat = LoadMat(ClearcoatMaterialBuilder.ChromeTrimPath);
            Material headlightMat = LoadMat(ClearcoatMaterialBuilder.HeadlightEmissivePath);
            Material taillightMat = LoadMat(ClearcoatMaterialBuilder.TaillightEmissivePath);
            Material strobeMat = LoadMat(ClearcoatMaterialBuilder.StrobeBarPath);
            Material concreteMat = LoadMat(ClearcoatMaterialBuilder.EnvConcretePath);
            Material facadeGlassMat = LoadMat(ClearcoatMaterialBuilder.EnvFacadeGlassPath);
            Material trunkMat = LoadMat(ClearcoatMaterialBuilder.EnvPalmTrunkPath);
            Material foliageMat = LoadMat(ClearcoatMaterialBuilder.EnvPalmFoliagePath);
            Material poleMat = LoadMat(ClearcoatMaterialBuilder.EnvMetalPolePath);
            Material sodiumMat = LoadMat(ClearcoatMaterialBuilder.EnvSodiumLampPath);

            // Hero base + Prefab Variants (paint/scale/wing overrides without duplicating geometry).
            GameObject heroBaseAsset = BuildVehicleBasePrefab(
                HeroDir + "/HeroCar_Base.prefab", "HeroCar_Base",
                new Vector3(1.94f, 0.56f, 4.46f), heroPaint, glassMat, tireMat, chromeMat,
                headlightMat, taillightMat, includeCockpitSockets: true, includeStrobe: false, strobeMat: null);

            SaveVehicleVariant(heroBaseAsset, HeroDir + "/HeroCar_StreetCoupe.prefab", "HeroCar_StreetCoupe", crimsonPaint, new Vector3(1.0f, 0.96f, 0.97f), addWing: true);
            SaveVehicleVariant(heroBaseAsset, HeroDir + "/HeroCar_ApexSedan.prefab", "HeroCar_ApexSedan", silverPaint, new Vector3(1.0f, 1.0f, 1.03f), addWing: false);
            SaveVehicleVariant(heroBaseAsset, HeroDir + "/HeroCar_Interceptor.prefab", "HeroCar_Interceptor", cobaltPaint, new Vector3(1.02f, 1.02f, 1.05f), addWing: true);

            // Traffic base + Prefab Variants.
            GameObject trafficBaseAsset = BuildVehicleBasePrefab(
                TrafficDir + "/Traffic_Base.prefab", "Traffic_Base",
                new Vector3(1.86f, 0.58f, 4.30f), trafficMat, glassMat, tireMat, chromeMat,
                headlightMat, taillightMat, includeCockpitSockets: false, includeStrobe: false, strobeMat: null);

            SaveVehicleVariant(trafficBaseAsset, TrafficDir + "/Traffic_Sedan.prefab", "Traffic_Sedan", trafficMat, Vector3.one, addWing: false);
            SaveVehicleVariant(trafficBaseAsset, TrafficDir + "/Traffic_Taxi.prefab", "Traffic_Taxi", trafficMat, new Vector3(1.0f, 1.04f, 0.99f), addWing: false);
            SaveVehicleVariant(trafficBaseAsset, TrafficDir + "/Traffic_Van.prefab", "Traffic_Van", trafficMat, new Vector3(1.08f, 1.42f, 1.12f), addWing: false);
            SaveVehicleVariant(trafficBaseAsset, TrafficDir + "/Traffic_SUV.prefab", "Traffic_SUV", trafficMat, new Vector3(1.06f, 1.24f, 1.04f), addWing: false);

            // Police interceptor prefab with StrobeBar socket.
            BuildVehicleBasePrefab(
                PoliceDir + "/Police_Interceptor.prefab", "Police_Interceptor",
                new Vector3(1.96f, 0.60f, 4.62f), policeMat, glassMat, tireMat, chromeMat,
                headlightMat, taillightMat, includeCockpitSockets: false, includeStrobe: true, strobeMat: strobeMat);

            // Environment Static + LODGroup Prefabs & Variants.
            GameObject hotelBaseAsset = BuildHotelFacadePrefab(
                EnvDir + "/HotelFacade_Base.prefab", "HotelFacade_Base", concreteMat, facadeGlassMat, sodiumMat, floors: 6);
            SaveScaledEnvVariant(hotelBaseAsset, EnvDir + "/HotelFacade_CoastalTower.prefab", "HotelFacade_CoastalTower", new Vector3(1.15f, 1.45f, 1.10f));

            BuildPalmTreePrefab(EnvDir + "/PalmTree_Base.prefab", "PalmTree_Base", trunkMat, foliageMat);
            BuildStreetlampPrefab(EnvDir + "/Streetlamp_Base.prefab", "Streetlamp_Base", poleMat, sodiumMat);

            AssetDatabase.SaveAssets();
            Debug.Log("[KitbashPrefabBuilder] Modular Prefab Variants with LODGroups & Static flags generated under Assets/_Project/Prefabs/.");
        }

        private static GameObject BuildVehicleBasePrefab(
            string assetPath,
            string name,
            Vector3 bodyScale,
            Material bodyMat,
            Material glassMat,
            Material tireMat,
            Material chromeMat,
            Material headlightMat,
            Material taillightMat,
            bool includeCockpitSockets,
            bool includeStrobe,
            Material strobeMat)
        {
            GameObject root = new GameObject(name);
            GameObject lod0 = new GameObject("LOD0");
            GameObject lod1 = new GameObject("LOD1");
            GameObject lod2 = new GameObject("LOD2");
            lod0.transform.SetParent(root.transform, false);
            lod1.transform.SetParent(root.transform, false);
            lod2.transform.SetParent(root.transform, false);

            // LOD0: modular chassis, hood, cabin, bumpers, trim, lenses, 4 wheels.
            GameObject chassis = CreatePart(lod0.transform, "ChassisBody", PrimitiveType.Cube, new Vector3(0f, 0.56f, 0f), bodyScale, bodyMat);
            chassis.tag = "Untagged";
            CreatePart(lod0.transform, "HoodDeck", PrimitiveType.Cube, new Vector3(0f, 0.80f, bodyScale.z * 0.24f), new Vector3(bodyScale.x * 0.92f, 0.14f, bodyScale.z * 0.36f), bodyMat);
            CreatePart(lod0.transform, "CabinGreenhouse", PrimitiveType.Cube, new Vector3(0f, 1.08f, -bodyScale.z * 0.06f), new Vector3(bodyScale.x * 0.80f, 0.48f, bodyScale.z * 0.48f), glassMat);
            CreatePart(lod0.transform, "FrontBumper", PrimitiveType.Cube, new Vector3(0f, 0.36f, bodyScale.z * 0.49f), new Vector3(bodyScale.x * 0.98f, 0.22f, 0.22f), chromeMat);
            CreatePart(lod0.transform, "RearBumper", PrimitiveType.Cube, new Vector3(0f, 0.38f, -bodyScale.z * 0.49f), new Vector3(bodyScale.x * 0.98f, 0.24f, 0.22f), chromeMat);
            CreatePart(lod0.transform, "Headlight_L", PrimitiveType.Cube, new Vector3(-bodyScale.x * 0.34f, 0.64f, bodyScale.z * 0.50f), new Vector3(0.38f, 0.14f, 0.08f), headlightMat);
            CreatePart(lod0.transform, "Headlight_R", PrimitiveType.Cube, new Vector3(bodyScale.x * 0.34f, 0.64f, bodyScale.z * 0.50f), new Vector3(0.38f, 0.14f, 0.08f), headlightMat);
            CreatePart(lod0.transform, "Taillight_L", PrimitiveType.Cube, new Vector3(-bodyScale.x * 0.34f, 0.68f, -bodyScale.z * 0.50f), new Vector3(0.42f, 0.14f, 0.08f), taillightMat);
            CreatePart(lod0.transform, "Taillight_R", PrimitiveType.Cube, new Vector3(bodyScale.x * 0.34f, 0.68f, -bodyScale.z * 0.50f), new Vector3(0.42f, 0.14f, 0.08f), taillightMat);

            float wx = bodyScale.x * 0.46f;
            float wz = bodyScale.z * 0.31f;
            CreateWheelHub(lod0.transform, "Wheel_FL", new Vector3(-wx, 0.34f, wz), tireMat, chromeMat);
            CreateWheelHub(lod0.transform, "Wheel_FR", new Vector3(wx, 0.34f, wz), tireMat, chromeMat);
            CreateWheelHub(lod0.transform, "Wheel_RL", new Vector3(-wx, 0.34f, -wz), tireMat, chromeMat);
            CreateWheelHub(lod0.transform, "Wheel_RR", new Vector3(wx, 0.34f, -wz), tireMat, chromeMat);

            if (includeStrobe && strobeMat != null)
            {
                GameObject strobe = CreatePart(lod0.transform, "StrobeBar", PrimitiveType.Cube, new Vector3(0f, 1.38f, -bodyScale.z * 0.04f), new Vector3(1.18f, 0.14f, 0.28f), strobeMat);
                strobe.name = "StrobeBar";
            }

            // LOD1: combined body + cabin + simplified axles.
            CreatePart(lod1.transform, "LOD1_Body", PrimitiveType.Cube, new Vector3(0f, 0.60f, 0f), new Vector3(bodyScale.x, 0.64f, bodyScale.z), bodyMat);
            CreatePart(lod1.transform, "LOD1_Cabin", PrimitiveType.Cube, new Vector3(0f, 1.08f, -bodyScale.z * 0.06f), new Vector3(bodyScale.x * 0.78f, 0.44f, bodyScale.z * 0.46f), glassMat);

            // LOD2: single ultra-low silhouette proxy.
            CreatePart(lod2.transform, "LOD2_Proxy", PrimitiveType.Cube, new Vector3(0f, 0.72f, 0f), new Vector3(bodyScale.x * 0.96f, 1.08f, bodyScale.z * 0.96f), bodyMat);

            // Sockets preserved across Variants & FBX swaps.
            CreateSocket(root.transform, "Exhaust_L", new Vector3(-0.42f, 0.30f, -bodyScale.z * 0.52f));
            CreateSocket(root.transform, "Exhaust_R", new Vector3(0.42f, 0.30f, -bodyScale.z * 0.52f));
            if (includeCockpitSockets)
            {
                CreateSocket(root.transform, "DriverEye", new Vector3(-0.36f, 1.12f, 0.18f));
                CreateSocket(root.transform, "Mirror_L", new Vector3(-bodyScale.x * 0.56f, 0.98f, 0.62f));
                CreateSocket(root.transform, "Mirror_R", new Vector3(bodyScale.x * 0.56f, 0.98f, 0.62f));
                CreateSocket(root.transform, "Mirror_Rear", new Vector3(0f, 1.24f, 0.52f));
            }

            AttachLodGroup(root, lod0, lod1, lod2, lod0MinHeight: 0.45f, lod1MinHeight: 0.18f, cullHeight: 0.03f);

            GameObject saved = PrefabUtility.SaveAsPrefabAsset(root, assetPath);
            Object.DestroyImmediate(root);
            return saved;
        }

        private static void SaveVehicleVariant(
            GameObject baseAsset,
            string variantPath,
            string variantName,
            Material paintOverride,
            Vector3 bodyScaleMult,
            bool addWing)
        {
            GameObject instance = (GameObject)PrefabUtility.InstantiatePrefab(baseAsset);
            instance.name = variantName;
            Transform lod0 = instance.transform.Find("LOD0");
            if (lod0 != null)
            {
                lod0.localScale = bodyScaleMult;
                if (paintOverride != null)
                {
                    AssignPaint(lod0.Find("ChassisBody"), paintOverride);
                    AssignPaint(lod0.Find("HoodDeck"), paintOverride);
                }
                if (addWing)
                {
                    CreatePart(lod0, "AeroWing", PrimitiveType.Cube, new Vector3(0f, 1.06f, -2.02f), new Vector3(1.66f, 0.07f, 0.34f), paintOverride);
                }
            }
            PrefabUtility.SaveAsPrefabAsset(instance, variantPath);
            Object.DestroyImmediate(instance);
        }

        private static GameObject BuildHotelFacadePrefab(
            string assetPath,
            string name,
            Material concreteMat,
            Material facadeGlassMat,
            Material sodiumMat,
            int floors)
        {
            GameObject root = new GameObject(name);
            GameObject lod0 = new GameObject("LOD0");
            GameObject lod1 = new GameObject("LOD1");
            GameObject lod2 = new GameObject("LOD2");
            lod0.transform.SetParent(root.transform, false);
            lod1.transform.SetParent(root.transform, false);
            lod2.transform.SetParent(root.transform, false);

            float floorH = 3.4f;
            float totalH = floors * floorH;
            CreatePart(lod0.transform, "Podium", PrimitiveType.Cube, new Vector3(0f, 2.2f, 0f), new Vector3(18f, 4.4f, 12f), concreteMat);
            for (int f = 1; f < floors; f++)
            {
                float y = f * floorH + 2.6f;
                CreatePart(lod0.transform, $"FloorSlab_{f}", PrimitiveType.Cube, new Vector3(0f, y, 0f), new Vector3(16.6f, 0.45f, 10.6f), concreteMat);
                CreatePart(lod0.transform, $"WindowBand_{f}", PrimitiveType.Cube, new Vector3(0f, y - 1.55f, 0f), new Vector3(15.8f, 2.6f, 9.8f), facadeGlassMat);
            }
            CreatePart(lod0.transform, "RooftopNeonCrown", PrimitiveType.Cube, new Vector3(0f, totalH + 1.4f, -5.0f), new Vector3(16.8f, 0.6f, 0.5f), sodiumMat);

            CreatePart(lod1.transform, "LOD1_Tower", PrimitiveType.Cube, new Vector3(0f, totalH * 0.5f, 0f), new Vector3(16.8f, totalH, 10.8f), facadeGlassMat);
            CreatePart(lod2.transform, "LOD2_Block", PrimitiveType.Cube, new Vector3(0f, totalH * 0.5f, 0f), new Vector3(16.8f, totalH, 10.8f), concreteMat);

            GameObjectUtility.SetStaticEditorFlags(root, EnvStaticFlags);
            SetStaticRecursive(root.transform, EnvStaticFlags);
            AttachLodGroup(root, lod0, lod1, lod2, lod0MinHeight: 0.38f, lod1MinHeight: 0.14f, cullHeight: 0.02f);

            GameObject saved = PrefabUtility.SaveAsPrefabAsset(root, assetPath);
            Object.DestroyImmediate(root);
            return saved;
        }

        private static void SaveScaledEnvVariant(GameObject baseAsset, string variantPath, string variantName, Vector3 scale)
        {
            GameObject instance = (GameObject)PrefabUtility.InstantiatePrefab(baseAsset);
            instance.name = variantName;
            instance.transform.localScale = scale;
            SetStaticRecursive(instance.transform, EnvStaticFlags);
            PrefabUtility.SaveAsPrefabAsset(instance, variantPath);
            Object.DestroyImmediate(instance);
        }

        private static void BuildPalmTreePrefab(string assetPath, string name, Material trunkMat, Material foliageMat)
        {
            GameObject root = new GameObject(name);
            GameObject lod0 = new GameObject("LOD0");
            GameObject lod1 = new GameObject("LOD1");
            GameObject lod2 = new GameObject("LOD2");
            lod0.transform.SetParent(root.transform, false);
            lod1.transform.SetParent(root.transform, false);
            lod2.transform.SetParent(root.transform, false);

            CreatePart(lod0.transform, "TrunkLower", PrimitiveType.Cylinder, new Vector3(0f, 2.2f, 0f), new Vector3(0.46f, 2.2f, 0.46f), trunkMat);
            CreatePart(lod0.transform, "TrunkUpper", PrimitiveType.Cylinder, new Vector3(0.28f, 5.4f, 0.0f), new Vector3(0.32f, 2.0f, 0.32f), trunkMat).transform.localRotation = Quaternion.Euler(0f, 0f, -10f);
            for (int i = 0; i < 6; i++)
            {
                GameObject frond = CreatePart(lod0.transform, $"Frond_{i}", PrimitiveType.Cube, new Vector3(0.55f, 7.1f, 0f), new Vector3(3.4f, 0.14f, 0.72f), foliageMat);
                frond.transform.localRotation = Quaternion.Euler(14f, i * 60f, 18f);
            }

            CreatePart(lod1.transform, "LOD1_Trunk", PrimitiveType.Cylinder, new Vector3(0f, 3.6f, 0f), new Vector3(0.42f, 3.6f, 0.42f), trunkMat);
            CreatePart(lod1.transform, "LOD1_Canopy", PrimitiveType.Sphere, new Vector3(0.25f, 7.2f, 0f), new Vector3(4.2f, 1.5f, 4.2f), foliageMat);

            CreatePart(lod2.transform, "LOD2_Proxy", PrimitiveType.Cube, new Vector3(0f, 4.0f, 0f), new Vector3(2.2f, 7.8f, 2.2f), foliageMat);

            SetStaticRecursive(root.transform, EnvStaticFlags);
            AttachLodGroup(root, lod0, lod1, lod2, lod0MinHeight: 0.38f, lod1MinHeight: 0.14f, cullHeight: 0.02f);

            PrefabUtility.SaveAsPrefabAsset(root, assetPath);
            Object.DestroyImmediate(root);
        }

        private static void BuildStreetlampPrefab(string assetPath, string name, Material poleMat, Material sodiumMat)
        {
            GameObject root = new GameObject(name);
            GameObject lod0 = new GameObject("LOD0");
            GameObject lod1 = new GameObject("LOD1");
            GameObject lod2 = new GameObject("LOD2");
            lod0.transform.SetParent(root.transform, false);
            lod1.transform.SetParent(root.transform, false);
            lod2.transform.SetParent(root.transform, false);

            CreatePart(lod0.transform, "Pole", PrimitiveType.Cylinder, new Vector3(0f, 3.8f, 0f), new Vector3(0.20f, 3.8f, 0.20f), poleMat);
            CreatePart(lod0.transform, "Arm", PrimitiveType.Cube, new Vector3(0.95f, 7.45f, 0f), new Vector3(2.1f, 0.14f, 0.16f), poleMat);
            CreatePart(lod0.transform, "Luminaire", PrimitiveType.Cube, new Vector3(1.85f, 7.30f, 0f), new Vector3(0.55f, 0.12f, 0.30f), sodiumMat);

            CreatePart(lod1.transform, "LOD1_Pole", PrimitiveType.Cube, new Vector3(0f, 3.8f, 0f), new Vector3(0.22f, 7.6f, 0.22f), poleMat);
            CreatePart(lod1.transform, "LOD1_Lens", PrimitiveType.Cube, new Vector3(1.5f, 7.3f, 0f), new Vector3(0.65f, 0.16f, 0.32f), sodiumMat);

            CreatePart(lod2.transform, "LOD2_Proxy", PrimitiveType.Cube, new Vector3(0.2f, 3.8f, 0f), new Vector3(0.32f, 7.6f, 0.32f), poleMat);

            SetStaticRecursive(root.transform, EnvStaticFlags);
            AttachLodGroup(root, lod0, lod1, lod2, lod0MinHeight: 0.38f, lod1MinHeight: 0.14f, cullHeight: 0.02f);

            PrefabUtility.SaveAsPrefabAsset(root, assetPath);
            Object.DestroyImmediate(root);
        }

        private static void CreateWheelHub(Transform parent, string name, Vector3 localPos, Material tireMat, Material rimMat)
        {
            GameObject hub = new GameObject(name);
            hub.transform.SetParent(parent, false);
            hub.transform.localPosition = localPos;
            GameObject tire = CreatePart(hub.transform, "Tire", PrimitiveType.Cylinder, Vector3.zero, new Vector3(0.66f, 0.14f, 0.66f), tireMat);
            tire.transform.localRotation = Quaternion.Euler(0f, 0f, 90f);
            GameObject rim = CreatePart(hub.transform, "Rim", PrimitiveType.Cylinder, Vector3.zero, new Vector3(0.42f, 0.15f, 0.42f), rimMat);
            rim.transform.localRotation = Quaternion.Euler(0f, 0f, 90f);
        }

        private static GameObject CreatePart(Transform parent, string name, PrimitiveType type, Vector3 pos, Vector3 scale, Material mat)
        {
            GameObject go = GameObject.CreatePrimitive(type);
            go.name = name;
            go.transform.SetParent(parent, false);
            go.transform.localPosition = pos;
            go.transform.localScale = scale;
            Collider col = go.GetComponent<Collider>();
            if (col != null)
            {
                Object.DestroyImmediate(col);
            }
            Renderer r = go.GetComponent<Renderer>();
            if (r != null && mat != null)
            {
                r.sharedMaterial = mat;
                r.shadowCastingMode = name.Contains("Emissive") || name.Contains("Headlight") || name.Contains("Taillight")
                    ? UnityEngine.Rendering.ShadowCastingMode.Off
                    : UnityEngine.Rendering.ShadowCastingMode.On;
            }
            return go;
        }

        private static void CreateSocket(Transform parent, string name, Vector3 localPos)
        {
            GameObject s = new GameObject(name);
            s.transform.SetParent(parent, false);
            s.transform.localPosition = localPos;
        }

        private static void AttachLodGroup(
            GameObject root,
            GameObject lod0,
            GameObject lod1,
            GameObject lod2,
            float lod0MinHeight,
            float lod1MinHeight,
            float cullHeight)
        {
            LODGroup group = root.AddComponent<LODGroup>();
            group.fadeMode = LODFadeMode.None;
            LOD[] lods = new[]
            {
                new LOD(lod0MinHeight, lod0.GetComponentsInChildren<Renderer>(true)),
                new LOD(lod1MinHeight, lod1.GetComponentsInChildren<Renderer>(true)),
                new LOD(cullHeight, lod2.GetComponentsInChildren<Renderer>(true)),
            };
            group.SetLODs(lods);
            group.RecalculateBounds();
        }

        private static void AssignPaint(Transform part, Material mat)
        {
            if (part == null || mat == null) return;
            Renderer r = part.GetComponent<Renderer>();
            if (r != null) r.sharedMaterial = mat;
        }

        private static void SetStaticRecursive(Transform t, StaticEditorFlags flags)
        {
            GameObjectUtility.SetStaticEditorFlags(t.gameObject, flags);
            for (int i = 0; i < t.childCount; i++)
            {
                SetStaticRecursive(t.GetChild(i), flags);
            }
        }

        private static Material LoadMat(string path) => AssetDatabase.LoadAssetAtPath<Material>(path);

        private static void EnsureFolder(string assetDir)
        {
            if (AssetDatabase.IsValidFolder(assetDir)) return;
            string[] parts = assetDir.Replace('\\', '/').Split('/');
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
