using System;
using System.Collections.Generic;
using SignalTrap.Core;
using SignalTrap.Rendering;
using UnityEngine;

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Pre-allocated 3-unit Police Interceptor view pool synchronized by simulation ID to
    /// <see cref="PoliceInterceptorPool.CurrentList"/>. Wired to <see cref="PoliceStrobeDriver"/>
    /// (Calm Mode compliant) and exposes zero-GC siren telemetry.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class PoliceViewPool : MonoBehaviour
    {
        private const int Capacity = HighwayConstants.PolicePoolCapacity;

        [SerializeField] private GameObject interceptorPrefab;
        [SerializeField] private GraphicsTierManager tierManager;
        [SerializeField] private float fallbackDrawDistance = 220f;
        [SerializeField] private float behindCullDistance = 65f;

        private GameObject[] _roots;
        private Transform[] _transforms;
        private PoliceStrobeDriver[] _strobeDrivers;
        private VehicleMaterialDriver[] _materialDrivers;
        private int[] _slotIds;
        private bool[] _slotUsedThisFrame;
        private GraphicsTierManager _boundTierManager;
        private float _activeDrawDistance = 220f;
        private bool _initialized;

        /// <summary>Gets whether at least one active pursuing interceptor is spawned.</summary>
        public bool AnyActivePursuer { get; private set; }

        /// <summary>Gets distance in meters to the closest active pursuing interceptor.</summary>
        public float ClosestPursuerDistanceM { get; private set; } = 999f;

        /// <summary>Gets count of non-wrecked active pursuing units.</summary>
        public int ActivePursuerCount { get; private set; }

        /// <summary>Gets the pre-allocated pool capacity (3).</summary>
        public int PoolCapacity => Capacity;

        /// <summary>Optional event hook fired when siren telemetry updates.</summary>
        public event Action<bool, float, int> SirenTelemetryUpdated;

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

        /// <summary>Pre-allocates the 3 interceptor slots and binds strobe drivers.</summary>
        public void InitializePool()
        {
            if (_initialized) return;
            _initialized = true;

            _activeDrawDistance = fallbackDrawDistance;
            _roots = new GameObject[Capacity];
            _transforms = new Transform[Capacity];
            _strobeDrivers = new PoliceStrobeDriver[Capacity];
            _materialDrivers = new VehicleMaterialDriver[Capacity];
            _slotIds = new int[Capacity];
            _slotUsedThisFrame = new bool[Capacity];

            for (int i = 0; i < Capacity; i++)
            {
                GameObject go = interceptorPrefab != null
                    ? Instantiate(interceptorPrefab, transform, false)
                    : CreateInterceptorPlaceholder("PoliceInterceptor_" + i);
                go.name = "PoliceInterceptor_" + i;
                go.transform.SetParent(transform, false);
                go.SetActive(false);

                _roots[i] = go;
                _transforms[i] = go.transform;
                _slotIds[i] = -1;

                PoliceStrobeDriver strobe = go.GetComponentInChildren<PoliceStrobeDriver>(true);
                if (strobe != null)
                {
                    strobe.SetPulseParams(4.0f, 6.0f, i * 0.33f, 0.08f);
                    strobe.SetStrobeActive(false);
                }
                _strobeDrivers[i] = strobe;
                _materialDrivers[i] = go.GetComponentInChildren<VehicleMaterialDriver>(true);
            }
        }

        /// <summary>Binds a <see cref="GraphicsTierManager"/> so Calm Mode and draw distance stay synced.</summary>
        public void BindTierManager(GraphicsTierManager manager)
        {
            if (_boundTierManager == manager) return;
            UnbindTierManager();
            _boundTierManager = manager;

            if (_boundTierManager != null)
            {
                _boundTierManager.TierChanged += OnTierChanged;
                RefreshDrawDistance();
            }

            if (_strobeDrivers != null)
            {
                for (int i = 0; i < _strobeDrivers.Length; i++)
                {
                    if (_strobeDrivers[i] != null)
                    {
                        _strobeDrivers[i].BindTierManager(_boundTierManager);
                    }
                }
            }
        }

        /// <summary>Applies an explicit Calm Mode override across all pooled interceptor strobes.</summary>
        public void SetCalmModeOverride(bool calmMode)
        {
            if (_strobeDrivers == null) return;
            for (int i = 0; i < _strobeDrivers.Length; i++)
            {
                if (_strobeDrivers[i] != null)
                {
                    _strobeDrivers[i].SetCalmModeOverride(calmMode);
                }
            }
        }

        /// <summary>Clears any explicit Calm Mode override so strobes track <see cref="GraphicsTierManager"/>.</summary>
        public void ClearCalmModeOverride()
        {
            if (_strobeDrivers == null) return;
            for (int i = 0; i < _strobeDrivers.Length; i++)
            {
                if (_strobeDrivers[i] != null)
                {
                    _strobeDrivers[i].ClearCalmModeOverride();
                }
            }
        }

        /// <summary>Hides all interceptor views and resets siren telemetry.</summary>
        public void HideAll()
        {
            if (!_initialized) return;
            for (int i = 0; i < Capacity; i++)
            {
                _slotIds[i] = -1;
                if (_strobeDrivers[i] != null) _strobeDrivers[i].SetStrobeActive(false);
                if (_roots[i].activeSelf) _roots[i].SetActive(false);
            }
            AnyActivePursuer = false;
            ClosestPursuerDistanceM = 999f;
            ActivePursuerCount = 0;
        }

        /// <summary>Zero-GC accessor for latest siren telemetry.</summary>
        public void GetSirenTelemetry(out bool active, out float closestDistM, out int activeCount)
        {
            active = AnyActivePursuer;
            closestDistM = ClosestPursuerDistanceM;
            activeCount = ActivePursuerCount;
        }

        /// <summary>Synchronizes the 3 pooled interceptor views by simulation ID with zero allocations.</summary>
        public void SyncViews(IReadOnlyList<PoliceUnit> units, float playerX, float playerZ, bool invokeTelemetryEvent = false)
        {
            if (!_initialized) InitializePool();

            for (int s = 0; s < Capacity; s++)
            {
                _slotUsedThisFrame[s] = false;
            }

            int activePursuers = 0;
            float closestDist = 999f;
            int count = units != null ? units.Count : 0;

            for (int i = 0; i < count; i++)
            {
                PoliceUnit unit = units[i];
                int slot = FindSlotById(unit.Id);
                if (slot < 0)
                {
                    slot = FindFreeSlot();
                    if (slot < 0) continue;
                    _slotIds[slot] = unit.Id;
                }

                _slotUsedThisFrame[slot] = true;

                bool pursuing = unit.State == PolicePursuitState.Intercept || unit.State == PolicePursuitState.FlankAndBox;
                float dz = unit.Z - playerZ;
                float latM = (unit.X - playerX) * HighwayConstants.RoadHalfWidth;
                if (pursuing)
                {
                    activePursuers++;
                    float distM = Mathf.Sqrt(dz * dz + latM * latM);
                    if (distM < closestDist) closestDist = distM;
                }

                bool inRange = dz >= -behindCullDistance && dz <= _activeDrawDistance;
                GameObject root = _roots[slot];
                if (root.activeSelf != inRange)
                {
                    root.SetActive(inRange);
                }
                if (!inRange) continue;

                float worldX = unit.X * HighwayConstants.RoadHalfWidth;
                _transforms[slot].position = new Vector3(worldX, 0f, unit.Z);
                float yaw = unit.State == PolicePursuitState.Wrecked
                    ? unit.SpinAngle
                    : Mathf.Clamp(unit.Vx * 10f, -15f, 15f);
                _transforms[slot].rotation = Quaternion.Euler(0f, yaw, 0f);

                if (_strobeDrivers[slot] != null)
                {
                    _strobeDrivers[slot].SetStrobeActive(pursuing);
                }

                if (_materialDrivers[slot] != null)
                {
                    float damage = unit.State == PolicePursuitState.Wrecked ? 1f : Mathf.Clamp01(1f - (unit.Hp / Mathf.Max(1f, unit.MaxHp)));
                    _materialDrivers[slot].UpdateDynamicState(pursuing ? 0.15f : 0.9f, pursuing ? 1.2f : 0f, 0f, 0f, 0f, 0f, damage);
                }
            }

            for (int s = 0; s < Capacity; s++)
            {
                if (!_slotUsedThisFrame[s] && _slotIds[s] != -1)
                {
                    _slotIds[s] = -1;
                    if (_strobeDrivers[s] != null) _strobeDrivers[s].SetStrobeActive(false);
                    if (_roots[s].activeSelf) _roots[s].SetActive(false);
                }
            }

            AnyActivePursuer = activePursuers > 0;
            ClosestPursuerDistanceM = closestDist;
            ActivePursuerCount = activePursuers;

            if (invokeTelemetryEvent)
            {
                SirenTelemetryUpdated?.Invoke(AnyActivePursuer, ClosestPursuerDistanceM, ActivePursuerCount);
            }
        }

        private int FindSlotById(int id)
        {
            for (int i = 0; i < Capacity; i++)
            {
                if (_slotIds[i] == id) return i;
            }
            return -1;
        }

        private int FindFreeSlot()
        {
            for (int i = 0; i < Capacity; i++)
            {
                if (_slotIds[i] == -1) return i;
            }
            return -1;
        }

        private void OnTierChanged(QualityTier tier)
        {
            RefreshDrawDistance();
        }

        private void RefreshDrawDistance()
        {
            if (_boundTierManager != null && _boundTierManager.ActiveDef != null)
            {
                _activeDrawDistance = Mathf.Max(80f, _boundTierManager.ActiveDef.trafficDrawDistance * 1.15f);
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

        private static GameObject CreateInterceptorPlaceholder(string name)
        {
            GameObject root = new GameObject(name);
            GameObject body = GameObject.CreatePrimitive(PrimitiveType.Cube);
            body.name = "Body";
            body.transform.SetParent(root.transform, false);
            body.transform.localScale = new Vector3(1.96f, 1.42f, 4.75f);
            body.transform.localPosition = new Vector3(0f, 0.71f, 0f);
            Collider col = body.GetComponent<Collider>();
            if (col != null) Destroy(col);

            GameObject lightBar = GameObject.CreatePrimitive(PrimitiveType.Cube);
            lightBar.name = "StrobeBar";
            lightBar.transform.SetParent(root.transform, false);
            lightBar.transform.localScale = new Vector3(1.2f, 0.16f, 0.35f);
            lightBar.transform.localPosition = new Vector3(0f, 1.50f, 0.15f);
            Collider barCol = lightBar.GetComponent<Collider>();
            if (barCol != null) Destroy(barCol);

            PoliceStrobeDriver driver = lightBar.AddComponent<PoliceStrobeDriver>();
            driver.SetTargetRenderers(new[] { lightBar.GetComponent<Renderer>() });
            return root;
        }
    }
}
