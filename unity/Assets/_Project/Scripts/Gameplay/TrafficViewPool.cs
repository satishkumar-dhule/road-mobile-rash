using System.Collections.Generic;
using SignalTrap.Core;
using SignalTrap.Rendering;
using UnityEngine;

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Pre-allocated GameObject view pool synchronized zero-GC by simulation ID to
    /// <see cref="TrafficCarPool.CurrentList"/>. Applies <see cref="MaterialPropertyBlock"/>
    /// tinting, brake/blinker emissives, and quality-tier draw-distance culling.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class TrafficViewPool : MonoBehaviour
    {
        private static readonly int BaseColorId = Shader.PropertyToID("_BaseColor");
        private static readonly int BrakeIntensityId = Shader.PropertyToID("_BrakeIntensity");
        private static readonly int DrlIntensityId = Shader.PropertyToID("_DrlIntensity");
        private static readonly int BlinkerLeftIntensityId = Shader.PropertyToID("_BlinkerLeftIntensity");
        private static readonly int BlinkerRightIntensityId = Shader.PropertyToID("_BlinkerRightIntensity");
        private static readonly int DamageAmountId = Shader.PropertyToID("_DamageAmount");

        [Header("Pool Configuration")]
        [SerializeField, Min(HighwayConstants.TrafficPoolCapacity)] private int poolCapacity = HighwayConstants.TrafficPoolCapacity;
        [SerializeField] private float fallbackDrawDistance = 190f;
        [SerializeField] private float behindCullDistance = 24f;
        [SerializeField] private GraphicsTierManager tierManager;

        [Header("Prefab Variants (Optional)")]
        [SerializeField] private GameObject defaultTrafficPrefab;
        [SerializeField] private GameObject heavyTruckPrefab;
        [SerializeField] private GameObject vanPrefab;
        [SerializeField] private GameObject suvPrefab;

        private GameObject[] _roots;
        private Transform[] _transforms;
        private GameObject[] _defaultVariants;
        private GameObject[] _truckVariants;
        private GameObject[] _vanVariants;
        private GameObject[] _suvVariants;
        private Renderer[][] _slotRenderers;
        private VehicleMaterialDriver[] _slotMaterialDrivers;
        private int[] _slotIds;
        private uint[] _slotColors;
        private TrafficKind[] _slotKinds;
        private bool[] _slotUsedThisFrame;
        private MaterialPropertyBlock _sharedMpb;
        private GraphicsTierManager _boundTierManager;
        private float _activeDrawDistance = 190f;
        private bool _hasManualDrawDistance;
        private bool _initialized;

        /// <summary>Gets the pre-allocated view slot capacity.</summary>
        public int PoolCapacity => poolCapacity;

        /// <summary>Gets the number of traffic views visible on the latest sync.</summary>
        public int VisibleCount { get; private set; }

        /// <summary>Gets the effective draw distance used for culling.</summary>
        public float ActiveDrawDistance => _activeDrawDistance;

        private void Awake()
        {
            InitializePool();
        }

        private void OnEnable()
        {
            GraphicsTierManager manager = tierManager != null ? tierManager : GraphicsTierManager.Instance;
            BindTierManager(manager);
        }

        private void OnDisable()
        {
            UnbindTierManager();
        }

        /// <summary>Pre-allocates all traffic view GameObjects and reusable buffers.</summary>
        public void InitializePool()
        {
            if (_initialized) return;
            _initialized = true;

            _sharedMpb = new MaterialPropertyBlock();
            _activeDrawDistance = fallbackDrawDistance;

            _roots = new GameObject[poolCapacity];
            _transforms = new Transform[poolCapacity];
            _defaultVariants = new GameObject[poolCapacity];
            _truckVariants = new GameObject[poolCapacity];
            _vanVariants = new GameObject[poolCapacity];
            _suvVariants = new GameObject[poolCapacity];
            _slotRenderers = new Renderer[poolCapacity][];
            _slotMaterialDrivers = new VehicleMaterialDriver[poolCapacity];
            _slotIds = new int[poolCapacity];
            _slotColors = new uint[poolCapacity];
            _slotKinds = new TrafficKind[poolCapacity];
            _slotUsedThisFrame = new bool[poolCapacity];

            for (int i = 0; i < poolCapacity; i++)
            {
                GameObject root = new GameObject("TrafficSlot_" + i);
                root.transform.SetParent(transform, false);
                root.SetActive(false);

                _roots[i] = root;
                _transforms[i] = root.transform;
                _slotIds[i] = -1;

                _defaultVariants[i] = SpawnVariantOrPlaceholder(defaultTrafficPrefab, root.transform, "Body_Default", new Vector3(1.9f, 1.4f, 4.4f));
                if (heavyTruckPrefab != null)
                {
                    _truckVariants[i] = InstantiateVariant(heavyTruckPrefab, root.transform, "Body_HeavyTruck");
                }
                if (vanPrefab != null)
                {
                    _vanVariants[i] = InstantiateVariant(vanPrefab, root.transform, "Body_Van");
                }
                if (suvPrefab != null)
                {
                    _suvVariants[i] = InstantiateVariant(suvPrefab, root.transform, "Body_Suv");
                }

                _slotMaterialDrivers[i] = _defaultVariants[i].GetComponentInChildren<VehicleMaterialDriver>(true);
                _slotRenderers[i] = root.GetComponentsInChildren<Renderer>(true);
            }
        }

        /// <summary>Binds a <see cref="GraphicsTierManager"/> so draw distance follows quality tier changes.</summary>
        public void BindTierManager(GraphicsTierManager manager)
        {
            if (_boundTierManager == manager) return;
            UnbindTierManager();
            _boundTierManager = manager;
            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged += OnTierChanged;
                RefreshDrawDistanceFromTier();
            }
        }

        /// <summary>Overrides draw-distance culling manually.</summary>
        public void SetDrawDistance(float meters)
        {
            _hasManualDrawDistance = true;
            _activeDrawDistance = Mathf.Max(40f, meters);
        }

        /// <summary>Clears any manual draw-distance override and resumes tracking <see cref="GraphicsTierManager"/>.</summary>
        public void ClearDrawDistanceOverride()
        {
            _hasManualDrawDistance = false;
            RefreshDrawDistanceFromTier();
        }

        /// <summary>Deactivates all pooled traffic views.</summary>
        public void HideAll()
        {
            if (!_initialized) return;
            for (int i = 0; i < poolCapacity; i++)
            {
                _slotIds[i] = -1;
                if (_roots[i] != null && _roots[i].activeSelf)
                {
                    _roots[i].SetActive(false);
                }
            }
            VisibleCount = 0;
        }

        /// <summary>Synchronizes pooled views by simulation ID with zero allocations.</summary>
        public void SyncViews(IReadOnlyList<TrafficCar> cars, float playerZ, bool blinkOn, bool isNight)
        {
            if (!_initialized) InitializePool();

            for (int s = 0; s < poolCapacity; s++)
            {
                _slotUsedThisFrame[s] = false;
            }

            int visible = 0;
            int count = cars != null ? cars.Count : 0;
            float maxDist = _activeDrawDistance;

            for (int i = 0; i < count; i++)
            {
                TrafficCar car = cars[i];
                int slot = FindSlotById(car.Id);
                if (slot < 0)
                {
                    slot = FindFreeSlot();
                    if (slot < 0) continue;
                    _slotIds[slot] = car.Id;
                    _slotColors[slot] = 0u;
                    ApplyKindVariant(slot, car.Kind);
                }

                _slotUsedThisFrame[slot] = true;

                float dz = car.Z - playerZ;
                bool inRange = dz >= -behindCullDistance && dz <= maxDist;
                GameObject root = _roots[slot];
                if (root.activeSelf != inRange)
                {
                    root.SetActive(inRange);
                }
                if (!inRange) continue;

                visible++;

                float worldX = car.X * HighwayConstants.RoadHalfWidth;
                _transforms[slot].position = new Vector3(worldX, 0f, car.Z);
                float yaw = car.Oncoming ? 180f : (car.AiState == PettyAiState.Wrecked ? 22f * Mathf.Sign(car.X) : 0f);
                _transforms[slot].rotation = Quaternion.Euler(0f, yaw, 0f);

                uint hex = car.Color.ToHex();
                bool colorChanged = _slotColors[slot] != hex;
                _slotColors[slot] = hex;
                Color32 baseColor = new Color32(car.Color.R, car.Color.G, car.Color.B, 255);

                float brakeHeat = (car.AiState == PettyAiState.Baited || car.AiState == PettyAiState.Wrecked) ? 1.0f : (car.AiState == PettyAiState.SpeedMatchBlock ? 0.45f : 0f);
                float blinkLeft = (car.BlinkerDir == SignalDirection.Left && blinkOn) ? 1.0f : 0f;
                float blinkRight = (car.BlinkerDir == SignalDirection.Right && blinkOn) ? 1.0f : 0f;
                float drl = isNight ? 1.25f : 0.65f;
                float damage = car.AiState == PettyAiState.Wrecked ? 1.0f : 0f;

                VehicleMaterialDriver drv = _slotMaterialDrivers[slot];
                if (drv != null)
                {
                    if (colorChanged)
                    {
                        drv.ApplyPaint(baseColor, 0.45f, 0.72f, 0.25f, 0.85f);
                    }
                    drv.UpdateDynamicState(brakeHeat, drl, blinkLeft, blinkRight, 0f, 0f, damage);
                }
                else
                {
                    PushSharedMpb(slot, baseColor, brakeHeat, drl, blinkLeft, blinkRight, damage);
                }
            }

            for (int s = 0; s < poolCapacity; s++)
            {
                if (!_slotUsedThisFrame[s] && _slotIds[s] != -1)
                {
                    _slotIds[s] = -1;
                    if (_roots[s].activeSelf)
                    {
                        _roots[s].SetActive(false);
                    }
                }
            }

            VisibleCount = visible;
        }

        private void PushSharedMpb(
            int slot,
            Color32 baseColor,
            float brakeHeat,
            float drl,
            float blinkLeft,
            float blinkRight,
            float damage)
        {
            Renderer[] renderers = _slotRenderers[slot];
            if (renderers == null || renderers.Length == 0) return;

            _sharedMpb.Clear();
            _sharedMpb.SetColor(BaseColorId, baseColor);
            _sharedMpb.SetFloat(BrakeIntensityId, brakeHeat);
            _sharedMpb.SetFloat(DrlIntensityId, drl);
            _sharedMpb.SetFloat(BlinkerLeftIntensityId, blinkLeft);
            _sharedMpb.SetFloat(BlinkerRightIntensityId, blinkRight);
            _sharedMpb.SetFloat(DamageAmountId, damage);

            for (int r = 0; r < renderers.Length; r++)
            {
                Renderer renderer = renderers[r];
                if (renderer != null && renderer.gameObject.activeInHierarchy)
                {
                    renderer.SetPropertyBlock(_sharedMpb);
                }
            }
        }

        private void ApplyKindVariant(int slot, TrafficKind kind)
        {
            _slotKinds[slot] = kind;
            bool useTruck = kind == TrafficKind.HeavyTruck && _truckVariants[slot] != null;
            bool useVan = kind == TrafficKind.Van && _vanVariants[slot] != null;
            bool useSuv = (kind == TrafficKind.Suv || kind == TrafficKind.Pickup) && _suvVariants[slot] != null;
            bool useDefault = !useTruck && !useVan && !useSuv;

            SetVariantActive(_defaultVariants[slot], useDefault);
            SetVariantActive(_truckVariants[slot], useTruck);
            SetVariantActive(_vanVariants[slot], useVan);
            SetVariantActive(_suvVariants[slot], useSuv);

            if (useDefault && defaultTrafficPrefab == null && _defaultVariants[slot] != null)
            {
                _defaultVariants[slot].transform.localScale = ScaleForKind(kind);
                _defaultVariants[slot].transform.localPosition = new Vector3(0f, _defaultVariants[slot].transform.localScale.y * 0.5f, 0f);
            }
        }

        private int FindSlotById(int id)
        {
            for (int i = 0; i < poolCapacity; i++)
            {
                if (_slotIds[i] == id) return i;
            }
            return -1;
        }

        private int FindFreeSlot()
        {
            for (int i = 0; i < poolCapacity; i++)
            {
                if (_slotIds[i] == -1) return i;
            }
            return -1;
        }

        private void OnTierChanged(QualityTier tier)
        {
            RefreshDrawDistanceFromTier();
        }

        private void RefreshDrawDistanceFromTier()
        {
            if (_hasManualDrawDistance) return;
            if (_boundTierManager != null && _boundTierManager.ActiveDef != null)
            {
                _activeDrawDistance = Mathf.Max(40f, _boundTierManager.ActiveDef.trafficDrawDistance);
            }
            else
            {
                _activeDrawDistance = fallbackDrawDistance;
            }
        }

        private void UnbindTierManager()
        {
            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged -= OnTierChanged;
                _boundTierManager = null;
            }
        }

        private static GameObject SpawnVariantOrPlaceholder(GameObject prefab, Transform parent, string name, Vector3 size)
        {
            if (prefab != null)
            {
                return InstantiateVariant(prefab, parent, name);
            }
            GameObject box = GameObject.CreatePrimitive(PrimitiveType.Cube);
            box.name = name;
            box.transform.SetParent(parent, false);
            box.transform.localScale = size;
            box.transform.localPosition = new Vector3(0f, size.y * 0.5f, 0f);
            Collider col = box.GetComponent<Collider>();
            if (col != null) Destroy(col);
            return box;
        }

        private static GameObject InstantiateVariant(GameObject prefab, Transform parent, string name)
        {
            GameObject go = Instantiate(prefab, parent, false);
            go.name = name;
            go.SetActive(false);
            return go;
        }

        private static void SetVariantActive(GameObject go, bool active)
        {
            if (go != null && go.activeSelf != active)
            {
                go.SetActive(active);
            }
        }

        private static Vector3 ScaleForKind(TrafficKind kind) => kind switch
        {
            TrafficKind.HeavyTruck => new Vector3(2.45f, 3.0f, 10.5f),
            TrafficKind.Van => new Vector3(2.05f, 2.05f, 5.2f),
            TrafficKind.Suv => new Vector3(2.0f, 1.75f, 4.7f),
            TrafficKind.Pickup => new Vector3(2.0f, 1.7f, 5.1f),
            TrafficKind.Sports => new Vector3(1.95f, 1.25f, 4.5f),
            TrafficKind.Muscle => new Vector3(1.95f, 1.32f, 4.65f),
            _ => new Vector3(1.9f, 1.4f, 4.4f)
        };
    }
}
