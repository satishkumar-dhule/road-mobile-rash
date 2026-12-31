using System;
using System.Collections.Generic;
using SignalTrap.Core;
using SignalTrap.Gameplay.DataDefs;
using UnityEngine;

namespace SignalTrap.Gameplay
{
    /// <summary>
    /// Modulo-lap tunnel interval along the repeating <see cref="HighwayConstants.LapLengthM"/> loop.
    /// </summary>
    [Serializable]
    public struct TunnelSpan
    {
        public float startZModLap;
        public float endZModLap;

        public TunnelSpan(float startZModLap, float endZModLap)
        {
            this.startZModLap = startZModLap;
            this.endZModLap = endZModLap;
        }
    }

    /// <summary>
    /// Modular pooled highway segment generator aligned strictly to <see cref="HighwayConstants"/>.
    /// Manages scrolling asphalt tiles, concrete Jersey barriers, the 5th deceleration exit ramp
    /// synced to active <see cref="ExitObjective"/>, expansion-joint seam helpers, and tunnel triggers.
    /// </summary>
    [DisallowMultipleComponent]
    public sealed class RoadSplineGenerator : MonoBehaviour
    {
        [Header("Pool Layout")]
        [SerializeField, Min(4)] private int pooledSegmentCount = 12;
        [SerializeField, Min(10f)] private float segmentLengthM = 40f;
        [SerializeField, Min(0)] private int segmentsBehindPlayer = 2;
        [SerializeField, Min(4f)] private float expansionJointSpacingM = 24f;

        [Header("Optional Prefabs (Procedural Fallback When Null)")]
        [SerializeField] private GameObject roadSegmentPrefab;
        [SerializeField] private GameObject barrierSegmentPrefab;
        [SerializeField] private GameObject exitRampPrefab;
        [SerializeField] private GameObject tunnelVolumePrefab;

        [Header("Materials")]
        [SerializeField] private Material roadMaterial;
        [SerializeField] private Material barrierMaterial;
        [SerializeField] private Material exitRampMaterial;

        [Header("Tunnel Spans (Meters Modulo LapLengthM)")]
        [SerializeField] private TunnelSpan[] tunnelSpans =
        {
            new TunnelSpan(620f, 840f),
            new TunnelSpan(1680f, 1880f)
        };

        private Transform[] _roadSegments;
        private Transform[] _leftBarriers;
        private Transform[] _rightBarriers;
        private Transform[] _tunnelVolumes;
        private Transform _exitRampInstance;
        private readonly List<Material> _roadMaterials = new List<Material>(4);
        private int _lastBaseSegmentIndex = int.MinValue;
        private bool _isInTunnel;
        private bool _poolInitialized;
        private bool _exitRampVisible;
        private Vector3 _activeExitRampCenter;

        /// <summary>Gets whether the player's last updated Z coordinate lies inside a tunnel span.</summary>
        public bool IsInTunnel => _isInTunnel;

        /// <summary>Gets whether the 5th-lane deceleration exit ramp is currently positioned and active.</summary>
        public bool IsExitRampVisible => _exitRampVisible;

        /// <summary>Gets the world center of the active exit ramp when visible.</summary>
        public Vector3 ActiveExitRampWorldCenter => _activeExitRampCenter;

        /// <summary>Gets the road segment length in meters.</summary>
        public float SegmentLengthM => segmentLengthM;

        /// <summary>Gets expansion joint spacing in meters.</summary>
        public float ExpansionJointSpacingM => expansionJointSpacingM;

        /// <summary>Gets the collected road materials for weather wetness updates.</summary>
        public IReadOnlyList<Material> RoadMaterials => _roadMaterials;

        /// <summary>Raised when the player enters or exits a tunnel trigger volume.</summary>
        public event Action<bool> TunnelStateChanged;

        private void Awake()
        {
            InitializePool();
        }

        /// <summary>Pre-allocates pooled road segments, Jersey barriers, exit ramp, and tunnel volumes.</summary>
        public void InitializePool()
        {
            if (_poolInitialized) return;
            _poolInitialized = true;

            _roadSegments = new Transform[pooledSegmentCount];
            _leftBarriers = new Transform[pooledSegmentCount];
            _rightBarriers = new Transform[pooledSegmentCount];
            _roadMaterials.Clear();

            float roadFullWidth = HighwayConstants.RoadHalfWidth * 2f;
            float barrierHeight = 1.05f;
            float barrierThickness = 0.72f;

            for (int i = 0; i < pooledSegmentCount; i++)
            {
                GameObject segGo = roadSegmentPrefab != null
                    ? Instantiate(roadSegmentPrefab, transform)
                    : CreatePrimitiveBox("RoadSegment_" + i, new Vector3(roadFullWidth + HighwayConstants.ShoulderWidth * 2f, 0.2f, segmentLengthM), roadMaterial);
                segGo.transform.SetParent(transform, false);
                _roadSegments[i] = segGo.transform;
                CollectRoadMaterials(segGo);

                GameObject leftGo = barrierSegmentPrefab != null
                    ? Instantiate(barrierSegmentPrefab, transform)
                    : CreatePrimitiveBox("BarrierLeft_" + i, new Vector3(barrierThickness, barrierHeight, segmentLengthM), barrierMaterial);
                leftGo.transform.SetParent(transform, false);
                _leftBarriers[i] = leftGo.transform;

                GameObject rightGo = barrierSegmentPrefab != null
                    ? Instantiate(barrierSegmentPrefab, transform)
                    : CreatePrimitiveBox("BarrierRight_" + i, new Vector3(barrierThickness, barrierHeight, segmentLengthM), barrierMaterial);
                rightGo.transform.SetParent(transform, false);
                _rightBarriers[i] = rightGo.transform;
            }

            float exitTotalLen = HighwayConstants.ExitRampApproachM + HighwayConstants.ExitRampTailM;
            GameObject rampGo = exitRampPrefab != null
                ? Instantiate(exitRampPrefab, transform)
                : CreatePrimitiveBox("ExitDecelerationRamp", new Vector3(HighwayConstants.ExitLaneWidth, 0.18f, exitTotalLen), exitRampMaterial != null ? exitRampMaterial : roadMaterial);
            rampGo.transform.SetParent(transform, false);
            rampGo.SetActive(false);
            _exitRampInstance = rampGo.transform;
            CollectRoadMaterials(rampGo);

            if (tunnelSpans != null && tunnelSpans.Length > 0)
            {
                _tunnelVolumes = new Transform[tunnelSpans.Length];
                for (int i = 0; i < tunnelSpans.Length; i++)
                {
                    float spanLen = Mathf.Max(20f, tunnelSpans[i].endZModLap - tunnelSpans[i].startZModLap);
                    GameObject tunnelGo = tunnelVolumePrefab != null
                        ? Instantiate(tunnelVolumePrefab, transform)
                        : CreateTunnelArchPlaceholder("TunnelVolume_" + i, roadFullWidth + HighwayConstants.ShoulderWidth * 2f + 1.5f, 6.2f, spanLen);
                    tunnelGo.transform.SetParent(transform, false);
                    _tunnelVolumes[i] = tunnelGo.transform;
                }
            }

            _lastBaseSegmentIndex = int.MinValue;
            UpdateRoad(0f, null);
        }

        /// <summary>Updates pooled road tiles, barriers, tunnel triggers, and 5th-lane exit ramp.</summary>
        public void UpdateRoad(float playerZ, ExitObjective? exitObjective)
        {
            if (!_poolInitialized)
            {
                InitializePool();
            }

            int baseSegIndex = Mathf.FloorToInt(playerZ / segmentLengthM) - segmentsBehindPlayer;
            if (baseSegIndex != _lastBaseSegmentIndex)
            {
                _lastBaseSegmentIndex = baseSegIndex;
                for (int i = 0; i < pooledSegmentCount; i++)
                {
                    int segIdx = baseSegIndex + i;
                    float centerZ = (segIdx + 0.5f) * segmentLengthM;

                    if (_roadSegments[i] != null)
                    {
                        _roadSegments[i].position = new Vector3(0f, -0.1f, centerZ);
                    }
                    if (_leftBarriers[i] != null)
                    {
                        _leftBarriers[i].position = new Vector3(-HighwayConstants.BarrierCenterOffset, 0.525f, centerZ);
                    }
                    if (_rightBarriers[i] != null)
                    {
                        _rightBarriers[i].position = new Vector3(HighwayConstants.BarrierCenterOffset, 0.525f, centerZ);
                    }
                }
            }

            SyncExitRamp(exitObjective, playerZ);
            SyncTunnelVolumes(playerZ);

            bool nowInTunnel = IsInsideTunnel(playerZ);
            if (nowInTunnel != _isInTunnel)
            {
                _isInTunnel = nowInTunnel;
                TunnelStateChanged?.Invoke(_isInTunnel);
            }
        }

        /// <summary>Synchronizes the 5th deceleration exit lane mesh to the active <see cref="ExitObjective"/>.</summary>
        public void SyncExitRamp(ExitObjective? exitObjective, float playerZ)
        {
            if (_exitRampInstance == null) return;

            if (!exitObjective.HasValue)
            {
                _exitRampVisible = false;
                if (_exitRampInstance.gameObject.activeSelf)
                {
                    _exitRampInstance.gameObject.SetActive(false);
                }
                return;
            }

            ExitObjective exit = exitObjective.Value;
            float distToExit = exit.ExitZ - playerZ;
            bool visible = distToExit <= 420f && distToExit >= -(HighwayConstants.ExitRampTailM + 40f);
            _exitRampVisible = visible;

            if (_exitRampInstance.gameObject.activeSelf != visible)
            {
                _exitRampInstance.gameObject.SetActive(visible);
            }

            if (visible)
            {
                float halfOffset = HighwayConstants.ExitLaneWidth * 0.5f;
                float worldX = exit.IsRightSide
                    ? HighwayConstants.BarrierInnerXRight + halfOffset
                    : HighwayConstants.BarrierInnerXLeft - halfOffset;
                float rampStartZ = exit.ExitZ - HighwayConstants.ExitRampApproachM;
                float rampEndZ = exit.ExitZ + HighwayConstants.ExitRampTailM;
                float centerZ = (rampStartZ + rampEndZ) * 0.5f;

                _activeExitRampCenter = new Vector3(worldX, -0.09f, centerZ);
                _exitRampInstance.position = _activeExitRampCenter;
                _exitRampInstance.localScale = exit.IsRightSide
                    ? Vector3.one
                    : new Vector3(-1f, 1f, 1f);
            }
        }

        /// <summary>Applies biome road/barrier colors when using procedural fallback materials.</summary>
        public void ConfigureForBiome(BiomeTrackDef track, BiomeDef biome)
        {
            _ = track;
            if (biome == null) return;
            for (int i = 0; i < _roadMaterials.Count; i++)
            {
                Material mat = _roadMaterials[i];
                if (mat == null) continue;
                if (mat.HasProperty("_BaseColor"))
                {
                    mat.SetColor("_BaseColor", biome.roadBaseColor);
                }
            }
        }

        /// <summary>Overrides road, barrier, and exit ramp materials.</summary>
        public void ConfigureMaterials(Material newRoadMat, Material newBarrierMat, Material newExitRampMat = null)
        {
            roadMaterial = newRoadMat;
            barrierMaterial = newBarrierMat;
            if (newExitRampMat != null) exitRampMaterial = newExitRampMat;
        }

        /// <summary>Returns the current 1-based lap number based on <see cref="HighwayConstants.LapLengthM"/>.</summary>
        public int GetCurrentLap(float playerZ)
        {
            if (playerZ < 0f) return 1;
            return Mathf.FloorToInt(playerZ / HighwayConstants.LapLengthM) + 1;
        }

        /// <summary>Returns normalized [0, 1) lap progress along the current loop.</summary>
        public float GetLapProgress01(float playerZ)
        {
            float mod = Mathf.Repeat(playerZ, HighwayConstants.LapLengthM);
            return mod / HighwayConstants.LapLengthM;
        }

        /// <summary>Returns the 1-based sector index (1..SectorsPerLap).</summary>
        public int GetCurrentSector(float playerZ)
        {
            float progress = GetLapProgress01(playerZ);
            return Mathf.Clamp(Mathf.FloorToInt(progress * HighwayConstants.SectorsPerLap) + 1, 1, HighwayConstants.SectorsPerLap);
        }

        /// <summary>Checks whether moving from <paramref name="prevZ"/> to <paramref name="currentZ"/> crossed a lap line.</summary>
        public bool DidCrossStartFinish(float prevZ, float currentZ, out int completedLap)
        {
            int prevLap = Mathf.FloorToInt(Mathf.Max(0f, prevZ) / HighwayConstants.LapLengthM);
            int curLap = Mathf.FloorToInt(Mathf.Max(0f, currentZ) / HighwayConstants.LapLengthM);
            if (curLap > prevLap)
            {
                completedLap = curLap;
                return true;
            }
            completedLap = prevLap;
            return false;
        }

        /// <summary>Checks whether moving from <paramref name="prevZ"/> to <paramref name="currentZ"/> crossed an expansion joint seam.</summary>
        public bool DidCrossExpansionJoint(float prevZ, float currentZ, out int jointIndex)
        {
            float spacing = Mathf.Max(4f, expansionJointSpacingM);
            int prevIdx = Mathf.FloorToInt(prevZ / spacing);
            int curIdx = Mathf.FloorToInt(currentZ / spacing);
            if (curIdx > prevIdx)
            {
                jointIndex = curIdx;
                return true;
            }
            jointIndex = prevIdx;
            return false;
        }

        /// <summary>Returns normalized phase [0, 1) between adjacent expansion joints.</summary>
        public float GetExpansionJointPhase(float playerZ)
        {
            float spacing = Mathf.Max(4f, expansionJointSpacingM);
            return Mathf.Repeat(playerZ, spacing) / spacing;
        }

        /// <summary>Returns the world Z position of the nearest expansion joint seam.</summary>
        public float GetNearestExpansionJointZ(float z)
        {
            float spacing = Mathf.Max(4f, expansionJointSpacingM);
            return Mathf.Round(z / spacing) * spacing;
        }

        /// <summary>Returns true if <paramref name="worldZ"/> falls inside any configured tunnel span.</summary>
        public bool IsInsideTunnel(float worldZ)
        {
            if (tunnelSpans == null || tunnelSpans.Length == 0) return false;
            float lapZ = Mathf.Repeat(worldZ, HighwayConstants.LapLengthM);
            for (int i = 0; i < tunnelSpans.Length; i++)
            {
                if (lapZ >= tunnelSpans[i].startZModLap && lapZ <= tunnelSpans[i].endZModLap)
                {
                    return true;
                }
            }
            return false;
        }

        private void SyncTunnelVolumes(float playerZ)
        {
            if (_tunnelVolumes == null || tunnelSpans == null) return;
            float lapBaseZ = Mathf.Floor(Mathf.Max(0f, playerZ) / HighwayConstants.LapLengthM) * HighwayConstants.LapLengthM;

            for (int i = 0; i < tunnelSpans.Length && i < _tunnelVolumes.Length; i++)
            {
                Transform vol = _tunnelVolumes[i];
                if (vol == null) continue;

                float startZ = lapBaseZ + tunnelSpans[i].startZModLap;
                float endZ = lapBaseZ + tunnelSpans[i].endZModLap;
                if (endZ < playerZ - 60f)
                {
                    startZ += HighwayConstants.LapLengthM;
                    endZ += HighwayConstants.LapLengthM;
                }
                float centerZ = (startZ + endZ) * 0.5f;
                vol.position = new Vector3(0f, 3.1f, centerZ);
            }
        }

        private void CollectRoadMaterials(GameObject go)
        {
            if (go == null) return;
            Renderer[] renderers = go.GetComponentsInChildren<Renderer>(true);
            for (int i = 0; i < renderers.Length; i++)
            {
                Material mat = renderers[i].sharedMaterial;
                if (mat != null && !_roadMaterials.Contains(mat))
                {
                    _roadMaterials.Add(mat);
                }
            }
        }

        private static GameObject CreatePrimitiveBox(string name, Vector3 size, Material mat)
        {
            GameObject go = GameObject.CreatePrimitive(PrimitiveType.Cube);
            go.name = name;
            go.transform.localScale = size;
            Renderer r = go.GetComponent<Renderer>();
            if (r != null && mat != null)
            {
                r.sharedMaterial = mat;
            }
            return go;
        }

        private static GameObject CreateTunnelArchPlaceholder(string name, float width, float height, float length)
        {
            GameObject root = new GameObject(name);
            GameObject roof = GameObject.CreatePrimitive(PrimitiveType.Cube);
            roof.name = "Roof";
            roof.transform.SetParent(root.transform, false);
            roof.transform.localPosition = new Vector3(0f, height * 0.5f, 0f);
            roof.transform.localScale = new Vector3(width, 0.5f, length);
            Collider col = roof.GetComponent<Collider>();
            if (col != null) Destroy(col);
            return root;
        }
    }
}
