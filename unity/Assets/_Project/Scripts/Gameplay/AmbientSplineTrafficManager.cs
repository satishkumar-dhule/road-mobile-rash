using SignalTrap.Core;
using UnityEngine;
#if SPLINES_ENABLED
using Unity.Mathematics;
using UnityEngine.Splines;
#endif

namespace SignalTrap.Gameplay
{
    public enum AmbientVehicleArchetype
    {
        Sedan,
        Taxi,
        PoliceCruiser
    }

    /// <summary>
    /// Slice 2 (Stage 4) deep module: pooled ambient traffic cruising along authored
    /// <c>Unity.Splines</c> frontage/overpass lanes (or flanking procedural corridors when splines
    /// are unassigned). Uses a pre-allocated 8-hit <see cref="Physics.RaycastNonAlloc"/> buffer for
    /// forward spacing, speed variance, and smooth lateral lane-switching.
    /// Leaves <see cref="TrafficCarPool"/> and <see cref="PoliceInterceptorPool"/> Signal Trap logic untouched.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class AmbientSplineTrafficManager : MonoBehaviour
    {
        private const int RaycastBufferSize = 8;
        private const float ExitAndSidewalkClearanceM = 22.5f;

        private static readonly Color[] SedanPalette =
        {
            new Color(0.68f, 0.72f, 0.78f, 1f),
            new Color(0.18f, 0.30f, 0.46f, 1f),
            new Color(0.54f, 0.16f, 0.18f, 1f),
            new Color(0.24f, 0.27f, 0.32f, 1f)
        };

        private static readonly Color TaxiColor = new Color(0.95f, 0.74f, 0.14f, 1f);
        private static readonly Color PoliceColor = new Color(0.10f, 0.13f, 0.18f, 1f);
        private static readonly int BaseColorId = Shader.PropertyToID("_BaseColor");

        private struct AmbientAgent
        {
            public GameObject Root;
            public Transform CachedTransform;
            public Collider SelfCollider;
            public AmbientVehicleArchetype Archetype;
            public int LaneIndex;
            public int TargetLaneIndex;
            public float LaneBlendT;
            public float StartLateralOffsetM;
            public float TargetLateralOffsetM;
            public float CurrentLateralOffsetM;
            public float SplineT;
            public float WorldZ;
            public float BaseCruiseSpeedMs;
            public float CurrentSpeedMs;
            public float DirectionSign;
            public bool SideRight;
            public bool Active;
        }

        [Header("Pool Configuration")]
        [SerializeField, Range(4, 48)] private int poolCapacity = 18;
        [SerializeField] private GameObject sedanPrefab;
        [SerializeField] private GameObject taxiPrefab;
        [SerializeField] private GameObject policeCruiserPrefab;
        [SerializeField] private LayerMask trafficLayerMask = ~0;

        [Header("Flanking Corridor Fallback (Clear of Exit + Sidewalk)")]
        [SerializeField, Min(ExitAndSidewalkClearanceM)] private float innerCorridorOffsetM = 22.5f;
        [SerializeField, Min(2.8f)] private float laneSpacingM = 3.8f;
        [SerializeField, Range(1, 3)] private int lanesPerSide = 2;
        [SerializeField] private bool spawnBothSides = true;
        [SerializeField] private bool oncomingOnRightSide;
        [SerializeField] private float groundY = 0.0f;
        [SerializeField, Min(20f)] private float behindCullM = 32f;
        [SerializeField, Min(80f)] private float aheadSpawnM = 220f;

        [Header("AI Spacing & Lane-Switching")]
        [SerializeField, Min(8f)] private float baseCruiseSpeedMs = 21.0f;
        [SerializeField, Range(0f, 0.45f)] private float speedVarianceFraction = 0.20f;
        [SerializeField, Min(6f)] private float forwardDetectDistanceM = 24f;
        [SerializeField, Min(0.5f)] private float rayOriginHeightM = 0.9f;
        [SerializeField, Min(0.4f)] private float laneSwitchDurationSec = 1.6f;
        [SerializeField] private int randomSeed = 4096;

        [Header("Execution")]
        [SerializeField] private Transform followTarget;
        [SerializeField] private bool standaloneAutoStep;
        [SerializeField] private bool enableTierActive = true;

#if SPLINES_ENABLED
        [Header("Authored Spline Lanes (Optional)")]
        [SerializeField] private SplineContainer[] splineLanes;
        private float[] _splineLengths;
        private bool _usingSplines;
#endif

        private readonly RaycastHit[] _rayHits = new RaycastHit[RaycastBufferSize];
        private AmbientAgent[] _agents;
        private MaterialPropertyBlock _mpb;
        private Material _runtimeFallbackMaterial;
        private int _activeBudgetCount;
        private int _lastExternalStepFrame = -1;
        private bool _initialized;

        /// <summary>Gets whether the ambient traffic pool has been allocated.</summary>
        public bool IsInitialized => _initialized;

        /// <summary>Gets the pre-allocated pool capacity.</summary>
        public int PoolCapacity => poolCapacity;

        /// <summary>Gets the count of visible ambient vehicles updated on the last step.</summary>
        public int ActiveVehicleCount { get; private set; }

        /// <summary>Gets the number of lane switches triggered during the most recent step.</summary>
        public int LastLaneSwitchCount { get; private set; }

        private void Awake()
        {
            if (standaloneAutoStep)
            {
#if SPLINES_ENABLED
                Initialize(splineLanes);
#else
                InitializeFallbackCorridors(innerCorridorOffsetM);
#endif
            }
        }

        private void FixedUpdate()
        {
            if (!standaloneAutoStep || !_initialized || !enableTierActive)
            {
                return;
            }

            if (_lastExternalStepFrame != Time.frameCount)
            {
                float targetZ = followTarget != null ? followTarget.position.z : transform.position.z;
                StepTraffic(targetZ, Time.fixedDeltaTime);
            }
        }

        private void OnDestroy()
        {
            if (_runtimeFallbackMaterial != null)
            {
                Destroy(_runtimeFallbackMaterial);
                _runtimeFallbackMaterial = null;
            }
        }

#if SPLINES_ENABLED
        /// <summary>
        /// Pre-allocates the ambient vehicle pool and binds optional <see cref="SplineContainer"/> lanes.
        /// Falls back automatically to flanking boulevard corridors when <paramref name="lanes"/> is null or empty.
        /// </summary>
        public void Initialize(SplineContainer[] lanes)
        {
            splineLanes = lanes;
            _usingSplines = false;

            if (lanes != null && lanes.Length > 0)
            {
                _splineLengths = new float[lanes.Length];
                bool anyValid = false;
                for (int i = 0; i < lanes.Length; i++)
                {
                    if (lanes[i] != null && lanes[i].Spline != null)
                    {
                        _splineLengths[i] = Mathf.Max(1f, lanes[i].CalculateLength(0));
                        anyValid = true;
                    }
                    else
                    {
                        _splineLengths[i] = 0f;
                    }
                }
                _usingSplines = anyValid;
            }

            AllocatePoolInternal();
        }
#endif

        /// <summary>
        /// Initializes ambient vehicles using procedural flanking boulevard corridors strictly outside
        /// the 5th exit ramp and pedestrian sidewalk.
        /// </summary>
        public void InitializeFallbackCorridors(float innerOffsetM = ExitAndSidewalkClearanceM)
        {
            innerCorridorOffsetM = Mathf.Max(ExitAndSidewalkClearanceM, innerOffsetM);
#if SPLINES_ENABLED
            _usingSplines = false;
#endif
            AllocatePoolInternal();
        }

        /// <summary>
        /// Initializes ambient traffic using Inspector-assigned spline lanes when available,
        /// otherwise falling back to flanking boulevard corridors.
        /// </summary>
        public void InitializeFromInspector()
        {
#if SPLINES_ENABLED
            Initialize(splineLanes);
#else
            InitializeFallbackCorridors(innerCorridorOffsetM);
#endif
        }

        /// <summary>
        /// Advances pooled ambient vehicles with non-alloc forward raycasts, speed matching,
        /// and smooth lateral lane-switching.
        /// </summary>
        public void StepTraffic(float playerZ, float dt)
        {
            if (!_initialized)
            {
#if SPLINES_ENABLED
                Initialize(splineLanes);
#else
                InitializeFallbackCorridors(innerCorridorOffsetM);
#endif
            }

            _lastExternalStepFrame = Time.frameCount;

            if (!enableTierActive)
            {
                ClearPool();
                return;
            }

            float clampedDt = dt > 0f ? Mathf.Min(dt, HighwayConstants.MaxClampDt) : 0f;
            int budget = Mathf.Clamp(_activeBudgetCount, 0, poolCapacity);
            int visible = 0;
            int switches = 0;

            float minZ = playerZ - behindCullM;
            float maxZ = playerZ + aheadSpawnM;
            float spanZ = Mathf.Max(10f, maxZ - minZ);

            for (int i = 0; i < _agents.Length; i++)
            {
                AmbientAgent agent = _agents[i];
                if (agent.Root == null)
                {
                    continue;
                }

                bool withinBudget = i < budget;
                if (!withinBudget)
                {
                    if (agent.Active)
                    {
                        agent.Active = false;
                        agent.Root.SetActive(false);
                    }
                    _agents[i] = agent;
                    continue;
                }

                if (!agent.Active)
                {
                    agent.Active = true;
                    agent.Root.SetActive(true);
                }

                // Forward detection using pre-allocated RaycastHit[8] buffer.
                Vector3 currentPos = agent.CachedTransform.position;
                Vector3 currentFwd = agent.CachedTransform.forward;
                bool blockedAhead = TryDetectBlockerAhead(currentPos, currentFwd, agent.SelfCollider, out float hitDist);

                float targetSpeed = agent.BaseCruiseSpeedMs;
                if (blockedAhead)
                {
                    float slowRatio = Mathf.Clamp01((hitDist - 6.0f) / Mathf.Max(1f, forwardDetectDistanceM - 6.0f));
                    targetSpeed = agent.BaseCruiseSpeedMs * Mathf.Lerp(0.45f, 0.92f, slowRatio);

                    if (agent.LaneIndex == agent.TargetLaneIndex && lanesPerSide > 1)
                    {
                        int candidateLane = FindClearAdjacentLane(currentPos, currentFwd, agent);
                        if (candidateLane != agent.LaneIndex)
                        {
                            agent.TargetLaneIndex = candidateLane;
                            agent.StartLateralOffsetM = agent.CurrentLateralOffsetM;
                            agent.TargetLateralOffsetM = ComputeLaneOffsetM(candidateLane, agent.SideRight);
                            agent.LaneBlendT = 0f;
                            switches++;
                        }
                    }
                }

                if (clampedDt > 0f)
                {
                    agent.CurrentSpeedMs = Mathf.MoveTowards(agent.CurrentSpeedMs, targetSpeed, 11.5f * clampedDt);

                    if (agent.LaneIndex != agent.TargetLaneIndex)
                    {
                        agent.LaneBlendT = Mathf.Min(1f, agent.LaneBlendT + clampedDt / Mathf.Max(0.2f, laneSwitchDurationSec));
                        float s = agent.LaneBlendT * agent.LaneBlendT * (3f - 2f * agent.LaneBlendT);
                        agent.CurrentLateralOffsetM = Mathf.Lerp(agent.StartLateralOffsetM, agent.TargetLateralOffsetM, s);
                        if (agent.LaneBlendT >= 1f)
                        {
                            agent.LaneIndex = agent.TargetLaneIndex;
                        }
                    }
                }

#if SPLINES_ENABLED
                if (_usingSplines && TryStepOnSpline(ref agent, clampedDt))
                {
                    visible++;
                    _agents[i] = agent;
                    continue;
                }
#endif

                if (clampedDt > 0f)
                {
                    agent.WorldZ += agent.DirectionSign * agent.CurrentSpeedMs * clampedDt;
                }

                if (agent.WorldZ < minZ)
                {
                    agent.WorldZ += spanZ * Mathf.Ceil((minZ - agent.WorldZ) / spanZ);
                }
                else if (agent.WorldZ > maxZ)
                {
                    agent.WorldZ -= spanZ * Mathf.Ceil((agent.WorldZ - maxZ) / spanZ);
                }

                float lateralYaw = 0f;
                if (agent.LaneIndex != agent.TargetLaneIndex)
                {
                    float deltaX = agent.TargetLateralOffsetM - agent.StartLateralOffsetM;
                    lateralYaw = Mathf.Clamp(deltaX * 3.8f, -12f, 12f) * agent.DirectionSign * (1f - Mathf.Abs(agent.LaneBlendT * 2f - 1f));
                }

                float baseYaw = agent.DirectionSign >= 0f ? 0f : 180f;
                agent.CachedTransform.position = new Vector3(agent.CurrentLateralOffsetM, groundY, agent.WorldZ);
                agent.CachedTransform.rotation = Quaternion.Euler(0f, baseYaw + lateralYaw, 0f);

                visible++;
                _agents[i] = agent;
            }

            ActiveVehicleCount = visible;
            LastLaneSwitchCount = switches;
        }

        /// <summary>Updates the active ambient vehicle count without allocating or destroying GameObjects.</summary>
        public void SetActiveBudget(int maxVehicles)
        {
            _activeBudgetCount = Mathf.Clamp(maxVehicles, 0, poolCapacity);
        }

        /// <summary>Toggles ambient spline traffic on or off for quality/thermal scaling.</summary>
        public void SetEnabledByTier(bool tierEnabled)
        {
            enableTierActive = tierEnabled;
            if (!tierEnabled)
            {
                ClearPool();
            }
        }

        /// <summary>Deactivates all pooled ambient vehicles.</summary>
        public void ClearPool()
        {
            if (_agents == null)
            {
                ActiveVehicleCount = 0;
                return;
            }

            for (int i = 0; i < _agents.Length; i++)
            {
                if (_agents[i].Root != null && _agents[i].Active)
                {
                    _agents[i].Active = false;
                    _agents[i].Root.SetActive(false);
                }
            }
            ActiveVehicleCount = 0;
            LastLaneSwitchCount = 0;
        }

        private void AllocatePoolInternal()
        {
            if (_initialized)
            {
                return;
            }

            _initialized = true;
            _activeBudgetCount = poolCapacity;
            _mpb = new MaterialPropertyBlock();
            _agents = new AmbientAgent[poolCapacity];

            innerCorridorOffsetM = Mathf.Max(ExitAndSidewalkClearanceM, innerCorridorOffsetM);
            System.Random rng = new System.Random(randomSeed);
            float spanZ = behindCullM + aheadSpawnM;

            for (int i = 0; i < poolCapacity; i++)
            {
                AmbientVehicleArchetype archetype = ChooseArchetype(i);
                bool sideRight = !spawnBothSides || (i & 1) == 0;
                int laneIdx = i % lanesPerSide;
                float latOffset = ComputeLaneOffsetM(laneIdx, sideRight);
                float dir = (sideRight && oncomingOnRightSide) ? -1f : 1f;
                float variance = Mathf.Lerp(1f - speedVarianceFraction, 1f + speedVarianceFraction, (float)rng.NextDouble());
                float cruiseSpeed = baseCruiseSpeedMs * variance;

                GameObject root = SpawnPooledVehicle(archetype, i, rng);
                root.transform.SetParent(transform, false);
                root.SetActive(false);

                Rigidbody rb = root.GetComponent<Rigidbody>();
                if (rb != null)
                {
                    rb.isKinematic = true;
                    rb.useGravity = false;
                }

                Collider col = root.GetComponentInChildren<Collider>(true);
                if (col == null)
                {
                    BoxCollider box = root.AddComponent<BoxCollider>();
                    box.center = new Vector3(0f, 0.72f, 0f);
                    box.size = new Vector3(1.9f, 1.4f, 4.4f);
                    box.isTrigger = true;
                    col = box;
                }
                else
                {
                    col.isTrigger = true;
                }

                _agents[i] = new AmbientAgent
                {
                    Root = root,
                    CachedTransform = root.transform,
                    SelfCollider = col,
                    Archetype = archetype,
                    LaneIndex = laneIdx,
                    TargetLaneIndex = laneIdx,
                    LaneBlendT = 1f,
                    StartLateralOffsetM = latOffset,
                    TargetLateralOffsetM = latOffset,
                    CurrentLateralOffsetM = latOffset,
                    SplineT = (float)i / Mathf.Max(1, poolCapacity),
                    WorldZ = -behindCullM + ((float)i / Mathf.Max(1, poolCapacity)) * spanZ,
                    BaseCruiseSpeedMs = cruiseSpeed,
                    CurrentSpeedMs = cruiseSpeed,
                    DirectionSign = dir,
                    SideRight = sideRight,
                    Active = false
                };
            }
        }

#if SPLINES_ENABLED
        private bool TryStepOnSpline(ref AmbientAgent agent, float dt)
        {
            if (splineLanes == null || splineLanes.Length == 0)
            {
                return false;
            }

            int idx = Mathf.Abs(agent.LaneIndex) % splineLanes.Length;
            SplineContainer container = splineLanes[idx];
            if (container == null || container.Spline == null)
            {
                return false;
            }

            float lengthM = _splineLengths != null && idx < _splineLengths.Length && _splineLengths[idx] > 1f
                ? _splineLengths[idx]
                : 100f;

            if (dt > 0f)
            {
                agent.SplineT = Mathf.Repeat(agent.SplineT + (agent.CurrentSpeedMs * dt) / lengthM, 1f);
            }

            container.Evaluate(0, agent.SplineT, out float3 pos, out float3 tan, out float3 up);
            Vector3 worldPos = new Vector3(pos.x, pos.y, pos.z);
            Vector3 fwd = new Vector3(tan.x, tan.y, tan.z);
            Vector3 upVec = new Vector3(up.x, up.y, up.z);

            if (agent.LaneIndex != agent.TargetLaneIndex)
            {
                int targetIdx = Mathf.Abs(agent.TargetLaneIndex) % splineLanes.Length;
                SplineContainer targetContainer = splineLanes[targetIdx];
                if (targetContainer != null && targetContainer.Spline != null)
                {
                    targetContainer.Evaluate(0, agent.SplineT, out float3 tPos, out float3 tTan, out float3 tUp);
                    float s = agent.LaneBlendT * agent.LaneBlendT * (3f - 2f * agent.LaneBlendT);
                    worldPos = Vector3.Lerp(worldPos, new Vector3(tPos.x, tPos.y, tPos.z), s);
                    fwd = Vector3.Lerp(fwd, new Vector3(tTan.x, tTan.y, tTan.z), s);
                    upVec = Vector3.Lerp(upVec, new Vector3(tUp.x, tUp.y, tUp.z), s);
                }
            }

            if (fwd.sqrMagnitude < 0.0001f)
            {
                fwd = Vector3.forward;
            }
            if (upVec.sqrMagnitude < 0.0001f)
            {
                upVec = Vector3.up;
            }

            agent.CachedTransform.position = worldPos;
            agent.CachedTransform.rotation = Quaternion.LookRotation(fwd.normalized, upVec.normalized);
            return true;
        }
#endif

        private bool TryDetectBlockerAhead(Vector3 position, Vector3 forward, Collider selfCollider, out float closestDist)
        {
            closestDist = forwardDetectDistanceM;
            Vector3 origin = new Vector3(position.x, position.y + rayOriginHeightM, position.z);
            int hitCount = Physics.RaycastNonAlloc(
                origin,
                forward,
                _rayHits,
                forwardDetectDistanceM,
                trafficLayerMask,
                QueryTriggerInteraction.Collide);

            bool found = false;
            for (int h = 0; h < hitCount; h++)
            {
                RaycastHit hit = _rayHits[h];
                if (hit.collider == null || hit.collider == selfCollider || !hit.collider.transform.IsChildOf(transform))
                {
                    continue;
                }
                if (hit.distance < closestDist)
                {
                    closestDist = hit.distance;
                    found = true;
                }
            }
            return found;
        }

        private int FindClearAdjacentLane(Vector3 currentPos, Vector3 forward, AmbientAgent agent)
        {
            for (int delta = -1; delta <= 1; delta += 2)
            {
                int candidate = agent.LaneIndex + delta;
                if (candidate < 0 || candidate >= lanesPerSide)
                {
                    continue;
                }

                float targetOffsetX = ComputeLaneOffsetM(candidate, agent.SideRight);
                Vector3 probePos = new Vector3(targetOffsetX, currentPos.y, currentPos.z - forward.z * 4f);
                if (!TryDetectBlockerAhead(probePos, forward, agent.SelfCollider, out _))
                {
                    return candidate;
                }
            }
            return agent.LaneIndex;
        }

        private float ComputeLaneOffsetM(int laneIndex, bool sideRight)
        {
            float absOffset = innerCorridorOffsetM + Mathf.Max(0, laneIndex) * laneSpacingM;
            return sideRight ? absOffset : -absOffset;
        }

        private GameObject SpawnPooledVehicle(AmbientVehicleArchetype archetype, int slotIndex, System.Random rng)
        {
            GameObject prefab = archetype == AmbientVehicleArchetype.PoliceCruiser
                ? policeCruiserPrefab
                : (archetype == AmbientVehicleArchetype.Taxi ? taxiPrefab : sedanPrefab);

            if (prefab != null)
            {
                GameObject instance = Instantiate(prefab);
                instance.name = "Ambient_" + archetype + "_" + slotIndex;
                return instance;
            }

            GameObject fallback = GameObject.CreatePrimitive(PrimitiveType.Cube);
            fallback.name = "Ambient_" + archetype + "_" + slotIndex;
            fallback.transform.localScale = new Vector3(1.88f, 1.38f, 4.32f);

            Renderer r = fallback.GetComponent<Renderer>();
            if (r != null)
            {
                if (_runtimeFallbackMaterial == null)
                {
                    Shader shader = Shader.Find("Universal Render Pipeline/Lit");
                    if (shader == null)
                    {
                        shader = Shader.Find("Universal Render Pipeline/Unlit");
                    }
                    if (shader != null)
                    {
                        _runtimeFallbackMaterial = new Material(shader)
                        {
                            name = "Mat_AmbientTrafficFallback",
                            enableInstancing = true
                        };
                        _runtimeFallbackMaterial.SetFloat("_Smoothness", 0.72f);
                    }
                }
                if (_runtimeFallbackMaterial != null)
                {
                    r.sharedMaterial = _runtimeFallbackMaterial;
                }

                Color tint = archetype == AmbientVehicleArchetype.PoliceCruiser
                    ? PoliceColor
                    : (archetype == AmbientVehicleArchetype.Taxi ? TaxiColor : SedanPalette[rng.Next(0, SedanPalette.Length)]);
                _mpb.Clear();
                _mpb.SetColor(BaseColorId, tint);
                r.SetPropertyBlock(_mpb);
                r.shadowCastingMode = UnityEngine.Rendering.ShadowCastingMode.Off;
            }

            return fallback;
        }

        private static AmbientVehicleArchetype ChooseArchetype(int index)
        {
            int mod = index % 9;
            if (mod == 8) return AmbientVehicleArchetype.PoliceCruiser;
            if (mod % 3 == 1) return AmbientVehicleArchetype.Taxi;
            return AmbientVehicleArchetype.Sedan;
        }
    }
}
