using SignalTrap.Core;
using UnityEngine;
using UnityEngine.Rendering;

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Slice 2 (Stage 3) deep module: zero-GC sidewalk &amp; beach promenade crowd system.
    /// Renders dense background pedestrians via a single pre-allocated
    /// <see cref="Graphics.DrawMeshInstanced"/> batch (max 1023 instances) and optionally
    /// manages a small pooled tier of near-camera <see cref="Animator"/> pedestrians locked
    /// to <see cref="AnimatorCullingMode.CullUpdateTransforms"/>.
    /// Strictly positioned outside both Jersey barriers and the 5th deceleration exit lane.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class CrowdInstancedSystem : MonoBehaviour
    {
        public const int MaxInstancedBatch = 1023;
        private const float ExitLaneOuterFaceM = HighwayConstants.BarrierInnerXRight + HighwayConstants.ExitLaneWidth;
        private const int SubmeshIndex = 0;

        private static readonly int BaseColorId = Shader.PropertyToID("_BaseColor");

        private static readonly Vector4[] DefaultClothingPalette =
        {
            new Vector4(0.84f, 0.34f, 0.28f, 1f),
            new Vector4(0.24f, 0.56f, 0.80f, 1f),
            new Vector4(0.92f, 0.74f, 0.32f, 1f),
            new Vector4(0.28f, 0.68f, 0.52f, 1f),
            new Vector4(0.76f, 0.78f, 0.82f, 1f),
            new Vector4(0.62f, 0.38f, 0.68f, 1f),
            new Vector4(0.88f, 0.52f, 0.22f, 1f),
            new Vector4(0.22f, 0.28f, 0.38f, 1f)
        };

        private struct PedestrianAgent
        {
            public float OffsetX;
            public float WorldZ;
            public float WalkSpeedMs;
            public float DirectionSign;
            public float BobPhase;
            public float ScaleY;
            public float ScaleXZ;
            public int ColorIndex;
            public bool SideRight;
        }

        private struct AnimatedPedestrianSlot
        {
            public GameObject Root;
            public Transform CachedTransform;
            public Animator CachedAnimator;
            public float OffsetX;
            public float WorldZ;
            public float WalkSpeedMs;
            public float DirectionSign;
            public bool SideRight;
            public bool Active;
        }

        [Header("Instanced Crowd Batch")]
        [SerializeField, Range(0, MaxInstancedBatch)] private int instancedCount = 240;
        [SerializeField] private Mesh pedestrianMesh;
        [SerializeField] private Material pedestrianMaterial;
        [SerializeField] private LayerMask renderLayerMask = 1;
        [SerializeField] private bool renderBothSides = true;

        [Header("Sidewalk Corridor (Clear of 5th Exit Lane >= 11.95 m)")]
        [SerializeField, Min(12.2f)] private float sidewalkInnerOffsetM = 13.0f;
        [SerializeField, Min(13.0f)] private float sidewalkOuterOffsetM = 18.8f;
        [SerializeField] private float groundY = 0.08f;
        [SerializeField, Min(8f)] private float behindCullM = 24f;
        [SerializeField, Min(40f)] private float aheadSpawnM = 175f;
        [SerializeField, Min(0.2f)] private float minWalkSpeedMs = 1.05f;
        [SerializeField, Min(0.4f)] private float maxWalkSpeedMs = 1.85f;
        [SerializeField] private int randomSeed = 1337;

        [Header("Optional Near-Camera Animated Pool (CullUpdateTransforms)")]
        [SerializeField] private GameObject animatedPedestrianPrefab;
        [SerializeField, Range(0, 16)] private int animatedPoolCount = 6;
        [SerializeField, Min(10f)] private float animatedNearRadiusM = 58f;

        [Header("Execution")]
        [SerializeField] private Transform followTarget;
        [SerializeField] private bool standaloneAutoStep;
        [SerializeField] private bool enableTierActive = true;

        private PedestrianAgent[] _agents;
        private Matrix4x4[] _matrixBatch;
        private Vector4[] _colorBatch;
        private AnimatedPedestrianSlot[] _animSlots;
        private MaterialPropertyBlock _mpb;

        private Mesh _runtimeFallbackMesh;
        private Material _runtimeFallbackMaterial;
        private Mesh _activeMesh;
        private Material _activeMaterial;
        private Transform _origin;
        private int _renderLayer;
        private int _activeBudgetCount;
        private int _lastExternalStepFrame = -1;
        private bool _warnedNoInstancing;
        private bool _instancingSupported;
        private bool _initialized;

        /// <summary>Gets whether the crowd buffers and optional animated pool have been allocated.</summary>
        public bool IsInitialized => _initialized;

        /// <summary>Gets the number of GPU-instanced pedestrians submitted in the latest step.</summary>
        public int ActiveInstancedCount { get; private set; }

        /// <summary>Gets the number of near-camera pooled Animator pedestrians currently active.</summary>
        public int ActiveAnimatedCount { get; private set; }

        /// <summary>Gets the hard maximum instanced batch size supported by Unity DrawMeshInstanced.</summary>
        public int MaxBatchCapacity => MaxInstancedBatch;

        private void Awake()
        {
            _renderLayer = FirstLayerIndex(renderLayerMask.value);
            if (standaloneAutoStep)
            {
                Initialize(transform);
            }
        }

        private void LateUpdate()
        {
            if (!_initialized || !enableTierActive)
            {
                return;
            }

            if (standaloneAutoStep && _lastExternalStepFrame != Time.frameCount)
            {
                float targetZ = followTarget != null
                    ? followTarget.position.z
                    : (_origin != null ? _origin.position.z : transform.position.z);
                StepCrowd(targetZ, Time.deltaTime);
                return;
            }

            // Re-submit the prebuilt batch each render frame so Pause / SlowMo / high-Hz displays never flicker.
            SubmitDrawBatch();
        }

        private void OnDestroy()
        {
            if (_runtimeFallbackMesh != null)
            {
                Destroy(_runtimeFallbackMesh);
                _runtimeFallbackMesh = null;
            }

            if (_runtimeFallbackMaterial != null)
            {
                Destroy(_runtimeFallbackMaterial);
                _runtimeFallbackMaterial = null;
            }
        }

        /// <summary>
        /// Pre-allocates the 1023-slot instancing buffers, seeds deterministic sidewalk agents,
        /// and spawns the optional pooled <see cref="AnimatorCullingMode.CullUpdateTransforms"/> actors.
        /// </summary>
        public void Initialize(Transform origin)
        {
            _origin = origin != null ? origin : transform;
            if (_initialized)
            {
                return;
            }

            _initialized = true;
            _instancingSupported = SystemInfo.supportsInstancing;
            _renderLayer = FirstLayerIndex(renderLayerMask.value);

            float safeInner = Mathf.Max(ExitLaneOuterFaceM + 0.85f, sidewalkInnerOffsetM);
            float safeOuter = Mathf.Max(safeInner + 1.0f, sidewalkOuterOffsetM);
            sidewalkInnerOffsetM = safeInner;
            sidewalkOuterOffsetM = safeOuter;

            _matrixBatch = new Matrix4x4[MaxInstancedBatch];
            _colorBatch = new Vector4[MaxInstancedBatch];
            _mpb = new MaterialPropertyBlock();

            int clampedCount = Mathf.Clamp(instancedCount, 0, MaxInstancedBatch);
            _activeBudgetCount = clampedCount;
            _agents = new PedestrianAgent[MaxInstancedBatch];

            ResolveMeshAndMaterial();

            System.Random rng = new System.Random(randomSeed);
            float baseZ = _origin.position.z;
            float spanZ = behindCullM + aheadSpawnM;

            for (int i = 0; i < MaxInstancedBatch; i++)
            {
                bool rightSide = !renderBothSides || (i & 1) == 0;
                float tLat = (float)rng.NextDouble();
                float offsetX = Mathf.Lerp(sidewalkInnerOffsetM, sidewalkOuterOffsetM, tLat);
                float startZ = baseZ - behindCullM + (float)rng.NextDouble() * spanZ;
                float speed = Mathf.Lerp(minWalkSpeedMs, maxWalkSpeedMs, (float)rng.NextDouble());
                float dir = rng.Next(0, 2) == 0 ? 1f : -1f;

                _agents[i] = new PedestrianAgent
                {
                    OffsetX = offsetX,
                    WorldZ = startZ,
                    WalkSpeedMs = speed,
                    DirectionSign = dir,
                    BobPhase = (float)(rng.NextDouble() * Mathf.PI * 2.0),
                    ScaleY = Mathf.Lerp(0.88f, 1.08f, (float)rng.NextDouble()),
                    ScaleXZ = Mathf.Lerp(0.88f, 1.06f, (float)rng.NextDouble()),
                    ColorIndex = i % DefaultClothingPalette.Length,
                    SideRight = rightSide
                };
            }

            InitializeAnimatedPool(rng, baseZ, spanZ);
            StepCrowd(baseZ, 0f);
        }

        /// <summary>
        /// Advances pooled sidewalk pedestrians zero-GC, recycles them around <paramref name="playerZ"/>,
        /// rebuilds the instanced <see cref="Matrix4x4"/> batch, and queues one draw call.
        /// </summary>
        public void StepCrowd(float playerZ, float dt)
        {
            if (!_initialized)
            {
                Initialize(transform);
            }

            _lastExternalStepFrame = Time.frameCount;

            if (!enableTierActive)
            {
                ActiveInstancedCount = 0;
                SetAllAnimatedInactive();
                return;
            }

            float minZ = playerZ - behindCullM;
            float maxZ = playerZ + aheadSpawnM;
            float spanZ = maxZ - minZ;
            if (spanZ <= 1f)
            {
                ActiveInstancedCount = 0;
                return;
            }

            float clampedDt = dt > 0f ? Mathf.Min(dt, 0.1f) : 0f;
            int targetCount = Mathf.Clamp(_activeBudgetCount, 0, MaxInstancedBatch);
            int writeIndex = 0;
            float originX = _origin != null ? _origin.position.x : 0f;

            for (int i = 0; i < targetCount; i++)
            {
                PedestrianAgent a = _agents[i];
                if (clampedDt > 0f)
                {
                    a.WorldZ += a.DirectionSign * a.WalkSpeedMs * clampedDt;
                    a.BobPhase += a.WalkSpeedMs * 5.2f * clampedDt;
                }

                if (a.WorldZ < minZ)
                {
                    a.WorldZ += spanZ * Mathf.Ceil((minZ - a.WorldZ) / spanZ);
                }
                else if (a.WorldZ > maxZ)
                {
                    a.WorldZ -= spanZ * Mathf.Ceil((a.WorldZ - maxZ) / spanZ);
                }

                _agents[i] = a;

                float signedX = a.SideRight ? a.OffsetX : -a.OffsetX;
                float bobY = Mathf.Abs(Mathf.Sin(a.BobPhase)) * 0.055f;
                float worldY = groundY + (0.88f * a.ScaleY) + bobY;
                float yaw = a.DirectionSign > 0f ? 0f : 180f;
                float swayDeg = Mathf.Sin(a.BobPhase) * 3.5f;

                Vector3 pos = new Vector3(originX + signedX, worldY, a.WorldZ);
                Quaternion rot = Quaternion.Euler(0f, yaw, swayDeg);
                Vector3 scl = new Vector3(0.46f * a.ScaleXZ, 0.88f * a.ScaleY, 0.38f * a.ScaleXZ);

                _matrixBatch[writeIndex] = Matrix4x4.TRS(pos, rot, scl);
                _colorBatch[writeIndex] = DefaultClothingPalette[a.ColorIndex];
                writeIndex++;
            }

            ActiveInstancedCount = writeIndex;
            StepAnimatedPool(playerZ, originX, minZ, maxZ, spanZ, clampedDt);
            SubmitDrawBatch();
        }

        /// <summary>Updates the active instanced pedestrian count at runtime without reallocating buffers.</summary>
        public void SetActiveBudget(int maxCount)
        {
            _activeBudgetCount = Mathf.Clamp(maxCount, 0, MaxInstancedBatch);
        }

        /// <summary>Toggles crowd rendering and animated pool updates for low-end quality/thermal throttling.</summary>
        public void SetEnabledByTier(bool tierEnabled)
        {
            enableTierActive = tierEnabled;
            if (!tierEnabled)
            {
                ActiveInstancedCount = 0;
                SetAllAnimatedInactive();
            }
        }

        private void SubmitDrawBatch()
        {
            int count = ActiveInstancedCount;
            if (count <= 0 || _activeMesh == null || _activeMaterial == null)
            {
                return;
            }

            if (!_instancingSupported || !_activeMaterial.enableInstancing)
            {
                if (!_warnedNoInstancing)
                {
                    _warnedNoInstancing = true;
                    Debug.LogWarning("[CrowdInstancedSystem] GPU instancing unavailable or disabled on pedestrianMaterial; skipping instanced draw.");
                }
                return;
            }

            _mpb.Clear();
            _mpb.SetVectorArray(BaseColorId, _colorBatch);

            Graphics.DrawMeshInstanced(
                _activeMesh,
                SubmeshIndex,
                _activeMaterial,
                _matrixBatch,
                count,
                _mpb,
                ShadowCastingMode.Off,
                false,
                _renderLayer,
                null,
                LightProbeUsage.Off);
        }

        private void InitializeAnimatedPool(System.Random rng, float baseZ, float spanZ)
        {
            if (animatedPedestrianPrefab == null || animatedPoolCount <= 0)
            {
                _animSlots = new AnimatedPedestrianSlot[0];
                ActiveAnimatedCount = 0;
                return;
            }

            _animSlots = new AnimatedPedestrianSlot[animatedPoolCount];
            for (int i = 0; i < animatedPoolCount; i++)
            {
                GameObject instance = Instantiate(animatedPedestrianPrefab, transform);
                instance.name = "CrowdAnimSlot_" + i;

                Animator anim = instance.GetComponentInChildren<Animator>(true);
                if (anim != null)
                {
                    anim.cullingMode = AnimatorCullingMode.CullUpdateTransforms;
                    anim.updateMode = AnimatorUpdateMode.Normal;
                }

                instance.SetActive(false);

                _animSlots[i] = new AnimatedPedestrianSlot
                {
                    Root = instance,
                    CachedTransform = instance.transform,
                    CachedAnimator = anim,
                    OffsetX = Mathf.Lerp(sidewalkInnerOffsetM, sidewalkInnerOffsetM + 2.2f, (float)rng.NextDouble()),
                    WorldZ = baseZ - behindCullM * 0.5f + (float)rng.NextDouble() * Mathf.Min(spanZ, animatedNearRadiusM * 1.8f),
                    WalkSpeedMs = Mathf.Lerp(minWalkSpeedMs, maxWalkSpeedMs, (float)rng.NextDouble()),
                    DirectionSign = (i & 1) == 0 ? 1f : -1f,
                    SideRight = !renderBothSides || (i % 4) < 2,
                    Active = false
                };
            }
        }

        private void StepAnimatedPool(float playerZ, float originX, float minZ, float maxZ, float spanZ, float dt)
        {
            if (_animSlots == null || _animSlots.Length == 0)
            {
                ActiveAnimatedCount = 0;
                return;
            }

            int active = 0;
            for (int i = 0; i < _animSlots.Length; i++)
            {
                AnimatedPedestrianSlot slot = _animSlots[i];
                if (slot.Root == null)
                {
                    continue;
                }

                if (dt > 0f)
                {
                    slot.WorldZ += slot.DirectionSign * slot.WalkSpeedMs * dt;
                }

                if (slot.WorldZ < minZ)
                {
                    slot.WorldZ += spanZ;
                }
                else if (slot.WorldZ > maxZ)
                {
                    slot.WorldZ -= spanZ;
                }

                float dz = slot.WorldZ - playerZ;
                bool visible = dz >= -behindCullM && dz <= animatedNearRadiusM;
                if (slot.Active != visible)
                {
                    slot.Active = visible;
                    slot.Root.SetActive(visible);
                }

                if (visible)
                {
                    float signedX = slot.SideRight ? slot.OffsetX : -slot.OffsetX;
                    slot.CachedTransform.position = new Vector3(originX + signedX, groundY, slot.WorldZ);
                    slot.CachedTransform.rotation = Quaternion.Euler(0f, slot.DirectionSign > 0f ? 0f : 180f, 0f);
                    active++;
                }

                _animSlots[i] = slot;
            }

            ActiveAnimatedCount = active;
        }

        private void SetAllAnimatedInactive()
        {
            if (_animSlots == null)
            {
                ActiveAnimatedCount = 0;
                return;
            }

            for (int i = 0; i < _animSlots.Length; i++)
            {
                if (_animSlots[i].Root != null && _animSlots[i].Active)
                {
                    _animSlots[i].Active = false;
                    _animSlots[i].Root.SetActive(false);
                }
            }
            ActiveAnimatedCount = 0;
        }

        private void ResolveMeshAndMaterial()
        {
            if (pedestrianMesh != null)
            {
                _activeMesh = pedestrianMesh;
            }
            else
            {
                GameObject temp = GameObject.CreatePrimitive(PrimitiveType.Capsule);
                MeshFilter mf = temp.GetComponent<MeshFilter>();
                if (mf != null && mf.sharedMesh != null)
                {
                    _runtimeFallbackMesh = Instantiate(mf.sharedMesh);
                    _runtimeFallbackMesh.name = "CrowdPedestrianFallbackCapsule";
                    _activeMesh = _runtimeFallbackMesh;
                }
                DestroyImmediate(temp);
            }

            if (pedestrianMaterial != null)
            {
                _activeMaterial = pedestrianMaterial;
            }
            else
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
                        name = "Mat_CrowdFallback_Instanced",
                        enableInstancing = true
                    };
                    _runtimeFallbackMaterial.SetFloat("_Smoothness", 0.25f);
                    _activeMaterial = _runtimeFallbackMaterial;
                }
            }
        }

        private static int FirstLayerIndex(int bitmask)
        {
            if (bitmask == 0)
            {
                return 0;
            }
            for (int i = 0; i < 32; i++)
            {
                if ((bitmask & (1 << i)) != 0)
                {
                    return i;
                }
            }
            return 0;
        }
    }
}
